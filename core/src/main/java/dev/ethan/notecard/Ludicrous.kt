package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/*
 * Ludicrous Speed: a fan tribute to a certain 1987 space-movie parody, built from its running
 * gags in our own words and drawings: speeds past light speed, space going plaid, canned fresh air,
 * a combination only an idiot would pick, combing the desert, a flying camper van and a
 * self-destruct button that's out of order. No characters, logos, likenesses or footage.
 */
object Plaid {
    /** The speeds, slowest first. Ludicrous is the last one. */
    val SPEEDS = listOf("Sub-light", "Light speed", "Ridiculous speed", "Ludicrous speed")

    /** The cockpit's state, in memory. */
    var speed = 1

    /** A tartan tile: red with navy, green and gold bands crossing. */
    fun tile(d: Float): Bitmap {
        val s = (48 * d).toInt().coerceAtLeast(16)
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint()
        c.drawColor(Color.parseColor("#c4232b"))
        val bands = listOf(Triple(0.10f, 0.22f, "#1d2a5c"), Triple(0.40f, 0.12f, "#1f6b3a"), Triple(0.62f, 0.04f, "#f4c542"), Triple(0.75f, 0.14f, "#1d2a5c"), Triple(0.93f, 0.03f, "#ffffff"))
        for ((at, width, hex) in bands) {
            p.color = C.alpha(Color.parseColor(hex), 0.55f)
            c.drawRect(at * s, 0f, (at + width) * s, s.toFloat(), p)
            c.drawRect(0f, at * s, s.toFloat(), (at + width) * s, p)
        }
        // the twill: fine diagonal lines
        p.color = C.alpha(Color.BLACK, 0.12f)
        p.strokeWidth = maxOf(1f, d * 0.8f)
        var k = -s.toFloat()
        while (k < s) { c.drawLine(k, s.toFloat(), k + s, 0f, p); k += 3 * d }
        return b
    }
}

/**
 * Stars streaming out of the middle of the screen, as seen from a ship going fast. [plaid] turns
 * everything to tartan for a moment, which is what happens past ridiculous speed.
 */
