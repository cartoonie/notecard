<p align="center">
  <img src="docs/banner.svg" alt="NoteCard: encrypted notes that live on an NFC card" width="100%">
</p>

<p align="center">
  <a href="https://github.com/cartoonie/notecard/actions/workflows/build.yml"><img src="https://github.com/cartoonie/notecard/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <a href="https://github.com/cartoonie/notecard/releases/latest"><img src="https://img.shields.io/github/v/release/cartoonie/notecard?label=latest&color=f5b942" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-11%2B-8bd5a0" alt="Android 11+">
  <img src="https://img.shields.io/badge/network%20access-none-a78bfa" alt="No network access">
</p>

<p align="center"><b>Encrypted notes that live on an NFC card, not on your phone.</b></p>

NoteCard is an Android app that stores your notes on an NFC card. Tap the card to your phone, unlock it with a password or your fingerprint, read and edit, then tap Save and touch the card again. Everything is encrypted on the phone before it's written, and nothing is ever stored on the phone itself: no note text, no drafts, no passwords in plain text. Take the card away and the notes go with it.

There's no account, no cloud and no network permission. The app can't send your notes anywhere because it can't reach the internet at all.

<p align="center">
  <a href="https://github.com/cartoonie/notecard/releases/latest"><b>⬇ Download the latest APK</b></a>
  &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a>
  &nbsp;·&nbsp;
  <a href="docs/CODE_TOUR.md">Code tour</a>
  &nbsp;·&nbsp;
  <a href="docs/TESTING.md">Testing guide</a>
</p>

---

## Contents

