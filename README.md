# NoteCard

An Android app that keeps **encrypted private notes on an NFC card**. Tap the card, unlock it with your fingerprint, edit your notes, tap again to save. The notes live only on the card, with no cloud, no account, and no network access.

Black cat meets Obsidian: near-black purple, a purple gem accent, and amber cat-eye highlights.

> Status: personal project, work in progress. Built without a compiler available, so the first build may need a small fix.

## Features

- Encrypted notes stored entirely on the card (AES-256-GCM, key derived from your password)
- Obsidian-style markdown with **live preview as you type** (headings, bold, checkboxes, tags, links)
- Button row above the keyboard: checkbox, bullet, heading, link, tag, bold
- Bottom tabs: Notes, Search, Plugins, Settings
- Search across titles, text, and tags together
- **Plugins** you can switch on and off, with the on/off state saved on the card (all off on a fresh card to save space)
  - Links: `[[Note title]]` links and "Linked from" backlinks
  - Tags: `#tags`, nested tags like `#work/shifts`, filter chips on the Notes tab
  - Pinned notes
  - Templates: shopping list, work shift log, class or meeting notes
- Fingerprint unlock: the password is held in the Android Keystore and released only by your fingerprint
- Compression before encryption to fit more on small cards, with a live "bytes used" meter
- Clear unsaved-changes bar with a Save to card button
- Password protection: the app only overwrites a card that is blank or that you unlocked with its current password
- Wipe Card (with confirmation) for forgotten passwords
- First-run tutorial, stats (cards read, saves, day streak), outline icons with cat touches
- Tap a NoteCard with the app closed and it opens the app

## How it works

1. Notes (plus a tiny plugin config item) are joined into one block of text and compressed with deflate.
2. A key is derived from your password with PBKDF2-HMAC-SHA256 (200,000 rounds, random 16-byte salt).
3. The block is encrypted with AES-256-GCM (random 12-byte IV, 128-bit tag).
4. `salt + IV + ciphertext` is written to the card as one NDEF record with MIME type `x/n`.

The card only ever holds scrambled bytes. Without the password it is unreadable.

## Security notes

- **Use a strong passphrase.** The salt sits on the card, so a short password could be guessed offline by someone who copies the card's contents.
- **There is no password recovery.** Forget it and the notes are gone. Wipe Card erases the card so you can reuse it.
- **The card itself is not locked.** Anyone with an NFC app can still erase or overwrite it. NoteCard's password checks protect against accidents, not deliberate wiping.
- The size of the stored data hints at how much text is on the card.
- A saved fingerprint password is invalidated when a new fingerprint is enrolled. The app then asks for the password again.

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
      - run: gradle assembleDebug --no-daemon
        working-directory: NoteCard
      - uses: actions/upload-artifact@v4
        with:
          name: NoteCard-apk
          path: NoteCard/app/build/outputs/apk/debug/app-debug.apk
```

3. Open **Actions → Build → Run workflow**.
4. Download the `NoteCard-apk` artifact, extract it, and install `app-debug.apk` (allow installs from unknown sources).

## Using it

1. Open the app and tap a card.
2. Blank card: choose a password. Card with notes: unlock with your fingerprint or password.
3. Add or edit notes. The amber bar shows unsaved changes. Tap **Save to card** and hold the card to the phone again.
4. Plugins tab: switch features on or off for that card.
5. Settings: turn fingerprint unlock on or off, change the password, wipe the card, replay the tutorial.

## Project layout

```
NoteCard/app/src/main/
  AndroidManifest.xml
  java/dev/ethan/notecard/
    MainActivity.kt   screens, tabs, NFC read/write, editor
    Model.kt          notes, tags, links, card format
    Live.kt           live markdown preview in the editor
    Vault.kt          card encryption, compression, Keystore password vault
    Theme.kt          colors
  res/                outline icon vectors, ear logo, launcher icon
```

## License

Not chosen yet.
