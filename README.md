# NoteCard

An Android app that keeps **encrypted private notes on an NFC card**. Tap the card, unlock it with your fingerprint or password, edit your notes, then tap Save and touch the card again. The notes live only on the card, with no cloud, no account, and no network access.

Black cat meets Obsidian: near-black surfaces, a gem accent, cat-eye highlights, roomy cards and quick motion.

> Status: personal project. Version 4.1.

## Features

- Encrypted notes stored entirely on the card (AES-256-GCM, key derived from your password)
- Obsidian-style **live preview**: `**bold**`, `# headings`, `[links](url)` and `[[note links]]` hide their markup except where your cursor is. The first line is the title and is always shown large.
- Lists keep going when you press Enter (`- [ ] `, `- `, `> `). Enter on an empty item ends the list. Backspace on a checkbox removes the whole box.
- Tap a checkbox right in the note to tick it (with a little pop and a haptic tick)
- Tappable web addresses (`youtube.com`) and links behind text (`[my list](shop.com)`). E-mail addresses are not turned into links.
- A **+** button above the keyboard opens the Insert sheet: task, bullet, heading, bold, links, tags, callouts, kanban, flashcards, passwords, repeat and burn settings
- Bottom tabs: Notes, Search, Plugins, Settings
- Notes list with a capacity meter ("62% full · about 180 words left"), tag chips, pinned section, a floating + button and a long-press actions sheet (pin, move to top, duplicate, burn, delete)
- Search across titles, text and tags, with matches highlighted
- `#tags`, nested tags like `#work/shifts`, filter chips. Colours like `#fff` are not tags.
- Cat-eye themes: Amber, Green, Blue, Copper, Yellow and black (applied live)
- Fingerprint unlock: the password is held in the Android Keystore and released only by your fingerprint. It saves one password; if you open a card with a different password (for example a new card), NoteCard offers to switch fingerprint unlock to that card.
- Unsaved bar with a change count and a Save button; a Save sheet that shows exactly what is happening
- Unlocking and saving run in the background, so the screen never freezes and the card only needs a brief tap
- Password protection: the app only overwrites a card that is blank, the one you last read or wrote, or one that opens with the password you unlocked with
- Wipe a card (hold to confirm) for forgotten passwords
- First-run tutorial, stats (cards read, saves, day streak)
- TalkBack labels on tabs, buttons and checkboxes; 48dp touch targets

### Plugins

**Saved on the card** (travel with it, use a few bytes; all off on a fresh card)
- Links: `[[Note title]]` links and "Linked from" backlinks
- Tags: filter chips on the Notes tab
- Pinned notes
- Templates: shopping list, work shift log, class or meeting notes

**Saved in the app** (use no card space)
- Word count and reading time
- Callouts: coloured boxes from lines like `> [!tip] Title`
- Flashcards: `Question :: Answer` lines become a quiz (tap to flip, swipe to score)
- Kanban board: `## Column` headings with checkbox items. Tap moves right, hold moves left, + Add adds a card.
- Password generator (12–32 characters, optional symbols)
- Repeating checklists: untick themselves daily or weekly (the schedule is saved on the card)
- Burn after reading: a note that is removed when you close it (it is erased from the card once you save)

## How it works

1. Notes (plus a tiny plugin config item) are joined with `U+001E` and compressed with raw deflate.
2. A key is derived from your password with PBKDF2-HMAC-SHA256 (200,000 rounds, random 16-byte salt).
3. The block is encrypted with AES-256-GCM (random 12-byte IV, 128-bit tag). The format version byte is authenticated too.
4. The result is written to the card as one NDEF record with MIME type `x/n`.

### Card format v3 (written by 4.1)

| Bytes | Content |
|-------|---------|
| 0 | `0x03`, the format version (also passed to GCM as additional authenticated data) |
| 1–16 | salt (random) |
| 17–28 | IV (random) |
| 29… | AES-256-GCM(deflate_raw(items joined by U+001E)) followed by the 128-bit tag |

