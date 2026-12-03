package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/*
 * ASMR Mom: a parody of soft-spoken "personal attention" ASMR videos, starring a doting mom who
 * whispers, worries whether you've eaten, pins your notes to the fridge, and keeps reminding you
 * to like and subscribe. The cat is the fluffy windscreen on the microphone. Wholesome on purpose.
 */

private fun col(hex: String) = Color.parseColor(hex)

/** Things mom whispers. */
object Mom {
    val LINES = listOf(
        "shhh… you're doing so well…", "did you drink water today?…", "let me just… save your notes for you…",
        "you work so hard, sweetie…", "i'm just going to… tap on the card… like this…", "is that a jacket?… it's cold out…",
        "close your eyes… no, not while you're typing…", "mom's so proud of you…", "you never call…",
        "did you eat?… a real meal?…", "let me fix your hair… there…", "don't forget to like and subscribe…",
        "you can tell mom anything… it stays on the card…", "shhh… the notes are safe…", "remember to sleep, okay?…",
        "this video is sponsored by… your own NFC card…")
    val COMMENTS = listOf(
        "i fell asleep at 2:14 💤", "she told me to drink water and i did", "who else is using this to study",
        "mom said she's proud of me and i'm not crying you are", "the cat mic is SO fluffy", "10/10 tingles. would get my notes saved again",
        "the \"you never call\" at 4:20 was personal", "anyone else's mom also asks if they ate", "the crinkles at 7:03 🤌",
        "she pinned my note to the fridge 😭", "watching this instead of calling my actual mom (sorry mom)")
    val TRIGGERS = listOf("Tapping", "Crinkles", "Brushing", "Shhh", "Page turn", "Rain stick", "Wood blocks", "Water drops")
}

/** Gentle sounds, made in code. */
private object Tingles {
    private const val R = Synth.RATE
    private fun buf(s: Float) = FloatArray((R * s).toInt())

