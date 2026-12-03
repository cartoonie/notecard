package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/*
 * Bricks: snap-together toy bricks. A cat built brick by brick, studded panels, a little brick car,
 * and a building plate. Generic studded bricks and an original cat: no brand names, minifigures or sets.
 */

private fun col(hex: String) = Color.parseColor(hex)
private fun shade(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))

/** One brick, studs on top, drawn in a cell grid. */
internal fun drawBrick(canvas: Canvas, p: Paint, l: Float, t: Float, cells: Int, cell: Float, color: Int, studs: Boolean = true) {
    val r = l + cells * cell; val b = t + cell
    p.color = color; canvas.drawRect(l, t, r, b, p)
    p.color = shade(color, 0.78f); canvas.drawRect(l, b - cell * 0.16f, r, b, p); canvas.drawRect(r - cell * 0.1f, t, r, b, p)
    p.color = shade(color, 1.15f); canvas.drawRect(l, t, r, t + cell * 0.08f, p)
    if (studs) for (k in 0 until cells) {
        val cx = l + (k + 0.5f) * cell
        p.color = shade(color, 0.85f); canvas.drawRect(cx - cell * 0.28f, t - cell * 0.18f, cx + cell * 0.28f, t + 1, p)
        p.color = shade(color, 1.1f); canvas.drawRect(cx - cell * 0.28f, t - cell * 0.2f, cx + cell * 0.1f, t - cell * 0.12f, p)
    }
}

/** A panel like the top of a brick: a darker lip along the bottom and two studs in the corner. */
class StudPanel(private val d: Float, private val fill: Int, private val radiusDp: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    override fun draw(canvas: Canvas) {
        val b = bounds; val rad = radiusDp * d
        p.color = shade(fill, 0.88f); r.set(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat()); canvas.drawRoundRect(r, rad, rad, p)
        p.color = fill; r.set(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom - 3 * d); canvas.drawRoundRect(r, rad, rad, p)
        if (b.height() > 40 * d && b.width() > 80 * d) {
            p.color = shade(fill, 0.94f)
            for (k in 0..1) canvas.drawCircle(b.right - (12 + k * 14) * d, b.top + 10 * d, 4.5f * d, p)
        }
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

object Brick {
    val COLORS = listOf("#c0102c", "#0d5aa7", "#ffcd00", "#1f7436", "#f2f2f2", "#1b1b1b", "#f57d20", "#8e4fa8")
    val NAMES = listOf("Red", "Blue", "Yellow", "Green", "White", "Black", "Orange", "Purple")
    /** The cat, as rows of (column, width, colour index) from the bottom up. */
    val CAT = listOf(
        listOf(Triple(2, 4, 5), Triple(6, 4, 5)), listOf(Triple(2, 2, 5), Triple(4, 4, 5), Triple(8, 2, 5)),
        listOf(Triple(3, 3, 5), Triple(6, 3, 5)), listOf(Triple(3, 2, 5), Triple(5, 2, 5), Triple(7, 2, 5)),
        listOf(Triple(3, 1, 5), Triple(4, 1, 2), Triple(5, 2, 5), Triple(7, 1, 2), Triple(8, 1, 5)),
        listOf(Triple(3, 3, 5), Triple(6, 3, 5)), listOf(Triple(3, 1, 5), Triple(8, 1, 5)))
}

/** A baseplate where the cat builds itself, brick by brick. Tap to knock it over; it builds again. */
class BrickHero(ctx: Context) : TapHero(ctx, Personality.Say.BRICK_DESC) {
    var onKnock: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val all = Brick.CAT.flatMapIndexed { row, bricks -> bricks.map { Triple(row, it, 0) } }
    private var built = 0f
    private var fall = -1f
    private val rnd = java.util.Random()
    private val spin = FloatArray(all.size) { rnd.nextFloat() * 2 - 1 }

    override fun tap() { if (fall < 0f && built >= all.size) { fall = 0f; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onKnock?.invoke() } }
    override fun tick(s: Float) {
        if (fall >= 0f) { fall += s; if (fall > 1.6f) { fall = -1f; built = 0f } }
        else if (built < all.size) built += s * 6f
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#bfe3f5"); canvas.drawRoundRect(0f, 0f, w, h, 16 * d, 16 * d, p)
        // baseplate with studs
        val plate = h * 0.82f
        p.color = col("#2e8b3e"); canvas.drawRect(0f, plate, w, h - 0f, p)
        val cell = minOf(w / 14f, h / 11f)
        var x = cell / 2; while (x < w) { p.color = col("#3aa14c"); canvas.drawCircle(x, plate + cell * 0.35f, cell * 0.22f, p); x += cell }
        val left = (w - cell * 12) / 2
        all.forEachIndexed { i, (row, b, _) ->
            if (i >= built.toInt() && fall < 0f) return@forEachIndexed
            val drop = if (fall < 0f && i == built.toInt() - 1) (1f - (built - built.toInt())) * cell * 2 else 0f
            var l = left + b.first * cell; var tp = plate - (row + 1) * cell - drop
            canvas.save()
            if (fall >= 0f) {
                val f = fall
                l += spin[i] * f * w * 0.3f; tp += f * f * h * 0.5f - sin(f * 3) * 20 * d * (1 - f)
                canvas.rotate(spin[i] * f * 200f, l + b.second * cell / 2, tp + cell / 2)
            }
            drawBrick(canvas, p, l, tp, b.second, cell, col(Brick.COLORS[b.third]), row == Brick.CAT.lastIndex || fall >= 0f)
            canvas.restore()
        }
        if (built >= all.size && fall < 0f) {
            txt.textSize = 12 * d; txt.color = col("#1d2228")
            canvas.drawText("tap to knock it over", w / 2, h * 0.08f + 6 * d, txt)
        }
    }
}

/** Faint studs across the whole background, like a big grey plate. */
class StudWall(ctx: Context) : android.view.View(ctx), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density; val g = 28 * d
        p.color = C.alpha(col("#9aa3ad"), 0.16f)
        var y = g / 2; while (y < height) { var x = g / 2; while (x < width) { canvas.drawCircle(x, y, 7 * d, p); x += g }; y += g }
    }
}