Each item is either the plugin config (`U+0003` followed by plugin letters) or a note. A note may start with flag characters: `U+0002` pinned, `U+0004` burn, `U+0005` + `d`/`w` + 3 base-36 digits (repeat schedule and the day it last reset).

**Older cards still open.** v1 (plain text) and v2 (deflated) cards have no version byte. When a card starts with `0x03`, NoteCard tries v3 first; if that fails authentication (which also happens for an old card whose random salt starts with `0x03`), it falls back to the legacy reader. Any card you save with 4.1 is written as v3.

## Security notes

- **Use a strong passphrase.** The salt sits on the card, so a short password could be guessed offline by someone who copies the card. The strength hint nudges you toward 3–4 random words.
- **There is no password recovery.** Forget it and the notes are gone. Wipe a card erases it so you can reuse it.
- **The card itself is not locked.** Anyone with an NFC app can still erase or overwrite it. NoteCard's checks protect against accidents, not deliberate wiping.
- **Notes never touch the phone's storage.** No note text, title, draft or password is written to files, settings, saved state or logs. If Android kills the app, unsaved edits are lost (by design); stale card data is never restored.
- **Hide from screenshots** (on by default) blocks screenshots and shows a blank Recents thumbnail. It also covers the app's sheets.
- **Keyboard learning is off** in every text field (`IME_FLAG_NO_PERSONALIZED_LEARNING`). Keyboard suggestions in the editor can be turned off in Settings; password fields never get suggestions.
- **Burn-after-reading notes stay hidden** in the list, in search (title only), in tag chips and in flashcards until you open them.
- **Copy password** marks the clip as sensitive and clears it after 60 seconds if it is still the password. Android only lets apps read the clipboard while they are in the foreground, so if you've switched apps the check runs when you come back.
- The size of the stored data hints at how much text is on the card.
- A saved fingerprint password is invalidated when a new fingerprint is enrolled. The app then turns fingerprint unlock off and asks for the password.
- There is no auto-lock. An unlocked card stays open in the app until you tap another card or close the app.

## Supported cards

NoteCard works with cards Android can read and write as NDEF. The app reads each card's capacity automatically.

