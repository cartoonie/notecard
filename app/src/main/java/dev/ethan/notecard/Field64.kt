package dev.ethan.notecard

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The field above the Shrine: an open valley you run around in, with the camera behind you.
 * Mossback's camp sits in the middle. Dirt paths lead out to the four ways down: the Flooded
 * Caverns in the west cliffs, the Burning Forge in the east, the Overgrown Temple to the south,
 * and the Shrine of Seals on its hill in the north, which opens once the three seals are mended.
 * There are things tucked away (a chest behind the waterfall, a heart on top of the rock stack,
 * a cracked boulder, a ring of glimmers in the north-west wood, a wisp that only comes out at
 * night), and days turn to nights, when worse things are about.
 *
 * Like ShrineWorld, this is pure Kotlin. The game (the Shrine view) feeds it the stick and buttons
 * each frame, and hears back through [FieldHost] when you're hurt, pick something up, talk to
 * Mossback or step into a dungeon.
 */

/** What the field asks of the game around it. */
interface FieldHost {
    fun has(relic: String): Boolean
    /** Take [n] half-hearts. The field has already checked the shield and the moment of safety after a hit. */
    fun hurt(n: Int)
    fun heal(n: Int)
    fun glimmers(n: Int)
    /** A heart container: one more heart for the run. */
    fun moreHeart()
    fun say(text: String)
    fun talk()
    /** Walked into dungeon [k] (0 caverns, 1 forge, 2 temple, 3 the Shrine), and it's open. */
    fun enter(k: Int)
    /** 0 swish, 1 hit, 2 ouch, 3 glimmer, 4 heart, 5 chest, 6 crunch, 7 block, 8 boom, 9 jump, 10 thud */
    fun sound(id: Int, vol: Float)
    fun rumble(ms: Int, amp: Float)
}

class Field64(seed: Long = 7L) {
    companion object {
        const val SIZE = 96
        val SITE_NAMES = arrayOf("The Flooded Caverns", "The Burning Forge", "The Overgrown Temple", "The Shrine of Seals")
        /** Where each dungeon's door is, and which way it faces (the way you walk out). */
        val DOORS = arrayOf(floatArrayOf(14.6f, 46f, 1f, 0f), floatArrayOf(81.2f, 44f, -1f, 0f), floatArrayOf(48f, 82.4f, 0f, -1f), floatArrayOf(48f, 14.2f, 0f, 1f))
        const val CAMP_X = 48f
        const val CAMP_Z = 52f
        private val FIRE = floatArrayOf(48f, 52f)
        private val MOSS = floatArrayOf(45.6f, 50.4f)
        private val PATHS = arrayOf(
            floatArrayOf(48f, 52f, 36f, 54f, 26f, 49f, 14.6f, 46f),
            floatArrayOf(48f, 52f, 60f, 47f, 70f, 42f, 81.2f, 44f),
            floatArrayOf(48f, 52f, 52f, 63f, 46f, 73f, 48f, 82.4f),
            floatArrayOf(48f, 52f, 45f, 40f, 50f, 27f, 48f, 14.2f))
        private fun c(v: Long) = v.toInt()
    }

    // =============================================================== input, set by the game each frame
    /** The stick: x right, y down, each -1..1. */
    var moveX = 0f; var moveY = 0f
    /** Camera turn to apply (radians), added up by the game and cleared here. */
    var lookX = 0f; var lookY = 0f
    var jumpPressed = false; var itemPressed = false; var recenter = false
    var swordHeld = false; var shieldHeld = false

    // =============================================================== the wanderer
    var px = CAMP_X + 1.5f; var py = 0f; var pz = CAMP_Z + 3.5f
    private var vx = 0f; private var vy = 0f; private var vz = 0f
    var fx = 0f; var fz = -1f
    private var grounded = true
    private var rollT = 0f
    var inv = 0f; private set
    var swing = -1f; private set
    var spin = -1f; private set
    private var holdT = -1f
    private var lastSword = false
    var guarding = false; private set
    private var blockFlash = 0f
    var speedFrac = 0f; private set

    // =============================================================== camera
    var camYaw = 0f; private set
    private var camPitch = 0.36f
    private val camDist = 4.7f
    private var lookIdle = 9f
    var camX = 0f; private set
    var camY = 0f; private set
    var camZ = 0f; private set
    /** Where the camera looks: you, normally; Mossback's cart while you're shopping. */
    private var atX = 0f; private var atY = 0f; private var atZ = 0f
    /** While on, the camera moves in to Mossback's cart. */
    var shopCam = false

    // =============================================================== the world
    /** How far through the day: 0 dawn, 0.25 noon, 0.5 dusk, 0.75 midnight. */
    var day = 0.08f
    var t = 0f; private set
    /** The next dungeon to go down (0..3); the ones before it are mended. */
    var chapter = 0
    val isNight get() = day > 0.56f && day < 0.96f
    /** What the jump button would do here instead of jumping ("Talk", "Open", "Enter", "Read"), or null. */
    var prompt: String? = null; private set
    /** The name of the place you're in, and how long since it changed (for the name popping up). */
    var area = "Mossback's Camp"; private set
    var areaT = 0f; private set

    private val rnd = java.util.Random(seed)
    private val n = SIZE + 1
    private val hgt = FloatArray(n * n)
    private val tintG = IntArray(n * n)
    private val pathW = FloatArray(n * n)
    private val nrm = FloatArray(n * n * 3)

    private class Tree(val x: Float, val z: Float, val s: Float, val kind: Int)
    /** A rock you can climb onto: [top] is the height of its top in the world. */
    private class Rock(val x: Float, val z: Float, val r: Float, val top: Float, val tint: Int)
    private fun rock(x: Float, z: Float, r: Float, high: Float, tint: Int) = Rock(x, z, r, terrain(x, z) + high, tint)
    private class Chest(val x: Float, val z: Float, val yaw: Float, val gift: Int, val amount: Int) { var open = false }
    private class Pick(val kind: Int, var x: Float, var y: Float, var z: Float, val float: Boolean) { var t = 0f; var gone = false }
    private class Sign(val x: Float, val z: Float, val yaw: Float, val text: String)
    private class Bush(val x: Float, val z: Float) { var cut = 0f }
    class Foe(val b: Body3, var hp: Int, val home: Pair<Float, Float>) {
        var y = 0f; var cool = 0f; var kx = 0f; var kz = 0f; var think = 0f; var dirX = 0f; var dirZ = 0f; var dead = false
    }
    private class Orb(var x: Float, var y: Float, var z: Float, val vx: Float, val vz: Float) { var t = 0f }
    private class Bit(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int) { var age = 0f }

    private val trees = ArrayList<Tree>()
    private val rocks = ArrayList<Rock>()
    private val chests = ArrayList<Chest>()
    private val picks = ArrayList<Pick>()
    private val signs = ArrayList<Sign>()
    private val bushes = ArrayList<Bush>()
    val foes = ArrayList<Foe>()
    private val orbs = ArrayList<Orb>()
    private val bits = ArrayList<Bit>()
    private var boulder = true
    private var heartTaken = false
    private var heartY = 2.6f
    private var wispTaken = false
    private var boom: FloatArray? = null
    private val boomHit = HashSet<Foe>()
    private var spawnT = 2f
    private var gooseX = 0f; private var gooseZ = 0f

    init {
        build()
        place()
    }

    // =============================================================== making the valley

