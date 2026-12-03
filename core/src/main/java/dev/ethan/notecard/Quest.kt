package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/*
 * Old School: an old-school fantasy MMO. Brown stone panels with bevelled edges, yellow text with
 * hard shadows, a minimap, XP drops when you save, skills that level to 99 on the classic curve,
 * and a tree to chop while you wait. Original art and wording; no game's names, logos or assets.
 */
/** The classic XP curve, in plain Kotlin (no Android) so it can be unit-tested. */
object XpCurve {
    /** XP needed for a level: level 99 needs about 13 million. */
    fun xpFor(level: Int): Long {
        var pts = 0.0
        for (l in 1 until level) pts += Math.floor(l + 300.0 * Math.pow(2.0, l / 7.0))
        return Math.floor(pts / 4).toLong()
    }
    private val table = LongArray(100) { if (it == 0) 0 else xpFor(it) }
    fun levelOf(xp: Long): Int { var l = 1; while (l < 99 && xp >= table[l + 1]) l++; return l }
}

object Quest {
    fun xpFor(level: Int) = XpCurve.xpFor(level)
    fun levelOf(xp: Long) = XpCurve.levelOf(xp)

    class Skill(val key: String, val name: String, val glyph: String, val color: Int, val xp: (Context) -> Long)

    private fun st(c: Context) = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
    /** XP comes from what you already do, so nothing new is stored except the logs you chop. */
    val SKILLS = listOf(
        Skill("note", "Notecrafting", "✎", Color.parseColor("#ffd966")) { st(it).getInt("saves", 0) * 1000L },
        Skill("tame", "Taming", "♥", Color.parseColor("#ff8a8a")) { Achievements.count(it, "pets") * 250L },
        Skill("card", "Cardcasting", "✦", Color.parseColor("#8ec5ff")) { st(it).getInt("reads", 0) * 400L },
        Skill("wood", "Woodcutting", "⚒", Color.parseColor("#7ee07a")) { Achievements.count(it, "logs") * 300L }
    )
    fun total(c: Context) = SKILLS.sumOf { levelOf(it.xp(c)) }

    /** The pack while chopping: in memory, 28 slots. */
    var pack = 0
    const val PACK = 28

    val OUTLINE = Color.parseColor("#0e0b06")
    val BEVEL = Color.parseColor("#7a6747")

    /** Stone panels: square-ish, a dark outline and a lighter bevel inside, studs in the corners. */
    fun panel(ctx: Context, color: Int, rDp: Int): Drawable? {
        if (color != C.SURFACE && color != C.SURFACE2 && color != C.CRUST) return null
        return Stone(color, ctx.resources.displayMetrics.density)
    }

