package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent

/* The drawings for the Looks themes (Geode to Rainy Day). All original. */

private fun col(hex: String) = Color.parseColor(hex)
private fun mixC(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}

/** A hero you tap: a performClick that runs [tap], and the usual touch handling. */
abstract class TapHero(ctx: Context, desc: String, frame: Long = 33L) : Ticking(ctx, frame) {
    init { isClickable = true; contentDescription = desc; accessibilityDelegate = ButtonRole }
    protected abstract fun tap()
    override fun performClick(): Boolean { super.performClick(); tap(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) performClick(); return true }
}

// =================================================================== Geode

class GeodeWall(ctx: Context) : Ticking(ctx, 80L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(7)
        repeat(26) { i ->
            val left = i % 2 == 0
            val x = if (left) r.nextFloat() * w * 0.18f else w - r.nextFloat() * w * 0.18f
            val y = r.nextFloat() * h
            val len = (30 + r.nextFloat() * 60) * d
            val a = if (left) 0.3f + r.nextFloat() * 0.6f else Math.PI.toFloat() - 0.3f - r.nextFloat() * 0.6f
            val glow = 0.08f + 0.06f * Math.sin(t * 1.2 + i).toFloat()
            path.reset()
            path.moveTo(x - 6 * d, y); path.lineTo(x + Math.cos(a.toDouble()).toFloat() * len, y - Math.sin(a.toDouble()).toFloat() * len); path.lineTo(x + 6 * d, y); path.close()
            p.color = C.alpha(if (i % 3 == 0) col("#7cf2ff") else col("#b77cff"), glow + 0.06f)
            canvas.drawPath(path, p)
        }
    }
}

