package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * All Smiles: a bright, wobbly, surreal cheer theme. Googly eyes, big grins, and a machine that
 * says relentlessly nice things. Original throughout: no characters, names or likenesses, and
 * wholehearted by design — it only ever cheers you up.
 */

private fun col(hex: String) = Color.parseColor(hex)

/** A googly eye: white, with a dark pupil that lags the motion so it wobbles. */
private fun googly(canvas: Canvas, p: Paint, cx: Float, cy: Float, rad: Float, look: Float, t: Float, blink: Boolean) {
    p.color = col("#1a1405"); canvas.drawCircle(cx, cy, rad + 1.5f, p)
    p.color = Color.WHITE; canvas.drawCircle(cx, cy, rad, p)
    if (blink) { p.color = col("#1a1405"); canvas.drawRect(cx - rad, cy - 1.2f, cx + rad, cy + 1.2f, p); return }
    p.color = col("#1a1405")
    val wob = sin(t * 5f) * rad * 0.18f
    canvas.drawCircle(cx + cos(look) * rad * 0.4f, cy + sin(look) * rad * 0.4f + wob, rad * 0.5f, p)
}

/** Draws a round smiley face (the cat, with little ears) centred at (cx, cy). [grin] 0..1. */
private fun smileFace(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, grin: Float, t: Float, blink: Boolean, face: Int = col("#ffd21f")) {
    p.style = Paint.Style.FILL
    // ears
    p.color = face
    path.reset(); path.moveTo(cx - rad * 0.7f, cy - rad * 0.7f); path.lineTo(cx - rad * 0.95f, cy - rad * 1.4f); path.lineTo(cx - rad * 0.3f, cy - rad * 0.9f); path.close(); canvas.drawPath(path, p)
    path.reset(); path.moveTo(cx + rad * 0.7f, cy - rad * 0.7f); path.lineTo(cx + rad * 0.95f, cy - rad * 1.4f); path.lineTo(cx + rad * 0.3f, cy - rad * 0.9f); path.close(); canvas.drawPath(path, p)
    // head
    p.color = col("#1a1405"); canvas.drawCircle(cx, cy, rad + 2.5f, p)
    p.color = face; canvas.drawCircle(cx, cy, rad, p)
    // eyes
    val look = sin(t * 0.8f)
    googly(canvas, p, cx - rad * 0.38f, cy - rad * 0.15f, rad * 0.26f, look, t, blink)
    googly(canvas, p, cx + rad * 0.38f, cy - rad * 0.15f, rad * 0.26f, look, t, blink)
    // grin
    p.color = col("#1a1405"); p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.12f; p.strokeCap = Paint.Cap.ROUND
    path.reset()
    val mw = rad * (0.4f + grin * 0.3f); val md = rad * (0.25f + grin * 0.35f)
    path.moveTo(cx - mw, cy + rad * 0.25f)
    path.quadTo(cx, cy + rad * 0.25f + md, cx + mw, cy + rad * 0.25f)
    canvas.drawPath(path, p)
    p.style = Paint.Style.FILL
    if (grin > 0.5f) { p.color = col("#ff5a7a"); path.reset()
        path.moveTo(cx - mw * 0.5f, cy + rad * 0.3f); path.quadTo(cx, cy + rad * 0.3f + md, cx + mw * 0.5f, cy + rad * 0.3f)
        path.quadTo(cx, cy + rad * 0.3f + md * 0.5f, cx - mw * 0.5f, cy + rad * 0.3f); path.close(); canvas.drawPath(path, p) }
    // blush
    if (grin > 0.3f) { p.color = C.alpha(col("#ff8aa0"), grin); canvas.drawCircle(cx - rad * 0.6f, cy + rad * 0.18f, rad * 0.14f, p); canvas.drawCircle(cx + rad * 0.6f, cy + rad * 0.18f, rad * 0.14f, p) }
}

/** The big face, bobbing. Tap it and it grins wider and throws hearts. */
class SmileHero(ctx: Context) : TapHero(ctx, Personality.Say.SMILE_DESC) {
    var onPoke: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var grin = 0.4f
    private var happy = -1f
    private var blink = 0f
    private val rnd = java.util.Random()
    private val hearts = ArrayList<FloatArray>()

