package dev.ethan.notecard

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * What every 3D place in the Shrine shares: the wanderer running, jumping, rolling, swinging and
 * guarding, the camera following behind, creatures that chase and hit, things to pick up, and the
 * drawing of all of them. The valley ([Field64]) and the dungeons ([Dungeon64]) build on this and
 * say what the ground is, what's solid, and what the jump button talks to.
 *
 * Pure Kotlin, like the rest of the 3D.
 */
abstract class World64(seed: Long) {
    protected fun c(v: Long) = v.toInt()
    /** Creatures further than this from you are let go (the valley makes more; a dungeon keeps its own). */
    protected open val despawn = 32f

    /** The height of the ground itself at (x, z): no rocks or ledges, just the floor. */
    /** The ground the camera keeps above (the valley's hills; a dungeon ignores its walls here). */
    open fun camFloor(x: Float, z: Float): Float = terrain(x, z)
    abstract fun terrain(x: Float, z: Float): Float
    /** The highest thing under (x, z) you could stand on from feet height [feet]. */
    protected abstract fun ground(x: Float, z: Float, feet: Float): Float
    /** Pushes (x, z) out of anything solid at feet height [feet]; returns the new x, z. */
    protected abstract fun solidPush(x0: Float, z0: Float, feet: Float, rad: Float): FloatArray
    /** The jump button near something: talk, open, read, enter. Returns whether it did anything. */
    protected abstract fun interact(host: FieldHost): Boolean
    /** A swing landing on things that aren't creatures (bushes, crystals, boulders). */
    protected open fun hitExtra(range: Float, arc: Boolean, host: FieldHost, inArc: (Float, Float, Float) -> Boolean) {}
    /** Lets a place take the camera over for a moment (the shop). Returns true if it did. */
    protected open fun camHook(dt: Float): Boolean = false
    /** Pickups special to a place (a heart on a rock, a wisp). */
    protected open fun pickupsExtra(host: FieldHost) {}
    /** After the camera's placed: a place with walls pulls it in so it never ends up inside one. */
    protected open fun clipCamera() {}

    /** One frame of play: the stick and buttons have been set. */
    abstract fun update(dt0: Float, host: FieldHost)
    /** Draws the place, the creatures and (if [hero]) the wanderer into [r]. */
    abstract fun draw(r: Raster3D, s: ShrineState, host: FieldHost, hero: Boolean = true)
    /** Keeps the camera (and the place's own clock) going while the game is in a menu or a story beat. */
    open fun idle(dt0: Float) { val dt = dt0.coerceAtMost(0.05f); t += dt; camera(dt) }
    /** Where to put a little marker for what the jump button would act on, or null. */
    open fun promptAt(): FloatArray? = null

    // =============================================================== input, set by the game each frame
    /** The stick: x right, y down, each -1..1. */
    var moveX = 0f; var moveY = 0f
    /** Camera turn to apply (radians), added up by the game and cleared here. */
    var lookX = 0f; var lookY = 0f
    var jumpPressed = false; var itemPressed = false; var recenter = false
    var swordHeld = false; var shieldHeld = false

    // =============================================================== the wanderer
    var px = 48f; var py = 0f; var pz = 52f
    protected var vx = 0f; protected var vy = 0f; protected var vz = 0f
    var fx = 0f; var fz = -1f
    protected var grounded = true
    protected var rollT = 0f
    var inv = 0f; protected set
    var swing = -1f; protected set
    var spin = -1f; protected set
    protected var holdT = -1f
    protected var lastSword = false
    var guarding = false; protected set
    protected var blockFlash = 0f
    var speedFrac = 0f; protected set

    // =============================================================== camera
    var camYaw = 0f; protected set
    protected var camPitch = 0.36f
    protected val camDist = 4.7f
    protected var lookIdle = 9f
    var camX = 0f; protected set
    var camY = 0f; protected set
    var camZ = 0f; protected set
    /** Where the camera looks: you, normally; Mossback's cart while you're shopping. */
    protected var atX = 0f; protected var atY = 0f; protected var atZ = 0f

    var t = 0f; protected set

    /** What the jump button would do here instead of jumping ("Talk", "Open", "Enter", "Read"), or null. */
    var prompt: String? = null; protected set
    /** The name of the place you're in, and how long since it changed (for the name popping up). */
    var area = "Mossback's Camp"; protected set
    var areaT = 0f; protected set

    protected val rnd = java.util.Random(seed)

    protected class Pick(val kind: Int, var x: Float, var y: Float, var z: Float, val float: Boolean) { var t = 0f; var gone = false }

    class Foe(val b: Body3, var hp: Int, val home: Pair<Float, Float>) {
        var y = 0f; var cool = 0f; var kx = 0f; var kz = 0f; var think = 0f; var dirX = 0f; var dirZ = 0f; var dead = false
    }

    protected class Orb(var x: Float, var y: Float, var z: Float, val vx: Float, val vz: Float) { var t = 0f }

    protected class Bit(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, val c: Int) { var age = 0f }

    protected val picks = ArrayList<Pick>()

    val foes = ArrayList<Foe>()

    protected val orbs = ArrayList<Orb>()

    protected val bits = ArrayList<Bit>()

    protected var boom: FloatArray? = null

    protected val boomHit = HashSet<Foe>()

    protected var gooseX = 0f; protected var gooseZ = 0f

    protected val pj = FloatArray(4)

    protected var rProj = Raster3D()

