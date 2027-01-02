package com.localwave.player

import com.localwave.player.util.RECOVERY_PREPARED
import com.localwave.player.util.RewriteTarget
import com.localwave.player.util.TagRecoveryManifest
import com.localwave.player.util.hasRewriteFreeSpace
import com.localwave.player.util.readRecoveryManifest
import com.localwave.player.util.recoveryManifestFile
import com.localwave.player.util.rewriteId3
import com.localwave.player.util.safeRewriteMp3
import com.localwave.player.util.writeRecoveryManifest
import java.io.IOException
import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafeRewriteTest {
    @get:Rule val tmp = TemporaryFolder()
    private val header = byteArrayOf(-1, -5, -112, 0)
    private val original get() = header + ByteArray(100) { it.toByte() }

    private class Mem(var data: ByteArray) : RewriteTarget {
        var writes = 0
        var step = Int.MAX_VALUE
        var largestRead = 0
        var broken = false
        var fail: (Int) -> Boolean = { false }
        var corrupt: (Int) -> Boolean = { false }
        override fun size(): Long {
            if (broken) throw IOException("provider")
            return data.size.toLong()
        }
        override fun read(buffer: ByteBuffer, position: Long): Int {
            largestRead = maxOf(largestRead, buffer.remaining())
            val n = minOf(buffer.remaining(), data.size - position.toInt())
            if (n <= 0) return -1
            buffer.put(data, position.toInt(), n)
            return n
        }
        override fun write(buffer: ByteBuffer, position: Long): Int {
            writes++
            if (fail(writes)) throw IOException("disk")
            val at = position.toInt()
            val n = minOf(buffer.remaining(), step)
            if (at + n > data.size) data = data.copyOf(at + n)
            buffer.get(data, at, n)
            if (corrupt(writes)) data[at] = (data[at] + 1).toByte()
            return n
        }
        override fun truncate(size: Long) { data = data.copyOf(size.toInt()) }
        override fun sync() {}
    }

    private fun save(target: Mem) =
        safeRewriteMp3(target, tmp.root, tmp.root, "T", "A", "B", null)
    private fun expected(bytes: ByteArray) = rewriteId3(bytes, "T", "A", "B", null)

    private fun assertRestored(target: Mem) {
        assertTrue(runCatching { save(target) }.isFailure)
        assertArrayEquals(original, target.data)
        assertEquals(0, tmp.root.list()!!.size)
    }

    @Test fun successAndShortWrites() {
        val target = Mem(original).apply { step = 7 }
        save(target)
        assertArrayEquals(expected(original), target.data)
        assertEquals(0, tmp.root.list()!!.size)
    }
    @Test fun failedWriteKeepsOriginal() = assertRestored(Mem(original).apply { fail = { it == 1 } })
    @Test fun partialWriteIsRestored() =
        assertRestored(Mem(original).apply { step = 7; fail = { it == 2 } })
    @Test fun readBackMismatchIsRestored() = assertRestored(Mem(original).apply { corrupt = { it == 1 } })
    @Test fun providerFailureChangesNothing() {
        val target = Mem(original).apply { broken = true }
        assertTrue(runCatching { save(target) }.isFailure)
        assertArrayEquals(original, target.data)
    }
    @Test fun restoreFailureKeepsBackup() {
        val error = runCatching { save(Mem(original).apply { fail = { true } }) }.exceptionOrNull()
        assertTrue(error!!.message!!.contains("A copy is at"))
        // Backup + its recovery manifest both survive (2.0.32).
        val files = tmp.root.listFiles()!!
        assertEquals(2, files.size)
        val backup = files.single { it.name.endsWith(".mp3") }
        assertArrayEquals(original, backup.readBytes())
        val manifest = readRecoveryManifest(
            recoveryManifestFile(tmp.root, backup.name)
        )!!
        assertEquals(RECOVERY_PREPARED, manifest.phase)
        assertEquals(original.size.toLong(), manifest.size)
        assertEquals(64, manifest.sha256.length)
    }
    @Test fun hugeExistingTagIsRefusedBeforeAllocating() {
        // ID3 header claiming a ~100 MB tag in a tiny file.
        val claimed = 100_000_000
        val head = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, 0,
            ((claimed shr 21) and 0x7F).toByte(),
            ((claimed shr 14) and 0x7F).toByte(),
            ((claimed shr 7) and 0x7F).toByte(),
            (claimed and 0x7F).toByte()
        )
        val target = Mem(head + original)
        assertTrue(runCatching { save(target) }.isFailure)
        assertArrayEquals(head + original, target.data)
        assertEquals(0, tmp.root.list()!!.size)
    }
    @Test fun invalidSynchsafeTagSizeIsRefused() {
        val head = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, 0, 0, 0, 0, -1 // high bit set: not synchsafe
        )
        val target = Mem(head + original)
        assertTrue(runCatching { save(target) }.isFailure)
        assertArrayEquals(head + original, target.data)
        assertEquals(0, tmp.root.list()!!.size)
    }
    @Test fun freeSpaceChecksBothDirectories() {
        // Same directory: both copies must fit together.
        assertTrue(hasRewriteFreeSpace(201, 201, true, 100, 100))
        assertTrue(!hasRewriteFreeSpace(200, 200, true, 100, 100))
        // Different directories: each copy checked on its own volume.
        assertTrue(hasRewriteFreeSpace(101, 101, false, 100, 100))
        assertTrue(!hasRewriteFreeSpace(100, 1000, false, 100, 100))
        assertTrue(!hasRewriteFreeSpace(1000, 100, false, 100, 100))
        // Unknown space (0) fails closed.
        assertTrue(!hasRewriteFreeSpace(0, 0, false, 1, 1))
    }
    @Test fun manifestRoundTripAndTraversalRejected() {
        val manifest = TagRecoveryManifest(
            "content://media/external/audio/media/42", 1234L,
            "a".repeat(64), RECOVERY_PREPARED, "original-1.mp3"
        )
        writeRecoveryManifest(tmp.root, manifest)
        assertEquals(
            manifest,
            readRecoveryManifest(recoveryManifestFile(tmp.root, "original-1.mp3"))
        )
        val evilFile = java.io.File(tmp.root, "evil.mp3.manifest")
        evilFile.writeText(
            "uri=content://x\nsize=1\nsha256=${"b".repeat(64)}\n" +
                "phase=$RECOVERY_PREPARED\nbackup=../evil.mp3\n"
        )
        assertEquals(null, readRecoveryManifest(evilFile))
    }
    @Test fun largeFileIsReadInSmallChunks() {
        val big = header.copyOf(20_000_000).also { for (i in 417 until it.size) it[i] = (i % 251).toByte() }
        header.copyInto(big, 417)
        val target = Mem(big.copyOf())
        save(target)
        assertTrue(target.largestRead <= 64 * 1024)
        assertArrayEquals(expected(big), target.data)
    }
    @Test fun reservedHeadersAreRejected() {
        listOf(
            byteArrayOf(-1, -21, -112, 0), byteArrayOf(-1, -5, -16, 0),
            byteArrayOf(-1, -5, -100, 0), header.copyOf(500)
        ).forEach { assertTrue(runCatching { expected(it) }.isFailure) }
    }
}
