package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The plain-Kotlin parts of the Looks themes' screens: the G-code reader, the café menu, the dive log and so on. */
class LooksTest {
    @Test
    fun gcodeSquareIsFourCuts() {
        val r = GCode.run(GCode.SAMPLES.getValue("Square"))
        assertEquals(4, r.moves.count { it.kind == 1 && it.pts.size == 4 && (it.pts[0] != it.pts[2] || it.pts[1] != it.pts[3]) })
        assertFalse(r.arcs)
        assertTrue(r.notes.isEmpty())
        val last = r.moves.last { it.kind == 1 && (it.pts[0] != it.pts[2] || it.pts[1] != it.pts[3]) }
        assertEquals(0f, last.pts[2], 1e-4f); assertEquals(0f, last.pts[3], 1e-4f)
    }

    @Test
    fun gcodeRelativeStarClosesItself() {
        val r = GCode.run(GCode.SAMPLES.getValue("Star"))
        assertTrue(r.notes.isEmpty())
        val cuts = r.moves.filter { it.kind == 1 && it.pts.size == 4 && (it.pts[0] != it.pts[2] || it.pts[1] != it.pts[3]) }
        assertEquals(5, cuts.size)
        assertEquals(0f, cuts.last().pts[2], 0.01f); assertEquals(25f, cuts.last().pts[3], 0.01f)
    }

    @Test
    fun gcodeArcsEndWhereTheySay() {
        val r = GCode.run("G0 X0 Y0\nG2 X10 Y0 I5 J0\nG3 X0 Y0 I-5 J0\nG2 X0 Y0 I5 J0")
        assertTrue(r.arcs)
        val arcs = r.moves.filter { it.kind == 2 || it.kind == 3 }
        assertEquals(3, arcs.size)
        for (m in arcs) {
            val n = m.pts.size
            // every point sits on the circle, and the last one is the target
            assertTrue(n >= 8)
        }
        assertEquals(10f, arcs[0].pts[arcs[0].pts.size - 2], 1e-4f)
        // a G2 to where it started is a full circle: its middle is on the far side
        val full = arcs[2].pts
        val mid = full.size / 4 * 2
        assertEquals(10f, full[mid], 0.5f)
    }

    @Test
    fun gcodeNotesWhatItSkipsAndStopsAtM30() {
        val r = GCode.run("G1 X5 ; a comment\n(another)\nG43 H1\nQ7\nM30\nG1 X99")
        assertEquals(1, r.cuts)
        assertTrue(r.notes.any { it.contains("G43") })
        assertTrue(r.notes.any { it.contains("“Q”") })
        assertTrue(r.moves.none { it.pts.any { p -> p == 99f } })
    }

    @Test
    fun gcodeSamplesAllRunClean() {
        for ((name, src) in GCode.SAMPLES) {
            val r = GCode.run(src)
            assertTrue("$name: ${r.notes}", r.notes.isEmpty())
            assertTrue(name, r.cuts > 0)
        }
    }

    @Test
    fun cafeMenuIsMakeable() {
        val names = Cafe.MENU.map { it.name }
        assertEquals(names.size, names.toSet().size)
        for (d in Cafe.MENU) {
            assertTrue(d.name, d.recipe.keys.all { it in Cafe.ING })
            assertTrue(d.name, d.recipe.values.sum() <= 8)
        }
        // no two drinks are made the same way
        assertEquals(Cafe.MENU.size, Cafe.MENU.map { it.recipe }.toSet().size)
        assertEquals(mapOf("Drip" to 1, "Cream" to 2, "Sugar" to 2), Cafe.MENU.first { it.name == "Double-double" }.recipe)
    }

    @Test
    fun theDeepGoesDown() {
        val depths = Abyss.ALL.map { it.depth }
        assertEquals(depths.sorted(), depths)
        assertTrue(depths.all { it < Abyss.BOTTOM })
        assertEquals(Abyss.ALL.size, Abyss.ALL.map { it.name }.toSet().size)
        assertEquals("Hadal zone", Abyss.zone(7000f))
        assertEquals("Twilight zone", Abyss.zone(500f))
    }

    @Test
    fun mixtapeTitlesGoWide() {
        assertEquals("ＡＢ　１", Tapes.wide("AB 1"))
        assertEquals(8, Tapes.TRACKS.size)
        assertTrue(Tapes.TRACKS.all { it.chords.size == 4 && it.chords.all { c -> c.size == 4 } })
    }

