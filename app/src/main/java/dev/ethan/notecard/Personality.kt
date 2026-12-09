package dev.ethan.notecard

/*
 * ============================================================================
 *  NoteCard's personality
 * ============================================================================
 *
 *  Everything that gives NoteCard its look and voice lives in this one file:
 *  corners, fonts, the cat, the colour themes, and the words it says.
 *
 *  How to change something:
 *    1. Open this file on GitHub and tap the pencil (Edit).
 *    2. Change a value. Keep the quotes "" around text and the commas between items.
 *    3. Commit. GitHub builds a new APK by itself (Actions tab).
 *
 *  Text tips:
 *    - "%d" or "%s" in a message is filled in by the app (a number or a name). Keep it.
 *    - In the code below, \u00b7 is a middle dot and \u2026 is an ellipsis. You can also type them directly.
 *
 *  If a build fails after an edit, the usual cause is a missing quote or comma.
 * ============================================================================
 */
object Personality {

    // ------------------------------------------------------------------ shape
    // Corner roundness in dp. Small numbers = sharp and terminal-like.
    // Big numbers (16-28) = soft and bubbly.
    const val CORNER_CARD = 6      // note cards, panels, settings groups
    const val CORNER_BUTTON = 6    // buttons
    const val CORNER_SMALL = 4     // text fields, chips, tags, tiles
    const val CORNER_SHEET = 12    // top corners of the panels that slide up

    // ------------------------------------------------------------------ type
    /** Titles, section labels, tags and buttons in a monospace (terminal) font. */
    val MONO = true

    /** Shown before every screen title, like a shell path. Use "" for none. */
    val TITLE_PREFIX = "~/"

    /** A slow-blinking block cursor after the screen title. */
    val TITLE_CURSOR = true

    // ------------------------------------------------------------------ the cat
    /** Glowing cat eyes on the home screen, lock screen, save panel and tutorial. */
    val CAT_EYES = true

    /** The eyes blink now and then. */
    val CAT_BLINKS = true

    // ------------------------------------------------------------------ colours
    // Cat-eye themes, picked in Settings. Colours are #RRGGBB hex.
    //  bg        main background          mantle   tab bar and bottom bars
    //  crust     deepest (text fields)    surface  cards and panels
    //  surface2  chips, tiles, tracks     text     main text
    //  sub       secondary text           muted    decoration only (icons, markup)
    //  textMuted faded text (keep it readable)
    //  accent    the "gem" colour          eye      the cat-eye colour
    //  style     C.NORMAL; C.RITUAL for serif type, a sigil logo, candle-flame eyes, gold
    //            borders, ritual words and the altar; C.POP for 60s type, a record logo, a
    //            mop-top cat and 60s pop words; C.PAPER for an e-ink screen (see the paper
    //            settings below); C.FESTIVE for Christmas: snow, lights and a Santa hat;
    //            C.GLAM for disco glam pop: script titles, a disco ball, glitter, kiss marks and
    //            a cat with odd eyes in a feather boa; C.COSMIC for 70s space rock: stars, a moon,
    //            a flying pig, eyes that drift through every colour, and a secret screen; C.AERO for
    //            mid-2000s glass and gloss: a sky behind everything, glass panels, glossy buttons,
    //            bubbles, an orb cat with a reflection and an aquarium; C.LIMINAL for the Backrooms:
    //            yellow wallpaper, flickering lights, an endless hallway and a maze to noclip into;
    //            C.PLAID for Ludicrous Speed: warp stars, a speedometer, plaid, a flying camper van;
    //            C.TERM for a riced tiling desktop with a shell; C.MMO for an old-school fantasy MMO;
    //            C.DIG for space dwarves mining; C.DUAL for a two-screen pixel handheld;
    //            C.VINTAGE for sepia and typewriters; C.FUNNIES for the Sunday comics page;
    //            C.KAWAII for pastels, cherry blossom and Mochi the mascot; C.OTHER for a dark storybook
    //            with a creepy other side; C.LAB for a white test facility; C.DROP for a loud merch shop;
    //            C.POLY for early 3D; C.META for the theme about there being too many themes
    //  green/red/blue  optional; light themes need darker ones so text stays readable
    val THEMES = listOf(
        //       name                bg         mantle     crust      surface    surface2   text       sub        muted      textMuted  accent     eye
        C.Theme("Amber eyes",       "#100c1c", "#0b0813", "#07050c", "#1a1430", "#251d42", "#ece8f8", "#a79fc4", "#6f6790", "#8e86ad", "#a78bfa", "#f5b942"),
        C.Theme("Green eyes",       "#0b1411", "#070e0b", "#040806", "#11201a", "#1a3027", "#e6f4ec", "#9cbfae", "#5f8571", "#779c89", "#86efac", "#34d399"),
        C.Theme("Blue eyes",        "#0b1020", "#070b17", "#04060d", "#111a33", "#1b294d", "#e6eefc", "#9fb2d6", "#62759c", "#8094b9", "#7dd3fc", "#60a5fa"),
        C.Theme("Copper eyes",      "#17100b", "#100a07", "#090604", "#241811", "#36251a", "#f6ece4", "#c8ad98", "#8a6f5a", "#a78c77", "#fdba74", "#fb923c"),
        C.Theme("Yellow and black", "#0a0a0a", "#050505", "#000000", "#171717", "#262626", "#f5f5f5", "#b3b3b3", "#737373", "#8e8e8e", "#facc15", "#fde047"),
        // Ritual style: warm black, bone-white text, antique gold, candle-red eyes
        C.Theme("Worship",          "#0d0a09", "#080605", "#040302", "#17110e", "#251a14", "#efe6d8", "#b9a68c", "#6e5c4a", "#988670", "#d4a64a", "#d63a3a", style = C.RITUAL),
        // Pop style: 60s cream paper, ink, mod teal, tangerine eyes
        C.Theme("Merseybeat",       "#f4ead5", "#eadcc0", "#fffaf0", "#fbf4e4", "#ede2c8", "#1d1a16", "#4e463c", "#9a8a6e", "#5f5342", "#175a62", "#974006",
            style = C.POP, green = "#25662a", red = "#b3261e", blue = "#1e5aa8"),
        // Paper style: an e-ink screen. Grey paper, soft black ink, a hint of colour like colour e-ink
        C.Theme("Paper",            "#e6e4dc", "#dcd9d0", "#f0eee8", "#ecebe4", "#d3d0c6", "#1c1c1b", "#3d3c39", "#8a8781", "#585651", "#2a2a28", "#4a4a47",
            style = C.PAPER, green = "#2f5634", red = "#8a2a22", blue = "#2c4868"),
        // Festive style: a pine-green night, snow-white text, berry red, fairy-light gold eyes
        C.Theme("Christmas",        "#0f1c16", "#0a140f", "#060c09", "#162820", "#20382c", "#f5f0e6", "#c9c0ad", "#6c8074", "#a0ab9c", "#f47c84", "#f3c552",
            style = C.FESTIVE, green = "#86d897", red = "#ff9b8f", blue = "#9cc3ff"),
        // Glam style: pearl and silver, midnight ink, hot pink, odd eyes (pink and blue, see ODD_EYE)
        C.Theme("Disco, Occasionally", "#f6f3f8", "#ebe6f0", "#ffffff", "#fcfbfe", "#e9e3ef", "#1f1a2b", "#4b4360", "#9d94b0", "#5f5672", "#c2185b", "#d6336c",
            style = C.GLAM, green = "#2f6b3a", red = "#a8231f", blue = "#2c5a8c"),
        // Cosmic style: deep space, starlight text, violet light; the eyes drift through the spectrum
        C.Theme("Shine On",         "#07070f", "#04040a", "#020206", "#10101e", "#1a1a2e", "#ecebf7", "#a9a8c6", "#55547a", "#8c8bab", "#9d8cff", "#ff6f91",
            style = C.COSMIC, green = "#8be9a8", red = "#ff8a9a", blue = "#8fb8ff"),
        // Aero style: a bright sky, frosted glass, glossy aqua; the colours here are the glass tints
        C.Theme("Furtiger Aero",    "#e4f4fd", "#d3ecfb", "#fdfeff", "#f5fbff", "#d6ecfa", "#0a2540", "#2c5070", "#86aac4", "#335c7e", "#0a63ae", "#16b8d0",
            style = C.AERO, green = "#17692d", red = "#b42318", blue = "#0b5cad"),
        // Liminal style: mono-yellow wallpaper, carpet-brown ink, pale fluorescent eyes
        C.Theme("Backrooms",        "#e0cf7c", "#cdb964", "#f8f1cc", "#ebdf9b", "#d2c068", "#26200a", "#463c14", "#a8954a", "#4f4417", "#4a3c0a", "#f2f6ff",
            style = C.LIMINAL, green = "#2c5a1c", red = "#8f2410", blue = "#22437a"),
        // Plaid style: deep space, gold controls, warning-red eyes
        C.Theme("Ludicrous Speed",  "#0d0f1e", "#090a15", "#05060d", "#161a30", "#222846", "#eef0fb", "#aab0d0", "#5e6590", "#8e95ba", "#ffc93c", "#ff5a4f",
            style = C.PLAID, green = "#7ee8a2", red = "#ff8a80", blue = "#8ab8ff"),
        // Term style: pastel on dark, mauve and blue window borders, peach eyes
        C.Theme("Riced",            "#1e1e2e", "#181825", "#11111b", "#313244", "#3b3d52", "#cdd6f4", "#bac2de", "#6c7086", "#a6adc8", "#cba6f7", "#fab387",
            style = C.TERM, green = "#a6e3a1", red = "#f38ba8", blue = "#89b4fa"),
        // MMO style: brown stone, parchment text, orange buttons, yellow eyes
        C.Theme("Old School",       "#2e281d", "#241f16", "#17130c", "#3e3526", "#4f4431", "#f6ecc9", "#e2d3a6", "#7a6a4b", "#c9b98c", "#ff981f", "#ffff00",
            style = C.MMO, green = "#7ee07a", red = "#ff7a6b", blue = "#8ec5ff"),
        // Dig style: cave dark, lamp-orange, crystal-blue eyes
        C.Theme("Deep Dig",         "#14110f", "#0f0c0b", "#0b0908", "#221d19", "#2f2822", "#f1e6d6", "#c2b29b", "#5c5044", "#a89882", "#ffb000", "#64e3ff",
            style = C.DIG, green = "#8be38a", red = "#ff8a7a", blue = "#7fd3ff"),
        // Dual style: silver plastic, a blue accent, pixel-blue eyes
        C.Theme("Dual Screen",      "#e9ecf1", "#dde1e8", "#ffffff", "#fbfcfd", "#d8dde6", "#1d2129", "#424a57", "#9aa2b0", "#535b68", "#2a62c4", "#2a62c4",
            style = C.DUAL, green = "#22702f", red = "#b3261e", blue = "#1f56b0"),
        // Vintage style: aged paper, typewriter ink, oxblood, brass eyes
        C.Theme("Vintage",          "#efe4cc", "#e3d4b4", "#fbf6ea", "#f6eedb", "#e1d1ad", "#2b2116", "#4f3f2c", "#a8936e", "#5a4831", "#7a2e1f", "#b07a1e",
            style = C.VINTAGE, green = "#3e5a25", red = "#8f2414", blue = "#2a4a6e"),
        // Funnies style: newsprint, black ink, comic red, yellow eyes
        C.Theme("Sunday Funnies",   "#f4f0e6", "#e9e3d3", "#ffffff", "#fffdf7", "#e6dfcc", "#141414", "#3a3a3a", "#9a9384", "#4d4a44", "#c8102e", "#f2b705",
            style = C.FUNNIES, green = "#22702f", red = "#a8231f", blue = "#1f56b0"),
        // Kawaii style: blossom pink, soft plum ink, dark round eyes
        C.Theme("Kawaii",           "#fff4f6", "#ffe6ec", "#ffffff", "#fffafb", "#ffdfe7", "#3b2a33", "#6b4f5c", "#d9a8b8", "#7a5a68", "#b8305f", "#3b2a33",
            style = C.KAWAII, green = "#2f7a4a", red = "#b3261e", blue = "#3a5fae"),
        // Other style: storybook night, parchment ink, old gold, a black cat's yellow eyes
        C.Theme("Other Side",       "#1a1416", "#140f11", "#120d0f", "#2a2024", "#3a2c31", "#efe1d6", "#c8b3a6", "#6e5a55", "#ad978f", "#d9a441", "#e8d36a",
            style = C.OTHER, green = "#9ccf8a", red = "#ff8a80", blue = "#9ab8e6"),
        // Lab style: white panels, test blue, an orange eye
        C.Theme("Test Chamber",     "#eef1f3", "#e2e7eb", "#ffffff", "#ffffff", "#dde3e8", "#1c2328", "#3d4850", "#a3adb5", "#4f5b64", "#1a64b0", "#ff8a1f",
            style = C.LAB, green = "#1f7a3a", red = "#b3261e", blue = "#1f5fb0"),
        // Drop style: black, neon pink, lime
        C.Theme("Limited Drop",     "#0e0e0e", "#080808", "#0e0e0e", "#1a1a1a", "#262626", "#f5f5f5", "#c8c8c8", "#5a5a5a", "#a0a0a0", "#ff3df2", "#c6ff00",
            style = C.DROP, green = "#7dffa0", red = "#ff6b6b", blue = "#7ab8ff"),
        // Poly style: deep blue, a bright yellow, green eyes
        C.Theme("64-Bit",           "#101425", "#0b0e1a", "#0b0e1a", "#1b2140", "#262e57", "#f2f4ff", "#b9c0e6", "#4a548a", "#9aa3d0", "#ffcc00", "#3cd06a",
            style = C.POLY, green = "#5ee08a", red = "#ff7a7a", blue = "#7fb2ff"),
        // Meta style: off-white, every theme's colours behind it, a purple that belongs to no one
        C.Theme("Yet Another Theme", "#f2efe9", "#e9e4da", "#ffffff", "#ffffff", "#e6e1d8", "#1f1c18", "#45403a", "#b5ada0", "#57514a", "#5b34c2", "#5b34c2",
            style = C.META, green = "#1f7a3a", red = "#b3261e", blue = "#1f5fb0"),
        // The themes below describe themselves in Looks.kt: their pictures, meters, pins and words
        C.Theme("Geode",            "#120b1c", "#0d0815", "#0a0610", "#1e1430", "#2b1d44", "#efe6ff", "#c4b4e6", "#5e4a85", "#a493c9", "#b77cff", "#7cf2ff",
            style = C.GEODE, green = "#8be9a8", red = "#ff8a9a", blue = "#8fb8ff"),
        C.Theme("Coffee Shop",      "#f3ebe0", "#e8dccb", "#fffaf3", "#fbf5ec", "#e6d8c3", "#2e2016", "#53402f", "#b39a80", "#5f4a37", "#8a4b22", "#c98a3a",
            style = C.COFFEE, green = "#2f6b3a", red = "#a8231f", blue = "#2c5a8c"),
        C.Theme("Vaporwave",        "#1a1033", "#140c28", "#0f0920", "#26174a", "#35205f", "#fbe9ff", "#e0b9f2", "#6f4a9a", "#c39be0", "#ff71ce", "#01cdfe",
            style = C.VAPOR, green = "#05ffa1", red = "#ff8a9a", blue = "#7ad6ff"),
        C.Theme("Garage Rock",      "#16130f", "#110f0c", "#0d0b09", "#231e18", "#30291f", "#f2e9dc", "#c9bba6", "#5a4e3e", "#a89a85", "#e0b33c", "#ff6a3d",
            style = C.GARAGE, green = "#8be38a", red = "#ff8a7a", blue = "#8ec5ff"),
        C.Theme("Toolpath",         "#0b2a4a", "#082240", "#061a33", "#103458", "#16426e", "#eaf4ff", "#b5d3f2", "#4a77a6", "#98bde3", "#ffd54a", "#7fe3ff",
            style = C.CNC, green = "#8be9a8", red = "#ff9a9a", blue = "#9cc8ff"),
        C.Theme("Campfire",         "#0d1410", "#09100c", "#060b08", "#16211b", "#213027", "#f3ead9", "#cbbfa8", "#56664f", "#a89f8a", "#ff9f43", "#ffd166",
            style = C.CAMP, green = "#9ccf8a", red = "#ff8a80", blue = "#9ab8e6"),
        C.Theme("Deep Sea",         "#020b16", "#010811", "#01060c", "#08192c", "#0e243d", "#dff4ff", "#9cc6e0", "#2f5574", "#7fa9c6", "#3cf0d0", "#3cf0d0",
            style = C.ABYSS, green = "#7dffa0", red = "#ff8a8a", blue = "#7ab8ff"),
        C.Theme("Arcade",           "#07060f", "#05040b", "#05040b", "#120f24", "#1c1838", "#f4f2ff", "#c0bbe6", "#4a4580", "#9d97cc", "#ffe14a", "#ff3df2",
            style = C.ARCADE, green = "#7dffa0", red = "#ff7a7a", blue = "#7ab8ff"),
        C.Theme("Cottage Garden",   "#f2f5e9", "#e6ecd8", "#ffffff", "#fbfcf6", "#dfe8cc", "#22301c", "#43553a", "#a3b391", "#4d6044", "#3d7a35", "#6b8f2a",
            style = C.GARDEN, green = "#2f6b2a", red = "#a8231f", blue = "#2c5a8c"),
        C.Theme("Rainy Day",        "#1b2330", "#151c27", "#10161f", "#232d3d", "#2e3a4d", "#e8eef7", "#b3c0d4", "#4e5d75", "#9aa9c2", "#8fb8ff", "#ffcf7a",
            style = C.RAINY, green = "#8be3a0", red = "#ff9a9a", blue = "#9cc3ff"),
        // Long Beach: sand, sea and a sunset, with ska checkers (Beach.kt)
        C.Theme("Long Beach",       "#f8efdc", "#efe2c6", "#fffbf2", "#fffaf0", "#f0e1c0", "#1f2a33", "#3f4d58", "#b9a888", "#5a636d", "#b0400e", "#f2a900",
            style = C.BEACH, green = "#2b7530", red = "#b3261e", blue = "#155e8a"),
        // ASMR Mom: soft pinks and lavender, a parody of whispery ASMR videos (Asmr.kt)
        C.Theme("ASMR Mom",         "#f7eef4", "#ecdfe9", "#fffafd", "#fffbfd", "#efe0ea", "#2e2430", "#574a5a", "#c3b0c0", "#6b5c6d", "#9b3d78", "#e0a030",
            style = C.ASMR, green = "#2b7342", red = "#ab2846", blue = "#3a5aa0"),
        // Little Door: an old house at night with a small door in the wallpaper (Door.kt)
        C.Theme("Little Door",      "#1b1a33", "#15142b", "#100f24", "#25234a", "#302d5a", "#eee8ff", "#c6bfe6", "#5e5785", "#a8a0d6", "#f4a259", "#ffc94d",
            style = C.DOOR, green = "#7fd8a0", red = "#ff8a9a", blue = "#9ab8ff"),
        // Bricks: snap-together toy bricks on a light grey plate (Bricks.kt)
        C.Theme("Bricks",           "#eef0f2", "#e3e6ea", "#ffffff", "#ffffff", "#e3e6ea", "#1d2228", "#3c434c", "#aab2bc", "#56606b", "#c0102c", "#ffcd00",
            style = C.BRICKS, green = "#1f7436", red = "#b3121f", blue = "#0d5aa7"),
        // Blocks: a blocky voxel survival world (Blocks.kt)
        C.Theme("Blocks",           "#1c1f1a", "#161914", "#10120e", "#262b23", "#31382d", "#eef2e6", "#c9d1bd", "#5a6452", "#a6b098", "#6cc04a", "#ffd84a",
            style = C.BLOCKS, green = "#7bd36a", red = "#ff7a6a", blue = "#7ab8ff"),
        // Issue One: a bold superhero comic (Cape.kt)
        C.Theme("Issue One",        "#f4ebd3", "#ffd23f", "#ffffff", "#fffaf0", "#fde7a0", "#141414", "#33312c", "#b9ad8e", "#575040", "#1d4ba3", "#ffd23f",
            style = C.CAPE, green = "#1b6e2a", red = "#c0122c", blue = "#1d4ba3"),
        // All Smiles: a bright, surreal cheer theme (Smiles.kt)
        C.Theme("All Smiles",       "#fdf6e3", "#ffd21f", "#ffffff", "#ffffff", "#fff3b8", "#1a1405", "#4a4420", "#c9b98a", "#5f5838", "#c41e1e", "#1a1a1a",
            style = C.SMILE, green = "#1b6e2a", red = "#b71c1c", blue = "#0d47a1"),
        // Ocarina: a fantasy adventure at twilight (Song.kt)
        C.Theme("Ocarina",          "#0e1a16", "#0a1310", "#0a1310", "#162720", "#20372d", "#f3ecd3", "#cfc6a6", "#4f6a5c", "#a9a185", "#e6b84a", "#ffd76a",
            style = C.SONG, green = "#86d67c", red = "#ff8f7f", blue = "#8fbcff")
    )

