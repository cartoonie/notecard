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
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Issue One: a full takeover. With it on, the whole app becomes a superhero comic book —
 * newsprint pages, halftone dots, inked panel borders with dot shadows, comic lettering
 * (Bangers and Comic Neue, both SIL OFL, bundled), a cover masthead for a header, notes as comic
 * panels with speech balloons and stamps, a splash page, a newspaper, a dad who gives pep talks,
 * a costume lab, a letters page, and Sky Patrol, an arcade game.
 * All original: no characters, names, lines or logos from any show, and no gore — it's POW and KRAK.
 */

// =================================================================== colours, fonts and the costume

private fun argb(v: Long) = v.toInt()
private fun al(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
private fun al(c: Long, a: Float): Int = al(c.toInt(), a)
private fun mixc(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(s: Int) = (((a shr s) and 0xff) + ((((b shr s) and 0xff) - ((a shr s) and 0xff)) * k)).toInt() and 0xff
    return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

private val INK = argb(0xFF141414)
private val PAPER = argb(0xFFFFFAF0)
private val NEWS = argb(0xFFF4EBD3)
private val YELLOW = argb(0xFFFFD23F)
private val BLUE = argb(0xFF1D4BA3)
private val BLUE_LT = argb(0xFF3E6FCB)
private val RED = argb(0xFFD7263D)
private val RED_INK = argb(0xFFC0122C)
private val CYAN = argb(0xFF29A8E0)
private val MAGENTA = argb(0xFFE0408A)
private val GREEN = argb(0xFF3FBF5F)
private val GREEN_INK = argb(0xFF1B6E2A)
private val ORANGE = argb(0xFFFF8A1F)
private val WHITE = argb(0xFFFFFFFF)
private val FUR = argb(0xFF26262B)
private val SLAM = intArrayOf(YELLOW, RED, CYAN, MAGENTA, GREEN, WHITE, ORANGE)
private val SKINS = intArrayOf(argb(0xFFF1C9A5), argb(0xFFD9A07A), argb(0xFFA8714A), argb(0xFF7A4E2D), argb(0xFFFFDFC4))
private val SHIRTS = intArrayOf(argb(0xFFE84A5F), argb(0xFF3FA7D6), argb(0xFF59C36A), argb(0xFFF7B32B), argb(0xFF9B5DE5), argb(0xFFFF7F50))

/** The comic lettering, loaded once from the bundled fonts. Falls back to system faces. */
object Comic {
    var title: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        private set
    var body: Typeface = Typeface.DEFAULT
        private set
    var bold: Typeface = Typeface.DEFAULT_BOLD
        private set
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            title = ctx.resources.getFont(R.font.bangers)
            body = ctx.resources.getFont(R.font.comic_neue)
            bold = Typeface.create(body, Typeface.BOLD)
        } catch (e: Exception) { }
        Costume.load(ctx)
    }
}

/** Your hero's suit, emblem and codename, from the costume lab. Kept in the looks prefs (never on a card). */
object Costume {
    class Suit(val name: String, val body: Int, val limbs: Int, val cape: Int, val mask: Int, val emblem: Int)

    val SUITS = listOf(
        Suit("Classic", argb(0xFFFFD23F), argb(0xFF1D4BA3), argb(0xFF1D4BA3), argb(0xFF1D4BA3), argb(0xFF1D4BA3)),
        Suit("Crimson", argb(0xFFC8102E), argb(0xFF1E1E22), argb(0xFF1E1E22), argb(0xFF1E1E22), argb(0xFFFFD23F)),
        Suit("Emerald", argb(0xFF2E9E4F), argb(0xFFF2F2F2), argb(0xFFF2F2F2), argb(0xFF1B5E33), argb(0xFFFFFFFF)),
        Suit("Midnight", argb(0xFF2A3A66), argb(0xFF9AA6B8), argb(0xFF141C30), argb(0xFF9AA6B8), argb(0xFFFFD23F)),
        Suit("Solar", argb(0xFFFF8A1F), argb(0xFF5B2A86), argb(0xFF5B2A86), argb(0xFF5B2A86), argb(0xFFFFF0A0)),
        Suit("Retro", argb(0xFF2AB3A6), argb(0xFFFF6FA0), argb(0xFFFF6FA0), argb(0xFFFF6FA0), argb(0xFFFFFFFF)))
    val EMBLEMS = listOf("Star", "Bolt", "Ring", "Number one", "Diamond")
    private val FIRST = listOf("CAPTAIN", "KID", "THE MIGHTY", "DOCTOR", "THE AMAZING", "SERGEANT", "PROFESSOR", "LITTLE", "THE UNCANNY", "AGENT")
    private val SECOND = listOf("TUESDAY", "KILOBYTE", "NOTEPAD", "DEADLINE", "HOMEWORK", "CARDBOARD", "PAPERCUT", "LEFTOVERS",
        "OVERTIME", "SNOOZE", "STAPLER", "CURFEW", "WI-FI", "BACKPACK")

    var suit = 0
    var emblem = 0
    var name = ""
    val cur: Suit get() = SUITS[suit.coerceIn(0, SUITS.size - 1)]

    fun load(ctx: Context) {
        val lp = ctx.getSharedPreferences("looks", Context.MODE_PRIVATE)
        suit = lp.getInt("cape_suit", 0); emblem = lp.getInt("cape_emblem", 0); name = lp.getString("cape_name", "") ?: ""
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).edit()
            .putInt("cape_suit", suit).putInt("cape_emblem", emblem).putString("cape_name", name).apply()
    }

    fun newName(old: String = name): String {
        var n: String
        do { n = FIRST.random() + " " + SECOND.random() } while (n == old)
        return n
    }

    fun display(): String = name.ifEmpty { "THE CAPED CAT" }
}

// =================================================================== drawing helpers

private val dotTiles = HashMap<Long, Bitmap>()

