package dev.ethan.notecard

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * A dungeon you walk through in 3D, built from a map drawn in letters (one letter a tile, each
 * tile two steps across). Rooms are joined by doors that open the old way: clear the room of
 * creatures, find a small key, push a block onto a plate, or light every crystal at once. The big
 * key opens the guardian's door. Chapter one, the Flooded Caverns, is the first one built this way.
 *
 *   #  wall          .  floor          ~  deep water      ^  a ledge (jump up)    n  a stepping stone
 *   D  bars that lift when the room's cleared         L  a locked door (small key)
 *   G  bars that lift when the block's on the plate    H  bars that lift when every crystal's lit
 *   B  the guardian's door (big key)                  S  where you come in
 *   K  a block to push    P  its plate    c  a crystal    T  a brazier    o  a pot
 *   C  chest, small key   X  chest, big key   j q  chests of glimmers up on a ledge
 *   s r b  slime, crab, bat                            W  where the guardian waits
 */
class Dungeon64(val chapter: Int, seed: Long) : World64(seed) {
    companion object {
        const val T = 2f
        const val WALL_H = 3.4f
        const val LEDGE = 1f
        const val DEEP = -1.2f
        /** The Flooded Caverns. North is up. */
        val CAVERNS = arrayOf(
            "##############################",
            "########~~..........~~########",
            "########~.T........T.~########",
            "########..............########",
            "########...~~....~~...########",
            "########...~~.W..~~...########",
            "########...~~....~~...########",
            "##...###..............########",
            "##.X.###~..T......T..~########",
            "##...###~~..........~~########",
            "###H##########B###############",
            "#.....##o..T......T..o########",
            "#.c..c##..r...........##...r.#",
            "#.....##....~~~~~~....##.K...#",
            "#.b...##....~~~~~~....##.....#",
            "#......L..b.~~q^~~....D......#",
            "#...b.##....~~n~~~....##.....#",
            "#.....##....~~~~~~....##...P.#",
            "#^.c..##..s........r..##o....#",
            "#j....##o..T......T...#####G##",
            "##############D###########...#",
            "##########..........######.C.#",
            "##########.T......T.######...#",
            "##########..........##########",
            "##########..s....s..##########",
            "##########..........##########",
            "##########o.........##########",
            "##########..........##########",
            "##########....S.....##########",
            "##########o........o##########",
            "##############################",
        )
        /** The Burning Forge. North is up. */
        val FORGE = arrayOf(
            "##############################",
            "#######~~............~~#######",
            "#######~..T........T..~#######",
            "#######................#######",
            "#######..~~........~~..#######",
            "#######..~~....W...~~..#######",
            "#######................#######",
            "##....#...T........T...#######",
            "##.X..#~..............~#######",
            "##....#~~............~~#######",
            "###H###########B##############",
            "#j....##.T..........T.##..C.i#",
            "#^.c..##o.......i.....##.....#",
            "#.....##~~~~~~~~~~~~~~##~~~~~#",
            "#.....##~~~~n~~~~~q~~~##~~~~~#",
            "#..k..##~~~~~~~~~~n~~~##.....#",
            "#c....##..............##..K..#",
            "#..i..L....k......i...D......#",
            "#....c##.............o##.k...#",
            "#.....##.T..o.......T.##o...T#",
            "##############D###############",
            "##########..........##########",
            "##########.T......T.##########",
            "##########..........##########",
            "##########..k....i..##########",
            "##########..........##########",
            "##########..........##########",
            "##########.o......o.##########",
            "##########....S.....##########",
            "##########..........##########",
            "##############################",
        )
        private const val GATES = "DLGHB"
    }

    private val map = if (chapter == 1) FORGE else CAVERNS
    /** The forge's pits are full of lava, not water: it glows, it lights the room, and it burns. */
    private val lava = chapter == 1
    val cols = map[0].length
    val rows = map.size
    private val cell = CharArray(cols * rows) { map[it / cols][it % cols] }
    private val room = IntArray(cols * rows) { -1 }
    private val roomName = ArrayList<String>()

    private class Gate(val r: Int, val c: Int, val kind: Char) { var open = 0f; var opening = false; var owner = -1; var acrossX = true }
    private class Block(var r: Int, var c: Int) { var fr = 0; var fc = 0; var slide = 1f; var sinking = false; var gone = false; var push = 0f }
    private class Crystal(val r: Int, val c: Int) { var lit = 0f }
    private class DChest(val r: Int, val c: Int, val kind: Char) { var open = false; val high = if (kind == 'j' || kind == 'q') LEDGE else 0f }
    private class Pot(val r: Int, val c: Int) { var broken = false }
    private class Wave(var x: Float, var z: Float, var rad: Float, val spout: Boolean) { var t = 0f; var hit = false }

    private val gates = ArrayList<Gate>()
    private val blocks = ArrayList<Block>()
    private val plates = ArrayList<IntArray>()
    private val crystals = ArrayList<Crystal>()
    private val chests = ArrayList<DChest>()
    private val pots = ArrayList<Pot>()
    private val torches = ArrayList<IntArray>()
    private val sunk = HashSet<Int>()
    private val waves = ArrayList<Wave>()
    private val homeRoom = HashMap<Foe, Int>()
    /** Small keys in your pocket, and whether you've the big key. */
    var keys = 0; private set
    var bigKey = false; private set
    private var startR = 0; private var startC = 0
    override val despawn = 9999f

    // the guardian
    val boss = Body3()
    var bossOn = false; private set
    var bossDead = false; private set
    val bossMax = if (chapter == 1) 28 else 24
    var bossHp = bossMax; private set
    private var arena = -1
    private var bossT = 0f
    private var rising = false
    private var hitBoss = false
    // the Cinder Smith's leap, and the embers he calls down
    private var bossY = 0f
    private var leapX = 0f
    private var leapZ = 0f
    private var leapT = 0f
    private var rainT = 1.5f
    private var burnt = false
    private val blockHome = HashMap<Block, Int>()

