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
 * what its logo, pins, home-screen hero, drifting scene, panels, meter, background, words,
 * achievement names and its own screen are, and the app asks Looks.cur for them. The ten themes
 * from Geode onwards are built this way. Their drawings and screens live in Looks2.kt to Looks5.kt.
 */

/** A background that can hold still (behind the editor). */
interface Calm { var calm: Boolean }

/** A button under the home-screen greeting (and a row in Settings) that opens something. */
class Pill(val label: String, val icon: Int, val go: (MainActivity) -> Unit)

/** A theme's own screen: a title, a line about it, and whatever it builds below. */
class Page(val title: String, val sub: String, val dyn: (() -> Pair<String, String>)? = null, val build: (MainActivity) -> Unit)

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
    /** Something that drifts across under the greeting and under the notes. */
    val strip: ((MainActivity) -> View)? = null,
    val stripDp: Int = 60,
    /** How panels are framed: (context, colour, corner dp) to a drawable, or null for the usual. */
    val panel: ((Context, Int, Int) -> Drawable?)? = null,
    val page: Page? = null,
    /** Greetings for morning, afternoon, evening and night. */
    val hello: List<String> = emptyList(),
    /** Which of the four greetings fits right now (0 morning … 3 night), if the theme keeps its own clock. */
    val helloAt: (() -> Int)? = null,
    /** Replacement words, by the name of the line in Personality.Say. */
    val say: Map<String, String> = emptyMap(),
    /** Achievement names in this theme, by key. */
    val titles: Map<String, String> = emptyMap(),
    // ---- a full takeover: a theme can replace whole parts of the app's chrome
    /** Draws the screen header instead of the usual logo-and-title row: (activity, title, views on the right). */
    val header: ((MainActivity, String, List<View>) -> Unit)? = null,
    /** Builds the bottom tab bar instead of the usual one. */
    val tabBar: ((MainActivity) -> Unit)? = null,
    /** Builds the whole home screen (no card held) instead of the stats, hero and pill. */
    val home: ((MainActivity) -> Unit)? = null,
    /** Builds a note's card in the list instead of the usual one. */
    val noteCard: ((MainActivity, Note) -> View)? = null,
    /** The typeface for ordinary text. */
    val body: Typeface? = null,
    /** Called once a card has opened with the right password. */
    val onUnlock: ((MainActivity) -> Unit)? = null,
    /** Called after the notes were written to the card. */
    val onSave: ((MainActivity) -> Unit)? = null
)

object Looks {
    private val all: Map<Int, Look> by lazy { buildLooks() }

    /** The current theme's Look, if it has one. */
    val cur: Look? get() = if (C.style < C.GEODE) null else all[C.style]

    /** Any theme style's Look, current or not. */
    fun forStyle(style: Int): Look? = if (style < C.GEODE) null else all[style]

