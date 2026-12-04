package dev.ethan.notecard

import android.content.Context
import android.graphics.Color
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputFilter
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyStore
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/*
 * Friends: entirely optional, entirely offline. Your identity is a key pair kept on this phone
 * (the private half wrapped by the phone's keystore). If you choose, a small profile goes onto
 * the cards you save, so friends can add you by tapping your card; and you can leave a sealed note
 * on a friend's card. Your friends list stays on this phone. Notes from friends are read from the
 * card and never stored on the phone.
 */
object Friends {
    private const val ALIAS = "notecard_friend_identity"
    private fun prefs(c: Context) = c.getSharedPreferences("friends", Context.MODE_PRIVATE)

    fun on(c: Context) = prefs(c).getBoolean("on", false)
    fun shareOn(c: Context) = on(c) && prefs(c).getBoolean("share", true)
    fun name(c: Context) = prefs(c).getString("name", "") ?: ""
    fun showTheme(c: Context) = prefs(c).getBoolean("show_theme", true)
    fun showAch(c: Context) = prefs(c).getBoolean("show_ach", true)
    fun set(c: Context, key: String, v: Boolean) = prefs(c).edit().putBoolean(key, v).apply()
    fun setName(c: Context, n: String) = prefs(c).edit().putString("name", Profile.fit(n)).apply()

    fun myKey(c: Context): ByteArray? = prefs(c).getString("pub", null)?.let { Base64.decode(it, Base64.NO_WRAP) }

    private fun wrapKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return g.generateKey()
    }

    @Volatile private var cachedPriv: PrivateKey? = null

    fun myPriv(c: Context): PrivateKey? {
        cachedPriv?.let { return it }
        return try {
            val ct = Base64.decode(prefs(c).getString("priv", null) ?: return null, Base64.NO_WRAP)
            val iv = Base64.decode(prefs(c).getString("priv_iv", null) ?: return null, Base64.NO_WRAP)
            val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, wrapKey(), GCMParameterSpec(128, iv)) }
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(ci.doFinal(ct))).also { cachedPriv = it }
        } catch (e: Exception) { null }
    }

    /** Turns friends on, making this phone's key pair the first time. False if the phone's keystore refused. */
    fun turnOn(c: Context, name: String): Boolean {
        if (myKey(c) == null || myPriv(c) == null) {
            try {
                val kp = FriendCrypto.newPair()
                val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, wrapKey()) }
                val ct = ci.doFinal(kp.private.encoded)
                prefs(c).edit()
                    .putString("pub", Base64.encodeToString(FriendCrypto.compress(kp.public), Base64.NO_WRAP))
                    .putString("priv", Base64.encodeToString(ct, Base64.NO_WRAP))
                    .putString("priv_iv", Base64.encodeToString(ci.iv, Base64.NO_WRAP))
                    .apply()
                cachedPriv = kp.private
            } catch (e: Exception) { return false }
        }
        prefs(c).edit().putBoolean("on", true).putString("name", Profile.fit(name)).apply()
        return true
    }

    fun turnOff(c: Context) = prefs(c).edit().putBoolean("on", false).apply()

    /** Forgets the identity and the friends list. Friends who added you would need to add you again. */
    fun forgetAll(c: Context) {
        prefs(c).edit().clear().apply()
        cachedPriv = null
        try { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) } catch (e: Exception) { }
    }

    /** The profile to put on my cards, or null if I've chosen not to. */
    fun myProfile(c: Context, themeIndex: Int): Profile? {
        if (!shareOn(c)) return null
        val k = myKey(c) ?: return null
        return Profile(name(c).ifBlank { "A friend" }, if (showTheme(c)) themeIndex.coerceIn(0, 254) else Profile.HIDDEN,
            if (showAch(c)) Achievements.unlockedCount(c).coerceAtMost(254) else Profile.HIDDEN, k)
    }

    fun isMine(c: Context, key: ByteArray?) = key != null && myKey(c)?.contentEquals(key) == true

    class Friend(val key: ByteArray, val name: String, val theme: Int, val ach: Int, val added: Long, val seen: Long)

    fun list(c: Context): List<Friend> = try {
        val a = JSONArray(prefs(c).getString("list", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { o ->
            Friend(Base64.decode(o.getString("k"), Base64.NO_WRAP), o.getString("n"), o.optInt("t", Profile.HIDDEN), o.optInt("a", Profile.HIDDEN),
                o.optLong("d"), o.optLong("s", o.optLong("d"))) } }
    } catch (e: Exception) { emptyList() }

    private fun save(c: Context, l: List<Friend>) {
        val a = JSONArray()
        l.forEach { f -> a.put(JSONObject().put("k", Base64.encodeToString(f.key, Base64.NO_WRAP)).put("n", f.name).put("t", f.theme).put("a", f.ach).put("d", f.added).put("s", f.seen)) }
        prefs(c).edit().putString("list", a.toString()).apply()
    }

    /** Adds or refreshes a friend. True if they're new. */
    fun add(c: Context, p: Profile): Boolean {
        val l = list(c).toMutableList()
        val i = l.indexOfFirst { it.key.contentEquals(p.key) }
        val now = System.currentTimeMillis()
        if (i >= 0) { l[i] = Friend(p.key, p.name, p.theme, p.achievements, l[i].added, now); save(c, l); return false }
        l.add(Friend(p.key, p.name, p.theme, p.achievements, now, now)); save(c, l); return true
    }

    fun remove(c: Context, key: ByteArray) = save(c, list(c).filterNot { it.key.contentEquals(key) })

    fun byFp(c: Context, fp: ByteArray): Friend? = list(c).firstOrNull { FriendCrypto.fp(it.key).contentEquals(fp) }

    /** Bytes the profile takes on a card, record header included. */
    fun profileBytes(c: Context): Int = 3 + 2 + 2 + 35 + Profile.fit(name(c).ifBlank { "A friend" }).toByteArray(Charsets.UTF_8).size

    const val MAX_NOTE_CHARS = 140
}

