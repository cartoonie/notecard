package dev.ethan.notecard

import java.security.SecureRandom

/** Small pure helpers for the app-side plugins and the editor. No Android imports (unit tested). */
object Features {
    /** Question :: Answer lines. Burn-after-reading notes are skipped so they can't be read this way. */
    fun cards(notes: List<Note>): List<Pair<String, String>> =
        notes.filter { !it.burn }.flatMap { n ->
            n.text.lines().mapNotNull { l ->
                val i = l.indexOf(" :: ")
                if (i > 0) l.substring(0, i).trim() to l.substring(i + 4).trim() else null
            }
        }

    fun words(t: String): Int = t.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    fun readMinutes(w: Int): Int = maxOf(1, (w + 199) / 200)

    private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
    private const val SYMBOLS = "!@#\$%^&*-_"

    fun password(len: Int = 16, symbols: Boolean = true): String {
        val set = if (symbols) LETTERS + SYMBOLS else LETTERS
        val r = SecureRandom()
        while (true) {
            val p = (1..len).map { set[r.nextInt(set.length)] }.joinToString("")
            val ok = p.any { it.isDigit() } && p.any { it.isUpperCase() } && p.any { it.isLowerCase() } &&
                (!symbols || p.any { it in SYMBOLS })
            if (ok) return p
        }
    }

    /** Password strength from length plus character variety: 0 weak, 1 OK, 2 strong. */
    fun strength(pw: String): Int {
        if (pw.length < 8) return 0
        var classes = 0
        if (pw.any { it.isLowerCase() }) classes++
        if (pw.any { it.isUpperCase() }) classes++
        if (pw.any { it.isDigit() }) classes++
        if (pw.any { !it.isLetterOrDigit() }) classes++
        val words = pw.split(Regex("[\\s._-]+")).count { it.length >= 3 }
        return when {
            pw.length >= 16 && (classes >= 2 || words >= 3) -> 2
            pw.length >= 12 && classes >= 3 -> 2
            pw.length >= 10 && classes >= 2 -> 1
            classes >= 3 -> 1
            else -> 0
        }
    }

    /** Words that still fit: free bytes x compression ratio / 6, rounded down to the nearest 10. */
    fun wordsLeft(free: Int, raw: Int, compressed: Int): Int {
        if (free <= 0) return 0
        val ratio = if (raw < 40 || compressed <= 0) 2.0 else raw.toDouble() / compressed
        return (free * ratio / 6).toInt() / 10 * 10
    }

    private val UNTICK = Regex("(?m)^- \\[[xX]] ")
    fun untick(t: String): String = UNTICK.replace(t, "- [ ] ")

    private val LIST = Regex("(\\s*)(- \\[[ xX]] |- |> )(.*)")

    /**
     * Given the line the cursor was on BEFORE Enter, returns the prefix for the new line, or null.
     * An empty string means "the list ends here": remove the empty prefix and insert nothing.
     */
    fun continuePrefix(line: String): String? {
        val m = LIST.matchEntire(line) ?: return null
        val indent = m.groupValues[1]
        val mark = m.groupValues[2]
        if (m.groupValues[3].isBlank()) return ""
        return indent + if (mark.startsWith("- [")) "- [ ] " else mark
    }

    private val MARKS = listOf("- [ ] ", "- [x] ", "- [X] ", "### ", "## ", "# ", "- ", "> ")

    /** Start and end (exclusive) of a line-start marker like "- [ ] " or "## ", after any indent; null if none. */
    fun markRange(line: String): IntRange? {
        val indent = line.length - line.trimStart(' ').length
        val rest = line.substring(indent)
        val mk = MARKS.firstOrNull { rest.startsWith(it) } ?: return null
        return indent until indent + mk.length
    }

    class Col(val title: String, val head: Int, val items: MutableList<Int>)

    fun cols(lines: List<String>): List<Col> {
        val out = mutableListOf<Col>()
        lines.forEachIndexed { i, l ->
            if (l.startsWith("## ")) out.add(Col(l.drop(3).trim(), i, mutableListOf()))
            else if (out.isNotEmpty() && l.startsWith("- ")) out.last().items.add(i)
        }
        return out
    }

    /** Moves the item on line [lineIdx] to the end of column [to]; ticks it in the last column. */
    fun move(text: String, lineIdx: Int, to: Int): String {
        val lines = text.split("\n").toMutableList()
        if (lineIdx !in lines.indices) return text
        var line = lines.removeAt(lineIdx)
        val cols = cols(lines)
        if (to !in cols.indices) return text
        val last = to == cols.lastIndex
        if (last && line.startsWith("- [ ] ")) line = "- [x] " + line.drop(6)
        if (!last && (line.startsWith("- [x] ") || line.startsWith("- [X] "))) line = "- [ ] " + line.drop(6)
        val c = cols[to]
        lines.add((c.items.maxOrNull() ?: c.head) + 1, line)
        return lines.joinToString("\n")
    }

    /** Adds a new item at the end of column [col]. */
    fun addItem(text: String, col: Int, label: String): String {
        val lines = text.split("\n").toMutableList()
        val cols = cols(lines)
        if (col !in cols.indices) return text
        val c = cols[col]
        val box = if (col == cols.lastIndex) "- [x] " else "- [ ] "
        lines.add((c.items.maxOrNull() ?: c.head) + 1, box + label.trim())
        return lines.joinToString("\n")
    }
}
