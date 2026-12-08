package dev.ethan.notecard

import android.animation.ObjectAnimator
import android.animation.TimeAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.RectF
import android.graphics.RenderEffect
import android.os.Build
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

// =================================================================== basics

fun Context.dp(n: Int): Int = Math.round(n * resources.displayMetrics.density)
fun Context.dpf(n: Float): Float = n * resources.displayMetrics.density

val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
val MONO_BOLD: Typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

/** Titles, labels, tags and buttons: monospace when Personality.MONO is on. */
val SERIF_BOLD: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
val SERIF_ITALIC: Typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
/** Android's script face (Dancing Script on most phones), for Disco, Occasionally's titles. */
val SCRIPT_BOLD: Typeface = Typeface.create("cursive", Typeface.BOLD)
val POP_BOLD: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
val POP_TAG: Typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
/** Shine On: thin, wide space-age type. */
val LIGHT: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
/** Ludicrous Speed: condensed, bold and slanted, like an 80s movie poster. */
val POSTER: Typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
/** Furtiger Aero: a clean, friendly humanist sans. */
val AERO_FACE: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
val HEAD: Typeface get() = Looks.cur?.head ?: when { C.glam -> SCRIPT_BOLD; C.cosmic -> LIGHT; C.aero -> AERO_FACE; C.liminal -> Typeface.DEFAULT_BOLD; C.plaid -> POSTER; C.mmo -> Typeface.DEFAULT_BOLD; C.dig -> POP_BOLD; C.dual -> MONO_BOLD; C.vintage -> Old.TYPE_BOLD; C.funnies -> Funnies.LETTERING; C.kawaii -> Kawaii.ROUND; C.other -> SERIF_ITALIC; C.lab -> MEDIUM; C.drop -> Merch.BOLD; C.poly -> MONO_BOLD; C.meta -> Typeface.DEFAULT_BOLD; C.ritual || C.paper || C.festive -> SERIF_BOLD; C.pop -> POP_BOLD; Personality.MONO -> MONO_BOLD; else -> Typeface.DEFAULT_BOLD }
val TAG_FONT: Typeface get() = Looks.cur?.tag ?: when { C.festive || C.glam -> SERIF_ITALIC; C.cosmic -> LIGHT; C.aero -> AERO_FACE; C.liminal -> MEDIUM; C.plaid -> POP_TAG; C.term || C.dual -> Typeface.MONOSPACE; C.mmo -> MEDIUM; C.dig -> POP_TAG; C.vintage -> Old.TYPE; C.funnies -> Funnies.LETTERING; C.kawaii -> Kawaii.ROUND; C.other -> SERIF_ITALIC; C.drop -> Merch.BOLD; C.poly -> Typeface.MONOSPACE; C.ritual || C.paper -> Typeface.SERIF; C.pop -> POP_TAG; Personality.MONO -> Typeface.MONOSPACE; else -> MEDIUM }

/** Monospace titles are on, and the theme isn't using a style of its own. */
val TERMINAL: Boolean get() = Personality.MONO && (C.style == C.NORMAL || C.term)

/** A rounded shape in [color]. In Furtiger Aero, panel and accent colours come back as glass. */
fun Context.shape(color: Int, r: Int, strokeColor: Int = 0, strokeDp: Int = 0): Drawable =
    when {
        Looks.cur?.panel != null -> Looks.cur!!.panel!!(this, color, r)
        C.aero -> Aero.glass(this, color, r, strokeColor, strokeDp)
        C.term -> Rice.frame(this, color, r)
        C.mmo -> Quest.panel(this, color, r)
        C.dual -> Dual.panel(this, color, r)
        C.funnies -> Funnies.panel(this, color, r, strokeColor, strokeDp)
        else -> null
    } ?: flat(color, r, strokeColor, strokeDp)

/** Always a plain flat shape, whatever the theme. */
fun Context.flat(color: Int, r: Int, strokeColor: Int = 0, strokeDp: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dpf((if (C.aero) Aero.corner(r) else r).toFloat())
    if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
}

/** Rounded only at the top (bottom sheets). */
fun Context.topShape(color: Int, r: Int): Drawable =
    (if (C.aero) Aero.glass(this, color, r, 0, 0, topOnly = true) else null) ?: GradientDrawable().apply {
        setColor(color)
        val x = dpf(r.toFloat())
        cornerRadii = floatArrayOf(x, x, x, x, 0f, 0f, 0f, 0f)
    }

fun Context.oval(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

/** Pressed state: a TEXT-at-12% ripple over [content], clipped to a rounded shape.
 *  Paper has no ripples (e-ink can't animate them): the pressed area just darkens. */
fun Context.ripple(content: Drawable?, r: Int): Drawable =
    if (C.paper) pressed(content, flat(C.RIPPLE, r))
    // Aero: glass has its own shape (capsules), so the ripple follows the glass itself
    else RippleDrawable(ColorStateList.valueOf(C.RIPPLE), content, if (C.aero && content != null) null else flat(Color.WHITE, r))

fun borderlessRipple(): Drawable =
    if (C.paper) pressed(null, ColorDrawable(C.RIPPLE))
    else RippleDrawable(ColorStateList.valueOf(C.RIPPLE), null, null)

private fun pressed(content: Drawable?, down: Drawable): Drawable {
    val states = StateListDrawable()
    states.addState(intArrayOf(android.R.attr.state_pressed), down)
    states.addState(intArrayOf(), ColorDrawable(Color.TRANSPARENT))
    return if (content == null) states else LayerDrawable(arrayOf(content, states))
}

fun lin(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

fun Context.lpm(top: Int = 0, bottom: Int = 0, w: Int = -1) =
    LinearLayout.LayoutParams(w, -2).apply { setMargins(0, dp(top), 0, dp(bottom)) }

fun Context.space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

fun Context.row(center: Boolean = true) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    if (center) gravity = Gravity.CENTER_VERTICAL
}

fun Context.col() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

/** Reports custom buttons to TalkBack as android.widget.Button. */
object ButtonRole : View.AccessibilityDelegate() {
    override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(host, info)
        info.className = Button::class.java.name
    }
}

fun View.asButton(desc: String? = null): View {
    isClickable = true
    isFocusable = true
    accessibilityDelegate = ButtonRole
    if (desc != null) contentDescription = desc
    return this
}

fun View.buzz(kind: Int = HapticFeedbackConstants.CONTEXT_CLICK) {
    performHapticFeedback(kind)
}

fun View.onTap(haptic: Int = HapticFeedbackConstants.CONTEXT_CLICK, f: () -> Unit) {
    setOnClickListener { it.buzz(haptic); f() }
}

/** Every EditText: no personalised keyboard learning, and never saved into a Bundle. */
fun EditText.privateInput() {
    imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    isSaveEnabled = false
}

// =================================================================== text

fun Context.tv(
    t: CharSequence, size: Float = T.BODY_SP, color: Int = C.TEXT,
    bold: Boolean = false, medium: Boolean = false
) = TextView(this).apply {
    text = t
    textSize = size
    setTextColor(color)
    val body = Looks.cur?.body
    typeface = when {
        C.paper || C.vintage -> if (bold || medium) SERIF_BOLD else Typeface.SERIF
        body != null -> if (bold || medium) Typeface.create(body, Typeface.BOLD) else body
        bold -> Typeface.DEFAULT_BOLD
        medium -> MEDIUM
        else -> typeface
    }
}

/** Section label: 12sp, bold, ALL CAPS, letter-spacing 0.08, TEXT_MUTED. */
fun Context.label(t: String) = tv(t.uppercase(), T.LABEL_SP, C.TEXT_MUTED, bold = true).apply {
    typeface = if (C.cosmic || C.aero) MEDIUM else HEAD
    letterSpacing = when { C.ritual -> 0.2f; C.pop -> 0.14f; C.paper -> 0.12f; C.glam -> 0.16f; C.cosmic -> 0.26f; Personality.MONO -> 0.04f; else -> 0.08f }
    if (C.mmo) { setTextColor(Color.parseColor("#ffff00")); setShadowLayer(0.5f, dpf(1f), dpf(1f), Color.BLACK) }
}

/** Screen title: 28sp bold, letter-spacing -0.01. */
fun Context.screenTitle(t: String) = tv(if (TERMINAL) Personality.TITLE_PREFIX + t else t, if (TERMINAL) 24f else T.TITLE_SP, C.TEXT, bold = true).apply {
    typeface = HEAD
    letterSpacing = when { C.ritual -> 0.04f; C.pop -> 0.02f; C.paper -> 0f; C.glam -> 0f; C.cosmic -> 0.08f; C.aero -> 0f; TERMINAL -> -0.02f; else -> -0.01f }
    // Aero: titles glow softly against the sky. Old School: hard black drop shadows.
    if (C.aero) setShadowLayer(dpf(6f), 0f, dpf(1f), C.alpha(Color.WHITE, 0.95f))
    if (C.mmo) { setShadowLayer(0.5f, dpf(1.5f), dpf(1.5f), Color.BLACK); setTextColor(Color.parseColor("#ff981f")) }
}

fun Context.caption(t: CharSequence, color: Int = C.TEXT_MUTED) = tv(t, T.CAPTION_SP, color)

// =================================================================== icons

fun Context.icon(res: Int, size: Int = 22, color: Int? = C.TEXT) = ImageView(this).apply {
    setImageResource(res)
    if (color != null) setColorFilter(color)
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

/** 48x48dp icon button with a 24dp glyph. */
fun Context.iconBtn(res: Int, desc: String, color: Int, onClick: () -> Unit) = ImageView(this).apply {
    setImageResource(res)
    setColorFilter(color)
    val p = dp(12)
    setPadding(p, p, p, p)
    background = borderlessRipple()
    layoutParams = LinearLayout.LayoutParams(dp(T.TOUCH), dp(T.TOUCH))
    asButton(desc)
    onTap { onClick() }
}

// =================================================================== containers

/** Card: SURFACE, 20dp radius, 16dp padding, hairline border. */
fun Context.card(color: Int = C.SURFACE, pad: Int = T.S4, radius: Int = T.R_CARD) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
    background = shape(color, radius, C.HAIRLINE, 1)
}

fun Context.hairline(insetStart: Int = 0) = View(this).apply {
    setBackgroundColor(C.HAIRLINE)
    layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { setMargins(dp(insetStart), 0, 0, 0) }
}

/** A small rounded strip of colour, e.g. the left edge of a banner. */
fun Context.stripe(color: Int, w: Int = 3) = View(this).apply {
    background = shape(color, 2)
    layoutParams = LinearLayout.LayoutParams(dp(w), -1).apply { setMargins(0, 0, dp(12), 0) }
}

