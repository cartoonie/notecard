package dev.ethan.notecard

// Pure Kotlin (no Android imports) so it runs in JVM unit tests.

val TAG = Regex("(?<![\\w/])#([A-Za-z][\\w/-]*)")
val LINK = Regex("\\[\\[([^\\[\\]\\n]+)]]")

/** Plain web addresses. Not inside e-mail addresses or after a dot (the lookbehind). */
val URL = Regex(
    "(?i)(?<![@\\w.])(?:https?://[^\\s)]+|(?:[a-z0-9-]+\\.)+" +
        "(?:com|org|net|io|dev|app|co|edu|gov|me|tv|ly|gg|us|uk|ca|de|fm|xyz)\\b(?:/[^\\s)]*)?)"
)

/** A link behind text: [text](address). */
val EMBED = Regex("(?<!\\[)\\[([^\\[\\]\\n]+)]\\(([^)\\s]+)\\)")

private val HEX = Regex("[0-9A-Fa-f]{3}|[0-9A-Fa-f]{6}")
private val CALLOUT_HEAD = Regex("^\\[!([^\\]\\n]*)]\\s*")
private val CALLOUT_LINE = Regex("^>\\s*\\[!(\\w+)]\\s*")
private val HEADING = Regex("^#{1,6}\\s+")
private const val URL_TRIM = ".,;:!?"

/** "#fff" and "#a1b2c3" are colours, not tags. */
fun isHexColor(tag: String): Boolean = HEX.matches(tag)

private fun cap(s: String) = s.lowercase().replaceFirstChar { it.uppercase() }

fun titleOf(text: String): String {
    val first = text.lineSequence().firstOrNull().orEmpty().trim().trimStart('#', ' ', '>').trim()
    val m = CALLOUT_HEAD.find(first)
    val t = if (m != null) first.substring(m.range.last + 1).trim().ifBlank { cap(m.groupValues[1].trim()) } else first
    return t.ifBlank { "Untitled" }
}