/** A little brick car. Tap it and it falls apart, then snaps back together. */
class BrickCar(ctx: Context) : Cruiser(ctx, "A little brick car. Tap it and it falls apart.", 14f, 10f) {
    override fun ground(canvas: Canvas) { p.color = C.alpha(col("#5b636d"), 0.5f); canvas.drawRect(0f, height * 0.86f, width.toFloat(), height * 0.86f + 3 * d, p) }
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cell = 7 * d; val base = height * 0.86f - 4 * d
        val apart = if (r >= 0f) sin(r * PI.toFloat()) else 0f
        drawBrick(canvas, p, x - 4 * cell + apart * -10 * d, base - 2 * cell - apart * 6 * d, 8, cell, col("#c0102c"))
        drawBrick(canvas, p, x - 2 * cell + apart * 4 * d, base - 3 * cell - apart * 18 * d, 3, cell, col("#0d5aa7"))
        p.color = C.alpha(col("#bfe3f5"), 0.9f); canvas.drawRect(x - 1.6f * cell + apart * 4 * d, base - 2.85f * cell - apart * 18 * d, x - 0.4f * cell + apart * 4 * d, base - 2.15f * cell - apart * 18 * d, p)
        for ((k, wx) in listOf(-2.6f, 2.6f).withIndex()) {
            val ox = wx * cell + (if (k == 0) -apart * 16 * d else apart * 16 * d)
            p.color = col("#1b1b1b"); canvas.drawCircle(x + ox, base - cell * 0.6f + apart * 4 * d, cell * 0.85f, p)
            p.color = col("#c9ced4"); canvas.drawCircle(x + ox, base - cell * 0.6f + apart * 4 * d, cell * 0.35f, p)
        }
    }
}

// =================================================================== the building plate

