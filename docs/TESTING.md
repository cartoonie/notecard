# Testing

## Unit tests

JVM tests live in `app/src/test/java/dev/ethan/notecard/` and run on every build in GitHub Actions. They cover the pure Kotlin code (`Model.kt`, `Features.kt` and `Vault`, which have no Android imports), so they run without a phone or emulator.

| Test | What it checks |
|------|----------------|
| `VaultTest` | v3 round trip, wrong password, `estimate` against the real NDEF size, legacy v1 and v2 cards, a legacy card whose salt starts with `0x03` |
| `ModelTest` | `Codec` round trip (pinned, burn, repeat, plugins), tags vs hex colours, titles, plain-URL matching, the Markdown-stripping preview |
| `FeaturesTest` | Kanban moves across three columns, list continuation on Enter, checkbox markers, flashcards skip burn notes, password strength |
| `FriendsTest` | Key compression, sealed notes (only the recipient opens them, the sender can't be faked, any changed byte is caught), note and profile sizes, the friends record round trip, damaged records, name trimming, HKDF against RFC 5869 |
| `LooksTest` | The Toolpath G-code reader (samples, relative moves, arcs and full circles, skipped codes, M30), the café menu, the dive's depths and zones, full-width mixtape titles, garden growth and plurals, and the new achievements |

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
20b. Merseybeat theme: light cream background with dark status-bar icons, condensed titles, the record logo, "Press" on the save button, and every text readable, including errors and pills. Home screen: the cat has a mop-top, tapping the record spins it up (Revolver), and a Penny Lane sign sits below. Unlocked card: the name is on a street sign, pinned notes show strawberries. A search with no results shows the submarine.
20c. Paper theme: grey paper, serif text (also in the editor), visible grain and a slight softness, grey dithered eyes with ink outlines that move in small steps. Switching tabs or opening a note gives a quick dark-light flash and a faint ghost of the old screen that fades out. Settings → Look → Page-turn flash off: no flash, the ghost stays. Panels appear without sliding, and pressing a row darkens it instead of rippling.
20. Worship theme: serif titles, the sigil logo, flickering red eyes, gold borders and ritual wording. Other themes are unchanged. Achievements show song titles.
20d. The altar (Worship): tap the sigil or the altar pill. Hold each candle: it ticks, then lights with a flickering flame. All four lit: "The Ritual" unlocks and tonight's offering appears. "I've heard it" ticks it off; "Draw another token" picks another. Tap an album to unfold its songs and tick them. Back out once lit: "No encores". Next day the candles are out again.
20e. Christmas theme: snow drifts behind the tabs but not the editor, lights twinkle under the title (tap: they flash, "All is bright"), the cat wears a Santa hat (home, lock screen, widget), the bauble logo, "Wrap" on the save button, a countdown in sleeps on the home screen. Settings → Look → Snow off: the snow stops.
21. Achievements: unlock a few (first tap, first save, pet the cat) and check Settings → Achievements.
22. Widget: add "NoteCard cat" to the home screen. Expect: themed card with the cat, streak/saves/achievements, and a tap opens the app. Change theme or save: the widget updates. It never shows note text.
23. Card cat: turn on the Card cat plugin, adopt and save. Expect: about 20 bytes more used, the cat on the Notes tab and the widget, and "Feed" marks a change to save. Turn the plugin off and save: the cat is gone and the bytes come back.

24. Compression: open a card saved with the previous build and note the meter. Save it once: the meter drops (typically by a third or more) and the card still opens, also after closing the app. A brand-new card fills with noticeably more text before the meter turns amber.
25. Disco, Occasionally: pearl background with dark status-bar icons, script titles, disco-ball cat logo, glitter twinkling behind the tabs (not the editor; Settings → Look → Glitter turns it off), the cat with a pink left eye and blue right eye in a pink boa (home, lock screen, widget). Home: the disco ball turns and glints; tap it (Lights Up; 10 taps: Dance No More). Save: the success panel shows a lipstick kiss. The pink convertible drives across under the kindness banner and under the notes list; tapping it pops hearts (Keep Driving). Unlocked card: ticket stub, cherry pins under "Adore You", watermelon storage bar.
26. App icon: pick a theme, leave the app: within a few seconds the launcher icon changes to that theme's icon. Settings → Look → App icon matches theme off, leave the app: the classic amber icon returns. Tapping a card still opens NoteCard.
27. Shine On: near-black background, thin wide titles, the moon-cat logo, stars drifting behind the tabs (not the editor; Settings → Look → Stars turns them off). The cat's eyes slowly change colour, left and right a little apart, also on the lock screen. Home: a moon turns behind the cat; a pig floats across under the greeting (tap it: a wiggle and "Pigs on the Wing"). Unlocked card: diamond pins under "Shine On", a brick-wall meter. Search with no results shows the pig. Save: "Saved. Shine on."
28. The dark side (Shine On): tap the moon (above or below the eyes) three times quickly. Expect "You found the dark side of the moon." and the screen with lasers. Tap the show: the colour changes; tap through all seven (The Great Gig in the Sky). Drag the moon sideways: it spins and keeps turning, then slows (one full turn: Learning to Fly). Pick 5 min and Start: the ring counts down and the screen stays on; Stop the clock resets it. Let one finish: three buzzes, "Time's up.", the Time achievement. Back leaves; Settings → Look now has "The dark side".
29. Furtiger Aero: a sky gradient behind every screen (status bar blue, navigation bar green) with clouds, light ribbons, lens-flare rings, a green hill and bubbles rising; in the editor it's still. Cards, settings groups, sheets, text boxes, the snackbar and the tab bar are glass with a gloss band; buttons, chips and the + button are glossy capsules/orbs; the selected tab is an aqua pill with a white icon. Text stays readable everywhere. Home: the cat sits in a bubble (tap the bubble: it pops with droplets, then grows back; "Pop!"); the eyes have a gloss cap and a faded reflection underneath. A fish swims along a water strip (tap: it darts, "Gone Fishin'"). Unlocked card: droplet pins under "Favourites", a liquid-tube meter. Save: a glossy green orb with a white tick. Settings → Look → Bubbles and clouds off: the sky stops moving.
30. The aquarium (Furtiger Aero): tap the pill under the greeting. Tap the water: food falls and the fish chase and eat it ("Aquarist"; 50 eaten: "School of Fish"). Tap a rising bubble: it pops (25 bubbles anywhere: "Bubble Wrap"). Lights off: dark water, glowing fish ("Night Swim"). The gadget clock ticks; the date is today's. Back returns to the notes.
31. Backrooms: yellow wallpaper with stripes and stains behind every screen, a dim vignette, and every so often the whole screen dips darker for a moment (not in the editor; Settings → Look → Flickering lights off stops it). A fluorescent fixture under each title flickers by itself; tap it: it stutters off and on ("Hum-Buzz"). Home: a perspective hallway slowly moving, doorways passing, the cat's eyes at the dark end. Unlocked card: exit-sign pins under "Marked on the wall", a fluorescent-tube meter. Save: "Saved. The lights flickered."
32. Noclip (Backrooms): tap the hallway five times quickly (glitch lines on each tap). Expect "You noclipped out of the app." and a first-person view with LEVEL 0. Drag up: you walk; sideways: you turn; a ring shows the drag. The arrow buttons also move and turn. The corner map fills in. Walk into the green-signed door: "You found an exit. Welcome to level 1." and new colours. Back returns; Settings → Look now has Noclip.
33. Ludicrous Speed: dark space, slanted condensed titles, the plaid cat logo, stars streaming outward behind the tabs (still in the editor; Settings → Look → Warp stars off stops them). Home: tap the speedometer: the needle swings up a zone and the stars speed up; at LUDICROUS the screen goes plaid for about a second and a half ("Ludicrous Speed"; five times: "Gone to Plaid"). The camper van flies across; tap it: it speeds off trailing plaid ("Road Trip"). Unlocked card: air-can pins under "Fresh air", the AIR segment meter. Search with no results: a comb and "We combed the desert".
34. The cockpit (Ludicrous Speed): tap "Air shield". Wrong codes say "Wrong combination."; after three, the luggage hint. 1-2-3-4-5 opens the cockpit ("1-2-3-4-5"). Pick Ludicrous on the throttle: the viewscreen and the background go plaid. "Open a can": the count goes up ("Fresh Air"). Hold "Hold to self-destruct": 5, 4, 3, 2, 1, then "Out of order. Have a nice day." ("Out of Order"). After that, the Air shield pill goes straight to the cockpit.
35. Riced: soft mauve and blue glows behind everything; panels have a gradient border; a status bar on each tab (tap 1–4 to switch tabs; shows card % and time). Home: the fastfetch card; tapping it or "Open terminal" opens the terminal. In the terminal, try help, ls, cat 1, grep, fastfetch, sudo make me a sandwich, pacman -S treats, theme, catsay hi, clear, exit. Leaving clears the scrollback. The storage meter is an ASCII bar.
36. Old School: stone panels with corner studs, orange titles, yellow labels. Home: the minimap with the cat in the middle (tap: a red cross), skill tiles under the greeting. Save: "+1,000 Notecrafting xp" floats up the right; a level-up shows a message. Skills: levels and progress bars; tap the tree to chop (axe swings, logs fill the pack, the tree sometimes falls and regrows); at 28 logs the pack is full; Bank all empties it.
37. Deep Dig: a dark cave wall with glowing crystals behind the tabs. Home: a black cave; tap anywhere to throw a flare that lights the rock and burns out ("Light It Up"). Mining run: tap rocks (they crack, then break), ore adds to the count, gems give ten; bugs appear and bite ore if not squashed in time; Call the drop pod banks the ore and starts a deeper wall.
38. Dual Screen: silver panels with grey edges, monospace titles. Home: a pixel top screen (the cat blinks and swishes its tail, clouds drift, the pixel clock shows the time), a hinge, then the app. Tap the cat: pixel hearts ("Poke!"); hold: it's petted. Doodle chat: draw, erase, clear, send; sent doodles appear in the log.
39. Vintage: sepia paper with a vignette and moving grain (still in the editor), typewriter-style titles. Home: the typewriter types a memo, its paper sliding left; at the end it dings and starts the next (tap: carriage return, "Ding!"). Stamp pins, a ruler meter. Telegraph: short taps are dots, holds are dashes; after a pause the letter appears ("Dot Dash"); ...---... gives SOS.
40. Sunday Funnies: halftone newsprint behind everything, black-bordered panels and buttons, condensed capital titles. Home: "CARD CAT" and a three-panel strip with the black cat and speech balloons; tap for the next strip; after all eight, "Sunday Edition". Burst pins, a panel meter.
41. Kawaii: pink pastels, cherry blossom drifting behind the tabs (Settings → Look → Cherry blossom off stops it), a rounded font. Home: Mochi bounces; tap: it squishes and a bubble shows a Japanese phrase with its meaning; hold: it's petted. Fortune slip: draw once a day; the slip shows kanji, its name and three little fortunes; on bad luck, tie it to the tree.
42. Looks themes, for each of the ten (Geode to Rainy Day): panels have the theme's own border (chamfered, dashed, neon, glowing…) and text stays readable; something drifts across under the greeting and under the notes (tap it: it reacts and an achievement unlocks); setup, lock, saving, backup, search, a full card and the widget use the theme's words; Settings → Achievements shows the theme's names for the standard achievements. The pill under the greeting (and Settings → Look) opens the theme's screen; Back returns.
43. Crystal grower (Geode): tap the floor: a crystal grows in about five seconds with a chime. Tap a grown crystal: it rings (taller is lower). Three different ones quickly: "Harmonic". Twelve grown: "Crystal Garden". Ring them all plays them left to right.
44. Barista (Coffee Shop): build the ticket's drink and Serve: a bell, the mug slides away, a new order. A wrong drink says what's missing or extra and shows the recipe. A double-double is 1 drip, 2 cream, 2 sugar.
45. Mixtape (Vaporwave): Play: chords, bass, a beat and a melody; the reels turn and the meter moves. Slowed and Slowed + reverb drop the pitch and add echo. Leaving the screen or the app stops the sound.
46. Jam session (Garage Rock): tap the top to count in (four hats), then hit the pads as notes cross the line: TIGHT/OK/MISS, the crowd bounces more as the bar fills. At the end: hits out of the total, "ENCORE!" at 90%.
47. G-code sandbox (Toolpath): the cat sample runs and draws itself with a moving readout; Square, Star (relative moves) and Spiral (arcs) too. Unknown codes are listed and skipped. Feed changes the speed. The program is gone after the app closes.
48. Marshmallows (Campfire): hold to lower it; just above the flames it browns evenly, in them it catches fire (tap it or Blow it out). Eat it: the verdict depends on the colour.
49. Dive (Deep Sea): hold to sink faster and faster, let go to rise. Zones and depth change; creatures glow at their depths; tap one to log it (the log below fills in and is kept). At 10,900 m the floor appears.
50. Garden bed (Cottage Garden): plant a seed, water it (ten minutes off, once every five minutes), close the app and come back later: it has grown. Pick it when it flowers; the basket counts it.
51. Foggy window (Rainy Day): draw in the fog; it slowly fogs back up. Drizzle to Storm change the rain here, its sound and the rain behind the app; Storm brings lightning and thunder.
52. Snake (Arcade): tap to pause; golden fish appear now and then and vanish after five seconds (worth three).
53. Long Beach: sand background with a warm glare, waves and gulls at the bottom (still in the editor), checkered two-tone panel edges, the sunset-beach logo, surfboard pins and the SUN meter; text readable everywhere. Home: tap the beach: the ball arcs out, the dalmatian runs for it and brings it back. The cat kickflips along the boardwalk when tapped. Sound system: tap the speakers to start; channel mutes, and holding ECHO (trails continue after letting go), SIREN and DROP; Stop and leaving the screen silence it.
54. ASMR Mom: pastel background with drifting bokeh (still in the editor), dashed stitched panels, lowercase whispered wording, heart pins and "on the fridge" for pinned notes. Home: the mic-cat's fur sways; tap for sparkles and a whispered line. The shhh cloud drifts by; tap it for a whisper. Tingle board: each trigger plays its sound with a caption and fills the meter; Subscribe toggles; after 90 quiet seconds the video dims and "you fell asleep…".
55. Theme picker: every theme has a description line and sits under a group heading; TalkBack reads the name and the description.
56. Little Door: wallpaper and dust behind the app; home: tap to open the door (tunnel glows, the cat walks in), tap to close. The dragonfly glows when tapped. The other side: drag the flashlight, tap keys (chime) and decoys ("Just a thimble"); three keys open the door and record a best time.
57. Bricks: studded panels and faint studs behind; the brick cat builds, tap knocks it over and it rebuilds; the car falls apart when tapped. Building plate: bricks drop and snap onto the highest brick under them; undo and clear.
58. Blocks: square stars and a grass strip behind; home cycles day and night, tap mines a block. The mine: only blocks next to air can be mined, iron needs a stone pick, gold and diamond an iron pick; below six layers it's dark until a torch; bedrock can't be broken.
59. Friends (two phones and two cards):
    - Updating from an older version shows "New: friends (optional)" once; a fresh install shows it in the tour instead.
    - Settings → Friends starts off. Turn it on with a name; save to your card; the save size grows by about 44 bytes.
    - On the other phone: Add a friend, tap your card: added, with the matching friend code. Tapping a card with no profile, or your own card, says so.
    - Leave a note: it seals, then tap the friend's card. Tapping the wrong card names whose card it is. A second note asks before replacing.
    - Unlock the card on its owner's phone: the note banner appears; it opens; Clear it, save, and it's gone from the card (size drops).
    - Older app version: the card still opens and saves normally (the friends record is dropped by the old version's save).
    - A nearly full card: saving drops the friend's note, then the profile, with a message, and never the notes.
    - Turn off and Forget everything work; nothing friends-related is written while it's off.
60. Widget in several themes (a classic, a Looks theme such as Rainy Day or Blocks, Riced, Sunday Funnies, Furtiger Aero): the background and scene match the app, the logo sits by the title, the text sits on the theme's panel and stays readable. With friends on it counts them; unlocking a card with a waiting note adds "A note from … is waiting on your card" until it's read or cleared.
61. Friends list: each friend shows their theme's logo (a plain cat if they hide their theme); the screen title changes with your theme.
62. Issue One (blue/gold): dramatic splash-page home screen with a rotating narration box and radial action lines; text readable on the blue panels; tap sets off a big action burst; the comet cat loops when tapped. On patrol: drag to catch falling citizens; missed ones bounce off the net (nobody is harmed); captions escalate; score/best track; "First Rescue", a ten streak, and twenty-five in one patrol fire. No gore anywhere.
63. All Smiles: the home screen shows the duo (earnest round fellow + deadpan cat) in front of a rendered window, with confetti and a dry speech bubble on tap; the buddy jogs by in the strip and hops when tapped; the case screen shows an absurd complaint and three cheer-up options, each ending in a smile and a dry cat remark, with achievements at the first smile and twenty-five. Text stays readable on the yellow panels.

