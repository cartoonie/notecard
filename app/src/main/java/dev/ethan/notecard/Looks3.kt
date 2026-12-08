package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/* The Looks themes, part three: how their panels are framed, the little scenes that drift by
 * under the greeting and the notes, and a tiny synthesiser for the screens that make sound. */

private fun col(hex: String) = Color.parseColor(hex)

// =================================================================== panels

/** A panel: a fill, and a border that can be a gradient, dashed, glowing or cut at the corners. */
class Frame(private val d: Float, private val fill: Int, private val border: IntArray, private val strokeDp: Float,
            private val radiusDp: Float, private val chamfer: Boolean, private val dashed: Boolean, private val glow: Boolean,
            private val checker: Boolean = false) : Drawable() {
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = strokeDp * d
        if (dashed) pathEffect = DashPathEffect(floatArrayOf(6 * d, 4 * d), 0f) }
    private val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = strokeDp * d * 4 }
    /** A second colour in squares over the border, for a two-tone checkered edge. */
    private val checkP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = strokeDp * d
        pathEffect = DashPathEffect(floatArrayOf(strokeDp * d * 1.6f, strokeDp * d * 1.6f), 0f) }
    private val path = Path()
    private val rect = RectF()

    override fun onBoundsChange(b: android.graphics.Rect) {
        val inset = strokeDp * d * (if (glow) 2.2f else 0.5f)
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        path.reset()
        if (chamfer) {
            val c = minOf(maxOf(radiusDp, 10f) * d, rect.height() / 3, rect.width() / 3)
            path.moveTo(rect.left + c, rect.top); path.lineTo(rect.right - c, rect.top); path.lineTo(rect.right, rect.top + c)
            path.lineTo(rect.right, rect.bottom - c); path.lineTo(rect.right - c, rect.bottom); path.lineTo(rect.left + c, rect.bottom)
            path.lineTo(rect.left, rect.bottom - c); path.lineTo(rect.left, rect.top + c); path.close()
        } else path.addRoundRect(rect, radiusDp * d, radiusDp * d, Path.Direction.CW)
        lineP.shader = if (border.size > 1) LinearGradient(rect.left, rect.top, rect.right, rect.bottom, border, null, Shader.TileMode.CLAMP) else null
        lineP.color = border[0]
        glowP.shader = if (border.size > 1) LinearGradient(rect.left, rect.top, rect.right, rect.bottom, border.map { C.alpha(it, 0.18f) }.toIntArray(), null, Shader.TileMode.CLAMP) else null
        glowP.color = C.alpha(border[0], 0.18f)
        checkP.color = border.getOrElse(1) { border[0] }
    }

    override fun draw(canvas: Canvas) {
        if (glow) canvas.drawPath(path, glowP)
        canvas.drawPath(path, fillP)
        if (checker) { lineP.shader = null; lineP.color = border[0] }
        canvas.drawPath(path, lineP)
        if (checker) canvas.drawPath(path, checkP)
    }
    override fun setAlpha(alpha: Int) { fillP.alpha = alpha; lineP.alpha = alpha; checkP.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { fillP.colorFilter = cf; lineP.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

// =================================================================== the drifting scenes

/**
 * Something that crosses the screen now and then, like the submarine in Merseybeat. Tap it as it
 * passes and it does its thing; [onTap] runs (that's where the achievement goes).
 */
abstract class Cruiser(ctx: Context, desc: String, private val period: Float = 16f, private val travel: Float = 12f,
                       private val reach: Float = 36f, private val rtl: Boolean = false) : Ticking(ctx) {
    var onTap: (() -> Unit)? = null
    protected val p = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val path = Path()
    /** 0 to 1 after a tap, -1 otherwise. */
    protected var react = -1f
    private var pos = period - travel * 0.85f
    protected val d: Float get() = resources.displayMetrics.density

    init { isClickable = true; contentDescription = desc; accessibilityDelegate = ButtonRole }

    private fun xNow(): Float {
        val f = ((pos % period) / travel).coerceAtMost(1.3f)
        val x = -60 * d + (width + 120 * d) * f
        return if (rtl) width - x else x
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (react < 0f) { react = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onTap?.invoke() }
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) { val x = xNow(); if (e.x in x - reach * d..x + reach * d) performClick() }
        return true
    }

    override fun tick(s: Float) {
        pos += s * (if (react >= 0f) 0.5f else 1f)
        if (react >= 0f) { react += s / 1.6f; if (react > 1f) react = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        ground(canvas)
        val x = xNow()
        if (x < -80 * d || x > width + 80 * d) return
        draw(canvas, x, height / 2f, react)
    }

    /** Anything that stays put (a counter, a lake), drawn first. */
    protected open fun ground(canvas: Canvas) {}
    protected abstract fun draw(canvas: Canvas, x: Float, y: Float, r: Float)
    protected fun dir() = if (rtl) -1f else 1f
}

/** Geode: a crystal cluster floating by. Tap and it rings. */
class ShardDrift(ctx: Context) : Cruiser(ctx, "A floating crystal. Tap it to make it ring.", 15f, 11f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val bob = sin(t * 2f) * 5 * d
        val cy = y + bob
        if (r >= 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d
            for (k in 0..2) { val rr = (r * 60 + k * 14) * d; p.color = C.alpha(col("#b77cff"), (1f - r) * (0.7f - k * 0.2f)); canvas.drawCircle(x, cy, rr, p) }
            p.style = Paint.Style.FILL
        }
        p.shader = RadialGradient(x, cy, 30 * d, C.alpha(col("#b77cff"), 0.35f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, cy, 30 * d, p); p.shader = null
        val shards = arrayOf(floatArrayOf(0f, 22f, 6f), floatArrayOf(-9f, 15f, 5f), floatArrayOf(9f, 17f, 5f), floatArrayOf(-15f, 9f, 4f), floatArrayOf(15f, 10f, 4f))
        val tilt = sin(t * 1.3f) * 0.08f
        shards.forEachIndexed { i, s ->
            val bx = x + s[0] * d; val by = cy + 10 * d
            val ang = tilt + s[0] * 0.03f
            val tx = bx + sin(ang) * s[1] * d; val ty = by - cos(ang) * s[1] * d
            path.reset(); path.moveTo(bx - s[2] * d, by); path.lineTo(bx - s[2] * d * 0.8f, by - s[1] * d * 0.65f); path.lineTo(tx, ty)
            path.lineTo(bx + s[2] * d * 0.8f, by - s[1] * d * 0.65f); path.lineTo(bx + s[2] * d, by); path.close()
            val ring = if (r >= 0f) sin(r * PI.toFloat() * 4 + i) * 0.5f + 0.5f else 0f
            p.color = mix(if (i % 2 == 0) col("#9a5cff") else col("#6fd8ff"), Color.WHITE, ring * 0.6f)
            canvas.drawPath(path, p)
            p.color = C.alpha(Color.WHITE, 0.35f)
            path.reset(); path.moveTo(bx - s[2] * d * 0.2f, by); path.lineTo(tx, ty); path.lineTo(bx + s[2] * d * 0.4f, by); path.close()
            canvas.drawPath(path, p)
        }
        p.color = col("#3b2a5c"); canvas.drawRoundRect(x - 20 * d, cy + 8 * d, x + 20 * d, cy + 14 * d, 3 * d, 3 * d, p)
        // sparkles
        for (k in 0..3) {
            val a = t * 1.5f + k * 1.57f; val sx = x + cos(a) * 26 * d; val sy = cy - 6 * d + sin(a) * 14 * d
            val tw = (sin(t * 6 + k) * 0.5f + 0.5f)
            p.color = C.alpha(col("#e6f9ff"), tw); canvas.drawCircle(sx, sy, 1.6f * d, p)
        }
    }
}

/** Coffee Shop: a mug slides down the counter. Tap it and the steam makes a heart. */
class CounterCup(ctx: Context) : Cruiser(ctx, "A mug sliding down the counter. Tap it for latte art in the steam.", 14f, 8f, rtl = true) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.78f
        p.color = col("#8a5a3b"); canvas.drawRect(0f, y, width.toFloat(), y + 4 * d, p)
        p.color = C.alpha(col("#8a5a3b"), 0.35f); canvas.drawRect(0f, y + 4 * d, width.toFloat(), height.toFloat(), p)
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val base = height * 0.78f
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * d; p.strokeCap = Paint.Cap.ROUND
        p.color = col("#f3e8d8"); canvas.drawCircle(x + 14 * d, base - 13 * d, 6 * d, p)
        p.style = Paint.Style.FILL
        canvas.drawRoundRect(x - 13 * d, base - 24 * d, x + 13 * d, base, 4 * d, 6 * d, p)
        p.color = col("#c45b3c"); canvas.drawRect(x - 13 * d, base - 16 * d, x + 13 * d, base - 11 * d, p)
        p.color = col("#6b3a1e"); canvas.drawOval(x - 11 * d, base - 26 * d, x + 11 * d, base - 21 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d
        if (r >= 0f) {
            p.color = C.alpha(Color.WHITE, (1f - r) * 0.9f)
            val hy = base - 40 * d - r * 12 * d; val s = 7 * d
            path.reset(); path.moveTo(x, hy + s); path.cubicTo(x - s * 2, hy - s * 0.3f, x - s * 0.6f, hy - s * 1.6f, x, hy - s * 0.4f)
            path.cubicTo(x + s * 0.6f, hy - s * 1.6f, x + s * 2, hy - s * 0.3f, x, hy + s); canvas.drawPath(path, p)
        } else for (k in 0..2) {
            val sx = x - 6 * d + k * 6 * d
            path.reset(); path.moveTo(sx, base - 28 * d)
            for (j in 1..6) path.lineTo(sx + sin(t * 3 + j + k) * 3 * d, base - 28 * d - j * 4 * d)
            p.color = C.alpha(Color.WHITE, 0.4f); canvas.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
        // motion lines behind it
        p.color = C.alpha(col("#b39a80"), 0.6f)
        for (k in 0..2) canvas.drawRect(x + 18 * d + k * 7 * d, base - 18 * d + k * 6 * d, x + 26 * d + k * 9 * d, base - 17 * d + k * 6 * d, p)
    }
}

/** Vaporwave: a chrome dolphin leaping over the grid. Tap and it does a flip. */
class Dolphin(ctx: Context) : Cruiser(ctx, "A dolphin leaping by. Tap it to make it flip.", 13f, 9f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.8f
        p.strokeWidth = d
        p.color = C.alpha(col("#ff71ce"), 0.5f); canvas.drawLine(0f, y, width.toFloat(), y, p)
        p.color = C.alpha(col("#01cdfe"), 0.3f)
        var x = ((t * 20 * d) % (24 * d)) - 24 * d
        while (x < width) { canvas.drawLine(x, y, x - 10 * d, height.toFloat(), p); x += 24 * d }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val phase = (x / (width + 1f)) * 3f
        val arc = abs(sin(phase * PI.toFloat()))
        val cy = height * 0.8f - arc * height * 0.55f
        val ang = cos(phase * PI.toFloat()) * -0.6f + (if (r >= 0f) r * 2 * PI.toFloat() else 0f)
        canvas.save(); canvas.translate(x, cy); canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
        p.shader = LinearGradient(0f, -8 * d, 0f, 8 * d, intArrayOf(col("#ff9de2"), col("#b967ff"), col("#01cdfe")), null, Shader.TileMode.CLAMP)
        path.reset()
        path.moveTo(22 * d, 0f); path.cubicTo(14 * d, -9 * d, -8 * d, -10 * d, -18 * d, -2 * d)
        path.lineTo(-26 * d, -8 * d); path.lineTo(-23 * d, 0f); path.lineTo(-26 * d, 7 * d); path.lineTo(-18 * d, 2 * d)
        path.cubicTo(-8 * d, 8 * d, 14 * d, 6 * d, 22 * d, 0f); path.close()
        canvas.drawPath(path, p)
        path.reset(); path.moveTo(-2 * d, -7 * d); path.lineTo(-8 * d, -15 * d); path.lineTo(4 * d, -8 * d); path.close(); canvas.drawPath(path, p)
        p.shader = null
        p.color = C.alpha(Color.WHITE, 0.6f); canvas.drawRect(-12 * d, -5 * d, 14 * d, -4 * d, p)
        p.color = col("#2a1747"); canvas.drawCircle(13 * d, -2 * d, 1.4f * d, p)
        canvas.restore()
        if (arc < 0.12f) { p.color = C.alpha(col("#01cdfe"), 0.6f); for (k in -2..2) canvas.drawCircle(x + k * 5 * d, height * 0.8f - abs(k) * 2 * d - 3 * d, 1.5f * d, p) }
    }
}

/** Garage Rock: the band's van, amp in the back. Tap it and it bounces to the beat. */
class TourVan(ctx: Context) : Cruiser(ctx, "The band's van. Tap it to turn the music up.", 15f, 10f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.86f
        p.color = C.alpha(col("#e0b33c"), 0.25f); canvas.drawRect(0f, y, width.toFloat(), y + 2 * d, p)
        var x = -((t * 60 * d) % (30 * d))
        p.color = C.alpha(col("#e0b33c"), 0.5f)
        while (x < width) { canvas.drawRect(x, y + 6 * d, x + 14 * d, y + 7.5f * d, p); x += 30 * d }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val base = height * 0.86f
        val bounce = if (r >= 0f) abs(sin(r * PI.toFloat() * 6)) * 6 * d else abs(sin(t * 8)) * 1 * d
        val by = base - 7 * d - bounce
        p.color = col("#c4442d"); canvas.drawRoundRect(x - 30 * d, by - 22 * d, x + 26 * d, by, 4 * d, 4 * d, p)
        p.color = col("#e8dcc4"); canvas.drawRect(x - 30 * d, by - 13 * d, x + 26 * d, by - 9 * d, p)
        p.color = col("#9fc6e0"); canvas.drawRoundRect(x + 12 * d, by - 20 * d, x + 24 * d, by - 13 * d, 2 * d, 2 * d, p)
        p.color = col("#9fc6e0"); canvas.drawRect(x - 4 * d, by - 20 * d, x + 8 * d, by - 14 * d, p)
        // the amp in the back window
        p.color = col("#222222"); canvas.drawRect(x - 26 * d, by - 20 * d, x - 10 * d, by - 14 * d, p)
        p.color = col("#e0b33c"); canvas.drawRect(x - 26 * d, by - 20 * d, x - 10 * d, by - 19 * d, p)
        p.color = col("#1a1a1a"); canvas.drawCircle(x - 18 * d, base - 5 * d, 5 * d, p); canvas.drawCircle(x + 14 * d, base - 5 * d, 5 * d, p)
        p.color = col("#888888"); canvas.drawCircle(x - 18 * d, base - 5 * d, 2 * d, p); canvas.drawCircle(x + 14 * d, base - 5 * d, 2 * d, p)
        // notes flying out
        val n = if (r >= 0f) 5 else 2
        for (k in 0 until n) {
            val f = ((t * 0.8f + k / n.toFloat()) % 1f)
            val nx = x - 30 * d - f * 40 * d; val ny = by - 20 * d - f * 26 * d + sin(f * 9 + k) * 4 * d
            p.color = C.alpha(col("#e0b33c"), 1f - f)
            canvas.drawCircle(nx, ny, 2.6f * d, p); canvas.drawRect(nx + 1.8f * d, ny - 9 * d, nx + 2.8f * d, ny, p)
        }
    }
}