/** Small status pill (SURFACE2, 12sp). */
fun Context.pill(
    t: String, color: Int = C.SUBTEXT, dot: Int? = null, iconRes: Int = 0, bg: Int = C.SURFACE2
): LinearLayout {
    val r = row()
    r.background = shape(bg, T.R_PILL)
    r.setPadding(dp(10), dp(4), dp(10), dp(4))
    if (dot != null) {
        r.addView(View(this).apply { background = oval(dot) }, lin(dp(7), dp(7)).apply { setMargins(0, 0, dp(6), 0) })
    }
    if (iconRes != 0) {
        r.addView(icon(iconRes, 13, color), lin(dp(13), dp(13)).apply { setMargins(0, 0, dp(5), 0) })
    }
    r.addView(tv(t, 12f, color).apply { typeface = TAG_FONT })
    return r
}

/** Filter/link chip: fully round, 48dp touch height around a ~32dp visual. */
fun Context.chip(t: String, selected: Boolean = false, onClick: () -> Unit) = TextView(this).apply {
    text = t
    textSize = 13f
    typeface = TAG_FONT
    setTextColor(if (selected) C.CRUST else C.GEM)
    gravity = Gravity.CENTER
    minHeight = dp(T.TOUCH)
    val v = dp(8)
    background = InsetDrawable(ripple(shape(if (selected) C.GEM else C.SURFACE2, T.R_PILL), T.R_PILL), 0, v, 0, v)
    // After the background: an InsetDrawable brings its own padding and would wipe out ours.
    setPadding(dp(14), v, dp(14), v)
    asButton()
    if (selected) contentDescription = "$t, selected"
    onTap { onClick() }
}

fun Context.chipRow(chips: List<View>): View {
    val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    chips.forEach { r.addView(it, lin(-2, -2).apply { setMargins(0, 0, dp(8), 0) }) }
    return HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(r)
    }
}

/** Themed switch: thumb TEXT/CRUST, track SURFACE2/GEM, by state_checked. */
fun Context.themedSwitch(on: Boolean): Switch = Switch(this).apply {
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    val track = GradientDrawable().apply {
        cornerRadius = dpf(16f)
        setSize(dp(52), dp(32))
        color = ColorStateList(states, intArrayOf(C.GEM, C.SURFACE2))
    }
    val knob = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setSize(dp(22), dp(22))
        color = ColorStateList(states, intArrayOf(C.CRUST, C.TEXT))
    }
    trackDrawable = track
    thumbDrawable = InsetDrawable(knob, dp(5))
    showText = false
    isChecked = on
    minimumHeight = dp(T.TOUCH)
}

// =================================================================== buttons

/** Button: 52dp, rounded 16dp, ripple. Styles: PRIMARY, QUIET, DANGER, AMBER, GREEN. */
class Btn(ctx: Context, label: String, style: Int = PRIMARY, iconRes: Int = 0, height: Int = T.BTN_H) : LinearLayout(ctx) {
    companion object {
        const val PRIMARY = 0
        const val QUIET = 1
        const val DANGER = 2
        const val AMBER = 3
        const val GREEN = 4
    }

    private val fg: Int
    private val text: TextView
    private val glyph: ImageView?
    private val spin: Spinner

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        minimumHeight = ctx.dp(height)
        setPadding(ctx.dp(16), 0, ctx.dp(16), 0)
        val bg = when (style) {
            QUIET -> C.SURFACE2
            DANGER -> C.alpha(C.RED, 0.15f)
            AMBER -> C.AMBER
            GREEN -> C.GREEN
            else -> C.GEM
        }
        fg = when (style) { QUIET -> C.TEXT; DANGER -> C.RED; else -> C.CRUST }
        background = ctx.ripple(ctx.shape(bg, T.R_BTN), T.R_BTN)
        spin = Spinner(ctx, fg).apply { visibility = View.GONE }
        addView(spin, lin(ctx.dp(18), ctx.dp(18)).apply { setMargins(0, 0, ctx.dp(10), 0) })
        glyph = if (iconRes != 0) ctx.icon(iconRes, 20, fg).also {
            addView(it, lin(ctx.dp(20), ctx.dp(20)).apply { setMargins(0, 0, ctx.dp(8), 0) })
        } else null
        text = ctx.tv(label, if (Personality.MONO) 15f else T.BODY_SP, fg, bold = true).apply {
            typeface = HEAD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            // Slanted display faces overhang their last letter. A TextView clips its text to inside its
            // padding unless it has a shadow, so: a little padding for room, and an invisible shadow
            // so the clip reaches into it.
            if (Looks.cur?.head != null) { setPadding(ctx.dp(4), 0, ctx.dp(4), 0); setShadowLayer(ctx.dpf(4f), 0f, 0f, Color.TRANSPARENT) }
        }
        if (C.aero && style != QUIET && style != DANGER) text.setShadowLayer(ctx.dpf(2f), 0f, ctx.dpf(1f), C.alpha(Color.BLACK, 0.35f))
        addView(text)
        asButton()
    }

    fun setLabel(t: String) { text.text = t }

    fun setBusy(b: Boolean) {
        spin.visibility = if (b) View.VISIBLE else View.GONE
        glyph?.visibility = if (b) View.GONE else View.VISIBLE
    }

    fun setOn(on: Boolean) {
        isEnabled = on
        alpha = if (on) 1f else 0.4f
    }

    fun tap(f: () -> Unit): Btn { onTap { f() }; return this }
}

/** Hold-to-confirm: a RED fill sweeps left to right; release early to cancel. TalkBack: double-tap confirms. */
class HoldButton(ctx: Context, label: String, private val ms: Long = 1200, private val onDone: () -> Unit) : FrameLayout(ctx) {
    private val fill = View(ctx)
    private var anim: ValueAnimator? = null
    private var done = false

    init {
        minimumHeight = ctx.dp(T.BTN_H)
        background = ctx.shape(C.alpha(C.RED, 0.15f), T.R_BTN)
        clipToOutline = true
        fill.setBackgroundColor(C.alpha(C.RED, 0.55f))
        fill.pivotX = 0f
        fill.scaleX = 0f
        addView(fill, LayoutParams(-1, -1))
        addView(ctx.tv(label, T.BODY_SP, C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD },
            LayoutParams(-1, -1).apply { gravity = Gravity.CENTER })
        asButton("$label. Hold to confirm")
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!isEnabled || done) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                buzz()
                anim?.cancel()
                anim = ValueAnimator.ofFloat(fill.scaleX, 1f).apply {
                    duration = (ms * (1f - fill.scaleX)).toLong().coerceAtLeast(1L)
                    interpolator = LinearInterpolator()
                    addUpdateListener { fill.scaleX = it.animatedValue as Float }
                    start()
                }
                fill.postDelayed(check, ms)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                fill.removeCallbacks(check)
                if (!done) {
                    anim?.cancel()
                    anim = ValueAnimator.ofFloat(fill.scaleX, 0f).apply {
                        duration = 150
                        addUpdateListener { fill.scaleX = it.animatedValue as Float }
                        start()
                    }
                }
                return true
            }
        }
        return true
    }

    private val check = Runnable { if (fill.scaleX >= 0.99f) finish() else fill.postDelayed(checkAgain, 30) }
    private val checkAgain = Runnable { if (fill.scaleX >= 0.99f) finish() }

    private fun finish() {
        if (done) return
        done = true
        onDone()
    }

    override fun performClick(): Boolean {
        super.performClick()
        finish()
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        anim?.cancel()
        fill.removeCallbacks(check)
        fill.removeCallbacks(checkAgain)
    }
}

// =================================================================== field

/**
 * Text field: optional leading icon, trailing eye (secret) or x (clearable), CRUST background,
 * 14dp radius, 1dp border that turns GEM on focus (RED on error), 52dp tall.
 */
class Field(
    ctx: Context, hint: String, leading: Int = 0,
    private val secret: Boolean = false, clearable: Boolean = false
) : LinearLayout(ctx) {
    val edit = EditText(ctx)
    private var shown = false
    private val eye: ImageView?
    private val clear: ImageView?
    var error = false
        set(v) { field = v; paintBorder() }
    var onDone: (() -> Unit)? = null

    val value: String get() = edit.text.toString()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ctx.dp(T.FIELD_H)
        setPadding(ctx.dp(if (leading != 0) 14 else 4), 0, ctx.dp(2), 0)
        if (leading != 0) addView(ctx.icon(leading, 20, C.TEXT_MUTED), lin(ctx.dp(20), ctx.dp(20)).apply { setMargins(0, 0, ctx.dp(4), 0) })
        edit.apply {
            this.hint = hint
            setHintTextColor(C.TEXT_MUTED)
            setTextColor(C.TEXT)
            textSize = T.BODY_SP
            background = null
            setPadding(ctx.dp(10), ctx.dp(12), ctx.dp(8), ctx.dp(12))
            maxLines = 1
            privateInput()
            imeOptions = imeOptions or EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_DONE && onDone != null) { onDone?.invoke(); true } else false
            }
            setOnFocusChangeListener { _, has ->
                paintBorder()
                // Once the keyboard is up, scroll so this field and the button under it are visible.
                if (has) postDelayed({ if (hasFocus()) revealBelow() }, 350)
            }
        }
        applyType()
        addView(edit, lin(0, -2, 1f))
        eye = if (secret) ctx.iconBtn(R.drawable.ic_eye, "Show password", C.TEXT_MUTED) { toggle() }.also { addView(it) } else null
        clear = if (clearable) ctx.iconBtn(R.drawable.ic_close, "Clear", C.TEXT_MUTED) { edit.setText("") }.also {
            it.visibility = View.INVISIBLE
            addView(it)
            edit.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { it.visibility = if (s.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE }
            })
        } else null
        if (!secret && !clearable) setPadding(paddingLeft, 0, ctx.dp(8), 0)
        paintBorder()
    }

    private fun applyType() {
        edit.inputType = when {
            !secret -> InputType.TYPE_CLASS_TEXT
            shown -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        edit.typeface = if (secret) Typeface.MONOSPACE else if (C.paper) Typeface.SERIF else Typeface.DEFAULT
    }

    /** Asks the scrolling screen or panel to show this field plus some room below it. */
    private fun revealBelow() {
        val r = android.graphics.Rect(0, 0, width, height + context.dp(112))
        requestRectangleOnScreen(r, false)
    }

    private fun toggle() {
        val s = edit.selectionStart
        val e = edit.selectionEnd
        shown = !shown
        applyType()
        val n = edit.text.length
        if (s >= 0 && e >= 0) edit.setSelection(s.coerceAtMost(n), e.coerceAtMost(n))
        eye?.setImageResource(if (shown) R.drawable.ic_eye_off else R.drawable.ic_eye)
        eye?.contentDescription = if (shown) "Hide password" else "Show password"
    }

    private fun paintBorder() {
        val c = when { error -> C.RED; edit.hasFocus() -> C.GEM; else -> C.HAIRLINE }
        background = context.shape(C.CRUST, T.R_FIELD, c, 1)
    }

    fun onChange(f: (String) -> Unit) {
        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { f(s?.toString().orEmpty()) }
        })
    }
}

