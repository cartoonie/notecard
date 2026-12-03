package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent

/*
 * Yet Another Theme: the theme about there being too many themes. Its background is a quilt of every
 * other theme's colours, its logo is whichever theme's logo it feels like, its home screen is a slot
 * machine of themes, and its settings screen has settings for the theme's settings.
 */
object Meta {
    /** Every theme's logo, for borrowing. */
    val LOGOS = intArrayOf(R.drawable.ic_ear_mark, R.drawable.ic_sigil, R.drawable.ic_vinyl, R.drawable.ic_ornament, R.drawable.ic_discocat,
        R.drawable.ic_mooncat, R.drawable.ic_aerocat, R.drawable.ic_backcat, R.drawable.ic_plaidcat, R.drawable.ic_termcat, R.drawable.ic_questcat,
        R.drawable.ic_digcat, R.drawable.ic_dualcat, R.drawable.ic_cameocat, R.drawable.ic_funniescat, R.drawable.ic_mochi,
        R.drawable.ic_pillcat, R.drawable.ic_labcat, R.drawable.ic_dropcat, R.drawable.ic_polycat, R.drawable.ic_metacat)

    /** The settings for this theme's settings. None of them do anything. That's the setting. */
    val TOGGLES = listOf(
        "Theme the theme" to "The theme is now themed.",
        "More themes" to "There are now more themes. (There aren't.)",
        "Fewer themes" to "There are now fewer themes. (There aren't.)",
        "Theme-aware themes" to "The themes are now aware of each other. Awkward.",
        "Retro mode for this theme" to "This theme is now vintage. It was released today.",
        "Dark mode for light mode" to "Light mode is now dark. Dark mode is now confused.",
        "Seasonal theme rotation" to "The seasons now rotate the themes. Please wait one year.")

    var on = BooleanArray(TOGGLES.size)

    /** A quilt of every theme's background colour, in diagonal stripes. */
    class Quilt(private val d: Float) : Drawable() {
        private val p = Paint()
        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawColor(C.BG)
            val cols = C.THEMES.map { Color.parseColor(it.accent) }
            val w = 26 * d
            canvas.save()
            canvas.rotate(-30f, b.exactCenterX(), b.exactCenterY())
            var x = -b.height().toFloat()
            var i = 0
            while (x < b.width() + b.height()) {
                p.color = C.alpha(cols[i % cols.size], 0.10f)
                canvas.drawRect(x, -b.height().toFloat(), x + w, b.height() * 2f, p)
                x += w; i++
            }
            canvas.restore()
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }
}

/** A slot machine of themes. Spin it; three of a kind wins you a theme (it applies it). */
class ThemeSlots(ctx: Context) : Ticking(ctx) {
    var onResult: ((Int?) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    private val icons = Meta.LOGOS.map { ctx.getDrawable(it) }
    private val reel = intArrayOf(0, 5, 9)
    private val stopAt = FloatArray(3)
    private var spinning = -1f
    private val rnd = java.util.Random()

    init {
        isClickable = true
        contentDescription = Personality.Say.SLOTS_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (spinning >= 0f) return true
        spinning = 0f
        for (i in 0..2) stopAt[i] = 0.8f + i * 0.45f
        // one spin in eight is a win (the house is generous)
        val win = rnd.nextInt(8) == 0
        val target = rnd.nextInt(Meta.LOGOS.size)
        for (i in 0..2) reel[i] = if (win) target else rnd.nextInt(Meta.LOGOS.size)
        if (!win && reel[0] == reel[1] && reel[1] == reel[2]) reel[2] = (reel[2] + 1) % Meta.LOGOS.size
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked == MotionEvent.ACTION_UP) performClick(); return true }