- [Highlights](#highlights)
- [Features](#features)
- [Themes](#themes)
- [How it works](#how-it-works)
- [Security](#security)
- [Supported cards and phones](#supported-cards-and-phones)
- [Install](#install)
- [Updates](#updates)
- [Building from source](#building-from-source)
- [Project structure](#project-structure)
- [Customising](#customising)
- [Friends](#friends)
- [NoteCard Home (launcher)](#notecard-home-launcher)
- [Credits and notices](#credits-and-notices)
- [License](#license)

## Highlights

- **Your notes, physically yours.** The card is the only place your notes exist.
- **Strong encryption.** AES-256-GCM with a key derived from your password (PBKDF2-HMAC-SHA256, 200,000 rounds).
- **More text per card.** NoteCard's own compression, **Purr**, is built for short notes and fits roughly 1,500–2,000 characters on a 1 KB card.
- **A real note editor.** Live Markdown preview, checklists you tick in place, links between notes, tags and search.
- **Fingerprint unlock** per card, backed by the Android Keystore.
- **Forty-one themes**, a home-screen widget, achievements, and a black cat whose eyes watch for your card.
- **NoteCard Home**, an optional launcher built on the same code, for people who open NoteCard every day. It's early: see [below](#notecard-home-launcher).

## Features

### Writing

- **Live Markdown preview.** `**bold**`, `# headings`, `[links](url)` and `[[note links]]` format as you type; the markup only shows around your cursor.
- **Checklists** you tick directly in the note. Lists continue when you press Enter, and Backspace removes a whole checkbox.
- **Insert menu** for tasks, headings, links, tags, callouts, kanban columns, flashcards and generated passwords.
- **Search** across titles, text and `#tags`, with matches highlighted.
- **Templates** for shopping lists, shift logs and class or meeting notes.

### Cards

- **Capacity meter** ("62% full · about 180 words left") and a running count of unsaved changes.
- **Quick saves.** Encryption happens before you touch the card, so a save only needs a brief tap.
- **Safe overwrites.** NoteCard only writes to a card that's blank, the card you last opened, or one your password unlocks.
- **Named cards** and **backup cards**: copy any card to a second card in one tap.
- **Fingerprint unlock** with a separate saved password for each card.
- **Wipe** a card (hold to confirm) if you've forgotten its password.

### Plugins

| Stored on the card (travels with it) | Stored in the app (no card space) |
|---|---|
| **Links**: `[[Note]]` links and backlinks | **Word count** and reading time |
| **Tags**: nested tags and filter chips | **Callouts**: `> [!tip]` coloured boxes |
| **Pinned notes** | **Flashcards**: `Question :: Answer` quizzes |
| **Templates** | **Kanban board**: `## Columns` of checkboxes |
| **Card cat**: a small pet that lives on the card | **Password generator** |
| | **Repeating checklists**: untick daily or weekly |
| | **Burn after reading**: removed once opened |

### Everything else

- **The cat.** A pair of glowing eyes that blink, watch for your card, squint at a wrong password and smile when you save. Touch and hold to pet it.
- **Home-screen widget** showing the cat in your theme, your streak and stats, and a nudge when a backup is getting old.
- **229 achievements**, with themed names in several themes.
- **Friends, optional and offline**: add friends by tapping their card, and leave each other short sealed notes on your cards. No account and nothing online; off until you turn it on. See [Friends](#friends).
- **The app icon matches your theme**, like the widget (optional).
- **Accessible**: 48 dp touch targets, TalkBack labels, readable contrast in every theme (checked by unit tests), and haptics.

## Themes

Pick a theme in Settings → Look. Every theme is applied live, and each one keeps all text at WCAG AA contrast or better.

| Theme | Style |
|---|---|
| **Amber, Green, Blue, Copper, Yellow and black** | Near-black surfaces, sharp edges, monospace titles and glowing eyes in each colour. |
| **Worship** | A ritual style: serif type, a sigil logo, candle-flame eyes, gold borders, and an **altar** screen where you light four candles, get a song to listen to tonight and tick off a discography. |
| **Merseybeat** | A light 60s pop theme: cream paper, condensed type, a mop-top cat, a spinning record, street signs, strawberry pins and a yellow submarine. |
| **Paper** | An e-ink screen: grey paper, serif ink, grain and a slight blur, dithered eyes and an e-reader page-turn flash. |
| **Christmas** | Snow drifting behind the app, twinkling lights, a cat in a Santa hat and a countdown in sleeps. |
| **Disco, Occasionally** | A light disco-pop theme: a turning disco ball, glitter, a cat with one pink eye and one blue in a feather boa, a convertible cruising past, and saves sealed with a kiss. |
| **Shine On** | A 70s space-rock theme: deep space with drifting stars and the odd shooting star, thin wide type, cat eyes that drift through every colour, a moon behind the cat, a pig balloon floating by, diamond pins and a wall of bricks for the storage meter. The moon keeps a secret: find the **dark side** for a laser light show, a focus timer and liner notes. |
| **Furtiger Aero** | A full glass-and-gloss rework of the interface in the spirit of mid-2000s design: a sky behind every screen (clouds, ribbons of light, rising bubbles and a green hill), frosted-glass panels, glossy capsule buttons that glow from below, a glass tab bar, the cat in a soap bubble with orb eyes reflected in a glossy floor, a liquid storage tube, droplet pins, and an **aquarium** with fish you can feed, bubbles to pop, lights to switch off and a desktop-gadget clock. |
| **Backrooms** | Endless yellow office rooms: mono-yellow wallpaper behind everything with damp stains and lights that flicker, a buzzing fluorescent fixture under every title (tap it), the cat waiting at the dark end of a hallway that never stops, exit-sign pins and a fluorescent-tube meter. Tap the hallway enough and you **noclip** into first-person rooms you can walk through, with a map that fills in, looking for the exit to the next level. |
| **Ludicrous Speed** | A tribute to a certain 1987 space-movie parody: stars streaking out of the screen, a speedometer behind the cat (light, ridiculous, ludicrous: tap past ridiculous and everything goes plaid), a flying camper van, canned-air pins, an air gauge for the storage meter, and "comb the desert" search. An **air shield** keypad guards the cockpit; the combination is the one you'd put on your luggage. Inside: a throttle, a viewscreen, canned fresh air and a self-destruct button that's out of order. |
| **Riced** | A tiling desktop someone spent a weekend on: pastel-on-dark colours, windows with gradient borders over a soft wallpaper, a status bar whose workspaces are the tabs, a fastfetch screen with an ASCII cat, an ASCII storage bar, and a **terminal** with a pretend shell (`ls`, `cat`, `grep`, `fastfetch`, `pacman -S`, `sudo`, `theme`, `catsay`…) that keeps nothing once you leave. |
| **Old School** | An old-school fantasy MMO: stone panels with studs, yellow and orange text with hard shadows, a minimap with the cat in the middle, XP drops when you save, skills (Notecrafting, Taming, Cardcasting, Woodcutting) that level to 99 on the classic curve, a 28-slot pack for the storage meter, and a tree to chop and bank. |
| **Deep Dig** | Space dwarves mining: a dark cave wall behind everything with glowing crystals and drifting dust, a pitch-black cave on the home screen that you light up by throwing flares, an ore-bin meter, and **mining runs** where you dig rock for ore and gems, squash bugs before they bite, and call the drop pod. Rock and stone! |
| **Dual Screen** | A silver two-screen handheld: a pixel-art top screen (the cat on a hill, clouds, a pixel clock), a hinge, and the app as the touch screen below; pixel stars for pins, a pixel meter, and a **doodle chat** pad to draw on. |
| **Vintage** | Sepia and typewriters: aged paper with film grain and the odd scratch, typewriter type, a typewriter on the home screen that types to you (tap for a carriage return), postage-stamp pins, a ruler for the meter, and a **telegraph** that decodes your Morse code as you tap. |
| **Sunday Funnies** | The newspaper comics page: halftone newsprint, panels with thick ink borders, hand-lettered capitals, and a daily three-panel strip on the home screen starring our own black cat (tap for the next). Comic-burst pins and a row of inked panels for the meter. |
| **Kawaii** | Pastels and cherry blossom, with an original mascot: **Mochi**, a round cat-eared rice cake who squishes when you tap it and says something nice in Japanese (with a translation). A daily **fortune slip** to draw, onigiri pins and a bento-box meter. |
| **Other Side** | A dark storybook with a creepy streak: faded damask, a moonlit storybook window with the cat at the bottom, capsule pins and a blister-pack meter. Take a pill and for thirty seconds everything shows its other side: red skies, a bare tree, eyes in the dark. |
| **Test Chamber** | A spotless white test facility run by a polite, passive-aggressive computer: panel walls, two portals with a ball falling through them forever (tap to swap), an indicator-light meter, and **testing**: drag the box onto the button to open the door. |
| **Limited Drop** | A loud merch shop: a sticker-bombed background, today's shirt on a hanger with a countdown until it's gone forever (midnight), a stock meter that empties as the card fills, and a **design lab** to make your own shirt. |
| **64-Bit** | The first 3D era: a low-poly cat head spinning in real 3D over a foggy checkerboard (drag to turn it), scanlines, a 123-page save meter, faceted star pins, and a cartridge to blow on when it glitches. |
| **Yet Another Theme** | The theme about there being too many themes: a quilt of every theme's colours, a logo borrowed from a random theme, a **theme slot machine** (three of a kind switches you to that theme), and settings for this theme's settings, which do nothing, on purpose. |
| **Geode** | Dark amethyst: glowing shards at the edges, chamfered crystal-edged panels, a faceted crystal turning in the light (tap to ring it), a crystal cluster floating by, and a **crystal grower**: plant seed crystals on a cave floor, watch them grow, and ring them like chimes. |
| **Coffee Shop** | Latte colours, dashed menu-card panels, a cup from above with foam art (tap to change), a mug sliding down the counter, and a **barista shift**: read the ticket, build the drink layer by layer (shots, milk, foam, ice, cream, sugar…) and serve it. |
| **Vaporwave** | A striped sunset over a scrolling pink grid, neon-edged panels, a wireframe cube over big katakana, full-width text, a chrome dolphin leaping by, and a **mixtape**: a cassette that really plays eight made-up-on-the-spot tracks, with slowed and slowed + reverb speeds. |
| **Garage Rock** | An amp stack with bouncing VU needles (tap for a power chord), gaffer-tape-gold panels, the band's van rolling by, song-title nods to 90s alt-rock everywhere, and a **jam session**: four pads (kick, snare, hats, chord), notes falling toward them, and a crowd that gets louder the tighter you play. |
| **Toolpath** | A blueprint grid, square-cornered panels, a machine engraving the cat's outline (tap for a feed override), a gantry cutting a line along the bottom, and a **G-code sandbox**: write G0/G1/G2/G3 (with G90/G91 and G20/G21) and watch the tool run it, with a readout. |
| **Campfire** | Night woods with fireflies, bark-brown panels, a campfire that sparks when you poke it, the cat paddling a canoe across the lake, and **marshmallows**: hold one over a crackling fire and pull it out at golden brown (or set it on fire). |
| **Deep Sea** | Marine snow, glowing panels, a jellyfish and the cat's eyes under a swinging lure, a whale drifting past, and a **dive**: hold to sink through the zones to the bottom of the deepest trench and log nine real deep-sea creatures. |
| **Arcade** | Neon cabinet panels, a high-score board built from your stats, a pixel UFO, and **Snake** with sound, pausing and golden fish. |
| **Cottage Garden** | Watercolour greens, butterflies, soft rounded panels, a potted plant that grows with your saves, a little pink snail taking its time, and a **garden bed**: nine plots that grow in real time (even while you're away), to water and pick. |
| **Rainy Day** | Rain on the glass (as hard as you like), the odd flash of lightning, a steaming mug and the cat on the windowsill, a paper boat in a puddle, and a **foggy window** to draw on while it rains, with the sound of rain and thunder. |
| **Long Beach** | A nod to 90s Long Beach ska-punk and dub: sand and a sunset sea behind the app, two-tone checkered panels, a sunset beach with a pier and a dalmatian that plays fetch (tap to throw the ball), the cat kickflipping along the boardwalk, song-title nods throughout, and a **sound system**: an original one-drop riddim on four channels, with echo, siren and drop pads to hold. |
| **ASMR Mom** | A parody of whispery ASMR videos, starring a doting mom: soft pinks and drifting bokeh, stitched panels, everything in lowercase whispers ("saved… good job, sweetie…", "you never call…"), pins that go on the fridge, a ring-light set where the cat is the fluffy microphone, a cloud that says shhh, and a **tingle board**: eight triggers made in code (tapping, crinkles, brushing, shhh, page turns, rain stick, wood blocks, water drops), captions, a Subscribe button and a comment section. |
| **Little Door** | A spooky-sweet storybook: an old house at night, a small door in the wallpaper that opens onto a glowing tunnel, the cat slipping through, a dragonfly that lights up, and **the other side**: a dark room to search by flashlight for three keys (and some shiny things that aren't keys), while the house tells you how much nicer it is here. |
| **Bricks** | Snap-together toy bricks: studded panels, a cat that builds itself brick by brick (tap to knock it over), a brick car that falls apart, and a **building plate** to drop and stack bricks on. |
| **Blocks** | A blocky voxel world: a pixel cat, a day that turns to night, a pixel bat, and **the mine**: dig down through dirt, stone and ore, craft torches and better picks, and find diamonds before bedrock. |

The themed styles also change the app's wording and achievement names. See [Credits and notices](#credits-and-notices).

## How it works

1. **Pack.** Your notes and a small plugin setting are joined and compressed with Purr. If ordinary deflate or no compression happens to be smaller, that's used instead.
2. **Derive a key.** A fresh random 16-byte salt is drawn for every save, and your password is stretched into a 256-bit key with PBKDF2-HMAC-SHA256 (200,000 rounds).
3. **Encrypt.** The packed notes are encrypted with AES-256-GCM, which also detects any tampering or a wrong password.
4. **Write.** The result goes onto the card as a single NDEF record (MIME type `x/n`).

Reading reverses the steps. Nothing is cached on the phone in between.

<details>
<summary><b>Purr: compression built for a card</b></summary>

General-purpose compressors such as deflate learn the text as they go, and a few hundred bytes is too short for them to learn much. Purr arrives already knowing how English and notes tend to look. It's primed with about 1.3 MB of public-domain books plus a primer of note-shaped text in NoteCard's own format (checklists, tags, links and flags).

For each byte, Purr predicts what comes next from the four bytes before it, blending what it learned after 4, 3, 2, 1 and 0 bytes of the same context (Witten–Bell blending), and keeps learning from your note as it goes. A 32-bit range coder turns those predictions into bits. A few details are specific to cards:

- The length goes first, so no end-of-data marker is needed.
- The coder's final bytes are chosen to end in zeros, and those zeros are left off the card. The decoder reads missing bytes as zeros.
- Everything is integer arithmetic, so every phone produces exactly the same output.

On typical notes Purr's output is about 40–50% smaller than deflate's, and about 27% smaller on unfamiliar casual text. Every result is decompressed and compared before it's written, and the primer and sample outputs are frozen by unit tests so cards saved today will always open.
</details>

<details>
<summary><b>Card format (v4)</b></summary>

| Bytes | Content |
|-------|---------|
| 0 | Packing: `0x04` Purr, `0x05` deflate, `0x06` none. Also authenticated as GCM additional data. |
| 1–16 | Salt |
| 17… | AES-256-GCM ciphertext and 96-bit tag. The nonce is 12 zero bytes. |

That's 29 bytes of overhead. A fixed nonce is safe here because every save draws a fresh salt and therefore a fresh key, so no key is ever used twice.

The plaintext is a list of items joined by `U+001E`. Each item is either the plugin setting (`U+0003` followed by plugin letters) or a note. A note may start with flag characters: `U+0002` pinned, `U+0004` burn after reading, `U+0005` plus `d`/`w` and three base-36 digits for a repeating checklist.

Older formats still open: v3 (`0x03` · salt · IV · AES-GCM over deflate, 128-bit tag) and v1/v2 (no version byte). Saving always writes v4.
</details>

## Security

What NoteCard protects:

- **No notes on the phone.** Note text, titles, drafts and passwords are never written to files, settings, saved state, logs or the clipboard (except the "Copy password" action). If Android closes the app, unsaved edits are lost by design.
- **No network.** The app doesn't request internet permission.
- **Screen privacy.** Screenshots are blocked by default, and the Recents preview is blank.
- **No keyboard learning** in password fields, and optionally in the editor.
- **Burn-after-reading notes** stay hidden in the list, search, tags and flashcards until opened.
- **Copied passwords** are marked sensitive and cleared from the clipboard after 60 seconds.
- **Fingerprint unlock** keeps one password per card, encrypted with an Android Keystore key that requires your fingerprint.
- **Backups** only overwrite blank cards or earlier backups of the same card.

What it doesn't:

- **Weak passwords.** The salt is stored on the card, so anyone who copies the card can try to guess a short password offline. Use three or four random words.
- **Forgotten passwords.** There's no recovery. Without the password, the notes are gone.
- **Erasing.** The card isn't write-protected; any NFC app can wipe it.
- **An unlocked phone.** There's no auto-lock: an open card stays open until you tap another card or close the app.

## Supported cards and phones

NoteCard works with any card Android can read and write as NDEF, and reads each card's capacity automatically.

| Card | Usable space | Roughly how much text |
|------|--------------|-----------------------|
| MIFARE Classic 1K | 716 bytes | 1,500–2,000 characters |
| MIFARE Classic 4K | 3,440 bytes | about 10,000 characters |
| NTAG216 | 888 bytes | about 2,500 characters |
| NTAG215 | 504 bytes | about 1,300 characters |
| NTAG213 | 144 bytes | a short list |

- **Phones:** Android 11 or newer with NFC. A fingerprint sensor is optional.
- **MIFARE Classic** needs an NFC chip that supports it, which most phones have but not all. NTAG cards work on every NFC phone.
- **iPhone** isn't supported: NoteCard is an Android app.
- Don't write to a card you still use as a hotel room key or access badge: it can stop it working.

## Install

1. Download `NoteCard-<version>.apk` from the [latest release](https://github.com/cartoonie/notecard/releases/latest).
2. Open it, and allow installs from your browser or file manager if Android asks.

The same release also has `NoteCardHome-<version>.apk`, the optional launcher. It's a separate app: install it only if you want it.

Every release is signed with the same key and has a higher version code, so a newer APK installs over an older one and keeps your settings. Notes live on your cards either way.

## Updates

Every change merged into `main` is built, tested and published on the [Releases](https://github.com/cartoonie/notecard/releases) page automatically. To get updates without checking, use [Obtainium](https://obtainium.imranr.dev/):

1. Install Obtainium and open it.
2. Tap **Add App**, paste `https://github.com/cartoonie/notecard` and tap **Add**.
3. Tap **Install** on NoteCard once (it installs over your current copy).
4. Turn on background updates in Obtainium's settings. On Android 12 and newer, updates then install by themselves.

Each release carries two APKs, NoteCard and NoteCard Home. If Obtainium asks which one to use, set NoteCard's **APK filter** to `^NoteCard-`. To get NoteCard Home too, add the same address a second time with the filter `^NoteCardHome-`.

NoteCard itself still has no internet access; Obtainium does the checking.

## Building from source

Requirements: JDK 17, Gradle 8.9 and the Android SDK (API 34).

```bash
gradle testDebugUnitTest   # unit tests (core and home)
gradle assembleDebug       # NoteCard in app/build/outputs/apk/debug/, NoteCard Home in home/build/outputs/apk/debug/
```

GitHub Actions runs the tests and builds both APKs for every push and pull request. Pushes to `main` are also published as a release, numbered `4.2.<build>`, with both APKs attached. Release builds are signed with the key in the `NOTECARD_KEYSTORE` and `NOTECARD_KEY_PASSWORD` repository secrets when those are set, and with `app/notecard.keystore` otherwise.

Neither app has dependencies beyond the Android SDK: every view is built in code, with no AndroidX or Compose.

## Project structure

Three Gradle modules:

- **`core`**: everything NoteCard is made of (card format and encryption, notes, themes, friends, achievements and the screens). An Android library shared by both apps. Its code keeps the `dev.ethan.notecard` package, so class names and everything stored on the phone are the same as before the split.
- **`app`**: the NoteCard app itself: its manifest, launcher icons, version and signing.
- **`home`**: NoteCard Home, the launcher (`dev.ethan.notecard.home`).

```
core/src/main/java/dev/ethan/notecard/
  Personality.kt    colours, themes, wording, achievements: the place to start
  MainActivity.kt   state, lifecycle, NFC, unlock, save and wipe
  Screens.kt        Notes, Search, Plugins, Settings, tutorial, flashcards, kanban
  Editor.kt         note editor, list continuation, Insert menu
  Ui.kt             shared components and theme visuals (cat eyes, sheets, buttons)
  Altar.kt          the Worship theme's altar screen
  Cosmic.kt         the Shine On theme's stars, moon, pig, brick meter and its secret screen
  Aero.kt           the Furtiger Aero theme: glass drawing, the sky, bubbles, fish and the aquarium
  Backrooms.kt      the Backrooms theme: wallpaper, flickering lights, the hallway and the noclip maze
  Ludicrous.kt      the Ludicrous Speed theme: warp stars, plaid, the speedometer, the camper van and the cockpit
  Rice.kt           the Riced theme: window frames, the status bar, fastfetch and the terminal
  Quest.kt          the Old School theme: stone panels, XP and skills, the minimap and woodcutting
  Dig.kt            the Deep Dig theme: the cave, flares, the ore bin and mining runs
  Dual.kt           the Dual Screen theme: the pixel top screen, the hinge and the doodle pad
  Vintage.kt        the Vintage theme: film grain, the typewriter, the ruler and the telegraph
  Funnies.kt        the Sunday Funnies theme: inked panels, newsprint and the comic strips
  Kawaii.kt         the Kawaii theme: cherry blossom, Mochi the mascot, the bento meter and fortune slips
  OtherSide.kt, TestChamber.kt, Drop.kt, Bit64.kt, Meta.kt   five more themes (see the table above)
  Looks.kt          themes that describe themselves (Geode onwards): the registry and their words
  Looks2.kt to Looks5.kt   their drawings, drifting scenes, panels, the little synthesiser, and their screens
  Beach.kt          the Long Beach theme: the beach, the dalmatian, the skating cat and the sound system
  Asmr.kt           the ASMR Mom theme: the mic-cat, the whispers and the tingle board
  Door.kt, Bricks.kt, Blocks.kt   Little Door, Bricks and Blocks
  Cards.kt          card names, backups and achievements (stored on the phone)
  Widget.kt         home-screen widget
  LauncherIcon.kt   switches the app icon to match the theme
  Theme.kt          colour and design tokens
  Model.kt          notes, tags, links, previews, card item format     (pure Kotlin)
  Features.kt       flashcards, kanban, passwords, list helpers        (pure Kotlin)
  Vault.kt          encryption, packing, card formats                  (pure Kotlin)
  Purr.java         the compression model and range coder              (pure Java)
  PassVault.kt      Keystore-protected passwords for fingerprint unlock
  Live.kt           live Markdown preview
  LiveEdit.kt       the editor view
core/src/main/resources/.../purr.gz     Purr's primer (frozen)
core/src/test/java/dev/ethan/notecard/  JVM unit tests for the shared code
app/src/main/                           NoteCard's manifest and icons
home/src/main/java/dev/ethan/notecard/home/
  HomeActivity.kt   the home screen: pages, dock, glance, gestures, drag and drop, search
  Drawer.kt         the swipe-up app drawer and search results
  Menus.kt          long-press menus, folders and dialogs
  Views.kt          icons, the cell grid, the pager and page dots
  Catalog.kt        installed apps and shortcuts (LauncherApps)
  Icons.kt          off-thread icon loading and the icon cache
  Store.kt          layout file, backups, settings, usage counts
  Home.kt           the shared launcher state and the first-run layout
  Safety.kt         Guard (catch per icon and panel) and the fallback home screen
  HomeSettingsActivity.kt   Home settings, set-as-default, export, import and restore
  Receivers.kt      backup on update, "Add to home screen" from other apps
  model/            layout, layout file, Brave search, matching, usage    (pure Kotlin)
home/src/test/java/.../home/model/      JVM unit tests for the launcher
docs/                                    code tour, testing guide, banner
```

## Customising

Nearly everything about NoteCard's look and voice lives in one file, [`Personality.kt`](core/src/main/java/dev/ethan/notecard/Personality.kt): corner shapes, fonts, the cat's eyes, every theme's colours, the Paper and Christmas effects, and nearly every message the app shows. Change a value, and the next build picks it up. The [code tour](docs/CODE_TOUR.md) explains the rest of the code in plain English.

Two things must never change once released: `Purr.java` and its primer (cards compressed with them have to keep opening), and the card format in `Vault.kt`. Add new versions alongside them instead.

## Friends

Friends are optional and off by default (Settings → Friends). Nothing goes online.

- **Your identity** is a P-256 key pair made on your phone the first time you turn friends on. The private half is wrapped by the phone's keystore and never leaves it.
- **Your profile** (a name you choose, and if you like your theme and achievement count) goes onto the cards you save to, in a small record after the notes: 44 bytes for a five-letter name. Older versions of the app ignore it. Your notes stay encrypted as before; friends only ever read the profile.
- **Adding a friend**: Settings → Friends → Add a friend, then hold their card to your phone. Their profile goes into your friends list, which stays on your phone.
- **Leaving a note**: pick a friend, write up to 140 characters, and tap their card. The note is sealed with a key only the two of you can work out (ECDH, HKDF-SHA256, AES-256-GCM), so only they can open it and only you could have written it. It takes 26 bytes plus the (compressed) text. Their notes are copied back untouched. A card holds one note at a time, and you're asked before replacing one.
- **Reading a note**: it appears at the top of your notes when you unlock the card, and comes off the card the next time you save if you clear it. It's never stored on the phone.
- **Room**: notes always come first. If a save doesn't fit, a friend's note is left off before your profile, and your profile before any notes.
- **Off switches**: stop putting your profile on cards, hide your theme or achievements, turn friends off, or forget everything (your identity and friends list).

## NoteCard Home (launcher)

NoteCard Home is an optional home-screen app for people who use NoteCard every day. It's a separate app with its own APK, built on the same code as NoteCard, and like NoteCard it has **no internet permission, no accounts and no analytics**. It's being built in milestones:

1. **The launcher itself (this release).** A 4-column home screen with pages, a dock of four, the date at the top (with your city, if you want it; there's no weather because it never goes online), folders with round previews, and long-press menus with app shortcuts, App info, Rename, Remove and Uninstall. Drag icons to move them, drop one on another to make a folder, and drag to the dock. Swipe up anywhere for every app A to Z, with a search box and a row of suggestions from how often you open things (counted on the phone only). Search matches apps and settings; press Enter or tap "Search Brave" to open Brave Search in the Brave browser, or your default browser if Brave isn't installed. Pinned shortcuts from other apps ("Add to home screen") work too.
2. **Widgets and notification dots** (milestone 1.5).
3. **Cards on the home screen**: hold a card to the phone on the home screen and it opens right there in a panel, with the same screens as NoteCard, a notes widget and auto-lock.
4. **NoteCard's themes everywhere** and **custom icons** (icon packs, theme logos, your own pictures, themed icons).

**Setting it up:** install `NoteCardHome-<version>.apk`, open **NoteCard Home** from your current launcher and tap **Make it my home app**. To go back, pick Pixel Launcher (or any other) in Settings → Apps → Default apps → Home app.

**Your layout** is kept on the phone, in NoteCard Home's own storage. It's backed up automatically whenever NoteCard Home updates, and Home settings can export it to a file, import one, restore a backup or start over. The layout file holds app names and positions only: nothing from a card is ever stored by the launcher.

**If something breaks**, the broken part is left out instead of the whole screen. If the home screen itself still can't start, you get a plain list of every app with a search box, so you can always open things.

## Credits and notices

- **Purr's primer** includes public-domain texts from Project Gutenberg (Jane Austen, Lewis Carroll, G. K. Chesterton, Sara Cone Bryant, Thornton W. Burgess and Maria Edgeworth) and an original note-shaped primer.
- **Themed styles** (Worship, Merseybeat, Disco, Occasionally, Shine On, Ludicrous Speed, Old School, Deep Dig, Dual Screen, Garage Rock, Long Beach, Little Door, Bricks, Blocks) are affectionate tributes. They reference song and album titles only, which belong to their respective owners. NoteCard isn't affiliated with or endorsed by any artist, and contains no lyrics, logos, likenesses or album artwork. All artwork in the app is original.
- **MIFARE** and **NTAG** are trademarks of NXP B.V.

## License

No license has been chosen yet, so all rights are reserved by the author.
