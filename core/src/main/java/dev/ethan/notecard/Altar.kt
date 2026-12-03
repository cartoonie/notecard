package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.animation.TimeAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout

/**
 * Worship's altar: light the four candles, receive tonight's offering (a song to listen to), tick
 * off the albums song by song, and read a little of the lore. Only song and album titles and facts
 * are used: no lyrics, logos or artwork. Nothing here touches your notes; progress lives in the
 * app's settings.
 */
object Altar {
    class Album(val title: String, val year: Int, val songs: List<String>)

    /** The four studio albums, in order. */
    val ALBUMS = listOf(
        Album("Sundowning", 2019, listOf(
            "The Night Does Not Belong to God", "The Offering", "Levitate", "Dark Signs", "Higher", "Take Aim",
            "Give", "Gods", "Sugar", "Say That You Will", "Drag Me Under", "Blood Sport")),
        Album("This Place Will Become Your Tomb", 2021, listOf(
            "Atlantic", "Hypnosis", "Mine", "Like That", "The Love You Want", "Fall for Me",
            "Alkaline", "Distraction", "Descending", "Telomeres", "High Water", "Missing Limbs")),
        Album("Take Me Back to Eden", 2023, listOf(
            "Chokehold", "The Summoning", "Granite", "Aqua Regia", "Vore", "Ascensionism",
            "Are You Really Okay?", "The Apparition", "DYWTYLM", "Rain", "Take Me Back to Eden", "Euclid")),
        Album("Even in Arcadia", 2025, listOf(
            "Look to Windward", "Emergence", "Past Self", "Dangerous", "Caramel",
            "Even in Arcadia", "Provider", "Damocles", "Gethsemane", "Infinite Baths"))
    )

    /** A few facts, in our own words. */
    val LORE = listOf(
        "The masked singer, Vessel, says an ancient deity called Sleep came to him in a dream and promised glory in return for devotion.",
        "Every song is a token: an offering to Sleep. Hence the name.",
        "The band doesn't play concerts. It holds rituals, and when a ritual ends, it ends. No encores.",
        "The others are known only by numbers: II on drums, III on bass, IV on guitar.",
        "Before Sundowning came out, its songs arrived one every two weeks, at sundown.",
        "The first three albums tell one story, ending with Take Me Back to Eden. Even in Arcadia opened a new chapter.",
        "Who they are is beside the point, the band says. Most of the congregation is happy to keep it that way."
    )

    /** The four candles, one for each member. */
    val CANDLES = listOf("Vessel", "II", "III", "IV")

    val total: Int get() = ALBUMS.sumOf { it.songs.size }

    private fun id(a: Int, s: Int) = "$a:$s"
    private fun prefs(c: Context) = c.getSharedPreferences("altar", Context.MODE_PRIVATE)
    private fun today() = java.time.LocalDate.now().toEpochDay()

    fun heard(c: Context): Set<String> = prefs(c).getStringSet("heard", emptySet()) ?: emptySet()
    fun isHeard(c: Context, a: Int, s: Int) = id(a, s) in heard(c)
    fun setHeard(c: Context, a: Int, s: Int, on: Boolean) {
        val h = heard(c).toMutableSet()
        if (on) h.add(id(a, s)) else h.remove(id(a, s))
        prefs(c).edit().putStringSet("heard", h).apply()
    }
    fun heardIn(c: Context, a: Int): Int { val h = heard(c); return ALBUMS[a].songs.indices.count { id(a, it) in h } }

    /** Which candles are lit tonight (a bit each). They burn down overnight. */
    fun lit(c: Context): Int {
        val p = prefs(c)
        return if (p.getLong("lit_day", -1) == today()) p.getInt("lit", 0) else 0
    }
    fun light(c: Context, i: Int) {
        prefs(c).edit().putLong("lit_day", today()).putInt("lit", lit(c) or (1 shl i)).apply()
    }
    fun allLit(c: Context) = lit(c) == (1 shl CANDLES.size) - 1

