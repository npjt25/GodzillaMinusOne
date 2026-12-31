# The Odo Island Monster overhaul: development report

Only the Odo Island Monster was changed. His model, texture, size, health, attack damage, sounds, spawn egg, searchlight, burnt look and change into
Godzilla are as they were. So is his chasing speed: he chases players a fifth slower than he goes for searchlights.

## What's new

| | |
|---|---|
| **States** | Calm, suspicious, investigating, stalking, aggressive, frenzied, searching, retreating. Each has its own posture. |
| **Sight** | How far he makes someone out depends on light, crouching, sprinting, how far off to one side they are, and how much of them shows. Behind him: not at all. |
| **Hearing** | Steps (a crouching player's only from 3 blocks), sprinting, doors, chests, blocks broken and placed, splashes, shots, guns, engines, explosions. Each has its own range. Walls muffle those further off. He only knows roughly where. |
| **Memory** | Out of his sight, he goes by where he last saw or heard you and which way you were going, then searches for 15 to 30 seconds. |
| **Stalking** | Sometimes he creeps up on someone who hasn't seen him, stopping now and then, for 3 to 12 seconds. |
| **Searchlight** | He whips round to it, rears up roaring, then charges it (2 seconds in all). If its operator leaves or it goes out, he still smashes it, idles 5 seconds looking about where it was, then looks for the player. |
| **Grab and throw** | One bite in ten where he can, at most every 30 seconds: up in his jaws, shaken, thrown about 9 blocks. Always lets go; never enough to kill by itself. |
| **Movement** | About a second to reach a run, about 0.8 to stop. He slows for sharp turns and can overrun a player who dodges, but never villagers, golems or vehicles. |
| **Body** | His head turns first; neck, body and tail follow, each a little later. Breathing, blinking, sniffing, tilting his head, scratching at the ground, claws, tail. |
| **Surroundings** | Dust, leaves and splashes at his feet, the ground shaking near him, villagers running indoors. |
| **Settings** | 25, in a section of their own (`odo_island_monster`) and on two pages of the settings screen. All listed in [CONFIGURATION.md](CONFIGURATION.md). |

## What was wrong, and why

| What you'd see | Cause | Now |
|---|---|---|
| Bites hurt people his jaws never touched | Damage went to anyone in a circle in front of him | His jaws are followed through the bite; they hurt whoever they shut on, once |
| Bites went through walls | Nothing looked for a wall | A solid block between his jaws and his victim stops it |
| His stomp hurt the wrong spot | It was centred beside the foot that stays down | Centred on the foot that comes down |
| In a frenzy, moves cut each other short | The wait between attacks was shorter than the animations | Each finishes first; bites play 1.5 and stomps 1.75 times as fast in a frenzy |
| An attack after a roar didn't show | The roar's animation outlasted the time he was held roaring | The roar gives way to the attack |
| His feet slid, and jumped as he sped up | Leg speed was changed mid-stride by a multiplier | His stride follows the ground he covers |
| He turned like a turntable | His body turned with no steps | He steps round as he turns |
| Two worked searchlights kept him roaring | Each new beam began his roar again | A second light doesn't start him over |
| He always knew where you were | He was given your exact position, seen or not | Only where he last saw or heard you |
| Extra work on the server | Two separate searches for blocks to break in the same tick | One pass, and each monster looks round on its own tick |

Found and fixed while testing this version: a late position packet made him flicker between standing and running, and attack animations drifted
from the server's timing because they were read off the world clock. His thigh flipped sideways for a moment as his foot landed at a run, and there was a
spot between his jaws and his foot where he'd stand without attacking; now he walks on until his foot reaches.

## Tests

Three kinds, and they aren't the same thing:

- **Game tests** run the real mod on a Minecraft server with nobody watching.
- **In-game pictures** run the real client with software rendering, check numbers every frame, and take screenshots, which were looked at.
- **Not tested** was written and compiled, and needs you to try it.

Results, on the build you were sent: it compiled, all 357 game tests passed, and the 33 in-game checks of him passed. In a crowd of six, he cost the
server about 0.4 ms a tick each.

| Asked for | How it was checked |
|---|---|
| Jaws hurt what they overlap; misses; no damage through walls | Game tests |
| Player can dodge; each move hurts once; no interruptions in a frenzy | Game tests |
| Stomp comes from the foot; knockback falls off | Game test |
| Grab always lets go | Game test (one full grab and throw), pictures |
| Getting to a run, turning, stopping | Game test, pictures |
| Crouching, being behind him, hiding behind a wall, escaping | Game test |
| Hears a noise, stares, goes to look; a noise too far off | Game test |
| Light on, off, operator gone; light on a building | Game tests |
| Six at once, each tearing through a house | Game test, timed |
| Bites, sweep, stomp, grab, start at the light, striding roar, running, looking about; no joint jumping | Pictures and a check of every joint each frame |
| Bomb, burnt, rising as Godzilla, spawn cry, searchlight, breaking walls, calming after a kill, fleeing | The game tests there already were |
| Other monsters, vehicles, Remorph, shaders, Physics Mod | The game tests and client runs there already were |

**Not tested, only written and compiled:**

- Blinking, sniffing, scratching and the other habits as you'd see them, and his postures by mood.
- Stalking a real player; choosing between several players; two players distracting him.
- Hearing guns, engines and explosions from the real things. (The test tells him of a noise directly.)
- Sprinting in the dark, and hiding inside a building he then searches.
- Two searchlights worked at once by real players.
- Large villages, dense forests, a server running slowly, chunks unloading and reloading, long pursuits, memory over hours.
- Two or more people on one server.
- How the footstep effects and shaking feel, and how often he should miss.

## Known limits

- He goes in straight lines, through what's in his way or round what he can't break. He doesn't plan a route.
- He forgets what he was investigating or searching for when the world is saved and loaded. His rage, frenzy, burns and fleeing are kept.
- Only players can hide from him. He always knows where the villagers, golems and vehicles he's after are.
- While he shakes someone, they're a tick behind his jaws, so they can sit at the tip of his snout for a moment.

## Try these yourself

1. Night, survival, on foot: crouch behind a wall 20 blocks from him, then sprint in the open.
2. Break a block or fire a gun out of his sight, and see if he comes to look.
3. Work a searchlight on him, leave it as he comes, and watch him afterwards.
4. Dodge sideways as he charges.
5. Let him bite you until he grabs you (set `odoGrabChance` to 1.0 to be sure of it).
6. With a friend on a server: one distracts him while the other hides.

## Files

**Java, new** (`src/main/java/com/npjt25/godzillaminusone/`): `entity/OdoAttacks`, `OdoChecks`, `OdoMind`, `OdoMove`, `OdoMoveControl`, `OdoPose`,
`OdoSenses`; `gametest/OdoGameTests`; `client/harness/OdoScenes`.

**Java, changed:** `entity/OdoIslandMonsterEntity`, `entity/ModelPoses` (reads a bone's resting turn), `client/render/OdoIslandMonsterModel`,
`client/render/OdoIslandMonsterRenderer`, `client/particle/Fx` (his footstep effects), `client/PlayerOdoControls`, `client/ModConfigScreen`,
`client/harness/ShotsHarness`, `gametest/ModGameTests`, `Config`.

**Animation:** `animations/entity/odo_island_monster.animation.json`. Changed: `walk`, `run`, `bite`, `bite2`, `roar_stride`. New: `grab`,
`light_reaction`. Untouched: `idle`, `idle_angry`, `stomp`, `roar`, `burnt`. All made by `tools/make_odo_moves.py`.

**Other:** `lang/en_us.json`, `.github/workflows/build.yml` (the `odo` picture job), `README.md`, `CHANGELOG.md`, `CONFIGURATION.md`.
