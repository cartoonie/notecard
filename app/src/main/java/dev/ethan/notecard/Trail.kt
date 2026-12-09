package dev.ethan.notecard

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/*
 * Ocarina, part two: the road's economy and its records. Glimmers you bank (from the Shrine, the
 * chest, the pond, songs, quests, and a few for using the app), Mossback the travelling tortoise and
 * his cart, the seasons, the bestiary, and the adventure log with its quests and ranks.
 * Only game progress lives here, in the theme's own preferences. Nothing from a card, ever.
 */

private fun argb(v: Long) = v.toInt()
private fun al(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
private fun al(c: Long, a: Float): Int = al(c.toInt(), a)

private val INK = argb(0xFF0A0F0D)
private val GOLD = argb(0xFFE6B84A)
private val GOLD_LT = argb(0xFFFFE9A8)
private val GOLD_DK = argb(0xFF9A7424)
private val TEXT = argb(0xFFF3ECD3)
private val SUBT = argb(0xFFCFC6A6)
private val WHITE = argb(0xFFFFFFFF)
private val GLIM = argb(0xFF5FD38A)
private val WOOD = argb(0xFF8A5A2E)
private val WOOD_DK = argb(0xFF5A3A1E)
private val STEEL = argb(0xFFC9D2DA)

internal fun songPrefs(ctx: Context): SharedPreferences = ctx.getSharedPreferences("looks", Context.MODE_PRIVATE)

/** Today, as a number that changes at midnight (year × 1000 + day of the year). */
internal fun songDay(): Long = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.YEAR) * 1000L + it.get(java.util.Calendar.DAY_OF_YEAR) }

private fun parseSet(s: String?): Set<String> = (s ?: "").split(',').filter { it.isNotEmpty() }.toSet()
private fun parseCounts(s: String?): Map<Int, Int> = (s ?: "").split(',').mapNotNull { e ->
    val kv = e.split('='); val k = kv.getOrNull(0)?.toIntOrNull(); val v = kv.getOrNull(1)?.toIntOrNull()
    if (k != null && v != null) k to v else null
}.toMap()

// =================================================================== seasons

/** The world's season, from the real date (northern hemisphere). */
object Seasons {
    const val WINTER = 0
    const val SPRING = 1
    const val SUMMER = 2
    const val FALL = 3
    val NAMES = listOf("winter", "spring", "summer", "autumn")
    /** Which season a month falls in; [month] counts from 0 for January. */
    fun of(month: Int): Int = when (month) { 11, 0, 1 -> WINTER; 2, 3, 4 -> SPRING; 5, 6, 7 -> SUMMER; else -> FALL }
    fun now(): Int = of(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH))
}

// =================================================================== glimmers

/** The glimmers you've banked. Everything you earn lands here; Mossback takes them. */
object Purse {
    fun get(ctx: Context) = songPrefs(ctx).getInt("song_purse", 0)
    fun earned(ctx: Context) = songPrefs(ctx).getInt("song_earned", 0)

    fun add(ctx: Context, n: Int): Int {
        val v = (get(ctx) + n).coerceIn(0, 999_999)
        songPrefs(ctx).edit().putInt("song_purse", v).putInt("song_earned", earned(ctx) + maxOf(0, n)).apply()
        return v
    }

    fun spend(ctx: Context, n: Int): Boolean {
        val v = get(ctx)
        if (n < 0 || v < n) return false
        songPrefs(ctx).edit().putInt("song_purse", v - n).apply()
        return true
    }

    /** A reward of [n] for [what], at most [cap] times a day. Returns what was given (0 once the day's cap is reached). */
    fun daily(ctx: Context, what: String, n: Int, cap: Int): Int {
        val sp = songPrefs(ctx); val key = "song_day_$what"
        val parts = (sp.getString(key, "") ?: "").split(':')
        val day = songDay()
        val count = if (parts.getOrNull(0)?.toLongOrNull() == day) parts.getOrNull(1)?.toIntOrNull() ?: 0 else 0
        if (count >= cap) return 0
        sp.edit().putString(key, "$day:${count + 1}").apply()
        add(ctx, n)
        return n
    }
}

/** Little counters for things the quests and achievements care about. */
object Tally {
    fun get(ctx: Context, key: String) = songPrefs(ctx).getInt("song_n_$key", 0)
    fun bump(ctx: Context, key: String, by: Int = 1): Int {
        val v = get(ctx, key) + by
        songPrefs(ctx).edit().putInt("song_n_$key", v).apply()
        return v
    }
}

// =================================================================== Mossback's wares

/** Everything Mossback sells: things to wear, gear for the shrine and the pond, and things for camp. */
object Gear {
    const val HAT = 0
    const val SCARF = 1
    const val TOOL = 2
    const val CAMP = 3
    val SLOTS = listOf("hats", "scarves", "gear", "for camp")

    class Item(val key: String, val name: String, val price: Int, val slot: Int, val text: String, val look: Int = 0, val needs: String? = null)

    val ALL = listOf(
        Item("hat_leaf", "Leaf Cap", 20, HAT, "A big leaf. It's a hat now. It decided.", 4),
        Item("hat_straw", "Straw Hat", 30, HAT, "For long walks and longer naps.", 1),
        Item("hat_bucket", "Fishing Hat", 40, HAT, "Comes with a lucky fly. The fly is not lucky.", 5),
        Item("hat_crown", "Paper Crown", 45, HAT, "Royalty, folded.", 3),
        Item("hat_wizard", "Pointy Hat", 60, HAT, "Wearing it doesn't make you a wizard. Probably.", 2),
        Item("hat_horns", "Little Horns", 80, HAT, "Slightly menacing. Mostly adorable.", 6),
        Item("scarf_red", "Red Scarf", 15, SCARF, "Warm, and very easy to spot.", 1),
        Item("scarf_blue", "Blue Scarf", 15, SCARF, "The colour of a cold morning.", 2),
        Item("scarf_moss", "Moss Scarf", 25, SCARF, "Knitted by a tortoise. Very slowly.", 3),
        Item("scarf_stripe", "Striped Scarf", 35, SCARF, "Stripes are faster. Everyone knows that.", 4),
        Item("scarf_gold", "Golden Scarf", 120, SCARF, "Shines like a hero's. Or a very rich cat's.", 5),
        Item("sword", "Keen Sword", 80, TOOL, "Hits harder and reaches further. Turns up in the shrine once you own it, or bring it along."),
        Item("boots", "Quick Boots", 70, TOOL, "You really are faster in these. Turns up in the shrine, or bring them along."),
        Item("shield", "Pot-Lid Shield", 90, TOOL, "Blocks the first hit in every shrine room. Turns up there, or bring it along."),
        Item("lantern", "Lantern", 60, TOOL, "Pushes back the dark in the shrine. Hangs nicely at camp, too."),
        Item("boomerang", "Boomerang", 70, TOOL, "Your spin throws it, and it comes back. Usually. Turns up in the shrine, or bring it along."),
        Item("jar", "Firefly Jar", 110, TOOL, "If you fall in the shrine, the fireflies lift you back up. Once a run."),
        Item("bait", "Bait Pot", 25, TOOL, "Fish bite sooner. Don't ask what's in it."),
        Item("rod_willow", "Willow Rod", 50, TOOL, "Bends instead of snapping. Easier to land a fighter."),
        Item("rod_star", "Starglass Rod", 150, TOOL, "Rare fish notice it. Something very old in the pond might, too.", needs = "rod_willow"),
        Item("banner", "Camp Banner", 40, CAMP, "So everyone knows whose camp this is."),
        Item("tent", "Little Tent", 100, CAMP, "A proper place to sleep at camp."),
        Item("bell", "Goose Bell", 10, CAMP, "A bell for the goose. This is a terrible idea."))

