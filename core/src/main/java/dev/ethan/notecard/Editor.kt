package dev.ethan.notecard

import dev.ethan.notecard.core.R
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.graphics.Typeface
import java.time.LocalDate

// ==================================================================== editor screen

/** Editor input type. Suggestions follow the "Keyboard suggestions" setting. */
internal fun MainActivity.editorType(): Int {
    val base = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    return if (suggestOn()) base or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT else base or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
}

internal fun MainActivity.editScreen() {
    val n = editing
    if (n == null) { screen = MainActivity.Screen.TAB; render(); return }

    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { closeEdit() })
    head.addView(View(this), lin(0, 1, 1f))
    if (has('k')) head.addView(iconBtn(R.drawable.ic_board, "Board view", C.SUBTEXT) { openBoard(n) })
    if (has('p')) {
        val pb = iconBtn(R.drawable.ic_pin, if (n.pinned) "Unpin" else "Pin", if (n.pinned) C.AMBER else C.SUBTEXT) { togglePin(n) }
        pinLook(pb, n.pinned)
        edPin = pb
        head.addView(pb)
    }
    head.addView(iconBtn(R.drawable.ic_more, "More actions", C.SUBTEXT) { noteActions(n) })
    content.addView(head, lpm(0, 4))

    val burn = row()
    burn.background = shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1)
    burn.clipToOutline = true
    burn.minimumHeight = dp(48)
    burn.addView(View(this).apply { setBackgroundColor(C.RED) }, lin(dp(3), -1))
    burn.addView(icon(R.drawable.ic_flame, 18, C.RED), lin(dp(18), dp(18)).apply { setMargins(dp(14), 0, dp(10), 0) })
    burn.addView(tv("This note burns when you close it.", 14f, C.TEXT), lin(0, -2, 1f).apply { setMargins(0, dp(12), dp(14), dp(12)) })
    edBurn = burn
    content.addView(burn, lpm(0, 10))

    val rep = row()
    edRepeat = rep
    content.addView(rep, lpm(0, 4))

    val ef = LiveEdit(this).apply {
        setText(draft)
        hint = "Start writing…"
        setHintTextColor(C.TEXT_MUTED)
        setTextColor(C.TEXT)
        textSize = 17f
        background = null
        gravity = Gravity.TOP
        minLines = 8
        setLineSpacing(0f, 1.25f)
        setPadding(0, dp(8), 0, dp(8))
        inputType = editorType()
        highlightColor = C.alpha(C.GEM, 0.35f)
        textCursorDrawable = flat(C.GEM, 1).apply { setSize(dp(2), dp(20)) }
    }
    editField = ef
    repaint(ef)
    ef.addTextChangedListener(EditorWatcher(this, ef))
    ef.onSel = { repaint(ef) }
    ef.setOnFocusChangeListener { _, _ -> repaint(ef) }
    ef.onTap = { t ->
        val u = t.url
        val target = t.note
        if (u != null) openUrl(u) else if (target != null) goTo(target)
    }
    content.addView(ef, lpm())

    val links = col()
    edLinks = links
    content.addView(links, lpm(0, 24))

    // ---- editor bar (sits above the keyboard)
    if (C.aero) bar.background = shape(C.MANTLE, 0) else bar.setBackgroundColor(C.MANTLE)
    bar.addView(hairline())
    val r = row()
    r.minimumHeight = dp(52)
    r.setPadding(dp(6), 0, dp(16), 0)
    val plusHit = FrameLayout(this).apply {
        asButton("Insert")
        onTap { insertSheet(ef, n) }
    }
    plusHit.addView(ImageView(this).apply {
        setImageResource(R.drawable.ic_plus)
        setColorFilter(C.CRUST)
        val p = dp(9)
        setPadding(p, p, p, p)
        background = ripple(shape(C.GEM, T.R_BTN), T.R_BTN)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isDuplicateParentStateEnabled = true
    }, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER))
    r.addView(plusHit, lin(dp(T.TOUCH), dp(T.TOUCH)))
    val dot = View(this)
    r.addView(dot, lin(dp(8), dp(8)).apply { setMargins(dp(10), 0, dp(8), 0) })
    val st = tv("", 13f, C.SUBTEXT).apply { typeface = TAG_FONT }
    r.addView(st, lin(0, -2, 1f))
    edDot = dot
    edState = st
    if (has('w')) {
        val wv = tv("", 12f, C.TEXT_MUTED).apply { typeface = Typeface.MONOSPACE }
        wordsView = wv
        r.addView(wv)
    }
    bar.addView(r)
    refreshEditorChrome()
    updateWords()
}

