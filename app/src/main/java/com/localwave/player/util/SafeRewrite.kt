package com.localwave.player.util

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest

/** Positional access to the file being edited; tests inject failures here. */
interface RewriteTarget {
    fun size(): Long
    fun read(buffer: ByteBuffer, position: Long): Int
    fun write(buffer: ByteBuffer, position: Long): Int
    fun truncate(size: Long)
    fun sync()
}

class ChannelTarget(private val input: FileChannel, private val output: FileChannel) : RewriteTarget {
    override fun size() = input.size()
    override fun read(buffer: ByteBuffer, position: Long) = input.read(buffer, position)
    override fun write(buffer: ByteBuffer, position: Long) = output.write(buffer, position)
    override fun truncate(size: Long) { output.truncate(size) }
    override fun sync() = output.force(true)
}

private typealias Io = (ByteBuffer, Long) -> Int

private fun sha() = MessageDigest.getInstance("SHA-256")

/** Streams [length] bytes in 64 KB chunks, hashing them and optionally writing them. */
private fun pump(source: Io, from: Long, length: Long, sink: Io?, to: Long, digest: MessageDigest) {
    val buffer = ByteBuffer.allocate(64 * 1024)
    var done = 0L
    while (done < length) {
        buffer.clear()
        buffer.limit(minOf(buffer.capacity().toLong(), length - done).toInt())
        while (buffer.hasRemaining()) {
            if (source(buffer, from + done + buffer.position()) <= 0) {
                throw IOException("Could not read the whole file")
            }
        }
        val count = buffer.limit()
        digest.update(buffer.array(), 0, count)
        buffer.flip()
        if (sink != null) while (buffer.hasRemaining()) {
            if (sink(buffer, to + done + buffer.position()) <= 0) {
                throw IOException("Writing the file made no progress")
            }
        }
        done += count
    }
}

private fun hash(source: Io, length: Long): ByteArray =
    sha().also { pump(source, 0, length, null, 0, it) }.digest()

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** SHA-256 hex of a whole file, streamed. */
fun fileSha256Hex(file: File): String =
    RandomAccessFile(file, "r").use { hash(it.channel::read, it.length()).toHex() }

/** Replaces the target's content with [file] and verifies it by reading back. */
fun installFile(file: File, target: RewriteTarget) {
    RandomAccessFile(file, "r").use { input ->
        val length = input.length()
        val expected = sha()
        pump(input.channel::read, 0, length, target::write, 0, expected)
        target.truncate(length)
        target.sync()
        if (target.size() != length || !hash(target::read, length).contentEquals(expected.digest())) {
            throw IOException("The written file did not match")
        }
    }
}

/**
 * Largest existing ID3 tag loaded into memory while planning an edit
 * (2.0.32). Real tags (text + cover art) are far below this; a tag
 * claiming more is refused before allocating, so a damaged or hostile
 * header cannot recreate the out-of-memory crash streaming removed.
 */
const val MAX_EXISTING_TAG_BYTES = 32_000_000L

/**
 * Free-space rule (2.0.32): the staged new file needs [newSize] in the
 * work directory and the verified backup needs [size] in the recovery
 * directory. When both are the same directory/volume the two needs
 * add up. usableSpace of 0 means "unknown/full" and fails closed.
 */
fun hasRewriteFreeSpace(
    workUsable: Long, recoveryUsable: Long, sameDirectory: Boolean,
    size: Long, newSize: Long
): Boolean =
    if (sameDirectory) workUsable > size + newSize
    else workUsable > newSize && recoveryUsable > size

// ---- Recovery manifest (2.0.32) ------------------------------------
// Written next to the backup before the original is touched, so if
// the app is killed mid-save the next launch can finish the job:
//   backing-up : backup may be incomplete, original untouched -> clean up
//   prepared   : backup verified, overwrite may be partial -> restore
//   installed  : new file verified in place -> clean up