    /** Scarf colours, by look: cream, red, blue, moss, striped (red with cream), gold. */
    val SCARVES = intArrayOf(argb(0xFFEFE2BF), argb(0xFFC8402F), argb(0xFF3F6FB8), argb(0xFF5E8A3A), argb(0xFFC8402F), argb(0xFFE6B84A))

    @Volatile var hat = 0
    @Volatile var scarf = 0
    @Volatile private var owned: Set<String> = emptySet()

    /** Glimmers given back for heart charms, which no longer exist (health is part of the challenge now). 0 once told. */
    @Volatile var refunded = 0

    fun load(ctx: Context) {
        val sp = songPrefs(ctx)
        owned = parseSet(sp.getString("song_gear", ""))
        hat = sp.getInt("song_hat", 0); scarf = sp.getInt("song_scarf", 0)
        val old = mapOf("heart_1" to 50, "heart_2" to 100, "heart_3" to 150).filterKeys { it in owned }
        if (old.isNotEmpty()) {
            owned = owned - old.keys
            save(ctx)
            refunded = old.values.sum()
            Purse.add(ctx, refunded)
        }
    }

    private fun save(ctx: Context) {
        songPrefs(ctx).edit().putString("song_gear", owned.sorted().joinToString(",")).putInt("song_hat", hat).putInt("song_scarf", scarf).apply()
    }

    fun has(key: String) = key in owned
    fun owned(): Set<String> = owned
    fun byKey(key: String) = ALL.firstOrNull { it.key == key }

    /** Why you can't buy it yet (short enough for a button), or null if you can. */
    fun blocker(ctx: Context, it: Item, price: Int): String? = when {
        has(it.key) -> "owned"
        it.needs != null && !has(it.needs) -> "locked"
        Purse.get(ctx) < price -> "need ${price - Purse.get(ctx)} more"
        else -> null
    }

    fun buy(ctx: Context, it: Item, price: Int): Boolean {
        if (blocker(ctx, it, price) != null) return false
        if (!Purse.spend(ctx, price)) return false
        owned = owned + it.key
        if (it.slot == HAT) hat = it.look
        if (it.slot == SCARF) scarf = it.look
        save(ctx)
        return true
    }

    fun worn(it: Item) = (it.slot == HAT && hat == it.look) || (it.slot == SCARF && scarf == it.look)

    fun wear(ctx: Context, it: Item, on: Boolean) {
        if (!has(it.key)) return
        when (it.slot) { HAT -> hat = if (on) it.look else 0; SCARF -> scarf = if (on) it.look else 0; else -> return }
        save(ctx)
    }

    /** Today's special: something you don't own yet, a quarter off. */
    fun special(day: Long = songDay()): Item? {
        val left = ALL.filter { !has(it.key) && (it.needs == null || has(it.needs)) }
        if (left.isEmpty()) return null
        return left[((day * 7919L) % left.size).toInt()]
    }

    fun price(it: Item, day: Long = songDay()) = if (special(day)?.key == it.key) it.price * 3 / 4 else it.price
}

// =================================================================== the bestiary

/** Everything in the shrine, and how many of each you've beaten. */
object Beasts {
    class Beast(val kind: Int, val name: String, val text: String, val boss: Boolean = false)
    val ALL = listOf(
        Beast(0, "Slime", "Hops at you in little bursts. Means well? It does not."),
        Beast(1, "Cave Bat", "Flutters about, then dives. Hard to hit, easy to annoy."),
        Beast(2, "Skeleton Guard", "Raises its sword before it lunges. Watch for that."),
        Beast(3, "Shade", "Lives in the dark rooms and drifts over anything in its way. Slows right down near a lantern."),
        Beast(4, "Snow Puff", "Bounces around the slick rooms like it's having the best day of its life."),
        Beast(5, "Cave Crab", "Scuttles sideways along the flooded caverns, pincers first."),
        Beast(6, "Ember Imp", "Keeps its distance in the forge and throws fire. Rude."),
        Beast(7, "Thornling", "A temple plant that spits seeds four ways at once. Doesn't move. Doesn't need to."),
        Beast(10, "Slime King", "A guardian. Hit it and little slimes split off.", true),
        Beast(11, "Armoured Beetle", "A guardian. Too hard to hurt until it charges into a wall and flips.", true),
        Beast(12, "Stone Totem", "A guardian. Throws orbs with its eye shut; strike while it's open.", true),
        Beast(20, "The Drowned Warden", "Set to guard the water seal. Slams, sinks, and comes up underneath you.", true),
        Beast(21, "The Cinder Smith", "The last smith of the old kingdom. Hit him while his hammer's stuck in the floor.", true),
        Beast(22, "The Thornmother", "Closed tight until you cut her buds. Roots burst up where you stand.", true),
        Beast(23, "Gloamfang", "The wolf beneath the shrine, made of night. Make it crash, then strike.", true))

    fun counts(ctx: Context): Map<Int, Int> = parseCounts(songPrefs(ctx).getString("song_beasts", ""))
    fun add(ctx: Context, kind: Int): Int {
        if (ALL.none { it.kind == kind }) return 0
        val m = counts(ctx).toMutableMap()
        val n = (m[kind] ?: 0) + 1
        m[kind] = n
        songPrefs(ctx).edit().putString("song_beasts", m.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }).apply()
        return n
    }
    fun bosses(ctx: Context) = counts(ctx).filterKeys { k -> ALL.any { it.kind == k && it.boss } }.values.sum()
}

// =================================================================== quests and ranks

/** The adventure log: goals across the whole theme, each worth glimmers once. Ranks come from how many you've done. */
object Quests {
    class Quest(val key: String, val name: String, val text: String, val goal: Int, val reward: Int, val progress: (Context) -> Int)

