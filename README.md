<p align="center">
  <img src="docs/banner.svg" alt="NoteCard: encrypted notes that live on an NFC card" width="100%">
</p>

<p align="center">
  <a href="https://github.com/cartoonie/notecard/actions/workflows/build.yml"><img src="https://github.com/cartoonie/notecard/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-8bd5a0" alt="Android 11+">
  <img src="https://img.shields.io/badge/Kotlin-1.9.22-a78bfa" alt="Kotlin 1.9.22">
  <a href="https://github.com/cartoonie/notecard/releases/latest"><img src="https://img.shields.io/github/v/release/cartoonie/notecard?label=latest&color=f5b942" alt="Latest release"></a>
</p>

**NoteCard** keeps your private notes on an NFC card, not on your phone. Tap the card, unlock it with your fingerprint or password, edit, then tap Save and touch the card again. Everything is encrypted before it's written, and there's no cloud, no account and no network access.

Black cat meets a terminal: near-black surfaces, sharp edges, monospace type, a pair of glowing cat eyes that watch for your card, and Markdown that formats itself as you type.

<p align="center">
  <a href="https://github.com/cartoonie/notecard/releases/latest"><b>⬇ Download the latest APK</b></a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md">What's new</a>
  &nbsp;·&nbsp;
  <a href="docs/TESTING.md">Testing</a>
  &nbsp;·&nbsp;
  <a href="docs/CODE_TOUR.md">Code tour</a>
</p>

---

## Contents