const val RECOVERY_BACKING_UP = "backing-up"
const val RECOVERY_PREPARED = "prepared"
const val RECOVERY_INSTALLED = "installed"

data class TagRecoveryManifest(
    val uri: String,
    val size: Long,
    val sha256: String,
    val phase: String,
    val backupName: String
)

fun recoveryManifestFile(recoveryDir: File, backupName: String): File =
    File(recoveryDir, "$backupName.manifest")

/** Atomic-ish manifest write: temp file, fsync, rename over. */
fun writeRecoveryManifest(recoveryDir: File, manifest: TagRecoveryManifest) {
    val text = buildString {
        appendLine("uri=${manifest.uri}")
        appendLine("size=${manifest.size}")
        appendLine("sha256=${manifest.sha256}")
        appendLine("phase=${manifest.phase}")
        appendLine("backup=${manifest.backupName}")
    }
    val tmp = File(recoveryDir, "${manifest.backupName}.manifest.tmp")
    RandomAccessFile(tmp, "rw").use { out ->
        out.setLength(0)
        out.write(text.toByteArray(Charsets.UTF_8))
        out.channel.force(true)
    }
    val dest = recoveryManifestFile(recoveryDir, manifest.backupName)
    if (!tmp.renameTo(dest)) {
        tmp.copyTo(dest, overwrite = true)
        tmp.delete()
    }
}

/** Parses a manifest, or null when it is missing fields / malformed. */
fun readRecoveryManifest(file: File): TagRecoveryManifest? {
    val fields = runCatching {
        file.readLines(Charsets.UTF_8).mapNotNull { line ->
            val eq = line.indexOf('=')
            if (eq <= 0) null else line.substring(0, eq) to line.substring(eq + 1)
        }.toMap()
    }.getOrNull() ?: return null
    val size = fields["size"]?.toLongOrNull() ?: return null
    val sha256 = fields["sha256"]?.takeIf { it.length == 64 } ?: return null
    val phase = fields["phase"]?.takeIf {
        it == RECOVERY_BACKING_UP || it == RECOVERY_PREPARED || it == RECOVERY_INSTALLED
    } ?: return null
    val backup = fields["backup"]?.takeIf {
        it.isNotEmpty() && !it.contains('/') && !it.contains('\\') && it != ".."
    } ?: return null
    return TagRecoveryManifest(fields["uri"] ?: "", size, sha256, phase, backup)
}

/**
 * Content URIs offer no atomic replace, so this stages the new file,
 * keeps a verified backup, then overwrites in place. The backup and
 * its manifest survive if the app dies mid-write or the restore
 * fails; [recoveryUri] lets the next launch restore the original.
 */