    /** One line about each theme, shown under its name in the picker. */
    val THEME_DESC = mapOf(
        "Amber eyes" to "The original: near-black, sharp edges, amber eyes.",
        "Green eyes" to "The original look, with green eyes.",
        "Blue eyes" to "The original look, with blue eyes.",
        "Copper eyes" to "The original look, with copper eyes.",
        "Yellow and black" to "The original look in hazard yellow.",
        "Worship" to "Candlelit ritual: serif type, a sigil, and an altar screen.",
        "Merseybeat" to "Light 60s pop: cream paper, a spinning record, a submarine.",
        "Paper" to "An e-ink screen: grey paper, ink and page-turn flashes.",
        "Christmas" to "Snow, twinkling lights and a cat in a Santa hat.",
        "Disco, Occasionally" to "Light 70s disco: a mirror ball, glitter and a feather boa.",
        "Shine On" to "70s space rock: stars, a moon, a flying pig, a secret dark side.",
        "Furtiger Aero" to "Mid-2000s gloss: sky, bubbles, glass panels and an aquarium.",
        "Backrooms" to "Endless yellow office rooms, buzzing lights and a maze.",
        "Ludicrous Speed" to "A space-movie parody: warp stars and a camper van in orbit.",
        "Riced" to "A riced Linux desktop: tiling borders, a status bar, a shell.",
        "Old School" to "An old fantasy MMO: stone panels, XP drops and skills.",
        "Deep Dig" to "Space miners in a glowing cave, with flares and a mining run.",
        "Dual Screen" to "A two-screen handheld: pixel art up top, a doodle pad below.",
        "Vintage" to "Sepia and film grain, a typewriter and a telegraph key.",
        "Sunday Funnies" to "The Sunday comics: inked panels and a daily strip.",
        "Kawaii" to "Pastel cherry blossoms, a mascot and a daily fortune.",
        "Other Side" to "A dark storybook with a creepier version hiding behind it.",
        "Test Chamber" to "A white testing lab with portals and a passive-aggressive AI.",
        "Limited Drop" to "A loud streetwear shop: stickers, today's shirt, a design lab.",
        "64-Bit" to "Early 3D: a low-poly cat, foggy checkerboards, a cartridge.",
        "Yet Another Theme" to "A theme about this app having far too many themes.",
        "Geode" to "Dark amethyst, and crystals to grow and ring.",
        "Coffee Shop" to "Latte colours and a barista shift to work.",
        "Vaporwave" to "Pink-and-teal 90s mall nostalgia, and a mixtape that plays.",
        "Garage Rock" to "Amps, a tour van and a jam session. 90s alt-rock nods.",
        "Toolpath" to "Blueprints and CNC, with a G-code sandbox.",
        "Campfire" to "Night woods, a canoe, and marshmallows to toast.",
        "Deep Sea" to "Glowing creatures and a dive to the deepest trench.",
        "Arcade" to "Neon cabinets, high scores and Snake.",
        "Cottage Garden" to "Watercolour greens and a garden that grows in real time.",
        "Rainy Day" to "Rain on the window, tea, and a foggy pane to draw on.",
        "Long Beach" to "90s ska-punk beach: a dalmatian, and a dub sound system.",
        "ASMR Mom" to "A parody of whispery ASMR videos, starring a doting mom.",
        "Little Door" to "A spooky storybook house with a small door in the wallpaper.",
        "Bricks" to "Snap-together toy bricks: a cat that builds itself, and a plate to build on.",
        "Blocks" to "A blocky voxel world: dig down, craft better picks, find diamonds.",
        "Issue One" to "The whole app becomes a superhero comic: newsprint pages, halftone dots, comic lettering, notes as panels, a costume lab, a letters page, and Sky Patrol, an arcade game (no gore).",
        "All Smiles" to "The whole app turns into a tiny company that makes people smile: wobbly cartoons on photo-real rooms, client files, a waiting room with hold music, and an arcade game.",
        "Ocarina" to "The whole app becomes a fantasy adventure: a low-poly world that follows the real time of day and the seasons, notes as quest scrolls, a playable ocarina whose songs change things, a treasure chest, The Shrine (a dungeon), a fishing pond, Mossback's cart full of hats and gear, a bestiary, and an adventure log with quests and ranks."
    )

    /** How the picker groups the themes. Every theme is in exactly one group. */
    val THEME_GROUPS = listOf(
        "Classic" to listOf("Amber eyes", "Green eyes", "Blue eyes", "Copper eyes", "Yellow and black"),
        "Music" to listOf("Worship", "Merseybeat", "Disco, Occasionally", "Shine On", "Garage Rock", "Vaporwave", "Long Beach"),
        "Games and toys" to listOf("Old School", "Deep Dig", "Dual Screen", "64-Bit", "Test Chamber", "Arcade", "Bricks", "Blocks", "Issue One", "Ocarina"),
        "Screens and tech" to listOf("Paper", "Furtiger Aero", "Riced", "Toolpath"),
        "Places and moods" to listOf("Christmas", "Vintage", "Geode", "Coffee Shop", "Campfire", "Deep Sea", "Cottage Garden", "Rainy Day"),
        "Stories and strange" to listOf("Backrooms", "Ludicrous Speed", "Sunday Funnies", "Other Side", "Little Door"),
        "Just silly" to listOf("Kawaii", "Limited Drop", "Yet Another Theme", "ASMR Mom", "All Smiles")
    )

    // ------------------------------------------------------------------ paper (e-ink) theme
    /** How soft the Paper theme's ink looks, in dp. 0 = sharp; 0.3 to 0.6 is a slight fuzz. Android 12 and up. */
    const val PAPER_FUZZ = 0.35f

    /** Paper grain, 0 to 40. 0 = smooth. */
    const val PAPER_GRAIN = 16

    /** A quick dark-then-light flash when you change screens, like an e-reader turning a page. */
    const val PAPER_FLASH = true

    /** A faint ghost of the last screen that fades away after a page turn. */
    const val PAPER_GHOST = true

    // ------------------------------------------------------------------ Disco, Occasionally theme
    /** The cat's second eye in Disco, Occasionally (the first is the theme's eye colour). */
    const val ODD_EYE = "#2f6fd6"

    /** Silver glitter that twinkles behind the app in Disco, Occasionally (also a switch in Settings). */
    const val GLITTER = true

    // ------------------------------------------------------------------ Backrooms theme
    /** The lights flicker behind the app now and then (also a switch in Settings). */
    const val FLICKER = true

