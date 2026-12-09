package dev.ethan.notecard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Ocarina, part three: the pond by camp. Hold to wind up a cast and let go; wait for a bite (not a
 * nibble); tap to hook it; then hold to reel and let go when the line's too tight. What bites depends
 * on the season, the time of day, the rain, and your rod. Every fish here is made up.
 */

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
private val TEXT = argb(0xFFF3ECD3)
private val SUBT = argb(0xFFCFC6A6)
private val WHITE = argb(0xFFFFFFFF)
private val GLIM = argb(0xFF5FD38A)

// =================================================================== the fish

/** What lives in the pond, and when it bites. */
object Fish {
    const val JUNK = -1
    const val COMMON = 0
    const val UNCOMMON = 1
    const val RARE = 2
    const val LEGEND = 3
    /** Times of day, as bits: dawn, day, dusk, night (in [Sky]'s order). */
    const val ANY = 15
    val RARITY = mapOf(JUNK to "junk", COMMON to "common", UNCOMMON to "uncommon", RARE to "rare", LEGEND to "legendary")

    class Kind(
        val name: String, val text: String, val rarity: Int, val times: Int, val season: Int,
        val min: Int, val max: Int, val color: Int, val color2: Int, val shape: Int, val strength: Float, val glim: Int, val hint: String
    )

    val ALL = listOf(
        Kind("Pebble Minnow", "Tiny, quick, everywhere. The pond's way of saying hello.", COMMON, ANY, -1, 4, 9, argb(0xFFB8C4C8), argb(0xFF6A7A82), 0, 0.3f, 1, "Anywhere, any time."),
        Kind("Reed Perch", "Hides in the reeds and pretends it doesn't.", COMMON, 3, -1, 12, 28, argb(0xFFB8B860), argb(0xFF5A6A2A), 1, 0.5f, 2, "In the morning and the day."),
        Kind("Moss Carp", "Slow, round, and very pleased with itself.", COMMON, ANY, -1, 20, 55, argb(0xFF8A9A5A), argb(0xFF4A5A2E), 2, 0.7f, 3, "Anywhere, any time."),
        Kind("Lantern Fish", "Carries its own little light. Brave, for a fish.", UNCOMMON, 12, -1, 10, 22, argb(0xFF2E3A6A), argb(0xFF141A3A), 3, 0.6f, 6, "At dusk and at night."),
        Kind("Dawn Trout", "Only comes up when the sky goes pink.", UNCOMMON, 1, -1, 25, 50, argb(0xFFF2B8B0), argb(0xFF8A7A8A), 4, 0.8f, 8, "Only at dawn. A song could help."),
        Kind("Ember Koi", "Orange as the last of the sunset.", UNCOMMON, 4, -1, 30, 60, argb(0xFFF4EEE4), argb(0xFFE86A2A), 5, 0.8f, 8, "Only at dusk."),
        Kind("Frostfin", "Its fins are cold to the touch. Even in your paws.", UNCOMMON, ANY, Seasons.WINTER, 15, 35, argb(0xFFCDE6F2), argb(0xFF6A9AB8), 6, 0.7f, 7, "Only in winter."),
        Kind("Blossom Dace", "Smells faintly of flowers. Fish shouldn't. It does.", UNCOMMON, ANY, Seasons.SPRING, 10, 20, argb(0xFFF6C8D8), argb(0xFFB86A8A), 1, 0.5f, 7, "Only in spring."),
        Kind("Sunscale Bass", "Basks near the top on hot afternoons.", UNCOMMON, 2, Seasons.SUMMER, 30, 55, argb(0xFFE8C860), argb(0xFF8A6A2A), 2, 0.9f, 7, "Summer days."),
        Kind("Russet Pike", "Long, toothy, the colour of fallen leaves.", UNCOMMON, ANY, Seasons.FALL, 50, 90, argb(0xFFC8743A), argb(0xFF6A3A1A), 7, 1f, 9, "Only in autumn."),
        Kind("Old Boot", "Someone's. Not yours. Mossback will take it off your paws.", JUNK, ANY, -1, 26, 30, argb(0xFF7A5230), argb(0xFF4A2E1A), 8, 0.4f, 2, "It's a boot."),
        Kind("Moonwhisker Catfish", "Whiskers like silver thread. Wiser than it looks.", RARE, 8, -1, 40, 80, argb(0xFF6A7078), argb(0xFF2E3238), 9, 1.1f, 15, "Rare. Only at night."),
        Kind("Glimmerfin", "Covered in tiny glimmers. Loves the rain.", RARE, ANY, -1, 15, 30, argb(0xFF5FD38A), argb(0xFF2A7A5A), 10, 0.8f, 20, "Rare. More of them in the rain."),
        Kind("The Pond Elder", "Older than the camp, the road, and Mossback. It let you win. Probably.", LEGEND, 8, -1, 140, 190, argb(0xFF6A7A62), argb(0xFF2E3A2A), 11, 1.35f, 60, "Something very old. Only at night, and only for a starglass rod."))
    val ELDER = ALL.indexOfFirst { it.rarity == LEGEND }

    fun fits(k: Kind, season: Int, phase: Int) = (k.times and (1 shl phase)) != 0 && (k.season == -1 || k.season == season)

    /** How likely each fish is right now (0 when it can't bite at all). */
    fun weights(season: Int, phase: Int, rain: Boolean, starRod: Boolean): FloatArray = FloatArray(ALL.size) { i ->
        val k = ALL[i]
        if (!fits(k, season, phase)) 0f else when (k.rarity) {
            JUNK -> 1.2f
            COMMON -> 10f
            UNCOMMON -> 4f
            RARE -> 1f * (if (rain) 3f else 1f) * (if (starRod) 2f else 1f)
            else -> if (starRod) 0.5f else 0f
        }
    }

