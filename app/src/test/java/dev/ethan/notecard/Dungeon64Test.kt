package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Flooded Caverns in 3D can be played through: bars lift, blocks push, keys open doors, and the Warden can be beaten. */
class Dungeon64Test {
    private class Host : FieldHost {
        var down = false; var started = false; var said = ""; var hurts = 0
        override fun has(relic: String) = relic == "sword"
        override fun hurt(n: Int) { hurts++ }
        override fun heal(n: Int) {}
        override fun glimmers(n: Int) {}
        override fun moreHeart() {}
        override fun say(text: String) { said = text }
        override fun talk() {}
        override fun enter(k: Int) {}
        override fun sound(id: Int, vol: Float) {}
        override fun rumble(ms: Int, amp: Float) {}
        override fun bossStart() { started = true }
        override fun bossDown() { down = true }
    }

    private fun Dungeon64.stand(x: Float, z: Float, dx: Float, dz: Float, h: Host) {
        px = x; pz = z; fx = dx; fz = dz; moveX = 0f; moveY = 0f
        // put the camera right behind, so "up" on the stick is straight ahead
        recenter = true
        repeat(90) { update(1f / 60f, h) }
    }

    @Test fun clearingTheEntryLiftsTheBars() {
        val h = Host(); val d = Dungeon64(0, 1L)
        repeat(30) { d.update(1f / 60f, h) }
        assertFalse(d.opened('D'))
        for (f in d.foes) if (f.b.y > 40f) f.dead = true
        repeat(5) { d.update(1f / 60f, h) }
        assertTrue(d.opened('D'))
    }

    @Test fun aBlockMovesWhenPushed() {
        val h = Host(); val d = Dungeon64(0, 2L)
        val (r, c) = d.blockAt()!!
        // stand just west of it with the camera behind, and push the stick up (away from the camera)
        d.stand(c * Dungeon64.T - 0.4f, r * Dungeon64.T + 1f, 1f, 0f, h)
        repeat(90) { d.moveY = -1f; d.update(1f / 60f, h) }
        assertEquals(r to c + 1, d.blockAt())
    }

    @Test fun youCanJumpOutToTheIslandAndClimbItsLedge() {
        val h = Host(); val d = Dungeon64(0, 5L)
        // south of the pool, facing the stepping stone across one tile of water
        d.stand(14 * Dungeon64.T + 1f, 18 * Dungeon64.T + 1f, 0f, -1f, h)
        var maxY = 0f; var hurt = 0
        repeat(80) { d.moveY = -1f; d.update(1f / 60f, h); maxY = maxOf(maxY, d.py) }
        // over the water onto the stone (row 16) or already up on the ledge (row 15)
        assertTrue("got to z=${d.pz}", d.pz < 17 * Dungeon64.T)
        repeat(60) { d.moveY = -1f; d.update(1f / 60f, h); if (d.pz < 16 * Dungeon64.T && d.py >= Dungeon64.LEDGE - 0.01f) hurt = 1 }
        assertEquals("climbed onto the ledge", 1, hurt)
    }

    @Test fun fallingInTheWaterPutsYouBack() {
        val h = Host(); val d = Dungeon64(0, 6L)
        // the wide part of the pool: run off the edge into it
        d.stand(11 * Dungeon64.T + 1f, 14 * Dungeon64.T + 1f, 1f, 0f, h)
        val sx = d.px
        repeat(120) { d.moveX = 1f; d.moveY = 0f; d.update(1f / 60f, h) }
        assertTrue(h.hurts > 0)
        assertTrue(d.terrain(d.px, d.pz) > -0.1f)
        assertTrue(kotlin.math.abs(d.px - sx) < 4f)
    }

