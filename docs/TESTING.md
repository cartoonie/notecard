# Testing

## Unit tests

JVM tests live in `app/src/test/java/dev/ethan/notecard/` and run on every build in GitHub Actions. They cover the pure Kotlin code (`Model.kt`, `Features.kt` and `Vault`, which have no Android imports), so they run without a phone or emulator.

| Test | What it checks |
|------|----------------|
| `VaultTest` | v3 round trip, wrong password, `estimate` against the real NDEF size, legacy v1 and v2 cards, a legacy card whose salt starts with `0x03` |
| `ModelTest` | `Codec` round trip (pinned, burn, repeat, plugins), tags vs hex colours, titles, plain-URL matching, the Markdown-stripping preview |
| `FeaturesTest` | Kanban moves across three columns, list continuation on Enter, checkbox markers, flashcards skip burn notes, password strength |

Run them locally with:

```bash
gradle testDebugUnitTest
```

If a CI run fails at **Unit tests**, download the `test-report` artifact from that run and open `index.html`.

## Manual QA script

Run through this on a real phone before tagging a release.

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
16. Fingerprint on for card A, then open card B (different password). Expect: after typing B's password, an offer to use fingerprint for B too. Afterwards both cards unlock by fingerprint.
17. Back up card A to a blank card. Expect: "Backed up. Nine lives.", the backup opens with A's password, and Settings shows today's date. Trying to back up onto a card with other notes is refused, even if it has the same password.
18. Name a card. Expect: the name above the notes, on the lock screen and in Settings.
19. Touch and hold the cat's eyes. Expect: happy eyes and a purr. Tap: a blink.
20b. Merseybeat theme: light cream background with dark status-bar icons, condensed titles, the record logo, "Press" on the save button, and every text readable, including errors and pills. Home screen: the cat has a mop-top, tapping the record spins it up (Revolver), the beacons flash, tapping the crossing walks paw prints across (four crossings: Abbey Road), and a Penny Lane sign sits below. Unlocked card: the name is on a street sign, the meter is a zebra crossing, pinned notes show strawberries. A search with no results shows the submarine.
20c. Paper theme: grey paper, serif text (also in the editor), visible grain and a slight softness, grey dithered eyes with ink outlines that move in small steps. Switching tabs or opening a note gives a quick dark-light flash and a faint ghost of the old screen that fades out. Settings → Look → Page-turn flash off: no flash, the ghost stays. Panels appear without sliding, and pressing a row darkens it instead of rippling.
20. Worship theme: serif titles, the sigil logo, flickering red eyes, gold borders and ritual wording. Other themes are unchanged.
21. Achievements: unlock a few (first tap, first save, pet the cat) and check Settings → Achievements.
22. Widget: add "NoteCard cat" to the home screen. Expect: themed card with the cat, streak/saves/achievements, and a tap opens the app. Change theme or save: the widget updates. It never shows note text.
23. Card cat: turn on the Card cat plugin, adopt and save. Expect: about 20 bytes more used, the cat on the Notes tab and the widget, and "Feed" marks a change to save. Turn the plugin off and save: the cat is gone and the bytes come back.