// =================================================================== sheet

/** Still needed on API 30+ so a window that draws behind the bars receives IME insets. */
@Suppress("DEPRECATION")
private const val ADJUST_RESIZE = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

/** ScrollView that never grows past a share of the screen height. */
class CappedScroll(ctx: Context, private val frac: Float = 0.82f) : ScrollView(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val cap = (resources.displayMetrics.heightPixels * frac).toInt()
        val given = MeasureSpec.getSize(heightMeasureSpec)
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) cap else minOf(cap, given)
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.AT_MOST))
    }
}

/**
 * Bottom sheet built on android.app.Dialog: SURFACE, 28dp top corners, drag handle, 20dp padding,
 * slides up on show and down on dismiss. Back and an outside tap dismiss it.
 */
class Sheet(private val act: Activity, secure: Boolean) :
    Dialog(act, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar) {

    val body: LinearLayout = act.col()
    private val panel: LinearLayout = act.col()
    private var closing = false
    private val closers = mutableListOf<() -> Unit>()

    init {
        panel.background = act.topShape(C.SURFACE, T.R_SHEET)
        panel.setPadding(act.dp(T.SIDE), act.dp(10), act.dp(T.SIDE), act.dp(T.SIDE))
        panel.alpha = 0f
        panel.addView(View(act).apply { background = act.shape(C.SURFACE2, 2) },
            lin(act.dp(36), act.dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 0, 0, act.dp(16)) })
        val scroll = CappedScroll(act).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body)
        }
        panel.addView(scroll, lin(-1, -2))
        setContentView(panel, ViewGroup.LayoutParams(-1, -2))
        setCanceledOnTouchOutside(true)
        window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.BOTTOM)
            w.setWindowAnimations(0)
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.setDimAmount(0.55f)
            w.setDecorFitsSystemWindows(false)
            // Draw behind the navigation bar (we pad for it below), but always sit above the keyboard.
            w.attributes = w.attributes.apply { fitInsetsTypes = WindowInsets.Type.ime() }
            w.navigationBarColor = Color.TRANSPARENT
            w.setSoftInputMode(ADJUST_RESIZE)
            if (secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            // Dark navigation-bar icons under the panel on light themes.
            val lightNav = android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            try { w.decorView; w.insetsController?.setSystemBarsAppearance(if (C.light) lightNav else 0, lightNav) } catch (e: Exception) { }
        }
        val base = panel.paddingBottom
        panel.setOnApplyWindowInsetsListener { v, ins ->
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()).bottom
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, base + b)
            ins
        }
        setOnDismissListener { closers.toList().forEach { it() } }
        EInk.dress(panel)
    }

    fun onClose(f: () -> Unit) { closers.add(f) }

    /** Focus a field in this sheet and bring the keyboard up with it. Call before show(). */
    fun focus(e: EditText) {
        e.requestFocus()
        window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or ADJUST_RESIZE
        )
    }

    fun add(v: View, top: Int = 0, bottom: Int = 0): Sheet {
        body.addView(v, act.lpm(top, bottom))
        return this
    }

    override fun onStart() {
        super.onStart()
        panel.post {
            panel.alpha = 1f
            if (C.paper) return@post   // e-ink: the panel just appears
            panel.translationY = panel.height.toFloat()
            panel.animate().translationY(0f).setDuration(T.SHEET_MS).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    override fun dismiss() {
        if (closing) return
        closing = true
        if (!isShowing || act.isFinishing || act.isDestroyed || panel.height == 0 || C.paper) {
            finishDismiss()
            return
        }
        panel.animate().translationY(panel.height.toFloat()).setDuration(180)
            .setInterpolator(AccelerateInterpolator()).withEndAction { finishDismiss() }.start()
    }

    private fun finishDismiss() {
        try { super.dismiss() } catch (e: Exception) { }
    }
}

// =================================================================== snackbar

/** In-app snackbar shown at the bottom of [host]. Errors get a red left stripe. Auto-hides after 3 s. */
class Snack(private val host: FrameLayout) {
    private var view: View? = null
    private val hide = Runnable { hide() }
    var onShift: ((Float) -> Unit)? = null

    fun show(msg: String, error: Boolean = false, action: String? = null, onAction: (() -> Unit)? = null) {
        val ctx = host.context
        view?.let { host.removeView(it) }
        host.removeCallbacks(hide)
        val r = ctx.row()
        r.background = ctx.shape(C.SURFACE2, T.R_CARD)
        r.clipToOutline = true
        r.minimumHeight = ctx.dp(48)
        if (error) r.addView(View(ctx).apply { setBackgroundColor(C.RED) }, lin(ctx.dp(4), -1))
        val t = ctx.tv(msg, 14f, C.TEXT).apply { maxLines = 3 }
        r.addView(t, lin(0, -2, 1f).apply { setMargins(ctx.dp(if (error) 14 else 18), ctx.dp(12), ctx.dp(12), ctx.dp(12)) })
        if (action != null && onAction != null) {
            r.addView(ctx.tv(action, 14f, C.GEM, bold = true).apply {
                gravity = Gravity.CENTER
                minHeight = ctx.dp(T.TOUCH)
                setPadding(ctx.dp(14), 0, ctx.dp(18), 0)
                background = ctx.ripple(null, T.R_CARD)
                asButton()
                onTap { hide(); onAction() }
            }, lin(-2, -1))
        }
        r.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        val m = ctx.dp(16)
        host.addView(r, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(m, 0, m, ctx.dp(12)) })
        view = r
        r.alpha = 0f
        r.translationY = ctx.dpf(16f)
        r.animate().alpha(1f).translationY(0f).setDuration(T.FADE_MS).setInterpolator(DecelerateInterpolator()).start()
        r.post { onShift?.invoke((r.height + ctx.dp(12)).toFloat()) }
        host.postDelayed(hide, 3000)
    }

    fun hide() {
        val v = view ?: return
        view = null
        host.removeCallbacks(hide)
        onShift?.invoke(0f)
        v.animate().alpha(0f).translationY(host.context.dpf(16f)).setDuration(T.FADE_MS)
            .withEndAction { host.removeView(v) }.start()
    }
}

// =================================================================== custom views

/** Small rotating arc. */
class Spinner(ctx: Context, var color: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private var angle = 0f
    private val box = RectF()
    private var anim: TimeAnimator? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Spin only while attached and shown (every Btn holds a hidden spinner). */
    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                setTimeListener { _, total, _ -> angle = (total % 900L) * 360f / 900f; invalidate() }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        p.strokeWidth = s * 0.13f
        p.color = color
        val i = p.strokeWidth / 2 + 1
        box.set(i, i, s - i, s - i)
        canvas.drawArc(box, angle, 270f, false, p)
    }
}

/** A GREEN check (ok) or RED cross that draws itself in over 300 ms. */
class Mark(ctx: Context, private val ok: Boolean) : View(ctx) {
    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val seg = Path()
    private var anim: ValueAnimator? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() { anim?.cancel(); super.onDetachedFromWindow() }

    /** Disco, Occasionally seals a save with a lipstick kiss instead of a tick. */
    private fun drawKiss(canvas: Canvas, s: Float) {
        val k = s * 0.8f
        val ox = s / 2f; val oy = s / 2f
        fun x(v: Float) = ox + v * k
        fun y(v: Float) = oy + v * k
        canvas.save()
        val sc = 0.6f + 0.4f * t
        canvas.scale(sc, sc, ox, oy)
        p.style = Paint.Style.FILL
        p.color = C.alpha(C.GEM, t)
        path.reset()
        path.moveTo(x(-.5f), y(0f))
        path.cubicTo(x(-.38f), y(-.10f), x(-.28f), y(-.24f), x(-.14f), y(-.22f))
        path.cubicTo(x(-.07f), y(-.21f), x(-.03f), y(-.13f), x(0f), y(-.12f))
        path.cubicTo(x(.03f), y(-.13f), x(.07f), y(-.21f), x(.14f), y(-.22f))
        path.cubicTo(x(.28f), y(-.24f), x(.38f), y(-.10f), x(.5f), y(0f))
        path.cubicTo(x(.25f), y(-.02f), x(-.25f), y(-.02f), x(-.5f), y(0f))
        path.close()
        path.moveTo(x(-.5f), y(0f))
        path.cubicTo(x(-.25f), y(.05f), x(.25f), y(.05f), x(.5f), y(0f))
        path.cubicTo(x(.38f), y(.2f), x(.18f), y(.30f), x(0f), y(.30f))
        path.cubicTo(x(-.18f), y(.30f), x(-.38f), y(.2f), x(-.5f), y(0f))
        path.close()
        canvas.drawPath(path, p)
        // the creases of a lip print
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.018f
        p.color = C.alpha(C.BG, t)
        for (v in floatArrayOf(-.3f, -.18f, -.06f, .06f, .18f, .3f)) {
            canvas.drawLine(x(v), y(-.12f), x(v * 1.05f), y(-.04f), p)
            canvas.drawLine(x(v), y(.06f), x(v * 1.05f), y(.2f), p)
        }
        canvas.restore()
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        if (ok && C.glam) { drawKiss(canvas, s); return }
        if (C.aero) { aeroMark(canvas, s, ok, t, p, path, seg); return }
        val c = if (ok) C.GREEN else C.RED
        p.strokeWidth = s * 0.07f
        p.style = Paint.Style.FILL
        p.color = C.alpha(c, 0.15f)
        canvas.drawCircle(s / 2, s / 2, s / 2 - p.strokeWidth, p)
        p.style = Paint.Style.STROKE
        p.color = c
        canvas.drawCircle(s / 2, s / 2, s / 2 - p.strokeWidth, p)
        path.reset()
        if (ok) {
            path.moveTo(s * 0.30f, s * 0.52f); path.lineTo(s * 0.44f, s * 0.66f); path.lineTo(s * 0.71f, s * 0.38f)
        } else {
            path.moveTo(s * 0.35f, s * 0.35f); path.lineTo(s * 0.65f, s * 0.65f)
            path.moveTo(s * 0.65f, s * 0.35f); path.lineTo(s * 0.35f, s * 0.65f)
        }
        val pm = PathMeasure(path, false)
        seg.reset()
        do {
            pm.getSegment(0f, pm.length * t, seg, true)
        } while (pm.nextContour())
        canvas.drawPath(seg, p)
    }
}