    val ALL: List<Quest> = listOf(
        Quest("q_chest", "Treasure Hunter", "Open the chest at camp.", 1, 5) { Tally.get(it, "chests") },
        Quest("q_saves", "Keeper of the Journal", "Save notes to your card ten times.", 10, 20) { it.getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("saves", 0) },
        Quest("q_songs3", "Humming Along", "Play three different songs on the ocarina.", 3, 15) { Songs.learned(it).size },
        Quest("q_buy", "A Fine Purchase", "Buy something from Mossback.", 1, 10) { Gear.owned().size },
        Quest("q_hat", "Hat Weather", "Wear a hat.", 1, 10) { if (Gear.hat > 0) 1 else 0 },
        Quest("q_fish1", "First Catch", "Catch anything at the pond.", 1, 10) { Fishlog.total(it) },
        Quest("q_room5", "Into the Deep", "Reach room 5 of the shrine.", 5, 20) { songPrefs(it).getInt("shrine_best", 0) },
        Quest("q_curios", "Pockets Full", "Find ten different curiosities.", 10, 20) { Curios.found(it).size },
        Quest("q_guard", "Guardian Down", "Defeat a guardian in the shrine.", 1, 25) { Beasts.bosses(it) },
        Quest("q_altar", "The Secret Song", "Open a rune altar in the shrine.", 1, 30) { Tally.get(it, "altars") },
        Quest("q_fish5", "Angler", "Catch five different kinds of fish.", 5, 30) { Fishlog.kinds(it) },
        Quest("q_songs", "Songbook", "Play all six songs.", 6, 40) { Songs.learned(it).size },
        Quest("q_beasts", "Field Notes", "Fill every page of the bestiary.", Beasts.ALL.size, 50) { Beasts.counts(it).size },
        Quest("q_room15", "Delver", "Reach the third guardian, deep in the temple.", 15, 60) { songPrefs(it).getInt("shrine_best", 0) },
        Quest("q_elder", "The Pond Elder", "Catch the oldest thing in the pond.", 1, 100) { Fishlog.count(it, Fish.ELDER) },
        Quest("q_wolf", "The Wolf Beneath", "Reach the bottom of the shrine and chain the wolf again.", 1, 150) { Story.wins(it) })

    val RANKS = listOf(0 to "Wanderer", 3 to "Adventurer", 7 to "Hero", 11 to "Champion", 16 to "Legend of the Road")
    fun rank(done: Int): String = RANKS.last { done >= it.first }.second
    fun nextRank(done: Int): Pair<Int, String>? = RANKS.firstOrNull { it.first > done }

    fun claimed(ctx: Context): Set<String> = parseSet(songPrefs(ctx).getString("song_quests", ""))
    fun done(ctx: Context, q: Quest) = q.progress(ctx) >= q.goal
    fun ready(ctx: Context): Int { val c = claimed(ctx); return ALL.count { it.key !in c && done(ctx, it) } }

    /** Claims a finished quest's reward. Returns the reward, or 0 if it wasn't ready. */
    fun claim(ctx: Context, q: Quest): Int {
        val c = claimed(ctx)
        if (q.key in c || !done(ctx, q)) return 0
        songPrefs(ctx).edit().putString("song_quests", (c + q.key).sorted().joinToString(",")).apply()
        Purse.add(ctx, q.reward)
        return q.reward
    }
}

// =================================================================== Mossback

private object Moss {
    /** What Mossback says first when his page is built again (after a sale, say). */
    var next: String? = null
    val LINES = listOf(
        "Wares! Fine wares! Most of them only slightly used.",
        "I walk slowly, but I always arrive.",
        "No refunds. I'm a tortoise, not a bank.",
        "That hat would suit you. Most hats would. You've got the ears for it.",
        "The shell is not for sale. Please stop asking.",
        "I sell to heroes. And to cats. Mostly to cats.",
        "Today's special is special. That's why it's called that.",
        "Glimmers from the shrine, glimmers from the pond. All glimmers spend the same.",
        "I've been walking this road for a hundred and twelve years. Give or take.",
        "Careful with the goose bell. I've seen things.",
        "The pond? Something old lives in it. Older than me, even. Bring a good rod.",
        "Ever played the right song in the shrine? Doors open. Treasure happens.")
    val SOLD = listOf("Pleasure doing business!", "A fine choice. I'd have bought it myself.", "Wear it well. Or use it well. Or both.", "Sold! I'll put it on your tab. Kidding. Already paid.")
    val BROKE = listOf("Ah. A little short. The shrine pays well, I hear.", "Not quite enough glimmers. The pond's full of them. Fish, I mean. Fish that are worth them.")
}

/** Mossback, a travelling tortoise in spectacles, standing up straight. [x],[y] are where his feet meet the ground. */
internal fun drawTortoise(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, talking: Boolean) {
    val sw = 1.3f * u
    canvas.save(); canvas.translate(x, y)
    val skin = argb(0xFF8FA06A); val skinDk = argb(0xFF6A7A4A)
    // the shell, seen past his side: a dome behind everything, with plates and a little moss on top
    path.reset(); path.addOval(-17 * u, -46 * u, 15 * u, -6 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF6A7A3A), sw)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * u; p.color = argb(0xFF4A5A2A)
    canvas.drawLine(-16 * u, -26 * u, 14 * u, -26 * u, p); canvas.drawLine(-6 * u, -45 * u, -8 * u, -7 * u, p); canvas.drawLine(6 * u, -45 * u, 5 * u, -7 * u, p)
    p.style = Paint.Style.FILL; p.color = argb(0xFF7FB85A)
    for ((mx, my) in listOf(-6f to -46f, -1f to -47f, 4f to -46f)) canvas.drawCircle(mx * u, my * u, 2.2f * u, p)
    // legs
    for (s in floatArrayOf(-1f, 1f)) { path.reset(); path.addRoundRect(s * 6 * u - 4 * u, -9 * u, s * 6 * u + 4 * u, 0f, 3 * u, 3 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, skinDk, sw) }
    // the belly plate
    path.reset(); path.addOval(-11 * u, -38 * u, 11 * u, -6 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFE8D8A0), sw)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1 * u; p.color = al(0xFF8A7A4A, 0.7f)
    for (k in 1..3) canvas.drawLine(-9 * u, (-38 + k * 8) * u, 9 * u, (-38 + k * 8) * u, p)
    p.style = Paint.Style.FILL
    // a satchel strap and his walking stick
    p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 2.2f * u; p.color = argb(0xFF6A4A2A)
    canvas.drawLine(-9 * u, -34 * u, 9 * u, -12 * u, p)
    p.strokeWidth = 2.6f * u; p.color = argb(0xFF7A5230); canvas.drawLine(17 * u, -40 * u, 19 * u, 0f, p)
    p.style = Paint.Style.FILL
    // arms: one on the stick, one waving while he talks
    val wave = if (talking) sin(t * 10f) * 4 * u else 0f
    path.reset(); path.moveTo(9 * u, -30 * u); path.lineTo(16 * u, -24 * u)
    p.style = Paint.Style.STROKE; p.strokeWidth = 5 * u; p.color = INK; canvas.drawPath(path, p); p.strokeWidth = 3.2f * u; p.color = skin; canvas.drawPath(path, p)
    path.reset(); path.moveTo(-9 * u, -30 * u); path.lineTo(-16 * u, -36 * u + wave)
    p.color = INK; p.strokeWidth = 5 * u; canvas.drawPath(path, p); p.strokeWidth = 3.2f * u; p.color = skin; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
    // head on a short neck, a knitted cap, round spectacles
    val nod = if (talking) sin(t * 7f) * 1.2f * u else sin(t * 1.5f) * 0.6f * u
    canvas.save(); canvas.translate(0f, -44 * u + nod)
    path.reset(); path.addRoundRect(-4 * u, 0f, 4 * u, 8 * u, 2 * u, 2 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, skin, sw)
    path.reset(); path.addOval(-9 * u, -10 * u, 9 * u, 4 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, skin, sw)
    path.reset(); path.moveTo(-8.5f * u, -5 * u); path.cubicTo(-8 * u, -15 * u, 8 * u, -15 * u, 8.5f * u, -5 * u); path.close(); SongKit.inkedPath(canvas, p, path, argb(0xFFB8402F), sw)
    p.color = argb(0xFFEFE2BF); canvas.drawRect(-8.6f * u, -6.5f * u, 8.6f * u, -4.2f * u, p); canvas.drawCircle(0f, -14 * u, 2.2f * u, p)
    p.color = INK; canvas.drawCircle(-3.5f * u, -1 * u, 1.1f * u, p); canvas.drawCircle(3.5f * u, -1 * u, 1.1f * u, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = 1.1f * u; p.color = GOLD
    canvas.drawCircle(-3.5f * u, -1 * u, 2.8f * u, p); canvas.drawCircle(3.5f * u, -1 * u, 2.8f * u, p); canvas.drawLine(-0.7f * u, -1 * u, 0.7f * u, -1 * u, p)
    p.color = INK; p.strokeWidth = 1 * u
    if (talking && (t * 8f).toInt() % 2 == 0) { p.style = Paint.Style.FILL; canvas.drawOval(-2 * u, 2 * u, 2 * u, 4 * u, p) }
    else canvas.drawArc(-2.5f * u, 0.5f * u, 2.5f * u, 3.5f * u, 20f, 140f, false, p)
    p.style = Paint.Style.FILL
    canvas.restore()
    canvas.restore()
}