/** A repeating halftone dot screen (45°), as a shader. */
private fun dots(d: Float, color: Int, gapDp: Float, rDp: Float): BitmapShader {
    val g = maxOf(3, (gapDp * d).toInt())
    val key = (color.toLong() and 0xffffffffL) * 1000003L + g * 131L + (rDp * 10).toLong()
    val bm = dotTiles.getOrPut(key) {
        val b = Bitmap.createBitmap(g, g, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val r = rDp * d; val gf = g.toFloat()
        for ((x, y) in listOf(0f to 0f, gf to 0f, 0f to gf, gf to gf, gf / 2 to gf / 2)) c.drawCircle(x, y, r, q)
        b
    }
    return BitmapShader(bm, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}

private fun inked(canvas: Canvas, p: Paint, path: Path, fill: Int, sw: Float) {
    p.shader = null
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND; p.color = INK; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

/** A thick limb: an ink line with a coloured line on top. */
private fun limb(canvas: Canvas, p: Paint, path: Path, w: Float, color: Int, sw: Float) {
    p.shader = null; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
    p.strokeWidth = w + sw * 2; p.color = INK; canvas.drawPath(path, p)
    p.strokeWidth = w; p.color = color; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

/** A jagged comic burst. */
private fun burst(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rx: Float, ry: Float, fill: Int, seed: Int, sw: Float, spikes: Int = 12) {
    val rnd = java.util.Random(seed.toLong())
    path.reset()
    for (k in 0 until spikes * 2) {
        val a = k * PI.toFloat() / spikes
        val rr = if (k % 2 == 0) 1f - rnd.nextFloat() * 0.16f else 0.6f + rnd.nextFloat() * 0.12f
        val x = cx + cos(a) * rx * rr; val y = cy + sin(a) * ry * rr
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    inked(canvas, p, path, fill, sw)
}

/** Comic sound-effect lettering: an ink drop shadow, a thick ink outline, then the colour. */
private fun sfx(canvas: Canvas, tp: Paint, text: String, x: Float, y: Float, size: Float, fill: Int, rot: Float = 0f, skew: Float = -0.12f) {
    tp.shader = null; tp.typeface = Comic.title; tp.textSize = size; tp.textAlign = Paint.Align.CENTER; tp.textSkewX = skew
    canvas.save(); canvas.rotate(rot, x, y)
    tp.style = Paint.Style.FILL; tp.color = INK; canvas.drawText(text, x + size * 0.07f, y + size * 0.07f, tp)
    tp.style = Paint.Style.STROKE; tp.strokeWidth = size * 0.13f; tp.strokeJoin = Paint.Join.ROUND; tp.color = INK; canvas.drawText(text, x, y, tp)
    tp.style = Paint.Style.FILL; tp.color = fill; canvas.drawText(text, x, y, tp)
    canvas.restore()
    tp.textAlign = Paint.Align.LEFT; tp.textSkewX = 0f
}

private fun textLayout(text: CharSequence, tp: TextPaint, width: Float, center: Boolean): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, tp, maxOf(10, width.toInt()))
        .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1.05f).build()

/** A yellow narration caption box at (x, y); returns its height. */
private fun caption(canvas: Canvas, p: Paint, tp: TextPaint, text: String, x: Float, y: Float, maxW: Float, d: Float, fill: Int = YELLOW, size: Float = 10.5f): Float {
    tp.typeface = Comic.bold; tp.textSize = size * d; tp.color = INK; tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
    val pad = 6 * d
    val sl = textLayout(text.uppercase(), tp, maxW - pad * 2, false)
    var lw = 0f
    for (i in 0 until sl.lineCount) lw = maxOf(lw, sl.getLineWidth(i))
    val w = lw + pad * 2; val h = sl.height + pad * 2
    p.shader = null; p.style = Paint.Style.FILL; p.color = fill; canvas.drawRect(x, y, x + w, y + h, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = INK; canvas.drawRect(x, y, x + w, y + h, p); p.style = Paint.Style.FILL
    canvas.save(); canvas.translate(x + pad, y + pad); sl.draw(canvas); canvas.restore()
    return h
}

/** A speech balloon centred on cx with its top at y, its tail pointing to (tx, ty). Returns its height. */
private fun balloon(canvas: Canvas, p: Paint, path: Path, tp: TextPaint, text: String, cx: Float, y: Float, maxW: Float, tx: Float, ty: Float, d: Float, size: Float = 11.5f): Float {
    tp.typeface = Comic.bold; tp.textSize = size * d; tp.color = INK; tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
    val sl = textLayout(text, tp, maxW - 24 * d, true)
    var lw = 0f
    for (i in 0 until sl.lineCount) lw = maxOf(lw, sl.getLineWidth(i))
    val w = lw + 26 * d; val h = sl.height + 16 * d
    val l = cx - w / 2; val r = cx + w / 2
    val body = Path().apply { addRoundRect(l, y, r, y + h, h * 0.5f, h * 0.5f, Path.Direction.CW) }
    val tail = Path().apply {
        val bx = cx.coerceIn(l + 18 * d, r - 18 * d)
        val by = if (ty > y + h / 2) y + h - 4 * d else y + 4 * d
        moveTo(bx - 7 * d, by); lineTo(tx, ty); lineTo(bx + 7 * d, by); close()
    }
    path.reset(); path.op(body, tail, Path.Op.UNION)
    inked(canvas, p, path, WHITE, 1.6f * d)
    canvas.save(); canvas.translate(cx - (maxW - 24 * d) / 2, y + 8 * d); sl.draw(canvas); canvas.restore()
    return h
}

/** The emblem on the hero's chest. */
private fun emblem(canvas: Canvas, p: Paint, path: Path, kind: Int, cx: Float, cy: Float, r: Float, fill: Int, sw: Float) {
    path.reset()
    when (kind) {
        1 -> { path.moveTo(cx + r * 0.3f, cy - r); path.lineTo(cx - r * 0.55f, cy + r * 0.15f); path.lineTo(cx - r * 0.02f, cy + r * 0.15f)
            path.lineTo(cx - r * 0.3f, cy + r); path.lineTo(cx + r * 0.6f, cy - r * 0.2f); path.lineTo(cx + r * 0.05f, cy - r * 0.2f); path.close(); inked(canvas, p, path, fill, sw) }
        2 -> { path.addCircle(cx, cy, r * 0.9f, Path.Direction.CW); path.addCircle(cx, cy, r * 0.45f, Path.Direction.CCW); inked(canvas, p, path, fill, sw) }
        3 -> {
            p.typeface = Comic.title; p.textSize = r * 2.3f; p.textAlign = Paint.Align.CENTER
            p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.4f; p.color = INK; canvas.drawText("1", cx, cy + r * 0.8f, p)
            p.style = Paint.Style.FILL; p.color = fill; canvas.drawText("1", cx, cy + r * 0.8f, p); p.textAlign = Paint.Align.LEFT
        }
        4 -> { path.moveTo(cx, cy - r); path.lineTo(cx + r * 0.75f, cy); path.lineTo(cx, cy + r); path.lineTo(cx - r * 0.75f, cy); path.close(); inked(canvas, p, path, fill, sw) }
        else -> {
            for (k in 0 until 10) {
                val a = -PI.toFloat() / 2 + k * PI.toFloat() / 5; val rr = if (k % 2 == 0) r else r * 0.42f
                if (k == 0) path.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else path.lineTo(cx + cos(a) * rr, cy + sin(a) * rr)
            }
            path.close(); inked(canvas, p, path, fill, sw)
        }
    }
}

/**
 * The hero: a black cat in a suit and cape. [u] is one unit (the hero is about 56 units tall).
 * pose 0 hovers with fists on hips; pose 1 flies, one fist forward, along local "up".
 */
private fun drawHero(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, pose: Int, rot: Float = 0f, flip: Float = 1f,
                     suit: Costume.Suit = Costume.cur, em: Int = Costume.emblem) {
    val sw = 1.5f * u
    val wave = sin(t * 7f)
    canvas.save(); canvas.translate(x, y); canvas.rotate(rot); canvas.scale(flip, 1f)
    // cape
    path.reset()
    if (pose == 0) {
        path.moveTo(-9 * u, -12 * u)
        path.cubicTo(-20 * u, -2 * u, -22 * u + wave * 2 * u, 16 * u, -18 * u + wave * 3 * u, 27 * u)
        path.lineTo(-8 * u, 23 * u + wave * u); path.lineTo(0f, 28 * u); path.lineTo(8 * u, 23 * u - wave * u); path.lineTo(18 * u - wave * 3 * u, 27 * u)
        path.cubicTo(22 * u - wave * 2 * u, 16 * u, 20 * u, -2 * u, 9 * u, -12 * u)
    } else {
        path.moveTo(-8 * u, -11 * u)
        path.cubicTo(-15 * u, 6 * u, -13 * u + wave * 4 * u, 26 * u, -11 * u + wave * 6 * u, 42 * u)
        path.lineTo(-3 * u + wave * 5 * u, 37 * u); path.lineTo(3 * u + wave * 4 * u, 44 * u); path.lineTo(10 * u + wave * 3 * u, 36 * u)
        path.cubicTo(13 * u, 20 * u, 14 * u, 4 * u, 8 * u, -11 * u)
    }
    path.close(); inked(canvas, p, path, suit.cape, sw)
    p.color = al(INK, 0.18f); canvas.drawPath(path, p)
    // legs and boots
    val boot = mixc(suit.limbs, INK, 0.35f)
    if (pose == 0) {
        for (sx in floatArrayOf(-1f, 1f)) {
            path.reset(); path.addRoundRect(sx * 1.5f * u - (if (sx < 0) 6 * u else 0f), 8 * u, sx * 1.5f * u + (if (sx > 0) 6 * u else 0f), 25 * u, 2.5f * u, 2.5f * u, Path.Direction.CW)
            inked(canvas, p, path, suit.limbs, sw)
            path.reset(); path.addRoundRect(sx * 1.5f * u - (if (sx < 0) 6.5f * u else 0f), 20 * u, sx * 1.5f * u + (if (sx > 0) 6.5f * u else 0f), 26 * u, 2.5f * u, 2.5f * u, Path.Direction.CW)
            inked(canvas, p, path, boot, sw)
        }
    } else {
        path.reset(); path.addRoundRect(-6 * u, 8 * u, 6 * u, 27 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, suit.limbs, sw)
        p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = INK; canvas.drawLine(0f, 12 * u, 0f, 25 * u, p); p.style = Paint.Style.FILL
        path.reset(); path.addRoundRect(-6.5f * u, 22 * u, 6.5f * u, 28 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, boot, sw)
    }
    // the arm behind
    path.reset()
    if (pose == 0) { path.moveTo(-8 * u, -9 * u); path.lineTo(-15 * u, -1 * u); path.lineTo(-10 * u, 5 * u) }
    else { path.moveTo(-8 * u, -9 * u); path.lineTo(-11 * u, 6 * u) }
    limb(canvas, p, path, 5 * u, suit.limbs, sw)
    // torso, belt, emblem
    path.reset(); path.addRoundRect(-10 * u, -14 * u, 10 * u, 11 * u, 5 * u, 5 * u, Path.Direction.CW); inked(canvas, p, path, suit.body, sw)
    p.color = suit.limbs; canvas.drawRect(-9.2f * u, 5 * u, 9.2f * u, 8.5f * u, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = INK; canvas.drawRect(-9.2f * u, 5 * u, 9.2f * u, 8.5f * u, p); p.style = Paint.Style.FILL
    p.color = al(INK, 0.14f); canvas.drawRect(3 * u, -12 * u, 9 * u, 4 * u, p)
    emblem(canvas, p, path, em, 0f, -4 * u, 5 * u, suit.emblem, sw * 0.7f)
    // the arm in front
    path.reset()
    if (pose == 0) { path.moveTo(8 * u, -9 * u); path.lineTo(15 * u, -1 * u); path.lineTo(10 * u, 5 * u) }
    else { path.moveTo(7 * u, -10 * u); path.lineTo(6 * u, -24 * u); path.lineTo(4 * u, -33 * u) }
    limb(canvas, p, path, 5 * u, suit.limbs, sw)
    path.reset()
    if (pose == 0) { path.addCircle(-10 * u, 5.5f * u, 3.2f * u, Path.Direction.CW); path.addCircle(10 * u, 5.5f * u, 3.2f * u, Path.Direction.CW) }
    else path.addCircle(4 * u, -34 * u, 3.6f * u, Path.Direction.CW)
    inked(canvas, p, path, suit.limbs, sw)
    // head: ears, fur, mask, eyes
    val hy = -23 * u
    for (sx in floatArrayOf(-1f, 1f)) {
        path.reset(); path.moveTo(sx * 9 * u, hy - 3 * u); path.lineTo(sx * 9.5f * u, hy - 15 * u); path.lineTo(sx * 2.5f * u, hy - 8 * u); path.close()
        inked(canvas, p, path, FUR, sw)
        p.color = argb(0xFFE88AA0); path.reset(); path.moveTo(sx * 8 * u, hy - 5 * u); path.lineTo(sx * 8.4f * u, hy - 12 * u); path.lineTo(sx * 4.5f * u, hy - 8 * u); path.close(); canvas.drawPath(path, p)
    }
    path.reset(); path.addCircle(0f, hy, 10 * u, Path.Direction.CW); inked(canvas, p, path, FUR, sw)
    path.reset(); path.moveTo(-11.5f * u, hy - 1 * u); path.quadTo(-6 * u, hy - 6 * u, 0f, hy - 3.5f * u); path.quadTo(6 * u, hy - 6 * u, 11.5f * u, hy - 1 * u)
    path.quadTo(6 * u, hy + 4 * u, 0f, hy + 1.5f * u); path.quadTo(-6 * u, hy + 4 * u, -11.5f * u, hy - 1 * u); path.close()
    inked(canvas, p, path, suit.mask, sw * 0.8f)
    for (sx in floatArrayOf(-1f, 1f)) {
        path.reset(); path.moveTo(sx * 2 * u, hy - 0.5f * u); path.quadTo(sx * 5 * u, hy - 3.5f * u, sx * 8 * u, hy - 2 * u); path.quadTo(sx * 5.5f * u, hy + 1.4f * u, sx * 2 * u, hy - 0.5f * u); path.close()
        inked(canvas, p, path, WHITE, sw * 0.6f)
    }
    p.color = argb(0xFFE88AA0); canvas.drawCircle(0f, hy + 4 * u, 1.2f * u, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = WHITE
    path.reset(); path.moveTo(-2.5f * u, hy + 6 * u); path.quadTo(0.5f * u, hy + 7.5f * u, 3 * u, hy + 5.5f * u); canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
    canvas.restore()
}

/** Dad: a big tabby in silver and green with a cape and a magnificent moustache. */
private fun drawDad(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, flying: Boolean = false, rot: Float = 0f) {
    val sw = 1.6f * u
    val silver = argb(0xFFC9CED6); val green = argb(0xFF2F7D4F); val tabby = argb(0xFF9A6B42); val stache = argb(0xFF3A2414)
    canvas.save(); canvas.translate(x, y); canvas.rotate(rot)
    val wave = sin(t * 5f)
    path.reset()
    if (flying) { path.moveTo(-12 * u, -14 * u); path.cubicTo(-18 * u, 10 * u, -14 * u + wave * 5 * u, 30 * u, -12 * u + wave * 7 * u, 48 * u); path.lineTo(14 * u + wave * 5 * u, 46 * u); path.cubicTo(16 * u, 20 * u, 16 * u, 2 * u, 12 * u, -14 * u) }
    else { path.moveTo(-13 * u, -15 * u); path.cubicTo(-24 * u, 4 * u, -24 * u, 20 * u, -21 * u + wave * 2 * u, 34 * u); path.lineTo(21 * u - wave * 2 * u, 34 * u); path.cubicTo(24 * u, 20 * u, 24 * u, 4 * u, 13 * u, -15 * u) }
    path.close(); inked(canvas, p, path, green, sw)
    p.color = al(INK, 0.2f); canvas.drawPath(path, p)
    path.reset(); path.addRoundRect(-9 * u, 12 * u, 9 * u, 34 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, green, sw)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = INK; canvas.drawLine(0f, 16 * u, 0f, 33 * u, p); p.style = Paint.Style.FILL
    path.reset(); path.addRoundRect(-15 * u, -17 * u, 15 * u, 15 * u, 7 * u, 7 * u, Path.Direction.CW); inked(canvas, p, path, silver, sw)
    p.color = argb(0xFFE8B830); canvas.drawRect(-14 * u, 9 * u, 14 * u, 13 * u, p)
    path.reset(); path.addCircle(0f, -4 * u, 6 * u, Path.Direction.CW); inked(canvas, p, path, green, sw * 0.8f)
    p.color = argb(0xFFE8B830); canvas.drawCircle(0f, -4 * u, 2.6f * u, p)
    // arms crossed
    path.reset(); path.addRoundRect(-16 * u, -1 * u, 16 * u, 6 * u, 3.5f * u, 3.5f * u, Path.Direction.CW); inked(canvas, p, path, green, sw)
    // head
    val hy = -27 * u
    for (sx in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(sx * 11 * u, hy - 4 * u); path.lineTo(sx * 12 * u, hy - 17 * u); path.lineTo(sx * 3 * u, hy - 10 * u); path.close(); inked(canvas, p, path, tabby, sw) }
    path.reset(); path.addRoundRect(-12 * u, hy - 11 * u, 12 * u, hy + 11 * u, 9 * u, 9 * u, Path.Direction.CW); inked(canvas, p, path, tabby, sw)
    p.color = al(INK, 0.35f)
    for (k in -1..1) canvas.drawRect(k * 4 * u - 1 * u, hy - 11 * u, k * 4 * u + 1 * u, hy - 6 * u, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK
    canvas.drawLine(-8 * u, hy - 2.5f * u, -3 * u, hy - 1.5f * u, p); canvas.drawLine(3 * u, hy - 1.5f * u, 8 * u, hy - 2.5f * u, p)
    p.style = Paint.Style.FILL
    p.color = INK; canvas.drawCircle(-5.5f * u, hy + 0.2f * u, 1.3f * u, p); canvas.drawCircle(5.5f * u, hy + 0.2f * u, 1.3f * u, p)
    path.reset(); path.moveTo(0f, hy + 3 * u)
    path.cubicTo(-4 * u, hy + 2 * u, -10 * u, hy + 3 * u, -12 * u, hy + 8 * u); path.cubicTo(-8 * u, hy + 6.5f * u, -4 * u, hy + 7.5f * u, 0f, hy + 5.5f * u)
    path.cubicTo(4 * u, hy + 7.5f * u, 8 * u, hy + 6.5f * u, 12 * u, hy + 8 * u); path.cubicTo(10 * u, hy + 3 * u, 4 * u, hy + 2 * u, 0f, hy + 3 * u); path.close()
    inked(canvas, p, path, stache, sw * 0.7f)
    canvas.restore()
}

/** The sidekick: the app's own cat, in a tiny red cape. */
private fun drawSidekick(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, flip: Float) {
    val sw = 1.4f * u
    canvas.save(); canvas.translate(x, y); canvas.scale(flip, 1f)
    val w = sin(t * 9f)
    path.reset(); path.moveTo(-2 * u, -4 * u); path.lineTo(-16 * u, -2 * u + w * 3 * u); path.lineTo(-14 * u, 4 * u + w * 2 * u); path.lineTo(-2 * u, 3 * u); path.close()
    inked(canvas, p, path, RED, sw)
    path.reset(); path.addOval(-8 * u, -5 * u, 6 * u, 5 * u, Path.Direction.CW); inked(canvas, p, path, FUR, sw)
    for (sx in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(5 * u + sx * 3 * u, -9 * u); path.lineTo(5 * u + sx * 4.5f * u, -15 * u); path.lineTo(5 * u + sx * 0.2f * u, -11 * u); path.close(); inked(canvas, p, path, FUR, sw) }
    path.reset(); path.addCircle(6 * u, -7 * u, 6 * u, Path.Direction.CW); inked(canvas, p, path, FUR, sw)
    p.color = YELLOW; canvas.drawOval(5 * u, -9 * u, 8.5f * u, -5.5f * u, p); canvas.drawOval(9 * u, -9 * u, 12 * u, -5.5f * u, p)
    p.color = INK; canvas.drawRect(6.4f * u, -8.6f * u, 7.2f * u, -5.9f * u, p); canvas.drawRect(10.2f * u, -8.6f * u, 11f * u, -5.9f * u, p)
    canvas.restore()
}

/** Someone falling (arms up, mouth open), or floating down under a striped parachute. */
private fun drawCivilian(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, seed: Int, chute: Boolean) {
    val sw = 1.3f * u
    val skin = SKINS[seed % SKINS.size]; val shirt = SHIRTS[(seed / 5) % SHIRTS.size]
    canvas.save(); canvas.translate(x, y)
    if (chute) {
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f * u; p.color = INK
        canvas.drawLine(-5 * u, -4 * u, -15 * u, -22 * u, p); canvas.drawLine(5 * u, -4 * u, 15 * u, -22 * u, p); p.style = Paint.Style.FILL
        path.reset(); path.addArc(-17 * u, -36 * u, 17 * u, -12 * u, 180f, 180f); path.close(); inked(canvas, p, path, WHITE, sw)
        canvas.save(); canvas.clipPath(path); p.color = RED
        for (k in -2..2 step 2) canvas.drawRect(k * 3.4f * u - 1.7f * u, -36 * u, k * 3.4f * u + 1.7f * u, -24 * u, p)
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawPath(path, p); p.style = Paint.Style.FILL
    }
    val kick = sin(t * 14f + seed)
    path.reset(); path.moveTo(-2.5f * u, 8 * u); path.lineTo(-4 * u + kick * 2 * u, 15 * u); limb(canvas, p, path, 2.6f * u, argb(0xFF3A4A6A), sw * 0.7f)
    path.reset(); path.moveTo(2.5f * u, 8 * u); path.lineTo(4 * u - kick * 2 * u, 15 * u); limb(canvas, p, path, 2.6f * u, argb(0xFF3A4A6A), sw * 0.7f)
    val flail = if (chute) 0f else sin(t * 16f + seed * 2) * 3 * u
    path.reset(); path.moveTo(-4 * u, -2 * u); path.lineTo(-8 * u, -9 * u + flail); limb(canvas, p, path, 2.2f * u, skin, sw * 0.7f)
    path.reset(); path.moveTo(4 * u, -2 * u); path.lineTo(8 * u, -9 * u - flail); limb(canvas, p, path, 2.2f * u, skin, sw * 0.7f)
    path.reset(); path.addRoundRect(-5 * u, -4 * u, 5 * u, 9 * u, 2.5f * u, 2.5f * u, Path.Direction.CW); inked(canvas, p, path, shirt, sw)
    path.reset(); path.addCircle(0f, -9 * u, 5 * u, Path.Direction.CW); inked(canvas, p, path, skin, sw)
    p.color = argb(0xFF3A2A1E); canvas.drawArc(-5 * u, -14.2f * u, 5 * u, -5 * u, 180f, 180f, true, p)
    p.color = INK; canvas.drawCircle(-1.8f * u, -8.5f * u, 0.8f * u, p); canvas.drawCircle(1.8f * u, -8.5f * u, 0.8f * u, p)
    if (chute) { p.style = Paint.Style.STROKE; p.strokeWidth = 0.8f * u; canvas.drawArc(-2 * u, -8 * u, 2 * u, -5.5f * u, 20f, 140f, false, p); p.style = Paint.Style.FILL }
    else canvas.drawOval(-1.2f * u, -7 * u, 1.2f * u, -4.6f * u, p)
    canvas.restore()
}

/** A meteor with a comic flame trail streaming opposite its motion. */
private fun drawRock(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, r: Float, vx: Float, vy: Float, t: Float, seed: Int, d: Float) {
    val a = atan2(-vy, -vx)
    val rnd = java.util.Random(seed.toLong())
    for (k in 0..2) {
        val len = r * (2.6f - k * 0.6f) * (0.9f + 0.15f * sin(t * 20f + k))
        val wd = r * (0.95f - k * 0.25f)
        path.reset()
        val ex = x + cos(a) * len; val ey = y + sin(a) * len
        val nx = -sin(a); val ny = cos(a)
        path.moveTo(x + nx * wd, y + ny * wd)
        path.lineTo((x + ex) / 2 + nx * wd * 0.6f + cos(a) * 0.1f * len, (y + ey) / 2 + ny * wd * 0.6f)
        path.lineTo(ex, ey)
        path.lineTo((x + ex) / 2 - nx * wd * 0.6f, (y + ey) / 2 - ny * wd * 0.6f)
        path.lineTo(x - nx * wd, y - ny * wd); path.close()
        if (k == 0) inked(canvas, p, path, ORANGE, 1.4f * d) else { p.color = if (k == 1) YELLOW else WHITE; canvas.drawPath(path, p) }
    }
    path.reset()
    for (k in 0 until 9) {
        val aa = k * 2 * PI.toFloat() / 9 + t * 1.5f; val rr = r * (0.82f + rnd.nextFloat() * 0.3f)
        if (k == 0) path.moveTo(x + cos(aa) * rr, y + sin(aa) * rr) else path.lineTo(x + cos(aa) * rr, y + sin(aa) * rr)
    }
    path.close(); inked(canvas, p, path, argb(0xFF7D6B5D), 1.8f * d)
    p.color = argb(0xFF5A4A3E)
    canvas.drawCircle(x - r * 0.3f, y - r * 0.15f, r * 0.2f, p); canvas.drawCircle(x + r * 0.28f, y + r * 0.25f, r * 0.15f, p)
    p.color = al(WHITE, 0.35f); canvas.drawCircle(x - r * 0.35f, y - r * 0.4f, r * 0.14f, p)
}

private fun drawDrone(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, charge: Float) {
    val sw = 1.4f * u
    path.reset(); path.addArc(x - 9 * u, y - 12 * u, x + 9 * u, y + 4 * u, 180f, 180f); path.close(); inked(canvas, p, path, al(CYAN, 0.85f), sw)
    p.color = al(WHITE, 0.6f); canvas.drawCircle(x - 3 * u, y - 7 * u, 1.6f * u, p)
    path.reset(); path.addOval(x - 20 * u, y - 5 * u, x + 20 * u, y + 5 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFFB8C0CC), sw)
    p.color = argb(0xFF7D8696); canvas.drawRect(x - 15 * u, y + 0.5f * u, x + 15 * u, y + 2.5f * u, p)
    for (k in -2..2) { p.color = if (((t * 6f).toInt() + k) % 3 == 0) YELLOW else argb(0xFF5A6272); canvas.drawCircle(x + k * 6 * u, y - 1 * u, 1.3f * u, p) }
    if (charge > 0f) {
        p.color = al(RED, 0.35f + 0.5f * charge); canvas.drawCircle(x, y + 6 * u, (3 + 5 * charge) * u, p)
        p.color = WHITE; canvas.drawCircle(x, y + 6 * u, 1.6f * u, p)
    }
}

// =================================================================== the chrome: panels, paper, masthead, tabs

/** Every panel, button and chip: an inked border with slightly hand-cut corners and a halftone dot shadow. */
class ComicPanel(private val d: Float, private val fill: Int, private val radiusDp: Float, private val texture: Boolean = false) : Drawable() {
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = INK; strokeJoin = Paint.Join.MITER }
    private val shadeP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val texP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path(); private val shade = Path(); private val corner = Path()
    private var hasShadow = false
    private var solid = true

    override fun onBoundsChange(bounds: Rect) {
        val small = bounds.height() < 22 * d || bounds.width() < 22 * d
        solid = Color.alpha(fill) == 255
        hasShadow = solid && bounds.height() >= 36 * d && bounds.width() >= 36 * d
        val sw = (if (small) 1.1f else 2.2f) * d
        lineP.strokeWidth = sw
        val off = if (hasShadow) 4f * d else 0f
        val l = bounds.left + sw; val t = bounds.top + sw; val r = bounds.right - sw - off; val b = bounds.bottom - sw - off
        path.reset(); shade.reset(); corner.reset()
        if (r - l < 2f || b - t < 2f) return
        if (radiusDp >= 40f) {
            val rad = minOf((r - l) / 2, (b - t) / 2)
            path.addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW)
        } else {
            val rnd = java.util.Random((bounds.width() * 31 + bounds.height() * 17 + fill).toLong())
            val j = if (small) 0f else 1.3f * d
            fun jit() = (rnd.nextFloat() - 0.5f) * 2f * j
            val rr = minOf(radiusDp * 0.5f * d, (r - l) / 4, (b - t) / 4)
            val x1 = l + jit(); val y1 = t + jit(); val x2 = r + jit(); val y2 = t + jit(); val x3 = r + jit(); val y3 = b + jit(); val x4 = l + jit(); val y4 = b + jit()
            path.moveTo(x1 + rr, y1); path.lineTo(x2 - rr, y2); path.quadTo(x2, y2, x2, y2 + rr)
            path.lineTo(x3, y3 - rr); path.quadTo(x3, y3, x3 - rr, y3)
            path.lineTo(x4 + rr, y4); path.quadTo(x4, y4, x4, y4 - rr)
            path.lineTo(x1, y1 + rr); path.quadTo(x1, y1, x1 + rr, y1); path.close()
        }
        if (hasShadow) {
            shade.set(path); shade.offset(off, off)
            shadeP.shader = dots(d, al(INK, 0.85f), 4f, 1.15f)
        }
        if (texture && !small) {
            corner.moveTo(r, b - (b - t) * 0.75f); corner.lineTo(r, b); corner.lineTo(r - (r - l) * 0.45f, b); corner.close()
            texP.shader = dots(d, al(BLUE, 0.13f), 5f, 1.3f)
        }
    }

    override fun draw(canvas: Canvas) {
        if (path.isEmpty) return
        if (hasShadow) canvas.drawPath(shade, shadeP)
        canvas.drawPath(path, fillP)
        if (!corner.isEmpty) { canvas.save(); canvas.clipPath(path); canvas.drawPath(corner, texP); canvas.restore() }
        if (solid) canvas.drawPath(path, lineP)
    }
    override fun setAlpha(alpha: Int) { fillP.alpha = Color.alpha(fill) * alpha / 255; lineP.alpha = alpha; shadeP.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { fillP.colorFilter = cf; lineP.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** The window behind everything: newsprint, with fibres and a big printed halftone fade at the top and bottom. */
class Newsprint(private val d: Float) : Drawable() {
    private var cache: Bitmap? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    override fun onBoundsChange(bounds: Rect) {
        val w = bounds.width() / 2; val h = bounds.height() / 2
        if (w <= 0 || h <= 0) { cache = null; return }
        val old = cache
        if (old != null && old.width == w && old.height == h) return
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat(); val hf = h.toFloat(); val dd = d / 2f
        c.drawColor(NEWS)
        val rnd = java.util.Random(12)
        q.strokeWidth = 0.6f * dd
        repeat((w * h / 900).coerceAtMost(4000)) {
            val x = rnd.nextFloat() * wf; val y = rnd.nextFloat() * hf; val a = rnd.nextFloat() * 6.28f; val l = (2 + rnd.nextFloat() * 6) * dd
            q.color = if (rnd.nextBoolean()) al(0xFF8A7A5A, 0.12f) else al(0xFFFFFFFF, 0.35f)
            c.drawLine(x, y, x + cos(a) * l, y + sin(a) * l, q)
        }
        // printed halftone fades: blue dots at the top, warm dots at the bottom
        val gap = 7f * dd
        var y = 0f; var row = 0
        while (y < hf) {
            val top = (1f - y / (hf * 0.3f)).coerceIn(0f, 1f)
            val bot = ((y - hf * 0.78f) / (hf * 0.22f)).coerceIn(0f, 1f)
            if (top > 0f || bot > 0f) {
                var x = if (row % 2 == 0) 0f else gap / 2
                while (x < wf) {
                    if (top > 0f) { q.color = al(BLUE, 0.16f); c.drawCircle(x, y, gap * 0.48f * top, q) }
                    if (bot > 0f) { q.color = al(0xFFE8A020, 0.2f); c.drawCircle(x, y, gap * 0.48f * bot, q) }
                    x += gap
                }
            }
            y += gap * 0.5f; row++
        }
        cache = bm
    }

    override fun draw(canvas: Canvas) {
        val bm = cache
        if (bm == null) { canvas.drawColor(NEWS); return }
        dst.set(bounds); canvas.drawBitmap(bm, null, dst, p)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/** Every so often the hero streaks across the page behind everything, with speed lines and a FWOOSH. */
class SkyStreak(ctx: Context) : Ticking(ctx, 33L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        if (calm) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val period = 13f; val dur = 1.6f
        val k = (t / period).toInt(); val f = (t % period) / dur
        if (f > 1f) return
        val rnd = java.util.Random(k * 31L + 7L)
        val ltr = rnd.nextBoolean()
        val y0 = h * (0.15f + rnd.nextFloat() * 0.5f); val y1 = y0 + (rnd.nextFloat() - 0.5f) * h * 0.3f
        val x0 = if (ltr) -80 * d else w + 80 * d; val x1 = if (ltr) w + 80 * d else -80 * d
        val x = x0 + (x1 - x0) * f; val y = y0 + (y1 - y0) * f
        val ang = atan2(y1 - y0, x1 - x0)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        for (j in 0 until 7) {
            val off = (j - 3) * 4 * d; val len = (90 + j * 13 % 40) * d
            p.strokeWidth = (if (j == 3) 3f else 1.5f) * d; p.color = al(INK, 0.25f)
            val nx = -sin(ang) * off; val ny = cos(ang) * off
            canvas.drawLine(x - cos(ang) * 20 * d + nx, y - sin(ang) * 20 * d + ny, x - cos(ang) * len + nx, y - sin(ang) * len + ny, p)
        }
        p.style = Paint.Style.FILL
        drawHero(canvas, p, path, x, y, 0.7f * d, t, 1, Math.toDegrees(ang.toDouble()).toFloat() + 90f)
        if (f in 0.3f..0.9f) {
            val a = 1f - abs(f - 0.6f) / 0.3f
            tp.typeface = Comic.title; tp.textSize = 34 * d; tp.textAlign = Paint.Align.CENTER; tp.textSkewX = -0.12f
            canvas.save(); canvas.rotate(-6f, w / 2, y0 - 30 * d)
            tp.style = Paint.Style.STROKE; tp.strokeWidth = 4 * d; tp.color = al(INK, 0.22f * a); canvas.drawText("FWOOSH!", w / 2, y0 - 30 * d, tp)
            tp.style = Paint.Style.FILL; tp.color = al(YELLOW, 0.45f * a); canvas.drawText("FWOOSH!", w / 2, y0 - 30 * d, tp)
            canvas.restore()
        }
    }
}

/** The cover masthead: a burst of blue, the title in big comic lettering, a corner box, and a seal of approval. */
class Masthead(ctx: Context, private val title: String, private val sub: String) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { contentDescription = "$title. $sub"; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f) return
        val off = 4f * d; val r = w - off; val b = h - off
        p.shader = dots(d, al(INK, 0.85f), 4f, 1.15f); canvas.drawRect(off, off, w, h, p); p.shader = null
        canvas.save(); canvas.clipRect(0f, 0f, r, b)
        p.color = BLUE; canvas.drawRect(0f, 0f, r, b, p)
        // speed-line sunburst from the right
        val fx = r * 0.82f; val fy = b * 0.55f
        p.color = BLUE_LT
        for (k in 0 until 18 step 2) {
            val a0 = k * PI.toFloat() / 9; val a1 = (k + 1) * PI.toFloat() / 9
            path.reset(); path.moveTo(fx, fy); path.lineTo(fx + cos(a0) * w * 1.5f, fy + sin(a0) * w * 1.5f); path.lineTo(fx + cos(a1) * w * 1.5f, fy + sin(a1) * w * 1.5f); path.close()
            canvas.drawPath(path, p)
        }
        p.shader = dots(d, al(WHITE, 0.18f), 6f, 1.6f); canvas.drawRect(0f, b * 0.55f, r, b, p); p.shader = null
        // the top band
        val band = 17 * d
        p.color = INK; canvas.drawRect(0f, 0f, r, band, p)
        tp.typeface = Comic.bold; tp.textSize = 9.5f * d; tp.color = WHITE; tp.textAlign = Paint.Align.LEFT
        canvas.drawText("AN ORIGINAL NOTECARD COMIC  ·  ALL AGES", 8 * d, band * 0.7f, tp)
        canvas.restore()
        // the corner price box
        val bl = 8 * d; val bt = band + 8 * d; val bw = 48 * d; val bh = 54 * d
        path.reset(); path.addRect(bl, bt, bl + bw, bt + bh, Path.Direction.CW); inked(canvas, p, path, WHITE, 1.8f * d)
        tp.typeface = Comic.bold; tp.textSize = 8.5f * d; tp.color = INK; tp.textAlign = Paint.Align.CENTER
        canvas.drawText("No.", bl + bw / 2, bt + 11 * d, tp)
        tp.typeface = Comic.title; tp.textSize = 27 * d; canvas.drawText("1", bl + bw / 2, bt + 37 * d, tp)
        tp.typeface = Comic.bold; tp.textSize = 8.5f * d; tp.color = RED_INK; canvas.drawText("FREE", bl + bw / 2, bt + 49 * d, tp)
        tp.textAlign = Paint.Align.LEFT
        // the seal
        val sx = r - 31 * d; val sy = band + 30 * d
        burst(canvas, p, path, sx, sy, 26 * d, 26 * d, WHITE, 3, 1.5f * d, 16)
        tp.typeface = Comic.bold; tp.textSize = 6.2f * d; tp.color = INK; tp.textAlign = Paint.Align.CENTER
        canvas.drawText("APPROVED", sx, sy - 4.5f * d, tp); canvas.drawText("BY THE", sx, sy + 2.5f * d, tp)
        tp.typeface = Comic.title; tp.textSize = 10 * d; tp.color = RED_INK; canvas.drawText("CAT", sx, sy + 12 * d, tp); tp.textAlign = Paint.Align.LEFT
        // the title, fitted, extruded, skewed
        val tl = bl + bw + 12 * d; val tr = sx - 30 * d
        tp.typeface = Comic.title; tp.textSize = 46 * d; tp.textSkewX = -0.14f
        val fit = tr - tl
        if (tp.measureText(title) > fit) tp.textSize *= fit / tp.measureText(title)
        val base = bt + tp.textSize * 0.86f
        tp.style = Paint.Style.FILL; tp.color = INK
        for (k in 1..4) canvas.drawText(title, tl + k * 0.9f * d, base + k * 0.9f * d, tp)
        tp.style = Paint.Style.STROKE; tp.strokeWidth = tp.textSize * 0.12f; tp.strokeJoin = Paint.Join.ROUND; canvas.drawText(title, tl, base, tp)
        tp.style = Paint.Style.FILL; tp.color = YELLOW; canvas.drawText(title, tl, base, tp)
        tp.textSkewX = 0f
        // the tagline
        caption(canvas, p, tp, sub, tl, minOf(base + 10 * d, b - 30 * d), r - tl - 10 * d, d, WHITE, 9.5f)
    }
}

private fun headerWords(t: String): Pair<String, String> = when (t) {
    "notecard" -> "ISSUE ONE" to "starring ${Costume.display()}"
    "search" -> "THE SCANNER" to "tracking down every last word"
    "plugins" -> "GADGET LAB" to "every hero needs gear"
    "settings" -> "SECRET HQ" to "authorized personnel (you)"
    else -> t.uppercase() to "a notecard comic"
}

internal fun MainActivity.capeHeader(t: String, right: List<View>) {
    val (title, sub) = headerWords(t)
    content.addView(Masthead(this, title, sub), lin(-1, dp(118)).apply { setMargins(0, dp(4), 0, dp(if (right.isEmpty()) 16 else 6)) })
    if (right.isNotEmpty()) {
        val r = row()
        r.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        right.forEach { r.addView(it, lin(-2, -2).apply { setMargins(dp(6), 0, 0, 0) }) }
        content.addView(r, lpm(0, 14))
    }
}

internal fun MainActivity.capeTabs() {
    val d = resources.displayMetrics.density
    tabs.setBackgroundColor(BLUE)
    tabs.addView(View(this).apply { setBackgroundColor(INK) }, lin(-1, dp(3)))
    val r = row()
    r.setPadding(dp(8), dp(8), dp(10), dp(10))
    val items = listOf(
        Triple(MainActivity.Tab.NOTES, "ISSUES", R.drawable.ic_tab_notes),
        Triple(MainActivity.Tab.SEARCH, "SCANNER", R.drawable.ic_tab_search),
        Triple(MainActivity.Tab.PLUGINS, "GADGETS", R.drawable.ic_tab_plugins),
        Triple(MainActivity.Tab.SETTINGS, "HQ", R.drawable.ic_paw))
    items.forEach { (t, name, ic) ->
        val on = tab == t
        val c = col().apply { gravity = Gravity.CENTER }
        c.background = ComicPanel(d, if (on) YELLOW else WHITE, 4f)
        if (on) c.rotation = -3f
        c.addView(icon(ic, 20, INK), lin(dp(20), dp(20)))
        c.addView(TextView(this).apply {
            text = name; textSize = 13f; setTextColor(INK); typeface = Comic.title; letterSpacing = 0.04f; isSingleLine = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lin(-2, -2).apply { setMargins(0, dp(1), 0, 0) })
        c.asButton(if (on) "${name.lowercase()} tab, selected" else "${name.lowercase()} tab")
        c.isSelected = on
        c.onTap { if (tab != t) { tab = t; render() } else sv.smoothScrollTo(0, 0) }
        r.addView(c, lin(0, dp(56), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
    }
    tabs.addView(r)
}

// =================================================================== the front page (home, no card)

/** A rendered city at dusk for the splash page: posterised sky, halftone sun, two layers of skyline. */
private fun cityScene(w: Int, h: Int, d: Float, variant: Int, ground: Float): Bitmap {
    val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
    val wf = w.toFloat(); val hf = h.toFloat()
    val skies = arrayOf(
        intArrayOf(argb(0xFF5FB4EC), argb(0xFFCFEFFC)),
        intArrayOf(argb(0xFF6A4C9C), argb(0xFFFFC36B)),
        intArrayOf(argb(0xFF0E1A36), argb(0xFF2E4C8A)),
        intArrayOf(argb(0xFF3C4558), argb(0xFF98A2B4)))
    val sky = skies[variant.coerceIn(0, 3)]
    val bands = 7
    for (k in 0 until bands) {
        q.color = mixc(sky[0], sky[1], k / (bands - 1f))
        c.drawRect(0f, ground * k / bands, wf, ground * (k + 1) / bands + 1f, q)
    }
    // sun, moon, or nothing
    when (variant) {
        0, 1 -> {
            val sx = wf * 0.78f; val sy = ground * (if (variant == 0) 0.22f else 0.6f); val sr = (if (variant == 0) 26 else 40) * d
            q.color = if (variant == 0) argb(0xFFFFE680) else argb(0xFFFF8A3D); c.drawCircle(sx, sy, sr, q)
            q.shader = dots(d, al(WHITE, 0.6f), 5f, 1.5f); c.drawCircle(sx, sy, sr * 1.5f, q); q.shader = null
        }
        2 -> {
            q.color = argb(0xFFF4F0D8); c.drawCircle(wf * 0.8f, ground * 0.2f, 18 * d, q)
            q.color = sky[0]; c.drawCircle(wf * 0.8f + 7 * d, ground * 0.2f - 4 * d, 15 * d, q)
            val r = java.util.Random(5); q.color = al(WHITE, 0.8f)
            repeat(40) { c.drawCircle(r.nextFloat() * wf, r.nextFloat() * ground * 0.6f, (0.6f + r.nextFloat()) * d, q) }
        }
        else -> {
            q.color = al(0xFF2A3040, 0.7f)
            val r = java.util.Random(6)
            repeat(9) { c.drawCircle(r.nextFloat() * wf, ground * (0.05f + r.nextFloat() * 0.25f), (30 + r.nextFloat() * 40) * d, q) }
        }
    }
    q.shader = dots(d, al(WHITE, if (variant == 2) 0.1f else 0.22f), 6f, 1.6f); c.drawRect(0f, ground * 0.55f, wf, ground, q); q.shader = null
    // far skyline
    val r = java.util.Random(11L + variant)
    var x = -10 * d
    q.color = mixc(sky[1], BLUE, 0.55f)
    while (x < wf) { val bw = (18 + r.nextFloat() * 28) * d; val bh = (30 + r.nextFloat() * 60) * d; c.drawRect(x, ground - bh - 26 * d, x + bw, ground, q); x += bw + 3 * d }
    // near skyline: ink outlines, lit windows, water towers
    x = -6 * d
    val near = if (variant == 2) argb(0xFF141C30) else argb(0xFF24304F)
    val lit = if (variant == 0) al(0xFFFFFFFF, 0.5f) else argb(0xFFFFD23F)
    while (x < wf) {
        val bw = (26 + r.nextFloat() * 34) * d; val bh = (34 + r.nextFloat() * 70) * d
        val path = Path().apply { addRect(x, ground - bh, x + bw, ground + 2 * d, Path.Direction.CW) }
        q.color = near; c.drawPath(path, q)
        q.style = Paint.Style.STROKE; q.strokeWidth = 1.6f * d; q.color = INK; c.drawPath(path, q); q.style = Paint.Style.FILL
        var wy = ground - bh + 7 * d
        while (wy < ground - 8 * d) {
            var wx = x + 5 * d
            while (wx < x + bw - 7 * d) { if (r.nextFloat() < 0.45f) { q.color = lit; c.drawRect(wx, wy, wx + 3.5f * d, wy + 5 * d, q) }; wx += 8 * d }
            wy += 10 * d
        }
        if (r.nextFloat() < 0.3f) {
            val tx = x + bw * 0.5f; val ty = ground - bh
            q.color = near; c.drawRect(tx - 7 * d, ty - 14 * d, tx + 7 * d, ty - 4 * d, q)
            q.style = Paint.Style.STROKE; q.strokeWidth = 1.4f * d; q.color = INK; c.drawRect(tx - 7 * d, ty - 14 * d, tx + 7 * d, ty - 4 * d, q)
            c.drawLine(tx - 5 * d, ty - 4 * d, tx - 6 * d, ty, q); c.drawLine(tx + 5 * d, ty - 4 * d, tx + 6 * d, ty, q); q.style = Paint.Style.FILL
        }
        x += bw + 2 * d
    }
    // the street
    q.color = argb(0xFF3A3F4B); c.drawRect(0f, ground, wf, hf, q)
    q.color = argb(0xFF5A606E); c.drawRect(0f, ground, wf, ground + 4 * d, q)
    q.color = INK; c.drawRect(0f, ground - 1 * d, wf, ground + 1 * d, q)
    return bm
}

/** The splash page: the hero hovering over the city at dusk, with narration. Tap and he swoops; sometimes the title shows up. */
class SplashPanel(ctx: Context) : TapHero(ctx, Personality.Say.CAPE_DESC) {
    var onSwoop: (() -> Unit)? = null
    var onTitle: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var bg: Bitmap? = null
    private var swoop = -1f
    private var taps = 0
    private var slam = -1f
    private var slamColor = YELLOW
    private var line = Issue.NARRATION.random()
    private var lineT = 0f

    override fun tap() {
        taps++; swoop = 0f
        onSwoop?.invoke(); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (taps == 3 || (taps > 3 && Math.random() < 0.35)) { slam = 0f; slamColor = SLAM[taps % SLAM.size]; onTitle?.invoke() }
    }
    override fun tick(s: Float) {
        if (swoop >= 0f) { swoop += s / 1.1f; if (swoop > 1f) swoop = -1f }
        if (slam >= 0f) { slam += s / 2.2f; if (slam > 1f) slam = -1f }
        lineT += s; if (lineT > 8f) { lineT = 0f; line = Issue.NARRATION.random() }
        invalidate()
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 40f || h < 40f) return
        val off = 4f * d; val r = w - off; val b = h - off
        p.shader = dots(d, al(INK, 0.85f), 4f, 1.15f); canvas.drawRect(off, off, w, h, p); p.shader = null
        canvas.save(); canvas.clipRect(0f, 0f, r, b)
        val bm = bg ?: cityScene(r.toInt().coerceAtLeast(1), b.toInt().coerceAtLeast(1), d, 1, b * 0.9f).also { bg = it }
        canvas.drawBitmap(bm, 0f, 0f, null)
        // the hero: hovering, or swooping a loop around the panel
        var hx = r * 0.64f; var hy = b * 0.45f + sin(t * 1.6f) * 5 * d
        var pose = 0; var rot = 0f
        if (swoop >= 0f) {
            val a = swoop * 2 * PI.toFloat()
            hx = r * 0.5f + sin(a) * r * 0.32f; hy = b * 0.45f - (1 - cos(a)) * b * 0.2f + sin(a * 2) * b * 0.05f
            val dx = cos(a) * r * 0.32f; val dy = -sin(a) * b * 0.2f
            pose = 1; rot = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat() + 90f
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = al(WHITE, 0.7f)
            for (k in 1..5) {
                val a2 = (swoop - k * 0.03f) * 2 * PI.toFloat()
                val px = r * 0.5f + sin(a2) * r * 0.32f; val py = b * 0.45f - (1 - cos(a2)) * b * 0.2f + sin(a2 * 2) * b * 0.05f
                p.strokeWidth = (6 - k) * d; canvas.drawPoint(px, py, p)
            }
            p.style = Paint.Style.FILL
        }
        drawHero(canvas, p, path, hx, hy, b / 160f, t, pose, rot)
        if (swoop in 0.05f..0.5f) sfx(canvas, tp, "FWOOSH!", r * 0.3f, b * 0.36f, 30 * d, YELLOW, -10f)
        // narration boxes
        caption(canvas, p, tp, line, 10 * d, 10 * d, r * 0.55f, d)
        caption(canvas, p, tp, "our hero: ${Costume.display()}", r * 0.38f, b - 30 * d, r * 0.6f, d, WHITE, 9.5f)
        // the title card, late as always
        if (slam >= 0f) {
            val k = slam
            val sc = if (k < 0.1f) 3f - 2f * (k / 0.1f) else 1f
            val a = if (k > 0.85f) (1f - (k - 0.85f) / 0.15f) else 1f
            p.color = al(INK, 0.35f * a); canvas.drawRect(0f, 0f, r, b, p)
            canvas.save(); canvas.scale(sc, sc, r / 2, b * 0.55f)
            sfx(canvas, tp, "ISSUE ONE", r / 2, b * 0.55f, minOf(64 * d, r / 4.6f), al(slamColor, a), 0f)
            canvas.restore()
            if (k > 0.2f) { tp.textAlign = Paint.Align.CENTER; tp.typeface = Comic.bold; tp.textSize = 10 * d; tp.color = al(WHITE, a)
                canvas.drawText("(the title always shows up late)", r / 2, b * 0.68f, tp); tp.textAlign = Paint.Align.LEFT }
        }
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.color = INK; canvas.drawRect(1.2f * d, 1.2f * d, r - 1.2f * d, b - 1.2f * d, p); p.style = Paint.Style.FILL
    }
}

/** THE DAILY CAPE: a newspaper with a halftone photo of the hero. Tap for the next edition. */
class Bulletin(ctx: Context) : TapHero(ctx, "The newspaper. Tap for the next headline.") {
    var onRead: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var i = (Math.random() * Issue.HEADLINES.size).toInt()
    private var flip = -1f
    private var reads = 0

    init { announce() }
    private fun announce() { contentDescription = "The Daily Cape. ${Issue.HEADLINES[i % Issue.HEADLINES.size]}. Tap for the next headline." }
    override fun tap() { i++; reads++; flip = 0f; announce(); onRead?.invoke(reads); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    override fun tick(s: Float) { if (flip >= 0f) { flip += s * 3f; if (flip > 1f) flip = -1f; invalidate() } }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        val off = 4 * d
        canvas.save()
        if (flip >= 0f) canvas.rotate(sin(flip * PI.toFloat()) * 2.5f, w / 2, h / 2)
        p.shader = dots(d, al(INK, 0.85f), 4f, 1.15f); canvas.drawRect(off, off, w, h, p); p.shader = null
        val r = w - off; val b = h - off
        path.reset(); path.addRect(1.2f * d, 1.2f * d, r - 1.2f * d, b - 1.2f * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF7F3E8), 2.2f * d)
        val pad = 12 * d
        tp.textAlign = Paint.Align.CENTER; tp.color = INK
        tp.typeface = Typeface.create("serif", Typeface.BOLD); tp.textSize = 22 * d
        canvas.drawText("The Daily Cape", r / 2, pad + 18 * d, tp)
        tp.typeface = Typeface.create("serif", Typeface.NORMAL); tp.textSize = 8.5f * d
        p.color = INK; canvas.drawRect(pad, pad + 25 * d, r - pad, pad + 26.2f * d, p); canvas.drawRect(pad, pad + 38 * d, r - pad, pad + 39.2f * d, p)
        canvas.drawText("VOL. 1  ·  No. ${i % 999 + 1}  ·  LATE CITY EDITION  ·  25¢", r / 2, pad + 35 * d, tp)
        tp.textAlign = Paint.Align.LEFT
        // headline
        tp.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); tp.textSize = 19 * d
        val head = textLayout(Issue.HEADLINES[i % Issue.HEADLINES.size], tp, r - pad * 2, true)
        canvas.save(); canvas.translate(pad, pad + 46 * d); head.draw(canvas); canvas.restore()
        val top = pad + 52 * d + head.height
        // halftone photo + columns
        val pw = (r - pad * 2) * 0.42f; val ph = b - pad - top
        if (ph > 30 * d) {
            p.color = argb(0xFFDAD5C8); canvas.drawRect(pad, top, pad + pw, top + ph, p)
            p.shader = dots(d, al(INK, 0.35f), 3.5f, 1f); canvas.drawRect(pad, top, pad + pw, top + ph, p); p.shader = null
            canvas.save(); canvas.clipRect(pad, top, pad + pw, top + ph)
            drawHero(canvas, p, path, pad + pw / 2, top + ph * 0.62f, ph / 70f, 0f, 1, 50f, 1f,
                Costume.Suit("", argb(0xFF6E6A62), argb(0xFF3A3834), argb(0xFF4A4740), argb(0xFF3A3834), argb(0xFF9A968C)))
            p.shader = dots(d, al(argb(0xFFF7F3E8), 0.55f), 3.5f, 0.9f); canvas.drawRect(pad, top, pad + pw, top + ph, p); p.shader = null
            canvas.restore()
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = INK; canvas.drawRect(pad, top, pad + pw, top + ph, p); p.style = Paint.Style.FILL
            tp.typeface = Typeface.create("serif", Typeface.ITALIC); tp.textSize = 7.5f * d; tp.color = argb(0xFF4A463E)
            val colL = pad + pw + 10 * d; val colR = r - pad
            canvas.drawText("Photo: a blur, probably him.", colL, top + 8 * d, tp)
            p.color = al(INK, 0.22f)
            var y = top + 16 * d; var k = 0
            while (y < top + ph - 3 * d) { val ww = if (k % 5 == 4) 0.55f else 0.97f; canvas.drawRect(colL, y, colL + (colR - colL) * ww, y + 2.2f * d, p); y += 6.5f * d; k++ }
        }
        canvas.restore()
    }
}

/** Dad's corner: a big hero and a small hero on a rooftop. Dad has advice. Tap for more advice. */
class DadPanel(ctx: Context) : TapHero(ctx, "Dad's corner. Tap for a pep talk.") {
    var onTalk: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var bg: Bitmap? = null
    private var i = (Math.random() * Issue.DAD.size).toInt()
    private var reply = ""
    private var replyT = 0f

    init { announce() }
    private fun announce() { contentDescription = "Dad says: ${Issue.DAD[i % Issue.DAD.size]}" + (if (reply.isNotEmpty()) " The kid says: $reply" else "") + " Tap for more." }
    override fun tap() {
        i++; reply = if (Math.random() < 0.6) Issue.KID.random() else ""; replyT = 0f
        announce(); onTalk?.invoke(); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
    override fun tick(s: Float) { replyT += s; invalidate() }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f || h < 60f) return
        val off = 4f * d; val r = w - off; val b = h - off
        p.shader = dots(d, al(INK, 0.85f), 4f, 1.15f); canvas.drawRect(off, off, w, h, p); p.shader = null
        canvas.save(); canvas.clipRect(0f, 0f, r, b)
        val bm = bg ?: cityScene(r.toInt().coerceAtLeast(1), b.toInt().coerceAtLeast(1), d, 2, b * 1.4f).also { bg = it }
        canvas.drawBitmap(bm, 0f, 0f, null)
        // the rooftop
        val roof = b * 0.86f
        path.reset(); path.addRect(-4 * d, roof, r + 4 * d, b + 4 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFF4A4F5E), 2f * d)
        p.color = argb(0xFF5E6474); canvas.drawRect(0f, roof + 2 * d, r, roof + 6 * d, p)
        val u = b / 120f
        drawDad(canvas, p, path, r * 0.26f, roof - 34 * u, u, t)
        drawHero(canvas, p, path, r * 0.5f, roof - 27 * u, u * 0.82f, t, 0)
        val line = Issue.DAD[i % Issue.DAD.size]
        balloon(canvas, p, path, tp, line, r * 0.66f, 10 * d, r * 0.6f, r * 0.33f, roof - 52 * u, d, 11f)
        if (reply.isNotEmpty() && replyT > 0.8f) balloon(canvas, p, path, tp, reply, r * 0.8f, roof - 46 * u, r * 0.3f, r * 0.55f, roof - 40 * u, d, 10f)
        caption(canvas, p, tp, "dad's corner", 8 * d, b - 26 * d, r * 0.4f, d)
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.color = INK; canvas.drawRect(1.2f * d, 1.2f * d, r - 1.2f * d, b - 1.2f * d, p); p.style = Paint.Style.FILL
    }
}

/** NEXT ISSUE: a black box with a yellow teaser. */
private fun Context.nextIssue(): TextView = TextView(this).apply {
    val teaser = Issue.TEASERS.random()
    text = "NEXT ISSUE: $teaser"
    setTextColor(YELLOW)
    typeface = Comic.title
    textSize = 21f
    letterSpacing = 0.02f
    setLineSpacing(0f, 1.05f)
    background = GradientDrawable().apply { setColor(INK) }
    setPadding(dp(16), dp(14), dp(16), dp(16))
    contentDescription = "Next issue: $teaser"
}

/** A yellow narration-box label. */
private fun Context.capLabel(text: String, fill: Int = YELLOW): TextView = TextView(this).apply {
    this.text = text.uppercase()
    setTextColor(INK)
    typeface = Comic.bold
    textSize = 11f
    letterSpacing = 0.04f
    background = GradientDrawable().apply { setColor(fill); setStroke(dp(2), INK) }
    setPadding(dp(8), dp(3), dp(8), dp(3))
}

internal fun MainActivity.capeFront() {
    val sp = getSharedPreferences("stats", Context.MODE_PRIVATE)
    // DEBUG (shots branch only): fake comic-panel notes
    content.addView(PowerMeter(this, 0.62f), lpm(0, 6).apply { height = dp(26) })
    for (t in listOf("Groceries\n- [x] eggs\n- [x] milk\n- [ ] bread", "Shift notes\nclose at 10, count the till twice, mop the back", "Done list\n- [x] laundry\n- [x] call mom", "Ideas for the club\nflyers, a raffle, maybe pizza"))
        content.addView(comicNote(Note(t, pinned = t.startsWith("Shift"))), lpm(0, 12))
    content.addView(SplashPanel(this).apply { onSwoop = { achieve("kapow") }; onTitle = { achieve("title_drop") } }, lin(-1, dp(280)).apply { setMargins(0, 0, 0, dp(14)) })
    val how = card()
    val hr = row()
    hr.addView(icon(R.drawable.ic_nfc, 30, BLUE), lin(dp(30), dp(30)).apply { setMargins(0, 0, dp(12), 0) })
    val hw = col()
    hw.addView(tv(Personality.Say.HOME_TITLE, 18f, INK, bold = true))
    hw.addView(tv(Personality.Say.HOME_SUB, 13f, C.SUBTEXT), lpm(2, 0))
    hr.addView(hw, lin(0, -2, 1f))
    how.addView(hr)
    content.addView(how, lpm(0, 14))
    nfcBanner()
    content.addView(Bulletin(this).apply { onRead = { n -> if (n >= 10) achieve("extra") } }, lin(-1, dp(232)).apply { setMargins(0, dp(4), 0, dp(14)) })
    content.addView(DadPanel(this), lin(-1, dp(220)).apply { setMargins(0, 0, 0, dp(18)) })
    // the rest of the issue
    content.addView(label("the rest of the issue"), lpm(0, 8))
    content.addView(Btn(this, "Sky Patrol · the game", Btn.PRIMARY, R.drawable.ic_gamepad).tap { Issue.section = 0; openLookPage() }, lpm(0, 10))
    val two = row()
    two.addView(Btn(this, "Costume lab", Btn.QUIET, R.drawable.ic_mask).tap { Issue.section = 1; openLookPage() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    two.addView(Btn(this, "Letters page", Btn.QUIET, R.drawable.ic_letter).tap { Issue.section = 2; openLookPage() }, lin(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
    content.addView(two, lpm(0, 16))
    // previously…
    val prev = card()
    prev.addView(capLabel("previously…"), lin(-2, -2))
    val saves = sp.getInt("saves", 0); val reads = sp.getInt("reads", 0)
    val recap = when {
        saves == 0 && reads == 0 -> "Nothing yet. Every hero starts somewhere. Usually with a card."
        else -> "Our hero read $reads ${if (reads == 1) "card" else "cards"} and saved $saves ${if (saves == 1) "note" else "notes"}. The city slept soundly. Mostly."
    }
    prev.addView(tv(recap, 14f, INK), lpm(8, 0))
    content.addView(prev, lpm(0, 14))
    content.addView(nextIssue(), lpm(0, 16))
    Looks.cur?.strip?.let { st -> content.addView(st(this), lin(-1, dp(Looks.cur!!.stripDp)).apply { setMargins(0, 0, 0, dp(16)) }) }
    content.addView(space(24))
}

// =================================================================== notes as comic panels

/** A starburst with lettering in it, for the corner of a panel. */
class BurstLabel(ctx: Context, private val text: String, private val fill: Int, private val ink: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        burst(canvas, p, path, w / 2, h / 2, w / 2 - 2 * d, h / 2 - 2 * d, fill, text.hashCode(), 1.6f * d, 14)
        tp.typeface = Comic.title; tp.textAlign = Paint.Align.CENTER; tp.textSize = h * 0.26f; tp.color = ink
        if (tp.measureText(text) > w * 0.62f) tp.textSize *= w * 0.62f / tp.measureText(text)
        canvas.drawText(text, w / 2, h / 2 + tp.textSize * 0.35f, tp)
    }
}

/** A speech balloon as a background: a round body with a tail at the bottom left. */
class BalloonBg(private val d: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    override fun onBoundsChange(bounds: Rect) {
        val sw = 1.6f * d; val tail = 9 * d
        val l = bounds.left + sw; val t = bounds.top + sw; val r = bounds.right - sw; val b = bounds.bottom - sw - tail
        val rad = minOf(18 * d, (b - t) / 2)
        val body = Path().apply { addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW) }
        val tl = Path().apply { moveTo(l + 20 * d, b - 2 * d); lineTo(l + 12 * d, b + tail); lineTo(l + 34 * d, b - 2 * d); close() }
        path.reset(); path.op(body, tl, Path.Op.UNION)
    }
    override fun draw(canvas: Canvas) {
        p.style = Paint.Style.FILL; p.color = WHITE; canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.strokeJoin = Paint.Join.ROUND; p.color = INK; canvas.drawPath(path, p)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

internal fun MainActivity.comicNote(n: Note): View {
    val d = resources.displayMetrics.density
    val box = FrameLayout(this)
    val f = col()
    val no = (n.title.hashCode() and 0x7fffffff) % 900 + 100
    f.background = ComicPanel(d, PAPER, 3f, texture = true)
    f.setPadding(dp(14), dp(12), dp(18), dp(16))
    f.addView(capLabel("issue #$no"), lin(-2, -2))
    f.addView(TextView(this).apply {
        text = n.title; textSize = 23f; setTextColor(INK); typeface = Comic.title; letterSpacing = 0.02f
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }, lpm(6, 0).apply { rightMargin = dp(86) })
    val burn = isBurn(n)
    val total = Regex("(?m)^- \\[( |x|X)] ").findAll(n.text).count()
    val done = Regex("(?m)^- \\[[xX]] ").findAll(n.text).count()
    if (burn) f.addView(tv("[REDACTED] · this file self-destructs after reading", 13f, C.SUBTEXT), lpm(6, 0))
    else {
        val preview = previewOf(n.text)
        if (preview.isNotEmpty()) f.addView(TextView(this).apply {
            text = preview; textSize = 14f; setTextColor(INK); typeface = Comic.body; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
            background = BalloonBg(d)
            setPadding(dp(14), dp(8), dp(14), dp(8 + 9))
        }, lin(-2, -2).apply { setMargins(0, dp(8), dp(10), 0) })
        val pills = row()
        if (total > 0) pills.addView(pill("$done/$total done", C.GREEN), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (n.repeat != ' ' && has('r')) pills.addView(pill(if (n.repeat == 'd') "↻ daily" else "↻ weekly", C.AMBER), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (has('t')) {
            n.tags.take(3).forEach { pills.addView(pill("#$it", C.GEM), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) }) }
            if (n.tags.size > 3) pills.addView(pill("+${n.tags.size - 3}", C.TEXT_MUTED))
        }
        if (pills.childCount > 0) f.addView(pills, lpm(10, 0))
        if (total > 0 && done < total) f.addView(capLabel("to be continued…"), lin(-2, -2).apply { gravity = Gravity.END; setMargins(0, dp(10), 0, 0) })
    }
    box.addView(f, FrameLayout.LayoutParams(-1, -2))
    val stamp: Triple<String, Int, Int>? = when {
        burn -> Triple("TOP SECRET", RED, WHITE)
        n.pinned && has('p') -> Triple("COVER STORY!", YELLOW, RED_INK)
        total > 0 && done == total -> Triple("THE END", WHITE, INK)
        else -> null
    }
    if (stamp != null) box.addView(BurstLabel(this, stamp.first, stamp.second, stamp.third).apply { rotation = -8f },
        FrameLayout.LayoutParams(dp(100), dp(58), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(4), dp(8), 0) })
    val desc = listOfNotNull("Issue: ${n.title}", stamp?.first?.lowercase(), if (total > 0) "$done of $total done" else null).joinToString(", ")
    box.asButton(desc)
    box.onTap { openNote(n) }
    box.setOnLongClickListener { it.buzz(HapticFeedbackConstants.LONG_PRESS); noteActions(n); true }
    return box
}

/** The storage meter: POWER, in slanted cells, with a lightning bolt. Over 90% it reads OVERLOAD. */
class PowerMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f || h < 8f) return
        val f = frac.coerceIn(0f, 1f)
        p.typeface = Comic.title; p.textSize = h * 0.7f; p.color = INK; p.textSkewX = -0.12f
        val label = if (f > 0.9f) "OVERLOAD!" else "POWER"
        if (f > 0.9f) p.color = RED_INK
        canvas.drawText(label, 0f, h * 0.78f, p)
        p.textSkewX = 0f
        val l = p.measureText(label) + 8 * d; val r = w - 20 * d
        val cells = 16; val gap = 2.5f * d; val cw = (r - l - gap * (cells - 1)) / cells
        if (cw < 2f) return
        val lit = (f * cells + 0.5f).toInt().coerceIn(if (f > 0f) 1 else 0, cells)
        for (k in 0 until cells) {
            val x = l + k * (cw + gap); val sl = h * 0.2f
            path.reset(); path.moveTo(x + sl, h * 0.15f); path.lineTo(x + cw + sl, h * 0.15f); path.lineTo(x + cw, h * 0.85f); path.lineTo(x, h * 0.85f); path.close()
            val c = when { k >= lit -> WHITE; k >= cells * 0.9f -> RED; k >= cells * 0.75f -> ORANGE; else -> if (k % 2 == 0) BLUE else BLUE_LT }
            inked(canvas, p, path, c, 1.2f * d)
        }
        val bx = w - 9 * d
        path.reset(); path.moveTo(bx + 2 * d, h * 0.05f); path.lineTo(bx - 5 * d, h * 0.55f); path.lineTo(bx, h * 0.55f); path.lineTo(bx - 3 * d, h * 0.97f)
        path.lineTo(bx + 6 * d, h * 0.4f); path.lineTo(bx + 1 * d, h * 0.4f); path.close()
        inked(canvas, p, path, YELLOW, 1.2f * d)
    }
}

/** The hero flies past along the bottom, speed lines and all. Tap and he loops the loop. */
class FlyBy(ctx: Context) : Cruiser(ctx, "The hero flying by. Tap him to loop the loop.", 13f, 9f) {
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val dirn = dir()
        val cy = y + sin(t * 2f) * 3 * d
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = al(INK, 0.4f)
        for (k in 0..2) { p.strokeWidth = (if (k == 1) 2.2f else 1.2f) * d; val oy = (k - 1) * 5 * d; canvas.drawLine(x - dirn * 22 * d, cy + oy, x - dirn * (52 + k * 9) * d, cy + oy, p) }
        p.style = Paint.Style.FILL
        val loop = if (r >= 0f) r * 360f else 0f
        drawHero(canvas, p, path, x, cy, 0.42f * d, t, 1, dirn * 90f + loop * dirn)
        if (r in 0.1f..0.8f) sfx(canvas, tp, "ZOOM!", x, cy - 26 * d, 16 * d, YELLOW, -8f)
    }
}

// =================================================================== the game: Sky Patrol

/** Sound for the game, made in code. */
private object Bang {
    private const val SR = Synth.RATE
    val whoosh: FloatArray by lazy {
        val n = (SR * 0.55f).toInt(); val b = FloatArray(n); val rnd = java.util.Random(3); var lp = 0f
        for (i in 0 until n) { val f = i / n.toFloat(); val k = 0.02f + 0.35f * sin(f * PI.toFloat()); lp += ((rnd.nextFloat() * 2 - 1) - lp) * k; b[i] = lp * sin(f * PI.toFloat()) * 0.8f }
        b
    }
    val zap: FloatArray by lazy {
        val n = (SR * 0.25f).toInt(); val b = FloatArray(n); var ph = 0.0
        for (i in 0 until n) { val t = i.toDouble() / SR; ph += 2 * Math.PI * (900 - 2600 * t) / SR; b[i] = ((if (Math.sin(ph) > 0) 1.0 else -1.0) * Math.exp(-t * 12) * 0.25).toFloat() }
        b
    }
    val clang: FloatArray by lazy {
        val n = (SR * 0.6f).toInt(); val b = FloatArray(n)
        val fs = doubleArrayOf(311.0, 523.0, 741.0, 1047.0)
        for (i in 0 until n) { val t = i.toDouble() / SR; var v = 0.0; for ((k, f) in fs.withIndex()) v += Math.sin(2 * Math.PI * f * t) * Math.exp(-t * (6 + k * 3)) / (k + 1); b[i] = (v * 0.35).toFloat() }
        b
    }
}

class SkyPatrol(ctx: Context) : SoundView(ctx, 16L) {
    var onStart: (() -> Unit)? = null
    var onSave: ((Int) -> Unit)? = null
    var onCombo: ((Int) -> Unit)? = null
    var onBoss: ((Int) -> Unit)? = null
    var onDad: (() -> Unit)? = null
    var onTeam: (() -> Unit)? = null
    var onIssue: ((Int) -> Unit)? = null
    var onOver: ((Int) -> Unit)? = null
    var best = 0
    var musicOn = true
        set(v) { field = v; syncMusic() }

    private class Ent(val kind: Int, var x: Float, var y: Float, var vx: Float, var vy: Float) {
        var t = 0f; var state = 0; var st = 0f; var sub = 0; var r = 0f; var seed = 0; var fire = 0f
    }
    private class Fx(val text: String, val x: Float, val y: Float, val color: Int, val size: Float, val rot: Float, val burst: Boolean) { var age = 0f }
    private class Bit(var x: Float, var y: Float, var vx: Float, var vy: Float, val c: Int, val rot: Float) { var age = 0f }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private val ents = ArrayList<Ent>()
    private val born = ArrayList<Ent>()
    private val fxs = ArrayList<Fx>()
    private val bits = ArrayList<Bit>()
    private val smoke = ArrayList<FloatArray>()
    private var phase = 0
    private var phaseT = 0f
    private var issue = 1
    private var slamT = 0f
    private var slamColor = YELLOW
    private var spawnLeft = 0
    private var spawnT = 0f
    private var gap = 1f
    private var city = 100f
    private var score = 0
    private var combo = 0
    private var comboT = 0f
    private var bestCombo = 0
    private var saves = 0
    private var smashes = 0
    private var dumpsters = 0
    private var bosses = 0
    private var hx = 0f; private var hy = 0f; private var hvx = 0f; private var hvy = 0f
    private var tx = 0f; private var ty = 0f
    private var touching = false
    private var facing = 1f
    private var stunT = 0f; private var speedT = 0f; private var shieldT = 0f; private var teamT = 0f
    private var sx = 0f; private var sy = 0f
    private var dadX = -9f
    private var bossOn = false; private var bossKind = 0; private var bossX = 0f; private var bossY = 0f; private var bossT = 0f
    private val bossHp = IntArray(3); private val bossFlash = FloatArray(3)
    private var bossCd = 0f; private var bossDrop = 0f; private var bossLeaving = false
    private var shake = 0f
    private var meanwhile = ""
    private var teaser = ""
    private var bg: Bitmap? = null
    private var bgVariant = -1
    private val card by lazy { ComicPanel(resources.displayMetrics.density, PAPER, 3f) }
    private val d: Float get() = resources.displayMetrics.density
    private val ground: Float get() = height * 0.88f

    // ---- the music: a driving, heroic minor-key theme (i–VI–III–VII)
    private val chords = arrayOf(intArrayOf(57, 60, 64), intArrayOf(53, 57, 60), intArrayOf(55, 60, 64), intArrayOf(55, 59, 62))
    private val roots = intArrayOf(45, 41, 48, 43)
    private val tune = intArrayOf(69, 0, 72, 0, 76, 0, 74, 72, 74, 0, 76, 0, 79, 0, 76, 0, 77, 0, 76, 74, 72, 0, 74, 0, 76, 0, 0, 0, 71, 0, 72, 74)
    private val sounds = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
    private var seqSmp = 0L
    private var seqStep = 0
    private var seqNext = 0L
    private fun stab(n: Int) = sounds.getOrPut(n) { Sounds.keys(Sounds.midi(n), 0.3f) }
    private fun low(n: Int) = sounds.getOrPut(1000 + n) { Sounds.bass(Sounds.midi(n), 0.22f) }
    private fun lead(n: Int) = sounds.getOrPut(2000 + n) { Sounds.bell(Sounds.midi(n), 0.5f) }
    private fun beat(s: Int) {
        val bar = (s / 8) % 4; val b = s % 8
        synth.play(low(roots[bar] + (if (b % 2 == 1) 12 else 0)), 0.34f)
        if (b == 0 || b == 3 || b == 4) synth.play(Sounds.kick, 0.5f)
        if (b == 2 || b == 6) synth.play(Sounds.snare, 0.38f)
        synth.play(Sounds.hat, if (b % 2 == 0) 0.13f else 0.08f)
        if (b == 0 || b == 3) for ((k, n) in chords[bar].withIndex()) synth.play(stab(n), (if (b == 0) 0.12f else 0.09f) - k * 0.01f)
        if (bossOn && b == 0 && bar == 0) synth.play(Sounds.crash, 0.3f)
        val note = tune[s % tune.size]
        if (note > 0) synth.play(lead(note), 0.13f)
    }
    private val music: (FloatArray) -> Unit = { buf ->
        val stepLen = (60.0 / 144 / 2 * Synth.RATE).toLong()
        for (i in buf.indices) { if (seqSmp >= seqNext) { beat(seqStep); seqStep++; seqNext += stepLen }; seqSmp++ }
    }
    private fun warm() { for ((i, c) in chords.withIndex()) { for (n in c) stab(n); low(roots[i]); low(roots[i] + 12) }; for (n in tune) if (n > 0) lead(n); for (n in 79..91) lead(n); lead(60) }
    private fun syncMusic() { synth.gen = if (musicOn && phase == 1) music else null }
    override fun resumed() { syncMusic() }

    init {
        isClickable = true
        contentDescription = "Sky Patrol. Drag to fly. Catch the people falling, smash the meteors and drones, and keep the city standing."
    }

    fun start() {
        warm()
        ents.clear(); fxs.clear(); bits.clear(); smoke.clear()
        city = 100f; score = 0; combo = 0; comboT = 0f; bestCombo = 0; saves = 0; smashes = 0; dumpsters = 0; bosses = 0
        stunT = 0f; speedT = 0f; shieldT = 0f; teamT = 0f; dadX = -9f
        hx = width / 2f; hy = height * 0.55f; hvx = 0f; hvy = 0f; tx = hx; ty = hy; touching = false
        issue = 1; phase = 1; phaseT = 0f
        setupIssue(); onStart?.invoke(); syncMusic()
    }

    private fun setupIssue() {
        spawnLeft = 7 + issue * 3
        gap = maxOf(0.42f, 1.15f - issue * 0.07f)
        spawnT = 0.4f
        slamT = 2f; slamColor = SLAM[(issue - 1) % SLAM.size]
        bossOn = issue % 3 == 0
        if (bossOn) {
            bossKind = (issue / 3 - 1) % 3; bossT = 0f; bossX = width / 2f; bossY = -160 * d
            for (k in 0..2) { bossHp[k] = 3; bossFlash[k] = 0f }
            bossCd = 0f; bossDrop = 3f; bossLeaving = false
        }
        onIssue?.invoke(issue)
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
                    else -> { touching = true; aim(e.x, e.y) }
                }
            }
            MotionEvent.ACTION_MOVE -> if (phase == 1) aim(e.x, e.y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { touching = false; parent?.requestDisallowInterceptTouchEvent(false) }
        }
        return true
    }

    private fun aim(x: Float, y: Float) { tx = x.coerceIn(20 * d, width - 20 * d); ty = (y - 56 * d).coerceIn(56 * d, ground - 30 * d) }

    private fun fx(text: String, x: Float, y: Float, color: Int, size: Float, burst: Boolean) {
        fxs.add(Fx(text, x.coerceIn(40 * d, width - 40 * d), y.coerceIn(60 * d, height - 30 * d), color, size, (rnd.nextFloat() - 0.5f) * 20f, burst))
    }

    private fun debris(x: Float, y: Float, c: Int, n: Int) {
        repeat(n) { val a = rnd.nextFloat() * 6.28f; val v = (80 + rnd.nextFloat() * 200) * d; bits.add(Bit(x, y, cos(a) * v, sin(a) * v - 80 * d, c, rnd.nextFloat() * 360f)) }
    }

    private fun bump() {
        combo = if (comboT > 0f) combo + 1 else 1
        comboT = 2.2f
        if (combo > bestCombo) bestCombo = combo
        if (combo == 5 || combo % 10 == 0) fx("x$combo COMBO!", width / 2f, height * 0.26f, RED, 26 * d, false)
        if (combo >= 10) onCombo?.invoke(combo)
    }
    private val mult: Int get() = 1 + combo / 4

    private fun hurt(amount: Float) {
        city -= amount; combo = 0; comboT = 0f
        if (city <= 0f) { city = 0f; over() }
    }

    private fun over() {
        phase = 3; phaseT = 0f
        if (score > best) best = score
        teaser = Issue.TEASERS.random()
        syncMusic(); onOver?.invoke(score)
        synth.play(Sounds.crash, 0.5f)
    }

    private fun save(e: Ent) {
        e.state = 1; saves++; bump()
        score += 100 * mult
        fx(listOf("SAVED!", "GOTCHA!", "CAUGHT!", "SAFE!").random(), e.x, e.y - 20 * d, GREEN, 22 * d, true)
        synth.play(lead(79 + minOf(combo, 12)), 0.5f)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onSave?.invoke(saves)
    }

    private fun smash(e: Ent, base: Int, word: String) {
        smashes++; bump()
        score += base * mult
        fx(word, e.x, e.y, YELLOW, 28 * d, true)
        debris(e.x, e.y, if (e.kind == K_DRONE) argb(0xFFB8C0CC) else argb(0xFF7D6B5D), 7)
        synth.play(Sounds.kick, 0.7f); synth.play(Sounds.snare, 0.5f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    private fun power(e: Ent) {
        when (e.sub) {
            0 -> { speedT = 8f; fx("SUPER SPEED!", e.x, e.y, YELLOW, 22 * d, false); synth.play(Bang.whoosh, 0.6f) }
            1 -> { shieldT = 7f; fx("FORCE FIELD!", e.x, e.y, CYAN, 22 * d, false) }
            2 -> { teamT = 9f; sx = hx - 30 * d; sy = hy; fx("TEAM-UP!", e.x, e.y, MAGENTA, 22 * d, false); onTeam?.invoke() }
            else -> {
                dadX = -0.15f
                for (h in ents) if (h.kind == K_ROCK || h.kind == K_DRONE || h.kind == K_BOLT) { h.state = 9; h.st = ((h.x / width) + 0.15f) / 1.5f }
                if (bossOn && !bossLeaving) { val k = bossHp.indexOfFirst { it > 0 }; if (k >= 0) { bossHp[k] = 0; bossFlash[k] = 0.5f } }
                fx("DAD'S HERE.", width / 2f, height * 0.4f, GREEN, 30 * d, true)
                fx("don't make it weird", width / 2f, height * 0.4f + 34 * d, WHITE, 14 * d, false)
                synth.play(Bang.whoosh, 0.8f); onDad?.invoke()
            }
        }
        synth.play(lead(84), 0.4f); synth.play(lead(88), 0.35f); synth.play(lead(91), 0.3f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    private fun spawn() {
        spawnLeft--
        val w = width.toFloat()
        val r = rnd.nextFloat()
        val kind = when { issue >= 2 && r < 0.18f -> K_DRONE; r < (if (issue == 1) 0.62f else 0.6f) -> K_CIV; else -> K_ROCK }
        val e = when (kind) {
            K_CIV -> Ent(K_CIV, 30 * d + rnd.nextFloat() * (w - 60 * d), -30 * d, 0f, (68 + issue * 9) * d * (0.85f + rnd.nextFloat() * 0.3f))
            K_DRONE -> { val ltr = rnd.nextBoolean(); Ent(K_DRONE, if (ltr) -30 * d else w + 30 * d, height * (0.14f + rnd.nextFloat() * 0.26f), (if (ltr) 1 else -1) * (70 + issue * 5) * d, 0f).apply { fire = 1.2f } }
            else -> Ent(K_ROCK, rnd.nextFloat() * w, -30 * d, (rnd.nextFloat() - 0.5f) * 120 * d, (120 + issue * 12) * d * (0.85f + rnd.nextFloat() * 0.35f)).apply { this.r = (13 + rnd.nextFloat() * 9) * d }
        }
        e.seed = rnd.nextInt(1000)
        ents.add(e)
        if (rnd.nextFloat() < 0.1f) {
            val q = rnd.nextFloat()
            ents.add(Ent(K_POWER, 30 * d + rnd.nextFloat() * (w - 60 * d), -20 * d, 0f, 70 * d).apply { sub = when { q < 0.3f -> 0; q < 0.6f -> 1; q < 0.85f -> 2; else -> 3 }; seed = rnd.nextInt(1000) })
        }
    }

    override fun tick(s: Float) {
        phaseT += s
        if (shake > 0f) shake -= s
        val fi = fxs.iterator(); while (fi.hasNext()) { val q = fi.next(); q.age += s; if (q.age > 1f) fi.remove() }
        val bi = bits.iterator(); while (bi.hasNext()) { val q = bi.next(); q.age += s; q.x += q.vx * s; q.y += q.vy * s; q.vy += 600 * d * s; if (q.age > 1.2f) bi.remove() }
        for (k in smoke) k[1] += s
        when (phase) {
            1 -> play(s)
            2 -> if (phaseT > 3f) { issue++; phase = 1; phaseT = 0f; setupIssue(); syncMusic() }
        }
        invalidate()
    }

    private fun play(s: Float) {
        // the hero
        if (stunT > 0f) stunT -= s
        if (speedT > 0f) speedT -= s
        if (shieldT > 0f) shieldT -= s
        if (teamT > 0f) teamT -= s
        if (comboT > 0f) { comboT -= s; if (comboT <= 0f) combo = 0 }
        val maxV = 760 * d * (if (speedT > 0f) 1.6f else 1f)
        if (touching && stunT <= 0f) {
            var dvx = (tx - hx) * 12f; var dvy = (ty - hy) * 12f
            val m = hypot(dvx, dvy); if (m > maxV) { dvx *= maxV / m; dvy *= maxV / m }
            val k = minOf(1f, s * 14f); hvx += (dvx - hvx) * k; hvy += (dvy - hvy) * k
        } else { val k = minOf(1f, s * 4f); hvx -= hvx * k; hvy -= hvy * k }
        hx = (hx + hvx * s).coerceIn(20 * d, width - 20 * d); hy = (hy + hvy * s).coerceIn(50 * d, ground - 30 * d)
        if (abs(hvx) > 40 * d) facing = if (hvx > 0) 1f else -1f
        if (slamT > 0f) { slamT -= s; return }
        // the sidekick chases the nearest thing
        if (teamT > 0f) {
            var best: Ent? = null; var bd = Float.MAX_VALUE
            for (e in ents) if ((e.kind == K_CIV && e.state == 0) || (e.kind == K_ROCK && e.state == 0)) { val dd = hypot(e.x - sx, e.y - sy); if (dd < bd) { bd = dd; best = e } }
            val gx = best?.x ?: (hx - 30 * d); val gy = best?.y ?: hy
            val dx = gx - sx; val dy = gy - sy; val m = hypot(dx, dy)
            if (m > 1f) { val v = minOf(m * 6f, 520 * d); sx += dx / m * v * s; sy += dy / m * v * s }
        }
        if (dadX > -5f) { dadX += s * 1.5f; if (dadX > 1.4f) dadX = -9f }
        // spawning, and the boss
        if (spawnLeft > 0) { spawnT -= s; if (spawnT <= 0f) { spawn(); spawnT = gap * (0.7f + rnd.nextFloat() * 0.6f) * (if (bossOn) 1.7f else 1f) } }
        if (bossOn) boss(s)
        // everything else
        val ei = ents.iterator()
        while (ei.hasNext()) {
            val e = ei.next()
            e.t += s
            if (e.state == 9) { e.st -= s; if (e.st <= 0f) { smash(e, 30, "FWOOSH!"); ei.remove() }; continue }
            val hitR = 22 * d
            val nearHero = hypot(e.x - hx, e.y - hy)
            val nearSide = if (teamT > 0f) hypot(e.x - sx, e.y - sy) else Float.MAX_VALUE
            when (e.kind) {
                K_CIV -> {
                    if (e.state == 0) {
                        e.y += e.vy * s; e.x += sin(e.t * 2f + e.seed) * 22 * d * s
                        if (nearHero < hitR + 16 * d || nearSide < 30 * d) save(e)
                        else if (e.y > ground - 12 * d) {
                            dumpsters++; hurt(10f)
                            fx("OOF!", e.x, ground - 30 * d, ORANGE, 24 * d, true)
                            fx("(they're fine. they're mad.)", e.x, ground - 4 * d, WHITE, 11 * d, false)
                            synth.play(Bang.clang, 0.5f)
                            ei.remove(); continue
                        }
                    } else {
                        e.y += 42 * d * s; e.x += sin(e.t * 1.5f) * 18 * d * s
                        if (e.y > ground - 8 * d) { if (rnd.nextFloat() < 0.4f) fx("THANKS!", e.x, ground - 40 * d, WHITE, 13 * d, false); ei.remove(); continue }
                    }
                }
                K_ROCK -> {
                    e.x += e.vx * s; e.y += e.vy * s
                    if (nearHero < hitR + e.r || nearSide < 18 * d + e.r) { smash(e, 60, listOf("KRAK!", "POW!", "WHAM!", "SMASH!", "KA-THOOM!").random()); ei.remove(); continue }
                    if (shieldT > 0f && e.y > ground - 96 * d) { score += 10; fx("BONK!", e.x, e.y, CYAN, 22 * d, true); debris(e.x, e.y, argb(0xFF7D6B5D), 4); ei.remove(); continue }
                    if (e.y > ground - 6 * d) {
                        hurt(15f); shake = 0.5f
                        fx("KA-BOOM!", e.x, ground - 40 * d, ORANGE, 34 * d, true)
                        smoke.add(floatArrayOf(e.x, 0f))
                        synth.play(Sounds.kick, 0.9f); synth.play(Sounds.crash, 0.45f)
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        ei.remove(); continue
                    }
                }
                K_DRONE -> {
                    e.x += e.vx * s; e.y += sin(e.t * 3f) * 20 * d * s
                    e.fire -= s
                    if (e.fire <= 0f) { born.add(Ent(K_BOLT, e.x, e.y + 10 * d, 0f, 230 * d)); e.fire = 2.2f + rnd.nextFloat(); synth.play(Bang.zap, 0.25f) }
                    if (nearHero < hitR + 20 * d || nearSide < 34 * d) { smash(e, 80, "CLANG!"); ei.remove(); continue }
                    if (e.x < -50 * d || e.x > width + 50 * d) { ei.remove(); continue }
                }
                K_BOLT -> {
                    e.y += e.vy * s
                    if (nearHero < hitR + 6 * d && stunT <= 0f) {
                        stunT = 0.9f; combo = 0; comboT = 0f
                        fx("ZZZT!", hx, hy - 30 * d, CYAN, 24 * d, true); synth.play(Bang.zap, 0.6f)
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        ei.remove(); continue
                    }
                    if (shieldT > 0f && e.y > ground - 96 * d) { ei.remove(); continue }
                    if (e.y > ground - 4 * d) { hurt(4f); fx("zap", e.x, ground - 14 * d, CYAN, 13 * d, false); ei.remove(); continue }
                }
                K_POWER -> {
                    e.y += e.vy * s; e.x += sin(e.t * 2.5f) * 26 * d * s
                    if (nearHero < hitR + 18 * d) { power(e); ei.remove(); continue }
                    if (e.y > ground) { ei.remove(); continue }
                }
            }
            if (phase != 1) return
        }
        if (born.isNotEmpty()) { ents.addAll(born); born.clear() }
        if (phase != 1) return
        // end of the issue
        if (spawnLeft == 0 && !bossOn && ents.none { e -> e.kind == K_ROCK || e.kind == K_DRONE || (e.kind == K_CIV && e.state == 0) }) {
            phase = 2; phaseT = 0f
            meanwhile = Issue.MEANWHILE.random()
            city = minOf(100f, city + 20f); smoke.clear(); ents.clear()
            syncMusic(); synth.play(Bang.whoosh, 0.5f)
        }
    }

    private fun coreAt(k: Int): Pair<Float, Float> {
        val u = bossU()
        val oy = when (bossKind) { 1 -> if (k == 1) 22 * u else 14 * u; 2 -> 15 * u; else -> 6 * u }
        return (bossX + (k - 1) * 26 * u) to (bossY + oy)
    }
    private fun bossU() = minOf(width / 150f, 1.25f * d)

    private fun boss(s: Float) {
        bossT += s
        for (k in 0..2) if (bossFlash[k] > 0f) bossFlash[k] -= s
        if (bossLeaving) {
            bossY -= 150 * d * s; bossX += sin(bossT * 9f) * 60 * d * s
            if (bossY < -220 * d) bossOn = false
            return
        }
        bossY += (height * 0.2f - bossY) * minOf(1f, s * 1.6f)
        bossX = width / 2f + sin(bossT * 0.6f) * width * 0.2f
        if (bossCd > 0f) bossCd -= s
        if (bossCd <= 0f) for (k in 0..2) {
            if (bossHp[k] <= 0) continue
            val (cx, cy) = coreAt(k)
            if (hypot(hx - cx, hy - cy) < 26 * d || (teamT > 0f && hypot(sx - cx, sy - cy) < 22 * d)) {
                bossHp[k]--; bossFlash[k] = 0.25f; bossCd = 0.35f; bump(); score += 150 * mult; shake = 0.25f
                fx(if (bossHp[k] == 0) "KRAKOOM!" else listOf("POW!", "BAM!", "WHAM!").random(), cx, cy - 20 * d, if (bossHp[k] == 0) ORANGE else YELLOW, (if (bossHp[k] == 0) 32 else 26) * d, true)
                debris(cx, cy, argb(0xFF8A96A8), if (bossHp[k] == 0) 10 else 4)
                synth.play(Sounds.kick, 0.8f); synth.play(lead(60), 0.4f)
                performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                break
            }
        }
        if (bossHp.all { it <= 0 }) {
            bossLeaving = true; bosses++; score += 1500
            fx("KA-BLAMMO!", bossX, bossY, ORANGE, 40 * d, true)
            fx("I'LL BE BACK… NEXT ISSUE!", bossX, bossY + 46 * d, WHITE, 14 * d, false)
            synth.play(Sounds.crash, 0.7f); synth.play(Sounds.kick, 1f)
            onBoss?.invoke(bosses)
            return
        }
        bossDrop -= s
        if (bossDrop <= 0f && bossY > 0f) {
            bossDrop = maxOf(1.1f, 2.4f - issue * 0.08f)
            if (rnd.nextBoolean()) born.add(Ent(K_ROCK, bossX + (rnd.nextFloat() - 0.5f) * 60 * d, bossY + 40 * d, (rnd.nextFloat() - 0.5f) * 80 * d, (140 + issue * 8) * d).apply { this.r = 15 * d; seed = rnd.nextInt(1000) })
            else { born.add(Ent(K_BOLT, bossX - 30 * d, bossY + 40 * d, 0f, 240 * d)); born.add(Ent(K_BOLT, bossX + 30 * d, bossY + 40 * d, 0f, 240 * d)); synth.play(Bang.zap, 0.3f) }
            if (spawnLeft == 0 && rnd.nextFloat() < 0.5f) born.add(Ent(K_CIV, 30 * d + rnd.nextFloat() * (width - 60 * d), -30 * d, 0f, (70 + issue * 8) * d).apply { seed = rnd.nextInt(1000) })
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null; if (phase == 0) { hx = w / 2f; hy = h * 0.55f } }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w < 60f || h < 60f) return
        val variant = (issue - 1) % 4
        if (bg == null || bgVariant != variant) { bg = cityScene(width, height, d, variant, ground); bgVariant = variant }
        canvas.save()
        if (shake > 0f) canvas.translate(sin(phaseT * 90f) * 7 * d * shake, cos(phaseT * 70f) * 3 * d * shake)
        canvas.drawBitmap(bg!!, 0f, 0f, null)
        // smoke from impacts
        for (k in smoke) {
            val x = k[0]; val age = k[1]
            for (j in 0 until 5) {
                val f = ((age * 0.35f + j * 0.2f) % 1f); val y = ground - f * 110 * d; val r = (8 + f * 18) * d
                p.color = al(0xFF4A4A52, 0.55f * (1f - f)); canvas.drawCircle(x + sin(age + j) * 8 * d, y, r, p)
            }
            p.color = al(ORANGE, 0.7f + 0.3f * sin(age * 12f)); canvas.drawCircle(x, ground - 3 * d, 5 * d, p)
        }
        if (shieldT > 0f) {
            val a = if (shieldT < 1.5f) (if (((shieldT * 8f).toInt() % 2) == 0) 0.5f else 0.15f) else 0.5f
            val rect = RectF(-0.1f * w, ground - 110 * d, 1.1f * w, ground + 110 * d)
            p.shader = dots(d, al(CYAN, a), 5f, 1.4f); canvas.drawArc(rect, 180f, 180f, true, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * d; p.color = al(CYAN, a + 0.3f); canvas.drawArc(rect, 180f, 180f, false, p); p.style = Paint.Style.FILL
        }
        if (bossOn) drawBossNow(canvas)
        for (e in ents) drawEnt(canvas, e)
        if (dadX > -5f) {
            val x = dadX * w; val y = h * 0.32f
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = al(WHITE, 0.8f)
            for (j in 0 until 6) { p.strokeWidth = (if (j % 2 == 0) 3f else 1.5f) * d; canvas.drawLine(x - 30 * d, y + (j - 3) * 9 * d, x - (160 + j * 17) * d, y + (j - 3) * 9 * d, p) }
            p.style = Paint.Style.FILL
            drawDad(canvas, p, path, x, y, 1.1f * d, phaseT, true, 90f)
        }
        if (teamT > 0f) drawSidekick(canvas, p, path, sx, sy, 1.1f * d, phaseT, if (hvx >= 0) 1f else -1f)
        // the hero
        val sp = hypot(hvx, hvy)
        if (sp > 150 * d) {
            val a = atan2(hvy, hvx)
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = al(WHITE, 0.6f)
            for (j in 0 until 5) { val off = (j - 2) * 5 * d; p.strokeWidth = (if (j == 2) 2.5f else 1.3f) * d
                val nx = -sin(a) * off; val ny = cos(a) * off
                canvas.drawLine(hx - cos(a) * 26 * d + nx, hy - sin(a) * 26 * d + ny, hx - cos(a) * (60 + j * 9) * d + nx, hy - sin(a) * (60 + j * 9) * d + ny, p) }
            p.style = Paint.Style.FILL
            if (speedT > 0f) for (j in 1..3) { p.color = al(Costume.cur.body, 0.35f - j * 0.08f); canvas.drawCircle(hx - hvx * j * 0.03f, hy - hvy * j * 0.03f, 13 * d, p) }
            drawHero(canvas, p, path, hx, hy, 0.95f * d, phaseT, 1, Math.toDegrees(a.toDouble()).toFloat() + 90f)
        } else drawHero(canvas, p, path, hx, hy + sin(phaseT * 3f) * 2 * d, 0.95f * d, phaseT, 0, 0f, facing)
        if (stunT > 0f) for (j in 0..2) {
            val a = phaseT * 6f + j * 2.1f
            burst(canvas, p, path, hx + cos(a) * 18 * d, hy - 46 * d + sin(a) * 5 * d, 4 * d, 4 * d, YELLOW, j, 1f * d, 5)
        }
        for (q in bits) {
            val a = (1f - q.age / 1.2f).coerceIn(0f, 1f)
            canvas.save(); canvas.rotate(q.rot + q.age * 400f, q.x, q.y)
            p.color = al(q.c, a); canvas.drawRect(q.x - 3 * d, q.y - 3 * d, q.x + 3 * d, q.y + 3 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(INK, a); canvas.drawRect(q.x - 3 * d, q.y - 3 * d, q.x + 3 * d, q.y + 3 * d, p); p.style = Paint.Style.FILL
            canvas.restore()
        }
        for (q in fxs) {
            val k = q.age
            val sc = if (k < 0.12f) 0.4f + k / 0.12f * 0.75f else 1.15f - minOf(0.15f, (k - 0.12f))
            val a = if (k > 0.75f) (1f - (k - 0.75f) / 0.25f) else 1f
            canvas.save(); canvas.scale(sc, sc, q.x, q.y)
            if (q.burst) burst(canvas, p, path, q.x, q.y - q.size * 0.32f, q.size * 1.5f, q.size * 0.95f, al(WHITE, a), q.text.hashCode(), 1.6f * d)
            sfx(canvas, tp, q.text, q.x, q.y, q.size, al(q.color, a), q.rot)
            canvas.restore()
        }
        canvas.restore()
        hud(canvas, w)
        if (phase == 1 && slamT > 0f) slamCard(canvas, w, h)
        when (phase) { 0 -> titleCard(canvas, w, h); 2 -> meanwhileCard(canvas, w, h); 3 -> overCard(canvas, w, h) }
        // the panel border
        p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = INK; canvas.drawRect(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d, p); p.style = Paint.Style.FILL
    }

    private fun drawEnt(canvas: Canvas, e: Ent) {
        if (e.state == 9 && ((e.t * 20f).toInt() % 2 == 0)) { p.color = al(WHITE, 0.7f); canvas.drawCircle(e.x, e.y, 22 * d, p) }
        when (e.kind) {
            K_CIV -> {
                drawCivilian(canvas, p, path, e.x, e.y, 1.15f * d, e.t, e.seed, e.state == 1)
                if (e.state == 0 && e.t < 1.4f) balloon(canvas, p, path, tp, "HELP!", e.x + 26 * d, e.y - 44 * d, 70 * d, e.x + 6 * d, e.y - 16 * d, d, 10f)
            }
            K_ROCK -> drawRock(canvas, p, path, e.x, e.y, e.r, e.vx, e.vy, e.t, e.seed, d)
            K_DRONE -> drawDrone(canvas, p, path, e.x, e.y, 1.05f * d, e.t, if (e.fire < 0.5f) 1f - e.fire / 0.5f else 0f)
            K_BOLT -> {
                p.color = al(RED, 0.4f); canvas.drawRoundRect(e.x - 5 * d, e.y - 14 * d, e.x + 5 * d, e.y + 6 * d, 5 * d, 5 * d, p)
                p.color = RED; canvas.drawRoundRect(e.x - 2.5f * d, e.y - 11 * d, e.x + 2.5f * d, e.y + 4 * d, 3 * d, 3 * d, p)
                p.color = WHITE; canvas.drawRoundRect(e.x - 1 * d, e.y - 9 * d, e.x + 1 * d, e.y + 2 * d, 1 * d, 1 * d, p)
            }
            K_POWER -> {
                val c = intArrayOf(YELLOW, CYAN, MAGENTA, GREEN)[e.sub]
                val pulse = 1f + 0.12f * sin(e.t * 8f)
                burst(canvas, p, path, e.x, e.y, 24 * d * pulse, 24 * d * pulse, al(c, 0.55f), e.seed, 1f * d, 10)
                path.reset(); path.addCircle(e.x, e.y, 15 * d, Path.Direction.CW); inked(canvas, p, path, WHITE, 1.8f * d)
                when (e.sub) {
                    0 -> emblem(canvas, p, path, 1, e.x, e.y, 9 * d, YELLOW, 1.2f * d)
                    1 -> emblem(canvas, p, path, 2, e.x, e.y, 9 * d, CYAN, 1.2f * d)
                    2 -> drawSidekick(canvas, p, path, e.x - 2 * d, e.y + 4 * d, 0.75f * d, e.t, 1f)
                    else -> { path.reset(); path.moveTo(e.x, e.y - 2 * d)
                        path.cubicTo(e.x - 3 * d, e.y - 3 * d, e.x - 8 * d, e.y - 2 * d, e.x - 10 * d, e.y + 3 * d); path.cubicTo(e.x - 6 * d, e.y + 2 * d, e.x - 3 * d, e.y + 3 * d, e.x, e.y + 1 * d)
                        path.cubicTo(e.x + 3 * d, e.y + 3 * d, e.x + 6 * d, e.y + 2 * d, e.x + 10 * d, e.y + 3 * d); path.cubicTo(e.x + 8 * d, e.y - 2 * d, e.x + 3 * d, e.y - 3 * d, e.x, e.y - 2 * d); path.close()
                        inked(canvas, p, path, argb(0xFF3A2414), 1f * d) }
                }
                val label = arrayOf("SPEED", "SHIELD", "TEAM-UP", "DAD")[e.sub]
                tp.typeface = Comic.title; tp.textSize = 12 * d; tp.textAlign = Paint.Align.CENTER
                tp.style = Paint.Style.STROKE; tp.strokeWidth = 3 * d; tp.color = INK; canvas.drawText(label, e.x, e.y + 29 * d, tp)
                tp.style = Paint.Style.FILL; tp.color = WHITE; canvas.drawText(label, e.x, e.y + 29 * d, tp); tp.textAlign = Paint.Align.LEFT
            }
        }
    }

    private fun drawBossNow(canvas: Canvas) {
        val u = bossU(); val x = bossX; val y = bossY
        val sw = 2f * d
        canvas.save()
        if (bossLeaving) canvas.rotate(sin(bossT * 8f) * 10f, x, y)
        when (bossKind) {
            0 -> {
                // MECHA-LANDLORD: a robot in a necktie
                p.color = al(ORANGE, 0.8f); canvas.drawOval(x - 14 * u, y + 30 * u, x - 4 * u, y + 52 * u + sin(bossT * 30f) * 4 * u, p); canvas.drawOval(x + 4 * u, y + 30 * u, x + 14 * u, y + 52 * u + cos(bossT * 30f) * 4 * u, p)
                for (sxx in floatArrayOf(-1f, 1f)) {
                    path.reset(); path.moveTo(x + sxx * 44 * u, y - 18 * u); path.lineTo(x + sxx * 60 * u, y + 8 * u + sin(bossT * 2f) * 6 * u); path.lineTo(x + sxx * 54 * u, y + 30 * u)
                    limb(canvas, p, path, 9 * u, argb(0xFF6E7A8C), sw)
                    path.reset(); path.addCircle(x + sxx * 54 * u, y + 34 * u, 7 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF5A6272), sw)
                }
                path.reset(); path.addRoundRect(x - 46 * u, y - 30 * u, x + 46 * u, y + 32 * u, 10 * u, 10 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF8A96A8), sw)
                p.color = argb(0xFF6E7A8C); for (k in 0 until 6) { canvas.drawCircle(x - 40 * u + k * 16 * u, y - 25 * u, 1.6f * u, p); canvas.drawCircle(x - 40 * u + k * 16 * u, y + 27 * u, 1.6f * u, p) }
                path.reset(); path.moveTo(x - 4 * u, y - 30 * u); path.lineTo(x + 4 * u, y - 30 * u); path.lineTo(x + 6 * u, y - 10 * u); path.lineTo(x, y - 4 * u); path.lineTo(x - 6 * u, y - 10 * u); path.close(); inked(canvas, p, path, RED, sw * 0.8f)
                path.reset(); path.addRoundRect(x - 24 * u, y - 60 * u, x + 24 * u, y - 30 * u, 6 * u, 6 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF9AA6B8), sw)
                path.reset(); path.addRoundRect(x - 18 * u, y - 52 * u, x + 18 * u, y - 42 * u, 4 * u, 4 * u, Path.Direction.CW); inked(canvas, p, path, RED, sw * 0.8f)
                p.color = al(WHITE, 0.7f); canvas.drawRect(x - 14 * u + ((bossT * 20f) % 24f) * u, y - 50 * u, x - 10 * u + ((bossT * 20f) % 24f) * u, y - 44 * u, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawLine(x, y - 60 * u, x, y - 72 * u, p); p.style = Paint.Style.FILL
                p.color = if (((bossT * 3f).toInt() % 2) == 0) RED else YELLOW; canvas.drawCircle(x, y - 74 * u, 3.5f * u, p)
            }
            1 -> {
                // THE PIGEON KING: an enormous pigeon in a crown
                val flap = sin(bossT * 6f)
                for (sxx in floatArrayOf(-1f, 1f)) {
                    path.reset(); path.moveTo(x + sxx * 20 * u, y - 10 * u); path.quadTo(x + sxx * 70 * u, y - 40 * u + flap * 18 * u, x + sxx * 78 * u, y + 4 * u + flap * 10 * u)
                    path.quadTo(x + sxx * 50 * u, y + 6 * u, x + sxx * 20 * u, y + 10 * u); path.close(); inked(canvas, p, path, argb(0xFF7A808E), sw)
                    p.color = argb(0xFF4A4F5A); canvas.drawRect(x + minOf(sxx * 55 * u, sxx * 70 * u), y - 2 * u + flap * 6 * u, x + maxOf(sxx * 55 * u, sxx * 70 * u), y + 2 * u + flap * 6 * u, p)
                }
                path.reset(); path.addOval(x - 46 * u, y - 24 * u, x + 46 * u, y + 36 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF8D93A0), sw)
                p.shader = LinearGradient(x - 20 * u, y - 30 * u, x + 20 * u, y - 10 * u, argb(0xFF3FAE7A), argb(0xFF8A4FB8), Shader.TileMode.CLAMP)
                canvas.drawOval(x - 22 * u, y - 34 * u, x + 22 * u, y - 8 * u, p); p.shader = null
                path.reset(); path.addCircle(x, y - 40 * u, 16 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF8D93A0), sw)
                path.reset(); path.moveTo(x - 4 * u, y - 36 * u); path.lineTo(x + 4 * u, y - 36 * u); path.lineTo(x, y - 26 * u); path.close(); inked(canvas, p, path, argb(0xFFE8B830), sw * 0.7f)
                for (sxx in floatArrayOf(-1f, 1f)) { path.reset(); path.addCircle(x + sxx * 7 * u, y - 43 * u, 4 * u, Path.Direction.CW); inked(canvas, p, path, ORANGE, sw * 0.7f); p.color = INK; canvas.drawCircle(x + sxx * 7 * u, y - 43 * u, 1.8f * u, p) }
                path.reset(); path.moveTo(x - 12 * u, y - 52 * u); path.lineTo(x - 14 * u, y - 68 * u); path.lineTo(x - 6 * u, y - 60 * u); path.lineTo(x, y - 70 * u); path.lineTo(x + 6 * u, y - 60 * u); path.lineTo(x + 14 * u, y - 68 * u); path.lineTo(x + 12 * u, y - 52 * u); path.close()
                inked(canvas, p, path, YELLOW, sw * 0.8f)
            }
            else -> {
                // PROFESSOR OVERDUE: a brain in a jar on a library cart, with rockets
                p.color = al(ORANGE, 0.8f); for (k in -1..1) canvas.drawOval(x + k * 24 * u - 5 * u, y + 30 * u, x + k * 24 * u + 5 * u, y + 46 * u + sin(bossT * 30f + k) * 4 * u, p)
                path.reset(); path.addRoundRect(x - 44 * u, y + 2 * u, x + 44 * u, y + 30 * u, 6 * u, 6 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF5A4A6A), sw)
                p.color = argb(0xFF8A6A3A); for (k in 0 until 7) canvas.drawRect(x - 40 * u + k * 12 * u, y + 24 * u, x - 32 * u + k * 12 * u, y + 29 * u, p)
                path.reset(); path.addCircle(x, y - 24 * u, 32 * u, Path.Direction.CW); p.color = al(0xFFBFE8F2, 0.55f); canvas.drawPath(path, p)
                path.reset(); path.addOval(x - 22 * u, y - 40 * u, x + 22 * u, y - 6 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF29AB0), sw * 0.8f)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.6f; p.color = argb(0xFFB85A78)
                canvas.drawLine(x, y - 38 * u, x, y - 8 * u, p)
                for (k in 0..2) { canvas.drawArc(x - 18 * u, y - 34 * u + k * 8 * u, x - 2 * u, y - 24 * u + k * 8 * u, 200f, 140f, false, p); canvas.drawArc(x + 2 * u, y - 34 * u + k * 8 * u, x + 18 * u, y - 24 * u + k * 8 * u, 200f, 140f, false, p) }
                p.strokeWidth = sw; p.color = INK; canvas.drawCircle(x, y - 24 * u, 32 * u, p)
                p.color = al(WHITE, 0.8f); p.strokeWidth = 3 * u; canvas.drawArc(x - 26 * u, y - 50 * u, x + 10 * u, y - 14 * u, 200f, 50f, false, p)
                p.style = Paint.Style.FILL
                path.reset(); path.addRoundRect(x - 34 * u, y - 4 * u, x + 34 * u, y + 4 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF9AA6B8), sw * 0.8f)
            }
        }
        for (k in 0..2) {
            val (cx, cy) = coreAt(k)
            val r = 9 * u
            if (bossHp[k] > 0) {
                p.color = al(CYAN, 0.35f + 0.2f * sin(bossT * 6f + k)); canvas.drawCircle(cx, cy, r * 1.6f, p)
                path.reset(); path.addCircle(cx, cy, r, Path.Direction.CW); inked(canvas, p, path, if (bossFlash[k] > 0f) WHITE else argb(0xFF9FF0FF), sw * 0.8f)
                p.color = YELLOW; for (j in 0 until bossHp[k]) canvas.drawCircle(cx + (j - 1) * 4.5f * u, cy + r + 5 * u, 1.8f * u, p)
            } else {
                path.reset(); path.addCircle(cx, cy, r, Path.Direction.CW); inked(canvas, p, path, argb(0xFF3A3A42), sw * 0.8f)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = argb(0xFF8A8A92)
                canvas.drawLine(cx - r * 0.6f, cy - r * 0.3f, cx + r * 0.2f, cy + r * 0.5f, p); canvas.drawLine(cx + r * 0.1f, cy - r * 0.6f, cx - r * 0.2f, cy + r * 0.1f, p); p.style = Paint.Style.FILL
                p.color = al(0xFF6A6A72, 0.5f); canvas.drawCircle(cx + sin(bossT * 3f + k) * 3 * d, cy - 12 * u - ((bossT * 20f) % 14f) * u, 4 * u, p)
            }
        }
        canvas.restore()
        if (!bossLeaving && bossT < 4f) {
            val v = Issue.VILLAINS[bossKind]
            caption(canvas, p, tp, v.first, 12 * d, height * 0.36f, width * 0.6f, d, WHITE, 11f)
            balloon(canvas, p, path, tp, v.second, x + 60 * d, y - 80 * d, 120 * d, x + 20 * d, y - 54 * d, d, 10.5f)
        }
    }

    private fun hud(canvas: Canvas, w: Float) {
        val top = 12 * d
        tp.typeface = Comic.title; tp.textSize = 14 * d; tp.textAlign = Paint.Align.LEFT
        tp.style = Paint.Style.STROKE; tp.strokeWidth = 3.5f * d; tp.color = INK; canvas.drawText("CITY", 12 * d, top + 13 * d, tp)
        tp.style = Paint.Style.FILL; tp.color = WHITE; canvas.drawText("CITY", 12 * d, top + 13 * d, tp)
        val bl = 50 * d; val cells = 10; val cw = 9 * d; val f = city / 100f
        for (k in 0 until cells) {
            val x = bl + k * (cw + 2 * d)
            path.reset(); path.moveTo(x + 3 * d, top + 2 * d); path.lineTo(x + cw + 3 * d, top + 2 * d); path.lineTo(x + cw, top + 15 * d); path.lineTo(x, top + 15 * d); path.close()
            val on = k < (f * cells + 0.01f).toInt().coerceAtLeast(if (city > 0f) 1 else 0)
            inked(canvas, p, path, if (!on) argb(0xFF5A5A62) else if (f > 0.6f) GREEN else if (f > 0.3f) YELLOW else RED, 1.1f * d)
        }
        var iy = top + 22 * d
        val pw = arrayOf(speedT to YELLOW, shieldT to CYAN, teamT to MAGENTA)
        val names = arrayOf("SPEED", "SHIELD", "TEAM")
        for ((k, pr) in pw.withIndex()) if (pr.first > 0f) {
            tp.textSize = 10 * d; tp.style = Paint.Style.STROKE; tp.strokeWidth = 3 * d; tp.color = INK; canvas.drawText(names[k], 12 * d, iy + 9 * d, tp)
            tp.style = Paint.Style.FILL; tp.color = pr.second; canvas.drawText(names[k], 12 * d, iy + 9 * d, tp)
            p.color = INK; canvas.drawRect(52 * d, iy + 2 * d, 52 * d + 50 * d, iy + 8 * d, p)
            p.color = pr.second; canvas.drawRect(53 * d, iy + 3 * d, 53 * d + 48 * d * (pr.first / 9f).coerceIn(0f, 1f), iy + 7 * d, p)
            iy += 13 * d
        }
        sfx(canvas, tp, "$score", w - 12 * d - tpWidth("$score", 26 * d) / 2, top + 24 * d, 26 * d, YELLOW, 0f, 0f)
        tp.typeface = Comic.title; tp.textSize = 12 * d; tp.textAlign = Paint.Align.RIGHT
        val sub = if (phase == 1) "ISSUE #$issue" else "BEST $best"
        tp.style = Paint.Style.STROKE; tp.strokeWidth = 3 * d; tp.color = INK; canvas.drawText(sub, w - 12 * d, top + 40 * d, tp)
        tp.style = Paint.Style.FILL; tp.color = WHITE; canvas.drawText(sub, w - 12 * d, top + 40 * d, tp)
        tp.textAlign = Paint.Align.LEFT
        if (phase == 1 && combo >= 2) sfx(canvas, tp, "x$combo", w / 2, top + 20 * d, 20 * d, RED, -4f)
    }
    private fun tpWidth(s: String, size: Float): Float { tp.typeface = Comic.title; tp.textSize = size; return tp.measureText(s) }

    private fun overlay(canvas: Canvas, w: Float, h: Float, lines: List<Triple<String, Float, Int>>) {
        p.color = al(INK, 0.45f); canvas.drawRect(0f, 0f, w, h, p)
        val cw = w * 0.86f
        tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
        val lays = lines.map { (s, size, c) ->
            tp.textSize = size * d; tp.typeface = if (size >= 18f) Comic.title else Comic.bold; tp.color = c
            textLayout(s, TextPaint(tp), cw - 32 * d, true)
        }
        val total = lays.sumOf { it.height.toDouble() }.toFloat() + lays.size * 7 * d
        val top = (h - total) / 2 - 18 * d
        card.setBounds(((w - cw) / 2).toInt(), top.toInt(), ((w + cw) / 2).toInt(), (top + total + 36 * d).toInt())
        card.draw(canvas)
        var y = top + 18 * d
        for (l in lays) { canvas.save(); canvas.translate((w - cw) / 2 + 16 * d, y); l.draw(canvas); canvas.restore(); y += l.height + 7 * d }
    }

    private fun titleCard(canvas: Canvas, w: Float, h: Float) {
        overlay(canvas, w, h, listOf(
            Triple("SKY PATROL", 40f, BLUE),
            Triple("DRAG to fly.", 14f, INK),
            Triple("CATCH the people falling. SMASH the meteors and drones.", 14f, INK),
            Triple("GRAB power-ups. One of them is Dad.", 14f, INK),
            Triple("Every third issue, a villain shows up. Hit the glowing cores.", 14f, INK),
            Triple("Keep the CITY bar up. Nobody gets hurt; things just get dented.", 12.5f, C.SUBTEXT),
            Triple(if (best > 0) "best: $best · TAP TO START" else "TAP TO START", 22f, RED_INK)))
    }

    private fun slamCard(canvas: Canvas, w: Float, h: Float) {
        val k = 1f - slamT / 2f
        val sc = if (k < 0.1f) 3f - 2f * (k / 0.1f) else 1f
        val a = if (k > 0.85f) (1f - (k - 0.85f) / 0.15f) else 1f
        p.color = al(INK, 0.3f * a); canvas.drawRect(0f, 0f, w, h, p)
        canvas.save(); canvas.scale(sc, sc, w / 2, h * 0.42f)
        sfx(canvas, tp, "ISSUE #$issue", w / 2, h * 0.42f, minOf(68 * d, w / 5f), al(slamColor, a), -4f)
        canvas.restore()
        if (k > 0.15f) {
            val title = Issue.TITLES[(issue - 1) % Issue.TITLES.size]
            tp.typeface = Comic.bold; tp.textSize = 12 * d
            val tw = tp.measureText(title.uppercase()) + 12 * d
            caption(canvas, p, tp, title, w / 2 - tw / 2, h * 0.46f, w * 0.8f, d, if (a < 1f) al(YELLOW, a) else YELLOW, 12f)
        }
    }

    private fun meanwhileCard(canvas: Canvas, w: Float, h: Float) {
        val a = minOf(1f, phaseT * 4f)
        p.color = al(INK, 0.4f * a); canvas.drawRect(0f, 0f, w, h, p)
        val l = w * 0.08f; val r = w * 0.92f; val top = h * 0.36f
        tp.typeface = Comic.bold; tp.textSize = 15 * d; tp.color = INK; tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
        val sl = textLayout(meanwhile, tp, r - l - 28 * d, false)
        val bh = sl.height + 60 * d
        path.reset(); path.addRect(l, top, r, top + bh, Path.Direction.CW); inked(canvas, p, path, YELLOW, 2.4f * d)
        tp.typeface = Comic.title; tp.textSize = 26 * d; tp.color = INK; canvas.drawText("MEANWHILE…", l + 14 * d, top + 32 * d, tp)
        tp.typeface = Comic.bold; tp.textSize = 15 * d
        canvas.save(); canvas.translate(l + 14 * d, top + 44 * d); sl.draw(canvas); canvas.restore()
        tp.typeface = Comic.bold; tp.textSize = 11 * d; tp.color = WHITE; tp.textAlign = Paint.Align.CENTER
        canvas.drawText("city repairs: +20% · tap to skip", w / 2, top + bh + 22 * d, tp); tp.textAlign = Paint.Align.LEFT
    }

    private fun overCard(canvas: Canvas, w: Float, h: Float) {
        overlay(canvas, w, h, listOf(
            Triple("TO BE CONTINUED…", 34f, RED_INK),
            Triple("you made it to issue #$issue.", 15f, INK),
            Triple("saved: $saves · smashed: $smashes · villains: $bosses", 13f, INK),
            Triple("landed in dumpsters: $dumpsters (they're fine)", 12.5f, C.SUBTEXT),
            Triple("score $score" + (if (score >= best && score > 0) " · NEW BEST!" else " · best $best"), 20f, BLUE),
            Triple("NEXT ISSUE: $teaser", 18f, INK),
            Triple("tap to start a new series", 12.5f, C.SUBTEXT)))
    }

    private companion object {
        const val K_CIV = 0; const val K_ROCK = 1; const val K_DRONE = 2; const val K_BOLT = 3; const val K_POWER = 4
    }
}

