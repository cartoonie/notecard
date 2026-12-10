package dev.ethan.notecard

import android.content.Context
import android.graphics.Bitmap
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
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
 * Ocarina: a full takeover. With it on, the whole app becomes a fantasy adventure at twilight —
 * a low-poly world behind everything whose sky follows the real time of day (dawn, day, dusk,
 * night), a little wisp who drifts around after you, gold-framed panels, inscriptional capitals
 * (Cinzel, SIL OFL, bundled), notes as quest scrolls with wax seals, a camp with a wandering cat,
 * a fire and a goose, a signpost, a treasure chest, a playable ocarina whose songs change the
 * world, a collection of curiosities, and The Shrine, a dungeon to explore.
 * All original: no characters, places, symbols, music or names from any game. Every melody here
 * was written for this app.
 */

// =================================================================== colours, fonts, and the sky

private fun argb(v: Long) = v.toInt()
private fun al(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
private fun al(c: Long, a: Float): Int = al(c.toInt(), a)
private fun mixc(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(s: Int) = (((a shr s) and 0xff) + ((((b shr s) and 0xff) - ((a shr s) and 0xff)) * k)).toInt() and 0xff
    return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

private val INK = argb(0xFF0A0F0D)
private val GOLD = argb(0xFFE6B84A)
private val GOLD_LT = argb(0xFFFFE9A8)
private val GOLD_DK = argb(0xFF9A7424)
private val PARCH = argb(0xFFEFE2BF)
private val PARCH_DK = argb(0xFFCDB683)
private val BROWN = argb(0xFF3A2A18)
private val BROWN2 = argb(0xFF6A4A2A)
private val TEXT = argb(0xFFF3ECD3)
private val SUBT = argb(0xFFCFC6A6)
private val WHITE = argb(0xFFFFFFFF)
private val FUR = argb(0xFFE08A3A)
private val FUR_DK = argb(0xFFB0612C)
private val TUNIC = argb(0xFFA8452F)
private val SCARF = argb(0xFFEFE2BF)
private val LEATHER = argb(0xFF6A4A2A)
private val STEEL = argb(0xFFC9D2DA)
private val HEART = argb(0xFFE8455A)
private val RUNE_COL = intArrayOf(argb(0xFF8FD0FF), argb(0xFF86D67C), argb(0xFFFFD76A), argb(0xFFFF9F7F), argb(0xFFC9B6FF), argb(0xFFFFFFFF))

/** The inscriptional lettering, loaded once from the bundled fonts. Falls back to the system serif. */
object Rune {
    var title: Typeface = Typeface.create("serif", Typeface.BOLD)
        private set
    var mid: Typeface = Typeface.create("serif", Typeface.NORMAL)
        private set
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            title = ctx.resources.getFont(R.font.cinzel_bold)
            mid = ctx.resources.getFont(R.font.cinzel_medium)
        } catch (e: Exception) { }
        Sky.load(ctx)
    }
}

/** The world's clock and weather: the real time of day, unless a song has changed it for a while. */
object Sky {
    const val DAWN = 0
    const val DAY = 1
    const val DUSK = 2
    const val NIGHT = 3
    val NAMES = listOf("dawn", "day", "dusk", "night")
    var forced = -1
    var forcedUntil = 0L
    var rainUntil = 0L
    var danceUntil = 0L
    var cozyUntil = 0L
    var adult = false

    fun load(ctx: Context) { adult = ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).getBoolean("song_adult", false); Gear.load(ctx) }
    fun saveAge(ctx: Context) { ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).edit().putBoolean("song_adult", adult).apply() }

    /** Which part of the day a clock time falls in: dawn 5–8, day 8–17, dusk 17–20, night otherwise. */
    fun phaseAt(hour: Int, minute: Int): Int {
        val m = hour * 60 + minute
        return when { m in 300 until 480 -> DAWN; m in 480 until 1020 -> DAY; m in 1020 until 1200 -> DUSK; else -> NIGHT }
    }

    fun phase(now: Long = System.currentTimeMillis()): Int {
        if (forced >= 0 && now < forcedUntil) return forced
        val c = java.util.Calendar.getInstance()
        return phaseAt(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))
    }
    fun raining(now: Long = System.currentTimeMillis()) = now < rainUntil
    fun dancing(now: Long = System.currentTimeMillis()) = now < danceUntil
    fun cozy(now: Long = System.currentTimeMillis()) = now < cozyUntil

    /** Top, middle and horizon colours of the sky. */
    fun colors(ph: Int): IntArray = when (ph) {
        DAWN -> intArrayOf(argb(0xFF3B3F7A), argb(0xFFC77AA0), argb(0xFFFFC79A))
        DAY -> intArrayOf(argb(0xFF3F86C8), argb(0xFF86BFE6), argb(0xFFD8EEF2))
        DUSK -> intArrayOf(argb(0xFF2A2350), argb(0xFFB0476A), argb(0xFFFF9A4A))
        else -> intArrayOf(argb(0xFF050A18), argb(0xFF0E1C36), argb(0xFF1F3350))
    }
    /** What the land is tinted by. */
    fun tint(ph: Int): Pair<Int, Float> = when (ph) {
        DAWN -> argb(0xFFC77AA0) to 0.22f
        DAY -> argb(0xFFFFFFFF) to 0f
        DUSK -> argb(0xFFB0476A) to 0.3f
        else -> argb(0xFF0E1C36) to 0.58f
    }
}

// =================================================================== drawing helpers

private fun inked(canvas: Canvas, p: Paint, path: Path, fill: Int, sw: Float, line: Int = INK) {
    p.shader = null
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
    if (sw > 0f) { p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND; p.color = line; canvas.drawPath(path, p) }
    p.style = Paint.Style.FILL
}

private fun limb(canvas: Canvas, p: Paint, path: Path, w: Float, color: Int, sw: Float) {
    p.shader = null; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
    p.strokeWidth = w + sw * 2; p.color = INK; canvas.drawPath(path, p)
    p.strokeWidth = w; p.color = color; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

private fun textLayout(text: CharSequence, tp: TextPaint, width: Float, center: Boolean): StaticLayout =
    StaticLayout.Builder.obtain(text, 0, text.length, tp, maxOf(10, width.toInt()))
        .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1.1f).build()

/** A dialogue box: dark glass, a double gold border, text that types itself out, and a blinking ▼. */
/** Words worth noticing in a message: things you can get (red) and places (blue). */
private val KEY_THING = Regex("\\b(\\d+ glimmers?|glimmers?|[Hh]eart [Cc]ontainer|hearts?|boomerang|lantern|key|chest|stall)\\b")
private val KEY_PLACE = Regex("(Flooded Caverns|Burning Forge|Overgrown Temple|Shrine of Seals|Wolf's Lair|Mossback's camp|Mossback|the valley|valley)")

/** A message as the old adventure games showed them: a dark see-through box, white words with the important ones coloured, and an arrow when it's all out. */
private fun textBox(canvas: Canvas, p: Paint, tp: TextPaint, text: String, shown: Int, l: Float, t: Float, r: Float, b: Float, d: Float, clock: Float) {
    val rad = 14 * d
    p.shader = null; p.style = Paint.Style.FILL; p.color = al(0xFF000000, 0.66f); canvas.drawRoundRect(l, t, r, b, rad, rad, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = al(0xFFFFFFFF, 0.1f); canvas.drawRoundRect(l + 2 * d, t + 2 * d, r - 2 * d, b - 2 * d, rad * 0.85f, rad * 0.85f, p)
    p.style = Paint.Style.FILL
    tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); tp.textSize = 13.5f * d; tp.color = argb(0xFFF4F2EC); tp.style = Paint.Style.FILL; tp.textAlign = Paint.Align.LEFT
    val sp = android.text.SpannableString(text.substring(0, shown.coerceIn(0, text.length)))
    for (m in KEY_THING.findAll(sp)) sp.setSpan(android.text.style.ForegroundColorSpan(argb(0xFFFF7A6A)), m.range.first, m.range.last + 1, 0)
    for (m in KEY_PLACE.findAll(sp)) sp.setSpan(android.text.style.ForegroundColorSpan(argb(0xFF8FC8FF)), m.range.first, m.range.last + 1, 0)
    val sl = textLayout(sp, tp, r - l - 30 * d, false)
    canvas.save(); canvas.clipRect(l, t, r, b); canvas.translate(l + 15 * d, t + 11 * d); sl.draw(canvas); canvas.restore()
    tp.typeface = Typeface.DEFAULT
    if (text.isNotEmpty() && shown >= text.length) {
        val ax = (l + r) / 2; val ay = b - 9 * d + kotlin.math.abs(sin(clock * 6f)) * 3 * d
        val path = Path().apply { moveTo(ax - 6 * d, ay - 5 * d); lineTo(ax + 6 * d, ay - 5 * d); lineTo(ax, ay + 2 * d); close() }
        p.color = argb(0xFF7FE07A); canvas.drawPath(path, p)
    }
}

/** A gold four-point sparkle. */
private fun sparkle(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, r: Float, color: Int) {
    path.reset()
    path.moveTo(x, y - r); path.lineTo(x + r * 0.22f, y - r * 0.22f); path.lineTo(x + r, y); path.lineTo(x + r * 0.22f, y + r * 0.22f)
    path.lineTo(x, y + r); path.lineTo(x - r * 0.22f, y + r * 0.22f); path.lineTo(x - r, y); path.lineTo(x - r * 0.22f, y - r * 0.22f); path.close()
    p.shader = null; p.style = Paint.Style.FILL; p.color = color; canvas.drawPath(path, p)
}

/** A heart; [fill] 0..1 fills it from the left (for half hearts). */
private fun heart(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, fill: Float, d: Float) {
    path.reset()
    path.moveTo(cx, cy + r * 0.9f)
    path.cubicTo(cx - r * 1.3f, cy + r * 0.05f, cx - r * 0.95f, cy - r * 1.05f, cx, cy - r * 0.38f)
    path.cubicTo(cx + r * 0.95f, cy - r * 1.05f, cx + r * 1.3f, cy + r * 0.05f, cx, cy + r * 0.9f)
    path.close()
    p.shader = null; p.style = Paint.Style.FILL; p.color = argb(0xFF3A1A20); canvas.drawPath(path, p)
    if (fill > 0f) {
        canvas.save(); canvas.clipRect(cx - r * 1.4f, cy - r * 1.4f, cx - r * 1.4f + r * 2.8f * fill.coerceIn(0f, 1f), cy + r * 1.4f)
        p.color = HEART; canvas.drawPath(path, p)
        p.color = al(WHITE, 0.55f); canvas.drawCircle(cx - r * 0.45f, cy - r * 0.35f, r * 0.2f, p)
        canvas.restore()
    }
    p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, r * 0.14f); p.color = argb(0xFFF7E6C4); canvas.drawPath(path, p); p.style = Paint.Style.FILL
}

/** A small faceted gem (the glimmers you collect). */
private fun gem(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, color: Int) {
    path.reset(); path.moveTo(cx, cy - r); path.lineTo(cx + r * 0.8f, cy - r * 0.2f); path.lineTo(cx, cy + r); path.lineTo(cx - r * 0.8f, cy - r * 0.2f); path.close()
    inked(canvas, p, path, color, maxOf(1f, r * 0.12f))
    path.reset(); path.moveTo(cx, cy - r); path.lineTo(cx + r * 0.8f, cy - r * 0.2f); path.lineTo(cx, cy - r * 0.05f); path.lineTo(cx - r * 0.8f, cy - r * 0.2f); path.close()
    p.color = al(WHITE, 0.4f); canvas.drawPath(path, p)
}

/** The six runes on the ocarina, one per note. */
private fun rune(canvas: Canvas, p: Paint, path: Path, k: Int, cx: Float, cy: Float, r: Float, color: Int, sw: Float) {
    p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.strokeJoin = Paint.Join.ROUND; p.strokeCap = Paint.Cap.ROUND; p.color = color
    path.reset()
    when (k) {
        0 -> canvas.drawCircle(cx, cy, r * 0.75f, p)
        1 -> { path.moveTo(cx, cy - r); path.lineTo(cx + r * 0.7f, cy); path.lineTo(cx, cy + r); path.lineTo(cx - r * 0.7f, cy); path.close(); canvas.drawPath(path, p) }
        2 -> { path.moveTo(cx, cy - r * 0.85f); path.lineTo(cx + r * 0.85f, cy + r * 0.65f); path.lineTo(cx - r * 0.85f, cy + r * 0.65f); path.close(); canvas.drawPath(path, p) }
        3 -> {
            for (i in 0 until 10) { val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5; val rr = if (i % 2 == 0) r else r * 0.42f
                if (i == 0) path.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else path.lineTo(cx + cos(a) * rr, cy + sin(a) * rr) }
            path.close(); canvas.drawPath(path, p)
        }
        4 -> { path.addArc(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, 50f, 260f); path.arcTo(cx - r * 0.3f, cy - r * 0.7f, cx + r * 0.9f, cy + r * 0.7f, 280f, -200f, false); canvas.drawPath(path, p) }
        else -> { canvas.drawLine(cx, cy - r, cx, cy + r, p); canvas.drawLine(cx - r, cy, cx + r, cy, p); canvas.drawLine(cx - r * 0.6f, cy - r * 0.6f, cx + r * 0.6f, cy + r * 0.6f, p); canvas.drawLine(cx - r * 0.6f, cy + r * 0.6f, cx + r * 0.6f, cy - r * 0.6f, p) }
    }
    p.style = Paint.Style.FILL
}

/** The wisp: a warm light with flickering wings. */
private fun drawWisp(canvas: Canvas, p: Paint, x: Float, y: Float, s: Float, t: Float, bright: Float = 1f) {
    p.shader = RadialGradient(x, y, 22 * s, intArrayOf(al(GOLD_LT, 0.55f * bright), al(GOLD, 0.18f * bright), al(GOLD, 0f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    canvas.drawCircle(x, y, 22 * s, p); p.shader = null
    val flick = 0.35f + 0.3f * abs(sin(t * 22f))
    p.color = al(WHITE, flick * bright)
    canvas.drawOval(x - 11 * s, y - 7 * s, x - 2 * s, y - 1 * s, p); canvas.drawOval(x + 2 * s, y - 7 * s, x + 11 * s, y - 1 * s, p)
    p.color = al(WHITE, flick * 0.7f * bright)
    canvas.drawOval(x - 9 * s, y, x - 2 * s, y + 4 * s, p); canvas.drawOval(x + 2 * s, y, x + 9 * s, y + 4 * s, p)
    p.color = al(WHITE, bright); canvas.drawCircle(x, y, 3.2f * s, p)
}

/**
 * The wanderer: a ginger cat in a russet tunic and a cream scarf, with a satchel and a small sword.
 * pose 0 stands, 1 sits, 2 sits playing an ocarina, 3 walks (side view, [step] is the stride).
 * [adult] makes them taller, with a longer scarf; the kitten has a bigger head.
 */
private fun drawWanderer(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, pose: Int, adult: Boolean, flip: Float = 1f, step: Float = 0f) {
    val sw = 1.4f * u
    val hs = if (adult) 1f else 1.18f
    val body = if (adult) 1.15f else 0.85f
    canvas.save(); canvas.translate(x, y); canvas.scale(flip, 1f)
    val wave = sin(t * 3f)
    // tail
    path.reset(); path.moveTo(-6 * u, 6 * u); path.cubicTo(-16 * u, 6 * u, -18 * u, -6 * u + wave * 2 * u, -13 * u, -10 * u + wave * 2 * u)
    limb(canvas, p, path, 3.4f * u, FUR, sw * 0.8f)
    // legs
    if (pose == 1 || pose == 2) {
        path.reset(); path.addRoundRect(-8 * u, 6 * u, 9 * u, 12 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, LEATHER, sw)
        path.reset(); path.addRoundRect(6 * u, 7 * u, 13 * u, 12 * u, 2.5f * u, 2.5f * u, Path.Direction.CW); inked(canvas, p, path, BROWN, sw)
    } else {
        val a = if (pose == 3) sin(step) * 4 * u else 0f
        path.reset(); path.moveTo(-2.5f * u, 8 * u); path.lineTo(-2.5f * u - a, 8 * u + 9 * u * body); limb(canvas, p, path, 3.6f * u, LEATHER, sw * 0.8f)
        path.reset(); path.moveTo(2.5f * u, 8 * u); path.lineTo(2.5f * u + a, 8 * u + 9 * u * body); limb(canvas, p, path, 3.6f * u, LEATHER, sw * 0.8f)
        p.color = BROWN; canvas.drawOval(-5.5f * u - a, 7 * u + 9 * u * body, 0.5f * u - a, 10 * u + 9 * u * body, p); canvas.drawOval(-0.5f * u + a, 7 * u + 9 * u * body, 5.5f * u + a, 10 * u + 9 * u * body, p)
    }
    // satchel strap and body
    val top = -10 * u * body
    path.reset(); path.moveTo(-8 * u, 9 * u); path.lineTo(-7 * u, top + 2 * u); path.quadTo(0f, top - 2 * u, 7 * u, top + 2 * u); path.lineTo(8 * u, 9 * u); path.close()
    inked(canvas, p, path, TUNIC, sw)
    p.color = al(INK, 0.18f); canvas.drawRect(2 * u, top + 3 * u, 7 * u, 8 * u, p)
    p.color = LEATHER; canvas.drawRect(-7.5f * u, 4 * u, 7.5f * u, 6.4f * u, p)
    p.color = GOLD; canvas.drawRect(-1.2f * u, 3.8f * u, 1.2f * u, 6.6f * u, p)
    path.reset(); path.moveTo(-6 * u, top + 2 * u); path.lineTo(5 * u, 6 * u); limb(canvas, p, path, 1.6f * u, BROWN, 0f)
    path.reset(); path.addRoundRect(3 * u, 4 * u, 10 * u, 10 * u, 2 * u, 2 * u, Path.Direction.CW); inked(canvas, p, path, BROWN2, sw * 0.8f)
    // the sword at the hip
    if (pose != 2) { p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 1.8f * u; p.color = STEEL; canvas.drawLine(-7 * u, 7 * u, -13 * u, 15 * u, p)
        p.strokeWidth = 2.4f * u; p.color = GOLD_DK; canvas.drawLine(-8 * u, 4.5f * u, -5 * u, 8 * u, p); p.style = Paint.Style.FILL }
    // arms
    if (pose == 2) {
        path.reset(); path.moveTo(-6 * u, top + 4 * u); path.lineTo(-2 * u, top - 2 * u); limb(canvas, p, path, 3.2f * u, TUNIC, sw * 0.8f)
        path.reset(); path.moveTo(6 * u, top + 4 * u); path.lineTo(3 * u, top - 2 * u); limb(canvas, p, path, 3.2f * u, TUNIC, sw * 0.8f)
    } else {
        val sx = if (pose == 3) sin(step) * 3 * u else 0f
        path.reset(); path.moveTo(-7 * u, top + 3 * u); path.lineTo(-8 * u + sx, 4 * u); limb(canvas, p, path, 3.2f * u, TUNIC, sw * 0.8f)
        path.reset(); path.moveTo(7 * u, top + 3 * u); path.lineTo(8 * u - sx, 4 * u); limb(canvas, p, path, 3.2f * u, TUNIC, sw * 0.8f)
    }
    // scarf, in whatever colour you're wearing
    val sc = scarfColor()
    path.reset(); path.addRoundRect(-7 * u, top - 1 * u, 7 * u, top + 3 * u, 2 * u, 2 * u, Path.Direction.CW); inked(canvas, p, path, sc, sw * 0.8f)
    if (Gear.scarf == 4) { p.color = SCARF; for (k in -1..1) canvas.drawRect(k * 4 * u - 0.9f * u, top - 0.6f * u, k * 4 * u + 0.9f * u, top + 2.6f * u, p) }
    val tail = if (adult) 12f else 7f
    path.reset(); path.moveTo(-4 * u, top + 2 * u); path.quadTo(-9 * u, top + 6 * u + wave * u, -12 * u, top + tail * u + wave * 1.5f * u); path.lineTo(-8.5f * u, top + tail * u + wave * u); path.quadTo(-6 * u, top + 6 * u, -1 * u, top + 2 * u); path.close()
    inked(canvas, p, path, sc, sw * 0.8f)
    // head
    canvas.save(); canvas.translate(0f, top - 7 * u * hs); canvas.scale(hs, hs)
    for (s in floatArrayOf(-1f, 1f)) {
        path.reset(); path.moveTo(s * 7.5f * u, -3 * u); path.lineTo(s * 8.5f * u, -13 * u); path.lineTo(s * 2 * u, -7.5f * u); path.close(); inked(canvas, p, path, FUR, sw)
        p.color = argb(0xFFF4B59A); path.reset(); path.moveTo(s * 6.6f * u, -5 * u); path.lineTo(s * 7.3f * u, -10.5f * u); path.lineTo(s * 3.6f * u, -7.2f * u); path.close(); canvas.drawPath(path, p)
    }
    path.reset(); path.addOval(-9 * u, -9 * u, 9 * u, 7 * u, Path.Direction.CW); inked(canvas, p, path, FUR, sw)
    p.color = FUR_DK; for (k in -1..1) canvas.drawRect(k * 3 * u - 0.8f * u, -9 * u, k * 3 * u + 0.8f * u, -5.5f * u, p)
    p.color = argb(0xFFFFE2C4); canvas.drawOval(-4.5f * u, -0.5f * u, 4.5f * u, 6 * u, p)
    if (pose == 2) {
        p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK
        canvas.drawArc(-6 * u, -4.5f * u, -1.5f * u, -1 * u, 200f, 140f, false, p); canvas.drawArc(1.5f * u, -4.5f * u, 6 * u, -1 * u, 200f, 140f, false, p)
        p.style = Paint.Style.FILL
        path.reset(); path.addOval(-6 * u, 1 * u, 6 * u, 7 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFFC8743A), sw * 0.8f)
        p.color = argb(0xFF3A1E10); canvas.drawCircle(-2.5f * u, 4 * u, 0.9f * u, p); canvas.drawCircle(2.5f * u, 4 * u, 0.9f * u, p)
    } else {
        val blink = (t % 4.3f) < 0.12f
        if (blink) { p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawLine(-5.5f * u, -2.5f * u, -2 * u, -2.5f * u, p); canvas.drawLine(2 * u, -2.5f * u, 5.5f * u, -2.5f * u, p); p.style = Paint.Style.FILL }
        else { p.color = INK; canvas.drawOval(-5.5f * u, -5 * u, -2 * u, -0.5f * u, p); canvas.drawOval(2 * u, -5 * u, 5.5f * u, -0.5f * u, p)
            p.color = WHITE; canvas.drawCircle(-3.2f * u, -3.6f * u, 0.8f * u, p); canvas.drawCircle(4.2f * u, -3.6f * u, 0.8f * u, p) }
        p.color = argb(0xFFE88AA0); canvas.drawCircle(0f, 1 * u, 1 * u, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.7f; p.color = INK; canvas.drawArc(-2 * u, 1 * u, 0f, 3 * u, 0f, 180f, false, p); canvas.drawArc(0f, 1 * u, 2 * u, 3 * u, 0f, 180f, false, p); p.style = Paint.Style.FILL
    }
    if (Gear.hat > 0) drawHat(canvas, p, path, Gear.hat, u, sw)
    canvas.restore()
    canvas.restore()
}

/** The scarf you're wearing (cream unless Mossback sold you another). */
private fun scarfColor(): Int = Gear.SCARVES.getOrElse(Gear.scarf) { SCARF }

/**
 * A hat, drawn on a head whose middle is (0, -1), 18u wide, with ears up to -13u (the wanderer's,
 * in its own coordinates). 1 straw hat, 2 pointy hat, 3 paper crown, 4 leaf cap, 5 fishing hat, 6 little horns.
 */
private fun drawHat(canvas: Canvas, p: Paint, path: Path, kind: Int, u: Float, sw: Float) {
    when (kind) {
        1 -> {
            path.reset(); path.addOval(-16 * u, -11 * u, 16 * u, -5 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFFE8C872), sw)
            path.reset(); path.moveTo(-8 * u, -8 * u); path.cubicTo(-8 * u, -19 * u, 8 * u, -19 * u, 8 * u, -8 * u); path.close(); inked(canvas, p, path, argb(0xFFF0D488), sw)
            p.color = argb(0xFFB8402F); canvas.drawRect(-8 * u, -10.8f * u, 8 * u, -8.4f * u, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 0.7f * u; p.color = al(0xFF9A7A3A, 0.7f); canvas.drawArc(-13 * u, -10 * u, 13 * u, -6 * u, 20f, 140f, false, p); p.style = Paint.Style.FILL
        }
        2 -> {
            path.reset(); path.addOval(-13 * u, -10.5f * u, 13 * u, -5.5f * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFF2E3270), sw)
            path.reset(); path.moveTo(-8 * u, -8 * u); path.lineTo(8 * u, -8 * u); path.quadTo(5 * u, -18 * u, 10 * u, -27 * u); path.quadTo(-1 * u, -21 * u, -8 * u, -8 * u); path.close(); inked(canvas, p, path, argb(0xFF3B3F8A), sw)
            sparkle(canvas, p, path, -1.5f * u, -14 * u, 2.2f * u, GOLD_LT); sparkle(canvas, p, path, 4 * u, -20 * u, 1.5f * u, GOLD_LT)
            p.color = GOLD; canvas.drawCircle(10 * u, -27 * u, 1.4f * u, p)
        }
        3 -> {
            path.reset(); path.moveTo(-8 * u, -6.5f * u); path.lineTo(-8.5f * u, -15 * u); path.lineTo(-5 * u, -10.5f * u); path.lineTo(-2.5f * u, -16 * u); path.lineTo(0f, -11 * u)
            path.lineTo(2.5f * u, -16 * u); path.lineTo(5 * u, -10.5f * u); path.lineTo(8.5f * u, -15 * u); path.lineTo(8 * u, -6.5f * u); path.close(); inked(canvas, p, path, GOLD, sw)
            p.color = argb(0xFFE8455A); canvas.drawCircle(-4 * u, -8.5f * u, 1.2f * u, p); p.color = argb(0xFF5F9FE8); canvas.drawCircle(0f, -8.5f * u, 1.2f * u, p); p.color = argb(0xFF5FD38A); canvas.drawCircle(4 * u, -8.5f * u, 1.2f * u, p)
        }
        4 -> {
            path.reset(); path.moveTo(-11 * u, -7 * u); path.quadTo(-5 * u, -19 * u, 11 * u, -13 * u); path.quadTo(3 * u, -5 * u, -11 * u, -7 * u); path.close(); inked(canvas, p, path, argb(0xFF5FA84A), sw)
            p.style = Paint.Style.STROKE; p.strokeWidth = 0.9f * u; p.color = argb(0xFF2F6A2A); path.reset(); path.moveTo(-10 * u, -7.5f * u); path.quadTo(0f, -12 * u, 10 * u, -12.8f * u); canvas.drawPath(path, p)
            p.strokeWidth = 1.4f * u; p.color = argb(0xFF6A4A2A); canvas.drawLine(-11 * u, -7 * u, -13 * u, -5 * u, p); p.style = Paint.Style.FILL
        }
        5 -> {
            path.reset(); path.moveTo(-13 * u, -5.5f * u); path.lineTo(13 * u, -5.5f * u); path.lineTo(10 * u, -9 * u); path.lineTo(-10 * u, -9 * u); path.close(); inked(canvas, p, path, argb(0xFFA89868), sw)
            path.reset(); path.addRoundRect(-8 * u, -16 * u, 8 * u, -8 * u, 3 * u, 3 * u, Path.Direction.CW); inked(canvas, p, path, argb(0xFFB8A878), sw)
            p.color = argb(0xFF6A5A3A); canvas.drawRect(-8 * u, -10.5f * u, 8 * u, -8.8f * u, p)
            p.color = argb(0xFFE8455A); canvas.drawCircle(5 * u, -13 * u, 1.3f * u, p); p.color = argb(0xFFFFE07A); canvas.drawCircle(6.2f * u, -14 * u, 0.8f * u, p)
        }
        6 -> for (s in floatArrayOf(-1f, 1f)) {
            path.reset(); path.moveTo(s * 3 * u, -7.5f * u); path.quadTo(s * 4 * u, -16 * u, s * 10 * u, -18 * u); path.quadTo(s * 7 * u, -13 * u, s * 7 * u, -7 * u); path.close(); inked(canvas, p, path, argb(0xFFEDE3C8), sw)
        }
    }
}

/** A white goose. It knows what it did. */
private fun drawGoose(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, flip: Float, flying: Boolean = false, bell: Boolean = false) {
    val sw = 1.2f * u
    canvas.save(); canvas.translate(x, y); canvas.scale(flip, 1f)
    if (!flying) {
        val step = sin(t * 9f) * 2 * u
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * u; p.color = argb(0xFFF08A24)
        canvas.drawLine(-1 * u, 4 * u, -1 * u + step, 10 * u, p); canvas.drawLine(3 * u, 4 * u, 3 * u - step, 10 * u, p); p.style = Paint.Style.FILL
    }
    val flap = if (flying) sin(t * 18f) * 8 * u else 0f
    path.reset(); path.addOval(-9 * u, -5 * u, 8 * u, 6 * u, Path.Direction.CW); inked(canvas, p, path, WHITE, sw)
    path.reset(); path.moveTo(-6 * u, -2 * u); path.quadTo(-12 * u, -3 * u, -13 * u, -6 * u); path.lineTo(-6 * u, 1 * u); path.close(); inked(canvas, p, path, argb(0xFFE6E2DA), sw)
    if (flying) { path.reset(); path.moveTo(-3 * u, -2 * u); path.lineTo(1 * u, -12 * u - flap); path.lineTo(5 * u, -2 * u); path.close(); inked(canvas, p, path, argb(0xFFEDEAE2), sw) }
    path.reset(); path.moveTo(5 * u, -1 * u); path.quadTo(8 * u, -8 * u, 7 * u, -14 * u); limb(canvas, p, path, 3.4f * u, WHITE, sw)
    path.reset(); path.addCircle(7.5f * u, -15 * u, 3.4f * u, Path.Direction.CW); inked(canvas, p, path, WHITE, sw)
    path.reset(); path.moveTo(10 * u, -16 * u); path.lineTo(15 * u, -14.5f * u); path.lineTo(10 * u, -13.2f * u); path.close(); inked(canvas, p, path, argb(0xFFF08A24), sw * 0.8f)
    p.color = INK; canvas.drawCircle(8.4f * u, -15.8f * u, 0.9f * u, p)
    if (bell) {
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * u; p.color = argb(0xFFB8402F); canvas.drawLine(5.2f * u, -8.5f * u, 9.4f * u, -9.5f * u, p); p.style = Paint.Style.FILL
        path.reset(); path.addCircle(7.6f * u, -6.6f * u, 1.9f * u, Path.Direction.CW); inked(canvas, p, path, GOLD, 0.8f * u)
    }
    canvas.restore()
}

/** Leaf colours for a low-poly tree in a season: lit side, shaded side. Some trees blossom in spring. */
private fun treeColors(season: Int, k: Int): IntArray = when (season) {
    Seasons.WINTER -> intArrayOf(argb(0xFF3F6A4A), argb(0xFF2A4A36))
    Seasons.SPRING -> if (k % 3 == 0) intArrayOf(argb(0xFFF2B8CC), argb(0xFFD890B0)) else intArrayOf(argb(0xFF4E9A4A), argb(0xFF2F6A3A))
    Seasons.FALL -> when (k % 3) { 0 -> intArrayOf(argb(0xFFD8742A), argb(0xFFA84A22)); 1 -> intArrayOf(argb(0xFFE8B83A), argb(0xFFB8862A)); else -> intArrayOf(argb(0xFFB84A2A), argb(0xFF8A321E)) }
    else -> intArrayOf(argb(0xFF2F6A3A), argb(0xFF1F4A2A))
}

/** Things drifting down for the season: snow in winter, petals in spring, leaves in autumn. Nothing in summer. */
private fun seasonFall(canvas: Canvas, p: Paint, path: Path, w: Float, h: Float, t: Float, d: Float, n: Int, season: Int = Seasons.now()) {
    if (season == Seasons.SUMMER) return
    val r = java.util.Random(77)
    val count = if (season == Seasons.WINTER) n else maxOf(4, n / 3)
    repeat(count) { k ->
        val speed = (season.let { if (it == Seasons.WINTER) 16f else 22f } + r.nextFloat() * 20f) * d
        val x = ((r.nextFloat() * w + sin(t * 0.7f + k) * 14 * d + t * (if (season == Seasons.WINTER) 4f else 12f) * d) % w + w) % w
        val y = (r.nextFloat() * h + t * speed) % (h + 20 * d) - 10 * d
        when (season) {
            Seasons.WINTER -> { p.color = al(WHITE, 0.45f + r.nextFloat() * 0.45f); canvas.drawCircle(x, y, (0.9f + r.nextFloat() * 1.6f) * d, p) }
            else -> {
                val c = if (season == Seasons.SPRING) (if (k % 2 == 0) argb(0xFFF6C8D8) else argb(0xFFFFE6EE)) else intArrayOf(argb(0xFFD8742A), argb(0xFFE8B83A), argb(0xFFB84A2A))[k % 3]
                canvas.save(); canvas.translate(x, y); canvas.rotate(t * (60f + k * 9f) + k * 40f)
                p.color = al(c, 0.9f); val sz = (if (season == Seasons.SPRING) 2.6f else 3.6f) * d
                path.reset(); path.moveTo(-sz, 0f); path.quadTo(0f, -sz * 0.8f, sz, 0f); path.quadTo(0f, sz * 0.8f, -sz, 0f); path.close(); canvas.drawPath(path, p)
                canvas.restore()
            }
        }
    }
}

/** A low-poly landscape, rendered once per size, time of day and season: sky, sun or moon, mountains, hills, a field, and fog. */
private fun landscape(w: Int, h: Int, d: Float, ph: Int, horizon: Float, seed: Long, trees: Boolean, orb: Boolean = true, season: Int = Seasons.now()): Bitmap {
    val winter = season == Seasons.WINTER
    val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
    val wf = w.toFloat(); val hf = h.toFloat()
    val sky = Sky.colors(ph); val (tc, tk) = Sky.tint(ph)
    fun land(col: Int) = mixc(col, tc, tk)
    q.shader = LinearGradient(0f, 0f, 0f, horizon, sky, floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, wf, horizon + 2f, q); q.shader = null
    val r = java.util.Random(seed)
    if (ph == Sky.NIGHT || ph == Sky.DUSK || ph == Sky.DAWN) {
        val n = if (ph == Sky.NIGHT) 120 else 30
        repeat(n) { q.color = al(WHITE, (0.3f + r.nextFloat() * 0.7f) * (if (ph == Sky.NIGHT) 1f else 0.5f)); c.drawCircle(r.nextFloat() * wf, r.nextFloat() * horizon * 0.8f, (0.4f + r.nextFloat() * 1.1f) * d, q) }
    }
    if (orb) {
    // sun or moon, as a low-poly disc
    val (bx, by, br) = when (ph) {
        Sky.DAWN -> listOf(wf * 0.2f, horizon * 0.82f, 26 * d)
        Sky.DAY -> listOf(wf * 0.78f, horizon * 0.25f, 18 * d)
        Sky.DUSK -> listOf(wf * 0.74f, horizon * 0.86f, 34 * d)
        else -> listOf(wf * 0.8f, horizon * 0.22f, 20 * d)
    }
    val bcol = when (ph) { Sky.DAWN -> argb(0xFFFFD6A0); Sky.DAY -> argb(0xFFFFF4C4); Sky.DUSK -> argb(0xFFFF8A3A); else -> argb(0xFFE8E8DA) }
    q.shader = RadialGradient(bx, by, br * 3.2f, intArrayOf(al(bcol, 0.45f), al(bcol, 0f)), null, Shader.TileMode.CLAMP); c.drawCircle(bx, by, br * 3.2f, q); q.shader = null
    val disc = Path()
    for (k in 0 until 12) { val a = k * PI.toFloat() / 6; if (k == 0) disc.moveTo(bx + cos(a) * br, by + sin(a) * br) else disc.lineTo(bx + cos(a) * br, by + sin(a) * br) }
    disc.close(); q.color = bcol; c.drawPath(disc, q)
    q.color = al(WHITE, 0.25f); c.drawCircle(bx - br * 0.3f, by - br * 0.3f, br * 0.35f, q)
    if (ph == Sky.NIGHT) { q.color = al(0xFFB8B8AA, 0.6f); c.drawCircle(bx + br * 0.3f, by + br * 0.1f, br * 0.18f, q); c.drawCircle(bx - br * 0.2f, by + br * 0.35f, br * 0.12f, q) }
    }
    // two ranges of faceted mountains, lit from the left, with fog in front of each
    fun range(base: Float, hmin: Float, hmax: Float, colL: Int, colR: Int, count: Int) {
        var x = -wf * 0.1f
        while (x < wf * 1.1f) {
            val wd = wf / count * (0.8f + r.nextFloat() * 0.6f); val pk = base - (hmin + r.nextFloat() * (hmax - hmin))
            val px = x + wd * (0.35f + r.nextFloat() * 0.3f)
            val a = Path().apply { moveTo(x, base); lineTo(px, pk); lineTo(px + wd * 0.08f, base); close() }
            val b = Path().apply { moveTo(px, pk); lineTo(x + wd, base); lineTo(px + wd * 0.08f, base); close() }
            q.color = land(colL); c.drawPath(a, q); q.color = land(colR); c.drawPath(b, q)
            if ((pk < base - hmax * 0.7f && ph != Sky.NIGHT) || (winter && pk < base - hmax * 0.35f)) { q.color = land(argb(0xFFF2F2EC)); c.drawPath(Path().apply { moveTo(px, pk); lineTo(px - wd * 0.08f, pk + (base - pk) * 0.22f); lineTo(px + wd * 0.1f, pk + (base - pk) * 0.25f); close() }, q) }
            x += wd * 0.75f
        }
        q.shader = LinearGradient(0f, base - hmax * 0.5f, 0f, base, al(sky[2], 0f), al(sky[2], 0.55f), Shader.TileMode.CLAMP); c.drawRect(0f, base - hmax * 0.5f, wf, base, q); q.shader = null
    }
    range(horizon, 30 * d, 80 * d, argb(0xFF6F7FA0), argb(0xFF4E5C7C), 5)
    // rolling hills, flat-shaded strips
    val hillTop = horizon + (hf - horizon) * 0.05f
    val pts = ArrayList<Pair<Float, Float>>()
    var hx = 0f
    while (hx <= wf + 30 * d) { pts.add(hx to hillTop - r.nextFloat() * 26 * d); hx += (26 + r.nextFloat() * 30) * d }
    for (i in 0 until pts.size - 1) {
        val (x1, y1) = pts[i]; val (x2, y2) = pts[i + 1]
        val slope = (y2 - y1) / (x2 - x1)
        val lit = (0.5f + slope * 2f).coerceIn(0f, 1f)
        val base = when (season) {
            Seasons.WINTER -> mixc(argb(0xFFF0F4F8), argb(0xFFC2CED8), lit)
            Seasons.FALL -> mixc(argb(0xFFB0923A), argb(0xFF7E6228), lit)
            Seasons.SPRING -> mixc(argb(0xFF62A452), argb(0xFF387838), lit)
            else -> mixc(argb(0xFF4E8A4A), argb(0xFF2F6A3A), lit)
        }
        q.color = land(base); c.drawPath(Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x2, hf); lineTo(x1, hf); close() }, q)
    }
    // the field: a mesh of flat-shaded triangles getting larger toward the viewer
    var y = hillTop + 10 * d; var rowH = 8 * d; var row = 0
    while (y < hf) {
        var x = if (row % 2 == 0) 0f else -rowH * 0.9f
        val cw = rowH * 1.8f
        while (x < wf) {
            val g = when (season) {
                Seasons.WINTER -> mixc(argb(0xFFF4F8FB), argb(0xFFD2DCE6), r.nextFloat())
                Seasons.FALL -> mixc(argb(0xFFC8A84A), argb(0xFF9C7832), r.nextFloat())
                Seasons.SPRING -> mixc(argb(0xFF7ABA5A), argb(0xFF4E8A42), r.nextFloat())
                else -> mixc(argb(0xFF5E9E4E), argb(0xFF3E7A3A), r.nextFloat())
            }
            q.color = land(g); c.drawPath(Path().apply { moveTo(x, y); lineTo(x + cw, y); lineTo(x + cw * 0.5f, y + rowH); close() }, q)
            q.color = land(mixc(g, argb(0xFF1E3A22), 0.18f)); c.drawPath(Path().apply { moveTo(x + cw, y); lineTo(x + cw * 1.5f, y + rowH); lineTo(x + cw * 0.5f, y + rowH); close() }, q)
            x += cw
        }
        // flowers in spring and summer, a few frosty glints in winter
        if (season == Seasons.SPRING || season == Seasons.SUMMER) repeat((wf / (rowH * 3f)).toInt()) {
            q.color = land(intArrayOf(argb(0xFFFFFFFF), argb(0xFFFFE07A), argb(0xFFF2A8C8), argb(0xFFC9B6FF))[r.nextInt(4)])
            c.drawCircle(r.nextFloat() * wf, y + r.nextFloat() * rowH, maxOf(0.8f * d, rowH * 0.09f), q)
        } else if (winter) repeat((wf / (rowH * 5f)).toInt()) { q.color = al(WHITE, 0.7f); c.drawCircle(r.nextFloat() * wf, y + r.nextFloat() * rowH, maxOf(0.6f * d, rowH * 0.05f), q) }
        y += rowH; rowH *= 1.22f; row++
    }
    // low-poly trees on the hills
    if (trees) repeat(9) { n ->
        val tx = r.nextFloat() * wf; val ty = hillTop + r.nextFloat() * 30 * d; val th = (24 + r.nextFloat() * 26) * d
        val tc2 = treeColors(season, n)
        q.color = land(argb(0xFF5A3A22)); c.drawRect(tx - 2 * d, ty - th * 0.25f, tx + 2 * d, ty + 2 * d, q)
        for (k in 0..2) {
            val ly = ty - th * 0.2f - k * th * 0.25f; val lw = th * (0.42f - k * 0.1f)
            q.color = land(tc2[0]); c.drawPath(Path().apply { moveTo(tx - lw, ly); lineTo(tx, ly - th * 0.38f); lineTo(tx, ly); close() }, q)
            q.color = land(tc2[1]); c.drawPath(Path().apply { moveTo(tx, ly - th * 0.38f); lineTo(tx + lw, ly); lineTo(tx, ly); close() }, q)
            if (winter) { q.color = land(argb(0xFFF4F8FB)); c.drawPath(Path().apply { moveTo(tx - lw * 0.45f, ly - th * 0.21f); lineTo(tx, ly - th * 0.38f); lineTo(tx + lw * 0.45f, ly - th * 0.21f); lineTo(tx, ly - th * 0.26f); close() }, q) }
        }
    }
    // distance fog over everything near the horizon
    q.shader = LinearGradient(0f, horizon - 30 * d, 0f, horizon + (hf - horizon) * 0.35f, intArrayOf(al(sky[2], 0f), al(sky[2], 0.4f), al(sky[2], 0f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    c.drawRect(0f, horizon - 30 * d, wf, horizon + (hf - horizon) * 0.35f, q); q.shader = null
    return bm
}

// =================================================================== the chrome

/** Every panel and button: dark glass with a gold double border and gold studs at the corners. */
class SongPanel(private val d: Float, private val fill: Int, private val radiusDp: Float) : Drawable() {
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val innerP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val studP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD }
    private val shadeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = al(0xFF000000, 0.35f) }
    private val rect = RectF(); private val inner = RectF(); private val shade = RectF()
    private var rad = 0f; private var big = false; private var solid = true
    private val stud = Path()

    override fun onBoundsChange(bounds: Rect) {
        solid = Color.alpha(fill) == 255
        big = solid && bounds.height() >= 36 * d && bounds.width() >= 36 * d
        val off = if (big) 2.5f * d else 0f
        rect.set(bounds.left + 1f * d, bounds.top + 1f * d, bounds.right - 1f * d - off, bounds.bottom - 1f * d - off)
        shade.set(rect); shade.offset(off, off)
        rad = if (radiusDp >= 40f) minOf(rect.width(), rect.height()) / 2 else minOf(radiusDp * d, rect.height() / 3)
        inner.set(rect.left + 3.5f * d, rect.top + 3.5f * d, rect.right - 3.5f * d, rect.bottom - 3.5f * d)
        val goldFill = fill == C.GEM || fill == GOLD
        fillP.shader = if (solid) LinearGradient(0f, rect.top, 0f, rect.bottom,
            if (goldFill) GOLD_LT else mixc(fill, WHITE, 0.07f), if (goldFill) GOLD_DK else mixc(fill, INK, 0.25f), Shader.TileMode.CLAMP) else null
        fillP.color = fill
        lineP.strokeWidth = (if (big) 1.5f else 1.1f) * d; lineP.color = if (goldFill) argb(0xFF5A4210) else al(GOLD, 0.9f)
        innerP.strokeWidth = 0.8f * d; innerP.color = if (goldFill) al(WHITE, 0.45f) else al(GOLD, 0.28f)
        stud.reset()
        if (big && radiusDp < 40f) {
            val s = 2.6f * d; val i = 3.5f * d
            for ((cx, cy) in listOf(rect.left + i to rect.top + i, rect.right - i to rect.top + i, rect.left + i to rect.bottom - i, rect.right - i to rect.bottom - i)) {
                stud.moveTo(cx, cy - s); stud.lineTo(cx + s, cy); stud.lineTo(cx, cy + s); stud.lineTo(cx - s, cy); stud.close()
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (rect.width() < 2f) return
        if (big) canvas.drawRoundRect(shade, rad, rad, shadeP)
        canvas.drawRoundRect(rect, rad, rad, fillP)
        if (!solid) return
        canvas.drawRoundRect(rect, rad, rad, lineP)
        if (big) canvas.drawRoundRect(inner, maxOf(0f, rad - 3.5f * d), maxOf(0f, rad - 3.5f * d), innerP)
        if (!stud.isEmpty) canvas.drawPath(stud, studP)
    }
    override fun setAlpha(alpha: Int) { fillP.alpha = Color.alpha(fill) * alpha / 255; lineP.alpha = alpha; studP.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { fillP.colorFilter = cf; lineP.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** The window behind everything: the low-poly world at the real time of day. */
class Twilight(private val d: Float) : Drawable() {
    private var cache: Bitmap? = null
    private var cachedPhase = -1
    private var cachedSeason = -1
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val shade = Paint()

    private fun build() {
        val w = bounds.width() / 2; val h = bounds.height() / 2
        if (w <= 0 || h <= 0) { cache = null; return }
        cachedPhase = Sky.phase(); cachedSeason = Seasons.now()
        cache = landscape(w, h, d / 2f, cachedPhase, h * 0.52f, 21L, true, orb = false, season = cachedSeason)
    }
    override fun onBoundsChange(bounds: Rect) { build() }
    override fun draw(canvas: Canvas) {
        if (cache == null || cachedPhase != Sky.phase() || cachedSeason != Seasons.now()) build()
        val bm = cache
        if (bm == null) { canvas.drawColor(argb(0xFF0E1A16)); return }
        dst.set(bounds); canvas.drawBitmap(bm, null, dst, p)
        // darken it so the panels read well
        shade.shader = LinearGradient(0f, dst.top, 0f, dst.bottom, intArrayOf(al(0xFF0A1310, 0.25f), al(0xFF0A1310, 0.55f), al(0xFF0A1310, 0.78f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(dst, shade)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/** The wisp drifts around behind everything, trailing sparkles; fireflies come out at night; songs can bring rain. */
class WispDrift(ctx: Context) : Ticking(ctx, 33L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val trail = ArrayDeque<FloatArray>()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        if (calm) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val now = System.currentTimeMillis()
        val dance = Sky.dancing(now)
        val x: Float; val y: Float
        if (dance) { x = w * 0.5f + cos(t * 4f) * w * 0.3f; y = h * 0.35f + sin(t * 8f) * h * 0.12f }
        else { x = w * (0.5f + 0.4f * sin(t * 0.21f) * cos(t * 0.09f)); y = h * (0.32f + 0.24f * sin(t * 0.17f + 1f)) }
        trail.addLast(floatArrayOf(x, y, t)); while (trail.size > 16) trail.removeFirst()
        val ph = Sky.phase(now)
        val season = Seasons.now()
        seasonFall(canvas, p, path, w, h, t, d, 46, season)
        if ((ph == Sky.NIGHT || ph == Sky.DUSK) && season != Seasons.WINTER) {
            val r = java.util.Random(5)
            repeat(14) { k ->
                val fx = (r.nextFloat() * w + sin(t * 0.3f + k) * 30 * d) % w; val fy = h * (0.3f + r.nextFloat() * 0.65f) + cos(t * 0.4f + k * 2) * 20 * d
                val a = (0.5f + 0.5f * sin(t * (1.5f + k * 0.13f) + k)).coerceIn(0f, 1f)
                p.color = al(0xFFD8FF7A, a * 0.7f); canvas.drawCircle(fx, fy, 1.8f * d, p)
                p.color = al(0xFFD8FF7A, a * 0.18f); canvas.drawCircle(fx, fy, 6 * d, p)
            }
        }
        for ((i, q) in trail.withIndex()) { val a = i / trail.size.toFloat(); sparkle(canvas, p, path, q[0], q[1], (1.5f + a * 2.5f) * d, al(GOLD_LT, a * 0.5f)) }
        drawWisp(canvas, p, x, y, 0.8f * d, t, 0.85f)
        if (Sky.raining(now)) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * d; p.color = al(0xFFB8C8D8, 0.35f)
            val r = java.util.Random(9)
            repeat(90) { val rx = r.nextFloat() * w; val ry = (r.nextFloat() * h + t * 900 * d) % h; canvas.drawLine(rx, ry, rx - 4 * d, ry + 14 * d, p) }
            p.style = Paint.Style.FILL
        }
    }
}

/** The header: a place-name title card, with hearts and glimmers like a heads-up display. */
class PlaceCard(ctx: Context, private val title: String, private val sub: String, private val hearts: Int, private val glimmers: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { contentDescription = "$title. $sub. $hearts hearts, $glimmers glimmers."; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        // hearts across the top left, glimmers at the top right
        val hr = 7.5f * d
        for (k in 0 until hearts.coerceIn(1, 12)) {
            val row = k / 8; val col = k % 8
            heart(canvas, p, path, 10 * d + hr + col * (hr * 2.4f), 12 * d + hr + row * hr * 2.3f, hr, 1f, d)
        }
        gem(canvas, p, path, w - 64 * d, 20 * d, 8 * d, argb(0xFF5FD38A))
        tp.typeface = Rune.title; tp.textSize = 15 * d; tp.color = TEXT; tp.textAlign = Paint.Align.LEFT
        canvas.drawText("$glimmers", w - 52 * d, 25.5f * d, tp)
        // the place name, between two gold rules
        val cy = h * 0.6f
        tp.typeface = Rune.title; tp.textSize = 26 * d; tp.letterSpacing = 0.08f
        val fit = w * 0.72f
        if (tp.measureText(title) > fit) tp.textSize *= fit / tp.measureText(title)
        val tw = tp.measureText(title)
        tp.textAlign = Paint.Align.CENTER
        tp.color = al(INK, 0.7f); canvas.drawText(title, w / 2 + 1.5f * d, cy + 1.5f * d, tp)
        tp.color = TEXT; canvas.drawText(title, w / 2, cy, tp)
        tp.letterSpacing = 0f
        val ly = cy - tp.textSize * 0.32f
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d
        p.shader = LinearGradient(8 * d, 0f, w / 2 - tw / 2 - 10 * d, 0f, al(GOLD, 0f), GOLD, Shader.TileMode.CLAMP); canvas.drawLine(8 * d, ly, w / 2 - tw / 2 - 10 * d, ly, p)
        p.shader = LinearGradient(w / 2 + tw / 2 + 10 * d, 0f, w - 8 * d, 0f, GOLD, al(GOLD, 0f), Shader.TileMode.CLAMP); canvas.drawLine(w / 2 + tw / 2 + 10 * d, ly, w - 8 * d, ly, p)
        p.shader = null; p.style = Paint.Style.FILL; p.color = GOLD
        for (sx in floatArrayOf(-1f, 1f)) { val x = w / 2 + sx * (tw / 2 + 6 * d); path.reset(); path.moveTo(x, ly - 3 * d); path.lineTo(x + 3 * d, ly); path.lineTo(x, ly + 3 * d); path.lineTo(x - 3 * d, ly); path.close(); canvas.drawPath(path, p) }
        tp.typeface = Typeface.create("serif", Typeface.ITALIC); tp.textSize = 12.5f * d; tp.color = SUBT
        canvas.drawText("~ $sub ~", w / 2, cy + 22 * d, tp)
        tp.textAlign = Paint.Align.LEFT
    }
}

private fun placeWords(t: String): Pair<String, String> = when (t) {
    "notecard" -> "The Journal" to "where every quest is written down"
    "search" -> "The Map" to "find anything you've ever written"
    "plugins" -> "The Satchel" to "tools for the road"
    "settings" -> "Camp" to "rest, and change your gear"
    else -> t.replaceFirstChar { it.uppercase() } to "somewhere on the road"
}

internal fun MainActivity.songHeader(t: String, right: List<View>) {
    val (title, sub) = placeWords(t)
    content.addView(PlaceCard(this, title, sub, 3, Purse.get(this)), lin(-1, dp(112)).apply { setMargins(0, dp(2), 0, dp(if (right.isEmpty()) 14 else 4)) })
    if (right.isNotEmpty()) {
        val r = row()
        r.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        right.forEach { r.addView(it, lin(-2, -2).apply { setMargins(dp(6), 0, 0, 0) }) }
        content.addView(r, lpm(0, 12))
    }
}

/** A round gem behind a tab's icon: dark stone, or lit gold when selected. */
private class TabGem(private val d: Float, private val on: Boolean) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val b = bounds; val cx = b.exactCenterX(); val cy = b.exactCenterY(); val r = minOf(b.width(), b.height()) / 2f - 2 * d
        if (on) { p.shader = RadialGradient(cx, cy, r * 1.6f, intArrayOf(al(GOLD_LT, 0.5f), al(GOLD, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, cy, r * 1.6f, p) }
        p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.4f,
            if (on) intArrayOf(GOLD_LT, GOLD, GOLD_DK) else intArrayOf(argb(0xFF2E4A3C), argb(0xFF1A2C24), argb(0xFF0A1310)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = if (on) argb(0xFF5A4210) else GOLD; canvas.drawCircle(cx, cy, r, p); p.style = Paint.Style.FILL
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

internal fun MainActivity.songTabs() {
    val d = resources.displayMetrics.density
    tabs.setBackgroundColor(argb(0xFF0A1310))
    tabs.addView(View(this).apply { background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(al(GOLD, 0f), GOLD, al(GOLD, 0f))) }, lin(-1, dp(2)))
    val r = row()
    r.setPadding(dp(6), dp(8), dp(6), dp(8))
    val items = listOf(
        Triple(MainActivity.Tab.NOTES, "Journal", R.drawable.ic_tab_notes),
        Triple(MainActivity.Tab.SEARCH, "Map", R.drawable.ic_tab_search),
        Triple(MainActivity.Tab.PLUGINS, "Satchel", R.drawable.ic_tab_plugins),
        Triple(MainActivity.Tab.SETTINGS, "Camp", R.drawable.ic_paw))
    items.forEach { (t, name, ic) ->
        val on = tab == t
        val c = col().apply { gravity = Gravity.CENTER }
        val g = FrameLayout(this)
        g.background = TabGem(d, on)
        g.addView(icon(ic, 20, if (on) INK else TEXT), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        c.addView(g, lin(dp(42), dp(42)))
        c.addView(TextView(this).apply {
            text = name.uppercase(); textSize = 10f; setTextColor(if (on) GOLD else SUBT); typeface = Rune.title; letterSpacing = 0.06f; isSingleLine = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lin(-2, -2).apply { setMargins(0, dp(2), 0, 0) })
        c.asButton(if (on) "${name.lowercase()} tab, selected" else "${name.lowercase()} tab")
        c.isSelected = on
        c.onTap { if (tab != t) { tab = t; render() } else sv.smoothScrollTo(0, 0) }
        r.addView(c, lin(0, -2, 1f))
    }
    tabs.addView(r)
}

// =================================================================== sound, made in code

/** The ocarina's voice and the rest of the theme's little sounds. */
private object Wind {
    private const val SR = Synth.RATE
    /** The six notes: C5 D5 E5 G5 A5 C6, a pentatonic scale with an octave on top. */
    val NOTES = intArrayOf(72, 74, 76, 79, 81, 84)
    private val cache = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()

    /** A soft, breathy ocarina tone with a slow vibrato. */
    fun tone(midi: Int, sec: Float = 0.6f): FloatArray = cache.getOrPut(midi * 1000 + (sec * 100).toInt()) {
        val n = (SR * sec).toInt(); val b = FloatArray(n)
        val f = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
        var ph = 0.0; var lp = 0.0
        val rnd = java.util.Random(midi.toLong())
        for (i in 0 until n) {
            val t = i.toDouble() / SR
            val vib = 1 + 0.007 * Math.sin(2 * Math.PI * 5.3 * t) * minOf(1.0, t * 2.5)
            ph += 2 * Math.PI * f * vib / SR
            val env = minOf(1.0, t / 0.05) * (if (t > sec - 0.14) maxOf(0.0, (sec - t) / 0.14) else 1.0)
            lp += ((rnd.nextDouble() * 2 - 1) - lp) * 0.07
            val v = Math.sin(ph) * 0.82 + Math.sin(ph * 2) * 0.1 + Math.sin(ph * 3) * 0.035 + lp * 0.09 * (0.5 + 0.5 * Math.exp(-t * 8))
            b[i] = (v * env * 0.42).toFloat()
        }
        b
    }

    /** Several buffers laid out one after another, [step] seconds apart, mixed into one. */
    fun seq(parts: List<Pair<FloatArray, Float>>, step: Float): FloatArray {
        val st = (SR * step).toInt()
        val len = parts.indices.maxOfOrNull { it * st + parts[it].first.size } ?: 1
        val out = FloatArray(len)
        for ((i, pr) in parts.withIndex()) { val off = i * st; for (j in pr.first.indices) out[off + j] += pr.first[j] * pr.second }
        return out
    }

    val honk: FloatArray by lazy {
        val n = (SR * 0.32f).toInt(); val b = FloatArray(n); var ph = 0.0
        for (i in 0 until n) { val t = i.toDouble() / SR; val f = 300 - 120 * t; ph += f / SR
            val saw = 2 * (ph - Math.floor(ph)) - 1; val sq = if (Math.sin(2 * Math.PI * ph * 2) > 0) 0.4 else -0.4
            b[i] = ((saw * 0.5 + sq) * Math.exp(-t * 4) * minOf(1.0, t * 80) * 0.35).toFloat() }
        b
    }
    val crackle: FloatArray by lazy {
        val n = (SR * 0.5f).toInt(); val b = FloatArray(n); val r = java.util.Random(4)
        var k = 0
        while (k < n) { val len = 40 + r.nextInt(160); val amp = 0.2f + r.nextFloat() * 0.5f; for (j in 0 until len) { if (k + j < n) b[k + j] += (r.nextFloat() * 2 - 1) * amp * (1 - j / len.toFloat()) }; k += len + r.nextInt(1800) }
        b
    }
    val swish: FloatArray by lazy {
        val n = (SR * 0.14f).toInt(); val b = FloatArray(n); val r = java.util.Random(2); var hp = 0f; var last = 0f
        for (i in 0 until n) { val f = i / n.toFloat(); val x = r.nextFloat() * 2 - 1; hp = 0.7f * (hp + x - last); last = x; b[i] = hp * sin(f * PI.toFloat()) * 0.5f }
        b
    }
    val crunch: FloatArray by lazy {
        val n = (SR * 0.25f).toInt(); val b = FloatArray(n); val r = java.util.Random(8); var lp = 0f
        for (i in 0 until n) { val t = i / SR.toFloat(); lp += ((r.nextFloat() * 2 - 1) - lp) * 0.35f; b[i] = lp * kotlin.math.exp(-t * 18f) * 0.8f }
        b
    }
    val ouch: FloatArray by lazy {
        val n = (SR * 0.22f).toInt(); val b = FloatArray(n); var ph = 0.0
        for (i in 0 until n) { val t = i.toDouble() / SR; ph += (520 - 900 * t) / SR; b[i] = ((if (ph - Math.floor(ph) < 0.5) 1.0 else -1.0) * Math.exp(-t * 9) * 0.22).toFloat() }
        b
    }
    /** A rising "that worked" figure: four notes of a major chord, then a sparkle. */
    val solved: FloatArray by lazy { seq(listOf(Sounds.bell(Sounds.midi(72), 0.5f) to 0.5f, Sounds.bell(Sounds.midi(76), 0.5f) to 0.5f, Sounds.bell(Sounds.midi(79), 0.5f) to 0.5f, Sounds.bell(Sounds.midi(84), 0.9f) to 0.6f, Sounds.bell(Sounds.midi(91), 0.6f) to 0.25f), 0.11f) }
    /** The chest: a slow rising run, then a held chord. */
    val treasure: FloatArray by lazy {
        val run = listOf(67, 71, 74, 79, 83).map { Sounds.bell(Sounds.midi(it), 0.5f) to 0.4f }
        val chord = FloatArray((SR * 1.2f).toInt())
        for (m in intArrayOf(79, 83, 86)) { val x = Sounds.bell(Sounds.midi(m), 1.2f); for (i in chord.indices) if (i < x.size) chord[i] += x[i] * 0.35f }
        seq(run + listOf(chord to 1f), 0.13f)
    }
}

// =================================================================== the camp (home)

object Camp {
    val WISP = listOf(
        "Psst. Over here. …That's it, that's all. Hi.",
        "Did you save? You should save. I'm just saying.",
        "The fire's nice. I'm nicer. Glowier, anyway.",
        "There's a shrine past the field. Bring a sword. Or a stick.",
        "I read your notes. Kidding. I can't read. I'm a light.",
        "Play something on the ocarina. I like the one about clouds.",
        "Don't tap the goose. I'm serious about the goose.",
        "Every hero needs a list. Yours lives on a card. Neat.",
        "I'll be right here. Floating. Helpfully.",
        "It's %s. Good time for an adventure. Or a nap.")
    val FIRE = listOf("The fire crackles. Very cosy.", "You poke the fire. It pokes back, with sparks.", "Someone should roast something. Nobody does.", "The fire warms your paws.")
    val HERO = listOf("The wanderer waves.", "The wanderer is resting. Adventuring is tiring.", "The wanderer hums something. You almost know it.", "The wanderer checks their satchel. Still there.")
    val GOOSE = listOf("Honk.", "Honk!", "The goose looks at you.", "HONK.", "The goose is losing patience.", "The goose has had enough of you.")
}

/** Camp at the edge of the field: a low-poly world, a fire, the wanderer, the wisp, and a goose. Tap things. */
class CampScene(ctx: Context) : SoundView(ctx, 33L) {
    var onWisp: (() -> Unit)? = null
    var onHonk: (() -> Unit)? = null
    /** Tapping Mossback twice opens his cart. */
    var onShop: (() -> Unit)? = null
    private var mossT = -99f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private var bg: Bitmap? = null
    private var bgPhase = -1
    private var msg = if (Seasons.now() == Seasons.WINTER) "Snow on the field. The fire's extra welcome tonight." else ""; private var msgT = 0f
    private var gooseX = 0.78f; private var gooseDir = -1f; private var gooseTaps = 0; private var gooseLast = 0f
    private val sparks = ArrayList<FloatArray>()
    private val swarm = ArrayList<FloatArray>()
    private var wi = 0

    init {
        isClickable = true
        contentDescription = Personality.Say.SONG_DESC
    }

    private fun say(s: String) { msg = s; msgT = t; contentDescription = s }

    override fun performClick(): Boolean { super.performClick(); talkWisp(); return true }

    private fun talkWisp() {
        val line = Camp.WISP[wi % Camp.WISP.size]; wi++
        say(if (line.contains("%s")) line.format(Sky.NAMES[Sky.phase()]) else line)
        synth.play(Sounds.bell(Sounds.midi(91), 0.6f), 0.35f)
        onWisp?.invoke()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val (wx, wy) = wispAt(w, h, d)
        val ground = h * 0.74f
        when {
            hypot(e.x - wx, e.y - wy) < 34 * d -> talkWisp()
            hypot(e.x - gooseX * w, e.y - (h * 0.9f - 6 * d)) < 30 * d -> honk()
            hypot(e.x - w * 0.76f, e.y - (ground - 30 * d)) < 34 * d -> {
                if (t - mossT < 6f && onShop != null) { mossT = -99f; onShop?.invoke() }
                else { mossT = t; say("Mossback: Fine wares, freshly dusted! Tap me again to have a look."); synth.play(Wind.tone(Wind.NOTES[2], 0.35f), 0.4f) }
            }
            hypot(e.x - w * 0.52f, e.y - (ground - 8 * d)) < 34 * d -> {
                say(Camp.FIRE.random()); synth.play(Wind.crackle, 0.6f)
                repeat(18) { sparks.add(floatArrayOf(w * 0.52f + (rnd.nextFloat() - 0.5f) * 14 * d, ground - 12 * d, (rnd.nextFloat() - 0.5f) * 60 * d, -(60 + rnd.nextFloat() * 120) * d, 0f)) }
            }
            else -> { say(Camp.HERO.random()); synth.play(Wind.tone(Wind.NOTES[rnd.nextInt(6)], 0.4f), 0.5f) }
        }
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        return true
    }

    private fun honk() {
        if (t - gooseLast > 20f) gooseTaps = 0
        gooseLast = t; gooseTaps++
        synth.play(Wind.honk, 0.7f)
        if (Gear.has("bell")) synth.play(Sounds.bell(Sounds.midi(96), 0.5f), 0.35f)
        if (gooseTaps >= 8) {
            say("HONK HONK HONK HONK HONK"); gooseTaps = 0
            repeat(12) { swarm.add(floatArrayOf(-0.1f - rnd.nextFloat() * 0.6f, 0.1f + rnd.nextFloat() * 0.55f, 0.35f + rnd.nextFloat() * 0.25f, rnd.nextFloat() * 10f)) }
            onHonk?.invoke()
        } else say(Camp.GOOSE[minOf(gooseTaps - 1, Camp.GOOSE.size - 1)])
    }

    private fun wispAt(w: Float, h: Float, d: Float): Pair<Float, Float> {
        return if (Sky.dancing()) (w * 0.52f + cos(t * 5f) * 70 * d) to (h * 0.36f + sin(t * 10f) * 22 * d)
        else (w * 0.52f + cos(t * 0.7f) * 64 * d) to (h * 0.38f + sin(t * 1.3f) * 18 * d)
    }

    override fun tick(s: Float) {
        val w = width.toFloat()
        gooseX += gooseDir * s * 0.04f
        if (gooseX < 0.64f) gooseDir = 1f
        if (gooseX > 0.92f) gooseDir = -1f
        val si = sparks.iterator(); while (si.hasNext()) { val k = si.next(); k[0] += k[2] * s; k[1] += k[3] * s; k[3] += 30 * s; k[4] += s; if (k[4] > 1.4f) si.remove() }
        val gi = swarm.iterator(); while (gi.hasNext()) { val k = gi.next(); k[0] += k[2] * s; k[3] += s; if (k[0] > 1.2f) gi.remove() else if (rnd.nextFloat() < 0.01f && w > 0f) synth.play(Wind.honk, 0.25f) }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f || h < 60f) return
        val ph = Sky.phase()
        val season = Seasons.now()
        if (bg == null || bgPhase != ph * 10 + season) { bg = landscape(width, height, d, ph, h * 0.5f, 7L, true, season = season); bgPhase = ph * 10 + season }
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 12 * d, 12 * d, Path.Direction.CW); canvas.clipPath(path)
        canvas.drawBitmap(bg!!, 0f, 0f, null)
        val ground = h * 0.74f
        val dark = ph == Sky.NIGHT || ph == Sky.DUSK
        // a big low-poly tree on the left, dressed for the season
        val tx = w * 0.12f
        val tcol = treeColors(season, if (season == Seasons.SPRING) 0 else 1)
        p.color = argb(0xFF4A2E1A); canvas.drawRect(tx - 5 * d, ground - 70 * d, tx + 5 * d, ground + 4 * d, p)
        for (k in 0..3) {
            val ly = ground - 50 * d - k * 22 * d; val lw = (46 - k * 8) * d
            p.color = tcol[0]; path.reset(); path.moveTo(tx - lw, ly); path.lineTo(tx, ly - 34 * d); path.lineTo(tx, ly); path.close(); canvas.drawPath(path, p)
            p.color = tcol[1]; path.reset(); path.moveTo(tx, ly - 34 * d); path.lineTo(tx + lw, ly); path.lineTo(tx, ly); path.close(); canvas.drawPath(path, p)
            if (season == Seasons.WINTER) { p.color = argb(0xFFF2F6FA); path.reset(); path.moveTo(tx - lw * 0.5f, ly - 17 * d); path.lineTo(tx, ly - 34 * d); path.lineTo(tx + lw * 0.5f, ly - 17 * d); path.lineTo(tx, ly - 21 * d); path.close(); canvas.drawPath(path, p) }
        }
        // the lantern from Mossback, hung on a low branch
        if (Gear.has("lantern")) {
            val lx = tx + 30 * d; val ly = ground - 64 * d
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = INK; canvas.drawLine(lx, ly - 12 * d, lx, ly - 4 * d, p); p.style = Paint.Style.FILL
            if (dark) { p.shader = RadialGradient(lx, ly, 46 * d, intArrayOf(al(0xFFFFD27A, 0.4f + 0.05f * sin(t * 9f)), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(lx, ly, 46 * d, p); p.shader = null }
            path.reset(); path.addRoundRect(lx - 4 * d, ly - 5 * d, lx + 4 * d, ly + 6 * d, 1.5f * d, 1.5f * d, Path.Direction.CW); inked(canvas, p, path, if (dark) argb(0xFFFFE07A) else argb(0xFFF2E6C0), 1 * d)
        }
        // the tent and the banner, if you've bought them
        val hasTent = Gear.has("tent")
        if (hasTent) {
            val cx = w * 0.23f; val bw = 34 * d; val th = 44 * d
            path.reset(); path.moveTo(cx - bw, ground + 2 * d); path.lineTo(cx, ground - th); path.lineTo(cx + bw, ground + 2 * d); path.close(); inked(canvas, p, path, argb(0xFFD8C48A), 1.4f * d)
            p.color = al(INK, 0.12f); path.reset(); path.moveTo(cx, ground - th); path.lineTo(cx + bw, ground + 2 * d); path.lineTo(cx, ground + 2 * d); path.close(); canvas.drawPath(path, p)
            path.reset(); path.moveTo(cx - 9 * d, ground + 2 * d); path.lineTo(cx, ground - 18 * d); path.lineTo(cx + 9 * d, ground + 2 * d); path.close(); inked(canvas, p, path, argb(0xFF4A3A22), 1.2f * d)
            if (season == Seasons.WINTER) { p.color = argb(0xFFF2F6FA); path.reset(); path.moveTo(cx - 10 * d, ground - th + 12 * d); path.lineTo(cx, ground - th - 1 * d); path.lineTo(cx + 10 * d, ground - th + 12 * d); path.close(); canvas.drawPath(path, p) }
        }
        if (Gear.has("banner")) {
            val bx0 = if (hasTent) w * 0.23f else w * 0.24f; val top = if (hasTent) ground - 44 * d - 26 * d else ground - 62 * d
            p.color = argb(0xFF5A3A1E); canvas.drawRect(bx0 - 1.5f * d, top, bx0 + 1.5f * d, if (hasTent) ground - 40 * d else ground + 2 * d, p)
            val wv = sin(t * 4f) * 3 * d
            path.reset(); path.moveTo(bx0, top + 1 * d); path.quadTo(bx0 + 12 * d, top - 2 * d + wv, bx0 + 26 * d, top + 3 * d); path.lineTo(bx0 + 20 * d, top + 9 * d); path.lineTo(bx0 + 26 * d, top + 15 * d); path.quadTo(bx0 + 12 * d, top + 12 * d + wv, bx0, top + 15 * d); path.close()
            inked(canvas, p, path, argb(0xFFB8402F), 1 * d)
            gem(canvas, p, path, bx0 + 9 * d, top + 8 * d, 3 * d, GOLD)
        }
        // firelight
        val fx = w * 0.52f; val fy = ground - 2 * d
        val glow = 0.85f + 0.15f * sin(t * 11f) * sin(t * 7f) + (if (Sky.cozy()) 0.25f else 0f)
        p.shader = RadialGradient(fx, fy - 10 * d, 120 * d * glow, intArrayOf(al(0xFFFFB060, if (dark) 0.42f else 0.2f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(fx, fy - 10 * d, 120 * d * glow, p); p.shader = null
        // the wanderer by the fire: plays the ocarina now and then
        val playing = (t % 22f) > 16f
        drawWanderer(canvas, p, path, w * 0.34f, ground - 12 * d, (h / 200f) * 1.15f, t, if (playing) 2 else 1, Sky.adult)
        if (playing) for (k in 0..2) {
            val f = ((t * 0.6f + k / 3f) % 1f); val nx = w * 0.38f + f * 40 * d + sin(f * 9f) * 6 * d; val ny = ground - 70 * d - f * 46 * d
            p.color = al(GOLD_LT, 1f - f); canvas.drawOval(nx - 3.5f * d, ny - 2.5f * d, nx + 3.5f * d, ny + 2.5f * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; canvas.drawLine(nx + 3 * d, ny, nx + 3 * d, ny - 11 * d, p); p.style = Paint.Style.FILL
        }
        // the fire: logs and faceted flames
        p.color = argb(0xFF5A3A22)
        canvas.save(); canvas.rotate(18f, fx, fy); canvas.drawRoundRect(fx - 18 * d, fy - 3 * d, fx + 18 * d, fy + 3 * d, 3 * d, 3 * d, p); canvas.restore()
        canvas.save(); canvas.rotate(-18f, fx, fy); canvas.drawRoundRect(fx - 18 * d, fy - 3 * d, fx + 18 * d, fy + 3 * d, 3 * d, 3 * d, p); canvas.restore()
        for ((k, c) in intArrayOf(argb(0xFFFF6A2A), argb(0xFFFFA23A), argb(0xFFFFE07A)).withIndex()) {
            val fh = (30 - k * 8) * d * (0.85f + 0.2f * sin(t * (9f + k * 3) + k)) * (if (Sky.cozy()) 1.3f else 1f)
            val fw = (13 - k * 3.5f) * d
            path.reset(); path.moveTo(fx - fw, fy - 2 * d); path.lineTo(fx - fw * 0.4f + sin(t * 6f + k) * 3 * d, fy - fh * 0.6f); path.lineTo(fx + sin(t * 8f + k) * 4 * d, fy - fh)
            path.lineTo(fx + fw * 0.4f + cos(t * 7f + k) * 3 * d, fy - fh * 0.55f); path.lineTo(fx + fw, fy - 2 * d); path.close()
            p.color = c; canvas.drawPath(path, p)
        }
        for (k in sparks) { p.color = al(0xFFFFC060, 1f - k[4] / 1.4f); canvas.drawCircle(k[0], k[1], 1.6f * d, p) }
        // Mossback and his cart, at the edge of camp
        drawCart(canvas, p, path, w * 0.92f, ground + 4 * d, 1.05f * d, t, dark)
        drawTortoise(canvas, p, path, w * 0.76f, ground + 2 * d, 1.15f * d, t, t - mossT < 3f)
        // the goose
        drawGoose(canvas, p, path, gooseX * w, h * 0.9f - 6 * d, 1.05f * d, t, gooseDir, bell = Gear.has("bell"))
        for (g in swarm) drawGoose(canvas, p, path, g[0] * w, g[1] * h, 1.1f * d, g[3], 1f, true)
        // the wisp
        val (wx, wy) = wispAt(w, h, d)
        drawWisp(canvas, p, wx, wy, 1.05f * d, t)
        seasonFall(canvas, p, path, w, h, t, d, 60, season)
        // the dialogue box
        if (msg.isNotEmpty() && t - msgT < msg.length / 40f + 3.5f) {
            val shown = ((t - msgT) * 45f).toInt()
            textBox(canvas, p, tp, msg, shown, 10 * d, h - 62 * d, w - 10 * d, h - 10 * d, d, t)
        }
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = GOLD; canvas.drawRoundRect(0.8f * d, 0.8f * d, w - 0.8f * d, h - 0.8f * d, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
    }
}

/** A wooden signpost, as a background: a board with grain and nails, on two posts. */
private class SignBoard(private val d: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val b = bounds; val l = b.left.toFloat(); val t = b.top.toFloat(); val r = b.right.toFloat(); val bot = b.bottom.toFloat()
        val postW = 10 * d; val boardB = bot - 18 * d
        p.color = argb(0xFF4A2E1A)
        canvas.drawRect(l + (r - l) * 0.2f - postW / 2, t + 10 * d, l + (r - l) * 0.2f + postW / 2, bot, p)
        canvas.drawRect(l + (r - l) * 0.8f - postW / 2, t + 10 * d, l + (r - l) * 0.8f + postW / 2, bot, p)
        p.shader = LinearGradient(0f, t, 0f, boardB, argb(0xFF9A6A3A), argb(0xFF6E4624), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(l + 2 * d, t + 2 * d, r - 2 * d, boardB, 6 * d, 6 * d, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(0xFF3A2414, 0.35f)
        var y = t + 12 * d; var k = 0
        while (y < boardB - 6 * d) { val path = Path(); path.moveTo(l + 8 * d, y); path.cubicTo(l + (r - l) * 0.3f, y + (if (k % 2 == 0) 3 else -3) * d, l + (r - l) * 0.6f, y - 2 * d, r - 8 * d, y + 1 * d); canvas.drawPath(path, p); y += 9 * d; k++ }
        p.strokeWidth = 1.6f * d; p.color = argb(0xFF3A2414); canvas.drawRoundRect(l + 2 * d, t + 2 * d, r - 2 * d, boardB, 6 * d, 6 * d, p)
        p.style = Paint.Style.FILL; p.color = argb(0xFFB8B0A0)
        for ((x, yy) in listOf(l + 10 * d to t + 10 * d, r - 10 * d to t + 10 * d, l + 10 * d to boardB - 8 * d, r - 10 * d to boardB - 8 * d)) canvas.drawCircle(x, yy, 2.2f * d, p)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

private fun MainActivity.signpost(): View {
    val c = col()
    c.background = SignBoard(resources.displayMetrics.density)
    c.setPadding(dp(22), dp(18), dp(22), dp(36))
    c.gravity = Gravity.CENTER_HORIZONTAL
    c.addView(TextView(this).apply { text = Personality.Say.HOME_TITLE; textSize = 16f; setTextColor(argb(0xFFFFF0D0)); typeface = Rune.title; gravity = Gravity.CENTER; setShadowLayer(dpf(1.5f), 0f, dpf(1f), argb(0xFF2A1A0A)) })
    c.addView(TextView(this).apply { text = Personality.Say.HOME_SUB; textSize = 13f; setTextColor(argb(0xFFF1DDB8)); gravity = Gravity.CENTER; setShadowLayer(dpf(1f), 0f, dpf(1f), argb(0xFF2A1A0A)) }, lpm(4, 0))
    return c
}

// =================================================================== curiosities and the chest

object Curios {
    class Item(val name: String, val text: String, val icon: Int, val color: Int)
    val ALL = listOf(
        Item("A Slightly Bent Fork", "Useless. Yours forever.", 5, argb(0xFFC9D2DA)),
        Item("Bottled Breeze", "Open it on a hot day. Or don't. It's your breeze.", 0, argb(0xFFB8E6F2)),
        Item("Map of the Kitchen", "You will never get lost making toast again.", 2, argb(0xFFEFE2BF)),
        Item("The Second-Best Sword", "It's fine. It's a fine sword.", 5, argb(0xFFDDE6EE)),
        Item("A Very Small Shield", "Protects one (1) finger.", 1, argb(0xFFB8732E)),
        Item("Boots of Mild Hurry", "You walk about 4% faster. You think.", 6, argb(0xFF8A5A2E)),
        Item("Lucky Pebble", "Unclear if lucky. Definitely a pebble.", 1, argb(0xFF9A9A92)),
        Item("A Note From Yourself", "It says: remember to save. You don't remember writing it.", 2, argb(0xFFF6EBD0)),
        Item("Feather of Something", "Something big. Let's not find out.", 4, argb(0xFFE8E0F0)),
        Item("Lantern With No Flame", "It glows when you're not looking.", 9, argb(0xFFE6B84A)),
        Item("The Spare Key to Nowhere", "Opens a door that hasn't been built yet.", 3, argb(0xFFE6B84A)),
        Item("Mushroom (Suspicious)", "Do not eat. Do not lick. Do not name.", 8, argb(0xFFD8455A)),
        Item("Half a Heart", "The other half is out there somewhere. Romantic.", 7, argb(0xFFE8455A)),
        Item("Squeaky Goose", "The goose did not agree to this.", 8, argb(0xFFF4F2EC)),
        Item("Compass That Points Home", "Home is apparently that way.", 1, argb(0xFFC8A040)),
        Item("Wizard's Old Receipt", "Two eyes of newt, one loaf of bread.", 2, argb(0xFFF2EAD8)),
        Item("Unmarked Bottle", "It's empty. Or full of nothing. Hard to say.", 0, argb(0xFFA8D8C0)),
        Item("Very Long Rope", "How long? Yes.", 6, argb(0xFFC8A070)),
        Item("Glass Marble", "There's a tiny storm inside it.", 1, argb(0xFF8FB8FF)),
        Item("Map Fragment", "It's the corner. The useful bit is elsewhere.", 2, argb(0xFFE2D2A8)),
        Item("Old Bell", "Rings by itself on Tuesdays.", 7, argb(0xFFD8B050)),
        Item("Hero's Spare Socks", "Clean. Probably.", 6, argb(0xFFB84A3A)),
        Item("A Perfectly Round Stone", "Nature's mistake. Your treasure.", 1, argb(0xFFB0B0A8)),
        Item("Ocarina Cleaning Cloth", "Treat your instrument with respect.", 6, argb(0xFF7A9AC8)),
        Item("Moth in a Jar", "It wants the lantern. Same, moth.", 0, argb(0xFFD8D0B0)),
        Item("Crown of Leaves", "You are the king of this one shrub.", 4, argb(0xFF6AB84A)),
        Item("Slime Jelly", "It wiggles. Do not put it on toast.", 0, argb(0xFF7AD86A)),
        Item("Ticket to the Fair", "Expired. Still smells like popcorn.", 2, argb(0xFFE87A5A)),
        Item("The Last Biscuit", "Saved for a special occasion. It never came.", 8, argb(0xFFD8A060)),
        Item("A Shiny Thing", "It's shiny. That's all anyone knows.", 1, argb(0xFFFFE07A)))

    fun found(ctx: Context): Set<Int> =
        (ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).getString("song_items", "") ?: "").split(',').mapNotNull { it.toIntOrNull() }.filter { it in ALL.indices }.toSet()

    fun add(ctx: Context, i: Int): Int {
        val s = found(ctx) + i
        ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).edit().putString("song_items", s.sorted().joinToString(",")).apply()
        return s.size
    }

    /** Picks an item, leaning toward ones you haven't found. */
    fun roll(have: Set<Int>, r: java.util.Random): Int {
        val missing = ALL.indices.filter { it !in have }
        return if (missing.isNotEmpty() && r.nextFloat() < 0.7f) missing[r.nextInt(missing.size)] else r.nextInt(ALL.size)
    }
}

/** A curiosity's little picture. */
private fun drawCurio(canvas: Canvas, p: Paint, path: Path, kind: Int, color: Int, cx: Float, cy: Float, r: Float) {
    val sw = maxOf(1f, r * 0.08f)
    when (kind) {
        0 -> { path.reset(); path.addRoundRect(cx - r * 0.45f, cy - r * 0.35f, cx + r * 0.45f, cy + r * 0.8f, r * 0.25f, r * 0.25f, Path.Direction.CW); inked(canvas, p, path, al(color, 0.85f), sw)
            path.reset(); path.addRect(cx - r * 0.18f, cy - r * 0.75f, cx + r * 0.18f, cy - r * 0.35f, Path.Direction.CW); inked(canvas, p, path, color, sw)
            path.reset(); path.addRect(cx - r * 0.24f, cy - r * 0.9f, cx + r * 0.24f, cy - r * 0.72f, Path.Direction.CW); inked(canvas, p, path, argb(0xFF8A5A2E), sw)
            p.color = al(WHITE, 0.5f); canvas.drawRect(cx - r * 0.3f, cy - r * 0.2f, cx - r * 0.18f, cy + r * 0.55f, p) }
        2 -> { path.reset(); path.addRect(cx - r * 0.7f, cy - r * 0.55f, cx + r * 0.7f, cy + r * 0.55f, Path.Direction.CW); inked(canvas, p, path, color, sw)
            p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = al(BROWN, 0.6f)
            for (k in 0..2) canvas.drawLine(cx - r * 0.5f, cy - r * 0.25f + k * r * 0.25f, cx + r * (0.5f - k * 0.15f), cy - r * 0.25f + k * r * 0.25f, p)
            p.style = Paint.Style.FILL; p.color = argb(0xFF8A5A2E); canvas.drawRect(cx - r * 0.8f, cy - r * 0.6f, cx - r * 0.65f, cy + r * 0.6f, p); canvas.drawRect(cx + r * 0.65f, cy - r * 0.6f, cx + r * 0.8f, cy + r * 0.6f, p) }
        3 -> { p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.18f; p.color = color; canvas.drawCircle(cx - r * 0.35f, cy, r * 0.3f, p)
            canvas.drawLine(cx - r * 0.05f, cy, cx + r * 0.8f, cy, p); canvas.drawLine(cx + r * 0.55f, cy, cx + r * 0.55f, cy + r * 0.3f, p); canvas.drawLine(cx + r * 0.75f, cy, cx + r * 0.75f, cy + r * 0.25f, p); p.style = Paint.Style.FILL }
        4 -> { path.reset(); path.moveTo(cx - r * 0.6f, cy + r * 0.8f); path.quadTo(cx - r * 0.5f, cy - r * 0.4f, cx + r * 0.5f, cy - r * 0.85f); path.quadTo(cx + r * 0.3f, cy + r * 0.1f, cx - r * 0.6f, cy + r * 0.8f); path.close(); inked(canvas, p, path, color, sw)
            p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = al(INK, 0.5f); canvas.drawLine(cx - r * 0.6f, cy + r * 0.8f, cx + r * 0.3f, cy - r * 0.6f, p); p.style = Paint.Style.FILL }
        5 -> { p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.2f; p.color = color; canvas.drawLine(cx - r * 0.6f, cy + r * 0.6f, cx + r * 0.65f, cy - r * 0.65f, p)
            p.strokeWidth = r * 0.24f; p.color = GOLD_DK; canvas.drawLine(cx - r * 0.55f, cy + r * 0.25f, cx - r * 0.25f, cy + r * 0.55f, p); p.style = Paint.Style.FILL }
        6 -> { path.reset(); path.moveTo(cx - r * 0.3f, cy - r * 0.8f); path.lineTo(cx + r * 0.2f, cy - r * 0.8f); path.lineTo(cx + r * 0.2f, cy + r * 0.2f); path.lineTo(cx + r * 0.75f, cy + r * 0.4f); path.lineTo(cx + r * 0.75f, cy + r * 0.8f); path.lineTo(cx - r * 0.3f, cy + r * 0.8f); path.close(); inked(canvas, p, path, color, sw) }
        7 -> { path.reset(); path.moveTo(cx - r * 0.7f, cy + r * 0.5f); path.quadTo(cx - r * 0.6f, cy - r * 0.8f, cx, cy - r * 0.8f); path.quadTo(cx + r * 0.6f, cy - r * 0.8f, cx + r * 0.7f, cy + r * 0.5f); path.close(); inked(canvas, p, path, color, sw)
            p.color = INK; canvas.drawCircle(cx, cy + r * 0.65f, r * 0.15f, p) }
        8 -> { path.reset(); path.addArc(cx - r * 0.75f, cy - r * 0.7f, cx + r * 0.75f, cy + r * 0.5f, 180f, 180f); path.close(); inked(canvas, p, path, color, sw)
            path.reset(); path.addRect(cx - r * 0.22f, cy - r * 0.1f, cx + r * 0.22f, cy + r * 0.8f, Path.Direction.CW); inked(canvas, p, path, argb(0xFFF2EAD8), sw)
            p.color = al(WHITE, 0.7f); canvas.drawCircle(cx - r * 0.3f, cy - r * 0.35f, r * 0.12f, p); canvas.drawCircle(cx + r * 0.25f, cy - r * 0.45f, r * 0.09f, p) }
        9 -> { path.reset(); path.addRoundRect(cx - r * 0.45f, cy - r * 0.5f, cx + r * 0.45f, cy + r * 0.7f, r * 0.12f, r * 0.12f, Path.Direction.CW); inked(canvas, p, path, al(argb(0xFFFFF0C0), 0.6f), sw)
            p.shader = RadialGradient(cx, cy + r * 0.1f, r * 0.6f, intArrayOf(al(GOLD_LT, 0.9f), al(GOLD, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, cy + r * 0.1f, r * 0.6f, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.4f; p.color = color; canvas.drawArc(cx - r * 0.3f, cy - r * 0.95f, cx + r * 0.3f, cy - r * 0.35f, 180f, 180f, false, p); p.style = Paint.Style.FILL }
        else -> { path.reset(); path.addCircle(cx, cy, r * 0.62f, Path.Direction.CW); inked(canvas, p, path, color, sw)
            p.color = al(WHITE, 0.55f); canvas.drawCircle(cx - r * 0.2f, cy - r * 0.22f, r * 0.16f, p) }
    }
}

/** A treasure chest in a stone alcove. Tap it to open it and find a curiosity. */
class ChestScene(ctx: Context) : SoundView(ctx, 33L) {
    var onFind: ((Int, Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private var open = -1f
    private var item = -1
    private var msg = ""; private var msgT = 0f
    private var bonus = 0

    init { isClickable = true; contentDescription = "A treasure chest. Tap to open it." }
    override fun performClick(): Boolean { super.performClick(); openIt(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) performClick(); return true }

    private fun openIt() {
        if (open >= 0f && open < 4.5f) return
        val have = Curios.found(context)
        item = Curios.roll(have, rnd)
        val isNew = item !in have
        val total = Curios.add(context, item)
        Tally.bump(context, "chests")
        bonus = Purse.daily(context, "chest", 3, 1)
        val it = Curios.ALL[item]
        msg = "Found: ${it.name}${if (isNew) "  (new!)" else ""}\n${it.text}"
        contentDescription = "Found ${it.name}. ${it.text}"
        open = 0f; msgT = t
        synth.play(Wind.treasure, 0.7f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onFind?.invoke(item, total)
    }

    override fun tick(s: Float) { if (open >= 0f) { open += s; if (open > 6f) { open = -1f; contentDescription = "A treasure chest. Tap to open it." } }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 12 * d, 12 * d, Path.Direction.CW); canvas.clipPath(path)
        // stone alcove: a wall of blocks, a floor, a shaft of light
        p.color = argb(0xFF1C2622); canvas.drawRect(0f, 0f, w, h, p)
        val r = java.util.Random(3)
        var y = 0f; var row = 0
        while (y < h * 0.56f) {
            var x = if (row % 2 == 0) 0f else -18 * d
            while (x < w) { p.color = mixc(argb(0xFF2A3832), argb(0xFF34443C), r.nextFloat()); canvas.drawRect(x + 1 * d, y + 1 * d, x + 36 * d - 1 * d, y + 18 * d - 1 * d, p); x += 36 * d }
            y += 18 * d; row++
        }
        p.shader = LinearGradient(0f, y, 0f, h, argb(0xFF2E3A34), argb(0xFF141C18), Shader.TileMode.CLAMP); canvas.drawRect(0f, y, w, h, p); p.shader = null
        path.reset(); path.moveTo(w * 0.42f, 0f); path.lineTo(w * 0.58f, 0f); path.lineTo(w * 0.72f, h); path.lineTo(w * 0.28f, h); path.close()
        p.shader = LinearGradient(0f, 0f, 0f, h, al(0xFFFFF0C0, 0.18f), al(0xFFFFF0C0, 0.04f), Shader.TileMode.CLAMP); canvas.drawPath(path, p); p.shader = null
        // the chest
        // the chest sits high enough that the find rises into view and the text box fits on the floor below
        val cx = w / 2; val by = h * 0.62f; val cw = minOf(w * 0.3f, 100 * d); val ch = cw * 0.5f
        p.color = al(0xFF000000, 0.35f); canvas.drawOval(cx - cw * 0.62f, by - 6 * d, cx + cw * 0.62f, by + 8 * d, p)
        path.reset(); path.addRect(cx - cw / 2, by - ch, cx + cw / 2, by, Path.Direction.CW); inked(canvas, p, path, argb(0xFF7A4A24), 1.8f * d)
        p.color = argb(0xFF8A5A2E); canvas.drawRect(cx - cw / 2 + 2 * d, by - ch + 2 * d, cx + cw / 2 - 2 * d, by - ch * 0.55f, p)
        p.color = GOLD; for (sx in floatArrayOf(-0.38f, 0.38f)) canvas.drawRect(cx + sx * cw - 4 * d, by - ch, cx + sx * cw + 4 * d, by, p)
        canvas.drawRect(cx - cw / 2, by - 5 * d, cx + cw / 2, by, p)
        // the lid, opening
        val a = if (open >= 0f) (minOf(1f, open / 0.4f) * (if (open > 5.4f) (1f - (open - 5.4f) / 0.6f) else 1f)).coerceIn(0f, 1f) else 0f
        if (a > 0.05f) {
            p.shader = RadialGradient(cx, by - ch, cw * 1.3f, intArrayOf(al(GOLD_LT, 0.7f * a), al(GOLD, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, by - ch, cw * 1.3f, p); p.shader = null
            for (k in 0 until 7) { val ang = -PI.toFloat() / 2 + (k - 3) * 0.28f + sin(t * 2f + k) * 0.04f
                path.reset(); path.moveTo(cx, by - ch); path.lineTo(cx + cos(ang - 0.05f) * h, by - ch + sin(ang - 0.05f) * h); path.lineTo(cx + cos(ang + 0.05f) * h, by - ch + sin(ang + 0.05f) * h); path.close()
                p.color = al(GOLD_LT, 0.16f * a); canvas.drawPath(path, p) }
        }
        canvas.save(); canvas.translate(0f, -a * ch * 0.55f)
        path.reset(); path.moveTo(cx - cw / 2, by - ch); path.lineTo(cx - cw / 2, by - ch - ch * 0.35f * (1f - a)); path.quadTo(cx, by - ch - ch * 0.8f * (1f - a * 0.6f), cx + cw / 2, by - ch - ch * 0.35f * (1f - a)); path.lineTo(cx + cw / 2, by - ch); path.close()
        inked(canvas, p, path, argb(0xFF8A5A2E), 1.8f * d)
        canvas.restore()
        if (a < 0.1f) { p.color = GOLD; canvas.drawRoundRect(cx - 7 * d, by - ch - 4 * d, cx + 7 * d, by - ch + 9 * d, 2 * d, 2 * d, p); p.color = INK; canvas.drawCircle(cx, by - ch + 2 * d, 1.8f * d, p) }
        // the find, rising out of it
        if (open >= 0f && item >= 0) {
            val rise = minOf(1f, (open - 0.25f).coerceAtLeast(0f) / 0.8f)
            if (rise > 0f) {
                val iy = by - ch - rise * ch * 1.2f
                val it = Curios.ALL[item]
                drawCurio(canvas, p, path, it.icon, it.color, cx, iy, 22 * d)
                for (k in 0..3) sparkle(canvas, p, path, cx + cos(t * 2f + k * 1.57f) * 30 * d, iy + sin(t * 2f + k * 1.57f) * 14 * d, (3 + (k % 2) * 2) * d, al(GOLD_LT, 0.9f))
                // the day's first chest also has a few glimmers in it
                if (bonus > 0) {
                    val ga = (1f - (open - 1f) / 3f).coerceIn(0f, 1f); val gy = iy - 10 * d - minOf(open, 3f) * 8 * d
                    gem(canvas, p, path, cx + 44 * d, gy, 7 * d, al(argb(0xFF5FD38A), ga))
                    tp.typeface = Rune.title; tp.textSize = 14 * d; tp.color = al(GOLD_LT, ga); canvas.drawText("+$bonus", cx + 54 * d, gy + 5 * d, tp)
                }
            }
            if (open > 0.6f) textBox(canvas, p, tp, msg, ((open - 0.6f) * 45f).toInt(), 8 * d, h - 82 * d, w - 8 * d, h - 8 * d, d, t)
        } else {
            tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = al(SUBT, 0.8f + 0.2f * sin(t * 2f)); tp.textAlign = Paint.Align.CENTER
            canvas.drawText("tap to open", cx, h * 0.14f, tp); tp.textAlign = Paint.Align.LEFT
        }
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = GOLD; canvas.drawRoundRect(0.8f * d, 0.8f * d, w - 0.8f * d, h - 0.8f * d, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
    }
}

internal fun MainActivity.songHome() {
    val sp = getSharedPreferences("stats", Context.MODE_PRIVATE)
    if (Seasons.now() == Seasons.WINTER) achieve("song_snow")
    if (Gear.refunded > 0) { val n = Gear.refunded; Gear.refunded = 0; snack("Heart charms are gone: you start every run with three hearts now. Mossback gave you back $n glimmers.") }
    content.addView(CampScene(this).apply { onWisp = { achieve("song_wisp") }; onHonk = { achieve("honk") }; onShop = { Road.section = 4; openLookPage() } }, lin(-1, dp(270)).apply { setMargins(0, 0, 0, dp(14)) })
    content.addView(signpost(), lin(-1, -2).apply { setMargins(dp(10), 0, dp(10), dp(14)) })
    nfcBanner()
    content.addView(purseBadge().apply { (this as View).asButton("${contentDescription} Opens the adventure log."); onTap { Road.section = 6; openLookPage() } }, lin(-1, dp(52)).apply { setMargins(0, 0, 0, dp(16)) })
    content.addView(label("treasure"), lpm(4, 8))
    content.addView(ChestScene(this).apply { onFind = { _, n -> achieve("chest_open"); if (n >= 10) achieve("chest_ten"); if (n >= Curios.ALL.size) achieve("chest_all") } }, lin(-1, dp(260)).apply { setMargins(0, 0, 0, dp(18)) })
    content.addView(label("the road ahead"), lpm(0, 8))
    content.addView(Btn(this, "The Shrine · the wolf beneath", Btn.PRIMARY, R.drawable.ic_gamepad).tap { Road.section = 0; openLookPage() }, lpm(0, 10))
    val ready = Quests.ready(this)
    val places = listOf(
        Triple("Ocarina", R.drawable.ic_songcat, 1), Triple("The Pond", R.drawable.ic_fish, 3),
        Triple("Mossback", R.drawable.ic_coins, 4), Triple(if (ready > 0) "Quests · $ready" else "Quests", R.drawable.ic_trophy, 6),
        Triple("Curiosities", R.drawable.ic_tab_plugins, 2), Triple("Bestiary", R.drawable.ic_mask, 5))
    for (i in places.indices step 2) {
        val two = row()
        for (j in 0..1) {
            val (name, ic, sec) = places[i + j]
            two.addView(Btn(this, name, if (sec == 6 && ready > 0) Btn.AMBER else Btn.QUIET, ic).tap { Road.section = sec; openLookPage() },
                lin(0, -2, 1f).apply { setMargins(if (j == 0) 0 else dp(6), 0, if (j == 0) dp(6) else 0, 0) })
        }
        content.addView(two, lpm(0, 10))
    }
    val found = Curios.found(this).size
    content.addView(caption("It's ${Sky.NAMES[Sky.phase()]} in ${Seasons.NAMES[Seasons.now()]}. Notes saved: ${sp.getInt("saves", 0)} · cards read: ${sp.getInt("reads", 0)} · curiosities: $found of ${Curios.ALL.size} · fish caught: ${Fishlog.total(this)}"), lpm(6, 16))
    Looks.cur?.strip?.let { st -> content.addView(st(this), lin(-1, dp(Looks.cur!!.stripDp)).apply { setMargins(0, 0, 0, dp(16)) }) }
    content.addView(space(24))
}

// =================================================================== notes as quest scrolls

/** A parchment scroll, as a background: rolled ends top and bottom, darker at the edges. */
class Scroll(private val d: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var edgeL: Shader? = null; private var edgeR: Shader? = null; private var vignette: Shader? = null
    private val ends = arrayOfNulls<Shader>(2)
    // Built once per size. The edges are two plain two-colour ramps on purpose: one four-stop ramp
    // across the whole scroll took the emulator's software GPU down when it was redrawn every frame.
    override fun onBoundsChange(b: Rect) {
        val l = b.left + 6 * d; val r = b.right - 6 * d; val t = b.top + 7 * d; val bot = b.bottom - 7 * d
        val e = (r - l) * 0.12f
        edgeL = LinearGradient(l, 0f, l + e, 0f, PARCH_DK, PARCH, Shader.TileMode.CLAMP)
        edgeR = LinearGradient(r - e, 0f, r, 0f, PARCH, PARCH_DK, Shader.TileMode.CLAMP)
        vignette = RadialGradient((l + r) / 2, (t + bot) / 2, maxOf(1f, maxOf(r - l, bot - t) * 0.7f), intArrayOf(0, 0, al(0xFF8A6A3A, 0.22f)), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        for ((k, y) in floatArrayOf(t, bot).withIndex())
            ends[k] = LinearGradient(0f, y - 7 * d, 0f, y + 7 * d, intArrayOf(argb(0xFF8A6A3A), PARCH, argb(0xFF7A5A2E)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    }
    override fun draw(canvas: Canvas) {
        val b = bounds; val l = b.left + 6 * d; val r = b.right - 6 * d; val t = b.top + 7 * d; val bot = b.bottom - 7 * d
        if (r <= l || bot <= t) return
        val e = (r - l) * 0.12f
        p.shader = null; p.color = al(0xFF000000, 0.35f); canvas.drawRoundRect(l + 3 * d, t + 3 * d, r + 3 * d, bot + 3 * d, 4 * d, 4 * d, p)
        p.color = PARCH; canvas.drawRect(l, t, r, bot, p)
        p.shader = edgeL; canvas.drawRect(l, t, l + e, bot, p)
        p.shader = edgeR; canvas.drawRect(r - e, t, r, bot, p)
        p.shader = vignette; canvas.drawRect(l, t, r, bot, p)
        for ((k, y) in floatArrayOf(t, bot).withIndex()) {
            p.shader = ends[k]; canvas.drawRoundRect(l - 6 * d, y - 7 * d, r + 6 * d, y + 7 * d, 7 * d, 7 * d, p); p.shader = null
            p.color = argb(0xFF5A3A1A); canvas.drawCircle(l - 3 * d, y, 4 * d, p); canvas.drawCircle(r + 3 * d, y, 4 * d, p)
        }
        p.shader = null
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A wax seal with a ribbon: MAIN QUEST, COMPLETE or SEALED. */
class WaxSeal(ctx: Context, private val label: String, private val wax: Int, private val kind: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cx = w / 2; val cy = h * 0.36f; val r = minOf(w, h) * 0.3f
        // ribbon tails
        p.color = mixc(wax, INK, 0.25f)
        path.reset(); path.moveTo(cx - r * 0.5f, cy); path.lineTo(cx - r * 0.9f, h - 2 * d); path.lineTo(cx - r * 0.55f, h - 8 * d); path.lineTo(cx - r * 0.2f, h - 2 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(cx + r * 0.5f, cy); path.lineTo(cx + r * 0.9f, h - 2 * d); path.lineTo(cx + r * 0.55f, h - 8 * d); path.lineTo(cx + r * 0.2f, h - 2 * d); path.close(); canvas.drawPath(path, p)
        // the blob of wax
        val rnd = java.util.Random(label.hashCode().toLong())
        path.reset()
        for (k in 0 until 14) { val a = k * 2 * PI.toFloat() / 14; val rr = r * (1f + (rnd.nextFloat() - 0.5f) * 0.16f); if (k == 0) path.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else path.lineTo(cx + cos(a) * rr, cy + sin(a) * rr) }
        path.close()
        p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.4f, intArrayOf(mixc(wax, WHITE, 0.25f), wax, mixc(wax, INK, 0.35f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(path, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(mixc(wax, INK, 0.5f), 0.8f); canvas.drawCircle(cx, cy, r * 0.68f, p); p.style = Paint.Style.FILL
        when (kind) {
            0 -> { path.reset(); for (i in 0 until 10) { val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5; val rr = if (i % 2 == 0) r * 0.45f else r * 0.2f; if (i == 0) path.moveTo(cx + cos(a) * rr, cy + sin(a) * rr) else path.lineTo(cx + cos(a) * rr, cy + sin(a) * rr) }; path.close() }
            1 -> { path.reset(); path.moveTo(cx - r * 0.35f, cy); path.lineTo(cx - r * 0.1f, cy + r * 0.28f); path.lineTo(cx + r * 0.4f, cy - r * 0.3f); path.lineTo(cx + r * 0.4f, cy - r * 0.15f); path.lineTo(cx - r * 0.1f, cy + r * 0.42f); path.lineTo(cx - r * 0.35f, cy + r * 0.15f); path.close() }
            else -> { path.reset(); path.addRoundRect(cx - r * 0.3f, cy - r * 0.05f, cx + r * 0.3f, cy + r * 0.38f, r * 0.06f, r * 0.06f, Path.Direction.CW)
                path.addArc(cx - r * 0.2f, cy - r * 0.38f, cx + r * 0.2f, cy + r * 0.05f, 180f, 180f) }
        }
        p.color = al(mixc(wax, WHITE, 0.45f), 0.9f); canvas.drawPath(path, p)
        if (kind == 2) { p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f; canvas.drawArc(cx - r * 0.2f, cy - r * 0.38f, cx + r * 0.2f, cy + r * 0.05f, 180f, 180f, false, p); p.style = Paint.Style.FILL }
        // the banner
        val bw = w * 0.96f; val by = h * 0.72f
        path.reset(); path.moveTo(cx - bw / 2, by - 7 * d); path.lineTo(cx + bw / 2, by - 7 * d); path.lineTo(cx + bw / 2 - 5 * d, by); path.lineTo(cx + bw / 2, by + 7 * d); path.lineTo(cx - bw / 2, by + 7 * d); path.lineTo(cx - bw / 2 + 5 * d, by); path.close()
        inked(canvas, p, path, PARCH, 1f * d, BROWN)
        p.typeface = Rune.title; p.textSize = 8.5f * d; p.color = BROWN; p.textAlign = Paint.Align.CENTER
        if (p.measureText(label) > bw - 14 * d) p.textSize *= (bw - 14 * d) / p.measureText(label)
        canvas.drawText(label, cx, by + 3 * d, p); p.textAlign = Paint.Align.LEFT
    }
}

internal fun MainActivity.questNote(n: Note): View {
    val d = resources.displayMetrics.density
    val box = FrameLayout(this)
    val f = col()
    val no = (n.title.hashCode() and 0x7fffffff) % 900 + 100
    f.background = Scroll(d)
    f.setPadding(dp(22), dp(20), dp(24), dp(22))
    f.addView(TextView(this).apply { text = "QUEST LOG · No. $no"; textSize = 9.5f; setTextColor(argb(0xFF7A5A2E)); typeface = Rune.mid; letterSpacing = 0.1f })
    f.addView(TextView(this).apply {
        text = n.title; textSize = 20f; setTextColor(BROWN); typeface = Rune.title; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }, lpm(2, 0).apply { rightMargin = dp(70) })
    val burn = isBurn(n)
    val total = Regex("(?m)^- \\[( |x|X)] ").findAll(n.text).count()
    val done = Regex("(?m)^- \\[[xX]] ").findAll(n.text).count()
    if (burn) f.addView(TextView(this).apply { text = "This scroll is sealed. It will crumble once read."; textSize = 13f; setTextColor(argb(0xFF6A4A2A)); typeface = Typeface.create("serif", Typeface.ITALIC) }, lpm(6, 0))
    else {
        val preview = previewOf(n.text)
        if (preview.isNotEmpty()) f.addView(TextView(this).apply { text = preview; textSize = 14f; setTextColor(argb(0xFF4A3420)); typeface = Typeface.create("serif", Typeface.NORMAL); maxLines = 3; ellipsize = TextUtils.TruncateAt.END; setLineSpacing(0f, 1.08f) }, lpm(6, 0).apply { rightMargin = dp(10) })
        val pills = row()
        if (total > 0) pills.addView(QuestHearts(this, done, total), lin(dp(minOf(total, 10) * 15 + 42), dp(18)).apply { setMargins(0, 0, dp(8), 0) })
        if (n.repeat != ' ' && has('r')) pills.addView(pill(if (n.repeat == 'd') "↻ daily" else "↻ weekly", C.AMBER), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (has('t')) {
            n.tags.take(3).forEach { pills.addView(pill("#$it", C.GEM), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) }) }
            if (n.tags.size > 3) pills.addView(pill("+${n.tags.size - 3}", C.TEXT_MUTED))
        }
        if (pills.childCount > 0) f.addView(pills, lpm(10, 0))
    }
    box.addView(f, FrameLayout.LayoutParams(-1, -2))
    val seal: Triple<String, Int, Int>? = when {
        burn -> Triple("SEALED", argb(0xFF2A2A30), 2)
        n.pinned && has('p') -> Triple("MAIN QUEST", argb(0xFFB0283A), 0)
        total > 0 && done == total -> Triple("COMPLETE", argb(0xFF2E7A3E), 1)
        else -> null
    }
    if (seal != null) box.addView(WaxSeal(this, seal.first, seal.second, seal.third), FrameLayout.LayoutParams(dp(70), dp(70), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(10), dp(14), 0) })
    val desc = listOfNotNull("Quest: ${n.title}", seal?.first?.lowercase(), if (total > 0) "$done of $total done" else null).joinToString(", ")
    box.asButton(desc)
    box.onTap { openNote(n) }
    box.setOnLongClickListener { it.buzz(HapticFeedbackConstants.LONG_PRESS); noteActions(n); true }
    return box
}

/** Checklist progress as a row of hearts (up to ten), with the count after them. */
class QuestHearts(ctx: Context, private val done: Int, private val total: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density; val h = height.toFloat()
        val n = minOf(total, 10); val shownDone = if (total <= 10) done else (done * 10f / total).toInt()
        for (k in 0 until n) heart(canvas, p, path, 7 * d + k * 15 * d, h / 2, 6 * d, if (k < shownDone) 1f else 0f, d)
        p.typeface = Rune.title; p.textSize = 11 * d; p.color = BROWN
        canvas.drawText("$done/$total", 7 * d + n * 15 * d, h / 2 + 4 * d, p)
    }
}

/** The storage meter: a magic bar with gold end caps. Nearly full, it turns red and pulses. */
class MagicMeter(ctx: Context, private val frac: Float) : Ticking(ctx, 50L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (frac > 0.9f) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        val f = frac.coerceIn(0f, 1f)
        p.typeface = Rune.title; p.textSize = h * 0.5f; p.color = GOLD; p.letterSpacing = 0.1f
        canvas.drawText("MAGIC", 0f, h * 0.68f, p); p.letterSpacing = 0f
        val l = p.measureText("MAGIC") + 14 * d; val r = w - 4 * d; val top = h * 0.22f; val b = h * 0.78f; val rad = (b - top) / 2
        p.color = argb(0xFF0A1310); canvas.drawRoundRect(l, top, r, b, rad, rad, p)
        val full = f > 0.9f
        val pulse = if (full) 0.75f + 0.25f * sin(t * 6f) else 1f
        p.shader = LinearGradient(0f, top, 0f, b, if (full) argb(0xFFFF8A7A) else argb(0xFF8AF07A), if (full) argb(0xFFB0283A) else argb(0xFF2E9E3E), Shader.TileMode.CLAMP)
        p.alpha = (pulse * 255).toInt()
        canvas.drawRoundRect(l + 2 * d, top + 2 * d, l + 2 * d + (r - l - 4 * d) * f, b - 2 * d, rad - 2 * d, rad - 2 * d, p); p.shader = null; p.alpha = 255
        p.color = al(WHITE, 0.3f); canvas.drawRoundRect(l + 4 * d, top + 3 * d, l + 2 * d + (r - l - 6 * d) * f, top + (b - top) * 0.4f, rad, rad, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = GOLD; canvas.drawRoundRect(l, top, r, b, rad, rad, p); p.style = Paint.Style.FILL
        p.color = GOLD
        for (x in floatArrayOf(l, r)) { val path = Path(); path.moveTo(x, top - 4 * d); path.lineTo(x + 4 * d, h / 2); path.lineTo(x, b + 4 * d); path.lineTo(x - 4 * d, h / 2); path.close(); canvas.drawPath(path, p) }
    }
}

/** The wanderer walks along the bottom. Tap them and they tuck and roll. */
class WanderBy(ctx: Context) : Cruiser(ctx, "The wanderer walking by. Tap them to roll.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val dirn = dir()
        if (r >= 0f) {
            canvas.save(); canvas.rotate(dirn * r * 360f, x, y - 2 * d)
            drawWanderer(canvas, p, path, x, y - 4 * d, 0.62f * d, t, 1, Sky.adult, dirn)
            canvas.restore()
            p.color = al(0xFFCFC6A6, (1f - r) * 0.5f); for (k in 0..2) canvas.drawCircle(x - dirn * (10 + k * 7) * d, y + 8 * d - k * 2 * d, (3 + k) * d * (1f + r), p)
        } else drawWanderer(canvas, p, path, x, y - 4 * d, 0.62f * d, t, 3, Sky.adult, dirn, t * 9f)
    }
}

// =================================================================== the ocarina

object Songs {
    class Song(val key: String, val name: String, val notes: IntArray, val does: String)
    val ALL = listOf(
        Song("dawn", "Song of Dawn", intArrayOf(0, 2, 4, 5, 4, 2), "Brings the morning. The sky changes for a while."),
        Song("embers", "Song of Embers", intArrayOf(5, 3, 1, 0, 1, 3), "Calls the night. Stars come out and fireflies wake up."),
        Song("clouds", "Song of Grey Clouds", intArrayOf(2, 1, 2, 1, 4, 3), "It starts to rain. Everything gets a little cosier."),
        Song("seasons", "Song of Seasons", intArrayOf(0, 3, 5, 3, 0, 1), "Grow up. Or back down. The wanderer changes age."),
        Song("wisp", "Song of the Wisp", intArrayOf(4, 5, 4, 2, 4, 3), "The wisp dances. It's been waiting for this."),
        Song("rest", "Song of Rest", intArrayOf(2, 3, 2, 0, 1, 0), "A lullaby. The campfire burns warm and low."))

    /** The song that the last notes played finish, if any. */
    fun match(played: List<Int>): Song? = ALL.firstOrNull { s -> played.size >= s.notes.size && played.takeLast(s.notes.size) == s.notes.toList() }

    fun learned(ctx: Context): Set<String> = (ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).getString("song_songs", "") ?: "").split(',').filter { it.isNotEmpty() }.toSet()
    fun learn(ctx: Context, key: String): Int {
        val s = learned(ctx) + key
        ctx.getSharedPreferences("looks", Context.MODE_PRIVATE).edit().putString("song_songs", s.sorted().joinToString(",")).apply()
        return s.size
    }

    /** Does what a song does, to the world. */
    fun perform(ctx: Context, s: Song) {
        val now = System.currentTimeMillis()
        when (s.key) {
            "dawn" -> { Sky.forced = Sky.DAWN; Sky.forcedUntil = now + 20 * 60_000L }
            "embers" -> { Sky.forced = Sky.NIGHT; Sky.forcedUntil = now + 20 * 60_000L }
            "clouds" -> Sky.rainUntil = now + 3 * 60_000L
            "seasons" -> { Sky.adult = !Sky.adult; Sky.saveAge(ctx) }
            "wisp" -> Sky.danceUntil = now + 25_000L
            else -> Sky.cozyUntil = now + 5 * 60_000L
        }
    }
}

/** The ocarina: a staff that shows what you've played, the instrument, and six rune stones to play it with. */
class OcarinaView(ctx: Context) : SoundView(ctx, 33L) {
    var onSong: ((Songs.Song) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val played = ArrayList<Int>()
    private val litAt = FloatArray(6) { -9f }
    private var banner = ""; private var bannerT = -9f
    private var lock = 0f
    private val stones = Array(6) { RectF() }

    init {
        isClickable = true
        contentDescription = "An ocarina with six rune stones. Play a song to change the world."
        for (m in Wind.NOTES) Wind.tone(m)
    }

    fun play(k: Int) {
        if (lock > 0f) return
        synth.play(Wind.tone(Wind.NOTES[k]), 0.85f)
        litAt[k] = t
        played.add(k); while (played.size > 8) played.removeAt(0)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        val s = Songs.match(played) ?: return
        lock = 2.6f
        postDelayed({ perform(s) }, 450)
    }

    /** Plays a song back so you can learn it. */
    fun demo(s: Songs.Song) {
        if (lock > 0f) return
        lock = s.notes.size * 0.32f + 0.6f
        synth.play(melody(s), 0.85f)
        for ((i, k) in s.notes.withIndex()) postDelayed({ litAt[k] = t }, (i * 320).toLong())
        banner = s.name; bannerT = t
    }

    private fun melody(s: Songs.Song): FloatArray = Wind.seq(s.notes.mapIndexed { i, k -> Wind.tone(Wind.NOTES[k], if (i == s.notes.size - 1) 0.9f else 0.5f) to 1f }, 0.32f)

    private fun perform(s: Songs.Song) {
        val mel = melody(s)
        val pad = FloatArray(mel.size)
        val root = Wind.NOTES[s.notes.last()] - 24
        for (m in intArrayOf(root, root + 7, root + 12)) { val x = Sounds.keys(Sounds.midi(m), mel.size / Synth.RATE.toFloat()); for (i in pad.indices) if (i < x.size) pad[i] += x[i] * 0.12f }
        for (i in mel.indices) mel[i] += pad[i]
        synth.play(mel, 0.85f)
        synth.play(Wind.solved, 0.4f)
        played.clear()
        banner = "You played the ${s.name}."; bannerT = t
        contentDescription = "You played the ${s.name}. ${s.does}"
        Songs.perform(context, s)
        onSong?.invoke(s)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            val i = e.actionIndex
            val x = e.getX(i); val y = e.getY(i)
            for (k in 0 until 6) if (stones[k].contains(x, y)) { play(k); break }
        }
        return true
    }

    override fun tick(s: Float) { if (lock > 0f) lock -= s; invalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val d = resources.displayMetrics.density
        val sz = minOf((w - 20 * d) / 6f, 64 * d); val gap = (w - sz * 6) / 7f
        for (k in 0 until 6) { val x = gap + k * (sz + gap); stones[k].set(x, h - sz - 12 * d, x + sz, h - 12 * d) }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f) return
        p.shader = RadialGradient(w / 2, h * 0.4f, maxOf(w, h) * 0.7f, intArrayOf(argb(0xFF20372D), argb(0xFF0A1310)), null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h, 12 * d, 12 * d, p); p.shader = null
        // the staff, with runes for the notes you've played
        val st = 16 * d; val sb = st + 60 * d
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(GOLD, 0.45f)
        for (k in 0 until 5) { val y = st + k * 15 * d; canvas.drawLine(14 * d, y, w - 14 * d, y, p) }
        p.style = Paint.Style.FILL
        for ((i, k) in played.withIndex()) {
            val x = 34 * d + i * (w - 68 * d) / 7f; val y = sb - 8 * d - k * 10 * d
            p.shader = RadialGradient(x, y, 14 * d, intArrayOf(al(RUNE_COL[k], 0.45f), al(RUNE_COL[k], 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, 14 * d, p); p.shader = null
            rune(canvas, p, path, k, x, y, 8 * d, RUNE_COL[k], 2f * d)
        }
        // the ocarina itself: a cat-shaped clay vessel
        val ox = w / 2; val oy = (sb + stones[0].top) / 2 + 4 * d; val orx = minOf(w * 0.28f, 110 * d); val ory = orx * 0.62f
        for (sx in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(ox + sx * orx * 0.45f, oy - ory * 0.6f); path.lineTo(ox + sx * orx * 0.55f, oy - ory * 1.35f); path.lineTo(ox + sx * orx * 0.1f, oy - ory * 0.85f); path.close(); inked(canvas, p, path, argb(0xFFC8743A), 1.6f * d) }
        path.reset(); path.addRoundRect(ox - orx * 1.32f, oy - ory * 0.22f, ox - orx * 0.8f, oy + ory * 0.22f, 4 * d, 4 * d, Path.Direction.CW); inked(canvas, p, path, argb(0xFFB0612C), 1.6f * d)
        p.shader = RadialGradient(ox - orx * 0.3f, oy - ory * 0.4f, orx * 1.4f, intArrayOf(argb(0xFFE89A5A), argb(0xFFC8743A), argb(0xFF8A4A22)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        canvas.drawOval(ox - orx, oy - ory, ox + orx, oy + ory, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = INK; canvas.drawOval(ox - orx, oy - ory, ox + orx, oy + ory, p); p.style = Paint.Style.FILL
        p.color = GOLD; canvas.drawRect(ox - orx * 0.9f, oy + ory * 0.42f, ox + orx * 0.9f, oy + ory * 0.56f, p)
        // a sleepy little face, so it reads as a cat
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.8f * d; p.strokeCap = Paint.Cap.ROUND; p.color = argb(0xFF3A1E10)
        for (sx in floatArrayOf(-1f, 1f)) canvas.drawArc(ox + sx * orx * 0.2f - 6 * d, oy - ory * 0.56f - 4 * d, ox + sx * orx * 0.2f + 6 * d, oy - ory * 0.56f + 4 * d, 200f, 140f, false, p)
        p.strokeWidth = 1f * d; p.color = al(0xFF3A1E10, 0.7f)
        for (sx in floatArrayOf(-1f, 1f)) for (k in 0..1) canvas.drawLine(ox + sx * orx * 0.12f, oy - ory * 0.38f + k * 3 * d, ox + sx * orx * 0.34f, oy - ory * 0.42f + k * 6 * d, p)
        p.style = Paint.Style.FILL; p.color = argb(0xFFE07A7A)
        path.reset(); path.moveTo(ox - 3.5f * d, oy - ory * 0.42f); path.lineTo(ox + 3.5f * d, oy - ory * 0.42f); path.lineTo(ox, oy - ory * 0.42f + 3.5f * d); path.close(); canvas.drawPath(path, p)
        for (k in 0 until 6) {
            val hx = ox + (k - 2.5f) * orx * 0.3f; val hy = oy - ory * 0.05f + (if (k % 2 == 0) -1 else 1) * ory * 0.12f
            val lit = (t - litAt[k]).let { if (it < 0.5f) 1f - it / 0.5f else 0f }
            if (lit > 0f) { p.shader = RadialGradient(hx, hy, 16 * d, intArrayOf(al(RUNE_COL[k], 0.8f * lit), al(RUNE_COL[k], 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(hx, hy, 16 * d, p); p.shader = null }
            p.color = argb(0xFF3A1E10); canvas.drawCircle(hx, hy, 4.2f * d, p)
            if (lit > 0f) { p.color = al(RUNE_COL[k], lit); canvas.drawCircle(hx, hy, 3 * d, p) }
        }
        // the rune stones
        for (k in 0 until 6) {
            val r = stones[k]; val lit = (t - litAt[k]).let { if (it < 0.35f) 1f - it / 0.35f else 0f }
            p.shader = RadialGradient(r.centerX() - r.width() * 0.2f, r.centerY() - r.height() * 0.25f, r.width(), intArrayOf(mixc(argb(0xFF3E5A4C), RUNE_COL[k], 0.25f + lit * 0.5f), argb(0xFF14221C)), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(r, 12 * d, 12 * d, p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = if (lit > 0f) RUNE_COL[k] else al(GOLD, 0.8f); canvas.drawRoundRect(r, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
            rune(canvas, p, path, k, r.centerX(), r.centerY(), r.width() * 0.26f, RUNE_COL[k], 2.4f * d)
        }
        if (bannerT > 0f && t - bannerT < 3.5f) {
            val a = minOf(1f, (3.5f - (t - bannerT)) * 2f)
            // on the staff (empty by now), on a dark band, so it never sits on the ocarina
            tp.typeface = Rune.title; tp.textSize = 17 * d; tp.textAlign = Paint.Align.CENTER
            if (tp.measureText(banner) > w - 48 * d) tp.textSize *= (w - 48 * d) / tp.measureText(banner)
            val bw = tp.measureText(banner) / 2 + 14 * d; val by = st + 30 * d
            p.color = al(0xFF070B0A, 0.82f * a); canvas.drawRoundRect(w / 2 - bw, by - 16 * d, w / 2 + bw, by + 16 * d, 16 * d, 16 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(GOLD, 0.6f * a); canvas.drawRoundRect(w / 2 - bw, by - 16 * d, w / 2 + bw, by + 16 * d, 16 * d, 16 * d, p); p.style = Paint.Style.FILL
            tp.color = al(GOLD_LT, a); canvas.drawText(banner, w / 2, by + tp.textSize * 0.35f, tp); tp.textAlign = Paint.Align.LEFT
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = GOLD; canvas.drawRoundRect(0.8f * d, 0.8f * d, w - 0.8f * d, h - 0.8f * d, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
    }
}

/** A song's notes as a row of runes, for the songbook. */
class RuneRow(ctx: Context, private val notes: IntArray) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density; val h = height.toFloat()
        for ((i, k) in notes.withIndex()) rune(canvas, p, path, k, 12 * d + i * 26 * d, h / 2, 8 * d, RUNE_COL[k], 2f * d)
    }
}

internal fun MainActivity.ocarinaPage() {
    val oc = OcarinaView(this)
    oc.onSong = { s ->
        achieve("song_first")
        val isNew = s.key !in Songs.learned(this)
        if (Songs.learn(this, s.key) >= Songs.ALL.size) achieve("song_all")
        if (isNew) { Purse.add(this, 5); snack("New song: ${s.name}. +5 glimmers.") }
        if (s.key == "seasons") achieve("song_years")
    }
    content.addView(oc, lin(-1, dp(330)).apply { setMargins(0, 0, 0, dp(16)) })
    content.addView(label("songbook"), lpm(0, 8))
    val learned = Songs.learned(this)
    for (s in Songs.ALL) {
        val c = card()
        val top = row()
        top.addView(TextView(this).apply { text = s.name; textSize = 16f; setTextColor(GOLD); typeface = Rune.title }, lin(0, -2, 1f))
        if (s.key in learned) top.addView(TextView(this).apply { text = "played"; textSize = 11f; setTextColor(SUBT); typeface = Rune.mid })
        c.addView(top)
        c.addView(RuneRow(this, s.notes), lin(-1, dp(26)).apply { setMargins(0, dp(6), 0, dp(4)) })
        c.addView(tv(s.does, 13f, C.SUBTEXT))
        c.asButton("${s.name}. ${s.does} Tap to hear it.")
        c.onTap { oc.demo(s) }
        content.addView(c, lpm(0, 10))
    }
    content.addView(caption("Tap a song to hear it, then play it on the stones. Songs that change the sky last a while, then the real time of day comes back."), lpm(4, 24))
}

internal fun MainActivity.curiositiesPage() {
    val have = Curios.found(this)
    content.addView(caption("${have.size} of ${Curios.ALL.size} found. The chest at camp has more."), lpm(0, 12))
    var r: LinearLayout? = null
    // what you've found first, then the rest
    val order = Curios.ALL.indices.sortedBy { if (it in have) 0 else 1 }
    for ((i, idx) in order.withIndex()) {
        val it = Curios.ALL[idx]
        if (i % 2 == 0) { r = row(false); content.addView(r, lpm(0, 10)) }
        val c = card()
        val known = idx in have
        c.addView(CurioIcon(this, if (known) it.icon else -1, it.color), lin(dp(44), dp(44)))
        c.addView(TextView(this).apply { text = if (known) it.name else "???"; textSize = 13.5f; setTextColor(if (known) GOLD else SUBT); typeface = Rune.title }, lpm(6, 2))
        c.addView(tv(if (known) it.text else "Not found yet.", 12f, C.SUBTEXT))
        c.contentDescription = if (known) "${it.name}. ${it.text}" else "Not found yet."
        r!!.addView(c, lin(0, -1, 1f).apply { setMargins(if (i % 2 == 0) 0 else dp(5), 0, if (i % 2 == 0) dp(5) else 0, 0) })
    }
    content.addView(space(24))
}

/** A curiosity's picture, or a dim question mark. */
class CurioIcon(ctx: Context, private val kind: Int, private val color: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = argb(0xFF0A1310); canvas.drawCircle(w / 2, h / 2, minOf(w, h) / 2, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(GOLD, 0.6f); canvas.drawCircle(w / 2, h / 2, minOf(w, h) / 2 - 1 * d, p); p.style = Paint.Style.FILL
        if (kind < 0) { p.typeface = Rune.title; p.textSize = h * 0.45f; p.textAlign = Paint.Align.CENTER; p.color = al(SUBT, 0.6f); canvas.drawText("?", w / 2, h * 0.66f, p); p.textAlign = Paint.Align.LEFT }
        else drawCurio(canvas, p, path, kind, color, w / 2, h / 2, minOf(w, h) * 0.32f)
    }
}

// =================================================================== the game: The Shrine

/**
 * The Shrine: the story of the wolf beneath it, played as a run. Three chapters (the flooded
 * caverns, the burning forge, the overgrown temple), four rooms and a guardian each, Mossback's
 * fire after every guardian, then the wolf. Move with the stick, swing with the sword button
 * (hold it, then let go, for a spin). Gear turns up as you go: pick one of three after every
 * guardian, find it in chests, or buy it at the fire. Fall, and the run starts over from the top.
 */
class Shrine(ctx: Context) : SoundView(ctx, 16L) {
    var onStart: (() -> Unit)? = null
    var onKey: (() -> Unit)? = null
    var onPuzzle: (() -> Unit)? = null
    var onSpin: (() -> Unit)? = null
    /** A guardian is down: its kind, and whether you got through its room without being hit. */
    var onBoss: ((Int, Boolean) -> Unit)? = null
    var onHeart: (() -> Unit)? = null
    var onRoom: ((Int) -> Unit)? = null
    var onOver: ((Int) -> Unit)? = null
    var onDark: (() -> Unit)? = null
    var onIce: (() -> Unit)? = null
    var onAltar: (() -> Unit)? = null
    /** You picked up gear: how many pieces you carry now. */
    var onGear: ((Int) -> Unit)? = null
    /** The wolf is chained: how many times now, and whether the goose came along as gear. */
    var onWin: ((Int, Boolean) -> Unit)? = null
    var best = 0
    /** The piece of Mossback's gear you bring into a new run, if any. */
    var kit: String? = null
    var musicOn = true
        set(v) { field = v; syncMusic() }
    /** Drawn in 3D (the default), or the classic flat view from above. */
    var view3d = true
        set(v) { field = v; invalidate() }
    /** Whether hits and big moments buzz the phone (or a controller that can). */
    var rumbleOn = true
    /** Asked to go fullscreen (true) or back into the page (false). The page sets this. */
    var onFullscreen: ((Boolean) -> Unit)? = null
    /** Whether the game is fullscreen right now. Set by the page. */
    var full = false
        set(v) { field = v; paused = false; invalidate() }
    /** The music, rumble and view switches changed in the pause menu, to be remembered. */
    var onSettings: (() -> Unit)? = null

    // ---- the valley above the shrine, the four buttons, a controller
    private var fieldMap: Field64? = null
    /** The Flooded Caverns, walked in 3D (the later dungeons are still rooms). */
    private var dungeon: Dungeon64? = null
    /** True while a 3D world is showing: the valley, or a 3D dungeon. */
    private var inField = false
    private val world: World64? get() = if (!inField) null else dungeon ?: fieldMap
    private val inDungeon get() = inField && dungeon != null
    private var paused = false
    /** Buttons: 0 sword, 1 jump / roll, 2 item, 3 shield. Each x, y, radius. */
    private val btnC = Array(4) { FloatArray(3) }
    private val btnId = IntArray(4) { -1 }
    private val btnHeld = BooleanArray(4)
    private val stickHome = FloatArray(2)
    private var lookId = -1; private var lookX = 0f; private var lookY = 0f; private var lookTap = -9f
    private var padX = 0f; private var padY = 0f; private var padRX = 0f; private var padRY = 0f; private var hatX = 0f; private var hatY = 0f
    private val padHeld = BooleanArray(4)
    private var rollT = 0f
    private var guard = false
    private val wide get() = width > height

    private class Foe(val kind: Int, var x: Float, var y: Float) {
        var hp = 1; var maxHp = 1; var t = 0f; var state = 0; var st = 0f; var vx = 0f; var vy = 0f; var flash = 0f; var big = false
        var slow = 0f; var n = 0; var tx = 0f; var ty = 0f; var mark = 0
    }
    private class Drop(val kind: Int, var x: Float, var y: Float) { var t = 0f }
    private class Bit(var x: Float, var y: Float, var vx: Float, var vy: Float, val c: Int) { var age = 0f }
    private class Orb(var x: Float, var y: Float, val vx: Float, val vy: Float, val col: Int = 0xFFB06AFF.toInt(), val dmg: Int = 1) { var t = 0f }
    /** A strike you can see coming: a circle on the floor that goes off after [delay]. */
    private class Mark(val x: Float, val y: Float, val r: Float, val delay: Float, val dmg: Int, val col: Int) { var t = 0f }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private val d: Float get() = resources.displayMetrics.density

    // ---- the room
    private val solid = BooleanArray(COLS * ROWS)
    /** What's underfoot: 0 floor, 1 water, 2 lava, 3 thorns. Water and lava can't be walked on; thorns hurt. */
    private val tile = IntArray(COLS * ROWS)
    private var room = 1
    private var kind = 0
    private var entry = 2
    private var exit = 0
    private var exitState = 0
    private var seed = 1L
    private var roomName = ""
    private var roomT = 0f
    private val pots = ArrayList<IntArray>()
    private val bushes = ArrayList<IntArray>()
    private val vents = ArrayList<FloatArray>()
    private val marks = ArrayList<Mark>()
    private val flames = ArrayList<FloatArray>()
    private var bx = 0f; private var by = 0f; private var bTx = 0; private var bTy = 0; private var bMove = 0f; private var bFromX = 0f; private var bFromY = 0f
    private var plateX = -1; private var plateY = -1; private var pushT = 0f; private var pushFromX = -1; private var pushFromY = -1
    private val crystals = ArrayList<FloatArray>()
    private var chestX = -1; private var chestY = -1; private var chestState = 0; private var chestKind = 0
    // the rune altar: six rune stones in a ring around a bare middle, and a tablet naming a song
    private var altarSong = -1; private var altarKnown = false; private var altarSolved = false; private var altarOn = -1
    /** The tablet stands at the top of the room, unless you came in that way; then at the bottom. */
    private var tabletRow = 2
    private val altarPlayed = ArrayList<Int>()
    private val altarLit = FloatArray(6)
    private var shieldUp = false; private var shieldFlash = 0f
    private var ivx = 0f; private var ivy = 0f
    private val foes = ArrayList<Foe>()
    private val spawn = ArrayList<Foe>()
    private val drops = ArrayList<Drop>()
    private val bits = ArrayList<Bit>()
    private val orbs = ArrayList<Orb>()
    private var bg: Bitmap? = null
    private var cleared = false

    // ---- the hero
    private var hx = 5.5f; private var hy = 4.5f; private var fx = 0f; private var fy = 1f
    private var hp = 6; private var maxHp = 6; private var keys = 0; private var glim = 0
    private var inv = 0f; private var swing = -1f; private var spin = -1f; private var kx = 0f; private var ky = 0f
    private var swordDown = -1f; private var guardians = 0

    // ---- the run and the story
    /** 0 the flooded caverns, 1 the burning forge, 2 the overgrown temple, 3 the wolf's lair. */
    private var chapter = 0
    /** Rooms 0 to 3 of a chapter, 4 its guardian, 5 Mossback's fire after it. */
    private var step = 0
    private val planned = IntArray(3)
    private val relics = ArrayList<String>()
    private var jarUsed = false; private var altarUsed = false; private var kills = 0
    private var hitInRoom = false
    private var nearMoss = false
    private var wolfPhase = 1; private var honkT = 0f; private var flash = 0f
    private var tipT = -9f
    /** Set while a saved run is being picked back up, so the fire doesn't heal you twice. */
    private var resuming = false
    // the boomerang: x, y, vx, vy, age, coming back
    private var boom: FloatArray? = null
    private val boomHit = HashSet<Foe>()
    // the goose, as gear or in the last fight
    private var gooseOn = false; private var gx = 0f; private var gy = 0f; private var gPeck = 0f; private var gFlip = 1f; private var gHonk = 0f
    // overlays: story beats, gear to choose, Mossback's stall
    private var beats: List<Beat> = emptyList(); private var beatI = 0; private var beatT = 0f; private var afterBeats: (() -> Unit)? = null
    private var offers: List<String> = emptyList(); private var afterPick: (() -> Unit)? = null
    private var stall: List<String> = emptyList(); private val sold = HashSet<String>(); private var potionSold = false
    private val taps = ArrayList<Pair<RectF, () -> Unit>>()
    private val artist by lazy { Shrine(context) }

    // ---- the 3D view: a small picture drawn by Raster3D from a copy of the room, stretched to fit
    private val r3 = Raster3D()
    private val s3 = ShrineState()
    private var frame3: Bitmap? = null
    private val blit = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pj = FloatArray(4)
    /** How many screen pixels one pixel of the 3D picture covers. */
    private var k3 = 1f

    // ---- input
    private var stickId = -1; private var stickX = 0f; private var stickY = 0f
    private var swordId = -1
    /** 0 title, 1 playing, 3 fallen, 4 a story beat, 5 choosing gear, 6 Mossback's stall, 7 the end. */
    private var phase = 0
    private var phaseT = 0f
    private var fade = 0f
    private var msg = ""; private var msgT = -9f
    private var ts = 30f; private var ox = 0f; private var oy = 0f
    private val stickC = FloatArray(2); private val swordC = FloatArray(2)
    private var stickR = 50f; private var swordR = 40f

    // ---- the music: a slow cave tune that shifts by chapter, a tense one for guardians, a dread one for the wolf
    private val walk = intArrayOf(69, 72, 76, 74, 72, 69, 67, 69, 72, 74, 76, 79, 76, 74, 72, 74)
    private val sounds = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
    private var seqSmp = 0L; private var seqStep = 0; private var seqNext = 0L
    private fun pluck(n: Int) = sounds.getOrPut(n) { Sounds.bell(Sounds.midi(n), 0.9f) }
    private fun low(n: Int) = sounds.getOrPut(1000 + n) { Sounds.bass(Sounds.midi(n), 1.2f) }
    private fun stab(n: Int) = sounds.getOrPut(2000 + n) { Sounds.keys(Sounds.midi(n), 0.25f) }
    private val bossLine = intArrayOf(45, 45, 48, 45, 52, 45, 50, 45)
    private val wolfLine = intArrayOf(38, 38, 41, 38, 37, 38, 44, 43)
    private val music: (FloatArray) -> Unit = { buf ->
        val boss = kind == 3 || kind == 11
        val wolf = kind == 10
        val shift = SHIFT[chapter.coerceIn(0, 3)]
        val bpm = if (wolf) 112 else if (boss) 138 else if (chapter == 1) 92 else 84
        val stepLen = (60.0 / bpm / 2 * Synth.RATE).toLong()
        for (i in buf.indices) {
            if (seqSmp >= seqNext) {
                val s = seqStep
                if (wolf) {
                    synth.play(low(wolfLine[s % 8]), 0.4f)
                    if (s % 4 == 0) synth.play(Sounds.kick, 0.55f)
                    if (s % 8 == 6) synth.play(Sounds.snare, 0.25f)
                    if (s % 16 == 0) for (n in intArrayOf(50, 53, 56)) synth.play(stab(n), 0.06f)
                } else if (boss) {
                    synth.play(low(bossLine[s % 8] + shift), 0.35f)
                    if (s % 4 == 0) synth.play(Sounds.kick, 0.5f)
                    if (s % 4 == 2) synth.play(Sounds.snare, 0.3f)
                    synth.play(Sounds.hat, 0.09f)
                    if (s % 8 == 0 || s % 8 == 3) for (n in intArrayOf(57, 60, 64)) synth.play(stab(n + shift), 0.07f)
                } else {
                    if (s % 16 == 0) synth.play(low(45 + shift), 0.35f)
                    if (s % 16 == 8) synth.play(low(41 + shift), 0.3f)
                    if (s % 2 == 0) synth.play(pluck(walk[(s / 2) % walk.size] + shift), 0.08f)
                    if (s % 4 == 3) synth.play(Sounds.hat, 0.05f)
                }
                seqStep++; seqNext += stepLen
            }
            seqSmp++
        }
    }
    private fun warm() {
        for (sh in SHIFT) { for (n in walk) pluck(n + sh); for (n in bossLine) low(n + sh); low(41 + sh); low(45 + sh); for (n in intArrayOf(57, 60, 64)) stab(n + sh) }
        for (n in wolfLine) low(n); for (n in intArrayOf(50, 53, 56)) stab(n)
    }
    private fun syncMusic() { synth.gen = if (musicOn && phase in listOf(1, 4, 5, 6)) music else null }
    override fun resumed() { syncMusic() }

    init {
        isClickable = true
        contentDescription = "The Shrine: the story of the wolf beneath it. Use the stick on the left to move and the sword button on the right to swing. Hold the sword button and let go for a spin."
    }

    private fun has(k: String) = k in relics

    /** Whether a run is saved and waiting. */
    fun saved() = RunSave.load(context)

    /** Starts a run: carries on the saved one if there is one and [resume] is set; otherwise a new run from the top. */
    fun start(resume: Boolean = true) {
        Thread { warm() }.start()
        val save = if (resume) RunSave.load(context) else null
        relics.clear(); boom = null; marks.clear(); flames.clear(); gooseOn = false; wolfPhase = 1; flash = 0f
        if (save != null) {
            chapter = save.chapter; step = save.step; hp = save.hp; maxHp = save.maxHp; relics.addAll(save.relics)
            jarUsed = save.jarUsed; glim = save.glim; kills = save.kills; entry = save.entry; altarUsed = save.altarUsed
        } else {
            RunSave.clear(context)
            kit?.let { if (it in Relics.KIT && Gear.has(it)) relics.add(it) }
            chapter = 0; step = 0; hp = 6; maxHp = 6; jarUsed = false; glim = 0; kills = 0; entry = 2; altarUsed = false
        }
        keys = 0; guardians = 0
        gooseOn = has("goose")
        phase = 1; phaseT = 0f; paused = false
        plan()
        resuming = save != null
        fieldMap = Field64(rnd.nextLong()); dungeon = null
        // a new run (or one saved out in the valley) starts at Mossback's camp; the caverns start again at their door
        if (save == null || save.step == 6) toField(-1)
        else if (chapter <= 1) { inField = true; enterDungeon(chapter) }
        else { inField = false; makeRoom() }
        resuming = false
        onStart?.invoke(); syncMusic()
        onFullscreen?.invoke(true)
        if (save == null) {
            val first = !Story.seenPrologue(context)
            tell(Story.prologue(first) + Story.chapterIntro(0)) { Story.markPrologue(context) }
        } else if (phase == 1) say("You pick up where you left off.")
    }

    /** Which rooms a chapter holds between its first room and its guardian: always treasure and the chapter's own kind of room, then one more. */
    private fun plan() {
        val r = java.util.Random(rnd.nextLong())
        val others = when (chapter) { 0 -> mutableListOf(1, 2, 5, 0); 1 -> mutableListOf(1, 2, 0, 4); else -> mutableListOf(4, 1, 2, 0) }
        val picks = mutableListOf(7, 8, others[r.nextInt(others.size)])
        if (!altarUsed && r.nextFloat() < 0.45f) picks[2] = 6 else if (r.nextFloat() < 0.3f) picks[2] = 11
        picks.shuffle(r)
        for (i in 0..2) planned[i] = picks[i]
    }

    private fun depth() = if (chapter >= 3) 16 else chapter * 5 + minOf(step, 4) + 1

    private fun idx(c: Int, r: Int) = r * COLS + c
    private fun doorAt(side: Int): Pair<Int, Int> = when (side) { 0 -> 5 to 0; 1 -> 10 to 4; 2 -> 5 to 8; else -> 0 to 4 }
    /** The tile just inside a door. */
    private fun inside(side: Int): Pair<Int, Int> = when (side) { 0 -> 5 to 1; 1 -> 9 to 4; 2 -> 5 to 7; else -> 1 to 4 }
    /** Near enough to a door that nothing may stand there: the tile inside it and the ones around that. */
    private fun doorZone(c: Int, r: Int) = (0..3).any { val (ic, ir) = inside(it); abs(c - ic) + abs(r - ir) <= 1 }

    private fun makeRoom() {
        kind = when { chapter >= 3 -> 10; step >= 5 -> 9; step == 4 -> 3; step == 0 -> 0; else -> planned[step - 1] }
        if (kind == 6) altarUsed = true
        var tries = 0
        while (true) { build(tries < 20); tries++; if (reachable() || tries > 24) break }
        if (!reachable()) { if (kind in listOf(1, 2, 6, 8)) kind = 0; build(false) }
        bg = null; roomT = 0f; cleared = false; hitInRoom = false; nearMoss = false
        room = depth()
        onRoom?.invoke(room)
        if (room > best) best = room
        if (phase == 1) RunSave.save(context, RunSave.Run(chapter, step, hp, maxHp, relics.toList(), jarUsed, glim, kills, entry, altarUsed))
        say(when (kind) {
            0 -> "Something stirs. The door is locked."
            1 -> "A stone block, and a plate in the floor."
            2 -> "Three dark crystals. Light them all."
            4 -> if (has("lantern")) "Pitch dark. Your lantern pushes it back." else "Pitch dark. A lantern would help in here."
            5 -> "The floor is slick. Careful how you stop."
            6 -> if (altarKnown) "Runes in the floor. The tablet names a song you know. Walk it." else "Runes in the floor. The tablet names a song you haven't learned yet."
            7 -> "A treasure room. Something's in the chest."
            8 -> when (chapter) { 0 -> "Flooded. Mind the water."; 1 -> "Vents in the floor. Watch for the glow."; else -> "Thorns everywhere. Cut a way through." }
            9 -> "A fire, a goose, and a tortoise with a stall."
            10 -> "The bottom of the shrine."
            11 -> "A guardian blocks the way."
            else -> Story.BOSSES[chapter] + "."
        })
        if (phase != 1) return
        when {
            kind == 3 -> tell(Story.bossIntro(chapter)) {}
            kind == 10 -> tell(Story.chapterIntro(3) + Story.bossIntro(3)) {}
            kind == 9 -> { if (!resuming) hp = minOf(maxHp, hp + 4); tell(Story.rest(chapter)) { say("The fire warms you. Walk over to Mossback to see his stall.") } }
            step == 0 && chapter in 1..2 -> tell(Story.chapterIntro(chapter)) {}
        }
    }

    /** Lays out a room of the current kind. [hazards] is off when a room keeps coming out blocked. */
    private fun build(hazards: Boolean) {
        seed = rnd.nextLong()
        val r = java.util.Random(seed)
        for (c in 0 until COLS) for (rr in 0 until ROWS) { solid[idx(c, rr)] = c == 0 || rr == 0 || c == COLS - 1 || rr == ROWS - 1; tile[idx(c, rr)] = 0 }
        pots.clear(); crystals.clear(); foes.clear(); spawn.clear(); drops.clear(); orbs.clear(); bits.clear(); bushes.clear(); vents.clear(); marks.clear(); flames.clear()
        plateX = -1; chestX = -1; chestState = 0; chestKind = 0; bTx = -1; pushFromX = -1
        altarSong = -1; altarSolved = false; altarOn = -1; altarPlayed.clear(); java.util.Arrays.fill(altarLit, 0f)
        shieldUp = has("shield"); ivx = 0f; ivy = 0f; boom = null; boomHit.clear(); stall = emptyList()
        exit = if (kind == 3 || kind == 9 || kind == 10) (entry + 2) % 4 else listOf(0, 1, 2, 3).filter { it != entry }.let { it[r.nextInt(it.size)] }
        roomName = when (kind) { 3 -> Story.BOSSES[chapter]; 9 -> "Mossback's Fire"; 10 -> "The Wolf's Lair"; else -> "The ${ROOM_ADJ[chapter.coerceIn(0, 2)].let { it[r.nextInt(it.size)] }} ${ROOM_NOUN[r.nextInt(ROOM_NOUN.size)]}" }
        val (ec, er) = doorAt(entry)
        hx = ec + 0.5f + (if (entry == 1) -1.2f else if (entry == 3) 1.2f else 0f); hy = er + 0.5f + (if (entry == 0) 1.2f else if (entry == 2) -1.2f else 0f)
        gx = hx - 0.8f; gy = hy + 0.3f
        fun taken(c: Int, rr: Int) = pots.any { it[0] == c && it[1] == rr } || crystals.any { it[0].toInt() == c && it[1].toInt() == rr } || bushes.any { it[0] == c && it[1] == rr } ||
            vents.any { it[0].toInt() == c && it[1].toInt() == rr } || (c == bTx && rr == bTy) || (c == plateX && rr == plateY)
        fun free(c: Int, rr: Int, edge: Boolean = false) = c in 1..9 && rr in 1..7 && (edge || (c in 2..8 && rr in 2..6)) && !solid[idx(c, rr)] && tile[idx(c, rr)] == 0 &&
            !doorZone(c, rr) && hypot(c + 0.5f - hx, rr + 0.5f - hy) > 2f && !taken(c, rr) && !(c == 5 && rr == 4)
        fun spot(edge: Boolean = false): Pair<Int, Int> { repeat(80) { val c = 1 + r.nextInt(COLS - 2); val rr = 1 + r.nextInt(ROWS - 2); if (free(c, rr, edge)) return c to rr }; return 2 to 2 }
        // the chapter's look underfoot
        val heavy = kind == 8
        if (hazards && kind !in listOf(3, 6, 9, 10)) when (chapter) {
            0 -> repeat(if (heavy) 3 else if (r.nextFloat() < 0.5f) 1 else 0) {
                val (c, rr) = spot(); val w = 1 + r.nextInt(3); val h = 1 + r.nextInt(2)
                for (a in c until minOf(9, c + w)) for (b in rr until minOf(7, rr + h)) if (free(a, b)) tile[idx(a, b)] = 1
            }
            1 -> {
                repeat(if (heavy) 7 else 2) { val (c, rr) = spot(); vents.add(floatArrayOf(c.toFloat(), rr.toFloat(), r.nextFloat() * VENT)) }
                if (heavy || r.nextFloat() < 0.3f) { val (c, rr) = spot(); for (a in c until minOf(9, c + 2)) if (free(a, rr)) tile[idx(a, rr)] = 2 }
            }
            2 -> {
                repeat(if (heavy) 13 else 3 + r.nextInt(3)) { val (c, rr) = spot(true); bushes.add(intArrayOf(c, rr, 0)) }
                repeat(if (heavy) 4 else 2) { val (c, rr) = spot(); tile[idx(c, rr)] = 3 }
            }
        }
        if (kind !in listOf(3, 9, 10)) repeat(2 + r.nextInt(3)) { val (c, rr) = spot(true); if (c == 1 || c == 9 || rr == 1 || rr == 7) pots.add(intArrayOf(c, rr, 0)) }
        val n = minOf(6, 2 + (minOf(step, 3) + 1) / 2 + chapter)
        fun foe(k: Int) {
            val (c, rr) = spot()
            foes.add(Foe(k, c + 0.5f, rr + 0.5f).apply {
                hp = when (k) { 2, 3, 5, 6 -> 2 + chapter / 2; 7 -> 3; 4 -> 1; else -> 1 + chapter / 2 }; maxHp = hp; st = r.nextFloat() + (if (k == 6 || k == 7) 1f else 0f)
            })
        }
        fun local(): Int = when (chapter) {
            0 -> intArrayOf(0, 0, 1, 5, 5)[r.nextInt(5)]
            1 -> intArrayOf(2, 6, 6, 1, 0)[r.nextInt(5)]
            else -> intArrayOf(7, 7, 3, 0, 2)[r.nextInt(5)]
        }
        when (kind) {
            0 -> { exitState = 1; repeat(n) { foe(local()) } }
            1 -> {
                exitState = 0
                repeat(60) {
                    if (plateX >= 0) return@repeat
                    val pc = 3 + r.nextInt(5); val pr = 3 + r.nextInt(3)
                    val dir = r.nextInt(4); val dx = intArrayOf(0, 1, 0, -1)[dir]; val dy = intArrayOf(-1, 0, 1, 0)[dir]
                    val bc = pc - dx * 2; val br = pr - dy * 2; val sc = bc - dx; val sr = br - dy
                    val ok = listOf(pc to pr, pc - dx to pr - dy, bc to br, sc to sr).all { (c, rr) -> c in 1..9 && rr in 1..7 && !solid[idx(c, rr)] && tile[idx(c, rr)] == 0 && !taken(c, rr) && !doorZone(c, rr) && hypot(c + 0.5f - hx, rr + 0.5f - hy) > 1.4f }
                    if (ok) { plateX = pc; plateY = pr; bTx = bc; bTy = br; bx = bc.toFloat(); by = br.toFloat(); bMove = 1f; pushFromX = sc; pushFromY = sr }
                }
                if (plateX < 0) { plateX = 6; plateY = 3; bTx = 4; bTy = 3; bx = 4f; by = 3f; bMove = 1f; pushFromX = 3; pushFromY = 3; for (c in 3..6) { tile[idx(c, 3)] = 0; bushes.removeAll { it[0] == c && it[1] == 3 } } }
                pots.removeAll { (it[0] == plateX && it[1] == plateY) || (it[0] == bTx && it[1] == bTy) }
                repeat(maxOf(1, n / 2)) { foe(local()) }
            }
            2 -> { exitState = 0; repeat(3) { val (c, rr) = spot(); crystals.add(floatArrayOf(c.toFloat(), rr.toFloat(), 0f, 0f)) }; repeat(maxOf(1, n / 2)) { foe(local()) } }
            4 -> { exitState = 1; repeat(n) { foe(if (r.nextFloat() < 0.45f) 3 else local()) } }
            5 -> { exitState = 1; repeat(n) { foe(if (r.nextFloat() < 0.6f) 4 else local()) } }
            6 -> {
                exitState = 2
                tabletRow = if (entry == 0) 6 else 2
                for (c in 4..6) solid[idx(c, tabletRow)] = true
                altarSong = r.nextInt(Songs.ALL.size)
                altarKnown = Songs.ALL[altarSong].key in Songs.learned(context)
                pots.removeAll { pt -> ALTAR.any { it[0] == pt[0] && it[1] == pt[1] } || (pt[1] == tabletRow && pt[0] in 4..6) }
            }
            7 -> { exitState = 2; chestX = 5; chestY = 4; chestState = 1; chestKind = 2; repeat(r.nextInt(2)) { foe(local()) } }
            8 -> { exitState = 1; repeat(minOf(7, n + 1)) { foe(local()) } }
            9 -> { exitState = 2; solid[idx(5, 4)] = true; solid[idx(3, 3)] = true }
            10 -> {
                exitState = 0
                foes.add(Foe(23, 5.5f, 2.5f).apply { big = true; hp = 21; maxHp = 21; st = 2.5f; vx = -PI.toFloat() / 2 })
            }
            11 -> {
                exitState = 0
                val bk = r.nextInt(3)
                foes.add(Foe(10 + bk, 5.5f, 3.5f).apply { big = true; hp = intArrayOf(6, 4, 5)[bk] + chapter * 2; maxHp = hp; st = 1.5f })
                if (bk == 2) solid[idx(5, 3)] = true
            }
            else -> {
                exitState = 0
                val boss = 20 + chapter
                foes.add(Foe(boss, 5.5f, 3.2f).apply { big = true; hp = intArrayOf(14, 10, 12)[chapter]; maxHp = hp; st = 1.8f; mark = hp; vx = 1.5f; vy = 3f })
                if (boss == 22) { solid[idx(5, 3)] = true; buds(foes.last()) }
            }
        }
        if (kind == 10 || kind == 3 || kind == 11) pots.clear()
        // gear you carry never sits on top of anything
        bTx = if (plateX < 0) -1 else bTx
    }

    /** The Thornmother's buds: cut all three and she has to open. */
    private fun buds(mom: Foe) {
        for ((x, y) in listOf(2.5f to 3.5f, 8.5f to 3.5f, 5.5f to 5.6f)) spawn.add(Foe(25, x, y).apply { hp = 2 + mom.n; maxHp = hp })
        if (mom.n == 0) { foes.addAll(spawn); spawn.clear() }
    }

    /** Whether you can get from where you start to the way out (and to everything a puzzle needs). */
    private fun reachable(): Boolean {
        val seen = BooleanArray(COLS * ROWS)
        fun open(c: Int, r: Int): Boolean {
            if (c < 0 || r < 0 || c >= COLS || r >= ROWS) return false
            if (solid[idx(c, r)]) return false
            if (tile[idx(c, r)] == 1 || tile[idx(c, r)] == 2) return false
            if (crystals.any { it[0].toInt() == c && it[1].toInt() == r }) return false
            if (c == bTx && r == bTy && bTx >= 0) return false
            if (c == 5 && r == 4 && kind in listOf(0, 4, 5, 8, 11)) return false
            return true
        }
        val q = ArrayDeque<Int>()
        val sc = hx.toInt(); val sr = hy.toInt()
        if (!open(sc, sr)) return false
        seen[idx(sc, sr)] = true; q.add(idx(sc, sr))
        while (q.isNotEmpty()) {
            val i = q.removeFirst(); val c = i % COLS; val r = i / COLS
            for ((dc, dr) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { val nc = c + dc; val nr = r + dr; if (open(nc, nr) && !seen[idx(nc, nr)]) { seen[idx(nc, nr)] = true; q.add(idx(nc, nr)) } }
        }
        fun got(c: Int, r: Int) = c in 0 until COLS && r in 0 until ROWS && seen[idx(c, r)]
        if (kind != 10) { val (ic, ir) = inside(exit); if (!got(ic, ir)) return false }
        for (cr in crystals) { val c = cr[0].toInt(); val r = cr[1].toInt(); if (!(got(c + 1, r) || got(c - 1, r) || got(c, r + 1) || got(c, r - 1))) return false }
        if (pushFromX >= 0 && !got(pushFromX, pushFromY)) return false
        if (kind == 6) for (a in ALTAR) if (!got(a[0], a[1])) return false
        return true
    }

    private fun say(s: String) { msg = s; msgT = phaseT }
    private fun tip(s: String) { if (phaseT - tipT > 4f) { tipT = phaseT; say(s) } }

    /** Plays some story beats, then [then]. */
    private fun tell(list: List<Beat>, then: () -> Unit) {
        if (list.isEmpty()) { then(); return }
        beats = list; beatI = 0; beatT = 0f; afterBeats = then
        phase = 4; stickId = -1; stickX = 0f; stickY = 0f; swordId = -1; swordDown = -1f
        syncMusic()
    }

    private fun endBeats() {
        val then = afterBeats; afterBeats = null; beats = emptyList()
        if (phase == 4) phase = 1
        then?.invoke()
        syncMusic()
    }

    /** Offers three pieces of gear to choose from, then [then]. */
    private fun choose(then: () -> Unit) {
        offers = Relics.offer(rnd, Gear.owned(), relics, 3)
        if (offers.isEmpty()) { Purse.add(context, 20); glim += 20; then(); return }
        afterPick = then; phase = 5; phaseT = 0f
    }

    private fun give(key: String) {
        val rel = Relics.get(key) ?: return
        relics.add(key)
        if (key == "heart") { maxHp = minOf(20, maxHp + 2); hp = minOf(maxHp, hp + 2); onHeart?.invoke() }
        if (key == "goose") { gooseOn = true; gx = hx - 0.8f; gy = hy + 0.3f }
        if (key == "shield") shieldUp = true
        say("${rel.name}: ${rel.text}")
        synth.play(Wind.treasure, 0.6f)
        onGear?.invoke(relics.size)
    }

    private fun blocked(x: Float, y: Float, rad: Float, flier: Boolean = false): Boolean {
        for ((cx, cy) in listOf(x - rad to y - rad, x + rad to y - rad, x - rad to y + rad, x + rad to y + rad)) {
            val c = cx.toInt(); val r = cy.toInt()
            if (c < 0 || r < 0 || c >= COLS || r >= ROWS) return true
            if (solid[idx(c, r)]) {
                val (dc, dr) = doorAt(exit)
                if (!(c == dc && r == dr && exitState == 2)) return true
            }
            if (!flier) {
                if (tile[idx(c, r)] == 1 || tile[idx(c, r)] == 2) return true
                if (pots.any { it[2] == 0 && it[0] == c && it[1] == r }) return true
                if (bushes.any { it[2] == 0 && it[0] == c && it[1] == r }) return true
                if (crystals.any { it[0].toInt() == c && it[1].toInt() == r }) return true
                if (chestState > 0 && c == chestX && r == chestY) return true
                if (bTx >= 0 && c == bx.toInt() && r == by.toInt() && bMove >= 1f) return true
            }
        }
        return false
    }

    override fun performClick(): Boolean { super.performClick(); if (phase == 1) attack(); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                menuSel = -1
                // hold on to the touch while playing; anywhere else, the page can still scroll
                if (phase == 1 && (full || y > oy + ROWS * ts)) parent?.requestDisallowInterceptTouchEvent(true)
                if (paused) { taps.firstOrNull { it.first.contains(x, y) }?.second?.invoke(); return true }
                when (phase) {
                    0 -> { val hit = taps.firstOrNull { it.first.contains(x, y) }; if (hit != null) hit.second() else start(true); return true }
                    3 -> { if (phaseT > 0.8f) start(false); return true }
                    7 -> { if (phaseT > 0.8f) { phase = 0; phaseT = 0f; syncMusic(); onFullscreen?.invoke(false) }; return true }
                    4 -> {
                        if (taps.firstOrNull { it.first.contains(x, y) }?.second?.invoke() != null) return true
                        advanceStory()
                        return true
                    }
                    5, 6 -> { if (phaseT > 0.35f) taps.firstOrNull { it.first.contains(x, y) }?.second?.invoke(); return true }
                }
                val id = e.getPointerId(i)
                if (full && hypot(x - pauseC[0], y - pauseC[1]) < 24 * d) { paused = true; release(); return true }
                for (b in 0..3) if (hypot(x - btnC[b][0], y - btnC[b][1]) < btnC[b][2] * 1.2f) { btnId[b] = id; press(b, true); return true }
                if (!inField && kind == 9 && y < oy + ROWS * ts && stallHit(x, y)) { openStall(); return true }
                val stickZone = x < width * 0.45f && (if (wide) y > height * 0.3f else y > oy + ROWS * ts)
                if (stickZone && stickId < 0) {
                    // the stick comes to your thumb
                    stickId = id
                    val loY = if (wide) height * 0.3f else oy + ROWS * ts + stickR * 0.6f
                    stickC[0] = maxOf(stickR + 8 * d, minOf(width * 0.45f - stickR * 0.3f, x))
                    stickC[1] = maxOf(loY, minOf(height - stickR - 6 * d, y))
                    aim(x, y)
                } else if (inField && lookId < 0) {
                    lookId = id; lookX = x; lookY = y
                    // a quick double tap puts the camera back behind you
                    if (phaseT - lookTap < 0.3f) world?.recenter = true
                    lookTap = phaseT
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (stickId >= 0) { val k = e.findPointerIndex(stickId); if (k >= 0) aim(e.getX(k), e.getY(k)) }
                if (lookId >= 0) {
                    val k = e.findPointerIndex(lookId)
                    if (k >= 0) {
                        val x = e.getX(k); val y = e.getY(k)
                        world?.let { it.lookX -= (x - lookX) / d * 0.011f; it.lookY += (y - lookY) / d * 0.006f }
                        lookX = x; lookY = y
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val cancel = e.actionMasked == MotionEvent.ACTION_CANCEL
                val id = e.getPointerId(i)
                if (cancel || id == stickId) { stickId = -1; stickX = 0f; stickY = 0f; stickC[0] = stickHome[0]; stickC[1] = stickHome[1] }
                if (cancel || id == lookId) lookId = -1
                for (b in 0..3) if (cancel || id == btnId[b]) { if (btnId[b] >= 0) press(b, false, cancel); btnId[b] = -1 }
                if (e.actionMasked == MotionEvent.ACTION_UP || cancel) parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun advanceStory() {
        val b = beats.getOrNull(beatI) ?: return
        if (beatT * 55f < b.text.length) beatT = b.text.length / 55f + 0.01f
        else { beatI++; beatT = 0f; if (beatI >= beats.size) endBeats() }
    }

    private fun aim(x: Float, y: Float) {
        var dx = (x - stickC[0]) / stickR; var dy = (y - stickC[1]) / stickR
        val m = hypot(dx, dy); if (m > 1f) { dx /= m; dy /= m }
        stickX = dx; stickY = dy
    }

    /** A button goes down or comes up (from a thumb or a controller): 0 sword, 1 jump / roll, 2 item, 3 shield. */
    private fun press(b: Int, down: Boolean, cancel: Boolean = false) {
        btnHeld[b] = down
        if (phase != 1 || paused) { if (!down) { swordDown = -1f; guard = false; world?.let { it.swordHeld = false; it.shieldHeld = false } }; return }
        val f = world
        when (b) {
            0 -> if (down) { swordDown = phaseT; if (f != null) f.swordHeld = true else attack() }
                 else { if (f != null) f.swordHeld = false else if (!cancel && swordDown >= 0f && phaseT - swordDown > 0.6f) spinAttack(); swordDown = -1f }
            1 -> if (down) { if (f != null) f.jumpPressed = true else roll() }
            2 -> if (down) { if (f != null) f.itemPressed = true else useItem() }
            3 -> { guard = down; f?.shieldHeld = down }
        }
    }

    /** Lets go of everything (pausing, or the game losing focus). */
    private fun release() {
        for (b in 0..3) { if (btnHeld[b]) press(b, false, true); btnId[b] = -1; padHeld[b] = false }
        stickId = -1; stickX = 0f; stickY = 0f; lookId = -1; stickC[0] = stickHome[0]; stickC[1] = stickHome[1]
    }

    /** A quick roll the way you're facing: nothing can touch you while you're tumbling. */
    private fun roll() {
        if (rollT > 0f || swing >= 0f || spin >= 0f) return
        rollT = 0.32f; synth.play(Wind.swish, 0.3f); rumble(25, 0.3f)
    }

    /** The item button in a room: throws the boomerang, if you have it. */
    private fun useItem() {
        if (has("boomerang")) { if (boom == null) { boom = floatArrayOf(hx, hy, fx * 9f, fy * 9f, 0f, 0f); boomHit.clear(); synth.play(Wind.swish, 0.4f) } }
        else say("Nothing to use yet. Mossback's cart sells a boomerang.")
    }

    // ---- a controller: A jumps and rolls, B and X swing, Y uses your item, the shoulders and triggers guard, Start pauses
    private fun padButton(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_A -> 1
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X -> 0
        KeyEvent.KEYCODE_BUTTON_Y -> 2
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> 3
        else -> -1
    }

    private fun isDpad(code: Int) = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN || code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val pad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK) || KeyEvent.isGamepadButton(keyCode)
        if (!pad && !isDpad(keyCode)) return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> { hatX = -1f; return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { hatX = 1f; return true }
            KeyEvent.KEYCODE_DPAD_UP -> { hatY = -1f; return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { hatY = 1f; return true }
            KeyEvent.KEYCODE_BUTTON_START -> {
                if (event.repeatCount == 0) { if (phase == 1 && full) { paused = !paused; release() } else if (phase == 0) start(true) }
                return true
            }
        }
        val b = padButton(keyCode)
        if (event.repeatCount > 0) return b >= 0
        // in a menu: A picks what the cursor's on (or the first choice), B backs out
        if (b >= 0 && (paused || phase == 0 || phase == 5 || phase == 6)) {
            val browsing = (phase == 5 || phase == 6) && !paused
            if (b == 1) {
                val i = if (menuSel in taps.indices) menuSel else if (browsing && choiceFrom in taps.indices) choiceFrom else -1
                if (i >= 0) taps[i].second() else if (phase == 0) start(true)
            } else if (b == 0 && paused) paused = false
            else if (b == 0 && phase == 6 && !paused) { phase = 1; phaseT = 0f; browseI = 0; menuSel = -1; syncMusic() }
            return true
        }
        // outside play, A or B moves the story along and starts things
        if (b == 1 || b == 0) when (phase) {
            0 -> { start(true); return true }
            3 -> { if (phaseT > 0.8f) start(false); return true }
            4 -> { advanceStory(); return true }
            7 -> { if (phaseT > 0.8f) { phase = 0; phaseT = 0f; syncMusic(); onFullscreen?.invoke(false) }; return true }
        }
        if (b >= 0 && !paused) { if (!padHeld[b]) { padHeld[b] = true; press(b, true) }; return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> { hatX = 0f; return true }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> { hatY = 0f; return true }
        }
        val b = padButton(keyCode)
        if (b >= 0) { if (padHeld[b]) { padHeld[b] = false; press(b, false) }; return true }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.actionMasked != MotionEvent.ACTION_MOVE) return super.onGenericMotionEvent(e)
        fun ax(a: Int): Float { val v = e.getAxisValue(a); return if (abs(v) < 0.18f) 0f else v }
        padX = ax(MotionEvent.AXIS_X); padY = ax(MotionEvent.AXIS_Y)
        padRX = ax(MotionEvent.AXIS_Z); padRY = ax(MotionEvent.AXIS_RZ)
        val hx2 = e.getAxisValue(MotionEvent.AXIS_HAT_X); val hy2 = e.getAxisValue(MotionEvent.AXIS_HAT_Y)
        hatX = if (abs(hx2) > 0.5f) hx2 else 0f; hatY = if (abs(hy2) > 0.5f) hy2 else 0f
        val trig = maxOf(maxOf(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_RTRIGGER)), maxOf(e.getAxisValue(MotionEvent.AXIS_BRAKE), e.getAxisValue(MotionEvent.AXIS_GAS))) > 0.5f
        if (trig != padHeld[3] && !paused) { padHeld[3] = trig; press(3, trig) }
        return true
    }

    /** A buzz: on a controller that can, otherwise the phone. [amp] is 0..1. */
    private fun rumble(ms: Int, amp: Float) {
        if (!rumbleOn) return
        val a = (amp * 255).toInt().coerceIn(1, 255)
        try {
            val effect = android.os.VibrationEffect.createOneShot(ms.toLong(), a)
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                for (id in InputDevice.getDeviceIds()) {
                    val dev = InputDevice.getDevice(id) ?: continue
                    if (!dev.supportsSource(InputDevice.SOURCE_GAMEPAD)) continue
                    val vm = dev.vibratorManager
                    if (vm.vibratorIds.isNotEmpty()) { vm.defaultVibrator.vibrate(effect); return }
                }
                context.getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(effect)
            }
        } catch (_: Exception) {}
    }

    /** The back button while playing: pause first, leave from the pause menu. */
    fun back() { if (paused || phase != 1) leave() else { paused = true; release() } }

    /** Back out of fullscreen to the page. The run is saved at the last door (or out in the valley). */
    fun leave() {
        release(); paused = false
        if (phase == 1 && inField) RunSave.save(context, RunSave.Run(chapter, if (inDungeon) 0 else 6, hp, maxHp, relics.toList(), jarUsed, glim, kills, entry, altarUsed))
        phase = 0; phaseT = 0f; syncMusic()
        onFullscreen?.invoke(false)
    }

    private fun power() = 1 + (if (has("whet")) 1 else 0) + (if (has("sword")) 1 else 0)
    private fun reach() = 1.25f + (if (has("wide")) 0.35f else 0f) + (if (has("sword")) 0.2f else 0f)
    private fun swingTime() = if (has("swift")) 0.13f else 0.22f
    /** How much a hit takes off you here: from the temple down, everything hits half a heart harder. */
    private fun hurtBy(base: Int) = base + if (chapter >= 2) 1 else 0

    private fun attack() {
        if (swing >= 0f || spin >= 0f) return
        swing = 0f; synth.play(Wind.swish, 0.6f); hitAround(reach(), true)
    }

    private fun spinAttack() {
        if (spin >= 0f) return
        spin = 0f; synth.play(Wind.swish, 0.8f); synth.play(Wind.swish, 0.5f); hitAround(reach() + 0.3f, false)
        if (has("ember")) for (k in 0 until 8) { val a = k * PI.toFloat() / 4; flames.add(floatArrayOf(hx + cos(a) * 1.25f, hy + sin(a) * 1.25f, 0f, 0f)) }
        if (has("boomerang") && boom == null) { boom = floatArrayOf(hx, hy, fx * 9f, fy * 9f, 0f, 0f); boomHit.clear() }
        onSpin?.invoke(); rumble(40, 0.45f)
    }

    private fun inArc(x: Float, y: Float, range: Float, arc: Boolean): Boolean {
        val dx = x - hx; val dy = y - hy; val dist = hypot(dx, dy)
        if (dist > range) return false
        if (!arc || dist < 0.35f) return true
        val dot = (dx * fx + dy * fy) / dist
        return dot > (if (has("wide")) -0.2f else 0.25f)
    }

    /** Hits a foe if it can be hit right now. Returns whether it landed. Never changes the list of foes (new ones wait in [spawn]). */
    private fun strike(f: Foe, n: Int, fromX: Float, fromY: Float, push: Boolean = true, quiet: Boolean = false): Boolean {
        if (f.flash > 0f || f.hp <= 0) return false
        val guarded = when (f.kind) {
            11 -> f.state != 3
            12 -> f.state != 1
            20 -> f.state == 3 || f.state == 4
            21 -> f.state != 3
            22 -> f.state != 1
            23 -> f.state != 3
            else -> false
        }
        if (guarded) {
            if (quiet) return false
            when (f.kind) {
                11 -> tip("The shell is too hard. Make it crash into a wall.")
                21 -> tip("Your sword bounces off. Wait for the hammer to stick in the floor.")
                22 -> tip("She's closed tight. Cut her three buds.")
                23 -> tip("Too fast to hit. Make it lunge and crash.")
            }
            synth.play(Sounds.pop, 0.4f); return false
        }
        f.hp -= n; f.flash = 0.25f
        if (has("frost")) f.slow = 2f
        if (push && !f.big && f.kind != 7 && f.kind != 25) {
            val dx = f.x - fromX; val dy = f.y - fromY; val m = maxOf(0.1f, hypot(dx, dy))
            f.vx = dx / m * 6f; f.vy = dy / m * 6f; f.st = 0.25f; f.state = 9
        }
        synth.play(Sounds.kick, 0.5f); synth.play(Sounds.pop, 0.4f)
        if (f.kind == 10 && f.hp > 0 && foes.count { it.kind == 0 } + spawn.size < 4)
            spawn.add(Foe(0, f.x + (rnd.nextFloat() - 0.5f), f.y + 0.8f).apply { hp = 1; maxHp = 1; state = 9; vx = (rnd.nextFloat() - 0.5f) * 6f; vy = 4f; st = 0.3f })
        return true
    }

    private fun breakPot(pt: IntArray) {
        pt[2] = 1; synth.play(Wind.crunch, 0.6f)
        repeat(7) { bits.add(Bit(pt[0] + 0.5f, pt[1] + 0.5f, (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, argb(0xFFA5683A))) }
        val q = rnd.nextFloat(); val heart = if (has("clover")) 0.16f else 0.08f
        if (q < heart && hp < maxHp) drops.add(Drop(0, pt[0] + 0.5f, pt[1] + 0.5f)) else if (q < 0.5f) drops.add(Drop(1, pt[0] + 0.5f, pt[1] + 0.5f))
        if (has("bombs")) {
            // bomb pots: the pot goes up, and takes anything close with it
            val x = pt[0] + 0.5f; val y = pt[1] + 0.5f
            repeat(14) { bits.add(Bit(x, y, (rnd.nextFloat() - 0.5f) * 9f, (rnd.nextFloat() - 0.5f) * 9f, if (it % 2 == 0) argb(0xFFFFA23A) else argb(0xFFFFE07A))) }
            for (f in foes) if (hypot(f.x - x, f.y - y) < 1.5f) strike(f, 2, x, y, quiet = true)
            synth.play(Sounds.crash, 0.5f)
        }
    }

    private fun hitAround(range: Float, arc: Boolean) {
        var landed = false
        for (f in foes) if (inArc(f.x, f.y, range + (if (f.big) 0.8f else 0f), arc)) if (strike(f, power(), hx, hy)) landed = true
        if (landed) rumble(30, 0.35f)
        for (pt in pots) if (pt[2] == 0 && inArc(pt[0] + 0.5f, pt[1] + 0.5f, range, arc)) breakPot(pt)
        for (b in bushes) if (b[2] == 0 && inArc(b[0] + 0.5f, b[1] + 0.5f, range, arc)) {
            b[2] = 1; synth.play(Wind.crunch, 0.4f)
            repeat(8) { bits.add(Bit(b[0] + 0.5f, b[1] + 0.5f, (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, if (it % 2 == 0) argb(0xFF4E8A42) else argb(0xFF6AA85A))) }
            if (rnd.nextFloat() < 0.25f) drops.add(Drop(1, b[0] + 0.5f, b[1] + 0.5f))
        }
        for (c in crystals) if (inArc(c[0] + 0.5f, c[1] + 0.5f, range, arc) && exitState == 0) { c[2] = 1f; c[3] = 9f; synth.play(Sounds.bell(Sounds.midi(84 + crystals.indexOf(c) * 3), 0.6f), 0.5f) }
        for (o in orbs) if (inArc(o.x, o.y, range, arc)) o.t = 99f
    }

    private fun hurt(n: Int, fromX: Float, fromY: Float) {
        if (inv > 0f || rollT > 0f || phase != 1) return
        val dx = hx - fromX; val dy = hy - fromY; val m = maxOf(0.1f, hypot(dx, dy)); kx = dx / m * 7f; ky = dy / m * 7f
        if (guard && has("shield") && (-dx * fx - dy * fy) / m > 0.2f) {
            // held up in time: the pot lid takes it
            shieldFlash = 0.3f; inv = 0.35f; kx *= 0.5f; ky *= 0.5f
            synth.play(Sounds.pop, 0.6f); rumble(45, 0.5f)
            return
        }
        if (shieldUp) {
            // the pot lid takes the first hit in a room
            shieldUp = false; shieldFlash = 0.5f; inv = 0.8f
            synth.play(Sounds.pop, 0.7f); synth.play(Sounds.bell(Sounds.midi(64), 0.3f), 0.4f)
            repeat(6) { bits.add(Bit(hx - dx / m * 0.3f, hy - dy / m * 0.3f, (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, argb(0xFFC9D2DA))) }
            return
        }
        inv = 1.3f; hitInRoom = true
        synth.play(Wind.ouch, 0.7f); rumble(140, 0.9f)
        if (has("thorns")) for (f in foes) if (hypot(f.x - hx, f.y - hy) < 1.6f) strike(f, 1, hx, hy, push = false, quiet = true)
        damage(n)
    }

    /** Takes [n] half-hearts off, and sees whether that's the end (fireflies first, if you have them). */
    private fun damage(n: Int) {
        hp -= n
        if (hp <= 0 && has("jar") && !jarUsed) {
            jarUsed = true; hp = 4; inv = 2.2f; flash = 1f
            say("The fireflies lift you back up."); synth.play(Wind.solved, 0.7f)
            return
        }
        if (hp <= 0) { hp = 0; phase = 3; phaseT = 0f; syncMusic(); RunSave.clear(context); onOver?.invoke(room) }
    }

    private fun openExit(text: String) {
        if (exitState == 2) return
        exitState = 2; say(text)
        synth.play(Wind.solved, 0.6f); synth.play(low(36), 0.5f)
        clearRoom()
    }

    /** The room's fight or puzzle is done: second wind, if you have it. Once per room. */
    private fun clearRoom() {
        if (cleared) return
        cleared = true
        if (has("wind") && hp < maxHp) { hp += 1; synth.play(Sounds.bell(Sounds.midi(88), 0.4f), 0.3f) }
    }

    override fun tick(s: Float) {
        phaseT += s
        val bi = bits.iterator(); while (bi.hasNext()) { val b = bi.next(); b.age += s; b.x += b.vx * s; b.y += b.vy * s; b.vy += 12f * s; if (b.age > 0.7f) bi.remove() }
        if (fade > 0f) fade -= s
        if (flash > 0f) flash = maxOf(0f, flash - s * 0.8f)
        if (phase == 4) beatT += s
        // a controller's stick stands in for the touch one
        if (stickId < 0) {
            val gx2 = if (abs(padX) > abs(hatX)) padX else hatX; val gy2 = if (abs(padY) > abs(hatY)) padY else hatY
            val m = hypot(gx2, gy2); stickX = if (m > 1f) gx2 / m else gx2; stickY = if (m > 1f) gy2 / m else gy2
        }
        if (phase == 1 && !paused) { if (inField) playField(s) else play(s) }
        if (inField) { fieldMap?.shopCam = phase == 6; if (phase != 1 || paused) world?.idle(s) }
        menuNav(s)
        invalidate()
    }

    private fun play(s: Float) {
        roomT += s
        if (inv > 0f) inv -= s
        if (swing >= 0f) { swing += s; if (swing > swingTime()) swing = -1f }
        if (spin >= 0f) { spin += s; if (spin > 0.45f) spin = -1f }
        // move
        var mx = stickX; var my = stickY
        if (abs(mx) > 0.15f || abs(my) > 0.15f) { val m = hypot(mx, my); fx = mx / m; fy = my / m } else { mx = 0f; my = 0f }
        if (rollT > 0f) { rollT -= s; mx = fx; my = fy }
        val speed = 4.2f * (if (spin >= 0f) 0.3f else 1f) * (if (has("boots")) 1.2f else 1f) * (if (rollT > 0f) 2.3f else if (guard && has("shield")) 0.45f else 1f)
        var vx = mx * speed + kx; var vy = my * speed + ky
        if (kind == 5) {
            // slick floor: you keep sliding, and it takes a moment to turn
            ivx += (mx * speed - ivx) * minOf(1f, s * 1.5f); ivy += (my * speed - ivy) * minOf(1f, s * 1.5f)
            vx = ivx + kx; vy = ivy + ky
        }
        kx *= maxOf(0f, 1f - s * 8f); ky *= maxOf(0f, 1f - s * 8f)
        val rad = 0.3f
        if (!blocked(hx + vx * s, hy, rad)) hx += vx * s else { ivx *= -0.3f }
        if (!blocked(hx, hy + vy * s, rad)) hy += vy * s else { ivy *= -0.3f }
        if (shieldFlash > 0f) shieldFlash -= s
        val hc = hx.toInt(); val hr = hy.toInt()
        // thorns underfoot, and the forge's vents
        if (hc in 0 until COLS && hr in 0 until ROWS && tile[idx(hc, hr)] == 3) hurt(hurtBy(1), hx, hy + 0.01f)
        for (v in vents) { val k = (phaseT + v[2]) % VENT; if (k > VENT - 0.6f && v[0].toInt() == hc && v[1].toInt() == hr) hurt(hurtBy(2), v[0] + 0.5f, v[1] + 0.5f) }
        // the rune altar: stepping on a stone plays its note; walk the song on the tablet to open it
        if (kind == 6 && altarSong >= 0) {
            val k = ALTAR.indexOfFirst { it[0] == hc && it[1] == hr }
            if (k != altarOn) {
                altarOn = k
                if (k >= 0 && !altarSolved) {
                    altarPlayed.add(k); if (altarPlayed.size > 12) altarPlayed.removeAt(0)
                    altarLit[k] = 1f
                    synth.play(Wind.tone(Wind.NOTES[k], 0.5f), 0.6f)
                    val want = Songs.ALL[altarSong].notes.toList()
                    if (altarPlayed.size >= want.size && altarPlayed.takeLast(want.size) == want) {
                        altarSolved = true
                        val cr = if (tabletRow == 2) 6 else 2
                        chestX = 5; chestY = cr; if (hypot(hx - 5.5f, hy - (cr + 0.5f)) < 1.2f) { chestY = 4 }
                        chestState = 1; chestKind = 1
                        say("The runes answer. A chest rises out of the floor."); synth.play(Wind.solved, 0.7f)
                        onAltar?.invoke()
                    }
                }
            }
            for (i in 0..5) if (altarLit[i] > 0f) altarLit[i] = maxOf(0f, altarLit[i] - s * 0.7f)
        }
        // Mossback's stall: walk up to him to see it
        if (kind == 9) {
            val near = hypot(hx - 3.5f, hy - 4.4f) < 1.6f
            if (near && !nearMoss) openStall()
            if (hypot(hx - 3.5f, hy - 4.4f) > 2.2f) nearMoss = false
        }
        // push the block
        if (bTx >= 0 && bMove >= 1f && exitState != 2) {
            val ddx = if (abs(mx) > 0.7f) (if (mx > 0) 1 else -1) else 0; val ddy = if (abs(my) > 0.7f) (if (my > 0) 1 else -1) else 0
            val bc = bx.toInt(); val br = by.toInt()
            val touching = (ddx != 0 && ddy == 0 && abs(hy - (br + 0.5f)) < 0.4f && abs(hx + ddx * 0.75f - (bc + 0.5f)) < 0.45f) ||
                (ddy != 0 && ddx == 0 && abs(hx - (bc + 0.5f)) < 0.4f && abs(hy + ddy * 0.75f - (br + 0.5f)) < 0.45f)
            if (touching) {
                pushT += s
                if (pushT > 0.35f) {
                    pushT = 0f
                    val nc = bc + ddx; val nr = br + ddy
                    val free = nc in 1..9 && nr in 1..7 && !solid[idx(nc, nr)] && tile[idx(nc, nr)] == 0 && pots.none { it[2] == 0 && it[0] == nc && it[1] == nr } &&
                        bushes.none { it[2] == 0 && it[0] == nc && it[1] == nr } && crystals.none { it[0].toInt() == nc && it[1].toInt() == nr }
                    if (free) { bFromX = bx; bFromY = by; bTx = nc; bTy = nr; bMove = 0f; synth.play(low(33), 0.3f) }
                }
            } else pushT = 0f
        }
        if (bMove < 1f) {
            bMove = minOf(1f, bMove + s / 0.25f); bx = bFromX + (bTx - bFromX) * bMove; by = bFromY + (bTy - bFromY) * bMove
            if (bMove >= 1f && bTx == plateX && bTy == plateY) { openExit("Click. The door opens."); onPuzzle?.invoke() }
        }
        // crystals go dark again unless they're all lit
        if (kind == 2 && exitState == 0) {
            for (c in crystals) if (c[2] > 0f) { c[3] -= s; if (c[3] <= 0f) { c[2] = 0f; synth.play(Sounds.pop, 0.3f) } }
            if (crystals.isNotEmpty() && crystals.all { it[2] > 0f }) openExit("Every crystal shines. The door opens.")
        }
        // foes: they give you a moment when you walk in
        if (roomT > 0.9f) for (f in foes) foeStep(f, s) else for (f in foes) f.t += s
        foes.addAll(spawn); spawn.clear()
        // fire left by the ember charm
        val fi = flames.iterator()
        while (fi.hasNext()) { val fl = fi.next(); fl[2] += s; fl[3] += s
            if (fl[3] >= 0.4f) { fl[3] = 0f; for (f in foes) if (hypot(f.x - fl[0], f.y - fl[1]) < 0.6f + (if (f.big) 0.6f else 0f)) strike(f, 1, fl[0], fl[1], push = false, quiet = true) }
            if (fl[2] > 1.8f) fi.remove() }
        // the boomerang
        boom?.let { b ->
            b[4] += s
            if (b[5] == 0f) { b[0] += b[2] * s; b[1] += b[3] * s; if (b[4] > 0.45f || blocked(b[0], b[1], 0.1f, true)) { b[5] = 1f; boomHit.clear() } }
            else { val dx = hx - b[0]; val dy = hy - b[1]; val m = maxOf(0.05f, hypot(dx, dy)); b[0] += dx / m * 10f * s; b[1] += dy / m * 10f * s; if (m < 0.5f) boom = null }
            for (f in foes) if (f !in boomHit && hypot(f.x - b[0], f.y - b[1]) < 0.6f + (if (f.big) 0.6f else 0f)) { boomHit.add(f); strike(f, 1, b[0], b[1], quiet = true) }
            for (dr in drops) if (hypot(dr.x - b[0], dr.y - b[1]) < 0.5f) { dr.x = hx; dr.y = hy }
            for (pt in pots) if (pt[2] == 0 && hypot(pt[0] + 0.5f - b[0], pt[1] + 0.5f - b[1]) < 0.55f) breakPot(pt)
        }
        // the goose: follows you, and goes after anything close
        if (gooseOn) gooseStep(s)
        // the dead
        val dead = foes.filter { it.hp <= 0 }
        for (f in dead) {
            foes.remove(f)
            repeat(if (f.big) 24 else 8) { bits.add(Bit(f.x, f.y, (rnd.nextFloat() - 0.5f) * 6f, (rnd.nextFloat() - 0.5f) * 6f, if (f.kind == 23) argb(0xFFFFF2A0) else argb(0xFFE8E0C8))) }
            if (f.kind != 25) { kills++; Beasts.add(context, f.kind) }
            if (f.big) {
                guardians++; synth.play(Sounds.crash, 0.6f); synth.play(Sounds.kick, 0.9f)
                if (f.kind == 12 || f.kind == 22) solid[idx(5, 3)] = false
                onBoss?.invoke(f.kind, !hitInRoom)
                glim += 10; Purse.add(context, 10)
                bossDown(f)
            } else if (f.kind != 25) {
                val q = rnd.nextFloat(); val heart = if (has("clover")) 0.1f else 0.05f
                if (q < heart && hp < maxHp) drops.add(Drop(0, f.x, f.y)) else if (q < (if (has("magnet")) 0.55f else 0.35f)) drops.add(Drop(1, f.x, f.y))
            }
        }
        if (kind in listOf(0, 4, 5, 8) && foes.isEmpty() && chestState == 0) {
            chestX = 5; chestY = 4; if (hypot(hx - 5.5f, hy - 4.5f) < 1.2f) chestX = 3; chestState = 1; say("A chest appears."); synth.play(Wind.solved, 0.5f)
            clearRoom()
            if (kind == 4) onDark?.invoke()
            if (kind == 5) onIce?.invoke()
        }
        // orbs, seeds, fireballs, bubbles
        val oi = orbs.iterator()
        while (oi.hasNext()) { val o = oi.next(); o.t += s; o.x += o.vx * s; o.y += o.vy * s
            if (o.t > 6f || o.x < 1f || o.y < 1f || o.x > COLS - 1f || o.y > ROWS - 1f) { oi.remove(); continue }
            if (hypot(o.x - hx, o.y - hy) < 0.45f) { hurt(hurtBy(o.dmg), o.x, o.y); oi.remove() } }
        // strikes you can see coming
        val mi = marks.iterator()
        while (mi.hasNext()) { val mk = mi.next(); val was = mk.t; mk.t += s
            if (was < mk.delay && mk.t >= mk.delay) {
                if (hypot(hx - mk.x, hy - mk.y) < mk.r) hurt(hurtBy(mk.dmg), mk.x, mk.y)
                repeat(10) { bits.add(Bit(mk.x, mk.y, (rnd.nextFloat() - 0.5f) * 7f, -rnd.nextFloat() * 6f, mk.col)) }
                synth.play(Sounds.kick, 0.4f)
            }
            if (mk.t > mk.delay + 0.35f) mi.remove() }
        // the chest
        if (chestState == 1 && hypot(hx - (chestX + 0.5f), hy - (chestY + 0.5f)) < 1.05f && (abs(mx) > 0f || swing >= 0f)) {
            chestState = 2
            when (chestKind) {
                1 -> {
                    // the altar's treasure: a spray of glimmers, and a piece of gear
                    for (k in 0 until 10) { val a = k * 2 * PI.toFloat() / 10; drops.add(Drop(1, (chestX + 0.5f + cos(a) * 1.1f).coerceIn(1.3f, COLS - 1.3f), (chestY + 0.5f + sin(a) * 1.1f).coerceIn(1.3f, ROWS - 1.3f))) }
                    Relics.offer(rnd, Gear.owned(), relics, 1).firstOrNull()?.let { give(it) } ?: say("Treasure! Glimmers everywhere.")
                }
                2 -> Relics.offer(rnd, Gear.owned(), relics, 1).firstOrNull()?.let { give(it) } ?: run { glim += 15; Purse.add(context, 15); say("Fifteen glimmers. You've got everything else already.") }
                else -> { keys++; say("Found a key. The locked door is waiting."); synth.play(Wind.treasure, 0.6f); onKey?.invoke() }
            }
        }
        // drops
        val di = drops.iterator()
        while (di.hasNext()) {
            val dr = di.next(); dr.t += s
            if (has("magnet")) { val ddx = hx - dr.x; val ddy = hy - dr.y; val m = hypot(ddx, ddy); if (m < 3f && m > 0.05f) { dr.x += ddx / m * 6f * s; dr.y += ddy / m * 6f * s } }
            if (hypot(dr.x - hx, dr.y - hy) < 0.6f) {
                when (dr.kind) {
                    0 -> { hp = minOf(maxHp, hp + 1); synth.play(Sounds.bell(Sounds.midi(88), 0.4f), 0.4f) }
                    else -> { glim += 1; Purse.add(context, 1); synth.play(Sounds.bell(Sounds.midi(96), 0.25f), 0.3f) }
                }
                di.remove()
            } else if (dr.t > 10f) di.remove()
        }
        // the locked door: walk into it with a key
        val (dc, dr2) = doorAt(exit)
        if (exitState == 1 && keys > 0 && hypot(hx - (dc + 0.5f), hy - (dr2 + 0.5f)) < 1.4f) { keys--; openExit("The key turns. The door opens.") }
        // through the exit
        if (exitState == 2 && hypot(hx - (dc + 0.5f), hy - (dr2 + 0.5f)) < 0.55f) {
            when (kind) {
                3, 9 -> { val done = chapter; chapter++; plan(); toField(done); return }
                else -> step++
            }
            entry = (exit + 2) % 4; fade = 0.35f
            makeRoom()
        }
    }

    /** A guardian is beaten: the old ones leave gear behind; the chapter's own tells the story, then you choose gear; the wolf ends it. */
    private fun bossDown(f: Foe) {
        when (f.kind) {
            in 10..12 -> { chestX = 5; chestY = 4; if (hypot(hx - 5.5f, hy - 4.5f) < 1.2f) chestX = 3; chestState = 1; chestKind = 2; openExit("The guardian falls. It left something behind.") }
            in 20..22 -> {
                marks.clear(); orbs.clear()
                for (o in foes) o.hp = 0
                tell(Story.bossDown(chapter)) { choose { openExit("The way down opens.") } }
            }
            23 -> {
                marks.clear(); orbs.clear(); for (o in foes) o.hp = 0
                RunSave.clear(context)
                val wins = Story.addWin(context)
                Purse.add(context, 100); glim += 100
                onWin?.invoke(wins, has("goose"))
                tell(Story.ending(wins)) { phase = 7; phaseT = 0f; syncMusic() }
            }
        }
    }

    private fun openStall() {
        nearMoss = true
        if (stall.isEmpty()) { stall = Relics.offer(rnd, Gear.owned(), relics, 3); sold.clear(); potionSold = false }
        phase = 6; phaseT = 0f; stickId = -1; stickX = 0f; stickY = 0f
    }

    private fun price(key: String) = if (key == "heart") 60 else 45

    private fun gooseStep(s: Float) {
        gPeck -= s; gHonk -= s
        val target = foes.filter { it.hp > 0 && !it.big }.minByOrNull { hypot(it.x - gx, it.y - gy) }?.takeIf { hypot(it.x - hx, it.y - hy) < 3.5f }
        val (tx, ty) = if (target != null) target.x to target.y else (hx - fx * 0.9f) to (hy - fy * 0.9f + 0.2f)
        val dx = tx - gx; val dy = ty - gy; val m = hypot(dx, dy)
        if (m > (if (target != null) 0.5f else 0.3f)) { val sp = if (target != null) 3.6f else minOf(5f, 2f + m * 2f); gx += dx / m * sp * s; gy += dy / m * sp * s; if (abs(dx) > 0.05f) gFlip = if (dx > 0) 1f else -1f }
        else if (target != null && gPeck <= 0f) { gPeck = 1.6f; strike(target, 1, gx, gy, quiet = true); synth.play(Wind.honk, 0.25f) }
        // in the last fight the goose honks at the wolf: a flash of courage, and it falters
        if (kind == 10 && wolfPhase >= 3 && gHonk <= 0f) {
            gHonk = 6f; flash = 1f; synth.play(Wind.honk, 0.8f)
            for (f in foes) if (f.kind == 23 && f.state in 0..1) { f.state = 3; f.st = 1.4f; say("HONK. The wolf flinches.") }
        }
    }

    private fun foeStep(f: Foe, s: Float) {
        f.t += s
        if (f.flash > 0f) f.flash -= s
        if (f.slow > 0f) f.slow -= s
        val sm = if (f.slow > 0f) 0.5f else 1f
        fun move(vx: Float, vy: Float, rad: Float, flier: Boolean = false): Boolean {
            var hit = false
            if (!blocked(f.x + vx * sm * s, f.y, rad, flier)) f.x += vx * sm * s else hit = true
            if (!blocked(f.x, f.y + vy * sm * s, rad, flier)) f.y += vy * sm * s else hit = true
            return hit
        }
        val dx = hx - f.x; val dy = hy - f.y; val dist = maxOf(0.01f, hypot(dx, dy))
        if (f.state == 9) { f.st -= s; move(f.vx, f.vy, 0.3f, f.kind == 1 || f.kind == 3 || f.kind == 6); f.vx *= 0.9f; f.vy *= 0.9f; if (f.st <= 0f) f.state = 0; return }
        when (f.kind) {
            0, 10 -> {
                val big = f.kind == 10
                f.st -= s
                if (f.state == 0 && f.st <= 0f) { f.state = 1; f.st = 0.4f; val sp = if (big) 2.6f else 2.3f; f.vx = dx / dist * sp; f.vy = dy / dist * sp }
                else if (f.state == 1) { move(f.vx, f.vy, if (big) 0.8f else 0.3f); if (f.st <= 0f) { f.state = 0; f.st = (if (big) 0.7f else 0.9f) + rnd.nextFloat() * 0.5f } }
                if (dist < (if (big) 1.1f else 0.55f)) hurt(hurtBy(if (big) 2 else 1), f.x, f.y)
            }
            1 -> {
                f.st -= s
                if (f.state == 0) { move(sin(f.t * 3f + f.x) * 1.8f, cos(f.t * 2.3f + f.y) * 1.8f, 0.25f, true); if (f.st <= 0f) { f.state = 1; f.st = 0.55f; f.vx = dx / dist * 4.6f; f.vy = dy / dist * 4.6f } }
                else { move(f.vx, f.vy, 0.25f, true); if (f.st <= 0f) { f.state = 0; f.st = 2f + rnd.nextFloat() } }
                if (dist < 0.5f) hurt(hurtBy(1), f.x, f.y)
            }
            2 -> {
                f.st -= s
                when (f.state) {
                    0 -> { move(dx / dist * 1.4f, dy / dist * 1.4f, 0.3f); if (dist < 2.1f && f.st <= 0f) { f.state = 1; f.st = 0.45f } }
                    1 -> if (f.st <= 0f) { f.state = 2; f.st = 0.3f; f.vx = dx / dist * 5f; f.vy = dy / dist * 5f }
                    else -> { move(f.vx, f.vy, 0.3f); if (f.st <= 0f) { f.state = 0; f.st = 0.8f } }
                }
                if (dist < 0.55f) hurt(hurtBy(2), f.x, f.y)
            }
            3 -> {
                // the shade: drifts straight at you over everything; a lantern slows it down
                val sp = if (has("lantern") && dist < 3.5f) 0.55f else 1.2f
                move(dx / dist * sp, dy / dist * sp, 0.3f, true)
                if (dist < 0.5f) hurt(hurtBy(1), f.x, f.y)
            }
            4 -> {
                // the snow puff: bounces around the room at a steady clip
                val m = hypot(f.vx, f.vy)
                if (m < 0.05f) { val a = rnd.nextFloat() * 2 * PI.toFloat(); f.vx = cos(a) * 3.2f; f.vy = sin(a) * 3.2f } else if (m < 3f) { f.vx *= 3.2f / m; f.vy *= 3.2f / m }
                if (blocked(f.x + f.vx * sm * s, f.y, 0.28f)) f.vx = -f.vx else f.x += f.vx * sm * s
                if (blocked(f.x, f.y + f.vy * sm * s, 0.28f)) f.vy = -f.vy else f.y += f.vy * sm * s
                if (dist < 0.5f) hurt(hurtBy(1), f.x, f.y)
            }
            5 -> {
                // the cave crab: scuttles along rows and columns, pausing to snap
                f.st -= s
                if (f.state == 0) { if (abs(dx) > abs(dy)) move(if (dx > 0) 2.1f else -2.1f, 0f, 0.3f) else move(0f, if (dy > 0) 2.1f else -2.1f, 0.3f); if (f.st <= 0f) { f.state = 1; f.st = 0.5f } }
                else if (f.st <= 0f) { f.state = 0; f.st = 1.1f + rnd.nextFloat() * 0.5f }
                if (dist < 0.55f) hurt(hurtBy(1), f.x, f.y)
            }
            6 -> {
                // the ember imp: keeps its distance and throws fire
                f.st -= s
                val want = if (dist < 2.6f) -1.8f else if (dist > 4.2f) 1.6f else 0f
                move(dx / dist * want + cos(f.t * 1.7f) * 1.2f, dy / dist * want + sin(f.t * 1.3f) * 1.2f, 0.25f, true)
                if (f.state == 0 && f.st <= 0f) { f.state = 1; f.st = 0.5f }
                else if (f.state == 1 && f.st <= 0f) { f.state = 0; f.st = 2.2f + rnd.nextFloat(); orbs.add(Orb(f.x, f.y, dx / dist * 4f, dy / dist * 4f, argb(0xFFFF8A3A), 1)); synth.play(Sounds.pop, 0.3f) }
                if (dist < 0.5f) hurt(hurtBy(1), f.x, f.y)
            }
            7 -> {
                // the thornling: stays put, spits seeds four ways at a time
                f.st -= s
                if (f.state == 0 && f.st <= 0f) { f.state = 1; f.st = 0.45f }
                else if (f.state == 1 && f.st <= 0f) {
                    f.state = 0; f.st = 2.6f; f.n++
                    for (k in 0 until 4) { val a = k * PI.toFloat() / 2 + (if (f.n % 2 == 0) PI.toFloat() / 4 else 0f); orbs.add(Orb(f.x, f.y, cos(a) * 3f, sin(a) * 3f, argb(0xFF9AD85A), 1)) }
                    synth.play(Sounds.pop, 0.3f)
                }
                if (dist < 0.55f) hurt(hurtBy(1), f.x, f.y)
            }
            11 -> {
                // the armoured beetle: aims, charges, crashes into walls and flips over
                f.st -= s
                when (f.state) {
                    0 -> { move(dx / dist * 1f, dy / dist * 1f, 0.8f); if (f.st <= 0f) { f.state = 1; f.st = 0.7f } }
                    1 -> if (f.st <= 0f) { f.state = 2; f.vx = dx / dist * 6.5f; f.vy = dy / dist * 6.5f }
                    2 -> if (move(f.vx, f.vy, 0.8f)) { f.state = 3; f.st = 2.2f; synth.play(Sounds.kick, 0.8f); synth.play(Sounds.crash, 0.3f) }
                    else -> if (f.st <= 0f) { f.state = 0; f.st = 1.2f }
                }
                if (dist < 1.05f && f.state != 3) hurt(hurtBy(2), f.x, f.y)
            }
            12 -> {
                // the stone totem: blinks its eye open; while it's shut, it throws orbs
                f.st -= s
                if (f.state == 0 && f.st <= 0f) { f.state = 1; f.st = 1.6f }
                else if (f.state == 1 && f.st <= 0f) {
                    f.state = 0; f.st = 2.6f
                    val n = if (chapter >= 1) 8 else 4
                    for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n + (if (n == 4) PI.toFloat() / 4 else 0f); orbs.add(Orb(f.x, f.y, cos(a) * 2.6f, sin(a) * 2.6f)) }
                    synth.play(Sounds.pop, 0.5f)
                }
                if (dist < 1.1f) hurt(hurtBy(1), f.x, f.y)
            }
            20 -> warden(f, s, dx, dy, dist, ::move)
            21 -> smith(f, s, dx, dy, dist, ::move)
            22 -> thornmother(f, s)
            23 -> wolf(f, s, dx, dy, dist)
            25 -> {}
        }
    }

    /** The Drowned Warden: stalks, raises its claws, slams (a ring of bubbles); every third time it sinks and comes up under you. */
    private fun warden(f: Foe, s: Float, dx: Float, dy: Float, dist: Float, move: (Float, Float, Float, Boolean) -> Boolean) {
        f.st -= s
        val angry = f.hp <= f.maxHp / 2
        when (f.state) {
            0 -> { move(dx / dist * (if (angry) 1.4f else 1f), dy / dist * (if (angry) 1.4f else 1f), 0.8f, false); if (f.st <= 0f) { f.n++; if (f.n % 3 == 0) { f.state = 3; f.st = 1f; synth.play(Wind.crunch, 0.4f) } else { f.state = 1; f.st = 0.7f } } }
            1 -> if (f.st <= 0f) {
                f.state = 2; f.st = 0.35f
                if (dist < 1.9f) hurt(hurtBy(2), f.x, f.y)
                val n = if (angry) 12 else 8
                for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n; orbs.add(Orb(f.x, f.y, cos(a) * 3f, sin(a) * 3f, argb(0xFF8FD8FF), 1)) }
                synth.play(Sounds.kick, 0.9f); synth.play(Sounds.crash, 0.4f)
            }
            2 -> if (f.st <= 0f) { f.state = 0; f.st = if (angry) 1.4f else 2f }
            3 -> if (f.st <= 0f) { f.state = 4; f.st = 1.1f; f.tx = hx.coerceIn(1.8f, COLS - 1.8f); f.ty = hy.coerceIn(1.8f, ROWS - 1.8f); marks.add(Mark(f.tx, f.ty, 1.1f, 1.1f, 2, argb(0xFF8FD8FF))) }
            4 -> if (f.st <= 0f) { f.x = f.tx; f.y = f.ty; f.state = 2; f.st = 0.6f; synth.play(Wind.crunch, 0.6f) }
        }
        if (f.state != 3 && f.state != 4 && dist < 1f) hurt(hurtBy(2), f.x, f.y)
    }

    /** The Cinder Smith: walks at you, lifts his hammer, slams it (fire both ways), and it sticks: that's when he can be hurt. */
    private fun smith(f: Foe, s: Float, dx: Float, dy: Float, dist: Float, move: (Float, Float, Float, Boolean) -> Boolean) {
        f.st -= s
        val angry = f.hp <= f.maxHp / 2
        if (angry && f.n == 0) { f.n = 1; repeat(2) { k -> spawn.add(Foe(6, 2.5f + k * 6f, 2.5f).apply { hp = 2; maxHp = 2; st = 1f + k }) }; say("The Smith calls his imps.") }
        when (f.state) {
            0 -> { move(dx / dist * 1.1f, dy / dist * 1.1f, 0.8f, false); if (f.st <= 0f) { f.state = 1; f.st = if (angry) 0.6f else 0.8f } }
            1 -> if (f.st <= 0f) {
                f.state = 3; f.st = 1.8f
                if (dist < 1.5f) hurt(hurtBy(2), f.x, f.y)
                val n = if (angry) 10 else 6
                for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n + 0.3f; orbs.add(Orb(f.x, f.y, cos(a) * 3.2f, sin(a) * 3.2f, argb(0xFFFF8A3A), 1)) }
                marks.add(Mark(hx, hy, 0.75f, 1f, 2, argb(0xFFFF8A3A)))
                synth.play(Sounds.kick, 1f); synth.play(Sounds.crash, 0.5f); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
            3 -> if (f.st <= 0f) { f.state = 0; f.st = 1.6f }
        }
        if (f.state != 3 && dist < 1f) hurt(hurtBy(2), f.x, f.y)
    }

    /** The Thornmother: closed while her buds live; roots burst up under you; she opens when the buds are cut, and shuts after a few hits. */
    private fun thornmother(f: Foe, s: Float) {
        f.st -= s
        val budsLeft = foes.count { it.kind == 25 && it.hp > 0 } + spawn.count { it.kind == 25 }
        when (f.state) {
            0 -> if (budsLeft == 0) { f.state = 1; f.st = 4f; f.mark = f.hp; say("She opens. Strike the heart of her!"); synth.play(Wind.solved, 0.5f) }
            1 -> if (f.st <= 0f || f.hp <= f.mark - 4) { f.state = 0; f.n++; buds(f); say("She closes, and new buds sprout."); synth.play(Wind.crunch, 0.6f) }
        }
        f.vx -= s
        if (f.vx <= 0f) { f.vx = if (f.n >= 1) 1.8f else 2.4f; marks.add(Mark(hx, hy, 0.75f, 0.9f, 1, argb(0xFF7FD65A))) }
        f.vy -= s
        if (f.vy <= 0f) { f.vy = 3.6f; for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + f.t; orbs.add(Orb(f.x, f.y, cos(a) * 2.6f, sin(a) * 2.6f, argb(0xFF9AD85A), 1)) } }
    }

    /** Gloamfang: prowls the edge of the dark, eyes flare, lunges, and crashes into the wall. Only then can it be hurt. */
    private fun wolf(f: Foe, s: Float, dx: Float, dy: Float, dist: Float) {
        f.st -= s
        val next = when { f.hp <= 7 -> 3; f.hp <= 14 -> 2; else -> 1 }
        if (next > wolfPhase) {
            wolfPhase = next
            if (next == 2) { repeat(3) { k -> spawn.add(Foe(3, 2f + k * 3.5f, 6.5f).apply { hp = 2; maxHp = 2 }) }; say("It howls. Shadows peel off the walls.") }
            if (next == 3) { f.state = 0; f.st = 2f; tell(Story.wolfRage()) { gooseOn = true; gx = hx - 1f; gy = hy + 0.5f; gHonk = 3f; flash = 1f } }
            synth.play(low(33), 0.9f)
        }
        val ph = wolfPhase
        when (f.state) {
            0 -> {
                f.vx += s * (0.9f + ph * 0.35f)
                val tx = 5.5f + cos(f.vx) * 3.7f; val ty = 4.5f + sin(f.vx) * 2.6f
                f.x += (tx - f.x) * minOf(1f, s * 4f); f.y += (ty - f.y) * minOf(1f, s * 4f)
                if (f.st <= 0f) { f.state = 1; f.st = intArrayOf(0, 75, 60, 50)[ph] / 100f; f.n = ph - 1; synth.play(low(31), 0.7f) }
            }
            1 -> if (f.st <= 0f) { f.state = 2; f.tx = dx / dist * 9.5f; f.ty = dy / dist * 9.5f }
            2 -> {
                var hit = false
                if (!blocked(f.x + f.tx * s, f.y, 0.7f, true)) f.x += f.tx * s else hit = true
                if (!blocked(f.x, f.y + f.ty * s, 0.7f, true)) f.y += f.ty * s else hit = true
                if (hit) {
                    synth.play(Sounds.kick, 1f); synth.play(Sounds.crash, 0.4f); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    if (f.n > 0) { f.n--; f.state = 1; f.st = 0.35f } else { f.state = 3; f.st = intArrayOf(0, 18, 15, 13)[ph] / 10f }
                }
            }
            3 -> if (f.st <= 0f) { f.state = 0; f.st = intArrayOf(0, 26, 22, 18)[ph] / 10f; f.vx = atan2(f.y - 4.5f, f.x - 5.5f) }
        }
        // it only hurts when it lunges: prowling, it's just eyes in the dark
        if (f.state == 2 && dist < 1.05f) hurt(hurtBy(2), f.x, f.y)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val dd = resources.displayMetrics.density
        if (w > h) {
            // sideways: the room fills the height, with the stick and the buttons either side of it
            val hud = 46 * dd
            ts = minOf((h - hud - 6 * dd) / ROWS.toFloat(), w * 0.6f / COLS)
            ox = (w - ts * COLS) / 2; oy = hud
            stickR = minOf(60 * dd, h * 0.19f)
            stickC[0] = 30 * dd + stickR; stickC[1] = h - 26 * dd - stickR
        } else {
            val hud = 52 * dd; val ctrl = 178 * dd
            ts = minOf(w / COLS.toFloat(), (h - hud - ctrl) / ROWS.toFloat())
            ox = (w - ts * COLS) / 2; oy = hud
            val band = h - oy - ROWS * ts
            stickR = minOf(56 * dd, band * 0.34f)
            stickC[0] = 24 * dd + stickR; stickC[1] = oy + ROWS * ts + band / 2
        }
        stickHome[0] = stickC[0]; stickHome[1] = stickC[1]
        // four buttons in a diamond, bottom right: the sword is the big one
        val br = stickR * 0.6f
        val cx = w - 26 * dd - br * 2.7f; val cy = stickC[1]
        fun put(b: Int, x: Float, y: Float, r: Float) { btnC[b][0] = x; btnC[b][1] = y; btnC[b][2] = r }
        put(0, cx + br * 1.55f, cy + br * 0.1f, br * 1.15f)
        put(1, cx - br * 0.05f, cy + br * 1.4f, br * 0.88f)
        put(2, cx + br * 0.05f, cy - br * 1.4f, br * 0.8f)
        put(3, cx - br * 1.5f, cy - br * 0.05f, br * 0.88f)
        swordC[0] = btnC[0][0]; swordC[1] = btnC[0][1]; swordR = btnC[0][2]
        pauseC[0] = w / 2f; pauseC[1] = 20 * dd
        bg = null
    }
    private val pauseC = FloatArray(2)

    /** The room's stone, in the chapter's colours: floor tiles, walls with brick courses, water, lava, thorns, a plate. Drawn once per room. */
    private fun roomBitmap(): Bitmap {
        val w = width; val h = height
        val bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm); val q = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = java.util.Random(seed)
        val tint = when (kind) {
            4 -> mixc(Story.STONE[chapter.coerceIn(0, 3)], INK, 0.5f)
            5 -> argb(0xFF4A5E6E)
            6 -> argb(0xFF3E3A52)
            9 -> argb(0xFF4A3E30)
            else -> Story.STONE[chapter.coerceIn(0, 3)]
        }
        for (cc in 0 until COLS) for (rr in 0 until ROWS) {
            val x = ox + cc * ts; val y = oy + rr * ts
            val t = tile[idx(cc, rr)]
            if (solid[idx(cc, rr)] && (cc == 0 || rr == 0 || cc == COLS - 1 || rr == ROWS - 1)) {
                q.color = mixc(tint, INK, 0.55f); c.drawRect(x, y, x + ts, y + ts, q)
                q.color = mixc(tint, INK, 0.35f)
                for (k in 0..2) { val by = y + k * ts / 3; val off = if (k % 2 == 0) 0f else ts / 2; c.drawRect(x + off + 1f, by + 1f, x + off + ts / 2 - 1f, by + ts / 3 - 1f, q); c.drawRect(x + off - ts / 2 + 1f, by + 1f, x + off - 1f, by + ts / 3 - 1f, q) }
                if (chapter == 2 && r.nextFloat() < 0.3f) { q.color = al(0xFF4E8A42, 0.7f); c.drawCircle(x + ts * r.nextFloat(), y + ts, ts * (0.15f + r.nextFloat() * 0.15f), q) }
            } else if (t == 1) {
                q.color = argb(0xFF14324A); c.drawRect(x, y, x + ts, y + ts, q)
                q.color = argb(0xFF1E4A66); c.drawRect(x + ts * 0.08f, y + ts * 0.08f, x + ts * 0.92f, y + ts * 0.92f, q)
            } else if (t == 2) {
                q.color = argb(0xFF8A2A10); c.drawRect(x, y, x + ts, y + ts, q)
                q.color = argb(0xFFE8642A); c.drawRect(x + ts * 0.06f, y + ts * 0.06f, x + ts * 0.94f, y + ts * 0.94f, q)
                q.color = argb(0xFFFFB04A); repeat(3) { c.drawCircle(x + ts * (0.2f + r.nextFloat() * 0.6f), y + ts * (0.2f + r.nextFloat() * 0.6f), ts * 0.08f, q) }
            } else if (kind == 5) {
                // slick: wet, pale, with streaks of shine
                q.color = mixc(argb(0xFFB8D8E8), argb(0xFFE4F2F8), r.nextFloat() * 0.6f); c.drawRect(x + 0.5f, y + 0.5f, x + ts - 0.5f, y + ts - 0.5f, q)
                q.style = Paint.Style.STROKE; q.strokeWidth = maxOf(1f, ts * 0.04f); q.color = al(WHITE, 0.7f)
                if (r.nextFloat() < 0.4f) { val sx = x + ts * r.nextFloat() * 0.5f; val sy = y + ts * (0.3f + r.nextFloat() * 0.5f); c.drawLine(sx, sy, sx + ts * 0.35f, sy - ts * 0.2f, q) }
                q.style = Paint.Style.FILL
            } else {
                q.color = mixc(tint, argb(0xFF5A6A62), r.nextFloat() * 0.25f); c.drawRect(x + 0.8f, y + 0.8f, x + ts - 0.8f, y + ts - 0.8f, q)
                q.color = al(WHITE, 0.04f); c.drawRect(x + 0.8f, y + 0.8f, x + ts - 0.8f, y + ts * 0.15f, q)
                val moss = when (chapter) { 0 -> argb(0xFF4A8A8A); 1 -> argb(0xFF8A4A2A); 2 -> argb(0xFF6AA05A); else -> argb(0xFF5A4A7A) }
                if (r.nextFloat() < 0.14f && kind != 4) { q.color = al(moss, 0.4f); c.drawCircle(x + ts * r.nextFloat(), y + ts * r.nextFloat(), ts * 0.12f, q) }
                if (t == 3) {
                    // thorns underfoot
                    q.color = argb(0xFF2E3A22); c.drawRect(x + 1f, y + 1f, x + ts - 1f, y + ts - 1f, q)
                    q.color = argb(0xFF8AA05A)
                    for (k in 0 until 6) { val px = x + ts * (0.15f + (k % 3) * 0.35f); val py = y + ts * (0.3f + (k / 3) * 0.4f); val pth = Path(); pth.moveTo(px - ts * 0.08f, py + ts * 0.1f); pth.lineTo(px, py - ts * 0.15f); pth.lineTo(px + ts * 0.08f, py + ts * 0.1f); pth.close(); c.drawPath(pth, q) }
                }
            }
        }
        // the shore around water, and the glow around lava
        for (cc in 0 until COLS) for (rr in 0 until ROWS) {
            val t = tile[idx(cc, rr)]; if (t != 1 && t != 2) continue
            val x = ox + cc * ts; val y = oy + rr * ts
            q.style = Paint.Style.STROKE; q.strokeWidth = maxOf(1f, ts * 0.06f); q.color = if (t == 1) argb(0xFF7FB8C8) else argb(0xFF3A1A0A)
            for ((dc, dr) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val nc = cc + dc; val nr = rr + dr
                if (nc in 0 until COLS && nr in 0 until ROWS && tile[idx(nc, nr)] != t && !solid[idx(nc, nr)]) when {
                    dc == 1 -> c.drawLine(x + ts, y, x + ts, y + ts, q); dc == -1 -> c.drawLine(x, y, x, y + ts, q)
                    dr == 1 -> c.drawLine(x, y + ts, x + ts, y + ts, q); else -> c.drawLine(x, y, x + ts, y, q)
                }
            }
            q.style = Paint.Style.FILL
        }
        // inner wall shadow
        q.color = WHITE
        q.shader = LinearGradient(0f, oy + ts, 0f, oy + ts * 1.6f, al(0xFF000000, 0.45f), al(0xFF000000, 0f), Shader.TileMode.CLAMP)
        c.drawRect(ox + ts, oy + ts, ox + (COLS - 1) * ts, oy + ts * 1.6f, q); q.shader = null
        if (plateX >= 0) {
            val x = ox + plateX * ts; val y = oy + plateY * ts
            q.color = mixc(tint, INK, 0.4f); c.drawRect(x + ts * 0.1f, y + ts * 0.1f, x + ts * 0.9f, y + ts * 0.9f, q)
            q.style = Paint.Style.STROKE; q.strokeWidth = 1.5f * d; q.color = al(GOLD, 0.6f); c.drawRect(x + ts * 0.16f, y + ts * 0.16f, x + ts * 0.84f, y + ts * 0.84f, q); q.style = Paint.Style.FILL
        }
        if (kind == 9) {
            // a rug by Mossback's stall
            val x = ox + 2.2f * ts; val y = oy + 4.1f * ts
            q.color = argb(0xFF8A2E2A); c.drawRoundRect(x, y, x + 2.6f * ts, y + 0.8f * ts, ts * 0.1f, ts * 0.1f, q)
            q.style = Paint.Style.STROKE; q.strokeWidth = maxOf(1f, ts * 0.05f); q.color = GOLD; c.drawRoundRect(x + ts * 0.1f, y + ts * 0.1f, x + 2.5f * ts, y + 0.7f * ts, ts * 0.08f, ts * 0.08f, q); q.style = Paint.Style.FILL
        }
        return bm
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w < 60f || h < 60f) return
        taps.clear()
        p.color = argb(0xFF070B0A); canvas.drawRect(0f, 0f, w, h, p)
        if (phase == 0) { drawTitle(canvas, w, h); return }
        if (inField) drawField(canvas, w, h) else if (view3d) draw3d(canvas, w) else draw2d(canvas)
        if (!inField) drawBossBar(canvas, w) else dungeon?.let { if (it.bossOn && !it.bossDead && phase == 1) bossBar(canvas, w, Story.BOSSES[it.chapter], it.bossHp / it.bossMax.toFloat(), HEART) }
        if (!inField && roomT < 2.4f && phase == 1) {
            val a = minOf(1f, (2.4f - roomT) * 2f)
            tp.typeface = Rune.title; tp.textSize = 18 * d; tp.textAlign = Paint.Align.CENTER; tp.color = al(TEXT, a)
            canvas.drawText(roomName, w / 2, oy + ts * 1.9f, tp)
            tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = al(GOLD, a)
            canvas.drawText(place(), w / 2, oy + ts * 1.9f + 16 * d, tp); tp.textAlign = Paint.Align.LEFT
        }
        if (phase == 1 && msg.isNotEmpty() && phaseT - msgT < msg.length / 40f + 2.6f && roomT > 0.6f) {
            if (inField) { val l = if (wide) w * 0.24f else 10 * d; val t0 = if (wide) 50 * d else h * 0.52f; textBox(canvas, p, tp, msg, ((phaseT - msgT) * 50f).toInt(), l, t0, w - l, t0 + 50 * d, d, phaseT) }
            else textBox(canvas, p, tp, msg, ((phaseT - msgT) * 50f).toInt(), ox + 8 * d, oy + ROWS * ts - 58 * d, ox + COLS * ts - 8 * d, oy + ROWS * ts - 8 * d, d, phaseT)
        }
        if (fade > 0f) { p.color = al(0xFF000000, fade / 0.35f); canvas.drawRect(0f, 0f, w, h, p) }
        hud(canvas, w)
        controls(canvas, w, h)
        when (phase) {
            3 -> drawOver(canvas, w, h)
            4 -> drawStory(canvas, w, h)
            5 -> drawPick(canvas, w, h)
            6 -> drawStall(canvas, w, h)
            7 -> drawWon(canvas, w, h)
        }
        if (paused && phase == 1) drawPause(canvas, w, h)
    }

    /** The classic view: the room flat from above, as it was first drawn. */
    private fun draw2d(canvas: Canvas) {
        val b = bg ?: roomBitmap().also { bg = it }
        canvas.drawBitmap(b, 0f, 0f, null)
        // water ripples and lava bubbles, moving
        for (cc in 0 until COLS) for (rr in 0 until ROWS) {
            val t = tile[idx(cc, rr)]; if (t != 1 && t != 2) continue
            val x = ox + cc * ts; val y = oy + rr * ts
            if (t == 1) { p.style = Paint.Style.STROKE; p.strokeWidth = maxOf(1f, ts * 0.04f); p.color = al(0xFF8FD0E8, 0.35f)
                val k = (phaseT * 0.6f + cc * 0.37f + rr * 0.21f) % 1f; canvas.drawLine(x + ts * (0.1f + k * 0.5f), y + ts * 0.35f, x + ts * (0.4f + k * 0.5f), y + ts * 0.35f, p)
                val k2 = (phaseT * 0.45f + cc * 0.53f) % 1f; canvas.drawLine(x + ts * (0.05f + k2 * 0.5f), y + ts * 0.7f, x + ts * (0.3f + k2 * 0.5f), y + ts * 0.7f, p); p.style = Paint.Style.FILL }
            else { val k = (phaseT * 0.8f + cc * 0.31f + rr * 0.47f) % 1f; p.color = al(0xFFFFE07A, 1f - k); canvas.drawCircle(x + ts * (0.3f + 0.4f * ((cc * 7 + rr * 3) % 5) / 5f), y + ts * (0.7f - k * 0.4f), ts * 0.07f * (1f - k), p)
                p.color = WHITE; p.shader = RadialGradient(x + ts / 2, y + ts / 2, ts * 1.2f, intArrayOf(al(0xFFFF8A3A, 0.18f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x + ts / 2, y + ts / 2, ts * 1.2f, p); p.shader = null }
        }
        // doors
        for (side in 0..3) {
            val (c, r) = doorAt(side)
            val x = ox + c * ts; val y = oy + r * ts
            val state = if (side == exit && kind != 10) exitState else if (side == entry) 3 else -1
            if (state < 0) continue
            p.color = argb(0xFF050807)
            canvas.drawRoundRect(x + ts * 0.12f, y + ts * 0.12f, x + ts * 0.88f, y + ts * 0.88f, ts * 0.3f, ts * 0.3f, p)
            when (state) {
                0, 3 -> { p.color = argb(0xFF7A848C); for (k in 0..3) { val bxx = x + ts * (0.22f + k * 0.19f); canvas.drawRect(bxx, y + ts * 0.14f, bxx + ts * 0.06f, y + ts * 0.86f, p) } }
                1 -> { path.reset(); path.addRoundRect(x + ts * 0.14f, y + ts * 0.14f, x + ts * 0.86f, y + ts * 0.86f, ts * 0.28f, ts * 0.28f, Path.Direction.CW); inked(canvas, p, path, argb(0xFF6A4A2A), 1.2f * d)
                    p.color = GOLD; canvas.drawCircle(x + ts / 2, y + ts * 0.45f, ts * 0.1f, p); canvas.drawRect(x + ts * 0.46f, y + ts * 0.45f, x + ts * 0.54f, y + ts * 0.66f, p) }
                else -> { p.color = al(GOLD_LT, 0.25f + 0.15f * sin(phaseT * 4f)); canvas.drawRoundRect(x + ts * 0.2f, y + ts * 0.2f, x + ts * 0.8f, y + ts * 0.8f, ts * 0.25f, ts * 0.25f, p) }
            }
        }
        // torches on the walls (out, in the dark)
        if (kind != 4 && kind != 10) for ((c, r) in listOf(2 to 0, 8 to 0, 2 to 8, 8 to 8)) {
            val x = ox + (c + 0.5f) * ts; val y = oy + (r + 0.5f) * ts
            val fl = 0.8f + 0.2f * sin(phaseT * 13f + c) * sin(phaseT * 7f + r)
            val col = if (chapter == 0) argb(0xFF7FD0FF) else argb(0xFFFFB060)
            p.color = WHITE; p.shader = RadialGradient(x, y, ts * 2.2f * fl, intArrayOf(al(col, 0.22f), al(col, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, ts * 2.2f * fl, p); p.shader = null
            p.color = if (chapter == 0) argb(0xFF5FB8FF) else argb(0xFFFF8A3A); canvas.drawOval(x - ts * 0.12f, y - ts * 0.3f * fl, x + ts * 0.12f, y + ts * 0.05f, p)
            p.color = if (chapter == 0) argb(0xFFD8F4FF) else argb(0xFFFFE07A); canvas.drawOval(x - ts * 0.06f, y - ts * 0.18f * fl, x + ts * 0.06f, y + ts * 0.02f, p)
        }
        // the rune altar
        if (kind == 6 && altarSong >= 0) drawAltar(canvas)
        // vents in the forge floor: a grate that glows, then breathes fire
        for (v in vents) drawVent(canvas, v)
        // strikes you can see coming
        for (mk in marks) drawMark(canvas, mk)
        // things in the room
        for (pt in pots) if (pt[2] == 0) drawPot(canvas, ox + (pt[0] + 0.5f) * ts, oy + (pt[1] + 0.5f) * ts)
        for (bu in bushes) if (bu[2] == 0) drawBush(canvas, ox + (bu[0] + 0.5f) * ts, oy + (bu[1] + 0.5f) * ts, bu[0] * 7 + bu[1])
        if (plateX >= 0 && exitState == 2) { p.color = al(GOLD, 0.4f + 0.2f * sin(phaseT * 5f)); canvas.drawRect(ox + plateX * ts + ts * 0.16f, oy + plateY * ts + ts * 0.16f, ox + plateX * ts + ts * 0.84f, oy + plateY * ts + ts * 0.84f, p) }
        if (bTx >= 0) drawBlock(canvas, ox + bx * ts, oy + by * ts)
        for ((k, c) in crystals.withIndex()) drawCrystal(canvas, ox + (c[0] + 0.5f) * ts, oy + (c[1] + 0.5f) * ts, c[2] > 0f, c[3], k)
        if (kind == 9) drawRest(canvas)
        if (chestState > 0) drawChest(canvas, ox + (chestX + 0.5f) * ts, oy + (chestY + 0.5f) * ts, chestState == 2, chestKind)
        for (dr in drops) {
            val x = ox + dr.x * ts; val y = oy + dr.y * ts - abs(sin(dr.t * 4f)) * ts * 0.12f
            if (dr.t > 7f && ((dr.t * 8f).toInt() % 2 == 0)) continue
            if (dr.kind == 0) heart(canvas, p, path, x, y, ts * 0.2f, 0.5f, d) else gem(canvas, p, path, x, y, ts * 0.18f, argb(0xFF5FD38A))
        }
        for (f in foes) drawFoe(canvas, f)
        for (o in orbs) { val x = ox + o.x * ts; val y = oy + o.y * ts
            p.color = WHITE; p.shader = RadialGradient(x, y, ts * 0.4f, intArrayOf(argb(0xFFFFFFFF), o.col, al(o.col, 0f)), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP); canvas.drawCircle(x, y, ts * 0.4f, p); p.shader = null }
        for (fl in flames) drawFlame(canvas, ox + fl[0] * ts, oy + fl[1] * ts, fl[2])
        if (gooseOn && phase != 3) drawGoose(canvas, p, path, ox + gx * ts, oy + gy * ts + ts * 0.3f, ts / 30f, phaseT, gFlip)
        drawHero(canvas)
        boom?.let { bb -> canvas.save(); canvas.rotate(phaseT * 900f, ox + bb[0] * ts, oy + bb[1] * ts); drawRelic(canvas, p, path, "boomerang", ox + bb[0] * ts, oy + bb[1] * ts, ts * 0.32f, 0f); canvas.restore() }
        for (bt in bits) { p.color = al(bt.c, 1f - bt.age / 0.7f); canvas.drawRect(ox + bt.x * ts - 2 * d, oy + bt.y * ts - 2 * d, ox + bt.x * ts + 2 * d, oy + bt.y * ts + 2 * d, p) }
        // a pool of light around the hero; the rest of the room in shadow (nearly black in the dark rooms and the lair)
        val hxp = ox + hx * ts; val hyp = oy + hy * ts
        if (kind == 4 || kind == 10) {
            val base = if (kind == 10) (if (has("lantern")) 3.6f else 2.6f) * (when (wolfPhase) { 1 -> 1f; 2 -> 0.85f; else -> 0.7f }) else if (has("lantern")) 3.9f else 2.1f
            val lr = ts * (base + flash * 4f) * (0.97f + 0.03f * sin(phaseT * 9f))
            p.color = WHITE; p.shader = RadialGradient(hxp, hyp, lr, intArrayOf(0, al(0xFF000000, 0.25f), al(0xFF020403, 0.96f)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(ox, oy, ox + COLS * ts, oy + ROWS * ts, p); p.shader = null
            // eyes in the dark
            for (f in foes) if (hypot(f.x - hx, f.y - hy) * ts > lr * 0.8f) {
                val big = f.kind == 23
                val ex = ox + f.x * ts; val ey = oy + f.y * ts - ts * (if (big) 0.35f else 0.08f); val blink = ((phaseT + f.x) % 3.1f) < 0.12f
                if (!blink) {
                    val col = if (f.kind == 3) argb(0xFFB8F0FF) else if (big) argb(0xFFFF8A3A) else argb(0xFFFF6A5A)
                    val er = ts * (if (big) (if (f.state == 1) 0.14f else 0.09f) else 0.045f); val sp = ts * (if (big) 0.28f else 0.1f)
                    if (big) { p.color = WHITE; p.shader = RadialGradient(ex, ey, ts * 0.9f, intArrayOf(al(col, 0.35f), al(col, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(ex, ey, ts * 0.9f, p); p.shader = null }
                    p.color = col; canvas.drawCircle(ex - sp, ey, er, p); canvas.drawCircle(ex + sp, ey, er, p)
                }
            }
        } else {
            p.color = WHITE; p.shader = RadialGradient(hxp, hyp, ts * 5.5f, intArrayOf(0, al(0xFF000000, 0.1f), al(0xFF000000, 0.5f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(ox, oy, ox + COLS * ts, oy + ROWS * ts, p); p.shader = null
        }
        for (f in foes) if (f.kind == 23 && f.state == 3 && (kind == 4 || kind == 10)) {
            val wx = ox + f.x * ts; val wy = oy + f.y * ts
            p.color = WHITE; p.shader = RadialGradient(wx, wy, ts * 1.4f, intArrayOf(al(0xFF6A4AB0, 0.35f), al(0xFF6A4AB0, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(wx, wy, ts * 1.4f, p); p.shader = null
            for (k in 0..2) { val sp = phaseT * 4f + k * 2.1f; sparkle(canvas, p, path, wx + cos(sp) * ts * 0.5f, wy - ts + sin(sp) * ts * 0.15f, 3.5f * d, YELLOW_STAR) }
        }
        if (flash > 0f) { p.color = al(argb(0xFFFFF2C0), flash * 0.25f); canvas.drawRect(ox, oy, ox + COLS * ts, oy + ROWS * ts, p) }
    }


    // =============================================================== the valley above the shrine

    private val fieldHost = object : FieldHost {
        override fun has(relic: String) = this@Shrine.has(relic)
        override fun hurt(n: Int) { hitInRoom = true; damage(hurtBy(n)) }
        override fun heal(n: Int) { hp = minOf(maxHp, hp + n) }
        override fun glimmers(n: Int) { glim += n; Purse.add(context, n) }
        override fun moreHeart() { maxHp = minOf(20, maxHp + 2); hp = minOf(maxHp, hp + 2); onHeart?.invoke() }
        override fun say(text: String) { this@Shrine.say(text) }
        override fun talk() { openStall() }
        override fun enter(k: Int) { enterDungeon(k) }
        override fun sound(id: Int, vol: Float) {
            when (id) {
                0 -> synth.play(Wind.swish, vol)
                1 -> synth.play(Sounds.kick, vol)
                2 -> synth.play(Wind.ouch, vol)
                3 -> synth.play(Sounds.bell(Sounds.midi(96), 0.25f), vol)
                4 -> synth.play(Sounds.bell(Sounds.midi(88), 0.4f), vol)
                5 -> synth.play(Wind.solved, vol)
                6 -> synth.play(Wind.crunch, vol)
                7 -> synth.play(Sounds.pop, vol)
                8 -> synth.play(Sounds.crash, vol)
                9 -> synth.play(Sounds.bell(Sounds.midi(76), 0.12f), vol * 0.5f)
                else -> synth.play(low(40), vol)
            }
        }
        override fun rumble(ms: Int, amp: Float) { this@Shrine.rumble(ms, amp) }
        override fun bossStart() { hitInRoom = false; rumble(200, 0.6f); tell(Story.bossIntro(chapter)) {} }
        override fun bossDown() {
            guardians++; kills++
            onBoss?.invoke(20 + chapter, !hitInRoom)
            glim += 10; Purse.add(context, 10)
            tell(Story.bossDown(chapter)) {
                choose {
                    val done = chapter; chapter++; plan()
                    dungeon = null; toField(done)
                }
            }
        }
    }

    /** Up into the valley: at the camp for a new run, or outside the door of dungeon [from] after its guardian. */
    private fun toField(from: Int) {
        inField = true; step = 6; dungeon = null
        foes.clear(); spawn.clear(); orbs.clear(); marks.clear(); flames.clear(); drops.clear(); boom = null
        val f = fieldMap ?: Field64(rnd.nextLong()).also { fieldMap = it }
        f.chapter = chapter
        if (from in 0..2) f.atDoor(from) else f.atCamp()
        roomT = 0f; fade = 0.5f; inv = 0f; rollT = 0f; guard = false
        if (phase == 1) RunSave.save(context, RunSave.Run(chapter, 6, hp, maxHp, relics.toList(), jarUsed, glim, kills, entry, altarUsed))
        if (from in 0..2) {
            hp = minOf(maxHp, hp + 4)
            tell(Story.rest(from)) { say("Back up in the valley. ${Field64.SITE_NAMES[chapter.coerceAtMost(3)]} is next. Mossback's camp is in the middle.") }
        }
        syncMusic()
    }

    /** Down into dungeon [k] from its door in the valley. */
    private fun enterDungeon(k: Int) {
        if (!inField || k != chapter || phase != 1) return
        step = 0; entry = 2; fade = 0.45f; rollT = 0f; keys = 0; hitInRoom = false
        release()
        synth.play(low(36), 0.4f); rumble(60, 0.4f)
        foes.clear(); spawn.clear(); orbs.clear(); marks.clear(); flames.clear(); drops.clear(); boom = null
        if (k <= 1) {
            // the caverns and the forge are walked in 3D now: the whole dungeon, one place
            dungeon = Dungeon64(k, rnd.nextLong())
            roomT = 0f; inv = 0f
            RunSave.save(context, RunSave.Run(chapter, 0, hp, maxHp, relics.toList(), jarUsed, glim, kills, entry, altarUsed))
            if (!resuming) say(if (k == 0) "${Field64.SITE_NAMES[0]}. Clear a room and its bars lift." else "${Field64.SITE_NAMES[1]}. Mind the lava: run at a gap to jump it.")
        } else { inField = false; makeRoom() }
        syncMusic()
    }

    private fun playField(s: Float) {
        val f = world ?: return
        roomT += s
        f.moveX = stickX; f.moveY = stickY
        if (padRX != 0f || padRY != 0f) { f.lookX -= padRX * 2.6f * s; f.lookY += padRY * 1.4f * s }
        if (f is Field64) f.chapter = chapter
        f.update(s, fieldHost)
    }

    /** How the wanderer looks, for the 3D views. */
    private fun look3() {
        val s = s3
        s.hat = Gear.hat; s.scarf = scarfColor(); s.shield = has("shield"); s.lantern = has("lantern"); s.keen = has("sword")
        s.wide = has("wide"); s.ember = has("ember"); s.bombs = has("bombs")
    }

    private fun drawField(canvas: Canvas, w: Float, h: Float) {
        val f = world ?: return
        val fw = (w / d * (if (wide) 0.46f else 0.6f)).toInt().coerceIn(200, 420)
        val fh = (fw * h / w).toInt().coerceAtLeast(60)
        r3.size(fw, fh)
        k3 = w / fw
        look3()
        f.draw(r3, s3, fieldHost)
        val bm = frame3?.takeIf { it.width == fw && it.height == fh } ?: Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888).also { frame3 = it }
        bm.setPixels(r3.px, 0, fw, 0, 0, fw, fh)
        canvas.drawBitmap(bm, null, RectF(0f, 0f, w, h), blit)
        p.color = WHITE; p.shader = LinearGradient(0f, 0f, 0f, 64 * d, al(0xFF000000, 0.5f), al(0xFF000000, 0f), Shader.TileMode.CLAMP); canvas.drawRect(0f, 0f, w, 64 * d, p); p.shader = null
        // the name of a place as you come into it
        if (f.areaT < 3f && phase == 1) {
            val a = minOf(1f, minOf(f.areaT * 3f, (3f - f.areaT) * 2f))
            tp.typeface = Rune.title; tp.textSize = 20 * d; tp.textAlign = Paint.Align.CENTER; tp.color = al(TEXT, a)
            val y = if (wide) 76 * d else h * 0.18f
            canvas.drawText(f.area, w / 2, y, tp)
            p.color = al(GOLD, a * 0.8f); canvas.drawRect(w / 2 - 40 * d, y + 8 * d, w / 2 + 40 * d, y + 9.2f * d, p)
            tp.textAlign = Paint.Align.LEFT
        }
        // a little marker over whatever the jump button would act on
        val at = f.promptAt()
        if (at != null && phase == 1 && r3.project(at[0], at[1], at[2], pj)) {
            val x = pj[0] * k3; val y = pj[1] * k3 + sin(phaseT * 4f) * 3 * d
            path.reset(); path.moveTo(x - 7 * d, y - 10 * d); path.lineTo(x + 7 * d, y - 10 * d); path.lineTo(x, y); path.close()
            p.color = GOLD; canvas.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = argb(0xFF3A2A08); canvas.drawPath(path, p); p.style = Paint.Style.FILL
        }
    }

    /** The pause menu: carry on, the switches, or leave (the run keeps). */
    private fun drawPause(canvas: Canvas, w: Float, h: Float) {
        p.color = al(0xFF000000, 0.62f); canvas.drawRect(0f, 0f, w, h, p)
        val bw = minOf(w * 0.7f, 280 * d); val l = (w - bw) / 2
        val bh = 40 * d; val gap = 8 * d
        val total = 30 * d + 5 * (bh + gap)
        var y = maxOf(16 * d, (h - total) / 2)
        tp.typeface = Rune.title; tp.textSize = 22 * d; tp.textAlign = Paint.Align.CENTER; tp.color = TEXT
        canvas.drawText("Paused", w / 2, y + 20 * d, tp); tp.textAlign = Paint.Align.LEFT
        y += 34 * d
        button(canvas, l, y, l + bw, y + bh, "Carry on", true) { paused = false }; y += bh + gap
        button(canvas, l, y, l + bw, y + bh, if (musicOn) "Music: on" else "Music: off", false) { musicOn = !musicOn; onSettings?.invoke() }; y += bh + gap
        button(canvas, l, y, l + bw, y + bh, if (rumbleOn) "Rumble: on" else "Rumble: off", false) { rumbleOn = !rumbleOn; onSettings?.invoke(); if (rumbleOn) rumble(60, 0.6f) }; y += bh + gap
        button(canvas, l, y, l + bw, y + bh, if (view3d) "Rooms: 3D" else "Rooms: flat", false) { view3d = !view3d; onSettings?.invoke() }; y += bh + gap
        button(canvas, l, y, l + bw, y + bh, "Leave (your run is kept)", false) { leave() }
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        // a call or the notification shade: stop, don't keep running
        if (!hasWindowFocus && full && phase == 1) { paused = true; release() }
    }

    /** Whether a tap at (x, y) lands on Mossback's stall, in whichever view is showing. */
    private fun stallHit(x: Float, y: Float): Boolean {
        if (!view3d) return hypot(x - (ox + 3.5f * ts), y - (oy + 3.4f * ts)) < ts * 1.4f
        val a = ShrineWorld.stallAt
        return a[2] > 0f && hypot(x - a[0] * k3, y - a[1] * k3) < a[2] * k3 * 1.4f
    }

    /** Copies everything the 3D view needs out of the game, for this frame. */
    private fun fill3d() {
        val s = s3
        System.arraycopy(solid, 0, s.solid, 0, solid.size); System.arraycopy(tile, 0, s.tile, 0, tile.size)
        s.kind = kind; s.chapter = chapter; s.entry = entry; s.exit = exit; s.exitState = exitState; s.seed = seed
        s.t = phaseT; s.roomT = roomT; s.phase = phase; s.stone = Story.STONE[chapter.coerceIn(0, 3)]
        s.hx = hx; s.hy = hy; s.fx = fx; s.fy = fy; s.inv = inv
        s.walking = phase == 1 && abs(stickX) + abs(stickY) > 0.2f
        s.swing = swing; s.swingTime = swingTime(); s.spin = spin
        s.reach = 0.8f + (if (has("wide")) 0.2f else 0f) + (if (has("sword")) 0.15f else 0f)
        s.charging = swordDown >= 0f && phaseT - swordDown > 0.6f
        s.hat = Gear.hat; s.scarf = scarfColor(); s.shield = has("shield"); s.shieldUp = shieldUp; s.shieldFlash = shieldFlash
        s.lantern = has("lantern"); s.keen = has("sword"); s.wide = has("wide"); s.ember = has("ember"); s.bombs = has("bombs")
        s.down = phase == 3
        s.jumpY = 0f; s.roll = if (rollT > 0f) 1f - rollT / 0.32f else 0f; s.guarding = guard && has("shield")
        s.pots = pots; s.bushes = bushes; s.vents = vents; s.crystals = crystals; s.flames = flames
        s.marks.clear(); for (m in marks) s.marks.add(floatArrayOf(m.x, m.y, m.r, m.delay, m.t, m.col.toFloat()))
        s.plateX = plateX; s.plateY = plateY; s.bTx = bTx; s.bx = bx; s.by = by
        s.chestX = chestX; s.chestY = chestY; s.chestState = chestState; s.chestKind = chestKind
        s.altarSong = altarSong; System.arraycopy(altarLit, 0, s.altarLit, 0, 6); s.altarSolved = altarSolved; s.tabletRow = tabletRow
        s.drops.clear(); for (dr in drops) s.drops.add(floatArrayOf(dr.kind.toFloat(), dr.x, dr.y, dr.t))
        s.orbs.clear(); for (o in orbs) s.orbs.add(floatArrayOf(o.x, o.y, o.col.toFloat()))
        s.bits.clear(); for (bt in bits) s.bits.add(floatArrayOf(bt.x, bt.y, bt.vy, bt.age, bt.c.toFloat()))
        s.boom = boom
        s.goose = gooseOn; s.gx = gx; s.gy = gy; s.gFlip = gFlip; s.gPeck = gPeck
        s.foes.clear()
        for (f in foes) s.foe().apply {
            kind = f.kind; x = f.x; y = f.y; t = f.t; state = f.state; st = f.st; vx = f.vx; vy = f.vy
            flash = f.flash; big = f.big; slow = f.slow; hp = f.hp; maxHp = f.maxHp; n = f.n; tx = f.tx; ty = f.ty
        }
        s.wolfPhase = wolfPhase; s.flash = flash; s.talking = phase == 6
    }

    /** The 3D view: draws the room into a small picture, stretches it over the top of the view, then adds the words and marks that sit on it. */
    private fun draw3d(canvas: Canvas, w: Float) {
        val top = oy + ROWS * ts
        val fw = (w / d * 0.86f).toInt().coerceIn(260, 400)
        val fh = (fw * top / w).toInt().coerceAtLeast(60)
        r3.size(fw, fh)
        k3 = w / fw
        fill3d()
        ShrineWorld.draw(r3, s3, 52 * d / k3)
        val bm = frame3?.takeIf { it.width == fw && it.height == fh } ?: Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888).also { frame3 = it }
        bm.setPixels(r3.px, 0, fw, 0, 0, fw, fh)
        canvas.drawBitmap(bm, null, RectF(0f, 0f, w, fh * k3), blit)
        // a little shade behind the HUD so it reads against the back wall
        p.color = WHITE; p.shader = LinearGradient(0f, 0f, 0f, 70 * d, al(0xFF000000, 0.55f), al(0xFF000000, 0f), Shader.TileMode.CLAMP); canvas.drawRect(0f, 0f, w, 70 * d, p); p.shader = null
        // the altar's runes and the tablet's words, set on the stones
        if (kind == 6 && altarSong >= 0) {
            for ((k, a) in ALTAR.withIndex()) {
                if (!r3.project(a[0] + 0.5f, 0.13f, a[1] + 0.5f, pj)) continue
                val lit = altarLit[k] + (if (altarSolved) 0.6f + 0.3f * sin(phaseT * 3f + k) else 0f)
                val near = hypot(hx - (a[0] + 0.5f), hy - (a[1] + 0.5f)) < 0.75f
                val col = if (lit > 0.05f) mixc(argb(0xFFB8B8CC), RUNE_COL[k], lit.coerceAtMost(1f)) else argb(0xFF9A9AB0)
                canvas.save(); canvas.translate(pj[0] * k3, pj[1] * k3); canvas.scale(1f, 0.62f)
                rune(canvas, p, path, k, 0f, 0f, pj[2] * k3 * 0.22f, if (near) al(col, 0.35f) else col, maxOf(1.4f, pj[2] * k3 * 0.05f))
                canvas.restore()
            }
            if (r3.project(5.5f, 0.98f, tabletRow + 0.62f, pj)) {
                val u = pj[2] * k3
                val inFront = hy > tabletRow + 0.6f && hy < tabletRow + 2.2f && abs(hx - 5.5f) < 1.8f
                val song = Songs.ALL[altarSong]
                tp.typeface = Rune.title; tp.textSize = u * 0.3f; tp.textAlign = Paint.Align.CENTER
                tp.color = al(if (altarSolved) argb(0xFF7A5A10) else argb(0xFF231F18), if (inFront) 0.45f else 1f)
                if (tp.measureText(song.name.uppercase()) > u * 2.4f) tp.textSize *= u * 2.4f / tp.measureText(song.name.uppercase())
                val cx = pj[0] * k3; val cy = pj[1] * k3
                canvas.drawText(song.name.uppercase(), cx, cy, tp)
                val gap = u * 2.3f / 6
                for (i in 0 until 6) {
                    val rx = cx - u * 1.15f + gap * (i + 0.5f); val ry = cy + u * 0.42f
                    if (altarKnown || altarSolved) rune(canvas, p, path, song.notes[i], rx, ry, u * 0.13f, al(if (altarSolved) mixc(RUNE_COL[song.notes[i]], INK, 0.35f) else argb(0xFF231F18), if (inFront) 0.45f else 1f), maxOf(1.2f, u * 0.05f))
                    else { tp.textSize = u * 0.28f; canvas.drawText("?", rx, ry + u * 0.1f, tp) }
                }
                tp.textAlign = Paint.Align.LEFT
            }
        }
        // health over the small guardians and the Thornmother's buds
        for (f in foes) {
            val bud = f.kind == 25
            if (!(bud || (f.big && f.kind in 10..12))) continue
            if (bud && f.hp >= f.maxHp) continue
            if (!r3.project(f.x, if (bud) 1.05f else 2.1f, f.y, pj)) continue
            val bw = if (bud) pj[2] * k3 * 0.6f else pj[2] * k3 * 2.2f
            val bx0 = pj[0] * k3 - bw / 2; val by0 = pj[1] * k3
            p.color = argb(0xFF1A1010); canvas.drawRect(bx0, by0, bx0 + bw, by0 + 5 * d, p)
            p.color = if (bud) argb(0xFF7FD65A) else HEART; canvas.drawRect(bx0 + 1 * d, by0 + 1 * d, bx0 + 1 * d + (bw - 2 * d) * (f.hp / f.maxHp.toFloat()).coerceIn(0f, 1f), by0 + 4 * d, p)
        }
        // the word over Mossback's stall
        if (kind == 9 && !nearMoss && phase == 1) {
            val a = ShrineWorld.stallAt
            tp.typeface = Rune.mid; tp.textSize = 10 * d; tp.textAlign = Paint.Align.CENTER; tp.color = al(GOLD_LT, 0.7f + 0.3f * sin(phaseT * 3f))
            canvas.drawText("stall", a[0] * k3, a[1] * k3 - a[2] * k3 * 0.9f, tp); tp.textAlign = Paint.Align.LEFT
        }
    }

    /** Where you are, in words: the chapter and the room. */
    private fun place(): String = when {
        chapter >= 3 -> "the bottom of the shrine"
        kind == 9 -> "${Story.NUMERALS[chapter]} · after the guardian"
        step == 4 -> "${Story.NUMERALS[chapter]} · ${Story.CHAPTERS[chapter].lowercase()} · the guardian"
        else -> "${Story.NUMERALS[chapter]} · ${Story.CHAPTERS[chapter].lowercase()} · room ${step + 1} of 4"
    }

    private fun drawVent(canvas: Canvas, v: FloatArray) {
        val x = ox + (v[0] + 0.5f) * ts; val y = oy + (v[1] + 0.5f) * ts
        val k = (phaseT + v[2]) % VENT
        val warn = k > VENT - 1.2f && k <= VENT - 0.6f; val fire = k > VENT - 0.6f
        p.color = argb(0xFF2A1A14); canvas.drawRoundRect(x - ts * 0.4f, y - ts * 0.4f, x + ts * 0.4f, y + ts * 0.4f, ts * 0.08f, ts * 0.08f, p)
        p.color = if (warn || fire) argb(0xFFFF8A3A) else argb(0xFF5A3A2A)
        for (i in 0..2) canvas.drawRect(x - ts * 0.3f, y - ts * 0.27f + i * ts * 0.22f, x + ts * 0.3f, y - ts * 0.2f + i * ts * 0.22f, p)
        if (warn) { p.color = WHITE; p.shader = RadialGradient(x, y, ts * 0.8f, intArrayOf(al(0xFFFF8A3A, 0.4f + 0.3f * sin(phaseT * 20f)), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, ts * 0.8f, p); p.shader = null }
        if (fire) drawFlame(canvas, x, y + ts * 0.25f, 0.2f + (k - (VENT - 0.6f)), 1.6f)
    }

    private fun drawFlame(canvas: Canvas, x: Float, y: Float, age: Float, scale: Float = 1f) {
        val a = (1f - age / 1.8f).coerceIn(0.2f, 1f)
        for ((k, col) in intArrayOf(argb(0xFFFF6A2A), argb(0xFFFFA23A), argb(0xFFFFE07A)).withIndex()) {
            val fh = ts * (0.55f - k * 0.13f) * scale * (1f + 0.15f * sin(phaseT * 18f + k + x)); val fw = ts * (0.22f - k * 0.05f) * scale
            path.reset(); path.moveTo(x - fw, y); path.quadTo(x - fw, y - fh * 0.5f, x, y - fh); path.quadTo(x + fw, y - fh * 0.5f, x + fw, y); path.close()
            p.color = al(col, a); canvas.drawPath(path, p)
        }
    }

    private fun drawMark(canvas: Canvas, mk: Mark) {
        val x = ox + mk.x * ts; val y = oy + mk.y * ts; val r = mk.r * ts
        if (mk.t < mk.delay) {
            val k = mk.t / mk.delay
            p.color = al(mk.col, 0.15f + 0.25f * k); canvas.drawCircle(x, y, r * k, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = al(mk.col, 0.5f + 0.4f * sin(phaseT * 20f)); canvas.drawCircle(x, y, r, p); p.style = Paint.Style.FILL
        } else {
            // the strike itself: roots, fire or water bursting up
            val k = ((mk.t - mk.delay) / 0.35f).coerceIn(0f, 1f)
            p.color = al(mk.col, 1f - k)
            for (i in 0 until 6) { val a = i * PI.toFloat() / 3; path.reset(); path.moveTo(x + cos(a) * r * 0.3f, y + sin(a) * r * 0.3f); path.lineTo(x + cos(a + 0.2f) * r * 0.2f, y - r * (0.8f + 0.4f * (i % 2)) * (1f - k * 0.5f)); path.lineTo(x + cos(a - 0.2f) * r * 0.2f, y + sin(a) * r * 0.2f); path.close(); canvas.drawPath(path, p) }
        }
    }

    private fun drawBush(canvas: Canvas, x: Float, y: Float, k: Int) {
        val r = ts * 0.42f
        p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - r, y + r * 0.4f, x + r, y + r * 0.85f, p)
        for (i in 0 until 5) { val a = i * 1.26f + k; p.color = if (i % 2 == 0) argb(0xFF3E7A3A) else argb(0xFF2F6A2E); canvas.drawCircle(x + cos(a) * r * 0.45f, y - r * 0.1f + sin(a) * r * 0.35f, r * 0.5f, p) }
        p.color = argb(0xFF4E8A42); canvas.drawCircle(x, y - r * 0.2f, r * 0.45f, p)
        p.color = argb(0xFFE8E0C8); for (i in 0 until 4) { val a = i * 1.57f + k; canvas.drawCircle(x + cos(a) * r * 0.55f, y - r * 0.15f + sin(a) * r * 0.4f, r * 0.06f, p) }
    }

    /** Mossback's fire: the campfire in the middle, Mossback at his stall, and the goose having a sit. */
    private fun drawRest(canvas: Canvas) {
        val fx2 = ox + 5.5f * ts; val fy2 = oy + 4.7f * ts
        p.color = WHITE; p.shader = RadialGradient(fx2, fy2, ts * 3f, intArrayOf(al(0xFFFFB060, 0.35f), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(fx2, fy2, ts * 3f, p); p.shader = null
        p.color = argb(0xFF5A3A22)
        canvas.save(); canvas.rotate(18f, fx2, fy2); canvas.drawRoundRect(fx2 - ts * 0.45f, fy2 - ts * 0.08f, fx2 + ts * 0.45f, fy2 + ts * 0.08f, ts * 0.05f, ts * 0.05f, p); canvas.restore()
        canvas.save(); canvas.rotate(-18f, fx2, fy2); canvas.drawRoundRect(fx2 - ts * 0.45f, fy2 - ts * 0.08f, fx2 + ts * 0.45f, fy2 + ts * 0.08f, ts * 0.05f, ts * 0.05f, p); canvas.restore()
        drawFlame(canvas, fx2, fy2, 0f, 1.4f)
        drawTortoise(canvas, p, path, ox + 3.5f * ts, oy + 4f * ts, ts / 34f, phaseT, phase == 6)
        if (!gooseOn) drawGoose(canvas, p, path, ox + 7.3f * ts, oy + 5.2f * ts, ts / 30f, phaseT, -1f)
        if (!nearMoss && phase == 1) { tp.typeface = Rune.mid; tp.textSize = 10 * d; tp.textAlign = Paint.Align.CENTER; tp.color = al(GOLD_LT, 0.7f + 0.3f * sin(phaseT * 3f)); canvas.drawText("stall", ox + 3.5f * ts, oy + 4.62f * ts, tp); tp.textAlign = Paint.Align.LEFT }
    }

    /** A long bar along the top of the room for a chapter's guardian or the wolf. */
    /** The guardian's life, along the bottom the way the old games did it, in a 3D dungeon. */
    private fun bossBar(canvas: Canvas, w: Float, name: String, frac: Float, col: Int) {
        val bw = minOf(w * 0.5f, 320 * d); val l = (w - bw) / 2; val r = l + bw; val y = height - 30 * d
        p.color = al(0xFF070B0A, 0.8f); canvas.drawRoundRect(l - 4 * d, y - 18 * d, r + 4 * d, y + 10 * d, 5 * d, 5 * d, p)
        p.color = argb(0xFF2A1010); canvas.drawRect(l, y, r, y + 6 * d, p)
        p.color = col; canvas.drawRect(l, y, l + bw * frac.coerceIn(0f, 1f), y + 6 * d, p)
        tp.typeface = Rune.title; tp.textSize = 10.5f * d; tp.color = GOLD_LT; tp.textAlign = Paint.Align.CENTER
        canvas.drawText(name.uppercase(), w / 2, y - 5 * d, tp); tp.textAlign = Paint.Align.LEFT
    }

    private fun drawBossBar(canvas: Canvas, w: Float) {
        val f = foes.firstOrNull { it.kind in 20..23 } ?: return
        val l = ox + ts * 1.2f; val r = ox + ts * (COLS - 1.2f); val y = oy + ts * 0.35f
        p.color = al(0xFF070B0A, 0.85f); canvas.drawRoundRect(l - 4 * d, y - 4 * d, r + 4 * d, y + 9 * d, 4 * d, 4 * d, p)
        p.color = argb(0xFF2A1010); canvas.drawRect(l, y, r, y + 5 * d, p)
        p.color = if (f.kind == 23) argb(0xFFB06AFF) else HEART; canvas.drawRect(l, y, l + (r - l) * (f.hp / f.maxHp.toFloat()).coerceIn(0f, 1f), y + 5 * d, p)
        tp.typeface = Rune.title; tp.textSize = 10.5f * d; tp.color = GOLD_LT; tp.textAlign = Paint.Align.CENTER
        canvas.drawText(Story.BOSSES[f.kind - 20].uppercase(), (l + r) / 2, y + 20 * d, tp); tp.textAlign = Paint.Align.LEFT
    }

    private fun drawPot(canvas: Canvas, x: Float, y: Float) {
        val r = ts * 0.32f
        p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - r, y + r * 0.6f, x + r, y + r * 1.05f, p)
        val body = if (has("bombs")) argb(0xFF8A5A4A) else argb(0xFFA5683A)
        path.reset(); path.addOval(x - r, y - r * 0.7f, x + r, y + r * 0.95f, Path.Direction.CW); inked(canvas, p, path, body, 1.2f * d)
        path.reset(); path.addOval(x - r * 0.55f, y - r * 1.05f, x + r * 0.55f, y - r * 0.6f, Path.Direction.CW); inked(canvas, p, path, argb(0xFF7A4A24), 1.2f * d)
        p.color = al(WHITE, 0.25f); canvas.drawOval(x - r * 0.65f, y - r * 0.4f, x - r * 0.25f, y + r * 0.3f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(0xFF5A3A1A, 0.7f); canvas.drawLine(x - r * 0.85f, y + r * 0.2f, x + r * 0.85f, y + r * 0.2f, p); p.style = Paint.Style.FILL
        if (has("bombs")) { p.color = argb(0xFFFFA23A); canvas.drawCircle(x, y - r * 1.1f, r * 0.12f * (1f + 0.3f * sin(phaseT * 12f)), p) }
    }

    private fun drawBlock(canvas: Canvas, x: Float, y: Float) {
        p.color = argb(0xFF4E5A54); canvas.drawRect(x + ts * 0.06f, y + ts * 0.3f, x + ts * 0.94f, y + ts * 0.98f, p)
        p.color = argb(0xFF7A8A82); canvas.drawRect(x + ts * 0.06f, y - ts * 0.08f, x + ts * 0.94f, y + ts * 0.32f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = INK; canvas.drawRect(x + ts * 0.06f, y - ts * 0.08f, x + ts * 0.94f, y + ts * 0.98f, p)
        p.color = al(GOLD, 0.5f); p.strokeWidth = 1.4f * d; canvas.drawCircle(x + ts / 2, y + ts * 0.64f, ts * 0.16f, p); p.style = Paint.Style.FILL
    }

    private fun drawCrystal(canvas: Canvas, x: Float, y: Float, lit: Boolean, left: Float, k: Int) {
        p.color = argb(0xFF4E5A54); canvas.drawRect(x - ts * 0.3f, y + ts * 0.15f, x + ts * 0.3f, y + ts * 0.42f, p)
        val bob = sin(phaseT * 2f + k) * ts * 0.05f
        if (lit) { p.color = WHITE; p.shader = RadialGradient(x, y - ts * 0.1f, ts * 1.2f, intArrayOf(al(0xFF7FE0FF, 0.55f), al(0xFF7FE0FF, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y - ts * 0.1f, ts * 1.2f, p); p.shader = null }
        path.reset(); path.moveTo(x, y - ts * 0.48f + bob); path.lineTo(x + ts * 0.22f, y - ts * 0.1f + bob); path.lineTo(x, y + ts * 0.2f + bob); path.lineTo(x - ts * 0.22f, y - ts * 0.1f + bob); path.close()
        inked(canvas, p, path, if (lit) argb(0xFF9FF0FF) else argb(0xFF8A3A4A), 1.2f * d)
        if (lit && exitState == 0) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = al(0xFF7FE0FF, 0.8f); canvas.drawArc(x - ts * 0.42f, y - ts * 0.55f, x + ts * 0.42f, y + ts * 0.3f, -90f, 360f * (left / 9f), false, p); p.style = Paint.Style.FILL }
    }

    /** The altar: six rune stones set in the floor, and a stone tablet with the song's name (and its runes, if you know it). */
    private fun drawAltar(canvas: Canvas) {
        for ((k, a) in ALTAR.withIndex()) {
            val x = ox + (a[0] + 0.5f) * ts; val y = oy + (a[1] + 0.5f) * ts
            val lit = altarLit[k] + (if (altarSolved) 0.6f + 0.3f * sin(phaseT * 3f + k) else 0f)
            if (lit > 0.05f) { p.color = WHITE; p.shader = RadialGradient(x, y, ts * 0.9f, intArrayOf(al(RUNE_COL[k], 0.55f * lit.coerceAtMost(1f)), al(RUNE_COL[k], 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, ts * 0.9f, p); p.shader = null }
            p.color = argb(0xFF4A4A5E); canvas.drawRoundRect(x - ts * 0.42f, y - ts * 0.42f, x + ts * 0.42f, y + ts * 0.42f, ts * 0.12f, ts * 0.12f, p)
            p.color = argb(0xFF5E5E74); canvas.drawRoundRect(x - ts * 0.38f, y - ts * 0.4f, x + ts * 0.38f, y + ts * 0.2f, ts * 0.1f, ts * 0.1f, p)
            rune(canvas, p, path, k, x, y - ts * 0.04f, ts * 0.22f, if (lit > 0.05f) mixc(argb(0xFF9A9AB0), RUNE_COL[k], lit.coerceAtMost(1f)) else argb(0xFF9A9AB0), maxOf(1.4f, ts * 0.06f))
        }
        // the tablet, standing over three tiles
        val l = ox + 4.1f * ts; val r = ox + 6.9f * ts; val t = oy + (tabletRow - 0.85f) * ts; val b = oy + (tabletRow + 0.95f) * ts
        p.color = al(0xFF000000, 0.35f); canvas.drawRoundRect(l + 3 * d, t + 4 * d, r + 3 * d, b + 4 * d, ts * 0.2f, ts * 0.2f, p)
        p.color = WHITE; p.shader = LinearGradient(0f, t, 0f, b, argb(0xFFC4BCA8), argb(0xFF948C7A), Shader.TileMode.CLAMP); canvas.drawRoundRect(l, t, r, b, ts * 0.2f, ts * 0.2f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = INK; canvas.drawRoundRect(l, t, r, b, ts * 0.2f, ts * 0.2f, p)
        p.color = al(GOLD, 0.5f); p.strokeWidth = 1 * d; canvas.drawRoundRect(l + 3 * d, t + 3 * d, r - 3 * d, b - 3 * d, ts * 0.15f, ts * 0.15f, p); p.style = Paint.Style.FILL
        val song = Songs.ALL[altarSong]
        tp.typeface = Rune.title; tp.textSize = ts * 0.3f; tp.textAlign = Paint.Align.CENTER; tp.color = if (altarSolved) argb(0xFF7A5A10) else argb(0xFF231F18)
        if (tp.measureText(song.name.uppercase()) > (r - l) * 0.88f) tp.textSize *= (r - l) * 0.88f / tp.measureText(song.name.uppercase())
        canvas.drawText(song.name.uppercase(), (l + r) / 2, t + ts * 0.62f, tp); tp.textAlign = Paint.Align.LEFT
        val step = (r - l) * 0.8f / 6
        for (i in 0 until 6) {
            val cx = l + (r - l) * 0.1f + step * (i + 0.5f); val cy = t + ts * 1.22f
            if (altarKnown || altarSolved) rune(canvas, p, path, song.notes[i], cx, cy, ts * 0.13f, if (altarSolved) mixc(RUNE_COL[song.notes[i]], INK, 0.35f) else argb(0xFF231F18), maxOf(1.2f, ts * 0.05f))
            else { tp.typeface = Rune.title; tp.textSize = ts * 0.28f; tp.color = argb(0xFF231F18); tp.textAlign = Paint.Align.CENTER; canvas.drawText("?", cx, cy + ts * 0.1f, tp); tp.textAlign = Paint.Align.LEFT }
        }
    }

    /** A chest: plain brown for a key, gold-banded for gear. */
    private fun drawChest(canvas: Canvas, x: Float, y: Float, opened: Boolean, k: Int) {
        val w2 = ts * 0.4f; val h2 = ts * 0.28f
        val wood = if (k > 0) argb(0xFF5A3A6A) else argb(0xFF7A4A24); val lid = if (k > 0) argb(0xFF6A4A7A) else argb(0xFF8A5A2E)
        if (k > 0 && !opened) { p.color = WHITE; p.shader = RadialGradient(x, y, ts * 1.1f, intArrayOf(al(GOLD_LT, 0.3f + 0.1f * sin(phaseT * 4f)), al(GOLD_LT, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, ts * 1.1f, p); p.shader = null }
        path.reset(); path.addRect(x - w2, y - h2 * 0.2f, x + w2, y + h2, Path.Direction.CW); inked(canvas, p, path, wood, 1.2f * d)
        if (opened) { p.color = argb(0xFF2A1A0A); canvas.drawRect(x - w2 + 2 * d, y - h2 * 0.2f, x + w2 - 2 * d, y + h2 * 0.2f, p)
            path.reset(); path.addRect(x - w2, y - h2 * 1.2f, x + w2, y - h2 * 0.6f, Path.Direction.CW); inked(canvas, p, path, lid, 1.2f * d) }
        else { path.reset(); path.addRoundRect(x - w2, y - h2 * 0.9f, x + w2, y - h2 * 0.1f, h2 * 0.4f, h2 * 0.4f, Path.Direction.CW); inked(canvas, p, path, lid, 1.2f * d)
            p.color = GOLD; canvas.drawRect(x - 2.5f * d, y - h2 * 0.5f, x + 2.5f * d, y + h2 * 0.2f, p)
            if (k > 0) { canvas.drawRect(x - w2 + 2 * d, y - h2 * 0.55f, x - w2 + 5 * d, y + h2, p); canvas.drawRect(x + w2 - 5 * d, y - h2 * 0.55f, x + w2 - 2 * d, y + h2, p) } }
    }

    private fun drawFoe(canvas: Canvas, f: Foe) {
        val x = ox + f.x * ts; val y = oy + f.y * ts
        val fl = f.flash > 0f && ((f.flash * 30f).toInt() % 2 == 0)
        if (f.slow > 0f) { p.color = al(0xFF9FE0FF, 0.3f); canvas.drawCircle(x, y, ts * (if (f.big) 1.1f else 0.45f), p) }
        when (f.kind) {
            3 -> {
                val r = ts * 0.4f; val wob = sin(f.t * 5f) * ts * 0.05f; val bob = sin(f.t * 2.2f) * ts * 0.06f
                path.reset(); path.moveTo(x - r, y + r * 0.7f + bob); path.cubicTo(x - r * 1.1f, y - r * 1.25f + bob, x + r * 1.1f, y - r * 1.25f + bob, x + r, y + r * 0.7f + bob)
                path.quadTo(x + r * 0.66f, y + r * 0.4f + wob + bob, x + r * 0.33f, y + r * 0.85f + bob); path.quadTo(x, y + r * 0.45f - wob + bob, x - r * 0.33f, y + r * 0.85f + bob)
                path.quadTo(x - r * 0.66f, y + r * 0.4f + wob + bob, x - r, y + r * 0.7f + bob); path.close()
                p.style = Paint.Style.FILL; p.color = if (fl) WHITE else al(0xFF1A1426, 0.9f); canvas.drawPath(path, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(0xFF8A6AFF, 0.6f); canvas.drawPath(path, p); p.style = Paint.Style.FILL
                p.color = argb(0xFFB8F0FF); canvas.drawCircle(x - r * 0.3f, y - r * 0.15f + bob, r * 0.13f, p); canvas.drawCircle(x + r * 0.3f, y - r * 0.15f + bob, r * 0.13f, p)
            }
            4 -> {
                val r = ts * 0.3f; val sq = 1f + 0.08f * sin(f.t * 12f)
                p.color = al(0xFF000000, 0.25f); canvas.drawOval(x - r, y + r * 0.6f, x + r, y + r * 0.95f, p)
                p.color = if (fl) argb(0xFFFFE07A) else argb(0xFFF4F8FC)
                for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + f.t; canvas.drawCircle(x + cos(a) * r * 0.85f * sq, y + sin(a) * r * 0.85f / sq, r * 0.35f, p) }
                path.reset(); path.addOval(x - r * sq, y - r / sq, x + r * sq, y + r / sq, Path.Direction.CW); inked(canvas, p, path, if (fl) argb(0xFFFFE07A) else argb(0xFFF4F8FC), 1.1f * d, argb(0xFF6A8AB0))
                p.color = INK; canvas.drawCircle(x - r * 0.3f, y - r * 0.1f, r * 0.11f, p); canvas.drawCircle(x + r * 0.3f, y - r * 0.1f, r * 0.11f, p)
                p.color = al(0xFFE88AA0, 0.7f); canvas.drawCircle(x - r * 0.52f, y + r * 0.18f, r * 0.12f, p); canvas.drawCircle(x + r * 0.52f, y + r * 0.18f, r * 0.12f, p)
            }
            5 -> {
                // the cave crab: a round red shell, eyes on stalks, two big claws that snap
                val r = ts * 0.3f; val snap = if (f.state == 1) abs(sin(f.t * 18f)) else 0.2f
                p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - r * 1.2f, y + r * 0.5f, x + r * 1.2f, y + r * 0.95f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = argb(0xFF8A2A1A); p.strokeCap = Paint.Cap.ROUND
                for (k in 0..2) for (sx in floatArrayOf(-1f, 1f)) { val lx = x + sx * r * (0.5f + k * 0.2f); canvas.drawLine(lx, y + r * 0.2f, lx + sx * r * 0.35f, y + r * (0.65f + 0.1f * sin(f.t * 16f + k)), p) }
                p.style = Paint.Style.FILL
                for (sx in floatArrayOf(-1f, 1f)) {
                    val cx = x + sx * r * 1.15f; val cy = y - r * 0.25f
                    path.reset(); path.addCircle(cx, cy, r * 0.42f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFFE0583A), 1.1f * d)
                    p.color = Story.STONE[0]; path.reset(); path.moveTo(cx, cy); path.lineTo(cx + sx * r * 0.5f, cy - r * (0.15f + snap * 0.35f)); path.lineTo(cx + sx * r * 0.5f, cy + r * (0.05f + snap * 0.2f)); path.close(); canvas.drawPath(path, p)
                }
                path.reset(); path.addOval(x - r, y - r * 0.6f, x + r, y + r * 0.55f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFFD0482E), 1.2f * d)
                p.color = al(WHITE, 0.3f); canvas.drawOval(x - r * 0.6f, y - r * 0.45f, x - r * 0.1f, y - r * 0.15f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = INK
                canvas.drawLine(x - r * 0.3f, y - r * 0.5f, x - r * 0.35f, y - r * 0.95f, p); canvas.drawLine(x + r * 0.3f, y - r * 0.5f, x + r * 0.35f, y - r * 0.95f, p); p.style = Paint.Style.FILL
                p.color = WHITE; canvas.drawCircle(x - r * 0.35f, y - r * 1f, r * 0.16f, p); canvas.drawCircle(x + r * 0.35f, y - r * 1f, r * 0.16f, p)
                p.color = INK; canvas.drawCircle(x - r * 0.35f, y - r * 1f, r * 0.08f, p); canvas.drawCircle(x + r * 0.35f, y - r * 1f, r * 0.08f, p)
            }
            6 -> {
                // the ember imp: a little flame with horns and bat wings; holds a fireball up before it throws
                val r = ts * 0.26f; val bob = sin(f.t * 4f) * ts * 0.06f; val flap = sin(f.t * 22f) * r * 0.5f
                p.color = WHITE; p.shader = RadialGradient(x, y + bob, ts * 0.7f, intArrayOf(al(0xFFFF8A3A, 0.3f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y + bob, ts * 0.7f, p); p.shader = null
                path.reset(); path.moveTo(x - r * 0.5f, y + bob); path.lineTo(x - r * 1.6f, y - r * 0.6f - flap + bob); path.lineTo(x - r * 1.2f, y + r * 0.3f + bob); path.close()
                path.moveTo(x + r * 0.5f, y + bob); path.lineTo(x + r * 1.6f, y - r * 0.6f - flap + bob); path.lineTo(x + r * 1.2f, y + r * 0.3f + bob); path.close()
                inked(canvas, p, path, argb(0xFF5A1E14), 1f * d)
                path.reset(); path.moveTo(x - r, y + r * 0.6f + bob); path.quadTo(x - r * 1.1f, y - r * 0.6f + bob, x, y - r * 1.3f + bob); path.quadTo(x + r * 1.1f, y - r * 0.6f + bob, x + r, y + r * 0.6f + bob); path.quadTo(x, y + r * 1.1f + bob, x - r, y + r * 0.6f + bob); path.close()
                inked(canvas, p, path, if (fl) WHITE else argb(0xFFE8642A), 1.1f * d)
                p.color = argb(0xFFFFC24A); canvas.drawOval(x - r * 0.5f, y - r * 0.2f + bob, x + r * 0.5f, y + r * 0.7f + bob, p)
                for (sx in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(x + sx * r * 0.35f, y - r * 0.75f + bob); path.lineTo(x + sx * r * 0.75f, y - r * 1.4f + bob); path.lineTo(x + sx * r * 0.6f, y - r * 0.6f + bob); path.close(); inked(canvas, p, path, argb(0xFF3A1A10), 0.8f * d) }
                p.color = INK; canvas.drawCircle(x - r * 0.3f, y - r * 0.2f + bob, r * 0.14f, p); canvas.drawCircle(x + r * 0.3f, y - r * 0.2f + bob, r * 0.14f, p)
                if (f.state == 1) { val k = (1f - f.st / 0.5f).coerceIn(0f, 1f); p.color = WHITE; p.shader = RadialGradient(x, y - r * 2f + bob, r * 0.9f, intArrayOf(argb(0xFFFFFFFF), argb(0xFFFF8A3A), al(0xFFFF8A3A, 0f)), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP); canvas.drawCircle(x, y - r * 2f + bob, r * (0.4f + 0.5f * k), p); p.shader = null }
            }
            7 -> {
                // the thornling: a spiky green bulb on a nest of leaves; it swells before it spits
                val sw = if (f.state == 1) 1f + 0.18f * (1f - f.st / 0.45f) else 1f + 0.04f * sin(f.t * 3f)
                val r = ts * 0.34f * sw
                p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - r, y + r * 0.5f, x + r, y + r * 0.9f, p)
                for (k in 0 until 5) { val a = -PI.toFloat() / 2 + (k - 2) * 0.6f; path.reset(); path.moveTo(x, y + r * 0.5f); path.quadTo(x + cos(a + PI.toFloat()) * r * 1.4f, y + r * 0.8f, x + (k - 2) * r * 0.6f, y + r * 0.9f); path.close(); inked(canvas, p, path, argb(0xFF3E7A3A), 0.9f * d) }
                for (k in 0 until 8) { val a = k * PI.toFloat() / 4; path.reset(); path.moveTo(x + cos(a - 0.2f) * r * 0.8f, y - r * 0.1f + sin(a - 0.2f) * r * 0.8f); path.lineTo(x + cos(a) * r * 1.25f, y - r * 0.1f + sin(a) * r * 1.25f); path.lineTo(x + cos(a + 0.2f) * r * 0.8f, y - r * 0.1f + sin(a + 0.2f) * r * 0.8f); path.close(); inked(canvas, p, path, argb(0xFFE8E0A8), 0.8f * d) }
                path.reset(); path.addCircle(x, y - r * 0.1f, r * 0.85f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF6AA85A), 1.2f * d)
                p.color = argb(0xFF2A1A10); canvas.drawOval(x - r * 0.3f, y - r * 0.05f, x + r * 0.3f, y + r * (if (f.state == 1) 0.45f else 0.2f), p)
                p.color = argb(0xFFFFE07A); canvas.drawCircle(x - r * 0.35f, y - r * 0.4f, r * 0.12f, p); canvas.drawCircle(x + r * 0.35f, y - r * 0.4f, r * 0.12f, p)
            }
            25 -> {
                // one of the Thornmother's buds, on a swaying stem
                val r = ts * 0.3f; val sway = sin(f.t * 2.5f + f.x) * r * 0.3f
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.color = argb(0xFF3E6A2E); canvas.drawLine(x, y + r * 0.9f, x + sway, y - r * 0.2f, p); p.style = Paint.Style.FILL
                path.reset(); path.addOval(x - r * 0.55f + sway, y - r * 1.1f, x + r * 0.55f + sway, y + r * 0.1f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFFD85A9A), 1.1f * d)
                p.color = argb(0xFF4E8A42); path.reset(); path.moveTo(x - r * 0.55f + sway, y - r * 0.4f); path.quadTo(x + sway, y + r * 0.2f, x + r * 0.55f + sway, y - r * 0.4f); path.lineTo(x + sway, y - r * 0.05f); path.close(); canvas.drawPath(path, p)
                p.color = al(WHITE, 0.4f); canvas.drawOval(x - r * 0.3f + sway, y - r * 0.95f, x - r * 0.05f + sway, y - r * 0.55f, p)
                if (f.maxHp > 0 && f.hp < f.maxHp) { p.color = argb(0xFF1A1010); canvas.drawRect(x - r, y - r * 1.5f, x + r, y - r * 1.5f + 3 * d, p); p.color = argb(0xFF7FD65A); canvas.drawRect(x - r, y - r * 1.5f, x - r + 2 * r * f.hp / f.maxHp, y - r * 1.5f + 3 * d, p) }
            }
            0, 10 -> {
                val r = ts * (if (f.kind == 10) 0.95f else 0.32f)
                val sq = if (f.state == 1) 0.85f else 1f + 0.06f * sin(f.t * 8f)
                p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - r, y + r * 0.5f, x + r, y + r * 0.9f, p)
                path.reset(); path.addOval(x - r / sq, y - r * sq * 0.9f, x + r / sq, y + r * 0.7f, Path.Direction.CW)
                inked(canvas, p, path, if (fl) WHITE else if (f.kind == 10) argb(0xFF5FC86A) else argb(0xFF7AD86A), 1.3f * d)
                p.color = al(WHITE, 0.4f); canvas.drawOval(x - r * 0.55f, y - r * 0.6f, x - r * 0.15f, y - r * 0.25f, p)
                p.color = INK; canvas.drawCircle(x - r * 0.3f, y - r * 0.05f, r * 0.12f, p); canvas.drawCircle(x + r * 0.3f, y - r * 0.05f, r * 0.12f, p)
                if (f.kind == 10) { path.reset(); path.moveTo(x - r * 0.4f, y - r * 0.8f); path.lineTo(x - r * 0.45f, y - r * 1.15f); path.lineTo(x - r * 0.15f, y - r * 0.95f); path.lineTo(x, y - r * 1.2f); path.lineTo(x + r * 0.15f, y - r * 0.95f); path.lineTo(x + r * 0.45f, y - r * 1.15f); path.lineTo(x + r * 0.4f, y - r * 0.8f); path.close(); inked(canvas, p, path, GOLD, 1.2f * d) }
            }
            1 -> {
                val flap = sin(f.t * 20f) * ts * 0.18f
                path.reset(); path.moveTo(x, y); path.lineTo(x - ts * 0.45f, y - ts * 0.1f - flap); path.lineTo(x - ts * 0.25f, y + ts * 0.08f); path.close()
                path.moveTo(x, y); path.lineTo(x + ts * 0.45f, y - ts * 0.1f - flap); path.lineTo(x + ts * 0.25f, y + ts * 0.08f); path.close()
                inked(canvas, p, path, if (fl) WHITE else argb(0xFF5A3A6A), 1f * d)
                path.reset(); path.addCircle(x, y, ts * 0.15f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF6A4A7A), 1f * d)
                p.color = argb(0xFFFF5A5A); canvas.drawCircle(x - ts * 0.06f, y - ts * 0.02f, ts * 0.04f, p); canvas.drawCircle(x + ts * 0.06f, y - ts * 0.02f, ts * 0.04f, p)
            }
            2 -> {
                val bone = if (fl) WHITE else argb(0xFFE8E0C8)
                p.color = al(0xFF000000, 0.3f); canvas.drawOval(x - ts * 0.3f, y + ts * 0.3f, x + ts * 0.3f, y + ts * 0.45f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = ts * 0.08f; p.color = bone; p.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(x, y - ts * 0.15f, x, y + ts * 0.15f, p); canvas.drawLine(x, y + ts * 0.15f, x - ts * 0.12f, y + ts * 0.38f, p); canvas.drawLine(x, y + ts * 0.15f, x + ts * 0.12f, y + ts * 0.38f, p)
                canvas.drawLine(x - ts * 0.18f, y - ts * 0.05f, x + ts * 0.18f, y - ts * 0.05f, p)
                val raise = if (f.state == 1) -ts * 0.25f else 0f
                p.strokeWidth = ts * 0.06f; p.color = STEEL; canvas.drawLine(x + ts * 0.2f, y - ts * 0.05f, x + ts * 0.42f, y - ts * 0.3f + raise, p)
                p.style = Paint.Style.FILL
                path.reset(); path.addCircle(x, y - ts * 0.3f, ts * 0.17f, Path.Direction.CW); inked(canvas, p, path, bone, 1f * d)
                p.color = if (f.state == 1) argb(0xFFFF5A3A) else INK; canvas.drawCircle(x - ts * 0.06f, y - ts * 0.32f, ts * 0.04f, p); canvas.drawCircle(x + ts * 0.06f, y - ts * 0.32f, ts * 0.04f, p)
            }
            11 -> {
                val r = ts * 0.85f
                canvas.save(); canvas.translate(x, y)
                if (f.state == 2) canvas.rotate(Math.toDegrees(atan2(f.vy, f.vx).toDouble()).toFloat() - 90f) else if (f.state != 3) canvas.rotate(Math.toDegrees(atan2(hy - f.y, hx - f.x).toDouble()).toFloat() - 90f)
                if (f.state == 3) {
                    p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = INK
                    for (k in 0..2) for (sx in floatArrayOf(-1f, 1f)) canvas.drawLine(sx * r * 0.3f, (k - 1) * r * 0.3f, sx * r * (0.75f + 0.12f * sin(f.t * 20f + k)), (k - 1) * r * 0.35f - r * 0.2f, p)
                    p.style = Paint.Style.FILL
                    path.reset(); path.addOval(-r * 0.6f, -r * 0.75f, r * 0.6f, r * 0.75f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFFE8A07A), 1.5f * d)
                    for (k in 0..2) { val sp = phaseT * 4f + k * 2.1f; sparkle(canvas, p, path, cos(sp) * r * 0.5f, -r * 0.9f + sin(sp) * r * 0.15f, 3 * d, YELLOW_STAR) }
                } else {
                    for (k in 0..2) for (sx in floatArrayOf(-1f, 1f)) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = INK; canvas.drawLine(sx * r * 0.4f, (k - 1) * r * 0.35f, sx * r * 0.8f, (k - 1) * r * 0.35f + r * 0.1f * sin(f.t * 14f + k), p); p.style = Paint.Style.FILL }
                    path.reset(); path.addOval(-r * 0.6f, -r * 0.8f, r * 0.6f, r * 0.8f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else if (f.state == 1) argb(0xFF7A3A5A) else argb(0xFF3A4A7A), 1.5f * d)
                    p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = al(WHITE, 0.4f); canvas.drawLine(0f, -r * 0.6f, 0f, r * 0.75f, p); p.style = Paint.Style.FILL
                    path.reset(); path.addOval(-r * 0.35f, r * 0.55f, r * 0.35f, r * 1.0f, Path.Direction.CW); inked(canvas, p, path, argb(0xFF2A3050), 1.2f * d)
                    p.color = if (f.state == 1) argb(0xFFFF5A3A) else argb(0xFFFFE07A); canvas.drawCircle(-r * 0.15f, r * 0.8f, r * 0.07f, p); canvas.drawCircle(r * 0.15f, r * 0.8f, r * 0.07f, p)
                }
                canvas.restore()
            }
            12 -> {
                val r = ts * 0.75f
                path.reset(); path.addRoundRect(x - r, y - r * 1.3f, x + r, y + r * 0.9f, r * 0.2f, r * 0.2f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF6E7A72), 1.6f * d)
                p.color = argb(0xFF5A665E); canvas.drawRect(x - r, y - r * 0.2f, x + r, y + r * 0.05f, p)
                p.color = al(GOLD, 0.6f); for (k in -1..1) canvas.drawRect(x + k * r * 0.5f - r * 0.08f, y + r * 0.3f, x + k * r * 0.5f + r * 0.08f, y + r * 0.6f, p)
                val open = f.state == 1
                path.reset(); path.addOval(x - r * 0.55f, y - r * (if (open) 1.05f else 0.75f), x + r * 0.55f, y - r * (if (open) 0.35f else 0.6f), Path.Direction.CW)
                inked(canvas, p, path, if (open) WHITE else argb(0xFF3A443E), 1.4f * d)
                if (open) { p.color = argb(0xFFB06AFF); canvas.drawCircle(x + (hx - f.x) * r * 0.08f, y - r * 0.7f, r * 0.2f, p); p.color = INK; canvas.drawCircle(x + (hx - f.x) * r * 0.08f, y - r * 0.7f, r * 0.09f, p) }
            }
            20 -> drawWarden(canvas, f, x, y, fl)
            21 -> drawSmith(canvas, f, x, y, fl)
            22 -> drawThornmother(canvas, f, x, y, fl)
            23 -> drawWolf(canvas, f, x, y, fl)
        }
        if (f.big && f.kind in 10..12) {
            val bw = ts * 2.4f; val bxx = x - bw / 2; val byy = y - ts * 1.7f
            p.color = argb(0xFF1A1010); canvas.drawRect(bxx, byy, bxx + bw, byy + 5 * d, p)
            p.color = HEART; canvas.drawRect(bxx + 1 * d, byy + 1 * d, bxx + 1 * d + (bw - 2 * d) * (f.hp / f.maxHp.toFloat()).coerceIn(0f, 1f), byy + 4 * d, p)
        }
    }

    /** The Drowned Warden: a hunched shell of old stone and barnacles, a helm with a glowing slit, two heavy claws. */
    private fun drawWarden(canvas: Canvas, f: Foe, x0: Float, y0: Float, fl: Boolean) {
        val r = ts * 0.95f
        if (f.state == 4) {
            // under the floor: just bubbles where it'll come up
            for (k in 0 until 5) { val a = phaseT * 3f + k * 1.3f; p.color = al(0xFF8FD8FF, 0.6f); canvas.drawCircle(ox + f.tx * ts + cos(a) * ts * 0.4f, oy + f.ty * ts + sin(a * 1.3f) * ts * 0.3f, ts * 0.07f, p) }
            return
        }
        val sink = if (f.state == 3) (1f - f.st).coerceIn(0f, 1f) else 0f
        val x = x0; val y = y0 + sink * r * 0.6f
        canvas.save()
        if (sink > 0f) canvas.clipRect(x - r * 2f, y - r * 2.2f, x + r * 2f, y0 + r * 0.6f)
        p.color = al(0xFF000000, 0.35f); canvas.drawOval(x - r, y0 + r * 0.35f, x + r, y0 + r * 0.8f, p)
        val raise = when (f.state) { 1 -> (1f - f.st / 0.7f).coerceIn(0f, 1f); 2 -> 1f - (f.st / 0.35f).coerceIn(0f, 1f); else -> 0f }
        val angry = f.hp <= f.maxHp / 2
        for (sx in floatArrayOf(-1f, 1f)) {
            val cx = x + sx * r * 0.95f; val cy = y - r * (0.1f + raise * 0.7f)
            path.reset(); path.addOval(cx - r * 0.38f, cy - r * 0.32f, cx + r * 0.38f, cy + r * 0.32f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF3E6A6E), 1.4f * d)
            p.color = Story.STONE[0]; path.reset(); path.moveTo(cx + sx * r * 0.05f, cy); path.lineTo(cx + sx * r * 0.42f, cy - r * 0.22f); path.lineTo(cx + sx * r * 0.42f, cy + r * 0.12f); path.close(); canvas.drawPath(path, p)
        }
        path.reset(); path.moveTo(x - r * 0.85f, y + r * 0.5f); path.cubicTo(x - r * 1f, y - r * 0.9f, x + r * 1f, y - r * 0.9f, x + r * 0.85f, y + r * 0.5f); path.close()
        inked(canvas, p, path, if (fl) WHITE else argb(0xFF4E7A7A), 1.6f * d)
        p.color = argb(0xFF6A9A92); for ((bx2, by2) in listOf(-0.45f to -0.2f, 0.3f to -0.45f, 0.55f to 0.15f, -0.2f to 0.25f)) canvas.drawCircle(x + bx2 * r, y + by2 * r, r * 0.09f, p)
        p.color = argb(0xFFD8E0C8); for ((bx2, by2) in listOf(-0.45f to -0.2f, 0.3f to -0.45f, 0.55f to 0.15f)) canvas.drawCircle(x + bx2 * r, y + by2 * r, r * 0.04f, p)
        // the helm
        path.reset(); path.addRoundRect(x - r * 0.38f, y - r * 0.95f, x + r * 0.38f, y - r * 0.3f, r * 0.2f, r * 0.2f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF7A8A82), 1.4f * d)
        val eye = if (angry) argb(0xFFFF5AE0) else argb(0xFFB06AFF)
        p.color = WHITE; p.shader = RadialGradient(x, y - r * 0.62f, r * 0.5f, intArrayOf(al(eye, 0.6f), al(eye, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y - r * 0.62f, r * 0.5f, p); p.shader = null
        p.color = eye; canvas.drawRoundRect(x - r * 0.26f, y - r * 0.68f, x + r * 0.26f, y - r * 0.56f, r * 0.05f, r * 0.05f, p)
        p.color = argb(0xFF4E8A6A); for (k in 0..2) canvas.drawRect(x - r * 0.3f + k * r * 0.25f, y - r * 0.32f, x - r * 0.24f + k * r * 0.25f, y - r * 0.05f + sin(phaseT * 2f + k) * r * 0.05f, p)
        canvas.restore()
        if (sink > 0f) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = al(0xFF8FD8FF, 0.7f); canvas.drawOval(x0 - r * (1f + sink * 0.4f), y0 + r * 0.35f, x0 + r * (1f + sink * 0.4f), y0 + r * 0.85f, p); p.style = Paint.Style.FILL }
    }

    /** The Cinder Smith: a broad, charred figure with glowing cracks and an ember beard, and a hammer as big as you. */
    private fun drawSmith(canvas: Canvas, f: Foe, x: Float, y: Float, fl: Boolean) {
        val r = ts * 0.9f
        val toward = if (hx >= f.x) 1f else -1f
        p.color = al(0xFF000000, 0.35f); canvas.drawOval(x - r * 0.9f, y + r * 0.5f, x + r * 0.9f, y + r * 0.9f, p)
        val stuck = f.state == 3
        if (stuck) { p.color = WHITE; p.shader = RadialGradient(x, y, r * 1.6f, intArrayOf(al(GOLD_LT, 0.25f + 0.1f * sin(phaseT * 10f)), al(GOLD_LT, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, r * 1.6f, p); p.shader = null }
        // the hammer: raised high, or buried in the floor in front of him
        val lift = if (f.state == 1) (1f - f.st / 0.8f).coerceIn(0f, 1f) else 0f
        canvas.save(); canvas.translate(x + toward * r * 0.55f, y - r * 0.1f)
        val ang = if (stuck) toward * 70f else toward * (20f - lift * 150f)
        canvas.rotate(ang)
        p.color = argb(0xFF5A3A22); canvas.drawRect(-r * 0.07f, -r * 1.15f, r * 0.07f, 0f, p)
        path.reset(); path.addRoundRect(-r * 0.35f, -r * 1.45f, r * 0.35f, -r * 1.05f, r * 0.06f, r * 0.06f, Path.Direction.CW); inked(canvas, p, path, if (lift > 0.5f) argb(0xFFFFB04A) else argb(0xFF4A4A52), 1.4f * d)
        if (lift > 0.3f) { p.color = al(0xFFFFE07A, lift); canvas.drawRect(-r * 0.3f, -r * 1.4f, r * 0.3f, -r * 1.3f, p) }
        canvas.restore()
        if (stuck) { for (k in 0..2) { val a = phaseT * 2f + k; p.color = al(0xFF8A8A8A, 0.4f); canvas.drawCircle(x + toward * r * 1.5f + sin(a) * r * 0.2f, y + r * 0.3f - ((phaseT * 0.8f + k * 0.33f) % 1f) * r, r * 0.15f, p) } }
        // the body
        path.reset(); path.moveTo(x - r * 0.7f, y + r * 0.55f); path.lineTo(x - r * 0.8f, y - r * 0.35f); path.quadTo(x, y - r * 0.85f, x + r * 0.8f, y - r * 0.35f); path.lineTo(x + r * 0.7f, y + r * 0.55f); path.close()
        inked(canvas, p, path, if (fl) WHITE else argb(0xFF3A2A26), 1.6f * d)
        p.color = argb(0xFF6A4A2A); canvas.drawRect(x - r * 0.45f, y - r * 0.2f, x + r * 0.45f, y + r * 0.55f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = al(0xFFFF8A3A, 0.6f + 0.3f * sin(phaseT * 5f))
        canvas.drawLine(x - r * 0.6f, y - r * 0.3f, x - r * 0.4f, y + r * 0.1f, p); canvas.drawLine(x + r * 0.55f, y - r * 0.4f, x + r * 0.65f, y + r * 0.2f, p); p.style = Paint.Style.FILL
        path.reset(); path.addCircle(x, y - r * 0.75f, r * 0.34f, Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFF4A3530), 1.4f * d)
        val eye = if (stuck) argb(0xFFFFE07A) else argb(0xFFB06AFF)
        p.color = eye; canvas.drawCircle(x - r * 0.13f, y - r * 0.8f, r * 0.06f, p); canvas.drawCircle(x + r * 0.13f, y - r * 0.8f, r * 0.06f, p)
        // the ember beard
        for (k in 0 until 5) { val bx2 = x + (k - 2) * r * 0.1f; drawFlame(canvas, bx2, y - r * 0.4f + abs(k - 2) * r * 0.05f, 0f, 0.45f) }
    }

    /** The Thornmother: a great closed bulb wrapped in thorny petals on a knot of roots; open, a glowing heart. */
    private fun drawThornmother(canvas: Canvas, f: Foe, x: Float, y: Float, fl: Boolean) {
        val r = ts * 1f
        val open = f.state == 1
        for (k in 0 until 7) { val a = k * 0.9f; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.16f; p.color = argb(0xFF3A2E1E)
            path.reset(); path.moveTo(x, y + r * 0.3f); path.quadTo(x + cos(a) * r * 1f, y + r * 0.5f + sin(a) * r * 0.3f, x + cos(a) * r * 1.6f + sin(phaseT + k) * r * 0.05f, y + r * 0.4f + sin(a) * r * 0.6f); canvas.drawPath(path, p) }
        p.style = Paint.Style.FILL
        val n = 6
        if (open) {
            p.color = WHITE; p.shader = RadialGradient(x, y - r * 0.2f, r * 1.4f, intArrayOf(al(GOLD_LT, 0.45f), al(GOLD_LT, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(x, y - r * 0.2f, r * 1.4f, p); p.shader = null
            for (k in 0 until n) { val a = k * 2 * PI.toFloat() / n + 0.3f
                path.reset(); path.moveTo(x, y - r * 0.2f); path.quadTo(x + cos(a - 0.4f) * r * 1f, y - r * 0.2f + sin(a - 0.4f) * r * 0.8f, x + cos(a) * r * 1.1f, y - r * 0.2f + sin(a) * r * 0.9f); path.quadTo(x + cos(a + 0.4f) * r * 1f, y - r * 0.2f + sin(a + 0.4f) * r * 0.8f, x, y - r * 0.2f); path.close()
                inked(canvas, p, path, if (k % 2 == 0) argb(0xFF8A3A6A) else argb(0xFF7A2E5E), 1.2f * d) }
            path.reset(); path.addCircle(x, y - r * 0.2f, r * 0.4f * (1f + 0.06f * sin(phaseT * 6f)), Path.Direction.CW); inked(canvas, p, path, if (fl) WHITE else argb(0xFFFFB0D0), 1.4f * d)
            p.color = argb(0xFFFFE9A8); canvas.drawCircle(x, y - r * 0.2f, r * 0.2f, p)
        } else {
            path.reset(); path.moveTo(x - r * 0.65f, y + r * 0.3f); path.cubicTo(x - r * 0.9f, y - r * 0.6f, x - r * 0.3f, y - r * 1.3f, x, y - r * 1.4f); path.cubicTo(x + r * 0.3f, y - r * 1.3f, x + r * 0.9f, y - r * 0.6f, x + r * 0.65f, y + r * 0.3f); path.close()
            inked(canvas, p, path, if (fl) WHITE else argb(0xFF3E5A32), 1.6f * d)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = argb(0xFF2A3E22)
            canvas.drawLine(x, y + r * 0.3f, x - r * 0.1f, y - r * 1.3f, p); canvas.drawLine(x - r * 0.4f, y + r * 0.2f, x - r * 0.45f, y - r * 0.9f, p); canvas.drawLine(x + r * 0.4f, y + r * 0.2f, x + r * 0.45f, y - r * 0.9f, p); p.style = Paint.Style.FILL
            p.color = argb(0xFFE8E0A8)
            for (k in 0 until 9) { val tx = x + ((k % 3) - 1) * r * 0.42f; val tyy = y - r * (0.1f + (k / 3) * 0.38f); path.reset(); path.moveTo(tx - r * 0.06f, tyy); path.lineTo(tx + ((k % 3) - 1) * r * 0.18f, tyy - r * 0.1f); path.lineTo(tx + r * 0.06f, tyy); path.close(); canvas.drawPath(path, p) }
            val eye = argb(0xFFB06AFF); p.color = eye; canvas.drawCircle(x - r * 0.18f, y - r * 0.55f, r * 0.07f, p); canvas.drawCircle(x + r * 0.18f, y - r * 0.55f, r * 0.07f, p)
        }
    }

    /** Gloamfang, the wolf beneath: a long shape of night with ember eyes, trailing shadow. */
    private fun drawWolf(canvas: Canvas, f: Foe, x: Float, y: Float, fl: Boolean) {
        val r = ts * 1.05f
        val dir = when (f.state) { 2 -> if (f.tx >= 0) 1f else -1f; else -> if (hx >= f.x) 1f else -1f }
        val crouch = if (f.state == 1) 1f else 0f
        val dazed = f.state == 3
        val body = if (fl) WHITE else argb(0xFF1A1428)
        val rim = argb(0xFF6A4AB0)
        // shadow smoke trailing behind
        for (k in 0 until 6) { val a = phaseT * 2f + k; val sx = x - dir * r * (0.8f + k * 0.18f) + sin(a) * r * 0.1f; val sy = y - r * 0.2f + cos(a * 1.3f) * r * 0.2f
            p.color = al(0xFF2A1A40, 0.5f - k * 0.07f); canvas.drawCircle(sx, sy, r * (0.35f - k * 0.04f), p) }
        p.color = al(0xFF000000, 0.4f); canvas.drawOval(x - r * 1.1f, y + r * 0.35f, x + r * 1.1f, y + r * 0.65f, p)
        canvas.save(); canvas.translate(x, y + crouch * r * 0.12f + (if (dazed) r * 0.18f else 0f)); canvas.scale(dir, 1f)
        if (f.state == 2) canvas.scale(1.15f, 0.9f)
        // legs
        val gait = if (f.state == 0) sin(phaseT * 10f) * r * 0.12f else 0f
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.16f; p.color = body
        if (dazed) { canvas.drawLine(-r * 0.5f, r * 0.15f, -r * 0.9f, r * 0.35f, p); canvas.drawLine(r * 0.45f, r * 0.15f, r * 0.9f, r * 0.35f, p) }
        else if (f.state == 2) { canvas.drawLine(-r * 0.5f, r * 0.1f, -r * 1f, r * 0.35f, p); canvas.drawLine(r * 0.5f, r * 0.05f, r * 1.05f, r * 0.25f, p) }
        else for ((lx, ph) in listOf(-0.5f to 0f, -0.3f to 1.5f, 0.35f to 0.8f, 0.55f to 2.3f)) canvas.drawLine(lx * r, r * 0.05f, lx * r + sin(phaseT * 10f + ph) * r * 0.1f * (if (f.state == 0) 1f else 0f), r * 0.42f - crouch * r * 0.1f, p)
        p.style = Paint.Style.FILL
        // tail
        path.reset(); path.moveTo(-r * 0.7f, -r * 0.15f); path.quadTo(-r * 1.3f, -r * 0.5f + gait, -r * 1.35f, -r * 0.05f + gait); path.quadTo(-r * 1.05f, -r * 0.05f, -r * 0.7f, r * 0.05f); path.close()
        inked(canvas, p, path, body, 1.4f * d, rim)
        // body and head
        path.reset(); path.addOval(-r * 0.85f, -r * 0.45f, r * 0.75f, r * 0.25f, Path.Direction.CW); inked(canvas, p, path, body, 1.6f * d, rim)
        p.color = al(rim, 0.5f); for (k in 0 until 4) { val mx = -r * 0.5f + k * r * 0.3f; path.reset(); path.moveTo(mx, -r * 0.42f); path.lineTo(mx + r * 0.1f, -r * 0.62f); path.lineTo(mx + r * 0.18f, -r * 0.4f); path.close(); canvas.drawPath(path, p) }
        val hxo = r * 0.75f; val hyo = -r * 0.35f + crouch * r * 0.15f
        path.reset(); path.moveTo(hxo - r * 0.25f, hyo + r * 0.2f); path.lineTo(hxo - r * 0.15f, hyo - r * 0.35f); path.lineTo(hxo - r * 0.05f, hyo - r * 0.2f); path.lineTo(hxo + r * 0.08f, hyo - r * 0.4f); path.lineTo(hxo + r * 0.15f, hyo - r * 0.15f)
        path.lineTo(hxo + r * 0.55f, hyo + r * 0.02f); path.lineTo(hxo + r * 0.5f, hyo + r * 0.15f); path.lineTo(hxo + r * 0.1f, hyo + r * 0.28f); path.close()
        inked(canvas, p, path, body, 1.6f * d, rim)
        if (f.state == 2 || f.state == 1) { p.color = argb(0xFFE8E0C8); for (k in 0..2) { val tx = hxo + r * (0.25f + k * 0.08f); path.reset(); path.moveTo(tx, hyo + r * 0.12f); path.lineTo(tx + r * 0.03f, hyo + r * 0.22f); path.lineTo(tx + r * 0.06f, hyo + r * 0.12f); path.close(); canvas.drawPath(path, p) } }
        val eyeR = r * (if (f.state == 1) 0.09f else 0.06f)
        if (dazed) { p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = argb(0xFFFFB04A); canvas.drawLine(hxo + r * 0.02f, hyo - r * 0.08f, hxo + r * 0.14f, hyo + r * 0.02f, p); canvas.drawLine(hxo + r * 0.02f, hyo + r * 0.02f, hxo + r * 0.14f, hyo - r * 0.08f, p); p.style = Paint.Style.FILL }
        else { p.color = WHITE; p.shader = RadialGradient(hxo + r * 0.08f, hyo - r * 0.03f, r * 0.35f, intArrayOf(al(0xFFFF8A3A, 0.6f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(hxo + r * 0.08f, hyo - r * 0.03f, r * 0.35f, p); p.shader = null
            p.color = argb(0xFFFFB04A); canvas.drawCircle(hxo + r * 0.08f, hyo - r * 0.03f, eyeR, p); p.color = argb(0xFFFFF2C0); canvas.drawCircle(hxo + r * 0.08f, hyo - r * 0.03f, eyeR * 0.4f, p) }
        canvas.restore()
        if (dazed) for (k in 0..2) { val sp = phaseT * 4f + k * 2.1f; sparkle(canvas, p, path, x + cos(sp) * r * 0.5f, y - r * 0.95f + sin(sp) * r * 0.15f, 3.5f * d, YELLOW_STAR) }
        if (f.state == 2) { p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = al(rim, 0.6f); for (k in 0..2) canvas.drawLine(x - dir * r * (1.2f + k * 0.3f), y - r * (0.3f - k * 0.2f), x - dir * r * (1.8f + k * 0.3f), y - r * (0.3f - k * 0.2f), p); p.style = Paint.Style.FILL }
    }

    private fun drawHero(canvas: Canvas) {
        val x = ox + hx * ts; val y = oy + hy * ts
        if (inv > 0f && ((inv * 20f).toInt() % 2 == 0)) return
        p.color = al(0xFF000000, 0.35f); canvas.drawOval(x - ts * 0.3f, y + ts * 0.25f, x + ts * 0.3f, y + ts * 0.42f, p)
        val a = atan2(fy, fx)
        // the sword: swinging, spinning, or held; longer with the keen sword or the wide arc
        val reach = ts * (0.8f + (if (has("wide")) 0.2f else 0f) + (if (has("sword")) 0.15f else 0f))
        val blade = if (has("sword")) argb(0xFFE8F4FF) else STEEL
        if (spin >= 0f) {
            val sa = a + spin / 0.45f * 2 * PI.toFloat()
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = ts * 0.22f; p.color = al(if (has("ember")) argb(0xFFFFA23A) else WHITE, 0.4f * (1f - spin / 0.45f))
            canvas.drawCircle(x, y, reach * 0.9f, p)
            p.strokeWidth = ts * 0.09f; p.color = blade; canvas.drawLine(x, y, x + cos(sa) * reach, y + sin(sa) * reach, p); p.style = Paint.Style.FILL
        } else if (swing >= 0f) {
            val k = swing / swingTime(); val sa = a - 1.2f + k * 2.4f
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = ts * 0.2f; p.color = al(WHITE, 0.35f)
            canvas.drawArc(x - reach * 0.85f, y - reach * 0.85f, x + reach * 0.85f, y + reach * 0.85f, Math.toDegrees((a - 1.2f).toDouble()).toFloat(), Math.toDegrees((k * 2.4f).toDouble()).toFloat(), false, p)
            p.strokeWidth = ts * 0.09f; p.color = blade; canvas.drawLine(x, y, x + cos(sa) * reach, y + sin(sa) * reach, p); p.style = Paint.Style.FILL
        }
        val charging = swordDown >= 0f && phaseT - swordDown > 0.6f
        if (charging) for (k in 0..3) sparkle(canvas, p, path, x + cos(phaseT * 6f + k * 1.57f) * ts * 0.55f, y + sin(phaseT * 6f + k * 1.57f) * ts * 0.55f, 3 * d, GOLD_LT)
        // the body, from above-ish: tunic, scarf, head, ears; faces where you're going
        val u = ts / 34f
        val walking = abs(stickX) + abs(stickY) > 0.2f
        val bob = if (walking) abs(sin(phaseT * 14f)) * 2 * u else 0f
        canvas.save(); canvas.translate(x, y - bob)
        val flip = if (fx < -0.2f) -1f else 1f
        canvas.scale(flip, 1f)
        val back = fy < -0.6f
        path.reset(); path.addRoundRect(-8 * u, -4 * u, 8 * u, 10 * u, 5 * u, 5 * u, Path.Direction.CW); inked(canvas, p, path, TUNIC, 1.2f * u)
        p.color = LEATHER; canvas.drawRect(-7.5f * u, 4 * u, 7.5f * u, 6 * u, p)
        if (swing < 0f && spin < 0f) { p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 2 * u; p.color = blade; canvas.drawLine(8 * u, 2 * u, 14 * u, -6 * u, p); p.style = Paint.Style.FILL }
        path.reset(); path.addRoundRect(-7 * u, -6 * u, 7 * u, -2 * u, 2 * u, 2 * u, Path.Direction.CW); inked(canvas, p, path, scarfColor(), u)
        if (has("shield")) {
            // the pot lid on the back, shining when it's ready
            path.reset(); path.addCircle(-8 * u, 3 * u, 5 * u, Path.Direction.CW); inked(canvas, p, path, if (shieldUp) argb(0xFFB8C0C8) else argb(0xFF6A727A), u)
            if (shieldUp) { p.color = al(WHITE, 0.6f); canvas.drawCircle(-9.5f * u, 1.5f * u, 1.2f * u, p) }
        }
        for (s in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(s * 7 * u, -13 * u); path.lineTo(s * 8 * u, -22 * u); path.lineTo(s * 2 * u, -17 * u); path.close(); inked(canvas, p, path, FUR, 1.2f * u) }
        path.reset(); path.addOval(-8.5f * u, -20 * u, 8.5f * u, -5 * u, Path.Direction.CW); inked(canvas, p, path, FUR, 1.2f * u)
        if (!back) {
            val lx = if (abs(fx) > 0.5f) 2 * u else 0f
            p.color = INK; canvas.drawOval(-5 * u + lx, -15 * u, -2 * u + lx, -11 * u, p); canvas.drawOval(2 * u + lx, -15 * u, 5 * u + lx, -11 * u, p)
            p.color = argb(0xFFE88AA0); canvas.drawCircle(lx, -9.5f * u, 1 * u, p)
        } else { p.color = FUR_DK; for (k in -1..1) canvas.drawRect(k * 3 * u - 0.8f * u, -19 * u, k * 3 * u + 0.8f * u, -14 * u, p) }
        if (Gear.hat > 0) { canvas.save(); canvas.translate(0f, -11.5f * u); drawHat(canvas, p, path, Gear.hat, u * 0.95f, 1.1f * u); canvas.restore() }
        canvas.restore()
        if (has("lantern") && (kind == 4 || kind == 10)) { p.color = argb(0xFFFFE07A); canvas.drawCircle(x - flip * ts * 0.32f, y + ts * 0.05f, ts * 0.07f, p) }
        if (shieldFlash > 0f) { p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = al(WHITE, shieldFlash / 0.5f); canvas.drawCircle(x, y - ts * 0.1f, ts * (0.9f - shieldFlash * 0.6f), p); p.style = Paint.Style.FILL }
    }

    /** Hearts and gear along the top; where you are, glimmers and keys on the right. */
    private fun hud(canvas: Canvas, w: Float) {
        // hearts, top left, ten to a row
        val hr = 8 * d
        val n = maxHp / 2
        for (k in 0 until n) {
            val f = ((hp - k * 2) / 2f).coerceIn(0f, 1f)
            heart(canvas, p, path, 14 * d + hr + (k % 10) * hr * 2.3f, 14 * d + hr + (k / 10) * hr * 2.25f, hr, f, d)
        }
        val heartsH = ((n - 1) / 10 + 1) * hr * 2.25f
        // the wallet: a green glimmer and what you have to spend
        val wy = 14 * d + heartsH + 14 * d
        gem(canvas, p, path, 21 * d, wy - 5 * d, 7.5f * d, argb(0xFF5FD38A))
        val wallet = Purse.get(context)
        tp.typeface = Rune.title; tp.textSize = 15 * d; tp.textAlign = Paint.Align.LEFT
        val ws = if (wallet < 1000) "%03d".format(wallet) else "$wallet"
        tp.color = al(0xFF000000, 0.7f); canvas.drawText(ws, 34.5f * d, wy + 1.5f * d, tp)
        tp.color = argb(0xFFF4F2EC); canvas.drawText(ws, 33 * d, wy, tp)
        var after = 33 * d + tp.measureText(ws) + 14 * d
        val ky = dungeon?.keys?.takeIf { inDungeon } ?: if (inField) 0 else keys
        if (ky > 0) { drawKey(canvas, after + 4 * d, wy - 5 * d); tp.color = argb(0xFFF4F2EC); canvas.drawText("×$ky", after + 13 * d, wy, tp); after += 46 * d }
        if (inDungeon && dungeon?.bigKey == true) {
            // the big key: bigger, and red-gold
            canvas.save(); canvas.scale(1.5f, 1.5f, after + 4 * d, wy - 5 * d); drawKey(canvas, after + 4 * d, wy - 5 * d); canvas.restore()
            after += 28 * d
        }
        // gear, small, under that
        var gx2 = 20 * d; val gy = wy + 18 * d
        for (k in relics) { drawRelic(canvas, p, path, k, gx2, gy, 6.5f * d, phaseT); gx2 += 16 * d; if (gx2 > w * 0.4f) break }
        if (has("jar") && jarUsed) { p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = al(HEART, 0.9f); val jx = 20 * d + relics.indexOf("jar") * 16 * d; canvas.drawLine(jx - 6 * d, gy + 6 * d, jx + 6 * d, gy - 6 * d, p); p.style = Paint.Style.FILL }
        // where you are, small, in the rooms
        if (inDungeon && phase != 0) {
            tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = al(argb(0xFFF4F2EC), 0.75f); canvas.drawText("${Story.NUMERALS[chapter]} · ${Field64.SITE_NAMES[chapter]}", 14 * d, gy + 20 * d, tp)
        }
        if (!inField && phase != 0) {
            val where = when { chapter >= 3 -> "the lair"; kind == 9 -> "${Story.NUMERALS[chapter]} · rest"; step == 4 -> "${Story.NUMERALS[chapter]} · guardian"; else -> "${Story.NUMERALS[chapter]} · ${step + 1}/4" }
            tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = al(argb(0xFFF4F2EC), 0.75f); canvas.drawText(where, 14 * d, gy + 20 * d, tp)
        }
        if (phase == 1) actionIcons(canvas, w)
        if (full && phase == 1 && !paused) {
            // START, top middle: pauses
            val sx = pauseC[0]; val sy = pauseC[1]
            p.color = argb(0xFFC8302A); canvas.drawRoundRect(sx - 26 * d, sy - 10 * d, sx + 26 * d, sy + 10 * d, 10 * d, 10 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = argb(0xFF5A1010); canvas.drawRoundRect(sx - 26 * d, sy - 10 * d, sx + 26 * d, sy + 10 * d, 10 * d, 10 * d, p); p.style = Paint.Style.FILL
            tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); tp.textSize = 9.5f * d; tp.color = WHITE; tp.textAlign = Paint.Align.CENTER
            canvas.drawText("START", sx, sy + 3.4f * d, tp); tp.textAlign = Paint.Align.LEFT; tp.typeface = Typeface.DEFAULT
        }
    }

    /** What the jump button does right now. */
    private fun jumpWord(): String = if (inField) (world?.prompt ?: if (hypot(stickX, stickY) > 0.5f) "Roll" else "Jump") else "Roll"

    /** Top right, the way the old games showed it: what B, A and the yellow C buttons do right now. */
    private fun actionIcons(canvas: Canvas, w: Float) {
        val top = 30 * d
        // B: the sword
        val bx = w - 132 * d; val by = top - 6 * d; val br2 = 14 * d
        p.color = argb(0xFF3E9A3E); canvas.drawCircle(bx, by, br2, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = argb(0xFF143A14); canvas.drawCircle(bx, by, br2, p)
        p.strokeWidth = 2.6f * d; p.strokeCap = Paint.Cap.ROUND; p.color = argb(0xFFE8F0F4)
        canvas.drawLine(bx - br2 * 0.4f, by + br2 * 0.4f, bx + br2 * 0.45f, by - br2 * 0.45f, p); canvas.drawLine(bx - br2 * 0.45f, by + br2 * 0.05f, bx - br2 * 0.05f, by + br2 * 0.45f, p)
        p.style = Paint.Style.FILL
        // A: the action word
        val ax = w - 98 * d; val ay = top + 4 * d; val ar = 17 * d
        p.color = argb(0xFF3A6AD8); canvas.drawCircle(ax, ay, ar, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = argb(0xFF16285A); canvas.drawCircle(ax, ay, ar, p); p.style = Paint.Style.FILL
        val word = jumpWord()
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); tp.textSize = 9 * d; tp.textAlign = Paint.Align.CENTER; tp.color = WHITE
        if (tp.measureText(word) > ar * 1.8f) tp.textSize *= ar * 1.8f / tp.measureText(word)
        canvas.drawText(word, ax, ay + 3.2f * d, tp); tp.textAlign = Paint.Align.LEFT; tp.typeface = Typeface.DEFAULT
        // the yellow C buttons: the left one holds your item
        val cx = w - 46 * d; val cy = top
        for ((i, o) in listOf(-1f to 0f, 0f to 1f, 1f to 0f).withIndex()) {
            val x = cx + o.first * 17 * d; val y = cy + o.second * 15 * d - 4 * d
            p.color = al(0xFFE0B820, if (i == 0 && has("boomerang")) 1f else 0.55f); canvas.drawCircle(x, y, 10 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = argb(0xFF6A5208); canvas.drawCircle(x, y, 10 * d, p); p.style = Paint.Style.FILL
            if (i == 0 && has("boomerang")) drawRelic(canvas, p, path, "boomerang", x, y, 7 * d, phaseT)
            else { path.reset(); val dx = o.first; val dy = o.second; val tx = x + dx * 3 * d; val ty = y + dy * 3 * d
                if (dy == 0f) { path.moveTo(tx + dx * 3 * d, ty); path.lineTo(tx - dx * 3 * d, ty - 3.5f * d); path.lineTo(tx - dx * 3 * d, ty + 3.5f * d) } else { path.moveTo(tx, ty + 3 * d); path.lineTo(tx - 3.5f * d, ty - 3 * d); path.lineTo(tx + 3.5f * d, ty - 3 * d) }
                path.close(); p.color = argb(0xFF6A5208); canvas.drawPath(path, p) }
        }
    }

    private fun drawKey(canvas: Canvas, x: Float, y: Float) {
        p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = GOLD; canvas.drawCircle(x - 4 * d, y, 3 * d, p)
        canvas.drawLine(x - 1 * d, y, x + 7 * d, y, p); canvas.drawLine(x + 5 * d, y, x + 5 * d, y + 3 * d, p); p.style = Paint.Style.FILL
    }

    private fun controls(canvas: Canvas, w: Float, h: Float) {
        // sideways, or out in the valley, the controls sit over the picture; otherwise in a band of their own
        val over = wide || inField
        if (!over) {
            val top = oy + ROWS * ts
            p.color = WHITE; p.shader = LinearGradient(0f, top, 0f, h, argb(0xFF0E1A16), argb(0xFF070B0A), Shader.TileMode.CLAMP); canvas.drawRect(0f, top, w, h, p); p.shader = null
            p.color = al(GOLD, 0.5f); canvas.drawRect(0f, top, w, top + 1.2f * d, p)
        }
        val base = if (over) 0.45f else 0.9f
        p.color = al(0xFF20372D, base); canvas.drawCircle(stickC[0], stickC[1], stickR, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = al(GOLD, if (over) 0.55f else 0.7f); canvas.drawCircle(stickC[0], stickC[1], stickR, p); p.style = Paint.Style.FILL
        val kxp = stickC[0] + stickX * stickR * 0.6f; val kyp = stickC[1] + stickY * stickR * 0.6f
        p.color = WHITE; p.shader = RadialGradient(kxp - stickR * 0.1f, kyp - stickR * 0.12f, stickR * 0.5f, intArrayOf(argb(0xFF4E6A5C), argb(0xFF1A2C24)), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(kxp, kyp, stickR * 0.42f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.color = GOLD; canvas.drawCircle(kxp, kyp, stickR * 0.42f, p); p.style = Paint.Style.FILL
        // the four buttons
        val jumpLabel = jumpWord()
        val hasItem = has("boomerang"); val hasShield = has("shield")
        val cols = arrayOf(intArrayOf(argb(0xFF9FE07A), argb(0xFF3E9A3E), argb(0xFF1A4A1A)), intArrayOf(argb(0xFF9FC4FF), argb(0xFF3A6AD8), argb(0xFF16285A)),
            intArrayOf(argb(0xFFFFF08A), argb(0xFFE0B820), argb(0xFF6A5208)), intArrayOf(argb(0xFFE0E6EC), argb(0xFF8A949E), argb(0xFF3A424A)))
        for (b in 0..3) {
            val x = btnC[b][0]; val y = btnC[b][1]; val r = btnC[b][2]
            val held = btnHeld[b] || padHeld[b]
            val off = (b == 2 && !hasItem) || (b == 3 && !hasShield)
            val a = if (off) 0.35f else if (over) 0.85f else 1f
            val c = cols[b]
            p.color = WHITE
            p.shader = RadialGradient(x - r * 0.3f, y - r * 0.3f, r * 1.4f, if (held) intArrayOf(al(WHITE, a), al(c[0], a), al(c[1], a)) else intArrayOf(al(c[0], a), al(c[1], a), al(c[2], a)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r * (if (held) 0.94f else 1f), p); p.shader = null
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = al(0xFF1A1208, a); canvas.drawCircle(x, y, r, p); p.style = Paint.Style.FILL
            if (b == 0) {
                p.style = Paint.Style.STROKE; p.strokeWidth = 3.5f * d; p.strokeCap = Paint.Cap.ROUND; p.color = argb(0xFFF0F4F0)
                canvas.drawLine(x - r * 0.35f, y + r * 0.35f, x + r * 0.4f, y - r * 0.4f, p)
                canvas.drawLine(x - r * 0.38f, y + r * 0.05f, x - r * 0.05f, y + r * 0.38f, p)
                p.style = Paint.Style.FILL
                if (swordDown >= 0f && phase == 1) { val k = ((phaseT - swordDown) / 0.6f).coerceIn(0f, 1f); p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.color = if (k >= 1f) WHITE else al(WHITE, 0.6f); canvas.drawArc(x - r - 5 * d, y - r - 5 * d, x + r + 5 * d, y + r + 5 * d, -90f, 360f * k, false, p); p.style = Paint.Style.FILL }
            } else {
                val label = when (b) { 1 -> jumpLabel; 2 -> "Item"; else -> "Shield" }
                tp.typeface = Rune.mid; tp.textSize = minOf(12 * d, r * 0.42f); tp.textAlign = Paint.Align.CENTER; tp.color = al(if (b == 1) WHITE else argb(0xFF10140E), if (off) 0.6f else 1f)
                if (tp.measureText(label) > r * 1.7f) tp.textSize *= r * 1.7f / tp.measureText(label)
                canvas.drawText(label, x, y + tp.textSize * 0.35f, tp)
                tp.textAlign = Paint.Align.LEFT
            }
        }
        if (!over) {
            tp.typeface = Rune.mid; tp.textSize = 10 * d; tp.color = SUBT; tp.textAlign = Paint.Align.CENTER
            canvas.drawText("move", stickHome[0], stickHome[1] + stickR + 14 * d, tp)
            tp.textAlign = Paint.Align.LEFT
        }
    }

    private fun panelText(canvas: Canvas, w: Float, h: Float, lines: List<Triple<String, Float, Int>>, dim: Boolean = true): Float {
        if (dim) { p.color = al(0xFF000000, 0.55f); canvas.drawRect(0f, 0f, w, h, p) }
        val cw = minOf(w * 0.86f, 540 * d)
        val lays = lines.map { (s, size, c) -> tp.textSize = size * d; tp.typeface = if (size >= 16f) Rune.title else Typeface.DEFAULT; tp.color = c; tp.style = Paint.Style.FILL; textLayout(s, TextPaint(tp), cw - 36 * d, true) }
        val total = lays.sumOf { it.height.toDouble() }.toFloat() + lays.size * 8 * d
        val top = maxOf(8 * d, (h - total) / 2 - (if (h > w) 40 * d else 24 * d))
        p.shader = null; p.style = Paint.Style.FILL; p.color = al(0xFF000000, 0.66f)
        canvas.drawRoundRect((w - cw) / 2, top, (w + cw) / 2, top + total + 40 * d, 16 * d, 16 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f * d; p.color = al(WHITE, 0.1f)
        canvas.drawRoundRect((w - cw) / 2 + 2 * d, top + 2 * d, (w + cw) / 2 - 2 * d, top + total + 38 * d, 14 * d, 14 * d, p); p.style = Paint.Style.FILL
        var y = top + 20 * d
        for (l in lays) { canvas.save(); canvas.translate((w - cw) / 2 + 18 * d, y); l.draw(canvas); canvas.restore(); y += l.height + 8 * d }
        return top + total + 40 * d
    }

    /** A gold button drawn on the canvas, which [taps] picks up. */
    private fun button(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, label: String, primary: Boolean, go: () -> Unit) {
        val rc = RectF(l, t, r, b)
        val sel = taps.size == menuSel
        p.shader = null; p.style = Paint.Style.FILL; p.color = al(0xFF000000, if (primary) 0.72f else 0.58f); canvas.drawRoundRect(rc, 12 * d, 12 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = (if (sel) 2.2f else 1.2f) * d
        p.color = if (sel) GOLD_LT else if (primary) al(GOLD, 0.85f) else al(WHITE, 0.2f); canvas.drawRoundRect(rc, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
        tp.typeface = Rune.title; tp.textSize = 14 * d; tp.color = if (primary || sel) GOLD_LT else argb(0xFFF4F2EC); tp.textAlign = Paint.Align.CENTER
        if (tp.measureText(label) > (r - l) - 20 * d) tp.textSize *= ((r - l) - 20 * d) / tp.measureText(label)
        canvas.drawText(label, (l + r) / 2, (t + b) / 2 + tp.textSize * 0.36f, tp); tp.textAlign = Paint.Align.LEFT
        if (sel) {
            // the cursor, bobbing beside the choice
            val cx = l - 10 * d + sin(phaseT * 8f) * 2 * d; val cy = (t + b) / 2
            path.reset(); path.moveTo(cx - 6 * d, cy - 6 * d); path.lineTo(cx + 4 * d, cy); path.lineTo(cx - 6 * d, cy + 6 * d); path.close()
            p.color = argb(0xFF7FE07A); canvas.drawPath(path, p)
        }
        tapAt(rc, go)
    }

    private fun tapAt(rc: RectF, go: () -> Unit) { taps.add(rc to go) }

    private var titleField: Field64? = null

    private fun drawTitle(canvas: Canvas, w: Float, h: Float) {
        // the valley at dusk, the camera drifting slowly round it
        val tf = titleField ?: Field64(11L).also { titleField = it }
        tf.day = 0.505f
        tf.flyover(phaseT)
        val fw = (w / d * 0.5f).toInt().coerceIn(180, 380); val fh = (fw * h / w).toInt().coerceAtLeast(60)
        r3.size(fw, fh); k3 = w / fw
        look3()
        tf.draw(r3, s3, fieldHost, hero = false)
        val bm = frame3?.takeIf { it.width == fw && it.height == fh } ?: Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888).also { frame3 = it }
        bm.setPixels(r3.px, 0, fw, 0, 0, fw, fh)
        canvas.drawBitmap(bm, null, RectF(0f, 0f, w, h), blit)
        p.color = WHITE; p.shader = LinearGradient(0f, h * 0.45f, 0f, h, al(0xFF000000, 0f), al(0xFF000000, 0.75f), Shader.TileMode.CLAMP); canvas.drawRect(0f, h * 0.45f, w, h, p); p.shader = null
        // the title
        val sideways = w > h
        val ty = h * (if (sideways) 0.3f else 0.26f)
        tp.typeface = Rune.title; tp.textSize = (if (sideways) 36 else 30) * d; tp.textAlign = Paint.Align.CENTER
        if (tp.measureText("THE WOLF BENEATH") > w * 0.9f) tp.textSize *= w * 0.9f / tp.measureText("THE WOLF BENEATH")
        tp.color = al(0xFF000000, 0.7f); canvas.drawText("THE WOLF BENEATH", w / 2 + 2.5f * d, ty + 2.5f * d, tp)
        tp.color = GOLD; canvas.drawText("THE WOLF BENEATH", w / 2, ty, tp)
        tp.typeface = Rune.mid; tp.textSize = 12.5f * d
        tp.color = al(0xFF000000, 0.6f); canvas.drawText("three seals, and a wolf beneath them", w / 2 + 1.2f * d, ty + 23.2f * d, tp)
        tp.color = argb(0xFFF4F2EC); canvas.drawText("three seals, and a wolf beneath them", w / 2, ty + 22 * d, tp)
        // PRESS START, breathing
        val blink = 0.45f + 0.55f * kotlin.math.abs(sin(phaseT * 2.2f))
        tp.typeface = Rune.title; tp.textSize = 15 * d; tp.color = al(GOLD_LT, blink)
        canvas.drawText("PRESS START", w / 2, h * (if (sideways) 0.56f else 0.52f), tp)
        // what's saved, and the way in
        val save = RunSave.load(context)
        val wins = Story.wins(context)
        val info = mutableListOf<String>()
        kit?.takeIf { Gear.has(it) }?.let { k -> info.add("you bring: ${Relics.get(k)?.name ?: k}") }
        if (wins > 0) info.add("the wolf chained: $wins×" + (if (best > 1) " · deepest: room $best" else "")) else if (best > 1) info.add("deepest: room $best of 16")
        if (save != null) info.add("saved: " + RunSave.describe(save))
        val bh = 42 * d; val by = h - bh - 18 * d
        tp.typeface = Rune.mid; tp.textSize = 11.5f * d; tp.color = al(argb(0xFFF4F2EC), 0.85f)
        var iy = by - 10 * d - (info.size - 1) * 16 * d
        for (line in info) { canvas.drawText(line, w / 2, iy, tp); iy += 16 * d }
        tp.textAlign = Paint.Align.LEFT
        val bw = minOf(w * 0.38f, 170 * d)
        if (save != null) {
            button(canvas, w / 2 - bw - 6 * d, by, w / 2 - 6 * d, by + bh, "Continue", true) { start(true) }
            button(canvas, w / 2 + 6 * d, by, w / 2 + bw + 6 * d, by + bh, "New run", false) { start(false) }
        } else button(canvas, w / 2 - bw / 2, by, w / 2 + bw / 2, by + bh, "Begin", true) { start(false) }
    }

    private fun drawOver(canvas: Canvas, w: Float, h: Float) {
        val where = if (chapter >= 3) "in the wolf's lair" else "in ${Story.CHAPTERS[chapter].lowercase()}, " + (if (step == 4) "fighting ${Story.BOSSES[chapter]}" else "room ${minOf(step, 3) + 1}")
        panelText(canvas, w, h, listOf(
            Triple("THE DARK TAKES YOU", 20f, GOLD),
            Triple("You fell $where.", 15f, TEXT),
            Triple("guardians: $guardians · foes: $kills · gear: ${relics.size} · glimmers banked: $glim", 12.5f, SUBT),
            Triple("The goose drags you back up the stairs. The gear you found stays behind; the glimmers don't.", 13f, SUBT),
            Triple(if (phaseT > 0.8f) "tap to go down again" else " ", 15f, GOLD_LT)))
    }

    private fun drawWon(canvas: Canvas, w: Float, h: Float) {
        p.color = WHITE; p.shader = LinearGradient(0f, 0f, 0f, h, argb(0xFF2A2440), argb(0xFFE8A060), Shader.TileMode.CLAMP); canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        for (k in 0 until 30) { val fx2 = (k * 73 % 100) / 100f * w; val fy2 = h - ((phaseT * 30 * d + k * 47 * d) % h); p.color = al(0xFFFFF2A0, 0.5f + 0.5f * sin(phaseT * 3f + k)); canvas.drawCircle(fx2 + sin(phaseT + k) * 8 * d, fy2, 2.2f * d, p) }
        panelText(canvas, w, h, listOf(
            Triple("THE WOLF IS CHAINED", 22f, GOLD),
            Triple("All three seals, and the wolf beneath. +100 glimmers.", 14f, TEXT),
            Triple("guardians: $guardians · foes: $kills · gear: ${relics.size}", 12.5f, SUBT),
            Triple("chained ${Story.wins(context)}×", 15f, GOLD_LT),
            Triple(if (phaseT > 0.8f) "tap to return to the top" else " ", 13f, SUBT)), dim = false)
    }

    /** A story beat: a picture, the words typing out, and a way to skip. */
    private fun drawStory(canvas: Canvas, w: Float, h: Float) {
        val b = beats.getOrNull(beatI) ?: return
        p.color = al(0xFF000000, 0.82f); canvas.drawRect(0f, 0f, w, h, p)
        val cw = minOf(w - 32 * d, if (w > h) h * 1.25f else w); val l = (w - cw) / 2; val r = l + cw
        val t = if (w > h) 14 * d else 56 * d; val bot = t + minOf((r - l) * 0.62f, h * (if (w > h) 0.52f else 0.5f))
        canvas.save(); canvas.clipRect(l, t, r, bot)
        drawArt(canvas, b.art, l, t, r, bot)
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = al(GOLD, 0.8f); canvas.drawRect(l, t, r, bot, p); p.style = Paint.Style.FILL
        b.title?.let { tt ->
            tp.typeface = Rune.title; tp.textSize = 20 * d; tp.textAlign = Paint.Align.CENTER
            if (tp.measureText(tt) > (r - l) * 0.9f) tp.textSize *= (r - l) * 0.9f / tp.measureText(tt)
            tp.color = al(0xFF000000, 0.6f); canvas.drawText(tt, w / 2 + 1.5f * d, bot - 18.5f * d, tp)
            tp.color = GOLD_LT; canvas.drawText(tt, w / 2, bot - 20 * d, tp); tp.textAlign = Paint.Align.LEFT
        }
        val shown = (beatT * 55f).toInt()
        val boxH = minOf(96 * d, h - bot - 34 * d)
        textBox(canvas, p, tp, b.text, shown, l, bot + 10 * d, r, bot + 10 * d + boxH, d, phaseT)
        tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = al(SUBT, 0.8f); tp.textAlign = Paint.Align.CENTER
        canvas.drawText("${beatI + 1} / ${beats.size} · tap to go on", w / 2, minOf(h - 6 * d, bot + boxH + 26 * d), tp); tp.textAlign = Paint.Align.LEFT
        if (beats.size > 1 || shown < b.text.length) button(canvas, w - 92 * d, 10 * d, w - 14 * d, 42 * d, "Skip", false) { endBeats() }
    }

    /** The pictures for the story, drawn in code into [l],[t],[r],[b]. */
    private fun drawArt(canvas: Canvas, art: Int, l: Float, t: Float, r: Float, b: Float) {
        val w = r - l; val h = b - t; val cx = (l + r) / 2; val u = h / 200f
        when (art) {
            Story.ART_WOLF -> {
                p.color = WHITE; p.shader = LinearGradient(0f, t, 0f, b, argb(0xFF1A1428), argb(0xFF050308), Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                // chains, hanging from above
                for (k in 0..1) { val chx = l + w * (0.18f + k * 0.64f); for (i in 0 until 9) { p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.color = al(0xFF6A6A7A, 0.7f); canvas.drawOval(chx - 5 * u, t + i * 14 * u, chx + 5 * u, t + i * 14 * u + 16 * u, p) }; p.style = Paint.Style.FILL }
                // a head of night, two ember eyes
                val hy2 = t + h * 0.55f
                for (k in 0 until 10) { p.color = al(0xFF2A1A40, 0.35f); canvas.drawCircle(cx + sin(phaseT * 0.8f + k) * w * 0.3f, hy2 + cos(phaseT * 0.6f + k * 1.7f) * h * 0.25f, h * 0.18f, p) }
                // a wolf's head, front on: tall ears, a ruff of fur at the cheeks, a long muzzle down to the nose
                val k = h * 0.95f
                path.reset(); path.moveTo(cx - k * 0.36f, hy2 + k * 0.02f); path.lineTo(cx - k * 0.44f, hy2 - k * 0.1f); path.lineTo(cx - k * 0.32f, hy2 - k * 0.12f)
                path.lineTo(cx - k * 0.34f, hy2 - k * 0.48f); path.lineTo(cx - k * 0.13f, hy2 - k * 0.22f); path.quadTo(cx, hy2 - k * 0.28f, cx + k * 0.13f, hy2 - k * 0.22f)
                path.lineTo(cx + k * 0.34f, hy2 - k * 0.48f); path.lineTo(cx + k * 0.32f, hy2 - k * 0.12f); path.lineTo(cx + k * 0.44f, hy2 - k * 0.1f); path.lineTo(cx + k * 0.36f, hy2 + k * 0.02f)
                path.lineTo(cx + k * 0.42f, hy2 + k * 0.16f); path.lineTo(cx + k * 0.24f, hy2 + k * 0.15f); path.lineTo(cx + k * 0.1f, hy2 + k * 0.38f); path.quadTo(cx, hy2 + k * 0.44f, cx - k * 0.1f, hy2 + k * 0.38f)
                path.lineTo(cx - k * 0.24f, hy2 + k * 0.15f); path.lineTo(cx - k * 0.42f, hy2 + k * 0.16f); path.close()
                p.color = argb(0xFF120C1E); canvas.drawPath(path, p); p.style = Paint.Style.STROKE; p.strokeWidth = 2 * u; p.color = al(0xFF6A4AB0, 0.7f); canvas.drawPath(path, p)
                p.color = al(0xFF6A4AB0, 0.45f); canvas.drawLine(cx - k * 0.05f, hy2 - k * 0.04f, cx - k * 0.06f, hy2 + k * 0.3f, p); canvas.drawLine(cx + k * 0.05f, hy2 - k * 0.04f, cx + k * 0.06f, hy2 + k * 0.3f, p)
                canvas.drawLine(cx - k * 0.26f, hy2 - k * 0.38f, cx - k * 0.17f, hy2 - k * 0.24f, p); canvas.drawLine(cx + k * 0.26f, hy2 - k * 0.38f, cx + k * 0.17f, hy2 - k * 0.24f, p); p.style = Paint.Style.FILL
                p.color = argb(0xFF050308); canvas.drawOval(cx - k * 0.07f, hy2 + k * 0.32f, cx + k * 0.07f, hy2 + k * 0.39f, p)
                p.color = argb(0xFFE8E0C8); for (sx in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(cx + sx * k * 0.05f, hy2 + k * 0.4f); path.lineTo(cx + sx * k * 0.07f, hy2 + k * 0.47f); path.lineTo(cx + sx * k * 0.09f, hy2 + k * 0.39f); path.close(); canvas.drawPath(path, p) }
                val open = 0.6f + 0.4f * sin(phaseT * 1.2f).coerceAtLeast(0f)
                for (sx in floatArrayOf(-1f, 1f)) { val ex = cx + sx * k * 0.15f; val ey = hy2 - k * 0.06f
                    p.color = WHITE; p.shader = RadialGradient(ex, ey, 26 * u, intArrayOf(al(0xFFFF8A3A, 0.6f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(ex, ey, 26 * u, p); p.shader = null
                    canvas.save(); canvas.rotate(sx * 16f, ex, ey); p.color = argb(0xFFFFB04A); canvas.drawOval(ex - 8 * u, ey - 3.5f * u * open, ex + 8 * u, ey + 3.5f * u * open, p); canvas.restore() }
            }
            Story.ART_CAMP, Story.ART_DAWN -> {
                val dawn = art == Story.ART_DAWN || kind == 10
                p.color = WHITE; p.shader = LinearGradient(0f, t, 0f, b, if (dawn) argb(0xFF3A3A6A) else argb(0xFF0A1026), if (dawn) argb(0xFFF0A868) else argb(0xFF24304A), Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                if (!dawn) for (k in 0 until 24) { p.color = al(WHITE, 0.3f + 0.4f * ((sin(phaseT * 2f + k * 1.7f) + 1f) / 2f)); canvas.drawCircle(l + (k * 37 % 100) / 100f * w, t + (k * 53 % 60) / 100f * h, 1.4f * u, p) }
                else { p.color = argb(0xFFFFE0A0); canvas.drawCircle(cx + w * 0.25f, b - h * 0.3f, h * 0.12f, p) }
                val ground = b - h * 0.18f
                p.color = argb(0xFF1A2A1E); path.reset(); path.moveTo(l, ground); path.quadTo(cx, ground - h * 0.08f, r, ground); path.lineTo(r, b); path.lineTo(l, b); path.close(); canvas.drawPath(path, p)
                // the shrine's dark doorway behind
                p.color = argb(0xFF2E3A36); canvas.drawRect(l + w * 0.65f, ground - h * 0.35f, l + w * 0.9f, ground, p)
                p.color = argb(0xFF050807); canvas.drawRoundRect(l + w * 0.72f, ground - h * 0.25f, l + w * 0.83f, ground, 6 * u, 6 * u, p)
                // the fire: low at first, high at the end
                val fireX = cx - w * 0.05f
                p.color = WHITE; p.shader = RadialGradient(fireX, ground, h * 0.5f, intArrayOf(al(0xFFFFB060, if (dawn) 0.4f else 0.25f), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(fireX, ground, h * 0.5f, p); p.shader = null
                val oldTs = ts; ts = 34 * u; drawFlame(canvas, fireX, ground, 0f, if (dawn) 1.6f else 0.7f); ts = oldTs
                drawWanderer(canvas, p, path, fireX - w * 0.22f, ground - 12 * u, u * 1.1f, phaseT, 1, Sky.adult)
                drawGoose(canvas, p, path, fireX + w * 0.18f, ground - 9 * u, u * 1.1f, phaseT, -1f)
                if (dawn) for (k in 0 until 14) { val fx2 = l + (k * 61 % 100) / 100f * w; val fy2 = b - ((phaseT * 20 * u + k * 31 * u) % h); p.color = al(0xFFFFF2A0, 0.6f); canvas.drawCircle(fx2, fy2, 1.8f * u, p) }
            }
            Story.ART_SEAL -> {
                p.color = WHITE; p.shader = LinearGradient(0f, t, 0f, b, argb(0xFF141C24), argb(0xFF070B0A), Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                val focus = if (kind == 3) chapter else -1
                for (k in 0..2) {
                    val sx = l + w * (0.2f + k * 0.3f); val sy = t + h * 0.5f; val sr = minOf(w * 0.13f, h * 0.3f) * (if (k == focus) 1.25f else 1f)
                    val lit = when { focus < 0 -> 0.5f + 0.3f * sin(phaseT * 2f + k); k < focus -> 1f; k == focus -> 0.7f + 0.3f * sin(phaseT * 4f); else -> 0.15f }
                    val col = Story.SEAL[k]
                    p.color = WHITE; p.shader = RadialGradient(sx, sy, sr * 1.8f, intArrayOf(al(col, 0.45f * lit), al(col, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(sx, sy, sr * 1.8f, p); p.shader = null
                    p.color = argb(0xFF3A3A44); canvas.drawCircle(sx, sy, sr, p)
                    p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.color = mixc(argb(0xFF6A6A74), col, lit); canvas.drawCircle(sx, sy, sr * 0.85f, p); canvas.drawCircle(sx, sy, sr * 0.55f, p); p.style = Paint.Style.FILL
                    for (i in 0 until 6) { val a = i * PI.toFloat() / 3 + phaseT * 0.3f * (if (k % 2 == 0) 1 else -1); rune(canvas, p, path, i, sx + cos(a) * sr * 0.7f, sy + sin(a) * sr * 0.7f, sr * 0.1f, mixc(argb(0xFF6A6A74), col, lit), 1.6f * u) }
                    p.color = mixc(argb(0xFF4A4A54), col, lit); canvas.drawCircle(sx, sy, sr * 0.3f, p)
                }
            }
            Story.ART_GOOSE -> {
                p.color = WHITE; p.shader = RadialGradient(cx, t + h * 0.55f, w * 0.6f, intArrayOf(argb(0xFFFFF2C0), argb(0xFF2A3A44)), null, Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                for (k in 0 until 12) { val a = k * PI.toFloat() / 6 + phaseT * 0.2f; p.color = al(WHITE, 0.25f); path.reset(); path.moveTo(cx, t + h * 0.55f); path.lineTo(cx + cos(a - 0.08f) * w, t + h * 0.55f + sin(a - 0.08f) * w); path.lineTo(cx + cos(a + 0.08f) * w, t + h * 0.55f + sin(a + 0.08f) * w); path.close(); canvas.drawPath(path, p) }
                drawGoose(canvas, p, path, cx, t + h * 0.62f, u * 3.2f, phaseT, 1f, flying = sin(phaseT * 3f) > 0f)
                tp.typeface = Rune.title; tp.textSize = 26 * u; tp.color = argb(0xFF2A1A08); tp.textAlign = Paint.Align.CENTER
                if ((phaseT * 2f).toInt() % 2 == 0) canvas.drawText("HONK", cx + w * 0.28f, t + h * 0.25f, tp); tp.textAlign = Paint.Align.LEFT
            }
            Story.ART_MOSS -> {
                p.color = WHITE; p.shader = LinearGradient(0f, t, 0f, b, argb(0xFF2A2018), argb(0xFF0E0A08), Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                val ground = b - h * 0.14f
                p.color = WHITE; p.shader = RadialGradient(cx + w * 0.15f, ground, h * 0.7f, intArrayOf(al(0xFFFFB060, 0.35f), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx + w * 0.15f, ground, h * 0.7f, p); p.shader = null
                p.color = argb(0xFF3A2A1E); canvas.drawRect(l, ground, r, b, p)
                val oldTs = ts; ts = 34 * u; drawFlame(canvas, cx + w * 0.18f, ground, 0f, 1.3f); ts = oldTs
                drawTortoise(canvas, p, path, cx - w * 0.12f, ground, u * 2.4f, phaseT, true)
                drawGoose(canvas, p, path, cx + w * 0.38f, ground - 9 * u * 1.4f, u * 1.4f, phaseT, -1f)
            }
            Story.ART_BOSS -> {
                val ch = if (kind == 10) 3 else chapter.coerceIn(0, 2)
                p.color = WHITE; p.shader = RadialGradient(cx, t + h * 0.55f, w * 0.6f, intArrayOf(mixc(Story.STONE[ch], WHITE, 0.15f), argb(0xFF070B0A)), null, Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                artist.portrait(canvas, 20 + ch, cx, t + h * 0.6f, h * 0.32f, phaseT)
            }
            else -> {
                val ch = if (kind == 10) 3 else chapter.coerceIn(0, 3)
                p.color = WHITE; p.shader = RadialGradient(cx, t + h * 0.45f, w * 0.7f, intArrayOf(mixc(Story.STONE[ch], WHITE, 0.12f), argb(0xFF070B0A)), null, Shader.TileMode.CLAMP); canvas.drawRect(l, t, r, b, p); p.shader = null
                val col = Story.SEAL[ch]; val sr = h * 0.26f; val sy = t + h * 0.42f
                p.color = WHITE; p.shader = RadialGradient(cx, sy, sr * 1.8f, intArrayOf(al(col, 0.35f), al(col, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, sy, sr * 1.8f, p); p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * u; p.color = al(col, 0.8f); canvas.drawCircle(cx, sy, sr, p); canvas.drawCircle(cx, sy, sr * 0.7f, p); p.style = Paint.Style.FILL
                for (i in 0 until 6) { val a = i * PI.toFloat() / 3 + phaseT * 0.25f; rune(canvas, p, path, i, cx + cos(a) * sr * 0.85f, sy + sin(a) * sr * 0.85f, sr * 0.09f, col, 1.6f * u) }
                if (ch == 3) { for (sx in floatArrayOf(-1f, 1f)) { p.color = argb(0xFFFFB04A); canvas.drawOval(cx + sx * sr * 0.3f - 8 * u, sy - 3 * u, cx + sx * sr * 0.3f + 8 * u, sy + 3 * u, p) } }
                else { p.color = al(col, 0.8f); canvas.drawCircle(cx, sy, sr * 0.22f, p) }
            }
        }
    }

    /** Choose one of three pieces of gear: a card for each. */
    private fun drawPick(canvas: Canvas, w: Float, h: Float) {
        val keys = offers.filter { Relics.get(it) != null }
        browse(canvas, w, h, keys, "Choose one", "It's yours until the run ends.") { k, l, t, r, b ->
            button(canvas, l, t, r, b, "Take it", true) {
                val then = afterPick; afterPick = null; offers = emptyList(); phase = 1; phaseT = 0f; browseI = 0
                give(k); then?.invoke()
            }
        }
    }

    /** Where the first choice button is in [taps], in [browse]; and how many things it's showing. */
    private var choiceFrom = 0
    private var browseN = 1

    private fun menuNav(s: Float) {
        val menu = paused || phase == 0 || phase == 5 || phase == 6
        if (!menu) { navCool = 0f; return }
        val vy = if (abs(padY) > 0.5f) padY else hatY; val vx = if (abs(padX) > 0.5f) padX else hatX
        if (abs(vx) < 0.4f && abs(vy) < 0.4f) { navCool = 0f; return }
        if (navCool > 0f) { navCool -= s; return }
        navCool = 0.24f
        val browsing = (phase == 5 || phase == 6) && !paused
        if (browsing && abs(vx) > abs(vy)) { browseI = (browseI + (if (vx > 0f) 1 else -1) + browseN) % browseN; synth.play(Sounds.bell(Sounds.midi(84), 0.08f), 0.3f); return }
        val from = if (browsing) choiceFrom else 0
        val count = taps.size - from
        if (count <= 0) return
        val cur = if (menuSel < from) -1 else menuSel - from
        val step = if (vy > 0f || vx > 0f) 1 else -1
        menuSel = from + ((cur + step + count) % count).let { if (cur < 0 && step < 0) count - 1 else it }
    }

    /** Which ware or gift is showing, in [browse]. */
    private var browseI = 0
    private var menuSel = -1
    private var navCool = 0f

    /** Shows [keys] one at a time, like a shopkeeper holding each up: a big picture of it, arrows either side,
     *  and a box underneath with its name and what it does. [choices] draws the buttons into the space it's given. */
    private fun browse(canvas: Canvas, w: Float, h: Float, keys: List<String>, title: String, sub: String, choices: (String, Float, Float, Float, Float) -> Unit) {
        p.color = al(0xFF000000, 0.35f); canvas.drawRect(0f, 0f, w, h, p)
        if (keys.isEmpty()) return
        browseI = browseI.coerceIn(0, keys.size - 1)
        val k = keys[browseI]
        val sideways = w > h
        tp.typeface = Rune.title; tp.textSize = 20 * d; tp.textAlign = Paint.Align.CENTER
        tp.color = al(0xFF000000, 0.6f); canvas.drawText(title, w / 2 + 1.5f * d, 34.5f * d, tp)
        tp.color = GOLD; canvas.drawText(title, w / 2, 33 * d, tp)
        tp.typeface = Rune.mid; tp.textSize = 12 * d; tp.color = argb(0xFFF4F2EC); canvas.drawText(sub, w / 2, 51 * d, tp); tp.textAlign = Paint.Align.LEFT
        // the thing itself, turning slowly on a glow
        val boxH = 128 * d
        val bw = minOf(w - 24 * d, 520 * d); val bl = (w - bw) / 2; val bt = h - boxH - (if (sideways) 10 * d else 20 * d)
        val cx = w / 2; val cy = (58 * d + bt) / 2
        val ir = minOf((bt - 70 * d) * 0.36f, 64 * d)
        p.color = WHITE; p.shader = RadialGradient(cx, cy, ir * 2f, intArrayOf(al(Relics.get(k)?.color ?: HEART, 0.45f), al(0xFF000000, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, cy, ir * 2f, p); p.shader = null
        for (i in 0..3) { val a = phaseT * 1.2f + i * 1.57f; sparkle(canvas, p, path, cx + cos(a) * ir * 1.35f, cy + sin(a) * ir * 0.5f, 5 * d, al(GOLD_LT, 0.8f)) }
        canvas.save(); canvas.translate(cx, cy + sin(phaseT * 2f) * 4 * d); val turn = cos(phaseT * 0.9f); canvas.scale(if (kotlin.math.abs(turn) < 0.25f) (if (turn < 0f) -0.25f else 0.25f) else turn, 1f)
        wareIcon(canvas, k, 0f, 0f, ir)
        canvas.restore()
        // arrows, and dots for how many there are
        if (keys.size > 1) {
            for (dir in intArrayOf(-1, 1)) {
                val ax = cx + dir * (ir * 2.2f + 26 * d); val ay = cy
                path.reset(); path.moveTo(ax + dir * 10 * d, ay); path.lineTo(ax - dir * 6 * d, ay - 12 * d); path.lineTo(ax - dir * 6 * d, ay + 12 * d); path.close()
                p.color = al(GOLD_LT, 0.9f); canvas.drawPath(path, p)
                tapAt(RectF(ax - 28 * d, ay - 34 * d, ax + 28 * d, ay + 34 * d)) { browseI = (browseI + dir + keys.size) % keys.size; synth.play(Sounds.bell(Sounds.midi(84), 0.08f), 0.3f) }
            }
            for (i in keys.indices) { p.color = if (i == browseI) GOLD_LT else al(WHITE, 0.3f); canvas.drawCircle(cx + (i - (keys.size - 1) / 2f) * 12 * d, bt - 12 * d, 3.2f * d, p) }
        }
        // the box: name, what it does, and the choices
        textBox(canvas, p, tp, "", 0, bl, bt, bl + bw, bt + boxH, d, -1f)
        val name = if (k == "potion") "Red Potion" else Relics.get(k)?.name ?: k
        val text = if (k == "potion") "Heals you all the way." else Relics.get(k)?.text ?: ""
        tp.typeface = Rune.title; tp.textSize = 16 * d; tp.color = argb(0xFFFF7A6A); canvas.drawText(name, bl + 16 * d, bt + 26 * d, tp)
        tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); tp.textSize = 13 * d; tp.color = argb(0xFFF4F2EC)
        val lay = textLayout(text, TextPaint(tp), bw - 32 * d, false)
        canvas.save(); canvas.translate(bl + 16 * d, bt + 36 * d); lay.draw(canvas); canvas.restore()
        tp.typeface = Typeface.DEFAULT
        browseN = keys.size
        choiceFrom = taps.size
        choices(k, bl + 16 * d, bt + boxH - 46 * d, bl + bw - 16 * d, bt + boxH - 12 * d)
    }

    /** The picture of a ware: gear from its relic drawing, the potion as a little red bottle. */
    private fun wareIcon(canvas: Canvas, key: String, x: Float, y: Float, r: Float) {
        if (key == "potion") {
            val u = r / 20f
            path.reset(); path.addOval(x - 14 * u, y - 8 * u, x + 14 * u, y + 18 * u, Path.Direction.CW); inked(canvas, p, path, HEART, 1.4f * d)
            p.color = argb(0xFF8A5A2E); canvas.drawRect(x - 5 * u, y - 18 * u, x + 5 * u, y - 7 * u, p)
            p.color = al(WHITE, 0.5f); canvas.drawOval(x - 9 * u, y - 3 * u, x - 3 * u, y + 6 * u, p)
        } else drawRelic(canvas, p, path, key, x, y, r, phaseT)
    }

    private fun card(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, key: String, name: String, text: String, price: String?, dim: Boolean = false) {
        val panel = SongPanel(d, if (dim) argb(0xFF101A16) else argb(0xFF162720), 6f)
        panel.setBounds(l.toInt(), t.toInt(), r.toInt(), b.toInt()); panel.draw(canvas)
        val ix = l + 44 * d; val iy = (t + b) / 2
        p.color = al(Relics.get(key)?.color ?: GOLD, 0.18f); canvas.drawCircle(ix, iy, 28 * d, p)
        if (key == "potion") {
            path.reset(); path.addOval(ix - 14 * d, iy - 8 * d, ix + 14 * d, iy + 18 * d, Path.Direction.CW); inked(canvas, p, path, HEART, 1.4f * d)
            p.color = argb(0xFF8A5A2E); canvas.drawRect(ix - 5 * d, iy - 18 * d, ix + 5 * d, iy - 7 * d, p)
            p.color = al(WHITE, 0.5f); canvas.drawOval(ix - 9 * d, iy - 3 * d, ix - 3 * d, iy + 6 * d, p)
        } else drawRelic(canvas, p, path, key, ix, iy, 20 * d, phaseT)
        tp.typeface = Rune.title; tp.textSize = 15 * d; tp.color = if (dim) SUBT else GOLD_LT
        canvas.drawText(name, l + 84 * d, t + 30 * d, tp)
        if (price != null) { tp.textAlign = Paint.Align.RIGHT; tp.color = if (dim) SUBT else argb(0xFF7FE0A0); canvas.drawText(price, r - 16 * d, t + 30 * d, tp); tp.textAlign = Paint.Align.LEFT }
        tp.typeface = Typeface.DEFAULT; tp.textSize = 12.5f * d; tp.color = if (dim) al(TEXT, 0.5f) else TEXT
        val lay = textLayout(text, TextPaint(tp), r - l - 100 * d, false)
        canvas.save(); canvas.translate(l + 84 * d, t + 40 * d); lay.draw(canvas); canvas.restore()
    }

    /** Mossback's cart: he holds each ware up in turn. Buy it, or look at the next, or leave. */
    private fun drawStall(canvas: Canvas, w: Float, h: Float) {
        val keys = stall.filter { Relics.get(it) != null } + "potion"
        val wallet = Purse.get(context)
        val mossSays = msg.startsWith("Mossback") && phaseT - msgT < 3f
        browse(canvas, w, h, keys, "Mossback's Cart", if (mossSays) msg else "You have $wallet glimmers") { k, l, t, r, b ->
            val mid = (l + r) / 2
            val gone = if (k == "potion") potionSold else k in sold
            val cost = if (k == "potion") 30 else price(k)
            when {
                gone -> button(canvas, l, t, mid - 5 * d, b, "Sold", false) {}
                k == "potion" && hp >= maxHp -> button(canvas, l, t, mid - 5 * d, b, "You're well", false) {}
                else -> button(canvas, l, t, mid - 5 * d, b, "Buy · $cost ◆", true) {
                    if (k == "potion") { if (Purse.spend(context, 30)) { potionSold = true; hp = maxHp; synth.play(Sounds.bell(Sounds.midi(88), 0.5f), 0.5f); msg = "Mossback: Drink up."; msgT = phaseT } else broke() }
                    else buy(k)
                }
            }
            button(canvas, mid + 5 * d, t, r, b, "Leave", false) { phase = 1; phaseT = 0f; browseI = 0; menuSel = -1; syncMusic() }
        }
    }

    private fun buy(k: String) {
        if (Purse.spend(context, price(k))) { sold.add(k); give(k); msg = "Mossback: A fine choice."; msgT = phaseT }
        else broke()
    }

    private fun broke() { msg = listOf("Mossback: A little short. The shrine pays, I hear.", "Mossback: Not quite enough. Come back richer.").random(); msgT = phaseT; synth.play(Sounds.pop, 0.4f) }

    /** A creature on its own, for the bestiary: [size] stands in for a tile. */
    internal fun portrait(canvas: Canvas, kind: Int, cx: Float, cy: Float, size: Float, clock: Float) {
        ts = size; ox = 0f; oy = 0f; phaseT = clock; room = 1
        hx = cx / size + 2f; hy = cy / size + 3f
        val f = Foe(kind, cx / size, cy / size).apply { t = clock; state = if (kind == 12 || kind == 22) 1 else 0; hp = 1; maxHp = 1 }
        drawFoe(canvas, f)
    }

    private companion object {
        const val COLS = 11
        const val ROWS = 9
        /** How long a forge vent takes to go round: quiet, a warning glow, then fire. */
        const val VENT = 3.2f
        /** Room names, by chapter. */
        val ROOM_ADJ = arrayOf(listOf("Dripping", "Sunken", "Flooded", "Drowned", "Echoing", "Hollow", "Misty", "Glimmering"),
            listOf("Scorched", "Smoking", "Ashen", "Glowing", "Cinder", "Molten", "Sooty", "Ringing"),
            listOf("Overgrown", "Tangled", "Mossy", "Thorny", "Crooked", "Forgotten", "Rooted", "Blooming"))
        val ROOM_NOUN = listOf("Hall", "Stair", "Chamber", "Vault", "Gallery", "Cellar", "Passage", "Crypt", "Court", "Well", "Landing", "Undercroft")
        /** How each chapter's tune is shifted, in semitones. */
        val SHIFT = intArrayOf(0, -2, 3, -5)
        val YELLOW_STAR = 0xFFFFE07A.toInt()
        /** The altar's six rune stones, in a ring around the middle of the room (column, row), one per note. */
        val ALTAR = arrayOf(intArrayOf(3, 4), intArrayOf(4, 3), intArrayOf(6, 3), intArrayOf(7, 4), intArrayOf(6, 5), intArrayOf(4, 5))
    }
}

/** The Shrine while it has the whole screen: there's only ever one. */
internal object ShrineHost {
    var game: Shrine? = null
    var cutout = 0
}

/** Lifts the game out of the page to fill the screen (free to turn sideways, the bars hidden), or puts it back. */
internal fun MainActivity.shrineFull(game: Shrine, on: Boolean) {
    val decor = window.decorView as android.view.ViewGroup
    if (on) {
        if (ShrineHost.game === game) return
        (game.parent as? android.view.ViewGroup)?.removeView(game)
        decor.addView(game, FrameLayout.LayoutParams(-1, -1))
        ShrineHost.game = game
        game.full = true
        val attrs = window.attributes
        ShrineHost.cutout = attrs.layoutInDisplayCutoutMode
        attrs.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        window.attributes = attrs
        window.insetsController?.let { it.hide(android.view.WindowInsets.Type.systemBars()); it.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        game.keepScreenOn = true
        game.isFocusable = true; game.isFocusableInTouchMode = true; game.requestFocus()
    } else {
        if (ShrineHost.game !== game) return
        decor.removeView(game)
        ShrineHost.game = null
        game.full = false; game.keepScreenOn = false
        val attrs = window.attributes
        attrs.layoutInDisplayCutoutMode = ShrineHost.cutout
        window.attributes = attrs
        window.insetsController?.show(android.view.WindowInsets.Type.systemBars())
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        render()
    }
}

internal fun MainActivity.shrineScreen() {
    val lp = getSharedPreferences("looks", Context.MODE_PRIVATE)
    // the game is fullscreen (the page is only being redrawn behind it, after a turn of the phone)
    if (ShrineHost.game != null) { content.addView(caption("The Shrine is open."), lpm(0, 24)); return }
    val game = Shrine(this)
    game.best = lp.getInt("shrine_best", 0)
    game.musicOn = lp.getBoolean("shrine_music", true)
    game.view3d = lp.getBoolean("shrine_3d", true)
    game.rumbleOn = lp.getBoolean("shrine_rumble", true)
    game.onFullscreen = { on -> game.post { shrineFull(game, on) } }
    game.onSettings = { lp.edit().putBoolean("shrine_music", game.musicOn).putBoolean("shrine_3d", game.view3d).putBoolean("shrine_rumble", game.rumbleOn).apply() }
    game.kit = lp.getString("song_kit", null)?.takeIf { it in Relics.KIT && Gear.has(it) }
    game.onKey = { achieve("shrine_key") }
    game.onPuzzle = { achieve("shrine_puzzle") }
    game.onSpin = { achieve("shrine_spin") }
    game.onBoss = { kind, clean ->
        achieve("shrine_boss")
        when (kind) { 20 -> achieve("shrine_warden"); 21 -> achieve("shrine_smith"); 22 -> achieve("shrine_thorn") }
        if (clean && kind in 20..23) achieve("shrine_untouched")
    }
    game.onHeart = { achieve("shrine_heart") }
    game.onGear = { n -> if (n >= 5) achieve("shrine_relic5") }
    game.onWin = { _, goose -> achieve("shrine_wolf"); if (goose) achieve("shrine_goose") }
    game.onRoom = { n -> if (n >= 15) achieve("shrine_deep"); if (n > lp.getInt("shrine_best", 0)) lp.edit().putInt("shrine_best", n).apply() }
    game.onDark = { Tally.bump(this, "dark"); achieve("shrine_dark") }
    game.onIce = { Tally.bump(this, "ice"); achieve("shrine_ice") }
    game.onAltar = { Tally.bump(this, "altars"); achieve("shrine_altar") }
    game.onOver = { if (Beasts.counts(this).size >= Beasts.ALL.size) achieve("song_beasts"); if (Purse.get(this) >= 500) achieve("song_rich") }
    content.addView(game, lin(-1, dp(600)).apply { setMargins(0, 0, 0, dp(12)) })
    val r = row()
    val music = Btn(this, if (game.musicOn) "Music: on" else "Music: off", Btn.QUIET)
    music.tap {
        game.musicOn = !game.musicOn
        lp.edit().putBoolean("shrine_music", game.musicOn).apply()
        music.setLabel(if (game.musicOn) "Music: on" else "Music: off")
    }
    r.addView(music, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    val view = Btn(this, if (game.view3d) "View: 3D" else "View: flat", Btn.QUIET)
    view.tap {
        game.view3d = !game.view3d
        lp.edit().putBoolean("shrine_3d", game.view3d).apply()
        view.setLabel(if (game.view3d) "View: 3D" else "View: flat")
    }
    r.addView(view, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    val go = Btn(this, "New run", Btn.PRIMARY).tap { game.start(false) }
    game.onStart = { achieve("shrine_first") }
    r.addView(go, lin(0, -2, 1f))
    content.addView(r, lpm(0, 14))
    // one piece of Mossback's gear to bring down with you
    content.addView(label("bring one thing"), lpm(4, 8))
    val owned = Relics.KIT.filter { Gear.has(it) }
    if (owned.isEmpty()) content.addView(caption("Mossback's cart sells a sword, boots, a shield, a lantern, a boomerang and a jar of fireflies. Buy one and you can bring it into the shrine at the start of every run."), lpm(4, 16))
    else {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun fill() {
            box.removeAllViews()
            val opts: List<String?> = listOf<String?>(null) + owned
            for (i in opts.indices step 2) {
                val line = row()
                for (j in 0..1) {
                    val k = opts.getOrNull(i + j)
                    if (i + j >= opts.size) { line.addView(View(this), lin(0, 1, 1f).apply { setMargins(if (j == 0) 0 else dp(6), 0, 0, 0) }); continue }
                    val on = k == game.kit
                    line.addView(Btn(this, if (k == null) "Nothing" else Relics.get(k)?.name ?: k, if (on) Btn.PRIMARY else Btn.QUIET, height = 44).tap {
                        game.kit = k
                        lp.edit().apply { if (k == null) remove("song_kit") else putString("song_kit", k) }.apply()
                        fill(); game.invalidate()
                    }, lin(0, -2, 1f).apply { setMargins(if (j == 0) 0 else dp(6), 0, 0, 0) })
                }
                box.addView(line, lpm(0, 6))
            }
        }
        fill()
        content.addView(box, lpm(0, 8))
        content.addView(caption("It comes with you on a new run. Everything else you find on the way down."), lpm(4, 16))
    }
    content.addView(caption("A run fills the screen: turn your phone sideways for the best view. Stick on the left; on the right, sword (tap to swing, hold for a spin), jump or roll, your item, and shield. Out in the valley, drag the right side to look around, and double-tap it to put the camera behind you. A controller works too: A jumps, B swings, Y uses your item, the shoulders guard, Start pauses. Your run is saved at every door and in the valley, so you can leave and pick it up again. Glimmers are banked straight away, even if you fall."), lpm(0, 24))
}

// =================================================================== the road: one page, three places

object Road {
    var section = 0
    private val ADJ = listOf("Mossy", "Dripping", "Quiet", "Sunken", "Forgotten", "Echoing", "Crooked", "Dusty", "Flooded", "Hollow", "Glimmering", "Narrow")
    private val NOUN = listOf("Hall", "Stair", "Chamber", "Vault", "Gallery", "Cellar", "Passage", "Crypt", "Court", "Well", "Landing", "Undercroft")
    fun roomName(r: java.util.Random): String = "The ${ADJ[r.nextInt(ADJ.size)]} ${NOUN[r.nextInt(NOUN.size)]}"
    val NAMES = listOf("the shrine", "ocarina", "curiosities", "the pond", "mossback", "bestiary", "adventure log")
    fun page(): Pair<String, String> = when (section) {
        1 -> "ocarina" to "six stones, six songs. some of them change the world."
        2 -> "curiosities" to "everything the chest has given you"
        3 -> "the pond" to "cast a line. see what's down there."
        4 -> "mossback's cart" to "fine wares, only slightly used"
        5 -> "bestiary" to "everything you've met in the shrine"
        6 -> "adventure log" to "quests, glimmers, and your rank"
        else -> "the shrine" to "three seals, and a wolf beneath them"
    }
}

internal fun MainActivity.songRoad() {
    val strip = chipRow(Road.NAMES.mapIndexed { i, n -> chip(n, Road.section == i) { Road.section = i; render() } })
    content.addView(strip, lpm(0, 12))
    // keep the chosen place in view
    (strip as? android.widget.HorizontalScrollView)?.let { hs -> hs.post { val inner = hs.getChildAt(0) as? android.view.ViewGroup; inner?.getChildAt(Road.section)?.let { c -> hs.scrollTo(maxOf(0, c.left - dp(24)), 0) } } }
    when (Road.section) { 1 -> ocarinaPage(); 2 -> curiositiesPage(); 3 -> pondPage(); 4 -> shopPage(); 5 -> bestiaryPage(); 6 -> questsPage(); else -> shrineScreen() }
}

/** The theme's little fanfares, played outside any scene: opening a card, saving, finishing a quest. All written for this app. */
object Jingle {
    private var synth: Synth? = null
    private fun play(buf: FloatArray, gain: Float) { val s = synth ?: Synth().also { synth = it }; s.start(); s.play(buf, gain) }
    /** A card opening: four quick ocarina notes going up, then a bright bell chord. */
    private val open: FloatArray by lazy {
        val run = listOf(0, 1, 2, 4).map { Wind.tone(Wind.NOTES[it], 0.24f) to 0.7f }
        val chord = FloatArray((Synth.RATE * 1.4f).toInt())
        for (m in intArrayOf(84, 88, 91)) { val x = Sounds.bell(Sounds.midi(m), 1.4f); for (i in chord.indices) if (i < x.size) chord[i] += x[i] * 0.3f }
        Wind.seq(run + listOf(chord to 1f), 0.09f)
    }
    /** Saved: a soft two-note chime, high then lower. */
    private val save: FloatArray by lazy { Wind.seq(listOf(Sounds.bell(Sounds.midi(88), 0.7f) to 0.45f, Sounds.bell(Sounds.midi(84), 1f) to 0.45f), 0.16f) }
    /** A quest done: a short climb on the ocarina that lands on the high note. */
    private val quest: FloatArray by lazy { Wind.seq(listOf(2, 3, 5, 4, 5).map { Wind.tone(Wind.NOTES[it], if (it == 5) 0.6f else 0.2f) to 0.6f }, 0.1f) }
    fun unlock(ctx: Context) = play(open, 0.6f)
    fun saved(ctx: Context) = play(save, 0.45f)
    fun quest(ctx: Context) = play(quest, 0.5f)
    /** A sale at Mossback's: the chest's little "that worked" figure. */
    fun coin(ctx: Context) = play(Wind.solved, 0.5f)
}

/** The drawing kit and sounds, shared with Ocarina's other files (Trail.kt and Pond.kt). */
internal object SongKit {
    fun gooseAt(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float) = drawGoose(canvas, p, path, x, y, u, t, 1f)
    private val kitPath = Path()
    fun inkedPath(canvas: Canvas, p: Paint, path: Path, fill: Int, sw: Float) = inked(canvas, p, path, fill, sw)
    fun box(canvas: Canvas, p: Paint, tp: TextPaint, text: String, shown: Int, l: Float, t: Float, r: Float, b: Float, d: Float, clock: Float) = textBox(canvas, p, tp, text, shown, l, t, r, b, d, clock)
    fun heartAt(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, fill: Float, d: Float) = heart(canvas, p, path, cx, cy, r, fill, d)
    fun gemAt(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, r: Float, color: Int) = gem(canvas, p, path, cx, cy, r, color)
    fun sparkleAt(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, r: Float, color: Int) = sparkle(canvas, p, path, x, y, r, color)
    fun runeAt(canvas: Canvas, p: Paint, path: Path, k: Int, cx: Float, cy: Float, r: Float, color: Int, sw: Float) = rune(canvas, p, path, k, cx, cy, r, color, sw)
    fun wisp(canvas: Canvas, p: Paint, x: Float, y: Float, s: Float, t: Float, bright: Float = 1f) = drawWisp(canvas, p, x, y, s, t, bright)
    fun wanderer(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, pose: Int, flip: Float = 1f) = drawWanderer(canvas, p, path, x, y, u, t, pose, Sky.adult, flip)
    fun hatAt(canvas: Canvas, p: Paint, path: Path, kind: Int, u: Float, sw: Float) = drawHat(canvas, p, path, kind, u, sw)
    fun land(w: Int, h: Int, d: Float, ph: Int, horizon: Float, seed: Long, trees: Boolean, season: Int = Seasons.now()) = landscape(w, h, d, ph, horizon, seed, trees, true, season)
    fun snow(canvas: Canvas, p: Paint, w: Float, h: Float, t: Float, d: Float, n: Int) = seasonFall(canvas, p, kitPath, w, h, t, d, n)
    fun tone(k: Int, sec: Float): FloatArray = Wind.tone(Wind.NOTES[k.coerceIn(0, 5)], sec)
    fun seq(parts: List<Pair<FloatArray, Float>>, step: Float) = Wind.seq(parts, step)
    val solved: FloatArray get() = Wind.solved
    val treasure: FloatArray get() = Wind.treasure
    val swish: FloatArray get() = Wind.swish
    val crunch: FloatArray get() = Wind.crunch
}

/** The home-screen widget's picture for this theme: camp at the real time of day and season, the fire going. */
internal fun songWidgetScene(c: Canvas, w: Float, h: Float, d: Float) {
    if (w < 20f || h < 20f) return
    val p = Paint(Paint.ANTI_ALIAS_FLAG); val path = Path()
    val ph = Sky.phase(); val season = Seasons.now()
    val bm = landscape(w.toInt(), h.toInt(), d * 0.6f, ph, h * 0.5f, 7L, true, true, season)
    c.save(); path.addRoundRect(0f, 0f, w, h, 10 * d, 10 * d, Path.Direction.CW); c.clipPath(path)
    c.drawBitmap(bm, 0f, 0f, null)
    val u = h / 120f
    val ground = h * 0.84f; val fx = w * 0.66f
    val dark = ph == Sky.NIGHT || ph == Sky.DUSK
    p.shader = RadialGradient(fx, ground - 8 * u, 70 * u, intArrayOf(al(0xFFFFB060, if (dark) 0.5f else 0.25f), al(0xFFFF8A3A, 0f)), null, Shader.TileMode.CLAMP); c.drawCircle(fx, ground - 8 * u, 70 * u, p); p.shader = null
    drawWanderer(c, p, path, w * 0.36f, ground - 10 * u, u * 1.25f, 1f, 1, Sky.adult)
    p.color = argb(0xFF5A3A22)
    c.save(); c.rotate(18f, fx, ground); c.drawRoundRect(fx - 14 * u, ground - 2.5f * u, fx + 14 * u, ground + 2.5f * u, 2 * u, 2 * u, p); c.restore()
    c.save(); c.rotate(-18f, fx, ground); c.drawRoundRect(fx - 14 * u, ground - 2.5f * u, fx + 14 * u, ground + 2.5f * u, 2 * u, 2 * u, p); c.restore()
    for ((k, col) in intArrayOf(argb(0xFFFF6A2A), argb(0xFFFFA23A), argb(0xFFFFE07A)).withIndex()) {
        val fh = (26 - k * 7) * u; val fw = (11 - k * 3) * u
        path.reset(); path.moveTo(fx - fw, ground - 2 * u); path.lineTo(fx - fw * 0.4f, ground - fh * 0.6f); path.lineTo(fx + 2 * u, ground - fh); path.lineTo(fx + fw * 0.4f, ground - fh * 0.55f); path.lineTo(fx + fw, ground - 2 * u); path.close()
        p.color = col; c.drawPath(path, p)
    }
    drawWisp(c, p, w * 0.55f, h * 0.36f, u * 0.9f, 2f)
    seasonFall(c, p, path, w, h, 3f, d, 24, season)
    c.restore()
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.color = GOLD; c.drawRoundRect(0.7f * d, 0.7f * d, w - 0.7f * d, h - 0.7f * d, 10 * d, 10 * d, p); p.style = Paint.Style.FILL
}

internal fun songLook() = Look(
    logo = R.drawable.ic_songcat, pin = R.drawable.ic_star_badge, saveAch = "song_save",
    heroDp = 270, hero = { a -> CampScene(a).apply { onWisp = { a.achieve("song_wisp") }; onHonk = { a.achieve("honk") } } },
    meterDp = 24, meter = { x, f, _ -> MagicMeter(x, f) },
    backdrop = { WispDrift(it) },
    root = { Twilight(it.resources.displayMetrics.density) },
    head = Rune.title, tag = Rune.mid,
    strip = { a -> WanderBy(a).apply { onTap = { a.achieve("song_strip") } } },
    panel = { ctx, color, r -> SongPanel(ctx.resources.displayMetrics.density, color, r.toFloat()) },
    pill = Pill("The Shrine", R.drawable.ic_songcat) { Road.section = 0; it.openLookPage() },
    page = Page("the shrine", "", dyn = { Road.page() }) { it.songRoad() },
    header = { a, t, right -> a.songHeader(t, right) },
    tabBar = { a -> a.songTabs() },
    home = { a -> a.songHome() },
    noteCard = { a, n -> a.questNote(n) },
    onUnlock = { a -> Rewards.unlocked(a) },
    onSave = { a -> Rewards.saved(a) },
    helloAt = { Sky.phase() },
    hello = listOf("Morning on the road. The field is waking up.", "The sun's high. Good day for a quest.", "Dusk. The fire's lit. One more entry before dark.", "Night. The wisp is keeping watch."),
    say = mapOf("HOME_TITLE" to "Hold a card to the back of your phone.", "SAVED" to "Written in the journal.", "SAVED_SUB" to "Your notes are safe on the card. The wisp is pleased.",
        "WRONG_PASSWORD" to "The seal holds. Wrong password.", "WIPED" to "The card is blank again. A new journey.", "PINNED" to "Main quests",
        "EMPTY_TITLE" to "An empty journal. Every journey starts here.", "EMPTY_SUB" to "Tap + to write your first quest.", "SEARCH_NONE" to "No “%s” on the map.",
        "SEARCH_HINT" to "Search the map", "ACHIEVEMENT" to "Achievement found: %s", "SETUP_TITLE" to "A new card. Let's mark it as yours.",
        "LOCKED_TITLE" to "Sealed", "SAVE_PREPARING" to "Sharpening the quill…", "SAVE_WRITING" to "Writing it down… hold steady",
        "BACKED_UP" to "Copied into the back of the journal.", "BURNED" to "The scroll crumbles. Save to clear it from the card.",
        "ROOM_TIGHT" to "Your magic is nearly spent: %d%% full · about %d words left", "REPLAY_TOUR" to "Hear the old tale again (the tutorial)",
        "WIDGET_AWAKE" to "On the road", "WIDGET_SLEEPY" to "Resting by the fire", "WIDGET_HAPPY" to "Quest complete", "WIDGET_BORED" to "The wisp misses you"),
    titles = mapOf("hello" to "The Journey Begins", "first_save" to "First Entry", "saves_10" to "Seasoned Traveller", "saves_100" to "Keeper of the Journal",
        "night_owl" to "Night Watch", "early_bird" to "First Light", "streak_7" to "A Week on the Road", "pet_1" to "A Faithful Companion",
        "pet_25" to "Old Friends", "named" to "A Name on the Map", "backup" to "Copied by Candlelight", "wiped" to "A Fresh Page", "full" to "Out of Magic",
        "burned" to "Ashes to Ashes", "perfect" to "Flawless Quest", "themes" to "Seen Every Land", "who" to "A Stranger's Scroll", "adopt" to "A Companion Joins", "well_fed" to "Supper by the Fire")
)
