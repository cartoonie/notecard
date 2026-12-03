package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Kawaii: soft pastels, falling cherry blossom, and an original mascot of our own: Mochi, a round,
 * squishy cat-eared rice cake. Tap Mochi and it squishes and says something nice (in Japanese, with
 * a translation). Plus a fortune slip to draw once a day, a bento-box meter and onigiri pins.
 */
object Kawaii {
    val PINK = Color.parseColor("#ffb7c9")
    val ROSE = Color.parseColor("#b8305f")
    val ROUND: Typeface = Typeface.create("casual", Typeface.BOLD)

    /** What Mochi says when squished: the Japanese, then what it means. */
    val PHRASES = listOf(
        "Ganbatte!" to "You can do it!", "Otsukare~" to "Good work!", "Kawaii~" to "Cute!", "Oishii!" to "Yummy!",
        "Daijoubu!" to "It's okay!", "Yatta!" to "Hooray!", "Arigatou!" to "Thank you!", "Nemui…" to "Sleepy…",
        "Mata ne!" to "See you!", "Sugoi!" to "Amazing!", "Ohayou!" to "Good morning!", "Yoroshiku!" to "Nice to meet you!")

    /** Fortune slips, luckiest first: kanji, reading, meaning, chance in 100. */
    class Slip(val kanji: String, val name: String, val meaning: String, val weight: Int)
    val SLIPS = listOf(
        Slip("大吉", "Daikichi", "Great blessing", 12), Slip("中吉", "Chūkichi", "Middle blessing", 20),
        Slip("小吉", "Shōkichi", "Small blessing", 20), Slip("吉", "Kichi", "Blessing", 22),
        Slip("末吉", "Suekichi", "Blessing yet to come", 16), Slip("凶", "Kyō", "Bad luck", 10))

    /** Little fortunes for each part of life that matters here. */
    val FORTUNES = mapOf(
        "Notes" to listOf("Your lists will be finished.", "Write it down before you forget.", "A short note will matter a lot.", "Tidy your tags; luck follows."),
        "Cards" to listOf("Your card will read on the first tap.", "A backup today saves tears tomorrow.", "Keep your password close.", "The card is happy where it is."),
        "Naps" to listOf("Excellent. Take two.", "One nap, well placed.", "The cat will nap on your notes.", "Wait until after lunch."))

    private fun prefs(c: Context) = c.getSharedPreferences("kawaii", Context.MODE_PRIVATE)
    private fun today() = java.time.LocalDate.now().toEpochDay()
    /** Today's slip, or -1 if you haven't drawn one yet. */
    fun drawn(c: Context): Int = if (prefs(c).getLong("day", -1) == today()) prefs(c).getInt("slip", -1) else -1
    fun draw(c: Context): Int {
        var roll = java.util.Random().nextInt(100)
        var i = 0
        while (i < SLIPS.lastIndex && roll >= SLIPS[i].weight) { roll -= SLIPS[i].weight; i++ }
        prefs(c).edit().putLong("day", today()).putInt("slip", i).putBoolean("tied", false).apply()
        return i
    }
    fun tied(c: Context) = prefs(c).getBoolean("tied", false)
    fun tie(c: Context) = prefs(c).edit().putBoolean("tied", true).apply()
}

/** Cherry blossom petals drifting down behind the app. Touches go straight through. */
class Sakura(ctx: Context) : Ticking(ctx, 40L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private val n = 24
    private val x = FloatArray(n); private val y = FloatArray(n); private val r = FloatArray(n); private val ph = FloatArray(n); private val sp = FloatArray(n)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val petal = Path()
    private val rnd = java.util.Random(2005)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val d = resources.displayMetrics.density
        for (i in 0 until n) { x[i] = rnd.nextFloat() * w; y[i] = rnd.nextFloat() * h; r[i] = (4 + rnd.nextFloat() * 4) * d; ph[i] = rnd.nextFloat() * 6f; sp[i] = (14 + rnd.nextFloat() * 18) * d }
        petal.reset()
        petal.moveTo(0f, -1f); petal.quadTo(0.9f, -0.6f, 0.15f, 1f); petal.lineTo(0f, 0.75f); petal.lineTo(-0.15f, 1f); petal.quadTo(-0.9f, -0.6f, 0f, -1f); petal.close()
    }

    override fun tick(s: Float) {
        if (calm) return
        for (i in 0 until n) {
            y[i] += sp[i] * s
            x[i] += Math.sin((t + ph[i]).toDouble()).toFloat() * 12 * s * resources.displayMetrics.density
            if (y[i] > height + 10) { y[i] = -10f; x[i] = rnd.nextFloat() * width }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        for (i in 0 until n) {
            canvas.save()
            canvas.translate(x[i], y[i])
            canvas.rotate((t * 60 + ph[i] * 60) % 360)
            canvas.scale(r[i], r[i] * (0.6f + 0.4f * Math.abs(Math.sin((t * 2 + ph[i]).toDouble())).toFloat()))
            p.color = C.alpha(if (i % 3 == 0) Color.parseColor("#ffd1dc") else Kawaii.PINK, 0.75f)
            canvas.drawPath(petal, p)
            canvas.restore()
        }
    }
}