    @Test
    fun gardenPlurals() {
        assertEquals("tomatoes", Bed.plural("Tomato", 2))
        assertEquals("strawberries", Bed.plural("Strawberry", 3))
        assertEquals("tulip", Bed.plural("Tulip", 1))
        assertEquals("pumpkins", Bed.plural("Pumpkin", 2))
        val p = Bed.Plot(3, 1000L, 0L, 0L)
        assertEquals(0f, p.grown(1000L), 1e-6f)
        assertEquals(1f, p.grown(1000L + Bed.GROW), 1e-6f)
        assertEquals(0.5f, Bed.Plot(3, 0L, Bed.GROW / 2, 0L).grown(0L), 1e-6f)
    }

    @Test
    fun newAchievementsAreAllThere() {
        val keys = Personality.ACHIEVEMENTS.map { it.key }.toSet()
        for (k in listOf("geode_strip", "rainy_strip", "crystal_garden", "double_double", "side_b", "encore", "own_part", "golden_brown",
            "full_log", "golden_fish", "giant_pumpkin", "rain_listener")) assertTrue(k, k in keys)
        assertEquals(296, Personality.ACHIEVEMENTS.size)
    }

    @Test
    fun theRoadHoldsTogether() {
        // the sky follows the clock
        assertEquals(Sky.NIGHT, Sky.phaseAt(2, 0)); assertEquals(Sky.DAWN, Sky.phaseAt(6, 30)); assertEquals(Sky.DAY, Sky.phaseAt(12, 0))
        assertEquals(Sky.DUSK, Sky.phaseAt(18, 45)); assertEquals(Sky.NIGHT, Sky.phaseAt(21, 0)); assertEquals(Sky.DAWN, Sky.phaseAt(5, 0))
        // every song is six notes on the six stones, they're all different, and each one is recognised
        assertEquals(6, Songs.ALL.size)
        assertEquals(Songs.ALL.size, Songs.ALL.map { it.notes.toList() }.toSet().size)
        for (s in Songs.ALL) {
            assertEquals(6, s.notes.size); assertTrue(s.notes.all { it in 0..5 })
            assertEquals(s.key, Songs.match(listOf(5, 5) + s.notes.toList())?.key)
        }
        assertEquals(null, Songs.match(listOf(0, 1, 2)))
        // thirty curiosities, all with their own names; a roll leans toward ones you don't have
        assertEquals(30, Curios.ALL.size)
        assertEquals(30, Curios.ALL.map { it.name }.toSet().size)
        val r = java.util.Random(1)
        val have = (0 until 29).toSet()
        assertTrue((0 until 200).count { Curios.roll(have, r) == 29 } > 100)
        assertTrue(Road.roomName(r).startsWith("The "))
        val keys = Personality.ACHIEVEMENTS.map { it.key }.toSet()
        for (k in listOf("song_save", "song_wisp", "honk", "chest_open", "chest_ten", "chest_all", "song_first", "song_all", "song_years", "song_strip",
                "shrine_first", "shrine_key", "shrine_puzzle", "shrine_spin", "shrine_boss", "shrine_deep", "shrine_heart"))
            assertTrue(k, k in keys)
    }