    class Stone(private val fill: Int, private val d: Float) : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val box = RectF()
        override fun draw(canvas: Canvas) {
            val b = bounds
            box.set(b)
            p.style = Paint.Style.FILL
            p.color = fill
            canvas.drawRoundRect(box, 2 * d, 2 * d, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.2f * d
            p.color = OUTLINE
            box.inset(0.6f * d, 0.6f * d)
            canvas.drawRoundRect(box, 2 * d, 2 * d, p)
            p.color = C.alpha(BEVEL, 0.9f)
            box.inset(1.4f * d, 1.4f * d)
            canvas.drawRect(box, p)
            // studs
            p.style = Paint.Style.FILL
            p.color = Color.parseColor("#a8946a")
            val s = 2.2f * d; val i = 3.2f * d
            for ((x, y) in listOf(b.left + i to b.top + i, b.right - i - s to b.top + i, b.left + i to b.bottom - i - s, b.right - i - s to b.bottom - i - s))
                canvas.drawRect(x, y, x + s, y + s, p)
        }
        override fun setAlpha(alpha: Int) { p.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { p.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
        override fun getOutline(outline: android.graphics.Outline) { outline.setRoundRect(bounds, 2 * d) }
    }
}

/** An XP drop: "+1,000 Notecrafting xp" floating up the right edge and fading out. */
internal fun MainActivity.xpDrop(text: String, color: Int = Color.WHITE) {
    val v = TextView(this).apply {
        this.text = text
        textSize = 14f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(color)
        setShadowLayer(1f, dpf(1f), dpf(1f), Color.BLACK)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    stage.addView(v, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(140), dp(18), 0) })
    v.animate().translationY(-dpf(110f)).alpha(0f).setDuration(1600).withEndAction { stage.removeView(v) }.start()
}

/** Called after a save in this theme: the XP drop, and a level-up message when one happens. */
internal fun MainActivity.questSaved() {
    val saves = getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("saves", 0)
    xpDrop("+1,000 Notecrafting xp", Color.parseColor("#ffd966"))
    val before = Quest.levelOf((saves - 1) * 1000L)
    val now = Quest.levelOf(saves * 1000L)
    if (now > before) {
        snack(Personality.Say.LEVEL_UP.format("Notecrafting", now))
        if (now >= 10) achieve("lvl10")
        if (now >= 92) achieve("lvl92")
        if (now >= 99) achieve("lvl99")
    }
}

/** The minimap on the home screen: grass, a river, paths, trees and wandering dots, with a compass. */
class Minimap(ctx: Context) : Ticking(ctx, 50L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val river = Path()
    private val path = Path()
    private var trees = FloatArray(0)
    private var dots = FloatArray(0)
    private var clickX = 0f
    private var clickY = 0f
    private var click = -1f

    init {
        isClickable = true
        contentDescription = Personality.Say.MINIMAP_DESC
        accessibilityDelegate = ButtonRole
    }

    private val rad get() = minOf(width, height) * 0.46f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val cx = w / 2f; val cy = h / 2f; val r = rad
        clip.reset(); clip.addCircle(cx, cy, r, Path.Direction.CW)
        river.reset(); river.moveTo(cx - r, cy - r * 0.3f); river.cubicTo(cx - r * 0.3f, cy - r * 0.6f, cx + r * 0.1f, cy + r * 0.4f, cx + r, cy + r * 0.1f)
        path.reset(); path.moveTo(cx - r * 0.2f, cy + r); path.quadTo(cx - r * 0.1f, cy, cx + r * 0.3f, cy - r)
        path.moveTo(cx - r, cy + r * 0.45f); path.quadTo(cx, cy + r * 0.2f, cx + r, cy + r * 0.55f)
        val rnd = java.util.Random(2001)
        trees = FloatArray(60) { i -> if (i % 3 == 2) (2.5f + rnd.nextFloat() * 3f) * resources.displayMetrics.density else (if (i % 3 == 0) cx else cy) + (rnd.nextFloat() - 0.5f) * 2 * r }
        dots = FloatArray(14) { i -> (if (i % 2 == 0) cx else cy) + (rnd.nextFloat() - 0.5f) * 1.4f * r }
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val dx = e.x - width / 2f; val dy = e.y - height / 2f
            if (dx * dx + dy * dy <= rad * rad) { clickX = e.x; clickY = e.y; click = 0f; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); performClick() }
        }
        return true
    }

    override fun tick(s: Float) {
        if (click >= 0f) { click += s; if (click > 0.5f) click = -1f }
        for (i in 0 until dots.size / 2) {
            dots[i * 2] += Math.sin(t * 0.7 + i).toFloat() * 0.25f
            dots[i * 2 + 1] += Math.cos(t * 0.5 + i * 2).toFloat() * 0.25f
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (width == 0) return
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f; val r = rad
        // the frame
        p.color = Quest.OUTLINE
        canvas.drawCircle(cx, cy, r + 5 * d, p)
        p.color = Quest.BEVEL
        canvas.drawCircle(cx, cy, r + 3 * d, p)
        canvas.save()
        canvas.clipPath(clip)
        canvas.rotate(Math.sin(t * 0.05).toFloat() * 20f, cx, cy)
        p.color = Color.parseColor("#3f6b2a")
        canvas.drawCircle(cx, cy, r * 1.5f, p)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.color = Color.parseColor("#2f5fa8"); p.strokeWidth = 12 * d
        canvas.drawPath(river, p)
        p.color = Color.parseColor("#8a6f45"); p.strokeWidth = 5 * d
        canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        for (i in 0 until trees.size / 3) {
            p.color = if (i % 4 == 0) Color.parseColor("#26451a") else Color.parseColor("#2f5620")
            canvas.drawCircle(trees[i * 3], trees[i * 3 + 1], trees[i * 3 + 2], p)
        }
        p.color = Color.parseColor("#ffff00")
        for (i in 0 until dots.size / 2) canvas.drawCircle(dots[i * 2], dots[i * 2 + 1], 1.8f * d, p)
        canvas.restore()
        // you, in the middle
        p.color = Color.WHITE
        canvas.drawRect(cx - 1.6f * d, cy - 1.6f * d, cx + 1.6f * d, cy + 1.6f * d, p)
        // the compass
        val kx = cx - r * 0.78f; val ky = cy - r * 0.78f
        p.color = Quest.OUTLINE
        canvas.drawCircle(kx, ky, 13 * d, p)
        p.color = Color.parseColor("#c9b98c")
        canvas.drawCircle(kx, ky, 11 * d, p)
        p.color = Color.parseColor("#b3261e")
        val needle = Path(); needle.moveTo(kx, ky - 9 * d); needle.lineTo(kx - 3 * d, ky); needle.lineTo(kx + 3 * d, ky); needle.close()
        canvas.drawPath(needle, p)
        // a click on the map leaves a red cross for a moment
        if (click >= 0f) {
            p.color = C.alpha(Color.parseColor("#ff2a1a"), 1f - click / 0.5f)
            p.strokeWidth = 3 * d
            val s = (6 - click * 6) * d
            canvas.drawLine(clickX - s, clickY - s, clickX + s, clickY + s, p)
            canvas.drawLine(clickX - s, clickY + s, clickX + s, clickY - s, p)
        }
    }
}

