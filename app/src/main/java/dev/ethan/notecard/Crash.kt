package dev.ethan.notecard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.system.exitProcess

/**
 * If NoteCard crashes, show what went wrong instead of just closing, so it can be screenshotted
 * or copied and reported. The report holds only the error's type and where in the code it
 * happened, plus the phone model and versions: never exception messages, which could contain
 * note text. Nothing is saved to storage.
 */
object CrashCatcher {
    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                app.startActivity(Intent(app, CrashActivity::class.java)
                    .putExtra("report", report(app, thread, e))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                android.os.Process.killProcess(android.os.Process.myPid())
                exitProcess(10)
            } catch (t: Throwable) {
                previous?.uncaughtException(thread, e)
            }
        }
    }

    private fun report(c: Context, thread: Thread, e: Throwable): String {
        val v = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName } catch (x: Exception) { "?" }
        val sb = StringBuilder()
        sb.append("NoteCard ").append(v).append('\n')
        sb.append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            .append(" · Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
        sb.append("Thread: ").append(thread.name).append("\n\n")
        var cause: Throwable? = e
        var depth = 0
        while (cause != null && depth < 5) {
            if (depth > 0) sb.append("\nCaused by: ")
            sb.append(cause.javaClass.name).append('\n')
            for (f in cause.stackTrace.take(18)) sb.append("  at ").append(f.toString()).append('\n')
            cause = cause.cause
            depth++
        }
        return sb.toString()
    }
}

/** The "NoteCard crashed" screen. Runs in its own process so the crash can't take it down too. */
class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = intent.getStringExtra("report") ?: "No details."
        val d = resources.displayMetrics.density
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (48 * d).toInt(), (20 * d).toInt(), (24 * d).toInt())
            setBackgroundColor(Color.parseColor("#100c1c"))
        }
        col.addView(TextView(this).apply {
            text = "NoteCard crashed"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#ece8f8"))
        })
        col.addView(TextView(this).apply {
            text = "Sorry about that. Your notes are safe on your card. Please screenshot this or tap Copy and send it to whoever gave you the app."
            textSize = 15f
            setTextColor(Color.parseColor("#a79fc4"))
            setPadding(0, (8 * d).toInt(), 0, (16 * d).toInt())
        })
        val body = TextView(this).apply {
            text = report
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#ece8f8"))
            setTextIsSelectable(true)
        }
        col.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(Button(this).apply {
            text = "Copy"
            setOnClickListener {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("NoteCard crash", report))
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        buttons.addView(Button(this).apply {
            text = "Open NoteCard"
            setOnClickListener {
                startActivity(Intent(this@CrashActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(buttons)
        setContentView(col)
    }
}
