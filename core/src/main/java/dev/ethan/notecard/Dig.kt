package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Deep Dig: space dwarves mining a hostile planet. Dark caves, glowing crystals, flares you throw
 * to see, an ore bin for the storage meter, and a mining run where you dig, squash bugs and call
 * the drop pod. Original drawings and wording; no game's names, logos or assets.
 */
object Mine {
    val ORANGE = Color.parseColor("#ffb000")
    val CRYSTALS = intArrayOf(Color.parseColor("#64e3ff"), Color.parseColor("#c46bff"), Color.parseColor("#ffd23f"), Color.parseColor("#5dff9b"))

    /** Dark rock: overlapping stones in near-blacks, drawn once. */
    fun rock(w: Int, h: Int, seed: Long): Bitmap {
        val b = Bitmap.createBitmap(maxOf(1, w), maxOf(1, h), Bitmap.Config.RGB_565)
        val c = Canvas(b)
        c.drawColor(C.BG)
        val r = java.util.Random(seed)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        repeat(w * h / 1400 + 20) {
            val x = r.nextFloat() * w; val y = r.nextFloat() * h; val s = 10f + r.nextFloat() * 40f
            path.reset()
            val n = 5 + r.nextInt(3)
            for (k in 0 until n) {
                val a = k * 6.283f / n + r.nextFloat() * 0.4f
                val rr = s * (0.6f + r.nextFloat() * 0.4f)
                val px = x + Math.cos(a.toDouble()).toFloat() * rr; val py = y + Math.sin(a.toDouble()).toFloat() * rr * 0.8f
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            val g = 22 + r.nextInt(26)
            p.color = Color.rgb(g + 6, g + 2, g)
            c.drawPath(path, p)
        }
        return b
    }

    /** A crystal cluster: a few pointed shards. */
    fun crystal(canvas: Canvas, x: Float, y: Float, s: Float, color: Int, glow: Float, p: Paint, path: Path) {
        p.shader = RadialGradient(x, y - s * 0.4f, s * 1.6f, C.alpha(color, 0.35f * glow), C.alpha(color, 0f), Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y - s * 0.4f, s * 1.6f, p)
        p.shader = null
        for ((dx, hgt, wid) in listOf(Triple(0f, 1f, 0.28f), Triple(-0.3f, 0.65f, 0.22f), Triple(0.32f, 0.72f, 0.22f))) {
            path.reset()
            path.moveTo(x + dx * s - wid * s, y); path.lineTo(x + dx * s, y - hgt * s); path.lineTo(x + dx * s + wid * s, y); path.close()
            p.color = color
            canvas.drawPath(path, p)
            path.reset()
            path.moveTo(x + dx * s, y - hgt * s); path.lineTo(x + dx * s + wid * s, y); path.lineTo(x + dx * s, y); path.close()
            p.color = C.alpha(Color.WHITE, 0.3f)
            canvas.drawPath(path, p)
        }
    }

    /** The mining run: a wall in memory. 0 dug, 1-3 rock (taps left), plus what's inside. */
    var cells = IntArray(0)
    var loot = IntArray(0)   // 0 nothing, 1 ore, 2 gem
    var ore = 0
    var depth = 1
    const val COLS = 7
    const val ROWS = 9

    fun newWall() {
        val r = java.util.Random()
        cells = IntArray(COLS * ROWS) { 1 + r.nextInt(if (depth > 3) 3 else 2) }
        loot = IntArray(COLS * ROWS) { val k = r.nextInt(100); if (k < 3) 2 else if (k < 26) 1 else 0 }
    }
}

/** Behind the app: the cave wall, crystals glowing on and off, and dust drifting in a headlamp's light. */
class CaveWall(ctx: Context) : Ticking(ctx, 60L) {
    var calm = false
        set(v) { field = v; invalidate() }
    private var rock: Bitmap? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var gems = FloatArray(0)
    private var dust = FloatArray(0)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        rock = Mine.rock(w / 2, h / 2, 2018)
        val r = java.util.Random(91)
        val d = resources.displayMetrics.density
        gems = FloatArray(4 * 7) { i -> when (i % 4) { 0 -> r.nextFloat() * w; 1 -> h * (0.1f + r.nextFloat() * 0.85f); 2 -> (8 + r.nextFloat() * 10) * d; else -> r.nextInt(4).toFloat() } }
        dust = FloatArray(40) { i -> if (i % 2 == 0) r.nextFloat() * w else r.nextFloat() * h }
    }

