package dev.ethan.notecard

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime

/** The card cat's face and words for its hunger, the time of day, and whether it's night. */
fun petMood(p: Pet, nowHour: Int, hourOfDay: Int): Pair<Int, String> {
    val h = p.hunger(nowHour)
    val night = hourOfDay >= 23 || hourOfDay < 6
    if (night && h <= 1) return CatEyes.SLEEPY to Personality.Say.PET_ASLEEP
    val mood = when (h) {
        0 -> CatEyes.HAPPY
        1 -> CatEyes.IDLE
        2 -> CatEyes.WATCH
        3 -> CatEyes.SQUINT
        else -> CatEyes.SLEEPY
    }
    return mood to Personality.Say.PET_MOODS[h.coerceIn(0, Personality.Say.PET_MOODS.lastIndex)]
}

/**
 * What the widget may know, kept on the phone: the last card's id and its cat (name, adoption day,
 * last meal), plus when you last saved. Never note text.
 */
object WidgetData {
    private const val PREF = "widget"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun remember(c: Context, cardId: String?, pet: Pet?) {
        val e = prefs(c).edit()
        if (cardId != null) e.putString("card", cardId)
        if (pet != null) {
            e.putString("pet_name", pet.name).putInt("pet_born", pet.born).putInt("pet_fed", pet.fedHour)
        } else {
            e.remove("pet_name").remove("pet_born").remove("pet_fed")
        }
        e.apply()
    }

    fun saved(c: Context) { prefs(c).edit().putLong("last_save", System.currentTimeMillis()).apply() }

    fun card(c: Context): String? = prefs(c).getString("card", null)
    fun lastSave(c: Context): Long = prefs(c).getLong("last_save", 0L)

    fun pet(c: Context): Pet? {
        val p = prefs(c)
        val name = p.getString("pet_name", null) ?: return null
        return Pet(name, p.getInt("pet_born", 0), p.getInt("pet_fed", 0))
    }
}

/**
 * Home-screen widget: the cat (or the card cat, if adopted), your streak and stats, and a quiet
 * backup nudge when a card's backup is getting old. Drawn as one picture in the current theme.
 * Widgets refresh about every 30 minutes, and whenever NoteCard saves, feeds or changes theme.
 */
class CatWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { draw(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        draw(context, manager, id)
    }

    companion object {
        fun refresh(c: Context) {
            try {
                val m = AppWidgetManager.getInstance(c) ?: return
                m.getAppWidgetIds(ComponentName(c, CatWidget::class.java)).forEach { draw(c, m, it) }
            } catch (e: Exception) { }
        }

        private class Lines(val title: String, val status: String, val stats: String, val nudge: String?, val mood: Int)

        private fun lines(c: Context): Lines {
            val today = LocalDate.now().toEpochDay()
            val hour = LocalTime.now().hour
            val stats = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
            val streak = if (stats.getLong("last", -1L) >= today - 1) stats.getInt("streak", 0) else 0
            val saves = stats.getInt("saves", 0)
            val got = Achievements.unlockedCount(c)
            val statLine = "${streak}d streak · $saves saves · $got/${Personality.ACHIEVEMENTS.size}"

            val pet = WidgetData.pet(c)
            val title: String
            val status: String
            val mood: Int
            if (pet != null) {
                val (m, words) = petMood(pet, nowHour(), hour)
                title = pet.name
                status = words
                mood = m
            } else {
                title = if (TERMINAL) Personality.TITLE_PREFIX + "notecard" else "NoteCard"
                val sinceSave = System.currentTimeMillis() - WidgetData.lastSave(c)
                val lastDay = stats.getLong("last", -1L)
                when {
                    hour >= 23 || hour < 6 -> { mood = CatEyes.SLEEPY; status = Personality.Say.WIDGET_SLEEPY }
                    sinceSave < 2 * 3_600_000L -> { mood = CatEyes.HAPPY; status = Personality.Say.WIDGET_HAPPY }
                    lastDay in 0 until today - 3 -> { mood = CatEyes.SQUINT; status = Personality.Say.WIDGET_BORED }
                    else -> { mood = CatEyes.IDLE; status = Personality.Say.WIDGET_AWAKE }
                }
            }

            // Backup nudge: only when the last-used card has saves the backup doesn't have, for a while.
            var nudge: String? = null
            val id = WidgetData.card(c)
            if (id != null) {
                val name = Cards.name(c, id) ?: "This card"
                val saved = Cards.lastSaved(c, id)
                val backup = Cards.lastBackup(c, id)
                val day = 86_400_000L
                val now = System.currentTimeMillis()
                if (backup == 0L && saved != 0L && saves >= 3) nudge = Personality.Say.WIDGET_NO_BACKUP.format(name)
                else if (backup != 0L && saved > backup && now - backup >= 7 * day) {
                    nudge = Personality.Say.WIDGET_BACKUP_OLD.format(name, ((now - backup) / day).toInt())
                }
            }
            return Lines(title, status, statLine, nudge, mood)
        }

        private fun draw(c: Context, m: AppWidgetManager, id: Int) {
            C.apply(c.getSharedPreferences("app", Context.MODE_PRIVATE).getInt("theme", 0))
            val o = m.getAppWidgetOptions(id)
            val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceIn(110, 600)
            val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110).coerceIn(50, 400)
            val d = c.resources.displayMetrics.density
            val w = (wDp * d).toInt()
            val h = (hDp * d).toInt()
            val l = lines(c)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)