class WarpField(ctx: Context, private val count: Int = 80) : Ticking(ctx, 40L) {
    var calm = false
        set(v) { field = v; invalidate() }
    /** 0 = drifting, 3 = ludicrous. */
    var speed = 1
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val rnd = java.util.Random(1987)
    private val sx = FloatArray(count)
    private val sy = FloatArray(count)
    private val sz = FloatArray(count)
    private var plaidT = -1f
    private var tartan: BitmapShader? = null
    private val m = Matrix()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        for (i in 0 until count) reset(i, true)
    }

    private fun reset(i: Int, anywhere: Boolean) {
        val a = rnd.nextFloat() * 6.2832f
        val r = if (anywhere) rnd.nextFloat() else rnd.nextFloat() * 0.1f
        sx[i] = Math.cos(a.toDouble()).toFloat() * r
        sy[i] = Math.sin(a.toDouble()).toFloat() * r
        sz[i] = 0.4f + rnd.nextFloat() * 0.8f
    }

    /** Go to plaid for a moment. */
    fun goPlaid() { plaidT = 0f; invalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        tartan = BitmapShader(Plaid.tile(resources.displayMetrics.density), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private val rate get() = when (speed) { 0 -> 0.02f; 1 -> 0.08f; 2 -> 0.35f; else -> 1.2f }

    override fun tick(s: Float) {
        if (plaidT >= 0f) { plaidT += s; if (plaidT > 1.6f) plaidT = -1f }
        if (calm && plaidT < 0f) return
        val k = 1f + rate * s * 6f
        for (i in 0 until count) {
            sx[i] *= k; sy[i] *= k
            if (Math.abs(sx[i]) > 1.2f || Math.abs(sy[i]) > 1.2f) reset(i, false)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val d = resources.displayMetrics.density
        val cx = w / 2f; val cy = h * 0.42f
        val reach = maxOf(w, h) * 0.6f
        val trail = when (speed) { 0 -> 0.01f; 1 -> 0.03f; 2 -> 0.10f; else -> 0.25f }
        for (i in 0 until count) {
            val x = cx + sx[i] * reach; val y = cy + sy[i] * reach
            val dist = Math.sqrt((sx[i] * sx[i] + sy[i] * sy[i]).toDouble()).toFloat()
            p.color = C.alpha(if (i % 9 == 0) C.GEM else C.TEXT, (0.25f + dist * 0.6f).coerceAtMost(0.85f))
            p.strokeWidth = sz[i] * d * (1f + dist)
            val tx = cx + sx[i] * reach * (1f - trail); val ty = cy + sy[i] * reach * (1f - trail)
            canvas.drawLine(tx, ty, x, y, p)
        }
        if (plaidT >= 0f) {
            val a = if (plaidT < 0.2f) plaidT / 0.2f else if (plaidT > 1.1f) (1.6f - plaidT) / 0.5f else 1f
            m.setTranslate(plaidT * 400 * d, plaidT * 260 * d)
            tartan?.setLocalMatrix(m)
            p.shader = tartan
            p.alpha = (255 * 0.85f * a).toInt()
            canvas.drawRect(0f, 0f, w, h, p)
            p.shader = null
            p.alpha = 255
        }
    }
}

/**
 * The home-screen speedometer behind the cat: light, ridiculous, ludicrous. Tap it to go faster;
 * past ridiculous, everything goes plaid.
 */
class SpeedGauge(ctx: Context) : Ticking(ctx) {
    var onLudicrous: (() -> Unit)? = null
    var onSpeed: ((Int) -> Unit)? = null
    private var level = Plaid.speed
    private var needle = level.toFloat()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC) }
    private val arc = RectF()
    private val zones = intArrayOf(Color.parseColor("#5ea0ff"), Color.parseColor("#7ee8a2"), Color.parseColor("#ffc93c"), Color.parseColor("#ff5a4f"))
    private val names = arrayOf("SUB", "LIGHT", "RIDICULOUS", "LUDICROUS")

    init {
        isClickable = true
        contentDescription = Personality.Say.GAUGE_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        level = (level + 1) % 4
        Plaid.speed = level
        performHapticFeedback(if (level == 3) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.CLOCK_TICK)
        onSpeed?.invoke(level)
        if (level == 3) onLudicrous?.invoke()
        contentDescription = Personality.Say.GAUGE_DESC + " " + Plaid.SPEEDS[level] + "."
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP && e.y < height * 0.62f) performClick()
        return true
    }

    override fun tick(s: Float) {
        // the needle swings over with a little overshoot, and trembles at ludicrous
        needle += (level - needle) * minOf(1f, s * 6f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h * 0.62f
        val r = minOf(w * 0.44f, h * 0.56f)
        arc.set(cx - r, cy - r, cx + r, cy + r)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10 * d
        p.strokeCap = Paint.Cap.BUTT
        for (z in 0 until 4) {
            p.color = C.alpha(zones[z], 0.75f)
            canvas.drawArc(arc, 180f + z * 45f + 1f, 43f, false, p)
        }
        p.strokeCap = Paint.Cap.ROUND
        // ticks
        p.strokeWidth = 1.5f * d
        p.color = C.alpha(C.TEXT, 0.5f)
        for (k in 0..16) {
            val a = Math.toRadians(180.0 + k * 11.25)
            val inner = r - (if (k % 4 == 0) 22 else 16) * d
            canvas.drawLine(cx + Math.cos(a).toFloat() * inner, cy + Math.sin(a).toFloat() * inner,
                cx + Math.cos(a).toFloat() * (r - 8 * d), cy + Math.sin(a).toFloat() * (r - 8 * d), p)
        }
        // zone names
        txt.textSize = 9 * d
        for (z in 0 until 4) {
            val a = Math.toRadians(180.0 + z * 45 + 22.5)
            txt.color = zones[z]
            canvas.drawText(names[z], cx + Math.cos(a).toFloat() * (r + 12 * d), cy + Math.sin(a).toFloat() * (r + 12 * d) + 3 * d, txt)
        }
        // needle
        val shake = if (level == 3) Math.sin(t * 60.0).toFloat() * 1.5f else 0f
        val a = Math.toRadians(180.0 + (needle + 0.5f) * 45 + shake)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3 * d
        p.color = C.GEM
        canvas.drawLine(cx, cy, cx + Math.cos(a).toFloat() * (r - 14 * d), cy + Math.sin(a).toFloat() * (r - 14 * d), p)
        p.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, 5 * d, p)
    }
}