/** Toolpath: a gantry crosses its rail, cutting a line behind it. Tap it and the chips fly. */
class Gantry(ctx: Context) : Cruiser(ctx, "A machine gantry cutting a line. Tap it for a heavier cut.", 12f, 10f) {
    override fun ground(canvas: Canvas) {
        p.color = C.alpha(col("#eaf4ff"), 0.7f); canvas.drawRect(0f, 8 * d, width.toFloat(), 11 * d, p)
        p.color = C.alpha(col("#eaf4ff"), 0.2f)
        var x = 0f
        while (x < width) { canvas.drawRect(x, 11 * d, x + 1 * d, 14 * d, p); x += 10 * d }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cutY = height * 0.75f
        // the cut so far, a wave
        p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = col("#ffd54a")
        path.reset(); var first = true
        var px = -60 * d
        while (px <= x) { val py = cutY + sin(px / (18 * d)) * 6 * d; if (first) { path.moveTo(px, py); first = false } else path.lineTo(px, py); px += 4 * d }
        canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        val tipY = cutY + sin(x / (18 * d)) * 6 * d
        p.color = col("#cfd8e3"); canvas.drawRect(x - 14 * d, 6 * d, x + 14 * d, 18 * d, p)
        p.color = col("#8a97a8"); canvas.drawRect(x - 5 * d, 18 * d, x + 5 * d, tipY - 12 * d, p)
        p.color = col("#ffd54a"); canvas.drawRect(x - 2 * d, tipY - 12 * d, x + 2 * d, tipY - 2 * d, p)
        p.color = C.alpha(Color.WHITE, 0.8f)
        val spin = (t * 40) % 1f
        canvas.drawRect(x - 2 * d + spin * 3 * d, tipY - 12 * d, x - 1 * d + spin * 3 * d, tipY - 2 * d, p)
        val chips = if (r >= 0f) 10 else 3
        for (k in 0 until chips) {
            val f = ((t * 2.2f + k * 0.37f) % 1f)
            val a = -PI.toFloat() * (0.15f + 0.7f * ((k * 0.618f) % 1f))
            val sp = (if (r >= 0f) 40f else 18f) * d
            p.color = C.alpha(col("#ffd54a"), 1f - f)
            canvas.drawCircle(x + cos(a) * f * sp, tipY + sin(a) * f * sp + f * f * 20 * d, 1.4f * d, p)
        }
        p.color = C.alpha(col("#eaf4ff"), 0.7f); p.textSize = 9 * d; p.typeface = MONO_BOLD
        canvas.drawText("X%.1f".format((x / d) / 10f), x + 16 * d, 17 * d, p)
    }
}