/** Score ring for flashcards: GEM arc got/total. */
class ScoreRing(ctx: Context, private val got: Int, private val total: Int) : View(ctx) {
    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val box = RectF()

    init { contentDescription = "Score $got of $total" }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 600
            interpolator = DecelerateInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        p.strokeWidth = s * 0.08f
        val i = p.strokeWidth / 2 + 2
        box.set(i, i, s - i, s - i)
        p.color = C.SURFACE2
        canvas.drawArc(box, 0f, 360f, false, p)
        p.color = C.GEM
        val frac = if (total == 0) 0f else got.toFloat() / total
        if (frac > 0f) canvas.drawArc(box, -90f, 360f * frac * t, false, p)
        tp.color = C.TEXT
        tp.textSize = s * 0.22f
        canvas.drawText("$got/$total", s / 2, s / 2 - (tp.descent() + tp.ascent()) / 2, tp)
    }
}

/** A small still dot (unsaved markers, status). */
fun Context.dot(color: Int, size: Int = 8) = View(this).apply {
    background = oval(color)
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
}

/** A terminal-style block cursor that blinks slowly while shown. */
class BlinkCursor(ctx: Context) : View(ctx) {
    private var on = true
    private val tick = object : Runnable {
        override fun run() {
            on = !on
            alpha = if (on) 1f else 0f
            postDelayed(this, 700)
        }
    }

    init {
        background = ctx.shape(C.GEM, 1)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun sync() {
        removeCallbacks(tick)
        on = true
        alpha = 1f
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) postDelayed(tick, 700)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }
}

/**
 * The black cat: two glowing eyes in the current theme's eye colour, with slit pupils that drift,
 * blink now and then, widen when watching for a card, squint at a wrong password and smile (^ ^)
 * when something works.
 */
class CatEyes(ctx: Context, color: Int = C.AMBER) : View(ctx) {
    companion object {
        const val IDLE = 0
        const val WATCH = 1
        const val HAPPY = 2
        const val SQUINT = 3
        const val SLEEPY = 4
    }

    var mood = IDLE
        set(v) { field = v; invalidate() }
    var color = color
        set(v) { field = v; prepare(); invalidate() }