    override fun tap() {
        happy = 0f; onPoke?.invoke(); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        repeat(6) { hearts.add(floatArrayOf(0.5f + (rnd.nextFloat() - 0.5f) * 0.3f, 0.5f, (rnd.nextFloat() - 0.5f) * 0.4f, -0.5f - rnd.nextFloat() * 0.4f, 0f)) }
    }
    override fun tick(s: Float) {
        grin += ((if (happy >= 0f) 1f else 0.5f) - grin) * minOf(1f, s * 4f)
        if (happy >= 0f) { happy += s; if (happy > 1.2f) happy = -1f }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.01f) 0.12f else 0f
        val it = hearts.iterator(); while (it.hasNext()) { val hh = it.next(); hh[0] += hh[2] * s; hh[1] += hh[3] * s; hh[4] += s; if (hh[4] > 1.4f) it.remove() }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        p.color = col("#ffe24a"); canvas.drawRect(0f, 0f, w, h, p)
        // little bobbing smileys around
        val r = java.util.Random(5)
        repeat(7) {
            val bx = r.nextFloat() * w; val by = r.nextFloat() * h
            val bob = sin(t * (1.5f + r.nextFloat()) + it) * 5 * d
            val face = intArrayOf(col("#ffb347"), col("#ff8aa0"), col("#9ad66b"), col("#7ec8ff"))[it % 4]
            smileFace(canvas, p, path, bx, by + bob, 10 * d, 0.6f, t + it, false, face)
        }
        // the big one
        val cx = w / 2; val cy = h / 2 + sin(t * 1.6f) * 6 * d
        val squish = if (happy in 0f..0.3f) 1.08f else 1f
        canvas.save(); canvas.scale(squish, 2f - squish, cx, cy)
        smileFace(canvas, p, path, cx, cy, h * 0.26f, grin, t, blink > 0f)
        canvas.restore()
        // hearts
        for (hh in hearts) {
            val hx = hh[0] * w; val hy = hh[1] * h; val a = (1f - hh[4] / 1.4f).coerceIn(0f, 1f)
            p.color = C.alpha(col("#ff5a7a"), a); val s = 6 * d
            path.reset(); path.moveTo(hx, hy + s); path.cubicTo(hx - s * 2, hy - s * 0.3f, hx - s * 0.6f, hy - s * 1.6f, hx, hy - s * 0.4f)
            path.cubicTo(hx + s * 0.6f, hy - s * 1.6f, hx + s * 2, hy - s * 0.3f, hx, hy + s); canvas.drawPath(path, p)
        }
        canvas.restore()
    }
}

/** Smileys drifting gently behind the app. */
class SmileField(ctx: Context) : Ticking(ctx, 66L), Calm {
    override var calm = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun tick(s: Float) { if (!calm) invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val r = java.util.Random(11)
        repeat(12) {
            val bx = r.nextFloat() * w
            val drift = if (calm) 0f else t * (5 + r.nextFloat() * 8) * d
            val by = (r.nextFloat() * h - drift) % (h + 40 * d); val yy = if (by < -20 * d) by + h + 40 * d else by
            val face = intArrayOf(col("#ffb347"), col("#ff8aa0"), col("#9ad66b"), col("#7ec8ff"))[it % 4]
            p.color = C.alpha(face, 0.18f); canvas.drawCircle(bx, yy, 14 * d, p)
            p.color = C.alpha(col("#1a1405"), 0.18f)
            canvas.drawCircle(bx - 5 * d, yy - 3 * d, 1.8f * d, p); canvas.drawCircle(bx + 5 * d, yy - 3 * d, 1.8f * d, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d
            path.reset(); path.moveTo(bx - 6 * d, yy + 4 * d); path.quadTo(bx, yy + 10 * d, bx + 6 * d, yy + 4 * d); canvas.drawPath(path, p)
            p.style = Paint.Style.FILL
        }
    }
}

/** A smiley rolling by on little legs. Tap and it hops and winks. */
class RollingSmile(ctx: Context) : Cruiser(ctx, "A smiley rolling by. Tap it to make it hop.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val hop = if (r >= 0f) sin(r * PI.toFloat()) * 18 * d else abs(sin(t * 4f)) * 2 * d
        val cy = y - hop
        // legs
        p.color = col("#1a1405"); p.strokeWidth = 2.2f * d; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE
        val step = sin(t * 10f) * 4 * d
        canvas.drawLine(x - 5 * d, cy + 11 * d, x - 7 * d, cy + 18 * d + (if (r < 0f) step else 0f), p)
        canvas.drawLine(x + 5 * d, cy + 11 * d, x + 7 * d, cy + 18 * d - (if (r < 0f) step else 0f), p)
        p.style = Paint.Style.FILL
        smileFace(canvas, p, path, x, cy, 12 * d, if (r >= 0f) 1f else 0.6f, t, false)
    }
}

