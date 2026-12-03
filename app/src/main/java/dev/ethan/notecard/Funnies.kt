package dev.ethan.notecard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

/*
 * Sunday Funnies: the newspaper comics page. Newsprint with halftone dots, panels with thick ink
 * borders, hand-lettered capitals, and a three-panel strip on the home screen starring our own
 * black cat. All the strips and drawings are original.
 */
object Funnies {
    val INK = Color.parseColor("#141414")
    val RED = Color.parseColor("#c8102e")
    val LETTERING: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)

    /** Panels get a thick ink border. */
    fun panel(ctx: Context, color: Int, rDp: Int, strokeColor: Int, strokeDp: Int): Drawable? {
        val w = when (color) { C.SURFACE, C.CRUST -> 2.5f; C.SURFACE2 -> 1.5f; C.GEM -> 2f; else -> return null }
        val d = ctx.resources.displayMetrics.density
        val custom = strokeDp > 0 && strokeColor != 0 && strokeColor != C.HAIRLINE
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = 3 * d
            setStroke((w * d).toInt().coerceAtLeast(1), if (custom) strokeColor else INK)
        }
    }

    /** Newsprint: the page colour with faint halftone dots. */
    class Newsprint(d: Float) : Drawable() {
        private val p = Paint()
        private val dots: BitmapShader
        init {
            val s = (9 * d).toInt().coerceAtLeast(4)
            val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawColor(C.BG)
            c.drawCircle(s / 2f, s / 2f, s * 0.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.alpha(RED, 0.10f) })
            dots = BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        override fun draw(canvas: Canvas) { p.shader = dots; canvas.drawRect(bounds, p) }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }

    class Panel(val text: String, val face: Char, val prop: String)

    /** The strips: three panels each, in our own words. */
    val STRIPS = listOf(
        listOf(Panel("IS THAT A NOTE CARD?", 'n', ""), Panel("IT'S WARM.", 's', "card"), Panel("IT'S MINE NOW.", 'z', "card")),
        listOf(Panel("MONDAY.", 'n', ""), Panel("STILL MONDAY.", 'f', ""), Panel("HOW IS IT STILL MONDAY?", 'o', "")),
        listOf(Panel("I WROTE A NOTE.", 's', "card"), Panel("IT SAYS \"FEED THE CAT.\"", 'n', "card"), Panel("I'M VERY ORGANIZED.", 'h', "")),
        listOf(Panel("THE CARD IS 90% FULL.", 'o', "card"), Panel("OF WHAT?", 'n', ""), Panel("MOSTLY SNACK LISTS.", 's', "")),
        listOf(Panel("RAIN AGAIN.", 'f', "rain"), Panel("PERFECT DAY FOR NOTES.", 's', "rain"), Panel("OR NAPS.", 'z', "rain")),
        listOf(Panel("\"BACK UP YOUR CARD,\" THEY SAID.", 'n', "card"), Panel("SO I DID.", 's', "card"), Panel("NOW I HAVE TWO THINGS TO SIT ON.", 'h', "card")),
        listOf(Panel("I HAVE A PASSWORD.", 's', ""), Panel("IT'S VERY STRONG.", 'n', ""), Panel("I'VE FORGOTTEN IT.", 'o', "")),
        listOf(Panel("NOBODY READS THE FUNNIES ANYMORE.", 'f', ""), Panel("YOU'RE READING THIS.", 'o', ""), Panel("...HI.", 'h', ""))
    )

    private fun prefs(c: Context) = c.getSharedPreferences("funnies", Context.MODE_PRIVATE)
    fun read(c: Context): Set<String> = prefs(c).getStringSet("read", emptySet()) ?: emptySet()
    fun markRead(c: Context, i: Int): Int {
        val s = read(c).toMutableSet(); s.add(i.toString())
        prefs(c).edit().putStringSet("read", s).apply()
        return s.size
    }
    /** Today's strip, unless you've asked for another. */
    var current = (java.time.LocalDate.now().toEpochDay() % 8).toInt()
}

/** The home screen's comic strip: three inked panels with the cat and a speech balloon. Tap for the next one. */
class ComicStrip(ctx: Context) : View(ctx) {
    var onNext: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Funnies.LETTERING; textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val box = RectF()

    init {
        isClickable = true
        accessibilityDelegate = ButtonRole
        describe()
    }

    private fun describe() {
        contentDescription = Funnies.STRIPS[Funnies.current].joinToString(" ") { it.text } + " " + Personality.Say.STRIP_NEXT
    }

