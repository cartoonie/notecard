# Changelog

All notable changes to NoteCard. Versions match `versionName` in `app/build.gradle.kts`.

## [Unreleased]

### Added
- **Shrine 64, stage 3: the Burning Forge in 3D.** The second dungeon is now a single 3D place too, built of red brick with orange braziers, and its pits are full of lava. The lava glows, lights the rooms from below, and bubbles. Falling in costs a whole heart.
  - **The Great Forge**: a river of lava cuts the hall in two. Jump across on a stepping stone, or climb the hot rock in the middle for a chest.
  - **The Quench Pit**: the small key sits across a moat too wide to jump. Push the stone block into the lava and it cools into a step.
  - **The Bellows Hall**: strike the three orange crystals before the first one fades to open the way to the big key. There's a chest up on a ledge too.
  - **New creatures**: ember imps that hover and throw fire, and skeletons that wind up a heavy swing.
  - **The Cinder Smith**, as a proper 3D fight. Up close he brings his hammer down and a ring of fire runs out from it, so jump it. The hammer sticks in the floor afterwards, and hits then do double damage. From a distance he leaps at you, and a glowing ring on the floor shows where he'll land. Hurt him badly and embers start raining down.
  - A block pushed into a corner goes back to its starting place once you leave the room, so the puzzles can't get stuck. Fire no longer flies through walls.

### Fixed
- **The Flooded Caverns: you can reach the platforms now.** Jumping only worked standing still and couldn't carry you over water, so the island chest and the ledge in the west wing were out of reach. Now it works the way the old adventures did:
  - **Running at a low ledge** pulls you up onto it.
  - **Running off an edge over water** jumps you across.
  - If you miss and land in the water, you're put back where you last stood, for half a heart.

### Added
- **Shrine 64, stage 2: the Flooded Caverns in 3D.** The first dungeon is now one real 3D place you walk through, not a set of rooms. It's built from stone halls with flagstone floors, brick walls and blue braziers, plus flooded pits you can't swim in.
  - **Bars and doors**: barred doors lift when you clear the room. A locked door needs the small key from a chest. The guardian's great door needs the big key.
  - **A block puzzle**: push the stone block onto the plate to open the way. Push a block into water and it sinks, so you can walk across on top of it.
  - **A crystal cave**: strike every crystal before the first one fades.
  - **Hidden chests** of glimmers sit on ledges and an island, so look around with the camera.
  - **The Drowned Warden**, rebuilt as a proper 3D fight. It slams the floor to send out a shockwave, so jump over the ring. It sinks into the water and comes up under you, so keep moving. Hurt it badly and it starts calling up water spouts. Its health bar runs along the bottom.
  - Beating it sends you back up to the valley the way the other guardians do. Leaving mid-dungeon keeps your run, and you come back in at the caverns' entrance. The other three dungeons are still rooms until the next stages.
- **Shrine 64: the old-adventure look.**
  - **Menus and messages** are dark see-through boxes with white words: things you can get show in red, places in blue, and a bouncing arrow means there's more. Choices show a cursor you can move with a controller (up and down to move, A to pick, B to back out).
  - **Mossback's cart**: he holds up one ware at a time while the camera moves in to his cart. Flick left and right (or tap the arrows) to see the next, then Buy or Leave. The "choose one" gift after a guardian works the same way. This also fixes the stall running off the bottom of the screen sideways, where you couldn't reach Leave.
  - **New HUD**: hearts top left (ten to a row), your glimmer wallet underneath them, and what B, A and the yellow C buttons do right now at the top right. A red START at the top pauses. The wallet now matches what Mossback's stall shows.
  - **The touch buttons** use the old controller's colours: the sword is green, jump and roll blue, your item yellow, and the shield grey.
  - **Warmer, hazier skies** in the valley, a bigger sun, leafy textured treetops, grass and flowers swaying around you, and smooth-shaded characters (the wanderer has proper eyes now).
  - **A 3D title screen**: the valley at dusk with the camera drifting round it, the Shrine on its hill, and PRESS START.
- **Shrine 64, stage 1: the valley.** The Shrine is turning into a full N64-style adventure. Between the dungeons there's now an open 3D valley you run around in, with the camera following behind you. Mossback's camp sits in the middle with his cart, the fire and a tent; talk to him to shop. Dirt paths lead to the four ways down (the Flooded Caverns behind a waterfall in the west cliffs, the Burning Forge in the east, the Overgrown Temple to the south, and the Shrine of Seals on its hill), and each opens once the one before is mended. There are secrets to find, bushes to cut, signposts to read, and creatures by region. Days turn to nights, with stars, and worse things are out after dark.
  - **Textured, N64-style graphics**: soft filtered textures on grass, rock, brick and wood, smooth hills, and fog that melts into the sky.
  - **Fullscreen, either way round**: a run fills the screen; turn sideways for landscape, and portrait still works. Back pauses (music, rumble, rooms in 3D or flat, and Leave, which keeps your run).
  - **New controls**: a stick that comes to your thumb, plus Sword (tap to swing, hold for a spin), Jump/Roll (it becomes Talk, Open, Read or Enter next to things), Item (the boomerang) and Shield (hold to block). In the valley, drag the right side to look around; double-tap to put the camera behind you. In the dungeons, rolling dodges hits and the shield blocks.
  - **Controllers**: A jumps and rolls, B or X swings, Y uses your item, the shoulders and triggers guard, Start pauses, and the right stick turns the camera.
  - **Rumble** on hits, blocks, spins and landings: on the controller if it can, otherwise the phone.
  - A guardian's door now leads back up into the valley, healing you like the old rest stop did. Runs saved in the valley pick up at the camp. The dungeons are still room by room; they get rebuilt in 3D in the next stages.
