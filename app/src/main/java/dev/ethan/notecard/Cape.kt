package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * Issue One: a bold superhero comic. Halftone skies, thick panel borders, action bursts, and a
 * caped cat on patrol over the city. All original: no named hero, no logo, no likeness, and
 * kept wholesome (rescues, not fights).
 */

private fun col(hex: String) = Color.parseColor(hex)

private val BURSTS = arrayOf("POW!", "WHAM!", "ZOK!", "BAM!", "KA-POW!", "ZING!", "WHOOSH!", "TA-DA!")

/** Draws a jagged comic action burst centred at (cx, cy). */
private fun burst(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, fill: Int, edge: Int) {
    path.reset()
    val pts = 12
    for (k in 0..pts) {
        val a = k * 2 * PI.toFloat() / pts
        val rr = if (k % 2 == 0) rad else rad * 0.6f
        val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.06f; p.color = edge; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

/** Draws the caped cat flying, cape streaming behind, facing [dir] (1 right, -1 left). */
private fun capedCat(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, d: Float, dir: Float, t: Float, scale: Float = 1f) {
    canvas.save(); canvas.translate(x, y); canvas.scale(dir * scale, scale)
    p.style = Paint.Style.FILL
    val flap = sin(t * 6f)
    // cape
    p.color = col("#c0102c")
    path.reset(); path.moveTo(-6 * d, -10 * d)
    path.cubicTo(-26 * d, -14 * d + flap * 5 * d, -34 * d, 6 * d, -30 * d, 16 * d + flap * 4 * d)
    path.cubicTo(-22 * d, 10 * d, -16 * d, 10 * d, -4 * d, 6 * d)
    canvas.drawPath(path, p)
    p.color = col("#8e0b20"); canvas.drawPath(path, p)
    // body
    p.color = col("#17202e")
    canvas.drawOval(-10 * d, -12 * d, 12 * d, 12 * d, p)
    // head
    canvas.drawCircle(13 * d, -6 * d, 9 * d, p)
    path.reset(); path.moveTo(7 * d, -12 * d); path.lineTo(6 * d, -22 * d); path.lineTo(13 * d, -14 * d); path.close(); canvas.drawPath(path, p)
    path.reset(); path.moveTo(19 * d, -12 * d); path.lineTo(20 * d, -22 * d); path.lineTo(13 * d, -14 * d); path.close(); canvas.drawPath(path, p)
    // outstretched paw (flying pose)
    p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE
    canvas.drawLine(16 * d, -2 * d, 30 * d, -8 * d, p)
    p.style = Paint.Style.FILL
    // eye (determined)
    p.color = col("#ffd23f"); canvas.drawOval(11 * d, -8 * d, 17 * d, -4 * d, p)
    p.color = col("#17202e"); canvas.drawCircle(15 * d, -6 * d, 1.4f * d, p)
    canvas.restore()
}

/** Halftone sky, a skyline, and the caped cat flying past. Tap for an action burst. */
class CapeHero(ctx: Context) : TapHero(ctx, Personality.Say.CAPE_DESC) {
    var onBurst: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var pow = -1f
    private var word = BURSTS[0]
    private var powX = 0f; private var powY = 0f

    override fun tap() {
        pow = 0f; word = BURSTS.random()
        powX = 0.25f + Math.random().toFloat() * 0.5f; powY = 0.2f + Math.random().toFloat() * 0.3f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM); onBurst?.invoke()
    }
    override fun tick(s: Float) { if (pow >= 0f) { pow += s * 1.4f; if (pow > 1f) pow = -1f }; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // sky
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#9ec6ff"), col("#f4efe2"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        // halftone dots, denser at the top
        for (row in 0 until 10) {
            val yy = row * h / 12f + 6 * d
            val rad = (3.2f - row * 0.26f).coerceAtLeast(0.6f) * d
            var xx = (row % 2) * 10 * d + 6 * d
            while (xx < w) { p.color = C.alpha(col("#4a74c0"), 0.22f - row * 0.018f); canvas.drawCircle(xx, yy, rad, p); xx += 20 * d }
        }
        // speed lines sweeping toward the hero
        p.color = C.alpha(col("#17202e"), 0.12f); p.strokeWidth = 1.5f * d; p.style = Paint.Style.STROKE
        for (k in 0 until 7) { val yy = h * (0.1f + k * 0.08f); val off = (t * 120 * d + k * 40 * d) % (w + 120 * d)
            canvas.drawLine(w - off, yy, w - off + 50 * d, yy, p) }
        p.style = Paint.Style.FILL
        // skyline
        val base = h * 0.9f
        val r = java.util.Random(7)
        var bx = 0f
        while (bx < w) {
            val bw = (26 + r.nextFloat() * 34) * d; val bh = (40 + r.nextFloat() * 90) * d
            p.color = col("#2e3b52"); canvas.drawRect(bx, base - bh, bx + bw, h, p)
            p.color = C.alpha(col("#ffd23f"), 0.5f)
            var wy = base - bh + 8 * d
            while (wy < base - 6 * d) { var wx = bx + 5 * d; while (wx < bx + bw - 6 * d) { if (r.nextFloat() < 0.4f) canvas.drawRect(wx, wy, wx + 4 * d, wy + 5 * d, p); wx += 9 * d }; wy += 12 * d }
            bx += bw + 3 * d
        }
        // the caped cat, swooping on a sine path
        val cx = w * ((t * 0.08f) % 1.2f - 0.1f)
        val cy = h * 0.4f + sin(t * 1.2f) * h * 0.14f
        capedCat(canvas, p, path, cx, cy, d, 1f, t, 1.3f)
        // burst
        if (pow >= 0f) {
            val bx2 = powX * w; val by2 = powY * h
            val sc = (sin(pow * PI.toFloat()) ).coerceAtLeast(0f)
            burst(canvas, p, path, bx2, by2, (20 + sc * 26) * d, col("#ffd23f"), col("#17202e"))
            p.color = col("#17202e"); p.textAlign = Paint.Align.CENTER; p.typeface = HEAD
            p.textSize = (10 + sc * 12) * d
            canvas.drawText(word, bx2, by2 + p.textSize * 0.35f, p); p.textAlign = Paint.Align.LEFT
        }
        canvas.restore()
    }
}

/** Ben-Day halftone dots drifting behind the app. */
class Halftone(ctx: Context) : Ticking(ctx, 66L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val g = 22 * d
        val off = if (calm) 0f else (t * 6 * d) % g
        var y = -g + off; var row = 0
        while (y < h + g) {
            var x = -g + (row % 2) * g / 2 + off
            while (x < w + g) { p.color = C.alpha(if (row % 3 == 0) col("#c0102c") else col("#4a74c0"), 0.10f); canvas.drawCircle(x, y, 3f * d, p); x += g }
            y += g; row++
        }
    }
}

