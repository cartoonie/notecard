package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/*
 * Vintage: an old office in sepia. Aged paper with film grain and the odd scratch, typewriter type,
 * a typewriter on the home screen that types to you, postage-stamp pins, a ruler for the meter, and
 * a telegraph key that decodes your Morse code as you tap.
 */
object Old {
    val INK = Color.parseColor("#2b2116")
    val BRASS = Color.parseColor("#b07a1e")
    val OXBLOOD = Color.parseColor("#7a2e1f")
    val TYPE: Typeface = Typeface.create("serif-monospace", Typeface.NORMAL)
    val TYPE_BOLD: Typeface = Typeface.create("serif-monospace", Typeface.BOLD)

    val MORSE = mapOf(
        ".-" to 'A', "-..." to 'B', "-.-." to 'C', "-.." to 'D', "." to 'E', "..-." to 'F', "--." to 'G', "...." to 'H',
        ".." to 'I', ".---" to 'J', "-.-" to 'K', ".-.." to 'L', "--" to 'M', "-." to 'N', "---" to 'O', ".--." to 'P',
        "--.-" to 'Q', ".-." to 'R', "..." to 'S', "-" to 'T', "..-" to 'U', "...-" to 'V', ".--" to 'W', "-..-" to 'X',
        "-.--" to 'Y', "--.." to 'Z', "-----" to '0', ".----" to '1', "..---" to '2', "...--" to '3', "....-" to '4',
        "....." to '5', "-...." to '6', "--..." to '7', "---.." to '8', "----." to '9')

    /** What the typewriter types on the home screen. */
    val LINES = listOf("Dear diary, the cat is waiting.", "Memo: hold a card to the phone.", "To whom it may concern: meow.",
        "Notes kept on card. No copies.", "P.S. back up your cards.", "The quick brown cat naps.")

    /** The telegraph's tape, in memory. */
    val tape = StringBuilder()
}

/** Old film over the app: grain, specks of dust and the occasional scratch. Touches go straight through. */
class FilmGrain(ctx: Context) : Ticking(ctx, 83L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private val p = Paint()
    private val rnd = java.util.Random()
    private var vignette: Shader? = null
    private var scratch = -1f

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        vignette = RadialGradient(w / 2f, h / 2f, maxOf(w, h) * 0.75f, Color.TRANSPARENT, C.alpha(Color.parseColor("#5a3d1a"), 0.30f), Shader.TileMode.CLAMP)
    }

    override fun tick(s: Float) {
        if (calm) return
        scratch = if (rnd.nextFloat() < 0.05f) rnd.nextFloat() else -1f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val d = resources.displayMetrics.density
        p.shader = vignette
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        if (calm) return
        for (i in 0 until 50) {
            p.color = C.alpha(if (i % 3 == 0) Color.WHITE else Old.INK, 0.10f + rnd.nextFloat() * 0.12f)
            val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * h; val s = (0.6f + rnd.nextFloat() * 1.4f) * d
            canvas.drawRect(x, y, x + s, y + s, p)
        }
        if (scratch >= 0f) {
            p.color = C.alpha(Old.INK, 0.12f)
            canvas.drawRect(scratch * w, 0f, scratch * w + 0.8f * d, h, p)
        }
    }
}