internal fun MainActivity.skyPatrolScreen() {
    val lp = getSharedPreferences("looks", Context.MODE_PRIVATE)
    val game = SkyPatrol(this)
    game.best = lp.getInt("sky_best", 0)
    game.musicOn = lp.getBoolean("sky_music", true)
    game.onStart = { achieve("sky_first") }
    game.onSave = { n -> if (n == 1) achieve("rescued") }
    game.onCombo = { achieve("hot_streak") }
    game.onBoss = { achieve("city_saved") }
    game.onDad = { achieve("dad_assist") }
    game.onTeam = { achieve("sidekick") }
    game.onIssue = { n -> if (n >= 10) achieve("issue_ten") }
    game.onOver = { score -> if (score > lp.getInt("sky_best", 0)) lp.edit().putInt("sky_best", score).apply() }
    content.addView(game, lin(-1, dp(540)).apply { setMargins(0, 0, 0, dp(12)) })
    val r = row()
    val music = Btn(this, if (game.musicOn) "Music: on" else "Music: off", Btn.QUIET)
    music.tap {
        game.musicOn = !game.musicOn
        lp.edit().putBoolean("sky_music", game.musicOn).apply()
        music.setLabel(if (game.musicOn) "Music: on" else "Music: off")
    }
    r.addView(music, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Start", Btn.PRIMARY).tap { game.start() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 10))
    content.addView(caption("Drag anywhere to fly; the hero flies a little above your finger so you can see him. Power-ups: SPEED, a FORCE FIELD over the city, a TEAM-UP with the card cat, and Dad."), lpm(0, 24))
}

// =================================================================== the costume lab

/** The hero on a blueprint, turning slowly, in the current suit. */
class SuitPreview(ctx: Context) : Ticking(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var flash = -1f
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES; describe() }
    fun changed() { flash = 0f; describe() }
    private fun describe() { contentDescription = "${Costume.display()} in the ${Costume.cur.name} suit with a ${Costume.EMBLEMS[Costume.emblem.coerceIn(0, 4)].lowercase()} emblem." }
    override fun tick(s: Float) { if (flash >= 0f) { flash += s * 2f; if (flash > 1f) flash = -1f }; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        val off = 4f * d; val r = w - off; val b = h - off
        p.shader = dots(d, al(INK, 0.85f), 4f, 1.15f); canvas.drawRect(off, off, w, h, p); p.shader = null
        p.color = argb(0xFF1F4E8C); canvas.drawRect(0f, 0f, r, b, p)
        p.strokeWidth = 1 * d; p.color = al(WHITE, 0.15f)
        var x = 0f; while (x < r) { canvas.drawLine(x, 0f, x, b, p); x += 16 * d }
        var y = 0f; while (y < b) { canvas.drawLine(0f, y, r, y, p); y += 16 * d }
        p.color = al(WHITE, 0.3f); canvas.drawLine(r / 2, 0f, r / 2, b, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(WHITE, 0.45f); canvas.drawCircle(r / 2, b * 0.55f, b * 0.36f, p); p.style = Paint.Style.FILL
        val turn = sin(t * 0.8f)
        canvas.save(); canvas.scale(0.75f + 0.25f * abs(turn), 1f, r / 2, 0f)
        drawHero(canvas, p, path, r / 2, b * 0.57f + sin(t * 1.6f) * 4 * d, b / 115f, t, 0, 0f, if (turn >= 0f) 1f else -1f)
        canvas.restore()
        if (flash >= 0f) { p.color = al(WHITE, (1f - flash) * 0.6f); canvas.drawRect(0f, 0f, r, b, p) }
        caption(canvas, p, tp, "costume lab · ${Costume.cur.name} suit", 10 * d, 10 * d, r * 0.7f, d)
        caption(canvas, p, tp, Costume.display(), 10 * d, b - 30 * d, r * 0.8f, d, WHITE, 11f)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.color = INK; canvas.drawRect(1.2f * d, 1.2f * d, r - 1.2f * d, b - 1.2f * d, p); p.style = Paint.Style.FILL
    }
}

internal fun MainActivity.costumeLab() {
    val prev = SuitPreview(this)
    content.addView(prev, lin(-1, dp(280)).apply { setMargins(0, 0, 0, dp(14)) })
    fun changed() { Costume.save(this); prev.changed(); achieve("suit_up"); render() }
    content.addView(label("suit"), lpm(0, 6))
    content.addView(chipRow(Costume.SUITS.mapIndexed { i, s -> chip(s.name, Costume.suit == i) { if (Costume.suit != i) { Costume.suit = i; changed() } } }), lpm(0, 12))
    content.addView(label("emblem"), lpm(0, 6))
    content.addView(chipRow(Costume.EMBLEMS.mapIndexed { i, s -> chip(s, Costume.emblem == i) { if (Costume.emblem != i) { Costume.emblem = i; changed() } } }), lpm(0, 16))
    content.addView(label("codename"), lpm(0, 6))
    content.addView(tv(Costume.display(), 24f, INK).apply { typeface = Comic.title; letterSpacing = 0.03f }, lpm(0, 8))
    val r = row()
    r.addView(Btn(this, "New codename", Btn.PRIMARY).tap { Costume.name = Costume.newName(); Costume.save(this); achieve("codename"); render() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "No codename", Btn.QUIET).tap { Costume.name = ""; Costume.save(this); render() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 10))
    content.addView(caption("Your suit shows up everywhere: the splash page, the game, the newspaper photo, the fly-by. It's kept on this phone, never on a card."), lpm(0, 24))
}

// =================================================================== the letters page

internal fun MainActivity.lettersPage() {
    val lp = getSharedPreferences("looks", Context.MODE_PRIVATE)
    val i = lp.getInt("cape_letter", 0) % Issue.LETTERS.size
    val (letter, from, reply) = Issue.LETTERS[i]
    val panel = card()
    panel.addView(TextView(this).apply { text = "LETTERS TO THE EDITOR"; textSize = 24f; setTextColor(BLUE); typeface = Comic.title; letterSpacing = 0.03f })
    panel.addView(tv("letter ${i + 1} of ${Issue.LETTERS.size}", 12f, C.SUBTEXT), lpm(0, 10))
    panel.addView(TextView(this).apply { text = letter; textSize = 16f; setTextColor(INK); typeface = Typeface.create("serif", Typeface.ITALIC); setLineSpacing(0f, 1.1f) }, lpm(0, 6))
    panel.addView(tv("— $from", 13f, C.SUBTEXT).apply { gravity = Gravity.END }, lpm(0, 14))
    val ed = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(YELLOW); setStroke(dp(2), INK) }
        setPadding(dp(12), dp(10), dp(12), dp(12))
    }
    ed.addView(TextView(this).apply { text = "THE EDITOR SAYS:"; textSize = 15f; setTextColor(INK); typeface = Comic.title; letterSpacing = 0.03f })
    ed.addView(TextView(this).apply { text = reply; textSize = 15f; setTextColor(INK); typeface = Comic.bold }, lpm(4, 0))
    panel.addView(ed)
    content.addView(panel, lpm(0, 14))
    val r = row()
    r.addView(Btn(this, "Previous", Btn.QUIET).tap { lp.edit().putInt("cape_letter", (i - 1 + Issue.LETTERS.size) % Issue.LETTERS.size).apply(); render() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Next letter", Btn.PRIMARY).tap {
        lp.edit().putInt("cape_letter", (i + 1) % Issue.LETTERS.size).apply()
        if (Achievements.bump(this, "letters_read") >= 10) achieve("fan_mail")
        render()
    }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 12))
    content.addView(caption("Letters are printed as received. The editor regrets nothing."), lpm(0, 24))
}