    private fun tapAt(b: FloatArray, at: Int, hz: Float, g: Float) {
        val n = (R * 0.08f).toInt(); val rnd = java.util.Random(at.toLong())
        for (i in 0 until n) { val k = at + i; if (k >= b.size) break; val t = i.toFloat() / R
            b[k] += ((rnd.nextFloat() * 2 - 1) * exp(-t * 900) * 0.6f + sin(2 * PI * hz * t).toFloat() * exp(-t * 70)) * g }
    }
    val tapping: FloatArray by lazy { val b = buf(1.1f); val r = java.util.Random(7); var at = 0
        repeat(9) { tapAt(b, at, 1500f + r.nextFloat() * 900f, 0.35f); at += (R * (0.08f + r.nextFloat() * 0.07f)).toInt() }; b }
    val crinkle: FloatArray by lazy { val b = buf(0.9f); val r = java.util.Random(3); var last = 0f
        for (i in b.indices) { val t = i.toFloat() / R; val env = sin(PI * t / 0.9).toFloat()
            val n = r.nextFloat() * 2 - 1
            if (r.nextFloat() < 0.02f) b[i] = (n - last) * 0.9f * env else b[i] = (n - last) * 0.05f * env; last = n }; b }
    val brushing: FloatArray by lazy { val b = buf(1.4f); val r = java.util.Random(5); var lp = 0f
        for (i in b.indices) { val t = i.toFloat() / R; lp += ((r.nextFloat() * 2 - 1) - lp) * 0.25f
            val stroke = abs(sin(PI * t / 0.7)).toFloat(); b[i] = lp * stroke * 0.9f }; b }
    val shh: FloatArray by lazy { val b = buf(1.3f); val r = java.util.Random(9); var lp1 = 0f; var lp2 = 0f
        for (i in b.indices) { val t = i.toFloat() / R; val n = r.nextFloat() * 2 - 1
            lp1 += (n - lp1) * 0.6f; lp2 += (lp1 - lp2) * 0.15f
            val env = minOf(1f, t * 5) * minOf(1f, (1.3f - t) * 3); b[i] = (lp1 - lp2) * env * 0.55f }; b }
    val page: FloatArray by lazy { val b = buf(0.6f); val r = java.util.Random(11); var lp = 0f
        for (i in b.indices) { val t = i.toFloat() / R; lp += ((r.nextFloat() * 2 - 1) - lp) * 0.4f
            val env = if (t < 0.45f) t / 0.45f * 0.4f else exp(-(t - 0.45f) * 30) * 1.2f; b[i] = lp * env }; b }
    val rainStick: FloatArray by lazy { val b = buf(2.2f); val r = java.util.Random(13)
        for (i in b.indices) { val t = i.toFloat() / R; val dens = 0.004f * exp(-t * 1.2f)
            if (r.nextFloat() < dens) { val hz = 2500f + r.nextFloat() * 3000f; val g = 0.25f * exp(-t * 0.8f)
                for (j in 0 until 200) { if (i + j >= b.size) break; b[i + j] += sin(2 * PI * hz * j / R).toFloat() * exp(-j / 40f) * g } } }; b }
    val woodBlocks: FloatArray by lazy { val b = buf(0.6f)
        for ((at, hz) in listOf(0 to 880f, (R * 0.25f).toInt() to 1170f)) for (j in 0 until (R * 0.2f).toInt()) {
            if (at + j >= b.size) break; val t = j.toFloat() / R; b[at + j] += sin(2 * PI * hz * t).toFloat() * exp(-t * 45) * 0.6f }; b }
    val drops: FloatArray by lazy { val b = buf(1.2f); var at = 0
        for (k in 0..2) { var ph = 0.0
            for (j in 0 until (R * 0.12f).toInt()) { if (at + j >= b.size) break; val t = j.toFloat() / R
                ph += 2 * PI * (500 + 1400 * (1 - exp(-t * 40))) * (1 + k * 0.15) / R; b[at + j] += (sin(ph) * exp(-t * 30.0) * 0.45).toFloat() }
            at += (R * (0.3f + k * 0.08f)).toInt() }; b }

    val ALL by lazy { listOf(tapping, crinkle, brushing, shh, page, rainStick, woodBlocks, drops) }
}

// =================================================================== the home screen

/** The set: a ring light and the microphone, whose fluffy windscreen is the cat. Tap for tingles. */
class MicHero(ctx: Context) : TapHero(ctx, Personality.Say.MIC_DESC) {
    var onTingle: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private var tingle = -1f
    private var line = Mom.LINES.random()
    private var blink = 0f
    private val rnd = java.util.Random()

