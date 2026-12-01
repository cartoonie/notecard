package dev.ethan.notecard

import android.graphics.Color

/** Cat-eye themes. GEM is the main accent, AMBER the "eye" highlight. */
object C {
    class Theme(
        val name: String, val bg: String, val mantle: String, val crust: String,
        val surface: String, val surface2: String, val text: String, val sub: String,
        val muted: String, val textMuted: String, val accent: String, val eye: String
    )

    val THEMES = listOf(
        Theme("Amber eyes", "#100c1c", "#0b0813", "#07050c", "#1a1430", "#251d42", "#ece8f8", "#a79fc4", "#6f6790", "#8e86ad", "#a78bfa", "#f5b942"),
        Theme("Green eyes", "#0b1411", "#070e0b", "#040806", "#11201a", "#1a3027", "#e6f4ec", "#9cbfae", "#5f8571", "#779c89", "#86efac", "#34d399"),
        Theme("Blue eyes", "#0b1020", "#070b17", "#04060d", "#111a33", "#1b294d", "#e6eefc", "#9fb2d6", "#62759c", "#8094b9", "#7dd3fc", "#60a5fa"),
        Theme("Copper eyes", "#17100b", "#100a07", "#090604", "#241811", "#36251a", "#f6ece4", "#c8ad98", "#8a6f5a", "#a78c77", "#fdba74", "#fb923c"),
        Theme("Yellow and black", "#0a0a0a", "#050505", "#000000", "#171717", "#262626", "#f5f5f5", "#b3b3b3", "#737373", "#8e8e8e", "#facc15", "#fde047")
    )

    var BG = 0; var MANTLE = 0; var CRUST = 0; var SURFACE = 0; var SURFACE2 = 0
    var TEXT = 0; var SUBTEXT = 0; var GEM = 0; var AMBER = 0

    /** Decoration only: inactive icons, markup dimming, separators. Not for text. */
    var MUTED = 0

    /** Faded text (hints, descriptions, captions). At least 4.5:1 on BG in every theme. */
    var TEXT_MUTED = 0

    val GREEN = Color.parseColor("#8bd5a0")
    val RED = Color.parseColor("#f27d9a")
    val BLUE = Color.parseColor("#89b4fa")

    init { apply(0) }

    fun apply(i: Int) {
        val t = THEMES[i.coerceIn(0, THEMES.lastIndex)]
        BG = Color.parseColor(t.bg); MANTLE = Color.parseColor(t.mantle); CRUST = Color.parseColor(t.crust)
        SURFACE = Color.parseColor(t.surface); SURFACE2 = Color.parseColor(t.surface2)
        TEXT = Color.parseColor(t.text); SUBTEXT = Color.parseColor(t.sub); MUTED = Color.parseColor(t.muted)
        TEXT_MUTED = Color.parseColor(t.textMuted)
        GEM = Color.parseColor(t.accent); AMBER = Color.parseColor(t.eye)
    }

    /** Same colour with a new alpha (0..1). */
    fun alpha(c: Int, a: Float): Int = (c and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)

    /** Hairline border: 1dp SURFACE2 at 60% alpha. */
    val HAIRLINE: Int get() = alpha(SURFACE2, 0.6f)

    /** Pressed state: TEXT at 12% alpha. */
    val RIPPLE: Int get() = alpha(TEXT, 0.12f)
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
    const val R_CARD = 20
    const val R_BTN = 16
    const val R_FIELD = 14
    const val R_PILL = 999
    const val R_SHEET = 28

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
