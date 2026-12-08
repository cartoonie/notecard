package dev.ethan.notecard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import java.time.LocalDate
import kotlin.math.abs

internal class Plugin(val key: Char, val name: String, val desc: String, val icon: Int)

// Saved ON THE CARD (travel with it)
internal val CARD_PLUGINS = listOf(
    Plugin('l', "Links", "Connect notes with [[double brackets]] and see backlinks.", R.drawable.ic_link),
    Plugin('t', "Tags", "Use #tags (nested like #work/shifts) and filter by them.", R.drawable.ic_hash),
    Plugin('p', "Pinned notes", "Keep important notes at the top of your list.", R.drawable.ic_pin),
    Plugin('m', "Templates", "Start new notes from a shopping list, shift log, or class notes.", R.drawable.ic_notes),
    Plugin('a', "Card cat", "A little cat that lives on the card (about 20 bytes). Feed it now and then; it never dies, it just sulks. Turning this off lets it go when you save.", R.drawable.ic_cat)
)

// Saved IN THE APP (use no card space)
internal val APP_PLUGINS = listOf(
    Plugin('w', "Word count", "Words and reading time while you write.", R.drawable.ic_pencil),
    Plugin('c', "Callouts", "Coloured note boxes. Start lines with > [!tip] or > [!warning].", R.drawable.ic_callout),
    Plugin('f', "Flashcards", "Write Question :: Answer lines, then quiz yourself.", R.drawable.ic_cards),
    Plugin('k', "Kanban board", "Turn ## columns and checkboxes into a board you can tap through.", R.drawable.ic_board),
    Plugin('g', "Password generator", "Insert a strong random password from the + menu.", R.drawable.ic_key),
    Plugin('r', "Repeating checklists", "Checklists that untick themselves daily or weekly.", R.drawable.ic_repeat),
    Plugin('b', "Burn after reading", "A note that deletes itself after you read it once.", R.drawable.ic_flame)
)

internal val TEMPLATES = listOf(
    "Blank" to "",
    "Shopping list" to "Shopping\n- [ ] \n- [ ] \n- [ ] ",
    "Work shift log" to "Shift log\n#work/shifts\nIn: \nOut: \nNotes: ",
    "Class or meeting notes" to "Class notes\n#class\n## Topic\n\n## Key points\n- \n\n## To do\n- [ ] "
)

internal class Step(val icon: Int, val title: String, val body: String)

internal val STEPS = listOf(
    Step(R.drawable.ic_ear_mark, "Meet the cat", "It watches for NFC cards. Hold one to the back of your phone to read it or set it up."),
    Step(R.drawable.ic_lock, "Pick a password", "A new card asks for a password, and everything on it is encrypted with that. Pick one you'll remember."),
    Step(R.drawable.ic_fingerprint, "Unlock with your fingerprint", "After your first unlock, turn on fingerprint unlock in Settings so you stop retyping the password."),
    Step(R.drawable.ic_pencil, "Write your way", "Tap + to insert tasks, headings and links. Press Enter to continue a list."),
    Step(R.drawable.ic_nfc, "Save to the card", "Edits stay on your phone until you tap Save and touch the card again. The bar at the bottom shows what isn't on the card yet."),
    Step(R.drawable.ic_friends, "Friends, if you want", "Optional, and off until you turn it on in Settings → Friends. Add friends by tapping their card and leave each other sealed notes on your cards. All offline: no account, nothing online, and your notes stay locked.")
)

// ==================================================================== notes tab

internal fun MainActivity.notesTab() {
    val right = mutableListOf<View>()
    when (cardState) {
        1 -> right.add(pill("New card", C.GEM, iconRes = R.drawable.ic_sparkle))
        2 -> right.add(pill("Locked", C.AMBER, iconRes = R.drawable.ic_lock))
        3 -> {
            right.add(pill("Unlocked", C.GREEN, dot = C.GREEN))
            if (has('f')) right.add(iconBtn(R.drawable.ic_cards, "Flashcards", C.GEM) { startCards() })
        }
    }
    header("notecard", right)
    when (cardState) {
        0 -> noCard()
        1 -> newCardForm()
        2 -> lockedCard()
        else -> notesList()
    }
}

private fun MainActivity.noCard() {
    Looks.cur?.home?.let { it(this); return }
    val p = getSharedPreferences("stats", Context.MODE_PRIVATE)
    val today = LocalDate.now().toEpochDay()
    val streak = if (p.getLong("last", -1L) >= today - 1) p.getInt("streak", 0) else 0
    val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    fun stat(label: String, v: Int, ic: Int, desc: String) {
        val b = card(pad = 14).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            contentDescription = "$v $desc"
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        b.addView(icon(ic, 20, C.GEM), lin(dp(20), dp(20)))
        b.addView(tv("$v", 24f, C.TEXT, bold = true).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, lin(-2, -2).apply { setMargins(0, dp(6), 0, dp(2)) })
        b.addView(label(label).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
        r.addView(b, lin(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
    }
    stat("Cards", p.getInt("reads", 0), R.drawable.ic_nfc, "cards read")
    stat("Saves", p.getInt("saves", 0), R.drawable.ic_check, "saves")
    stat("Streak", streak, R.drawable.ic_paw, "day streak")
    content.addView(r, lpm(0, 8))
    val look = Looks.cur
    if (look != null) {
        content.addView(Looks.hero(this, look), lin(-1, dp(look.heroDp)).apply { setMargins(0, dp(8), 0, dp(12)) })
    } else if (C.term) {
        // Riced: a fetch screen instead of a hero, with the terminal one tap away
        content.addView(fastfetch(), lpm(4, 16))
    } else if (C.dual) {
        // Dual Screen: the pixel top screen and the hinge; the rest of the app is the touch screen
        content.addView(topScreen(), lpm(4, 14))
    } else if (C.funnies) {
        // Sunday Funnies: today's strip, with a title like a newspaper's
        content.addView(tv(Personality.Say.STRIP_TITLE, 26f, C.TEXT, bold = true).apply { typeface = Funnies.LETTERING; gravity = Gravity.CENTER }, lpm(4, 0))
        content.addView(caption(Personality.Say.STRIP_BYLINE).apply { gravity = Gravity.CENTER }, lpm(0, 8))
        val strip = ComicStrip(this)
        strip.onNext = { i ->
            achieve("panel")
            if (Funnies.markRead(this, i) >= Funnies.STRIPS.size) achieve("sunday_edition")
        }
        content.addView(strip, lin(-1, dp(190)).apply { setMargins(0, 0, 0, dp(18)) })
    } else if (C.kawaii) {
        // Kawaii: Mochi the mascot
        content.addView(mascotHero(), lin(-1, dp(220)).apply { setMargins(0, dp(8), 0, dp(10)) })
    } else if (C.drop) {
        // Limited Drop: today's shirt
        content.addView(DropHero(this).apply { onCop = { achieve("cop") } }, lin(-1, dp(260)).apply { setMargins(0, dp(8), 0, dp(12)) })
    } else if (C.poly) {
        // 64-Bit: the spinning low-poly cat (it glitches now and then)
        if (java.util.Random().nextInt(6) == 0) Poly.glitched = true
        content.addView(PolyCat(this).apply { onSpin = { achieve("poly_spin") } }, lin(-1, dp(230)).apply { setMargins(0, dp(8), 0, dp(12)) })
    } else if (C.meta) {
        // Yet Another Theme: a slot machine of themes
        content.addView(ThemeSlots(this).apply { onResult = { slotsResult(it) } }, lin(-1, dp(200)).apply { setMargins(0, dp(8), 0, dp(12)) })
    } else if (Personality.CAT_EYES) {
        val hero = FrameLayout(this)
        if (C.ritual) {
            val sig = SlowSpin(this, R.drawable.ic_sigil, C.alpha(C.GEM, 0.22f))
            sig.contentDescription = Personality.Say.ALTAR
            sig.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            sig.asButton()
            sig.onTap { openAltar() }
            hero.addView(sig,
                FrameLayout.LayoutParams(dp(200), dp(200), Gravity.CENTER))
        } else if (C.pop) {
            // A record turning behind the cat (a lazy 10 rpm). Flick it and it spins up.
            val rec = SlowSpin(this, R.drawable.ic_vinyl, C.alpha(C.TEXT, 0.12f), 0.06f)
            rec.contentDescription = "The record. Tap to give it a spin."
            rec.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            rec.asButton()
            rec.onTap { rec.spin(); achieve("revolver") }
            hero.addView(rec, FrameLayout.LayoutParams(dp(200), dp(200), Gravity.CENTER))
        } else if (C.glam) {
            // A disco ball turning above the cat. Tap it and the lights go up.
            val ball = DiscoBall(this)
            ball.onSpin = {
                achieve("lights_up")
                if (Achievements.bump(this, "disco_spins") >= 10) achieve("dance_no_more")
            }
            hero.addView(ball, FrameLayout.LayoutParams(dp(220), dp(210), Gravity.CENTER))
        } else if (C.cosmic) {
            // The moon behind the cat. It hides the way to the dark side.
            val moon = MoonView(this)
            moon.onSecret = { openDarkSide() }
            hero.addView(moon, FrameLayout.LayoutParams(dp(210), dp(210), Gravity.CENTER))
        } else if (C.plaid) {
            // A speedometer behind the cat: tap it to go faster. Past ridiculous, everything goes plaid.
            val gauge = SpeedGauge(this)
            gauge.onSpeed = { lvl -> warp()?.speed = lvl }
            gauge.onLudicrous = {
                achieve("ludicrous")
                if (Achievements.bump(this, "plaid") >= 5) achieve("plaid")
                goPlaidNow()
            }
            hero.addView(gauge, FrameLayout.LayoutParams(-1, -1))
        } else if (C.other) {
            // Other Side: a storybook window, the cat at the bottom of it
            hero.addView(StoryWindow(this), FrameLayout.LayoutParams(-1, -1))
        } else if (C.lab) {
            // Test Chamber: two portals with a ball falling through them forever
            hero.addView(PortalPair(this).apply { onSwap = { achieve("portal") } }, FrameLayout.LayoutParams(-1, -1))
        } else if (C.vintage) {
            // Vintage: a typewriter, typing to you; the cat peeks over the paper
            val tw = Typewriter(this)
            tw.onDing = { achieve("ding") }
            hero.addView(tw, FrameLayout.LayoutParams(-1, -1))
        } else if (C.mmo) {
            // Old School: the minimap, the cat in the middle of it
            hero.addView(Minimap(this), FrameLayout.LayoutParams(dp(210), dp(210), Gravity.CENTER))
        } else if (C.dig) {
            // Deep Dig: a dark cave; throw flares to see
            val cave = FlareCave(this)
            cave.onFlare = { achieve("flare") }
            hero.addView(cave, FrameLayout.LayoutParams(-1, -1))
        } else if (C.liminal) {
            // A hallway that never ends, the cat waiting where it fades into the dark
            val hall = Hallway(this)
            hall.onNoclip = { openNoclip() }
            hero.addView(hall, FrameLayout.LayoutParams(-1, -1))
        } else if (C.aero) {
            // The cat sits in a soap bubble. Tap the bubble to pop it.
            val bubble = BubbleOrb(this)
            bubble.onPop = { poppedHero() }
            hero.addView(bubble, FrameLayout.LayoutParams(dp(220), dp(220), Gravity.CENTER))
        }
        hero.addView(petEyes(CatEyes.WATCH), FrameLayout.LayoutParams(dp(if (C.other) 110 else if (C.lab) 100 else if (C.vintage) 90 else if (C.mmo) 110 else if (C.dig) 130 else if (C.liminal) 96 else if (C.aero) 170 else if (C.plaid) 150 else 240), dp(if (C.pop || C.festive || C.glam || C.aero) 120 else if (C.plaid) 70 else 110),
            if (C.glam || C.plaid) Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM else if (C.vintage) Gravity.CENTER_HORIZONTAL or Gravity.TOP
            else if (C.other) Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM else if (C.lab) Gravity.START or Gravity.BOTTOM else Gravity.CENTER))
        if (C.liminal || C.dig) { hero.background = flat(Color.BLACK, T.R_CARD); hero.clipToOutline = true }
        content.addView(hero, lin(-1, dp(if (C.aero) 226 else if (C.liminal) 200 else if (C.plaid) 190 else if (C.mmo) 220 else if (C.dig) 210 else if (C.vintage) 220 else if (C.other) 220 else if (C.lab) 220 else if (C.ritual || C.pop || C.glam || C.cosmic) 210 else 140)).apply { setMargins(0, dp(20), 0, dp(if (C.pop) 4 else 16)) })
        if (C.pop) {
            // The sign on the wall
            content.addView(streetSign(Personality.Say.STREET, Personality.Say.STREET_DISTRICT),
                lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 0, 0, dp(18)) })
            content.addView(Submarine(this).apply { onWave = { achieve("submarine") } }, lin(-1, dp(72)).apply { setMargins(0, 0, 0, dp(12)) })
        }
    } else {
        content.addView(icon(R.drawable.ic_nfc, 64, C.GEM), lin(dp(64), dp(64)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, dp(36), 0, dp(24))
        })
    }
    content.addView(tv(Personality.Say.HOME_TITLE, 20f, C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD }, lpm())
    content.addView(tv(Personality.Say.HOME_SUB, 14f, C.SUBTEXT).apply { gravity = Gravity.CENTER }, lpm(4, 20))
    if (C.glam) {
        content.addView(kindnessBanner(), lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(4), 0, dp(10)) })
        content.addView(DriveBy(this).apply { onHonk = { achieve("keep_driving") } }, lin(-1, dp(64)).apply { setMargins(0, 0, 0, dp(16)) })
    }
    if (C.cosmic) {
        content.addView(FlyingPig(this).apply { onWave = { achieve("pigs") } }, lin(-1, dp(64)).apply { setMargins(0, 0, 0, dp(16)) })
    }
    Looks.cur?.strip?.let { st -> content.addView(st(this), lin(-1, dp(Looks.cur!!.stripDp)).apply { setMargins(0, 0, 0, dp(16)) }) }
    Looks.cur?.pill?.let { pl -> themePill(pl.label, pl.icon) { pl.go(this) } }
    if (C.term) themePill("Open terminal", R.drawable.ic_keyboard) { openTerminal() }
    if (C.mmo) content.addView(skillTiles(), lpm(-4, 16))
    if (C.dig) themePill(Personality.Say.MINE, R.drawable.ic_flame) { openMine() }
    if (C.dual) themePill(Personality.Say.DOODLE, R.drawable.ic_pencil) { openDoodle() }
    if (C.vintage) themePill(Personality.Say.TELEGRAPH, R.drawable.ic_bold) { openTelegraph() }
    if (C.kawaii) themePill(Personality.Say.OMIKUJI, R.drawable.ic_sparkle) { openOmikuji() }
    if (C.other) {
        val bottle = PillBottle(this)
        bottle.onTake = { achieve("pill"); snack(Personality.Say.PILL_TAKEN); restyleChrome(); render() }
        content.addView(bottle, lin(dp(56), dp(72)).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(6), 0, dp(4)) })
        content.addView(caption(if (Other.flipped) Personality.Say.PILL_ACTIVE else Personality.Say.PILL_HINT).apply { gravity = Gravity.CENTER }, lpm(0, 16))
    }
    if (C.lab) themePill(Personality.Say.TEST, R.drawable.ic_check) { openTest() }
    if (C.drop) themePill(Personality.Say.DESIGN_LAB, R.drawable.ic_pencil) { openLab() }
    if (C.poly) themePill(Personality.Say.BLOW, R.drawable.ic_sparkle) {
        if (Poly.glitched) { Poly.glitched = false; achieve("blow"); snack(Personality.Say.BLOW_FIXED) } else snack(Personality.Say.BLOW_FINE)
        render()
    }
    if (C.meta) themePill(Personality.Say.META, R.drawable.ic_sliders) { openMeta() }
    if (C.plaid) {
        val lock = pill(Personality.Say.AIR_SHIELD, C.GEM, iconRes = R.drawable.ic_lock)
        lock.asButton(Personality.Say.AIR_SHIELD)
        lock.onTap { if (prefs.getBoolean("cockpit_found", false)) openCockpit() else airShieldSheet() }
        content.addView(lock, lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(8), 0, dp(14)) })
        content.addView(FlyingRV(this).apply { onWave = { achieve("road_trip") } }, lin(-1, dp(56)).apply { setMargins(0, 0, 0, dp(16)) })
    }
    if (C.aero) {
        content.addView(aquariumPill(), lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(8), 0, dp(14)) })
        content.addView(FishBy(this).apply { onWave = { achieve("gone_fishin") } }, lin(-1, dp(56)).apply { setMargins(0, 0, 0, dp(16)) })
    }
    if (C.ritual) {
        val go = pill(Personality.Say.ALTAR, C.GEM, iconRes = R.drawable.ic_flame)
        go.asButton(Personality.Say.ALTAR)
        go.onTap { openAltar() }
        content.addView(go, lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(8), 0, dp(20)) })
    }
    nfcBanner()
}