    /** Touch and hold the eyes to pet the cat: happy eyes and a purr. */
    var pettable = false
        set(v) {
            field = v
            if (v) {
                isClickable = true
                contentDescription = Personality.Say.PET_HINT
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            }
        }
    var onPet: (() -> Unit)? = null
    private var petting = false
    private var moodBeforePet = IDLE
    private val startPet = Runnable {
        parent?.requestDisallowInterceptTouchEvent(true)
        petting = true
        moodBeforePet = mood
        mood = HAPPY
        post(purr)
    }
    private val purr = object : Runnable {
        override fun run() {
            if (!petting) return
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            postDelayed(this, 75)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (!pettable) return super.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> postDelayed(startPet, 250)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(startPet)
                if (petting) {
                    petting = false
                    removeCallbacks(purr)
                    val back = moodBeforePet
                    postDelayed({ if (!petting && mood == HAPPY) mood = back }, 600)
                    onPet?.invoke()
                } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                    performClick()
                }
            }
        }
        return true
    }

    /** A tap makes the cat blink at you (also what TalkBack's double-tap does). */
    override fun performClick(): Boolean {
        super.performClick()
        blinkStart = t
        invalidate()
        return true
    }

    private var t = 0f
    private var blinkAt = 2f
    private var blinkStart = -1f
    private var anim: TimeAnimator? = null
    private val rnd = java.util.Random()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pupil = Paint(Paint.ANTI_ALIAS_FLAG).apply { setColor(Color.parseColor("#07050c")) }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply { setColor(Color.WHITE); alpha = 170 }
    private val smile = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val lens = Path()
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val hairPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val hair = Path()
    private val strands = Path()
    private var paperFrame = 0L
    private var hueFrame = 0L
    private var ew = 0f
    private var eh = 0f
    private val cxs = FloatArray(2)
    private var cy = 0f
    private val glows = arrayOfNulls<Shader>(2)
    private val glowRx = FloatArray(2)
    private val glowRy = FloatArray(2)
    private val fills = arrayOfNulls<Shader>(2)

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Show a mood for a moment, then go back. */
    fun flash(m: Int, ms: Long) {
        val prev = mood
        mood = m
        postDelayed({ if (mood == m) mood = prev }, ms)
    }

    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(x: Int, y: Int) = (x + (y - x) * f).toInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
    }

    private fun prepare() {
        if (width == 0 || height == 0) return
        if (C.pop || C.festive) {
            // Room on top for the mop-top or the Santa hat
            ew = width * 0.34f
            eh = minOf(height * 0.46f, ew * 0.62f)
            cy = height * 0.64f
        } else if (C.glam || C.aero) {
            // Room underneath for the feather boa, or the reflection on Aero's glossy floor
            ew = width * 0.34f
            eh = minOf(height * 0.5f, ew * 0.62f)
            cy = height * 0.40f
        } else {
            ew = width * 0.36f
            eh = minOf(height * 0.66f, ew * 0.62f)
            cy = height / 2f
        }
        cxs[0] = width * 0.28f
        cxs[1] = width * 0.72f
        if (C.pop) buildHair()
        if (C.festive) buildHat()
        if (C.cosmic) buildStars()
        if (C.glam) buildBoa()
        if (C.paper) {
            // E-ink can't do gradients, so the eyes are a dithered grey with an ink outline.
            val d = resources.displayMetrics.density
            fill.shader = EInk.dither(color, 1.2f * d)
            fill.isFilterBitmap = false
            ink.strokeWidth = 1.6f * d
            return
        }
        for (i in 0..1) {
            val cx = cxs[i]
            // The glow must fade out before it reaches the view's edge, or it gets cut off into a box.
            // It's an oval that fits the space around each eye, with room to spare for the flicker.
            val rx = minOf(ew * 0.95f, cx, width - cx) / 1.15f
            val ry = minOf(ew * 0.95f, cy, height - cy) / 1.15f
            glowRx[i] = rx
            glowRy[i] = ry
            val color = eyeColor(i)
            glows[i] = RadialGradient(cx, cy, rx,
                intArrayOf(C.alpha(color, 0.30f), C.alpha(color, 0.12f), C.alpha(color, 0f)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            fills[i] = RadialGradient(cx, cy - eh * 0.1f, ew * 0.58f,
                intArrayOf(mix(color, Color.WHITE, 0.35f), color, mix(color, Color.BLACK, 0.35f)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); prepare() }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                setTimeListener { _, _, dt ->
                    t += dt / 1000f
                    if (Personality.CAT_BLINKS && (mood == IDLE || mood == WATCH)) {
                        if (blinkStart < 0f && t >= blinkAt) blinkStart = t
                        if (blinkStart >= 0f && t - blinkStart > blinkLen) {
                            blinkStart = -1f
                            blinkAt = t + 2.5f + rnd.nextFloat() * 4f
                        }
                    }
                    // Shine On: move the eyes along the colour wheel about ten times a second.
                    if (spectrum()) {
                        hueFrame += dt
                        if (hueFrame >= 100L) { hueFrame = 0L; prepare() }
                    }
                    // E-ink refreshes slowly: Paper redraws about 4 times a second.
                    if (C.paper) {
                        paperFrame += dt
                        if (paperFrame < 250L) return@setTimeListener
                        paperFrame = 0L
                    }
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() {
        anim?.cancel(); anim = null
        petting = false
        removeCallbacks(startPet); removeCallbacks(purr)
        super.onDetachedFromWindow()
    }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    /** Candle flicker for ritual themes: 0.8 to 1.1, never repeating exactly. */
    private fun flicker(): Float {
        if (!C.ritual) return 1f
        val n = (Math.sin(t * 7.3) + Math.sin(t * 11.1 + 1.0) + Math.sin(t * 3.7 + 2.0)) / 3.0
        return (0.95 + 0.15 * n).toFloat()
    }

    private val blinkLen get() = if (C.paper) 0.5f else 0.18f

    private fun openness(): Float {
        val base = when (mood) { SQUINT -> 0.42f; SLEEPY -> 0.32f; else -> 1f }
        if (blinkStart < 0f) return base
        val p = ((t - blinkStart) / blinkLen).coerceIn(0f, 1f)
        val closed = if (p < 0.5f) p * 2f else (1f - p) * 2f
        return base * (1f - 0.92f * closed)
    }

    /** Merseybeat's cat wears a 60s mop-top: a round fringe with scalloped locks and its ears poking out. */
    private fun buildHair() {
        val w = width.toFloat()
        val l = w * 0.06f; val r = w * 0.94f
        val top = cy - eh * 1.12f; val edge = cy - eh * 0.40f; val side = cy + eh * 0.15f
        val ear = height * 0.015f
        hair.reset()
        hair.moveTo(l, side)
        hair.quadTo(l - w * 0.02f, top + eh * 0.25f, w * 0.2f, top + eh * 0.12f)
        hair.lineTo(w * 0.235f, ear)
        hair.lineTo(w * 0.33f, top - eh * 0.02f)
        hair.quadTo(w * 0.5f, top - eh * 0.30f, w * 0.67f, top - eh * 0.02f)
        hair.lineTo(w * 0.765f, ear)
        hair.lineTo(w * 0.8f, top + eh * 0.12f)
        hair.quadTo(r + w * 0.02f, top + eh * 0.25f, r, side)
        hair.quadTo(r - w * 0.02f, side + eh * 0.12f, r - w * 0.05f, side - eh * 0.05f)
        val ir = r - w * 0.05f; val il = l + w * 0.05f
        hair.quadTo(ir + w * 0.005f, edge, ir - w * 0.02f, edge)
        val n = 9
        val a0 = ir - w * 0.02f
        val span = ir - il - w * 0.04f
        for (i in 0 until n) {
            val a = a0 - span * i / n
            val b = a0 - span * (i + 1) / n
            hair.quadTo((a + b) / 2f, edge + eh * 0.22f, b, edge)
        }
        hair.quadTo(il - w * 0.005f, edge, il, side - eh * 0.05f)
        hair.quadTo(l + w * 0.02f, side + eh * 0.12f, l, side)
        hair.close()
        strands.reset()
        for (k in 1..7) {
            val x = l + (r - l) * k / 8f
            strands.moveTo(w * 0.5f + (x - w * 0.5f) * 0.3f, top + eh * 0.05f)
            strands.quadTo(x, top + eh * 0.25f, x + (x - w * 0.5f) * 0.08f, edge - eh * 0.02f)
        }
        hairPaint.color = C.TEXT
        strandPaint.color = mix(C.TEXT, C.BG, 0.3f)
        strandPaint.strokeWidth = 0.8f * resources.displayMetrics.density
    }

    /** Disco, Occasionally gives the cat odd eyes: pink on the left, blue on the right. Shine On's
     *  eyes drift through every colour, the right one a little ahead of the left. */
    private fun eyeColor(i: Int): Int = when {
        C.glam && i == 1 && color == C.AMBER -> Color.parseColor(Personality.ODD_EYE)
        spectrum() -> spectrumColor(i * 36f)
        else -> color
    }

    private fun spectrum() = C.cosmic && Personality.SPECTRUM_EYES && color == C.AMBER

    private val hat = Path()
    private val hatPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val furPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val band = RectF()

    /** Christmas: a floppy Santa hat with a fur band, its tip flopping to the right over a pompom. */
    private fun buildHat() {
        val w = width.toFloat(); val h = height.toFloat()
        val bandY = cy - eh * 0.62f
        val l = w * 0.10f; val r = w * 0.90f
        hat.reset()
        hat.moveTo(l + w * 0.04f, bandY)
        hat.quadTo(w * 0.30f, h * 0.02f, w * 0.62f, h * 0.03f)
        hat.quadTo(w * 0.86f, h * 0.02f, w * 0.93f, bandY - eh * 0.05f)
        hat.quadTo(w * 0.80f, bandY - eh * 0.55f, w * 0.60f, h * 0.16f)
        hat.quadTo(w * 0.70f, bandY - eh * 0.2f, r - w * 0.04f, bandY)
        hat.close()
        val bh = eh * 0.30f
        band.set(l, bandY - bh / 2f, r, bandY + bh / 2f)
        hatPaint.color = Color.parseColor("#c8283a")
        furPaint.color = Color.parseColor("#f4efe4")
    }

    private fun drawHat(canvas: Canvas) {
        canvas.drawPath(hat, hatPaint)
        val rr = band.height() / 2f
        canvas.drawRoundRect(band, rr, rr, furPaint)
        canvas.drawCircle(width * 0.93f, cy - eh * 0.67f, eh * 0.2f, furPaint)
    }

    // Disco, Occasionally: a pink feather boa draped under the eyes. Feathers are short strokes
    // fanning out of a soft core, placed by a fixed random seed so the boa never changes shape.
    private val boaCore = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boaPaints = Array(4) { Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND } }
    private val boaLines = Array(4) { FloatArray(0) }
    private val boaDots = FloatArray(80)
    private var boaR = 0f

    private fun buildBoa() {
        val w = width.toFloat()
        val cols = intArrayOf(Color.parseColor("#d65c8c"), Color.parseColor("#ee7ca6"), Color.parseColor("#f6a0c0"), Color.parseColor("#c8466f"))
        fun line(t: Float) = cy + eh * 0.80f + Math.sin(t * Math.PI).toFloat() * eh * 0.14f
        boaR = eh * 0.15f
        boaCore.color = cols[1]
        for (i in 0 until 40) {
            val t = i / 39f
            boaDots[i * 2] = -0.03f * w + t * 1.06f * w
            boaDots[i * 2 + 1] = line(t)
        }
        val r = java.util.Random(1970)
        val segs = Array(4) { ArrayList<Float>() }
        repeat(260) {
            val t = r.nextFloat()
            val x = -0.03f * w + t * 1.06f * w
            val y = line(t)
            val a = r.nextFloat() * 6.2832f
            val len = eh * (0.12f + r.nextFloat() * 0.16f)
            val k = r.nextInt(4)
            segs[k].add(x); segs[k].add(y)
            segs[k].add(x + Math.cos(a.toDouble()).toFloat() * len); segs[k].add(y + Math.sin(a.toDouble()).toFloat() * len * 0.8f)
        }
        for (k in 0 until 4) {
            boaLines[k] = segs[k].toFloatArray()
            boaPaints[k].color = cols[k]
            boaPaints[k].strokeWidth = maxOf(1f, eh * 0.035f)
        }
    }

    private fun drawBoa(canvas: Canvas) {
        for (i in 0 until 40) canvas.drawCircle(boaDots[i * 2], boaDots[i * 2 + 1], boaR, boaCore)
        for (k in 0 until 4) canvas.drawLines(boaLines[k], boaPaints[k])
    }

    /** Paper: flat ink drawing, no glow, no shine gradient. */
    private fun drawPaper(canvas: Canvas, open: Float) {
        ink.color = C.TEXT
        for (i in 0..1) {
            val cx = cxs[i]
            if (mood == HAPPY) {
                smile.color = C.TEXT
                smile.strokeWidth = eh * 0.16f
                lens.reset()
                lens.moveTo(cx - ew * 0.38f, cy + eh * 0.18f)
                lens.quadTo(cx, cy - eh * 0.6f, cx + ew * 0.38f, cy + eh * 0.18f)
                canvas.drawPath(lens, smile)
                continue
            }
            val hh = eh / 2f * open
            lens.reset()
            lens.moveTo(cx - ew / 2f, cy)
            lens.quadTo(cx, cy - hh * 2f, cx + ew / 2f, cy)
            lens.quadTo(cx, cy + hh * 2f, cx - ew / 2f, cy)
            lens.close()
            canvas.drawPath(lens, fill)
            canvas.save()
            canvas.clipPath(lens)
            val pw = ew * when (mood) { WATCH -> 0.30f; SQUINT -> 0.07f; SLEEPY -> 0.10f; else -> 0.13f }
            val ph = eh * 0.95f
            val dx = if (mood == WATCH) 0f else (Math.sin(t * 0.5).toFloat() * ew * 0.10f)
            pupil.color = C.TEXT
            canvas.drawOval(cx + dx - pw / 2f, cy - ph / 2f, cx + dx + pw / 2f, cy + ph / 2f, pupil)
            shine.color = C.CRUST; shine.alpha = 255
            canvas.drawCircle(cx + dx - ew * 0.14f, cy - eh * 0.18f, ew * 0.05f, shine)
            canvas.restore()
            canvas.drawPath(lens, ink)
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (ew == 0f) prepare()
        if (ew == 0f) return
        val open = openness()
        if (C.paper) { drawPaper(canvas, open); return }
        // Aero: the eyes are reflected in a glossy floor
        if (C.aero && Personality.AERO_REFLECTION) reflect(canvas, width.toFloat(), height.toFloat(), cy + eh * 0.62f, eh * 0.9f) { drawEyes(it, open) }
        drawEyes(canvas, open)
        if (C.pop) {
            canvas.drawPath(hair, hairPaint)
            canvas.drawPath(strands, strandPaint)
        }
        if (C.festive) drawHat(canvas)
        if (C.glam) drawBoa(canvas)
        if (C.cosmic) drawStars(canvas)
    }

    private fun drawEyes(canvas: Canvas, open: Float) {
        val f = flicker()
        glow.alpha = (255 * f.coerceAtMost(1f)).toInt()
        for (i in 0..1) {
            val cx = cxs[i]
            glow.shader = glows[i]
            canvas.save()
            canvas.scale(f, f * glowRy[i] / glowRx[i], cx, cy)
            canvas.drawCircle(cx, cy, glowRx[i], glow)
            canvas.restore()
            if (mood == HAPPY) {
                smile.color = eyeColor(i)
                smile.strokeWidth = eh * 0.2f
                lens.reset()
                lens.moveTo(cx - ew * 0.38f, cy + eh * 0.18f)
                lens.quadTo(cx, cy - eh * 0.6f, cx + ew * 0.38f, cy + eh * 0.18f)
                canvas.drawPath(lens, smile)
                continue
            }
            val hh = eh / 2f * open
            lens.reset()
            lens.moveTo(cx - ew / 2f, cy)
            lens.quadTo(cx, cy - hh * 2f, cx + ew / 2f, cy)
            lens.quadTo(cx, cy + hh * 2f, cx - ew / 2f, cy)
            lens.close()
            fill.shader = fills[i]
            canvas.drawPath(lens, fill)
            canvas.save()
            canvas.clipPath(lens)
            val pw = ew * when (mood) { WATCH -> 0.30f; SQUINT -> 0.07f; SLEEPY -> 0.10f; else -> 0.13f }
            val ph = eh * 0.95f
            val dx = if (mood == WATCH) 0f else (Math.sin(t * 0.5).toFloat() * ew * 0.10f)
            canvas.drawOval(cx + dx - pw / 2f, cy - ph / 2f, cx + dx + pw / 2f, cy + ph / 2f, pupil)
            canvas.drawCircle(cx + dx - ew * 0.14f, cy - eh * 0.18f, ew * 0.05f, shine)
            if (C.aero) {
                // a glossy cap across the top of each eye, like a glass orb
                gloss.color = C.alpha(Color.WHITE, 0.55f)
                canvas.drawOval(cx - ew * 0.34f, cy - hh * 0.95f, cx + ew * 0.34f, cy - hh * 0.12f, gloss)
            }
            canvas.restore()
        }
    }

    private val gloss = Paint(Paint.ANTI_ALIAS_FLAG)

    // Shine On: a few tiny stars twinkling around the cat's head.
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val starXY = FloatArray(14)

    private fun buildStars() {
        val r = java.util.Random(1973)
        for (i in 0 until 7) {
            // keep them off the eyes: along the top and the outer edges
            val side = r.nextInt(3)
            starXY[i * 2] = when (side) { 0 -> width * (0.04f + r.nextFloat() * 0.10f); 1 -> width * (0.86f + r.nextFloat() * 0.10f); else -> width * (0.25f + r.nextFloat() * 0.5f) }
            starXY[i * 2 + 1] = if (side == 2) height * (0.03f + r.nextFloat() * 0.12f) else height * (0.1f + r.nextFloat() * 0.8f)
        }
    }

    private fun drawStars(canvas: Canvas) {
        val d = resources.displayMetrics.density
        for (i in 0 until 7) {
            val tw = 0.5f + 0.5f * Math.sin((t * 1.3f + i * 1.7f).toDouble()).toFloat()
            starPaint.color = C.alpha(if (i % 3 == 0) spectrumColor(i * 50f) else C.TEXT, 0.25f + 0.6f * tw)
            val x = starXY[i * 2]; val y = starXY[i * 2 + 1]
            val sz = (1.2f + 1.6f * tw) * d
            canvas.drawRect(x - sz, y - sz * 0.16f, x + sz, y + sz * 0.16f, starPaint)
            canvas.drawRect(x - sz * 0.16f, y - sz, x + sz * 0.16f, y + sz, starPaint)
        }
    }
}

/**
 * Shine On's spectrum: a colour on the wheel that turns once every SPECTRUM_SECONDS. It comes from
 * the clock, so the app, the widget and the icon all agree on today's colour at any moment.
 */
fun spectrumColor(offsetDeg: Float = 0f): Int {
    val period = Personality.SPECTRUM_SECONDS * 1000L
    val hue = ((System.currentTimeMillis() % period) * 360f / period + offsetDeg) % 360f
    return Color.HSVToColor(floatArrayOf(hue, 0.62f, 1f))
}

/** An icon that turns slowly while shown (the ritual sigil, or the pop record, behind the cat). */
class SlowSpin(ctx: Context, res: Int, color: Int, private val degPerMs: Float = 0.006f) : ImageView(ctx) {
    private var anim: TimeAnimator? = null
    private var extra = 0f

    /** A flick of the record: it speeds up, then slows back to its lazy pace. */
    fun spin() { extra = minOf(extra + 0.9f, 2.4f) }

    init {
        setImageResource(res)
        setColorFilter(color)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                setTimeListener { _, _, dt ->
                    rotation = (rotation + dt * (degPerMs + extra)) % 360f
                    if (extra > 0f) extra = if (extra < 0.005f) 0f else extra * Math.exp(-dt / 700.0).toFloat()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }
}

// =================================================================== Merseybeat bits

/**
 * The yellow submarine: it sails slowly across under a wavy waterline, bobbing and trailing
 * bubbles, then comes round again. Tap it and it answers with a sonar ping.
 */
class Submarine(ctx: Context) : View(ctx) {
    var onWave: (() -> Unit)? = null
    private val sub = ctx.getDrawable(R.drawable.ic_submarine)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private var anim: TimeAnimator? = null
    private var t = 0f
    private var ping = -1f

    init {
        isClickable = true
        contentDescription = "A yellow submarine. Tap to wave."
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        ping = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onWave?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            // Only a tap on the submarine itself counts
            val (x, y) = subPos()
            val d = resources.displayMetrics.density
            if (e.x in x - 8 * d..x + 56 * d && e.y in y - 8 * d..y + 40 * d) performClick()
        }
        return true
    }

    /** One crossing takes 18 seconds, then a 4-second pause off screen. */
    private fun subPos(): Pair<Float, Float> {
        val d = resources.displayMetrics.density
        val sw = 48 * d
        val cycle = 22f
        val f = ((t % cycle) / 18f).coerceAtMost(1.2f)
        val x = -sw + (width + sw * 2) * f
        val y = height * 0.30f + Math.sin(t * 1.6).toFloat() * 2.5f * d
        return x to y
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    acc += dt
                    if (acc < 33L) return@setTimeListener
                    t += minOf(acc, 100L) / 1000f
                    if (ping >= 0f) { ping += acc / 1000f; if (ping > 1.4f) ping = -1f }
                    acc = 0L
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        // the sea: a few wavy lines in the theme's blue
        wave.strokeWidth = 1.5f * d
        for (k in 0..2) {
            val y0 = h * 0.22f + k * h * 0.28f
            wave.color = C.alpha(C.BLUE, 0.28f - k * 0.06f)
            path.reset()
            var x = -((t * (12 + k * 6) * d) % (24 * d))
            path.moveTo(x, y0)
            while (x < w) {
                path.quadTo(x + 6 * d, y0 - 3 * d, x + 12 * d, y0)
                path.quadTo(x + 18 * d, y0 + 3 * d, x + 24 * d, y0)
                x += 24 * d
            }
            canvas.drawPath(path, wave)
        }
        val (sx, sy) = subPos()
        // bubbles rising from behind the propeller
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f * d
        for (b in 0..3) {
            val age = ((t * 0.9f + b * 0.27f) % 1f)
            p.color = C.alpha(C.BLUE, 0.5f * (1f - age))
            canvas.drawCircle(sx - 4 * d - age * 6 * d, sy + 20 * d - age * 22 * d, (1.5f + age * 2f) * d, p)
        }
        p.style = Paint.Style.FILL
        // sonar ping
        if (ping >= 0f) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2 * d
            p.color = C.alpha(C.GEM, (1f - ping / 1.4f) * 0.8f)
            canvas.drawCircle(sx + 24 * d, sy + 16 * d, (10 + ping * 40) * d, p)
            p.style = Paint.Style.FILL
        }
        sub?.setBounds(sx.toInt(), sy.toInt(), (sx + 48 * d).toInt(), (sy + 32 * d).toInt())
        sub?.draw(canvas)
    }
}

/** A British street sign: white plate, thin black border, black capitals and a red district code. */
fun Context.streetSign(name: String, district: String): View {
    val plate = row().apply { gravity = Gravity.CENTER }
    val white = Color.parseColor("#fffdf6")
    val outer = GradientDrawable().apply { setColor(white); cornerRadius = dpf(3f); setStroke(dp(1), C.alpha(C.TEXT, 0.25f)) }
    val inner = GradientDrawable().apply { setColor(Color.TRANSPARENT); cornerRadius = dpf(2f); setStroke(dp(2), C.TEXT) }
    plate.background = LayerDrawable(arrayOf(outer, InsetDrawable(inner, dp(3))))
    plate.setPadding(dp(14), dp(7), dp(12), dp(7))
    plate.addView(TextView(this).apply {
        text = name.uppercase()
        textSize = 15f
        typeface = POP_BOLD
        letterSpacing = 0.08f
        setTextColor(Color.parseColor("#141210"))
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.END
    }, lin(-2, -2).apply { weight = 0f })
    plate.addView(TextView(this).apply {
        text = district
        textSize = 11f
        typeface = POP_BOLD
        setTextColor(Color.parseColor("#b3261e"))
    }, lin(-2, -2).apply { setMargins(dp(8), dp(2), 0, 0) })
    plate.contentDescription = "$name, $district"
    return plate
}

// =================================================================== Paper (e-ink)

/**
 * Everything that makes the Paper theme look like an e-ink screen: grain, a slight blur, dithered
 * fills, and the page-turn flash with a fading ghost of the last screen.
 */
object EInk {
    private var tile: Bitmap? = null

    /** A tile of paper grain: faint dark and light specks, two pixels each. */
    fun grainBitmap(): Bitmap {
        tile?.let { return it }
        val n = 96
        val b = Bitmap.createBitmap(n * 2, n * 2, Bitmap.Config.ARGB_8888)
        val r = java.util.Random(1966)
        val g = Personality.PAPER_GRAIN.coerceIn(0, 40)
        for (y in 0 until n) for (x in 0 until n) {
            val v = r.nextInt(100)
            val c = when {
                v < 45 -> Color.argb(r.nextInt(g + 1), 20, 20, 18)
                v < 60 -> Color.argb(r.nextInt(g + 1), 255, 255, 250)
                else -> Color.TRANSPARENT
            }
            b.setPixel(x * 2, y * 2, c); b.setPixel(x * 2 + 1, y * 2, c)
            b.setPixel(x * 2, y * 2 + 1, c); b.setPixel(x * 2 + 1, y * 2 + 1, c)
        }
        tile = b
        return b
    }

    /** A 50% checkerboard of [color] with [cell]-pixel squares: how e-ink fakes grey. */
    fun dither(color: Int, cell: Float): Shader {
        val b = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        b.setPixel(0, 0, color); b.setPixel(1, 1, color)
        return BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(cell, cell) })
        }
    }

    /** Grain on top and a slight blur on [v] in the Paper theme; removes both otherwise. */
    fun dress(v: View) {
        val on = C.paper
        v.foreground = if (on && Personality.PAPER_GRAIN > 0) BitmapDrawable(v.resources, grainBitmap()).apply {
            setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        } else null
        if (Build.VERSION.SDK_INT >= 31) {
            val px = Personality.PAPER_FUZZ * v.resources.displayMetrics.density
            v.setRenderEffect(if (on && px > 0.05f) RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP) else null)
        }
    }

    /** A half-size picture of [v], taken just before a page turn, for the ghost. */
    fun snapshot(v: View): Bitmap? {
        if (!C.paper || !Personality.PAPER_GHOST || v.width == 0 || v.height == 0) return null
        v.overlay.clear()   // don't photograph a flash that's still on screen
        return try {
            val b = Bitmap.createBitmap(v.width / 2, v.height / 2, Bitmap.Config.RGB_565)
            val c = Canvas(b)
            c.scale(0.5f, 0.5f)
            v.draw(c)
            b
        } catch (e: Throwable) { null }
    }

    private val pending = mutableListOf<Runnable>()

    /**
     * The e-reader page turn: a dark flash, a light flash, then the new page with a faint ghost of
     * the old one that fades out in steps.
     */
    fun pageTurn(root: View, ghost: Bitmap?, flash: Boolean) {
        pending.forEach { root.removeCallbacks(it) }
        pending.clear()
        val ov = root.overlay
        ov.clear()
        val w = root.width; val h = root.height
        if (w == 0 || h == 0) return
        val cover = ColorDrawable(Color.TRANSPARENT).apply { setBounds(0, 0, w, h) }
        val g = ghost?.let { BitmapDrawable(root.resources, it).apply { setBounds(0, 0, w, h); alpha = 0 } }
        if (g != null) ov.add(g)
        ov.add(cover)
        var at = 0L
        fun step(delay: Long, f: () -> Unit) {
            at += delay
            val r = Runnable { f(); root.invalidate() }
            pending.add(r)
            if (at == 0L) r.run() else root.postDelayed(r, at)
        }
        if (flash) {
            step(0) { cover.color = C.alpha(C.TEXT, 0.92f) }
            step(70) { cover.color = C.BG }
            step(70) { cover.color = Color.TRANSPARENT; g?.alpha = 26 }
        } else {
            step(0) { g?.alpha = 26 }
        }
        step(450) { g?.alpha = 16 }
        step(450) { g?.alpha = 8 }
        step(450) { ov.clear(); pending.clear() }
    }
}