    private fun smooth(e0: Float, e1: Float, x: Float): Float { val k = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f); return k * k * (3 - 2 * k) }
    private fun segDist(x: Float, z: Float, ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = bx - ax; val dz = bz - az; val l2 = dx * dx + dz * dz
        val k = if (l2 < 1e-6f) 0f else (((x - ax) * dx + (z - az) * dz) / l2).coerceIn(0f, 1f)
        return hypot(x - (ax + dx * k), z - (az + dz * k))
    }
    private fun pathDist(x: Float, z: Float): Float {
        var best = 99f
        for (p in PATHS) for (i in 0 until p.size / 2 - 1) best = min(best, segDist(x, z, p[i * 2], p[i * 2 + 1], p[i * 2 + 2], p[i * 2 + 3]))
        return best
    }

    private fun build() {
        for (j in 0 until n) for (i in 0 until n) {
            val x = i.toFloat(); val z = j.toFloat()
            var h = 0.9f * sin(x * 0.13f + 1.3f) * cos(z * 0.11f - 0.4f) + 0.5f * sin(x * 0.27f + z * 0.19f) + 0.3f * sin(z * 0.31f - x * 0.07f) + 0.15f * sin(x * 0.7f) * sin(z * 0.63f)
            h += 0.6f
            val pd = pathDist(x, z)
            var flat = smooth(1.8f, 4.5f, pd)
            flat = min(flat, smooth(5f, 9f, hypot(x - CAMP_X, z - CAMP_Z)))
            for (d in DOORS) flat = min(flat, smooth(3f, 8f, hypot(x - d[0], z - d[1])))
            h *= flat
            // the Shrine's hill
            h += 2.2f * (1f - smooth(5f, 11f, hypot(x - 48f, z - 9f)))
            // the pond under the waterfall
            val pond = 1f - smooth(3.2f, 6f, hypot(x - 19f, z - 57f) * 1f)
            h -= 1.5f * pond
            // cliffs round the edge
            val edge = max(abs(x - 48f), abs(z - 48f))
            if (edge > 40f) h += (edge - 40f) * (edge - 40f) * 0.55f
            // the west cliff behind the caverns
            if (x < 9.5f) h += (9.5f - x) * 1.6f * (1f - smooth(10f, 16f, abs(z - 47f) - 8f))
            hgt[j * n + i] = h
            pathW[j * n + i] = 1f - smooth(1.1f, 2.5f, pd)
        }
        // colours: grass by region, dirt on the paths, sand by the pond, rock on steep ground, ash by the forge
        for (j in 0 until n) for (i in 0 until n) {
            val x = i.toFloat(); val z = j.toFloat()
            val west = 1f - smooth(20f, 40f, x); val east = smooth(56f, 76f, x); val south = smooth(60f, 80f, z)
            var g = c(0xFF7FB45A)
            g = mixc(g, c(0xFF5AA06A), west * 0.7f)
            g = mixc(g, c(0xFFA0A05A), east * 0.7f)
            g = mixc(g, c(0xFF4E8A42), south * 0.6f)
            val slope = abs(h(i + 1, j) - h(i - 1, j)) + abs(h(i, j + 1) - h(i, j - 1))
            g = mixc(g, c(0xFF8A8478), smooth(0.9f, 1.8f, slope))
            g = mixc(g, c(0xFF6A5A52), smooth(4f, 0f, hypot(x - 81f, z - 44f) - 4f) * 0.8f)
            g = mixc(g, c(0xFFC8B888), smooth(1f, -0.6f, hgt[j * n + i]) * (1f - smooth(5.5f, 7.5f, hypot(x - 19f, z - 57f))))
            g = mixc(g, c(0xFFA88A5E), pathW[j * n + i] * 0.9f)
            g = mixc(g, c(0xFFB09A70), 1f - smooth(3f, 6f, hypot(x - CAMP_X, z - CAMP_Z)))
            val nse = hash(i, j)
            tintG[j * n + i] = dimc(g, 0.92f + nse * 0.16f)
            // the ground's slope here, for smooth light across the hills
            val ddx = h(i + 1, j) - h(i - 1, j); val ddz = h(i, j + 1) - h(i, j - 1)
            val l = sqrt(ddx * ddx + 4f + ddz * ddz)
            nrm[(j * n + i) * 3] = -ddx / l; nrm[(j * n + i) * 3 + 1] = 2f / l; nrm[(j * n + i) * 3 + 2] = -ddz / l
        }
    }
    private fun h(i: Int, j: Int) = hgt[j.coerceIn(0, n - 1) * n + i.coerceIn(0, n - 1)]
    private fun hash(a: Int, b: Int): Float { var x = a * 73856093 xor b * 19349663; x = x xor (x ushr 13); x *= 0x5bd1e995; x = x xor (x ushr 15); return (x and 0xFFFFFF) / 16777216f }

    /** The height of the ground itself at (x, z). */
    fun terrain(x: Float, z: Float): Float {
        val cx = x.coerceIn(0f, SIZE - 0.001f); val cz = z.coerceIn(0f, SIZE - 0.001f)
        val i = cx.toInt(); val j = cz.toInt(); val a = cx - i; val b = cz - j
        val h00 = hgt[j * n + i]; val h10 = hgt[j * n + i + 1]; val h01 = hgt[(j + 1) * n + i]; val h11 = hgt[(j + 1) * n + i + 1]
        return h00 + (h10 - h00) * a + (h01 - h00) * b + (h00 - h10 - h01 + h11) * a * b
    }

    private fun mixc(a: Int, b: Int, f: Float): Int {
        val k = f.coerceIn(0f, 1f)
        fun ch(s: Int) = (((a shr s) and 0xff) + ((((b shr s) and 0xff) - ((a shr s) and 0xff)) * k)).toInt() and 0xff
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    private fun dimc(a: Int, k: Float): Int {
        fun ch(s: Int) = (((a shr s) and 0xff) * k).toInt().coerceIn(0, 255)
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Where trees, rocks and secrets go. Same valley every run; the creatures are what change. */
    private fun place() {
        val r = java.util.Random(31337L)
        fun clear(x: Float, z: Float, room: Float): Boolean {
            if (pathDist(x, z) < 3.2f + room) return false
            if (hypot(x - CAMP_X, z - CAMP_Z) < 10f + room) return false
            for (d in DOORS) if (hypot(x - d[0], z - d[1]) < 9f + room) return false
            if (hypot(x - 19f, z - 57f) < 7f + room) return false
            if (hypot(x - 48f, z - 10f) < 10f) return false
            if (x < 13f && abs(z - 47f) < 12f) return false
            return true
        }
        var tries = 0
        while (trees.size < 95 && tries < 4000) {
            tries++
            val x = 5f + r.nextFloat() * 86f; val z = 5f + r.nextFloat() * 86f
            if (!clear(x, z, 0f)) continue
            if (trees.any { hypot(it.x - x, it.z - z) < 2.6f }) continue
            val south = z > 62f; val east = x > 64f
            trees.add(Tree(x, z, 0.85f + r.nextFloat() * 0.5f, if (east) 2 else if (south || r.nextFloat() < 0.35f) 1 else 0))
        }
        // the north-west wood is thick, with a ring of glimmers in a clearing
        for (k in 0 until 14) { val a = k * 0.45f; val rr = 5.5f + (k % 3) * 1.6f; trees.add(Tree(20f + cos(a) * rr, 20f + sin(a) * rr, 1.1f, 1)) }
        for (k in 0 until 8) { val a = k * PI.toFloat() / 4; picks.add(Pick(1, 20f + cos(a) * 1.6f, 0.6f, 20f + sin(a) * 1.6f, true)) }
        tries = 0
        while (rocks.size < 26 && tries < 3000) {
            tries++
            val x = 6f + r.nextFloat() * 84f; val z = 6f + r.nextFloat() * 84f
            if (!clear(x, z, -1.5f)) continue
            if (trees.any { hypot(it.x - x, it.z - z) < 1.8f } || rocks.any { hypot(it.x - x, it.z - z) < 3f }) continue
            val rad = 0.5f + r.nextFloat() * 0.7f
            rocks.add(rock(x, z, rad, rad * 1.1f, if (x > 64f) c(0xFF8A7A6E) else c(0xFF9A9A92)))
        }
        // the rock stack in the north-east, with a heart on top
        val base = terrain(70f, 22f)
        rocks.add(Rock(70f, 22f, 1.4f, base + 0.65f, c(0xFF9A9A92)))
        rocks.add(Rock(71.2f, 20.6f, 1.0f, base + 1.35f, c(0xFF8E8E86)))
        rocks.add(Rock(72.4f, 19.4f, 0.8f, base + 2.05f, c(0xFF9A9A92)))
        heartY = base + 2.65f
        // the cracked boulder's hollow, south-east
        for ((dx, dz) in listOf(-2.2f to -0.6f, 2.2f to -0.6f, -1.6f to -2.2f, 1.6f to -2.2f, 0f to -2.8f)) rocks.add(rock(72f + dx, 74f + dz, 1.5f, 2.6f, c(0xFF8A847A)))
        chests.add(Chest(72f, 72.6f, 0f, 1, 40))
        // behind the waterfall
        chests.add(Chest(10.8f, 55.2f, PI.toFloat() / 2, 1, 25))
        for (k in 0 until 26) {
            val x = 8f + r.nextFloat() * 80f; val z = 8f + r.nextFloat() * 80f
            if (clear(x, z, -2f) && trees.none { hypot(it.x - x, it.z - z) < 1.5f }) bushes.add(Bush(x, z))
        }
        for (k in 0 until 6) { val a = k * 1.05f; bushes.add(Bush(CAMP_X + cos(a) * 8.5f, CAMP_Z + sin(a) * 7.5f)) }
        signs.add(Sign(43f, 54.5f, 0.5f, "West: ${SITE_NAMES[0]}. Mind the water."))
        signs.add(Sign(53f, 49.5f, -2.3f, "East: ${SITE_NAMES[1]}. Hot underfoot."))
        signs.add(Sign(51f, 57f, 0.2f, "South: ${SITE_NAMES[2]}. Watch for thorns."))
        signs.add(Sign(46.5f, 46f, -3.0f, "North: ${SITE_NAMES[3]}. Three seals keep it shut."))
    }

    // =============================================================== the ground you stand on

    /** The highest thing under (x, z) you could stand on from feet height [feet]: the ground, or the top of a rock. */
    private fun ground(x: Float, z: Float, feet: Float): Float {
        var g = terrain(x, z)
        for (rk in rocks) if (abs(rk.x - x) < rk.r + 0.3f && abs(rk.z - z) < rk.r + 0.3f && hypot(rk.x - x, rk.z - z) < rk.r * 0.85f && feet >= rk.top - 0.55f) g = max(g, rk.top)
        return g
    }

    /** Pushes (x, z) out of anything solid at feet height [feet]. */
    private fun solidPush(x0: Float, z0: Float, feet: Float, rad: Float): FloatArray {
        var x = x0; var z = z0
        fun circle(cx: Float, cz: Float, r: Float) {
            val dx = x - cx; val dz = z - cz; val d = hypot(dx, dz)
            if (d < r + rad && d > 1e-4f) { x = cx + dx / d * (r + rad); z = cz + dz / d * (r + rad) }
        }
        for (tr in trees) if (abs(tr.x - x) < 2f && abs(tr.z - z) < 2f) circle(tr.x, tr.z, 0.32f * tr.s)
        for (rk in rocks) if (abs(rk.x - x) < 3f && abs(rk.z - z) < 3f && feet < rk.top - 0.05f) circle(rk.x, rk.z, rk.r * 0.85f)
        if (boulder) circle(72f, 74.6f, 1.1f)
        for (ch in chests) circle(ch.x, ch.z, 0.45f)
        for (s in signs) circle(s.x, s.z, 0.2f)
        circle(FIRE[0], FIRE[1], 0.7f); circle(MOSS[0], MOSS[1], 0.7f); circle(45f, 48.6f, 1.1f); circle(51.6f, 49f, 1.1f)
        // the buildings: rough walls round each, with a gap at the door
        landmarkWalls { cx, cz, r -> circle(cx, cz, r) }
        // the west cliff's face, with the cave mouth and the hollow behind the waterfall cut into it
        if (z > 33f && z < 61f) {
            val inMouth = z > 44.5f && z < 47.5f; val inHollow = z > 53.7f && z < 56.3f
            val face = if (inMouth) 12.6f else if (inHollow) 10.2f else 13.3f
            if (x < face + rad) x = face + rad
        }
        x = x.coerceIn(5f, SIZE - 5f); z = z.coerceIn(5f, SIZE - 5f)
        out2[0] = x; out2[1] = z
        return out2
    }
    private val out2 = FloatArray(2)

    /** The solid parts of the four ways down and the waterfall cliff, as circles. */
    private inline fun landmarkWalls(f: (Float, Float, Float) -> Unit) {
        // the forge: towers and a wall either side of the gate
        f(84f, 40f, 2.1f); f(84f, 48f, 2.1f); f(83.4f, 42.3f, 0.9f); f(83.4f, 45.7f, 0.9f); f(87f, 44f, 2.2f)
        // the temple: pillars and the back wall
        for (k in -1..1) f(48f + k * 3.2f, 87.5f, 1.4f)
        f(46.4f, 83.4f, 0.55f); f(49.6f, 83.4f, 0.55f); f(43.5f, 85f, 0.6f); f(52.5f, 85f, 0.6f)
        // the Shrine: the steps up and its great door
        f(44.6f, 12.4f, 1.6f); f(51.4f, 12.4f, 1.6f); f(48f, 10f, 2.6f)
        // the cave mouth's sides
        f(13.6f, 43.6f, 1.2f); f(13.6f, 48.4f, 1.2f)
    }

    // =============================================================== a frame

    fun update(dt0: Float, host: FieldHost) {
        val dt = dt0.coerceAtMost(0.05f)
        t += dt
        day = (day + dt / 480f) % 1f
        areaT += dt
        if (inv > 0f) inv -= dt
        if (blockFlash > 0f) blockFlash -= dt
        lookIdle += dt
        moveHero(dt, host)
        camera(dt)
        sword(dt, host)
        items(dt, host)
        creatures(dt, host)
        pickups(dt, host)
        places(host)
        for (b in bits) { b.age += dt; b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt; b.vy -= 12f * dt }
        bits.removeAll { it.age > 0.8f }
        for (b in bushes) if (b.cut > 0f) { b.cut += dt; if (b.cut > 40f) b.cut = 0f }
        // the goose trots after you, if it came
        if (host.has("goose")) {
            val dx = px - 1.2f * fx - gooseX; val dz = pz - 1.2f * fz - gooseZ; val d = hypot(dx, dz)
            if (d > 8f) { gooseX = px; gooseZ = pz + 1f } else if (d > 0.6f) { gooseX += dx / d * min(d * 3f, 5f) * dt; gooseZ += dz / d * min(d * 3f, 5f) * dt }
        }
    }

    private fun moveHero(dt: Float, host: FieldHost) {
        // the stick moves you relative to where the camera looks
        var ffx = px - camX; var ffz = pz - camZ
        val fl = hypot(ffx, ffz).coerceAtLeast(1e-4f); ffx /= fl; ffz /= fl
        val rgx = -ffz; val rgz = ffx
        val mag = hypot(moveX, moveY).coerceAtMost(1f)
        var mx = rgx * moveX - ffx * moveY; var mz = rgz * moveX - ffz * moveY
        val ml = hypot(mx, mz); if (ml > 1e-4f) { mx /= ml; mz /= ml }
        guarding = shieldHeld && host.has("shield") && rollT <= 0f && grounded
        val boots = host.has("boots")
        val speed = (if (guarding) 1.7f else if (boots) 5.6f else 4.6f) * mag
        speedFrac = if (rollT > 0f) 1f else speed / 5.6f
        // the jump button: talk, open, read, enter, or jump and roll
        if (jumpPressed) {
            jumpPressed = false
            if (!interact(host) && grounded && rollT <= 0f) {
                if (mag > 0.5f && !guarding) { rollT = 0.45f; inv = max(inv, 0.3f); host.sound(10, 0.4f); host.rumble(25, 0.3f) }
                else { vy = 7.2f; grounded = false; host.sound(9, 0.4f) }
            }
        }
        if (rollT > 0f) {
            rollT -= dt
            vx = fx * 9f; vz = fz * 9f
        } else {
            val acc = if (grounded) 14f else 5f
            val k = min(1f, acc * dt)
            vx += (mx * speed - vx) * k; vz += (mz * speed - vz) * k
            if (mag > 0.15f && !guarding) {
                // turn towards where you're heading, quickly but not instantly
                val tf = min(1f, 14f * dt)
                fx += (mx - fx) * tf; fz += (mz - fz) * tf
                val l = hypot(fx, fz).coerceAtLeast(1e-4f); fx /= l; fz /= l
            }
        }
        if (swing >= 0f || spin >= 0f) { vx *= 0.5f; vz *= 0.5f }
        // gravity
        vy -= 21f * dt
        var ny = py + vy * dt
        // move across, one way at a time so you slide along walls
        var nx = px + vx * dt; var nz = pz + vz * dt
        val cur = ground(px, pz, py)
        fun blocked(x: Float, z: Float): Boolean {
            val g = ground(x, z, py)
            if (g > py + 0.6f && g > cur + 0.6f) return true
            if (terrain(x, z) < -0.45f && g < -0.3f) return true
            return false
        }
        if (blocked(nx, pz)) nx = px
        if (blocked(nx, nz)) nz = pz
        val pushed = solidPush(nx, nz, py, 0.3f)
        nx = pushed[0]; nz = pushed[1]
        val g = ground(nx, nz, max(py, ny))
        if (ny <= g) {
            if (!grounded && vy < -9f) { host.sound(10, 0.3f); host.rumble(20, 0.2f) }
            ny = g; vy = 0f; grounded = true
        } else if (grounded && vy <= 0f && ny - g < 0.45f) { ny = g; vy = 0f } // down a slope
        else grounded = false
        px = nx; pz = nz; py = ny
    }

    private fun interact(host: FieldHost): Boolean {
        when (val target = nearest()) {
            null -> return false
            is Chest -> {
                target.open = true; host.sound(5, 0.7f); host.rumble(40, 0.4f)
                host.glimmers(target.amount)
                host.say("Inside: ${target.amount} glimmers.")
                for (k in 0 until 10) bits.add(Bit(target.x, terrain(target.x, target.z) + 0.6f, target.z, (rnd.nextFloat() - 0.5f) * 3f, 3f + rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 3f, c(0xFF5FD38A)))
            }
            is Sign -> host.say(target.text)
            "moss" -> host.talk()
            is Int -> tryDoor(target, host)
        }
        return true
    }

    /** What the jump button would act on right now, if anything. */
    private fun nearest(): Any? {
        if (hypot(px - MOSS[0], pz - MOSS[1]) < 2.1f) return "moss"
        for (ch in chests) if (!ch.open && hypot(px - ch.x, pz - ch.z) < 1.5f && !(ch === chests[0] && boulder)) return ch
        for (s in signs) if (hypot(px - s.x, pz - s.z) < 1.4f) return s
        for ((k, d) in DOORS.withIndex()) if (hypot(px - d[0], pz - d[1]) < 2.2f) return k
        return null
    }

    private fun tryDoor(k: Int, host: FieldHost) {
        when {
            k == chapter -> host.enter(k)
            k < chapter -> host.say("${SITE_NAMES[k]} is quiet now. Its seal holds.")
            k == 3 -> host.say("The great door won't move. ${3 - min(3, chapter)} of its seals are still dark.")
            else -> host.say("Something holds this door shut from the inside. Not yet.")
        }
    }

    /** Keeps the camera and the fire moving while the game is in a menu or a story beat. */
    fun idle(dt0: Float) { val dt = dt0.coerceAtMost(0.05f); t += dt; camera(dt) }

    /** For the title screen: the camera drifts slowly round the valley at [time] seconds, looking in towards the Shrine. */
    fun flyover(time: Float) {
        t = time
        val a = time * 0.05f + 1.2f
        camX = 48f + cos(a) * 22f; camZ = 50f + sin(a) * 20f
        camY = max(terrain(camX, camZ), 0f) + 4.2f
        // look across the valley towards the Shrine's hill, nearly level, so the sky shows
        atX = 48f + cos(a + 0.5f) * 4f; atZ = 16f + sin(a + 0.5f) * 3f; atY = terrain(atX, atZ) + 3.5f
        px = atX; pz = atZ; py = atY
    }

    private fun camera(dt: Float) {
        if (shopCam) {
            // in close to the cart, from the fire's side
            val gy = terrain(45f, 48.6f)
            val k = min(1f, 4f * dt)
            camX += (45.2f - camX) * k; camZ += (51.9f - camZ) * k; camY += (gy + 1.75f - camY) * k
            atX += (45f - atX) * k; atY += (gy + 1.05f - atY) * k; atZ += (48.6f - atZ) * k
            return
        }
        // the camera trails behind on a lead: it keeps its distance and swings round as you turn
        var dx = camX - px; var dz = camZ - pz
        if (hypot(dx, dz) < 0.01f) { dx = -fx; dz = -fz }
        camYaw = atan2(dx, dz)
        if (abs(lookX) > 1e-4f || abs(lookY) > 1e-4f) lookIdle = 0f
        camYaw += lookX
        camPitch = (camPitch + lookY).coerceIn(0.05f, 1.05f)
        lookX = 0f; lookY = 0f
        if (recenter) {
            val want = atan2(-fx, -fz)
            var d = want - camYaw; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat()
            camYaw += d * min(1f, 10f * dt)
            if (abs(d) < 0.02f) recenter = false
        } else if (lookIdle > 1.2f && speedFrac > 0.2f) {
            // and drifts round behind you as you run, the way the old games did
            val want = atan2(-fx, -fz)
            var d = want - camYaw; while (d > PI) d -= 2 * PI.toFloat(); while (d < -PI) d += 2 * PI.toFloat()
            if (abs(d) < 2.4f) camYaw += d * min(1f, 0.9f * speedFrac * dt)
        }
        val flat = camDist * cos(camPitch)
        camX = px + sin(camYaw) * flat; camZ = pz + cos(camYaw) * flat
        var cy = py + 1.1f + camDist * sin(camPitch)
        val under = terrain(camX, camZ) + 0.6f
        if (cy < under) cy = under
        camY += (cy - camY) * min(1f, 10f * dt).let { if (abs(cy - camY) > 3f) 1f else it }
        atX = px; atY = py + 0.95f; atZ = pz
    }

    private fun power(host: FieldHost) = 1 + (if (host.has("whet")) 1 else 0) + (if (host.has("sword")) 1 else 0)
    private fun reach(host: FieldHost) = 1.5f + (if (host.has("wide")) 0.4f else 0f) + (if (host.has("sword")) 0.2f else 0f)
    fun swingTime(host: FieldHost) = if (host.has("swift")) 0.14f else 0.24f

    private fun sword(dt: Float, host: FieldHost) {
        if (swing >= 0f) { swing += dt; if (swing > swingTime(host)) swing = -1f }
        if (spin >= 0f) { spin += dt; if (spin > 0.45f) spin = -1f }
        val pressed = swordHeld && !lastSword; val released = !swordHeld && lastSword
        lastSword = swordHeld
        if (rollT > 0f) { holdT = -1f; return }
        // tap: swing straight away; keep holding: charge a spin, let go to spin
        if (pressed && swing < 0f && spin < 0f) {
            swing = 0f; holdT = 0f; host.sound(0, 0.6f)
            hit(reach(host), true, power(host), host)
        }
        if (swordHeld && holdT >= 0f) holdT += dt
        if (released) {
            if (holdT > 0.6f && spin < 0f) {
                spin = 0f; host.sound(0, 0.8f); host.rumble(30, 0.35f)
                hit(reach(host) + 0.5f, false, power(host), host)
            }
            holdT = -1f
        }
    }
    val charging get() = holdT > 0.6f

    private fun hit(range: Float, arc: Boolean, pw: Int, host: FieldHost) {
        fun inArc(x: Float, z: Float, extra: Float): Boolean {
            val dx = x - px; val dz = z - pz; val d = hypot(dx, dz)
            if (d > range + extra) return false
            if (!arc || d < 0.4f) return true
            return (dx * fx + dz * fz) / d > (if (host.has("wide")) -0.2f else 0.2f)
        }
        for (f in foes) if (!f.dead && abs(f.y - py) < 1.6f && inArc(f.b.x, f.b.y, 0.3f)) strike(f, pw, host)
        for (b in bushes) if (b.cut == 0f && inArc(b.x, b.z, 0f)) {
            b.cut = 0.01f; host.sound(6, 0.4f)
            val gy = terrain(b.x, b.z)
            repeat(8) { bits.add(Bit(b.x, gy + 0.4f, b.z, (rnd.nextFloat() - 0.5f) * 4f, 2f + rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 4f, if (it % 2 == 0) c(0xFF4E8A42) else c(0xFF6AA85A))) }
            val q = rnd.nextFloat()
            if (q < 0.12f) picks.add(Pick(0, b.x, gy + 0.3f, b.z, false)) else if (q < 0.5f) picks.add(Pick(1, b.x, gy + 0.3f, b.z, false))
        }
        if (boulder && hypot(px - 72f, pz - 74.6f) < range + 1.2f) {
            if (!arc) breakBoulder(host)
            else { host.sound(7, 0.5f); host.say("It's cracked right through. A spin might do it.") }
        }
        for (o in orbs) if (inArc(o.x, o.z, 0f)) o.t = 99f
    }

    private fun breakBoulder(host: FieldHost) {
        boulder = false; host.sound(8, 0.7f); host.rumble(120, 0.8f)
        val gy = terrain(72f, 74.6f)
        repeat(18) { bits.add(Bit(72f, gy + 0.8f, 74.6f, (rnd.nextFloat() - 0.5f) * 6f, 2f + rnd.nextFloat() * 5f, (rnd.nextFloat() - 0.5f) * 6f, c(0xFF9A948A))) }
        host.say("The boulder splits apart. There's a hollow behind it.")
    }

    private fun strike(f: Foe, pw: Int, host: FieldHost) {
        if (f.b.flash > 0f) return
        f.hp -= pw; f.b.flash = 0.25f
        val dx = f.b.x - px; val dz = f.b.y - pz; val d = hypot(dx, dz).coerceAtLeast(0.1f)
        f.kx = dx / d * 7f; f.kz = dz / d * 7f
        if (host.has("frost")) f.b.slow = 2f
        host.sound(1, 0.6f); host.rumble(30, 0.35f)
        if (f.hp <= 0) {
            f.dead = true
            repeat(10) { bits.add(Bit(f.b.x, f.y + 0.4f, f.b.y, (rnd.nextFloat() - 0.5f) * 5f, 2f + rnd.nextFloat() * 4f, (rnd.nextFloat() - 0.5f) * 5f, c(0xFFE8E0C8))) }
            val q = rnd.nextFloat(); val heart = if (host.has("clover")) 0.3f else 0.15f
            if (q < heart) picks.add(Pick(0, f.b.x, f.y + 0.3f, f.b.y, false)) else if (q < 0.7f) picks.add(Pick(1, f.b.x, f.y + 0.3f, f.b.y, false))
        }
    }

    private fun hurt(n: Int, fromX: Float, fromZ: Float, host: FieldHost) {
        if (inv > 0f) return
        val dx = px - fromX; val dz = pz - fromZ; val d = hypot(dx, dz).coerceAtLeast(0.1f)
        if (guarding && (-dx * fx - dz * fz) / d > 0.2f) {
            // caught on the pot lid
            blockFlash = 0.3f; inv = 0.35f; vx = dx / d * 4f; vz = dz / d * 4f
            host.sound(7, 0.6f); host.rumble(45, 0.5f)
            return
        }
        inv = 1.2f; vx = dx / d * 7f; vz = dz / d * 7f; vy = 3f; grounded = false
        host.sound(2, 0.7f); host.rumble(140, 0.9f)
        host.hurt(n)
    }

    private fun items(dt: Float, host: FieldHost) {
        if (itemPressed) {
            itemPressed = false
            when {
                host.has("boomerang") -> if (boom == null) { boom = floatArrayOf(px, py + 0.6f, pz, fx * 10f, fz * 10f, 0f); boomHit.clear(); host.sound(0, 0.5f) }
                else -> host.say(if (host.has("lantern")) "Your lantern's already lit. Nothing else to use yet: Mossback's cart sells a boomerang." else "You've no item yet. Mossback's cart sells a boomerang.")
            }
        }
        boom?.let { b ->
            b[5] += dt
            if (b[5] < 0.45f) { b[0] += b[3] * dt; b[2] += b[4] * dt }
            else {
                val dx = px - b[0]; val dz = pz - b[2]; val d = hypot(dx, dz)
                if (d < 0.6f) { boom = null; return }
                b[0] += dx / d * 12f * dt; b[2] += dz / d * 12f * dt
            }
            b[1] = max(b[1], terrain(b[0], b[2]) + 0.5f)
            for (f in foes) if (!f.dead && f !in boomHit && hypot(f.b.x - b[0], f.b.y - b[2]) < 0.8f) { boomHit.add(f); strike(f, 1, host); f.b.slow = max(f.b.slow, 1.2f) }
            for (p in picks) if (!p.gone && hypot(p.x - b[0], p.z - b[2]) < 0.8f) { p.x = px; p.z = pz }
            if (b[5] > 3f) boom = null
        }
    }

    // =============================================================== creatures

    private fun regionKinds(x: Float, z: Float, night: Boolean): IntArray = when {
        night -> intArrayOf(3, 1, 2, 3, 1)
        x < 34f -> intArrayOf(0, 5, 0)
        x > 62f -> intArrayOf(6, 2, 0)
        z > 62f -> intArrayOf(7, 0, 5)
        z < 34f -> intArrayOf(2, 1, 0)
        else -> intArrayOf(0, 5, 7)
    }

    private fun creatures(dt: Float, host: FieldHost) {
        val night = isNight
        spawnT -= dt
        val want = if (night) 9 else 6
        if (spawnT <= 0f && foes.count { !it.dead } < want) {
            spawnT = 1.6f
            val a = rnd.nextFloat() * 2 * PI.toFloat(); val d = 13f + rnd.nextFloat() * 8f
            val x = px + cos(a) * d; val z = pz + sin(a) * d
            val ok = x in 7f..89f && z in 7f..89f && hypot(x - CAMP_X, z - CAMP_Z) > 11f && DOORS.none { hypot(x - it[0], z - it[1]) < 7f } && terrain(x, z) > -0.3f && terrain(x, z) < 3f
            if (ok) {
                val ks = regionKinds(x, z, night)
                val k = ks[rnd.nextInt(ks.size)]
                val b = Body3().apply { kind = k; this.x = x; y = z; t = rnd.nextFloat() * 5f; hp = 1; maxHp = 1 }
                val hp = when (k) { 2 -> 4; 6, 3 -> 3; 7 -> 3; else -> 2 } + if (night) 1 else 0
                foes.add(Foe(b, hp, x to z).also { it.y = terrain(x, z) })
            }
        }
        val it = foes.iterator()
        while (it.hasNext()) {
            val f = it.next(); val b = f.b
            if (f.dead || hypot(b.x - px, b.y - pz) > 32f || (b.kind == 3 && !night && rnd.nextFloat() < dt * 0.5f)) { it.remove(); continue }
            b.t += dt
            if (b.flash > 0f) b.flash -= dt
            if (b.slow > 0f) b.slow -= dt
            val sp = if (b.slow > 0f) 0.45f else 1f
            val dx = px - b.x; val dz = pz - b.y; val d = hypot(dx, dz).coerceAtLeast(0.01f)
            val aware = d < (if (night) 10f else 7.5f)
            var mvx = 0f; var mvz = 0f
            f.think -= dt
            if (f.think <= 0f) { f.think = 1.2f + rnd.nextFloat() * 1.5f; val a = rnd.nextFloat() * 2 * PI.toFloat(); f.dirX = cos(a); f.dirZ = sin(a) }
            when (b.kind) {
                0 -> { // hops
                    val ph = (b.t * 1.4f) % 1f
                    b.state = if (ph > 0.75f) 1 else 0
                    if (ph < 0.5f) { val s = if (aware) 2.6f else 1f; mvx = (if (aware) dx / d else f.dirX) * s; mvz = (if (aware) dz / d else f.dirZ) * s }
                }
                5 -> { val s = if (aware) 2.4f else 0.8f; mvx = (if (aware) dx / d else f.dirX) * s; mvz = (if (aware) dz / d else f.dirZ) * s; b.state = if (aware && d < 1.6f) 1 else 0 }
                1 -> { val a = b.t * 2f; mvx = (if (aware) dx / d * 2.8f else 0f) + cos(a) * 2f; mvz = (if (aware) dz / d * 2.8f else 0f) + sin(a * 1.3f) * 2f }
                2 -> {
                    if (b.state == 1) { b.st -= dt; if (b.st <= 0f) { b.state = 0; f.cool = 1.2f; if (d < 1.8f) hurt(2, b.x, b.y, host) } }
                    else { if (aware) { mvx = dx / d * 2f; mvz = dz / d * 2f } else { mvx = f.dirX * 0.7f; mvz = f.dirZ * 0.7f }
                        if (aware && d < 1.5f && f.cool <= 0f) { b.state = 1; b.st = 0.5f } }
                }
                3 -> { if (aware) { val away = host.has("lantern") && d < 3.5f; val s = if (away) -1.2f else 1.5f; mvx = dx / d * s; mvz = dz / d * s } else { mvx = f.dirX * 0.5f; mvz = f.dirZ * 0.5f } }
                6 -> {
                    if (b.state == 1) { b.st -= dt; if (b.st <= 0f) { b.state = 0; f.cool = 2.5f; orbs.add(Orb(b.x, f.y + 0.9f, b.y, dx / d * 5.5f, dz / d * 5.5f)) } }
                    else if (aware) {
                        val s = if (d < 4f) -1.8f else if (d > 6f) 1.8f else 0f
                        mvx = dx / d * s + (-dz / d) * 1.2f; mvz = dz / d * s + (dx / d) * 1.2f
                        if (f.cool <= 0f) { b.state = 1; b.st = 0.5f }
                    } else { mvx = f.dirX * 0.8f; mvz = f.dirZ * 0.8f }
                }
                7 -> {
                    if (b.state == 1) { b.st -= dt; if (b.st <= 0f) { b.state = 0; f.cool = 2.2f; if (d < 1.6f) hurt(2, b.x, b.y, host); repeat(8) { bits.add(Bit(b.x, f.y + 0.3f, b.y, (rnd.nextFloat() - 0.5f) * 6f, 2f, (rnd.nextFloat() - 0.5f) * 6f, c(0xFFE8E0A8))) } } }
                    else { if (aware) { mvx = dx / d * 1.3f; mvz = dz / d * 1.3f }; if (aware && d < 1.4f && f.cool <= 0f) { b.state = 1; b.st = 0.45f } }
                }
            }
            f.cool -= dt
            val nx = b.x + (mvx * sp + f.kx) * dt; val nz = b.y + (mvz * sp + f.kz) * dt
            f.kx *= 0.86f; f.kz *= 0.86f
            val g = terrain(nx, nz)
            if (b.kind == 1 || (g > -0.3f && g < f.y + 0.8f && g < 3.5f)) {
                val pp = solidPush(nx, nz, f.y, 0.25f); b.x = pp[0]; b.y = pp[1]
            }
            f.y = terrain(b.x, b.y)
            // touching you hurts
            if (d < 0.75f && abs(py - f.y) < 1.2f && b.kind != 2 && b.kind != 7 && b.flash <= 0f) hurt(if (night) 2 else 1, b.x, b.y, host)
        }
        // fireballs
        val oi = orbs.iterator()
        while (oi.hasNext()) {
            val o = oi.next(); o.t += dt; o.x += o.vx * dt; o.z += o.vz * dt
            if (o.t > 3f) { oi.remove(); continue }
            if (hypot(o.x - px, o.z - pz) < 0.55f && abs(o.y - (py + 0.6f)) < 1f) { hurt(1, o.x, o.z, host); oi.remove() }
        }
    }

    private fun pickups(dt: Float, host: FieldHost) {
        val magnet = host.has("magnet")
        for (p in picks) {
            if (p.gone) continue
            p.t += dt
            val d = hypot(p.x - px, p.z - pz)
            if (magnet && d < 3.5f && !p.float) { p.x += (px - p.x) / d * 6f * dt; p.z += (pz - p.z) / d * 6f * dt }
            val ay = if (p.float) p.y + terrain(p.x, p.z) else p.y
            if (d < 0.7f && abs(ay - (py + 0.4f)) < 1.4f) {
                p.gone = true
                if (p.kind == 0) { host.heal(2); host.sound(4, 0.5f) } else { host.glimmers(1); host.sound(3, 0.4f) }
            }
            if (!p.float && p.t > 14f) p.gone = true
        }
        picks.removeAll { it.gone }
        // the heart on the rock stack
        if (!heartTaken && hypot(px - 72.4f, pz - 19.4f) < 0.9f && py > heartY - 1.1f) { heartTaken = true; host.moreHeart(); host.sound(4, 0.9f); host.rumble(80, 0.6f); host.say("A heart container! One more heart.") }
        // the wisp by the temple, only at night
        if (!wispTaken && isNight && hypot(px - 40f, pz - 76f) < 1.1f) { wispTaken = true; host.glimmers(15); host.sound(3, 0.9f); host.say("The wisp scatters into fifteen glimmers.") }
    }

    private fun places(host: FieldHost) {
        prompt = when (val n = nearest()) { null -> null; is Chest -> "Open"; is Sign -> "Read"; "moss" -> "Talk"; is Int -> if (n == chapter) "Enter" else "Look"; else -> null }
        val name = when {
            hypot(px - CAMP_X, pz - CAMP_Z) < 9f -> "Mossback's Camp"
            hypot(px - DOORS[0][0], pz - DOORS[0][1]) < 12f || hypot(px - 19f, pz - 57f) < 8f -> SITE_NAMES[0]
            hypot(px - DOORS[1][0], pz - DOORS[1][1]) < 12f -> SITE_NAMES[1]
            hypot(px - DOORS[2][0], pz - DOORS[2][1]) < 12f -> SITE_NAMES[2]
            hypot(px - DOORS[3][0], pz - DOORS[3][1]) < 13f -> SITE_NAMES[3]
            hypot(px - 20f, pz - 20f) < 10f -> "The Glimmerwood"
            else -> "The Valley"
        }
        if (name != area) { area = name; areaT = 0f }
        // walking right into an open door takes you in
        val d = DOORS[chapter.coerceIn(0, 3)]
        if (hypot(px - (d[0] - d[2] * 0.6f), pz - (d[1] - d[3] * 0.6f)) < 0.7f) host.enter(chapter)
    }

    /** Puts you back at the camp (a new run, or coming back up after a chapter). */
    fun atCamp() {
        px = CAMP_X + 1.5f; pz = CAMP_Z + 3.5f; py = terrain(px, pz); vx = 0f; vz = 0f; vy = 0f; fx = 0f; fz = -1f
        camX = px; camZ = pz + 5f; camY = py + 3f; foes.clear(); orbs.clear(); boom = null; inv = 0f; area = "Mossback's Camp"; areaT = 0f
        gooseX = px - 1f; gooseZ = pz + 1f
    }

    /** Puts you at (x, z) facing (dx, dz), with the camera behind. */
    fun placeAt(x: Float, z: Float, dx: Float, dz: Float) {
        px = x; pz = z; py = ground(x, z, 99f); val l = hypot(dx, dz).coerceAtLeast(1e-4f); fx = dx / l; fz = dz / l
        camX = px - fx * 5f; camZ = pz - fz * 5f; camY = py + 3f; vx = 0f; vz = 0f; vy = 0f
    }

    /** Puts you just outside dungeon [k]'s door, facing away from it (coming back up the way you went in). */
    fun atDoor(k: Int) {
        val d = DOORS[k]
        px = d[0] + d[2] * 2.2f; pz = d[1] + d[3] * 2.2f; py = terrain(px, pz); fx = d[2]; fz = d[3]
        camX = px - fx * 5f; camZ = pz - fz * 5f; camY = py + 3f; foes.clear(); orbs.clear(); boom = null
    }

    // =============================================================== drawing

    // the day's colours: when, sky top, horizon; then ambient r g b and sun r g b
    private val SKY_T = floatArrayOf(0.00f, 0.10f, 0.30f, 0.46f, 0.54f, 0.62f, 0.90f, 1.00f)
    // warm and hazy, the way the old adventure games painted their fields
    private val SKY_TOP = intArrayOf(c(0xFF4A5A8A), c(0xFF5A9AE0), c(0xFF4A8AE8), c(0xFF5A80C8), c(0xFF4A3A78), c(0xFF0A1030), c(0xFF0A1030), c(0xFF4A5A8A))
    private val SKY_LOW = intArrayOf(c(0xFFF8B880), c(0xFFF0E8C8), c(0xFFE8ECD8), c(0xFFF0D8A0), c(0xFFF09060), c(0xFF283868), c(0xFF283868), c(0xFFF8B880))
    private val SKY_LIGHT = arrayOf(
        floatArrayOf(0.46f, 0.38f, 0.38f, 0.8f, 0.5f, 0.32f), floatArrayOf(0.55f, 0.55f, 0.52f, 0.95f, 0.88f, 0.72f),
        floatArrayOf(0.6f, 0.6f, 0.56f, 1.0f, 0.95f, 0.82f), floatArrayOf(0.56f, 0.5f, 0.44f, 1.0f, 0.8f, 0.55f),
        floatArrayOf(0.42f, 0.32f, 0.36f, 0.85f, 0.42f, 0.28f), floatArrayOf(0.18f, 0.2f, 0.32f, 0.2f, 0.25f, 0.42f),
        floatArrayOf(0.18f, 0.2f, 0.32f, 0.2f, 0.25f, 0.42f), floatArrayOf(0.46f, 0.38f, 0.38f, 0.8f, 0.5f, 0.32f))
    private val sky = FloatArray(9)
    private var skyTop = 0; private var skyLow = 0
    private fun skyAt(tt: Float) {
        var i = 0; while (i < SKY_T.size - 2 && SKY_T[i + 1] < tt) i++
        val k = ((tt - SKY_T[i]) / (SKY_T[i + 1] - SKY_T[i])).coerceIn(0f, 1f)
        skyTop = mixc(SKY_TOP[i], SKY_TOP[i + 1], k); skyLow = mixc(SKY_LOW[i], SKY_LOW[i + 1], k)
        for (j in 0..5) sky[j + 3] = SKY_LIGHT[i][j] + (SKY_LIGHT[i + 1][j] - SKY_LIGHT[i][j]) * k
    }

    private val pj = FloatArray(4)

    /** Draws the field into [r]. [s] carries how the wanderer looks (hat, scarf, gear); its position and pose are filled in here. */
    fun draw(r: Raster3D, s: ShrineState, host: FieldHost, hero: Boolean = true) {
        skyAt(day)
        rProj = r
        val top = skyTop; val horizon = skyLow
        val fov = if (r.w > r.h) 0.95f else 1.15f
        r.begin(top, horizon)
        if (atX == 0f && atZ == 0f) { atX = px; atY = py + 0.95f; atZ = pz }
        r.look(camX, camY, camZ, atX, atY, atZ, fov)
        // where the horizon is on the picture, so the sky turns to the fog's colour there and far hills melt into it
        val hx = camX + (atX - camX) * 40f; val hz = camZ + (atZ - camZ) * 40f
        val hrow = if (r.project(hx, camY, hz, pj)) pj[1] else r.h * 0.4f
        r.beginSky(top, horizon, hrow - r.h * 0.12f)
        r.fog(horizon, 16f, 37f, 1f)
        r.ambient(sky[3], sky[4], sky[5])
        // the sun by day, the moon by night
        val sunA = (day - 0.02f) / 0.56f * PI.toFloat()
        val night = isNight
        val sx = cos(sunA); val sy = sin(sunA)
        if (!night && sy > -0.1f) r.key(sx, max(0.15f, sy), 0.35f, sky[6], sky[7], sky[8]) else r.key(-0.4f, 1f, 0.3f, sky[6], sky[7], sky[8])
        r.noFog = true
        if (sy > -0.05f) { r.glowAt(camX + sx * 60f, camY + sy * 45f + 4f, camZ - 40f, 8f, c(0xFFFFF0C0)); r.glowAt(camX + sx * 60f, camY + sy * 45f + 4f, camZ - 40f, 24f, c(0xFF403418)) }
        else { val ma = ((day - 0.56f) / 0.42f) * PI.toFloat(); r.glowAt(camX - cos(ma) * 60f, camY + sin(ma) * 40f + 6f, camZ - 40f, 5f, c(0xFF9AA8C8))
            for (k in 0 until 40) { val a = hash(k, 3) * 2 * PI.toFloat(); val e = 0.25f + hash(k, 7) * 0.9f; val tw = 0.6f + 0.4f * sin(t * 2f + k)
                r.sparkAt(camX + cos(a) * cos(e) * 70f, camY + sin(e) * 70f, camZ + sin(a) * cos(e) * 70f, 0.35f + hash(k, 9) * 0.4f, dimc(c(0xFFE8F0FF), tw)) } }
        r.noFog = false
        // lights near you: the campfire, the doors' braziers, the forge's glow, your lantern at night
        val fireK = 0.9f + 0.1f * sin(t * 11f)
        if (hypot(px - CAMP_X, pz - CAMP_Z) < 34f) r.light(FIRE[0], terrain(FIRE[0], FIRE[1]) + 0.7f, FIRE[1], 7f * fireK, 1.4f, 0.85f, 0.4f)
        for ((k, d) in DOORS.withIndex()) if (hypot(px - d[0], pz - d[1]) < 30f) {
            val lit = k < chapter || k == chapter
            if (lit) for (sd in floatArrayOf(-1f, 1f)) { val bx = d[0] + d[2] * 1.6f + d[3] * 1.8f * sd; val bz = d[1] + d[3] * 1.6f - d[2] * 1.8f * sd; r.light(bx, terrain(bx, bz) + 1.4f, bz, 5f, 1.2f, 0.7f, 0.3f) }
        }
        if (hypot(px - 84f, pz - 44f) < 30f) r.light(80f, 0.8f, 44f, 6f, 1.2f, 0.45f, 0.15f)
        if (night || host.has("lantern")) r.light(px, py + 1.2f, pz, if (host.has("lantern")) 6.5f else 3.2f, 1.1f, 0.95f, 0.7f)
        for (f in foes) if (f.b.kind == 6 && hypot(f.b.x - px, f.b.y - pz) < 20f) r.light(f.b.x, f.y + 0.8f, f.b.y, 2.4f, 0.9f, 0.45f, 0.15f)

        terrainDraw(r)
        tufts(r)
        water(r)
        props(r, s)
        landmarks(r, s)
        camp(r, s, host)
        // creatures
        s.hx = px; s.hy = pz; s.t = t
        for (f in foes) {
            if (!visible(f.b.x, f.y + 0.5f, f.b.y, 1.5f)) continue
            r.lift = f.y + (if (f.b.kind == 1 || f.b.kind == 6 || f.b.kind == 3) 0.3f else 0f)
            ShrineWorld.foe(r, s, f.b)
            r.lift = 0f
        }
        effects(r, s)
        if (!hero) { r.finish(); return }
        // the wanderer
        val g = ground(px, pz, py)
        r.lift = g
        s.fx = fx; s.fy = fz; s.walking = speedFrac > 0.12f && grounded; s.inv = inv; s.swing = swing; s.spin = spin
        s.swingTime = swingTime(host); s.reach = reach(host) - 0.5f; s.charging = charging; s.kind = -1
        s.jumpY = py - g; s.roll = if (rollT > 0f) 1f - rollT / 0.45f else 0f; s.guarding = guarding; s.shieldFlash = if (blockFlash > 0f) blockFlash else 0f
        s.down = false
        ShrineWorld.hero(r, s)
        r.lift = 0f
        if (host.has("goose")) { r.lift = terrain(gooseX, gooseZ); ShrineWorld.goose(r, gooseX, gooseZ, t, if (px > gooseX) 1f else -1f, 0f); r.lift = 0f }
        r.finish()
    }

    /** Whether a point is roughly in view and near enough to bother drawing. */
    private fun visible(x: Float, y: Float, z: Float, rad: Float, far: Float = 36f): Boolean {
        val d = hypot(x - camX, z - camZ)
        if (d > far + rad) return false
        if (!rProj.project(x, y, z, pj)) return d < rad + 1f
        val m = pj[2] * rad
        return pj[0] > -m && pj[0] < rProj.w + m && pj[1] > -m - rProj.h * 0.3f && pj[1] < rProj.h + m
    }
    private var rProj = Raster3D()

    private fun terrainDraw(r: Raster3D) {
        rProj = r
        r.tex = Tex64.ground
        r.smooth = true
        val step = 2
        val ci = (camX / step).toInt(); val cj = (camZ / step).toInt()
        val reach = 19
        for (j in max(0, cj - reach) until min(SIZE / step, cj + reach)) for (i in max(0, ci - reach) until min(SIZE / step, ci + reach)) {
            val x0 = i * step; val z0 = j * step; val x1 = x0 + step; val z1 = z0 + step
            val mx = x0 + 1f; val mz = z0 + 1f
            if (hypot(mx - camX, mz - camZ) > 38f) continue
            if (!visible(mx, hgt[(z0 + 1) * n + x0 + 1], mz, 2.2f, 38f)) continue
            // split the cell into four so hills stay round
            for (q in 0..3) {
                val ax = x0 + (q % 2); val az = z0 + (q / 2)
                val bx = ax + 1; val bz = az + 1
                System.arraycopy(nrm, (az * n + ax) * 3, r.qn, 0, 3); System.arraycopy(nrm, (az * n + bx) * 3, r.qn, 3, 3)
                System.arraycopy(nrm, (bz * n + bx) * 3, r.qn, 6, 3); System.arraycopy(nrm, (bz * n + ax) * 3, r.qn, 9, 3)
                r.texQuad4(ax.toFloat(), hgt[az * n + ax], az.toFloat(), ax * 0.25f, az * 0.25f,
                    bx.toFloat(), hgt[az * n + bx], az.toFloat(), bx * 0.25f, az * 0.25f,
                    bx.toFloat(), hgt[bz * n + bx], bz.toFloat(), bx * 0.25f, bz * 0.25f,
                    ax.toFloat(), hgt[bz * n + ax], bz.toFloat(), ax * 0.25f, bz * 0.25f,
                    tintG[az * n + ax], tintG[az * n + bx], tintG[bz * n + bx], tintG[bz * n + ax])
            }
        }
        r.smooth = false
        r.tex = null
    }

    /** Tufts of grass and the odd flower, near you only (they'd be lost in the fog further out). */
    private fun tufts(r: Raster3D) {
        val step = 1.3f
        val ci = (atX / step).toInt(); val cj = (atZ / step).toInt()
        val reach = 10
        val sway = t * 2.2f
        for (j in cj - reach..cj + reach) for (i in ci - reach..ci + reach) {
            val hsh = hash(i * 3 + 7, j * 5 + 11)
            if (hsh > 0.62f) continue
            val x = (i + hash(i, j + 99)) * step; val z = (j + hash(i + 77, j)) * step
            if (x < 6f || z < 6f || x > 90f || z > 90f) continue
            val gi = x.toInt(); val gj = z.toInt()
            if (pathW[gj * n + gi] > 0.25f || hgt[gj * n + gi] < -0.2f || hgt[gj * n + gi] > 3f) continue
            if (hypot(x - CAMP_X, z - CAMP_Z) < 4f) continue
            if (hypot(x - camX, z - camZ) > 15f) continue
            val gy = terrain(x, z)
            if (!rProj.project(x, gy + 0.2f, z, pj) || pj[0] < -20f || pj[0] > rProj.w + 20f) continue
            val base = tintG[gj * n + gi]
            val dark = dimc(base, 0.75f); val light = dimc(base, 1.25f)
            val hh = 0.36f + hsh * 0.7f
            val wv = sin(sway + x * 0.7f + z * 0.5f) * 0.08f
            for (k in 0..2) {
                val a = k * 2.1f + hsh * 6f
                val dx = cos(a) * 0.12f; val dz = sin(a) * 0.12f
                r.tri3(x - dx, gy, z - dz, x + dx, gy, z + dz, x + cos(a + 1.57f) * 0.07f + wv, gy + hh * (0.8f + k * 0.12f), z + sin(a + 1.57f) * 0.07f, dark, dark, light)
            }
            if (hsh < 0.05f) { r.emissive = false; r.cube(x + wv, gy + hh + 0.03f, z, 0.045f, 0.03f, 0.045f, if (hsh < 0.017f) c(0xFFF8F0E0) else if (hsh < 0.034f) c(0xFFF8D860) else c(0xFFF0A0C8)) }
        }
    }

    private fun water(r: Raster3D) {
        if (!visible(19f, -0.4f, 57f, 7f)) { waterfall(r); return }
        r.tex = Tex64.water
        val y = -0.38f; val off = t * 0.05f
        for (j in 51 until 63) for (i in 13 until 26) {
            if (hgt[j * n + i] > y + 0.3f && hgt[(j + 1) * n + i + 1] > y + 0.3f && hgt[j * n + i + 1] > y + 0.3f && hgt[(j + 1) * n + i] > y + 0.3f) continue
            fun wy(x: Int, z: Int) = y + 0.03f * sin(x * 1.3f + t * 2f) * cos(z * 1.1f - t * 1.5f)
            r.texQuad(i.toFloat(), wy(i, j), j.toFloat(), i * 0.3f + off, j * 0.3f, i + 1f, wy(i + 1, j), j.toFloat(), (i + 1) * 0.3f + off, j * 0.3f,
                i + 1f, wy(i + 1, j + 1), j + 1f, (i + 1) * 0.3f + off, (j + 1) * 0.3f, i.toFloat(), wy(i, j + 1), j + 1f, i * 0.3f + off, (j + 1) * 0.3f, c(0xFFC0E0FF))
        }
        r.tex = null
        waterfall(r)
    }

    private fun waterfall(r: Raster3D) {
        if (!visible(12.8f, 3f, 55f, 5f)) return
        val y0 = 6.9f; val y1 = -0.35f
        r.tex = Tex64.falls; r.emissive = true
        val sc = -t * 1.6f
        // the sheet leans out a little as it drops, in three bands so it curves
        val xs = floatArrayOf(13.05f, 13.35f, 13.6f, 13.75f); val ys = floatArrayOf(y0, 4.5f, 2f, y1)
        for (k in 0..2) r.texQuad(xs[k], ys[k], 53.5f, 0f, sc + k, xs[k], ys[k], 56.5f, 1.5f, sc + k, xs[k + 1], ys[k + 1], 56.5f, 1.5f, sc + k + 1f, xs[k + 1], ys[k + 1], 53.5f, 0f, sc + k + 1f, c(0xFFA8C8E0))
        r.tex = null
        // white water where it lands
        for (k in 0 until 6) { val ph = t * 3f + k * 1.1f; r.ball(14f + 0.25f * sin(ph), -0.3f + 0.08f * abs(sin(ph * 1.3f)), 53.8f + k * 0.5f, 0.3f, 0.14f, 0.3f, c(0xFFC8E0F0), 5, 2, 0f, 0.5f) }
        r.emissive = false
        for (k in 0 until 4) { val p = (t * 1.5f + k * 0.25f) % 1f; r.sparkAt(14f + p * 0.9f, -0.1f + p * 0.7f, 54f + k * 0.7f, 0.3f * (1f - p), c(0xFF8AAAC0)) }
        r.glowAt(14f, 0.3f, 55f, 2f, c(0xFF2A3A44))
    }

    private fun props(r: Raster3D, s: ShrineState) {
        for (tr in trees) {
            val gy = terrain(tr.x, tr.z)
            if (!visible(tr.x, gy + 2f, tr.z, 2.5f * tr.s)) continue
            r.lift = gy
            r.push(); r.translate(tr.x, 0f, tr.z); r.scale(tr.s)
            ShrineWorld.shadow(r, 0f, 0f, 1.3f, 1.1f, 0.6f)
            r.tex = Tex64.bark
            r.push(); r.rotY(tr.x)
            trunk(r, 0.22f, 0.16f, if (tr.kind == 1) 1.2f else 1.6f)
            r.pop()
            r.tex = null
            when (tr.kind) {
                0 -> { r.tex = Tex64.leaves; r.texBall(0f, 2.15f, 0f, 1.15f, 0.95f, 1.15f, c(0xFF9AD88A), 8, 5); r.texBall(0.35f, 2.85f, 0.2f, 0.75f, 0.62f, 0.75f, c(0xFFB0E8A0), 7, 4); r.tex = null }
                1 -> { r.translate(0f, 0.9f, 0f); r.cone(7, 1.0f, 0f, 1.6f, c(0xFF2E6A3A)); r.translate(0f, 0.9f, 0f); r.cone(7, 0.78f, 0f, 1.4f, c(0xFF3A7A42)); r.translate(0f, 0.8f, 0f); r.cone(6, 0.5f, 0f, 1.0f, c(0xFF4A8A4A)) }
                else -> { r.tex = Tex64.leaves; r.texBall(0f, 2.0f, 0f, 0.9f, 0.62f, 0.9f, c(0xFFE0E090), 7, 4); r.texBall(-0.4f, 1.7f, 0.3f, 0.52f, 0.42f, 0.52f, c(0xFFE8E8A0), 6, 3); r.tex = null }
            }
            r.pop()
            r.lift = 0f
        }
        r.tex = Tex64.rock
        for (rk in rocks) {
            val gy = terrain(rk.x, rk.z)
            if (!visible(rk.x, (gy + rk.top) / 2, rk.z, rk.r * 1.5f + rk.top - gy)) continue
            r.lift = gy
            r.push(); r.translate(rk.x, 0f, rk.z); r.rotY(rk.x * 1.7f)
            rockShape(r, rk.r, rk.top - gy, rk.tint)
            r.pop()
            r.lift = 0f
        }
        r.tex = null
        // the heart on top of the rock stack
        if (!heartTaken && visible(72.4f, heartY, 19.4f, 1f)) {
            r.push(); r.translate(72.4f, heartY + 0.1f * sin(t * 3f), 19.4f); r.rotY(t * 2f); r.scale(2f)
            r.ball(-0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, c(0xFFE8455A), 6, 3); r.ball(0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, c(0xFFE8455A), 6, 3)
            r.rotX(PI.toFloat()); r.cone(6, 0.11f, -0.04f, 0.14f, c(0xFFE8455A))
            r.pop()
            r.glowAt(72.4f, heartY, 19.4f, 0.8f, c(0xFF501018))
        }
        // the cracked boulder and the hollow behind it
        if (visible(72f, 1f, 74f, 3f)) {
            val gy = terrain(72f, 74.6f)
            r.lift = gy
            if (boulder) {
                r.tex = Tex64.rock; r.push(); r.translate(72f, 0f, 74.6f); rockShape(r, 1.15f, 1.9f, c(0xFFA09A90)); r.pop(); r.tex = null
                r.emissive = true; r.box(71.9f, 0.4f, 75.62f, 72.05f, 1.7f, 75.68f, c(0xFF1A1410)); r.box(71.6f, 1.0f, 75.6f, 72.4f, 1.08f, 75.66f, c(0xFF1A1410)); r.emissive = false
            }
            r.lift = 0f
        }
        for (ch in chests) {
            val gy = terrain(ch.x, ch.z)
            if (!visible(ch.x, gy + 0.4f, ch.z, 1f)) continue
            r.lift = gy
            r.push(); r.translate(ch.x, 0f, ch.z); r.rotY(ch.yaw); r.translate(-ch.x, 0f, -ch.z)
            ShrineWorld.chest(r, s, ch.x, ch.z, ch.open, 2)
            r.pop()
            r.lift = 0f
        }
        for (b in bushes) {
            if (b.cut > 0f && b.cut < 39f) continue
            val gy = terrain(b.x, b.z)
            if (!visible(b.x, gy + 0.4f, b.z, 0.8f, 28f)) continue
            r.lift = gy; ShrineWorld.bush(r, b.x, b.z, (b.x * 7).toInt()); r.lift = 0f
        }
        for (sg in signs) {
            val gy = terrain(sg.x, sg.z)
            if (!visible(sg.x, gy + 0.8f, sg.z, 1f, 26f)) continue
            r.lift = gy
            r.push(); r.translate(sg.x, 0f, sg.z); r.rotY(sg.yaw)
            r.tex = Tex64.wood
            r.texBox(-0.06f, 0f, -0.06f, 0.06f, 1.15f, 0.06f, c(0xFFB0906A))
            r.texBox(-0.45f, 0.7f, -0.04f, 0.45f, 1.2f, 0.04f, c(0xFFD8B890), k = 2f)
            r.tex = null
            r.pop()
            r.lift = 0f
        }
        // glimmers to find and ones that dropped
        for (p in picks) {
            if (!visible(p.x, p.y, p.z, 0.6f, 30f)) continue
            if (!p.float && p.t > 11f && ((p.t * 8f).toInt() % 2 == 0)) continue
            val gy = if (p.float) p.y + terrain(p.x, p.z) else p.y
            val y = gy + 0.15f * abs(sin(p.t * 3f + p.x))
            r.lift = terrain(p.x, p.z); ShrineWorld.shadow(r, p.x, p.z, 0.18f, 0.14f, 0.6f); r.lift = 0f
            r.push(); r.translate(p.x, y, p.z); r.rotY(t * 3f + p.x); r.scale(1.6f)
            if (p.kind == 0) { r.ball(-0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, c(0xFFE8455A), 6, 3); r.ball(0.055f, 0.05f, 0f, 0.07f, 0.07f, 0.05f, c(0xFFE8455A), 6, 3); r.rotX(PI.toFloat()); r.cone(6, 0.11f, -0.04f, 0.14f, c(0xFFE8455A)) }
            else ShrineWorld.gem(r, 0.14f, c(0xFF5FD38A))
            r.pop()
            r.glowAt(p.x, y, p.z, 0.4f, if (p.kind == 0) c(0xFF401016) else c(0xFF103A20))
        }
        // the wisp, at night
        if (!wispTaken && isNight && visible(40f, 1f, 76f, 1f)) {
            val wy = terrain(40f, 76f) + 1.1f + 0.2f * sin(t * 2f)
            r.emissive = true; r.ball(40f + sin(t) * 0.3f, wy, 76f, 0.18f, 0.18f, 0.18f, c(0xFFC8F0FF), 6, 3); r.emissive = false
            r.glowAt(40f + sin(t) * 0.3f, wy, 76f, 1.2f, c(0xFF2A4A6A))
        }
    }

    private fun trunk(r: Raster3D, r0: Float, r1: Float, h: Float) {
        val nn = 6; val step = (2 * PI / nn).toFloat()
        for (i in 0 until nn) {
            val a0 = i * step; val a1 = (i + 1) * step
            r.texQuad(cos(a0) * r0, 0f, sin(a0) * r0, i / 3f, h, cos(a1) * r0, 0f, sin(a1) * r0, (i + 1) / 3f, h,
                cos(a1) * r1, h, sin(a1) * r1, (i + 1) / 3f, 0f, cos(a0) * r1, h, sin(a0) * r1, i / 3f, 0f, c(0xFFD8C0A0))
        }
    }

    /** A lumpy rock: a faceted ball squashed and textured. */
    private fun rockShape(r: Raster3D, rad: Float, top: Float, tint: Int) {
        val seg = 7; val rings = 3
        val pi = PI.toFloat()
        for (j in 0 until rings) {
            val p0 = j * (pi / 2) / rings; val p1 = (j + 1) * (pi / 2) / rings
            for (i in 0 until seg) {
                val a0 = i * 2 * pi / seg; val a1 = (i + 1) * 2 * pi / seg
                fun rr(a: Float, p: Float) = rad * (0.85f + 0.15f * sin(a * 3f + p * 5f + rad * 9f))
                fun px2(a: Float, p: Float) = cos(a) * cos(p) * rr(a, p)
                fun pz2(a: Float, p: Float) = sin(a) * cos(p) * rr(a, p)
                fun py2(p: Float) = sin(p) * top
                r.texQuad(px2(a0, p0), py2(p0), pz2(a0, p0), i * 0.5f, j * 0.5f, px2(a1, p0), py2(p0), pz2(a1, p0), (i + 1) * 0.5f, j * 0.5f,
                    px2(a1, p1), py2(p1), pz2(a1, p1), (i + 1) * 0.5f, (j + 1) * 0.5f, px2(a0, p1), py2(p1), pz2(a0, p1), i * 0.5f, (j + 1) * 0.5f, tint)
            }
        }
    }

    private fun landmarks(r: Raster3D, s: ShrineState) {
        // the west cliff and the cave mouth of the Flooded Caverns
        if (visible(12f, 3f, 47f, 14f, 44f)) {
            r.tex = Tex64.rock
            // the face in slabs, leaving the cave mouth (z 44.2..47.8) and the waterfall hollow (z 53.4..56.6)
            val cuts = floatArrayOf(33f, 36.5f, 40f, 44.2f, 47.8f, 51f, 53.4f, 56.6f, 59f, 61.5f)
            for (k in 0 until cuts.size - 1) {
                val z0 = cuts[k]; val z1 = cuts[k + 1]
                if (z0 == 44.2f || z0 == 53.4f) continue
                r.texBox(6f, -1f, z0, 13.2f + 0.3f * sin(k * 2.3f), 6.5f + 1.5f * sin(k * 1.7f), z1, c(0xFFB0A898), c(0xFF7A9A62), 0.35f)
            }
            // the mouth: a rock arch over a dark hole
            r.texBox(6f, 3.2f, 44.2f, 13.6f, 7.2f, 47.8f, c(0xFFA8A090), c(0xFF7A9A62), 0.35f)
            r.tex = null
            r.box(10f, -0.5f, 44.2f, 13.3f, 3.25f, 47.8f, c(0xFF050708))
            r.glowAt(13.5f, 1.5f, 46f, 1.8f, dimc(c(0xFF2A5A6A), if (chapter == 0) 0.8f + 0.2f * sin(t * 3f) else 0.25f))
            // the gap behind the waterfall
            r.box(10f, -0.5f, 53.4f, 12.7f, 3f, 56.6f, c(0xFF0A0C0E))
            r.tex = Tex64.rock; r.texBox(6f, 3f, 53.4f, 13f, 7.4f, 56.6f, c(0xFFB0A898), c(0xFF7A9A62), 0.35f); r.tex = null
            brazier(r, s, 0)
        }
        // the Burning Forge: two towers, a wall with an iron gate, a chimney, lava running in channels
        if (visible(84f, 3f, 44f, 10f, 44f)) {
            r.tex = Tex64.brick
            for (tz in floatArrayOf(40f, 48f)) {
                r.texBox(82f, -0.5f, tz - 2f, 86f, 7f, tz + 2f, c(0xFFB09080), c(0xFF8A7060), 0.5f)
                for (k in 0 until 4) { val ax = if (k % 2 == 0) 82f else 85f; val az = if (k < 2) tz - 2f else tz + 1f; r.texBox(ax, 7f, az, ax + 1f, 7.7f, az + 1f, c(0xFFB09080), k = 0.5f) }
            }
            r.texBox(82.6f, -0.5f, 42f, 85.5f, 5.2f, 42.6f, c(0xFFA88878), k = 0.5f); r.texBox(82.6f, -0.5f, 45.4f, 85.5f, 5.2f, 46f, c(0xFFA88878), k = 0.5f)
            r.texBox(82.6f, 3.2f, 42f, 85.5f, 5.2f, 46f, c(0xFFA88878), k = 0.5f)
            r.texBox(86f, -0.5f, 42.5f, 88f, 11f, 45.5f, c(0xFF8A7268), k = 0.5f)
            r.tex = null
            // the gate
            r.box(82.4f, 0f, 42.6f, 82.6f, 3.2f, 45.4f, c(0xFF2A2624))
            for (k in 0 until 5) r.box(82.3f, 0.2f, 42.9f + k * 0.6f, 82.42f, 3f, 43.0f + k * 0.6f, c(0xFF4A4440))
            r.emissive = true
            r.box(82.25f, 0f, 43.85f, 82.3f, 3.1f, 44.15f, dimc(c(0xFFFF8A3A), if (chapter == 1) 0.8f + 0.2f * sin(t * 4f) else 0.35f))
            for (lz in floatArrayOf(38.6f, 49.4f)) r.box(76f, -0.02f, lz - 0.25f, 82f, 0.04f, lz + 0.25f, mixc(c(0xFFE8642A), c(0xFFFFC050), 0.5f + 0.5f * sin(t * 2f + lz)))
            r.emissive = false
            for (k in 0..4) { val p = (t * 0.25f + k * 0.2f) % 1f; val rr = 0.5f + p * 1.2f
                r.ball(87f + sin(t + k) * 0.4f * p, 11.3f + p * 6f, 44f - p * 2f, rr, rr * 0.8f, rr, mixc(c(0xFF5A5450), c(0xFF8A8480), p), 6, 3) }
            brazier(r, s, 1)
        }
        // the Overgrown Temple: steps, pillars (one fallen), a doorway, ivy
        if (visible(48f, 2f, 86f, 10f, 44f)) {
            r.tex = Tex64.brick
            for (k in 0 until 3) r.texBox(43f + k * 0.4f, -0.5f, 83.5f + k * 0.6f, 53f - k * 0.4f, 0.25f + k * 0.3f, 89f, c(0xFFB8B4A0), c(0xFFA8B890), 0.5f)
            r.texBox(43.5f, 0.85f, 87f, 52.5f, 4.2f, 88.5f, c(0xFFA8A890), c(0xFF7A9A62), 0.5f)
            r.tex = Tex64.rock
            for (sd in floatArrayOf(-1f, 1f)) { r.push(); r.translate(48f + sd * 1.6f, 0f, 83.4f); trunk(r, 0.45f, 0.4f, 3.6f); r.pop() }
            r.tex = Tex64.brick
            r.texBox(45.8f, 3.6f, 82.9f, 50.2f, 4.4f, 83.9f, c(0xFFB8B4A0), c(0xFF7A9A62), 0.5f)
            r.tex = Tex64.rock
            for ((k, px2) in floatArrayOf(43.5f, 52.5f).withIndex()) { r.push(); r.translate(px2, 0.25f, 85f); trunk(r, 0.4f, 0.36f, if (k == 0) 3.2f else 1.6f); r.pop() }
            r.push(); r.translate(54.5f, 0.3f, 84.2f); r.rotZ(PI.toFloat() / 2); r.rotY(0.5f); trunk(r, 0.38f, 0.36f, 3f); r.pop()
            r.tex = null
            r.box(46.4f, 0.85f, 83.6f, 49.6f, 3.6f, 87.1f, c(0xFF040605))
            for (k in 0 until 7) r.cube(46.2f + k * 0.6f, 3.4f - (k % 3) * 0.35f, 82.85f, 0.12f, 0.35f + (k % 2) * 0.2f, 0.04f, if (k % 2 == 0) c(0xFF4E8A42) else c(0xFF3E7A3A))
            r.glowAt(48f, 1.8f, 83.2f, 1.6f, dimc(c(0xFF3A6A2A), if (chapter == 2) 0.8f + 0.2f * sin(t * 3f) else 0.25f))
            brazier(r, s, 2)
        }
        // the Shrine of Seals: a stepped hill-top with a great door and three seal stones
        if (visible(48f, 4f, 10f, 10f, 46f)) {
            val base = terrain(48f, 13f)
            r.lift = base
            r.tex = Tex64.brick
            for (k in 0 until 3) r.texBox(42f + k * 1.2f, -0.6f + k * 1.2f, 6f + k * 0.6f, 54f - k * 1.2f, 0.6f + k * 1.2f, 12.6f - k * 0.5f, c(0xFFC0B8B0), c(0xFFB0A8A0), 0.5f)
            r.texBox(45f, 1.8f, 8f, 51f, 7.4f, 11f, c(0xFFB8B0A8), c(0xFF9A928A), 0.5f)
            r.tex = null
            val open = chapter >= 3
            r.box(46.6f, 1.8f, 10.9f, 49.4f, 5.4f, 11.1f, if (open) c(0xFF06040A) else c(0xFF4A4038))
            if (!open) { r.emissive = true; r.box(47.9f, 1.8f, 11.1f, 48.1f, 5.4f, 11.15f, c(0xFF3A2A4A)); r.emissive = false }
            r.lift = 0f
            for (k in 0..2) {
                val sx2 = 44.5f + k * 3.5f; val sz = 17f + (if (k == 1) 0.6f else 0f); val gy = terrain(sx2, sz)
                r.lift = gy
                r.tex = Tex64.brick; r.texBox(sx2 - 0.4f, 0f, sz - 0.4f, sx2 + 0.4f, 1.6f, sz + 0.4f, c(0xFFB0A898), k = 0.6f); r.tex = null
                val lit = k < chapter
                val col = intArrayOf(c(0xFF8FD0FF), c(0xFFFF9F7F), c(0xFF86D67C))[k]
                r.emissive = true; r.cube(sx2, 1.8f, sz, 0.22f, 0.22f, 0.22f, if (lit) col else c(0xFF3A3A44)); r.emissive = false
                r.lift = 0f
                if (lit) r.glowAt(sx2, gy + 1.8f, sz, 0.9f, dimc(col, 0.5f))
            }
            if (open) r.glowAt(48f, base + 3.5f, 11.4f, 2.5f, dimc(c(0xFF5A2A8A), 0.6f + 0.2f * sin(t * 2f)))
            brazier(r, s, 3)
        }
    }

    /** A pair of braziers at a door, lit when it's the one you're going down next (or done). */
    private fun brazier(r: Raster3D, s: ShrineState, k: Int) {
        val d = DOORS[k]
        for (sd in floatArrayOf(-1f, 1f)) {
            val bx = d[0] + d[2] * 1.6f + d[3] * 1.8f * sd; val bz = d[1] + d[3] * 1.6f - d[2] * 1.8f * sd
            val gy = terrain(bx, bz)
            r.lift = gy
            r.push(); r.translate(bx, 0f, bz); r.prism(5, 0.14f, 0f, 0.09f, 0.9f, c(0xFF4A4038)); r.translate(0f, 0.9f, 0f); r.prism(6, 0.16f, 0f, 0.3f, 0.2f, c(0xFF5A4A3A), c(0xFF201810)); r.pop()
            if (k <= chapter) ShrineWorld.flame(r, s, bx, 1.1f, bz, 1.3f, c(0xFFFF8A3A), c(0xFFFFE07A), bx)
            r.lift = 0f
        }
    }

    private fun camp(r: Raster3D, s: ShrineState, host: FieldHost) {
        if (!visible(CAMP_X, 1f, CAMP_Z, 6f)) return
        val gy = terrain(FIRE[0], FIRE[1])
        r.lift = gy
        for (k in 0 until 8) { val a = k * 0.8f; r.ball(FIRE[0] + cos(a) * 0.5f, 0.06f, FIRE[1] + sin(a) * 0.45f, 0.13f, 0.1f, 0.12f, c(0xFF7A746A), 5, 2) }
        r.push(); r.translate(FIRE[0], 0.08f, FIRE[1]); r.rotY(0.4f); r.box(-0.45f, -0.06f, -0.07f, 0.45f, 0.07f, 0.07f, c(0xFF5A3A22)); r.rotY(1.4f); r.box(-0.45f, -0.04f, -0.07f, 0.45f, 0.09f, 0.07f, c(0xFF4A3018)); r.pop()
        ShrineWorld.flame(r, s, FIRE[0] - 0.08f, 0.1f, FIRE[1], 2f, c(0xFFFF6A2A), c(0xFFFFE07A), 0.3f)
        ShrineWorld.flame(r, s, FIRE[0] + 0.12f, 0.1f, FIRE[1] + 0.05f, 1.4f, c(0xFFFF8A3A), c(0xFFFFE9A8), 1.9f)
        for (k in 0..3) { val p = (t * 0.5f + k * 0.25f) % 1f; r.sparkAt(FIRE[0] + sin(p * 9f + k) * 0.2f, 0.6f + p * 1.8f, FIRE[1], 0.07f * (1f - p), c(0xFFFFB04A)) }
        // log seats
        r.tex = Tex64.bark
        for ((lx, lz, a) in listOf(Triple(49.8f, 53.4f, 0.6f), Triple(46.4f, 53.8f, -0.5f))) { r.push(); r.translate(lx, 0.2f, lz); r.rotY(a); r.rotZ(PI.toFloat() / 2); r.translate(0f, -0.7f, 0f); trunk(r, 0.2f, 0.2f, 1.4f); r.pop() }
        r.tex = null
        r.lift = 0f
        // the cart and its awning
        val cx = 45f; val cz = 48.6f
        r.lift = terrain(cx, cz)
        r.tex = Tex64.wood
        r.texBox(cx - 1.1f, 0.3f, cz - 0.6f, cx + 1.1f, 1.0f, cz + 0.6f, c(0xFFC8A070), c(0xFFD8B080), 1.5f)
        for (wx in floatArrayOf(cx - 0.8f, cx + 0.8f)) { r.push(); r.translate(wx, 0.32f, cz + 0.62f); r.rotX(PI.toFloat() / 2); r.prism(8, 0.32f, 0f, 0.32f, 0.08f, c(0xFF4A3018), c(0xFF5A3A22)); r.pop() }
        for (px2 in floatArrayOf(cx - 1.05f, cx + 1.05f)) r.texBox(px2 - 0.05f, 1f, cz - 0.55f, px2 + 0.05f, 2.2f, cz - 0.45f, c(0xFFB09070))
        r.tex = null
        for (i in 0 until 7) r.box(cx - 1.25f + i * 0.36f, 2.15f, cz - 0.8f, cx - 0.89f + i * 0.36f, 2.27f, cz + 0.75f, if (i % 2 == 0) c(0xFFB8402F) else c(0xFFEFE2BF))
        val wares = intArrayOf(c(0xFF5F9FE8), c(0xFFE6B84A), c(0xFF5FD38A), c(0xFFE8455A), c(0xFFC9D2DA))
        for (i in 0 until 5) r.cube(cx - 0.75f + i * 0.37f, 1.1f, cz, 0.1f, 0.1f, 0.1f, wares[i])
        r.lift = 0f
        // a tent
        val tx = 51.6f; val tz = 49f
        r.lift = terrain(tx, tz)
        r.quad(tx - 1.2f, 0f, tz - 1f, tx, 1.6f, tz - 1f, tx, 1.6f, tz + 1f, tx - 1.2f, 0f, tz + 1f, c(0xFFD8C8A0))
        r.quad(tx + 1.2f, 0f, tz - 1f, tx, 1.6f, tz - 1f, tx, 1.6f, tz + 1f, tx + 1.2f, 0f, tz + 1f, c(0xFFC8B890))
        r.tri(tx - 1.2f, 0f, tz + 1f, tx + 1.2f, 0f, tz + 1f, tx, 1.6f, tz + 1f, c(0xFF8A7A5A))
        r.tri(tx - 0.4f, 0f, tz + 1.01f, tx + 0.4f, 0f, tz + 1.01f, tx, 1.05f, tz + 1.01f, c(0xFF2A2018))
        r.lift = 0f
        // Mossback, facing the fire
        r.lift = terrain(MOSS[0], MOSS[1])
        r.push(); r.translate(MOSS[0], 0f, MOSS[1]); r.rotY(atan2(FIRE[0] - MOSS[0], FIRE[1] - MOSS[1])); r.scale(1.25f); r.translate(-3.5f, 0f, -4.05f)
        s.talking = false
        ShrineWorld.tortoise(r, s, 3.5f, 4.05f)
        r.pop()
        r.lift = 0f
    }

    private fun effects(r: Raster3D, s: ShrineState) {
        for (o in orbs) {
            r.emissive = true; r.ball(o.x, o.y, o.z, 0.16f, 0.16f, 0.16f, c(0xFFFFD08A), 6, 3); r.emissive = false
            r.glowAt(o.x, o.y, o.z, 0.6f, c(0xFF7A3A10))
        }
        for (b in bits) {
            val k = (1f - b.age / 0.8f).coerceIn(0f, 1f)
            r.emissive = true; r.push(); r.translate(b.x, b.y, b.z); r.rotY(b.age * 9f); r.rotX(b.age * 7f); r.cube(0f, 0f, 0f, 0.05f * k + 0.015f, 0.05f * k + 0.015f, 0.05f * k + 0.015f, b.c); r.pop(); r.emissive = false
        }
        boom?.let { b ->
            r.push(); r.translate(b[0], b[1], b[2]); r.rotY(t * 16f); r.scale(1.4f)
            r.box(-0.03f, -0.02f, 0f, 0.03f, 0.02f, 0.22f, c(0xFFC8945A)); r.rotY(1.7f); r.box(-0.03f, -0.02f, 0f, 0.03f, 0.02f, 0.22f, c(0xFFB8844A))
            r.pop()
        }
    }

    /** Where the context prompt should show, for a little marker over the thing: x, y, z in the world, or null. */
    fun promptAt(): FloatArray? = when (val n = nearest()) {
        null -> null
        is Chest -> floatArrayOf(n.x, terrain(n.x, n.z) + 1.2f, n.z)
        is Sign -> floatArrayOf(n.x, terrain(n.x, n.z) + 1.6f, n.z)
        "moss" -> floatArrayOf(MOSS[0], terrain(MOSS[0], MOSS[1]) + 1.6f, MOSS[1])
        is Int -> floatArrayOf(DOORS[n][0], terrain(DOORS[n][0], DOORS[n][1]) + 3f, DOORS[n][1])
        else -> null
    }
}

/** Small textures made in code, the size an old console could hold: blurred by the renderer into that soft look. */
object Tex64 {
    private fun noise(seed: Int, x: Int, y: Int, cell: Int, size: Int): Float {
        // smooth value noise that wraps at [size]
        val cx = x / cell; val cy = y / cell; val fx = (x % cell) / cell.toFloat(); val fy = (y % cell) / cell.toFloat()
        val m = size / cell
        fun v(i: Int, j: Int): Float { var h = (i % m) * 374761393 + (j % m) * 668265263 + seed * 1442695041; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }
        val sx = fx * fx * (3 - 2 * fx); val sy = fy * fy * (3 - 2 * fy)
        val a = v(cx, cy) + (v(cx + 1, cy) - v(cx, cy)) * sx
        val b = v(cx, cy + 1) + (v(cx + 1, cy + 1) - v(cx, cy + 1)) * sx
        return a + (b - a) * sy
    }
    private fun fbm(seed: Int, x: Int, y: Int, size: Int) = noise(seed, x, y, 16, size) * 0.5f + noise(seed + 1, x, y, 8, size) * 0.3f + noise(seed + 2, x, y, 4, size) * 0.2f
    private fun rgb(r: Float, g: Float, b: Float) = (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
    private fun make(size: Int, f: (Int, Int) -> Int): Tex { val a = IntArray(size * size); for (y in 0 until size) for (x in 0 until size) a[y * size + x] = f(x, y); return Tex(size, a) }

    /** Ground: a light speckle the terrain's colours tint into grass, dirt and sand. */
    val ground: Tex by lazy { make(64) { x, y -> val n = fbm(3, x, y, 64); val blade = noise(9, x, y * 1, 2, 64); val v = 185f + n * 55f + (blade - 0.5f) * 40f; rgb(v, v, v * 0.95f) } }
    val rock: Tex by lazy { make(64) { x, y -> val n = fbm(11, x, y, 64); val vein = abs(sin((y + n * 20f) * 0.35f)); val v = 150f + n * 80f - (1f - vein) * 25f; rgb(v, v * 0.97f, v * 0.92f) } }
    val brick: Tex by lazy { make(64) { x, y ->
        val row = y / 16; val off = if (row % 2 == 0) 0 else 16
        val bx = (x + off) % 32; val by = y % 16
        val mortar = bx < 2 || by < 2
        val n = fbm(21 + row, x, y, 64)
        if (mortar) rgb(95f + n * 30f, 92f + n * 30f, 85f + n * 30f) else { val v = 175f + n * 60f + (if ((x + off) / 32 % 2 == 0) 10f else -6f); rgb(v, v * 0.96f, v * 0.9f) } } }
    val wood: Tex by lazy { make(64) { x, y -> val plank = y % 16 < 1; val n = noise(31, x * 1, y * 4, 8, 64); val grain = sin(x * 0.4f + n * 6f) * 0.5f + 0.5f; val v = if (plank) 90f else 170f + grain * 45f; rgb(v, v * 0.78f, v * 0.55f) } }
    val bark: Tex by lazy { make(64) { x, y -> val n = noise(41, x * 4, y * 4, 16, 256); val v = 120f + n * 70f + (if (x % 16 < 2) -40f else 0f); rgb(v, v * 0.78f, v * 0.58f) } }
    /** Leaves: clumps of light and dark green, for tree tops. */
    val leaves: Tex by lazy { make(64) { x, y -> val n = noise(71, x, y, 8, 64); val m2 = noise(72, x, y, 4, 64); val clump = if (m2 > 0.55f) 1f else 0.6f; val v = 0.5f + n * 0.5f
        rgb(90f * v * clump + 20f, 150f * v * clump + 30f, 70f * v * clump + 15f) } }
    val falls: Tex by lazy { make(64) { x, y -> val n = noise(61, x * 4, y, 8, 256); val streak = noise(62, x * 4, y / 4, 8, 256); val v = 0.35f + n * 0.4f + streak * 0.4f; rgb(150f + v * 100f, 190f + v * 60f, 220f + v * 35f) } }
    val water: Tex by lazy { make(64) { x, y -> val n = fbm(51, x, y, 64); val w = sin((x + n * 24f) * 0.2f) * sin((y + n * 18f) * 0.25f); val v = 0.5f + 0.5f * w; rgb(60f + v * 80f, 120f + v * 80f, 170f + v * 70f) } }
}