/** "NFC is off" (with a way to turn it on), or "this phone has no NFC". */
internal fun MainActivity.nfcBanner() {
    if (nfcState != 0) {
        val b = row()
        b.background = shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1)
        b.setPadding(dp(16), dp(8), dp(8), dp(8))
        b.addView(icon(R.drawable.ic_info, 20, C.AMBER), lin(dp(20), dp(20)).apply { setMargins(0, 0, dp(10), 0) })
        if (nfcState == 1) {
            b.addView(tv("NFC is off", 15f, C.TEXT, medium = true), lin(0, -2, 1f))
            b.addView(Btn(this, "Open settings", Btn.QUIET, height = T.TOUCH).tap { openNfcSettings() })
        } else {
            b.addView(tv(Personality.Say.NO_NFC, 14f, C.TEXT), lin(0, -2, 1f).apply { setMargins(0, dp(8), 0, dp(8)) })
        }
        content.addView(b, lpm())
    }
}

/** Weak / OK / Strong bar under a password field. */
internal class StrengthMeter(ctx: Context) : LinearLayout(ctx) {
    private val segs = mutableListOf<View>()
    private val word: TextView
    private val tip: TextView

    init {
        orientation = VERTICAL
        visibility = GONE
        val r = LinearLayout(ctx).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        repeat(5) {
            val v = View(ctx)
            segs.add(v)
            r.addView(v, LayoutParams(0, ctx.dp(4), 1f).apply { setMargins(0, 0, ctx.dp(4), 0) })
        }
        word = ctx.tv("", 12f, C.TEXT_MUTED, bold = true)
        r.addView(word, LayoutParams(ctx.dp(56), -2).apply { setMargins(ctx.dp(6), 0, 0, 0) })
        addView(r)
        tip = ctx.caption(Personality.Say.WEAK_TIP)
        addView(tip, LayoutParams(-1, -2).apply { setMargins(0, ctx.dp(4), 0, 0) })
    }

    fun update(pw: String) {
        visibility = if (pw.isEmpty()) GONE else VISIBLE
        val s = Features.strength(pw)
        val (n, c, w) = when (s) {
            2 -> Triple(5, C.GREEN, "Strong")
            1 -> Triple(3, C.AMBER, "OK")
            else -> Triple(1, C.AMBER, "Weak")
        }
        segs.forEachIndexed { i, v -> v.background = context.shape(if (i < n) c else C.SURFACE2, 2) }
        word.text = w
        word.setTextColor(c)
        tip.visibility = if (s == 0) VISIBLE else GONE
    }
}

/** "Passwords match" / "Doesn't match" line. */
private fun Context.matchLine(): TextView = caption("").apply { visibility = View.GONE }

private fun Context.setMatch(t: TextView, a: String, b: String) {
    if (b.isEmpty()) { t.visibility = View.GONE; return }
    t.visibility = View.VISIBLE
    if (a == b) { t.text = "✓ Passwords match"; t.setTextColor(C.GREEN) }
    else { t.text = "Doesn't match"; t.setTextColor(C.RED) }
}

/** A calm side note (info icon, quiet text). */
private fun Context.noteRow(t: String): View {
    val r = row().apply { gravity = Gravity.TOP }
    r.addView(icon(R.drawable.ic_info, 16, C.TEXT_MUTED), lin(dp(16), dp(16)).apply { setMargins(0, dp(1), dp(8), 0) })
    r.addView(tv(t, 13f, C.SUBTEXT), lin(0, -2, 1f))
    return r
}