// =================================================================== Christmas bits

/** A string of lights hanging under the title. They twinkle; tap them and they all flash. */
class FairyLights(ctx: Context) : View(ctx) {
    var onTwinkle: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val colors = Personality.LIGHTS.map { Color.parseColor(it) }
    private var anim: TimeAnimator? = null
    private var t = 0f
    private var flash = -1f

    init {
        isClickable = true
        contentDescription = Personality.Say.LIGHTS_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        flash = 0f
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onTwinkle?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    t += dt / 1000f
                    if (flash >= 0f) { flash += dt / 1000f; if (flash > 1.2f) flash = -1f }
                    acc += dt
                    if (acc >= 50L || flash >= 0f) { acc = 0L; invalidate() }   // about 20 fps is plenty for lights
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat()
        val top = 3 * d
        val sag = height - 10 * d
        val spans = 3
        val spanW = w / spans
        wire.color = C.alpha(C.TEXT, 0.35f)
        wire.strokeWidth = 1.2f * d
        path.reset()
        path.moveTo(0f, top)
        for (i in 0 until spans) path.quadTo(spanW * (i + 0.5f), top + sag * 2f, spanW * (i + 1), top)
        canvas.drawPath(path, wire)
        val n = 18
        for (i in 0 until n) {
            val x = (i + 0.5f) * w / n
            // y on the sagging wire at x: each span is a parabola
            val f = (x % spanW) / spanW
            val y = top + sag * 4f * f * (1f - f)
            val c = colors[i % colors.size]
            val tw = 0.55f + 0.45f * Math.sin((t * 2.2f + i * 1.7f).toDouble()).toFloat()
            val bright = if (flash >= 0f) (if (((flash * 8).toInt() + i) % 2 == 0) 1f else 0.25f) else tw
            p.color = C.alpha(c, 0.22f * bright)
            canvas.drawCircle(x, y + 4 * d, 7 * d, p)
            p.color = C.alpha(C.TEXT, 0.5f)
            canvas.drawRect(x - 1.6f * d, y - 0.5f * d, x + 1.6f * d, y + 2 * d, p)
            p.color = C.alpha(c, 0.35f + 0.65f * bright)
            canvas.drawOval(x - 2.6f * d, y + 1.5f * d, x + 2.6f * d, y + 8 * d, p)
        }
    }
}