/** A comet-trailed caped cat zooms across. Tap and it loops the loop. */
class CometCat(ctx: Context) : Cruiser(ctx, "The caped cat on patrol. Tap it to loop the loop.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cy = y + sin(t * 2f) * 4 * d
        // trail
        p.color = C.alpha(col("#ffd23f"), 0.5f)
        for (k in 1..6) canvas.drawCircle(x - k * 7 * d * dir(), cy + k * 1.2f * d, (5f - k * 0.6f) * d, p)
        var ang = 0f
        if (r >= 0f) ang = r * 2 * PI.toFloat()
        canvas.save(); canvas.translate(x, cy); canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
        capedCat(canvas, p, path, 0f, 0f, d, dir(), t, 0.7f)
        canvas.restore()
    }
}

// =================================================================== the screen: on patrol

/** Catch the falling kittens. Drag the caped cat along the bottom; miss one and the net saves it. */
class Patrol(ctx: Context) : SoundView(ctx) {
    class Faller(var x: Float, var y: Float, val vy: Float, val kind: Int) { var caught = false; var bounce = -1f }
    var onCatch: ((Int) -> Unit)? = null
    var onStreak: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = HEAD }
    private val path = Path()
    private val fallers = ArrayList<Faller>()
    private val rnd = java.util.Random()
    private var heroX = 0.5f
    private var spawn = 0f
    var score = 0
        private set
    var best = 0
        private set
    private var streak = 0
    private var running = false
    private val pop by lazy { Sounds.bell(Sounds.midi(84), 0.5f) }

    init { contentDescription = "Catch the falling kittens: drag the caped cat along the bottom." }

    fun start() { fallers.clear(); score = 0; streak = 0; running = true; spawn = 0f }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { parent?.requestDisallowInterceptTouchEvent(true); heroX = (e.x / width).coerceIn(0.08f, 0.92f); if (!running) start() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun tick(s: Float) {
        val d = resources.displayMetrics.density
        if (running) {
            spawn -= s
            if (spawn <= 0f) { fallers.add(Faller(0.1f + rnd.nextFloat() * 0.8f, -0.05f, 0.25f + rnd.nextFloat() * 0.25f, rnd.nextInt(4))); spawn = (0.9f - score * 0.01f).coerceAtLeast(0.4f) }
            val catchY = 0.84f
            val it = fallers.iterator()
            while (it.hasNext()) {
                val f = it.next()
                if (f.bounce >= 0f) { f.bounce += s * 1.5f; if (f.bounce > 1f) it.remove(); continue }
                f.y += f.vy * s
                if (!f.caught && f.y >= catchY && abs(f.x - heroX) < 0.12f) { f.caught = true; score++; streak++; onCatch?.invoke(score); if (streak == 10) onStreak?.invoke(streak); synth.play(pop, 0.6f); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); it.remove(); continue }
                if (f.y > 0.95f) { f.bounce = 0f; if (!f.caught) streak = 0 }
            }
            if (score > best) best = score
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#bfe0ff"); canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p)
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        // dots
        var yy = 6 * d; var row = 0
        while (yy < h) { var xx = 6 * d + (row % 2) * 10 * d; while (xx < w) { p.color = C.alpha(col("#4a74c0"), 0.12f); canvas.drawCircle(xx, yy, 2.4f * d, p); xx += 20 * d }; yy += 20 * d; row++ }
        // ground + net
        p.color = col("#2e3b52"); canvas.drawRect(0f, h * 0.92f, w, h, p)
        // fallers (kittens / stars)
        for (f in fallers) {
            val fx = f.x * w; val fy = (if (f.bounce >= 0f) 0.9f - sin(f.bounce * PI.toFloat()) * 0.12f else f.y) * h
            when (f.kind) {
                3 -> { p.color = col("#ffd23f"); burst(canvas, p, path, fx, fy, 7 * d, col("#ffd23f"), col("#c88a00")) }
                else -> {
                    p.color = intArrayOf(col("#e8a05a"), col("#8a6a4a"), col("#d0d0d0"))[f.kind]
                    canvas.drawCircle(fx, fy, 7 * d, p)
                    path.reset(); path.moveTo(fx - 6 * d, fy - 5 * d); path.lineTo(fx - 7 * d, fy - 11 * d); path.lineTo(fx - 2 * d, fy - 6 * d); path.close(); canvas.drawPath(path, p)
                    path.reset(); path.moveTo(fx + 6 * d, fy - 5 * d); path.lineTo(fx + 7 * d, fy - 11 * d); path.lineTo(fx + 2 * d, fy - 6 * d); path.close(); canvas.drawPath(path, p)
                    p.color = col("#17202e"); canvas.drawCircle(fx - 2.5f * d, fy - 1 * d, 1.1f * d, p); canvas.drawCircle(fx + 2.5f * d, fy - 1 * d, 1.1f * d, p)
                }
            }
        }
        // hero at the bottom
        capedCat(canvas, p, path, heroX * w, h * 0.86f, d, 1f, t, 1.1f)
        // score
        txt.color = col("#17202e"); txt.textSize = 15 * d
        canvas.drawText("Rescued: $score", 12 * d, 24 * d, txt)
        txt.textSize = 11 * d; txt.color = C.alpha(col("#17202e"), 0.7f)
        canvas.drawText("Best $best", 12 * d, 40 * d, txt)
        if (!running) { txt.textAlign = Paint.Align.CENTER; txt.textSize = 14 * d; txt.color = col("#17202e")
            canvas.drawText("Drag to catch the falling kittens", w / 2, h * 0.5f, txt); txt.textAlign = Paint.Align.LEFT }
        canvas.restore()
    }
}

