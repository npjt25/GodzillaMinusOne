# Twenty-fifth round: development report

What was asked: refine what's there (animation, physics, AI, collision, the sea, destruction, sound, performance). No new monsters, no release
jar. Everything is on the branch `claude/admiring-euler-xygs92`, from commit `94af0a0` on.

Each feature is marked with how far it's been checked:

- **T**: a game test runs it on a real (dedicated-type) server and checks the outcome.
- **C**: an automatic check or picture was made in the real game, running in CI. Pictures were looked at.
- **S**: compiled, and read through. Nobody has watched it happen in the game.

"Checked" never means somebody played it. See [What to check in the game](#what-to-check-in-the-game).

## Results

Commit `c8acf47`, the last to change any code, [run in full](https://github.com/npjt25/GodzillaMinusOne/actions/runs/52728369009) on 30 December 2026: **all 17 jobs passed.**

- **Compiled** with the project's own Gradle build. The hull check found her closed.
- **Game tests:** all 336 passed, on a dedicated-type server.
- **In the real game,** run by a script with nobody playing, no check failed:

| Run | Checks |
|---|---|
| Everything, Forge alone | 510 |
| Everything, with Woodwalkers and ReMorphed | 584 |
| Everything, with Physics Mod | 512 |
| Physics Mod's ocean | 2 |
| Godzilla against King Ghidorah: battle, and scenes | 68, 59 |
| Emily chase: plain, with shaders | 50, 50 |
| Takao battle: plain, with shaders | 67, 67 |
| Storm: plain, with shaders, what it tells shader packs | 32, 21, 8 |
| Beams with shaders; searchlight with shaders | 56, 12 |
| Replay mod | 19 |

The shaders are Complementary Reimagined, through Oculus and Embeddium. The pictures looked at came from earlier runs of this round, not this last
one; the code changed since was Godzilla's way with buildings.

Some tests failed on the way here. Where the mod was at fault, it's under Bugs fixed; where the test was, the test was put right.

## Features

### Shinsei Maru (sections 5 and 6)

| | |
|---|---|
| Hull planked shut, bow to stern. `tools/check_hull.py` floods a 3 cm grid of the model from outside and finds no way in; it runs with every build. | T C |
| More detail on the gun platform. | C |
| She rises, pitches and rolls with the waves, more on the open sea, and leans into turns (`shinseiMaruWaveMotion`). | T C |
| One transform places what's drawn, what's solid and whoever is aboard. | T |
| Whoever stands anywhere on her goes with her: under way, turning hard, astern, stopping. They can walk, jump and step off, keeping her speed. A dropped item stays put. | T C |
| Swimmers in her way are pushed aside, never up through the deck. | T |
| The helmsman is drawn facing her bow; they look round freely. | T C |
| The gunner stands behind the gun, turns with it, and each hand is placed on its grip. | T (place) C (hands) |
| The railing round her roof stops you walking off it. You can still jump it, click and shoot through it. | T C |

### Nuclear bomb (section 15)

| | |
|---|---|
| 1.3 blocks a second as it's let go, 12.5 half way, 23.7 on landing: 200 blocks in 16 s. From lower: sooner and slower. (`nuclearBombAcceleration`) | T |
| It goes off on the first solid thing between one tick and the next, even a slab put in its way as it falls. | T |
| Its countdown is for what it will really land on, a roof included. Saved part way, it goes on as fast as it was. | T |

### The sea round Godzilla (section 7)

| | |
|---|---|
| Fish within 200 blocks of a submerged Godzilla take fright and die: in up to a second within 50, 2 to 5 within 100, 5 to 10 within 150, 10 to 20 beyond. | T |
| Fish further off come to no harm. Nothing is dropped. He has to be under water, not wading. | T |
| The dead fish keep their kind and colours, float up, lie three quarters under, and are gone in 3 to 5 minutes. | T |
| Bubbles, a bow wave, foam, water pouring off him, sand off the bottom, a far-off rumble. Small boats are pushed aside. | S |

### Ghidorah (section 1)

| | |
|---|---|
| Its bite takes 1.65 s and lands between its drawn jaws, once, never through a wall. | T C |
| Its stomp hurts in rings round the foot that lands. | T |
| 85% of its attacks at a player on foot are aimed true, never two misjudged running. At villagers, tanks, riders and beasts: always. Its lightning at a plane: 35%. (`ghidorahAccuracyOnFoot`) | T |
| Its lightning takes 15 s to recharge. | T |
| It gathers way, slows and turns over several ticks, turns its head first, and banks before it turns in the air. | S |
| Moods and habits, and six stages of struggle before it gets up at half health. Health rules, the spear and the ritual are as they were. | T (health, spear, ritual) C (stages) |

### G-Ghidorah (section 2)

| | |
|---|---|
| Walks at nine tenths of King Ghidorah's pace and flies slower. His blows land a little sooner and take longer to get over. | T |
| Each head bites what's between its own jaws; his tail whip strikes where his tails go, both read from the clips he's drawn by. | T C |
| His three beams: on one target, the second does half and the third a quarter. | T |
| Recoil hardly shows at first and grows to the end, within each head's limits. Outer heads are thrown apart. | T |
| He wears out through his last fifth of health, in four stages: twitching, light leaking, breathing hard. (`gGhidorahDeterioration`) | T (stages) S (look) |
| Transformation of 20 s, then he's charging at once. His death from Minus Zero's breath runs in time with it. | T C |

### Movement, instinct and the fight (sections 3, 4 and 8)

| | |
|---|---|
| Godzilla's walk goes as fast as he covers ground. He gathers pace over 12 ticks and pulls up over 7. | T |
| Head, neck, chest and tail follow each other a little late. One move goes over into the next; attacks still land on their own tick. | S |
| He looks about, turns to where he's hit from, remembers who hurt him, goes to see explosions, looks players over, swims under for a while. | S |
| He leaves alone for a while what's small and keeps away from him. | T |
| Each braces when the other charges, and shifts ground after a tail whip or a beam. | S |
| King Ghidorah breaks off a breath he can reach. In practice that's Minus One's: Minus Zero breathes at him only in scenes that must finish. | T |

### Atomic breath, destruction, sound, storm (sections 9 to 12)

| | |
|---|---|
| Charging: light drawn in, the day dimmed, the ground lit by his plates, a hush just before. Firing: shock rings and glare. After: smoke, steam and ash. | C (pictures of the breath) S (the hush) |
| What stands on nothing comes down, creaking first. What stands on the ground stays. | T |
| Trees cut through fall away from the blow, their trunks along the ground. | T |
| Water runs into craters, trenches and footprints. | T |
| Shockwaves shatter windows. Iron gives way later than wood. | S |
| A blast's crater stays radioactive for 15 minutes, saved with the world, then the ground grows over. | T |
| Far sounds come late, underwater ones are dull, footsteps suit the ground, roars come through. | S |
| Leaves on the storm's gusts, and King Ghidorah lit from behind by lightning in his cloud. | S |

### Progress, performance, settings (sections 13, 14 and 16)

| | |
|---|---|
| Sixteen advancements. | T (the ones the mod awards) |
| Blasts at once share one number of blocks looked at a tick (`destructionBlocksPerTick`), and still finish. | T |
| A limit on the mod's particles; pieces of a monster under a pixel on your screen aren't drawn. | S |
| Low, Medium, High (as the mod comes) and Cinematic graphics presets, on a new settings page. | C |
| An old settings file keeps your values; only those still at an old default move to the new one. | T |

## Bugs fixed

- **Shinsei Maru:** holes in the hull; falling through or being left behind on a moving deck; the helmsman able to face astern; walking straight off
  the front of the wheelhouse roof.
- **Ghidorah's bite** could hurt where its jaws weren't.
- **G-Ghidorah had no clips for sixteen of King Ghidorah's storm moves.** They're in his file now.
- **Scenes lost cues** when a client stalled for more than 8 ticks. They now catch up over 20.
- **Dolphins, turtles, axolotls and frogs** no longer die near him, only fish and squid.
- Found by this round's own tests, in this round's own work:
  - Godzilla walked off to look at an explosion in the middle of bringing a building down, and lost the part he means to leave standing.
  - He left cabins of stripped logs half standing: their roof gone, he took the walls for trees.
  - Giving up on a building he was knocking down, he could tread what was left of it flat at once.
  - Felled trees put themselves back up: the cut log landed on its stump, and each one above on the last.
  - A dropped item slid off the moving deck.
  - The roof's railing, first made of thin solid boxes, let you through as she rocked. She now holds whoever's on her roof behind it herself.
- **Memory:** the lists of dying fish and of recent explosions kept a closed world in memory. Both are emptied when a world closes.

## Animations

- **Ghidorah, changed:** `walk`, `bite`, `stomp`, `lightning`, `fly_lightning`, `recover`.
- **Ghidorah, new:** `threat`, `struggle_gather`, `struggle_rise`, `struggle_snap`, `struggle_spread`, `struggle_wings`.
- **G-Ghidorah, changed:** `atomic_fire`, `atomic_fire_unstable`, `atomic_recovery`, `atomic_death`.
- **G-Ghidorah, new:** `bite_low_l`, `bite_low_c`, `bite_low_r`, `tail_whip`, and King Ghidorah's sixteen storm clips.
- **King Ghidorah to G-Ghidorah, changed:** `transform_g_ghidorah`.
- Godzilla's and King Ghidorah's own clips weren't changed. Their new movement is laid over them in code (`LivingMotion`, `PoseBlend`).

## Settings added

Every one, with its default and range, is in [CONFIGURATION.md](CONFIGURATION.md).

- **`(top)`:** `settingsVersion`
- **`atomic_breath`:** `nuclearBombAcceleration`
- **`g_ghidorah`:** `gGhidorahSecondBeamDamageShare`, `gGhidorahThirdBeamDamageShare`, `gGhidorahDeterioration`
- **`ghidorah`:** `ghidorahAccuracyOnFoot`, `ghidorahBiteRadius`
- **`kaiju_movement`:** `proceduralMovement`, `godzillaInstincts`
- **`performance`:** `destructionBlocksPerTick`
- **`destruction_aftermath`:** `structuralCollapse`, `collapseBlocksPerTick`, `collapseDebris`, `treesFall`, `shockwavesShatterWindows`, `waterEntersCraters`, `aftermathMinutes`, `aftermathRadiation`, `aftermathRecovery`
- **`dead_fish`:** `enableDeadFishPhenomenon`, `deadFishRadius`, `deadFishLifetimeSeconds`, `maximumFloatingFishCorpses`, `enableFishDistress`, `enableFishBubbles`, `affectModdedFish`
- **`shinsei_maru`:** `shinseiMaruWaveMotion`
- **`graphics`:** `effectParticleMultiplier`, `mostEffectParticles`, `leastDetailPixels`
- **`atomic_breath_effects`:** `breathDarkness`, `breathFlash`, `hushBeforeBreath`
- **`sound`:** `soundTravels`, `underwaterMuffling`, `roarEchoes`, `voicesFirst`

Changed defaults (kept if you had set your own): `gGhidorahRecoilStrength` 1.0 to 1.1, and G-Ghidorah's beam deviations: middle head 20 to 15
sideways and down and 45 to 30 up, side heads 55 to 60 up.

## Section 17's audits

| Asked | How | Found |
|---|---|---|
| Dedicated server | The game tests run on a dedicated-type server, which can't load client classes. | Passed |
| Client classes isolated | Every file outside `client/` that names one was listed: packets' handlers, `ClientConfig`, and three that did before. | Nothing new |
| Saving and loading | Tests for the bomb, the crater, both transformations, storms, encounters. | Passed |
| Multiplayer sync | Read through. The boat's crew is sent as places on her deck, each tick. | **Not run with two real players** |
| Old settings files | A test loads one. | Passed |
| Duplicate animation controllers | Searched every entity. | None |
| Forced chunk loading | Searched this round's changes. | None added |
| Double damage | Tests count one hit for each bite, whip and overlapping beam. | Passed |
| Memory | Read every new list that outlives a tick. | Two, fixed (above) |
| Scenes still finish | CI plays the Emily chase, the Takao battle, the first contact and finisher, the storm, and the one-beam kill. | Passed |

## Known issues and what isn't done

- **Slanting rain** in the wind isn't done. Minecraft draws rain straight down, and changing that breaks with Embeddium, Oculus and weather mods.
- **Solas:** nothing new was done for it, and it isn't among the shaders CI runs (Complementary Reimagined is).
- **Frame rate and tick time weren't measured.** CI draws in software. The limits above are counts, not timings.
- **Buildings of more than 6,000 joined blocks** are taken to stand, whatever is knocked out from under them.
- **Felled tall trees:** a log here and there breaks as it lands instead of lying in the row.
- **The replay mod's crash** still needs your newest `.minecraft/crash-reports` file, and whether it was recording or playing back.
- **Cabins of ordinary logs:** Godzilla can't tell their walls from trees, so once the roof's gone he may leave them standing. Stripped logs he
  knows for a building.
- **Failed once, never explained:** a test of Minus Zero and King Ghidorah going for each other, and one of Godzilla flattening a stone house
  (27 December). Both have passed in every run since.

## What to check in the game

1. Two or more players on one Shinsei Maru: one at the wheel, one at the gun, one walking, with real lag.
2. The gunner's hands on the grips at every angle, and with armour on.
3. How the fish die and float in a real ocean, and Godzilla's wake there.
4. How moves run into each other: Godzilla, Ghidorah, King Ghidorah and G-Ghidorah, watched at full speed.
5. Godzilla left alone for ten minutes: looking about, going to explosions, losing interest.
6. The hush before the breath, late thunder and explosions, and underwater sound, with real speakers.
7. Collapsing buildings in a village and in a big build of yours.
8. G-Ghidorah wearing out.
9. Frame rate with each graphics preset, with and without shaders.
10. An old world with its own settings file.

## Files

### New source and resource files

- **`client`:** `BreathPresence.java`, `GraphicsPresets.java`, `GunnerPose.java`, `OceanEffects.java`
- **`client/render`:** `FarDetail.java`, `FishCorpseRenderer.java`, `PoseBlend.java`
- **`encounter`:** `Milestones.java`
- **`entity`:** `Aftermath.java`, `BoatDecks.java`, `Collapse.java`, `Disturbances.java`, `FishCorpseEntity.java`, `GGhidorahStrikes.java`, `GodzillaInstincts.java`, `LivingMotion.java`, `SeaAround.java`, `WyvernPose.java`
- **`gametest`:** `DestructionGameTests.java`
- **`mixin`:** `HumanoidModelMixin.java`
- **`network`:** `BoatDeckPacket.java`
- **`resources/assets/godzillaminusone/g_ghidorah`:** `strikes.json`
- **`resources/data/godzillaminusone/advancements`:** `g_ghidorah.json`, `ghidorah.json`, `godzilla.json`, `king_ghidorah.json`, `lightning_rod_spear.json`, `military_vehicle.json`, `minus_one_down.json`, `minus_zero.json`, `monster_radar.json`, `naval_mine.json`, `ocean_encounter.json`, `odo_island_monster.json`, `root.json`, `settlement.json`, `shinsei_maru.json`, `survivor.json`
- **`resources/data/godzillaminusone/tags/entity_types`:** `dead_fish_affected.json`, `dead_fish_immune.json`

### Changed source and resource files

- **`(package root)`:** `ClientConfig.java`, `Config.java`, `GodzillaMinusOne.java`
- **`client`:** `ClientFx.java`, `ClientMuffle.java`, `ClientSetup.java`, `GhidorahEffects.java`, `GhidorahSky.java`, `ModConfigScreen.java`, `RivalSceneEffects.java`, `ShinseiMaruControls.java`, `StormClient.java`, `TakaoEncounterEffects.java`
- **`client/harness`:** `GGhidorahScenes.java`, `Scenes.java`, `ShotsHarness.java`, `StormScenes.java`, `WyvernScenes.java`
- **`client/particle`:** `Fx.java`, `FxParticle.java`
- **`client/render`:** `GGhidorahModel.java`, `GGhidorahRenderer.java`, `GTransformRenderer.java`, `GhidorahModel.java`, `GhidorahRenderer.java`, `GodzillaMinusZeroModel.java`, `GodzillaModel.java`, `GodzillaRenderer.java`, `KingGhidorahModel.java`, `KingGhidorahRenderer.java`, `ShinseiMaruRenderer.java`
- **`encounter`:** `Presets.java`
- **`entity`:** `Blasts.java`, `BreathTrench.java`, `Destruction.java`, `GGhidorahEntity.java`, `GhidorahEntity.java`, `GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `KingGhidorahEntity.java`, `KingGhidorahStormScript.java`, `NuclearBombEntity.java`, `PlayerGhidorah.java`, `Rivals.java`, `ShinseiMaruEntity.java`, `ShinseiMaruPart.java`, `TakaoDecks.java`
- **`gametest`:** `EncounterGameTests.java`, `GGhidorahGameTests.java`, `GhidorahGameTests.java`, `ModGameTests.java`, `RampageGameTests.java`, `RivalFightGameTests.java`, `ShinseiMaruGameTests.java`, `StormGameTests.java`, `TakaoGameTests.java`
- **`mixin`:** `ClientLevelMixin.java`, `LevelEntitiesMixin.java`, `PlayerFloatingMixin.java`
- **`network`:** `FxPacket.java`, `ModNetwork.java`
- **`registry`:** `ModEntities.java`
- **`resources`:** `godzillaminusone.mixins.json`
- **`resources/assets/godzillaminusone/animations/entity`:** `g_ghidorah.animation.json`, `ghidorah.animation.json`, `king_ghidorah_g_transformation.animation.json`
- **`resources/assets/godzillaminusone/geo/entity`:** `ghidorah.geo.json`, `shinsei_maru.geo.json`
- **`resources/assets/godzillaminusone/lang`:** `en_us.json`
- **`resources/assets/godzillaminusone/textures/entity`:** `shinsei_maru.png`

### Outside the mod itself

- **New:** `tools/check_hull.py`, `docs/v0.2.0/DEVELOPMENT_REPORT.md`
- **Changed:** `.github/workflows/build.yml`, `docs/shinsei_maru_preview.png`, `docs/v0.2.0/CHANGELOG.md`, `docs/v0.2.0/CONFIGURATION.md`, `docs/v0.2.0/README.md`, `tools/make_g_ghidorah.py`, `tools/make_props.py`, `tools/make_wyvern.py`