/** A faceted crystal turning slowly, light breaking out of it. Tap to ring it. */
class CrystalHero(ctx: Context) : TapHero(ctx, Personality.Say.CRYSTAL_DESC) {
    var onRing: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var ring = -1f
    override fun tap() { ring = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onRing?.invoke() }
    override fun tick(s: Float) { if (ring >= 0f) { ring += s; if (ring > 1.2f) ring = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cx = w / 2; val cy = h * 0.42f + Math.sin(t * 1.1).toFloat() * 4 * d
        val R = minOf(w, h) * 0.17f; val top = cy - R * 2.1f; val bot = cy + R * 1.6f
        // rays
        for (k in 0 until 7) {
            val a = t * 0.15 + k * 0.9
            p.shader = LinearGradient(cx, cy, cx + Math.cos(a).toFloat() * w, cy + Math.sin(a).toFloat() * w, C.alpha(if (k % 2 == 0) col("#b77cff") else col("#7cf2ff"), 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            path.reset(); path.moveTo(cx, cy)
            path.lineTo(cx + Math.cos(a - 0.06).toFloat() * w, cy + Math.sin(a - 0.06).toFloat() * w)
            path.lineTo(cx + Math.cos(a + 0.06).toFloat() * w, cy + Math.sin(a + 0.06).toFloat() * w); path.close()
            canvas.drawPath(path, p)
        }
        p.shader = null
        // the faces of a hexagonal crystal, turning: each column shaded by the way it faces
        val n = 6
        for (i in 0 until n) {
            val a0 = t * 0.5 + i * Math.PI * 2 / n; val a1 = a0 + Math.PI * 2 / n
            val x0 = Math.cos(a0).toFloat(); val x1 = Math.cos(a1).toFloat()
            val face = Math.sin((a0 + a1) / 2).toFloat()
            if (face < 0f) continue
            val light = 0.35f + 0.65f * face
            p.color = mixC(col("#2b1250"), col("#c9a2ff"), light)
            path.reset()
            path.moveTo(cx + x0 * R, cy - R); path.lineTo(cx + x1 * R, cy - R); path.lineTo(cx + x1 * R, cy + R * 0.9f); path.lineTo(cx + x0 * R, cy + R * 0.9f); path.close()
            canvas.drawPath(path, p)
            p.color = mixC(col("#3d1b6e"), col("#e7d4ff"), light)
            path.reset(); path.moveTo(cx + x0 * R, cy - R); path.lineTo(cx + x1 * R, cy - R); path.lineTo(cx, top); path.close()
            canvas.drawPath(path, p)
            p.color = mixC(col("#1a0a33"), col("#9f7ae6"), light)
            path.reset(); path.moveTo(cx + x0 * R, cy + R * 0.9f); path.lineTo(cx + x1 * R, cy + R * 0.9f); path.lineTo(cx, bot); path.close()
            canvas.drawPath(path, p)
        }
        if (ring >= 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = C.alpha(col("#7cf2ff"), 1f - ring / 1.2f)
            canvas.drawCircle(cx, cy, R * (1.4f + ring * 2f), p); p.style = Paint.Style.FILL
        }
    }
}

// =================================================================== Coffee Shop

/** A latte from above: foam art and steam. Tap for different art. */
class LatteHero(ctx: Context) : TapHero(ctx, Personality.Say.LATTE_DESC, 50L) {
    var onArt: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var art = 0
    override fun tap() { art = (art + 1) % 3; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onArt?.invoke() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cx = w / 2; val cy = h * 0.55f; val r = minOf(w, h) * 0.32f
        p.color = col("#e6d8c3"); canvas.drawCircle(cx + r * 1.2f, cy + r * 0.2f, r * 0.9f, p)   // saucer
        p.color = col("#fffaf3"); canvas.drawCircle(cx, cy, r * 1.18f, p)                          // cup
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.14f; p.color = col("#fffaf3")
        canvas.drawArc(cx + r * 0.95f, cy - r * 0.35f, cx + r * 1.55f, cy + r * 0.35f, -80f, 160f, false, p)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, r, col("#c98a5a"), col("#7a4520"), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, p); p.shader = null
        p.color = col("#f6e8d4")
        when (art) {
            0 -> { // a cat face in the foam
                canvas.drawCircle(cx, cy + r * 0.05f, r * 0.5f, p)
                path.reset(); path.moveTo(cx - r * 0.45f, cy - r * 0.15f); path.lineTo(cx - r * 0.38f, cy - r * 0.62f); path.lineTo(cx - r * 0.1f, cy - r * 0.4f); path.close()
                path.moveTo(cx + r * 0.45f, cy - r * 0.15f); path.lineTo(cx + r * 0.38f, cy - r * 0.62f); path.lineTo(cx + r * 0.1f, cy - r * 0.4f); path.close()
                canvas.drawPath(path, p)
                p.color = col("#9a5a2e"); canvas.drawCircle(cx - r * 0.18f, cy, r * 0.06f, p); canvas.drawCircle(cx + r * 0.18f, cy, r * 0.06f, p)
            }
            1 -> { // a heart
                path.reset(); path.moveTo(cx, cy + r * 0.5f)
                path.cubicTo(cx - r * 0.8f, cy, cx - r * 0.4f, cy - r * 0.55f, cx, cy - r * 0.2f)
                path.cubicTo(cx + r * 0.4f, cy - r * 0.55f, cx + r * 0.8f, cy, cx, cy + r * 0.5f); canvas.drawPath(path, p)
            }
            else -> { // a leaf
                for (k in 0 until 6) { val y = cy - r * 0.5f + k * r * 0.18f; val ww = r * (0.5f - k * 0.06f); canvas.drawOval(cx - ww, y - r * 0.06f, cx + ww, y + r * 0.06f, p) }
                p.color = col("#9a5a2e"); canvas.drawRect(cx - r * 0.02f, cy - r * 0.55f, cx + r * 0.02f, cy + r * 0.55f, p)
            }
        }
        // steam
        p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND
        for (k in 0 until 3) {
            val x = cx - r * 0.4f + k * r * 0.4f
            val age = (t * 0.35f + k / 3f) % 1f
            p.color = C.alpha(col("#b39a80"), 0.5f * (1f - age))
            path.reset(); path.moveTo(x, cy - r * 1.2f - age * 20 * d)
            path.quadTo(x + 10 * d * Math.sin(t * 2.0 + k).toFloat(), cy - r * 1.5f - age * 20 * d, x, cy - r * 1.8f - age * 20 * d)
            canvas.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
    }
}

// =================================================================== Vaporwave

/** Behind the app: a striped sunset sun over a pink grid that scrolls toward you. */
class SunsetGrid(ctx: Context) : Ticking(ctx, 40L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val hor = h * 0.62f
        val sr = w * 0.3f
        p.shader = LinearGradient(0f, hor - sr * 2, 0f, hor, col("#ffde59"), col("#ff71ce"), Shader.TileMode.CLAMP)
        canvas.save(); canvas.clipRect(0f, 0f, w, hor)
        canvas.drawCircle(w / 2, hor - sr * 0.3f, sr, p)
        p.shader = null; p.color = C.BG
        for (k in 0 until 6) { val y = hor - sr * 0.3f + k * sr * 0.12f; canvas.drawRect(0f, y, w, y + (2 + k) * d, p) }
        canvas.restore()
        p.color = C.alpha(col("#ff71ce"), 0.45f); p.strokeWidth = 1.2f * d
        for (k in -12..12) canvas.drawLine(w / 2 + k * w * 0.02f, hor, w / 2 + k * w * 0.25f, h, p)
        val off = (t * 0.5f) % 1f
        for (k in 0 until 12) { val z = k + off; val y = hor + (h - hor) * (z * z) / 144f; canvas.drawLine(0f, y, w, y, p) }
        p.color = C.alpha(C.BG, 0.55f); canvas.drawRect(0f, 0f, w, h, p)
    }
}

/** A wireframe cube turning over big katakana for "cat". Tap for a glitch. */
class VaporHero(ctx: Context) : TapHero(ctx, Personality.Say.VAPOR_DESC) {
    var onGlitch: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private var glitch = -1f
    override fun tap() { glitch = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onGlitch?.invoke() }
    override fun tick(s: Float) { if (glitch >= 0f) { glitch += s; if (glitch > 0.6f) glitch = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        txt.textSize = h * 0.42f
        val jx = if (glitch >= 0f) (Math.random().toFloat() - 0.5f) * 14 * d else 0f
        txt.color = C.alpha(col("#01cdfe"), 0.55f); canvas.drawText("ネコ", w / 2 - 3 * d + jx, h * 0.68f, txt)
        txt.color = C.alpha(col("#ff71ce"), 0.55f); canvas.drawText("ネコ", w / 2 + 3 * d - jx, h * 0.68f, txt)
        txt.color = C.alpha(Color.WHITE, 0.25f); canvas.drawText("ネコ", w / 2, h * 0.68f, txt)
        // the cube
        val s = minOf(w, h) * 0.2f
        val a = t * 0.7; val b = t * 0.4
        val pts = Array(8) { i -> floatArrayOf(if (i and 1 == 0) -1f else 1f, if (i and 2 == 0) -1f else 1f, if (i and 4 == 0) -1f else 1f) }
        val sx = FloatArray(8); val sy = FloatArray(8)
        for (i in 0 until 8) {
            val (x, y, z) = Triple(pts[i][0], pts[i][1], pts[i][2])
            val x1 = x * Math.cos(a).toFloat() - z * Math.sin(a).toFloat(); val z1 = x * Math.sin(a).toFloat() + z * Math.cos(a).toFloat()
            val y1 = y * Math.cos(b).toFloat() - z1 * Math.sin(b).toFloat()
            sx[i] = w * 0.78f + x1 * s * 0.6f; sy[i] = h * 0.28f + y1 * s * 0.6f
        }
        p.color = col("#05ffa1"); p.strokeWidth = 1.5f * d
        for (i in 0 until 8) for (k in intArrayOf(1, 2, 4)) { val j = i xor k; if (j > i) canvas.drawLine(sx[i], sy[i], sx[j], sy[j], p) }
        if (glitch >= 0f) {
            txt.textSize = 18 * d; txt.color = Color.WHITE
            canvas.drawText("ＡＥＳＴＨＥＴＩＣ", w / 2, h * 0.92f, txt)
        }
    }
}

// =================================================================== Garage Rock

/** An amp stack with VU needles bouncing. Tap for a power chord. */
class AmpHero(ctx: Context) : TapHero(ctx, Personality.Say.AMP_DESC) {
    var onChord: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("cursive", Typeface.BOLD) }
    private var chord = -1f
    override fun tap() { chord = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onChord?.invoke() }
    override fun tick(s: Float) { if (chord >= 0f) { chord += s; if (chord > 1.4f) chord = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val shake = if (chord in 0f..0.3f) (Math.random().toFloat() - 0.5f) * 6 * d else 0f
        canvas.save(); canvas.translate(shake, 0f)
        val l = w * 0.18f; val r = w * 0.82f; val top = h * 0.06f; val bot = h * 0.96f
        p.color = col("#1a1612"); canvas.drawRoundRect(l, top, r, bot, 8 * d, 8 * d, p)
        p.color = col("#3a2f22"); canvas.drawRect(l + 6 * d, top + 6 * d, r - 6 * d, top + h * 0.2f, p)
        txt.textSize = 16 * d; txt.color = col("#e0b33c"); canvas.drawText("Catbury", w / 2, top + h * 0.15f, txt)
        // knobs
        p.color = col("#d9cdb8")
        for (k in 0 until 6) canvas.drawCircle(l + 18 * d + k * (r - l - 36 * d) / 5f, top + h * 0.24f, 4 * d, p)
        // speakers: two cones that pump
        val pump = if (chord >= 0f) (1f + 0.08f * Math.sin(chord * 40.0).toFloat() * (1f - chord / 1.4f)) else 1f
        for (k in 0..1) {
            val cx = w / 2 + (if (k == 0) -1 else 1) * (r - l) * 0.22f; val cy = h * 0.62f
            val rr = minOf((r - l) * 0.2f, h * 0.22f)
            p.color = col("#2b241c"); canvas.drawCircle(cx, cy, rr * 1.05f, p)
            p.color = col("#0d0b09"); canvas.drawCircle(cx, cy, rr * 0.95f * pump, p)
            p.color = col("#3d342a"); canvas.drawCircle(cx, cy, rr * 0.35f * pump, p)
        }
        // VU meter needles
        for (k in 0..1) {
            val cx = w / 2 + (k * 2 - 1) * (r - l) * 0.28f; val cy = top + h * 0.18f
            val lvl = if (chord >= 0f) 0.9f else 0.25f + 0.2f * Math.abs(Math.sin(t * (3.0 + k))).toFloat()
            val ang = Math.toRadians(220.0 + lvl * 100.0)
            p.color = col("#f2e9dc"); canvas.drawRect(cx - 16 * d, cy - 10 * d, cx + 16 * d, cy + 2 * d, p)
            p.color = col("#c0392b"); p.strokeWidth = 1.5f * d
            canvas.drawLine(cx, cy, cx + Math.cos(ang).toFloat() * 12 * d, cy + Math.sin(ang).toFloat() * 12 * d, p)
        }
        canvas.restore()
        if (chord >= 0f) {
            txt.textSize = 22 * d; txt.color = C.alpha(col("#e0b33c"), 1f - chord / 1.4f)
            canvas.drawText("♪♫", w / 2, top + h * 0.45f - chord * 30 * d, txt)
        }
    }
}

// =================================================================== Toolpath (CNC)

class Blueprint(private val d: Float) : Drawable() {
    private val p = Paint()
    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawColor(C.BG)
        p.color = C.alpha(Color.WHITE, 0.05f)
        var x = 0f; while (x < b.width()) { canvas.drawRect(x, 0f, x + d, b.height().toFloat(), p); x += 12 * d }
        var y = 0f; while (y < b.height()) { canvas.drawRect(0f, y, b.width().toFloat(), y + d, p); y += 12 * d }
        p.color = C.alpha(Color.WHITE, 0.1f)
        x = 0f; while (x < b.width()) { canvas.drawRect(x, 0f, x + d, b.height().toFloat(), p); x += 60 * d }
        y = 0f; while (y < b.height()) { canvas.drawRect(0f, y, b.width().toFloat(), y + d, p); y += 60 * d }
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/** A machine engraving the cat's outline, with its G-code scrolling by. Tap for a feed override. */
class CncHero(ctx: Context) : TapHero(ctx, Personality.Say.CNC_DESC) {
    var onOverride: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE }
    // the outline, in units of 0..1
    private val pts = floatArrayOf(0.2f, 0.85f, 0.15f, 0.5f, 0.2f, 0.12f, 0.38f, 0.32f, 0.62f, 0.32f, 0.8f, 0.12f, 0.85f, 0.5f, 0.8f, 0.85f, 0.2f, 0.85f)
    private var prog = 0f
    private var feed = 1f
    override fun tap() { feed = if (feed > 1f) 1f else 2.5f; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); if (feed > 1f) onOverride?.invoke() }
    override fun tick(s: Float) { prog += s * 0.12f * feed; if (prog > 1.3f) prog = 0f; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val bx = w * 0.05f; val by = h * 0.08f; val bw = w * 0.5f; val bh = h * 0.84f
        p.color = col("#8aa0b8"); canvas.drawRect(bx, by, bx + bw, by + bh, p)          // the stock
        p.color = col("#a9bbcf"); canvas.drawRect(bx + 3 * d, by + 3 * d, bx + bw - 3 * d, by + bh - 3 * d, p)
        val segs = pts.size / 2 - 1
        val upto = (prog.coerceAtMost(1f) * segs)
        p.color = col("#3d5068"); p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND
        var tx = bx + pts[0] * bw; var ty = by + pts[1] * bh
        for (i in 0 until segs) {
            val f = (upto - i).coerceIn(0f, 1f); if (f <= 0f) break
            val x0 = bx + pts[i * 2] * bw; val y0 = by + pts[i * 2 + 1] * bh
            val x1 = bx + pts[i * 2 + 2] * bw; val y1 = by + pts[i * 2 + 3] * bh
            tx = x0 + (x1 - x0) * f; ty = y0 + (y1 - y0) * f
            canvas.drawLine(x0, y0, tx, ty, p)
        }
        if (prog >= 1f) { p.color = C.AMBER; canvas.drawCircle(bx + 0.38f * bw, by + 0.55f * bh, 4 * d, p); canvas.drawCircle(bx + 0.62f * bw, by + 0.55f * bh, 4 * d, p) }
        // the spindle
        p.color = C.GEM; canvas.drawCircle(tx, ty, 5 * d, p)
        p.color = C.alpha(C.GEM, 0.35f); canvas.drawRect(tx - 2 * d, by - 8 * d, tx + 2 * d, ty, p)
        // the program
        txt.textSize = 10.5f * d
        val start = ((prog * 40).toInt()).coerceAtLeast(0)
        for (k in 0 until 9) {
            val n = start + k
            val i = n % segs
            val line = if (k == 0) "N%03d G1 X%.2f Y%.2f F%d".format(n, pts[i * 2 + 2] * 60, (1 - pts[i * 2 + 3]) * 60, (600 * feed).toInt())
                else "N%03d G1 X%.2f Y%.2f".format(n, pts[i * 2 + 2] * 60, (1 - pts[i * 2 + 3]) * 60)
            txt.color = if (k == 0) C.GEM else C.alpha(C.TEXT, 0.75f - k * 0.07f)
            canvas.drawText(line, w * 0.58f, h * 0.14f + k * 16 * d, txt)
        }
        txt.color = C.TEXT_MUTED
        canvas.drawText("FEED ${(feed * 100).toInt()}%", w * 0.58f, h * 0.95f, txt)
    }
}

// =================================================================== Campfire

class Forest(ctx: Context) : Ticking(ctx, 60L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(4)
        p.color = C.alpha(Color.WHITE, 0.5f)
        repeat(50) { canvas.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.5f, (0.5f + r.nextFloat()) * d, p) }
        p.color = col("#08100b")
        var x = -20 * d
        while (x < w + 20 * d) {
            val th = (60 + r.nextFloat() * 70) * d; val tw = th * 0.35f
            path.reset(); path.moveTo(x, h); path.lineTo(x + tw / 2, h - th); path.lineTo(x + tw, h); path.close()
            canvas.drawPath(path, p)
            x += tw * 0.7f
        }
        if (!calm) for (k in 0 until 10) {
            val fx = (r.nextFloat() * w + Math.sin(t * 0.5 + k).toFloat() * 30 * d)
            val fy = h * (0.5f + r.nextFloat() * 0.4f) + Math.cos(t * 0.7 + k).toFloat() * 20 * d
            val glow = 0.5f + 0.5f * Math.sin(t * 2.0 + k * 1.7).toFloat()
            p.color = C.alpha(col("#e9ff7a"), 0.7f * glow)
            canvas.drawCircle(fx, fy, 2 * d, p)
        }
    }
}

