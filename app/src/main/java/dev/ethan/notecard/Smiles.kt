package dev.ethan.notecard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * All Smiles: a tiny two-person company whose entire job is to make you smile. In the spirit of a
 * certain surreal cartoon — flat, wobbly, hand-drawn characters standing in front of oddly smooth,
 * almost-real backgrounds; deadpan next to chaos; sincerity undercut at the last second. An earnest
 * round fellow and a thoroughly-over-it cat. All original: no named characters, no logo, no likeness.
 */

private fun col(hex: String) = Color.parseColor(hex)

/** A googly eye: white, dark pupil lagging the motion so it wobbles. */
private fun googly(canvas: Canvas, p: Paint, cx: Float, cy: Float, rad: Float, look: Float, t: Float, blink: Boolean) {
    p.style = Paint.Style.FILL
    p.color = col("#1a1405"); canvas.drawCircle(cx, cy, rad + 1.5f, p)
    p.color = Color.WHITE; canvas.drawCircle(cx, cy, rad, p)
    if (blink) { p.color = col("#1a1405"); canvas.drawRect(cx - rad, cy - 1.2f, cx + rad, cy + 1.2f, p); return }
    p.color = col("#1a1405")
    val wob = sin(t * 5f) * rad * 0.18f
    canvas.drawCircle(cx + cos(look) * rad * 0.4f, cy + sin(look) * rad * 0.4f + wob, rad * 0.5f, p)
}

/** A small wobble offset, so everything looks hand-drawn and a little off (the lo-fi feel). */
private fun wobble(t: Float, seed: Int) = sin(t * 3f + seed * 1.7f) * 0.8f

/** The earnest round fellow: a yellow blob with stubby arms and the biggest, most sincere grin. */
private fun drawBuddy(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, grin: Float, t: Float, blink: Boolean) {
    p.style = Paint.Style.FILL
    val wob = wobble(t, 1)
    // arms (stubby), waving a little
    p.color = col("#ffc21f"); p.strokeWidth = rad * 0.28f; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE
    canvas.drawLine(cx - rad * 0.8f, cy + rad * 0.3f, cx - rad * 1.2f, cy + rad * (0.1f - grin * 0.6f) + wob, p)
    canvas.drawLine(cx + rad * 0.8f, cy + rad * 0.3f, cx + rad * 1.2f, cy - rad * 0.1f - wob, p)
    p.style = Paint.Style.FILL
    // body
    p.color = col("#1a1405"); canvas.drawOval(cx - rad - 2, cy - rad * 1.15f - 2, cx + rad + 2, cy + rad * 1.15f + 2, p)
    p.color = col("#ffd21f"); canvas.drawOval(cx - rad, cy - rad * 1.15f, cx + rad, cy + rad * 1.15f, p)
    // simple dot eyes (not googly — the earnest one is drawn plainer)
    p.color = col("#1a1405")
    if (blink) { p.strokeWidth = 1.6f; p.style = Paint.Style.STROKE
        canvas.drawLine(cx - rad * 0.45f, cy - rad * 0.2f, cx - rad * 0.2f, cy - rad * 0.2f, p)
        canvas.drawLine(cx + rad * 0.2f, cy - rad * 0.2f, cx + rad * 0.45f, cy - rad * 0.2f, p); p.style = Paint.Style.FILL }
    else { canvas.drawCircle(cx - rad * 0.32f, cy - rad * 0.2f, rad * 0.11f, p); canvas.drawCircle(cx + rad * 0.32f, cy - rad * 0.2f, rad * 0.11f, p) }
    // the enormous sincere grin
    p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.11f; p.strokeCap = Paint.Cap.ROUND
    path.reset()
    val mw = rad * (0.45f + grin * 0.25f); val md = rad * (0.3f + grin * 0.4f)
    path.moveTo(cx - mw, cy + rad * 0.2f); path.quadTo(cx, cy + rad * 0.2f + md, cx + mw, cy + rad * 0.2f)
    canvas.drawPath(path, p); p.style = Paint.Style.FILL
    if (grin > 0.5f) { p.color = col("#ff5a7a"); path.reset()
        path.moveTo(cx - mw * 0.5f, cy + rad * 0.24f); path.quadTo(cx, cy + rad * 0.24f + md, cx + mw * 0.5f, cy + rad * 0.24f)
        path.quadTo(cx, cy + rad * 0.24f + md * 0.5f, cx - mw * 0.5f, cy + rad * 0.24f); path.close(); canvas.drawPath(path, p) }
}

