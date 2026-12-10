package dev.ethan.notecard

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The Shrine in 3D. Each frame the game copies what's going on into a [ShrineState] (where the
 * wanderer is, what's in the room, every creature), and [ShrineWorld] turns that into low-poly
 * shapes for [Raster3D] to draw: stone floors with bevelled tiles, brick walls, barred and locked
 * doors, torches that really light the room, sunken water, glowing lava, and models for the
 * wanderer, the creatures, the guardians, the goose and Mossback.
 *
 * Nothing here changes how the game plays. The rules all live in the Shrine; this only draws it.
 * All original shapes, made of boxes, columns, cones and balls. Pure Kotlin, so it can be tested
 * off the phone.
 */

/** One creature, as the 3D view needs it. Same meanings as the Shrine's own. */
class Body3 {
    var kind = 0; var x = 0f; var y = 0f; var t = 0f; var state = 0; var st = 0f; var vx = 0f; var vy = 0f
    var flash = 0f; var big = false; var slow = 0f; var hp = 1; var maxHp = 1; var n = 0; var tx = 0f; var ty = 0f
}

/** Everything the 3D view draws in a frame. The Shrine fills it in; nothing here is saved. */
class ShrineState {
    val solid = BooleanArray(ShrineWorld.COLS * ShrineWorld.ROWS)
    val tile = IntArray(ShrineWorld.COLS * ShrineWorld.ROWS)
    var kind = 0; var chapter = 0; var entry = 2; var exit = 0; var exitState = 0; var seed = 1L
    var t = 0f; var roomT = 0f; var phase = 1
    /** The chapter's stone colour (the 2D view's tint). */
    var stone = 0xFF2F4A4E.toInt()
    // the wanderer
    var hx = 5.5f; var hy = 4.5f; var fx = 0f; var fy = 1f; var walking = false; var inv = 0f
    var swing = -1f; var swingTime = 0.22f; var spin = -1f; var reach = 0.8f; var charging = false
    var hat = 0; var scarf = 0xFFEFE2BF.toInt(); var shield = false; var shieldUp = false; var shieldFlash = 0f
    var lantern = false; var keen = false; var wide = false; var ember = false; var bombs = false; var down = false
    /** Out in the field: how high the wanderer is off the ground, how far through a roll (0 if not rolling), and whether the shield is held up. */
    var jumpY = 0f; var roll = 0f; var guarding = false
    // the room's things
    var pots: List<IntArray> = emptyList(); var bushes: List<IntArray> = emptyList()
    var vents: List<FloatArray> = emptyList(); var crystals: List<FloatArray> = emptyList(); var flames: List<FloatArray> = emptyList()
    /** Strikes you can see coming: x, y, radius, delay, time, colour. */
    val marks = ArrayList<FloatArray>()
    var plateX = -1; var plateY = -1; var bTx = -1; var bx = 0f; var by = 0f
    var chestX = -1; var chestY = -1; var chestState = 0; var chestKind = 0
    var altarSong = -1; val altarLit = FloatArray(6); var altarSolved = false; var tabletRow = 2
    /** Hearts and glimmers on the floor: kind, x, y, age. */
    val drops = ArrayList<FloatArray>()
    /** Shots: x, y, colour. */
    val orbs = ArrayList<FloatArray>()
    /** Bits flying off things: x, y, vy, age, colour. */
    val bits = ArrayList<FloatArray>()
    var boom: FloatArray? = null
    var goose = false; var gx = 0f; var gy = 0f; var gFlip = 1f; var gPeck = 0f
    val foes = ArrayList<Body3>()
    private val pool = ArrayList<Body3>()
    var wolfPhase = 1; var flash = 0f; var talking = false

    /** A creature to fill in, reused from frame to frame. */
    fun foe(): Body3 { val b = if (pool.size > foes.size) pool[foes.size] else Body3().also { pool.add(it) }; foes.add(b); return b }
}

object ShrineWorld {
    const val COLS = 11
    const val ROWS = 9
    /** How tall the back and side walls are, and the low wall nearest the camera. */
    const val WALL = 1.5f
    const val LOW = 0.42f
    /** How much bigger than life the wanderer and small creatures are drawn. */
    const val CHAR = 1.3f
    private val ALTAR = arrayOf(intArrayOf(3, 4), intArrayOf(4, 3), intArrayOf(6, 3), intArrayOf(7, 4), intArrayOf(6, 5), intArrayOf(4, 5))
    private val RUNE_COL = intArrayOf(c(0xFF8FD0FF), c(0xFF86D67C), c(0xFFFFD76A), c(0xFFFF9F7F), c(0xFFC9B6FF), c(0xFFFFFFFF))

    private fun c(v: Long) = v.toInt()
    private val INK = c(0xFF14120F)
    private val GOLD = c(0xFFE6B84A)
    private val GOLD_LT = c(0xFFFFE9A8)
    private val WHITE = c(0xFFFFFFFF)
    private val FUR = c(0xFFE08A3A)
    private val FUR_DK = c(0xFFB0612C)
    private val FUR_LT = c(0xFFF6D2A0)
    private val TUNIC = c(0xFFA8452F)
    private val LEATHER = c(0xFF6A4A2A)
    private val STEEL = c(0xFFC9D2DA)
    private val HEART = c(0xFFE8455A)
    private val PINK = c(0xFFE88AA0)

