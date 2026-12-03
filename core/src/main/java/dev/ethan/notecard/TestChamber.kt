package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Test Chamber: a spotless white testing facility run by a polite, passive-aggressive computer.
 * White wall panels, a chamber number sign, a pair of portals on the home screen that a ball falls
 * through forever, and a test where you drag a box onto a button. Original drawings and lines.
 */
object Lab {
    val BLUE = Color.parseColor("#2f8cff")
    val ORANGE = Color.parseColor("#ff8a1f")
    val WALL = Color.parseColor("#f6f8f9")
    var chamber = 1

    /** The facility's announcements, in its own words. */
    val LINES = listOf(
        "Your notes have been saved. Statistically, that makes you above average.",
        "Please hold the card still. Movement has been noted in your file.",
        "Well done. That was almost impressive.",
        "Remember: the card is the only copy. No pressure.",
        "You are doing great. This message plays for everyone.",
        "Testing will resume shortly. It never really stopped.")
}

/** Behind the app: white wall panels with thin seams. */
class LabWall(ctx: Context) : View(ctx) {
    private val p = Paint()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val s = 64 * d
        p.color = Color.parseColor("#dfe4e8")
        var x = 0f; while (x < w) { canvas.drawRect(x, 0f, x + d, h, p); x += s }
        var y = 0f; while (y < h) { canvas.drawRect(0f, y, w, y + d, p); y += s }
        p.color = Color.parseColor("#e9edf0")
        var k = 0
        y = 0f
        while (y < h) { x = 0f; while (x < w) { if ((k++ * 7) % 5 == 0) canvas.drawRect(x + d, y + d, x + s, y + s, p); x += s }; y += s }
    }
}

/** Two portals on the home screen. A ball drops into one and falls out of the other, forever. Tap to swap them. */
class PortalPair(ctx: Context) : Ticking(ctx) {
    var onSwap: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var y = 0f
    private var swapped = false

    init {
        isClickable = true
        contentDescription = Personality.Say.PORTAL_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        swapped = !swapped
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onSwap?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun tick(s: Float) {
        y += s * 1.4f
        if (y > 1f) y -= 1f
        invalidate()
    }

    private fun portal(canvas: Canvas, cx: Float, cy: Float, rx: Float, ry: Float, c: Int) {
        p.color = C.alpha(c, 0.25f)
        canvas.drawOval(cx - rx * 1.3f, cy - ry * 1.5f, cx + rx * 1.3f, cy + ry * 1.5f, p)
        p.color = c
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, p)
        p.color = Color.parseColor("#0d1a26")
        canvas.drawOval(cx - rx * 0.8f, cy - ry * 0.7f, cx + rx * 0.8f, cy + ry * 0.7f, p)
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val top = if (swapped) Lab.ORANGE else Lab.BLUE
        val bot = if (swapped) Lab.BLUE else Lab.ORANGE
        // floor portal below, ceiling portal above
        portal(canvas, w * 0.5f, h * 0.9f, w * 0.18f, h * 0.05f, bot)
        portal(canvas, w * 0.5f, h * 0.08f, w * 0.18f, h * 0.05f, top)
        // the ball falling from the top portal down into the bottom one
        val by = h * 0.08f + (h * 0.82f) * (y * y)
        p.color = Color.parseColor("#c9d2da")
        canvas.drawCircle(w * 0.5f, by, 9 * d, p)
        p.color = C.alpha(Color.WHITE, 0.8f)
        canvas.drawCircle(w * 0.5f - 3 * d, by - 3 * d, 3 * d, p)
    }
}

/** The test: drag the box onto the button to open the door. */
class TestRoom(ctx: Context) : Ticking(ctx) {
    var onPass: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private var bx = 0.2f
    private var by = 0.35f
    private var dragging = false
    private var open = 0f
    private var passed = false
    private val rnd = java.util.Random()
    private val box = RectF()

    init {
        isClickable = true
        contentDescription = Personality.Say.TEST_DESC
        accessibilityDelegate = ButtonRole
    }

    private val btnX get() = 0.62f
    private val btnY get() = 0.82f

    private fun reset() { bx = 0.1f + rnd.nextFloat() * 0.3f; by = 0.2f + rnd.nextFloat() * 0.3f; open = 0f; passed = false }

    /** TalkBack: one double-tap moves the box onto the button. */
    override fun performClick(): Boolean { super.performClick(); bx = btnX; by = btnY - 0.08f; check(); return true }

