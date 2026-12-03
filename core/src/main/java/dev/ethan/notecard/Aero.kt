package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Furtiger Aero: the glossy, sky-blue optimism of the mid-2000s. Instead of flat colour, the whole
 * app is redrawn in glass: a sky behind everything (clouds, ribbons of light, rising bubbles and a
 * green hill), frosted glass panels, glossy capsule buttons that glow from below, a cat whose eyes
 * are glassy orbs with a reflection on the "floor", a liquid storage meter, and an aquarium.
 *
 * Everything here is drawn in code and original: no operating-system logos, wallpapers or icons.
 */
object Aero {
    fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * f).toInt().coerceIn(0, 255)
        return Color.argb(ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
    /** Towards white (or black), keeping the colour's own alpha. */
    fun lighter(c: Int, f: Float) = mix(c, (c and 0xFF000000.toInt()) or 0x00FFFFFF, f)
    fun darker(c: Int, f: Float) = mix(c, c and 0xFF000000.toInt(), f)

    /** Rounder corners in Aero (dp in, dp out). Fully round shapes stay round. */
    fun corner(r: Int): Int = if (r >= T.R_ROUND) r else minOf(r * 2, 18)

    val SKY: IntArray get() = Personality.AERO_SKY.map { Color.parseColor(it) }.toIntArray()
    private val SKY_STOPS = floatArrayOf(0f, 0.16f, 0.38f, 0.62f, 0.84f, 0.94f, 1f)

    /**
     * The glass version of a flat shape, picked by its colour: panels (SURFACE, MANTLE, CRUST) are
     * frosted glass, SURFACE2 is glossy silver, and the accent colours are glossy capsules.
     * Anything else stays flat (null).
     */
    fun glass(ctx: Context, color: Int, rDp: Int, strokeColor: Int, strokeDp: Int, topOnly: Boolean = false): Drawable? {
        val d = ctx.resources.displayMetrics.density
        val (kind, a) = when (color) {
            C.SURFACE -> Glass.PANEL to 0.74f
            C.MANTLE -> Glass.PANEL to 0.62f
            C.CRUST -> Glass.PANEL to 0.92f
            C.SURFACE2 -> Glass.SILVER to 0.9f
            C.GEM, C.AMBER, C.GREEN, C.BLUE, C.RED -> Glass.GLOSSY to 1f
            else -> return null
        }
        return Glass(color, kind, if (topOnly) 0.96f else a, corner(rDp) * d, d, strokeColor, strokeDp * d, topOnly)
    }

    /** The sky behind everything. */
    class Sky : Drawable() {
        private val p = Paint()
        override fun onBoundsChange(b: Rect) {
            super.onBoundsChange(b)
            p.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), SKY, SKY_STOPS, Shader.TileMode.CLAMP)
        }
        override fun draw(canvas: Canvas) { canvas.drawRect(bounds, p) }
        override fun setAlpha(alpha: Int) { p.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { p.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }

    private val bubbleP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bubbleS = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sheen = Matrix()

    /** A soap bubble: almost clear, an iridescent rim turned by [angle], and a window-shaped highlight. */
    fun bubble(canvas: Canvas, cx: Float, cy: Float, r: Float, angle: Float = 0f, alpha: Float = 1f) {
        if (r <= 0.5f) return
        bubbleP.shader = RadialGradient(cx, cy, r, intArrayOf(C.alpha(Color.WHITE, 0.04f * alpha), C.alpha(Color.parseColor("#bfefff"), 0.10f * alpha), C.alpha(Color.parseColor("#7fd8ff"), 0.32f * alpha)),
            floatArrayOf(0f, 0.75f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, bubbleP)
        val sw = SweepGradient(cx, cy, intArrayOf(
            C.alpha(Color.parseColor("#6fe3ff"), 0.55f * alpha), C.alpha(Color.parseColor("#b18cff"), 0.45f * alpha),
            C.alpha(Color.parseColor("#ff8fd0"), 0.45f * alpha), C.alpha(Color.parseColor("#ffe17a"), 0.45f * alpha),
            C.alpha(Color.parseColor("#8cf5a0"), 0.45f * alpha), C.alpha(Color.parseColor("#6fe3ff"), 0.55f * alpha)), null)
        sheen.setRotate(angle, cx, cy)
        sw.setLocalMatrix(sheen)
        bubbleS.shader = sw
        bubbleS.strokeWidth = maxOf(1f, r * 0.07f)
        canvas.drawCircle(cx, cy, r - bubbleS.strokeWidth / 2f, bubbleS)
        bubbleS.shader = null
        bubbleP.shader = null
        // highlights: a bright crescent up top-left, a small one bottom-right
        bubbleP.color = C.alpha(Color.WHITE, 0.75f * alpha)
        canvas.save()
        canvas.rotate(-35f, cx, cy)
        canvas.drawOval(cx - r * 0.42f, cy - r * 0.80f, cx + r * 0.22f, cy - r * 0.52f, bubbleP)
        canvas.restore()
        bubbleP.color = C.alpha(Color.WHITE, 0.45f * alpha)
        canvas.drawCircle(cx + r * 0.52f, cy + r * 0.50f, r * 0.10f, bubbleP)
    }

    private val orbP = Paint(Paint.ANTI_ALIAS_FLAG)

    /** A glossy orb: a lit sphere with a glow from below and a gloss cap on top. */
    fun orb(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        orbP.shader = RadialGradient(cx, cy - r * 0.35f, r * 1.35f, intArrayOf(lighter(color, 0.35f), color, darker(color, 0.35f)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, orbP)
        orbP.shader = RadialGradient(cx, cy + r * 0.95f, r * 0.9f, C.alpha(lighter(color, 0.6f), 0.85f), C.alpha(color, 0f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, orbP)
        orbP.shader = LinearGradient(0f, cy - r * 0.95f, 0f, cy, C.alpha(Color.WHITE, 0.85f), C.alpha(Color.WHITE, 0.08f), Shader.TileMode.CLAMP)
        canvas.drawOval(cx - r * 0.72f, cy - r * 0.94f, cx + r * 0.72f, cy + r * 0.02f, orbP)
        orbP.shader = null
    }

    private val fishP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fishPath = Path()
    private val fishBody = RectF()

    /** A little glossy tropical fish, [len] long, facing right unless [left]. [wag] swings the tail. */
    fun fish(canvas: Canvas, x: Float, y: Float, len: Float, color: Int, left: Boolean, wag: Float, stripes: Boolean, glow: Boolean = false) {
        canvas.save()
        if (left) canvas.scale(-1f, 1f, x, y)
        val h = len * 0.56f
        if (glow) {
            fishP.shader = RadialGradient(x, y, len, C.alpha(color, 0.45f), C.alpha(color, 0f), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, len, fishP)
        }
        // tail
        val tx = x - len * 0.40f
        val sw = Math.sin(wag.toDouble()).toFloat() * h * 0.22f
        fishPath.reset()
        fishPath.moveTo(tx + len * 0.06f, y)
        fishPath.lineTo(tx - len * 0.30f, y - h * 0.48f + sw)
        fishPath.quadTo(tx - len * 0.18f, y + sw, tx - len * 0.30f, y + h * 0.48f + sw)
        fishPath.close()
        fishP.shader = null
        fishP.color = darker(color, 0.12f)
        canvas.drawPath(fishPath, fishP)
        // fins
        fishPath.reset()
        fishPath.moveTo(x - len * 0.18f, y - h * 0.40f)
        fishPath.quadTo(x - len * 0.02f, y - h * 0.95f, x + len * 0.14f, y - h * 0.42f)
        fishPath.close()
        canvas.drawPath(fishPath, fishP)
        // body
        fishBody.set(x - len * 0.45f, y - h / 2f, x + len * 0.5f, y + h / 2f)
        fishP.shader = LinearGradient(0f, y - h / 2f, 0f, y + h / 2f, intArrayOf(lighter(color, 0.35f), color, darker(color, 0.25f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawOval(fishBody, fishP)
        fishP.shader = null
        if (stripes) {
            canvas.save()
            fishPath.reset()
            fishPath.addOval(fishBody, Path.Direction.CW)
            canvas.clipPath(fishPath)
            fishP.color = C.alpha(Color.WHITE, 0.92f)
            canvas.drawRect(x - len * 0.05f, y - h, x + len * 0.07f, y + h, fishP)
            canvas.drawRect(x + len * 0.26f, y - h, x + len * 0.34f, y + h, fishP)
            canvas.restore()
        }
        // gloss
        fishP.shader = LinearGradient(0f, y - h / 2f, 0f, y, C.alpha(Color.WHITE, 0.7f), C.alpha(Color.WHITE, 0f), Shader.TileMode.CLAMP)
        canvas.drawOval(x - len * 0.32f, y - h * 0.46f, x + len * 0.42f, y - h * 0.02f, fishP)
        fishP.shader = null
        // eye
        fishP.color = Color.WHITE
        canvas.drawCircle(x + len * 0.30f, y - h * 0.08f, h * 0.15f, fishP)
        fishP.color = Color.parseColor("#0a1a2a")
        canvas.drawCircle(x + len * 0.32f, y - h * 0.08f, h * 0.08f, fishP)
        canvas.restore()
    }

    /** Four-point sparkle. */
    fun sparkle(canvas: Canvas, x: Float, y: Float, sz: Float, p: Paint) {
        canvas.drawRect(x - sz, y - sz * 0.14f, x + sz, y + sz * 0.14f, p)
        canvas.drawRect(x - sz * 0.14f, y - sz, x + sz * 0.14f, y + sz, p)
    }
}

/**
 * Glass, drawn: a translucent body with a soft top-to-bottom gradient, a gloss band over the top
 * half, a white inner rim and a thin outer edge. GLOSSY (buttons) adds a glow rising from the
 * bottom, the way glass buttons caught the light. Short glossy shapes become capsules.
 */
class Glass(
    private val base: Int, private val kind: Int, private val alphaF: Float, private val rPx: Float,
    private val d: Float, private val strokeColor: Int = 0, private val strokePx: Float = 0f, private val topOnly: Boolean = false
) : Drawable() {
    companion object {
        const val PANEL = 0
        const val SILVER = 1
        const val GLOSSY = 2
    }

    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val glossPath = Path()
    private val edgePath = Path()
    private val rimPath = Path()
    private val box = RectF()
    private var rad = 0f
    private var a = 255

    private fun radii(r: Float, bottom: Float = r) =
        if (topOnly) floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) else floatArrayOf(r, r, r, r, bottom, bottom, bottom, bottom)

    override fun onBoundsChange(b: Rect) {
        super.onBoundsChange(b)
        val w = b.width().toFloat(); val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        rad = if (kind != PANEL && h <= 60 * d) minOf(h, w) / 2f else minOf(rPx, h / 2f, w / 2f)
        val top = b.top.toFloat(); val bot = b.bottom.toFloat()
        box.set(b)
        path.reset(); path.addRoundRect(box, radii(rad), Path.Direction.CW)
        body.shader = when (kind) {
            GLOSSY -> LinearGradient(0f, top, 0f, bot, intArrayOf(Aero.lighter(base, 0.28f), base, Aero.darker(base, 0.14f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            SILVER -> LinearGradient(0f, top, 0f, bot, intArrayOf(C.alpha(Color.WHITE, alphaF), C.alpha(base, alphaF), C.alpha(Aero.darker(base, 0.07f), alphaF)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            else -> LinearGradient(0f, top, 0f, bot, C.alpha(Aero.lighter(base, 0.6f), alphaF), C.alpha(base, alphaF * 0.9f), Shader.TileMode.CLAMP)
        }
        glow.shader = if (kind == GLOSSY) RadialGradient(box.centerX(), bot, h * 0.8f,
            C.alpha(Aero.lighter(base, 0.6f), 0.8f), C.alpha(base, 0f), Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(maxOf(1f, w / (h * 1.2f)), 1f, box.centerX(), bot) })
        } else null
        // the gloss: a band over the top part, its lower corners soft
        val inset = 1.2f * d
        val gh = h * (if (kind == PANEL) 0.40f else 0.5f)
        val gr = maxOf(rad - inset, 0f)
        glossPath.reset()
        glossPath.addRoundRect(RectF(b.left + inset, top + inset, b.right - inset, top + maxOf(gh, inset * 2)),
            floatArrayOf(gr, gr, gr, gr, gr * 0.5f, gr * 0.5f, gr * 0.5f, gr * 0.5f), Path.Direction.CW)
        gloss.shader = LinearGradient(0f, top, 0f, top + gh,
            C.alpha(Color.WHITE, if (kind == PANEL) 0.55f else 0.72f), C.alpha(Color.WHITE, if (kind == PANEL) 0.06f else 0.14f), Shader.TileMode.CLAMP)
        val custom = strokePx > 0f && strokeColor != 0 && strokeColor != C.HAIRLINE
        edge.color = when { custom -> strokeColor; kind == GLOSSY -> Aero.darker(base, 0.35f); else -> C.alpha(Color.parseColor("#2f7fbf"), 0.38f) }
        edge.strokeWidth = if (custom) maxOf(strokePx, 1.5f * d) else d
        val e = edge.strokeWidth / 2f
        edgePath.reset()
        edgePath.addRoundRect(RectF(b.left + e, top + e, b.right - e, bot - e), radii(maxOf(rad - e, 0f)), Path.Direction.CW)
        rim.color = C.alpha(Color.WHITE, if (kind == GLOSSY) 0.45f else 0.85f)
        rim.strokeWidth = d
        val ri = edge.strokeWidth + d / 2f
        rimPath.reset()
        rimPath.addRoundRect(RectF(b.left + ri, top + ri, b.right - ri, bot - ri), radii(maxOf(rad - ri, 0f)), Path.Direction.CW)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val layered = a < 255
        if (layered) canvas.saveLayerAlpha(RectF(bounds), a)
        canvas.drawPath(path, body)
        if (glow.shader != null) {
            canvas.save()
            canvas.clipPath(path)
            canvas.drawRect(bounds, glow)
            canvas.restore()
        }
        canvas.drawPath(glossPath, gloss)
        canvas.drawPath(rimPath, rim)
        canvas.drawPath(edgePath, edge)
        if (layered) canvas.restore()
    }

    override fun setAlpha(alpha: Int) { a = alpha; invalidateSelf() }
    override fun getAlpha() = a
    override fun setColorFilter(colorFilter: ColorFilter?) {
        body.colorFilter = colorFilter; gloss.colorFilter = colorFilter; edge.colorFilter = colorFilter
    }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    override fun getOutline(outline: Outline) {
        val b = bounds
        if (topOnly) outline.setRoundRect(b.left, b.top, b.right, b.bottom + rad.toInt() + 1, rad)
        else outline.setRoundRect(b, rad)
    }
}

/**
 * What's behind the app in Aero: the sun's glare and a few lens-flare rings, ribbons of light
 * sweeping across, clouds drifting, a glossy green hill and bubbles rising. [calm] holds it still
 * (behind the editor, or when the motion setting is off).
 */
class AeroBackdrop(ctx: Context) : Ticking(ctx, 40L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ribbon = Path()
    private val hillBack = Path()
    private val hillFront = Path()
    private val crest = Path()
    private var sun: Shader? = null
    private var aurora: Shader? = null
    private var clouds = arrayOf<Bitmap?>(null, null, null)
    private var bub: Bitmap? = null
    private var bx = FloatArray(0)
    private var bs = FloatArray(0)
    private var br = FloatArray(0)
    private var bp = FloatArray(0)
    private val dst = RectF()
    private val bmp = Paint(Paint.FILTER_BITMAP_FLAG)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        val d = resources.displayMetrics.density
        sun = RadialGradient(w * 0.86f, -h * 0.02f, w * 0.65f,
            intArrayOf(C.alpha(Color.WHITE, 0.9f), C.alpha(Color.WHITE, 0.35f), C.alpha(Color.WHITE, 0f)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
        aurora = LinearGradient(0f, 0f, w.toFloat(), 0f,
            intArrayOf(C.alpha(Color.WHITE, 0f), C.alpha(Color.WHITE, 0.55f), C.alpha(Color.parseColor("#c8f6ff"), 0.45f), C.alpha(Color.parseColor("#d7ffd0"), 0.35f), C.alpha(Color.WHITE, 0f)),
            null, Shader.TileMode.CLAMP)
        // clouds: soft white puffs, drawn once into small bitmaps
        val r = java.util.Random(2007)
        for (k in 0 until 3) {
            val cw = 220; val ch = 100
            val b = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            val pp = Paint(Paint.ANTI_ALIAS_FLAG)
            repeat(7) {
                val px = 40f + r.nextFloat() * 140f
                val py = 50f + (r.nextFloat() - 0.3f) * 30f
                val pr = 24f + r.nextFloat() * 22f
                pp.shader = RadialGradient(px, py, pr, C.alpha(Color.WHITE, 0.85f), C.alpha(Color.WHITE, 0f), Shader.TileMode.CLAMP)
                c.drawCircle(px, py, pr, pp)
            }
            clouds[k] = b
        }
        val bs0 = 96
        bub = Bitmap.createBitmap(bs0, bs0, Bitmap.Config.ARGB_8888).also { Aero.bubble(Canvas(it), bs0 / 2f, bs0 / 2f, bs0 / 2f - 2f) }
        val n = Personality.AERO_BUBBLES
        bx = FloatArray(n) { r.nextFloat() * w }
        bs = FloatArray(n) { (14 + r.nextFloat() * 26) * d }
        br = FloatArray(n) { (5 + r.nextFloat() * r.nextFloat() * 22) * d }
        bp = FloatArray(n) { r.nextFloat() * 1000f }
        // the hill: two rolling green slopes along the bottom
        val hb = h - 58 * d; val hf = h - 34 * d
        hillBack.reset(); hillBack.moveTo(0f, h.toFloat()); hillBack.lineTo(0f, hb + 18 * d)
        hillBack.cubicTo(w * 0.25f, hb - 14 * d, w * 0.55f, hb + 22 * d, w.toFloat(), hb - 6 * d)
        hillBack.lineTo(w.toFloat(), h.toFloat()); hillBack.close()
        hillFront.reset(); hillFront.moveTo(0f, h.toFloat()); hillFront.lineTo(0f, hf - 6 * d)
        hillFront.cubicTo(w * 0.35f, hf + 16 * d, w * 0.6f, hf - 26 * d, w.toFloat(), hf + 6 * d)
        hillFront.lineTo(w.toFloat(), h.toFloat()); hillFront.close()
        crest.reset(); crest.moveTo(0f, hf - 6 * d)
        crest.cubicTo(w * 0.35f, hf + 16 * d, w * 0.6f, hf - 26 * d, w.toFloat(), hf + 6 * d)
    }

    override fun tick(s: Float) { if (!calm) invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val d = resources.displayMetrics.density
        // sun glare and flare rings along the diagonal
        p.shader = sun
        canvas.drawRect(0f, 0f, w, h * 0.6f, p)
        p.shader = null
        val fl = intArrayOf(Color.parseColor("#bff4ff"), Color.parseColor("#d4ffc8"), Color.WHITE, Color.parseColor("#ffe9b8"))
        for (k in 0 until 4) {
            val f = 0.22f + k * 0.16f + Math.sin(t * 0.2 + k).toFloat() * 0.01f
            p.color = C.alpha(fl[k], 0.16f)
            canvas.drawCircle(w * 0.86f - w * 0.7f * f, h * 0.55f * f, (10 + k * 7) * d, p)
        }
        // ribbons of light
        p.shader = aurora
        for (k in 0 until 3) {
            ribbon.reset()
            val n = 24
            val base = h * (0.16f + k * 0.10f)
            for (i in 0..n) {
                val x = w * i / n
                val y = base + Math.sin(x / w * 5.0 + t * 0.25 + k * 1.7).toFloat() * h * 0.035f
                if (i == 0) ribbon.moveTo(x, y) else ribbon.lineTo(x, y)
            }
            for (i in n downTo 0) {
                val x = w * i / n
                val y = base + Math.sin(x / w * 5.0 + t * 0.25 + k * 1.7).toFloat() * h * 0.035f
                val th = (6 + 22 * (0.5f + 0.5f * Math.sin(x / w * 3.1 + k + t * 0.15).toFloat())) * d
                ribbon.lineTo(x, y + th)
            }
            ribbon.close()
            p.alpha = (255 * (0.75f - k * 0.2f)).toInt()
            canvas.drawPath(ribbon, p)
        }
        p.shader = null
        p.alpha = 255
        // clouds drifting
        for (k in 0 until 4) {
            val b = clouds[k % 3] ?: continue
            val cw = (180 + k * 40) * d; val ch = cw * 0.45f
            val x = ((k * 0.31f * w + t * (5 + k * 3) * d) % (w + cw)) - cw
            val y = h * (0.04f + k * 0.07f)
            dst.set(x, y, x + cw, y + ch)
            bmp.alpha = 220
            canvas.drawBitmap(b, null, dst, bmp)
        }
        // the hill
        p.shader = LinearGradient(0f, h - 70 * d, 0f, h, Color.parseColor("#8ed35f"), Color.parseColor("#4ea72f"), Shader.TileMode.CLAMP)
        canvas.drawPath(hillBack, p)
        p.shader = LinearGradient(0f, h - 50 * d, 0f, h, Color.parseColor("#b4ea80"), Color.parseColor("#62bb3d"), Shader.TileMode.CLAMP)
        canvas.drawPath(hillFront, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2 * d
        p.color = C.alpha(Color.WHITE, 0.55f)
        canvas.drawPath(crest, p)
        p.style = Paint.Style.FILL
        // bubbles rising and wobbling
        val bb = bub
        if (!calm && bb != null) {
            for (i in bx.indices) {
                val r = br[i]
                val travel = h + 4 * r
                val y = h + 2 * r - ((t * bs[i] + bp[i] * d) % travel)
                val x = bx[i] + Math.sin(t * 1.3 + i).toFloat() * 8 * d
                dst.set(x - r, y - r, x + r, y + r)
                bmp.alpha = 230
                canvas.drawBitmap(bb, null, dst, bmp)
            }
        }
        // sparkles near the sun
        for (k in 0 until 5) {
            val tw = 0.5f + 0.5f * Math.sin(t * 2.0 + k * 1.9).toFloat()
            p.color = C.alpha(Color.WHITE, 0.7f * tw)
            Aero.sparkle(canvas, w * (0.55f + k * 0.08f), h * (0.04f + (k % 3) * 0.06f), (2 + 3 * tw) * d, p)
        }
    }
}

/** The big soap bubble the cat sits in on the home screen. Tap it and it pops, then blows again. */
class BubbleOrb(ctx: Context) : Ticking(ctx) {
    var onPop: (() -> Unit)? = null
    private var popT = -1f
    private var grow = 1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        contentDescription = Personality.Say.BUBBLE_DESC
        accessibilityDelegate = ButtonRole
    }

    private val rad get() = minOf(width, height) * 0.46f

    override fun performClick(): Boolean {
        super.performClick()
        if (popT >= 0f || grow < 1f) return true
        popT = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onPop?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val dx = e.x - width / 2f; val dy = e.y - height / 2f
            if (dx * dx + dy * dy <= rad * rad * 1.1f) performClick()
        }
        return true
    }

    override fun tick(s: Float) {
        if (popT >= 0f) {
            popT += s
            if (popT > 1.3f) { popT = -1f; grow = 0f }
        } else if (grow < 1f) grow = minOf(1f, grow + s / 0.7f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        if (popT >= 0f) {
            // the pop: droplets flying out and a fading ring
            val f = (popT / 0.6f).coerceAtMost(1f)
            if (f < 1f) {
                for (k in 0 until 12) {
                    val a = k * 0.5236
                    val dist = rad * (0.95f + f * 0.45f)
                    p.color = C.alpha(Color.parseColor("#9fe6ff"), 0.9f * (1f - f))
                    canvas.drawCircle(cx + Math.cos(a).toFloat() * dist, cy + Math.sin(a).toFloat() * dist, (3.5f - 2f * f) * d, p)
                }
                p.style = Paint.Style.STROKE
                p.strokeWidth = 2 * d
                p.color = C.alpha(Color.WHITE, 0.7f * (1f - f))
                canvas.drawCircle(cx, cy, rad * (1f + f * 0.25f), p)
                p.style = Paint.Style.FILL
            }
            return
        }
        val e = 1f - (1f - grow) * (1f - grow)
        val r = rad * e * (1f + 0.012f * Math.sin(t * 2.2).toFloat())
        canvas.save()
        canvas.scale(1f + 0.018f * Math.sin(t * 1.7).toFloat(), 1f + 0.018f * Math.cos(t * 1.7).toFloat(), cx, cy)
        Aero.bubble(canvas, cx, cy, r, t * 24f)
        canvas.restore()
    }
}

/** A strip of water along the screen with a tropical fish swimming through. Tap the fish to say hi. */
class FishBy(ctx: Context) : Ticking(ctx) {
    var onWave: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wave = Path()
    private val band = RectF()
    private var dart = -1f
    private var pos = 0f

    init {
        isClickable = true
        contentDescription = Personality.Say.FISH_DESC
        accessibilityDelegate = ButtonRole
    }

    private fun fishX(): Float {
        val d = resources.displayMetrics.density
        val f = ((pos % 18f) / 14f).coerceAtMost(1.2f)
        return -40 * d + (width + 80 * d) * f
    }

    override fun performClick(): Boolean {
        super.performClick()
        dart = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onWave?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val d = resources.displayMetrics.density
            val x = fishX()
            if (e.x in x - 30 * d..x + 30 * d) performClick()
        }
        return true
    }

    override fun tick(s: Float) {
        pos += s * (if (dart >= 0f) 3.5f else 1f)
        if (dart >= 0f) { dart += s; if (dart > 1f) dart = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val top = h * 0.22f
        band.set(0f, top, w, h)
        val rr = 14 * d
        p.shader = LinearGradient(0f, top, 0f, h, C.alpha(Color.parseColor("#7fdcff"), 0.30f), C.alpha(Color.parseColor("#1c9ad6"), 0.45f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(band, rr, rr, p)
        p.shader = null
        // the surface: a wavy white line
        wave.reset()
        var x = 0f
        wave.moveTo(0f, top + 3 * d)
        while (x <= w) {
            wave.lineTo(x, top + 3 * d + Math.sin(x / (18 * d) + t * 2.0).toFloat() * 1.6f * d)
            x += 6 * d
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * d
        p.color = C.alpha(Color.WHITE, 0.8f)
        canvas.save()
        canvas.clipRect(rr / 2, 0f, w - rr / 2, h)
        canvas.drawPath(wave, p)
        canvas.restore()
        p.style = Paint.Style.FILL
        // the fish and its bubbles
        val fx = fishX()
        val fy = top + (h - top) * 0.55f + Math.sin(t * 1.6).toFloat() * 4 * d
        for (k in 0 until 4) {
            val age = (t * 0.8f + k / 4f) % 1f
            p.color = C.alpha(Color.WHITE, 0.7f * (1f - age))
            canvas.drawCircle(fx + 16 * d - age * 6 * d, fy - age * (h - top) * 0.6f, (1.5f + k % 2) * d, p)
        }
        Aero.fish(canvas, fx, fy, 34 * d, Color.parseColor("#ff8a1f"), false, t * (if (dart >= 0f) 22f else 7f), true)
        // a gloss over the water
        p.color = C.alpha(Color.WHITE, 0.22f)
        canvas.drawRoundRect(4 * d, top + 5 * d, w - 4 * d, top + (h - top) * 0.38f, rr, rr, p)
    }
}

/** The storage meter as a glass tube filling with liquid, a gloss stripe on top and bubbles inside. */
class AquaMeter(ctx: Context, private val frac: Float, private val color: Int) : Ticking(ctx, 50L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tube = Path()
    private val box = RectF()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        tube.reset()
        tube.addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        canvas.save()
        canvas.clipPath(tube)
        p.shader = LinearGradient(0f, 0f, 0f, h, C.alpha(Color.WHITE, 0.85f), C.alpha(Color.parseColor("#cfe6f5"), 0.85f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
        val fw = w * frac.coerceIn(0f, 1f)
        if (fw > 0f) {
            p.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(Aero.lighter(color, 0.35f), color, Aero.darker(color, 0.2f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            // the liquid's leading edge ripples
            val wob = Math.sin(t * 3.0).toFloat() * 1.5f * d
            canvas.drawRect(0f, 0f, maxOf(0f, fw - 2 * d), h, p)
            canvas.drawOval(fw - 4 * d + wob, 0f, fw + 2 * d + wob, h, p)
            p.shader = null
            p.color = C.alpha(Color.WHITE, 0.55f)
            for (k in 0 until 6) {
                val bx = (k * 0.17f + 0.05f) * fw
                val by = h - ((t * (6 + k) * d + k * 3 * d) % (h + 2 * d))
                canvas.drawCircle(bx, by, (0.8f + (k % 3) * 0.35f) * d, p)
            }
        }
        p.shader = null
        // gloss and rim
        p.color = C.alpha(Color.WHITE, 0.6f)
        box.set(h * 0.35f, h * 0.12f, w - h * 0.35f, h * 0.42f)
        canvas.drawRoundRect(box, h * 0.2f, h * 0.2f, p)
        canvas.restore()
        p.style = Paint.Style.STROKE
        p.strokeWidth = d
        p.color = C.alpha(Color.parseColor("#2f7fbf"), 0.45f)
        box.set(d / 2, d / 2, w - d / 2, h - d / 2)
        canvas.drawRoundRect(box, h / 2f, h / 2f, p)
        p.style = Paint.Style.FILL
    }
}

/** Furtiger Aero's aquarium: fish, food, plants, light shafts and bubbles you can pop. */
object Tank {
    var night = false
}

class Aquarium(ctx: Context) : Ticking(ctx) {
    var onFeed: (() -> Unit)? = null
    var onEat: (() -> Unit)? = null
    var onPop: (() -> Unit)? = null

    private class Fish(var x: Float, var y: Float, val len: Float, val color: Int, val stripes: Boolean, val speed: Float) {
        var vx = 0f; var vy = 0f; var tx = 0f; var ty = 0f; var next = 0f; var wag = 0f; var left = false
    }
    private class Dot(var x: Float, var y: Float, var r: Float, var v: Float, val ph: Float)

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fish = ArrayList<Fish>()
    private val flakes = ArrayList<Dot>()
    private val bubbles = ArrayList<Dot>()
    private val pops = ArrayList<Dot>()
    private val rnd = java.util.Random()
    private var bubbleClock = 0f
    private val sand = Path()
    private val weed = Path()
    private var pebbles = FloatArray(0)
    private var d = 1f

    init {
        isClickable = true
        contentDescription = Personality.Say.AQUARIUM_DESC
        accessibilityDelegate = ButtonRole
    }

    private val sandTop get() = height * 0.86f
    private val surface get() = 14 * d

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        d = resources.displayMetrics.density
        val r = java.util.Random(2009)
        val cols = listOf("#ff8a1f", "#2f8cff", "#ffd23f", "#ff5f8f", "#36d1a0", "#ff8a1f", "#9b7bff", "#2f8cff")
        fish.clear()
        repeat(Personality.AQUARIUM_FISH) { i ->
            val f = Fish(r.nextFloat() * w, surface + 20 * d + r.nextFloat() * (sandTop - surface - 40 * d), (22 + r.nextFloat() * 16) * d,
                Color.parseColor(cols[i % cols.size]), i % 3 == 0, (18 + r.nextFloat() * 16) * d)
            f.tx = f.x; f.ty = f.y
            fish.add(f)
        }
        sand.reset()
        sand.moveTo(0f, h.toFloat()); sand.lineTo(0f, sandTop + 6 * d)
        sand.cubicTo(w * 0.3f, sandTop - 8 * d, w * 0.65f, sandTop + 12 * d, w.toFloat(), sandTop)
        sand.lineTo(w.toFloat(), h.toFloat()); sand.close()
        pebbles = FloatArray(60) { i -> if (i % 3 == 0) r.nextFloat() * w else if (i % 3 == 1) sandTop + 8 * d + r.nextFloat() * (h - sandTop - 10 * d) else (1.5f + r.nextFloat() * 2.5f) * d }
    }

    override fun performClick(): Boolean {
        super.performClick()
        feed(width / 2f)
        return true
    }

    private fun feed(x: Float) {
        repeat(4) { flakes.add(Dot(x + (rnd.nextFloat() - 0.5f) * 30 * d, surface + rnd.nextFloat() * 8 * d, 0f, (10 + rnd.nextFloat() * 8) * d, rnd.nextFloat() * 6f)) }
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onFeed?.invoke()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val hit = bubbles.firstOrNull { val dx = it.x - e.x; val dy = it.y - e.y; dx * dx + dy * dy <= (it.r + 12 * d) * (it.r + 12 * d) }
            if (hit != null) {
                bubbles.remove(hit)
                pops.add(Dot(hit.x, hit.y, hit.r, 0f, 0f))
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onPop?.invoke()
            } else {
                feed(e.x)
            }
        }
        return true
    }

    override fun tick(s: Float) {
        if (width == 0) return
        val w = width.toFloat()
        // the bubbler in the corner
        bubbleClock += s
        if (bubbleClock > 0.3f) {
            bubbleClock = 0f
            bubbles.add(Dot(w * 0.12f + (rnd.nextFloat() - 0.5f) * 6 * d, sandTop - 6 * d, (2.5f + rnd.nextFloat() * 5f) * d, (28 + rnd.nextFloat() * 22) * d, rnd.nextFloat() * 6f))
        }
        val bi = bubbles.iterator()
        while (bi.hasNext()) {
            val b = bi.next()
            b.y -= b.v * s
            b.x += Math.sin((t * 3 + b.ph).toDouble()).toFloat() * 10 * d * s
            if (b.y < surface + b.r) bi.remove()
        }
        val pi = pops.iterator()
        while (pi.hasNext()) { val q = pi.next(); q.v += s; if (q.v > 0.35f) pi.remove() }
        val fi = flakes.iterator()
        while (fi.hasNext()) {
            val f = fi.next()
            f.y += f.v * s
            f.x += Math.sin((t * 2 + f.ph).toDouble()).toFloat() * 6 * d * s
            if (f.y > sandTop + 4 * d) fi.remove()
        }
        // the fish: chase the nearest flake, otherwise wander
        for (f in fish) {
            var target: Dot? = null
            var best = Float.MAX_VALUE
            for (fl in flakes) {
                val dx = fl.x - f.x; val dy = fl.y - f.y
                val dd = dx * dx + dy * dy
                if (dd < best) { best = dd; target = fl }
            }
            val sp: Float
            if (target != null) {
                f.tx = target.x; f.ty = target.y; sp = f.speed * 2.6f
                val mouth = f.x + (if (f.left) -1 else 1) * f.len * 0.45f
                val dx = target.x - mouth; val dy = target.y - f.y
                if (dx * dx + dy * dy < (f.len * 0.4f) * (f.len * 0.4f)) {
                    flakes.remove(target)
                    onEat?.invoke()
                }
            } else {
                f.next -= s
                val dx = f.tx - f.x; val dy = f.ty - f.y
                if (f.next <= 0f || dx * dx + dy * dy < 100 * d * d) {
                    f.next = 3f + rnd.nextFloat() * 4f
                    f.tx = f.len + rnd.nextFloat() * (w - 2 * f.len)
                    f.ty = surface + f.len + rnd.nextFloat() * (sandTop - surface - 2 * f.len)
                }
                sp = f.speed
            }
            val dx = f.tx - f.x; val dy = f.ty - f.y
            val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat().coerceAtLeast(1f)
            val k = minOf(1f, s * 2.2f)
            f.vx += (dx / dist * sp - f.vx) * k
            f.vy += (dy / dist * sp * 0.6f - f.vy) * k
            f.x = (f.x + f.vx * s).coerceIn(f.len * 0.5f, w - f.len * 0.5f)
            f.y = (f.y + f.vy * s).coerceIn(surface + f.len * 0.4f, sandTop - f.len * 0.3f)
            if (Math.abs(f.vx) > 3 * d) f.left = f.vx < 0f
            f.wag += s * (5f + Math.abs(f.vx) / (8 * d))
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val night = Tank.night
        // water
        p.shader = if (night) LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#123a66"), Color.parseColor("#0a2547"), Color.parseColor("#06172e")), null, Shader.TileMode.CLAMP)
        else LinearGradient(0f, 0f, 0f, h, intArrayOf(Color.parseColor("#9fe3fb"), Color.parseColor("#3fb0e6"), Color.parseColor("#1478b8")), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p)
        // light shafts from the surface
        if (!night) {
            for (k in 0 until 4) {
                val x0 = w * (0.12f + k * 0.24f) + Math.sin(t * 0.35 + k).toFloat() * 14 * d
                p.shader = LinearGradient(0f, 0f, 0f, h * 0.9f, C.alpha(Color.WHITE, 0.22f), C.alpha(Color.WHITE, 0f), Shader.TileMode.CLAMP)
                weed.reset()
                weed.moveTo(x0, 0f); weed.lineTo(x0 + 22 * d, 0f)
                weed.lineTo(x0 + 70 * d, h * 0.9f); weed.lineTo(x0 + 18 * d, h * 0.9f); weed.close()
                canvas.drawPath(weed, p)
            }
        }
        p.shader = null
        // the air above the water and the surface line
        p.color = C.alpha(Color.WHITE, if (night) 0.08f else 0.35f)
        canvas.drawRect(0f, 0f, w, surface, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.6f * d
        p.color = C.alpha(Color.WHITE, if (night) 0.35f else 0.85f)
        weed.reset()
        var x = 0f
        while (x <= w + 6 * d) {
            val y = surface + Math.sin(x / (22 * d) + t * 1.8).toFloat() * 2 * d
            if (x == 0f) weed.moveTo(x, y) else weed.lineTo(x, y)
            x += 6 * d
        }
        canvas.drawPath(weed, p)
        // plants, swaying
        val greens = intArrayOf(Color.parseColor("#2fae5a"), Color.parseColor("#4cc76c"), Color.parseColor("#1f8f47"))
        for (k in 0 until 6) {
            val bx = w * (0.06f + k * 0.17f) + (k % 2) * 10 * d
            val ph = t * 1.1f + k
            val tall = (70 + (k * 37) % 60) * d
            weed.reset()
            weed.moveTo(bx, sandTop + 6 * d)
            weed.cubicTo(bx + Math.sin(ph.toDouble()).toFloat() * 10 * d, sandTop - tall * 0.35f,
                bx - Math.sin((ph + 1).toDouble()).toFloat() * 12 * d, sandTop - tall * 0.7f,
                bx + Math.sin((ph + 2).toDouble()).toFloat() * 14 * d, sandTop - tall)
            p.color = if (night) Aero.darker(greens[k % 3], 0.5f) else greens[k % 3]
            p.strokeWidth = (5 + k % 3) * d
            canvas.drawPath(weed, p)
        }
        p.style = Paint.Style.FILL
        // sand and pebbles
        p.shader = LinearGradient(0f, sandTop - 10 * d, 0f, h, Color.parseColor(if (night) "#5b5236" else "#f6e3ad"), Color.parseColor(if (night) "#3a331f" else "#d6b46e"), Shader.TileMode.CLAMP)
        canvas.drawPath(sand, p)
        p.shader = null
        for (i in 0 until pebbles.size / 3) {
            p.color = if (i % 2 == 0) C.alpha(Color.WHITE, 0.45f) else C.alpha(Color.parseColor("#8a6a3a"), 0.4f)
            canvas.drawCircle(pebbles[i * 3], pebbles[i * 3 + 1], pebbles[i * 3 + 2], p)
        }
        // a glossy orb sitting in the sand
        Aero.orb(canvas, w * 0.82f, sandTop - 2 * d, 12 * d, Color.parseColor(if (night) "#2a6fb0" else "#3fb6f0"))
        // food
        p.color = Color.parseColor("#e0782a")
        for (f in flakes) canvas.drawRect(f.x - 1.6f * d, f.y - 1.2f * d, f.x + 1.6f * d, f.y + 1.2f * d, p)
        // fish
        for (f in fish) Aero.fish(canvas, f.x, f.y, f.len, f.color, f.left, f.wag, f.stripes, night)
        // bubbles and pops
        for (b in bubbles) Aero.bubble(canvas, b.x, b.y, b.r, t * 40f, if (night) 0.6f else 1f)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        for (q in pops) {
            val f = q.v / 0.35f
            p.color = C.alpha(Color.WHITE, 0.8f * (1f - f))
            canvas.drawCircle(q.x, q.y, q.r * (1f + f * 1.5f), p)
        }
        p.style = Paint.Style.FILL
        // the front glass: a gloss down the left side
        p.shader = LinearGradient(0f, 0f, w * 0.25f, 0f, C.alpha(Color.WHITE, 0.18f), C.alpha(Color.WHITE, 0f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w * 0.25f, h, p)
        p.shader = null
    }
}

/** A desktop gadget from another era: a glass analog clock with a chrome rim. */
class AeroClock(ctx: Context) : Ticking(ctx, 100L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    override fun tick(s: Float) {
        val now = java.time.LocalTime.now()
        contentDescription = "Clock. %d:%02d".format(now.hour, now.minute)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) * 0.46f
        // chrome rim
        p.shader = SweepGradient(cx, cy, intArrayOf(Color.parseColor("#f4f8fb"), Color.parseColor("#9aa9b6"), Color.parseColor("#ffffff"), Color.parseColor("#8797a6"), Color.parseColor("#f4f8fb")), null)
        canvas.drawCircle(cx, cy, r, p)
        // face
        p.shader = RadialGradient(cx, cy - r * 0.3f, r * 1.2f, Color.WHITE, Color.parseColor("#d9ecf8"), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r * 0.88f, p)
        p.shader = null
        for (k in 0 until 12) {
            val a = Math.toRadians(k * 30.0)
            val l = if (k % 3 == 0) 0.16f else 0.08f
            p.color = Color.parseColor("#2b4a66")
            p.strokeWidth = (if (k % 3 == 0) 2.4f else 1.4f) * d
            canvas.drawLine(cx + Math.sin(a).toFloat() * r * (0.8f - l), cy - Math.cos(a).toFloat() * r * (0.8f - l),
                cx + Math.sin(a).toFloat() * r * 0.8f, cy - Math.cos(a).toFloat() * r * 0.8f, p)
        }
        val now = java.time.LocalTime.now()
        val sec = now.second + now.nano / 1e9
        val min = now.minute + sec / 60.0
        val hr = (now.hour % 12) + min / 60.0
        fun hand(turns: Double, len: Float, wid: Float, c: Int) {
            val a = turns * 2 * Math.PI
            p.color = c
            p.strokeWidth = wid * d
            canvas.drawLine(cx, cy, cx + Math.sin(a).toFloat() * r * len, cy - Math.cos(a).toFloat() * r * len, p)
        }
        hand(hr / 12.0, 0.45f, 4f, Color.parseColor("#0a2540"))
        hand(min / 60.0, 0.68f, 2.8f, Color.parseColor("#0a2540"))
        hand(sec / 60.0, 0.74f, 1.2f, Color.parseColor("#e0582a"))
        Aero.orb(canvas, cx, cy, 4.5f * d, Color.parseColor("#3fb6f0"))
        // the glass over it all
        p.shader = LinearGradient(0f, cy - r * 0.88f, 0f, cy, C.alpha(Color.WHITE, 0.75f), C.alpha(Color.WHITE, 0f), Shader.TileMode.CLAMP)
        canvas.drawOval(cx - r * 0.7f, cy - r * 0.86f, cx + r * 0.7f, cy - r * 0.05f, p)
        p.shader = null
    }
}

// =================================================================== the aquarium screen

internal fun MainActivity.openAquarium() {
    screen = MainActivity.Screen.AQUA
    render()
}

internal fun MainActivity.leaveAquarium() {
    screen = MainActivity.Screen.TAB
    render()
}

private fun MainActivity.poppedBubble() {
    if (Achievements.bump(this, "bubbles") >= 25) achieve("bubble_wrap")
}

/** The bubble around the cat popped. */
internal fun MainActivity.poppedHero() {
    achieve("pop")
    poppedBubble()
}

internal fun MainActivity.aquariumScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveAquarium() })
    head.addView(screenTitle(Personality.Say.AQUARIUM.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.AQUARIUM_SUB, 15f, C.SUBTEXT), lpm(0, 14))

    val stats = caption("")
    fun refreshStats() {
        stats.text = Personality.Say.AQUARIUM_STATS.format(Achievements.count(this, "flakes"), Achievements.count(this, "bubbles"))
    }
    refreshStats()

    // the tank, in a glass frame
    val tank = Aquarium(this)
    tank.onFeed = { achieve("aquarist") }
    tank.onEat = { if (Achievements.bump(this, "flakes") >= 50) achieve("school"); refreshStats() }
    tank.onPop = { poppedBubble(); refreshStats() }
    val frame = FrameLayout(this)
    frame.background = shape(C.SURFACE, T.R_CARD)
    frame.setPadding(dp(6), dp(6), dp(6), dp(6))
    val inner = FrameLayout(this).apply {
        background = android.graphics.drawable.GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = dpf((Aero.corner(T.R_CARD) - 4).toFloat()) }
        clipToOutline = true
    }
    inner.addView(tank, FrameLayout.LayoutParams(-1, -1))
    frame.addView(inner, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 12).apply { height = dp(380) })
    content.addView(stats, lpm(0, 12))
    content.addView(Btn(this, if (Tank.night) Personality.Say.LIGHTS_ON else Personality.Say.LIGHTS_OFF, Btn.QUIET, R.drawable.ic_eye).tap {
        Tank.night = !Tank.night
        if (Tank.night) achieve("night_swim")
        render()
    }, lpm(0, 24))

    // gadgets: the clock and a forecast that's always good
    content.addView(label(Personality.Say.GADGETS), lpm(4, 8))
    val g = row()
    val clockBox = FrameLayout(this).apply { background = shape(C.SURFACE, T.R_CARD) }
    clockBox.addView(AeroClock(this), FrameLayout.LayoutParams(dp(124), dp(124), Gravity.CENTER))
    g.addView(clockBox, lin(0, dp(148), 1f).apply { setMargins(0, 0, dp(10), 0) })
    val day = card().apply { gravity = Gravity.CENTER_VERTICAL }
    val today = java.time.LocalDate.now()
    day.addView(tv(today.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()), 18f, C.TEXT).apply { typeface = HEAD })
    day.addView(tv(today.dayOfMonth.toString(), 44f, C.GEM).apply { typeface = HEAD })
    day.addView(caption(today.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())))
    day.addView(caption(Personality.Say.FORECAST), lpm(6, 0))
    g.addView(day, lin(0, dp(148), 1f))
    content.addView(g, lpm(0, 16))
}

/** The home screen's way in, under the greeting. */
internal fun MainActivity.aquariumPill(): View {
    val go = pill(Personality.Say.AQUARIUM, C.GEM, iconRes = R.drawable.ic_fish)
    go.asButton(Personality.Say.AQUARIUM)
    go.onTap { openAquarium() }
    return go
}

/** The cat's reflection on the glossy floor: draws [body] mirrored below [axis], fading out. */
internal fun reflect(canvas: Canvas, w: Float, h: Float, axis: Float, depth: Float, body: (Canvas) -> Unit) {
    if (axis >= h) return
    val layer = canvas.saveLayer(0f, axis, w, h, null)
    canvas.save()
    canvas.scale(1f, -1f, 0f, axis)
    body(canvas)
    canvas.restore()
    val fade = Paint().apply {
        shader = LinearGradient(0f, axis, 0f, axis + depth, C.alpha(Color.BLACK, 0.35f), C.alpha(Color.BLACK, 0f), Shader.TileMode.CLAMP)
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    canvas.drawRect(0f, axis, w, h, fade)
    canvas.restoreToCount(layer)
}

/** A glossy orb Mark: green with a white tick, or red with a cross. */
internal fun aeroMark(canvas: Canvas, s: Float, ok: Boolean, t: Float, p: Paint, path: Path, seg: Path) {
    val sc = 0.7f + 0.3f * t
    canvas.save()
    canvas.scale(sc, sc, s / 2, s / 2)
    Aero.orb(canvas, s / 2, s / 2, s * 0.44f, if (ok) Color.parseColor("#2fb84a") else Color.parseColor("#d63a2f"))
    canvas.restore()
    p.style = Paint.Style.STROKE
    p.color = Color.WHITE
    p.strokeWidth = s * 0.08f
    path.reset()
    if (ok) {
        path.moveTo(s * 0.30f, s * 0.52f); path.lineTo(s * 0.44f, s * 0.66f); path.lineTo(s * 0.71f, s * 0.38f)
    } else {
        path.moveTo(s * 0.36f, s * 0.36f); path.lineTo(s * 0.64f, s * 0.64f)
        path.moveTo(s * 0.64f, s * 0.36f); path.lineTo(s * 0.36f, s * 0.64f)
    }
    val pm = android.graphics.PathMeasure(path, false)
    seg.reset()
    do { pm.getSegment(0f, pm.length * t, seg, true) } while (pm.nextContour())
    canvas.drawPath(seg, p)
}
