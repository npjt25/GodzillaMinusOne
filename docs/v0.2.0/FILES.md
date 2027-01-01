# 0.2.0: new and changed files

Compared with 0.1.0 (commit `0bc88a5`). All paths are from the project's root. Java files are under
`src/main/java/com/npjt25/godzillaminusone/`, and resources under `src/main/resources/`.

## New files

**Code**

| File | What it is |
|---|---|
| `block/AirRaidSirenBlock.java` | The air-raid siren block. |
| `block/AirRaidSirenBlockEntity.java` | When the siren sounds and winds down, and its wail. |
| `block/MeteoriteVeinBlock.java` | The meteor's cracks: dark until Ghidorah wakes, then glowing gold. |
| `client/ClientMuffle.java` | The ear-ringing muffle after the meteor strikes or wakes. |
| `client/render/MeteorRenderer.java` | Draws the falling meteor, the same rock that lands. |
| `encounter/EncounterCommands.java` | The new `/godzilla` admin commands (see [COMMANDS.md](COMMANDS.md)). |
| `encounter/EncounterData.java` | The world's encounters, cooldowns and history, saved with the world. |
| `encounter/EncounterOrder.java` | Where an encounter sends a Godzilla, and what he does there. |
| `encounter/KaijuBehavior.java` | The behavioural states (calm, curious, stalking …). |
| `encounter/KaijuEncounterManager.java` | Natural encounters: starting them, their stages, the signs, the invasion. |
| `encounter/KaijuPersonality.java` | A Godzilla's temper and what he's about, for Minus One and Minus Zero. |
| `encounter/Presets.java` | The Survival, Horror, Cinematic and Performance presets. |
| `encounter/SettlementFinder.java` | Finds villages (and registered settlements) to invade. |
| `encounter/Settlements.java` | Settlements registered by hand. |
| `entity/BreathTrench.java` | The atomic breath's trench. |
| `entity/GhidorahMeteor.java` | Ghidorah's meteor, stage by stage, saved with the world. |
| `entity/MeteorEntity.java` | The meteor while it's falling. |
| `entity/MeteorShape.java` | The meteor's shape, the same on the server and the client. |
| `gametest/BreathTrenchGameTests.java` | Trench tests. |
| `gametest/EncounterGameTests.java` | Encounter, settlement, siren, preset, radar and preview tests. |
| `gametest/GhidorahMeteorGameTests.java` | Meteor tests. |
| `registry/ModBlocks.java` | Registers the siren, meteorite and meteorite vein blocks. |
| `registry/ModBlockEntities.java` | Registers the siren's block entity. |

**Resources**

- **Siren:** `assets/godzillaminusone/blockstates/air_raid_siren.json`; `models/block/air_raid_siren.json` and
  `air_raid_siren_active.json`; `models/item/air_raid_siren.json`; five textures in `textures/block/air_raid_siren_*.png`;
  `data/godzillaminusone/loot_tables/blocks/air_raid_siren.json`.
- **Meteorite and its veins:**
  - blockstates `meteorite.json` and `meteorite_vein.json`;
  - block models `meteorite.json` and `meteorite_vein_0`–`3.json`;
  - item models `meteorite.json` and `meteorite_vein.json`;
  - textures `meteorite.png` and `meteorite_vein_0`–`3.png`;
  - loot tables `meteorite.json` and `meteorite_vein.json`.
- **Pickaxes:** `data/minecraft/tags/blocks/mineable/pickaxe.json` lets them mine the new blocks.
- **Radar:** the advanced radar's lights, in item models `monster_radar_orange.json`, `_purple.json` and `_white.json`,
  and the matching textures.
- **King Ghidorah's eye glow:** `textures/entity/king_ghidorah_glow.png`.
- **The 0.1.0 tail whips** kept as the legacy option: `tail_whip/godzilla_legacy_left.json` and `_right.json`, and
  `godzilla_minus_zero_legacy_left.json` and `_right.json`.

**Tools**

| File | What it is |
|---|---|
| `tools/retarget_bedrock.py` | Retargets the add-on's moves onto Minus One and Minus Zero, and renders the comparison sheets. |
| `tools/make_blocks.py` | Makes the siren's and the meteorite's textures and models. |
| `tools/make_config_docs.py` | Writes [CONFIGURATION.md](CONFIGURATION.md) from `Config.java` and `ClientConfig.java`. |
| `tools/owner_edits/godzilla_dead.paint.json`, `godzilla_minus_zero_dead.paint.json` | Your repaint, applied to the corpses. |

**Backups (not packaged in the mod)**

- **`backups/animations-0.1.0/`:** Minus One's and Minus Zero's animation files and tail-whip paths, as they were.
- **`backups/models-0.1.0/`:** Ghidorah's, King Ghidorah's and the transformation's geometry, textures and
  animations, as they were.