/** A camper van with stubby wings and a rocket, flying across. Tap it and it punches it. */
class FlyingRV(ctx: Context) : Ticking(ctx) {
    var onWave: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var pos = 0f
    private var zoom = -1f
    private var tartan: BitmapShader? = null

    init {
        isClickable = true
        contentDescription = Personality.Say.RV_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        tartan = BitmapShader(Plaid.tile(resources.displayMetrics.density * 0.4f), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    private fun x(): Float {
        val d = resources.displayMetrics.density
        val f = ((pos % 20f) / 16f).coerceAtMost(1.25f)
        return -80 * d + (width + 120 * d) * f
    }

    override fun performClick(): Boolean {
        super.performClick()
        zoom = 0f
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onWave?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val d = resources.displayMetrics.density
            val cx = x()
            if (e.x in cx - 10 * d..cx + 70 * d) performClick()
        }
        return true
    }

    override fun tick(s: Float) {
        pos += s * (if (zoom >= 0f) 9f else 1f)
        if (zoom >= 0f) { zoom += s; if (zoom > 1.2f) zoom = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val h = height.toFloat()
        val x0 = x()
        val y0 = h * 0.30f + Math.sin(t * 1.4).toFloat() * 3 * d
        fun X(v: Float) = x0 + v * d
        fun Y(v: Float) = y0 + v * d
        // the trail: a rocket flame, or plaid at ludicrous
        if (zoom >= 0f) {
            p.shader = tartan
            canvas.drawRect(maxOf(0f, X(-160f)), Y(4f), X(2f), Y(20f), p)
            p.shader = null
        } else {
            val fl = 8f + Math.sin(t * 30.0).toFloat() * 3f
            p.color = Color.parseColor("#ffb347")
            path.reset(); path.moveTo(X(2f), Y(9f)); path.lineTo(X(-fl), Y(12f)); path.lineTo(X(2f), Y(15f)); path.close()
            canvas.drawPath(path, p)
            p.color = Color.parseColor("#fff1a8")
            path.reset(); path.moveTo(X(2f), Y(10.5f)); path.lineTo(X(-fl * 0.55f), Y(12f)); path.lineTo(X(2f), Y(13.5f)); path.close()
            canvas.drawPath(path, p)
        }
        // wings
        p.color = Color.parseColor("#9aa3b8")
        path.reset(); path.moveTo(X(18f), Y(16f)); path.lineTo(X(30f), Y(16f)); path.lineTo(X(14f), Y(28f)); path.close()
        canvas.drawPath(path, p)
        // the van: cream body, a brown stripe, a cab over the front
        p.color = Color.parseColor("#f1ead8")
        canvas.drawRoundRect(X(2f), Y(2f), X(50f), Y(22f), 3 * d, 3 * d, p)
        path.reset(); path.moveTo(X(50f), Y(8f)); path.lineTo(X(60f), Y(10f)); path.lineTo(X(62f), Y(22f)); path.lineTo(X(50f), Y(22f)); path.close()
        canvas.drawPath(path, p)
        p.color = Color.parseColor("#8a5a2b")
        canvas.drawRect(X(2f), Y(12f), X(62f), Y(14.5f), p)
        p.color = Color.parseColor("#c98a3a")
        canvas.drawRect(X(2f), Y(15f), X(62f), Y(16.2f), p)
        // windows
        p.color = Color.parseColor("#7fc3ff")
        canvas.drawRoundRect(X(8f), Y(5f), X(16f), Y(10f), d, d, p)
        canvas.drawRoundRect(X(20f), Y(5f), X(28f), Y(10f), d, d, p)
        path.reset(); path.moveTo(X(52f), Y(9.5f)); path.lineTo(X(58.5f), Y(11f)); path.lineTo(X(59.5f), Y(15f)); path.lineTo(X(52f), Y(15f)); path.close()
        canvas.drawPath(path, p)
        // the cat at the wheel
        p.color = Color.parseColor("#1a1a22")
        canvas.drawCircle(X(55f), Y(13f), 2.2f * d, p)
        p.color = C.AMBER
        canvas.drawCircle(X(54.2f), Y(12.8f), 0.6f * d, p)
        canvas.drawCircle(X(55.8f), Y(12.8f), 0.6f * d, p)
        // wheels, tucked up for flight
        p.color = Color.parseColor("#2b2b33")
        canvas.drawCircle(X(14f), Y(22f), 3.2f * d, p)
        canvas.drawCircle(X(48f), Y(22f), 3.2f * d, p)
    }
}

/** The storage meter as an air gauge: a row of lit segments, green to amber to red. */
class AirMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC) }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        txt.textSize = h * 0.85f
        txt.color = C.TEXT_MUTED
        canvas.drawText("AIR", 0f, h * 0.82f, txt)
        val x0 = txt.measureText("AIR") + 6 * d
        val n = 24
        val gap = 2 * d
        val sw = (w - x0 - gap * (n - 1)) / n
        val lit = Math.round(frac.coerceIn(0f, 1f) * n)
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val c = when { f < 0.6f -> Color.parseColor("#7ee8a2"); f < 0.82f -> Color.parseColor("#ffc93c"); else -> Color.parseColor("#ff5a4f") }
            p.color = if (i < lit) c else C.alpha(c, 0.16f)
            val x = x0 + i * (sw + gap)
            canvas.drawRoundRect(x, 0f, x + sw, h, d, d, p)
        }
    }
}

