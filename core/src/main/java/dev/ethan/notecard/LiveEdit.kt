package dev.ethan.notecard

import android.animation.ValueAnimator
import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.EditText
import kotlin.math.abs

/** EditText that repaints on cursor moves and handles taps on checkboxes and links. */
class LiveEdit(ctx: Context) : EditText(ctx) {
    var onSel: (() -> Unit)? = null
    var onTap: ((TapSpan) -> Unit)? = null
    var painting = false
    private var dx = 0f
    private var dy = 0f
    private var dt = 0L

    init {
        privateInput()
        if (C.paper) typeface = android.graphics.Typeface.SERIF
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (!painting) onSel?.invoke()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dx = e.x; dy = e.y; dt = e.eventTime }
            MotionEvent.ACTION_UP -> {
                val slop = ViewConfiguration.get(context).scaledTouchSlop
                val quick = e.eventTime - dt < ViewConfiguration.getLongPressTimeout()
                if (quick && abs(e.x - dx) < slop && abs(e.y - dy) < slop && handleTap(e)) {
                    val c = MotionEvent.obtain(e)
                    c.action = MotionEvent.ACTION_CANCEL
                    super.onTouchEvent(c)
                    c.recycle()
                    return true
                }
            }
        }
        return super.onTouchEvent(e)
    }

    private fun handleTap(e: MotionEvent): Boolean {
        val lay = layout ?: return false
        val sp = text ?: return false
        val x = e.x - totalPaddingLeft + scrollX
        val y = e.y - totalPaddingTop + scrollY
        val line = lay.getLineForVertical(y.toInt())
        val slop = resources.displayMetrics.density * 10f
        for (c in sp.getSpans(0, sp.length, CheckSpan::class.java)) {
            val s = sp.getSpanStart(c)
            val z = sp.getSpanEnd(c)
            if (lay.getLineForOffset(s) == line) {
                val left = lay.getPrimaryHorizontal(s)
                val right = lay.getPrimaryHorizontal(z)
                if (x >= left - slop && x <= right + slop) {
                    val i = s + 3
                    if (i < sp.length) {
                        val nowChecked = !c.checked
                        sp.replace(i, i + 1, if (nowChecked) "x" else " ")
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        announceForAccessibility(if (nowChecked) "checked" else "not checked")
                        post { pop(s) }
                    }
                    return true
                }
            }
        }
        val off = getOffsetForPosition(e.x, e.y)
        for (t in sp.getSpans(0, sp.length, TapSpan::class.java)) {
            val s = sp.getSpanStart(t)
            val z = sp.getSpanEnd(t)
            if (off in s..z) {
                val editing = hasFocus() && (selectionStart in s..z || selectionEnd in s..z)
                if (!editing) {
                    onTap?.invoke(t)
                    return true
                }
            }
        }
        return false
    }

    /** 120 ms scale "pop" on the checkbox that starts at [at] (the span is re-created by the repaint). */
    private fun pop(at: Int) {
        val sp = text ?: return
        val box = sp.getSpans(at, minOf(at + 1, sp.length), CheckSpan::class.java).firstOrNull { sp.getSpanStart(it) == at } ?: return
        ValueAnimator.ofFloat(1f, 1.25f, 1f).apply {
            duration = 120
            addUpdateListener { box.scale = it.animatedValue as Float; invalidate() }
            start()
        }
    }
}
