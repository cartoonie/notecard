package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout

/*
 * Limited Drop: a loud little merch shop. A sticker-bombed background, today's shirt on a hanger
 * with a countdown until it's "gone forever" (midnight, every night), and a design lab for making
 * your own shirt. All the graphics and slogans are original.
 */
object Merch {
    val PINK = Color.parseColor("#ff3df2")
    val LIME = Color.parseColor("#c6ff00")
    val CYAN = Color.parseColor("#33e1ff")
    val BOLD: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)

    val SLOGANS = listOf("ONLY HERE FOR THE NOTES", "CARD-CARRYING MEMBER", "NFC: NOT FOR CATS", "TAP IN", "I SURVIVED 30 THEMES",
        "MEOW OR NEVER", "SAVED TO CARD", "NO CLOUD. ONLY CARD.", "LIMITED EDITION CAT", "PURRCHASE COMPLETE")
    val SHIRTS = listOf("#f5f5f5", "#111111", "#ff3df2", "#c6ff00", "#33e1ff", "#ff8a1f")
    val GRAPHICS = listOf("Cat face", "Big eyes", "Lightning", "Smiley", "Card")

    /** The design lab's choices, in memory. */
    var shirt = 1
    var graphic = 0
    var slogan = 0

    /** Today's drop: a shirt, a graphic and a slogan, picked by the date. */
    fun today(): Triple<Int, Int, Int> {
        val r = java.util.Random(java.time.LocalDate.now().toEpochDay() * 31)
        return Triple(r.nextInt(SHIRTS.size), r.nextInt(GRAPHICS.size), r.nextInt(SLOGANS.size))
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = BOLD; textAlign = Paint.Align.CENTER }

    /** A tee: body, sleeves and collar, with a graphic and a slogan printed on. */
    fun tee(canvas: Canvas, cx: Float, top: Float, w: Float, shirt: Int, graphic: Int, slogan: Int) {
        val c = Color.parseColor(SHIRTS[shirt])
        val ink = if (Color.luminance(c) > 0.5f) Color.parseColor("#111111") else Color.WHITE
        val h = w * 1.05f
        path.reset()
        path.moveTo(cx - w * 0.18f, top)
        path.lineTo(cx - w * 0.5f, top + h * 0.1f); path.lineTo(cx - w * 0.62f, top + h * 0.32f); path.lineTo(cx - w * 0.42f, top + h * 0.38f)
        path.lineTo(cx - w * 0.4f, top + h); path.lineTo(cx + w * 0.4f, top + h); path.lineTo(cx + w * 0.42f, top + h * 0.38f)
        path.lineTo(cx + w * 0.62f, top + h * 0.32f); path.lineTo(cx + w * 0.5f, top + h * 0.1f); path.lineTo(cx + w * 0.18f, top)
        path.quadTo(cx, top + h * 0.12f, cx - w * 0.18f, top)
        path.close()
        p.style = Paint.Style.FILL; p.color = c
        canvas.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.012f; p.color = C.alpha(Color.BLACK, 0.35f)
        canvas.drawPath(path, p)
        p.style = Paint.Style.FILL
        // the graphic
        val gy = top + h * 0.45f; val gr = w * 0.16f
        p.color = ink
        when (graphic) {
            0 -> { // cat face
                canvas.drawCircle(cx, gy, gr, p)
                path.reset(); path.moveTo(cx - gr, gy - gr * 0.2f); path.lineTo(cx - gr * 0.8f, gy - gr * 1.3f); path.lineTo(cx - gr * 0.2f, gy - gr * 0.9f); path.close()
                path.moveTo(cx + gr, gy - gr * 0.2f); path.lineTo(cx + gr * 0.8f, gy - gr * 1.3f); path.lineTo(cx + gr * 0.2f, gy - gr * 0.9f); path.close()
                canvas.drawPath(path, p)
                p.color = LIME; canvas.drawCircle(cx - gr * 0.4f, gy, gr * 0.18f, p); canvas.drawCircle(cx + gr * 0.4f, gy, gr * 0.18f, p)
            }
            1 -> { p.color = PINK; canvas.drawOval(cx - gr * 1.1f, gy - gr * 0.45f, cx - gr * 0.1f, gy + gr * 0.45f, p); p.color = CYAN; canvas.drawOval(cx + gr * 0.1f, gy - gr * 0.45f, cx + gr * 1.1f, gy + gr * 0.45f, p)
                p.color = ink; canvas.drawRect(cx - gr * 0.65f, gy - gr * 0.4f, cx - gr * 0.55f, gy + gr * 0.4f, p); canvas.drawRect(cx + gr * 0.55f, gy - gr * 0.4f, cx + gr * 0.65f, gy + gr * 0.4f, p) }
            2 -> { p.color = LIME; path.reset(); path.moveTo(cx + gr * 0.2f, gy - gr * 1.2f); path.lineTo(cx - gr * 0.6f, gy + gr * 0.1f); path.lineTo(cx, gy + gr * 0.1f)
                path.lineTo(cx - gr * 0.3f, gy + gr * 1.2f); path.lineTo(cx + gr * 0.6f, gy - gr * 0.2f); path.lineTo(cx, gy - gr * 0.2f); path.close(); canvas.drawPath(path, p) }
            3 -> { p.color = Color.parseColor("#ffd23f"); canvas.drawCircle(cx, gy, gr, p); p.color = Color.parseColor("#111111")
                canvas.drawCircle(cx - gr * 0.35f, gy - gr * 0.25f, gr * 0.12f, p); canvas.drawCircle(cx + gr * 0.35f, gy - gr * 0.25f, gr * 0.12f, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = gr * 0.12f; canvas.drawArc(cx - gr * 0.55f, gy - gr * 0.4f, cx + gr * 0.55f, gy + gr * 0.55f, 20f, 140f, false, p); p.style = Paint.Style.FILL }
            else -> { p.color = Color.WHITE; canvas.drawRoundRect(cx - gr * 1.1f, gy - gr * 0.7f, cx + gr * 1.1f, gy + gr * 0.7f, gr * 0.15f, gr * 0.15f, p)
                p.color = PINK; canvas.drawRect(cx - gr * 0.9f, gy - gr * 0.4f, cx - gr * 0.3f, gy, p) }
        }
        // the slogan, on up to two lines
        txt.color = ink
        txt.textSize = w * 0.075f
        val words = SLOGANS[slogan].split(' ')
        val half = (words.size + 1) / 2
        val l1 = words.take(half).joinToString(" "); val l2 = words.drop(half).joinToString(" ")
        canvas.drawText(l1, cx, top + h * 0.75f, txt)
        if (l2.isNotEmpty()) canvas.drawText(l2, cx, top + h * 0.75f + txt.textSize * 1.1f, txt)
    }
}