// =================================================================== the screen: the nice machine

object Nice {
    val LINES = listOf(
        "You are doing so much better than you think.",
        "Your cat thinks you're the best, and cats don't lie.",
        "Somewhere, a plant is growing because you watered it. Good job.",
        "You have excellent taste in note-taking apps.",
        "The way you tie your shoes? Chef's kiss.",
        "You're the kind of person who holds the door. We noticed.",
        "Ten out of ten. Would be your friend again.",
        "You remembered to drink water today. Legend.",
        "Your handwriting is a gift to the world, even the messy bits.",
        "If being awesome were a job, you'd be employee of the month.",
        "You make Tuesdays better just by existing.",
        "That thing you were worried about? You've got it.",
        "You're a 10, but more importantly you're a kind one.",
        "The sun came up today. Honestly, probably for you.",
        "You could absolutely pet a very large dog. It would love you.",
        "Your snacks are safe with us, but your secret is: great choices.",
        "You're allowed to be proud of the small stuff. It counts.",
        "We ran the numbers. You're a delight.")
}

/** A big face that beams, and a button that says relentlessly nice things. */
class NiceMachine(ctx: Context) : SoundView(ctx) {
    var line = "Press the button. Trust me."
    var onNice: ((Int) -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var grin = 0.5f
    private var beam = -1f
    private val boing by lazy { Sounds.bell(Sounds.midi(79), 0.5f) }

    init { contentDescription = "The nice machine." }

    fun say() {
        line = Nice.LINES.random(); beam = 0f; grin = 1f
        synth.play(boing, 0.5f); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
    override fun tick(s: Float) {
        grin += (0.6f - grin) * minOf(1f, s * 2f)
        if (beam >= 0f) { beam += s; if (beam > 1.5f) beam = -1f }
        invalidate()
    }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        p.color = col("#fff6cf"); canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p)
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        // sunbeams when it beams
        if (beam >= 0f) {
            val a = (1f - beam / 1.5f).coerceIn(0f, 1f)
            p.color = C.alpha(col("#ffd21f"), a * 0.5f)
            for (k in 0 until 12) { val ang = k * PI.toFloat() / 6 + beam; path.reset(); path.moveTo(w / 2, h * 0.42f)
                path.lineTo(w / 2 + cos(ang) * w, h * 0.42f + sin(ang) * w); path.lineTo(w / 2 + cos(ang + 0.2f) * w, h * 0.42f + sin(ang + 0.2f) * w); path.close(); canvas.drawPath(path, p) }
        }
        smileFace(canvas, p, path, w / 2, h * 0.42f, h * 0.2f, grin, t, false)
        canvas.restore()
    }
}

internal fun MainActivity.niceMachine() {
    val machine = NiceMachine(this)
    val line = tv(machine.line, 17f, C.TEXT, bold = true).apply { typeface = HEAD; gravity = android.view.Gravity.CENTER }
    content.addView(machine, lin(-1, dp(240)).apply { setMargins(0, 0, 0, dp(10)) })
    val bubble = card()
    bubble.addView(line, lpm(0, 0))
    content.addView(bubble, lpm(0, 12))
    machine.onNice = { }
    content.addView(Btn(this, "Say something nice", Btn.PRIMARY).tap {
        machine.say(); line.text = machine.line
        val n = Achievements.bump(this, "nice_said")
        achieve("nice_machine"); if (n >= 25) achieve("overflowing")
    }, lpm(0, 8))
    content.addView(caption("It will never say anything mean. That's the whole machine."), lpm(0, 24))
}

