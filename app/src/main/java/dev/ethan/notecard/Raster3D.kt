package dev.ethan.notecard

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * A very small 3D renderer, written for the Shrine. No libraries, no GPU: it draws triangles into
 * a low-resolution picture (about the size an old console drew at), which the game then stretches
 * to fit the screen. That's most of where the old-console look comes from.
 *
 * How a frame goes:
 *   begin()   clears the picture and the depth buffer, and forgets last frame's lights
 *   look()    puts the camera somewhere
 *   light()   adds point lights (torches, lava, the lantern)
 *   tri()     and the shapes built on it (box, prism, cone, ball...) draw solid triangles,
 *             lit as they go; shadows and glows are queued and drawn last
 *   finish()  draws the queued shadows (darkening) and glows (adding light)
 * Then [px] holds the picture, one colour per pixel.
 *
 * Coordinates: x goes east, z goes south (towards the camera), y goes up. One unit is one floor tile.
 * Everything here is pure Kotlin so it can be tested off the phone.
 */
class Raster3D {
    var w = 0; private set
    var h = 0; private set
    /** The picture: w × h colours, 0xAARRGGBB. */
    var px = IntArray(0); private set
    private var zb = FloatArray(0)

    fun size(nw: Int, nh: Int) {
        if (nw == w && nh == h) return
        w = maxOf(8, nw); h = maxOf(8, nh); px = IntArray(w * h); zb = FloatArray(w * h)
    }

    // ------------------------------------------------------------------ the camera
    private var ex = 0f; private var ey = 0f; private var ez = 0f
    private var rx = 1f; private var ry = 0f; private var rz = 0f
    private var ux = 0f; private var uy = 1f; private var uz = 0f
    private var fx = 0f; private var fy = 0f; private var fz = -1f
    var focal = 100f; private set
    var cx = 0f; private set
    var cy = 0f; private set
    val eyeX get() = ex
    val eyeY get() = ey
    val eyeZ get() = ez

