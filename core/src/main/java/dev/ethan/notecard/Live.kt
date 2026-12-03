package dev.ethan.notecard

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Editable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.CharacterStyle
import android.text.style.ForegroundColorSpan
import android.text.style.QuoteSpan
import android.text.style.RelativeSizeSpan
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan

// Span types that only NoteCard creates. Live.paint strips exactly these, so the keyboard's own
// composing underline and suggestion spans survive a repaint.
class NcFg(c: Int) : ForegroundColorSpan(c)
class NcBg(c: Int) : BackgroundColorSpan(c)
class NcStyle(s: Int) : StyleSpan(s)
class NcSize(f: Float) : RelativeSizeSpan(f)
class NcStrike : StrikethroughSpan()
class NcUnder : UnderlineSpan()
class NcQuote(c: Int, stripe: Int, gap: Int) : QuoteSpan(c, stripe, gap)

/** Hides markup characters (zero width). */
class HideSpan : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int = 0
    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {}
}

/** Draws a checkbox in place of "- [ ] " / "- [x] ". [scale] is animated for the tap "pop". */
class CheckSpan(val checked: Boolean) : ReplacementSpan() {
    var scale = 1f

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
        (paint.textSize * 1.5f).toInt()

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        val s = paint.textSize * 0.95f
        val cy = (top + bottom) / 2f
        val l = x + paint.textSize * 0.1f
        val cx = l + s / 2
        canvas.save()
        canvas.scale(scale, scale, cx, cy)
        val r = RectF(l, cy - s / 2, l + s, cy + s / 2)
        val p = Paint(paint)
        p.isAntiAlias = true
        p.strokeWidth = s * 0.1f
        p.color = if (checked) C.GREEN else C.AMBER
        if (checked) {
            p.style = Paint.Style.FILL
            p.alpha = 60
            canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, p)
            p.alpha = 255
        }
        p.style = Paint.Style.STROKE
        canvas.drawRoundRect(r, s * 0.22f, s * 0.22f, p)
        if (checked) {
            p.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(l + s * 0.22f, cy, l + s * 0.42f, cy + s * 0.22f, p)
            canvas.drawLine(l + s * 0.42f, cy + s * 0.22f, l + s * 0.78f, cy - s * 0.2f, p)
        }
        canvas.restore()
    }
}

/** Draws a bullet dot in place of "- ". */
class DotSpan : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int =
        (paint.textSize * 0.9f).toInt()

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        val p = Paint(paint)
        p.isAntiAlias = true
        p.style = Paint.Style.FILL
        p.color = C.GEM
        canvas.drawCircle(x + paint.textSize * 0.35f, (top + bottom) / 2f, paint.textSize * 0.12f, p)
    }
}

/** Marks tappable text: a web address (url) or a note title (note). */
class TapSpan(val url: String?, val note: String?) : CharacterStyle() {
    override fun updateDrawState(tp: TextPaint) {}
}

/** Live preview: styles markdown as you type and hides markup except where the cursor is. */
object Live {
    /** [title]: style the first line as H1. [stripe]/[gap]: callout bar width and gap in px. */
    class Opts(
        val links: Boolean, val tags: Boolean, val callouts: Boolean,
        val title: Boolean = true, val stripe: Int = 6, val gap: Int = 20
    )

    /** First line size relative to the 17sp body: 24sp. */
    private const val H1 = 24f / 17f

    private val HEAD = Regex("^(#{1,3}) ")
    private val CHECKP = Regex("^- \\[( |x|X)] ")
    private val BOLD = Regex("\\*\\*(.+?)\\*\\*")
    private val CALL = Regex("^>\\s*\\[!(\\w+)]")

    private inline fun <reified S : Any> Editable.strip() {
        for (s in getSpans(0, length, S::class.java)) removeSpan(s)
    }