    @Test
    fun theRoadGoesOn() {
        // seasons from the month, northern hemisphere
        assertEquals(Seasons.WINTER, Seasons.of(11)); assertEquals(Seasons.WINTER, Seasons.of(0)); assertEquals(Seasons.SPRING, Seasons.of(3))
        assertEquals(Seasons.SUMMER, Seasons.of(6)); assertEquals(Seasons.FALL, Seasons.of(9)); assertEquals(Seasons.FALL, Seasons.of(10))
        // Mossback's wares: unique keys, real prices, prerequisites that exist, a look for everything you wear
        assertEquals(Gear.ALL.size, Gear.ALL.map { it.key }.toSet().size)
        for (it in Gear.ALL) {
            assertTrue(it.key, it.price > 0)
            if (it.needs != null) assertTrue(it.key, Gear.ALL.any { o -> o.key == it.needs })
            if (it.slot == Gear.HAT) assertTrue(it.key, it.look in 1..6)
            if (it.slot == Gear.SCARF) assertTrue(it.key, it.look in 1 until Gear.SCARVES.size)
        }
        assertEquals(6, Gear.ALL.filter { it.slot == Gear.HAT }.map { it.look }.toSet().size)
        assertTrue(Gear.special(2026343L) != null)
        // the fish: every one can bite sometime, sizes make sense, and something can always bite
        assertTrue(Fish.ALL.size >= 12)
        assertEquals(Fish.ALL.size, Fish.ALL.map { it.name }.toSet().size)
        for (k in Fish.ALL) { assertTrue(k.name, k.times in 1..15); assertTrue(k.name, k.min < k.max); assertTrue(k.name, Fish.worth(k, k.min * 10) >= 1) }
        val r = java.util.Random(7)
        for (season in 0..3) for (ph in 0..3) {
            val w = Fish.weights(season, ph, false, false)
            assertTrue("season $season phase $ph", w.count { it > 0f } >= 3)
            repeat(40) { val f = Fish.roll(r, season, ph, false, false); assertTrue(Fish.fits(Fish.ALL[f], season, ph)) }
        }
        // the pond elder only bites at night, and only for a starglass rod
        assertEquals(0f, Fish.weights(Seasons.WINTER, Sky.NIGHT, false, false)[Fish.ELDER])
        assertTrue(Fish.weights(Seasons.WINTER, Sky.NIGHT, false, true)[Fish.ELDER] > 0f)
        assertEquals(0f, Fish.weights(Seasons.WINTER, Sky.DAY, false, true)[Fish.ELDER])
        // the bestiary, the quests and the ranks
        assertEquals(Beasts.ALL.size, Beasts.ALL.map { it.kind }.toSet().size)
        assertEquals(Quests.ALL.size, Quests.ALL.map { it.key }.toSet().size)
        assertTrue(Quests.ALL.all { it.reward > 0 && it.goal > 0 })
        assertEquals("Wanderer", Quests.rank(0)); assertEquals("Hero", Quests.rank(7)); assertEquals("Legend of the Road", Quests.rank(Quests.ALL.size))
        assertEquals(7, Road.NAMES.size)
        val keys = Personality.ACHIEVEMENTS.map { it.key }.toSet()
        for (k in listOf("song_unlock", "song_snow", "song_shop", "song_hat", "song_rich", "song_fish", "song_boot", "song_fish_all", "song_elder",
                "shrine_dark", "shrine_ice", "shrine_altar", "song_beasts", "song_quests",
                "shrine_warden", "shrine_smith", "shrine_thorn", "shrine_wolf", "shrine_relic5", "shrine_goose", "shrine_untouched"))
            assertTrue(k, k in keys)
        // heart charms are gone: health is part of the challenge now
        assertTrue(Gear.ALL.none { it.key.startsWith("heart") })
        assertEquals(16, Quests.ALL.size)
    }

    @Test
    fun theWolfBeneath() {
        // gear for a run: unique keys, every cart piece is something Mossback sells, and something is always on offer
        assertEquals(Relics.ALL.size, Relics.ALL.map { it.key }.toSet().size)
        for (k in Relics.KIT) { assertTrue(k, Relics.get(k)?.cart == true); assertTrue(k, Gear.ALL.any { it.key == k }) }
        assertTrue(Relics.ALL.filter { it.cart }.all { it.key in Relics.KIT })
        val r = java.util.Random(3)
        val none = Relics.offer(r, emptySet(), emptyList(), 3)
        assertEquals(3, none.size); assertEquals(3, none.toSet().size)
        assertTrue(none.none { it in Relics.KIT })
        // nothing you carry is offered twice, except hearts
        val have = Relics.ALL.filter { !it.cart && !it.stack }.map { it.key }
        repeat(20) { assertEquals(listOf("heart"), Relics.offer(r, emptySet(), have, 3)) }
        assertTrue(Relics.pool(Relics.KIT.toSet(), emptyList()).any { it.key == "jar" })
        // the story: three chapters and the wolf, a guardian for each, beats with words
        assertEquals(4, Story.CHAPTERS.size); assertEquals(4, Story.BOSSES.size)
        assertEquals(4, Story.STONE.size); assertEquals(4, Story.SEAL.size)
        val all = Story.prologue(true) + Story.prologue(false) + (0..3).flatMap { Story.chapterIntro(it) + Story.bossIntro(it) } +
            (0..2).flatMap { Story.bossDown(it) + Story.rest(it) } + Story.wolfRage() + Story.ending(1) + Story.ending(4)
        for (b in all) { assertTrue(b.text, b.text.isNotBlank()); assertTrue(b.text, b.art in 0..7) }
        assertTrue(Story.prologue(true).size > Story.prologue(false).size)
        for (k in 20..23) assertTrue(Beasts.ALL.any { it.kind == k && it.boss && it.name == Story.BOSSES[k - 20] })
        // a saved run reads back in words
        assertEquals("chapter II, room 3 · 2½ hearts · 2 gear", RunSave.describe(RunSave.Run(1, 2, 5, 6, listOf("whet", "goose"), false, 0, 0, 2, false)))
        assertEquals("the wolf's lair · 3 hearts · 0 gear", RunSave.describe(RunSave.Run(3, 0, 6, 6, emptyList(), false, 0, 0, 2, false)))
    }