    override fun tick(s: Float) { if (!calm) invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        rock?.let { canvas.drawBitmap(it, null, android.graphics.RectF(0f, 0f, w, h), null) }
        for (i in 0 until gems.size / 4) {
            val glow = 0.6f + 0.4f * Math.sin(t * 1.3 + i * 1.7).toFloat()
            Mine.crystal(canvas, gems[i * 4], gems[i * 4 + 1], gems[i * 4 + 2], Mine.CRYSTALS[gems[i * 4 + 3].toInt()], glow, p, path)
        }
        val d = resources.displayMetrics.density
        p.color = C.alpha(Color.parseColor("#ffe7b0"), 0.25f)
        for (i in 0 until dust.size / 2) {
            val x = (dust[i * 2] + t * (4 + i % 5) * d) % w
            val y = (dust[i * 2 + 1] + Math.sin(t * 0.6 + i).toFloat() * 10 * d + h) % h
            canvas.drawCircle(x, y, (0.8f + (i % 3) * 0.4f) * d, p)
        }
    }
}

/** The home-screen cave: pitch dark but for the crystals. Tap to throw a flare and light it up. */
class FlareCave(ctx: Context) : Ticking(ctx) {
    var onFlare: (() -> Unit)? = null
    private var rock: Bitmap? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cut = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
    private val path = Path()
    private val flares = ArrayList<FloatArray>()   // x, y, age, fromX
    private var gems = FloatArray(0)

    init {
        isClickable = true
        contentDescription = Personality.Say.FLARE_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w == 0 || h == 0) return
        rock = Mine.rock(w, h, 77)
        val r = java.util.Random(5)
        val d = resources.displayMetrics.density
        gems = FloatArray(4 * 5) { i -> when (i % 4) { 0 -> r.nextFloat() * w; 1 -> h * (0.25f + r.nextFloat() * 0.7f); 2 -> (7 + r.nextFloat() * 8) * d; else -> r.nextInt(4).toFloat() } }
    }

    private fun throwAt(x: Float, y: Float) {
        if (flares.size >= 4) flares.removeAt(0)
        flares.add(floatArrayOf(x, y, 0f, width / 2f))
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onFlare?.invoke()
    }

    override fun performClick(): Boolean { super.performClick(); throwAt(width * 0.5f, height * 0.7f); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) throwAt(e.x, e.y)
        return true
    }

    override fun tick(s: Float) {
        val it = flares.iterator()
        while (it.hasNext()) { val f = it.next(); f[2] += s; if (f[2] > 8f) it.remove() }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f) return
        val d = resources.displayMetrics.density
        rock?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        // darkness, with holes burnt by the flares
        val layer = canvas.saveLayer(0f, 0f, w, h, null)
        p.color = C.alpha(Color.BLACK, 0.9f)
        canvas.drawRect(0f, 0f, w, h, p)
        for (f in flares) {
            val fly = (f[2] / 0.5f).coerceAtMost(1f)
            val x = f[3] + (f[0] - f[3]) * fly
            val y = h + (f[1] - h) * fly - Math.sin(fly * Math.PI).toFloat() * 40 * d
            val life = if (f[2] < 6f) 1f else (8f - f[2]) / 2f
            val rr = (70 + 8 * Math.sin(t * 20.0 + f[0]).toFloat()) * d * life
            if (rr > 1f) {
                cut.shader = RadialGradient(x, y, rr, Color.BLACK, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                canvas.drawCircle(x, y, rr, cut)
            }
        }
        canvas.restoreToCount(layer)
        // warm light and the flares themselves
        for (f in flares) {
            val fly = (f[2] / 0.5f).coerceAtMost(1f)
            val x = f[3] + (f[0] - f[3]) * fly
            val y = h + (f[1] - h) * fly - Math.sin(fly * Math.PI).toFloat() * 40 * d
            val life = if (f[2] < 6f) 1f else (8f - f[2]) / 2f
            p.shader = RadialGradient(x, y, 60 * d, C.alpha(Mine.ORANGE, 0.25f * life), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, 60 * d, p)
            p.shader = null
            p.color = C.alpha(Color.parseColor("#fff2c0"), life)
            canvas.drawCircle(x, y, 3 * d, p)
        }
        for (i in 0 until gems.size / 4) {
            val glow = 0.5f + 0.5f * Math.sin(t * 1.6 + i).toFloat()
            Mine.crystal(canvas, gems[i * 4], gems[i * 4 + 1], gems[i * 4 + 2], Mine.CRYSTALS[gems[i * 4 + 3].toInt()], glow, p, path)
        }
    }
}