/** Campfire: a canoe on the lake, the cat paddling. Tap and it waves the paddle. */
class Canoe(ctx: Context) : Cruiser(ctx, "The cat paddling a canoe. Tap to make it wave.", 18f, 14f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.66f
        p.color = C.alpha(col("#2c4a5a"), 0.75f); canvas.drawRect(0f, y, width.toFloat(), height.toFloat(), p)
        p.color = C.alpha(col("#ffd38a"), 0.25f)
        for (k in 0..6) { val wx = ((k * 70 * d + t * 8 * d) % (width + 60 * d)) - 30 * d; canvas.drawRect(wx, y + (6 + k % 3 * 7) * d, wx + 22 * d, y + (7 + k % 3 * 7) * d, p) }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val water = height * 0.66f
        val rock = sin(t * 2f) * 1.5f * d
        val by = water + 2 * d + rock
        // the cat
        p.color = col("#2b2b2b")
        canvas.drawCircle(x, by - 15 * d, 6 * d, p)
        path.reset(); path.moveTo(x - 5 * d, by - 19 * d); path.lineTo(x - 4 * d, by - 26 * d); path.lineTo(x - 1 * d, by - 20 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(x + 5 * d, by - 19 * d); path.lineTo(x + 4 * d, by - 26 * d); path.lineTo(x + 1 * d, by - 20 * d); path.close(); canvas.drawPath(path, p)
        canvas.drawRoundRect(x - 5 * d, by - 11 * d, x + 5 * d, by - 2 * d, 3 * d, 3 * d, p)
        p.color = col("#ffd38a"); canvas.drawCircle(x + 2.5f * d, by - 16 * d, 1.2f * d, p)
        // paddle
        p.strokeWidth = 1.6f * d; p.color = col("#c9a26b")
        val pa = if (r >= 0f) -1.2f + sin(r * PI.toFloat() * 6) * 0.5f else sin(t * 3) * 0.6f
        val px = x + cos(pa + 1.2f) * 4 * d; val py = by - 9 * d
        val ex = px + sin(pa) * 20 * d; val ey = py + cos(pa) * 20 * d
        canvas.drawLine(px - sin(pa) * 6 * d, py - cos(pa) * 6 * d, ex, ey, p)
        canvas.drawOval(ex - 2.5f * d, ey - 4 * d, ex + 2.5f * d, ey + 4 * d, p)
        // hull
        p.color = col("#a8552f")
        path.reset(); path.moveTo(x - 26 * d, by - 4 * d); path.quadTo(x, by + 8 * d, x + 26 * d, by - 4 * d); path.lineTo(x + 22 * d, by - 1 * d)
        path.quadTo(x, by + 4 * d, x - 22 * d, by - 1 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(x - 26 * d, by - 4 * d); path.quadTo(x, by + 9 * d, x + 26 * d, by - 4 * d); path.quadTo(x, by + 3 * d, x - 26 * d, by - 4 * d)
        p.color = col("#7a3a1f"); canvas.drawPath(path, p)
        p.color = C.alpha(Color.WHITE, 0.25f); canvas.drawRect(x - 30 * d * dir(), water + 6 * d, x - 46 * d * dir(), water + 7 * d, p)
    }
}

/** Deep Sea: a whale drifts past in the dark, freckled with light. Tap and it sings. */
class Whale(ctx: Context) : Cruiser(ctx, "A whale drifting in the deep. Tap it to hear it sing.", 22f, 18f, reach = 60f, rtl = true) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cy = y + sin(t * 0.8f) * 4 * d
        if (r >= 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d
            for (k in 0..3) { val rr = ((r * 1.5f + k * 0.25f) % 1f); p.color = C.alpha(col("#3cf0d0"), 1f - rr)
                canvas.drawArc(x - 40 * d - rr * 70 * d, cy - rr * 40 * d, x - 40 * d + rr * 70 * d, cy + rr * 40 * d, 150f, 60f, false, p) }
            p.style = Paint.Style.FILL
        }
        val tail = sin(t * 1.6f) * 5 * d
        p.shader = LinearGradient(0f, cy - 16 * d, 0f, cy + 14 * d, col("#1c3d63"), col("#0a1a30"), Shader.TileMode.CLAMP)
        path.reset()
        path.moveTo(x - 44 * d, cy); path.cubicTo(x - 40 * d, cy - 18 * d, x + 10 * d, cy - 18 * d, x + 30 * d, cy - 4 * d)
        path.lineTo(x + 44 * d, cy - 12 * d + tail); path.lineTo(x + 40 * d, cy + tail * 0.4f); path.lineTo(x + 46 * d, cy + 10 * d + tail)
        path.lineTo(x + 28 * d, cy + 5 * d); path.cubicTo(x + 10 * d, cy + 16 * d, x - 36 * d, cy + 16 * d, x - 44 * d, cy); path.close()
        canvas.drawPath(path, p); p.shader = null
        p.color = col("#0a1a30"); path.reset(); path.moveTo(x - 14 * d, cy + 10 * d); path.lineTo(x - 4 * d, cy + 22 * d); path.lineTo(x - 2 * d, cy + 11 * d); path.close(); canvas.drawPath(path, p)
        p.color = C.alpha(col("#3cf0d0"), 0.8f); canvas.drawCircle(x - 30 * d, cy - 3 * d, 1.6f * d, p)
        for (k in 0 until 9) {
            val tw = sin(t * 2.5f + k * 1.7f) * 0.5f + 0.5f
            p.color = C.alpha(if (k % 3 == 0) col("#7a5cff") else col("#3cf0d0"), 0.25f + tw * 0.6f)
            canvas.drawCircle(x - 20 * d + k * 6 * d, cy - 8 * d + (k % 3) * 5 * d, 1.2f * d, p)
        }
    }
}

