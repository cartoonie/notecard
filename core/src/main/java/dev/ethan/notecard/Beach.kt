package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/*
 * Long Beach: a nod to 90s Long Beach ska-punk and dub. A sunset over the water, a pier, a
 * dalmatian that plays fetch, the cat skating the boardwalk, checkered ska panels, and a dub
 * sound system you can play. Song titles only: no lyrics, logos, artwork, names or likenesses.
 */

private fun col(hex: String) = Color.parseColor(hex)

// =================================================================== the home-screen beach

/** Sunset at the beach: the cat on a towel, the pier, gulls, and a dalmatian. Tap to throw the ball. */
class BeachHero(ctx: Context) : TapHero(ctx, Personality.Say.BEACH_DESC) {
    var onFetch: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    // 0 sitting, 1 chasing the ball, 2 bringing it back
    private var mode = 0
    private var dogX = 0.42f
    private var face = 1f
    private var ballT = -1f
    private var ballFrom = 0f
    private var ballTo = 0f
    private var blink = 0f

    override fun tap() {
        if (mode != 0) return
        ballFrom = 0.2f; ballTo = 0.55f + rnd.nextFloat() * 0.38f; ballT = 0f; mode = 1
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    override fun tick(s: Float) {
        if (ballT >= 0f && ballT < 1f) ballT = minOf(1f, ballT + s * 1.3f)
        val run = 0.55f * s
        when (mode) {
            1 -> { val target = ballTo; face = if (target > dogX) 1f else -1f
                if (ballT >= 1f) { if (abs(target - dogX) < run) { dogX = target; mode = 2; ballT = -1f } else dogX += run * face } else dogX += run * 0.5f * face }
            2 -> { face = -1f; val home = 0.3f; if (dogX - home < run) { dogX = home; mode = 0; face = 1f; onFetch?.invoke() } else dogX -= run }
        }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.008f) 0.15f else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val horizon = h * 0.5f; val shore = h * 0.7f
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // sky
        p.shader = LinearGradient(0f, 0f, 0f, horizon, intArrayOf(col("#ffd59a"), col("#ffab70"), col("#ff7f5c")), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, horizon, p); p.shader = null
        // the setting sun, retro-striped
        val sx = w * 0.42f; val sr = h * 0.22f
        p.color = col("#ffe27a")
        canvas.save(); canvas.clipRect(0f, 0f, w, horizon); canvas.drawCircle(sx, horizon, sr, p)
        p.color = col("#ff9a66")
        for (k in 0 until 4) { val y = horizon - sr * (0.12f + k * 0.17f); canvas.drawRect(sx - sr, y, sx + sr, y + (4 - k) * 1.2f * d, p) }
        canvas.restore()
        // gulls
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.strokeCap = Paint.Cap.ROUND; p.color = col("#5a3a30")
        for (k in 0..2) {
            val gx = ((t * (14 + k * 5) * d + k * w / 3) % (w + 40 * d)) - 20 * d; val gy = h * (0.12f + k * 0.07f)
            val fl = sin(t * 6 + k) * 3 * d
            path.reset(); path.moveTo(gx - 7 * d, gy - fl); path.quadTo(gx - 3 * d, gy - 4 * d, gx, gy); path.quadTo(gx + 3 * d, gy - 4 * d, gx + 7 * d, gy - fl); canvas.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
        // sea
        p.shader = LinearGradient(0f, horizon, 0f, shore, col("#3a7fa8"), col("#1d5e85"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, horizon, w, shore, p); p.shader = null
        p.color = C.alpha(col("#ffe27a"), 0.55f)
        for (k in 0 until 6) { val y = horizon + 4 * d + k * 5 * d; val half = sr * (0.9f - k * 0.13f) + sin(t * 2 + k) * 4 * d; canvas.drawRect(sx - half, y, sx + half, y + 1.5f * d, p) }
        p.color = C.alpha(Color.WHITE, 0.35f)
        for (k in 0 until 5) { val y = horizon + (k + 1) * (shore - horizon) / 6; val off = (t * 12 * d * (k + 1) * 0.3f) % (60 * d)
            var x = -60 * d + off; while (x < w) { canvas.drawRect(x, y, x + 22 * d, y + 1 * d, p); x += 60 * d } }
        // the pier
        p.color = col("#4a3328")
        val pierTop = horizon + 6 * d
        canvas.drawRect(w * 0.68f, pierTop, w, pierTop + 4 * d, p)
        var px = w * 0.7f; while (px < w) { canvas.drawRect(px, pierTop + 4 * d, px + 2.5f * d, shore - 6 * d + (px - w * 0.7f) * 0.15f, p); px += 14 * d }
        p.color = col("#ffe27a"); canvas.drawCircle(w * 0.9f, pierTop - 10 * d, 2.5f * d, p)
        p.color = col("#4a3328"); canvas.drawRect(w * 0.9f - 0.8f * d, pierTop - 8 * d, w * 0.9f + 0.8f * d, pierTop, p)
        // sand and the foam line
        p.color = col("#f3d9a6"); canvas.drawRect(0f, shore, w, h, p)
        p.color = col("#e8c68a"); for (k in 0 until 30) { val r2 = java.util.Random(k.toLong()); canvas.drawCircle(r2.nextFloat() * w, shore + 8 * d + r2.nextFloat() * (h - shore), 1 * d, p) }
        p.color = C.alpha(Color.WHITE, 0.85f)
        path.reset(); path.moveTo(0f, shore + 3 * d)
        var fx = 0f; while (fx <= w) { path.lineTo(fx, shore + 3 * d + sin(fx / (24 * d) + t * 1.4f) * 3 * d); fx += 8 * d }
        path.lineTo(w, shore - 2 * d); path.lineTo(0f, shore - 2 * d); path.close(); canvas.drawPath(path, p)
        // a palm on the left
        p.color = col("#3b2a24")
        p.style = Paint.Style.STROKE; p.strokeWidth = 6 * d
        path.reset(); path.moveTo(w * 0.07f, h); path.quadTo(w * 0.04f, h * 0.55f, w * 0.12f, h * 0.22f); canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        val tx = w * 0.12f; val ty = h * 0.22f
        for (k in 0 until 6) {
            val a = -PI.toFloat() * (0.05f + k * 0.18f) + sin(t * 1.2f + k) * 0.05f
            path.reset(); path.moveTo(tx, ty)
            path.quadTo(tx + cos(a) * 30 * d, ty + sin(a) * 30 * d - 8 * d, tx + cos(a) * 52 * d, ty + sin(a) * 40 * d + 14 * d)
            path.quadTo(tx + cos(a) * 26 * d, ty + sin(a) * 22 * d + 4 * d, tx, ty); canvas.drawPath(path, p)
        }
        // the towel and the cat
        val towelY = h * 0.86f; val cx = w * 0.2f
        for (k in 0 until 5) { p.color = if (k % 2 == 0) col("#d9480f") else col("#fff4dd"); canvas.drawRect(cx - 30 * d + k * 12 * d, towelY, cx - 18 * d + k * 12 * d, towelY + 12 * d, p) }
        drawCat(canvas, cx, towelY + 2 * d, d)
        // the ball
        if (ballT >= 0f) {
            val bx = (ballFrom + (ballTo - ballFrom) * ballT) * w
            val by = towelY - 30 * d - sin(ballT * PI.toFloat()) * h * 0.35f + ballT * 28 * d
            p.color = col("#c6e842"); canvas.drawCircle(bx, by, 4.5f * d, p)
            p.color = C.alpha(Color.BLACK, 0.12f); canvas.drawOval(bx - 5 * d, h * 0.9f, bx + 5 * d, h * 0.9f + 2 * d, p)
        }
        drawDog(canvas, dogX * w, h * 0.9f, d)
        canvas.restore()
    }

    private fun drawCat(canvas: Canvas, x: Float, base: Float, d: Float) {
        p.color = col("#14100e")
        canvas.drawOval(x - 11 * d, base - 22 * d, x + 11 * d, base + 2 * d, p)
        canvas.drawCircle(x, base - 27 * d, 9 * d, p)
        path.reset(); path.moveTo(x - 8 * d, base - 31 * d); path.lineTo(x - 7 * d, base - 40 * d); path.lineTo(x - 2 * d, base - 34 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(x + 8 * d, base - 31 * d); path.lineTo(x + 7 * d, base - 40 * d); path.lineTo(x + 2 * d, base - 34 * d); path.close(); canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND
        val sw = sin(t * 2.2f) * 4 * d
        path.reset(); path.moveTo(x + 9 * d, base - 2 * d); path.quadTo(x + 22 * d, base - 4 * d + sw, x + 20 * d, base - 16 * d + sw); canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        p.color = C.AMBER
        val eh = if (blink > 0f) 0.5f * d else 2.2f * d
        canvas.drawOval(x - 5.5f * d, base - 28 * d - eh, x - 1.5f * d, base - 28 * d + eh, p)
        canvas.drawOval(x + 1.5f * d, base - 28 * d - eh, x + 5.5f * d, base - 28 * d + eh, p)
    }

    private fun drawDog(canvas: Canvas, x: Float, base: Float, d: Float) {
        canvas.save(); canvas.translate(x, base); canvas.scale(face, 1f)
        val running = mode != 0
        val gait = if (running) sin(t * 22f) else 0f
        p.color = C.alpha(Color.BLACK, 0.12f); canvas.drawOval(-18 * d, -1 * d, 18 * d, 3 * d, p)
        p.color = col("#fdfcf8"); p.strokeWidth = 3.2f * d; p.strokeCap = Paint.Cap.ROUND
        if (running) {
            canvas.drawLine(-10 * d, -12 * d, -12 * d - gait * 5 * d, 0f, p); canvas.drawLine(-7 * d, -12 * d, -5 * d + gait * 5 * d, 0f, p)
            canvas.drawLine(9 * d, -12 * d, 11 * d + gait * 5 * d, 0f, p); canvas.drawLine(6 * d, -12 * d, 4 * d - gait * 5 * d, 0f, p)
        } else {
            canvas.drawLine(-9 * d, -10 * d, -12 * d, 0f, p); canvas.drawLine(8 * d, -12 * d, 8 * d, 0f, p); canvas.drawLine(4 * d, -12 * d, 4 * d, 0f, p)
        }
        // body, sitting tilts it up
        canvas.save(); if (!running) canvas.rotate(-18f, -8 * d, -10 * d)
        canvas.drawOval(-14 * d, -20 * d, 12 * d, -8 * d, p)
        p.color = col("#14100e")
        for ((sx, sy, r) in listOf(Triple(-8f, -15f, 2.2f), Triple(-2f, -11f, 1.6f), Triple(4f, -16f, 2f), Triple(8f, -12f, 1.4f), Triple(-11f, -11f, 1.3f)))
            canvas.drawCircle(sx * d, sy * d, r * d, p)
        canvas.restore()
        // tail
        p.color = col("#fdfcf8"); p.strokeWidth = 2.2f * d
        val wag = sin(t * (if (running) 20f else 12f)) * 4 * d
        canvas.drawLine(-13 * d, -16 * d, -20 * d, -22 * d + wag, p)
        // head
        val hy = if (running) -20 * d else -28 * d
        canvas.drawCircle(14 * d, hy, 6.5f * d, p)
        canvas.drawOval(16 * d, hy - 1 * d, 24 * d, hy + 5 * d, p)
        p.color = col("#14100e")
        canvas.drawOval(9 * d, hy - 4 * d, 14 * d, hy + 6 * d, p)
        canvas.drawCircle(23.5f * d, hy + 1 * d, 1.6f * d, p)
        canvas.drawCircle(16 * d, hy - 2 * d, 1.2f * d, p)
        canvas.drawCircle(19 * d, hy - 4 * d, 1 * d, p)
        if (mode == 2) { p.color = col("#c6e842"); canvas.drawCircle(24 * d, hy + 5 * d, 4 * d, p) }
        if (!running) { p.color = col("#e85a7a"); canvas.drawOval(20 * d, hy + 4 * d, 23 * d, hy + 9 * d + abs(sin(t * 5)) * 2 * d, p) }
        canvas.restore()
    }
}

// =================================================================== behind every screen

/** Faint waves along the bottom, gulls drifting over and a warm glare in the corner. */
class Shoreline(ctx: Context) : Ticking(ctx, 60L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.shader = RadialGradient(w, 0f, w * 0.8f, C.alpha(col("#ffb35c"), 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        val tt = if (calm) 0f else t
        for (k in 0 until 3) {
            p.color = C.alpha(intArrayOf(col("#7fb6d6"), col("#4f93bd"), col("#2f6f99"))[k], 0.12f + k * 0.04f)
            val top = h - (70 - k * 20) * d
            path.reset(); path.moveTo(0f, h)
            var x = 0f; while (x <= w) { path.lineTo(x, top + sin(x / ((50 + k * 14) * d) + tt * (0.6f + k * 0.3f)) * 6 * d); x += 10 * d }
            path.lineTo(w, h); path.close(); canvas.drawPath(path, p)
        }
        if (calm) return
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; p.strokeCap = Paint.Cap.ROUND; p.color = C.alpha(col("#5a3a30"), 0.35f)
        for (k in 0..1) {
            val gx = ((t * (9 + k * 4) * d + k * w / 2) % (w + 40 * d)) - 20 * d; val gy = h * (0.18f + k * 0.22f) + sin(t * 0.7f + k) * 12 * d
            val fl = sin(t * 5 + k) * 3 * d
            path.reset(); path.moveTo(gx - 8 * d, gy - fl); path.quadTo(gx - 3 * d, gy - 5 * d, gx, gy); path.quadTo(gx + 3 * d, gy - 5 * d, gx + 8 * d, gy - fl); canvas.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
    }
}

/** The cat skates the boardwalk. Tap and it does a kickflip. */
class Skater(ctx: Context) : Cruiser(ctx, "The cat skating the boardwalk. Tap it for a kickflip.", 14f, 9f) {
    override fun ground(canvas: Canvas) {
        val y = height * 0.82f
        p.color = col("#c9a173"); canvas.drawRect(0f, y, width.toFloat(), y + 6 * d, p)
        p.color = col("#a37e55")
        var x = 0f; while (x < width) { canvas.drawRect(x, y, x + 1.2f * d, y + 6 * d, p); x += 14 * d }
    }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val base = height * 0.82f
        val jump = if (r >= 0f) sin((r * 1.6f).coerceAtMost(1f) * PI.toFloat()) * 26 * d else 0f
        val flip = if (r >= 0f) (r * 1.6f).coerceAtMost(1f) * 360f else 0f
        // board
        val sy = cos(Math.toRadians(flip.toDouble())).toFloat()
        canvas.save(); canvas.translate(x, base - 4 * d - jump); canvas.scale(1f, if (abs(sy) < 0.15f) 0.15f else sy)
        p.color = col("#d9480f"); canvas.drawRoundRect(-14 * d, -2 * d, 14 * d, 1 * d, 2 * d, 2 * d, p)
        p.color = col("#14100e"); canvas.drawRect(-10 * d, 1 * d, -6 * d, 2 * d, p); canvas.drawRect(6 * d, 1 * d, 10 * d, 2 * d, p)
        p.color = col("#fff4dd"); canvas.drawCircle(-8 * d, 3.5f * d, 2 * d, p); canvas.drawCircle(8 * d, 3.5f * d, 2 * d, p)
        canvas.restore()
        // the cat, crouched
        val cy = base - 8 * d - jump - (if (r >= 0f) 4 * d else 0f)
        p.color = col("#14100e")
        canvas.drawOval(x - 9 * d, cy - 16 * d, x + 7 * d, cy, p)
        canvas.drawCircle(x + 6 * d, cy - 19 * d, 6 * d, p)
        path.reset(); path.moveTo(x + 2 * d, cy - 22 * d); path.lineTo(x + 3 * d, cy - 29 * d); path.lineTo(x + 6 * d, cy - 24 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(x + 10 * d, cy - 22 * d); path.lineTo(x + 10 * d, cy - 29 * d); path.lineTo(x + 7 * d, cy - 24 * d); path.close(); canvas.drawPath(path, p)
        p.strokeWidth = 2.4f * d; p.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(x - 9 * d, cy - 8 * d, x - 17 * d, cy - 16 * d + sin(t * 6) * 2 * d, p)
        p.color = C.AMBER; canvas.drawCircle(x + 5 * d, cy - 20 * d, 1.3f * d, p); canvas.drawCircle(x + 8.5f * d, cy - 20 * d, 1.3f * d, p)
        // backwards cap
        p.color = col("#1d5e85"); canvas.drawArc(x + 0.5f * d, cy - 26 * d, x + 11.5f * d, cy - 17 * d, 180f, 180f, true, p)
        canvas.drawRect(x - 4 * d, cy - 22 * d, x + 1 * d, cy - 20.5f * d, p)
        // speed lines
        p.color = C.alpha(col("#a37e55"), 0.6f)
        for (k in 0..2) canvas.drawRect(x - 22 * d - k * 8 * d, cy - 12 * d + k * 5 * d, x - 14 * d - k * 8 * d, cy - 11 * d + k * 5 * d, p)
    }
}

// =================================================================== the sound system

/** Sounds the dub desk needs that the other screens don't. */
private object DubSounds {
    private const val R = Synth.RATE
    /** A short, choppy offbeat guitar chord. */
    fun skank(notes: IntArray): FloatArray {
        val b = FloatArray((R * 0.16f).toInt())
        for (i in b.indices) { val t = i.toFloat() / R
            var x = 0f
            for ((j, n) in notes.withIndex()) { val ph = (t * Sounds.midi(n) * (1f + j * 0.002f)) % 1f; x += (ph * 2 - 1) * 0.5f + (if (ph < 0.5f) 0.25f else -0.25f) }
            b[i] = x / notes.size * 0.55f * exp(-t * 24) * minOf(1f, t * 600) }
        return b
    }
    /** An organ chord with three drawbars, short, for the bubble. */
    fun organ(notes: IntArray): FloatArray {
        val b = FloatArray((R * 0.2f).toInt())
        for (i in b.indices) { val t = i.toFloat() / R
            var x = 0.0
            for (n in notes) { val f = Sounds.midi(n).toDouble(); x += sin(2 * PI * f * t) + 0.5 * sin(4 * PI * f * t) + 0.3 * sin(6 * PI * f * t) }
            b[i] = (x / notes.size * 0.16 * minOf(1f, t * 300) * minOf(1f, (0.2f - t) * 40)).toFloat() }
        return b
    }
}

/** A dub sound system: a one-drop riddim on four channels, with echo, siren and the drop under your fingers. */
class DubDesk(ctx: Context) : SoundView(ctx, 33L) {
    var onStart: (() -> Unit)? = null
    var onSiren: (() -> Unit)? = null
    var onEcho: (() -> Unit)? = null
    var onDrop: (() -> Unit)? = null
    var onMarathon: (() -> Unit)? = null
    val names = arrayOf("DRUMS", "BASS", "SKANK", "ORGAN")
    @Volatile var on = booleanArrayOf(true, true, true, true)
    @Volatile var playing = false
        private set
    @Volatile private var echoHeld = false
    @Volatile private var sirenHeld = false
    @Volatile private var dropHeld = false
    private val levels = FloatArray(4)
    @Volatile private var lv = FloatArray(4)
    private var played = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    private val pads = arrayOf("ECHO", "SIREN", "DROP")
    private val padDown = BooleanArray(3)
    private val padPointer = IntArray(3) { -1 }

    // ---- sound thread
    private class V(val s: FloatArray, val ch: Int, val g: Float) { var i = 0 }
    private val voices = ArrayList<V>()
    private val bpm = 76f
    private var smp = 0L
    private var step = 0
    private var nextStep = 0L
    private val delay = FloatArray((Synth.RATE * 60f / 76f * 0.75f).toInt())
    private var dAt = 0
    private var dLp = 0f
    private var sirenPh = 0.0
    private var sirenT = 0.0
    private var sirenEnv = 0f
    private val chords = arrayOf(intArrayOf(57, 61, 64), intArrayOf(62, 66, 69), intArrayOf(64, 68, 71), intArrayOf(62, 66, 69))
    private val roots = intArrayOf(33, 38, 40, 38)
    private val skanks by lazy { chords.map { DubSounds.skank(it) } }
    private val organs by lazy { chords.map { DubSounds.organ(it.map { n -> n + 12 }.toIntArray()) } }
    private val basses = HashMap<Int, FloatArray>()

    init { contentDescription = "Dub sound system. Four channels you can switch on and off, and three pads to hold: echo, siren and drop." }

    private val mixer: (FloatArray) -> Unit = { buf ->
        val stepLen = (60.0 / bpm / 2 * Synth.RATE).toLong()
        val peak = FloatArray(4)
        for (i in buf.indices) {
            if (smp >= nextStep) { trigger(step); step++; nextStep += stepLen }
            smp++
            var dry = 0f; var send = 0f
            val it = voices.iterator()
            while (it.hasNext()) {
                val v = it.next()
                val x = v.s[v.i] * v.g
                val dropped = dropHeld && v.ch >= 2
                val live = on[v.ch] && !dropped
                if (live) { dry += x; if (abs(x) > peak[v.ch]) peak[v.ch] = abs(x) }
                if (echoHeld && v.ch >= 2 && on[v.ch]) send += x
                if (echoHeld && v.ch == 0 && v.s === Sounds.snare && on[0]) send += x
                v.i++
                if (v.i >= v.s.size) it.remove()
            }
            // the siren
            val target = if (sirenHeld) 1f else 0f
            sirenEnv += (target - sirenEnv) * 0.002f
            if (sirenEnv > 0.001f) {
                sirenT += 1.0 / Synth.RATE
                val f = 520 + 380 * sin(2 * PI * 2.6 * sirenT) + 120 * sin(2 * PI * 0.15 * sirenT)
                sirenPh += 2 * PI * f / Synth.RATE
                val sq = if (sin(sirenPh) > 0) 1f else -1f
                val sv = sq * 0.12f * sirenEnv
                dry += sv; send += sv * 0.8f
            }
            // the echo, darker on every repeat
            val back = delay[dAt]
            dLp += (send + back * 0.62f - dLp) * 0.3f
            delay[dAt] = dLp
            dAt = (dAt + 1) % delay.size
            buf[i] += dry + back * 0.7f
        }
        lv = peak
    }

    private fun bass(n: Int, len: Float): FloatArray = basses.getOrPut(n * 10 + (len * 4).toInt()) { Sounds.bass(Sounds.midi(n), len) }

    private fun trigger(s: Int) {
        val bar = (s / 8) % 4; val b = s % 8
        // one drop: kick and rim together on three, hats on every eighth
        if (b == 4) { voices.add(V(Sounds.kick, 0, 0.9f)); voices.add(V(Sounds.snare, 0, 0.45f)) }
        voices.add(V(Sounds.hat, 0, if (b % 2 == 1) 0.45f else 0.25f))
        // bass: root, rest, then walking up into the next bar
        val r = roots[bar]
        when (b) { 0 -> voices.add(V(bass(r, 0.5f), 1, 0.9f)); 3 -> voices.add(V(bass(r + 7, 0.25f), 1, 0.7f))
            5 -> voices.add(V(bass(r + 12, 0.25f), 1, 0.6f)); 6 -> voices.add(V(bass(r + 4, 0.25f), 1, 0.7f)) }
        // the skank on the offbeats, the organ bubbling after it
        if (b % 2 == 1) voices.add(V(skanks[bar], 2, 0.8f))
        if (b == 2 || b == 3 || b == 6 || b == 7) voices.add(V(organs[bar], 3, if (b % 2 == 0) 0.5f else 0.35f))
    }

    fun start() {
        if (playing) return
        playing = true; smp = 0; step = 0; nextStep = 0; voices.clear()
        synth.gen = mixer; onStart?.invoke()
    }
    fun stop() { playing = false; synth.gen = null; voices.clear() }
    override fun resumed() { if (playing) synth.gen = mixer }

    fun toggle(ch: Int) { on = on.copyOf().also { it[ch] = !it[ch] }; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); invalidate() }

    private fun padTop() = height * 0.72f
    private fun stripTop() = height * 0.42f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val x = e.getX(i); val y = e.getY(i)
                if (y >= padTop()) { val k = (x / width * 3).toInt().coerceIn(0, 2); press(k, true); padPointer[k] = id }
                else if (y >= stripTop()) toggle((x / width * 4).toInt().coerceIn(0, 3))
                else if (!playing) start()
            }
            MotionEvent.ACTION_POINTER_UP -> for (k in 0..2) if (padPointer[k] == id) { press(k, false); padPointer[k] = -1 }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { for (k in 0..2) if (padDown[k]) press(k, false); padPointer.fill(-1); parent?.requestDisallowInterceptTouchEvent(false) }
        }
        return true
    }

    private fun press(k: Int, down: Boolean) {
        padDown[k] = down
        if (down) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        when (k) {
            0 -> { echoHeld = down; if (down && playing) onEcho?.invoke() }
            1 -> { sirenHeld = down; if (down) { if (!playing) start(); onSiren?.invoke() } }
            else -> { dropHeld = down; if (down && playing) onDrop?.invoke() }
        }
        invalidate()
    }

    override fun tick(s: Float) {
        val l = lv
        for (k in 0..3) levels[k] = maxOf(l[k], levels[k] - s * 1.8f)
        if (playing) { played += s; if (played > 120f) { played = -1e9f; onMarathon?.invoke() } }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#1b1713"); canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p)
        // the speaker stack
        val st = stripTop()
        val boxW = w / 4
        for (k in 0..3) {
            val l = k * boxW + 6 * d; val r = (k + 1) * boxW - 6 * d
            p.color = col("#2b241d"); canvas.drawRoundRect(l, 10 * d, r, st - 10 * d, 6 * d, 6 * d, p)
            val cx = (l + r) / 2
            val bassy = k == 1 || k == 2
            val pump = levels[if (bassy) (if (k == 1) 1 else 0) else (if (k == 0) 2 else 3)].coerceIn(0f, 1f)
            val big = minOf(r - l, st - 20 * d) * 0.36f
            val cy = 10 * d + (st - 20 * d) * (if (bassy) 0.5f else 0.62f)
            p.color = col("#0e0c0a"); canvas.drawCircle(cx, cy, big * (if (bassy) 1f else 0.75f), p)
            p.color = col("#3a332b"); canvas.drawCircle(cx, cy, big * (if (bassy) 1f else 0.75f) * (0.82f + pump * 0.12f), p)
            p.color = col("#14110e"); canvas.drawCircle(cx, cy, big * 0.3f * (1f + pump * 0.3f), p)
            if (!bassy) { p.color = col("#3a332b"); canvas.drawCircle(cx, 10 * d + (st - 20 * d) * 0.2f, big * 0.25f, p) }
        }
        // the channel strips
        val pt = padTop()
        for (k in 0..3) {
            val l = k * boxW + 6 * d; val r = (k + 1) * boxW - 6 * d
            p.color = if (on[k]) col("#2f2a24") else col("#201c18"); canvas.drawRoundRect(l, st, r, pt - 8 * d, 6 * d, 6 * d, p)
            val segs = 10
            for (j in 0 until segs) {
                val lit = on[k] && levels[k] * 1.4f > j / segs.toFloat()
                p.color = if (lit) (if (j > 7) col("#ff4a3d") else if (j > 5) col("#f2a900") else col("#4cc46a")) else C.alpha(Color.WHITE, 0.08f)
                val y = pt - 30 * d - j * (pt - st - 46 * d) / segs
                canvas.drawRect((l + r) / 2 - 8 * d, y - 4 * d, (l + r) / 2 + 8 * d, y, p)
            }
            txt.textSize = 11 * d; txt.color = if (on[k]) Color.WHITE else C.alpha(Color.WHITE, 0.35f)
            canvas.drawText(names[k], (l + r) / 2, pt - 14 * d, txt)
            if (!on[k]) { txt.textSize = 9 * d; canvas.drawText("MUTED", (l + r) / 2, st + 14 * d, txt) }
        }
        // the pads
        val padCol = intArrayOf(col("#1d5e85"), col("#d9480f"), col("#2b7530"))
        for (k in 0..2) {
            val l = k * w / 3 + 6 * d; val r = (k + 1) * w / 3 - 6 * d
            p.color = if (padDown[k]) padCol[k] else C.alpha(padCol[k], 0.45f)
            canvas.drawRoundRect(l, pt, r, h - 8 * d, 10 * d, 10 * d, p)
            txt.textSize = 16 * d; txt.color = Color.WHITE
            canvas.drawText(pads[k], (l + r) / 2, (pt + h) / 2 + 2 * d, txt)
            txt.textSize = 9 * d; txt.color = C.alpha(Color.WHITE, 0.7f)
            canvas.drawText("HOLD", (l + r) / 2, (pt + h) / 2 + 16 * d, txt)
        }
        if (!playing) {
            txt.textSize = 15 * d; txt.color = Color.WHITE
            canvas.drawText("TAP THE SPEAKERS TO DROP THE NEEDLE", w / 2, st / 2 + 5 * d, txt)
        }
    }
}

internal fun MainActivity.soundSystem() {
    val desk = DubDesk(this)
    val info = caption("A one-drop riddim at 76 bpm. Tap a channel to mute it; hold ECHO to throw the skank into the echo, SIREN for the siren, DROP to strip it back to drums and bass.")
    desk.onStart = { achieve("sound_system") }
    desk.onSiren = { achieve("dub_siren") }
    desk.onEcho = { achieve("echo_chamber") }
    desk.onDrop = { achieve("the_drop") }
    desk.onMarathon = { achieve("dub_marathon") }
    content.addView(desk, lin(-1, dp(440)).apply { setMargins(0, 0, 0, dp(10)) })
    val r = row()
    r.addView(Btn(this, "Play").tap { desk.start() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Stop", Btn.QUIET).tap { desk.stop() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(info, lpm(0, 8))
    content.addView(caption("Everything here is made up on the spot from code: an original riddim, no samples. Hold more than one pad at once."), lpm(0, 24))
}

// =================================================================== the Look

internal fun beachLook() = Look(
    logo = R.drawable.ic_beachcat, pin = R.drawable.ic_surfboard, saveAch = "beach_save",
    heroDp = 240, hero = { a -> BeachHero(a).apply { onFetch = { val n = Achievements.bump(a, "fetches"); a.achieve("fetch"); if (n >= 10) a.achieve("good_dog") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#f2a900"), col("#f08a24"), col("#d9480f"), col("#b0400e")), col("#efe2c6"), 16, "SUN") },
    backdrop = { Shoreline(it) },
    head = Typeface.create("sans-serif-condensed", Typeface.BOLD),
    strip = { a -> Skater(a).apply { onTap = { a.achieve("beach_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#1f2a33"), col("#fffbf2")), 2.5f, 4f, false, false, false, checker = true)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#c9b58f")), 1f, 4f, false, false, false)
            else -> null
        }
    },
    pill = Pill("Sound system", R.drawable.ic_surfboard) { it.openLookPage() },
    page = Page("Sound system", "Drop the needle, then play the desk: mute channels, throw the echo, wail the siren.") { it.soundSystem() },
    hello = listOf("Get ready. The cat's waxing the board.", "Sun's out on the boardwalk.", "Sunset at the pier. Hold up a card.", "Doin' time till the sun comes up."),
    say = mapOf("HOME_TITLE" to "Paddle out: hold a card to the phone", "SAVED" to "Saved. That's what I got.", "SAVED_SUB" to "Your notes are on the card, warm from the sun.",
        "WRONG_PASSWORD" to "Wrong way: that's not this card's password.", "WIPED" to "Card wiped. Gone out with the tide.", "PINNED" to "Pinned to the board",
        "EMPTY_TITLE" to "Nothing here but sand", "EMPTY_SUB" to "Tap + to write the first one.", "SEARCH_NONE" to "No “%s” on this beach.",
        "SEARCH_HINT" to "Search the boardwalk", "ACHIEVEMENT" to "Right on · %s", "SETUP_TITLE" to "Get ready: set up this card",
        "LOCKED_TITLE" to "Doin' time: card locked", "SAVE_PREPARING" to "Waxing the board…", "SAVE_WRITING" to "Riding it in… keep it still",
        "BACKED_UP" to "Backed up. A second board in the van.", "BURNED" to "Gone with the tide. Save to clear it from the card.",
        "ROOM_TIGHT" to "High tide: %d%% full · about %d words left", "REPLAY_TOUR" to "Surf lesson: replay the tutorial",
        "WIDGET_AWAKE" to "Sun's out", "WIDGET_SLEEPY" to "Doin' time", "WIDGET_HAPPY" to "Right on", "WIDGET_BORED" to "The dog wants to play"),
    titles = mapOf("hello" to "Garden Grove", "first_save" to "What I Got", "saves_10" to "Santeria", "saves_100" to "Everything Under the Sun",
        "night_owl" to "Doin' Time", "early_bird" to "Get Ready", "streak_7" to "Same in the End", "pet_1" to "Hope", "pet_25" to "All You Need",
        "named" to "Romeo", "backup" to "Seed", "wiped" to "Paddle Out", "full" to "Greatest Hits", "burned" to "Saw Red", "perfect" to "Boss DJ",
        "themes" to "Lincoln Highway Dub", "who" to "Wrong Way", "adopt" to "Badfish", "well_fed" to "Burritos")
)
