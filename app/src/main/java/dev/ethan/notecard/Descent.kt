package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * Ocarina, part four: the Shrine's story. A wolf made of night was chained under the Shrine with
 * three seals, one in the flooded caverns, one in the burning forge, one in the overgrown temple.
 * The seals are failing. Every run tells the same story; the gear you find along the way is what
 * changes. Dying sends you back to the top. Everything here (names, creatures, lines) is made up.
 */

private fun argb(v: Long) = v.toInt()
private fun al(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
private fun al(c: Long, a: Float): Int = al(c.toInt(), a)

private val INK = argb(0xFF0A0F0D)
private val GOLD = argb(0xFFE6B84A)
private val GOLD_LT = argb(0xFFFFE9A8)
private val WHITE = argb(0xFFFFFFFF)
private val STEEL = argb(0xFFC9D2DA)

// =================================================================== gear you find in a run

/** Gear that turns up during a run and lasts until the run ends. Gear from Mossback's cart joins the pool once you own it. */
object Relics {
    class Relic(val key: String, val name: String, val text: String, val color: Int, val stack: Boolean = false, val cart: Boolean = false)

    val ALL = listOf(
        Relic("whet", "Whetstone", "Your sword hits harder.", argb(0xFF9AA4AC)),
        Relic("wide", "Wide Swing", "Your swing sweeps a wider arc and reaches further.", argb(0xFFC9D2DA)),
        Relic("swift", "Swift Sword", "Swing again sooner.", argb(0xFF8FD8FF)),
        Relic("heart", "Heart Container", "One more heart, filled.", argb(0xFFE8455A), stack = true),
        Relic("magnet", "Glimmer Magnet", "Glimmers and hearts fly to you, and more glimmers drop.", argb(0xFF5FD38A)),
        Relic("thorns", "Thorn Mail", "Whatever hits you gets hit back.", argb(0xFF7A9A4A)),
        Relic("ember", "Ember Charm", "Your spin leaves a ring of fire behind.", argb(0xFFFF8A3A)),
        Relic("frost", "Frost Charm", "Your hits slow things down.", argb(0xFF9FE6FF)),
        Relic("clover", "Four-Leaf Clover", "Hearts drop twice as often.", argb(0xFF5FB84A)),
        Relic("bombs", "Bomb Pots", "Pots you break explode, hurting anything nearby.", argb(0xFFB8743A)),
        Relic("goose", "Brave Goose", "The goose comes along, and bites things for you.", argb(0xFFF4F0E6)),
        Relic("wind", "Second Wind", "Heal half a heart every time you clear a room.", argb(0xFFB8E6C8)),
        Relic("sword", "Keen Sword", "Hits harder and reaches a little further.", argb(0xFFE6E6F0), cart = true),
        Relic("boots", "Quick Boots", "You move faster.", argb(0xFFB8864A), cart = true),
        Relic("shield", "Pot-Lid Shield", "Blocks the first hit in every room.", argb(0xFFA8B0B8), cart = true),
        Relic("lantern", "Lantern", "Pushes back the dark. Shades hate it.", argb(0xFFFFE07A), cart = true),
        Relic("boomerang", "Boomerang", "Your spin throws a boomerang that comes back.", argb(0xFFD8A05A), cart = true),
        Relic("jar", "Firefly Jar", "If you fall, the fireflies lift you back up once, with two hearts.", argb(0xFFFFF2A0), cart = true))

    /** Cart gear you can bring into a run (one piece). */
    val KIT = listOf("sword", "boots", "shield", "lantern", "boomerang", "jar")

    fun get(key: String) = ALL.firstOrNull { it.key == key }

    /** What could turn up now: everything not from the cart, the cart gear you own, and nothing you already carry (except hearts). */
    fun pool(owned: Set<String>, have: List<String>): List<Relic> = ALL.filter { (!it.cart || it.key in owned) && (it.stack || it.key !in have) }

    /** [n] different pieces to choose from. */
    fun offer(r: java.util.Random, owned: Set<String>, have: List<String>, n: Int): List<String> {
        val pool = pool(owned, have).map { it.key }.toMutableList()
        val out = ArrayList<String>()
        while (out.size < n && pool.isNotEmpty()) out.add(pool.removeAt(r.nextInt(pool.size)))
        return out
    }
}

/** A piece of run gear's picture. */
internal fun drawRelic(canvas: Canvas, p: Paint, path: Path, key: String, cx: Float, cy: Float, r: Float, t: Float) {
    val sw = maxOf(1f, r * 0.08f)
    Gear.byKey(key)?.let { if (key in listOf("sword", "boots", "shield", "lantern")) { drawWare(canvas, p, path, it, cx, cy, r, t); return } }
    when (key) {
        "whet" -> {
            path.reset(); path.addRoundRect(cx - r * 0.7f, cy - r * 0.25f, cx + r * 0.7f, cy + r * 0.3f, r * 0.2f, r * 0.2f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF8A949C), sw)
            p.color = al(WHITE, 0.4f); canvas.drawRect(cx - r * 0.55f, cy - r * 0.18f, cx + r * 0.4f, cy - r * 0.08f, p)
            SongKit.sparkleAt(canvas, p, path, cx + r * 0.45f, cy - r * 0.5f, r * (0.2f + 0.05f * sin(t * 5f)), WHITE)
        }
        "wide", "swift" -> {
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.14f; p.color = STEEL
            canvas.drawLine(cx - r * 0.5f, cy + r * 0.5f, cx + r * 0.5f, cy - r * 0.5f, p)
            p.strokeWidth = r * 0.2f; p.color = argb(0xFF9A7424); canvas.drawLine(cx - r * 0.62f, cy + r * 0.22f, cx - r * 0.22f, cy + r * 0.62f, p)
            if (key == "wide") { p.strokeWidth = r * 0.1f; p.color = al(WHITE, 0.6f); canvas.drawArc(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f, 190f, 160f, false, p) }
            else { p.strokeWidth = r * 0.08f; p.color = al(0xFF8FD8FF, 0.8f); for (k in 0..2) canvas.drawLine(cx - r * (0.1f + k * 0.2f), cy - r * (0.75f - k * 0.2f), cx - r * (0.55f + k * 0.2f), cy - r * (0.3f - k * 0.2f), p) }
            p.style = Paint.Style.FILL
        }
        "heart" -> {
            p.style = Paint.Style.STROKE; p.strokeWidth = sw * 1.4f; p.color = GOLD; canvas.drawCircle(cx, cy, r * 0.8f, p); p.style = Paint.Style.FILL
            SongKit.heartAt(canvas, p, path, cx, cy, r * 0.5f, 1f, r / 18f)
        }
        "magnet" -> {
            p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.28f; p.strokeCap = Paint.Cap.BUTT; p.color = argb(0xFFD8453A)
            canvas.drawArc(cx - r * 0.5f, cy - r * 0.6f, cx + r * 0.5f, cy + r * 0.4f, 0f, 180f, false, p)
            p.color = STEEL; canvas.drawLine(cx - r * 0.5f, cy - r * 0.1f, cx - r * 0.5f, cy - r * 0.45f, p); canvas.drawLine(cx + r * 0.5f, cy - r * 0.1f, cx + r * 0.5f, cy - r * 0.45f, p)
            p.style = Paint.Style.FILL; SongKit.gemAt(canvas, p, path, cx, cy - r * 0.62f + sin(t * 4f) * r * 0.08f, r * 0.2f, argb(0xFF5FD38A))
        }
        "thorns" -> {
            path.reset(); path.addCircle(cx, cy, r * 0.5f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF6A8A3A), sw)
            p.color = argb(0xFF4A6A2A)
            for (k in 0 until 8) { val a = k * PI.toFloat() / 4; path.reset(); path.moveTo(cx + cos(a - 0.25f) * r * 0.45f, cy + sin(a - 0.25f) * r * 0.45f); path.lineTo(cx + cos(a) * r * 0.85f, cy + sin(a) * r * 0.85f); path.lineTo(cx + cos(a + 0.25f) * r * 0.45f, cy + sin(a + 0.25f) * r * 0.45f); path.close(); canvas.drawPath(path, p) }
        }
        "ember" -> {
            for ((k, col) in intArrayOf(argb(0xFFFF6A2A), argb(0xFFFFA23A), argb(0xFFFFE07A)).withIndex()) {
                val fh = r * (0.95f - k * 0.25f) * (1f + 0.06f * sin(t * 9f + k)); val fw = r * (0.5f - k * 0.13f)
                path.reset(); path.moveTo(cx - fw, cy + r * 0.55f); path.quadTo(cx - fw, cy, cx, cy + r * 0.55f - fh * 1.3f); path.quadTo(cx + fw, cy, cx + fw, cy + r * 0.55f); path.close(); p.color = col; canvas.drawPath(path, p)
            }
        }
        "frost" -> {
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.12f; p.color = argb(0xFF9FE6FF)
            for (k in 0 until 3) { val a = k * PI.toFloat() / 3 + t * 0.3f; canvas.drawLine(cx - cos(a) * r * 0.75f, cy - sin(a) * r * 0.75f, cx + cos(a) * r * 0.75f, cy + sin(a) * r * 0.75f, p) }
            p.strokeWidth = r * 0.07f
            for (k in 0 until 6) { val a = k * PI.toFloat() / 3 + t * 0.3f; val ex = cx + cos(a) * r * 0.5f; val ey = cy + sin(a) * r * 0.5f
                canvas.drawLine(ex, ey, ex + cos(a + 0.7f) * r * 0.2f, ey + sin(a + 0.7f) * r * 0.2f, p); canvas.drawLine(ex, ey, ex + cos(a - 0.7f) * r * 0.2f, ey + sin(a - 0.7f) * r * 0.2f, p) }
            p.style = Paint.Style.FILL
        }
        "clover" -> {
            p.color = argb(0xFF5FB84A)
            for (k in 0 until 4) { val a = k * PI.toFloat() / 2 + PI.toFloat() / 4; canvas.drawCircle(cx + cos(a) * r * 0.3f, cy - r * 0.1f + sin(a) * r * 0.3f, r * 0.3f, p) }
            p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.1f; p.color = argb(0xFF3F7A3A); canvas.drawLine(cx, cy - r * 0.1f, cx + r * 0.25f, cy + r * 0.75f, p); p.style = Paint.Style.FILL
        }
        "bombs" -> {
            path.reset(); path.addCircle(cx, cy + r * 0.1f, r * 0.55f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, argb(0xFF2A2E36), sw)
            p.color = al(WHITE, 0.35f); canvas.drawCircle(cx - r * 0.2f, cy - r * 0.1f, r * 0.12f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f; p.color = argb(0xFF8A6A3A); canvas.drawLine(cx + r * 0.3f, cy - r * 0.35f, cx + r * 0.5f, cy - r * 0.65f, p); p.style = Paint.Style.FILL
            SongKit.sparkleAt(canvas, p, path, cx + r * 0.55f, cy - r * 0.72f, r * (0.18f + 0.06f * sin(t * 12f)), argb(0xFFFFC060))
        }
        "goose" -> SongKit.gooseAt(canvas, p, path, cx - r * 0.1f, cy + r * 0.55f, r / 14f, t)
        "wind" -> {
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.12f; p.color = argb(0xFFB8E6C8)
            for (k in 0..2) { val rr = r * (0.25f + k * 0.2f); canvas.drawArc(cx - rr, cy - rr, cx + rr, cy + rr, t * 90f + k * 100f, 220f, false, p) }
            p.style = Paint.Style.FILL; SongKit.heartAt(canvas, p, path, cx, cy, r * 0.18f, 1f, r / 30f)
        }
        "boomerang" -> {
            canvas.save(); canvas.rotate(t * 200f, cx, cy)
            path.reset(); path.moveTo(cx - r * 0.7f, cy + r * 0.2f); path.quadTo(cx, cy - r * 0.9f, cx + r * 0.7f, cy + r * 0.2f); path.quadTo(cx, cy - r * 0.4f, cx - r * 0.7f, cy + r * 0.2f); path.close()
            SongKit.inkedPath(canvas, p, path, argb(0xFFD8A05A), sw); canvas.restore()
        }
        "jar" -> {
            path.reset(); path.addRoundRect(cx - r * 0.45f, cy - r * 0.5f, cx + r * 0.45f, cy + r * 0.7f, r * 0.2f, r * 0.2f, Path.Direction.CW); SongKit.inkedPath(canvas, p, path, al(0xFFB8E6F2, 0.55f), sw)
            p.color = argb(0xFF8A5A2E); canvas.drawRect(cx - r * 0.38f, cy - r * 0.72f, cx + r * 0.38f, cy - r * 0.5f, p)
            for (k in 0..3) { val fx = cx + sin(t * 2f + k * 1.7f) * r * 0.25f; val fy = cy + r * 0.1f + cos(t * 1.6f + k * 2.1f) * r * 0.3f
                p.shader = RadialGradient(fx, fy, r * 0.2f, intArrayOf(al(0xFFFFF2A0, 0.9f), al(0xFFFFE07A, 0f)), null, Shader.TileMode.CLAMP); canvas.drawCircle(fx, fy, r * 0.2f, p); p.shader = null }
        }
        else -> SongKit.gemAt(canvas, p, path, cx, cy, r * 0.6f, GOLD_LT)
    }
}