    @Test fun theKeyOpensTheLockedDoor() {
        val h = Host(); val d = Dungeon64(0, 3L)
        // the small key's chest is in the east alcove (row 21, column 27)
        d.stand(27 * Dungeon64.T + 1f, 21 * Dungeon64.T + 2.2f, 0f, -1f, h)
        d.jumpPressed = true; d.update(1f / 60f, h)
        assertEquals(1, d.keys)
        // the locked door to the west wing is at row 15, column 7
        d.stand(8 * Dungeon64.T + 1.2f, 15 * Dungeon64.T + 1f, -1f, 0f, h)
        d.jumpPressed = true; d.update(1f / 60f, h)
        assertEquals(0, d.keys)
        assertTrue(d.opened('L'))
    }

    @Test fun theWardenCanBeBeaten() {
        val h = Host(); val d = Dungeon64(0, 4L)
        d.stand(d.boss.x, d.boss.y + 3f, 0f, -1f, h)
        assertTrue(h.started)
        var i = 0
        while (!d.bossDead && i < 60 * 120) {
            // stay close and keep swinging, facing it
            val dx = d.boss.x - d.px; val dz = d.boss.y - d.pz; val m = kotlin.math.hypot(dx, dz).coerceAtLeast(0.01f)
            if (d.boss.state != 4) { d.px = d.boss.x - dx / m * 1.8f; d.pz = d.boss.y - dz / m * 1.8f; d.fx = dx / m; d.fz = dz / m }
            d.swordHeld = (i / 8) % 2 == 0
            d.update(1f / 60f, h); i++
            assertFalse(d.px.isNaN())
        }
        assertTrue(d.bossDead); assertTrue(h.down)
    }

    // ---- the Burning Forge

    @Test fun theMoatIsTooWideToJumpUntilTheBlockGoesIn() {
        val h = Host(); val d = Dungeon64(1, 7L)
        val T = Dungeon64.T
        // the pit's creatures are beaten already, so nothing knocks us about
        for (f in d.foes) f.dead = true
        // run straight at the moat from the south side of the quench pit
        d.stand(25 * T + 1f, 15 * T + 1.5f, 0f, -1f, h)
        var i = 0
        while (h.hurts == 0 && i < 120) { d.moveY = -1f; d.update(1f / 60f, h); i++ }
        assertTrue("burnt and put back", h.hurts > 0)
        assertTrue(d.pz > 15 * T)
        // push the block north: it slides into the lava and cools to a step
        val (r, c) = d.blockAt()!!
        d.stand(c * T + 1f, (r + 1) * T + 0.6f, 0f, -1f, h)
        repeat(240) { d.moveY = -1f; d.moveX = 0f; d.update(1f / 60f, h) }
        assertEquals(null, d.blockAt())
        // now it's one tile of lava: run across and open the key's chest
        h.hurts = 0
        d.stand(c * T + 1f, 14 * T + 1f, 0f, -1f, h)
        repeat(60) { d.moveY = -1f; d.update(1f / 60f, h) }
        assertEquals(0, h.hurts)
        assertTrue("over the lava at z=${d.pz}", d.pz < 13 * T)
        d.stand(26 * T + 1f, 12 * T + 0.5f, 0f, -1f, h)
        d.jumpPressed = true; d.update(1f / 60f, h)
        assertEquals(1, d.keys)
    }

    @Test fun theCinderSmithCanBeBeaten() {
        val h = Host(); val d = Dungeon64(1, 8L)
        d.stand(d.boss.x, d.boss.y + 3f, 0f, -1f, h)
        assertTrue(h.started)
        var i = 0; var leapt = false
        while (!d.bossDead && i < 60 * 150) {
            if (d.boss.state == 4) leapt = true
            val dx = d.boss.x - d.px; val dz = d.boss.y - d.pz; val m = kotlin.math.hypot(dx, dz).coerceAtLeast(0.01f)
            if (d.boss.state != 4) { d.px = d.boss.x - dx / m * 1.8f; d.pz = d.boss.y - dz / m * 1.8f; d.fx = dx / m; d.fz = dz / m }
            else if (i % 120 == 0) { d.px = d.boss.x + 6f; d.pz = d.boss.y }
            d.swordHeld = (i / 8) % 2 == 0
            d.update(1f / 60f, h); i++
            assertFalse(d.px.isNaN())
        }
        assertTrue(d.bossDead); assertTrue(h.down)
    }
}
