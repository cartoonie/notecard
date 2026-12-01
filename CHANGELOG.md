# Changelog

All notable changes to NoteCard. Versions match `versionName` in `app/build.gradle.kts`.

## [4.1] - 2026-12-01

### Fixed
- Rotating the phone, switching dark mode or changing the wallpaper could reload an older copy of the card and later save it over newer notes.
- Tapping a card while you had unsaved edits could throw them away. Every card tap now goes through one check, and the Unsaved-changes sheet asks first.
- New notes from a template or a `[[link]]` could disappear if you left them without typing.
- A typo in a new password could lock a card for good. New cards ask for the password twice, and every password field has a show/hide toggle and a strength hint.
- Fingerprint unlock gave a vague failure on a card with a different password. It now explains that the saved password belongs to another card and offers to switch.
- Plain v1 cards whose text starts with byte `0x03` could be read as empty.

### Changed
- Encryption runs before you tap the card, and unlocking runs in the background, so saving needs only a brief tap and the screen never freezes.
- Pin, repeat and burn no longer reset the editor's cursor; link chips update as you type.
- Card format v3 adds an authenticated version byte. v1, v2 and v4 cards still open; saving writes v3.
- Full redesign: bottom sheets, an in-app snackbar, a new tab bar, a floating + button, a capacity meter, an unsaved bar and a step-by-step Save sheet.

### Added
- Obsidian-style list continuation on Enter, and Backspace removes a whole checkbox.
- Privacy: burn notes stay hidden in the list, search, tags and flashcards; screenshots and Recents previews are blocked by default; no personalised keyboard learning; optional keyboard suggestions.
- Note actions sheet (pin, move to top, duplicate, burn, delete), hold-to-confirm wipe, themed switches, swipeable flashcards with a score ring, and kanban "+ Add".
- 21 JVM unit tests and CI that runs them on every build.

## [4.0]

First version published to this repository.