| Card | Approx. NDEF capacity | Notes |
|------|----------------------|-------|
| Mifare Classic 1K | ~716 bytes | Tested. Android only (iPhone can't read Mifare Classic) |
| Mifare Classic 4K | ~3.3 KB | Should work (same family as 1K), untested. Android only |
| NTAG213 | ~144 bytes | Too small for useful notes |
| NTAG215 | ~504 bytes | Works, small |
| NTAG216 | ~888 bytes | Works. Readable on iPhone, but the app itself is Android only |

Plugins and long notes use card space, so small cards fill up quickly. Don't use a live hotel or access key card. Writing to it can stop it opening doors.

## Requirements

- Android 11 or newer (API 30)
- NFC
- A fingerprint enrolled (only for fingerprint unlock)

## Build

No Android Studio needed. GitHub builds the APK for you.

1. Create a private GitHub repo and upload the project as `NoteCard.zip`.
2. Add `.github/workflows/build.yml`:

```yaml
name: Build
on: workflow_dispatch
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: unzip -q NoteCard.zip
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'
      - name: Unit tests
        run: gradle testDebugUnitTest --no-daemon
        working-directory: NoteCard
      - name: Build APK
        run: gradle assembleDebug --no-daemon
        working-directory: NoteCard
      - uses: actions/upload-artifact@v4
        with:
          name: NoteCard-apk
          path: NoteCard/app/build/outputs/apk/debug/app-debug.apk
      - uses: actions/upload-artifact@v4
        if: failure()
        with:
          name: test-report
          path: NoteCard/app/build/reports/tests/
```

The project has no Gradle wrapper, so the workflow runs `gradle testDebugUnitTest` (the same task as `./gradlew testDebugUnitTest`).

3. Open **Actions → Build → Run workflow**.
4. Download the `NoteCard-apk` artifact, extract it, and install `app-debug.apk` (allow installs from unknown sources). If the tests fail, download `test-report` and open `index.html`.

## Testing

### Unit tests

JVM tests live in `app/src/test/java/dev/ethan/notecard/`. They cover the pure code (`Model.kt`, `Features.kt` and `Vault`, which have no Android imports):

- `Codec` round trip with pinned, burn, repeat and plugins
- `Vault` v3 round trip, wrong password, and `estimate` against the real NDEF size
- Legacy v2 (deflated) and v1 (plain text) cards, and a legacy card whose salt starts with `0x03`
- Kanban moves across three columns, list continuation on Enter, tags vs hex colours, titles, plain-URL matching, and the Markdown-stripping preview

### Manual QA script

1. Launch by tapping a card, unlock, edit, save, **rotate the phone**. Expect: the notes are still there, and nothing older reappears.
2. Unlock, edit without saving, **toggle dark mode**. Expect: the edit is still there and the cursor hasn't moved.
3. Unlock, edit, open a link from the note, tap the card from the browser. Expect: the Unsaved-changes sheet, not lost edits.
4. Create a note from a template, press Back without typing. Expect: the Unsaved bar appears.
5. On a blank card, mismatched passwords → Create stays disabled.
6. Save: the card needs only a brief tap (under about 300 ms of contact). The success buzz fires.
7. Unlocking shows a spinner, with no UI freeze.
8. A burn note: the list, search and flashcards never show its body.
9. Recents shows a blank thumbnail when "Hide from screenshots" is on.
10. Re-tap the same unlocked card after saving. Expect: "Same card, already open", and it doesn't re-lock.
11. An old v4 card still opens and is written back as v3; it opens again afterwards.
12. Every theme: faded text is readable, and the switches and sheets match the theme.
13. Check list continuation on Enter, and that backspace on a checkbox removes the whole box.
14. Kanban: tap moves right, hold moves left, + Add works.
15. TalkBack: every tab, button and checkbox is announced sensibly.

## Using it

1. Open the app and tap a card.
2. Blank card: choose a password and confirm it. Card with notes: unlock with your fingerprint or password.
3. Add or edit notes. The amber bar shows how many changes are unsaved. Tap **Save**, then hold the card to the phone until it buzzes.
4. Plugins tab: switch features on or off. Card plugins need an unlocked card; app plugins work anytime.
5. Settings: fingerprint unlock, change password, hide from screenshots, cat-eye theme, keyboard suggestions, wipe a card, replay tutorial.

## Project layout

```
NoteCard/app/src/
  main/
    AndroidManifest.xml
    java/dev/ethan/notecard/
      MainActivity.kt   state, lifecycle, NFC read/write, unlock, save/wipe flow, tab and unsaved bars
      Screens.kt        Notes, Search, Plugins, Settings, tutorial, flashcards, kanban
      Editor.kt         note editor, list continuation, Insert sheet and its sub-sheets
      Ui.kt             shared components: Sheet, Snack, Field, Btn, Pill, Rings, Spinner and more
      Theme.kt          cat-eye colours and design tokens
      Model.kt          notes, tags, links, URLs, previews, card item format (pure Kotlin)
      Features.kt       flashcards, kanban, passwords, list helpers (pure Kotlin)
      Vault.kt          card encryption and compression, format v3 + legacy (pure Kotlin)
      PassVault.kt      Keystore password vault for fingerprint unlock
      Live.kt           live markdown preview, hidden markup, checkboxes
      LiveEdit.kt       the editor view (taps on checkboxes and links)
    res/                outline icon vectors, ear logo, launcher icon
  test/java/dev/ethan/notecard/
    VaultTest.kt  ModelTest.kt  FeaturesTest.kt
```

## License

Not chosen yet.