// =================================================================== the issue: words, and the page with three rooms

object Issue {
    var section = 0

    val NARRATION = listOf(
        "It started like any other Tuesday.",
        "Nobody looks up anymore. That's the job.",
        "The city slept. Someone had to stay awake.",
        "They said the hard part was the flying. They lied.",
        "Powers are easy. The rest of it isn't.",
        "Seventeen. Can fly. Still has a curfew.",
        "Somewhere below, someone dropped their phone. He caught it.",
        "Our hero has a test tomorrow. He has not studied.",
        "The suit itches. Nobody tells you the suit itches.")
    val HEADLINES = listOf(
        "LOCAL HERO LATE FOR SCHOOL AGAIN",
        "MYSTERY FLYER SAVES CAT FROM TREE; CAT UNIMPRESSED",
        "GIANT ROBOT 'JUST PASSING THROUGH,' SAYS GIANT ROBOT",
        "WHO IS THE CAPED CAT? WE ASKED. HE FLEW AWAY.",
        "CITY COUNCIL VOTES TO BILL HEROES FOR POTHOLES",
        "METEOR SHOWER CANCELLED DUE TO HERO",
        "LOCAL DAD 'PROBABLY THE STRONGEST MAN ALIVE,' SAYS LOCAL DAD",
        "WINDOW REPAIR BUSINESS BOOMING",
        "HERO SPOTTED BUYING A NOTEBOOK",
        "PIGEONS ORGANIZING, EXPERTS WARN",
        "CAPE CAUGHT IN REVOLVING DOOR: 'NOT MY BEST DAY'",
        "SKY MOSTLY CLEAR OF FALLING THINGS, FOR NOW")
    val DAD = listOf(
        "Son. Save your work. Always save your work.",
        "I'm proud of you. Now, about that curfew.",
        "A hero's greatest power is eight hours of sleep.",
        "Your mother says wear a jacket. Over the costume.",
        "When I was your age I could fly. ...Same as now, really.",
        "Catch first. Ask questions later.",
        "Fly safe. Text when you land.",
        "You missed a spot. On the city. It's on fire a little.",
        "Don't skip breakfast. Villains don't.",
        "The cape is for style. The notes are for everything else.")
    val KID = listOf("ok dad.", "DAD.", "…noted.", "can I go now?", "yeah yeah.", "I KNOW.")
    val TEASERS = listOf(
        "THE HOMEWORK STRIKES BACK!",
        "A HERO'S GREATEST ENEMY: THE GROUP PROJECT!",
        "DAD MEETS THE NEIGHBOURS. THE NEIGHBOURS ARE NOT OK.",
        "THE CAT SAVES A NOTE. THE NOTE SAVES THE WORLD.",
        "SOMEONE CALLS THE HERO HOTLINE. IT'S A WRONG NUMBER.",
        "THE RETURN OF THE GIANT PIGEON!",
        "FINALS WEEK. NO POWER ON EARTH CAN SAVE HIM.",
        "THE CAPE GOES IN THE WASH. EVERYTHING CHANGES.")
    val MEANWHILE = listOf(
        "across town, a dad is grilling. He is very good at grilling.",
        "the city repair crew takes a well-earned lunch.",
        "a pigeon watches. It remembers.",
        "someone finally returns their library book.",
        "a meteor somewhere reconsiders its choices.",
        "our hero's homework remains undone.",
        "the cat naps on a very important card.")
    val TITLES = listOf("It starts with a meteor", "Homework can wait", "A really big problem", "The sky is falling (again)", "No days off",
        "Wings of a pigeon", "Secret identity crisis", "All hands on deck", "Library fines", "Ten issues in", "Still flying", "The big one")
    val VILLAINS = listOf("MECHA-LANDLORD" to "RENT IS DUE!", "THE PIGEON KING" to "COO. COO!", "PROFESSOR OVERDUE" to "YOUR BOOKS ARE LATE!")
    val LETTERS = listOf(
        Triple("Dear Editor, why does the hero never use the door? We have a door. A nice one.", "Mrs. P., his landlord", "Doors are for civilians, ma'am. We'll pay for the window."),
        Triple("How does the cape not get caught in things? My scarf gets caught in everything.", "Theo, age 8", "Practice, Theo. And a very good tailor."),
        Triple("Is the dad okay? He seems like a lot.", "Concerned reader", "He's fine. He's always fine. Please stop asking."),
        Triple("I've read every issue and the hero has never once done homework.", "A teacher", "He saved the city on Tuesday. That's basically an essay."),
        Triple("Why is the hero a cat?", "Everyone", "Next question."),
        Triple("My notes app is better than his notes app.", "Anonymous", "His notes app fits on a card in his wallet. Yours fits in your feelings."),
        Triple("Can the meteor from issue #3 get its own series?", "Big fan of rocks", "We've spoken to the meteor. It's considering it."),
        Triple("The title shows up halfway through every issue. Is that on purpose?", "Confused in the suburbs", "Yes."),
        Triple("How many times can a city get dented before people move?", "A realtor", "Property values have never been higher. Somehow."),
        Triple("Please give the giant pigeon a happy ending.", "The Pigeon Appreciation Society", "He's in therapy. He's doing great."),
        Triple("Does the hero have a day job?", "Curious", "He works the drive-thru at a burger place on weekends. Be nice to him."),
        Triple("What happens to the people he catches?", "Worried", "They get a parachute and a coupon. Everybody wins."),
        Triple("Is the sidekick cat paid?", "A union rep", "In treats. It's in the contract."))

