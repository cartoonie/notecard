package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.sin

/*
 * Blocks: a blocky voxel survival world. Grass, dirt, stone and ore, a day that turns to night, a
 * pixel cat, and a mine to dig down through with better and better picks. Original pixel art, and
 * none of any particular game's names, creatures or textures.
 */

private fun col(hex: String) = Color.parseColor(hex)

object Voxel {
    const val AIR = -1; const val GRASS = 0; const val DIRT = 1; const val STONE = 2; const val COAL = 3; const val IRON = 4
    const val GOLD = 5; const val DIAMOND = 6; const val BEDROCK = 7
    val NAMES = listOf("Grass", "Dirt", "Stone", "Coal", "Iron", "Gold", "Diamond", "Bedrock")
    val BASE by lazy { listOf("#5aa83a", "#8a5a3a", "#7d7d7d", "#7d7d7d", "#7d7d7d", "#7d7d7d", "#7d7d7d", "#2e2e2e").map { col(it) } }
    val ORE by lazy { listOf(0, 0, 0, col("#1e1e1e"), col("#d8a27a"), col("#f2cf3a"), col("#5ee8e0"), 0) }
    val HITS = intArrayOf(1, 1, 2, 2, 3, 3, 4, 99)
    val TIER = intArrayOf(0, 0, 0, 0, 1, 2, 2, 99)
    val PICKS = listOf("Wooden pick", "Stone pick", "Iron pick", "Diamond pick")

    /** A block, with speckles for texture and ore spots, drawn deterministically from its position. */
    fun draw(canvas: Canvas, p: Paint, kind: Int, l: Float, t: Float, s: Float, seed: Int, dark: Float = 0f) {
        if (kind < 0) return
        val r = java.util.Random(seed.toLong())
        p.color = BASE[kind]; canvas.drawRect(l, t, l + s, t + s, p)
        val px = s / 8
        for (k in 0 until 10) { val x = r.nextInt(8); val y = r.nextInt(8)
            p.color = if (r.nextBoolean()) C.alpha(Color.BLACK, 0.12f) else C.alpha(Color.WHITE, 0.08f)
            canvas.drawRect(l + x * px, t + y * px, l + (x + 1) * px, t + (y + 1) * px, p) }
        if (kind == GRASS) { p.color = BASE[DIRT]; canvas.drawRect(l, t + s * 0.35f, l + s, t + s, p)
            p.color = col("#6cc04a"); for (x in 0 until 8) if (r.nextBoolean()) canvas.drawRect(l + x * px, t + s * 0.35f, l + (x + 1) * px, t + s * 0.5f, p) }
        if (ORE[kind] != 0) { p.color = ORE[kind]
            repeat(5) { val x = 1 + r.nextInt(6); val y = 1 + r.nextInt(6); canvas.drawRect(l + x * px, t + y * px, l + (x + 1.4f) * px, t + (y + 1.2f) * px, p) } }
        p.color = C.alpha(Color.BLACK, 0.18f); canvas.drawRect(l, t + s - px * 0.5f, l + s, t + s, p); canvas.drawRect(l + s - px * 0.5f, t, l + s, t + s, p)
        if (dark > 0f) { p.color = C.alpha(Color.BLACK, dark); canvas.drawRect(l, t, l + s, t + s, p) }
    }

    /** Crack lines over a block, 0 to 1. */
    fun cracks(canvas: Canvas, p: Paint, l: Float, t: Float, s: Float, f: Float) {
        if (f <= 0f) return
        p.color = C.alpha(Color.BLACK, 0.55f); p.strokeWidth = s / 14
        val lines = (f * 6).toInt().coerceAtMost(6)
        val pts = floatArrayOf(0.5f, 0.5f, 0.2f, 0.25f, 0.5f, 0.5f, 0.8f, 0.3f, 0.5f, 0.5f, 0.3f, 0.8f, 0.5f, 0.5f, 0.75f, 0.75f, 0.2f, 0.25f, 0.1f, 0.55f, 0.8f, 0.3f, 0.95f, 0.15f)
        for (k in 0 until lines) canvas.drawLine(l + pts[k * 4] * s, t + pts[k * 4 + 1] * s, l + pts[k * 4 + 2] * s, t + pts[k * 4 + 3] * s, p)
    }