    // ------------------------------------------------------------------ Furtiger Aero theme
    /** The sky behind everything, top to bottom: deep sky, pale sky, a white haze, then grass. */
    val AERO_SKY = listOf("#5db7ef", "#9ad6f7", "#d3eefc", "#eef9ff", "#f1fbf1", "#c5ea9f", "#7fc957")

    /** Bubbles, clouds and light ribbons drifting behind the app (also a switch in Settings). */
    const val AERO_MOTION = true

    /** How many bubbles rise behind the app at once. */
    const val AERO_BUBBLES = 14

    /** How many fish live in the aquarium. */
    const val AQUARIUM_FISH = 7

    /** The cat sees itself in the glossy floor, like everything in 2007. */
    const val AERO_REFLECTION = true

    // ------------------------------------------------------------------ Shine On theme
    /** The cat's eyes drift slowly through every colour in Shine On. false = they stay the eye colour. */
    const val SPECTRUM_EYES = true

    /** Seconds for the eyes to go once round the colour wheel. */
    const val SPECTRUM_SECONDS = 40

    /** Stars twinkling behind the app in Shine On (also a switch in Settings). */
    const val STARS = true

    /** How many stars. */
    const val STAR_COUNT = 90

    /** The laser colours on the dark side, in the order a tap steps through them. */
    val LASERS = listOf("#39ff88", "#3de0ff", "#9d6bff", "#ff4fd8", "#ff4b4b", "#ffc23d", "#f4f2ff")

    /** The focus timer's lengths on the dark side, in minutes. */
    val TIMER_MINUTES = listOf(5, 15, 25, 50)

    // ------------------------------------------------------------------ Christmas theme
    /** Snow falling behind the app (can also be turned off in Settings). */
    const val SNOW = true

    /** How many snowflakes are on screen at once. */
    const val SNOWFLAKES = 46

    /** The colours of the string of lights under the title, in order. */
    val LIGHTS = listOf("#ff5a5f", "#ffd166", "#5ad48a", "#6cb6ff", "#ff9ff3")

    // ------------------------------------------------------------------ words
    // Each line is what the app says. Lines written with r(...) can have extra wording for
    // Worship (ritual =), Merseybeat (pop =), Paper (paper =), Christmas (festive =) and
    // Disco, Occasionally (glam =), Shine On (cosmic =), Furtiger Aero (aero =), Backrooms
    // (liminal =) and Ludicrous Speed (plaid =).
    // Any left out use the first, normal one.
    object Say {
        private fun r(normal: String, ritual: String = normal, pop: String = normal, paper: String = normal, festive: String = normal, glam: String = normal, cosmic: String = normal, aero: String = normal, liminal: String = normal, plaid: String = normal,
                      term: String = normal, mmo: String = normal, dig: String = normal, dual: String = normal,
                      vintage: String = normal, funnies: String = normal, kawaii: String = normal,
                      other: String = normal, lab: String = normal, drop: String = normal, poly: String = normal, meta: String = normal) = when {
            C.ritual -> ritual
            C.pop -> pop
            C.paper -> paper
            C.festive -> festive
            C.glam -> glam
            C.cosmic -> cosmic
            C.aero -> aero
            C.liminal -> liminal
            C.plaid -> plaid
            C.term -> term
            C.mmo -> mmo
            C.dig -> dig
            C.dual -> dual
            C.vintage -> vintage
            C.funnies -> funnies
            C.kawaii -> kawaii
            C.other -> other
            C.lab -> lab
            C.drop -> drop
            C.poly -> poly
            C.meta -> meta
            else -> normal
        }

        /** Disco, Occasionally's greeting follows the day, and the night out. */
        private val glamHello: String get() = when (hour) {
            in 5..10 -> "Daylight. The cat's up and golden."
            in 11..16 -> "Ready, steady, go. The cat's all ears."
            in 17..21 -> "Late night talking? The cat's all ears."
            else -> "Disco, occasionally. The cat's still out."
        }

        private val hour get() = java.time.LocalTime.now().hour

        private val labHello: String get() = Lab.LINES[(hour + java.time.LocalDate.now().dayOfMonth) % Lab.LINES.size]
        private val metaHello: String get() = listOf(
            "There are ${C.THEMES.size} themes. This is one of them.",
            "You picked the theme about themes. Bold.",
            "This theme was themed after the other themes.",
            "Fun fact: you can change the theme. You did.",
            "Theme ${C.THEMES.size}. Nobody asked for it. Here it is."
        )[(hour + java.time.LocalDate.now().dayOfMonth) % 5]
        private val vintageHello: String get() = when (hour) {
            in 5..10 -> "Good morning. The cat has read the paper."
            in 11..16 -> "Good afternoon. The cat is at its desk."
            in 17..21 -> "Good evening. The wireless is on."
            else -> "Burning the midnight oil? The cat is too."
        }
        private val funniesHello: String get() = when (hour) {
            in 5..10 -> "Morning edition! The cat's on page one."
            in 11..16 -> "Afternoon edition. Still no plot."
            in 17..21 -> "Evening edition. The cat filed its story."
            else -> "Late edition. The presses never sleep."
        }
        private val kawaiiHello: String get() = when (hour) {
            in 5..10 -> "Ohayou! (Good morning!) Mochi's awake."
            in 11..16 -> "Konnichiwa! (Hello!) Mochi's all ears."
            in 17..21 -> "Konbanwa! (Good evening!) Mochi's waiting."
            else -> "Oyasumi… (Good night…) Mochi's still up."
        }
        private val termHello: String get() = when (hour) {
            in 5..10 -> "good morning. the cat is idling at 0% cpu."
            in 11..16 -> "uptime: all day. the cat is listening on nfc0."
            in 17..21 -> "evening. time to edit some dotfiles."
            else -> "3am rice session? the cat approves."
        }
        private val mmoHello: String get() = when (hour) {
            in 5..10 -> "A new day dawns. The cat is ready to adventure."
            in 11..16 -> "Welcome back, adventurer. The cat is ready."
            in 17..21 -> "The taverns are filling up. The cat's all ears."
            else -> "Night grinding? The cat's still logged in."
        }
        private val digHello: String get() = when (hour) {
            in 5..10 -> "Rock and stone! Morning shift's starting."
            in 11..16 -> "Rock and stone! The cat's ready to dig."
            in 17..21 -> "Last drop of the day. The cat's got the flares."
            else -> "Night shift. Light a flare, the cat's down here."
        }
        private val dualHello: String get() = when (hour) {
            in 5..10 -> "Good morning! Press START."
            in 11..16 -> "Ready to play. The cat's on the top screen."
            in 17..21 -> "Evening session. The cat saved its spot."
            else -> "Past bedtime? Play under the covers."
        }

        /** Ludicrous Speed: the faster the day goes, the faster the ship. */
        private val plaidHello: String get() = when (hour) {
            in 5..10 -> "Light speed's too slow. The cat's all ears."
            in 11..16 -> "Ridiculous speed. The cat's strapped in."
            in 17..21 -> "Prepare for ludicrous speed. Fasten your seatbelt."
            else -> "May the Schwartz be with you. The cat's still up."
        }

        /** Backrooms: the lights never change, but you do. */
        private val liminalHello: String get() = when (hour) {
            in 5..10 -> "It's morning somewhere. Not here. The cat's waiting."
            in 11..16 -> "The lights are humming. The cat's somewhere nearby."
            in 17..21 -> "This hallway looks different. The cat's listening."
            else -> "The lights never turn off here. The cat's still up."
        }

        /** Furtiger Aero's greeting: always a nice day somewhere. */
        private val aeroHello: String get() = when (hour) {
            in 5..10 -> "Good morning! Clear skies and fresh notes."
            in 11..16 -> "Bright and breezy. The cat's all ears."
            in 17..21 -> "Golden hour. The cat's watching for your card."
            else -> "Screensaver hours. The cat's still up."
        }

        /** Shine On's greeting turns with the sky. */
        private val cosmicHello: String get() = when (hour) {
            in 5..10 -> "Breathe. The cat's coming back to life."
            in 11..16 -> "Time is ticking. The cat's all ears."
            in 17..21 -> "Shine on. The cat's watching the sky."
            else -> "Echoes. The cat's on the dark side."
        }

        /** Merseybeat's greeting changes through the day. */
        private val popHello: String get() = when (hour) {
            in 5..10 -> "Here comes the sun. The cat's all ears."
            in 11..16 -> "Good day, sunshine. The cat's all ears."
            in 17..21 -> "After a hard day's night? The cat's all ears."
            else -> "Blackbird hours. The cat's still up."
        }

        /** Worship's greeting: the ritual hours are after sundown. */
        private val ritualHello: String get() = when (hour) {
            in 6..16 -> "The cat is listening."
            in 17..21 -> "Sundown. The ritual hour approaches."
            else -> "The night does not belong to you alone."
        }

        /** Christmas counts the sleeps. */
        private val festiveHello: String get() {
            val today = java.time.LocalDate.now()
            var xmas = java.time.LocalDate.of(today.year, 12, 25)
            if (today.isAfter(xmas)) xmas = xmas.plusYears(1)
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, xmas)
            return when {
                days == 0L -> "Merry Christmas! The cat got you a sock."
                today.monthValue == 12 && today.dayOfMonth > 25 -> "Happy holidays. The cat's still full."
                days == 1L -> "Christmas Eve! One more sleep."
                else -> "The cat's waiting up. $days sleeps till Christmas."
            }
        }

        // home and cards
        val HOME_TITLE get() = Looks.say("HOME_TITLE") ?: r("Hold a card to your phone", "Present your card", "Pop your card on the phone", festive = "Hold a card to the phone", glam = "Hold your card close", cosmic = "Hold a card up to the light", aero = "Tap your card to begin", liminal = "Hold a card to your phone. Stay close.", plaid = "Hold a card to the phone. Buckle up.", term = "$ hold a card to the phone", mmo = "Use card on phone", dig = "Hold a card to the phone, miner", dual = "Touch the card to the phone", vintage = "Kindly hold a card to the telephone", funnies = "HOLD A CARD TO THE PHONE!", kawaii = "Hold a card to the phone ♡", other = "Hold a card to the phone, if you dare", lab = "Please hold a card to the phone", drop = "TAP YOUR CARD TO COP", poly = "PRESS START (OR HOLD A CARD)", meta = "Hold a card to the phone (in any theme)")
        val HOME_SUB get() = Looks.say("HOME_SUB") ?: r("The cat's watching for it.", ritualHello, popHello, "The cat's reading over your shoulder.", festiveHello, glamHello, cosmic = cosmicHello, aero = aeroHello, liminal = liminalHello, plaid = plaidHello, term = termHello, mmo = mmoHello, dig = digHello, dual = dualHello, vintage = vintageHello, funnies = funniesHello, kawaii = kawaiiHello, other = "Once upon a time, a cat waited for a card.", lab = labHello, drop = "New drop every day. Gone at midnight. (It comes back.)", poly = "Now in full 3D. The cat has 12 polygons.", meta = metaHello)
        const val SAME_CARD_OPEN = "Same card. It's already open."
        const val SAME_CARD_LOCKED = "Same card. Unlock it below."
        const val CARD_DURING_TOUR = "Card spotted. It opens after the tour."
        const val READ_FAILED = "Couldn't read that one. Hold the card still and try again."
        const val NFC_OFF = "NFC is off. Turn it on to use your cards."
        const val NO_NFC = "This phone has no NFC, so it can't read cards."
        const val UNNAMED_CARD = "Unnamed card"

        // setting up and unlocking
        val SETUP_TITLE get() = Looks.say("SETUP_TITLE") ?: r("Set up this card", "Bind this card", "Ticket to ride: set up this card", festive = "Wrap up a new card", glam = "A new card, a new era", cosmic = "Welcome to the machine: set up this card", aero = "Welcome! Let's set up this card", liminal = "An empty card. Set it up", plaid = "Pick a combination (not 1-2-3-4-5)", term = "mkfs: set up this card", mmo = "Create your character: set up this card", dig = "New mission: set up this card", dual = "New save file: set up this card", vintage = "A fresh card: set it up", funnies = "A brand-new card! Set it up", kawaii = "Yoroshiku! (Nice to meet you!) Set up this card")
        const val SETUP_SUB = "Your notes are encrypted with this password before they touch the card."
        const val SETUP_NOTE = "There's no password reset, so pick something you'll remember."
        const val WEAK_TIP = "Tip: 3–4 random words are much harder to guess."
        val CARD_READY get() = r("Card's ready. Write something, then tap Save.", "The card is bound. Write, then offer it to the card.",
            "Card's ready. Write something, then press it with Save.", festive = "Card's ready. Write something, then tap Wrap.", glam = "Card's ready. Write something, then tap Save ♡.", aero = "All set! Write something, then tap Save.")
        val LOCKED_TITLE get() = Looks.say("LOCKED_TITLE") ?: r("This card is locked", "This card is sealed", "Under lock and key", festive = "No peeking till you unlock it", glam = "Behind the velvet rope", cosmic = "Behind the wall", aero = "Locked under glass", liminal = "This door is locked", plaid = "Protected by a combination", term = "sudo: this card is locked", mmo = "This card is locked", dig = "Sealed in rock", dual = "Save file locked", vintage = "Under lock and key", funnies = "To be continued… (it's locked)", kawaii = "Locked ♡")
        val WRONG_PASSWORD get() = Looks.say("WRONG_PASSWORD") ?: r("Hmm, that's not this card's password.", "The seal does not yield.",
            "Help! That's not this card's password.", festive = "Naughty list. That's not this card's password.", glam = "Sign of the times: that's not this card's password.", cosmic = "Hey you, that's not this card's password.", aero = "Oops! That's not this card's password.", liminal = "That door doesn't open. Wrong password.", plaid = "Wrong combination. That's not this card's password.", term = "Permission denied. That's not this card's password.", mmo = "Nothing interesting happens. That's not this card's password.", dig = "Dense rock. That's not this card's password.", dual = "Error! That's not this card's password.", vintage = "Wrong password, I'm afraid.", funnies = "Rats. That's not this card's password.", kawaii = "Gomen! (Sorry!) That's not this card's password.", other = "That's not the password. Something giggles.", lab = "Incorrect. That is not this card's password. This has been noted.", drop = "Wrong password. Restock in 24 hours.", poly = "Wrong password. Try blowing on the card.", meta = "Wrong password. Have you tried a different theme?")
        const val FP_OTHER_CARD = "Your fingerprint has another card's password saved. Type this card's password once."
        const val FP_OFFER_TITLE = "Use fingerprint for this card too?"
        const val FP_OFFER_SUB = "Each card keeps its own saved password, so this won't change your other cards."
        const val FP_UPDATE_TITLE = "Update fingerprint for this card?"
        const val FP_UPDATE_SUB = "The saved password didn't open this card. Save the one you just typed instead?"

