package dev.ethan.notecard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/* The Looks themes, part five: the screens for Campfire, Deep Sea, Cottage Garden and Rainy Day. */

private fun col(hex: String) = Color.parseColor(hex)
private fun mixC(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}
private fun looks(c: Context) = c.getSharedPreferences("looks", Context.MODE_PRIVATE)

// =================================================================== Campfire: marshmallows

/** A marshmallow on a stick over the fire. Hold to lower it, let go to lift it. */
class Marshmallow(ctx: Context) : SoundView(ctx) {
    var onFire: (() -> Unit)? = null
    /** 0 = held high, 1 = right in the flames. */
    private var pos = 0.1f
    private var holding = false
    var toast = 0f
        private set
    var burning = false
        private set
    private var lowFor = 0f
    private var eaten = -1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    // crackle, on the sound thread
    private var crackle = 0f
    private var lp = 0f
    private val nrnd = java.util.Random(2)

    init { contentDescription = "Campfire. Touch and hold to lower the marshmallow, let go to lift it." }

    private val fireSound: (FloatArray) -> Unit = { buf ->
        for (i in buf.indices) {
            if (nrnd.nextFloat() < 0.0006f) crackle = 0.5f + nrnd.nextFloat() * 0.5f
            lp += ((nrnd.nextFloat() * 2 - 1) - lp) * 0.04f
            buf[i] += lp * 0.25f + (nrnd.nextFloat() * 2 - 1) * crackle * 0.4f
            crackle *= 0.985f
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); synth.gen = fireSound }
    override fun resumed() { synth.gen = fireSound }

    fun fresh() { toast = 0f; burning = false; lowFor = 0f; eaten = -1f; invalidate() }
    fun blowOut() { if (burning) { burning = false; synth.play(Sounds.hat, 1f); performHapticFeedback(HapticFeedbackConstants.CONFIRM) } }
    fun eat() { eaten = 0f }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (burning && hypot(e.x - mx(), e.y - my()) < 40 * resources.displayMetrics.density) blowOut() else holding = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { holding = false; parent?.requestDisallowInterceptTouchEvent(false) }
        }
        return true
    }

    private fun mx() = width * 0.5f
    private fun my() = height * (0.2f + 0.5f * pos)

    override fun tick(s: Float) {
        pos += ((if (holding) 1f else 0.1f) - pos) * minOf(1f, s * 2.2f)
        if (eaten >= 0f) { eaten += s; if (eaten > 1f) fresh() }
        else {
            val heat = when { pos > 0.88f -> 0.45f; pos > 0.62f -> 0.06f + (pos - 0.62f) * 0.6f; pos > 0.4f -> 0.02f; else -> 0f }
            toast += heat * s * (if (burning) 4f else 1f)
            if (pos > 0.88f) lowFor += s else lowFor = maxOf(0f, lowFor - s)
            if (!burning && lowFor > 0.7f) { burning = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onFire?.invoke() }
            if (burning) toast += s * 0.25f
        }
        invalidate()
    }

    private fun mallowColor(): Int = when {
        toast < 0.45f -> mixC(col("#fffaf0"), col("#f3cf86"), toast / 0.45f)
        toast < 0.65f -> mixC(col("#f3cf86"), col("#c9842f"), (toast - 0.45f) / 0.2f)
        toast < 1f -> mixC(col("#c9842f"), col("#4a2a14"), (toast - 0.65f) / 0.35f)
        else -> mixC(col("#4a2a14"), col("#1a1a1a"), (toast - 1f) * 2)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#0d1424"), col("#2a1a14"), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p); p.shader = null
        val r = java.util.Random(8)
        repeat(30) { val tw = sin(t * 2 + it) * 0.5f + 0.5f; p.color = C.alpha(Color.WHITE, 0.2f + 0.5f * tw); canvas.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.45f, 1.1f * d, p) }
        // trees at the edges
        p.color = col("#0a1410")
        for ((x, s) in listOf(0.06f to 1f, 0.16f to 0.8f, 0.86f to 0.9f, 0.96f to 1.1f)) {
            path.reset(); val bx = x * w; val top = h * (0.35f - 0.12f * s)
            path.moveTo(bx, top); path.lineTo(bx - 26 * d * s, h * 0.78f); path.lineTo(bx + 26 * d * s, h * 0.78f); path.close(); canvas.drawPath(path, p)
        }
        // glow
        val fx = w * 0.5f; val fy = h * 0.86f
        p.shader = RadialGradient(fx, fy, w * 0.45f, C.alpha(col("#ff8a3d"), 0.35f + 0.05f * sin(t * 7)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(fx, fy, w * 0.45f, p); p.shader = null
        // logs and stones
        p.color = col("#5a3a22")
        canvas.save(); canvas.rotate(-14f, fx, fy); canvas.drawRoundRect(fx - 60 * d, fy - 6 * d, fx + 60 * d, fy + 6 * d, 6 * d, 6 * d, p); canvas.restore()
        canvas.save(); canvas.rotate(14f, fx, fy); canvas.drawRoundRect(fx - 60 * d, fy - 6 * d, fx + 60 * d, fy + 6 * d, 6 * d, 6 * d, p); canvas.restore()
        p.color = col("#6b6b6b")
        for (k in -4..4) canvas.drawOval(fx + k * 16 * d - 8 * d, fy + 8 * d, fx + k * 16 * d + 8 * d, fy + 18 * d, p)
        // flames
        for (layer in 0..2) {
            val fh = h * (0.34f - layer * 0.08f); val fw = (46 - layer * 12) * d
            p.color = intArrayOf(col("#e8461c"), col("#ff9a2e"), col("#ffe08a"))[layer]
            path.reset(); path.moveTo(fx - fw, fy)
            for (k in 0..8) {
                val xx = fx - fw + k * fw / 4
                val flick = sin(t * (9f + layer * 2) + k * 1.7f) * 0.25f + 0.75f
                val tip = if (k % 2 == 1) fy - fh * flick * (1f - abs(k - 4) / 5f) else fy - fh * 0.25f
                path.lineTo(xx, tip)
            }
            path.lineTo(fx + fw, fy); path.close(); canvas.drawPath(path, p)
        }
        // embers
        for (k in 0 until 14) {
            val f = ((t * 0.5f + k * 0.13f) % 1f)
            p.color = C.alpha(col("#ffb347"), 1f - f)
            canvas.drawCircle(fx + sin(k * 2.3f + t) * 30 * d * f, fy - f * h * 0.6f, 1.5f * d, p)
        }
        // stick and marshmallow
        val mx = mx(); val my = my()
        p.color = col("#8a6a44"); p.strokeWidth = 4 * d; p.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(mx + 6 * d, my, w * 0.98f, my - h * 0.32f, p)
        if (eaten < 0f || eaten < 0.3f) {
            val c = mallowColor()
            val mw = 15 * d; val mh = 20 * d
            p.color = c; canvas.drawRoundRect(mx - mw, my - mh, mx + mw, my + mh, 7 * d, 7 * d, p)
            p.color = mixC(c, Color.BLACK, 0.18f); canvas.drawRoundRect(mx - mw, my + mh * 0.2f, mx + mw, my + mh, 7 * d, 7 * d, p)
            if (toast > 0.3f) { p.color = C.alpha(mixC(c, Color.BLACK, 0.35f), minOf(1f, toast)); val rr = java.util.Random(3)
                repeat(6) { canvas.drawCircle(mx - mw * 0.7f + rr.nextFloat() * mw * 1.4f, my - mh * 0.8f + rr.nextFloat() * mh * 1.6f, (2 + rr.nextFloat() * 3) * d, p) } }
            p.color = C.alpha(Color.WHITE, 0.4f); canvas.drawRoundRect(mx - mw * 0.7f, my - mh * 0.8f, mx - mw * 0.4f, my + mh * 0.3f, 3 * d, 3 * d, p)
            if (burning) for (layer in 0..1) {
                p.color = if (layer == 0) col("#ff7a1a") else col("#ffd36a")
                path.reset(); val bw = mw * (1.1f - layer * 0.4f)
                path.moveTo(mx - bw, my - mh * 0.3f)
                for (k in 0..4) path.lineTo(mx - bw + k * bw / 2, my - mh - (if (k % 2 == 1) (22 - layer * 8) * d * (0.7f + 0.3f * sin(t * 14 + k)) else 4 * d))
                path.lineTo(mx + bw, my - mh * 0.3f); path.close(); canvas.drawPath(path, p)
            }
        }
        if (eaten >= 0f) {
            p.color = C.alpha(Color.WHITE, 1f - eaten); p.textSize = 22 * d; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText("nom", mx, my - 40 * d - eaten * 30 * d, p); p.textAlign = Paint.Align.LEFT
        }
        // the toast gauge
        val gx = 14 * d; val gt = h * 0.18f; val gb = h * 0.7f
        p.color = C.alpha(Color.WHITE, 0.12f); canvas.drawRoundRect(gx, gt, gx + 10 * d, gb, 5 * d, 5 * d, p)
        p.color = C.alpha(col("#f3cf86"), 0.5f); canvas.drawRect(gx, gb - (gb - gt) * 0.65f / 1.2f, gx + 10 * d, gb - (gb - gt) * 0.45f / 1.2f, p)
        p.color = mallowColor(); val ty = gb - (gb - gt) * (toast / 1.2f).coerceIn(0f, 1f)
        canvas.drawRoundRect(gx - 3 * d, ty - 3 * d, gx + 13 * d, ty + 3 * d, 3 * d, 3 * d, p)
        if (burning) { p.color = Color.WHITE; p.textSize = 13 * d; p.textAlign = Paint.Align.CENTER; canvas.drawText("It's on fire! Tap it to blow it out.", w / 2, 24 * d, p); p.textAlign = Paint.Align.LEFT }
    }
}