/** Mossback's cart: planks, two wheels, a striped awning, pots and bundles, and a lantern on a hook. [x],[y] is the middle of its base. */
internal fun drawCart(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, u: Float, t: Float, night: Boolean) {
    val sw = 1.3f * u
    canvas.save(); canvas.translate(x, y)
    // awning poles and awning
    p.color = WOOD_DK; canvas.drawRect(-27 * u, -58 * u, -25 * u, -22 * u, p); canvas.drawRect(25 * u, -58 * u, 27 * u, -22 * u, p)
    for (k in 0 until 6) {
        val l = -30 * u + k * 10 * u
        path.reset(); path.moveTo(l, -60 * u); path.lineTo(l + 10 * u, -60 * u); path.lineTo(l + 10 * u, -52 * u); path.quadTo(l + 5 * u, -48 * u, l, -52 * u); path.close()
        p.style = Paint.Style.FILL; p.color = if (k % 2 == 0) argb(0xFFB8402F) else argb(0xFFEFE2BF); canvas.drawPath(path, p)
    }
    p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = INK; canvas.drawLine(-30 * u, -60 * u, 30 * u, -60 * u, p); p.style = Paint.Style.FILL
    // goods on top: a pot, a bundle, a rolled rug, a jar
    path.reset(); path.addOval(-22 * u, -36 * u, -10 * u, -22 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFA5683A), sw)
    path.reset(); path.addRoundRect(-8 * u, -32 * u, 6 * u, -22 * u, 3 * u, 3 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF7A9AC8), sw)
    path.reset(); path.addRoundRect(8 * u, -28 * u, 26 * u, -22 * u, 3 * u, 3 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFC8743A), sw)
    path.reset(); path.addRoundRect(12 * u, -38 * u, 19 * u, -28 * u, 2 * u, 2 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, al(0xFFB8E6F2, 0.85f), sw)
    // the box
    path.reset(); path.addRect(-30 * u, -22 * u, 30 * u, -6 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, WOOD, sw)
    p.style = Paint.Style.STROKE; p.strokeWidth = 0.9f * u; p.color = al(WOOD_DK, 0.8f)
    canvas.drawLine(-30 * u, -14 * u, 30 * u, -14 * u, p); for (k in -2..2) canvas.drawLine(k * 12 * u, -22 * u, k * 12 * u, -6 * u, p)
    p.style = Paint.Style.FILL
    // a sign
    p.color = argb(0xFFEFE2BF); canvas.drawRoundRect(-14 * u, -20 * u, 14 * u, -9 * u, 2 * u, 2 * u, p)
    p.color = WOOD_DK; p.textSize = 6.4f * u; p.typeface = Rune.title; p.textAlign = Paint.Align.CENTER; canvas.drawText("WARES", 0f, -12.2f * u, p); p.textAlign = Paint.Align.LEFT
    // wheels
    for (s in floatArrayOf(-1f, 1f)) {
        val wx = s * 20 * u; val wy = -4 * u
        path.reset(); path.addCircle(wx, wy, 8 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, WOOD_DK, sw)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * u; p.color = argb(0xFFB8905A)
        for (k in 0 until 4) { val a = k * PI.toFloat() / 4; canvas.drawLine(wx - cos(a) * 7 * u, wy - sin(a) * 7 * u, wx + cos(a) * 7 * u, wy + sin(a) * 7 * u, p) }
        p.style = Paint.Style.FILL; p.color = GOLD_DK; canvas.drawCircle(wx, wy, 1.6f * u, p)
    }
    // the lantern on its hook
    val lx = 27 * u; val ly = -48 * u
    p.style = Paint.Style.STROKE; p.strokeWidth = 1 * u; p.color = INK; canvas.drawLine(lx, -58 * u, lx, ly - 4 * u, p); p.style = Paint.Style.FILL
    if (night) { p.shader = RadialGradient(lx, ly, 30 * u, intArrayOf(al(0xFFFFD27A, 0.45f + 0.05f * sin(t * 9f)), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(lx, ly, 30 * u, p); p.shader = null }
    path.reset(); path.addRoundRect(lx - 3.5f * u, ly - 4 * u, lx + 3.5f * u, ly + 5 * u, 1.5f * u, 1.5f * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, if (night) argb(0xFFFFE07A) else argb(0xFFF2E6C0), sw * 0.8f)
    canvas.restore()
}

/** Mossback at his cart, at the edge of the road. Tap him to chat. */
class MerchantScene(ctx: Context) : SoundView(ctx, 33L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var bg: Bitmap? = null
    private var bgKey = -1
    private var msg = Moss.LINES[0]; private var msgT = 0f
    private var li = 1

    init {
        isClickable = true
        Moss.next?.let { msg = it; Moss.next = null }
        contentDescription = "Mossback the travelling tortoise, at his cart. Tap to chat. $msg"
    }

    fun say(s: String) { msg = s; msgT = t; contentDescription = s }
    /** A sale: the page is about to be built again, so the next Mossback says it, and the fanfare plays outside the scene. */
    fun sold() { Moss.next = Moss.SOLD.random(); Jingle.coin(context) }
    fun broke() { say(Moss.BROKE.random()) }
    fun next(s: String) { Moss.next = s }

    override fun performClick(): Boolean {
        super.performClick()
        say(Moss.LINES[li % Moss.LINES.size]); li++
        synth.play(SongKit.tone(listOf(0, 2, 3)[li % 3], 0.35f), 0.4f)
        return true
    }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) { performClick(); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }; return true }
    override fun tick(s: Float) { invalidate() }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); bg = null }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        if (w < 60f || h < 60f) return
        val ph = Sky.phase(); val season = Seasons.now()
        if (bg == null || bgKey != ph * 10 + season) { bg = SongKit.land(width, height, d, ph, h * 0.46f, 31L, false, season); bgKey = ph * 10 + season }
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 12 * d, 12 * d, Path.Direction.CW); canvas.clipPath(path)
        canvas.drawBitmap(bg!!, 0f, 0f, null)
        val ground = h - 74 * d
        // a dirt road
        p.color = al(0xFF8A6A42, 0.75f); path.reset(); path.moveTo(0f, ground + 4 * d); path.quadTo(w * 0.5f, ground - 10 * d, w, ground + 2 * d); path.lineTo(w, ground + 22 * d); path.quadTo(w * 0.5f, ground + 8 * d, 0f, ground + 26 * d); path.close(); canvas.drawPath(path, p)
        val night = ph == Sky.NIGHT || ph == Sky.DUSK
        val u = (ground - 20 * d) / 62f
        drawCart(canvas, p, path, w * 0.68f, ground, u * 1.05f, t, night)
        val talking = t - msgT < msg.length / 40f + 0.8f
        drawTortoise(canvas, p, path, w * 0.28f, ground, u * 1.1f, t, talking)
        if (Seasons.now() == Seasons.WINTER) SongKit.snow(canvas, p, w, h, t, d, 40)
        val shown = ((t - msgT) * 45f).toInt()
        SongKit.box(canvas, p, tp, "Mossback: $msg", shown, 10 * d, h - 62 * d, w - 10 * d, h - 10 * d, d, t)
        canvas.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; p.color = GOLD; canvas.drawRoundRect(0.8f * d, 0.8f * d, w - 0.8f * d, h - 0.8f * d, 12 * d, 12 * d, p); p.style = Paint.Style.FILL
    }
}

