# Code tour

A plain-English walk through NoteCard's code, so you can find your way around and change things yourself. All the app's code is in `app/src/main/java/dev/ethan/notecard/`.

## The big picture

NoteCard is one screen (an Android `Activity`) that redraws itself whenever something changes. There are no layout XML files: every button, card and bar is built in Kotlin code. That sounds like a lot, but it means everything about a screen lives in one function you can read top to bottom.

The flow is always the same:

1. Something happens (you tap a card, type, press a button).
2. The code changes some **state**: a variable like `cardState` or the `notes` list.
3. It calls **`render()`**, which clears the screen and builds it again from that state.

If you understand that loop, you understand the app.

## Start here: `Personality.kt`

The file to open first. It holds everything about how NoteCard looks and talks:

- **Corners**: how round or sharp cards, buttons and panels are.
- **Type**: monospace on or off, the `~/` before titles, and the blinking cursor.
- **The cat**: eyes on or off, and blinking on or off.
- **Colour themes**: all eight cat-eye themes, as hex colours, and each one's style (normal, ritual, pop or paper).
- **Paper settings**: `PAPER_FUZZ`, `PAPER_GRAIN`, `PAPER_FLASH` and `PAPER_GHOST` for the e-ink look.
- **Words**: almost every message the app shows, in `Personality.Say`. Lines written as `r("normal", "ritual", "pop", "paper")` have extra wordings for Worship, Merseybeat and Paper; any left out use the normal one.
- **Achievements**: their names and how to get them, in `ACHIEVEMENTS`.

You can edit it right on GitHub (open the file, tap the pencil). Committing starts a new build by itself.

## The files, from "what you see" to "what's underneath"

