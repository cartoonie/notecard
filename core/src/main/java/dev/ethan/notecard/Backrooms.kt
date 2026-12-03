package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Backrooms: the internet's endless yellow office. Mono-yellow wallpaper, a damp carpet, the
 * hum of fluorescent lights that never turn off, and hallways that go on a bit too long. Tap the
 * hallway on the home screen enough times and you noclip into a maze you can walk through.
 *
 * Built from the general idea (yellow rooms, buzzing lights, carpet, levels, noclipping) in our
 * own words and drawings; nothing is taken from any particular story, game or video.
 */
object Liminal {
    val WALL = Color.parseColor("#d9c773")
    val WALL_DARK = Color.parseColor("#c4b15e")
    val CARPET = Color.parseColor("#8d7b3e")
    val CEILING = Color.parseColor("#ece6c8")
    val LIGHT = Color.parseColor("#fffbe8")

    fun mix(a: Int, b: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
        return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }

    /** A tile of mono-yellow wallpaper: paired stripes and a faint repeating motif. */
    fun wallpaper(d: Float): Bitmap {
        val w = (24 * d).toInt().coerceAtLeast(8); val h = (40 * d).toInt().coerceAtLeast(8)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(C.BG)
        p.color = C.alpha(Color.parseColor("#8a7630"), 0.10f)
        c.drawRect(0f, 0f, 2 * d, h.toFloat(), p)
        c.drawRect(5 * d, 0f, 6 * d, h.toFloat(), p)
        p.color = C.alpha(Color.WHITE, 0.10f)
        c.drawRect(2 * d, 0f, 4 * d, h.toFloat(), p)
        // the motif: a small diamond with dots, offset every other row
        p.color = C.alpha(Color.parseColor("#8a7630"), 0.12f)
        val path = Path()
        for ((cx, cy) in listOf(15f * d to 10f * d, 15f * d to 30f * d)) {
            path.reset()
            path.moveTo(cx, cy - 3.2f * d); path.lineTo(cx + 2.4f * d, cy); path.lineTo(cx, cy + 3.2f * d); path.lineTo(cx - 2.4f * d, cy); path.close()
            c.drawPath(path, p)
        }
        return b
    }
}

