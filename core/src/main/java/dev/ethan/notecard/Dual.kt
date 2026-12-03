package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/*
 * Dual Screen: a silver two-screen handheld from the mid-2000s. Pixel art on the "top screen"
 * (a pixel cat, clouds, hills and a pixel clock), a hinge, and the app as the touch screen below.
 * Plus a doodle pad for the stylus. Original pixel art; no console's names, logos or sounds.
 */
object Dual {
    val BEZEL = Color.parseColor("#3b404a")
    val EDGE = Color.parseColor("#a7afbd")

    fun panel(ctx: Context, color: Int, rDp: Int): Drawable? =
        if (color == C.SURFACE) ctx.flat(color, 3, EDGE, 2) else null

    /** A 3x5 pixel font for the clock: digits and a colon. */
    private val DIGITS = mapOf(
        '0' to "111101101101111", '1' to "010110010010111", '2' to "111001111100111", '3' to "111001111001111",
        '4' to "101101111001001", '5' to "111100111001111", '6' to "111100111101111", '7' to "111001010010010",
        '8' to "111101111101111", '9' to "111101111001111", ':' to "000010000010000")

    fun pixelText(canvas: Canvas, s: String, x: Float, y: Float, px: Float, p: Paint) {
        var cx = x
        for (ch in s) {
            val g = DIGITS[ch] ?: continue
            for (i in 0 until 15) if (g[i] == '1') canvas.drawRect(cx + (i % 3) * px, y + (i / 3) * px, cx + (i % 3 + 1) * px, y + (i / 3 + 1) * px, p)
            cx += 4 * px
        }
    }

    /** The cat sprite, 12 wide. k black, e eye, w white, p pink, . clear. */
    val CAT = listOf(
        ".k........k.",
        ".kk......kk.",
        ".kkk....kkk.",
        ".kkkkkkkkkk.",
        "kkweekkweekk",
        "kkkeekkeekkk",
        "kkkkkppkkkkk",
        ".kkkkkkkkkk.",
        "..kkkkkkkk..",
        ".kk.kkkk.kk."
    )

    /** Doodles sent this session (in memory only). */
    val sent = ArrayList<Bitmap>()
}

/** The top screen: a little pixel world with the cat in it. Tap the cat to poke it; hold to pet it. */
class TopScreen(ctx: Context) : Ticking(ctx, 100L) {
    var onPoke: (() -> Unit)? = null
    var onPet: (() -> Unit)? = null
    private val p = Paint()
    private var hearts = -1f
    private var blink = 0f
    private val rnd = java.util.Random()
    private var downAt = 0L

    init {
        isClickable = true
        contentDescription = Personality.Say.TOP_SCREEN_DESC
        accessibilityDelegate = ButtonRole
    }

    private val px get() = (width - bezel * 2) / 96f
    private val bezel get() = 8 * resources.displayMetrics.density

