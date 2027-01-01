# Godzilla Minus One 0.2.0: configuration

Every setting, as written by tools/make_config_docs.py from the mod's own Config.java and ClientConfig.java (503 gameplay settings, 76 client settings; 0 and 0 of them new in 0.2.0). Forge writes them, with these defaults, to the files named below the first time the game starts; the Mods screen's Config button edits the gameplay ones in game (their Pursuit & Encounters page among them). The /godzilla preset command sets several at once (see COMMANDS.md).

## Gameplay (server and single player) (`config/godzillaminusone-common.toml`)

Sections:

- `g_ghidorah`: G-Ghidorah: King Ghidorah mutated by Godzilla Minus Zero's atomic energy (0.2.0).
- `performance`: How much of a tick the mod's bigger work may take. (Graphics are each player's own: godzillaminusone-client.toml.)
- `destruction_aftermath`: What the monsters' destruction leads to, and leaves behind. All of it follows mobGriefing and the settings for each monster's own destruction, and only ever happens near what they've just broken.
- `atomic_trench`: The scar his atomic breath (Minus One's and Minus Zero's, the mob's and a player's) leaves where its beam runs along or into the ground: a continuous, ragged trench following the beam, scorched black. A beam fired into the sky, or passing high over a valley, leaves nothing. Never bedrock or anything unbreakable; it follows mobGriefing and godzillaBreaksBlocks as his other destruction does.
- `natural_encounters`: Natural encounters: now and then (days apart) Godzilla comes on his own, near a player: first the signs of him (rumbling, footsteps far off, the sea stirring, animals running), then himself. Not every encounter comes to a fight: he may only look, or follow, and go. Only in a world old enough, never near its spawn. Spawn eggs, commands and playing as him are unaffected by all of this.
- `personalities`: What Godzilla is like: his state (calm, curious, alert, territorial, intimidating, stalking, aggressive, enraged, exhausted, retreating, dormant) moved by his meters (aggression, curiosity, awareness, territorial interest, exhaustion, interest in a target). Minus One: animal, territorial, quick to anger, loud. Minus Zero: patient, watchful, under the water, still for long spells, then not. Only a Godzilla from an encounter (or one put in a state by /godzilla behavior set) acts on it; never one a player plays as.
- `ocean_encounters`: At sea: a player on a boat (or out on the water) is stalked from under it: the water stirs, then he watches, circles, perhaps shows himself, comes after them, and sinks out of sight. Perhaps only to come back.
- `settlement_invasions`: Villages (villagers, beds and a bell) and registered settlements (/godzilla settlement register): the sirens and the bell, the villagers taking shelter and the animals running, then him, for minutes, then away to the sea; afterwards everyone comes back out.
- `environmental_effects`: The signs of him, near and far: footsteps and rumbling, dust and leaves shaken loose, the water rippling, animals running, villagers hiding. (How much you see and feel of it: the client settings, accessibility.)
- `air_raid_siren`: The air-raid siren (a block): it sounds when Godzilla or Ghidorah comes near on his own, when a settlement's warning starts, when it's powered by redstone, or when used.
- `advanced_radar`: The monster radar's advanced readout (over the hotbar): roughly which way and how far, what it is (if it can tell), whether it's coming or going, under the water, more than one, where it was last. Off: the plain radar (green, yellow, red at the radar settings above).
- `cinematic_controls`: For filming: with cinematic mode on, no natural encounter starts by itself (start them, and move them on, with /godzilla encounter and /godzilla cinematic), and an encounter's stages wait for you.
- `ghidorah_meteor`: Ghidorah's meteor: it falls burning out of the sky, lands half buried in its crater and lies there, a dark lump of rock, for as long as it takes for someone to come close. Then it wakes: it cracks, glows gold, and he breaks out, roars, takes off and flies to the nearest village. (King Ghidorah's own entrance is unchanged.)
- `emily`: The Kawanishi H8K2 "Emily", the flying boat. Speeds are in blocks a second. Settings that contradict each other (a top speed under her takeoff speed, say) are brought into line as she flies.
- `dead_fish`: Fish round a submerged Godzilla: they take fright, die and float up dead, the nearer him the sooner. Which kinds: the entity tags godzillaminusone:dead_fish_affected and godzillaminusone:dead_fish_immune.
- `shinsei_maru`: The Shinsei Maru, the wooden minesweeper.
- `takao`: The IJN Takao, the heavy cruiser. Speeds are in blocks a second.
- `emily_chase`: Godzilla Minus Zero chasing the Emily as she takes off. With one near enough and her parked on the sea with a player aboard, he lies in wait on the sea floor behind her, unseen (radars still find him), and comes after her the moment her pilot opens the throttle. The times are seconds from then, each after the one before it (any that aren't are moved along till they are); how fast he swims is worked out from them and from how she flies, so that he's on her tail the whole way and a clean takeoff just gets away. Once she's up he goes on after her, across the sea, till there's land in his way. Nothing here touches him, or her, outside a chase.
- `takao_encounter`: The battle of Godzilla Minus One and the Takao. A player shoots a naval mine off in his mouth out at sea; once his jaw has grown back, the Takao comes to their rescue: about a minute and a half, all of it as it goes on around whoever's there. Distances in blocks, speeds in blocks a second, times in seconds. Nothing here touches either of them outside it.
- `first_contact`: Godzilla Minus Zero and King Ghidorah meeting for the first time (42.4 seconds): they stare each other down and roar, Godzilla charges up from the tip of his tail, King Ghidorah takes off and dodges his breath, and it goes off up in the clouds.
- `king_ghidorah_round_one`: King Ghidorah finishing Godzilla Minus Zero off at the end of their first round (26.65 seconds): from behind, two of his heads holding him, two gravity beams point blank. Then Godzilla lies there his minute, as ever he's brought down, and gets up.
- `king_ghidorah_storm`: King Ghidorah's storm: his entrance out of it, and his journeys from village to village inside it (0.2.0). All of these are the server's (or the world's, playing alone); how it looks and sounds to you is in the client settings.
- `odo_island_monster`: The Odo Island Monster

| Section | Setting | Default | Range | New in 0.2.0 | What it does |
|---|---|---|---|---|---|
| (top) | `settingsVersion` | `0` | 0 to 1000 |  | (The mod's own: which version of its defaults this file was last brought up to. Leave it be.) |
| godzilla | `maxHealth` | `1000.0` | 1.0 to 1_000_000.0 |  | Godzilla's max health. Values above 1024 need the AttributeFix mod (the add-on used 2,500,000). His health bar works the same either way because naval mines deal a percentage of it. |
| godzilla | `attackDamage` | `2000.0` | 0.0 to 1_000_000.0 |  | Melee damage (add-on: 15000; vanilla caps attack damage at 2048 without AttributeFix). |
| godzilla | `onlyHurtByNavalMines` | `true` |  |  | Like the add-on, Godzilla ignores swords, arrows, fire, lava, explosions... and can only be hurt by naval mine blasts (including a Shinden crashing into him) or /kill. Set false to make him mortal. |
| godzilla | `mineDamagePercent` | `10.0` | 0.0 to 100.0 |  | Percent of Godzilla's max health removed by one naval mine blast (add-on: ~10%, i.e. 10 mines). |
| godzilla | `regenerates` | `true` |  |  | When his health reaches zero he collapses, lies dead, then regenerates and rises again (add-on behaviour). Set false to let him die for good. |
| godzilla | `evolvesIntoMinusZero` | `true` |  |  | When Godzilla Minus One's health reaches zero he collapses, lies there for downedSeconds, and then rises as Godzilla Minus Zero (twice his height; every move and number his), once, in his place. Minus Zero brought down falls for good. Set false for Minus One to regenerate (or die, with regenerates = false) as before. In game: Mods, Godzilla Minus One, Config, Minus One Downed (Minus Zero / Gets Up / Dies). |
| godzilla | `calmRegenPercent` | `0.5` | 0.0 to 100.0 |  | Percent of max health healed every 5 seconds while he has no target. |
| godzilla | `breaksBlocks` | `true` |  |  | Godzilla and the Ghidorahs smash through blocks in their way (also needs the mobGriefing gamerule). |
| godzilla | `targetsAllMobs` | `true` |  |  | Add-on behaviour: Godzilla attacks every creature he sees. If false he only targets players, Shinden fighters, iron golems and hostile mobs. |
| godzilla | `auraRadius` | `16` | 0 to 256 |  | Radius of his radiation aura: everything in it gets Radiation (a whole hazmat suit keeps it off). Add-on: 16. |
| godzilla | `auraWitherAmplifier` | `3` | 0 to 255 |  | Strength of the aura's Radiation (0 = Radiation I, which hurts like Wither I). Add-on: 25, which kills in seconds. |
| godzilla | `stepDamage` | `150.0` | 0.0 to 1_000_000.0 |  | Damage dealt every second to everything near him while he walks. Add-on: 150. |
| godzilla | `stepRadius` | `20` | 0 to 128 |  | Radius of the walking shockwave. Add-on: 20. |
| godzilla | `stompCraterScale` | `1.5` | 0.0 to 4.0 |  | How big the crater a stomp attack of Godzilla's (or King Ghidorah's) leaves is, as many times Godzilla's footprint (as wide, as long and as deep: it needs footprints and breaksBlocks on, and mobGriefing). 0: none. |
| godzilla | `footprints` | `true` |  |  | Each step crushes what he walks on into a footprint of rubble (also needs breaksBlocks and mobGriefing). |
| godzilla | `walkBreaksFromY` | `60` | -2048 to 2048 |  | Walking (Godzilla, Minus Zero, and a player playing as either), he destroys whatever's built in his path, wherever it stands, and trees; and at this Y level or above all else in his way too, and stamps footprints there (his blows and his breath are another matter). Hills and mountains he climbs. Also needs breaksBlocks and mobGriefing. |
| godzilla | `destroysVillages` | `true` |  |  | With nothing to hunt, Godzilla (Minus One and Minus Zero) goes for whatever's built within 128 blocks of him, a village's houses, yours, or another mod's structures, and flattens it, building after building (also needs breaksBlocks and mobGriefing). What's in his way as he walks he destroys whether this is on or not. |
| godzilla | `knocksDownTallBuildings` | `true` |  |  | When there's nothing for him to kill and he sees a building (or anything else built) standing demolishFromHeight blocks or more above the ground, he goes over and smashes it down to demolishDownToHeight, then leaves it alone (also needs breaksBlocks and mobGriefing). |
| godzilla | `demolishFromHeight` | `-1` | -1 to 256 |  | How tall (in blocks above the ground) a building must be for him to go and knock it down. -1 = half his real height (he stands ~45 blocks tall: 23). |
| godzilla | `demolishDownToHeight` | `-1` | -1 to 256 |  | How tall (in blocks above the ground) he leaves a building he knocks down. -1 = a quarter of his real height (11). Always kept below demolishFromHeight. |
| godzilla | `demolitionIntervalSeconds` | `20` | 0 to 3600 |  | How often he picks a building to demolish: after he's done with one (or given up on it) he waits this many seconds before he looks for the next (0 = straight away). Only buildings, and only with nothing to kill about; what he walks into or treads on is broken regardless (breaksBlocks, footprints). |
| godzilla | `roarIntervalSeconds` | `120` | 0 to 3600 |  | Seconds between the roars he lets out on his own (0 = only when he fires or is hit). Also in the config menu: Mods, Godzilla Minus One, Config. |
| godzilla | `roarShattersGlassRadius` | `70` | 0 to 256 |  | Blocks round Godzilla (Minus One, Minus Zero) and King Ghidorah, played or not, in which their roar shatters every block and pane of glass (also needs breaksBlocks and the mobGriefing gamerule; 0 = never). |
| godzilla | `downedSeconds` | `15` | 0 to 3600 |  | Resting time, in seconds: when his health reaches zero he plays his collapse (5 s), then lies defeated for this many seconds before he regenerates and gets back up (the timer starts once the collapse is over and he lies still; his get-up animation follows it as usual). 0 = he gets up as soon as he's down. Kept by the server (or the single-player world): only its copy of this file counts. Only used when regenerates = true. |
| atomic_breath | `rechargeSeconds` | `180` | 0 to 3600 |  | Seconds he needs to recharge after an atomic breath before he can charge the next one (add-on: ~18). |
| atomic_breath | `firstBreathMinSeconds` | `120` | 0 to 3600 |  | After he appears, he waits between firstBreathMinSeconds and firstBreathMaxSeconds (picked at random) before he can use his atomic breath for the first time. |
| atomic_breath | `firstBreathMaxSeconds` | `180` | 0 to 3600 |  | See firstBreathMinSeconds. |
| atomic_breath | `minTargetDistance` | `75` | 0 to 1000 |  | While he's after a target, he only starts an atomic breath at one at least this many blocks away (measured from him to it, horizontally and vertically); anything closer he walks up to and attacks in melee. Checked only when he decides to start charging: a charge already under way is never called off. |
| atomic_breath | `killRadius` | `64` | 0 to 2000 |  | Everything within this many blocks of the blast is killed, except Shinden pilots (add-on: 2000 around Godzilla). |
| atomic_breath | `radiationRadius` | `96` | 0 to 2000 |  | Radius of the fallout after the blast: everything in it gets Radiation (a whole hazmat suit keeps it off; add-on: 300). |
| atomic_breath | `radiationAmplifier` | `3` | 0 to 255 |  | Strength of the fallout's Radiation (0 = Radiation I; add-on: 25). |
| atomic_breath | `nuclearBombAcceleration` | `1.4` | 0.1 to 20.0 |  | How fast a dropped nuclear bomb gathers speed (blocks a second, each second): the higher it's dropped from, the faster it lands. 1.4: 200 blocks in 16 seconds. More: sooner. |
| atomic_breath | `craterRadius` | `48` | 0 to 96 |  | Radius of the crater blasted out where the atomic breath lands: a bowl about half as deep as it is wide, floored with scorched rubble (0 = no block damage; also needs mobGriefing). |
| atomic_breath | `scorchRadius` | `60` | 0 to 160 |  | Around the crater the blast wave flattens trees and buildings and scorches the ground out to this radius. |
| atomic_breath | `ruinRadius` | `100` | 0 to 200 |  | Out to this radius, whatever the blast wave leaves standing is left in ruins: trees burnt to bare, charred trunks, windows blown in, holed walls and roofs, cracked stone, dead crops and grass, scattered fires (fewer further out). 0 = off; also needs mobGriefing. |
| atomic_breath | `flattenRadius` | `60` | 0 to 2000 |  | Everything above flattenDownToY within this many blocks of where the atomic breath lands (trees, grass, buildings, hills) is erased, leaving the land flat; nothing drops. Chunks loaded later are flattened as they load. 0 = off; also needs mobGriefing. |
| atomic_breath | `flattenDownToY` | `65` | -64 to 320 |  | The height (Y) the atomic breath flattens the land down to: anything above it is obliterated. |
| atomic_breath | `freezeRadius` | `128` | 0 to 2000 |  | While he charges, mobs within this radius are frozen in place (add-on: 2000). |
| weapons | `shindenMaxSpeed` | `1.6` | 0.1 to 5.0 |  | Top speed of the Kyushu J7W1 Shinden in blocks per tick. |
| weapons | `shindenKamikazeDistance` | `15` | 0 to 128 |  | A Shinden flown this close to Godzilla detonates like a naval mine; its pilot bails out (add-on: 15). |
| weapons | `shindenInhaleKnockout` | `true` |  |  | While Godzilla takes his deep breath in just before the atomic breath's beam (from when his plates are all lit and his mouth opens: the last 5 s), a piloted Shinden brings him down in one hit: crashed into him (or blown up as it closes in, or flying on into him after its pilot ejected) or a Torrid burst into him takes all his health, and he collapses (and rests for downedSeconds). |
| weapons | `torridDamage` | `400.0` | 0.0 to 1_000_000.0 |  | Damage of each Torrid (Shinden cannon) burst (add-on: 400). |
| weapons | `torridRange` | `48` | 1 to 256 |  | Range of the Torrid in blocks (add-on: 40, in every direction; here it fires forward). |
| weapons | `mineBlastRadius` | `30` | 1 to 128 |  | Naval mine blast radius (add-on: 30). |
| weapons | `mineBlastDamage` | `255000.0` | 0.0 to Double.MAX_VALUE |  | Naval mine blast damage to everything except Godzilla and Shinden pilots (add-on: 255000). |
| weapons | `pilotBlastDamage` | `30.0` | 0.0 to Double.MAX_VALUE |  | Blast damage taken by Shinden pilots ('plot armour' in the add-on: 30). |
| playable | `playerGodzillaBreaksBlocks` | `true` |  |  | Playing as Godzilla (Walkers / ReMorphed): walking through buildings breaks them, each stride crushes a footprint, and his claws and jaws tear through what's built. Also needs breaksBlocks, the mobGriefing gamerule, and the player being allowed to build there. |
| playable | `playerGodzillaFootprints` | `true` |  |  | Playing as Godzilla: his strides crush footprints (with playerGodzillaBreaksBlocks). |
| playable | `playerGodzillaStepHeight` | `20` | 1 to 64 |  | Playing as Godzilla and climbing (not walking through things: each player picks with a key, M by default, or in the config screen): he steps straight up onto anything up to this many blocks high. |
| playable | `playerOdoBlocksPerSecond` | `12.0` | 1.0 to 20.0 |  | Playing as the Odo Island Monster: how fast he moves, in blocks per second on level ground, whenever he moves (no key to hold; sprinting doesn't add to it). Only the player playing as him. (Replaces playerOdoRunBlocksPerSecond, his speed while a Run key was held, in earlier versions.) |
| playable | `playerOdoBiteDamage` | `30.0` | 0.0 to 1000.0 |  | Playing as the Odo Island Monster: damage of his bite (left click). |
| king_ghidorah | `antiGravityBeamRadius` | `24.0` | 4.0 to 40.0 |  | How far round where his blue anti-gravity beams strike everything floats up into the air (creatures, players, Godzilla, vehicles, the street and its buildings) before he slams it all down, in blocks. |
| king_ghidorah | `antiGravityBeamLiftsBlocks` | `true` |  |  | Whether his anti-gravity beams tear blocks out of buildings and streets too (never with mobGriefing or godzillaBreaksBlocks off). |
| king_ghidorah | `antiGravityBeamMaxPieces` | `160` | 0 to 400 |  | How many pieces (up to 4 by 4 by 4 blocks each) of them it tears loose at most, each time: fewer is lighter on a slow computer. |
| king_ghidorah | `retreats` | `true` |  |  | When his health runs low (retreatHealthPercent), King Ghidorah takes to the air and flies away from whatever he's fighting, lands far off and lets it go (healing as Godzilla does while he has no target), and comes back to fight another day. Set false and he fights on to the end. (Also on the in-game config screen.) |
| king_ghidorah | `retreatHealthPercent` | `20` | 1 to 99 |  | How low his health (percent of its max) must fall before he retreats. |
| king_ghidorah | `ghidorahCorpseSeconds` | `60` | 0 to 36000 |  | When King Ghidorah dies he collapses and his corpse lies where he fell for this many seconds; then he gets up again or disintegrates (ghidorahGetsUp). Also on the in-game config screen. |
| king_ghidorah | `ghidorahGetsUp` | `false` |  |  | true: once ghidorahCorpseSeconds are up, King Ghidorah gets up again (his heads all back, his health whole). false: his corpse disintegrates, crumbling away into golden dust, and he's gone for good. (G-Ghidorah never gets up again, whatever this says.) Also on the in-game config screen. |
| king_ghidorah | `entranceStormDelayTicks` | `60` | 0 to 12000 |  | Ticks (20 a second) after his entrance has finished that his weather comes over the dimension he rose in (no rain, the sky overcast, lightning twice as often as in a thunderstorm; only where there's a sky: not the Nether or the End). Counted from the end of the entrance, not from his spawning. |
| king_ghidorah | `entranceStormDurationTicks` | `6000` | 0 to 1_000_000 |  | How long (ticks) his weather after his entrance lasts. 0: none. |
| g_ghidorah | `enableGGhidorah` | `true` |  |  | Whether G-Ghidorah exists at all: off, King Ghidorah never turns into him (his egg still spawns one). |
| g_ghidorah | `enableKingGhidorahTransformation` | `true` |  |  | King Ghidorah, brought down to kingGhidorahTransformationHealthThreshold of his health, turns into G-Ghidorah (once; whatever blow takes him there, even one that would kill him). |
| g_ghidorah | `kingGhidorahTransformationHealthThreshold` | `0.25` | 0.01 to 0.95 |  | The share of his max health King Ghidorah transforms at (0.25: a quarter). |
| g_ghidorah | `gGhidorahTransformationDurationTicks` | `400` | 100 to 2400 |  | How long the transformation takes (ticks, 20 a second); its animation plays over it. |
| g_ghidorah | `gGhidorahHealthLeftAfterTransformation` | `0.25` | 0.05 to 1.0 |  | G-Ghidorah's health when the transformation's done, a share of his max health (0.25: a quarter left; 1.0: whole). (It was gGhidorahPostTransformationHealthPercent, 1.0, before: that's no longer read.) |
| g_ghidorah | `gGhidorahHealthMultiplier` | `1.0` | 0.1 to 20.0 |  | His max health, as many times King Ghidorah's. |
| g_ghidorah | `gGhidorahSpeedMultiplier` | `1.0` | 0.1 to 5.0 |  | How fast he walks, as many times his own pace (nine tenths of King Ghidorah's: he is heavier). |
| g_ghidorah | `gGhidorahFlightSpeedMultiplier` | `1.0` | 0.1 to 5.0 |  | How fast he flies, as many times his own speed (0.95 of King Ghidorah's). |
| g_ghidorah | `gGhidorahAtomicChargeDurationTicks` | `160` | 20 to 1200 |  | His triple atomic breath's charge (ticks): his dorsal plates lighting up, front to back. |
| g_ghidorah | `gGhidorahAtomicBreathDurationTicks` | `100` | 20 to 600 |  | How long his three beams fire (ticks). |
| g_ghidorah | `gGhidorahAtomicRecoveryDurationTicks` | `80` | 10 to 600 |  | His recovery after firing (ticks): jaws closing, heads lowering, panting. |
| g_ghidorah | `gGhidorahAtomicBreathCooldownSeconds` | `45` | 0 to 3600 |  | Seconds before he can use his triple atomic breath again (counted from the end of his recovery). |
| g_ghidorah | `gGhidorahAtomicBreathDamage` | `40.0` | 0.0 to 100000.0 |  | Damage each beam does each tick to what it passes through (Godzilla takes his share as a rival's blow). |
| g_ghidorah | `gGhidorahAtomicBeamWidth` | `1.0` | 0.2 to 5.0 |  | How wide his beams are drawn and hit, as many times the standard width. |
| g_ghidorah | `gGhidorahAtomicBlastRadiusMultiplier` | `0.70` | 0.0 to 3.0 |  | Each beam's blast where it ends, as many times Godzilla Minus One's atomic blast (radii). |
| g_ghidorah | `gGhidorahUnstableBreath` | `true` |  |  | His beams unstable: each head's recoil throws its beam about (within the deviations below), the same on every client. false: the three hold steady on the target. |
| g_ghidorah | `gGhidorahRecoilStrength` | `1.1` | 0.0 to 2.0 |  | How hard the recoil throws his heads about, more and more as he goes on firing (1.0: up to the full deviations at the end of it; more: sooner. Never past them). |
| g_ghidorah | `gGhidorahCenterHeadHorizontalDeviation` | `15.0` | 0.0 to 90.0 |  | How far (degrees) his middle head's beam can swing left or right of the target. |
| g_ghidorah | `gGhidorahSideHeadHorizontalDeviation` | `45.0` | 0.0 to 120.0 |  | How far (degrees) his outer heads' beams can swing left or right. |
| g_ghidorah | `gGhidorahCenterHeadVerticalDownDeviation` | `15.0` | 0.0 to 90.0 |  | How far (degrees) his middle head's beam can dip below the target... |
| g_ghidorah | `gGhidorahCenterHeadVerticalUpDeviation` | `30.0` | 0.0 to 90.0 |  | ...and rise above it. |
| g_ghidorah | `gGhidorahSideHeadVerticalDownDeviation` | `35.0` | 0.0 to 90.0 |  | How far (degrees) his outer heads' beams can dip below the target... |
| g_ghidorah | `gGhidorahSideHeadVerticalUpDeviation` | `60.0` | 0.0 to 90.0 |  | ...and rise above it. |
| g_ghidorah | `gGhidorahSecondBeamDamageShare` | `0.5` | 0.0 to 1.0 |  | Two of his beams on the same one at once: how much of its damage the second does (0.5: half)... |
| g_ghidorah | `gGhidorahThirdBeamDamageShare` | `0.25` | 0.0 to 1.0 |  | ...and the third. |
| g_ghidorah | `gGhidorahDeterioration` | `true` |  |  | Whether he wears out as his last quarter of health goes: twitching, light leaking from his plates and then cracks of it in him, breathing hard, his recoil worse, his wings unsteady, and at the last biting faster. |
| g_ghidorah | `gGhidorahImmediateAtomicBreath` | `true` |  |  | Straight after his transformation, he charges his triple atomic breath. |
| g_ghidorah | `gGhidorahSynchronizedGodzillaBreath` | `true` |  |  | As he starts charging, a Godzilla he's fighting starts charging his own breath at him (if he can). |
| g_ghidorah | `gGhidorahCinematicDeath` | `true` |  |  | Killed by Godzilla Minus Zero's atomic breath, he is driven back on his feet, his own beams torn up into the sky, cracks of light spreading through him, and blows apart (nothing left of him). false: he falls as King Ghidorah does. |
| g_ghidorah | `gGhidorahPushBackSpeed` | `10.0` | 0.0 to 60.0 |  | How fast Minus Zero's first beam drives him back as he dies (blocks a second). |
| g_ghidorah | `gGhidorahSecondPushBackSpeed` | `30.0` | 0.0 to 60.0 |  | ...and how fast his second beam does, until he blows apart with it. |
| g_ghidorah | `gGhidorahPushBackRipsTerrain` | `true` |  |  | Whether his feet rip the ground open as he's driven back (also needs mobGriefing). |
| g_ghidorah | `gGhidorahTransformDistance` | `110.0` | 0.0 to 160.0 |  | King Ghidorah, struck down to his transformation's threshold, flies this many blocks back from whoever he's fighting, lands and turns into G-Ghidorah there (Godzilla waiting for him); then they charge their breaths at each other from there. 0: he transforms where he stands. (It replaces gGhidorahFlyBackDistance, which was 60: that's no longer read.) |
| g_ghidorah | `gGhidorahAtomicDeathDurationTicks` | `160` | 40 to 1200 |  | How long that death takes (ticks), before he blows apart: by a player's breath as Minus Zero, or a blow. (By Godzilla Minus Zero's own two beams it goes by them: 160 from the first, blowing apart with the second.) |
| g_ghidorah | `gGhidorahDeathExplosionTerrainDamage` | `true` |  |  | Whether his death's explosion breaks the ground and what's built (also needs mobGriefing). |
| g_ghidorah | `gGhidorahDeathExplosionRadiusMultiplier` | `0.8` | 0.0 to 3.0 |  | His death's explosion, as many times Godzilla Minus One's atomic blast (radii). |
| g_ghidorah | `gGhidorahParticles` | `true` |  |  | His sparks, glow particles and smoke (his charge, his beams, his transformation and death). |
| g_ghidorah | `gGhidorahScreenShake` | `true` |  |  | The ground shaking (camera) with his transformation, his beams and his death. |
| ghidorah | `bossFlightSpeedPercent` | `100` | 25 to 400 |  | Boss Flight Speed: how fast Ghidorah (the one-headed wyvern) flies, as a percent of its own speed (100: 26 blocks a second). Its takeoff, circling, banking, attack passes and landing all go by it. Read by the server every tick, so a change takes hold at once, mid-flight. Also on the in-game config screen. |
| ghidorah | `ghidorahMaxHealth` | `1000.0` | 2.0 to 1_000_000.0 |  | Ghidorah's health. At half of it the hit that crosses it stops there (exactly half), it's forced down and pinned struggling for 800 ticks, and from then on arrows and guns can't hurt it (melee and the Lightning Rod Spear still can). |
| ghidorah | `ghidorahAccuracyOnFoot` | `85` | 50 to 100 |  | How many of Ghidorah's attacks at a player on foot are aimed true at them (percent): the rest it misjudges, overshoots or thinks better of, never two running. Its attacks at villagers, golems, other mobs and anything driven or sailed (whoever's in it) are always aimed true, but for its lightning at an aircraft: 35 percent of that strikes. A true one can still be dodged. |
| ghidorah | `ghidorahBiteRadius` | `3.75` | 2.0 to 7.0 |  | How close to Ghidorah's closing jaws something has to be to be bitten (blocks). |
| ghidorah | `ghidorahBiteReach` | `38.0` | 30.0 to 45.0 |  | How far Ghidorah's bite reaches on foot (blocks, from the middle of it): it bites at what's this near, and lunges no further for it. (In the air, after an aircraft, it's as it was.) |
| ghidorah | `enableGhidorahPassiveTrampling` | `true` |  |  | Ghidorah (the one-headed one) crushes what its feet come down on as it walks, without stopping to stamp on it. |
| ghidorah | `enableGhidorahMobDisplacement` | `true` |  |  | What's beside Ghidorah's legs as it walks is pushed out of their way. |
| ghidorah | `enableGhidorahImprovedStuckRecovery` | `true` |  |  | Ghidorah, getting nowhere, works out what's stopping it and gets by step by step: pushes small creatures aside, steps round, breaks through, and only then takes off. Off: it takes off. |
| ghidorah | `enableGhidorahPhysicalDestruction` | `true` |  |  | Each part of Ghidorah's body (feet, legs, chest, neck, claws, wings, tail) breaks what it really touches. Off: whatever's built in the box round it is trodden flat, as before. Either way only as mobGriefing and godzillaBreaksBlocks allow. |
| ghidorah | `enableGhidorahLandingDestruction` | `true` |  |  | Ghidorah coming down breaks what's round its feet, more the harder it lands; brought down out of the sky it smashes a wide crater of ruin. |
| ghidorah | `enableGhidorahStructuralCollapse` | `true` |  |  | What Ghidorah leaves without support falls in (only while enableStructuralCollapse is on too). |
| ghidorah | `enableGhidorahAircraftPursuit` | `true` |  |  | Ghidorah hunts aircraft with its whole repertoire: from behind, from the side, from above, beside the cockpit, low over the land, and looks for one it's lost. Off: it only hangs on their tail. |
| ghidorah | `enableGhidorahAerialBite` | `true` |  |  | Ghidorah bites aircraft in the air. |
| ghidorah | `enableGhidorahAerialInterception` | `true` |  |  | Ghidorah cuts in on aircraft from the side. |
| ghidorah | `enableGhidorahDivingAttack` | `true` |  |  | Ghidorah climbs above aircraft and dives on them. |
| ghidorah | `enableGhidorahParallelFlight` | `true` |  |  | Ghidorah now and then flies beside an aircraft's cockpit for a few seconds. |
| ghidorah | `enableGhidorahLowAltitudePursuit` | `true` |  |  | Ghidorah follows aircraft down low, over treetops and roofs. |
| ghidorah | `enableGhidorahPredictiveLightning` | `true` |  |  | Ghidorah aims its lightning where an aircraft will be when it fires, and follows it (slowly) with the beam. |
| ghidorah | `enableGhidorahAdvancedFlightPhysics` | `true` |  |  | Ghidorah takes time to gather speed, slow down, bank and pull out of a dive as it hunts aircraft. |
| ghidorah | `ghidorahAircraftDetectionRange` | `400.0` | 50.0 to 1000.0 |  | How far off Ghidorah sees an aircraft (blocks). |
| ghidorah | `ghidorahAircraftEngineDetectionRange` | `500.0` | 50.0 to 1000.0 |  | How far off it hears one with its engine running, in sight or not (blocks). |
| ghidorah | `ghidorahAircraftPursuitRange` | `800.0` | 100.0 to 1500.0 |  | How far it follows one before it gives up (blocks). (It only goes where the world's loaded.) |
| ghidorah | `ghidorahAircraftMemorySeconds` | `25` | 5 to 120 |  | How long it looks for an aircraft it's lost. |
| ghidorah | `ghidorahNormalPursuitSpeedMultiplier` | `1.05` | 0.5 to 2.0 |  | How fast it goes after an aircraft, next to that aircraft's cruising speed. |
| ghidorah | `ghidorahClosingSpeedMultiplier` | `1.15` | 0.5 to 2.5 |  | ...closing in on it. |
| ghidorah | `ghidorahAggressivePursuitSpeedMultiplier` | `1.25` | 0.5 to 2.5 |  | ...attacking it. |
| ghidorah | `ghidorahDivingSpeedMultiplier` | `1.45` | 0.5 to 3.0 |  | ...diving on it. |
| ghidorah | `ghidorahAerialBiteCooldownMin` | `4.0` | 1.0 to 60.0 |  | Between its bites in the air, at the least (seconds). |
| ghidorah | `ghidorahAerialBiteCooldownMax` | `7.0` | 1.0 to 60.0 |  | ...and at the most. |
| ghidorah | `ghidorahNormalBankAngle` | `30.0` | 0.0 to 60.0 |  | How far over it banks, turning in flight (degrees). |
| ghidorah | `ghidorahMaximumBankAngle` | `55.0` | 0.0 to 80.0 |  | ...and in a hard turn after an aircraft. |
| ghidorah | `ghidorahPassiveTramplingIntervalTicks` | `3` | 1 to 20 |  | How often what's at its feet is looked at (ticks; its feet coming down always are). |
| ghidorah | `ghidorahResurrectsAs` | `"godzillaminusone:king_ghidorah"` |  |  | What rises when Ghidorah's resurrection ritual ends (the last lightning strike on its corpse): an entity id. Exactly one is spawned. If the id isn't an entity in this game, the corpse waits (the ritual stays pending, the server log and nearby players are told) until it's set right. |
| ghidorah | `ghidorahTransformation` | `true` |  |  | When what rises is King Ghidorah: Ghidorah's corpse lies still for 10 seconds, then turns into him in sight (two more necks and heads growing out of its shoulders, its tail splitting in two, his golden scales coming through its hide, his back spikes and wings coming out; he gets up and roars), rather than him appearing in its place at its end. |
| ghidorah | `kingGhidorahDestroysNearestVillage` | `true` |  |  | Risen from Ghidorah, King Ghidorah makes for the nearest village (or settlement registered with /godzilla settlement register) and destroys it, its villagers and its buildings, his anti-gravity beams first, before anything else; then the next, and the next. Whoever hurts him he turns on. (What he breaks: as anywhere, with mobGriefing and godzillaBreaksBlocks.) |
| ghidorah | `kingGhidorahDestroysStructures` | `true` |  |  | Whatever's built that he can see (within 220 blocks: a village, your house, another mod's structures) King Ghidorah tears up with his anti-gravity beams, with nobody to hunt, or now and then as he hunts them. (Not with antiGravityBeamLiftsBlocks, mobGriefing or godzillaBreaksBlocks off.) |
| ghidorah | `kingGhidorahGravityBeamsPerFight` | `2` | 0 to 100 |  | How many times in a fight King Ghidorah fires his gravity beams (the golden ones, with lightning) at Godzilla. The fight's over once he's had no Godzilla to fight for a minute. 0: never. |
| ghidorah | `ghidorahTransformationCameraShake` | `true` |  |  | The ground shaking for those nearby (within 160 blocks, less the further off) as Ghidorah turns into King Ghidorah: at each lightning strike, each surge of his growth, and as he gets up and roars. |
| ghidorah | `ghidorahTransformationCameraShakeIntensity` | `1.0` | 0.0 to 5.0 |  | How hard it shakes (1: as set; 0: not at all). |
| kaiju_movement | `proceduralMovement` | `true` |  |  | The monsters' own movement over their animations: heads turning to what they're minding, necks and tails following, breathing, blinking and the rest of their habits. (Only how they look: nothing they do.) |
| kaiju_movement | `godzillaInstincts` | `true` |  |  | What Godzilla (Minus One and Minus Zero) does on his own time: stops to look about him, turns to where he's hit from and to what blows up near him and goes to see, looks a player far off over before he makes up his mind about them, remembers for a minute who hurt him, tires of chasing something small, swims under for a while. Never while a fight, a scene or an encounter has him. |
| radar | `radarRedDistance` | `150` | 8 to 4096 |  | The monster radar's light turns red with Godzilla (Minus One or Minus Zero) or Ghidorah (the wyvern or King Ghidorah) this close (blocks) to whoever holds it. |
| radar | `radarYellowDistance` | `400` | 16 to 8192 |  | ...and yellow with one this close (getting close); further off, or none about, it's green. |
| tail_whip | `enableImprovedTailWhip` | `true` |  |  | Godzilla's (Minus One's and Minus Zero's) tail whip: his whole body turning to sweep his tail round through what's beside or behind him, breaking what it actually passes through (left or right, whichever side it's on). Off: his old spin and whip instead. |
| tail_whip | `godzillaMinusOneTailWhipDuration` | `110` | 30 to 400 |  | How long Minus One's tail whip takes (ticks; 20 a second). Everything in it, its blows, sounds and shaking, keeps pace. |
| tail_whip | `godzillaMinusZeroTailWhipDuration` | `110` | 30 to 400 |  | How long Minus Zero's tail whip takes (ticks). (The tail swipe from the Godzilla -0.0 add-on takes 110: 5.5 s, both of them. A world made before 0.2.0 keeps the length it had: 90 for Minus One.) |
| tail_whip | `tailWhipSpeed` | `1.5` | 0.25 to 4.0 |  | How much faster than its duration above the tail whip plays (both of them): 1.5 is half as fast again (110 ticks in 73). 1.0: as long as its duration says. |
| tail_whip | `godzillaMinusZeroTailAttackSpeed` | `1.5` | 0.25 to 4.0 |  | How much faster again all of Minus Zero's tail attacks go (his tail whip, on top of tailWhipSpeed, and his tail strike: the plate at the tip of his tail lighting, and its swipe): 1.5 is half as fast again. |
| tail_whip | `tailWhipBlockDestruction` | `true` |  |  | Whether the tail whip breaks what's built where the tail goes through it (it also needs godzilla.breaksBlocks and the mobGriefing game rule). |
| tail_whip | `tailWhipDirectionalKnockback` | `true` |  |  | Whether what the tail hits is flung the way the tail is going (off: straight away from him). |
| tail_whip | `tailWhipDamageMultiplier` | `1.0` | 0.0 to 100.0 |  | The tail whip's damage, as many times his spin's (0.4 of his attack damage). |
| tail_whip | `tailWhipKnockbackMultiplier` | `1.0` | 0.0 to 10.0 |  | How hard the tail whip flings what it hits. |
| tail_whip | `tailWhipCameraShake` | `true` |  |  | Whether the tail whip shakes the view of players near the tail (none 100 blocks or more from it). |
| tail_whip | `tailWhipCameraShakeIntensity` | `1.0` | 0.0 to 5.0 |  | How hard it shakes it (1: as made). |
| tail_whip | `tailWhipDebrisParticles` | `true` |  |  | Whether the tail whip throws up dust and debris (blocks thrown off along the tail, dust at his feet). |
| tail_whip | `tailWhipParticleDensity` | `1.0` | 0.0 to 4.0 |  | How much dust and debris (1: as made). |
| tail_whip | `tailWhipSoundVolume` | `1.0` | 0.0 to 4.0 |  | How loud the tail whip's sounds are (1: as made). |
| tail_whip | `tailWhipLeftAndRightVariations` | `true` |  |  | Whether he whips to whichever side what he's after is on (off: always round to his right). |
| tail_whip | `tailWhipDownwash` | `10.0` | 0.0 to 40.0 |  | How far (blocks, at Minus One's size) below his tail what's under it is still hit as it sweeps round over it (the tail swipe from the add-on goes round at knee height, over people on the ground; 0: only what the tail itself goes through). Blocks break only where the tail itself goes. |
| combat_animations | `updatedMinusOneTailSwipe` | `true` |  |  | Minus One's tail whip as the tail swipe of the Godzilla -0.0 add-on (GojiDraw and Wan Mine), on his own model: a whole turn round on the foot he pivots on, his tail swung round with it. Off: his tail whip of 0.1.0 (the legacy one, a sweep of 110-150 degrees). |
| combat_animations | `updatedMinusZeroTailSwipe` | `true` |  |  | The same for Minus Zero's. |
| combat_animations | `updatedStomps` | `true` |  |  | Godzilla's stomp (Minus One's and Minus Zero's) as the add-on's two (stomp_1 with his right foot, stomp_2 with his left, whichever side what he's after is on), its blow where and when that foot comes down. Off: his old stomp. |
| combat_animations | `updatedScratches` | `true` |  |  | His claw swipes as the add-on's two scratches (scratch_1 with his left hand, scratch_2 with his right), his whole upper body in them, the blow as the claws go across in front of him. Off: his old swipes. |
| combat_animations | `minusZeroChargeAnimation` | `true` |  |  | Minus Zero's atomic breath charge as the add-on's heat ray (charging, firing, the recoil and the recovery), his plates lighting from his tail's tip to his neck as its twenty stages do. Off: his charge of 0.1.0. (Minus One's charge is never changed.) |
| combat_animations | `minusZeroRoarVariants` | `true` |  |  | Minus Zero's three roars from the add-on (roar_1 territorial, roar_2 aggressive, roar_3 dominance), each as it fits what he's roaring at, never the same one twice running. Off: his one old roar. |
| combat_animations | `environmentalContactEffects` | `true` |  |  | Dust where his feet come down in his stomps and where his claws rake across. |
| performance | `destructionBlocksPerTick` | `24000` | 1000 to 200000 |  | How many blocks the blasts going on in a dimension look at in a tick, all of them together: with several at once, or a lower number, they take longer to spread, and the server keeps up. (Buildings coming down: collapseBlocksPerTick; the breath's trench: its own.) |
| destruction_aftermath | `structuralCollapse` | `true` |  |  | What's left of a building that stands on nothing any more (or on far too little of itself) after one of them has torn through it comes down a moment later, creaking first, the way it was hit. |
| destruction_aftermath | `collapseBlocksPerTick` | `160` | 10 to 2000 |  | How many blocks of each falling building come down a tick. (Less: slower, and lighter on the server.) |
| destruction_aftermath | `collapseDebris` | `90` | 0 to 500 |  | How many of a falling building's blocks fly as debris; the rest just break. |
| destruction_aftermath | `treesFall` | `true` |  |  | Trees they knock down fall over, away from the blow, instead of just breaking. |
| destruction_aftermath | `shockwavesShatterWindows` | `true` |  |  | Stomps, heavy landings and atomic blasts shatter the windows round them. |
| destruction_aftermath | `waterEntersCraters` | `true` |  |  | Water beside a crater, a trench or a deep footprint runs into it. |
| destruction_aftermath | `aftermathMinutes` | `15` | 0 to 240 |  | For how many minutes an atomic blast's crater stays radioactive and smoking, less and less. 0: not at all. |
| destruction_aftermath | `aftermathRadiation` | `true` |  |  | Whether being there meanwhile (and in the water there, further out) gives you Radiation. The hazmat suit keeps it off. |
| destruction_aftermath | `aftermathRecovery` | `true` |  |  | Whether the burnt ground slowly grows over again meanwhile. (What was built there is never put back.) |
| atomic_trench | `atomicGroundTrench` | `true` |  |  | His beam leaves a trench where it touches the ground. |
| atomic_trench | `scorchedTerrain` | `true` |  |  | The trench's floor and broken edges are scorched (blackstone, basalt, smooth basalt, tuff, deepslate, cobbled deepslate). Off: it's only dug out. |
| atomic_trench | `debrisParticles` | `true` |  |  | Dust, smoke, debris and steam where the beam tears up the ground (and boiling where it runs over water). |
| atomic_trench | `cinematicScale` | `1.0` | 0.25 to 4.0 |  | How wide the trench is, times the beam's own width (1.0: as wide as the beam, the mod's own scale). Raise it for a cinematic gash (the add-on's own is about 3). |
| atomic_trench | `depth` | `3` | 1 to 10 |  | How deep the trench is dug at its middle, in blocks, where the beam runs along the ground (shallower where it only skims it, and at its edges). |
| atomic_trench | `terrainBudgetPerTick` | `3000` | 200 to 50000 |  | At most this many blocks of trench are dug a tick, for every beam together (the rest wait for the next tick): lower it if digging lags a server. |
| atomic_trench | `sparesBlockEntities` | `true` |  |  | Chests, furnaces, signs, command blocks and every other block with stored contents are left alone. |
| atomic_trench | `sparesSettlements` | `true` |  |  | The ground inside settlements registered with /godzilla settlement register is left alone. |
| intimidation | `enableUnderwaterIntimidation` | `true` |  |  | Godzilla Minus Zero's underwater intimidation display: a player under water (eyes and all) near him, in his sight, and he slows, keeps his distance, and his plates and eyes pulse with the owner's recording, as loud as it is. Only Minus Zero; only for a player under water. |
| intimidation | `underwaterIntimidationDetectionRange` | `100` | 8 to 256 |  | How near (blocks) a player under water has to be for him to start it; further than this, it ends. |
| intimidation | `underwaterIntimidationMinimumDistance` | `20` | 0 to 200 |  | He never comes closer than this (blocks) to the player while it lasts. |
| intimidation | `underwaterIntimidationPreferredDistance` | `40` | 4 to 200 |  | How far off (blocks) he keeps, circling the player (30 to 60 about it as he goes). |
| intimidation | `underwaterIntimidationActivationChance` | `1.0` | 0.0 to 1.0 |  | The chance he starts it when everything's right for it (1: every time). |
| intimidation | `underwaterIntimidationCooldown` | `2400` | 0 to 72000 |  | Ticks (20 a second) after one display ends or is broken off before he starts another (120 s). |
| intimidation | `underwaterIntimidationSwimmingSpeedMultiplier` | `0.35` | 0.0 to 2.0 |  | How fast he swims during it, as many times his usual speed. |
| intimidation | `minusZeroDiveDepth` | `0` | 0 to 320 |  | Minus Zero swims under the water only where it's deeper than this many blocks; anywhere shallower he swims at the surface, his dorsal fins out of it. 0: his own height (about 68 blocks; most of Minecraft's oceans are shallower, so there he's always at the surface). |
| intimidation | `underwaterIntimidationRequiresLineOfSight` | `true` |  |  | Whether he has to be able to see the player to start it (water doesn't hide him; rock does). |
| intimidation | `underwaterIntimidationEndingRecording` | `true` |  |  | Whether, once the recording is over, the owner's closing recording (...intimidation_end) follows, his glow following it too, before he turns away. Off: he turns away when the first is over. |
| intimidation | `enableAudioReactiveGlow` | `true` |  |  | Whether his plates and eyes glow with the recording (off: he only slows and circles, and it plays). |
| intimidation | `intimidationAudioThresholdDbFS` | `-12.0` | -60.0 to 0.0 |  | The recording's level (dBFS, its loudest sample in each 10 ms) above which his plates and eyes start to glow. |
| intimidation | `intimidationFullBrightnessDbFS` | `-2.0` | -60.0 to 0.0 |  | The level (dBFS) at which they're as bright as they get. |
| intimidation | `intimidationDorsalAttackMilliseconds` | `40` | 1 to 2000 |  | How quickly his plates brighten as it gets louder (ms). |
| intimidation | `intimidationDorsalPeakHoldMilliseconds` | `60` | 0 to 2000 |  | How long his plates hold their brightest at a peak (ms). |
| intimidation | `intimidationDorsalReleaseMilliseconds` | `300` | 1 to 5000 |  | How long his plates take to fade as it gets quieter (ms). |
| intimidation | `intimidationEyeAttackMilliseconds` | `30` | 1 to 2000 |  | The same for his eyes (ms). |
| intimidation | `intimidationEyePeakHoldMilliseconds` | `80` | 0 to 2000 |  |  |
| intimidation | `intimidationEyeReleaseMilliseconds` | `450` | 1 to 5000 |  |  |
| intimidation | `intimidationAudioVisualOffsetMilliseconds` | `0` | -2000 to 2000 |  | Shifts the glow against the sound (ms; more: the glow later), if your sound comes late or early. |
| intimidation | `underwaterIntimidationGlowIntensity` | `1.0` | 0.0 to 4.0 |  | How bright his plates' glow is (1: as made). |
| intimidation | `underwaterIntimidationEyeGlowIntensity` | `1.0` | 0.0 to 4.0 |  | How bright his eyes' glow is (1: as made). |
| intimidation | `underwaterIntimidationSoundVolume` | `1.0` | 0.0 to 1.0 |  | How loud the recording is (1: as recorded). Only the sound: the glow follows the recording, whatever this is. |
| intimidation | `underwaterIntimidationEnvironmentalGlowRadius` | `25` | 0 to 100 |  | How far round his back the water lights up blue with the loudest of it (blocks). |
| intimidation | `underwaterIntimidationCameraShake` | `true` |  |  | Whether the loudest of it gently shakes your view (more the nearer him you are). |
| intimidation | `intimidationCameraShakeThresholdDbFS` | `-6.0` | -60.0 to 0.0 |  | The level (dBFS) above which it shakes your view. |
| intimidation | `underwaterIntimidationCameraShakeIntensity` | `0.25` | 0.0 to 2.0 |  | How hard (0 to 2). |
| intimidation | `underwaterIntimidationParticles` | `true` |  |  | Whether specks and bubbles in the water round him show up as he glows. |
| intimidation | `underwaterIntimidationDebugDisplay` | `false` |  |  | A readout on screen while a display is on: the recording's time and level, his glow, its state. |
| natural_encounters | `preset` | `Preset.CUSTOM` |  |  | The last preset applied (/godzilla preset <name>, or the settings screen): SURVIVAL, HORROR, CINEMATIC, PERFORMANCE, or CUSTOM. Changing it here does nothing by itself; applying one sets the settings it's for. |
| natural_encounters | `naturalEncountersEnabled` | `true` |  |  | Godzilla comes on his own, now and then. |
| natural_encounters | `minimumWorldAgeDays` | `3` | 0 to 1000 |  | Not until the world is this many days old (Minecraft days, 20 minutes each). |
| natural_encounters | `minimumCooldownDays` | `3` | 0 to 1000 |  | At least this many days between one natural encounter and the next... |
| natural_encounters | `maximumCooldownDays` | `5` | 0 to 1000 |  | ...and at most this many (a random time between the two). |
| natural_encounters | `encounterCheckIntervalSeconds` | `120` | 5 to 3600 |  | How often (seconds) the server considers starting one, once the cooldown's over. |
| natural_encounters | `encounterProbability` | `0.15` | 0.0 to 1.0 |  | The chance, each time it considers it, that one starts. |
| natural_encounters | `maximumNaturalGodzillasPerDimension` | `1` | 1 to 4 |  | At most this many natural Godzillas in a dimension at once (the encounter system's own; any others aren't counted). |
| natural_encounters | `protectedWorldSpawnRadius` | `300` | 0 to 10000 |  | None comes within this many blocks of the world's spawn. |
| natural_encounters | `minimumSpawnDistance` | `150` | 32 to 1000 |  | He comes from at least this far (blocks) from the player he comes for... |
| natural_encounters | `maximumSpawnDistance` | `300` | 48 to 2000 |  | ...and at most this far. Out at sea, an island or a coastline first. |
| natural_encounters | `overworldSpawning` | `true` |  |  |  |
| natural_encounters | `netherSpawning` | `false` |  |  |  |
| natural_encounters | `endSpawning` | `false` |  |  |  |
| natural_encounters | `otherDimensionSpawning` | `false` |  |  | Any other mod's dimensions. |
| natural_encounters | `minusOneSelectionWeight` | `80` | 0 to 1000 |  | How often it's Minus One that comes, against Minus Zero (out of the two weights together). |
| natural_encounters | `minusZeroSelectionWeight` | `20` | 0 to 1000 |  |  |
| natural_encounters | `warningMinimumSeconds` | `20` | 0 to 600 |  | How long (seconds) the signs of him last before he comes (a random time between the two). |
| natural_encounters | `warningMaximumSeconds` | `60` | 0 to 600 |  |  |
| natural_encounters | `peacefulSightingChance` | `0.35` | 0.0 to 1.0 |  | The chance (before his personality has its say) that, having looked, he only goes: a sighting, no fight. |
| natural_encounters | `rampageMinimumSeconds` | `60` | 10 to 3600 |  | How long (seconds) a rampage lasts out in the open, before he loses interest (a village's is set below). |
| natural_encounters | `rampageMaximumSeconds` | `180` | 10 to 3600 |  |  |
| natural_encounters | `maximumHistoryEntries` | `50` | 1 to 1000 |  | How many past encounters are remembered (/godzilla encounter history; it steers who's chosen next). |
| personalities | `personalitiesEnabled` | `true` |  |  | Encounter Godzillas act on their personality (off: they behave as any other Godzilla does). |
| personalities | `aggressionMultiplier` | `1.0` | 0.0 to 5.0 |  | How quickly his aggression rises (1: as made). |
| personalities | `curiosityMultiplier` | `1.0` | 0.0 to 5.0 |  | How quickly his curiosity rises (1: as made). |
| ocean_encounters | `oceanEncountersEnabled` | `true` |  |  |  |
| ocean_encounters | `minimumEncounterDistance` | `100` | 32 to 1000 |  | He comes from at least this far (blocks) off... |
| ocean_encounters | `maximumEncounterDistance` | `200` | 48 to 2000 |  | ...and at most this far. |
| ocean_encounters | `circlingMinimumDistance` | `35` | 8 to 200 |  | How far off (blocks) he circles them (somewhere between the two, changing as he goes). |
| ocean_encounters | `circlingMaximumDistance` | `75` | 8 to 300 |  |  |
| ocean_encounters | `minusOneIntimidationChance` | `0.25` | 0.0 to 1.0 |  | The chance he shows himself (his intimidation) before he comes after them: Minus One... |
| ocean_encounters | `minusZeroIntimidationChance` | `0.65` | 0.0 to 1.0 |  | ...Minus Zero. |
| ocean_encounters | `minusOneFalseDepartureChance` | `0.10` | 0.0 to 1.0 |  | The chance that, gone, he isn't: he comes back. Minus One... |
| ocean_encounters | `minusZeroFalseDepartureChance` | `0.35` | 0.0 to 1.0 |  | ...Minus Zero. |
| ocean_encounters | `minimumReappearanceDelaySeconds` | `30` | 0 to 3600 |  | How long (seconds) he stays away before he's back (a random time between the two). |
| ocean_encounters | `maximumReappearanceDelaySeconds` | `120` | 0 to 3600 |  |  |
| ocean_encounters | `maximumFalseDepartures` | `1` | 0 to 10 |  | At most this many times an encounter. |
| settlement_invasions | `settlementInvasionsEnabled` | `true` |  |  |  |
| settlement_invasions | `minimumVillagers` | `4` | 0 to 100 |  | A village counts with at least this many villagers... |
| settlement_invasions | `minimumBeds` | `3` | 0 to 100 |  | ...this many beds... |
| settlement_invasions | `requireBell` | `true` |  |  | ...and a bell. |
| settlement_invasions | `minimumApproachDistance` | `175` | 48 to 2000 |  | He comes from at least this far (blocks) off... |
| settlement_invasions | `maximumApproachDistance` | `300` | 48 to 2000 |  | ...at most this far. |
| settlement_invasions | `warningDurationSeconds` | `45` | 0 to 600 |  | How long (seconds) the warning (sirens, the bell, footsteps) lasts before he's on his way in. |
| settlement_invasions | `minimumInvasionMinutes` | `5` | 1 to 120 |  | How long (minutes) he stays (a random time between the two). |
| settlement_invasions | `maximumInvasionMinutes` | `10` | 1 to 120 |  |  |
| settlement_invasions | `settlementCooldownDays` | `5` | 0 to 1000 |  | A settlement isn't invaded again for this many days. |
| settlement_invasions | `manualSettlementRegistration` | `true` |  |  | Settlements registered by hand (/godzilla settlement register; your own builds, a city map) can be invaded. |
| settlement_invasions | `naturalSettlementTerrainDamage` | `false` |  |  | In a natural invasion, he breaks the settlement's blocks (off: he fights and roars there, but its buildings stand). A fight you start yourself, or a command's, is unaffected. |
| environmental_effects | `environmentalEffectsEnabled` | `true` |  |  |  |
| environmental_effects | `animalsFlee` | `true` |  |  | Animals run from him. |
| environmental_effects | `villagersHide` | `true` |  |  | Villagers take shelter (as at a rung bell) when he's near. |
| environmental_effects | `environmentalRange` | `180` | 16 to 512 |  | How far (blocks) from him his footsteps, rumbling and shaking reach (less the further off). |
| air_raid_siren | `detectionRadius` | `250` | 8 to 1024 |  | It sounds with a monster (not one a player plays as) this near (blocks). |
| air_raid_siren | `audibleRadius` | `180` | 16 to 512 |  | How far (blocks) it's heard. |
| air_raid_siren | `volume` | `1.0` | 0.0 to 4.0 |  | How loud (1: as recorded). |
| air_raid_siren | `automaticDeactivationSeconds` | `30` | 5 to 3600 |  | How long (seconds) it keeps sounding once nothing's keeping it on (switched on by hand: this long). |
| advanced_radar | `advancedRadar` | `true` |  |  |  |
| advanced_radar | `maximumDetectionDistance` | `600` | 32 to 8192 |  | It picks up nothing further than this (blocks). |
| advanced_radar | `orangeDistance` | `200` | 8 to 8192 |  | Orange (coming closer): one this near, or nearer than yellow and closing in. |
| advanced_radar | `redDistance` | `100` | 4 to 4096 |  | Red (immediate danger) this near. (Yellow: radarYellowDistance; the plain radar's red: radarRedDistance.) |
| advanced_radar | `signalInterference` | `true` |  |  | Interference (white): near an atomic blast or deep radiation it loses the signal for a while. |
| advanced_radar | `certainty` | `0.8` | 0.0 to 1.0 |  | How sure it is (1: exact; less, its direction and distance wander more, deep under water most). |
| cinematic_controls | `cinematicMode` | `false` |  |  |  |
| cinematic_controls | `stageTimeMultiplier` | `1.0` | 0.1 to 10.0 |  | An encounter's timed stages last this many times as long (1: as usual). |
| cinematic_controls | `randomSeed` | `0L` | Long.MIN_VALUE to Long.MAX_VALUE |  | A seed for an encounter's random choices, so a scene can be done again the same (0: random every time). |
| ghidorah_meteor | `meteorEntrance` | `true` |  |  | Ghidorah comes as a meteor (off: his 0.1.0 entrance, his meteor breaking open on its own). |
| ghidorah_meteor | `meteorScale` | `1.0` | 0.75 to 2.0 |  | The meteor's size. At 1 it's about 55 by 51 blocks and 68 high, the smallest that hides him curled up inside (48 by 48 by 42 at the least). It's never made smaller than he needs. |
| ghidorah_meteor | `atmosphericEntrySeconds` | `12` | 5 to 60 |  | How long (seconds) it's seen falling before it lands. |
| ghidorah_meteor | `activationDistance` | `35` | 4 to 256 |  | A player this near (blocks) the meteor's outside wakes him... |
| ghidorah_meteor | `activationDwellSeconds` | `2` | 0 to 60 |  | ...having stayed that near this long (seconds). |
| ghidorah_meteor | `settlingSeconds` | `15` | 0 to 600 |  | Nothing wakes him until this long (seconds) after it lands. |
| ghidorah_meteor | `creativePlayersActivate` | `false` |  |  | A player in creative mode wakes him too (spectators never do). |
| ghidorah_meteor | `dormantEffects` | `true` |  |  | Now and then, while he sleeps: smoke from its cracks, pebbles falling, rumbling inside, a flicker of gold. |
| ghidorah_meteor | `remnantFraction` | `0.4` | 0.0 to 1.0 |  | How much of the meteor is left standing once he's out (its broken shell, about). |
| ghidorah_meteor | `blocksPerTick` | `2500` | 100 to 50000 |  | At most this many of its blocks are placed or broken a tick (lower it if it lags a server). |
| ghidorah_meteor | `useOhMyMeteorsRock` | `true` |  |  | With Oh My Meteors installed, its meteoric rock goes into the meteor's crust (without it, the mod's own). |
| ghidorah_meteor | `dormantRadarSignal` | `true` |  |  | While he sleeps, a monster radar near the meteor now and then picks up something it can't name (purple). |
| ghidorah_meteor | `villageSearchDistance` | `2000` | 64 to 10000 |  | Out of it, he flies to the nearest village or settlement within this many blocks. |
| ghidorah_meteor | `cruiseAltitudeMinimum` | `60` | 16 to 256 |  | He flies there this high (blocks above the ground beneath him: between the two)... |
| ghidorah_meteor | `cruiseAltitudeMaximum` | `100` | 16 to 256 |  |  |
| ghidorah_meteor | `invasionMinimumMinutes` | `5` | 1 to 120 |  | ...and stays there this long (minutes, between the two). |
| ghidorah_meteor | `invasionMaximumMinutes` | `10` | 1 to 120 |  |  |
| ghidorah_meteor | `invasionUntilAbandoned` | `false` |  |  | He stays until the village is empty, or he's beaten, however long that takes. |
| emily | `emilyTakeoffTimeSeconds` | `12.0` | 1.0 to 120.0 |  | How long (seconds) she runs along the water, full power held from rest, before she lifts off: how fast she gains speed is worked out from this and emilyTakeoffSpeed. |
| emily | `emilyTakeoffSpeed` | `24.0` | 5.0 to 80.0 |  | The speed (blocks a second) she lifts off at. |
| emily | `emilyCruiseSpeed` | `32.0` | 5.0 to 100.0 |  | What she settles to in the air with W let go. |
| emily | `emilyMaximumSpeed` | `48.0` | 6.0 to 120.0 |  | Her top speed (never less than her takeoff speed). |
| emily | `emilyMinimumFlightSpeed` | `20.0` | 2.0 to 79.0 |  | Slower than this in the air she loses lift, drops her nose and sinks (always under her takeoff speed). |
| emily | `emilyAirAcceleration` | `2.4` | 0.1 to 20.0 |  | How fast she gains speed in the air at full power (blocks a second, each second). |
| emily | `emilyMaximumBankAngle` | `24.0` | 0.0 to 60.0 |  | How far she leans into a turn (degrees). |
| emily | `emilyMaximumPitchAngle` | `18.0` | 1.0 to 45.0 |  | How far her nose goes up and down (degrees). |
| emily | `emilyTakeoffRPM` | `820.0` | 1.0 to 3000.0 |  | Her propellers' speed as she lifts off. |
| emily | `emilyMaximumRPM` | `980.0` | 1.0 to 3000.0 |  | ...flat out. |
| emily | `emilyIdleRPM` | `360.0` | 0.0 to 3000.0 |  | ...and barely moving, her engines running. |
| emily | `emilyPropellerAcceleration` | `240.0` | 1.0 to 5000.0 |  | How fast they speed up at most (rpm, each second). |
| emily | `emilyPropellerDeceleration` | `140.0` | 1.0 to 5000.0 |  | ...and slow down. |
| emily | `emilyPassengerCapacity` | `4` | 1 to 4 |  | How many she takes: pilot, co-pilot, electronics operator, rear observer. |
| emily | `emilyHealth` | `200.0` | 1.0 to 10000.0 |  | Her health. |
| emily | `emilyCollisionDamage` | `1.0` | 0.0 to 10.0 |  | How much running into things hurts her (0: not at all; a crash at cruising speed takes about 65). Taking off and landing on water never does. |
| dead_fish | `enableDeadFishPhenomenon` | `true` |  |  | Whether they do. (Off, fish and squid right by him still die at once, as they always have.) |
| dead_fish | `deadFishRadius` | `200` | 16 to 256 |  | How far from him (blocks, every way). The nearest quarter of it is death almost at once, the furthest 10 to 20 seconds. |
| dead_fish | `deadFishLifetimeSeconds` | `300` | 5 to 3600 |  | How long the dead fish float at most (seconds; each its own time, from three fifths of it). |
| dead_fish | `maximumFloatingFishCorpses` | `200` | 0 to 1000 |  | How many at most round one place. Past that, those furthest from any player go. |
| dead_fish | `enableFishDistress` | `true` |  |  | They thrash about and flee from him first. |
| dead_fish | `enableFishBubbles` | `true` |  |  | A bubble escapes them now and then as they rise. |
| dead_fish | `affectModdedFish` | `true` |  |  | Other mods' fish too (whatever's a fish to Minecraft: any more go in the tag). |
| shinsei_maru | `shinseiMaruWaveMotion` | `1.0` | 0.0 to 2.0 |  | How much she moves with the waves, and everyone standing on her with her: 1 is gentle (up and down a quarter of a block, a degree or two of pitch and roll, more in a storm), 0 none, 2 twice as much. (On a server, the same there and for whoever plays on it.) |
| takao | `takaoMaximumHealth` | `5000.0` | 1.0 to 1000000.0 |  | Her hull's health. |
| takao | `takaoTurretHealth` | `350.0` | 1.0 to 100000.0 |  | Each main turret's own: at none left it stops turning and firing (she's repaired by nothing but a new ship). |
| takao | `takaoMaximumSpeed` | `16.0` | 1.0 to 40.0 |  | Her full speed. |
| takao | `takaoReverseSpeed` | `5.0` | 0.5 to 20.0 |  | ...and full astern. |
| takao | `takaoAccelerationTime` | `30.0` | 1.0 to 300.0 |  | Seconds from rest to full speed. |
| takao | `takaoStoppingTime` | `40.0` | 1.0 to 300.0 |  | Seconds from full speed to a stop, her engines stopped and nothing else done. |
| takao | `takaoMaximumTurnRate` | `3.5` | 0.1 to 20.0 |  | How fast she turns at full speed, her rudder hard over (degrees a second; less the slower she goes, none at rest). |
| takao | `takaoMaximumRudderAngle` | `35.0` | 5.0 to 60.0 |  | How far her rudder goes over (degrees). |
| takao | `takaoMaximumRoll` | `3.0` | 0.0 to 15.0 |  | How far she leans out of a turn at most (degrees). |
| takao | `takaoWaveMotion` | `1.0` | 0.0 to 3.0 |  | How much she moves with the waves, at rest too: 1 is gentle (her bow up and down about a block), 0 none, 2 twice as much. (On a server, the same there and for whoever plays on it.) |
| takao | `takaoPassengerCapacity` | `12` | 1 to 12 |  | How many she has places for: captain, fire control, five gunners, navigation, four more. |
| takao | `takaoTurretRotationSpeed` | `18.0` | 1.0 to 180.0 |  | How fast her turrets train (degrees a second). |
| takao | `takaoBarrelElevationSpeed` | `10.0` | 1.0 to 180.0 |  | ...and their barrels rise and fall. |
| takao | `takaoReloadTime` | `8.0` | 0.5 to 120.0 |  | Seconds a turret takes to load again. |
| takao | `takaoBroadsideDelay` | `0.25` | 0.0 to 5.0 |  | Seconds between one turret and the next in a broadside. |
| takao | `takaoShellVelocity` | `100.0` | 20.0 to 400.0 |  | How fast her shells fly (blocks a second). |
| takao | `takaoTargetingRange` | `250.0` | 16.0 to 512.0 |  | How near a Godzilla has to come for her guns to pick him up by themselves (blocks). |
| takao | `takaoMaximumTrackingRange` | `300.0` | 16.0 to 600.0 |  | ...and how far off they give him up (never less than takaoTargetingRange). |
| takao | `takaoMinusOneBodyDamagePercent` | `0.5` | 0.0 to 100.0 |  | What a shell takes off Godzilla Minus One, percent of his full health: on his body... |
| takao | `takaoMinusOneHeadDamagePercent` | `1.0` | 0.0 to 100.0 |  | ...his head... |
| takao | `takaoMinusOneMouthDamagePercent` | `1.5` | 0.0 to 100.0 |  | ...his open mouth. |
| takao | `takaoMinusZeroBodyDamagePercent` | `0.25` | 0.0 to 100.0 |  | And off Godzilla Minus Zero: on his body... |
| takao | `takaoMinusZeroHeadDamagePercent` | `0.5` | 0.0 to 100.0 |  | ...his head... |
| takao | `takaoMinusZeroMouthDamagePercent` | `0.75` | 0.0 to 100.0 |  | ...his open mouth. |
| takao | `takaoUnlimitedAmmo` | `true` |  |  | Her guns never run out. Off: each barrel takes a Takao Naval Shell (the item) a shot, from whoever fires it, or from anyone else in her crew. |
| takao | `takaoAutomaticTargeting` | `true` |  |  | Whether her guns can find a Godzilla and fire by themselves (the three automatic targeting modes). |
| takao | `takaoDefaultTargetingMode` | `com.npjt25.godzillaminusone.entity.TakaoGuns.Mode.HOLD_FIRE` |  |  | What a new ship's guns are set to. |
| takao | `takaoGodzillaRetaliation` | `true` |  |  | A Godzilla her shells hurt comes after her: bites, claws, tail, and his atomic breath. |
| takao | `takaoAtomicBreathInstantDestruction` | `true` |  |  | His atomic breath hitting her blows her up, whatever health she has. Off: it takes 1500 off it. |
| takao | `takaoSinkingDuration` | `30.0` | 5.0 to 300.0 |  | Seconds she takes to go down, her health gone. |
| takao | `takaoAtomicDestructionDuration` | `10.0` | 3.0 to 120.0 |  | ...and hit by atomic breath. |
| takao | `takaoBlockDestruction` | `false` |  |  | Whether her shells, and her own explosion as she's destroyed, break blocks (mobGriefing as well). |
| emily_chase | `enableEmilyChase` | `true` |  |  | Whether he does. |
| emily_chase | `emilyChaseRequiresRadarRange` | `true` |  |  | Only a Godzilla Minus Zero a radar at the plane would find (within radar.maximumDistance blocks). Off: any that's loaded in the same world. |
| emily_chase | `emilyChaseStartGap` | `12.0` | 2.0 to 60.0 |  | How far behind her tail his snout is as he lies in wait (blocks). Where that's land, or too shallow, he waits further off. |
| emily_chase | `emilyChaseFollowGap` | `8.0` | 4.0 to 40.0 |  | How far behind her tail his snout is as he swims after her (blocks), in the chase and after it. |
| emily_chase | `emilyChaseGoesOn` | `true` |  |  | Once she's away he goes on after her, wherever she flies, till there's land in his way (then he's himself again, and still after her) or King Ghidorah's about. Off: he goes under, and leaves her be. |
| emily_chase | `emilyChaseGoesOnThrottle` | `0.67` | 0.1 to 1.5 |  | ...as fast as she flies at this share of full throttle, at most (0.67: her cruise control's highest setting). |
| emily_chase | `emilyChaseTakeoffSeconds` | `26.0` | 5.0 to 120.0 |  | How long her takeoff run is with him after her, full power held (outside a chase: emily.emilyTakeoffTimeSeconds). |
| emily_chase | `emilyChaseDorsalRevealSeconds` | `4.0` | 0.5 to 120.0 |  | His dorsal fins start to come up out of the water. |
| emily_chase | `emilyChaseBreachSeconds` | `6.0` | 1.0 to 120.0 |  | He breaks the surface. |
| emily_chase | `emilyChaseForwardDiveSeconds` | `8.0` | 1.5 to 120.0 |  | He throws himself forward. |
| emily_chase | `emilyChaseAccelerationSeconds` | `10.0` | 2.0 to 120.0 |  | Down and swimming, he gathers speed... |
| emily_chase | `emilyChaseMaximumSpeedSeconds` | `13.0` | 2.5 to 120.0 |  | ...and has all of it: he keeps it to the end. |
| emily_chase | `emilyChaseBitePrepareSeconds` | `29.0` | 3.0 to 180.0 |  | His head comes up for the bite (sooner, if he's caught up with her sooner). |
| emily_chase | `emilyChaseBiteSeconds` | `30.75` | 3.5 to 180.0 |  | His jaws snap shut. |
| emily_chase | `emilyChaseRecoverySeconds` | `31.25` | 4.0 to 180.0 |  | Having missed, he falls back. |
| emily_chase | `emilyChaseDurationSeconds` | `33.15` | 5.0 to 200.0 |  | It's over: he goes down, and is himself again. |
| emily_chase | `emilyChaseNearMissClearance` | `2.0` | 0.5 to 12.0 |  | How near a clean takeoff comes to his teeth (blocks): how steeply she's able to climb out is worked out from this. |
| emily_chase | `emilyChaseSpeedMultiplier` | `1.0` | 0.25 to 3.0 |  | How fast he swims, times what's worked out: more than 1 and even a clean takeoff is likely caught. |
| emily_chase | `emilyChaseWaterEffects` | `true` |  |  | The water he throws up (each player's own copy of this setting). |
| emily_chase | `emilyChaseWaterEffectDensity` | `1.0` | 0.0 to 3.0 |  | How much of it (each player's own; Minecraft's Particles setting thins it out as well). |
| emily_chase | `emilyChaseCameraShake` | `true` |  |  | Everyone near feels him breach, land and bite. Nobody's camera is ever moved or held otherwise. |
| emily_chase | `emilyChaseAircraftDestruction` | `true` |  |  | Caught, she's destroyed. Off: left on the water with her engines out and a tenth of her health. |
| emily_chase | `emilyChaseLethalPassengers` | `false` |  |  | ...and everyone aboard killed. Off: they're thrown clear, badly hurt. |
| emily_chase | `emilyChaseCooldownSeconds` | `300.0` | 0.0 to 7200.0 |  | How long the same Godzilla leaves Emilys alone after one (seconds). |
| takao_encounter | `enableTakaoEncounter` | `true` |  |  | Whether it happens (/godzilla takao start works all the same). |
| takao_encounter | `triggerOncePerGodzilla` | `true` |  |  | Only once for each Godzilla Minus One, till /godzilla takao reset. Off: every time. |
| takao_encounter | `useNearbyEmptyTakao` | `false` |  |  | Whether it may take an undamaged Takao with nobody aboard, if one's floating where the battle has her come from, rather than bring its own (she's lost in it). One with a player aboard is never taken. |
| takao_encounter | `takaoSpawnDistance` | `180.0` | 120.0 to 400.0 |  | How far off she comes from, at least: from his side, as he faces whoever he's after, never from behind him. (At the speed below she has some 300 blocks to come.) |
| takao_encounter | `takaoApproachSpeed` | `12.0` | 2.0 to 16.0 |  | How fast she comes. |
| takao_encounter | `godzillaUnderwaterPursuitSpeed` | `20.0` | 8.0 to 40.0 |  | How fast he swims to her, deep under the water (how long that takes him is worked out from it)... |
| takao_encounter | `godzillaBreachSpeed` | `25.0` | 8.0 to 50.0 |  | ...and at the last, coming up at her. |
| takao_encounter | `takaoMaximumRoll` | `25.0` | 0.0 to 30.0 |  | How far his weight on her leans her over, at most (degrees). |
| takao_encounter | `boardingRoarDuration` | `4.0` | 1.0 to 10.0 |  | How long he roars, his hands on her, before his fist goes through her. |
| takao_encounter | `underwaterWaitDuration` | `6.0` | 0.0 to 30.0 |  | Shot off her at point-blank range, how long he's out of sight under the water, nothing to be seen of him, before he charges his breath. |
| takao_encounter | `finalRoarDuration` | `8.0` | 2.0 to 15.0 |  | How long his last roar is, burnt black, up out of the smoke. |
| takao_encounter | `underwaterGlowRadius` | `45.0` | 10.0 to 80.0 |  | How far round him the sea glows blue as he charges his breath under her. |
| takao_encounter | `explosionVisualRadius` | `60.0` | 20.0 to 90.0 |  | How far across from her middle the fireball that ends her reaches. |
| takao_encounter | `explosionTerrainDamage` | `false` |  |  | Whether that explosion breaks blocks (mobGriefing as well). |
| takao_encounter | `explosionPlayerDamage` | `true` |  |  | Whether it hurts players and everything else near it. |
| takao_encounter | `explosionDamageRadius` | `45.0` | 0.0 to 120.0 |  | ...how near. |
| takao_encounter | `explosionKnockback` | `1.0` | 0.0 to 5.0 |  | How hard its shockwave throws whoever's near (0: not at all). |
| takao_encounter | `protectEncounterShinseiMaru` | `true` |  |  | The Shinsei Maru, and whoever's aboard her, come to no harm from the battle. |
| takao_encounter | `explosionDebrisPieces` | `280` | 0 to 800 |  | How many pieces of her are thrown up as she explodes, burning or not (each player's own copy of this setting). |
| takao_encounter | `enableCameraShake` | `true` |  |  | Whether it shakes the view of whoever's near. Nobody's camera is ever moved or held otherwise. |
| takao_encounter | `cameraShakeMultiplier` | `1.0` | 0.0 to 3.0 |  | ...how much (each player's own). |
| takao_encounter | `particleDensity` | `1.0` | 0.1 to 2.0 |  | How much water, smoke and fire there is (each player's own; Minecraft's Particles setting thins it out as well). |
| takao_encounter | `finalRoarAudibleRange` | `500.0` | 64.0 to 1000.0 |  | How far off his last roar is heard. |
| takao_encounter | `wreckageLifetime` | `120.0` | 10.0 to 600.0 |  | How long what's left of her burns on the water before it's gone. |
| takao_encounter | `godzillaRetreatCooldown` | `120.0` | 0.0 to 3600.0 |  | How long he keeps away afterwards, out at sea and after nobody, his burns healing. |
| first_contact | `enabled` | `true` |  |  | Whether it happens, once to each pair of them (/godzilla firstcontact start works all the same). Off: they roar, and he breathes at him, as before. |
| first_contact | `detection_range` | `256.0` | 64.0 to 400.0 |  | How near they have to be to notice each other (blocks). |
| first_contact | `preferred_separation` | `125.0` | 100.0 to 150.0 |  | How far apart they stand for it (blocks): already between 95 and 160 on good ground, King Ghidorah stays where he is; else he flies there first. |
| first_contact | `cinematic_particles` | `true` |  |  | Its vapour, dust, smoke and embers. |
| first_contact | `cinematic_screen_shake` | `true` |  |  | The camera shaking with it. |
| first_contact | `atmospheric_explosion` | `true` |  |  | The explosion up in the sky at the end of it (it harms nobody and nothing). |
| first_contact | `storm_cloud_penetration` | `true` |  |  | His beam opening the storm's clouds, if there's a storm over them. |
| first_contact | `cinematic_terrain_destruction` | `false` |  |  | Whether King Ghidorah's landing leaves a crater. |
| king_ghidorah_round_one | `enabled` | `true` |  |  | Whether it happens (/godzilla roundone start works all the same). Off: he's brought down like any other time. |
| king_ghidorah_round_one | `activation_health_percentage` | `0.10` | 0.02 to 0.5 |  | The share of his health he's to be down to for it. |
| king_ghidorah_round_one | `cinematic_particles` | `true` |  |  | Its dust, smoke, embers and sparks. |
| king_ghidorah_round_one | `cinematic_screen_shake` | `true` |  |  | The camera shaking with it. |
| king_ghidorah_round_one | `cinematic_terrain_destruction` | `true` |  |  | Whether what's built where they go, and where he falls, goes (godzillaBreaksBlocks and the mobGriefing rule allowing). |
| king_ghidorah_round_one | `play_once_per_pair` | `true` |  |  | Only once to each pair of them. |
| king_ghidorah_storm | `enableCopperPyramidSummoning` | `true` |  |  | A pyramid of copper blocks, built as a beacon's is (five or more wide at the bottom), with a lightning rod on top, calls King Ghidorah down out of his storm: the one there is, from wherever he is, or a new one if there's none. |
| king_ghidorah_storm | `copperPyramidDelay` | `20` | 0 to 600 |  | How long after it's finished his storm begins to gather over it (seconds). |
| king_ghidorah_storm | `copperPyramidDistance` | `70` | 24 to 200 |  | How far from it he lands (blocks). |
| king_ghidorah_storm | `enableKingGhidorahStormEntrance` | `true` |  |  | Spawned (his egg, /summon, a script), King Ghidorah comes down out of a storm that gathers over whoever spawned him: 25 seconds of cloud, 7 of waiting, his descent, a heavy landing, a roar with lightning, and he fights. Off: he rises out of the ground, as he did before. (Turned into from Ghidorah, he gets up from its corpse either way.) |
| king_ghidorah_storm | `enablePersistentKingGhidorahStorm` | `true` |  |  | The storm stays over him after his entrance, goes where he goes, and only clears once he's gone. Off: the entrance is the same, then the storm fades away over stormFadeOutSeconds and doesn't come back, and he flies in plain sight from village to village. Changed while he's alive it takes hold at once, either way. (Comes before enableVillageStormTravel.) |
| king_ghidorah_storm | `enableVillageStormTravel` | `true` |  |  | With his storm staying, he goes from village to village hidden inside it. Off: he flies there in plain sight under it. |
| king_ghidorah_storm | `enableVillageDestruction` | `true` |  |  | With nobody to fight, King Ghidorah looks for the nearest village and destroys it, then the next. Off: he wanders. (One who rose from Ghidorah also needs kingGhidorahDestroysNearestVillage. What he breaks: as anywhere, with mobGriefing and godzillaBreaksBlocks.) |
| king_ghidorah_storm | `stormAfterGhidorahTransformation` | `true` |  |  | One who rose from Ghidorah gets a storm too once he's up (enablePersistentKingGhidorahStorm), gathering over him without the entrance. Off: he has none. |
| king_ghidorah_storm | `kingGhidorahMaxFlightHeight` | `150` | 100 to 400 |  | How high King Ghidorah may fly, in blocks above the ground under him (evened out over hills and valleys): all of him, his heads and raised wings too. His storm's underside is at this height, so raising it raises the clouds. |
| king_ghidorah_storm | `stormHeightUsesMaxFlightHeight` | `true` |  |  | The storm's underside is at kingGhidorahMaxFlightHeight. Off: at stormBaseHeight. |
| king_ghidorah_storm | `stormBaseHeight` | `150` | 60 to 400 |  | ...only with stormHeightUsesMaxFlightHeight off: how high its underside is above the ground. |
| king_ghidorah_storm | `stormRadius` | `300.0` | 100.0 to 400.0 |  | How far the storm reaches from its middle (blocks). It's this big from the moment it starts to show. |
| king_ghidorah_storm | `stormThickness` | `50.0` | 20.0 to 120.0 |  | How thick it is, from its underside to its top (blocks). Under 45 he sticks out of it as he travels. |
| king_ghidorah_storm | `stormLayerCount` | `3` | 1 to 3 |  | How many layers of cloud it has. |
| king_ghidorah_storm | `stormMaximumOpacity` | `1.0` | 0.1 to 1.0 |  | How solid it gets. |
| king_ghidorah_storm | `stormFadeInSeconds` | `25.0` | 1.0 to 120.0 |  | How long it takes to fade in (all of it at once; it never grows). |
| king_ghidorah_storm | `stormHoldSeconds` | `7.0` | 0.0 to 120.0 |  | How long it then hangs there, at his entrance, before he comes down through it. |
| king_ghidorah_storm | `stormFadeOutSeconds` | `25.0` | 1.0 to 120.0 |  | How long it takes to fade away. |
| king_ghidorah_storm | `stormFollowsKingGhidorah` | `true` |  |  | It goes where he goes. Off: it stays where it gathered (but for his journeys inside it). |
| king_ghidorah_storm | `stormLowerLayerRotationSpeed` | `0.034` | -0.5 to 0.5 |  | How fast its lowest layer turns (radians a second; under 0: the other way). |
| king_ghidorah_storm | `stormMiddleLayerRotationSpeed` | `-0.024` | -0.5 to 0.5 |  | ...its middle layer. |
| king_ghidorah_storm | `stormUpperLayerRotationSpeed` | `0.016` | -0.5 to 0.5 |  | ...its top layer. |
| king_ghidorah_storm | `stormTravelSpeed` | `25.0` | 5.0 to 80.0 |  | How fast it travels to a village with him inside (blocks a second). |
| king_ghidorah_storm | `stormAccelerationSeconds` | `4.0` | 0.5 to 30.0 |  | How long it takes to get up to that (less on a short trip). |
| king_ghidorah_storm | `stormDecelerationSeconds` | `4.0` | 0.5 to 30.0 |  | ...and to slow down to a stop over the village. |
| king_ghidorah_storm | `stormSmoothMovement` | `true` |  |  | Following him about, it drifts after him, slowly catching up. Off: it's always right over him. |
| king_ghidorah_storm | `stormSmoothAltitude` | `true` |  |  | It rises and sinks gently as the ground under it does. Off: at once. |
| king_ghidorah_storm | `entranceDescentSeconds` | `8.0` | 4.0 to 30.0 |  | His entrance: how long he takes to come down, from the clouds to the ground. |
| king_ghidorah_storm | `landingRecoverySeconds` | `3.0` | 1.0 to 15.0 |  | ...to get up from his landing. |
| king_ghidorah_storm | `entranceRoarSeconds` | `5.0` | 3.0 to 15.0 |  | ...and to roar. |
| king_ghidorah_storm | `minimumLandingDistance` | `40.0` | 15.0 to 200.0 |  | How near whoever spawned him he lands, at the nearest (blocks). |
| king_ghidorah_storm | `maximumLandingDistance` | `70.0` | 20.0 to 250.0 |  | ...and at the furthest. |
| king_ghidorah_storm | `enableStormLightning` | `true` |  |  | Lightning strikes from the storm at random while it's over him. |
| king_ghidorah_storm | `lightningMinIntervalSeconds` | `3.0` | 0.5 to 600.0 |  | The shortest time from one lot of lightning to the next. |
| king_ghidorah_storm | `lightningMaxIntervalSeconds` | `20.0` | 0.5 to 600.0 |  | ...and the longest. A new time between the two is drawn after each. |
| king_ghidorah_storm | `lightningStrikesPerEvent` | `2` | 1 to 6 |  | How many bolts strike each time. |
| king_ghidorah_storm | `lightningRadius` | `200.0` | 20.0 to 400.0 |  | How far from the storm's middle they strike, at the furthest (blocks). |
| king_ghidorah_storm | `lightningMinimumDistance` | `15.0` | 0.0 to 100.0 |  | ...and how near King Ghidorah, at the nearest. (They never hurt him.) |
| king_ghidorah_storm | `lightningMinimumSeparation` | `10.0` | 0.0 to 100.0 |  | How far apart the bolts of one lot are, at the least. |
| king_ghidorah_storm | `lightningDamageEnabled` | `true` |  |  | The bolts hurt whatever they strike, as any lightning does. |
| king_ghidorah_storm | `lightningCreatesFire` | `false` |  |  | The bolts set fire to what they strike (doFireTick as well). |
| king_ghidorah_storm | `enableEntranceLightning` | `true` |  |  | Lightning strikes round him as he roars at the end of his entrance, twice behind, twice beside and twice about him. |
| king_ghidorah_storm | `landingDustRadius` | `35.0` | 0.0 to 80.0 |  | His landing: how far the dust is thrown up (blocks). |
| king_ghidorah_storm | `landingShockwaveRadius` | `60.0` | 0.0 to 150.0 |  | ...how far its shockwave runs out over the ground. |
| king_ghidorah_storm | `landingKnockbackRadius` | `30.0` | 0.0 to 100.0 |  | ...how near it throws you off your feet, and hurts. |
| king_ghidorah_storm | `landingCameraShakeRadius` | `100.0` | 0.0 to 300.0 |  | ...how far off your view shakes. |
| king_ghidorah_storm | `landingCrater` | `true` |  |  | ...whether he leaves a crater in the ground where he comes down (mobGriefing and godzillaBreaksBlocks as well). |
| king_ghidorah_storm | `landingCraterRadius` | `14.0` | 1.0 to 32.0 |  | ...and how far round (blocks); it's a bit over a quarter of that deep. |
| king_ghidorah_storm | `villageSearchRadius` | `2000` | 64 to 10000 |  | How far off King Ghidorah looks for a village (blocks). |
| king_ghidorah_storm | `stormAscentSeconds` | `13.0` | 6.0 to 40.0 |  | Leaving for a village in his storm: how long he takes to turn, crouch, take off and climb into the clouds. |
| king_ghidorah_storm | `villageArrivalWarningSeconds` | `5.0` | 0.0 to 60.0 |  | How long the storm hangs over the village, dark and flashing, before he comes down on it. |
| king_ghidorah_storm | `villageDescentSeconds` | `8.0` | 4.0 to 30.0 |  | ...how long he takes to come down. |
| king_ghidorah_storm | `villageLandingRecoverySeconds` | `3.0` | 1.0 to 15.0 |  | ...to get up from his landing. |
| king_ghidorah_storm | `villageArrivalRoarSeconds` | `5.0` | 3.0 to 15.0 |  | ...and to roar. |
| king_ghidorah_storm | `combatFlightCloudClearance` | `10.0` | 0.0 to 60.0 |  | How far below the clouds the top of him stays as he flies and fights (blocks). |
| king_ghidorah_storm | `allowStormTravelDuringCombat` | `false` |  |  | He may leave for a village in his storm while he has something to fight. |
| king_ghidorah_storm | `cancelVillageTravelOnCombat` | `true` |  |  | Hurt, or Godzilla near, on his way, he comes down out of the clouds and fights. |
| king_ghidorah_storm | `rememberDestroyedVillages` | `true` |  |  | He doesn't go back to a village he's destroyed. |
| king_ghidorah_storm | `villageDepartureDelayMinSeconds` | `10.0` | 0.0 to 600.0 |  | Done with a village, how long he waits before he leaves for the next, at the least. |
| king_ghidorah_storm | `villageDepartureDelayMaxSeconds` | `20.0` | 0.0 to 600.0 |  | ...and at the most. |
| king_ghidorah_storm | `villageAttackMaxSeconds` | `600` | 30 to 7200 |  | He's done with a village once his beams have been at it and it has no villagers left; or after this long, whatever's left of it. |
| king_ghidorah_storm | `villageAerialPasses` | `2` | 0 to 8 |  | Destroying a village he takes to the air over it now and then: he circles it, and sweeps in over it this many times, his golden beams raking it, before he comes down and goes on on foot. 0: he doesn't. |
| odo_island_monster | `enableOdoAdvancedBehavior` | `true` |  |  | He thinks before he acts: something moves and he stops and stares; he goes to look, slowly; he gives up on whoever he can't get at; whoever gets out of his sight he looks for where he last saw them. Off: he goes straight for them. |
| odo_island_monster | `enableOdoStealthDetection` | `true` |  |  | He has to see you to know where you are: less far in the dark, crouched, off to one side of him or behind something. Off: anyone within 32 blocks with nothing in between. |
| odo_island_monster | `enableOdoSoundDetection` | `true` |  |  | He hears: footsteps (not crouched ones), doors, chests, blocks broken and placed, splashes, engines, guns, explosions. |
| odo_island_monster | `enableOdoStalking` | `true` |  |  | He sometimes creeps up on someone who hasn't seen him before he goes for them. |
| odo_island_monster | `enableOdoIdleMannerisms` | `true` |  |  | What he does with nothing to do: looks about, sniffs the ground, tilts his head, blinks, twitches his tail... |
| odo_island_monster | `enableOdoProceduralMovement` | `true` |  |  | His head, neck, body and tail each move a little after the last, over his animations. |
| odo_island_monster | `enableOdoMovementMomentum` | `true` |  |  | He takes a moment to get up to speed, to stop and to come round. |
| odo_island_monster | `enableOdoSearchlightReaction` | `true` |  |  | A searchlight finds him: he whips round to it, rears up roaring, then drops his head and charges it. Off: he strides at it as he roars. |
| odo_island_monster | `enableOdoEnvironmentalEffects` | `true` |  |  | Dust, leaves and splashes at his feet, the ground shaking near them; villagers run indoors from him. |
| odo_island_monster | `enableOdoImprovedHitRegistration` | `true` |  |  | His bite hurts who his jaws really shut on, his stomp who his foot really comes down on. Off: anyone near enough to them. |
| odo_island_monster | `enableOdoPlayerOvershoot` | `true` |  |  | At a full run he can't always pull up for a player on foot who gets out of his way: he goes on past. |
| odo_island_monster | `enableOdoGrabAndThrow` | `true` |  |  | Now and then he snatches someone up in his jaws, shakes them and throws them (nobody bigger than a player or a villager). |
| odo_island_monster | `odoSearchDurationMinSeconds` | `15` | 1 to 300 |  | Whoever he was after out of his sight, how long he looks for them, at the least. |
| odo_island_monster | `odoSearchDurationMaxSeconds` | `30` | 1 to 600 |  | ...and at the most (longer in a frenzy: till that's over). |
| odo_island_monster | `odoStalkingDurationMinSeconds` | `3` | 1 to 60 |  | How long he creeps up on someone before he goes for them, at the least. |
| odo_island_monster | `odoStalkingDurationMaxSeconds` | `12` | 1 to 120 |  | ...and at the most. |
| odo_island_monster | `odoBiteHitboxPadding` | `2.25` | 0.0 to 6.0 |  | How near his teeth (blocks) whoever he's biting at is bitten; half a block for anyone else. |
| odo_island_monster | `odoStompDamageRadius` | `4.0` | 0.5 to 12.0 |  | How far from his foot his stomp hurts (blocks): all of it within 2.5, half further out. |
| odo_island_monster | `odoStompKnockbackRadius` | `6.0` | 0.5 to 16.0 |  | ...and how far it still knocks back. |
| odo_island_monster | `odoPlayerTargetAccuracy` | `0.90` | 0.0 to 1.0 |  | How often he judges a player on foot, on the move, right (never wrong twice running; never wrong about anyone else). |
| odo_island_monster | `odoGrabChance` | `0.10` | 0.0 to 1.0 |  | How many of his bites are a grab instead, where he can. |
| odo_island_monster | `odoGrabCooldownSeconds` | `30` | 0 to 3600 |  | ...and how long till the next one. |
| odo_island_monster | `odoGrabThrowDistance` | `9.0` | 0.0 to 32.0 |  | ...and how far he throws them (blocks, about). |
| odo_island_monster | `odoMovementAccelerationSeconds` | `1.0` | 0.1 to 5.0 |  | How long he takes to get up to a full run. |
| odo_island_monster | `odoMovementDecelerationSeconds` | `0.8` | 0.1 to 5.0 |  | ...and to stop from one (half as long again in a frenzy). |

## This computer (client) (`config/godzillaminusone-client.toml`)

Sections:

- `environment`: Camera shake, flashes and the dust, debris and smoke round the monsters, on this computer only.
- `graphics`: How much is drawn, on this computer only. The settings screen's graphics presets (Low, Medium, High, Cinematic) set these together with the storm's, the vehicles' and the debris; High is how the mod comes.
- `atomic_breath_effects`: Godzilla's atomic breath as you see it, on this computer only.
- `sound`: How the monsters sound from where you are, on this computer only.
- `emily`: The Kawanishi H8K2 "Emily" as you see and hear her.
- `takao`: The IJN Takao as you see and hear her.
- `king_ghidorah_storm`: King Ghidorah's storm as you see and hear it, on this computer only.
- `king_ghidorah_storm_atmosphere`: What King Ghidorah's storm does to the sky, the light and the air around it, on this computer only. With Oculus (or Iris) and a shader pack that knows of the storm (Solas_G1_Ghidorah_Storm.zip) the pack does it, from these; without, the game's own sky and fog do.
- `messages_and_black_rain`: What the mod says, and black rain, on this computer only.
- `atomicBlast`: What the atomic blast looks like (Godzilla's atomic breath landing, or a nuclear bomb). Only the look: the damage, crater and flattening happen at the moment of impact whatever these say. Times are counted from the impact.

| Section | Setting | Default | Range | New in 0.2.0 | What it does |
|---|---|---|---|---|---|
| (top) | `showGodzillaHealthBar` | `true` |  |  | Show Godzilla's health bar at the top of the screen. |
| (top) | `playerGodzillaWalkThrough` | `false` |  |  | Playing as Godzilla (Walkers / ReMorphed): true, you walk through anything (buildings, hills); false, you climb straight up onto whatever is in your way (up to playerGodzillaStepHeight, in the common config). Also switched in game with the "Godzilla: Walk Through / Climb" key (M by default). |
| (top) | `ghidorahEntranceShake` | `60` | 0 to 100 |  | How hard the ground shakes your view during King Ghidorah's entrance (percent; 0 = not at all). |
| environment | `cameraShake` | `true` |  |  | Your view shakes with their footsteps, roars, stomps, tail and blasts. Off: never. |
| environment | `cameraShakeMultiplier` | `1.0` | 0.0 to 3.0 |  | How hard it shakes (1.0: as the mod has it). |
| environment | `reducedMotion` | `false` |  |  | Reduced motion: shakes a third as hard and no longer than a second. |
| environment | `disableFlashingEffects` | `false` |  |  | No flashes: the atomic blast doesn't white out the view, nor does lightning flash the sky. |
| environment | `disableScreenDistortion` | `false` |  |  | No blurring or warping of the view (after an atomic blast). |
| environment | `environmentalParticleMultiplier` | `1.0` | 0.0 to 2.0 |  | How much dust, debris, smoke and steam round them (1.0: as the mod has it; Minecraft's own Particles setting lowers it further). |
| graphics | `effectParticleMultiplier` | `1.0` | 0.1 to 2.0 |  | How much smoke, spray, mist, fire and flying wreckage the mod's effects have (1.0: as the mod has it). |
| graphics | `mostEffectParticles` | `12000` | 500 to 16000 |  | With this many of the mod's particles about, no more smoke, spray, mist, fire or wreckage till some have gone. (Light, shockwaves and the mushroom cloud always show.) |
| graphics | `leastDetailPixels` | `1.0` | 0.0 to 6.0 |  | From far off, the pieces of a monster's model (a scale, a small spike) that would come to less than this many pixels on your screen aren't drawn. 0: every one always is. |
| atomic_breath_effects | `breathDarkness` | `0.45` | 0.0 to 1.0 |  | How far the day dims as he charges near you (0: not at all). |
| atomic_breath_effects | `breathFlash` | `55` | 0 to 100 |  | How strong the glare is as he fires, if you're looking (0: none; disableFlashingEffects goes for it too). |
| atomic_breath_effects | `hushBeforeBreath` | `true` |  |  | The world goes quiet for a moment just before he fires. |
| sound | `soundTravels` | `true` |  |  | What's far off is heard later: a second for every 340 blocks, two at most. |
| sound | `underwaterMuffling` | `true` |  |  | With one of you under water and the other not, they sound dull and deep. |
| sound | `roarEchoes` | `true` |  |  | A roar far off comes back once, faintly. |
| sound | `voicesFirst` | `true` |  |  | While one of them roars, breaking blocks, explosions and weather are quieter. |
| emily | `emilyCameraDistance` | `31.0` | 12.0 to 80.0 |  | How far behind her the camera is (blocks). |
| emily | `emilyWaterParticles` | `true` |  |  | Her spray, wake and splashes. |
| emily | `emilyParticleMultiplier` | `1.0` | 0.0 to 3.0 |  | How much of them (Minecraft's own Particles setting lowers it further). |
| emily | `emilyPropellerBlur` | `true` |  |  | A faint disc where her propellers blur, turning fast (the blades themselves are always drawn). |
| emily | `emilyEngineVolume` | `1.0` | 0.0 to 2.0 |  | How loud her engines, the spray and the wind are. |
| emily | `emilyEnableHUD` | `true` |  |  | The pilot's instruments: speed, rpm, altitude, throttle and what she's doing. (F1 hides them too.) |
| emily | `emilyCameraVibration` | `true` |  |  | Your view trembles very slightly at high power. |
| takao | `takaoWaterParticles` | `true` |  |  | Her bow waves, foam and wake, and the water her shells throw up. |
| takao | `takaoExhaustParticles` | `true` |  |  | The smoke from her two funnels. |
| takao | `takaoCameraShake` | `true` |  |  | Your view shakes as her guns fire, and as she's hit. |
| takao | `takaoHUD` | `true` |  |  | Her instruments and the state of her guns, aboard her. (F1 hides them too.) |
| takao | `takaoParticleMultiplier` | `1.0` | 0.0 to 3.0 |  | How much smoke, fire and water she makes (Minecraft's own Particles setting lowers it further). |
| takao | `takaoCameraDistance` | `1.0` | 0.3 to 1.6 |  | How far off the outside cameras are, times their own distance (the mouse wheel changes it too, aboard her). |
| takao | `takaoEngineVolume` | `1.0` | 0.0 to 2.0 |  | How loud her engines, her guns' machinery and her wake are. |
| king_ghidorah_storm | `enableStormDarkness` | `true` |  |  | The daylight dims under it (only for you, only while you're under it). |
| king_ghidorah_storm | `enableStormRain` | `false` |  |  | Rain falls under it. Off, as the storm in the picture it was made from has none. |
| king_ghidorah_storm | `enableStormFog` | `true` |  |  | The horizon goes the storm's grey under it, and it's thick inside its clouds. |
| king_ghidorah_storm | `enableStormWind` | `true` |  |  | The wind and the rumble of it. |
| king_ghidorah_storm | `enableStormThunder` | `true` |  |  | Thunder, near and far. |
| king_ghidorah_storm | `enableInternalCloudIllumination` | `true` |  |  | Golden flashes inside the clouds (disableFlashingEffects turns them off too). |
| king_ghidorah_storm | `enableCameraShake` | `true` |  |  | Your view shakes as he lands. (cameraShake and the rest of the environment settings go for it too.) |
| king_ghidorah_storm | `cameraShakeMultiplier` | `1.0` | 0.0 to 3.0 |  | ...how hard. |
| king_ghidorah_storm | `stormParticleDensity` | `1.0` | 0.0 to 2.0 |  | How much vapour, wind, dust and debris there is (Minecraft's own Particles setting lowers it further). |
| king_ghidorah_storm | `enableCloudLevelOfDetail` | `true` |  |  | From far off it's drawn with fewer, bigger boxes. |
| king_ghidorah_storm | `enableOptimizedCloudRendering` | `true` |  |  | The cloud stays in the graphics card's memory, and is only moved and turned. Off: worked out again as it goes, which is slower, if another mod's rendering doesn't get on with it. (With a shader pack on it's always done that way.) |
| king_ghidorah_storm | `stormRenderDistance` | `768` | 256 to 2048 |  | How far off its nearest edge can be and still be seen (blocks). |
| king_ghidorah_storm | `stormQuality` | `StormQuality.HIGH` |  |  | How finely it's drawn: LOW, MEDIUM or HIGH. |
| king_ghidorah_storm | `enableVolumetricStormBillows` | `true` |  |  | Its clouds are soft, rounded billows of smoke. Off: the plain boxes they're laid out by. |
| king_ghidorah_storm | `stormBillowQuality` | `BillowQuality.HIGH` |  |  | How many billows there are: LOW, MEDIUM, HIGH or ULTRA. (Fewer from far off, and with a shader pack on.) |
| king_ghidorah_storm | `stormBillowDensity` | `1.0` | 0.25 to 2.0 |  | How close together they are, as many times as usual. |
| king_ghidorah_storm | `stormBillowMovementSpeed` | `1.0` | 0.0 to 4.0 |  | How fast they roll and drift, as many times as usual (0: not at all; the storm still turns). |
| king_ghidorah_storm | `stormBillowDarkness` | `1.0` | 0.5 to 2.0 |  | How dark they are: more is darker. |
| king_ghidorah_storm_atmosphere | `enableGhidorahShaderIntegration` | `true` |  |  | Tells the shader pack about the storm. Off, or with a pack that doesn't know of it: the pack looks as it always does. |
| king_ghidorah_storm_atmosphere | `enableGhidorahAtmosphere` | `true` |  |  | The storm darkens the sky and the land around it. |
| king_ghidorah_storm_atmosphere | `stormAtmosphereRadius` | `600` | 200 to 2000 |  | How far from its middle nothing's left of that (blocks). |
| king_ghidorah_storm_atmosphere | `stormFullIntensityRadius` | `200` | 0 to 1000 |  | How far from its middle it's at its fullest (blocks). |
| king_ghidorah_storm_atmosphere | `stormSkyDarkness` | `0.75` | 0.0 to 1.0 |  | How dark and grey the sky gets (0 to 1). |
| king_ghidorah_storm_atmosphere | `stormSunlightReduction` | `0.70` | 0.0 to 1.0 |  | How much of the direct sunlight (and moonlight) it takes away (0 to 1). |
| king_ghidorah_storm_atmosphere | `stormSunVisibilityReduction` | `0.90` | 0.0 to 1.0 |  | How much of the sun itself, and the moon, it hides (0 to 1). |
| king_ghidorah_storm_atmosphere | `stormFogMultiplier` | `1.50` | 1.0 to 3.0 |  | How thick the air gets, as many times as usual. |
| king_ghidorah_storm_atmosphere | `stormSaturationReduction` | `0.25` | 0.0 to 1.0 |  | How much of the colour goes out of everything (0 to 1). |
| king_ghidorah_storm_atmosphere | `stormCloudCoverage` | `0.95` | 0.0 to 1.0 |  | How much of the sky the shader pack's own clouds cover (0 to 1). |
| king_ghidorah_storm_atmosphere | `enableGoldenLightningIllumination` | `true` |  |  | The storm's lightning lights up the clouds, the land and the air gold for a moment. |
| king_ghidorah_storm_atmosphere | `enableReducedLightningFlashes` | `false` |  |  | Those flashes are far fainter and slower. (disableFlashingEffects, and Minecraft's own Hide Lightning Flashes, turn them off.) |
| messages_and_black_rain | `showModMessages` | `true` |  |  | The messages the mod puts over the hotbar and in the chat when something happens (black rain, a bomb on its way, a ship sinking, a breath recharging, what a seat's keys do...). Answers to commands and the radar's readings are always shown. |
| messages_and_black_rain | `showBlackRainMessage` | `true` |  |  | "Black Rain?", as it begins (showModMessages off hides it too). |
| messages_and_black_rain | `enableBlackRain` | `true` |  |  | Black rain falls at all: after an atomic breath's blast, and after a nuclear bomb. |
| messages_and_black_rain | `enableAtomicBreathBlackRain` | `true` |  |  | Black rain falls after Godzilla's atomic breath. Off: only after a nuclear bomb. |
| atomicBlast | `cloudHeight` | `240` | 20 to 1000 |  | How tall the mushroom cloud grows, in blocks above ground zero (the top of its cap). Everything else is in proportion: at 240 its cap is about 290 blocks across and 80 deep, its stem about 70 thick, the fireball about 70 across, and the dust wave rolls out about 230 blocks. |
| atomicBlast | `flashStrength` | `100` | 0 to 100 |  | How strongly the flash whites out your view, in percent (0 = not at all). The flash in the world stays, dimmed at 0. Minecraft's "Hide Lightning Flashes" accessibility option also turns the white-out off. |
| atomicBlast | `flashSeconds` | `1.5` | 0.2 to 5.0 |  | How long the blinding flash lasts: white-hot at once, then dying away. |
| atomicBlast | `fireballSeconds` | `4.0` | 1.0 to 20.0 |  | How long the fireball blazes (expanding and rising) before it cools from the outside in. |
| atomicBlast | `shockwaveSeconds` | `8.0` | 1.0 to 30.0 |  | How long the ground-level dust wave takes to roll out to its full reach (fast at first, then slowing). |
| atomicBlast | `riseSeconds` | `30` | 5 to 300 |  | How long the column takes to rise and the cap to spread to their full size. |
| atomicBlast | `coolingSeconds` | `30` | 2 to 300 |  | When the fire glowing inside the cloud has died out (before its smoke goes). |
| atomicBlast | `matureSeconds` | `60` | 0 to 600 |  | How long the full-grown cloud then towers over ground zero, slowly rising, spreading and rolling over. |
| atomicBlast | `dissipateSeconds` | `90` | 5 to 600 |  | How long it then takes to break up: the cap broadens and thins from its edges, then the stem and its heart go, leaving scattered smoke and a haze over the ground that fade last. |
