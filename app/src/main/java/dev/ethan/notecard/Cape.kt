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
 * Issue One: a superhero comic in the mould of the big deconstructed ones — a bright, blue-and-gold
 * hero book whose captions carry a weight the bright colours don't let on. The city looks safe. It
 * mostly is. All original: no named hero, no logo, no likeness, and none of that show's violence —
 * this hero only ever catches people before they land.
 */

private fun col(hex: String) = Color.parseColor(hex)

private val BURSTS = arrayOf("POW!", "WHAM!", "KA-BOOM!", "THWIP!", "KRAKK!", "ZOOM!", "WHUMP!", "SHA-ZAM!")

/** Dramatic narration box lines, rotated on the hero — the bright-book-with-a-shadow tone. */
private val NARRATION = arrayOf(
    "It started like any other Tuesday.",
    "Nobody looks up anymore. That's the job.",
    "\"You'll understand when you're older,\" he'd said.",
    "The city slept. Someone had to stay awake.",
    "They said the hard part was the flying. They lied.",
    "Everyone's fine. Everyone's always fine. Mostly.",
    "One day you'll have to make a choice, kid.",
    "Powers are easy. The rest of it isn't.")

/** A jagged comic action burst centred at (cx, cy). */
private fun burst(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, fill: Int, edge: Int) {
    path.reset()
    val pts = 14
    for (k in 0..pts) {
        val a = k * 2 * PI.toFloat() / pts
        val rr = if (k % 2 == 0) rad else rad * 0.58f
        val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    p.style = Paint.Style.FILL; p.color = fill; canvas.drawPath(path, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.07f; p.color = edge; canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
}

private fun wrap(s: String, p: Paint, maxW: Float): List<String> {
    val out = ArrayList<String>(); var line = StringBuilder()
    for (word in s.split(' ')) {
        val t = if (line.isEmpty()) word else "$line $word"
        if (p.measureText(t) > maxW && line.isNotEmpty()) { out.add(line.toString()); line = StringBuilder(word) } else line = StringBuilder(t)
    }
    if (line.isNotEmpty()) out.add(line.toString())
    return out
}

/** A yellow narration/caption box with a dark border, top-left comic style. */
private fun captionBox(canvas: Canvas, p: Paint, txt: Paint, x: Float, y: Float, w: Float, text: String, d: Float) {
    val pad = 7 * d
    txt.textSize = 11 * d; txt.typeface = Typeface.create("serif", Typeface.ITALIC)
    val lines = wrap(text, txt, w - pad * 2)
    val h = pad * 2 + lines.size * txt.textSize * 1.25f
    p.style = Paint.Style.FILL; p.color = col("#fdf0c8"); canvas.drawRect(x, y, x + w, y + h, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = 2f * d; p.color = col("#0b1630"); canvas.drawRect(x, y, x + w, y + h, p)
    p.style = Paint.Style.FILL; txt.color = col("#1a1405")
    var ty = y + pad + txt.textSize
    for (l in lines) { canvas.drawText(l, x + pad, ty, txt); ty += txt.textSize * 1.25f }
}

/** The caped cat, cape streaming, facing [dir]. Blue-and-gold hero suit (original, not a likeness). */
private fun capedCat(canvas: Canvas, p: Paint, path: Path, x: Float, y: Float, d: Float, dir: Float, t: Float, scale: Float = 1f) {
    canvas.save(); canvas.translate(x, y); canvas.scale(dir * scale, scale)
    p.style = Paint.Style.FILL
    val flap = sin(t * 6f)
    // cape (gold)
    p.color = col("#f2b418")
    path.reset(); path.moveTo(-6 * d, -10 * d)
    path.cubicTo(-28 * d, -14 * d + flap * 6 * d, -36 * d, 8 * d, -30 * d, 18 * d + flap * 5 * d)
    path.cubicTo(-22 * d, 11 * d, -16 * d, 11 * d, -4 * d, 6 * d); path.close()
    canvas.drawPath(path, p)
    p.color = col("#c8920a"); canvas.drawPath(path, p)
    // body (hero blue) with a gold chest flash
    p.color = col("#1f5fd0"); canvas.drawOval(-10 * d, -12 * d, 12 * d, 12 * d, p)
    p.color = col("#ffd23f"); path.reset(); path.moveTo(0f, -8 * d); path.lineTo(-5 * d, 2 * d); path.lineTo(0f, -1 * d); path.lineTo(5 * d, 2 * d); path.close(); canvas.drawPath(path, p)
    // head (blue) with a mask
    p.color = col("#1f5fd0"); canvas.drawCircle(13 * d, -6 * d, 9 * d, p)
    path.reset(); path.moveTo(7 * d, -12 * d); path.lineTo(6 * d, -22 * d); path.lineTo(13 * d, -14 * d); path.close(); canvas.drawPath(path, p)
    path.reset(); path.moveTo(19 * d, -12 * d); path.lineTo(20 * d, -22 * d); path.lineTo(13 * d, -14 * d); path.close(); canvas.drawPath(path, p)
    p.color = col("#17408f"); canvas.drawOval(8 * d, -11 * d, 20 * d, -3 * d, p)
    // outstretched paw
    p.strokeWidth = 5 * d; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE; p.color = col("#1f5fd0")
    canvas.drawLine(16 * d, -2 * d, 31 * d, -9 * d, p)
    p.style = Paint.Style.FILL
    // eye
    p.color = col("#ffd23f"); canvas.drawOval(11 * d, -8 * d, 17 * d, -4 * d, p)
    p.color = col("#0b1630"); canvas.drawCircle(15 * d, -6 * d, 1.4f * d, p)
    canvas.restore()
}

/** A splash page: dramatic sky, skyline, the caped cat mid-flight, and a narration box. Tap for an impact. */
class CapeHero(ctx: Context) : TapHero(ctx, Personality.Say.CAPE_DESC) {
    var onBurst: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var pow = -1f
    private var word = BURSTS[0]
    private var powX = 0f; private var powY = 0f
    private var narration = NARRATION.random()

    override fun tap() {
        pow = 0f; word = BURSTS.random()
        powX = 0.3f + Math.random().toFloat() * 0.45f; powY = 0.35f + Math.random().toFloat() * 0.25f
        performHapticFeedback(HapticFeedbackConstants.CONFIRM); onBurst?.invoke()
    }
    override fun tick(s: Float) {
        if (pow >= 0f) { pow += s * 1.3f; if (pow > 1f) { pow = -1f; narration = NARRATION.random() } }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // dramatic sky
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#2a4a9c"), col("#8ab0ff"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, p); p.shader = null
        // radial action lines bursting from the hero
        val hx = w * 0.42f; val hy = h * 0.46f
        p.color = C.alpha(col("#ffffff"), 0.14f); p.strokeWidth = 2f * d; p.style = Paint.Style.STROKE
        for (k in 0 until 20) { val a = k * PI.toFloat() / 10 + t * 0.2f; canvas.drawLine(hx, hy, hx + cos(a) * w, hy + sin(a) * w, p) }
        p.style = Paint.Style.FILL
        // halftone shading lower down
        for (row in 6 until 11) {
            val yy = row * h / 12f
            var xx = (row % 2) * 10 * d + 6 * d
            while (xx < w) { p.color = C.alpha(col("#0b1630"), 0.05f); canvas.drawCircle(xx, yy, 3f * d, p); xx += 20 * d }
        }
        // skyline silhouette
        val base = h * 0.92f
        val r = java.util.Random(7)
        var bx = 0f
        while (bx < w) {
            val bw = (24 + r.nextFloat() * 34) * d; val bh = (34 + r.nextFloat() * 80) * d
            p.color = col("#16274a"); canvas.drawRect(bx, base - bh, bx + bw, h, p)
            p.color = C.alpha(col("#ffd23f"), 0.55f)
            var wy = base - bh + 7 * d
            while (wy < base - 6 * d) { var wx = bx + 5 * d; while (wx < bx + bw - 6 * d) { if (r.nextFloat() < 0.4f) canvas.drawRect(wx, wy, wx + 4 * d, wy + 5 * d, p); wx += 9 * d }; wy += 12 * d }
            bx += bw + 3 * d
        }
        // the hero, diving dramatically
        val cx = hx + sin(t * 0.6f) * w * 0.06f
        val cy = hy + sin(t * 1.1f) * h * 0.08f
        capedCat(canvas, p, path, cx, cy, d, 1f, t, 1.5f)
        // impact
        if (pow >= 0f) {
            val bx2 = powX * w; val by2 = powY * h
            val sc = sin(pow * PI.toFloat()).coerceAtLeast(0f)
            burst(canvas, p, path, bx2, by2, (22 + sc * 34) * d, col("#ffd23f"), col("#0b1630"))
            p.color = col("#0b1630"); p.textAlign = Paint.Align.CENTER; p.typeface = HEAD
            p.textSize = (11 + sc * 15) * d
            canvas.save(); canvas.rotate(-8f, bx2, by2)
            canvas.drawText(word, bx2, by2 + p.textSize * 0.35f, p); canvas.restore()
            p.textAlign = Paint.Align.LEFT
        }
        // narration box, top-left — the weight under the brightness
        captionBox(canvas, p, txt, 10 * d, 10 * d, w * 0.62f, narration, d)
        canvas.restore()
    }
}

/** Ben-Day halftone dots drifting behind the app, in hero blue. */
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
            while (x < w + g) { p.color = C.alpha(if (row % 3 == 0) col("#ffd23f") else col("#4a74c0"), 0.12f); canvas.drawCircle(x, y, 3f * d, p); x += g }
            y += g; row++
        }
    }
}

