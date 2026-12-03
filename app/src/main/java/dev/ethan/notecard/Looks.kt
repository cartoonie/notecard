package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/*
 * A registry for themes that describe themselves instead of being wired in by hand: each Look says
 * what its logo, pins, home-screen hero, meter, background and words are, and the app asks
 * Looks.cur for them. The ten themes from Geode onwards are built this way.
 */

/** A background that can hold still (behind the editor). */
interface Calm { var calm: Boolean }

/** A button under the home-screen greeting (and a row in Settings) that opens something. */
class Pill(val label: String, val icon: Int, val go: (MainActivity) -> Unit)

class Look(
    val logo: Int,
    val pin: Int,
    val saveAch: String,
    val heroDp: Int,
    val hero: (MainActivity) -> View,
    /** Where the cat's eyes sit over the hero; 0 = no eyes (the hero has its own cat). */
    val eyes: Int = 0,
    val eyesW: Int = 110,
    val eyesH: Int = 56,
    val meterDp: Int = 12,
    val meter: (Context, Float, Int) -> View,
    val backdrop: ((Context) -> View)? = null,
    val root: ((Context) -> Drawable)? = null,
    val head: Typeface? = null,
    val tag: Typeface? = null,
    val pill: Pill? = null,
    /** Greetings for morning, afternoon, evening and night. */
    val hello: List<String> = emptyList(),
    /** Replacement words, by the name of the line in Personality.Say. */
    val say: Map<String, String> = emptyMap()
)

object Looks {
    private val all: Map<Int, Look> by lazy { buildLooks() }

    /** The current theme's Look, if it has one. */
    val cur: Look? get() = if (C.style < C.GEODE) null else all[C.style]

    fun say(key: String): String? {
        val l = cur ?: return null
        if (key == "HOME_SUB" && l.hello.size == 4) {
            val h = java.time.LocalTime.now().hour
            return l.hello[when (h) { in 5..10 -> 0; in 11..16 -> 1; in 17..21 -> 2; else -> 3 }]
        }
        return l.say[key]
    }

    /** The hero, with the cat's eyes over it if the Look wants them. */
    fun hero(a: MainActivity, l: Look): View {
        val box = FrameLayout(a)
        box.addView(l.hero(a), FrameLayout.LayoutParams(-1, -1))
        if (l.eyes != 0 && Personality.CAT_EYES) box.addView(a.petEyes(CatEyes.WATCH), FrameLayout.LayoutParams(a.dp(l.eyesW), a.dp(l.eyesH), l.eyes))
        return box
    }
}

/** A row of segments for a storage meter, with an optional label in front. */
class SegMeter(ctx: Context, private val frac: Float, private val on: IntArray, private val off: Int,
               private val n: Int = 16, private val label: String? = null, private val round: Boolean = false) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val h = height.toFloat()
        var x0 = 0f
        if (label != null) {
            txt.textSize = h * 0.8f; txt.color = C.TEXT_MUTED
            canvas.drawText(label, 0f, h * 0.82f, txt)
            x0 = txt.measureText(label) + 6 * d
        }
        val g = 2 * d
        val s = (width - x0 - g * (n - 1)) / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            val x = x0 + i * (s + g)
            p.color = if (i < lit) on[i * on.size / n] else off
            if (round) canvas.drawRoundRect(x, 0f, x + s, h, h / 2, h / 2, p) else canvas.drawRoundRect(x, 0f, x + s, h, d, d, p)
        }
    }
}

private fun c(hex: String) = Color.parseColor(hex)