    /** The pixel cat, 8 by 8. */
    fun cat(canvas: Canvas, p: Paint, l: Float, t: Float, px: Float, blink: Boolean) {
        val rows = arrayOf("X.....X.", "XX...XX.", "XXXXXXX.", "XeXXXeX.", "XXXXXXX.", "XXXXXXXX", ".XXXXXX.", ".X.X.XX.")
        rows.forEachIndexed { y, s -> s.forEachIndexed { x, ch -> if (ch != '.') {
            p.color = if (ch == 'e' && !blink) C.AMBER else col("#141414")
            canvas.drawRect(l + x * px, t + y * px, l + (x + 1) * px, t + (y + 1) * px, p) } } }
    }
}

/** A slice of the world: day and night, a tree, the cat. Tap a block to mine it. */
class VoxelHero(ctx: Context) : TapHero(ctx, Personality.Say.VOXEL_DESC) {
    var onMine: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var mined = -1
    private var crack = 0f
    private var drop = -1f
    private var blink = 0f
    private val rnd = java.util.Random()
    private val cols = 12

    override fun tap() {
        if (mined < 0) { mined = 4 + rnd.nextInt(5); crack = 0.01f; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }
    override fun tick(s: Float) {
        if (crack > 0f) { crack += s * 1.6f; if (crack >= 1f) { crack = 0f; drop = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onMine?.invoke() } }
        if (drop >= 0f) { drop += s / 3f; if (drop > 1f) { drop = -1f; mined = -1 } }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.008f) 0.15f else 0f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val s = w / cols; val ground = h - s * 4
        // day and night, a minute each way
        val day = (sin(t * 2 * Math.PI.toFloat() / 120f) * 0.5f + 0.5f)
        p.color = mix(col("#14183a"), col("#79b8ff"), day); canvas.drawRect(0f, 0f, w, ground, p)
        val arc = (t % 120f) / 120f
        val sx = w * arc; val sy = ground - sin(arc * Math.PI.toFloat()) * (ground * 0.8f)
        p.color = if (day > 0.5f) col("#ffe24a") else col("#e8ecf2"); canvas.drawRect(sx - 12 * d, sy - 12 * d, sx + 12 * d, sy + 12 * d, p)
        if (day < 0.5f) { val r = java.util.Random(4); p.color = C.alpha(Color.WHITE, (0.5f - day) * 1.6f); repeat(30) { val x = r.nextFloat() * w; val y = r.nextFloat() * ground * 0.8f; canvas.drawRect(x, y, x + 2 * d, y + 2 * d, p) } }
        // clouds
        p.color = C.alpha(Color.WHITE, 0.85f * (0.3f + day * 0.7f))
        for (k in 0..1) { val cx = ((t * (6 + k * 3) * d + k * w * 0.5f) % (w + 80 * d)) - 40 * d; val cy = ground * (0.2f + k * 0.15f)
            canvas.drawRect(cx, cy, cx + 48 * d, cy + 10 * d, p); canvas.drawRect(cx + 10 * d, cy - 8 * d, cx + 34 * d, cy, p) }
        // the ground: a row of grass, dirt, then stone with ore
        for (row in 0 until 4) for (c in 0 until cols) {
            val kind = when (row) { 0 -> Voxel.GRASS; 1 -> Voxel.DIRT; 2 -> if (c % 5 == 3) Voxel.COAL else Voxel.STONE; else -> if (c % 7 == 2) Voxel.IRON else if (c == 9) Voxel.DIAMOND else Voxel.STONE }
            if (row == 0 && c == mined && drop >= 0f) continue
            Voxel.draw(canvas, p, kind, c * s, ground + row * s, s, row * 31 + c, (1 - day) * 0.35f)
            if (row == 0 && c == mined) Voxel.cracks(canvas, p, c * s, ground, s, crack)
        }
        // a tree
        val tx = 1 * s
        p.color = col("#6b4a2a"); canvas.drawRect(tx + s * 0.2f, ground - 3 * s, tx + s * 0.8f, ground, p)
        p.color = mix(col("#1f4a1a"), col("#3f8a2e"), day)
        canvas.drawRect(tx - s, ground - 5 * s, tx + 2 * s, ground - 3 * s, p); canvas.drawRect(tx - s * 0.4f, ground - 6 * s, tx + 1.4f * s, ground - 5 * s, p)
        // the drop, bobbing
        if (drop >= 0f && mined >= 0) { val bob = sin(t * 4) * 3 * d
            Voxel.draw(canvas, p, Voxel.GRASS, mined * s + s * 0.3f, ground + s * 0.3f + bob, s * 0.4f, 7, 0f) }
        // the cat
        val px = s / 8 * 0.9f
        Voxel.cat(canvas, p, w * 0.62f, ground - 8 * px, px, blink > 0f)
    }