- **`backups/textures-0.1.0/`:** Minus One's and Minus Zero's textures (and their corpses'), as they were.

**Documents (`docs/v0.2.0/`)**

- `README.md` (the index), `CHANGELOG.md`, `FILES.md` (this page), `REPORT.md`, `ANIMATION_REPORT.md`, `COMMANDS.md`
  and `CONFIGURATION.md`.
- **`animations/`:** 34 comparison sheets, plus `claw_up_hands.webp`.
- **`ghidorah/`:** 40 renders: 20 before-and-after comparisons and 20 of the new model alone.
- **`king_ghidorah/`:** 30 before-and-after comparisons, 30 of the new model alone in `updated/`, and a README.

## Changed files

**Code**

| File | What changed |
|---|---|
| `Config.java` | 101 new settings, the presets and the Pursuit & Encounters categories. |
| `ClientConfig.java` | 6 new client settings: camera shake and its strength, reduced motion, no flashing, no screen distortion, and the amount of dust and debris. |
| `GodzillaMinusOne.java` | Registers the new blocks and block entities. |
| `client/ClientFx.java` | Receives the new effects: the encounters' signs, the meteor's strike and ear-ringing, the trench's dust and steam. Camera shake follows the new settings. |
| `client/ClientSetup.java` | The meteor's renderer and the radar's new lights. |
| `client/ModConfigScreen.java` | The Pursuit & Encounters page. |
| `client/ModKeyMappings.java`, `client/PlayerGodzillaControls.java` | A player Godzilla's new keys: Y (stomp), I and O (Minus Zero's roars 2 and 3). |
| `client/harness/Scenes.java`, `TailWhipScenes.java`, `WyvernScenes.java` | In-game checks: the new settings page, the new tail swipe, the meteor's fall and strike, and the wider flash check. |
| `client/particle/Fx.java` | The trench's, the signs' and the meteor's particles, the stomps' dust at the foot, and the particle-amount setting. |
| `client/render/GodzillaRenderer.java`, `GodzillaMinusZeroRenderer.java` | Minus Zero's plates lighting on the add-on's timing (or the 0.1.0 way, as set). |
| `client/render/GhidorahModel.java`, `GhidorahRenderer.java`, `KingGhidorahRenderer.java` | The new models, their glowing eyes (redrawn on the head bones only), and the lightning's origin fix. |
| `client/render/NuclearCloud.java` | The reduced-flash setting. |
| `entity/Destruction.java` | Spares a settlement's buildings during a natural invasion (when set), and stops the trench along with the rest. |
| `entity/GodzillaEntity.java` | The new moves, the trench, personalities, encounter orders and the previews. |
| `entity/GodzillaMinusZeroEntity.java` | The three roars and the add-on's charge. |
| `entity/GhidorahEntity.java` | The half-health fixes and the meteor entrance. |
| `entity/KingGhidorahEntity.java` | The new model's head positions. |
| `entity/LightningRodSpearEntity.java` | The spear looks 16 blocks round, so it can't miss Ghidorah's side. |
| `entity/GodzillaCommands.java` | The player's new moves as commands: `stomp`, `roar2` and `roar3`. |
| `entity/PlayerGodzilla.java` | A player Godzilla's new scratches, stomps and roars. |
| `entity/TailWhip.java` | The new swipe, timed to its phases. |
| `gametest/GhidorahGameTests.java`, `ModGameTests.java`, `TailWhipGameTests.java` | Tests for the spear's side strike, the new moves and the new swipe. |
| `item/MonsterRadarItem.java` | The advanced radar. |
| `network/FxPacket.java` | The new effects. |
| `registry/ModCreativeTabs.java`, `ModEntities.java`, `ModItems.java`, `ModSounds.java` | The new blocks and their items, the falling meteor, and the siren's sound. |

**Resources**