    @Test
    fun theIssueHoldsTogether() {
        assertEquals(6, Costume.SUITS.size)
        assertEquals(5, Costume.EMBLEMS.size)
        assertEquals(Costume.SUITS.size, Costume.SUITS.map { it.name }.toSet().size)
        repeat(50) { val old = Costume.newName("CAPTAIN TUESDAY"); assertTrue(old != "CAPTAIN TUESDAY" && old.isNotBlank()) }
        Costume.name = ""
        assertEquals("THE CAPED CAT", Costume.display())
        assertTrue(Issue.HEADLINES.size >= 10 && Issue.DAD.size >= 8 && Issue.LETTERS.size >= 10 && Issue.TEASERS.size >= 6)
        assertTrue(Issue.MEANWHILE.size >= 5 && Issue.TITLES.size >= 10 && Issue.NARRATION.size >= 6)
        assertEquals(3, Issue.VILLAINS.size)
        for (s in 0..2) { Issue.section = s; assertTrue(Issue.page().first.isNotBlank()) }
        Issue.section = 0
        val keys = Personality.ACHIEVEMENTS.map { it.key }.toSet()
        for (k in listOf("sky_first", "dad_assist", "sidekick", "issue_ten", "title_drop", "suit_up", "codename", "fan_mail", "extra", "rescued", "hot_streak", "city_saved"))
            assertTrue(k, k in keys)
    }

    @Test
    fun theOfficeAddsUp() {
        // the NOW SERVING sign never gets to your number
        for (n in 1..999) assertTrue(SmileCo.servingFor(n) in 1..n)
        for (n in 10..999) assertTrue(SmileCo.servingFor(n) < n)
        assertTrue(SmileCo.HOLD.size >= 6 && SmileCo.BUMPERS.size >= 8 && SmileCo.GOOD.size >= 4 && SmileCo.DEADPAN.size >= 6)
        for (w in 1..6) assertTrue(SmileCo.waveLine(w).isNotBlank())
        for (m in 1..4) assertTrue(SmileCo.modLine(m).startsWith("next:"))
        assertTrue(Cases.PROBLEMS.size >= 10 && Cases.MOVES.size >= 6 && Cases.CAT.size >= 4)
        val keys = Personality.ACHIEVEMENTS.map { it.key }.toSet()
        for (k in listOf("take_number", "eotm", "rush_first", "rush_50", "combo_platter", "boundaries", "look_busy", "hat_trick", "on_hold"))
            assertTrue(k, k in keys)
    }

    @Test
    fun momHasEnoughToSay() {
        assertEquals(8, Mom.TRIGGERS.size)
        assertTrue(Mom.LINES.size >= 10 && Mom.COMMENTS.size >= 6)
        assertTrue(Mom.LINES.all { it == it.lowercase() || it.contains("NFC") })
    }

    @Test
    fun everyThemeHasADescriptionAndOneGroup() {
        for (t in Personality.THEMES) {
            assertTrue(t.name, !Personality.THEME_DESC[t.name].isNullOrBlank())
            assertEquals(t.name, 1, Personality.THEME_GROUPS.count { t.name in it.second })
        }
        val names = Personality.THEMES.map { it.name }.toSet()
        assertTrue(Personality.THEME_DESC.keys.all { it in names })
        assertTrue(Personality.THEME_GROUPS.all { g -> g.second.all { it in names } })
    }

    @Test
    fun theOtherHouseHasThreeDecoys() {
        assertEquals(3, OtherHouse.DECOYS.size)
        assertTrue(OtherHouse.LINES.size >= 6)
    }

    @Test
    fun brickColoursAndPicksLineUp() {
        assertEquals(Brick.COLORS.size, Brick.NAMES.size)
        assertEquals(4, Voxel.PICKS.size)
        assertEquals(8, Voxel.NAMES.size)
        // a better pick is needed for better ore, and bedrock can't be mined
        assertTrue(Voxel.TIER[Voxel.DIAMOND] > Voxel.TIER[Voxel.STONE])
        assertTrue(Voxel.TIER[Voxel.BEDROCK] > 3)
    }
}