    fun roll(r: java.util.Random, season: Int, phase: Int, rain: Boolean, starRod: Boolean): Int {
        val w = weights(season, phase, rain, starRod)
        var x = r.nextFloat() * w.sum()
        for (i in w.indices) { x -= w[i]; if (x <= 0f && w[i] > 0f) return i }
        return 0
    }

    /** A size in tenths of a centimetre: mostly smallish, now and then a big one. */
    fun size(k: Kind, r: java.util.Random): Int = ((k.min + (k.max - k.min) * Math.pow(r.nextDouble(), 1.7).toFloat()) * 10).toInt()

    /** Glimmers for a catch: more for a bigger one. */
    fun worth(k: Kind, tenths: Int): Int {
        val f = ((tenths / 10f - k.min) / maxOf(1, k.max - k.min)).coerceIn(0f, 1f)
        return maxOf(1, (k.glim * (0.8f + 0.5f * f)).toInt())
    }
}

/** What you've caught: how many of each, and the biggest. */
object Fishlog {
    fun all(ctx: Context): Map<Int, Pair<Int, Int>> = (songPrefs(ctx).getString("song_fish", "") ?: "").split(',').mapNotNull { e ->
        val a = e.split('=', ':'); val k = a.getOrNull(0)?.toIntOrNull(); val n = a.getOrNull(1)?.toIntOrNull(); val b = a.getOrNull(2)?.toIntOrNull()
        if (k != null && n != null && b != null && k in Fish.ALL.indices) k to (n to b) else null
    }.toMap()

    /** Logs a catch. Returns (first of its kind, biggest yet). */
    fun add(ctx: Context, kind: Int, tenths: Int): Pair<Boolean, Boolean> {
        val m = all(ctx).toMutableMap()
        val old = m[kind]
        m[kind] = ((old?.first ?: 0) + 1) to maxOf(old?.second ?: 0, tenths)
        songPrefs(ctx).edit().putString("song_fish", m.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value.first}:${it.value.second}" }).apply()
        return (old == null) to (old != null && tenths > old.second)
    }

    fun total(ctx: Context) = all(ctx).values.sumOf { it.first }
    fun kinds(ctx: Context) = all(ctx).keys.count { Fish.ALL[it].rarity != Fish.JUNK }
    fun count(ctx: Context, kind: Int) = all(ctx)[kind]?.first ?: 0
}