        // saving
        val SAVE_BUTTON get() = r("Save", "Offer", "Press", festive = "Wrap", glam = "Save ♡")
        val UNSAVED_SOME get() = r("Not on the card yet", "Not yet offered to the card", "Not pressed yet", festive = "Not wrapped yet")
        val UNSAVED_ONE get() = r("1 change not on the card yet", "1 change awaits the card", "1 change not pressed yet", festive = "1 change not wrapped yet")
        val UNSAVED_MANY get() = r("%d changes not on the card yet", "%d changes await the card", "%d changes not pressed yet", festive = "%d changes not wrapped yet")
        val EDITOR_ON_CARD get() = r("On card", "Kept", "On the record", festive = "Wrapped", glam = "On the card ♡")
        val EDITOR_DRAFT get() = r("Not saved yet", "Awaiting", "Not pressed yet", festive = "Not wrapped yet")
        val SAVE_PREPARING get() = Looks.say("SAVE_PREPARING") ?: r("Getting ready…", "Preparing the offering…", "Tuning up…", festive = "Finding the tape…", glam = "Ready, steady, go…", cosmic = "Breathe…", aero = "Polishing…", liminal = "Listening to the hum…", plaid = "Preparing for ludicrous speed…", term = "Building…", mmo = "You begin crafting…", dig = "Calling the drop pod…", dual = "Saving…", vintage = "Winding the ribbon…", funnies = "Inking…", kawaii = "Wrapping it up nicely…")
        const val SAVE_PREPARING_SUB = "Encrypting your notes."
        val SAVE_WAITING get() = r("Hold your card to the phone", "Present your card", "Pop your card on the phone", glam = "The waiting game: hold your card close")
        val SAVE_WAITING_SUB get() = r("Keep it still until it buzzes.", "Hold it still. The cat is listening.", "Hold still while it spins up.")
        val SAVE_WRITING get() = Looks.say("SAVE_WRITING") ?: r("Writing… keep it still", "The token is being laid down…", "Recording at Studio Two… keep it still", festive = "Wrapping… keep it still", glam = "Saving… keep it still, superstar", cosmic = "Writing… keep it still. Time's ticking.", plaid = "Writing… fasten your seatbelt", term = "Writing… don't pull the plug", mmo = "You carefully inscribe the notes onto the card…", dig = "Depositing… keep it still", dual = "Saving. Don't turn off the power.", vintage = "Typing it up… do keep still", funnies = "Rolling the presses… keep it still", kawaii = "Saving… keep it still ♡")
        val SAVED get() = Looks.say("SAVED") ?: r("Saved. Purr.", "Your offering has been received.", "Pressed. Smashing!", "Saved. The ink's dry.", "Wrapped and under the tree.", glam = "Sealed with a kiss.", cosmic = "Saved. Shine on.", aero = "Saved! Crystal clear.", liminal = "Saved. The lights flickered.", plaid = "Saved at ludicrous speed.", term = "Saved. Exit code 0.", mmo = "Your notes have been saved.", dig = "Rock and stone!", dual = "Saved! Your progress is safe.", vintage = "Saved. Filed away for posterity.", funnies = "Saved! *ka-chunk*", kawaii = "Saved! Otsukare~ (Good work!)", other = "Saved. The story continues.", lab = "Saved. Statistically, that makes you above average.", drop = "Saved. Copped.", poly = "Saved. Do not remove the card.", meta = "Saved. (This message looks the same in every theme. Well, not really.)")
        val SAVED_SUB get() = Looks.say("SAVED_SUB") ?: r("Your notes are tucked away on the card.", "The notes rest on the card.", "Your notes are on the record.", festive = "Your notes are tucked away on the card.", glam = "Kiss all the time. Save, occasionally.", cosmic = "Another note in the wall.", aero = "Your notes are safe and sound on the card.", liminal = "Your notes are on the card. Somewhere.", plaid = "Your notes are on the card. Smoke if you got 'em.", term = "$ sync && echo done", mmo = "+1,000 Notecrafting xp", dig = "Notes deposited on the card.", dual = "You can turn off the power now. (Please don't.)", vintage = "Your notes are on the card, in triplicate. (Well, once.)", funnies = "Your notes made the morning edition.", kawaii = "Your notes are safe on the card ♡", lab = "Testing will continue.", drop = "Your notes are in the cart. The cart is the card.", poly = "Your notes are safe in the save file.")
        const val SAVE_FAILED = "Couldn't save"
        const val TOO_BIG = "That's more than this card holds (%d bytes). Trim a note or turn off a card plugin."
        const val OTHER_CARD = "This card has different notes or another password. Unlock it first, or wipe it."
        const val SWITCHED_CARD_TITLE = "Some changes aren't on a card yet"

        // backups
        const val BACKUP_TITLE = "Back up to another card"
        const val BACKUP_ROW = "Back up to another card"
        const val BACKUP_SAVE_FIRST = "Save first, so the backup has your latest notes."
        val BACKUP_WAITING get() = r("Hold the backup card to the phone", "Present the second card", "Get back: hold the backup card to the phone")
        const val BACKUP_WAITING_SUB = "Use a blank card, or an older backup of this one."
        val BACKED_UP get() = Looks.say("BACKED_UP") ?: r("Backed up. Nine lives.", "The notes now rest on two cards.", "Backed up. Two of us now.", "Backed up. A second copy.", "Backed up. One for the stocking.", glam = "Backed up. Together, together.", cosmic = "Backed up. Us and them.", aero = "Backed up! Two cards, one sky.", liminal = "Backed up. Same room, twice.", plaid = "Backed up. Merchandising!", term = "Backed up. rsync complete.", mmo = "Backed up. Your notes are safe in the bank.", dig = "Backed up. Leave no note behind.", dual = "Backed up to a second cartridge.", vintage = "Backed up. A carbon copy.", funnies = "Backed up. Reprinted in the late edition.", kawaii = "Backed up! Two cards, best friends.")
        const val BACKED_UP_SUB = "It opens with the same password. Keep it somewhere safe."
        const val BACKUP_SAME_CARD = "That's the same card. Use a different one for the backup."
        const val BACKUP_OTHER = "That card has other notes on it. Wipe it first if you want it as a backup."
        const val BACKUP_NEVER = "Never"
        const val BACKUP_STALE = "Your latest save isn't on the backup yet."

        // wiping
        const val WIPE_TITLE = "Wipe a card?"
        const val WIPE_SUB = "Erases everything on the card you tap next. This can't be undone."
        val WIPE_WAITING get() = r("Hold the card to wipe it", "Present the card to be cleansed")
        val WIPED get() = Looks.say("WIPED") ?: r("Card wiped. Clean slate.", "This place became its tomb. The card is cleansed.", "Hello, goodbye. Card wiped.", "Card wiped. A clean page.", "Card wiped. Clean as fresh snow.", glam = "Card wiped. As it was.", cosmic = "Card wiped. Wish you were here.", aero = "Card wiped. Fresh as morning dew.", liminal = "Card wiped. Nothing here but carpet.", plaid = "Card wiped. Combed clean.", term = "rm -rf card/* done. Clean slate.", mmo = "You drop everything. The card is empty.", dig = "Card wiped. Mined clean.", dual = "Card wiped. New game.", vintage = "Card wiped. A fresh sheet.", funnies = "Card wiped. Fresh newsprint.", kawaii = "Card wiped. A fresh start ♡", other = "Card wiped. The page is blank again.", lab = "Card wiped. Like it never happened. Officially.", drop = "Card wiped. Sold out.", poly = "Card wiped. All save data erased.", meta = "Card wiped. The themes remain.")
        const val WIPED_SUB = "Set it up again with a new password whenever you like."

        // notes
        val EMPTY_TITLE get() = Looks.say("EMPTY_TITLE") ?: r("No notes yet", "Silence.", "Blank side.", "A blank page", "Nothing under the tree yet", glam = "Nothing here yet", cosmic = "Is there anybody out there?", aero = "A fresh start", liminal = "Nothing here. Just rooms.", plaid = "Nothing here yet", term = "ls: no notes yet", mmo = "Your pack is empty", dig = "No notes. Just rock.", dual = "No save data", vintage = "Not a word yet", funnies = "Today's edition is blank", kawaii = "Nothing here yet ♡", other = "An empty storybook", lab = "No test results", drop = "Nothing in stock", poly = "No save data", meta = "No notes. Plenty of themes, though.")
        val EMPTY_SUB get() = Looks.say("EMPTY_SUB") ?: r("Tap + and write the first one.", "Tap + to begin.", "Tap + to lay down the first track.", "Tap + to write the first line.", "Tap + to wrap up the first one.", glam = "Kiss all the time. Write, occasionally. Tap + to start.", cosmic = "Tap + to write the first one.", aero = "Tap + to write your first note.", liminal = "Tap + to leave a note on the wall.", plaid = "Tap + to get this ship on the road.", term = "Tap + to touch the first one.", mmo = "Tap + to craft your first note.", dig = "Tap + to start digging.", dual = "Tap + to start a new note.", vintage = "Tap + to type the first page.", funnies = "Tap + to write the first panel.", kawaii = "Tap + to write something cute.")
        val BURNED get() = Looks.say("BURNED") ?: r("Poof. That note's gone. Save to clear it from the card.", "It has burned. Save to finish the rite.",
            "Gone, like yesterday. Save to clear it from the card.", festive = "Up the chimney. Save to clear it from the card.", glam = "Gone, like daydreaming. Save to clear it from the card.", cosmic = "Gone to the dark side. Save to clear it from the card.", aero = "Popped like a bubble. Save to clear it from the card.", liminal = "It noclipped away. Save to clear it from the card.", plaid = "It went plaid. Save to clear it from the card.", term = "shred -u done. Save to clear it from the card.", mmo = "The note crumbles to dust. Save to clear it from the card.", dig = "Blown up. Save to clear it from the card.", dual = "Erased. Save to clear it from the card.", vintage = "Burned, as instructed. Save to clear it from the card.", funnies = "POOF! Save to clear it from the card.", kawaii = "Poof~ Save to clear it from the card.", other = "It vanished between the pages. Save to clear it from the card.")
        const val DELETED = "Note deleted."
        const val REPEATS_RESET = "Fresh start: your repeating checklists reset. Save to keep it."
        const val COPIED = "Copied. It clears itself in a minute."
        const val PASSWORD_SET = "New password ready. Save to put it on the card."
        val PINNED get() = Looks.say("PINNED") ?: r("Pinned", "Anointed", "Forever", "Bookmarked", "On top of the tree", glam = "Adore You", cosmic = "Shine On", aero = "Favourites", liminal = "Marked on the wall", plaid = "Fresh air", term = "pinned/", mmo = "Favourites", dig = "Marked with a flare", dual = "★ Favourites", vintage = "Stamped", funnies = "Front page", kawaii = "Favourites ♡", other = "Bookmarked", lab = "Priority subjects", drop = "Exclusives", poly = "Starred", meta = "Pinned (in every theme)")
        /** The capacity line under the meter: percent, then words left. */
        val ROOM get() = r("%d%% full · about %d words left")
        /** The same, once the card is 80% full or more. */
        val ROOM_TIGHT get() = Looks.say("ROOM_TIGHT") ?: r("%d%% full · about %d words left", "Nearly devoured: %d%% full · about %d words left",
            "Carry that weight: %d%% full · about %d words left", festive = "Stuffed like a stocking: %d%% full · about %d words left", glam = "Nearly a full house: %d%% full · about %d words left", cosmic = "Another brick in the wall: %d%% full · about %d words left", aero = "Tank's nearly full: %d%% full · about %d words left", liminal = "Running out of rooms: %d%% full · about %d words left", plaid = "Running out of air: %d%% full · about %d words left", term = "df: %d%% used · about %d words free", mmo = "Your pack is nearly full: %d%% full · about %d words left", dig = "Cargo nearly full: %d%% full · about %d words left", dual = "Memory nearly full: %d%% full · about %d words left", vintage = "Nearly out of paper: %d%% full · about %d words left", funnies = "Running out of page: %d%% full · about %d words left", kawaii = "Bento's nearly full: %d%% full · about %d words left")

