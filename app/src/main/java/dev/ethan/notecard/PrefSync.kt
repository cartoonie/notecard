package dev.ethan.notecard

import android.content.SharedPreferences

/**
 * The phone-side things NoteCard and NoteCard Home share (through the home bridge), so the
 * launcher's NoteCard page and the NoteCard app have one set of achievements, card names, stats,
 * the card cat, settings and theme-game progress.
 *
 * Never shared: saved passwords ("vault", each app keeps its own Keystore copy), friends (your
 * identity key can't leave NoteCard's keystore) and "not now" answers to fingerprint unlock.
 * Nothing here is ever note text: notes only live on cards.
 *
 * Values travel as short strings: "b:true", "i:3", "l:1733", "f:0.5", "s:text", "S:a␟b" (a set)
 * and "x:" (removed). Pure Kotlin apart from SharedPreferences, so encode, decode and diff are
 * unit tested.
 */
object PrefSync {
    val FILES = listOf("app", "stats", "cards", "achievements", "widget", "looks", "altar", "darkside", "funnies", "garden", "kawaii", "noclip")
    private const val SET_SEP = '\u001f'

    fun shared(file: String, key: String): Boolean = file in FILES && !(file == "cards" && key.startsWith("fpno_"))

    fun encode(v: Any?): String? = when (v) {
        is Boolean -> "b:$v"
        is Int -> "i:$v"
        is Long -> "l:$v"
        is Float -> "f:$v"
        is String -> "s:$v"
        is Set<*> -> "S:" + v.joinToString(SET_SEP.toString())
        else -> null
    }

    /** The decoded value (a Set<String> for sets), or null for a removal or anything unreadable. */
    fun decode(enc: String): Any? {
        if (enc.length < 2 || enc[1] != ':') return null
        val v = enc.substring(2)
        return when (enc[0]) {
            'b' -> v.toBooleanStrictOrNull()
            'i' -> v.toIntOrNull()
            'l' -> v.toLongOrNull()
            'f' -> v.toFloatOrNull()
            's' -> v
            'S' -> if (v.isEmpty()) emptySet<String>() else v.split(SET_SEP).toSet()
            else -> null
        }
    }

    /** Everything shareable in one prefs file, encoded. */
    fun snapshot(file: String, p: SharedPreferences): Map<String, String> =
        p.all.mapNotNull { (k, v) -> if (shared(file, k)) encode(v)?.let { k to it } else null }.toMap()

    /** What changed from [before] to [after]: new and changed values, and "x:" for removed keys. */
    fun diff(before: Map<String, String>, after: Map<String, String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((k, v) in after) if (before[k] != v) out[k] = v
        for (k in before.keys) if (k !in after) out[k] = "x:"
        return out
    }

    /** Applies encoded changes (from [diff] or a full snapshot) to a prefs editor. */
    fun apply(file: String, e: SharedPreferences.Editor, changes: Map<String, String>) {
        for ((k, enc) in changes) {
            if (!shared(file, k)) continue
            if (enc.startsWith("x:")) { e.remove(k); continue }
            @Suppress("UNCHECKED_CAST")
            when (val v = decode(enc)) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Float -> e.putFloat(k, v)
                is String -> e.putString(k, v)
                is Set<*> -> e.putStringSet(k, v as Set<String>)
            }
        }
    }
}