private fun MainActivity.newCardForm() {
    val c = card(pad = T.S5)
    c.addView(tv(Personality.Say.SETUP_TITLE, 20f, C.TEXT, bold = true).apply { typeface = HEAD })
    c.addView(tv(Personality.Say.SETUP_SUB, 14f, C.SUBTEXT), lpm(4, 16))
    val pw = Field(this, "Password (8+ characters)", R.drawable.ic_key, secret = true)
    c.addView(pw, lpm())
    val meter = StrengthMeter(this)
    c.addView(meter, lpm(8, 0))
    val cf = Field(this, "Confirm password", R.drawable.ic_key, secret = true)
    c.addView(cf, lpm(12, 0))
    val match = matchLine()
    c.addView(match, lpm(6, 0))
    val nameField = Field(this, "Name this card (optional)", R.drawable.ic_nfc)
    c.addView(nameField, lpm(12, 0))
    c.addView(noteRow(Personality.Say.SETUP_NOTE), lpm(14, 14))
    val create = Btn(this, "Create card", Btn.PRIMARY, R.drawable.ic_lock)
    create.setOn(false)
    c.addView(create, lpm())
    fun valid() = pw.value.length >= 8 && pw.value == cf.value
    fun check() {
        meter.update(pw.value)
        setMatch(match, pw.value, cf.value)
        create.setOn(valid())
    }
    fun go() {
        if (!valid()) { root.buzz(HapticFeedbackConstants.REJECT); return }
        val id = cardId
        if (id != null && nameField.value.isNotBlank()) {
            Cards.setName(this, id, nameField.value)
            achieve("named")
        }
        pass = pw.value; oldPass = null; passChanged = false
        notes.clear(); plugins.clear(); pet = null; basePet = ""
        baseline = emptyList(); basePlugins = emptySet()
        dirty = true; cardState = 3
        hideKeyboard()
        root.buzz(HapticFeedbackConstants.CONFIRM)
        render()
        snack(Personality.Say.CARD_READY)
    }
    pw.onChange { check() }
    cf.onChange { check() }
    pw.onDone = { cf.edit.requestFocus() }
    cf.onDone = { go() }
    create.tap { go() }
    content.addView(c, lpm())
    if (foreign) {
        val r = row().apply { gravity = Gravity.TOP }
        r.addView(icon(R.drawable.ic_info, 16, C.TEXT_MUTED), lin(dp(16), dp(16)).apply { setMargins(0, dp(1), dp(8), 0) })
        r.addView(caption("This card had other data. Creating a note will replace it."), lin(0, -2, 1f))
        content.addView(r, lpm(14, 0))
    }
}

private fun MainActivity.lockedCard() {
    val c = card(pad = T.S5).apply { gravity = Gravity.CENTER_HORIZONTAL }
    if (Personality.CAT_EYES) {
        val eyes = petEyes(CatEyes.SLEEPY)
        lockEyes = eyes
        c.addView(eyes, lin(dp(160), dp(64)))
    } else {
        c.addView(icon(R.drawable.ic_lock, 48, C.AMBER), lin(dp(48), dp(48)))
    }
    c.addView(tv(Personality.Say.LOCKED_TITLE, 20f, C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD }, lpm(12, 2))
    val used = Vault.ndefSize(payload?.size ?: 0)
    val pct = used * 100 / maxOf(1, maxSize)
    val nm = Cards.name(this, cardId)
    c.addView(caption((if (nm != null) "$nm · " else "") + "$maxSize-byte card · $pct% full").apply { gravity = Gravity.CENTER }, lpm(0, 18))
    val fp = fpAvailable()
    if (fp) {
        val b = Btn(this, "Unlock with fingerprint", Btn.PRIMARY, R.drawable.ic_fingerprint).tap { fingerprintUnlock() }
        fpBtn = b
        c.addView(b, lpm())
        val or = row()
        or.addView(hairline(), lin(0, dp(1), 1f))
        or.addView(caption("or"), lin(-2, -2).apply { setMargins(dp(12), 0, dp(12), 0) })
        or.addView(hairline(), lin(0, dp(1), 1f))
        c.addView(or, lpm(14, 14))
    }
    val f = Field(this, "Password", R.drawable.ic_key, secret = true)
    val err = tv(Personality.Say.WRONG_PASSWORD, 13f, C.RED).apply { visibility = View.GONE }
    f.onDone = { tryOpen(f.value) }
    f.onChange { if (f.error) { f.error = false; err.visibility = View.GONE } }
    c.addView(f, lpm())
    c.addView(err, lpm(6, 0))
    val u = Btn(this, "Unlock", if (fp) Btn.QUIET else Btn.PRIMARY, R.drawable.ic_lock).tap { tryOpen(f.value) }
    c.addView(u, lpm(12, 0))
    content.addView(c, lpm())
    val forgot = row().apply {
        gravity = Gravity.CENTER
        minimumHeight = dp(T.TOUCH)
        background = ripple(null, T.R_PILL)
        asButton("Forgot it? Wipe this card")
        onTap { wipeSheet() }
    }
    forgot.addView(caption("Forgot it?  "))
    forgot.addView(tv("Wipe this card", T.CAPTION_SP, C.RED, medium = true))
    content.addView(forgot, lpm(12, 0))
    lockCard = c; lockField = f; lockErr = err; unlockBtn = u
    if (unlocking) setUnlockBusy(true)
}

private fun MainActivity.notesList() {
    cardRow()
    meter()
    petCard()
    mailBanner()
    val allTags = notes.filter { !isBurn(it) }.flatMap { it.tags }.distinct().sorted()
    if (has('t') && allTags.isNotEmpty()) {
        val chips = mutableListOf<View>()
        chips.add(chip("All", filterTag == null) { filterTag = null; render() })
        allTags.forEach { t -> chips.add(chip("#$t", filterTag == t) { filterTag = t; render() }) }
        content.addView(chipRow(chips), lpm(0, 8))
    }
    val tag = if (has('t')) filterTag else null
    val shownNotes = notes.filter { n -> tag == null || (!isBurn(n) && n.tags.any { it == tag || it.startsWith("$tag/") }) }
    val pinned = if (has('p')) shownNotes.filter { it.pinned } else emptyList()
    val rest = shownNotes.filter { it !in pinned }
    if (notes.isEmpty()) {
        val e = col().apply { gravity = Gravity.CENTER_HORIZONTAL }
        if (Personality.CAT_EYES) e.addView(petEyes(CatEyes.IDLE), lin(dp(140), dp(60)))
        else e.addView(icon(R.drawable.ic_cat, 64, C.MUTED), lin(dp(64), dp(64)))
        e.addView(tv(Personality.Say.EMPTY_TITLE, 17f, C.TEXT, bold = true).apply { typeface = HEAD }, lpm(14, 4).apply { width = -2 })
        e.addView(tv(Personality.Say.EMPTY_SUB, 14f, C.SUBTEXT), lpm(0, 0).apply { width = -2 })
        content.addView(e, lpm(40, 24))
    }
    if (pinned.isNotEmpty()) {
        if (C.pop || C.glam || C.cosmic || C.aero || C.liminal || C.plaid || C.mmo || C.dig || C.dual || C.vintage || C.funnies || C.kawaii || C.other || C.lab || C.drop || C.poly || C.meta || Looks.cur != null) {
            val lr = row()
            lr.addView(icon(Looks.cur?.pin ?: if (C.glam) R.drawable.ic_cherry else if (C.cosmic) R.drawable.ic_diamond else if (C.aero) R.drawable.ic_droplet
                else if (C.liminal) R.drawable.ic_exitsign else if (C.plaid) R.drawable.ic_aircan else if (C.mmo) R.drawable.ic_coins
                else if (C.dig) R.drawable.ic_crystal else if (C.dual) R.drawable.ic_pixelstar else if (C.vintage) R.drawable.ic_stamp
                else if (C.funnies) R.drawable.ic_pow else if (C.kawaii) R.drawable.ic_onigiri else if (C.other) R.drawable.ic_pill else if (C.lab) R.drawable.ic_testbox
                else if (C.drop) R.drawable.ic_tee else if (C.poly) R.drawable.ic_polystar else if (C.meta) R.drawable.ic_swatch else R.drawable.ic_strawberry, 16, null), lin(dp(16), dp(16)).apply { setMargins(0, 0, dp(6), 0) })
            lr.addView(label(Personality.Say.PINNED))
            content.addView(lr, lpm(8, 8))
        } else content.addView(label(Personality.Say.PINNED), lpm(8, 8))
        pinned.forEach { content.addView(noteCard(it), lpm(0, 10)) }
    }
    if (rest.isNotEmpty()) {
        if (pinned.isNotEmpty()) content.addView(label("Notes"), lpm(8, 8))
        rest.forEach { content.addView(noteCard(it), lpm(0, 10)) }
    }
    if (!PassVault.has(this, cardId) && !PassVault.hasAny(this) && !prefs.getBoolean("tip_fp_dismissed", false)) {
        val t = row()
        t.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
        t.setPadding(dp(16), dp(6), dp(4), dp(6))
        t.addView(icon(R.drawable.ic_fingerprint, 22, C.GEM), lin(dp(22), dp(22)).apply { setMargins(0, 0, dp(12), 0) })
        t.addView(tv("Turn on fingerprint unlock so you stop retyping the password.", 14f, C.TEXT), lin(0, -2, 1f))
        t.addView(iconBtn(R.drawable.ic_close, "Dismiss tip", C.TEXT_MUTED) {
            prefs.edit().putBoolean("tip_fp_dismissed", true).apply()
            render()
        })
        t.asButton()
        t.onTap { tab = MainActivity.Tab.SETTINGS; render() }
        content.addView(t, lpm(8, 0))
    }
    if (C.pop) {
        // The yellow submarine sails past under the last note
        content.addView(Submarine(this).apply { onWave = { achieve("submarine") } }, lin(-1, dp(72)).apply { setMargins(0, dp(16), 0, 0) })
    }
    if (C.glam) {
        // Keep Driving: the convertible cruises past under the last note
        content.addView(DriveBy(this).apply { onHonk = { achieve("keep_driving") } }, lin(-1, dp(64)).apply { setMargins(0, dp(16), 0, 0) })
    }
    if (C.aero) {
        // A fish swims by under the last note
        content.addView(FishBy(this).apply { onWave = { achieve("gone_fishin") } }, lin(-1, dp(56)).apply { setMargins(0, dp(16), 0, 0) })
    }
    if (C.cosmic) {
        // A pig floats by under the last note
        content.addView(FlyingPig(this).apply { onWave = { achieve("pigs") } }, lin(-1, dp(64)).apply { setMargins(0, dp(16), 0, 0) })
    }
    Looks.cur?.strip?.let { st ->
        // A Look's little scene drifts by under the last note
        content.addView(st(this), lin(-1, dp(Looks.cur!!.stripDp)).apply { setMargins(0, dp(16), 0, 0) })
    }
    content.addView(space(88))
}

/** A centred pill on the home screen that opens a theme's own screen. */
private fun MainActivity.themePill(text: String, ic: Int, f: () -> Unit) {
    val go = pill(text, C.GEM, iconRes = ic)
    go.asButton(text)
    go.onTap { f() }
    content.addView(go, lin(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, -dp(8), 0, dp(16)) })
}