    /** Points the camera from (eyeX, eyeY, eyeZ) at (atX, atY, atZ). [fovY] is the vertical field of view in radians; [shiftY] moves the picture's centre down by that many pixels. */
    fun look(eyeX: Float, eyeY: Float, eyeZ: Float, atX: Float, atY: Float, atZ: Float, fovY: Float, shiftY: Float = 0f, roll: Float = 0f) {
        ex = eyeX; ey = eyeY; ez = eyeZ
        var dx = atX - eyeX; var dy = atY - eyeY; var dz = atZ - eyeZ
        var l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); dx /= l; dy /= l; dz /= l
        fx = dx; fy = dy; fz = dz
        // right = forward × up(0,1,0)
        var ax = -fz; var az = fx
        l = sqrt(ax * ax + az * az).coerceAtLeast(1e-5f); ax /= l; az /= l
        rx = ax; ry = 0f; rz = az
        // up = right × forward
        ux = ry * fz - rz * fy; uy = rz * fx - rx * fz; uz = rx * fy - ry * fx
        if (roll != 0f) {
            val c = cos(roll); val s = sin(roll)
            val nrx = rx * c + ux * s; val nry = ry * c + uy * s; val nrz = rz * c + uz * s
            val nux = ux * c - rx * s; val nuy = uy * c - ry * s; val nuz = uz * c - rz * s
            rx = nrx; ry = nry; rz = nrz; ux = nux; uy = nuy; uz = nuz
        }
        focal = h / 2f / tan(fovY / 2f)
        cx = w / 2f; cy = h / 2f + shiftY
    }

    /** Where a point lands on the picture: out[0], out[1] in pixels, out[2] how many pixels one unit is there, out[3] its depth. False if it's behind the camera. */
    fun project(x: Float, y: Float, z: Float, out: FloatArray): Boolean {
        val dx = x - ex; val dy = y - ey; val dz = z - ez
        val vz = dx * fx + dy * fy + dz * fz
        if (vz < NEAR) return false
        val vx = dx * rx + dy * ry + dz * rz; val vy = dx * ux + dy * uy + dz * uz
        out[0] = cx + focal * vx / vz; out[1] = cy - focal * vy / vz; out[2] = focal / vz; out[3] = vz
        return true
    }

    // ------------------------------------------------------------------ fog and light
    var fogR = 0f; var fogG = 0f; var fogB = 0f
    var fogNear = 10f; var fogFar = 30f; var fogMax = 1f
    fun fog(col: Int, near: Float, far: Float, maxAmount: Float = 1f) {
        fogR = ((col shr 16) and 255).toFloat(); fogG = ((col shr 8) and 255).toFloat(); fogB = (col and 255).toFloat()
        fogNear = near; fogFar = far; fogMax = maxAmount
    }

    var ambR = 0.4f; var ambG = 0.4f; var ambB = 0.4f
    private var kx = 0f; private var ky = 1f; private var kz = 0f
    var keyR = 0.5f; var keyG = 0.5f; var keyB = 0.5f
    fun ambient(r: Float, g: Float, b: Float) { ambR = r; ambG = g; ambB = b }
    /** A light from far away, shining from the direction (x, y, z). */
    fun key(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
        val l = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f); kx = x / l; ky = y / l; kz = z / l; keyR = r; keyG = g; keyB = b
    }

    private val lx = FloatArray(MAX_LIGHTS); private val ly = FloatArray(MAX_LIGHTS); private val lz = FloatArray(MAX_LIGHTS)
    private val lrad = FloatArray(MAX_LIGHTS); private val lr = FloatArray(MAX_LIGHTS); private val lg = FloatArray(MAX_LIGHTS); private val lb = FloatArray(MAX_LIGHTS)
    var lights = 0; private set
    /** A point light that fades to nothing at [radius]. Colours are 0..1 and can go over 1 for a bright light. */
    fun light(x: Float, y: Float, z: Float, radius: Float, r: Float, g: Float, b: Float) {
        if (lights >= MAX_LIGHTS) return
        lx[lights] = x; ly[lights] = y; lz[lights] = z; lrad[lights] = radius; lr[lights] = r; lg[lights] = g; lb[lights] = b; lights++
    }

    // ------------------------------------------------------------------ how things are drawn
    /** Unlit: the colour as given (flames, glowing eyes). */
    var emissive = false
    /** Everything drawn while this is on comes out white (a hit flash). */
    var flashWhite = false
    /** Multiplies every lit colour (a frosty tint, say). 1 is no change. */
    var tintR = 1f; var tintG = 1f; var tintB = 1f
    /** 0 solid, 1 shadow (darkens what's under it by the colour), 2 glow (adds the colour). */
    var mode = 0
    /** Glows and shapes drawn while this is on ignore the fog (the sun, the moon, stars). */
    var noFog = false
    /** Raises everything drawn by this much, transform or not (glows too). Lets models made for a flat floor stand on a hill. */
    var lift = 0f
    /** The texture [texTri] and [texQuad] paint with. */
    var tex: Tex? = null

    // ------------------------------------------------------------------ the transform stack
    private val st = FloatArray(24 * 12)
    private var sp = 0
    private val m = FloatArray(12)

    fun identity() { java.util.Arrays.fill(m, 0f); m[0] = 1f; m[5] = 1f; m[10] = 1f; sp = 0 }
    fun push() { if (sp < 24) { System.arraycopy(m, 0, st, sp * 12, 12); sp++ } }
    fun pop() { if (sp > 0) { sp--; System.arraycopy(st, sp * 12, m, 0, 12) } }
    fun translate(x: Float, y: Float, z: Float) {
        m[3] += m[0] * x + m[1] * y + m[2] * z; m[7] += m[4] * x + m[5] * y + m[6] * z; m[11] += m[8] * x + m[9] * y + m[10] * z
    }
    /** Turns about the up axis: a turn of [a] takes +z (facing the camera) towards +x. */
    fun rotY(a: Float) {
        if (a == 0f) return
        val c = cos(a); val s = sin(a)
        for (r in 0..2) { val o = r * 4; val c0 = m[o]; val c2 = m[o + 2]; m[o] = c0 * c - c2 * s; m[o + 2] = c0 * s + c2 * c }
    }
    fun rotX(a: Float) {
        if (a == 0f) return
        val c = cos(a); val s = sin(a)
        for (r in 0..2) { val o = r * 4; val c1 = m[o + 1]; val c2 = m[o + 2]; m[o + 1] = c1 * c + c2 * s; m[o + 2] = -c1 * s + c2 * c }
    }
    fun rotZ(a: Float) {
        if (a == 0f) return
        val c = cos(a); val s = sin(a)
        for (r in 0..2) { val o = r * 4; val c0 = m[o]; val c1 = m[o + 1]; m[o] = c0 * c + c1 * s; m[o + 1] = -c0 * s + c1 * c }
    }
    fun scale(x: Float, y: Float, z: Float) {
        for (r in 0..2) { val o = r * 4; m[o] *= x; m[o + 1] *= y; m[o + 2] *= z }
    }
    fun scale(k: Float) = scale(k, k, k)

    // ------------------------------------------------------------------ the frame
    private var shade = FloatArray(18 * 256); private var nShade = 0
    private var glow = FloatArray(18 * 256); private var nGlow = 0
    var tris = 0; private set

    /** Clears to a gradient from [top] to [bottom], and starts a new frame. */
    fun begin(top: Int, bottom: Int) {
        val tr = (top shr 16) and 255; val tg = (top shr 8) and 255; val tb = top and 255
        val br = (bottom shr 16) and 255; val bg = (bottom shr 8) and 255; val bb = bottom and 255
        for (y in 0 until h) {
            val k = y / (h - 1f)
            val c = (0xFF shl 24) or ((tr + (br - tr) * k).toInt() shl 16) or ((tg + (bg - tg) * k).toInt() shl 8) or (tb + (bb - tb) * k).toInt()
            java.util.Arrays.fill(px, y * w, y * w + w, c)
        }
        java.util.Arrays.fill(zb, 0f)
        nShade = 0; nGlow = 0; lights = 0; tris = 0
        emissive = false; flashWhite = false; tintR = 1f; tintG = 1f; tintB = 1f; mode = 0; noFog = false; tex = null; lift = 0f
        identity()
    }

    /** Clears to a sky: [top] at the top of the picture, blending into [horizon] by row [y0], and [horizon] from there down. Starts a new frame. */
    fun beginSky(top: Int, horizon: Int, y0: Float) {
        begin(top, horizon)
        val tr = (top shr 16) and 255; val tg = (top shr 8) and 255; val tb = top and 255
        val hr = (horizon shr 16) and 255; val hg = (horizon shr 8) and 255; val hb = horizon and 255
        for (y in 0 until h) {
            val k = if (y0 <= 1f) 1f else (y / y0).coerceIn(0f, 1f)
            val e = k * k
            val c = (0xFF shl 24) or ((tr + (hr - tr) * e).toInt() shl 16) or ((tg + (hg - tg) * e).toInt() shl 8) or (tb + (hb - tb) * e).toInt()
            java.util.Arrays.fill(px, y * w, y * w + w, c)
        }
    }

    /** Draws the queued shadows, then the queued glows. */
    fun finish() {
        for (i in 0 until nShade) raster(shade, i * 18, 1)
        for (i in 0 until nGlow) raster(glow, i * 18, 2)
        nShade = 0; nGlow = 0
    }

    // ------------------------------------------------------------------ triangles
    private val wv = FloatArray(9)
    private val col = FloatArray(9)
    private val lit = FloatArray(3)

    /** A flat triangle in the current transform, in one colour. */
    fun tri(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, c: Int) = tri3(x0, y0, z0, x1, y1, z1, x2, y2, z2, c, c, c)

    /** A triangle with a colour at each corner (blended across it). */
    fun tri3(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, c0: Int, c1: Int, c2: Int) {
        xf(x0, y0, z0, 0); xf(x1, y1, z1, 3); xf(x2, y2, z2, 6)
        // face normal, turned to face the camera so both sides light properly
        val ax = wv[3] - wv[0]; val ay = wv[4] - wv[1]; val az = wv[5] - wv[2]
        val bx = wv[6] - wv[0]; val by = wv[7] - wv[1]; val bz = wv[8] - wv[2]
        var nx = ay * bz - az * by; var ny = az * bx - ax * bz; var nz = ax * by - ay * bx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        if (l < 1e-9f) return
        nx /= l; ny /= l; nz /= l
        if (nx * (ex - wv[0]) + ny * (ey - wv[1]) + nz * (ez - wv[2]) < 0f) { nx = -nx; ny = -ny; nz = -nz }
        for (k in 0..2) {
            val cc = if (k == 0) c0 else if (k == 1) c1 else c2
            shadeVertex(wv[k * 3], wv[k * 3 + 1], wv[k * 3 + 2], nx, ny, nz, cc)
            col[k * 3] = lit[0]; col[k * 3 + 1] = lit[1]; col[k * 3 + 2] = lit[2]
        }
        emit(wv, col, mode)
    }

    /** A smooth triangle: lit with a normal at each corner (in the shape's own space), so rounded things look rounded. */
    fun triN(x0: Float, y0: Float, z0: Float, a0: Float, b0: Float, c0: Float,
             x1: Float, y1: Float, z1: Float, a1: Float, b1: Float, c1: Float,
             x2: Float, y2: Float, z2: Float, a2: Float, b2: Float, c2: Float, col: Int) {
        if (!smoothShapes || mode != 0 || emissive || flashWhite) { tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, col); return }
        xf(x0, y0, z0, 0); xf(x1, y1, z1, 3); xf(x2, y2, z2, 6)
        for (k in 0..2) {
            val nx0 = if (k == 0) a0 else if (k == 1) a1 else a2
            val ny0 = if (k == 0) b0 else if (k == 1) b1 else b2
            val nz0 = if (k == 0) c0 else if (k == 1) c1 else c2
            // turn the normal with the shape (good enough for gentle squashing)
            var nx = m[0] * nx0 + m[1] * ny0 + m[2] * nz0; var ny = m[4] * nx0 + m[5] * ny0 + m[6] * nz0; var nz = m[8] * nx0 + m[9] * ny0 + m[10] * nz0
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f); nx /= l; ny /= l; nz /= l
            shadeVertex(wv[k * 3], wv[k * 3 + 1], wv[k * 3 + 2], nx, ny, nz, col)
            this.col[k * 3] = lit[0]; this.col[k * 3 + 1] = lit[1]; this.col[k * 3 + 2] = lit[2]
        }
        emit(wv, this.col, mode)
    }

    /** Whether balls and columns are smooth-shaded (the default) or faceted. */
    var smoothShapes = true

    fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, c: Int) {
        tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, c); tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, c)
    }

    fun quad4(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, c0: Int, c1: Int, c2: Int, c3: Int) {
        tri3(x0, y0, z0, x1, y1, z1, x2, y2, z2, c0, c1, c2); tri3(x0, y0, z0, x2, y2, z2, x3, y3, z3, c0, c2, c3)
    }

    private fun xf(x: Float, y: Float, z: Float, o: Int) {
        wv[o] = m[0] * x + m[1] * y + m[2] * z + m[3]
        wv[o + 1] = m[4] * x + m[5] * y + m[6] * z + m[7] + lift
        wv[o + 2] = m[8] * x + m[9] * y + m[10] * z + m[11]
    }

    /** Lights one corner: ambient, the far key light, and the point lights near it. Leaves 0..255 colours in [lit]. */
    private fun shadeVertex(px0: Float, py0: Float, pz0: Float, nx: Float, ny: Float, nz: Float, c: Int) {
        var cr = ((c shr 16) and 255).toFloat(); var cg = ((c shr 8) and 255).toFloat(); var cb = (c and 255).toFloat()
        if (flashWhite) { lit[0] = 250f; lit[1] = 250f; lit[2] = 250f; return }
        if (mode != 0 || emissive) { lit[0] = cr; lit[1] = cg; lit[2] = cb; return }
        cr *= tintR; cg *= tintG; cb *= tintB
        var r = ambR; var g = ambG; var b = ambB
        val kd = nx * kx + ny * ky + nz * kz
        if (kd > 0f) { r += keyR * kd; g += keyG * kd; b += keyB * kd }
        for (i in 0 until lights) {
            val dx = lx[i] - px0; val dy = ly[i] - py0; val dz = lz[i] - pz0
            val d2 = dx * dx + dy * dy + dz * dz
            val rad = lrad[i]
            if (d2 >= rad * rad) continue
            val d = sqrt(d2).coerceAtLeast(1e-4f)
            val att = 1f - d / rad
            // a soft wrap, so faces side-on to a torch still pick some up
            val nd = ((nx * dx + ny * dy + nz * dz) / d + 0.35f) / 1.35f
            if (nd <= 0f) continue
            val k = att * att * nd
            r += lr[i] * k; g += lg[i] * k; b += lb[i] * k
        }
        lit[0] = cr * r; lit[1] = cg * g; lit[2] = cb * b
    }

    private val cv = FloatArray(4 * 6)
    private val tmp = FloatArray(18)

    /** Takes three world-space corners with colours, applies fog, clips at the camera, and draws or queues them. */
    private fun emit(wp: FloatArray, cc: FloatArray, md: Int) {
        tris++
        // to the camera's view
        var behind = 0
        for (k in 0..2) {
            val dx = wp[k * 3] - ex; val dy = wp[k * 3 + 1] - ey; val dz = wp[k * 3 + 2] - ez
            val vz = dx * fx + dy * fy + dz * fz
            val o = k * 6
            cv[o] = dx * rx + dy * ry + dz * rz; cv[o + 1] = dx * ux + dy * uy + dz * uz; cv[o + 2] = vz
            var f = if (noFog) 0f else ((vz - fogNear) / (fogFar - fogNear)).coerceIn(0f, fogMax)
            var r = cc[k * 3]; var g = cc[k * 3 + 1]; var b = cc[k * 3 + 2]
            when (md) {
                0 -> { r += (fogR - r) * f; g += (fogG - g) * f; b += (fogB - b) * f }
                1 -> { f = f.coerceAtMost(1f); r += (255f - r) * f; g += (255f - g) * f; b += (255f - b) * f }
                else -> { r *= 1f - f; g *= 1f - f; b *= 1f - f }
            }
            cv[o + 3] = r.coerceIn(0f, 254.6f); cv[o + 4] = g.coerceIn(0f, 254.6f); cv[o + 5] = b.coerceIn(0f, 254.6f)
            if (vz < NEAR) behind++
        }
        if (behind == 3) return
        if (behind == 0) { put(cv, 0, cv, 6, cv, 12, md); return }
        // clip against the near plane: up to four corners come out
        var n = 0
        val out = clipBuf
        for (k in 0..2) {
            val a = k * 6; val b = ((k + 1) % 3) * 6
            val za = cv[a + 2]; val zb2 = cv[b + 2]
            if (za >= NEAR) { System.arraycopy(cv, a, out, n * 6, 6); n++ }
            if ((za >= NEAR) != (zb2 >= NEAR)) {
                val t = (NEAR - za) / (zb2 - za)
                for (j in 0..5) out[n * 6 + j] = cv[a + j] + (cv[b + j] - cv[a + j]) * t
                n++
            }
        }
        if (n >= 3) put(out, 0, out, 6, out, 12, md)
        if (n == 4) put(out, 0, out, 12, out, 18, md)
    }
    private val clipBuf = FloatArray(6 * 4)

    private fun put(a: FloatArray, ao: Int, b: FloatArray, bo: Int, c: FloatArray, co: Int, md: Int) {
        corner(0, a, ao); corner(1, b, bo); corner(2, c, co)
        when (md) {
            0 -> raster(tmp, 0, 0)
            1 -> { if ((nShade + 1) * 18 > shade.size) shade = shade.copyOf(shade.size * 2); System.arraycopy(tmp, 0, shade, nShade * 18, 18); nShade++ }
            else -> { if ((nGlow + 1) * 18 > glow.size) glow = glow.copyOf(glow.size * 2); System.arraycopy(tmp, 0, glow, nGlow * 18, 18); nGlow++ }
        }
    }

    /** One corner onto the picture: from the camera's view to pixels and 1/depth. */
    private fun corner(i: Int, src: FloatArray, so: Int) {
        val vz = src[so + 2]
        tmp[i * 6] = cx + focal * src[so] / vz
        tmp[i * 6 + 1] = cy - focal * src[so + 1] / vz
        tmp[i * 6 + 2] = 1f / vz
        tmp[i * 6 + 3] = src[so + 3]; tmp[i * 6 + 4] = src[so + 4]; tmp[i * 6 + 5] = src[so + 5]
    }

    /** Fills one screen-space triangle: x, y, 1/z, r, g, b at each corner, starting at [o]. */
    private fun raster(v: FloatArray, o: Int, md: Int) {
        var ax = v[o]; var ay = v[o + 1]; var az = v[o + 2]; var ar = v[o + 3]; var ag = v[o + 4]; var ab = v[o + 5]
        var bx = v[o + 6]; var by = v[o + 7]; var bz = v[o + 8]; var br = v[o + 9]; var bg = v[o + 10]; var bb = v[o + 11]
        var qx = v[o + 12]; var qy = v[o + 13]; var qz = v[o + 14]; var qr = v[o + 15]; var qg = v[o + 16]; var qb = v[o + 17]
        var area = (bx - ax) * (qy - ay) - (by - ay) * (qx - ax)
        if (!(area > 1e-6f || area < -1e-6f)) return
        if (area < 0f) {
            var t = bx; bx = qx; qx = t; t = by; by = qy; qy = t; t = bz; bz = qz; qz = t
            t = br; br = qr; qr = t; t = bg; bg = qg; qg = t; t = bb; bb = qb; qb = t
            area = -area
        }
        val minX = max(0, ceil(min(ax, min(bx, qx)) - 0.5f).toInt())
        val maxX = min(w - 1, floor(max(ax, max(bx, qx)) - 0.5f).toInt())
        val minY = max(0, ceil(min(ay, min(by, qy)) - 0.5f).toInt())
        val maxY = min(h - 1, floor(max(ay, max(by, qy)) - 0.5f).toInt())
        if (minX > maxX || minY > maxY) return
        // edge functions and how they change per pixel
        val d0x = -(qy - by); val d0y = qx - bx
        val d1x = -(ay - qy); val d1y = ax - qx
        val d2x = -(by - ay); val d2y = bx - ax
        val inv = 1f / area
        // depth and colour change this much per pixel to the right (each row starts fresh from the edges)
        val zdx = (d0x * az + d1x * bz + d2x * qz) * inv
        val rdx = (d0x * ar + d1x * br + d2x * qr) * inv
        val gdx = (d0x * ag + d1x * bg + d2x * qg) * inv
        val bdx = (d0x * ab + d1x * bb + d2x * qb) * inv
        val sx = minX + 0.5f; val sy = minY + 0.5f
        var e0r = (qx - bx) * (sy - by) - (qy - by) * (sx - bx)
        var e1r = (ax - qx) * (sy - qy) - (ay - qy) * (sx - qx)
        var e2r = (bx - ax) * (sy - ay) - (by - ay) * (sx - ax)
        val span = maxX - minX
        for (y in minY..maxY) {
            // where this row is inside all three edges
            var lo = 0; var hi = span
            if (d0x > 0f) lo = max(lo, ceil(-e0r / d0x).toInt()) else if (d0x < 0f) hi = min(hi, floor(-e0r / d0x).toInt()) else if (e0r < 0f) hi = -1
            if (d1x > 0f) lo = max(lo, ceil(-e1r / d1x).toInt()) else if (d1x < 0f) hi = min(hi, floor(-e1r / d1x).toInt()) else if (e1r < 0f) hi = -1
            if (d2x > 0f) lo = max(lo, ceil(-e2r / d2x).toInt()) else if (d2x < 0f) hi = min(hi, floor(-e2r / d2x).toInt()) else if (e2r < 0f) hi = -1
            if (lo <= hi) {
                val w0 = (e0r + d0x * lo) * inv; val w1 = (e1r + d1x * lo) * inv; val w2 = 1f - w0 - w1
                var z = w0 * az + w1 * bz + w2 * qz
                var r = w0 * ar + w1 * br + w2 * qr
                var g = w0 * ag + w1 * bg + w2 * qg
                var b = w0 * ab + w1 * bb + w2 * qb
                var i = y * w + minX + lo
                val end = y * w + minX + hi
                when (md) {
                    0 -> while (i <= end) {
                        if (z > zb[i]) {
                            zb[i] = z
                            px[i] = -0x1000000 or (cl(r) shl 16) or (cl(g) shl 8) or cl(b)
                        }
                        z += zdx; r += rdx; g += gdx; b += bdx; i++
                    }
                    1 -> while (i <= end) {
                        if (z > zb[i]) {
                            val c = px[i]
                            px[i] = -0x1000000 or ((((c shr 16) and 255) * cl(r) shr 8) shl 16) or ((((c shr 8) and 255) * cl(g) shr 8) shl 8) or ((c and 255) * cl(b) shr 8)
                        }
                        z += zdx; r += rdx; g += gdx; b += bdx; i++
                    }
                    else -> while (i <= end) {
                        if (z > zb[i]) {
                            val c = px[i]
                            val nr = min(255, ((c shr 16) and 255) + cl(r)); val ng = min(255, ((c shr 8) and 255) + cl(g)); val nb = min(255, (c and 255) + cl(b))
                            px[i] = -0x1000000 or (nr shl 16) or (ng shl 8) or nb
                        }
                        z += zdx; r += rdx; g += gdx; b += bdx; i++
                    }
                }
            }
            e0r += d0y; e1r += d1y; e2r += d2y
        }
    }

    private fun cl(v: Float): Int { val i = v.toInt(); return if (i < 0) 0 else if (i > 255) 255 else i }

    // ------------------------------------------------------------------ textured triangles
    //
    // A textured triangle carries a texture position (u, v) at each corner, counted in whole
    // repeats of [tex], so u = 3 means three copies across. Its colour tints the texture and is lit
    // like anything else, and the texture is smoothed between texels the way old consoles did.

    private val tuv = FloatArray(6)
    /** When on, [texQuad4] lights its corners with the normals in [qn] (x, y, z for each of the four corners) instead of the flat face: smooth hills. */
    var smooth = false
    val qn = FloatArray(12)
    private var qa = 0; private var qb = 1; private var qc = 2

    /** A triangle painted with [tex], tinted by [c] and lit. */
    fun texTri(x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
               x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, c: Int) = texTri3(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, c, c, c)

    fun texTri3(x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
                x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, c0: Int, c1: Int, c2: Int) {
        if (tex == null || mode != 0) { tri3(x0, y0, z0, x1, y1, z1, x2, y2, z2, c0, c1, c2); return }
        xf(x0, y0, z0, 0); xf(x1, y1, z1, 3); xf(x2, y2, z2, 6)
        val ax = wv[3] - wv[0]; val ay = wv[4] - wv[1]; val az = wv[5] - wv[2]
        val bx = wv[6] - wv[0]; val by = wv[7] - wv[1]; val bz = wv[8] - wv[2]
        var nx = ay * bz - az * by; var ny = az * bx - ax * bz; var nz = ax * by - ay * bx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        if (l < 1e-9f) return
        nx /= l; ny /= l; nz /= l
        if (nx * (ex - wv[0]) + ny * (ey - wv[1]) + nz * (ez - wv[2]) < 0f) { nx = -nx; ny = -ny; nz = -nz }
        for (k in 0..2) {
            val cc = if (k == 0) c0 else if (k == 1) c1 else c2
            if (smooth) { val q = (if (k == 0) qa else if (k == 1) qb else qc) * 3; shadeVertex(wv[k * 3], wv[k * 3 + 1], wv[k * 3 + 2], qn[q], qn[q + 1], qn[q + 2], cc) }
            else shadeVertex(wv[k * 3], wv[k * 3 + 1], wv[k * 3 + 2], nx, ny, nz, cc)
            // textured colours are stored at half, so a light brighter than white can still show
            col[k * 3] = lit[0] * 0.5f; col[k * 3 + 1] = lit[1] * 0.5f; col[k * 3 + 2] = lit[2] * 0.5f
        }
        tuv[0] = u0; tuv[1] = v0; tuv[2] = u1; tuv[3] = v1; tuv[4] = u2; tuv[5] = v2
        emitTex(wv, col, tuv)
    }

    fun texQuad(x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
                x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, c: Int) {
        texTri(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, c)
        texTri(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, c)
    }

    fun texQuad4(x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
                 x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, c0: Int, c1: Int, c2: Int, c3: Int) {
        qa = 0; qb = 1; qc = 2
        texTri3(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, c0, c1, c2)
        qa = 0; qb = 2; qc = 3
        texTri3(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, c0, c2, c3)
        qa = 0; qb = 1; qc = 2
    }

    /** A textured box: each face gets the texture once per unit of its size (times [k]). [top] tints the top face. */
    fun texBox(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, c: Int, top: Int = c, k: Float = 1f) {
        val w = (x1 - x0) * k; val d = (z1 - z0) * k; val h = (y1 - y0) * k
        texQuad(x0, y1, z0, 0f, 0f, x1, y1, z0, w, 0f, x1, y1, z1, w, d, x0, y1, z1, 0f, d, top)
        texQuad(x0, y0, z1, 0f, h, x1, y0, z1, w, h, x1, y1, z1, w, 0f, x0, y1, z1, 0f, 0f, c)
        texQuad(x0, y0, z0, 0f, h, x1, y0, z0, w, h, x1, y1, z0, w, 0f, x0, y1, z0, 0f, 0f, c)
        texQuad(x0, y0, z0, 0f, h, x0, y0, z1, d, h, x0, y1, z1, d, 0f, x0, y1, z0, 0f, 0f, c)
        texQuad(x1, y0, z0, 0f, h, x1, y0, z1, d, h, x1, y1, z1, d, 0f, x1, y1, z0, 0f, 0f, c)
    }

    private val tcv = FloatArray(3 * 9)
    private val tclip = FloatArray(4 * 9)
    private val ttmp = FloatArray(3 * 9)

    private fun emitTex(wp: FloatArray, cc: FloatArray, uv: FloatArray) {
        tris++
        var behind = 0
        for (k in 0..2) {
            val dx = wp[k * 3] - ex; val dy = wp[k * 3 + 1] - ey; val dz = wp[k * 3 + 2] - ez
            val vz = dx * fx + dy * fy + dz * fz
            val o = k * 9
            tcv[o] = dx * rx + dy * ry + dz * rz; tcv[o + 1] = dx * ux + dy * uy + dz * uz; tcv[o + 2] = vz
            tcv[o + 3] = cc[k * 3].coerceIn(0f, 254.6f); tcv[o + 4] = cc[k * 3 + 1].coerceIn(0f, 254.6f); tcv[o + 5] = cc[k * 3 + 2].coerceIn(0f, 254.6f)
            tcv[o + 6] = uv[k * 2]; tcv[o + 7] = uv[k * 2 + 1]
            tcv[o + 8] = if (noFog) 0f else ((vz - fogNear) / (fogFar - fogNear)).coerceIn(0f, fogMax)
            if (vz < NEAR) behind++
        }
        if (behind == 3) return
        if (behind == 0) { putTex(tcv, 0, 9, 18); return }
        var n = 0
        for (k in 0..2) {
            val a = k * 9; val b = ((k + 1) % 3) * 9
            val za = tcv[a + 2]; val zb2 = tcv[b + 2]
            if (za >= NEAR) { System.arraycopy(tcv, a, tclip, n * 9, 9); n++ }
            if ((za >= NEAR) != (zb2 >= NEAR)) {
                val t = (NEAR - za) / (zb2 - za)
                for (j in 0..8) tclip[n * 9 + j] = tcv[a + j] + (tcv[b + j] - tcv[a + j]) * t
                n++
            }
        }
        if (n >= 3) putTex(tclip, 0, 9, 18)
        if (n == 4) putTex(tclip, 0, 18, 27)
    }

    private fun putTex(src: FloatArray, a: Int, b: Int, c: Int) {
        for (i in 0..2) {
            val so = if (i == 0) a else if (i == 1) b else c
            val vz = src[so + 2]; val iz = 1f / vz; val o = i * 9
            ttmp[o] = cx + focal * src[so] * iz; ttmp[o + 1] = cy - focal * src[so + 1] * iz; ttmp[o + 2] = iz
            ttmp[o + 3] = src[so + 3]; ttmp[o + 4] = src[so + 4]; ttmp[o + 5] = src[so + 5]
            ttmp[o + 6] = src[so + 6] * iz; ttmp[o + 7] = src[so + 7] * iz; ttmp[o + 8] = src[so + 8]
        }
        rasterTex(ttmp)
    }

    /** Fills a textured triangle: per pixel, the texture position is corrected for depth, smoothed between texels, tinted, lit and fogged. */
    private fun rasterTex(v: FloatArray) {
        val t = tex ?: return
        val tp = t.px; val sz = t.size.toFloat(); val msk = t.size - 1; val sh = t.shift
        // corners: a, b, q
        var ia = 0; var ib = 9; var iq = 18
        var area = (v[ib] - v[ia]) * (v[iq + 1] - v[ia + 1]) - (v[ib + 1] - v[ia + 1]) * (v[iq] - v[ia])
        if (!(area > 1e-6f || area < -1e-6f)) return
        if (area < 0f) { val k = ib; ib = iq; iq = k; area = -area }
        val ax = v[ia]; val ay = v[ia + 1]; val bx = v[ib]; val by = v[ib + 1]; val qx = v[iq]; val qy = v[iq + 1]
        val minX = max(0, ceil(min(ax, min(bx, qx)) - 0.5f).toInt())
        val maxX = min(w - 1, floor(max(ax, max(bx, qx)) - 0.5f).toInt())
        val minY = max(0, ceil(min(ay, min(by, qy)) - 0.5f).toInt())
        val maxY = min(h - 1, floor(max(ay, max(by, qy)) - 0.5f).toInt())
        if (minX > maxX || minY > maxY) return
        val d0x = -(qy - by); val d0y = qx - bx
        val d1x = -(ay - qy); val d1y = ax - qx
        val d2x = -(by - ay); val d2y = bx - ax
        val inv = 1f / area
        // per-pixel steps of each attribute: 1/z, r, g, b, u/z, v/z, fog
        for (j in 0..6) {
            val k = j + 2
            dxs[j] = (d0x * v[ia + k] + d1x * v[ib + k] + d2x * v[iq + k]) * inv
        }
        val fr = fogR; val fg = fogG; val fb = fogB
        val sx = minX + 0.5f; val sy = minY + 0.5f
        var e0r = (qx - bx) * (sy - by) - (qy - by) * (sx - bx)
        var e1r = (ax - qx) * (sy - qy) - (ay - qy) * (sx - qx)
        var e2r = (bx - ax) * (sy - ay) - (by - ay) * (sx - ax)
        val span = maxX - minX
        val zdx = dxs[0]; val rdx = dxs[1]; val gdx = dxs[2]; val bdx = dxs[3]; val udx = dxs[4]; val vdx = dxs[5]; val fdx = dxs[6]
        val scale = sz * 256f
        for (y in minY..maxY) {
            var lo = 0; var hi = span
            if (d0x > 0f) lo = max(lo, ceil(-e0r / d0x).toInt()) else if (d0x < 0f) hi = min(hi, floor(-e0r / d0x).toInt()) else if (e0r < 0f) hi = -1
            if (d1x > 0f) lo = max(lo, ceil(-e1r / d1x).toInt()) else if (d1x < 0f) hi = min(hi, floor(-e1r / d1x).toInt()) else if (e1r < 0f) hi = -1
            if (d2x > 0f) lo = max(lo, ceil(-e2r / d2x).toInt()) else if (d2x < 0f) hi = min(hi, floor(-e2r / d2x).toInt()) else if (e2r < 0f) hi = -1
            if (lo <= hi) {
                val w0 = (e0r + d0x * lo) * inv; val w1 = (e1r + d1x * lo) * inv; val w2 = 1f - w0 - w1
                var z = w0 * v[ia + 2] + w1 * v[ib + 2] + w2 * v[iq + 2]
                var r = w0 * v[ia + 3] + w1 * v[ib + 3] + w2 * v[iq + 3]
                var g = w0 * v[ia + 4] + w1 * v[ib + 4] + w2 * v[iq + 4]
                var b = w0 * v[ia + 5] + w1 * v[ib + 5] + w2 * v[iq + 5]
                var uz = w0 * v[ia + 6] + w1 * v[ib + 6] + w2 * v[iq + 6]
                var vz = w0 * v[ia + 7] + w1 * v[ib + 7] + w2 * v[iq + 7]
                var f = w0 * v[ia + 8] + w1 * v[ib + 8] + w2 * v[iq + 8]
                var i = y * w + minX + lo
                val end = y * w + minX + hi
                while (i <= end) {
                    if (z > zb[i]) {
                        zb[i] = z
                        val wz = 1f / z
                        val tu = (uz * wz * scale).toInt() - 128; val tv = (vz * wz * scale).toInt() - 128
                        val fu = tu and 255; val fv = tv and 255
                        val x0 = (tu shr 8) and msk; val y0 = (tv shr 8) and msk
                        val x1 = (x0 + 1) and msk; val y1 = (y0 + 1) and msk
                        val c00 = tp[(y0 shl sh) or x0]; val c10 = tp[(y0 shl sh) or x1]
                        val c01 = tp[(y1 shl sh) or x0]; val c11 = tp[(y1 shl sh) or x1]
                        // blend red and blue together, then green
                        val iu = 256 - fu; val iv = 256 - fv
                        val rbTop = (((c00 and 0xFF00FF) * iu + (c10 and 0xFF00FF) * fu) ushr 8) and 0xFF00FF
                        val rbBot = (((c01 and 0xFF00FF) * iu + (c11 and 0xFF00FF) * fu) ushr 8) and 0xFF00FF
                        val gTop = (((c00 and 0xFF00) * iu + (c10 and 0xFF00) * fu) ushr 8) and 0xFF00
                        val gBot = (((c01 and 0xFF00) * iu + (c11 and 0xFF00) * fu) ushr 8) and 0xFF00
                        val rb = ((rbTop * iv + rbBot * fv) ushr 8) and 0xFF00FF
                        val gg = ((gTop * iv + gBot * fv) ushr 8) and 0xFF00
                        var cr = (((rb shr 16) * r.toInt()) shr 7); if (cr > 255) cr = 255
                        var cg = (((gg shr 8) * g.toInt()) shr 7); if (cg > 255) cg = 255
                        var cb = (((rb and 255) * b.toInt()) shr 7); if (cb > 255) cb = 255
                        if (f > 0.004f) { cr += ((fr - cr) * f).toInt(); cg += ((fg - cg) * f).toInt(); cb += ((fb - cb) * f).toInt() }
                        px[i] = -0x1000000 or (cr shl 16) or (cg shl 8) or cb
                    }
                    z += zdx; r += rdx; g += gdx; b += bdx; uz += udx; vz += vdx; f += fdx; i++
                }
            }
            e0r += d0y; e1r += d1y; e2r += d2y
        }
    }
    private val dxs = FloatArray(7)

    // ------------------------------------------------------------------ shapes, in the current transform

    /** An axis-aligned box from (x0, y0, z0) to (x1, y1, z1). [top] colours the top face. */
    fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, c: Int, top: Int = c) {
        quad(x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, top)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c)
        quad(x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, c)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c)
        quad(x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, c)
        // no bottom: the camera is always above
    }

    /** A box centred on (x, y, z) with half-sizes (a, b, c). */
    fun cube(x: Float, y: Float, z: Float, a: Float, b: Float, c: Float, col: Int, top: Int = col) = box(x - a, y - b, z - c, x + a, y + b, z + c, col, top)

    /** An [n]-sided column around the up axis, from radius [r0] at [y0] to [r1] at [y1], with a lid unless [caps] is off. */
    fun prism(n: Int, r0: Float, y0: Float, r1: Float, y1: Float, c: Int, top: Int = c, caps: Boolean = true) {
        val step = (2 * Math.PI / n).toFloat()
        for (i in 0 until n) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val ny = if (y1 != y0) (r0 - r1) / (y1 - y0) else 0f
            triN(c0 * r0, y0, s0 * r0, c0, ny, s0, c1 * r0, y0, s1 * r0, c1, ny, s1, c1 * r1, y1, s1 * r1, c1, ny, s1, c)
            triN(c0 * r0, y0, s0 * r0, c0, ny, s0, c1 * r1, y1, s1 * r1, c1, ny, s1, c0 * r1, y1, s0 * r1, c0, ny, s0, c)
            if (caps && r1 > 0.001f) tri(0f, y1, 0f, c0 * r1, y1, s0 * r1, c1 * r1, y1, s1 * r1, top)
        }
    }

    /** A cone or pyramid: [n] sides, base radius [r] at [y0], point at [y1]. */
    fun cone(n: Int, r: Float, y0: Float, y1: Float, c: Int, base: Boolean = false) {
        val step = (2 * Math.PI / n).toFloat()
        for (i in 0 until n) {
            val a0 = i * step + 0.3f; val a1 = (i + 1) * step + 0.3f
            tri(cos(a0) * r, y0, sin(a0) * r, cos(a1) * r, y0, sin(a1) * r, 0f, y1, 0f, c)
            if (base) tri(0f, y0, 0f, cos(a0) * r, y0, sin(a0) * r, cos(a1) * r, y0, sin(a1) * r, c)
        }
    }

    /** A faceted ball centred on (x, y, z) with radii (a, b, c). [lo] and [hi] (0 top, 1 bottom) cut it into a dome or a bowl. */
    fun ball(x: Float, y: Float, z: Float, a: Float, b: Float, c: Float, col: Int, seg: Int = 7, rings: Int = 4, lo: Float = 0f, hi: Float = 1f, under: Int = col) {
        val pi = Math.PI.toFloat()
        for (j in 0 until rings) {
            val t0 = lo + (hi - lo) * j / rings; val t1 = lo + (hi - lo) * (j + 1) / rings
            val p0 = t0 * pi; val p1 = t1 * pi
            val y0 = cos(p0); val y1 = cos(p1); val q0 = sin(p0); val q1 = sin(p1)
            val cc = if (t0 >= 0.5f) under else col
            for (i in 0 until seg) {
                val a0 = i * 2 * pi / seg; val a1 = (i + 1) * 2 * pi / seg
                val ca0 = cos(a0); val sa0 = sin(a0); val ca1 = cos(a1); val sa1 = sin(a1)
                val ax0 = x + ca0 * q0 * a; val az0 = z + sa0 * q0 * c; val ax1 = x + ca1 * q0 * a; val az1 = z + sa1 * q0 * c
                val bx0 = x + ca0 * q1 * a; val bz0 = z + sa0 * q1 * c; val bx1 = x + ca1 * q1 * a; val bz1 = z + sa1 * q1 * c
                // normals of the squashed ball at each corner
                val ia = 1f / a; val ib = 1f / b; val ic = 1f / c
                val nax0 = ca0 * q0 * ia; val naz0 = sa0 * q0 * ic; val nax1 = ca1 * q0 * ia; val naz1 = sa1 * q0 * ic; val nay = y0 * ib
                val nbx0 = ca0 * q1 * ia; val nbz0 = sa0 * q1 * ic; val nbx1 = ca1 * q1 * ia; val nbz1 = sa1 * q1 * ic; val nby = y1 * ib
                if (q0 < 0.001f) triN(ax0, y + y0 * b, az0, nax0, nay, naz0, bx1, y + y1 * b, bz1, nbx1, nby, nbz1, bx0, y + y1 * b, bz0, nbx0, nby, nbz0, cc)
                else if (q1 < 0.001f) triN(ax0, y + y0 * b, az0, nax0, nay, naz0, ax1, y + y0 * b, az1, nax1, nay, naz1, bx0, y + y1 * b, bz0, nbx0, nby, nbz0, cc)
                else {
                    triN(ax0, y + y0 * b, az0, nax0, nay, naz0, ax1, y + y0 * b, az1, nax1, nay, naz1, bx1, y + y1 * b, bz1, nbx1, nby, nbz1, cc)
                    triN(ax0, y + y0 * b, az0, nax0, nay, naz0, bx1, y + y1 * b, bz1, nbx1, nby, nbz1, bx0, y + y1 * b, bz0, nbx0, nby, nbz0, cc)
                }
            }
            if (hi < 0.999f && j == rings - 1) {
                // close the cut with a flat lid
                for (i in 0 until seg) {
                    val a0 = i * 2 * pi / seg; val a1 = (i + 1) * 2 * pi / seg
                    tri(x, y + y1 * b, z, x + cos(a0) * q1 * a, y + y1 * b, z + sin(a0) * q1 * c, x + cos(a1) * q1 * a, y + y1 * b, z + sin(a1) * q1 * c, under)
                }
            }
        }
    }

    /** A smooth ball painted with [tex]: [k] is how many times the texture wraps round it. */
    fun texBall(x: Float, y: Float, z: Float, a: Float, b: Float, c: Float, col: Int, seg: Int = 8, rings: Int = 5, k: Float = 2f) {
        val pi = Math.PI.toFloat()
        val wasSmooth = smooth; smooth = true
        for (j in 0 until rings) {
            val p0 = j * pi / rings; val p1 = (j + 1) * pi / rings
            val y0 = cos(p0); val y1 = cos(p1); val q0 = sin(p0); val q1 = sin(p1)
            for (i in 0 until seg) {
                val a0 = i * 2 * pi / seg; val a1 = (i + 1) * 2 * pi / seg
                val ca0 = cos(a0); val sa0 = sin(a0); val ca1 = cos(a1); val sa1 = sin(a1)
                fun n(o: Int, ca: Float, sa: Float, q: Float, yy: Float) {
                    var nx = m[0] * ca * q / a + m[1] * yy / b + m[2] * sa * q / c
                    var ny = m[4] * ca * q / a + m[5] * yy / b + m[6] * sa * q / c
                    var nz = m[8] * ca * q / a + m[9] * yy / b + m[10] * sa * q / c
                    val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f); qn[o] = nx / l; qn[o + 1] = ny / l; qn[o + 2] = nz / l
                }
                n(0, ca0, sa0, q0, y0); n(3, ca1, sa1, q0, y0); n(6, ca1, sa1, q1, y1); n(9, ca0, sa0, q1, y1)
                val u0 = i * k / seg; val u1 = (i + 1) * k / seg; val v0 = j * k * 0.5f / rings; val v1 = (j + 1) * k * 0.5f / rings
                texQuad4(x + ca0 * q0 * a, y + y0 * b, z + sa0 * q0 * c, u0, v0, x + ca1 * q0 * a, y + y0 * b, z + sa1 * q0 * c, u1, v0,
                    x + ca1 * q1 * a, y + y1 * b, z + sa1 * q1 * c, u1, v1, x + ca0 * q1 * a, y + y1 * b, z + sa0 * q1 * c, u0, v1, col, col, col, col)
            }
        }
        smooth = wasSmooth
    }

    /** A flat [n]-sided disc lying on the floor at height [y]. Good for shadows (with [mode] 1) and rugs. */
    fun disc(x: Float, y: Float, z: Float, a: Float, c: Float, col: Int, n: Int = 10, rim: Int = col) {
        val step = (2 * Math.PI / n).toFloat()
        for (i in 0 until n) {
            val a0 = i * step; val a1 = (i + 1) * step
            tri3(x, y, z, x + cos(a0) * a, y, z + sin(a0) * c, x + cos(a1) * a, y, z + sin(a1) * c, col, rim, rim)
        }
    }

    /** A flat ring on the floor from radius [r0] to [r1], for [frac] of the way round from the top. */
    fun ring(x: Float, y: Float, z: Float, r0: Float, r1: Float, col: Int, frac: Float = 1f, n: Int = 20) {
        val pi = Math.PI.toFloat()
        val m = maxOf(1, (n * frac.coerceIn(0f, 1f)).toInt())
        val step = 2 * pi * frac.coerceIn(0f, 1f) / m
        for (i in 0 until m) {
            val a0 = -pi / 2 + i * step; val a1 = a0 + step
            quad(x + cos(a0) * r0, y, z + sin(a0) * r0, x + cos(a1) * r0, y, z + sin(a1) * r0, x + cos(a1) * r1, y, z + sin(a1) * r1, x + cos(a0) * r1, y, z + sin(a0) * r1, col)
        }
    }

    /** A soft round glow facing the camera, added on top of everything (and hidden behind walls). Ignores the transform. */
    fun glowAt(x: Float, y0: Float, z: Float, radius: Float, c: Int, n: Int = 10) {
        val pm = mode; mode = 2
        val y = y0 + lift
        // pulled towards the camera so the thing that glows doesn't hide its own glow
        val dx = ex - x; val dy = ey - y; val dz = ez - z
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
        val pull = minOf(radius * 0.8f, l * 0.5f)
        val gx = x + dx / l * pull; val gy = y + dy / l * pull; val gz = z + dz / l * pull
        val cr = ((c shr 16) and 255).toFloat(); val cg = ((c shr 8) and 255).toFloat(); val cb = (c and 255).toFloat()
        val step = (2 * Math.PI / n).toFloat()
        for (i in 0 until n) {
            val a0 = i * step; val a1 = (i + 1) * step
            val c0 = cos(a0) * radius; val s0 = sin(a0) * radius; val c1 = cos(a1) * radius; val s1 = sin(a1) * radius
            wv[0] = gx; wv[1] = gy; wv[2] = gz
            wv[3] = gx + rx * c0 + ux * s0; wv[4] = gy + ry * c0 + uy * s0; wv[5] = gz + rz * c0 + uz * s0
            wv[6] = gx + rx * c1 + ux * s1; wv[7] = gy + ry * c1 + uy * s1; wv[8] = gz + rz * c1 + uz * s1
            col[0] = cr; col[1] = cg; col[2] = cb
            for (k in 3..8) col[k] = 0f
            emit(wv, col, 2)
        }
        mode = pm
    }

    /** A four-pointed sparkle facing the camera, added on top. */
    fun sparkAt(x: Float, y0: Float, z: Float, r: Float, c: Int) {
        val y = y0 + lift
        val cr = ((c shr 16) and 255).toFloat(); val cg = ((c shr 8) and 255).toFloat(); val cb = (c and 255).toFloat()
        val t = r * 0.18f
        for (k in 0..3) {
            val ca = if (k % 2 == 0) 1f else 0f; val sa = 1f - ca; val sg = if (k < 2) 1f else -1f
            // a thin spike out from the middle
            val tipx = (rx * ca + ux * sa) * r * sg; val tipy = (ry * ca + uy * sa) * r * sg; val tipz = (rz * ca + uz * sa) * r * sg
            val sx = (rx * sa + ux * ca) * t; val sy = (ry * sa + uy * ca) * t; val sz = (rz * sa + uz * ca) * t
            wv[0] = x + sx; wv[1] = y + sy; wv[2] = z + sz
            wv[3] = x - sx; wv[4] = y - sy; wv[5] = z - sz
            wv[6] = x + tipx; wv[7] = y + tipy; wv[8] = z + tipz
            col[0] = cr; col[1] = cg; col[2] = cb; col[3] = cr; col[4] = cg; col[5] = cb; col[6] = cr * 0.2f; col[7] = cg * 0.2f; col[8] = cb * 0.2f
            emit(wv, col, 2)
        }
    }

    companion object {
        const val NEAR = 0.05f
        const val MAX_LIGHTS = 14
    }
}

/** A square texture for [Raster3D]: [size] is a power of two, [px] its colours row by row. */
class Tex(val size: Int, val px: IntArray) {
    val shift = Integer.numberOfTrailingZeros(size)
    init { require(size > 0 && size and (size - 1) == 0 && px.size == size * size) }
}
