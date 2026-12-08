package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every theme in Personality.kt keeps its text readable (WCAG AA, 4.5:1). */
class ThemeTest {
    private fun lum(hex: String): Double {
        val h = hex.removePrefix("#")
        fun ch(i: Int): Double {
            val c = h.substring(i, i + 2).toInt(16) / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch(0) + 0.7152 * ch(2) + 0.0722 * ch(4)
    }

    private fun contrast(a: String, b: String): Double {
        val x = lum(a); val y = lum(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun check(theme: String, what: String, fg: String, bg: String) {
        val c = contrast(fg, bg)
        assertTrue("$theme: $what is only %.2f:1".format(c), c >= 4.5)
    }

    @Test fun textIsReadableInEveryTheme() {
        for (t in Personality.THEMES) {
            for ((bgName, bg) in listOf("bg" to t.bg, "surface" to t.surface, "surface2" to t.surface2)) {
                check(t.name, "text on $bgName", t.text, bg)
                check(t.name, "sub on $bgName", t.sub, bg)
                check(t.name, "textMuted on $bgName", t.textMuted, bg)
            }
            check(t.name, "button label (crust on accent)", t.crust, t.accent)
            check(t.name, "accent on bg", t.accent, t.bg)
            t.green?.let { check(t.name, "green on bg", it, t.bg) }
            t.red?.let { check(t.name, "red on bg", it, t.bg) }
            t.blue?.let { check(t.name, "blue on bg", it, t.bg) }
        }
    }

    @Test fun themeNamesAreUnique() {
        val names = Personality.THEMES.map { it.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test fun styledThemesExist() {
        val byName = Personality.THEMES.associateBy { it.name }
        assertEquals(C.RITUAL, byName["Worship"]?.style)
        assertEquals(C.POP, byName["Merseybeat"]?.style)
        assertEquals(C.PAPER, byName["Paper"]?.style)
        assertEquals(C.FESTIVE, byName["Christmas"]?.style)
        assertEquals(C.GLAM, byName["Disco, Occasionally"]?.style)
        assertEquals(C.COSMIC, byName["Shine On"]?.style)
        assertEquals(C.AERO, byName["Furtiger Aero"]?.style)
        assertEquals(C.LIMINAL, byName["Backrooms"]?.style)
        assertEquals(C.PLAID, byName["Ludicrous Speed"]?.style)
        assertEquals(4, Plaid.SPEEDS.size)
        assertEquals(C.TERM, byName["Riced"]?.style)
        assertEquals(C.MMO, byName["Old School"]?.style)
        assertEquals(C.DIG, byName["Deep Dig"]?.style)
        assertEquals(C.DUAL, byName["Dual Screen"]?.style)
        assertEquals(C.VINTAGE, byName["Vintage"]?.style)
        assertEquals(C.FUNNIES, byName["Sunday Funnies"]?.style)
        assertEquals(C.KAWAII, byName["Kawaii"]?.style)
        assertEquals(C.OTHER, byName["Other Side"]?.style)
        assertEquals(C.LAB, byName["Test Chamber"]?.style)
        assertEquals(C.DROP, byName["Limited Drop"]?.style)
        assertEquals(C.POLY, byName["64-Bit"]?.style)
        assertEquals(C.META, byName["Yet Another Theme"]?.style)
        assertEquals(C.GEODE, byName["Geode"]?.style)
        assertEquals(C.ARCADE, byName["Arcade"]?.style)
        assertEquals(C.RAINY, byName["Rainy Day"]?.style)
        assertEquals(C.BEACH, byName["Long Beach"]?.style)
        assertEquals(C.ASMR, byName["ASMR Mom"]?.style)
        assertEquals(C.DOOR, byName["Little Door"]?.style)
        assertEquals(C.BRICKS, byName["Bricks"]?.style)
        assertEquals(C.BLOCKS, byName["Blocks"]?.style)
        assertEquals(C.CAPE, byName["Issue One"]?.style)
        assertEquals(C.SMILE, byName["All Smiles"]?.style)
        // The Looks themes are numbered after the hand-wired ones, with no gaps
        assertEquals(C.SONG, byName["Ocarina"]?.style)
        assertEquals((C.GEODE..C.SONG).toList(), Personality.THEMES.map { it.style }.filter { it >= C.GEODE })
        assertEquals(7, Personality.AERO_SKY.size)
    }

    @Test fun everyThemeHasAnAppIcon() {
        // LauncherIcon.KEYS lines up with the themes; the manifest has an .Icon<Key> alias for each.
        assertEquals(Personality.THEMES.size, LauncherIcon.KEYS.size)
    }

    @Test fun altarHasTheFourAlbums() {
        assertEquals(listOf(12, 12, 12, 10), Altar.ALBUMS.map { it.songs.size })
        assertEquals(46, Altar.total)
        for (a in Altar.ALBUMS) assertEquals(a.title, a.songs.size, a.songs.toSet().size)
        assertEquals(4, Altar.CANDLES.size)
    }

    @Test fun darkSideIsWellFormed() {
        // Seven laser colours, all valid #RRGGBB, and the timer lengths in order
        assertEquals(7, Personality.LASERS.size)
        for (c in Personality.LASERS) assertTrue(c, Regex("#[0-9a-fA-F]{6}").matches(c))
        assertEquals(Personality.TIMER_MINUTES.sorted(), Personality.TIMER_MINUTES)
        assertTrue(DarkSide.LORE.size >= 5)
    }

    @Test fun xpCurveMatchesTheClassicTable() {
        assertEquals(0L, XpCurve.xpFor(1))
        assertEquals(83L, XpCurve.xpFor(2))
        assertEquals(1154L, XpCurve.xpFor(10))
        assertEquals(13034431L, XpCurve.xpFor(99))
        assertEquals(99, XpCurve.levelOf(13034431L))
        assertEquals(1, XpCurve.levelOf(82L))
    }

    @Test fun achievementKeysAreUnique() {
        val keys = Personality.ACHIEVEMENTS.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
    }
}