    override fun tap() { tingle = 0f; line = Mom.LINES.random(); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onTingle?.invoke() }
    override fun tick(s: Float) {
        if (tingle >= 0f) { tingle += s / 2.6f; if (tingle > 1f) tingle = -1f }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.006f) 0.14f else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#3b2d3d"); canvas.drawRoundRect(0f, 0f, w, h, 16 * d, 16 * d, p)
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // fairy lights and the ring light
        for (k in 0 until 14) { val x = (k + 0.5f) * w / 14; val y = 14 * d + sin(k * 0.9f) * 5 * d; val tw = sin(t * 1.5f + k) * 0.5f + 0.5f
            p.color = C.alpha(col("#ffd7a8"), 0.4f + tw * 0.5f); canvas.drawCircle(x, y, 2.2f * d, p) }
        val cx = w / 2; val cy = h * 0.46f; val rr = h * 0.33f
        p.shader = RadialGradient(cx, cy, rr * 1.5f, C.alpha(col("#ffd9ef"), 0.35f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, rr * 1.5f, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 7 * d; p.color = col("#fff3fa"); canvas.drawCircle(cx, cy, rr, p); p.style = Paint.Style.FILL
        // the stand
        p.color = col("#8a7a8c"); canvas.drawRect(cx - 2.5f * d, cy + 24 * d, cx + 2.5f * d, h, p)
        canvas.drawRoundRect(cx - 9 * d, cy + 14 * d, cx + 9 * d, cy + 30 * d, 4 * d, 4 * d, p)
        // the cat, as a fluffy windscreen
        val fr = 30 * d
        p.color = col("#17121a")
        canvas.drawCircle(cx, cy, fr, p)
        p.strokeWidth = 1.8f * d; p.strokeCap = Paint.Cap.ROUND
        for (k in 0 until 90) {
            val a = k * 2 * PI.toFloat() / 90; val wob = sin(t * 2.5f + k * 1.3f) * 0.12f
            val l = (6 + (k * 7 % 5)) * d
            canvas.drawLine(cx + cos(a) * fr * 0.9f, cy + sin(a) * fr * 0.9f, cx + cos(a + wob) * (fr + l), cy + sin(a + wob) * (fr + l), p)
        }
        path.reset(); path.moveTo(cx - 24 * d, cy - 18 * d); path.lineTo(cx - 20 * d, cy - 44 * d); path.lineTo(cx - 6 * d, cy - 28 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(cx + 24 * d, cy - 18 * d); path.lineTo(cx + 20 * d, cy - 44 * d); path.lineTo(cx + 6 * d, cy - 28 * d); path.close(); canvas.drawPath(path, p)
        p.color = C.AMBER
        val eh = if (blink > 0f) 0.6f * d else if (tingle >= 0f) 1.4f * d else 4 * d
        canvas.drawOval(cx - 13 * d, cy - 4 * d - eh, cx - 5 * d, cy - 4 * d + eh, p); canvas.drawOval(cx + 5 * d, cy - 4 * d - eh, cx + 13 * d, cy - 4 * d + eh, p)
        // REC and viewers
        txt.textSize = 11 * d; txt.typeface = Typeface.DEFAULT_BOLD; txt.textAlign = Paint.Align.LEFT
        if (((t * 1.2f).toInt() % 2) == 0) { p.color = col("#ff4d6d"); canvas.drawCircle(14 * d, 32 * d, 4 * d, p) }
        txt.color = Color.WHITE
        val sec = (t + 754).toInt()
        canvas.drawText("REC %d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60), 22 * d, 36 * d, txt)
        txt.textAlign = Paint.Align.RIGHT; txt.color = C.alpha(Color.WHITE, 0.8f)
        canvas.drawText("👁 ${"%,d".format(2341 + ((t * 0.7f).toInt() % 40))} watching", w - 12 * d, 36 * d, txt)
        // tingles and the whisper
        if (tingle >= 0f) {
            for (k in 0 until 16) {
                val a = k * 2 * PI.toFloat() / 16 + tingle; val dist = (fr + 10 * d) + tingle * w * 0.35f
                p.color = C.alpha(if (k % 2 == 0) col("#ffb3d9") else col("#c9b6ff"), 1f - tingle)
                val sx = cx + cos(a) * dist; val sy = cy + sin(a) * dist * 0.7f
                canvas.drawCircle(sx, sy, 2.4f * d * (1 - tingle * 0.5f), p)
            }
            txt.textAlign = Paint.Align.CENTER; txt.typeface = Typeface.create("serif", Typeface.ITALIC); txt.textSize = 15 * d
            txt.color = C.alpha(Color.WHITE, minOf(1f, (1f - tingle) * 2f))
            canvas.drawText(line, w / 2, h - 18 * d, txt)
        } else {
            txt.textAlign = Paint.Align.CENTER; txt.typeface = Typeface.create("serif", Typeface.ITALIC); txt.textSize = 13 * d
            txt.color = C.alpha(Color.WHITE, 0.55f); canvas.drawText("tap for tingles…", w / 2, h - 18 * d, txt)
        }
        canvas.restore()
    }
}

/** Soft, out-of-focus lights drifting very slowly. */
class SoftGlow(ctx: Context) : Ticking(ctx, 66L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(21)
        val tt = if (calm) 0f else t
        repeat(9) {
            val x = (r.nextFloat() * w + sin(tt * 0.1f + it) * 30 * d)
            val y = (r.nextFloat() * h + tt * (4 + it) * d) % (h + 160 * d) - 80 * d
            val rad = (50 + r.nextFloat() * 90) * d
            val c = intArrayOf(col("#ffc6e2"), col("#d9c8ff"), col("#ffe3c4"))[it % 3]
            p.shader = RadialGradient(x, y, rad, C.alpha(c, 0.4f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, rad, p)
        }
        p.shader = null
    }
}

/** A little cloud that says shhh. Tap it and it whispers something nice. */
class ShhCloud(ctx: Context) : Cruiser(ctx, "A little cloud whispering shhh. Tap it.", 16f, 12f) {
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("serif", Typeface.ITALIC) }
    private var say = Mom.LINES.random()
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val puff = if (r >= 0f) 1f + sin(r * PI.toFloat()) * 0.25f else 1f + sin(t * 2) * 0.04f
        val cy = y + 4 * d + sin(t * 1.4f) * 3 * d
        p.color = col("#fff5fb")
        for ((ox, oy, rad) in listOf(Triple(-14f, 2f, 10f), Triple(0f, -4f, 14f), Triple(14f, 2f, 10f), Triple(0f, 6f, 10f)))
            canvas.drawCircle(x + ox * d * puff, cy + oy * d * puff, rad * d * puff, p)
        p.color = col("#3b2d3d")
        canvas.drawCircle(x - 6 * d, cy - 1 * d, 1.3f * d, p); canvas.drawCircle(x + 6 * d, cy - 1 * d, 1.3f * d, p)
        canvas.drawOval(x - 2 * d, cy + 3 * d, x + 2 * d, cy + 6 * d, p)
        txt.textSize = 11 * d; txt.color = C.SUBTEXT
        if (r >= 0f) {
            if (r < 0.05f) say = Mom.LINES.random()
            txt.color = C.alpha(C.TEXT, minOf(1f, (1f - r) * 2))
            canvas.drawText(say, x.coerceIn(90 * d, maxOf(90 * d, width - 90 * d)), cy - 22 * d, txt)
        } else canvas.drawText("shhh…", x + 30 * d, cy - 12 * d, txt)
    }
}

// =================================================================== the tingle board

/** The video: the set, a scrolling timestamp, captions, a tingle meter, and the sounds. */
class AsmrPlayer(ctx: Context) : SoundView(ctx) {
    var onTrigger: ((Int) -> Unit)? = null
    var onAsleep: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private var meter = 0f
    private var caption = "hi sweetie… welcome back to the channel…"
    private var capT = 0f
    private var since = 0f
    private var asleep = false
    private var sparkle = -1f
    private var last = -1