// =================================================================== the story

/** A moment in the story: a line of text and which picture goes with it. */
class Beat(val text: String, val art: Int, val title: String? = null)

object Story {
    const val ART_WOLF = 0
    const val ART_CAMP = 1
    const val ART_SEAL = 2
    const val ART_GOOSE = 3
    const val ART_MOSS = 4
    const val ART_BOSS = 5
    const val ART_DAWN = 6
    const val ART_TITLE = 7

    val CHAPTERS = listOf("The Flooded Caverns", "The Burning Forge", "The Overgrown Temple", "The Wolf Beneath")
    val NUMERALS = listOf("I", "II", "III", "")
    val BOSSES = listOf("The Drowned Warden", "The Cinder Smith", "The Thornmother", "Gloamfang")
    /** The colour of each place: stone, and its seal. */
    val STONE = intArrayOf(argb(0xFF2F4A4E), argb(0xFF4A3028), argb(0xFF34452E), argb(0xFF1C1828))
    val SEAL = intArrayOf(argb(0xFF5FB8FF), argb(0xFFFF8A3A), argb(0xFF7FD65A), argb(0xFFB06AFF))

    fun prologue(first: Boolean): List<Beat> = if (first) listOf(
        Beat("Long ago, the old kingdom chained a wolf made of night beneath this shrine.", ART_WOLF),
        Beat("Three seals held it down: one under the water, one in the fire, one in the roots.", ART_SEAL),
        Beat("Lately the nights at camp run long, and the fire won't stay lit. The seals are failing.", ART_CAMP),
        Beat("Someone has to go down there. The goose has decided it's coming too.", ART_GOOSE),
        Beat("Reach the seals. Reach the bottom. Don't let it wake.", ART_TITLE, "THE WOLF BENEATH"))
    else listOf(
        Beat("The nights are long again, and the fire is low. Down you go. The goose, too.", ART_CAMP),
        Beat("Reach the seals. Reach the bottom. Don't let it wake.", ART_TITLE, "THE WOLF BENEATH"))

