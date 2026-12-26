# King Ghidorah's storm

He comes down out of a storm, and (unless you turn that off) it stays over him, goes where he goes, and carries him from
village to village. The clouds are the owner's *Stormfront IV* page done in Minecraft's own rendering: the same three layers of
boxes, the same turning, the same way of coming and going, without its tornado or its rain. Over those boxes, which aren't seen any
more, are the soft billows of the owner's *Ashfront* page.

## His entrance (38 seconds)

Spawn him (his egg, `/summon`, or `/godzilla ghidorah entrance`).

| Seconds | What happens |
|---|---|
| 0–15 | The storm fades in over whoever spawned him, all of it at once and at its full size. He can't be seen, and does nothing. |
| 15–22 | It hangs there. |
| 22–27 | He comes down through it, wings spread. |
| 27–30 | He brakes with one great wingbeat, legs forward. |
| 30 | He lands, 40 to 70 blocks from you, facing you: dust, a shockwave along the ground, debris; it knocks you back within 30 blocks. |
| 30–33 | He gets up slowly. |
| 33–38 | All three heads roar. Lightning strikes twice behind him, twice beside his wings, and twice about him. |
| 38 | He's in his battle stance, and himself. |

Nothing hurts him till then. It happens once for each King Ghidorah, not when the world's loaded again; saved half way through,
it goes on from there. One who rises from Ghidorah doesn't have it (his transformation is as it was): he stands, roars, and then a storm gathers over him
afterwards (`stormAfterGhidorahTransformation`).

`enableKingGhidorahStormEntrance` off, or under a roof of rock (the Nether): he rises out of the ground, as he used to.

## Calling him down with copper

Build a pyramid of copper as a beacon's is, and put a **lightning rod** on top where the beacon would go. **Twenty seconds** after it's
finished the storm begins to gather over it, and he lands **70 blocks** away.

- Its lowest square is **five or more blocks wide** (6 by 6, 4 by 4, 2 by 2; or 7, 5, 3), solid, with at least one narrower square on it.
- A single block or two between the squares and the rod are fine.
- Any copper will do: blocks or cut copper, however weathered, waxed or not.
- Break it within the twenty seconds and he doesn't come. 
- **If there's a King Ghidorah in the world already, he's the one who comes**, from wherever he is, inside his storm; there's never a second.
  He finishes with Godzilla first, if he's fighting him. (With `enablePersistentKingGhidorahStorm` off, one who's far from every player isn't
  known of, and a new one's called.)
- `enableCopperPyramidSummoning`, `copperPyramidDelay`, `copperPyramidDistance` in the common config.

## Its clouds

Thousands of soft, round puffs of smoke, each at its own place, size (8 to 80 blocks), turn, shade and speed, the same for everybody. They're
drawn in one go from the graphics card's memory; they aren't particles. Nearly black underneath, charcoal and blue-grey above, with gold
light moving about inside. Its bolts are Minecraft's own lightning's shape, in yellow.

