package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.animation.TimeAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout

/*
 * Shine On: a 70s space-rock theme. Stars drift behind the app, a moon hangs behind the cat, a pig
 * floats across the sky and the meter is a wall of bricks. Tap the moon three times and you reach
 * the dark side: a laser show, a focus timer and some liner notes.
 *
 * Only song and album titles and a few facts in our own words are used. No band name, logos,
 * album artwork, lyrics or likenesses. Nothing here touches your notes.
 */
object DarkSide {
    /** A few facts, in our own words. */
    val LORE = listOf(
        "The Dark Side of the Moon (1973) has spent close to 1,000 weeks on the Billboard 200, more than any other album.",
        "Echoes takes up the whole second side of Meddle (1971): one song, about 23 minutes long.",
        "Shine On You Crazy Diamond opens and closes Wish You Were Here (1975), split into nine parts. It's a tribute to a founding member who left the band in 1968.",
        "In December 1976 a giant inflatable pig broke loose during a photo shoot in London, drifted into the flight paths over Heathrow, and came down on a farm in Kent.",
        "On The Wall tour (1980–81) a wall of cardboard bricks was built across the stage during the show, then torn down at the end.",
        "Their concerts were famous for lights, lasers, a round screen above the stage and giant inflatables.",
        "The band's first single, Arnold Layne, came out in 1967."
    )

    private fun prefs(c: Context) = c.getSharedPreferences("darkside", Context.MODE_PRIVATE)
    fun found(c: Context) = prefs(c).getBoolean("found", false)
    fun setFound(c: Context) = prefs(c).edit().putBoolean("found", true).apply()

    /** The focus timer. Kept in memory only: it runs while NoteCard is open. */
    var endAt = 0L
        private set
    var lengthMs = 0L
        private set
    var minutes = 25
    val running: Boolean get() = endAt > 0L
    fun start(min: Int) { minutes = min; lengthMs = min * 60_000L; endAt = System.currentTimeMillis() + lengthMs }
    fun stop() { endAt = 0L }
    fun left(): Long = if (running) maxOf(0L, endAt - System.currentTimeMillis()) else minutes * 60_000L
}

/** Which laser colours have been seen on this visit to the dark side. */
private val lasersSeen = mutableSetOf<Int>()

internal fun MainActivity.openDarkSide() {
    val first = !DarkSide.found(this)
    DarkSide.setFound(this)
    lasersSeen.clear()
    lasersSeen.add(0)
    screen = MainActivity.Screen.DARK
    render()
    achieve("dark_side")
    if (first) snack(Personality.Say.DARK_SIDE_FOUND)
}

internal fun MainActivity.leaveDarkSide() {
    screen = MainActivity.Screen.TAB
    render()
}

private fun MainActivity.timeUp() {
    DarkSide.stop()
    achieve("time")
    snack(Personality.Say.TIME_DONE)
    // Three long buzzes
    for (k in 0 until 3) content.postDelayed({ content.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) }, k * 450L)
    if (screen == MainActivity.Screen.DARK) render()
}

internal fun MainActivity.darkSideScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveDarkSide() })
    head.addView(screenTitle(Personality.Say.DARK_SIDE.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.DARK_SIDE_SUB, 15f, C.SUBTEXT), lpm(0, 14))

    // The light show
    val show = LaserShow(this)
    show.onColour = { i ->
        lasersSeen.add(i)
        if (lasersSeen.size >= Personality.LASERS.size) achieve("great_gig")
    }
    show.onSpin = { achieve("learning_to_fly") }
    val frame = FrameLayout(this)
    frame.background = shape(C.CRUST, T.R_CARD, C.HAIRLINE, 1)
    frame.clipToOutline = true
    frame.addView(show, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 24).apply { height = dp(320) })

    // Time
    content.addView(label(Personality.Say.TIME_TITLE), lpm(4, 4))
    content.addView(caption(Personality.Say.TIME_SUB), lpm(0, 8))
    val ring = TimeRing(this)
    ring.onDone = { timeUp() }
    ring.keepScreenOn = DarkSide.running
    content.addView(ring, lin(dp(220), dp(220)).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, dp(4), 0, dp(12)) })
    if (DarkSide.running) {
        content.addView(Btn(this, Personality.Say.TIME_STOP, Btn.QUIET).tap { DarkSide.stop(); render() }, lpm(0, 20))
    } else {
        val chips = Personality.TIMER_MINUTES.map { m ->
            chip("$m min", m == DarkSide.minutes) { DarkSide.minutes = m; render() }
        }
        content.addView(chipRow(chips), lpm(0, 10))
        content.addView(Btn(this, "Start · ${DarkSide.minutes} min", Btn.PRIMARY).tap { DarkSide.start(DarkSide.minutes); render() }, lpm(0, 20))
    }

    // Liner notes
    content.addView(label(Personality.Say.FLOYD_LORE), lpm(8, 8))
    val lore = card()
    DarkSide.LORE.forEachIndexed { i, line ->
        val r = row(center = false)
        r.addView(View(this).apply { background = oval(spectrumColor(i * 51f)) }, lin(dp(6), dp(6)).apply { setMargins(0, dp(8), dp(10), 0) })
        r.addView(tv(line, 15f, C.SUBTEXT), lin(0, -2, 1f))
        lore.addView(r, lpm(if (i == 0) 0 else 10, 0))
    }
    content.addView(lore, lpm(0, 12))
}

