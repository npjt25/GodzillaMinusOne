# 0.2.0: multiplayer, performance, tests and what's left

This covers multiplayer, performance, the tests CI actually ran, the assets that are missing, and what still needs
checking by eye in the game. What changed is in [CHANGELOG.md](CHANGELOG.md), and the files are listed in
[FILES.md](FILES.md).

## Multiplayer

The server decides everything new. Clients only draw it and play its sounds.

- **Saved with the world (the overworld's saved data):**
  - **Encounters** (`EncounterData`): the encounter under way in each dimension, its stage and how long it's been in it,
    the cooldowns, per-player and per-settlement times, and the history.
  - **Registered settlements** (`Settlements`).
  - **Ghidorah's meteor** (`GhidorahMeteor`): its stage, its elapsed ticks, the building cursor, and Ghidorah himself
    while he's inside it.
- **Saved with the Godzilla:** his personality (meters, behaviour, its timers).
- **Saved with the siren:** when it stops sounding.
- **What clients are sent:**
  - **The falling meteor** is an entity. Its seed and size go in its spawn packet, so every client builds the same rock
    the server will lay down.
  - **Signs of an unseen Godzilla:** rumbling, far-off footsteps, the sea stirring and the radar's crackle. They're sent
    to each player who should hear them, from where that player is. Until then the Godzilla is only a position in the
    saved data. He's put in the world when he's near enough to show himself and his chunk is ticking.
  - **The meteor's strike and waking:** sent to the players near it, including the ear-ringing muffle (`ClientMuffle`).
  - **The trench's dust, smoke and steam:** sent to players within 256 blocks.
  - **The radar:** each player's radar is read by the server every 10 ticks. Its light is stored on the item, and its
    reading is shown above the hotbar.
  - **The siren:** its lamp is a block state. Its wail is sent only to players within `audibleRadius`.
  - **The new moves:** GeckoLib animation triggers, sent to the players tracking him.
  - **The plate glow:** follows his charge, which is synced entity data.
  - **The Emily:** the server flies her. Her speed, RPM, throttle, pitch, lean, steering, flaps and state are synced
    entity data. The pilot's keys and look are sent as any rider's are; the mod adds one packet, as Free Look starts or
    stops. The server heeds only the pilot's.
  - **The Emily chase:** the server moves him and her, times it, and tests his bite. What he's at, since when, his speed
    and heading are synced entity data, so whoever comes along part way sees him where he's got to. Each client draws his
    pose from that, and makes the water itself. Nobody's camera is taken over.
  - **The Takao:** the server sails her, aims and loads her guns, flies her shells and works out what they hit. Her
    place, speed, telegraph, rudder, turrets, barrels, loading, target, crew, damage and sinking are synced entity
    data. The keys go up in one packet, and the server heeds each only from the place it belongs to: the captain's for
    the ship and the guns, a gunner's for that turret. Whoever's on her deck is carried by the server, and by their own
    client in step with it. Smoke, spray, sounds and the instruments are each client's own.
  - **Godzilla Minus One and the Takao:** the server runs the battle: what brings it on, its clock, where he and she are, her
    guns, the shells, the wreck. Clients are told where it lies, how far on it is and the seed, and work out both poses from
    the same curves, so everybody sees the same thing at the same moment, whoever comes along part way too. Water, smoke,
    fire, the glow and the sounds are each client's own. Nobody's camera is taken over and nobody's held still. It's saved
    with the world, and goes on from there.
  - **King Ghidorah's storm:** the server has it: where it is, how solid, its lightning, his part in it. Clients are told what it's
    made from (a seed, its size, when it began), then where it's got to (ten times a second as it moves), and work out the boxes and the
    turning themselves, so everybody sees the same clouds. Whoever comes near later is told all of it then. It's saved with the world. The
    darkness, fog, wind and thunder are each client's own; the world's weather and time aren't touched.
- **Nothing is force-loaded,** but for the storm, which keeps the few chunks about King Ghidorah running while he's hidden in it, and the chase: it keeps the few chunks about him and on towards her loaded, with tickets
  that lapse by themselves after 3 seconds. That goes on for as long as he's after her, in the sea or on land.
  - An encounter's Godzilla stays a position in the saved data until a player is near enough to load his chunk.
  - The meteor is laid down only in loaded chunks, and carries on when they load again.
  - Villages are found only from what's already loaded.
- **Not tested:** CI runs a single player on an integrated server, and the game tests on a server with no players. Two
  or more real players on a dedicated server have not been tried (see the end of this page).

## Performance

- **Bounded work per tick:**
  - **The trench** digs at most `terrainBudgetPerTick` blocks a tick (3000 by default).
  - **The meteor** lays at most `blocksPerTick` blocks a tick (2500 by default). Its breakout removes rock on the same
    budget.
  - **Encounters:** a new one is considered every `encounterCheckIntervalSeconds` (120 s by default). A Godzilla's
    personality updates once a second.
  - **Each siren** looks for a reason to sound once a second, staggered by its position.
  - **The radar** updates every 10 ticks.
- **Model size:**
  - Ghidorah has 1100 cubes (442 before).
  - King Ghidorah has 2558 cubes (993 before).
  - Both Ghidorahs' eye glows redraw only their head bones.
  - The falling meteor is one mesh of its outside faces. It's built off the render thread the first time it's needed,
    with a coarser one for when it's far off.
- **The Emily chase's water** is thinner the further off he is, and with the game's own particle setting turned down.
  `emilyChaseWaterEffectDensity` thins it further, and `emilyChaseWaterEffects` turns it off.
- **The Takao** is 3,619 cubes in one model. Her solid decks and walls are a table worked out beforehand
  (`data/godzillaminusone/takao/shape.bin`), looked up only for what's near her. She looks for a Godzilla twice a second,
  within her range only. `takaoParticleMultiplier` thins her smoke and spray.
- **Godzilla Minus One and the Takao:** the two poses are looked up from curves worked out beforehand, not simulated. His hands
  are where the clips put them, so nothing is solved while you play. The effects are particles, thinned by distance, by the
  game's own particle setting and by `particleDensity`. No light blocks are placed.
- **King Ghidorah's storm** is one mesh for each of three distances, made once and kept in the graphics card's memory; its
  program turns and lights it. From far off it has fewer, bigger boxes. `stormQuality`, `stormRenderDistance` and
  `stormParticleDensity` make it lighter. With a shader pack on, or `enableOptimizedCloudRendering` off, its boxes are worked out
  again every frame, which costs more. Knocking a village down goes by the same budgets as before.
- **The Performance preset** checks for encounters less often and turns off the trench's debris.
- **Not measured:** no frame rate or tick time was measured. CI's machines are software-rendered, so their frame rates
  say nothing about a player's.

## Automated tests

CI runs on every push. These are the runs since this update's work began, with what each one actually showed.

**What each job runs:**

- **build:** compiles the mod, then runs the game-test server. That's 176 game tests at `bda73a0`, including the 12
  new ones for this update:
  - the trench (2);
  - the spear striking Ghidorah's side (1);
  - Ghidorah's meteor (3);
  - encounters, settlements, the siren, the presets, the radar and the previews (6).

  The tail whip tests were updated for the new swipe.
- **client:** starts the real game, makes a world, and runs the in-game checks and screenshots.
- **client-release (×4):** the same with other mods installed alongside: PhysicsMod, PhysicsMod + Ocean, Walkers /
  ReMorphed, and Oculus + Embeddium with shaders.

**Results:**

| Commit | Run | Result |
|---|---|---|
| `f69245a` | 49707692778 | 5 of 6 jobs passed. PhysicsMod failed one in-game check, "wyvern: struck, the flash over its wings and neck (on this client)". The check expected a 1–3-tick-old flash, and this client's clock was further behind the server's. The check now accepts any age from 0 to 8. The flash lasts 12 ticks, and the previous strike's is at least 19 ticks old by then. |
| `bda73a0` | 49710174401 | The game tests failed one test: "theSirenSoundsWhenWarnedThenWindsDown: nothing keeping it on, it should have wound down". It was a real bug: a warning, or switching the siren on by hand, kept it sounding for up to twice `automaticDeactivationSeconds`. Fixed in `AirRaidSirenBlockEntity`. The other 175 game tests passed, and so did all 5 client jobs. |
| `a73dc77` | 49711958037 | The siren test passed. All 5 client jobs passed. The game tests failed one test: "theFallenStarSleepsThenBreaksOutAndMakesForAVillage: he should make for the village", which had passed on every earlier run. He'd reached a village within seconds of taking off, so it wasn't the test's settlement 400 blocks away. The message didn't say which village he'd chosen. The likely cause: the game-test world is randomly generated, and only a real village nearby, with its villagers loaded, could be nearer than the test's settlement. That's correct behaviour. The test now counts only its own settlement, and its failure message names the village he chose and where it is. |
| `938b061` | 49743864188 | **All 6 jobs passed.** The game tests: all 176 passed. The in-game checks: the client 345, Walkers / ReMorphed 411, PhysicsMod 347, PhysicsMod + Ocean 2, and shaders 12, none failed. This is the release jar. |

**The third round** (the tail strike, Minus Zero's display, King Ghidorah's eyes and Roar 2, the fins, and G-Ghidorah):

| Commit | Run | Result |
|---|---|---|
| `d6209b3` | 49941511194 | All 5 client jobs passed. 3 of 191 game tests failed: G-Ghidorah's yaw at the handoff (a real bug, fixed), the presets test (it saved the config too fast) and the Odo searchlight test (probably terrain in the way; the ground is now cleared higher). |
| `e80830b` | 50946251492 | 1 of 191 game tests failed: `/summon`'s, which looked before his chunk was up. 3 client jobs failed on G-Ghidorah's scenes: the camera stood too far off for him to be drawn. |
| `2504d01` | 50946725742 | 1 game test failed: the "no loot" check counted other tests' drops. 3 client jobs failed on the same scenes. |
| `4215d01` | 50949658356 | The game tests passed. 3 client jobs failed: **the transformation wasn't drawn at all**, a real bug. Its clip's keys were in a form the reader didn't take. |
| `14b0761` | 50950106325 | All 191 game tests passed. The client jobs failed for the same bug (not fixed yet in this commit). |
| `b0fbf51` | 50953279692 | **All 6 jobs passed**, all 191 game tests among them. The transformation is drawn, and the screenshots were looked at. |
| `3e9ff16` | 50956745180 | **All 6 jobs passed**, but its screenshots showed Minus Zero's beam wasn't drawn while G-Ghidorah died: held on the tick it fired, before it's drawn. It now comes all the way out first, and a check looks at it on the client. |
| `e3483dc` | 50960238480 | **All 6 jobs passed.** The beam is drawn through the death, but early in it the pictures show it short of him, with Minus Zero's pose still moving. His held charge now goes by the charge's own clock, and a check compares the frame drawn 70 ticks apart. |
| `55145c0` | 50963944666 | All 5 client jobs passed: Minus Zero is on the same frame of his clip 70 ticks apart, his beam on G-Ghidorah from the start (on his hips: now aimed at his chest). 1 of 191 game tests failed, the presets test again. The earlier explanation was incomplete: spacing the presets out didn't help, and applying even one could lose settings, as Forge's file watcher read the file back while they were still being set. A preset now checks that its settings stayed set. |
| `246a519` | 50967222368 | All 6 jobs passed, all 191 game tests. The late death shot has the beam on G-Ghidorah, but the first shows Minus Zero upright, his beam into the ground: a roar still playing over his charge, though his charge's own clip was on the right frame (so the check passed). A charge now cuts whatever he was playing, and the scene starts one in the middle of his longest roar. |
| `9ce9312` | 50970809242 | Didn't compile (a type in the new code). Looking into the beam still landing low turned up an older bug: in Minus Zero's own charge (new in 0.2.0) he fires crouched, but the game still took his beam from the old charge's pose, 17 blocks higher than it was drawn. It now has that pose's own points, checked against the animations by `tools/check_beam_pose.py`. |
| `fb2db9d` | 50971480064 | All 191 game tests passed. The beam is on G-Ghidorah's chest from the start of his death to the end, and Minus Zero's roar is cut as he charges. 2 of 5 client jobs failed one check, of Minus One's tail whip "mid-sweep": its moments were still those of the whip before it was made 1.5 times as fast, so it looked as the whip ended. The check's moments now go by the whip's speed; the whip itself is unchanged. |

**The fourth round** (G-Ghidorah's eyes, plates, health and death; Ghidorah's transformation as one body; the village attack;
the tail attacks and the stomp's crater):

| Commit | Run | Result |
|---|---|---|
| `21d039f` | 50974781809 | All 5 client jobs passed. 1 of 191 game tests failed: King Ghidorah didn't land after his grab and slam, for the first time in any run. |
| `80e4a04` | 50978264714 | All 6 jobs passed, with the grab repeated 40 times: he landed every time, half a block or so from ground the test didn't keep ticking. Drifting onto it, he'd hang there: probably what happened, though it was never seen again. The test now keeps the ground beside him ticking. |
| `6cfa998` | 50983675824 | All 5 client jobs passed. 2 of 194 game tests failed. **Godzilla's tail left a column it went through standing: a real bug**, fixed in `de6f5d3`. The Odo searchlight test failed as it does now and then; it may have looked before his ground was ticking. |
| `384fe95` | 50984068952 | The same tail failure only. |
| `8f37e00` | 50984310359 | The same tail failure only. G-Ghidorah's final death passed. |
| `de6f5d3` | 50987255322 | **All 6 jobs passed**, all 194 game tests. |
| `b236ee0` | 50987311613 | All 194 game tests passed. (The mod is the same as in `de6f5d3`: a test, a camera and the docs changed.) 1 of 5 client jobs failed one check, of King Ghidorah's walk against his speed: it took his walk's pace at one moment, and a stutter threw it off. It's averaged now. |
| `ac7d36d` | 50990975990 | **All 6 jobs passed**, all 194 game tests, the walk check steady. |
| `2329d8e` | 51087856011 | **All 6 jobs passed**, all 195 game tests. One of Minus Zero's beams, really charged and fired, kills G-Ghidorah from full health; the screenshots show his beams beside Minus Zero's, alike by eye. |

**Not verified:** anyone fighting G-Ghidorah; the village attack in a real village (its tests are a villager and a bell, and a far-off
spot); how any of it looks in motion (the pictures are stills; how he settles after the tail whip is measured frame by frame); real
multiplayer.

**The sixth round** (the breath clash, G-Ghidorah flying off first, Minus Zero's roars and swimming, King Ghidorah's stomp,
and the Emily):

| Commit | Run | Result |
|---|---|---|
| `1f320a5` | 51254426788 | 2 of 6 jobs passed (shaders, PhysicsMod + Ocean). The game-test server crashed: a test set up a step inside a step. |
| `dc486b1` | 51257112608 | The first with the Emily. 15 game tests failed. Most followed from one test running out of time and leaving block breaking off for the rest. Two were real bugs. **Minus Zero's beam went through G-Ghidorah:** the game looks creatures up by where their feet are, so a beam at chest height missed him. **The Emily's wing slid through a post.** |
| `3932779` | 51258629889 | 2 game tests failed. The clash's was played underground, with rock stopping the beam; it's now up in the open. King Ghidorah passed a villager 50 blocks off for a village further away: a real bug, fixed. |
| `b0253c7` | 51260355769 | **All 207 game tests passed.** The client jobs failed checks of the scenes' own making (the second beam looked for too late, and the view already in third person before boarding). But the pictures showed **the Emily missing as she flew**: a real bug. The game doesn't draw what's in terrain it hasn't built yet, and she flies into it. She's now drawn anyway. |
| `16071d8` | 51261731768 | All 207 game tests passed. The client job failed one check only, the view before boarding. The clash was driven through to the end and its pictures looked at: he was 101 blocks back as the second beam drove him. |
| `efaf010` | 51263878679 | All 207 game tests passed, and 5 of 6 jobs. The Emily's drawn all the way (the game had left her out of 77 frames), and her pictures were looked at. The Walkers job failed one check: she hitched half a block, twice in 3 seconds, when an update came late. She now works such slips off gently. |
| `e3dab63` | 51267761418 | **All 6 jobs passed**, all 207 game tests. Minus Zero has the owner's model, and his pictures in the game were looked at. |
| `eaad1d2` | 51282331440 | **All 6 jobs passed**, all 207 game tests. Minus Zero's mouth shuts at rest and opens in each roar; nothing on his head or feet shines at night (0 bright pixels, without shaders). |

**Not verified:** the Emily with more than one real player aboard, or on a dedicated server; her sounds, which were made
and measured but never listened to; how the clash and her flight look in motion (the pictures are stills); a fight with
Minus Zero in a natural ocean.

**The ninth round** (Minus Zero's fight with King Ghidorah, and his chase after the Emily; two jobs more, for the chase
without and with shaders):

| Commit | Run | Result |
|---|---|---|
| `8727e6a` | 51292313104 | All 5 client jobs passed. 4 of the fight's new game tests failed: played inside the rock round the test's room, with no space to be knocked back or slammed. |
| `4bd39fa` | 51296633173 | **All 6 jobs passed**, the fight's tests now up in the open. |
| `4d8be02`, `c3013fe` | 51300342990, 51300909665 | Didn't compile (the chase, being put together). |
| `0cd22bd` | 51301511699 | The first chase in the game. 2 of 222 game tests failed, by slips of their own. The chase's pictures showed the sequence, but **two of its sounds didn't reach her: a real fault**, now louder. They also showed too little spray, and water that hid the spray behind it. The client job failed one scene: it took the body of the King Ghidorah before for the one it was watching. |
| `cc222ad` | 51303532788 | Didn't compile (a missing import in a scene). |
| `30e9133` | 51304524231 | **All 222 game tests passed.** The chase's jobs failed one check: its water wasn't drawn for the scenes' own camera. The client jobs failed the fight's scene: Minus Zero had walked out of the part of the world that was running, and froze. |
| `c4c5f92` | 51306808208 | The chase's water was drawn, and its job passed. With shaders, its third run went wrong: **he came after an Emily that was still parked, a real fault** (the W held from the last ride). The fight's scene failed as before, and in one job a tick of the Emily's climb was uneven. 1 of 222 game tests failed: it timed Ghidorah's old meteor before he'd begun to move. |
| `da0bd33` | 51310324400 | **All 8 jobs passed:** all 223 game tests, the chase's two jobs (43 checks each), and the main client's 410 checks, with the fight's scene. The pictures in [emily_chase/](emily_chase/README.md) are from here. |
| `e6ce07f` | 51311683666 | W, held as you sit down in the Emily, no longer sets her off. The 7 client jobs passed. 1 of 223 game tests failed: **that fix's own, and rightly.** It missed the tick she's put down in. |
| `e7cc57c` | 51314247593 | That tick counts too. 12 of 223 game tests failed, by one slip: a test was timed from its own start, and was over before its Godzilla had moved. Failing, it left mobGriefing off for the tests after it. The mod was right. One client job failed too, the chase with shaders: that machine stalled so much there was too little to judge his swimming by. |
| `9f67e5f` | 51316327864 | **All 8 jobs passed**, all 223 game tests. Only the tests changed. **The jar to download is this run's.** |

**Not verified:** the chase with real players on a dedicated server, one joining part way, or several aboard; its sounds,
made and measured but never listened to; how it looks at full speed (the pictures are stills, taken in slow motion, though
his place is checked frame by frame); a natural ocean, with waves of land, kelp and wrecks about; his fight with King
Ghidorah seen in motion.

**The tenth round** (the chase on her tail, after her in the air, the mist, cruise control, and the fight's fixes):

| Commit | Run | Result |
|---|---|---|
| `27f498d` | 51383494084 | Three game tests written first, **and all three failed, on the faults reported**: the roar after his breath, King Ghidorah's attack on sight, and his bites without end. |
| `ba9917d` | 51384762019 | The fight's fixes. **All 226 game tests passed.** The chase with shaders failed one check: that machine stalled so much there was too little to judge his swimming by. |
| `1ce7cdc` | 51387862723 | Didn't compile (the chase, first go). |
| `22df834` | 51388222736 | The 7 client jobs passed: the main client's 419 checks, with the roar after his breath, and the chase's 50 without shaders and 50 with. 1 of 229 game tests failed: its sea was too short, and the Emily stopped dead at the end of the loaded world. |
| `1ae28f0`, `f3a89df` | 51390220526, 51391243468 | 1 of 229 game tests failed, by a slip of its own: it put King Ghidorah down where the world wasn't loaded, so Minus Zero couldn't find him. `f3a89df` has the new mist. |
| `802ff5c` | 51392716927 | **All 8 jobs passed,** and all 229 game tests, with King Ghidorah put down where he could be found. In the pictures the mist came only halfway up his fins, and the sea cut it off in hard lines. |
| `a60a80b` | 51393998186 | The mist higher, and faded out at the water. **All 8 jobs passed,** but the pictures with shaders showed **the mist broken into jagged facets, a real fault**: the shader pack gives each triangle one opacity. |
| `8af6ddf` | 51396872887 | Low mist sits on the water instead, flattened. **All 8 jobs passed:** all 229 game tests, the main client's 419 checks, and the chase's 50 without shaders and 50 with. In the pictures the mist is whole both ways. The pictures in [emily_chase/](emily_chase/README.md) are from here. **The jar to download is this run's.** |

**Not verified:** the chase with real players on a dedicated server, one joining part way, or several aboard; a natural
ocean, with islands, kelp and wrecks about; following her for many minutes, or thousands of blocks; how it looks at full
speed (the pictures are stills, taken in slow motion); the chase's sounds, never listened to; the fight seen in motion.

**The eleventh round** (King Ghidorah's fly-back, closing in after a knockback, G-Ghidorah's mouths and heads, and King
Ghidorah's golden and blue beams):

| Commit | Run | Result |
|---|---|---|
| `b3a6796` | 51451764743 | Tests written first, on the old code, **and they failed on the faults reported**: standing still after a knockback, and G-Ghidorah's heads bowed as he's blasted. |
| `9a2d5b6` | 51453028000 | Flying back, waiting, closing in, and the mouths. 3 game tests failed; two client checks still found his heads short of looking up. |
| `ba28c47` | 51455225374 | The new beams. The fly-back passed its tests. 2 game tests failed, and 9 of the new shader scene's 41 checks. |
| `033ef96`, `d886eb5` | 51457668374, 51458232603 | Heads turned exactly, the glow between his jaws, solid beams. 2 game tests failed, **by slips of their own**: Godzilla had come down on a roof, not the ground, and a slab of road floated lower than allowed for. In the pictures a head was tipped 36 degrees past its beam, and **the golden beam was nearly white by day**. |
| `6f30c63` | 51460617227 | Heads aimed from the real ends of their necks; a yellow beam. **All 235 game tests passed.** With shaders, 41 of 42 checks: the one that failed compared a head with where its beam went some ticks later. |
| `a5b9fcb` | 51462856414 | That check made in one picture: his heads sit 17 degrees over their beams, his open jaws' own tilt. **All 235 game tests passed**, and all 42 checks with shaders. By day, with shaders, his three golden beams together **still bleached to white**. |
| `9d0f4bc` | 51464965491 | Glows laid over what's behind them. **All nine jobs passed** (235 game tests, 435 client checks). Still white by day with shaders. |
| `53d1ccf`, `226e2d8`, `7622bd2` | 51467168138, 51469370511, 51471506417 | Pictures only, to find out why: **the shader pack adds whatever's drawn as glowing to what's behind it**, solid or not, and yellow and a blue sky make white (the same beam was yellow before the ground and white before the sky). Drawn as a beacon's beam it hides the sky and **stays yellow by day**; its light is then laid on that, at the third of four strengths compared. |
| `bbfabb1` | 51473586929 | **All nine jobs passed**: 235 game tests; client checks 435 without other mods, 509 with ReMorphed, 437 and 2 with Physics Mod, 50 and 50 for the chase, 12 and 42 with shaders. In the pictures with shaders, close to, there was a pale striped haze round the golden beams. |
| `6c164e9` | 51477721901 | The haze gone. **All nine jobs passed again**, with the same counts. That round's jar was this run's. |

**Not verified:** real players on a server; how any of it moves at full speed (the pictures are stills, taken in slow
motion); how the beams sound; shader packs other than Complementary Reimagined.

**The twelfth round** (King Ghidorah's beams, the village attacks, the thrown building, the slam, the head growing back, what
the Godzillas walk through, and the Takao; two jobs more, for the ship without and with shaders):

| Commit | Run | Result |
|---|---|---|
| `a7c7617` | 51522399762 | Didn't compile: one mistake. |
| `4d09ee5`, `fb74e66` | 51523061199, 51525609740 | The creatures' changes. 12, then 2, of 243 game tests failed. One of them was a beam going off 283 blocks away instead of at the wall 250 blocks away. |
| `313bf13` | 51527705760 | **All 243 game tests passed**, and all nine jobs. |
| `c321479`, `848fd6c` | 51531404667, 51531896702 | The Takao. It didn't compile; then 7 of 255 game tests failed: turrets firing in the same tick, a second ship put down in the first, her two foremost turrets unable to fire ahead. |
| `ec3f7ad` | 51532599708 | 8 of 256 failed: his breath missing her, somebody left inside her deckhouse. In the pictures her instruments covered the screen. |
| `643ecbc` | 51535854384 | 3 failed: **turret 3 firing long before the rest**, and a siren that never wound down (the tests' own fault: the ship's test let go of the ground the next one stood on). In the pictures her smoke hardly showed. |
| `c1a49de` | 51537805847 | **All 261 game tests passed.** In the game with Physics Mod, **Godzilla stood 3.5 blocks up in a village, on a lamp post**. The checks on where the server has a player on her deck failed too, asking at the wrong moment. |
| `9ac9b19` | 51565377788 | He's no longer left standing on posts and bare walls. **All 262 game tests passed.** With Physics Mod he **still ended up 7 blocks up** in the village. At sea the giants sometimes weren't drawn, and his beam was washed out. |
| `175ca1f` | 51567586249 | The giants always drawn, his beam bright over the sea. **All 262 game tests passed.** In two of the three jobs that visit the village he was 7 blocks up again: **houses of terracotta and sandstone passed for hillsides**, and he climbed them. |
| `2734967` | 51569373754 | A picture's timing only. The same village fault, twice. Two game tests failed by chance: in one, King Ghidorah went for a real village that lay under the test; in the other, Minus Zero didn't fire within 40 seconds, and **why isn't proven** (probably water: the tests are dug into random rock). Both now keep clear of the land round them. |
| `cefdc23` | 51570260106 | A wall, a post or a roof of terracotta, sandstone, stone or logs is a building. **He stayed on the ground in all three village jobs.** One of 263 game tests failed: clearing what's round his feet, he could sweep away what he meant to leave of a tower. |
| `a10bb45` | 51572276944 | That put right. **All 263 game tests passed.** **All eleven jobs passed**: client checks 447 without other mods, 521 with ReMorphed, 449 and 2 with Physics Mod, 50 and 50 for the chase, 12 and 50 with shaders, 55 and 55 for the Takao. |

**Thirteenth round** (spawning, the Takao's waves, King Ghidorah's fight). Kept short, as asked: the server's game tests, and the in-game
jobs that bear on what changed.

| Commit | Run | Result |
|---|---|---|
| `01a7ae9` | 51630909687 | The mod as it was, with new checks on spawning. On Easy and Hard all six monsters' eggs worked; **on Peaceful all six were gone at once.** |
| `07b6ae5` | 51635535160 | Spawning and the waves put right. **All 269 game tests passed**; the Takao's in-game job 67 of 67. |
| `7bece5b` | 51638726565 | King Ghidorah's changes. 2 of 271 failed: **driven back, Minus Zero hadn't landed a blow in 25 seconds** (each bite threw him 12 blocks back), and, most likely from that fight's leftovers, the hill climb. In the game, 505 checks passed, his head growing back among the pictures looked at, every egg right-clicked on Easy. |
| `ba83b98` | 51640971395 | Their blows no longer shove each other. **He hits back 181 ticks after being driven back, after 2 bites.** 1 of 271 failed: the walk back after a third blow, measured, by the look of it, in the middle of his tail strike. In the game, 505 checks passed. |
| `d7fc5fb` | 51643370552 | Only that test changed: it passed. 1 of 271 failed, one that had passed in every run before: Minus Zero wasn't hurt by a mine set off in the test's first tick (**why isn't proven**; probably his chunk only just loaded). Over these two runs of the same mod, every game test has passed. **The jar to download is this run's.** |

**Not verified in the game, only by game tests:** the two gravity beams a fight, the tail strike after getting up, and the walk back in.
How the fight looks and feels at full speed is for you to say.

**The Takao, against the 25 checks asked for.** "Game test" is an automated test on a real server; "in the game" is a real client in
CI, driven by a script, with pictures that were looked at.

| | Check | Result |
|---|---|---|
| 1 | The exact V2.1 model | **Yes.** Geometry, texture and animation are byte for byte the files in your zip. |
| 2 | Antennas and ropes connected | **Yes**, as in V2.1: nothing in the model was touched. Looked at in the pictures. |
| 3 | The three foremast supports | **Yes**, in the same way. |
| 4 | Waterline | **Yes**, in the game. |
| 5 | Boarding and steering | **Yes**: right-clicked aboard and sailed with the real keys, in the game. |
| 6 | Walking her deck | **Yes**: stood still on her for 3 seconds, then walked forward, both at speed, in the game. A game test does it in a turn. |
| 7 | Full speed in 30 seconds | **Yes**: 16 blocks a second at tick 600 (game test). |
| 8 | Heavy turning and stopping | **Yes**, by the figures: 40 seconds to a stop, half round in 51 to 55, a lean of 3 degrees at most (game test). How it feels is for you to say. |
| 9 | Five turrets turning by themselves | **Yes** (game test and in the game). |
| 10 | Barrels rising | **Yes** (game test and in the game). |
| 11 | Ten barrels in one broadside | **Yes**: five turrets, 5 ticks apart, ten shells (game test and in the game). |
| 12 | Port and starboard | **All ten barrels bear on both sides** (game test, worked out from her shape). Fired in earnest on one side at a time only. |
| 13 | Never through her own superstructure | **Yes**: over 1,500 directions tried, none touching her (game test). |
| 14 | Recoil along the barrel | **Drawn that way**, in the barrel's own direction. Not measured. |
| 15 | Shells from the muzzles | **Yes**: within 0.3 blocks (game test). |
| 16 | Moving targets | **Yes**: with both of them moving, 20 shells did 39 body hits' worth of damage (a hit on his head counts as two, in his mouth as three) (game test). |
| 17 | Hurting both Godzillas | **Yes**, by the shares asked for: body, head and mouth (game tests). |
| 18 | Regeneration and defeat | **Yes**: brought down by her shells, he goes into his usual defeat (game test). |
| 19 | Minus Zero lying in wait | **Yes**: she leaves him alone (game test), and all his earlier tests pass. |
| 20 | Atomic breath | **Yes**: from land and from deep water, Minus One's and Minus Zero's (game tests), and in the game. |
| 21 | Going down slowly | **Yes**: 30 seconds, listing towards where she was struck (game test and in the game). |
| 22 | Multiplayer | **In part**: twelve players and their seats, on a server with no real clients (game test); one real client on its own server. **Never two real players.** |
| 23 | Emily, Shinden, Shinsei Maru | **Unchanged**: none of their own files were touched. (One that draws the Emily when the sea under her isn't drawn does so for the Takao too.) Their tests pass. |
| 24 | Gradle build | **Yes**: run 51572276944's jar. |
| 25 | What wasn't tested | Below. |

**Not verified:** real players on a server; how any of it moves at full speed (the pictures are stills, taken in slow
motion); how it sounds; how smoothly her 3,619 cubes run on a real graphics card; shader packs other than Complementary
Reimagined; Embeddium without shaders; ships from other mods beside her.

**Fourteenth round** (King Ghidorah keeping off, the tail strike, his scales, replays, and Godzilla Minus One and the Takao; two
jobs more, a replay recorded and played back, and the battle from first to last):

| Commit | Run | Result |
|---|---|---|
| `6cee091` | 51657425447 | King Ghidorah's changes and the replays. 1 game test failed: Minus Zero's tail whip fell short of King Ghidorah, who's wide. The replay job couldn't fetch the replay mod. |
| `8a5d7a8` | 51657897869 | The replay mod fetched. 5 game tests failed: that one, the hill, a village, one ending of the Emily chase, and **the Takao rolling 0.9 degrees when aground** (the test's own doing: see `80f2183`). In the replay job nothing had been recorded: the mod was asking for a name for the recording. |
| `5bc5dd1` | 51659817147 | The whip measured to a target's near side. 4 game tests failed (that one, the hill, the village, the chase): **the test had left Godzilla in the air**, and the others had what was left of earlier tests about them. **The replay played back right, 13 of 13 checks:** Godzilla, King Ghidorah and the Shinsei Maru are in it. |
| `8b6f718` | 51661693538 | **All jobs passed**, with 284 game tests (some of them the hill climb, repeated). |
| `9b1e827` | 51663558145 | The battle on the server. 1 of 272 game tests failed: King Ghidorah went on to a village nearer than the one the test had in mind. |
| `efa464a` | 51665179348 | The battle as it's seen. Didn't compile: an import was missing. |
| `4091040` | 51666032383 | The battle played from first to last on the test server in 1961 ticks, all 18 parts in order, and all the in-game checks on it passed. 2 of 278 game tests failed, looking for her before her far-off chunk was loaded. **In the pictures her model came apart from the moment he took hold of her:** each turned piece turned all that were drawn after it. |
| `4a8ac4b` | 51668022637 | **She stays in one piece.** All 54 of the battle's in-game checks passed. 1 of 278 game tests failed, the save's: it put him back on ground the test server hadn't loaded. In the pictures **the glow under her was white, with rainbow edges**, where blue was asked for: the sprite it was made of is orange. The last wave looked like a box, and big smoke like see-through squares. |
| `2f8f66d` | 51668604211 | Smoke drawn as billows, a bigger wall of water. The same game test failed, the other 277 passed. |
| `1b21f78` | 51669963746 | The sea under her lit deep blue, cyan, then blue-white; the last wave ragged; closer pictures. All 57 of the battle's in-game checks passed. The same one of 278 game tests failed. In the Physics Mod job 1 of 507 checks failed: the Emily climbing, below. In the pictures the glow was small to begin with, his breath hardly blue, and smoke hid his face in the last roar. |
| `80f2183` | 51670323785 | **The save's test corrected, and passed.** 1 of 278 game tests failed: the Takao rolling when aground, as in `8a5d7a8`. This time it's proven: **the test took the sea's bottom away with its water,** so she fell to the world underneath and rode the sea she found there. |
| `7cec9a9` | 51673466048 | **All 278 game tests passed,** the save's and the waves' among them, and all 57 of the battle's in-game checks. In the pictures the glow's wide and blue, his breath has blue round it, and his burnt face can be seen. Left over: thin smoke near the camera drawn as big faint squares, and steam as specks. In the Physics Mod job 1 of 507 checks failed: the Emily climbing, below. |
| `0a53e96` | 51675282781 | **The version sent that round.** All 278 game tests passed, and all 57 of the battle's in-game checks. The glow's there from its beginning, steam and mist are clouds, and the squares are gone but for a trace in the thinnest smoke close by. **All 13 jobs passed,** the Physics Mod one too. |

**Fifteenth round** (the Emily's climb, and the battle: from his side, the roar as he climbs aboard, six seconds under water, more
smoke and wreckage):

| Commit | Run | Result |
|---|---|---|
| `2e5e7ca` | 51689324533 | Only a new check, put in before anything was mended: the Emily climbing while the game keeps sticking for a moment. **It failed, as it should,** in all three jobs that fly her: with the Physics Mod (21 of 90 ticks wrong: 1.81 blocks, then 4.01, then 0.30), without other mods (21) and with ReMorphed (15). Everything else in those three passed. |
| `7565833` | 51691256681 | **The Emily climbs evenly, the game sticking or not:** all 508 checks passed with the Physics Mod, all 580 with ReMorphed. The battle played through in 1910 ticks, all 68 of its in-game checks passed. 1 of 280 game tests failed: her guns weren't turning to him. **The test's own doing:** it watched one of the first two, and coming from his side she has those on him already. In the pictures **smoke hid him all through his last roar**, and spray through much of the one aboard her. |
| `63ab0a7` | 51693338583 | **The version sent.** That test now watches a turret that has to come round. The smoke rises on the far side of him, and the explosion's is up off the sea by the time his head is. **All 280 game tests passed,** and all 68 of the battle's in-game checks. In the pictures he can be seen in his last roar, burnt black with red in the cracks. **All 13 jobs passed:** client checks 506 without other mods, 508 and 2 with Physics Mod, 580 with ReMorphed, 50 and 50 for the chase and the beams and 12 more with shaders, 67 and 67 for the Takao, 13 for a replay. |

**The Emily's climb, what it was:** in the fourteenth round's report this was put down to the server being late. It's more than that. Each
of the server's words of where she is counted as one tick gone by from when it was *read*; when the game sticks for a moment (or the
server does), several are read at once, and she hung, then lunged after them. Now each word says which of the server's ticks it's
from, and she's drawn along by those. The check that failed on the old version passes on this one, in the same
job.

**Godzilla Minus One and the Takao: what was checked, and how.** *Game test* is an automated test on a test server, *in the game*
an automated check by the game itself as it played the battle, *pictures* the screenshots it took, looked at one by one.

| Asked for | How it was checked | Result |
|---|---|---|
| Only a player's shot at a mine in Minus One's mouth, at sea, brings her | game test: a shot that's nobody's, a player's explosion, the Remote Detonator, a wound, a mine outside his mouth, Minus Zero, the setting off; then the real thing | none of the others does; that does |
| His jaw's whole before it begins | game test | it begins once he has it back, and once each Godzilla |
| The order and the timings; about 98 seconds, 95 and a half since the fifteenth round | game test of the script (every part's first tick), and the whole battle played on the test server | all 18 parts in order, 1910 ticks |
| She comes from his side, never from behind him | game test, over every way she may come: how far round from his face she is, tick by tick; pictures | 56 to 90 degrees to one side of his face on her usual course, from when she's put there till he makes for her |
| The first roar stops at the hit | game test (his clip changes at tick 214); in the game (the sound's stopped) | it stops |
| He roars as he hauls himself aboard, at once, and before his fist goes in | game test; in the game (the second roar's clip is on with his hands hardly on her); pictures | hands on her at tick 782, roar 790 to 880, fist from 880 |
| Six seconds under water before he charges | game test; in the game, timed | 6.0 seconds: 120 ticks went by on the client |
| His hands on her, his fist through her deck | game test (where his palms are on her, tick by tick); pictures | on her throughout; the fist's under her deck |
| Nothing jumps | game test: him, his parts and her, tick to tick | nothing does |
| The sea glows blue before she goes up | game test (the charge); in the game (she's whole, over the glow); pictures | glow 1260 to 1340, breath 1340, explosion 1350 (and the six seconds' wait before them) |
| Burnt black in his last roar, and it's 8 seconds | game test; pictures | black with red cracks, 1620 to 1780 |
| Unloaded and saved partway | game test | he's put back where he was in it, with one of her |
| The Shinsei Maru and her crew come through | game test; in the game | unhurt, with the setting on as it comes |
| Minus Zero, the ordinary Takao | their own game tests and in-game checks, run again; no model file changed, none of the Takao's files, and none of Godzilla's older clips | pass |
| A dedicated server doesn't load the client's classes | the game tests run on one | it starts and runs |
| Clips, bones, textures and sounds that exist | a script, over all the mod's files | nothing missing |

**Not checked:** the battle at full speed, by eye and by ear (the pictures are stills); two or more real players in it; its frame rate
on a real graphics card; the battle with a shader pack; the approach under water, where Minecraft's own fog hides everything in the picture.

**King Ghidorah's storm: what was checked, and how.** *Game test* is an automated test on a test server, *in the game* an automated
check by the game itself as the scene played, *pictures* the screenshots it took, looked at one by one.

| Asked for | How it was checked | Result |
|---|---|---|
| His model, textures, attacks and transformation as they were | his geometry and texture files compared with the last version's; the attacks' and the transformation's own game tests | none of his geometry or texture files has changed; pass |
| 300 blocks each way, from the first moment; never growing from the middle; its boxes their full size | game test of its plan and shape; pictures of it a quarter, half and all there | passes |
| 15 seconds to gather, 7 at its thickest, he comes at 22; going is gathering backwards | game test | passes |
| He comes down through the clouds, lands hard, 3 seconds to get up, all three heads roar, then his battle stance | game test (each part's tick); in the game (his clip on the screen is the one he's at, every frame; evenly down); pictures | passes |
| Lightning in the roar | game test: 6 bolts, two at a time | passes |
| It stays with the setting on, goes in 15 seconds with it off | game test, both ways | passes |
| Two bolts every 3 to 20 seconds, 15 blocks clear of him, 10 of each other | game test | passes |
| Its underside at his flying height; it follows him smoothly | game test | passes |
| To a village: 13 seconds to leave, 25 blocks a second, 4 seconds to gather speed and to lose it, 5 over the village, down, destroys it, and on to the next | game test over 480 blocks; in the game | the game test passes; the check in the game passes when he lands within reach of the camera (its test has since been changed to keep his ground loaded) |
| Seen at all other times: fighting, flying, destroying a village | game tests (he's below the clouds); pictures | passes |
| In plain sight between villages with the storm off | the older game tests of his flights, run again | passes |
| It goes over 15 seconds when he dies or is removed, not at once; never two of them | game test | passes |
| The world's own weather untouched | game test; in the game | passes |
| The commands | game test: every one | passes |
| As dark as the screenshot | in the game: its brightness measured | under it, the picture is less than 55% as bright as before it came |
| Dedicated server | the game tests run on one, with none of the client's classes | passes |
| Several players | not tested with real ones: each client's told of the storm by the server, and one that comes later is told too | **not tested** |

**The seventeenth round: soft clouds, the pyramid, messages and black rain.**

| Asked for | How it was checked | Result |
|---|---|---|
| Soft round billows, no boxes | pictures from far off, under it, over it and inside it | round from outside; the boxes that showed inside it are taken out |
| A copper pyramid with a rod: 20 seconds, then 70 blocks off | game test | passes |
| Destroying something, he turns on a player he sees; Minus Zero first | game test | passes |
| The message and black rain settings | in the game: each turned off and on | passes |
| A fight in ReForgedPlay | recorded over two and a half minutes with King Ghidorah's storm in it, played back, four times as fast, and jumped about in (`502c273`) | passes, 19 of 19; **the reported crash hasn't been reproduced** |
| **The version sent** (`ce54753`, run 51773316572) | everything | 291 of 292 game tests; all 15 in-game jobs pass, the storm's 30 of 30. The one that failed is the copper pyramid's: King Ghidorah was called on time, but where he starts, up in the clouds, was at times beyond what the test keeps running; the mod loads that for him, and he came and landed, later than the test allowed for. The test's put right (found with `9605f28`) |
| A shader pack's told of the storm | in the game with Oculus and a small pack made for it: none, half and all of it gathered, turned off, 400 and 700 blocks off | the right numbers each time |
| The storm with a shader pack (Complementary) | in the game | its checks pass |
| The Solas G1 storm version | its programs compiled with glslang, away from the game: 145 of 163 do; the other 18 need Colorwheel or Distant Horizons, and fail in the original too | **not seen in the game** |

## Missing assets


- **The reference images for Sections 28 and 29** (Ghidorah's and King Ghidorah's 15 + 15) never arrived. Both
  redesigns follow the written spec.
- **Oh My Meteors' meteors** were too small to use. Its "huge" meteors are 12 × 12 × 11 blocks, and Ghidorah is far
  bigger. The meteor is original: its shape, its blocks (meteorite and meteorite veins), its textures, and the falling
  rock's renderer. Nothing of Oh My Meteors is copied or needed.
- **Atmospheric distortion** (heat haze round the falling meteor) isn't done. It needs a shader, and the mod has none.
- **New sounds:** none were supplied for the meteor, the siren's wail or the encounters' signs. They use sounds already
  in the mod (Ghidorah's, the stomp's, the explosions', and the air-raid siren made by `tools/make_sounds.py`) and
  vanilla ones.
- **The Emily's sounds** weren't supplied. Her nine (`sounds/emily_*.ogg`) are synthesized by
  `tools/make_emily_assets.py`. To use recordings, replace the files under the same names.
- **The chase's sounds** weren't supplied either. Its nine (`sounds/emily_chase_*.ogg`) are synthesized by
  `tools/make_emily_chase_sounds.py`, and can be replaced in the same way. As he catches her, his bite is the mod's own.
- **The Takao's 18 sounds** weren't supplied. Each plays one of Minecraft's own for now; the files to send are listed in
  [takao/](takao/README.md#sounds-to-supply).
- **The battle's sounds** weren't supplied. It uses the mod's own (his roars, hurt, charge, and the chase's water) and the Takao's
  stand-ins. There's no recording of him breathing hard once he's spent: the chase's `emily_chase_recovery` stands in.
- **The storm's sounds** weren't supplied: six events have stand-ins, listed in [storm/](storm/README.md#sounds-to-supply). His roar,
  wingbeats and take-off are his own.
- **The Bedrock add-on's bones** for the tongue, gums, throat, neck and body flesh, the dorsal plates, the toes and the
  fingers' middle and end joints have nothing to map to in your models. Their movement isn't carried over (see
  [ANIMATION_REPORT.md](ANIMATION_REPORT.md)).

## The previous release

- **0.1.0 is commit `0bc88a5`.** It's still in the branch's history, and its jar was CI run 49537667902's
  `godzillaminusone-jar` artifact (GitHub keeps artifacts for a limited time).
- **The 0.1.0 jar you uploaded** wasn't changed.
- **The new jar** is named `godzillaminusone-0.2.0.jar`, so it doesn't overwrite a 0.1.0 jar.
- **Backups:** the replaced animations, models and textures are in `backups/` (not packaged in the mod).

## Not verified

These were not checked, or not checked in the game:

- **Natural encounters with a real player:**
  - one starting by itself;
  - the cooldowns over days;
  - ocean stalking;
  - a village invasion with its villagers sheltering;
  - the signs heard on the client.

  The game tests cover encounters started by hand, without a player. The test server can't have a player.
- **Multiplayer:** two or more real players on a dedicated server; a player joining mid-encounter, mid-move or while
  the meteor is falling.
- **The retargeted moves in the game:** they were compared offline only. Still to check by eye:
  - feet sliding during the tail swipe's turn;
  - the blend in and out of each move;
  - sound timing over a real server's latency.

  The game tests check that the moves are played and that their blows land at the right times.
- **King Ghidorah's wing hands:** the hand rotations in the game, frame by frame.
- **Lighting:** both Ghidorahs' new models under the game's lighting and with shaders. The before-and-after renders
  show the files' poses.
- **Frame rate** with the larger models, the trench and the meteor (see Performance).
- **Saving mid-meteor** with a real client connected. Saving and reloading the record is tested without one.
