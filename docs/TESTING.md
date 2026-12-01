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
16. Fingerprint on, then open a card with a different password. Expect: a clear message, and after typing the password an offer to switch fingerprint to this card.