/** Behind the app: the wallpaper, a couple of damp stains, and lights that flicker now and then. */
class Wallpaper(ctx: Context) : Ticking(ctx, 50L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var paper: Shader? = null
    private var vignette: Shader? = null
    private val rnd = java.util.Random()
    private var flick = -1f
    private var flickLen = 0f
    private var stains = FloatArray(0)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        val d = resources.displayMetrics.density
        paper = BitmapShader(Liminal.wallpaper(d), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        vignette = RadialGradient(w / 2f, h * 0.4f, maxOf(w, h) * 0.75f, Color.TRANSPARENT, C.alpha(Color.parseColor("#4a3f10"), 0.28f), Shader.TileMode.CLAMP)
        val r = java.util.Random(2019)
        stains = FloatArray(12) { i -> when (i % 3) { 0 -> r.nextFloat() * w; 1 -> r.nextFloat() * h; else -> (30 + r.nextFloat() * 50) * d } }
    }

    override fun tick(s: Float) {
        if (calm) return
        if (flick >= 0f) {
            flick += s
            if (flick > flickLen) flick = -1f
            invalidate()
        } else if (rnd.nextFloat() < 0.006f) {
            flick = 0f
            flickLen = 0.15f + rnd.nextFloat() * 0.5f
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.shader = paper
        canvas.drawRect(0f, 0f, w, h, p)
        // damp stains: soft, uneven, a little browner
        for (i in 0 until stains.size / 3) {
            val x = stains[i * 3]; val y = stains[i * 3 + 1]; val r = stains[i * 3 + 2]
            p.shader = RadialGradient(x, y, r, C.alpha(Color.parseColor("#7a6420"), 0.12f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, p)
        }
        p.shader = vignette
        canvas.drawRect(0f, 0f, w, h, p)
        p.shader = null
        if (flick >= 0f) {
            // the lights stutter: a quick few dips
            val k = ((flick * 30).toInt() % 3)
            p.color = C.alpha(Color.parseColor("#1a1505"), if (k == 0) 0.32f else 0.12f)
            canvas.drawRect(0f, 0f, w, h, p)
        }
    }
}

/** A fluorescent light fixture under the title. It hums (visually) and flickers; tap it and it stutters. */
class Fluorescent(ctx: Context) : Ticking(ctx, 50L) {
    var onFlicker: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val rnd = java.util.Random()
    private var off = -1f
    private var dim = 1f

    init {
        isClickable = true
        contentDescription = Personality.Say.TUBE_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        off = 0f
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onFlicker?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun tick(s: Float) {
        if (off >= 0f) { off += s; if (off > 1.1f) off = -1f }
        dim = if (off >= 0f) (if (((off * 14).toInt() % 3 == 0) || off > 0.6f && off < 0.9f) 0.1f else 0.9f)
        else if (rnd.nextFloat() < 0.02f) 0.55f else 1f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        // glow
        if (dim > 0.3f) {
            p.shader = LinearGradient(0f, h * 0.5f, 0f, h, C.alpha(Liminal.LIGHT, 0.55f * dim), C.alpha(Liminal.LIGHT, 0f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, h * 0.45f, w, h, p)
            p.shader = null
        }
        // housing
        box.set(0f, h * 0.18f, w, h * 0.58f)
        p.color = Color.parseColor("#bdb7a2")
        canvas.drawRoundRect(box, 2 * d, 2 * d, p)
        p.color = Color.parseColor("#8f8a78")
        canvas.drawRect(0f, h * 0.18f, w, h * 0.18f + d, p)
        // two tubes
        for (k in 0..1) {
            val y = h * (0.30f + k * 0.16f)
            p.color = Liminal.mix(Color.parseColor("#9d988a"), Liminal.LIGHT, dim)
            box.set(6 * d, y - 2.2f * d, w - 6 * d, y + 2.2f * d)
            canvas.drawRoundRect(box, 2.2f * d, 2.2f * d, p)
            p.color = Color.parseColor("#7d786a")
            canvas.drawRect(3 * d, y - 3 * d, 7 * d, y + 3 * d, p)
            canvas.drawRect(w - 7 * d, y - 3 * d, w - 3 * d, y + 3 * d, p)
        }
        // the hum: faint ticks along the tube
        if (dim > 0.9f) {
            p.color = C.alpha(Color.WHITE, 0.6f)
            var x = 12 * d + (t * 40 * d) % (18 * d)
            while (x < w - 12 * d) { canvas.drawRect(x, h * 0.29f, x + 3 * d, h * 0.31f, p); x += 18 * d }
        }
    }
}

/**
 * The home-screen hallway: a corridor in one-point perspective, slowly walked down forever. Yellow
 * walls, a tiled ceiling with light panels, carpet, doorways now and then, darkness at the end.
 * Tap it five times quickly to noclip.
 */
class Hallway(ctx: Context) : Ticking(ctx) {
    var onNoclip: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val q = Path()
    private var phase = 0f
    private var steps = 0
    private var glitch = -1f
    private val taps = LongArray(5)
    private val rnd = java.util.Random()
    private var flick = 1f

    init {
        isClickable = true
        contentDescription = Personality.Say.HALLWAY_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        val now = System.currentTimeMillis()
        for (i in 0 until 4) taps[i] = taps[i + 1]
        taps[4] = now
        glitch = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (now - taps[0] < 2500L) {
            taps.fill(0L)
            performHapticFeedback(HapticFeedbackConstants.REJECT)
            onNoclip?.invoke()
        }
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun tick(s: Float) {
        phase += s * 0.22f
        while (phase >= 1f) { phase -= 1f; steps++ }
        if (glitch >= 0f) { glitch += s; if (glitch > 0.3f) glitch = -1f }
        flick = if (rnd.nextFloat() < 0.015f) 0.7f else 1f
        invalidate()
    }

    private fun hash(i: Int): Int { var x = i * 374761393 + 668265263; x = (x xor (x ushr 13)) * 1274126177; return x xor (x ushr 16) }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val d = resources.displayMetrics.density
        val vx = w / 2f; val vy = h * 0.5f
        val f = w * 0.42f
        fun sx(x: Float, z: Float) = vx + x * f / z
        fun sy(y: Float, z: Float) = vy + y * f / z
        val dark = Color.parseColor("#2e2810")
        fun fog(c: Int, z: Float) = Liminal.mix(c, dark, (z - 1f) / 11f)
        canvas.save()
        if (glitch >= 0f) canvas.translate((rnd.nextFloat() - 0.5f) * 10 * d, 0f)
        p.color = dark
        canvas.drawRect(0f, 0f, w, h, p)
        fun quad(c: Int, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, x4: Float, y4: Float) {
            q.reset(); q.moveTo(x1, y1); q.lineTo(x2, y2); q.lineTo(x3, y3); q.lineTo(x4, y4); q.close()
            p.color = c
            canvas.drawPath(q, p)
        }
        val wx = 1.1f; val top = -0.75f; val bot = 0.75f
        val n = 13
        for (k in n - 1 downTo 0) {
            val zn = maxOf(0.35f, 0.9f + k - phase)
            val zf = 0.9f + k + 1 - phase
            if (zf <= 0.35f) continue
            val g = k + steps
            // floor, ceiling, walls
            quad(fog(Liminal.CARPET, zn), sx(-wx, zn), sy(bot, zn), sx(wx, zn), sy(bot, zn), sx(wx, zf), sy(bot, zf), sx(-wx, zf), sy(bot, zf))
            quad(fog(Liminal.mix(Liminal.CEILING, Color.BLACK, 1f - flick), zn), sx(-wx, zn), sy(top, zn), sx(wx, zn), sy(top, zn), sx(wx, zf), sy(top, zf), sx(-wx, zf), sy(top, zf))
            quad(fog(Liminal.WALL_DARK, zn), sx(-wx, zn), sy(top, zn), sx(-wx, zf), sy(top, zf), sx(-wx, zf), sy(bot, zf), sx(-wx, zn), sy(bot, zn))
            quad(fog(Liminal.WALL, zn), sx(wx, zn), sy(top, zn), sx(wx, zf), sy(top, zf), sx(wx, zf), sy(bot, zf), sx(wx, zn), sy(bot, zn))
            // a light panel in every other ceiling tile
            if (g % 2 == 0) {
                val a = zn + 0.3f; val b = zn + 0.7f
                if (a > 0.36f) quad(fog(Liminal.mix(Liminal.LIGHT, Color.GRAY, 1f - flick), a), sx(-0.35f, a), sy(top, a), sx(0.35f, a), sy(top, a), sx(0.35f, b), sy(top, b), sx(-0.35f, b), sy(top, b))
            }
            // doorways, now and then
            val hv = hash(g)
            for (side in 0..1) {
                if ((hv shr (side * 3)) and 7 != 0) continue
                val x = if (side == 0) -wx else wx
                val a = zn + 0.25f; val b = zn + 0.75f
                if (a <= 0.36f) continue
                quad(fog(Color.parseColor("#3a3216"), a), sx(x, a), sy(-0.35f, a), sx(x, b), sy(-0.35f, b), sx(x, b), sy(bot, b), sx(x, a), sy(bot, a))
            }
            // tile seams and the baseboard
            p.color = C.alpha(fog(Color.parseColor("#6d6340"), zn), 0.5f)
            p.strokeWidth = maxOf(1f, 1.2f * d / zn)
            canvas.drawLine(sx(-wx, zn), sy(top, zn), sx(wx, zn), sy(top, zn), p)
            p.color = fog(Color.parseColor("#6a5a26"), zn)
            canvas.drawLine(sx(-wx, zn), sy(bot - 0.05f, zn), sx(-wx, zf), sy(bot - 0.05f, zf), p)
            canvas.drawLine(sx(wx, zn), sy(bot - 0.05f, zn), sx(wx, zf), sy(bot - 0.05f, zf), p)
        }
        canvas.restore()
        if (glitch >= 0f) {
            for (k in 0 until 6) {
                val y = rnd.nextFloat() * h
                p.color = C.alpha(if (k % 2 == 0) Color.WHITE else Color.parseColor("#3fe0d0"), 0.25f)
                canvas.drawRect(0f, y, w, y + (2 + rnd.nextFloat() * 6) * d, p)
            }
        }
    }
}

/** The storage meter as a fluorescent tube: lit along the part of the card in use, with the odd flicker. */
class TubeMeter(ctx: Context, private val frac: Float, private val warn: Int?) : Ticking(ctx, 80L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val rnd = java.util.Random()
    private var dim = 1f

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun tick(s: Float) {
        val was = dim
        dim = if (rnd.nextFloat() < 0.03f) 0.6f else 1f
        if (dim != was) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        box.set(0f, 0f, w, h)
        p.color = Color.parseColor("#bdb7a2")
        canvas.drawRoundRect(box, 3 * d, 3 * d, p)
        box.set(4 * d, h * 0.28f, w - 4 * d, h * 0.72f)
        p.color = Color.parseColor("#8f8a78")
        canvas.drawRoundRect(box, h, h, p)
        val fw = (w - 8 * d) * frac.coerceIn(0f, 1f)
        if (fw > 0f) {
            val c = warn ?: Liminal.LIGHT
            box.set(4 * d, h * 0.28f, 4 * d + fw, h * 0.72f)
            p.color = C.alpha(c, dim)
            canvas.drawRoundRect(box, h, h, p)
            p.color = C.alpha(Color.WHITE, 0.5f * dim)
            canvas.drawRect(4 * d, h * 0.36f, 4 * d + fw, h * 0.44f, p)
        }
    }
}

// =================================================================== noclip: the maze

/** The noclip maze's state. It lives in memory; the deepest level reached is kept in the achievements. */
object Noclip {
    var level = 0
    private fun prefs(c: Context) = c.getSharedPreferences("noclip", Context.MODE_PRIVATE)
    fun found(c: Context) = prefs(c).getBoolean("found", false)
    fun setFound(c: Context) = prefs(c).edit().putBoolean("found", true).apply()

    /** Each level has its own colours: wall, wall in shadow, ceiling, carpet, light. */
    fun palette(level: Int): IntArray = when (level % 4) {
        0 -> intArrayOf(Liminal.WALL, Liminal.WALL_DARK, Liminal.CEILING, Liminal.CARPET, Liminal.LIGHT)
        1 -> intArrayOf(Color.parseColor("#a7a59c"), Color.parseColor("#8f8d84"), Color.parseColor("#c9c7bd"), Color.parseColor("#55534c"), Color.parseColor("#f3f6ff"))
        2 -> intArrayOf(Color.parseColor("#7d6a55"), Color.parseColor("#6a5946"), Color.parseColor("#4a4036"), Color.parseColor("#3a3029"), Color.parseColor("#ffb36b"))
        else -> intArrayOf(Color.parseColor("#c9b7d9"), Color.parseColor("#b3a1c4"), Color.parseColor("#e9e1f1"), Color.parseColor("#6d5e7d"), Color.parseColor("#ffffff"))
    }
}

/**
 * A first-person walk through the rooms, drawn column by column (a raycaster, like games of the
 * early 90s). Drag up to walk, down to back up, sideways to turn. Find the exit door to go a level
 * deeper. A small map in the corner fills in as you explore.
 */
class Maze(ctx: Context) : Ticking(ctx) {
    var onExit: ((Int) -> Unit)? = null
    var onWalk: (() -> Unit)? = null
    private val n = 25
    private var map = IntArray(n * n)
    private var seen = BooleanArray(n * n)
    private var px = 1.5f
    private var py = 1.5f
    private var ang = 0f
    private var fwd = 0f
    private var turn = 0f
    private var walked = 0f
    private var banner = 2.5f
    private var touchX = -1f
    private var touchY = -1f
    private var downX = 0f
    private var downY = 0f
    private var depth = FloatArray(0)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.LEFT }
    private val rnd = java.util.Random()
    private var flick = 1f
    private var lights = FloatArray(0)

    init {
        isClickable = true
        contentDescription = Personality.Say.MAZE_DESC
        accessibilityDelegate = ButtonRole
        build()
    }

    private fun cell(x: Int, y: Int) = if (x < 0 || y < 0 || x >= n || y >= n) 1 else map[y * n + x]

    /** Lays out a level: wall runs with gaps, pillars, and an exit door as far from the start as it gets. */
    private fun build() {
        val r = java.util.Random(Noclip.level * 7919L + System.nanoTime() % 100000)
        map = IntArray(n * n)
        seen = BooleanArray(n * n)
        for (i in 0 until n) { map[i] = 1; map[(n - 1) * n + i] = 1; map[i * n] = 1; map[i * n + n - 1] = 1 }
        // long wall runs, broken by doorways
        repeat(14) {
            val horiz = r.nextBoolean()
            val fixed = 2 + r.nextInt(n - 4)
            val from = 1 + r.nextInt(n - 6)
            val len = 3 + r.nextInt(9)
            for (k in from until minOf(n - 1, from + len)) {
                if (r.nextInt(5) == 0) continue
                if (horiz) map[fixed * n + k] = 1 else map[k * n + fixed] = 1
            }
        }
        // pillars
        repeat(18) { map[(2 + r.nextInt(n - 4)) * n + 2 + r.nextInt(n - 4)] = 1 }
        map[1 * n + 1] = 0; map[1 * n + 2] = 0; map[2 * n + 1] = 0
        // walk outward from the start; the farthest reachable room gets the exit
        val dist = IntArray(n * n) { -1 }
        val queue = ArrayDeque<Int>()
        dist[n + 1] = 0; queue.add(n + 1)
        var far = n + 1
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            if (dist[c] > dist[far]) far = c
            for (o in intArrayOf(1, -1, n, -n)) {
                val nb = c + o
                if (nb in 0 until n * n && map[nb] == 0 && dist[nb] < 0) { dist[nb] = dist[c] + 1; queue.add(nb) }
            }
        }
        // a wall next to that room becomes the exit door (open the way if it's boxed in)
        val door = intArrayOf(far + 1, far - 1, far + n, far - n).firstOrNull { it in 0 until n * n && map[it] == 1 }
        if (door != null) map[door] = 2 else { map[far] = 2 }
        px = 1.5f; py = 1.5f; ang = 0.4f
        lights = FloatArray(0)
        val ls = ArrayList<Float>()
        for (y in 1 until n - 1 step 2) for (x in 1 until n - 1 step 2) if (map[y * n + x] == 0) { ls.add(x + 0.5f); ls.add(y + 0.5f) }
        lights = ls.toFloatArray()
        banner = 2.5f
    }

    // --- controls: drag anywhere like a joystick, or the buttons under the view
    fun step(dir: Float) { move(dir * 0.6f) }
    fun rotate(rad: Float) { ang += rad; invalidate() }

    override fun performClick(): Boolean { super.performClick(); step(1f); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; touchX = e.x; touchY = e.y; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                touchX = e.x; touchY = e.y
                fwd = ((downY - e.y) / (70 * d)).coerceIn(-1f, 1f)
                turn = ((e.x - downX) / (70 * d)).coerceIn(-1f, 1f)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (e.actionMasked == MotionEvent.ACTION_UP && Math.abs(e.x - downX) < 8 * d && Math.abs(e.y - downY) < 8 * d) performClick()
                fwd = 0f; turn = 0f; touchX = -1f
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun move(dist: Float) {
        val nx = px + Math.cos(ang.toDouble()).toFloat() * dist
        val ny = py + Math.sin(ang.toDouble()).toFloat() * dist
        val rr = 0.22f * Math.signum(dist)
        if (cell((nx + rr * Math.cos(ang.toDouble()).toFloat()).toInt(), py.toInt()) == 0) px = nx
        if (cell(px.toInt(), (ny + rr * Math.sin(ang.toDouble()).toFloat()).toInt()) == 0) py = ny
        val before = walked.toInt()
        walked += Math.abs(dist)
        if (walked.toInt() > before) onWalk?.invoke()
        // reached the exit?
        for (o in intArrayOf(0, 1, -1, n, -n)) {
            val c = py.toInt() * n + px.toInt() + o
            if (c in 0 until n * n && map[c] == 2) {
                val cx = c % n + 0.5f; val cy = c / n + 0.5f
                if ((cx - px) * (cx - px) + (cy - py) * (cy - py) < 1.25f) {
                    Noclip.level++
                    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    build()
                    onExit?.invoke(Noclip.level)
                    break
                }
            }
        }
        invalidate()
    }

    override fun tick(s: Float) {
        if (turn != 0f) ang += turn * 2.2f * s
        if (fwd != 0f) move(fwd * 2.4f * s)
        if (banner > 0f) banner -= s
        flick = if (rnd.nextFloat() < 0.01f) 0.55f else 1f
        // mark what's near as seen, for the map
        val cx = px.toInt(); val cy = py.toInt()
        for (y in cy - 2..cy + 2) for (x in cx - 2..cx + 2) if (x in 0 until n && y in 0 until n) seen[y * n + x] = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width; val h = height
        if (w == 0) return
        val d = resources.displayMetrics.density
        val pal = Noclip.palette(Noclip.level)
        val haze = Liminal.mix(pal[0], Color.parseColor("#3a3320"), 0.55f)
        val hor = h / 2f
        // ceiling and carpet
        p.shader = LinearGradient(0f, 0f, 0f, hor, Liminal.mix(pal[2], Color.BLACK, 1f - flick), haze, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), hor, p)
        p.shader = LinearGradient(0f, hor, 0f, h.toFloat(), haze, pal[3], Shader.TileMode.CLAMP)
        canvas.drawRect(0f, hor, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // walls, one column at a time
        val colW = maxOf(2, (3 * d).toInt())
        val cols = (w + colW - 1) / colW
        if (depth.size != cols) depth = FloatArray(cols)
        val dirX = Math.cos(ang.toDouble()).toFloat(); val dirY = Math.sin(ang.toDouble()).toFloat()
        val plX = -dirY * 0.66f; val plY = dirX * 0.66f
        for (c in 0 until cols) {
            val camX = 2f * c / cols - 1f
            val rx = dirX + plX * camX; val ry = dirY + plY * camX
            var mx = px.toInt(); var my = py.toInt()
            val ddx = if (rx == 0f) 1e30f else Math.abs(1f / rx)
            val ddy = if (ry == 0f) 1e30f else Math.abs(1f / ry)
            val stepX = if (rx < 0) -1 else 1; val stepY = if (ry < 0) -1 else 1
            var sdx = if (rx < 0) (px - mx) * ddx else (mx + 1f - px) * ddx
            var sdy = if (ry < 0) (py - my) * ddy else (my + 1f - py) * ddy
            var side = 0
            var hit = 0
            var guard = 0
            while (hit == 0 && guard++ < 64) {
                if (sdx < sdy) { sdx += ddx; mx += stepX; side = 0 } else { sdy += ddy; my += stepY; side = 1 }
                hit = cell(mx, my)
            }
            val perp = maxOf(0.05f, if (side == 0) sdx - ddx else sdy - ddy)
            depth[c] = perp
            val lineH = h / perp
            val top = hor - lineH / 2f; val bot = hor + lineH / 2f
            var wallX = if (side == 0) py + perp * ry else px + perp * rx
            wallX -= Math.floor(wallX.toDouble()).toFloat()
            val fogF = ((perp - 1f) / 9f).coerceIn(0f, 1f)
            val base = when {
                hit == 2 -> Color.parseColor("#6b4a26")
                side == 1 -> pal[1]
                else -> pal[0]
            }
            var col = Liminal.mix(Liminal.mix(base, Color.BLACK, 1f - flick), haze, fogF)
            if (hit != 2 && (wallX % 0.25f) < 0.03f) col = Liminal.mix(col, Color.BLACK, 0.12f)
            p.color = col
            val x0 = (c * colW).toFloat()
            canvas.drawRect(x0, top, x0 + colW, bot, p)
            // baseboard
            p.color = Liminal.mix(Liminal.mix(pal[3], Color.BLACK, 0.2f), haze, fogF)
            canvas.drawRect(x0, bot - lineH * 0.05f, x0 + colW, bot, p)
            if (hit == 2) {
                // the door's frame and a green exit sign above it
                if (wallX < 0.12f || wallX > 0.88f) { p.color = Liminal.mix(Color.parseColor("#c9b893"), haze, fogF); canvas.drawRect(x0, top, x0 + colW, bot, p) }
                if (wallX in 0.3f..0.7f) { p.color = Liminal.mix(Color.parseColor("#2fdc6a"), haze, fogF * 0.5f); canvas.drawRect(x0, top + lineH * 0.04f, x0 + colW, top + lineH * 0.12f, p) }
            }
        }
        // ceiling lights, drawn where no wall is in front of them
        for (i in 0 until lights.size / 2) {
            val lx = lights[i * 2] - px; val ly = lights[i * 2 + 1] - py
            val inv = 1f / (plX * dirY - dirX * plY)
            val tx = inv * (dirY * lx - dirX * ly)
            val ty = inv * (-plY * lx + plX * ly)
            if (ty < 0.3f || ty > 12f) continue
            val sx = (w / 2f) * (1f + tx / ty)
            val c = (sx / colW).toInt()
            if (c !in depth.indices || depth[c] < ty) continue
            val lw = w * 0.22f / ty; val lh = h * 0.05f / ty
            val ly0 = hor - h * 0.5f / ty
            p.color = Liminal.mix(Liminal.mix(pal[4], Color.GRAY, 1f - flick), haze, ((ty - 1f) / 10f).coerceIn(0f, 0.8f))
            canvas.drawRect(sx - lw / 2f, ly0, sx + lw / 2f, ly0 + lh, p)
        }
        // the map
        val cs = 3 * d
        val ox = w - n * cs - 8 * d; val oy = 8 * d
        p.color = C.alpha(Color.BLACK, 0.35f)
        canvas.drawRect(ox - 3 * d, oy - 3 * d, ox + n * cs + 3 * d, oy + n * cs + 3 * d, p)
        for (y in 0 until n) for (x in 0 until n) {
            if (!seen[y * n + x]) continue
            val v = map[y * n + x]
            p.color = when (v) { 1 -> C.alpha(pal[0], 0.9f); 2 -> Color.parseColor("#2fdc6a"); else -> C.alpha(Color.WHITE, 0.18f) }
            canvas.drawRect(ox + x * cs, oy + y * cs, ox + (x + 1) * cs, oy + (y + 1) * cs, p)
        }
        p.color = Color.parseColor("#ff5a3c")
        canvas.drawCircle(ox + px * cs, oy + py * cs, 1.8f * d, p)
        // level banner
        txt.color = C.alpha(Color.WHITE, 0.9f)
        txt.textSize = 13 * d
        canvas.drawText("LEVEL ${Noclip.level}", 10 * d, 20 * d, txt)
        if (banner > 0f) {
            txt.textAlign = Paint.Align.CENTER
            txt.textSize = 30 * d
            txt.color = C.alpha(Color.WHITE, minOf(1f, banner))
            canvas.drawText("LEVEL ${Noclip.level}", w / 2f, hor - 30 * d, txt)
            txt.textAlign = Paint.Align.LEFT
        }
        // the joystick ring while dragging
        if (touchX >= 0f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2 * d
            p.color = C.alpha(Color.WHITE, 0.5f)
            canvas.drawCircle(downX, downY, 34 * d, p)
            p.style = Paint.Style.FILL
            p.color = C.alpha(Color.WHITE, 0.6f)
            canvas.drawCircle(downX + turn * 34 * d, downY - fwd * 34 * d, 10 * d, p)
        }
    }
}

internal fun MainActivity.openNoclip() {
    val first = !Noclip.found(this)
    Noclip.setFound(this)
    screen = MainActivity.Screen.NOCLIP
    render()
    achieve("noclip")
    if (first) snack(Personality.Say.NOCLIP_FOUND)
}

internal fun MainActivity.leaveNoclip() {
    screen = MainActivity.Screen.TAB
    render()
}

internal fun MainActivity.noclipScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveNoclip() })
    head.addView(screenTitle(Personality.Say.NOCLIP.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.NOCLIP_SUB, 15f, C.SUBTEXT), lpm(0, 14))
    val maze = Maze(this)
    maze.onExit = { lvl ->
        achieve("exit")
        if (lvl >= 3) achieve("deeper")
        snack(Personality.Say.NOCLIP_EXIT.format(lvl))
    }
    maze.onWalk = { if (Achievements.bump(this, "rooms") >= 500) achieve("wanderer") }
    val frame = FrameLayout(this)
    frame.background = shape(Color.BLACK, T.R_CARD)
    frame.clipToOutline = true
    frame.addView(maze, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 12).apply { height = dp(400) })
    // buttons for anyone who'd rather not drag (and for TalkBack)
    val r = row()
    r.addView(Btn(this, "◀", Btn.QUIET).tap { maze.rotate(-0.5f) }.apply { contentDescription = "Turn left" }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    r.addView(Btn(this, "▲", Btn.QUIET).tap { maze.step(1f) }.apply { contentDescription = "Walk forward" }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    r.addView(Btn(this, "▼", Btn.QUIET).tap { maze.step(-1f) }.apply { contentDescription = "Step back" }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    r.addView(Btn(this, "▶", Btn.QUIET).tap { maze.rotate(0.5f) }.apply { contentDescription = "Turn right" }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 16))
    content.addView(caption(Personality.Say.NOCLIP_HINT), lpm(0, 12))
}

/** The fluorescent light under every screen title in Backrooms. */
internal fun MainActivity.tubeUnderTitle(): View = Fluorescent(this).apply {
    onFlicker = { achieve("flicker") }
}
