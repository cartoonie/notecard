package dev.ethan.notecard

import android.animation.ObjectAnimator
import android.animation.TimeAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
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

fun Context.shape(color: Int, r: Int, strokeColor: Int = 0, strokeDp: Int = 0) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dpf(r.toFloat())
    if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
}

/** Rounded only at the top (bottom sheets). */
fun Context.topShape(color: Int, r: Int) = GradientDrawable().apply {
    setColor(color)
    val x = dpf(r.toFloat())
    cornerRadii = floatArrayOf(x, x, x, x, 0f, 0f, 0f, 0f)
}

fun Context.oval(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

/** Pressed state: a TEXT-at-12% ripple over [content], clipped to a rounded shape. */
fun Context.ripple(content: Drawable?, r: Int): RippleDrawable =
    RippleDrawable(ColorStateList.valueOf(C.RIPPLE), content, shape(Color.WHITE, r))

fun borderlessRipple(): RippleDrawable = RippleDrawable(ColorStateList.valueOf(C.RIPPLE), null, null)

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
    if (bold) typeface = Typeface.DEFAULT_BOLD else if (medium) typeface = MEDIUM
}

/** Section label: 12sp, bold, ALL CAPS, letter-spacing 0.08, TEXT_MUTED. */
fun Context.label(t: String) = tv(t.uppercase(), T.LABEL_SP, C.TEXT_MUTED, bold = true).apply {
    letterSpacing = 0.08f
}

/** Screen title: 28sp bold, letter-spacing -0.01. */
fun Context.screenTitle(t: String) =tv(t, T.TITLE_SP, C.TEXT, bold = true).apply { letterSpacing = -0.01f }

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
    r.addView(tv(t, 12f, color, medium = true))
    return r
}

/** Filter/link chip: fully round, 48dp touch height around a ~32dp visual. */
fun Context.chip(t: String, selected: Boolean = false, onClick: () -> Unit) = TextView(this).apply {
    text = t
    textSize = 13f
    typeface = MEDIUM
    setTextColor(if (selected) C.CRUST else C.GEM)
    gravity = Gravity.CENTER
    minHeight = dp(T.TOUCH)
    setPadding(dp(14), 0, dp(14), 0)
    val v = dp(8)
    background = InsetDrawable(ripple(shape(if (selected) C.GEM else C.SURFACE2, T.R_PILL), T.R_PILL), 0, v, 0, v)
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
        text = ctx.tv(label, T.BODY_SP, fg, bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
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
        addView(ctx.tv(label, T.BODY_SP, C.TEXT, bold = true).apply { gravity = Gravity.CENTER },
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
            setOnFocusChangeListener { _, _ -> paintBorder() }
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
        if (secret) edit.typeface = Typeface.MONOSPACE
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
            w.attributes = w.attributes.apply { fitInsetsTypes = 0 }
            w.navigationBarColor = Color.TRANSPARENT
            w.setSoftInputMode(ADJUST_RESIZE)
            if (secure) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val base = panel.paddingBottom
        panel.setOnApplyWindowInsetsListener { v, ins ->
            val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()).bottom
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, base + b)
            ins
        }
        setOnDismissListener { closers.toList().forEach { it() } }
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
            panel.translationY = panel.height.toFloat()
            panel.alpha = 1f
            panel.animate().translationY(0f).setDuration(T.SHEET_MS).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    override fun dismiss() {
        if (closing) return
        closing = true
        if (!isShowing || act.isFinishing || act.isDestroyed || panel.height == 0) {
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
        r.background = ctx.shape(C.SURFACE2, 24)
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
                background = ctx.ripple(null, 24)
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

/** The cat logo (or any icon) with three expanding, fading AMBER rings. 1.6 s loop. */
class Rings(ctx: Context, private var center: Drawable?, private val centerDp: Int) : View(ctx) {
    var speed = 1f
    var paused = false
    var color = C.AMBER
    private var phase = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dpf(2f) }
    private var anim: TimeAnimator? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun setCenter(d: Drawable?) { center = d; invalidate() }

    /** Animate only while attached and actually shown, so hidden rings cost nothing. */
    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = TimeAnimator().apply {
                setTimeListener { _, _, dt ->
                    if (!paused) phase = (phase + dt * speed / 1600f) % 1f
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
        val cx = width / 2f
        val cy = height / 2f
        val maxR = minOf(width, height) / 2f - p.strokeWidth
        val r0 = context.dpf(centerDp / 2f) * 1.05f
        for (i in 0 until 3) {
            val t = (phase + i / 3f) % 1f
            p.color = color
            p.alpha = ((1f - t) * (if (paused) 90 else 170)).toInt()
            canvas.drawCircle(cx, cy, r0 + (maxR - r0) * t, p)
        }
        center?.let { d ->
            val h = context.dp(centerDp) / 2
            d.setBounds((cx - h).toInt(), (cy - h).toInt(), (cx + h).toInt(), (cy + h).toInt())
            d.draw(canvas)
        }
    }
}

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

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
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

/** An AMBER dot that pulses (alpha 0.4 <-> 1, 1.2 s). */
class PulseDot(ctx: Context, color: Int) : View(ctx) {
    private var anim: ObjectAnimator? = null

    init {
        background = ctx.oval(color)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Pulse only while shown: the unsaved bar keeps this dot attached while it's hidden. */
    private fun sync() {
        if (isAttachedToWindow && isShown && windowVisibility == View.VISIBLE) {
            if (anim == null) anim = ObjectAnimator.ofFloat(this, View.ALPHA, 1f, 0.4f).apply {
                duration = 600
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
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