- [Features](#features)
- [How it works](#how-it-works)
- [Security](#security)
- [Supported cards](#supported-cards)
- [Make it yours](#make-it-yours)
- [Install](#install)
- [Updates](#updates)
- [Build from source](#build-from-source)
- [Project layout](#project-layout)

## Features

**Writing**
- Live Markdown preview: `**bold**`, `# headings`, `[links](url)` and `[[note links]]` hide their markup except where your cursor is
- Checkboxes you tick right in the note; lists continue when you press Enter; Backspace removes a whole checkbox
- An Insert sheet for tasks, headings, links, tags, callouts, kanban columns, flashcards and generated passwords
- Search across titles, text and `#tags`, with matches highlighted

**Your card**
- **Purr**, NoteCard's own compression for short notes: about 40–50% more text on every card than ordinary compression (a 1K card holds roughly 1,500–2,000 characters)
- Capacity meter ("62% full · about 180 words left") and a live unsaved-changes count
- Saving needs only a brief tap: encryption happens before you touch the card
- Only overwrites a card that's blank, the one you last used, or one your password opens
- Name your cards, and back any card up to a second card with one tap
- Fingerprint unlock through the Android Keystore, with a separate saved password per card
- Wipe a card (hold to confirm) if you forget the password

**Look and feel**
- A black cat whose glowing eyes blink, watch for your card, squint at a wrong password and smile when you save. Touch and hold to pet it.
- 43 achievements to unlock, from "Hello, cat" to "Nine lives", and the themed ones take song titles
- A home-screen widget: the cat in your theme, your streak and stats, and a gentle nudge when a backup is getting old
- An optional card cat that lives on the card (about 20 bytes): feed it now and then, and it shows up on the widget
- Terminal-style type and sharp edges, with a calm tone: no alarms for unsaved changes, just "Not on the card yet"
- Ten cat-eye themes (Amber, Green, Blue, Copper, Yellow and black, Worship, Merseybeat, Paper, Christmas, Disco, Occasionally), applied live:
  - **Worship**: a ritual style with serif type, a sigil, candle-flame eyes, and an altar where you light four candles, get a song to listen to tonight and tick off the albums.
  - **Merseybeat**: a light 60s pop theme with a mop-top cat, a spinnable record, Penny Lane signs, strawberry pins and song titles everywhere.
  - **Paper**: an e-ink screen, with grain, soft serif ink, dithered eyes and an e-reader page-turn flash.
  - **Christmas**: snow, twinkling lights, a cat in a Santa hat and a countdown in sleeps.
  - **Disco, Occasionally**: a light disco-pop theme with script titles, a turning disco ball, silver glitter, a cat with one pink eye and one blue in a pink feather boa, a pink convertible cruising past, saves sealed with a lipstick kiss, ticket-stub card names, cherry pins, a watermelon storage bar and song titles everywhere.
- The app icon follows the theme, like the widget (Settings → Look → App icon matches theme)
- Bottom sheets, quick motion, haptics, 48dp touch targets and TalkBack labels throughout

### Plugins

| Saved on the card (travel with it) | Saved in the app (no card space) |
|---|---|
| **Links** – `[[Note]]` links and backlinks | **Word count** and reading time |
| **Tags** – nested tags and filter chips | **Callouts** – `> [!tip]` coloured boxes |
| **Pinned notes** | **Flashcards** – `Question :: Answer` quizzes |
| **Templates** – shopping, shift log, class notes | **Kanban board** – `## Columns` of checkboxes |
| **Card cat** – a pet that lives on the card | |
| | **Password generator** |
| | **Repeating checklists** – untick daily or weekly |
| | **Burn after reading** – removed once opened |

## How it works

1. Notes and a tiny plugin config are joined and compressed with **Purr**, NoteCard's own compression for short notes (see below). If deflate or no compression happens to be smaller, that's used instead.
2. A key is derived from your password with PBKDF2-HMAC-SHA256 (200,000 rounds, a fresh random 16-byte salt on every save).
3. The data is encrypted with AES-256-GCM (96-bit tag).
4. The result is written to the card as one NDEF record with MIME type `x/n`.

<details>
<summary><b>Purr: compression built for a card</b></summary>

Zip-style compression learns as it goes, and a card is too short for it to learn much. Purr comes already knowing how English and NoteCard notes tend to look. It's primed with about 1.3 MB of public-domain books and a primer of note-shaped text in the card's own format: checklists, tags, links and flags. It predicts each byte from the four before it, blending what it learned after 4, 3, 2, 1 and 0 bytes of the same context, and keeps learning from your note as it goes. A range coder turns those predictions into bits. A few card-sized touches: the length goes first, so no end marker is needed; the final bytes are chosen to end in zeros and those zeros are left off the card; and it's all integer maths, so every phone gets exactly the same result.

Compared with deflate (the old compression), notes come out about 40–50% smaller, and unfamiliar casual text about 27% smaller. Each Purr result is unpacked again and checked before it's saved, and the primer and output are frozen by tests (`PurrTest`), so cards saved today will always open.
</details>

<details>
<summary><b>Card format v4</b></summary>

| Bytes | Content |
|-------|---------|
| 0 | How the notes are packed: `0x04` Purr, `0x05` deflate, `0x06` plain (also authenticated by GCM as additional data) |
| 1–16 | salt |
| 17… | AES-256-GCM(packed items joined by U+001E) + 96-bit tag, nonce = 12 zero bytes |

That's 29 bytes of overhead instead of v3's 45. The nonce can be fixed because every save draws a fresh salt and so a fresh key: no key is ever used twice.

Each item is either the plugin config (`U+0003` + plugin letters) or a note. A note may start with flag characters: `U+0002` pinned, `U+0004` burn, `U+0005` + `d`/`w` + 3 base-36 digits (repeat schedule and last reset day).

Older cards still open: v3 (`0x03` | salt | IV | GCM(deflate) + 128-bit tag), and v1/v2, which have no version byte. Saving always writes v4.
</details>

## Security

- **Notes never touch the phone's storage.** No note text, title, draft or password is written to files, settings, saved state, logs or the clipboard. If Android closes the app, unsaved edits are lost by design.
- **Hidden from screenshots** by default, with a blank Recents preview.
- **No keyboard learning** in any field. Editor suggestions can be turned off; password fields never get them.
- **Burn-after-reading notes stay hidden** in the list, search, tags and flashcards until opened.
- **Copied passwords** are marked sensitive and cleared from the clipboard after 60 seconds.
- **Fingerprint unlock saves one password per card**, encrypted by a Keystore key that needs your fingerprint.
- **Backups only overwrite blank cards** or cards this phone already made into backups of the same card, never another card that happens to share your password.

Limits worth knowing:
- **Use a strong passphrase.** The salt is on the card, so a short password can be guessed offline by anyone who copies the card. Three or four random words work well.
- **There is no recovery.** Forget the password and the notes are gone.
- **The card isn't write-protected.** Any NFC app can erase it. NoteCard's checks prevent accidents, not deliberate wiping.
- **No auto-lock.** An unlocked card stays open in the app until you tap another card or close the app.

## Supported cards

Any card Android can read and write as NDEF. NoteCard reads each card's capacity automatically.

| Card | Capacity | Notes |
|------|----------|-------|
| Mifare Classic 1K | ~716 bytes | Tested. Android only |
| Mifare Classic 4K | ~3.3 KB | Should work, untested |
| NTAG213 | ~144 bytes | Too small for useful notes |
| NTAG215 | ~504 bytes | Works, small |
| NTAG216 | ~888 bytes | Works |

Don't write to a live hotel or access key card; it can stop it opening doors.

## Make it yours

Everything about NoteCard's personality lives in one file: [`Personality.kt`](app/src/main/java/dev/ethan/notecard/Personality.kt).

- **Corners**: sharp and terminal-like, or round and soft
- **Type**: monospace on or off, the `~/` prefix, the blinking cursor
- **The cat**: eyes and blinking on or off
- **Colours**: the ten themes as hex colours, and each theme's style
- **Christmas settings**: snow on or off, how many flakes, and the colours of the lights
- **Paper settings**: how fuzzy, how grainy, and whether pages flash and leave a ghost
- **Words**: nearly every message the app says, plus the ritual wording and the achievements

Open it on GitHub, tap the pencil, change a value and commit. A new build starts by itself. New to the code? Read the [code tour](docs/CODE_TOUR.md).

## Install

Requires Android 11 or newer and NFC (a fingerprint is optional).

1. Open the [latest release](https://github.com/cartoonie/notecard/releases/latest).
2. Download `NoteCard-<version>-build<n>.apk` and open it. Allow installs from your browser or file manager if Android asks.

Every build is signed with the same key and has a higher version code, so a new APK installs over the old one and keeps your settings, achievements and fingerprint unlock. Your notes live on your cards either way.

## Updates

Every change merged into `main` is built, tested and published on the [Releases](https://github.com/cartoonie/notecard/releases) page automatically, with notes on what changed. To get them without checking yourself, use [Obtainium](https://obtainium.imranr.dev/), a free app that updates apps straight from GitHub:

1. Install Obtainium from its website and open it.
2. Tap **Add App**, paste `https://github.com/cartoonie/notecard` and tap **Add**.
3. Tap **Install** on NoteCard once. It installs over your current NoteCard and keeps everything.
4. In Obtainium's settings, turn on background updates. On Android 12 and newer, new versions then install by themselves; otherwise you'll get a notification and one tap.

NoteCard itself still has no internet access: Obtainium does the checking.

## Build from source

GitHub Actions builds every push to `main` and every pull request: it runs the unit tests, then builds the APK and uploads it as the `NoteCard-apk` artifact. Pushes to `main` are also published as a release. Builds are numbered from the Actions run, so each one installs as an update. They're signed with the key in the `NOTECARD_KEYSTORE` and `NOTECARD_KEY_PASSWORD` repository secrets when those are set, otherwise with `app/notecard.keystore`. Keep the key safe: losing it means the next APK can't update the installed app.

To publish a release, bump `versionCode` and `versionName` in `app/build.gradle.kts` and add a section to [CHANGELOG.md](CHANGELOG.md). Then either open **Actions → Release → Run workflow**, or push a tag:

```bash
git tag v4.2
git push origin v4.2
```

The **Release** workflow builds the APK and publishes it with that version's changelog as the notes.

To build locally (JDK 17, Gradle 8.9, Android SDK 34):

```bash
gradle testDebugUnitTest assembleDebug
```

## Project layout

```
app/src/main/java/dev/ethan/notecard/
  Personality.kt    look, cat, colours and words: start here
  MainActivity.kt   state, lifecycle, NFC, unlock, save and wipe flow
  Screens.kt        Notes, Search, Plugins, Settings, tutorial, flashcards, kanban
  Editor.kt         note editor, list continuation, Insert sheet
  Ui.kt             shared components: Sheet, Snack, Field, Btn, Pill, CatEyes
  Cards.kt          card names, backups and achievements (stored on the phone)
  Widget.kt         the home-screen cat widget
  Theme.kt          cat-eye colours and design tokens
  Model.kt          notes, tags, links, previews, card item format    (pure Kotlin)
  Features.kt       flashcards, kanban, passwords, list helpers       (pure Kotlin)
  Vault.kt          encryption, packing, format v4 + v3 + legacy      (pure Kotlin)
  Purr.java         NoteCard's own compression for short notes        (pure Java)
  PassVault.kt      Keystore password for fingerprint unlock
  Live.kt           live Markdown preview spans
  LiveEdit.kt       the editor view
app/src/test/java/dev/ethan/notecard/   JVM unit tests
docs/                                    banner, testing guide, code tour
```

## License

No license has been chosen yet, so all rights are reserved by the author.