    private fun mix(a: Int, b: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f); fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
        return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
}

/** A row of grass and dirt along the bottom, and square stars. */
class BlockLand(ctx: Context) : Ticking(ctx, 100L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(9)
        repeat(30) { val x = r.nextFloat() * w; val y = r.nextFloat() * h * 0.7f; val tw = if (calm) 0.5f else sin(t + it) * 0.5f + 0.5f
            p.color = C.alpha(Color.WHITE, 0.08f + tw * 0.12f); canvas.drawRect(x, y, x + 2.5f * d, y + 2.5f * d, p) }
        val s = 22 * d
        var x = 0f; var i = 0
        while (x < w) { p.color = C.alpha(col("#5aa83a"), 0.22f); canvas.drawRect(x, h - s, x + s - 1, h - s * 0.7f, p)
            p.color = C.alpha(col("#8a5a3a"), 0.18f); canvas.drawRect(x, h - s * 0.7f, x + s - 1, h, p); x += s; i++ }
    }
}

/** A pixel bat. Tap it and it drops a gem. */
class PixelBat(ctx: Context) : Cruiser(ctx, "A pixel bat. Tap it and it drops a gem.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val px = 3 * d
        val up = ((t * 8).toInt() % 2) == 0
        val rows = if (up) arrayOf("X.......X", "XX.XXX.XX", "XXXXXXXXX", "...XeX...", "....X....") else arrayOf(".........", "...XXX...", "XXXXXXXXX", "XX.XeX.XX", "X...X...X")
        val cy = y - 10 * d + sin(t * 3) * 6 * d
        rows.forEachIndexed { j, s -> s.forEachIndexed { i, ch -> if (ch != '.') { p.color = if (ch == 'e') col("#ff5a5a") else col("#3a2f3a")
            canvas.drawRect(x - 4.5f * px + i * px, cy + j * px, x - 3.5f * px + i * px, cy + (j + 1) * px, p) } } }
        if (r >= 0f) { val gy = cy + 16 * d + r * (height - cy - 24 * d)
            Voxel.draw(canvas, p, Voxel.DIAMOND, x - 5 * d, gy, 10 * d, 3, 0f) }
    }
}

// =================================================================== the mine