// =================================================================== little pictures

/** A ware's picture: a hat on a cat's head, a scarf, or the thing itself. */
internal fun drawWare(canvas: Canvas, p: Paint, path: Path, it: Gear.Item, cx: Float, cy: Float, r: Float, t: Float) {
    val sw = maxOf(1f, r * 0.07f)
    val u = r / 14f
    when (it.slot) {
        Gear.HAT -> {
            canvas.save(); canvas.translate(cx, cy + r * 0.3f)
            for (s in floatArrayOf(-1f, 1f)) { path.reset(); path.moveTo(s * 7.5f * u, -3 * u); path.lineTo(s * 8.5f * u, -13 * u); path.lineTo(s * 2 * u, -7.5f * u); path.close(); SongKit.inkedPath(canvas, p, path, argb(0xFFE08A3A), sw) }
            path.reset(); path.addOval(-9 * u, -9 * u, 9 * u, 7 * u, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFE08A3A), sw)
            p.color = INK; canvas.drawOval(-5.5f * u, -4 * u, -2.5f * u, 0f, p); canvas.drawOval(2.5f * u, -4 * u, 5.5f * u, 0f, p)
            SongKit.hatAt(canvas, p, path, it.look, u, sw)
            canvas.restore()
        }
        Gear.SCARF -> {
            val c = Gear.SCARVES[it.look]
            // the two ends, hanging down, then the loop over them
            for ((k, ex) in floatArrayOf(-0.32f, 0.02f).withIndex()) {
                path.reset(); path.moveTo(cx + r * ex, cy); path.lineTo(cx + r * (ex - 0.12f + k * 0.08f), cy + r * 0.85f); path.lineTo(cx + r * (ex + 0.22f + k * 0.06f), cy + r * 0.8f); path.lineTo(cx + r * (ex + 0.28f), cy); path.close()
                SongKit.inkedPath(canvas, p, path, c, sw)
                p.color = al(INK, 0.35f); for (f in 0..2) canvas.drawRect(cx + r * (ex - 0.1f + k * 0.08f + f * 0.1f), cy + r * 0.72f, cx + r * (ex - 0.06f + k * 0.08f + f * 0.1f), cy + r * 0.9f, p)
            }
            path.reset(); path.addOval(cx - r * 0.7f, cy - r * 0.55f, cx + r * 0.7f, cy + r * 0.12f, Path.Direction.CW)
            path.addOval(cx - r * 0.42f, cy - r * 0.42f, cx + r * 0.42f, cy - r * 0.02f, Path.Direction.CCW)
            path.fillType = Path.FillType.EVEN_ODD
            SongKit.inkedPath(canvas, p, path, c, sw); path.fillType = Path.FillType.WINDING
            if (it.look == 4) { p.color = argb(0xFFEFE2BF); for (k in 0..3) { val a = PI.toFloat() * (0.15f + k * 0.23f); canvas.drawCircle(cx + cos(a) * r * 0.56f, cy - r * 0.21f + sin(a) * r * 0.26f, r * 0.07f, p) } }
            if (it.look == 5) for (k in 0..1) SongKit.sparkleAt(canvas, p, path, cx + r * (0.5f - k * 0.9f), cy - r * (0.6f - k * 0.1f), r * 0.18f, GOLD_LT)
        }
        else -> when (it.key) {
            "sword" -> {
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.16f; p.color = STEEL; canvas.drawLine(cx - r * 0.45f, cy + r * 0.45f, cx + r * 0.6f, cy - r * 0.6f, p)
                p.strokeWidth = r * 0.22f; p.color = GOLD_DK; canvas.drawLine(cx - r * 0.55f, cy + r * 0.15f, cx - r * 0.15f, cy + r * 0.55f, p); p.style = Paint.Style.FILL
                SongKit.sparkleAt(canvas, p, path, cx + r * 0.35f, cy - r * 0.35f, r * (0.18f + 0.06f * sin(t * 4f)), WHITE)
            }
            "boots" -> {
                path.reset(); path.moveTo(cx - r * 0.25f, cy - r * 0.6f); path.lineTo(cx + r * 0.2f, cy - r * 0.6f); path.lineTo(cx + r * 0.2f, cy + r * 0.15f); path.lineTo(cx + r * 0.65f, cy + r * 0.3f); path.lineTo(cx + r * 0.65f, cy + r * 0.62f); path.lineTo(cx - r * 0.25f, cy + r * 0.62f); path.close()
                SongKit.inkedPath(canvas, p, path, argb(0xFF8A5A2E), sw)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = al(GOLD_LT, 0.8f)
                for (k in 0..2) canvas.drawLine(cx - r * (0.45f + k * 0.12f), cy - r * 0.3f + k * r * 0.3f, cx - r * (0.8f + k * 0.05f), cy - r * 0.3f + k * r * 0.3f, p); p.style = Paint.Style.FILL
            }
            "shield" -> {
                path.reset(); path.addCircle(cx, cy, r * 0.68f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFA8B0B8), sw)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = argb(0xFF6A727A); canvas.drawCircle(cx, cy, r * 0.48f, p); p.style = Paint.Style.FILL
                path.reset(); path.addCircle(cx, cy, r * 0.14f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF7A5230), sw)
                p.color = al(WHITE, 0.5f); canvas.drawCircle(cx - r * 0.3f, cy - r * 0.3f, r * 0.1f, p)
            }
            "lantern" -> {
                p.shader = RadialGradient(cx, cy + r * 0.1f, r, intArrayOf(al(0xFFFFD27A, 0.7f), al(0xFFFFB060, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(cx, cy + r * 0.1f, r, p); p.shader = null
                p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.3f; p.color = INK; canvas.drawArc(cx - r * 0.25f, cy - r * 0.85f, cx + r * 0.25f, cy - r * 0.35f, 180f, 180f, false, p); p.style = Paint.Style.FILL
                path.reset(); path.addRoundRect(cx - r * 0.35f, cy - r * 0.5f, cx + r * 0.35f, cy + r * 0.6f, r * 0.1f, r * 0.1f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFFFFE07A), sw)
                p.color = argb(0xFF3A2A18); canvas.drawRect(cx - r * 0.42f, cy - r * 0.6f, cx + r * 0.42f, cy - r * 0.45f, p); canvas.drawRect(cx - r * 0.42f, cy + r * 0.55f, cx + r * 0.42f, cy + r * 0.7f, p)
            }
            "bait" -> {
                path.reset(); path.moveTo(cx - r * 0.5f, cy - r * 0.35f); path.lineTo(cx + r * 0.5f, cy - r * 0.35f); path.lineTo(cx + r * 0.38f, cy + r * 0.6f); path.lineTo(cx - r * 0.38f, cy + r * 0.6f); path.close(); SongKit.inkedPath(canvas, p, path, argb(0xFFA5683A), sw)
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.1f; p.color = argb(0xFFE88AA0)
                for (k in 0..1) { path.reset(); val bx = cx - r * 0.15f + k * r * 0.3f; path.moveTo(bx, cy - r * 0.35f); path.quadTo(bx + r * 0.15f, cy - r * 0.7f + sin(t * 5f + k) * r * 0.08f, bx - r * 0.05f, cy - r * 0.85f); canvas.drawPath(path, p) }
                p.style = Paint.Style.FILL
            }
            "rod_willow", "rod_star" -> {
                val star = it.key == "rod_star"
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.1f; p.color = if (star) argb(0xFF9FD0FF) else argb(0xFF8A6A3A)
                path.reset(); path.moveTo(cx - r * 0.6f, cy + r * 0.65f); path.quadTo(cx + r * 0.1f, cy - r * 0.2f, cx + r * 0.55f, cy - r * 0.7f); canvas.drawPath(path, p)
                p.strokeWidth = sw * 0.6f; p.color = al(WHITE, 0.7f); canvas.drawLine(cx + r * 0.55f, cy - r * 0.7f, cx + r * 0.55f, cy + r * 0.25f, p); p.style = Paint.Style.FILL
                p.color = argb(0xFFE8455A); canvas.drawCircle(cx + r * 0.55f, cy + r * 0.3f, r * 0.1f, p); p.color = WHITE; canvas.drawCircle(cx + r * 0.55f, cy + r * 0.38f, r * 0.08f, p)
                if (star) for (k in 0..2) SongKit.sparkleAt(canvas, p, path, cx - r * 0.3f + k * r * 0.35f, cy - r * (0.1f + (k % 2) * 0.35f), r * (0.12f + 0.04f * sin(t * 3f + k)), GOLD_LT)
            }
            "tent" -> {
                path.reset(); path.moveTo(cx - r * 0.75f, cy + r * 0.55f); path.lineTo(cx, cy - r * 0.65f); path.lineTo(cx + r * 0.75f, cy + r * 0.55f); path.close(); SongKit.inkedPath(canvas, p, path, argb(0xFFD8C48A), sw)
                path.reset(); path.moveTo(cx - r * 0.18f, cy + r * 0.55f); path.lineTo(cx, cy - r * 0.1f); path.lineTo(cx + r * 0.18f, cy + r * 0.55f); path.close(); SongKit.inkedPath(canvas, p, path, argb(0xFF5A4A2A), sw)
                p.color = argb(0xFFB8402F); canvas.drawRect(cx - r * 0.02f, cy - r * 0.9f, cx + r * 0.02f, cy - r * 0.6f, p); path.reset(); path.moveTo(cx, cy - r * 0.9f); path.lineTo(cx + r * 0.25f, cy - r * 0.82f); path.lineTo(cx, cy - r * 0.74f); path.close(); canvas.drawPath(path, p)
            }
            "banner" -> {
                p.color = WOOD_DK; canvas.drawRect(cx - r * 0.45f, cy - r * 0.8f, cx - r * 0.35f, cy + r * 0.75f, p)
                val wv = sin(t * 4f) * r * 0.06f
                path.reset(); path.moveTo(cx - r * 0.35f, cy - r * 0.75f); path.quadTo(cx + r * 0.1f, cy - r * 0.8f + wv, cx + r * 0.6f, cy - r * 0.7f); path.lineTo(cx + r * 0.35f, cy - r * 0.35f); path.lineTo(cx + r * 0.6f, cy); path.quadTo(cx + r * 0.1f, cy + wv, cx - r * 0.35f, cy - r * 0.05f); path.close()
                SongKit.inkedPath(canvas, p, path, argb(0xFFB8402F), sw)
                SongKit.gemAt(canvas, p, path, cx + r * 0.05f, cy - r * 0.38f, r * 0.16f, GOLD)
            }
            "bell" -> {
                path.reset(); path.moveTo(cx - r * 0.5f, cy + r * 0.4f); path.quadTo(cx - r * 0.45f, cy - r * 0.6f, cx, cy - r * 0.6f); path.quadTo(cx + r * 0.45f, cy - r * 0.6f, cx + r * 0.5f, cy + r * 0.4f); path.close(); SongKit.inkedPath(canvas, p, path, GOLD, sw)
                p.color = INK; canvas.drawCircle(cx, cy + r * 0.52f, r * 0.12f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = sw; p.color = GOLD_DK; canvas.drawCircle(cx, cy - r * 0.72f, r * 0.12f, p); p.style = Paint.Style.FILL
            }
            else -> drawRelic(canvas, p, path, it.key, cx, cy, r, t)
        }
    }
}