/** The home screen's typewriter: it types a line, dings, returns the carriage, types the next. */
class Typewriter(ctx: Context) : Ticking(ctx, 40L) {
    var onDing: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Old.TYPE }
    private var line = 0
    private var typed = 0f
    private var pause = 0f
    private var strike = -1f
    private val box = RectF()

    init {
        isClickable = true
        contentDescription = Personality.Say.TYPEWRITER_DESC
        accessibilityDelegate = ButtonRole
    }

    private val text get() = Old.LINES[line % Old.LINES.size]

    override fun performClick(): Boolean {
        super.performClick()
        // a tap is a carriage return: ding, next line
        ding()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    private fun ding() {
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onDing?.invoke()
        line++; typed = 0f; pause = 0.6f
    }

    override fun tick(s: Float) {
        if (pause > 0f) { pause -= s; invalidate(); return }
        val before = typed.toInt()
        typed += s * 11f
        if (typed.toInt() > before && typed.toInt() <= text.length) { strike = 0f; if (typed.toInt() % 3 == 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        if (strike >= 0f) { strike += s; if (strike > 0.08f) strike = -1f }
        if (typed > text.length + 18) { line++; typed = 0f; pause = 0.6f; performHapticFeedback(HapticFeedbackConstants.CONFIRM) }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val n = typed.toInt().coerceAtMost(text.length)
        txt.textSize = 13 * d
        val cw = txt.measureText("M")
        // the paper, sliding left as it types (the carriage)
        val paperW = minOf(w * 0.78f, cw * 34)
        val shift = -n * cw + cw * 8
        val px = w / 2f - paperW / 2f + shift.coerceIn(-paperW * 0.4f, paperW * 0.3f) * 0.6f
        box.set(px, h * 0.04f, px + paperW, h * 0.56f)
        p.color = Color.parseColor("#fbf6ea")
        canvas.drawRect(box, p)
        p.color = C.alpha(Old.INK, 0.12f)
        canvas.drawRect(box.left, box.bottom - 3 * d, box.right, box.bottom, p)
        txt.color = Old.INK
        canvas.drawText(text.substring(0, n), box.left + cw * 1.5f, box.bottom - h * 0.12f, txt)
        // the machine: a dark body, the roller, three rows of round keys
        p.color = Color.parseColor("#26302a")
        canvas.drawRoundRect(w * 0.1f, h * 0.5f, w * 0.9f, h * 0.98f, 10 * d, 10 * d, p)
        p.color = Color.parseColor("#141a16")
        canvas.drawRoundRect(w * 0.12f, h * 0.48f, w * 0.88f, h * 0.56f, 6 * d, 6 * d, p)
        p.color = Old.BRASS
        canvas.drawCircle(w * 0.1f, h * 0.52f, 5 * d, p)
        canvas.drawCircle(w * 0.9f, h * 0.52f, 5 * d, p)
        for (row in 0 until 3) {
            val cols = 10 - row
            for (k in 0 until cols) {
                val x = w * 0.2f + (w * 0.6f) * (k + 0.5f + row * 0.25f) / 10f
                val y = h * (0.66f + row * 0.1f)
                val down = strike >= 0f && (k + row * 3 + n) % 7 == 0
                p.color = Color.parseColor("#e8dcc0")
                canvas.drawCircle(x, y + if (down) 1.5f * d else 0f, 6 * d, p)
                p.color = Old.INK
                canvas.drawCircle(x, y + if (down) 1.5f * d else 0f, 4.6f * d, p)
            }
        }
        p.color = Color.parseColor("#141a16")
        canvas.drawRoundRect(w * 0.32f, h * 0.92f, w * 0.68f, h * 0.95f, 2 * d, 2 * d, p)
    }
}

/** The storage meter as a wooden ruler, inked as far as the card is full. */
class RulerMeter(ctx: Context, private val frac: Float, private val warn: Boolean) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Color.parseColor("#d9b98a")
        canvas.drawRoundRect(0f, 0f, w, h, 2 * d, 2 * d, p)
        val fw = w * frac.coerceIn(0f, 1f)
        p.color = C.alpha(if (warn) Old.OXBLOOD else Old.INK, 0.55f)
        canvas.drawRect(0f, h * 0.55f, fw, h, p)
        p.color = Old.INK
        for (i in 0..40) {
            val x = w * i / 40f
            val tl = if (i % 10 == 0) 0.5f else if (i % 5 == 0) 0.35f else 0.2f
            canvas.drawRect(x, 0f, x + 0.8f * d, h * tl, p)
        }
        p.color = Old.BRASS
        canvas.drawRect(fw - 1.5f * d, 0f, fw + 1.5f * d, h, p)
    }
}