In `godzillaminusone-client.toml`, or on the settings screen (**King Ghidorah's Storm… → Clouds, Messages, Rain…**):

| Setting | As it comes | |
|---|---|---|
| `enableVolumetricStormBillows` | on | Off: the plain boxes. |
| `stormBillowQuality` | `HIGH` | `LOW`, `MEDIUM`, `HIGH`, `ULTRA`: how many there are. Lower it first if it's slow. |
| `stormBillowDensity`, `stormBillowMovementSpeed`, `stormBillowDarkness` | 1.0 | How close together, how fast they roll, how dark. |
| `enableInternalCloudIllumination` | on | The gold light inside. |

## Whether it stays

`enablePersistentKingGhidorahStorm` (on), in the config, on the settings screen (**Pursuit & Encounters… → King Ghidorah's
Storm…**), or with `/godzilla ghidorah storm persistent true|false`. It takes effect at once, whatever he's doing.

- **On:** the storm stays over him till he's gone. Lightning strikes under it, two bolts every 3 to 20 seconds. It never hurts him,
  and starts no fires unless you set it to.
- **Off:** his entrance is the same, then the storm fades away over 25 seconds, and he flies between villages in plain sight.

It fades away over 25 seconds when he dies or is removed, too. Your world's own weather and time are left alone: the darkness is
only on the screen of whoever's under it.

## Village to village

With nobody to fight for 10 to 20 seconds, he looks for the nearest village he hasn't destroyed (`villageSearchRadius`, 2000 blocks).

1. He turns to it, crouches, takes off and climbs into the clouds (13 seconds).
2. The storm carries him there at 25 blocks a second, gathering speed and slowing down over 4 seconds. Hurt him, or bring Godzilla
   near, and he comes down to fight.
3. It stops over the village. Two bolts strike beside it, and after 5 seconds he comes down.
4. He destroys it: his blue beams first, then on foot. **A player he sees within 96 blocks comes before the buildings**, then the villagers.
   Godzilla Minus Zero within 160 blocks comes before everybody. Now and then he takes to the air
   over it, circles it, and sweeps in over it twice with his golden beams (`villageAerialPasses`).
5. Once 90% of its buildings are down and nobody's left, or after 10 minutes, he waits, and goes on to the next.

He's only ever hidden in the clouds on his way to a village and in his entrance. Fighting, flying and destroying a village, he stays
below them.

## How high it hangs

There was no setting for how high he may fly, so there's a new one: `kingGhidorahMaxFlightHeight`, 150 blocks above the ground.
The storm's underside is at the same height. It's as high as the **top of him** goes, wings and heads included, so lowering it keeps
him nearer the ground as well as bringing the clouds down.

## Under it, and with a shader pack

- **How far it reaches:** all of it within 200 blocks of its middle, 85% at 300, half at 400, a fifth at 500, nothing at 600 and beyond
  (`stormFullIntensityRadius`, `stormAtmosphereRadius`). It comes and goes with the storm. It's only on your own screen: the world's time and
  weather are left alone.
- **Under it** it's darker and windy, the horizon's the storm's grey, and Minecraft's own white clouds fade away as it gathers. From
  outside, the storm's seen whole, with the ordinary sky round it.
- **No rain falls** (`enableStormRain` turns some on).
- **No shaders are needed.** Without them the game's own sky, fog and light do it.
- **With the storm version of the Solas G1 pack** (`Solas_G1_Ghidorah_Storm.zip`, sent to the owner; it isn't in this repository, as it's
  somebody else's shader pack) and Oculus, the pack does it: a dark grey sky, 70% less direct sunlight, the sun 90% hidden, thicker haze, a
  low cover of its own clouds outside the storm, and gold light from the lightning on the clouds, the land and him. Away from a storm it
  looks as the original does. How much of each is in the client settings (`king_ghidorah_storm_atmosphere`).
- **Any other pack** draws the sky, the fog and the ground's light its own way, and the storm fades into the pack's fog.
- **For makers of shader packs**, any program can ask for these (all of them 0 without a storm, or without the mod): `float
  ghidorahStormActive, ghidorahStormIntensity, ghidorahStormOpacity, ghidorahStormRadius, ghidorahLightningIntensity, ghidorahStormSky,
  ghidorahStormSunlight, ghidorahStormSun, ghidorahStormFog, ghidorahStormSaturation, ghidorahStormClouds`, and `vec3 ghidorahStormCenter` (from
  the camera).
- **Flashes too much?** `enableReducedLightningFlashes`, or `disableFlashingEffects` for none.

## Filming it

All for operators; each is about the nearest King Ghidorah within 512 blocks.

| Command | |
|---|---|
| `/godzilla ghidorah entrance` | His entrance, over where you stand: the nearest King Ghidorah's, or a new one's. |
| `/godzilla ghidorah replay` | The same from the very start, as often as you like, even half way through one. |
| `/godzilla ghidorah storm start` / `stop` | A storm over him at once, or gone at once. |
| `/godzilla ghidorah storm fadein` / `fadeout` | The same, over 25 seconds. |
| `/godzilla ghidorah storm persistent true\|false` | Whether it stays after his entrance (saved in the config). |
| `/godzilla ghidorah lightning` | Two bolts, now. |
| `/godzilla ghidorah village search` | Tells you the nearest village he hasn't destroyed. |
| `/godzilla ghidorah village travel` | He leaves for it, in his storm if he travels in it. |
| `/godzilla ghidorah village attack` | He goes for it now, in plain sight. |
| `/godzilla ghidorah village raid` | Destroying a village: up over it with his golden beams, now. |
| `/godzilla ghidorah phase <phase>` | Straight to a part of it: `storm_forming`, `storm_hold`, `cloud_descent`, `landing_preparation`, `landing_impact`, `landing_recovery`, `entrance_roar`, `battle_stance`, `active`, `village_departure`, `storm_ascent`, `storm_travel`, `visible_village_travel`, `village_arrival`, `village_descent`, `village_destruction`, `emergency_descent`, `storm_dissipating`. The village ones put him, and the storm, at the village. |
| `/godzilla ghidorah debug` | A readout in the corner of your screen: phase, storm, flight, where, how big, how solid, how high, speeds, where to and how far, the next lightning, his animation, whether it stays. The same again: off. |

**Gathering:** each of its clouds drifts in from 70 to 180 blocks further out, round and in, haze at first and thickening as it comes, one after another over
`stormFadeInSeconds` (25); the whole fades in over the first two thirds. Going (he's dead, or it isn't to stay), the same backwards.

**Following him**, it drifts along behind, slowly catching up, and settles over him again once he stops.

**At a village** his blue beams come first; then its villagers. Once it has none left he goes on to another, and never back to one he's done with
(`rememberDestroyedVillages`).

**His landing** leaves a crater (`landingCrater`, on; `landingCraterRadius`, 14 blocks), where he may break blocks at all.

## Sounds to supply

These have no sound of their own yet; another stands in. Put an `.ogg` in `assets/godzillaminusone/sounds/` and name it in
`sounds.json` under the event.

| Event | For | Stands in |
|---|---|---|
| `king_ghidorah.cloud_burst` | He breaks out of the clouds | The Ender Dragon's wingbeat, slowed |
| `king_ghidorah.storm_thunder` | Thunder | Minecraft's |
| `king_ghidorah.storm_strike` | A bolt strikes nearby | Minecraft's |
| `king_ghidorah.storm_wind` | The wind under it (loops) | The Emily's wind |
| `king_ghidorah.storm_ambience` | Its low rumble (loops) | King Ghidorah's rumble |

His roar, wingbeats and take-off are his own sounds.