    private fun mix(a: Int, b: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 0xff) + ((((b shr s) and 0xff) - ((a shr s) and 0xff)) * k)).toInt() and 0xff
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    private fun dim(a: Int, k: Float): Int {
        fun ch(s: Int) = (((a shr s) and 0xff) * k).toInt().coerceIn(0, 255)
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    /** A steady random number in 0..1 for a tile, so the floor looks the same every frame. */
    private fun hsh(a: Int, b: Int, s: Long): Float {
        var x = a * 73856093 xor b * 19349663 xor s.toInt() xor (s ushr 29).toInt()
        x = x xor (x ushr 13); x *= 0x5bd1e995; x = x xor (x ushr 15)
        return (x and 0xFFFFFF) / 16777216f
    }
    private fun idx(c: Int, r: Int) = r * COLS + c

    private val pt = FloatArray(4)
    /** Where the stall is on the picture, for taps: x, y, and how big a tile is there. */
    val stallAt = FloatArray(3)

    // =============================================================== the camera

    /** Puts the camera where it sees the whole room inside the picture, below [hud] pixels at the top, leaning a little after the wanderer. */
    fun camera(r: Raster3D, s: ShrineState, hud: Float) {
        val pitch = 0.84f; val fov = 0.74f
        val cxr = 5.5f; val czr = 4.75f
        fun eye(d: Float, tx: Float, tz: Float, shift: Float) = r.look(tx, d * sin(pitch), tz + d * cos(pitch), tx, 0f, tz, fov, shift)
        // the points that must fit: the near corners and low wall, the far floor, the top of the far wall
        fun fits(d: Float): Boolean {
            eye(d, cxr, czr, 0f)
            var minX = 1e9f; var maxX = -1e9f; var top = 1e9f; var bottom = -1e9f; var wallTop = 1e9f
            for (p in FIT) {
                if (!r.project(p[0], p[1], p[2], pt)) return false
                minX = minOf(minX, pt[0]); maxX = maxOf(maxX, pt[0])
                if (p[3] == 1f) top = minOf(top, pt[1]) else if (p[3] == 2f) wallTop = minOf(wallTop, pt[1]) else bottom = maxOf(bottom, pt[1])
            }
            return maxX - minX <= r.w * 0.995f && bottom - top <= (r.h - hud) * 0.96f && bottom - wallTop <= r.h * 0.99f
        }
        var lo = 4f; var hi = 60f
        repeat(22) { val mid = (lo + hi) / 2; if (fits(mid)) hi = mid else lo = mid }
        val d = hi
        // centre the room in the space under the HUD
        eye(d, cxr, czr, 0f)
        var top = 1e9f; var bottom = -1e9f
        for (p in FIT) { if (!r.project(p[0], p[1], p[2], pt)) continue; if (p[3] == 1f) top = minOf(top, pt[1]) else if (p[3] == 0f) bottom = maxOf(bottom, pt[1]) }
        val shift = (hud + r.h) / 2f - (top + bottom) / 2f
        // lean after the wanderer, a little, and shake on a big hit
        val lean = if (s.phase == 0) 0f else 1f
        val tx = cxr + (s.hx - 5.5f) * 0.16f * lean; val tz = czr + (s.hy - 4.5f) * 0.07f * lean
        val shake = if (s.inv > 1.05f && s.inv <= 1.3f && !s.down) (s.inv - 1.05f) * 0.5f else 0f
        r.look(tx + sin(s.t * 61f) * shake, d * sin(pitch), tz + d * cos(pitch) + cos(s.t * 53f) * shake, tx, 0f, tz, fov, shift)
    }
    // the near corners of the floor (the side walls may run off the edges), the far floor, the top of the back wall
    private val FIT = arrayOf(
        floatArrayOf(1.1f, 0f, 8.6f, 0f), floatArrayOf(9.9f, 0f, 8.6f, 0f),
        floatArrayOf(1f, 0f, 1f, 1f), floatArrayOf(10f, 0f, 1f, 1f),
        floatArrayOf(1f, WALL, 0.5f, 2f), floatArrayOf(10f, WALL, 0.5f, 2f))

    // =============================================================== the frame

    /** Draws the whole room into [r]. [hud] is how many picture pixels the HUD covers at the top. */
    fun draw(r: Raster3D, s: ShrineState, hud: Float) {
        val ch = s.chapter.coerceIn(0, 3)
        val dark = s.kind == 4 || s.kind == 10
        val fogCol = when { s.kind == 10 -> c(0xFF07050C); dark -> c(0xFF030404); s.kind == 5 -> c(0xFF14222C); s.kind == 6 -> c(0xFF110E1C); s.kind == 9 -> c(0xFF1A120A); else -> FOGS[ch] }
        r.begin(fogCol, c(0xFF020303))
        camera(r, s, hud)
        val dist = hypot(r.eyeY, r.eyeZ - 4.75f)
        r.fog(fogCol, dist * 0.85f, dist * 1.9f, if (dark) 0.85f else 0.6f)
        // light: the room's own, then torches, then everything that glows
        val fl = s.flash * 0.6f
        when {
            s.kind == 10 -> { r.ambient(0.13f + fl, 0.1f + fl, 0.2f + fl); r.key(-0.3f, 1f, 0.5f, 0.12f, 0.08f, 0.24f) }
            dark -> { r.ambient(0.06f + fl, 0.06f + fl, 0.07f + fl); r.key(-0.3f, 1f, 0.5f, 0.04f, 0.04f, 0.05f) }
            s.kind == 5 -> { r.ambient(0.3f, 0.36f, 0.42f); r.key(-0.4f, 1f, 0.6f, 0.26f, 0.3f, 0.34f) }
            s.kind == 6 -> { r.ambient(0.3f, 0.28f, 0.42f); r.key(-0.4f, 1f, 0.6f, 0.3f, 0.28f, 0.42f) }
            s.kind == 9 -> { r.ambient(0.28f, 0.22f, 0.18f); r.key(-0.4f, 1f, 0.6f, 0.2f, 0.16f, 0.12f) }
            else -> { val a = AMB[ch]; r.ambient(a[0] + fl, a[1] + fl, a[2] + fl); r.key(-0.4f, 1f, 0.6f, a[0] * 0.8f, a[1] * 0.8f, a[2] * 0.8f) }
        }
        if (s.lantern || dark) {
            val base = if (s.kind == 10) (if (s.lantern) 3.6f else 2.6f) * (when (s.wolfPhase) { 1 -> 1f; 2 -> 0.85f; else -> 0.7f }) else if (s.lantern) 3.9f else if (dark) 2.1f else 2.6f
            val k = (0.97f + 0.03f * sin(s.t * 9f)) * (1f + fl * 2f)
            if (dark || s.lantern) r.light(s.hx - s.fx * 0.2f, 0.8f, s.hy + 0.1f, base * 1.5f * k, 1.6f, 1.35f, 0.95f)
        }
        val torches = !dark
        if (torches) for ((tc, tr) in TORCHES) {
            val f = 0.85f + 0.15f * sin(s.t * 13f + tc) * sin(s.t * 7f + tr)
            val l = if (ch == 0) floatArrayOf(0.45f, 0.75f, 1.05f) else floatArrayOf(1.05f, 0.62f, 0.3f)
            val z = if (tr == 0) 1.35f else 8.5f
            r.light(tc + 0.5f, if (tr == 0) 1.1f else LOW + 0.5f, z, 5.4f * f, l[0] * f * 1.25f, l[1] * f * 1.25f, l[2] * f * 1.25f)
        }
        if (s.kind == 9) r.light(5.5f, 0.6f, 4.7f, 5.5f * (0.92f + 0.08f * sin(s.t * 11f)), 1.3f, 0.8f, 0.4f)
        var lava = 0
        for (cc in 1..9) for (rr in 1..7) if (s.tile[idx(cc, rr)] == 2 && lava < 3 && (cc + rr) % 2 == 0) { r.light(cc + 0.5f, 0.3f, rr + 0.5f, 2.6f, 1.1f, 0.5f, 0.18f); lava++ }
        for (cr in s.crystals) if (cr[2] > 0f) r.light(cr[0] + 0.5f, 0.6f, cr[1] + 0.5f, 2.4f, 0.4f, 0.9f, 1.1f)
        for (f in s.foes) when (f.kind) {
            6 -> r.light(f.x, 0.6f, f.y, 1.8f, 0.9f, 0.45f, 0.15f)
            22 -> if (f.state == 1) r.light(f.x, 0.8f, f.y, 3f, 1f, 0.8f, 0.5f)
            21 -> r.light(f.x, 0.9f, f.y, 2.2f, 0.8f, 0.35f, 0.1f)
            23 -> r.light(f.x, 0.7f, f.y + 0.3f, 2.2f, 0.5f, 0.25f, 0.6f)
        }
        if (s.flames.isNotEmpty()) { val f0 = s.flames[0]; r.light(f0[0], 0.4f, f0[1], 2.5f, 0.9f, 0.5f, 0.15f) }
        for (v in s.vents) { val k = (s.t + v[2]) % 3.2f; if (k > 2f) r.light(v[0] + 0.5f, 0.5f, v[1] + 0.5f, 2.2f, 1f, 0.5f, 0.15f) }

        floor(r, s, ch)
        walls(r, s, ch, torches)
        things(r, s, ch)
        for (f in s.foes) foe(r, s, f)
        if (s.goose && !s.down) goose(r, s.gx, s.gy, s.t, s.gFlip, s.gPeck)
        hero(r, s)
        effects(r, s)
        r.finish()
    }

    private val FOGS = intArrayOf(c(0xFF0A1C22), c(0xFF1E100A), c(0xFF0E180C), c(0xFF07050C))
    private val AMB = arrayOf(floatArrayOf(0.44f, 0.52f, 0.56f), floatArrayOf(0.52f, 0.38f, 0.3f), floatArrayOf(0.44f, 0.5f, 0.38f), floatArrayOf(0.14f, 0.11f, 0.2f))
    private val TORCHES = arrayOf(2 to 0, 8 to 0, 2 to 8, 8 to 8)

    // =============================================================== the floor

    private fun tint(s: ShrineState, ch: Int) = when (s.kind) {
        4 -> mix(s.stone, INK, 0.3f)
        5 -> c(0xFF6A8090)
        6 -> c(0xFF4E4A68)
        9 -> c(0xFF6A5640)
        else -> s.stone
    }

    private fun floor(r: Raster3D, s: ShrineState, ch: Int) {
        val tint = tint(s, ch)
        val base = mix(tint, c(0xFFB8B4A4), 0.42f)
        val grout = dim(tint, 0.45f)
        val moss = when (ch) { 0 -> c(0xFF4A9A9A); 1 -> c(0xFF9A5A32); 2 -> c(0xFF6AAA5A); else -> c(0xFF5A4A7A) }
        // the doorways carry the floor out through the wall
        for (side in 0..3) {
            val st = doorState(s, side); if (st < 0) continue
            val (dc, dr) = DOORS[side]
            r.quad(dc.toFloat(), -0.01f, dr.toFloat(), dc + 1f, -0.01f, dr.toFloat(), dc + 1f, -0.01f, dr + 1f, dc.toFloat(), -0.01f, dr + 1f, dim(grout, 0.8f))
        }
        for (cc in 1..9) for (rr in 1..7) {
            val t = s.tile[idx(cc, rr)]
            val x = cc.toFloat(); val z = rr.toFloat()
            val hv = hsh(cc, rr, s.seed)
            if (t == 1 || t == 2) { pit(r, s, cc, rr, t, tint); continue }
            var top = mix(base, mix(tint, c(0xFF5A6A62), 0.5f), hv * 0.45f)
            if (s.kind == 5) top = mix(c(0xFF9AC0D4), c(0xFFC8E0EC), hv * 0.6f)
            if (t == 3) top = c(0xFF3A4628)
            val y = (hv - 0.5f) * 0.025f
            val g = 0.055f
            // bevelled tile: a flat top, four sloped edges down to the grout
            val x0 = x + g; val x1 = x + 1 - g; val z0 = z + g; val z1 = z + 1 - g; val xm = x + 0.5f; val zm = z + 0.5f
            val tl = dim(top, 1.04f); val tr2 = dim(top, 0.97f)
            r.quad4(x0, y, z0, xm, y, z0, xm, y, zm, x0, y, zm, tl, top, top, top)
            r.quad4(xm, y, z0, x1, y, z0, x1, y, zm, xm, y, zm, top, tr2, top, top)
            r.quad4(x0, y, zm, xm, y, zm, xm, y, z1, x0, y, z1, top, top, top, tr2)
            r.quad4(xm, y, zm, x1, y, zm, x1, y, z1, xm, y, z1, top, top, dim(top, 0.94f), top)
            val e = dim(top, 0.78f); val gy = -0.035f
            r.quad(x, gy, z, x + 1, gy, z, x1, y, z0, x0, y, z0, e)
            r.quad(x0, y, z1, x1, y, z1, x + 1, gy, z + 1, x, gy, z + 1, dim(top, 0.9f))
            r.quad(x, gy, z, x0, y, z0, x0, y, z1, x, gy, z + 1, e)
            r.quad(x1, y, z0, x + 1, gy, z, x + 1, gy, z + 1, x1, y, z1, dim(top, 0.85f))
            if (t == 3) {
                // thorns underfoot
                for (k in 0 until 5) {
                    val sx = x + 0.2f + ((k * 37 + cc) % 5) * 0.15f; val sz = z + 0.2f + ((k * 53 + rr) % 5) * 0.15f
                    r.push(); r.translate(sx, y, sz); r.cone(4, 0.07f, 0f, 0.2f + 0.05f * ((k + cc) % 3), c(0xFFC8C890)); r.pop()
                }
            } else if (hv < 0.16f && s.kind != 4 && s.kind != 5) {
                r.disc(x + 0.25f + hv * 3f, y + 0.006f, z + 0.3f + hv * 2f, 0.2f, 0.15f, mix(top, moss, 0.45f), 7, mix(top, moss, 0.2f))
            }
            if (s.kind == 5 && hv > 0.6f) {
                // a streak of shine on the ice
                val pm = r.mode; r.mode = 2
                r.quad(x + 0.2f, y + 0.008f, z + 0.7f, x + 0.3f, y + 0.008f, z + 0.78f, x + 0.75f, y + 0.008f, z + 0.42f, x + 0.65f, y + 0.008f, z + 0.34f, c(0xFF2A3A44))
                r.mode = pm
            }
        }
        if (s.kind == 9) {
            // a rug by Mossback's stall
            r.box(2.2f, 0f, 4.1f, 4.8f, 0.03f, 4.9f, c(0xFF8A2E2A), c(0xFF9A3430))
            r.box(2.32f, 0.031f, 4.2f, 4.68f, 0.034f, 4.8f, c(0xFF8A2E2A), c(0xFFB8862A))
            r.box(2.42f, 0.035f, 4.28f, 4.58f, 0.037f, 4.72f, c(0xFF8A2E2A), c(0xFF9A3430))
        }
    }

    /** A sunken tile: water you can see the bottom through, or lava. Stone sides where it meets the floor. */
    private fun pit(r: Raster3D, s: ShrineState, cc: Int, rr: Int, t: Int, tint: Int) {
        val x = cc.toFloat(); val z = rr.toFloat()
        val depth = -0.5f
        val side = dim(mix(tint, c(0xFF8A8A7A), 0.3f), 0.8f)
        r.quad(x, depth, z, x + 1, depth, z, x + 1, depth, z + 1, x, depth, z + 1, if (t == 1) c(0xFF0E2A3A) else c(0xFF3A0E06))
        for ((dc, dr) in NEIGH) {
            val nc = cc + dc; val nr = rr + dr
            if (nc !in 0 until COLS || nr !in 0 until ROWS) continue
            if (s.tile[idx(nc, nr)] == t || s.solid[idx(nc, nr)]) continue
            when {
                dc == 1 -> r.quad(x + 1, 0f, z, x + 1, 0f, z + 1, x + 1, depth, z + 1, x + 1, depth, z, side)
                dc == -1 -> r.quad(x, 0f, z, x, 0f, z + 1, x, depth, z + 1, x, depth, z, side)
                dr == 1 -> r.quad(x, 0f, z + 1, x + 1, 0f, z + 1, x + 1, depth, z + 1, x, depth, z + 1, dim(side, 0.85f))
                else -> r.quad(x, 0f, z, x + 1, 0f, z, x + 1, depth, z, x, depth, z, side)
            }
        }
        // the surface: three by three, rippling
        val n = 3
        val surf = if (t == 1) -0.16f else -0.12f
        val pm = r.emissive; r.emissive = t == 2
        for (i in 0 until n) for (j in 0 until n) {
            val ax = x + i / n.toFloat(); val bx = x + (i + 1) / n.toFloat(); val az = z + j / n.toFloat(); val bz = z + (j + 1) / n.toFloat()
            fun hgt(px: Float, pz: Float) = if (t == 1) 0.022f * sin(px * 4.1f + s.t * 2.2f) + 0.018f * sin(pz * 5.3f - s.t * 1.7f) else 0.012f * sin(px * 3f + pz * 2f + s.t)
            fun colAt(px: Float, pz: Float): Int {
                val k = hgt(px, pz)
                return if (t == 1) mix(c(0xFF1C5470), c(0xFF6FC4E0), (k + 0.04f) / 0.08f * 0.7f)
                else { val n2 = 0.5f + 0.5f * sin(px * 5.1f + s.t * 1.3f) * sin(pz * 4.3f - s.t * 0.9f); mix(c(0xFFB8360E), c(0xFFFFC050), n2) }
            }
            r.quad4(ax, surf + hgt(ax, az), az, bx, surf + hgt(bx, az), az, bx, surf + hgt(bx, bz), bz, ax, surf + hgt(ax, bz), bz, colAt(ax, az), colAt(bx, az), colAt(bx, bz), colAt(ax, bz))
        }
        r.emissive = pm
        if (t == 1) {
            // glints
            for (k in 0..1) { val p = (s.t * 0.5f + k * 0.5f + hsh(cc, rr, 7) ) % 1f; val a = (1f - abs(p - 0.5f) * 2f)
                r.sparkAt(x + 0.2f + hsh(cc + k, rr, 3) * 0.6f, surf + 0.03f, z + 0.2f + hsh(cc, rr + k, 5) * 0.6f, 0.08f, dim(c(0xFF6A8A9A), a)) }
        } else {
            // bubbles that swell and pop
            val k = (s.t * 0.8f + cc * 0.31f + rr * 0.47f) % 1f
            r.emissive = true
            r.ball(x + 0.3f + 0.4f * ((cc * 7 + rr * 3) % 5) / 5f, surf + 0.02f, z + 0.35f + 0.3f * ((cc * 3 + rr * 5) % 4) / 4f, 0.07f * (1f - k) + 0.02f, 0.05f * (1f - k) + 0.01f, 0.07f * (1f - k) + 0.02f, c(0xFFFFE07A), 5, 2, 0f, 0.5f)
            r.emissive = false
            r.glowAt(x + 0.5f, surf + 0.1f, z + 0.5f, 0.9f, c(0xFF3A1A06))
        }
    }
    private val NEIGH = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    // =============================================================== walls, doors, torches

    private val DOORS = arrayOf(5 to 0, 10 to 4, 5 to 8, 0 to 4)
    private fun doorState(s: ShrineState, side: Int) = if (side == s.exit && s.kind != 10) s.exitState else if (side == s.entry) 3 else -1
    private fun doorSide(cc: Int, rr: Int): Int { for (i in 0..3) if (DOORS[i].first == cc && DOORS[i].second == rr) return i; return -1 }

    private fun walls(r: Raster3D, s: ShrineState, ch: Int, lit: Boolean) {
        val tint = tint(s, ch)
        val brick = mix(tint, c(0xFF9A968A), 0.3f)
        val mortar = dim(tint, 0.35f)
        val cap = mix(dim(tint, 0.7f), c(0xFF6A6A60), 0.2f)
        for (cc in 0 until COLS) for (rr in 0 until ROWS) {
            if (!(cc == 0 || rr == 0 || cc == COLS - 1 || rr == ROWS - 1)) continue
            val side = doorSide(cc, rr)
            if (side >= 0 && doorState(s, side) >= 0) { door(r, s, side, doorState(s, side), tint, brick, cap); continue }
            val hgt = if (rr == ROWS - 1) LOW else WALL
            val x = cc.toFloat(); val z = rr.toFloat()
            // the cap on top
            r.quad(x, hgt, z, x + 1, hgt, z, x + 1, hgt, z + 1, x, hgt, z + 1, cap)
            if (rr == ROWS - 1) {
                // the low near wall: its face to the camera, and a lip
                r.quad(x, 0f, z + 1, x + 1, 0f, z + 1, x + 1, hgt, z + 1, x, hgt, z + 1, dim(brick, 0.7f))
                if (cc in 1..9) bricks(r, s, x, z + 1f, 1, hgt, brick, mortar, cc, rr, 2)
                continue
            }
            // faces into the room get bricks
            if (rr == 0 && cc in 1..9) bricks(r, s, x, z + 1f, 0, hgt, brick, mortar, cc, rr, 3)
            if (cc == 0 && rr in 1..7) bricks(r, s, x + 1f, z, 2, hgt, brick, mortar, cc, rr, 3)
            if (cc == COLS - 1 && rr in 1..7) bricks(r, s, x, z, 3, hgt, brick, mortar, cc, rr, 3)
            if (ch == 2 && hsh(cc, rr, s.seed + 9) < 0.45f && rr == 0) {
                // ivy hanging from the top
                val vx = x + 0.2f + hsh(cc, rr, 4) * 0.6f
                for (k in 0 until 4) r.cube(vx + sin(k * 1.7f) * 0.05f, hgt - 0.12f - k * 0.18f, z + 1.03f, 0.07f, 0.08f, 0.02f, if (k % 2 == 0) c(0xFF4E8A42) else c(0xFF3E7A3A))
            }
        }
        // torches: sconces on the back wall, braziers on the near one
        for ((tc, tr) in TORCHES) {
            val x = tc + 0.5f
            val flameCol = if (ch == 0) c(0xFF5FB8FF) else c(0xFFFF8A3A)
            val core = if (ch == 0) c(0xFFD8F4FF) else c(0xFFFFE07A)
            if (tr == 0) {
                r.cube(x, 0.92f, 1.06f, 0.05f, 0.05f, 0.07f, c(0xFF3A3A3A))
                r.push(); r.translate(x, 0.95f, 1.14f); r.prism(6, 0.05f, 0f, 0.1f, 0.1f, c(0xFF4A4038), c(0xFF201810)); r.pop()
                if (lit) flame(r, s, x, 1.05f, 1.14f, 0.55f, flameCol, core, tc * 1.3f)
            } else {
                r.push(); r.translate(x, LOW, 8.5f); r.prism(5, 0.08f, 0f, 0.05f, 0.18f, c(0xFF3A3530)); r.translate(0f, 0.18f, 0f); r.prism(6, 0.09f, 0f, 0.16f, 0.1f, c(0xFF4A4038), c(0xFF201810)); r.pop()
                if (lit) flame(r, s, x, LOW + 0.28f, 8.5f, 0.7f, flameCol, core, tc * 1.7f)
            }
        }
    }

    /** One wall tile's face of bricks. [dir] 0 faces south (the back wall), 1 the near wall's outside, 2 faces east, 3 faces west. */
    private fun bricks(r: Raster3D, s: ShrineState, x: Float, z: Float, dir: Int, hgt: Float, brick: Int, mortar: Int, cc: Int, rr: Int, courses: Int) {
        // the mortar behind
        when (dir) {
            0, 1 -> r.quad(x, 0f, z, x + 1, 0f, z, x + 1, hgt, z, x, hgt, z, mortar)
            else -> r.quad(x, 0f, z, x, 0f, z + 1, x, hgt, z + 1, x, hgt, z, mortar)
        }
        val ch = hgt / courses
        for (k in 0 until courses) {
            val y0 = k * ch + 0.025f; val y1 = (k + 1) * ch - 0.025f
            val cuts = if ((k + cc + rr) % 2 == 0) floatArrayOf(0f, 0.5f, 1f) else floatArrayOf(0f, 0.25f, 0.75f, 1f)
            for (i in 0 until cuts.size - 1) {
                val a = cuts[i] + 0.025f; val b = cuts[i + 1] - 0.025f
                val hv = hsh(cc * 7 + i, rr * 5 + k, s.seed + 3)
                val col = mix(brick, if (hv > 0.5f) c(0xFF7A7668) else c(0xFF4A5048), abs(hv - 0.5f) * 0.6f)
                val out = 0.03f + hv * 0.03f
                when (dir) {
                    0 -> r.box(x + a, y0, z, x + b, y1, z + out, col)
                    1 -> r.box(x + a, y0, z, x + b, y1, z + out, dim(col, 0.75f))
                    2 -> r.box(x, y0, z + a, x + out, y1, z + b, col)
                    else -> r.box(x - out, y0, z + a, x, y1, z + b, col)
                }
            }
        }
    }

    /** A doorway. 0 and 3 barred, 1 locked, 2 open. Built facing south (into the room) and turned to its wall. */
    private fun door(r: Raster3D, s: ShrineState, side: Int, state: Int, tint: Int, brick: Int, cap: Int) {
        val (dc, dr) = DOORS[side]
        val low = side == 2
        val hgt = if (low) LOW else WALL
        r.push(); r.translate(dc + 0.5f, 0f, dr + 0.5f)
        r.rotY(when (side) { 0 -> 0f; 1 -> -PI.toFloat() / 2; 2 -> PI.toFloat(); else -> PI.toFloat() / 2 })
        val stone = mix(brick, c(0xFFB8B0A0), 0.2f)
        // the near wall's gate is kept low, so it never hides the room
        val open = if (low) 0.5f else 1.0f
        // the frame: two posts and a lintel, a little proud of the wall
        val postH = if (low) 0.62f else hgt
        r.box(-0.5f, 0f, -0.5f, -0.33f, postH, 0.56f, stone, cap)
        r.box(0.33f, 0f, -0.5f, 0.5f, postH, 0.56f, stone, cap)
        if (!low) {
            r.box(-0.5f, open, -0.5f, 0.5f, maxOf(postH, open + 0.18f), 0.58f, mix(stone, c(0xFF8A7A5A), 0.2f), cap)
            r.cube(0f, open + 0.09f, 0.6f, 0.07f, 0.07f, 0.03f, GOLD)
        } else for (sx in floatArrayOf(-0.415f, 0.415f)) r.cube(sx, postH + 0.04f, 0.03f, 0.06f, 0.04f, 0.06f, GOLD)
        // the dark beyond
        r.quad(-0.33f, 0f, -0.5f, 0.33f, 0f, -0.5f, 0.33f, open, -0.5f, -0.33f, open, -0.5f, c(0xFF020303))
        r.quad(-0.33f, 0f, -0.5f, -0.33f, 0f, 0.5f, -0.33f, open, 0.5f, -0.33f, open, -0.5f, dim(stone, 0.5f))
        r.quad(0.33f, 0f, -0.5f, 0.33f, 0f, 0.5f, 0.33f, open, 0.5f, 0.33f, open, -0.5f, dim(stone, 0.5f))
        when (state) {
            0, 3 -> for (k in 0..3) { val bx = -0.24f + k * 0.16f; r.push(); r.translate(bx, 0f, 0.38f); r.prism(5, 0.025f, 0f, 0.025f, open, STEEL); r.pop() }
            1 -> {
                r.box(-0.31f, 0f, 0.3f, 0.31f, open - 0.02f, 0.4f, c(0xFF6A4A2A), c(0xFF7A5A34))
                for (k in 0..2) r.cube(0f, open * (0.18f + k * 0.32f), 0.405f, 0.3f, 0.025f, 0.008f, c(0xFF3A2A1A))
                r.emissive = true; r.cube(0f, open * 0.5f, 0.42f, 0.08f, 0.1f, 0.02f, GOLD); r.cube(0f, open * 0.48f, 0.445f, 0.02f, 0.045f, 0.005f, INK); r.emissive = false
            }
            else -> {
                val pulse = 0.6f + 0.25f * sin(s.t * 4f)
                r.pop()
                val gx = dc + 0.5f + (if (side == 1) -0.2f else if (side == 3) 0.2f else 0f); val gz = dr + 0.5f + (if (side == 0) 0.2f else if (side == 2) -0.2f else 0f)
                r.glowAt(gx, 0.5f, gz, 0.75f, dim(c(0xFFFFD890), pulse))
                return
            }
        }
        r.pop()
    }

    /** A flame: three nested cones flickering, a glow round it. */
    internal fun flame(r: Raster3D, s: ShrineState, x: Float, y: Float, z: Float, size: Float, col: Int, core: Int, ph: Float) {
        r.emissive = true
        val f = 1f + 0.18f * sin(s.t * 17f + ph) * sin(s.t * 9f + ph * 2f)
        r.push(); r.translate(x, y, z); r.rotY(s.t * 2f + ph)
        r.cone(5, 0.11f * size, 0f, 0.42f * size * f, col)
        r.cone(4, 0.07f * size, 0.01f, 0.3f * size * f, core)
        r.pop()
        r.emissive = false
        r.glowAt(x, y + 0.12f * size, z, 0.75f * size, dim(col, 0.45f))
    }

    // =============================================================== things in the room

    internal fun shadow(r: Raster3D, x: Float, z: Float, a: Float, b: Float, k: Float = 0.55f) {
        val pm = r.mode; r.mode = 1
        val v = (255 * k).toInt().coerceIn(0, 255)
        r.disc(x, 0.012f, z, a, b, (0xFF shl 24) or (v shl 16) or (v shl 8) or v, 10, WHITE)
        r.mode = pm
    }

    private fun things(r: Raster3D, s: ShrineState, ch: Int) {
        // the rune altar
        if (s.kind == 6 && s.altarSong >= 0) {
            for ((k, a) in ALTAR.withIndex()) {
                val x = a[0] + 0.5f; val z = a[1] + 0.5f
                val lit = (s.altarLit[k] + if (s.altarSolved) 0.6f + 0.3f * sin(s.t * 3f + k) else 0f).coerceIn(0f, 1f)
                r.box(x - 0.42f, 0f, z - 0.42f, x + 0.42f, 0.1f, z + 0.42f, c(0xFF4A4A5E), c(0xFF5E5E74))
                if (lit > 0.05f) { r.emissive = true; r.box(x - 0.3f, 0.1f, z - 0.3f, x + 0.3f, 0.115f, z + 0.3f, mix(c(0xFF5E5E74), RUNE_COL[k], lit)); r.emissive = false; r.glowAt(x, 0.25f, z, 0.8f, dim(RUNE_COL[k], 0.35f * lit)) }
            }
            // the tablet, standing over three tiles
            val z0 = s.tabletRow + 0.25f; val z1 = s.tabletRow + 0.6f
            r.box(4.05f, 0f, z0 - 0.05f, 6.95f, 0.14f, z1 + 0.1f, c(0xFF6A6458))
            r.box(4.15f, 0.14f, z0, 6.85f, 1.3f, z1, c(0xFFA8A090), c(0xFFC4BCA8))
            r.cube(5.5f, 1.36f, (z0 + z1) / 2, 1.42f, 0.06f, 0.22f, c(0xFF948C7A))
            r.box(4.22f, 0.22f, z1, 6.78f, 1.22f, z1 + 0.012f, if (s.altarSolved) c(0xFFD8C890) else c(0xFFB8B0A0))
            if (s.altarSolved) r.glowAt(5.5f, 0.8f, z1 + 0.1f, 1.2f, c(0xFF3A3018))
        }
        // vents in the forge floor
        for (v in s.vents) {
            val x = v[0] + 0.5f; val z = v[1] + 0.5f
            val k = (s.t + v[2]) % 3.2f
            val warn = k > 2f && k <= 2.6f; val fire = k > 2.6f
            r.box(x - 0.4f, 0f, z - 0.4f, x + 0.4f, 0.05f, z + 0.4f, c(0xFF2A1A14))
            r.emissive = warn || fire
            for (i in 0..2) r.box(x - 0.3f, 0.05f, z - 0.27f + i * 0.22f, x + 0.3f, 0.07f, z - 0.2f + i * 0.22f, if (warn || fire) c(0xFFFF8A3A) else c(0xFF5A3A2A))
            r.emissive = false
            if (warn) r.glowAt(x, 0.15f, z, 0.8f, dim(c(0xFFFF8A3A), 0.4f + 0.3f * sin(s.t * 20f)))
            if (fire) { val a = (k - 2.6f) / 0.6f; flame(r, s, x, 0.05f, z, 2.2f * (1f - a * 0.3f), c(0xFFFF6A2A), c(0xFFFFE07A), v[0]) }
        }
        // pots
        for (p in s.pots) if (p[2] == 0) pot(r, s, p[0] + 0.5f, p[1] + 0.5f)
        for (b in s.bushes) if (b[2] == 0) bush(r, b[0] + 0.5f, b[1] + 0.5f, b[0] * 7 + b[1])
        // the plate and the block
        if (s.plateX >= 0) {
            val x = s.plateX.toFloat(); val z = s.plateY.toFloat()
            val solved = s.exitState == 2
            r.box(x + 0.1f, 0f, z + 0.1f, x + 0.9f, if (solved) 0.015f else 0.06f, z + 0.9f, dim(s.stone, 0.9f), mix(s.stone, c(0xFF8A8A7A), 0.3f))
            r.emissive = solved; r.ring(x + 0.5f, if (solved) 0.02f else 0.065f, z + 0.5f, 0.28f, 0.33f, if (solved) mix(GOLD, WHITE, 0.3f + 0.2f * sin(s.t * 5f)) else dim(GOLD, 0.7f), 1f, 12); r.emissive = false
            if (solved) r.glowAt(x + 0.5f, 0.1f, z + 0.5f, 0.6f, c(0xFF3A3010))
        }
        if (s.bTx >= 0) {
            val x = s.bx; val z = s.by
            shadow(r, x + 0.5f, z + 0.55f, 0.5f, 0.45f, 0.6f)
            r.box(x + 0.05f, 0f, z + 0.05f, x + 0.95f, 0.85f, z + 0.95f, c(0xFF5E6A64), c(0xFF8A9A92))
            r.push(); r.translate(x + 0.5f, 0.42f, z + 0.951f); r.rotX(PI.toFloat() / 2); r.ring(0f, 0f, 0f, 0.16f, 0.2f, dim(GOLD, 0.8f), 1f, 12); r.pop()
        }
        for ((k, cr) in s.crystals.withIndex()) crystal(r, s, cr[0] + 0.5f, cr[1] + 0.5f, cr[2] > 0f, cr[3], k)
        if (s.kind == 9) rest(r, s)
        if (s.chestState > 0) chest(r, s, s.chestX + 0.5f, s.chestY + 0.5f, s.chestState == 2, s.chestKind)
        // hearts and glimmers, spinning
        for (d in s.drops) {
            if (d[3] > 7f && ((d[3] * 8f).toInt() % 2 == 0)) continue
            val x = d[1]; val z = d[2]; val y = 0.22f + abs(sin(d[3] * 4f)) * 0.12f
            shadow(r, x, z, 0.14f, 0.1f, 0.6f)
            r.push(); r.translate(x, y, z); r.rotY(s.t * 3f)
            if (d[0] == 0f) {
                r.ball(-0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, HEART, 6, 3); r.ball(0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, HEART, 6, 3)
                r.rotX(PI.toFloat()); r.cone(6, 0.11f, -0.04f, 0.14f, HEART); r.rotX(PI.toFloat())
            } else gem(r, 0.12f, c(0xFF5FD38A))
            r.pop()
            r.glowAt(x, y, z, 0.3f, if (d[0] == 0f) c(0xFF401016) else c(0xFF103A20))
        }
    }

    internal fun gem(r: Raster3D, size: Float, col: Int) {
        r.cone(6, size * 0.6f, 0f, size, mix(col, WHITE, 0.25f))
        r.rotX(PI.toFloat()); r.cone(6, size * 0.6f, 0f, size, dim(col, 0.8f)); r.rotX(PI.toFloat())
    }

    internal fun pot(r: Raster3D, s: ShrineState, x: Float, z: Float) {
        shadow(r, x, z + 0.05f, 0.3f, 0.22f)
        val body = if (s.bombs) c(0xFF8A5A4A) else c(0xFFB8743E)
        val dark = dim(body, 0.75f)
        r.push(); r.translate(x, 0f, z)
        r.prism(8, 0.17f, 0f, 0.29f, 0.2f, body)
        r.prism(8, 0.29f, 0.2f, 0.2f, 0.42f, body)
        r.prism(8, 0.2f, 0.42f, 0.13f, 0.5f, dark)
        r.prism(8, 0.17f, 0.5f, 0.18f, 0.56f, dim(body, 0.9f), c(0xFF2A1A0E))
        r.prism(8, 0.295f, 0.19f, 0.295f, 0.23f, dark, dark, false)
        r.pop()
        if (s.bombs) { r.emissive = true; r.ball(x, 0.64f, z, 0.04f, 0.04f, 0.04f, c(0xFFFFA23A), 4, 2); r.emissive = false; r.sparkAt(x, 0.66f, z, 0.08f * (1f + 0.4f * sin(s.t * 12f)), c(0xFFFFB04A)) }
    }

    internal fun bush(r: Raster3D, x: Float, z: Float, k: Int) {
        shadow(r, x, z + 0.05f, 0.42f, 0.32f)
        for (i in 0 until 5) { val a = i * 1.26f + k
            r.ball(x + cos(a) * 0.2f, 0.2f, z + sin(a) * 0.16f, 0.22f, 0.2f, 0.22f, if (i % 2 == 0) c(0xFF3E7A3A) else c(0xFF2F6A2E), 6, 3) }
        r.ball(x, 0.34f, z, 0.22f, 0.19f, 0.22f, c(0xFF4E8A42), 6, 3)
        for (i in 0 until 4) { val a = i * 1.57f + k; r.cube(x + cos(a) * 0.24f, 0.33f + (i % 2) * 0.08f, z + sin(a) * 0.2f + 0.06f, 0.03f, 0.03f, 0.03f, c(0xFFE8E0C8)) }
    }

    internal fun crystal(r: Raster3D, s: ShrineState, x: Float, z: Float, lit: Boolean, left: Float, k: Int) {
        shadow(r, x, z + 0.05f, 0.32f, 0.25f)
        r.box(x - 0.28f, 0f, z - 0.28f, x + 0.28f, 0.22f, z + 0.28f, c(0xFF4E5A54), c(0xFF64726C))
        val bob = sin(s.t * 2f + k) * 0.04f
        r.push(); r.translate(x, 0.55f + bob, z); r.rotY(s.t * (if (lit) 1.6f else 0.4f) + k)
        r.emissive = lit
        val col = if (lit) c(0xFF9FF0FF) else c(0xFF9A3A4E)
        r.cone(4, 0.16f, 0f, 0.3f, col); r.rotX(PI.toFloat()); r.cone(4, 0.16f, 0f, 0.22f, dim(col, 0.85f))
        r.emissive = false
        r.pop()
        if (lit) {
            r.glowAt(x, 0.55f + bob, z, 1.0f, c(0xFF1E5A6A))
            if (s.exitState == 0) { val pm = r.mode; r.mode = 2; r.ring(x, 0.235f, z, 0.3f, 0.36f, c(0xFF3AA8C8), left / 9f, 16); r.mode = pm }
        }
    }

    internal fun chest(r: Raster3D, s: ShrineState, x: Float, z: Float, opened: Boolean, k: Int) {
        val wood = if (k > 0) c(0xFF5A3A6A) else c(0xFF8A5A2E); val lid = if (k > 0) c(0xFF6A4A7A) else c(0xFF9A6A36)
        shadow(r, x, z + 0.05f, 0.46f, 0.32f)
        if (k > 0 && !opened) r.glowAt(x, 0.45f, z, 1.1f, dim(c(0xFF4A3A18), 0.8f + 0.2f * sin(s.t * 4f)))
        r.box(x - 0.38f, 0f, z - 0.25f, x + 0.38f, 0.34f, z + 0.25f, wood)
        for (bx in floatArrayOf(-0.3f, 0.3f)) r.box(x + bx - 0.035f, 0f, z - 0.255f, x + bx + 0.035f, 0.345f, z + 0.255f, if (k > 0) GOLD else c(0xFF4A4038))
        r.push(); r.translate(x, 0.34f, z - 0.25f)
        if (opened) r.rotX(-1.9f)
        r.box(-0.38f, 0f, 0f, 0.38f, 0.14f, 0.5f, lid, dim(lid, 1.1f))
        if (!opened) { r.emissive = true; r.cube(0f, 0f, 0.505f, 0.05f, 0.07f, 0.01f, GOLD); r.emissive = false }
        r.pop()
        if (opened) { r.box(x - 0.34f, 0.33f, z - 0.21f, x + 0.34f, 0.335f, z + 0.21f, c(0xFF1A100A)); r.glowAt(x, 0.5f, z, 0.6f, c(0xFF3A3010)) }
    }

    /** Mossback's fire: the campfire in the middle, his cart and stall, Mossback, and the goose having a sit. */
    private fun rest(r: Raster3D, s: ShrineState) {
        val fx = 5.5f; val fz = 4.7f
        for (k in 0 until 7) { val a = k * 0.9f; r.ball(fx + cos(a) * 0.34f, 0.05f, fz + sin(a) * 0.28f, 0.09f, 0.07f, 0.08f, c(0xFF6A6458), 5, 2) }
        r.push(); r.translate(fx, 0.06f, fz); r.rotY(0.4f); r.box(-0.32f, -0.05f, -0.05f, 0.32f, 0.05f, 0.05f, c(0xFF5A3A22)); r.rotY(1.4f); r.box(-0.32f, -0.03f, -0.05f, 0.32f, 0.07f, 0.05f, c(0xFF4A3018)); r.pop()
        flame(r, s, fx - 0.06f, 0.08f, fz, 1.4f, c(0xFFFF6A2A), c(0xFFFFE07A), 0.3f)
        flame(r, s, fx + 0.09f, 0.08f, fz + 0.04f, 1.0f, c(0xFFFF8A3A), c(0xFFFFE9A8), 1.9f)
        for (k in 0..3) { val p = (s.t * 0.5f + k * 0.25f) % 1f; r.sparkAt(fx + sin(p * 9f + k) * 0.15f, 0.4f + p * 1.2f, fz, 0.05f * (1f - p), c(0xFFFFB04A)) }
        // the cart behind him
        r.box(2.6f, 0.18f, 2.9f, 4.4f, 0.62f, 3.6f, c(0xFF7A5230), c(0xFF8A6238))
        for (wx in floatArrayOf(2.85f, 4.15f)) { r.push(); r.translate(wx, 0.2f, 3.62f); r.rotX(PI.toFloat() / 2); r.prism(8, 0.2f, 0f, 0.2f, 0.06f, c(0xFF4A3018), c(0xFF5A3A22)); r.pop() }
        for (px in floatArrayOf(2.65f, 4.35f)) r.box(px - 0.04f, 0.62f, 2.95f, px + 0.04f, 1.35f, 3.03f, c(0xFF5A3A22))
        for (i in 0 until 6) r.box(2.5f + i * 0.33f, 1.32f, 2.85f, 2.83f + i * 0.33f, 1.4f, 3.75f, if (i % 2 == 0) c(0xFFB8402F) else c(0xFFEFE2BF))
        val wares = intArrayOf(c(0xFF5F9FE8), GOLD, c(0xFF5FD38A), c(0xFFE8455A), c(0xFFC9D2DA))
        for (i in 0 until 5) r.cube(2.85f + i * 0.33f, 0.7f, 3.3f, 0.08f, 0.08f, 0.08f, wares[i])
        tortoise(r, s, 3.5f, 4.05f)
        if (!s.goose) goose(r, 7.3f, 5.2f, s.t, -1f, 0f)
        r.project(3.5f, 0.8f, 4.0f, pt); stallAt[0] = pt[0]; stallAt[1] = pt[1]; stallAt[2] = pt[2]
    }

    internal fun tortoise(r: Raster3D, s: ShrineState, x: Float, z: Float) {
        shadow(r, x, z, 0.5f, 0.38f)
        val nod = if (s.talking) sin(s.t * 9f) * 0.04f else sin(s.t * 1.5f) * 0.015f
        r.push(); r.translate(x, 0f, z)
        for ((lx, lz) in listOf(-0.25f to -0.18f, 0.25f to -0.18f, -0.25f to 0.2f, 0.25f to 0.2f)) { r.push(); r.translate(lx, 0f, lz); r.prism(5, 0.08f, 0f, 0.08f, 0.16f, c(0xFF8AA060)); r.pop() }
        r.ball(0f, 0.15f, 0f, 0.42f, 0.36f, 0.36f, c(0xFF5E7A3A), 6, 3, 0f, 0.5f, c(0xFF3E5A2A))
        r.prism(6, 0.43f, 0.11f, 0.43f, 0.16f, c(0xFFB8A878), c(0xFFB8A878), false)
        r.ball(0f, 0.5f, 0f, 0.16f, 0.06f, 0.14f, c(0xFF7A9A4A), 6, 2, 0f, 0.5f)
        // head, with spectacles
        r.translate(0f, 0.36f + nod, 0.4f)
        r.ball(0f, 0f, 0f, 0.15f, 0.13f, 0.15f, c(0xFF9AB070), 6, 3)
        for (sx in floatArrayOf(-0.06f, 0.06f)) { r.cube(sx, 0.03f, 0.135f, 0.035f, 0.035f, 0.005f, GOLD); r.cube(sx, 0.03f, 0.14f, 0.02f, 0.02f, 0.004f, c(0xFFD8E8F0)); r.cube(sx, 0.03f, 0.145f, 0.008f, 0.012f, 0.003f, INK) }
        r.cube(0f, -0.04f, 0.145f, 0.04f, 0.006f, 0.004f, c(0xFF3A4A22))
        r.pop()
    }

    // =============================================================== the wanderer

    internal fun hero(r: Raster3D, s: ShrineState) {
        if (s.inv > 0f && !s.down && ((s.inv * 20f).toInt() % 2 == 0)) return
        val x = s.hx; val z = s.hy
        shadow(r, x, z, 0.3f, 0.24f, 0.5f)
        val yaw = atan2(s.fx, s.fy)
        val walk = if (s.walking) s.t * 14f else 0f
        val bob = if (s.walking) abs(sin(walk)) * 0.035f else sin(s.t * 2.2f) * 0.006f
        val attacking = s.swing >= 0f || s.spin >= 0f
        r.push(); r.translate(x, bob + s.jumpY, z); r.rotY(yaw); r.scale(CHAR)
        if (s.roll > 0f) { r.translate(0f, 0.32f, 0f); r.rotX(s.roll * 2 * PI.toFloat()); r.translate(0f, -0.32f, 0f) }
        // fallen: lying on one side
        if (s.down) { r.translate(0f, 0.17f, 0f); r.rotZ(1.45f) }
        // legs and boots
        for (sd in floatArrayOf(-1f, 1f)) {
            val sw = if (s.walking) sin(walk + if (sd > 0) PI.toFloat() else 0f) * 0.55f else 0f
            r.push(); r.translate(sd * 0.075f, 0.13f, 0f); r.rotX(sw)
            r.box(-0.045f, -0.13f, -0.045f, 0.045f, 0f, 0.045f, FUR_DK); r.box(-0.05f, -0.13f, -0.05f, 0.05f, -0.07f, 0.07f, LEATHER)
            r.pop()
        }
        // tail, swishing behind
        r.push(); r.translate(0f, 0.17f, -0.13f)
        for (k in 0 until 4) { r.rotX(-0.35f); r.rotY(sin(s.t * 3f + k * 0.8f) * 0.22f); r.cube(0f, 0f, -0.05f, 0.032f, 0.032f, 0.06f, if (k == 3) FUR_LT else FUR); r.translate(0f, 0f, -0.1f) }
        r.pop()
        // tunic and belt
        r.prism(8, 0.17f, 0.1f, 0.125f, 0.35f, TUNIC, dim(TUNIC, 0.9f))
        r.prism(8, 0.163f, 0.165f, 0.157f, 0.205f, LEATHER, LEATHER, false)
        r.cube(0f, 0.185f, 0.16f, 0.028f, 0.022f, 0.008f, GOLD)
        // arms
        for (sd in floatArrayOf(-1f, 1f)) {
            val sw = if (s.walking && !attacking) -sin(walk + if (sd > 0) PI.toFloat() else 0f) * 0.5f else 0f
            val raise = if (sd > 0 && attacking) -1.25f else 0f
            r.push(); r.translate(sd * 0.155f, 0.32f, 0f); r.rotX(sw + raise); r.rotZ(sd * 0.18f)
            r.box(-0.035f, -0.16f, -0.035f, 0.035f, 0f, 0.035f, TUNIC); r.cube(0f, -0.17f, 0f, 0.035f, 0.035f, 0.035f, FUR)
            if (sd > 0 && !attacking) sword(r, s, true)
            r.pop()
        }
        // scarf, its tail flapping
        r.prism(8, 0.14f, 0.33f, 0.125f, 0.39f, s.scarf, s.scarf)
        r.push(); r.translate(-0.06f, 0.36f, -0.12f); r.rotX(-0.5f - (if (s.walking) 0.6f + 0.25f * sin(s.t * 18f) else 0.15f * sin(s.t * 3f)))
        r.box(-0.04f, -0.01f, -0.18f, 0.04f, 0.01f, 0f, dim(s.scarf, 0.92f)); r.pop()
        // the pot lid on the back
        if (s.shield && s.guarding) { r.push(); r.translate(-0.05f, 0.3f, 0.2f); r.rotX(PI.toFloat() / 2); r.prism(8, 0.17f, 0f, 0.15f, 0.045f, c(0xFFC9D2DA), c(0xFFE0E8EE)); r.cube(0f, -0.03f, 0f, 0.035f, 0.02f, 0.035f, c(0xFF4A4A4A)); r.pop() }
        else if (s.shield) { r.push(); r.translate(0f, 0.25f, -0.15f); r.rotX(PI.toFloat() / 2); r.prism(8, 0.14f, 0f, 0.12f, 0.04f, if (s.shieldUp) c(0xFFB8C0C8) else c(0xFF6A727A), if (s.shieldUp) c(0xFFD0D8E0) else c(0xFF6A727A)); r.cube(0f, -0.03f, 0f, 0.03f, 0.02f, 0.03f, c(0xFF4A4A4A)); r.pop() }
        // the head
        r.push(); r.translate(0f, 0.53f, 0.01f); r.scale(1.12f)
        r.ball(0f, 0f, 0f, 0.175f, 0.15f, 0.16f, FUR, 8, 5)
        r.ball(0f, -0.04f, 0.115f, 0.085f, 0.055f, 0.055f, FUR_LT, 6, 3)
        for (sd in floatArrayOf(-1f, 1f)) {
            r.push(); r.translate(sd * 0.1f, 0.09f, -0.01f); r.rotZ(-sd * 0.3f)
            r.cone(4, 0.065f, 0f, 0.15f, FUR); r.translate(0f, 0.01f, 0.02f); r.cone(3, 0.035f, 0f, 0.1f, PINK)
            r.pop()
            // big round eyes: white, a dark pupil, a glint
            r.ball(sd * 0.066f, 0.012f, 0.128f, 0.036f, 0.044f, 0.024f, c(0xFFF8F4EC), 6, 3)
            r.ball(sd * 0.064f, 0.008f, 0.146f, 0.022f, 0.032f, 0.012f, c(0xFF2A3A1A), 6, 3)
            r.emissive = true; r.cube(sd * 0.058f, 0.024f, 0.158f, 0.007f, 0.009f, 0.003f, WHITE); r.emissive = false
            // whiskers
            r.cube(sd * 0.13f, -0.04f, 0.13f, 0.05f, 0.003f, 0.003f, c(0xFFF8EEDC))
        }
        r.cube(0f, -0.022f, 0.17f, 0.018f, 0.012f, 0.008f, PINK)
        hat(r, s.hat)
        r.pop()
        r.pop()
        // the sword in the swing, in the room's own space
        if (attacking) {
            val a = atan2(s.fy, s.fx)
            val (sa, from) = if (s.spin >= 0f) (a + s.spin / 0.45f * 2 * PI.toFloat()) to (a + s.spin / 0.45f * 2 * PI.toFloat() - 2.6f)
                else { val k = s.swing / s.swingTime; (a - 1.2f + k * 2.4f) to (a - 1.2f) }
            r.push(); r.translate(x, 0.38f + bob, z); r.rotY(atan2(cos(sa), sin(sa))); r.rotX(0.08f); r.scale(1.2f, 1.2f, 1f); sword(r, s, false); r.pop()
            // the trail
            val col = if (s.spin >= 0f && s.ember) c(0xFF8A4A10) else if (s.spin >= 0f) c(0xFF5A6A80) else c(0xFF4A5060)
            val fade = if (s.spin >= 0f) 1f - s.spin / 0.45f else 1f
            val pm = r.mode; r.mode = 2
            val n = 9; val len = s.reach + 0.12f
            for (i in 0 until n) {
                val t0 = from + (sa - from) * i / n; val t1 = from + (sa - from) * (i + 1) / n
                val k0 = i / n.toFloat() * fade; val k1 = (i + 1) / n.toFloat() * fade
                r.quad4(x + cos(t0) * 0.25f, 0.38f, z + sin(t0) * 0.25f, x + cos(t0) * len, 0.38f, z + sin(t0) * len, x + cos(t1) * len, 0.38f, z + sin(t1) * len, x + cos(t1) * 0.25f, 0.38f, z + sin(t1) * 0.25f,
                    dim(col, k0 * 0.4f), dim(col, k0), dim(col, k1), dim(col, k1 * 0.4f))
            }
            r.mode = pm
        }
        if (s.charging) for (k in 0..3) { val a = s.t * 6f + k * 1.57f; r.sparkAt(x + cos(a) * 0.5f, 0.35f + 0.1f * sin(s.t * 9f + k), z + sin(a) * 0.5f, 0.12f, c(0xFFFFE9A8)) }
        if (s.lantern && (s.kind == 4 || s.kind == 10)) {
            val lx = x - cos(yaw) * 0.22f; val lz = z + sin(yaw) * 0.22f
            r.emissive = true; r.cube(lx, 0.24f, lz, 0.045f, 0.06f, 0.045f, c(0xFFFFE07A)); r.emissive = false
            r.cube(lx, 0.32f, lz, 0.05f, 0.012f, 0.05f, c(0xFF3A3A3A))
            r.glowAt(lx, 0.25f, lz, 0.5f, c(0xFF5A4A20))
        }
        if (s.shieldFlash > 0f) { val pm = r.mode; r.mode = 2; val k = s.shieldFlash / 0.5f; r.ring(x, 0.05f, z, 0.9f - k * 0.6f, 0.98f - k * 0.6f, dim(WHITE, k * 0.8f), 1f, 18); r.mode = pm }
    }

    /** The sword along +z from the hand: a grip, a guard and the blade. [held] is the resting pose, pointing down and forward. */
    private fun sword(r: Raster3D, s: ShrineState, held: Boolean) {
        val blade = if (s.keen) c(0xFFE8F4FF) else STEEL
        r.push()
        if (held) { r.translate(0f, -0.17f, 0.02f); r.rotX(0.9f) }
        val len = if (held) 0.42f else s.reach
        r.box(-0.018f, -0.018f, -0.05f, 0.018f, 0.018f, 0.06f, LEATHER)
        r.box(-0.07f, -0.022f, 0.06f, 0.07f, 0.022f, 0.09f, GOLD)
        r.box(-0.026f, -0.008f, 0.09f, 0.026f, 0.008f, len, blade, mix(blade, WHITE, 0.5f))
        r.push(); r.translate(0f, 0f, len); r.rotX(PI.toFloat() / 2); r.scale(1f, 1f, 0.3f); r.cone(4, 0.037f, 0f, 0.07f, blade); r.pop()
        r.pop()
    }

    /** Hats from Mossback's cart: 1 straw hat, 2 pointy hat, 3 paper crown, 4 leaf cap, 5 fishing hat, 6 little horns. On a head at the origin. */
    private fun hat(r: Raster3D, kind: Int) {
        when (kind) {
            1 -> { r.prism(10, 0.3f, 0.1f, 0.3f, 0.12f, c(0xFFE8C872), c(0xFFE8C872)); r.prism(8, 0.13f, 0.12f, 0.11f, 0.24f, c(0xFFF0D488)); r.prism(8, 0.132f, 0.12f, 0.132f, 0.16f, c(0xFFB8402F), c(0xFFB8402F), false) }
            2 -> { r.prism(10, 0.24f, 0.1f, 0.24f, 0.12f, c(0xFF2E3270)); r.push(); r.translate(0f, 0.12f, 0f); r.rotX(-0.25f); r.cone(7, 0.14f, 0f, 0.36f, c(0xFF3B3F8A)); r.emissive = true; r.cube(0f, 0.36f, 0f, 0.025f, 0.025f, 0.025f, GOLD); r.emissive = false; r.pop() }
            3 -> { r.prism(8, 0.14f, 0.09f, 0.14f, 0.16f, GOLD, GOLD, false); for (k in 0 until 5) { val a = k * 2 * PI.toFloat() / 5; r.push(); r.translate(cos(a) * 0.12f, 0.16f, sin(a) * 0.12f); r.cone(3, 0.04f, 0f, 0.09f, GOLD); r.pop() }
                 r.cube(0f, 0.125f, 0.14f, 0.022f, 0.022f, 0.01f, c(0xFFE8455A)) }
            4 -> { r.push(); r.translate(0.02f, 0.11f, 0f); r.rotZ(-0.25f); r.ball(0f, 0f, 0f, 0.2f, 0.07f, 0.14f, c(0xFF5FA84A), 6, 3); r.cube(-0.2f, 0.01f, 0f, 0.035f, 0.012f, 0.012f, c(0xFF6A4A2A)); r.pop() }
            5 -> { r.prism(10, 0.25f, 0.08f, 0.2f, 0.12f, c(0xFFA89868)); r.prism(8, 0.14f, 0.12f, 0.13f, 0.24f, c(0xFFB8A878)); r.prism(8, 0.142f, 0.12f, 0.142f, 0.15f, c(0xFF6A5A3A), c(0xFF6A5A3A), false)
                 r.emissive = true; r.cube(0.1f, 0.19f, 0.08f, 0.02f, 0.02f, 0.02f, c(0xFFE8455A)); r.emissive = false }
            6 -> for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.06f, 0.11f, 0.03f); r.rotZ(-sd * 0.5f); r.cone(5, 0.035f, 0f, 0.12f, c(0xFFEDE3C8)); r.pop() }
        }
    }

    // =============================================================== creatures

    internal fun foe(r: Raster3D, s: ShrineState, f: Body3) {
        val x = f.x; val z = f.y
        r.flashWhite = f.flash > 0f && ((f.flash * 30f).toInt() % 2 == 0)
        if (f.slow > 0f) { r.tintR = 0.75f; r.tintG = 0.9f; r.tintB = 1.25f; val pm = r.mode; r.mode = 2; r.disc(x, 0.02f, z, if (f.big) 1.1f else 0.45f, if (f.big) 0.9f else 0.36f, c(0xFF1A3040), 12, c(0xFF000000)); r.mode = pm }
        val face = atan2(s.hx - x, s.hy - z)
        // small creatures are drawn a size up, so they read on a phone
        r.push(); r.translate(x, 0f, z); r.scale(if (f.big) 1.05f else CHAR); r.translate(-x, 0f, -z)
        when (f.kind) {
            0, 10 -> slime(r, s, f, x, z)
            1 -> {
                val y = 0.55f + 0.08f * sin(f.t * 3f)
                shadow(r, x, z, 0.2f, 0.14f, 0.7f)
                r.push(); r.translate(x, y, z); r.rotY(face)
                r.ball(0f, 0f, 0f, 0.13f, 0.12f, 0.12f, c(0xFF6A4A7A), 6, 3)
                for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.1f, 0f, 0f); r.rotZ(sd * (0.3f + 0.7f * sin(f.t * 20f)))
                    r.tri(0f, 0f, -0.05f, sd * 0.42f, 0.06f, -0.02f, sd * 0.24f, -0.05f, 0.08f, c(0xFF5A3A6A)); r.tri(0f, 0f, -0.05f, sd * 0.42f, 0.06f, -0.02f, sd * 0.3f, 0.02f, -0.14f, c(0xFF4A2E5A)); r.pop() }
                for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.06f, 0f, 0f); r.cone(3, 0.03f, 0.08f, 0.17f, c(0xFF5A3A6A)); r.pop() }
                r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.045f, 0.02f, 0.115f, 0.022f, 0.022f, 0.01f, c(0xFFFF5A5A)); r.emissive = false
                r.pop()
            }
            2 -> skeleton(r, s, f, x, z, face)
            3 -> {
                val y = 0.2f + 0.06f * sin(f.t * 2.2f)
                shadow(r, x, z, 0.3f, 0.22f, 0.6f)
                r.push(); r.translate(x, y, z); r.rotY(face)
                r.ball(0f, 0.32f, 0f, 0.26f, 0.24f, 0.24f, c(0xFF1A1426), 7, 3, 0f, 0.5f)
                r.push(); r.translate(0f, 0.32f, 0f); r.rotX(PI.toFloat()); r.cone(7, 0.26f, 0f, 0.32f + 0.04f * sin(f.t * 5f), c(0xFF221A32)); r.pop()
                r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.ball(sd * 0.09f, 0.36f, 0.2f, 0.04f, 0.05f, 0.03f, c(0xFFB8F0FF), 4, 2); r.emissive = false
                r.pop()
                r.glowAt(x, y + 0.3f, z, 0.6f, c(0xFF1E1440))
            }
            4 -> {
                val sq = 1f + 0.08f * sin(f.t * 12f)
                shadow(r, x, z, 0.32f, 0.24f)
                r.push(); r.translate(x, 0f, z); r.rotY(face)
                for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + f.t; r.ball(cos(a) * 0.24f * sq, 0.24f + sin(a * 2f) * 0.03f, sin(a) * 0.2f, 0.12f, 0.11f, 0.12f, c(0xFFEAF2F8), 5, 3) }
                r.ball(0f, 0.25f, 0f, 0.28f * sq, 0.26f / sq, 0.26f * sq, c(0xFFF4F8FC), 7, 4)
                for (sd in floatArrayOf(-1f, 1f)) { r.cube(sd * 0.09f, 0.29f, 0.24f, 0.025f, 0.03f, 0.01f, INK); r.cube(sd * 0.16f, 0.21f, 0.21f, 0.035f, 0.02f, 0.01f, PINK) }
                r.pop()
            }
            5 -> crab(r, s, f, x, z, face)
            6 -> {
                val y = 0.4f + 0.06f * sin(f.t * 4f)
                shadow(r, x, z, 0.22f, 0.16f, 0.7f)
                r.push(); r.translate(x, y, z); r.rotY(face)
                for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.08f, 0.06f, -0.05f); r.rotZ(sd * (0.2f + 0.6f * sin(f.t * 22f)))
                    r.tri(0f, 0f, 0f, sd * 0.34f, 0.18f, -0.04f, sd * 0.26f, -0.04f, 0.02f, c(0xFF5A1E14)); r.pop() }
                r.emissive = true
                r.ball(0f, 0.06f, 0f, 0.16f, 0.15f, 0.15f, c(0xFFE8642A), 6, 3)
                r.push(); r.translate(0f, 0.14f, 0f); r.rotY(f.t * 3f); r.cone(5, 0.12f, 0f, 0.24f + 0.04f * sin(f.t * 14f), c(0xFFFF8A3A)); r.pop()
                r.ball(0f, 0.03f, 0.08f, 0.09f, 0.08f, 0.08f, c(0xFFFFC24A), 5, 2)
                r.emissive = false
                for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.08f, 0.16f, 0.02f); r.rotZ(-sd * 0.5f); r.cone(4, 0.03f, 0f, 0.12f, c(0xFF3A1A10)); r.pop()
                    r.cube(sd * 0.055f, 0.08f, 0.14f, 0.022f, 0.026f, 0.01f, INK) }
                r.pop()
                r.glowAt(x, y + 0.08f, z, 0.6f, c(0xFF4A200A))
                if (f.state == 1) { val k = (1f - f.st / 0.5f).coerceIn(0f, 1f); r.emissive = true; r.ball(x, y + 0.5f, z, 0.06f + 0.08f * k, 0.06f + 0.08f * k, 0.06f + 0.08f * k, c(0xFFFFE9A8), 5, 3); r.emissive = false; r.glowAt(x, y + 0.5f, z, 0.25f + 0.3f * k, c(0xFF7A3A10)) }
            }
            7 -> {
                val sw = if (f.state == 1) 1f + 0.18f * (1f - f.st / 0.45f) else 1f + 0.04f * sin(f.t * 3f)
                val rad = 0.3f * sw
                shadow(r, x, z, 0.36f, 0.28f)
                r.push(); r.translate(x, 0f, z); r.rotY(face)
                for (k in 0 until 5) { val a = k * 2 * PI.toFloat() / 5; r.push(); r.rotY(a); r.translate(0f, 0.03f, 0.22f); r.rotX(1.2f); r.ball(0f, 0f, 0f, 0.09f, 0.18f, 0.03f, if (k % 2 == 0) c(0xFF3E7A3A) else c(0xFF2F6A2E), 4, 2); r.pop() }
                r.ball(0f, 0.3f, 0f, rad, rad, rad, c(0xFF6AA85A), 7, 4)
                for (k in 0 until 10) { val a = k * 2 * PI.toFloat() / 10; val up = if (k % 2 == 0) 0.5f else -0.1f
                    r.push(); r.translate(0f, 0.3f, 0f); r.rotY(a); r.rotX(PI.toFloat() / 2 - up); r.translate(0f, rad * 0.85f, 0f); r.cone(4, 0.04f, 0f, 0.13f, c(0xFFE8E0A8)); r.pop() }
                r.cube(0f, 0.25f, rad * 0.93f, 0.09f, if (f.state == 1) 0.07f else 0.03f, 0.02f, c(0xFF2A1A10))
                r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.1f, 0.38f, rad * 0.9f, 0.03f, 0.03f, 0.012f, c(0xFFFFE07A)); r.emissive = false
                r.pop()
            }
            25 -> {
                val sway = sin(f.t * 2.5f + f.x) * 0.12f
                shadow(r, x, z, 0.2f, 0.15f)
                r.push(); r.translate(x, 0f, z); r.rotZ(sway)
                r.box(-0.025f, 0f, -0.025f, 0.025f, 0.38f, 0.025f, c(0xFF3E6A2E))
                r.push(); r.translate(0.06f, 0.18f, 0f); r.rotZ(-0.8f); r.ball(0f, 0f, 0f, 0.1f, 0.03f, 0.06f, c(0xFF4E8A42), 4, 2); r.pop()
                r.ball(0f, 0.5f, 0f, 0.15f, 0.2f, 0.15f, c(0xFFD85A9A), 6, 4)
                r.ball(0f, 0.36f, 0f, 0.13f, 0.06f, 0.13f, c(0xFF4E8A42), 6, 2, 0f, 0.5f)
                r.pop()
            }
            11 -> beetle(r, s, f, x, z)
            12 -> totem(r, s, f, x, z)
            20 -> warden(r, s, f, x, z, face)
            21 -> smith(r, s, f, x, z)
            22 -> thornmother(r, s, f, x, z)
            23 -> wolf(r, s, f, x, z)
        }
        r.pop()
        r.flashWhite = false; r.tintR = 1f; r.tintG = 1f; r.tintB = 1f
    }

    private fun slime(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val king = f.kind == 10
        val rad = if (king) 0.9f else 0.3f
        val sq = if (f.state == 1) 0.82f else 1f + 0.07f * sin(f.t * 8f)
        val col = if (king) c(0xFF5FC86A) else c(0xFF7AD86A)
        shadow(r, x, z, rad * 1.05f, rad * 0.8f)
        r.push(); r.translate(x, 0f, z)
        r.ball(0f, 0f, 0f, rad / sq, rad * 1.25f * sq, rad / sq * 0.95f, col, 9, 4, 0f, 0.5f, dim(col, 0.8f))
        r.emissive = true; r.ball(-rad * 0.38f, rad * 0.95f * sq, rad * 0.3f, rad * 0.16f, rad * 0.1f, rad * 0.12f, c(0xFFEFFFE8), 5, 2); r.emissive = false
        for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * rad * 0.3f, rad * 0.6f * sq, rad * 0.9f / sq, rad * 0.08f, rad * 0.13f, rad * 0.04f, INK)
        if (king) for (k in 0 until 5) { val a = k * 2 * PI.toFloat() / 5; r.push(); r.translate(cos(a) * rad * 0.35f, rad * 1.2f * sq, sin(a) * rad * 0.35f); r.cone(4, rad * 0.11f, 0f, rad * 0.34f, GOLD); r.pop() }
        if (king) r.prism(8, rad * 0.4f, rad * 1.14f * sq, rad * 0.4f, rad * 1.24f * sq, GOLD, GOLD, false)
        r.pop()
    }

    private fun skeleton(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float, face: Float) {
        val bone = c(0xFFE8E0C8)
        val step = sin(f.t * 8f) * 0.3f
        shadow(r, x, z, 0.26f, 0.2f)
        r.push(); r.translate(x, 0f, z); r.rotY(face)
        for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.07f, 0.28f, 0f); r.rotX(step * sd); r.box(-0.025f, -0.28f, -0.025f, 0.025f, 0f, 0.025f, bone); r.pop() }
        r.box(-0.1f, 0.26f, -0.04f, 0.1f, 0.32f, 0.04f, bone)
        r.box(-0.022f, 0.3f, -0.022f, 0.022f, 0.58f, 0.022f, bone)
        for (k in 0..2) r.box(-0.11f + k * 0.01f, 0.4f + k * 0.055f, -0.06f, 0.11f - k * 0.01f, 0.425f + k * 0.055f, 0.06f, bone)
        val raise = if (f.state == 1) -2.2f else -0.4f
        for (sd in floatArrayOf(-1f, 1f)) {
            r.push(); r.translate(sd * 0.13f, 0.55f, 0f); r.rotX(if (sd > 0) raise else 0.2f); r.box(-0.02f, -0.24f, -0.02f, 0.02f, 0f, 0.02f, bone)
            if (sd > 0) { r.translate(0f, -0.24f, 0f); r.rotX(-PI.toFloat() / 2); r.box(-0.015f, -0.012f, 0f, 0.015f, 0.012f, 0.36f, STEEL); r.box(-0.05f, -0.015f, 0f, 0.05f, 0.015f, 0.025f, c(0xFF5A4A3A)) }
            r.pop()
        }
        r.ball(0f, 0.7f, 0f, 0.14f, 0.13f, 0.13f, bone, 7, 4)
        r.box(-0.08f, 0.58f, 0.02f, 0.08f, 0.62f, 0.11f, dim(bone, 0.9f))
        r.emissive = f.state == 1
        for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.05f, 0.7f, 0.12f, 0.03f, 0.03f, 0.012f, if (f.state == 1) c(0xFFFF5A3A) else INK)
        r.emissive = false
        r.pop()
    }

    private fun crab(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float, face: Float) {
        val snap = if (f.state == 1) abs(sin(f.t * 18f)) else 0.2f
        val shell = c(0xFFD0482E)
        shadow(r, x, z, 0.4f, 0.28f)
        r.push(); r.translate(x, 0f, z); r.rotY(face)
        for (k in 0..2) for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.2f, 0.1f, -0.1f + k * 0.08f); r.rotZ(sd * (0.6f + 0.2f * sin(f.t * 16f + k))); r.box(-0.015f, -0.015f, -0.015f, sd * 0.18f, 0.015f, 0.015f, c(0xFF8A2A1A)); r.pop() }
        r.ball(0f, 0.08f, 0f, 0.3f, 0.2f, 0.24f, shell, 8, 3, 0f, 0.5f, c(0xFF8A2A1A))
        r.emissive = true; r.ball(-0.1f, 0.25f, 0.05f, 0.07f, 0.03f, 0.05f, c(0xFFFFB0A0), 4, 2); r.emissive = false
        for (sd in floatArrayOf(-1f, 1f)) {
            r.push(); r.translate(sd * 0.32f, 0.16f, 0.16f)
            r.ball(0f, 0f, 0f, 0.12f, 0.1f, 0.11f, c(0xFFE0583A), 5, 3)
            r.push(); r.translate(0f, 0f, 0.08f); r.rotX(-snap * 0.5f); r.box(-0.04f, 0f, 0f, 0.04f, 0.04f, 0.14f, c(0xFF2F4A4E)); r.pop()
            r.push(); r.translate(0f, 0f, 0.08f); r.rotX(snap * 0.4f); r.box(-0.04f, -0.035f, 0f, 0.04f, 0f, 0.12f, c(0xFF2F4A4E)); r.pop()
            r.pop()
            r.box(sd * 0.08f - 0.012f, 0.2f, 0.1f, sd * 0.08f + 0.012f, 0.36f, 0.124f, INK)
            r.ball(sd * 0.08f, 0.38f, 0.11f, 0.045f, 0.045f, 0.045f, WHITE, 5, 3)
            r.cube(sd * 0.08f, 0.385f, 0.152f, 0.018f, 0.018f, 0.006f, INK)
        }
        r.pop()
    }

    private fun beetle(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val heading = if (f.state == 2) atan2(f.vx, f.vy) else atan2(s.hx - x, s.hy - z)
        val flipped = f.state == 3
        shadow(r, x, z, 0.9f, 0.7f)
        r.push(); r.translate(x, if (flipped) 0.4f else 0f, z); r.rotY(heading)
        if (flipped) r.rotZ(PI.toFloat())
        val shell = if (f.state == 1) c(0xFF7A3A5A) else c(0xFF3A4A7A)
        for (k in 0..2) for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.4f, 0.18f, -0.35f + k * 0.35f); r.rotZ(sd * (0.7f + 0.25f * sin(f.t * (if (flipped) 24f else 14f) + k))); r.box(-0.03f, -0.03f, -0.03f, sd * 0.42f, 0.03f, 0.03f, c(0xFF1A1E2E)); r.pop() }
        r.ball(0f, 0.18f, -0.05f, 0.6f, 0.5f, 0.75f, shell, 9, 4, 0f, 0.5f, if (flipped) c(0xFFE8A07A) else c(0xFF2A3050))
        if (!flipped) {
            r.box(-0.02f, 0.18f, -0.7f, 0.02f, 0.69f, 0.6f, mix(shell, WHITE, 0.25f))
            r.ball(0f, 0.22f, 0.72f, 0.3f, 0.22f, 0.24f, c(0xFF2A3050), 7, 3)
            r.push(); r.translate(0f, 0.32f, 0.88f); r.rotX(1.1f); r.cone(5, 0.08f, 0f, 0.42f, c(0xFF4A5070)); r.pop()
            r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.ball(sd * 0.14f, 0.28f, 0.92f, 0.045f, 0.045f, 0.03f, if (f.state == 1) c(0xFFFF5A3A) else c(0xFFFFE07A), 4, 2); r.emissive = false
        }
        r.pop()
        if (flipped) for (k in 0..2) { val sp = s.t * 4f + k * 2.1f; r.sparkAt(x + cos(sp) * 0.5f, 1.1f, z + sin(sp) * 0.3f, 0.14f, c(0xFFFFE07A)) }
    }

    private fun totem(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val stone = c(0xFF6E7A72)
        val open = f.state == 1
        shadow(r, x, z, 0.75f, 0.6f)
        r.push(); r.translate(x, 0f, z)
        r.box(-0.62f, 0f, -0.45f, 0.62f, 1.5f, 0.45f, stone, dim(stone, 1.15f))
        r.box(-0.66f, 0.62f, -0.49f, 0.66f, 0.78f, 0.49f, c(0xFF5A665E))
        r.box(-0.66f, 0f, -0.49f, 0.66f, 0.12f, 0.49f, c(0xFF5A665E))
        r.box(-0.5f, 1.5f, -0.35f, 0.5f, 1.62f, 0.35f, c(0xFF5A665E))
        r.emissive = true; for (k in -1..1) r.box(k * 0.36f - 0.06f, 0.24f, 0.45f, k * 0.36f + 0.06f, 0.5f, 0.47f, dim(GOLD, 0.8f)); r.emissive = false
        if (open) {
            r.emissive = true
            r.ball(0f, 1.1f, 0.42f, 0.36f, 0.22f, 0.08f, WHITE, 8, 3)
            val look = (s.hx - f.x).coerceIn(-2f, 2f) * 0.06f
            r.ball(look, 1.1f, 0.49f, 0.14f, 0.14f, 0.04f, c(0xFFB06AFF), 6, 3)
            r.cube(look, 1.1f, 0.535f, 0.06f, 0.06f, 0.01f, INK)
            r.emissive = false
            r.glowAt(0f + x, 1.1f, z + 0.5f, 0.7f, c(0xFF2A1A40))
        } else r.box(-0.36f, 1.05f, 0.45f, 0.36f, 1.12f, 0.47f, c(0xFF2A302C))
        r.pop()
    }

    private fun warden(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float, face: Float) {
        if (f.state == 4) {
            // under the floor: bubbles where it'll come up
            for (k in 0 until 5) { val a = s.t * 3f + k * 1.3f; r.emissive = true; r.ball(f.tx + cos(a) * 0.4f, 0.04f + ((s.t + k * 0.3f) % 0.6f) * 0.3f, f.ty + sin(a * 1.3f) * 0.3f, 0.06f, 0.06f, 0.06f, c(0xFF8FD8FF), 4, 2); r.emissive = false }
            val pm = r.mode; r.mode = 2; r.ring(f.tx, 0.03f, f.ty, 0.5f + 0.1f * sin(s.t * 6f), 0.58f + 0.1f * sin(s.t * 6f), c(0xFF2A4A5A), 1f, 16); r.mode = pm
            return
        }
        val sink = if (f.state == 3) (1f - f.st).coerceIn(0f, 1f) else 0f
        val raise = when (f.state) { 1 -> (1f - f.st / 0.7f).coerceIn(0f, 1f); 2 -> 1f - (f.st / 0.35f).coerceIn(0f, 1f); else -> 0f }
        val angry = f.hp <= f.maxHp / 2
        shadow(r, x, z, 1f, 0.8f)
        r.push(); r.translate(x, -sink * 1.1f, z); r.rotY(face)
        for (sd in floatArrayOf(-1f, 1f)) {
            r.push(); r.translate(sd * 0.95f, 0.35f + raise * 0.7f, 0.25f); r.rotX(-raise * 0.6f)
            r.ball(0f, 0f, 0f, 0.36f, 0.3f, 0.34f, c(0xFF3E6A6E), 6, 3)
            r.box(-0.12f, -0.06f, 0.2f, 0.12f, 0.12f, 0.55f, c(0xFF2F4A4E)); r.box(-0.12f, -0.2f, 0.2f, 0.12f, -0.1f, 0.45f, c(0xFF2F4A4E))
            r.pop()
        }
        r.ball(0f, 0f, 0f, 0.9f, 1f, 0.85f, c(0xFF4E7A7A), 9, 4, 0f, 0.5f, c(0xFF2E4A4A))
        for ((bx2, bz2) in listOf(-0.45f to -0.2f, 0.3f to -0.45f, 0.55f to 0.15f, -0.2f to 0.25f, 0.1f to 0.5f)) { val by2 = sqrt((1f - bx2 * bx2 / 0.81f - bz2 * bz2 / 0.72f).coerceAtLeast(0f)) * 1f
            r.ball(bx2, by2, bz2, 0.1f, 0.07f, 0.1f, c(0xFF6A9A92), 5, 2, 0f, 0.5f); r.ball(bx2, by2 + 0.05f, bz2, 0.04f, 0.03f, 0.04f, c(0xFFD8E0C8), 4, 2) }
        // the helm
        r.box(-0.36f, 0.55f, 0.45f, 0.36f, 1.05f, 0.9f, c(0xFF7A8A82), c(0xFF8A9A92))
        val eye = if (angry) c(0xFFFF5AE0) else c(0xFFB06AFF)
        r.emissive = true; r.box(-0.25f, 0.78f, 0.9f, 0.25f, 0.86f, 0.92f, eye); r.emissive = false
        for (k in 0..2) r.box(-0.28f + k * 0.24f, 0.32f + sin(s.t * 2f + k) * 0.04f, 0.86f, -0.22f + k * 0.24f, 0.56f, 0.92f, c(0xFF4E8A6A))
        r.pop()
        r.glowAt(x + sin(face) * 0.9f, 0.82f - sink * 1.1f, z + cos(face) * 0.9f, 0.8f, dim(eye, 0.35f))
        if (sink > 0f) { val pm = r.mode; r.mode = 2; r.ring(x, 0.03f, z, 1f + sink * 0.4f, 1.1f + sink * 0.4f, c(0xFF3A6A7A), 1f, 20); r.mode = pm }
    }

    private fun smith(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val toward = if (s.hx >= f.x) 1f else -1f
        val stuck = f.state == 3
        val lift = if (f.state == 1) (1f - f.st / 0.8f).coerceIn(0f, 1f) else 0f
        shadow(r, x, z, 0.85f, 0.65f)
        if (stuck) r.glowAt(x, 0.6f, z, 1.6f, dim(c(0xFF4A3A18), 0.8f + 0.2f * sin(s.t * 10f)))
        r.push(); r.translate(x, 0f, z); r.rotY(atan2(s.hx - x, s.hy - z) * 0.5f)
        // legs and body
        for (sd in floatArrayOf(-1f, 1f)) r.box(sd * 0.3f - 0.14f, 0f, -0.15f, sd * 0.3f + 0.14f, 0.4f, 0.15f, c(0xFF2A1E1A))
        r.prism(8, 0.62f, 0.35f, 0.75f, 1.05f, c(0xFF3A2A26), c(0xFF4A3530))
        r.box(-0.42f, 0.36f, 0.5f, 0.42f, 0.95f, 0.58f, c(0xFF6A4A2A))
        r.emissive = true
        val glow = dim(c(0xFFFF8A3A), 0.75f + 0.25f * sin(s.t * 5f))
        r.box(-0.62f, 0.6f, 0.38f, -0.56f, 0.85f, 0.44f, glow); r.box(0.55f, 0.5f, 0.42f, 0.61f, 0.8f, 0.48f, glow); r.box(-0.2f, 0.95f, 0.66f, 0.2f, 0.99f, 0.7f, glow)
        r.emissive = false
        // the head and its ember beard
        r.ball(0f, 1.3f, 0.12f, 0.3f, 0.28f, 0.28f, c(0xFF4A3530), 7, 4)
        r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.11f, 1.34f, 0.38f, 0.05f, 0.04f, 0.02f, if (stuck) c(0xFFFFE07A) else c(0xFFB06AFF)); r.emissive = false
        r.pop()
        for (k in 0 until 5) flame(r, s, x + (k - 2) * 0.09f, 1.0f + abs(k - 2) * 0.04f, z + 0.38f, 0.5f, c(0xFFFF6A2A), c(0xFFFFE07A), k * 1.1f)
        // the hammer, held over his shoulder or stuck in the floor
        r.push(); r.translate(x + toward * 0.75f, 0.95f, z + 0.15f)
        val ang = if (stuck) toward * 1.25f else toward * (0.35f - lift * 2.6f)
        r.rotZ(-ang)
        r.box(-0.06f, 0f, -0.06f, 0.06f, 1.0f, 0.06f, c(0xFF5A3A22))
        r.emissive = lift > 0.5f
        r.box(-0.32f, 0.95f, -0.2f, 0.32f, 1.32f, 0.2f, if (lift > 0.5f) c(0xFFFFB04A) else c(0xFF4A4A52), if (lift > 0.5f) c(0xFFFFE07A) else c(0xFF5A5A62))
        r.emissive = false
        r.pop()
        if (stuck) for (k in 0..2) { val p = (s.t * 0.8f + k * 0.33f) % 1f; r.ball(x + toward * 1.5f + sin(s.t * 2f + k) * 0.2f, 0.2f + p * 1.2f, z + 0.2f, 0.15f * (1f - p * 0.5f), 0.15f * (1f - p * 0.5f), 0.15f * (1f - p * 0.5f), c(0xFF8A8A8A), 5, 3) }
    }

    private fun thornmother(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val open = f.state == 1
        shadow(r, x, z, 1f, 0.8f)
        r.push(); r.translate(x, 0f, z)
        for (k in 0 until 7) { val a = k * 0.9f; r.push(); r.rotY(a); r.translate(0f, 0.05f, 0f)
            r.box(-0.07f, -0.04f, 0f, 0.07f, 0.08f, 1.5f + sin(s.t + k) * 0.05f, c(0xFF3A2E1E)); r.translate(0f, 0.08f, 0.9f); r.cone(4, 0.05f, 0f, 0.15f, c(0xFFE8E0A8)); r.pop() }
        if (open) {
            for (k in 0 until 6) { val a = k * 2 * PI.toFloat() / 6 + 0.3f; r.push(); r.translate(0f, 0.4f, 0f); r.rotY(a); r.rotX(1.1f + 0.08f * sin(s.t * 2f + k)); r.translate(0f, 0.5f, 0f)
                r.ball(0f, 0f, 0f, 0.32f, 0.55f, 0.08f, if (k % 2 == 0) c(0xFF8A3A6A) else c(0xFF7A2E5E), 6, 3); r.pop() }
            r.emissive = true
            val pul = 1f + 0.06f * sin(s.t * 6f)
            r.ball(0f, 0.6f, 0f, 0.38f * pul, 0.38f * pul, 0.38f * pul, c(0xFFFFB0D0), 8, 4)
            r.ball(0f, 0.6f, 0.15f, 0.2f, 0.2f, 0.25f, c(0xFFFFE9A8), 6, 3)
            r.emissive = false
            r.pop()
            r.glowAt(x, 0.7f, z, 1.4f, c(0xFF4A3A18))
            return
        }
        r.ball(0f, 0.25f, 0f, 0.7f, 0.5f, 0.65f, c(0xFF3E5A32), 8, 3, 0f, 0.5f)
        r.push(); r.translate(0f, 0.25f, 0f); r.cone(8, 0.68f, 0f, 1.45f, c(0xFF4A6A3A)); r.pop()
        for (k in 0 until 12) { val a = k * 2 * PI.toFloat() / 12; val hgt = 0.35f + (k % 3) * 0.32f; val rad = 0.6f * (1f - (hgt - 0.25f) / 1.45f)
            r.push(); r.translate(cos(a) * rad, hgt, sin(a) * rad); r.rotY(-a + PI.toFloat() / 2); r.rotX(PI.toFloat() / 2 - 0.3f); r.cone(4, 0.04f, 0f, 0.16f, c(0xFFE8E0A8)); r.pop() }
        r.emissive = true; for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.18f, 0.85f, 0.42f, 0.05f, 0.05f, 0.02f, c(0xFFB06AFF)); r.emissive = false
        r.pop()
    }

    private fun wolf(r: Raster3D, s: ShrineState, f: Body3, x: Float, z: Float) {
        val dazed = f.state == 3
        val crouch = if (f.state == 1) 1f else 0f
        val lunge = f.state == 2
        val heading = if (lunge && (abs(f.vx) + abs(f.vy) > 0.1f)) atan2(f.vx, f.vy) else atan2(s.hx - x, s.hy - z)
        val body = c(0xFF3A3060)
        val rim = c(0xFF8A6AE0)
        // shadow smoke trailing behind
        val pm = r.mode; r.mode = 1
        for (k in 0 until 6) { val a = s.t * 2f + k
            val bx = x - sin(heading) * (0.8f + k * 0.2f) + sin(a) * 0.1f; val bz = z - cos(heading) * (0.8f + k * 0.2f) + cos(a * 1.3f) * 0.1f
            val rr = 0.4f - k * 0.05f; r.ball(bx, 0.45f + sin(a) * 0.1f, bz, rr, rr, rr, c(0xFF8A80A0), 5, 3) }
        r.mode = pm
        shadow(r, x, z, 1.1f, 0.8f, 0.45f)
        r.push(); r.translate(x, (if (dazed) -0.25f else 0f) - crouch * 0.12f, z); r.rotY(heading)
        if (lunge) r.scale(0.9f, 0.9f, 1.18f)
        if (dazed) r.rotZ(0.25f)
        val gait = if (f.state == 0) s.t * 10f else 0f
        for (leg in 0..3) {
            val sd = if (leg % 2 == 0) -1f else 1f; val lz = if (leg < 2) -0.45f else 0.4f; val ph = leg * 1.9f
            r.push(); r.translate(sd * 0.25f, 0.55f, lz); r.rotX(if (dazed) 1.2f else if (lunge) (if (lz > 0) -0.9f else 0.9f) else sin(gait + ph) * 0.5f)
            r.box(-0.08f, -0.55f, -0.08f, 0.08f, 0f, 0.08f, body); r.pop()
        }
        r.ball(0f, 0.7f, 0f, 0.42f, 0.36f, 0.85f, body, 8, 4)
        for (k in 0 until 5) { r.push(); r.translate(0f, 0.98f + crouch * 0.04f, -0.5f + k * 0.25f); r.rotX(-0.4f); r.cone(4, 0.09f, 0f, 0.3f, c(0xFF3A2E5A)); r.pop() }
        r.push(); r.translate(0f, 0.72f, -0.8f); for (k in 0 until 4) { r.rotX(0.3f + sin(s.t * 2f) * 0.06f); r.cube(0f, 0f, -0.1f, 0.08f - k * 0.012f, 0.08f - k * 0.012f, 0.13f, body); r.translate(0f, 0f, -0.2f) }; r.pop()
        // the head
        r.push(); r.translate(0f, 0.95f - crouch * 0.12f, 0.85f)
        r.ball(0f, 0f, 0f, 0.3f, 0.27f, 0.3f, body, 7, 4)
        r.box(-0.14f, -0.15f, 0.15f, 0.14f, 0.05f, 0.62f, c(0xFF221A36), body)
        for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.15f, 0.2f, -0.06f); r.rotZ(-sd * 0.25f); r.cone(4, 0.08f, 0f, 0.3f, c(0xFF3A2E5A)); r.pop() }
        if (lunge || f.state == 1) { for (k in 0..2) { r.push(); r.translate(-0.08f + k * 0.08f, -0.15f, 0.55f); r.rotX(PI.toFloat()); r.cone(3, 0.025f, 0f, 0.07f, c(0xFFE8E0C8)); r.pop() } }
        if (!dazed) {
            r.emissive = true
            val er = if (f.state == 1) 0.075f else 0.055f
            for (sd in floatArrayOf(-1f, 1f)) { r.ball(sd * 0.13f, 0.06f, 0.25f, er, er * 0.8f, 0.03f, c(0xFFFFB04A), 5, 2); r.cube(sd * 0.13f, 0.06f, 0.28f, er * 0.4f, er * 0.4f, 0.005f, c(0xFFFFF2C0)) }
            r.emissive = false
        } else for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.13f, 0.06f, 0.27f); r.rotZ(0.78f); r.cube(0f, 0f, 0f, 0.06f, 0.012f, 0.01f, c(0xFFFFB04A)); r.rotZ(-1.57f); r.cube(0f, 0f, 0f, 0.06f, 0.012f, 0.01f, c(0xFFFFB04A)); r.pop() }
        r.pop()
        r.pop()
        // the glow of its eyes, and its outline catching the purple
        if (!dazed) r.glowAt(x + sin(heading) * 1.1f, 0.95f, z + cos(heading) * 1.1f, 0.55f, c(0xFF5A2A10))
        r.glowAt(x, 0.8f, z, 1.3f, dim(rim, 0.18f))
        if (dazed) for (k in 0..2) { val sp = s.t * 4f + k * 2.1f; r.sparkAt(x + sin(heading) * 0.9f + cos(sp) * 0.4f, 1.4f, z + cos(heading) * 0.9f + sin(sp) * 0.25f, 0.16f, c(0xFFFFE07A)) }
    }

    /** The goose. It knows what it did. */
    internal fun goose(r: Raster3D, x: Float, z: Float, t: Float, flip: Float, peck: Float) {
        shadow(r, x, z, 0.3f, 0.22f)
        r.push(); r.translate(x, 0f, z); r.rotY(if (flip >= 0f) PI.toFloat() / 2 else -PI.toFloat() / 2); r.scale(CHAR)
        val step = sin(t * 9f) * 0.3f
        for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(sd * 0.06f, 0.13f, 0f); r.rotX(step * sd); r.box(-0.015f, -0.13f, -0.015f, 0.015f, 0f, 0.015f, c(0xFFF08A24)); r.box(-0.03f, -0.13f, -0.01f, 0.03f, -0.115f, 0.06f, c(0xFFF08A24)); r.pop() }
        r.ball(0f, 0.22f, 0f, 0.15f, 0.12f, 0.22f, WHITE, 7, 4)
        r.push(); r.translate(0f, 0.25f, -0.2f); r.rotX(0.5f); r.cone(4, 0.07f, 0f, 0.14f, c(0xFFE6E2DA)); r.pop()
        for (sd in floatArrayOf(-1f, 1f)) r.ball(sd * 0.12f, 0.24f, -0.02f, 0.04f, 0.08f, 0.15f, c(0xFFEDEAE2), 5, 3)
        val bend = (peck * 3f).coerceIn(0f, 1f)
        r.push(); r.translate(0f, 0.3f, 0.14f); r.rotX(0.25f + bend * 1.2f)
        r.box(-0.035f, 0f, -0.035f, 0.035f, 0.22f, 0.035f, WHITE)
        r.translate(0f, 0.25f, 0.02f)
        r.ball(0f, 0f, 0f, 0.065f, 0.06f, 0.075f, WHITE, 6, 3)
        r.push(); r.translate(0f, -0.01f, 0.06f); r.rotX(PI.toFloat() / 2); r.cone(4, 0.03f, 0f, 0.09f, c(0xFFF08A24)); r.pop()
        for (sd in floatArrayOf(-1f, 1f)) r.cube(sd * 0.05f, 0.015f, 0.03f, 0.008f, 0.012f, 0.012f, INK)
        r.pop()
        r.pop()
    }

    // =============================================================== shots, fire, sparks

    private fun effects(r: Raster3D, s: ShrineState) {
        for (mk in s.marks) {
            val x = mk[0]; val z = mk[1]; val rad = mk[2]; val delay = mk[3]; val t = mk[4]; val col = mk[5].toInt()
            val pm = r.mode; r.mode = 2
            if (t < delay) {
                val k = t / delay
                r.disc(x, 0.02f, z, rad * k, rad * k, dim(col, 0.18f + 0.22f * k), 14)
                r.ring(x, 0.025f, z, rad * 0.92f, rad, dim(col, 0.5f + 0.4f * sin(s.t * 20f)), 1f, 18)
                r.mode = pm
            } else {
                r.mode = pm
                val k = ((t - delay) / 0.35f).coerceIn(0f, 1f)
                r.emissive = true
                for (i in 0 until 6) { val a = i * PI.toFloat() / 3; r.push(); r.translate(x + cos(a) * rad * 0.45f, 0f, z + sin(a) * rad * 0.45f); r.rotZ(cos(a) * 0.3f); r.rotX(-sin(a) * 0.3f)
                    r.cone(4, rad * 0.13f, 0f, rad * (0.9f + 0.4f * (i % 2)) * (1f - k * 0.6f), dim(col, 1f - k * 0.7f)); r.pop() }
                r.emissive = false
            }
        }
        for (fl in s.flames) flame(r, s, fl[0], 0f, fl[1], 1.4f * (1f - fl[2] / 1.8f).coerceIn(0.25f, 1f), c(0xFFFF6A2A), c(0xFFFFE07A), fl[0] + fl[1])
        for (o in s.orbs) {
            val col = o[2].toInt()
            r.emissive = true; r.ball(o[0], 0.35f, o[1], 0.13f, 0.13f, 0.13f, mix(col, WHITE, 0.5f), 6, 3); r.emissive = false
            r.glowAt(o[0], 0.35f, o[1], 0.45f, dim(col, 0.5f))
            shadow(r, o[0], o[1], 0.13f, 0.1f, 0.7f)
        }
        for (b in s.bits) {
            val age = b[3]
            val vy0 = b[2] - 12f * age
            val up = maxOf(1.2f, -vy0 * 0.6f)
            val hgt = (0.3f + up * age - 5f * age * age).coerceAtLeast(0.03f)
            val zz = b[1] - vy0 * age - 6f * age * age
            val k = (1f - age / 0.7f).coerceIn(0f, 1f)
            r.emissive = true; r.push(); r.translate(b[0], hgt, zz); r.rotY(age * 9f); r.rotX(age * 7f); r.cube(0f, 0f, 0f, 0.035f * k + 0.01f, 0.035f * k + 0.01f, 0.035f * k + 0.01f, b[4].toInt()); r.pop(); r.emissive = false
        }
        s.boom?.let { bb ->
            r.push(); r.translate(bb[0], 0.35f, bb[1]); r.rotY(s.t * 15.7f)
            r.box(-0.03f, -0.02f, 0f, 0.03f, 0.02f, 0.22f, c(0xFFC8945A)); r.rotY(1.7f); r.box(-0.03f, -0.02f, 0f, 0.03f, 0.02f, 0.22f, c(0xFFB8844A))
            r.pop()
            shadow(r, bb[0], bb[1], 0.15f, 0.1f, 0.7f)
        }
    }
}