/** A slice of ground to dig down through. Mine blocks next to open air; better picks reach better ore. */
class MineSlice(ctx: Context) : SoundView(ctx) {
    companion object { const val COLS = 10; const val ROWS = 15
        var world: Array<IntArray>? = null
        var hits: Array<IntArray>? = null
        val inv = IntArray(8)
        var pick = 0
        var torch = false
        fun newWorld(rnd: java.util.Random = java.util.Random()) {
            world = Array(ROWS) { r -> IntArray(COLS) { c -> when {
                r == 0 -> if (c in 4..5) Voxel.AIR else Voxel.GRASS
                r < 3 -> Voxel.DIRT
                r == ROWS - 1 -> Voxel.BEDROCK
                else -> { val x = rnd.nextFloat()
                    when { r >= 11 && x < 0.08f -> Voxel.DIAMOND; r >= 8 && x < 0.14f -> Voxel.GOLD; r >= 5 && x < 0.2f -> Voxel.IRON; x < 0.32f -> Voxel.COAL; else -> Voxel.STONE } } } } }
            hits = Array(ROWS) { IntArray(COLS) }
        }
    }
    var onMined: ((Int, Int) -> Unit)? = null
    var onDenied: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val chime by lazy { Sounds.bell(Sounds.midi(88), 1.2f) }
    private var shake = 0f
    init { if (world == null) newWorld(); contentDescription = "A slice of ground. Tap a block next to open air to mine it." }

    private fun s() = minOf(width / COLS.toFloat(), height / ROWS.toFloat())
    private fun open(r: Int, c: Int): Boolean {
        val w = world ?: return false
        if (r == 0) return true
        return listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).any { (rr, cc) -> rr in 0 until ROWS && cc in 0 until COLS && w[rr][cc] == Voxel.AIR }
    }
    private fun lit(r: Int) = torch || r < 6

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        val w = world ?: return true; val h = hits ?: return true
        val s = s(); val l = (width - s * COLS) / 2
        val c = ((e.x - l) / s).toInt(); val r = (e.y / s).toInt()
        if (r !in 0 until ROWS || c !in 0 until COLS) return true
        val k = w[r][c]
        if (k == Voxel.AIR || !open(r, c)) return true
        if (k == Voxel.BEDROCK || Voxel.TIER[k] > pick) { shake = 0.3f; performHapticFeedback(HapticFeedbackConstants.REJECT); onDenied?.invoke(k); return true }
        h[r][c] += if (pick == 3) 99 else 1
        synth.play(Sounds.hat, 0.9f)
        if (h[r][c] >= Voxel.HITS[k]) {
            w[r][c] = Voxel.AIR; h[r][c] = 0
            val item = if (k == Voxel.GRASS) Voxel.DIRT else k
            inv[item]++
            synth.play(if (k == Voxel.DIAMOND) chime else Sounds.pop, 0.6f)
            performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            onMined?.invoke(k, r)
        } else performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        invalidate(); return true
    }

    override fun tick(s: Float) { if (shake > 0f) shake -= s; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = world ?: return; val h = hits ?: return
        val d = resources.displayMetrics.density
        val s = s(); val l = (width - s * COLS) / 2 + (if (shake > 0f) sin(t * 80) * 3 * d else 0f)
        p.color = col("#0c0d0a"); canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p)
        p.color = col("#79b8ff"); canvas.drawRect(l, 0f, l + s * COLS, s * 0.6f, p)
        for (r in 0 until ROWS) for (c in 0 until COLS) {
            val k = w[r][c]
            val top = r * s
            if (k == Voxel.AIR) { p.color = if (r == 0) col("#79b8ff") else col("#24201c"); canvas.drawRect(l + c * s, top, l + (c + 1) * s, top + s, p)
                continue }
            val dark = if (lit(r)) 0f else 0.82f
            Voxel.draw(canvas, p, k, l + c * s, top, s, r * 97 + c, if (dark > 0f && open(r, c)) 0.55f else dark)
            if (h[r][c] > 0) Voxel.cracks(canvas, p, l + c * s, top, s, h[r][c].toFloat() / Voxel.HITS[k])
            if (open(r, c) && r > 0) { p.style = Paint.Style.STROKE; p.strokeWidth = 1 * d; p.color = C.alpha(Color.WHITE, 0.12f)
                canvas.drawRect(l + c * s + 1, top + 1, l + (c + 1) * s - 1, top + s - 1, p); p.style = Paint.Style.FILL }
        }
        if (torch) for (r in 0 until ROWS) for (c in 0 until COLS) if (w[r][c] == Voxel.AIR && r > 0 && (r * 7 + c * 3) % 11 == 0) {
            val cx = l + c * s + s / 2; val cy = r * s + s * 0.6f
            p.color = col("#6b4a2a"); canvas.drawRect(cx - s * 0.06f, cy - s * 0.2f, cx + s * 0.06f, cy + s * 0.25f, p)
            p.color = if (((t * 6).toInt() + c) % 2 == 0) col("#ffd24a") else col("#ff9a2a"); canvas.drawRect(cx - s * 0.1f, cy - s * 0.36f, cx + s * 0.1f, cy - s * 0.18f, p)
        }
        // the cat waits at the top
        Voxel.cat(canvas, p, l + 4.2f * s, -s * 0.15f, s * 0.08f, false)
    }
}