/** A campfire: flames, logs and sparks. Tap to poke it. */
class FireHero(ctx: Context) : TapHero(ctx, Personality.Say.FIRE_DESC) {
    var onPoke: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val sparks = ArrayList<FloatArray>()
    private val rnd = java.util.Random()
    private var pokes = 0
    override fun tap() {
        repeat(18) { sparks.add(floatArrayOf(0f, 0f, (rnd.nextFloat() - 0.5f) * 80f, -60f - rnd.nextFloat() * 120f, 0f)) }
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onPoke?.invoke(++pokes)
    }
    override fun tick(s: Float) {
        if (rnd.nextFloat() < 0.3f) sparks.add(floatArrayOf(0f, 0f, (rnd.nextFloat() - 0.5f) * 20f, -40f - rnd.nextFloat() * 40f, 0f))
        val it = sparks.iterator()
        while (it.hasNext()) { val k = it.next(); k[0] += k[2] * s; k[1] += k[3] * s; k[4] += s; if (k[4] > 1.6f) it.remove() }
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cx = w / 2; val base = h * 0.82f
        p.shader = RadialGradient(cx, base - 30 * d, w * 0.5f, C.alpha(col("#ff9f43"), 0.35f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, base - 30 * d, w * 0.5f, p); p.shader = null
        // stones and logs
        p.color = col("#4a4a44")
        for (k in -3..3) canvas.drawOval(cx + k * 16 * d - 9 * d, base + 2 * d, cx + k * 16 * d + 9 * d, base + 14 * d, p)
        p.color = col("#6b4a2a"); p.strokeWidth = 10 * d; p.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(cx - 40 * d, base + 4 * d, cx + 30 * d, base - 12 * d, p); canvas.drawLine(cx + 40 * d, base + 4 * d, cx - 30 * d, base - 12 * d, p)
        // flames: three layers of flickering tongues
        val cols = intArrayOf(col("#ff5a1f"), col("#ff9f43"), col("#ffe27a"))
        for (layer in 0..2) {
            val fh = (95 - layer * 25) * d; val fw = (42 - layer * 11) * d
            p.color = cols[layer]
            for (k in -1..1) {
                val flick = 1f + 0.15f * Math.sin(t * (9.0 + layer + k * 2) + k).toFloat()
                val x = cx + k * fw * 0.55f
                val hh = fh * flick * (if (k == 0) 1f else 0.7f)
                path.reset(); path.moveTo(x - fw * 0.5f, base - 6 * d)
                path.quadTo(x - fw * 0.6f, base - hh * 0.5f, x + Math.sin(t * 5.0 + k).toFloat() * 6 * d, base - hh)
                path.quadTo(x + fw * 0.6f, base - hh * 0.5f, x + fw * 0.5f, base - 6 * d); path.close()
                canvas.drawPath(path, p)
            }
        }
        for (k in sparks) {
            p.color = C.alpha(col("#ffd166"), 1f - k[4] / 1.6f)
            canvas.drawCircle(cx + k[0] * d, base - 40 * d + k[1] * d, 1.6f * d, p)
        }
    }
}

// =================================================================== Deep Sea

class MarineSnow(ctx: Context) : Ticking(ctx, 60L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(11)
        p.color = C.alpha(Color.WHITE, 0.25f)
        repeat(60) {
            val x = (r.nextFloat() * w + Math.sin(t * 0.3 + it).toFloat() * 10 * d)
            val y = (r.nextFloat() * h + t * (4 + r.nextFloat() * 8) * d) % h
            canvas.drawCircle(x, y, (0.6f + r.nextFloat()) * d, p)
        }
        // a jellyfish drifting, glowing
        val jx = w * 0.8f + Math.sin(t * 0.2).toFloat() * 20 * d; val jy = h * 0.3f + Math.sin(t * 0.5).toFloat() * 30 * d
        val glow = 0.3f + 0.2f * Math.sin(t * 1.5).toFloat()
        p.shader = RadialGradient(jx, jy, 40 * d, C.alpha(col("#7a5cff"), glow), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(jx, jy, 40 * d, p); p.shader = null
        p.color = C.alpha(col("#b9a8ff"), glow + 0.2f)
        canvas.drawArc(jx - 14 * d, jy - 12 * d, jx + 14 * d, jy + 12 * d, 180f, 180f, true, p)
        p.strokeWidth = d
        for (k in -2..2) canvas.drawLine(jx + k * 5 * d, jy, jx + k * 5 * d + Math.sin(t * 2.0 + k).toFloat() * 4 * d, jy + 26 * d, p)
    }
}

/** The dark of the deep, the cat's eyes, and a glowing lure swinging above. Tap to flash the lure. */
class AnglerHero(ctx: Context) : TapHero(ctx, Personality.Say.ANGLER_DESC) {
    var onLure: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var flash = -1f
    override fun tap() { flash = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onLure?.invoke() }
    override fun tick(s: Float) { if (flash >= 0f) { flash += s; if (flash > 2.5f) flash = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val ax = w / 2; val ay = h * 0.42f
        val lx = ax + Math.sin(t * 0.9).toFloat() * 40 * d; val ly = h * 0.14f + Math.cos(t * 1.3).toFloat() * 6 * d
        p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = col("#2f5574")
        path.reset(); path.moveTo(ax, ay - 20 * d); path.quadTo(ax, ly - 20 * d, lx, ly); canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        val big = if (flash >= 0f) 1f + (1f - flash / 2.5f) * 1.5f else 1f
        p.shader = RadialGradient(lx, ly, 50 * d * big, C.alpha(col("#3cf0d0"), 0.6f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(lx, ly, 50 * d * big, p); p.shader = null
        p.color = col("#d8fff6"); canvas.drawCircle(lx, ly, 5 * d, p)
        // little fish drawn to the light
        if (flash >= 0f) for (k in 0 until 5) {
            val a = t * 1.5 + k * 1.25
            val fx = lx + Math.cos(a).toFloat() * (30 + k * 6) * d; val fy = ly + Math.sin(a).toFloat() * (20 + k * 4) * d + 20 * d
            p.color = C.alpha(col("#9cf0ff"), 0.9f); canvas.drawOval(fx - 5 * d, fy - 2 * d, fx + 5 * d, fy + 2 * d, p)
        }
    }
}

// =================================================================== Arcade

/** The high-score board: the cat's numbers as arcade scores, and INSERT COIN blinking. Tap to play. */
class ArcadeHero(ctx: Context) : TapHero(ctx, Personality.Say.ARCADE_DESC, 100L) {
    var onCoin: (() -> Unit)? = null
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE }
    private val p = Paint()
    override fun tap() { performHapticFeedback(HapticFeedbackConstants.CONFIRM); onCoin?.invoke() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#05040b"); canvas.drawRoundRect(0f, 0f, w, h, 10 * d, 10 * d, p)
        txt.textAlign = Paint.Align.CENTER; txt.textSize = 18 * d; txt.color = col("#ff3df2")
        canvas.drawText("HI-SCORES", w / 2, 30 * d, txt)
        val st = context.getSharedPreferences("stats", Context.MODE_PRIVATE)
        val rows = listOf("CAT" to Achievements.count(context, "snake_best") * 100, "SAV" to st.getInt("saves", 0) * 1000,
            "PET" to Achievements.count(context, "pets") * 250, "TAP" to st.getInt("reads", 0) * 500, "YOU" to Achievements.unlockedCount(context) * 777)
            .sortedByDescending { it.second }
        val colors = intArrayOf(col("#ffe14a"), col("#3cf0d0"), col("#ff8a1f"), col("#7ab8ff"), col("#f4f2ff"))
        txt.textSize = 14 * d
        rows.forEachIndexed { i, (name, score) ->
            txt.color = colors[i]
            txt.textAlign = Paint.Align.LEFT; canvas.drawText("${i + 1}. $name", w * 0.18f, 60 * d + i * 22 * d, txt)
            txt.textAlign = Paint.Align.RIGHT; canvas.drawText("%07d".format(score.coerceAtMost(9_999_999)), w * 0.82f, 60 * d + i * 22 * d, txt)
        }
        if ((t * 2).toInt() % 2 == 0) {
            txt.textAlign = Paint.Align.CENTER; txt.textSize = 14 * d; txt.color = col("#ffe14a")
            canvas.drawText("INSERT COIN (TAP)", w / 2, h - 14 * d, txt)
        }
        p.color = C.alpha(Color.BLACK, 0.25f)
        var y = 0f; while (y < h) { canvas.drawRect(0f, y, w, y + d, p); y += 3 * d }
    }
}

/** Snake: swipe (or use the arrows) to turn; eat the fish; don't bite yourself. */
class SnakeGame(ctx: Context) : SoundView(ctx, 33L) {
    var onScore: ((Int) -> Unit)? = null
    var onGold: (() -> Unit)? = null
    var paused = false
    private var gold = -1
    private var goldT = 0f
    var onOver: ((Int) -> Unit)? = null
    val cols = 16; val rows = 20
    private val body = ArrayList<Int>()
    private var dir = 1; private var next = 1
    private var food = 0
    private var acc = 0f
    var score = 0
        private set
    private var over = false
    private var downX = 0f; private var downY = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.CENTER }
    private val rnd = java.util.Random()

    init { isClickable = true; contentDescription = Personality.Say.SNAKE_DESC; accessibilityDelegate = ButtonRole; reset() }

    fun reset() {
        body.clear(); for (k in 0 until 4) body.add((rows / 2) * cols + 4 - k)
        dir = 1; next = 1; score = 0; over = false; paused = false; gold = -1; place()
    }
    private fun place() { do { food = rnd.nextInt(cols * rows) } while (food in body) }
    private fun placeGold() { do { gold = rnd.nextInt(cols * rows) } while (gold in body || gold == food); goldT = 5f }
    /** 0 up, 1 right, 2 down, 3 left. */
    fun turn(to: Int) { if ((to + 2) % 4 != dir) next = to; if (over) reset() }

    override fun performClick(): Boolean { super.performClick(); if (over) reset() else { paused = !paused; invalidate() }; return true }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_UP -> {
                val dx = e.x - downX; val dy = e.y - downY
                if (Math.abs(dx) < 20 && Math.abs(dy) < 20) performClick()
                else if (Math.abs(dx) > Math.abs(dy)) turn(if (dx > 0) 1 else 3) else turn(if (dy > 0) 2 else 0)
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    override fun tick(s: Float) {
        if (over || paused) { invalidate(); return }
        if (gold >= 0) { goldT -= s; if (goldT <= 0f) gold = -1 }
        acc += s
        val speed = maxOf(0.07f, 0.16f - score * 0.003f)
        if (acc < speed) return
        acc = 0f
        dir = next
        val head = body[0]
        val hx = head % cols; val hy = head / cols
        val nx = hx + when (dir) { 1 -> 1; 3 -> -1; else -> 0 }; val ny = hy + when (dir) { 2 -> 1; 0 -> -1; else -> 0 }
        val nh = ny * cols + nx
        if (nx !in 0 until cols || ny !in 0 until rows || nh in body.dropLast(1)) {
            over = true; gold = -1; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); synth.play(Sounds.kick, 0.6f); onOver?.invoke(score); invalidate(); return
        }
        body.add(0, nh)
        if (nh == food) {
            score++; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); synth.play(Sounds.pop, 0.4f); onScore?.invoke(score); place()
            if (score >= 3 && gold < 0 && rnd.nextFloat() < 0.25f) placeGold()
        } else if (nh == gold) {
            score += 3; gold = -1; performHapticFeedback(HapticFeedbackConstants.CONFIRM); synth.play(Sounds.blip, 0.5f); onGold?.invoke(); onScore?.invoke(score)
        } else body.removeAt(body.size - 1)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cs = minOf(width.toFloat() / cols, height.toFloat() / rows)
        val ox = (width - cs * cols) / 2; val oy = (height - cs * rows) / 2
        p.color = col("#0b0a18"); canvas.drawRect(ox, oy, ox + cs * cols, oy + cs * rows, p)
        p.color = col("#ff8a1f")
        val fx = ox + (food % cols) * cs; val fy = oy + (food / cols) * cs
        canvas.drawOval(fx + cs * 0.15f, fy + cs * 0.3f, fx + cs * 0.75f, fy + cs * 0.7f, p)
        canvas.drawRect(fx + cs * 0.7f, fy + cs * 0.35f, fx + cs * 0.92f, fy + cs * 0.65f, p)
        body.forEachIndexed { i, c ->
            p.color = if (i == 0) col("#ff3df2") else mixC(col("#3cf0d0"), col("#1a7a6a"), i / (body.size + 4f))
            val x = ox + (c % cols) * cs; val y = oy + (c / cols) * cs
            canvas.drawRoundRect(x + 1, y + 1, x + cs - 1, y + cs - 1, cs * 0.3f, cs * 0.3f, p)
        }
        txt.textSize = 14 * d; txt.color = col("#ffe14a")
        canvas.drawText("SCORE %03d".format(score), width / 2f, oy + 18 * d, txt)
        if (gold >= 0) {
            val gx = ox + (gold % cols) * cs; val gy = oy + (gold / cols) * cs
            val sh = (Math.sin(t * 10.0) * 0.5 + 0.5).toFloat()
            p.color = mixC(col("#ffd54a"), Color.WHITE, sh * 0.5f)
            canvas.drawOval(gx + cs * 0.1f, gy + cs * 0.25f, gx + cs * 0.75f, gy + cs * 0.75f, p)
            canvas.drawRect(gx + cs * 0.7f, gy + cs * 0.3f, gx + cs * 0.95f, gy + cs * 0.7f, p)
            p.color = C.alpha(col("#ffd54a"), 0.8f); canvas.drawRect(ox, oy + cs * rows - 3 * d, ox + cs * cols * (goldT / 5f), oy + cs * rows, p)
        }
        if (paused && !over) { txt.textSize = 22 * d; txt.color = Color.WHITE; canvas.drawText("PAUSED", width / 2f, height / 2f, txt)
            txt.textSize = 12 * d; canvas.drawText("TAP TO GO ON", width / 2f, height / 2f + 22 * d, txt) }
        if (over) { txt.textSize = 22 * d; txt.color = Color.WHITE; canvas.drawText("GAME OVER", width / 2f, height / 2f, txt)
            txt.textSize = 12 * d; canvas.drawText("TAP TO PLAY AGAIN", width / 2f, height / 2f + 22 * d, txt) }
    }
}

internal fun MainActivity.openSnake() { screen = MainActivity.Screen.SNAKE; render() }
internal fun MainActivity.leaveSnake() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.snakeScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveSnake() })
    head.addView(screenTitle("snake").apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    val best = Achievements.count(this, "snake_best")
    val info = caption(Personality.Say.SNAKE_SUB.format(best))
    content.addView(info, lpm(0, 10))
    val game = SnakeGame(this)
    game.onScore = { s -> if (s >= 10) achieve("snake10"); if (s >= 25) achieve("snake25"); if (s >= 50) achieve("snake50") }
    game.onGold = { achieve("golden_fish") }
    game.onOver = { s ->
        if (s > Achievements.count(this, "snake_best")) { while (Achievements.count(this, "snake_best") < s) Achievements.bump(this, "snake_best") }
        info.text = Personality.Say.SNAKE_SUB.format(Achievements.count(this, "snake_best"))
    }
    content.addView(game, lin(-1, dp(400)).apply { setMargins(0, 0, 0, dp(10)) })
    val pad = row()
    for ((label, to) in listOf("◀" to 3, "▲" to 0, "▼" to 2, "▶" to 1)) {
        pad.addView(Btn(this, label, Btn.QUIET).tap { game.turn(to) }.apply { contentDescription = listOf("Up", "Right", "Down", "Left")[to] },
            lin(0, -2, 1f).apply { if (to != 1) setMargins(0, 0, dp(6), 0) })
    }
    content.addView(pad, lpm(0, 24))
}