/**
 * Obsidian-style editing: Enter continues a list (or ends it on an empty item), and Backspace inside
 * a line-start marker ("- [ ] ", "- ", "> ", "# ") removes the whole marker. Changes are applied in
 * afterTextChanged behind a re-entrancy guard.
 */
private class EditorWatcher(private val a: MainActivity, private val ef: LiveEdit) : TextWatcher {
    private var guard = false
    private var enterAt = -1
    private var backStart = -1
    private var backLen = 0

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
        if (guard || s == null) return
        backStart = -1
        if (count == 1 && after == 0) {
            val str = s.toString()
            val ls = str.lastIndexOf('\n', start - 1) + 1
            var le = str.indexOf('\n', ls)
            if (le < 0) le = str.length
            val r = Features.markRange(str.substring(ls, le)) ?: return
            val ms = ls + r.first
            val me = ls + r.last + 1
            if (start in ms until me) {
                backStart = ms
                backLen = me - ms - 1   // what is left of the marker after this one character goes
            }
        }
    }

    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
        if (guard || s == null) return
        enterAt = if (count >= 1 && count - before == 1 && start + count - 1 < s.length && s[start + count - 1] == '\n') start + count - 1 else -1
    }

    override fun afterTextChanged(s: Editable?) {
        if (s == null || guard) return
        guard = true
        try {
            val at = enterAt
            if (at >= 0 && at < s.length && s[at] == '\n') {
                val str = s.toString()
                val ls = str.lastIndexOf('\n', at - 1) + 1
                val prev = str.substring(ls, at)
                var pre = Features.continuePrefix(prev)
                if (pre == "") {
                    var re = str.indexOf('\n', at + 1)
                    if (re < 0) re = str.length
                    // Enter at the start of an item's text: keep the list going instead of ending it.
                    if (str.substring(at + 1, re).isNotBlank()) pre = Features.continuePrefix(prev + "x")
                }
                when {
                    pre == null -> { }
                    pre.isEmpty() -> {
                        s.replace(ls, at + 1, "")
                        ef.setSelection(ls)
                    }
                    else -> {
                        s.insert(at + 1, pre)
                        ef.setSelection(at + 1 + pre.length)
                    }
                }
            } else if (backStart >= 0 && backLen > 0 && backStart + backLen <= s.length) {
                s.delete(backStart, backStart + backLen)
                ef.setSelection(backStart)
            }
        } finally {
            guard = false
            enterAt = -1
            backStart = -1
        }
        a.draft = s.toString()
        a.repaint(ef)
        a.updateWords()
        a.updateEditorState()
        a.scheduleLinks()
    }
}

internal fun MainActivity.repaint(ef: LiveEdit) {
    if (ef.painting) return
    ef.painting = true
    try {
        val f = ef.hasFocus()
        Live.paint(
            ef.text, Live.Opts(has('l'), has('t'), has('c'), true, dp(3), dp(10)),
            if (f) maxOf(ef.selectionStart, 0) else -1, if (f) maxOf(ef.selectionEnd, 0) else -1
        )
    } finally {
        ef.painting = false
    }
}

internal fun MainActivity.updateWords() {
    val wv = wordsView ?: return
    val w = Features.words(draft)
    wv.text = "$w words · ${Features.readMinutes(w)} min"
}