/** Base for the small animated views here: run a callback about 30 times a second, only while shown. */
abstract class Ticking(ctx: Context, private val frameMs: Long = 33L) : View(ctx) {
    private var anim: TimeAnimator? = null
    /** Seconds since this view started ticking. */
    protected var t = 0f

    /** One frame: [s] seconds since the last. */
    protected open fun tick(s: Float) { invalidate() }

    /** Runs [sec] seconds of frames at once, without a window: for drawing a still (the widget). */
    fun advance(sec: Float, step: Float = 0.05f) {
        var x = 0f
        while (x < sec) { t += step; tick(step); x += step }
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    acc += dt
                    if (acc < frameMs) return@setTimeListener
                    val s = minOf(acc, 200L) / 1000f
                    acc = 0L
                    t += s
                    tick(s)
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }
}

/** Stars twinkling and drifting slowly behind the app, with now and then a shooting star. Touches go straight through. */
class Starfield(ctx: Context) : Ticking(ctx, 66L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private var xs = FloatArray(0)
    private var ys = FloatArray(0)
    private var sizes = FloatArray(0)
    private var phases = FloatArray(0)
    private var speeds = FloatArray(0)
    private var kinds = IntArray(0)
    private val rnd = java.util.Random()
    private var shoot = -1f
    private var sx = 0f
    private var sy = 0f

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val n = Personality.STAR_COUNT
        val r = java.util.Random(1975)
        val d = resources.displayMetrics.density
        xs = FloatArray(n) { r.nextFloat() * w }
        ys = FloatArray(n) { r.nextFloat() * h }
        sizes = FloatArray(n) { (0.6f + r.nextFloat() * r.nextFloat() * 1.8f) * d }
        phases = FloatArray(n) { r.nextFloat() * 6.28f }
        speeds = FloatArray(n) { (0.6f + r.nextFloat() * 2.4f) * d }
        kinds = IntArray(n) { val k = r.nextInt(12); if (k < 9) 0 else if (k < 11) 1 else 2 }
    }

    override fun tick(s: Float) {
        if (shoot >= 0f) { shoot += s; if (shoot > 0.9f) shoot = -1f }
        else if (width > 0 && rnd.nextFloat() < 0.0035f) {
            shoot = 0f
            sx = width * (0.2f + rnd.nextFloat() * 0.7f)
            sy = height * (0.05f + rnd.nextFloat() * 0.35f)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        if (w <= 0f) return
        val cols = intArrayOf(C.TEXT, C.GEM, C.BLUE)
        for (i in xs.indices) {
            val tw = 0.55f + 0.45f * Math.sin((t * (0.8f + (i % 5) * 0.25f) + phases[i]).toDouble()).toFloat()
            var x = (xs[i] - t * speeds[i]) % w
            if (x < 0f) x += w
            p.color = C.alpha(cols[kinds[i]], 0.15f + 0.55f * tw * (sizes[i] / (2.4f * resources.displayMetrics.density)).coerceIn(0.4f, 1f))
            canvas.drawCircle(x, ys[i], sizes[i] * (0.75f + 0.25f * tw), p)
        }
        if (shoot >= 0f) {
            val d = resources.displayMetrics.density
            val f = shoot / 0.9f
            val hx = sx - f * 160 * d
            val hy = sy + f * 70 * d
            for (k in 0 until 4) {
                p.color = C.alpha(C.TEXT, (1f - f) * (0.7f - k * 0.16f))
                p.strokeWidth = (2f - k * 0.4f) * d
                canvas.drawLine(hx + k * 14 * d, hy - k * 6.1f * d, hx + (k + 1) * 14 * d, hy - (k + 1) * 6.1f * d, p)
            }
        }
    }
}