// =================================================================== Cottage Garden

class Butterflies(ctx: Context) : Ticking(ctx, 50L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(12)
        repeat(7) {
            p.color = C.alpha(intArrayOf(col("#a8d18d"), col("#f7c6d0"), col("#cfe3b5"))[it % 3], 0.35f)
            canvas.drawCircle(r.nextFloat() * w, r.nextFloat() * h, (40 + r.nextFloat() * 80) * d, p)
        }
        if (calm) return
        for (k in 0 until 4) {
            val x = ((t * (12 + k * 4) * d + k * w / 4) % (w + 40 * d)) - 20 * d
            val y = h * (0.2f + k * 0.18f) + Math.sin(t * 1.3 + k).toFloat() * 20 * d
            val flap = Math.abs(Math.sin(t * 9.0 + k)).toFloat()
            p.color = intArrayOf(col("#f4a261"), col("#e98aa0"), col("#9ec5ff"), col("#ffd166"))[k]
            canvas.drawOval(x - 8 * d * flap, y - 6 * d, x, y + 2 * d, p); canvas.drawOval(x, y - 6 * d, x + 8 * d * flap, y + 2 * d, p)
            p.color = col("#3a2e22"); canvas.drawRect(x - 0.6f * d, y - 5 * d, x + 0.6f * d, y + 3 * d, p)
        }
    }
}