/** A ware's picture, in a dark round frame. */
class WareIcon(ctx: Context, private val item: Gear.Item) : Ticking(ctx, 66L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = minOf(w, h) / 2
        p.color = argb(0xFF0A1310); canvas.drawCircle(w / 2, h / 2, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(GOLD, 0.6f); canvas.drawCircle(w / 2, h / 2, r - 1 * d, p); p.style = Paint.Style.FILL
        canvas.save(); path.reset(); path.addCircle(w / 2, h / 2, r - 1.5f * d, Path.Direction.CW); canvas.clipPath(path)
        drawWare(canvas, p, path, item, w / 2, h / 2, r * 0.72f, t)
        canvas.restore()
    }
}

/** Your glimmers and your rank, at a glance. */
class PurseBadge(ctx: Context, private val glim: Int, private val rank: String, private val ready: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init {
        contentDescription = "$glim glimmers. Rank: $rank.${if (ready > 0) " $ready quests ready to claim." else ""}"
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val panel = SongPanel(d, argb(0xFF162720), 14f); panel.setBounds(0, 0, width, height); panel.draw(canvas)
        SongKit.gemAt(canvas, p, path, 22 * d, h / 2, 9 * d, GLIM)
        tp.typeface = Rune.title; tp.textSize = 17 * d; tp.color = TEXT; tp.textAlign = Paint.Align.LEFT
        canvas.drawText("$glim", 38 * d, h / 2 + 6 * d, tp)
        val gw = tp.measureText("$glim")
        tp.typeface = Rune.mid; tp.textSize = 11 * d; tp.color = SUBT; canvas.drawText("glimmers", 42 * d + gw, h / 2 + 5 * d, tp)
        tp.textAlign = Paint.Align.RIGHT; tp.typeface = Rune.title; tp.textSize = 13 * d; tp.color = GOLD
        canvas.drawText(rank, w - 14 * d, h / 2 + (if (ready > 0) -2 * d else 5 * d), tp)
        if (ready > 0) { tp.typeface = Rune.mid; tp.textSize = 10.5f * d; tp.color = GOLD_LT; canvas.drawText(if (ready == 1) "a quest to claim" else "$ready quests to claim", w - 14 * d, h / 2 + 12 * d, tp) }
        tp.textAlign = Paint.Align.LEFT
    }
}

