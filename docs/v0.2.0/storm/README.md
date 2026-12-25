# King Ghidorah's storm

He comes down out of a storm, and (unless you turn that off) it stays over him, goes where he goes, and carries him from
village to village. The clouds are the owner's *Stormfront IV* page done in Minecraft's own rendering: the same three layers of
boxes, the same turning, the same way of coming and going, dark as the owner's screenshot, without its tornado or its rain.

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
it goes on from there. One who rises from Ghidorah doesn't have it (his transformation is as it was), but a storm gathers over him
afterwards (`stormAfterGhidorahTransformation`).

`enableKingGhidorahStormEntrance` off, or under a roof of rock (the Nether): he rises out of the ground, as he used to.

## Whether it stays

`enablePersistentKingGhidorahStorm` (on), in the config, on the settings screen (**Pursuit & Encounters… → King Ghidorah's
Storm…**), or with `/godzilla ghidorah storm persistent true|false`. It takes effect at once, whatever he's doing.

- **On:** the storm stays over him till he's gone. Lightning strikes under it, two bolts every 3 to 20 seconds. It never hurts him,
  and starts no fires unless you set it to.
- **Off:** his entrance is the same, then the storm fades away over 15 seconds, and he flies between villages in plain sight.

It fades away over 15 seconds when he dies or is removed, too. Your world's own weather and time are left alone: the darkness is
only on the screen of whoever's under it.

## Village to village

With nobody to fight for 10 to 20 seconds, he looks for the nearest village he hasn't destroyed (`villageSearchRadius`, 2000 blocks).

1. He turns to it, crouches, takes off and climbs into the clouds (13 seconds).
2. The storm carries him there at 25 blocks a second, gathering speed and slowing down over 4 seconds. Hurt him, or bring Godzilla
   near, and he comes down to fight.
3. It stops over the village. Two bolts strike beside it, and after 5 seconds he comes down.
4. He destroys it: his blue beams first, then on foot. He goes for its villagers and iron golems. Now and then he takes to the air
   over it, circles it, and sweeps in over it twice with his golden beams (`villageAerialPasses`).
5. Once 90% of its buildings are down and nobody's left, or after 10 minutes, he waits, and goes on to the next.

He's only ever hidden in the clouds on his way to a village and in his entrance. Fighting, flying and destroying a village, he stays
below them.

## How high it hangs

There was no setting for how high he may fly, so there's a new one: `kingGhidorahMaxFlightHeight`, 150 blocks above the ground.
The storm's underside is at the same height. It's as high as the **top of him** goes, wings and heads included, so lowering it keeps
him nearer the ground as well as bringing the clouds down.

## Under it, and with a shader pack

- **Under it** it's darker, a little foggier and windy, and Minecraft's own white clouds aren't drawn. From outside, the storm's seen
  whole, with the ordinary sky round it.
- **No rain falls** (`enableStormRain` turns some on).
- **No shaders are needed.** With a shader pack on (Iris / Oculus), the pack draws the sky, the fog and its own clouds its own way. Most
  only go dark for rain, so under the storm the pack's told it's overcast, and no rain's drawn. The storm's clouds then fade into the
  pack's own fog sooner. Tried with Complementary Reimagined only.

## Filming it

All for operators; each is about the nearest King Ghidorah within 512 blocks.

| Command | |
|---|---|
| `/godzilla ghidorah entrance` | His entrance, over where you stand: the nearest King Ghidorah's, or a new one's. |
| `/godzilla ghidorah replay` | The same from the very start, as often as you like, even half way through one. |
| `/godzilla ghidorah storm start` / `stop` | A storm over him at once, or gone at once. |
| `/godzilla ghidorah storm fadein` / `fadeout` | The same, over 15 seconds. |
| `/godzilla ghidorah storm persistent true\|false` | Whether it stays after his entrance (saved in the config). |
| `/godzilla ghidorah lightning` | Two bolts, now. |
| `/godzilla ghidorah village search` | Tells you the nearest village he hasn't destroyed. |
| `/godzilla ghidorah village travel` | He leaves for it, in his storm if he travels in it. |
| `/godzilla ghidorah village attack` | He goes for it now, in plain sight. |
| `/godzilla ghidorah village raid` | Destroying a village: up over it with his golden beams, now. |
| `/godzilla ghidorah phase <phase>` | Straight to a part of it: `storm_forming`, `storm_hold`, `cloud_descent`, `landing_preparation`, `landing_impact`, `landing_recovery`, `entrance_roar`, `battle_stance`, `active`, `village_departure`, `storm_ascent`, `storm_travel`, `visible_village_travel`, `village_arrival`, `village_descent`, `village_destruction`, `emergency_descent`, `storm_dissipating`. The village ones put him, and the storm, at the village. |
| `/godzilla ghidorah debug` | A readout in the corner of your screen: phase, storm, flight, where, how big, how solid, how high, speeds, where to and how far, the next lightning, his animation, whether it stays. The same again: off. |

## Sounds to supply

These have no sound of their own yet; another stands in. Put an `.ogg` in `assets/godzillaminusone/sounds/` and name it in
`sounds.json` under the event.

| Event | For | Stands in |
|---|---|---|
| `king_ghidorah.cloud_burst` | He breaks out of the clouds | The Ender Dragon's wingbeat, slowed |
| `king_ghidorah.heavy_landing` | He lands | Godzilla's stomp |
| `king_ghidorah.storm_thunder` | Thunder | Minecraft's |
| `king_ghidorah.storm_strike` | A bolt strikes nearby | Minecraft's |
| `king_ghidorah.storm_wind` | The wind under it (loops) | The Emily's wind |
| `king_ghidorah.storm_ambience` | Its low rumble (loops) | King Ghidorah's rumble |

His roar, wingbeats and take-off are his own sounds.