    fun chapterIntro(ch: Int): List<Beat> = listOf(when (ch) {
        0 -> Beat("Black water, and something moving under it. The first seal is down here somewhere.", ART_TITLE, "I · THE FLOODED CAVERNS")
        1 -> Beat("Where the old kingdom forged the wolf's chains. The fires were lit to keep the dark out. Some have gone out.", ART_TITLE, "II · THE BURNING FORGE")
        2 -> Beat("Roots from the world above grew down here in the dark, and wrapped themselves around the last seal.", ART_TITLE, "III · THE OVERGROWN TEMPLE")
        else -> Beat("No more seals. Only the dark, and two eyes like embers.", ART_TITLE, "THE WOLF BENEATH")
    })

    fun bossIntro(ch: Int): List<Beat> = listOf(when (ch) {
        0 -> Beat("It was set here to guard the first seal. The wolf's shadow got to it first.", ART_BOSS, "THE DROWNED WARDEN")
        1 -> Beat("The last smith of the old kingdom, still at his anvil. The shadow is holding the hammer now. Strike while it's stuck.", ART_BOSS, "THE CINDER SMITH")
        2 -> Beat("The roots grew wild in the dark and learned to hate the light. Cut her buds and she'll have to open.", ART_BOSS, "THE THORNMOTHER")
        else -> Beat("Older than the kingdom. Made of every night there ever was. Too fast to hit, until it crashes.", ART_WOLF, "GLOAMFANG")
    })

