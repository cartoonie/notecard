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
 *    - · is a middle dot (·), … is an ellipsis (…).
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
    val THEMES = listOf(
        //       name                bg         mantle     crust      surface    surface2   text       sub        muted      textMuted  accent     eye
        C.Theme("Amber eyes",       "#100c1c", "#0b0813", "#07050c", "#1a1430", "#251d42", "#ece8f8", "#a79fc4", "#6f6790", "#8e86ad", "#a78bfa", "#f5b942"),
        C.Theme("Green eyes",       "#0b1411", "#070e0b", "#040806", "#11201a", "#1a3027", "#e6f4ec", "#9cbfae", "#5f8571", "#779c89", "#86efac", "#34d399"),
        C.Theme("Blue eyes",        "#0b1020", "#070b17", "#04060d", "#111a33", "#1b294d", "#e6eefc", "#9fb2d6", "#62759c", "#8094b9", "#7dd3fc", "#60a5fa"),
        C.Theme("Copper eyes",      "#17100b", "#100a07", "#090604", "#241811", "#36251a", "#f6ece4", "#c8ad98", "#8a6f5a", "#a78c77", "#fdba74", "#fb923c"),
        C.Theme("Yellow and black", "#0a0a0a", "#050505", "#000000", "#171717", "#262626", "#f5f5f5", "#b3b3b3", "#737373", "#8e8e8e", "#facc15", "#fde047"),
        // Sleep Token vibes: warm black, bone-white text, antique gold, blood-red eyes
        C.Theme("Worship",          "#0d0a09", "#080605", "#040302", "#17110e", "#251a14", "#efe6d8", "#b9a68c", "#6e5c4a", "#988670", "#d4a64a", "#d63a3a")
    )

    // ------------------------------------------------------------------ words
    object Say {
        // home and cards
        const val HOME_TITLE = "Hold a card to your phone"
        const val HOME_SUB = "The cat's watching for it."
        const val SAME_CARD_OPEN = "Same card. It's already open."
        const val SAME_CARD_LOCKED = "Same card. Unlock it below."
        const val CARD_DURING_TOUR = "Card spotted. It opens after the tour."
        const val READ_FAILED = "Couldn't read that one. Hold the card still and try again."
        const val NFC_OFF = "NFC is off. Turn it on to use your cards."
        const val NO_NFC = "This phone has no NFC, so it can't read cards."

        // setting up and unlocking
        const val SETUP_TITLE = "Set up this card"
        const val SETUP_SUB = "Your notes are encrypted with this password before they touch the card."
        const val SETUP_NOTE = "There's no password reset, so pick something you'll remember."
        const val WEAK_TIP = "Tip: 3–4 random words are much harder to guess."
        const val CARD_READY = "Card's ready. Write something, then tap Save."
        const val LOCKED_TITLE = "This card is locked"
        const val WRONG_PASSWORD = "Hmm, that's not this card's password."
        const val FP_OTHER_CARD = "Your fingerprint has another card's password saved. Type this card's password once."

        // saving
        const val UNSAVED_SOME = "Not on the card yet"
        const val UNSAVED_ONE = "1 change not on the card yet"
        const val UNSAVED_MANY = "%d changes not on the card yet"
        const val EDITOR_ON_CARD = "On card"
        const val EDITOR_DRAFT = "Not saved yet"
        const val SAVE_PREPARING = "Getting ready…"
        const val SAVE_PREPARING_SUB = "Encrypting your notes."
        const val SAVE_WAITING = "Hold your card to the phone"
        const val SAVE_WAITING_SUB = "Keep it still until it buzzes."
        const val SAVE_WRITING = "Writing… keep it still"
        const val SAVED = "Saved. Purr."
        const val SAVED_SUB = "Your notes are tucked away on the card."
        const val SAVE_FAILED = "Couldn't save"
        const val TOO_BIG = "That's more than this card holds (%d bytes). Trim a note or turn off a card plugin."
        const val OTHER_CARD = "This card has different notes or another password. Unlock it first, or wipe it."
        const val SWITCHED_CARD_TITLE = "Some changes aren't on a card yet"

        // wiping
        const val WIPE_TITLE = "Wipe a card?"
        const val WIPE_SUB = "Erases everything on the card you tap next. This can't be undone."
        const val WIPE_WAITING = "Hold the card to wipe it"
        const val WIPED = "Card wiped. Clean slate."
        const val WIPED_SUB = "Set it up again with a new password whenever you like."

        // notes
        const val EMPTY_TITLE = "No notes yet"
        const val EMPTY_SUB = "Tap + and write the first one."
        const val BURNED = "Poof. That note's gone. Save to clear it from the card."
        const val DELETED = "Note deleted."
        const val REPEATS_RESET = "Fresh start: your repeating checklists reset. Save to keep it."
        const val COPIED = "Copied. It clears itself in a minute."
        const val PASSWORD_SET = "New password ready. Save to put it on the card."

        const val FOOTER = "NoteCard 4.2 · notes live only on your card"
    }
}