/** A side-on plate: pick a brick, tap where it should go, and it drops and snaps onto whatever's below. */
class BuildPlate(ctx: Context) : SoundView(ctx) {
    companion object { const val COLS = 14; const val ROWS = 16
        val grid = Array(ROWS) { IntArray(COLS) { -1 } }   // colour index per cell, row 0 = bottom
        val placed = ArrayDeque<List<Pair<Int, Int>>>() }
    var width_ = 2
    var color = 0
    var onPlace: ((Int, Set<Int>) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastDrop = -1f
    private var dropRow = 0; private var dropCol = 0
    init { contentDescription = "Building plate. Tap a spot to drop the selected brick there." }

    private fun cell() = minOf(width / COLS.toFloat(), height / (ROWS + 1.5f))
    private fun left() = (width - cell() * COLS) / 2

    fun clear() { for (r in grid) r.fill(-1); placed.clear(); invalidate() }
    fun undo() { val last = placed.removeLastOrNull() ?: return; for ((r, c) in last) grid[r][c] = -1; invalidate() }
    fun height_(): Int = (ROWS - 1 downTo 0).firstOrNull { r -> grid[r].any { it >= 0 } }?.plus(1) ?: 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        val c0 = ((e.x - left()) / cell() - width_ / 2f + 0.5f).toInt().coerceIn(0, COLS - width_)
        // land on the highest brick under the span
        var row = 0
        for (c in c0 until c0 + width_) for (r in ROWS - 1 downTo 0) if (grid[r][c] >= 0) { row = maxOf(row, r + 1); break }
        if (row >= ROWS) { performHapticFeedback(HapticFeedbackConstants.REJECT); return true }
        val cells = (c0 until c0 + width_).map { row to it }
        for ((r, c) in cells) grid[r][c] = color
        placed.addLast(cells)
        dropRow = row; dropCol = c0; lastDrop = 0f
        synth.play(Sounds.pop, 0.5f); postDelayed({ synth.play(Sounds.hat, 0.8f) }, 60)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onPlace?.invoke(height_(), grid.flatMap { it.filter { v -> v >= 0 } }.toSet())
        return true
    }