/** The moon behind the cat on the home screen, mostly in shadow and turning slowly. It keeps a secret. */
class MoonView(ctx: Context) : Ticking(ctx) {
    var onSecret: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val disk = Path()
    private var halo: Shader? = null
    private val taps = LongArray(3)
    private var pulse = -1f
    private val craters = floatArrayOf(
        // angle (rad), distance (0..1 of radius), size (0..1 of radius)
        0.4f, 0.45f, 0.20f, 2.1f, 0.55f, 0.14f, 3.5f, 0.30f, 0.17f, 4.6f, 0.62f, 0.11f,
        5.5f, 0.25f, 0.09f, 1.2f, 0.75f, 0.08f, 2.8f, 0.78f, 0.10f, 0.0f, 0.0f, 0.12f)

    init {
        isClickable = true
        contentDescription = Personality.Say.MOON_DESC
        accessibilityDelegate = ButtonRole
    }

    private val rad get() = minOf(width, height) * 0.42f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        halo = RadialGradient(w / 2f, h / 2f, rad * 1.18f,
            intArrayOf(C.alpha(C.TEXT, 0.10f), C.alpha(C.TEXT, 0.04f), Color.TRANSPARENT), floatArrayOf(0.7f, 0.85f, 1f), Shader.TileMode.CLAMP)
        disk.reset()
        disk.addCircle(w / 2f, h / 2f, rad, Path.Direction.CW)
    }

    /** Three taps close together find the way to the dark side. */
    override fun performClick(): Boolean {
        super.performClick()
        val now = System.currentTimeMillis()
        taps[0] = taps[1]; taps[1] = taps[2]; taps[2] = now
        pulse = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (now - taps[0] < 1500L) {
            taps.fill(0L)
            performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            onSecret?.invoke()
        }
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
        if (pulse >= 0f) { pulse += s; if (pulse > 0.7f) pulse = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val cx = width / 2f; val cy = height / 2f; val r = rad
        p.shader = halo
        canvas.drawCircle(cx, cy, r * 1.18f, p)
        p.shader = null
        canvas.save()
        canvas.clipPath(disk)
        p.color = C.alpha(C.TEXT, 0.20f)
        canvas.drawCircle(cx, cy, r, p)
        canvas.save()
        canvas.rotate(t * 4f, cx, cy)
        for (i in craters.indices step 3) {
            val a = craters[i]; val dist = craters[i + 1] * r; val cr = craters[i + 2] * r
            val x = cx + Math.cos(a.toDouble()).toFloat() * dist
            val y = cy + Math.sin(a.toDouble()).toFloat() * dist
            p.color = C.alpha(C.BG, 0.22f)
            canvas.drawCircle(x, y, cr, p)
            p.color = C.alpha(C.TEXT, 0.06f)
            canvas.drawCircle(x - cr * 0.15f, y - cr * 0.15f, cr * 0.7f, p)
        }
        canvas.restore()
        // The dark side creeping across: from a thin crescent to most of the disc lit
        val off = 0.55f + 0.35f * Math.sin(t * 0.09).toFloat()
        p.color = C.alpha(C.BG, 0.78f)
        canvas.drawCircle(cx + r * off, cy - r * 0.1f, r * 1.02f, p)
        canvas.restore()
        ring.color = C.alpha(C.TEXT, 0.10f)
        ring.strokeWidth = resources.displayMetrics.density
        canvas.drawCircle(cx, cy, r, ring)
        if (pulse >= 0f) {
            val f = pulse / 0.7f
            ring.color = C.alpha(spectrumColor(), 0.5f * (1f - f))
            ring.strokeWidth = 2 * resources.displayMetrics.density
            canvas.drawCircle(cx, cy, r * (1f + f * 0.25f), ring)
        }
    }
}

