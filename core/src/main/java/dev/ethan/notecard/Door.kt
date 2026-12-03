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
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Little Door: a spooky-sweet storybook. An old house, a small door papered over in the wall,
 * a tunnel that glows behind it, a world on the other side that's a little too nice, and the cat,
 * who comes and goes as it pleases. All original: no characters, names or scenes from any one story.
 */

private fun col(hex: String) = Color.parseColor(hex)

private fun drawKey(canvas: Canvas, p: Paint, x: Float, y: Float, d: Float, s: Float = 1f, color: Int = col("#e8c05a")) {
    p.color = color; p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f * d * s
    canvas.drawCircle(x - 9 * d * s, y, 4.5f * d * s, p)
    p.style = Paint.Style.FILL
    canvas.drawRect(x - 4.5f * d * s, y - 1.2f * d * s, x + 10 * d * s, y + 1.2f * d * s, p)
    canvas.drawRect(x + 5 * d * s, y, x + 7 * d * s, y + 4.5f * d * s, p)
    canvas.drawRect(x + 8.5f * d * s, y, x + 10 * d * s, y + 3.5f * d * s, p)
}

/** Wallpaper, a lamp, the little door and the cat. Tap to open the door; tap again to close it. */
class DoorHero(ctx: Context) : TapHero(ctx, Personality.Say.DOOR_DESC) {
    var onOpen: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var open = 0f
    private var want = 0f
    private var blink = 0f
    private val rnd = java.util.Random()

    override fun tap() {
        want = if (want > 0f) 0f else 1f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (want > 0f) onOpen?.invoke()
    }

