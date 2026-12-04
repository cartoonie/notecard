package dev.ethan.notecard

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import java.time.LocalDate

/**
 * NoteCard's home bridge: lets NoteCard Home (the launcher) wear the same theme and show your
 * stats and card cat. Only apps signed with NoteCard's own key can use it (a signature permission),
 * and it never shares anything from a card's notes.
 *
 *   content://dev.ethan.notecard.bridge/theme     read: the theme number. update: change it.
 *   content://dev.ethan.notecard.bridge/summary   read: streak, saves, achievements, the card cat,
 *                                                  the last card's name, who left a friend's note.
 *   content://dev.ethan.notecard.bridge/prefs/NAME read: the shared settings in one prefs file
 *                                                  (see PrefSync). update: apply changes made in
 *                                                  the launcher, so both apps keep one set of
 *                                                  achievements, card names, stats and the card cat.
 *
 * Without the launcher installed nothing ever asks, and NoteCard works exactly as before.
 */
class HomeBridge : ContentProvider() {
    private var watcher: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onCreate(): Boolean {
        val c = context ?: return false
        // Tell the launcher when the theme changes, so it can follow straight away.
        val w = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "theme") c.contentResolver.notifyChange(THEME, null)
        }
        c.getSharedPreferences("app", Context.MODE_PRIVATE).registerOnSharedPreferenceChangeListener(w)
        watcher = w
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        val c = context ?: return null
        return when (MATCH.match(uri)) {
            M_THEME -> MatrixCursor(arrayOf("theme")).apply { addRow(arrayOf<Any>(theme(c))) }
            M_SUMMARY -> summary(c)
            M_PREFS -> {
                val file = uri.lastPathSegment ?: return null
                if (file !in PrefSync.FILES) return null
                MatrixCursor(arrayOf("key", "value")).apply {
                    for ((k, v) in PrefSync.snapshot(file, c.getSharedPreferences(file, Context.MODE_PRIVATE))) addRow(arrayOf<Any>(k, v))
                }
            }
            else -> null
        }
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int {
        val c = context ?: return 0
        if (MATCH.match(uri) == M_PREFS) {
            val file = uri.lastPathSegment ?: return 0
            if (file !in PrefSync.FILES || values == null) return 0
            val changes = values.keySet().mapNotNull { k -> values.getAsString(k)?.let { k to it } }.toMap()
            val e = c.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
            PrefSync.apply(file, e, changes)
            e.apply()
            CatWidget.refresh(c)
            return changes.size
        }
        if (MATCH.match(uri) != M_THEME) return 0
        val i = values?.getAsInteger("theme") ?: return 0
        if (i !in C.THEMES.indices) return 0
        c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putInt("theme", i).apply()
        Achievements.triedTheme(c, i)
        CatWidget.refresh(c)
        return 1
    }

    private fun theme(c: Context) = c.getSharedPreferences("app", Context.MODE_PRIVATE).getInt("theme", 0).coerceIn(0, C.THEMES.lastIndex)

    private fun summary(c: Context): Cursor {
        val today = LocalDate.now().toEpochDay()
        val stats = c.getSharedPreferences("stats", Context.MODE_PRIVATE)
        val streak = if (stats.getLong("last", -1L) >= today - 1) stats.getInt("streak", 0) else 0
        val pet = WidgetData.pet(c)
        val card = WidgetData.card(c)
        val cols = arrayOf("streak", "saves", "achievements", "achievements_total", "pet_name", "pet_born", "pet_fed",
            "card_name", "mail_from", "last_save", "friends")
        return MatrixCursor(cols).apply {
            addRow(arrayOf<Any?>(
                streak, stats.getInt("saves", 0),
                Achievements.unlockedCount(c), Personality.ACHIEVEMENTS.size,
                pet?.name, pet?.born, pet?.fedHour,
                Cards.name(c, card), WidgetData.mailFrom(c), WidgetData.lastSave(c),
                if (Friends.on(c)) Friends.list(c).size else -1
            ))
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "dev.ethan.notecard.bridge"
        val THEME: Uri = Uri.parse("content://$AUTHORITY/theme")
        private const val M_THEME = 1
        private const val M_SUMMARY = 2
        private const val M_PREFS = 3
        private val MATCH = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "theme", M_THEME)
            addURI(AUTHORITY, "summary", M_SUMMARY)
            addURI(AUTHORITY, "prefs/*", M_PREFS)
        }
    }
}