        // search
        val SEARCH_HINT get() = Looks.say("SEARCH_HINT") ?: r("Search titles, text and #tags", "Seek among the notes", "Search here, there and everywhere", glam = "Are you looking yet?", cosmic = "Search any note you like", aero = "Search everything", liminal = "Search the rooms", plaid = "Comb the desert", term = "grep -ri …", mmo = "Search your bank", dig = "Scan for minerals", dual = "Search", vintage = "Search the files", funnies = "Search the paper", kawaii = "Search ♡")
        val SEARCH_START get() = r("Search every note on this card", "Seek, and the card will answer", "Look here, there and everywhere on this card", glam = "Find any note on this card", aero = "Find anything on this card, instantly", plaid = "Comb every note on this card")
        val SEARCH_NONE get() = Looks.say("SEARCH_NONE") ?: r("Nothing matches “%s”", "No token answers to “%s”.", "No “%s” down here. Just a yellow submarine.", festive = "No “%s” under the tree.", glam = "No “%s” on this dance floor. Just watermelon sugar.", cosmic = "Is there anybody out there? No “%s”.", aero = "No “%s” here. Just bubbles.", liminal = "No “%s”. Just more rooms.", plaid = "We combed the desert. No “%s”.", term = "grep: no match for “%s”", mmo = "You don't have any “%s” in your bank.", dig = "Scanner found no “%s”.", dual = "No “%s” found.", vintage = "No “%s” in the files.", funnies = "No “%s” in today's paper.", kawaii = "No “%s”… gomen!", other = "No “%s” on this side. Try the other one.", lab = "No “%s” found. The facility is disappointed.", drop = "“%s”? Sold out.", poly = "No “%s”. Try the other cartridge.", meta = "No “%s”. Try searching in another theme.")

        // settings
        val HELP get() = r("Help", "Guidance", "Help!")
        val REPLAY_TOUR get() = Looks.say("REPLAY_TOUR") ?: r("Replay tutorial", pop = "Replay the magical mystery tour", glam = "Back on tour: replay the tutorial", cosmic = "Welcome to the machine: replay the tutorial", aero = "Take the tour again", liminal = "Walk the tour again", plaid = "Replay the tutorial (now on instant cassette)", term = "man notecard", mmo = "Replay the tutorial quest", dig = "Replay basic training", dual = "How to play", vintage = "Read the manual again", funnies = "Read the first strip again", kawaii = "Take the tour again ♡", meta = "Replay the tutorial (theme sold separately)")

        // the cat
        val PET_HINT get() = r("The cat. Touch and hold to pet.", pop = "The cat. Touch and hold. It wants to hold your hand.", glam = "The cat. Touch and hold. It adores you.")

        // the card cat (optional plugin)
        const val PET_ADOPT_TITLE = "Adopt the card cat"
        const val PET_ADOPT_SUB = "A small cat that lives on this card. Feed it now and then. It never dies; it just sulks."
        const val PET_NAME_HINT = "Its name"
        const val PET_DEFAULT_NAME = "Mochi"
        const val PET_ADOPTED = "Meet %s. Save to card so it can move in."
        const val PET_FED = "%s ate. Save to card so it remembers."
        const val PET_ASLEEP = "Asleep"
        /** By hunger: full, content, peckish, hungry, sulking. */
        val PET_MOODS = listOf("Full and purring", "Content", "Watching you…", "Grumpy. Feed me.", "Sulking")

        // the home-screen widget
        val WIDGET_AWAKE get() = Looks.say("WIDGET_AWAKE") ?: r("Keeping watch", "Listening", "On the record", "Reading quietly", "Waiting up for Santa", glam = "Golden", cosmic = "Shining on", aero = "Feeling fresh", liminal = "Humming along", plaid = "Ready for light speed", term = "idle", mmo = "Ready to adventure", dig = "Ready to dig", dual = "Ready to play", vintage = "At the desk", funnies = "On page one", kawaii = "Genki! (Feeling great!)")
        val WIDGET_SLEEPY get() = Looks.say("WIDGET_SLEEPY") ?: r("Sleepy", "Communing with Sleep", "Golden slumbers", "Dozing on the page", "Dreaming of a white Christmas", glam = "Falling asleep", cosmic = "Comfortably numb", aero = "Screensaver mode", liminal = "The lights are still on", plaid = "Napping at sub-light", term = "suspended", mmo = "Logged out", dig = "Back at the space station", dual = "Sleep mode", vintage = "Gone home for the night", funnies = "Zzz… (panel 3)", kawaii = "Oyasumi… (Good night…)")
        val WIDGET_HAPPY get() = Looks.say("WIDGET_HAPPY") ?: r("Happy you saved", "The offering pleased it", "Pressed. Smashing!", festive = "Happy you saved. Merry!", glam = "Sealed with a kiss.", cosmic = "Saved. Shine on.", aero = "Saved! Crystal clear.", liminal = "Saved. The lights flickered.", plaid = "Saved at ludicrous speed", term = "exit 0", mmo = "Level up!", dig = "Rock and stone!", dual = "Progress saved!", vintage = "Filed for posterity", funnies = "*ka-chunk*", kawaii = "Yatta! (Hooray!)")
        val WIDGET_BORED get() = Looks.say("WIDGET_BORED") ?: r("Bored. Visit sometime?", "It awaits your return", "Lonely hearts club. Visit sometime?", festive = "Bored. Come visit the tree?", glam = "Are you listening yet? Visit sometime.", cosmic = "Is there anybody out there?", aero = "Bored. The fish miss you.", liminal = "Lost somewhere. Come find it?", plaid = "Out of air. Visit sometime?", term = "ssh in sometime?", mmo = "AFK. Log in sometime?", dig = "Come back down sometime?", dual = "Press START sometime?", vintage = "Write sometime?", funnies = "Read the funnies sometime?", kawaii = "Sabishii… (Lonely…)")
        const val WIDGET_BACKUP_OLD = "%s: last backup %d days ago"
        const val WIDGET_NO_BACKUP = "%s: no backup yet"
        val ACHIEVEMENT get() = Looks.say("ACHIEVEMENT") ?: r("Achievement unlocked · %s", "A token is earned · %s", festive = "Unwrapped · %s", glam = "Unlocked ♡ %s", cosmic = "Shine on · %s", aero = "Achievement unlocked! %s", liminal = "Found · %s", plaid = "New merch · %s", term = "[ ok ] %s", mmo = "Achievement: %s", dig = "Rock and stone · %s", dual = "★ %s", vintage = "Telegram · %s", funnies = "Extra! Extra! %s", kawaii = "Yatta! %s", other = "A new chapter · %s", lab = "Test complete · %s", drop = "Unlocked (limited) · %s", poly = "GET! %s", meta = "Achievement unlocked (in this theme) · %s")

        // Merseybeat's street sign on the home screen (a white sign with a red district code)
        const val STREET = "PENNY LANE"
        const val STREET_DISTRICT = "L18"

        // Worship's altar
        const val ALTAR = "The altar"
        const val ALTAR_SUB = "Light the four candles to begin the ritual."
        const val ALTAR_LIT = "The ritual has begun. Tonight's offering:"
        const val ALTAR_DRAW = "Draw another token"
        const val ALTAR_HEARD = "I've heard it"
        const val ALTAR_UNHEARD = "Heard. Tap to undo"
        const val ALTAR_HOLD = "Hold to light"
        const val ALTAR_PROGRESS = "%d of %d songs heard"
        const val ALTAR_LORE = "The lore"
        const val ALTAR_ALBUMS = "The albums"

        // Christmas
        const val LIGHTS_DESC = "A string of Christmas lights. Tap to twinkle."

        // Disco, Occasionally
        const val KINDNESS = "treat people with kindness"
        const val DISCO_DESC = "A disco ball. Tap to spin it."
        const val TICKET = "ADMIT ONE"

        // Shine On
        const val MOON_DESC = "The moon."
        const val PIG_DESC = "A pig drifting across the sky. Tap to wave."
        const val DARK_SIDE = "The dark side"
        const val DARK_SIDE_FOUND = "You found the dark side of the moon."
        const val DARK_SIDE_SUB = "Tap the sky to change the lasers. Drag the moon to spin it."
        const val LASER_DESC = "A laser light show with the moon. Tap to change the colour."
        const val TIME_TITLE = "Time"
        const val TIME_SUB = "A focus timer. Leave NoteCard open; the screen stays on and it buzzes when time's up."
        const val TIME_DONE = "Time's up. Nicely done."
        const val TIME_STOP = "Stop the clock"
        const val FLOYD_LORE = "Liner notes"

        // Looks themes
        const val CRYSTAL_DESC = "A crystal turning in the light. Tap to ring it."
        const val LATTE_DESC = "A latte with foam art. Tap for different art."
        const val VAPOR_DESC = "A wireframe cube over the word for cat. Tap for a glitch."
        const val AMP_DESC = "An amp stack. Tap for a power chord."
        const val CNC_DESC = "A machine engraving the cat, with its program scrolling. Tap to change the feed rate."
        const val FIRE_DESC = "A campfire. Tap to poke it."
        const val ANGLER_DESC = "The deep sea, the cat's eyes and a glowing lure. Tap to flash the lure."
        const val ARCADE_DESC = "The high-score table. Tap to play Snake."
        const val SNAKE_DESC = "Snake. Swipe to turn, or use the arrows. Tap to pause, or to start again after a game over."
        const val SNAKE_SUB = "Swipe to turn, tap to pause. Golden fish are worth three, but not for long. Best: %d"
        const val PLANT_DESC = "A potted plant that grows as you save. Tap to water it."
        const val WINDOW_DESC = "A rainy window with the cat on the sill. Tap for thunder."
        const val MIC_DESC = "An ASMR set: a ring light and a microphone whose fluffy windscreen is the cat. Tap for tingles."
        const val DOOR_DESC = "An old house at night, with a little door in the wallpaper and the cat beside it. Tap to open the door."
        const val BRICK_DESC = "A cat built from toy bricks on a baseplate. Tap to knock it over; it builds itself again."
        const val VOXEL_DESC = "A blocky world with a pixel cat, a tree and a day that turns to night. Tap to mine a block."
        const val BEACH_DESC = "Sunset at the beach: the cat on a towel and a dalmatian. Tap to throw the ball."
        const val CAPE_DESC = "The splash page: a caped cat hero hovering over the city at dusk. Tap him to swoop."
        const val SONG_DESC = "Camp at the edge of a field: a wandering cat by a fire, a glowing wisp, a goose, and Mossback the tortoise at his cart. Tap the wisp to talk; tap Mossback twice to shop."
        const val SMILE_DESC = "The front desk of a tiny company that makes people smile: two coworkers behind a desk. Tap to ring the bell."

        // Other Side
        const val PILL_DESC = "A bottle of pills. Take one to see the other side for a while."
        const val PILL_HINT = "Take one to see the other side."
        const val PILL_ACTIVE = "You're seeing the other side. It wears off soon."
        const val PILL_TAKEN = "Everything looks… different."
        // Test Chamber
        const val PORTAL_DESC = "Two portals with a ball falling through them forever. Tap to swap them."
        const val TEST = "Testing"
        const val TEST_SUB = "Drag the box onto the button to open the door."
        const val TEST_DESC = "A test room. Drag the box onto the button."
        // Limited Drop
        const val DROP_DESC = "Today's shirt on a hanger. Tap to add it to the cart."
        const val DROP_ENDS = "DROP ENDS IN"
        const val ADDED_TO_CART = "ADDED TO CART"
        const val DESIGN_LAB = "Design lab"
        const val DESIGN_SUB = "Make your own shirt. It isn't for sale. It's very exclusive."
        const val DROP_IT = "Drop it"
        const val SOLD_OUT = "SOLD OUT in 0.2 seconds. Incredible."
        // 64-Bit
        const val POLY_DESC = "A low-poly cat head spinning in 3D. Drag to turn it."
        const val BLOW = "Blow on the cartridge"
        const val BLOW_FIXED = "Fwoo. It works now."
        const val BLOW_FINE = "Fwoo. It was already working, but it can't hurt."
        // Yet Another Theme
        const val META = "Settings for this theme"
        const val META_SUB = "This app has %d themes. These are the settings for one of them."
        const val META_ROULETTE = "Switch to a random theme"
        const val META_FOOT = "None of these settings do anything. Except the button. The button is real."
        const val SLOTS_DESC = "A slot machine of themes. Tap to spin. Three of a kind switches to that theme."
        const val SLOTS_TITLE = "THEME-O-MATIC"
        const val SLOTS_TAP = "TAP TO SPIN"
        const val SLOTS_SPINNING = "SPINNING…"
        const val SLOTS_LOSE = "No match. You win: this theme, still."
        const val SLOTS_WIN = "Jackpot! Welcome to %s."

        // Vintage
        const val TYPEWRITER_DESC = "A typewriter, typing. Tap for a carriage return."
        const val TELEGRAPH = "Telegraph"
        const val TELEGRAPH_SUB = "Tap the key for a dot, hold it for a dash. Pause and the letter prints."
        const val TELEGRAPH_DESC = "A telegraph key. Tap for a dot, hold for a dash."
        const val MORSE_CARD = "The code"
        // Sunday Funnies
        const val STRIP_TITLE = "CARD CAT"
        const val STRIP_BYLINE = "Today's strip. Tap for the next one."
        const val STRIP_NEXT = "Tap for the next strip."
        // Kawaii
        const val MASCOT_DESC = "Mochi, a round cat-eared rice cake. Tap to squish, hold to pet."
        const val OMIKUJI = "Fortune slip"
        const val OMIKUJI_SUB = "Draw one omikuji (a fortune slip) a day."
        const val OMIKUJI_DRAW = "Draw a fortune"
        const val OMIKUJI_TIE = "Tie it to the tree (leave the bad luck behind)"
        const val OMIKUJI_TIED = "Tied to the tree. The bad luck stays there."
        const val OMIKUJI_AGAIN = "Come back tomorrow for another."