            // card
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.SURFACE }
            val r = Personality.CORNER_CARD * d
            val box = RectF(0f, 0f, w.toFloat(), h.toFloat())
            cv.drawRoundRect(box, r, r, bg)
            bg.style = Paint.Style.STROKE
            bg.strokeWidth = d
            bg.color = C.HAIRLINE
            box.inset(d / 2, d / 2)
            cv.drawRoundRect(box, r, r, bg)
            if (C.festive) {
                // a light dusting of snow
                val sp = Paint(Paint.ANTI_ALIAS_FLAG)
                val rr = java.util.Random(id.toLong())
                repeat(22) {
                    sp.color = C.alpha(android.graphics.Color.WHITE, 0.25f + rr.nextFloat() * 0.35f)
                    cv.drawCircle(rr.nextFloat() * w, rr.nextFloat() * h, (1f + rr.nextFloat() * 1.6f) * d, sp)
                }
            }
            if (C.plaid) {
                // stars streaking past
                val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeWidth = d }
                val rr = java.util.Random(id.toLong() + 1987)
                repeat(22) {
                    val a = rr.nextFloat() * 6.2832f; val r1 = 0.2f + rr.nextFloat() * 0.6f
                    val cx = w / 2f; val cy = h / 2f; val reach = maxOf(w, h) * 0.6f
                    sp.color = C.alpha(C.TEXT, 0.15f + rr.nextFloat() * 0.35f)
                    cv.drawLine(cx + Math.cos(a.toDouble()).toFloat() * reach * r1 * 0.85f, cy + Math.sin(a.toDouble()).toFloat() * reach * r1 * 0.85f,
                        cx + Math.cos(a.toDouble()).toFloat() * reach * r1, cy + Math.sin(a.toDouble()).toFloat() * reach * r1, sp)
                }
            }
            if (C.liminal) {
                // mono-yellow wallpaper
                val sp = Paint(Paint.ANTI_ALIAS_FLAG)
                sp.shader = android.graphics.BitmapShader(Liminal.wallpaper(d), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
                cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, sp)
            }
            if (C.aero) {
                // a little sky under glass: the gradient, a gloss over the top and a few bubbles
                val sp = Paint(Paint.ANTI_ALIAS_FLAG)
                sp.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), Aero.SKY, null, android.graphics.Shader.TileMode.CLAMP)
                cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, sp)
                sp.shader = android.graphics.LinearGradient(0f, 0f, 0f, h * 0.45f, C.alpha(android.graphics.Color.WHITE, 0.6f), C.alpha(android.graphics.Color.WHITE, 0.05f), android.graphics.Shader.TileMode.CLAMP)
                cv.drawRoundRect(RectF(d, d, w - d, h * 0.45f), r, r, sp)
                val rr = java.util.Random(id.toLong() + 2007)
                repeat(6) { Aero.bubble(cv, rr.nextFloat() * w, rr.nextFloat() * h, (4f + rr.nextFloat() * 10f) * d) }
            }
            if (C.cosmic) {
                // a scatter of stars, a few in the colour the cat's eyes are right now
                val sp = Paint(Paint.ANTI_ALIAS_FLAG)
                val rr = java.util.Random(id.toLong() + 1973)
                repeat(30) { k ->
                    sp.color = C.alpha(if (k % 7 == 0) spectrumColor(k * 40f) else C.TEXT, 0.2f + rr.nextFloat() * 0.45f)
                    cv.drawCircle(rr.nextFloat() * w, rr.nextFloat() * h, (0.5f + rr.nextFloat() * 1.1f) * d, sp)
                }
            }

            // cat eyes on the left (or on top when the widget is tall and narrow)
            val wide = w >= h * 1.4f
            val pad = 14 * d
            val eyesW = if (wide) minOf(h * 1.0f, w * 0.3f) else w - 2 * pad
            val eyesH = if (wide) h - 2 * pad else h * 0.42f
            val eyes = CatEyes(c, C.AMBER)
            eyes.mood = l.mood
            eyes.measure(
                View.MeasureSpec.makeMeasureSpec(eyesW.toInt(), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(eyesH.toInt(), View.MeasureSpec.EXACTLY)
            )
            eyes.layout(0, 0, eyesW.toInt(), eyesH.toInt())
            cv.save()
            cv.translate(pad * 0.5f, pad)
            eyes.draw(cv)
            cv.restore()

            // text
            val x = if (wide) pad * 0.5f + eyesW + 6 * d else pad
            val textW = w - x - pad
            var y = if (wide) pad else pad + eyesH + 6 * d
            fun line(t: String, size: Float, color: Int, face: Typeface, gap: Float) {
                if (y > h - pad * 0.6f) return
                val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size * d; this.color = color; typeface = face }
                val s = TextUtils.ellipsize(t, p, textW, TextUtils.TruncateAt.END).toString()
                y += -p.ascent()
                cv.drawText(s, x, y, p)
                y += p.descent() + gap * d
            }
            line(l.title, 17f, C.TEXT, HEAD, 2f)
            line(l.status, 13f, C.SUBTEXT, TAG_FONT, 8f)
            line(l.stats, 11f, C.TEXT_MUTED, TAG_FONT, 4f)
            if (l.nudge != null) line(l.nudge, 11f, C.GEM, TAG_FONT, 0f)
            if (C.paper) {
                // Paper grain over the whole widget
                val g = Paint().apply { shader = android.graphics.BitmapShader(EInk.grainBitmap(), android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT) }
                cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, g)
            }

            val rv = RemoteViews(c.packageName, R.layout.widget_cat)
            rv.setImageViewBitmap(R.id.widget_img, bmp)
            rv.setContentDescription(R.id.widget_img, listOfNotNull(l.title, l.status, l.stats, l.nudge).joinToString(". "))
            val open = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            rv.setOnClickPendingIntent(
                R.id.widget_img,
                PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
            m.updateAppWidget(id, rv)
        }
    }
}