private fun MainActivity.meter() {
    val items = Codec.encode(notes.toList(), plugins.toSet(), cardPet())
    val used = Vault.estimate(items)
    val sz = Vault.sizes(items)
    val frac = used.toFloat() / maxSize
    val color = when { used > maxSize -> C.RED; frac >= 0.8f -> C.AMBER; else -> C.GEM }
    val f = frac.coerceIn(0f, 1f)
    val lk = Looks.cur
    if (lk != null) {
        content.addView(lk.meter(this, f, color), lpm(0, 6).apply { height = dp(lk.meterDp) })
    } else if (C.glam) {
        // A slice of watermelon: the flesh is the part of the card in use
        content.addView(MelonMeter(this, f, if (color == C.GEM) Color.parseColor("#e8476e") else color), lpm(0, 6).apply { height = dp(12) })
    } else if (C.term) {
        content.addView(tv(Rice.bar(f, 24) + " " + (frac * 100).toInt() + "%", 13f, color).apply { typeface = Typeface.MONOSPACE; isSingleLine = true }, lpm(0, 4))
    } else if (C.mmo) {
        content.addView(PackMeter(this, f), lpm(0, 6).apply { height = dp(18) })
    } else if (C.dig) {
        content.addView(OreBin(this, f), lpm(0, 6).apply { height = dp(14) })
    } else if (C.dual) {
        content.addView(PixelMeter(this, f), lpm(0, 6).apply { height = dp(12) })
    } else if (C.other) {
        content.addView(BlisterMeter(this, f), lpm(0, 6).apply { height = dp(16) })
    } else if (C.lab) {
        content.addView(LabMeter(this, f), lpm(0, 6).apply { height = dp(10) })
    } else if (C.drop) {
        content.addView(StockMeter(this, f), lpm(0, 6).apply { height = dp(14) })
    } else if (C.poly) {
        content.addView(PakMeter(this, f), lpm(0, 6).apply { height = dp(14) })
    } else if (C.meta) {
        content.addView(SwatchMeter(this, f), lpm(0, 6).apply { height = dp(12) })
    } else if (C.vintage) {
        content.addView(RulerMeter(this, f, color != C.GEM), lpm(0, 6).apply { height = dp(16) })
    } else if (C.funnies) {
        content.addView(PanelMeter(this, f), lpm(0, 6).apply { height = dp(14) })
    } else if (C.kawaii) {
        content.addView(BentoMeter(this, f), lpm(0, 6).apply { height = dp(18) })
    } else if (C.plaid) {
        // Ludicrous Speed: how much air is left
        content.addView(AirMeter(this, f), lpm(0, 6).apply { height = dp(12) })
    } else if (C.liminal) {
        // Backrooms: a fluorescent tube, lit as far as the card is full
        content.addView(TubeMeter(this, f, if (color == C.GEM) null else color), lpm(0, 6).apply { height = dp(14) })
    } else if (C.aero) {
        // Furtiger Aero: a glass tube filling with liquid
        content.addView(AquaMeter(this, f, if (color == C.GEM) Color.parseColor("#1fb0e8") else color), lpm(0, 6).apply { height = dp(14) })
    } else if (C.cosmic) {
        // Shine On: another brick in the wall for every bit of the card in use
        content.addView(BrickMeter(this, f, color), lpm(0, 6).apply { height = dp(14) })
    } else {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = shape(C.SURFACE2, 4) }
        line.addView(View(this).apply { background = shape(color, 4) }, lin(0, dp(8), f))
        line.addView(View(this), lin(0, dp(8), 1f - f))
        content.addView(line, lpm(0, 6))
    }
    val words = Features.wordsLeft(maxSize - used, sz[0], sz[1])
    val text = if (used > maxSize) "Over by ${used - maxSize} bytes. Trim notes to save."
    else (if (frac >= 0.8f) Personality.Say.ROOM_TIGHT else Personality.Say.ROOM).format((frac * 100).toInt(), words)
    content.addView(caption(text, if (used > maxSize) C.RED else C.TEXT_MUTED), lpm(0, 16))
}

private fun MainActivity.noteCard(n: Note): View {
    Looks.cur?.noteCard?.let { return it(this, n) }
    val b = card()
    b.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
    val top = row()
    top.addView(tv(n.title, if (Personality.MONO) 16f else T.CARD_TITLE_SP, C.TEXT, medium = true).apply {
        if (Personality.MONO) typeface = MONO_BOLD
        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
    }, lin(0, -2, 1f))
    val burn = isBurn(n)
    if (burn) top.addView(icon(R.drawable.ic_flame, 18, C.RED), lin(dp(18), dp(18)).apply { setMargins(dp(8), 0, 0, 0) })
    if (n.pinned && has('p')) top.addView(
        if (Looks.cur != null) icon(Looks.cur!!.pin, 18, null) else if (C.pop) icon(R.drawable.ic_strawberry, 18, null) else if (C.glam) icon(R.drawable.ic_cherry, 18, null)
        else if (C.cosmic) icon(R.drawable.ic_diamond, 18, null) else if (C.aero) icon(R.drawable.ic_droplet, 18, null)
        else if (C.liminal) icon(R.drawable.ic_exitsign, 18, null) else if (C.plaid) icon(R.drawable.ic_aircan, 18, null)
        else if (C.mmo) icon(R.drawable.ic_coins, 18, null) else if (C.dig) icon(R.drawable.ic_crystal, 18, null) else if (C.dual) icon(R.drawable.ic_pixelstar, 18, null)
        else if (C.vintage) icon(R.drawable.ic_stamp, 18, null) else if (C.funnies) icon(R.drawable.ic_pow, 18, null) else if (C.kawaii) icon(R.drawable.ic_onigiri, 18, null)
        else if (C.other) icon(R.drawable.ic_pill, 18, null) else if (C.lab) icon(R.drawable.ic_testbox, 18, null) else if (C.drop) icon(R.drawable.ic_tee, 18, null)
        else if (C.poly) icon(R.drawable.ic_polystar, 18, null) else if (C.meta) icon(R.drawable.ic_swatch, 18, null)
        else icon(R.drawable.ic_pin, 18, C.AMBER),
        lin(dp(18), dp(18)).apply { setMargins(dp(8), 0, 0, 0) })
    b.addView(top)
    if (burn) {
        val r = row()
        r.addView(icon(R.drawable.ic_flame, 14, C.TEXT_MUTED), lin(dp(14), dp(14)).apply { setMargins(0, 0, dp(6), 0) })
        r.addView(caption("Opens once · contents hidden"))
        b.addView(r, lpm(6, 0))
    } else {
        val preview = previewOf(n.text)
        if (preview.isNotEmpty()) b.addView(tv(preview, 14f, C.SUBTEXT).apply {
            maxLines = 2; ellipsize = TextUtils.TruncateAt.END
        }, lpm(4, 0))
        val pills = row()
        val total = Regex("(?m)^- \\[( |x|X)] ").findAll(n.text).count()
        val done = Regex("(?m)^- \\[[xX]] ").findAll(n.text).count()
        if (total > 0) pills.addView(pill("$done/$total done", C.GREEN), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (n.repeat != ' ' && has('r')) pills.addView(pill(if (n.repeat == 'd') "↻ Daily" else "↻ Weekly", C.AMBER), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) })
        if (has('t')) {
            val tags = n.tags
            tags.take(3).forEach { pills.addView(pill("#$it", C.GEM), lin(-2, -2).apply { setMargins(0, 0, dp(6), 0) }) }
            if (tags.size > 3) pills.addView(pill("+${tags.size - 3}", C.TEXT_MUTED))
        }
        if (pills.childCount > 0) b.addView(pills, lpm(10, 0))
    }
    b.asButton()
    b.onTap { openNote(n) }
    b.setOnLongClickListener { it.buzz(HapticFeedbackConstants.LONG_PRESS); noteActions(n); true }
    return b
}

