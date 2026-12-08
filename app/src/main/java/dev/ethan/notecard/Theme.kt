package dev.ethan.notecard

import android.graphics.Color

/** Cat-eye themes. GEM is the main accent, AMBER the "eye" highlight. */
object C {
    class Theme(
        val name: String, val bg: String, val mantle: String, val crust: String,
        val surface: String, val surface2: String, val text: String, val sub: String,
        val muted: String, val textMuted: String, val accent: String, val eye: String,
        val style: Int = NORMAL,
        // Optional status colours (success, danger, info). Light themes need darker ones.
        val green: String? = null, val red: String? = null, val blue: String? = null
    )

    /** Theme styles. RITUAL: serif type, a sigil logo, candle-flame eyes, gold borders and its own words.
     *  POP: condensed 60s type, a cat-eared record as the logo, a spinning record and its own words.
     *  PAPER: an e-ink screen. Serif type, grain, a slight blur, dithered eyes, page-turn flashes.
     *  FESTIVE: Christmas. Snow, a string of lights, a cat in a Santa hat and a bauble logo.
     *  GLAM: 70s glam pop. Script titles, a disco ball, a cat in a feather boa, a watermelon logo.
     *  COSMIC: 70s space rock. Thin wide type, stars, a moon, a flying pig, eyes that drift through
     *  every colour, a wall of bricks for the meter and a secret screen on the dark side.
     *  AERO: mid-2000s glossy optimism. A sky gradient with clouds, light ribbons and rising
     *  bubbles, glass panels, glossy capsule buttons, an orb cat with a reflection, an aquarium.
     *  LIMINAL: the Backrooms. Mono-yellow wallpaper, flickering fluorescent lights, an endless
     *  hallway, a fluorescent-tube meter, and a maze to noclip into.
     *  PLAID: Ludicrous Speed, a space-parody tribute. Warp stars, a speedometer, a flying camper
     *  van, an air gauge, and a cockpit behind a very obvious combination.
     *  TERM: a riced tiling desktop. Gradient window borders, a status bar, fastfetch and a shell.
     *  MMO: an old-school fantasy MMO. Stone panels, yellow text, XP drops, skills and woodcutting.
     *  DIG: space dwarves mining. A dark cave with glowing crystals, flares and a mining run.
     *  DUAL: a dual-screen handheld. Pixel art on the top screen, a stylus doodle pad.
     *  VINTAGE: sepia and typewriters. Film grain, a typing typewriter, a telegraph key.
     *  FUNNIES: the Sunday comics. Inked panels, halftone newsprint, a daily three-panel strip.
     *  KAWAII: pastel and cherry blossom, Mochi the mascot, and a daily fortune slip.
     *  OTHER: a dark storybook with a creepy other side, shown when you take a pill.
     *  LAB: a white testing facility with portals, a test room and a passive-aggressive computer.
     *  DROP: a loud merch shop: stickers, today's shirt, a countdown and a design lab.
     *  POLY: the first 3D era: a spinning low-poly cat, a foggy checkerboard, a cartridge to blow on.
     *  META: a theme about having too many themes.
     *  GEODE to RAINY, BEACH: themes that describe themselves in Looks.kt (see Looks.cur). BEACH's own pieces are in Beach.kt, ASMR's in Asmr.kt, DOOR's in Door.kt, BRICKS's in Bricks.kt, BLOCKS's in Blocks.kt. */
    const val NORMAL = 0
    const val RITUAL = 1
    const val POP = 2
    const val PAPER = 3
    const val FESTIVE = 4
    const val GLAM = 5
    const val COSMIC = 6
    const val AERO = 7
    const val LIMINAL = 8
    const val PLAID = 9
    const val TERM = 10
    const val MMO = 11
    const val DIG = 12
    const val DUAL = 13
    const val VINTAGE = 14
    const val FUNNIES = 15
    const val KAWAII = 16
    const val OTHER = 17
    const val LAB = 18
    const val DROP = 19
    const val POLY = 20
    const val META = 21
    const val GEODE = 22
    const val COFFEE = 23
    const val VAPOR = 24
    const val GARAGE = 25
    const val CNC = 26
    const val CAMP = 27
    const val ABYSS = 28
    const val ARCADE = 29
    const val GARDEN = 30
    const val RAINY = 31
    const val BEACH = 32
    const val ASMR = 33
    const val DOOR = 34
    const val BRICKS = 35
    const val BLOCKS = 36
    const val CAPE = 37
    const val SMILE = 38
    const val SONG = 39