internal fun MainActivity.purseBadge(): View {
    val done = Quests.claimed(this).size
    return PurseBadge(this, Purse.get(this), Quests.rank(done), Quests.ready(this))
}

/** A thin gold progress bar. */
class QuestBar(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val r = h / 2
        p.color = argb(0xFF0A1310); canvas.drawRoundRect(0f, 0f, w, h, r, r, p)
        val f = frac.coerceIn(0f, 1f)
        if (f > 0f) { p.shader = LinearGradient(0f, 0f, w, 0f, GOLD_DK, GOLD_LT, Shader.TileMode.CLAMP); canvas.drawRoundRect(0f, 0f, maxOf(h, w * f), h, r, r, p); p.shader = null }
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = al(GOLD, 0.6f); canvas.drawRoundRect(0.5f, 0.5f, w - 0.5f, h - 0.5f, r, r, p); p.style = Paint.Style.FILL
    }
}

// =================================================================== the pages

private fun MainActivity.goldTitle(t: String, size: Float = 14.5f) = TextView(this).apply { text = t; textSize = size; setTextColor(GOLD); typeface = Rune.title }

/** Mossback's cart: today's special, then everything else by kind. */
internal fun MainActivity.shopPage() {
    val scene = MerchantScene(this)
    content.addView(scene, lin(-1, dp(260)).apply { setMargins(0, 0, 0, dp(12)) })
    content.addView(purseBadge(), lin(-1, dp(52)).apply { setMargins(0, 0, 0, dp(14)) })
    val day = songDay()
    val special = Gear.special(day)
    fun wareCard(it: Gear.Item, wide: Boolean): View {
        val c = card()
        val price = Gear.price(it, day)
        val top = row()
        top.addView(WareIcon(this, it), lin(dp(if (wide) 56 else 46), dp(if (wide) 56 else 46)))
        val names = col()
        names.addView(goldTitle(it.name, if (wide) 16f else 13.5f))
        val owned = Gear.has(it.key)
        val priceText = when {
            owned && Gear.worn(it) -> "wearing"
            owned -> "owned"
            price < it.price -> "$price glimmers (was ${it.price})"
            it.needs != null && !Gear.has(it.needs) -> "$price · after ${Gear.byKey(it.needs)?.name ?: it.needs}"
            else -> "$price glimmers"
        }
        names.addView(TextView(this).apply { text = priceText; textSize = 11.5f; setTextColor(if (owned) SUBT else GLIM); typeface = Rune.mid })
        top.addView(names, lin(0, -2, 1f).apply { setMargins(dp(10), 0, 0, 0) })
        c.addView(top)
        c.addView(tv(it.text, 12f, C.SUBTEXT), lpm(6, 8))
        val b: Btn
        if (owned) {
            if (it.slot == Gear.HAT || it.slot == Gear.SCARF) {
                val on = Gear.worn(it)
                b = Btn(this, if (on) "Take off" else "Wear", Btn.QUIET).tap {
                    Gear.wear(this, it, !on)
                    if (!on && it.slot == Gear.HAT) achieve("song_hat")
                    scene.next(if (!on) "Very dashing. Very you." else "Back to basics. Respectable.")
                    render()
                }
            } else { b = Btn(this, "Owned", Btn.QUIET); b.setOn(false) }
        } else {
            val why = Gear.blocker(this, it, price)
            b = Btn(this, if (why == null) "Buy for $price" else why.replaceFirstChar { ch -> ch.uppercase() }, if (why == null) Btn.PRIMARY else Btn.QUIET)
            if (why == null) b.tap {
                if (Gear.buy(this, it, price)) {
                    achieve("song_shop")
                    if (it.slot == Gear.HAT) achieve("song_hat")
                    scene.sold()
                    snack("${it.name}: yours.")
                    render()
                } else scene.broke()
            } else b.setOn(false)
        }
        c.addView(b, lin(-1, -2))
        c.contentDescription = "${it.name}. $priceText. ${it.text}"
        return c
    }
    if (special != null) {
        content.addView(label("today's special · a quarter off"), lpm(0, 8))
        content.addView(wareCard(special, true), lpm(0, 16))
    }
    for ((slot, name) in Gear.SLOTS.withIndex()) {
        content.addView(label(name), lpm(4, 8))
        val items = Gear.ALL.filter { it.slot == slot && it.key != special?.key }
        var r: LinearLayout? = null
        for ((i, it) in items.withIndex()) {
            if (i % 2 == 0) { r = row(false); content.addView(r, lpm(0, 10)) }
            r!!.addView(wareCard(it, false), lin(0, -1, 1f).apply { setMargins(if (i % 2 == 0) 0 else dp(5), 0, if (i % 2 == 0) dp(5) else 0, 0) })
        }
        // an odd one out keeps its height: the empty half must match the row too
        if (items.size % 2 == 1) r?.addView(View(this), lin(0, -1, 1f).apply { setMargins(dp(5), 0, 0, 0) })
    }
    content.addView(caption("Glimmers come from the shrine, the pond, the chest (once a day), new songs, quests, and a few for opening and saving your card. The special changes every day."), lpm(6, 24))
}