    init { contentDescription = "A cozy ASMR video. Use the trigger buttons below." }

    fun trigger(i: Int) {
        synth.play(Tingles.ALL[i], 0.9f)
        meter = minOf(1f, meter + 0.18f); sparkle = 0f; since = 0f; last = i
        if (asleep) { asleep = false; caption = "oh!… you're awake… did you sleep okay?…" }
        else caption = when (i) {
            0 -> "i'm just going to… tap… on your card…"; 1 -> "listen to this… crinkly… crinkly…"
            2 -> "let me brush the mic… so fluffy…"; 3 -> "shhhhhh…"; 4 -> "turning the page… of your notes… (not reading them)…"
            5 -> "rain stick… like rain… but in a stick…"; 6 -> "tok… tok…"; else -> "drip… drop… did you drink water today?…"
        }
        capT = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onTrigger?.invoke(i)
    }

    override fun tick(s: Float) {
        meter = maxOf(0f, meter - s * 0.04f)
        capT += s; since += s
        if (capT > 6f && !asleep) { caption = Mom.LINES.random(); capT = 0f }
        if (!asleep && since > 90f) { asleep = true; caption = "you fell asleep… mom put a blanket on you…"; onAsleep?.invoke() }
        if (sparkle >= 0f) { sparkle += s / 1.5f; if (sparkle > 1f) sparkle = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#3b2d3d"); canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p)
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        val cx = w / 2; val cy = h * 0.42f
        p.shader = RadialGradient(cx, cy, h * 0.5f, C.alpha(col("#ffd9ef"), 0.3f + meter * 0.2f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, h * 0.5f, p); p.shader = null
        // the mic-cat, smaller, bobbing to the meter
        val fr = 26 * d * (1 + meter * 0.06f)
        p.color = col("#8a7a8c"); canvas.drawRect(cx - 2 * d, cy + fr, cx + 2 * d, h * 0.8f, p)
        p.color = col("#17121a"); canvas.drawCircle(cx, cy, fr, p)
        p.strokeWidth = 1.6f * d; p.strokeCap = Paint.Cap.ROUND
        for (k in 0 until 80) { val a = k * 2 * PI.toFloat() / 80; val wob = sin(t * (2f + meter * 6) + k) * (0.1f + meter * 0.15f)
            canvas.drawLine(cx + cos(a) * fr * 0.9f, cy + sin(a) * fr * 0.9f, cx + cos(a + wob) * (fr + 7 * d), cy + sin(a + wob) * (fr + 7 * d), p) }
        path.reset(); path.moveTo(cx - 20 * d, cy - 16 * d); path.lineTo(cx - 17 * d, cy - 38 * d); path.lineTo(cx - 5 * d, cy - 24 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(cx + 20 * d, cy - 16 * d); path.lineTo(cx + 17 * d, cy - 38 * d); path.lineTo(cx + 5 * d, cy - 24 * d); path.close(); canvas.drawPath(path, p)
        p.color = C.AMBER
        val eh = if (asleep) 0.6f * d else 3.4f * d
        canvas.drawOval(cx - 11 * d, cy - 3 * d - eh, cx - 4 * d, cy - 3 * d + eh, p); canvas.drawOval(cx + 4 * d, cy - 3 * d - eh, cx + 11 * d, cy - 3 * d + eh, p)
        if (sparkle >= 0f) for (k in 0 until 12) {
            val a = k * PI.toFloat() / 6 + sparkle * 2; val dist = fr + 8 * d + sparkle * 70 * d
            p.color = C.alpha(if (k % 2 == 0) col("#ffb3d9") else col("#c9b6ff"), 1 - sparkle); canvas.drawCircle(cx + cos(a) * dist, cy + sin(a) * dist * 0.8f, 2.2f * d, p)
        }
        if (asleep) { p.color = C.alpha(Color.BLACK, 0.45f); canvas.drawRect(0f, 0f, w, h, p)
            txt.color = C.alpha(Color.WHITE, 0.6f); txt.textSize = 18 * d; txt.typeface = Typeface.DEFAULT_BOLD
            for (k in 0..2) { val f = ((t * 0.4f + k / 3f) % 1f); canvas.drawText("z", cx + 30 * d + f * 30 * d, cy - 20 * d - f * 40 * d, txt.apply { alpha = ((1 - f) * 160).toInt() }) } }
        // captions
        txt.typeface = Typeface.create("serif", Typeface.ITALIC); txt.textSize = 14 * d; txt.color = Color.WHITE; txt.alpha = (minOf(1f, capT * 2) * 255).toInt()
        p.color = C.alpha(Color.BLACK, 0.45f)
        val tw = txt.measureText(caption) + 20 * d
        canvas.drawRoundRect(cx - tw / 2, h * 0.8f - 4 * d, cx + tw / 2, h * 0.8f + 20 * d, 6 * d, 6 * d, p)
        canvas.drawText(caption, cx, h * 0.8f + 12 * d, txt)
        // the player bar
        val pos = (t % 600f) / 600f
        p.color = C.alpha(Color.WHITE, 0.25f); canvas.drawRect(10 * d, h - 10 * d, w - 10 * d, h - 7 * d, p)
        p.color = col("#ff4d6d"); canvas.drawRect(10 * d, h - 10 * d, 10 * d + (w - 20 * d) * pos, h - 7 * d, p)
        canvas.drawCircle(10 * d + (w - 20 * d) * pos, h - 8.5f * d, 5 * d, p)
        txt.typeface = Typeface.DEFAULT_BOLD; txt.textSize = 10 * d; txt.alpha = 255; txt.textAlign = Paint.Align.LEFT; txt.color = C.alpha(Color.WHITE, 0.8f)
        val sec = (t % 600f).toInt()
        canvas.drawText("%d:%02d / 10:00:00".format(sec / 60, sec % 60), 10 * d, h - 16 * d, txt)
        // the tingle meter
        txt.textAlign = Paint.Align.RIGHT; canvas.drawText("TINGLES", w - 10 * d, 20 * d, txt)
        for (k in 0 until 10) { p.color = if (k / 10f < meter) col("#ffb3d9") else C.alpha(Color.WHITE, 0.15f)
            canvas.drawRoundRect(w - 12 * d - (k + 1) * 9 * d, 26 * d, w - 12 * d - k * 9 * d - 2 * d, 32 * d, 2 * d, 2 * d, p) }
        txt.textAlign = Paint.Align.LEFT; txt.color = C.alpha(Color.WHITE, 0.8f)
        canvas.drawText("✨ 10 hours of mom saving your notes (no talking) (some talking)", 10 * d, 20 * d, txt.apply { textSize = 10 * d })
        canvas.restore()
    }
}

object Channel { val heard = HashSet<Int>(); var subscribed = false }

internal fun MainActivity.tingleBoard() {
    val player = AsmrPlayer(this)
    player.onTrigger = { i ->
        achieve("tingle_board")
        Channel.heard.add(i); if (Channel.heard.size >= Mom.TRIGGERS.size) achieve("all_triggers")
        if (Achievements.bump(this, "tingles") >= 100) achieve("ten_hour")
    }
    player.onAsleep = { achieve("fell_asleep") }
    content.addView(player, lin(-1, dp(300)).apply { setMargins(0, 0, 0, dp(10)) })
    val grid = col()
    Mom.TRIGGERS.chunked(2).forEachIndexed { ri, pair ->
        val r = row()
        pair.forEachIndexed { j, name ->
            val i = ri * 2 + j
            r.addView(Btn(this, name, Btn.QUIET).tap { player.trigger(i) }, lin(0, -2, 1f).apply { if (j == 0) setMargins(0, 0, dp(6), 0) })
        }
        grid.addView(r, lpm(0, 6))
    }
    content.addView(grid, lpm(0, 8))
    val sub = Btn(this, if (Channel.subscribed) "Subscribed 🔔" else "Subscribe")
    sub.tap {
        Channel.subscribed = !Channel.subscribed
        sub.setLabel(if (Channel.subscribed) "Subscribed 🔔" else "Subscribe")
        if (Channel.subscribed) { achieve("subscribed"); snack("mom's so happy… she'll call you… every day…") }
    }
    content.addView(sub, lpm(4, 16))
    content.addView(label("${"%,d".format(Mom.COMMENTS.size * 1000 + 337)} comments"), lpm(4, 8))
    Mom.COMMENTS.shuffled().take(6).forEach { c ->
        val r = row()
        r.addView(dot(C.MUTED, 28), lin(dp(28), dp(28)).apply { setMargins(0, 0, dp(10), 0) })
        val t = col()
        t.addView(tv("@sleepy_listener${(c.length * 37) % 900 + 100}", 12f, C.TEXT_MUTED, bold = true))
        t.addView(tv(c, 14f, C.TEXT))
        t.addView(caption("👍 ${(c.length * 131) % 9000 + 400}"))
        r.addView(t, lin(0, -2, 1f))
        content.addView(r, lpm(0, 12))
    }
    content.addView(caption("All the sounds are made in code. Headphones recommended. Mom recommends a sweater."), lpm(4, 24))
}

// =================================================================== the Look

internal fun asmrLook() = Look(
    logo = R.drawable.ic_asmrcat, pin = R.drawable.ic_magnet, saveAch = "asmr_save",
    heroDp = 240, hero = { a -> MicHero(a).apply { onTingle = { a.achieve("tingles") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#ffb3d9"), col("#e58bc0"), col("#c9b6ff")), col("#efe0ea"), 14, "TINGLES", true) },
    backdrop = { SoftGlow(it) },
    head = Typeface.create("serif", Typeface.ITALIC),
    strip = { a -> ShhCloud(a).apply { onTap = { a.achieve("asmr_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#e5a9cc"), col("#c9b6ff")), 1.6f, 18f, false, true, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#e5c8da")), 1f, 18f, false, false, false)
            else -> null
        }
    },
    pill = Pill("Tingle board", R.drawable.ic_magnet) { it.openLookPage() },
    page = Page("Tingle board", "Pick a trigger. Get comfy. Mom's here.") { it.tingleBoard() },
    hello = listOf("good morning, sweetie… did you eat breakfast?…", "hi honey… drink some water for me…", "it's getting late… hold up a card…", "it's way past your bedtime… shhh…"),
    say = mapOf("HOME_TITLE" to "hold your card up to the mic… nice and slow…", "SAVED" to "saved… good job, sweetie…", "SAVED_SUB" to "mom saved your notes on the card… all tucked in…",
        "WRONG_PASSWORD" to "shhh… that's not the password… it's okay… try again…", "WIPED" to "card wiped… a fresh start… mom's not mad…", "PINNED" to "on the fridge",
        "EMPTY_TITLE" to "nothing here yet… that's okay…", "EMPTY_SUB" to "tap + and tell mom all about it…", "SEARCH_NONE" to "no “%s”… did you look under the couch?…",
        "SEARCH_HINT" to "whisper what you're looking for…", "ACHIEVEMENT" to "mom's so proud · %s", "SETUP_TITLE" to "let's get you all set up, sweetie…",
        "LOCKED_TITLE" to "this one's locked… shhh…", "SAVE_PREPARING" to "getting everything ready for you…", "SAVE_WRITING" to "saving… hold still for me…",
        "BACKED_UP" to "backed up… mom always keeps a spare…", "BURNED" to "all gone… save to clear it from the card…",
        "ROOM_TIGHT" to "the card's getting full, honey… %d%% full · about %d words left", "REPLAY_TOUR" to "watch the tutorial again (no ads, promise)",
        "WIDGET_AWAKE" to "whispering…", "WIDGET_SLEEPY" to "go to sleep…", "WIDGET_HAPPY" to "so proud of you…", "WIDGET_BORED" to "you never call…"),
    titles = mapOf("hello" to "Welcome to the Channel", "first_save" to "First Upload", "saves_10" to "10 Hour Version", "saves_100" to "Ten Million Views",
        "night_owl" to "3 A.M. Tingles", "early_bird" to "Morning Whispers", "streak_7" to "Daily Upload", "pet_1" to "Personal Attention",
        "pet_25" to "Hair Brushing Roleplay", "named" to "Name Tracing", "backup" to "Spare Key Under the Mat", "wiped" to "Fresh Start, Sweetie",
        "full" to "Too Many Tingles", "burned" to "Gone, Like Your Other Sock", "perfect" to "Mom's Proud", "themes" to "Like and Subscribe",
        "who" to "Stranger Danger", "adopt" to "Plushie", "well_fed" to "Did You Eat?")
)