/** Arcade: a pixel UFO. Tap it and it beams something up for points. */
class Ufo(ctx: Context) : Cruiser(ctx, "A pixel UFO. Tap it for bonus points.", 13f, 9f) {
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = MONO_BOLD; textAlign = Paint.Align.CENTER }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val px = 3 * d
        val cy = y - 8 * d + sin(t * 3) * 3 * d
        val rows = arrayOf("....XXXX....", "..XXXXXXXX..", ".XX.XX.XX.XX", "XXXXXXXXXXXX", "..XXX..XXX..", "...X....X...")
        val ox = x - 6 * px
        rows.forEachIndexed { j, s -> s.forEachIndexed { i, ch -> if (ch == 'X') {
            p.color = when { j == 2 -> if (((t * 6).toInt() + i) % 3 == 0) col("#ffe14a") else col("#ff3df2"); j < 2 -> col("#3cf0d0"); else -> col("#b6b0ff") }
            canvas.drawRect(ox + i * px, cy + j * px, ox + (i + 1) * px - 0.5f, cy + (j + 1) * px - 0.5f, p) } } }
        if (r >= 0f) {
            p.color = C.alpha(col("#ffe14a"), 0.25f * (1f - r))
            path.reset(); path.moveTo(x - 6 * d, cy + 6 * px); path.lineTo(x + 6 * d, cy + 6 * px); path.lineTo(x + 20 * d, height.toFloat()); path.lineTo(x - 20 * d, height.toFloat()); path.close()
            canvas.drawPath(path, p)
            txt.textSize = 12 * d; txt.color = C.alpha(col("#ffe14a"), 1f - r)
            canvas.drawText("+100", x, cy - 6 * d - r * 16 * d, txt)
        }
    }
}

