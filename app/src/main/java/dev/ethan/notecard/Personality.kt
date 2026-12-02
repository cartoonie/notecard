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
    //            borders and ritual words; C.POP for 60s type, a record logo and pop words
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
        // Pop style, and the one light theme: 60s cream paper, ink, mod teal, tangerine eyes
        C.Theme("Merseybeat",       "#f4ead5", "#eadcc0", "#fffaf0", "#fbf4e4", "#ede2c8", "#1d1a16", "#4e463c", "#9a8a6e", "#5f5342", "#175a62", "#974006",
            style = C.POP, green = "#25662a", red = "#b3261e", blue = "#1e5aa8")
    )

    // ------------------------------------------------------------------ words
    // Each line is what the app says. Lines written r("normal", "ritual", "pop") have extra
    // wording for ritual themes (Worship) and pop themes (Merseybeat).
    object Say {
        private fun r(normal: String, ritual: String = normal, pop: String = normal) = when {
            C.ritual -> ritual
            C.pop -> pop
            else -> normal
        }

        // home and cards
        val HOME_TITLE get() = r("Hold a card to your phone", "Present your card", "Pop your card on the phone")
        val HOME_SUB get() = r("The cat's watching for it.", "The cat is listening.", "The cat's all ears.")
        const val SAME_CARD_OPEN = "Same card. It's already open."
        const val SAME_CARD_LOCKED = "Same card. Unlock it below."
        const val CARD_DURING_TOUR = "Card spotted. It opens after the tour."
        const val READ_FAILED = "Couldn't read that one. Hold the card still and try again."
        const val NFC_OFF = "NFC is off. Turn it on to use your cards."
        const val NO_NFC = "This phone has no NFC, so it can't read cards."
        const val UNNAMED_CARD = "Unnamed card"

        // setting up and unlocking
        val SETUP_TITLE get() = r("Set up this card", "Bind this card")
        const val SETUP_SUB = "Your notes are encrypted with this password before they touch the card."
        const val SETUP_NOTE = "There's no password reset, so pick something you'll remember."
        const val WEAK_TIP = "Tip: 3–4 random words are much harder to guess."
        val CARD_READY get() = r("Card's ready. Write something, then tap Save.", "The card is bound. Write, then offer it to the card.", "Card's ready. Write something, then press it with Save.")
        val LOCKED_TITLE get() = r("This card is locked", "This card is sealed", "Under lock and key")
        val WRONG_PASSWORD get() = r("Hmm, that's not this card's password.", "The seal does not yield.", "Not that one, mate.")
        const val FP_OTHER_CARD = "Your fingerprint has another card's password saved. Type this card's password once."
        const val FP_OFFER_TITLE = "Use fingerprint for this card too?"
        const val FP_OFFER_SUB = "Each card keeps its own saved password, so this won't change your other cards."
        const val FP_UPDATE_TITLE = "Update fingerprint for this card?"
        const val FP_UPDATE_SUB = "The saved password didn't open this card. Save the one you just typed instead?"

        // saving
        val SAVE_BUTTON get() = r("Save", "Offer", "Press")
        val UNSAVED_SOME get() = r("Not on the card yet", "Not yet offered to the card", "Not pressed yet")
        val UNSAVED_ONE get() = r("1 change not on the card yet", "1 change awaits the card", "1 change not pressed yet")
        val UNSAVED_MANY get() = r("%d changes not on the card yet", "%d changes await the card", "%d changes not pressed yet")
        val EDITOR_ON_CARD get() = r("On card", "Kept", "On the record")
        val EDITOR_DRAFT get() = r("Not saved yet", "Awaiting", "Not pressed yet")
        const val SAVE_PREPARING = "Getting ready…"
        const val SAVE_PREPARING_SUB = "Encrypting your notes."
        val SAVE_WAITING get() = r("Hold your card to the phone", "Present your card", "Pop your card on the phone")
        val SAVE_WAITING_SUB get() = r("Keep it still until it buzzes.", "Hold it still. The cat is listening.", "Hold still while it spins up.")
        const val SAVE_WRITING = "Writing… keep it still"
        val SAVED get() = r("Saved. Purr.", "Your offering has been received.", "Pressed. Smashing!")
        val SAVED_SUB get() = r("Your notes are tucked away on the card.", "The notes rest on the card.", "Your notes are on the record.")
        const val SAVE_FAILED = "Couldn't save"
        const val TOO_BIG = "That's more than this card holds (%d bytes). Trim a note or turn off a card plugin."
        const val OTHER_CARD = "This card has different notes or another password. Unlock it first, or wipe it."
        const val SWITCHED_CARD_TITLE = "Some changes aren't on a card yet"

        // backups
        const val BACKUP_TITLE = "Back up to another card"
        const val BACKUP_ROW = "Back up to another card"
        const val BACKUP_SAVE_FIRST = "Save first, so the backup has your latest notes."
        val BACKUP_WAITING get() = r("Hold the backup card to the phone", "Present the second card")
        const val BACKUP_WAITING_SUB = "Use a blank card, or an older backup of this one."
        val BACKED_UP get() = r("Backed up. Nine lives.", "The notes now rest on two cards.", "Backed up. A second pressing.")
        const val BACKED_UP_SUB = "It opens with the same password. Keep it somewhere safe."
        const val BACKUP_SAME_CARD = "That's the same card. Use a different one for the backup."
        const val BACKUP_OTHER = "That card has other notes on it. Wipe it first if you want it as a backup."
        const val BACKUP_NEVER = "Never"
        const val BACKUP_STALE = "Your latest save isn't on the backup yet."

        // wiping
        const val WIPE_TITLE = "Wipe a card?"
        const val WIPE_SUB = "Erases everything on the card you tap next. This can't be undone."
        val WIPE_WAITING get() = r("Hold the card to wipe it", "Present the card to be cleansed")
        val WIPED get() = r("Card wiped. Clean slate.", "The card is cleansed.", "Card wiped. A fresh side.")
        const val WIPED_SUB = "Set it up again with a new password whenever you like."

        // notes
        val EMPTY_TITLE get() = r("No notes yet", "Silence.", "Blank side.")
        val EMPTY_SUB get() = r("Tap + and write the first one.", "Tap + to begin.", "Tap + to lay down the first track.")
        val BURNED get() = r("Poof. That note's gone. Save to clear it from the card.", "It has burned. Save to finish the rite.", "Gone in a flash. Save to clear it from the card.")
        const val DELETED = "Note deleted."
        const val REPEATS_RESET = "Fresh start: your repeating checklists reset. Save to keep it."
        const val COPIED = "Copied. It clears itself in a minute."
        const val PASSWORD_SET = "New password ready. Save to put it on the card."

        // the cat
        const val PET_HINT = "The cat. Touch and hold to pet."

        // the card cat (optional plugin)
        const val PET_ADOPT_TITLE = "Adopt the card cat"
        const val PET_ADOPT_SUB = "A small cat that lives on this card. Feed it now and then. It never dies; it just sulks."
        const val PET_NAME_HINT = "Its name"
        const val PET_DEFAULT_NAME = "Mochi"
        const val PET_ADOPTED = "Meet %s. Save to card so it can move in."
        const val PET_FED = "%s ate. Save to card so it remembers."
        const val PET_ASLEEP = "Asleep"
        /** By hunger: full, content, peckish, hungry, sulking. */
        val PET_MOODS = listOf("Full and purring", "Content", "Watching you\u2026", "Grumpy. Feed me.", "Sulking")

        // the home-screen widget
        const val WIDGET_AWAKE = "Keeping watch"
        const val WIDGET_SLEEPY = "Sleepy"
        const val WIDGET_HAPPY = "Happy you saved"
        const val WIDGET_BORED = "Bored. Visit sometime?"
        const val WIDGET_BACKUP_OLD = "%s: last backup %d days ago"
        const val WIDGET_NO_BACKUP = "%s: no backup yet"
        const val ACHIEVEMENT = "Achievement unlocked · %s"

        const val FOOTER = "NoteCard %s \u00b7 notes live only on your card"
    }

    // ------------------------------------------------------------------ achievements
    // key (don't change), title, how to get it
    val ACHIEVEMENTS = listOf(
        Ach("hello", "Hello, cat", "Tap your first card."),
        Ach("first_save", "Into the card", "Save to a card for the first time."),
        Ach("saves_10", "Regular", "Save 10 times."),
        Ach("saves_100", "Devoted", "Save 100 times."),
        Ach("night_owl", "Night owl", "Save between midnight and 5 a.m."),
        Ach("early_bird", "Early bird", "Save between 5 and 7 a.m."),
        Ach("streak_7", "Creature of habit", "Use NoteCard 7 days in a row."),
        Ach("pet_1", "Gentle hands", "Pet the cat (touch and hold its eyes)."),
        Ach("pet_25", "Cat person", "Pet the cat 25 times."),
        Ach("named", "It has a name", "Give a card a name."),
        Ach("backup", "Nine lives", "Back up a card to another card."),
        Ach("wiped", "Clean slate", "Wipe a card."),
        Ach("full", "Every byte counts", "Save a card that's at least 90% full."),
        Ach("burned", "Up in smoke", "Read a burn-after-reading note."),
        Ach("perfect", "Teacher's pet", "Get every flashcard right in one run."),
        Ach("themes", "All the eyes", "Try every theme."),
        Ach("who", "Who goes there?", "Type a wrong password three times in a row."),
        Ach("devotee", "Devotee", "Save while the Worship theme is on."),
        Ach("pressed", "Smashing!", "Save while the Merseybeat theme is on."),
        Ach("adopt", "A cat of your own", "Adopt the card cat."),
        Ach("well_fed", "Well fed", "Feed the card cat 10 times.")
    )
}