/** A fish, side on, facing right, [len] long from tail to nose. */
internal fun drawFish(canvas: Canvas, p: Paint, path: Path, idx: Int, cx: Float, cy: Float, len: Float, t: Float) {
    val k = Fish.ALL[idx.coerceIn(0, Fish.ALL.size - 1)]
    val sw = maxOf(1f, len * 0.025f)
    if (k.shape == 8) {
        // the boot
        path.reset(); path.moveTo(cx - len * 0.35f, cy - len * 0.42f); path.lineTo(cx + len * 0.05f, cy - len * 0.42f); path.lineTo(cx + len * 0.05f, cy + len * 0.02f)
        path.quadTo(cx + len * 0.48f, cy + len * 0.02f, cx + len * 0.5f, cy + len * 0.2f); path.lineTo(cx + len * 0.5f, cy + len * 0.32f); path.lineTo(cx - len * 0.35f, cy + len * 0.32f); path.close()
        SongKit.inkedPath(canvas, p, path, k.color, sw)
        p.color = k.color2; canvas.drawRect(cx - len * 0.35f, cy + len * 0.24f, cx + len * 0.5f, cy + len * 0.32f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = al(0xFFE8D8B8, 0.8f)
        for (i in 0..2) canvas.drawLine(cx - len * 0.12f, cy - len * (0.3f - i * 0.1f), cx + len * 0.02f, cy - len * (0.3f - i * 0.1f), p)
        p.style = Paint.Style.FILL; p.color = al(0xFF5FA84A, 0.8f); canvas.drawCircle(cx - len * 0.2f, cy - len * 0.42f, len * 0.05f, p)
        return
    }
    val depth = when (k.shape) { 2 -> 0.5f; 7 -> 0.24f; 9 -> 0.36f; 11 -> 0.44f; else -> 0.38f } * len
    val sway = sin(t * 6f) * len * 0.03f
    val nose = cx + len * 0.5f; val tailX = cx - len * 0.5f
    // tail
    path.reset(); path.moveTo(cx - len * 0.3f, cy); path.lineTo(tailX, cy - depth * 0.55f + sway); path.quadTo(tailX + len * 0.06f, cy, tailX, cy + depth * 0.55f + sway); path.close()
    SongKit.inkedPath(canvas, p, path, k.color2, sw)
    // fins: dorsal on top, one below
    val bigFins = k.shape == 6
    path.reset(); path.moveTo(cx - len * 0.12f, cy - depth * 0.45f); path.quadTo(cx, cy - depth * (if (bigFins) 1.25f else 0.85f), cx + len * 0.14f, cy - depth * 0.42f); path.close()
    SongKit.inkedPath(canvas, p, path, if (bigFins) al(0xFFE8F6FC, 0.85f) else k.color2, sw)
    path.reset(); path.moveTo(cx - len * 0.05f, cy + depth * 0.42f); path.quadTo(cx, cy + depth * (if (bigFins) 1.05f else 0.75f), cx + len * 0.1f, cy + depth * 0.4f); path.close()
    SongKit.inkedPath(canvas, p, path, if (bigFins) al(0xFFE8F6FC, 0.85f) else k.color2, sw)
    // body
    path.reset()
    if (k.shape == 7) { path.moveTo(cx - len * 0.34f, cy); path.cubicTo(cx - len * 0.2f, cy - depth, cx + len * 0.3f, cy - depth * 0.8f, nose, cy); path.cubicTo(cx + len * 0.3f, cy + depth * 0.8f, cx - len * 0.2f, cy + depth, cx - len * 0.34f, cy) }
    else path.addOval(cx - len * 0.36f, cy - depth / 2, nose, cy + depth / 2, Path.Direction.CW)
    p.shader = LinearGradient(0f, cy - depth / 2, 0f, cy + depth / 2, k.color2, mixc(k.color, WHITE, 0.35f), Shader.TileMode.CLAMP)
    canvas.drawPath(path, p); p.shader = null
    canvas.save(); canvas.clipPath(path)
    when (k.shape) {
        1 -> { p.color = al(k.color2, 0.55f); for (i in 0..3) canvas.drawRect(cx - len * 0.2f + i * len * 0.13f, cy - depth / 2, cx - len * 0.15f + i * len * 0.13f, cy + depth / 2, p) }
        4 -> { val r = java.util.Random(4); p.color = al(0xFF6A5A6A, 0.6f); repeat(14) { canvas.drawCircle(cx - len * 0.3f + r.nextFloat() * len * 0.7f, cy - depth * 0.4f + r.nextFloat() * depth * 0.6f, len * 0.015f, p) } }
        5 -> { p.color = k.color2; canvas.drawOval(cx - len * 0.2f, cy - depth * 0.5f, cx + len * 0.05f, cy + depth * 0.05f, p); canvas.drawOval(cx + len * 0.15f, cy - depth * 0.45f, cx + len * 0.32f, cy - depth * 0.1f, p); canvas.drawOval(cx - len * 0.05f, cy + depth * 0.05f, cx + len * 0.15f, cy + depth * 0.4f, p) }
        10 -> for (i in 0..4) SongKit.sparkleAt(canvas, p, path, cx - len * 0.25f + i * len * 0.14f, cy + sin(t * 3f + i) * depth * 0.2f, len * (0.035f + 0.015f * sin(t * 5f + i)), WHITE)
        11 -> { val r = java.util.Random(11); p.color = al(0xFF5FA84A, 0.7f); repeat(16) { canvas.drawCircle(cx - len * 0.3f + r.nextFloat() * len * 0.6f, cy - depth * 0.45f + r.nextFloat() * depth * 0.2f, len * (0.012f + r.nextFloat() * 0.02f), p) }
            p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = al(0xFFD8D8C8, 0.6f); canvas.drawLine(cx - len * 0.05f, cy - depth * 0.1f, cx + len * 0.08f, cy + depth * 0.12f, p); p.style = Paint.Style.FILL }
    }
    canvas.restore()
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawPath(path, p)
    // gill and eye
    p.strokeWidth = sw * 0.8f; p.color = al(INK, 0.5f); canvas.drawArc(cx + len * 0.18f, cy - depth * 0.3f, cx + len * 0.3f, cy + depth * 0.3f, 120f, 120f, false, p)
    p.style = Paint.Style.FILL
    val ex = cx + len * 0.36f; val ey = cy - depth * 0.1f
    p.color = WHITE; canvas.drawCircle(ex, ey, len * 0.045f, p); p.color = INK; canvas.drawCircle(ex + len * 0.008f, ey, len * 0.025f, p)
    // whiskers, or a little light on a stalk
    if (k.shape == 9 || k.shape == 11) {
        p.style = Paint.Style.STROKE; p.strokeWidth = sw * 0.8f; p.color = if (k.shape == 9) argb(0xFFDDE2EA) else argb(0xFFD8D8C8)
        val lw = if (k.shape == 11) 0.45f else 0.3f
        for (s in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(nose - len * 0.03f, cy + depth * 0.08f); path.quadTo(nose + len * 0.12f, cy + s * depth * 0.4f, nose + len * (lw - 0.1f) + sin(t * 2f + s) * len * 0.03f, cy + depth * (0.35f + s * 0.25f)); canvas.drawPath(path, p) }
        p.style = Paint.Style.FILL
    }
    if (k.shape == 3) {
        p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = k.color2
        path.reset(); path.moveTo(cx + len * 0.25f, cy - depth * 0.45f); path.quadTo(cx + len * 0.45f, cy - depth * 1.3f, nose + len * 0.05f, cy - depth * 0.7f); canvas.drawPath(path, p); p.style = Paint.Style.FILL
        val gx = nose + len * 0.05f; val gy = cy - depth * 0.7f
        p.shader = RadialGradient(gx, gy, len * 0.18f, intArrayOf(al(0xFFFFF2A0, 0.8f), al(0xFFFFE07A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(gx, gy, len * 0.18f, p); p.shader = null
        p.color = argb(0xFFFFF2A0); canvas.drawCircle(gx, gy, len * 0.04f, p)
    }
}

// =================================================================== the pond

/** The pond by camp: a dock, the wanderer with a rod, the water, and whatever's under it. */
class PondView(ctx: Context) : SoundView(ctx, 16L) {
    /** A catch: which fish, its size in tenths of a cm, glimmers, first of its kind, biggest yet. */
    var onCatch: ((Int, Int, Int, Boolean, Boolean) -> Unit)? = null
    var onCast: (() -> Unit)? = null

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private var bg: Bitmap? = null
    private var bgKey = -1

    // what's happening: 0 idle, 1 winding up, 2 cast in the air, 3 waiting, 4 a bite, 5 reeling, 6 caught, 7 lost
    private var state = 0
    private var st = 0f
    private var power = 0f
    private var bx = 0f; private var by = 0f; private var fromX = 0f; private var fromY = 0f
    private var waitLeft = 0f
    private val nibbles = ArrayList<Float>()
    private var dip = 0f
    private var fish = 0
    private var tension = 0f; private var prog = 0f; private var holding = false; private var slack = 0f
    private var runLeft = 0f; private var nextRun = 0f; private var clickT = 0f; private var warnT = 0f
    private var size = 0; private var worth = 0; private var firstOne = false; private var record = false
    private var msg = ""; private var msgT = -9f
    private val ripples = ArrayList<FloatArray>()
    private val shadows = Array(3) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * 6f, 0.6f + rnd.nextFloat() * 0.6f) }

    // the water's bounds, as fractions of the height
    private val wTop get() = height * 0.43f
    private val wBot get() = height * 0.78f
    private val tipX get() = width * (if (state == 1) 0.27f else 0.4f)
    private val tipY get() = height * (if (state == 1) 0.42f else 0.47f)

    // a slow, gentle tune while you fish
    private val tune = intArrayOf(64, 67, 69, 71, 69, 67, 64, 62)
    private val notes = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
    private var seqSmp = 0L; private var seqStep = 0; private var seqNext = 0L
    private fun key(n: Int) = notes.getOrPut(n) { Sounds.keys(Sounds.midi(n), 1.2f) }
    private val music: (FloatArray) -> Unit = { buf ->
        val stepLen = (60.0 / 66 * Synth.RATE).toLong()
        for (i in buf.indices) {
            if (seqSmp >= seqNext) {
                if (seqStep % 2 == 0) synth.play(key(tune[(seqStep / 2) % tune.size]), 0.05f)
                if (seqStep % 8 == 0) synth.play(key(40 + (if ((seqStep / 8) % 2 == 0) 0 else 5)), 0.05f)
                seqStep++; seqNext += stepLen
            }
            seqSmp++
        }
    }
    override fun resumed() { synth.gen = music }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); synth.gen = music }

    init {
        isClickable = true
        contentDescription = "The pond. Hold to wind up a cast, let go to cast. When the float goes under, tap to hook. Then hold to reel, and let go when the line is too tight."
        msg = "Hold to wind up a cast. Let go to throw."
    }

    private fun say(s: String) { msg = s; msgT = t; contentDescription = s }

    private fun zone(): Pair<Float, Float> = when { Gear.has("rod_star") -> 0.12f to 0.88f; Gear.has("rod_willow") -> 0.18f to 0.85f; else -> 0.25f to 0.8f }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                when (state) {
                    0 -> { state = 1; st = 0f; power = 0f }
                    3 -> { scare("Too soon! It swam off.") }
                    4 -> hook()
                    5 -> holding = true
                    6 -> if (st > 0.6f) reset()
                    7 -> if (st > 0.5f) reset()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (state == 1) cast()
                holding = false
                if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
        }
        return true
    }

    private fun reset() { state = 0; st = 0f; tension = 0f; prog = 0f; say("Hold to wind up a cast. Let go to throw.") }

    private fun cast() {
        state = 2; st = 0f
        fromX = tipX; fromY = tipY
        bx = width * (0.44f + 0.48f * power); by = wBot - (wBot - wTop) * (0.15f + 0.72f * power)
        synth.play(SongKit.swish, 0.6f)
        onCast?.invoke()
    }

    private fun land() {
        state = 3; st = 0f
        waitLeft = (2.5f + rnd.nextFloat() * 4.5f) * (if (Gear.has("bait")) 0.6f else 1f)
        nibbles.clear(); repeat(rnd.nextInt(3)) { nibbles.add(rnd.nextFloat() * waitLeft * 0.85f) }
        ripples.add(floatArrayOf(bx, by, 0f)); synth.play(Sounds.pop, 0.5f)
        say(if (Seasons.now() == Seasons.WINTER) "Through the hole in the ice. Now wait for it to go under…" else "Now wait for the float to go right under…")
    }

    private fun scare(why: String) { state = 7; st = 0f; say(why); performHapticFeedback(HapticFeedbackConstants.REJECT) }

    private fun hook() {
        fish = Fish.roll(rnd, Seasons.now(), Sky.phase(), Sky.raining(), Gear.has("rod_star"))
        state = 5; st = 0f; tension = 0.35f; prog = 0.12f; slack = 0f; holding = false
        runLeft = 0f; nextRun = 1f + rnd.nextFloat() * 1.5f
        say(if (Fish.ALL[fish].rarity >= Fish.RARE) "Something BIG! Hold to reel. Let go when it pulls." else "Hooked! Hold to reel, let go if the line gets too tight.")
        synth.play(Sounds.kick, 0.5f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    private fun land(f: Int) {
        val k = Fish.ALL[f]
        size = Fish.size(k, rnd); worth = Fish.worth(k, size)
        val (first, best) = Fishlog.add(context, f, size)
        firstOne = first; record = best
        Purse.add(context, worth)
        state = 6; st = 0f
        say("Caught: ${k.name}, ${size / 10}.${size % 10} cm. +$worth glimmers.")
        synth.play(SongKit.treasure, 0.6f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onCatch?.invoke(f, size, worth, first, best)
    }

    override fun tick(s: Float) {
        st += s
        val w = width.toFloat(); val h = height.toFloat()
        // the fish down there, minding their own business
        for (sh in shadows) { sh[2] += s * 0.4f * sh[3]; sh[0] = 0.5f + 0.38f * sin(sh[2] * 0.7f + sh[3] * 3f); sh[1] = 0.5f + 0.35f * cos(sh[2] * 0.53f + sh[3]) }
        val ri = ripples.iterator(); while (ri.hasNext()) { val r = ri.next(); r[2] += s; if (r[2] > 1.6f) ri.remove() }
        if (Sky.raining() && rnd.nextFloat() < s * 9f && w > 0f) ripples.add(floatArrayOf(rnd.nextFloat() * w, wTop + rnd.nextFloat() * (wBot - wTop), 0.6f))
        if (dip > 0f) dip = maxOf(0f, dip - s * 3f)
        when (state) {
            1 -> { val ph = (st / 0.9f) % 2f; power = if (ph < 1f) ph else 2f - ph }
            2 -> if (st >= 0.6f) land()
            3 -> {
                val iter = nibbles.iterator()
                while (iter.hasNext()) { val n = iter.next(); if (st >= n) { iter.remove(); dip = 0.45f; ripples.add(floatArrayOf(bx, by, 0.4f)); synth.play(Sounds.blip, 0.25f); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } }
                if (st >= waitLeft) { state = 4; st = 0f; dip = 1f; ripples.add(floatArrayOf(bx, by, 0f)); synth.play(SongKit.crunch, 0.6f); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); say("NOW! Tap!") }
            }
            4 -> { dip = 1f; if (st > 0.85f) scare("It got away. Tap quicker when it goes right under.") }
            5 -> reel(s)
        }
        if (w > 0f && h > 0f) invalidate()
    }

    private fun reel(s: Float) {
        val k = Fish.ALL[fish]
        val (lo, hi) = zone()
        // the fish makes runs now and then
        if (runLeft > 0f) { runLeft -= s; if (runLeft <= 0f) nextRun = 1.4f + rnd.nextFloat() * 2.2f }
        else { nextRun -= s; if (nextRun <= 0f) { runLeft = 0.5f + rnd.nextFloat() * 0.7f * k.strength; ripples.add(floatArrayOf(fishX(), fishY(), 0f)); synth.play(SongKit.crunch, 0.35f) } }
        val running = runLeft > 0f
        if (holding) tension += (0.5f + k.strength * 0.3f) * s else tension -= 0.75f * s
        if (running) { tension += k.strength * 0.65f * s; prog -= 0.05f * s }
        tension = tension.coerceIn(0f, 1.2f)
        val inZone = tension in lo..hi
        if (holding) {
            prog += s * (if (inZone) 0.24f else 0.07f) / (0.55f + k.strength * 0.55f)
            clickT -= s; if (clickT <= 0f) { clickT = 0.09f; synth.play(Sounds.hat, 0.12f) }
        } else prog -= 0.025f * s
        prog = prog.coerceIn(0f, 1f)
        if (tension > hi) { warnT -= s; if (warnT <= 0f) { warnT = 0.22f; synth.play(Sounds.blip, 0.3f); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) } }
        if (tension < 0.03f) slack += s else slack = 0f
        when {
            tension >= 1f -> { scare("Snap! The line broke. Let go sooner when it pulls."); synth.play(Sounds.snare, 0.4f) }
            slack > 1.8f -> scare("Slack line. It slipped off the hook.")
            prog >= 1f -> land(fish)
        }
    }

    private fun fishX() = bx + (width * 0.26f - bx) * prog
    private fun fishY() = by + (wBot - 10 * resources.displayMetrics.density - by) * prog

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f || h < 60f) return
        val ph = Sky.phase(); val season = Seasons.now()
        val winter = season == Seasons.WINTER
        val dark = ph == Sky.NIGHT || ph == Sky.DUSK
        if (bg == null || bgKey != ph * 10 + season) { bg = SongKit.land(width, height, d, ph, h * 0.3f, 13L, true, season); bgKey = ph * 10 + season }
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 12 * d, 12 * d, Path.Direction.CW); canvas.clipPath(path)
        canvas.drawBitmap(bg!!, 0f, 0f, null)
        val sky = Sky.colors(ph)
        // the water (or the ice)
        path.reset(); path.moveTo(-10 * d, wTop + 8 * d); path.quadTo(w * 0.5f, wTop - 10 * d, w + 10 * d, wTop + 6 * d); path.lineTo(w + 10 * d, wBot + 30 * d); path.lineTo(-10 * d, wBot + 30 * d); path.close()
        if (winter) p.shader = LinearGradient(0f, wTop, 0f, wBot, mixc(argb(0xFFDCEBF2), sky[2], 0.3f), mixc(argb(0xFFA8C8DA), sky[0], 0.35f), Shader.TileMode.CLAMP)
        else p.shader = LinearGradient(0f, wTop, 0f, wBot, mixc(sky[2], argb(0xFF3A6A7A), 0.45f), mixc(sky[0], argb(0xFF0E2A34), 0.6f), Shader.TileMode.CLAMP)
        canvas.drawPath(path, p); p.shader = null
        canvas.save(); canvas.clipPath(path)
        if (winter) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(WHITE, 0.55f)
            val r = java.util.Random(3); repeat(10) { val x = r.nextFloat() * w; val y = wTop + r.nextFloat() * (wBot - wTop); canvas.drawLine(x, y, x + (r.nextFloat() - 0.5f) * 50 * d, y + (r.nextFloat() - 0.5f) * 14 * d, p) }
            p.style = Paint.Style.FILL
        } else {
            // a reflection of the sun or moon, and slow lines of light on the water
            if (ph != Sky.DAY) { p.color = al(if (ph == Sky.NIGHT) argb(0xFFE8E8DA) else argb(0xFFFFB070), 0.25f); for (k in 0..5) { val y = wTop + 14 * d + k * 7 * d; val ww = (30 - k * 3) * d * (1f + 0.15f * sin(t * 2f + k)); canvas.drawRect(w * 0.78f - ww, y, w * 0.78f + ww, y + 2 * d, p) } }
            p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(WHITE, 0.14f)
            for (k in 0..7) { val y = wTop + (k + 0.5f) * (wBot - wTop) / 8f; val x0 = ((k * 97 + t * 12 * d * (1 + k % 3)) % (w + 80 * d)) - 40 * d; canvas.drawLine(x0, y, x0 + 36 * d, y, p) }
            p.style = Paint.Style.FILL
            // lily pads in spring and summer
            if (season == Seasons.SPRING || season == Seasons.SUMMER) for ((x, y) in listOf(0.82f to 0.72f, 0.9f to 0.6f, 0.68f to 0.76f)) {
                val px = w * x; val py = h * y
                p.color = argb(0xFF4E8A42); canvas.drawArc(px - 12 * d, py - 5 * d, px + 12 * d, py + 5 * d, 30f, 320f, true, p)
                if (season == Seasons.SPRING && x > 0.85f) { p.color = argb(0xFFF6C8D8); canvas.drawCircle(px, py - 2 * d, 3.5f * d, p) }
            }
        }
        // shadows of fish under the surface
        for ((i, sh) in shadows.withIndex()) {
            var x = w * sh[0]; var y = wTop + (wBot - wTop) * sh[1]
            if (state == 5 && i == 0) { x = fishX(); y = fishY() }
            if ((state == 3 || state == 4) && i == 0) { x += (bx - x) * minOf(1f, st / 2f); y += (by - y) * minOf(1f, st / 2f) }
            p.color = al(0xFF06141A, if (winter) 0.12f else 0.28f)
            val big = if (state == 5 && i == 0) 1f + Fish.ALL[fish].strength * 0.6f else 1f
            canvas.drawOval(x - 16 * d * big, y - 5 * d * big, x + 16 * d * big, y + 5 * d * big, p)
            path.reset(); path.moveTo(x - 14 * d * big, y); path.lineTo(x - 24 * d * big, y - 5 * d * big); path.lineTo(x - 24 * d * big, y + 5 * d * big); path.close(); canvas.drawPath(path, p)
        }
        // ripples
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d
        for (r in ripples) { val a = 1f - r[2] / 1.6f; p.color = al(WHITE, 0.5f * a); canvas.drawOval(r[0] - r[2] * 22 * d, r[1] - r[2] * 7 * d, r[0] + r[2] * 22 * d, r[1] + r[2] * 7 * d, p) }
        p.style = Paint.Style.FILL
        canvas.restore()
        // the near bank, the reeds and the dock
        p.shader = LinearGradient(0f, wBot, 0f, h, if (winter) argb(0xFFE8EEF2) else argb(0xFF3E7A3A), if (winter) argb(0xFFB8C8D4) else argb(0xFF1F4A2A), Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(0f, wBot + 4 * d); path.quadTo(w * 0.6f, wBot - 6 * d, w, wBot + 10 * d); path.lineTo(w, h); path.lineTo(0f, h); path.close(); canvas.drawPath(path, p); p.shader = null
        for (k in 0 until 9) {
            val rx = w * (0.55f + k * 0.05f); val rh = (18 + (k * 7) % 14) * d; val sway = sin(t * 1.4f + k) * 3 * d
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = if (winter) argb(0xFF9AA8A0) else if (season == Seasons.FALL) argb(0xFFA8863A) else argb(0xFF4E7A3A)
            canvas.drawLine(rx, wBot + 6 * d, rx + sway, wBot + 6 * d - rh, p); p.style = Paint.Style.FILL
            if (k % 3 == 0) { p.color = argb(0xFF6A4A2A); canvas.drawRoundRect(rx + sway - 2.5f * d, wBot - rh + 2 * d, rx + sway + 2.5f * d, wBot - rh + 12 * d, 2 * d, 2 * d, p) }
        }
        val deckY = h * 0.7f
        p.color = argb(0xFF5A3A1E); for (x in floatArrayOf(w * 0.06f, w * 0.2f, w * 0.33f)) canvas.drawRect(x - 3 * d, deckY, x + 3 * d, wBot + 14 * d, p)
        p.color = argb(0xFF8A5A2E); canvas.drawRect(-2 * d, deckY - 6 * d, w * 0.36f, deckY + 2 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = argb(0xFF5A3A1E); var px = 0f; while (px < w * 0.36f) { canvas.drawLine(px, deckY - 6 * d, px, deckY + 2 * d, p); px += 14 * d }; p.style = Paint.Style.FILL
        if (winter) { p.color = argb(0xFFF2F6FA); canvas.drawRect(-2 * d, deckY - 9 * d, w * 0.36f, deckY - 5 * d, p) }
        // a lantern on the dock, if you've got one
        if (Gear.has("lantern")) {
            val lx = w * 0.06f; val ly = deckY - 18 * d
            if (dark) { p.shader = RadialGradient(lx, ly, 60 * d, intArrayOf(al(0xFFFFD27A, 0.45f), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(lx, ly, 60 * d, p); p.shader = null }
            path.reset(); path.addRoundRect(lx - 4 * d, ly - 6 * d, lx + 4 * d, ly + 6 * d, 1.5f * d, 1.5f * d, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, if (dark) argb(0xFFFFE07A) else argb(0xFFF2E6C0), 1 * d)
        }
        // the wanderer, sitting at the end of the dock with a rod
        val u = h / 240f * 1.15f
        SongKit.wanderer(canvas, p, path, w * 0.24f, deckY - 14 * u, u, t, 1)
        val handX = w * 0.27f; val handY = deckY - 24 * u
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 2.4f * d
        p.color = if (Gear.has("rod_star")) argb(0xFF9FD0FF) else argb(0xFF8A6A3A)
        val bend = if (state == 5) tension * 18 * d else 0f
        path.reset(); path.moveTo(handX, handY); path.quadTo((handX + tipX) / 2, (handY + tipY) / 2 - 8 * d + bend, tipX + (if (state == 5) bend * 0.3f else 0f), tipY + bend); canvas.drawPath(path, p)
        val rtx = tipX + (if (state == 5) bend * 0.3f else 0f); val rty = tipY + bend
        // the line and the float
        var fx = bx; var fy = by
        if (state == 2) { val k = (st / 0.6f).coerceIn(0f, 1f); fx = fromX + (bx - fromX) * k; fy = fromY + (by - fromY) * k - sin(k * PI.toFloat()) * 60 * d }
        if (state == 5) { fx = fishX(); fy = fishY() }
        if (state >= 2 && state <= 5) {
            p.strokeWidth = 1 * d; p.color = al(WHITE, 0.75f)
            path.reset(); path.moveTo(rtx, rty); path.quadTo((rtx + fx) / 2, maxOf(rty, fy) + (if (state == 5) -tension * 10 * d else 14 * d), fx, fy); canvas.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
        if (state >= 3 && state <= 4) {
            if (winter) { p.color = argb(0xFF2A4A5A); canvas.drawOval(bx - 16 * d, by - 6 * d, bx + 16 * d, by + 6 * d, p); p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = WHITE; canvas.drawOval(bx - 16 * d, by - 6 * d, bx + 16 * d, by + 6 * d, p); p.style = Paint.Style.FILL }
            val bob = sin(t * 3f) * 1.5f * d + dip * 7 * d
            p.color = argb(0xFFE8455A); canvas.drawArc(bx - 5 * d, by - 6 * d + bob, bx + 5 * d, by + 4 * d + bob, 180f, 180f, true, p)
            if (dip < 0.9f) { p.color = WHITE; canvas.drawArc(bx - 5 * d, by - 6 * d + bob, bx + 5 * d, by + 4 * d + bob, 0f, 180f, true, p) }
            if (state == 4) {
                // a big "!" in a bubble, bouncing
                val jy = by - 30 * d - abs(sin(t * 12f)) * 5 * d
                p.color = WHITE; canvas.drawCircle(bx, jy, 13 * d, p)
                path.reset(); path.moveTo(bx - 5 * d, jy + 10 * d); path.lineTo(bx, jy + 20 * d); path.lineTo(bx + 4 * d, jy + 10 * d); path.close(); canvas.drawPath(path, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = INK; canvas.drawCircle(bx, jy, 13 * d, p); p.style = Paint.Style.FILL
                tp.typeface = Rune.title; tp.textSize = 20 * d; tp.textAlign = Paint.Align.CENTER; tp.color = argb(0xFFE8455A); canvas.drawText("!", bx, jy + 7 * d, tp); tp.textAlign = Paint.Align.LEFT
            }
        } else if (state == 2) { p.color = argb(0xFFE8455A); canvas.drawCircle(fx, fy, 4 * d, p) }
        // winding up: a power arc by the wanderer
        if (state == 1) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND; p.color = al(INK, 0.6f)
            canvas.drawArc(w * 0.08f, h * 0.3f, w * 0.38f, h * 0.6f, 200f, 140f, false, p)
            p.color = mixc(GLIM, GOLD_LT, power); canvas.drawArc(w * 0.08f, h * 0.3f, w * 0.38f, h * 0.6f, 200f, 140f * power, false, p); p.style = Paint.Style.FILL
        }
        SongKit.snow(canvas, p, w, h, t, d, 50)
        if (Sky.raining()) { p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = al(0xFFB8C8D8, 0.35f); val r = java.util.Random(9); repeat(70) { val rx = r.nextFloat() * w; val ry = (r.nextFloat() * h + t * 800 * d) % h; canvas.drawLine(rx, ry, rx - 3 * d, ry + 12 * d, p) }; p.style = Paint.Style.FILL }
        // reeling: the tension gauge and how close it is
        if (state == 5) drawGauge(canvas, w, h, d)
        if (state == 6) drawCatch(canvas, w, h, d)
        else if (msg.isNotEmpty() && state != 5) { val shown = ((t - msgT) * 50f).toInt(); SongKit.box(canvas, p, tp, msg, shown, 10 * d, 10 * d, w - 10 * d, 58 * d, d, t) }
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = GOLD; canvas.drawRoundRect(0.8f * d, 0.8f * d, w - 0.8f * d, h - 0.8f * d, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
    }

    private fun drawGauge(canvas: Canvas, w: Float, h: Float, d: Float) {
        val (lo, hi) = zone()
        val l = 16 * d; val r = w - 16 * d; val y = 14 * d
        p.color = al(0xFF070B0A, 0.85f); canvas.drawRoundRect(l - 6 * d, y - 4 * d, r + 6 * d, y + 50 * d, 10 * d, 10 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = GOLD; canvas.drawRoundRect(l - 6 * d, y - 4 * d, r + 6 * d, y + 50 * d, 10 * d, 10 * d, p); p.style = Paint.Style.FILL
        tp.typeface = Rune.mid; tp.textSize = 10.5f * d; tp.color = SUBT
        canvas.drawText(if (holding) "reeling… let go if it's red" else "hold to reel", l, y + 9 * d, tp)
        // tension: a bar with the safe band marked
        val ty = y + 14 * d; val bh = 10 * d
        p.color = argb(0xFF2A1A1A); canvas.drawRoundRect(l, ty, r, ty + bh, bh / 2, bh / 2, p)
        p.color = al(GLIM, 0.35f); canvas.drawRect(l + (r - l) * lo, ty, l + (r - l) * hi, ty + bh, p)
        val tv = tension.coerceIn(0f, 1f)
        p.color = if (tension > hi) argb(0xFFE8455A) else if (tension < lo) argb(0xFF8FBCFF) else GLIM
        canvas.drawRoundRect(l, ty + 2 * d, l + maxOf(bh, (r - l) * tv), ty + bh - 2 * d, bh / 2, bh / 2, p)
        // distance: the fish's icon getting closer to the dock
        val dy = ty + bh + 10 * d
        p.color = argb(0xFF1A2A24); canvas.drawRoundRect(l, dy, r, dy + 6 * d, 3 * d, 3 * d, p)
        p.color = GOLD; canvas.drawRoundRect(l, dy, l + (r - l) * prog, dy + 6 * d, 3 * d, 3 * d, p)
        tp.textAlign = Paint.Align.RIGHT; tp.color = GOLD_LT; canvas.drawText(if (runLeft > 0f) "it's pulling!" else "${(prog * 100).toInt()}%", r, y + 9 * d, tp); tp.textAlign = Paint.Align.LEFT
    }

    private fun drawCatch(canvas: Canvas, w: Float, h: Float, d: Float) {
        val k = Fish.ALL[fish]
        val l = 18 * d; val r = w - 18 * d; val wTop = h * 0.1f; val bot = h * 0.86f
        val panel = SongPanel(d, argb(0xFF162720), 14f); panel.setBounds(l.toInt(), wTop.toInt(), r.toInt(), bot.toInt()); panel.draw(canvas)
        val cx = w / 2
        tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.textAlign = Paint.Align.CENTER; tp.color = SUBT
        canvas.drawText(if (firstOne) "a new catch!" else if (record) "your biggest yet!" else "caught", cx, wTop + 26 * d, tp)
        tp.typeface = Rune.title; tp.textSize = 22 * d; tp.color = GOLD
        if (tp.measureText(k.name) > r - l - 30 * d) tp.textSize *= (r - l - 30 * d) / tp.measureText(k.name)
        canvas.drawText(k.name, cx, wTop + 52 * d, tp)
        val fishLen = minOf(r - l - 60 * d, 170 * d) * (if (k.rarity == Fish.LEGEND) 1f else 0.82f)
        val fy = wTop + (bot - wTop) * 0.47f
        p.shader = RadialGradient(cx, fy, fishLen * 0.7f, intArrayOf(al(GOLD_LT, 0.35f), al(GOLD, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, fy, fishLen * 0.7f, p); p.shader = null
        drawFish(canvas, p, path, fish, cx, fy + sin(t * 3f) * 3 * d, fishLen, t)
        for (i in 0..3) SongKit.sparkleAt(canvas, p, path, cx + cos(t * 1.6f + i * 1.57f) * fishLen * 0.55f, fy + sin(t * 1.6f + i * 1.57f) * 28 * d, (3 + i % 2 * 2) * d, GOLD_LT)
        tp.typeface = Rune.title; tp.textSize = 15 * d; tp.color = TEXT
        canvas.drawText("${size / 10}.${size % 10} cm · ${Fish.RARITY[k.rarity]}", cx, bot - 62 * d, tp)
        SongKit.gemAt(canvas, p, path, cx - 30 * d, bot - 40 * d, 7 * d, GLIM)
        tp.color = GLIM; tp.textAlign = Paint.Align.LEFT; canvas.drawText("+$worth", cx - 18 * d, bot - 35 * d, tp)
        tp.typeface = Typeface.DEFAULT; tp.textSize = 11.5f * d; tp.color = SUBT; tp.textAlign = Paint.Align.CENTER
        canvas.drawText(if (st > 0.6f) "tap to fish again" else "", cx, bot - 14 * d, tp)
        tp.textAlign = Paint.Align.LEFT
    }
}

/** A fish's picture for the log, or a dim question mark. */
class FishIcon(ctx: Context, private val idx: Int, private val known: Boolean) : Ticking(ctx, 66L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (known) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.shader = LinearGradient(0f, 0f, 0f, h, argb(0xFF1E3A44), argb(0xFF0A1A20), Shader.TileMode.CLAMP); canvas.drawRoundRect(0f, 0f, w, h, 10 * d, 10 * d, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(GOLD, 0.6f); canvas.drawRoundRect(0.6f * d, 0.6f * d, w - 0.6f * d, h - 0.6f * d, 10 * d, 10 * d, p); p.style = Paint.Style.FILL
        if (!known) { p.typeface = Rune.title; p.textSize = h * 0.5f; p.textAlign = Paint.Align.CENTER; p.color = al(SUBT, 0.6f); canvas.drawText("?", w / 2, h * 0.68f, p); p.textAlign = Paint.Align.LEFT; return }
        drawFish(canvas, p, path, idx, w / 2 - w * 0.04f, h / 2, w * 0.6f, t)
    }
}

internal fun MainActivity.pondPage() {
    val pond = PondView(this)
    pond.onCatch = { f, _, _, first, _ ->
        achieve("song_fish")
        if (Fish.ALL[f].rarity == Fish.JUNK) achieve("song_boot")
        if (f == Fish.ELDER) achieve("song_elder")
        if (first && Fishlog.all(this).keys.count { Fish.ALL[it].rarity != Fish.JUNK } >= Fish.ALL.count { it.rarity != Fish.JUNK }) achieve("song_fish_all")
        if (Purse.get(this) >= 500) achieve("song_rich")
    }
    content.addView(pond, lin(-1, dp(400)).apply { setMargins(0, 0, 0, dp(12)) })
    val ph = Sky.phase(); val season = Seasons.now()
    val biting = Fish.weights(season, ph, Sky.raining(), Gear.has("rod_star")).count { it > 0f }
    val rod = when { Gear.has("rod_star") -> "starglass rod"; Gear.has("rod_willow") -> "willow rod"; else -> "old rod" }
    content.addView(caption("It's ${Sky.NAMES[ph]} in ${Seasons.NAMES[season]}${if (Sky.raining()) ", and raining" else ""}. ${biting} kinds could bite right now. You've got the $rod${if (Gear.has("bait")) " and a bait pot" else ""}."), lpm(0, 14))
    val log = Fishlog.all(this)
    content.addView(label("fish log · ${log.keys.count { Fish.ALL[it].rarity != Fish.JUNK }} of ${Fish.ALL.count { it.rarity != Fish.JUNK }} fish"), lpm(0, 8))
    var r: LinearLayout? = null
    for ((i, k) in Fish.ALL.withIndex()) {
        if (i % 2 == 0) { r = row(false); content.addView(r, lpm(0, 10)) }
        val e = log[i]
        val c = card()
        c.addView(FishIcon(this, i, e != null), lin(-1, dp(64)))
        c.addView(TextView(this).apply { text = if (e != null) k.name else "???"; textSize = 13.5f; setTextColor(if (e != null) GOLD else SUBT); typeface = Rune.title }, lpm(6, 2))
        c.addView(TextView(this).apply {
            text = if (e != null) "caught ${e.first} · biggest ${e.second / 10}.${e.second % 10} cm" else Fish.RARITY[k.rarity]
            textSize = 11f; setTextColor(SUBT); typeface = Rune.mid
        })
        c.addView(tv(if (e != null) k.text else k.hint, 12f, C.SUBTEXT), lpm(4, 0))
        c.contentDescription = if (e != null) "${k.name}. Caught ${e.first}. ${k.text}" else "Not caught yet. ${k.hint}"
        r!!.addView(c, lin(0, -1, 1f).apply { setMargins(if (i % 2 == 0) 0 else dp(5), 0, if (i % 2 == 0) dp(5) else 0, 0) })
    }
    content.addView(caption("Songs change what bites: the Song of Dawn brings the morning, the Song of Embers the night, and the Song of Grey Clouds brings rain."), lpm(6, 24))
}