/** The thoroughly-over-it cat: flat black, droopy half-lidded eyes, perfectly flat mouth. */
private fun drawTallCat(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, t: Float) {
    p.style = Paint.Style.FILL
    val wob = wobble(t, 2)
    p.color = col("#17120f")
    // tall-ish body
    canvas.drawRoundRect(cx - rad * 0.8f, cy - rad * 0.6f, cx + rad * 0.8f, cy + rad * 1.8f, rad * 0.4f, rad * 0.4f, p)
    // head
    canvas.drawCircle(cx, cy - rad * 0.6f + wob, rad, p)
    path.reset(); path.moveTo(cx - rad * 0.7f, cy - rad * 1.1f); path.lineTo(cx - rad * 0.8f, cy - rad * 1.9f); path.lineTo(cx - rad * 0.2f, cy - rad * 1.3f); path.close(); canvas.drawPath(path, p)
    path.reset(); path.moveTo(cx + rad * 0.7f, cy - rad * 1.1f); path.lineTo(cx + rad * 0.8f, cy - rad * 1.9f); path.lineTo(cx + rad * 0.2f, cy - rad * 1.3f); path.close(); canvas.drawPath(path, p)
    // half-lidded eyes (two flat ovals with a lid)
    p.color = col("#ffd21f")
    canvas.drawOval(cx - rad * 0.55f, cy - rad * 0.75f + wob, cx - rad * 0.1f, cy - rad * 0.5f + wob, p)
    canvas.drawOval(cx + rad * 0.1f, cy - rad * 0.75f + wob, cx + rad * 0.55f, cy - rad * 0.5f + wob, p)
    p.color = col("#17120f")
    canvas.drawRect(cx - rad * 0.55f, cy - rad * 0.75f + wob, cx - rad * 0.1f, cy - rad * 0.66f + wob, p)
    canvas.drawRect(cx + rad * 0.1f, cy - rad * 0.75f + wob, cx + rad * 0.55f, cy - rad * 0.66f + wob, p)
    canvas.drawCircle(cx - rad * 0.32f, cy - rad * 0.6f + wob, rad * 0.07f, p)
    canvas.drawCircle(cx + rad * 0.32f, cy - rad * 0.6f + wob, rad * 0.07f, p)
    // flat, unimpressed mouth
    p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.1f; p.strokeCap = Paint.Cap.ROUND
    canvas.drawLine(cx - rad * 0.3f, cy - rad * 0.3f + wob, cx + rad * 0.3f, cy - rad * 0.3f + wob, p)
    p.style = Paint.Style.FILL
}