/** Cottage Garden: a little pink snail, taking its time. Tap it and it tucks in, shyly. */
class Snail(ctx: Context) : Cruiser(ctx, "A little pink snail. Tap it and it hides in its shell.", 34f, 30f, reach = 30f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.82f
        p.color = C.alpha(col("#7fb069"), 0.5f); canvas.drawRect(0f, y, width.toFloat(), y + 2 * d, p)
        p.color = col("#7fb069")
        var x = 6 * d
        while (x < width) { val h = (5 + ((x / d).toInt() * 7 % 6)) * d; canvas.drawLine(x, y, x - 2 * d, y - h, p.apply { strokeWidth = 1.2f * d }); x += 11 * d }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val base = height * 0.82f
        val tuck = if (r >= 0f) sin(r * PI.toFloat()).coerceIn(0f, 1f) else 0f
        val stretch = sin(t * 2.4f) * 1.5f * d
        // shiny trail
        p.color = C.alpha(Color.WHITE, 0.45f); canvas.drawRect(x - 70 * d, base - 1.5f * d, x - 12 * d, base, p)
        // body
        p.color = col("#ffb3c6")
        val bodyFront = x + (16 * d + stretch) * (1f - tuck)
        canvas.drawRoundRect(x - 14 * d, base - 7 * d, bodyFront, base, 4 * d, 4 * d, p)
        if (tuck < 0.6f) {
            p.strokeWidth = 1.4f * d; p.strokeCap = Paint.Cap.ROUND
            val hx = bodyFront - 3 * d
            canvas.drawLine(hx, base - 6 * d, hx + 2 * d, base - 14 * d * (1f - tuck), p); canvas.drawLine(hx - 4 * d, base - 6 * d, hx - 4 * d, base - 13 * d * (1f - tuck), p)
            p.color = col("#3a2230"); canvas.drawCircle(hx + 2 * d, base - 14 * d * (1f - tuck), 1.5f * d, p); canvas.drawCircle(hx - 4 * d, base - 13 * d * (1f - tuck), 1.5f * d, p)
            p.color = col("#ff7aa2"); canvas.drawCircle(hx - 1 * d, base - 3.5f * d, 1.2f * d, p)
        }
        // shell
        val sx = x - 3 * d; val sy = base - 13 * d
        p.color = col("#ff8fb1"); canvas.drawCircle(sx, sy, 11 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f * d; p.color = col("#d9577f")
        path.reset()
        for (k in 0..40) { val a = k * 0.35f; val rr = 1 * d + k * 0.24f * d; val qx = sx + cos(a) * rr; val qy = sy + sin(a) * rr; if (k == 0) path.moveTo(qx, qy) else path.lineTo(qx, qy) }
        canvas.drawPath(path, p); p.style = Paint.Style.FILL
        p.color = C.alpha(Color.WHITE, 0.5f); canvas.drawCircle(sx - 4 * d, sy - 5 * d, 2.4f * d, p)
        if (r >= 0f) {
            p.color = C.alpha(col("#ff7aa2"), 1f - r); val hy = sy - 18 * d - r * 12 * d; val s = 3.5f * d
            canvas.drawCircle(sx - s * 0.5f, hy, s * 0.6f, p); canvas.drawCircle(sx + s * 0.5f, hy, s * 0.6f, p)
            path.reset(); path.moveTo(sx - s * 1.05f, hy + s * 0.2f); path.lineTo(sx, hy + s * 1.3f); path.lineTo(sx + s * 1.05f, hy + s * 0.2f); path.close(); canvas.drawPath(path, p)
        }
    }
}

