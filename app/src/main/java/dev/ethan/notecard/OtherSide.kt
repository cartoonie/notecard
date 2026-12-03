package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/*
 * Other Side: a dark, whimsical storybook with a creepy streak. Faded damask wallpaper, a storybook
 * window on the home screen, a little black cat. Take a pill (tap the bottle) and everything shows
 * its other side for a while: red skies, a dead tree, eyes in the dark. Original drawings and words.
 */
object Other {
    /** When the other side wears off (0 = it isn't showing). */
    var until = 0L
    val flipped: Boolean get() = System.currentTimeMillis() < until
    fun take() { until = System.currentTimeMillis() + 30_000L }
    val BLOOD = Color.parseColor("#8e1b22")
    val GOLD = Color.parseColor("#d9a441")
}

/** Behind the app: faded damask; on the other side, red veins and blinking eyes. */
class Damask(ctx: Context) : Ticking(ctx, 66L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var eyes = FloatArray(0)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val r = java.util.Random(1944)
        eyes = FloatArray(30) { i -> if (i % 3 == 0) r.nextFloat() * w else if (i % 3 == 1) r.nextFloat() * h else r.nextFloat() * 6f }
    }

    override fun tick(s: Float) { if (!calm || Other.flipped) invalidate() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val flip = Other.flipped
        // a damask motif on a grid: a leaf-and-bulb shape, mirrored
        p.color = C.alpha(if (flip) Other.BLOOD else Other.GOLD, if (flip) 0.18f else 0.06f)
        val step = 56 * d
        var y = 0f; var row = 0
        while (y < h + step) {
            var x = if (row % 2 == 0) 0f else step / 2
            while (x < w + step) {
                path.reset()
                path.moveTo(x, y - 18 * d)
                path.cubicTo(x + 14 * d, y - 8 * d, x + 10 * d, y + 10 * d, x, y + 18 * d)
                path.cubicTo(x - 10 * d, y + 10 * d, x - 14 * d, y - 8 * d, x, y - 18 * d)
                canvas.drawPath(path, p)
                canvas.drawCircle(x, y - 22 * d, 3 * d, p)
                x += step
            }
            y += step * 0.8f; row++
        }
        if (flip) {
            p.shader = RadialGradient(w / 2, h / 2, maxOf(w, h) * 0.7f, Color.TRANSPARENT, C.alpha(Other.BLOOD, 0.45f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, p)
            p.shader = null
            for (i in 0 until eyes.size / 3) {
                val open = Math.sin(t * 0.9 + eyes[i * 3 + 2]).toFloat()
                if (open < 0.2f) continue
                val x = eyes[i * 3]; val yy = eyes[i * 3 + 1]
                p.color = C.alpha(Color.parseColor("#ffde59"), 0.8f * open)
                canvas.drawOval(x - 3 * d, yy - 1.6f * d * open, x + 3 * d, yy + 1.6f * d * open, p)
                canvas.drawOval(x + 6 * d, yy - 1.6f * d * open, x + 12 * d, yy + 1.6f * d * open, p)
            }
        }
    }
}