/** A round smiley face (used for the customers and the drifting crowd). [grin] 0..1. */
private fun smileFace(canvas: Canvas, p: Paint, path: Path, cx: Float, cy: Float, rad: Float, grin: Float, t: Float, blink: Boolean, face: Int = col("#ffd21f")) {
    p.style = Paint.Style.FILL
    p.color = face
    path.reset(); path.moveTo(cx - rad * 0.7f, cy - rad * 0.7f); path.lineTo(cx - rad * 0.95f, cy - rad * 1.4f); path.lineTo(cx - rad * 0.3f, cy - rad * 0.9f); path.close(); canvas.drawPath(path, p)
    path.reset(); path.moveTo(cx + rad * 0.7f, cy - rad * 0.7f); path.lineTo(cx + rad * 0.95f, cy - rad * 1.4f); path.lineTo(cx + rad * 0.3f, cy - rad * 0.9f); path.close(); canvas.drawPath(path, p)
    p.color = col("#1a1405"); canvas.drawCircle(cx, cy, rad + 2.5f, p)
    p.color = face; canvas.drawCircle(cx, cy, rad, p)
    val look = sin(t * 0.8f)
    googly(canvas, p, cx - rad * 0.38f, cy - rad * 0.15f, rad * 0.26f, look, t, blink)
    googly(canvas, p, cx + rad * 0.38f, cy - rad * 0.15f, rad * 0.26f, look, t, blink)
    p.color = col("#1a1405"); p.style = Paint.Style.STROKE; p.strokeWidth = rad * 0.12f; p.strokeCap = Paint.Cap.ROUND
    path.reset()
    val mw = rad * (0.4f + grin * 0.3f); val md = rad * (0.1f + grin * 0.5f) - (1f - grin) * rad * 0.2f
    path.moveTo(cx - mw, cy + rad * 0.25f); path.quadTo(cx, cy + rad * 0.25f + md, cx + mw, cy + rad * 0.25f)
    canvas.drawPath(path, p); p.style = Paint.Style.FILL
    if (grin > 0.3f) { p.color = C.alpha(col("#ff8aa0"), grin); canvas.drawCircle(cx - rad * 0.6f, cy + rad * 0.18f, rad * 0.14f, p); canvas.drawCircle(cx + rad * 0.6f, cy + rad * 0.18f, rad * 0.14f, p) }
}

private val DEADPAN = arrayOf("Another one.", "We're so back.", "Hooray.", "I'm thrilled. Truly.", "Can't wait.", "Great. Love this.", "Yippee, I guess.", "The dream.")

/** The office: the duo at a desk, flat, in front of a suspiciously nice rendered window. Tap for chaos. */
class SmileHero(ctx: Context) : TapHero(ctx, Personality.Say.SMILE_DESC) {
    var onPoke: (() -> Unit)? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var grin = 0.5f
    private var happy = -1f
    private var blink = 0f
    private var line = DEADPAN.random()
    private val rnd = java.util.Random()
    private val confetti = ArrayList<FloatArray>()