/** Something the friends taps are waiting to do. */
internal class MailJob(val key: ByteArray, val name: String, val box: ByteArray) { @Volatile var replace = false }

// ==================================================================== the screen

internal fun MainActivity.openFriends() {
    NoteCardHost.hooks?.let { it.friends(this); return }
    screen = MainActivity.Screen.FRIENDS; render()
}
internal fun MainActivity.leaveFriends() { screen = MainActivity.Screen.TAB; tab = MainActivity.Tab.SETTINGS; render() }

private fun MainActivity.themeName(i: Int) = if (i == Profile.HIDDEN || i !in C.THEMES.indices) null else C.THEMES[i].name

/** A friend's face: the logo of the theme they use, or a plain cat if they keep it to themselves. */
internal fun MainActivity.friendFace(theme: Int, sizeDp: Int): View {
    val t = C.THEMES.getOrNull(theme)?.takeIf { theme != Profile.HIDDEN }
    if (t != null) return icon(logoForStyle(t.style), sizeDp, logoTint(t))
    val face = FrameLayout(this).apply { background = oval(Color.parseColor("#141018")) }
    val eyes = row().apply { gravity = Gravity.CENTER }
    repeat(2) { eyes.addView(View(this).apply { background = oval(C.AMBER) }, lin(dp(sizeDp / 5), dp(sizeDp / 7)).apply { setMargins(dp(2), 0, dp(2), 0) }) }
    face.addView(eyes, FrameLayout.LayoutParams(-1, -1))
    return face
}