    private fun put(e: Editable, what: Any, s: Int, t: Int) {
        if (t > s && s >= 0 && t <= e.length) e.setSpan(what, s, t, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    fun callColor(type: String): Int = when (type.lowercase()) {
        "tip", "success" -> C.GREEN
        "warning", "caution" -> C.AMBER
        "danger", "error", "bug" -> C.RED
        "note", "info" -> C.BLUE
        else -> C.GEM
    }

    fun paint(e: Editable, o: Opts, ss: Int, se: Int) {
        e.strip<HideSpan>(); e.strip<CheckSpan>(); e.strip<DotSpan>(); e.strip<TapSpan>()
        e.strip<NcFg>(); e.strip<NcBg>(); e.strip<NcStyle>(); e.strip<NcSize>()
        e.strip<NcStrike>(); e.strip<NcUnder>(); e.strip<NcQuote>()
        var pos = 0
        var cc = 0
        var first = true
        for (ln in e.toString().split("\n")) {
            val z = pos + ln.length
            val onLine = se >= pos && ss <= z
            if (o.callouts && ln.startsWith(">")) {
                val m = CALL.find(ln)
                if (m != null) cc = callColor(m.groupValues[1]) else if (cc == 0) cc = C.GEM
                val end = minOf(z + 1, e.length)
                put(e, NcQuote(cc, o.stripe, o.gap), pos, end)
                put(e, NcBg((cc and 0x00FFFFFF) or 0x22000000), pos, z)
                if (!onLine && ln.startsWith("> ")) put(e, HideSpan(), pos, pos + 2)
            } else cc = 0
            style(e, ln, pos, z, o, ss, se, onLine, first && o.title)
            first = false
            pos = z + 1
        }
    }

    private fun style(e: Editable, line: String, a: Int, z: Int, o: Opts, ss: Int, se: Int, onLine: Boolean, isTitle: Boolean) {
        fun near(s: Int, t: Int) = se >= s && ss <= t
        val h = HEAD.find(line)
        if (isTitle) {
            put(e, NcSize(H1), a, z)
            put(e, NcStyle(Typeface.BOLD), a, z)
        }
        if (h != null) {
            if (!isTitle) {
                val level = h.groupValues[1].length
                put(e, NcSize(when (level) { 1 -> 1.6f; 2 -> 1.35f; else -> 1.15f }), a, z)
                put(e, NcStyle(Typeface.BOLD), a, z)
            }
            if (onLine) put(e, NcFg(C.MUTED), a, a + h.value.length)
            else put(e, HideSpan(), a, a + h.value.length)
        } else {
            val c = CHECKP.find(line)
            if (c != null) {
                val done = c.groupValues[1] != " "
                val m = a + c.value.length
                put(e, CheckSpan(done), a, m)
                if (done) {
                    put(e, NcStrike(), m, z)
                    put(e, NcFg(C.MUTED), m, z)
                }
            } else if (line.startsWith("- ")) {
                if (onLine) put(e, NcFg(C.GEM), a, a + 2) else put(e, DotSpan(), a, a + 2)
            }
        }
        BOLD.findAll(line).forEach { m ->
            val s = a + m.range.first
            val t = a + m.range.last + 1
            put(e, NcStyle(Typeface.BOLD), s, t)
            if (near(s, t)) {
                put(e, NcFg(C.MUTED), s, s + 2)
                put(e, NcFg(C.MUTED), t - 2, t)
            } else {
                put(e, HideSpan(), s, s + 2)
                put(e, HideSpan(), t - 2, t)
            }
        }
        if (o.tags) tagRanges(line).forEach { r ->
            put(e, NcFg(C.GEM), a + r.first, a + r.last + 1)
        }
        if (o.links) LINK.findAll(line).forEach { m ->
            val s = a + m.range.first
            val t = a + m.range.last + 1
            put(e, NcFg(C.GEM), s + 2, t - 2)
            put(e, NcUnder(), s + 2, t - 2)
            put(e, TapSpan(null, m.groupValues[1].trim()), s + 2, t - 2)
            if (near(s, t)) {
                put(e, NcFg(C.MUTED), s, s + 2)
                put(e, NcFg(C.MUTED), t - 2, t)
            } else {
                put(e, HideSpan(), s, s + 2)
                put(e, HideSpan(), t - 2, t)
            }
        }
        val embedded = mutableListOf<IntRange>()
        EMBED.findAll(line).forEach { m ->
            val s = a + m.range.first
            val t = a + m.range.last + 1
            val ls = s + 1
            val le = ls + m.groupValues[1].length
            embedded.add(m.range)
            put(e, NcFg(C.GEM), ls, le)
            put(e, NcUnder(), ls, le)
            put(e, TapSpan(m.groupValues[2], null), ls, le)
            if (near(s, t)) {
                put(e, NcFg(C.MUTED), s, ls)
                put(e, NcFg(C.MUTED), le, t)
            } else {
                put(e, HideSpan(), s, ls)
                put(e, HideSpan(), le, t)
            }
        }
        findUrls(line).forEach { (r, v) ->
            if (embedded.none { it.first <= r.last && r.first <= it.last }) {
                val s = a + r.first
                val t = a + r.last + 1
                put(e, NcFg(C.GEM), s, t)
                put(e, NcUnder(), s, t)
                put(e, TapSpan(v, null), s, t)
            }
        }
    }
}