/** Rainy Day: a paper boat sails a puddle. Tap it and it rides a splash. */
class PaperBoat(ctx: Context) : Cruiser(ctx, "A paper boat in a puddle. Tap it to make a splash.", 17f, 13f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.7f
        p.color = C.alpha(col("#5c7aa8"), 0.35f); canvas.drawRect(0f, y, width.toFloat(), height.toFloat(), p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d
        for (k in 0..4) {
            val f = ((t * 0.7f + k * 0.2f) % 1f)
            val rx = ((k * 97) % 100) / 100f * width
            p.color = C.alpha(col("#c9d8ee"), (1f - f) * 0.6f)
            canvas.drawOval(rx - f * 16 * d, y + 8 * d - f * 3 * d, rx + f * 16 * d, y + 8 * d + f * 3 * d, p)
        }
        p.style = Paint.Style.FILL
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val water = height * 0.7f
        val hop = if (r >= 0f) sin(r * PI.toFloat()) * 14 * d else 0f
        val by = water + 2 * d + sin(t * 2.2f) * 2 * d - hop
        val tilt = sin(t * 1.7f) * 5f
        canvas.save(); canvas.rotate(tilt, x, by)
        p.color = col("#f2efe6")
        path.reset(); path.moveTo(x - 18 * d, by - 6 * d); path.lineTo(x + 18 * d, by - 6 * d); path.lineTo(x + 12 * d, by + 2 * d); path.lineTo(x - 12 * d, by + 2 * d); path.close(); canvas.drawPath(path, p)
        p.color = col("#d6d1c2")
        path.reset(); path.moveTo(x - 10 * d, by - 6 * d); path.lineTo(x, by - 22 * d); path.lineTo(x + 10 * d, by - 6 * d); path.close(); canvas.drawPath(path, p)
        p.color = col("#f2efe6")
        path.reset(); path.moveTo(x - 2 * d, by - 6 * d); path.lineTo(x, by - 22 * d); path.lineTo(x + 10 * d, by - 6 * d); path.close(); canvas.drawPath(path, p)
        p.color = col("#9aa9c2"); p.strokeWidth = 0.8f * d
        for (k in 0..2) canvas.drawLine(x - 8 * d + k * 2 * d, by - 9 * d - k * 3 * d, x + 2 * d - k * d, by - 9 * d - k * 3 * d, p)
        canvas.restore()
        if (r >= 0f) for (k in 0..7) {
            val a = PI.toFloat() * (1.1f + k * 0.11f)
            p.color = C.alpha(col("#c9d8ee"), 1f - r)
            canvas.drawCircle(x + cos(a) * r * 30 * d, water - sin(a + PI.toFloat()) * r * 20 * d - (1 - r) * 4 * d, 2 * d, p)
        }
    }
}