/** Mochi, the mascot: a round, squishy cat-eared rice cake. Tap to squish; hold to pet. */
class Mascot(ctx: Context) : Ticking(ctx) {
    var onSquish: (() -> Unit)? = null
    var onPet: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Kawaii.ROUND; textAlign = Paint.Align.CENTER }
    private val path = Path()
    private var squish = -1f
    private var phrase = -1
    private var say = -1f
    private var downAt = 0L
    private val rnd = java.util.Random()
    private var blink = 0f

    init {
        isClickable = true
        contentDescription = Personality.Say.MASCOT_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        squish = 0f
        phrase = rnd.nextInt(Kawaii.PHRASES.size)
        say = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        val (jp, en) = Kawaii.PHRASES[phrase]
        announceForAccessibility("$jp $en")
        onSquish?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> downAt = e.eventTime
            MotionEvent.ACTION_UP -> if (e.eventTime - downAt > 600) { squish = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onPet?.invoke() } else performClick()
        }
        return true
    }

    override fun tick(s: Float) {
        if (squish >= 0f) { squish += s; if (squish > 0.6f) squish = -1f }
        if (say >= 0f) { say += s; if (say > 2.6f) say = -1f }
        blink -= s
        if (blink < -3f - rnd.nextFloat() * 3f) blink = 0.15f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f
        val base = h * 0.92f
        // a gentle bounce, or a big squish
        val sq = if (squish >= 0f) Math.sin(squish / 0.6 * Math.PI).toFloat() else 0f
        val bob = Math.sin(t * 2.4).toFloat()
        val sx = 1f + 0.18f * sq + 0.02f * bob
        val sy = 1f - 0.20f * sq - 0.02f * bob
        val bw = minOf(w * 0.30f, h * 0.42f) * sx
        val bh = minOf(w * 0.30f, h * 0.42f) * 0.82f * sy
        val top = base - bh * 2
        // shadow
        p.color = C.alpha(Kawaii.ROSE, 0.12f)
        canvas.drawOval(cx - bw * 0.9f, base - 4 * d, cx + bw * 0.9f, base + 4 * d, p)
        // ears
        p.color = Color.WHITE
        for (s in listOf(-1f, 1f)) {
            path.reset()
            path.moveTo(cx + s * bw * 0.75f, top + bh * 0.55f); path.quadTo(cx + s * bw * 0.85f, top - bh * 0.25f, cx + s * bw * 0.3f, top + bh * 0.15f); path.close()
            p.color = Color.parseColor("#fffdf8"); canvas.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = Kawaii.PINK; canvas.drawPath(path, p); p.style = Paint.Style.FILL
        }
        // body: a soft, slightly flat-bottomed blob
        val body = RectF(cx - bw, top, cx + bw, base)
        p.color = Color.parseColor("#fffdf8")
        canvas.drawRoundRect(body, bw * 0.95f, bh * 0.95f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * d; p.color = Kawaii.PINK
        canvas.drawRoundRect(body, bw * 0.95f, bh * 0.95f, p)
        p.style = Paint.Style.FILL
        // face
        val ey = top + bh * 0.95f
        p.color = Color.parseColor("#3b2a33")
        if (blink > 0f || squish >= 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.4f * d; p.strokeCap = Paint.Cap.ROUND
            canvas.drawArc(cx - bw * 0.5f, ey - 5 * d, cx - bw * 0.22f, ey + 5 * d, 200f, 140f, false, p)
            canvas.drawArc(cx + bw * 0.22f, ey - 5 * d, cx + bw * 0.5f, ey + 5 * d, 200f, 140f, false, p)
            p.style = Paint.Style.FILL
        } else {
            canvas.drawOval(cx - bw * 0.46f, ey - 7 * d, cx - bw * 0.26f, ey + 7 * d, p)
            canvas.drawOval(cx + bw * 0.26f, ey - 7 * d, cx + bw * 0.46f, ey + 7 * d, p)
            p.color = Color.WHITE
            canvas.drawCircle(cx - bw * 0.33f, ey - 3 * d, 2.2f * d, p)
            canvas.drawCircle(cx + bw * 0.39f, ey - 3 * d, 2.2f * d, p)
        }
        p.color = C.alpha(Color.parseColor("#ff7fa3"), 0.45f)
        canvas.drawOval(cx - bw * 0.72f, ey + 6 * d, cx - bw * 0.42f, ey + 13 * d, p)
        canvas.drawOval(cx + bw * 0.42f, ey + 6 * d, cx + bw * 0.72f, ey + 13 * d, p)
        // an ω mouth
        p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.color = Color.parseColor("#3b2a33")
        path.reset()
        path.moveTo(cx - 7 * d, ey + 7 * d); path.quadTo(cx - 3.5f * d, ey + 12 * d, cx, ey + 7 * d); path.quadTo(cx + 3.5f * d, ey + 12 * d, cx + 7 * d, ey + 7 * d)
        canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        // the speech bubble
        if (say >= 0f && phrase >= 0) {
            val a = if (say > 2.2f) (2.6f - say) / 0.4f else 1f
            val (jp, en) = Kawaii.PHRASES[phrase]
            txt.textSize = 15 * d
            val tw = maxOf(txt.measureText(jp), txt.apply { textSize = 11 * d }.measureText(en)) + 20 * d
            val bx = (cx + bw * 0.7f).coerceAtMost(w - tw / 2f - 4 * d)
            val by = top - 6 * d
            p.color = C.alpha(Color.WHITE, a)
            canvas.drawRoundRect(bx - tw / 2f, by - 42 * d, bx + tw / 2f, by, 14 * d, 14 * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = C.alpha(Kawaii.PINK, a)
            canvas.drawRoundRect(bx - tw / 2f, by - 42 * d, bx + tw / 2f, by, 14 * d, 14 * d, p)
            p.style = Paint.Style.FILL
            txt.textSize = 15 * d; txt.color = C.alpha(Kawaii.ROSE, a)
            canvas.drawText(jp, bx, by - 24 * d, txt)
            txt.textSize = 11 * d; txt.color = C.alpha(Color.parseColor("#6b4f5c"), a)
            canvas.drawText(en, bx, by - 9 * d, txt)
            txt.textSize = 13 * d; txt.color = C.alpha(Kawaii.ROSE, a)
            canvas.drawText("♡", cx - bw * 0.9f, top - say * 14 * d, txt)
        }
    }
}

/** The storage meter as a bento box: compartments fill up with food as the card does. */
class BentoMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val food = intArrayOf(Color.parseColor("#fffaf0"), Color.parseColor("#ffd54f"), Color.parseColor("#e57373"),
        Color.parseColor("#81c784"), Color.parseColor("#ffab91"), Color.parseColor("#ce93d8"), Color.parseColor("#fffaf0"), Color.parseColor("#ffd54f"))
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Color.parseColor("#3b2a33")
        canvas.drawRoundRect(0f, 0f, w, h, 5 * d, 5 * d, p)
        val n = food.size; val g = 2 * d
        val cw = (w - g * (n + 1)) / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            val x = g + i * (cw + g)
            p.color = if (i < lit) food[i] else Color.parseColor("#5a4450")
            canvas.drawRoundRect(x, g, x + cw, h - g, 3 * d, 3 * d, p)
        }
    }
}