/** The caped cat streaks across with a comic trail. Tap and it loops the loop. */
class CometCat(ctx: Context) : Cruiser(ctx, "The caped cat on patrol. Tap it to loop the loop.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val cy = y + sin(t * 2f) * 4 * d
        p.color = C.alpha(col("#ffd23f"), 0.5f)
        for (k in 1..7) canvas.drawCircle(x - k * 7 * d * dir(), cy + k * 1.2f * d, (5.5f - k * 0.6f) * d, p)
        var ang = 0f
        if (r >= 0f) ang = r * 2 * PI.toFloat()
        canvas.save(); canvas.translate(x, cy); canvas.rotate(Math.toDegrees(ang.toDouble()).toFloat())
        capedCat(canvas, p, path, 0f, 0f, d, dir(), t, 0.7f)
        canvas.restore()
    }
}

// =================================================================== the screen: on patrol

/** Catch the falling citizens before they land. Drag along the bottom; a miss bounces safely. */
class Patrol(ctx: Context) : SoundView(ctx) {
    class Faller(var x: Float, var y: Float, val vy: Float, val kind: Int) { var caught = false; var bounce = -1f }
    var onCatch: ((Int) -> Unit)? = null
    var onStreak: ((Int) -> Unit)? = null
    var caption = "It started like any other patrol."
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
    private val caps = arrayOf("The city's counting on you.", "Nobody's hitting the ground today.", "Just one more. There's always one more.",
        "You've got this, kid.", "This is the easy part.", "They'll never know how close it was.")
    private val pop by lazy { Sounds.bell(Sounds.midi(84), 0.5f) }