/** Snow drifting down behind everything. Not clickable, so touches go straight through. */
class Snowfall(ctx: Context) : View(ctx) {
    private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val sway: Float, val phase: Float, val a: Float)
    private val flakes = mutableListOf<Flake>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = java.util.Random()
    private var anim: TimeAnimator? = null
    private var t = 0f

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    private fun flake(top: Boolean): Flake {
        val d = resources.displayMetrics.density
        val r = (1.2f + rnd.nextFloat() * 2.4f) * d
        return Flake(
            rnd.nextFloat() * width,
            if (top) -r * 2 else rnd.nextFloat() * height,
            r,
            (14f + rnd.nextFloat() * 26f) * d * (r / (3f * d)).coerceAtLeast(0.5f),
            (6f + rnd.nextFloat() * 14f) * d,
            rnd.nextFloat() * 6.28f,
            0.35f + rnd.nextFloat() * 0.5f
        )
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        flakes.clear()
        if (w > 0 && h > 0) repeat(Personality.SNOWFLAKES) { flakes.add(flake(false)) }
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    // 30 frames a second is smooth enough for snow and kinder to the battery
                    acc += dt
                    if (acc < 33L) return@setTimeListener
                    val s = minOf(acc, 100L) / 1000f
                    acc = 0L
                    t += s
                    for (i in flakes.indices) {
                        val f = flakes[i]
                        f.y += f.speed * s
                        if (f.y > height + f.r * 2) flakes[i] = flake(true)
                    }
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        for (f in flakes) {
            p.color = C.alpha(Color.WHITE, f.a)
            val x = f.x + Math.sin((t * 0.9f + f.phase).toDouble()).toFloat() * f.sway
            canvas.drawCircle(x, f.y, f.r, p)
        }
    }
}

// =================================================================== Disco, Occasionally bits

/**
 * A disco ball turning on its string, catching light: tiles glint as they come round and flecks
 * of colour drift around it. Tap it and it spins up.
 */
class DiscoBall(ctx: Context) : View(ctx) {
    var onSpin: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clip = Path()
    private var anim: TimeAnimator? = null
    private var t = 0f
    private var rot = 0f
    private var extra = 0f
    private val flecks = intArrayOf(Color.parseColor("#ff7aa8"), Color.parseColor("#ffd166"), Color.parseColor("#7fd6a8"), Color.parseColor("#9cc3ff"))

    init {
        isClickable = true
        contentDescription = Personality.Say.DISCO_DESC
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        extra = minOf(extra + 3f, 8f)
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onSpin?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val r = minOf(width, height) * 0.30f
            val dx = e.x - width / 2f; val dy = e.y - height * 0.38f
            if (dx * dx + dy * dy <= r * r * 1.3f) performClick()
        }
        return true
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    acc += dt
                    if (acc < 33L) return@setTimeListener
                    val s = minOf(acc, 100L) / 1000f
                    acc = 0L
                    t += s
                    rot += s * (0.35f + extra)
                    if (extra > 0f) extra = if (extra < 0.01f) 0f else extra * Math.exp(-s / 0.9).toFloat()
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val r = minOf(w, h) * 0.30f
        val cx = w / 2f; val cy = h * 0.38f
        // flecks of reflected light drifting around the ball
        for (i in 0 until 14) {
            val a = rot * 0.6f + i * 0.449f
            val rr = r * (1.18f + 0.22f * ((i * 37) % 10) / 10f)
            val x = cx + Math.cos(a.toDouble()).toFloat() * rr
            val y = cy + Math.sin(a.toDouble()).toFloat() * rr * 0.75f
            val tw = 0.35f + 0.65f * (0.5f + 0.5f * Math.sin((t * 3f + i * 1.3f).toDouble()).toFloat())
            p.color = C.alpha(flecks[i % flecks.size], 0.75f * tw)
            val sz = (2f + (i % 3)) * d * tw
            canvas.drawRect(x - sz, y - sz * 0.25f, x + sz, y + sz * 0.25f, p)
            canvas.drawRect(x - sz * 0.25f, y - sz, x + sz * 0.25f, y + sz, p)
        }
        // the string
        p.color = C.alpha(C.TEXT, 0.4f)
        canvas.drawRect(cx - 0.6f * d, 0f, cx + 0.6f * d, cy - r, p)
        // the ball: silver with a soft light from the upper left
        p.shader = RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.5f,
            intArrayOf(Color.parseColor("#ffffff"), Color.parseColor("#d9d2d6"), Color.parseColor("#9a9096")),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, p)
        p.shader = null
        canvas.save()
        clip.reset(); clip.addCircle(cx, cy, r, Path.Direction.CW)
        canvas.clipPath(clip)
        // mirror tiles: rows of latitude, columns of longitude that turn with the ball
        val rows = 9
        val cols = 18
        for (i in 0 until rows) {
            val lat0 = (-Math.PI / 2 + Math.PI * i / rows)
            val lat1 = (-Math.PI / 2 + Math.PI * (i + 1) / rows)
            val y0 = cy + Math.sin(lat0).toFloat() * r
            val y1 = cy + Math.sin(lat1).toFloat() * r
            val ring = Math.cos((lat0 + lat1) / 2).toFloat()
            for (j in 0 until cols) {
                val lon = rot + j * (2 * Math.PI / cols).toFloat()
                val face = Math.cos(lon.toDouble()).toFloat()
                if (face <= 0f) continue
                val x0 = cx + Math.sin(lon.toDouble()).toFloat() * r * ring
                val x1 = cx + Math.sin((lon + 2 * Math.PI / cols).toDouble()).toFloat() * r * ring
                // tiles glint when they face the light
                val glint = ((i * 7 + j * 13) % 11 == 0)
                val tw = 0.5f + 0.5f * Math.sin((t * 4f + i * 2.1f + j).toDouble()).toFloat()
                p.color = if (glint) C.alpha(Color.WHITE, 0.55f + 0.45f * tw)
                    else C.alpha(if ((i + j) % 2 == 0) Color.WHITE else Color.parseColor("#7d7278"), 0.18f * face)
                canvas.drawRect(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1), p)
            }
        }
        grid.color = C.alpha(Color.parseColor("#6d6368"), 0.45f)
        grid.strokeWidth = 0.8f * d
        for (i in 1 until rows) {
            val y = cy + Math.sin(-Math.PI / 2 + Math.PI * i / rows).toFloat() * r
            canvas.drawLine(cx - r, y, cx + r, y, grid)
        }
        canvas.restore()
        grid.color = C.alpha(C.TEXT, 0.25f)
        canvas.drawCircle(cx, cy, r, grid)
    }
}

/**
 * Keep Driving: a little pink convertible cruising along the bottom of the screen, the odd-eyed
 * cat at the wheel and its feather boa streaming behind. Music notes drift up as it goes. Tap it
 * and it honks back with a few hearts.
 */
class DriveBy(ctx: Context) : View(ctx) {
    var onHonk: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = Path()
    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val arc = RectF()
    private var anim: TimeAnimator? = null
    private var t = 0f
    private var honk = -1f
    private val pink = C.GEM
    private val boa = intArrayOf(Color.parseColor("#ee7ca6"), Color.parseColor("#f6a0c0"), Color.parseColor("#d65c8c"))