- **Animations:** `godzilla.animation.json` and `godzilla_minus_zero.animation.json` (the retargeted moves);
  `ghidorah.animation.json`, `king_ghidorah.animation.json` and `ghidorah_transformation.animation.json` (the new
  models' bones).
- **Models:** `ghidorah.geo.json`, `king_ghidorah.geo.json` and `ghidorah_transformation.geo.json`; and
  `transformation/ghidorah_transformation_hidden.json`.
- **Textures:** Minus One's and Minus Zero's (and their corpses'); Ghidorah's, King Ghidorah's and the
  transformation's, with their glow textures.
- **Tail-whip paths:** `tail_whip/godzilla_left.json` and `_right.json`, and `godzilla_minus_zero_left.json` and
  `_right.json`.
- **Also:** `lang/en_us.json`, `sounds.json` and `models/item/monster_radar.json`.

**Other**

- **`gradle.properties`:** version 0.2.0.
- **`README.md`:** the 0.2.0 features.
- **`docs/ghidorah_preview.png`, `docs/ghidorah_scale.png`:** the new Ghidorah.
- **Tools:**
  - `tools/make_wyvern.py` and `make_ghidorah.py`: Ghidorah's and King Ghidorah's new models and textures.
  - `tools/convert_addon.py` and `make_minus_zero.py`: your repaint, applied to the corpses too.
  - `tools/make_icons.py`: the advanced radar's lights.
  - `tools/owner_edits/godzilla.paint.json` and `godzilla_minus_zero.paint.json`: your repaint.

## Third round (since the second round's build)

**New files**

- **G-Ghidorah:** his code, assets, loot table, tests and in-game scenes are listed on
  [his page](g_ghidorah/README.md#files). Also `models/item/g_ghidorah_spawn_egg.json`.
- **`tools/make_g_ghidorah.py`:** builds his model, the transformation's, their textures, glow and cracks, and his
  animations.
- **`docs/v0.2.0/g_ghidorah/`:** his page, 24 renders and 3 sheets of in-game screenshots. New renders were also added to `king_ghidorah_face/`
  (`11_eyes_reverted…`, `12_eyes_reverted…`, `13_roar_2_heads_up_side`) and `minus_zero_dorsals/` (19 to 21).

**Changed files**

| File | What changed |
|---|---|
| `Config.java` | `tailWhipSpeed`, and the `g_ghidorah` section (31 settings). |
| `entity/GodzillaEntity.java`, `GodzillaMinusZeroEntity.java` | The underwater display before combat; the tail strike's glow, then the swipe; moves cut in at once; the breath started with G-Ghidorah's and held on his chest; no walking footfalls during the whip. |
| `entity/TailWhip.java`, `PlayerGodzilla.java` | The whip's speed, and the strike's swipe. |
| `entity/KingGhidorahEntity.java` | His transformation; moves cut in at once; what G-Ghidorah shares opened up to him. |
| `entity/GhidorahEntity.java`, `OdoIslandMonsterEntity.java` | Moves cut in at once; Ghidorah's hit timings moved with them. |
| `entity/PlayerGhidorah.java`, `GodzillaCommands.java`, `client/PlayerGhidorahControls.java`, `client/ModKeyMappings.java`, `network/ModNetwork.java` | Playing as G-Ghidorah. |
| `client/PlayerGodzillaControls.java`, `client/render/GodzillaMinusZeroModel.java` | The tail strike's plate lit and held up through the swipe. |
| `client/render/KingGhidorahModel.java`, `KingGhidorahRenderer.java`, `TransformationClip.java`, `client/ClientSetup.java` | Drawing the transformation, and what G-Ghidorah's renderer builds on. |
| `GodzillaMinusOne.java`, `registry/ModEntities.java`, `ModItems.java`, `ModCreativeTabs.java` | G-Ghidorah and his egg. |
| `tools/make_ghidorah.py` | King Ghidorah's old eyes; Roar 2 roared upwards. His model, texture, glow and animations, and Ghidorah's transformation, rebuilt. |
| `tools/make_minus_zero_dorsals.py` | Minus Zero's fins 15% smaller and straight. His model rebuilt. |
| `tools/make_minus_zero_animations.py` | `animation.gojira.tail_strike_glow`, added to his animations. |
| `tools/check_beam_pose.py` (new) | Checks where the game has each Godzilla's beam against his charge animations. |
| `encounter/Presets.java` | A preset's settings checked to have stayed set. |
| `gametest/`, `client/harness/` | New and updated checks. |
| `lang/en_us.json`, `mods.toml`, `README.md` | Names, keys, credits and G-Ghidorah's section. |

## Ninth round

**New files (the Emily chase)**

- **`entity/EmilyChaseController.java`:** the chase itself, on the server: lying in wait, setting off, swimming after her,
  the bite, and how it ends.
- **`entity/EmilyChaseState.java`, `EmilyChasePlan.java`, `EmilyChasePose.java`:** its stages; how fast he must swim and how
  steeply she climbs for it to come out as set; where every part of him is at any moment.
- **`client/EmilyChaseEffects.java`, `client/render/ChaseWater.java`:** the spray, mist, bubbles and drops; the swell, bow
  wave, splashes, sheets of water and foam.
- **`emily_chase/motion.json`:** his poses, as the server reads them. The same clips are in
  `animations/entity/godzilla_minus_zero.animation.json`.
- **`textures/entity/emily_chase_water.png`, `textures/particle/water_*.png`, `particles/water_*.json`, nine
  `sounds/emily_chase_*.ogg`:** the water and the sounds.
- **`gametest/EmilyChaseGameTests.java`, `client/harness/ChaseScenes.java`:** its checks.
- **`tools/make_emily_chase_animations.py`, `make_emily_chase_water.py`, `make_emily_chase_sounds.py`:** make the above.

**New files (the fight)**

- **`entity/KnockedBack.java`:** the knock back after every third blow (25 blocks then, 40 since the tenth round).
- **`client/render/BiteScars.java`, `models/decals/godzilla_minus_zero_scars.json`,
  `textures/entity/godzilla_minus_zero_scars.png`:** the scars.
- **`client/render/ShadowPass.java`:** tells a shader pack's shadow pass from the real one.
- **`gametest/RivalFightGameTests.java`, `client/harness/FightScenes.java`:** its checks.
- **`gametest/MobGriefing.java`:** puts that rule back however a test ends.
- **`tools/make_bite_scars.py`, `make_minus_zero_fight.py`:** make the scars, and his squirming and looking down.

**Changed files**

| File | What changed |
|---|---|
| `Config.java` | The `emily_chase` section. |
| `entity/GodzillaMinusZeroEntity.java` | In a chase he's moved and posed by it; his scars; being bitten. |
| `entity/GodzillaEntity.java` | Being knocked back; the slam; looking down before he roars over G-Ghidorah. |
| `entity/KingGhidorahEntity.java`, `Rivals.java` | Being knocked back; biting him where he lies; leaving him be. |
| `entity/GGhidorahEntity.java` | What's left of him doesn't hold up Minus Zero's roar. |
| `entity/EmilyEntity.java`, `EmilyFlight.java`, `EmilyPart.java` | Her longer takeoff run in a chase; being caught; W held as you sit down doesn't count. |
| `encounter/KaijuEncounterManager.java`, `EncounterCommands.java`, `block/AirRaidSirenBlockEntity.java` | They wait while he's after her; `/godzilla emily`; the siren doesn't give him away. |
| `client/render/GodzillaMinusZeroModel.java`, `GodzillaMinusZeroRenderer.java`, `GodzillaRenderer.java` | His poses in the chase; his scars. |
| `client/render/GodzillaStatueRenderer.java` | No eye glow on Minus Zero's statues. |
| `client/render/EmilyUnbuilt.java` | Draws him too where the game leaves him out. |
| `client/render/SearchlightRenderer.java`, `client/IntimidationClient.java` | Nothing drawn in a shader pack's shadow pass. |
| `client/ClientSetup.java`, `registry/ModParticles.java`, `ModSounds.java`, `sounds.json`, `lang/en_us.json` | The water and the sounds. |
| `client/harness/Scenes.java`, `GGhidorahScenes.java`, `ShotsHarness.java`, `.github/workflows/build.yml` | The new pictures, the chase's own jobs, slow motion for them. |
| `animations/entity/godzilla_minus_zero.animation.json`, `king_ghidorah.animation.json`, `g_ghidorah.animation.json` | The chase's 12 clips; squirming; looking down; biting downwards. Every clip already there is as it was. |
| `geo/entity/g_ghidorah.geo.json`, `king_ghidorah_g_transformation.geo.json` and their textures | G-Ghidorah's eyes. |

## Sixth round

**New files (the Emily)**

- **`entity/EmilyEntity.java`, `EmilyFlight.java`, `EmilyPart.java`:** her, how she flies, and the sections of her that are
  clicked and hit.
- **`item/EmilyItem.java`, `network/EmilyPacket.java`:** putting her down; the pilot looking about.
- **`client/EmilyControls.java`, `EmilyHud.java`, `EmilySounds.java`, `EmilyEffects.java`, `client/render/EmilyRenderer.java`,
  `EmilyUnbuilt.java`:**
  camera and controls, instruments, sounds, water, and drawing her.
- **`geo/entity/emily.geo.json`, `textures/entity/emily.png`, `animations/entity/emily.animation.json`:** your files,
  byte for byte (a game test checks). Her moving parts are turned in code, so the clip isn't played.
- **`textures/entity/emily_prop_blur.png`, `textures/item/emily.png`, `models/item/emily.json`, `recipes/emily.json`, nine
  `sounds/emily_*.ogg`:** made for her by `tools/make_emily_assets.py` and `tools/make_icons.py`.
- **`gametest/EmilyGameTests.java`, `client/harness/EmilyScenes.java`:** her checks.

**Other new files:** `tools/trim_roars.py`, which cuts Minus Zero's roars to the roar; `client/render/EmilyUnbuilt.java`,
which draws the Emily where the game leaves her out.

**Minus Zero's new model:** `tools/owner_edits/godzilla_minus_zero.model.geo.json` (as sent),
`tools/make_minus_zero_owner_model.py`, and `backups/models-0.2.0-minus-zero-2/`. Changed by them:
`geo/entity/godzilla_minus_zero.geo.json`, `textures/entity/godzilla_minus_zero.png` and `godzilla_minus_zero_dead.png`,
and `client/render/GodzillaMinusZeroModel.java` (his jaw).

**Changed files**

| File | What changed |
|---|---|
| `Config.java`, `ClientConfig.java` | The Emily's settings; the clash's; `minusZeroDiveDepth`. |
| `registry/ModEntities.java`, `ModItems.java`, `ModCreativeTabs.java`, `ModSounds.java`, `network/ModNetwork.java`, `client/ClientSetup.java`, `client/ModKeyContexts.java` | The Emily; Free Look works in her too. |
| `entity/GGhidorahEntity.java`, `GodzillaEntity.java`, `KingGhidorahEntity.java` | Flying off, the clash, the two beams' push. |
| `entity/GodzillaMinusZeroEntity.java` | His roars' lengths; how deep he swims. |
| `entity/KingGhidorahEntity.java`, `PlayerGhidorah.java`, `Destruction.java` | The stomp's crater; the ground ripped up. |
| `client/render/GGhidorahModel.java`, `GGhidorahRenderer.java`, `client/GhidorahEffects.java` | His in-breath's blue light; his beams thrown skyward. |
| `tools/make_g_ghidorah.py`, `g_ghidorah.animation.json`, `godzilla_minus_zero.animation.json` | The clash's clips; the cut roars. |
| `gametest/`, `client/harness/` | New and updated checks. |
| `sounds.json`, `lang/en_us.json` | The Emily's. |

## Fifth round

**New file:** `textures/entity/atomic_flare.png`, the light in G-Ghidorah's mouths.

**Changed files**

| File | What changed |
|---|---|
| `entity/GGhidorahEntity.java`, `GodzillaEntity.java`, `PlayerGodzilla.java` | One of Minus Zero's beams kills him; where his beams end, smoothly, for drawing. |
| `client/render/GGhidorahRenderer.java`, `GGhidorahModel.java` | His beams drawn as Godzilla's; his heads follow them smoothly. |
| `client/GhidorahEffects.java`, `client/particle/Fx.java`, `entity/EffectHooks.java` | Godzilla's beam's impact where his strike. |
| `gametest/GGhidorahGameTests.java`, `client/harness/GGhidorahScenes.java` | Killed from full health by one beam; Minus One's doesn't; a close picture of his beams. |

## Fourth round

**New files**

- **`entity/KingGhidorahConquest.java`:** King Ghidorah carried on to a village out of where the world's running.
- **`gametest/ConquestGameTests.java`:** the village destroyed, and his flight to one far off.

**Changed files**

| File | What changed |
|---|---|
| `Config.java` | `gGhidorahHealthLeftAfterTransformation` (in place of `gGhidorahPostTransformationHealthPercent`), `kingGhidorahDestroysNearestVillage`, `kingGhidorahVillageSearchDistance` (since the sixteenth round `villageSearchRadius`), `godzillaMinusZeroTailAttackSpeed`, `stompCraterScale`. |
| `entity/GGhidorahEntity.java`, `PlayerGhidorah.java`, `client/PlayerGhidorahControls.java` | No gravity beams or lift; a quarter of his health; his plates' punches; he never flees. |
| `client/render/GGhidorahRenderer.java`, `GTransformRenderer.java` | His plates black at rest, lit as they punch up. |
| `entity/GhidorahEntity.java` | Lying still 10 s, then the transformation; King Ghidorah sent to the nearest village. |
| `entity/KingGhidorahEntity.java`, `encounter/SettlementFinder.java` | The nearest village sought and destroyed. |
| `entity/GodzillaEntity.java`, `TailWhip.java`, `PlayerGodzilla.java`, `Destruction.java` | Minus Zero's tail attacks faster; the stomp's crater; what the easing out needs. |
| `client/render/GodzillaModel.java`, `GodzillaRenderer.java` | Attacks and the tail whip eased out of. |
| `tools/make_g_ghidorah.py`, `make_transformation.py` | His eyes, plates and their punch; the transformation as one body. Their models, textures and animations rebuilt. |
| `gametest/`, `client/harness/` | New and updated checks. |

## Twelfth round

**The Takao, new:**
- **Assets:** `geo/entity/takao.geo.json`, `textures/entity/takao.png`, `animations/entity/takao.animation.json` (the owner's,
  unchanged), `textures/item/takao.png`, `takao_shell.png`, their item models, `data/…/takao/shape.bin` (her decks and firing
  arcs, worked out from the model), two recipes, `damage_type/takao_shell.json`, all by `tools/make_takao.py` but the first three.
- **Her:** `entity/TakaoEntity.java`, `TakaoHelm.java` (engines, rudder), `TakaoPose.java`, `TakaoShape.java`, `TakaoDecks.java`
  and `TakaoTile.java` (solid decks), `TakaoGuns.java`, `TakaoShellEntity.java`, `TakaoDamage.java`, `TakaoFate.java`
  (sinking), `TakaoEggs.java` (spawn eggs used aboard), `KaijuBody.java` (where on Godzilla a shell hits), `WarshipFight.java` (his side of it), `item/TakaoItem.java`,
  `network/TakaoPacket.java`.
- **On screen:** `client/TakaoControls.java`, `TakaoHud.java`, `TakaoEffects.java`, `TakaoSounds.java`,
  `client/render/TakaoRenderer.java`, `TakaoShellRenderer.java`.
- **Hooks into the game:** `mixin/LevelEntitiesMixin.java` (decks to stand on), `PlayerFloatingMixin.java` (nobody kicked for
  flying on them), `ExplosionAccessor.java`.
- **Checks:** `gametest/TakaoGameTests.java`, `client/harness/TakaoScenes.java`, `ShotsHarness.java`, `.github/workflows/build.yml`
  (the takao and takao-shaders jobs).

**The Takao, changed:** `GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `KingGhidorahEntity.java`, `GhidorahEntity.java`,
`TailWhip.java`, `PlayerGodzilla.java`, `Blasts.java`, the registries, `Config.java`, `ClientConfig.java`, `ModNetwork.java`,
`ClientFx.java`, `ClientSetup.java`, `ModKeyMappings.java`, `ModKeyContexts.java`, `CameraPacket.java`, `FxPacket.java`,
`EffectHooks.java`, `client/particle/Fx.java`, `FxParticle.java` (smoke that clears the camera), `EmilyUnbuilt.java` (she's drawn when
the sea under her middle isn't, and so is every giant), `sounds.json`, `en_us.json`, `godzillaminusone.mixins.json`, three of Minecraft's damage type tags.

**The creatures:**
- **New:** `entity/BeamPath.java` (how far a beam goes), `Structures.java` (what's built, and where), `HurledBuilding.java`,
  `gametest/RampageGameTests.java`.
- **Changed:** `KingGhidorahEntity.java`, `KingGhidorahConquest.java`, `GGhidorahEntity.java`, `GhidorahEntity.java`,
  `GodzillaEntity.java`, `KnockedBack.java`, `Destruction.java`, `LiftedBlocksEntity.java`, `AntiGravityFieldEntity.java`,
  `PlayerGhidorah.java`, `PlayerGodzilla.java`, `Rivals.java`, `client/GhidorahEffects.java`, `client/render/EnergyBeams.java`,
  `GhidorahRenderer.java`, `KingGhidorahRenderer.java`, `GodzillaRenderer.java` (his beam over the sea), `GTransformModel.java`, `GTransformRenderer.java`, both Godzillas'
  animation files (`slammed`, `knocked_out`: made by `tools/make_godzilla_falls.py`), `encounter/SettlementFinder.java`.
- **Checks changed:** `gametest/ModGameTests.java`, `ConquestGameTests.java`, `EncounterGameTests.java`, `RivalFightGameTests.java`,
  `ChunkWaits.java`, `client/harness/BeamScenes.java`, `GGhidorahScenes.java`.

## Eleventh round

- **New:** `entity/AntiGravityFieldEntity.java` (where the blue beams strike), `entity/LiftedBlocksEntity.java` (a floating
  piece of the street), `client/render/EnergyBeams.java` (both beams' light), `AntiGravityFieldRenderer.java`,
  `LiftedBlocksRenderer.java`, `textures/entity/energy_beam_body.png`, `energy_beam_gold.png`, `energy_heart_gold.png`,
  `energy_heart_blue.png`, `energy_haze.png` and `gravity_flare.png` (made by `tools/make_energy_beams.py`),
  `gametest/AntiGravityGameTests.java`, `client/harness/BeamScenes.java`.
- **His beams:** `entity/KingGhidorahEntity.java`, `PlayerGhidorah.java`, `EmilyEntity.java` (floated), `EffectHooks.java`,
  `client/GhidorahEffects.java`, `client/particle/Fx.java`, `client/render/KingGhidorahRenderer.java`,
  `KingGhidorahStatueRenderer.java`, `client/ClientSetup.java`, `registry/ModEntities.java`, `Config.java`, `en_us.json`.
- **Flying back, waiting and closing in:** `entity/KingGhidorahEntity.java`, `GGhidorahEntity.java`, `GodzillaEntity.java`,
  `KnockedBack.java`, `Rivals.java`.
- **G-Ghidorah's mouths and heads:** `tools/make_g_ghidorah.py`, `g_ghidorah.animation.json`,
  `client/render/GGhidorahModel.java`, `GGhidorahRenderer.java`, `KingGhidorahModel.java`.
- **Checks:** `gametest/RivalFightGameTests.java`, `GGhidorahGameTests.java`, `ModGameTests.java`, `MobGriefing.java`,
  `client/harness/GGhidorahScenes.java`, `ShotsHarness.java`, `.github/workflows/build.yml` (the beams-shaders job).

## Tenth round

- **New:** `particles/water_bank.json` and `textures/particle/water_bank_0..2.png`, the bank of mist (made by
  `tools/make_emily_chase_water.py`).
- **The chase:** `entity/EmilyChaseController.java`, `EmilyChasePlan.java`, `EmilyChasePose.java`, `EmilyChaseState.java`
  (`AFTER_HER` is new), `EmilyChaseEffects.java`, `ChaseWater.java`, and Minus Zero's going on after her in
  `entity/GodzillaMinusZeroEntity.java`.
- **Mist that doesn't cut holes in itself, and sits on the water:** `client/particle/FxParticle.java`, `Fx.java` (a soft kind of
  particle).
- **Cruise control:** `entity/EmilyFlight.java`, `EmilyEntity.java`, `network/EmilyPacket.java`, `client/EmilyControls.java`,
  `EmilyHud.java`, `ShinseiMaruControls.java`.
- **The fight:** `entity/GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `KingGhidorahEntity.java`,
  `GGhidorahEntity.java`, `KnockedBack.java`.
- **Checks:** `gametest/EmilyChaseGameTests.java`, `EmilyGameTests.java`, `RivalFightGameTests.java`,
  `client/harness/ChaseScenes.java`.

## Thirteenth round (spawning, the Takao's waves, King Ghidorah's fight)

- **New:** `entity/TakaoEggs.java` (spawn eggs used aboard the Takao), `entity/Peace.java` (the mod's monsters on Peaceful),
  `gametest/SpawnEggGameTests.java` and `client/harness/SpawnScenes.java` (their checks).
- **Changed:** `KingGhidorahEntity.java` (his beams counted, his head growing back, his bite's reach), `GodzillaEntity.java` (his tail
  strike once he's up again), `TakaoEntity.java`, `TakaoDecks.java`, `client/TakaoControls.java`, `network/TakaoPacket.java`,
  `client/render/KingGhidorahModel.java`, `GTransformModel.java`, `client/GhidorahEffects.java`, `KaijuEncounterManager.java`,
  `GhidorahEntity.java`, `OdoIslandMonsterEntity.java`, `GodzillaMinusZeroEntity.java`, `WarshipFight.java`, `Config.java`.
- **Animations:** `king_ghidorah.animation.json` and `g_ghidorah.animation.json` (his three bites only;
  `tools/make_ghidorah.py --only bite_c,bite_r,bite_l`).

## Fourteenth round (Godzilla Minus One and the Takao, King Ghidorah's scales, replays)

**The battle, new:**

- `entity/TakaoEncounterController.java` (what brings it on, and all of it on the server), `TakaoEncounterPhase.java`,
  `TakaoEncounterPlan.java` (where he and she are at any moment), `TakaoEncounterScript.java` (reads `motion.json` and his clips),
  `TakaoBattle.java` (what clients are told of it), `TakaoWaters.java` (finds her a way in), `ScriptClock.java`,
  `ModelPoses.java` (his pose worked out from his clips; taken out of `EmilyChasePose.java`).
- `client/TakaoEncounterEffects.java` (water, smoke, fire, glow, explosion, debris, sounds, shaking).
- `assets/godzillaminusone/takao_encounter/motion.json`, `textures/entity/godzilla_charred.png` and `godzilla_charred_glow.png`,
  `textures/particle/heavy_smoke_0.png` to `_3.png`, `light.png`, `sea_light_0.png` and `_1.png` (with their `particles/*.json`).
- 25 clips in `animations/entity/godzilla.animation.json`: `takao_emerge`, `roar_start`, `roar_interrupted`, `neck_impact`,
  `bombardment`, `chest_impact`, `forced_submerge`, `underwater_approach`, `breach`, `grab_ship`, `boarding_roar`, `fist_windup`,
  `fist_slam`, `fist_withdraw`, `point_blank_aim`, `point_blank_hit`, `release_ship`, `fall_backward`, `underwater_charge`,
  `vertical_atomic_breath`, `under_the_smoke`, `charred_emerge`, `final_roar`, `exhausted_idle`, `retreat`.
- `tools/make_takao_encounter.py` (the clips and `motion.json`), `tools/make_charred.py` (the burnt skin),
  `tools/make_heavy_smoke.py` and `make_battle_light.py` (its smoke and its light).
- `gametest/TakaoEncounterGameTests.java`, `client/harness/TakaoBattleScenes.java` (its checks and pictures).

**The battle, changed:** `GodzillaEntity.java`, `NavalMineEntity.java`, `TakaoEntity.java`, `TakaoGuns.java`,
`TakaoShellEntity.java`, `WarshipFight.java`, `ShinseiMaruEntity.java`, `EncounterCommands.java`, `KaijuEncounterManager.java`,
`Config.java`, `client/TakaoEffects.java`, `client/TakaoSounds.java`, `client/render/GodzillaModel.java`,
`GodzillaRenderer.java`, `TakaoRenderer.java`, `client/ClientSetup.java`, `registry/ModParticles.java`, `GGhidorahRenderer.java`, `GodzillaMinusZeroModel.java` (a helper moved out of it;
how Minus Zero's drawn is the same).

**The rest:** `network/RegistryNumbersPacket.java` and `client/harness/ReplayScenes.java` (replays, new); `KingGhidorahEntity.java`
(30 blocks off); `tools/make_ghidorah.py` and the skins it makes: `king_ghidorah.png`, `king_ghidorah_g_transformation.png`,
`g_ghidorah.png`, `ghidorah_transformation.png` and its glow.

## Fifteenth round (the Takao battle again, and the Emily's climb)

- **New:** `entity/EmilyTrack.java` (where the Emily's drawn between the server's words of her), `tools/make_wreckage.py`, and what it makes:
  `textures/particle/wreckage_0.png` to `_9.png`, with `particles/wreckage.json`.
- **The battle, changed:** `TakaoEncounterPlan.java`, `TakaoWaters.java`, `TakaoEncounterController.java` (her course; how long he waits),
  `TakaoEntity.java`, `GodzillaEntity.java`, `Config.java`, `client/TakaoEncounterEffects.java`, `client/render/GodzillaRenderer.java`,
  `TakaoRenderer.java`, `client/particle/Fx.java` and `FxParticle.java`, `client/ClientSetup.java`, `registry/ModParticles.java`,
  `tools/make_takao_encounter.py`, and what that makes: the 25 `takao_*` clips in `godzilla.animation.json`, and `motion.json`.
- **The Emily, changed:** `entity/EmilyEntity.java`.
- **Tests:** `TakaoEncounterGameTests.java`, `EmilyGameTests.java`, `client/harness/TakaoBattleScenes.java`, `EmilyScenes.java`.

## Sixteenth round (King Ghidorah's storm, and Minus One's snarl)

- **The storm, new:** `storm/KingGhidorahStormController.java` (every storm of a world: coming, going, following, travelling, its
  lightning, saved and told to the clients), `Storm.java` (one of them), `StormPlan.java` (its timing, its journeys, his way down and
  up), `StormShape.java` (its boxes, from Stormfront IV), `StormPhase.java`, `StormFlight.java`, `StormDebug.java` (the readout);
  `entity/KingGhidorahStormScript.java` (what he does with it), `StormLanding.java` (where he lands); `network/StormPacket.java`;
  `client/StormClient.java` (darkness, fog, wind, thunder), `client/render/StormClouds.java` (the clouds), `client/StormKingEffects.java`
  (vapour, dust, shockwave, debris); its shaders in `assets/godzillaminusone/shaders/core/`; `encounter/StormCommands.java`.
- **The game's own sky under it:** `mixin/LevelRendererMixin.java` (new: its ordinary clouds fade away), `mixin/ClientLevelMixin.java`, `mixin/LevelRainMixin.java`, `godzillaminusone.mixins.json`.
- **His clips, new:** 16 in `king_ghidorah.animation.json` (`storm_travel`, `storm_descent`, `cloud_emergence`, `village_descent`,
  `landing_prepare`, `landing_brake`, `heavy_landing`, `landing_recovery`, `entrance_roar`, `battle_stance`, `village_departure`,
  `takeoff_crouch`, `powerful_takeoff`, `storm_ascent`, `enter_clouds`, `emergency_descent`), made by `tools/storm_clips.py`. His model,
  his textures and his other clips are as they were.
- **Changed:** `entity/KingGhidorahEntity.java` (his ceiling, his passes over a village, golems), `Config.java`, `ClientConfig.java`,
  `client/ModConfigScreen.java`, `encounter/EncounterCommands.java`, `network/ModNetwork.java`, `registry/ModSounds.java`, `sounds.json`,
  `lang/en_us.json`.
- **Minus One's snarl:** `entity/GodzillaEntity.java`, `NavalMineEntity.java`, the clip `swim_snarl` (`tools/make_swim_snarl.py`).
- **Tests:** `gametest/StormGameTests.java`, `SettingsHold.java` (new: a setting a test changes holds till it's put back),
  `client/harness/StormScenes.java`, `SpawnEggGameTests.java`, `ModGameTests.java`,
  `client/harness/Scenes.java`; CI's `storm` and `storm-shaders` jobs.

## Seventeenth round (soft clouds, the pyramid, messages and black rain)

- **New:** `storm/StormBillows.java`, `storm/CopperPyramid.java`, `client/StormAtmosphere.java`, `client/ShaderStorm.java`,
  `client/Notices.java`, `client/render/BlackRain.java`, `mixin/shaders/WorldTimeUniformsMixin.java`,
  `godzillaminusone.shaders.mixins.json`, the shader `storm_billow`, the textures `black_rain_streaks.png` and `black_rain_veil.png` and the
  billows' own, `tools/make_storm_billows.py`, `tools/make_black_rain.py`, `tools/ci/storm_check_pack` (tests only).
- **Changed:** `client/render/StormClouds.java`, `client/StormClient.java`, `client/GhidorahSky.java`, `client/ClientFx.java`,
  `client/ModConfigScreen.java`, `client/particle/Fx.java`, `client/PlayerGodzillaControls.java`, `mixin/ClientLevelMixin.java`,
  `entity/KingGhidorahEntity.java`, `entity/KingGhidorahStormScript.java`, `entity/GodzillaEntity.java`, `entity/PlayerGodzilla.java`,
  `network/FxPacket.java`, `Config.java`, `ClientConfig.java`, `lang/en_us.json`, the shaders `storm_cloud` and `storm_sky`.
- **Tests:** `StormGameTests.java`, `RampageGameTests.java`, `client/harness/StormScenes.java`, `ReplayScenes.java`; CI's `storm-uniforms` job.

## Eighteenth round (clouds that gather, and new sounds)

- **New:** `tools/import_moment_sounds.py` and the 25 sounds it lists.
- **Changed:** `registry/ModSounds.java`, `sounds.json`, `lang/en_us.json`, `client/render/StormClouds.java`, `storm/StormPlan.java`, `Config.java`,
  the shaders `storm_billow` and `storm_cloud`, `entity/KingGhidorahStormScript.java`, `KingGhidorahEntity.java`, `GGhidorahEntity.java`,
  `GhidorahEntity.java`, `PlayerGhidorah.java`, `GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `PlayerGodzilla.java`, `KnockedBack.java`,
  `TailWhip.java`, `Blasts.java`, `EmilyChaseController.java`, `client/TakaoEncounterEffects.java`, both Godzillas' animations (sound keyframes only).
- **Tests:** `StormGameTests.java`, `ModGameTests.java`, `client/harness/StormScenes.java`.

## Twenty-second round (two scenes with King Ghidorah, Minus Zero's second breath)

- **New:** `entity/RivalSceneController.java` (when, who, the server's side of it), `RivalSceneScript.java`, `RivalScene.java`, `RivalPart.java`,
  `RivalSceneData.java` (who's had it, saved with the world), `ModelPoses.java`, `client/RivalSceneEffects.java` (what's seen and heard);
  `animations/entity/godzilla_minus_zero_rivals.animation.json`, `king_ghidorah_rivals.animation.json`, `rival_scenes/*.json`, all
  by `tools/make_rival_scenes.py` (with `rival_first_contact.py` and the rest of `tools/rival_*.py`); `tools/make_double_breath.py`.
- **Changed:** `entity/GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `KingGhidorahEntity.java`, `Rivals.java`, `Config.java`,
  `encounter/EncounterCommands.java`, `client/StormClient.java`, `client/render/GodzillaModel.java`, `GodzillaMinusZeroModel.java`,
  `KingGhidorahModel.java`, `GodzillaRenderer.java`, `KingGhidorahRenderer.java`, `StormClouds.java`, the shaders `storm_cloud` and
  `storm_billow`, `godzilla_minus_zero.animation.json` (the double breath only).
- **Their light:** `particles/blaze.json`, `textures/particle/blaze.png` (new), `registry/ModParticles.java`, `client/ClientSetup.java`,
  `client/render/EnergyBeams.java` (changed).
- **Tests:** `gametest/RivalSceneGameTests.java`, `client/harness/RivalScenes.java`, CI's `rivals` job.

## Twentieth round (fairer fights with King Ghidorah)

- **Changed:** `entity/KingGhidorahEntity.java`, `KingGhidorahConquest.java`, `GodzillaEntity.java`, `GhidorahEntity.java`, `Rivals.java`,
  `AntiGravityFieldEntity.java`.
- **Tests:** `RivalFightGameTests.java`, `GhidorahGameTests.java`, `AntiGravityGameTests.java`.

## Nineteenth round (village after village, slower clouds, the pyramid calls the one there is)

- **Changed:** `entity/KingGhidorahEntity.java`, `KingGhidorahStormScript.java`, `KingGhidorahConquest.java`, `PlayerGhidorah.java`,
  `EmilyChaseController.java`, `storm/CopperPyramid.java`, `Storm.java`, `KingGhidorahStormController.java`,
  `client/TakaoEncounterEffects.java`, `Config.java`.
- **Tests:** `StormGameTests.java`, `RampageGameTests.java`, `client/harness/StormScenes.java`.

## Twenty-fourth round

- **New:** `entity/WayHome.java` (what sends a Godzilla back to the sea, the water he finds, and his going), `gametest/WayHomeGameTests.java`.
- **Changed:** `encounter/EncounterData.java` (whoever's away, saved with the world), `encounter/KaijuEncounterManager.java` (his going and coming
  back), `entity/GodzillaEntity.java`, `GodzillaMinusZeroEntity.java`, `Rivals.java`, `KingGhidorahEntity.java`, `GGhidorahEntity.java`,
  `GhidorahEntity.java`, `OdoIslandMonsterEntity.java`, `Peace.java`, `storm/CopperPyramid.java`, `Config.java`.

## Thirty-fifth round (Godzilla Minus One's breath out of the sea)

- **New:** `entity/SeaBreath.java` (its ticks, and how he holds himself in it: the server's and every client's), `client/SeaBreathEffects.java` (the
  water, the light in it, what's heard), its soft spray, foam and mist (`particles/sea_spray.json`, `sea_foam.json`, `sea_mist.json` and their
  textures, by `tools/make_sea_breath_water.py`), `sea_breath/motion.json` and the clip `animation.godzilla.sea_breath`, both by `tools/make_sea_breath.py`.
- **Changed:** `entity/GodzillaEntity.java`, `KaijuBody.java`, `KingGhidorahEntity.java`, `client/BreathPresence.java`,
  `client/TakaoEncounterEffects.java`, `client/render/GodzillaModel.java`, `GodzillaRenderer.java`.
- **Tests:** `gametest/SeaBreathGameTests.java`, `client/harness/SeaBreathScenes.java`, CI's `seabreath` and `seabreath-shaders` jobs.