/** GREEN "On card" when the note matches the card, a quiet dot otherwise. Words live in Personality.kt. */
internal fun MainActivity.updateEditorState() {
    val n = editing ?: return
    val dot = edDot ?: return
    val st = edState ?: return
    val on = burnNote !== n && onCard(n, draft)
    dot.background = oval(if (on) C.GREEN else C.MUTED)
    st.text = if (on) Personality.Say.EDITOR_ON_CARD else Personality.Say.EDITOR_DRAFT
}

/** Updates only the editor's chrome (icons, banners, chips), never the text field. */
internal fun MainActivity.refreshEditorChrome() {
    val n = editing ?: return
    edPin?.let {
        pinLook(it, n.pinned)
        it.contentDescription = if (n.pinned) "Unpin" else "Pin"
    }
    edBurn?.visibility = if (burnNote === n) View.VISIBLE else View.GONE
    edRepeat?.let { box ->
        box.removeAllViews()
        if (n.repeat != ' ' && has('r')) {
            box.addView(pill(if (n.repeat == 'd') "↻ Repeats daily" else "↻ Repeats weekly", C.AMBER))
            box.visibility = View.VISIBLE
        } else box.visibility = View.GONE
    }
    fillLinks()
    updateEditorState()
}

/** Recompute the chips about 400 ms after typing stops. */
internal fun MainActivity.scheduleLinks() {
    main.removeCallbacks(linksTask)
    main.postDelayed(linksTask, 400)
}

internal fun MainActivity.fillLinks() {
    val box = edLinks ?: return
    val n = editing ?: return
    box.removeAllViews()
    if (!has('l')) return
    val out = linksOf(draft)
    val title = titleOf(draft)
    val back = notes.filter { it !== n && linksOf(it.text).any { l -> l.equals(title, true) } }
    if (out.isNotEmpty()) {
        box.addView(label("Links"), lpm(8, 2))
        box.addView(chipRow(out.map { l -> chip(l) { goTo(l) } }))
    }
    if (back.isNotEmpty()) {
        box.addView(label("Linked from"), lpm(8, 2))
        box.addView(chipRow(back.map { b -> chip(b.title) { leaveEdit(); openNote(b) } }))
    }
}

/** The pin button: a strawberry when pinned in Merseybeat (Strawberry Fields, forever). */
private fun pinLook(v: ImageView, pinned: Boolean) {
    if (Looks.cur != null && pinned) { v.setImageResource(Looks.cur!!.pin); v.clearColorFilter() }
    else if (C.pop && pinned) { v.setImageResource(R.drawable.ic_strawberry); v.clearColorFilter() }
    else if (C.glam && pinned) { v.setImageResource(R.drawable.ic_cherry); v.clearColorFilter() }
    else if (C.cosmic && pinned) { v.setImageResource(R.drawable.ic_diamond); v.clearColorFilter() }
    else if (C.aero && pinned) { v.setImageResource(R.drawable.ic_droplet); v.clearColorFilter() }
    else if (C.liminal && pinned) { v.setImageResource(R.drawable.ic_exitsign); v.clearColorFilter() }
    else if (C.plaid && pinned) { v.setImageResource(R.drawable.ic_aircan); v.clearColorFilter() }
    else if (C.mmo && pinned) { v.setImageResource(R.drawable.ic_coins); v.clearColorFilter() }
    else if (C.dig && pinned) { v.setImageResource(R.drawable.ic_crystal); v.clearColorFilter() }
    else if (C.dual && pinned) { v.setImageResource(R.drawable.ic_pixelstar); v.clearColorFilter() }
    else if (C.vintage && pinned) { v.setImageResource(R.drawable.ic_stamp); v.clearColorFilter() }
    else if (C.funnies && pinned) { v.setImageResource(R.drawable.ic_pow); v.clearColorFilter() }
    else if (C.kawaii && pinned) { v.setImageResource(R.drawable.ic_onigiri); v.clearColorFilter() }
    else if (C.other && pinned) { v.setImageResource(R.drawable.ic_pill); v.clearColorFilter() }
    else if (C.lab && pinned) { v.setImageResource(R.drawable.ic_testbox); v.clearColorFilter() }
    else if (C.drop && pinned) { v.setImageResource(R.drawable.ic_tee); v.clearColorFilter() }
    else if (C.poly && pinned) { v.setImageResource(R.drawable.ic_polystar); v.clearColorFilter() }
    else if (C.meta && pinned) { v.setImageResource(R.drawable.ic_swatch); v.clearColorFilter() }
    else { v.setImageResource(R.drawable.ic_pin); v.setColorFilter(if (pinned) C.AMBER else C.SUBTEXT) }
}