- **The Shrine in 3D.** The dungeon is now drawn as a low-poly 3D world, in the style of the old console adventures: a camera that looks down into each room from behind and leans after you, brick walls with doorways you can see into (barred, locked, or glowing when open), bevelled stone floors, torches that actually light the room and flicker, sunken water that ripples, lava that glows and bubbles and lights everything near it, and thorns, ivy and ice. The wanderer is a proper 3D cat now (walking, swishing its tail, scarf flapping, hats from Mossback's cart, the pot lid on its back) with a sword that sweeps a trail when you swing and spin. Every creature and guardian has a 3D model: slimes and the slime king's crown, bats, skeletons, shades, snow puffs, crabs, ember imps, thornlings, the armoured beetle (which flips onto its back), the stone totem with its eye, the Drowned Warden sinking into the floor, the Cinder Smith's hammer, the Thornmother opening into a flower, and Gloamfang trailing smoke with ember eyes. Dark rooms are lit only by your lantern, so their eyes glow out of real darkness. Mossback has a cart with a striped awning by the campfire, and the goose follows you in 3D too. It's drawn by a tiny renderer written for the app (no libraries), at a low resolution and stretched to fit, which is where the old-console look comes from.
  - **View: 3D / flat** under the game switches back to the original flat view whenever you like (it's remembered).
- **Ocarina**, a new theme and a full takeover: the whole app becomes a fantasy adventure at twilight. Behind everything is a low-poly world (faceted mountains, rolling hills, a field, distance fog) whose sky follows the real time of day — dawn, day, dusk and night — with a little wisp drifting around and fireflies after dark. Panels are dark glass with gold borders and corner studs; headings are set in Cinzel (bundled, SIL OFL). The header is a place-name title card with hearts and glimmers; the tab bar is four gems (journal, map, satchel, camp). Notes are quest scrolls with wax seals (MAIN QUEST, COMPLETE, SEALED), checklist progress shown as hearts, and the storage meter is a MAGIC bar.
  - **Camp**, the home screen: a wandering cat by a fire who plays an ocarina now and then, a wisp to talk to, and a goose you should not tap eight times. A signpost, and a **treasure chest** with thirty curiosities to collect (A Slightly Bent Fork, Bottled Breeze, Boots of Mild Hurry…).
  - **The ocarina**: six rune stones to play it with and six songs, all written for this app. They change the world for a while — bring the morning or the night, start the rain, make the wisp dance, let the fire burn low, or switch the wanderer between kitten and grown cat.
  - **The Shrine**, a dungeon game: move with a stick, swing with the sword button (hold for a spin attack), and go room to room — fights that give you a key, block puzzles, crystal rooms that go dark if you're slow — with a guardian every fifth room (a slime king, an armoured beetle, a stone totem) and a new heart for beating one. Its own cave music, and different music for guardians.
  - Seventeen new achievements (275 in total).
- **Ocarina grows into a whole game**:
  - **Glimmers** are now a real currency, banked as you earn them: from the shrine, the chest (once a day), new songs, the pond, quests, and a few for opening and saving your card.
  - **Mossback's cart**: a travelling tortoise in spectacles who sells six hats and five scarves for the wanderer (they show up everywhere, even in the shrine), heart charms, a keen sword, quick boots, a pot-lid shield, a lantern, a bait pot, two better fishing rods, and a tent, a banner and a goose bell for camp. Something is a quarter off every day.
  - **The pond**: hold to wind up a cast, wait for a bite (not a nibble), tap to hook, then reel without snapping the line. Fourteen fish (and a boot), different by season, time of day and rain, with a fish log and size records. In winter you fish through the ice.
  - **Seasons**: the world follows the date. Snow on the fields, trees and camp in winter, blossom in spring, flowers in summer, falling leaves in autumn.
  - **The Shrine** has dark rooms (bring a lantern), ice rooms, rune altars that open only when you walk the right song, and two new creatures: the shade and the snow puff.
  - A **bestiary** of everything you've beaten, and an **adventure log** with fifteen quests, rewards, and ranks from Wanderer to Legend of the Road.
  - A short jingle when a card opens and a chime when you save; the home-screen widget shows the camp at the real time of day.
  - Fourteen new achievements (289 in total).
- **The Shrine becomes a story, played as a run**: *The Wolf Beneath*. Three seals hold a wolf of night under the shrine, and they're failing. Go down through **the flooded caverns**, **the burning forge** and **the overgrown temple** (four rooms and a guardian each), then face **Gloamfang** at the bottom. The story is the same every time; the rooms and the gear aren't.
  - Story scenes with pictures drawn in code, a prologue the first time, an intro for every chapter and guardian, and an ending. Tap to go on, or skip.
  - **Gear for the run**: eighteen pieces (a whetstone, a wide swing, thorn mail, an ember charm that leaves fire behind your spin, bomb pots, a frost charm, a glimmer magnet, a brave goose who bites things for you, and more). Pick one of three after every guardian, find them in treasure rooms and behind rune altars, or buy them from **Mossback**, who has set up a stall by a fire after each guardian. You can also bring one piece of his cart gear down with you, chosen under the game.
  - New gear at his cart: a **boomerang** (thrown with your spin) and a **firefly jar** (lifts you back up once).
  - Each chapter has its own look, music, creatures and hazards: water and cave crabs; vents that glow before they breathe fire, lava and ember imps; thorny floors, bushes to cut through and thornlings that spit seeds.
  - Four new guardians, each with its own trick: **the Drowned Warden** (slams, sinks, and comes up under you), **the Cinder Smith** (only hurt while his hammer is stuck), **the Thornmother** (cut her buds to make her open) and **Gloamfang** in the dark (make it lunge and crash, then strike; it gets worse twice, and then the goose steps in).
  - Strikes you can see coming, and a long health bar for every guardian.
  - Seven new achievements (296 in total) and a new quest.

### Changed
- The Shrine is harder but fair: you start every run with three hearts, hits hurt more the deeper you go, and hearts drop less often. Falling sends you back to the top. Your run is saved at every door, so you can leave and carry on later. Heart charms are gone from Mossback's cart; anyone who bought them gets their glimmers back.

### Fixed
- Crystals, pots and blocks no longer land in front of a door in the Shrine, and every room is checked so you can always get to the way out.
- The Shrine no longer crashes when your sword hits the slime king while it splits off a little slime.

### Changed
- **Issue One** is now a full takeover, like All Smiles: with it on, the whole app becomes a superhero comic book. Newsprint pages with printed halftone fades, inked panel borders with dot shadows, real comic lettering (Bangers and Comic Neue, bundled), a cover masthead for a header (No. 1, FREE, approved by the cat), a tab bar of comic panels (issues, scanner, gadgets, HQ), and the hero streaking past behind everything now and then. Notes are comic panels: an issue number in a caption box, the preview in a speech balloon, and stamps (COVER STORY!, THE END, TOP SECRET, to be continued…). The storage meter is a POWER bar that reads OVERLOAD when the card is nearly full. The front page has a splash page (tap and the hero swoops; sometimes the title shows up, late as always), The Daily Cape, Dad's corner, and a NEXT ISSUE teaser.
  - **Sky Patrol**, a new arcade game: drag to fly, catch the people falling, smash meteors and drones, grab power-ups (super speed, a force field, a team-up with the card cat, and Dad), and beat a villain every third issue (a robot landlord, a giant pigeon in a crown, and a brain in a jar). Title cards, MEANWHILE… interludes, combos, comic sound effects, and its own heroic theme music. Nobody gets hurt; people who aren't caught land in a dumpster, and they're fine.
  - A **costume lab** (six suits, five emblems, and a random codename that shows up across the theme) and a **letters page**.
  - Nine new achievements (258 in total).
- **All Smiles** is now a full takeover: with it on, the whole app becomes the office of a tiny company that makes people smile. Everything is redrawn — a cheap-company-website header with a scrolling marquee, a chunky hand-drawn tab bar (clients, lost & found, supplies, break room), wobbly ink-outlined panels with hard shadows, a hand-lettered font, and a soft, grainy photo-real sky behind it all, with hyperreal objects (an apple, a chrome ball, an eyeball, a coin) drifting past for no reason. The home screen is a front desk: two flat coworkers in a rendered room (ring the bell for confetti), a take-a-number dispenser that never quite gets to you, a days-without-an-incident sign, an employee-of-the-month frame, and network-style bumpers. Notes become manila client files with stamps (VIP, RESOLVED, IN PROGRESS, SHRED), and the storage meter is a SMILE-O-METER.
  - **Smile Rush**, a proper arcade game: sad people pop up in the windows of a brick building and you tap them before they give up. Rain-cloud people need three taps, gold ones are a bonus, and anyone who says they're good should be left alone. Combos, little hats and dogs falling from the sky, a cardboard-cutout boss who doubles your points while he's watching, a weird twist every other wave, network bumpers between waves, a sad trombone, and its own cheerful stock-ukulele music.
  - A **waiting room** with genuinely relaxing hold music, a clock that sometimes runs backwards, and a NOW SERVING sign that is not serving you; and **case files**, the old cheer-up cases, now with a client who brightens as you help.
  - Nine new achievements (249 in total).
- **Issue One** and **All Smiles** reworked to feel much closer to the shows that inspired them (still original — no names, characters, logos or likenesses):
  - Issue One goes blue-and-gold like a deconstructed hero book, with dramatic rotating narration boxes ("It started like any other Tuesday."), bigger splash-page impacts, and a patrol that now catches falling *citizens* with escalating captions. Kept wholesome on purpose — none of the source's gore; the stakes are real but the landings are soft.
  - All Smiles becomes a tiny two-person *company* whose job is making you smile: flat wobbly characters in front of oddly-smooth rendered backgrounds (that signature clash), an earnest round fellow and a deadpan cat, confetti, and a new **case** screen — absurd customer complaints, three ways to help, and anticlimactic "somehow it worked" payoffs with dry commentary from the cat.

### Added
- **Issue One**, a bold superhero-comic theme (the forty-second): halftone skies, thick comic panel borders, a caped cat flying patrol over the city (tap for an action burst like "KA-POW!"), a comet-trailed cat that loops the loop, and a **patrol** screen where you drag to catch falling kittens before they land (they bounce safely if you miss). Original throughout — no named hero, logo or likeness, and wholesome: a rescue, not a fight. Six achievements.
- **All Smiles**, a bright, surreal cheer theme (the forty-third): bright yellow, googly eyes and big grins, a face you poke for a shower of hearts, smileys drifting in the background and rolling across the screen, cartoon-outline panels, and **the nice machine** — a button that only ever says relentlessly kind things. Five achievements. (240 in total; 43 themes.)
- A home bridge for NoteCard Home, the optional launcher: it can wear NoteCard's theme (change it in either app and both follow) and show your streak, saves, achievements and card cat. Only apps signed with NoteCard's own key can use it, and it never shares anything from a card. Nothing changes if you don't use the launcher.

## [4.2] - 2026-12-01

### Fixed
- New APKs now install over the old app instead of failing. Builds used to be signed with a new random key each time; every build is now signed with NoteCard's own key (`app/notecard.keystore`) and gets a higher version code automatically, so settings, achievements and fingerprint unlock carry over.
- Fingerprint no longer pops up on a card where you chose "Not now".
- Wiping a card updates the home-screen widget.
- Holding a finger on the cat no longer blocks scrolling until petting starts.
- The Settings footer shows the installed version.
- Panels with a text box (naming a card, links, change password, kanban "+ Add") now sit above the keyboard instead of behind it, and a tapped text box scrolls into view with the button under it.

### Changed
- A terminal-style look: sharper corners, monospace titles, labels, tags and buttons, `~/` before screen titles and a slowly blinking cursor.
- A calmer app: no pulsing dot, softer colours for changes that aren't saved yet ("Not on the card yet"), the "no password reset" note only at setup, and relaxed wording throughout.
- Weak passwords show amber, not red. Red is kept for real danger (wiping, deleting, errors).

### Added
- The cat: glowing eyes in your theme's eye colour that blink, watch for your card, squint at a wrong password and smile when a save works. They appear on the home screen, the lock screen, the save panel, the empty notes list and the tutorial.
- A little cat voice in messages ("Saved. Purr.").
- A sixth theme, **Worship**, in a new ritual style: serif type, an original cat-eye sigil as the logo (slowly turning behind the cat on the home screen), candle-flame eyes that flicker, gold borders, and its own wording ("Your offering has been received.", "Sundown. The ritual hour approaches.").
  - **The altar** (tap the sigil, the altar button on the home screen, or Settings → Look): hold to light four candles, one each for Vessel, II, III and IV. Once they're lit you get tonight's offering, a song to listen to, picked from the ones you haven't heard yet. You can also tick off all four studio albums song by song and read a little of the lore. The candles burn down overnight.
  - Achievements take song titles in Worship (The Summoning, The Offering, Chokehold, Vore, Euclid, Are You Really Okay?…), plus four from the altar: The Ritual, Sundowning, Even in Arcadia and No encores.
  - Only song and album titles and facts are used. There are no lyrics, logos or artwork.
- A seventh theme, **Merseybeat**, and the first light one: 60s cream paper, ink-black text, mod teal and tangerine cat eyes, condensed 60s type, a cat-eared record as the logo, and its own wording ("Pressed. Smashing!"). Status-bar and navigation icons turn dark on light themes, and themes can set their own success and danger colours so text stays readable.
  - The cat wears a mop-top.
  - The home screen: the record turns behind the cat (tap it to give it a spin) and a **Penny Lane** street sign hangs below. Your card's name shows on a street sign too.
  - Near full, the card meter says "Carry that weight".
  - A yellow submarine sails past under the Penny Lane sign and under your notes, bobbing and trailing bubbles. Tap it and it pings back (that's the Yellow Submarine achievement).
  - Pinned notes become strawberries, under a "Forever" heading.
  - Song titles throughout: "Here comes the sun" in the morning, "Help!" for a wrong password, "Recording at Studio Two" while saving, "Hello, goodbye" after a wipe, "Two of us now" after a backup, a yellow submarine when search finds nothing, "Golden slumbers" on the widget at night, and a Help! section in Settings with the magical mystery tour.
  - Achievements take song titles in Merseybeat (Love Me Do, Paperback Writer, Eight Days a Week, Blackbird…), plus five you can only find there: Strawberry Fields Forever, Penny Lane, Abbey Road (10 saves in Merseybeat), Revolver and Yellow Submarine.
- An eighth theme, **Paper**: a light theme that looks like an e-ink reader. Grey paper and soft black ink with only a hint of colour, serif type everywhere (notes included), paper grain and a slight blur, dithered cat eyes that redraw a few times a second, no ripples or slides, and an e-reader page turn (a quick dark-light flash and a faint ghost of the last screen that fades away). The flash can be turned off in Settings → Look. Grain, blur, flash and ghost are all adjustable in `Personality.kt`.
- A ninth theme, **Christmas**: a pine-green night with snow drifting behind the app, a string of twinkling lights under the title (tap them), a cat in a Santa hat, a cat-eared bauble as the logo, and a countdown in sleeps on the home screen. Save becomes **Wrap**, a wrong password puts you on the naughty list, and achievements get festive names (Silent night, Seven swans a-swimming, The naughty list…), plus three of its own: Merry and bright, All is bright and Christmas Eve. Snow can be turned off in Settings → Look.
- A tenth theme, **Disco, Occasionally**: a light disco-pop theme in pearl and silver with hot pink, after the 2026 album's glitter-ball era, with nods to the earlier ones.
  - The cat has odd eyes, one pink and one blue, and wears a pink feather boa. Script titles and a cat-eared disco ball as the logo.
  - Silver, pink and blue glitter twinkles behind the tabs (Settings → Look → Glitter).
  - The home screen has a disco ball turning above the cat, catching the light; tap it to spin it up. Underneath: "treat people with kindness" over a rainbow ribbon.
  - **Keep Driving:** a little pink convertible cruises along the bottom of the home screen and under your notes, the odd-eyed cat at the wheel, its boa streaming behind and music notes drifting up. Tap it and it honks back with hearts (the Keep Driving achievement).
  - Saves are sealed with a lipstick kiss instead of a tick ("Sealed with a kiss." / "Kiss all the time. Save, occasionally.").
  - Card names are printed on concert ticket stubs, pinned notes become cherries under "Adore You", the storage bar is a slice of watermelon, and an empty search turns up just watermelon sugar.
  - Song titles throughout, old and new: "Daylight", "Ready, steady, go", "Late night talking?", "The waiting game", "Sign of the times", "As it was", "Together, together", "Are you listening yet?".
  - Achievements take song titles (Sign of the Times, Golden, Matilda, Fine Line, Paint By Numbers, Coming Up Roses, Are You Listening Yet?…), plus eight of its own, including Aperture, Lights Up, Dance No More and Kiss All the Time.
  - Only song and album titles: no names, lyrics, likenesses or artwork.
- An eleventh theme, **Shine On**: a 70s space-rock theme. Deep-space black, starlight text and violet light, with thin, widely spaced titles.
  - The cat's eyes drift slowly through every colour (Any Colour You Like), with a few stars twinkling round its head. A cat-eared moon is the logo.
  - Stars drift behind the tabs, with the odd shooting star (Settings → Look → Stars).
  - The home screen has a moon behind the cat, slowly turning, its dark side creeping across. A pig balloon floats by on a string under the greeting and under your notes; tap it and it wiggles (Pigs on the Wing).
  - Pinned notes become diamonds under "Shine On", and the storage meter is a wall of bricks ("Another brick in the wall" when it's nearly full).
  - **The dark side** (a secret screen: the moon knows the way; once found it's also in Settings → Look): a laser light show over the moon (tap to change colour, drag the moon to spin it), a focus timer called Time (5 to 50 minutes, keeps the screen on, buzzes at the end), and liner notes with a few facts.
  - Song titles throughout: "Breathe", "Hey you", "Welcome to the machine", "Is there anybody out there?", "Wish you were here", "Us and them", "Comfortably numb".
  - Achievements take song titles (Astronomy Domine, Money, Echoes, One of These Days, Comfortably Numb, Brain Damage, Any Colour You Like…), plus six of its own: Shine On You Crazy Diamond, Pigs on the Wing, The Dark Side of the Moon, The Great Gig in the Sky, Learning to Fly and Time.
  - Only song and album titles and facts in our own words: no band name, lyrics, logos, likenesses or album artwork.
- A twelfth theme, **Furtiger Aero** (a cat pun on the glossy, sky-blue look of mid-2000s tech), and a full rework of how the app is drawn while it's on:
  - **Glass everywhere.** Cards, settings groups, panels, text boxes and the bottom bars are frosted glass with a gloss across the top and a white rim; buttons, chips and the + button are glossy capsules and orbs that glow from below; the selected tab is a glossy pill. Corners are rounder and titles glow softly.
  - **A sky behind every screen**: a gradient from deep sky to a white haze, the sun's glare and lens-flare rings, ribbons of light sweeping across, clouds drifting, a glossy green hill and bubbles rising. It holds still behind the editor (Settings → Look → Bubbles and clouds turns the motion off).
  - **The cat** sits in a soap bubble on the home screen (tap it: it pops and blows again). Its eyes are glassy orbs with a gloss cap, reflected in a glossy floor. The logo is a cat-eared aqua orb, and saves end with a glossy green orb and a white tick.
  - A fish swims along a strip of water on the home screen and under your notes (tap it to say hi). Pinned notes are water droplets under "Favourites", and the storage meter is a glass tube filling with liquid, bubbles and all.
  - **The aquarium** (home screen or Settings → Look): fish that wander, chase and eat the food you drop, plants swaying, light shafts, a bubbler whose bubbles you can pop, a lights-off night mode where the fish glow, and a desktop-gadget glass clock with today's date and a forecast that's always clear skies.
  - Friendly words ("Saved! Crystal clear.", "Oops! That's not this card's password.", "Card wiped. Fresh as morning dew.") and achievement names (Hello, World; Clear Skies; Cloud Nine; Screensaver…), plus seven of its own: Glass Act, Pop!, Bubble Wrap, Gone Fishin', Aquarist, School of Fish and Night Swim.
  - Its own app icon and a sky-and-bubbles widget. All artwork is original: no operating-system logos, wallpapers or icons.
- A thirteenth theme, **Backrooms**: the internet's endless yellow office.
  - Mono-yellow wallpaper behind every screen, with damp stains, a dim vignette and lights that stutter now and then (Settings → Look → Flickering lights; they hold still in the editor). Plain office type, carpet-brown text and pale fluorescent cat eyes.
  - A fluorescent light fixture hums under every screen title; tap it and it flickers off and on (Hum-Buzz).
  - The home screen is a hallway in perspective that you slowly walk down forever: yellow walls, a tiled ceiling with light panels, carpet, the odd doorway, and the cat's eyes waiting where it fades into the dark.
  - **Noclip** (a secret: tap the hallway five times quickly; once found it's also in Settings → Look): walk through the rooms in first person, drawn like an early-90s shooter. Drag up to walk and sideways to turn, or use the buttons. A map in the corner fills in as you explore. Find the green exit sign to go a level deeper, and each level looks different.
  - Exit signs for pinned notes ("Marked on the wall"), a fluorescent tube for the storage meter, a cat-in-a-doorway logo and app icon, and a wallpaper widget.
  - Uneasy wording ("That door doesn't open.", "Card wiped. Nothing here but carpet.", "No “…”. Just more rooms.") and achievement names (Level 0, Mono-Yellow, Lights Always On, Wrong Turn…), plus six of its own: Damp Carpet, Hum-Buzz, Noclip, Exit Sign, Deeper and Wanderer.
  - Built from the general idea only, in our own words and drawings; nothing is taken from any particular story, game or video.
- A fourteenth theme, **Ludicrous Speed**, a tribute to a certain 1987 space-movie parody, built from its running gags.
  - Deep space with gold controls, condensed slanted 80s-poster titles, red-gold cat eyes and a plaid cat logo.
  - Stars stream out of the middle of the screen (Settings → Look → Warp stars; they hold still in the editor).
  - The home screen has a speedometer behind the cat: sub-light, light, ridiculous, ludicrous. Tap to go faster; the stars speed up, and past ridiculous the whole screen goes plaid for a moment. A camper van with stubby wings and a rocket flies across; tap it and it punches it, trailing plaid.
  - Pinned notes are cans of fresh air, the storage meter is an air gauge ("Running out of air"), search is "Comb the desert", and saves happen "at ludicrous speed".
  - **The cockpit**, behind an **air shield** keypad (home screen or Settings → Look). The combination is the one an idiot would have on his luggage; three wrong tries give a hint. Inside: a viewscreen and throttle, canned fresh air to open, and a self-destruct button you hold, which counts down and then turns out to be out of order.
  - Achievement names (Prepare Ship, Light Speed, Ridiculous Speed, Merchandising, Wrong Combination…), plus seven of its own: Smoke If You Got 'Em, Ludicrous Speed, Gone to Plaid, Road Trip, 1-2-3-4-5, Fresh Air and Out of Order.
  - A fan tribute using only short nods to the film's gags: no characters, names, logos, likenesses or footage.
- Four more themes:
  - **Riced**: a riced tiling desktop. Pastel-on-dark colours over a soft gradient wallpaper, every panel a window with a mauve-to-blue border, `~/` titles with a blinking cursor, and a status bar at the top of each tab whose numbered workspaces are the tabs (tap to switch), with the card's fill and the time. The home screen is a fastfetch readout with an ASCII cat and colour blocks; the storage meter is an ASCII bar. **The terminal** runs a pretend shell: `ls`, `cat`, `grep` and `wc` on the open card, `fastfetch`, `pacman -S` and `yay`, `sudo`, `theme` to switch themes, `catsay`, `fortune`, `ping`, `sl` and more. It keeps nothing: the scrollback is in memory and cleared when you leave. Six achievements, including I Use Arch, BTW and Make Me a Sandwich.
  - **Old School**: an old-school fantasy MMO. Brown stone panels with studs, orange titles and yellow labels with hard shadows, a minimap with the cat in the middle (tap it for a red marker), XP drops on every save, and skills that level to 99 on the classic XP curve, worked out from what you already do: Notecrafting (saves), Taming (pets), Cardcasting (card taps) and Woodcutting. The storage meter is a 28-slot pack. **Skills** shows your levels and has a tree to chop: logs fill your pack, then you bank them. Six achievements, including Halfway There (level 92) and Maxed.
  - **Deep Dig**: space dwarves mining. A cave wall behind the app with glowing crystals and drifting dust, a pitch-black cave on the home screen that you light by throwing flares, crystal pins, an ore-bin meter and "Rock and stone!" on save. **Mining runs**: dig rock (it cracks as you go) for ore and the odd gem, squash bugs before they bite off your ore, and call the drop pod to bank it and go deeper. Six achievements.
  - **Dual Screen**: a silver two-screen handheld. The home screen's top half is a pixel-art top screen with the cat on a hill, drifting clouds and a pixel clock (tap the cat to poke it, hold to pet it), then a hinge, with the app below as the touch screen. Pixel stars for pins, a pixel meter, and **doodle chat**: draw on lined paper and send it to the log (kept only until you close the app). Four achievements.
  - All four have their own icon, logo and wording, and themed names for the existing achievements. Original art and words only: no game's names, logos or assets.
- Three more themes:
  - **Vintage**: sepia and typewriters. Aged paper with a vignette, film grain and the odd scratch; typewriter type for titles and serif text; a typewriter on the home screen that types little memos to you, its paper sliding with the carriage (tap for a carriage return and a ding); postage-stamp pins; a ruler for the meter. **Telegraph**: tap the key for a dot, hold for a dash, pause and the letter prints; a Morse chart underneath.
  - **Sunday Funnies**: the comics page. Halftone newsprint, every panel inked with a thick black border, condensed hand-lettered capitals, and a daily three-panel strip on the home screen starring our own black cat, with eight original strips (tap for the next; read them all for Sunday Edition). Comic-burst pins and a row of inked panels for the meter.
  - **Kawaii**: blossom-pink pastels with cherry blossom falling behind the app (Settings → Look → Cherry blossom), a rounded font, onigiri pins and a bento-box meter. An original mascot, **Mochi**, a cat-eared rice cake who bounces on the home screen, squishes when you tap it and says something nice in Japanese with a translation. **Fortune slip**: draw an omikuji once a day, from great blessing to bad luck (which you can tie to the tree).
  - Thirteen achievements of their own, plus themed names for the rest. Original characters, drawings and words only.
- Five more themes:
  - **Other Side**: a dark storybook. Faded gold damask behind the app, italic serif titles, a moonlit storybook window on the home screen with fireflies and the cat at the bottom, capsule pins and a blister-pack meter. Tap the pill bottle and for thirty seconds everything shows its other side: the damask turns red, eyes blink in the dark, the moon goes red and the tree goes bare.
  - **Test Chamber**: a white test facility run by a polite, passive-aggressive computer (original lines). Panel walls, two portals on the home screen with a ball falling through them forever (tap to swap), an indicator-light meter, test-box pins. **Testing**: drag the box onto the button; the door opens and the chamber number goes up.
  - **Limited Drop**: a loud merch shop. Black with neon pink and lime, a sticker-bombed background, and today's shirt on a swinging hanger with a countdown to midnight; tap it to add it to the cart. The meter shows stock running out as the card fills. **Design lab**: pick a colour, a graphic and a slogan, then drop it (it sells out instantly).
  - **64-Bit**: the first 3D era. A twelve-polygon cat head spinning in real 3D over a scrolling, foggy checkerboard (drag to turn it), scanlines, a 123-page save meter and faceted star pins. Now and then it glitches until you blow on the cartridge.
  - **Yet Another Theme**: the theme about there being too many themes. A quilt of every theme's colours, a logo borrowed from a different theme each time, a **theme slot machine** (three of a kind switches you to that theme, with a way back), a meter made of every theme's colour, and **settings for this theme**: seven switches that do nothing on purpose, and one button that really switches to a random theme.
  - Sixteen achievements of their own (120 in total), themed names for some of the rest, and their own icons. Original art and words only: no game's, studio's or company's names, logos, characters or assets.
- Ten more themes, built on a new registry (`Looks.kt`) where a theme simply describes its logo, pins, home-screen picture, meter, background and words:
  - **Geode** (a dark crystal turning in the light), **Coffee Shop** (latte art and steam), **Vaporwave** (a striped sun over a pink grid, a wireframe cube, katakana), **Garage Rock** (an amp stack and 90s alt-rock song-title nods), **Toolpath** (a blueprint and a machine engraving the cat as its G-code scrolls), **Campfire** (night woods, fireflies and a fire to poke), **Deep Sea** (marine snow, a jellyfish and a glowing lure), **Arcade** (a high-score board from your stats and a playable Snake game), **Cottage Garden** (butterflies and a plant that grows with your saves) and **Rainy Day** (rain on the window, thunder, a steaming mug).
  - Twenty-three achievements of their own (143 in total) and their own icons. Original art and words only.
- The ten newest themes, brought up to the detail of the others:
  - **Each has its own screen**, opened from the pill under the greeting or Settings → Look: a **crystal grower** (Geode), a **barista shift** with fourteen drinks to build and serve (Coffee Shop), a **mixtape** that really plays (Vaporwave), a **jam session** rhythm game with a crowd (Garage Rock), a **G-code sandbox** that runs and draws your program (Toolpath), **marshmallows** to toast (Campfire), a **dive** to the bottom of the deepest trench with a creature log (Deep Sea), a **garden bed** that grows in real time (Cottage Garden) and a **foggy window** to draw on, with a rain setting that also changes the rain behind the app (Rainy Day). Arcade's Snake gets golden fish, pausing and sound.
  - **Something drifts by** under the greeting and under the notes: a crystal cluster, a mug sliding down the counter, a chrome dolphin, the band's van, a cutting gantry, the cat in a canoe, a whale, a pixel UFO, a little pink snail and a paper boat. Tap them.
  - **Their own panels**: chamfered crystal edges, dashed menu cards, neon borders, gaffer-tape gold, blueprint squares, bark brown, deep-sea glow, arcade neon, soft garden edges and rainy slate.
  - **Their own words nearly everywhere** (setup, locked cards, saving, backups, burned notes, a full card, search, the widget) and **their own names for every standard achievement**.
  - **Sound**, for the screens that need it: chords, drums, bells, rain and thunder, all made in code (no sound files) and only while that screen is open.
  - Forty new achievements (183 in total).
- **Long Beach**, a thirty-seventh theme and a nod to 90s Long Beach ska-punk and dub. Sand-and-sea colours with a warm glare, waves and gulls behind the app, two-tone checkered panels, a sunset-beach logo and surfboard pins.
  - The home screen: a sunset over the water with a pier, gulls, a palm, the cat on a striped towel and a dalmatian. Tap to throw the ball and it fetches it ("Fetch"; ten times: "Good Dog").
  - The cat kickflips along the boardwalk under the greeting and the notes.
  - **Sound system**: an original one-drop riddim made in code, on four channels (drums, bass, skank, organ) with live meters and pumping speakers. Tap a channel to mute it; hold ECHO to throw it into a dark, repeating echo, SIREN for a dub siren, DROP to strip it back to drums and bass.
  - Song titles in the wording and achievement names (What I Got, Santeria, Doin' Time, Wrong Way, Badfish…). Titles only: no lyrics, logo, artwork, names or likenesses, and the band isn't named.
  - Nine achievements of its own (192 in total).
- **ASMR Mom**, a thirty-eighth theme: a parody of soft-spoken "personal attention" ASMR videos, starring a doting mom.
  - Soft pinks and lavender with drifting bokeh behind the app, stitched panels, a fluffy cat-microphone logo and heart fridge-magnet pins (pinned notes go "on the fridge").
  - Everything is whispered in lowercase: "saved… good job, sweetie…", "did you drink water today?…", and the widget's "you never call…".
  - The home screen is the set: a ring light, fairy lights, REC and viewer counters, and the cat as the fluffy windscreen on the mic. Tap it for tingles and a whisper. A little cloud drifts by saying shhh.
  - **Tingle board**: a fake ten-hour video with captions and a tingle meter, eight triggers made in code (tapping, crinkles, brushing, shhh, page turn, rain stick, wood blocks, water drops), a Subscribe button, and a comment section. Leave it quiet long enough and you fall asleep.
  - Eight achievements of its own (200 in total).
- **The theme picker explains itself**: every theme has a line saying what it is, and they're grouped (Classic, Music, Games and toys, Screens and tech, Places and moods, Stories and strange, Just silly).
- **Little Door**: a spooky-sweet storybook house. A small door in the wallpaper opens onto a glowing tunnel and the cat slips through; a dragonfly lights up like a lamp; and on **the other side**, search a dark room by flashlight for three keys while the house insists it's nicer here. Original characters and story.
- **Bricks**: snap-together toy bricks. Studded panels, a cat that builds itself brick by brick, a brick car that falls apart, and a **building plate** with eight colours and four sizes that snap onto whatever's below.
- **Blocks**: a blocky voxel world. Day and night, a pixel cat and bat, and **the mine**: dig down, craft a torch and stone, iron and diamond picks, and reach bedrock. Original pixel art; no names, creatures or textures from any game.
- Twenty-three achievements for the three (223 in total).
- **Friends, optional and fully offline** (Settings → Friends; off until you turn it on):
  - Pick a name, and a small profile goes onto the cards you save to (44 bytes for a five-letter name, after the notes, in a record older versions ignore). Show your theme and achievement count, or don't.
  - Add a friend by holding their card to your phone. Only their profile is read; their notes stay locked. Your friends list stays on your phone.
  - Leave a friend a note of up to 140 characters on their card, sealed so only they can open it and only you could have written it. It takes 26 bytes plus the compressed text, and you're asked before replacing one already waiting.
  - Notes from friends appear at the top of your notes when you unlock the card; clear one and it comes off at the next save. They're never stored on the phone.
  - Notes always come first: if a save is tight, a friend's note is left off, then your profile.
  - People updating see a short note about it once; it's also a new page in the tour. Six achievements (229 in total).
- **The widget looks like your theme** in every theme now: the theme's own background picture or colour and the scene that drifts behind the app (frozen mid-drift), its logo by the title, and the text on one of its own panels. It also counts your friends, and says when a friend's note is waiting on your card (just who it's from, never the note).
- **Friends wear their themes**: each friend shows the logo of the theme they use, the friends screen is named for your theme (the band, the regulars, player 2s, the pod…), and a waiting note shows who it's from by their logo.
- **The app icon matches the theme**, like the widget: each theme has its own icon (the black cat in that theme's colours, the sigil, the record, the bauble, the disco-ball cat). It changes when you leave the app. Turn it off in Settings → Look. After this update the icon may drop off your home screen once; add it back from the app drawer.
- **Automatic releases.** Every change merged into `main` is built, tested and published on the Releases page with its APK and notes on what changed, so Obtainium (or you) can always grab the newest version. See "Updates" in the README.
- **More room on every card.** Notes now use **Purr**, NoteCard's own compression built for short notes, plus a slimmer encryption header (29 bytes instead of 45). Typical notes take about 40–50% less space than before, which on a 1K card means roughly half as much text again. Purr arrives already knowing how English and notes look (primed with public-domain books and note-shaped text in the card's own format), so it doesn't waste a short card learning. Every save is unpacked and checked before writing, and plain deflate is used if it's ever smaller. Old cards open as before and move to the new format on their next save.
- Fixes: filter chips (All, #tags) had lost their side padding, and the glow around the cat's eyes got cut off into a box at the edges; it now fades out in an oval that fits. Snow never falls behind the editor, theme-switch achievements show in the new theme's words, and a wipe can't leave the unlock button stuck.
- **Backup cards:** Settings → This card → Back up to another card clones the card (same encrypted bytes, same password) onto a blank card. It only ever overwrites blank cards or earlier backups of the same card. Settings shows when the last backup was made and whether a newer save isn't on it yet.
- **Named cards:** give each card a name (when setting it up, above your notes, or in Settings). Names live on the phone only.
- **Per-card fingerprint unlock:** each card keeps its own saved password, so a new card no longer clashes with your old one. The single password from 4.1 moves to the card it opens.
- **Pet the cat:** touch and hold its eyes for happy eyes and a purr. A quick tap makes it blink.
- **Home-screen widget:** the cat in your theme, your streak, saves and achievements, and a quiet backup nudge when a card's backup is a week behind. Its face changes through the day (sleepy at night, happy after a save, bored if you've been away). Tap it to open NoteCard. Long-press your home screen → Widgets → NoteCard cat.
- **Card cat (optional card plugin, off by default):** adopt a cat that lives on the card in about 20 bytes. Feed it now and then; it never dies, it just gets grumpy and then sulks. Its mood shows on the Notes tab and on the widget. Turning the plugin off lets it go at the next save.
- **Achievements:** 20 of them, from "Hello, cat" to "Night owl" and "Nine lives". See them in Settings → Look.
- `Personality.kt`: one file with the colours, corners, fonts, cat settings and the app's words, editable on GitHub.
- `docs/CODE_TOUR.md`: a plain-English guide to the code.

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