    fun say(key: String): String? {
        val l = cur ?: return null
        if (key == "HOME_SUB" && l.hello.size == 4) {
            val h = java.time.LocalTime.now().hour
            return l.hello[(l.helloAt?.invoke() ?: when (h) { in 5..10 -> 0; in 11..16 -> 1; in 17..21 -> 2; else -> 3 }).coerceIn(0, 3)]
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

internal fun MainActivity.openLookPage() { screen = MainActivity.Screen.LOOK; render() }
internal fun MainActivity.leaveLookPage() { screen = MainActivity.Screen.TAB; render() }

/** The current Look's own screen: a back arrow, its title and words, then whatever it builds. */
internal fun MainActivity.lookPage() {
    val pg = Looks.cur?.page ?: run { leaveLookPage(); return }
    val (title, sub) = pg.dyn?.invoke() ?: (pg.title to pg.sub)
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveLookPage() })
    head.addView(screenTitle(title.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    if (sub.isNotEmpty()) content.addView(caption(sub), lpm(0, 12))
    pg.build(this)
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

/** Frames the panel colours (surfaces and fields) in a Look's own border, and leaves buttons alone. */
private fun framed(border: IntArray, strokeDp: Float = 1.5f, radiusDp: Float = 6f, chamfer: Boolean = false, dashed: Boolean = false, glow: Boolean = false):
        (Context, Int, Int) -> Drawable? = { ctx, color, _ ->
    val dn = ctx.resources.displayMetrics.density
    when (color) {
        C.SURFACE, C.CRUST -> Frame(dn, color, border, strokeDp, radiusDp, chamfer, dashed, glow)
        C.SURFACE2 -> Frame(dn, color, border, strokeDp * 0.7f, radiusDp, chamfer, false, false)
        else -> null
    }
}

private fun buildLooks(): Map<Int, Look> = mapOf(
    C.GEODE to Look(
        logo = R.drawable.ic_geocat, pin = R.drawable.ic_shard, saveAch = "geode_save",
        heroDp = 230, hero = { a -> CrystalHero(a).apply { onRing = { a.achieve("resonance") } } },
        eyes = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, eyesW = 120, eyesH = 50,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#7a4cff"), c("#b77cff"), c("#7cf2ff")), c("#2b1d44"), 18) },
        backdrop = { GeodeWall(it) },
        head = Typeface.create("serif", Typeface.BOLD),
        strip = { a -> ShardDrift(a).apply { onTap = { a.achieve("geode_strip") } } },
        panel = framed(intArrayOf(c("#b77cff"), c("#7cf2ff")), chamfer = true),
        pill = Pill("Crystal grower", R.drawable.ic_shard) { it.openLookPage() },
        page = Page("Crystal grower", "Tap the cave floor to plant a seed crystal and watch it grow. Tap a grown one to ring it.") { it.crystalGrower() },
        hello = listOf("The crystal hums at dawn. The cat is listening.", "Light bends through the crystal. The cat's all ears.",
            "The shards glow at dusk. Hold up a card.", "Deep night. The crystal sees in the dark."),
        say = mapOf("HOME_TITLE" to "Hold a card to the crystal", "SAVED" to "Saved. Sealed in amethyst.", "SAVED_SUB" to "Your notes are locked in the lattice.",
            "WRONG_PASSWORD" to "The crystal stays dark. That's not this card's password.", "WIPED" to "Card wiped. The facets are clear again.",
            "PINNED" to "Set in crystal", "EMPTY_TITLE" to "An empty geode", "EMPTY_SUB" to "Tap + to grow the first note.",
            "SEARCH_NONE" to "No “%s” in the crystal.", "SEARCH_HINT" to "Search the facets", "ACHIEVEMENT" to "A facet catches the light · %s",
            "SETUP_TITLE" to "A raw stone: set up this card", "LOCKED_TITLE" to "Sealed in the crystal", "SAVE_PREPARING" to "Attuning…",
            "SAVE_WRITING" to "Crystallising… keep it still", "BACKED_UP" to "Backed up. A twin crystal.", "BURNED" to "Shattered. Save to clear it from the card.",
            "ROOM_TIGHT" to "The geode's nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Replay the tutorial, facet by facet",
            "WIDGET_AWAKE" to "Humming", "WIDGET_SLEEPY" to "Glowing softly", "WIDGET_HAPPY" to "Resonating", "WIDGET_BORED" to "The crystal misses you"),
        titles = mapOf("hello" to "First Light", "first_save" to "Seed Crystal", "saves_10" to "Cluster", "saves_100" to "Cathedral Geode",
            "night_owl" to "Glow in the Dark", "early_bird" to "Dawn Facet", "streak_7" to "Lattice", "pet_1" to "Polished", "pet_25" to "Flawless Clarity",
            "named" to "Cut and Named", "backup" to "Twin Crystal", "wiped" to "Clear Quartz", "full" to "Fully Grown", "burned" to "Shattered",
            "perfect" to "Perfect Cut", "themes" to "Every Facet", "who" to "Opaque", "adopt" to "Crystal Familiar", "well_fed" to "Mineral Water")),
    C.COFFEE to Look(
        logo = R.drawable.ic_cupcat, pin = R.drawable.ic_bean, saveAch = "coffee_save",
        heroDp = 230, hero = { a -> LatteHero(a).apply { onArt = { a.achieve("latte_art") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#6b3a1e"), c("#8a4b22"), c("#c98a3a")), c("#e6d8c3"), 12, "CUPS", true) },
        head = Typeface.create("serif", Typeface.BOLD),
        strip = { a -> CounterCup(a).apply { onTap = { a.achieve("coffee_strip") } } },
        panel = framed(intArrayOf(c("#b39a80")), dashed = true, radiusDp = 4f),
        pill = Pill("Work a shift", R.drawable.ic_bean) { it.openLookPage() },
        page = Page("Barista", "Read the ticket, build the drink, serve it. Get it right for a tip.") { it.barista() },
        hello = listOf("Morning rush. The cat's on the early shift.", "Afternoon lull. Refill?", "Last call for coffee. The cat's wiping tables.",
            "Graveyard shift. The cat's on its third cup."),
        say = mapOf("HOME_TITLE" to "Tap your card to order", "SAVED" to "Order up! Saved.", "SAVED_SUB" to "Your notes are hot and on the card.",
            "WRONG_PASSWORD" to "That's not the order. Wrong password.", "WIPED" to "Card wiped. Fresh pot.", "PINNED" to "Regulars",
            "EMPTY_TITLE" to "Nothing brewing yet", "EMPTY_SUB" to "Tap + to start a fresh pot.", "SEARCH_NONE" to "No “%s” on the menu.",
            "SEARCH_HINT" to "Search the menu", "ACHIEVEMENT" to "On the house · %s", "SETUP_TITLE" to "New customer: set up this card",
            "LOCKED_TITLE" to "Behind the counter", "SAVE_PREPARING" to "Grinding the beans…", "SAVE_WRITING" to "Pouring… keep it steady",
            "BACKED_UP" to "Backed up. One for here, one to go.", "BURNED" to "Spilled. Save to clear it from the card.",
            "ROOM_TIGHT" to "The cup's nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the training manual again",
            "WIDGET_AWAKE" to "Freshly brewed", "WIDGET_SLEEPY" to "Decaf mode", "WIDGET_HAPPY" to "Order up!", "WIDGET_BORED" to "Your usual?"),
        titles = mapOf("hello" to "First Customer", "first_save" to "Fresh Pot", "saves_10" to "Regular", "saves_100" to "Employee of the Month",
            "night_owl" to "Closing Shift", "early_bird" to "Opening Shift", "streak_7" to "Punch Card", "pet_1" to "Shop Cat", "pet_25" to "Café Mascot",
            "named" to "Name on the Cup", "backup" to "One to Go", "wiped" to "Clean Counter", "full" to "Filled to the Brim", "burned" to "Spilled",
            "perfect" to "Perfect Pour", "themes" to "Seasonal Menu", "who" to "Wrong Order", "adopt" to "Café Cat", "well_fed" to "Day-Old Pastries")),
    C.VAPOR to Look(
        logo = R.drawable.ic_vapocat, pin = R.drawable.ic_palm, saveAch = "vapor_save",
        heroDp = 220, hero = { a -> VaporHero(a).apply { onGlitch = { a.achieve("mall_soft") } } },
        eyes = Gravity.CENTER, eyesW = 120, eyesH = 56,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ff71ce"), c("#b967ff"), c("#01cdfe"), c("#05ffa1")), c("#35205f"), 20) },
        backdrop = { SunsetGrid(it) },
        head = Typeface.create("sans-serif-light", Typeface.NORMAL),
        strip = { a -> Dolphin(a).apply { onTap = { a.achieve("vapor_strip") } } },
        panel = framed(intArrayOf(c("#ff71ce"), c("#01cdfe")), radiusDp = 2f),
        pill = Pill("Play the mixtape", R.drawable.ic_palm) { it.openLookPage() },
        page = Page("Mixtape", "Pick a track and press play. Slow it down for the full effect.") { it.mixtape() },
        hello = listOf("ｇｏｏｄ ｍｏｒｎｉｎｇ", "ａｆｔｅｒｎｏｏｎ ｖｉｂｅｓ", "ｓｕｎｓｅｔ ｍａｌｌ", "ｌａｔｅ ｎｉｇｈｔ ｍｏｏｄ"),
        say = mapOf("HOME_TITLE" to "Hold a card to the phone. Ｆｅｅｌ ｉｔ.", "SAVED" to "ｓａｖｅｄ", "SAVED_SUB" to "Your notes are on the card, somewhere in 1995.",
            "WRONG_PASSWORD" to "ｗｒｏｎｇ ｐａｓｓｗｏｒｄ", "WIPED" to "Card wiped. Like an empty food court.", "PINNED" to "ｆａｖｏｕｒｉｔｅｓ",
            "EMPTY_TITLE" to "ｎｏｔｈｉｎｇ ｈｅｒｅ", "EMPTY_SUB" to "Tap + to write something ａｅｓｔｈｅｔｉｃ.", "SEARCH_NONE" to "No “%s”. Just elevator music.",
            "SEARCH_HINT" to "Search the mall directory", "ACHIEVEMENT" to "ａｃｈｉｅｖｅｍｅｎｔ · %s", "SETUP_TITLE" to "New card detected. Set it up.",
            "LOCKED_TITLE" to "ｌｏｃｋｅｄ", "SAVE_PREPARING" to "Loading… (please wait)", "SAVE_WRITING" to "Writing… keep it still",
            "BACKED_UP" to "Backed up. Dubbed to a second tape.", "BURNED" to "Faded out. Save to clear it from the card.",
            "ROOM_TIGHT" to "Space running out: %d%% full · about %d words left", "REPLAY_TOUR" to "Rewind the tutorial",
            "WIDGET_AWAKE" to "ｖｉｂｉｎｇ", "WIDGET_SLEEPY" to "Slowed + reverb", "WIDGET_HAPPY" to "ｓａｖｅｄ", "WIDGET_BORED" to "ｃｏｍｅ ｂａｃｋ"),
        titles = mapOf("hello" to "ｗｅｌｃｏｍｅ", "first_save" to "First Upload", "saves_10" to "On Repeat", "saves_100" to "Infinite Loop",
            "night_owl" to "3 A.M. Mall", "early_bird" to "Morning Broadcast", "streak_7" to "Weekly Mix", "pet_1" to "Digital Pet", "pet_25" to "Best Friends (1999)",
            "named" to "Screen Name", "backup" to "Dubbed Tape", "wiped" to "Empty Food Court", "full" to "Disk Full", "burned" to "Fade Out",
            "perfect" to "Perfect Loop", "themes" to "Collector's Edition", "who" to "Access Denied", "adopt" to "Virtual Cat", "well_fed" to "Food Court")),
    C.GARAGE to Look(
        logo = R.drawable.ic_ampcat, pin = R.drawable.ic_pick, saveAch = "garage_save",
        heroDp = 220, hero = { a -> AmpHero(a).apply { onChord = { a.achieve("power_chord") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#3cd06a"), c("#3cd06a"), c("#e0b33c"), c("#ff4a3d")), c("#30291f"), 20, "VOL") },
        head = Typeface.create("sans-serif-condensed", Typeface.BOLD),
        strip = { a -> TourVan(a).apply { onTap = { a.achieve("garage_strip") } } },
        panel = framed(intArrayOf(c("#e0b33c")), strokeDp = 1.5f, radiusDp = 3f),
        pill = Pill("Jam session", R.drawable.ic_pick) { it.openLookPage() },
        page = Page("Jam session", "Hit the pads on the beat. Keep it tight and the crowd gets louder.") { it.jamSession() },
        hello = listOf("Morning glory. The cat's tuning up.", "Say it ain't so: the cat's all ears.", "Don't look back in anger. Hold up a card.",
            "Live forever, or at least till 3 a.m."),
        say = mapOf("HOME_TITLE" to "Plug in: hold a card to the phone", "SAVED" to "Saved. Live forever.", "SAVED_SUB" to "Your notes are on the record.",
            "WRONG_PASSWORD" to "Say it ain't so: that's not this card's password.", "WIPED" to "Card wiped. Undone.", "PINNED" to "Supersonic",
            "EMPTY_TITLE" to "Nothing here. Don't look back in anger.", "EMPTY_SUB" to "Tap + to write the first verse.", "SEARCH_NONE" to "No “%s”. Say it ain't so.",
            "SEARCH_HINT" to "Search the setlist", "ACHIEVEMENT" to "Encore · %s", "SETUP_TITLE" to "Roll with it: set up this card",
            "LOCKED_TITLE" to "Locked in the garage", "SAVE_PREPARING" to "Tuning up…", "SAVE_WRITING" to "Recording… keep it still",
            "BACKED_UP" to "Backed up. A B-side.", "BURNED" to "Lost in the feedback. Save to clear it from the card.",
            "ROOM_TIGHT" to "Turn it down: %d%% full · about %d words left", "REPLAY_TOUR" to "Soundcheck: replay the tutorial",
            "WIDGET_AWAKE" to "Amped", "WIDGET_SLEEPY" to "Unplugged", "WIDGET_HAPPY" to "Live forever", "WIDGET_BORED" to "Practice is at yours?"),
        titles = mapOf("hello" to "Roll With It", "first_save" to "Demo Tape", "saves_10" to "Rock 'n' Roll Star", "saves_100" to "Definitely Maybe",
            "night_owl" to "Champagne Supernova", "early_bird" to "Morning Glory", "streak_7" to "Island in the Sun", "pet_1" to "Buddy Holly",
            "pet_25" to "Live Forever", "named" to "My Name Is Jonas", "backup" to "Stand by Me", "wiped" to "Undone", "full" to "Some Might Say",
            "burned" to "Go Let It Out", "perfect" to "Wonderwall", "themes" to "Pork and Beans", "who" to "Say It Ain't So", "adopt" to "Roadie",
            "well_fed" to "Backstage Snacks")),
    C.CNC to Look(
        logo = R.drawable.ic_cnccat, pin = R.drawable.ic_screw, saveAch = "cnc_save",
        heroDp = 230, hero = { a -> CncHero(a).apply { onOverride = { a.achieve("feed_override") } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ffd54a")), c("#16426e"), 24, "JOB") },
        root = { Blueprint(it.resources.displayMetrics.density) },
        head = MONO_BOLD, tag = Typeface.MONOSPACE,
        strip = { a -> Gantry(a).apply { onTap = { a.achieve("cnc_strip") } } },
        panel = framed(intArrayOf(c("#eaf4ff")), strokeDp = 1f, radiusDp = 0f),
        pill = Pill("G-code sandbox", R.drawable.ic_screw) { it.openLookPage() },
        page = Page("G-code sandbox", "Write a little G-code and run it. The tool draws the path as it goes.") { it.gcodeSandbox() },
        hello = listOf("G28 home. The cat's zeroed.", "Spindle warm. Feed at 100%.", "Last job of the day. Check your offsets.", "M30. Program end. The cat's still up."),
        say = mapOf("HOME_TITLE" to "Load a card to start the job", "SAVED" to "M30: job complete. Saved.", "SAVED_SUB" to "Toolpath written to the card.",
            "WRONG_PASSWORD" to "Alarm: wrong password. Check your work offset.", "WIPED" to "Card wiped. Fresh stock.", "PINNED" to "Fixtured",
            "EMPTY_TITLE" to "No program loaded", "EMPTY_SUB" to "Tap + to write line N10.", "SEARCH_NONE" to "No “%s” in the program.",
            "SEARCH_HINT" to "Find in program", "ACHIEVEMENT" to "Tolerance met · %s", "SETUP_TITLE" to "New stock: set up this card",
            "LOCKED_TITLE" to "Feed hold: card locked", "SAVE_PREPARING" to "Post-processing…", "SAVE_WRITING" to "Cutting… keep it still",
            "BACKED_UP" to "Backed up. A second part off the same program.", "BURNED" to "Machined away. Save to clear it from the card.",
            "ROOM_TIGHT" to "Running out of stock: %d%% full · about %d words left", "REPLAY_TOUR" to "Dry-run the tutorial",
            "WIDGET_AWAKE" to "Spindle on", "WIDGET_SLEEPY" to "Feed hold", "WIDGET_HAPPY" to "Job complete", "WIDGET_BORED" to "Machine idle"),
        titles = mapOf("hello" to "G28", "first_save" to "First Article", "saves_10" to "Production Run", "saves_100" to "Lights-Out Machining",
            "night_owl" to "Third Shift", "early_bird" to "Warm-Up Cycle", "streak_7" to "Preventive Maintenance", "pet_1" to "Chip Brush",
            "pet_25" to "Shop Cat", "named" to "Part Number", "backup" to "Second Op", "wiped" to "Facing Pass", "full" to "Max Travel",
            "burned" to "Crash", "perfect" to "Within Tolerance", "themes" to "Tool Library", "who" to "Wrong Offset", "adopt" to "Apprentice", "well_fed" to "Coolant Top-Up")),
    C.CAMP to Look(
        logo = R.drawable.ic_campcat, pin = R.drawable.ic_pinecone, saveAch = "camp_save",
        heroDp = 230, hero = { a -> FireHero(a).apply { onPoke = { n -> a.achieve("sparks"); if (n >= 10) a.achieve("smore") } } },
        eyes = Gravity.CENTER_HORIZONTAL or Gravity.TOP, eyesW = 100, eyesH = 46,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#8a5a2b"), c("#a86b33")), c("#213027"), 10, "WOOD", true) },
        backdrop = { Forest(it) },
        head = Typeface.create("serif", Typeface.BOLD),
        strip = { a -> Canoe(a).apply { onTap = { a.achieve("camp_strip") } } },
        panel = framed(intArrayOf(c("#8a5a2b")), strokeDp = 2f, radiusDp = 8f),
        pill = Pill("Toast a marshmallow", R.drawable.ic_pinecone) { it.openLookPage() },
        page = Page("Marshmallows", "Hold to lower it toward the fire, let go to lift it. Eat it when it's golden.") { it.marshmallows() },
        hello = listOf("Morning at the cabin. Coffee's on the fire.", "Afternoon in the woods. The cat's chasing leaves.", "Campfire's lit. Pull up a log.",
            "Late around the fire. The cat's telling ghost stories."),
        say = mapOf("HOME_TITLE" to "Pull up a log and hold a card to the phone", "SAVED" to "Saved. Another log on the fire.", "SAVED_SUB" to "Your notes are safe in the cabin.",
            "WRONG_PASSWORD" to "That's not this card's password. The fire crackles.", "WIPED" to "Card wiped. Just ashes.", "PINNED" to "By the fire",
            "EMPTY_TITLE" to "Nothing by the fire yet", "EMPTY_SUB" to "Tap + to tell the first story.", "SEARCH_NONE" to "No “%s” at this campsite.",
            "SEARCH_HINT" to "Search the woods", "ACHIEVEMENT" to "Merit badge · %s", "SETUP_TITLE" to "Pitch the tent: set up this card",
            "LOCKED_TITLE" to "The cabin's locked", "SAVE_PREPARING" to "Gathering firewood…", "SAVE_WRITING" to "Carving it in… keep it still",
            "BACKED_UP" to "Backed up. A spare key under the mat.", "BURNED" to "Into the fire. Save to clear it from the card.",
            "ROOM_TIGHT" to "Running low on firewood: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the trail guide again",
            "WIDGET_AWAKE" to "By the fire", "WIDGET_SLEEPY" to "In the sleeping bag", "WIDGET_HAPPY" to "Toasty", "WIDGET_BORED" to "The fire's getting low"),
        titles = mapOf("hello" to "Trailhead", "first_save" to "First Log", "saves_10" to "Kindling", "saves_100" to "Bonfire",
            "night_owl" to "Ghost Stories", "early_bird" to "Sunrise Hike", "streak_7" to "Week at the Cabin", "pet_1" to "Campfire Cat",
            "pet_25" to "Trail Buddy", "named" to "Carved Initials", "backup" to "Spare Key", "wiped" to "Leave No Trace", "full" to "Woodpile",
            "burned" to "Up in Smoke", "perfect" to "Top Scout", "themes" to "Every Trail", "who" to "Wrong Cabin", "adopt" to "Camp Mascot", "well_fed" to "Trail Mix")),
    C.ABYSS to Look(
        logo = R.drawable.ic_anglercat, pin = R.drawable.ic_jelly, saveAch = "abyss_save",
        heroDp = 230, hero = { a -> AnglerHero(a).apply { onLure = { a.achieve("lure") } } },
        eyes = Gravity.CENTER, eyesW = 120, eyesH = 56,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#3cf0d0"), c("#2a9df4"), c("#7a5cff")), c("#0e243d"), 20, "DEPTH") },
        backdrop = { MarineSnow(it) },
        strip = { a -> Whale(a).apply { onTap = { a.achieve("abyss_strip") } } }, stripDp = 70,
        panel = framed(intArrayOf(c("#3cf0d0"), c("#7a5cff")), strokeDp = 1f, radiusDp = 10f, glow = true),
        pill = Pill("Dive", R.drawable.ic_jelly) { it.openLookPage() },
        page = Page("Dive", "Hold to dive, let go to rise. Tap anything that glows to log it.") { it.dive() },
        hello = listOf("Light doesn't reach down here. The cat doesn't mind.", "Pressure's fine. The cat's all ears.", "Something glows in the deep. It's the cat.",
            "Abyssal hours. Very quiet."),
        say = mapOf("HOME_TITLE" to "Hold a card to the phone. Mind the pressure.", "SAVED" to "Saved. Sealed at depth.", "SAVED_SUB" to "Your notes are safe on the sea floor.",
            "WRONG_PASSWORD" to "Nothing bites. That's not this card's password.", "WIPED" to "Card wiped. Back to the dark.", "PINNED" to "Glowing",
            "EMPTY_TITLE" to "Nothing down here yet", "EMPTY_SUB" to "Tap + to drop the first note.", "SEARCH_NONE" to "Sonar finds no “%s”.",
            "SEARCH_HINT" to "Ping the sonar", "ACHIEVEMENT" to "Bioluminescent · %s", "SETUP_TITLE" to "Uncharted: set up this card",
            "LOCKED_TITLE" to "Sealed at depth", "SAVE_PREPARING" to "Equalising…", "SAVE_WRITING" to "Descending… keep it still",
            "BACKED_UP" to "Backed up. A buoy on the surface.", "BURNED" to "Swallowed by the dark. Save to clear it from the card.",
            "ROOM_TIGHT" to "Nearing crush depth: %d%% full · about %d words left", "REPLAY_TOUR" to "Replay the dive briefing",
            "WIDGET_AWAKE" to "Glowing", "WIDGET_SLEEPY" to "Drifting", "WIDGET_HAPPY" to "Bright as a lure", "WIDGET_BORED" to "Come back down sometime?"),
        titles = mapOf("hello" to "First Dive", "first_save" to "Sounding", "saves_10" to "Twilight Zone", "saves_100" to "Hadal Explorer",
            "night_owl" to "Midnight Zone", "early_bird" to "Sunlight Zone", "streak_7" to "Week Underwater", "pet_1" to "Gentle Current",
            "pet_25" to "Deep Friends", "named" to "Charted", "backup" to "Surface Buoy", "wiped" to "Into the Dark", "full" to "Crush Depth",
            "burned" to "Swallowed", "perfect" to "Pearl", "themes" to "Every Zone", "who" to "Nothing Bites", "adopt" to "Cat-Angler", "well_fed" to "Marine Snow")),
    C.ARCADE to Look(
        logo = R.drawable.ic_arcadecat, pin = R.drawable.ic_coin8, saveAch = "arcade_save",
        heroDp = 230, hero = { a -> ArcadeHero(a).apply { onCoin = { a.openSnake() } } },
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#ff3df2"), c("#ffe14a"), c("#3cf0d0")), c("#1c1838"), 16, "CREDITS") },
        head = MONO_BOLD, tag = Typeface.MONOSPACE,
        strip = { a -> Ufo(a).apply { onTap = { a.achieve("arcade_strip") } } },
        panel = framed(intArrayOf(c("#ff3df2"), c("#3cf0d0")), strokeDp = 1.5f, radiusDp = 2f, glow = true),
        pill = Pill("Play Snake", R.drawable.ic_sparkle) { it.openSnake() },
        hello = listOf("INSERT COIN", "PLAYER 1, READY", "HIGH SCORE TIME", "ONE MORE GAME"),
        say = mapOf("HOME_TITLE" to "PRESS START (OR TAP A CARD)", "SAVED" to "SAVED! +1,000 PTS", "SAVED_SUB" to "YOUR NOTES ARE ON THE CARD. NICE.",
            "WRONG_PASSWORD" to "GAME OVER. WRONG PASSWORD. CONTINUE?", "WIPED" to "CARD WIPED. HIGH SCORES RESET.", "PINNED" to "HI-SCORES",
            "EMPTY_TITLE" to "NO NOTES. INSERT COIN.", "EMPTY_SUB" to "TAP + TO START A NEW GAME.", "SEARCH_NONE" to "NO “%s”. TRY AGAIN?",
            "SEARCH_HINT" to "SEARCH", "ACHIEVEMENT" to "BONUS! %s", "SETUP_TITLE" to "NEW PLAYER: SET UP THIS CARD", "LOCKED_TITLE" to "PLAYER 2 LOCKED",
            "SAVE_PREPARING" to "LOADING…", "SAVE_WRITING" to "SAVING… DON'T PULL THE PLUG", "BACKED_UP" to "BACKED UP. EXTRA LIFE!",
            "BURNED" to "GONE. SAVE TO CLEAR IT FROM THE CARD.", "ROOM_TIGHT" to "LAST LIFE: %d%% FULL · ABOUT %d WORDS LEFT",
            "REPLAY_TOUR" to "HOW TO PLAY", "WIDGET_AWAKE" to "READY", "WIDGET_SLEEPY" to "ATTRACT MODE", "WIDGET_HAPPY" to "NEW HIGH SCORE", "WIDGET_BORED" to "INSERT COIN"),
        titles = mapOf("hello" to "Player 1", "first_save" to "1UP", "saves_10" to "Combo", "saves_100" to "Kill Screen",
            "night_owl" to "Arcade After Dark", "early_bird" to "First in Line", "streak_7" to "Daily Challenge", "pet_1" to "Power-Up",
            "pet_25" to "Co-Op", "named" to "Enter Initials", "backup" to "Extra Life", "wiped" to "Reset", "full" to "Max Score",
            "burned" to "Game Over", "perfect" to "Perfect Run", "themes" to "Every Cabinet", "who" to "Continue?", "adopt" to "Player 2", "well_fed" to "Power Pellet")),
    C.GARDEN to Look(
        logo = R.drawable.ic_plantcat, pin = R.drawable.ic_flower, saveAch = "garden_save",
        heroDp = 230, hero = { a -> PlantHero(a).apply { onWater = { a.achieve("watered")
            if (a.getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("saves", 0) >= 25) a.achieve("full_bloom") } } },
        eyes = Gravity.START or Gravity.BOTTOM, eyesW = 90, eyesH = 40,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#7fb069"), c("#3d7a35"), c("#e98aa0")), c("#dfe8cc"), 14, null, true) },
        backdrop = { Butterflies(it) },
        head = Typeface.create("serif", Typeface.BOLD_ITALIC),
        strip = { a -> Snail(a).apply { onTap = { a.achieve("garden_strip") } } },
        panel = framed(intArrayOf(c("#a3c48a"), c("#e9b8c4")), strokeDp = 1.5f, radiusDp = 14f),
        pill = Pill("Tend the garden", R.drawable.ic_flower) { it.openLookPage() },
        page = Page("Garden bed", "Tap a plot to plant. Plants grow in real time, even while you're away. Water them to help, and pick them when they're ready.") { it.gardenBed() },
        hello = listOf("Morning dew on the leaves. The cat's in the garden.", "Bees are busy. So is the cat.", "Golden hour in the garden.", "The garden's asleep. The cat isn't."),
        say = mapOf("HOME_TITLE" to "Hold a card to the phone, gently", "SAVED" to "Saved. Something just sprouted.", "SAVED_SUB" to "Your notes are planted on the card.",
            "WRONG_PASSWORD" to "Weeds. That's not this card's password.", "WIPED" to "Card wiped. Freshly tilled.", "PINNED" to "In bloom",
            "EMPTY_TITLE" to "Nothing planted yet", "EMPTY_SUB" to "Tap + to sow the first note.", "SEARCH_NONE" to "No “%s” in the garden.",
            "SEARCH_HINT" to "Search the beds", "ACHIEVEMENT" to "Blossomed · %s", "SETUP_TITLE" to "Fresh soil: set up this card",
            "LOCKED_TITLE" to "Behind the garden gate", "SAVE_PREPARING" to "Watering…", "SAVE_WRITING" to "Planting… keep it still",
            "BACKED_UP" to "Backed up. A cutting in another pot.", "BURNED" to "Composted. Save to clear it from the card.",
            "ROOM_TIGHT" to "The bed's nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the seed packet again",
            "WIDGET_AWAKE" to "Growing", "WIDGET_SLEEPY" to "Dormant", "WIDGET_HAPPY" to "In bloom", "WIDGET_BORED" to "The plants need watering"),
        titles = mapOf("hello" to "First Sprout", "first_save" to "Seedling", "saves_10" to "Green Shoots", "saves_100" to "Secret Garden",
            "night_owl" to "Moonflower", "early_bird" to "Morning Dew", "streak_7" to "Evergreen", "pet_1" to "Garden Cat", "pet_25" to "Sunbather",
            "named" to "Plant Label", "backup" to "Cutting", "wiped" to "Fresh Soil", "full" to "Overgrown", "burned" to "Composted",
            "perfect" to "Prize Rose", "themes" to "Every Season", "who" to "Weeds", "adopt" to "Garden Gnome (a Cat)", "well_fed" to "Fresh Herbs")),
    C.RAINY to Look(
        logo = R.drawable.ic_raincat, pin = R.drawable.ic_umbrella, saveAch = "rainy_save",
        heroDp = 230, hero = { a -> WindowHero(a).apply { onThunder = { a.achieve("thunder") } } },
        eyes = Gravity.START or Gravity.BOTTOM, eyesW = 80, eyesH = 38,
        meter = { x, f, _ -> SegMeter(x, f, intArrayOf(c("#5c7aa8"), c("#8fb8ff")), c("#2e3a4d"), 18, "RAIN") },
        backdrop = { Rain(it) },
        strip = { a -> PaperBoat(a).apply { onTap = { a.achieve("rainy_strip") } } },
        panel = framed(intArrayOf(c("#4e5d75")), strokeDp = 1f, radiusDp = 12f),
        pill = Pill("Sit by the window", R.drawable.ic_umbrella) { it.openLookPage() },
        page = Page("Foggy window", "Draw on the fogged-up glass. It slowly fogs back up. Pick how hard it's raining.") { it.foggyWindow() },
        hello = listOf("Rainy morning. Tea's steeping.", "Lo-fi rain to write notes to.", "The rain's picking up. Cozy.", "Rain on the window. The cat's dozing."),
        say = mapOf("HOME_TITLE" to "Stay in and hold a card to the phone", "SAVED" to "Saved. The kettle clicked off.", "SAVED_SUB" to "Your notes are warm and dry on the card.",
            "WRONG_PASSWORD" to "That's not this card's password. More tea?", "WIPED" to "Card wiped. Washed clean.", "PINNED" to "Under the umbrella",
            "EMPTY_TITLE" to "Nothing yet. Good day for writing.", "EMPTY_SUB" to "Tap + and write by the window.", "SEARCH_NONE" to "No “%s”. Just rain.",
            "SEARCH_HINT" to "Search, while it rains", "ACHIEVEMENT" to "Cozy · %s", "SETUP_TITLE" to "A dry card: set it up", "LOCKED_TITLE" to "Locked in for the storm",
            "SAVE_PREPARING" to "Putting the kettle on…", "SAVE_WRITING" to "Writing… keep it still", "BACKED_UP" to "Backed up. A spare umbrella.",
            "BURNED" to "Washed away. Save to clear it from the card.", "ROOM_TIGHT" to "The gutter's filling: %d%% full · about %d words left",
            "REPLAY_TOUR" to "Replay the tutorial (it's raining anyway)",
            "WIDGET_AWAKE" to "Listening to the rain", "WIDGET_SLEEPY" to "Napping to the rain", "WIDGET_HAPPY" to "Warm and dry", "WIDGET_BORED" to "Still raining. Come in?"),
        titles = mapOf("hello" to "Drizzle", "first_save" to "First Drop", "saves_10" to "Steady Rain", "saves_100" to "Monsoon",
            "night_owl" to "Night Rain", "early_bird" to "Morning Mist", "streak_7" to "Rainy Week", "pet_1" to "Lap Cat", "pet_25" to "Window Seat",
            "named" to "Name in the Fog", "backup" to "Spare Umbrella", "wiped" to "Washed Clean", "full" to "Overflowing", "burned" to "Washed Away",
            "perfect" to "Rainbow", "themes" to "Every Forecast", "who" to "Soaked", "adopt" to "Stray in the Rain", "well_fed" to "Warm Milk")),
    C.BEACH to beachLook(),
    C.ASMR to asmrLook(),
    C.DOOR to doorLook(),
    C.BRICKS to bricksLook(),
    C.BLOCKS to blocksLook(),
    C.CAPE to capeLook(),
    C.SMILE to smilesLook(),
    C.SONG to songLook()
)