/** The storage meter as a pack: 28 slots in two rows, filled from the left. */
class PackMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cols = 14
        val g = 2 * d
        val cw = (width - g * (cols - 1)) / cols
        val ch = (height - g) / 2f
        val filled = Math.round(frac.coerceIn(0f, 1f) * Quest.PACK)
        for (i in 0 until Quest.PACK) {
            val x = (i % cols) * (cw + g); val y = (i / cols) * (ch + g)
            p.color = Quest.OUTLINE
            canvas.drawRect(x, y, x + cw, y + ch, p)
            p.color = if (i < filled) (if (frac >= 0.8f) Color.parseColor("#e0a030") else Color.parseColor("#c9a227")) else Color.parseColor("#3a3121")
            canvas.drawRect(x + d, y + d, x + cw - d, y + ch - d, p)
        }
    }
}

/** A tree to chop. Tap it: the axe swings, and sometimes you get a log. Now and then it falls and grows back. */
class Tree(ctx: Context) : Ticking(ctx) {
    var onLog: (() -> Unit)? = null
    var onFull: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var swing = -1f
    private var stump = -1f
    private var logsLeft = 6
    private val rnd = java.util.Random()

    init {
        isClickable = true
        contentDescription = Personality.Say.TREE_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (stump >= 0f || swing >= 0f) return true
        if (Quest.pack >= Quest.PACK) { onFull?.invoke(); return true }
        swing = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun tick(s: Float) {
        if (swing >= 0f) {
            swing += s
            if (swing > 0.45f) {
                swing = -1f
                val lvl = Quest.levelOf(Quest.SKILLS[3].xp(context))
                if (rnd.nextFloat() < 0.35f + lvl / 200f) {
                    Quest.pack++
                    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onLog?.invoke()
                    if (--logsLeft <= 0) { stump = 0f; logsLeft = 4 + rnd.nextInt(6) }
                }
            }
        }
        if (stump >= 0f) { stump += s; if (stump > 3f) stump = -1f }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w * 0.42f; val ground = h * 0.88f
        p.color = Color.parseColor("#3f6b2a")
        canvas.drawOval(w * 0.05f, ground - 10 * d, w * 0.95f, ground + 14 * d, p)
        p.color = Color.parseColor("#6b4a2a")
        if (stump >= 0f) {
            canvas.drawRect(cx - 10 * d, ground - 14 * d, cx + 10 * d, ground, p)
            p.color = Color.parseColor("#c9a46a")
            canvas.drawOval(cx - 10 * d, ground - 18 * d, cx + 10 * d, ground - 10 * d, p)
            return
        }
        canvas.drawRect(cx - 9 * d, ground - h * 0.45f, cx + 9 * d, ground, p)
        val shake = if (swing >= 0f) Math.sin(swing * 40.0).toFloat() * 3 * d else 0f
        for ((ox, oy, r, c) in listOf(Quad(0f, -0.62f, 0.26f, "#2f5620"), Quad(-0.16f, -0.50f, 0.2f, "#3a6a28"), Quad(0.16f, -0.52f, 0.2f, "#356224"), Quad(0f, -0.78f, 0.17f, "#46792f"))) {
            p.color = Color.parseColor(c)
            canvas.drawCircle(cx + ox * h + shake, ground + oy * h, r * h, p)
        }
        // the axe, swinging in from the right
        val a = if (swing >= 0f) (if (swing < 0.2f) -60f + swing * 400f else 20f - (swing - 0.2f) * 320f) else -60f
        canvas.save()
        canvas.rotate(a, w * 0.82f, ground - h * 0.12f)
        p.color = Color.parseColor("#7a5a34")
        canvas.drawRect(w * 0.82f - 2 * d, ground - h * 0.42f, w * 0.82f + 2 * d, ground - h * 0.12f, p)
        p.color = Color.parseColor("#b9c0c8")
        val head = Path(); head.moveTo(w * 0.82f - 2 * d, ground - h * 0.42f); head.lineTo(w * 0.82f - 16 * d, ground - h * 0.46f)
        head.lineTo(w * 0.82f - 16 * d, ground - h * 0.32f); head.lineTo(w * 0.82f - 2 * d, ground - h * 0.36f); head.close()
        canvas.drawPath(head, p)
        canvas.restore()
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: String)
}

internal fun MainActivity.openSkills() { screen = MainActivity.Screen.SKILLS; render() }
internal fun MainActivity.leaveSkills() { screen = MainActivity.Screen.TAB; render() }

/** A small grid of skill tiles for the home screen. */
internal fun MainActivity.skillTiles(): View {
    val g = row()
    Quest.SKILLS.forEachIndexed { i, s ->
        val lvl = Quest.levelOf(s.xp(this))
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = shape(C.SURFACE2, 2); setPadding(0, dp(6), 0, dp(6)) }
        t.addView(tv(s.glyph, 18f, s.color).apply { gravity = Gravity.CENTER })
        t.addView(tv("$lvl/99", 13f, Color.parseColor("#ffff00"), bold = true).apply { gravity = Gravity.CENTER; setShadowLayer(1f, dpf(1f), dpf(1f), Color.BLACK) })
        t.asButton("${s.name} level $lvl")
        t.onTap { openSkills() }
        g.addView(t, lin(0, -2, 1f).apply { if (i < Quest.SKILLS.lastIndex) setMargins(0, 0, dp(6), 0) })
    }
    return g
}

