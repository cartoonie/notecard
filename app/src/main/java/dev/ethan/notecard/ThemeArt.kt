package dev.ethan.notecard

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.View

/*
 * The bits of a theme that more than one place draws: its logo, the scene behind the app, and the
 * backdrop drawable. The app, the home-screen widget and the friends list all ask here, so a theme
 * looks the same wherever it shows up.
 */

/** The logo a theme style shows in its header. */
fun logoForStyle(style: Int): Int = Looks.forStyle(style)?.logo ?: when (style) {
    C.RITUAL -> R.drawable.ic_sigil
    C.POP -> R.drawable.ic_vinyl
    C.FESTIVE -> R.drawable.ic_ornament
    C.GLAM -> R.drawable.ic_discocat
    C.COSMIC -> R.drawable.ic_mooncat
    C.AERO -> R.drawable.ic_aerocat
    C.LIMINAL -> R.drawable.ic_backcat
    C.PLAID -> R.drawable.ic_plaidcat
    C.TERM -> R.drawable.ic_termcat
    C.MMO -> R.drawable.ic_questcat
    C.DIG -> R.drawable.ic_digcat
    C.DUAL -> R.drawable.ic_dualcat
    C.VINTAGE -> R.drawable.ic_cameocat
    C.FUNNIES -> R.drawable.ic_funniescat
    C.KAWAII -> R.drawable.ic_mochi
    C.OTHER -> R.drawable.ic_pillcat
    C.LAB -> R.drawable.ic_labcat
    C.DROP -> R.drawable.ic_dropcat
    C.POLY -> R.drawable.ic_polycat
    C.META -> Meta.LOGOS[0]
    else -> R.drawable.ic_ear_mark
}

/** A tint for logos that are one-colour marks (the sigil and the record), from that theme's own colours. */
fun logoTint(t: C.Theme): Int? = when (t.style) {
    C.RITUAL -> android.graphics.Color.parseColor(t.accent)
    C.POP -> android.graphics.Color.parseColor(t.text)
    else -> null
}

/** Which scene sits behind the app in the current theme, or null for none. */
fun backdropKey(c: Context): String? {
    val prefs = c.getSharedPreferences("app", Context.MODE_PRIVATE)
    return when {
        Looks.cur?.backdrop != null -> "look${C.style}"
        C.festive && prefs.getBoolean("snow", Personality.SNOW) -> "snow"
        C.glam && prefs.getBoolean("glitter", Personality.GLITTER) -> "glitter"
        C.cosmic && prefs.getBoolean("stars", Personality.STARS) -> "stars"
        C.aero -> "aero"
        C.liminal -> "wallpaper"
        C.plaid -> "warp"
        C.dig -> "cave"
        C.vintage -> "film"
        C.other -> "damask"
        C.lab -> "labwall"
        C.drop -> "stickers"
        C.kawaii && prefs.getBoolean("sakura", true) -> "sakura"
        else -> null
    }
}

/** Makes the scene for [key]. */
fun makeBackdrop(c: Context, key: String): View =
    if (key.startsWith("look")) Looks.cur!!.backdrop!!(c) else when (key) {
        "snow" -> Snowfall(c); "stars" -> Starfield(c); "aero" -> AeroBackdrop(c); "wallpaper" -> Wallpaper(c)
        "warp" -> WarpField(c).apply { speed = Plaid.speed }; "cave" -> CaveWall(c); "film" -> FilmGrain(c); "damask" -> Damask(c)
        "labwall" -> LabWall(c); "stickers" -> Stickers(c); "sakura" -> Sakura(c); else -> Glitter(c)
    }

/** The window's backdrop when it's a picture rather than a colour. */
fun rootDrawable(c: Context): Drawable? = when {
    Looks.cur?.root != null -> Looks.cur!!.root!!(c)
    C.aero -> Aero.Sky()
    C.term -> Rice.Wall()
    C.funnies -> Funnies.Newsprint(c.resources.displayMetrics.density)
    C.meta -> Meta.Quilt(c.resources.displayMetrics.density)
    else -> null
}

/** What friends are called in each theme. */
fun friendsWord(): String = when (C.NAME) {
    "Worship" -> "congregation"; "Merseybeat" -> "fan club"; "Disco, Occasionally" -> "dance floor"; "Shine On" -> "the crew"
    "Furtiger Aero" -> "buddy list"; "Backrooms" -> "other wanderers"; "Ludicrous Speed" -> "the crew"; "Riced" -> "~/friends"
    "Old School" -> "friends list"; "Deep Dig" -> "the squad"; "Dual Screen" -> "chat room"; "Vintage" -> "pen pals"
    "Sunday Funnies" -> "the gang"; "Kawaii" -> "besties"; "Other Side" -> "imaginary friends"; "Test Chamber" -> "test subjects"
    "Limited Drop" -> "the crew"; "64-Bit" -> "player 2"; "Yet Another Theme" -> "friends (also a theme)"; "Geode" -> "the cluster"
    "Coffee Shop" -> "the regulars"; "Vaporwave" -> "ｆｒｉｅｎｄｓ"; "Garage Rock" -> "the band"; "Toolpath" -> "the shop"
    "Campfire" -> "camp buddies"; "Deep Sea" -> "the pod"; "Arcade" -> "player 2s"; "Cottage Garden" -> "the neighbours"
    "Rainy Day" -> "umbrella buddies"; "Long Beach" -> "the crew"; "ASMR Mom" -> "your little friends"; "Little Door" -> "the neighbours"
    "Bricks" -> "build crew"; "Blocks" -> "the server"; "Issue One" -> "the league"; "All Smiles" -> "happy friends"; "Christmas" -> "nice list"; "Paper" -> "correspondents"
    else -> "friends"
}