/** The storybook window on the home screen: a moonlit garden, or its other side. */
class StoryWindow(ctx: Context) : Ticking(ctx, 50L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val flip = Other.flipped
        // an arched window
        path.reset()
        path.moveTo(w * 0.12f, h); path.lineTo(w * 0.12f, h * 0.42f)
        path.cubicTo(w * 0.12f, -h * 0.05f, w * 0.88f, -h * 0.05f, w * 0.88f, h * 0.42f)
        path.lineTo(w * 0.88f, h); path.close()
        canvas.save()
        canvas.clipPath(path)
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h,
            if (flip) Color.parseColor("#3a0b10") else Color.parseColor("#1d2a4a"),
            if (flip) Color.parseColor("#8e1b22") else Color.parseColor("#4a4570"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        // the moon
        p.color = if (flip) Color.parseColor("#ff4a3a") else Color.parseColor("#f6ecc8")
        canvas.drawCircle(w * 0.68f, h * 0.26f, h * 0.09f, p)
        // a hill and a tree (bare and crooked on the other side)
        p.color = if (flip) Color.parseColor("#1a0608") else Color.parseColor("#22203a")
        canvas.drawOval(-w * 0.2f, h * 0.7f, w * 1.2f, h * 1.5f, p)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 6 * d
        val sway = Math.sin(t * 0.8).toFloat() * (if (flip) 3f else 1f) * d
        canvas.drawLine(w * 0.3f, h * 0.78f, w * 0.31f + sway, h * 0.42f, p)
        p.strokeWidth = 3 * d
        canvas.drawLine(w * 0.31f + sway, h * 0.5f, w * 0.22f + sway, h * 0.38f, p)
        canvas.drawLine(w * 0.31f + sway, h * 0.56f, w * 0.4f + sway, h * 0.44f, p)
        p.style = Paint.Style.FILL
        if (!flip) {
            p.color = Color.parseColor("#2c3a5a")
            canvas.drawCircle(w * 0.31f + sway, h * 0.38f, 20 * d, p)
            // fireflies
            p.color = C.alpha(Color.parseColor("#ffe27a"), 0.8f)
            for (k in 0 until 6) canvas.drawCircle(w * (0.2f + k * 0.12f) + Math.sin(t + k.toDouble()).toFloat() * 8 * d, h * (0.5f + (k % 3) * 0.08f), 1.6f * d, p)
        } else {
            // things watching from the hill
            p.color = Color.parseColor("#ffde59")
            for (k in 0 until 4) {
                val x = w * (0.45f + k * 0.1f); val y = h * (0.76f - (k % 2) * 0.04f)
                canvas.drawOval(x - 2.5f * d, y - 1.4f * d, x + 2.5f * d, y + 1.4f * d, p)
                canvas.drawOval(x + 4 * d, y - 1.4f * d, x + 9 * d, y + 1.4f * d, p)
            }
        }
        canvas.restore()
        // the frame
        p.style = Paint.Style.STROKE; p.strokeWidth = 4 * d; p.color = Color.parseColor("#5a3e2a")
        canvas.drawPath(path, p)
        p.strokeWidth = 2 * d
        canvas.drawLine(w * 0.5f, h * 0.02f, w * 0.5f, h, p)
        canvas.drawLine(w * 0.12f, h * 0.5f, w * 0.88f, h * 0.5f, p)
        p.style = Paint.Style.FILL
    }
}

/** A medicine bottle with a label. Tap it to see the other side for thirty seconds. */
class PillBottle(ctx: Context) : View(ctx) {
    var onTake: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        contentDescription = Personality.Say.PILL_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        Other.take()
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onTake?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Color.parseColor("#e8e0d0")
        canvas.drawRoundRect(w * 0.28f, h * 0.05f, w * 0.72f, h * 0.22f, 3 * d, 3 * d, p)
        p.color = Color.parseColor("#c77a2a")
        canvas.drawRoundRect(w * 0.22f, h * 0.2f, w * 0.78f, h * 0.95f, 8 * d, 8 * d, p)
        p.color = Color.parseColor("#f4ecd8")
        canvas.drawRect(w * 0.22f, h * 0.42f, w * 0.78f, h * 0.75f, p)
        p.color = Other.BLOOD
        canvas.drawRect(w * 0.3f, h * 0.5f, w * 0.7f, h * 0.53f, p)
        canvas.drawRect(w * 0.3f, h * 0.6f, w * 0.6f, h * 0.63f, p)
        p.color = C.alpha(Color.WHITE, 0.3f)
        canvas.drawRect(w * 0.27f, h * 0.24f, w * 0.33f, h * 0.9f, p)
    }
}

/** The storage meter as a blister strip of capsules. */
class BlisterMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Color.parseColor("#9a9aa6")
        canvas.drawRoundRect(0f, 0f, w, h, 3 * d, 3 * d, p)
        val n = 12; val cw = w / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            val x = i * cw
            p.color = if (i < lit) (if (i % 2 == 0) Other.BLOOD else Color.parseColor("#f4ecd8")) else C.alpha(Color.WHITE, 0.25f)
            canvas.drawRoundRect(x + cw * 0.15f, h * 0.2f, x + cw * 0.85f, h * 0.8f, h * 0.3f, h * 0.3f, p)
        }
    }
}