    override fun tick(s: Float) {
        if (spinning >= 0f) {
            val before = spinning
            spinning += s
            for (i in 0..2) if (before < stopAt[i] && spinning >= stopAt[i]) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (spinning > stopAt[2] + 0.3f) {
                spinning = -1f
                val win = reel[0] == reel[1] && reel[1] == reel[2]
                onResult?.invoke(if (win) reel[0] else null)
            }
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        // the cabinet
        p.color = C.GEM
        canvas.drawRoundRect(w * 0.08f, 0f, w * 0.92f, h * 0.86f, 18 * d, 18 * d, p)
        txt.textSize = 13 * d; txt.color = C.CRUST
        canvas.drawText(Personality.Say.SLOTS_TITLE, w / 2, h * 0.13f, txt)
        val rw = w * 0.22f; val rh = h * 0.5f; val top = h * 0.2f
        for (i in 0..2) {
            val x = w * 0.14f + i * (rw + w * 0.04f)
            p.color = Color.WHITE
            canvas.drawRoundRect(x, top, x + rw, top + rh, 8 * d, 8 * d, p)
            val moving = spinning >= 0f && spinning < stopAt[i]
            val idx = if (moving) ((t * 18 + i * 5).toInt() % Meta.LOGOS.size) else reel[i]
            val ic = icons[idx] ?: continue
            val s = minOf(rw, rh) * 0.7f
            val oy = if (moving) ((t * 600) % (rh * 0.3f)) - rh * 0.15f else 0f
            ic.setBounds((x + rw / 2 - s / 2).toInt(), (top + rh / 2 - s / 2 + oy).toInt(), (x + rw / 2 + s / 2).toInt(), (top + rh / 2 + s / 2 + oy).toInt())
            canvas.save(); canvas.clipRect(x, top, x + rw, top + rh); ic.draw(canvas); canvas.restore()
        }
        txt.textSize = 11 * d; txt.color = C.CRUST
        canvas.drawText(if (spinning >= 0f) Personality.Say.SLOTS_SPINNING else Personality.Say.SLOTS_TAP, w / 2, h * 0.8f, txt)
    }
}

/** The storage meter as a stack of every theme's colour, filling up. */
class SwatchMeter(ctx: Context, private val frac: Float) : android.view.View(ctx) {
    private val p = Paint()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        val cols = C.THEMES.map { Color.parseColor(it.accent) }
        val n = cols.size
        val sw = width.toFloat() / n
        val lit = frac.coerceIn(0f, 1f) * n
        for (i in 0 until n) {
            p.color = if (i < lit) cols[i] else C.alpha(cols[i], 0.15f)
            canvas.drawRect(i * sw, 0f, (i + 1) * sw, height.toFloat(), p)
        }
    }
}

internal fun MainActivity.openMeta() { screen = MainActivity.Screen.META; render() }
internal fun MainActivity.leaveMeta() { screen = MainActivity.Screen.TAB; render() }

/** Win a theme from the slots: switch to it, with a way back. */
internal fun MainActivity.slotsResult(won: Int?) {
    if (won == null) { snack(Personality.Say.SLOTS_LOSE); return }
    achieve("jackpot")
    // The logos list and the themes list aren't the same length: pick the theme whose logo it was
    val themeFor = intArrayOf(0, 5, 6, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25)
    val target = themeFor.getOrElse(won) { 0 }.coerceIn(0, C.THEMES.lastIndex)
    val back = prefs.getInt("theme", 0)
    applyTheme(target)
    snack(Personality.Say.SLOTS_WIN.format(C.THEMES[target].name), action = "Go back") { applyTheme(back) }
}

internal fun MainActivity.metaScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveMeta() })
    head.addView(screenTitle(Personality.Say.META.lowercase()).apply { textSize = 22f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(tv(Personality.Say.META_SUB.format(C.THEMES.size), 15f, C.SUBTEXT), lpm(0, 14))
    val g = card(pad = 4)
    Meta.TOGGLES.forEachIndexed { i, (name, said) ->
        val r = row()
        r.setPadding(dp(12), dp(6), dp(6), dp(6))
        r.addView(tv(name, 15f, C.TEXT), lin(0, -2, 1f))
        val sw = themedSwitch(Meta.on[i])
        sw.setOnCheckedChangeListener { _, on ->
            Meta.on[i] = on
            if (on) snack(said)
            if (Meta.on.all { it }) achieve("over_themed")
        }
        r.addView(sw)
        g.addView(r)
    }
    content.addView(g, lpm(0, 16))
    content.addView(Btn(this, Personality.Say.META_ROULETTE, Btn.PRIMARY).tap {
        achieve("roulette")
        val back = prefs.getInt("theme", 0)
        val i = java.util.Random().nextInt(C.THEMES.size)
        applyTheme(i)
        snack(Personality.Say.SLOTS_WIN.format(C.THEMES[i].name), action = "Go back") { applyTheme(back) }
    }, lpm(0, 10))
    content.addView(caption(Personality.Say.META_FOOT).apply { gravity = Gravity.CENTER }, lpm(8, 24))
}