    /** Whether running into a low ledge climbs it and running off over water jumps (the dungeons). */
    protected open val autoJump = false

    protected fun moveHero(dt: Float, host: FieldHost) {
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
        // in the dungeons, running at a low ledge pulls you up onto it, and running off an edge over water jumps
        val running = autoJump && grounded && rollT <= 0f && mag > 0.5f && !guarding && swing < 0f && spin < 0f
        var hop = false
        fun blocked(x: Float, z: Float): Boolean {
            val g = ground(x, z, py)
            if (g > py + 0.6f && g > cur + 0.6f) { if (running && g - py < 1.25f) hop = true; return true }
            if (terrain(x, z) < -0.45f && g < -0.3f && (grounded || !autoJump)) { if (running) { hop = true; return false }; return true }
            return false
        }
        if (blocked(nx, pz)) nx = px
        if (blocked(nx, nz)) nz = pz
        if (hop) { vy = 7.2f; ny = py + vy * dt; grounded = false; host.sound(9, 0.4f) }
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

    protected fun camera(dt: Float) {
        if (camHook(dt)) return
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
        val under = camFloor(camX, camZ) + 0.6f
        if (cy < under) cy = under
        camY += (cy - camY) * min(1f, 10f * dt).let { if (abs(cy - camY) > 3f) 1f else it }
        clipCamera()
        atX = px; atY = py + 0.95f; atZ = pz
    }

    protected fun power(host: FieldHost) = 1 + (if (host.has("whet")) 1 else 0) + (if (host.has("sword")) 1 else 0)

    protected fun reach(host: FieldHost) = 1.5f + (if (host.has("wide")) 0.4f else 0f) + (if (host.has("sword")) 0.2f else 0f)

    fun swingTime(host: FieldHost) = if (host.has("swift")) 0.14f else 0.24f

    protected fun sword(dt: Float, host: FieldHost) {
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

    protected fun hit(range: Float, arc: Boolean, pw: Int, host: FieldHost) {
        fun inArc(x: Float, z: Float, extra: Float): Boolean {
            val dx = x - px; val dz = z - pz; val d = hypot(dx, dz)
            if (d > range + extra) return false
            if (!arc || d < 0.4f) return true
            return (dx * fx + dz * fz) / d > (if (host.has("wide")) -0.2f else 0.2f)
        }
        for (f in foes) if (!f.dead && abs(f.y - py) < 1.6f && inArc(f.b.x, f.b.y, 0.3f)) strike(f, pw, host)
        hitExtra(range, arc, host) { x, z, e -> inArc(x, z, e) }
        for (o in orbs) if (inArc(o.x, o.z, 0f)) o.t = 99f
    }

    protected fun strike(f: Foe, pw: Int, host: FieldHost) {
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

    protected fun hurt(n: Int, fromX: Float, fromZ: Float, host: FieldHost) {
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

    protected fun items(dt: Float, host: FieldHost) {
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

    protected fun visible(x: Float, y: Float, z: Float, rad: Float, far: Float = 36f): Boolean {
        val d = hypot(x - camX, z - camZ)
        if (d > far + rad) return false
        if (!rProj.project(x, y, z, pj)) return d < rad + 1f
        val m = pj[2] * rad
        return pj[0] > -m && pj[0] < rProj.w + m && pj[1] > -m - rProj.h * 0.3f && pj[1] < rProj.h + m
    }

    protected fun effects(r: Raster3D, s: ShrineState) {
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

    val charging get() = holdT > 0.6f

    /** Every creature thinks and moves, and fireballs fly. [night] makes them keener and harder-hitting. */
    protected fun runFoes(dt: Float, host: FieldHost, night: Boolean) {
        val it = foes.iterator()
        while (it.hasNext()) {
            val f = it.next(); val b = f.b
            if (f.dead || hypot(b.x - px, b.y - pz) > despawn || (b.kind == 3 && !night && rnd.nextFloat() < dt * 0.5f)) { it.remove(); continue }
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
            if ((b.kind == 1 && g < 2.5f) || (g > -0.3f && g < f.y + 0.8f && g < 3.5f)) {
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

    protected fun pickups(dt: Float, host: FieldHost) {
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
        pickupsExtra(host)
    }

    /** The creatures, the shots and sparks, the wanderer and the goose, into [r]. */
    protected fun drawActors(r: Raster3D, s: ShrineState, host: FieldHost, hero: Boolean) {
        // creatures
        s.hx = px; s.hy = pz; s.t = t
        for (f in foes) {
            if (!visible(f.b.x, f.y + 0.5f, f.b.y, 1.5f)) continue
            r.lift = f.y + (if (f.b.kind == 1 || f.b.kind == 6 || f.b.kind == 3) 0.3f else 0f)
            ShrineWorld.foe(r, s, f.b)
            r.lift = 0f
        }
        effects(r, s)
        if (!hero) return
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
    }

    /** The goose trots after you, if it came. */
    protected fun follow(dt: Float, host: FieldHost) {
        if (!host.has("goose")) return
        val dx = px - 1.2f * fx - gooseX; val dz = pz - 1.2f * fz - gooseZ; val d = hypot(dx, dz)
        if (d > 8f) { gooseX = px; gooseZ = pz + 1f } else if (d > 0.6f) { gooseX += dx / d * min(d * 3f, 5f) * dt; gooseZ += dz / d * min(d * 3f, 5f) * dt }
    }
}