    override fun tap() {
        happy = 0f; line = DEADPAN.random(); onPoke?.invoke(); performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        repeat(14) { confetti.add(floatArrayOf(0.3f + rnd.nextFloat() * 0.4f, 0.5f, (rnd.nextFloat() - 0.5f) * 0.6f, -0.4f - rnd.nextFloat() * 0.5f, 0f, rnd.nextFloat())) }
    }
    override fun tick(s: Float) {
        grin += ((if (happy >= 0f) 1f else 0.55f) - grin) * minOf(1f, s * 4f)
        if (happy >= 0f) { happy += s; if (happy > 1.6f) happy = -1f }
        blink = if (blink > 0f) blink - s else if (rnd.nextFloat() < 0.01f) 0.12f else 0f
        val it = confetti.iterator(); while (it.hasNext()) { val c = it.next(); c[0] += c[2] * s; c[1] += c[3] * s; c[3] += s * 0.9f; c[4] += s; if (c[4] > 1.6f) it.remove() }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 16 * d, 16 * d, Path.Direction.CW); canvas.clipPath(path)
        // the "real" background: a smooth, rendered, almost-photographic sunset through an office window
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#ffd27a"), col("#ff9a8a"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h * 0.72f, p); p.shader = null
        p.shader = RadialGradient(w * 0.7f, h * 0.3f, h * 0.4f, col("#fff3c0"), C.alpha(col("#fff3c0"), 0f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h * 0.72f, p); p.shader = null
        // window frame + desk, flat
        p.color = col("#c99a6a"); canvas.drawRect(0f, h * 0.72f, w, h, p)
        p.color = col("#2a1f16"); canvas.drawRect(0f, h * 0.7f, w, h * 0.74f, p)
        p.color = col("#3a2a1c"); canvas.drawRect(w / 2 - 3 * d, 0f, w / 2 + 3 * d, h * 0.72f, p); canvas.drawRect(0f, h * 0.34f, w, h * 0.34f + 4 * d, p)
        // the desk sign
        p.color = col("#fffdf0"); canvas.drawRect(w * 0.3f, h * 0.8f, w * 0.7f, h * 0.92f, p)
        p.color = col("#1a1405"); p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * d; canvas.drawRect(w * 0.3f, h * 0.8f, w * 0.7f, h * 0.92f, p); p.style = Paint.Style.FILL
        txt.color = col("#1a1405"); txt.textAlign = Paint.Align.CENTER; txt.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL); txt.textSize = 10 * d
        canvas.drawText("HOW CAN WE HELP :)", w / 2, h * 0.875f, txt); txt.textAlign = Paint.Align.LEFT
        // the duo, flat, standing behind the desk
        val squish = if (happy in 0f..0.3f) 1.08f else 1f
        canvas.save(); canvas.scale(squish, 2f - squish, w * 0.34f, h * 0.5f)
        drawBuddy(canvas, p, path, w * 0.34f, h * 0.45f, h * 0.16f, grin, t, blink > 0f)
        canvas.restore()
        drawTallCat(canvas, p, path, w * 0.66f, h * 0.42f, h * 0.11f, t)
        // the cat's deadpan speech bubble
        txt.textAlign = Paint.Align.CENTER; txt.typeface = Typeface.DEFAULT; txt.textSize = 10 * d
        val bw = txt.measureText(line) + 16 * d; val bx = (w * 0.66f).coerceIn(bw / 2 + 4 * d, w - bw / 2 - 4 * d); val by = h * 0.16f
        p.color = col("#fffdf0"); canvas.drawRoundRect(bx - bw / 2, by - 11 * d, bx + bw / 2, by + 11 * d, 8 * d, 8 * d, p)
        p.color = col("#1a1405"); p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f * d; canvas.drawRoundRect(bx - bw / 2, by - 11 * d, bx + bw / 2, by + 11 * d, 8 * d, 8 * d, p); p.style = Paint.Style.FILL
        canvas.drawText(line, bx, by + 4 * d, txt); txt.textAlign = Paint.Align.LEFT
        // confetti
        for (c in confetti) {
            val a = (1f - c[4] / 1.6f).coerceIn(0f, 1f)
            p.color = C.alpha(intArrayOf(col("#ff5a7a"), col("#7ec8ff"), col("#9ad66b"), col("#ffd21f"))[(c[5] * 4).toInt().coerceIn(0, 3)], a)
            canvas.save(); canvas.rotate(c[4] * 360f, c[0] * w, c[1] * h); canvas.drawRect(c[0] * w - 3 * d, c[1] * h - 3 * d, c[0] * w + 3 * d, c[1] * h + 3 * d, p); canvas.restore()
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

/** The earnest buddy jogs by, waving. Tap and it hops with joy. */
class RollingSmile(ctx: Context) : Cruiser(ctx, "The round one jogging by. Tap it to make it hop.", 13f, 9f) {
    override fun draw(canvas: Canvas, x: Float, y: Float, r: Float) {
        val hop = if (r >= 0f) sin(r * PI.toFloat()) * 18 * d else abs(sin(t * 6f)) * 3 * d
        val cy = y - hop
        p.color = col("#1a1405"); p.strokeWidth = 2.2f * d; p.strokeCap = Paint.Cap.ROUND; p.style = Paint.Style.STROKE
        val step = sin(t * 11f) * 5 * d
        canvas.drawLine(x - 4 * d, cy + 12 * d, x - 6 * d, cy + 19 * d + (if (r < 0f) step else 0f), p)
        canvas.drawLine(x + 4 * d, cy + 12 * d, x + 6 * d, cy + 19 * d - (if (r < 0f) step else 0f), p)
        p.style = Paint.Style.FILL
        drawBuddy(canvas, p, path, x, cy, 11 * d, if (r >= 0f) 1f else 0.7f, t, false)
    }
}

// =================================================================== the screen: a case

object Cases {
    val PROBLEMS = listOf(
        "\"I haven't felt cool since 2016.\"",
        "\"My houseplant is ignoring me.\"",
        "\"I think my shadow is judging me.\"",
        "\"Nobody ever picks me first.\"",
        "\"I ran out of Tuesdays.\"",
        "\"My reflection waved first and now it's weird.\"",
        "\"I'm the second-best at everything.\"",
        "\"A pigeon looked at me funny.\"",
        "\"I forgot why I walked in here.\"",
        "\"I peaked in a dream I can't remember.\"",
        "\"I have a bad feeling about Thursday.\"",
        "\"Everyone's doing great and it's exhausting.\"")
    // option label -> the (always-successful, always-absurd) payoff
    val MOVES = listOf(
        "Give them a little hat" to "You produce a tiny hat. It fits perfectly. The mood shifts.",
        "Say something sincere" to "You mean every word. They tear up. It's gross. In a good way.",
        "Offer a snack" to "It's one (1) cracker. Somehow it is exactly enough.",
        "Scream with them" to "You both scream for a respectable while. Oddly cathartic.",
        "Show them a dog" to "You show them a dog. There is no counter-argument to a dog.",
        "Validate everything" to "\"You're right,\" you say, about all of it. They start to glow.",
        "Do a little dance" to "It is not a good dance. That is precisely why it works.",
        "Point at a bird" to "\"Look — a bird.\" There was no bird. They feel better regardless.",
        "Give an honest compliment" to "You compliment one specific thing. Direct hit. They beam.",
        "Just sit with them" to "You don't say anything. You just stay. Turns out that was the whole fix.",
        "Offer them your chair" to "They sit down. The world feels 8% more manageable.",
        "Call it in to the boss" to "The boss says \"figure it out.\" You do, immediately, somehow.")
    val CAT = listOf("Case closed. I guess.", "That worked? That worked.", "Add it to the pile.", "We are good at our jobs. Apparently.",
        "I didn't think that would work.", "Another satisfied customer. Hooray.", "Write that one down.", "Do NOT ask me how.")
}

/** The stage: a sad customer (who brightens), with the earnest buddy and the deadpan cat beside them. */
class CaseStage(ctx: Context) : Ticking(ctx) {
    var mood = 0f          // 0 sad, 1 beaming
    var faceKind = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var shown = 0f
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun cheer() { shown = 0f }
    override fun tick(s: Float) { shown += s; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        // the suspiciously-nice rendered backdrop again (the clash)
        p.shader = LinearGradient(0f, 0f, 0f, h, col("#ffe6a8"), col("#ffcf9a"), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, w, h, 14 * d, 14 * d, p); p.shader = null
        canvas.save(); path.reset(); path.addRoundRect(0f, 0f, w, h, 14 * d, 14 * d, Path.Direction.CW); canvas.clipPath(path)
        p.color = col("#c99a6a"); canvas.drawRect(0f, h * 0.78f, w, h, p)
        // the customer, centre, brightening with mood
        val face = intArrayOf(col("#9ad66b"), col("#7ec8ff"), col("#ff8aa0"), col("#d0b0ff"))[faceKind % 4]
        val cy = h * 0.46f + sin(t * 1.5f) * 4 * d
        if (mood > 0.6f) { // little joy sparks
            p.color = C.alpha(col("#ffd21f"), (mood - 0.6f) * 2f)
            for (k in 0 until 8) { val a = k * PI.toFloat() / 4 + t; canvas.drawCircle(w / 2 + cos(a) * h * 0.3f, cy + sin(a) * h * 0.24f, 2.5f * d, p) }
        }
        smileFace(canvas, p, path, w / 2, cy, h * 0.19f, mood, t, false, face)
        // the duo, small, at the edges
        drawBuddy(canvas, p, path, w * 0.14f, h * 0.6f, h * 0.1f, 0.6f + mood * 0.4f, t, false)
        drawTallCat(canvas, p, path, w * 0.88f, h * 0.55f, h * 0.075f, t)
        canvas.restore()
    }
}

internal fun MainActivity.niceMachine() {
    val stage = CaseStage(this)
    stage.faceKind = (Math.random() * 4).toInt()
    content.addView(stage, lin(-1, dp(230)).apply { setMargins(0, 0, 0, dp(10)) })
    val problem = tv("", 17f, C.TEXT, bold = true).apply { typeface = HEAD; gravity = Gravity.CENTER }
    val result = caption("")
    val bubble = card()
    bubble.addView(problem, lpm(0, 0))
    bubble.addView(result, lpm(8, 0))
    content.addView(bubble, lpm(0, 12))
    val options = col()
    content.addView(options, lpm(0, 8))
    val smilesMade = caption("")
    content.addView(smilesMade, lpm(4, 24))

    fun refreshCount() { val n = Achievements.count(this, "nice_said"); smilesMade.text = "Smiles made today: $n" }
    fun newCase() {
        stage.mood = 0f; stage.faceKind = (Math.random() * 4).toInt(); stage.cheer()
        problem.text = Cases.PROBLEMS.random()
        result.text = "A customer. Pick how you help."
        result.visibility = android.view.View.VISIBLE
        options.removeAllViews()
        val picks = Cases.MOVES.shuffled().take(3)
        picks.forEach { (label, payoff) ->
            options.addView(Btn(this, label, Btn.QUIET).tap {
                stage.mood = 1f; stage.cheer()
                result.text = payoff + "\n\n" + Cases.CAT.random()
                options.removeAllViews()
                val n = Achievements.bump(this, "nice_said")
                achieve("nice_machine"); if (n >= 25) achieve("overflowing")
                refreshCount()
                options.addView(Btn(this, "Next customer", Btn.PRIMARY).tap { newCase() }, lpm(0, 0))
            }, lpm(0, 6))
        }
    }
    newCase(); refreshCount()
    content.addView(caption("It's a small company. The whole job is making people smile. Somehow, you always do."), lpm(8, 24))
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
    pill = Pill("Take a case", R.drawable.ic_smile_pin) { it.openLookPage() },
    page = Page("A case", "Someone's sad. It's your whole job to fix that. Pick how.") { it.niceMachine() },
    hello = listOf("Morning. Someone, somewhere, is sad. Let's go.", "Afternoon. The smile quota isn't going to meet itself.", "Evening shift. One more case.", "It's late. The cat wants to go home. There's one more customer."),
    say = mapOf("HOME_TITLE" to "Tap a card. We'll make it work.", "SAVED" to "Saved. Another satisfied customer.", "SAVED_SUB" to "Your notes are safe. The cat didn't even have to do anything.",
        "WRONG_PASSWORD" to "Wrong password. The round one still believes in you.", "WIPED" to "Card wiped. Clean slate. New you. Etc.", "PINNED" to "VIP clients",
        "EMPTY_TITLE" to "No cases yet. Suspicious. Nice, though.", "EMPTY_SUB" to "Tap + to write something down.", "SEARCH_NONE" to "No “%s”. The cat shrugs.",
        "SEARCH_HINT" to "Search the files", "ACHIEVEMENT" to "Case closed! %s", "SETUP_TITLE" to "New client. Let's get you set up :)",
        "LOCKED_TITLE" to "We're closed. (We're never really closed.)", "SAVE_PREPARING" to "Consulting the boss…", "SAVE_WRITING" to "Making it happen… hold still",
        "BACKED_UP" to "Backed up. Paperwork, but make it heartfelt.", "BURNED" to "Gone. The cat called it. Save to clear it from the card.",
        "ROOM_TIGHT" to "Office is nearly full: %d%% full · about %d words left", "REPLAY_TOUR" to "Rewatch the orientation video :)",
        "WIDGET_AWAKE" to "Open for business", "WIDGET_SLEEPY" to "On a break (the cat's idea)", "WIDGET_HAPPY" to "Smile quota: met", "WIDGET_BORED" to "No customers. The cat's thrilled. You're not."),
    titles = mapOf("hello" to "Day One on the Job", "first_save" to "First Case", "saves_10" to "Employee of the Month", "saves_100" to "Smile Czar",
        "night_owl" to "The Late Shift", "early_bird" to "First One In", "streak_7" to "A Whole Week of Smiles", "pet_1" to "The New Hire",
        "pet_25" to "Work Best Friend", "named" to "Name on the Desk", "backup" to "Filed in Triplicate", "wiped" to "Clean Desk Policy", "full" to "Fully Booked",
        "burned" to "The Cat Was Right", "perfect" to "Five Stars", "themes" to "Tried Every Department", "who" to "Not a Client", "adopt" to "Hired a Friend", "well_fed" to "Break Room Snacks")
)
