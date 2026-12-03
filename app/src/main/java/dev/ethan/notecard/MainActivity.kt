package dev.ethan.notecard

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.transition.Fade
import android.transition.TransitionManager
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher

/** A card that arrived while the tutorial was showing. */
internal class Arrived(val p: ByteArray?, val foreign: Boolean, val id: String?, val ext: ByteArray? = null)

/** What was sealed for the current save, so the result can be applied safely. */
internal class Prepared(
    val gen: Int, val noteItems: List<String>, val plugins: Set<Char>,
    val pass: String, val passChanged: Boolean, val data: ByteArray, val wasNew: Boolean,
    val pet: String
)

private class PutResult(val err: String?, val capacity: Int?)

class MainActivity : Activity(), NfcAdapter.ReaderCallback {

    internal enum class Screen { TAB, EDIT, TUTORIAL, CARDS, BOARD, ALTAR, DARK, AQUA, NOCLIP, COCKPIT, TERM, SKILLS, MINE, DOODLE, TELEGRAPH, OMIKUJI, TEST, DESIGN, META, SNAKE, LOOK, FRIENDS }
    internal enum class Tab { NOTES, SEARCH, PLUGINS, SETTINGS }

    companion object {
        /** mailDone's word for "they already have a note waiting". */
        const val MAIL_OCCUPIED = "occupied"
        // Save sheet states
        internal const val PREPARING = 0
        internal const val WAITING = 1
        internal const val WRITING = 2
        internal const val SUCCESS = 3
        internal const val ERROR = 4

        // What the save sheet is doing
        internal const val KIND_SAVE = 0
        internal const val KIND_WIPE = 1
        internal const val KIND_BACKUP = 2
    }

    // ------------------------------------------------------------------ state (main thread only,
    // except the @Volatile values, which the NFC binder thread reads but never writes)
    internal var screen = Screen.TAB
    internal var tab = Tab.NOTES
    internal var cardState = 0            // 0 none, 1 blank, 2 locked, 3 unlocked
    @Volatile internal var payload: ByteArray? = null
    internal var foreign = false
    internal var pass: String? = null
    @Volatile internal var oldPass: String? = null
    internal var passChanged = false
    internal val notes = mutableListOf<Note>()
    internal val plugins = mutableSetOf<Char>()       // on the card
    internal val appPlugins = mutableSetOf<Char>()    // in the app
    internal var basePlugins: Set<Char> = emptySet()
    private var baseSet: Set<String> = emptySet()
    /** Encoded notes exactly as they are on the card (last unlock or save). */
    internal var baseline: List<String> = emptyList()
        set(v) { field = v; baseSet = v.toHashSet() }
    internal var dirty = false
    /** The card cat (only kept on the card while the "Card cat" plugin is on). */
    internal var pet: Pet? = null
    /** The cat as it is on the card, encoded, or "" for none. */
    internal var basePet = ""
    @Volatile internal var maxSize = 716
    internal var editing: Note? = null
    internal var draft = ""
    internal var editField: LiveEdit? = null
    internal var burnNote: Note? = null
    internal var boardNote: Note? = null
    internal var filterTag: String? = null
    internal var query = ""
    internal var tutStep = 0
    internal var tutDir = 0
    internal var deck = mutableListOf<Pair<String, String>>()
    internal val missed = mutableListOf<Pair<String, String>>()
    internal var deckI = 0
    internal var shown = false
    internal var got = 0
    /** 0 read, 1 write, 2 wipe, 3 a sheet owns the card (taps ignored). */
    @Volatile internal var mode = 0
    @Volatile internal var pendingWrite: ByteArray? = null
    @Volatile internal var saveGen = 0
    internal var prepared: Prepared? = null
    internal var cardGen = 0
    internal var unlocking = false
    /** The fingerprint's saved password just failed on this card (it belongs to another card). */
    internal var fpMismatch = false
    /** Id of the card on screen (hash of its chip id), for its name, backups and fingerprint. */
    @Volatile internal var cardId: String? = null
    /** Which saved fingerprint copy the current unlock attempt used. */
    private var fpSlot: String? = null
    @Volatile private var backupData: ByteArray? = null
    private var wrongInRow = 0
    internal var pendingCard: Arrived? = null
    internal var nfcState = 0                 // 0 ok, 1 off, 2 no NFC
    /** The friends record on the current card (a profile and maybe a note), as last read or written. */
    internal var cardExt: ExtData? = null
    /** The note from a friend was cleared; it comes off the card at the next save. */
    internal var mailGone = false
    /** Mode 5: what to do with a friend's card. Mode 6: the note to leave on one. */
    @Volatile internal var friendScan: ((Profile?, Boolean) -> Unit)? = null
    @Volatile internal var mailJob: MailJob? = null
    internal var mailDone: ((String?) -> Unit)? = null
    /** The friends record going onto the card with the save being prepared, and what had to be left off. */
    @Volatile private var pendingExt: ByteArray? = null
    private var extLeftOff: String? = null
    private var nfc: NfcAdapter? = null
    private val nfcBusy = AtomicBoolean(false)
    internal val worker: ExecutorService = Executors.newSingleThreadExecutor()
    internal val main = Handler(Looper.getMainLooper())
    internal val sheets = mutableListOf<Sheet>()
    private var clipText: String? = null
    private var clipPending = false

    // ------------------------------------------------------------------ views
    internal lateinit var root: LinearLayout
    internal lateinit var stage: FrameLayout
    private var snow: View? = null

    /**
     * What drifts behind the notes: snow for Christmas, glitter for Disco, Occasionally, stars for
     * Shine On. Added or
     * removed to match the theme and its setting.
     */
    /** Ludicrous Speed's star field, if it's up. */
    internal fun warp(): WarpField? = snow as? WarpField

    internal fun updateSnow() {
        val want: String? = when {
            Looks.cur?.backdrop != null -> "look${C.style}"
            C.festive && prefs.getBoolean("snow", Personality.SNOW) -> "snow"
            C.glam && prefs.getBoolean("glitter", Personality.GLITTER) -> "glitter"
            C.cosmic && prefs.getBoolean("stars", Personality.STARS) -> "stars"
            C.aero -> "aero"
            C.liminal -> "wallpaper"
            C.plaid -> "warp"
            C.dig -> "cave"
            C.vintage -> "film"
            C.other -> "damask"
            C.lab -> "labwall"
            C.drop -> "stickers"
            C.kawaii && prefs.getBoolean("sakura", true) -> "sakura"
            else -> null
        }
        if (want == snow?.tag) return
        snow?.let { stage.removeView(it) }
        snow = null
        if (want != null) {
            val v: View = if (want.startsWith("look")) Looks.cur!!.backdrop!!(this) else when (want) { "snow" -> Snowfall(this); "stars" -> Starfield(this); "aero" -> AeroBackdrop(this); "wallpaper" -> Wallpaper(this); "warp" -> WarpField(this).apply { speed = Plaid.speed }; "cave" -> CaveWall(this); "film" -> FilmGrain(this); "damask" -> Damask(this); "labwall" -> LabWall(this); "stickers" -> Stickers(this); "sakura" -> Sakura(this); else -> Glitter(this) }
            v.tag = want
            stage.addView(v, 0, FrameLayout.LayoutParams(-1, -1))
            snow = v
        }
    }
    internal lateinit var sv: ScrollView
    internal lateinit var content: LinearLayout
    internal lateinit var unsavedBar: LinearLayout
    internal lateinit var bar: LinearLayout
    internal lateinit var tabs: LinearLayout
    internal lateinit var fab: ImageView
    internal lateinit var snackbar: Snack
    private var unsavedLabel: TextView? = null
    private var unsavedSave: Btn? = null
    private var unsavedShowing = false
    private var lastTab: Tab? = null
    private var lastKey = ""
    private var fabHidden = false

    // per-screen view references (cleared on every render)
    internal var lockCard: View? = null
    internal var lockEyes: CatEyes? = null
    internal var lockField: Field? = null
    internal var lockErr: TextView? = null
    internal var unlockBtn: Btn? = null
    internal var fpBtn: Btn? = null
    internal var edPin: ImageView? = null
    internal var edBurn: View? = null
    internal var edRepeat: LinearLayout? = null
    internal var edLinks: LinearLayout? = null
    internal var edDot: View? = null
    internal var edState: TextView? = null
    internal var wordsView: TextView? = null
    internal val linksTask = Runnable { fillLinks() }

    // save sheet
    internal var saveSheet: Sheet? = null
    private var sheetKind = KIND_SAVE
    private val saveWipe get() = sheetKind == KIND_WIPE
    private var ssVisual: FrameLayout? = null
    private var ssCenter: View? = null
    private var ssSpin: Spinner? = null
    private var ssTitle: TextView? = null
    private var ssSub: TextView? = null
    private var ssBytes: TextView? = null
    private var ssMini: LinearLayout? = null
    private var ssButtons: LinearLayout? = null

    internal fun has(c: Char) = c in plugins || c in appPlugins

    /**
     * Fingerprint can be offered for the card on screen: it has its own saved password, or the
     * older shared one exists and you haven't said "not now" for this card.
     */
    internal fun fpAvailable(): Boolean =
        PassVault.hasOwn(this, cardId) || (PassVault.hasLegacy(this) && !Cards.fpDeclined(this, cardId))