private fun mix(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}

// =================================================================== sound

/**
 * A very small synthesiser: sounds made in code (no files), mixed on a background thread and
 * played through the media volume. It only runs while a screen that uses it is open.
 */
class Synth {
    companion object { const val RATE = 22050 }
    private class Voice(val s: FloatArray, val g: Float) { var i = 0 }
    private val voices = ConcurrentLinkedQueue<Voice>()
    /** Something that adds its own sound to each block (a sequencer, rain). Runs on the sound thread. */
    @Volatile var gen: ((FloatArray) -> Unit)? = null
        set(v) { field = v; if (v != null) wake() }
    /** How much echo, 0 to 0.7. */
    @Volatile var echo = 0f
    /** The loudest sample in the last block, for meters. */
    @Volatile var peak = 0f
    @Volatile private var running = false
    /** Whoever owns this wants sound (between start and stop). The thread itself sleeps when there's nothing to play. */
    @Volatile private var wanted = false
    @Volatile private var epoch = 0
    private var echoBuf = FloatArray((RATE * 0.29f).toInt())
    private var echoAt = 0
    private var lp = 0f

    fun play(s: FloatArray, gain: Float = 1f) { if (wanted) { voices.add(Voice(s, gain)); wake() } }

    fun start() { wanted = true; wake() }

    /** Starts the sound thread if it's wanted and not already going. */
    @Synchronized private fun wake() {
        if (!wanted || running) return
        running = true
        val my = ++epoch
        Thread {
            val track = try {
                val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(min, 2048)).setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build()
            } catch (e: Exception) { running = false; return@Thread }
            val n = 256
            val f = FloatArray(n)
            val out = ShortArray(n)
            var idle = 0
            val t0 = System.nanoTime()
            var made = 0L
            try {
                track.play()
                while (running && epoch == my) {
                    java.util.Arrays.fill(f, 0f)
                    gen?.invoke(f)
                    val it = voices.iterator()
                    while (it.hasNext()) {
                        val v = it.next()
                        var k = 0
                        while (k < n && v.i < v.s.size) { f[k] += v.s[v.i] * v.g; k++; v.i++ }
                        if (v.i >= v.s.size) it.remove()
                    }
                    val e = echo
                    var pk = 0f
                    for (k in 0 until n) {
                        var x = f[k]
                        if (e > 0f) {
                            val back = echoBuf[echoAt]
                            x += back * e
                            lp += (x - lp) * 0.35f
                            echoBuf[echoAt] = lp
                            echoAt = (echoAt + 1) % echoBuf.size
                        }
                        val ax = abs(x)
                        if (ax > pk) pk = ax
                        val y = if (ax < 0.8f) x else Math.signum(x) * (0.8f + 0.2f * kotlin.math.tanh((ax - 0.8f) / 0.2f))
                        out[k] = (y * 30000).toInt().toShort()
                    }
                    peak = pk
                    track.write(out, 0, n)
                    // Never run ahead of real time, even where the device doesn't make write() wait.
                    made += n
                    val ahead = made * 1_000_000_000L / RATE - (System.nanoTime() - t0)
                    if (ahead > 150_000_000L) Thread.sleep((ahead - 100_000_000L) / 1_000_000L)
                    // After about two seconds of silence with nothing queued, let the audio device go.
                    idle = if (gen == null && voices.isEmpty() && pk < 1e-4f) idle + 1 else 0
                    if (idle > RATE * 2 / n) break
                }
            } catch (_: Exception) {
            } finally {
                try { track.stop() } catch (_: Exception) {}
                track.release()
                synchronized(this) { if (epoch == my) { running = false; peak = 0f } }
                if (wanted && (voices.isNotEmpty() || gen != null)) wake()
            }
        }.apply { isDaemon = true; name = "notecard-synth"; start() }
    }

    fun stop() { wanted = false; running = false; voices.clear(); gen = null; peak = 0f; java.util.Arrays.fill(echoBuf, 0f) }
}

/** Sounds, made once on first use. */
object Sounds {
    private const val R = Synth.RATE
    private fun buf(sec: Float) = FloatArray((R * sec).toInt())