    fun bossDown(ch: Int): List<Beat> = when (ch) {
        0 -> listOf(Beat("The Warden sinks, and the purple leaves its eyes. The water seal shines again.", ART_SEAL), Beat("Far below, something growls. The water shivers.", ART_WOLF))
        1 -> listOf(Beat("The Smith's eyes clear for a moment. \"The chain is only as strong as the one holding it,\" he says.", ART_BOSS), Beat("The forge goes cold, and the fire seal burns bright.", ART_SEAL))
        else -> listOf(Beat("The Thornmother wilts. The root seal cracks anyway.", ART_SEAL), Beat("Below you, a howl. Every torch in the shrine gutters at once. It's awake.", ART_WOLF))
    }

    fun rest(ch: Int): List<Beat> = when (ch) {
        0 -> listOf(Beat("Mossback: Ah. You too? I came down the last time it woke. A hundred years ago. Lost a very good hat.", ART_MOSS), Beat("Mossback: Warm up by the fire. Then buy something. Glimmers, naturally.", ART_MOSS))
        1 -> listOf(Beat("Mossback: That goose has followed you all the way down. I've seen a goose like that once before.", ART_MOSS), Beat("Mossback: ...No. Bad luck to say more. Buy something.", ART_MOSS))
        else -> listOf(Beat("Mossback: This is as far as I go. My legs are old, and the wolf remembers me.", ART_MOSS), Beat("Mossback: It hates two things: light, and loud noises. Keep that goose close.", ART_MOSS))
    }

