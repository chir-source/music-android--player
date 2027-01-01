package com.localwave.player

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local crash capture (2.0.27 diagnostic). No network, no automatic
 * sending: a crash is written to private storage, and the next launch
 * shows a plain native screen (no Compose, so it opens even if the
 * main UI crashes every time) with Send log / Copy log buttons.
 */
object CrashLog {
    private const val CRASH_FILE = "crash-log.txt"
    private const val CRUMB_FILE = "crash-breadcrumb.txt"
    @Volatile private var installed = false

    fun crashFile(context: Context): File = File(context.filesDir, CRASH_FILE)
    fun hasPendingCrash(context: Context): Boolean =
        runCatching { crashFile(context).let { it.exists() && it.length() > 0 } }
            .getOrDefault(false)

    fun read(context: Context): String =
        runCatching { crashFile(context).readText().take(60_000) }
            .getOrDefault("(crash log could not be read)")

    fun clear(context: Context) {
        runCatching { crashFile(context).delete() }
    }

    /** Stage marker, overwritten each launch; included in a crash. */
    fun breadcrumb(context: Context, stage: String) {
        runCatching {
            val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(Date())
            File(context.filesDir, CRUMB_FILE)
                .appendText("$stamp  $stage\n")
        }
    }

    fun resetBreadcrumbs(context: Context) {
        runCatching { File(context.filesDir, CRUMB_FILE).delete() }
    }

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val version = runCatching {
                    val info = appContext.packageManager
                        .getPackageInfo(appContext.packageName, 0)
                    val code = if (Build.VERSION.SDK_INT >= 28)
                        info.longVersionCode else @Suppress("DEPRECATION")
                        info.versionCode.toLong()
                    "${info.versionName} ($code)"
                }.getOrDefault("unknown")
                val crumbs = runCatching {
                    File(appContext.filesDir, CRUMB_FILE).readText()
                }.getOrDefault("(none)")
                val stamp = SimpleDateFormat(
                    "yyyy-MM-dd HH:mm:ss", Locale.US
                ).format(Date())
                crashFile(appContext).writeText(
                    "Music crash log\n" +
                        "Time: $stamp\n" +
                        "App version: $version\n" +
                        "Android: ${Build.VERSION.RELEASE} " +
                        "(SDK ${Build.VERSION.SDK_INT})\n" +
                        "Device: ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                        "Thread: ${thread.name}\n\n" +
                        "Stages reached this launch:\n$crumbs\n" +
                        "Error:\n$sw\n"
                )
            }
            // Let Android finish the crash normally afterwards.
            if (previous != null) previous.uncaughtException(thread, error)
            else android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}

class MusicApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.resetBreadcrumbs(this)
        CrashLog.install(this)
        CrashLog.breadcrumb(this, "application started")
    }
}

/**
 * Plain native screen shown on the launch after a crash. Deliberately
 * no Compose / ViewModel / database, so it opens even when the main
 * screen crashes on every launch.
 */
class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val log = CrashLog.read(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(TextView(this).apply {
            text = "Music crashed last time"
            textSize = 22f
        })
        root.addView(TextView(this).apply {
            text = "Please tap Send log and send it to Muse " +
                "(for example on WhatsApp) so the crash can be repaired. " +
                "The log has only the error, app version and phone model."
            textSize = 15f
            setPadding(0, 24, 0, 24)
        })
        fun action(label: String, block: () -> Unit) {
            root.addView(Button(this).apply {
                text = label
                setOnClickListener { block() }
            })
        }
        action("Send log") {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Music crash log")
                putExtra(Intent.EXTRA_TEXT, log)
            }
            runCatching {
                startActivity(Intent.createChooser(send, "Send crash log"))
            }.onFailure {
                Toast.makeText(
                    this, "No app found to send the log",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        action("Copy log") {
            val clipboard = getSystemService(
                ClipboardManager::class.java
            )
            clipboard?.setPrimaryClip(
                ClipData.newPlainText("Music crash log", log)
            )
            Toast.makeText(this, "Crash log copied", Toast.LENGTH_SHORT)
                .show()
        }
        action("Delete log and open Music") {
            CrashLog.clear(this)
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_CLEAR_SAVED_STATE, true)
            )
            finish()
        }
        action("Close") { finish() }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(TextView(this@CrashReportActivity).apply {
                text = log
                textSize = 11f
                setTextIsSelectable(true)
                setPadding(0, 32, 0, 32)
            })
        }
        root.addView(scroll)
        setContentView(root)
    }
}