/** Behind the app: stickers slapped all over at angles. Touches go straight through. */
class Stickers(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Merch.BOLD; textAlign = Paint.Align.CENTER }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val r = java.util.Random(2024)
        val words = listOf("DROP", "FRESH", "SOLD OUT", "NEW", "LIMITED", "MEOW", "TAP IN", "RARE")
        val cols = intArrayOf(Merch.PINK, Merch.LIME, Merch.CYAN, Color.parseColor("#ff8a1f"), Color.parseColor("#ffd23f"))
        repeat(16) { i ->
            val x = r.nextFloat() * width; val y = r.nextFloat() * height
            canvas.save()
            canvas.rotate(r.nextFloat() * 50f - 25f, x, y)
            val c = cols[r.nextInt(cols.size)]
            if (i % 2 == 0) {
                val word = words[r.nextInt(words.size)]
                txt.textSize = 14 * d
                val tw = txt.measureText(word) + 16 * d
                p.color = C.alpha(Color.WHITE, 0.10f); canvas.drawRoundRect(x - tw / 2 - 3 * d, y - 15 * d, x + tw / 2 + 3 * d, y + 11 * d, 8 * d, 8 * d, p)
                p.color = C.alpha(c, 0.14f); canvas.drawRoundRect(x - tw / 2, y - 12 * d, x + tw / 2, y + 8 * d, 6 * d, 6 * d, p)
                txt.color = C.alpha(Color.WHITE, 0.16f); canvas.drawText(word, x, y + 3 * d, txt)
            } else {
                val rr = (14 + r.nextFloat() * 14) * d
                p.color = C.alpha(Color.WHITE, 0.10f); canvas.drawCircle(x, y, rr + 3 * d, p)
                p.color = C.alpha(c, 0.14f); canvas.drawCircle(x, y, rr, p)
            }
            canvas.restore()
        }
    }
}