    private fun check() {
        if (!passed && Math.abs(bx - btnX) < 0.09f && Math.abs(by - (btnY - 0.08f)) < 0.1f) {
            passed = true
            performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            postDelayed({ Lab.chamber++; onPass?.invoke(); reset(); invalidate() }, 1300)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val w = width.toFloat(); val h = height.toFloat()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = Math.abs(e.x / w - bx) < 0.12f && Math.abs(e.y / h - by) < 0.12f
                if (dragging) parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> if (dragging && !passed) { bx = (e.x / w).coerceIn(0.08f, 0.92f); by = (e.y / h).coerceIn(0.1f, btnY - 0.08f) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) { dragging = false; parent?.requestDisallowInterceptTouchEvent(false); check() }
            }
        }
        invalidate()
        return true
    }

    override fun tick(s: Float) {
        if (passed) open = minOf(1f, open + s * 1.5f)
        else if (!dragging && by < btnY - 0.08f) by = minOf(btnY - 0.08f, by + s * 0.9f)   // boxes fall
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        canvas.drawColor(Lab.WALL)
        p.color = Color.parseColor("#c9d0d6")
        canvas.drawRect(0f, h * 0.84f, w, h, p)
        // the chamber sign
        txt.textSize = 28 * d; txt.color = Color.parseColor("#1c2328")
        canvas.drawText("%02d".format(Lab.chamber), w * 0.14f, h * 0.16f, txt)
        // the door: two halves sliding apart
        val dx = w * 0.86f
        p.color = Color.parseColor("#3d4850")
        canvas.drawRect(dx - 26 * d, h * 0.5f, dx + 26 * d, h * 0.84f, p)
        p.color = Color.parseColor("#e3e8ec")
        val gap = 24 * d * open
        canvas.drawRect(dx - 24 * d, h * 0.52f, dx - gap, h * 0.84f, p)
        canvas.drawRect(dx + gap, h * 0.52f, dx + 24 * d, h * 0.84f, p)
        p.color = if (passed) Lab.BLUE else Lab.ORANGE
        canvas.drawRect(dx - 24 * d, h * 0.48f, dx + 24 * d, h * 0.5f, p)
        // the button
        val cx = w * btnX
        p.color = Color.parseColor("#3d4850")
        canvas.drawOval(cx - 34 * d, h * btnY - 6 * d, cx + 34 * d, h * btnY + 6 * d, p)
        p.color = if (passed) Lab.BLUE else Color.parseColor("#d6332a")
        canvas.drawOval(cx - 26 * d, h * btnY - (if (passed) 2 else 6) * d, cx + 26 * d, h * btnY + 2 * d, p)
        // the box
        val s = 22 * d
        val x = w * bx; val y = h * by
        box.set(x - s, y - s, x + s, y + s)
        p.color = Color.parseColor("#a9b3bc")
        canvas.drawRoundRect(box, 4 * d, 4 * d, p)
        p.color = Color.parseColor("#7d8892")
        canvas.drawRect(x - s * 0.55f, y - s * 0.55f, x + s * 0.55f, y + s * 0.55f, p)
        p.color = Lab.ORANGE
        for ((ox, oy) in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) canvas.drawRect(x + ox * s * 0.75f - 3 * d, y + oy * s * 0.75f - 3 * d, x + ox * s * 0.75f + 3 * d, y + oy * s * 0.75f + 3 * d, p)
    }
}

internal fun MainActivity.openTest() { screen = MainActivity.Screen.TEST; render() }
internal fun MainActivity.leaveTest() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.testScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveTest() })
    head.addView(screenTitle(Personality.Say.TEST.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.TEST_SUB, 15f, C.SUBTEXT), lpm(0, 12))
    val voice = tv("“${Lab.LINES[Lab.chamber % Lab.LINES.size]}”", 14f, C.TEXT_MUTED).apply { setTypeface(typeface, Typeface.ITALIC) }
    val room = TestRoom(this)
    room.onPass = {
        achieve("test_passed")
        if (Lab.chamber > 10) achieve("chamber10")
        voice.text = "“${Lab.LINES[Lab.chamber % Lab.LINES.size]}”"
    }
    val frame = FrameLayout(this).apply { background = shape(C.SURFACE, T.R_CARD); clipToOutline = true }
    frame.addView(room, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 12).apply { height = dp(340) })
    content.addView(voice, lpm(0, 24))
}

/** The storage meter as a row of indicator lights, blue to orange. */
class LabMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val n = 14; val g = 4 * d
        val s = (width - g * (n - 1)) / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            val x = i * (s + g)
            p.color = if (i < lit) (if (frac >= 0.8f) Lab.ORANGE else Lab.BLUE) else Color.parseColor("#dde3e8")
            canvas.drawRoundRect(x, 0f, x + s, height.toFloat(), s / 2, s / 2, p)
        }
    }
}