/** A pink pig balloon drifting across the sky on a string. Tap it and it does a little wiggle. */
class FlyingPig(ctx: Context) : Ticking(ctx) {
    var onWave: (() -> Unit)? = null
    private val pig = ctx.getDrawable(R.drawable.ic_pig)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var wiggle = -1f

    init {
        isClickable = true
        contentDescription = Personality.Say.PIG_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        wiggle = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onWave?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val d = resources.displayMetrics.density
            val x = pigX()
            if (e.x in x - 10 * d..x + 58 * d) performClick()
        }
        return true
    }

    /** One crossing takes 24 seconds, then 6 seconds off screen. */
    private fun pigX(): Float {
        val d = resources.displayMetrics.density
        val f = ((t % 30f) / 24f).coerceAtMost(1.2f)
        return -60 * d + (width + 90 * d) * f
    }

    override fun tick(s: Float) {
        if (wiggle >= 0f) { wiggle += s; if (wiggle > 1.2f) wiggle = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val x = pigX()
        val y = 6 * d + Math.sin(t * 1.1).toFloat() * 4 * d
        val pw = 48 * d; val ph = 32 * d
        // the string, swaying down to the ground
        line.color = C.alpha(C.TEXT_MUTED, 0.6f)
        line.strokeWidth = 0.8f * d
        path.reset()
        path.moveTo(x + pw * 0.42f, y + ph * 0.80f)
        path.quadTo(x + pw * 0.2f + Math.sin(t * 1.7).toFloat() * 6 * d, y + ph + 10 * d, x - 8 * d, height.toFloat())
        canvas.drawPath(path, line)
        val turn = if (wiggle >= 0f) Math.sin(wiggle * 18.0).toFloat() * 14f * (1f - wiggle / 1.2f) else Math.sin(t * 0.8).toFloat() * 3f
        canvas.save()
        canvas.rotate(turn, x + pw / 2f, y + ph / 2f)
        pig?.setBounds(x.toInt(), y.toInt(), (x + pw).toInt(), (y + ph).toInt())
        pig?.draw(canvas)
        canvas.restore()
        if (wiggle >= 0f) {
            val f = wiggle / 1.2f
            for (k in 0 until 5) {
                val a = k * 1.256f + 0.3f
                val dist = (10 + f * 26) * d
                p.color = C.alpha(spectrumColor(k * 72f), 1f - f)
                val sx = x + pw / 2f + Math.cos(a.toDouble()).toFloat() * dist
                val sy = y + ph / 2f + Math.sin(a.toDouble()).toFloat() * dist * 0.7f
                val sz = 2.4f * d
                canvas.drawRect(sx - sz, sy - sz * 0.2f, sx + sz, sy + sz * 0.2f, p)
                canvas.drawRect(sx - sz * 0.2f, sy - sz, sx + sz * 0.2f, sy + sz, p)
            }
        }
    }
}

