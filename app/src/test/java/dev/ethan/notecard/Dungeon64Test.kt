package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Flooded Caverns in 3D can be played through: bars lift, blocks push, keys open doors, and the Warden can be beaten. */
class Dungeon64Test {
    private class Host : FieldHost {
        var down = false; var started = false; var said = ""
        override fun has(relic: String) = relic == "sword"
        override fun hurt(n: Int) {}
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
}