private fun MainActivity.togglePin(n: Note) {
    n.pinned = !n.pinned
    if (n.pinned && C.pop) achieve("strawberry")
    if (n.pinned && C.glam) achieve("cherry")
    dirty = true
    refreshEditorChrome()
    snack(if (n.pinned) "Pinned" else "Unpinned")
}

internal fun MainActivity.openUrl(u: String) {
    val full = if (u.startsWith("http", true)) u else "https://$u"
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(full)))
    } catch (e: Exception) {
        snack("Can't open that link.", error = true)
    }
}

internal fun MainActivity.goTo(title: String) {
    leaveEdit()
    val t = notes.find { titleOf(it.text).equals(title, true) }
    if (t != null) openNote(t) else createNote(title)
}

private fun MainActivity.openBoard(n: Note) {
    val cur = editField?.text?.toString() ?: draft
    if (Features.cols(cur.split("\n")).size < 2) { snack("Add columns first: + then Kanban."); return }
    hideKeyboard()
    commitDraft()
    boardNote = n
    screen = MainActivity.Screen.BOARD
    render()
}

/** New notes: focus, keyboard up, cursor at the first empty task line (or the end). */
internal fun MainActivity.focusNew(ef: LiveEdit) {
    val t = ef.text.toString()
    val m = Regex("(?m)^- \\[ ] $").find(t)
    val pos = if (m != null) m.range.last + 1 else t.length
    ef.requestFocus()
    ef.setSelection(pos.coerceIn(0, t.length))
    ef.post { getSystemService(InputMethodManager::class.java)?.showSoftInput(ef, InputMethodManager.SHOW_IMPLICIT) }
}

internal fun MainActivity.commitDraft() {
    val n = editing
    if (n != null) {
        val t = editField?.text?.toString() ?: draft
        if (t.isBlank()) {
            val had = !n.isNew && n.text.isNotBlank()
            notes.remove(n)
            if (had) dirty = true
        } else if (n.isNew) {
            n.text = t
            n.isNew = false
            dirty = true
        } else if (t != n.text) {
            n.text = t
            dirty = true
        }
    }
    editing = null
    editField = null
    main.removeCallbacks(linksTask)
}

/** Leaves the editor; a burn-after-reading note is removed here. */
internal fun MainActivity.leaveEdit() {
    val b = burnNote
    burnNote = null
    commitDraft()
    if (b != null) {
        notes.remove(b)
        dirty = true
        snack(Personality.Say.BURNED)
        achieve("burned")
    }
}

internal fun MainActivity.closeEdit() {
    hideKeyboard()
    leaveEdit()
    screen = MainActivity.Screen.TAB
    render()
}

// ==================================================================== insert sheet

private class Tile(val icon: Int, val label: String, val f: () -> Unit)