    val kick: FloatArray by lazy { val b = buf(0.3f); var ph = 0.0
        for (i in b.indices) { val t = i.toFloat() / R; val fr = 45 + 110 * exp(-t * 30); ph += 2 * PI * fr / R; b[i] = (sin(ph) * exp(-t * 9)).toFloat() * 0.9f }; b }
    val snare: FloatArray by lazy { val b = buf(0.22f); val r = java.util.Random(3)
        for (i in b.indices) { val t = i.toFloat() / R; b[i] = ((r.nextFloat() * 2 - 1) * exp(-t * 22) * 0.55f + sin(2 * PI * 190 * t).toFloat() * exp(-t * 35) * 0.4f) }; b }
    val hat: FloatArray by lazy { val b = buf(0.07f); val r = java.util.Random(5); var last = 0f
        for (i in b.indices) { val t = i.toFloat() / R; val n = r.nextFloat() * 2 - 1; b[i] = (n - last) * 0.35f * exp(-t * 60); last = n }; b }
    val crash: FloatArray by lazy { val b = buf(1.1f); val r = java.util.Random(9); var last = 0f
        for (i in b.indices) { val t = i.toFloat() / R; val n = r.nextFloat() * 2 - 1; b[i] = (n - last * 0.5f) * 0.3f * exp(-t * 3.2f); last = n }; b }

    /** A distorted power chord on [rootHz]: root, fifth, octave. */
    fun chord(rootHz: Float): FloatArray { val b = buf(0.9f)
        for (i in b.indices) { val t = i.toFloat() / R
            var x = 0.0; for ((m, g) in listOf(1f to 1f, 1.5f to 0.8f, 2f to 0.6f)) { val ph = (t * rootHz * m) % 1f; x += (ph * 2 - 1) * g }
            b[i] = (kotlin.math.tanh(x * 2.2) * 0.42 * exp(-t * 2.6) * minOf(1f, t * 200)).toFloat() }; return b }

    /** A glassy bell, for crystals and the café's order bell. */
    fun bell(hz: Float, sec: Float = 1.6f): FloatArray { val b = buf(sec)
        for (i in b.indices) { val t = i.toFloat() / R
            b[i] = ((sin(2 * PI * hz * t) + 0.45 * sin(2 * PI * hz * 2.76 * t) * exp(-t * 3.0) + 0.25 * sin(2 * PI * hz * 5.4 * t) * exp(-t * 6.0)) * exp(-t * 2.4) * 0.35 * minOf(1f, t * 400)).toFloat() }; return b }

    /** A soft electric-piano note. */
    fun keys(hz: Float, sec: Float = 1.4f): FloatArray { val b = buf(sec)
        for (i in b.indices) { val t = i.toFloat() / R
            val trem = 1 + 0.08 * sin(2 * PI * 4.5 * t)
            b[i] = ((sin(2 * PI * hz * t) + 0.3 * sin(2 * PI * hz * 2 * t) * exp(-t * 4.0) + 0.12 * sin(2 * PI * hz * 3.01 * t) * exp(-t * 8.0)) * exp(-t * 1.6) * trem * 0.22 * minOf(1f, t * 300)).toFloat() }; return b }

    /** A round bass note. */
    fun bass(hz: Float, sec: Float = 0.5f): FloatArray { val b = buf(sec)
        for (i in b.indices) { val t = i.toFloat() / R; val ph = (t * hz) % 1f; val tri = 1 - 4 * abs(ph - 0.5f)
            b[i] = (tri * exp(-t * 3.5) * 0.45 * minOf(1f, t * 300) * minOf(1f, (sec - t) * 40)).toFloat() }; return b }

    val thunder: FloatArray by lazy { val b = buf(3f); val r = java.util.Random(11); var lp1 = 0f; var lp2 = 0f
        for (i in b.indices) { val t = i.toFloat() / R; lp1 += ((r.nextFloat() * 2 - 1) - lp1) * 0.05f; lp2 += (lp1 - lp2) * 0.08f
            val env = minOf(1f, t * 6) * exp(-t * 1.1f) * (1 + 0.6f * sin(t * 9f + sin(t * 3f) * 2))
            b[i] = lp2 * env * 9f }; b }

    val blip: FloatArray by lazy { val b = buf(0.12f); for (i in b.indices) { val t = i.toFloat() / R; b[i] = (if (((t * (880 + t * 2000)) % 1f) < 0.5f) 0.18f else -0.18f) * exp(-t * 18) }; b }
    val pop: FloatArray by lazy { val b = buf(0.08f); var ph = 0.0; for (i in b.indices) { val t = i.toFloat() / R; ph += 2 * PI * (300 + 900 * exp(-t * 60)) / R; b[i] = (sin(ph) * exp(-t * 50)).toFloat() * 0.5f }; b }

    fun midi(n: Int) = (440.0 * Math.pow(2.0, (n - 69) / 12.0)).toFloat()
}

/** A ticking view that owns a [Synth] for as long as it's on screen. */
abstract class SoundView(ctx: Context, frame: Long = 33L) : Ticking(ctx, frame) {
    val synth = Synth()
    var muted = false
        set(v) { field = v; if (v) synth.stop() else if (isAttachedToWindow && windowVisibility == VISIBLE) synth.start() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (!muted) synth.start() }
    override fun onDetachedFromWindow() { synth.stop(); super.onDetachedFromWindow() }
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) { if (!muted && isAttachedToWindow) { synth.start(); resumed() } } else synth.stop()
    }
    /** The window came back: put the generator back if there was one. */
    protected open fun resumed() {}
}