| File | What it does | You'd edit it to… |
|------|--------------|-------------------|
| `Personality.kt` | Look, cat and words | Change colours, corners, wording |
| `Screens.kt` | The Notes, Search, Plugins and Settings tabs, the tutorial, flashcards and the kanban board. Each screen is one function, e.g. `notesTab()`, `settingsTab()`. | Move things around on a screen, add a setting |
| `Editor.kt` | The note editor, its bottom bar, the Insert panel, and what Enter and Backspace do in lists | Add an Insert tile, change editor behaviour |
| `Ui.kt` | The building blocks: buttons (`Btn`), text boxes (`Field`), panels that slide up (`Sheet`), the bottom messages (`Snack`), pills, chips, switches, the cat eyes (`CatEyes`), Merseybeat's street sign (`streetSign`), Christmas's `FairyLights` and `Snowfall`, and Paper's e-ink effects (`EInk`) | Change how every button or panel looks at once |
| `MainActivity.kt` | The brain: holds the state, reads and writes cards over NFC, unlocks, saves, wipes, and decides which screen to show in `render()` | Change how saving or unlocking works |
| `Cards.kt` | What the phone remembers about each card (name, last save, last backup) and the achievements. Never note text. | Add an achievement counter |
| `Widget.kt` | The home-screen widget. It paints the cat and a few lines of stats into one picture, because widgets can't use the app's own drawing code directly. | Change what the widget says |
| `Purr.java` | NoteCard's own compression for short notes. Frozen: changing it would stop saved cards opening | Never, unless you add a new version beside it |
| `LauncherIcon.kt` | Swaps the home-screen icon to match the theme (one launcher entry per theme in the manifest) | When you add a theme: add its key here and an alias + icon |
| `Altar.kt` | Worship's altar screen: the candles, tonight's offering, the album checklist and the lore | Add lore lines or a new album |
| `Vintage.kt`, `Funnies.kt`, `Kawaii.kt` | Vintage (film grain, typewriter, telegraph), Sunday Funnies (inked panels, the comic strips) and Kawaii (cherry blossom, Mochi, fortune slips) | Add strips, Mochi's phrases or fortunes |
| `Rice.kt`, `Quest.kt`, `Dig.kt`, `Dual.kt` | Riced (window frames, status bar, fastfetch, the shell), Old School (stone panels, XP and skills, minimap, woodcutting), Deep Dig (cave, flares, mining runs) and Dual Screen (pixel top screen, doodle pad) | Add shell commands, skills, or pixel art |
| `Ludicrous.kt` | Ludicrous Speed: the warp stars and plaid (`WarpField`), the speedometer, the flying camper van, the air meter, the air-shield keypad and the cockpit | Change the speeds or the combination |
| `Backrooms.kt` | Backrooms: the wallpaper and its flicker, the fluorescent light, the endless hallway, the tube meter, and the noclip maze (a small raycaster) | Change the level colours, make the maze bigger |
| `Aero.kt` | Furtiger Aero: the `Glass` drawable every panel and button becomes, the sky (`Aero.Sky`, `AeroBackdrop`), bubbles, fish, the liquid meter, and the aquarium screen | Change the gloss, add fish |
| `Looks.kt` | The registry for the ten newest themes (Geode to Rainy Day): each `Look` lists its logo, pins, hero, drifting scene, panel style, meter, words, achievement names and screen | Change a Look theme's words or achievement names |
| `Cape.kt`, `Smiles.kt` | Issue One (caped cat, halftone backdrop, comic panels, the kitten-rescue patrol) and All Smiles (googly smiley hero, drifting/rolling smileys, the nice machine) | Add a burst word or a nice line |
| `Door.kt`, `Bricks.kt`, `Blocks.kt` | Little Door (the door, the dragonfly, the flashlight key hunt), Bricks (studded panels, the brick cat, the building plate) and Blocks (voxel drawing, the mine and its crafting) | Add a brick colour or an ore |
| `ThemeArt.kt` | What more than one place draws for a theme: its logo, the scene behind the app, its backdrop picture, and what friends are called. Used by the app, the widget and the friends list | Change what a theme calls friends |
| `FriendCore.kt`, `Friends.kt` | Friends: the record that sits after the notes (`Ext`), keys and sealed notes (`FriendCrypto`), the identity and friends list on the phone (`Friends`), and the screens. The card I/O for it is in `MainActivity` (`friendCardTag`, `mailTag`, `buildExt`) | Change what a profile shows |
| `Asmr.kt` | ASMR Mom: mom's lines and the comments (`Mom`), the trigger sounds, the mic-cat set (`MicHero`), the bokeh, the shhh cloud and the tingle board (`AsmrPlayer`) | Add a whisper, a comment or a trigger |
| `Beach.kt` | Long Beach: the sunset beach and the dalmatian (`BeachHero`), the shoreline behind the app, the skating cat, and the dub sound system (`DubDesk`) with its own mixer and echo | Change the riddim's chords or bass line |
| `Looks2.kt`–`Looks5.kt` | Their drawings (heroes, backdrops, Snake), the drifting scenes (`Cruiser`), the panel drawable (`Frame`), the little synthesiser (`Synth`, `Sounds`), and their screens: crystal grower, barista, mixtape, jam session, G-code sandbox, marshmallows, dive, garden bed, foggy window | Add a drink, a creature, a track or a seed |
| `World64.kt` | What every 3D Shrine world shares: the hero (running, jumping, rolling, the sword and spin, the shield, the boomerang), the camera that trails behind and turns when you swipe, creatures and how they chase you, and pickups. `Field64` and `Dungeon64` build on it | Change how the hero moves (`moveHero()`), how far the camera trails (`camera()`), or how creatures behave (`runFoes()`) |
| `Field64.kt` | The valley between the Shrine's dungeons: the ground (a height map), the camp, the four doors, trees, rocks and secrets, creatures, the day, the camera that follows you, and running, jumping, rolling and swinging. The Shrine feeds it the stick and buttons and hears back through `FieldHost`. Tested in `Field64Test` | Move a door or the camp, add a secret in `place()`, change how fast the day goes (`update()`), or how the camera trails (`camera()`) |
| `Dungeon64.kt` | A dungeon walked in 3D, drawn from a text map (`CAVERNS`, `FORGE`; the forge's pits are lava): walls, water, ledges, barred, locked and big-key doors, pushable blocks and plates, crystals, chests, pots, and the Drowned Warden's fight. Tested in `Dungeon64Test` | Change the map's letters to move rooms around, the Warden's attacks in `bossUpdate()`, or the Cinder Smith's in `smithUpdate()` |
| `ShrineWorld.kt`, `Raster3D.kt` | The Shrine in 3D. Each frame the Shrine (in `Song.kt`) copies the room into a `ShrineState`; `ShrineWorld.draw()` turns it into shapes (floor, walls, doors, torches, water and lava, and a model for every creature), lights them and hands them to `Raster3D`, a tiny renderer that draws triangles into a small picture which the game stretches to fit. Both are plain Kotlin, tested in `ShrineWorldTest` | Change the camera angle (`camera()`), the room's light, a creature's model, or how big characters are (`CHAR`) |
| `Cosmic.kt` | Shine On's pieces: the stars (`Starfield`), the moon, the flying pig, the brick meter, and the secret dark side screen with its laser show and focus timer | Add liner notes, change the timer |
| `Theme.kt` | Turns the chosen theme into colour values (`C.BG`, `C.GEM`…) and sizes (`T.SIDE`…) | Rarely; use `Personality.kt` instead |
| `Live.kt` | The live Markdown preview: hides `**`, draws checkboxes and bullets, colours tags and links | Add a new Markdown style |
| `LiveEdit.kt` | The text box itself: what happens when you tap a checkbox or a link | Change tap behaviour |
| `Model.kt` | What a note is, how titles, tags and links are found, and how notes are packed for the card | Rarely |
| `Features.kt` | Small helpers: flashcards, kanban moves, password generator, list continuation | Tweak a plugin's logic |
| `Vault.kt` | The encryption. Turns notes into scrambled bytes and back | Almost never; tests guard it |
| `PassVault.kt` | Stores the password for fingerprint unlock in Android's secure Keystore | Almost never |

## Following one action: tapping Save

A good way to learn the code is to follow one thing all the way through:

1. The **Save** button in the bottom bar is built in `buildUnsavedBar()` (MainActivity). Tapping it calls `trySave()`.
2. `startSave()` copies your notes, shows the save panel (`showSaveSheet`), and hands the slow encryption to a background thread called `worker`, so the screen never freezes.
3. When encryption finishes, the panel switches to "Hold your card to the phone" (`setSaveState(WAITING)`), and the cat's eyes widen.
4. You tap the card. Android calls `onTagDiscovered()`, which goes to `writeTag()`. That function only talks to the card; it never touches the screen.
5. The result comes back to `onWriteDone()`, which marks everything as saved, plays the success buzz, and shows the happy cat.

## Small things that are good to know

- **`dp(16)`** means 16 "density pixels", a size that looks the same on every phone.
- **`C.SOMETHING`** is a colour from the current theme, e.g. `C.GEM` (accent) or `C.AMBER` (cat-eye colour).
- **`snack("…")`** shows a short message at the bottom of the screen.
- **`newSheet()`** makes a panel that slides up from the bottom. Add things with `s.add(view)`, then `s.show()`.
- **`has('t')`** checks whether a plugin is on (letters are listed at the top of `Screens.kt`).
- Files marked "pure Kotlin" (`Model.kt`, `Features.kt`, `Vault.kt`) don't use Android at all, which is why the unit tests in `app/src/test/` can check them on GitHub without a phone.

## How updates install

`app/build.gradle.kts` signs every build with `app/notecard.keystore` and sets the version code from GitHub's run number. Android only installs an update when the key matches and the version code isn't lower, so don't delete or replace that keystore.

## Making a change safely

1. Make the edit on GitHub (or tell Claude what you want).
2. Commit. The **Build** workflow runs the tests and builds the app.
3. A green check means it built. A red ✕ means something broke; open the run to see the line it complained about.
4. Install the APK from the run's **Artifacts** and try it.
