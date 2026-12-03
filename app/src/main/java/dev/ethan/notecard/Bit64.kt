package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/*
 * 64-Bit: the first 3D era. A low-poly cat head spinning in real 3D (drag to turn it), a
 * checkerboard floor fading into fog, scanlines, chunky primary colours, and a cartridge you blow
 * on when things glitch. Original models and drawings; no console's names, logos or controllers.
 */
object Poly {
    val COLORS = intArrayOf(Color.parseColor("#e83a3a"), Color.parseColor("#3cd06a"), Color.parseColor("#2f7bff"), Color.parseColor("#ffcc00"))

    // A low-poly cat head: points (x, y, z) and triangles (a, b, c, colour slot).
    val V = floatArrayOf(
        0f, -0.9f, 0f,      // 0 top
        -0.9f, -0.2f, 0.2f, // 1 left
        0.9f, -0.2f, 0.2f,  // 2 right
        0f, 0.7f, 0.35f,    // 3 chin
        0f, -0.1f, 0.95f,   // 4 nose point (front)
        0f, -0.1f, -0.8f,   // 5 back
        -0.75f, -1.4f, 0.05f, // 6 left ear tip
        0.75f, -1.4f, 0.05f,  // 7 right ear tip
        -0.3f, -0.85f, 0.2f,  // 8 left ear inner
        0.3f, -0.85f, 0.2f    // 9 right ear inner
    )
    val F = intArrayOf(
        0, 1, 4, 0,  0, 4, 2, 0,  1, 3, 4, 0,  4, 3, 2, 0,
        0, 5, 1, 1,  0, 2, 5, 1,  1, 5, 3, 1,  3, 5, 2, 1,
        1, 6, 8, 2,  8, 6, 0, 2,  2, 9, 7, 2,  9, 0, 7, 2
    )

    /** Whether the cartridge needs a blow (a random glitch). */
    var glitched = false
}

/** The home-screen hero: the spinning low-poly cat over a foggy checkerboard. Drag to turn it. */
class PolyCat(ctx: Context) : Ticking(ctx) {
    var onSpin: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var yaw = 0f
    private var pitch = -0.15f
    private var vy = 0.8f
    private var lastX = 0f
    private var spun = 0f
    private val sx = FloatArray(10); private val sy = FloatArray(10); private val sz = FloatArray(10)
    private val order = Array(12) { it }