/** A potted plant that grows a little with every five saves. Tap to water it. */
class PlantHero(ctx: Context) : TapHero(ctx, Personality.Say.PLANT_DESC) {
    var onWater: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var water = -1f
    override fun tap() { water = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onWater?.invoke() }
    override fun tick(s: Float) { if (water >= 0f) { water += s; if (water > 1.5f) water = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val saves = context.getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("saves", 0)
        val stage = minOf(6, 1 + saves / 5)
        val cx = w / 2; val potTop = h * 0.7f
        // stem and leaves
        val sway = Math.sin(t * 1.2).toFloat() * (if (water >= 0f) 6f else 2f) * d
        val stemH = h * (0.1f + stage * 0.08f)
        p.style = Paint.Style.STROKE; p.strokeWidth = 4 * d; p.color = col("#3d7a35"); p.strokeCap = Paint.Cap.ROUND
        path.reset(); path.moveTo(cx, potTop); path.quadTo(cx + sway, potTop - stemH * 0.5f, cx + sway * 1.5f, potTop - stemH); canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        for (k in 0 until stage) {
            val y = potTop - stemH * (0.2f + k * 0.13f); val side = if (k % 2 == 0) -1 else 1
            p.color = if (k % 2 == 0) col("#5aa04a") else col("#7fb069")
            canvas.save(); canvas.rotate(side * 35f, cx + sway * (k / 6f), y)
            canvas.drawOval(cx + sway * (k / 6f), y - 6 * d, cx + sway * (k / 6f) + side * 26 * d, y + 6 * d, p)
            canvas.restore()
        }
        if (stage >= 6) {
            val fx = cx + sway * 1.5f; val fy = potTop - stemH
            p.color = col("#e98aa0")
            for (k in 0 until 6) { val a = k * Math.PI / 3 + t * 0.2; canvas.drawCircle(fx + Math.cos(a).toFloat() * 9 * d, fy + Math.sin(a).toFloat() * 9 * d, 7 * d, p) }
            p.color = col("#ffd166"); canvas.drawCircle(fx, fy, 6 * d, p)
        }
        // the pot
        p.color = col("#c2683a")
        path.reset(); path.moveTo(cx - 34 * d, potTop); path.lineTo(cx + 34 * d, potTop); path.lineTo(cx + 26 * d, h * 0.96f); path.lineTo(cx - 26 * d, h * 0.96f); path.close()
        canvas.drawPath(path, p)
        p.color = col("#a9532c"); canvas.drawRect(cx - 38 * d, potTop - 6 * d, cx + 38 * d, potTop + 6 * d, p)
        // watering
        if (water >= 0f) {
            p.color = C.alpha(col("#8fc7ff"), 1f - water / 1.5f)
            for (k in 0 until 8) canvas.drawCircle(cx - 20 * d + k * 6 * d, potTop - stemH - 20 * d + ((water * 120 + k * 13) % 60) * d, 2 * d, p)
        }
    }
}

// =================================================================== Rainy Day

class Rain(ctx: Context) : Ticking(ctx, 40L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = java.util.Random()
    private var flash = 0f
    init { RainLevel.load(ctx) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) {
        if (calm) return
        val lv = RainLevel.level
        if (flash > 0f) flash -= s * 2f else if (rnd.nextFloat() < floatArrayOf(0f, 0.002f, 0.004f, 0.012f)[lv]) flash = 1f
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(21)
        p.strokeWidth = d; p.strokeCap = Paint.Cap.ROUND
        repeat(intArrayOf(20, 70, 110, 160)[RainLevel.level]) {
            val x = r.nextFloat() * w; val sp = (300 + r.nextFloat() * 300) * d * (if (RainLevel.level == 3) 1.4f else 1f)
            val y = (r.nextFloat() * h + t * sp) % (h + 40 * d) - 20 * d
            p.color = C.alpha(col("#9fb6d8"), 0.25f)
            canvas.drawLine(x, y, x - 2 * d, y + 14 * d, p)
        }
        // drops on the glass, sliding slowly
        repeat(18) {
            val x = r.nextFloat() * w; val y = (r.nextFloat() * h + t * (6 + r.nextFloat() * 10) * d) % h
            p.color = C.alpha(col("#c9d8ee"), 0.22f); canvas.drawCircle(x, y, (2 + r.nextFloat() * 3) * d, p)
        }
        if (flash > 0f) { p.color = C.alpha(Color.WHITE, 0.25f * flash); canvas.drawRect(0f, 0f, w, h, p) }
    }
}

/** A rainy window, a steaming mug and the cat on the sill. Tap for thunder. */
class WindowHero(ctx: Context) : TapHero(ctx, Personality.Say.WINDOW_DESC) {
    var onThunder: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var flash = -1f
    override fun tap() { flash = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onThunder?.invoke() }
    override fun tick(s: Float) { if (flash >= 0f) { flash += s; if (flash > 0.8f) flash = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val l = w * 0.1f; val r = w * 0.9f; val top = h * 0.04f; val sill = h * 0.8f
        val bright = if (flash in 0f..0.15f || flash in 0.3f..0.4f) 1f else 0f
        p.color = mixC(col("#2a3a52"), col("#d8e4f5"), bright * 0.8f)
        canvas.drawRect(l, top, r, sill, p)
        // rain outside
        val rr = java.util.Random(3)
        p.strokeWidth = d; p.color = C.alpha(col("#9fb6d8"), 0.5f)
        repeat(40) { val x = l + rr.nextFloat() * (r - l); val y = top + ((rr.nextFloat() * (sill - top) + t * 220 * d) % (sill - top)); canvas.drawLine(x, y, x - 2 * d, y + 10 * d, p) }
        // frame and sill
        p.color = col("#4a3a2c"); p.strokeWidth = 6 * d
        canvas.drawLine(l, top, r, top, p); canvas.drawLine(l, top, l, sill, p); canvas.drawLine(r, top, r, sill, p)
        p.strokeWidth = 4 * d; canvas.drawLine((l + r) / 2, top, (l + r) / 2, sill, p); canvas.drawLine(l, (top + sill) / 2, r, (top + sill) / 2, p)
        p.color = col("#5c4a38"); canvas.drawRect(l - 10 * d, sill, r + 10 * d, sill + 12 * d, p)
        // the cat's silhouette on the sill (its eyes are drawn over this)
        p.color = col("#0f141c")
        val cx = l + 44 * d
        canvas.drawOval(cx - 22 * d, sill - 34 * d, cx + 22 * d, sill + 2 * d, p)
        canvas.drawCircle(cx, sill - 40 * d, 15 * d, p)
        path.reset(); path.moveTo(cx - 14 * d, sill - 44 * d); path.lineTo(cx - 11 * d, sill - 60 * d); path.lineTo(cx - 3 * d, sill - 52 * d); path.close()
        path.moveTo(cx + 14 * d, sill - 44 * d); path.lineTo(cx + 11 * d, sill - 60 * d); path.lineTo(cx + 3 * d, sill - 52 * d); path.close()
        canvas.drawPath(path, p)
        // a mug, steaming
        val mx = r - 50 * d
        p.color = col("#e8eef7"); canvas.drawRoundRect(mx - 14 * d, sill - 26 * d, mx + 14 * d, sill, 3 * d, 3 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d
        canvas.drawArc(mx + 10 * d, sill - 20 * d, mx + 22 * d, sill - 8 * d, -90f, 180f, false, p)
        p.color = C.alpha(Color.WHITE, 0.4f); p.strokeWidth = 2 * d
        for (k in 0..1) { val age = (t * 0.4f + k * 0.5f) % 1f
            path.reset(); path.moveTo(mx - 4 * d + k * 8 * d, sill - 30 * d - age * 10 * d)
            path.quadTo(mx + Math.sin(t * 2.0 + k).toFloat() * 6 * d, sill - 40 * d - age * 10 * d, mx - 2 * d + k * 6 * d, sill - 52 * d - age * 10 * d)
            canvas.drawPath(path, p) }
        p.style = Paint.Style.FILL
    }
}