    init { contentDescription = "Catch the falling citizens: drag the caped cat along the bottom." }

    fun start() { fallers.clear(); score = 0; streak = 0; running = true; spawn = 0f; caption = "It started like any other patrol." }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { parent?.requestDisallowInterceptTouchEvent(true); heroX = (e.x / width).coerceIn(0.08f, 0.92f); if (!running) start() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun tick(s: Float) {
        if (running) {
            spawn -= s
            if (spawn <= 0f) { fallers.add(Faller(0.1f + rnd.nextFloat() * 0.8f, -0.05f, 0.25f + rnd.nextFloat() * 0.25f, rnd.nextInt(4))); spawn = (0.9f - score * 0.01f).coerceAtLeast(0.4f) }
            val catchY = 0.84f
            val it = fallers.iterator()
            while (it.hasNext()) {
                val f = it.next()
                if (f.bounce >= 0f) { f.bounce += s * 1.5f; if (f.bounce > 1f) it.remove(); continue }
                f.y += f.vy * s
                if (!f.caught && f.y >= catchY && abs(f.x - heroX) < 0.12f) {
                    f.caught = true; score++; streak++
                    if (score % 5 == 0) caption = caps.random()
                    onCatch?.invoke(score); if (streak == 10) onStreak?.invoke(streak)
                    synth.play(pop, 0.6f); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); it.remove(); continue
                }
                if (f.y > 0.95f) { f.bounce = 0f; if (!f.caught) { streak = 0; caption = "Caught by the net. No harm done." } }
            }
            if (score > best) best = score
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#3a62b8"); canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p)
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        var yy = 6 * d; var row = 0
        while (yy < h) { var xx = 6 * d + (row % 2) * 10 * d; while (xx < w) { p.color = C.alpha(col("#ffd23f"), 0.1f); canvas.drawCircle(xx, yy, 2.4f * d, p); xx += 20 * d }; yy += 20 * d; row++ }
        // net at the bottom
        p.color = col("#16274a"); canvas.drawRect(0f, h * 0.92f, w, h, p)
        for (f in fallers) {
            val fx = f.x * w; val fy = (if (f.bounce >= 0f) 0.9f - sin(f.bounce * PI.toFloat()) * 0.12f else f.y) * h
            // a little waving citizen
            val c = intArrayOf(col("#ffd23f"), col("#ff8a7a"), col("#86df74"), col("#d0b0ff"))[f.kind]
            p.color = c
            canvas.drawCircle(fx, fy - 4 * d, 5 * d, p)
            canvas.drawRoundRect(fx - 4 * d, fy, fx + 4 * d, fy + 9 * d, 2 * d, 2 * d, p)
            p.color = col("#16274a"); canvas.drawCircle(fx - 1.6f * d, fy - 4.5f * d, 1f * d, p); canvas.drawCircle(fx + 1.6f * d, fy - 4.5f * d, 1f * d, p)
            p.color = c; p.strokeWidth = 1.6f * d; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE
            canvas.drawLine(fx - 4 * d, fy + 2 * d, fx - 8 * d, fy - 3 * d + sin(t * 12) * 2 * d, p); p.style = Paint.Style.FILL
        }
        capedCat(canvas, p, path, heroX * w, h * 0.86f, d, 1f, t, 1.15f)
        // score + narration
        txt.color = col("#ffffff"); txt.textSize = 15 * d; txt.typeface = HEAD
        canvas.drawText("Saved: $score", 12 * d, 24 * d, txt)
        txt.textSize = 11 * d; txt.color = C.alpha(col("#ffffff"), 0.8f); txt.typeface = Typeface.create("serif", Typeface.ITALIC)
        canvas.drawText("Best $best", 12 * d, 40 * d, txt)
        if (running) canvas.drawText(caption, 12 * d, h - 12 * d, txt)
        else { txt.textAlign = Paint.Align.CENTER; txt.textSize = 14 * d; txt.color = col("#ffffff"); txt.typeface = HEAD
            canvas.drawText("Drag to catch the falling citizens", w / 2, h * 0.5f, txt); txt.textAlign = Paint.Align.LEFT }
        canvas.restore()
    }
}

internal fun MainActivity.patrol() {
    val game = Patrol(this)
    val info = caption("Drag the caped cat along the bottom and catch the citizens before they land. A miss just bounces off the net — nobody gets hurt on your watch.")
    game.onCatch = { n -> achieve("rescued"); if (n >= 25) achieve("city_saved") }
    game.onStreak = { achieve("hot_streak") }
    content.addView(game, lin(-1, dp(420)).apply { setMargins(0, 0, 0, dp(10)) })
    content.addView(info, lpm(0, 8))
    content.addView(Btn(this, "Start the patrol", Btn.PRIMARY).tap { game.start() }, lpm(0, 8))
    content.addView(caption("A hero book without the blood. The stakes are real; the landings are soft."), lpm(0, 24))
}

internal fun capeLook() = Look(
    logo = R.drawable.ic_capecat, pin = R.drawable.ic_star_badge, saveAch = "cape_save",
    heroDp = 260, hero = { a -> CapeHero(a).apply { onBurst = { a.achieve("kapow") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#1f5fd0"), col("#4a74c0"), col("#ffd23f"), col("#f2b418")), col("#2b487f"), 14, "ISSUE") },
    backdrop = { Halftone(it) },
    head = Typeface.create("sans-serif-black", Typeface.NORMAL),
    strip = { a -> CometCat(a).apply { onTap = { a.achieve("cape_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#ffd23f")), 2.5f, 8f, false, false, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#4a74c0")), 1.5f, 8f, false, false, false)
            else -> null
        }
    },
    pill = Pill("On patrol", R.drawable.ic_star_badge) { it.openLookPage() },
    page = Page("On patrol", "Catch the falling citizens. The stakes are real; nobody hits the ground.") { it.patrol() },
    hello = listOf("It started like any other morning, hero.", "Afternoon. The city's quiet. Enjoy it.", "Dusk. Cape on. One more patrol.", "Night watch. You'll understand when you're older."),
    say = mapOf("HOME_TITLE" to "Hold a card up. Try to look heroic.", "SAVED" to "Saved. You did good, kid.", "SAVED_SUB" to "Your notes are safe. That's the whole job, really.",
        "WRONG_PASSWORD" to "Not this time. Wrong password.", "WIPED" to "Card wiped. Nobody has to know.", "PINNED" to "Front page",
        "EMPTY_TITLE" to "Issue one. Blank page. Your origin.", "EMPTY_SUB" to "Tap + and start the story.", "SEARCH_NONE" to "No “%s” in this run.",
        "SEARCH_HINT" to "Search the back issues", "ACHIEVEMENT" to "KA-POW! %s", "SETUP_TITLE" to "Every hero has an origin. Set up this card.",
        "LOCKED_TITLE" to "Secret identity: locked", "SAVE_PREPARING" to "Suiting up…", "SAVE_WRITING" to "Flying in… hold it steady",
        "BACKED_UP" to "Backed up. Someone has to keep the records.", "BURNED" to "Gone. Some things you can't save. Save to clear it from the card.",
        "ROOM_TIGHT" to "The page is nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Read the origin again (the tutorial)",
        "WIDGET_AWAKE" to "On patrol", "WIDGET_SLEEPY" to "Off duty", "WIDGET_HAPPY" to "The day is saved", "WIDGET_BORED" to "Even heroes get a day off. Visit?"),
    titles = mapOf("hello" to "Issue One", "first_save" to "Origin Story", "saves_10" to "Ongoing Series", "saves_100" to "The Whole Saga",
        "night_owl" to "Night Patrol", "early_bird" to "Dawn Patrol", "streak_7" to "Weekly Issue", "pet_1" to "Sidekick", "pet_25" to "Dynamic Duo",
        "named" to "Secret Identity", "backup" to "Variant Cover", "wiped" to "Retcon", "full" to "Double-Sized Issue", "burned" to "The Hard Choice",
        "perfect" to "No. 1 with a Bullet", "themes" to "The Complete Collection", "who" to "Mistaken Identity", "adopt" to "Caped Companion", "well_fed" to "Even Heroes Eat")
)