    var style = NORMAL
    /** The current theme uses the ritual style. */
    var ritual = false
    /** The current theme uses the 60s pop style. */
    var pop = false
    /** The current theme pretends to be an e-ink screen. */
    var paper = false
    /** The current theme is the Christmas one. */
    var festive = false
    /** The current theme is Disco, Occasionally (glam). */
    var glam = false
    /** The current theme is Shine On (cosmic). */
    var cosmic = false
    /** The current theme is Furtiger Aero (glass and gloss). */
    var aero = false
    /** The current theme is Backrooms (liminal). */
    var liminal = false
    /** The current theme is Ludicrous Speed (plaid). */
    var plaid = false
    var term = false
    var mmo = false
    var dig = false
    var dual = false
    var vintage = false
    var funnies = false
    var kawaii = false
    var other = false
    var lab = false
    var drop = false
    var poly = false
    var meta = false
    /** The current theme has a light background (dark status-bar icons). */
    var light = false

    /** The themes themselves live in Personality.kt. */
    val THEMES: List<Theme> get() = Personality.THEMES

    var BG = 0; var MANTLE = 0; var CRUST = 0; var SURFACE = 0; var SURFACE2 = 0
    var TEXT = 0; var SUBTEXT = 0; var GEM = 0; var AMBER = 0

    /** Decoration only: inactive icons, markup dimming, separators. Not for text. */
    var MUTED = 0

    /** Faded text (hints, descriptions, captions). At least 4.5:1 on BG in every theme. */
    var TEXT_MUTED = 0

    var GREEN = Color.parseColor("#8bd5a0")
    var RED = Color.parseColor("#f27d9a")
    var BLUE = Color.parseColor("#89b4fa")

    /** The current theme's name. */
    var NAME = ""

    init { apply(0) }

    fun apply(i: Int) {
        val t = THEMES[i.coerceIn(0, THEMES.lastIndex)]
        BG = Color.parseColor(t.bg); MANTLE = Color.parseColor(t.mantle); CRUST = Color.parseColor(t.crust)
        SURFACE = Color.parseColor(t.surface); SURFACE2 = Color.parseColor(t.surface2)
        TEXT = Color.parseColor(t.text); SUBTEXT = Color.parseColor(t.sub); MUTED = Color.parseColor(t.muted)
        TEXT_MUTED = Color.parseColor(t.textMuted)
        GEM = Color.parseColor(t.accent); AMBER = Color.parseColor(t.eye)
        style = t.style
        NAME = t.name
        ritual = t.style == RITUAL
        pop = t.style == POP
        paper = t.style == PAPER
        festive = t.style == FESTIVE
        glam = t.style == GLAM
        cosmic = t.style == COSMIC
        aero = t.style == AERO
        liminal = t.style == LIMINAL
        plaid = t.style == PLAID
        term = t.style == TERM
        mmo = t.style == MMO
        dig = t.style == DIG
        dual = t.style == DUAL
        vintage = t.style == VINTAGE
        funnies = t.style == FUNNIES
        kawaii = t.style == KAWAII
        other = t.style == OTHER
        lab = t.style == LAB
        drop = t.style == DROP
        poly = t.style == POLY
        meta = t.style == META
        light = Color.luminance(BG) > 0.5f
        GREEN = Color.parseColor(t.green ?: "#8bd5a0")
        RED = Color.parseColor(t.red ?: "#f27d9a")
        BLUE = Color.parseColor(t.blue ?: "#89b4fa")
    }

    /** Same colour with a new alpha (0..1). */
    fun alpha(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    /** Hairline border: 1dp SURFACE2 at 60% alpha. */
    val HAIRLINE: Int get() = when { ritual -> alpha(GEM, 0.28f); aero -> alpha(Color.WHITE, 0.8f); else -> alpha(SURFACE2, 0.6f) }

    /** Pressed state: TEXT at 12% alpha. */
    val RIPPLE: Int get() = alpha(TEXT, if (paper) 0.16f else 0.12f)
}

/** Design tokens (dp / sp / ms). */
object T {
    const val S1 = 4
    const val S2 = 8
    const val S3 = 12
    const val S4 = 16
    const val S5 = 20
    const val S6 = 24
    const val S8 = 32

    const val SIDE = 20          // screen side padding
    // Corners come from Personality.kt
    const val R_CARD = Personality.CORNER_CARD
    const val R_BTN = Personality.CORNER_BUTTON
    const val R_FIELD = Personality.CORNER_SMALL
    const val R_SMALL = Personality.CORNER_SMALL
    const val R_PILL = Personality.CORNER_SMALL
    const val R_SHEET = Personality.CORNER_SHEET
    const val R_ROUND = 999      // true circles and dots (FAB, + button)

    const val BTN_H = 52
    const val FIELD_H = 52
    const val TOUCH = 48         // minimum touch target

    const val TITLE_SP = 28f
    const val LABEL_SP = 12f
    const val CARD_TITLE_SP = 17f
    const val BODY_SP = 16f
    const val CAPTION_SP = 13f

    const val FADE_MS = 150L
    const val SHEET_MS = 220L
}