internal fun MainActivity.patrol() {
    val game = Patrol(this)
    val info = caption("Drag the caped cat along the bottom to catch the kittens before they land. (They bounce safely if you miss.)")
    game.onCatch = { n -> achieve("rescued"); if (n >= 25) achieve("city_saved") }
    game.onStreak = { achieve("hot_streak") }
    content.addView(game, lin(-1, dp(420)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 8))
    content.addView(Btn(this, "Start patrol", Btn.PRIMARY).tap { game.start() }, lpm(0, 8))
    content.addView(caption("A rescue, not a fight. Nobody gets hurt on this patrol."), lpm(0, 24))
}

internal fun capeLook() = Look(
    logo = R.drawable.ic_capecat, pin = R.drawable.ic_star_badge, saveAch = "cape_save",
    heroDp = 250, hero = { a -> CapeHero(a).apply { onBurst = { a.achieve("kapow") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#0d5aa7"), col("#4a74c0"), col("#c0102c"), col("#ffd23f")), col("#e6ddc7"), 14, "ISSUE") },
    backdrop = { Halftone(it) },
    head = Typeface.create("sans-serif-black", Typeface.NORMAL),
    strip = { a -> CometCat(a).apply { onTap = { a.achieve("cape_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#17202e")), 2.5f, 8f, false, false, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#17202e")), 1.5f, 8f, false, false, false)
            else -> null
        }
    },
    pill = Pill("On patrol", R.drawable.ic_star_badge) { it.openLookPage() },
    page = Page("On patrol", "Catch the falling kittens before they land. A rescue, not a fight.") { it.patrol() },
    hello = listOf("Morning, hero. The city's quiet… for now.", "Afternoon patrol. Cape on.", "Dusk over the rooftops. Hold up a card.", "Night watch. The city's in good paws."),
    say = mapOf("HOME_TITLE" to "Up, up, and tap a card", "SAVED" to "Saved. The day is won.", "SAVED_SUB" to "Your notes are safe. Nice work, hero.",
        "WRONG_PASSWORD" to "Foiled! That's not this card's password.", "WIPED" to "Card wiped. Secret identity restored.", "PINNED" to "Top of the pile",
        "EMPTY_TITLE" to "Issue one: blank page", "EMPTY_SUB" to "Tap + to start the story.", "SEARCH_NONE" to "No “%s” in this issue.",
        "SEARCH_HINT" to "Search the archives", "ACHIEVEMENT" to "KA-POW! %s", "SETUP_TITLE" to "Origin story: set up this card",
        "LOCKED_TITLE" to "Behind the mask", "SAVE_PREPARING" to "Suiting up…", "SAVE_WRITING" to "To the rescue… keep it still",
        "BACKED_UP" to "Backed up. A sidekick keeps a copy.", "BURNED" to "Vanished. Save to clear it from the card.",
        "ROOM_TIGHT" to "The page is nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Read issue one again (the tutorial)",
        "WIDGET_AWAKE" to "On patrol", "WIDGET_SLEEPY" to "Off duty", "WIDGET_HAPPY" to "Day saved", "WIDGET_BORED" to "The city misses its hero"),
    titles = mapOf("hello" to "Issue One", "first_save" to "Origin Story", "saves_10" to "Ongoing Series", "saves_100" to "Legendary Run",
        "night_owl" to "Night Watch", "early_bird" to "Dawn Patrol", "streak_7" to "Weekly Issue", "pet_1" to "Sidekick", "pet_25" to "Dynamic Duo",
        "named" to "Secret Identity", "backup" to "Variant Cover", "wiped" to "Reboot", "full" to "Double Issue", "burned" to "Cliffhanger",
        "perfect" to "No. 1 with a Bullet", "themes" to "The Whole Box Set", "who" to "Mistaken Identity", "adopt" to "Caped Companion", "well_fed" to "Power Snack")
)