private fun MainActivity.grid(s: Sheet, tiles: List<Tile>) {
    tiles.chunked(4).forEach { chunk ->
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chunk.forEach { t ->
            val c = col().apply {
                gravity = Gravity.CENTER
                background = ripple(shape(C.SURFACE2, T.R_SMALL), T.R_SMALL)
                asButton(t.label)
                onTap { t.f() }
            }
            c.addView(icon(t.icon, 24, C.GEM), lin(dp(24), dp(24)))
            c.addView(tv(t.label, 12f, C.TEXT).apply { maxLines = 1 }, lin(-2, -2).apply { setMargins(0, dp(6), 0, 0) })
            r.addView(c, lin(0, dp(72), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        repeat(4 - chunk.size) { r.addView(View(this), lin(0, dp(72), 1f).apply { setMargins(dp(4), 0, dp(4), 0) }) }
        s.body.addView(r, lpm(0, 8).apply { setMargins(-dp(4), 0, -dp(4), dp(8)) })
    }
}

private fun clampSel(ef: EditText, i: Int) = i.coerceIn(0, ef.text.length)

/** Put focus, cursor and keyboard back on the editor where they were. */
private fun MainActivity.backToEditor(ef: LiveEdit, selS: Int, selE: Int) {
    ef.requestFocus()
    if (selS >= 0 && selE >= 0) ef.setSelection(clampSel(ef, selS), clampSel(ef, selE))
    showKeyboard(ef)
}

internal fun MainActivity.insertSheet(ef: LiveEdit, n: Note) {
    val selS = ef.selectionStart
    val selE = ef.selectionEnd
    val s = newSheet()
    fun act(f: () -> Unit) {
        s.dismiss()
        backToEditor(ef, selS, selE)
        f()
    }
    s.add(label("Format"), 0, 8)
    grid(s, listOf(
        Tile(R.drawable.ic_checkbox, "Task") { act { tbCheck(ef) } },
        Tile(R.drawable.ic_list, "Bullet") { act { tbBullet(ef) } },
        Tile(R.drawable.ic_heading, "Heading") { act { tbHeading(ef) } },
        Tile(R.drawable.ic_bold, "Bold") { act { wrap(ef, "**", "**") } }
    ))
    val ins = mutableListOf<Tile>()
    ins.add(Tile(R.drawable.ic_link, "Link") { s.dismiss(); linkSheet(ef, selS, selE) })
    if (has('l')) ins.add(Tile(R.drawable.ic_brackets, "Note") { act { wrap(ef, "[[", "]]") } })
    if (has('t')) ins.add(Tile(R.drawable.ic_hash, "Tag") { act { insertAt(ef, "#") } })
    if (has('c')) ins.add(Tile(R.drawable.ic_callout, "Callout") { s.dismiss(); calloutSheet(ef, selS, selE) })
    if (has('k')) ins.add(Tile(R.drawable.ic_board, "Kanban") { act { insertBlock(ef, "## To do\n- [ ] \n\n## Doing\n\n## Done\n") } })
    if (has('f')) ins.add(Tile(R.drawable.ic_cards, "Card") { act { insertBlock(ef, "Question :: Answer") } })
    if (has('g')) ins.add(Tile(R.drawable.ic_key, "Passwd") { s.dismiss(); passwordSheet(ef, selS, selE) })
    s.add(label("Insert"), 8, 8)
    grid(s, ins)
    if (has('r') || has('b')) {
        s.add(label("This note"), 8, 4)
        if (has('r')) {
            val r = row()
            r.minimumHeight = dp(56)
            r.background = ripple(null, T.R_SMALL)
            r.addView(icon(R.drawable.ic_repeat, 22, C.GEM), lin(dp(22), dp(22)).apply { setMargins(dp(4), 0, dp(16), 0) })
            r.addView(tv("Repeat checklist…", T.BODY_SP, C.TEXT), lin(0, -2, 1f))
            r.addView(caption(when (n.repeat) { 'd' -> "Daily"; 'w' -> "Weekly"; else -> "Off" }))
            r.addView(icon(R.drawable.ic_chevron, 18, C.MUTED), lin(dp(18), dp(18)).apply { setMargins(dp(6), 0, dp(4), 0) })
            r.asButton("Repeat checklist")
            r.onTap { s.dismiss(); repeatSheet(n) }
            s.add(r)
        }
        if (has('b')) {
            val r = row()
            r.minimumHeight = dp(56)
            r.background = ripple(null, T.R_SMALL)
            r.addView(icon(R.drawable.ic_flame, 22, C.RED), lin(dp(22), dp(22)).apply { setMargins(dp(4), 0, dp(16), 0) })
            r.addView(tv("Burn after reading", T.BODY_SP, C.TEXT), lin(0, -2, 1f))
            val sw = themedSwitch(n.burn)
            sw.contentDescription = "Burn after reading"
            sw.setOnCheckedChangeListener { v, on ->
                v.buzz()
                n.burn = on
                if (!on && burnNote === n) burnNote = null
                dirty = true
                refreshEditorChrome()
                snack(if (on) "This note will burn the next time you open and close it." else "Burn turned off.")
            }
            r.addView(sw)
            r.setOnClickListener { sw.toggle() }
            s.add(r)
        }
    }
    s.show()
}

private fun MainActivity.linkSheet(ef: LiveEdit, selS: Int, selE: Int) {
    val s = newSheet()
    s.add(tv("Link behind text", 20f, C.TEXT, bold = true), 0, 12)
    var cb: CheckBox? = null
    if (!prefs.getBoolean("warn_off", false)) {
        val w = col()
        w.background = shape(C.SURFACE2, T.R_SMALL)
        w.setPadding(dp(14), dp(12), dp(14), dp(4))
        val r = row().apply { gravity = Gravity.TOP }
        r.addView(icon(R.drawable.ic_info, 18, C.GEM), lin(dp(18), dp(18)).apply { setMargins(0, dp(1), dp(10), 0) })
        r.addView(tv("Uses more card space than a plain address like youtube.com.", 14f, C.TEXT), lin(0, -2, 1f))
        w.addView(r)
        val box = CheckBox(this).apply {
            text = "Don't show again"
            textSize = 14f
            setTextColor(C.SUBTEXT)
            buttonTintList = ColorStateList.valueOf(C.GEM)
            minHeight = dp(T.TOUCH)
        }
        cb = box
        w.addView(box)
        s.add(w, 0, 14)
    }
    val a = minOf(selS, selE)
    val b = maxOf(selS, selE)
    val selected = if (a >= 0 && b > a && b <= ef.text.length) ef.text.substring(a, b) else ""
    val t = Field(this, "Text to show")
    t.edit.setText(selected)
    val u = Field(this, "Address, like shop.com")
    s.add(t, 0, 10)
    s.add(u, 0, 16)
    val ins = Btn(this, "Insert", Btn.PRIMARY, R.drawable.ic_link)
    fun go() {
        val tx = t.value.trim()
        val ad = u.value.trim().replace(" ", "")
        if (tx.isEmpty()) { t.error = true; return }
        if (ad.isEmpty()) { u.error = true; return }
        if (cb?.isChecked == true) prefs.edit().putBoolean("warn_off", true).apply()
        s.dismiss()
        val link = "[$tx]($ad)"
        val x = clampSel(ef, if (a >= 0) a else ef.text.length)
        val y = clampSel(ef, if (b >= 0) b else x)
        ef.requestFocus()
        ef.text.replace(x, y, link)
        ef.setSelection(clampSel(ef, x + link.length))
        showKeyboard(ef)
    }
    u.onDone = { go() }
    ins.tap { go() }
    s.add(ins)
    s.focus(if (selected.isEmpty()) t.edit else u.edit)
    s.show()
}

private fun MainActivity.calloutSheet(ef: LiveEdit, selS: Int, selE: Int) {
    val s = newSheet()
    s.add(tv("Callout", 20f, C.TEXT, bold = true), 0, 12)
    listOf("Note" to C.BLUE, "Tip" to C.GREEN, "Warning" to C.AMBER, "Danger" to C.RED).forEach { (name, color) ->
        val r = row()
        r.background = ripple(shape(C.alpha(color, 0.10f), T.R_SMALL), T.R_SMALL)
        r.clipToOutline = true
        r.minimumHeight = dp(60)
        r.addView(View(this).apply { setBackgroundColor(color) }, lin(dp(4), -1))
        val c = col()
        c.addView(tv(name, T.BODY_SP, C.TEXT, medium = true))
        c.addView(caption("> [!${name.lowercase()}] Title").apply { typeface = Typeface.MONOSPACE })
        r.addView(c, lin(0, -2, 1f).apply { setMargins(dp(14), dp(8), dp(12), dp(8)) })
        r.asButton("$name callout")
        r.onTap {
            s.dismiss()
            backToEditor(ef, selS, selE)
            insertBlock(ef, "> [!${name.lowercase()}] Title\n> ")
        }
        s.add(r, 0, 8)
    }
    s.show()
}

private fun MainActivity.repeatSheet(n: Note) {
    val s = newSheet()
    s.add(tv("Repeat checklist", 20f, C.TEXT, bold = true))
    s.add(tv("Ticked boxes untick themselves on a schedule.", 14f, C.SUBTEXT), 4, 16)
    val seg = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        background = shape(C.SURFACE2, T.R_SMALL)
        setPadding(dp(4), dp(4), dp(4), dp(4))
    }
    listOf(' ' to "Off", 'd' to "Daily", 'w' to "Weekly").forEach { (k, name) ->
        val on = n.repeat == k
        val t = tv(name, 15f, if (on) C.CRUST else C.TEXT, bold = on).apply {
            gravity = Gravity.CENTER
            minHeight = dp(T.TOUCH)
            background = if (on) shape(C.GEM, T.R_SMALL) else ripple(null, T.R_SMALL)
            asButton(if (on) "$name, selected" else name)
            onTap {
                n.repeat = k
                n.reset = LocalDate.now().toEpochDay().toInt()
                dirty = true
                s.dismiss()
                refreshEditorChrome()
                snack(when (k) { 'd' -> "Checklist will reset daily."; 'w' -> "Checklist will reset weekly."; else -> "No longer repeating." })
            }
        }
        seg.addView(t, lin(0, -2, 1f))
    }
    s.add(seg)
    s.show()
}

/** Password generator. Copy marks the clip sensitive and clears it after 60 s. */
private fun MainActivity.passwordSheet(ef: LiveEdit?, selS: Int, selE: Int) {
    var len = 16
    var sym = true
    var pw = Features.password(len, sym)
    val s = newSheet()
    s.add(tv("Password", 20f, C.TEXT, bold = true), 0, 12)
    val out = tv(pw, 22f, C.GEM).apply {
        typeface = Typeface.MONOSPACE
        background = shape(C.CRUST, T.R_FIELD, C.HAIRLINE, 1)
        setPadding(dp(16), dp(16), dp(16), dp(16))
        contentDescription = "Generated password"
    }
    s.add(out, 0, 16)
    fun regen() { pw = Features.password(len, sym); out.text = pw }
    val lr = row()
    lr.addView(tv("Length", T.BODY_SP, C.TEXT), lin(-2, -2).apply { setMargins(0, 0, dp(10), 0) })
    val lv = tv("$len", T.BODY_SP, C.GEM, bold = true).apply { typeface = Typeface.MONOSPACE }
    lr.addView(lv, lin(dp(28), -2))
    val sb = SeekBar(this).apply {
        max = 32
        min = 12
        progress = len
        progressTintList = ColorStateList.valueOf(C.GEM)
        thumbTintList = ColorStateList.valueOf(C.GEM)
        progressBackgroundTintList = ColorStateList.valueOf(C.SURFACE2)
        contentDescription = "Password length"
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, p: Int, fromUser: Boolean) { len = p; lv.text = "$p"; regen() }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
    }
    lr.addView(sb, lin(0, dp(T.TOUCH), 1f))
    s.add(lr)
    val sr = row()
    sr.minimumHeight = dp(T.TOUCH)
    sr.addView(tv("Symbols", T.BODY_SP, C.TEXT), lin(0, -2, 1f))
    val sw = themedSwitch(sym)
    sw.contentDescription = "Symbols"
    sw.setOnCheckedChangeListener { v, on -> v.buzz(); sym = on; regen() }
    sr.addView(sw)
    s.add(sr, 4, 16)
    val br = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    br.addView(Btn(this, "New", Btn.QUIET, R.drawable.ic_refresh).tap { regen() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(4), 0) })
    br.addView(Btn(this, "Copy", Btn.QUIET, R.drawable.ic_copy).tap {
        copySecret(pw)
        snack(Personality.Say.COPIED)
    }, lin(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
    if (ef != null) {
        br.addView(Btn(this, "Insert", Btn.PRIMARY, R.drawable.ic_enter).tap {
            s.dismiss()
            backToEditor(ef, selS, selE)
            insertAt(ef, pw)
        }, lin(0, -2, 1f).apply { setMargins(dp(4), 0, 0, 0) })
    }
    s.add(br)
    s.show()
}

// ==================================================================== line helpers

internal fun insertAt(ef: EditText, s: String) {
    val a = maxOf(minOf(ef.selectionStart, ef.selectionEnd), 0)
    val b = maxOf(ef.selectionStart, ef.selectionEnd, 0)
    ef.text.replace(a, b, s)
    ef.setSelection(minOf(a + s.length, ef.text.length))
}

/** Inserts text that must start on its own line (callouts, kanban columns). */
internal fun insertBlock(ef: EditText, s: String) {
    val a = maxOf(minOf(ef.selectionStart, ef.selectionEnd), 0)
    val lineStart = a == 0 || ef.text[a - 1] == '\n'
    insertAt(ef, if (lineStart) s else "\n$s")
}

private fun lineRange(s: String, pos: Int): IntArray {
    val a = s.lastIndexOf('\n', pos - 1) + 1
    var b = s.indexOf('\n', pos)
    if (b < 0) b = s.length
    return intArrayOf(a, b)
}

private fun replaceLine(ef: EditText, f: (String) -> String) {
    val s = ef.text.toString()
    val (a, b) = lineRange(s, maxOf(ef.selectionStart, 0))
    val new = f(s.substring(a, b))
    ef.text.replace(a, b, new)
    ef.setSelection(minOf(a + new.length, ef.text.length))
}

private fun tbCheck(ef: EditText) = replaceLine(ef) { line ->
    when {
        line.startsWith("- [ ] ") || line.startsWith("- [x] ") || line.startsWith("- [X] ") -> line.drop(6)
        line.startsWith("- ") -> "- [ ] " + line.drop(2)
        else -> "- [ ] $line"
    }
}

private fun tbBullet(ef: EditText) = replaceLine(ef) { line ->
    val m = Regex("^- (\\[[ xX]] )?").find(line)
    if (m != null) line.removePrefix(m.value) else "- $line"
}

private fun tbHeading(ef: EditText) = replaceLine(ef) { line ->
    val m = Regex("^(#{1,3}) ").find(line)
    val level = m?.groupValues?.get(1)?.length ?: 0
    val body = if (m != null) line.removePrefix(m.value) else line
    val next = (level + 1) % 4
    if (next == 0) body else "#".repeat(next) + " " + body
}

private fun wrap(ef: EditText, l: String, r: String) {
    val a = maxOf(minOf(ef.selectionStart, ef.selectionEnd), 0)
    val b = maxOf(ef.selectionStart, ef.selectionEnd, 0)
    if (a == b) {
        ef.text.insert(a, l + r)
        ef.setSelection(a + l.length)
    } else {
        ef.text.insert(b, r)
        ef.text.insert(a, l)
        ef.setSelection(b + l.length + r.length)
    }
}