internal fun MainActivity.marshmallows() {
    val fire = Marshmallow(this)
    val info = caption("Hold just above the flames for an even toast. Too low and it catches.")
    fire.onFire = { info.text = "It caught! Tap the marshmallow to blow it out." }
    content.addView(fire, lin(-1, dp(380)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 8))
    val r = row()
    r.addView(Btn(this, "Eat it").tap {
        val tst = fire.toast
        info.text = when {
            fire.burning -> "Blow it out first!"
            tst < 0.2f -> "Raw. Chewy, cold and a little sad."
            tst < 0.45f -> "Warm and lightly toasted. Not bad."
            tst < 0.65f -> { achieve("golden_brown"); if (Achievements.bump(this, "golden") >= 5) achieve("smore_master")
                "Golden brown all over. Squished between two crackers with chocolate: perfect." }
            tst < 1f -> "Toasty and a bit dark. Some people like that."
            else -> { achieve("charcoal"); "Charcoal. Crunchy outside, molten inside. A classic, in its way." }
        }
        if (!fire.burning) fire.eat()
    }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Blow it out", Btn.QUIET).tap { fire.blowOut() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "New one", Btn.QUIET).tap { fire.fresh(); info.text = "A fresh marshmallow." }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(caption("Perfect ones so far: ${Achievements.count(this, "golden")}"), lpm(0, 24))
}

// =================================================================== Deep Sea: the dive

object Abyss {
    class Creature(val name: String, val depth: Int, val kind: Int, val color: String, val fact: String)
    val ALL = listOf(
        Creature("Lanternfish", 450, 0, "#7cf2ff", "Dotted with little lights called photophores. One of the most common fish there is."),
        Creature("Barreleye", 700, 1, "#9effc7", "Its head is see-through, and its eyes look up through it."),
        Creature("Vampire squid", 900, 2, "#ff6b8a", "Neither a squid nor an octopus. When it's scared it puffs out a cloud of glowing mucus."),
        Creature("Gulper eel", 1500, 3, "#b48cff", "Its mouth is far bigger than the rest of it, like a pelican's pouch."),
        Creature("Anglerfish", 2200, 4, "#ffe14a", "Fishes with a glowing lure. The light comes from bacteria living in it."),
        Creature("Dumbo octopus", 3500, 5, "#ffb38a", "Swims by flapping fins that look like ears."),
        Creature("Sea pig", 4800, 6, "#ffc2dc", "A sea cucumber that walks the sea floor on little tube feet."),
        Creature("Snailfish", 8000, 0, "#e8f0ff", "Some snailfish live deeper than any other fish known, past 8,000 m."),
        Creature("Amphipod", 10800, 7, "#f2d7a0", "A tiny scavenger living at the bottom of the deepest trench, nearly 11 km down."))
    const val BOTTOM = 10900f
    fun zone(m: Float) = when { m < 200 -> "Sunlight zone"; m < 1000 -> "Twilight zone"; m < 4000 -> "Midnight zone"; m < 6000 -> "Abyssal zone"; else -> "Hadal zone" }
    fun logged(c: Context): Set<String> = looks(c).getStringSet("dive_log", emptySet()) ?: emptySet()
    fun log(c: Context, name: String): Int { val s = logged(c).toMutableSet(); s.add(name); looks(c).edit().putStringSet("dive_log", s).apply(); return s.size }
}

/** The submersible. Hold to dive, let go to rise; tap a glowing thing to log it. */
class DiveView(ctx: Context) : Ticking(ctx) {
    var onLog: ((Abyss.Creature) -> Unit)? = null
    var onDepth: ((Float) -> Unit)? = null
    var depth = 0f
        private set
    private var holding = false
    private var downAt = 0L
    private var downX = 0f; private var downY = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = MONO_BOLD }
    private val path = Path()
    private var flash = -1f
    private var flashName = ""
    init { contentDescription = "Submersible. Touch and hold to dive, let go to rise. Tap a creature to log it." }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { holding = true; downAt = System.currentTimeMillis(); downX = e.x; downY = e.y; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                holding = false; parent?.requestDisallowInterceptTouchEvent(false)
                if (e.actionMasked == MotionEvent.ACTION_UP && System.currentTimeMillis() - downAt < 300) tapAt(e.x, e.y)
            }
        }
        return true
    }

    private fun ppm() = height / 700f
    private fun subY() = height * 0.3f
    private fun cx(i: Int) = width * (0.5f + 0.36f * sin(t * 0.25f + i * 1.9f))
    private fun cy(c: Abyss.Creature, i: Int) = subY() + (c.depth - depth) * ppm() + sin(t * 0.7f + i) * 10 * resources.displayMetrics.density

    private fun tapAt(x: Float, y: Float) {
        val d = resources.displayMetrics.density
        Abyss.ALL.forEachIndexed { i, c ->
            if (hypot(x - cx(i), y - cy(c, i)) < 40 * d) { flash = 0f; flashName = c.name; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onLog?.invoke(c); return }
        }
    }

    override fun tick(s: Float) {
        val sp = if (holding) 140f + depth * 0.07f else -(90f + depth * 0.03f)
        depth = (depth + sp * s).coerceIn(0f, Abyss.BOTTOM)
        onDepth?.invoke(depth)
        if (flash >= 0f) { flash += s; if (flash > 1.6f) flash = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val f = sqrt((depth / 1200f).coerceIn(0f, 1f))
        p.shader = LinearGradient(0f, 0f, 0f, h, mixC(col("#2a86c8"), col("#02060d"), f), mixC(col("#155a8f"), col("#000208"), f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p); p.shader = null
        // surface light
        if (depth < 300f) { p.color = C.alpha(Color.WHITE, 0.25f * (1 - depth / 300f)); for (k in 0..4) canvas.drawRect(k * w / 5 + sin(t + k) * 10 * d, 0f, k * w / 5 + 18 * d + sin(t + k) * 10 * d, h * 0.6f, p) }
        // marine snow, moving up as we sink
        val r = java.util.Random(5)
        repeat(50) { val x = r.nextFloat() * w; val y = ((r.nextFloat() * h - depth * ppm() * 0.6f) % h + h) % h
            p.color = C.alpha(Color.WHITE, 0.15f + r.nextFloat() * 0.25f); canvas.drawCircle(x, y, (0.8f + r.nextFloat()) * d, p) }
        // the floor
        val floorY = subY() + (Abyss.BOTTOM + 40f - depth) * ppm()
        if (floorY < h) { p.color = col("#1a1610"); path.reset(); path.moveTo(0f, h); path.lineTo(0f, floorY)
            var x = 0f; while (x <= w) { path.lineTo(x, floorY + sin(x / (30 * d)) * 6 * d); x += 10 * d }; path.lineTo(w, h); path.close(); canvas.drawPath(path, p) }
        // the light cone from the sub
        val sx = w * 0.5f; val sy = subY()
        p.shader = RadialGradient(sx, sy + 30 * d, h * 0.5f, C.alpha(col("#fff4c8"), 0.18f * f + 0.02f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(sx - 8 * d, sy + 10 * d); path.lineTo(sx - w * 0.4f, h); path.lineTo(sx + w * 0.4f, h); path.lineTo(sx + 8 * d, sy + 10 * d); path.close()
        canvas.drawPath(path, p); p.shader = null
        // creatures
        Abyss.ALL.forEachIndexed { i, c ->
            val y = cy(c, i)
            if (y < -40 * d || y > h + 40 * d) return@forEachIndexed
            drawCreature(canvas, c, cx(i), y, d, i)
        }
        // the submersible
        val bob = sin(t * 1.5f) * 2 * d
        p.color = col("#ffcc33"); canvas.drawRoundRect(sx - 30 * d, sy - 16 * d + bob, sx + 30 * d, sy + 14 * d + bob, 16 * d, 16 * d, p)
        p.color = col("#d9a400"); canvas.drawRect(sx - 6 * d, sy - 24 * d + bob, sx + 8 * d, sy - 14 * d + bob, p)
        p.color = col("#9fd8ff"); canvas.drawCircle(sx + 12 * d, sy + bob, 9 * d, p)
        p.color = col("#2b2b2b"); canvas.drawCircle(sx + 12 * d, sy + 2 * d + bob, 5 * d, p)
        path.reset(); path.moveTo(sx + 8 * d, sy - 1 * d + bob); path.lineTo(sx + 9 * d, sy - 7 * d + bob); path.lineTo(sx + 11 * d, sy - 2 * d + bob); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(sx + 16 * d, sy - 1 * d + bob); path.lineTo(sx + 15 * d, sy - 7 * d + bob); path.lineTo(sx + 13 * d, sy - 2 * d + bob); path.close(); canvas.drawPath(path, p)
        p.color = col("#ffd38a"); canvas.drawCircle(sx + 10.5f * d, sy + 1.5f * d + bob, 0.9f * d, p); canvas.drawCircle(sx + 13.5f * d, sy + 1.5f * d + bob, 0.9f * d, p)
        p.color = C.alpha(Color.WHITE, 0.7f); canvas.drawCircle(sx - 18 * d, sy + bob, 3 * d, p)
        val prop = (t * 20) % 1f
        p.color = col("#8a8a8a"); canvas.drawRect(sx - 36 * d, sy - 6 * d * (1 - prop) + bob, sx - 32 * d, sy + 6 * d * (1 - prop) + bob, p)
        if (holding) { p.color = C.alpha(Color.WHITE, 0.5f); for (k in 0..2) { val bf = ((t * 1.2f + k * 0.33f) % 1f); canvas.drawCircle(sx - 20 * d + k * 6 * d, sy - 20 * d - bf * 40 * d, (1 + bf * 2) * d, p) } }
        // readout
        txt.color = Color.WHITE; txt.textSize = 16 * d
        canvas.drawText("%,d m".format(depth.toInt()), 12 * d, 24 * d, txt)
        txt.textSize = 11 * d; txt.color = C.alpha(Color.WHITE, 0.75f)
        canvas.drawText("${Abyss.zone(depth)} · about ${"%,d".format((depth / 10 + 1).toInt())} atm", 12 * d, 40 * d, txt)
        if (depth >= Abyss.BOTTOM - 1) canvas.drawText("The bottom of the deepest trench.", 12 * d, 56 * d, txt)
        if (flash >= 0f) { txt.textSize = 15 * d; txt.color = C.alpha(col("#3cf0d0"), (1.6f - flash).coerceIn(0f, 1f)); txt.textAlign = Paint.Align.CENTER
            canvas.drawText("Logged: $flashName", w / 2, h - 18 * d, txt); txt.textAlign = Paint.Align.LEFT }
    }

    private fun drawCreature(canvas: Canvas, c: Abyss.Creature, x: Float, y: Float, d: Float, i: Int) {
        val glow = 0.55f + 0.45f * sin(t * 2f + i)
        val k = col(c.color)
        p.shader = RadialGradient(x, y, 34 * d, C.alpha(k, 0.25f * glow), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, 34 * d, p); p.shader = null
        val facing = if (cos(t * 0.25f + i * 1.9f) > 0) 1f else -1f
        canvas.save(); canvas.translate(x, y); canvas.scale(facing, 1f)
        p.color = mixC(k, Color.BLACK, 0.35f)
        when (c.kind) {
            0 -> { canvas.drawOval(-12 * d, -5 * d, 12 * d, 5 * d, p); path.reset(); path.moveTo(-10 * d, 0f); path.lineTo(-18 * d, -6 * d); path.lineTo(-18 * d, 6 * d); path.close(); canvas.drawPath(path, p)
                p.color = C.alpha(k, glow); for (j in 0..4) canvas.drawCircle(-6 * d + j * 4 * d, 3 * d, 1.1f * d, p) }
            1 -> { canvas.drawOval(-12 * d, -4 * d, 12 * d, 5 * d, p); p.color = C.alpha(k, 0.35f); canvas.drawOval(0f, -10 * d, 13 * d, 2 * d, p)
                p.color = col("#3cf0d0"); canvas.drawCircle(6 * d, -4 * d, 1.8f * d, p); canvas.drawCircle(9 * d, -4 * d, 1.8f * d, p) }
            2 -> { canvas.drawOval(-4 * d, -12 * d, 10 * d, 0f, p); path.reset(); path.moveTo(-6 * d, -2 * d); path.quadTo(3 * d, 16 * d, 14 * d, -2 * d); path.close(); canvas.drawPath(path, p)
                p.color = C.alpha(k, glow); canvas.drawCircle(1 * d, -9 * d, 1.6f * d, p); canvas.drawCircle(7 * d, -9 * d, 1.6f * d, p) }
            3 -> { p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; path.reset(); path.moveTo(4 * d, 0f)
                for (j in 1..10) path.lineTo(4 * d - j * 3.5f * d, sin(t * 3 + j * 0.8f) * 3 * d); canvas.drawPath(path, p); p.style = Paint.Style.FILL
                path.reset(); path.moveTo(2 * d, 0f); path.lineTo(16 * d, -8 * d); path.lineTo(16 * d, 8 * d); path.close(); canvas.drawPath(path, p)
                p.color = C.alpha(k, glow); canvas.drawCircle(4 * d - 36 * d, sin(t * 3 + 8f) * 3 * d, 2 * d, p) }
            4 -> { canvas.drawCircle(0f, 0f, 10 * d, p); p.color = col("#e8e8e8"); for (j in 0..3) { path.reset(); path.moveTo(4 * d + j * 2 * d, 3 * d); path.lineTo(5 * d + j * 2 * d, 6 * d); path.lineTo(6 * d + j * 2 * d, 3 * d); path.close(); canvas.drawPath(path, p) }
                p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = mixC(k, Color.BLACK, 0.4f); canvas.drawLine(2 * d, -9 * d, 12 * d, -18 * d, p); p.style = Paint.Style.FILL
                p.color = C.alpha(k, glow); canvas.drawCircle(13 * d, -18 * d, 3 * d, p) }
            5 -> { canvas.drawCircle(0f, -2 * d, 9 * d, p); p.color = mixC(k, Color.BLACK, 0.2f)
                val flap = sin(t * 4 + i) * 3 * d
                canvas.drawOval(-15 * d, -8 * d - flap, -6 * d, -2 * d, p); canvas.drawOval(6 * d, -8 * d - flap, 15 * d, -2 * d, p)
                p.color = mixC(k, Color.BLACK, 0.35f); for (j in -3..3) canvas.drawRect(j * 2.4f * d - 1 * d, 4 * d, j * 2.4f * d + 1 * d, 12 * d + abs(sin(t * 3 + j)) * 3 * d, p)
                p.color = Color.BLACK; canvas.drawCircle(-3 * d, -3 * d, 1.3f * d, p); canvas.drawCircle(3 * d, -3 * d, 1.3f * d, p) }
            6 -> { canvas.drawRoundRect(-12 * d, -6 * d, 12 * d, 6 * d, 6 * d, 6 * d, p); for (j in -2..2) canvas.drawRect(j * 4.5f * d - 1 * d, 5 * d, j * 4.5f * d + 1 * d, 10 * d + sin(t * 4 + j) * 1.5f * d, p)
                canvas.drawRect(6 * d, -12 * d, 8 * d, -5 * d, p); canvas.drawRect(9 * d, -11 * d, 11 * d, -5 * d, p) }
            else -> { p.style = Paint.Style.STROKE; p.strokeWidth = 4 * d; canvas.drawArc(-10 * d, -8 * d, 10 * d, 10 * d, 200f, 140f, false, p)
                p.strokeWidth = 1 * d; for (j in 0..4) canvas.drawLine(-6 * d + j * 3 * d, 2 * d, -7 * d + j * 3 * d, 7 * d, p); canvas.drawLine(8 * d, -4 * d, 16 * d, -10 * d, p)
                p.style = Paint.Style.FILL }
        }
        canvas.restore()
    }
}

internal fun MainActivity.dive() {
    val v = DiveView(this)
    val fact = caption("Hold anywhere on the water to dive. The deeper you go, the faster you sink.")
    val logBox = col()
    fun fillLog() {
        logBox.removeAllViews()
        val got = Abyss.logged(this)
        Abyss.ALL.forEach { c ->
            val r = row()
            r.addView(dot(if (c.name in got) Color.parseColor(c.color) else C.MUTED, 10), lin(dp(10), dp(10)).apply { setMargins(0, 0, dp(10), 0) })
            val t = col()
            t.addView(tv(if (c.name in got) c.name else "???", 14f, if (c.name in got) C.TEXT else C.TEXT_MUTED, bold = true))
            t.addView(caption(if (c.name in got) "about ${"%,d".format(c.depth)} m · ${c.fact}" else "somewhere around ${"%,d".format(c.depth)} m"))
            r.addView(t, lin(0, -2, 1f))
            logBox.addView(r, lpm(0, 10))
        }
    }
    var hadal = false
    v.onDepth = { m -> if (m >= 6000f && !hadal) { hadal = true; achieve("hadal") } }
    v.onLog = { c ->
        val n = Abyss.log(this, c.name)
        fact.text = "${c.name}: ${c.fact}"
        achieve("first_log"); if (n >= Abyss.ALL.size) achieve("full_log")
        fillLog()
    }
    content.addView(v, lin(-1, dp(420)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(fact, lpm(0, 12))
    content.addView(label("Creature log"), lpm(4, 8))
    content.addView(logBox, lpm(0, 24))
    fillLog()
}

// =================================================================== Cottage Garden: the garden bed

object Bed {
    const val GROW = 60 * 60 * 1000L
    const val BOOST = 10 * 60 * 1000L
    const val COOL = 5 * 60 * 1000L
    val TYPES = listOf("Tulip", "Sunflower", "Carrot", "Tomato", "Lavender", "Strawberry", "Daisy", "Pumpkin")
    class Plot(val type: Int, val planted: Long, val boost: Long, val watered: Long) {
        fun grown(now: Long) = ((now - planted + boost).toFloat() / GROW).coerceIn(0f, 1f)
        fun wet(now: Long) = now - watered < COOL
        override fun toString() = "$type,$planted,$boost,$watered"
    }
    fun plural(t: String, n: Int): String {
        val s = t.lowercase()
        return if (n == 1) s else when { s.endsWith("y") -> s.dropLast(1) + "ies"; s.endsWith("o") -> s + "es"; else -> s + "s" }
    }
    private fun prefs(c: Context) = c.getSharedPreferences("garden", Context.MODE_PRIVATE)
    fun load(c: Context): Array<Plot?> = Array(9) { i ->
        prefs(c).getString("p$i", null)?.split(',')?.takeIf { it.size == 4 }?.let { s ->
            try { Plot(s[0].toInt().coerceIn(0, TYPES.size - 1), s[1].toLong(), s[2].toLong(), s[3].toLong()) } catch (_: NumberFormatException) { null } }
    }
    fun save(c: Context, i: Int, p: Plot?) { prefs(c).edit().apply { if (p == null) remove("p$i") else putString("p$i", p.toString()) }.apply() }
}

/** A three-by-three bed. Plants grow in real time, even while the app is closed. */
class GardenView(ctx: Context) : Ticking(ctx, 66L) {
    var plots: Array<Bed.Plot?> = arrayOfNulls(9)
    var onPlot: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val splash = FloatArray(9) { -1f }
    init { contentDescription = "Garden bed. Tap a plot to plant, water or pick." }

    fun splash(i: Int) { splash[i] = 0f }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val i = ((e.y / height * 3).toInt().coerceIn(0, 2)) * 3 + (e.x / width * 3).toInt().coerceIn(0, 2)
            performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); onPlot?.invoke(i)
        }
        return true
    }

    override fun tick(s: Float) { for (i in 0..8) if (splash[i] >= 0f) { splash[i] += s; if (splash[i] > 1f) splash[i] = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val now = System.currentTimeMillis()
        p.color = col("#7a5a3a"); canvas.drawRoundRect(0f, 0f, w, h, 12 * d, 12 * d, p)
        val cw = w / 3; val ch = h / 3
        for (i in 0..8) {
            val l = (i % 3) * cw; val tp = (i / 3) * ch
            val pl = plots[i]
            p.color = if (pl != null && pl.wet(now)) col("#3d2a1a") else col("#5c3f26")
            canvas.drawRoundRect(l + 5 * d, tp + 5 * d, l + cw - 5 * d, tp + ch - 5 * d, 8 * d, 8 * d, p)
            p.color = C.alpha(Color.BLACK, 0.12f)
            for (k in 1..3) canvas.drawRect(l + 10 * d, tp + ch * k / 4f, l + cw - 10 * d, tp + ch * k / 4f + 2 * d, p)
            if (pl != null) drawPlant(canvas, pl.type, pl.grown(now), l + cw / 2, tp + ch - 14 * d, minOf(cw, ch), d)
            if (splash[i] >= 0f) { p.color = C.alpha(col("#9ec5ff"), 1f - splash[i])
                for (k in 0..5) canvas.drawCircle(l + cw / 2 + (k - 2.5f) * 8 * d, tp + 20 * d + splash[i] * ch * 0.6f + (k % 2) * 6 * d, 2.2f * d, p) }
        }
    }

    private fun drawPlant(canvas: Canvas, type: Int, g: Float, x: Float, base: Float, size: Float, d: Float) {
        val green = col("#4f9a3e")
        if (g < 0.15f) { p.color = col("#3a2614"); canvas.drawOval(x - 10 * d, base - 5 * d, x + 10 * d, base + 2 * d, p)
            p.color = col("#e8d8b0"); canvas.drawCircle(x, base - 3 * d, 2 * d, p); return }
        val sway = sin(t * 1.5f + x) * 2 * d
        val stem = size * (if (type == 1) 0.7f else if (type == 7 || type == 5 || type == 2) 0.3f else 0.55f) * minOf(1f, g * 1.1f)
        p.color = green; p.strokeWidth = 2.5f * d; p.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(x, base, x + sway, base - stem, p)
        val leaf = 7 * d * minOf(1f, g * 1.5f)
        canvas.drawOval(x - leaf * 1.8f, base - stem * 0.45f - leaf * 0.5f, x, base - stem * 0.45f + leaf * 0.5f, p)
        canvas.drawOval(x, base - stem * 0.6f - leaf * 0.5f, x + leaf * 1.8f, base - stem * 0.6f + leaf * 0.5f, p)
        val tx = x + sway; val ty = base - stem
        if (g < 1f) { p.color = mixC(green, col("#a8d18d"), g); canvas.drawCircle(tx, ty, 3 * d + 3 * d * g, p); return }
        when (type) {
            0 -> { p.color = col("#e8455a"); path.reset(); path.moveTo(tx - 8 * d, ty - 10 * d); path.lineTo(tx - 4 * d, ty - 4 * d); path.lineTo(tx, ty - 10 * d); path.lineTo(tx + 4 * d, ty - 4 * d)
                path.lineTo(tx + 8 * d, ty - 10 * d); path.lineTo(tx + 7 * d, ty + 2 * d); path.quadTo(tx, ty + 6 * d, tx - 7 * d, ty + 2 * d); path.close(); canvas.drawPath(path, p) }
            1 -> { p.color = col("#ffc93c"); for (k in 0 until 12) { val a = k * PI.toFloat() / 6; canvas.drawCircle(tx + cos(a) * 9 * d, ty + sin(a) * 9 * d, 4 * d, p) }
                p.color = col("#6b3e1e"); canvas.drawCircle(tx, ty, 7 * d, p) }
            2 -> { p.color = col("#ff8c2a"); path.reset(); path.moveTo(x - 6 * d, base); path.lineTo(x + 6 * d, base); path.lineTo(x, base + 8 * d); path.close(); canvas.drawPath(path, p)
                p.color = green; for (k in -1..1) canvas.drawLine(x, base - 2 * d, x + k * 7 * d + sway, base - stem - 6 * d, p) }
            3 -> { p.color = col("#e23b2e"); canvas.drawCircle(tx - 7 * d, ty + 4 * d, 5 * d, p); canvas.drawCircle(tx + 6 * d, ty + 8 * d, 5 * d, p); canvas.drawCircle(tx, ty - 4 * d, 5 * d, p) }
            4 -> { p.color = col("#9b7fd4"); for (k in -1..1) for (j in 0..4) canvas.drawCircle(tx + k * 6 * d, ty - j * 3.5f * d + abs(k) * 4 * d, 2.2f * d, p) }
            5 -> { p.color = col("#e8455a"); for (k in -1..1 step 2) { path.reset(); val bx = x + k * 9 * d; val by = base - 4 * d
                path.moveTo(bx - 4 * d, by - 3 * d); path.lineTo(bx + 4 * d, by - 3 * d); path.lineTo(bx, by + 5 * d); path.close(); canvas.drawPath(path, p)
                canvas.drawCircle(bx, by - 2 * d, 4 * d, p) }
                p.color = col("#ffe9a8"); canvas.drawCircle(x - 9 * d, base - 6 * d, 0.8f * d, p); canvas.drawCircle(x + 9 * d, base - 5 * d, 0.8f * d, p) }
            6 -> { p.color = Color.WHITE; for (k in 0 until 10) { val a = k * PI.toFloat() / 5; canvas.drawOval(tx + cos(a) * 7 * d - 3 * d, ty + sin(a) * 7 * d - 3 * d, tx + cos(a) * 7 * d + 3 * d, ty + sin(a) * 7 * d + 3 * d, p) }
                p.color = col("#ffd23f"); canvas.drawCircle(tx, ty, 4 * d, p) }
            else -> { p.color = col("#f08a24"); canvas.drawOval(x - 18 * d, base - 20 * d, x + 18 * d, base + 2 * d, p)
                p.color = col("#d06f14"); for (k in -1..1) canvas.drawOval(x + k * 8 * d - 4 * d, base - 20 * d, x + k * 8 * d + 4 * d, base + 2 * d, p)
                p.color = col("#5a7a2a"); canvas.drawRect(x - 2 * d, base - 26 * d, x + 2 * d, base - 19 * d, p) }
        }
    }
}

internal fun MainActivity.gardenBed() {
    val v = GardenView(this)
    v.plots = Bed.load(this)
    val info = caption("Pick a seed below, then tap an empty plot.")
    val basket = caption("")
    var seed = 0
    fun refreshBasket() {
        val parts = Bed.TYPES.mapNotNull { t -> val n = Achievements.count(this, "picked_" + t.lowercase()); if (n > 0) "$n ${Bed.plural(t, n)}" else null }
        basket.text = if (parts.isEmpty()) "Basket: empty" else "Basket: " + parts.joinToString(", ")
        val now = System.currentTimeMillis()
        if (v.plots.all { it != null && it.grown(now) >= 1f }) achieve("full_bed")
    }
    fun mins(ms: Long) = maxOf(1L, ms / 60000L)
    v.onPlot = { i ->
        val now = System.currentTimeMillis()
        val pl = v.plots[i]
        when {
            pl == null -> {
                val np = Bed.Plot(seed, now, 0L, 0L); v.plots[i] = np; Bed.save(this, i, np)
                info.text = "Planted ${Bed.TYPES[seed].lowercase()}. Grown in about an hour; water it to hurry it along."
                achieve("first_sprout")
            }
            pl.grown(now) >= 1f -> {
                v.plots[i] = null; Bed.save(this, i, null)
                val name = Bed.TYPES[pl.type]
                Achievements.bump(this, "picked_" + name.lowercase())
                val n = Achievements.bump(this, "picked")
                if (n >= 10) achieve("green_thumb")
                if (pl.type == 7) achieve("giant_pumpkin")
                info.text = "Picked a ${name.lowercase()}." + if (pl.type == 7) " It's enormous." else ""
            }
            pl.wet(now) -> info.text = "Already watered. Try again in ${mins(Bed.COOL - (now - pl.watered))} min."
            else -> {
                val np = Bed.Plot(pl.type, pl.planted, pl.boost + Bed.BOOST, now); v.plots[i] = np; Bed.save(this, i, np); v.splash(i)
                val left = ((1f - np.grown(now)) * Bed.GROW).toLong()
                info.text = if (left <= 0L) "Watered. The ${Bed.TYPES[pl.type].lowercase()} is ready to pick!" else "Watered the ${Bed.TYPES[pl.type].lowercase()}. About ${mins(left)} min to go."
            }
        }
        refreshBasket(); v.invalidate()
    }
    content.addView(v, lin(-1, dp(330)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 8))
    val seeds = android.widget.FrameLayout(this)
    fun seedRow() { seeds.removeAllViews(); seeds.addView(chipRow(Bed.TYPES.mapIndexed { i, n -> chip(n, seed == i) { seed = i; seedRow() } })) }
    seedRow()
    content.addView(seeds, lpm(0, 8))
    content.addView(basket, lpm(0, 8))
    content.addView(caption("Plants keep growing while you're away. Each watering takes ten minutes off; a plot can be watered every five minutes."), lpm(0, 24))
    refreshBasket()
}

// =================================================================== Rainy Day: the foggy window

object RainLevel {
    @Volatile var level = 1
    private var loaded = false
    val NAMES = listOf("Drizzle", "Rain", "Downpour", "Storm")
    fun load(c: Context) { if (!loaded) { level = looks(c).getInt("rain", 1).coerceIn(0, 3); loaded = true } }
    fun set(c: Context, l: Int) { level = l.coerceIn(0, 3); loaded = true; looks(c).edit().putInt("rain", level).apply() }
}

/** A window fogged on the inside, rain on the outside. Draw in the fog; it slowly comes back. */
class FogWindow(ctx: Context) : SoundView(ctx, 40L) {
    var onWipe: (() -> Unit)? = null
    var onStorm: (() -> Unit)? = null
    var onLinger: (() -> Unit)? = null
    private var fog: Bitmap? = null
    private var fogC: Canvas? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wipe = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()
    private var lx = 0f; private var ly = 0f
    private var wiped = 0f
    private var refog = 0f
    private var flash = 0f
    private var nextBolt = 6f
    private var stay = 0f
    private val rnd = java.util.Random()
    private val dst = RectF()
    // rain noise, on the sound thread
    private var lp1 = 0f; private var lp2 = 0f; private var drip = 0f
    private val nr = java.util.Random(4)
    init { contentDescription = "A foggy window. Draw on it with your finger." }

    private val rainSound: (FloatArray) -> Unit = { buf ->
        val lv = RainLevel.level
        val g = floatArrayOf(0.12f, 0.25f, 0.42f, 0.55f)[lv]
        for (i in buf.indices) {
            val n = nr.nextFloat() * 2 - 1
            lp1 += (n - lp1) * 0.35f; lp2 += (lp1 - lp2) * 0.2f
            if (nr.nextFloat() < 0.0004f * (lv + 1)) drip = 0.6f
            buf[i] += (lp1 - lp2 * 0.6f) * g + n * drip * 0.3f
            drip *= 0.93f
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); RainLevel.load(context); synth.gen = rainSound }
    override fun resumed() { synth.gen = rainSound }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        fog?.recycle()
        val b = Bitmap.createBitmap(maxOf(1, w / 2), maxOf(1, h / 2), Bitmap.Config.ARGB_8888)
        b.eraseColor(C.alpha(col("#c9d3de"), 0.82f))
        fog = b; fogC = Canvas(b)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val c = fogC ?: return true
        val d = resources.displayMetrics.density
        wipe.strokeWidth = 14 * d
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); lx = e.x / 2; ly = e.y / 2; c.drawPoint(lx, ly, wipe) }
            MotionEvent.ACTION_MOVE -> { val x = e.x / 2; val y = e.y / 2; c.drawLine(lx, ly, x, y, wipe); wiped += hypot(x - lx, y - ly); lx = x; ly = y
                if (wiped > 600 * d) { wiped = -1e9f; onWipe?.invoke() } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate()
        return true
    }

    fun clearFog() { fogC?.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR); invalidate() }

    override fun tick(s: Float) {
        refog += s
        if (refog > 0.6f) { refog = 0f; fogC?.drawColor(C.alpha(col("#c9d3de"), 0.022f)) }
        stay += s; if (stay > 180f) { stay = -1e9f; onLinger?.invoke() }
        if (flash > 0f) flash -= s * 1.8f
        if (RainLevel.level == 3) {
            nextBolt -= s
            if (nextBolt <= 0f) { nextBolt = 7f + rnd.nextFloat() * 12f; flash = 1f; postDelayed({ synth.play(Sounds.thunder, 0.9f) }, 400L + rnd.nextInt(900)); onStorm?.invoke() }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val lv = RainLevel.level
        // the night outside
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#1b2438"), col("#3a3f55"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        val r = java.util.Random(31)
        // buildings
        var bx = 0f
        while (bx < w) {
            val bw = (30 + r.nextFloat() * 50) * d; val bh = h * (0.3f + r.nextFloat() * 0.45f)
            p.color = mixC(col("#121828"), col("#1d2438"), r.nextFloat()); canvas.drawRect(bx, h - bh, bx + bw, h, p)
            var wy = h - bh + 8 * d
            while (wy < h - 8 * d) { var wx = bx + 5 * d; while (wx < bx + bw - 8 * d) {
                if (r.nextFloat() < 0.35f) { p.color = C.alpha(col("#ffd27a"), 0.55f + r.nextFloat() * 0.3f); canvas.drawRect(wx, wy, wx + 5 * d, wy + 7 * d, p) }
                wx += 10 * d }; wy += 13 * d }
            bx += bw + 4 * d
        }
        // blurry lights
        repeat(12) {
            val x = r.nextFloat() * w; val y = h * (0.5f + r.nextFloat() * 0.5f); val rad = (14 + r.nextFloat() * 22) * d
            val c = intArrayOf(col("#ff9e5e"), col("#ffd27a"), col("#7ab8ff"), col("#ff6b8a"))[it % 4]
            p.shader = RadialGradient(x, y, rad, C.alpha(c, 0.45f), Color.TRANSPARENT, Shader.TileMode.CLAMP); canvas.drawCircle(x, y, rad, p)
        }
        p.shader = null
        // rain outside
        p.strokeWidth = 1 * d; p.color = C.alpha(col("#aac0e0"), 0.35f)
        repeat(intArrayOf(25, 60, 110, 170)[lv]) {
            val x = r.nextFloat() * w; val sp = (500 + r.nextFloat() * 400) * d
            val y = (r.nextFloat() * h + t * sp) % (h + 30 * d) - 15 * d
            canvas.drawLine(x, y, x - (if (lv == 3) 5 else 2) * d, y + 12 * d, p)
        }
        if (flash > 0f) { p.color = C.alpha(Color.WHITE, 0.5f * flash); canvas.drawRect(0f, 0f, w, h, p) }
        // the fog
        fog?.let { dst.set(0f, 0f, w, h); canvas.drawBitmap(it, null, dst, p.apply { isFilterBitmap = true; alpha = 255 }) }
        // drops on the glass, running down
        repeat(26) {
            val x = r.nextFloat() * w; val speed = (4 + r.nextFloat() * 20) * d
            val y = (r.nextFloat() * h + t * speed) % (h + 20 * d) - 10 * d
            val rad = (1.5f + r.nextFloat() * 2.5f) * d
            p.color = C.alpha(Color.WHITE, 0.08f); canvas.drawRect(x - rad * 0.4f, y - 40 * d, x + rad * 0.4f, y, p)
            p.color = C.alpha(col("#e6eef8"), 0.55f); canvas.drawCircle(x, y, rad, p)
            p.color = C.alpha(Color.WHITE, 0.8f); canvas.drawCircle(x - rad * 0.3f, y - rad * 0.3f, rad * 0.3f, p)
        }
        // the frame
        p.color = col("#3b2f2a")
        canvas.drawRect(w / 2 - 4 * d, 0f, w / 2 + 4 * d, h, p); canvas.drawRect(0f, h / 2 - 4 * d, w, h / 2 + 4 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 10 * d; canvas.drawRect(0f, 0f, w, h, p); p.style = Paint.Style.FILL
    }
}

internal fun MainActivity.foggyWindow() {
    val win = FogWindow(this)
    win.onWipe = { achieve("fog_doodle") }
    win.onStorm = { achieve("storm_chaser") }
    win.onLinger = { achieve("rain_listener") }
    content.addView(win, lin(-1, dp(400)).apply { setMargins(0, 0, 0, dp(10)) })
    val levels = android.widget.FrameLayout(this)
    fun levelRow() { levels.removeAllViews(); levels.addView(chipRow(RainLevel.NAMES.mapIndexed { i, n -> chip(n, RainLevel.level == i) { RainLevel.set(this, i); levelRow() } })) }
    levelRow()
    content.addView(levels, lpm(0, 8))
    val r = row()
    r.addView(Btn(this, "Wipe the window", Btn.QUIET).tap { win.clearFog() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(caption("The rain you pick here falls behind the whole app while Rainy Day is on. Turn the volume up for the sound of it."), lpm(0, 24))
}