    override fun performClick(): Boolean {
        super.performClick()
        hearts = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onPoke?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> downAt = e.eventTime
            MotionEvent.ACTION_UP -> if (e.eventTime - downAt > 600) { hearts = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onPet?.invoke() } else performClick()
        }
        return true
    }

    override fun tick(s: Float) {
        if (hearts >= 0f) { hearts += s; if (hearts > 1.5f) hearts = -1f }
        blink -= s
        if (blink < -4f - rnd.nextFloat() * 3f) blink = 0.2f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val b = bezel
        val px = px
        // the bezel and a power light
        p.color = Dual.BEZEL
        canvas.drawRoundRect(0f, 0f, w, h, b, b, p)
        p.color = Color.parseColor("#4cff6a")
        canvas.drawCircle(w - b * 0.5f, b * 0.5f, b * 0.18f, p)
        val sx = b; val sy = b
        val sh = h - 2 * b
        fun r(x: Int, y: Int, ww: Int, hh: Int, c: Int) { p.color = c; canvas.drawRect(sx + x * px, sy + y * px, sx + (x + ww) * px, sy + (y + hh) * px, p) }
        val rows = (sh / px).toInt()
        // sky in bands
        val bands = intArrayOf(Color.parseColor("#7ec8f8"), Color.parseColor("#97d3fa"), Color.parseColor("#b3e0fc"), Color.parseColor("#cfebfd"))
        for (k in 0 until 4) r(0, k * rows / 6, 96, rows / 6 + 1, bands[k])
        r(0, 4 * rows / 6, 96, rows, bands[3])
        // clouds drifting
        for (k in 0 until 3) {
            val cx = ((t * (1.5f + k) + k * 37).toInt() % 116) - 20
            val cy = 4 + k * 6
            r(cx, cy + 1, 12, 3, Color.WHITE); r(cx + 2, cy, 7, 1, Color.WHITE); r(cx + 3, cy + 4, 6, 1, Color.parseColor("#e3f2fd"))
        }
        // hills
        val hill = rows - 12
        for (x in 0 until 96) {
            val hh = (4 + 3 * Math.sin(x / 9.0) + 2 * Math.sin(x / 4.0 + 1)).toInt()
            r(x, hill - hh, 1, rows, if (x % 2 == 0) Color.parseColor("#58b847") else Color.parseColor("#52b042"))
        }
        r(0, hill + 2, 96, rows, Color.parseColor("#3e9a35"))
        // the clock
        val now = java.time.LocalTime.now()
        p.color = Color.parseColor("#1d3a5a")
        Dual.pixelText(canvas, "%02d:%02d".format(now.hour, now.minute), sx + 4 * px, sy + 4 * px, px, p)
        p.color = Color.WHITE
        Dual.pixelText(canvas, "%02d:%02d".format(now.hour, now.minute), sx + 3 * px, sy + 3 * px, px, p)
        // the cat, sitting on the hill, tail swishing
        val catX = 42; val catY = hill - 12
        val eye = if (blink > 0f) Color.BLACK else C.GEM
        for ((y, line) in Dual.CAT.withIndex()) for ((x, ch) in line.withIndex()) {
            val c = when (ch) { 'k' -> Color.parseColor("#14161b"); 'e' -> eye; 'w' -> if (blink > 0f) Color.BLACK else Color.WHITE; 'p' -> Color.parseColor("#ff8fb1"); else -> continue }
            r(catX + x, catY + y, 1, 1, c)
        }
        val swish = if ((t * 2).toInt() % 2 == 0) 0 else 1
        r(catX + 12, catY + 6 - swish, 1, 3, Color.parseColor("#14161b")); r(catX + 13, catY + 4 - swish, 1, 3, Color.parseColor("#14161b"))
        if (hearts >= 0f) {
            val hy = catY - 4 - (hearts * 6).toInt()
            for ((dx, row) in listOf(0 to "0101", 0 to "1111", 0 to "0110").withIndex()) for ((x, ch) in row.second.withIndex()) if (ch == '1') r(catX + 4 + x, hy + dx, 1, 1, Color.parseColor("#ff4f7a"))
        }
    }
}

/** The hinge between the two screens. */
class Hinge(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Dual.EDGE
        canvas.drawRoundRect(w * 0.08f, h * 0.3f, w * 0.92f, h * 0.7f, h, h, p)
        p.color = Color.parseColor("#c9cfd9")
        canvas.drawRoundRect(w * 0.06f, h * 0.15f, w * 0.2f, h * 0.85f, h, h, p)
        canvas.drawRoundRect(w * 0.8f, h * 0.15f, w * 0.94f, h * 0.85f, h, h, p)
    }
}

/** The storage meter as square pixels in a row, like a battery light. */
class PixelMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val n = 16
        val g = 2 * d
        val s = (width - g * (n - 1)) / n
        val lit = Math.round(frac.coerceIn(0f, 1f) * n)
        for (i in 0 until n) {
            val x = i * (s + g)
            p.color = Dual.BEZEL
            canvas.drawRect(x, 0f, x + s, height.toFloat(), p)
            p.color = if (i < lit) (if (frac >= 0.8f) C.RED else C.GEM) else Color.parseColor("#e3e7ee")
            canvas.drawRect(x + d, d, x + s - d, height - d, p)
        }
    }
}

/** A sheet of lined paper to draw on with your finger (or a stylus). */
class DoodlePad(ctx: Context) : View(ctx) {
    var eraser = false
    private var bmp: Bitmap? = null
    private var cv: Canvas? = null
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val lines = Paint()
    private val path = Path()
    private var lx = 0f
    private var ly = 0f
    var drawn = false
        private set