internal fun MainActivity.mineSlice() {
    val mine = MineSlice(this)
    val invTv = caption("")
    val info = caption("Dig down from the gap by the cat. You can only mine blocks next to open air.")
    val craft = col()
    fun refresh() {
        val i = MineSlice.inv
        invTv.text = "Holding: ${Voxel.PICKS[MineSlice.pick]} · " + listOf(Voxel.DIRT, Voxel.STONE, Voxel.COAL, Voxel.IRON, Voxel.GOLD, Voxel.DIAMOND)
            .joinToString(" · ") { "${i[it]} ${Voxel.NAMES[it].lowercase()}" } + (if (MineSlice.torch) " · torches lit" else "")
        craft.removeAllViews()
        fun recipe(label: String, can: Boolean, done: Boolean, go: () -> Unit) {
            val b = Btn(this, if (done) "$label ✓" else label, Btn.QUIET); b.setOn(can && !done)
            b.tap { if (can && !done) { go(); root.buzz(HapticFeedbackConstants.CONFIRM); refresh() } }
            craft.addView(b, lpm(0, 6))
        }
        recipe("Torch (1 coal): light up the deep", i[Voxel.COAL] >= 1, MineSlice.torch) { i[Voxel.COAL]--; MineSlice.torch = true; achieve("torch_lit") }
        recipe("Stone pick (3 stone): mines iron", i[Voxel.STONE] >= 3, MineSlice.pick >= 1) { i[Voxel.STONE] -= 3; MineSlice.pick = 1; achieve("stone_age") }
        recipe("Iron pick (3 iron): mines gold and diamond", i[Voxel.IRON] >= 3 && MineSlice.pick >= 1, MineSlice.pick >= 2) { i[Voxel.IRON] -= 3; MineSlice.pick = 2; achieve("iron_age") }
        recipe("Diamond pick (3 diamond): one hit, anything", i[Voxel.DIAMOND] >= 3 && MineSlice.pick >= 2, MineSlice.pick >= 3) { i[Voxel.DIAMOND] -= 3; MineSlice.pick = 3; achieve("diamond_pick") }
    }
    mine.onMined = { k, r ->
        achieve("first_block")
        if (k == Voxel.DIAMOND) { achieve("diamonds"); info.text = "Diamond!" } else info.text = "Got ${Voxel.NAMES[if (k == Voxel.GRASS) Voxel.DIRT else k].lowercase()}."
        if (r >= MineSlice.ROWS - 2) achieve("rock_bottom")
        refresh()
    }
    mine.onDenied = { k -> info.text = if (k == Voxel.BEDROCK) "Bedrock. Nothing gets through that." else "Your pick isn't strong enough for ${Voxel.NAMES[k].lowercase()}. Craft a better one." }
    content.addView(mine, lin(-1, dp(440)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 6))
    content.addView(invTv, lpm(0, 10))
    content.addView(label("Craft"), lpm(4, 6))
    content.addView(craft, lpm(0, 8))
    content.addView(Btn(this, "New world", Btn.QUIET).tap { MineSlice.newWorld(); for (k in MineSlice.inv.indices) MineSlice.inv[k] = 0; MineSlice.pick = 0; MineSlice.torch = false
        info.text = "A fresh world."; refresh(); mine.invalidate() }, lpm(4, 8))
    content.addView(caption("Below the sixth layer it's dark until you light a torch. Your world lasts until the app closes."), lpm(0, 24))
    refresh()
}