    override fun tick(s: Float) { if (lastDrop >= 0f) { lastDrop += s * 6; if (lastDrop > 1f) lastDrop = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#dfeaf2"); canvas.drawRoundRect(0f, 0f, w, h, 12 * d, 12 * d, p)
        val cell = cell(); val l = left(); val floor = h - cell * 0.8f
        p.color = col("#9aa3ad"); canvas.drawRect(0f, floor, w, h, p)
        for (c in 0 until COLS) { p.color = col("#aeb6bf"); canvas.drawRect(l + c * cell + cell * 0.22f, floor - cell * 0.18f, l + c * cell + cell * 0.78f, floor, p) }
        // bricks: merge runs placed together so they draw as one brick
        for (cells in placed) {
            val r = cells[0].first; val c = cells[0].second; val k = grid[r][c]; if (k < 0) continue
            val isDrop = cells === placed.lastOrNull() && lastDrop >= 0f
            val dy = if (isDrop) (1 - lastDrop) * -cell * 1.5f else 0f
            val topFree = cells.any { (rr, cc) -> rr + 1 >= ROWS || grid[rr + 1][cc] < 0 }
            drawBrick(canvas, p, l + c * cell, floor - (r + 1) * cell + dy, cells.size, cell, col(Brick.COLORS[k]), topFree)
        }
        p.color = C.alpha(col("#1d2228"), 0.5f); p.textSize = 11 * d
        canvas.drawText("height ${height_()}", 10 * d, 18 * d, p)
    }
}

internal fun MainActivity.buildPlate() {
    val plate = BuildPlate(this)
    val info = caption("Pick a size and colour, then tap where the brick should go.")
    plate.onPlace = { hgt, colours ->
        achieve("first_brick")
        if (hgt >= 12) achieve("tower")
        if (colours.size >= 6) achieve("rainbow")
        if (Achievements.bump(this, "bricks") >= 100) achieve("brick_100")
        info.text = "${BuildPlate.placed.size} bricks · ${hgt} high"
    }
    content.addView(plate, lin(-1, dp(380)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 8))
    val sizes = android.widget.FrameLayout(this)
    fun sizeRow() { sizes.removeAllViews(); sizes.addView(chipRow((1..4).map { n -> chip("1×$n", plate.width_ == n) { plate.width_ = n; sizeRow() } })) }
    sizeRow(); content.addView(sizes, lpm(0, 6))
    val colours = android.widget.FrameLayout(this)
    fun colourRow() { colours.removeAllViews(); colours.addView(chipRow(Brick.NAMES.mapIndexed { i, n -> chip(n, plate.color == i) { plate.color = i; colourRow() } })) }
    colourRow(); content.addView(colours, lpm(0, 8))
    val r = row()
    r.addView(Btn(this, "Undo", Btn.QUIET).tap { plate.undo() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Clear", Btn.QUIET).tap { plate.clear(); info.text = "A clean plate." }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(caption("Bricks stay put while the app is open. Nothing to step on in the dark."), lpm(0, 24))
}

internal fun bricksLook() = Look(
    logo = R.drawable.ic_brickcat, pin = R.drawable.ic_stud, saveAch = "bricks_save",
    heroDp = 250, hero = { a -> BrickHero(a).apply { onKnock = { a.achieve("rebuilt") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#c0102c"), col("#f57d20"), col("#ffcd00"), col("#1f7436"), col("#0d5aa7")), col("#e3e6ea"), 12, "BRICKS") },
    backdrop = { StudWall(it) },
    head = Typeface.create("sans-serif-black", Typeface.NORMAL),
    strip = { a -> BrickCar(a).apply { onTap = { a.achieve("brick_strip") } } },
    panel = { ctx, color, r ->
        if (color == C.SURFACE || color == C.CRUST || color == C.SURFACE2) StudPanel(ctx.resources.displayMetrics.density, color, minOf(r, 8).toFloat()) else null
    },
    pill = Pill("Build something", R.drawable.ic_stud) { it.openLookPage() },
    page = Page("Building plate", "Pick a brick, tap to drop it. It snaps onto whatever's underneath.") { it.buildPlate() },
    hello = listOf("Morning! The bricks are sorted by colour.", "Afternoon build session.", "Evening. One more layer.", "Late night. Watch your step: bricks everywhere."),
    say = mapOf("HOME_TITLE" to "Snap your card to the phone", "SAVED" to "Saved. Click!", "SAVED_SUB" to "Your notes are snapped onto the card.",
        "WRONG_PASSWORD" to "That piece doesn't fit. Wrong password.", "WIPED" to "Card wiped. Back in the box.", "PINNED" to "Glued down",
        "EMPTY_TITLE" to "An empty baseplate", "EMPTY_SUB" to "Tap + to place the first brick.", "SEARCH_NONE" to "No “%s” in the bin.",
        "SEARCH_HINT" to "Dig through the bin", "ACHIEVEMENT" to "Snap! %s", "SETUP_TITLE" to "Step 1: set up this card",
        "LOCKED_TITLE" to "Still in the box", "SAVE_PREPARING" to "Sorting the bricks…", "SAVE_WRITING" to "Building… keep it still",
        "BACKED_UP" to "Backed up. Spare pieces in the bag.", "BURNED" to "Taken apart. Save to clear it from the card.",
        "ROOM_TIGHT" to "Running out of bricks: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the instructions again (step 1 of 1)",
        "WIDGET_AWAKE" to "Building", "WIDGET_SLEEPY" to "Back in the box", "WIDGET_HAPPY" to "Click!", "WIDGET_BORED" to "Missing a piece"),
    titles = mapOf("hello" to "Open the Box", "first_save" to "First Brick", "saves_10" to "Small Build", "saves_100" to "Master Builder",
        "night_owl" to "Barefoot at Night", "early_bird" to "Saturday Morning Build", "streak_7" to "Week of Builds", "pet_1" to "Brick Cat",
        "pet_25" to "Display Model", "named" to "Custom Build", "backup" to "Spare Pieces", "wiped" to "Back in the Box", "full" to "Out of Bricks",
        "burned" to "Taken Apart", "perfect" to "Every Stud Lined Up", "themes" to "Every Set", "who" to "Doesn't Fit",
        "adopt" to "Brick Pet", "well_fed" to "Snack Break")
)