// =================================================================== the air shield and the cockpit

internal fun MainActivity.goPlaidNow() { warp()?.goPlaid() }

/** The keypad that guards the cockpit. The combination is the one you'd have on your luggage. */
internal fun MainActivity.airShieldSheet() {
    val s = newSheet()
    s.add(tv(Personality.Say.AIR_SHIELD, 20f, C.TEXT, bold = true).apply { typeface = HEAD }, 0, 4)
    s.add(tv(Personality.Say.AIR_SHIELD_SUB, 14f, C.SUBTEXT), 0, 14)
    val shown = tv("", 30f, C.GEM, bold = true).apply { gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE; letterSpacing = 0.4f }
    s.add(shown, 0, 4)
    val msg = caption(" ").apply { gravity = Gravity.CENTER }
    s.add(msg, 0, 12)
    val entered = StringBuilder()
    var wrong = 0
    fun redraw() { shown.text = (entered.toString() + "_____").take(5).map { if (it == '_') '–' else '•' }.joinToString(" ") }
    redraw()
    fun press(k: String) {
        when (k) {
            "C" -> entered.setLength(0)
            else -> if (entered.length < 5) entered.append(k)
        }
        redraw()
        if (entered.length == 5) {
            if (entered.toString() == "12345") {
                s.dismiss()
                achieve("combination")
                openCockpit()
            } else {
                wrong++
                entered.setLength(0)
                shown.performHapticFeedback(HapticFeedbackConstants.REJECT)
                msg.text = if (wrong >= 3) Personality.Say.AIR_SHIELD_HINT else Personality.Say.AIR_SHIELD_WRONG
                redraw()
            }
        }
    }
    for (rowKeys in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", ""))) {
        val r = row()
        rowKeys.forEachIndexed { i, k ->
            val lp = lin(0, -2, 1f).apply { if (i < 2) setMargins(0, 0, dp(8), 0) }
            if (k.isEmpty()) r.addView(View(this), lp)
            else r.addView(Btn(this, k, if (k == "C") Btn.QUIET else Btn.PRIMARY).tap { press(k) }.apply {
                if (k == "C") contentDescription = "Clear"
            }, lp)
        }
        s.add(r, 0, 8)
    }
    s.show()
}

