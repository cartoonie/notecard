package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The valley: you can run, jump, roll and swing through a whole day and night without anything going wrong, and the doors open in order. */
class Field64Test {
    private class Host : FieldHost {
        val relics = mutableSetOf("shield", "boomerang")
        var hurt = 0; var entered = -1; var said = ""
        override fun has(relic: String) = relic in relics
        override fun hurt(n: Int) { hurt += n }
        override fun heal(n: Int) {}
        override fun glimmers(n: Int) {}
        override fun moreHeart() {}
        override fun say(text: String) { said = text }
        override fun talk() {}
        override fun enter(k: Int) { entered = k }
        override fun sound(id: Int, vol: Float) {}
        override fun rumble(ms: Int, amp: Float) {}
    }

    @Test fun aWholeDayOfRunningAround() {
        val f = Field64(5L); val h = Host(); val r = Raster3D(); r.size(320, 150); val s = ShrineState()
        f.atCamp()
        val start = f.px to f.pz
        for (i in 0 until 60 * 60) {
            val k = i / 240
            f.moveX = kotlin.math.sin(k * 1.3f); f.moveY = kotlin.math.cos(k * 0.7f)
            f.jumpPressed = i % 97 == 0; f.swordHeld = (i / 20) % 5 == 0; f.shieldHeld = (i / 50) % 7 == 0; f.itemPressed = i % 300 == 0
            f.lookX = if (i % 120 < 30) 0.02f else 0f
            f.day = (i / 3600f) % 1f
            f.update(1f / 60f, h)
            assertFalse(f.px.isNaN() || f.py.isNaN() || f.pz.isNaN())
            assertTrue(f.px in 4f..92f && f.pz in 4f..92f)
            assertTrue(f.py >= f.terrain(f.px, f.pz) - 0.05f)
            if (i % 400 == 0) { f.draw(r, s, h); assertTrue(r.tris > 200) }
        }
        assertTrue(kotlin.math.hypot(f.px - start.first, f.pz - start.second) > 0.5f || h.entered >= 0)
    }

    @Test fun doorsOpenInOrder() {
        val f = Field64(1L); val h = Host()
        f.chapter = 1
        // the next one lets you in; a mended one and a sealed one only talk
        val d = Field64.DOORS[1]
        f.placeAt(d[0] + d[2] * 1.2f, d[1] + d[3] * 1.2f, -d[2], -d[3])
        f.jumpPressed = true; f.update(1f / 60f, h)
        assertEquals(1, h.entered)
        h.entered = -1
        val d0 = Field64.DOORS[0]
        f.placeAt(d0[0] + d0[2] * 1.2f, d0[1] + d0[3] * 1.2f, -d0[2], -d0[3])
        f.jumpPressed = true; f.update(1f / 60f, h)
        assertEquals(-1, h.entered); assertTrue(h.said.contains("quiet"))
        val d3 = Field64.DOORS[3]
        f.placeAt(d3[0] + d3[2] * 1.2f, d3[1] + d3[3] * 1.2f, -d3[2], -d3[3])
        f.jumpPressed = true; f.update(1f / 60f, h)
        assertEquals(-1, h.entered); assertTrue(h.said.contains("seals"))
    }
}