internal fun blocksLook() = Look(
    logo = R.drawable.ic_blockcat, pin = R.drawable.ic_pickaxe, saveAch = "blocks_save",
    heroDp = 250, hero = { a -> VoxelHero(a).apply { onMine = { a.achieve("block_hero") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#5aa83a"), col("#8a5a3a"), col("#7d7d7d"), col("#5ee8e0")), col("#31382d"), 16, "BLOCKS") },
    backdrop = { BlockLand(it) },
    head = MONO_BOLD, tag = Typeface.MONOSPACE,
    strip = { a -> PixelBat(a).apply { onTap = { a.achieve("block_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#7a8a6a"), col("#3a4434")), 2f, 0f, false, false, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#4a5642")), 1.5f, 0f, false, false, false)
            else -> null
        }
    },
    pill = Pill("Go mining", R.drawable.ic_pickaxe) { it.openLookPage() },
    page = Page("The mine", "Dig down, gather ore, craft better picks, and find diamonds before bedrock.") { it.mineSlice() },
    hello = listOf("The sun's up. Time to gather wood.", "Midday. Good time to mine.", "Sun's going down. Light a torch.", "Night. Stay inside and write notes."),
    say = mapOf("HOME_TITLE" to "Hold a card to the phone to open your chest", "SAVED" to "Saved to the chest.", "SAVED_SUB" to "Your notes are stacked on the card.",
        "WRONG_PASSWORD" to "Wrong password. The chest stays shut.", "WIPED" to "Card wiped. Back to bare stone.", "PINNED" to "Hotbar",
        "EMPTY_TITLE" to "An empty chest", "EMPTY_SUB" to "Tap + to craft your first note.", "SEARCH_NONE" to "No “%s” in this chunk.",
        "SEARCH_HINT" to "Search your inventory", "ACHIEVEMENT" to "Unlocked! %s", "SETUP_TITLE" to "New world: set up this card",
        "LOCKED_TITLE" to "Locked chest", "SAVE_PREPARING" to "Crafting…", "SAVE_WRITING" to "Placing blocks… keep it still",
        "BACKED_UP" to "Backed up. A second chest.", "BURNED" to "Fell in lava. Save to clear it from the card.",
        "ROOM_TIGHT" to "Inventory nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Replay the tutorial world",
        "WIDGET_AWAKE" to "Mining", "WIDGET_SLEEPY" to "Sleeping through the night", "WIDGET_HAPPY" to "Diamonds!", "WIDGET_BORED" to "Standing in a hole"),
    titles = mapOf("hello" to "New World", "first_save" to "First Block", "saves_10" to "Stack of Ten", "saves_100" to "Full Inventory",
        "night_owl" to "Surviving the Night", "early_bird" to "Sunrise", "streak_7" to "Seven Days", "pet_1" to "Tamed", "pet_25" to "Best Friend Forever",
        "named" to "Name Tag", "backup" to "Second Chest", "wiped" to "Bare Stone", "full" to "64 of Everything",
        "burned" to "Fell in Lava", "perfect" to "Perfect Build", "themes" to "Every Biome", "who" to "Wrong Chest", "adopt" to "Pixel Pet", "well_fed" to "Full Stomach")
)