    fun page(): Pair<String, String> = when (section) {
        1 -> "costume lab" to "every hero needs a look. pick yours."
        2 -> "letters page" to "you wrote in. we printed it. sorry."
        else -> "sky patrol" to "drag to fly. catch, smash, repeat."
    }
}

internal fun MainActivity.capeOffice() {
    val names = listOf("sky patrol", "costume lab", "letters page")
    content.addView(chipRow(names.mapIndexed { i, n -> chip(n, Issue.section == i) { Issue.section = i; render() } }), lpm(0, 12))
    when (Issue.section) { 1 -> costumeLab(); 2 -> lettersPage(); else -> skyPatrolScreen() }
}

internal fun capeLook() = Look(
    logo = R.drawable.ic_capecat, pin = R.drawable.ic_star_badge, saveAch = "cape_save",
    heroDp = 280, hero = { a -> SplashPanel(a).apply { onSwoop = { a.achieve("kapow") }; onTitle = { a.achieve("title_drop") } } },
    meterDp = 26, meter = { x, f, _ -> PowerMeter(x, f) },
    backdrop = { SkyStreak(it) },
    root = { Newsprint(it.resources.displayMetrics.density) },
    head = Comic.title, tag = Comic.bold, body = Comic.body,
    strip = { a -> FlyBy(a).apply { onTap = { a.achieve("cape_strip") } } },
    panel = { ctx, color, r -> ComicPanel(ctx.resources.displayMetrics.density, color, r.toFloat()) },
    pill = Pill("Sky Patrol", R.drawable.ic_star_badge) { Issue.section = 0; it.openLookPage() },
    page = Page("sky patrol", "", dyn = { Issue.page() }) { it.capeOffice() },
    header = { a, t, right -> a.capeHeader(t, right) },
    tabBar = { a -> a.capeTabs() },
    home = { a -> a.capeFront() },
    noteCard = { a, n -> a.comicNote(n) },
    hello = listOf("It started like any other morning, hero.", "Afternoon. The city's quiet. Enjoy it.", "Dusk. Cape on. One more patrol.", "Night watch. The city's asleep. Someone has to stay up."),
    say = mapOf("HOME_TITLE" to "Hold a card up. Try to look heroic.", "SAVED" to "Saved. You did good, kid.", "SAVED_SUB" to "Your notes are safe. That's the whole job, really.",
        "WRONG_PASSWORD" to "Not this time. Wrong password.", "WIPED" to "Card wiped. Nobody has to know.", "PINNED" to "Cover stories",
        "EMPTY_TITLE" to "Issue one. Blank page. Your origin.", "EMPTY_SUB" to "Tap + and start the story.", "SEARCH_NONE" to "No “%s” in the back issues.",
        "SEARCH_HINT" to "Search the back issues", "ACHIEVEMENT" to "KA-POW! %s", "SETUP_TITLE" to "Every hero has an origin. Set up this card.",
        "LOCKED_TITLE" to "Secret identity: locked", "SAVE_PREPARING" to "Suiting up…", "SAVE_WRITING" to "Flying in… hold it steady",
        "BACKED_UP" to "Backed up. Someone has to keep the records.", "BURNED" to "Gone. Some things you can't save. Save to clear it from the card.",
        "ROOM_TIGHT" to "Power's nearly maxed: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the origin again (the tutorial)",
        "WIDGET_AWAKE" to "On patrol", "WIDGET_SLEEPY" to "Off duty", "WIDGET_HAPPY" to "The day is saved", "WIDGET_BORED" to "Even heroes get a day off. Visit?"),
    titles = mapOf("hello" to "Issue One", "first_save" to "Origin Story", "saves_10" to "Ongoing Series", "saves_100" to "The Whole Saga",
        "night_owl" to "Night Patrol", "early_bird" to "Dawn Patrol", "streak_7" to "Weekly Issue", "pet_1" to "Sidekick", "pet_25" to "Dynamic Duo",
        "named" to "Secret Identity", "backup" to "Variant Cover", "wiped" to "Retcon", "full" to "Double-Sized Issue", "burned" to "The Hard Choice",
        "perfect" to "No. 1 with a Bullet", "themes" to "The Complete Collection", "who" to "Mistaken Identity", "adopt" to "Caped Companion", "well_fed" to "Even Heroes Eat")
)