/** The storage meter as an ore bin: chunky nuggets filling a dark tray. */
class OreBin(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        p.color = Color.parseColor("#0b0908")
        canvas.drawRoundRect(0f, 0f, w, h, 3 * d, 3 * d, p)
        p.color = Color.parseColor("#4a3d2c")
        canvas.drawRoundRect(0f, h - 2 * d, w, h, d, d, p)
        val fw = w * frac.coerceIn(0f, 1f)
        val r = java.util.Random(3)
        var x = 3 * d
        while (x < fw - 2 * d) {
            val s = (3 + r.nextFloat() * 2.5f) * d
            p.color = if (frac >= 0.8f && r.nextInt(3) == 0) C.RED else if (r.nextInt(5) == 0) Mine.CRYSTALS[0] else Mine.ORANGE
            canvas.drawRect(x, h / 2f - s / 2f + (r.nextFloat() - 0.5f) * 2 * d, x + s, h / 2f + s / 2f, p)
            x += s + 1.2f * d
        }
    }
}

/** The mining run: tap rock to dig, find ore and the odd gem, squash bugs, call the drop pod. */
class MineWall(ctx: Context) : Ticking(ctx) {
    var onDig: ((Int) -> Unit)? = null   // what was inside: 0, 1 ore, 2 gem
    var onSquash: (() -> Unit)? = null
    var onBite: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val bugs = ArrayList<FloatArray>()   // cell, age
    private var hit = -1
    private var hitT = 0f
    private val rnd = java.util.Random()
    private var nextBug = 6f

    init {
        isClickable = true
        contentDescription = Personality.Say.MINE_DESC
        accessibilityDelegate = ButtonRole
        if (Mine.cells.isEmpty()) Mine.newWall()
    }

    private val cw get() = width / Mine.COLS.toFloat()
    private val ch get() = height / Mine.ROWS.toFloat()

