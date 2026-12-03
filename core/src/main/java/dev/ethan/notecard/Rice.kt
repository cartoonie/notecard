package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView

/*
 * Riced: NoteCard dressed as a tiling desktop someone spent a weekend on. A soft pastel-on-dark
 * palette, windows with gradient borders and gaps, a status bar with workspaces, a fastfetch
 * screen, and a working (pretend) shell. The shell runs entirely in memory: nothing it prints is
 * ever written anywhere.
 */
object Rice {
    val MAUVE = Color.parseColor("#cba6f7")
    val BLUE = Color.parseColor("#89b4fa")
    val GREEN = Color.parseColor("#a6e3a1")
    val PEACH = Color.parseColor("#fab387")
    val RED = Color.parseColor("#f38ba8")
    val YELLOW = Color.parseColor("#f9e2af")
    val TEAL = Color.parseColor("#94e2d5")
    val PINK = Color.parseColor("#f5c2e7")

    /** Panels become windows: rounded, with the active-window gradient border. */
    fun frame(ctx: Context, color: Int, rDp: Int): Drawable? {
        if (color != C.SURFACE) return null
        val d = ctx.resources.displayMetrics.density
        return Frame(color, maxOf(rDp, 5) * 2f * d, d)
    }

    class Frame(private val fill: Int, private val r: Float, private val d: Float) : Drawable() {
        private val f = Paint(Paint.ANTI_ALIAS_FLAG)
        private val e = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val box = RectF()
        override fun onBoundsChange(b: Rect) {
            super.onBoundsChange(b)
            f.color = C.alpha(fill, 0.92f)
            e.strokeWidth = 2 * d
            e.shader = LinearGradient(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), MAUVE, BLUE, Shader.TileMode.CLAMP)
        }
        override fun draw(canvas: Canvas) {
            box.set(bounds)
            canvas.drawRoundRect(box, r, r, f)
            box.inset(d, d)
            canvas.drawRoundRect(box, r - d, r - d, e)
        }
        override fun setAlpha(alpha: Int) { f.alpha = alpha; e.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { f.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
        override fun getOutline(outline: Outline) { outline.setRoundRect(bounds, r) }
    }

    /** The wallpaper: the dark base with two soft glows, like a blurred gradient wallpaper. */
    class Wall : Drawable() {
        private val p = Paint()
        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawColor(C.BG)
            p.shader = RadialGradient(b.width() * 0.1f, b.height() * 0.15f, b.width() * 0.9f, C.alpha(MAUVE, 0.16f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawRect(b, p)
            p.shader = RadialGradient(b.width() * 0.95f, b.height() * 0.85f, b.width() * 0.9f, C.alpha(BLUE, 0.14f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawRect(b, p)
        }
        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }

    /** An ASCII cat, drawn by us. */
    val CAT = listOf(
        "  /\\_____/\\  ",
        " /  o   o  \\ ",
        "( ==  ^  == )",
        " )         ( ",
        "(           )",
        " ( (  ) (  ) ",
        "(__(__)_(__)_)"
    )

    /** A bar like [█████░░░░░] for the storage meter. */
    fun bar(frac: Float, cells: Int = 20): String {
        val n = Math.round(frac.coerceIn(0f, 1f) * cells)
        return "[" + "█".repeat(n) + "░".repeat(cells - n) + "]"
    }
}

/** The shell's scrollback and history: in memory only, and cleared when you leave it. */
object Shell {
    val out = SpannableStringBuilder()
    val history = ArrayList<String>()

    fun print(s: CharSequence, color: Int = C.TEXT) {
        val start = out.length
        out.append(s).append('\n')
        out.setSpan(ForegroundColorSpan(color), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // keep the last ~300 lines
        var lines = 0
        for (i in out.indices.reversed()) if (out[i] == '\n' && ++lines > 300) { out.delete(0, i + 1); break }
    }

    fun clear() { out.clear(); out.clearSpans(); history.clear() }
}

/** The status bar at the top of every tab: workspaces (the tabs), the time and the card. */
internal fun MainActivity.waybar(): View {
    val r = row()
    r.background = flat(C.MANTLE, 8, C.alpha(Rice.MAUVE, 0.4f), 1)
    r.setPadding(dp(6), dp(4), dp(10), dp(4))
    val tabsList = MainActivity.Tab.values()
    tabsList.forEachIndexed { i, t ->
        val on = tab == t
        val w = TextView(this).apply {
            text = "${i + 1}"
            textSize = 12f
            typeface = MONO_BOLD
            gravity = Gravity.CENTER
            setTextColor(if (on) C.CRUST else C.SUBTEXT)
            background = if (on) flat(Rice.MAUVE, 6) else null
            asButton("Workspace ${i + 1}: ${t.name.lowercase()}")
            onTap { if (tab != t) { tab = t; render() } }
        }
        r.addView(w, lin(dp(26), dp(22)).apply { setMargins(0, 0, dp(4), 0) })
    }
    r.addView(View(this), lin(0, 1, 1f))
    val used = if (cardState == 3) " ${(usedBytes() * 100 / maxOf(1, maxSize)).coerceAtMost(999)}%" else " --"
    r.addView(TextView(this).apply {
        textSize = 12f
        typeface = MONO_BOLD
        setTextColor(Rice.GREEN)
        text = "card$used"
    }, lin(-2, -2).apply { setMargins(0, 0, dp(12), 0) })
    r.addView(TextView(this).apply {
        text = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        textSize = 12f
        typeface = MONO_BOLD
        setTextColor(Rice.BLUE)
    })
    return r
}

/** The fetch screen: the ASCII cat and a few facts, with the colour blocks underneath. */
internal fun MainActivity.fastfetch(): View {
    val b = card()
    val r = row(center = false)
    r.addView(TextView(this).apply {
        text = Rice.CAT.joinToString("\n")
        typeface = Typeface.MONOSPACE
        textSize = 11f
        setTextColor(Rice.MAUVE)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }, lin(-2, -2).apply { setMargins(0, 0, dp(12), 0) })
    val info = TextView(this).apply {
        text = fetchLines().let { lines ->
            val sb = SpannableStringBuilder()
            lines.forEach { (k, v) ->
                val s = sb.length
                sb.append(k)
                sb.setSpan(ForegroundColorSpan(Rice.BLUE), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.append(v).append('\n')
            }
            sb
        }
        typeface = Typeface.MONOSPACE
        textSize = 11f
        setTextColor(C.TEXT)
    }
    r.addView(info, lin(0, -2, 1f))
    b.addView(r)
    val blocks = row()
    for (c in listOf(Color.parseColor("#45475a"), Rice.RED, Rice.GREEN, Rice.YELLOW, Rice.BLUE, Rice.PINK, Rice.TEAL, Color.parseColor("#bac2de")))
        blocks.addView(View(this).apply { setBackgroundColor(c) }, lin(dp(18), dp(10)).apply { setMargins(0, 0, dp(2), 0) })
    b.addView(blocks, lpm(8, 0))
    b.asButton("System info. Open the terminal")
    b.onTap { openTerminal() }
    return b
}

private fun MainActivity.fetchLines(): List<Pair<String, String>> {
    val st = getSharedPreferences("stats", Context.MODE_PRIVATE)
    val cardName = cardId?.let { Cards.name(this, it) } ?: if (cardState == 0) "none" else Personality.Say.UNNAMED_CARD
    return listOf(
        "user" to "@notecard",
        "os: " to "NoteCard $versionName",
        "wm: " to "tiling (it's riced)",
        "card: " to cardName,
        "notes: " to if (cardState == 3) "${notes.size}" else "locked",
        "saves: " to "${st.getInt("saves", 0)}",
        "uptime: " to "${st.getInt("streak", 0)} day streak",
        "trophies: " to "${Achievements.unlockedCount(this)}/${Personality.ACHIEVEMENTS.size}"
    )
}

internal fun MainActivity.openTerminal() {
    screen = MainActivity.Screen.TERM
    if (Shell.out.isEmpty()) {
        Shell.print("NoteCard shell. Type help to see what it can do.", C.SUBTEXT)
        Shell.print("Everything here stays in memory and is gone when you leave.", C.TEXT_MUTED)
    }
    render()
    achieve("shell")
}

internal fun MainActivity.leaveTerminal() {
    Shell.clear()
    hideKeyboard()
    screen = MainActivity.Screen.TAB
    render()
}

internal fun MainActivity.terminalScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveTerminal() })
    head.addView(screenTitle("terminal").apply { textSize = 22f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 8))
    val win = card(pad = 12)
    val out = TextView(this).apply {
        text = Shell.out
        typeface = Typeface.MONOSPACE
        textSize = 12.5f
        setTextColor(C.TEXT)
        setTextIsSelectable(false)
    }
    val scroll = ScrollView(this).apply { addView(out); isVerticalScrollBarEnabled = false }
    win.addView(scroll, lin(-1, dp(360)))
    val inRow = row()
    inRow.addView(TextView(this).apply { text = "❯ "; typeface = MONO_BOLD; textSize = 14f; setTextColor(Rice.GREEN) })
    val input = EditText(this).apply {
        typeface = Typeface.MONOSPACE
        textSize = 14f
        setTextColor(C.TEXT)
        setHintTextColor(C.TEXT_MUTED)
        hint = "help"
        background = null
        setPadding(0, dp(8), 0, dp(8))
        maxLines = 1
        isSingleLine = true
        privateInput()
        imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    }
    inRow.addView(input, lin(0, -2, 1f))
    win.addView(inRow, lpm(6, 0))
    content.addView(win, lpm(0, 12))
    fun refresh() { out.text = Shell.out; scroll.post { scroll.fullScroll(View.FOCUS_DOWN) } }
    fun go() {
        val cmd = input.text.toString().trim()
        input.setText("")
        if (cmd.isEmpty()) return
        Shell.history.add(cmd)
        Shell.print("❯ $cmd", Rice.GREEN)
        if (runCommand(cmd)) refresh()
    }
    input.setOnEditorActionListener { _, id, ev ->
        if (id == EditorInfo.IME_ACTION_SEND || id == EditorInfo.IME_ACTION_DONE || (ev != null && ev.keyCode == KeyEvent.KEYCODE_ENTER && ev.action == KeyEvent.ACTION_DOWN)) { go(); true } else false
    }
    val keys = listOf("help", "ls", "fastfetch", "sudo pet cat", "pacman -S treats", "clear")
    content.addView(chipRow(keys.map { k -> chip(k) { input.setText(k); go() } }), lpm(0, 8))
    content.addView(caption(Personality.Say.SHELL_NOTE), lpm(0, 12))
    refresh()
    input.requestFocus()
}

/** Runs one command. Returns false when the screen changed (so there's nothing left to refresh). */
private fun MainActivity.runCommand(line: String): Boolean {
    val parts = line.split(Regex("\\s+"))
    val cmd = parts[0].lowercase()
    val arg = line.substringAfter(' ', "").trim()
    val p = { s: String -> Shell.print(s) }
    val dim = { s: String -> Shell.print(s, C.TEXT_MUTED) }
    when (cmd) {
        "help", "man" -> {
            dim("ls · cat <note> · grep <text> · wc · fastfetch · whoami · uptime · date")
            dim("echo · pet · catsay <text> · fortune · sudo <…> · pacman -S <pkg> · yay")
            dim("theme [name] · ping · history · clear · exit")
        }
        "ls" -> if (cardState != 3) dim("ls: no card open") else if (notes.isEmpty()) dim("(empty)") else
            notes.forEachIndexed { i, n -> Shell.print("${i + 1}  ${if (isBurn(n)) "[burn]" else n.title}", if (n.pinned) Rice.YELLOW else C.TEXT) }
        "cat" -> {
            if (cardState != 3) { dim("cat: no card open"); return true }
            val n = arg.toIntOrNull()?.let { notes.getOrNull(it - 1) } ?: notes.firstOrNull { !isBurn(it) && it.title.equals(arg, true) }
                ?: notes.firstOrNull { !isBurn(it) && it.title.contains(arg, true) && arg.isNotEmpty() }
            when {
                arg.isEmpty() -> dim("usage: cat <note number or title>")
                n == null -> dim("cat: $arg: no such note")
                isBurn(n) -> Shell.print("cat: permission denied (burn after reading)", Rice.RED)
                else -> n.text.lines().take(60).forEach { p(it) }
            }
        }
        "grep" -> {
            if (cardState != 3) { dim("grep: no card open"); return true }
            val hits = notes.filter { !isBurn(it) && arg.isNotEmpty() && it.text.contains(arg, true) }
            if (hits.isEmpty()) dim("(no matches)") else hits.forEach { Shell.print(it.title, Rice.PEACH) }
        }
        "wc" -> if (cardState != 3) dim("wc: no card open") else
            p("${notes.size} notes · ${notes.filter { !isBurn(it) }.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }} words · ${usedBytes()} bytes")
        "fastfetch", "neofetch" -> {
            Rice.CAT.zip(fetchLines() + listOf("" to "")).forEach { (a, kv) -> Shell.print(a.padEnd(15) + kv.first + kv.second, Rice.MAUVE) }
            achieve("rice_show")
        }
        "whoami" -> p("you (and the cat)")
        "uptime" -> p("up ${getSharedPreferences("stats", Context.MODE_PRIVATE).getInt("streak", 0)} days in a row")
        "date" -> p(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("EEE MMM d HH:mm:ss yyyy")))
        "echo" -> p(arg)
        "pet", "meow" -> { p("purrrrr… (=^･ω･^=)"); petted() }
        "catsay", "cowsay" -> {
            val t = arg.ifEmpty { "meow" }.take(30)
            p(" " + "_".repeat(t.length + 2)); p("< $t >"); p(" " + "-".repeat(t.length + 2))
            p("    \\   /\\_/\\"); p("     \\ ( o.o )"); p("        > ^ <")
        }
        "fortune" -> p(listOf(
            "Back up your card. Future you says thanks.", "A cat in the hand is worth two in the AUR.",
            "Your notes are only on the card. That's the point.", "Have you tried turning it off and on again?",
            "Today is a good day to edit your dotfiles.", "There's no place like ~.").random())
        "sudo" -> when {
            arg.isEmpty() -> dim("usage: sudo <command>")
            arg.startsWith("rm") -> Shell.print("nice try. the card is safe.", Rice.RED)
            arg.contains("sandwich") -> { p("okay."); achieve("sudo") }
            arg.contains("pet") -> { p("purrrrr… with root privileges"); petted(); achieve("sudo") }
            else -> { Shell.print("[sudo] password for user: ********", C.TEXT_MUTED); achieve("sudo"); return runCommand(arg) }
        }
        "pacman", "yay", "paru" -> {
            val pkg = parts.drop(1).firstOrNull { !it.startsWith("-") } ?: if (cmd == "pacman") "" else "notecard-git"
            if (pkg.isEmpty()) { dim("usage: pacman -S <package>"); return true }
            dim(":: Synchronizing package databases...")
            dim(" core is up to date")
            p("resolving dependencies... looking for conflicting packages...")
            p("Packages (1) $pkg-1.0-1")
            Shell.print("[####################] 100%  installed $pkg", Rice.GREEN)
            if (pkg.contains("treat") || pkg.contains("cat")) { p("the cat seems pleased."); petted() }
            achieve("pacman")
        }
        "theme" -> {
            if (arg.isEmpty()) {
                C.THEMES.forEachIndexed { i, t -> Shell.print("${i + 1}  ${t.name}", if (t.name == C.THEMES[prefs.getInt("theme", 0).coerceIn(0, C.THEMES.lastIndex)].name) Rice.GREEN else C.TEXT) }
                dim("theme <number or name> to switch")
            } else {
                val i = arg.toIntOrNull()?.minus(1) ?: C.THEMES.indexOfFirst { it.name.lowercase().contains(arg.lowercase()) }
                if (i !in C.THEMES.indices) dim("theme: no theme called $arg") else {
                    p("reloading… ${C.THEMES[i].name}")
                    achieve("hot_reload")
                    applyTheme(i)
                    return false
                }
            }
        }
        "ping" -> Shell.print("ping: no network. NoteCard never goes online.", Rice.PEACH)
        "history" -> Shell.history.forEachIndexed { i, h -> dim("${i + 1}  $h") }
        "clear" -> { Shell.out.clear(); Shell.out.clearSpans() }
        "exit", "logout" -> { leaveTerminal(); return false }
        "rm" -> Shell.print("rm: notes are deleted from the editor, not from here. (safety first)", Rice.RED)
        "vim", "nvim", "nano" -> p("to exit, press Back. you're welcome.")
        "sl" -> { p("      ====        ________"); p("  _D _|  |_______/        \\__I_I___"); p(" |(_)---  |   H\\________/ |   |"); p(" /     |  |   H  |  |     |   |"); p("choo choo") }
        else -> Shell.print("nsh: command not found: $cmd", Rice.RED)
    }
    return true
}