    /** Tonight's offering: a song you haven't heard yet if there are any, the same all evening. */
    fun offering(c: Context): Pair<Int, Int> {
        val p = prefs(c)
        val draws = if (p.getLong("draw_day", -1) == today()) p.getInt("draws", 0) else 0
        val all = ALBUMS.indices.flatMap { a -> ALBUMS[a].songs.indices.map { a to it } }
        val h = heard(c)
        val pool = all.filter { id(it.first, it.second) !in h }.ifEmpty { all }
        val r = java.util.Random(today() * 31 + draws)
        return pool[r.nextInt(pool.size)]
    }
    fun drawAgain(c: Context) {
        val p = prefs(c)
        val draws = if (p.getLong("draw_day", -1) == today()) p.getInt("draws", 0) else 0
        p.edit().putLong("draw_day", today()).putInt("draws", draws + 1).apply()
    }
}

/** Which album is unfolded on the altar screen (-1 = none). */
private var openAlbum = -1

internal fun MainActivity.openAltar() {
    screen = MainActivity.Screen.ALTAR
    render()
}

internal fun MainActivity.leaveAltar() {
    if (Altar.allLit(this)) achieve("no_encore")
    screen = MainActivity.Screen.TAB
    render()
}

internal fun MainActivity.altarScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveAltar() })
    head.addView(screenTitle(Personality.Say.ALTAR.lowercase()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    val lit = Altar.allLit(this)
    content.addView(tv(if (lit) Personality.Say.ALTAR_LIT else Personality.Say.ALTAR_SUB, 15f, C.SUBTEXT), lpm(0, 16))

    // The candles
    val candles = row().apply { gravity = Gravity.CENTER }
    Altar.CANDLES.forEachIndexed { i, name ->
        val c = col().apply { gravity = Gravity.CENTER_HORIZONTAL }
        val cv = Candle(this, (Altar.lit(this) shr i) and 1 == 1)
        cv.contentDescription = "$name's candle. " + (if (cv.lit) "Lit." else Personality.Say.ALTAR_HOLD)
        cv.onLit = {
            Altar.light(this, i)
            if (Altar.allLit(this)) {
                achieve("ritual")
                render()
            }
        }
        c.addView(cv, lin(dp(56), dp(110)))
        c.addView(tv(name, 13f, C.TEXT_MUTED).apply { typeface = TAG_FONT; gravity = Gravity.CENTER }, lin(-2, -2).apply { setMargins(0, dp(6), 0, 0) })
        candles.addView(c, lin(0, -2, 1f))
    }
    content.addView(candles, lpm(0, 20))

    // Tonight's offering
    if (lit) {
        val (a, s) = Altar.offering(this)
        val album = Altar.ALBUMS[a]
        val b = card()
        b.addView(label("Tonight's offering"), lpm(0, 8))
        b.addView(tv(album.songs[s], 24f, C.TEXT, bold = true).apply { typeface = HEAD }, lpm(0, 4))
        b.addView(caption("${album.title} · ${album.year} · track ${s + 1}"), lpm(0, 14))
        val heard = Altar.isHeard(this, a, s)
        b.addView(Btn(this, if (heard) Personality.Say.ALTAR_UNHEARD else Personality.Say.ALTAR_HEARD,
            if (heard) Btn.QUIET else Btn.PRIMARY, R.drawable.ic_check).tap {
            Altar.setHeard(this, a, s, !heard)
            checkAlbums()
            render()
        }, lpm(0, 8))
        b.addView(Btn(this, Personality.Say.ALTAR_DRAW, Btn.QUIET).tap { Altar.drawAgain(this); render() }, lpm())
        content.addView(b, lpm(0, 20))
    }

    // The albums, song by song
    val got = Altar.heard(this).size
    content.addView(label(Personality.Say.ALTAR_ALBUMS), lpm(4, 4))
    content.addView(caption(Personality.Say.ALTAR_PROGRESS.format(got, Altar.total)), lpm(0, 10))
    Altar.ALBUMS.forEachIndexed { ai, album ->
        val b = card()
        val top = row()
        val t = col()
        t.addView(tv(album.title, T.CARD_TITLE_SP, C.TEXT, medium = true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        val n = Altar.heardIn(this, ai)
        t.addView(caption("${album.year} · $n / ${album.songs.size} heard"), lpm(2, 0))
        top.addView(t, lin(0, -2, 1f))
        top.addView(icon(R.drawable.ic_chevron, 20, C.TEXT_MUTED).apply { rotation = if (openAlbum == ai) -90f else 90f }, lin(dp(20), dp(20)))
        b.addView(top)
        val f = n.toFloat() / album.songs.size
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = shape(C.SURFACE2, 2) }
        line.addView(View(this).apply { background = shape(C.GEM, 2) }, lin(0, dp(4), f))
        line.addView(View(this), lin(0, dp(4), 1f - f))
        b.addView(line, lpm(10, 0))
        if (openAlbum == ai) {
            album.songs.forEachIndexed { si, song ->
                val on = Altar.isHeard(this, ai, si)
                val r = row()
                r.setPadding(0, dp(10), 0, dp(10))
                r.addView(tv("${si + 1}".padStart(2, ' '), 13f, C.TEXT_MUTED).apply { typeface = android.graphics.Typeface.MONOSPACE }, lin(dp(28), -2))
                r.addView(tv(song, 15f, if (on) C.TEXT else C.SUBTEXT), lin(0, -2, 1f))
                r.addView(if (on) icon(R.drawable.ic_check, 18, C.GEM)
                    else View(this).apply { background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL; setStroke(dp(2), C.TEXT_MUTED) } },
                    lin(dp(18), dp(18)))
                r.asButton("$song. ${if (on) "Heard" else "Not heard yet"}")
                r.background = ripple(null, 8)
                r.onTap { Altar.setHeard(this, ai, si, !on); checkAlbums(); render() }
                b.addView(r, lpm(if (si == 0) 8 else 0, 0))
            }
        }
        b.asButton(if (openAlbum == ai) "Fold ${album.title}" else "Show the songs on ${album.title}")
        b.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
        b.onTap { openAlbum = if (openAlbum == ai) -1 else ai; render() }
        content.addView(b, lpm(0, 10))
    }

    // The lore
    content.addView(label(Personality.Say.ALTAR_LORE), lpm(14, 8))
    val lore = card()
    Altar.LORE.forEachIndexed { i, line ->
        val r = row(center = false)
        r.addView(View(this).apply { background = oval(C.GEM) }, lin(dp(6), dp(6)).apply { setMargins(0, dp(8), dp(10), 0) })
        r.addView(tv(line, 15f, C.SUBTEXT), lin(0, -2, 1f))
        lore.addView(r, lpm(if (i == 0) 0 else 10, 0))
    }
    content.addView(lore, lpm(0, 12))
}

private fun MainActivity.checkAlbums() {
    val full = Altar.ALBUMS.indices.count { Altar.heardIn(this, it) == Altar.ALBUMS[it].songs.size }
    if (full >= 1) achieve("sundowning")
    if (full == Altar.ALBUMS.size) achieve("congregation")
}

/** A tall candle. Touch and hold to light it; once lit, its flame flickers. */
class Candle(ctx: Context, var lit: Boolean) : View(ctx) {
    var onLit: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flame = Path()
    private var anim: TimeAnimator? = null
    private var t = 0f
    private var hold = -1f
    private val rnd = java.util.Random()
    private var flick = 1f

    init {
        isClickable = true
        accessibilityDelegate = ButtonRole
    }

    override fun performClick(): Boolean {
        super.performClick()
        // Touch lights it by holding (see onTouchEvent). A click only arrives from TalkBack's
        // double-tap, since holding is hard there, so a click lights it straight away.
        if (!lit) light()
        return true
    }

    private fun light() {
        if (lit) return
        lit = true
        hold = -1f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        contentDescription = (contentDescription?.toString()?.substringBefore(".") ?: "") + ". Lit."
        onLit?.invoke()
        sync()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (!lit) { hold = 0f; parent?.requestDisallowInterceptTouchEvent(true); sync() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (e.actionMasked == MotionEvent.ACTION_UP && hold < 0f && lit) performClick()
                hold = -1f
                parent?.requestDisallowInterceptTouchEvent(false)
                sync()
                invalidate()
            }
        }
        return true
    }

    private fun sync() {
        val want = isAttachedToWindow && isShown && windowVisibility == View.VISIBLE && (lit || hold >= 0f)
        if (want) {
            if (anim == null) anim = TimeAnimator().apply {
                setTimeListener { _, _, dt ->
                    t += dt / 1000f
                    if (hold >= 0f) {
                        val before = (hold * 4).toInt()
                        hold += dt / 700f
                        if ((hold * 4).toInt() != before) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        if (hold >= 1f) light()
                    }
                    if (rnd.nextFloat() < 0.15f) flick = 0.85f + rnd.nextFloat() * 0.3f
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
        val cx = w / 2f
        val bw = w * 0.36f
        val bodyTop = h * 0.42f
        // glow
        val glow = when { lit -> 1f; hold >= 0f -> hold * 0.6f; else -> 0f }
        if (glow > 0f) {
            p.shader = RadialGradient(cx, bodyTop - h * 0.12f, w * 0.75f,
                C.alpha(C.AMBER, 0.35f * glow * flick), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, bodyTop - h * 0.12f, w * 0.75f, p)
            p.shader = null
        }
        // body: bone wax with a drip
        p.shader = LinearGradient(cx - bw / 2, 0f, cx + bw / 2, 0f,
            C.alpha(C.TEXT, 0.95f), C.alpha(C.SUBTEXT, 0.9f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(cx - bw / 2, bodyTop, cx + bw / 2, h - 2 * d, 3 * d, 3 * d, p)
        p.shader = null
        p.color = C.alpha(C.TEXT, 0.95f)
        canvas.drawRoundRect(cx - bw / 2 + 2 * d, bodyTop, cx - bw / 2 + 5 * d, bodyTop + h * 0.16f, 2 * d, 2 * d, p)
        // wick
        p.color = C.alpha(C.BG, 0.9f)
        canvas.drawRect(cx - 0.8f * d, bodyTop - 5 * d, cx + 0.8f * d, bodyTop, p)
        // gold stand
        p.color = C.GEM
        canvas.drawRoundRect(cx - bw * 0.85f, h - 4 * d, cx + bw * 0.85f, h, 2 * d, 2 * d, p)
        // flame
        val size = if (lit) 1f else if (hold >= 0f) hold * 0.7f else 0f
        if (size > 0f) {
            val fh = h * 0.22f * size * flick
            val fw = bw * 0.55f * size
            val sway = (Math.sin(t * 7.0) * fw * 0.12).toFloat()
            val base = bodyTop - 4 * d
            flame.reset()
            flame.moveTo(cx, base)
            flame.cubicTo(cx - fw, base - fh * 0.2f, cx - fw * 0.5f + sway, base - fh * 0.7f, cx + sway * 2, base - fh)
            flame.cubicTo(cx + fw * 0.5f + sway, base - fh * 0.7f, cx + fw, base - fh * 0.2f, cx, base)
            flame.close()
            p.shader = LinearGradient(cx, base, cx, base - fh, Color.parseColor("#fff2c4"), C.AMBER, Shader.TileMode.CLAMP)
            canvas.drawPath(flame, p)
            p.shader = null
        }
    }
}
