package dev.ethan.notecard

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Makes the home-screen icon match the theme, the way the widget does. Android has no "set my
 * icon" call, so the manifest has one launcher entry (an activity-alias) per theme, each with its
 * own icon, and exactly one is switched on at a time.
 *
 * The switch happens when you leave the app (onStop), so nothing flickers while you're using it.
 * Some launchers move the icon back to the app drawer when it changes; Settings can turn this off.
 */
object LauncherIcon {
    /** One per theme, in the same order as Personality.THEMES (alias names .Icon<Key>). */
    val KEYS = listOf("Amber", "Green", "Blue", "Copper", "Yellow", "Worship", "Mersey", "Paper", "Xmas", "Disco", "Cosmic", "Aero", "Backrooms", "Plaid", "Term", "Mmo", "Dig", "Dual", "Vintage", "Funnies", "Kawaii", "Other", "Lab", "Drop", "Poly", "Meta", "Geode", "Coffee", "Vapor", "Garage", "Cnc", "Camp", "Abyss", "Arcade", "Garden", "Rainy", "Beach", "Asmr", "Door", "Bricks", "Blocks", "Cape", "Smile", "Song")

    /**
     * Whether icon matching starts on. Samsung's launcher can leave a dead shortcut behind when the
     * icon changes, so it starts off there (it can still be turned on in Settings).
     */
    val DEFAULT_ON: Boolean get() = !android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    private fun component(c: Context, i: Int) = ComponentName(c.packageName, "dev.ethan.notecard.Icon" + KEYS[i])

    /** Turns on the icon for [theme] (or the default one when matching is off) and the rest off. */
    fun apply(c: Context, theme: Int, match: Boolean) {
        val want = if (match && theme in KEYS.indices) theme else 0
        val pm = c.packageManager
        try {
            // Switch the new one on first, so there's never a moment with no icon at all.
            set(pm, component(c, want), true, want == 0)
            for (i in KEYS.indices) if (i != want) set(pm, component(c, i), false, i == 0)
        } catch (e: Exception) {
            // A launcher entry missing or refused: keep whatever icon there is.
        }
    }

    private fun set(pm: PackageManager, cn: ComponentName, on: Boolean, onByDefault: Boolean) {
        val now = when (pm.getComponentEnabledSetting(cn)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> onByDefault
            else -> false
        }
        if (now == on) return
        pm.setComponentEnabledSetting(
            cn,
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }
}