    fun wolfRage(): List<Beat> = listOf(
        Beat("The dark closes in. Your light shrinks to almost nothing.", ART_WOLF),
        Beat("HONK. The goose charges out of the shadows, wings wide. The dark flinches.", ART_GOOSE))

    fun ending(wins: Int): List<Beat> = listOf(
        Beat("Gloamfang comes apart into a thousand fireflies. They drift up the stairs, toward morning.", ART_DAWN),
        Beat("At camp, the fire burns high again. The goose acts like nothing happened.", ART_CAMP),
        Beat(if (wins <= 1) "The road is quiet. For now. (Mossback has bought himself a new hat.)" else "The wolf is chained again: $wins times now. It never stays down for long.", ART_TITLE, "THE END"))

    fun seenPrologue(ctx: Context) = songPrefs(ctx).getBoolean("song_prologue", false)
    fun markPrologue(ctx: Context) { songPrefs(ctx).edit().putBoolean("song_prologue", true).apply() }
    fun wins(ctx: Context) = songPrefs(ctx).getInt("song_wins", 0)
    fun addWin(ctx: Context): Int { val n = wins(ctx) + 1; songPrefs(ctx).edit().putInt("song_wins", n).apply(); return n }
}

// =================================================================== the run, saved at every room

/** Where a run stands, saved each time you enter a room, so you can leave and come back. Lost when you die. */
object RunSave {
    class Run(val chapter: Int, val step: Int, val hp: Int, val maxHp: Int, val relics: List<String>, val jarUsed: Boolean, val glim: Int, val kills: Int, val entry: Int, val altarUsed: Boolean)

    fun save(ctx: Context, r: Run) {
        songPrefs(ctx).edit().putString("song_run", listOf(r.chapter, r.step, r.hp, r.maxHp, r.relics.joinToString(","), if (r.jarUsed) 1 else 0, r.glim, r.kills, r.entry, if (r.altarUsed) 1 else 0).joinToString("|")).apply()
    }

    fun load(ctx: Context): Run? {
        val a = (songPrefs(ctx).getString("song_run", "") ?: "").split('|')
        if (a.size < 10) return null
        val n = a.map { it.toIntOrNull() }
        val ch = n[0] ?: return null; val st = n[1] ?: return null; val hp = n[2] ?: return null; val mx = n[3] ?: return null
        if (ch !in 0..3 || st !in 0..6 || hp <= 0 || mx < 2) return null
        return Run(ch, st, hp, mx, a[4].split(',').filter { Relics.get(it) != null }, n[5] == 1, n[6] ?: 0, n[7] ?: 0, (n[8] ?: 2).coerceIn(0, 3), n[9] == 1)
    }

    fun clear(ctx: Context) { songPrefs(ctx).edit().remove("song_run").apply() }

    /** A short line about a saved run, for the title screen. */
    fun describe(r: Run): String {
        val place = if (r.step == 6) "the valley" else if (r.chapter >= 3) "the wolf's lair" else "chapter ${Story.NUMERALS[r.chapter]}, " + (if (r.step >= 5) "Mossback's fire" else if (r.step == 4) "the guardian" else "room ${r.step + 1}")
        val hearts = "${r.hp / 2}" + (if (r.hp % 2 == 1) "½" else "")
        return "$place · $hearts hearts · ${r.relics.size} gear"
    }
}