internal fun MainActivity.skillsScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveSkills() })
    head.addView(screenTitle(Personality.Say.SKILLS.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.TOTAL_LEVEL.format(Quest.total(this)), 15f, C.SUBTEXT), lpm(0, 12))
    for (s in Quest.SKILLS) {
        val xp = s.xp(this); val lvl = Quest.levelOf(xp)
        val b = card(pad = 12)
        val r = row()
        r.addView(tv(s.glyph, 22f, s.color), lin(dp(32), -2))
        r.addView(tv(s.name, 16f, C.TEXT, bold = true), lin(0, -2, 1f))
        r.addView(tv("$lvl", 18f, Color.parseColor("#ffff00"), bold = true).apply { setShadowLayer(1f, dpf(1f), dpf(1f), Color.BLACK) })
        b.addView(r)
        val lo = Quest.xpFor(lvl); val hi = if (lvl >= 99) lo else Quest.xpFor(lvl + 1)
        val f = if (hi > lo) ((xp - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f) else 1f
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = flat(Quest.OUTLINE, 1) }
        line.addView(View(this).apply { background = flat(Color.parseColor("#2fa83a"), 1) }, lin(0, dp(8), f))
        line.addView(View(this).apply { background = flat(Color.parseColor("#a8231f"), 1) }, lin(0, dp(8), 1f - f))
        b.addView(line, lpm(8, 4))
        b.addView(caption(if (lvl >= 99) "%,d xp · maxed".format(xp) else "%,d xp · %,d to level %d".format(xp, hi - xp, lvl + 1)))
        content.addView(b, lpm(0, 8))
    }

    // woodcutting
    content.addView(label(Personality.Say.WOODCUTTING), lpm(12, 6))
    content.addView(caption(Personality.Say.WOODCUTTING_SUB), lpm(0, 8))
    val packText = caption("")
    fun refreshPack() { packText.text = Personality.Say.PACK_COUNT.format(Quest.pack, Quest.PACK, Achievements.count(this, "banked")) }
    refreshPack()
    val tree = Tree(this)
    tree.onLog = {
        val n = Achievements.bump(this, "logs")
        xpDrop("+300 Woodcutting xp", Color.parseColor("#7ee07a"))
        val before = Quest.levelOf((n - 1) * 300L); val now = Quest.levelOf(n * 300L)
        if (now > before) snack(Personality.Say.LEVEL_UP.format("Woodcutting", now))
        if (Quest.pack >= Quest.PACK) { achieve("logs"); snack(Personality.Say.PACK_FULL) }
        refreshPack()
    }
    tree.onFull = { snack(Personality.Say.PACK_FULL) }
    val frame = FrameLayout(this).apply { background = shape(C.SURFACE, T.R_CARD) }
    frame.addView(tree, FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 8).apply { height = dp(220) })
    content.addView(packText, lpm(0, 8))
    content.addView(Btn(this, Personality.Say.BANK_ALL, Btn.PRIMARY).tap {
        if (Quest.pack > 0) {
            repeat(Quest.pack) { Achievements.bump(this, "banked") }
            Quest.pack = 0
            achieve("bank")
            snack(Personality.Say.BANKED)
            render()
        }
    }, lpm(0, 24))
}