        // Riced
        const val TERMINAL = "Terminal"
        const val SHELL_NOTE = "A pretend shell: it can read your open notes but never writes them anywhere, and forgets everything when you leave."
        // Old School
        const val MINIMAP_DESC = "The minimap. Tap it to leave a marker."
        const val TREE_DESC = "A tree. Tap to chop."
        const val SKILLS = "Skills"
        const val TOTAL_LEVEL = "Total level: %d"
        const val LEVEL_UP = "Level up! %s is now level %d."
        const val WOODCUTTING = "Woodcutting"
        const val WOODCUTTING_SUB = "Tap the tree to chop. Your pack holds 28 logs; bank them when it's full."
        const val PACK_COUNT = "Pack: %d / %d logs · %d banked"
        const val PACK_FULL = "Your pack is too full to hold any more logs."
        const val BANK_ALL = "Bank all"
        const val BANKED = "You bank your logs."
        // Deep Dig
        const val FLARE_DESC = "A dark cave. Tap to throw a flare."
        const val MINE = "Mining run"
        const val MINE_SUB = "Tap rock to dig. Ore glints orange, gems glow. Squash bugs before they bite, then call the drop pod."
        const val MINE_DESC = "A rock wall. Tap a rock to dig it, tap a bug to squash it."
        const val MINE_HUD = "Depth %d · ore this run: %d · banked: %d"
        const val GEM_FOUND = "A gem! Worth ten ore."
        const val DROP_POD = "Call the drop pod"
        const val EXTRACTED = "Mission complete. %d ore banked. Rock and stone!"
        const val EXTRACTED_EMPTY = "Back to the pod empty-handed. Next time."
        const val NEW_WALL = "Dig somewhere else"
        // Dual Screen
        const val TOP_SCREEN_DESC = "The top screen: a pixel cat on a hill. Tap to poke it, hold to pet it."
        const val DOODLE = "Doodle chat"
        const val DOODLE_SUB = "Draw something and send it to the log. It's only kept until you close the app."
        const val DOODLE_DESC = "A sheet of lined paper. Draw with your finger."
        const val DOODLE_EMPTY = "Nothing sent yet."
        const val DOODLE_CLEAR = "Clear"
        const val DOODLE_SEND = "Send"
        const val DOODLE_BLANK = "Draw something first."

        // Ludicrous Speed
        const val GAUGE_DESC = "The speedometer. Tap to go faster."
        const val RV_DESC = "A flying camper van. Tap it to punch it."
        const val AIR_SHIELD = "Air shield"
        const val AIR_SHIELD_SUB = "Enter the five-digit combination to open it."
        const val AIR_SHIELD_WRONG = "Wrong combination."
        const val AIR_SHIELD_HINT = "Hint: the kind of combination you'd put on your luggage."
        const val COCKPIT = "The cockpit"
        const val COCKPIT_FOUND = "The air shield is open. Welcome aboard."
        const val COCKPIT_SUB = "Pick a speed. Past ridiculous, things get plaid."
        const val THROTTLE = "Throttle"
        const val AIR_TITLE = "Canned fresh air"
        const val AIR_COUNT = "%d cans opened so far. Breathe deep."
        const val AIR_OPEN = "Open a can"
        const val AIR_OPENED = "Pssst. Ahh, fresh air."
        const val SELF_DESTRUCT = "Self-destruct"
        const val SELF_DESTRUCT_HOLD = "Hold to self-destruct"
        const val OUT_OF_ORDER = "Out of order. Have a nice day."

        // Backrooms
        const val TUBE_DESC = "A fluorescent light. Tap it and it flickers."
        const val HALLWAY_DESC = "A long yellow hallway. It keeps going."
        const val MAZE_DESC = "First-person rooms. Drag up to walk, down to back up, sideways to turn. Or use the buttons below."
        const val NOCLIP = "Noclip"
        const val NOCLIP_FOUND = "You noclipped out of the app."
        const val NOCLIP_SUB = "Drag up to walk, sideways to turn. Find the exit sign to go deeper."
        const val NOCLIP_EXIT = "You found an exit. Welcome to level %d."
        const val NOCLIP_HINT = "The map in the corner fills in as you explore. The green square is the way out."

        // Furtiger Aero
        const val BUBBLE_DESC = "A soap bubble around the cat. Tap to pop it."
        const val FISH_DESC = "A fish swimming by. Tap to say hi."
        const val AQUARIUM = "The aquarium"
        const val AQUARIUM_SUB = "Tap the water to feed the fish. Tap a bubble to pop it."
        const val AQUARIUM_DESC = "An aquarium with fish, plants and bubbles. Tap to drop some food."
        const val LIGHTS_OFF = "Lights off"
        const val LIGHTS_ON = "Lights on"
        const val AQUARIUM_STATS = "%d flakes eaten · %d bubbles popped"
        const val GADGETS = "Gadgets"
        const val FORECAST = "Forecast: clear skies (probably)"