internal fun smilesLook() = Look(
    logo = R.drawable.ic_smilecat, pin = R.drawable.ic_smile_pin, saveAch = "smile_save",
    heroDp = 240, hero = { a -> SmileHero(a).apply { onPoke = { a.achieve("poked") } } },
    meter = { x, f, _ -> SegMeter(x, f, intArrayOf(col("#ffb347"), col("#ff8aa0"), col("#9ad66b"), col("#7ec8ff")), col("#ffd92e"), 14, ":)", true) },
    backdrop = { SmileField(it) },
    head = Typeface.create("sans-serif-black", Typeface.NORMAL),
    strip = { a -> RollingSmile(a).apply { onTap = { a.achieve("smile_strip") } } },
    panel = { ctx, color, _ ->
        val dn = ctx.resources.displayMetrics.density
        when (color) {
            C.SURFACE, C.CRUST -> Frame(dn, color, intArrayOf(col("#1a1405")), 2.5f, 16f, false, false, false)
            C.SURFACE2 -> Frame(dn, color, intArrayOf(col("#1a1405")), 1.5f, 16f, false, false, false)
            else -> null
        }
    },
    pill = Pill("The nice machine", R.drawable.ic_smile_pin) { it.openLookPage() },
    page = Page("The nice machine", "Press the button. It only ever says nice things.") { it.niceMachine() },
    hello = listOf("Good morning!! :) It's going to be a good one.", "Afternoon!! You're doing great.", "Evening!! Proud of you today.", "It's late!! Go to bed, champ. :)"),
    say = mapOf("HOME_TITLE" to "Tap a card!! :)", "SAVED" to "Saved!! Yippee!!", "SAVED_SUB" to "Your notes are safe and so are you. :)",
        "WRONG_PASSWORD" to "Oops!! Wrong password, but you're still great.", "WIPED" to "All clean!! Fresh start, you've got this.", "PINNED" to "Faves!! :)",
        "EMPTY_TITLE" to "Nothing here yet, and that's okay!!", "EMPTY_SUB" to "Tap + to write something nice.", "SEARCH_NONE" to "No “%s”, but nice try!! :)",
        "SEARCH_HINT" to "Search!! :)", "ACHIEVEMENT" to "Yippee!! %s", "SETUP_TITLE" to "New card!! Let's set it up :)",
        "LOCKED_TITLE" to "Locked, but cheerful about it", "SAVE_PREPARING" to "Getting ready!! :)", "SAVE_WRITING" to "Saving!! Hold still, you're doing amazing",
        "BACKED_UP" to "Backed up!! Double the happy.", "BURNED" to "All gone!! Save to clear it from the card. :)",
        "ROOM_TIGHT" to "Getting full but still smiling: %d%% full · about %d words left", "REPLAY_TOUR" to "Watch the happy tour again :)",
        "WIDGET_AWAKE" to "Smiling :)", "WIDGET_SLEEPY" to "Happy nap", "WIDGET_HAPPY" to "SO happy!!", "WIDGET_BORED" to "Miss your face!! :)"),
    titles = mapOf("hello" to "Hi!! :)", "first_save" to "First Smile", "saves_10" to "All Smiles", "saves_100" to "Nothing but Grins",
        "night_owl" to "Up Late (Still Happy)", "early_bird" to "Morning Person!!", "streak_7" to "A Whole Happy Week", "pet_1" to "New Best Friend",
        "pet_25" to "Besties Forever", "named" to "Name Tag :)", "backup" to "Double the Happy", "wiped" to "Fresh and Cheerful", "full" to "Overflowing with Joy",
        "burned" to "Oopsie!!", "perfect" to "Perfect and Proud", "themes" to "Tried Everything!!", "who" to "New Friend?!", "adopt" to "Adopted a Smile", "well_fed" to "Snack Time!!")
)