private fun buildLooks(): Map<Int, Look> = mapOf(
    C.GEODE to Look(
        logo = R.drawable.ic_geocat, pin = R.drawable.ic_shard, saveAch = "geode_save",
        heroDp = 230, hero = { a -> CrystalHero(a).apply { onRing = { a.achieve("resonance") } } },
        eyes = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, eyesW = 120, eyesH = 50,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#7a4cff"), c("#b77cff"), c("#7cf2ff")), c("#2b1d44"), 18) },
        backdrop = { GeodeWall(it) },
        head = Typeface.create("serif", Typeface.BOLD),
        hello = listOf("The crystal hums at dawn. The cat is listening.", "Light bends through the crystal. The cat's all ears.",
            "The shards glow at dusk. Hold up a card.", "Deep night. The crystal sees in the dark."),
        say = mapOf("SAVED" to "Saved. Sealed in amethyst.", "WRONG_PASSWORD" to "The crystal stays dark. That's not this card's password.",
            "WIPED" to "Card wiped. The facets are clear again.", "PINNED" to "Set in crystal", "EMPTY_TITLE" to "An empty geode",
            "SEARCH_NONE" to "No “%s” in the crystal.", "ACHIEVEMENT" to "A facet catches the light · %s")),
    C.COFFEE to Look(
        logo = R.drawable.ic_cupcat, pin = R.drawable.ic_bean, saveAch = "coffee_save",
        heroDp = 230, hero = { a -> LatteHero(a).apply { onArt = { a.achieve("latte_art") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#6b3a1e"), c("#8a4b22"), c("#c98a3a")), c("#e6d8c3"), 12, "CUPS", true) },
        head = Typeface.create("serif", Typeface.BOLD),
        hello = listOf("Morning rush. The cat's on the early shift.", "Afternoon lull. Refill?", "Last call for coffee. The cat's wiping tables.",
            "Graveyard shift. The cat's on its third cup."),
        say = mapOf("HOME_TITLE" to "Tap your card to order", "SAVED" to "Order up! Saved.", "SAVED_SUB" to "Your notes are hot and on the card.",
            "WRONG_PASSWORD" to "That's not the order. Wrong password.", "WIPED" to "Card wiped. Fresh pot.", "PINNED" to "Regulars",
            "EMPTY_TITLE" to "Nothing brewing yet", "SEARCH_NONE" to "No “%s” on the menu.", "ACHIEVEMENT" to "On the house · %s")),
    C.VAPOR to Look(
        logo = R.drawable.ic_vapocat, pin = R.drawable.ic_palm, saveAch = "vapor_save",
        heroDp = 220, hero = { a -> VaporHero(a).apply { onGlitch = { a.achieve("mall_soft") } } },
        eyes = Gravity.CENTER, eyesW = 120, eyesH = 56,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ff71ce"), c("#b967ff"), c("#01cdfe"), c("#05ffa1")), c("#35205f"), 20) },
        backdrop = { SunsetGrid(it) },
        head = Typeface.create("sans-serif-light", Typeface.NORMAL),
        hello = listOf("ｇｏｏｄ ｍｏｒｎｉｎｇ", "ａｆｔｅｒｎｏｏｎ ｖｉｂｅｓ", "ｓｕｎｓｅｔ ｍａｌｌ", "ｌａｔｅ ｎｉｇｈｔ ｍｏｏｄ"),
        say = mapOf("SAVED" to "ｓａｖｅｄ", "SAVED_SUB" to "Your notes are on the card, somewhere in 1995.", "WRONG_PASSWORD" to "ｗｒｏｎｇ ｐａｓｓｗｏｒｄ",
            "WIPED" to "Card wiped. Like an empty food court.", "PINNED" to "ｆａｖｏｕｒｉｔｅｓ", "EMPTY_TITLE" to "ｎｏｔｈｉｎｇ ｈｅｒｅ",
            "SEARCH_NONE" to "No “%s”. Just elevator music.", "ACHIEVEMENT" to "ａｃｈｉｅｖｅｍｅｎｔ · %s")),
    C.GARAGE to Look(
        logo = R.drawable.ic_ampcat, pin = R.drawable.ic_pick, saveAch = "garage_save",
        heroDp = 220, hero = { a -> AmpHero(a).apply { onChord = { a.achieve("power_chord") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#3cd06a"), c("#3cd06a"), c("#e0b33c"), c("#ff4a3d")), c("#30291f"), 20, "VOL") },
        head = Typeface.create("sans-serif-condensed", Typeface.BOLD),
        hello = listOf("Morning glory. The cat's tuning up.", "Say it ain't so: the cat's all ears.", "Don't look back in anger. Hold up a card.",
            "Live forever, or at least till 3 a.m."),
        say = mapOf("SAVED" to "Saved. Live forever.", "WRONG_PASSWORD" to "Say it ain't so: that's not this card's password.",
            "WIPED" to "Card wiped. Undone.", "PINNED" to "Supersonic", "EMPTY_TITLE" to "Nothing here. Don't look back in anger.",
            "SEARCH_NONE" to "No “%s”. Say it ain't so.", "ACHIEVEMENT" to "Encore · %s")),
    C.CNC to Look(
        logo = R.drawable.ic_cnccat, pin = R.drawable.ic_screw, saveAch = "cnc_save",
        heroDp = 230, hero = { a -> CncHero(a).apply { onOverride = { a.achieve("feed_override") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ffd54a")), c("#16426e"), 24, "JOB") },
        root = { Blueprint(it.resources.displayMetrics.density) },
        head = MONO_BOLD, tag = Typeface.MONOSPACE,
        hello = listOf("G28 home. The cat's zeroed.", "Spindle warm. Feed at 100%.", "Last job of the day. Check your offsets.", "M30. Program end. The cat's still up."),
        say = mapOf("HOME_TITLE" to "Load a card to start the job", "SAVED" to "M30: job complete. Saved.", "SAVED_SUB" to "Toolpath written to the card.",
            "WRONG_PASSWORD" to "Alarm: wrong password. Check your work offset.", "WIPED" to "Card wiped. Fresh stock.", "PINNED" to "Fixtured",
            "EMPTY_TITLE" to "No program loaded", "SEARCH_NONE" to "No “%s” in the program.", "ACHIEVEMENT" to "Tolerance met · %s")),
    C.CAMP to Look(
        logo = R.drawable.ic_campcat, pin = R.drawable.ic_pinecone, saveAch = "camp_save",
        heroDp = 230, hero = { a -> FireHero(a).apply { onPoke = { n -> a.achieve("sparks"); if (n >= 10) a.achieve("smore") } } },
        eyes = Gravity.CENTER_HORIZONTAL or Gravity.TOP, eyesW = 100, eyesH = 46,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#8a5a2b"), c("#a86b33")), c("#213027"), 10, "WOOD", true) },
        backdrop = { Forest(it) },
        head = Typeface.create("serif", Typeface.BOLD),
        hello = listOf("Morning at the cabin. Coffee's on the fire.", "Afternoon in the woods. The cat's chasing leaves.", "Campfire's lit. Pull up a log.", "Late around the fire. The cat's telling ghost stories."),
        say = mapOf("SAVED" to "Saved. Another log on the fire.", "WRONG_PASSWORD" to "That's not this card's password. The fire crackles.", "WIPED" to "Card wiped. Just ashes.",
            "PINNED" to "By the fire", "EMPTY_TITLE" to "Nothing by the fire yet", "SEARCH_NONE" to "No “%s” at this campsite.", "ACHIEVEMENT" to "Merit badge · %s")),
    C.ABYSS to Look(
        logo = R.drawable.ic_anglercat, pin = R.drawable.ic_jelly, saveAch = "abyss_save",
        heroDp = 230, hero = { a -> AnglerHero(a).apply { onLure = { a.achieve("lure") } } },
        eyes = Gravity.CENTER, eyesW = 120, eyesH = 56,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#3cf0d0"), c("#2a9df4"), c("#7a5cff")), c("#0e243d"), 20, "DEPTH") },
        backdrop = { MarineSnow(it) },
        hello = listOf("Light doesn't reach down here. The cat doesn't mind.", "Pressure's fine. The cat's all ears.", "Something glows in the deep. It's the cat.", "Abyssal hours. Very quiet."),
        say = mapOf("SAVED" to "Saved. Sealed at depth.", "WRONG_PASSWORD" to "Nothing bites. That's not this card's password.", "WIPED" to "Card wiped. Back to the dark.",
            "PINNED" to "Glowing", "EMPTY_TITLE" to "Nothing down here yet", "SEARCH_NONE" to "Sonar finds no “%s”.", "ACHIEVEMENT" to "Bioluminescent · %s")),
    C.ARCADE to Look(
        logo = R.drawable.ic_arcadecat, pin = R.drawable.ic_coin8, saveAch = "arcade_save",
        heroDp = 230, hero = { a -> ArcadeHero(a).apply { onCoin = { a.openSnake() } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ff3df2"), c("#ffe14a"), c("#3cf0d0")), c("#1c1838"), 16, "CREDITS") },
        head = MONO_BOLD, tag = Typeface.MONOSPACE,
        pill = Pill("Play Snake", R.drawable.ic_sparkle) { it.openSnake() },
        hello = listOf("INSERT COIN", "PLAYER 1, READY", "HIGH SCORE TIME", "ONE MORE GAME"),
        say = mapOf("HOME_TITLE" to "PRESS START (OR TAP A CARD)", "SAVED" to "SAVED! +1,000 PTS", "WRONG_PASSWORD" to "GAME OVER. WRONG PASSWORD. CONTINUE?",
            "WIPED" to "CARD WIPED. HIGH SCORES RESET.", "PINNED" to "HI-SCORES", "EMPTY_TITLE" to "NO NOTES. INSERT COIN.", "SEARCH_NONE" to "NO “%s”. TRY AGAIN?",
            "ACHIEVEMENT" to "BONUS! %s")),
    C.GARDEN to Look(
        logo = R.drawable.ic_plantcat, pin = R.drawable.ic_flower, saveAch = "garden_save",
        heroDp = 230, hero = { a -> PlantHero(a).apply { onWater = { a.achieve("watered")
            if (a.getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("saves", 0) >= 25) a.achieve("full_bloom") } } },
        eyes = Gravity.START or Gravity.BOTTOM, eyesW = 90, eyesH = 40,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#7fb069"), c("#3d7a35"), c("#e98aa0")), c("#dfe8cc"), 14, null, true) },
        backdrop = { Butterflies(it) },
        head = Typeface.create("serif", Typeface.BOLD_ITALIC),
        hello = listOf("Morning dew on the leaves. The cat's in the garden.", "Bees are busy. So is the cat.", "Golden hour in the garden.", "The garden's asleep. The cat isn't."),
        say = mapOf("SAVED" to "Saved. Something just sprouted.", "WRONG_PASSWORD" to "Weeds. That's not this card's password.", "WIPED" to "Card wiped. Freshly tilled.",
            "PINNED" to "In bloom", "EMPTY_TITLE" to "Nothing planted yet", "SEARCH_NONE" to "No “%s” in the garden.", "ACHIEVEMENT" to "Blossomed · %s")),
    C.RAINY to Look(
        logo = R.drawable.ic_raincat, pin = R.drawable.ic_umbrella, saveAch = "rainy_save",
        heroDp = 230, hero = { a -> WindowHero(a).apply { onThunder = { a.achieve("thunder") } } },
        eyes = Gravity.START or Gravity.BOTTOM, eyesW = 80, eyesH = 38,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#5c7aa8"), c("#8fb8ff")), c("#2e3a4d"), 18, "RAIN") },
        backdrop = { Rain(it) },
        hello = listOf("Rainy morning. Tea's steeping.", "Lo-fi rain to write notes to.", "The rain's picking up. Cozy.", "Rain on the window. The cat's dozing."),
        say = mapOf("SAVED" to "Saved. The kettle clicked off.", "WRONG_PASSWORD" to "That's not this card's password. More tea?", "WIPED" to "Card wiped. Washed clean.",
            "PINNED" to "Under the umbrella", "EMPTY_TITLE" to "Nothing yet. Good day for writing.", "SEARCH_NONE" to "No “%s”. Just rain.", "ACHIEVEMENT" to "Cozy · %s"))
)
