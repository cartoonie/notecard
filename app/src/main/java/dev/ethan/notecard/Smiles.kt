package dev.ethan.notecard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * All Smiles: a full takeover. The whole app turns into the office of a tiny company whose only job
 * is making people smile — flat, wobbly, hand-drawn cartoon pieces (the outlines "boil" like cheap
 * animation) sitting on top of soft, almost photographic backgrounds; a cheap company website for a
 * header; network-style bumpers; hyperreal objects drifting past for no reason; an earnest round
 * fellow and a deeply unbothered cat; and a proper arcade game with its own stock-music ukulele.
 * All original: no characters, names, lines or logos from any show.
 */

// =================================================================== colours and little helpers

private fun argb(v: Long) = v.toInt()
private fun al(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
private fun al(c: Long, a: Float): Int = al(c.toInt(), a)
private fun mixc(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(s: Int) = (((a shr s) and 0xff) + ((((b shr s) and 0xff) - ((a shr s) and 0xff)) * k)).toInt() and 0xff
    return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

private val INK = argb(0xFF1A1405)
private val INK2 = argb(0xFF4A4420)
private val YELLOW = argb(0xFFFFD21F)
private val RED = argb(0xFFC41E1E)
private val WHITE = argb(0xFFFFFFFF)
private val PINK = argb(0xFFFF8AA0)
private val CAT = argb(0xFF17120F)
private val GREEN_INK = argb(0xFF1B6E2A)
private val AMBER_INK = argb(0xFFA8650A)
private val MANILA = argb(0xFFF3D699)
private val FACES = intArrayOf(argb(0xFF9EC6E8), argb(0xFFC9B6F2), argb(0xFFA8E0B8), argb(0xFFFFC9A8), argb(0xFFFFB3C7))

private const val K_SAD = 0
private const val K_CLOUD = 1
private const val K_GOOD = 2
private const val K_GOLD = 3
private const val TILT = 7f

/** A small jitter that changes eight times a second: outlines "boil" like cheap hand-drawn animation. */
private fun boil(t: Float, k: Int, amp: Float): Float {
    val step = (t * 8f).toInt()
    var h = step * 374761393 + k * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    return (((h ushr 8) and 1023) / 1023f - 0.5f) * 2f * amp
}

/** A hand-drawn version of a rounded rectangle: points along its edge, nudged a little, joined smoothly. */
private fun wobble(out: Path, l: Float, t: Float, r: Float, b: Float, rad: Float, seed: Int, amp: Float, step: Float) {
    out.reset()
    if (r - l < 2f || b - t < 2f) return
    val base = Path().apply { addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW) }
    val pm = PathMeasure(base, true)
    val len = pm.length
    if (len <= 0f) return
    val n = maxOf(8, (len / step).toInt())
    val rnd = java.util.Random(seed.toLong())
    val pos = FloatArray(2)
    val xs = FloatArray(n); val ys = FloatArray(n)
    for (i in 0 until n) {
        pm.getPosTan(len * i / n, pos, null)
        xs[i] = pos[0] + (rnd.nextFloat() - 0.5f) * 2f * amp
        ys[i] = pos[1] + (rnd.nextFloat() - 0.5f) * 2f * amp
    }
    out.moveTo((xs[n - 1] + xs[0]) / 2f, (ys[n - 1] + ys[0]) / 2f)
    for (i in 0 until n) { val j = (i + 1) % n; out.quadTo(xs[i], ys[i], (xs[i] + xs[j]) / 2f, (ys[i] + ys[j]) / 2f) }
    out.close()
}

private fun inked(canvas: Canvas, p: Paint, path: Path, fill: Int, sw: Float) {
    p.shader = null
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND; p.color = INK; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

private fun inkedOval(canvas: Canvas, p: Paint, l: Float, t: Float, r: Float, b: Float, fill: Int, sw: Float) {
    p.shader = null
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawOval(l, t, r, b, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawOval(l, t, r, b, p)
    p.style = Paint.Style.FILL
}

/** Wrapped text, drawn with its top-left (or top-centre) at (x, y). Returns its height. */
private fun block(canvas: Canvas, text: CharSequence, x: Float, y: Float, width: Float, tp: TextPaint, center: Boolean): Float {
    if (width < 10f) return 0f
    val sl = StaticLayout.Builder.obtain(text, 0, text.length, tp, width.toInt())
        .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1.08f).build()
    canvas.save(); canvas.translate(if (center) x - width / 2f else x, y); sl.draw(canvas); canvas.restore()
    return sl.height.toFloat()
}

private fun casual(bold: Boolean): Typeface = Typeface.create("casual", if (bold) Typeface.BOLD else Typeface.NORMAL)

/** Fine film grain, as a tiling paint: the "this is a photograph" texture. */
private fun grainPaint(seed: Long, strength: Int): Paint {
    val bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val rnd = java.util.Random(seed)
    val px = IntArray(96 * 96) { val v = rnd.nextInt(256); val a = rnd.nextInt(strength); (a shl 24) or (v shl 16) or (v shl 8) or v }
    bm.setPixels(px, 0, 96, 0, 0, 96, 96)
    return Paint().apply { shader = BitmapShader(bm, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
}

/** Soft, out-of-focus cumulus clouds made of overlapping glows. */
private fun softClouds(canvas: Canvas, p: Paint, w: Float, h: Float, d: Float, seed: Long, n: Int, top: Float, bottom: Float) {
    val r = java.util.Random(seed)
    repeat(n) {
        val cx = r.nextFloat() * w; val cy = h * (top + r.nextFloat() * (bottom - top)); val s = (46 + r.nextFloat() * 90) * d
        repeat(7) {
            val bx = cx + (r.nextFloat() - 0.5f) * s * 1.7f; val by = cy + (r.nextFloat() - 0.3f) * s * 0.35f; val br = s * (0.28f + r.nextFloat() * 0.3f)
            p.shader = RadialGradient(bx, by + br * 0.3f, br, intArrayOf(al(0xFFB9C8D8, 0.45f), al(0xFFB9C8D8, 0f)), null, Shader.TileMode.CLAMP)
            canvas.drawCircle(bx, by + br * 0.3f, br, p)
            p.shader = RadialGradient(bx, by, br, intArrayOf(al(0xFFFFFFFF, 0.95f), al(0xFFFFFFFF, 0.6f), al(0xFFFFFFFF, 0f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(bx, by, br, p)
        }
    }
    p.shader = null
}

// =================================================================== the chrome: panels, sky, header, tabs

/** Every panel, button and chip: a hand-drawn outline, a faint second sketch line, and a hard ink shadow. */
class Scribble(private val d: Float, private val fill: Int, private val radiusDp: Float, private val shadow: Boolean,
               private val strokeDp: Float = 2.2f) : Drawable() {
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    private val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = INK; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val sketchP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = al(INK, 0.28f) }
    private val path = Path(); private val sketch = Path(); private val shade = Path()
    private var hasShadow = false

    override fun onBoundsChange(bounds: Rect) {
        val small = bounds.height() < 22 * d || bounds.width() < 22 * d
        hasShadow = shadow && !small
        val sw = (if (small) 1.1f else strokeDp) * d
        lineP.strokeWidth = sw; sketchP.strokeWidth = sw * 0.45f
        val off = if (hasShadow) 3.5f * d else 0f
        val l = bounds.left + sw; val t = bounds.top + sw; val r = bounds.right - sw - off; val b = bounds.bottom - sw - off
        sketch.reset(); shade.reset()
        val rad = minOf(radiusDp * d, maxOf(0f, (r - l) / 2f), maxOf(0f, (b - t) / 2f))
        val seed = bounds.width() * 31 + bounds.height() * 17 + fill
        wobble(path, l, t, r, b, rad, seed, if (small) 0.5f * d else 1.1f * d, 14 * d)
        if (!small) wobble(sketch, l + 0.8f * d, t + 0.6f * d, r + 0.4f * d, b + 0.8f * d, rad, seed * 7 + 3, 1.4f * d, 18 * d)
        if (hasShadow) { shade.set(path); shade.offset(off, off) }
    }

    override fun draw(canvas: Canvas) {
        if (hasShadow) canvas.drawPath(shade, shadowP)
        canvas.drawPath(path, fillP)
        canvas.drawPath(path, lineP)
        if (!sketch.isEmpty) canvas.drawPath(sketch, sketchP)
    }
    override fun setAlpha(alpha: Int) { fillP.alpha = Color.alpha(fill) * alpha / 255; lineP.alpha = alpha; shadowP.alpha = alpha; sketchP.alpha = 71 * alpha / 255 }
    override fun setColorFilter(cf: ColorFilter?) { fillP.colorFilter = cf; lineP.colorFilter = cf; shadowP.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

private fun scribbleFor(ctx: Context, color: Int, r: Int): Drawable {
    val big = color == C.SURFACE || color == C.GEM || color == C.CRUST || color == C.AMBER || color == C.GREEN
    return Scribble(ctx.resources.displayMetrics.density, color, r.toFloat(), shadow = big, strokeDp = if (big) 2.2f else 1.5f)
}

/** The window behind everything: a soft, slightly grainy photograph of a nice sky over some trees. */
class PhotoSky(private val d: Float) : Drawable() {
    private var cache: Bitmap? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val grain by lazy { grainPaint(5L, 22) }
    private val dst = RectF()

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width() / 2; val h = bounds.height() / 2
        if (w <= 0 || h <= 0) { cache = null; return }
        val old = cache
        if (old != null && old.width == w && old.height == h) return
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm)
        val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat(); val dd = d / 2f
        q.shader = LinearGradient(0f, 0f, 0f, hf, intArrayOf(argb(0xFFB6DAF5), argb(0xFFD4EAF8), argb(0xFFFBF1DA)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q)
        q.shader = RadialGradient(wf * 0.84f, hf * 0.08f, wf * 0.8f, intArrayOf(al(0xFFFFF6D6, 0.9f), al(0xFFFFF6D6, 0f)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q)
        softClouds(c, q, wf, hf, dd, 3L, 6, 0.04f, 0.55f)
        // trees on the horizon, out of focus, and a light lawn
        val hy = hf * 0.9f
        val r = java.util.Random(8)
        for (k in 0 until 18) {
            val tx = k * wf / 17f + (r.nextFloat() - 0.5f) * 20 * dd; val tr = (30 + r.nextFloat() * 30) * dd
            q.shader = RadialGradient(tx, hy, tr, intArrayOf(al(0xFF9DB58A, 0.5f), al(0xFF9DB58A, 0f)), null, Shader.TileMode.CLAMP)
            c.drawCircle(tx, hy, tr, q)
        }
        q.shader = LinearGradient(0f, hy, 0f, hf, al(0xFFDCE6C4, 0f), al(0xFFDCE6C4, 0.9f), Shader.TileMode.CLAMP)
        c.drawRect(0f, hy, wf, hf, q)
        q.shader = RadialGradient(wf / 2, hf * 0.45f, maxOf(wf, hf) * 0.75f, intArrayOf(0, 0, al(0xFF000000, 0.12f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q)
        cache = bm
    }

    override fun draw(canvas: Canvas) {
        val bm = cache
        if (bm == null) { canvas.drawColor(argb(0xFFD4EAF8)); return }
        dst.set(bounds)
        canvas.drawBitmap(bm, null, dst, p)
        canvas.drawRect(dst, grain)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/** A cheap company website's scrolling marquee. */
class Marquee(ctx: Context) : Ticking(ctx, 30L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = casual(true) }
    private val msg = "  ★  WELCOME TO OUR APP  ★  YOUR SMILE IS IMPORTANT TO US  ★  NOW HIRING (WE ARE NOT HIRING)  ★  PLEASE DO NOT FEED THE CAT  " +
        "★  BEST VIEWED AT ARM'S LENGTH  ★  CUSTOMER SATISFACTION: PROBABLY  ★  ZERO DAYS SINCE THE CAT SIGHED  ★  THANK YOU FOR CHOOSING A SMILING COMPANY"
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = INK; canvas.drawRect(0f, 0f, w, h, p)
        txt.textSize = h * 0.52f; txt.color = YELLOW
        val tw = txt.measureText(msg)
        if (tw <= 0f) return
        var x = -((t * 55 * d) % tw)
        while (x < w) { canvas.drawText(msg, x, h * 0.7f, txt); x += tw }
    }
}

private fun headerWords(t: String): Pair<String, String> = when (t) {
    "notecard" -> "all smiles inc." to "making people smile since, like, recently"
    "search" -> "lost & found" to "if it isn't here, it's in the couch"
    "plugins" -> "office supplies" to "unofficial. mostly staplers."
    "settings" -> "the break room" to "the coffee is free. so is the advice."
    else -> t to "a smiling company :)"
}

internal fun MainActivity.smileHeader(t: String, right: List<View>) {
    val (title, sub) = headerWords(t)
    val banner = row()
    banner.background = Scribble(resources.displayMetrics.density, YELLOW, 16f, true)
    banner.setPadding(dp(12), dp(10), dp(16), dp(14))
    banner.addView(icon(R.drawable.ic_smilecat, 40, null), lin(dp(40), dp(40)).apply { setMargins(0, 0, dp(10), 0) })
    val words = col()
    words.addView(tv(title, 23f, INK, bold = true).apply { typeface = casual(true); isSingleLine = true; ellipsize = TextUtils.TruncateAt.END })
    words.addView(tv(sub, 11.5f, INK2).apply { typeface = casual(false) })
    banner.addView(words, lin(0, -2, 1f))
    right.forEach { banner.addView(it, lin(-2, -2).apply { setMargins(dp(4), 0, 0, 0) }) }
    content.addView(banner, lpm(4, 8))
    content.addView(Marquee(this), lin(-1, dp(24)).apply { setMargins(0, 0, 0, dp(16)) })
}

internal fun MainActivity.smileTabs() {
    tabs.setBackgroundColor(YELLOW)
    tabs.addView(View(this).apply { setBackgroundColor(INK) }, lin(-1, dp(3)))
    val r = row()
    r.setPadding(dp(8), dp(8), dp(8), dp(8))
    val d = resources.displayMetrics.density
    val items = listOf(
        Triple(MainActivity.Tab.NOTES, "clients", R.drawable.ic_tab_notes),
        Triple(MainActivity.Tab.SEARCH, "lost & found", R.drawable.ic_tab_search),
        Triple(MainActivity.Tab.PLUGINS, "supplies", R.drawable.ic_tab_plugins),
        Triple(MainActivity.Tab.SETTINGS, "break room", R.drawable.ic_paw))
    items.forEach { (t, name, ic) ->
        val on = tab == t
        val c = col().apply { gravity = Gravity.CENTER }
        c.background = Scribble(d, if (on) RED else WHITE, 14f, !on)
        if (on) c.translationY = 2 * d
        c.addView(icon(ic, 20, if (on) WHITE else INK), lin(dp(20), dp(20)))
        c.addView(tv(name, 11f, if (on) WHITE else INK, bold = true).apply { typeface = casual(true); isSingleLine = true }, lin(-2, -2).apply { setMargins(0, dp(2), 0, 0) })
        c.asButton(if (on) "$name tab, selected" else "$name tab")
        c.isSelected = on
        c.onTap { if (tab != t) { tab = t; render() } else sv.smoothScrollTo(0, 0) }
        r.addView(c, lin(0, dp(58), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
    }
    tabs.addView(r)
}

// =================================================================== the cast

/** The earnest round fellow: yellow, stubby, and sincerely delighted to be here. */
private fun drawRoundGuy(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, grin: Float, t: Float, blink: Boolean, d: Float,
                         jump: Float = 0f, wave: Float = 0f) {
    val sw = maxOf(1.6f * d, r * 0.09f)
    val y = cy - jump
    p.shader = null; p.style = Paint.Style.FILL
    p.color = al(INK, 0.18f); canvas.drawOval(cx - r * 0.85f, cy + r * 1.08f, cx + r * 0.85f, cy + r * 1.28f, p)
    // legs and feet
    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = sw * 1.15f; p.color = INK
    canvas.drawLine(cx - r * 0.35f, y + r * 0.85f, cx - r * 0.42f + boil(t, 1, 0.6f * d), y + r * 1.15f, p)
    canvas.drawLine(cx + r * 0.35f, y + r * 0.85f, cx + r * 0.42f + boil(t, 2, 0.6f * d), y + r * 1.15f, p)
    p.style = Paint.Style.FILL
    canvas.drawOval(cx - r * 0.62f, y + r * 1.08f, cx - r * 0.26f, y + r * 1.24f, p)
    canvas.drawOval(cx + r * 0.26f, y + r * 1.08f, cx + r * 0.62f, y + r * 1.24f, p)
    // arms: an ink line with a yellow line on top
    fun arm(x1: Float, y1: Float, x2: Float, y2: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = r * 0.24f + sw * 2f; p.color = INK; canvas.drawLine(x1, y1, x2, y2, p)
        p.strokeWidth = r * 0.24f; p.color = YELLOW; canvas.drawLine(x1, y1, x2, y2, p)
        p.style = Paint.Style.FILL
    }
    arm(cx - r * 0.85f, y + r * 0.1f, cx - r * 1.3f, y - r * 0.15f - wave * r * 0.6f + boil(t, 3, 0.8f * d))
    arm(cx + r * 0.85f, y + r * 0.1f, cx + r * 1.28f, y + r * 0.32f + boil(t, 4, 0.8f * d))
    // body
    path.reset()
    path.addOval(cx - r + boil(t, 5, 0.6f * d), y - r * 1.02f + boil(t, 6, 0.6f * d), cx + r + boil(t, 7, 0.6f * d), y + r * 0.98f, Path.Direction.CW)
    inked(canvas, p, path, YELLOW, sw)
    p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f; p.color = al(WHITE, 0.7f)
    canvas.drawArc(cx - r * 0.74f, y - r * 0.8f, cx + r * 0.2f, y + r * 0.1f, 200f, 50f, false, p)
    p.style = Paint.Style.FILL
    // eyes
    val ey = y - r * 0.22f
    for (sx in floatArrayOf(-1f, 1f)) {
        val ex = cx + sx * r * 0.33f
        if (blink) { p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawLine(ex - r * 0.14f, ey, ex + r * 0.14f, ey, p); p.style = Paint.Style.FILL }
        else {
            inkedOval(canvas, p, ex - r * 0.16f, ey - r * 0.22f, ex + r * 0.16f, ey + r * 0.22f, WHITE, sw * 0.8f)
            p.color = INK; canvas.drawCircle(ex + r * 0.03f, ey + r * 0.04f, r * 0.1f, p)
            p.color = WHITE; canvas.drawCircle(ex + r * 0.06f, ey - r * 0.01f, r * 0.035f, p)
        }
    }
    p.color = al(PINK, 0.75f)
    canvas.drawOval(cx - r * 0.74f, y + r * 0.02f, cx - r * 0.44f, y + r * 0.2f, p)
    canvas.drawOval(cx + r * 0.44f, y + r * 0.02f, cx + r * 0.74f, y + r * 0.2f, p)
    // the enormous, sincere grin
    val mw = r * (0.3f + grin * 0.22f); val md = r * (0.12f + grin * 0.4f); val my = y + r * 0.18f
    path.reset(); path.moveTo(cx - mw, my); path.quadTo(cx, my + md * 2f, cx + mw, my); path.close()
    p.style = Paint.Style.FILL; p.color = argb(0xFF7A1020); canvas.drawPath(path, p)
    canvas.save(); canvas.clipPath(path)
    p.color = argb(0xFFFF6A86); canvas.drawCircle(cx, my + md * 1.35f, mw * 0.6f, p)
    p.color = WHITE; canvas.drawRect(cx - mw, my - 1f, cx + mw, my + md * 0.3f, p)
    canvas.restore()
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = INK; canvas.drawPath(path, p); p.style = Paint.Style.FILL
}

/** The cat: black, in a shirt and tie, half-lidded, holding a mug. Unbothered by all of it. */
private fun drawDeskCat(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, t: Float, d: Float, sip: Float = 0f, mug: Boolean = true) {
    val sw = maxOf(1.4f * d, r * 0.08f)
    p.shader = null
    path.reset(); path.addRoundRect(cx - r * 0.78f, cy - r * 0.15f, cx + r * 0.78f, cy + r * 2.0f, r * 0.5f, r * 0.5f, Path.Direction.CW)
    inked(canvas, p, path, CAT, sw)
    path.reset(); path.moveTo(cx - r * 0.36f, cy - r * 0.12f); path.lineTo(cx, cy + r * 0.55f); path.lineTo(cx + r * 0.36f, cy - r * 0.12f); path.close()
    inked(canvas, p, path, WHITE, sw * 0.7f)
    path.reset(); path.moveTo(cx - r * 0.1f, cy - r * 0.05f); path.lineTo(cx + r * 0.1f, cy - r * 0.05f); path.lineTo(cx + r * 0.15f, cy + r * 0.5f)
    path.lineTo(cx, cy + r * 0.7f); path.lineTo(cx - r * 0.15f, cy + r * 0.5f); path.close()
    inked(canvas, p, path, RED, sw * 0.6f)
    val hy = cy - r * 0.72f + boil(t, 11, 0.5f * d)
    path.reset(); path.moveTo(cx - r * 0.75f, hy - r * 0.35f); path.lineTo(cx - r * 0.82f, hy - r * 1.2f); path.lineTo(cx - r * 0.2f, hy - r * 0.72f); path.close()
    inked(canvas, p, path, CAT, sw)
    path.reset(); path.moveTo(cx + r * 0.75f, hy - r * 0.35f); path.lineTo(cx + r * 0.82f, hy - r * 1.2f); path.lineTo(cx + r * 0.2f, hy - r * 0.72f); path.close()
    inked(canvas, p, path, CAT, sw)
    path.reset(); path.addCircle(cx, hy, r, Path.Direction.CW); inked(canvas, p, path, CAT, sw)
    for (sx in floatArrayOf(-1f, 1f)) {
        val ex = cx + sx * r * 0.36f; val ey = hy - r * 0.05f
        p.color = YELLOW; canvas.drawOval(ex - r * 0.22f, ey - r * 0.15f, ex + r * 0.22f, ey + r * 0.15f, p)
        p.color = CAT; canvas.drawRect(ex - r * 0.25f, ey - r * 0.18f, ex + r * 0.25f, ey - r * 0.01f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.6f; p.color = argb(0xFF6A615A)
        canvas.drawLine(ex - r * 0.22f, ey - r * 0.01f, ex + r * 0.22f, ey - r * 0.01f, p)
        p.style = Paint.Style.FILL; p.color = INK
        canvas.drawRect(ex - r * 0.03f, ey, ex + r * 0.03f, ey + r * 0.13f, p)
    }
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = argb(0xFF6A615A)
    canvas.drawLine(cx - r * 0.16f, hy + r * 0.45f, cx + r * 0.16f, hy + r * 0.45f, p)
    p.style = Paint.Style.FILL
    if (!mug) return
    val mx = cx + r * 0.98f; val my = cy + r * 0.55f - sip * r * 0.85f
    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.26f; p.color = CAT
    canvas.drawLine(cx + r * 0.58f, cy + r * 0.3f, mx - r * 0.12f, my + r * 0.15f, p)
    p.style = Paint.Style.FILL
    path.reset(); path.addRoundRect(mx - r * 0.24f, my - r * 0.32f, mx + r * 0.24f, my + r * 0.26f, r * 0.07f, r * 0.07f, Path.Direction.CW)
    inked(canvas, p, path, WHITE, sw * 0.7f)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = INK
    canvas.drawArc(mx + r * 0.14f, my - r * 0.18f, mx + r * 0.42f, my + r * 0.12f, -90f, 180f, false, p)
    p.color = al(INK, 0.35f)
    for (k in 0..1) {
        path.reset(); val sx = mx - r * 0.08f + k * r * 0.16f
        path.moveTo(sx, my - r * 0.38f)
        for (j in 1..5) path.lineTo(sx + sin(t * 3f + j + k) * r * 0.06f, my - r * 0.38f - j * r * 0.09f)
        canvas.drawPath(path, p)
    }
    p.style = Paint.Style.FILL
}

/** A customer's face: [mood] runs from -1 (miserable) to 1 (beaming). */
private fun drawFace(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, fr: Float, fill: Int, mood: Float, d: Float, t: Float, k: Int) {
    val sw = maxOf(1.4f * d, fr * 0.08f)
    path.reset(); path.addCircle(cx + boil(t, k, 0.5f * d), cy + boil(t, k + 1, 0.5f * d), fr, Path.Direction.CW)
    inked(canvas, p, path, fill, sw)
    val ey = cy - fr * 0.15f
    for (sx in floatArrayOf(-1f, 1f)) {
        val ex = cx + sx * fr * 0.35f
        p.color = INK; canvas.drawCircle(ex, ey, fr * 0.12f, p)
        p.color = WHITE; canvas.drawCircle(ex + fr * 0.04f, ey - fr * 0.04f, fr * 0.04f, p)
        if (mood < -0.25f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = INK; p.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(ex - sx * fr * 0.16f, ey - fr * 0.24f, ex + sx * fr * 0.14f, ey - fr * 0.33f, p)
            p.style = Paint.Style.FILL
        }
    }
    val my = cy + fr * 0.38f
    if (mood >= 0.5f) {
        val mw = fr * (0.34f + (mood - 0.5f) * 0.3f); val md = fr * (0.22f + (mood - 0.5f) * 0.3f)
        path.reset(); path.moveTo(cx - mw, my - fr * 0.06f); path.quadTo(cx, my + md * 2f, cx + mw, my - fr * 0.06f); path.close()
        inked(canvas, p, path, argb(0xFF7A1020), sw * 0.7f)
        p.color = al(PINK, 0.8f)
        canvas.drawCircle(cx - fr * 0.6f, cy + fr * 0.18f, fr * 0.13f, p); canvas.drawCircle(cx + fr * 0.6f, cy + fr * 0.18f, fr * 0.13f, p)
    } else {
        p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; p.strokeCap = Paint.Cap.ROUND
        path.reset(); path.moveTo(cx - fr * 0.32f, my); path.quadTo(cx, my + mood * fr * 0.5f, cx + fr * 0.32f, my)
        canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
    }
}

// =================================================================== the office lobby (home, no card)

/** The front desk: a soft, rendered room through which two flat cartoon coworkers greet you. Tap for confetti. */
class OfficeHero(ctx: Context) : TapHero(ctx, Personality.Say.SMILE_DESC) {
    var onPoke: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var jump = -1f; private var sip = -1f; private var blink = 0f
    private var line = SmileCo.DEADPAN.random(); private var lineT = 0f
    private val confetti = ArrayList<FloatArray>()
    private val rnd = java.util.Random()
    private var bg: Bitmap? = null

    override fun tap() {
        jump = 0f; sip = 0f; line = SmileCo.DEADPAN.random(); lineT = 0f
        onPoke?.invoke(); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        repeat(22) { confetti.add(floatArrayOf(0.34f, 0.5f, (rnd.nextFloat() - 0.5f) * 0.9f, -0.6f - rnd.nextFloat() * 0.5f, 0f, rnd.nextFloat(), rnd.nextFloat() * 360f)) }
    }

    override fun tick(s: Float) {
        if (jump >= 0f) { jump += s * 1.7f; if (jump > 1f) jump = -1f }
        if (sip >= 0f) { sip += s * 0.6f; if (sip > 1f) sip = -1f }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.01f) 0.12f else 0f
        lineT += s; if (lineT > 7f) { lineT = 0f; line = SmileCo.DEADPAN.random() }
        val ci = confetti.iterator()
        while (ci.hasNext()) { val c = ci.next(); c[0] += c[2] * s; c[1] += c[3] * s; c[3] += s * 1.1f; c[4] += s; c[6] += s * 300f; if (c[4] > 1.8f) ci.remove() }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    /** The "real" room, rendered once: warm wall, a window onto a soft sky, sunlight, shadows, grain. */
    private fun room(w: Int, h: Int, d: Float): Bitmap {
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat()
        q.shader = LinearGradient(0f, 0f, 0f, hf, argb(0xFFF1E6CC), argb(0xFFD6C29C), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf, q)
        // the window, with a soft photographic sky and a hazy skyline
        val wl = wf * 0.36f; val wt = hf * 0.07f; val wr = wf * 0.76f; val wb = hf * 0.52f
        c.save(); c.clipRect(wl, wt, wr, wb)
        q.shader = LinearGradient(0f, wt, 0f, wb, argb(0xFF8EC1EE), argb(0xFFE8F1F2), Shader.TileMode.CLAMP); c.drawRect(wl, wt, wr, wb, q)
        softClouds(c, q, wf, hf * 0.5f, d * 0.6f, 9L, 3, 0.15f, 0.6f)
        val r = java.util.Random(4)
        var x = wl
        while (x < wr) { val bw = (10 + r.nextFloat() * 18) * d; val bh = (14 + r.nextFloat() * 40) * d
            q.shader = null; q.color = al(0xFF7F93A8, 0.55f); c.drawRect(x, wb - bh, x + bw, wb, q); x += bw + 2 * d }
        c.restore()
        // sunlight through the window across the wall
        val beam = Path().apply { moveTo(wl, wb); lineTo(wr, wb); lineTo(wr + wf * 0.18f, hf); lineTo(wl + wf * 0.05f, hf); close() }
        q.shader = LinearGradient(0f, wb, 0f, hf, al(0xFFFFF5D0, 0.45f), al(0xFFFFF5D0, 0f), Shader.TileMode.CLAMP); c.drawPath(beam, q)
        // ambient shadow under the ceiling and in the corners
        q.shader = LinearGradient(0f, 0f, 0f, hf * 0.18f, al(0xFF000000, 0.12f), al(0xFF000000, 0f), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf * 0.18f, q)
        q.shader = RadialGradient(wf / 2, hf * 0.45f, maxOf(wf, hf) * 0.8f, intArrayOf(0, 0, al(0xFF000000, 0.22f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q)
        q.shader = null
        c.drawRect(0f, 0f, wf, hf, grainPaint(7L, 18))
        return bm
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 2f || h < 2f) return
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        val b = bg ?: room(width, height, d).also { bg = it }
        canvas.drawBitmap(b, 0f, 0f, null)
        // flat things on the real wall: the window frame, a poster, a plant
        val wl = w * 0.36f; val wt = h * 0.07f; val wr = w * 0.76f; val wb = h * 0.52f
        p.style = Paint.Style.STROKE; p.strokeWidth = 5 * d; p.color = WHITE; canvas.drawRect(wl, wt, wr, wb, p)
        p.strokeWidth = 1.8f * d; p.color = INK; canvas.drawRect(wl - 2.5f * d, wt - 2.5f * d, wr + 2.5f * d, wb + 2.5f * d, p)
        p.strokeWidth = 3 * d; p.color = WHITE; canvas.drawLine((wl + wr) / 2, wt, (wl + wr) / 2, wb, p)
        p.style = Paint.Style.FILL
        // the poster
        val pl = w * 0.05f; val pt = h * 0.1f; val pr = w * 0.27f; val pb = h * 0.44f
        path.reset(); path.addRect(pl, pt, pr, pb, Path.Direction.CW); inked(canvas, p, path, WHITE, 1.8f * d)
        drawFace(canvas, p, path, (pl + pr) / 2, pt + (pb - pt) * 0.4f, (pr - pl) * 0.24f, YELLOW, 1f, d, t, 40)
        tp.typeface = casual(true); tp.color = RED; tp.textSize = (pr - pl) * 0.15f
        block(canvas, "SMILE.", (pl + pr) / 2, pt + (pb - pt) * 0.66f, pr - pl, tp, true)
        tp.typeface = casual(false); tp.color = INK2; tp.textSize = (pr - pl) * 0.1f
        block(canvas, "(please)", (pl + pr) / 2, pt + (pb - pt) * 0.82f, pr - pl, tp, true)
        // the plant
        val px = w * 0.9f; val pot = h * 0.7f - 26 * d
        for (k in 0 until 5) {
            val a = -PI.toFloat() / 2 + (k - 2) * 0.42f + sin(t * 1.3f + k) * 0.04f
            path.reset(); path.moveTo(px, pot); path.quadTo(px + cos(a) * 30 * d, pot + sin(a) * 30 * d - 14 * d, px + cos(a) * 46 * d, pot + sin(a) * 52 * d)
            path.quadTo(px + cos(a) * 20 * d, pot + sin(a) * 22 * d, px, pot); path.close()
            inked(canvas, p, path, argb(0xFF4FA84A), 1.4f * d)
        }
        path.reset(); path.moveTo(px - 16 * d, pot); path.lineTo(px + 16 * d, pot); path.lineTo(px + 12 * d, pot + 27 * d); path.lineTo(px - 12 * d, pot + 27 * d); path.close()
        inked(canvas, p, path, argb(0xFFD0663A), 1.8f * d)
        // the coworkers, behind the desk
        val j = if (jump >= 0f) sin(jump * PI.toFloat()) * h * 0.16f else 0f
        drawRoundGuy(canvas, p, path, w * 0.3f, h * 0.56f, h * 0.16f, if (jump >= 0f) 1f else 0.62f, t, blink > 0f, d, j, if (jump >= 0f) 1f else 0f)
        val s = if (sip >= 0f) sin(sip * PI.toFloat()) else 0f
        drawDeskCat(canvas, p, path, w * 0.64f, h * 0.48f, h * 0.115f, t, d, s)
        // the desk
        val dt = h * 0.7f
        path.reset(); path.addRect(w * 0.03f, dt, w * 0.97f, h + 4 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC98D52), 2.2f * d)
        p.color = argb(0xFFE0A96A); canvas.drawRect(w * 0.03f + 1.2f * d, dt + 1.2f * d, w * 0.97f - 1.2f * d, dt + 8 * d, p)
        // the bell
        val bx0 = w * 0.5f
        path.reset(); path.addArc(bx0 - 14 * d, dt - 16 * d, bx0 + 14 * d, dt + 4 * d, 180f, 180f); path.close(); inked(canvas, p, path, argb(0xFFD8DDE3), 1.6f * d)
        p.color = INK; canvas.drawCircle(bx0, dt - 17 * d, 2.5f * d, p)
        p.color = WHITE; canvas.drawCircle(bx0 - 6 * d, dt - 10 * d, 2 * d, p)
        // the sign on the front of the desk
        val sl = w * 0.28f; val sr = w * 0.72f; val st = dt + h * 0.08f; val sb = dt + h * 0.24f
        path.reset(); path.addRect(sl, st, sr, sb, Path.Direction.CW); inked(canvas, p, path, argb(0xFFFFFDF0), 1.8f * d)
        tp.typeface = casual(true); tp.color = RED; tp.textSize = (sb - st) * 0.5f
        val sign = "HOW CAN WE HELP :)"
        val fit = (sr - sl) * 0.88f
        if (tp.measureText(sign) > fit) tp.textSize *= fit / tp.measureText(sign)
        tp.textAlign = Paint.Align.CENTER
        canvas.drawText(sign, (sl + sr) / 2, (st + sb) / 2 - (tp.ascent() + tp.descent()) / 2, tp)
        tp.textAlign = Paint.Align.LEFT
        // the cat's dry remark
        tp.typeface = casual(false); tp.color = INK; tp.textSize = 11 * d
        val bw = minOf(tp.measureText(line) + 20 * d, w * 0.5f)
        val bx = (w * 0.7f).coerceIn(bw / 2 + 6 * d, w - bw / 2 - 6 * d); val by = h * 0.08f
        val bh = 26 * d
        path.reset(); path.addRoundRect(bx - bw / 2, by, bx + bw / 2, by + bh, 10 * d, 10 * d, Path.Direction.CW)
        path.moveTo(bx - 4 * d, by + bh - 1f); path.lineTo(bx + 2 * d, by + bh + 9 * d); path.lineTo(bx + 8 * d, by + bh - 1f)
        inked(canvas, p, path, WHITE, 1.6f * d)
        block(canvas, line, bx, by + bh * 0.2f, bw - 12 * d, tp, true)
        // confetti
        for (c in confetti) {
            val a = (1f - c[4] / 1.8f).coerceIn(0f, 1f)
            val cc = intArrayOf(RED, argb(0xFF2E7BE0), argb(0xFF3FB04A), YELLOW, PINK)[(c[5] * 5).toInt().coerceIn(0, 4)]
            p.color = al(cc, a)
            canvas.save(); canvas.rotate(c[6], c[0] * w, c[1] * h)
            canvas.drawRect(c[0] * w - 3.5f * d, c[1] * h - 2 * d, c[0] * w + 3.5f * d, c[1] * h + 2 * d, p)
            canvas.restore()
        }
        canvas.restore()
    }
}

/** A take-a-number dispenser and a NOW SERVING display that never quite gets to you. */
class TicketBox(ctx: Context) : TapHero(ctx, "Ticket dispenser. Tap to take a number.") {
    var mine = 41
    var serving = 38
    var onTake: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var pop = -1f

    override fun tap() {
        mine++; pop = 0f
        onTake?.invoke(mine)
        contentDescription = "Your number is $mine. Now serving $serving."
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
    override fun tick(s: Float) { if (pop >= 0f) { pop += s * 1.4f; if (pop > 1f) pop = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        // the dispenser, on its pole
        val cx = w * 0.18f
        p.color = INK; canvas.drawRect(cx - 3 * d, h * 0.55f, cx + 3 * d, h - 4 * d, p)
        canvas.drawOval(cx - 22 * d, h - 10 * d, cx + 22 * d, h - 2 * d, p)
        path.reset(); path.addRoundRect(cx - 34 * d, h * 0.14f, cx + 34 * d, h * 0.6f, 18 * d, 18 * d, Path.Direction.CW)
        inked(canvas, p, path, RED, 2.2f * d)
        p.color = al(WHITE, 0.5f); canvas.drawRoundRect(cx - 26 * d, h * 0.18f, cx - 12 * d, h * 0.44f, 6 * d, 6 * d, p)
        p.color = INK; canvas.drawRect(cx - 18 * d, h * 0.13f, cx + 18 * d, h * 0.13f + 4 * d, p)
        // the ticket: sticking out, or flying off
        val ty = h * 0.13f
        canvas.save()
        if (pop >= 0f) { canvas.translate(pop * 40 * d, -pop * 26 * d); canvas.rotate(pop * 40f, cx, ty) }
        path.reset(); path.addRect(cx - 13 * d, ty - 22 * d, cx + 13 * d, ty + 2 * d, Path.Direction.CW)
        inked(canvas, p, path, argb(0xFFFFF3B8), 1.4f * d)
        tp.typeface = Typeface.MONOSPACE; tp.color = INK; tp.textSize = 8.5f * d
        block(canvas, "%03d".format((if (pop >= 0f) mine else mine + 1) % 1000), cx, ty - 17 * d, 26 * d, tp, true)
        canvas.restore()
        // the display
        val dl = w * 0.36f; val dr = w - 4 * d; val dt = h * 0.08f; val db = h * 0.92f
        path.reset(); path.addRoundRect(dl, dt, dr - 3 * d, db - 3 * d, 10 * d, 10 * d, Path.Direction.CW)
        p.color = INK; canvas.save(); canvas.translate(3 * d, 3 * d); canvas.drawPath(path, p); canvas.restore()
        p.color = argb(0xFF141210); canvas.drawPath(path, p)
        tp.typeface = casual(true); tp.color = argb(0xFFFF6A5A); tp.textSize = 10 * d
        block(canvas, "NOW SERVING", (dl + dr) / 2, dt + 8 * d, dr - dl, tp, true)
        val big = "%02d".format(serving % 100)
        p.color = al(0xFFFF3A2A, 0.25f); p.textSize = (db - dt) * 0.46f; p.typeface = Typeface.MONOSPACE; p.textAlign = Paint.Align.CENTER
        canvas.drawText("88", (dl + dr) / 2, dt + (db - dt) * 0.66f, p)
        p.color = argb(0xFFFF3A2A); p.setShadowLayer(8 * d, 0f, 0f, argb(0xFFFF3A2A))
        canvas.drawText(big, (dl + dr) / 2, dt + (db - dt) * 0.66f, p)
        p.clearShadowLayer(); p.textAlign = Paint.Align.LEFT
        tp.typeface = casual(false); tp.color = argb(0xFFE8E0D0); tp.textSize = 10.5f * d
        block(canvas, "your number: %03d · est. wait: yes".format(mine % 1000), (dl + dr) / 2, db - 22 * d, dr - dl - 12 * d, tp, true)
    }
}

/** THIS OFFICE HAS GONE [n] DAYS WITHOUT AN INCIDENT. */
class IncidentSign(ctx: Context, private val days: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init {
        contentDescription = "This office has gone $days ${if (days == 1) "day" else "days"} without an incident."
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f) return
        val off = 3.5f * d
        wobble(path, 2 * d, 2 * d, w - off - 2 * d, h - off - 2 * d, 8 * d, 77, 1f * d, 14 * d)
        p.color = INK; canvas.save(); canvas.translate(off, off); canvas.drawPath(path, p); canvas.restore()
        inked(canvas, p, path, WHITE, 2.2f * d)
        canvas.save(); canvas.clipPath(path)
        p.color = argb(0xFF2E8B3E); canvas.drawRect(0f, 0f, w, h * 0.24f, p)
        canvas.restore()
        tp.typeface = casual(true); tp.color = WHITE; tp.textSize = 10 * d
        block(canvas, "THIS OFFICE HAS GONE", w / 2, h * 0.07f, w - 16 * d, tp, true)
        // the number, on a flip card
        val nl = w * 0.28f; val nr = w * 0.72f; val nt = h * 0.3f; val nb = h * 0.62f
        p.color = argb(0xFF232020); canvas.drawRoundRect(nl, nt, nr - off, nb, 6 * d, 6 * d, p)
        p.textAlign = Paint.Align.CENTER; p.typeface = casual(true); p.color = WHITE; p.textSize = (nb - nt) * 0.72f
        canvas.drawText(if (days > 99) "99+" else "$days", (nl + nr - off) / 2, nt + (nb - nt) * 0.78f, p)
        p.textAlign = Paint.Align.LEFT
        p.color = al(WHITE, 0.25f); canvas.drawRect(nl, (nt + nb) / 2, nr - off, (nt + nb) / 2 + 1.5f * d, p)
        tp.typeface = casual(true); tp.color = INK; tp.textSize = 10.5f * d
        block(canvas, "DAYS WITHOUT AN INCIDENT", w / 2, h * 0.66f, w - 16 * d, tp, true)
        tp.typeface = casual(false); tp.color = INK2; tp.textSize = 9.5f * d
        block(canvas, if (days == 0) "(there was an incident)" else "(the cat disputes this)", w / 2, h * 0.84f, w - 16 * d, tp, true)
    }
}

/** EMPLOYEE OF THE MONTH: the cat. Every month. Tap and the other one peeks in, hopefully. */
class EmployeeFrame(ctx: Context) : TapHero(ctx, "Employee of the month. Tap to check on them.") {
    var onCheck: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var taps = 0
    private var peek = -1f
    private var note = ""

    override fun tap() {
        taps++; peek = 0f; note = SmileCo.PEEK[(taps - 1) % SmileCo.PEEK.size]
        onCheck?.invoke(taps); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
    override fun tick(s: Float) { if (peek >= 0f) { peek += s / 2.4f; if (peek > 1f) peek = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f) return
        // a gilded frame: the one realistic object on the wall
        val fl = 4 * d; val ft = 2 * d; val fr = w - 4 * d; val fb = h * 0.76f
        p.shader = LinearGradient(fl, ft, fr, fb, intArrayOf(argb(0xFFFFF0A8), argb(0xFFC9932A), argb(0xFFFFE27A), argb(0xFF8A6410)), floatArrayOf(0f, 0.35f, 0.6f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(fl, ft, fr, fb, p)
        p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = al(0xFF5A3F08, 0.8f)
        canvas.drawRect(fl + 7 * d, ft + 7 * d, fr - 7 * d, fb - 7 * d, p); canvas.drawRect(fl, ft, fr, fb, p); p.style = Paint.Style.FILL
        // the portrait, on a soft studio backdrop
        val il = fl + 10 * d; val itop = ft + 10 * d; val ir = fr - 10 * d; val ib = fb - 10 * d
        canvas.save(); canvas.clipRect(il, itop, ir, ib)
        p.shader = RadialGradient((il + ir) / 2, itop + (ib - itop) * 0.35f, (ir - il) * 0.9f, intArrayOf(argb(0xFF9FB4C8), argb(0xFF4E5E72)), null, Shader.TileMode.CLAMP)
        canvas.drawRect(il, itop, ir, ib, p); p.shader = null
        val cr = minOf(ir - il, ib - itop) * 0.24f
        drawDeskCat(canvas, p, path, (il + ir) / 2, itop + (ib - itop) * 0.62f, cr, t, d, mug = false)
        if (peek >= 0f) {
            val up = sin(peek * PI.toFloat()) * cr * 1.6f
            drawRoundGuy(canvas, p, path, il + (ir - il) * 0.22f, ib + cr * 0.95f - up, cr * 0.8f, 0.9f, t, false, d)
        }
        canvas.restore()
        // the plaque
        val pl = w * 0.12f; val pr = w * 0.88f; val pt = h * 0.8f; val pb = h - 2 * d
        p.shader = LinearGradient(pl, pt, pr, pb, argb(0xFFE8C860), argb(0xFFB08420), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(pl, pt, pr, pb, 3 * d, 3 * d, p); p.shader = null
        tp.typeface = casual(true); tp.color = argb(0xFF3A2804); tp.textSize = 8.5f * d
        block(canvas, if (peek >= 0f && note.isNotEmpty()) note else "EMPLOYEE OF THE MONTH · every month", w / 2, pt + 3 * d, pr - pl - 6 * d, tp, true)
    }
}

/** A network-style bumper: plain white lowercase words on black. */
internal fun Context.bumper(line: String): TextView = TextView(this).apply {
    text = line
    setTextColor(WHITE)
    setBackgroundColor(argb(0xFF050505))
    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    textSize = 15f
    setLineSpacing(0f, 1.15f)
    gravity = Gravity.BOTTOM or Gravity.START
    minHeight = dp(120)
    setPadding(dp(18), dp(18), dp(18), dp(18))
}

internal fun MainActivity.smileLobby() {
    val sp = getSharedPreferences("stats", Context.MODE_PRIVATE)
    val lp = getSharedPreferences("looks", Context.MODE_PRIVATE)
    val today = java.time.LocalDate.now().toEpochDay()
    val streak = if (sp.getLong("last", -1L) >= today - 1) sp.getInt("streak", 0) else 0
    // DEBUG (shots branch only): fake client files
    content.addView(SmileMeter(this, 0.62f), lpm(0, 6).apply { height = dp(24) })
    for (t in listOf("Groceries\n- [x] eggs\n- [x] milk\n- [ ] bread", "Shift notes\nclose at 10, count the till twice, mop the back", "Done list\n- [x] laundry\n- [x] call mom", "Ideas for the club\nflyers, a raffle, maybe pizza"))
        content.addView(clientFile(Note(t, pinned = t.startsWith("Shift"))), lpm(0, 10))
    content.addView(OfficeHero(this).apply { onPoke = { achieve("poked") } }, lin(-1, dp(250)).apply { setMargins(0, 0, 0, dp(14)) })
    // what you actually came here to do
    val how = card()
    val hr = row()
    hr.addView(icon(R.drawable.ic_nfc, 30, RED), lin(dp(30), dp(30)).apply { setMargins(0, 0, dp(12), 0) })
    val hw = col()
    hw.addView(tv(Personality.Say.HOME_TITLE, 18f, INK, bold = true))
    hw.addView(tv(Personality.Say.HOME_SUB, 13f, INK2), lpm(2, 0))
    hr.addView(hw, lin(0, -2, 1f))
    how.addView(hr)
    content.addView(how, lpm(0, 14))
    nfcBanner()
    // take a number
    val box = TicketBox(this)
    box.mine = lp.getInt("smile_ticket", 41); box.serving = SmileCo.servingFor(box.mine)
    box.onTake = { n -> lp.edit().putInt("smile_ticket", n).apply(); box.serving = SmileCo.servingFor(n); achieve("take_number") }
    content.addView(box, lin(-1, dp(124)).apply { setMargins(0, dp(4), 0, dp(14)) })
    // the wall
    val wall = row(false)
    wall.addView(IncidentSign(this, streak), lin(0, dp(176), 1f).apply { setMargins(0, 0, dp(6), 0) })
    wall.addView(EmployeeFrame(this).apply { onCheck = { n -> if (n >= 5) achieve("eotm") } }, lin(0, dp(176), 1f).apply { setMargins(dp(6), 0, 0, 0) })
    content.addView(wall, lpm(0, 18))
    // around the office
    content.addView(label("around the office"), lpm(0, 8))
    content.addView(Btn(this, "Smile Rush · the game", Btn.PRIMARY, R.drawable.ic_gamepad).tap { SmileCo.section = 0; openLookPage() }, lpm(0, 10))
    val two = row()
    two.addView(Btn(this, "Case files", Btn.QUIET, R.drawable.ic_folder).tap { SmileCo.section = 1; openLookPage() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    two.addView(Btn(this, "Waiting room", Btn.QUIET, R.drawable.ic_phone).tap { SmileCo.section = 2; openLookPage() }, lin(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
    content.addView(two, lpm(0, 14))
    content.addView(caption("clients seen: ${sp.getInt("reads", 0)} · files saved: ${sp.getInt("saves", 0)} · smiles made: ${Achievements.count(this, "smiles_made")}"), lpm(0, 16))
    content.addView(bumper(SmileCo.BUMPERS.random()), lpm(0, 18))
    Looks.cur?.strip?.let { st -> content.addView(st(this), lin(-1, dp(Looks.cur!!.stripDp)).apply { setMargins(0, 0, 0, dp(16)) }) }
    content.addView(space(24))
}

// =================================================================== notes as client files

/** A manila folder with a tab, a sheet of paper peeking out, an ink outline and a hard shadow. */
class Folder(private val d: Float, private val seed: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = Path(); private val tab = Path(); private val sheet = Path(); private val shade = Path()
    override fun onBoundsChange(bounds: Rect) {
        val sw = 2.2f * d; val off = 3.5f * d
        val l = bounds.left + sw; val t = bounds.top + sw; val r = bounds.right - sw - off; val b = bounds.bottom - sw - off
        val tabH = 14 * d
        wobble(tab, l + 6 * d, t, l + (r - l) * 0.4f, t + tabH + 10 * d, 6 * d, seed, 0.9f * d, 12 * d)
        wobble(sheet, l + (r - l) * 0.5f, t + tabH * 0.3f, r - 14 * d, t + tabH + 12 * d, 2 * d, seed * 3 + 1, 0.7f * d, 14 * d)
        wobble(body, l, t + tabH, r, b, 10 * d, seed * 5 + 2, 1.1f * d, 14 * d)
        shade.set(body); shade.offset(off, off)
    }
    override fun draw(canvas: Canvas) {
        p.style = Paint.Style.FILL; p.color = INK; canvas.drawPath(shade, p)
        draw1(canvas, tab, argb(0xFFE7C57B), 2f)
        draw1(canvas, sheet, WHITE, 1.3f)
        draw1(canvas, body, MANILA, 2.2f)
        val b = bounds
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = al(0xFFB08A3A, 0.45f)
        canvas.drawLine(b.left + 14 * d, b.top + 30 * d, b.right - 22 * d, b.top + 30 * d, p)
        p.style = Paint.Style.FILL
    }
    private fun draw1(canvas: Canvas, path: Path, fill: Int, sw: Float) {
        p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = sw * d; p.strokeJoin = Paint.Join.ROUND; p.color = INK; canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

internal fun MainActivity.clientFile(n: Note): View {
    val box = FrameLayout(this)
    val f = col()
    val no = (n.title.hashCode() and 0x7fffffff) % 900 + 100
    f.background = Folder(resources.displayMetrics.density, no)
    f.setPadding(dp(16), dp(30), dp(20), dp(18))
    f.addView(tv("CLIENT FILE #$no", 10f, INK2).apply { typeface = Typeface.MONOSPACE; letterSpacing = 0.12f })
    f.addView(tv(n.title, 17f, INK, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, lpm(2, 0).apply { rightMargin = dp(84) })
    val burn = isBurn(n)
    val total = Regex("(?m)^- \\[( |x|X)] ").findAll(n.text).count()
    val done = Regex("(?m)^- \\[[xX]] ").findAll(n.text).count()
    if (burn) f.addView(tv("shred after reading · contents hidden", 13f, INK2), lpm(6, 0))
    else {
        val preview = previewOf(n.text)
        if (preview.isNotEmpty()) f.addView(tv(preview, 14f, INK2).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END }, lpm(4, 0))
        val pills = row()
        if (total > 0) pills.addView(pill("$done/$total done", C.GREEN), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (n.repeat != ' ' && has('r')) pills.addView(pill(if (n.repeat == 'd') "↻ daily" else "↻ weekly", C.AMBER), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (has('t')) {
            n.tags.take(3).forEach { pills.addView(pill("#$it", C.GEM), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) }) }
            if (n.tags.size > 3) pills.addView(pill("+${n.tags.size - 3}", C.TEXT_MUTED))
        }
        if (pills.childCount > 0) f.addView(pills, lpm(10, 0))
    }
    box.addView(f, FrameLayout.LayoutParams(-1, -2))
    val stamp: Pair<String, Int>? = when {
        burn -> "SHRED" to RED
        n.pinned && has('p') -> "VIP" to RED
        total > 0 && done == total -> "RESOLVED :)" to GREEN_INK
        total > 0 -> "IN PROGRESS" to AMBER_INK
        else -> null
    }
    if (stamp != null) {
        val s = tv(stamp.first, 12f, stamp.second, bold = true).apply {
            setPadding(dp(8), dp(2), dp(8), dp(2)); letterSpacing = 0.06f
            background = GradientDrawable().apply { setStroke(dp(2), stamp.second); cornerRadius = dpf(4f) }
            rotation = -9f; alpha = 0.88f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        box.addView(s, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(32), dp(22), 0) })
    }
    val desc = listOfNotNull("Client file: ${n.title}", stamp?.first?.lowercase(), if (total > 0) "$done of $total done" else null).joinToString(", ")
    box.asButton(desc)
    box.onTap { openNote(n) }
    box.setOnLongClickListener { it.buzz(HapticFeedbackConstants.LONG_PRESS); noteActions(n); true }
    return box
}

/** The storage meter: a SMILE-O-METER whose little face gets worried as the card fills. */
class SmileMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f || h < 8f) return
        p.typeface = casual(true); p.textSize = h * 0.5f; p.color = INK
        val label = "SMILE-O-METER"
        val lw = p.measureText(label)
        canvas.drawText(label, 0f, h * 0.68f, p)
        val l = lw + 8 * d; val r = w - h * 0.6f - 2 * d; val t = h * 0.18f; val b = h * 0.82f
        if (r - l < 20f) return
        wobble(path, l, t, r, b, (b - t) / 2, 9, 0.6f * d, 10 * d)
        inked(canvas, p, path, WHITE, 1.6f * d)
        val f = frac.coerceIn(0f, 1f)
        canvas.save(); canvas.clipPath(path)
        p.color = when { f > 0.9f -> RED; f > 0.75f -> argb(0xFFF08A24); else -> YELLOW }
        canvas.drawRect(l, t, l + (r - l) * f, b, p)
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = INK; canvas.drawPath(path, p); p.style = Paint.Style.FILL
        val mood = when { f > 0.9f -> -1f; f > 0.75f -> -0.2f; else -> 1f }
        drawFace(canvas, p, path, w - h * 0.45f, h / 2, h * 0.38f, YELLOW, mood, d * 0.6f, 0f, 3)
    }
}

/** The round one jogs past, waving. Tap and he hops for joy. */
class RollingSmile(ctx: Context) : Cruiser(ctx, "The round one jogging by. Tap him and he hops for joy.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val hop = if (r >= 0f) sin(r * PI.toFloat()) * 20 * d else abs(sin(t * 7f)) * 3 * d
        drawRoundGuy(canvas, p, path, x, y + 2 * d, 13 * d, if (r >= 0f) 1f else 0.7f, t, false, d, hop, if (r >= 0f) 1f else 0.5f + sin(t * 6f) * 0.5f)
    }
}

/** Every so often something hyperreal drifts across the sky (an apple, a chrome ball, an eyeball, a coin) for no reason. */
class HyperReal(ctx: Context) : Ticking(ctx, 40L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }

    override fun onDraw(canvas: Canvas) {
        if (calm) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val period = 15f
        val k = (t / period).toInt()
        val f = (t % period) / period
        val rnd = java.util.Random(k * 977L + 13L)
        val y = h * (0.2f + rnd.nextFloat() * 0.55f)
        val ltr = rnd.nextBoolean()
        val size = (26 + rnd.nextFloat() * 16) * d
        val x = if (ltr) -size * 2 + (w + size * 4) * f else w + size * 2 - (w + size * 4) * f
        val yy = y + sin(t * 0.9f) * 8 * d
        val sx = x + size * 0.2f; val sy = yy + size * 1.5f
        p.shader = RadialGradient(sx, sy, size, intArrayOf(al(0xFF000000, 0.18f), al(0xFF000000, 0f)), null, Shader.TileMode.CLAMP)
        canvas.save(); canvas.scale(1f, 0.28f, sx, sy); canvas.drawCircle(sx, sy, size, p); canvas.restore()
        p.shader = null
        canvas.save(); canvas.translate(x, yy)
        when (k % 4) {
            0 -> { canvas.rotate(sin(t * 0.7f) * 12f); apple(canvas, size) }
            1 -> orb(canvas, size)
            2 -> eye(canvas, size, (w / 2 - x) / w, (h / 2 - yy) / h)
            else -> { canvas.rotate(t * 20f * (if (ltr) 1 else -1)); coin(canvas, size) }
        }
        canvas.restore()
    }

    private fun apple(c: Canvas, r: Float) {
        p.shader = RadialGradient(-r * 0.35f, -r * 0.35f, r * 1.5f, intArrayOf(argb(0xFFFF8A7A), argb(0xFFD8232A), argb(0xFF5E0A10)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(-r * 0.3f, 0f, r * 0.8f, p); c.drawCircle(r * 0.3f, 0f, r * 0.8f, p)
        p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.1f; p.strokeCap = Paint.Cap.ROUND; p.color = argb(0xFF5A3A1E)
        c.drawLine(0f, -r * 0.62f, r * 0.08f, -r * 1.02f, p); p.style = Paint.Style.FILL
        p.shader = LinearGradient(r * 0.1f, -r * 1.0f, r * 0.6f, -r * 0.7f, argb(0xFF8ADB6A), argb(0xFF2E7A2A), Shader.TileMode.CLAMP)
        c.save(); c.rotate(-25f, r * 0.35f, -r * 0.85f); c.drawOval(r * 0.08f, -r * 0.98f, r * 0.62f, -r * 0.72f, p); c.restore()
        p.shader = null
        p.color = al(WHITE, 0.75f)
        c.save(); c.rotate(-30f, -r * 0.4f, -r * 0.35f); c.drawOval(-r * 0.62f, -r * 0.45f, -r * 0.2f, -r * 0.25f, p); c.restore()
        c.drawCircle(-r * 0.12f, -r * 0.5f, r * 0.05f, p)
    }

    private fun orb(c: Canvas, r: Float) {
        p.shader = RadialGradient(-r * 0.3f, -r * 0.35f, r * 1.3f, intArrayOf(WHITE, argb(0xFFB8C0CC), argb(0xFF3C424C), argb(0xFF8A929E)), floatArrayOf(0f, 0.35f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, r * 0.85f, p)
        p.shader = LinearGradient(0f, -r * 0.85f, 0f, 0f, al(0xFF9CC8F0, 0.55f), al(0xFF9CC8F0, 0f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, r * 0.85f, p)
        p.shader = null
        p.color = al(0xFF20242A, 0.6f); c.drawRect(-r * 0.83f, r * 0.05f, r * 0.83f, r * 0.11f, p)
        p.color = al(WHITE, 0.95f); c.drawCircle(-r * 0.32f, -r * 0.38f, r * 0.1f, p)
    }

    private fun eye(c: Canvas, r: Float, lx: Float, ly: Float) {
        p.shader = RadialGradient(-r * 0.2f, -r * 0.25f, r * 1.1f, intArrayOf(WHITE, argb(0xFFF1E6DA), argb(0xFFC9AE9E)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, r * 0.85f, p); p.shader = null
        val rnd = java.util.Random(31)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.025f; p.color = al(0xFFC0303A, 0.35f)
        repeat(6) {
            val a = rnd.nextFloat() * 2 * PI.toFloat()
            path.reset(); path.moveTo(cos(a) * r * 0.84f, sin(a) * r * 0.84f)
            path.quadTo(cos(a + 0.2f) * r * 0.6f, sin(a + 0.2f) * r * 0.6f, cos(a - 0.1f) * r * 0.48f, sin(a - 0.1f) * r * 0.48f)
            c.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
        val ix = (lx * 2f).coerceIn(-1f, 1f) * r * 0.26f; val iy = (ly * 2f).coerceIn(-1f, 1f) * r * 0.26f
        p.shader = RadialGradient(ix, iy, r * 0.42f, intArrayOf(argb(0xFFD9B45A), argb(0xFF5A8A4A), argb(0xFF1F3A26)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(ix, iy, r * 0.42f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.02f; p.color = al(0xFF10200F, 0.3f)
        for (k in 0 until 26) { val a = k * 2 * PI.toFloat() / 26; c.drawLine(ix + cos(a) * r * 0.18f, iy + sin(a) * r * 0.18f, ix + cos(a) * r * 0.41f, iy + sin(a) * r * 0.41f, p) }
        p.style = Paint.Style.FILL
        p.color = argb(0xFF050505); c.drawCircle(ix, iy, r * 0.17f, p)
        p.color = al(WHITE, 0.92f); c.drawOval(ix - r * 0.28f, iy - r * 0.3f, ix - r * 0.1f, iy - r * 0.16f, p)
    }

    private fun coin(c: Canvas, r: Float) {
        p.shader = RadialGradient(-r * 0.3f, -r * 0.3f, r * 1.3f, intArrayOf(argb(0xFFFFF4B0), argb(0xFFE8B830), argb(0xFF8A6410)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(0f, 0f, r * 0.85f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f; p.color = al(0xFFA87C18, 0.9f); c.drawCircle(0f, 0f, r * 0.72f, p)
        p.strokeWidth = r * 0.07f; p.color = al(0xFF7A5A10, 0.7f); p.strokeCap = Paint.Cap.ROUND
        c.drawArc(-r * 0.38f, -r * 0.3f, r * 0.38f, r * 0.4f, 20f, 140f, false, p)
        c.drawPoint(-r * 0.2f, -r * 0.15f, p); c.drawPoint(r * 0.2f, -r * 0.15f, p)
        p.style = Paint.Style.FILL
        p.color = al(WHITE, 0.6f)
        c.save(); c.rotate(-35f); c.drawOval(-r * 0.6f, -r * 0.62f, -r * 0.1f, -r * 0.48f, p); c.restore()
    }
}

// =================================================================== the game: Smile Rush

/** Sounds for the game, made in code. */
private object Cheer {
    private const val SR = Synth.RATE
    private val boings = HashMap<Int, FloatArray>()
    fun boing(k: Int): FloatArray = boings.getOrPut(k.coerceIn(0, 12)) {
        val n = (SR * 0.22f).toInt(); val b = FloatArray(n); var ph = 0.0
        val f0 = 260.0 * Math.pow(2.0, k.coerceIn(0, 12) / 12.0)
        for (i in 0 until n) {
            val tt = i.toDouble() / SR
            val f = f0 * (1 + 1.4 * (1 - Math.exp(-tt * 18))) * (1 + 0.03 * Math.sin(tt * 60))
            ph += 2 * Math.PI * f / SR
            b[i] = (Math.sin(ph) * Math.exp(-tt * 9) * 0.5 * minOf(1.0, tt * 400)).toFloat()
        }
        b
    }
    /** A sad little trombone: three notes down, the last one wobbling. */
    val womp: FloatArray by lazy {
        val notes = doubleArrayOf(392.0, 370.0, 349.2); val lens = doubleArrayOf(0.26, 0.26, 0.7)
        val total = (lens.sum() * SR).toInt(); val b = FloatArray(total); var i = 0; var ph = 0.0; var lp = 0.0
        for ((k, f0) in notes.withIndex()) {
            val n = (lens[k] * SR).toInt()
            for (j in 0 until n) {
                if (i >= total) break
                val tt = j.toDouble() / SR
                val f = f0 * (if (k == 2) (1 + 0.025 * Math.sin(tt * 2 * Math.PI * 6)) else 1.0) * (if (k == 2) (1 - 0.05 * tt) else 1.0)
                ph += f / SR
                val saw = 2 * (ph - Math.floor(ph)) - 1
                lp += (saw - lp) * 0.18
                val env = minOf(1.0, tt * 60) * minOf(1.0, (lens[k] - tt) * 12)
                b[i] = (lp * env * 0.42).toFloat(); i++
            }
        }
        b
    }
    val whoosh: FloatArray by lazy {
        val n = (SR * 0.5f).toInt(); val b = FloatArray(n); val rnd = java.util.Random(3); var lp = 0f
        for (i in 0 until n) { val f = i / n.toFloat(); val k = 0.02f + 0.3f * sin(f * PI.toFloat()); lp += ((rnd.nextFloat() * 2 - 1) - lp) * k; b[i] = lp * sin(f * PI.toFloat()) * 0.7f }
        b
    }
}

/**
 * Smile Rush: nine windows in a brick building. Sad people pop up; tap them before they give up.
 * Rain-cloud people need three taps, gold ones are a bonus, and anyone who says they're good
 * should be left alone. Hats and dogs fall from the sky; the boss (a cardboard cutout) wheels past
 * once a wave and doubles everything while he's watching; every other wave something goes weird.
 */
class SmileRush(ctx: Context) : SoundView(ctx, 16L) {
    var onStart: (() -> Unit)? = null
    var onSmile: ((Int) -> Unit)? = null
    var onCombo: ((Int) -> Unit)? = null
    var onBoundary: ((Int) -> Unit)? = null
    var onBoss: (() -> Unit)? = null
    var onHat: (() -> Unit)? = null
    var onOver: ((Int) -> Unit)? = null
    var best = 0
    var musicOn = true
        set(v) { field = v; syncMusic() }

    private class Guest(val slot: Int, val kind: Int, val life0: Float, val face: Int) {
        var age = 0f; var life = life0; var taps = 0; var state = 0; var stateT = 0f; var hat = false
    }
    private class Item(val x: Float, var y: Float, val kind: Int) { var gone = false }
    private class Pop(val text: String, val x: Float, val y: Float, val color: Int, val big: Boolean) { var age = 0f }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val guests = ArrayList<Guest>()
    private val items = ArrayList<Item>()
    private val pops = ArrayList<Pop>()
    private val rnd = java.util.Random()
    private var phase = 0
    private var phaseT = 0f
    private var wave = 1
    private var hearts = 3
    private var score = 0
    private var smiles = 0
    private var escaped = 0
    private var respected = 0
    private var combo = 0
    private var bestCombo = 0
    private var lastCheer = -9f
    private var spawnLeft = 0
    private var spawnT = 0f
    private var gap = 1.2f
    private var patience = 4.5f
    private var mod = 0
    private var bossX = -1f
    private var bossAt = 0
    private var bossDone = false
    private var freezeT = 0f
    private var dogX = -1f
    private var bumper = ""
    private var shake = 0f
    private var overLine = ""
    private val slotR = Array(9) { RectF() }
    private var bg: Bitmap? = null
    private val card by lazy { Scribble(resources.displayMetrics.density, WHITE, 18f, true) }
    private val ding by lazy { Sounds.bell(Sounds.midi(88), 0.8f) }

    // ---- the music: cheerful stock "corporate ukulele", I–V–vi–IV forever
    private val chords = arrayOf(intArrayOf(60, 64, 67), intArrayOf(55, 59, 62), intArrayOf(57, 60, 64), intArrayOf(53, 57, 60))
    private val tune = intArrayOf(76, 0, 79, 76, 0, 74, 72, 0, 74, 0, 76, 74, 0, 71, 67, 0, 72, 0, 76, 72, 0, 74, 76, 0, 77, 0, 76, 74, 0, 72, 74, 0)
    private val sounds = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
    private var seqSmp = 0L
    private var seqStep = 0
    private var seqNext = 0L
    private fun pluck(n: Int) = sounds.getOrPut(n) { Sounds.keys(Sounds.midi(n), 0.35f) }
    private fun low(n: Int) = sounds.getOrPut(1000 + n) { Sounds.bass(Sounds.midi(n), 0.3f) }
    private fun glock(n: Int) = sounds.getOrPut(2000 + n) { Sounds.bell(Sounds.midi(n), 0.45f) }
    private fun beat(s: Int) {
        val bar = (s / 8) % 4; val b = s % 8
        val ch = chords[bar]
        if (b == 0 || b == 2 || b == 3 || b == 5 || b == 6) for ((k, n) in ch.withIndex()) synth.play(pluck(n), (if (b == 0) 0.15f else 0.1f) - k * 0.01f)
        if (b == 0) synth.play(low(ch[0] - 24), 0.5f)
        if (b == 4) synth.play(low(ch[0] - 17), 0.4f)
        if (b == 2 || b == 6) synth.play(Sounds.hat, 0.22f)
        val note = tune[s % tune.size]
        if (note > 0) synth.play(glock(note), 0.12f)
    }
    private val music: (FloatArray) -> Unit = { buf ->
        val stepLen = (60.0 / 132 / 2 * Synth.RATE).toLong()
        for (i in buf.indices) {
            if (seqSmp >= seqNext) { beat(seqStep); seqStep++; seqNext += stepLen }
            seqSmp++
        }
    }
    private fun warm() { for (c in chords) for (n in c) { pluck(n); low(n - 24); low(n - 17) }; for (n in tune) if (n > 0) glock(n) }
    private fun syncMusic() { synth.gen = if (musicOn && phase == 1) music else null }
    override fun resumed() { syncMusic() }

    init {
        isClickable = true
        contentDescription = "Smile Rush. Tap the sad customers in the windows to cheer them up. Leave alone anyone who says they're good."
    }

    fun start() {
        warm()
        guests.clear(); items.clear(); pops.clear()
        hearts = 3; score = 0; smiles = 0; escaped = 0; respected = 0; combo = 0; bestCombo = 0; lastCheer = -9f
        wave = 1; mod = 0; freezeT = 0f; dogX = -1f; phase = 1; phaseT = 0f
        setupWave(); onStart?.invoke(); syncMusic()
    }

    private fun setupWave() {
        spawnLeft = 6 + wave * 3
        gap = maxOf(0.42f, 1.25f - wave * 0.09f)
        patience = maxOf(2.1f, 4.8f - wave * 0.32f)
        bossAt = 2 + rnd.nextInt(maxOf(1, spawnLeft - 3))
        bossDone = wave < 3; bossX = -1f; spawnT = 0.6f
    }

    override fun performClick(): Boolean { super.performClick(); if (phase != 1) start(); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                when (phase) {
                    0 -> start()
                    2 -> phaseT = 99f
                    3 -> if (phaseT > 0.8f) start()
                    else -> hit(e.x, e.y)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    private fun hit(x0: Float, y0: Float) {
        var x = x0; var y = y0
        if (mod == 1) {
            val a = Math.toRadians(-TILT.toDouble()); val cx = width / 2f; val cy = height / 2f; val dx = x - cx; val dy = y - cy
            x = (cx + dx * cos(a) - dy * sin(a)).toFloat(); y = (cy + dx * sin(a) + dy * cos(a)).toFloat()
        }
        val d = resources.displayMetrics.density
        for (q in items) { if (!q.gone && hypot(x - q.x * width, y - q.y * height) < 32 * d) { q.gone = true; useItem(q); return } }
        for (g in guests) { if (g.state == 0 && slotR[g.slot].contains(x, y)) { tapGuest(g); return } }
    }

    private fun tapGuest(g: Guest) {
        when (g.kind) {
            K_GOOD -> { g.state = 2; g.stateT = 0f; combo = 0; loseHeart("wow. ok.", g) }
            K_CLOUD -> {
                g.taps++
                if (g.taps >= 3) cheer(g, 30)
                else { pop("${3 - g.taps} more", slotR[g.slot].centerX(), slotR[g.slot].top, INK, false); synth.play(Sounds.pop, 0.5f); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            }
            K_GOLD -> cheer(g, 50)
            else -> cheer(g, 10)
        }
    }

    private fun cheer(g: Guest, base: Int) {
        g.state = 1; g.stateT = 0f
        combo = if (t - lastCheer < 1.3f) combo + 1 else 1
        lastCheer = t
        if (combo > bestCombo) bestCombo = combo
        val boss = bossX > -0.15f && bossX < 1.1f
        val pts = base * (1 + combo / 4) * (if (boss) 2 else 1) * (if (mod == 2) 2 else 1)
        score += pts; smiles++
        val r = slotR[g.slot]
        pop("+$pts", r.centerX(), r.top, if (boss) RED else GREEN_INK, combo >= 4)
        if (combo == 3 || combo == 5 || combo % 10 == 0) pop("x$combo combo!", width / 2f, height * 0.22f, RED, true)
        synth.play(Cheer.boing(minOf(combo, 12)), 0.7f)
        if (g.kind == K_GOLD) synth.play(ding, 0.5f)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onSmile?.invoke(smiles)
        if (combo >= 10) onCombo?.invoke(combo)
        if (boss) onBoss?.invoke()
    }

    private fun loseHeart(text: String, g: Guest?) {
        hearts--; shake = 0.4f
        val r = if (g != null) slotR[g.slot] else null
        pop(text, r?.centerX() ?: (width / 2f), r?.top ?: (height * 0.4f), RED, true)
        synth.play(Cheer.womp, 0.6f)
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        if (hearts <= 0) over()
    }

    private fun over() {
        phase = 3; phaseT = 0f
        if (score > best) best = score
        overLine = SmileCo.OVER.random()
        syncMusic(); onOver?.invoke(score)
    }

    private fun useItem(q: Item) {
        if (q.kind == 0) {
            var n = 0
            for (g in guests) if (g.state == 0 && (g.kind == K_SAD || g.kind == K_CLOUD)) { g.hat = true; cheer(g, 15); n++ }
            pop(if (n > 0) "little hats for everyone" else "a little hat. for you.", width / 2f, height * 0.36f, INK, true)
            onHat?.invoke()
        } else {
            freezeT = 5f; dogX = -0.2f
            pop("there's no arguing with a dog", width / 2f, height * 0.36f, INK, true)
            synth.play(ding, 0.4f)
        }
    }

    private fun pop(text: String, x: Float, y: Float, color: Int, big: Boolean) { pops.add(Pop(text, x, y, color, big)) }

    private fun spawn() {
        val busy = HashSet<Int>()
        for (g in guests) if (g.state == 0 || g.stateT < 0.5f) busy.add(g.slot)
        val free = (0 until 9).filter { it !in busy }
        if (free.isEmpty()) { spawnT = 0.3f; return }
        spawnLeft--
        val slot = free[rnd.nextInt(free.size)]
        val roll = rnd.nextFloat()
        val kind = when {
            wave >= 2 && roll < 0.16f -> K_GOOD
            wave >= 2 && roll < 0.32f -> K_CLOUD
            roll >= 0.32f && roll < 0.4f -> K_GOLD
            else -> K_SAD
        }
        var life = when (kind) { K_GOOD -> 2.4f; K_GOLD -> 1.7f; K_CLOUD -> patience * 1.5f; else -> patience }
        if (mod == 4 && (kind == K_SAD || kind == K_CLOUD)) life *= 0.85f
        guests.add(Guest(slot, kind, life, if (kind == K_GOLD) YELLOW else FACES[rnd.nextInt(FACES.size)]))
        if (rnd.nextFloat() < 0.09f) items.add(Item(0.12f + rnd.nextFloat() * 0.76f, -0.05f, if (rnd.nextFloat() < 0.6f) 0 else 1))
    }

    override fun tick(s: Float) {
        phaseT += s
        if (shake > 0f) shake -= s
        val pi = pops.iterator(); while (pi.hasNext()) { val q = pi.next(); q.age += s; if (q.age > 1.1f) pi.remove() }
        when (phase) {
            1 -> play(s)
            2 -> if (phaseT > 2.8f) { phase = 1; phaseT = 0f; setupWave(); syncMusic() }
        }
        invalidate()
    }

    private fun play(s0: Float) {
        val s = s0 * (if (mod == 3) 1.5f else 1f)
        if (freezeT > 0f) freezeT -= s0
        if (dogX > -0.5f) { dogX += s0 * 0.45f; if (dogX > 1.3f) dogX = -1f }
        spawnT -= s
        if (spawnT <= 0f && spawnLeft > 0) { spawn(); spawnT = gap * (0.7f + rnd.nextFloat() * 0.6f) }
        if (!bossDone && bossX < -0.5f && spawnLeft <= bossAt) bossX = 1.2f
        if (bossX > -0.5f) { bossX -= s0 * 0.22f; if (bossX < -0.3f) { bossX = -1f; bossDone = true } }
        val gi = guests.iterator()
        while (gi.hasNext()) {
            val g = gi.next()
            g.age += s
            if (g.state == 0) {
                when (g.kind) {
                    K_GOOD -> if (g.age > g.life0) {
                        g.state = 3; g.stateT = 0f; respected++; score += 5
                        pop("boundaries respected", slotR[g.slot].centerX(), slotR[g.slot].top, GREEN_INK, false)
                        onBoundary?.invoke(respected)
                    }
                    K_GOLD -> if (g.age > g.life0) { g.state = 3; g.stateT = 0f }
                    else -> if (freezeT <= 0f) {
                        g.life -= s
                        if (g.life <= 0f) {
                            g.state = 2; g.stateT = 0f; escaped++; combo = 0
                            loseHeart("a frown escaped", g)
                            if (phase != 1) return
                        }
                    }
                }
            } else { g.stateT += s0; if (g.stateT > 0.7f) gi.remove() }
        }
        val ii = items.iterator(); while (ii.hasNext()) { val q = ii.next(); q.y += s * 0.16f; if (q.gone || q.y > 1.1f) ii.remove() }
        if (spawnLeft == 0 && guests.none { g -> g.state == 0 }) {
            val done = wave
            wave++
            mod = if (wave >= 3 && wave % 2 == 1) 1 + rnd.nextInt(4) else 0
            bumper = SmileCo.waveLine(done) + (if (mod != 0) "\n\n" + SmileCo.modLine(mod) else "")
            phase = 2; phaseT = 0f
            syncMusic(); synth.play(Cheer.whoosh, 0.5f)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        bg = null
        val d = resources.displayMetrics.density
        val l = w * 0.1f; val r = w * 0.9f; val top = h * 0.17f; val bot = h * 0.8f
        val cw = (r - l) / 3f; val ch = (bot - top) / 3f
        for (i in 0 until 9) {
            val cx = l + (i % 3) * cw; val cy = top + (i / 3) * ch
            slotR[i].set(cx + 7 * d, cy + 9 * d, cx + cw - 7 * d, cy + ch - 9 * d)
        }
    }

    /** The real-looking part: sky, a brick building with deep window recesses, a sidewalk. */
    private fun scene(w: Int, h: Int, d: Float): Bitmap {
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat()
        q.shader = LinearGradient(0f, 0f, 0f, hf * 0.5f, argb(0xFF8EC1EE), argb(0xFFDDEBF2), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf, q)
        softClouds(c, q, wf, hf, d * 0.8f, 21L, 4, 0.02f, 0.2f)
        val bl = wf * 0.05f; val br = wf * 0.95f; val bt = hf * 0.12f; val bb = hf * 0.88f
        q.shader = LinearGradient(bl, 0f, br, 0f, intArrayOf(argb(0xFFB25E3E), argb(0xFFCB7650), argb(0xFF9E4F34)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(bl, bt, br, bb, q); q.shader = null
        q.color = al(0xFF5A2A18, 0.18f); q.strokeWidth = 1f
        var yy = bt; var row = 0
        while (yy < bb) {
            c.drawLine(bl, yy, br, yy, q)
            var xx = bl + (if (row % 2 == 0) 0f else 9 * d)
            while (xx < br) { c.drawLine(xx, yy, xx, yy + 6 * d, q); xx += 18 * d }
            yy += 6 * d; row++
        }
        q.shader = LinearGradient(0f, bt - 10 * d, 0f, bt + 6 * d, argb(0xFFE8DCC8), argb(0xFFB9AC96), Shader.TileMode.CLAMP)
        c.drawRect(bl - 6 * d, bt - 10 * d, br + 6 * d, bt + 6 * d, q)
        for (r in slotR) {
            q.shader = LinearGradient(r.left, r.top, r.left, r.bottom, argb(0xFF2A2230), argb(0xFF4A3A44), Shader.TileMode.CLAMP)
            c.drawRect(r.left - 3 * d, r.top - 3 * d, r.right + 3 * d, r.bottom + 3 * d, q)
            q.shader = LinearGradient(r.left, r.bottom + 3 * d, r.left, r.bottom + 12 * d, al(0xFF000000, 0.35f), al(0xFF000000, 0f), Shader.TileMode.CLAMP)
            c.drawRect(r.left - 3 * d, r.bottom + 3 * d, r.right + 3 * d, r.bottom + 12 * d, q)
        }
        q.shader = RadialGradient(wf / 2, hf * 0.45f, maxOf(wf, hf) * 0.8f, intArrayOf(0, 0, al(0xFF000000, 0.25f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(bl, bt, br, bb, q)
        q.shader = LinearGradient(0f, bb, 0f, hf, argb(0xFFCFCBC4), argb(0xFF9E9A92), Shader.TileMode.CLAMP)
        c.drawRect(0f, bb, wf, hf, q)
        q.shader = null; q.color = al(0xFF000000, 0.2f); c.drawRect(0f, bb, wf, bb + 3 * d, q)
        c.drawRect(0f, 0f, wf, hf, grainPaint(11L, 16))
        return bm
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f || h < 40f) return
        val b = bg ?: scene(width, height, d).also { bg = it }
        canvas.drawColor(argb(0xFF8EC1EE))
        canvas.save()
        if (shake > 0f) canvas.translate(sin(t * 90f) * 6 * d * shake, 0f)
        if (phase == 1 && mod == 1) canvas.rotate(TILT, w / 2, h / 2)
        canvas.drawBitmap(b, 0f, 0f, null)
        for (i in 0 until 9) {
            val r = slotR[i]
            if (guests.none { g -> g.slot == i }) {
                p.color = al(0xFFE8E4DA, 0.85f)
                var y = r.top + 4 * d
                while (y < r.bottom - 2 * d) { canvas.drawRect(r.left + 2 * d, y, r.right - 2 * d, y + 3 * d, p); y += 7 * d }
            }
        }
        for (g in guests) drawGuest(canvas, g, d)
        for (i in 0 until 9) {
            val r = slotR[i]
            p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, intArrayOf(al(WHITE, 0f), al(WHITE, 0.18f), al(WHITE, 0f)), floatArrayOf(0.2f, 0.45f, 0.7f), Shader.TileMode.CLAMP)
            canvas.drawRect(r, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = 4 * d; p.color = WHITE; canvas.drawRect(r, p)
            p.strokeWidth = 1.6f * d; p.color = INK; canvas.drawRect(r.left - 2 * d, r.top - 2 * d, r.right + 2 * d, r.bottom + 2 * d, p)
            p.style = Paint.Style.FILL
            path.reset(); path.addRect(r.left - 5 * d, r.bottom + 2 * d, r.right + 5 * d, r.bottom + 7 * d, Path.Direction.CW)
            inked(canvas, p, path, argb(0xFFEDE6D6), 1.4f * d)
        }
        for (g in guests) if (g.kind == K_GOOD && g.state == 0) speech(canvas, SmileCo.GOOD[g.slot % SmileCo.GOOD.size], slotR[g.slot].centerX(), slotR[g.slot].top - 4 * d, d)
        if (bossX > -0.5f) drawBoss(canvas, bossX * w, h * 0.985f, d)
        if (dogX > -0.5f) drawDog(canvas, dogX * w, h * 0.96f, d)
        for (q in items) if (!q.gone) drawItem(canvas, q.x * w, q.y * h, q.kind, d)
        if (phase == 1 && mod == 4) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(0xFFCFE0F0, 0.6f)
            val r2 = java.util.Random(7)
            repeat(70) { val x = r2.nextFloat() * w; val y = (r2.nextFloat() * h + t * 600 * d) % h; canvas.drawLine(x, y, x - 3 * d, y + 12 * d, p) }
            p.style = Paint.Style.FILL; p.color = al(0xFF2A3A5A, 0.12f); canvas.drawRect(0f, 0f, w, h, p)
        }
        canvas.restore()
        hud(canvas, w, d)
        for (q in pops) {
            val a = (1f - q.age / 1.1f).coerceIn(0f, 1f)
            tp.typeface = casual(true); tp.textSize = (if (q.big) 18f else 14f) * d; tp.textAlign = Paint.Align.CENTER
            val y = q.y - q.age * 40 * d
            tp.style = Paint.Style.STROKE; tp.strokeWidth = 4 * d; tp.color = al(WHITE, a); canvas.drawText(q.text, q.x, y, tp)
            tp.style = Paint.Style.FILL; tp.color = al(q.color, a); canvas.drawText(q.text, q.x, y, tp)
            tp.textAlign = Paint.Align.LEFT
        }
        when (phase) { 0 -> titleCard(canvas, w, h, d); 2 -> bumperCard(canvas, w, h, d); 3 -> overCard(canvas, w, h, d) }
    }

    private fun drawGuest(canvas: Canvas, g: Guest, d: Float) {
        val r = slotR[g.slot]
        canvas.save(); canvas.clipRect(r)
        val rise = (g.age / 0.18f).coerceIn(0f, 1f)
        val small = if (mod == 2) 0.65f else 1f
        val fr = minOf(r.width(), r.height()) * 0.3f * small
        var cy = r.bottom - fr * 1.25f * rise + fr * 0.5f
        var cx = r.centerX()
        val stress = if (g.kind == K_SAD || g.kind == K_CLOUD) (1f - g.life / g.life0).coerceIn(0f, 1f) else 0f
        if (g.state == 0 && stress > 0.65f) cx += sin(t * 45f) * 2 * d * stress
        if (g.state == 2 || g.state == 3) cy += g.stateT / 0.7f * fr * 2.4f
        p.color = INK; canvas.drawRoundRect(cx - fr * 0.85f, cy + fr * 0.7f, cx + fr * 0.85f, cy + fr * 2.6f, fr * 0.4f, fr * 0.4f, p)
        p.color = if (g.kind == K_GOLD) argb(0xFFE8B830) else mixc(g.face, argb(0xFF6A7A9A), 0.35f)
        canvas.drawRoundRect(cx - fr * 0.85f + 1.6f * d, cy + fr * 0.7f + 1.6f * d, cx + fr * 0.85f - 1.6f * d, cy + fr * 2.6f, fr * 0.4f, fr * 0.4f, p)
        val fill = when {
            g.state == 2 -> argb(0xFFFF6A5A)
            g.state == 0 && stress > 0.5f -> mixc(g.face, argb(0xFFFF7A6A), (stress - 0.5f) * 2f)
            else -> g.face
        }
        val mood = when {
            g.state == 1 -> 1f
            g.state == 2 -> -1f
            g.kind == K_GOLD -> 0.9f
            g.kind == K_GOOD -> 0f
            else -> -0.3f - stress * 0.7f
        }
        drawFace(canvas, p, path, cx, cy, fr, fill, mood, d, t, g.slot * 3 + 20)
        if (g.kind == K_GOOD && g.state != 1) {
            // sunglasses: they're good
            p.color = INK
            canvas.drawRoundRect(cx - fr * 0.62f, cy - fr * 0.32f, cx - fr * 0.08f, cy + fr * 0.02f, fr * 0.1f, fr * 0.1f, p)
            canvas.drawRoundRect(cx + fr * 0.08f, cy - fr * 0.32f, cx + fr * 0.62f, cy + fr * 0.02f, fr * 0.1f, fr * 0.1f, p)
            canvas.drawRect(cx - fr * 0.1f, cy - fr * 0.24f, cx + fr * 0.1f, cy - fr * 0.18f, p)
        }
        if (g.kind == K_SAD && g.state == 0) {
            p.color = argb(0xFF6AB6F0); val ty = cy + fr * 0.1f + ((t * 1.2f) % 1f) * fr * 0.5f
            canvas.drawCircle(cx + fr * 0.36f, ty, fr * 0.09f, p)
        }
        if (g.state == 2) {
            p.color = al(WHITE, 0.7f)
            for (k in 0..2) canvas.drawCircle(cx + (k - 1) * fr * 0.5f, cy - fr * (1.2f + ((t * 2f + k * 0.3f) % 1f) * 0.6f), fr * 0.16f, p)
        }
        if (g.hat || (g.state == 1 && g.kind == K_GOLD)) hat(canvas, cx, cy - fr * 0.95f, fr * 0.55f, d)
        canvas.restore()
        if (g.kind == K_CLOUD && g.state == 0) {
            val cs = fr * (1f - g.taps * 0.25f)
            val ccy = cy - fr * 1.35f
            val puffs = listOf(Triple(-0.5f, 0.1f, 0.42f), Triple(0f, -0.15f, 0.55f), Triple(0.5f, 0.1f, 0.42f))
            p.color = INK
            for ((ox, oy, rr) in puffs) canvas.drawCircle(cx + ox * cs, ccy + oy * cs, rr * cs + 1.6f * d, p)
            p.color = argb(0xFF9AA4B4)
            for ((ox, oy, rr) in puffs) canvas.drawCircle(cx + ox * cs, ccy + oy * cs, rr * cs, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = argb(0xFF6AB6F0)
            for (k in 0..2) { val dx = cx + (k - 1) * cs * 0.4f; val dy = ccy + cs * 0.45f + ((t * 3f + k * 0.33f) % 1f) * cs * 0.6f; canvas.drawLine(dx, dy, dx - 1.5f * d, dy + 5 * d, p) }
            p.style = Paint.Style.FILL
        }
        if (g.state == 1) {
            val a = (1f - g.stateT / 0.7f).coerceIn(0f, 1f)
            for (k in 0..4) {
                val ang = k * 1.256f + g.stateT * 2f; val dist = fr * (1f + g.stateT * 2f)
                p.color = al(intArrayOf(RED, YELLOW, PINK, argb(0xFF3FB04A), argb(0xFF2E7BE0))[k], a)
                canvas.drawCircle(cx + cos(ang) * dist, cy - fr * 0.3f + sin(ang) * dist * 0.6f, 3 * d, p)
            }
        }
    }

    private fun hat(canvas: Canvas, cx: Float, by: Float, s: Float, d: Float) {
        path.reset(); path.addRect(cx - s * 0.55f, by - s * 0.9f, cx + s * 0.55f, by, Path.Direction.CW); inked(canvas, p, path, INK, 1.4f * d)
        path.reset(); path.addRoundRect(cx - s, by - s * 0.12f, cx + s, by + s * 0.12f, s * 0.1f, s * 0.1f, Path.Direction.CW); inked(canvas, p, path, INK, 1.4f * d)
        p.color = RED; canvas.drawRect(cx - s * 0.55f, by - s * 0.32f, cx + s * 0.55f, by - s * 0.16f, p)
    }

    private fun speech(canvas: Canvas, text: String, x: Float, bottom: Float, d: Float) {
        tp.typeface = casual(true); tp.textSize = 10 * d; tp.style = Paint.Style.FILL
        val w = tp.measureText(text) + 14 * d; val h = 18 * d
        val l = (x - w / 2).coerceIn(2 * d, maxOf(2 * d, width - w - 2 * d))
        path.reset(); path.addRoundRect(l, bottom - h, l + w, bottom, 8 * d, 8 * d, Path.Direction.CW)
        inked(canvas, p, path, WHITE, 1.4f * d)
        tp.color = INK; canvas.drawText(text, l + 7 * d, bottom - 5.5f * d, tp)
    }

    /** The boss: a life-size cardboard cutout of a man in a suit, wheeled past on a dolly. */
    private fun drawBoss(canvas: Canvas, x: Float, ground: Float, d: Float) {
        val s = 44 * d
        path.reset(); path.moveTo(x - s * 0.3f, ground); path.lineTo(x, ground - s * 1.4f); path.lineTo(x + s * 0.3f, ground); inked(canvas, p, path, argb(0xFFB88A55), 1.4f * d)
        path.reset(); path.addRoundRect(x - s * 0.45f, ground - s * 1.55f, x + s * 0.45f, ground - s * 0.25f, s * 0.12f, s * 0.12f, Path.Direction.CW)
        inked(canvas, p, path, argb(0xFF3A3F4A), 2f * d)
        path.reset(); path.moveTo(x - s * 0.14f, ground - s * 1.55f); path.lineTo(x, ground - s * 1.25f); path.lineTo(x + s * 0.14f, ground - s * 1.55f); path.close(); inked(canvas, p, path, WHITE, 1.2f * d)
        p.color = RED; canvas.drawRect(x - s * 0.04f, ground - s * 1.5f, x + s * 0.04f, ground - s * 1.2f, p)
        path.reset(); path.addOval(x - s * 0.28f, ground - s * 2.1f, x + s * 0.28f, ground - s * 1.5f, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF0CFA8), 2f * d)
        p.color = INK; canvas.drawCircle(x - s * 0.1f, ground - s * 1.86f, s * 0.035f, p); canvas.drawCircle(x + s * 0.1f, ground - s * 1.86f, s * 0.035f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; canvas.drawArc(x - s * 0.14f, ground - s * 1.86f, x + s * 0.14f, ground - s * 1.66f, 20f, 140f, false, p)
        p.strokeWidth = 2.4f * d; p.color = argb(0xFFB88A55); canvas.drawLine(x - s * 0.45f, ground - s * 0.25f, x + s * 0.45f, ground - s * 0.25f, p); p.style = Paint.Style.FILL
        if (((t * 3f).toInt() % 2) == 0) {
            tp.typeface = casual(true); tp.textSize = 15 * d; tp.textAlign = Paint.Align.CENTER
            tp.style = Paint.Style.STROKE; tp.strokeWidth = 4 * d; tp.color = WHITE; canvas.drawText("LOOK BUSY! (x2)", x, ground - s * 2.25f, tp)
            tp.style = Paint.Style.FILL; tp.color = RED; canvas.drawText("LOOK BUSY! (x2)", x, ground - s * 2.25f, tp)
            tp.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawDog(canvas: Canvas, x: Float, ground: Float, d: Float) {
        val s = 16 * d; val run = sin(t * 26f)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 3 * d; p.color = INK
        canvas.drawLine(x - s * 0.6f, ground - s * 0.5f, x - s * 0.8f + run * s * 0.3f, ground, p)
        canvas.drawLine(x + s * 0.6f, ground - s * 0.5f, x + s * 0.8f - run * s * 0.3f, ground, p)
        canvas.drawLine(x - s * 1.0f, ground - s * 1.0f, x - s * 1.5f, ground - s * 1.5f + run * s * 0.3f, p)
        p.style = Paint.Style.FILL
        path.reset(); path.addOval(x - s * 1.1f, ground - s * 1.4f, x + s * 1.0f, ground - s * 0.4f, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC0884A), 1.6f * d)
        path.reset(); path.addCircle(x + s * 1.1f, ground - s * 1.5f, s * 0.55f, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC0884A), 1.6f * d)
        p.color = argb(0xFF7A4A20); canvas.drawOval(x + s * 0.7f, ground - s * 2.0f, x + s * 1.05f, ground - s * 1.3f, p)
        p.color = INK; canvas.drawCircle(x + s * 1.25f, ground - s * 1.6f, s * 0.08f, p); canvas.drawCircle(x + s * 1.62f, ground - s * 1.45f, s * 0.12f, p)
        p.color = PINK; canvas.drawOval(x + s * 1.3f, ground - s * 1.25f, x + s * 1.5f, ground - s * 1.0f, p)
    }

    private fun drawItem(canvas: Canvas, x: Float, y: Float, kind: Int, d: Float) {
        val r = 20 * d
        p.color = al(YELLOW, 0.5f + 0.3f * sin(t * 8f)); canvas.drawCircle(x, y, r * 1.15f, p)
        path.reset(); path.addCircle(x, y, r, Path.Direction.CW); inked(canvas, p, path, WHITE, 1.8f * d)
        if (kind == 0) hat(canvas, x, y + r * 0.35f, r * 0.5f, d)
        else {
            path.reset(); path.addCircle(x, y, r * 0.45f, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC0884A), 1.4f * d)
            p.color = argb(0xFF7A4A20); canvas.drawOval(x - r * 0.55f, y - r * 0.5f, x - r * 0.25f, y + r * 0.1f, p); canvas.drawOval(x + r * 0.25f, y - r * 0.5f, x + r * 0.55f, y + r * 0.1f, p)
            p.color = INK; canvas.drawCircle(x - r * 0.15f, y - r * 0.08f, r * 0.06f, p); canvas.drawCircle(x + r * 0.15f, y - r * 0.08f, r * 0.06f, p); canvas.drawCircle(x, y + r * 0.12f, r * 0.09f, p)
        }
    }

    private fun hud(canvas: Canvas, w: Float, d: Float) {
        for (k in 0 until 3) drawFace(canvas, p, path, 18 * d + k * 26 * d, 20 * d, 10 * d, if (k < hearts) YELLOW else argb(0xFFB0B0B0), if (k < hearts) 1f else -1f, d * 0.7f, t, 90 + k)
        tp.typeface = casual(true); tp.textSize = 20 * d; tp.textAlign = Paint.Align.RIGHT
        tp.style = Paint.Style.STROKE; tp.strokeWidth = 4 * d; tp.color = WHITE; canvas.drawText("$score", w - 12 * d, 27 * d, tp)
        tp.style = Paint.Style.FILL; tp.color = INK; canvas.drawText("$score", w - 12 * d, 27 * d, tp)
        tp.textSize = 11 * d; tp.color = INK2
        canvas.drawText(if (phase == 1) "wave $wave" + (if (freezeT > 0f) " · dog time" else "") else "best $best", w - 12 * d, 42 * d, tp)
        tp.textAlign = Paint.Align.LEFT
        if (phase == 1 && combo >= 2) {
            tp.textSize = 12 * d; tp.color = RED; tp.textAlign = Paint.Align.CENTER
            canvas.drawText("combo x$combo", w / 2, 22 * d, tp); tp.textAlign = Paint.Align.LEFT
        }
    }

    private fun overlay(canvas: Canvas, w: Float, h: Float, d: Float, lines: List<Triple<String, Float, Int>>) {
        p.color = al(INK, 0.5f); canvas.drawRect(0f, 0f, w, h, p)
        val cw = w * 0.84f
        tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
        val heights = lines.map { (s, size, _) ->
            tp.textSize = size * d; tp.typeface = casual(size >= 18f)
            StaticLayout.Builder.obtain(s, 0, s.length, tp, (cw - 32 * d).toInt()).build().height.toFloat() + 8 * d
        }
        val total = heights.sum()
        val top = (h - total) / 2 - 18 * d
        card.setBounds(((w - cw) / 2).toInt(), top.toInt(), ((w + cw) / 2).toInt(), (top + total + 36 * d).toInt())
        card.draw(canvas)
        var y = top + 18 * d
        lines.forEachIndexed { i, (s, size, color) ->
            tp.textSize = size * d; tp.typeface = casual(size >= 18f); tp.color = color
            block(canvas, s, w / 2, y, cw - 32 * d, tp, true); y += heights[i]
        }
    }

    private fun titleCard(canvas: Canvas, w: Float, h: Float, d: Float) = overlay(canvas, w, h, d, listOf(
        Triple("SMILE RUSH", 30f, RED),
        Triple("tap the sad faces in the windows to cheer them up.", 14f, INK),
        Triple("rain-cloud people need three taps. gold ones are a bonus.", 14f, INK),
        Triple("if someone says they're good, believe them.", 14f, INK),
        Triple("three frowns get away and your shift is over.", 14f, INK2),
        Triple(if (best > 0) "best: $best · tap to clock in" else "tap anywhere to clock in", 16f, RED)))

    private fun overCard(canvas: Canvas, w: Float, h: Float, d: Float) = overlay(canvas, w, h, d, listOf(
        Triple("SHIFT OVER", 30f, RED),
        Triple("you made $smiles ${if (smiles == 1) "person" else "people"} smile.", 16f, INK),
        Triple(if (escaped == 0) "no frowns got away. incredible." else "$escaped ${if (escaped == 1) "frown" else "frowns"} got away.", 14f, INK),
        Triple("boundaries respected: $respected · best combo: x$bestCombo", 13f, INK2),
        Triple("score $score" + (if (score >= best && score > 0) " · new best!" else " · best $best"), 16f, RED),
        Triple("the cat: \"$overLine\"", 13f, INK2),
        Triple("tap to clock back in", 13f, INK2)))

    private fun bumperCard(canvas: Canvas, w: Float, h: Float, d: Float) {
        val a = minOf(1f, phaseT * 4f)
        p.color = al(0xFF050505, 0.97f * a); canvas.drawRect(0f, 0f, w, h, p)
        tp.typeface = Typeface.create("sans-serif", Typeface.NORMAL); tp.textSize = 15 * d; tp.color = al(WHITE, a); tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
        val sl = StaticLayout.Builder.obtain(bumper, 0, bumper.length, tp, (w - 48 * d).toInt()).setLineSpacing(0f, 1.15f).build()
        canvas.save(); canvas.translate(24 * d, h - sl.height - 30 * d); sl.draw(canvas); canvas.restore()
    }
}

internal fun MainActivity.smileRushScreen() {
    val lp = getSharedPreferences("looks", Context.MODE_PRIVATE)
    val game = SmileRush(this)
    game.best = lp.getInt("rush_best", 0)
    game.musicOn = lp.getBoolean("rush_music", true)
    game.onStart = { achieve("rush_first") }
    game.onSmile = { n -> Achievements.bump(this, "smiles_made"); if (n >= 50) achieve("rush_50") }
    game.onCombo = { achieve("combo_platter") }
    game.onBoundary = { n -> if (n >= 10) achieve("boundaries") }
    game.onBoss = { achieve("look_busy") }
    game.onHat = { achieve("hat_trick") }
    game.onOver = { score -> if (score > lp.getInt("rush_best", 0)) lp.edit().putInt("rush_best", score).apply() }
    content.addView(game, lin(-1, dp(500)).apply { setMargins(0, 0, 0, dp(10)) })
    val r = row()
    val music = Btn(this, if (game.musicOn) "Music: on" else "Music: off", Btn.QUIET)
    music.tap {
        game.musicOn = !game.musicOn
        lp.edit().putBoolean("rush_music", game.musicOn).apply()
        music.setLabel(if (game.musicOn) "Music: on" else "Music: off")
    }
    r.addView(music, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Clock in", Btn.PRIMARY).tap { game.start() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 10))
    content.addView(caption("hats and dogs fall from the sky sometimes. tap them. from wave 3 the boss wheels by once a wave; anything you fix while he's watching counts double."), lpm(0, 24))
}

// =================================================================== the waiting room

/** Please hold. Your call is important to us. */
class WaitRoom(ctx: Context) : SoundView(ctx, 40L) {
    var onHeld: ((Int) -> Unit)? = null
    var message = SmileCo.HOLD[0]
        private set
    private var held = 0f
    private var fired = 0
    private var msgT = 0f
    private var msgI = 0
    private var serving = 12
    private var servT = 0f
    private var wait = "4 minutes"
    private var waitT = 0f
    private var bg: Bitmap? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()

    // ---- the hold music: a lazy, slightly sad lounge loop (ii–V–I–VI)
    private val prog = arrayOf(intArrayOf(62, 65, 69, 72), intArrayOf(59, 62, 65, 67), intArrayOf(60, 64, 67, 71), intArrayOf(61, 64, 67, 69))
    private val roots = intArrayOf(38, 43, 36, 45)
    private val sounds = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
    private var seqSmp = 0L
    private var seqStep = 0
    private var seqNext = 0L
    private fun key(n: Int) = sounds.getOrPut(n) { Sounds.keys(Sounds.midi(n), 1.2f) }
    private fun low(n: Int) = sounds.getOrPut(1000 + n) { Sounds.bass(Sounds.midi(n), 0.5f) }
    private val lounge: (FloatArray) -> Unit = { buf ->
        val stepLen = (60.0 / 96 / 2 * Synth.RATE).toLong()
        for (i in buf.indices) {
            if (seqSmp >= seqNext) {
                val s = seqStep; val bar = (s / 8) % 4; val b = s % 8
                if (b == 0 || b == 3 || b == 6) for (n in prog[bar]) synth.play(key(n), if (b == 0) 0.11f else 0.07f)
                if (b == 0) synth.play(low(roots[bar]), 0.45f)
                if (b == 4) synth.play(low(roots[bar] + 7), 0.35f)
                synth.play(Sounds.hat, if (b % 2 == 0) 0.12f else 0.07f)
                if ((s / 8) % 2 == 1 && (b == 1 || b == 4)) synth.play(key(prog[bar][3] + 12 - (b / 4) * 3), 0.09f)
                seqStep++; seqNext += stepLen
            }
            seqSmp++
        }
    }
    private fun warm() { for ((i, c) in prog.withIndex()) { for (n in c) key(n); key(c[3] + 12); key(c[3] + 9); low(roots[i]); low(roots[i] + 7) } }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); warm(); synth.echo = 0.3f; synth.gen = lounge }
    override fun resumed() { synth.echo = 0.3f; synth.gen = lounge }

    init { contentDescription = "The waiting room. Please hold." }

    fun nextMessage() { msgI++; message = SmileCo.HOLD[msgI % SmileCo.HOLD.size]; msgT = 0f; announce() }
    fun say(text: String) { message = text; msgT = 0f; announce() }
    private fun announce() { contentDescription = "The waiting room. $message Estimated wait: $wait." }

    override fun tick(s: Float) {
        held += s; msgT += s; servT += s; waitT += s
        if (msgT > 11f) nextMessage()
        if (servT > 7f) { servT = 0f; serving += if (rnd.nextFloat() < 0.18f) -2 else 1; if (serving > 74) serving = 70 }
        if (waitT > 9f) { waitT = 0f; wait = SmileCo.WAITS[rnd.nextInt(SmileCo.WAITS.size)] }
        if (held >= 60f && fired < 1) { fired = 1; onHeld?.invoke(60) }
        if (held >= 120f && fired < 2) { fired = 2; onHeld?.invoke(120); say("we forgot why you called. have a nice day :)"); msgT = -20f }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    private fun room(w: Int, h: Int, d: Float): Bitmap {
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat()
        q.shader = LinearGradient(0f, 0f, 0f, hf * 0.72f, argb(0xFFC4D3CE), argb(0xFF9FB3AD), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf * 0.72f, q)
        q.shader = LinearGradient(0f, hf * 0.72f, 0f, hf, argb(0xFF7A6E62), argb(0xFF4E463E), Shader.TileMode.CLAMP); c.drawRect(0f, hf * 0.72f, wf, hf, q)
        q.shader = null; q.color = al(0xFF000000, 0.08f)
        val r = java.util.Random(2)
        repeat(400) { c.drawCircle(r.nextFloat() * wf, hf * 0.72f + r.nextFloat() * hf * 0.28f, 1.2f * d, q) }
        q.shader = RadialGradient(wf * 0.5f, 0f, wf * 0.6f, intArrayOf(al(0xFFFFFCE8, 0.6f), al(0xFFFFFCE8, 0f)), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf * 0.6f, q)
        q.shader = RadialGradient(wf / 2, hf * 0.45f, maxOf(wf, hf) * 0.8f, intArrayOf(0, 0, al(0xFF000000, 0.28f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q)
        q.shader = null
        c.drawRect(0f, 0f, wf, hf, grainPaint(17L, 20))
        return bm
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f || h < 40f) return
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        val b = bg ?: room(width, height, d).also { bg = it }
        canvas.drawBitmap(b, 0f, 0f, null)
        // NOW SERVING, high on the wall
        val sl = w * 0.06f; val st = h * 0.06f; val sr = w * 0.44f; val sb = h * 0.26f
        path.reset(); path.addRoundRect(sl, st, sr, sb, 6 * d, 6 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFF141210), 2f * d)
        tp.typeface = casual(true); tp.color = argb(0xFFFF6A5A); tp.textSize = 9 * d
        block(canvas, "NOW SERVING", (sl + sr) / 2, st + 5 * d, sr - sl, tp, true)
        p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.MONOSPACE; p.textSize = (sb - st) * 0.5f
        p.color = argb(0xFFFF3A2A); p.setShadowLayer(6 * d, 0f, 0f, argb(0xFFFF3A2A))
        canvas.drawText("%03d".format(serving), (sl + sr) / 2, sb - (sb - st) * 0.16f, p); p.clearShadowLayer(); p.textAlign = Paint.Align.LEFT
        path.reset(); path.addRect(sl + 8 * d, sb + 6 * d, sr - 8 * d, sb + 24 * d, Path.Direction.CW); inked(canvas, p, path, WHITE, 1.4f * d)
        tp.color = INK; tp.textSize = 9.5f * d
        block(canvas, "YOUR NUMBER: 077", (sl + sr) / 2, sb + 9 * d, sr - sl, tp, true)
        // the clock, which is not to be trusted
        val ccx = w * 0.72f; val ccy = h * 0.17f; val cr = h * 0.1f
        path.reset(); path.addCircle(ccx, ccy, cr, Path.Direction.CW); inked(canvas, p, path, WHITE, 2f * d)
        p.color = INK; for (k in 0 until 12) { val a = k * PI.toFloat() / 6; canvas.drawCircle(ccx + cos(a) * cr * 0.8f, ccy + sin(a) * cr * 0.8f, 1.2f * d, p) }
        val back = (t % 20f) > 17f
        val ma = (if (back) -t * 3f else t * 1.6f) - PI.toFloat() / 2; val ha = t * 0.13f - PI.toFloat() / 2
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = INK
        p.strokeWidth = 2.2f * d; canvas.drawLine(ccx, ccy, ccx + cos(ha) * cr * 0.5f, ccy + sin(ha) * cr * 0.5f, p)
        p.strokeWidth = 1.5f * d; canvas.drawLine(ccx, ccy, ccx + cos(ma) * cr * 0.75f, ccy + sin(ma) * cr * 0.75f, p)
        p.style = Paint.Style.FILL
        // the fish tank
        val tl = w * 0.62f; val tt = h * 0.38f; val tr = w * 0.95f; val tb = h * 0.6f
        p.shader = LinearGradient(0f, tt, 0f, tb, argb(0xFF8FD0E8), argb(0xFF3A8AAE), Shader.TileMode.CLAMP); canvas.drawRect(tl, tt, tr, tb, p); p.shader = null
        for (k in 0..2) {
            val fx = tl + ((t * (14 + k * 6) * d + k * 40 * d) % (tr - tl + 30 * d)) - 15 * d; val fy = tt + (tb - tt) * (0.3f + k * 0.22f) + sin(t * 2f + k) * 4 * d
            canvas.save(); canvas.clipRect(tl, tt, tr, tb)
            path.reset(); path.addOval(fx - 8 * d, fy - 4 * d, fx + 8 * d, fy + 4 * d, Path.Direction.CW)
            path.moveTo(fx - 7 * d, fy); path.lineTo(fx - 13 * d, fy - 5 * d); path.lineTo(fx - 13 * d, fy + 5 * d); path.close()
            inked(canvas, p, path, intArrayOf(argb(0xFFFF9A3A), YELLOW, PINK)[k], 1.2f * d)
            p.color = INK; canvas.drawCircle(fx + 4 * d, fy - 1 * d, 1 * d, p)
            canvas.restore()
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f * d; p.color = INK; canvas.drawRect(tl, tt, tr, tb, p); p.style = Paint.Style.FILL
        path.reset(); path.addRect(tl - 4 * d, tb, tr + 4 * d, h * 0.72f, Path.Direction.CW); inked(canvas, p, path, argb(0xFF8A6A4A), 1.8f * d)
        // the chairs, and the cat, also on hold, asleep
        val cy = h * 0.72f
        for (k in 0 until 4) {
            val cx = w * (0.1f + k * 0.13f)
            path.reset(); path.addRoundRect(cx - 18 * d, cy - 50 * d, cx + 18 * d, cy - 22 * d, 6 * d, 6 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF08A24), 1.8f * d)
            path.reset(); path.addRoundRect(cx - 20 * d, cy - 24 * d, cx + 20 * d, cy - 14 * d, 4 * d, 4 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF08A24), 1.8f * d)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2f * d; p.color = INK
            canvas.drawLine(cx - 15 * d, cy - 14 * d, cx - 17 * d, cy, p); canvas.drawLine(cx + 15 * d, cy - 14 * d, cx + 17 * d, cy, p); p.style = Paint.Style.FILL
        }
        drawDeskCat(canvas, p, path, w * 0.36f, cy - 44 * d, 11 * d, 0f, d, mug = false)
        tp.typeface = casual(true); tp.color = INK2
        for (k in 0..2) { val f = ((t * 0.5f + k / 3f) % 1f); tp.textSize = (9 + k * 2) * d; tp.alpha = ((1 - f) * 220).toInt()
            canvas.drawText("z", w * 0.4f + f * 18 * d, cy - 70 * d - f * 26 * d, tp) }
        tp.alpha = 255
        // the subtitles
        val bh = h * 0.2f
        p.color = al(0xFF050505, 0.85f); canvas.drawRect(0f, h - bh, w, h, p)
        tp.typeface = Typeface.create("sans-serif", Typeface.NORMAL); tp.color = WHITE; tp.textSize = 13.5f * d
        block(canvas, message, w / 2, h - bh + 10 * d, w - 30 * d, tp, true)
        tp.typeface = casual(false); tp.color = argb(0xFFBFC8C4); tp.textSize = 10.5f * d
        block(canvas, "estimated wait: $wait", w / 2, h - 18 * d, w - 30 * d, tp, true)
        canvas.restore()
    }
}

internal fun MainActivity.waitingRoom() {
    val room = WaitRoom(this)
    room.onHeld = { s -> if (s >= 60) achieve("on_hold") }
    content.addView(room, lin(-1, dp(400)).apply { setMargins(0, 0, 0, dp(10)) })
    val r = row()
    r.addView(Btn(this, "Press 1", Btn.QUIET).tap { room.nextMessage() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Skip line", Btn.QUIET).tap { room.say(SmileCo.SKIP.random()) }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Manager", Btn.QUIET).tap { room.say(SmileCo.MANAGER.random()) }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(caption("turn the volume up for the hold music. it's very good hold music."), lpm(0, 24))
}

// =================================================================== case files

/** A client with a problem, and the two of them watching. The client brightens as you help. */
class CaseStage(ctx: Context) : Ticking(ctx) {
    var target = 0f
    var face = FACES[0]
    private var mood = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var bg: Bitmap? = null
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { mood += (target - mood) * minOf(1f, s * 3f); invalidate() }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }
    private fun room(w: Int, h: Int): Bitmap {
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat()
        q.shader = LinearGradient(0f, 0f, 0f, hf, argb(0xFFEFE2C6), argb(0xFFCDB48A), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf, q)
        q.shader = RadialGradient(wf * 0.5f, hf * 0.35f, wf * 0.6f, intArrayOf(al(0xFFFFF6DA, 0.7f), al(0xFFFFF6DA, 0f)), null, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, hf, q)
        q.shader = RadialGradient(wf / 2f, hf * 0.45f, maxOf(wf, hf) * 0.8f, intArrayOf(0, 0, al(0xFF000000, 0.22f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, q); q.shader = null
        c.drawRect(0f, 0f, wf, hf, grainPaint(23L, 18))
        return bm
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f || h < 40f) return
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        canvas.drawBitmap(bg ?: room(width, height).also { bg = it }, 0f, 0f, null)
        path.reset(); path.addRect(0f, h * 0.8f, w, h, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC98D52), 2f * d)
        val cy = h * 0.46f + sin(t * 1.5f) * 4 * d
        if (mood > 0.6f) {
            p.color = al(YELLOW, (mood - 0.6f) * 2.2f)
            for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + t; canvas.drawCircle(w / 2 + cos(a) * h * 0.3f, cy + sin(a) * h * 0.24f, 3 * d, p) }
        }
        drawFace(canvas, p, path, w / 2, cy, h * 0.19f, face, -0.9f + mood * 1.9f, d, t, 60)
        drawRoundGuy(canvas, p, path, w * 0.14f, h * 0.62f, h * 0.1f, 0.6f + mood * 0.4f, t, false, d, 0f, mood)
        drawDeskCat(canvas, p, path, w * 0.87f, h * 0.55f, h * 0.075f, t, d)
        canvas.restore()
    }
}

object Cases {
    val PROBLEMS = listOf(
        "\"I haven't felt cool since 2016.\"",
        "\"My houseplant is ignoring me.\"",
        "\"I think my shadow is judging me.\"",
        "\"Nobody ever picks me first.\"",
        "\"I ran out of Tuesdays.\"",
        "\"My reflection waved first and now it's weird.\"",
        "\"I'm the second-best at everything.\"",
        "\"A pigeon looked at me funny.\"",
        "\"I forgot why I walked in here.\"",
        "\"I peaked in a dream I can't remember.\"",
        "\"I have a bad feeling about Thursday.\"",
        "\"Everyone's doing great and it's exhausting.\"",
        "\"I said 'you too' when the waiter said 'enjoy your meal'.\"",
        "\"My phone autocorrected my own name.\"",
        "\"I waved back at someone who was waving at somebody else.\"")
    val MOVES = listOf(
        "Give them a little hat" to "You produce a tiny hat. It fits perfectly. The mood shifts.",
        "Say something sincere" to "You mean every word. They tear up. It's gross. In a good way.",
        "Offer a snack" to "It's one (1) cracker. Somehow it is exactly enough.",
        "Scream with them" to "You both scream for a respectable while. Oddly cathartic.",
        "Show them a dog" to "You show them a dog. There is no counter-argument to a dog.",
        "Validate everything" to "\"You're right,\" you say, about all of it. They start to glow.",
        "Do a little dance" to "It is not a good dance. That is precisely why it works.",
        "Point at a bird" to "\"Look, a bird.\" There was no bird. They feel better regardless.",
        "Give an honest compliment" to "You compliment one specific thing. Direct hit. They beam.",
        "Just sit with them" to "You don't say anything. You just stay. Turns out that was the whole fix.",
        "Offer them your chair" to "They sit down. The world feels 8% more manageable.",
        "Call it in to the boss" to "The boss is a cardboard cutout. He says nothing. Somehow that helps.",
        "Hand them the cat" to "The cat allows it, briefly. A rare honour. They know it.")
    val CAT = listOf("Case closed. I guess.", "That worked? That worked.", "Add it to the pile.", "We are good at our jobs. Apparently.",
        "I didn't think that would work.", "Another satisfied customer. Hooray.", "Write that one down.", "Do NOT ask me how.")
}

internal fun MainActivity.caseFiles() {
    val stage = CaseStage(this)
    content.addView(stage, lin(-1, dp(230)).apply { setMargins(0, 0, 0, dp(10)) })
    val problem = tv("", 17f, INK, bold = true).apply { gravity = Gravity.CENTER }
    val result = tv("", 14f, INK2)
    val bubble = card()
    bubble.addView(problem, lpm(0, 0))
    bubble.addView(result, lpm(8, 0))
    content.addView(bubble, lpm(0, 12))
    val options = col()
    content.addView(options, lpm(0, 8))
    val made = caption("")
    content.addView(made, lpm(4, 24))
    fun count() { made.text = "cases closed: ${Achievements.count(this, "nice_said")}" }
    fun newCase() {
        stage.target = 0f; stage.face = FACES[java.util.Random().nextInt(FACES.size)]
        problem.text = Cases.PROBLEMS.random()
        result.text = "A client. Pick how you help."
        options.removeAllViews()
        Cases.MOVES.shuffled().take(3).forEach { (move, payoff) ->
            options.addView(Btn(this, move, Btn.QUIET).tap {
                stage.target = 1f
                result.text = payoff + "\n\nThe cat: \"" + Cases.CAT.random() + "\""
                options.removeAllViews()
                val n = Achievements.bump(this, "nice_said")
                achieve("nice_machine"); if (n >= 25) achieve("overflowing")
                count()
                options.addView(Btn(this, "Next client", Btn.PRIMARY).tap { newCase() }, lpm(0, 0))
            }, lpm(0, 8))
        }
    }
    newCase(); count()
}

// =================================================================== the office: one page, three rooms

object SmileCo {
    var section = 0

    fun servingFor(mine: Int) = maxOf(1, mine - 3 - mine / 9)

    val DEADPAN = listOf("Another one.", "We're so back.", "Hooray.", "I'm thrilled. Truly.", "Can't wait.", "Great. Love this.", "Yippee, I guess.",
        "Living the dream.", "This is fine.", "Wow. A person.")
    val PEEK = listOf("one day…", "he's not even trying", "i brought him a muffin", "i nominated myself again", "it's fine. it's fine.", "next month for sure")
    val GOOD = listOf("i'm good", "no thanks", "just browsing", "i'm fine. really.", "please don't.", "i'm actually ok")
    val BUMPERS = listOf(
        "hey. you opened the app. that counts as doing something today.",
        "this is your reminder to drink some water. we're not your mom. (she's in a different theme.)",
        "we interrupt this app to say: nice.",
        "if you're reading this, the cat has asked us to tell you he's on break.",
        "we tried to make an app about feelings. it became an app about notes. we're okay with it.",
        "you've been scrolling for a while. that's fine. we'll wait.",
        "fun fact: 100% of people who smile are smiling.",
        "stay tuned. or don't. it's a notes app.",
        "please do not tap the cat. he's working. (he isn't.)",
        "somewhere a guy just found a dollar in his old jacket. it's not you. but it could be.")
    val OVER = listOf("we've had worse days.", "that was a shift.", "i was rooting for you. quietly.", "the frowns will be back. they always come back.",
        "you did more than me. low bar.", "clock out. go home. drink water.")
    val HOLD = listOf(
        "please hold. your smile is important to us.",
        "all of our representatives are currently smiling at other customers.",
        "your smile will be attended to in the order it was received.",
        "did you know? the cat is not available.",
        "please continue to hold. or don't. we'll still be here.",
        "for a cheerful greeting, press 1. for the same greeting, press 1.",
        "this call may be recorded for quality and also because it's funny.",
        "thank you for your patience. it is, honestly, a lot.")
    val WAITS = listOf("4 minutes", "7 minutes", "11 minutes", "a while", "yes", "longer than you'd like", "4 minutes (again)", "one (1) eternity")
    val SKIP = listOf("lol. no.", "there is no line. there's only the hold.", "skipping is not a thing here. you can, however, hold.")
    val MANAGER = listOf("the manager is a cardboard cutout. he says hi.", "the manager is in a meeting with himself.", "the manager says \"neat.\"")

    fun waveLine(w: Int): String = when (w) {
        1 -> "wave 1 done. heads up: some people are just good. if they say they're good, leave them alone. and the ones under a rain cloud need three taps. emotionally."
        2 -> "nice. from here on the boss wheels by once a wave. anything you fix while he's watching counts double."
        else -> listOf("wave $w done. the cat noticed. he won't say anything.", "wave $w. you're doing great. we're contractually obliged to say that, but also it's true.",
            "wave $w. nobody's ever made it this far. (that's not true.)", "wave $w done. hydrate.").random()
    }

    fun modLine(m: Int): String = when (m) {
        1 -> "next: everything is a little bit sideways now. it's fine."
        2 -> "next: everyone got very small. points are doubled to compensate."
        3 -> "next: the lunch rush. everyone's in a hurry."
        else -> "next: it started raining. everyone's a little sadder."
    }
}

internal fun MainActivity.smileOffice() {
    val names = listOf("smile rush", "case files", "waiting room")
    content.addView(chipRow(names.mapIndexed { i, n -> chip(n, SmileCo.section == i) { SmileCo.section = i; render() } }), lpm(0, 12))
    when (SmileCo.section) { 1 -> caseFiles(); 2 -> waitingRoom(); else -> smileRushScreen() }
}

internal fun smilesLook() = Look(
    logo = R.drawable.ic_smilecat, pin = R.drawable.ic_smile_pin, saveAch = "smile_save",
    heroDp = 250, hero = { a -> OfficeHero(a).apply { onPoke = { a.achieve("poked") } } },
    meterDp = 24, meter = { x, f, _ -> SmileMeter(x, f) },
    backdrop = { HyperReal(it) },
    root = { PhotoSky(it.resources.displayMetrics.density) },
    head = casual(true), tag = casual(false), body = casual(false),
    strip = { a -> RollingSmile(a).apply { onTap = { a.achieve("smile_strip") } } },
    panel = { ctx, color, r -> scribbleFor(ctx, color, r) },
    pill = Pill("The office", R.drawable.ic_smile_pin) { SmileCo.section = 0; it.openLookPage() },
    page = Page("smile rush", "", dyn = {
        when (SmileCo.section) {
            1 -> "case files" to "someone's sad. it's your whole job. pick how you help."
            2 -> "waiting room" to "your call is important to us."
            else -> "smile rush" to "tap the sad ones. leave the good ones alone."
        }
    }) { it.smileOffice() },
    header = { a, t, right -> a.smileHeader(t, right) },
    tabBar = { a -> a.smileTabs() },
    home = { a -> a.smileLobby() },
    noteCard = { a, n -> a.clientFile(n) },
    hello = listOf("good morning! someone, somewhere, is sad. let's go.", "afternoon. the smile quota isn't going to meet itself.",
        "evening shift. one more client.", "it's late. the cat wants to go home. there's one more client."),
    say = mapOf("HOME_TITLE" to "Hold a card to the back of the phone :)", "SAVED" to "Saved. Another satisfied client.", "SAVED_SUB" to "Your notes are safe. The cat didn't even have to do anything.",
        "WRONG_PASSWORD" to "Wrong password. The round one still believes in you.", "WIPED" to "Card wiped. Clean slate. New you. Etc.", "PINNED" to "VIP clients",
        "EMPTY_TITLE" to "No client files yet. Suspicious. Nice, though.", "EMPTY_SUB" to "Tap + to open a file.", "SEARCH_NONE" to "No “%s”. Check the couch.",
        "SEARCH_HINT" to "Search the filing cabinet", "ACHIEVEMENT" to "Gold star! %s", "SETUP_TITLE" to "New client! Let's get you set up :)",
        "LOCKED_TITLE" to "We're closed. (We're never really closed.)", "SAVE_PREPARING" to "Consulting the boss…", "SAVE_WRITING" to "Filing it… hold still",
        "BACKED_UP" to "Backed up. Filed in triplicate.", "BURNED" to "Shredded. Save to clear it from the card.",
        "ROOM_TIGHT" to "The filing cabinet's nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Rewatch the orientation video :)",
        "WIDGET_AWAKE" to "Open for business", "WIDGET_SLEEPY" to "On a break (the cat's idea)", "WIDGET_HAPPY" to "Smile quota: met", "WIDGET_BORED" to "No clients. The cat is thrilled."),
    titles = mapOf("hello" to "Day One on the Job", "first_save" to "First Client", "saves_10" to "Employee of the Month (Not Really)", "saves_100" to "Smile Czar",
        "night_owl" to "The Late Shift", "early_bird" to "First One In", "streak_7" to "A Whole Week Without an Incident", "pet_1" to "The New Hire",
        "pet_25" to "Work Best Friend", "named" to "Name on the Door", "backup" to "Filed in Triplicate", "wiped" to "Clean Desk Policy", "full" to "Fully Booked",
        "burned" to "Shredded", "perfect" to "Five Stars", "themes" to "Tried Every Department", "who" to "Not Our Client", "adopt" to "Hired a Friend", "well_fed" to "Break Room Snacks")
)