/** Today's drop on the home screen: the shirt on a hanger, swinging, with a countdown to midnight. */
class DropHero(ctx: Context) : Ticking(ctx, 250L) {
    var onCop: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Merch.BOLD; textAlign = Paint.Align.CENTER }
    private var copped = -1f

    init {
        isClickable = true
        contentDescription = Personality.Say.DROP_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean { super.performClick(); copped = 0f; performHapticFeedback(HapticFeedbackConstants.CONFIRM); onCop?.invoke(); return true }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) performClick(); return true }
    override fun tick(s: Float) { if (copped >= 0f) { copped += s; if (copped > 2.5f) copped = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val (sh, g, sl) = Merch.today()
        // hanger
        canvas.save()
        canvas.rotate(Math.sin(t * 1.2).toFloat() * 3f, w / 2, 8 * d)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f * d; p.color = Color.parseColor("#bdbdbd")
        canvas.drawArc(w / 2 - 6 * d, 2 * d, w / 2 + 6 * d, 14 * d, 180f, 270f, false, p)
        canvas.drawLine(w / 2, 14 * d, w / 2 - w * 0.2f, 30 * d, p); canvas.drawLine(w / 2, 14 * d, w / 2 + w * 0.2f, 30 * d, p)
        p.style = Paint.Style.FILL
        Merch.tee(canvas, w / 2, 26 * d, minOf(w * 0.48f, h * 0.62f), sh, g, sl)
        canvas.restore()
        // the countdown
        val now = java.time.LocalTime.now()
        val left = 86400 - now.toSecondOfDay()
        txt.textSize = 12 * d; txt.color = Merch.LIME
        canvas.drawText("%s %02d:%02d:%02d".format(Personality.Say.DROP_ENDS, left / 3600, left / 60 % 60, left % 60), w / 2, h - 4 * d, txt)
        if (copped >= 0f) {
            canvas.save()
            canvas.rotate(-12f, w * 0.72f, h * 0.35f)
            p.color = Merch.PINK
            canvas.drawRoundRect(w * 0.52f, h * 0.28f, w * 0.94f, h * 0.42f, 6 * d, 6 * d, p)
            txt.textSize = 14 * d; txt.color = Color.parseColor("#111111")
            canvas.drawText(Personality.Say.ADDED_TO_CART, w * 0.73f, h * 0.37f, txt)
            canvas.restore()
        }
    }
}

/** The storage meter as stock left: the bar empties as the card fills. */
class StockMeter(ctx: Context, private val frac: Float) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Merch.BOLD }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        txt.textSize = h * 0.8f; txt.color = Merch.LIME
        val label = if (frac >= 0.8f) "ALMOST GONE" else "STOCK"
        canvas.drawText(label, 0f, h * 0.82f, txt)
        val x0 = txt.measureText(label) + 8 * d
        p.color = Color.parseColor("#262626")
        canvas.drawRoundRect(x0, 0f, w, h, h / 2, h / 2, p)
        val left = (1f - frac.coerceIn(0f, 1f)) * (w - x0)
        p.color = if (frac >= 0.8f) Merch.PINK else Merch.LIME
        canvas.drawRoundRect(x0, 0f, x0 + left, h, h / 2, h / 2, p)
    }
}

/** A preview of the shirt being designed. */
class TeePreview(ctx: Context) : View(ctx) {
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) { Merch.tee(canvas, width / 2f, 8 * resources.displayMetrics.density, minOf(width * 0.62f, height * 0.85f), Merch.shirt, Merch.graphic, Merch.slogan) }
}

internal fun MainActivity.openLab() { screen = MainActivity.Screen.DESIGN; render() }
internal fun MainActivity.leaveLab() { screen = MainActivity.Screen.TAB; render() }

internal fun MainActivity.designScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveLab() })
    head.addView(screenTitle(Personality.Say.DESIGN_LAB.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.DESIGN_SUB, 15f, C.SUBTEXT), lpm(0, 12))
    val frame = FrameLayout(this).apply { background = shape(C.SURFACE, T.R_CARD) }
    frame.addView(TeePreview(this), FrameLayout.LayoutParams(-1, -1))
    content.addView(frame, lpm(0, 12).apply { height = dp(300) })
    content.addView(label("Colour"), lpm(4, 4))
    content.addView(chipRow(Merch.SHIRTS.indices.map { i -> chip(listOf("White", "Black", "Pink", "Lime", "Cyan", "Orange")[i], i == Merch.shirt) { Merch.shirt = i; render() } }), lpm(0, 8))
    content.addView(label("Graphic"), lpm(4, 4))
    content.addView(chipRow(Merch.GRAPHICS.mapIndexed { i, g -> chip(g, i == Merch.graphic) { Merch.graphic = i; render() } }), lpm(0, 8))
    content.addView(label("Slogan"), lpm(4, 4))
    content.addView(chipRow(Merch.SLOGANS.mapIndexed { i, s -> chip(s.lowercase(), i == Merch.slogan) { Merch.slogan = i; render() } }), lpm(0, 16))
    content.addView(Btn(this, Personality.Say.DROP_IT, Btn.PRIMARY).tap {
        achieve("designer")
        snack(Personality.Say.SOLD_OUT)
    }, lpm(0, 24))
}
