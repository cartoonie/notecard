package dev.ethan.notecard

import android.content.Context
import java.security.MessageDigest

/**
 * Things the phone remembers about each card: a name, when it was last saved and backed up,
 * and whether you said "not now" to fingerprint unlock for it. Never any note text.
 *
 * A card is recognised by a short hash of its NFC chip id.
 */
object Cards {
    private const val PREF = "cards"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** Stable id for a card, from its chip id. Null if the phone didn't report one. */
    fun idOf(uid: ByteArray?): String? {
        if (uid == null || uid.isEmpty()) return null
        val h = MessageDigest.getInstance("SHA-256").digest(byteArrayOf(0x4e, 0x43) + uid) // "NC" + uid
        return h.take(8).joinToString("") { "%02x".format(it) }
    }

    fun name(c: Context, id: String?): String? =
        if (id == null) null else prefs(c).getString("name_$id", null)?.takeIf { it.isNotBlank() }

    fun setName(c: Context, id: String, name: String) {
        val n = name.trim().take(32)
        prefs(c).edit().apply { if (n.isEmpty()) remove("name_$id") else putString("name_$id", n) }.apply()
    }

    fun markSaved(c: Context, id: String) { prefs(c).edit().putLong("saved_$id", System.currentTimeMillis()).apply() }
    fun markBackup(c: Context, id: String) { prefs(c).edit().putLong("backup_$id", System.currentTimeMillis()).apply() }
    fun lastSaved(c: Context, id: String?): Long = if (id == null) 0L else prefs(c).getLong("saved_$id", 0L)
    fun lastBackup(c: Context, id: String?): Long = if (id == null) 0L else prefs(c).getLong("backup_$id", 0L)

    /** Card [backup] holds a backup of card [main]; only such cards are overwritten by later backups. */
    fun setBackupOf(c: Context, backup: String, main: String) { prefs(c).edit().putString("bk_$backup", main).apply() }
    fun isBackupOf(c: Context, backup: String?, main: String?) =
        backup != null && main != null && prefs(c).getString("bk_$backup", null) == main

    fun fpDeclined(c: Context, id: String?) = id != null && prefs(c).getBoolean("fpno_$id", false)
    fun setFpDeclined(c: Context, id: String, v: Boolean) { prefs(c).edit().putBoolean("fpno_$id", v).apply() }

    /** A wiped card starts over. */
    fun forget(c: Context, id: String) {
        prefs(c).edit().remove("name_$id").remove("saved_$id").remove("backup_$id").remove("fpno_$id").remove("bk_$id").apply()
    }
}

/** One achievement. The words live in Personality.ACHIEVEMENTS. */
class Ach(
    val key: String,
    val title: String,
    val desc: String,
    private val pop: String? = null,
    private val ritual: String? = null,
    private val festive: String? = null,
    private val glam: String? = null,
    private val cosmic: String? = null,
    private val aero: String? = null,
    private val liminal: String? = null,
    private val plaid: String? = null,
    private val term: String? = null,
    private val mmo: String? = null,
    private val dig: String? = null,
    private val dual: String? = null,
    private val vintage: String? = null,
    private val funnies: String? = null,
    private val kawaii: String? = null,
    private val other: String? = null,
    private val lab: String? = null,
    private val drop: String? = null,
    private val poly: String? = null,
    private val meta: String? = null
) {
    /** The title to show: Merseybeat, Worship, Christmas, Disco, Occasionally and Shine On swap in their own when there is one. */
    val shown: String get() = Looks.cur?.titles?.get(key) ?: when {
        C.pop && pop != null -> pop
        C.ritual && ritual != null -> ritual
        C.festive && festive != null -> festive
        C.glam && glam != null -> glam
        C.cosmic && cosmic != null -> cosmic
        C.aero && aero != null -> aero
        C.liminal && liminal != null -> liminal
        C.plaid && plaid != null -> plaid
        C.term && term != null -> term
        C.mmo && mmo != null -> mmo
        C.dig && dig != null -> dig
        C.dual && dual != null -> dual
        C.vintage && vintage != null -> vintage
        C.funnies && funnies != null -> funnies
        C.kawaii && kawaii != null -> kawaii
        C.other && other != null -> other
        C.lab && lab != null -> lab
        C.drop && drop != null -> drop
        C.poly && poly != null -> poly
        C.meta && meta != null -> meta
        else -> title
    }
}

/** Which achievements are unlocked, plus the small counters some of them need. Stored on the phone. */
object Achievements {
    private const val PREF = "achievements"
    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun has(c: Context, key: String) = prefs(c).getBoolean("a_$key", false)
    fun unlockedCount(c: Context) = Personality.ACHIEVEMENTS.count { has(c, it.key) }

    /** Returns the achievement if this call unlocked it, or null if it was already unlocked. */
    fun unlock(c: Context, key: String): Ach? {
        if (has(c, key)) return null
        val a = Personality.ACHIEVEMENTS.firstOrNull { it.key == key } ?: return null
        prefs(c).edit().putBoolean("a_$key", true).apply()
        return a
    }

    /** Adds 1 to a counter and returns the new value. */
    fun bump(c: Context, counter: String): Int {
        val n = prefs(c).getInt("n_$counter", 0) + 1
        prefs(c).edit().putInt("n_$counter", n).apply()
        return n
    }

    /** A counter's current value. */
    fun count(c: Context, counter: String): Int = prefs(c).getInt("n_$counter", 0)

    fun reset(c: Context, counter: String) { prefs(c).edit().putInt("n_$counter", 0).apply() }

    /** Remembers which themes were tried; returns how many different ones. */
    fun triedTheme(c: Context, i: Int): Int {
        val s = prefs(c).getStringSet("themes", emptySet())!!.toMutableSet()
        s.add(i.toString())
        prefs(c).edit().putStringSet("themes", s).apply()
        return s.size
    }
}