/** A creature's picture for the bestiary, or a dim question mark. */
class BeastPortrait(ctx: Context, private val kind: Int, private val known: Boolean) : Ticking(ctx, 33L) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val art = if (known) Shrine(ctx) else null
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (known) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = minOf(w, h) / 2
        p.shader = RadialGradient(w / 2, h / 2, r, intArrayOf(argb(0xFF2A3A33), argb(0xFF0A1310)), null, Shader.TileMode.CLAMP); canvas.drawCircle(w / 2, h / 2, r, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = al(GOLD, 0.6f); canvas.drawCircle(w / 2, h / 2, r - 1 * d, p); p.style = Paint.Style.FILL
        if (!known || art == null) { p.typeface = Rune.title; p.textSize = h * 0.42f; p.textAlign = Paint.Align.CENTER; p.color = al(SUBT, 0.6f); canvas.drawText("?", w / 2, h * 0.65f, p); p.textAlign = Paint.Align.LEFT; return }
        val big = kind >= 10
        canvas.save(); val clip = Path().apply { addCircle(w / 2, h / 2, r - 1.5f * d, Path.Direction.CW) }; canvas.clipPath(clip)
        art.portrait(canvas, kind, w / 2, h / 2 + (if (big) h * 0.1f else h * 0.06f), if (big) r * 0.6f else r * 1.5f, t)
        canvas.restore()
    }
}

internal fun MainActivity.bestiaryPage() {
    val counts = Beasts.counts(this)
    content.addView(caption("${counts.size} of ${Beasts.ALL.size} pages filled. Beat something in the shrine to learn about it."), lpm(0, 12))
    var r: LinearLayout? = null
    for ((i, b) in Beasts.ALL.withIndex()) {
        if (i % 2 == 0) { r = row(false); content.addView(r, lpm(0, 10)) }
        val n = counts[b.kind] ?: 0
        val known = n > 0
        val c = card()
        c.gravity = Gravity.CENTER_HORIZONTAL
        c.addView(BeastPortrait(this, b.kind, known), lin(dp(84), dp(84)))
        c.addView(TextView(this).apply { text = if (known) b.name else "???"; textSize = 14f; setTextColor(if (known) GOLD else SUBT); typeface = Rune.title; gravity = Gravity.CENTER }, lpm(6, 0))
        c.addView(TextView(this).apply { text = if (known) (if (b.boss) "guardian · beaten $n" else "beaten $n") else "not met yet"; textSize = 11f; setTextColor(if (b.boss && known) argb(0xFFFF8F7F) else SUBT); typeface = Rune.mid; gravity = Gravity.CENTER }, lpm(2, 4))
        if (known) c.addView(tv(b.text, 12f, C.SUBTEXT).apply { gravity = Gravity.CENTER })
        c.contentDescription = if (known) "${b.name}. Beaten $n times. ${b.text}" else "Not met yet."
        r!!.addView(c, lin(0, -1, 1f).apply { setMargins(if (i % 2 == 0) 0 else dp(5), 0, if (i % 2 == 0) dp(5) else 0, 0) })
    }
    content.addView(space(24))
}

internal fun MainActivity.questsPage() {
    val claimed = Quests.claimed(this)
    val done = claimed.size
    val head = card()
    head.addView(TextView(this).apply { text = "rank"; textSize = 11f; setTextColor(SUBT); typeface = Rune.mid; letterSpacing = 0.1f })
    head.addView(goldTitle(Quests.rank(done), 22f))
    val next = Quests.nextRank(done)
    head.addView(QuestBar(this, if (next == null) 1f else done / next.first.toFloat()), lin(-1, dp(8)).apply { setMargins(0, dp(8), 0, dp(6)) })
    head.addView(tv(if (next == null) "Every quest done. The road remembers your name." else "$done of ${Quests.ALL.size} quests done · ${next.first - done} more to become ${next.second}", 12.5f, C.SUBTEXT))
    content.addView(head, lpm(0, 12))
    content.addView(purseBadge(), lin(-1, dp(52)).apply { setMargins(0, 0, 0, dp(14)) })
    // ready ones first, then the rest in order, then what's done
    val order = Quests.ALL.sortedBy { q -> when { q.key in claimed -> 2; Quests.done(this, q) -> 0; else -> 1 } }
    for (q in order) {
        val c = card()
        val prog = q.progress(this).coerceAtMost(q.goal)
        val isDone = q.key in claimed; val ready = !isDone && prog >= q.goal
        val top = row()
        top.addView(goldTitle(q.name, 15f).apply { if (isDone) setTextColor(SUBT) }, lin(0, -2, 1f))
        top.addView(TextView(this).apply { text = if (isDone) "done" else "+${q.reward}"; textSize = 12f; setTextColor(if (isDone) SUBT else GLIM); typeface = Rune.title })
        c.addView(top)
        c.addView(tv(q.text, 12.5f, C.SUBTEXT), lpm(2, 6))
        if (!isDone) {
            c.addView(QuestBar(this, prog / q.goal.toFloat()), lin(-1, dp(6)).apply { setMargins(0, 0, 0, dp(4)) })
            c.addView(TextView(this).apply { text = "$prog / ${q.goal}"; textSize = 10.5f; setTextColor(SUBT); typeface = Rune.mid })
        }
        if (ready) c.addView(Btn(this, "Claim ${q.reward} glimmers", Btn.PRIMARY).tap {
            val got = Quests.claim(this, q)
            if (got > 0) {
                Jingle.quest(this)
                snack("Quest complete: ${q.name}. +$got glimmers.")
                if (Quests.claimed(this).size >= Quests.ALL.size) achieve("song_quests")
                if (Purse.get(this) >= 500) achieve("song_rich")
                render()
            }
        }, lpm(8, 0))
        c.contentDescription = "${q.name}. ${q.text} ${if (isDone) "Done." else "$prog of ${q.goal}. Reward ${q.reward} glimmers."}"
        content.addView(c, lpm(0, 10))
    }
    content.addView(caption("Ranks: ${Quests.RANKS.joinToString(" · ") { it.second }}."), lpm(6, 24))
}

/** The glimmers you get for using the app with this theme on, and the sounds that go with it. */
internal object Rewards {
    fun unlocked(a: MainActivity) {
        Jingle.unlock(a)
        a.achieve("song_unlock")
        val got = Purse.daily(a, "unlock", 3, 1)
        if (got > 0) a.snack("The wisp found $got glimmers by the door.")
    }
    fun saved(a: MainActivity) {
        Jingle.saved(a)
        Purse.daily(a, "save", 1, 5)
        if (Purse.get(a) >= 500) a.achieve("song_rich")
    }
}