fun linksOf(text: String): List<String> =
    LINK.findAll(text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.distinct().toList()

fun tagsOf(text: String): List<String> =
    TAG.findAll(text).map { it.groupValues[1] }.filter { !isHexColor(it) }.distinct().toList()

/** Tag matches in a line, skipping colours. */
fun tagRanges(line: String): List<IntRange> =
    TAG.findAll(line).filter { !isHexColor(it.groupValues[1]) }.map { it.range }.toList()

/** Web addresses in a line, with trailing punctuation (.,;:!?) trimmed off. */
fun findUrls(line: String): List<Pair<IntRange, String>> =
    URL.findAll(line).mapNotNull { m ->
        val v = m.value.trimEnd { it in URL_TRIM }
        if (v.isEmpty()) null else (m.range.first until m.range.first + v.length) to v
    }.toList()

/** One line of Markdown, flattened for previews and search snippets. */
fun stripMd(line: String): String {
    var s = line.trim()
    val call = CALLOUT_LINE.find(s)
    if (call != null) {
        val rest = s.substring(call.range.last + 1).trim()
        val type = cap(call.groupValues[1])
        s = if (rest.isEmpty()) type else "$type: $rest"
    } else if (s.startsWith(">")) {
        s = s.drop(1).trim()
    }
    s = s.replace(HEADING, "")
    s = when {
        s.startsWith("- [ ] ") -> "☐ " + s.drop(6)
        s.startsWith("- [x] ") || s.startsWith("- [X] ") -> "☑ " + s.drop(6)
        s.startsWith("- ") -> "• " + s.drop(2)
        else -> s
    }
    s = LINK.replace(s) { it.groupValues[1].trim() }
    s = EMBED.replace(s) { it.groupValues[1] }
    s = s.replace("**", "")
    return s.trim()
}

/** Up to [lines] non-empty lines after the title, Markdown stripped. */
fun previewOf(text: String, lines: Int = 2): String =
    text.split("\n").drop(1).map { stripMd(it) }.filter { it.isNotBlank() }.take(lines).joinToString("\n")

/** repeat: ' ' none, 'd' daily, 'w' weekly. reset = day number (epoch day) the checklist last reset. */
class Note(
    var text: String = "",
    var pinned: Boolean = false,
    var burn: Boolean = false,
    var repeat: Char = ' ',
    var reset: Int = 0
) {
    /** Created in this session and not saved yet. Never encoded on the card. */
    var isNew: Boolean = false

    val title: String get() = titleOf(text)
    val tags: List<String> get() = tagsOf(text)
}

/**
 * The card cat (optional "Card cat" plugin). It lives on the card: name, the day it was adopted and
 * the hour it last ate. It never dies; it just gets grumpy and then sulks if you forget it.
 */
class Pet(var name: String, var born: Int, var fedHour: Int) {
    /** 0 full, 1 content, 2 peckish, 3 hungry, 4 sulking. */
    fun hunger(nowHour: Int): Int = when ((nowHour - fedHour).coerceAtLeast(0)) {
        in 0..5 -> 0
        in 6..17 -> 1
        in 18..35 -> 2
        in 36..71 -> 3
        else -> 4
    }

    fun hoursSinceFed(nowHour: Int) = (nowHour - fedHour).coerceAtLeast(0)
    fun ageDays(today: Int) = (today - born).coerceAtLeast(0)
}

/**
 * What goes on the card: an optional config item (which card plugins are on) followed by the notes.
 * Each note may start with invisible flag characters: pinned, burn, and repeat+day.
 */
object Codec {
    private const val PIN = '\u0002'
    private const val CFG = '\u0003'
    private const val BURN = '\u0004'
    private const val REP = '\u0005'
    private const val PET = '\u0006'
    private const val FS = '\u001f'

    fun encodePet(p: Pet): String {
        val name = p.name.filter { it >= ' ' }.take(16)
        return PET + name + FS + p.born.toString(36) + FS + p.fedHour.toString(36)
    }

    private fun decodePet(s: String): Pet? {
        val parts = s.drop(1).split(FS)
        if (parts.size < 3) return null
        val born = parts[1].toIntOrNull(36) ?: return null
        val fed = parts[2].toIntOrNull(36) ?: return null
        return Pet(parts[0], born, fed)
    }

    fun encodeNote(n: Note): String {
        val sb = StringBuilder()
        if (n.pinned) sb.append(PIN)
        if (n.burn) sb.append(BURN)
        if (n.repeat != ' ') sb.append(REP).append(n.repeat).append(n.reset.toString(36).padStart(3, '0'))
        return sb.toString() + n.text
    }

    fun encode(notes: List<Note>, plugins: Set<Char>, pet: Pet? = null): List<String> {
        val out = mutableListOf<String>()
        if (plugins.isNotEmpty()) out.add(CFG + plugins.sorted().joinToString(""))
        if (pet != null) out.add(encodePet(pet))
        notes.forEach { out.add(encodeNote(it)) }
        return out
    }

    /** Fills [notes] and [plugins]; returns the card cat, if the card has one. */
    fun decode(items: List<String>, notes: MutableList<Note>, plugins: MutableSet<Char>): Pet? {
        notes.clear()
        plugins.clear()
        var pet: Pet? = null
        items.forEach { s ->
            if (s.startsWith(CFG)) {
                s.drop(1).forEach { plugins.add(it) }
            } else if (s.startsWith(PET)) {
                pet = decodePet(s)
            } else {
                var i = 0
                var pinned = false
                var burn = false
                var rep = ' '
                var reset = 0
                loop@ while (i < s.length) {
                    when (s[i]) {
                        PIN -> { pinned = true; i++ }
                        BURN -> { burn = true; i++ }
                        REP -> {
                            rep = if (i + 1 < s.length) s[i + 1] else ' '
                            reset = s.substring(minOf(i + 2, s.length), minOf(i + 5, s.length)).toIntOrNull(36) ?: 0
                            i += 5
                        }
                        else -> break@loop
                    }
                }
                notes.add(Note(s.substring(minOf(i, s.length)), pinned, burn, rep, reset))
            }
        }
        return pet
    }
}
