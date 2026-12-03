package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.EditText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/* The Looks themes, part four: the screens for Geode, Coffee Shop, Vaporwave, Garage Rock and Toolpath. */

private fun col(hex: String) = Color.parseColor(hex)
private fun ease(x: Float) = 1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it }

// =================================================================== Geode: the crystal grower

/** A cave floor where crystals grow where you tap. Grown crystals ring when tapped. Kept only while the app is open. */
class CrystalGarden(ctx: Context) : SoundView(ctx) {
    class Crystal(val x: Float, val tall: Float, val lean: Float, val kind: Int) { var age = 0f; var ring = -1f }
    companion object {
        val crystals = mutableListOf<Crystal>()
        const val GROW = 5f
        const val MAX = 24
        val KINDS = arrayOf(arrayOf("#b48cff", "#7a4cff"), arrayOf("#f2f6ff", "#b9c6dd"), arrayOf("#ffd36e", "#d99a2b"),
            arrayOf("#9ef3ff", "#2fb6d6"), arrayOf("#ffc2dc", "#e27aa8"), arrayOf("#8ff0b4", "#2fae69"))
        val NAMES = arrayOf("amethyst", "quartz", "citrine", "aquamarine", "rose quartz", "emerald")
        private val SCALE = intArrayOf(86, 84, 81, 79, 76, 74, 72, 69)
    }
    var onGrown: ((Int) -> Unit)? = null
    var onHarmony: (() -> Unit)? = null
    var onChange: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random()
    private val recent = ArrayDeque<Pair<Float, Crystal>>()
    private val queue = ArrayDeque<Pair<Float, Crystal>>()
    private val bells = HashMap<Int, FloatArray>()

    init { contentDescription = "Crystal cave. Tap the floor to plant a crystal; tap a grown crystal to ring it." }

    private fun note(c: Crystal) = SCALE[((1f - c.tall) / 0.65f * 7).toInt().coerceIn(0, 7)]

    fun plant(fx: Float): Boolean {
        if (crystals.size >= MAX) return false
        crystals.add(Crystal(fx.coerceIn(0.06f, 0.94f), 0.35f + rnd.nextFloat() * 0.65f, (rnd.nextFloat() - 0.5f) * 0.5f, rnd.nextInt(KINDS.size)))
        synth.play(Sounds.pop, 0.5f)
        onChange?.invoke()
        return true
    }

    fun ring(c: Crystal) {
        c.ring = 0f
        val n = note(c)
        synth.play(bells.getOrPut(n) { Sounds.bell(Sounds.midi(n)) }, 0.7f)
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        recent.addLast(t to c)
        while (recent.isNotEmpty() && recent.first().first < t - 1.6f) recent.removeFirst()
        if (recent.map { it.second }.distinct().size >= 3) onHarmony?.invoke()
    }

    fun ringAll() {
        queue.clear()
        crystals.filter { it.age >= GROW }.sortedBy { it.x }.forEachIndexed { i, c -> queue.addLast(t + i * 0.22f to c) }
    }

    fun clear() { crystals.clear(); queue.clear(); onChange?.invoke() }

    override fun tick(s: Float) {
        for (c in crystals) {
            if (c.age < GROW) { c.age += s; if (c.age >= GROW) { synth.play(Sounds.bell(Sounds.midi(note(c) + 12), 0.5f), 0.25f); onGrown?.invoke(crystals.count { it.age >= GROW }); onChange?.invoke() } }
            if (c.ring >= 0f) { c.ring += s / 1.4f; if (c.ring > 1f) c.ring = -1f }
        }
        while (queue.isNotEmpty() && queue.first().first <= t) ring(queue.removeFirst().second)
        invalidate()
    }