    init {
        isClickable = true
        contentDescription = Personality.Say.POLY_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean { super.performClick(); vy += 6f; return true }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = e.x; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> { val dx = (e.x - lastX) / width * 6f; yaw += dx; vy = dx * 30f; lastX = e.x; count(Math.abs(dx)) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate()
        return true
    }

    private fun count(a: Float) {
        spun += a
        if (spun > 6.3f) { spun = -1000f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onSpin?.invoke() }
    }

    override fun tick(s: Float) {
        yaw += vy * s
        vy += (0.8f - vy) * minOf(1f, s * 1.5f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val fog = Color.parseColor("#3a4a8a")
        // sky and the foggy checkerboard floor
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h * 0.6f, Color.parseColor("#2d6bd6"), fog, android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h * 0.6f, p)
        p.shader = null
        val hor = h * 0.6f
        for (row in 0 until 10) {
            val z0 = 1f + row * 0.6f; val z1 = z0 + 0.6f
            val y0 = hor + (h - hor) / z0 * 0.9f; val y1 = hor + (h - hor) / z1 * 0.9f
            for (col in -8..8) {
                val off = (t * 0.6f) % 2f
                val x0a = w / 2 + (col - off) * w * 0.25f / z0; val x1a = w / 2 + (col + 1 - off) * w * 0.25f / z0
                val x0b = w / 2 + (col - off) * w * 0.25f / z1; val x1b = w / 2 + (col + 1 - off) * w * 0.25f / z1
                val base = if ((row + col) % 2 == 0) Color.parseColor("#3cd06a") else Color.parseColor("#2a9a4c")
                val f = (row / 10f)
                p.color = mix(base, fog, f)
                path.reset(); path.moveTo(x0a, y0); path.lineTo(x1a, y0); path.lineTo(x1b, y1); path.lineTo(x0b, y1); path.close()
                canvas.drawPath(path, p)
            }
        }
        p.color = fog
        canvas.drawRect(0f, hor - 2 * d, w, hor + 4 * d, p)
        // the cat: rotate, project, sort far-to-near, flat-shade
        val cy = Math.cos(yaw.toDouble()).toFloat(); val syw = Math.sin(yaw.toDouble()).toFloat()
        val cp = Math.cos(pitch.toDouble()).toFloat(); val sp = Math.sin(pitch.toDouble()).toFloat()
        val scale = minOf(w, h) * 0.26f
        val ox = w / 2; val oy = h * 0.42f + Math.sin(t * 2.0).toFloat() * 4 * d
        for (i in 0 until 10) {
            val x = Poly.V[i * 3]; val y = Poly.V[i * 3 + 1]; val z = Poly.V[i * 3 + 2]
            val x1 = x * cy + z * syw; val z1 = -x * syw + z * cy
            val y2 = y * cp - z1 * sp; val z2 = y * sp + z1 * cp
            val persp = 3f / (3f + z2)
            sx[i] = ox + x1 * scale * persp; sy[i] = oy + y2 * scale * persp; sz[i] = z2
        }
        val depth = FloatArray(12) { k -> (sz[Poly.F[k * 4]] + sz[Poly.F[k * 4 + 1]] + sz[Poly.F[k * 4 + 2]]) }
        val sorted = order.sortedByDescending { depth[it] }
        for (k in sorted) {
            val a = Poly.F[k * 4]; val b = Poly.F[k * 4 + 1]; val c = Poly.F[k * 4 + 2]
            // flat shading from the face's screen-space normal
            val nx = (sy[b] - sy[a]) * (sz[c] - sz[a]) - (sz[b] - sz[a]) * (sy[c] - sy[a])
            val ny = (sz[b] - sz[a]) * (sx[c] - sx[a]) - (sx[b] - sx[a]) * (sz[c] - sz[a])
            val nz = (sx[b] - sx[a]) * (sy[c] - sy[a]) - (sy[b] - sy[a]) * (sx[c] - sx[a])
            val len = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat().coerceAtLeast(0.001f)
            val light = (0.45f + 0.55f * Math.abs((nx * 0.3f - ny * 0.6f + nz * 0.75f) / len)).coerceIn(0.3f, 1f)
            val baseC = when (Poly.F[k * 4 + 3]) { 0 -> Color.parseColor("#2a2a35"); 1 -> Color.parseColor("#1c1c26"); else -> Color.parseColor("#ff7fa3") }
            p.color = mix(Color.BLACK, mix(baseC, Color.parseColor("#9aa6ff"), 0.15f), light)
            path.reset(); path.moveTo(sx[a], sy[a]); path.lineTo(sx[b], sy[b]); path.lineTo(sx[c], sy[c]); path.close()
            canvas.drawPath(path, p)
        }
        // the eyes, drawn on the front faces when they face us
        if (Math.cos(yaw.toDouble()) > 0.2) {
            p.color = C.AMBER
            val ex = (sx[1] + sx[4]) / 2; val ey = (sy[1] + sy[4]) / 2
            val fx = (sx[2] + sx[4]) / 2; val fy = (sy[2] + sy[4]) / 2
            val r = scale * 0.11f
            canvas.drawRect(ex - r, ey - r * 0.6f, ex + r * 0.4f, ey + r * 0.6f, p)
            canvas.drawRect(fx - r * 0.4f, fy - r * 0.6f, fx + r, fy + r * 0.6f, p)
        }
        // scanlines, and a glitch if the cartridge needs a blow
        p.color = C.alpha(Color.BLACK, 0.12f)
        var y = 0f; while (y < h) { canvas.drawRect(0f, y, w, y + d, p); y += 3 * d }
        if (Poly.glitched) {
            val r = java.util.Random((t * 20).toLong())
            for (k in 0 until 8) { p.color = Poly.COLORS[k % 4]; val yy = r.nextFloat() * h; canvas.drawRect(0f, yy, w, yy + r.nextFloat() * 10 * d, p) }
        }
    }

    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * f.coerceIn(0f, 1f)).toInt()
        return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }
}

/** The storage meter as save-pak pages: 123 of them, in blocks. */
class PakMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint()
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val free = Math.round((1f - frac.coerceIn(0f, 1f)) * 123)
        txt.textSize = h * 0.8f; txt.color = C.TEXT_MUTED
        val label = "%3d/123".format(free)
        canvas.drawText(label, w - txt.measureText(label), h * 0.82f, txt)
        val bw = w - txt.measureText(label) - 8 * d
        val n = 20; val g = 2 * d; val s = (bw - g * (n - 1)) / n
        for (i in 0 until n) {
            p.color = if (i < frac * n) Poly.COLORS[i * 4 / n] else Color.parseColor("#262e57")
            canvas.drawRect(i * (s + g), 0f, i * (s + g) + s, h, p)
        }
    }
}