internal fun MainActivity.openOmikuji() { screen = MainActivity.Screen.OMIKUJI; render() }
internal fun MainActivity.leaveOmikuji() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.omikujiScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveOmikuji() })
    head.addView(screenTitle(Personality.Say.OMIKUJI.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.OMIKUJI_SUB, 15f, C.SUBTEXT), lpm(0, 16))
    val got = Kawaii.drawn(this)
    if (got < 0) {
        content.addView(Btn(this, Personality.Say.OMIKUJI_DRAW, Btn.PRIMARY).tap {
            val i = Kawaii.draw(this)
            achieve("omikuji")
            if (i == 0) achieve("daikichi")
            render()
        }, lpm(0, 16))
        return
    }
    val s = Kawaii.SLIPS[got]
    val slip = card()
    slip.gravity = Gravity.CENTER_HORIZONTAL
    slip.addView(tv(s.kanji, 64f, if (got == Kawaii.SLIPS.lastIndex) C.TEXT else Kawaii.ROSE, bold = true).apply { gravity = Gravity.CENTER }, lpm(4, 0))
    slip.addView(tv(s.name, 20f, C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD }, lpm(0, 2))
    slip.addView(caption(s.meaning).apply { gravity = Gravity.CENTER }, lpm(0, 14))
    val r = java.util.Random(java.time.LocalDate.now().toEpochDay() * 7 + got)
    for ((k, list) in Kawaii.FORTUNES) {
        val line = row(center = false)
        line.addView(tv(k, 14f, Kawaii.ROSE, bold = true), lin(dp(64), -2))
        line.addView(tv(list[r.nextInt(list.size)], 14f, C.TEXT), lin(0, -2, 1f))
        slip.addView(line, lpm(4, 4))
    }
    content.addView(slip, lpm(0, 14))
    if (got == Kawaii.SLIPS.lastIndex) {
        if (Kawaii.tied(this)) content.addView(caption(Personality.Say.OMIKUJI_TIED), lpm(0, 12))
        else content.addView(Btn(this, Personality.Say.OMIKUJI_TIE, Btn.QUIET).tap { Kawaii.tie(this); achieve("kyo"); render() }, lpm(0, 12))
    }
    content.addView(caption(Personality.Say.OMIKUJI_AGAIN), lpm(0, 20))
}

/** The home-screen hero for Kawaii: Mochi, with the fortune pill underneath. */
internal fun MainActivity.mascotHero(): View {
    val box = FrameLayout(this)
    val m = Mascot(this)
    m.onSquish = {
        achieve("squish")
        if (Achievements.bump(this, "squish") >= 50) achieve("squish50")
    }
    m.onPet = { petted() }
    box.addView(m, FrameLayout.LayoutParams(-1, -1))
    return box
}