    override fun performClick(): Boolean {
        super.performClick()
        // TalkBack: dig the first rock left
        val i = Mine.cells.indexOfFirst { it > 0 }
        if (i >= 0) dig(i)
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            val c = (e.x / cw).toInt().coerceIn(0, Mine.COLS - 1); val r = (e.y / ch).toInt().coerceIn(0, Mine.ROWS - 1)
            val i = r * Mine.COLS + c
            val bug = bugs.firstOrNull { it[0].toInt() == i }
            if (bug != null) { bugs.remove(bug); performHapticFeedback(HapticFeedbackConstants.CONFIRM); onSquash?.invoke() }
            else dig(i)
        }
        return true
    }

    private fun dig(i: Int) {
        if (Mine.cells[i] <= 0) return
        Mine.cells[i]--
        hit = i; hitT = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (Mine.cells[i] == 0) onDig?.invoke(Mine.loot[i])
        invalidate()
    }

    override fun tick(s: Float) {
        hitT += s
        nextBug -= s
        if (nextBug <= 0f) {
            nextBug = 5f + rnd.nextFloat() * 7f
            val open = Mine.cells.indices.filter { Mine.cells[it] == 0 }
            if (open.isNotEmpty()) bugs.add(floatArrayOf(open[rnd.nextInt(open.size)].toFloat(), 0f))
        }
        val it = bugs.iterator()
        while (it.hasNext()) { val b = it.next(); b[1] += s; if (b[1] > 4.5f) { it.remove(); onBite?.invoke() } }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cW = cw; val cH = ch
        for (i in Mine.cells.indices) {
            val x = (i % Mine.COLS) * cW; val y = (i / Mine.COLS) * cH
            val v = Mine.cells[i]
            if (v == 0) {
                p.color = Color.parseColor("#0a0807")
                canvas.drawRect(x, y, x + cW, y + cH, p)
                continue
            }
            val shake = if (hit == i && hitT < 0.15f) (rnd.nextFloat() - 0.5f) * 4 * d else 0f
            val g = 46 + v * 12
            p.color = Color.rgb(g + 8, g + 4, g)
            canvas.drawRoundRect(x + d + shake, y + d, x + cW - d + shake, y + cH - d, 4 * d, 4 * d, p)
            p.color = Color.rgb(g + 24, g + 20, g + 14)
            canvas.drawRect(x + 4 * d + shake, y + 4 * d, x + cW * 0.5f + shake, y + 6 * d, p)
            // cracks show how close it is to breaking
            p.color = Color.rgb(20, 17, 14)
            p.strokeWidth = 1.5f * d
            if (v <= 2) canvas.drawLine(x + cW * 0.3f, y + cH * 0.2f, x + cW * 0.6f, y + cH * 0.7f, p)
            if (v <= 1) canvas.drawLine(x + cW * 0.7f, y + cH * 0.3f, x + cW * 0.4f, y + cH * 0.8f, p)
            // a glint of what's inside
            if (Mine.loot[i] == 1) { p.color = C.alpha(Mine.ORANGE, 0.7f); canvas.drawRect(x + cW * 0.62f, y + cH * 0.55f, x + cW * 0.72f, y + cH * 0.65f, p) }
            if (Mine.loot[i] == 2) Mine.crystal(canvas, x + cW * 0.5f, y + cH * 0.72f, cH * 0.22f, Mine.CRYSTALS[1], 0.6f + 0.4f * Math.sin(t * 3.0).toFloat(), p, path)
        }
        // bugs: little six-legged things, wriggling
        for (b in bugs) {
            val i = b[0].toInt()
            val x = (i % Mine.COLS) * cW + cW / 2f; val y = (i / Mine.COLS) * cH + cH / 2f
            val wig = Math.sin(t * 18.0).toFloat() * 2 * d
            p.color = Color.parseColor("#7a1f1f")
            p.strokeWidth = 1.6f * d
            for (k in -1..1) {
                canvas.drawLine(x - 9 * d, y + k * 5 * d + wig, x + 9 * d, y + k * 5 * d - wig, p)
            }
            p.color = Color.parseColor("#c23b2b")
            canvas.drawOval(x - 7 * d, y - 5 * d, x + 7 * d, y + 5 * d, p)
            p.color = Color.parseColor("#ffd23f")
            canvas.drawCircle(x + 4 * d, y - 2 * d, 1.4f * d, p)
            canvas.drawCircle(x + 4 * d, y + 2 * d, 1.4f * d, p)
            // how long until it bites
            p.color = C.alpha(Color.WHITE, 0.6f)
            canvas.drawRect(x - 8 * d, y + 8 * d, x - 8 * d + 16 * d * (1f - b[1] / 4.5f), y + 9.5f * d, p)
        }
    }
}

internal fun MainActivity.openMine() { screen = MainActivity.Screen.MINE; render() }
internal fun MainActivity.leaveMine() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.mineScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveMine() })
    head.addView(screenTitle(Personality.Say.MINE.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.MINE_SUB, 15f, C.SUBTEXT), lpm(0, 12))
    val hud = caption("")
    fun refresh() { hud.text = Personality.Say.MINE_HUD.format(Mine.depth, Mine.ore, Achievements.count(this, "ore_banked")) }
    refresh()
    content.addView(hud, lpm(0, 8))
    val wall = MineWall(this)
    wall.onDig = { what ->
        if (Achievements.bump(this, "dug") >= 100) achieve("dig100")
        when (what) {
            1 -> { Mine.ore++; refresh() }
            2 -> { Mine.ore += 10; achieve("gem"); snack(Personality.Say.GEM_FOUND); refresh() }
        }
    }
    wall.onSquash = { if (Achievements.bump(this, "bugs") >= 25) achieve("bugs") }
    wall.onBite = { if (Mine.ore > 0) { Mine.ore--; refresh() } }
    val frame = FrameLayout(this).apply { background = shape(Color.parseColor("#0a0807"), T.R_CARD, Mine.ORANGE, 1); clipToOutline = true }
    frame.addView(wall, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 12).apply { height = dp(420) })
    content.addView(Btn(this, Personality.Say.DROP_POD, Btn.PRIMARY).tap {
        if (Mine.ore > 0) {
            repeat(Mine.ore) { Achievements.bump(this, "ore_banked") }
            achieve("extract")
            snack(Personality.Say.EXTRACTED.format(Mine.ore))
        } else snack(Personality.Say.EXTRACTED_EMPTY)
        Mine.ore = 0
        Mine.depth++
        Mine.newWall()
        render()
    }, lpm(0, 8))
    content.addView(Btn(this, Personality.Say.NEW_WALL, Btn.QUIET).tap { Mine.newWall(); render() }, lpm(0, 24))
}