        const val FOOTER = "NoteCard %s · notes live only on your card"
    }

    // ------------------------------------------------------------------ achievements
    // key (don't change), title, how to get it, then optional titles for Merseybeat (pop),
    // Worship (ritual), Christmas (festive), Disco, Occasionally (glam), Shine On (cosmic) and
    // Furtiger Aero (aero), Backrooms (liminal) and Ludicrous Speed (plaid).
    // Those show instead of the title in that theme.
    val ACHIEVEMENTS = listOf(
        Ach("hello", "Hello, cat", "Tap your first card.", pop = "From Me to You", ritual = "The Summoning", festive = "Jingle Bells", glam = "Sign of the Times", cosmic = "Astronomy Domine", aero = "Hello, World", liminal = "Level 0", plaid = "Prepare Ship", term = "whoami", mmo = "Welcome to the Realm", dig = "Drop Pod Landing", dual = "Press Start", vintage = "How Do You Do", funnies = "Page One", kawaii = "Hajimemashite", other = "Once Upon a Time", lab = "Test Subject", drop = "Copped", poly = "Press Start", meta = "Theme 1 of Many"),
        Ach("first_save", "Into the card", "Save to a card for the first time.", pop = "Love Me Do", ritual = "The Offering", festive = "The first gift", glam = "Golden", cosmic = "Breathe", aero = "Fresh Start", liminal = "Wallpaper", plaid = "Light Speed", term = "git init", mmo = "Notecrafting 1", dig = "First Deposit", dual = "Save File", vintage = "First Draft", funnies = "Hot Off the Press", kawaii = "Otsukare!", other = "First Page", lab = "Results Recorded", drop = "First Drop", poly = "Save File", meta = "Theme-Agnostic"),
        Ach("saves_10", "Regular", "Save 10 times.", pop = "Paperback Writer", ritual = "Higher", festive = "Ten lords a-leaping", glam = "Ready, Steady, Go!", cosmic = "Money", aero = "Clear Skies", liminal = "Mono-Yellow", plaid = "Ridiculous Speed", term = "Commit Streak", mmo = "The Grind", dig = "Full Haul", dual = "Save Point", vintage = "Correspondent", funnies = "Running Gag", kawaii = "Ganbatte!", lab = "Above Average", drop = "Restock", poly = "Speedrun", meta = "Re-Themed"),
        Ach("saves_100", "Devoted", "Save 100 times.", pop = "The Long and Winding Road", ritual = "Ascensionism", festive = "Santa's workshop", glam = "Love On Tour", cosmic = "Echoes", aero = "Cloud Nine", liminal = "Endless Rooms", plaid = "Instant Cassette", term = "Ten Thousand Lines", mmo = "No-Lifer", dig = "Veteran Miner", dual = "100%", vintage = "Man of Letters", funnies = "Syndicated", kawaii = "Sugoi!", drop = "Hypebeast", poly = "Hundred Percent"),
        Ach("night_owl", "Night owl", "Save between midnight and 5 a.m.", pop = "Blackbird", ritual = "The Night Does Not Belong to God", festive = "Silent night", glam = "Late Night Talking", cosmic = "Interstellar Overdrive", aero = "Screensaver", liminal = "Lights Always On", plaid = "Asleep at the Wheel", term = "Night Build", mmo = "Night Grind", dig = "Night Shift", dual = "Under the Covers", vintage = "Midnight Oil", funnies = "Late Edition", kawaii = "Oyasumi"),
        Ach("early_bird", "Early bird", "Save between 5 and 7 a.m.", pop = "Here Comes the Sun", ritual = "Emergence", festive = "Christmas morning", glam = "Daylight", cosmic = "Coming Back to Life", aero = "Morning Dew", liminal = "No Windows", plaid = "Fresh Air at Dawn", term = "Cron Job", mmo = "First Light", dig = "Early Drop", dual = "Morning Session", vintage = "Milk Delivery", funnies = "Morning Edition", kawaii = "Ohayou"),
        Ach("streak_7", "Creature of habit", "Use NoteCard 7 days in a row.", pop = "Eight Days a Week", ritual = "Chokehold", festive = "Seven swans a-swimming", glam = "Satellite", cosmic = "One of These Days", aero = "Evergreen", liminal = "Lost Track of Time", plaid = "Long Road Trip", term = "Uptime: 7 Days", mmo = "Daily Login", dig = "Weekly Core", dual = "Daily Play", vintage = "Week in Review", funnies = "Daily Strip", kawaii = "Mainichi"),
        Ach("pet_1", "Gentle hands", "Pet the cat (touch and hold its eyes).", pop = "I Want to Hold Your Hand", ritual = "Sugar", festive = "Warm paws", glam = "Adore You", cosmic = "Comfortably Numb", aero = "Soft Focus", liminal = "Friendly Entity", plaid = "Half Cat, Half Cat", term = "sudo pet cat", mmo = "Animal Companion", dig = "Cave Cat", dual = "Stylus Pet", vintage = "Lap Cat", funnies = "Pat Pat", kawaii = "Nade Nade"),
        Ach("pet_25", "Cat person", "Pet the cat 25 times.", pop = "All You Need Is Love", ritual = "Caramel", festive = "Lap cat by the fire", glam = "Love of My Life", cosmic = "Wish You Were Here", aero = "Glossy Coat", liminal = "Not Alone", plaid = "Best Friend", term = "Daemon Whisperer", mmo = "Pet Hunter", dig = "Best Buddy", dual = "Best Pals", vintage = "Old Friends", funnies = "Best Bud", kawaii = "Daisuki"),
        Ach("named", "It has a name", "Give a card a name.", pop = "Something", ritual = "Past Self", festive = "A name tag on the gift", glam = "Matilda", cosmic = "Arnold Layne", aero = "Sticky Note", liminal = "Name on the Wall", plaid = "Name Your Ship", term = "hostname", mmo = "Display Name", dig = "Callsign", dual = "Player Name", vintage = "Calling Card", funnies = "Byline", kawaii = "Namae"),
        Ach("backup", "Nine lives", "Back up a card to another card.", pop = "Two of Us", ritual = "Granite", festive = "One for the stocking", glam = "Coming Up Roses", cosmic = "Us and Them", aero = "Mirror Image", liminal = "Same Room Twice", plaid = "Father's Brother's Nephew", term = "rsync", mmo = "Banked", dig = "Leave No Note Behind", dual = "Second Cartridge", vintage = "Carbon Copy", funnies = "Reprint", kawaii = "Tomodachi"),
        Ach("wiped", "Clean slate", "Wipe a card.", pop = "Hello, Goodbye", ritual = "This Place Will Become Your Tomb", festive = "Fresh snow", glam = "As It Was", cosmic = "Eclipse", aero = "Spring Clean", liminal = "Empty Room", plaid = "Combed Clean", term = "rm -rf", mmo = "Dropped Everything", dig = "Scorched Earth", dual = "New Game", vintage = "Fresh Sheet", funnies = "Blank Panel", kawaii = "Kirei", other = "A Blank Page", lab = "It Never Happened", drop = "Sold Out", poly = "Erase All Data", meta = "Themeless"),
        Ach("full", "Every byte counts", "Save a card that's at least 90% full.", pop = "Carry That Weight", ritual = "Vore", festive = "Stuffed like a stocking", glam = "Fine Line", cosmic = "Another Brick in the Wall", aero = "Full Tank", liminal = "No Room Left", plaid = "Out of Air", term = "Disk Full", mmo = "Inventory Full", dig = "Cargo Full", dual = "Memory Full", vintage = "Out of Paper", funnies = "No Room on the Page", kawaii = "Onaka Ippai"),
        Ach("burned", "Up in smoke", "Read a burn-after-reading note.", pop = "Yesterday", ritual = "Dark Signs", festive = "Up the chimney", glam = "Falling", cosmic = "Brain Damage", aero = "Into Thin Air", liminal = "Noclipped Away", plaid = "Beamed Away", term = "shred", mmo = "Destroyed", dig = "Detonated", dual = "Erased", vintage = "Read and Burn", funnies = "POOF!", kawaii = "Bye Bye~"),
        Ach("perfect", "Teacher's pet", "Get every flashcard right in one run.", pop = "Getting Better", ritual = "Euclid", festive = "The nice list", glam = "Paint By Numbers", cosmic = "Fearless", aero = "Crystal Clear", liminal = "Perfect Map", plaid = "The Schwartz", term = "Zero Warnings", mmo = "Flawless", dig = "Flawless Mission", dual = "Perfect Score", vintage = "Top Marks", funnies = "Gold Star", kawaii = "Hanamaru"),
        Ach("themes", "All the eyes", "Try every theme.", pop = "Magical Mystery Tour", ritual = "Take Me Back to Eden", festive = "Deck the halls", glam = "Canyon Moon", cosmic = "Any Colour You Like", aero = "Skin Collector", liminal = "Wrong Turn", plaid = "Merchandising", term = "Dotfiles", mmo = "Collection Log", dig = "Every Biome", dual = "Collector", vintage = "Collector's Edition", funnies = "Collected Works", kawaii = "Collection", other = "Many Sides", lab = "Variable Testing", drop = "Collector", poly = "Cartridge Collection", meta = "Theme Park"),
        Ach("who", "Who goes there?", "Type a wrong password three times in a row.", pop = "Help!", ritual = "Are You Really Okay?", festive = "The naughty list", glam = "Are You Listening Yet?", cosmic = "Hey You", aero = "Access Denied", liminal = "Locked Door", plaid = "Wrong Combination", term = "Permission Denied", mmo = "Nothing Interesting Happens", dig = "Dense Rock", dual = "Error!", vintage = "Wrong Number", funnies = "Rats!", kawaii = "Gomen!", other = "It Giggled", lab = "This Has Been Noted", drop = "Restock in 24 Hours", poly = "Blow On It First", meta = "Wrong Theme"),
        Ach("devotee", "Devotee", "Save while the Worship theme is on."),
        Ach("pressed", "Smashing!", "Save while the Merseybeat theme is on."),
        Ach("ink", "Ink on paper", "Save while the Paper theme is on."),
        Ach("merry", "Merry and bright", "Save while the Christmas theme is on."),
        Ach("adopt", "A cat of your own", "Adopt the card cat.", ritual = "Provider", festive = "A kitten for Christmas", glam = "Sweet Creature", cosmic = "See Emily Play", aero = "Desktop Pet", liminal = "Something Followed You", plaid = "Copilot", term = "Pet Process", mmo = "Pet Drop", dig = "Pet Rock", dual = "Virtual Pet", vintage = "Mouser", funnies = "Sidekick", kawaii = "Neko-chan"),
        Ach("well_fed", "Well fed", "Feed the card cat 10 times.", pop = "Savoy Truffle", ritual = "The Love You Want", festive = "Christmas dinner", glam = "Watermelon Sugar", cosmic = "Alan's Psychedelic Breakfast", aero = "Fish Flakes", liminal = "Vending Machine", plaid = "Space Diner", term = "Fed the Daemon", mmo = "Cooking", dig = "Mushroom!", dual = "Fed and Happy", vintage = "Saucer of Milk", funnies = "Second Helping", kawaii = "Itadakimasu"),
        // Merseybeat's own (they can only be found in that theme)
        Ach("strawberry", "Strawberry Fields Forever", "Pin a note while Merseybeat is on."),
        Ach("penny_lane", "Penny Lane", "Name a card after a certain street in Liverpool."),
        Ach("abbey_road", "Abbey Road", "Record 10 sessions: save 10 times while Merseybeat is on."),
        Ach("revolver", "Revolver", "Give the Merseybeat record a spin."),
        Ach("submarine", "Yellow Submarine", "Wave at the yellow submarine (tap it as it sails by)."),
        // Worship's own (the altar)
        Ach("ritual", "The Ritual", "Light all four candles at the altar."),
        Ach("sundowning", "Sundowning", "Hear every song on one album."),
        Ach("congregation", "Even in Arcadia", "Hear every song on all four albums."),
        Ach("no_encore", "No encores", "Leave the altar once the ritual has begun."),
        // Christmas's own
        Ach("all_bright", "All is bright", "Tap the string of lights in the Christmas theme."),
        Ach("eve", "Christmas Eve", "Save on Christmas Eve."),
        // Disco, Occasionally's own
        Ach("kindness", "Treat People With Kindness", "Save while the Disco, Occasionally theme is on."),
        Ach("aperture", "Aperture", "Open a new era: switch to Disco, Occasionally."),
        Ach("lights_up", "Lights Up", "Spin the disco ball on the Disco, Occasionally home screen."),
        Ach("cherry", "Cherry", "Pin a note while Disco, Occasionally is on."),
        Ach("sunflower", "Sunflower, Vol. 6", "Save six times while Disco, Occasionally is on."),
        Ach("kiwi", "Kiwi", "Name a card after a fruit from the songs."),
        Ach("kiss", "Kiss All the Time", "Save 25 times while Disco, Occasionally is on."),
        Ach("dance_no_more", "Dance No More", "Spin the disco ball 10 times."),
        Ach("keep_driving", "Keep Driving", "Wave at the pink convertible as it drives by (tap it)."),
        // Shine On's own
        Ach("crazy_diamond", "Shine On You Crazy Diamond", "Save while the Shine On theme is on."),
        Ach("pigs", "Pigs on the Wing", "Wave at the pig drifting across the Shine On sky (tap it)."),
        Ach("dark_side", "The Dark Side of the Moon", "Find the secret screen. The moon knows the way."),
        Ach("great_gig", "The Great Gig in the Sky", "Run the laser show through every colour."),
        Ach("learning_to_fly", "Learning to Fly", "Give the moon a full spin on the dark side."),
        Ach("time", "Time", "Finish a focus timer on the dark side."),
        // Furtiger Aero's own
        Ach("glass_act", "Glass Act", "Save while the Furtiger Aero theme is on."),
        Ach("pop", "Pop!", "Pop the bubble around the cat."),
        Ach("bubble_wrap", "Bubble Wrap", "Pop 25 bubbles."),
        Ach("gone_fishin", "Gone Fishin'", "Say hi to the fish swimming by (tap it)."),
        Ach("aquarist", "Aquarist", "Feed the fish in the aquarium."),
        Ach("school", "School of Fish", "The fish eat 50 flakes."),
        Ach("night_swim", "Night Swim", "Turn the aquarium lights off."),
        // Backrooms' own
        Ach("damp_carpet", "Damp Carpet", "Save while the Backrooms theme is on."),
        Ach("flicker", "Hum-Buzz", "Tap the fluorescent light until it flickers."),
        Ach("noclip", "Noclip", "Slip out of the app. The hallway knows how."),
        Ach("exit", "Exit Sign", "Find an exit in the rooms."),
        Ach("deeper", "Deeper", "Reach level 3."),
        Ach("wanderer", "Wanderer", "Walk through 500 rooms' worth of hallway."),
        // Ludicrous Speed's own
        Ach("smoke", "Smoke If You Got 'Em", "Save while the Ludicrous Speed theme is on."),
        Ach("ludicrous", "Ludicrous Speed", "Push the speedometer past ridiculous."),
        Ach("plaid", "Gone to Plaid", "Go ludicrous five times."),
        Ach("road_trip", "Road Trip", "Wave at the flying camper van (tap it)."),
        Ach("combination", "1-2-3-4-5", "Open the air shield. Same combination as your luggage."),
        Ach("fresh_air", "Fresh Air", "Open a can of fresh air in the cockpit."),
        Ach("out_of_order", "Out of Order", "Try the self-destruct."),
        // Riced's own
        Ach("riced", "I Use Arch, BTW", "Save while the Riced theme is on."),
        Ach("shell", "Shell Access", "Open the terminal."),
        Ach("sudo", "Make Me a Sandwich", "Use sudo in the terminal."),
        Ach("pacman", "Package Manager", "Install something in the terminal."),
        Ach("rice_show", "Rice Showcase", "Run fastfetch in the terminal."),
        Ach("hot_reload", "Hot Reload", "Switch theme from the terminal."),
        // Old School's own
        Ach("adventurer", "Notecraft", "Save while the Old School theme is on."),
        Ach("lvl10", "Getting Started", "Reach level 10 Notecrafting."),
        Ach("lvl92", "Halfway There", "Reach level 92 Notecrafting (half the XP of 99)."),
        Ach("lvl99", "Maxed", "Reach level 99 Notecrafting."),
        Ach("logs", "Full Pack", "Fill your pack with 28 logs."),
        Ach("bank", "Bank Standing", "Bank your logs."),
        // Deep Dig's own
        Ach("dig_save", "Rock and Stone!", "Save while the Deep Dig theme is on."),
        Ach("flare", "Light It Up", "Throw a flare in the cave."),
        Ach("dig100", "Tunnel Rat", "Dig 100 rocks."),
        Ach("gem", "Shiny!", "Find a gem on a mining run."),
        Ach("extract", "Mission Complete", "Call the drop pod with ore in hand."),
        Ach("bugs", "Exterminator", "Squash 25 bugs."),
        // Dual Screen's own
        Ach("dual_save", "Don't Turn Off the Power", "Save while the Dual Screen theme is on."),
        Ach("poke", "Poke!", "Poke the cat on the top screen."),
        Ach("doodle", "Doodler", "Send a doodle."),
        Ach("doodle10", "Gallery", "Send 10 doodles."),
        // Vintage's own
        Ach("vintage_save", "Filed for Posterity", "Save while the Vintage theme is on."),
        Ach("ding", "Ding!", "Give the typewriter a carriage return."),
        Ach("telegraph", "Dot Dash", "Send a letter by telegraph."),
        Ach("sos", "SOS", "Tap out S-O-S on the telegraph."),
        // Sunday Funnies' own
        Ach("funnies_save", "Stop the Presses", "Save while the Sunday Funnies theme is on."),
        Ach("panel", "Next Panel", "Read another strip."),
        Ach("sunday_edition", "Sunday Edition", "Read every strip."),
        // Kawaii's own
        Ach("kawaii_save", "Kawaii Desu", "Save while the Kawaii theme is on."),
        Ach("squish", "Squishy", "Squish Mochi."),
        Ach("squish50", "Mochi's Best Friend", "Squish Mochi 50 times."),
        Ach("omikuji", "Omikuji", "Draw a fortune slip."),
        Ach("daikichi", "Great Blessing", "Draw the luckiest fortune."),
        Ach("kyo", "Tied to the Tree", "Leave bad luck tied to the tree."),
        // Other Side's own
        Ach("other_save", "Bedtime Story", "Save while the Other Side theme is on."),
        Ach("pill", "The Other Side", "Take a pill and see the other side."),
        // Test Chamber's own
        Ach("lab_save", "Data Collected", "Save while the Test Chamber theme is on."),
        Ach("portal", "Swapped", "Swap the portals."),
        Ach("test_passed", "Test Passed", "Get the box onto the button."),
        Ach("chamber10", "Ten Chambers", "Pass ten tests."),
        // Limited Drop's own
        Ach("drop_save", "Fresh Drop", "Save while the Limited Drop theme is on."),
        Ach("cop", "Copped", "Add today's shirt to the cart."),
        Ach("designer", "Sold Out in Seconds", "Design a shirt and drop it."),
        // 64-Bit's own
        Ach("poly_save", "Save Block", "Save while the 64-Bit theme is on."),
        Ach("poly_spin", "Full Rotation", "Spin the 3D cat all the way round."),
        Ach("blow", "Blow On It", "Fix a glitch by blowing on the cartridge."),
        // Yet Another Theme's own
        Ach("meta_save", "Still a Theme", "Save while Yet Another Theme is on."),
        Ach("jackpot", "Jackpot", "Win a theme on the slot machine."),
        Ach("roulette", "Theme Roulette", "Switch to a random theme."),
        Ach("over_themed", "Over-Themed", "Turn on every setting for this theme."),
        // the Looks themes' own
        Ach("geode_save", "Amethyst", "Save while the Geode theme is on."),
        Ach("resonance", "Resonance", "Ring the crystal."),
        Ach("coffee_save", "Double-Double", "Save while the Coffee Shop theme is on."),
        Ach("latte_art", "Latte Art", "Change the latte art."),
        Ach("vapor_save", "Ａｅｓｔｈｅｔｉｃ", "Save while the Vaporwave theme is on."),
        Ach("mall_soft", "Mall Soft", "Glitch the cube."),
        Ach("garage_save", "Live Forever", "Save while the Garage Rock theme is on."),
        Ach("power_chord", "Power Chord", "Hit the amp."),
        Ach("cnc_save", "G-Code", "Save while the Toolpath theme is on."),
        Ach("feed_override", "Feed Override", "Speed the machine up."),
        Ach("camp_save", "Cabin Fever", "Save while the Campfire theme is on."),
        Ach("sparks", "Poke the Fire", "Poke the campfire."),
        Ach("smore", "S'more", "Poke the campfire ten times in one sitting."),
        Ach("abyss_save", "Crush Depth", "Save while the Deep Sea theme is on."),
        Ach("lure", "Bioluminescence", "Flash the lure."),
        Ach("arcade_save", "Insert Coin", "Save while the Arcade theme is on."),
        Ach("snake10", "Snack Attack", "Score 10 in Snake."),
        Ach("snake25", "Snake Charmer", "Score 25 in Snake."),
        Ach("garden_save", "Green Thumb", "Save while the Cottage Garden theme is on."),
        Ach("watered", "Watered", "Water the plant."),
        Ach("full_bloom", "Full Bloom", "Grow the plant until it flowers (25 saves)."),
        Ach("rainy_save", "Cozy", "Save while the Rainy Day theme is on."),
        Ach("thunder", "Thunderstruck", "Make it thunder."),
        // the Looks themes' drifting scenes
        Ach("geode_strip", "Floating Facet", "Ring the crystal that floats by (Geode)."),
        Ach("coffee_strip", "Slide One Down", "Catch the mug sliding down the counter (Coffee Shop)."),
        Ach("vapor_strip", "Dolphin Flip", "Make the dolphin flip (Vaporwave)."),
        Ach("garage_strip", "On Tour", "Turn up the music in the band's van (Garage Rock)."),
        Ach("cnc_strip", "Climb Milling", "Make the gantry take a heavier cut (Toolpath)."),
        Ach("camp_strip", "Paddle Wave", "Get a wave from the cat in the canoe (Campfire)."),
        Ach("abyss_strip", "Whale Song", "Make the whale sing (Deep Sea)."),
        Ach("arcade_strip", "Close Encounter", "Tap the UFO for bonus points (Arcade)."),
        Ach("garden_strip", "Shy Snail", "Say hello to the little pink snail (Cottage Garden)."),
        Ach("rainy_strip", "Puddle Jumper", "Splash the paper boat (Rainy Day)."),
        // the Looks themes' own screens
        Ach("crystal_garden", "Crystal Garden", "Grow twelve crystals at once in the crystal grower (Geode)."),
        Ach("harmonic", "Harmonic", "Ring three different crystals in quick succession (Geode)."),
        Ach("barista_1", "Order Up", "Serve your first drink right (Coffee Shop)."),
        Ach("barista_10", "Barista", "Serve ten drinks right (Coffee Shop)."),
        Ach("barista_streak", "Rush Hour", "Serve five drinks in a row without a mistake (Coffee Shop)."),
        Ach("double_double", "Two and Two", "Make a double-double (Coffee Shop)."),
        Ach("mixtape", "Press Play", "Play a track on the mixtape (Vaporwave)."),
        Ach("slowed", "Slowed + Reverb", "Play the mixtape at the slowest speed (Vaporwave)."),
        Ach("side_b", "Both Sides", "Hear every track on the mixtape in one sitting (Vaporwave)."),
        Ach("jam_first", "First Gig", "Finish a jam session (Garage Rock)."),
        Ach("encore", "Encore", "Hit 90% of the notes in a jam session (Garage Rock)."),
        Ach("crowd_surf", "Crowd Surfer", "Max out the crowd in a jam session (Garage Rock)."),
        Ach("first_program", "Cycle Start", "Run a G-code program (Toolpath)."),
        Ach("arc_welder", "G2, G3", "Run a program with arcs in it (Toolpath)."),
        Ach("own_part", "Your Own Part", "Run a program of your own with at least eight cuts (Toolpath)."),
        Ach("golden_brown", "Golden Brown", "Toast a marshmallow just right (Campfire)."),
        Ach("charcoal", "Charcoal", "Burn a marshmallow to a crisp, and eat it anyway (Campfire)."),
        Ach("smore_master", "S'more Master", "Toast five perfect marshmallows (Campfire)."),
        Ach("first_log", "Field Notes", "Log a deep-sea creature (Deep Sea)."),
        Ach("hadal", "Hadal Zone", "Dive past 6,000 m (Deep Sea)."),
        Ach("full_log", "Marine Biologist", "Log every creature in the deep (Deep Sea)."),
        Ach("golden_fish", "Golden Fish", "Eat a golden fish in Snake (Arcade)."),
        Ach("snake50", "Long Boi", "Score 50 in Snake (Arcade)."),
        Ach("first_sprout", "Sown", "Plant something in the garden bed (Cottage Garden)."),
        Ach("green_thumb", "Harvest Basket", "Pick ten things from the garden bed (Cottage Garden)."),
        Ach("full_bed", "In Full Bloom", "Have all nine plots grown at once (Cottage Garden)."),
        Ach("giant_pumpkin", "Giant Pumpkin", "Grow and pick a pumpkin (Cottage Garden)."),
        Ach("fog_doodle", "Finger Painting", "Draw on the foggy window (Rainy Day)."),
        Ach("storm_chaser", "Storm Chaser", "Wait out a thunderclap by the window (Rainy Day)."),
        Ach("rain_listener", "Rain Sounds", "Sit by the window for three minutes (Rainy Day)."),
        // Long Beach
        Ach("beach_save", "Sun's Out", "Save while the Long Beach theme is on."),
        Ach("fetch", "Fetch", "Throw the ball for the dalmatian (Long Beach)."),
        Ach("good_dog", "Good Dog", "Play fetch ten times (Long Beach)."),
        Ach("beach_strip", "Kickflip", "Make the cat kickflip on the boardwalk (Long Beach)."),
        Ach("sound_system", "Sound System", "Drop the needle on the sound system (Long Beach)."),
        Ach("echo_chamber", "Echo Chamber", "Throw the skank into the echo (Long Beach)."),
        Ach("dub_siren", "Dub Siren", "Wail the siren (Long Beach)."),
        Ach("the_drop", "The Drop", "Strip the riddim back to drums and bass (Long Beach)."),
        Ach("dub_marathon", "All-Night Session", "Keep the sound system playing for two minutes (Long Beach)."),
        // ASMR Mom
        Ach("asmr_save", "Tucked In", "Save while the ASMR Mom theme is on."),
        Ach("tingles", "Tingles", "Tap the microphone (ASMR Mom)."),
        Ach("asmr_strip", "Shhh", "Tap the whispering cloud (ASMR Mom)."),
        Ach("tingle_board", "First Trigger", "Play a trigger on the tingle board (ASMR Mom)."),
        Ach("all_triggers", "Every Trigger", "Play all eight triggers in one sitting (ASMR Mom)."),
        Ach("ten_hour", "10 Hour Version", "Play a hundred triggers (ASMR Mom)."),
        Ach("subscribed", "Subscribed (With the Bell)", "Subscribe to mom's channel (ASMR Mom)."),
        Ach("fell_asleep", "Fell Asleep at 2:14", "Leave the tingle board quiet long enough to doze off (ASMR Mom)."),
        // Little Door
        Ach("door_save", "Behind the Door", "Save while the Little Door theme is on."),
        Ach("other_side", "Through the Wall", "Open the little door (Little Door)."),
        Ach("door_strip", "Lamplight", "Make the dragonfly glow (Little Door)."),
        Ach("keys_found", "The Way Back", "Find all three keys on the other side (Little Door)."),
        Ach("quick_hands", "Quick Hands", "Find all three keys in under twenty seconds (Little Door)."),
        Ach("thimble", "Not a Key", "Pick up something shiny that isn't a key (Little Door)."),
        // Bricks
        Ach("bricks_save", "Click", "Save while the Bricks theme is on."),
        Ach("rebuilt", "Rebuilt", "Knock over the brick cat (Bricks)."),
        Ach("brick_strip", "Some Assembly Required", "Make the brick car fall apart (Bricks)."),
        Ach("first_brick", "Snap", "Place a brick on the building plate (Bricks)."),
        Ach("tower", "Tall Tower", "Build twelve bricks high (Bricks)."),
        Ach("rainbow", "Every Colour", "Use six colours in one build (Bricks)."),
        Ach("brick_100", "Big Build", "Place a hundred bricks (Bricks)."),
        // Blocks
        Ach("blocks_save", "Stacked", "Save while the Blocks theme is on."),
        Ach("block_hero", "Pixel Miner", "Mine a block on the home screen (Blocks)."),
        Ach("block_strip", "Bat Drop", "Make the pixel bat drop a gem (Blocks)."),
        Ach("first_block", "Breaking Ground", "Mine a block in the mine (Blocks)."),
        Ach("torch_lit", "Let There Be Light", "Craft a torch (Blocks)."),
        Ach("stone_age", "Stone Age", "Craft a stone pick (Blocks)."),
        Ach("iron_age", "Iron Age", "Craft an iron pick (Blocks)."),
        Ach("diamonds", "Diamonds!", "Find a diamond (Blocks)."),
        Ach("diamond_pick", "Overkill", "Craft a diamond pick (Blocks)."),
        Ach("rock_bottom", "Rock Bottom", "Dig down to bedrock (Blocks)."),
        // Friends
        Ach("friends_on", "Open Door", "Turn on friends."),
        Ach("profile_on", "Name Tag", "Put your friends profile on a card."),
        Ach("friend_1", "Plus One", "Add a friend by tapping their card."),
        Ach("friend_5", "Friend Group", "Have five friends."),
        Ach("mail_sent", "Passing Notes", "Leave a note on a friend's card."),
        Ach("mail_read", "You've Got a Note", "Read a note a friend left on your card."),
        // Issue One
        Ach("cape_save", "Day Saved", "Save while the Issue One theme is on."),
        Ach("kapow", "KA-POW", "Make the hero swoop on the splash page (Issue One)."),
        Ach("cape_strip", "Loop the Loop", "Make the hero loop the loop as he flies by (Issue One)."),
        Ach("rescued", "First Rescue", "Catch someone falling in Sky Patrol (Issue One)."),
        Ach("hot_streak", "On a Roll", "Reach a x10 combo in Sky Patrol (Issue One)."),
        Ach("city_saved", "City Saved", "Defeat a villain in Sky Patrol (Issue One)."),
        Ach("sky_first", "Up, Up and Off", "Start a shift of Sky Patrol (Issue One)."),
        Ach("dad_assist", "Dad's Here", "Grab the Dad power-up in Sky Patrol (Issue One)."),
        Ach("sidekick", "Team-Up", "Fly with a sidekick in Sky Patrol (Issue One)."),
        Ach("issue_ten", "Long-Running Series", "Reach issue #10 in Sky Patrol (Issue One)."),
        Ach("title_drop", "Title Drop", "Make the title card show up on the splash page (Issue One)."),
        Ach("suit_up", "Suit Up", "Change your costume in the costume lab (Issue One)."),
        Ach("codename", "Codename", "Get a codename in the costume lab (Issue One)."),
        Ach("fan_mail", "Fan Mail", "Read ten letters on the letters page (Issue One)."),
        Ach("extra", "Extra! Extra!", "Read ten headlines in The Daily Cape (Issue One)."),
        // All Smiles
        // Ocarina
        Ach("song_save", "Saved by Firelight", "Save while the Ocarina theme is on."),
        Ach("song_wisp", "Psst.", "Talk to the wisp at camp (Ocarina)."),
        Ach("honk", "Do Not Tap the Goose", "Tap the goose until something happens (Ocarina)."),
        Ach("chest_open", "Treasure!", "Open the chest at camp (Ocarina)."),
        Ach("chest_ten", "Collector", "Find ten different curiosities (Ocarina)."),
        Ach("chest_all", "Hoarder", "Find all thirty curiosities (Ocarina)."),
        Ach("song_first", "First Song", "Play a song on the ocarina (Ocarina)."),
        Ach("song_all", "Songbook", "Play every song on the ocarina (Ocarina)."),
        Ach("song_years", "Grown Up", "Play the Song of Seasons and grow up. Or down (Ocarina)."),
        Ach("song_strip", "Tuck and Roll", "Make the wanderer roll as they walk by (Ocarina)."),
        Ach("shrine_first", "Into the Shrine", "Enter the shrine (Ocarina)."),
        Ach("shrine_key", "Key Holder", "Find a key in the shrine (Ocarina)."),
        Ach("shrine_puzzle", "Block Head", "Push a block onto a plate in the shrine (Ocarina)."),
        Ach("shrine_spin", "Spin to Win", "Do a spin attack in the shrine (Ocarina)."),
        Ach("shrine_boss", "Guardian Down", "Defeat a shrine guardian (Ocarina)."),
        Ach("shrine_deep", "Deep Delver", "Reach the third guardian, deep in the shrine (Ocarina)."),
        Ach("shrine_heart", "Stronger Heart", "Pick up a heart container in the shrine (Ocarina)."),
        Ach("song_unlock", "The Seal Breaks", "Open a card while the Ocarina theme is on, and hear it."),
        Ach("song_snow", "First Snow", "Visit camp in winter (Ocarina)."),
        Ach("song_shop", "Fine Wares", "Buy something from Mossback (Ocarina)."),
        Ach("song_hat", "Dressed for the Road", "Wear a hat (Ocarina)."),
        Ach("song_rich", "Glimmering", "Have 500 glimmers at once (Ocarina)."),
        Ach("song_fish", "Gone Fishing", "Catch something at the pond (Ocarina)."),
        Ach("song_boot", "Sole Survivor", "Fish an old boot out of the pond (Ocarina)."),
        Ach("song_fish_all", "Master Angler", "Catch every kind of fish, in every season (Ocarina)."),
        Ach("song_elder", "Elder of the Pond", "Catch the oldest thing in the pond (Ocarina)."),
        Ach("shrine_dark", "Lights Out", "Clear a dark room in the shrine (Ocarina)."),
        Ach("shrine_ice", "On Thin Ice", "Clear an ice room in the shrine (Ocarina)."),
        Ach("shrine_altar", "The Secret Song", "Walk the right song on a rune altar (Ocarina)."),
        Ach("shrine_warden", "The First Seal", "Defeat the Drowned Warden under the shrine (Ocarina)."),
        Ach("shrine_smith", "The Second Seal", "Defeat the Cinder Smith in the burning forge (Ocarina)."),
        Ach("shrine_thorn", "The Third Seal", "Defeat the Thornmother in the overgrown temple (Ocarina)."),
        Ach("shrine_wolf", "The Wolf Beneath", "Chain Gloamfang at the bottom of the shrine (Ocarina)."),
        Ach("shrine_relic5", "Well Equipped", "Carry five pieces of gear in one shrine run (Ocarina)."),
        Ach("shrine_goose", "Goose Diplomacy", "Beat the wolf with the Brave Goose at your side (Ocarina)."),
        Ach("shrine_untouched", "Untouched", "Beat a chapter guardian without taking a hit (Ocarina)."),
        Ach("song_beasts", "Field Notes", "Fill every page of the bestiary (Ocarina)."),
        Ach("song_quests", "Legend of the Road", "Finish every quest in the adventure log (Ocarina)."),
        Ach("smile_save", "Saved With a Smile", "Save while the All Smiles theme is on."),
        Ach("poked", "Ding Ding", "Ring the front desk (All Smiles)."),
        Ach("smile_strip", "Hop Along", "Make the round one hop as he jogs by (All Smiles)."),
        Ach("nice_machine", "Case Closed", "Close a case file (All Smiles)."),
        Ach("overflowing", "Caseload", "Close twenty-five case files (All Smiles)."),
        Ach("take_number", "Take a Number", "Take a ticket at the front desk (All Smiles)."),
        Ach("eotm", "Honourable Mention", "Check on the employee of the month five times (All Smiles)."),
        Ach("rush_first", "Clocked In", "Start a shift of Smile Rush (All Smiles)."),
        Ach("rush_50", "Smile Quota", "Cheer up fifty people in one shift of Smile Rush (All Smiles)."),
        Ach("combo_platter", "Combo Platter", "Reach a x10 combo in Smile Rush (All Smiles)."),
        Ach("boundaries", "Respectful", "Leave ten people who said they're good alone in one shift (All Smiles)."),
        Ach("look_busy", "Look Busy", "Cheer someone up while the boss is watching (All Smiles)."),
        Ach("hat_trick", "Little Hats", "Hand out little hats in Smile Rush (All Smiles)."),
        Ach("on_hold", "On Hold", "Stay on hold in the waiting room for a whole minute (All Smiles).")
    )
}