    /** The installed version, e.g. "4.2". */
    internal val versionName: String
        get() = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }

    /** The cat that would be written to the card right now. */
    internal fun cardPet(): Pet? = if ('a' in plugins) pet else null
    internal fun petEnc(): String = cardPet()?.let { Codec.encodePet(it) } ?: ""

    /** Keeps the home-screen widget in step (no note text is involved). */
    internal fun refreshWidget() {
        WidgetData.remember(this, cardId, cardPet())
        CatWidget.refresh(this)
    }
    internal fun isBurn(n: Note) = n.burn && has('b')
    internal val prefs get() = getSharedPreferences("app", MODE_PRIVATE)

    // ================================================================ lifecycle
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashCatcher.install(this)
        val pa = prefs
        C.apply(pa.getInt("theme", 0))
        pa.getString("plugins", "")?.forEach { appPlugins.add(it) }
        applySecure()
        paintWindow()
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        paintRoot()
        root.setOnApplyWindowInsetsListener { v, ins ->
            val s = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            ins
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(T.SIDE), dp(12), dp(T.SIDE), dp(24))
        }
        sv = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
            setOnScrollChangeListener { _, _, y, _, oy ->
                if (y > oy + 6) setFabHidden(true) else if (y < oy - 6) setFabHidden(false)
            }
        }
        stage = FrameLayout(this)
        stage.addView(sv, FrameLayout.LayoutParams(-1, -1))
        fab = ImageView(this).apply {
            setImageResource(R.drawable.ic_plus)
            setColorFilter(C.CRUST)
            val p = dp(16)
            setPadding(p, p, p, p)
            background = ripple(shape(C.GEM, T.R_BTN), T.R_BTN)
            asButton("New note")
            onTap { newNote() }
            visibility = View.GONE
        }
        stage.addView(fab, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(16), dp(16))
        })
        snackbar = Snack(stage)
        snackbar.onShift = { y -> fab.animate().translationY(-y).setDuration(T.FADE_MS).start() }
        unsavedBar = LinearLayout(this).apply { visibility = View.GONE }
        bar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tabs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(unsavedBar, LinearLayout.LayoutParams(-1, -2))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        root.addView(tabs, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        paintWindow()   // again, now the window is fully set up
        EInk.dress(root)
        updateSnow()
        buildUnsavedBar()
        if (!pa.getBoolean("seen_tut", false)) screen = Screen.TUTORIAL
        // Build the compression model now, off the main thread, so the first size check is instant.
        worker.execute { Vault.warmUp() }
        render()
        // People who used the app before friends existed hear about it once. New people meet it in the tour.
        if (pa.getBoolean("seen_tut", false) && !pa.getBoolean("seen_friends_news", false) && savedInstanceState == null)
            root.postDelayed({ if (!isDestroyed && sheets.isEmpty() && screen == Screen.TAB) friendsNews() }, 900)
        // Only a fresh start handles the launch intent. After a restart it would replay an old card.
        if (savedInstanceState == null) root.post { handleIntent(intent) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        paintWindow()
        restyleChrome()
        render()
    }

    override fun onResume() {
        super.onResume()
        val a = NfcAdapter.getDefaultAdapter(this)
        nfc = a
        val st = when {
            a == null -> 2
            !a.isEnabled -> 1
            else -> 0
        }
        if (a != null && a.isEnabled) {
            a.enableReaderMode(
                this, this,
                NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                    NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V, null
            )
        }
        val nfcChanged = st != nfcState
        nfcState = st
        val reset = cardState == 3 && applyRepeats()
        if (screen == Screen.TAB && tab == Tab.NOTES && (reset || (nfcChanged && cardState == 0))) render()
        else updateUnsavedBar()
    }

    override fun onPause() {
        super.onPause()
        try { nfc?.disableReaderMode(this) } catch (e: Exception) { }
    }

    override fun onStop() {
        super.onStop()
        // Swap the home-screen icon to match the theme now that you've left the app.
        val p = prefs
        LauncherIcon.apply(this, p.getInt("theme", 0), p.getBoolean("match_icon", LauncherIcon.DEFAULT_ON))
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        sheets.toList().forEach { it.dismiss() }
        worker.shutdown()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && clipPending) clearClipIfOurs()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(i: Intent?) {
        if (i?.action != NfcAdapter.ACTION_NDEF_DISCOVERED) return
        val m = i.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)?.firstOrNull() as? NdefMessage
        val tag: Tag? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        else i.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        // getMaxSize() needs no connect()
        val cap = try { tag?.let { Ndef.get(it)?.maxSize } } catch (e: Exception) { null }
        val p = extract(m) ?: return
        onCardArrived(p, false, cap, Cards.idOf(tag?.id), extractExt(m))
    }

    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onBackPressed() {
        when {
            screen == Screen.EDIT -> closeEdit()
            screen == Screen.TUTORIAL -> finishTutorial()
            screen == Screen.CARDS -> { screen = Screen.TAB; render() }
            screen == Screen.ALTAR -> leaveAltar()
            screen == Screen.DARK -> leaveDarkSide()
            screen == Screen.AQUA -> leaveAquarium()
            screen == Screen.NOCLIP -> leaveNoclip()
            screen == Screen.COCKPIT -> leaveCockpit()
            screen == Screen.TERM -> leaveTerminal()
            screen == Screen.SKILLS -> leaveSkills()
            screen == Screen.MINE -> leaveMine()
            screen == Screen.DOODLE -> leaveDoodle()
            screen == Screen.TELEGRAPH -> leaveTelegraph()
            screen == Screen.OMIKUJI -> leaveOmikuji()
            screen == Screen.TEST -> leaveTest()
            screen == Screen.DESIGN -> leaveLab()
            screen == Screen.META -> leaveMeta()
            screen == Screen.SNAKE -> leaveSnake()
            screen == Screen.LOOK -> leaveLookPage()
            screen == Screen.FRIENDS -> leaveFriends()
            screen == Screen.BOARD -> boardNote?.let { openNote(it) } ?: run { screen = Screen.TAB; render() }
            tab != Tab.NOTES -> { tab = Tab.NOTES; render() }
            else -> super.onBackPressed()
        }
    }

    // ================================================================ window / privacy
    internal fun paintWindow() {
        window.statusBarColor = if (C.aero) Aero.SKY.first() else C.BG
        window.navigationBarColor = if (C.aero) Aero.SKY.last() else C.MANTLE
        // Dark status and navigation icons on light themes, light icons on dark ones.
        val mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        // The window's decor has to exist before its insets controller does: on Android 17
        // (seen on a Galaxy S25+) asking first, in onCreate, crashed. Touching decorView creates it.
        try {
            window.decorView
            window.insetsController?.setSystemBarsAppearance(if (C.light) mask else 0, mask)
        } catch (e: Exception) {
            // Wrong icon shade at worst; never worth a crash.
        }
    }

    internal fun secureOn() = prefs.getBoolean("secure", true)
    internal fun suggestOn() = prefs.getBoolean("suggest", true)

    /** Hide from screenshots / Recents (default on). Applied in onCreate and whenever the toggle changes. */
    internal fun applySecure() {
        val on = secureOn()
        val f = WindowManager.LayoutParams.FLAG_SECURE
        if (on) window.addFlags(f) else window.clearFlags(f)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!on)
        sheets.forEach { s -> s.window?.let { w -> if (on) w.addFlags(f) else w.clearFlags(f) } }
    }

    /** Re-colours the views that live across renders (after a theme or config change). */
    internal fun restyleChrome() {
        paintRoot()
        EInk.dress(root)
        updateSnow()
        fab.background = ripple(shape(C.GEM, T.R_BTN), T.R_BTN)
        fab.setColorFilter(C.CRUST)
        buildUnsavedBar()
        lastTab = null
    }

    /** The window's backdrop: the theme colour, or Aero's sky. */
    internal fun paintRoot() {
        when {
            Looks.cur?.root != null -> root.background = Looks.cur!!.root!!(this)
            C.aero -> root.background = Aero.Sky()
            C.term -> root.background = Rice.Wall()
            C.funnies -> root.background = Funnies.Newsprint(resources.displayMetrics.density)
            C.meta -> root.background = Meta.Quilt(resources.displayMetrics.density)
            else -> root.setBackgroundColor(C.BG)
        }
    }

    internal fun applyTheme(i: Int) {
        val was = C.THEMES[prefs.getInt("theme", 0).coerceIn(0, C.THEMES.lastIndex)].name
        prefs.edit().putInt("theme", i).apply()
        val from = C.BG
        C.apply(i)
        val to = C.BG
        root.overlay.clear()   // a Paper page-turn that's still fading
        paintWindow()
        restyleChrome()
        render()
        // After the switch, so the celebration speaks the new theme's language
        if (was == "Merseybeat" && C.THEMES[i].name == "Yellow and black") achieve("submarine")
        if (Achievements.triedTheme(this, i) >= C.THEMES.size) achieve("themes")
        if (C.glam) achieve("aperture")
        CatWidget.refresh(this)
        if (!C.aero && !C.term && !C.funnies && !C.meta && Looks.cur?.root == null) ValueAnimator.ofObject(ArgbEvaluator(), from, to).apply {
            duration = 200
            addUpdateListener { if (!C.aero && !C.term && !C.funnies && !C.meta && Looks.cur?.root == null) root.setBackgroundColor(it.animatedValue as Int) }
            start()
        }
    }

    internal fun newSheet(): Sheet {
        val s = Sheet(this, secureOn())
        sheets.add(s)
        s.onClose { sheets.remove(s) }
        return s
    }

    internal fun closeSheets() {
        sheets.toList().forEach { it.dismiss() }
    }

    internal fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(root.windowToken, 0)
    }

    internal fun showKeyboard(v: View) {
        v.post {
            v.requestFocus()
            getSystemService(InputMethodManager::class.java)?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    // ================================================================ messages
    internal fun snack(msg: String, error: Boolean = false, action: String? = null, f: (() -> Unit)? = null) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runOnUiThread { snack(msg, error, action, f) }
            return
        }
        if (isDestroyed) return
        snackbar.show(msg, error, action, f)
    }

    /** Safe from any thread: posts to the main thread once. */
    internal fun say(s: String, error: Boolean = false) {
        runOnUiThread { snack(s, error) }
    }

    // ================================================================ clipboard
    internal fun copySecret(pw: String) {
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText("password", pw)
        if (Build.VERSION.SDK_INT >= 33) {
            clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        }
        cm.setPrimaryClip(clip)
        clipText = pw
        clipPending = false
        main.removeCallbacks(clipClear)
        main.postDelayed(clipClear, 60_000)
    }

    private val clipClear = Runnable { clearClipIfOurs() }

    /** Clears the clipboard only if it still holds our password. Android only lets us read it while focused. */
    private fun clearClipIfOurs() {
        val ours = clipText ?: return
        if (!hasWindowFocus() && sheets.isEmpty()) { clipPending = true; return }
        val cm = getSystemService(ClipboardManager::class.java) ?: return
        val cur = try { cm.primaryClip?.getItemAt(0)?.text?.toString() } catch (e: Exception) { null }
        if (cur == ours) cm.clearPrimaryClip()
        clipText = null
        clipPending = false
    }

    // ================================================================ NFC (binder thread: I/O only)
    override fun onTagDiscovered(tag: Tag) {
        when (mode) {
            1 -> writeTag(tag)
            2 -> wipeTag(tag)
            4 -> backupTag(tag)
            5 -> friendCardTag(tag)
            6 -> mailTag(tag)
            0 -> readTag(tag)
            else -> { }
        }
    }

    private fun extract(m: NdefMessage?): ByteArray? =
        m?.records?.firstOrNull { it.tnf == NdefRecord.TNF_MIME_MEDIA && String(it.type) == Vault.MIME }?.payload

    /** The friends record, if the card has one: a typeless record after the notes. */
    private fun extractExt(m: NdefMessage?): ByteArray? =
        m?.records?.firstOrNull { it.tnf == NdefRecord.TNF_UNKNOWN && Ext.isExt(it.payload) }?.payload

    private fun extRecord(b: ByteArray) = NdefRecord(NdefRecord.TNF_UNKNOWN, null, null, b)

    /** The notes record, plus the friends record when there is one. */
    private fun cardMessage(data: ByteArray, ext: ByteArray?) =
        if (ext == null) NdefMessage(NdefRecord.createMime(Vault.MIME, data)) else NdefMessage(NdefRecord.createMime(Vault.MIME, data), extRecord(ext))

    /** Mode 5: read just the profile off a friend's card. */
    private fun friendCardTag(tag: Tag) {
        try {
            val ndef = Ndef.get(tag)
            var ext: ByteArray? = null
            var notes = false
            if (ndef != null) {
                ndef.connect()
                try {
                    val m = ndef.ndefMessage ?: ndef.cachedNdefMessage
                    ext = extractExt(m); notes = extract(m) != null
                } finally { try { ndef.close() } catch (e: Exception) { } }
            }
            val prof = Ext.decode(ext)?.profile
            val hasNotes = notes
            runOnUiThread { friendScan?.invoke(prof, hasNotes) }
        } catch (e: Exception) {
            runOnUiThread { root.buzz(HapticFeedbackConstants.REJECT); snack(Personality.Say.READ_FAILED, error = true) }
        }
    }

    /** Mode 6: put a sealed note on a friend's card, leaving everything else on it exactly as it was. */
    private fun mailTag(tag: Tag) {
        val job = mailJob ?: return
        if (!nfcBusy.compareAndSet(false, true)) return
        var err: String? = null
        try {
            val ndef = Ndef.get(tag)
            if (ndef == null) err = "That card has nothing for friends on it."
            else {
                ndef.connect()
                try {
                    val m: NdefMessage? = ndef.ndefMessage ?: ndef.cachedNdefMessage
                    val cur: ExtData? = Ext.decode(extractExt(m))
                    val prof: Profile? = cur?.profile
                    err = if (m == null || prof == null) "That card has no profile on it, so a note can't be sealed for it."
                    else if (!prof.key.contentEquals(job.key)) "That's not ${job.name}'s card. It belongs to ${prof.name}."
                    else if (cur?.mail != null && !job.replace) MAIL_OCCUPIED
                    else if (!ndef.isWritable) "That card is read-only."
                    else {
                        val ext = Ext.encode(ExtData(prof, job.box))!!
                        val recs = m.records.filterNot { it.tnf == NdefRecord.TNF_UNKNOWN && Ext.isExt(it.payload) } + extRecord(ext)
                        val nm = NdefMessage(recs.toTypedArray())
                        if (nm.toByteArray().size > ndef.maxSize) "Their card is too full for that note. Try a shorter one."
                        else { ndef.writeNdefMessage(nm); null }
                    }
                } finally { try { ndef.close() } catch (e: Exception) { } }
            }
        } catch (e: Exception) {
            err = "Writing the note failed. Hold the card steady and try again."
        } finally {
            nfcBusy.set(false)
        }
        val e = err
        runOnUiThread { mailDone?.invoke(e) }
    }

    /** The friends record this save should carry: my profile (or the card owner's, if it isn't mine) and any note still waiting. */
    internal fun buildExt(dropMail: Boolean = false, dropProfile: Boolean = false): ByteArray? {
        val cur = cardExt
        val curProf = cur?.profile
        val prof = when {
            dropProfile -> null
            curProf != null && !Friends.isMine(this, curProf.key) -> curProf
            else -> Friends.myProfile(this, prefs.getInt("theme", 0))
        }
        val mail = if (dropMail || mailGone || prof == null || curProf == null || !curProf.key.contentEquals(prof.key)) null else cur?.mail
        return Ext.encode(ExtData(prof, mail))
    }

    private fun readTag(tag: Tag) {
        try {
            val ndef = Ndef.get(tag)
            var p: ByteArray? = null
            var f = false
            var cap: Int? = null
            var ext: ByteArray? = null
            if (ndef != null) {
                ndef.connect()
                try {
                    cap = ndef.maxSize
                    val m = ndef.ndefMessage ?: ndef.cachedNdefMessage
                    p = extract(m)
                    ext = extractExt(m)
                    f = p == null && m != null && m.records.any { it.tnf != NdefRecord.TNF_EMPTY }
                } finally {
                    try { ndef.close() } catch (e: Exception) { }
                }
            }
            val rp = p
            val rf = f
            val rc = cap
            val id = Cards.idOf(tag.id)
            val re = ext
            runOnUiThread { onCardArrived(rp, rf, rc, id, re) }
        } catch (e: Exception) {
            runOnUiThread {
                root.buzz(HapticFeedbackConstants.REJECT)
                snack(Personality.Say.READ_FAILED, error = true)
            }
        }
    }

    /** Pure NFC I/O. [cap] is used only for unformatted cards, which can't report a size yet. */
    private fun put(tag: Tag, m: NdefMessage, cap: Int, check: ((ByteArray?) -> String?)?): PutResult {
        val size = m.toByteArray().size
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (check != null) {
                    val e = check(extract(ndef.ndefMessage ?: ndef.cachedNdefMessage))
                    if (e != null) return PutResult(e, ndef.maxSize)
                }
                if (!ndef.isWritable) return PutResult("This card is read-only.", ndef.maxSize)
                if (size > ndef.maxSize) return PutResult(tooBig(ndef.maxSize), ndef.maxSize)
                ndef.writeNdefMessage(m)
                return PutResult(null, ndef.maxSize)
            } finally {
                try { ndef.close() } catch (e: Exception) { }
            }
        }
        val f = NdefFormatable.get(tag) ?: return PutResult("This card can't hold notes.", null)
        if (size > cap) return PutResult(tooBig(cap), null)
        f.connect()
        try { f.format(m) } finally { try { f.close() } catch (e: Exception) { } }
        return PutResult(null, null)
    }

    internal fun tooBig(cap: Int) = Personality.Say.TOO_BIG.format(cap)

    private fun writeTag(tag: Tag) {
        val data = pendingWrite ?: return
        val gen = saveGen
        val known = payload
        val old = oldPass
        val cap = maxSize
        val ext = pendingExt
        if (!nfcBusy.compareAndSet(false, true)) return
        try {
            runOnUiThread { if (gen == saveGen && mode == 1) setSaveState(WRITING) }
            val m = cardMessage(data, ext)
            val r = put(tag, m, cap) { existing ->
                when {
                    existing == null -> null                                  // blank or foreign card
                    known != null && existing.contentEquals(known) -> null    // the card we last read or wrote
                    old != null && Vault.canOpen(existing, old) -> null       // slow fallback
                    else -> Personality.Say.OTHER_CARD
                }
            }
            val tid = Cards.idOf(tag.id)
            runOnUiThread { onWriteDone(gen, data, r.err, r.capacity, tid, ext) }
        } catch (e: Exception) {
            runOnUiThread { onWriteDone(gen, data, "Write failed. Hold the card steady and try again.", null, null, ext) }
        } finally {
            nfcBusy.set(false)
        }
    }

    private fun wipeTag(tag: Tag) {
        val gen = saveGen
        val cap = maxSize
        if (!nfcBusy.compareAndSet(false, true)) return
        try {
            runOnUiThread { if (gen == saveGen && mode == 2) setSaveState(WRITING) }
            val empty = NdefMessage(NdefRecord(NdefRecord.TNF_EMPTY, null, null, null))
            val r = put(tag, empty, cap, null)
            val tid = Cards.idOf(tag.id)
            runOnUiThread { onWipeDone(gen, r.err, r.capacity, tid) }
        } catch (e: Exception) {
            runOnUiThread { onWipeDone(gen, "Wipe failed. Hold the card steady and try again.", null, null) }
        } finally {
            nfcBusy.set(false)
        }
    }

    // ================================================================ card arrival (main thread)
    /** Every card arrival (reader mode and the NDEF intent) comes through here. */
    internal fun onCardArrived(p: ByteArray?, foreign: Boolean, capacity: Int?, id: String?, ext: ByteArray? = null) {
        if (isFinishing || isDestroyed || mode != 0) return
        if (capacity != null && capacity > 0) maxSize = capacity
        root.buzz(HapticFeedbackConstants.CLOCK_TICK)
        if (screen == Screen.TUTORIAL) {
            pendingCard = Arrived(p, foreign, id, ext)
            snack(Personality.Say.CARD_DURING_TOUR)
            return
        }
        val same = p != null && payload != null && p.contentEquals(payload)
        if (same && (cardState == 2 || cardState == 3)) {
            // Same notes, but a friend may have left a note on it since.
            val e = Ext.decode(ext)
            if (!(e?.mail ?: ByteArray(0)).contentEquals(cardExt?.mail ?: ByteArray(0))) { cardExt = e; mailGone = false; render() }
            else cardExt = e
        }
        if (cardState == 3 && same) {
            snack(Personality.Say.SAME_CARD_OPEN)
            return
        }
        if (cardState == 2 && same) {
            snack(Personality.Say.SAME_CARD_LOCKED)
            return
        }
        if (hasUnsaved()) {
            showUnsavedSheet(p, foreign, id, ext)
            return
        }
        gotCard(p, foreign, id, ext)
    }

    internal fun gotCard(p: ByteArray?, foreign: Boolean, id: String?, ext: ByteArray? = null) {
        closeSheets()
        cardId = id
        cardExt = Ext.decode(ext)
        mailGone = false
        wrongInRow = 0
        cardGen++
        unlocking = false
        fpMismatch = false
        pass = null; oldPass = null; passChanged = false
        notes.clear(); plugins.clear(); dirty = false; payload = p; this.foreign = foreign
        baseline = emptyList(); basePlugins = emptySet(); pet = null; basePet = ""
        editing = null; editField = null; burnNote = null; boardNote = null; filterTag = null; query = ""
        screen = Screen.TAB; tab = Tab.NOTES
        bumpStats("reads")
        achieve("hello")
        if (getSharedPreferences("stats", MODE_PRIVATE).getInt("streak", 0) >= 7) achieve("streak_7")
        cardState = if (p == null) 1 else 2
        hideKeyboard()
        render()
        if (p != null && fpAvailable()) fingerprintUnlock()
    }

    /** dirty, or the open editor differs from its note (or holds a new or burning note). */
    internal fun hasUnsaved(): Boolean {
        if (cardState != 3) return false
        if (dirty) return true
        val n = editing ?: return false
        val t = editField?.text?.toString() ?: draft
        return t != n.text || (n.isNew && t.isNotBlank()) || burnNote != null
    }

    /** Notes changed, added or removed, plus plugin and password changes. */
    internal fun changeCount(): Int {
        val left = HashMap<String, Int>()
        baseline.forEach { left[it] = (left[it] ?: 0) + 1 }
        var added = 0
        notes.forEach { n ->
            val s = Codec.encodeNote(n)
            val c = left[s] ?: 0
            if (c > 0) left[s] = c - 1 else added++
        }
        val removed = left.values.sum()
        var n = maxOf(added, removed)
        if (plugins != basePlugins) n++
        if (petEnc() != basePet) n++
        if (passChanged || oldPass == null) n++
        return n
    }

    /** True if this text (with the note's flags) is exactly what the card holds. */
    internal fun onCard(n: Note, text: String): Boolean =
        !n.isNew && Codec.encodeNote(Note(text, n.pinned, n.burn, n.repeat, n.reset)) in baseSet

    /** Clears dirty when the notes ended up identical to the card again. */
    private fun settleDirty() {
        if (dirty && cardState == 3 && oldPass != null && !passChanged && editing == null && changeCount() == 0) dirty = false
    }

    internal fun usedBytes() = Vault.estimate(Codec.encode(notes.toList(), plugins.toSet(), cardPet()))

    private fun showUnsavedSheet(p: ByteArray?, foreign: Boolean, id: String?, ext: ByteArray?) {
        closeSheets()
        val s = newSheet()
        val same = p != null && payload != null && p.contentEquals(payload)
        val blank = p == null && payload == null
        val head = row()
        head.addView(dot(C.GEM), lin(dp(8), dp(8)).apply { setMargins(0, 0, dp(10), 0) })
        head.addView(tv(Personality.Say.SWITCHED_CARD_TITLE, 18f, C.TEXT, bold = true), lin(0, -2, 1f))
        s.add(head)
        val sub = tv(
            when {
                same -> "This card was tapped."
                blank -> "A blank card was tapped."
                foreign -> "A card with other data was tapped."
                else -> "A different card was tapped."
            }, 14f, C.SUBTEXT
        )
        s.add(sub, 4, 16)
        val save = Btn(this, "Save to this card", Btn.PRIMARY, R.drawable.ic_nfc).tap { s.dismiss(); startSave() }
        if (same || blank) {
            s.add(save, 0, 8)
        } else if (p != null && oldPass != null) {
            // Only if it's the card you unlocked: check with the old password, off the main thread.
            save.setLabel("Checking this card…")
            save.setBusy(true)
            save.setOn(false)
            s.add(save, 0, 8)
            val old = oldPass
            val gen = cardGen
            worker.execute {
                val ok = old != null && Vault.canOpen(p, old)
                runOnUiThread {
                    if (isDestroyed || !s.isShowing || gen != cardGen) return@runOnUiThread
                    if (ok) {
                        save.setBusy(false); save.setOn(true); save.setLabel("Save to this card")
                        sub.text = "This card was tapped."
                    } else {
                        save.visibility = View.GONE
                    }
                }
            }
        }
        s.add(Btn(this, "Discard and open new card", Btn.DANGER).tap {
            s.dismiss()
            editing = null; editField = null; burnNote = null
            gotCard(p, foreign, id, ext)
        }, 0, 8)
        s.add(Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() })
        s.show()
    }

    // ================================================================ unlock
    internal fun tryOpen(pw: String, viaFp: Boolean = false, slot: String? = null) {
        val p = payload ?: return
        if (unlocking) return
        if (pw.isEmpty()) { lockField?.error = true; return }
        if (worker.isShutdown) return
        unlocking = true
        setUnlockBusy(true)
        val gen = cardGen
        worker.execute {
            var ns: MutableList<Note>? = null
            var ps: MutableSet<Char>? = null
            var pt: Pet? = null
            try {
                val n = mutableListOf<Note>()
                val s = mutableSetOf<Char>()
                pt = Codec.decode(Vault.open(p, pw), n, s)
                ns = n; ps = s
            } catch (e: Exception) { }
            val rn = ns
            val rp = ps
            val rt = pt
            runOnUiThread { onOpenResult(gen, pw, rn, rp, rt, viaFp, slot) }
        }
    }

    private fun onOpenResult(gen: Int, pw: String, ns: MutableList<Note>?, ps: MutableSet<Char>?, pt: Pet?, viaFp: Boolean, slot: String?) {
        if (isDestroyed || gen != cardGen) return
        unlocking = false
        val id = cardId
        if (ns == null || ps == null) {
            setUnlockBusy(false)
            // Only this card's own saved password being wrong means it's out of date.
            if (viaFp && slot != null && slot != PassVault.LEGACY) fpMismatch = true
            if (!viaFp && ++wrongInRow >= 3) achieve("who")
            wrongPassword(viaFp)
            return
        }
        wrongInRow = 0
        // The old single saved password just opened this card: it belongs here from now on.
        if (viaFp && slot == PassVault.LEGACY && id != null) PassVault.adoptLegacy(this, id)
        val offer = !viaFp && id != null && PassVault.hasAny(this) &&
            (fpMismatch || (!PassVault.hasOwn(this, id) && !Cards.fpDeclined(this, id)))
        val update = fpMismatch
        fpMismatch = false
        notes.clear(); notes.addAll(ns)
        plugins.clear(); plugins.addAll(ps)
        baseline = notes.map { Codec.encodeNote(it) }
        basePlugins = plugins.toSet()
        pet = pt
        basePet = petEnc()
        pass = pw; oldPass = pw; passChanged = false
        cardState = 3; dirty = false
        root.buzz(HapticFeedbackConstants.CONFIRM)
        hideKeyboard()
        applyRepeats()
        render()
        refreshWidget()
        if (offer) offerFingerprint(update)
    }

    /**
     * Fingerprint unlock keeps one saved password. When it belongs to another card, offer to switch
     * it to the card that's open now.
     */
    /** Offer fingerprint unlock for this card ([update]: its saved password is out of date). */
    internal fun offerFingerprint(update: Boolean = false) {
        val id = cardId ?: return
        if (cardState != 3 || passChanged) return
        val s = newSheet()
        val head = row()
        head.addView(icon(R.drawable.ic_fingerprint, 24, C.GEM), lin(dp(24), dp(24)).apply { setMargins(0, 0, dp(10), 0) })
        head.addView(tv(if (update) Personality.Say.FP_UPDATE_TITLE else Personality.Say.FP_OFFER_TITLE, 18f, C.TEXT, bold = true), lin(0, -2, 1f))
        s.add(head)
        s.add(tv(if (update) Personality.Say.FP_UPDATE_SUB else Personality.Say.FP_OFFER_SUB, 14f, C.SUBTEXT), 6, 18)
        s.add(Btn(this, if (update) "Update fingerprint" else "Use fingerprint", Btn.PRIMARY, R.drawable.ic_fingerprint).tap {
            s.dismiss()
            savePasswordFlow { }
        }, 0, 8)
        s.add(Btn(this, "Not now", Btn.QUIET).tap {
            if (!update) Cards.setFpDeclined(this, id, true)
            s.dismiss()
        })
        s.show()
    }

    internal fun setUnlockBusy(b: Boolean) {
        unlockBtn?.let { it.setBusy(b); it.setLabel(if (b) "Unlocking…" else "Unlock"); it.isEnabled = !b }
        fpBtn?.isEnabled = !b
        fpBtn?.alpha = if (b) 0.4f else 1f
        lockField?.edit?.isEnabled = !b
    }

    private fun wrongPassword(viaFp: Boolean = false) {
        lockField?.error = true
        lockErr?.text = if (viaFp) Personality.Say.FP_OTHER_CARD else Personality.Say.WRONG_PASSWORD
        lockEyes?.flash(CatEyes.SQUINT, 1400)
        lockErr?.visibility = View.VISIBLE
        lockCard?.let { c ->
            val d = dpf(6f)
            android.animation.ObjectAnimator.ofFloat(c, View.TRANSLATION_X, 0f, d, -d, d, -d, d, -d, 0f).apply {
                duration = 250
                start()
            }
        }
        root.buzz(HapticFeedbackConstants.REJECT)
    }

    /** Unticks repeating checklists that are due. Returns true if any text changed. */
    internal fun applyRepeats(): Boolean {
        if ('r' !in appPlugins || cardState != 3) return false
        val today = LocalDate.now().toEpochDay().toInt()
        var changed = false
        notes.forEach { n ->
            if (n.repeat == ' ') return@forEach
            val gap = if (n.repeat == 'd') 1 else 7
            if (today - n.reset < gap) return@forEach
            if (n === editing) {
                val ef = editField
                val cur = ef?.text?.toString() ?: draft
                val t = Features.untick(cur)
                if (t != cur) {
                    if (ef != null) {
                        val a = ef.selectionStart
                        val b = ef.selectionEnd
                        ef.text.replace(0, ef.text.length, t)
                        if (a >= 0 && b >= 0) ef.setSelection(minOf(a, t.length), minOf(b, t.length))
                    }
                    draft = t
                    changed = true
                }
            } else {
                val t = Features.untick(n.text)
                if (t != n.text) { n.text = t; changed = true }
            }
            n.reset = today
        }
        if (changed) {
            dirty = true
            snack(Personality.Say.REPEATS_RESET)
        }
        return changed
    }

    internal fun fingerprintUnlock() {
        if (unlocking) return
        val slot = PassVault.slotFor(this, cardId) ?: return
        val c = try {
            PassVault.decryptCipher(this, slot)
        } catch (e: KeyPermanentlyInvalidatedException) {
            PassVault.forgetAll(this)
            snack("Fingerprints changed, so fingerprint unlock was turned off. Type your password.", error = true)
            render()
            return
        } catch (e: Exception) {
            snack("Fingerprint unlock is unavailable right now.", error = true)
            return
        }
        auth(c, "Unlock card", {}) { cipher ->
            val pw = try { PassVault.load(this, slot, cipher) } catch (e: Exception) { null }
            if (pw == null) snack("Fingerprint unlock is unavailable right now.", error = true) else tryOpen(pw, viaFp = true, slot = slot)
        }
    }

    internal fun savePasswordFlow(done: (Boolean) -> Unit) {
        val p = pass
        if (p == null || cardState != 3) { snack("Unlock a card first."); done(false); return }
        if (passChanged) { snack("Save the new password to the card first."); done(false); return }
        val id = cardId
        if (id == null) { snack("This phone can't tell this card apart from others, so fingerprint can't be saved for it."); done(false); return }
        val c = try { PassVault.encryptCipher() } catch (e: Exception) {
            snack("Fingerprint setup failed. Is a fingerprint enrolled on this phone?", error = true)
            done(false)
            return
        }
        auth(c, "Turn on fingerprint unlock", { done(false) }) { cipher ->
            try {
                PassVault.store(this, id, cipher, p)
                Cards.setFpDeclined(this, id, false)
                snack("Fingerprint unlock is on for this card.")
                done(true)
            } catch (e: Exception) {
                snack("Fingerprint setup failed.", error = true)
                done(false)
            }
        }
    }

    private fun auth(c: Cipher, title: String, fail: () -> Unit, ok: (Cipher) -> Unit) {
        val prompt = BiometricPrompt.Builder(this)
            .setTitle(title)
            .setNegativeButton("Cancel", mainExecutor) { _, _ -> fail() }
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(
            BiometricPrompt.CryptoObject(c), CancellationSignal(), mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) {
                    val ci = r.cryptoObject?.cipher
                    if (ci != null) ok(ci) else fail()
                }

                override fun onAuthenticationError(code: Int, s: CharSequence?) {
                    val quiet = code == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                        code == BiometricPrompt.BIOMETRIC_ERROR_CANCELED ||
                        code == 13 // BIOMETRIC_ERROR_NEGATIVE_BUTTON (hidden in the framework class)
                    if (!quiet) snack(s?.toString() ?: "Fingerprint unlock is unavailable right now.", error = true)
                    fail()
                }
            })
    }

    /** Unlocks an achievement once, and celebrates it when no panel is in the way. */
    internal fun achieve(key: String) {
        val a = Achievements.unlock(this, key) ?: return
        celebrate(a.shown, 0)
    }

    private fun celebrate(title: String, tries: Int) {
        if (isDestroyed) return
        if (sheets.isNotEmpty() && tries < 12) {
            main.postDelayed({ celebrate(title, tries + 1) }, 700)
            return
        }
        snack(Personality.Say.ACHIEVEMENT.format(title))
    }

    private fun saveAchievements(payloadSize: Int) {
        achieve("first_save")
        val saves = getSharedPreferences("stats", MODE_PRIVATE).getInt("saves", 0)
        if (saves >= 10) achieve("saves_10")
        if (saves >= 100) achieve("saves_100")
        val h = java.time.LocalTime.now().hour
        if (h < 5) achieve("night_owl")
        if (h in 5..6) achieve("early_bird")
        if (getSharedPreferences("stats", MODE_PRIVATE).getInt("streak", 0) >= 7) achieve("streak_7")
        if (Vault.ndefSize(payloadSize) * 10 >= maxSize * 9) achieve("full")
        if (C.ritual) achieve("devotee")
        if (C.pop) achieve("pressed")
        if (C.paper) achieve("ink")
        if (C.festive) achieve("merry")
        if (C.glam) {
            achieve("kindness")
            val n = Achievements.bump(this, "glam_saves")
            if (n >= 6) achieve("sunflower")
            if (n >= 25) achieve("kiss")
        }
        if (C.cosmic) achieve("crazy_diamond")
        if (C.aero) achieve("glass_act")
        if (C.liminal) achieve("damp_carpet")
        if (C.plaid) achieve("smoke")
        if (C.term) achieve("riced")
        if (C.mmo) { achieve("adventurer"); questSaved() }
        if (C.dig) achieve("dig_save")
        if (C.dual) achieve("dual_save")
        if (C.vintage) achieve("vintage_save")
        if (C.funnies) achieve("funnies_save")
        if (C.kawaii) achieve("kawaii_save")
        if (C.other) achieve("other_save")
        if (C.lab) achieve("lab_save")
        if (C.drop) achieve("drop_save")
        if (C.poly) achieve("poly_save")
        if (C.meta) achieve("meta_save")
        Looks.cur?.let { achieve(it.saveAch) }
        if (C.pop && Achievements.bump(this, "pop_saves") >= 10) achieve("abbey_road")
        val d = java.time.LocalDate.now()
        if (d.monthValue == 12 && d.dayOfMonth == 24) achieve("eve")
    }

    /** The cat was petted. */
    internal fun petted() {
        achieve("pet_1")
        if (Achievements.bump(this, "pets") >= 25) achieve("pet_25")
    }

    private fun bumpStats(kind: String) {
        val p = getSharedPreferences("stats", MODE_PRIVATE)
        val today = LocalDate.now().toEpochDay()
        val last = p.getLong("last", -1L)
        var streak = p.getInt("streak", 0)
        if (last != today) streak = if (last == today - 1) streak + 1 else 1
        p.edit().putInt(kind, p.getInt(kind, 0) + 1).putInt("streak", streak).putLong("last", today).apply()
    }

    // ================================================================ save
    internal fun trySave() {
        if (usedBytes() > maxSize) {
            root.buzz(HapticFeedbackConstants.REJECT)
            snack("Too big for this card. Trim notes or turn off a card plugin.", error = true)
            return
        }
        startSave()
    }

    /** Snapshot on main, seal on the worker, then wait for a tap. Writing itself is pure NFC I/O. */
    internal fun startSave() {
        if (cardState != 3 || worker.isShutdown) return
        val p = pass ?: return
        if (nfcState != 0) {
            snack(if (nfcState == 1) "NFC is off. Turn it on to save." else "This phone has no NFC.", error = true,
                action = if (nfcState == 1) "Settings" else null) { openNfcSettings() }
            return
        }
        if (screen == Screen.EDIT) {
            hideKeyboard()
            leaveEdit()
            screen = Screen.TAB
            render()
        }
        val snapNotes = notes.map { Note(it.text, it.pinned, it.burn, it.repeat, it.reset) }
        val snapPlugs = plugins.toSet()
        val snapPet = cardPet()?.let { Pet(it.name, it.born, it.fedHour) }
        val snapPetEnc = snapPet?.let { Codec.encodePet(it) } ?: ""
        val pwChanged = passChanged
        val wasNew = oldPass == null
        val cap = maxSize
        // The friends record rides along if there's room. Notes always come first: the note from a
        // friend is left off before the profile, and the profile before the notes.
        val extFull = buildExt()
        val extNoMail = buildExt(dropMail = true)
        showSaveSheet(KIND_SAVE)
        saveGen++
        val gen = saveGen
        mode = 3
        pendingWrite = null
        setSaveState(PREPARING)
        setBytes(Vault.estimate(Codec.encode(snapNotes, snapPlugs, snapPet)), cap)
        worker.execute {
            var data: ByteArray? = null
            var size = 0
            var ext: ByteArray? = null
            var leftOff: String? = null
            try {
                data = Vault.seal(Codec.encode(snapNotes, snapPlugs, snapPet), p)
                size = cardMessage(data, null).toByteArray().size
                val tries = mutableListOf<Pair<ByteArray?, String?>>()
                if (extFull != null) tries.add(extFull to null)
                if (extNoMail != null && !extNoMail.contentEquals(extFull)) tries.add(extNoMail to "The note from your friend was left off to make room.")
                for ((cand, why) in tries) {
                    val sz2 = cardMessage(data, cand).toByteArray().size
                    if (sz2 <= cap) { ext = cand; size = sz2; leftOff = why; break }
                }
                if (ext == null && extFull != null) leftOff = "Your friends profile was left off to make room."
            } catch (e: Exception) { }
            val d = data
            val sz = size
            val dExt = ext
            val dLeft = leftOff
            runOnUiThread {
                if (isDestroyed || gen != saveGen || saveSheet == null) return@runOnUiThread
                if (d == null) {
                    mode = 3
                    setSaveState(ERROR, "Couldn't encrypt the notes. Try again.")
                    root.buzz(HapticFeedbackConstants.REJECT)
                    return@runOnUiThread
                }
                setBytes(sz, cap)
                if (sz > cap) {
                    mode = 3
                    setSaveState(ERROR, tooBig(cap), retry = false)
                    root.buzz(HapticFeedbackConstants.REJECT)
                    return@runOnUiThread
                }
                prepared = Prepared(gen, snapNotes.map { Codec.encodeNote(it) }, snapPlugs, p, pwChanged, d, wasNew, snapPetEnc)
                pendingExt = dExt
                extLeftOff = dLeft
                pendingWrite = d
                mode = 1
                setSaveState(WAITING)
            }
        }
    }

    private fun onWriteDone(gen: Int, data: ByteArray, err: String?, cap: Int?, tid: String?, ext: ByteArray? = null) {
        if (isDestroyed) return
        if (cap != null && cap > 0) maxSize = cap
        if (err != null) {
            if (gen != saveGen) return
            mode = 3
            setSaveState(ERROR, err)
            root.buzz(HapticFeedbackConstants.REJECT)
            return
        }
        // The card now holds [data], even if the sheet was cancelled meanwhile.
        val pr = prepared
        if (pr == null || pr.gen != gen || !pr.data.contentEquals(data)) return
        payload = data
        cardExt = Ext.decode(ext)
        if (cardExt?.mail == null) mailGone = false
        if (cardExt?.profile != null && Friends.isMine(this, cardExt?.profile?.key)) achieve("profile_on")
        extLeftOff?.let { why -> main.postDelayed({ if (!isDestroyed) snack(why) }, 1800) }
        extLeftOff = null
        oldPass = pr.pass
        baseline = pr.noteItems
        basePlugins = pr.plugins
        basePet = pr.pet
        val same = notes.map { Codec.encodeNote(it) } == pr.noteItems && plugins == pr.plugins && pass == pr.pass && petEnc() == pr.pet
        if (same) {
            dirty = false
            notes.forEach { it.isNew = false }
        }
        if (pass == pr.pass) passChanged = false
        // A new card's notes may have gone onto a different blank card than the one first tapped.
        val before = cardId
        if (tid != null && tid != before) {
            if (pr.wasNew && before != null && Cards.name(this, tid) == null) Cards.name(this, before)?.let { Cards.setName(this, tid, it) }
            cardId = tid
        }
        val id = cardId
        if (pr.passChanged && id != null) PassVault.forget(this, id)
        if (id != null) Cards.markSaved(this, id)
        cardState = 3
        pendingWrite = null
        if (gen == saveGen) mode = 0
        bumpStats("saves")
        saveAchievements(data.size)
        root.buzz(HapticFeedbackConstants.CONFIRM)
        if (gen == saveGen && saveSheet != null) setSaveState(SUCCESS, pwChanged = pr.passChanged)
        WidgetData.saved(this)
        render()
        refreshWidget()
        // A brand-new card has its own password: offer fingerprint for it if it's in use elsewhere.
        if (pr.wasNew && !pr.passChanged && id != null && PassVault.hasAny(this) && !PassVault.hasOwn(this, id)) {
            main.postDelayed({ if (!isDestroyed && sheets.isEmpty()) offerFingerprint() }, 1400)
        }
    }

    internal fun startWipe() {
        if (nfcState != 0) {
            snack(if (nfcState == 1) "NFC is off. Turn it on to wipe a card." else "This phone has no NFC.", error = true)
            return
        }
        showSaveSheet(KIND_WIPE)
        saveGen++
        pendingWrite = null
        mode = 2
        setSaveState(WAITING)
    }

    private fun onWipeDone(gen: Int, err: String?, cap: Int?, tid: String?) {
        if (isDestroyed) return
        if (cap != null && cap > 0) maxSize = cap
        if (gen != saveGen) return
        if (err != null) {
            mode = 3
            setSaveState(ERROR, err)
            root.buzz(HapticFeedbackConstants.REJECT)
            return
        }
        mode = 0
        cardGen++
        cardExt = null; mailGone = false
        unlocking = false
        if (tid != null) {
            Cards.forget(this, tid)
            PassVault.forget(this, tid)
        }
        cardId = tid
        achieve("wiped")
        payload = null; pass = null; oldPass = null; passChanged = false; foreign = false
        notes.clear(); plugins.clear(); dirty = false; cardState = 1
        baseline = emptyList(); basePlugins = emptySet(); pet = null; basePet = ""
        editing = null; editField = null; burnNote = null; boardNote = null
        screen = Screen.TAB; tab = Tab.NOTES
        root.buzz(HapticFeedbackConstants.CONFIRM)
        setSaveState(SUCCESS)
        render()
        refreshWidget()
    }

    /** Clones the card as it is (same encrypted bytes, same password) onto another card. */
    internal fun startBackup() {
        val p = payload
        if (cardState != 3 || p == null || oldPass == null) { snack("Unlock a card first."); return }
        if (hasUnsaved()) {
            snack(Personality.Say.BACKUP_SAVE_FIRST, action = "Save") { trySave() }
            return
        }
        if (nfcState != 0) {
            snack(if (nfcState == 1) Personality.Say.NFC_OFF else Personality.Say.NO_NFC, error = true)
            return
        }
        showSaveSheet(KIND_BACKUP)
        saveGen++
        pendingWrite = null
        backupData = p
        mode = 4
        setSaveState(WAITING)
    }

    private fun backupTag(tag: Tag) {
        val data = backupData ?: return
        val gen = saveGen
        val mainId = cardId
        val cap = maxSize
        val tid = Cards.idOf(tag.id)
        // Decided here on purpose: a card with the same password but different notes is NOT a backup.
        val earlierBackup = Cards.isBackupOf(this, tid, mainId)
        if (!nfcBusy.compareAndSet(false, true)) return
        try {
            if (mainId != null && tid == mainId) {
                runOnUiThread { onBackupDone(gen, Personality.Say.BACKUP_SAME_CARD, tid) }
                return
            }
            runOnUiThread { if (gen == saveGen && mode == 4) setSaveState(WRITING) }
            val m = NdefMessage(NdefRecord.createMime(Vault.MIME, data))
            val r = put(tag, m, cap) { existing ->
                when {
                    existing == null -> null                                  // blank or foreign card
                    existing.contentEquals(data) -> null                      // already this backup
                    earlierBackup -> null                                     // a backup this phone made of this card
                    else -> Personality.Say.BACKUP_OTHER
                }
            }
            runOnUiThread { onBackupDone(gen, r.err, tid) }
        } catch (e: Exception) {
            runOnUiThread { onBackupDone(gen, "Backup failed. Hold the card steady and try again.", tid) }
        } finally {
            nfcBusy.set(false)
        }
    }

    private fun onBackupDone(gen: Int, err: String?, tid: String?) {
        if (isDestroyed || gen != saveGen) return
        if (err != null) {
            mode = 3
            setSaveState(ERROR, err)
            root.buzz(HapticFeedbackConstants.REJECT)
            return
        }
        mode = 0
        backupData = null
        val id = cardId
        if (id != null) Cards.markBackup(this, id)
        if (id != null && tid != null) Cards.setBackupOf(this, tid, id)
        if (tid != null && Cards.name(this, tid) == null) {
            Cards.setName(this, tid, (Cards.name(this, id) ?: "Card") + " (backup)")
        }
        // The backup is a full card with the same password, so fingerprint works on it too.
        if (tid != null && id != null && PassVault.hasOwn(this, id)) Cards.setFpDeclined(this, tid, false)
        root.buzz(HapticFeedbackConstants.CONFIRM)
        achieve("backup")
        setSaveState(SUCCESS)
        render()
        refreshWidget()
    }

    /** Back or Cancel on the save sheet. */
    private fun cancelWrite() {
        mode = 0
        saveGen++
        pendingWrite = null
        backupData = null
    }

    internal fun openNfcSettings() {
        try {
            startActivity(Intent(android.provider.Settings.ACTION_NFC_SETTINGS))
        } catch (e: Exception) {
            try { startActivity(Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)) } catch (e2: Exception) { }
        }
    }

    // ---- save sheet UI
    private fun showSaveSheet(kind: Int) {
        saveSheet = null   // so the old sheet's close can't cancel the new write
        closeSheets()
        sheetKind = kind
        val wipe = kind == KIND_WIPE
        val s = newSheet()
        s.setCanceledOnTouchOutside(false)
        s.onClose {
            if (saveSheet === s) {
                saveSheet = null
                cancelWrite()
            }
        }
        val vis = FrameLayout(this)
        val center: View = if (Personality.CAT_EYES) {
            CatEyes(this, if (wipe) C.RED else C.AMBER).also {
                vis.addView(it, FrameLayout.LayoutParams(dp(220), dp(96), Gravity.CENTER))
            }
        } else {
            icon(if (wipe) R.drawable.ic_trash else R.drawable.ic_nfc, 56, if (wipe) C.RED else C.GEM).also {
                vis.addView(it, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
            }
        }
        val spin = Spinner(this, C.GEM)
        vis.addView(spin, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
        s.body.addView(vis, lin(-1, dp(120)).apply { setMargins(0, 0, 0, dp(12)) })
        val title = tv("", 20f, if (wipe) C.RED else C.TEXT, bold = true).apply { gravity = Gravity.CENTER; typeface = HEAD }
        s.add(title)
        val sub = tv("", 14f, C.SUBTEXT).apply { gravity = Gravity.CENTER }
        s.add(sub, 4, 0)
        val bytesRow = row().apply { gravity = Gravity.CENTER; visibility = if (kind == KIND_SAVE) View.VISIBLE else View.GONE }
        val bytes = tv("", 12f, C.TEXT_MUTED).apply { typeface = android.graphics.Typeface.MONOSPACE }
        bytesRow.addView(bytes, lin(-2, -2).apply { setMargins(0, 0, dp(10), 0) })
        val mini = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; background = shape(C.SURFACE2, 3) }
        bytesRow.addView(mini, lin(dp(110), dp(6)))
        s.add(bytesRow, 14, 0)
        val buttons = col()
        s.add(buttons, 20, 0)
        ssVisual = vis; ssCenter = center; ssSpin = spin; ssTitle = title; ssSub = sub
        ssBytes = bytes; ssMini = mini; ssButtons = buttons
        saveSheet = s
        s.show()
    }

    private fun setBytes(used: Int, cap: Int) {
        ssBytes?.text = "$used / $cap bytes"
        val m = ssMini ?: return
        m.removeAllViews()
        val frac = (used.toFloat() / cap).coerceIn(0f, 1f)
        val c = when { used > cap -> C.RED; frac >= 0.8f -> C.AMBER; else -> C.GEM }
        m.addView(View(this).apply { background = shape(c, 3) }, lin(0, -1, frac))
        m.addView(View(this), lin(0, -1, 1f - frac))
    }

    internal fun setSaveState(st: Int, msg: String? = null, retry: Boolean = true, pwChanged: Boolean = false) {
        val s = saveSheet ?: return
        val center = ssCenter ?: return
        val spin = ssSpin ?: return
        val vis = ssVisual ?: return
        val title = ssTitle ?: return
        val sub = ssSub ?: return
        val buttons = ssButtons ?: return
        val eyes = center as? CatEyes
        buttons.removeAllViews()
        for (i in vis.childCount - 1 downTo 0) if (vis.getChildAt(i) is Mark) vis.removeViewAt(i)
        center.visibility = View.VISIBLE
        spin.visibility = View.GONE
        val cancel = Btn(this, "Cancel", Btn.QUIET).tap { s.dismiss() }
        when (st) {
            PREPARING -> {
                if (eyes != null) eyes.mood = CatEyes.SLEEPY else { center.visibility = View.INVISIBLE; spin.visibility = View.VISIBLE }
                title.text = Personality.Say.SAVE_PREPARING
                sub.text = Personality.Say.SAVE_PREPARING_SUB
                buttons.addView(cancel, lpm())
            }
            WAITING -> {
                eyes?.mood = CatEyes.WATCH
                title.text = when (sheetKind) {
                    KIND_WIPE -> Personality.Say.WIPE_WAITING
                    KIND_BACKUP -> Personality.Say.BACKUP_WAITING
                    else -> Personality.Say.SAVE_WAITING
                }
                sub.text = if (sheetKind == KIND_BACKUP) Personality.Say.BACKUP_WAITING_SUB else Personality.Say.SAVE_WAITING_SUB
                buttons.addView(cancel, lpm())
            }
            WRITING -> {
                eyes?.mood = CatEyes.WATCH
                title.text = Personality.Say.SAVE_WRITING
                sub.text = "Don't move the card yet."
                buttons.addView(cancel, lpm())
            }
            SUCCESS -> {
                if (eyes != null) eyes.mood = CatEyes.HAPPY
                else {
                    center.visibility = View.INVISIBLE
                    vis.addView(Mark(this, true), FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER))
                }
                title.text = when (sheetKind) {
                    KIND_WIPE -> Personality.Say.WIPED
                    KIND_BACKUP -> Personality.Say.BACKED_UP
                    else -> Personality.Say.SAVED
                }
                if (pwChanged) {
                    sub.text = "Turn fingerprint unlock back on in Settings"
                    buttons.addView(Btn(this, "Open Settings", Btn.PRIMARY, R.drawable.ic_fingerprint).tap {
                        s.dismiss(); tab = Tab.SETTINGS; screen = Screen.TAB; render()
                    }, lpm(0, 8))
                    buttons.addView(Btn(this, "Done", Btn.QUIET).tap { s.dismiss() }, lpm())
                } else {
                    sub.text = when (sheetKind) {
                        KIND_WIPE -> Personality.Say.WIPED_SUB
                        KIND_BACKUP -> Personality.Say.BACKED_UP_SUB
                        else -> Personality.Say.SAVED_SUB
                    }
                    main.postDelayed({ if (saveSheet === s) s.dismiss() }, 1100)
                }
            }
            ERROR -> {
                center.visibility = View.INVISIBLE
                vis.addView(Mark(this, false), FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER))
                title.text = when (sheetKind) {
                    KIND_WIPE -> "Couldn't wipe the card"
                    KIND_BACKUP -> "Couldn't back up"
                    else -> Personality.Say.SAVE_FAILED
                }
                sub.text = msg ?: "Something went wrong."
                if (retry) {
                    buttons.addView(Btn(this, "Try again", Btn.PRIMARY).tap {
                        if (saveWipe) { mode = 2; setSaveState(WAITING) }
                        else if (sheetKind == KIND_BACKUP) { mode = 4; setSaveState(WAITING) }
                        else if (pendingWrite != null) { mode = 1; setSaveState(WAITING) }
                        else { s.dismiss(); main.post { startSave() } }
                    }, lpm(0, 8))
                }
                buttons.addView(cancel, lpm())
            }
        }
    }

    // ================================================================ render
    internal fun render() {
        // Keep the editor's cursor and scroll position across a full rebuild.
        val ef = editField
        val keepNote = if (screen == Screen.EDIT) editing else null
        val selS = ef?.selectionStart ?: -1
        val selE = ef?.selectionEnd ?: -1
        val focused = ef?.hasFocus() == true
        val key = "$screen/$tab/${System.identityHashCode(editing)}/${System.identityHashCode(boardNote)}"
        val scrollY = sv.scrollY
        // Paper turns the page like an e-reader instead of fading.
        val turning = C.paper && key != lastKey && root.isLaidOut
        val ghost = if (turning) EInk.snapshot(root) else null
        if (!focused && !C.paper) TransitionManager.beginDelayedTransition(content, Fade().setDuration(T.FADE_MS))
        content.removeAllViews()
        bar.removeAllViews()
        bar.background = null
        bar.setPadding(0, 0, 0, 0)
        lockCard = null; lockEyes = null; lockField = null; lockErr = null; unlockBtn = null; fpBtn = null
        edPin = null; edBurn = null; edRepeat = null; edLinks = null; edDot = null; edState = null; wordsView = null
        editField = null
        when (screen) {
            Screen.TUTORIAL -> tutorial()
            Screen.EDIT -> editScreen()
            Screen.CARDS -> cardsScreen()
            Screen.BOARD -> boardScreen()
            Screen.ALTAR -> altarScreen()
            Screen.DARK -> darkSideScreen()
            Screen.AQUA -> aquariumScreen()
            Screen.NOCLIP -> noclipScreen()
            Screen.COCKPIT -> cockpitScreen()
            Screen.TERM -> terminalScreen()
            Screen.SKILLS -> skillsScreen()
            Screen.MINE -> mineScreen()
            Screen.DOODLE -> doodleScreen()
            Screen.TELEGRAPH -> telegraphScreen()
            Screen.OMIKUJI -> omikujiScreen()
            Screen.TEST -> testScreen()
            Screen.DESIGN -> designScreen()
            Screen.META -> metaScreen()
            Screen.SNAKE -> snakeScreen()
            Screen.LOOK -> lookPage()
            Screen.FRIENDS -> friendsScreen()
            Screen.TAB -> when (tab) {
                Tab.NOTES -> notesTab()
                Tab.SEARCH -> searchTab()
                Tab.PLUGINS -> pluginsTab()
                Tab.SETTINGS -> settingsTab()
            }
        }
        bar.visibility = if (bar.childCount == 0) View.GONE else View.VISIBLE
        // Snow only drifts behind the main tabs, never behind the editor where you're typing
        snow?.visibility = if (Looks.cur?.backdrop != null || C.aero || C.liminal || C.plaid || C.dig || C.vintage || C.kawaii || C.other || C.lab || C.drop || screen == Screen.TAB || screen == Screen.TUTORIAL || screen == Screen.DARK) View.VISIBLE else View.GONE
        // Aero's sky stays behind every screen, but holds still behind the editor (or when motion is off)
        (snow as? AeroBackdrop)?.calm = screen == Screen.EDIT || !prefs.getBoolean("aero_motion", Personality.AERO_MOTION)
        // Backrooms: the wallpaper's always there; its lights don't flicker while you type
        (snow as? CaveWall)?.calm = screen == Screen.EDIT
        (snow as? FilmGrain)?.calm = screen == Screen.EDIT
        (snow as? Sakura)?.calm = screen == Screen.EDIT
        (snow as? Damask)?.calm = screen == Screen.EDIT
        (snow as? Calm)?.calm = screen == Screen.EDIT
        (snow as? WarpField)?.calm = screen == Screen.EDIT || !prefs.getBoolean("warp", true)
        (snow as? Wallpaper)?.calm = screen == Screen.EDIT || !prefs.getBoolean("flicker", Personality.FLICKER)
        if (screen == Screen.TAB) { tabs.visibility = View.VISIBLE; tabBar() } else tabs.visibility = View.GONE
        updateUnsavedBar()
        updateFab()
        if (key == lastKey) sv.post { sv.scrollTo(0, scrollY) } else sv.scrollTo(0, 0)
        lastKey = key
        if (turning) EInk.pageTurn(root, ghost, prefs.getBoolean("paper_flash", Personality.PAPER_FLASH))
        val ne = editField
        if (keepNote != null && keepNote === editing && ne != null && selS >= 0) {
            ne.post {
                val n = ne.text.length
                ne.setSelection(selS.coerceIn(0, n), selE.coerceIn(0, n))
                if (focused) ne.requestFocus()
            }
        }
    }

    private fun tabBar() {
        tabs.removeAllViews()
        if (C.aero) tabs.background = shape(C.MANTLE, 0) else tabs.setBackgroundColor(C.MANTLE)
        tabs.addView(hairline())
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val items = listOf(
            Triple(Tab.NOTES, "Notes", R.drawable.ic_tab_notes),
            Triple(Tab.SEARCH, "Search", R.drawable.ic_tab_search),
            Triple(Tab.PLUGINS, "Plugins", R.drawable.ic_tab_plugins),
            Triple(Tab.SETTINGS, "Settings", R.drawable.ic_paw)
        )
        items.forEach { (t, name, ic) ->
            val on = tab == t
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = borderlessRipple()
            }
            val ind = FrameLayout(this)
            // Aero: the selected tab is a glossy capsule with a white glyph
            if (on) ind.background = if (C.aero) shape(C.GEM, T.R_PILL) else shape(C.alpha(C.GEM, 0.18f), T.R_PILL)
            ind.addView(icon(ic, 24, when { on && C.aero -> C.CRUST; on -> C.GEM; C.aero -> C.SUBTEXT; else -> C.MUTED }), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            c.addView(ind, lin(dp(64), dp(32)))
            if (on) c.addView(tv(name.lowercase(), 12f, C.GEM, bold = true).apply { typeface = HEAD }, lin(-2, -2).apply { setMargins(0, dp(2), 0, 0) })
            c.asButton(if (on) "$name tab, selected" else "$name tab")
            c.isSelected = on
            c.onTap {
                if (tab != t) { tab = t; render() } else sv.smoothScrollTo(0, 0)
            }
            if (on && lastTab != t && !C.paper) {
                ind.alpha = 0f
                ind.scaleX = 0.6f
                ind.animate().alpha(1f).scaleX(1f).setDuration(T.FADE_MS).setInterpolator(DecelerateInterpolator()).start()
            }
            r.addView(c, lin(0, dp(64), 1f))
        }
        tabs.addView(r)
        lastTab = tab
    }

    // ---- unsaved bar (persistent view; slides up and down)
    internal fun buildUnsavedBar() {
        val u = unsavedBar
        u.removeAllViews()
        u.orientation = LinearLayout.HORIZONTAL
        u.gravity = Gravity.CENTER_VERTICAL
        if (C.aero) u.background = shape(C.SURFACE, 0) else u.setBackgroundColor(C.SURFACE)
        u.minimumHeight = dp(56)
        u.setPadding(0, 0, dp(12), 0)
        u.addView(View(this).apply { setBackgroundColor(C.GEM) }, lin(dp(2), dp(56)))
        u.addView(dot(C.GEM), lin(dp(8), dp(8)).apply { setMargins(dp(16), 0, dp(10), 0) })
        val l = tv(Personality.Say.UNSAVED_SOME, 14f, C.SUBTEXT).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        u.addView(l, lin(0, -2, 1f))
        val b = Btn(this, Personality.Say.SAVE_BUTTON, Btn.PRIMARY, R.drawable.ic_nfc, height = T.TOUCH).tap { trySave() }
        u.addView(b, lin(-2, -2))
        unsavedLabel = l
        unsavedSave = b
    }

    internal fun updateUnsavedBar() {
        settleDirty()
        val show = screen == Screen.TAB && cardState == 3 && hasUnsaved()
        if (show) {
            val n = changeCount()
            unsavedLabel?.text = when {
                n == 1 -> Personality.Say.UNSAVED_ONE
                n > 1 -> Personality.Say.UNSAVED_MANY.format(n)
                else -> Personality.Say.UNSAVED_SOME
            }
            unsavedSave?.alpha = if (usedBytes() > maxSize) 0.4f else 1f
            if (!unsavedShowing) {
                unsavedShowing = true
                unsavedBar.animate().cancel()
                unsavedBar.visibility = View.VISIBLE
                unsavedBar.translationY = dpf(56f)
                unsavedBar.animate().translationY(0f).setDuration(T.SHEET_MS).setInterpolator(DecelerateInterpolator()).start()
            }
        } else if (unsavedShowing) {
            unsavedShowing = false
            unsavedBar.animate().cancel()
            unsavedBar.animate().translationY(unsavedBar.height.toFloat()).setDuration(180).withEndAction {
                if (!unsavedShowing) { unsavedBar.visibility = View.GONE; unsavedBar.translationY = 0f }
            }.start()
        }
    }

    internal fun updateFab() {
        val show = screen == Screen.TAB && tab == Tab.NOTES && cardState == 3
        fab.visibility = if (show) View.VISIBLE else View.GONE
        if (show) setFabHidden(false, animate = false)
    }

    private fun setFabHidden(h: Boolean, animate: Boolean = true) {
        if (fab.visibility != View.VISIBLE) return
        if (h == fabHidden && animate) return
        fabHidden = h
        val s = if (h) 0f else 1f
        if (animate) fab.animate().scaleX(s).scaleY(s).alpha(s).setDuration(T.FADE_MS).start()
        else { fab.scaleX = s; fab.scaleY = s; fab.alpha = s }
    }

    /** Screen header: logo 32dp, 28sp title, optional views on the right. */
    internal fun header(t: String, right: List<View> = emptyList()) {
        // Riced: the status bar sits above every tab
        if (C.term) content.addView(waybar(), lpm(0, 12))
        val h = row()
        h.addView(ImageView(this).apply {
            when {
                Looks.cur != null -> setImageResource(Looks.cur!!.logo)
                C.ritual -> { setImageResource(R.drawable.ic_sigil); setColorFilter(C.GEM) }
                C.pop -> { setImageResource(R.drawable.ic_vinyl); setColorFilter(C.TEXT) }
                C.festive -> setImageResource(R.drawable.ic_ornament)
                C.glam -> setImageResource(R.drawable.ic_discocat)
                C.cosmic -> setImageResource(R.drawable.ic_mooncat)
                C.aero -> setImageResource(R.drawable.ic_aerocat)
                C.liminal -> setImageResource(R.drawable.ic_backcat)
                C.plaid -> setImageResource(R.drawable.ic_plaidcat)
                C.term -> setImageResource(R.drawable.ic_termcat)
                C.mmo -> setImageResource(R.drawable.ic_questcat)
                C.dig -> setImageResource(R.drawable.ic_digcat)
                C.dual -> setImageResource(R.drawable.ic_dualcat)
                C.vintage -> setImageResource(R.drawable.ic_cameocat)
                C.funnies -> setImageResource(R.drawable.ic_funniescat)
                C.kawaii -> setImageResource(R.drawable.ic_mochi)
                C.other -> setImageResource(R.drawable.ic_pillcat)
                C.lab -> setImageResource(R.drawable.ic_labcat)
                C.drop -> setImageResource(R.drawable.ic_dropcat)
                C.poly -> setImageResource(R.drawable.ic_polycat)
                C.meta -> setImageResource(Meta.LOGOS.random())
                C.paper -> {
                    // Ink on paper: the usual mark in greyscale
                    setImageResource(R.drawable.ic_ear_mark)
                    colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
                }
                else -> setImageResource(R.drawable.ic_ear_mark)
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, lin(dp(32), dp(32)).apply { setMargins(0, 0, dp(10), 0) })
        h.addView(screenTitle(t).apply { isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.END }, lin(0, -2, 1f).apply { weight = 0f; width = -2 })
        if (Personality.TITLE_CURSOR && TERMINAL) h.addView(BlinkCursor(this), lin(dp(11), dp(22)).apply { setMargins(dp(4), 0, 0, 0) })
        h.addView(View(this), lin(0, 1, 1f))
        right.forEach { h.addView(it, lin(-2, -2).apply { setMargins(dp(6), 0, 0, 0) }) }
        content.addView(h, lpm(4, if (C.festive || C.liminal) 6 else 20))
        if (C.liminal) content.addView(tubeUnderTitle(), lin(-1, dp(24)).apply { setMargins(0, 0, 0, dp(14)) })
        if (C.festive) {
            val lights = FairyLights(this)
            lights.onTwinkle = { achieve("all_bright") }
            content.addView(lights, lin(-1, dp(30)).apply { setMargins(-dp(T.SIDE) / 2, 0, -dp(T.SIDE) / 2, dp(14)) })
        }
    }
}