/** Long-press on a card, or the editor's overflow. */
internal fun MainActivity.noteActions(n: Note) {
    val s = newSheet()
    s.add(tv(n.title, 18f, C.TEXT, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, 0, 8)
    fun after(msg: String?) {
        s.dismiss()
        if (screen == MainActivity.Screen.EDIT && editing === n) refreshEditorChrome() else render()
        if (msg != null) snack(msg)
    }
    fun rowItem(ic: Int, t: String, color: Int = C.TEXT, trailing: View? = null, f: () -> Unit): LinearLayout {
        val r = row()
        r.minimumHeight = dp(56)
        r.setPadding(dp(4), 0, dp(4), 0)
        r.background = ripple(null, T.R_SMALL)
        r.addView(icon(ic, 22, if (color == C.TEXT) C.GEM else color), lin(dp(22), dp(22)).apply { setMargins(dp(4), 0, dp(16), 0) })
        r.addView(tv(t, T.BODY_SP, color), lin(0, -2, 1f))
        if (trailing != null) r.addView(trailing)
        r.asButton()
        r.onTap { f() }
        s.add(r)
        return r
    }
    if (has('p')) rowItem(R.drawable.ic_pin, if (n.pinned) "Unpin" else "Pin") {
        n.pinned = !n.pinned; dirty = true
        if (n.pinned && C.pop) achieve("strawberry")
        if (n.pinned && C.glam) achieve("cherry")
        after(if (n.pinned) "Pinned" else "Unpinned")
    }
    rowItem(R.drawable.ic_arrow_up, "Move to top") {
        notes.remove(n); notes.add(0, n); dirty = true
        after("Moved to top")
    }
    rowItem(R.drawable.ic_copy, "Duplicate") {
        val text = if (editing === n) (editField?.text?.toString() ?: draft) else n.text
        val d = Note(text, n.pinned, n.burn, n.repeat, n.reset)
        val i = notes.indexOf(n)
        notes.add(if (i >= 0) i + 1 else notes.size, d)
        dirty = true
        after("Duplicated")
    }
    if (has('b')) {
        val sw = themedSwitch(n.burn).apply { isClickable = false; isFocusable = false; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        val r = rowItem(R.drawable.ic_flame, "Burn after reading", trailing = sw) {
            n.burn = !n.burn
            if (!n.burn && burnNote === n) burnNote = null
            dirty = true
            after(if (n.burn) "This note will burn the next time you open and close it." else "Burn turned off.")
        }
        r.contentDescription = "Burn after reading, ${if (n.burn) "on" else "off"}"
    }
    rowItem(R.drawable.ic_trash, "Delete", C.RED) { s.dismiss(); confirmDelete(n) }
    s.show()
}

private fun MainActivity.confirmDelete(n: Note) {
    val s = newSheet()
    s.add(tv("Delete this note?", 20f, C.TEXT, bold = true))
    s.add(tv("“${n.title}” is removed from the card the next time you save.", 14f, C.SUBTEXT), 4, 20)
    s.add(Btn(this, "Delete", Btn.DANGER, R.drawable.ic_trash).tap {
        s.dismiss()
        notes.remove(n)
        dirty = true
        if (editing === n) {
            editing = null; editField = null; burnNote = null
            hideKeyboard()
            screen = MainActivity.Screen.TAB
        }
        render()
        snack(Personality.Say.DELETED)
    }, 0, 8)
    s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

internal fun MainActivity.newNote() {
    if (!has('m')) { createNote(""); return }
    val s = newSheet()
    s.add(tv("New note", 20f, C.TEXT, bold = true), 0, 8)
    val icons = listOf(R.drawable.ic_pencil, R.drawable.ic_checkbox, R.drawable.ic_notes, R.drawable.ic_list)
    TEMPLATES.forEachIndexed { i, (name, text) ->
        val r = row()
        r.minimumHeight = dp(56)
        r.background = ripple(null, T.R_SMALL)
        r.setPadding(dp(4), 0, dp(4), 0)
        r.addView(icon(icons[i % icons.size], 22, C.GEM), lin(dp(22), dp(22)).apply { setMargins(dp(4), 0, dp(16), 0) })
        r.addView(tv(name, T.BODY_SP, C.TEXT), lin(0, -2, 1f))
        r.asButton()
        r.onTap { s.dismiss(); createNote(text) }
        s.add(r)
    }
    s.show()
}

internal fun MainActivity.createNote(text: String) {
    val n = Note(text)
    n.isNew = true
    notes.add(n)
    openNote(n, fresh = true)
}

internal fun MainActivity.openNote(n: Note, fresh: Boolean = false) {
    editing = n
    draft = n.text
    burnNote = if (isBurn(n)) n else null
    screen = MainActivity.Screen.EDIT
    render()
    if (fresh) editField?.let { focusNew(it) }
}

// ==================================================================== search tab

private fun highlight(s: String, q: String): CharSequence {
    if (q.isEmpty()) return s
    val sp = SpannableString(s)
    val low = s.lowercase()
    val ql = q.lowercase()
    var i = low.indexOf(ql)
    while (i >= 0) {
        sp.setSpan(BackgroundColorSpan(C.alpha(C.GEM, 0.3f)), i, i + ql.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(ForegroundColorSpan(C.TEXT), i, i + ql.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        i = low.indexOf(ql, i + ql.length)
    }
    return sp
}

internal fun MainActivity.searchTab() {
    header("search")
    if (cardState != 3) {
        val b = card(pad = T.S5).apply { gravity = Gravity.CENTER_HORIZONTAL }
        b.addView(icon(R.drawable.ic_lock, 32, C.AMBER), lin(dp(32), dp(32)))
        b.addView(tv("Unlock a card to search it.", 15f, C.SUBTEXT).apply { gravity = Gravity.CENTER }, lpm(10, 0))
        content.addView(b, lpm())
        return
    }
    val f = Field(this, Personality.Say.SEARCH_HINT, R.drawable.ic_search, clearable = true)
    f.edit.setText(query)
    f.edit.setSelection(f.edit.text.length)
    content.addView(f, lpm(0, 16))
    val results = col()
    content.addView(results, lpm())
    fun openTag(t: String) {
        if (has('t')) { filterTag = t; tab = MainActivity.Tab.NOTES; hideKeyboard(); render() }
        else { f.edit.setText("#$t"); f.edit.setSelection(f.edit.text.length) }
    }
    fun refresh() {
        results.removeAllViews()
        val q = query.trim()
        if (q.isEmpty()) {
            results.addView(tv(Personality.Say.SEARCH_START, 15f, C.SUBTEXT), lpm(4, 10))
            val recent = notes.filter { !isBurn(it) }.flatMap { it.tags }.distinct().take(3)
            if (recent.isNotEmpty()) results.addView(chipRow(recent.map { t -> chip("#$t") { openTag(t) } }))
            return
        }
        val bare = q.removePrefix("#").lowercase()
        val tags = notes.filter { !isBurn(it) }.flatMap { it.tags }.distinct().filter { bare.isNotEmpty() && it.lowercase().contains(bare) }
        val ql = q.lowercase()
        // A burn note matches on its title only, and never shows a body snippet.
        val hits = notes.filter { n -> if (isBurn(n)) n.title.lowercase().contains(ql) else n.text.lowercase().contains(ql) }
        if (tags.isEmpty() && hits.isEmpty()) {
            if (C.pop) results.addView(icon(R.drawable.ic_submarine, 48, null), lin(dp(72), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.glam) results.addView(icon(R.drawable.ic_melon, 48, null), lin(dp(56), dp(56)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.cosmic) results.addView(icon(R.drawable.ic_pig, 48, null), lin(dp(72), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.aero) results.addView(icon(R.drawable.ic_fish, 48, null), lin(dp(64), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.liminal) results.addView(icon(R.drawable.ic_backcat, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.dig) results.addView(icon(R.drawable.ic_crystal, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.dual) results.addView(icon(R.drawable.ic_dualcat, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.funnies) results.addView(icon(R.drawable.ic_pow, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.kawaii) results.addView(icon(R.drawable.ic_onigiri, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            if (C.plaid) results.addView(icon(R.drawable.ic_comb, 48, null), lin(dp(64), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) })
            Looks.cur?.let { results.addView(icon(it.logo, 48, null), lin(dp(48), dp(48)).apply { setMargins(0, dp(12), 0, dp(4)) }) }
            results.addView(tv(Personality.Say.SEARCH_NONE.format(q), 15f, C.SUBTEXT), lpm(4, 0))
            return
        }
        if (tags.isNotEmpty()) {
            results.addView(label("Tags"), lpm(0, 4))
            results.addView(chipRow(tags.map { t -> chip("#$t") { openTag(t) } }), lpm(0, 12))
        }
        if (hits.isNotEmpty()) {
            results.addView(label("Notes"), lpm(0, 8))
            hits.forEach { n ->
                val b = card()
                b.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
                b.addView(tv(highlight(n.title, q), T.CARD_TITLE_SP, C.TEXT, medium = true).apply {
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                })
                if (isBurn(n)) {
                    b.addView(caption("Opens once · contents hidden"), lpm(4, 0))
                } else {
                    val line = n.text.split("\n").drop(1).firstOrNull { it.lowercase().contains(ql) }
                    val snip = line?.let { stripMd(it) }.orEmpty()
                    if (snip.isNotEmpty()) b.addView(tv(highlight(snip, q), 14f, C.SUBTEXT).apply {
                        maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                    }, lpm(4, 0))
                }
                b.asButton()
                b.onTap { hideKeyboard(); openNote(n) }
                results.addView(b, lpm(0, 10))
            }
        }
    }
    f.onChange { query = it; refresh() }
    refresh()
    showKeyboard(f.edit)
}

// ==================================================================== plugins tab

internal fun MainActivity.pluginsTab() {
    header("plugins")
    content.addView(label("On this card"), lpm(0, 2))
    content.addView(caption("Travels with the card. Uses a few bytes."), lpm(0, 10))
    CARD_PLUGINS.forEach { content.addView(pluginRow(it, onCard = true), lpm(0, 10)) }
    content.addView(label("In this app"), lpm(14, 2))
    content.addView(caption("Stays on this phone. Uses no card space."), lpm(0, 10))
    APP_PLUGINS.forEach { content.addView(pluginRow(it, onCard = false), lpm(0, 10)) }
}

private fun MainActivity.pluginRow(p: Plugin, onCard: Boolean): View {
    val r = row()
    r.setPadding(dp(16), dp(14), dp(12), dp(14))
    r.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
    val tile = FrameLayout(this).apply { background = shape(C.SURFACE2, T.R_SMALL) }
    tile.addView(icon(p.icon, 22, C.GEM), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
    r.addView(tile, lin(dp(40), dp(40)).apply { setMargins(0, 0, dp(14), 0) })
    val c = col()
    c.addView(tv(p.name, T.BODY_SP, C.TEXT, medium = true))
    c.addView(caption(p.desc))
    r.addView(c, lin(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
    val locked = onCard && cardState != 3
    if (locked) {
        r.alpha = 0.5f
        r.addView(icon(R.drawable.ic_lock, 20, C.MUTED), lin(dp(20), dp(20)).apply { setMargins(dp(8), 0, dp(8), 0) })
        r.asButton("${p.name}, locked")
        r.onTap { snack("Unlock a card to change these.") }
        return r
    }
    val sw = themedSwitch(if (onCard) p.key in plugins else p.key in appPlugins)
    sw.contentDescription = p.name
    sw.setOnCheckedChangeListener { v, on ->
        v.buzz()
        if (onCard) {
            if (on) plugins.add(p.key) else plugins.remove(p.key)
            dirty = true
            updateUnsavedBar()
            snack("${p.name} ${if (on) "on" else "off"}. Save to card to keep it.")
        } else {
            if (on) appPlugins.add(p.key) else appPlugins.remove(p.key)
            prefs.edit().putString("plugins", appPlugins.joinToString("")).apply()
            snack("${p.name} ${if (on) "on" else "off"}.")
        }
    }
    r.addView(sw)
    r.setOnClickListener { sw.toggle() }
    return r
}

// ==================================================================== settings tab

private class Group(val ctx: MainActivity) {
    val rows = mutableListOf<View>()
}

private fun MainActivity.group(t: String, build: Group.() -> Unit) {
    val g = Group(this)
    g.build()
    content.addView(label(t), lpm(6, 8))
    val c = col()
    c.background = shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1)
    c.clipToOutline = true
    g.rows.forEachIndexed { i, v ->
        if (i > 0) c.addView(hairline(56))
        c.addView(v, lin(-1, -2))
    }
    content.addView(c, lpm(0, 16))
}

private fun Group.item(ic: Int, t: String, color: Int = C.TEXT, trailing: View? = null, onClick: (() -> Unit)?): LinearLayout {
    val a = ctx
    val r = a.row()
    r.minimumHeight = a.dp(56)
    r.setPadding(a.dp(16), 0, a.dp(12), 0)
    r.background = a.ripple(null, 0)
    r.addView(a.icon(ic, 24, if (color == C.TEXT) C.GEM else color), lin(a.dp(24), a.dp(24)).apply { setMargins(0, 0, a.dp(16), 0) })
    r.addView(a.tv(t, T.BODY_SP, color), lin(0, -2, 1f))
    if (trailing != null) r.addView(trailing)
    if (onClick != null) {
        r.asButton()
        r.onTap { onClick() }
    }
    rows.add(r)
    return r
}

private fun Group.chevronItem(ic: Int, t: String, color: Int = C.TEXT, value: View? = null, onClick: () -> Unit) {
    val a = ctx
    val tr = a.row()
    if (value != null) tr.addView(value)
    tr.addView(a.icon(R.drawable.ic_chevron, 18, C.MUTED), lin(a.dp(18), a.dp(18)).apply { setMargins(a.dp(6), 0, 0, 0) })
    item(ic, t, color, tr, onClick)
}

private fun Group.switchItem(ic: Int, t: String, on: Boolean, f: (Switch, Boolean) -> Unit) {
    val a = ctx
    val sw = a.themedSwitch(on)
    sw.contentDescription = t
    sw.setOnCheckedChangeListener { v, c -> v.buzz(); f(sw, c) }
    val r = item(ic, t, trailing = sw, onClick = null)
    r.setOnClickListener { sw.toggle() }
}

internal fun MainActivity.settingsTab() {
    header("settings")
    val id = cardId
    group("This card") {
        if (cardState != 3 || id == null) {
            item(R.drawable.ic_nfc, if (cardState == 3) "This phone can't tell this card apart" else "Unlock a card to see its settings", C.TEXT_MUTED, onClick = null)
        } else {
            chevronItem(R.drawable.ic_pencil, "Name", value = ctx.caption(Cards.name(ctx, id) ?: Personality.Say.UNNAMED_CARD)) { renameSheet() }
            var quiet = false
            switchItem(R.drawable.ic_fingerprint, "Fingerprint unlock", PassVault.hasOwn(ctx, id)) { sw, on ->
                if (quiet) return@switchItem
                fun snapBack(v: Boolean) { quiet = true; sw.isChecked = v; quiet = false }
                if (on) savePasswordFlow { ok -> if (!ok) snapBack(false) }
                else {
                    PassVault.forget(ctx, id)
                    Cards.setFpDeclined(ctx, id, true)
                    snack("Fingerprint unlock is off for this card.")
                }
            }
            val last = Cards.lastBackup(ctx, id)
            val value = ctx.caption(if (last == 0L) Personality.Say.BACKUP_NEVER else shortDate(last))
            chevronItem(R.drawable.ic_copy, Personality.Say.BACKUP_ROW, value = value) { startBackup() }
            if (last != 0L && Cards.lastSaved(ctx, id) > last) {
                item(R.drawable.ic_info, Personality.Say.BACKUP_STALE, C.TEXT_MUTED, onClick = null)
            }
            chevronItem(R.drawable.ic_key, "Change password") { changePasswordSheet() }
        }
    }
    group("Security") {
        switchItem(R.drawable.ic_eye_off, "Hide from screenshots", secureOn()) { _, on ->
            prefs.edit().putBoolean("secure", on).apply()
            applySecure()
            snack(if (on) "Screenshots and Recents previews are blocked." else "Screenshots are allowed.")
        }
    }
    group("Look") {
        val cur = prefs.getInt("theme", 0).coerceIn(0, C.THEMES.lastIndex)
        val v = ctx.row()
        v.addView(ctx.caption(C.THEMES[cur].name), lin(-2, -2).apply { setMargins(0, 0, ctx.dp(8), 0) })
        v.addView(View(ctx).apply { background = ctx.oval(C.GEM) }, lin(ctx.dp(12), ctx.dp(12)).apply { setMargins(0, 0, ctx.dp(4), 0) })
        v.addView(View(ctx).apply { background = ctx.oval(C.AMBER) }, lin(ctx.dp(12), ctx.dp(12)))
        chevronItem(R.drawable.ic_paw, "Cat-eye theme", value = v) { themeSheet() }
        val got = Achievements.unlockedCount(ctx)
        chevronItem(R.drawable.ic_trophy, "Achievements", value = ctx.caption("$got / ${Personality.ACHIEVEMENTS.size}")) { achievementsSheet() }
        switchItem(R.drawable.ic_apps, "App icon matches theme", prefs.getBoolean("match_icon", LauncherIcon.DEFAULT_ON)) { _, on ->
            prefs.edit().putBoolean("match_icon", on).apply()
            snack(if (on) "The icon changes when you leave the app." else "Back to the classic icon when you leave the app.")
        }
        if (C.paper) {
            switchItem(R.drawable.ic_eye, "Page-turn flash", prefs.getBoolean("paper_flash", Personality.PAPER_FLASH)) { _, on ->
                prefs.edit().putBoolean("paper_flash", on).apply()
            }
        }
        if (C.ritual) chevronItem(R.drawable.ic_flame, Personality.Say.ALTAR, value = ctx.caption("${Altar.heard(ctx).size} / ${Altar.total}")) { openAltar() }
        if (C.festive) {
            switchItem(R.drawable.ic_sparkle, "Snow", prefs.getBoolean("snow", Personality.SNOW)) { _, on ->
                prefs.edit().putBoolean("snow", on).apply()
                updateSnow()
            }
        }
        if (C.glam) {
            switchItem(R.drawable.ic_sparkle, "Glitter", prefs.getBoolean("glitter", Personality.GLITTER)) { _, on ->
                prefs.edit().putBoolean("glitter", on).apply()
                updateSnow()
            }
        }
        if (C.cosmic) {
            switchItem(R.drawable.ic_sparkle, "Stars", prefs.getBoolean("stars", Personality.STARS)) { _, on ->
                prefs.edit().putBoolean("stars", on).apply()
                updateSnow()
            }
            // Only once you've found it
            if (DarkSide.found(ctx)) chevronItem(R.drawable.ic_moon, Personality.Say.DARK_SIDE) { openDarkSide() }
        }
        if (C.aero) {
            switchItem(R.drawable.ic_sparkle, "Bubbles and clouds", prefs.getBoolean("aero_motion", Personality.AERO_MOTION)) { _, on ->
                prefs.edit().putBoolean("aero_motion", on).apply()
                render()
            }
            chevronItem(R.drawable.ic_fish, Personality.Say.AQUARIUM) { openAquarium() }
        }
        if (C.liminal) {
            switchItem(R.drawable.ic_sparkle, "Flickering lights", prefs.getBoolean("flicker", Personality.FLICKER)) { _, on ->
                prefs.edit().putBoolean("flicker", on).apply()
                render()
            }
            // Only once you've found it
            if (Noclip.found(ctx)) chevronItem(R.drawable.ic_cards, Personality.Say.NOCLIP) { openNoclip() }
        }
        if (C.term) chevronItem(R.drawable.ic_keyboard, Personality.Say.TERMINAL) { openTerminal() }
        if (C.mmo) chevronItem(R.drawable.ic_trophy, Personality.Say.SKILLS) { openSkills() }
        if (C.dig) chevronItem(R.drawable.ic_flame, Personality.Say.MINE) { openMine() }
        if (C.dual) chevronItem(R.drawable.ic_pencil, Personality.Say.DOODLE) { openDoodle() }
        if (C.vintage) chevronItem(R.drawable.ic_bold, Personality.Say.TELEGRAPH) { openTelegraph() }
        if (C.lab) chevronItem(R.drawable.ic_check, Personality.Say.TEST) { openTest() }
        Looks.cur?.pill?.let { pl -> chevronItem(pl.icon, pl.label) { pl.go(ctx) } }
        if (C.drop) chevronItem(R.drawable.ic_pencil, Personality.Say.DESIGN_LAB) { openLab() }
        if (C.meta) chevronItem(R.drawable.ic_sliders, Personality.Say.META) { openMeta() }
        if (C.kawaii) {
            switchItem(R.drawable.ic_sparkle, "Cherry blossom", prefs.getBoolean("sakura", true)) { _, on ->
                prefs.edit().putBoolean("sakura", on).apply()
                updateSnow()
            }
            chevronItem(R.drawable.ic_sparkle, Personality.Say.OMIKUJI) { openOmikuji() }
        }
        if (C.plaid) {
            switchItem(R.drawable.ic_sparkle, "Warp stars", prefs.getBoolean("warp", true)) { _, on ->
                prefs.edit().putBoolean("warp", on).apply()
                render()
            }
            chevronItem(R.drawable.ic_lock, Personality.Say.AIR_SHIELD) { if (prefs.getBoolean("cockpit_found", false)) openCockpit() else airShieldSheet() }
        }
    }
    group("Friends") {
        val n = Friends.list(ctx).size
        chevronItem(R.drawable.ic_friends, "Friends", value = ctx.caption(if (!Friends.on(ctx)) "Off" else if (n == 1) "1 friend" else "$n friends")) { openFriends() }
    }
    group("Editor") {
        switchItem(R.drawable.ic_keyboard, "Keyboard suggestions", suggestOn()) { _, on ->
            prefs.edit().putBoolean("suggest", on).apply()
            snack(if (on) "Keyboard suggestions on in the editor." else "Keyboard suggestions off in the editor.")
        }
    }
    group("Cards") {
        chevronItem(R.drawable.ic_trash, "Wipe a card", C.RED) { wipeSheet() }
    }
    group(Personality.Say.HELP) {
        chevronItem(R.drawable.ic_help, Personality.Say.REPLAY_TOUR) { tutStep = 0; tutDir = 0; screen = MainActivity.Screen.TUTORIAL; render() }
    }
    content.addView(caption(Personality.Say.FOOTER.format(versionName)).apply { gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE }, lpm(4, 8))
}

private fun shortDate(ms: Long): String =
    java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        .format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))

/** Cat eyes you can pet (touch and hold). */
internal fun MainActivity.petEyes(mood: Int): CatEyes = CatEyes(this).apply {
    this.mood = mood
    pettable = true
    onPet = { petted() }
}

/** The card's name above the capacity meter; tap to rename. */
private fun MainActivity.cardRow() {
    val id = cardId ?: return
    val r = row()
    r.minimumHeight = dp(T.TOUCH)
    r.background = ripple(null, T.R_SMALL)
    r.addView(icon(R.drawable.ic_nfc, 16, C.TEXT_MUTED), lin(dp(16), dp(16)).apply { setMargins(0, 0, dp(8), 0) })
    val nm = Cards.name(this, id)
    if (C.glam) {
        // Disco, Occasionally: the card's name on a concert ticket
        r.addView(ticketStub(nm ?: Personality.Say.UNNAMED_CARD).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lin(-2, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        r.addView(View(this), lin(0, 1, 1f))
    } else if (C.pop) {
        // Merseybeat: the card's name on a street sign
        r.addView(streetSign(nm ?: Personality.Say.UNNAMED_CARD, Personality.Say.STREET_DISTRICT).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lin(-2, -2).apply { setMargins(0, dp(4), 0, dp(4)) })
        r.addView(View(this), lin(0, 1, 1f))
    } else r.addView(tv(nm ?: Personality.Say.UNNAMED_CARD, 14f, if (nm != null) C.SUBTEXT else C.TEXT_MUTED).apply { typeface = TAG_FONT }, lin(0, -2, 1f))
    r.addView(icon(R.drawable.ic_pencil, 16, C.MUTED), lin(dp(16), dp(16)))
    r.asButton(if (nm != null) "Card name: $nm. Rename" else "Name this card")
    r.onTap { renameSheet() }
    content.addView(r, lpm(0, 2))
}

internal fun MainActivity.renameSheet() {
    val id = cardId ?: return
    val s = newSheet()
    s.add(tv("Name this card", 20f, C.TEXT, bold = true).apply { typeface = HEAD }, 0, 4)
    s.add(tv("Only this phone knows the name. It shows on the lock screen and above your notes.", 14f, C.SUBTEXT), 0, 14)
    val f = Field(this, "Wallet card, Journal…", R.drawable.ic_nfc)
    f.edit.setText(Cards.name(this, id) ?: "")
    f.edit.setSelection(f.edit.text.length)
    s.add(f, 0, 14)
    fun go() {
        Cards.setName(this, id, f.value)
        if (f.value.isNotBlank()) achieve("named")
        if (C.pop && f.value.lowercase().replace(Regex("\\s+"), " ").contains("penny lane")) achieve("penny_lane")
        if (C.glam && Regex("kiwi|watermelon|cherry|cherries|grape|sushi").containsMatchIn(f.value.lowercase())) achieve("kiwi")
        s.dismiss()
        hideKeyboard()
        render()
    }
    f.onDone = { go() }
    s.add(Btn(this, "Save name", Btn.PRIMARY).tap { go() })
    s.focus(f.edit)
    s.show()
}

private fun MainActivity.achievementsSheet() {
    val s = newSheet()
    val got = Achievements.unlockedCount(this)
    s.add(tv("Achievements", 20f, C.TEXT, bold = true).apply { typeface = HEAD })
    s.add(caption("$got of ${Personality.ACHIEVEMENTS.size} unlocked"), 2, 12)
    Personality.ACHIEVEMENTS.forEach { a ->
        val on = Achievements.has(this, a.key)
        val r = row()
        r.minimumHeight = dp(56)
        r.addView(icon(if (on) R.drawable.ic_trophy else R.drawable.ic_lock, 22, if (on) C.AMBER else C.MUTED),
            lin(dp(22), dp(22)).apply { setMargins(dp(4), 0, dp(14), 0) })
        val c = col()
        c.addView(tv(a.shown, T.BODY_SP, if (on) C.TEXT else C.TEXT_MUTED, medium = true))
        c.addView(caption(a.desc))
        r.addView(c, lin(0, -2, 1f).apply { setMargins(0, dp(6), 0, dp(6)) })
        r.contentDescription = "${a.shown}, ${if (on) "unlocked" else "locked"}. ${a.desc}"
        r.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        s.add(r)
    }
    s.show()
}

private fun MainActivity.themeSheet() {
    val s = newSheet()
    s.add(tv("Cat-eye theme", 20f, C.TEXT, bold = true), 0, 8)
    val cur = prefs.getInt("theme", 0).coerceIn(0, C.THEMES.lastIndex)
    val byName = C.THEMES.withIndex().associate { it.value.name to it.index }
    val grouped = Personality.THEME_GROUPS.map { (g, names) -> g to names.mapNotNull { byName[it] } }
    val leftover = C.THEMES.indices.filter { i -> grouped.none { i in it.second } }
    (grouped + (if (leftover.isEmpty()) emptyList() else listOf("More" to leftover))).forEach { (group, idx) ->
    s.add(label(group), 16, 4)
    idx.forEach { i -> val t = C.THEMES[i]
        val r = row()
        r.minimumHeight = dp(64)
        r.background = ripple(null, T.R_SMALL)
        r.setPadding(dp(4), 0, dp(8), 0)
        val tile = FrameLayout(this).apply { background = shape(Color.parseColor(t.bg), 12, C.HAIRLINE, 1) }
        val dots = row().apply { gravity = Gravity.CENTER }
        dots.addView(View(this).apply { background = oval(Color.parseColor(t.accent)) }, lin(dp(10), dp(10)).apply { setMargins(0, 0, dp(4), 0) })
        dots.addView(View(this).apply { background = oval(Color.parseColor(t.eye)) }, lin(dp(10), dp(10)))
        tile.addView(dots, FrameLayout.LayoutParams(-1, -1))
        r.addView(tile, lin(dp(40), dp(40)).apply { setMargins(0, 0, dp(14), 0) })
        val words = col()
        words.addView(tv(t.name, T.BODY_SP, C.TEXT))
        val desc = Personality.THEME_DESC[t.name]
        if (desc != null) words.addView(caption(desc))
        r.addView(words, lin(0, -2, 1f).apply { setMargins(0, dp(6), dp(8), dp(6)) })
        if (i == cur) r.addView(icon(R.drawable.ic_check, 22, C.GEM), lin(dp(22), dp(22)))
        r.asButton((if (i == cur) "${t.name}, selected" else t.name) + (desc?.let { ". $it" } ?: ""))
        r.onTap { s.dismiss(); if (i != cur) applyTheme(i) }
        s.add(r)
    }
    }
    s.show()
}

private fun MainActivity.changePasswordSheet() {
    if (cardState != 3 || pass == null) { snack("Unlock a card first."); return }
    val s = newSheet()
    s.add(tv("Change password", 20f, C.TEXT, bold = true))
    s.add(tv("The new password is used the next time you save.", 14f, C.SUBTEXT), 4, 16)
    val cur = Field(this, "Current password", R.drawable.ic_key, secret = true)
    val curErr = tv("Current password is wrong", 13f, C.RED).apply { visibility = View.GONE }
    val nw = Field(this, "New password (8+ characters)", R.drawable.ic_key, secret = true)
    val meter = StrengthMeter(this)
    val cf = Field(this, "Confirm new password", R.drawable.ic_key, secret = true)
    val match = matchLine()
    val go = Btn(this, "Change password", Btn.PRIMARY, R.drawable.ic_lock)
    go.setOn(false)
    s.add(cur); s.add(curErr, 6, 0)
    s.add(nw, 12, 0); s.add(meter, 8, 0)
    s.add(cf, 12, 0); s.add(match, 6, 0)
    s.add(go, 20, 8)
    s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
    fun valid() = cur.value.isNotEmpty() && nw.value.length >= 8 && nw.value == cf.value
    fun check() { meter.update(nw.value); setMatch(match, nw.value, cf.value); go.setOn(valid()) }
    fun apply() {
        if (!valid()) return
        if (cur.value != pass) {
            cur.error = true
            curErr.visibility = View.VISIBLE
            root.buzz(HapticFeedbackConstants.REJECT)
            return
        }
        pass = nw.value
        passChanged = true
        dirty = true
        s.dismiss()
        hideKeyboard()
        render()
        snack(Personality.Say.PASSWORD_SET)
    }
    cur.onChange { if (cur.error) { cur.error = false; curErr.visibility = View.GONE }; check() }
    nw.onChange { check() }
    cf.onChange { check() }
    cur.onDone = { nw.edit.requestFocus() }
    nw.onDone = { cf.edit.requestFocus() }
    cf.onDone = { apply() }
    go.tap { apply() }
    s.show()
}

internal fun MainActivity.wipeSheet() {
    val s = newSheet()
    val head = row()
    head.addView(icon(R.drawable.ic_trash, 24, C.RED), lin(dp(24), dp(24)).apply { setMargins(0, 0, dp(10), 0) })
    head.addView(tv(Personality.Say.WIPE_TITLE, 20f, C.RED, bold = true).apply { typeface = HEAD })
    s.add(head)
    s.add(tv(Personality.Say.WIPE_SUB, 14f, C.SUBTEXT), 6, 0)
    if (hasUnsaved()) s.add(noteRow("Changes that aren't on a card yet will be dropped too."), 10, 0)
    s.add(HoldButton(this, "Hold to wipe") { s.dismiss(); main.post { startWipe() } }, 20, 8)
    s.add(caption("Hold the button for about a second.").apply { gravity = Gravity.CENTER }, 0, 8)
    s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

// ==================================================================== tutorial

internal fun MainActivity.tutorial() {
    val step = STEPS[tutStep]
    val c = col().apply { gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(4), dp(40), dp(4), dp(16)) }
    if (tutStep == 0) {
        if (Personality.CAT_EYES) {
            c.addView(petEyes(CatEyes.WATCH), lin(dp(260), dp(120)).apply { setMargins(0, dp(40), 0, dp(40)) })
        } else {
            c.addView(icon(R.drawable.ic_ear_mark, 120, null), lin(dp(120), dp(120)).apply { setMargins(0, dp(40), 0, dp(40)) })
        }
    } else {
        val circ = FrameLayout(this).apply { background = oval(C.SURFACE) }
        circ.addView(icon(step.icon, 96, C.GEM), FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER))
        c.addView(circ, lin(dp(160), dp(160)).apply { setMargins(0, dp(20), 0, dp(20)) })
    }
    c.addView(tv(step.title, 24f, C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD }, lpm(24, 10))
    c.addView(tv(step.body, 16f, C.SUBTEXT).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) }, lpm())
    val dots = row().apply { gravity = Gravity.CENTER }
    STEPS.indices.forEach { i ->
        val on = i == tutStep
        dots.addView(View(this).apply { background = shape(if (on) C.AMBER else C.SURFACE2, 4) },
            lin(dp(if (on) 20 else 8), dp(8)).apply { setMargins(dp(4), 0, dp(4), 0) })
    }
    dots.contentDescription = "Step ${tutStep + 1} of ${STEPS.size}"
    c.addView(dots, lpm(28, 0))
    fun go(d: Int) {
        val n = tutStep + d
        if (n < 0) return
        if (n > STEPS.lastIndex) { finishTutorial(); return }
        tutStep = n; tutDir = d; render()
    }
    val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (abs(velocityX) < abs(velocityY) || abs(velocityX) < 600) return false
            go(if (velocityX < 0) 1 else -1)
            return true
        }
    })
    c.setOnTouchListener { _, e -> gd.onTouchEvent(e); true }
    content.addView(c, lin(-1, -1))
    if (tutDir != 0) {
        c.translationX = dpf(48f) * tutDir
        c.alpha = 0f
        c.animate().translationX(0f).alpha(1f).setDuration(200).setInterpolator(DecelerateInterpolator()).start()
        tutDir = 0
    }
    val r = row()
    r.setPadding(dp(T.SIDE), dp(12), dp(T.SIDE), dp(16))
    r.addView(Btn(this, "Skip", Btn.QUIET).tap { finishTutorial() }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    val last = tutStep == STEPS.lastIndex
    r.addView(Btn(this, if (last) "Get started" else "Next", Btn.PRIMARY, R.drawable.ic_paw).tap { go(1) },
        lin(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
    bar.addView(r)
}

internal fun MainActivity.finishTutorial() {
    prefs.edit().putBoolean("seen_tut", true).putBoolean("seen_friends_news", true).apply()
    screen = MainActivity.Screen.TAB
    tab = MainActivity.Tab.NOTES
    render()
    val pc = pendingCard
    pendingCard = null
    if (pc != null) onCardArrived(pc.p, pc.foreign, null, pc.id, pc.ext)
}

// ==================================================================== flashcards

internal fun MainActivity.startCards(only: List<Pair<String, String>>? = null) {
    val src = only ?: Features.cards(notes)
    if (src.isEmpty()) { snack("Add lines like Question :: Answer to a note first."); return }
    deck = src.shuffled().toMutableList()
    missed.clear()
    deckI = 0; shown = false; got = 0
    screen = MainActivity.Screen.CARDS
    render()
}

internal fun MainActivity.cardsScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { screen = MainActivity.Screen.TAB; render() })
    head.addView(screenTitle("flashcards").apply { textSize = 24f }, lin(0, -2, 1f))
    head.addView(tv("${minOf(deckI + 1, deck.size)} / ${deck.size}", 14f, C.TEXT_MUTED).apply { typeface = Typeface.MONOSPACE })
    content.addView(head, lpm(0, 8))
    val prog = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = shape(C.SURFACE2, 2) }
    val frac = if (deck.isEmpty()) 0f else deckI.toFloat() / deck.size
    prog.addView(View(this).apply { background = shape(C.GEM, 2) }, lin(0, dp(4), frac))
    prog.addView(View(this), lin(0, dp(4), 1f - frac))
    content.addView(prog, lpm(0, 20))
    if (deckI >= deck.size) {
        val b = col().apply { gravity = Gravity.CENTER_HORIZONTAL }
        b.addView(ScoreRing(this, got, deck.size), lin(dp(150), dp(150)))
        b.addView(tv(if (got == deck.size) "Perfect run!" else "Done!", 24f, C.TEXT, bold = true), lpm(16, 4).apply { width = -2 })
        b.addView(tv("You got $got of ${deck.size}.", 16f, C.SUBTEXT), lpm().apply { width = -2 })
        content.addView(b, lpm(8, 24))
        content.addView(Btn(this, "Study again", Btn.PRIMARY, R.drawable.ic_cards).tap { startCards() }, lpm(0, 8))
        if (missed.isNotEmpty()) {
            val m = missed.toList()
            content.addView(Btn(this, "Study missed only (${m.size})", Btn.QUIET).tap { startCards(m) }, lpm(0, 8))
        }
        content.addView(Btn(this, "Back to notes", Btn.QUIET).tap { screen = MainActivity.Screen.TAB; render() }, lpm())
        return
    }
    val (q, a) = deck[deckI]
    val fc = col().apply {
        gravity = Gravity.CENTER
        minimumHeight = dp(240)
        setPadding(dp(24), dp(28), dp(24), dp(28))
        background = shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1)
        cameraDistance = 8000 * resources.displayMetrics.density
    }
    fc.addView(tv(q, 22f, C.TEXT, bold = true).apply { gravity = Gravity.CENTER }, lpm())
    val line = hairline()
    val ans = tv(a, 20f, C.GEM).apply { gravity = Gravity.CENTER }
    val hint = caption("Tap to flip").apply { gravity = Gravity.CENTER }
    fc.addView(line, lin(-1, dp(1)).apply { setMargins(0, dp(20), 0, dp(20)) })
    fc.addView(ans, lpm())
    fc.addView(hint, lpm(20, 0))
    val btns = row()
    btns.addView(Btn(this, "Missed it", Btn.QUIET).tap { nextCard(false) }, lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    btns.addView(Btn(this, "Got it", Btn.GREEN, R.drawable.ic_check).tap { nextCard(true) }, lin(0, -2, 1f).apply { setMargins(dp(6), 0, 0, 0) })
    fun paint() {
        line.visibility = if (shown) View.VISIBLE else View.GONE
        ans.visibility = if (shown) View.VISIBLE else View.GONE
        hint.visibility = if (shown) View.GONE else View.VISIBLE
        btns.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        fc.contentDescription = if (shown) "$q. Answer: $a" else "$q. Double-tap to show the answer."
    }
    paint()
    fun flip() {
        fc.animate().rotationY(90f).setDuration(150).withEndAction {
            shown = !shown
            paint()
            fc.rotationY = -90f
            fc.animate().rotationY(0f).setDuration(150).start()
        }.start()
    }
    val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onSingleTapUp(e: MotionEvent): Boolean { fc.buzz(); flip(); return true }
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (abs(velocityX) < abs(velocityY) || abs(velocityX) < 600) return false
            val ok = velocityX > 0
            fc.animate().translationX(if (ok) fc.width.toFloat() else -fc.width.toFloat()).alpha(0f).setDuration(180)
                .withEndAction { nextCard(ok) }.start()
            return true
        }
    })
    fc.setOnTouchListener { _, e -> gd.onTouchEvent(e); true }
    fc.asButton()
    fc.setOnClickListener { flip() }
    content.addView(fc, lpm(0, 16))
    content.addView(btns, lpm())
    content.addView(caption("Swipe right if you got it, left if you missed it.").apply { gravity = Gravity.CENTER }, lpm(14, 0))
}

private fun MainActivity.nextCard(ok: Boolean) {
    if (deckI >= deck.size) return
    if (ok) got++ else missed.add(deck[deckI])
    deckI++
    if (deckI >= deck.size && got == deck.size && deck.size >= 3) achieve("perfect")
    shown = false
    render()
}

// ==================================================================== kanban

internal fun MainActivity.boardScreen() {
    val n = boardNote
    if (n == null) { screen = MainActivity.Screen.TAB; render(); return }
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { openNote(n) })
    head.addView(tv(n.title, 22f, C.TEXT, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 4))
    content.addView(caption("Tap to move right · Hold to move left"), lpm(0, 14))
    val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val hs = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        clipToPadding = false
        addView(r)
    }
    content.addView(hs, lpm())
    fillBoard(n, r)
}

private fun MainActivity.fillBoard(n: Note, r: LinearLayout) {
    val lines = n.text.split("\n")
    val cols = Features.cols(lines)
    if (r.childCount != cols.size) {
        r.removeAllViews()
        cols.forEach { _ ->
            r.addView(col().apply {
                setPadding(dp(12), dp(14), dp(12), dp(8))
                background = shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1)
            }, lin(dp(260), -2).apply { setMargins(0, 0, dp(12), 0) })
        }
    }
    fun move(li: Int, to: Int) {
        TransitionManager.beginDelayedTransition(r, AutoTransition().setDuration(200))
        n.text = Features.move(n.text, li, to)
        dirty = true
        r.buzz(HapticFeedbackConstants.CLOCK_TICK)
        fillBoard(n, r)
    }
    cols.forEachIndexed { ci, c ->
        val box = r.getChildAt(ci) as LinearLayout
        box.removeAllViews()
        val h = row()
        h.addView(tv(c.title.ifBlank { "Column" }, 15f, C.GEM, bold = true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, lin(0, -2, 1f))
        h.addView(pill("${c.items.size}", C.SUBTEXT))
        box.addView(h, lpm(0, 10))
        val lastCol = ci == cols.lastIndex
        if (c.items.isEmpty()) box.addView(caption("Empty"), lpm(0, 8))
        c.items.forEach { li ->
            val raw = lines[li]
            val label = raw.replace(Regex("^- (\\[[ xX]] )?"), "")
            val item = row()
            item.setPadding(dp(12), dp(12), dp(12), dp(12))
            item.minimumHeight = dp(T.TOUCH)
            item.background = ripple(shape(C.SURFACE2, T.R_SMALL), T.R_SMALL)
            if (lastCol) item.addView(icon(R.drawable.ic_check, 16, C.GREEN), lin(dp(16), dp(16)).apply { setMargins(0, 0, dp(8), 0) })
            item.addView(tv(label.ifBlank { "(empty)" }, 15f, C.TEXT), lin(0, -2, 1f))
            item.asButton("${label.ifBlank { "Empty item" }}, in ${c.title}")
            item.setOnClickListener {
                if (ci < cols.lastIndex) move(li, ci + 1) else snack("Already in the last column. Hold to move it back.")
            }
            item.setOnLongClickListener {
                if (ci > 0) move(li, ci - 1) else snack("Already in the first column.")
                true
            }
            box.addView(item, lpm(0, 8))
        }
        val add = tv("+ Add", 14f, C.GEM, medium = true).apply {
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(T.TOUCH)
            setPadding(dp(8), 0, dp(8), 0)
            background = ripple(null, T.R_SMALL)
            asButton("Add to ${c.title}")
            onTap { addItemSheet(n, ci, c.title) { fillBoard(n, r) } }
        }
        box.addView(add, lpm())
    }
}

private fun MainActivity.addItemSheet(n: Note, ci: Int, colName: String, done: () -> Unit) {
    val s = newSheet()
    s.add(tv("Add to ${colName.ifBlank { "column" }}", 20f, C.TEXT, bold = true), 0, 12)
    val f = Field(this, "Card text")
    s.add(f, 0, 12)
    val add = Btn(this, "Add", Btn.PRIMARY, R.drawable.ic_plus)
    fun go() {
        val t = f.value.trim()
        if (t.isEmpty()) { f.error = true; return }
        n.text = Features.addItem(n.text, ci, t)
        dirty = true
        s.dismiss()
        hideKeyboard()
        done()
    }
    add.tap { go() }
    f.onDone = { go() }
    s.add(add)
    s.focus(f.edit)
    s.show()
}

// ==================================================================== card cat

internal fun nowHour(): Int = (System.currentTimeMillis() / 3_600_000L).toInt()

private fun ago(hours: Int): String = when {
    hours < 1 -> "just now"
    hours < 48 -> "${hours}h ago"
    else -> "${hours / 24} days ago"
}

/** The card cat on the Notes tab: adopt it, or see how it's doing and feed it. */
private fun MainActivity.petCard() {
    if ('a' !in plugins) return
    val p = pet
    val c = card(pad = 14)
    if (p == null) {
        val head = row()
        head.addView(icon(R.drawable.ic_cat, 22, C.AMBER), lin(dp(22), dp(22)).apply { setMargins(0, 0, dp(10), 0) })
        head.addView(tv(Personality.Say.PET_ADOPT_TITLE, 17f, C.TEXT, bold = true).apply { typeface = HEAD }, lin(0, -2, 1f))
        c.addView(head)
        c.addView(caption(Personality.Say.PET_ADOPT_SUB), lpm(4, 12))
        val f = Field(this, Personality.Say.PET_NAME_HINT, R.drawable.ic_paw)
        c.addView(f, lpm(0, 10))
        fun adopt() {
            val name = f.value.trim().ifEmpty { Personality.Say.PET_DEFAULT_NAME }.take(16)
            pet = Pet(name, LocalDate.now().toEpochDay().toInt(), nowHour())
            dirty = true
            hideKeyboard()
            achieve("adopt")
            render()
            refreshWidget()
            snack(Personality.Say.PET_ADOPTED.format(name))
        }
        f.onDone = { adopt() }
        c.addView(Btn(this, "Adopt", Btn.PRIMARY, R.drawable.ic_paw).tap { adopt() })
    } else {
        val (mood, words) = petMood(p, nowHour(), java.time.LocalTime.now().hour)
        val r = row()
        r.addView(petEyes(mood), lin(dp(96), dp(48)).apply { setMargins(0, 0, dp(12), 0) })
        val col = col()
        col.addView(tv(p.name, 17f, C.TEXT, bold = true).apply { typeface = HEAD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        val age = p.ageDays(LocalDate.now().toEpochDay().toInt())
        col.addView(caption("$words \u00b7 fed ${ago(p.hoursSinceFed(nowHour()))} \u00b7 ${if (age == 1) "1 day" else "$age days"} old"))
        r.addView(col, lin(0, -2, 1f))
        r.addView(Btn(this, "Feed", Btn.QUIET, height = T.TOUCH).tap {
            p.fedHour = nowHour()
            dirty = true
            if (Achievements.bump(this, "feeds") >= 10) achieve("well_fed")
            render()
            refreshWidget()
            snack(Personality.Say.PET_FED.format(p.name))
        }, lin(-2, -2).apply { setMargins(dp(8), 0, 0, 0) })
        c.addView(r)
    }
    content.addView(c, lpm(0, 14))
}