    init {
        for (r in 0 until rows) for (c in 0 until cols) {
            val ch = cell[r * cols + c]
            when (ch) {
                'S' -> { startR = r; startC = c; cell[r * cols + c] = '.' }
                'K' -> { val b = Block(r, c); blocks.add(b); blockHome[b] = r * cols + c; cell[r * cols + c] = '.' }
                'P' -> plates.add(intArrayOf(r, c))
                'c' -> crystals.add(Crystal(r, c))
                'C', 'X', 'j', 'q' -> chests.add(DChest(r, c, ch))
                'o' -> pots.add(Pot(r, c))
                'T' -> torches.add(intArrayOf(r, c))
                'W' -> { boss.kind = 20 + chapter; boss.big = true; boss.x = c * T + 1f; boss.y = r * T + 1f; boss.hp = bossMax; boss.maxHp = bossMax; cell[r * cols + c] = '.' }
                in GATES -> gates.add(Gate(r, c, ch).also { it.acrossX = isWall(r, c - 1) || isWall(r, c + 1) })
            }
        }
        // rooms: the spaces between doors
        var id = 0
        for (r in 0 until rows) for (c in 0 until cols) {
            if (room[r * cols + c] >= 0 || isWall(r, c) || cell[r * cols + c] in GATES) continue
            val q = ArrayDeque<Int>(); q.add(r * cols + c); room[r * cols + c] = id
            val has = HashSet<Char>()
            while (q.isNotEmpty()) {
                val i = q.removeFirst(); has.add(map[i / cols][i % cols])
                for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val nr = i / cols + dr; val nc = i % cols + dc
                    if (nr !in 0 until rows || nc !in 0 until cols) continue
                    val j = nr * cols + nc
                    if (room[j] >= 0 || isWall(nr, nc) || cell[j] in GATES) continue
                    room[j] = id; q.add(j)
                }
            }
            roomName.add(if (lava) when {
                'W' in has -> "The Smith's Anvil"; 'S' in has -> "The Forge Gate"; 'K' in has -> "The Quench Pit"
                'c' in has -> "The Bellows Hall"; 'X' in has -> "The Key Vault"
                else -> "The Great Forge" } else when {
                'W' in has -> "The Warden's Pool"; 'S' in has -> "The Entry Hall"; 'K' in has -> "The Block Room"
                'c' in has -> "The Crystal Cave"; 'X' in has -> "The Key Alcove"; 'C' in has -> "A Little Alcove"
                else -> "The Flooded Hall" })
            if ('W' in has) arena = id
            id++
        }
        // each door belongs to the room you reach it from
        val dist = IntArray(cols * rows) { 9999 }
        val q = ArrayDeque<Int>(); dist[startR * cols + startC] = 0; q.add(startR * cols + startC)
        while (q.isNotEmpty()) {
            val i = q.removeFirst()
            for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val nr = i / cols + dr; val nc = i % cols + dc
                if (nr !in 0 until rows || nc !in 0 until cols || isWall(nr, nc)) continue
                val j = nr * cols + nc
                if (dist[j] > dist[i] + 1) { dist[j] = dist[i] + 1; q.add(j) }
            }
        }
        for (g in gates) {
            var best = 9999
            for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val nr = g.r + dr; val nc = g.c + dc
                if (nr !in 0 until rows || nc !in 0 until cols) continue
                val j = nr * cols + nc
                if (room[j] >= 0 && dist[j] < best) { best = dist[j]; g.owner = room[j] }
            }
        }
        // the creatures, each belonging to its room
        for (r in 0 until rows) for (c in 0 until cols) {
            // s slime, r crab, b bat, i ember imp (throws fire), k skeleton
            val k = when (map[r][c]) { 's' -> 0; 'r' -> 5; 'b' -> 1; 'i' -> 6; 'k' -> 2; else -> -1 }
            if (k < 0) continue
            val x = c * T + 1f; val z = r * T + 1f
            val b = Body3().apply { kind = k; this.x = x; y = z; t = rnd.nextFloat() * 5f; hp = 1; maxHp = 1 }
            val f = Foe(b, if (k == 5 || k == 2) 3 else 2, x to z)
            foes.add(f); homeRoom[f] = room[r * cols + c]
        }
        camPitch = 0.5f
        placeAtStart()
    }

    private fun isWall(r: Int, c: Int) = r !in 0 until rows || c !in 0 until cols || cell[r * cols + c] == '#'
    private fun gateAt(r: Int, c: Int) = gates.firstOrNull { it.r == r && it.c == c }

    /** Whether any door of this kind has started to open (for tests, and the HUD). */
    fun opened(kind: Char) = gates.any { it.kind == kind && it.opening }
    /** Where the first block is, as (row, column). */
    fun blockAt(): Pair<Int, Int>? = blocks.firstOrNull { !it.gone }?.let { it.r to it.c }

    override val autoJump = true
    private var safeX = 0f
    private var safeZ = 0f

    fun placeAtStart() {
        px = startC * T + 1f; pz = startR * T + 1f; py = 0f; fx = 0f; fz = -1f
        camX = px; camZ = pz + 4.5f; camY = 3f
        safeX = px; safeZ = pz
    }

    // =============================================================== the ground

    override fun terrain(x: Float, z: Float): Float {
        val c = floor(x / T).toInt(); val r = floor(z / T).toInt()
        if (r !in 0 until rows || c !in 0 until cols) return WALL_H
        val i = r * cols + c
        return when (cell[i]) {
            '#' -> WALL_H
            '~' -> if (i in sunk) 0f else DEEP
            '^', 'j', 'q' -> LEDGE
            'D', 'L', 'G', 'H', 'B' -> { val g = gateAt(r, c); if (g != null && g.open > 0.6f && !(g.kind == 'B' && sealed())) 0f else WALL_H }
            else -> 0f
        }
    }

    override fun ground(x: Float, z: Float, feet: Float): Float {
        var g = terrain(x, z)
        for (b in blocks) {
            if (b.gone) continue
            val (bx, bz) = blockPos(b)
            if (abs(x - bx) < 0.95f && abs(z - bz) < 0.95f) { val top = 1.6f; g = if (feet >= top - 0.55f) max(g, top) else max(g, top) }
        }
        return g
    }

    private fun blockPos(b: Block): Pair<Float, Float> {
        val k = b.slide.coerceIn(0f, 1f)
        return (b.fc + (b.c - b.fc) * k) * T + 1f to (b.fr + (b.r - b.fr) * k) * T + 1f
    }

    private val out = FloatArray(2)
    override fun solidPush(x0: Float, z0: Float, feet: Float, rad: Float): FloatArray {
        var x = x0; var z = z0
        fun circle(cx: Float, cz: Float, r: Float) {
            val dx = x - cx; val dz = z - cz; val d = hypot(dx, dz)
            if (d < r + rad && d > 1e-4f) { x = cx + dx / d * (r + rad); z = cz + dz / d * (r + rad) }
        }
        for (p in pots) if (!p.broken && abs(p.c * T + 1f - x) < 2f && abs(p.r * T + 1f - z) < 2f) circle(p.c * T + 1f, p.r * T + 1f, 0.42f)
        for (t in torches) circle(t[1] * T + 1f, t[0] * T + 1f, 0.35f)
        for (cr in crystals) circle(cr.c * T + 1f, cr.r * T + 1f, 0.45f)
        for (ch in chests) if (feet < ch.high + 0.3f && feet > ch.high - 0.6f) circle(ch.c * T + 1f, ch.r * T + 1f, 0.55f)
        if (bossSolid()) circle(boss.x, boss.y, 1.1f)
        out[0] = x; out[1] = z
        return out
    }

    /** The camera never climbs over a wall to see you: it comes in in front of it instead. */
    override fun camFloor(x: Float, z: Float): Float = terrain(x, z).let { if (it >= WALL_H) 0f else it }

    override fun clipCamera() {
        // walk from you to the camera; if a wall's in the way, bring the camera in front of it
        val sx = px; val sy = py + 1.1f; val sz = pz
        val dx = camX - sx; val dy = camY - sy; val dz = camZ - sz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-3f)
        var k = 0f
        while (k < 1f) {
            val nk = k + 0.12f / len
            val x = sx + dx * nk; val y = sy + dy * nk; val z = sz + dz * nk
            if (terrain(x, z) > y - 0.25f) break
            k = nk
        }
        if (k < 1f) { val kk = (k - 0.25f / len).coerceAtLeast(0.15f); camX = sx + dx * kk; camY = sy + dy * kk; camZ = sz + dz * kk }
    }

    // =============================================================== a frame

    override fun update(dt0: Float, host: FieldHost) {
        val dt = dt0.coerceAtMost(0.05f)
        t += dt; areaT += dt
        if (inv > 0f) inv -= dt
        if (blockFlash > 0f) blockFlash -= dt
        lookIdle += dt
        moveHero(dt, host)
        // fell in the water (or the lava): out you come, back where you last stood, a little worse for it
        if (grounded && terrain(px, pz) < -0.45f) {
            host.sound(if (lava) 2 else 1, 0.5f); host.rumble(if (lava) 120 else 60, 0.6f); host.hurt(if (lava) 2 else 1)
            if (lava && !burnt) { burnt = true; host.say("Hot! Lava burns. Run at a gap to jump it.") }
            repeat(10) { bits.add(Bit(px, -0.2f, pz, (rnd.nextFloat() - 0.5f) * 4f, 3f + rnd.nextFloat() * 2f, (rnd.nextFloat() - 0.5f) * 4f, splash)) }
            px = safeX; pz = safeZ; py = terrain(px, pz); vx = 0f; vz = 0f; vy = 0f
            inv = max(inv, 1f)
        } else if (grounded && terrain(px, pz) > -0.1f) { safeX = px; safeZ = pz }
        pushBlocks(dt, host)
        camera(dt)
        sword(dt, host)
        items(dt, host)
        runFoes(dt, host, false)
        // fire doesn't go through walls
        orbs.removeAll { terrain(it.x, it.z) > it.y }
        // a block stuck in a corner goes back where it started once you leave the room
        for (b in blocks) if (!b.gone && b.slide >= 1f) { val home = blockHome[b] ?: continue
            if (b.r * cols + b.c != home && roomAt(px, pz) != room[home] && plates.none { it[0] == b.r && it[1] == b.c }) { b.r = home / cols; b.c = home % cols } }
        pickups(dt, host)
        doors(dt, host)
        for (cr in crystals) if (cr.lit > 0f && !gates.any { it.kind == 'H' && it.opening }) cr.lit -= dt
        bossUpdate(dt, host)
        for (b in bits) { b.age += dt; b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt; b.vy -= 12f * dt }
        bits.removeAll { it.age > 0.8f }
        follow(dt, host)
        // the name of the room as you come into it
        val here = roomAt(px, pz)
        if (here >= 0 && roomName[here] != area) { area = roomName[here]; areaT = 0f }
        prompt = when (val n = nearest()) { null -> null; is DChest -> "Open"; is Gate -> if (n.kind == 'B' && !bigKey) "Look" else if (n.kind == 'L' && keys == 0) "Look" else "Open"; else -> null }
    }

    private fun roomAt(x: Float, z: Float): Int {
        val c = floor(x / T).toInt(); val r = floor(z / T).toInt()
        return if (r in 0 until rows && c in 0 until cols) room[r * cols + c] else -1
    }

    private fun sealed() = bossOn && !bossDead && roomAt(px, pz) == arena

    private fun doors(dt: Float, host: FieldHost) {
        val plated = plates.all { p -> blocks.any { !it.gone && it.slide >= 1f && it.r == p[0] && it.c == p[1] } }
        val shining = crystals.isNotEmpty() && crystals.all { it.lit > 0f }
        for (g in gates) {
            if (!g.opening) {
                val now = when (g.kind) {
                    'D' -> foes.none { !it.dead && homeRoom[it] == g.owner }
                    'G' -> plated
                    'H' -> shining
                    else -> false
                }
                if (now) { g.opening = true; host.sound(5, 0.6f); host.rumble(70, 0.4f)
                    host.say(when (g.kind) { 'D' -> "The bars lift."; 'G' -> "Something heavy grinds open."; else -> "The crystals sing, and the bars lift." }) }
            }
            if (g.opening && g.open < 1f) g.open = min(1f, g.open + dt * 1.4f)
        }
    }

    // =============================================================== pushing blocks

    private fun pushBlocks(dt: Float, host: FieldHost) {
        // which way the stick is pushing, in the room
        var ffx = px - camX; var ffz = pz - camZ
        val fl = hypot(ffx, ffz).coerceAtLeast(1e-4f); ffx /= fl; ffz /= fl
        val mx = -ffz * moveX - ffx * moveY; val mz = ffx * moveX - ffz * moveY
        for (b in blocks) {
            if (b.gone) continue
            if (b.slide < 1f) {
                b.slide = min(1f, b.slide + dt / 0.4f)
                if (b.slide >= 1f && b.sinking) {
                    // into the water: it sinks and becomes a step
                    b.gone = true; sunk.add(b.r * cols + b.c); host.sound(8, 0.5f); host.rumble(90, 0.6f)
                    repeat(12) { bits.add(Bit(b.c * T + 1f, -0.2f, b.r * T + 1f, (rnd.nextFloat() - 0.5f) * 4f, 3f + rnd.nextFloat() * 2f, (rnd.nextFloat() - 0.5f) * 4f, splash)) }
                    host.say(if (lava) "The block sinks into the lava and cools to stone. You can walk on it now." else "The block sinks into the water. You can walk on it now.")
                }
                continue
            }
            val bx = b.c * T + 1f; val bz = b.r * T + 1f
            val dx = bx - px; val dz = bz - pz
            var dc = 0; var dr = 0
            if (abs(dx) > abs(dz) && abs(dz) < 0.6f && abs(dx) < 1.45f && mx * (if (dx > 0) 1f else -1f) > 0.6f) dc = if (dx > 0) 1 else -1
            else if (abs(dz) >= abs(dx) && abs(dx) < 0.6f && abs(dz) < 1.45f && mz * (if (dz > 0) 1f else -1f) > 0.6f) dr = if (dz > 0) 1 else -1
            if ((dc == 0 && dr == 0) || py > 0.3f) { b.push = 0f; continue }
            b.push += dt
            if (b.push < 0.45f) continue
            b.push = 0f
            val nr = b.r + dr; val nc = b.c + dc
            if (nr !in 0 until rows || nc !in 0 until cols) continue
            val ch = cell[nr * cols + nc]
            val free = (ch == '.' || ch == 'P') && pots.none { !it.broken && it.r == nr && it.c == nc } && blocks.none { it !== b && !it.gone && it.r == nr && it.c == nc } &&
                crystals.none { it.r == nr && it.c == nc } && chests.none { it.r == nr && it.c == nc } && torches.none { it[0] == nr && it[1] == nc }
            val water = ch == '~' && (nr * cols + nc) !in sunk
            if (!free && !water) { host.sound(10, 0.2f); continue }
            b.fr = b.r; b.fc = b.c; b.r = nr; b.c = nc; b.slide = 0f; b.sinking = water
            host.sound(10, 0.6f); host.rumble(60, 0.45f)
        }
    }

    // =============================================================== things to open

    private fun nearest(): Any? {
        for (ch in chests) if (!ch.open && hypot(px - (ch.c * T + 1f), pz - (ch.r * T + 1f)) < 1.7f && py > ch.high - 0.4f) return ch
        for (g in gates) if ((g.kind == 'L' || g.kind == 'B') && !g.opening && hypot(px - (g.c * T + 1f), pz - (g.r * T + 1f)) < 2.1f) return g
        return null
    }

    override fun interact(host: FieldHost): Boolean {
        when (val n = nearest()) {
            is DChest -> {
                n.open = true; host.sound(5, 0.7f); host.rumble(50, 0.4f)
                val x = n.c * T + 1f; val z = n.r * T + 1f
                repeat(10) { bits.add(Bit(x, n.high + 0.7f, z, (rnd.nextFloat() - 0.5f) * 3f, 3f + rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 3f, c(0xFFFFE07A))) }
                when (n.kind) {
                    'C' -> { keys++; host.say("A small key! It opens a locked door somewhere in here.") }
                    'X' -> { bigKey = true; host.say("The big key! The guardian's door will open for you now.") }
                    'q' -> { host.glimmers(20); host.say(if (lava) "You found 20 glimmers out on the hot rock." else "You found 20 glimmers on the island.") }
                    else -> { host.glimmers(30); host.say("Tucked up on the ledge: 30 glimmers.") }
                }
            }
            is Gate -> when {
                n.kind == 'L' && keys > 0 -> { keys--; n.opening = true; host.sound(5, 0.6f); host.rumble(60, 0.4f); host.say("The key turns. The door swings open.") }
                n.kind == 'L' -> host.say("Locked. There's a small key in here somewhere.")
                n.kind == 'B' && bigKey -> { n.opening = true; host.sound(8, 0.6f); host.rumble(120, 0.7f); host.say("The big key turns, and the great door groans open.") }
                else -> host.say("A great lock, with something breathing behind it. It needs the big key.")
            }
            else -> return false
        }
        return true
    }

    override fun promptAt(): FloatArray? = when (val n = nearest()) {
        is DChest -> floatArrayOf(n.c * T + 1f, n.high + 1.3f, n.r * T + 1f)
        is Gate -> floatArrayOf(n.c * T + 1f, 3.2f, n.r * T + 1f)
        else -> null
    }

    override fun hitExtra(range: Float, arc: Boolean, host: FieldHost, inArc: (Float, Float, Float) -> Boolean) {
        for (p in pots) if (!p.broken && inArc(p.c * T + 1f, p.r * T + 1f, 0.2f)) {
            p.broken = true; host.sound(6, 0.5f)
            val x = p.c * T + 1f; val z = p.r * T + 1f
            repeat(8) { bits.add(Bit(x, 0.4f, z, (rnd.nextFloat() - 0.5f) * 4f, 2f + rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 4f, c(0xFFB8743E))) }
            val q = rnd.nextFloat()
            if (q < 0.25f) picks.add(Pick(0, x, 0.3f, z, false)) else if (q < 0.75f) picks.add(Pick(1, x, 0.3f, z, false))
        }
        for ((i, cr) in crystals.withIndex()) if (inArc(cr.c * T + 1f, cr.r * T + 1f, 0.3f) && !gates.any { it.kind == 'H' && it.opening }) {
            if (cr.lit <= 0f) host.sound(4, 0.5f + i * 0.1f)
            cr.lit = 9f
        }
        if (bossOn && !bossDead && vulnerable() && inArc(boss.x, boss.y, 0.9f) && boss.flash <= 0f) {
            // the Smith takes a real beating while his hammer's stuck in the floor
            val pw = power(host) * (if (lava && boss.state == 3) 2 else 1)
            bossHp -= pw; boss.hp = bossHp; boss.flash = 0.3f; hitBoss = true
            host.sound(1, 0.8f); host.rumble(50, 0.6f)
            if (bossHp <= 0) { bossDead = true; bossHp = 0; host.rumble(400, 1f); host.sound(8, 1f)
                bossY = 0f
                repeat(24) { bits.add(Bit(boss.x, 1f, boss.y, (rnd.nextFloat() - 0.5f) * 7f, 3f + rnd.nextFloat() * 5f, (rnd.nextFloat() - 0.5f) * 7f, if (lava) c(0xFFFFB04A) else c(0xFF8FD8FF))) }
                host.bossDown() }
        }
    }

    // =============================================================== the Drowned Warden

    private fun vulnerable() = if (lava) boss.state != 4 else boss.state == 0 || boss.state == 1 || boss.state == 2 || (boss.state == 3 && boss.st > 0.5f)
    private fun bossSolid() = bossOn && !bossDead && (if (lava) boss.state != 4 else boss.state != 4 && !(boss.state == 3 && !rising))

    private fun bossUpdate(dt: Float, host: FieldHost) {
        // the waves and spouts it sends out
        val wi = waves.iterator()
        while (wi.hasNext()) {
            val w = wi.next(); w.t += dt
            if (w.spout) {
                if (w.t > 1.1f && !w.hit) { w.hit = true; if (hypot(px - w.x, pz - w.z) < 1.1f) hurt(2, w.x, w.z, host); host.sound(6, 0.4f) }
                if (w.t > 1.7f) wi.remove()
            } else {
                w.rad += dt * 6.5f
                if (!w.hit && abs(hypot(px - w.x, pz - w.z) - w.rad) < 0.45f && py - ground(px, pz, py) < 0.25f) { w.hit = true; hurt(2, w.x, w.z, host) }
                if (w.rad > 11f) wi.remove()
            }
        }
        if (bossDead) { boss.t += dt; if (boss.flash > 0f) boss.flash -= dt; return }
        if (!bossOn) {
            if (roomAt(px, pz) == arena && hypot(px - boss.x, pz - boss.y) < 9f) { bossOn = true; bossT = 0f; host.bossStart() }
            boss.t += dt * 0.3f
            return
        }
        boss.t += dt; bossT += dt
        if (boss.flash > 0f) boss.flash -= dt
        val angry = bossHp <= bossMax / 2
        val sp = if (angry) 1.5f else 1f
        val dx = px - boss.x; val dz = pz - boss.y; val d = hypot(dx, dz).coerceAtLeast(0.01f)
        if (lava) { smithUpdate(dt, host, angry, sp, dx, dz, d); return }
        when (boss.state) {
            0 -> {
                val g = terrain(boss.x + dx / d * 0.6f, boss.y + dz / d * 0.6f)
                if (d > 2f && g > -0.5f) { boss.x += dx / d * 1.3f * sp * dt; boss.y += dz / d * 1.3f * sp * dt }
                if (angry && (bossT * 10f).toInt() % 28 == 0 && waves.count { it.spout } < 3) waves.add(Wave(px, pz, 0f, true))
                if (bossT > 2.8f / sp) { bossT = 0f; if (d < 5f || rnd.nextFloat() < 0.4f) { boss.state = 1; boss.st = 0.7f } else { boss.state = 3; boss.st = 1f; rising = false } }
            }
            1 -> { boss.st -= dt * sp; if (boss.st <= 0f) { boss.state = 2; boss.st = 0.35f; waves.add(Wave(boss.x, boss.y, 1.2f, false)); host.sound(8, 0.8f); host.rumble(160, 0.9f) } }
            2 -> { boss.st -= dt; if (boss.st <= 0f) { boss.state = 0; bossT = 0f } }
            3 -> {
                if (!rising) { boss.st -= dt * 1.1f; if (boss.st <= 0f) { boss.state = 4; boss.st = 1.8f / sp; boss.tx = px; boss.ty = pz } }
                else { boss.st += dt * 1.6f; if (boss.st >= 1f) { boss.st = 1f; boss.state = 0; bossT = 0f; rising = false } }
            }
            4 -> {
                boss.st -= dt
                val tdx = px - boss.tx; val tdz = pz - boss.ty; val td = hypot(tdx, tdz)
                if (td > 0.1f) { boss.tx += tdx / td * min(td, 2.6f * sp * dt); boss.ty += tdz / td * min(td, 2.6f * sp * dt) }
                if (boss.st <= 0f) {
                    // up it comes, right under where you were
                    boss.x = boss.tx; boss.y = boss.ty; boss.state = 3; boss.st = 0f; rising = true
                    host.sound(8, 0.7f); host.rumble(140, 0.8f)
                    if (hypot(px - boss.x, pz - boss.y) < 1.8f) hurt(2, boss.x, boss.y, host)
                    repeat(14) { bits.add(Bit(boss.x, 0.2f, boss.y, (rnd.nextFloat() - 0.5f) * 6f, 4f + rnd.nextFloat() * 3f, (rnd.nextFloat() - 0.5f) * 6f, c(0xFF9FD8FF))) }
                }
            }
        }
        // touching it hurts
        if (boss.state != 4 && d < 1.5f && !(boss.state == 3 && !rising && boss.st < 0.4f)) hurt(1, boss.x, boss.y, host)
    }

    // =============================================================== the Cinder Smith

    /** Walks you down; up close he swings the hammer into the floor (and it sticks: that's your chance); from afar he leaps on you. Hurt him and embers rain. */
    private fun smithUpdate(dt: Float, host: FieldHost, angry: Boolean, sp: Float, dx: Float, dz: Float, d: Float) {
        fun sparks(x: Float, z: Float, n: Int) = repeat(n) { bits.add(Bit(x, 0.2f, z, (rnd.nextFloat() - 0.5f) * 6f, 3f + rnd.nextFloat() * 4f, (rnd.nextFloat() - 0.5f) * 6f, c(0xFFFFB04A))) }
        when (boss.state) {
            0 -> {
                val g = terrain(boss.x + dx / d * 0.7f, boss.y + dz / d * 0.7f)
                if (d > 1.8f && g > -0.5f && g < 0.5f) { boss.x += dx / d * 1.5f * sp * dt; boss.y += dz / d * 1.5f * sp * dt }
                if (bossT > 2.2f / sp) {
                    bossT = 0f
                    if (d < 4.5f || rnd.nextFloat() < 0.3f) { boss.state = 1; boss.st = 0.8f }
                    else { boss.state = 4; leapT = 0f; leapX = boss.x; leapZ = boss.y; boss.tx = px; boss.ty = pz; host.sound(9, 0.9f); host.rumble(60, 0.5f) }
                }
            }
            1 -> {
                boss.st -= dt * sp
                if (boss.st <= 0f) {
                    // down comes the hammer, just in front of him, and a ring of fire runs out from it
                    val hx = boss.x + dx / d * 1.3f; val hz = boss.y + dz / d * 1.3f
                    waves.add(Wave(hx, hz, 0.8f, false)); host.sound(8, 0.9f); host.rumble(180, 1f)
                    if (hypot(px - hx, pz - hz) < 1.3f) hurt(2, hx, hz, host)
                    sparks(hx, hz, 12)
                    boss.state = 3; boss.st = if (angry) 1.3f else 1.8f
                }
            }
            3 -> { boss.st -= dt; if (boss.st <= 0f) { boss.state = 0; bossT = 0f } }
            4 -> {
                leapT += dt * min(sp, 1.25f)
                val k = (leapT / 1.15f).coerceIn(0f, 1f)
                // he steers at you for the first half, then he's committed: get out from under the shadow
                if (k < 0.55f && terrain(px, pz) > -0.45f) { boss.tx = px; boss.ty = pz }
                boss.x = leapX + (boss.tx - leapX) * k; boss.y = leapZ + (boss.ty - leapZ) * k
                bossY = 4f * k * (1f - k) * 3.2f
                if (k >= 1f) {
                    bossY = 0f
                    waves.add(Wave(boss.x, boss.y, 1.2f, false)); host.sound(8, 1f); host.rumble(220, 1f)
                    if (hypot(px - boss.x, pz - boss.y) < 1.9f) hurt(2, boss.x, boss.y, host)
                    sparks(boss.x, boss.y, 16)
                    boss.state = 3; boss.st = 1.4f
                }
            }
        }
        if (angry) { rainT -= dt; if (rainT <= 0f) { rainT = 1.6f; if (waves.count { it.spout } < 3) waves.add(Wave(px + (rnd.nextFloat() - 0.5f) * 1.4f, pz + (rnd.nextFloat() - 0.5f) * 1.4f, 0f, true)) } }
        if (boss.state != 4 && d < 1.5f) hurt(1, boss.x, boss.y, host)
    }

    // =============================================================== drawing

    private val FLOOR = if (lava) c(0xFFC8B4A4) else c(0xFFB8CCC8)
    private val WALLC = if (lava) c(0xFFB89C8C) else c(0xFFA8B8B4)
    private val splash = if (lava) c(0xFFFFA04A) else c(0xFF9FD8FF)

    override fun draw(r: Raster3D, s: ShrineState, host: FieldHost, hero: Boolean) {
        rProj = r
        val fog = if (lava) c(0xFF24100A) else c(0xFF0C1E24)
        if (lava) r.begin(c(0xFF1A0A06), c(0xFF0E0604)) else r.begin(c(0xFF06121A), c(0xFF040A0E))
        val fov = if (r.w > r.h) 0.95f else 1.15f
        if (atX == 0f && atZ == 0f) { atX = px; atY = py + 0.95f; atZ = pz }
        r.look(camX, camY, camZ, atX, atY, atZ, fov)
        r.fog(fog, 9f, 26f, 1f)
        if (lava) { r.ambient(0.42f, 0.3f, 0.26f); r.key(-0.3f, 1f, 0.4f, 0.3f, 0.2f, 0.14f) }
        else { r.ambient(0.3f, 0.38f, 0.42f); r.key(-0.3f, 1f, 0.4f, 0.22f, 0.28f, 0.32f) }
        // the braziers nearest you, and anything that glows
        val near = torches.sortedBy { hypot(it[1] * T + 1f - camX, it[0] * T + 1f - camZ) }
        for ((i, tt) in near.withIndex()) { if (i >= (if (lava) 6 else 8)) break
            val f = 0.88f + 0.12f * sin(t * 13f + i) * sin(t * 7f + i * 2)
            if (lava) r.light(tt[1] * T + 1f, 1.5f, tt[0] * T + 1f, 7f * f, 1.15f * f, 0.7f * f, 0.35f * f)
            else r.light(tt[1] * T + 1f, 1.5f, tt[0] * T + 1f, 7.5f * f, 0.55f * f, 0.85f * f, 1.15f * f) }
        if (lava) {
            // the lava nearest you lights the room from below
            val pools = ArrayList<Int>()
            val cc = floor(px / T).toInt(); val cr = floor(pz / T).toInt()
            for (row in max(0, cr - 6) until min(rows, cr + 7)) for (col in max(0, cc - 6) until min(cols, cc + 7)) { val i = row * cols + col; if (cell[i] == '~' && i !in sunk && (row + col) % 2 == 0) pools.add(i) }
            pools.sortBy { hypot((it % cols) * T + 1f - px, (it / cols) * T + 1f - pz) }
            for ((k, i) in pools.withIndex()) { if (k >= 5) break; val f = 0.85f + 0.15f * sin(t * 3f + i)
                r.light((i % cols) * T + 1f, 0.4f, (i / cols) * T + 1f, 5f * f, 1.2f * f, 0.5f * f, 0.12f * f) }
        }
        for (cr in crystals) if (cr.lit > 0f) { if (lava) r.light(cr.c * T + 1f, 1f, cr.r * T + 1f, 4f, 1.1f, 0.6f, 0.25f) else r.light(cr.c * T + 1f, 1f, cr.r * T + 1f, 4f, 0.4f, 0.9f, 1.1f) }
        if (host.has("lantern")) r.light(px, py + 1.2f, pz, 6f, 1.1f, 0.95f, 0.7f)
        if (bossOn && !bossDead) { if (lava) r.light(boss.x, 1.6f + bossY, boss.y, 5f, 1.1f, 0.55f, 0.2f) else r.light(boss.x, 1.6f, boss.y, 5f, 0.6f, 0.4f, 0.9f) }

        tiles(r)
        things(r, s)
        drawActors(r, s, host, hero)
        if (bossOn || !bossDead) {
            // in the air, his shadow on the floor shows where he'll come down
            if (bossY > 0.05f) { r.lift = 0f; ShrineWorld.shadow(r, boss.tx, boss.ty, 1.4f, 1.2f, 0.3f)
                val pm = r.mode; r.mode = 2; r.ring(boss.tx, 0.04f, boss.ty, 1.5f, 1.75f, dimc(c(0xFFFF7A2A), 0.6f + 0.4f * sin(t * 18f)), 1f, 20); r.mode = pm }
            r.lift = bossY; ShrineWorld.foe(r, s, boss); r.lift = 0f
        }
        // the guardian's shockwaves and the spouts it calls up
        for (w in waves) {
            val pm = r.mode; r.mode = 2
            if (w.spout) {
                val k = (w.t / 1.1f).coerceIn(0f, 1f)
                if (w.t < 1.1f) r.ring(w.x, 0.05f, w.z, 0.9f * k, 1.05f * k, dimc(if (lava) c(0xFFFF8A3A) else c(0xFF6AC8FF), 0.6f + 0.3f * sin(t * 20f)), 1f, 16)
                else { r.mode = pm; r.emissive = true; r.push(); r.translate(w.x, 0f, w.z); r.prism(7, 0.5f, 0f, 0.2f, 2.4f * (1.7f - w.t) / 0.6f, if (lava) c(0xFFFFC870) else c(0xFFB8E8FF)); r.pop(); r.emissive = false }
            } else r.ring(w.x, 0.06f, w.z, w.rad - 0.35f, w.rad + 0.35f, dimc(if (lava) c(0xFFFF9A4A) else c(0xFF8FD8FF), (1f - w.rad / 11f).coerceIn(0f, 1f)), 1f, 32)
            r.mode = pm
        }
        r.finish()
    }

    private fun dimc(a: Int, k: Float): Int {
        fun ch(sh: Int) = (((a shr sh) and 0xff) * k).toInt().coerceIn(0, 255)
        return (0xff shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    private fun hash(a: Int, b: Int): Float { var x = a * 73856093 xor b * 19349663; x = x xor (x ushr 13); x *= 0x5bd1e995; x = x xor (x ushr 15); return (x and 0xFFFFFF) / 16777216f }

    /** Floors, walls, water and ledges near the camera. */
    private fun tiles(r: Raster3D) {
        val cc = floor(camX / T).toInt(); val cr = floor(camZ / T).toInt()
        val reach = 13
        for (row in max(0, cr - reach) until min(rows, cr + reach + 1)) for (col in max(0, cc - reach) until min(cols, cc + reach + 1)) {
            val i = row * cols + col
            val ch = cell[i]
            val x0 = col * T; val z0 = row * T; val x1 = x0 + T; val z1 = z0 + T
            if (hypot(x0 + 1f - camX, z0 + 1f - camZ) > 28f) continue
            if (ch == '#') { walls(r, row, col); continue }
            if (!visible(x0 + 1f, 0.5f, z0 + 1f, 2.2f, 28f)) continue
            val tint = dimc(FLOOR, 0.9f + hash(row, col) * 0.18f)
            val water = ch == '~' && i !in sunk
            val high = if (ch == '^' || ch == 'j' || ch == 'q') LEDGE else 0f
            if (water) {
                // a deep pool: stone sides, a dark bottom, rippling water on top
                r.quad(x0, DEEP, z0, x1, DEEP, z0, x1, DEEP, z1, x0, DEEP, z1, pitBottom)
                r.tex = Tex64.rock
                for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val nr = row + dr; val nc = col + dc
                    if (nr !in 0 until rows || nc !in 0 until cols) continue
                    val nch = cell[nr * cols + nc]
                    if (nch == '#' || (nch == '~' && (nr * cols + nc) !in sunk) || nch == 'n') continue
                    side(r, x0, z0, dr, dc, DEEP, 0f, if (lava) c(0xFF6A4A40) else c(0xFF8AA0A0))
                }
                liquid(r, x0, z0, x1, z1)
                continue
            }
            if (ch == 'n') {
                // a stepping stone standing up out of the water
                r.quad(x0, DEEP, z0, x1, DEEP, z0, x1, DEEP, z1, x0, DEEP, z1, pitBottom)
                r.tex = Tex64.rock; r.texBox(x0 + 0.15f, DEEP, z0 + 0.15f, x1 - 0.15f, 0f, z1 - 0.15f, if (lava) c(0xFF8A7A70) else c(0xFFB0B8B0), if (lava) c(0xFFA89488) else c(0xFFC8D0C8), 0.5f)
                // the thin ring of water (or lava) round the stone
                val wy = -0.32f; val col = if (lava) c(0xFFFFB878) else c(0xFFB8E0F8)
                r.tex = if (lava) Tex64.lava else Tex64.water; r.emissive = lava
                r.texQuad(x0, wy, z0, 0f, 0f, x1, wy, z0, 0.6f, 0f, x1, wy, z0 + 0.15f, 0.6f, 0.05f, x0, wy, z0 + 0.15f, 0f, 0.05f, col)
                r.texQuad(x0, wy, z1 - 0.15f, 0f, 0f, x1, wy, z1 - 0.15f, 0.6f, 0f, x1, wy, z1, 0.6f, 0.05f, x0, wy, z1, 0f, 0.05f, col)
                r.texQuad(x0, wy, z0, 0f, 0f, x0 + 0.15f, wy, z0, 0.05f, 0f, x0 + 0.15f, wy, z1, 0.05f, 0.6f, x0, wy, z1, 0f, 0.6f, col)
                r.texQuad(x1 - 0.15f, wy, z0, 0f, 0f, x1, wy, z0, 0.05f, 0f, x1, wy, z1, 0.05f, 0.6f, x1 - 0.15f, wy, z1, 0f, 0.6f, col)
                r.tex = null; r.emissive = false
                continue
            }
            if (ch in GATES) { r.tex = Tex64.flags; r.texQuad(x0, 0f, z0, x0 * 0.25f, z0 * 0.25f, x1, 0f, z0, x1 * 0.25f, z0 * 0.25f, x1, 0f, z1, x1 * 0.25f, z1 * 0.25f, x0, 0f, z1, x0 * 0.25f, z1 * 0.25f, dimc(tint, 0.85f)); r.tex = null; continue }
            // floor (or the top of a ledge, or a sunk block)
            r.tex = Tex64.flags
            val top = if (i in sunk) (if (lava) c(0xFF6A5A54) else c(0xFF9AA8A0)) else tint
            val xm = x0 + 1f; val zm = z0 + 1f
            r.texQuad(x0, high, z0, x0 * 0.25f, z0 * 0.25f, xm, high, z0, xm * 0.25f, z0 * 0.25f, xm, high, zm, xm * 0.25f, zm * 0.25f, x0, high, zm, x0 * 0.25f, zm * 0.25f, top)
            r.texQuad(xm, high, z0, xm * 0.25f, z0 * 0.25f, x1, high, z0, x1 * 0.25f, z0 * 0.25f, x1, high, zm, x1 * 0.25f, zm * 0.25f, xm, high, zm, xm * 0.25f, zm * 0.25f, top)
            r.texQuad(x0, high, zm, x0 * 0.25f, zm * 0.25f, xm, high, zm, xm * 0.25f, zm * 0.25f, xm, high, z1, xm * 0.25f, z1 * 0.25f, x0, high, z1, x0 * 0.25f, z1 * 0.25f, top)
            r.texQuad(xm, high, zm, xm * 0.25f, zm * 0.25f, x1, high, zm, x1 * 0.25f, zm * 0.25f, x1, high, z1, x1 * 0.25f, z1 * 0.25f, xm, high, z1, xm * 0.25f, z1 * 0.25f, top)
            if (high > 0f) {
                r.tex = Tex64.brick
                for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val nr = row + dr; val nc = col + dc
                    if (nr !in 0 until rows || nc !in 0 until cols) continue
                    val nch = cell[nr * cols + nc]
                    if (nch == '#' || nch == '^' || nch == 'j' || nch == 'q') continue
                    side(r, x0, z0, dr, dc, if (nch == '~') DEEP else 0f, high, WALLC)
                }
            }
            r.tex = null
        }
    }

    private val pitBottom = if (lava) c(0xFF3A0E04) else c(0xFF0A2430)

    /** The surface of a pool: rippling water, or slow lava that glows on its own. */
    private fun liquid(r: Raster3D, x0: Float, z0: Float, x1: Float, z1: Float) {
        val wy = -0.32f
        if (lava) {
            fun lv(x: Float, z: Float) = wy + 0.05f * sin(x * 0.9f + t * 0.8f) * cos(z * 0.8f - t * 0.6f)
            val off = t * 0.015f
            r.tex = Tex64.lava; r.emissive = true
            fun glow(x: Float, z: Float) = dimc(c(0xFFFFC890), 0.82f + 0.18f * sin(x * 0.7f + z * 0.5f + t * 1.7f))
            r.texQuad4(x0, lv(x0, z0), z0, x0 * 0.22f + off, z0 * 0.22f, x1, lv(x1, z0), z0, x1 * 0.22f + off, z0 * 0.22f, x1, lv(x1, z1), z1, x1 * 0.22f + off, z1 * 0.22f, x0, lv(x0, z1), z1, x0 * 0.22f + off, z1 * 0.22f,
                glow(x0, z0), glow(x1, z0), glow(x1, z1), glow(x0, z1))
            r.emissive = false; r.tex = null
            // now and then a bubble swells and pops
            val ph = (t * 0.5f + hash(floor(x0).toInt(), floor(z0).toInt()) * 7f) % 1f
            if (ph < 0.25f && visible(x0 + 1f, 0f, z0 + 1f, 1f, 16f)) { val k = ph / 0.25f; r.emissive = true
                r.ball(x0 + 0.6f + hash(floor(z0).toInt(), 3) * 0.8f, wy, z0 + 0.6f + hash(floor(x0).toInt(), 5) * 0.8f, 0.08f + 0.14f * k, 0.06f + 0.1f * k, 0.08f + 0.14f * k, c(0xFFFFD890), 5, 2); r.emissive = false }
            return
        }
        r.tex = Tex64.water; r.emissive = false
        fun wv(x: Float, z: Float) = wy + 0.04f * sin(x * 1.2f + t * 2f) * cos(z * 1.1f - t * 1.6f)
        val off = t * 0.04f
        r.texQuad4(x0, wv(x0, z0), z0, x0 * 0.3f + off, z0 * 0.3f, x1, wv(x1, z0), z0, x1 * 0.3f + off, z0 * 0.3f, x1, wv(x1, z1), z1, x1 * 0.3f + off, z1 * 0.3f, x0, wv(x0, z1), z1, x0 * 0.3f + off, z1 * 0.3f,
            c(0xFFB8E0F8), c(0xFFC8E8FF), c(0xFFB8E0F8), c(0xFFA8D8F0))
        r.tex = null
    }

    /** One vertical face along the edge of tile (x0, z0) towards (dr, dc), from [y0] up to [y1]. */
    private fun side(r: Raster3D, x0: Float, z0: Float, dr: Int, dc: Int, y0: Float, y1: Float, col: Int) {
        val u = 0.5f
        when {
            dr == 1 -> r.texQuad(x0, y0, z0 + T, 0f, y0 * u, x0 + T, y0, z0 + T, T * u, y0 * u, x0 + T, y1, z0 + T, T * u, y1 * u, x0, y1, z0 + T, 0f, y1 * u, col)
            dr == -1 -> r.texQuad(x0, y0, z0, 0f, y0 * u, x0 + T, y0, z0, T * u, y0 * u, x0 + T, y1, z0, T * u, y1 * u, x0, y1, z0, 0f, y1 * u, col)
            dc == 1 -> r.texQuad(x0 + T, y0, z0, 0f, y0 * u, x0 + T, y0, z0 + T, T * u, y0 * u, x0 + T, y1, z0 + T, T * u, y1 * u, x0 + T, y1, z0, 0f, y1 * u, col)
            else -> r.texQuad(x0, y0, z0, 0f, y0 * u, x0, y0, z0 + T, T * u, y0 * u, x0, y1, z0 + T, T * u, y1 * u, x0, y1, z0, 0f, y1 * u, col)
        }
    }

    /** A wall tile: brick faces wherever it meets open floor, and a dark top. */
    private fun walls(r: Raster3D, row: Int, col: Int) {
        val x0 = col * T; val z0 = row * T
        var any = false
        for ((dr, dc) in arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            val nr = row + dr; val nc = col + dc
            if (nr !in 0 until rows || nc !in 0 until cols || cell[nr * cols + nc] == '#') continue
            if (!any) { if (!visible(x0 + 1f, WALL_H / 2, z0 + 1f, 2.8f, 28f)) return; any = true }
            // faces pointing away from the camera can't be seen
            val fx2 = x0 + 1f + dc * 1f; val fz2 = z0 + 1f + dr * 1f
            if ((camX - fx2) * dc + (camZ - fz2) * dr < 0f) continue
            r.tex = Tex64.brick
            val low = if (cell[nr * cols + nc] == '~') DEEP else 0f
            side(r, x0, z0, dr, dc, low, WALL_H, dimc(WALLC, 0.92f + hash(row + dr, col + dc) * 0.12f))
            r.tex = null
        }
        if (any) { r.tex = Tex64.rock; r.texQuad(x0, WALL_H, z0, 0f, 0f, x0 + T, WALL_H, z0, 1f, 0f, x0 + T, WALL_H, z0 + T, 1f, 1f, x0, WALL_H, z0 + T, 0f, 1f, c(0xFF7A8C88)); r.tex = null }
    }

    private fun things(r: Raster3D, s: ShrineState) {
        // braziers
        for (tt in torches) {
            val x = tt[1] * T + 1f; val z = tt[0] * T + 1f
            if (!visible(x, 1f, z, 1.5f, 26f)) continue
            r.push(); r.translate(x, 0f, z); r.prism(6, 0.2f, 0f, 0.12f, 1.1f, c(0xFF4A5050)); r.translate(0f, 1.1f, 0f); r.prism(8, 0.18f, 0f, 0.36f, 0.24f, c(0xFF5A6060), c(0xFF101818)); r.pop()
            if (lava) ShrineWorld.flame(r, s, x, 1.3f, z, 1.5f, c(0xFFFF7A2A), c(0xFFFFE07A), x + z)
            else ShrineWorld.flame(r, s, x, 1.3f, z, 1.5f, c(0xFF5FB8FF), c(0xFFD8F4FF), x + z)
        }
        for (p in pots) if (!p.broken) { val x = p.c * T + 1f; val z = p.r * T + 1f; if (visible(x, 0.4f, z, 0.8f, 24f)) { s.bombs = false; ShrineWorld.pot(r, s, x, z) } }
        for (ch in chests) {
            val x = ch.c * T + 1f; val z = ch.r * T + 1f
            if (!visible(x, ch.high + 0.4f, z, 1.2f, 26f)) continue
            r.lift = ch.high; ShrineWorld.chest(r, s, x, z, ch.open, if (ch.kind == 'X' || ch.kind == 'C') 2 else 0); r.lift = 0f
        }
        s.exitState = if (gates.any { it.kind == 'H' && it.opening }) 2 else 0
        // the forge's crystals burn orange
        if (lava) { r.tintR = 1.35f; r.tintG = 0.85f; r.tintB = 0.5f }
        for ((k, cr) in crystals.withIndex()) { val x = cr.c * T + 1f; val z = cr.r * T + 1f; if (visible(x, 0.6f, z, 1f, 26f)) ShrineWorld.crystal(r, s, x, z, cr.lit > 0f || s.exitState == 2, cr.lit, k) }
        r.tintR = 1f; r.tintG = 1f; r.tintB = 1f
        for (p in plates) {
            val x = p[1] * T + 1f; val z = p[0] * T + 1f
            if (!visible(x, 0.1f, z, 1.2f, 26f)) continue
            val pressed = blocks.any { !it.gone && it.slide >= 1f && it.r == p[0] && it.c == p[1] }
            r.box(x - 0.85f, 0f, z - 0.85f, x + 0.85f, if (pressed) 0.02f else 0.1f, z + 0.85f, c(0xFF5A6A66), c(0xFF7A8A84))
            r.emissive = pressed; r.ring(x, if (pressed) 0.03f else 0.11f, z, 0.5f, 0.62f, if (pressed) c(0xFFFFE07A) else c(0xFFB08A2A), 1f, 16); r.emissive = false
        }
        r.tex = Tex64.rock
        for (b in blocks) {
            if (b.gone) continue
            val (bx, bz) = blockPos(b)
            if (!visible(bx, 0.8f, bz, 1.6f, 26f)) continue
            val sinkY = if (b.sinking) -b.slide * b.slide * 0.3f else 0f
            ShrineWorld.shadow(r, bx, bz + 0.1f, 1.1f, 1f, 0.6f)
            r.texBox(bx - 0.95f, sinkY, bz - 0.95f, bx + 0.95f, 1.6f + sinkY, bz + 0.95f, c(0xFFA8B8B0), c(0xFFC8D8D0), 0.5f)
            r.tex = null
            for ((ox, oz) in arrayOf(0f to 0.96f, 0f to -0.96f)) { r.push(); r.translate(bx + ox, 0.8f + sinkY, bz + oz); r.rotX(PI.toFloat() / 2); r.ring(0f, 0f, 0f, 0.38f, 0.48f, c(0xFFC8A040), 1f, 14); r.pop() }
            r.tex = Tex64.rock
        }
        r.tex = null
        for (i in sunk) { val x = (i % cols) * T + 1f; val z = (i / cols) * T + 1f; r.ring(x, 0.02f, z, 0.38f, 0.48f, c(0xFFC8A040), 1f, 14) }
        for (g in gates) gate(r, g)
    }

    /** A door in its frame: bars, a locked door, or the guardian's great door. Lifts into the lintel as it opens. */
    private fun gate(r: Raster3D, g: Gate) {
        val x = g.c * T + 1f; val z = g.r * T + 1f
        if (!visible(x, 1.6f, z, 2.2f, 28f)) return
        r.push(); r.translate(x, 0f, z); if (!g.acrossX) r.rotY(PI.toFloat() / 2)
        // the frame: two posts and a lintel, a little proud of the wall
        r.tex = Tex64.brick
        r.texBox(-1f, 0f, -0.95f, -0.72f, WALL_H, 0.95f, c(0xFFB8C4C0), k = 0.5f)
        r.texBox(0.72f, 0f, -0.95f, 1f, WALL_H, 0.95f, c(0xFFB8C4C0), k = 0.5f)
        r.texBox(-1f, 2.6f, -0.95f, 1f, WALL_H, 0.95f, c(0xFFB0BCB8), k = 0.5f)
        r.tex = null
        val lift = g.open * 2.4f
        val shut = g.kind == 'B' && sealed()
        val up = if (shut) 0f else lift
        when (g.kind) {
            'L' -> if (g.open < 1f) {
                r.box(-0.72f, up, -0.12f, 0.72f, 2.6f + up, 0.12f, c(0xFF7A5230), c(0xFF8A6238))
                for (k in 0..2) r.box(-0.72f, up + 0.4f + k * 0.8f, -0.14f, 0.72f, up + 0.5f + k * 0.8f, 0.14f, c(0xFF3A3A3A))
                r.emissive = true; r.box(-0.14f, up + 1.0f, -0.16f, 0.14f, up + 1.4f, 0.16f, c(0xFFE6B84A)); r.emissive = false
            }
            'B' -> if (g.open < 1f || shut) {
                r.box(-0.72f, up, -0.18f, 0.72f, 2.6f + up, 0.18f, c(0xFF2A3A44), c(0xFF3A4A54))
                r.emissive = true
                r.box(-0.74f, up + 1.1f, -0.2f, 0.74f, up + 1.25f, 0.2f, c(0xFFC8A040))
                r.box(-0.3f, up + 1.55f, -0.22f, 0.3f, up + 2.15f, 0.22f, if (lava) c(0xFFFF8A3A) else c(0xFF8FD8FF))
                r.emissive = false
            }
            else -> if (g.open < 1f) {
                val col = when (g.kind) { 'G' -> c(0xFFC8A040); 'H' -> if (lava) c(0xFFFF8A3A) else c(0xFF8FD8FF); else -> c(0xFFC9D2DA) }
                for (k in 0..4) { r.push(); r.translate(-0.56f + k * 0.28f, up, 0f); r.prism(5, 0.05f, 0f, 0.05f, 2.6f, c(0xFFC9D2DA)); r.pop() }
                r.box(-0.72f, up + 1.6f, -0.06f, 0.72f, up + 1.72f, 0.06f, col)
            }
        }
        r.pop()
    }
}