internal fun MainActivity.openCockpit() {
    val first = !prefs.getBoolean("cockpit_found", false)
    prefs.edit().putBoolean("cockpit_found", true).apply()
    screen = MainActivity.Screen.COCKPIT
    render()
    if (first) snack(Personality.Say.COCKPIT_FOUND)
}

internal fun MainActivity.leaveCockpit() {
    screen = MainActivity.Screen.TAB
    render()
}

internal fun MainActivity.cockpitScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveCockpit() })
    head.addView(screenTitle(Personality.Say.COCKPIT.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.COCKPIT_SUB, 15f, C.SUBTEXT), lpm(0, 14))

    // the viewscreen
    val view = WarpField(this, 120)
    view.speed = Plaid.speed
    val frame = FrameLayout(this)
    frame.background = shape(Color.parseColor("#02030a"), T.R_CARD, C.GEM, 1)
    frame.clipToOutline = true
    frame.addView(view, FrameLayout.LayoutParams(-1, -1))
    val readout = TextView(this).apply {
        text = Plaid.SPEEDS[Plaid.speed].uppercase()
        textSize = 13f
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
        setTextColor(C.GEM)
        letterSpacing = 0.2f
    }
    frame.addView(readout, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins(dp(12), dp(10), 0, 0) })
    content.addView(frame, lpm(0, 12).apply { height = dp(240) })

    // the throttle
    content.addView(label(Personality.Say.THROTTLE), lpm(4, 6))
    val chips = Plaid.SPEEDS.mapIndexed { i, name ->
        chip(name, i == Plaid.speed) {
            Plaid.speed = i
            if (i == 3) {
                achieve("ludicrous")
                if (Achievements.bump(this, "plaid") >= 5) achieve("plaid")
                view.speed = 3
                view.goPlaid()
                goPlaidNow()
                content.postDelayed({ render() }, 1700)
            } else render()
        }
    }
    content.addView(chipRow(chips), lpm(0, 20))

    // canned fresh air
    content.addView(label(Personality.Say.AIR_TITLE), lpm(4, 6))
    val air = card()
    val ar = row()
    ar.addView(icon(R.drawable.ic_aircan, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, 0, dp(14), 0) })
    val cans = Achievements.count(this, "cans")
    ar.addView(tv(Personality.Say.AIR_COUNT.format(cans), 15f, C.SUBTEXT), lin(0, -2, 1f))
    air.addView(ar)
    air.addView(Btn(this, Personality.Say.AIR_OPEN, Btn.PRIMARY).tap {
        Achievements.bump(this, "cans")
        achieve("fresh_air")
        snack(Personality.Say.AIR_OPENED)
        render()
    }, lpm(12, 0))
    content.addView(air, lpm(0, 20))

    // the self-destruct, which is out of order
    content.addView(label(Personality.Say.SELF_DESTRUCT), lpm(4, 6))
    val count = tv("", 40f, C.RED, bold = true).apply { gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE; visibility = View.GONE }
    content.addView(HoldButton(this, Personality.Say.SELF_DESTRUCT_HOLD, 1500) {
        count.visibility = View.VISIBLE
        for (k in 0..5) content.postDelayed({
            if (screen != MainActivity.Screen.COCKPIT) return@postDelayed
            if (k < 5) { count.text = "${5 - k}"; count.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            else {
                count.text = Personality.Say.OUT_OF_ORDER
                count.textSize = 18f
                achieve("out_of_order")
            }
        }, k * 900L)
    }, lpm(0, 8))
    content.addView(count, lpm(4, 24))
}