/** A telegraph key: a short press is a dot, a long one a dash. A pause ends a letter. */
class TelegraphKey(ctx: Context) : Ticking(ctx, 40L) {
    var onLetter: ((Char) -> Unit)? = null
    var onSymbols: ((String) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var downAt = -1L
    private var lastUp = 0L
    private val code = StringBuilder()
    private var held = false

    init {
        isClickable = true
        contentDescription = Personality.Say.TELEGRAPH_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean { super.performClick(); add('.'); return true }

    private fun add(c: Char) { code.append(c); lastUp = System.currentTimeMillis(); onSymbols?.invoke(code.toString()) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downAt = e.eventTime; held = true; performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (held) add(if (e.eventTime - downAt < 220) '.' else '-')
                held = false; downAt = -1L
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        invalidate()
        return true
    }

    override fun tick(s: Float) {
        if (!held && code.isNotEmpty() && System.currentTimeMillis() - lastUp > 750) {
            val c = Old.MORSE[code.toString()] ?: '?'
            code.setLength(0)
            onSymbols?.invoke("")
            onLetter?.invoke(c)
        }
        if (held) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        // the wooden base, the brass lever and its knob
        p.color = Color.parseColor("#6b4a2a")
        canvas.drawRoundRect(w * 0.1f, h * 0.62f, w * 0.9f, h * 0.92f, 8 * d, 8 * d, p)
        p.color = Old.BRASS
        val tilt = if (held) 6f else 0f
        canvas.save()
        canvas.rotate(tilt, w * 0.22f, h * 0.55f)
        canvas.drawRoundRect(w * 0.2f, h * 0.5f, w * 0.78f, h * 0.58f, 4 * d, 4 * d, p)
        p.color = Color.parseColor("#1f1a14")
        canvas.drawOval(w * 0.66f, h * 0.32f, w * 0.86f, h * 0.54f, p)
        canvas.restore()
        p.color = Old.BRASS
        canvas.drawCircle(w * 0.22f, h * 0.55f, 7 * d, p)
        // the sounder lamp
        p.color = if (held) Color.parseColor("#ffcf5a") else Color.parseColor("#5a4a30")
        canvas.drawCircle(w * 0.12f, h * 0.2f, 9 * d, p)
    }
}

internal fun MainActivity.openTelegraph() { screen = MainActivity.Screen.TELEGRAPH; render() }
internal fun MainActivity.leaveTelegraph() { Old.tape.setLength(0); screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.telegraphScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveTelegraph() })
    head.addView(screenTitle(Personality.Say.TELEGRAPH.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.TELEGRAPH_SUB, 15f, C.SUBTEXT), lpm(0, 12))
    val paper = card()
    val tape = TextView(this).apply { text = Old.tape.ifEmpty { "_" }; typeface = Old.TYPE_BOLD; textSize = 22f; setTextColor(C.TEXT); letterSpacing = 0.1f }
    val sym = TextView(this).apply { typeface = Old.TYPE; textSize = 18f; setTextColor(Old.OXBLOOD); minHeight = dp(24) }
    paper.addView(tape)
    paper.addView(sym, lpm(4, 0))
    content.addView(paper, lpm(0, 12))
    val key = TelegraphKey(this)
    key.onSymbols = { s -> sym.text = s }
    key.onLetter = { c ->
        Old.tape.append(c)
        if (Old.tape.length > 40) Old.tape.delete(0, Old.tape.length - 40)
        tape.text = Old.tape
        achieve("telegraph")
        if (Old.tape.endsWith("SOS")) achieve("sos")
    }
    content.addView(key, lin(-1, dp(170)))
    val r = row()
    r.addView(Btn(this, "Space", Btn.QUIET).tap { Old.tape.append(' '); tape.text = Old.tape }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    r.addView(Btn(this, Personality.Say.DOODLE_CLEAR, Btn.QUIET).tap { Old.tape.setLength(0); tape.text = "_" }, lin(0, -2, 1f))
    content.addView(r, lpm(8, 16))
    // the code card
    content.addView(label(Personality.Say.MORSE_CARD), lpm(4, 6))
    val chart = card()
    val entries = Old.MORSE.entries.sortedBy { it.value }
    entries.chunked(3).forEach { trio ->
        val line = row()
        trio.forEach { (k, v) -> line.addView(TextView(this).apply { text = "$v  $k"; typeface = Old.TYPE; textSize = 14f; setTextColor(C.TEXT) }, lin(0, -2, 1f)) }
        chart.addView(line, lpm(2, 2))
    }
    content.addView(chart, lpm(0, 24))
}