fun safeRewriteMp3(
    target: RewriteTarget, workDir: File, recoveryDir: File,
    title: String, artist: String, album: String, cover: ByteArray?,
    recoveryUri: String = ""
) {
    val size = target.size()
    require(size > 0) { "This file is empty; nothing was changed" }
    require(size <= 200_000_000L) { "File is too large to edit safely; nothing was changed" }
    fun head(length: Long): ByteArray {
        val bytes = ByteArray(minOf(length, size).toInt())
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) {
            if (target.read(buffer, buffer.position().toLong()) <= 0) {
                throw IOException("Could not read the whole file; nothing was changed")
            }
        }
        return bytes
    }
    val start = head(10)
    var tagEnd = 0L
    if (start.size == 10 && String(start, 0, 3, Charsets.ISO_8859_1) == "ID3") {
        // Validate the synchsafe size and cap it BEFORE reading the
        // tag: masking invalid bytes could claim most of the file.
        if ((6..9).any { start[it].toInt() and 0x80 != 0 }) {
            throw IllegalArgumentException(
                "This MP3's ID3 tag is damaged; nothing was changed"
            )
        }
        tagEnd = 10 + (6..9).fold(0L) { n, i -> (n shl 7) or (start[i].toLong() and 0x7F) }
        if (tagEnd > MAX_EXISTING_TAG_BYTES) {
            throw IllegalArgumentException(
                "This MP3's existing tag is too large to edit safely; nothing was changed"
            )
        }
        if (tagEnd >= size) {
            throw IllegalArgumentException(
                "This MP3's ID3 tag is damaged (it claims the whole file); nothing was changed"
            )
        }
    }
    val first = head(tagEnd + 8192)
    val plan = planId3(first, size, title, artist, album, cover)
    val newSize = plan.tag.size + size - plan.audioStart
    val again = planId3(
        plan.tag + first.copyOfRange(plan.audioStart, first.size),
        newSize, title, artist, album, cover
    )
    check(again.tag.contentEquals(plan.tag)) { "The new tags did not verify; nothing was changed" }
    val sameDir = runCatching {
        workDir.canonicalPath == recoveryDir.canonicalPath
    }.getOrDefault(false)
    check(
        hasRewriteFreeSpace(
            workDir.usableSpace, recoveryDir.usableSpace, sameDir, size, newSize
        )
    ) { "Not enough free space; nothing was changed" }

    workDir.mkdirs()
    recoveryDir.mkdirs()
    val staged = File.createTempFile("tag-", ".mp3", workDir)
    var backup: File? = null
    var manifest: TagRecoveryManifest? = null
    var keepBackup = false
    try {
        val saved = File.createTempFile("original-", ".mp3", recoveryDir).also { backup = it }
        // Manifest first (backing-up): a kill during the backup copy
        // leaves a state the next launch knows is safe to clean up.
        manifest = TagRecoveryManifest(
            recoveryUri, size, "", RECOVERY_BACKING_UP, saved.name
        ).also {
            // sha256 is filled in once the backup verifies; until
            // then the placeholder keeps the manifest parseable.
            writeRecoveryManifest(recoveryDir, it.copy(sha256 = "0".repeat(64)))
        }
        val originalHash = sha()
        val originalHashBytes = RandomAccessFile(saved, "rw").use { out ->
            pump(target::read, 0, size, out.channel::write, 0, originalHash)
            out.channel.force(true)
            originalHash.digest().also { expected ->
                check(hash(out.channel::read, size).contentEquals(expected)) {
                    "The backup did not verify; nothing was changed"
                }
            }
        }
        manifest = manifest.copy(
            sha256 = originalHashBytes.toHex(), phase = RECOVERY_PREPARED
        ).also { writeRecoveryManifest(recoveryDir, it) }
        RandomAccessFile(staged, "rw").use { out ->
            out.write(plan.tag)
            val expected = sha().apply { update(plan.tag) }
            RandomAccessFile(saved, "r").use { input ->
                pump(input.channel::read, plan.audioStart.toLong(), size - plan.audioStart,
                    out.channel::write, plan.tag.size.toLong(), expected)
            }
            check(hash(out.channel::read, newSize).contentEquals(expected.digest())) {
                "The new file did not verify; nothing was changed"
            }
        }
        check(target.size() == size) { "The file changed while saving; nothing was changed" }
        try {
            installFile(staged, target)
            // Mark installed before cleanup: a kill now must not
            // "restore" over the successfully saved new file.
            manifest?.let {
                writeRecoveryManifest(
                    recoveryDir, it.copy(phase = RECOVERY_INSTALLED)
                )
            }
        } catch (failure: Exception) {
            val restore = runCatching { installFile(saved, target) }.exceptionOrNull()
                ?: throw failure
            keepBackup = true
            throw IllegalStateException(
                "Saving failed and the original could not be restored. A copy is at ${saved.absolutePath}",
                failure
            ).apply { addSuppressed(restore) }
        }
    } finally {
        staged.delete()
        if (!keepBackup) {
            backup?.delete()
            manifest?.let { recoveryManifestFile(recoveryDir, it.backupName).delete() }
        }
    }
}