    init {
        contentDescription = Personality.Say.DOODLE_DESC
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { cv = Canvas(it) }
        clear()
    }

    fun clear() {
        val c = cv ?: return
        val d = resources.displayMetrics.density
        c.drawColor(Color.WHITE)
        lines.color = Color.parseColor("#cfe0f5")
        var y = 22 * d
        while (y < height) { c.drawRect(0f, y, width.toFloat(), y + d, lines); y += 22 * d }
        drawn = false
        invalidate()
    }

    /** A copy of the drawing, for the chat log. */
    fun snapshot(): Bitmap? = bmp?.copy(Bitmap.Config.ARGB_8888, false)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        val c = cv ?: return true
        pen.color = if (eraser) Color.WHITE else Color.parseColor("#1d2129")
        pen.strokeWidth = (if (eraser) 18f else 3.5f) * d
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y; parent?.requestDisallowInterceptTouchEvent(true); c.drawPoint(e.x, e.y, pen) }
            MotionEvent.ACTION_MOVE -> {
                path.reset(); path.moveTo(lx, ly); path.quadTo(lx, ly, (lx + e.x) / 2f, (ly + e.y) / 2f); path.lineTo(e.x, e.y)
                c.drawPath(path, pen)
                lx = e.x; ly = e.y
                if (!eraser) drawn = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) { bmp?.let { canvas.drawBitmap(it, 0f, 0f, null) } }
}

/** The home screen's top half: the pixel world, then the hinge. */
internal fun MainActivity.topScreen(): View {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val top = TopScreen(this)
    top.onPoke = { achieve("poke") }
    top.onPet = { petted() }
    box.addView(top, lin(-1, dp(196)))
    box.addView(Hinge(this), lin(-1, dp(16)).apply { setMargins(0, dp(4), 0, dp(4)) })
    return box
}

internal fun MainActivity.openDoodle() { screen = MainActivity.Screen.DOODLE; render() }
internal fun MainActivity.leaveDoodle() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.doodleScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveDoodle() })
    head.addView(screenTitle(Personality.Say.DOODLE.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.DOODLE_SUB, 15f, C.SUBTEXT), lpm(0, 12))
    // the chat log: what you've sent this session
    val log = card(pad = 8)
    if (Dual.sent.isEmpty()) log.addView(caption(Personality.Say.DOODLE_EMPTY).apply { setPadding(dp(8), dp(8), dp(8), dp(8)) })
    for (b in Dual.sent.takeLast(6)) {
        log.addView(ImageView(this).apply {
            setImageBitmap(b)
            adjustViewBounds = true
            background = flat(Color.WHITE, 3, Dual.EDGE, 1)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lpm(4, 4))
    }
    content.addView(log, lpm(0, 12))
    val pad = DoodlePad(this)
    val frame = FrameLayout(this).apply { background = flat(Dual.BEZEL, 6); setPadding(dp(6), dp(6), dp(6), dp(6)) }
    frame.addView(pad, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 10).apply { height = dp(230) })
    val tools = row()
    tools.addView(Btn(this, "✎", Btn.QUIET).tap { pad.eraser = false }.apply { contentDescription = "Pen" }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    tools.addView(Btn(this, "⌫", Btn.QUIET).tap { pad.eraser = true }.apply { contentDescription = "Eraser" }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    tools.addView(Btn(this, Personality.Say.DOODLE_CLEAR, Btn.QUIET).tap { pad.clear() }, lin(0, -2, 1f))
    content.addView(tools, lpm(0, 8))
    content.addView(Btn(this, Personality.Say.DOODLE_SEND, Btn.PRIMARY).tap {
        if (!pad.drawn) { snack(Personality.Say.DOODLE_BLANK); return@tap }
        pad.snapshot()?.let { Dual.sent.add(it); if (Dual.sent.size > 12) Dual.sent.removeAt(0) }
        achieve("doodle")
        if (Achievements.bump(this, "doodles") >= 10) achieve("doodle10")
        render()
    }, lpm(0, 24))
}
