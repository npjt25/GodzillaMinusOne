# G-Ghidorah

King Ghidorah mutated by Godzilla Minus Zero's atomic energy: a second-phase boss. The design follows the three
concept sheets supplied by the owner (G-Ghidorah by @the.creature.keeper): the grounded pose, the King Ghidorah /
G-Ghidorah comparison, and the faces of Ghidorah, King Ghidorah and G-Ghidorah.

## How it's built

`tools/make_g_ghidorah.py` builds one model holding both of them (the "union"):

- **King Ghidorah's own model**, under his own bone names (`tools/make_ghidorah.py`), so every animation of his plays
  on it.
- **Moved off it, onto bones of their own (King Ghidorah's alone):**
  - `kghead_*`, `kgjaw_*`: his heads and jaws, horns and crowns;
  - `back_spikes`: his back spikes;
  - `kgd_*`: the dark spikes along his hips and tails;
  - `kgtip_*`: his tails' barbed maces.
- **G-Ghidorah's alone, each on bones of its own:**
  - `ghead_*`, `gjaw_*`: his heads;
  - `gplate_*`: his plates, one bone each (31 of them);
  - `gneck_*`: his neck armour;
  - `gleg_*`: his heavier legs;
  - `gtip_*`: his serrated tail tips.

Both palettes are painted on the same texture layout:

- `king_ghidorah_g_transformation.png`: every cube in King Ghidorah's golds;
- `g_ghidorah.png`: every cube in G-Ghidorah's charcoals.

G-Ghidorah himself (`g_ghidorah.geo.json`) is the union without King Ghidorah's parts. The bones are kept, empty. His
cubes are on the same layout, so at the end of the transformation he looks exactly as he does after it.

| | Bones | Cubes |
|---|---|---|
| King Ghidorah | 138 | 2,909 |
| G-Ghidorah | 221 (67 his own, 17 that hold only King Ghidorah's parts, empty on him) | 3,208 |
| The union (the transformation only) | 221 | 4,826 |

The texture sheet is 1024 x 1024, with 1,023 rows used.

## Files

| File | What |
|---|---|
| `geo/entity/g_ghidorah.geo.json` | his model |
| `geo/entity/king_ghidorah_g_transformation.geo.json` | the union, drawn through the transformation |
| `textures/entity/g_ghidorah.png` | his skin (also the transformation's second skin) |
| `textures/entity/king_ghidorah_g_transformation.png` | the union in King Ghidorah's gold |
| `textures/entity/g_ghidorah_glow.png` | his plates and eyes, atomic cyan (emissive) |
| `textures/entity/g_ghidorah_cracks.png` | his death's cracks of light (emissive) |
| `animations/entity/g_ghidorah.animation.json` | King Ghidorah's clips, plus `animation.g_ghidorah.atomic_charge` (8 s), `atomic_clash_charge` (15.1 s, answering Minus Zero: his jaws part as he breathes in), `atomic_fire`, `atomic_fire_unstable` (10 s, held), `atomic_recovery` (4 s), `atomic_death` (8 s) |
| `animations/entity/king_ghidorah_g_transformation.animation.json` | `animation.king_ghidorah.transform_g_ghidorah` (20 s) |
| `data/godzillaminusone/loot_tables/entities/g_ghidorah.json` | his loot (a nether star) |
| `entity/GGhidorahEntity.java` | G-Ghidorah |
| `entity/KingGhidorahEntity.java` | the transformation (threshold, descent, 400 ticks, handoff, saving) |
| `entity/GodzillaEntity.java` | Minus Zero's breath started with G-Ghidorah's, and both his beams kept on G-Ghidorah's chest as he's driven back |
| `client/render/GGhidorahModel.java`, `GGhidorahRenderer.java` | his model (heads turned with their beams' recoil) and renderer (plates, eyes, beams, cracks) |
| `client/render/GTransformModel.java`, `GTransformRenderer.java` | the transformation, posed by the server's clock; the greying, part by part; the plates' glow |
| `entity/PlayerGhidorah.java`, `client/PlayerGhidorahControls.java`, `network/GhidorahBreathPacket.java` | playing as him: his triple atomic breath |
| `gametest/GGhidorahGameTests.java` | his game tests |
| `client/harness/GGhidorahScenes.java` | his in-game screenshots (CI's client job) |

## Renders (offline)

Rendered by `tools/render_preview.py`, the same renderer as the other docs, not the game. In the game his glow is
emissive and the transformation's greying spreads part by part (`GTransformRenderer.greyed`). Offline:

- the glow is added on top (01-13);
- the greying in the transformation renders is one blend over all of him (18-24): 0 at 0 s, 0.55 at 5 s, then whole.

| | |
|---|---|
| 01-04 | front, side, rear (plates black at rest), three-quarters |
| 05-06 | his three heads from the front; the middle one in profile |
| 07-08 | his dorsal plates; lit |
| 09 | his atomic charge at 7 s, plates lit |
| 10 | firing (unstable), lit |
| 11 | recovery |
| 12 | his death at 5 s, lit |
| 13 | King Ghidorah's roar on him |
| 14-16 | King Ghidorah and G-Ghidorah, front, side, heads |
| 17 | Godzilla Minus Zero and G-Ghidorah, side |
| 18-22 | the transformation at 0, 5, 10, 15 and 20 s |
| 23 | the plates erupting (9 s) |
| 24 | a face mid-mutation (13.6 s) |

**In the game** (the transformation: CI run 50953279692, commit `b0fbf51`; the views: run 50987311613,
commit `b236ee0`; the breath: run 51087856011, commit `2329d8e`):

![His transformation, in the game](25_in_game_transformation.webp)

![His triple atomic breath, and last Godzilla Minus Zero's own beam killing him, in the game](26_in_game_breath.webp)

![At rest, his plates black: his back, his faces and heads, in the game](27_in_game_views.webp)

His clash with Minus Zero, and his death (run 51261731768, commit `16071d8`):

![The breath clash, in the game: both breathe in; the first beam strikes, his own thrown up into the sky; the second drives him back, the ground ripped open under him; he blows apart](29_in_game_clash.webp)

Charging, his mouths wide with blue light in them; and blasted, his heads thrown up (left without shaders, right with):

![His three open mouths blazing blue as he charges; his heads and beams thrown up into the sky as Minus Zero's beam strikes him](30_in_game_mouths_and_heads.webp)

The head Godzilla cut off, growing back through his transformation (seconds into it):

![A stump on the left, gold turning dark; a small head of G-Ghidorah's kind forming on it, and growing till it's the size of the others](31_in_game_head_growing_back.webp)

The in-game screenshots (`g_ghidorah_*`) are taken by CI's client job (`client/harness/GGhidorahScenes.java`):

- King Ghidorah before;
- the transformation at 0.3, 5, 10, 15 and 19.6 s;
- G-Ghidorah taking over;
- charging, and firing (front and side);
- his front, side, back and heads;
- his clash with Minus Zero: breathing in, driven back by the first beam, then by the second;
- after he's blown apart.

## Testing it in a game

1. `/summon godzillaminusone:king_ghidorah ~ ~ ~20` (or his egg), and wait for him to rise.
2. Bring him to a quarter of his health. With `onlyHurtByNavalMines` on (the default), use naval mines, tank shells,
   or Godzilla Minus Zero. Quickest is
   `/damage @e[type=godzillaminusone:king_ghidorah,limit=1] 1000000 godzillaminusone:tank_shell`: a killing blow, which
   he's held through. `/kill` still kills him outright, with no transformation.
3. Watch the 20 seconds: greying, plates erupting, faces changing. G-Ghidorah takes over and charges his triple
   atomic breath at once.
4. With Godzilla Minus Zero there, King Ghidorah flies 60 blocks back from him first, facing him, lands, and transforms
   there. Minus Zero roars after him and waits. The moment it's done their clash begins. (To see it alone,
   `/summon godzillaminusone:godzilla_minus_zero` facing him.) Both charge; Minus Zero breathes in first. G-Ghidorah
   breathes in after him, his jaws wide open and glowing blue, and fires an instant before Minus Zero's beam lands. It's
   too late: he's driven back at 10 blocks a second, his heads thrown up with his beams torn into the sky, and the ground
   ripped open behind him. Minus Zero's second beam drives him at 30, and he blows apart.
5. His egg (in the mod's creative tab) and `/summon godzillaminusone:g_ghidorah` give him finished.

Settings to try: `gGhidorahUnstableBreath false` (steady beams), `gGhidorahAtomicBlastRadiusMultiplier` (0 for no
blasts), `gGhidorahCinematicDeath false`, `gGhidorahTransformationDurationTicks`, `gGhidorahFlyBackDistance` (0:
King Ghidorah transforms where he stands), `gGhidorahPushBackSpeed`, `gGhidorahSecondPushBackSpeed`, `gGhidorahPushBackRipsTerrain`.

## Playing as him (Walkers / ReMorphed)

Take his shape and King Ghidorah's keys are yours but his two kinds of beams': J bite, H stomp, Z tails, K roar,
double-tap Jump to fly. **N** (or `/kingghidorah breath`) is his triple atomic breath. You stand rooted on the ground
through its charge, its three beams where you're looking (each thrown about by its recoil) and his recovery. Then it
recharges. The server works out where each beam ends and sends it to every client each tick, so they're drawn where
they burn. His name and the breath's recharge are on the moves list in the corner of the screen.

## Limitations, and what isn't verified

- **The look in the game:** checked in CI's screenshots, still pictures from a software-rendered client: the
  transformation at five moments, the breath, the views and the death. Nobody has watched it move, or fought him.
- **His mouths:**
  - The server takes the beams' origins from King Ghidorah's fixed mouth points (his gravity-beam pose), not from the
    animated mouths.
  - Each beam is drawn from where its mouth really is in the animation, to where the server has it end. Near his heads
    the two can differ by a block or so.
- **Recoil on screen:** each head is turned towards its beam's end by its own procedural aim (GGhidorahModel). In
  the screenshots all three beams leave their mouths; that was only checked by eye, at two moments.
- **How he dies:** a blast of Minus Zero's, rather than a beam, can still be what kills him if he's nearly dead. That starts
  the same death, driven back for 8 seconds, with no beam on him unless one's out.
- **Retreat:** King Ghidorah's retreat at low health (`retreatHealthPercent`, 20) comes after his transformation
  (25%), so with it on he never retreats. G-Ghidorah, who starts with a quarter of his health, never does either.
- **Cost:** his three blasts are three atomic blasts at once (each 0.70 of Minus One's: three mushroom clouds), plus his
  death's. Lower `gGhidorahAtomicBlastRadiusMultiplier` on slower machines.