    init {
        isClickable = true
        contentDescription = "A pink convertible driving by. Tap to wave."
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        honk = 0f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        onHonk?.invoke()
        return true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val d = resources.displayMetrics.density
            val x = carX()
            if (e.x in x - 12 * d..x + 76 * d) performClick()
        }
        return true
    }

    /** One drive across takes 16 seconds, then a 5-second pause off screen. */
    private fun carX(): Float {
        val d = resources.displayMetrics.density
        val f = ((t % 21f) / 16f).coerceAtMost(1.2f)
        return -80 * d + (width + 110 * d) * f
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    acc += dt
                    if (acc < 33L) return@setTimeListener
                    val s = minOf(acc, 100L) / 1000f
                    acc = 0L
                    t += s
                    if (honk >= 0f) { honk += s; if (honk > 1.3f) honk = -1f }
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val roadY = h - 8 * d
        // the road: a soft line with dashes sliding past
        p.color = C.alpha(C.MUTED, 0.5f)
        canvas.drawRect(0f, roadY, w, roadY + 1.5f * d, p)
        p.color = C.alpha(C.MUTED, 0.8f)
        var x0 = -((t * 40 * d) % (28 * d))
        while (x0 < w) { canvas.drawRect(x0, roadY + 4 * d, x0 + 12 * d, roadY + 5.5f * d, p); x0 += 28 * d }

        val cx = carX()
        val bump = Math.abs(Math.sin(t * 9.0)).toFloat() * 0.6f * d
        val top = roadY - 30 * d - bump
        fun X(v: Float) = cx + v * d
        fun Y(v: Float) = top + v * d

        // music notes drifting up behind
        for (k in 0 until 3) {
            val age = (t * 0.6f + k / 3f) % 1f
            notePaint.color = C.alpha(if (k % 2 == 0) C.GEM else Color.parseColor(Personality.ODD_EYE), 0.8f * (1f - age))
            notePaint.textSize = (11 + k * 2) * d
            canvas.drawText(if (k == 1) "♫" else "♪", X(20f - age * 22f - k * 6f), Y(4f - age * 22f), notePaint)
        }
        // the boa streaming behind the cat
        for (i in 8 downTo 0) {
            val bx = 27f - i * 3.4f
            val by = 12f + Math.sin(t * 6.0 + i * 0.9).toFloat() * 1.6f + i * 0.15f
            p.color = boa[i % 3]
            canvas.drawCircle(X(bx), Y(by), (2.6f - i * 0.12f) * d, p)
        }
        // the cat: ears, head and its odd eyes
        p.color = C.TEXT
        canvas.drawCircle(X(30f), Y(8f), 4.5f * d, p)
        body.reset()
        body.moveTo(X(26f), Y(6f)); body.lineTo(X(26.5f), Y(0.8f)); body.lineTo(X(29.5f), Y(4f)); body.close()
        body.moveTo(X(34f), Y(6f)); body.lineTo(X(33.5f), Y(0.8f)); body.lineTo(X(30.5f), Y(4f)); body.close()
        canvas.drawPath(body, p)
        p.color = C.AMBER
        canvas.drawCircle(X(28f), Y(7.8f), 1.2f * d, p)
        p.color = Color.parseColor(Personality.ODD_EYE)
        canvas.drawCircle(X(32f), Y(7.8f), 1.2f * d, p)
        // the car body
        body.reset()
        body.moveTo(X(3f), Y(21f))
        body.quadTo(X(2f), Y(14f), X(7f), Y(13f))
        body.lineTo(X(22f), Y(13f)); body.lineTo(X(23f), Y(14.5f)); body.lineTo(X(36f), Y(14.5f)); body.lineTo(X(38f), Y(13f))
        body.quadTo(X(52f), Y(12.2f), X(58f), Y(14f))
        body.quadTo(X(62f), Y(15.5f), X(61.5f), Y(20f))
        body.lineTo(X(61.5f), Y(22f)); body.lineTo(X(3f), Y(22f)); body.close()
        p.color = pink
        canvas.drawPath(body, p)
        p.color = C.alpha(Color.WHITE, 0.45f)
        canvas.drawRect(X(8f), Y(15.6f), X(56f), Y(16.6f), p)
        // windshield, chrome and headlight
        p.color = Color.parseColor("#8cb4e6")
        p.strokeWidth = 1.4f * d
        canvas.drawLine(X(38.5f), Y(13.2f), X(41.5f), Y(5.5f), p)
        p.color = Color.parseColor("#bebac6")
        canvas.drawRect(X(60f), Y(20.4f), X(63.5f), Y(22f), p)
        canvas.drawRect(X(1f), Y(20.4f), X(4f), Y(22f), p)
        p.color = Color.parseColor("#ffdc78")
        canvas.drawCircle(X(59.7f), Y(16.5f), 1.3f * d, p)
        // wheels under half-round arches, spokes turning
        for (wx in floatArrayOf(14f, 49f)) {
            p.color = pink
            arc.set(X(wx - 6f), Y(18f), X(wx + 6f), Y(30f))
            canvas.drawArc(arc, 180f, 180f, true, p)
            p.color = C.TEXT
            canvas.drawCircle(X(wx), Y(24f), 5f * d, p)
            p.color = Color.parseColor("#cdc8d2")
            canvas.drawCircle(X(wx), Y(24f), 2.4f * d, p)
            p.color = C.TEXT
            p.strokeWidth = 0.8f * d
            for (k in 0 until 3) {
                val a = t * 8f + k * 2.094f
                canvas.drawLine(X(wx), Y(24f), X(wx) + Math.cos(a.toDouble()).toFloat() * 2.2f * d, Y(24f) + Math.sin(a.toDouble()).toFloat() * 2.2f * d, p)
            }
        }
        // a honk: hearts floating up
        if (honk >= 0f) {
            notePaint.textSize = 14 * d
            for (k in 0 until 3) {
                notePaint.color = C.alpha(if (k == 1) Color.parseColor(Personality.ODD_EYE) else C.GEM, 1f - honk / 1.3f)
                canvas.drawText("♥", X(44f + k * 7f), Y(6f - honk * 26f - k * 3f), notePaint)
            }
        }
    }
}

/** The card meter as a slice of watermelon: pink flesh with seeds over a pale green rind. */
class MelonMeter(ctx: Context, private val frac: Float, private val flesh: Int) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val h = height.toFloat()
        val r = h / 2f
        box.set(0f, 0f, width.toFloat(), h)
        p.color = Color.parseColor("#cfe8d6")
        canvas.drawRoundRect(box, r, r, p)
        p.color = Color.parseColor("#3f8f5e")
        canvas.drawRect(r, h - 2.5f * d, width - r, h, p)
        val fw = width * frac.coerceIn(0f, 1f)
        if (fw <= 0f) return
        canvas.save()
        canvas.clipRect(0f, 0f, fw, h)
        box.set(0f, 0f, width.toFloat(), h - 2.5f * d)
        p.color = flesh
        canvas.drawRoundRect(box, r, r, p)
        p.color = Color.parseColor("#2a1a20")
        var x = 9 * d
        var k = 0
        while (x < fw - 3 * d) {
            val y = if (k % 2 == 0) h * 0.32f else h * 0.55f
            canvas.drawOval(x - 1.3f * d, y - 0.9f * d, x + 1.3f * d, y + 0.9f * d, p)
            x += 14 * d; k++
        }
        canvas.restore()
    }
}

/** A concert ticket stub with the card's name on it. */
fun Context.ticketStub(name: String): View {
    val t = row()
    t.background = shape(C.CRUST, 6, C.GEM, 1)
    t.setPadding(dp(10), dp(6), dp(14), dp(6))
    t.addView(TextView(this).apply {
        text = Personality.Say.TICKET
        textSize = 9f
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.18f
        setTextColor(C.GEM)
    })
    t.addView(View(this).apply {
        background = GradientDrawable().apply { setStroke(dp(1), C.GEM, dpf(3f), dpf(3f)) }
    }, lin(dp(1), dp(22)).apply { setMargins(dp(10), 0, dp(10), 0) })
    t.addView(TextView(this).apply {
        text = name
        textSize = 17f
        typeface = SCRIPT_BOLD
        setTextColor(C.TEXT)
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.END
    })
    t.contentDescription = name
    return t
}

/** "treat people with kindness" in script, over a thin rainbow ribbon. */
fun Context.kindnessBanner(): View {
    val c = col().apply { gravity = Gravity.CENTER_HORIZONTAL }
    c.addView(TextView(this).apply {
        text = Personality.Say.KINDNESS
        textSize = 20f
        typeface = SCRIPT_BOLD
        setTextColor(C.GEM)
        gravity = Gravity.CENTER
    })
    val ribbon = row()
    for (hex in listOf("#e4405f", "#f28c38", "#f2c14e", "#4caf6e", "#3f7fd9", "#8e5bd0")) {
        ribbon.addView(View(this).apply { background = shape(Color.parseColor(hex), 2) }, lin(dp(22), dp(4)).apply { setMargins(dp(1), 0, dp(1), 0) })
    }
    c.addView(ribbon, lin(-2, -2).apply { setMargins(0, dp(4), 0, 0) })
    return c
}

/** Silver, pink and blue glitter twinkling in place behind the app. Touches go straight through. */
class Glitter(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var xs = FloatArray(0)
    private var ys = FloatArray(0)
    private var sizes = FloatArray(0)
    private var phases = FloatArray(0)
    private var kinds = IntArray(0)
    private val cols = intArrayOf(Color.parseColor("#8f86a0"), Color.parseColor("#b9b2c4"), C.GEM, Color.parseColor(Personality.ODD_EYE))
    private var anim: TimeAnimator? = null
    private var t = 0f

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val n = 70
        val r = java.util.Random(2026)
        val d = resources.displayMetrics.density
        xs = FloatArray(n) { r.nextFloat() * w }
        ys = FloatArray(n) { r.nextFloat() * h }
        sizes = FloatArray(n) { (1.2f + r.nextFloat() * 2.6f) * d }
        phases = FloatArray(n) { r.nextFloat() * 6.28f }
        kinds = IntArray(n) { val k = r.nextInt(10); if (k < 5) 0 else if (k < 8) 1 else if (k < 9) 2 else 3 }
    }

    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                var acc = 0L
                setTimeListener { _, _, dt ->
                    // Glitter only needs to shimmer: 15 frames a second
                    acc += dt
                    if (acc < 66L) return@setTimeListener
                    t += minOf(acc, 200L) / 1000f
                    acc = 0L
                    invalidate()
                }
                start()
            }
        } else {
            anim?.cancel(); anim = null
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); sync() }
    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); sync() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); sync() }

    override fun onDraw(canvas: Canvas) {
        for (i in xs.indices) {
            val tw = 0.5f + 0.5f * Math.sin((t * 1.8f + phases[i]).toDouble()).toFloat()
            if (tw < 0.15f) continue
            val sz = sizes[i] * (0.6f + 0.4f * tw)
            p.color = C.alpha(cols[kinds[i]], 0.55f * tw)
            val x = xs[i]; val y = ys[i]
            if (sizes[i] > 2.6f * resources.displayMetrics.density) {
                // the bigger flecks are little four-point stars
                canvas.drawRect(x - sz, y - sz * 0.18f, x + sz, y + sz * 0.18f, p)
                canvas.drawRect(x - sz * 0.18f, y - sz, x + sz * 0.18f, y + sz, p)
            } else {
                canvas.drawCircle(x, y, sz * 0.45f, p)
            }
        }
    }
}