    override fun performClick(): Boolean {
        super.performClick()
        Funnies.current = (Funnies.current + 1) % Funnies.STRIPS.size
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        describe()
        onNext?.invoke(Funnies.current)
        invalidate()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    /** Wraps [s] to [maxW] pixels. */
    private fun wrap(s: String, maxW: Float): List<String> {
        val out = ArrayList<String>()
        var line = ""
        for (word in s.split(' ')) {
            val t = if (line.isEmpty()) word else "$line $word"
            if (txt.measureText(t) <= maxW || line.isEmpty()) line = t else { out.add(line); line = word }
        }
        if (line.isNotEmpty()) out.add(line)
        return out
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val gap = 6 * d
        val pw = (w - gap * 2) / 3f
        val strip = Funnies.STRIPS[Funnies.current]
        for (i in 0 until 3) {
            val x = i * (pw + gap)
            box.set(x, 0f, x + pw, h)
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            canvas.drawRect(box, p)
            panel(canvas, box, strip[i], d)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2.5f * d
            p.color = Funnies.INK
            canvas.drawRect(box.left + 1.25f * d, 1.25f * d, box.right - 1.25f * d, h - 1.25f * d, p)
        }
    }

    private fun panel(canvas: Canvas, b: RectF, pn: Funnies.Panel, d: Float) {
        val cx = b.centerX()
        // weather
        if (pn.prop == "rain") {
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = Color.parseColor("#7aa6d6")
            var k = 0
            while (k < 14) { val x = b.left + (k * 37 % 100) / 100f * b.width(); val y = b.top + 34 * d + (k * 53 % 100) / 100f * b.height() * 0.5f; canvas.drawLine(x, y, x - 3 * d, y + 8 * d, p); k++ }
        }
        // the balloon
        txt.textSize = 10.5f * d
        val lines = wrap(pn.text, b.width() - 20 * d)
        val bh = lines.size * 12 * d + 10 * d
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        val bt = b.top + 6 * d
        canvas.drawRoundRect(b.left + 5 * d, bt, b.right - 5 * d, bt + bh, 12 * d, 12 * d, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = Funnies.INK
        canvas.drawRoundRect(b.left + 5 * d, bt, b.right - 5 * d, bt + bh, 12 * d, 12 * d, p)
        path.reset(); path.moveTo(cx - 4 * d, bt + bh); path.lineTo(cx + 2 * d, bt + bh + 9 * d); path.lineTo(cx + 6 * d, bt + bh)
        p.style = Paint.Style.FILL; p.color = Color.WHITE; canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.color = Funnies.INK; canvas.drawPath(path, p)
        txt.color = Funnies.INK
        lines.forEachIndexed { k, l -> canvas.drawText(l, cx, bt + 14 * d + k * 12 * d, txt) }
        // the cat: a black cat sitting, ears up, yellow eyes, whiskers
        val r = minOf(b.width() * 0.22f, (b.bottom - bt - bh) * 0.22f)
        val headY = b.bottom - r * 2.1f
        p.style = Paint.Style.FILL; p.color = Funnies.INK
        canvas.drawOval(cx - r * 1.1f, headY + r * 0.4f, cx + r * 1.1f, b.bottom - 3 * d, p)
        canvas.drawCircle(cx, headY, r, p)
        path.reset()
        path.moveTo(cx - r * 0.95f, headY - r * 0.2f); path.lineTo(cx - r * 0.75f, headY - r * 1.35f); path.lineTo(cx - r * 0.2f, headY - r * 0.85f); path.close()
        path.moveTo(cx + r * 0.95f, headY - r * 0.2f); path.lineTo(cx + r * 0.75f, headY - r * 1.35f); path.lineTo(cx + r * 0.2f, headY - r * 0.85f); path.close()
        canvas.drawPath(path, p)
        // tail
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.25f; p.strokeCap = Paint.Cap.ROUND
        path.reset(); path.moveTo(cx + r * 1f, b.bottom - 8 * d); path.quadTo(cx + r * 2f, b.bottom - r, cx + r * 1.5f, b.bottom - r * 2f)
        canvas.drawPath(path, p)
        // the face
        val ey = headY - r * 0.05f
        when (pn.face) {
            'z' -> { p.color = Color.parseColor("#f2b705"); p.strokeWidth = r * 0.12f; canvas.drawLine(cx - r * 0.55f, ey, cx - r * 0.2f, ey, p); canvas.drawLine(cx + r * 0.2f, ey, cx + r * 0.55f, ey, p)
                txt.textSize = 11 * d; txt.color = Funnies.INK; canvas.drawText("z z", cx + r * 1.4f, headY - r * 0.9f, txt) }
            'h' -> { p.color = Color.parseColor("#f2b705"); p.strokeWidth = r * 0.12f
                canvas.drawArc(cx - r * 0.6f, ey - r * 0.2f, cx - r * 0.15f, ey + r * 0.2f, 200f, 140f, false, p)
                canvas.drawArc(cx + r * 0.15f, ey - r * 0.2f, cx + r * 0.6f, ey + r * 0.2f, 200f, 140f, false, p) }
            else -> {
                p.style = Paint.Style.FILL; p.color = Color.parseColor("#f2b705")
                val big = if (pn.face == 'o') 1.25f else 1f
                canvas.drawOval(cx - r * 0.6f, ey - r * 0.2f * big, cx - r * 0.18f, ey + r * 0.2f * big, p)
                canvas.drawOval(cx + r * 0.18f, ey - r * 0.2f * big, cx + r * 0.6f, ey + r * 0.2f * big, p)
                p.color = Funnies.INK
                canvas.drawRect(cx - r * 0.42f, ey - r * 0.17f * big, cx - r * 0.36f, ey + r * 0.17f * big, p)
                canvas.drawRect(cx + r * 0.36f, ey - r * 0.17f * big, cx + r * 0.42f, ey + r * 0.17f * big, p)
                if (pn.face == 'f') { p.style = Paint.Style.STROKE; p.color = Color.WHITE; p.strokeWidth = r * 0.08f
                    canvas.drawLine(cx - r * 0.65f, ey - r * 0.4f, cx - r * 0.2f, ey - r * 0.28f, p); canvas.drawLine(cx + r * 0.65f, ey - r * 0.4f, cx + r * 0.2f, ey - r * 0.28f, p) }
            }
        }
        // whiskers and nose
        p.style = Paint.Style.STROKE; p.color = Color.WHITE; p.strokeWidth = 0.8f * d
        for (s in listOf(-1f, 1f)) {
            canvas.drawLine(cx + s * r * 0.35f, headY + r * 0.4f, cx + s * r * 1.35f, headY + r * 0.25f, p)
            canvas.drawLine(cx + s * r * 0.35f, headY + r * 0.5f, cx + s * r * 1.35f, headY + r * 0.6f, p)
        }
        p.style = Paint.Style.FILL; p.color = Color.parseColor("#ff8fb1")
        canvas.drawCircle(cx, headY + r * 0.32f, r * 0.08f, p)
        if (pn.face == 'o') { p.color = Color.WHITE; canvas.drawCircle(cx, headY + r * 0.6f, r * 0.12f, p) }
        // the card it's guarding
        if (pn.prop == "card") {
            p.color = Color.WHITE
            canvas.drawRect(cx - r * 0.9f, b.bottom - 3 * d - r * 0.5f, cx + r * 0.3f, b.bottom - 3 * d, p)
            p.style = Paint.Style.STROKE; p.color = Funnies.INK; p.strokeWidth = 1.2f * d
            canvas.drawRect(cx - r * 0.9f, b.bottom - 3 * d - r * 0.5f, cx + r * 0.3f, b.bottom - 3 * d, p)
            p.style = Paint.Style.FILL
        }
        if (pn.face == 'h') {
            txt.textSize = 12 * d; txt.color = Funnies.RED
            canvas.drawText("♥", cx + r * 1.3f, headY - r * 0.8f, txt)
        }
    }
}

/** The storage meter as a row of comic panels, inked in red as the card fills. */
class PanelMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val n = 10; val g = 3 * d
        val pw = (width - g * (n - 1)) / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            val x = i * (pw + g)
            p.style = Paint.Style.FILL
            p.color = if (i < lit) Funnies.RED else Color.WHITE
            canvas.drawRect(x, 0f, x + pw, height.toFloat(), p)
            if (i < lit) {
                p.color = C.alpha(Color.WHITE, 0.35f)
                var yy = 2 * d
                while (yy < height) { var xx = x + 2 * d; while (xx < x + pw) { canvas.drawCircle(xx, yy, 0.7f * d, p); xx += 4 * d }; yy += 4 * d }
            }
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * d; p.color = Funnies.INK
            canvas.drawRect(x, 0f, x + pw, height.toFloat(), p)
        }
    }
}
