package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Shrine's 3D view draws every kind of room and every creature without falling over, and the room fits the picture. */
class ShrineWorldTest {
    private fun room(s: ShrineState, kind: Int, ch: Int) {
        s.kind = kind; s.chapter = ch; s.seed = 99L; s.t = 1.7f; s.entry = 2; s.exit = 0; s.exitState = 1
        for (c in 0 until ShrineWorld.COLS) for (r in 0 until ShrineWorld.ROWS) {
            val i = r * ShrineWorld.COLS + c
            s.solid[i] = c == 0 || r == 0 || c == ShrineWorld.COLS - 1 || r == ShrineWorld.ROWS - 1; s.tile[i] = 0
        }
        s.tile[3 * ShrineWorld.COLS + 3] = 1; s.tile[3 * ShrineWorld.COLS + 7] = 2; s.tile[5 * ShrineWorld.COLS + 5] = 3
        s.foes.clear()
    }

    private fun draw(s: ShrineState): Raster3D {
        val r = Raster3D(); r.size(300, 330)
        ShrineWorld.draw(r, s, 38f)
        return r
    }

    @Test fun everyRoomAndCreatureDraws() {
        val s = ShrineState()
        for (kind in listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)) for (ch in 0..3) {
            room(s, kind, ch)
            s.altarSong = if (kind == 6) 0 else -1
            for ((i, k) in listOf(0, 1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 20, 21, 22, 23, 25).withIndex())
                s.foe().apply { this.kind = k; x = 1.5f + (i % 8); y = 2.5f + (i / 8) * 3; state = i % 4; t = i.toFloat(); big = k in 10..23; hp = 3; maxHp = 5 }
            s.drops.add(floatArrayOf(0f, 2.5f, 6.5f, 1f)); s.drops.add(floatArrayOf(1f, 3.5f, 6.5f, 1f))
            s.orbs.add(floatArrayOf(4f, 4f, 0xFFB06AFF.toInt().toFloat()))
            s.bits.add(floatArrayOf(5f, 5f, -2f, 0.2f, 0xFFA5683A.toInt().toFloat()))
            s.marks.add(floatArrayOf(6f, 6f, 0.8f, 1f, 0.5f, 0xFF7FD0FF.toInt().toFloat()))
            s.marks.add(floatArrayOf(6f, 3f, 0.8f, 1f, 1.1f, 0xFF7FD0FF.toInt().toFloat()))
            s.swing = 0.1f; s.goose = true; s.lantern = kind == 4; s.hat = kind % 7
            val r = draw(s)
            assertTrue("kind $kind chapter $ch drew nothing", r.tris > 1000)
            s.drops.clear(); s.orbs.clear(); s.bits.clear(); s.marks.clear()
        }
    }

    @Test fun theRoomFitsUnderTheHud() {
        val s = ShrineState(); room(s, 0, 0)
        val r = draw(s)
        val p = FloatArray(4)
        // the floor's far corners are below the HUD, the near ones inside the picture
        for ((x, z) in listOf(1f to 1f, 10f to 1f)) { assertTrue(r.project(x, 0f, z, p)); assertTrue(p[1] >= 37f); assertTrue(p[0] in 0f..300f) }
        for ((x, z) in listOf(1.2f to 8.5f, 9.8f to 8.5f)) { assertTrue(r.project(x, 0f, z, p)); assertTrue(p[1] <= 330f); assertTrue(p[0] in 0f..300f) }
        // and the floor in the middle of the room is actually drawn on
        val mid = FloatArray(4); assertTrue(r.project(5.5f, 0f, 4.5f, mid))
        assertFalse(r.px[mid[1].toInt() * r.w + mid[0].toInt()] == r.px[0])
    }

    @Test fun nearPlaneClipsWithoutGaps() {
        // a floor that runs under the camera still covers the bottom of the picture
        val r = Raster3D(); r.size(64, 64)
        r.begin(0xFF000000.toInt(), 0xFF000000.toInt())
        r.look(0f, 1f, 2f, 0f, 0f, -2f, 1.2f)
        r.fog(0xFF000000.toInt(), 1000f, 2000f)
        r.ambient(1f, 1f, 1f); r.emissive = true
        r.quad(-50f, 0f, -50f, 50f, 0f, -50f, 50f, 0f, 50f, -50f, 0f, 50f, 0xFF808080.toInt())
        r.finish()
        assertEquals(0xFF808080.toInt(), r.px[63 * 64 + 32])
    }
}