    private fun floorY() = height * 0.86f
    private fun tallPx(c: Crystal) = c.tall * height * 0.58f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        if (e.actionMasked != MotionEvent.ACTION_UP) return true
        parent?.requestDisallowInterceptTouchEvent(false)
        val d = resources.displayMetrics.density
        val hit = crystals.lastOrNull { c ->
            val bx = c.x * width; val w = (10 + 12 * c.tall) * d
            c.age >= GROW && e.x in bx - w..bx + w && e.y in floorY() - tallPx(c) - 8 * d..floorY() + 4 * d
        }
        if (hit != null) ring(hit) else if (e.y > height * 0.25f) plant(e.x / width)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#1d1236"), col("#0a0614"), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p); p.shader = null
        // stalactites
        val r = java.util.Random(4)
        p.color = col("#140c26")
        repeat(9) { val x = r.nextFloat() * w; val len = (14 + r.nextFloat() * 30) * d
            path.reset(); path.moveTo(x - 8 * d, 0f); path.lineTo(x, len); path.lineTo(x + 8 * d, 0f); path.close(); canvas.drawPath(path, p) }
        // glints in the walls
        repeat(24) { val x = r.nextFloat() * w; val y = r.nextFloat() * h * 0.8f; val tw = sin(t * 1.5f + it) * 0.5f + 0.5f
            p.color = C.alpha(if (it % 2 == 0) col("#b77cff") else col("#7cf2ff"), 0.15f + tw * 0.35f); canvas.drawCircle(x, y, 1.2f * d, p) }
        // floor
        val fy = floorY()
        p.color = col("#2a1d40")
        path.reset(); path.moveTo(0f, h); path.lineTo(0f, fy)
        var x = 0f; var k = 0
        while (x <= w) { path.lineTo(x, fy + sin(k * 1.7f) * 4 * d); x += 18 * d; k++ }
        path.lineTo(w, h); path.close(); canvas.drawPath(path, p)
        for (c in crystals) drawCrystal(canvas, c, d)
        if (crystals.isEmpty()) {
            p.color = C.alpha(Color.WHITE, 0.45f); p.textSize = 13 * d; p.textAlign = Paint.Align.CENTER
            canvas.drawText("Tap the floor to plant a seed crystal", w / 2, h * 0.5f, p); p.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawCrystal(canvas: Canvas, c: Crystal, d: Float) {
        val g = ease(c.age / GROW)
        val fy = floorY(); val bx = c.x * width
        val hh = tallPx(c) * (0.12f + 0.88f * g)
        val hw = (5 + 7 * c.tall) * d * (0.5f + 0.5f * g)
        val (light, dark) = KINDS[c.kind].map { col(it) }
        canvas.save(); canvas.rotate(c.lean * 25f, bx, fy)
        if (c.ring >= 0f) {
            p.shader = RadialGradient(bx, fy - hh * 0.6f, hh * 0.9f + 1, C.alpha(light, 0.55f * (1f - c.ring)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(bx, fy - hh * 0.6f, hh * 0.9f + 1, p); p.shader = null
        }
        val tipY = fy - hh; val shoulder = fy - hh * 0.8f; val mid = bx - hw * 0.15f
        val ringGlow = if (c.ring >= 0f) (1f - c.ring) * 0.5f else 0f
        p.color = mixC(light, Color.WHITE, ringGlow)
        path.reset(); path.moveTo(bx - hw, fy); path.lineTo(bx - hw, shoulder); path.lineTo(bx, tipY); path.lineTo(mid, shoulder); path.lineTo(mid, fy); path.close(); canvas.drawPath(path, p)
        p.color = mixC(dark, Color.WHITE, ringGlow)
        path.reset(); path.moveTo(mid, fy); path.lineTo(mid, shoulder); path.lineTo(bx, tipY); path.lineTo(bx + hw, shoulder); path.lineTo(bx + hw, fy); path.close(); canvas.drawPath(path, p)
        p.color = C.alpha(Color.WHITE, 0.4f); canvas.drawRect(bx - hw * 0.75f, shoulder + 3 * d, bx - hw * 0.55f, fy - 4 * d, p)
        canvas.restore()
        if (g < 1f) for (k in 0..2) {
            val a = t * 4 + k * 2.1f
            p.color = C.alpha(Color.WHITE, 0.7f); canvas.drawCircle(bx + cos(a) * hw * 1.6f, tipY + sin(a) * 6 * d, 1.3f * d, p)
        }
    }
}

private fun mixC(a: Int, b: Int, f: Float): Int {
    val k = f.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * k).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}

internal fun MainActivity.crystalGrower() {
    val info = caption("")
    val cave = CrystalGarden(this)
    fun refresh() {
        val grown = CrystalGarden.crystals.count { it.age >= CrystalGarden.GROW }
        val kinds = CrystalGarden.crystals.filter { it.age >= CrystalGarden.GROW }.map { CrystalGarden.NAMES[it.kind] }.distinct()
        info.text = if (CrystalGarden.crystals.isEmpty()) "No crystals yet. They grow in about five seconds."
            else "$grown of ${CrystalGarden.crystals.size} grown" + (if (kinds.isNotEmpty()) " · " + kinds.joinToString(", ") else "") +
                (if (CrystalGarden.crystals.size >= CrystalGarden.MAX) " · the cave is full" else "")
    }
    cave.onChange = { refresh() }
    cave.onGrown = { n -> if (n >= 12) achieve("crystal_garden") }
    cave.onHarmony = { achieve("harmonic") }
    content.addView(cave, lin(-1, dp(340)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 10))
    val r = row()
    r.addView(Btn(this, "Plant one", Btn.QUIET).tap { cave.plant(0.1f + Math.random().toFloat() * 0.8f) }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Ring them all", Btn.QUIET).tap { cave.ringAll() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Clear", Btn.QUIET).tap { cave.clear() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 12))
    content.addView(caption("Taller crystals ring lower. Ring three different ones quickly for a chord."), lpm(0, 24))
    refresh()
}

// =================================================================== Coffee Shop: the barista game

object Cafe {
    val ING = listOf("Shot", "Drip", "Hot water", "Milk", "Foam", "Ice", "Cream", "Sugar", "Chocolate")
    private val COLORS = mapOf("Shot" to "#3b1f10", "Drip" to "#6b3a1e", "Hot water" to "#a9744a", "Milk" to "#f1e6d2", "Foam" to "#fffaf0",
        "Ice" to "#d8f1ff", "Cream" to "#e8cfa6", "Sugar" to "#ffffff", "Chocolate" to "#4a2614")
    fun color(i: String) = col(COLORS[i] ?: "#888888")
    class Drink(val name: String, val recipe: Map<String, Int>) {
        fun says() = recipe.entries.joinToString(", ") { (k, v) -> "$v ${k.lowercase()}" }
    }
    val MENU = listOf(
        Drink("Espresso", mapOf("Shot" to 1)), Drink("Doppio", mapOf("Shot" to 2)), Drink("Americano", mapOf("Shot" to 1, "Hot water" to 1)),
        Drink("Latte", mapOf("Shot" to 1, "Milk" to 2)), Drink("Cappuccino", mapOf("Shot" to 1, "Milk" to 1, "Foam" to 1)),
        Drink("Macchiato", mapOf("Shot" to 1, "Foam" to 1)), Drink("Flat white", mapOf("Shot" to 2, "Milk" to 1)),
        Drink("Mocha", mapOf("Shot" to 1, "Chocolate" to 1, "Milk" to 1)), Drink("Hot chocolate", mapOf("Chocolate" to 1, "Milk" to 2)),
        Drink("Iced coffee", mapOf("Drip" to 1, "Ice" to 1, "Cream" to 1)), Drink("Iced latte", mapOf("Shot" to 1, "Milk" to 1, "Ice" to 1)),
        Drink("Black coffee", mapOf("Drip" to 1)), Drink("Regular", mapOf("Drip" to 1, "Cream" to 1, "Sugar" to 1)),
        Drink("Double-double", mapOf("Drip" to 1, "Cream" to 2, "Sugar" to 2)))
    val CUSTOMERS = listOf("Biscuit", "Mittens", "Pepper", "Waffles", "Juniper", "Moss", "Pickles", "Olive", "Toast", "Nugget", "Clementine", "Bean", "Pudding", "Socks")
    var orderNo = 40
    var streak = 0
    var tips = 0
}

/** The mug on the counter: what you've put in so far, layer by layer, steaming if it's hot. */
class CupView(ctx: Context) : SoundView(ctx) {
    val parts = mutableListOf<String>()
    private var out = -1f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val ding by lazy { Sounds.bell(Sounds.midi(88), 1.2f) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun add(i: String): Boolean { if (parts.size >= 8 || out >= 0f) return false; parts.add(i); synth.play(Sounds.pop, 0.35f); invalidate(); return true }
    fun dump() { parts.clear(); invalidate() }
    fun serve(next: () -> Unit) { out = 0f; synth.play(ding, 0.8f); postDelayed({ parts.clear(); out = -1f; next(); invalidate() }, 900) }

    override fun tick(s: Float) { if (out >= 0f) out += s * 1.4f; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        // counter
        p.color = col("#8a5a3b"); canvas.drawRect(0f, h * 0.88f, w, h * 0.88f + 5 * d, p)
        p.color = C.alpha(col("#8a5a3b"), 0.3f); canvas.drawRect(0f, h * 0.88f + 5 * d, w, h, p)
        val slide = if (out >= 0f) ease(out) * w * 0.7f else 0f
        val cw = minOf(w * 0.36f, 130 * d); val cx = w / 2 + slide
        val top = h * 0.2f; val bot = h * 0.88f
        val l = cx - cw / 2; val r = cx + cw / 2
        // handle
        p.style = Paint.Style.STROKE; p.strokeWidth = 7 * d; p.color = col("#e9e2d6")
        canvas.drawArc(r - 20 * d, top + (bot - top) * 0.25f, r + 26 * d, top + (bot - top) * 0.65f, -80f, 160f, false, p)
        p.style = Paint.Style.FILL
        // glass body
        p.color = C.alpha(Color.WHITE, 0.16f); canvas.drawRoundRect(l, top, r, bot, 10 * d, 14 * d, p)
        val inL = l + 5 * d; val inR = r - 5 * d; val inB = bot - 6 * d; val inT = top + 6 * d
        val unit = (inB - inT) / 8f
        var y = inB
        canvas.save(); path.reset(); path.addRoundRect(inL, inT, inR, inB, 6 * d, 10 * d, Path.Direction.CW); canvas.clipPath(path)
        for (i in parts) {
            when (i) {
                "Ice", "Sugar" -> {}
                "Foam" -> { p.color = Cafe.color(i); canvas.drawRect(inL, y - unit, inR, y, p)
                    p.color = col("#f3ead9"); var bx = inL + 6 * d; while (bx < inR) { canvas.drawCircle(bx, y - unit, 5 * d, p); bx += 9 * d } }
                else -> { p.color = Cafe.color(i); canvas.drawRect(inL, y - unit, inR, y, p) }
            }
            if (i != "Ice" && i != "Sugar") y -= unit
        }
        // ice floats in whatever's there; sugar settles at the bottom
        val ice = parts.count { it == "Ice" }; val sugar = parts.count { it == "Sugar" }
        for (k in 0 until ice * 3) {
            val ix = inL + 8 * d + (k * 37 % 70) / 70f * (inR - inL - 26 * d); val iy = maxOf(y, inT + 10 * d) + (k % 3) * 14 * d + 4 * d
            p.color = C.alpha(col("#e8f8ff"), 0.75f); canvas.save(); canvas.rotate(k * 17f, ix + 9 * d, iy + 9 * d)
            canvas.drawRoundRect(ix, iy, ix + 18 * d, iy + 18 * d, 3 * d, 3 * d, p); canvas.restore()
        }
        p.color = Color.WHITE
        for (k in 0 until sugar * 14) canvas.drawCircle(inL + 6 * d + (k * 53 % 97) / 97f * (inR - inL - 12 * d), inB - 3 * d - (k % 4) * 2.5f * d, 1.3f * d, p)
        canvas.restore()
        p.color = C.alpha(Color.WHITE, 0.35f); canvas.drawRect(l + 8 * d, top + 12 * d, l + 12 * d, bot - 16 * d, p)
        // steam
        val hot = parts.any { it == "Shot" || it == "Drip" || it == "Hot water" || it == "Milk" || it == "Chocolate" } && "Ice" !in parts
        if (hot && out < 0f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 2 * d; p.strokeCap = Paint.Cap.ROUND
            for (k in 0..2) {
                val sx = cx - 14 * d + k * 14 * d
                path.reset(); path.moveTo(sx, top - 4 * d)
                for (j in 1..8) path.lineTo(sx + sin(t * 2.5f + j * 0.8f + k) * 4 * d, top - 4 * d - j * 5 * d)
                p.color = C.alpha(Color.WHITE, 0.35f); canvas.drawPath(path, p)
            }
            p.style = Paint.Style.FILL
        }
        if (parts.isEmpty() && out < 0f) {
            p.color = C.TEXT_MUTED; p.textSize = 12 * d; p.textAlign = Paint.Align.CENTER
            canvas.drawText("empty mug", cx, (top + bot) / 2, p); p.textAlign = Paint.Align.LEFT
        }
    }
}

internal fun MainActivity.barista() {
    val ticket = card()
    val no = tv("", 12f, C.TEXT_MUTED, bold = true).apply { typeface = MONO_BOLD }
    val drink = tv("", 24f, C.TEXT, bold = true).apply { typeface = HEAD }
    val who = tv("", 14f, C.SUBTEXT)
    val hint = tv("", 14f, C.GEM)
    ticket.addView(no); ticket.addView(drink, lpm(2, 0)); ticket.addView(who, lpm(2, 0)); ticket.addView(hint, lpm(6, 0))
    content.addView(ticket, lpm(0, 10))
    val cup = CupView(this)
    content.addView(cup, lin(-1, dp(220)).apply { setMargins(0, 0, 0, dp(8)) })
    val status = caption("")
    var order = Cafe.MENU.random()
    var customer = Cafe.CUSTOMERS.random()
    var showRecipe = false
    fun stats() { status.text = "Served: ${Achievements.count(this, "orders")} · Tips today: $${Cafe.tips / 4}.${"%02d".format(Cafe.tips % 4 * 25)} · Streak: ${Cafe.streak}" }
    fun showOrder() {
        Cafe.orderNo++
        no.text = "ORDER #${Cafe.orderNo}"
        drink.text = order.name
        who.text = "for $customer"
        hint.text = if (showRecipe) "A ${order.name.lowercase()} is ${order.says()}." else ""
        hint.visibility = if (showRecipe) android.view.View.VISIBLE else android.view.View.GONE
    }
    fun next() { order = Cafe.MENU.random(); customer = Cafe.CUSTOMERS.random(); showRecipe = false; showOrder() }
    val grid = col()
    Cafe.ING.chunked(3).forEach { rowIng ->
        val r = row()
        rowIng.forEachIndexed { i, ing ->
            val b = Btn(this, ing, Btn.QUIET).tap { if (!cup.add(ing)) status.text = "The mug's full. Dump it or serve it." }
            r.addView(b, lin(0, -2, 1f).apply { if (i < 2) setMargins(0, 0, dp(6), 0) })
        }
        grid.addView(r, lpm(0, 6))
    }
    content.addView(grid, lpm(0, 4))
    val act = row()
    act.addView(Btn(this, "Dump", Btn.QUIET).tap { cup.dump() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    act.addView(Btn(this, "Serve").tap {
        if (cup.parts.isEmpty()) { status.text = "$customer looks at the empty mug. Then at you."; return@tap }
        val made = cup.parts.groupingBy { it }.eachCount()
        if (made == order.recipe) {
            Cafe.streak++; Cafe.tips += 4 + Cafe.streak
            val n = Achievements.bump(this, "orders")
            achieve("barista_1"); if (n >= 10) achieve("barista_10")
            if (order.name == "Double-double") achieve("double_double")
            if (Cafe.streak >= 5) achieve("barista_streak")
            status.text = listOf("$customer loved it.", "Perfect. $customer tipped.", "Order up! $customer's a regular now.", "$customer says it's the best ${order.name.lowercase()} in town.").random()
            cup.serve { next(); stats() }
        } else {
            Cafe.streak = 0
            val missing = order.recipe.mapNotNull { (k, v) -> val have = made[k] ?: 0; if (have < v) "${v - have} ${k.lowercase()}" else null }
            val extra = made.mapNotNull { (k, v) -> val want = order.recipe[k] ?: 0; if (v > want) "${v - want} ${k.lowercase()}" else null }
            status.text = "That's not a ${order.name.lowercase()}." + (if (missing.isNotEmpty()) " Missing: ${missing.joinToString(", ")}." else "") +
                (if (extra.isNotEmpty()) " Too much: ${extra.joinToString(", ")}." else "")
            showRecipe = true; hint.text = "A ${order.name.lowercase()} is ${order.says()}."; hint.visibility = android.view.View.VISIBLE
        }
    }, lin(0, -2, 1f))
    content.addView(act, lpm(4, 8))
    content.addView(status, lpm(0, 16))
    content.addView(label("The menu"), lpm(4, 6))
    content.addView(caption(Cafe.MENU.joinToString("\n") { "${it.name}: ${it.says()}" }), lpm(0, 24))
    showOrder(); stats()
}

// =================================================================== Vaporwave: the mixtape

object Tapes {
    class Track(val name: String, val chords: Array<IntArray>, val bpm: Int, val seed: Int)
    fun wide(s: String) = buildString { for (ch in s) append(when (ch) { ' ' -> '　'; in '!'..'~' -> (ch.code + 0xFEE0).toChar(); else -> ch }) }
    private val FMAJ = arrayOf(intArrayOf(53, 57, 60, 64), intArrayOf(52, 55, 59, 62), intArrayOf(50, 53, 57, 60), intArrayOf(48, 52, 55, 59))
    private val DB = arrayOf(intArrayOf(49, 53, 56, 60), intArrayOf(48, 51, 55, 58), intArrayOf(46, 49, 53, 56), intArrayOf(51, 55, 58, 61))
    private val AM = arrayOf(intArrayOf(57, 60, 64, 67), intArrayOf(53, 57, 60, 64), intArrayOf(55, 59, 62, 65), intArrayOf(52, 56, 59, 62))
    private val EB = arrayOf(intArrayOf(51, 55, 58, 62), intArrayOf(56, 60, 63, 67), intArrayOf(53, 56, 60, 63), intArrayOf(58, 62, 65, 68))
    val TRACKS = listOf(
        Track("Food Court 95", FMAJ, 92, 1), Track("Fountain in the Atrium", DB, 84, 2), Track("Escalator to Nowhere", AM, 96, 3),
        Track("Palm Tree Screensaver", EB, 88, 4), Track("Dial-Up Dreams", FMAJ, 100, 5), Track("Neon Rain on a Tuesday", AM, 80, 6),
        Track("Lost in Housewares", DB, 90, 7), Track("Pager Love", EB, 94, 8))
    val SPEEDS = floatArrayOf(1f, 0.82f, 0.66f)
    val SPEED_NAMES = listOf("Normal", "Slowed", "Slowed + reverb")
    val heard = HashSet<Int>()
}

/** A cassette that really plays: chords, bass, a melody and a soft beat, made in code. */
class Cassette(ctx: Context) : SoundView(ctx) {
    @Volatile var track = 0
    @Volatile var speedIdx = 0
    @Volatile var playing = false
    var onTrack: ((Int) -> Unit)? = null
    private var pos = 0f
    private var spin = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    // sound-thread state
    private var smp = 0L
    private var step = 0
    private var nextStep = 0L
    private val cache = HashMap<Int, FloatArray>()
    init { contentDescription = "Cassette player" }

    private val seq: (FloatArray) -> Unit = { buf ->
        val tr = Tapes.TRACKS[track]; val sp = Tapes.SPEEDS[speedIdx]
        val stepLen = (60.0 / tr.bpm / 2 / sp * Synth.RATE).toLong()
        for (i in buf.indices) {
            if (smp >= nextStep) { trigger(tr, sp, step); step++; nextStep += stepLen }
            smp++
        }
    }

    private fun note(m: Int, sp: Float, len: Float): FloatArray = cache.getOrPut(m * 10 + (sp * 9).toInt() + (if (len > 1f) 100000 else 0)) { Sounds.keys(Sounds.midi(m) * sp, len) }
    private fun bassNote(m: Int, sp: Float): FloatArray = cache.getOrPut(-(m * 10 + (sp * 9).toInt())) { Sounds.bass(Sounds.midi(m) * sp, 0.55f / sp) }

    private fun trigger(tr: Tapes.Track, sp: Float, s: Int) {
        val bar = s / 8; val b = s % 8
        val ch = tr.chords[bar % 4]
        if (b == 0 || b == 3 || b == 6) for (n in ch) synth.play(note(n, sp, 1.8f), if (b == 0) 0.55f else 0.35f)
        if (b == 0 || b == 4) synth.play(bassNote(ch[0] - 12, sp), 0.8f)
        if (b == 3 || b == 7) synth.play(bassNote(ch[0] - 12 + (if (b == 3) 7 else 0), sp), 0.5f)
        if (b == 0 || b == 4) synth.play(Sounds.kick, 0.45f)
        if (b == 2 || b == 6) synth.play(Sounds.snare, 0.22f)
        if (b % 2 == 1) synth.play(Sounds.hat, 0.35f)
        val r = java.util.Random(tr.seed * 1000L + (bar % 8) * 8 + b)
        if (bar % 8 >= 2 && r.nextFloat() < 0.42f) {
            val pent = intArrayOf(0, 2, 4, 7, 9)
            val root = ch[0] + 12
            synth.play(note(root + pent[r.nextInt(5)] + (if (r.nextBoolean()) 12 else 0), sp, 0.9f), 0.4f)
        }
    }

    fun play() {
        playing = true; synth.echo = floatArrayOf(0.22f, 0.4f, 0.58f)[speedIdx]
        smp = 0; step = 0; nextStep = 0
        synth.gen = seq; onTrack?.invoke(track)
    }
    fun pause() { playing = false; synth.gen = null }
    fun pick(i: Int) { track = i; pos = 0f; if (playing) play() else invalidate() }
    fun speed(i: Int) { speedIdx = i; synth.echo = floatArrayOf(0.22f, 0.4f, 0.58f)[i]; if (playing) { synth.gen = null; play() } }
    override fun resumed() { if (playing) synth.gen = seq }

    override fun tick(s: Float) {
        if (playing) {
            pos += s * Tapes.SPEEDS[speedIdx]; spin += s * 2.4f * Tapes.SPEEDS[speedIdx]
            if (pos > 120f) { pos = 0f; track = (track + 1) % Tapes.TRACKS.size; play() }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val cw = minOf(w - 16 * d, 340 * d); val ch = cw * 0.62f
        val l = (w - cw) / 2; val top = (h - ch) / 2 - 8 * d
        p.shader = LinearGradient(l, top, l + cw, top + ch, col("#3a2d5c"), col("#1d1638"), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(l, top, l + cw, top + ch, 10 * d, 10 * d, p); p.shader = null
        // label
        val lt = top + ch * 0.08f; val lb = top + ch * 0.62f
        p.color = col("#f4efe6"); canvas.drawRoundRect(l + cw * 0.06f, lt, l + cw * 0.94f, lb, 5 * d, 5 * d, p)
        p.shader = LinearGradient(l, 0f, l + cw, 0f, intArrayOf(col("#ff71ce"), col("#b967ff"), col("#01cdfe")), null, Shader.TileMode.CLAMP)
        canvas.drawRect(l + cw * 0.06f, lt + ch * 0.08f, l + cw * 0.94f, lt + ch * 0.13f, p); p.shader = null
        txt.color = col("#2a1747"); txt.textSize = 12 * d; txt.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(Tapes.wide(Tapes.TRACKS[track].name).take(18), w / 2, lt + ch * 0.25f, txt)
        txt.textSize = 9 * d; txt.typeface = Typeface.DEFAULT
        canvas.drawText("SIDE ${if (track < 4) "A" else "B"} · ${Tapes.SPEED_NAMES[speedIdx].uppercase()}", w / 2, lt + ch * 0.33f, txt)
        // window and reels
        val wy = lt + ch * 0.36f; val wh = ch * 0.2f
        p.color = col("#1a1426"); canvas.drawRoundRect(l + cw * 0.22f, wy, l + cw * 0.78f, wy + wh, wh / 2, wh / 2, p)
        val prog = pos / 120f
        val rl = l + cw * 0.32f; val rr = l + cw * 0.68f; val ry = wy + wh / 2
        p.color = col("#5a3a2a"); canvas.drawCircle(rl, ry, wh * (0.48f - 0.2f * prog), p); canvas.drawCircle(rr, ry, wh * (0.28f + 0.2f * prog), p)
        for ((x, a) in listOf(rl to spin, rr to spin * 1.3f)) {
            p.color = col("#f4efe6"); canvas.drawCircle(x, ry, wh * 0.22f, p)
            p.color = col("#1a1426")
            for (k in 0..5) { val ang = a + k * PI.toFloat() / 3; canvas.drawCircle(x + cos(ang) * wh * 0.13f, ry + sin(ang) * wh * 0.13f, wh * 0.035f, p) }
        }
        // the bottom bridge, screws
        p.color = col("#2a2147")
        val bt = top + ch * 0.72f
        val bridge = Path().apply { moveTo(l + cw * 0.2f, top + ch); lineTo(l + cw * 0.26f, bt); lineTo(l + cw * 0.74f, bt); lineTo(l + cw * 0.8f, top + ch); close() }
        canvas.drawPath(bridge, p)
        p.color = col("#8a7fb0")
        for ((sx, sy) in listOf(l + 10 * d to top + 10 * d, l + cw - 10 * d to top + 10 * d, l + 10 * d to top + ch - 10 * d, l + cw - 10 * d to top + ch - 10 * d)) canvas.drawCircle(sx, sy, 3 * d, p)
        // counter and level meter
        txt.color = col("#c8bff0"); txt.textSize = 11 * d; txt.typeface = MONO_BOLD
        val sec = pos.toInt()
        canvas.drawText("%d:%02d".format(sec / 60, sec % 60), w / 2, top + ch * 0.9f, txt)
        val lvl = if (playing) synth.peak.coerceIn(0f, 1f) else 0f
        for (k in 0 until 12) {
            p.color = if (k / 12f < lvl) (if (k > 9) col("#ff71ce") else col("#05ffa1")) else C.alpha(Color.WHITE, 0.12f)
            canvas.drawRect(l + cw * 0.3f + k * cw * 0.034f, top + ch + 10 * d, l + cw * 0.3f + k * cw * 0.034f + cw * 0.026f, top + ch + 18 * d, p)
        }
    }
}

internal fun MainActivity.mixtape() {
    val deck = Cassette(this)
    content.addView(deck, lin(-1, dp(250)).apply { setMargins(0, 0, dp(0), dp(6)) })
    val playBtn = Btn(this, if (deck.playing) "Pause" else "Play")
    playBtn.tap { if (deck.playing) { deck.pause(); playBtn.setLabel("Play") } else { deck.play(); playBtn.setLabel("Pause") } }
    content.addView(playBtn, lpm(0, 10))
    val speedBox = android.widget.FrameLayout(this)
    fun speedRow() {
        speedBox.removeAllViews()
        speedBox.addView(chipRow(Tapes.SPEED_NAMES.mapIndexed { i, n -> chip(n, deck.speedIdx == i) {
            deck.speed(i)
            if (i == 2 && deck.playing) achieve("slowed")
            speedRow()
        } }))
    }
    speedRow()
    content.addView(speedBox, lpm(0, 8))
    content.addView(label("Tracklist"), lpm(8, 6))
    deck.onTrack = { i ->
        achieve("mixtape")
        if (deck.speedIdx == 2) achieve("slowed")
        Tapes.heard.add(i); if (Tapes.heard.size >= Tapes.TRACKS.size) achieve("side_b")
    }
    Tapes.TRACKS.forEachIndexed { i, tr ->
        val r = row()
        r.background = ripple(shape(C.SURFACE, T.R_CARD), T.R_CARD)
        r.setPadding(dp(14), dp(10), dp(14), dp(10))
        r.addView(tv("%02d".format(i + 1), 13f, C.TEXT_MUTED).apply { typeface = MONO_BOLD }, lin(dp(32), -2))
        r.addView(tv(Tapes.wide(tr.name), 14f, C.TEXT), lin(0, -2, 1f))
        r.addView(tv(if (i < 4) "A" else "B", 12f, C.GEM, bold = true))
        r.asButton(tr.name)
        r.onTap { deck.pick(i); if (!deck.playing) { deck.play(); playBtn.setLabel("Pause") } }
        content.addView(r, lpm(0, 6))
    }
    content.addView(caption("Every track is made up on the spot from chords and a seed. Turn your media volume up."), lpm(8, 24))
}

// =================================================================== Garage Rock: the jam session

/** Four pads and notes falling toward them. Hit them in time and the crowd gets louder. */
class JamView(ctx: Context) : SoundView(ctx, 16L) {
    var onDone: ((Int, Int, Boolean) -> Unit)? = null
    var onCrowdSurf: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD) }
    private val names = arrayOf("KICK", "SNARE", "HATS", "CHORD")
    private val laneCol = intArrayOf(col("#ff4a3d"), col("#e0b33c"), col("#3cd06a"), col("#4aa8ff"))
    private val bpm = 104f
    private val beat = 60f / bpm
    private val count = 8
    private var times = FloatArray(0)
    private var lanes = IntArray(0)
    private var state = IntArray(0)
    private var start = 0L
    var running = false
        private set
    private var over = false
    private var hype = 0.3f
    private var hits = 0
    private var tight = 0
    private var combo = 0
    private var best = 0
    private var surfed = false
    private val flash = FloatArray(4)
    private var judge = ""
    private var judgeT = 0f
    private val e5 by lazy { Sounds.chord(82.41f) }
    private val a5 by lazy { Sounds.chord(110f) }
    private val bassE by lazy { Sounds.bass(41.2f, 0.4f) }
    private val bassA by lazy { Sounds.bass(55f, 0.4f) }
    // backing, on the sound thread
    private var smp = 0L
    private var lastBeat = -1

    init { contentDescription = "Jam session: four pads, kick, snare, hats and chord. Tap the pad when its note reaches the line." }

    private val backing: (FloatArray) -> Unit = { buf ->
        smp += buf.size
        val b = (smp / (beat * Synth.RATE)).toInt()
        if (b != lastBeat) {
            lastBeat = b
            if (b < count) synth.play(Sounds.hat, if (b % 4 == 0) 0.9f else 0.5f)
            else if (b < count + 64) { val bar = (b - count) / 4; synth.play(if (bar % 2 == 0) bassE else bassA, 0.5f) }
        }
    }

    fun begin() {
        val t0 = mutableListOf<Float>(); val l0 = mutableListOf<Int>()
        fun n(bar: Int, b: Float, lane: Int) { t0.add((count + bar * 4 + b) * beat); l0.add(lane) }
        for (bar in 0 until 16) {
            when {
                bar < 4 -> { n(bar, 0f, 0); n(bar, 2f, 0); n(bar, 1f, 1); n(bar, 3f, 1) }
                bar < 8 -> { n(bar, 0f, 0); n(bar, 2f, 0); n(bar, 1f, 1); n(bar, 3f, 1); for (k in 0..3) n(bar, k + 0.5f, 2) }
                bar < 12 -> { n(bar, 0f, 0); n(bar, 2f, 0); n(bar, 2.5f, 0); n(bar, 1f, 1); n(bar, 3f, 1); n(bar, 0f, 3); n(bar, 2f, 3) }
                bar < 15 -> { n(bar, 0f, 0); n(bar, 2f, 0); n(bar, 1f, 1); n(bar, 3f, 1); for (k in 0..3) n(bar, k + 0.5f, 2); if (bar == 12) n(bar, 0f, 3) }
                else -> { n(bar, 0f, 0); n(bar, 1f, 1); n(bar, 2f, 1); n(bar, 2.5f, 1); n(bar, 3f, 1); n(bar, 3.5f, 1) }
            }
        }
        n(16, 0f, 3); n(16, 0f, 0)
        val order = t0.indices.sortedBy { t0[it] }
        times = FloatArray(order.size) { t0[order[it]] }; lanes = IntArray(order.size) { l0[order[it]] }; state = IntArray(order.size)
        hype = 0.3f; hits = 0; tight = 0; combo = 0; best = 0; surfed = false; over = false; judge = ""
        smp = 0; lastBeat = -1; synth.gen = backing
        start = System.nanoTime(); running = true
    }

    fun stop() { running = false; synth.gen = null }

    private fun now() = (System.nanoTime() - start) / 1e9f

    override fun tick(s: Float) {
        for (i in 0..3) if (flash[i] > 0f) flash[i] -= s * 4
        if (judgeT > 0f) judgeT -= s
        if (running) {
            val tn = now()
            for (i in times.indices) if (state[i] == 0 && tn - times[i] > 0.2f) { state[i] = 2; combo = 0; hype = (hype - 0.05f).coerceAtLeast(0f); judge = "MISS"; judgeT = 0.5f }
            if (tn > times.last() + 1.5f) {
                running = false; over = true; synth.gen = null
                val great = hits >= times.size * 0.9f
                synth.play(Sounds.crash, 0.6f)
                onDone?.invoke(hits, times.size, great)
            }
        }
        invalidate()
    }

    private fun hitLine() = height * 0.76f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val idx = e.actionIndex
                if (e.getY(idx) < height * 0.35f && !running) { performClick(); return true }
                hit((e.getX(idx) / width * 4).toInt().coerceIn(0, 3))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); if (!running) begin(); return true }

    fun hit(lane: Int) {
        flash[lane] = 1f
        synth.play(when (lane) { 0 -> Sounds.kick; 1 -> Sounds.snare; 2 -> Sounds.hat; else -> if (((now() / beat - count) / 4).toInt() % 2 == 0) e5 else a5 },
            when (lane) { 0 -> 1f; 1 -> 0.8f; 2 -> 0.9f; else -> 0.7f })
        if (!running) return
        val tn = now()
        var bi = -1; var bd = 1f
        for (i in times.indices) if (state[i] == 0 && lanes[i] == lane) { val dt = abs(times[i] - tn); if (dt < bd) { bd = dt; bi = i } }
        if (bi >= 0 && bd <= 0.2f) {
            state[bi] = 1; hits++; combo++; best = maxOf(best, combo)
            if (bd <= 0.08f) { tight++; judge = "TIGHT!"; hype += 0.045f } else { judge = "OK"; hype += 0.025f }
            judgeT = 0.5f
            hype = hype.coerceAtMost(1f)
            if (hype >= 1f && !surfed) { surfed = true; onCrowdSurf?.invoke() }
        } else hype = (hype - 0.01f).coerceAtLeast(0f)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#14110d"); canvas.drawRoundRect(0f, 0f, w, h, 12 * d, 12 * d, p)
        // the crowd
        val crowdY = h * 0.2f
        val bounce = 2 * d + hype * 12 * d
        for (k in 0 until 14) {
            val x = (k + 0.5f) * w / 14; val jump = abs(sin(t * (5f + hype * 4) + k * 1.3f)) * bounce
            p.color = mixC(col("#2a241c"), col("#5a4a2c"), hype)
            canvas.drawCircle(x, crowdY - jump, 9 * d, p); canvas.drawRoundRect(x - 10 * d, crowdY + 6 * d - jump, x + 10 * d, crowdY + 40 * d, 6 * d, 6 * d, p)
            if (hype > 0.6f && k % 3 == 0) { p.color = C.alpha(col("#ffd54a"), hype); canvas.drawCircle(x + 9 * d, crowdY - 16 * d - jump, 2.5f * d, p) }
        }
        // hype meter
        p.color = C.alpha(Color.WHITE, 0.1f); canvas.drawRoundRect(12 * d, 10 * d, w - 12 * d, 16 * d, 3 * d, 3 * d, p)
        p.color = if (hype >= 1f) col("#ff4a3d") else col("#e0b33c"); canvas.drawRoundRect(12 * d, 10 * d, 12 * d + (w - 24 * d) * hype, 16 * d, 3 * d, 3 * d, p)
        // lanes
        val top = h * 0.32f; val line = hitLine()
        val lw = w / 4
        for (i in 0..3) {
            p.color = C.alpha(laneCol[i], 0.08f + flash[i].coerceAtLeast(0f) * 0.2f); canvas.drawRect(i * lw + 2 * d, top, (i + 1) * lw - 2 * d, h, p)
        }
        p.color = C.alpha(Color.WHITE, 0.7f); canvas.drawRect(0f, line - 1 * d, w, line + 1 * d, p)
        val tn = if (running) now() else -10f
        val pps = h * 0.55f
        if (running) for (i in times.indices) {
            if (state[i] == 1) continue
            val y = line - (times[i] - tn) * pps
            if (y < top - 10 * d || y > h) continue
            p.color = if (state[i] == 2) C.alpha(laneCol[lanes[i]], 0.25f) else laneCol[lanes[i]]
            canvas.drawRoundRect(lanes[i] * lw + 8 * d, y - 6 * d, (lanes[i] + 1) * lw - 8 * d, y + 6 * d, 6 * d, 6 * d, p)
        }
        // pads
        for (i in 0..3) {
            val f = flash[i].coerceAtLeast(0f)
            p.color = mixC(col("#2a241c"), laneCol[i], 0.35f + f * 0.65f)
            canvas.drawRoundRect(i * lw + 6 * d, line + 10 * d, (i + 1) * lw - 6 * d, h - 8 * d, 8 * d, 8 * d, p)
            txt.color = Color.WHITE; txt.textSize = 12 * d
            canvas.drawText(names[i], (i + 0.5f) * lw, (line + h) / 2 + 6 * d, txt)
        }
        txt.color = Color.WHITE
        if (running) {
            val cin = tn / beat
            if (cin < count) { txt.textSize = 40 * d; canvas.drawText("${(cin.toInt() % 4) + 1}", w / 2, top + 60 * d, txt) }
            if (judgeT > 0f) { txt.textSize = 18 * d; txt.color = if (judge == "MISS") col("#ff4a3d") else col("#ffd54a"); canvas.drawText(judge, w / 2, top + 30 * d, txt) }
            txt.color = C.alpha(Color.WHITE, 0.7f); txt.textSize = 12 * d; canvas.drawText("COMBO $combo", w / 2, top + 14 * d, txt)
        } else {
            txt.textSize = 20 * d
            canvas.drawText(if (over) "${hits} / ${times.size} · ${if (hits >= times.size * 0.9f) "ENCORE!" else "NOT BAD"}" else "TAP UP HERE TO COUNT IN", w / 2, top + 40 * d, txt)
            if (over) { txt.textSize = 12 * d; canvas.drawText("Best combo $best · tight hits $tight · tap here to go again", w / 2, top + 62 * d, txt) }
        }
    }
}

internal fun MainActivity.jamSession() {
    val jam = JamView(this)
    val res = caption("Four bars of count-in, then sixteen to play. 104 bpm.")
    jam.onDone = { hits, total, great ->
        achieve("jam_first")
        if (great) achieve("encore")
        res.text = "Last set: $hits of $total notes" + if (great) ". The crowd wants an encore." else ". Keep practising."
    }
    jam.onCrowdSurf = { achieve("crowd_surf") }
    content.addView(jam, lin(-1, dp(460)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(res, lpm(0, 8))
    val r = row()
    r.addView(Btn(this, "Count in").tap { jam.begin() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    r.addView(Btn(this, "Stop", Btn.QUIET).tap { jam.stop() }, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(caption("You can hit two pads at once. The pads work outside a song too, if you just want to bang on something."), lpm(0, 24))
}

// =================================================================== Toolpath: the G-code sandbox

/** A small G-code reader: G0, G1, G2, G3, G90, G91, G20, G21, G28 and the usual M codes. Nothing leaves the screen. */
object GCode {
    class Move(val pts: FloatArray, val kind: Int, val z: Float, val feed: Float, val line: Int)
    class Result(val moves: List<Move>, val notes: List<String>, val arcs: Boolean, val inch: Boolean, val cuts: Int)
    private val WORD = Regex("([A-Za-z])\\s*([-+]?(?:\\d+\\.?\\d*|\\.\\d+))")

    fun run(src: String): Result {
        val moves = mutableListOf<Move>(); val notes = mutableListOf<String>()
        var absolute = true; var inch = false; var mode = 0; var feed = 600f
        var x = 0f; var y = 0f; var z = 0f; var arcs = false; var cuts = 0
        loop@ for ((n, raw) in src.lines().withIndex()) {
            val ln = n + 1
            val clean = raw.replace(Regex("\\(.*?\\)"), "").substringBefore(';').trim()
            if (clean.isEmpty() || clean == "%") continue
            val words = WORD.findAll(clean).map { it.groupValues[1].uppercase()[0] to it.groupValues[2].toFloat() }.toList()
            if (words.isEmpty()) { notes.add("line $ln: couldn't read “${clean.take(20)}”"); continue }
            val v = HashMap<Char, Float>()
            var home = false
            for ((k, value) in words) when (k) {
                'G' -> when (value.toInt()) {
                    0, 1, 2, 3 -> mode = value.toInt()
                    20 -> inch = true; 21 -> inch = false; 90 -> absolute = true; 91 -> absolute = false; 28 -> home = true
                    4, 17, 54, 94, 40, 49, 80 -> {}
                    else -> notes.add("line $ln: G${value.toInt()} isn't simulated here (skipped)")
                }
                'M' -> when (value.toInt()) { 2, 30 -> break@loop; 0, 1, 3, 4, 5, 6, 7, 8, 9 -> {}; else -> notes.add("line $ln: M${value.toInt()} skipped") }
                'F' -> feed = value.coerceAtLeast(1f)
                'X', 'Y', 'Z', 'I', 'J', 'R' -> v[k] = value
                'N', 'S', 'T', 'P', 'H', 'D' -> {}
                else -> notes.add("line $ln: “$k” isn't a word I know")
            }
            if (home) { moves.add(Move(floatArrayOf(x, y, 0f, 0f), 0, z, feed, ln)); x = 0f; y = 0f; z = 0f; continue }
            if (!v.containsKey('X') && !v.containsKey('Y') && !v.containsKey('Z')) continue
            val nx = v['X']?.let { if (absolute) it else x + it } ?: x
            val ny = v['Y']?.let { if (absolute) it else y + it } ?: y
            val nz = v['Z']?.let { if (absolute) it else z + it } ?: z
            when (mode) {
                2, 3 -> {
                    if (!v.containsKey('I') && !v.containsKey('J')) { notes.add("line $ln: arcs need I and J here (drew a straight line)")
                        moves.add(Move(floatArrayOf(x, y, nx, ny), 1, nz, feed, ln)); cuts++ }
                    else {
                        arcs = true
                        val cx = x + (v['I'] ?: 0f); val cy = y + (v['J'] ?: 0f)
                        val rad = hypot(x - cx, y - cy)
                        val a0 = atan2(y - cy, x - cx); var a1 = atan2(ny - cy, nx - cx)
                        if (mode == 2) { if (a1 >= a0 - 1e-4f) a1 -= 2 * PI.toFloat() } else { if (a1 <= a0 + 1e-4f) a1 += 2 * PI.toFloat() }
                        val sweep = a1 - a0
                        val segs = maxOf(6, (abs(sweep) / (PI.toFloat() / 30)).toInt())
                        val pts = FloatArray((segs + 1) * 2)
                        for (k in 0..segs) { val a = a0 + sweep * k / segs; pts[k * 2] = cx + cos(a) * rad; pts[k * 2 + 1] = cy + sin(a) * rad }
                        pts[segs * 2] = nx; pts[segs * 2 + 1] = ny
                        moves.add(Move(pts, mode, nz, feed, ln)); cuts++
                    }
                }
                else -> { moves.add(Move(floatArrayOf(x, y, nx, ny), mode, nz, feed, ln)); if (mode == 1) cuts++ }
            }
            x = nx; y = ny; z = nz
            if (moves.size >= 4000) { notes.add("stopped at 4,000 moves"); break }
        }
        return Result(moves, notes, arcs, inch, cuts)
    }

    val SAMPLES = linkedMapOf(
        "Square" to "(a 40 mm square)\nG21 G90\nG0 X0 Y0 Z2\nG1 Z-1 F300\nG1 X40 F600\nG1 Y40\nG1 X0\nG1 Y0\nG0 Z5\nM30",
        "Star" to star(),
        "Spiral" to "(half circles that keep getting wider)\nG21 G90\nG0 X0 Y0 Z2\nG1 Z-0.5 F200\nG2 X10 Y0 I5 J0 F500\nG2 X-10 Y0 I-10 J0\nG2 X20 Y0 I15 J0\nG2 X-20 Y0 I-20 J0\nG2 X30 Y0 I25 J0\nG2 X-30 Y0 I-30 J0\nG0 Z5\nM30",
        "Cat" to "(the cat, engraved)\nG21 G90\n(face)\nG0 X20 Y0 Z2\nG1 Z-0.5 F200\nG2 X20 Y0 I-20 J0 F500\nG0 Z2\n(ears)\nG0 X-17.3 Y10\nG1 Z-0.5\nG1 X-14 Y28\nG1 X-4.8 Y19.4\nG0 Z2\nG0 X17.3 Y10\nG1 Z-0.5\nG1 X14 Y28\nG1 X4.8 Y19.4\nG0 Z2\n(eyes)\nG0 X-4 Y5\nG1 Z-0.5\nG2 X-4 Y5 I-3 J0\nG0 Z2\nG0 X10 Y5\nG1 Z-0.5\nG2 X10 Y5 I-3 J0\nG0 Z2\n(nose and mouth)\nG0 X-2 Y-2\nG1 Z-0.5\nG1 X2 Y-2\nG1 X0 Y-4.5\nG1 X-2 Y-2\nG0 Z2\nG0 X0 Y-4.5\nG1 Z-0.5\nG2 X-5 Y-4.5 I-2.5 J0\nG0 Z2\nG0 X0 Y-4.5\nG1 Z-0.5\nG3 X5 Y-4.5 I2.5 J0\nG0 Z2\n(whiskers)\nG0 X-8 Y-4\nG1 Z-0.5\nG1 X-22 Y-2\nG0 Z2\nG0 X-8 Y-7\nG1 Z-0.5\nG1 X-22 Y-9\nG0 Z2\nG0 X8 Y-4\nG1 Z-0.5\nG1 X22 Y-2\nG0 Z2\nG0 X8 Y-7\nG1 Z-0.5\nG1 X22 Y-9\nG0 Z5\nG28\nM30")

    private fun star(): String {
        val sb = StringBuilder("(a five-point star, in relative moves after the first)\nG21 G90\nG0 X0 Y25 Z2\nG1 Z-1 F300\nG91\n")
        var px = 0.0; var py = 25.0
        for (k in 1..5) {
            val a = PI / 2 + k * 4 * PI / 5
            val nx = cos(a) * 25; val ny = sin(a) * 25
            sb.append(String.format(java.util.Locale.US, "G1 X%.3f Y%.3f F600\n", nx - px, ny - py)); px = nx; py = ny
        }
        sb.append("G90\nG0 Z5\nM30")
        return sb.toString()
    }
}

/** Draws a G-code result and runs the tool along it. */
class ToolpathView(ctx: Context) : Ticking(ctx) {
    private var res: GCode.Result? = null
    private var dist = 0f
    private var total = 0f
    var speed = 1f
    var onDone: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = MONO_BOLD }
    private val dash = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    private var minX = 0f; private var minY = 0f; private var maxX = 1f; private var maxY = 1f
    init { contentDescription = "Toolpath preview" }

    private fun len(m: GCode.Move): Float { var l = 0f; var i = 2; while (i < m.pts.size) { l += hypot(m.pts[i] - m.pts[i - 2], m.pts[i + 1] - m.pts[i - 1]); i += 2 }; return l * (if (m.kind == 0) 0.25f else 1f) }

    fun load(r: GCode.Result) {
        res = r; dist = 0f; total = r.moves.sumOf { len(it).toDouble() }.toFloat()
        minX = 0f; minY = 0f; maxX = 0f; maxY = 0f
        for (m in r.moves) { var i = 0; while (i < m.pts.size) { minX = minOf(minX, m.pts[i]); maxX = maxOf(maxX, m.pts[i]); minY = minOf(minY, m.pts[i + 1]); maxY = maxOf(maxY, m.pts[i + 1]); i += 2 } }
        if (maxX - minX < 1f) maxX = minX + 1f; if (maxY - minY < 1f) maxY = minY + 1f
    }

    override fun tick(s: Float) {
        val r = res
        if (r != null && dist < total) { dist += s * speed * maxOf(total / 8f, 30f); if (dist >= total) { dist = total; onDone?.invoke() } }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#0c2a47"); canvas.drawRoundRect(0f, 0f, w, h, 8 * d, 8 * d, p)
        p.color = C.alpha(col("#eaf4ff"), 0.08f); p.strokeWidth = 1f
        var gx = 0f; while (gx < w) { canvas.drawLine(gx, 0f, gx, h, p); gx += 16 * d }
        var gy = 0f; while (gy < h) { canvas.drawLine(0f, gy, w, gy, p); gy += 16 * d }
        val pad = 24 * d
        val sc = minOf((w - pad * 2) / (maxX - minX), (h - pad * 2 - 20 * d) / (maxY - minY))
        val ox = (w - (maxX - minX) * sc) / 2 - minX * sc
        val oy = (h + 20 * d + (maxY - minY) * sc) / 2 + minY * sc
        fun sx(x: Float) = ox + x * sc
        fun sy(y: Float) = oy - y * sc
        // axes at the origin
        p.color = C.alpha(col("#ff6b6b"), 0.7f); p.strokeWidth = 1.5f * d; canvas.drawLine(sx(0f), sy(0f), sx(0f) + 24 * d, sy(0f), p)
        p.color = C.alpha(col("#6bff9a"), 0.7f); canvas.drawLine(sx(0f), sy(0f), sx(0f), sy(0f) - 24 * d, p)
        val r = res ?: run {
            txt.color = C.alpha(Color.WHITE, 0.6f); txt.textSize = 12 * d; canvas.drawText("Press Run to simulate", 12 * d, 22 * d, txt); return
        }
        var left = dist
        var tx = 0f; var ty = 0f; var tz = 0f; var feed = 0f; var lineNo = 0
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        val path = Path()
        for (m in r.moves) {
            if (left <= 0f) break
            val ml = len(m); val f = if (m.kind == 0) 0.25f else 1f
            p.pathEffect = if (m.kind == 0) dash else null
            p.strokeWidth = if (m.kind == 0) 1f * d else 2f * d
            p.color = when { m.kind == 0 -> C.alpha(col("#eaf4ff"), 0.45f); m.z > 0f -> C.alpha(col("#ffd54a"), 0.4f); else -> col("#ffd54a") }
            path.reset(); path.moveTo(sx(m.pts[0]), sy(m.pts[1]))
            var i = 2; var got = 0f
            tx = m.pts[0]; ty = m.pts[1]
            while (i < m.pts.size) {
                val seg = hypot(m.pts[i] - m.pts[i - 2], m.pts[i + 1] - m.pts[i - 1]) * f
                if (got + seg <= left || seg == 0f) { path.lineTo(sx(m.pts[i]), sy(m.pts[i + 1])); tx = m.pts[i]; ty = m.pts[i + 1]; got += seg }
                else { val k = (left - got) / seg; tx = m.pts[i - 2] + (m.pts[i] - m.pts[i - 2]) * k; ty = m.pts[i - 1] + (m.pts[i + 1] - m.pts[i - 1]) * k; path.lineTo(sx(tx), sy(ty)); got = left; break }
                i += 2
            }
            canvas.drawPath(path, p)
            left -= ml; tz = m.z; feed = m.feed; lineNo = m.line
        }
        p.pathEffect = null; p.style = Paint.Style.FILL
        // the tool
        val cx = sx(tx); val cy = sy(ty)
        p.color = C.alpha(col("#ffd54a"), 0.25f); canvas.drawCircle(cx, cy, 9 * d, p)
        p.color = Color.WHITE; canvas.drawCircle(cx, cy, 3 * d, p)
        p.strokeWidth = 1 * d; canvas.drawLine(cx - 12 * d, cy, cx + 12 * d, cy, p); canvas.drawLine(cx, cy - 12 * d, cx, cy + 12 * d, p)
        txt.color = col("#eaf4ff"); txt.textSize = 11 * d
        val u = if (r.inch) "in" else "mm"
        canvas.drawText("X%.3f Y%.3f Z%.3f  F%.0f  N%d  %s".format(tx, ty, tz, feed, lineNo, u), 10 * d, 18 * d, txt)
        if (dist >= total) { txt.color = col("#ffd54a"); canvas.drawText("M30 · program end", 10 * d, h - 10 * d, txt) }
    }
}

object Shop { var program: String? = null }

internal fun MainActivity.gcodeSandbox() {
    val view = ToolpathView(this)
    content.addView(view, lin(-1, dp(300)).apply { setMargins(0, 0, 0, dp(10)) })
    val out = caption("")
    val edit = EditText(this).apply {
        typeface = Typeface.MONOSPACE; textSize = 13f; setTextColor(C.TEXT); setHintTextColor(C.TEXT_MUTED)
        hint = "G1 X10 Y10 F600"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        isSingleLine = false; minLines = 8; maxLines = 16; gravity = Gravity.TOP or Gravity.START
        background = shape(C.CRUST, T.R_CARD, C.HAIRLINE, 1)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        privateInput()
        setText(Shop.program ?: GCode.SAMPLES.getValue("Cat"))
    }
    fun run() {
        val src = edit.text.toString()
        Shop.program = src
        val r = GCode.run(src)
        view.load(r)
        out.text = "${r.moves.size} moves · ${r.cuts} cutting" + (if (r.arcs) " · arcs" else "") + (if (r.inch) " · inches" else " · mm") +
            (if (r.notes.isNotEmpty()) "\n" + r.notes.take(6).joinToString("\n") + (if (r.notes.size > 6) "\n…and ${r.notes.size - 6} more" else "") else "")
        if (r.cuts > 0) achieve("first_program")
        if (r.arcs) achieve("arc_welder")
        if (r.cuts >= 8 && GCode.SAMPLES.values.none { it.trim() == src.trim() }) achieve("own_part")
    }
    val r = row()
    r.addView(Btn(this, "Run").tap { run() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    val feedBtn = Btn(this, "Feed 100%", Btn.QUIET)
    feedBtn.tap { view.speed = when (view.speed) { 1f -> 2f; 2f -> 0.5f; else -> 1f }; feedBtn.setLabel("Feed ${(view.speed * 100).toInt()}%") }
    r.addView(feedBtn, lin(0, -2, 1f))
    content.addView(r, lpm(0, 8))
    content.addView(out, lpm(0, 10))
    content.addView(chipRow(GCode.SAMPLES.keys.map { k -> chip(k) { edit.setText(GCode.SAMPLES.getValue(k)); run() } }), lpm(0, 8))
    content.addView(edit, lpm(0, 8))
    content.addView(caption("Dashed lines are rapids (G0); gold lines are cuts. Comments go in (brackets) or after a semicolon. Your program stays on this screen and is gone when the app closes."), lpm(0, 24))
    run()
}