/** The card meter as a wall: two courses of bricks, the used part laid in colour. */
class BrickMeter(ctx: Context, private val frac: Float, private val color: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    private fun bricks(canvas: Canvas, fill: Int, top: Int) {
        val d = resources.displayMetrics.density
        val mortar = 1.5f * d
        val bw = 22 * d
        val course = (height - mortar) / 2f
        for (row in 0..1) {
            val y0 = row * (course + mortar)
            var x = if (row == 1) -bw / 2f else 0f
            while (x < width) {
                box.set(maxOf(x, 0f), y0, minOf(x + bw - mortar, width.toFloat()), y0 + course)
                p.color = fill
                canvas.drawRoundRect(box, 1.5f * d, 1.5f * d, p)
                if (top != 0) {
                    p.color = top
                    canvas.drawRect(box.left + d, box.top + 0.6f * d, box.right - d, box.top + 1.6f * d, p)
                }
                x += bw
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        bricks(canvas, C.SURFACE2, 0)
        val fw = width * frac.coerceIn(0f, 1f)
        if (fw <= 0f) return
        canvas.save()
        canvas.clipRect(0f, 0f, fw, height.toFloat())
        bricks(canvas, color, C.alpha(Color.WHITE, 0.25f))
        canvas.restore()
    }
}

/**
 * The dark side's light show: laser beams fanning up from the stage and sweeping through the haze,
 * the moon hanging over them. Tap to change the colour; drag the moon to spin it.
 */
class LaserShow(ctx: Context) : Ticking(ctx) {
    var onColour: ((Int) -> Unit)? = null
    var onSpin: (() -> Unit)? = null
    private var colour = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val disk = Path()
    private var haze: Shader? = null
    private var glow: Shader? = null
    private var starXY = FloatArray(0)
    private var spin = 0f
    private var spinV = 0f
    private var spun = 0f
    private var spunDone = false
    private var dragging = false
    private var moved = false
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastT = 0L
    private var flash = -1f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop

    init {
        isClickable = true
        contentDescription = Personality.Say.LASER_DESC
        accessibilityDelegate = ButtonRole
    }

    private val laser get() = Color.parseColor(Personality.LASERS[colour])
    private val mx get() = width * 0.5f
    private val my get() = height * 0.30f
    private val mr get() = minOf(width, height) * 0.16f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        val r = java.util.Random(1971)
        starXY = FloatArray(120) { i -> if (i % 2 == 0) r.nextFloat() * w else r.nextFloat() * h * 0.8f }
        disk.reset()
        disk.addCircle(mx, my, mr, Path.Direction.CW)
        glow = RadialGradient(mx, my, mr * 1.8f, intArrayOf(C.alpha(Color.WHITE, 0.16f), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        shade()
    }

    private fun shade() {
        if (height == 0) return
        haze = LinearGradient(0f, height.toFloat(), 0f, height * 0.45f, C.alpha(laser, 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }

    override fun performClick(): Boolean {
        super.performClick()
        colour = (colour + 1) % Personality.LASERS.size
        shade()
        flash = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onColour?.invoke(colour)
        invalidate()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; lastT = e.eventTime; moved = false
                val dx = e.x - mx; val dy = e.y - my
                dragging = dx * dx + dy * dy <= mr * mr * 1.6f
                if (dragging) { spinV = 0f; parent?.requestDisallowInterceptTouchEvent(true) }
            }
            MotionEvent.ACTION_MOVE -> {
                if (Math.abs(e.x - downX) > slop || Math.abs(e.y - downY) > slop) moved = true
                if (dragging) {
                    val deg = (e.x - lastX) * 0.8f
                    spin += deg
                    count(deg)
                    spinV = deg / maxOf(1L, e.eventTime - lastT)
                    lastX = e.x; lastT = e.eventTime
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (e.actionMasked == MotionEvent.ACTION_UP && !moved) performClick()
                if (dragging) parent?.requestDisallowInterceptTouchEvent(false)
                dragging = false
            }
        }
        return true
    }

    private fun count(deg: Float) {
        spun += Math.abs(deg)
        if (!spunDone && spun >= 360f) { spunDone = true; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onSpin?.invoke() }
    }

    override fun tick(s: Float) {
        val ms = s * 1000f
        if (!dragging) {
            val deg = spinV * ms
            spin += deg + s * 5f
            if (spinV != 0f) count(deg)
            spinV *= Math.exp(-ms / 700.0).toFloat()
            if (Math.abs(spinV) < 0.001f) spinV = 0f
        }
        if (flash >= 0f) { flash += s; if (flash > 0.35f) flash = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        // stars
        for (i in 0 until starXY.size / 2) {
            val tw = 0.5f + 0.5f * Math.sin((t * 1.4f + i).toDouble()).toFloat()
            p.color = C.alpha(Color.WHITE, 0.15f + 0.5f * tw)
            canvas.drawCircle(starXY[i * 2], starXY[i * 2 + 1], (0.6f + (i % 3) * 0.35f) * d, p)
        }
        // haze over the stage
        p.shader = haze
        canvas.drawRect(0f, h * 0.45f, w, h, p)
        p.shader = null
        // the beams: a fan from the floor, each one swaying on its own
        val c = laser
        val n = 9
        val len = h * 1.4f
        for (i in 0 until n) {
            val ox = w * (0.2f + 0.6f * i / (n - 1))
            val spread = (i - (n - 1) / 2f) * 11f
            val sway = Math.sin(t * 0.8 + i * 0.7).toFloat() * 14f + Math.sin(t * 0.33).toFloat() * 10f
            val a = Math.toRadians((-90f + spread + sway).toDouble())
            val ex = ox + Math.cos(a).toFloat() * len
            val ey = h + Math.sin(a).toFloat() * len
            p.color = C.alpha(c, 0.10f)
            p.strokeWidth = 7 * d
            canvas.drawLine(ox, h, ex, ey, p)
            p.color = C.alpha(c, 0.75f)
            p.strokeWidth = 1.4f * d
            canvas.drawLine(ox, h, ex, ey, p)
        }
        // the moon, over the lasers
        p.shader = glow
        canvas.drawCircle(mx, my, mr * 1.8f, p)
        p.shader = null
        canvas.save()
        canvas.clipPath(disk)
        p.color = Color.parseColor("#d8d6e6")
        canvas.drawCircle(mx, my, mr, p)
        canvas.rotate(spin, mx, my)
        val r = java.util.Random(7)
        for (k in 0 until 9) {
            val a = r.nextFloat() * 6.283f
            val dist = r.nextFloat() * mr * 0.8f
            val cr = mr * (0.07f + r.nextFloat() * 0.13f)
            val x = mx + Math.cos(a.toDouble()).toFloat() * dist
            val y = my + Math.sin(a.toDouble()).toFloat() * dist
            p.color = Color.parseColor("#a9a7bd")
            canvas.drawCircle(x, y, cr, p)
            p.color = Color.parseColor("#c3c1d4")
            canvas.drawCircle(x - cr * 0.15f, y - cr * 0.15f, cr * 0.72f, p)
        }
        canvas.restore()
        canvas.save()
        canvas.clipPath(disk)
        // its dark side, lit at the edge by the laser colour
        p.color = C.alpha(Color.parseColor("#05050c"), 0.82f)
        canvas.drawCircle(mx + mr * 0.62f, my - mr * 0.12f, mr * 1.02f, p)
        canvas.restore()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        p.color = C.alpha(c, 0.45f)
        canvas.drawCircle(mx, my, mr, p)
        p.style = Paint.Style.FILL
        if (flash >= 0f) {
            p.color = C.alpha(c, 0.18f * (1f - flash / 0.35f))
            canvas.drawRect(0f, 0f, w, h, p)
        }
    }
}

/** The focus timer's face: a ring of 60 ticks with the time left in the middle. */
class TimeRing(ctx: Context) : Ticking(ctx, 200L) {
    var onDone: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = LIGHT }
    private val arc = RectF()
    private var lastMin = -1L

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }

    override fun tick(s: Float) {
        if (DarkSide.running && DarkSide.left() <= 0L) {
            keepScreenOn = false
            onDone?.invoke()
            return
        }
        val m = DarkSide.left() / 60_000L
        if (m != lastMin) {
            lastMin = m
            contentDescription = if (DarkSide.running) "Time left: ${m + 1} minutes" else "Timer set to ${DarkSide.minutes} minutes"
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) * 0.44f
        val left = DarkSide.left()
        val total = if (DarkSide.running) DarkSide.lengthMs else left
        val f = if (total > 0) left.toFloat() / total else 0f
        for (k in 0 until 60) {
            val a = Math.toRadians(k * 6.0 - 90.0)
            val long = k % 5 == 0
            val inner = r - (if (long) 10 else 5) * d
            val on = k / 60f < f
            p.color = if (on) spectrumColor(k * 6f) else C.alpha(C.TEXT, 0.14f)
            p.strokeWidth = (if (long) 2.2f else 1.3f) * d
            canvas.drawLine(cx + Math.cos(a).toFloat() * inner, cy + Math.sin(a).toFloat() * inner,
                cx + Math.cos(a).toFloat() * r, cy + Math.sin(a).toFloat() * r, p)
        }
        // the sweep: a dot at the end of the time left
        if (DarkSide.running) {
            val a = Math.toRadians(f * 360.0 - 90.0)
            p.color = C.TEXT
            canvas.drawCircle(cx + Math.cos(a).toFloat() * (r + 6 * d), cy + Math.sin(a).toFloat() * (r + 6 * d), 3 * d, p)
        }
        val secs = (left + 999) / 1000
        txt.color = C.TEXT
        txt.textSize = 44 * d
        canvas.drawText("%d:%02d".format(secs / 60, secs % 60), cx, cy + 14 * d, txt)
        txt.color = C.TEXT_MUTED
        txt.textSize = 12 * d
        canvas.drawText(if (DarkSide.running) "FOCUS" else "READY", cx, cy + 40 * d, txt)
    }
}