    override fun tick(s: Float) {
        open += (want - open) * minOf(1f, s * (if (want > open) 1.2f else 2.5f))
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.006f) 0.14f else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // wallpaper
        p.color = col("#2a2650"); canvas.drawRect(0f, 0f, w, h, p)
        p.color = col("#322d5e"); var x = 0f; while (x < w) { canvas.drawRect(x, 0f, x + 9 * d, h, p); x += 26 * d }
        p.color = C.alpha(col("#8f86c9"), 0.18f)
        var row = 0; var y = 18 * d
        while (y < h) { x = if (row % 2 == 0) 13 * d else 26 * d
            while (x < w) { path.reset(); path.moveTo(x, y - 5 * d); path.lineTo(x + 4 * d, y); path.lineTo(x, y + 5 * d); path.lineTo(x - 4 * d, y); path.close(); canvas.drawPath(path, p); x += 26 * d }
            y += 24 * d; row++ }
        // lamp light
        p.shader = RadialGradient(w * 0.18f, h * 0.2f, w * 0.6f, C.alpha(col("#ffcf8a"), 0.22f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        // the floor and the baseboard
        val floor = h * 0.84f
        p.color = col("#3b2a26"); canvas.drawRect(0f, floor, w, h, p)
        p.color = col("#4a352f"); canvas.drawRect(0f, floor - 8 * d, w, floor, p)
        // the little door
        val dw = 64 * d; val dh = 88 * d
        val dl = w * 0.58f; val dt = floor - 8 * d - dh; val dr = dl + dw
        p.color = col("#140f22"); canvas.drawRoundRect(dl - 6 * d, dt - 6 * d, dr + 6 * d, floor - 8 * d, 30 * d, 30 * d, p)
        // the tunnel, when open
        if (open > 0.02f) {
            canvas.save(); path.reset(); path.addRoundRect(dl, dt, dr, floor - 8 * d, 26 * d, 26 * d, Path.Direction.CW); canvas.clipPath(path)
            for (k in 0 until 7) {
                val f = ((k / 7f + t * 0.12f) % 1f)
                val inset = f * dw * 0.45f
                p.color = mixC(col("#2b1f5c"), col("#c58cff"), (1 - f) * 0.4f + f * 0.6f * (0.7f + 0.3f * sin(t * 3)))
                p.style = Paint.Style.STROKE; p.strokeWidth = (3 - f * 2) * d
                canvas.drawRoundRect(dl + inset, dt + inset * 1.2f, dr - inset, floor - 8 * d - inset * 0.3f, (26 - f * 20) * d, (26 - f * 20) * d, p)
                p.style = Paint.Style.FILL
            }
            p.shader = RadialGradient((dl + dr) / 2, dt + dh * 0.5f, dw * 0.5f, C.alpha(col("#d9b3ff"), 0.6f * open), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawRect(dl, dt, dr, floor, p); p.shader = null
            canvas.restore()
            // light spilling onto the floor
            p.color = C.alpha(col("#c58cff"), 0.25f * open)
            path.reset(); path.moveTo(dl, floor - 8 * d); path.lineTo(dr, floor - 8 * d); path.lineTo(dr + 30 * d * open, h); path.lineTo(dl - 30 * d * open, h); path.close(); canvas.drawPath(path, p)
        }
        // the door itself, swinging in on its left hinge
        val doorR = dl + dw * (1f - open * 0.85f)
        p.shader = LinearGradient(dl, 0f, doorR, 0f, col("#7a5440"), col("#5e3f30"), Shader.TileMode.CLAMP)
        path.reset(); path.addRoundRect(dl, dt, doorR, floor - 8 * d, minOf(26 * d, (doorR - dl) / 2), 26 * d, Path.Direction.CW); canvas.drawPath(path, p); p.shader = null
        if (open < 0.6f) {
            p.color = C.alpha(col("#2a1a14"), 0.5f)
            canvas.drawRoundRect(dl + 8 * d, dt + 14 * d, doorR - 8 * d, dt + dh * 0.45f, 16 * d, 16 * d, p)
            canvas.drawRect(dl + 8 * d, dt + dh * 0.52f, doorR - 8 * d, floor - 18 * d, p)
            p.color = col("#d8b25a"); canvas.drawCircle(doorR - 12 * d, dt + dh * 0.55f, 3.5f * d, p)
            p.color = col("#0c0812"); canvas.drawCircle(doorR - 12 * d, dt + dh * 0.62f, 1.6f * d, p); canvas.drawRect(doorR - 12.6f * d, dt + dh * 0.62f, doorR - 11.4f * d, dt + dh * 0.66f, p)
        }
        // the key on its hook
        p.color = col("#8a7a6a"); canvas.drawCircle(dr + 24 * d, dt + 10 * d, 1.5f * d, p)
        drawKey(canvas, p, dr + 24 * d, dt + 22 * d + sin(t * 1.3f) * 1 * d, d, 0.8f)
        // the cat: beside the door, or slipping through it
        val catX = (dl - 34 * d) + (dl + dw * 0.5f - (dl - 34 * d)) * open
        val sc = 1f - open * 0.45f
        val cy = floor - 8 * d - (open * 22 * d)
        canvas.save(); canvas.translate(catX, cy); canvas.scale(sc, sc)
        p.color = col("#0b0910")
        canvas.drawOval(-12 * d, -26 * d, 12 * d, 0f, p)
        canvas.drawCircle(0f, -32 * d, 10 * d, p)
        path.reset(); path.moveTo(-9 * d, -36 * d); path.lineTo(-8 * d, -47 * d); path.lineTo(-2 * d, -40 * d); path.close(); canvas.drawPath(path, p)
        path.reset(); path.moveTo(9 * d, -36 * d); path.lineTo(8 * d, -47 * d); path.lineTo(2 * d, -40 * d); path.close(); canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND
        val sw = sin(t * 1.8f) * 5 * d
        path.reset(); path.moveTo(-10 * d, -4 * d); path.quadTo(-26 * d, -6 * d + sw, -22 * d, -24 * d + sw); canvas.drawPath(path, p)
        p.style = Paint.Style.FILL; p.color = C.AMBER
        val eh = if (blink > 0f) 0.6f * d else 2.4f * d
        canvas.drawOval(-6 * d, -33 * d - eh, -2 * d, -33 * d + eh, p); canvas.drawOval(2 * d, -33 * d - eh, 6 * d, -33 * d + eh, p)
        canvas.restore()
        canvas.restore()
    }
}

private fun mixC(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}

/** Old striped wallpaper and drifting dust in lamplight. */
class NightWall(ctx: Context) : Ticking(ctx, 66L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = C.alpha(col("#8f86c9"), 0.05f)
        var x = 0f; while (x < w) { canvas.drawRect(x, 0f, x + 9 * d, h, p); x += 26 * d }
        p.shader = RadialGradient(0f, 0f, w * 0.9f, C.alpha(col("#ffcf8a"), 0.1f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        if (calm) return
        val r = java.util.Random(17)
        repeat(26) {
            val bx = r.nextFloat() * w; val sp = (3 + r.nextFloat() * 6) * d
            val y = (r.nextFloat() * h - t * sp) % h; val yy = if (y < 0) y + h else y
            p.color = C.alpha(col("#f3e6c8"), 0.15f + 0.2f * (sin(t + it) * 0.5f + 0.5f))
            canvas.drawCircle(bx + sin(t * 0.4f + it) * 10 * d, yy, 1.2f * d, p)
        }
    }
}

/** A dragonfly. Tap and it lights up like a lamp. */
class Dragonfly(ctx: Context) : Cruiser(ctx, "A dragonfly. Tap it and it glows.", 15f, 10f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cy = y + sin(t * 3f) * 8 * d + sin(t * 7.3f) * 2 * d
        val glow = if (r >= 0f) sin(r * PI.toFloat()) else 0f
        if (glow > 0f) { p.shader = RadialGradient(x, cy, 50 * d, C.alpha(col("#ffd38a"), 0.55f * glow), Color.TRANSPARENT, Shader.TileMode.CLAMP); canvas.drawCircle(x, cy, 50 * d, p); p.shader = null }
        val flap = sin(t * 40f) * 0.35f
        for ((dx, len, tilt) in listOf(Triple(3f, 18f, 0.35f), Triple(-2f, 16f, 0.2f))) for (side in listOf(-1f, 1f)) {
            canvas.save(); canvas.translate(x + dx * d, cy); canvas.rotate(Math.toDegrees(((tilt + flap) * side).toDouble()).toFloat())
            p.color = C.alpha(mixC(col("#b9d7ff"), col("#ffd38a"), glow), 0.45f + glow * 0.4f)
            canvas.drawOval(-3 * d, if (side < 0f) -len * d else 0f, 3 * d, if (side < 0f) 0f else len * d, p)
            canvas.restore()
        }
        p.color = mixC(col("#2e5c7a"), col("#ffd38a"), glow)
        for (k in 0 until 7) canvas.drawCircle(x - 6 * d - k * 3.2f * d, cy + k * 0.3f * d, (2.2f - k * 0.15f) * d, p)
        p.color = mixC(col("#3d7aa0"), col("#fff0c8"), glow); canvas.drawCircle(x + 5 * d, cy, 3.4f * d, p)
        p.color = col("#1b1a33"); canvas.drawCircle(x + 7 * d, cy - 1.4f * d, 1.2f * d, p); canvas.drawCircle(x + 7 * d, cy + 1.4f * d, 1.2f * d, p)
    }
}

// =================================================================== the other side

object OtherHouse {
    val LINES = listOf("It's nicer on this side, isn't it?", "Your notes are tidier here.", "Supper is always warm here.", "Stay a little longer.",
        "Everything here is just how you like it.", "Nobody ever loses a key on this side.", "The cat knows the way back. Follow the cat.",
        "Why go back? It's raining over there.", "We kept your room exactly as you left it. Better, actually.")
    val DECOYS = listOf("a spoon", "an old coin", "a thimble")
}

/** A dark room on the other side. Drag the flashlight around; tap the three keys to unlock the way back. */
class KeyHunt(ctx: Context) : SoundView(ctx) {
    var onDone: ((Float) -> Unit)? = null
    var onDecoy: ((String) -> Unit)? = null
    var onFind: ((Int) -> Unit)? = null
    class Thing(val x: Float, val y: Float, val kind: Int) { var found = false; var fly = -1f }
    private val things = mutableListOf<Thing>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val path = Path()
    private val rnd = java.util.Random()
    private var seed = 0L
    private var lx = 0.5f; private var ly = 0.6f
    private var dx = 0f; private var dy = 0f
    var elapsed = 0f
        private set
    var done = false
        private set
    private var dawn = 0f
    private val chime by lazy { Sounds.bell(Sounds.midi(84), 1.4f) }
    private val unlock by lazy { Sounds.bell(Sounds.midi(72), 2.2f) }
    private var hum = 0.0
    private val drone: (FloatArray) -> Unit = { buf -> for (i in buf.indices) { hum += 1.0 / Synth.RATE
        buf[i] += (sin(2 * PI * 55.0 * hum) * 0.05 + sin(2 * PI * 55.7 * hum) * 0.05 + sin(2 * PI * 82.4 * hum) * 0.025 * (0.6 + 0.4 * sin(hum * 0.7))).toFloat() } }

    init { contentDescription = "A dark room. Drag to move the flashlight, tap to pick things up. Find three keys."; newRound() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); synth.gen = drone }
    override fun resumed() { synth.gen = drone }

    fun newRound() {
        things.clear(); seed = rnd.nextLong(); done = false; elapsed = 0f; dawn = 0f
        fun spot(): Pair<Float, Float> { while (true) { val x = 0.08f + rnd.nextFloat() * 0.62f; val y = 0.3f + rnd.nextFloat() * 0.62f
            if (things.none { abs(it.x - x) < 0.12f && abs(it.y - y) < 0.1f }) return x to y } }
        repeat(3) { val (x, y) = spot(); things.add(Thing(x, y, 0)) }
        for (k in 1..3) { val (x, y) = spot(); things.add(Thing(x, y, k)) }
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { parent?.requestDisallowInterceptTouchEvent(true); dx = e.x; dy = e.y; lx = e.x / width; ly = e.y / height }
            MotionEvent.ACTION_MOVE -> { lx = e.x / width; ly = e.y / height }
            MotionEvent.ACTION_UP -> { parent?.requestDisallowInterceptTouchEvent(false)
                if (hypot(e.x - dx, e.y - dy) < 14 * resources.displayMetrics.density) tapAt(e.x, e.y) }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate(); return true
    }

    private fun tapAt(x: Float, y: Float) {
        if (done) return
        val d = resources.displayMetrics.density
        val hit = things.firstOrNull { !it.found && hypot(it.x * width - x, it.y * height - y) < 30 * d } ?: return
        if (hit.kind == 0) {
            hit.found = true; hit.fly = 0f; synth.play(chime, 0.6f); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            val n = things.count { it.kind == 0 && it.found }
            onFind?.invoke(n)
            if (n == 3) { done = true; synth.play(unlock, 0.7f); onDone?.invoke(elapsed) }
        } else { synth.play(Sounds.hat, 0.6f); onDecoy?.invoke(OtherHouse.DECOYS[hit.kind - 1]) }
    }

    override fun tick(s: Float) {
        if (!done) elapsed += s else dawn = minOf(1f, dawn + s * 0.8f)
        for (k in things) if (k.fly >= 0f) { k.fly += s * 1.5f; if (k.fly > 1f) k.fly = -2f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        // the room
        p.color = col("#3a2f5c"); canvas.drawRect(0f, 0f, w, h, p)
        p.color = col("#43376a"); var sx = 0f; while (sx < w) { canvas.drawRect(sx, 0f, sx + 10 * d, h * 0.62f, p); sx += 28 * d }
        p.color = col("#4a352f"); canvas.drawRect(0f, h * 0.62f, w, h, p)
        p.color = col("#3d2b26"); var fy = h * 0.62f; while (fy < h) { canvas.drawRect(0f, fy, w, fy + 1 * d, p); fy += 14 * d }
        val r = java.util.Random(seed)
        // furniture: an armchair, a shelf, a clock, pictures, a rug
        p.color = col("#5e3a4a"); val ax = w * (0.1f + r.nextFloat() * 0.3f)
        canvas.drawRoundRect(ax, h * 0.5f, ax + 70 * d, h * 0.72f, 10 * d, 10 * d, p); canvas.drawRoundRect(ax - 6 * d, h * 0.42f, ax + 76 * d, h * 0.56f, 12 * d, 12 * d, p)
        p.color = col("#6b4a3a"); val shx = w * (0.45f + r.nextFloat() * 0.15f)
        canvas.drawRect(shx, h * 0.18f, shx + 60 * d, h * 0.2f, p); canvas.drawRect(shx, h * 0.32f, shx + 60 * d, h * 0.34f, p)
        p.color = col("#8a6a5a"); for (k in 0 until 5) canvas.drawRect(shx + 4 * d + k * 10 * d, h * 0.2f - (8 + k % 3 * 3) * d, shx + 11 * d + k * 10 * d, h * 0.2f, p)
        p.color = col("#d9c9a0"); canvas.drawCircle(w * 0.25f, h * 0.2f, 12 * d, p)
        p.color = col("#3a2f5c"); p.strokeWidth = 1.5f * d; canvas.drawLine(w * 0.25f, h * 0.2f, w * 0.25f + 7 * d * cos(t * 0.1f), h * 0.2f + 7 * d * sin(t * 0.1f), p)
        p.color = col("#7a5a7a"); canvas.drawRect(w * 0.06f, h * 0.12f, w * 0.06f + 26 * d, h * 0.12f + 32 * d, p)
        p.color = C.alpha(col("#9a4a5a"), 0.6f); canvas.drawOval(w * 0.3f, h * 0.8f, w * 0.75f, h * 0.95f, p)
        // the little door, on the right
        val dl = w * 0.8f; val dt = h * 0.42f; val dr = w * 0.95f; val db = h * 0.64f
        if (done) { p.shader = RadialGradient((dl + dr) / 2, (dt + db) / 2, (dr - dl), C.alpha(col("#d9b3ff"), 0.9f), col("#2b1f5c"), Shader.TileMode.CLAMP)
            canvas.drawRoundRect(dl, dt, dr, db, 20 * d, 20 * d, p); p.shader = null }
        else { p.color = col("#6b4a3a"); canvas.drawRoundRect(dl, dt, dr, db, 20 * d, 20 * d, p)
            p.color = col("#0c0812"); canvas.drawCircle(dr - 9 * d, (dt + db) / 2, 2 * d, p) }
        // things on the floor and the furniture
        for (k in things) {
            if (k.found && k.fly < -1f) continue
            val tx = k.x * w; val ty = k.y * h
            when (k.kind) {
                0 -> if (k.fly >= 0f) { val f = k.fly; drawKey(canvas, p, tx + (30 * d - tx) * f, ty + (24 * d - ty) * f, d, 1f + f * 0.2f) } else drawKey(canvas, p, tx, ty, d)
                1 -> { p.color = col("#b8b8c8"); canvas.drawOval(tx - 9 * d, ty - 3 * d, tx - 2 * d, ty + 3 * d, p); canvas.drawRect(tx - 2 * d, ty - 1 * d, tx + 10 * d, ty + 1 * d, p) }
                2 -> { p.color = col("#c9a14a"); canvas.drawCircle(tx, ty, 5 * d, p); p.color = col("#a8823a"); canvas.drawCircle(tx, ty, 3 * d, p) }
                else -> { p.color = col("#c0c0d0"); path.reset(); path.moveTo(tx - 5 * d, ty + 5 * d); path.lineTo(tx - 4 * d, ty - 4 * d); path.quadTo(tx, ty - 8 * d, tx + 4 * d, ty - 4 * d); path.lineTo(tx + 5 * d, ty + 5 * d); path.close(); canvas.drawPath(path, p) }
            }
        }
        // the dark, with a flashlight in it
        val dark = 0.95f * (1f - dawn * 0.85f)
        p.shader = RadialGradient(lx * w, ly * h, 85 * d, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, C.alpha(col("#06040c"), dark)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        // a glint now and then where a key is
        for (k in things) if (k.kind == 0 && !k.found) {
            val g = sin(t * 1.3f + k.x * 20f); if (g > 0.93f) { val a = (g - 0.93f) / 0.07f
                p.color = C.alpha(Color.WHITE, a * 0.9f); val gx = k.x * w - 9 * d; val gy = k.y * h - 2 * d
                canvas.drawRect(gx - 4 * d, gy - 0.6f * d, gx + 4 * d, gy + 0.6f * d, p); canvas.drawRect(gx - 0.6f * d, gy - 4 * d, gx + 0.6f * d, gy + 4 * d, p) } }
        // keys found, and the time
        val n = things.count { it.kind == 0 && it.found }
        for (k in 0 until 3) drawKey(canvas, p, 26 * d + k * 30 * d, 22 * d, d, 0.8f, if (k < n) col("#e8c05a") else C.alpha(Color.WHITE, 0.2f))
        txt.textSize = 13 * d; txt.color = Color.WHITE; txt.textAlign = Paint.Align.RIGHT
        canvas.drawText("%.1fs".format(elapsed), w - 12 * d, 26 * d, txt)
        if (done) { txt.textAlign = Paint.Align.CENTER; txt.textSize = 16 * d; txt.color = C.alpha(Color.WHITE, dawn)
            canvas.drawText("The little door is open. You found your way back.", w / 2, h * 0.5f, txt) }
        canvas.restore()
    }
}

internal fun MainActivity.keyHunt() {
    val hunt = KeyHunt(this)
    val line = caption(OtherHouse.LINES.random())
    val best = getSharedPreferences("looks", Context.MODE_PRIVATE)
    fun bestLine() = best.getFloat("keys_best", 0f).let { if (it > 0f) "Best time: %.1f seconds".format(it) else "No best time yet." }
    val bestTv = caption(bestLine())
    hunt.onFind = { n -> line.text = if (n < 3) OtherHouse.LINES.random() else "…oh. You're leaving already?" }
    hunt.onDecoy = { what -> line.text = "Just $what. Not a key."; achieve("thimble") }
    hunt.onDone = { secs ->
        achieve("keys_found"); if (secs < 20f) achieve("quick_hands")
        val b = best.getFloat("keys_best", 0f); if (b == 0f || secs < b) best.edit().putFloat("keys_best", secs).apply()
        bestTv.text = bestLine()
    }
    content.addView(hunt, lin(-1, dp(420)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(line, lpm(0, 8))
    content.addView(Btn(this, "Another room", Btn.QUIET).tap { hunt.newRound(); line.text = OtherHouse.LINES.random() }, lpm(0, 8))
    content.addView(bestTv, lpm(0, 8))
    content.addView(caption("Drag to move the flashlight. Keys glint now and then. Not everything that shines is a key."), lpm(0, 24))
}

// =================================================================== the Look

internal fun doorLook() = Look(
    logo = R.drawable.ic_doorcat, pin = R.drawable.ic_oldkey, saveAch = "door_save",
    heroDp = 250, hero = { a -> DoorHero(a).apply { onOpen = { a.achieve("other_side") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#6b4a3a"), col("#8a6a5a"), col("#c58cff")), col("#302d5a"), 12, "ROOMS") },
    backdrop = { NightWall(it) },
    head = Typeface.create("serif", Typeface.BOLD_ITALIC),
    strip = { a -> Dragonfly(a).apply { onTap = { a.achieve("door_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#8a6a5a"), col("#c58cff")), 1.4f, 14f, false, false, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#4a4478")), 1f, 14f, false, false, false)
            else -> null
        }
    },
    pill = Pill("Find the keys", R.drawable.ic_oldkey) { it.openLookPage() },
    page = Page("The other side", "Three keys are hidden in this room. Find them by flashlight to open the little door back.") { it.keyHunt() },
    hello = listOf("Morning. The little door is still there.", "A grey afternoon. Go explore the house.", "Dusk. Don't open the little door.", "Night. Something behind the wallpaper is humming."),
    say = mapOf("HOME_TITLE" to "Hold your card to the little door", "SAVED" to "Saved. Locked away safe.", "SAVED_SUB" to "Your notes are behind the little door.",
        "WRONG_PASSWORD" to "That key doesn't fit. Wrong password.", "WIPED" to "Card wiped. Nothing behind the door now.", "PINNED" to "Kept close",
        "EMPTY_TITLE" to "Nothing behind the door yet", "EMPTY_SUB" to "Tap + to write the first one.", "SEARCH_NONE" to "No “%s”. Did you check the other side?",
        "SEARCH_HINT" to "Search by flashlight", "ACHIEVEMENT" to "Found it · %s", "SETUP_TITLE" to "A new door: set up this card",
        "LOCKED_TITLE" to "This door is locked", "SAVE_PREPARING" to "Finding the key…", "SAVE_WRITING" to "Turning the key… keep it still",
        "BACKED_UP" to "Backed up. A spare key, hung on its hook.", "BURNED" to "Gone through the door. Save to clear it from the card.",
        "ROOM_TIGHT" to "The little room is filling up: %d%% full · about %d words left", "REPLAY_TOUR" to "Explore the house again (replay the tutorial)",
        "WIDGET_AWAKE" to "Watching the door", "WIDGET_SLEEPY" to "Dreaming", "WIDGET_HAPPY" to "Safe on this side", "WIDGET_BORED" to "The door's ajar…"),
    titles = mapOf("hello" to "New House", "first_save" to "Locked Away", "saves_10" to "Keeper of Keys", "saves_100" to "The Whole House",
        "night_owl" to "Midnight Visit", "early_bird" to "Morning Fog", "streak_7" to "Exploring", "pet_1" to "The Cat Who Talks Back",
        "pet_25" to "Your Guide", "named" to "Name on the Door", "backup" to "Spare Key", "wiped" to "Papered Over", "full" to "No More Rooms",
        "burned" to "Through the Door", "perfect" to "Better Than Real", "themes" to "Every Room", "who" to "Wrong Key",
        "adopt" to "The Cat Who Comes and Goes", "well_fed" to "Too-Perfect Supper")
)