internal fun MainActivity.friendsScreen() {
    val head = row()
    head.addView(iconBtn(R.drawable.ic_back, "Back", C.TEXT) { leaveFriends() })
    head.addView(screenTitle(friendsWord()).apply { textSize = 24f }, lin(0, -2, 1f))
    content.addView(head, lpm(0, 8))
    if (!Friends.on(this)) { friendsIntro(); return }

    // ---- you
    content.addView(label("Your profile"), lpm(6, 8))
    val me = card()
    val nameField = Field(this, "Your name, as friends see it", R.drawable.ic_pencil)
    nameField.edit.setText(Friends.name(this))
    nameField.edit.filters = arrayOf(InputFilter.LengthFilter(Profile.MAX_NAME))
    nameField.edit.setOnFocusChangeListener { _, has -> if (!has) Friends.setName(this, nameField.value) }
    me.addView(nameField, lpm(0, 10))
    fun sw(text: String, on: Boolean, f: (Boolean) -> Unit) {
        val r = row(); r.minimumHeight = dp(48)
        r.addView(tv(text, T.BODY_SP, C.TEXT), lin(0, -2, 1f))
        val s = themedSwitch(on); s.contentDescription = text
        s.setOnCheckedChangeListener { v, c -> v.buzz(); f(c) }
        r.addView(s); r.setOnClickListener { s.toggle() }
        me.addView(r)
    }
    sw("Put my profile on my cards", Friends.shareOn(this)) { Friends.set(this, "share", it); render() }
    if (Friends.shareOn(this)) {
        sw("Show my theme", Friends.showTheme(this)) { Friends.set(this, "show_theme", it) }
        sw("Show how many achievements I have", Friends.showAch(this)) { Friends.set(this, "show_ach", it) }
    }
    val code = Friends.myKey(this)?.let { FriendCrypto.code(it) } ?: "?"
    me.addView(caption(if (Friends.shareOn(this)) "Your profile goes on a card the next time you save to it, and takes ${Friends.profileBytes(this)} bytes. Your friend code is $code: friends see it too, so you can check you've got the right person."
        else "Your profile isn't put on your cards, so nobody can add you by tapping them. You can still add friends and leave them notes. Your friend code is $code."), lpm(8, 0))
    content.addView(me, lpm(0, 10))
    if (cardState == 3 && Friends.shareOn(this) && !Friends.isMine(this, cardExt?.profile?.key)) {
        content.addView(Btn(this, "Put it on this card now", Btn.QUIET, R.drawable.ic_nfc).tap { Friends.setName(this, nameField.value); startSave() }, lpm(0, 10))
    }

    // ---- them
    content.addView(Btn(this, "Add a friend", Btn.PRIMARY, R.drawable.ic_friends).tap { Friends.setName(this, nameField.value); addFriendSheet() }, lpm(4, 16))
    val list = Friends.list(this).sortedBy { it.name.lowercase() }
    content.addView(label(if (list.isEmpty()) "Friends" else "Friends (${list.size})"), lpm(6, 8))
    if (list.isEmpty()) {
        content.addView(caption("No friends yet. Tap \"Add a friend\", then hold their card to your phone. (They need friends turned on, and to have saved to that card since.)"), lpm(0, 16))
    }
    list.forEach { f ->
        val r = row()
        r.background = ripple(shape(C.SURFACE, T.R_CARD, C.HAIRLINE, 1), T.R_CARD)
        r.setPadding(dp(14), dp(10), dp(12), dp(10))
        r.addView(friendFace(f.theme, 36), lin(dp(36), dp(36)).apply { setMargins(0, 0, dp(12), 0) })
        val words = col()
        words.addView(tv(f.name, T.BODY_SP, C.TEXT, bold = true))
        val bits = listOfNotNull(themeName(f.theme), if (f.ach != Profile.HIDDEN) "${f.ach} achievements" else null, "code ${FriendCrypto.code(f.key)}")
        words.addView(caption(bits.joinToString(" · ")))
        r.addView(words, lin(0, -2, 1f))
        r.addView(icon(R.drawable.ic_chevron, 18, C.MUTED), lin(dp(18), dp(18)))
        r.asButton("${f.name}. ${bits.joinToString(", ")}")
        r.onTap { friendSheet(f) }
        content.addView(r, lpm(0, 8))
    }

    // ---- off switches
    content.addView(label("Turning it off"), lpm(16, 8))
    content.addView(caption("Turning friends off stops putting your profile on cards and hides this. Your friends list stays, in case you turn it back on. Forgetting removes your friends list and your identity from this phone; friends would have to add you again."), lpm(0, 8))
    val off = row()
    off.addView(Btn(this, "Turn off friends", Btn.QUIET).tap { Friends.turnOff(this); snack("Friends are off. Your profile comes off a card the next time you save to it."); render() },
        lin(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
    off.addView(Btn(this, "Forget everything", Btn.DANGER).tap { forgetFriendsSheet() }, lin(0, -2, 1f))
    content.addView(off, lpm(0, 24))
}

private fun MainActivity.friendsIntro() {
    val c = card()
    c.addView(tv("Friends, if you want them", 18f, C.TEXT, bold = true).apply { typeface = HEAD }, lpm(0, 8))
    c.addView(tv("Add friends by tapping their card, and leave each other short notes on your cards. It all happens card to phone: nothing goes online, there's no account, and no one can find you unless they're holding your card.", 15f, C.SUBTEXT).apply { setLineSpacing(0f, 1.15f) }, lpm(0, 12))
    listOf(
        "Your profile is just a name you choose and, if you like, your theme and achievement count. It takes about 60 bytes of a card, and only goes on cards you save to.",
        "Your notes stay locked. Friends only see your profile, never your notes.",
        "A note from a friend sits on your card until you clear it, and only you can open it.",
        "Your friends list stays on this phone. Turn it all off, or forget it, whenever you like."
    ).forEach { t ->
        val r = row().apply { gravity = Gravity.TOP }
        r.addView(icon(R.drawable.ic_check, 18, C.GEM), lin(dp(18), dp(18)).apply { setMargins(0, dp(2), dp(10), 0) })
        r.addView(tv(t, 14f, C.TEXT), lin(0, -2, 1f))
        c.addView(r, lpm(0, 8))
    }
    content.addView(c, lpm(0, 12))
    val nameField = Field(this, "Your name, as friends see it", R.drawable.ic_pencil)
    nameField.edit.filters = arrayOf(InputFilter.LengthFilter(Profile.MAX_NAME))
    content.addView(nameField, lpm(0, 10))
    content.addView(Btn(this, "Turn on friends", Btn.PRIMARY, R.drawable.ic_friends).tap {
        val n = nameField.value.trim()
        if (n.isEmpty()) { nameField.error = true; snack("Pick a name for friends to see first."); return@tap }
        if (Friends.turnOn(this, n)) {
            hideKeyboard(); achieve("friends_on")
            snack("Friends are on. Your profile goes on a card the next time you save.")
            render()
        } else snack("This phone wouldn't make a key for friends. Try again in a moment.", error = true)
    }, lpm(0, 8))
    content.addView(Btn(this, "Not now", Btn.QUIET).tap { leaveFriends() }, lpm(0, 24))
}

private fun MainActivity.forgetFriendsSheet() {
    val s = newSheet()
    s.add(tv("Forget friends?", 20f, C.TEXT, bold = true))
    s.add(tv("This removes your friends list and your friend identity from this phone. Profiles already on cards stay there until you save to them again.", 14f, C.SUBTEXT), 4, 16)
    s.add(Btn(this, "Forget everything", Btn.DANGER).tap { s.dismiss(); Friends.forgetAll(this); snack("Friends forgotten."); render() }, 0, 8)
    s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

// ==================================================================== adding

internal fun MainActivity.addFriendSheet() {
    if (nfcState != 0) { snack(if (nfcState == 1) "NFC is off. Turn it on to add a friend." else "This phone has no NFC.", error = true); return }
    val s = newSheet()
    s.add(tv("Add a friend", 20f, C.TEXT, bold = true))
    val msg = tv("Hold your friend's card to the back of your phone. Only their profile is read: their notes stay locked.", 14f, C.SUBTEXT)
    s.add(msg, 4, 16)
    s.add(Btn(this, "Done", Btn.QUIET).tap { s.dismiss() })
    friendScan = { prof, hasNotes ->
        when {
            prof == null -> { msg.text = if (hasNotes) "That card has no profile on it. Your friend can turn on friends in Settings and save to it once." else "That card has nothing for friends on it."; root.buzz(HapticFeedbackConstants.REJECT) }
            Friends.isMine(this, prof.key) -> { msg.text = "That's your own card!"; root.buzz(HapticFeedbackConstants.REJECT) }
            FriendCrypto.decompress(prof.key) == null -> { msg.text = "That profile looks damaged. Ask your friend to save to the card again."; root.buzz(HapticFeedbackConstants.REJECT) }
            else -> {
                val isNew = Friends.add(this, prof)
                root.buzz(HapticFeedbackConstants.CONFIRM)
                msg.text = (if (isNew) "Added ${prof.name}!" else "${prof.name} is already a friend: updated.") +
                    " Their code is ${FriendCrypto.code(prof.key)}. Hold another card to add someone else."
                if (isNew) { achieve("friend_1"); if (Friends.list(this).size >= 5) achieve("friend_5") }
                if (screen == MainActivity.Screen.FRIENDS) render()
            }
        }
    }
    mode = 5
    s.onClose { friendScan = null; if (mode == 5) mode = 0 }
    s.show()
}

// ==================================================================== one friend

private fun MainActivity.friendSheet(f: Friends.Friend) {
    val s = newSheet()
    val top = row()
    top.addView(friendFace(f.theme, 48), lin(dp(48), dp(48)).apply { setMargins(0, 0, dp(14), 0) })
    top.addView(tv(f.name, 20f, C.TEXT, bold = true), lin(0, -2, 1f))
    s.add(top)
    val since = java.time.Instant.ofEpochMilli(f.added).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        .format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy"))
    s.add(tv(listOfNotNull(themeName(f.theme)?.let { "Uses $it" }, if (f.ach != Profile.HIDDEN) "${f.ach} achievements" else null, "friends since $since").joinToString(" · "), 14f, C.SUBTEXT), 4, 4)
    s.add(caption("Friend code ${FriendCrypto.code(f.key)}. Tap their card again any time to update this."), 0, 16)
    s.add(Btn(this, "Leave a note on their card", Btn.PRIMARY, R.drawable.ic_pencil).tap { s.dismiss(); leaveNoteSheet(f) }, 0, 8)
    s.add(Btn(this, "Remove friend", Btn.DANGER).tap { s.dismiss(); Friends.remove(this, f.key); snack("${f.name} removed."); render() }, 0, 8)
    s.add(Btn(this, "Close", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

private fun MainActivity.leaveNoteSheet(f: Friends.Friend) {
    val s = newSheet()
    s.add(tv("A note for ${f.name}", 20f, C.TEXT, bold = true))
    s.add(tv("It goes on their card, sealed so only they can open it. A card holds one note at a time.", 14f, C.SUBTEXT), 4, 12)
    val edit = EditText(this).apply {
        setTextColor(C.TEXT); setHintTextColor(C.TEXT_MUTED); hint = "Say something nice"
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        minLines = 3; gravity = Gravity.TOP or Gravity.START
        filters = arrayOf(InputFilter.LengthFilter(Friends.MAX_NOTE_CHARS))
        background = shape(C.CRUST, T.R_CARD, C.HAIRLINE, 1); setPadding(dp(12), dp(10), dp(12), dp(10))
        privateInput()
    }
    s.add(edit)
    val count = caption("0 / ${Friends.MAX_NOTE_CHARS} · takes 26 bytes of their card")
    s.add(count, 6, 16)
    edit.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        override fun afterTextChanged(e: android.text.Editable?) {
            val t = e?.toString() ?: ""
            count.text = "${t.length} / ${Friends.MAX_NOTE_CHARS} · takes ${FriendCrypto.noteSize(t) + 0} bytes of their card"
        }
    })
    s.add(Btn(this, "Seal it and tap their card", Btn.PRIMARY, R.drawable.ic_nfc).tap {
        val t = edit.text.toString().trim()
        if (t.isEmpty()) { snack("Write something first."); return@tap }
        val priv = Friends.myPriv(this); val mine = Friends.myKey(this)
        val box = if (priv != null && mine != null) FriendCrypto.seal(priv, mine, f.key, t) else null
        if (box == null) { snack("Couldn't seal the note. Try adding ${f.name} again.", error = true); return@tap }
        s.dismiss(); hideKeyboard()
        mailWaitSheet(MailJob(f.key, f.name, box))
    }, 0, 8)
    s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

private fun MainActivity.mailWaitSheet(job: MailJob) {
    if (nfcState != 0) { snack(if (nfcState == 1) "NFC is off. Turn it on to leave a note." else "This phone has no NFC.", error = true); return }
    val s = newSheet()
    s.add(tv("Tap ${job.name}'s card", 20f, C.TEXT, bold = true))
    val msg = tv("Hold their card to the back of your phone and keep it still. Their notes stay exactly as they are.", 14f, C.SUBTEXT)
    s.add(msg, 4, 16)
    val cancel = Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() }
    s.add(cancel)
    mailJob = job
    mailDone = { err ->
        when (err) {
            null -> {
                root.buzz(HapticFeedbackConstants.CONFIRM)
                achieve("mail_sent")
                msg.text = "Note left for ${job.name}. They'll see it next time they unlock that card."
                cancel.setLabel("Done")
                mailJob = null; if (mode == 6) mode = 0
            }
            MainActivity.MAIL_OCCUPIED -> {
                root.buzz(HapticFeedbackConstants.REJECT)
                job.replace = true
                msg.text = "${job.name} already has a note waiting on that card. Tap the card again to replace it with yours, or cancel."
            }
            else -> { root.buzz(HapticFeedbackConstants.REJECT); msg.text = err }
        }
    }
    mode = 6
    s.onClose { mailJob = null; mailDone = null; if (mode == 6) mode = 0 }
    s.show()
}

// ==================================================================== a note on your card

/** A note from a friend on the card you've unlocked, or why it can't be opened. Null if there's none for you. */
internal fun MainActivity.cardMail(): Pair<String, String?>? {
    val ext = cardExt ?: return null
    val box = ext.mail ?: return null
    if (mailGone || cardState != 3) return null
    val prof = ext.profile ?: return null
    if (!Friends.isMine(this, prof.key)) return null
    val from = Friends.byFp(this, FriendCrypto.sender(box))
        ?: return "Someone you haven't added yet" to null
    val priv = Friends.myPriv(this) ?: return from.name to null
    val mine = Friends.myKey(this) ?: return from.name to null
    return from.name to FriendCrypto.open(priv, mine, from.key, box)
}

internal fun MainActivity.mailBanner() {
    val m = cardMail()
    if (m == null) { if (cardState == 3 && Friends.isMine(this, cardExt?.profile?.key)) WidgetData.mail(this, null); return }
    val who = m.first
    WidgetData.mail(this, who)
    val sender = cardExt?.mail?.let { Friends.byFp(this, FriendCrypto.sender(it)) }
    val r = row()
    r.background = ripple(shape(C.SURFACE2, T.R_CARD, C.GEM, 1), T.R_CARD)
    r.setPadding(dp(14), dp(12), dp(12), dp(12))
    if (sender != null) r.addView(friendFace(sender.theme, 28), lin(dp(28), dp(28)).apply { setMargins(0, 0, dp(12), 0) })
    else r.addView(icon(R.drawable.ic_friends, 22, C.GEM), lin(dp(22), dp(22)).apply { setMargins(0, 0, dp(12), 0) })
    val w = col()
    w.addView(tv("A note from $who", T.BODY_SP, C.TEXT, bold = true))
    w.addView(caption("Tap to read it"))
    r.addView(w, lin(0, -2, 1f))
    r.asButton("A note from $who. Tap to read it.")
    r.onTap { mailSheet() }
    content.addView(r, lpm(0, 12))
}

private fun MainActivity.mailSheet() {
    val (who, text) = cardMail() ?: return
    val s = newSheet()
    s.add(tv("From $who", 20f, C.TEXT, bold = true))
    when {
        text != null -> { s.add(tv(text, 17f, C.TEXT).apply { setLineSpacing(0f, 1.2f); setTextIsSelectable(true) }, 10, 16); achieve("mail_read"); WidgetData.mail(this, null) }
        who.startsWith("Someone") -> s.add(tv("It's sealed for you, but it's from someone who isn't in your friends list, so it can't be opened yet. Add them by tapping their card, then come back.", 14f, C.SUBTEXT), 8, 16)
        else -> s.add(tv("This note couldn't be opened. It may have been damaged, or written for someone else.", 14f, C.SUBTEXT), 8, 16)
    }
    val bytes = (cardExt?.mail?.size ?: 0) + 2
    s.add(Btn(this, "Clear it from the card", Btn.QUIET).tap {
        s.dismiss(); mailGone = true; WidgetData.mail(this, null)
        snack("It comes off the card (freeing $bytes bytes) the next time you save.")
        render()
    }, 0, 8)
    s.add(Btn(this, "Keep it", Btn.QUIET).tap { s.dismiss() })
    s.show()
}

// ==================================================================== what's new

/** Shown once to people who were using the app before friends existed. */
internal fun MainActivity.friendsNews() {
    prefs.edit().putBoolean("seen_friends_news", true).apply()
    val s = newSheet()
    s.add(icon(R.drawable.ic_friends, 40, C.GEM), 0, 8)
    s.add(tv("New: friends (optional)", 20f, C.TEXT, bold = true))
    s.add(tv("You can now add friends by tapping their card, and leave each other short sealed notes on your cards. It's all card to phone: nothing goes online, there's no account, and it's off until you turn it on.", 14f, C.SUBTEXT).apply { setLineSpacing(0f, 1.15f) }, 6, 10)
    s.add(caption("Your notes stay exactly as they are. A profile takes about 60 bytes of a card, and only if you choose to put it there."), 0, 16)
    s.add(Btn(this, "Take a look", Btn.PRIMARY, R.drawable.ic_friends).tap { s.dismiss(); openFriends() }, 0, 8)
    s.add(Btn(this, "Not now", Btn.QUIET).tap { s.dismiss(); snack("You'll find it in Settings → Friends.") })
    s.show()
}
