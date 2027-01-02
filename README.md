# Godzilla Minus One — Forge 1.20.1

A Minecraft Java Edition (Forge 1.20.1, GeckoLib 4) port of the Bedrock add-on
**"Godzilla Minus One" V3 by GojiDraw**. Godzilla is the add-on's own model, textures and animations, exactly
(scaled up evenly to stand 10 blocks taller), and so are the Shinden, naval mine, sounds and effects. The atomic
blast follows the **Ginza blast in the film**, from the flash to the mushroom cloud breaking up, built from **Alex's
Caves'** mushroom cloud textures. The mod also adds the **Odo Island Monster** (Godzilla's smaller, dinosaur-like
form from the start of the film): Monster122's
**Godzillasaurus** from the "G-1" Bedrock add-on, with its own model and animations. There are also the **Shinsei
Maru**, the film's little minesweeper with its stern machine gun and a hold of naval mines, a **searchlight**, a
**nuclear bomb**, a **remote detonator** for the naval mines, and posed **Godzilla statues** for screenshots and
thumbnails. With **Walkers** or **ReMorphed** installed, you can **play as Godzilla**.

**New in 0.2.0, The Pursuit & Combat Overhaul Update:** combat moves from the Godzilla -0.0 add-on, the atomic
breath's trench, natural encounters, the air-raid siren, the advanced radar, Ghidorah's meteor, both Ghidorahs
redesigned, and **G-Ghidorah**, King Ghidorah's mutation. See [docs/v0.2.0](docs/v0.2.0/README.md) and its [changelog](docs/v0.2.0/CHANGELOG.md).

![Godzilla: front, side, three-quarter and charged](docs/godzilla_preview.png)

*GojiDraw's Godzilla from the front, side and three-quarters, and charged (his plates up and glowing icy cyan).
Offline renders on a one-block grid (darker lines every 10 blocks); the small blue box is a player, 1.8 blocks
tall.*

![GojiDraw's scale and the mod's](docs/godzilla_scale.png)

*The add-on draws him 6.1x (35.4 blocks tall, 59.3 long); the mod 7.83x, evenly (45.5 tall, 76.1 long).*

![The Odo Island Monster](docs/odo_preview.png)

*The Odo Island Monster (Monster122's Godzillasaurus, his hide turned grey and brown): front, side and
three-quarters, walking, roaring, and burnt to a crisp by a nuclear bomb. Same grid and player as above.*

![The Shinsei Maru](docs/shinsei_maru_preview.png)

*The Shinsei Maru, after the film: broadside at the waterline from starboard (her bow to the right) and from port
(her bow to the left), from her starboard quarter and from overhead. A dark, weather-beaten wooden hull with a high
raked bow, a rust-red drum on her open foredeck, a narrow wheelhouse with a railed roof platform, a thin mast and a
separate sooty exhaust pipe, the Type 93 machine gun on a raised platform aft, the naval mines she carries low on her
stern, and a curved lifting arm on her quarter. Offline renders (`tools/preview_boat.py`).*

![Searchlight and nuclear bomb](docs/props_preview.png)

![Godzilla statues](docs/poses_preview.png)

*The thumbnail statues as you see them standing in front of each (they turn to face you): charging roar (its tail
plates aglow), tail whip, roar to the sky, the 70th anniversary poster (mouth and every plate aglow) and the tail
hook. Offline renders (tools/preview_poses.py) on a one-block grid with a player.*

![The atomic blast, from a player's eye](docs/blast_sequence.png)

*The atomic blast at the default settings, seen from 440 blocks away: the flash whiting out the view (0.15 s); the
fireball, with the ring of mist racing out through the air (1 s) and the dust wave rolling out over the ground (3 s);
the column rising under it as it spreads into the cap, glowing only low down (8 and 15 s); the full-grown cloud,
its fire out (30 and 60 s); breaking up, the cap broadening and thinning from its edges (120 and 150 s); the last
scattered smoke and ground haze (175 s).*

![The atomic blast from five viewpoints](docs/cloud_preview.png)

*The same at 0.15, 2, 8, 20, 60, 135 and 172 s, from the side at eye level 760 blocks off, a player's eye 440 off,
three-quarters from 260 up, from below near ground zero and from 620 up. Both are offline renders of the same cloud
(tools/preview_blast.py, not game captures), over 20-block squares; the red post is Godzilla's height (45 blocks),
the blue one a player.*

## Requirements

- Minecraft 1.20.1 with Forge 47.x
- [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) 4.x for 1.20.1 (4.8.4 tested against)
- Optional: [AttributeFix](https://www.curseforge.com/minecraft/mc-mods/attributefix), only if you raise
  Godzilla's max health above 1024 in the config
- Optional: [Walkers](https://www.curseforge.com/minecraft/mc-mods/woodwalkers) (5.8.x, with its library
  CraftedCore) and, if you like, [ReMorphed](https://www.curseforge.com/minecraft/mc-mods/remorphed) (4.2.x), to
  play as Godzilla (see **Playing as Godzilla**). Neither is needed otherwise.

## What's in it

| Add-on content | In this mod |
| --- | --- |
| `goji:gojira` (+ dead / spawn stages) | **Godzilla** (`godzillaminusone:godzilla`), one entity with emerge → roar → active → collapse → dead → regenerate phases |
| `goji:kyushu_j7w1` | **Kyushu J7W1 Shinden**, a fighter you can fly |
| `goji:torrid` | **Torrid**, the Shinden's cannons: hold right-click while flying it |
| `goji:mine_spawn` / `goji:mine` | **Naval Mine**, craftable (4 netherite ingots, 4 netherite blocks, TNT in the middle), and a **Remote Detonator** for it |
| `goji:nuclear_hole` | The crater and blast wave left by the atomic breath |
| Nuclear explosion particles | The atomic blast's flash, fireball, dust wave and mushroom cloud (`client/render/NuclearCloud.java`, after the film's Ginza blast), its sparks and the black rain |
| Particles, camera shakes, custom boss bar | Recreated in Java (see `client/`); the fade to black is a blur instead |
| *(from Monster122's G-1 add-on)* | **Odo Island Monster** (`godzillaminusone:odo_island_monster`), with its spawn egg |
| *(new, the mod's own model)* | **King Ghidorah** (`godzillaminusone:king_ghidorah`), as tall as Godzilla Minus Zero, with his spawn egg |
| *(new, the mod's own model)* | **G-Ghidorah** (`godzillaminusone:g_ghidorah`), what King Ghidorah turns into at a quarter of his health, with his own spawn egg |
| *(new, from the film)* | **Shinsei Maru**, the minesweeper: a boat with a stern machine gun and a hold of naval mines |
| *(new, the owner's own model)* | **IJN Takao** (`godzillaminusone:takao`), a heavy cruiser to crew, sail and fight Godzilla from |
| *(new)* | **Searchlight**, a mountable WWII searchlight |
| *(new, MCSP's T-90A, repainted)* | **Tank** (`godzillaminusone:tank`), greyish white: drive it, or leave it to fight the monsters on its own |
| *(new)* | **Nuclear Bomb**, called in from the sky |
| *(new)* | **Godzilla statues** in five poses, `/summon` only; **King Ghidorah statues**: his airborne attack, and the grapple with Minus Zero (Minus Zero's pose, King Ghidorah's, and both together) |
| *(new, the mod's own model)* | **Ghidorah** (`godzillaminusone:ghidorah`), a one-headed wyvern boss that arrives in a meteor, and the **Lightning Rod Spear** that finishes it |

**Which difficulty?** Spawn eggs and `/summon` work on Easy, Normal and Hard. **On Peaceful** none of the mod's monsters can spawn,
and any already there despawn. To spawn them, set Options > Difficulty to Easy or higher.

**They go back to the sea.** After an atomic breath near a village or a town, Godzilla Minus One makes for the nearest water deep enough
to swim in, goes under and is gone; a Minecraft day or two later he can come for a player again, with the health he left with. Godzilla Minus
Zero does the same once King Ghidorah is dead, but doesn't come back. With no such water within 2,048 blocks, they stay.

### Godzilla

- GojiDraw's model, 45.5 blocks tall, 21.7 wide and 76 long (tail and dorsal plates included). Spawns from
  his egg by rising out of the ground and roaring, then becomes active (with the add-on's boss bar).
- **His roar carries for 3000 blocks**: faint that far off, louder at 2000, louder again at 1000, and so on as
  you get closer (loud, but not painful in headphones). **From 200 blocks away you hear a distant roar** instead
  (two recordings, taking turns from one roar to the next); closer in, the roar itself. Each listener gets exactly
  one of the two, picked by their own distance, so they never play over each other.
- **Radiation aura**: anything within 16 blocks gets **Radiation**, the mod's own effect (a radiation trefoil for its
  icon; it hurts every 2 seconds, faster at higher levels), instead of Wither, and there's no on-screen warning any
  more. A whole **hazmat suit** keeps it off (see **Hazmat suit** below). An atomic blast's fallout gives Radiation too.
- Every footfall shakes the camera, hurts everything near him and **crushes a footprint** of rubble into the
  ground. **Walking, he destroys whatever's built in his path, at any height** (houses, villages, another mod's
  structures), whatever it's made of (terracotta, sandstone, stone and logs too), from the ground his feet are on to over
  his head, so he never ends up standing on a roof; trees too, and at Y 60 or above anything else in his way
  (`walkBreaksFromY`; his footprints too; needs `mobGriefing`). **Hills and mountains he climbs.** **Buildings fall over** as he wades through them
  or swipes at them: the walls high up beside him topple as falling blocks, thrown the way he's going (or away
  from his swipe), and come crashing down; what's below them breaks apart.
- **He knocks down tall buildings**: when there's nothing in sight for him to kill and he sees anything built
  standing **half his height (23 blocks: he really stands ~45 tall) or more** above the ground (within 64 blocks),
  he goes over and swipes at it, ten layers at a time (the top of it toppling away from him), until it's down to
  **a quarter of his height (11 blocks)**, then leaves it alone, and **leaves buildings alone for 20 seconds**
  (`demolitionIntervalSeconds`) before he picks the next. Trees and hills don't count. A mob turning up sends him
  after it instead. (This is separate from what he breaks just by walking into it or treading on it.)
- **He goes for villages:** with nothing to hunt, he makes for whatever's built within 128 blocks and flattens it, building
  after building (`destroysVillages`).
- **He roars every 2 minutes** (stopping where he is to do it); set how often in the config screen.
- Up close he attacks in a combo: a **claw swipe with each hand**, then a **bite**. **His claws tear through what's
  built** where they rake (7 blocks round them, through walls too).
- **His tail whip**, for what's **beside him or behind him** (60 degrees or more round from where he faces), out where
  his tail sweeps low (from 10 blocks out to 58, Minus One's size): no turning round to face it first, **his whole body
  brings his tail round on that side**, to his left or to his right. It takes **4.5 seconds** (Minus Zero's 5.5), in
  five phases running into each other:
  1. **getting ready**: his weight onto the foot he'll pivot on, knees bent, chest lowered, his head round on what
     he's after, the sway of his tail dying away as its thick base lifts;
  2. **the windup**: hips, belly and shoulders twisted the other way (his shoulders furthest), his arms
     counterbalancing, the supporting leg compressed, the other heel up, his tail cocked the same way in a broad S;
  3. **letting go**: pushing off, his hips leading, chest and shoulders following, the sweep running down his tail
     from its base to its tip like a wave;
  4. **the sweep**: his body round through about 146 degrees (Minus Zero's 149), his tail out flat and low behind him,
     round through about 181 degrees (Minus Zero's 193), its tip fastest of all, his other leg up and round;
  5. **the follow-through**: his hips slowing first, the tail running on past and curling round, his arms out to
     steady him, then back to his normal stance, **facing as the whip left him**.

  He turns about the foot he pivots on (it stays planted), and every player sees him at the same point in it,
  however late they come along. **What his tail breaks and whom it hits is where his tail actually goes**: each tick,
  the space each of its six segments swept through since the last (as thick as the tail is there), worked out from the
  same curves as the animation, so buildings break **as his tail gets to them**, one after another through its sweep,
  and nothing before it comes round or where it never goes. Each thing it hits it hits **once** a whip
  (four tenths of his attack damage), **flung on round the way the tail's going** (harder from further out along it).
  Blocks it smashes through are thrown along its way; glass, wood and stone each make **one** sound at a time,
  however many break. Dust is kicked up at his feet and where the tail skims the ground, and the view of whoever's
  near the tail **shakes**: none 100 blocks or more from it, more and more from 75 in, heaviest within 10 (Minus
  Zero's heavier). Its sound is the mod author's **tail whip** sound (`godzilla_tail_whip.ogg`), its crack at the
  height of the sweep. Everything is in the config's `tail_whip` section (on or off, how long each takes, block
  breaking, knockback, damage, shaking, dust, volume, both sides or only the right); with it off he spins round as
  he used to. What his blows break (`breaksBlocks` and `mobGriefing`) is the same for it as for his claws.
- **What his blows break** (Minus One's and Minus Zero's alike, claws and tail): everything built,
  and the rest of Minecraft's **Building Blocks** too, though the world makes them: **terracotta** of every colour
  (glazed too), **mud** (mud, packed mud, mud bricks, muddy mangrove roots), **andesite, granite, diorite, stone, tuff,
  deepslate**, **logs and wood, stripped or not**, sandstone, basalt, blackstone and end stone. The ground proper
  (dirt, grass, sand, gravel, clay, ores, ice) is left. He bites at things above him, stomps on things
  under his feet, and whips his tail round at anything beside or behind him. His **bite** is a real bite now (head rearing
  back, jaws gaping, then a lunge and a snap), with its own sound as the jaws close, and only that (no roar over it:
  Minus One's and Minus Zero's bites alike, a little louder than before).
- For the first **2 to 3 minutes after he appears** he can't use his atomic breath yet.
- **He only uses his atomic breath on a target 75 blocks away or more** (`minTargetDistance`); anything closer he
  walks up to and fights in melee. This is checked when he decides to start a charge: a charge under way is never
  called off. (Wandering about, with no target, he doesn't breathe at all.)
- With a target that far off he **charges his atomic breath**: the dorsal plates light up blue one by one from the tail to
  the neck as they punch up, mobs freeze in fear, his jaw drops and he breathes in for 5 seconds (the
  in-breath sound lasting the last 4), the inside of his mouth glowing blue, faintly at first and ever brighter until it blazes just as
  he fires, then rears his head up above his chest and fires, **his head turned to whatever he's firing at**: left
  or right, up at planes, down at things close by (his body following round more slowly). The
  plates **slam back down the instant the beam appears**. The beam pours out between his open jaws, which blaze blue
  while it lasts. **Two seconds after the beam lands**, a **nuclear blast** goes off there: it kills everything
  around it and blasts out a **large crater** (about 96 blocks across and 20 deep) at once, and you see it unfold as in the film's Ginza scene (see
  **The atomic blast** below). Everyone nearby sees a blur, then black rain falls around ground zero (just
  particles: the weather isn't changed).
- **Out to 100 blocks the world is left in ruins**: whatever is still standing (trees, buildings, villages) is
  burnt and broken: leaves burnt away and trunks charred black, crops and grass dead, windows blown in, wooden walls
  and roofs holed and charred, stonework cracked and holed, fires here and there (less damage further out). The
  radius is `ruinRadius` in the config.
- The blast **levels the land for 60 blocks around**: everything above **Y 65** (trees, grass, buildings,
  hills) is obliterated, sweeping outwards from ground zero, and **nothing drops**. Seas and rivers stay. Parts of
  the area that aren't loaded yet are flattened when they load. Radius and height are in the config.
- As the beam dies out he **roars, the whole roar** (5.5 seconds), then he's back on his feet: jaw shut, back to his
  normal stance, walking and fighting again. (He used to freeze there, mouth open: the roar he'd have let out on
  his own during the charge followed straight after. It no longer does.)
- He then needs **3 minutes to recharge** before the next breath (change it in the config screen).
- The breath **burns his own mouth**: the flesh round it is left raw, blistered and glowing, smoking and
  spitting embers, then tears and knits back together over 40 seconds.
- **A plane in the air always comes first**: if someone is flying a Shinden, he goes after it.
- He regenerates while calm and likes to wander into water. In shallow water he walks along the bottom; in deep
  water he **swims at the surface** with his dorsal plates out of the water, runs down boats and bites at them
  (a new swimming bite, he doesn't stand up). Every 10 seconds his **head comes up out of the water** and
  glares around for 4 seconds, then sinks back under.
- **Godzilla Minus One breathes his atomic breath out of the sea too**, swimming in at least 20 blocks of water: whenever his breath on
  land would be ready. His plates light up under the water from his tail to his neck, he heaves himself up out of it, throws himself
  back and snaps forward to fire, 16 seconds in, then sinks back and swims on.
- **In the water, the Shinsei Maru is his main focus**: while he's swimming (or wading) and she's afloat within
  his reach, he forgets everything else and goes after her, for her helmsman first, then her gunner, and keeps
  after her even with nobody aboard. One bite or swipe wrecks her. **Until she's destroyed (or out of the water, or
  out of his reach) nothing else will do**: no fish, no other mobs, no players swimming or on the shore, no planes;
  only whoever is aboard her. (King Ghidorah is the one exception.)
- **Only naval mines hurt him** (as in the add-on), each taking about 10% of his health and stunning him. **One
  going off on him as he swims makes him rear up out of the water**: he stands upright, his knees clear of the
  surface (feet 7.5 blocks under it, knees about 4.5 blocks above it), roars, and when his roar is over (about 6 seconds in all) goes back to
  swimming.
- **A naval mine in his mouth** (Godzilla Minus One only): while his **head is up out of the water** as he swims
  (the 4 seconds of his glare every 10 seconds), a naval mine that **touches his mouth is caught in his jaws**. He
  lifts his head high out of the water with it, the mine clear of the water between his open jaws, and swims on with
  it, biting nothing; his own radiation, heat and blows
  don't set it off. **Shoot it there** (a round from the Shinsei Maru's gun, an arrow, a Remote Detonator: anything
  but him) and it goes off in his mouth: it takes **three quarters of his health**, **blows the top of his jaw off**
  (his snout and upper teeth gone, the wound raw, smoking and dripping) and **stuns him for 8 seconds**. In the last
  second and a half his jaw grows back, and then he **roars** (rearing up out of the water to do it). Brought that
  low, it's his last stand (below): the roar, then his breath, unless **the Takao comes for you** (see
  [Godzilla Minus One and the Takao](#godzilla-minus-one-and-the-takao)). Nobody shoots it, and after 10 seconds he spits it
  out, still live. With his head down in the water he doesn't catch mines (his radiation sets them off as before).
- **His roar shatters glass**: every block and pane of glass (clear, stained, tinted, any mod's) within **70 blocks**
  of him, from his feet to his head, the nearest first as the roar runs out from him. So does **King Ghidorah's**, and
  yours playing as either. Set the distance with `roarShattersGlassRadius` (0 to 256, default 70; 0 = never) in the
  `godzilla` section of `config/godzillaminusone-common.toml`; it also needs `breaksBlocks` and the `mobGriefing`
  gamerule, like everything else he breaks.
- **His last stand**: when naval mines bring him down to **a quarter of his health or less**, he shakes off the
  stun and **roars**, then **charges his atomic breath and fires**, whatever the distance and however long it has
  left to recharge: at his target, or with none (an empty Shinsei Maru) at the boat, or where the mine went off. **In
  deep water he stands up out of it first** (knees above the surface, as above) and charges and fires standing
  there, then swims on. Once a life (again once he's healed back to half his health).
  At zero health he collapses (5 seconds), lies defeated for **15 seconds**, then regenerates and rises again. **Set
  how long he lies there in game**: Mods, Godzilla Minus One, Config, **Lies Downed** (0 to 10 minutes, in steps of 5
  seconds). It's `downedSeconds` (0 to 3600, default 15) in the `godzilla` section of
  `config/godzillaminusone-common.toml`: counted from the end of his collapse, which, like his getting up, plays as
  always. The server keeps the time (in single player, the world on your computer), so on a server only its file counts.
- **One hit brings him down while he breathes in.** From the moment **all his dorsal plates are lit and his mouth
  opens** to breathe in (9.95 s into his charge) until the beam fires (5 seconds), a **Shinden takes all his health in
  one hit**: flown into him at any speed (into his face, or blown up as it closes in anywhere near him: within 15
  blocks, checked every tick while he breathes in), **one Torrid burst** into him (his head or body, nothing solid in
  the way), or **a Shinden you've ejected from, flying on into him**. He collapses and lies downed as when the mines
  bring him down, and the beam never comes. (`shindenInhaleKnockout`, on.)
- **The one exception: his burnt face.** While his mouth is still raw from his atomic breath (the 40 seconds it
  takes to heal), a Shinden flown **straight into his face** at full speed takes **all his health**: he collapses as
  when the mines bring him down. Only his face counts (not his chest, tail or legs), and not once it has healed.

### Godzilla Minus Zero

- **What Godzilla Minus One becomes when he's brought down** (unless you've set otherwise: **Minus One Downed** in
  the config screen, below, has him **get back up as Minus One** instead, or die). At zero health Minus One collapses (5 s) and lies there
  for the downed time (**Lies Downed** in the config screen, `downedSeconds`), and then **Godzilla Minus Zero rises in
  his place**: exactly one, where Minus One lay, facing the way he faced, at full health (Minus One's maximum health),
  getting up with Godzilla's rise and roar, and going after whoever brought Minus One down if they're still about.
  Minus One is gone the moment Minus Zero is there. Once per Minus One: every way of bringing him down counts (naval
  mines, a Shinden in his burnt face, the one hit during his in-breath), more blows while he's down change nothing,
  and his pending evolution is saved with him (the world saving, or his chunk unloading and loading, neither loses
  it nor makes two). It all happens on the server; everyone sees the one Minus Zero. `/kill` and the void just remove
  Minus One, no evolution. Bringing Minus One down still unlocks his shape with ReMorphed, once.
- **One and a half times Minus One's standing height**: Minus One stands 45.37 blocks from the ground to his highest
  point (his standing pose, plates included); Minus Zero 68.06. His whole body is scaled (not just stretched
  upwards), his hitbox is one and a half times Minus One's (15 wide, 60 tall), and every point on his body and every
  reach that comes from it is one and a half times as far out: his mouth (where the atomic breath's beam starts), his
  claws and their reach, his tail sweep, his feet and footprints, his stomp, his face (where a Shinden strikes), the depth of water he swims
  in, his bite's reach.
- **Everything else is Minus One's**, unchanged: health, damage, speed, cooldowns, his moves (the claw swipes, the
  spin and tail whip, bite, stomp, the swimming bite), the atomic breath's charge (plates lighting up, the
  in-breath), his roars and sounds, radiation aura, regeneration while calm, swimming,
  breaking and demolishing buildings (the same 23-block rule), the Shinsei Maru and Shinden rules, and the config
  (his breath's second blast, his bigger blasts and his tail strike, below, are his own).
- **Brought down, Minus Zero falls for good**: he collapses, lies there 3 seconds and dies (no Godzilla after him, no
  getting up again). That ends the encounter. (King Ghidorah is the exception: brought down by him the first time, he
  lies there a minute and gets up again.)
- **His look includes the mod owner's own edits**, made in Blockbench: taller dorsal plates without the pointed tips,
  the small spikes along his tail sides and arm bands taken off, his tail tip set a little further back, his jaw
  tilted open a touch, and his eyes repainted yellow with black. (Minus One has the same repainted eyes, and King
  Ghidorah has the owner's eyes too: a black slit of a pupil and a white glint in the amber.) They're kept as data in
  `tools/owner_edits/` and laid over what the model generators make, so they survive any regeneration.
- **His spawn egg** ("Spawn Godzilla Minus Zero", creative tab, no recipe): a vanilla-style egg, charcoal with
  grey-green spots. He rises out of the ground and roars, as Godzilla does from his egg. No natural spawning.
- `evolvesIntoMinusZero` (`godzilla` section, on): turn it off for Minus One to regenerate (or die, with
  `regenerates = false`) as before. In game: Mods, Godzilla Minus One, Config, **Minus One Downed** (**Minus Zero**,
  **Gets Up** or **Dies**).
- **His look**: Minus One evolved, this mod's own design (`tools/make_minus_zero.py`): Minus One's model with a
  **second, staggered row of plates** along his lower back and tail, smaller than the first and tilted out (the
  plates either side of each of his tail's own), **overlapping armour bands**
  round his upper arms and forearms and **layered caps** on his shoulders, a **row of spines along either side of his
  tail**, **every plate drawn out into a short, broad point** (a third of the plate's height again; the plate at the
  end of his tail into the longest on his tail), **thicker thighs and shins**, and a
  **darker, heavier skin** (his scorched skin when he's down too).
- **His beam stops at whatever is in its way** (Minus One's and Minus Zero's): a building, a hillside, any block. It's
  drawn only as far as that block, its impact blazing there (a blue-white flash, blue fire spraying off it, debris and
  smoke), its blast goes off there, and nothing beyond it is hit.
- **His atomic breath has a second blast**: the charge is Minus One's, but only his **middle row of dorsal plates**
  (down the middle of his back from his shoulders, and all of his tail's) lights up and punches up for it; the **two
  side rows** either side of it on his back (a V from his hips up to his neck, seen from above) stay down and dark.
  His beam fires and, 2 seconds later, the first nuclear explosion goes up where it lands. His beam stays on (his
  first breath lasts longer than Minus One's) while the blue glow on his middle row **dims out over 2 seconds**; then
  **the two side rows light up** and **punch up**, a pair at a time from his hips up to his neck, over the next
  second, and **every other fin lights up again with them** (the middle row too, staying down), all in a sharper,
  brighter blue, so that for his second blast every dorsal fin he has is lit; then the side rows **punch back down**
  and he **fires a second blast**: the
  beam grows about a third wider and twice as bright, hits a wider band round it, twice as often, and 2 seconds after
  it lands **a second nuclear explosion** goes up. **His own sounds**: as his plates finish lighting up again, he
  **charges again** (finishing as he fires), and his **second beam fires** with its own sound. Each explosion is **twice the size of Minus One's**: twice every
  radius (kill, fallout, crater, scorch, ruins and flattening), and **a mushroom cloud twice as big** (twice as tall
  and wide). After the beam his **mouth, throat and chest** are left burnt raw (Minus One's: his mouth), healing as
  Minus One's burns do. Minus One's breath is unchanged.
- **His Full Power Atomic Breath**: whenever it's his to use (at first, and then **3 minutes after his last**), his
  breath is his Full Power one instead of the two lasers: **every dorsal fin he has lights up** as he charges (the middle
  row, the rows either side of it and the plates flanking his tail's, all at once in Minus One's order, then a sharper,
  colder blue over them all as he fires), and he fires **one beam half as wide again** as his ordinary first one (and
  as bright as his two lasers together), hitting a band half as wide again; 2 seconds after it lands, its explosion is
  **1.25 times the size of his ordinary one** (every radius, and the mushroom cloud), and it reaches **no more than 10
  blocks down** from where it goes off: its crater's floor, and the land levelled round it. **When he first meets King
  Ghidorah**, the breath after his roar is his Full Power breath. (His finishing beam at King Ghidorah is his ordinary
  one.) Afterwards his **mouth and lips, round his eyes, over his brow and head, his throat and his chest** are left
  burnt raw, charred and ridged with pale scar tissue, glowing hot in the cracks at first; **all there for 6 seconds**,
  then **slowly healing** (30 seconds), from their scarred edges in, back to his hide. Meanwhile his breath is his
  ordinary one. (Playing as him, the breath is his ordinary one.)
- **His tail strike**: only once after King Ghidorah has knocked him down, as his next attack on him (any other time his
  tail attack is the ordinary tail whip). The plate at the very end of his tail
  **punches up and blazes blue-white**, with its own sound, its glow spilling out round it in a broad pulsing halo, for a
  second, then his **tail swipe** comes round (with the **crack of his tail whip**), the plate lit all through it,
  **twice as hard**:
  what's alive takes **double damage** and is flung away, and **anything else it hits is destroyed**: boats wrecked, a
  manned Shinden blown up, armor stands and any other thing gone, and **every block in its sweep**, from the ground he
  stands on up to as high as his tail goes (rock, earth and trees as well as what's built; not liquids or bedrock;
  with `breaksBlocks` and mobGriefing on, as all his block breaking).
- **How deep he swims:** under the water only where the sea's deeper than he is tall, about 68 blocks. Anywhere shallower,
  which is most of Minecraft's oceans, he swims at the surface with his dorsal fins out of it. Set `minusZeroDiveDepth` to
  have him go under in less.
- **His underwater intimidation display** (Minus Zero's alone): when he's in water at least 8 blocks deep (where it's
  too shallow for him to swim otherwise, he lies down and swims for this) and a player is under
  the water near him (**eyes and all**: not swimming with their head out, not standing in the shallows, not in a pocket
  of air or a dry room under the water, not in a boat or aboard the Shinsei Maru, not on land, not a spectator), within
  100 blocks, with nothing solid between his eyes and theirs (water doesn't hide them), he isn't charging his breath,
  fighting or doing anything else, and it's 2 minutes since his last, he turns on the nearest such player and puts on
  a display. Water breathing (potions, a turtle shell, a conduit) makes no difference: eyes under water is what counts.
  Nothing else sets it off (boats, mobs, other monsters), and he never does it on his own. **To see it at once:** dive
  near him and run `/godzilla display` (operators); if something's in the way of it, it tells you what.
  - **The mod owner's recording** (`godzilla_minus_zero_intimidation.ogg`, 35.73 s) plays from him, once, start to
    finish, at its own speed and pitch, following him through the water and fading with distance; heard from above the
    water, it's quieter. By default the owner's **closing recording** (`..._intimidation_end.ogg`, 7.6 s) follows it
    straight after (`underwaterIntimidationEndingRecording`).
  - **His dorsal plates and his eyes glow with it**: every plate at once (not the breath's charge from his tail up),
    deep blue at first, through electric blue to cyan, white-blue at its loudest, the cracks and ridges of his plates
    lit; his eyes a cyan glow in their own shape, never his mouth. Its brightness comes from the recording itself,
    measured beforehand in 10 ms steps (the loudest sample in each, in dBFS: `audio_envelopes/`, made by
    `tools/make_intimidation.py` from the owner's original): **dark below -12 dBFS, 10% brighter for every dB above
    it, as bright as it gets from -2 dBFS**. Lighting up takes 40 ms (his eyes 30), a peak is held 60 ms (80), and it
    fades over 300 ms (450: his eyes go out last). So every loud beat of the recording lights him and every quiet
    stretch takes him back into the dark; brightest at 12.6-14.3 s in (its loudest, -0.44 dBFS). Nothing but the
    recording decides it: not your volume or sound settings, not how far off you are, not muting the game.
  - **The water round him lights up** with it: the water tinted blue and seen through further (so the loudest beats
    show his whole bulk, and he fades into the dark between them), a soft glow round his back, light along his neck
    and shoulders, specks and bubbles glinting about him; and the loudest of it (above -6 dBFS) gently shakes your
    view, most within 15 blocks of him, not at all beyond 100. No blocks are placed, and no shaders are needed.
  - **He swims slowly** (35% of his speed), keeping **30 to 60 blocks** from the player (40 if he can, backing off if
    he's ever nearer than 22, and never coming nearer than 20), now circling them, now closing in a little, now holding
    still, his head turned on them throughout.
  - **It's broken off** (its sound and glow fading out over a second) if the player comes up for air, gets out of the
    water, leaves, dies, becomes a spectator or goes out of range, if he leaves the water or turns to something else,
    or **if he's hit**: then he fights as he always does. Played out, he watches the player a moment longer, turns his
    head and then his body away and swims off. Either way, **2 minutes before another** (kept when the world's saved).
  - In multiplayer the server keeps the display's time: everyone near hears one copy, and the glow follows the
    server's time. Someone arriving in the middle of one sees the glow at the right point at once, but Minecraft
    can't start a sound part way through: the recording is also kept cut at its quiet moments (4.2, 20.2, 21.9, 24.0,
    28.8 and 33.4 s), and their sound picks up at the next of those.
  - Its settings are the config's `intimidation` section (below); `underwaterIntimidationDebugDisplay` puts its time,
    level and brightness on screen.
- Every bone is Minus One's, so all of Minus One's animations play on him (his second blast and tail strike are
  Minus One's charge and spin with his own parts added: `tools/make_minus_zero_animations.py`). None of the new parts
  reaches above Minus One's highest point, so at one and a half times the scale he stands one and a half times as tall.

### King Ghidorah

- **An enormous, ancient three-headed golden dragon**, the mod's own model (`tools/make_ghidorah.py`): **as tall as
  Godzilla Minus Zero** (his heads 68.06 blocks up as he stands; his raised wings reach higher) with Minus Zero's
  hitbox (15 x 60), one and a half times Ghidorah's height. A broad armoured chest and massive shoulders, three long segmented necks, a narrower waist,
  powerful hindquarters on two muscular legs with three-taloned feet, a cluster of tall spear spikes on his upper
  back, and two long tails, each ending in a spiked mace. His wings are his forelimbs (no arms): huge bat wings with
  armoured leading edges spurred with spikes, a hooked claw at each wrist, and dark brown-burgundy membranes, veined
  and scalloped: **each wing one sheet from its fingertips to his flank**, joined to his body (it never comes apart
  into separate pieces, however the wing moves). His hide is weathered gold, tarnished bronze, ochre and olive-brown,
  scaled and plated all over: rows of scales down each side of his necks and two rows of spikes down their backs,
  scutes across his breast and belly, ridges of armour along his flanks, spikes out to either side of his tails,
  scales down his thighs; small amber eyes sunk under heavy brows, each with a black slit of a pupil and a white glint
  (the mod owner's own painting), and every head with its own
  jaw, teeth, horns, a crown of spikes, knobs down its snout, cheek spikes and a jagged beard.
- **He stands crouched low on bent legs, leaning on his wings like front legs: the claws at his wrists planted on the
  ground** and the wings half spread above them, **never folded** (only while he digs himself out of the ground are
  they tucked), heads looking every which way, as in the first reference picture. He walks the same way, on all
  fours: each wing claw lifts, swings forward and is planted again in step with the hind foot on the other side.
  **His hind feet step on the ground, not over it**: each comes down flat and stays put where it landed while he
  walks on over it (his legs are worked out frame by frame for where each foot must be), then lifts and swings
  forward. **Every footfall is like Godzilla's**: the ground shakes, everything close by is hurt (`stepDamage`,
  `stepRadius`; not Minus Zero), and **a small crater is left where it came down**: a bowl 7 blocks across and 2
  deep at its middle, its floor rubble and a broken rim round it, smaller than Godzilla's footprints (`footprints`; from
  Y 60 up, `walkBreaksFromY`; needs `breaksBlocks` and `mobGriefing`). **His stomp leaves a great one**, the same as Godzilla Minus Zero's stomp does (`stompCraterScale`). A player
  as him leaves them as they walk, too. **Each head has a mind of its own**: it looks about at its own pace, out of step with the
  others, turning towards what he's looking at but never quite all together.
- **Minus Zero's health and durability, and his ways**: Minus Zero's `maxHealth` and `attackDamage`; only naval
  mines hurt him (a tenth of his health each, `mineDamagePercent`; `onlyHurtByNavalMines`), a nuclear blast does
  nothing to him, and while he has nothing to fight he heals (`calmRegenPercent`). He hunts as Minus Zero does (every
  creature with `targetsAllMobs`, else players, Shinden fighters, iron golems and hostile mobs) and **Godzilla too**,
  roars as often (`roarIntervalSeconds`), and tears through what's built as he walks (only at Y 60 and up:
  `walkBreaksFromY`). Brought down, he collapses and is gone.
- **Curious first.** A **player he sees on the ground**, he comes over to (walking, or flying over from more than 150
  blocks off and coming down near), **stops about 32 blocks off and looks them over with his left head**, bent down
  to them, tilted, for **20 seconds**; then he goes for them. Once a player (and not at all for one who's hurt him).
- **Godzilla's breath stops at his body**: aimed at him, the beam (its blast too) strikes him where it meets him,
  rather than going on through him into the ground at his feet. He **waits out Godzilla's breath** (its charge and
  its beam) **and 3 seconds more** before he's at him again. **Minus Zero's opening breath at him** (his Full Power
  one, after his roar on first seeing him): as Minus Zero **starts breathing in** for it, King Ghidorah **takes off**,
  climbs 30 blocks and **hangs there in the air**, wings beating, facing him, **in place as the beam fires** and strikes
  him (its blast going off on him up there); 3 seconds after the breath is done he comes down again.
- **His attacks**:
  - **Bite**, with whichever of his three heads is nearest, striking down from 50 blocks up at what's within 42 blocks of him while the other two rear
    back and snarl; it bites through what's built where its jaws close. **It lands only close in**: within 8 blocks
    (across the ground) of the point below where its jaws close.
  - **His roar shakes the ground**: whenever he roars (his roar, his entrance roar, a head grown back, and playing as
    him), the view of every player **on the ground** within 160 blocks shakes for a few seconds; a player **flying**
    (creative flight, an elytra, a plane in the air) or otherwise up in the air feels nothing.
  - **Stomp**: his right foot raised high and brought down on whatever is under him, leaving a crater like Minus
    Zero's stomp's (from Y 60 up, as his walk).
  - **Tail whip**: his body twists and both tails swing round behind him, striking and flinging whatever is in their
    sweep and sweeping away what's built.
  - **Gravity beams** (golden: they destroy; at Godzilla only **twice a fight**, `kingGhidorahGravityBeamsPerFight`), at a target from 40 to 240 blocks off (they reach 320): he braces, his wings half open, and his three heads
    fire in turn. Each is **Godzilla's own beam in gold with lightning crackling round it**, bright yellow at its heart. They
    bore straight through whatever is in their way, **leave a trail of explosions where they strike as they sweep**, and
    **vaporize every block 12 blocks round there**, and whatever is caught in it (all but liquids and bedrock;
    `breaksBlocks` and mobGriefing allowing). They blaze for 11.8 s in all and light up the ground and the air round them.
  - **Anti-gravity beams** (blue: they pick things up): thin twisting wisps of bright blue energy you can see through. Where
    they strike there's **no gravity for 24 blocks round**: creatures, players, Godzilla (when they're turned on him, twice a
    fight), planes, tanks, boats and ships
    with whoever's in them, and the **street and its buildings, torn loose in pieces**, float up into the air, turning
    slowly. Then he **slams it all down**: vehicles are wrecked, buildings break up into rubble, and whoever's under them
    or in them is hurt. Settings: `antiGravityBeamRadius`, `antiGravityBeamLiftsBlocks`, `antiGravityBeamMaxPieces` (no
    blocks are lifted with `breaksBlocks` or mobGriefing off). [Pictures](docs/v0.2.0/king_ghidorah/31_in_game_anti_gravity.webp).
  - **He tears up whatever's built** that he can see, within 220 blocks, with his anti-gravity beams: with nobody to hunt, or
    now and then as he hunts (`kingGhidorahDestroysStructures`).
  - **Slammed down, Godzilla falls:** he lands on his body, lies there 2 seconds, and gets up.
  - **A building thrown at Godzilla's head**, once a fight: his anti-gravity beams tear a whole one off the ground, hold it up,
    and fling it. It drives him 50 blocks back and knocks him out for 4 seconds.
  - **Grab**: he takes off, flies at his target, **seizes it in his talons** (a player, Godzilla, anything), carries
    it high (48 blocks), and **dives, slamming it into the ground**. A player can't wriggle free.
  - **A Shinden up in the air: he flies after it** (faster than it can fly, for up to 30 s), his body below it and
    his heads up level with it, until one of his heads catches it in its jaws and it blows up there (its pilot bails
    out; the blast hurts him as a naval mine would). Then he comes down. **If Godzilla Minus Zero is near, he leaves
    the plane and comes down for him.** A Shinden on the ground he fights as anything else.
- **Coming down out of the sky** (after his grab, at the end of his retreat), **he drives a big ditch into the
  ground**: 5 blocks deep and flat-bottomed 15 blocks round where he lands, its sides sloping up to the ground about 26
  blocks out, its floor rubble and the earth thrown out of it heaped round its rim; he sinks into it, and walks up out of
  it. Everything standing in it goes (24 blocks up); lakes and the sea keep their bed. It's dug, so it goes below Y 60
  too (as the atomic breath's crater does); it needs `breaksBlocks` and `mobGriefing`.
- **Retreat**: with his health low (`retreatHealthPercent`, 20%) he takes to the air and flies away from whatever
  he's fighting, lands far off and lets it go (healing while he's left alone). Switch it off on the in-game config
  screen ("King Ghidorah Retreats") or with `retreats` in `godzillaminusone-common.toml`.
- **Godzilla's tail cuts off his left head**: Godzilla Minus One's tail attack (his tail whip; he has no tail strike)
  or Godzilla Minus Zero's **Tail Strike** (mob or played, either) coming round onto him **cuts off his left head**:
  blood sprays and keeps dripping from the stump, that head neither bites nor fires its beam, and **after a minute it
  grows back**, over the last 4 seconds of it: the end of his neck pushes out of the stump, writhing, a small head swells out of
  the end of it, and as it's whole again it throws its jaws open and roars.
- **Knocked down by King Ghidorah, Godzilla gets up and hits him with his tail**: slammed out of the anti-gravity beams or his
  talons, knocked out by a building, or brought down, his next attack on King Ghidorah is his **Tail Strike** (Minus One's: his
  tail whip). He goes straight for him with it, and tries for 30 seconds.
- **Minus Zero finishes him**: once King Ghidorah is down to **a sixth of his health or less**, Godzilla Minus Zero
  fires his breath at him **one last time** (whatever its recharge, even having fired at him before), and when the beam
  strikes him **it rips his middle head off and he collapses**.
- **His corpse**: when he dies he collapses (3.6 s) and **his corpse lies where he fell** (its missing heads still
  missing) for **`ghidorahCorpseSeconds`** (60), then **disintegrates**, crumbling away into golden dust; or, with
  **`ghidorahGetsUp`** on, **he gets up again**, all three heads back and his health whole. Both are on the in-game
  config screen too ("Ghidorah's Corpse Lies", "Then Ghidorah: Gets Up / Disintegrates").
- **His entrance**: spawned (his egg, `/summon`), **he comes down out of a storm** ([pictures, commands and
  settings](docs/v0.2.0/storm/README.md)), 48 seconds: dark clouds gather over you for 25 seconds, all at once and 300 blocks each
  way, and hang there for 7; he comes down through them, lands hard 40 to 70 blocks from you, gets up slowly, and roars with all three
  heads as lightning strikes round him. **The storm stays over him** and follows him, two bolts of lightning every 3 to 20 seconds
  (`enablePersistentKingGhidorahStorm`; off, it fades away after his entrance). With nobody to fight, **he goes up into it and travels
  to the nearest village**, comes down on it and destroys it, on foot and from the air, then goes on to the next. He never flies above
  the clouds' height (`kingGhidorahMaxFlightHeight`, 150). The world's own weather and time are left alone.
- **Calling him**: a pyramid of copper, five or more blocks wide, with a **lightning rod** on top. His storm begins 20 seconds after, and he
  lands 70 blocks away (`enableCopperPyramidSummoning`, `copperPyramidDelay`, `copperPyramidDistance`).
- **His old entrance** (`enableKingGhidorahStormEntrance` off, or in the Nether): **he rises out of the ground**, about 15 seconds: the ground cracks,
  cracks spreading out from where he'll rise with dust spurting from them, a deep rumble and the sound of breaking
  earth, bursts of dirt and rock; one head rises through the broken ground and looks deliberately about; the other two
  follow, each in its own time, uncoiling; his body hauls itself out after them in three heavy lurches, wings tucked,
  amid dense dust and flying debris; a pause, and his wings spread slowly to their full span, dust rushing out along
  the ground and loose earth falling from him; and all three heads throw themselves up and roar. **As he starts to
  haul himself up and out (8 s in), the ground gives way round him: a huge hole where he comes out of it**, 13
  blocks deep and flat-bottomed 24 blocks round him, sloping up to the ground about 50 blocks out (gently enough for
  him to walk out of), its floor rubble and its earth heaped round its rim, caving in over a second or so from the
  middle out, and he sinks down into it as he climbs (like his landing's ditch: `breaksBlocks` and `mobGriefing`;
  below Y 60 too). Until then the ground only seems to break (the
  debris is made of the ground's own blocks), and his body rises from below the surface as part of his animation.
  Nothing hurts him while he rises, and nothing but the ground giving way under him moves him. It happens once per spawn, not when he's loaded again. **Three seconds after it ends his own weather
  comes** over the dimension: **no rain, the sky overcast** (dark grey, heavy grey clouds, the daylight dimmed about
  as much as in a thunderstorm, coming on and clearing over 5 seconds), and **lightning twice as often as in a
  thunderstorm** (the game's own lightning: flash, thunder, fires). Every player in the dimension gets it; it's saved
  with the world, so it carries on after a reload; not in the Nether or the End. The delay and its length are in
  `godzillaminusone-common.toml` (`entranceStormDelayTicks`, 60; `entranceStormDurationTicks`, 6000, 0 for none);
  how hard the ground shakes your view is on the config screen ("Ghidorah's Entrance Shake", 0 for none).
- Everything he does runs on the server's clock: a player who comes in halfway through his entrance (or anything
  else) sees it from where it is, not from its beginning.
- **His sounds** are his own sound pack's, each named for when it plays:

  | Sound event | File | When it plays |
  |---|---|---|
  | `king_ghidorah.entrance_roar` | `king_ghidorah_entrance_roar.ogg` | His entrance: all three heads roar as he finishes rising (12.5 s in) |
  | `king_ghidorah.wing_span_roar` | `king_ghidorah_wing_span_roar.ogg` | His roar, wings spread wide (on spotting a target, and every `roarIntervalSeconds`) |
  | `king_ghidorah.idle` | `king_ghidorah_idle.ogg` | Now and then while he stands or walks (a growl; silent while he rises) |
  | `king_ghidorah.hurt` | `king_ghidorah_hurt.ogg` | When something hurts him (a naval mine) |
  | `king_ghidorah.death` | `king_ghidorah_death.ogg` | When he's brought down |
  | `king_ghidorah.bite` | `king_ghidorah_bite.ogg` | Each bite, as the head's jaws snap shut; and as he seizes what he grabs in his talons |
  | `king_ghidorah.gravity_beam` | `king_ghidorah_gravity_beam.ogg` | Once as his beams fire (his gravity beams, and deeper, his anti-gravity beams): they blaze for as long as it roars, about 5.6 s, and stop as it fades |
  | `king_ghidorah.flying` | `king_ghidorah_flying.ogg` | While he's in the air (his grab, his retreat): from takeoff, again every 8.2 s, until he lands |
  | `king_ghidorah.footstep_1` / `_2` / `_3` | `king_ghidorah_footstep_1.ogg` ... `_3.ogg` | **Every step, in turn: 1, 2, 3, 1, ...** (never the same twice running): each hind foot coming down as he walks (his walk animation and its footsteps go by the same clock, so they land with his feet, and you hear him walking even when he's out of view), his heaves out of the ground in his entrance, his landing |

  His **stomp** sounds as **Godzilla's stomp** does (`godzilla.stomp`, at Minus Zero's size). The entrance's rumble,
  cracking earth and wing rush (`king_ghidorah.rumble`, `.earth_crack`, `.wing_spread`, also on takeoff) aren't in the
  pack and are synthesized by `tools/make_sounds.py`; his tail whip uses Godzilla's tail whip sound (`godzilla.tail_whip`).
- **King Ghidorah and Godzilla Minus Zero are rivals.** Within 160 blocks of each other, **each makes the other his
  target before anything else**, mobs and players alike. **Minus Zero, seeing King Ghidorah, roars** and the moment
  the roar is over **charges his atomic breath** at him, however near or far, whatever his breath's cooldown. Between
  them, **every attack takes 1/20 of the other's health** (neither is hurt by anything else but naval mines), and the
  heavy ones **four times that (1/5)**: Minus Zero's **atomic breath** (each of his two beams, with its blast; one beam
  kills G-Ghidorah outright), and King
  Ghidorah's **gravity beams** and his **flying slam** (his **anti-gravity beams** take a third of that, 1/15). An attack lands once, however long it burns on
  him: a beam sweeping over him for seconds is one blow. (A kaiju with its AI off, standing for a picture, goes for
  nobody.)
  - **Godzilla Minus One and King Ghidorah hurt each other the same way** (1/20 of his health a blow, the heavy ones
    four times that). **Brought down by King Ghidorah, either Godzilla (Minus One or Minus Zero) lies there a minute
    and gets back up, once**; brought down by him a second time, **he's dead**, if he's Minus One. **Minus Zero wins the second round:** that King Ghidorah can't bring him down again, and has
    no beams for him any more, only his teeth, feet, tail and talons. (Brought down by anything else, he does
    as before: Minus One evolves or regenerates, Minus Zero falls for good.)
  - **A Godzilla breathes at each King Ghidorah the once**: when they first face off (Minus Zero's roar, then his breath,
    then his roar again). Meeting that one again after that, he doesn't fire his breath at him: **they just fight**. (Kept
    with him when the world is saved.)
  - **King Ghidorah waits for that breath** before he attacks Minus Zero: he faces him and holds back till it's fired. Struck
    first, or kept waiting 45 seconds, he waits no longer.
  - **Every third blow landed knocks the one hit back**, 40 blocks away from the other. Neither stands about: the one who
    struck walks straight after him, and he walks straight back.
  - **Minus Zero brought down, King Ghidorah bites him six times** where he lies, and leaves him for other victims till he's
    up again.
  - **Up again for round two, Minus Zero's wounds mend**: at half his health or less, what each blow takes of him comes back 5
    seconds later, up to half his health and no more, till that King Ghidorah's dead or gone.
  - **Minus Zero never fires his breath at a Shinden**: he follows it instead, and a charge already under way stops
    when his target turns out to be one. King Ghidorah coming near, Minus Zero goes for him instead.
  - **King Ghidorah retreating, Minus Zero goes after him**: as long as he's flying off (480 blocks), Minus Zero
    keeps him as his target, nothing else, and follows him.
  - **Minus Zero charging his breath, King Ghidorah waits**: he holds where he is, facing him, until the beam's fired;
    then he's at him again. For Minus Zero's opening breath at him, he takes to the air as Minus Zero breathes in, and
    hangs there as he fires.
  - **If King Ghidorah seizes Minus Zero in his talons, Minus Zero's breath is cancelled** (charging or firing: it's
    over, and comes back after its cooldown). Minus Zero only starts a breath with his feet on the ground (not carried,
    not in the air), so **his beam always comes from his mouth**, where he stands.
  - **Held up by King Ghidorah, Minus Zero struggles** (in his talons, or in his anti-gravity beams): a
    suspended, **backward-arched** struggle, off balance, his **torso tilted back with his chest and belly pushed up
    and bared**, his **head tipped back, jaws open**, his **arms flung out from his chest**, elbows bent and claws open,
    his **legs loose, knees bent, spread unevenly and kicking**, and his **tail trailing below and behind him**: King
    Ghidorah has his upper body, his hips, legs and tail hanging after it (`animation.gojira.lifted`, a loop, his limbs
    thrashing out of step). Let go, he's himself again.
- His spawn egg is a vanilla-style egg in weathered gold with burgundy spots. He doesn't despawn.

**His model** (`assets/godzillaminusone/geo/entity/king_ghidorah.geo.json`, GeckoLib 4, Forge 1.20.1): 114 bones in a
hierarchy, named for what they move: `root` > `pelvis` > `torso` > `chest` > `back_spikes`; `neck_c_1`..`neck_c_8` >
`head_c` > `jaw_c` and `mouth_c` (and the same for `_r` and `_l`, his right and left heads); `wing_shoulder_r` >
`wing_upper_r` (> `wing_web4_r`) > `wing_fore_r` (> `wing_web5_r`) > `wing_hand_r` > `wing_claw_r` and
`wing_finger1_r`..`3_r` (each > `wing_web1_r`..`3_r`, the membranes, which fold as their bones' y scale shrinks); `leg_thigh_r` > `leg_shin_r` >
`leg_foot_r` > `leg_toes_r`; `tail_r_1`..`tail_r_10` > `tail_r_tip`; and the `_l` side, mirrored. Each membrane
hangs on two bones of its own (`wing_webN_r` > `wing_webN_skin_r`, pivoting at the wrist, or the shoulder for the
inner one), turned and scaled so that it stays pinned at its three anchors (the wrist and two finger tips; the
wrist, the last finger's tip and the elbow; the elbow, the last finger's tip and his flank; the shoulder, the elbow
and his flank): the wings can spread, beat, raise or tuck and the membranes go with them, and since every edge two
panels share runs between two of their anchors, they always meet along it: each wing is one sheet, joined to his
flank. The anchors are empty bones of their own (`wing_tip1_r`..`3_r` at the finger tips, `wing_elbow_r`,
`wing_flank_r`), and the membranes are stretched between them **as he's drawn, every frame**
(`client/render/WingWebs.java`, the same solution the generator works out for each tenth of a second of each
animation): taken between those tenths, and blended from one animation into the next, they'd otherwise tear free of
the wing and flip over. `mouth_c`, `_r`
and `_l` are empty bones at the tips of his snouts: where his beams come from (the renderer draws them from where the
animation has put those bones). **His animations** (`animation.king_ghidorah.*`): `idle` (breathing, each head looking
about on its own, his tails swaying slowly), `walk` (heavy alternating strides, his hips dropping and rolling with
each footfall, the planted wings stepping like front legs), `roar`, `bite_c` / `bite_r` / `bite_l` (one head lunges, the others stay busy) and
`gravity_beam` (necks brace, heads aim, staggered anticipation and recoil, then 5.6 s of fire), `gravity_lift`, `stomp`, `tail_whip`,
his flight's (below), `death`, and `entrance` (the root bone carries his body up from below the surface). His beams'
mouths are `mouth_c`/`_r`/`_l`.

**Flying, his wings and the wyvern's** (`tools/flight_wings.py`, shared by `tools/make_ghidorah.py` and
`tools/make_wyvern.py`; which clip plays when: `entity/FlightRhythm.java`): spread out on the air, not held up on edge.
(Their flight clips used to beat the wings about their standing pose, which holds them up on edge, so in the air they
stayed almost upright the whole time; now each wing is turned flat at the shoulder, against the air, and its angles are
worked out against the level of the world, whatever his body's pitch.) Each beat (`fly_flap`; King Ghidorah's 4 s,
the wyvern's 3) goes from nearly level (+5 degrees) up to about +70 at the top, the elbows bending and the fingers
trailing, down hard through level (the wing at its widest, membranes taut) to about -38 at the bottom, the tips
bent up by the air, and back; the shoulder leads, the upper arm, forearm, hand and fingers following a little after one
another, so the wing tips lag below the shoulders going up and above them coming down. Flying on, **2 to 4 beats and
then a long glide** (`fly_glide`, 6 to 10 s: wings level, -5 to +15 degrees, the tips curled up a little, the membranes
fluttering, the body rising and falling), different each time; **banking through turns** as they glide
(`fly_bank_left` / `fly_bank_right`: the inside wing down, the outside one up, necks and heads leading into the turn,
the tails swinging after, the whole body rolled 10 to 35 degrees by how sharp the turn is, easing back level after);
**climbing** (`fly_ascend`: deeper, quicker beats, +75 to -45, chest up, legs trailing); **gliding down**
(`fly_descend`: wings level and swept back, chest down, now and then a correcting beat); **diving** (`fly_dive`: wings
half folded back, necks reaching forward, legs and tails streamlined); **hanging in the air** (`fly_hover`: deep,
quick beats, +75 to -50 every 2 to 2.25 s, the body heaving, legs hanging, the tails swaying); and **coming in to
land** (`fly_land`: wings spread wide and raised to brake, legs reaching down). The **takeoff** (`takeoff`: a crouch,
wings raised, one huge downstroke as he pushes off) and **touchdown** (`touchdown`: braking beats, the legs taking his
weight, the wings back to how he stands); his grab (`fly_carry`, legs reaching down, talons clenched) and his moves
in the air (`roar_air`, `bite_c_air` and the other bites, `gravity_beam_air`, `gravity_lift_air`, `stomp_air`,
`tail_whip_air`: his heads, necks and tails doing the move while his wings go on beating) keep their wings beating
too. King Ghidorah's three necks each sway and steady themselves on their own; his beats are slower and heavier than
the wyvern's. GeckoLib blends from one clip to the next over half a second.

**His texture** (`textures/entity/king_ghidorah.png`) is 512 x 512, at **2 texels per model unit on every face** -
the same density as Godzilla's and Minus Zero's skins (256-unit sheets at 512 px), so they read alike side by side,
and at his size (one model unit about 0.78 blocks) a texel is about 6 Minecraft pixels across: fine enough for each
small scale and the seams between plates, coarse enough to stay crisp pixel art at a distance. Every face has its own
texels (per-face UV), cubes of the same shape and kind share theirs and his left side's are his right side's,
mirrored, which is what lets the whole of him (760 cubes) fit one 512 px sheet. (His height is measured to his heads,
not his raised wing tips: his body stands as tall as Minus Zero's, his wings rise above it.)

### G-Ghidorah

King Ghidorah mutated by Godzilla Minus Zero's atomic energy, the second phase of the fight. His full page, with
renders, testing steps and what isn't verified, is [docs/v0.2.0/g_ghidorah](docs/v0.2.0/g_ghidorah/README.md).

![King Ghidorah and G-Ghidorah](docs/v0.2.0/g_ghidorah/14_king_ghidorah_vs_g_front.webp)

*King Ghidorah and G-Ghidorah (offline render).*

- **How he comes about:** King Ghidorah brought to **a quarter of his health** flies **110 blocks back** from whoever he's
  fighting, facing him, lands, and over **20 seconds** mutates (Minus Zero roars after him and waits): the dark skin spreads from his chest out, crystalline plates break out of his back, then his
  three faces change one after another. **A head Minus Zero has torn off grows back slowly** out of its stump as he
  changes, already one of G-Ghidorah's. Nothing hurts him meanwhile, and no blow, however hard, can kill him first.
  G-Ghidorah stands where he stood, **a quarter of his health** left (`gGhidorahHealthLeftAfterTransformation`). His egg and `/summon godzillaminusone:g_ghidorah` give him finished.
- **His triple atomic breath:** his plates are black until he charges it: over 8 seconds they
  punch up out of him and light, row by row, from his tails' ends to his shoulders. Then **three atomic beams**, each a single solid column like Godzilla's own, burst from his three
  mouths, their recoil throwing each head about on its own, and an atomic blast goes off where each ends (0.7 of Minus
  One's). He charges it the moment he's transformed, and Godzilla Minus Zero answers with his own.
- **King Ghidorah's moves are his too:** bites, stomp, tails, grab and flight, but not his gravity or anti-gravity beams.
  He never flees, and never heals.
- **The breath clash:** with Minus Zero there, the two of them charge at each other the moment he's changed. Minus Zero
  fires first, while G-Ghidorah's still breathing in, blue light blazing in his wide-open jaws.
  He fires a moment before the beam reaches him, too late.
- **His death:** **Minus Zero's breath kills him**, however much health he has left. The first beam drives him back at 10
  blocks a second, his heads thrown up and his own beams torn into the sky, his feet ripping up the ground; the second drives him back at 30,
  and he **blows apart** with it. (A player's beam, as Minus Zero, kills him too.) **Nothing brings him back**: not
  healing, not leaving and returning. Anything else that kills him leaves a corpse, which crumbles away and never gets up.
- **Settings:** the `g_ghidorah` section of the config (turn the transformation off with
  `enableKingGhidorahTransformation`).

### Kyushu J7W1 Shinden

- Right-click to climb in. **The view switches to third person**, pulled back 11 blocks so the whole plane (13
  blocks wingspan) is in frame, and back to first person when you get out (F5 turns the view round to the front
  and back while you fly).
  **W** accelerates, **S** brakes, the mouse steers: look up to climb, down to dive.
  The plane noses up as it climbs and down as it dives, stays level in level flight, and banks into turns.
- **Hold Left Control to look around** ("Shinden Free Look" in Options, Controls, Key Binds, Godzilla Minus One, to
  rebind): the plane flies on the way it was heading while you look, and **A and D still steer it** left and right;
  let go and your view swings smoothly back to the
  nose before the mouse steers again (no snap, no sudden turn). It only counts while you're flying a Shinden, so the
  same key still sprints everywhere else. The cannons fire along the nose.
- **Its engine is silent while it sits still on the ground**, even with you in it; you hear it once it's rolling or
  in the air.
- You stay in the cockpit however it pitches and banks. **Hold right-click to fire the plane's cannons**
  straight ahead: they keep firing for as long as you hold it, five rounds a second (a bang and a flash from
  each gun every round), whatever you're holding.
- Pilots have the add-on's "plot armour": Godzilla's blasts barely scratch them.
- **Eject**: press **Shift** (the dismount key) in flight. You're thrown up and clear with Slow Falling as a
  parachute, and the plane **flies on by itself for 3 seconds** the way it was going. **Anything it touches in those
  3 seconds blows it up**: the ground, a building, water, a mob or a player, Godzilla (see Godzilla, above: while he
  breathes in, that brings him down). After the 3 seconds it **noses over into a dive** and blows up where it comes
  down. Either way it goes off as a crash does (a naval mine's blast and an explosion of power 12). Shift on the
  ground, or flying slower than it can stay up, just gets you out.
- Fly within 15 blocks of Godzilla and the plane detonates like a naval mine (the film's ending), and you bail
  out with Slow Falling as a parachute. **Burnt from his breath, he can be brought down by flying straight into his
  face** (see Godzilla, above).
- Crash into something at (near) full speed and it explodes on impact as big as **3 TNT** (a block-breaking
  explosion of power 12). You bail out and the explosion spares you. The blocks it blows up simply vanish:
  nothing drops, so the game doesn't slow down under a heap of items.
- Hit it like a boat: it rocks, and a few hits knock it back into its item (one hit in creative).
- **Multiplayer servers**: set `allow-flight=true` in `server.properties`, or flying players get kicked.

### Kawanishi H8K2 "Emily"

The Type 2 flying boat, from the owner's own Emily V2 model (tinted windows): 28 blocks long, 38 across her wings, about
8.5 high, 1,640 cubes, unchanged.

- **Getting one:** in the creative tab beside the Shinden, `/give @s godzillaminusone:emily`, or
  `/summon godzillaminusone:emily`. Crafted from a boat, two redstone blocks, two pistons and four iron blocks.
- **Putting her down:** right-click open water. She floats facing the way you look, a little further out if the shore's in
  the way. If there's no room, you're told and keep the item.
- **Aboard:** right-click her. The first aboard is the **pilot**, then co-pilot, electronics operator and rear observer.
  Only the pilot flies her.
- **Taking off:** hold **W**. She moves at once, rises onto her step as her flaps come down, lifts her nose, and is off the
  water by herself **12 seconds** later, at 24 blocks a second, about 145 blocks on. It goes by her speed: let go, brake
  or hit something and it takes longer.

| Key | |
|---|---|
| **W** / **S** | More power / less |
| **A** / **D** | Turn left / right (in the air she leans into it) |
| **Mouse up / down** | Her nose, once she's climbed for a few seconds |
| **R** | Cruise control: 67%, 55%, 45%, 35% of full throttle, then off. The Vehicle Action key |
| **Left Control** (hold) | Look round freely, behind her too: she flies on as she was, and A and D still steer. The Shinden's Free Look key |
| **Left Shift** | Get out |
| **F5** | Change the view (you start in third person, 31 blocks back) |

- **Flying:** W takes her up to 48 blocks a second, about 22 seconds after starting. Let go and she settles at 32. Under 20
  she loses lift, drops her nose and sinks: give her power. Look level and she holds her height.
- **Cruise control:** in the air, she holds the setting by herself: 32.2 blocks a second at 67%, 26.4 at 55%, 21.6 at 45%
  and 16.8 at 35% (her flaps out, so she doesn't sink). W overrides it for as long as you hold it; S, or touching down,
  switches it off.
- **Coming down:** ease off, nose down a little, onto water. Her flaps come down by themselves, she runs on and floats.
- **Running into things** costs her speed and health (200 to start with) but never breaks a block. At no health she blows
  up, and her crew are thrown clear. Empty, a few blows knock her back into her item.
- **Instruments** for the pilot: speed, rpm, altitude, throttle, what she's doing, and how near she is to taking off.
  Hidden by F1, or `emilyEnableHUD`.
- **Settings:** her flying is in the common config's `emily` section; the camera, spray, sounds and instruments in the
  client's ([CONFIGURATION.md](docs/v0.2.0/CONFIGURATION.md)).
- **Her sounds are synthesized.** To use recordings, replace the nine `sounds/emily_*.ogg` files, listed at the top of
  `tools/make_emily_assets.py`.

#### Godzilla Minus Zero comes after her

Park her on the sea with someone aboard and a living Godzilla Minus Zero within a radar's range (600 blocks), and he
slips under water and lies in wait 12 blocks behind her tail. He can't be seen, heard or hurt there, but a **Monster
Radar still finds him**. He stays put until the pilot presses **W**. If everyone gets out first, he goes back to what he
was doing.

Then he comes, on her tail the whole way. His fins cut up through the water, he breaches, throws himself down on his
chest and swims after her in a bank of mist as high as his fins, about 8 blocks behind her. Her takeoff run is 26 seconds
with him behind her, not 12.

- **Hold W from start to finish** and his jaws close about 2 blocks short of her tail as she climbs away.
- **Let up even for a moment** and he has her. Stopping doesn't call him off. She breaks up in his jaws, and her crew are
  thrown clear, badly hurt.
- **Once she's away** he goes on after her, wherever she flies, as fast as she does at 67% throttle. Over that she leaves
  him behind; under it he's right below her, and if she comes down within his reach he tries for her again.
- **At land** he's himself again, on his feet and still after her. Back in deep water he takes up swimming after her.
- **King Ghidorah** within 160 blocks takes his mind off her, chase or no chase.
- **He forgets her** once nobody's aboard.
- **Where:** water at least 8 deep, about 60 blocks of it behind her, and room to take off ahead.
- **To see him** from her controls, press **F5** twice for the view from in front, or hold Left Control and look behind.
- **Settings:** the common config's `emily_chase` section has every time, distance and speed, the water, the shaking,
  whether he goes on after her, and whether she's destroyed and her crew killed. To make it easier, raise
  `emilyChaseNearMissClearance`.
- **Trying it out:** `/summon godzillaminusone:godzilla_minus_zero`, get in her, then `/godzilla emily start` (see
  [COMMANDS.md](docs/v0.2.0/COMMANDS.md#the-emily)). Pictures and figures are in
  [docs/v0.2.0/emily_chase](docs/v0.2.0/emily_chase/README.md).

### IJN Takao — Heavy Cruiser

The owner's own Takao V2.1 model, unchanged: 204 blocks long, 20.4 across, about 41 above the water and 8 below it, 3,619
cubes. Five twin turrets, ten barrels.

- **Getting her:** in the creative tab, `/give @s godzillaminusone:takao`, or `/summon godzillaminusone:takao`. Crafted from
  a boat, four iron blocks, two dispensers and two netherite ingots.
- **Putting her down:** right-click a big stretch of water. She faces the way you look, beside you or ahead of you, wherever
  there's room. She needs about 9 blocks of water and nothing in her way (land, buildings, another ship); if there's nowhere,
  you're told and keep the item. She lies there, engines off and guns at rest, till she's sunk. She never despawns.
- **She moves with the waves**, gently: her bow up and down about a block, a degree or so of roll. `takaoWaveMotion` sets how
  much (0: none).
- **Aboard:** right-click her side. Twelve places: **captain**, **fire control**, **a gunner for each turret**, **navigation**
  and four more. The first aboard is the captain, on her bridge, and can sail and fight her alone. A turret with a gunner in it
  is that gunner's. **N** takes you to the next free place.
- **Her decks are solid**, under way too: walk about on the main deck and up on her bridge, and she carries you, turning
  with her. To climb, look up and walk into her side or a ladder.
- **Spawn eggs work aboard:** on her deck a small creature comes out where you click. A giant is put in the sea, the way you're
  looking, at least 45 blocks clear of her; from a seat too (with an egg in your hand, the right mouse button is the egg's).

| Key | |
|---|---|
| **R** | Engines on / off |
| **W** / **S** | Telegraph up / down a notch: full, three quarter, half, slow, dead slow, stop, and three astern. It stays where you leave it |
| **A** / **D** | Rudder |
| **X** | Telegraph to stop |
| **B** | Anchor |
| **G** | Targeting: hold fire, manual, automatic, Minus One only, Minus Zero only |
| **Right mouse** (hold) | Point the guns where you look (in manual) |
| **Left mouse** | Fire the turrets you've picked |
| **Space** | Broadside: every gun that bears |
| **1** to **5**, **6** | Pick a turret; all of them |
| **V** / **C** | Next camera / fire control |
| **Mouse wheel** | Nearer or further; in fire control, zoom (up to 10x) |
| **Left Control** (hold) | Look round, the guns and rudder as they were |
| **H** | Her horn |
| **N** | Next place |
| **Left Shift** | Get out |

  They're under Options, Controls, Godzilla Minus One, and only count aboard her.
- **She handles like 200 metres of steel:** 30 seconds and about 240 blocks from rest to her full 16 blocks a second, about 40
  to stop by herself (less full astern). Full speed, hard over, half a circle takes a bit under a minute; slower, she turns
  slower, and at rest not at all. She leans out of a turn and swings her stern.
- **Her guns** train at 18 degrees a second, each on its own, and only fire once they're on, loaded and **clear of her own
  bridge, funnels and other turrets**. On either beam all five bear; ahead only the forward ones, astern only the after
  ones. A broadside goes turret by turret, a quarter of a second apart, two shells each. They allow for how you're both
  moving, and take 8 seconds to load.
- **Her shells** fly 100 blocks a second. Each takes 0.5% of Godzilla Minus One's health off his body, 1% off his head and 1.5%
  in his open mouth; half that off Minus Zero. They never run out (`takaoUnlimitedAmmo`; off, she fires **Takao Naval
  Shells** out of her crew's pockets).
- **By themselves** they pick up the nearest Godzilla within 250 blocks and aim for his mouth, head, then chest. Turrets
  already round wait for those still coming, so they open with a whole broadside. They leave
  alone statues, a dead or sleeping Godzilla, one under water, and Minus Zero lying in wait for an Emily or chasing her.
- **He fights back:** shelled, he comes for her with his jaws, claws and tail, and, once he's had enough, his **atomic
  breath**. `takaoGodzillaRetaliation` turns that off.
- **Damage:** her hull has 5,000 health, over seven regions; each turret has 350 of its own. Hurt engines slow her, then fail;
  a wrecked turret hangs there smoking; she burns, lists and settles as it gets worse. Nothing repairs her.
- **Sunk**, she goes down in 30 seconds, towards where she's hurt. **An atomic breath** from either Godzilla tears her apart
  in 10. Either way whoever's aboard is put off her first; but the breath's blast can still kill those near it.
- **Five cameras:** behind her (where you start), the bridge, broadside on, fire control, and over the turret you've picked.
- **Settings:** the `takao` sections of the common config (her figures) and the client's (spray, smoke, shaking, instruments,
  volume): [CONFIGURATION.md](docs/v0.2.0/CONFIGURATION.md). F1 or `takaoHUD` hides her instruments.
- **Her sounds are stand-ins** from the game itself. The recordings to supply are listed in
  [docs/v0.2.0/takao](docs/v0.2.0/takao/README.md#sounds-to-supply), with pictures of her.

### Godzilla Minus One and the Takao

About 95 seconds, all of it going on around you: nobody's camera is taken, nobody's held still, and you can sail and shoot the
whole time. Neither he nor she can be brought down before the end of it, though everything that hits them shows.

- **To bring it on:** out at sea with him after you (in the Shinsei Maru, say), get a **naval mine in his mouth** and **shoot it
  there yourself**. His jaw's blown off and grows back as ever; **once it's whole**, it begins. Not from a Remote Detonator, a
  mine beside him, a wound, or Minus Zero. The mine always leaves him alive for it (at least a twentieth of his health), and it
  takes the place of his last stand.
- **It needs open sea:** about 12 blocks of water or more under her whole way, some 300 blocks of it to one side of him as he
  faces you. She never comes from behind him: if there's no room for her at either side, he does what he always did.
- **Once for each Godzilla** (`triggerOncePerGodzilla`), or till `/godzilla takao reset`.

| | |
|---|---|
| 0:00 | He comes up behind the boat, and looks at you |
| 0:06 | He roars. At 0:10.7 **a shell on the side of his neck cuts it off** |
| 0:12 | The Takao, in **from his side**: some 300 blocks off as it began, she's turned as she came and lies abreast of him, 110 blocks and more away. Broadside after broadside, the sea thrown up round him. He sinks |
| 0:23 | Under the water, to her. His fins show for a moment |
| 0:36 | He breaches beside her bridge, takes hold of her, and she leans over under him |
| 0:38 | **Hauling himself up her side, he roars at once**, a second and different roar, for 4 seconds |
| 0:42 | **Then** his fist, down through her bridge and her deck |
| 0:47 | Her guns that are left turn on him, and go off in his face |
| 0:54 | He falls back into the sea, and the wave of it goes over her |
| 0:59 | **Six seconds under the water**, and nothing to be seen of him |
| 1:05 | **The sea under her lights up blue** |
| 1:09 | His breath, from right under her, through her and up into the sky; and she blows up: pieces of her everywhere, smoke rolling out over the sea and a black tower of it going up |
| 1:15 | Smoke, fires and wreckage on the water, and his head coming up in it, burnt black and smoking |
| 1:23 | His last roar, 8 seconds, heard 500 blocks off |
| 1:31 | He goes under, and leaves you be for two minutes. His burns heal as he goes |

- **The Shinsei Maru and whoever's aboard** come to no harm from it (`protectEncounterShinseiMaru`). Anyone else within 45
  blocks of the explosion does (`explosionPlayerDamage`). It breaks no blocks unless you turn `explosionTerrainDamage` on.
- **Her part's played by a Takao of its own**, gone at the end. Yours is never taken (`useNearbyEmptyTakao` lets it take an
  empty one), and works as it always has.
- **To film it:** `/godzilla takao start` near him in deep, open water, and `/godzilla takao reset` to have it again. `phase`,
  `testroar`, `debug` and the rest are in [COMMANDS.md](docs/v0.2.0/COMMANDS.md#godzilla-minus-one-and-the-takao).
- **Settings:** the `takao_encounter` section of the common config. How long he waits under water is `underwaterWaitDuration`; the
  pieces of her, `explosionDebrisPieces`. If the smoke's too much for your computer, turn `particleDensity` down.
- **Pictures** from the game: [docs/v0.2.0/takao_battle](docs/v0.2.0/takao_battle/README.md).

### Godzilla Minus Zero and King Ghidorah

Two scenes, both in the world itself: you can walk, fly and film round them as you like.

- **The first time they meet** (46 seconds): roars, Godzilla's whole charge from his tail to his neck, King Ghidorah's dodge in the
  air, and the breath going off above the clouds. It begins by itself when they're within 256 blocks of each other on open, fairly level
  ground, both done with their entrances: once for each pair.
- **The end of round one** (27 seconds): Godzilla down to 10 % of his health, King Ghidorah holds him from behind and finishes him with
  two beams. Then he lies there for his minute, and gets up again as before.
- **To film them:** `/godzilla firstcontact start` and `/godzilla roundone start`; `reset` to have them again
  ([COMMANDS.md](docs/v0.2.0/COMMANDS.md#godzilla-minus-zeros-scenes-with-king-ghidorah)). A storm (`/godzilla ghidorah storm start`)
  gives the breath clouds to go through.
- **Settings:** `first_contact` and `king_ghidorah_round_one` in the common config.

### Naval Mine

- Floats on water; can be leashed and towed.
- Hitting it by hand (or with a tool) doesn't hurt it: it rocks with a clank, and **four hits knock it loose**
  into its item so you can pick it back up (one hit in creative).
- Anything else that damages it sets it off: arrows, explosions, fire, Godzilla's footsteps, his radiation.
- **Found in chests**, as the same naval mine item the recipe makes (`godzillaminusone:naval_mine_spawn_egg`,
  "Spawn Naval Mine": use it to put a mine down), on top of the chests' usual loot (a global loot modifier: nothing
  is taken out):

  | Chest | Chance a chest has them | How many |
  | --- | --- | --- |
  | End city treasure | 25% | 1 to 3 |
  | Nether fortress | 15% | 1 to 3 |
  | Ancient city | 20% | 1 to 3 |

  1 six times in ten, 2 three times, 3 once (so a 3 is in 2.5% of end city chests, 1.5% of fortress chests and 2% of
  ancient city chests). The chances and the 6:3:1 weights are in `data/godzillaminusone/loot_modifiers/*.json` (a
  datapack can override them). It can still be crafted.
- **Remote Detonator** (a lightning rod on top as the antenna / iron ingot, redstone, iron ingot / iron ingot,
  stone button, iron ingot): point it at a naval mine up to 160 blocks away and right-click, and it goes off.
  Blast radius 30: stand well back.

### Odo Island Monster

- Godzilla's first form from Odo Island: Monster122's Godzillasaurus, **14 blocks tall** and 29 long. Crouched and leaning forward on huge bent legs, head held low in front on a thick curved neck, clawed
  hands hanging, a long tail behind, jagged plates rising high over his back, and a grey and brown scaly hide.
  His walk, roar, two bites (one with a swipe of his arm), stomp and burnt pose are the add-on's animations.
- **He hunts.** Left alone he wanders, looks about him and noses round. He sees you further off in the light, in front of him and on the run, and
  less in the dark, crouched, behind cover or off to one side; behind him, not at all. He hears steps (not a crouching player's), doors, blocks
  broken and placed, guns, engines and explosions, and walls muffle them. He may stop and stare, come to look, creep up on you, or charge.
- **He can lose you.** Out of his sight he knows no more than where he last saw or heard you. He goes there and searches for 15 to 30 seconds.
- **His jaws and his foot hurt what they touch,** once, as they land, never through a wall. On foot you can dodge: he's committed half way into a
  bite, and misjudges about one in ten. Now and then he **picks someone up and throws them** nine blocks.
- **Settings:** the `odo_island_monster` section of the config, and two pages of the settings screen.
- **Buildings don't stop him.** Whatever is built in his way gives as he walks into it (brick, stone bricks, deepslate
  bricks and tiles, polished stone, concrete, iron..., anything short of obsidian; not the ground: rock and earth as
  the world made them, which he climbs). Going for someone with a building between them, if he makes no headway for 2
  seconds he tears it down towards them, and **up against a wall he bites into it: his bite bites through whatever is
  built where his jaws close.** (Before, polished stone and deepslate counted as rock to him, and harder blocks such as
  deepslate bricks didn't give at all, so he stood stuck behind them.)
- **Lit by a searchlight someone is working, he goes for the light**: he whips round to it, rears up roaring with his
  arms out (`animation.odo.light_reaction`), then drops his head and charges
  it, bites or stomps it to pieces (glass shattering, the iron frame clanging down). Then **he hunts whoever was
  working it, but he doesn't know where they are**: he searches round where they were (for 45 seconds), stopping to
  look about him, until he sees them (or they hit him). If the searchlight is up on or inside a building, he
  **tears through the building** to get at it (whatever it's made of), and brings down what it stands on, the light
  coming down with it. Blocked short of it (a wall, a building, a cliff), he **tears through whatever's in the way**
  from wherever he's stuck; if after 30 seconds nothing he can break gets him to it (up a natural cliff, say), he
  gives up on the light and goes looking for whoever was working it instead, so he never stands stuck. A player who comes
  close (12 blocks) while he's after the light draws him off it, onto them. A searchlight sweeping on its own
  doesn't bother him.
- **Spotted, he goes into a frenzy**: seen by a player (a player looking at him
  from up to 64 blocks away, or one he makes out for himself), or hurt by one, he roars and comes for them: a third
  faster, biting and stomping 60% harder and twice as often, crashing through wooden doors too, and he
  doesn't let up for 90 seconds while he can find them. **Once he's killed a player, he calms down** and
  goes back to wandering.
- **As hard to kill as the Wither**: its 300 health and armour 4 (0.1.0's 600 and 16 gone). **Down to a quarter of
  his health he gives up**: he runs for the sea (the nearest open water 4 blocks deep or more, the sea before a
  pond), wades in, goes under and is gone; with no sea near, he runs from whoever's about and is gone once nobody's
  within 64 blocks (a minute at most).
- **His sounds** (each played once per event, from the server so everyone in range hears the right one): his roar
  (`odo.roar`), his shriek when a searchlight catches him (`odo.spotted`, in place of that roar), his arrival cry when
  he spawns (`odo.spawn`, heard ~64 blocks round, on its own: the old vanilla-timed growl straight after spawning is
  gone, and he doesn't roar over it for its first 4 seconds), his bite (`odo.bite`, as the jaws close), his cry when the nuclear
  bomb burns him (`odo.nuked`), and a distant roar (`odo.roar_far`) for anyone 100 blocks or more away when he roars
  or shrieks (out to 400 blocks).
- His spawn egg is an ordinary vanilla-style egg in his grey-brown and dark brown.
- **Nuke him** with a Nuclear Bomb and he doesn't die: he collapses, **burnt to a crisp**, the embers in his
  hide slowly going out. Nothing can hurt him while he lies there. **Three minutes later he rises again as
  Godzilla.** (Godzilla's own atomic breath just kills him.)

### Hazmat suit

- Four pieces: **Hazmat Hood**, **Hazmat Suit**, **Hazmat Trousers** and **Hazmat Boots** (in the mod's creative tab).
  Worn, it's a detailed blue chemical-protection suit after your reference: a blue hood and coverall with a zip down
  the front and seams, a black full-face mask with a big visor (reflections on it) and a respirator with its filter
  and valve at the chin, a black harness (shoulder straps, chest strap, belt and buckle) with a **yellow gas detector**
  and a **round pressure gauge** on it and an air hose, **two white air cylinders on the back** with **red diamond
  labels**, their valves and manifold, black rubber gloves to mid-forearm, and black rubber boots with yellow-green
  soles; worn and dirty, grimier low down. (A GeckoLib armour model: `tools/make_hazmat.py` builds it.)
- **Wear all four and radiation can't touch you**: Godzilla's aura and fallout don't give you Radiation, any you had
  washes off as soon as the suit is complete, and radiation damage (the heat of his charge too) doesn't hurt you.
- Armour about as good as leather (1, 3, 2, 1), as durable as iron. Recipes: hood: blue wool round a glass pane,
  charcoal under it (`BBB / BGB / _C_`); suit: `B_B / IKI / BBB` (blue wool, iron ingots, black wool); trousers:
  blue wool as leggings; boots: `K_K / S_S` (black wool, slime balls).

### Searchlight

- Crafted from iron ingots, glass, a redstone lamp and iron blocks (iron ingot, glass, iron ingot / iron
  ingot, redstone lamp, iron ingot / three iron blocks). Right-click the ground to set it up facing the way
  you look.
- The beam is a shaft of light: a soft glow as wide as the cone round a brighter core, fading with distance, with a
  pool of light picked out block by block where it lands. Each stretch of it is drawn facing you; seen down its
  length (as its operator does, or from behind them) the far part fades out, so it doesn't pile up into a glare in
  the middle of the view, and it fades where it passes right by the camera. **Those fades narrow the beam as well as
  dimming it, down to nothing**, and far off it fades into the fog with what it lights (the pool too: it no longer
  hangs in the fog on its own). That's for **shader packs** (Iris / Oculus), which draw it their own way and can
  ignore how see-through it is: then only its shape fades it, and that's what left a thin line in the middle of the
  screen and pools of light in the sky. With a shader pack on, it fades into the fog sooner. It's drawn after water and ice and never
  hides them: looking at it over the sea or through ice you don't see straight through to what's under the water.
  It ends at the surface of water, and lights up the surface there.
- **Mobs in the beam are lit up** where it reaches them, anywhere along it (not just where it lands): inside the cone,
  short of where it lands and with nothing solid between them and the lens, they're drawn as lit by a bright light
  (brightest near the lamp and on the beam's axis), never darker than the world has them. No glowing outline: they
  just stand in the light. Behind a wall, beside the beam or past where it lands they stay as dark as the night; move
  the beam off them or switch the lamp off and they go dark again within a few ticks. (Every player's game works this
  out from the searchlights it sees, so everyone sees the same.)
- **Left alone it sweeps round on its own**, like the hand of a clock, a full turn every 40 seconds, at the tilt it
  was left at, throwing a white beam.
- Right-click it to sit at it: the lamp turns and tilts with where you look (the beam keeps up with your view
  exactly, in first or third person). The beam reaches 160 blocks. Press
  **R** ("Vehicle Action" in Controls) to switch the lamp **off**, and again to switch it on; it stays as you left
  it. It widens as it goes and lights up **a wide pool** where it lands: a bright
  spot 10 to 25 blocks across (wider the further it reaches) on whatever it hits, lit by a ring of light
  sources up to 7 blocks out. Sneak to get off.
- An Odo Island Monster caught in the beam while you're working it comes for the light, smashes it and then
  comes for you (see above).
- Hit it like a boat to knock it back into its item.

### Shinsei Maru

- The film's small wooden minesweeper (a converted fishing boat), **15.4 blocks long and 3.2 wide**, remodelled after
  the film: a high, raked bow over an open foredeck with a **rust-red drum** on it; a narrow, boxy **wheelhouse and
  cabin** with a side passage either side, a row of windows forward under a shallow roof overhang, the roof a railed
  **observation platform** with a lamp; a single thin **mast** with a crosspiece and stays, and a separate, sooty
  **exhaust pipe**; behind the cabin a low, open working area with the **machine gun on a raised platform**, the
  stern lower still and open to the water, a **curved lifting arm** on her port quarter and the **naval mines** she
  carries low on her starboard quarter. Her hull is dark, weathered planking that sweeps up to the bow, flaring out
  above the water and tucked in below it, a darker damp band at the waterline, her name faded on her bow.
  Crafted from a boat with five dark oak planks under it and an iron ingot on top (iron ingot in the top middle /
  planks, boat, planks / three planks). Use it on water to put her in, facing the way you look. Boats already in a
  world keep their mines, and simply take the new shape.
- **You can walk on all her decks** without falling through, each at its own height: the foredeck, the side
  passages beside the cabin (room for a player to walk them), the cabin roof, the aft working deck, the gun platform
  and the low stern. They're tiled with small solid sections that overlap, so there's deck under you whichever way
  she's heading and while she turns (checked at 16 headings by the game tests). Standing on her, you're carried along
  as she moves and turns; if she moves into you, you're pushed out (onto her deck if you're nearly up there).
- **Boarding ladders** on both sides, just aft of the cabin, and one up the back of the cabin to its roof (port of
  the middle): walk or swim into one to climb it (sneak to hold on).
- **Two stations.** Right-click her **after part** (the gun platform or the stern) to take the **Type 93 13 mm
  machine gun**; right-click her **anywhere else** to take the **wheel**, inside the wheelhouse close behind its
  forward windows, and the mines. Only the gunner works the gun. **The crew stand**: the helmsman at the wheel,
  looking out over the bow and the drum through the middle window (no mullion in the middle of the view), the gunner
  behind the gun on its platform, at its grips, **going round its pedestal with it** as it turns. Getting off, the
  helmsman steps out of the wheelhouse door onto the starboard side deck; the gunner stays where he stood. **Taking
  the wheel, the view goes to third person at once**, the camera pulled back (18 blocks from her middle) so **all of
  her is in the picture**, stem to stern and keel to masthead, whichever way you look, and kept above the water. **You look round her freely;
  your character faces her bow all the while**;
  back to first person when you leave the wheel. F5 still works at the wheel (first person: the view out of the
  wheelhouse windows). At the wheel: **W** ahead, **S** astern, **A/D** steer; she moves the way her bow points. Flat out she's **exactly as fast
  as Godzilla swims after her** (8.26 blocks a second): with him right behind her in open water, the gap between them
  holds for twenty seconds flat out (a game test, and the in-game chase check).
- **The gun points aft** and swings 135 degrees either way: the gunner aims it by looking (the rounds come from its
  muzzle wherever it points, across her own decks too), and it's **automatic**: hold right-click and it keeps firing
  (nearly seven rounds a second), the helmsman steering at full speed meanwhile. A round **sets off a naval mine** it hits.
- **Full ahead**: once she's been flat out for a second (holding W), **sneak to let go of the wheel and she holds her
  course full ahead** with nobody at the wheel, and **you go straight to the gun** (if it's free) to fire as she
  runs. Take the wheel again to steer her; she gives up her course if she runs aground or into something, or if
  nobody's aboard her for 10 seconds.
- **Naval mines**: sneak and right-click her to open her **hold** (9 slots, naval mines only), or right-click her
  with a naval mine in hand to load it. Up to three show on her stern deck. The helmsman presses **R** ("Vehicle
  Action" in Controls) to **drop one over the stern**, one a press, with the gun manned or not: it goes into the
  water just behind her stern (turning too), floats there, and goes off when Godzilla comes near (his radiation
  sets it off), like the film's mine dragged into his mouth.
- **She sits steady on the water**: no bobbing of her own, with or without Physics Mod. Physics Mod moves entities on
  its waves itself, as it draws them (see **Physics Mod** below): she's drawn like any other entity, so wherever its
  ocean is running it should carry her as it does a vanilla boat; her decks (what you stand on) stay level, as a
  vanilla boat's do. That last part hasn't been seen working: in CI's game its ocean never came up (see below).
- **Her motor**: under way you hear her old diesel chug, quietly, a little louder and higher as she picks up speed;
  it fades in as she gets going and out as she stops, one seamless loop per boat (a sound made for this mod by
  `tools/make_sounds.py`, not a recording). Her exhaust pipe smokes (a wisp now and then idling, more under way), and
  under way she throws up a bow wave and leaves a wake.
- Hit her like a boat to knock her back into her item, mines and all (one hit in creative). Explosions and
  Godzilla smash her to matchwood, throwing the crew in the water.

### Tank

![The tank](docs/tank_preview.png)

- A **T-90A** main battle tank in **greyish white**, at its real size (about 7 blocks long without the gun, 3.6
  wide): MCSP's model (see **Credits**), its olive paint repainted by `tools/make_tank.py`. Its turret turns, its gun
  tilts and kicks back when it fires, its wheels turn and its **tracks run round them** as it drives (each side as far
  as it goes: turning on the spot, one forwards and the other back). Get one from its egg (`T-90A Tank`, in the
  mod's tab; crafted from an iron ingot in the top right / iron block, TNT, iron block / three chains) or
  `/summon godzillaminusone:tank`.
- **A vehicle to drive**: right-click it to climb into the commander's hatch (sneak to get out). **W/S** drive it
  forwards and back, **A/D** turn it on its tracks, the **turret and the gun follow where you look** (the gun from 9
  degrees down to 35 up), and **right-click fires** the main gun: a shell every 2 seconds (hold it to keep firing),
  with **its own gunshot** (the tank firing sound supplied by the mod's owner; a tank on its own fires with it too).
  You see it from behind (third person, pulled back to frame it), back to first person when you get out.
- **A mob of its own**, with nobody in it: it hunts **Godzilla Minus One, Godzilla Minus Zero, King Ghidorah and
  Ghidorah** within 128 blocks. Further off than **50 blocks** it drives in on them (round what's in the way where it
  can), stopping at about 45; from **40 to 50 blocks** it holds its ground and fires (a shell every 3 seconds, the
  gun aimed as high up the monster as it goes); and when one comes closer than **15 blocks** it **backs away,
  firing still**, until it's 20 off. (Distances are to the near side of the monster: they're as big as they are.)
- **It guards people and villagers**: with no monster about, it fires on hostile mobs within 32 blocks (neutral ones
  once they're angry) and on anything going for a player, a villager or an iron golem. It **never turns on a player
  or a villager**, whatever they do to it; its shells go through people, villagers, iron golems and pets as if they
  weren't there (a player's shells hit anyone but the tank).
- **Its shells** fly straight and fast (5 blocks a tick) and burst on what they hit (**an explosion**: a flash and a
  ball of fire, embers, then **little puffs of smoke** drifting up from where it hit for a few seconds; bigger on one of
  the monsters, to be seen against them), breaking nothing: one takes
  **1/500 of a monster's health** (through its armour; Ghidorah, once down to half, shrugs them off as it does every
  shot); anything else takes 30, and hostile mobs close by some of the blast.
- **The monsters wreck it at once**: any blow of theirs (or of a player playing one), being in Godzilla's stomping
  radius as he walks, or one of them walking into it blows it up on the spot (**an explosion**, a big ball of fire,
  then little puffs of smoke; its burnt-out wreck smoulders for 3 seconds and is gone), and it's lost. The monsters go for
  tanks as they do iron golems (and for one that shells them). **For a player it takes a few blows**: 40 health, no
  armour (six from a diamond sword, five from netherite; one in creative). Broken up by a player, it drops its egg
  back, as a boat does itself. Fire, lava, falls, drowning and Godzilla's radiation don't hurt it.
- **Godzilla Minus One answers them.** Once tanks' shells have brought him down to **3/4 of his health**, he turns on
  them and fires his **atomic breath where they're stationed** (at the tank nearest the middle of those round the one
  that fired; his breath, and its blast, wreck every tank they reach), whatever he was doing and however soon after his
  last breath. Once a life (again only once he's healed whole). Minus Zero doesn't do this.

### Monster Radar

- Crafted from a compass (middle), a glass pane (top), redstone either side and iron ingots round it. **Held** (either
  hand), its light shows how close the nearest **Godzilla** (Minus One or Minus Zero) or **Ghidorah** (the wyvern or
  King Ghidorah) is: **green** far off (or none about), **yellow** getting close (within 400 blocks), **red** within
  **150 blocks**; which one and how many blocks off show over the hotbar, and it beeps as one comes into the red.
  Worked out by the server from every monster in the loaded world, not only those in sight. Change the distances in
  the config (`radarRedDistance`, `radarYellowDistance`).

### Nuclear Bomb

- Crafted from netherite ingots in the corners, TNT on the sides and a nether star in the middle.
- Use it while looking at a spot up to 256 blocks away: a bomb is dropped from high above it, marked by a red
  flare and a column of smoke. Everyone nearby gets a countdown and hears an **air-raid siren**, the only
  sound until it lands; it **falls for 20 seconds**, then goes off like Godzilla's atomic blast (same kill radius, radiation, crater and
  mushroom cloud; see the atomic blast options in the config). It goes off early if it hits something on the
  way down, such as a roof. Stand well back: the kill radius is 64 blocks by default.

### The atomic blast

Godzilla's atomic breath landing and the nuclear bomb make the same blast. Its damage, crater and flattening all
happen at the moment of impact. What you see unfolds like the Ginza blast in the film, anchored to ground zero,
the same size seen from anywhere (whatever Godzilla's size):

| Stage | Default timing (from the impact) | What you see |
| --- | --- | --- |
| Flash | 0 to 1.5 s | A white-hot core swelling in a moment into a pale yellow glare that whites out your view, then dying away; the sky lights up like lightning. |
| Fireball | 0 to 4 s | A ragged, blazing ball, white-hot, then yellow and orange, swelling to about 70 blocks and starting to rise. A ring of mist races out through the air and is gone within 3 seconds. |
| Dust wave | 0 to 8 s | A wall of dust rolling out over the ground (over hills and into valleys), fast, then slowing, out to about 230 blocks, leaving a haze behind it as it passes. |
| Column | from 1 s | As the glare fades, a thick, lumpy column of smoke rises under the fireball, its foot lost in the dust churned up round it. |
| Cap | up to 30 s | The fireball spreads into a broad, heavy cap, rolling over on itself: charcoal, grey and dirty brown, lighter billows on top, dark underneath, glowing orange only low down while it's hot. About 250 blocks tall and 290 across, its stem about 70 thick. |
| Cooling | glow out by 30 s | The fire inside dies out well before the smoke. Black rain falls from the cloud from about 6 seconds after the blast, for as long as it towers overhead (`enableBlackRain`, `enableAtomicBreathBlackRain` in the client settings). |
| Mature cloud | 30 to 90 s | It towers over ground zero, still slowly rising, spreading and rolling over. |
| Breaking up | 90 to 180 s | The cap broadens and softens, its outer billows thin away first, then its heart and the stem break up and drift, leaving scattered smoke and ground haze that fade last. (Longer than in the film, so it can be seen.) |

All of these are settings (see **Configuration**). The timings are a proposal for the film's sequence at a playable
pace, not measured from the film. You see the blast from up to 1024 blocks away and as far as your view reaches
(four times your render distance), through the fog.

### Godzilla statues (for thumbnails)

Godzilla frozen in poses from the film's posters. They never spawn on their own and have no spawn egg: make
them with `/summon`. A new statue turns to face you; it holds still (in mid-air too), does nothing and can't be
hurt. Hit it in creative mode, or `/kill` it, to remove it.

| Pose | Command |
| --- | --- |
| Roaring, one arm flung out, the glowing tail raised high round his side | `/summon godzillaminusone:godzilla_pose_charging_roar` |
| The tail swung round in front of him, its tip rising | `/summon godzillaminusone:godzilla_pose_tail_whip` |
| Roaring up at the sky, arms spread | `/summon godzillaminusone:godzilla_pose_sky_roar` |
| The 70th anniversary poster: braced in a low crouch, snarling down at you with his mouth lit blue, his left hand reaching forward with its claws turned up, every dorsal plate aglow and the tail rising behind him in a tall J | `/summon godzillaminusone:godzilla_pose_poster_snarl` |
| Turned three-quarters to your left, knees bent, growling, the near arm in front of his chest, the tail swept round in front of his legs and curling up in a broad open hook (unlit) | `/summon godzillaminusone:godzilla_pose_tail_hook` |
| Hunched snarl: almost square on, leaning forward, shoulders hunched up and forward and his head lowered between them, snout a little down, jaw slightly open; his right arm (on your left) bent with the claw forward at the bottom of his chest, his left (on your right) lower and further out with the claw open and angled down; left foot forward, knees bent (unlit) | `/summon godzillaminusone:godzilla_pose_hunched_snarl` |

**Screenshotting the hunched snarl** (`docs/hunched_snarl_preview.png` is the model as the mod draws it, from the
mod's files, and the in-game check below takes the same picture in the game): below his chest, almost square on,
looking up, tight on his head, shoulders, chest and both claws. In creative mode, on open flat ground:

1. `/summon godzillaminusone:godzilla_pose_hunched_snarl ~ ~ ~ {Rotation:[0f,0f]}` (he faces south)
2. Double-tap jump to fly, then, without moving from where you summoned him:
   `/tp @s ~-2.4 ~13.1 ~35.2 facing ~ ~29.8 ~` (your eyes 35 blocks in front of him, 15 up, a little to his right,
   looking at the middle of his chest)
3. Options: FOV **45**, and in Accessibility Settings **FOV Effects 0%** (flying widens the view otherwise); a 16:9
   window (1280×720, say); **F1** to hide the HUD, **F2** for the screenshot.

He holds perfectly still (no idle, no AI, no head turning), so you can take your time.

### King Ghidorah statues

Posed the same way (`/summon` only; they turn to face you; creative-hit or `/kill` to remove), the poses built by
`tools/make_ghidorah.py` (King Ghidorah's) and `tools/grapple_pose.py` (the grapple, both of them):

| Pose | Command |
| --- | --- |
| **Airborne attack**: hovering, his chest pitched forward and his wings raised high in a broad V; his three necks each their own way: the middle one rearing up and curling over and down, his right (on your left) stretched low and out, **firing a gravity beam**, his left (on your right) in a high arch with its head hooked down; every mouth open; his legs bent and spread, talons hanging; both tails trailing below in sweeping curves. He hovers on his own, his tails' tips clear of the ground: summon him where you stand | `/summon godzillaminusone:king_ghidorah_pose_air_attack` |
| **Grapple roar, Godzilla Minus Zero on his own**: his pose from the grapple below: turned a little aside, one arm raised, roaring up at the sky, his tail swept round | `/summon godzillaminusone:minus_zero_pose_grapple_roar` |
| **Grapple, King Ghidorah on his own**: his pose from the grapple below, his wings spread high and wide, his three heads each **firing its gravity beam** the way it faces | `/summon godzillaminusone:king_ghidorah_pose_grapple` |
| **Grapple, the two together**: Godzilla Minus Zero and King Ghidorah wrestling, King Ghidorah set in place behind Minus Zero and wrapped round him, his necks and tails coiled about him, his three beams blazing. One command makes both; removing Minus Zero removes King Ghidorah too | `/summon godzillaminusone:minus_zero_pose_grapple` |
| **Grapple 2, the two together without beams**: the same pose, both of them, but King Ghidorah's beams not firing (his half on its own: `godzillaminusone:king_ghidorah_pose_grapple2`) | `/summon godzillaminusone:minus_zero_pose_grapple2` |

The grapple's pose is the mod owner's, made in Blockbench (below) from a first version built to a description of the
1991 poster's composition.

![The three grapple statues](docs/grapple_poses_preview.png)

*The grapple's three statues from low down in front (tools/preview_grapple.py): Minus Zero's grapple roar, King
Ghidorah's grapple pose with his three beams, and the two together.*

**The grapple in Blockbench:** `docs/blockbench/` has the two together as one model, posed
(`tools/make_grapple_blockbench.py` makes it): open `godzilla_vs_king_ghidorah.geo.json` (File, Open Model), drag
`godzilla_vs_king_ghidorah.png` onto it, and in the Animate tab import `godzilla_vs_king_ghidorah.animation.json` and
pick its `grapple` animation. King Ghidorah's cubes are scaled to Minus Zero's units (the game draws them at different
scales) and stand where the statue sets him, under a bone of his own (`king_ghidorah`; his bones are named `kg_...`);
the two textures share one sheet. It's for Blockbench only: the mod draws each from its own files.

**Bringing a reworked pose back into the game:** save the project from Blockbench (File, Save Project As, a
`.bbmodel`), then `python3 tools/import_grapple_blockbench.py the.bbmodel` writes its pose to
`tools/grapple_pose_blockbench.json` (Blockbench's keyframes turned back the files' way round: rotation x and y and
position x negated; King Ghidorah's positions back in his own units), and `tools/make_minus_zero_animations.py` and
`tools/make_ghidorah.py` (its `pose_grapple`) take both halves from there: every bone's rotation, position and scale,
King Ghidorah's wing membranes refitted to his wings. Only the pose comes over (not cubes, texture, or where King
Ghidorah stands); his beams go the way his heads face.

As in the reference pictures, King Ghidorah's necks are the model's own length: they wind round as far as they reach.

To face a statue a given way, give it a rotation, e.g. `/summon godzillaminusone:godzilla_pose_sky_roar ~ ~ ~ {Rotation:[180f,0f]}`.
The poster snarl and the tail hook already stand turned within themselves (30 and 55 degrees), so that facing you they show you
the poster's angle: get down low in front of them and look up, as the posters' cameras do. Their feet, the poster
statue's fingers and tail tip, and the tail hook's far arm and where its tail joins him aren't in the pictures,
so those are made up to match.

### Ghidorah (the one-headed wyvern)

![Ghidorah: side, front three-quarter, ground level, flying](docs/ghidorah_preview.png)

A boss (`godzillaminusone:ghidorah`, its spawn egg in the mod's tab): a wyvern with one head on a long neck, horns swept
back, a hinged jaw with uneven teeth and a tongue, bronze scutes down its throat, wing-arms it walks on (their
membranes fold into pleats), two hind legs, a ridge of spines and a curling, thorny tail; charcoal and brown hide,
ash-beige wings, bone-grey horns and claws; its back whole from its shoulders to its hips, its spines standing on
it. Its model, texture and animations are generated by `tools/make_wyvern.py` (`geo/entity/ghidorah.geo.json` and
`animations/entity/ghidorah.animation.json` open in Blockbench as a GeckoLib model). Its wing membranes are stretched
over its wings as it's drawn, each frame (as King Ghidorah's are: below), so whatever it does, and as one animation
blends into the next, they stay on its wings.

**Its size.** Standing, it's 97.3 model units to the top of its head, drawn at 7.48x: **45.5 blocks**, the height
Godzilla Minus One is drawn at (his model measured the same way: 92.95 units at 7.83x, 45.49 blocks). That's a little
under the film's 50.1 m; `docs/ghidorah_scale.png` shows both side by side at the same scale with a 45.5- and a
50.1-block mark, and the client harness photographs them in game beside a 45-block gold column topped to 50 in red.
Flying, its wings span about 104 blocks.

![Ghidorah beside Godzilla Minus One](docs/ghidorah_scale.png)

- **Its meteor.** The first Ghidorah spawned in a world arrives in a meteor, once a world (the world remembers): 4 s
  falling at a slant from high behind it, its seams glowing; 2 s struck and
  embedded (a ring of dust, a thud, a crack of light, what's close flung back); 5 s breaking out (its claw through
  the front, a slab pulled away, its head, its throat, a foot, dragging itself free, its tail last); 3 s revealed,
  standing, wings thrown open, roaring with lightning in its jaws; then it takes off. It's held where it struck and
  can't be hurt meanwhile; your camera is yours throughout. Its progress is saved, so leaving and coming back neither
  restarts it nor brings a second.
- **What it hunts: players and villagers** it can see (not animals, not other mobs, not Godzilla, not players in
  creative). **A player who hits it** (claws, arrows, the spear, anything) **it goes after above all**, for as long as
  they're about.
- **On the ground and in the air.** What it's after on the ground, it **chases on foot**; if they get far off (beyond 90
  blocks, or up in the air), it **takes off after them**, flies to get **in front of them**, and **comes down there
  with a stomp, 8 blocks in front of them, facing them** (the ground shakes and what's close is pushed back; only right
  under it is anyone hurt). With no one about, it comes down of its own accord. How fast: **Boss Flight Speed**
  (config screen, or `bossFlightSpeedPercent`), read by the server every tick, so a change takes hold mid-flight.
- **Its feet and its body.** Walking, what a foot comes down on is crushed, small mobs beside it are pushed aside, and nothing small stops it. Its legs,
  chest, claws, neck and tail break what's built where they touch it (its wings only glass and leaves), and it lands through roofs, the harder the
  more it smashes. Never bedrock, nor anything with mobGriefing off.
- **After aircraft** (the Shinden, the Emily, and other mods' that carry a player in the air): it follows behind and bites at the tail, cuts in from
  the side, climbs and dives, flies beside the cockpit, follows low, and drops back to fire lightning ahead of where the aircraft's going. A bite
  damages the aircraft, not its pilot, and one doesn't bring down a healthy one. It loses you after 25 seconds out of its sight and hearing.
- **Its attacks**, each with its windup and cooldown: **lightning** from its mouth (a ray from its mouth the way its
  head is aimed, to the first thing or block in its way; an explosion there that breaks blocks only if `mobGriefing`
  is on; the beam drawn to it, **in the style of King Ghidorah's golden beams**, reaching over 200 blocks). Its lightning breath **recharges for 15 to 20 seconds** after each, on the ground and
  in the air alike (an attack pass made meanwhile is a fly-by), and **at a player on foot it's aimed true 85%
  of the time (`ghidorahAccuracyOnFoot`), and in a plane 35%, a miss going by 8 to 12 blocks clear of its wings**. On foot,
  otherwise it's aimed to miss: the beam comes down past them, **striking the ground 8 to 12 blocks to one side of
  them**, across the line of fire, clear of its blast (on the ground and from the air alike; other creatures it's
  aimed at, it aims true). Walking, its wing-arms keep to their stride (it walks on them): its walk is the server's
  say, so it never flickers between walking and standing. Its **bite** (it lands as its jaws close, where they close: ahead of it, never round its
  tail; on foot it reaches 38 blocks, `ghidorahBiteReach`, 30 to 45) and its **stomp** (round its right foot as it comes down: knocked flying, debris thrown up).
- **Half its health.** The blow that takes it to half stops at exactly half. While it's down, **arrows and guns
  can't hurt it** (anything the game counts as a projectile, any Projectile entity, this mod's Torrid and machine guns, and
  for gun mods: damage types named for bullets, guns or shots, and anything fired at it that's neither living nor an
  explosion; no gun mod is installed in this mod's test setups, so those last are matched by name and by what hit it,
  not tested against a particular mod). Blows still hurt it, as does the spear. If it's flying, it's forced down and crashes, leaving a crater and ruins round it; on
  the ground it's pinned struggling for 800 ticks counted from when it hits the ground (hitting it meanwhile doesn't
  start them again), then gets up with **a sixth of its health back** (half and a sixth) and takes off. Once it's up,
  everything hurts it again, guns included, and half its health brings it down again. Lost, it circles where it last
  had you, not back where it first came. (Before 0.2.0 it went back there, and could fly out past where the world
  ticks and hang still in the sky.)
- **The Lightning Rod Spear** (crafted from a lightning rod and two sticks, diagonally): a copper lightning rod on a dark
  shaft, **thrown like a trident, at anything** (hold use to draw it back, let go to throw). **Wherever it lands**
  (the ground, a wall, a creature: it wounds a creature as a trident would), **lightning strikes it there**: a real bolt
  (it hurts and sets fire as any does; as a lightning rod, the spear itself takes no harm from it or from fire). Then
  **it drops, to be picked up again**: off the creature it hit, or down out of a wall or ceiling it stuck in, to the
  ground below; in the ground it stays where it stuck. Walk over it to have it back (it never despawns). **Thrown at
  Ghidorah once it's brought down** (the blow that brings it down stops at exactly half its health, and it's held there
  as it struggles; any time it's at half or below), **it executes it**; at Ghidorah above half it glances off.
- **Its end.** The spear executes it (or anything else that kills it): it collapses where it is, and its corpse lies
  there, held, while lightning strikes it 5 to 10 times (how many and when chosen as it dies: the first in a moment
  or two, the last a minute after), with thunder and a flash over its wings and neck each time. At the last strike the
  corpse is gone and **King Ghidorah** stands there: exactly one, ever, from a corpse (the world remembers what rose
  from it). What rises is `ghidorahResurrectsAs`; if that isn't an entity in the game, the corpse waits (the log and
  nearby players are told) and rises once it's set right. Its schedule, immunity, phase and timers are saved with it,
  and its chunk is kept loaded until it's done.
- **Its transformation** (when King Ghidorah is what rises, and `ghidorahTransformation` is on, as it is unless you
  turn it off): that minute is no longer a corpse lying there and then King Ghidorah in its place. **It lies
  still for 10 seconds**, then **you watch it turn into him**, one model with both of them in it
  (`tools/make_transformation.py`), one body throughout: every part grows out of the one it hangs from, and the
  wyvern's hide rides on him till it's shed. (The times below are its animation's own: it's held at 4 s as it lies
  still, then goes on from 10 s. From its death to his standing there is 63 s.)
  - **0-10 s** it collapses (its own collapse), legs giving, chest, neck and head down, jaw slack, and lies still;
    each strike jerks it (shoulders, a wing lifting and dropping, its neck, claws, tail, its chest arching), each
    differently, and it goes still again between them;
  - **10-18 s** it stirs: its chest heaving unevenly, claws digging in, twitches through its legs and shoulders, its
    back arching, its wing fingers curling; a **golden glow** starts pulsing out from its chest under its scales,
    slow and faint, then quicker and brighter;
  - **18-28 s** his body swells inside it in uneven surges (chest, then belly, hips, legs, at different times), its hide
    splitting and **flaking away** (chest and shoulders first, then its neck, legs, tail and wings) on **his golden
    scales** underneath; its neck thickens into his center neck and its head becomes his center head;
  - **28-40 s** two lumps swell either side of its neck at its shoulders and **two new necks push out of them**, the
    left first and the right 1.8 s after (each its own way: the right bends out before it curls up), segment by segment,
    drooping under their own weight with their heads small, then their heads growing, their eyes lighting, shaking,
    snapping their jaws for the first time and lifting to look about; the center neck arches back at each surge and
    ends up rising above them;
  - **38-45 s** its tail thrashes, widens at the base and **splits into his two tails**, which swing apart, left and
    right;
  - **43-52 s** **his spikes come up along his back**, the biggest at his shoulders first, the smaller down to his
    hips; his **wings grow out from its wings** (shoulders, arms, fingers, the membranes stretched over them as they
    grow), trembling, half unfolding;
  - **52-60 s** he gets up: feet planted, legs straightening, hips and chest rising; his necks lift (center, left,
    right); his wings spread to their full span; he roars, his heads one after another; a last strike, and **he's
    King Ghidorah**, standing just as he was drawn, facing as it lay (no second entrance, no second roar).

  Its strikes are 10, at set moments of it (1.5, 10, 14, 20, 28, 30, 38, 43 and 48 s, and the last at 60), each at a
  surge of its growth. Its sounds are its own and his (its struggle cries, his rumbling, the earth cracking, his bite as each new head
  first snaps, his wing spread and his entrance roar), with the ground shaking around it at the big moments (out to
  160 blocks, more the closer you are: `ghidorahTransformationCameraShake`, `ghidorahTransformationCameraShakeIntensity`);
  golden sparks come off it as it glows, electricity crawls up its necks and along its back and wings, flakes of
  the old hide fall as each part is shed, and dust rises from under his feet as he stands. It can't be hurt and does
  nothing else meanwhile; **every client sees it at the same moment** (its clock is the ritual's, on the server: a
  player who comes along halfway through sees it from there), and it's saved with it (left and come back to, it goes
  on from where it was). With `ghidorahTransformation` off, or anything else rising, the ritual is as described above.

  **Then he makes for the nearest village** (`kingGhidorahDestroysNearestVillage`; within
  `villageSearchRadius`, 2000 blocks; or a settlement you've registered; a villager living a good way
  nearer than that comes first): he flies there, **turns his anti-gravity beams on it at once**, kills its villagers and
  breaks up its buildings, and goes on **to the next village, and the next**. Hurt him and he turns on
  you. If he flies out of where the world's running, he goes on anyway and waits over it until somebody's near.

  ![Ghidorah turning into King Ghidorah, 19 to 58 s on its animation's clock, from the side and the front (offline render)](docs/v0.2.0/ghidorah_transformation_one_body.webp)

  ![The same in the game, at 0, 10, 18, 28, 34, 40, 45, 52 and 58 s](docs/v0.2.0/ghidorah_transformation_in_game.webp)
- **Its sounds** are its own pack's (supplied by the mod's owner): its roar (and on getting up again after its
  struggle), its entrance roar (breaking out of its meteor, and rising again), its take-off roar, its lightning cry,
  its bite, and from a folder each: its **idle sounds** (on the ground), its **flight idle roars** (in the air), its
  **four steps** (walking, a step each time a foot comes down) and its **struggle** cries (pinned at half its health,
  brought down, hurt, and its last cry). Where there's a folder, it takes them **in turn**, one after another (1, 2, ...,
  1 again), each time it does that thing: never the same one twice running.

### Playing as Godzilla (Walkers / ReMorphed)

With [Walkers](https://www.curseforge.com/minecraft/mc-mods/woodwalkers) installed you can take Godzilla's shape:

- **Unlocking him**: with Walkers, hold its unlock key (**U**) while looking at him, or use
  `/walkers change2ndShape <player> godzillaminusone:godzilla` (then **G** switches to him and back); with
  ReMorphed, **bringing him down** counts as killing him (he never really dies) and unlocks his shape, or use
  `/remorphed addShape <player> godzillaminusone:godzilla`, then pick him from ReMorphed's menu.
- **Godzilla Minus Zero** too: bringing him down unlocks his shape in ReMorphed, or use
  `/remorphed addShape <player> godzillaminusone:godzilla_minus_zero` (Walkers:
  `/walkers change2ndShape <player> godzillaminusone:godzilla_minus_zero`). As him you're one and a half times Minus
  One's size, every move reaches one and a half times as far, his breath is **his breath with its second blast** (both blasts twice as big), and
  you have his **tail strike** (below).
- Walking as him, you **destroy what's built in your way, and trees, at any height**, and anything else at Y 60 or above (as he does:
  `walkBreaksFromY`), and **crush a footprint** where each foot comes down (`playerGodzillaBreaksBlocks`,
  `playerGodzillaFootprints`; also needs `breaksBlocks`, the `mobGriefing` gamerule and being allowed to build there). Charging the breath, his head follows
  where you look.
- As him you're always in **third person** (the camera pulled far enough back to show all of him; F5 still turns
  it round to face you), back to first person when you change back.
- **You never get stuck.** Press **M** ("Godzilla: Walk Through / Climb", rebindable) to switch between:
  - **Auto-Climb** (as you start out): you step straight up onto anything up to **20 blocks** high in your way (walls,
    roofs, ledges, cliffs), as a player steps up a slab (`playerGodzillaStepHeight`); and
  - **Walk Through**: you walk through anything, buildings and hills alike, still standing on the ground and falling as
    usual, never smothered inside a wall, and the camera doesn't get pulled in by the walls you're in.
  It's also on the config screen (**Played Godzilla: Auto-Climb / Walk Through**), and the list of moves in the corner
  shows which you're on. Your choice is kept (`playerGodzillaWalkThrough` in `config/godzillaminusone-client.toml`).
- As him, a small list of his moves and their keys sits in the **top left corner** of the screen:
  - **Z: Tail Whip**: the Godzilla -0.0 add-on's tail swipe, as the mob's: his whole body turning round on the foot he
    pivots on, his tail hitting what it's drawn going through (left and right by turns; your own view stays put),
  - **H: Scratch**, a claw swipe (right, then left),
  - **J: Bite**: his bite (rear back, lunge, jaws snap shut), with its sound (a swimming bite in the water),
  - **K: Roar**: weakens and slows everything within 48 blocks for 10 seconds,
  - **B: Atomic Breath**: the full charge, beam and nuclear blast where it lands (flattening too, with
    `mobGriefing`), then a **3 minute** recharge, counted down beside it (change it in the config: it's his
    breath interval). You stand rooted from the start of the charge until the roar after the beam is over, then
    you're free to move again.
  - **X: Tail Strike** (as Godzilla Minus Zero): the plate at the tip of his tail punches up and blazes blue for a
    second, then his tail swipe, the plate still lit, **twice as hard** as his tail whip: whatever it hits is destroyed, every block in its sweep
    too.
  - **N: Full Power Atomic Breath** (as Godzilla Minus Zero): every dorsal fin lit as he charges, one beam half as
    wide again, its blast 1.25 times his own (10 blocks deep at most), then his raw burns and scars (all there for 6 s, then healing); then
    **3 minutes** before another, counted down beside it (its own recharge: his ordinary breath, B, has its own).
    Rooted from the charge until the roar after the beam is over, as with B.
  - **Y: Stomp** (new in 0.2.0): one foot raised and brought down, right then left, hitting what's under it.
  - **I: Roar 2** (new in 0.2.0): as Minus One, **his entrance roar** (the one he rises out of the ground with); as
    Minus Zero, his challenge roar from the Godzilla -0.0 add-on. **O: Roar 3 (Dominance)**, as Minus Zero, his third.
    **K** is the first roar.
  - **M: Walk Through / Climb** (above).
  His **tail whip and scratch tear down what's built** (and the rest of the Building Blocks), as the mob's do.
- **Every move is also a command**, for whoever is playing as him: **`/godzilla tailstrike`** (Minus Zero's tail
  strike), **`/godzilla breath`** (the atomic breath: as Minus Zero, his special breath with its second blast),
  **`/godzilla fullpower`** (Minus Zero's Full Power Atomic Breath),
  `/godzilla tailwhip`, `/godzilla scratch`, `/godzilla bite`, `/godzilla roar`, `/godzilla stomp`, `/godzilla roar2`
  and `/godzilla roar3`. The same move as the key, with the
  same waits and recharge (and a message if you can't make it: not Godzilla, not Minus Zero, still busy, recharging).
  These are the defaults. All ten are ordinary key bindings: change them in **Options, Controls, Key Binds,
  Godzilla Minus One** ("Godzilla: Tail Whip", "Godzilla: Scratch", "Godzilla: Bite", "Godzilla: Roar",
  "Godzilla: Atomic Breath", "Godzilla Minus Zero: Tail Strike", "Godzilla Minus Zero: Full Power Atomic Breath",
  "Godzilla: Stomp", "Godzilla Minus Zero: Roar 2 (Challenge)", "Godzilla Minus Zero: Roar 3 (Dominance)"). They're saved with the rest of your controls (`options.txt`), there's no other key
  setting anywhere, and the list on screen shows whatever they're bound to. They only count while you're playing as
  Godzilla (whether Walkers or ReMorphed made you him), so as yourself those keys are free for anything else; and
  Controls marks one red if it shares a key with one of the game's own. (Before this version these five, the
  Shinden's Free Look and the Odo's Run worked on their default keys but weren't listed in Controls, so they couldn't
  be changed: they're all there now.)
- Moves are seen by everyone near you (multiplayer). Whatever interrupts you (changing back, dying, respawning,
  changing dimension, logging out) frees you: you're never left rooted.
- Walkers' own keys are G, U, V and R (its shape's ability). **R is also this mod's "Vehicle Action"** (the Shinsei
  Maru's mines, the searchlight's lamp); rebind one of them if you use both.

### Playing as King Ghidorah (Walkers / ReMorphed)

- **Take his shape as any other** (Walkers' menu, or ReMorphed's once you've brought him down: his death counts). The
  view switches to **third person**, pulled far back so **all of him, three heads, both tails and his wings spread,
  is in the picture**, and back to the view you had (first person, as a rule) when you change back.
- **His moves, on their own keys** (Options, Controls, Key Binds, Godzilla Minus One, "King Ghidorah: ..." to rebind;
  they only count while you're him, so they share Godzilla's keys), each also a command:

  | Key | Command | Move |
  |---|---|---|
  | **J** | `/kingghidorah bite` | A bite at what you look at, by the head on that side (the middle one straight ahead) |
  | **H** | `/kingghidorah stomp` | His stomp: what's round his foot struck and flung, the ground shaking, a footprint |
  | **Z** | `/kingghidorah tailwhip` | Both tails swung round behind him |
  | **K** | `/kingghidorah roar` | His roar, wings spread: what's near cowers; on the ground his roars alternate with Roar 2 (his necks collapsing, whipped up and thrown back, then all three lunging forward roaring) |
  | **B** | `/kingghidorah beam` | **Gravity beams** from all three heads **where you look** (follow it with the mouse), a trail of explosions where they strike, 11.8 s; you stand your ground meanwhile; 15 s to recharge |
  | **X** | `/kingghidorah lift` | **Anti-gravity beams**: everything round where you look (up to 320 blocks off), creatures, vehicles and the street itself, floats up into the air, and you slam it down; 20 s to recharge |

  **As G-Ghidorah** (his own shape) you have all of these but his gravity and anti-gravity beams, and one more:

  | Key | Command | Move |
  |---|---|---|
  | **N** | `/kingghidorah breath` | His **triple atomic breath**, standing on the ground: 8 s of charge, then three unstable beams where you look, a blast where each ends, then his recovery |

  The list is on screen (top left) with both kinds of beams' recharge times. **He flies**: double-tap
  **Jump** (as in creative, survival too), Jump to climb, Sneak to dive, his flying animation playing. He steps up
  onto what's in his way (as played Godzilla climbs). Changing back, dying or logging out frees you, and takes the
  flying back (unless you could fly anyway).

### Playing as the Odo Island Monster (Walkers / ReMorphed)

Take his shape as you would Godzilla's (`godzillaminusone:odo_island_monster`):

- **He moves at 12 blocks a second** on level ground whenever he moves, **with no key to hold**
  (`playerOdoBlocksPerSecond`); sprinting adds nothing to it, and his shape runs. The speed-up is one modifier on your
  speed, made whatever it takes to cover 12 blocks a second, and it comes off when you change back, die or log out.
  (The Run key of the last version is gone.)
- **You're always in third person** as him, the camera far enough back for all of him to be in the picture (F5 still
  turns it round), back to first person when you change back.
- **Left click bites** (his bite animation, seen by everyone; the jaws close 0.75 s in, `playerOdoBiteDamage`) instead
  of a punch.

**Checked in the released game** (CI's `client-release` run: Minecraft 1.20.1, Forge 47.3.0, this mod's built jar with
**Walkers 5.8.13, ReMorphed 4.2 and CraftedCore 5.8.2**, the same versions as the jars supplied with this request; mod
ids `walkers`, `remorphed`, `craftedcore`): taking Godzilla's shape through Walkers' API, the server and the client both
have him; the camera pulls back to show all of him; **J** bites (a pig in his jaws' way is hurt), and **Z**, **H** and
**K** each make their own move (the server sees a tail whip, a scratch, a roar); his Roar rebound from K to N as
Controls does it: N roars, K does nothing, the list on screen shows N, and the binding is saved in `options.txt` (then
put back on K); **B** roots him from the charge to the end of the roar after the beam (he can't walk meanwhile), then
he's free and walks again; walking, he breaks through a building in his way; **climbing (as he starts out) he walks up
onto a 6-block rock ledge**; **M switches him to Walk Through and he walks through a 21-block-high bedrock wall** on the
ground, the server agreeing where he is (no snapping back); M again, back to climbing; changing back frees him, and his
keys stop counting. As the Odo, taken through **ReMorphed** (the request its morph menu sends): **third person on its
own** (first person asked for, it's back in third at once), the camera standing back to show all of him; **12.00 blocks a
second with no key held** in each of three stretches of 20 ticks, measured by the distance he covers, and 12.00
sprinting too, with one speed-up on him and no more; a left click bites; changed back, his speed attribute is the
player's own again (0.1, both sides) and he walks 4.32 blocks a second. What wasn't
checked: two players (what one sees of the other's moves), ReMorphed's menu screen itself and unlocking by defeating
him, and a key held with Shift or Ctrl down (the test presses keys as the keyboard sends them, but can't hold real
modifier keys).

### Physics Mod

**What's real integration and what's this mod's own**: this mod calls no Physics Mod API (its mod id, `physicsmod`,
is only checked to see whether it's installed). Physics Mod turns a block broken the vanilla way
(Minecraft's own breaking, with its break sound and particles) into pieces flying under physics, by itself. This
mod's part:

- **Buildings toppling** is this mod's own simulation: the blocks Godzilla's swipes and his body throw off a building
  fly as vanilla falling blocks and land as rubble (with or without Physics Mod).
- The rest of what he breaks is broken the vanilla way, so Physics Mod can shatter it. **With Physics Mod installed,
  every block he knocks off a building he's demolishing is broken that way**, and the mod adds no particles of its
  own on top (without it, only a share are, to keep it light), so the debris isn't doubled.
- **Its waves and the Shinsei Maru.** What its current Forge 1.20.1 release (**Physics Mod 3.0.20**, the free one on
  Modrinth) actually has, read from its classes: its ocean is client-side only, and it mixes an `EntityOcean`
  interface into **every** entity (a wave height offset, pitch and roll, with their own spring motion:
  `getPhysicsYOffset`, `getPhysicsPitch`, `getPhysicsRoll`), moves each entity's drawing box by it, and wraps the
  drawing of every entity (`EntityRenderDispatcher.render`). So nothing needs calling for her to ride its waves on
  screen: it does that to whatever it draws in its ocean, vanilla boats included. This mod adds no bobbing of its own
  that could fight it, and her collision decks stay level (the server knows nothing of its waves).
- **Tried in the released game with it installed** (CI's `client-release` runs: Minecraft 1.20.1, Forge 47.3.0, this
  mod's jar and Physics Mod 3.0.20): every in-game check passes with it (the boat's decks, ladders, crew and motor,
  the Shinden, the searchlight, Godzilla, the Odo). Its settings there: `oceanPhysics=true`, wave height by weather
  `oceanWeatherClear=0.0` (flat in clear weather), `oceanWeatherRain=0.75`, `oceanWeatherThunder=0.25`. But its ocean
  never came up there: reading `getPhysicsYOffset` on the Shinsei Maru and on a vanilla boat beside her gave 0.000 for
  both, in a pool in clear weather, in the rain, and on a real ocean in a thunderstorm, and the water was drawn as
  vanilla's (that game draws with Mesa's software OpenGL, which may be why). So **whether its waves move her has not
  been seen**: in your game, with its ocean showing, she should ride them as the vanilla boat does.

## Configuration

- **In game**: Mods → Godzilla Minus One → Config.
  - **Godzilla Health Bar** turns his health bar at the top of the screen on or off.
  - **Breath: every** sets how long he takes to recharge his atomic breath, from 10 seconds to 10 minutes
    (3 minutes by default).
  - **Roar: every** sets how often he roars on his own, from 30 seconds to 10 minutes, or off (2 minutes).
  - **Lies Downed** sets how long Godzilla lies defeated when his health bar hits zero (after his 5 s collapse), from
    0 to 10 minutes in steps of 5 seconds (15 seconds by default; `downedSeconds`).
  - **Minus One Downed: Minus Zero / Gets Up / Dies**: what becomes of Godzilla Minus One once he's lain there.
    **Minus Zero** (the default): Godzilla Minus Zero rises in his place. **Gets Up**: he **stands back up as Minus
    One**, at full health, every time he's brought down (no Minus Zero). **Dies**: he stays dead. (`evolvesIntoMinusZero`
    and `regenerates`; brought down by King Ghidorah he still gets up the first time and dies the second, whatever
    this says. The server keeps it: in single player, the world on your computer.)
  - **Played Godzilla: Auto-Climb / Walk Through**: how you get about playing as him (also the **M** key).
  - **King Ghidorah Retreats**: whether King Ghidorah flies off when his health runs low (on).
  - **Ghidorah's Entrance Shake**: how hard the ground shakes your view as he rises out of it (0 to 100%, 60).
  - **Boss Flight Speed**: how fast Ghidorah (the wyvern) flies, 25 to 400% (100%: 26 blocks a second), taking hold
    at once (`bossFlightSpeedPercent`; on a server, the server's setting is the one that counts).
  - The atomic blast: **Cloud Height** (40 to 600 blocks, 240), **Blast Flash** (how strongly the flash whites out
    your view, 0 to 100%; Minecraft's "Hide Lightning Flashes" option also turns it off), **Cloud Rises**
    (30 seconds), **Cloud Towers** (how long it stays full-grown, 1 minute) and **Cloud Fades** (how long it takes to
    break up, 1 minute 30).

  The health bar and the blast are saved in `config/godzillaminusone-client.toml`, in its `atomicBlast` section,
  which also has `flashSeconds` (1.5), `fireballSeconds` (4), `shockwaveSeconds` (8, the dust wave) and
  `coolingSeconds` (30). The breath and roar intervals are in the gameplay config below, so they apply to worlds
  played on this computer (a server keeps its own). (The cloud's settings have new names, so a client config from
  an earlier version picks up the new defaults.)
- **Gameplay**: `config/godzillaminusone-common.toml`. The add-on's world-ending numbers (2000-block kill
  radius, Wither XXVI) are toned down by default; each option's comment lists the add-on's original value so
  you can restore it. You can also make Godzilla mortal, stop him regenerating, turn off block damage, change
  the atomic breath's crater, ruins and flattening (`craterRadius`, `scorchRadius`, `ruinRadius`, `flattenRadius`, `flattenDownToY`), his first breath's delay
  (`firstBreathMinSeconds`, `firstBreathMaxSeconds`), which buildings he knocks down and how far
  (`demolishFromHeight`, `demolishDownToHeight`: -1, the default, means half and a quarter of his real height, 23
  and 11), how often (`demolitionIntervalSeconds`, 20), or stop him knocking them down at all.

  New in this version, with their defaults:

  | Setting | Section | Default | What it does |
  | --- | --- | --- | --- |
  | `evolvesIntoMinusZero` | `godzilla` | true | Minus One brought down rises as Godzilla Minus Zero (once); off: he regenerates (or dies) as before. |
  | `walkBreaksFromY` | `godzilla` | 60 | Walking (Godzilla, Minus Zero, and a player playing as either), he destroys what's built in his path, and trees, at any height; anything else in his way, and the ground under his footprints, only at this Y level or above. |
  | `downedSeconds` | `godzilla` | 15 | Resting time: seconds (0 to 3600) he lies defeated, counted from the end of his 5 s collapse, before he regenerates and gets up. Kept by the server. |
  | `demolishFromHeight` | `godzilla` | -1 (23) | How tall a building must be for him to demolish it; -1 = half his real height. |
  | `demolishDownToHeight` | `godzilla` | -1 (11) | How tall he leaves it; -1 = a quarter of his real height. |
  | `demolitionIntervalSeconds` | `godzilla` | 20 | Seconds between buildings he picks to demolish. |
  | `minTargetDistance` | `atomic_breath` | 75 | He only starts an atomic breath at a target at least this far away. |
  | `playerGodzillaBreaksBlocks` | `playable` | true | Playing as Godzilla: walking and his blows break what's built. |
  | `playerGodzillaFootprints` | `playable` | true | Playing as Godzilla: strides crush footprints. |
  | `playerGodzillaStepHeight` | `playable` | 20 | Playing as Godzilla, climbing: how high (blocks) he steps straight up. |
  | `shindenInhaleKnockout` | `weapons` | true | During his in-breath before the beam (from when his plates are all lit and his mouth opens: the last 5 s), a Shinden (crash, blown up near him, ejected from and flying on into him, or a Torrid burst) brings him down in one hit. |
  | `playerOdoBlocksPerSecond` | `playable` | 12.0 | Playing as the Odo: his speed, blocks a second on level ground (1 to 20), no key held. |
  | `ghidorahCorpseSeconds` | `king_ghidorah` | 60 | How long (seconds, 0 to 36000) King Ghidorah's corpse lies where he fell before he gets up again or disintegrates. |
  | `ghidorahGetsUp` | `king_ghidorah` | false | true: he gets up again (all his heads back, full health); false: his corpse disintegrates into golden dust. |
  | `bossFlightSpeedPercent` | `ghidorah` | 100 | Boss Flight Speed: Ghidorah's flight, as a percent of its own speed (25 to 400), read every tick. |
  | `ghidorahMaxHealth` | `ghidorah` | 1000 | Ghidorah's health (half of it is where it's brought down). |
  | `ghidorahResurrectsAs` | `ghidorah` | `godzillaminusone:king_ghidorah` | What rises at the end of Ghidorah's ritual (an entity id; if it isn't one, the corpse waits). |
  | `ghidorahTransformation` | `ghidorah` | true | When King Ghidorah is what rises: its corpse is seen turning into him over the ritual's minute (false: it lies there, and he's there at the end). |
  | `ghidorahTransformationCameraShake` | `ghidorah` | true | Whether the ground shakes around it at the big moments of its transformation. |
  | `ghidorahTransformationCameraShakeIntensity` | `ghidorah` | 1.0 | How hard (0 to 5). |
  | `enableImprovedTailWhip` | `tail_whip` | true | Godzilla's (Minus One's and Minus Zero's) whole-body tail whip, left or right; off: his old spin. |
  | `godzillaMinusOneTailWhipDuration` | `tail_whip` | 90 | How long Minus One's tail whip takes (ticks, 30 to 400); all of it keeps pace. |
  | `godzillaMinusZeroTailWhipDuration` | `tail_whip` | 110 | How long Minus Zero's takes (ticks). |
  | `tailWhipBlockDestruction` | `tail_whip` | true | Whether it breaks what's built where the tail goes through it (also needs `breaksBlocks` and mobGriefing). |
  | `tailWhipDirectionalKnockback` | `tail_whip` | true | What it hits is flung the way the tail is going (off: straight away from him). |
  | `tailWhipDamageMultiplier` | `tail_whip` | 1.0 | Its damage, times four tenths of his attack damage. |
  | `tailWhipKnockbackMultiplier` | `tail_whip` | 1.0 | How hard it flings what it hits. |
  | `tailWhipCameraShake` | `tail_whip` | true | Whether it shakes the view of players near the tail. |
  | `tailWhipCameraShakeIntensity` | `tail_whip` | 1.0 | How hard (0 to 5). |
  | `tailWhipDebrisParticles` | `tail_whip` | true | Dust and debris (blocks thrown off along the tail, dust at his feet). |
  | `tailWhipParticleDensity` | `tail_whip` | 1.0 | How much (0 to 4). |
  | `tailWhipSoundVolume` | `tail_whip` | 1.0 | How loud its sounds are (0 to 4). |
  | `tailWhipLeftAndRightVariations` | `tail_whip` | true | He whips to whichever side it's on (off: always round to his right). |
  | `enableUnderwaterIntimidation` | `intimidation` | true | Minus Zero's underwater intimidation display (above). |
  | `underwaterIntimidationDetectionRange` | `intimidation` | 100 | How near (blocks) a player under water has to be; further, it ends. |
  | `underwaterIntimidationMinimumDistance` | `intimidation` | 20 | He never comes nearer the player than this during it. |
  | `underwaterIntimidationPreferredDistance` | `intimidation` | 40 | How far off he keeps (30 to 60 about it). |
  | `underwaterIntimidationActivationChance` | `intimidation` | 1.0 | The chance he starts it when everything's right (if not, he looks again in 10 s). |
  | `underwaterIntimidationCooldown` | `intimidation` | 2400 | Ticks after one before another (120 s). |
  | `underwaterIntimidationSwimmingSpeedMultiplier` | `intimidation` | 0.35 | His speed during it. |
  | `underwaterIntimidationRequiresLineOfSight` | `intimidation` | true | Whether he has to see the player (water doesn't hide them, rock does). |
  | `underwaterIntimidationEndingRecording` | `intimidation` | true | The owner's closing recording straight after the first. |
  | `enableAudioReactiveGlow` | `intimidation` | true | His plates and eyes glowing with the recording (off: it plays, he circles). |
  | `intimidationAudioThresholdDbFS` / `intimidationFullBrightnessDbFS` | `intimidation` | -12 / -2 | The level where the glow starts, and where it's as bright as it gets. |
  | `intimidationDorsal...Milliseconds` (Attack, PeakHold, Release) | `intimidation` | 40, 60, 300 | How his plates' glow follows it. |
  | `intimidationEye...Milliseconds` (Attack, PeakHold, Release) | `intimidation` | 30, 80, 450 | How his eyes' glow follows it. |
  | `intimidationAudioVisualOffsetMilliseconds` | `intimidation` | 0 | Shifts the glow against the sound, if your sound comes late (more: the glow later). |
  | `underwaterIntimidationGlowIntensity` / `...EyeGlowIntensity` | `intimidation` | 1.0 / 1.0 | How bright his plates and his eyes glow. |
  | `underwaterIntimidationSoundVolume` | `intimidation` | 1.0 | How loud the recording is (the glow doesn't change with it). |
  | `underwaterIntimidationEnvironmentalGlowRadius` | `intimidation` | 25 | How far round his back the water lights up. |
  | `underwaterIntimidationCameraShake` / `intimidationCameraShakeThresholdDbFS` / `...CameraShakeIntensity` | `intimidation` | true / -6 / 0.25 | The view shaking with the loudest of it. |
  | `underwaterIntimidationParticles` | `intimidation` | true | Specks and bubbles about him as he glows. |
  | `underwaterIntimidationDebugDisplay` | `intimidation` | false | Its time, level and brightness on screen (for checking the sync). |
  | `playerOdoBiteDamage` | `playable` | 30 | Playing as the Odo: bite damage. | (The crater, flattening
  and building settings have new names, so a config file from an earlier version picks up the new defaults; so does
  the Odo's speed: `playerOdoRunSpeed` (6) and then `playerOdoRunBlocksPerSecond`, a speed while a key was held, before.)

## Building

```
./gradlew build
```

The jar ends up in `build/libs/`. GitHub Actions builds it on every push (see the *Actions* tab, artifact
`godzillaminusone-jar`) and then runs the server-side game tests (`./gradlew runGameTestServer`, see
`src/main/java/com/npjt25/godzillaminusone/gametest`).

A second job starts the real game client on a virtual display (`xvfb-run ./gradlew runClient -Pshots`, software
OpenGL, no sound device) and plays a script of scenes in a fresh flat creative world
(`client/harness/Scenes.java`): the mod's keys among the game's key bindings (each once) and a rebound key saved in
`options.txt`, the statue from the poster camera, the Odo Island Monster's spawn sounds, Godzilla's
roar heard from either side of 200 blocks, the searchlight over water and ice (Fancy and Fabulous graphics), working a
searchlight at night in first and third person (the middle of the view measured lamp on against lamp off, looking up
into the empty sky; zombies in the beam, beside it and behind the wall it lands on, then the beam turned away and the
lamp switched off: the light each is drawn in read back from the renderer), walking
the Shinsei Maru's decks and climbing her ladders while she turns, her motor, broadside at the waterline from either
side, the view from her wheel (through the middle window) and from her gun, mines dropped turning either way (one a
press, each just behind her stern), the gun firing as she turns, and the chase itself (Godzilla Minus One swimming after
her in a deep channel, the gap between them measured over twenty seconds flat out, seen from her gun and at the
waterline), the Shinden's camera, engine and Free Look, and Godzilla getting over his breath. Each check is logged as `GMO-CHECK PASS`/`FAIL` (the job fails on any
`FAIL`), and the screenshots are uploaded as the `screenshots` artifact (and printed into the log as base64 JPEG
lines, `GMO-IMG`). The harness does nothing unless the game is started with `-Dgodzillaminusone.shots=true`.

The `client-release` job runs the same checks in the **released game**: a launcher (portablemc) installs Minecraft
1.20.1 and Forge 47.3.0, and the built jar goes in its mods folder with GeckoLib and, in turn, Walkers + ReMorphed +
CraftedCore (adding playing as Godzilla and the Odo Island Monster, `client/harness/ShapeScenes.java`) and Physics
Mod (adding a reading of its waves on the Shinsei Maru, in a pool and on a real ocean). It's informational: it doesn't
fail the build if a download misbehaves.

![In-game checks](docs/in_game_checks.jpg)

*From those runs (game captures, not offline renders): the hunched snarl statue from the poster camera beside the
reference; the searchlight's beam over water and ice (no square shells round it); working a searchlight at night in
first person (the zombie in the beam lit, the one beside it dark, the pool of light on the wall it lands on), from the
side with the lamp on and off, aimed at the empty sky (the middle of the view stays clear) and in third person; the
Shinsei Maru's gunner standing at the gun, and the player after climbing the roof ladder; a parked Shinden (third
person, engine silent); Godzilla standing with his mouth shut after his breath; and, in the released game with Walkers
and ReMorphed, playing as Godzilla with his Roar rebound to N (the list top left shows it) and as the Odo Island
Monster, running at 12 blocks a second.*

## Re-converting the add-on assets

`tools/convert_addon.py` regenerates everything under `src/main/resources/assets` from the extracted
`.mcaddon` (models, cleaned-up animations, textures split into skins and glow masks, sounds converted to mono Ogg):

```
pip install pillow numpy imageio-ffmpeg
python3 tools/convert_addon.py path/to/extracted/addon
```

Then make Godzilla's burns, edit the animations, and build the rest:

```
python3 tools/godzilla_burns.py         # the burns round his mouth after the beam (on the add-on's texture layout)
python3 tools/edit_animations.py        # in-breath, beam from the mouth, swimming bite and peek, melee combo, statue poses
python3 tools/godzilla_mouth_glow.py    # the glow inside his mouth for the poster statue
python3 tools/make_sounds.py            # the in-breath, the nuclear bomb's air-raid siren, single gunshots (Shinden, Shinsei Maru)
python3 tools/make_odo_model.py "path/to/G-1(RE)"   # the Odo Island Monster, from Monster122's G-1 resource pack (hide greyed)
python3 tools/make_emily_assets.py      # the Emily's sounds and her propellers' blur (her model is the owner's)
python3 tools/make_takao_encounter.py   # his 25 clips for the battle with the Takao, and how she moves in it (--sheet: pictures)
python3 tools/make_sea_breath.py        # his atomic breath out of the sea (--sheet out.png 120 252 316: pictures)
python3 tools/make_rival_scenes.py      # Minus Zero's two scenes with King Ghidorah (--check: only whether they hold)
python3 tools/make_double_breath.py     # his double breath's body, from his first beam to the end of his second
python3 tools/make_charred.py           # his skin burnt black after it, and its embers
python3 tools/make_takao.py             # the Takao's item, and the shape her decks and guns go by (her model is the owner's)
python3 tools/make_props.py             # the searchlight, nuclear bomb and Shinsei Maru models
python3 tools/preview_boat.py           # docs/shinsei_maru_preview.png (offline renders of the Shinsei Maru)
python3 tools/make_ghidorah.py          # King Ghidorah: model, texture and animations (--preview DIR: pictures of him)
                                        # (tools/flight_wings.py: his and the wyvern's wings in flight, used by both generators)
python3 tools/make_icons.py             # item icons of the new items
python3 tools/make_tank.py path/to/t-90a.geo.json path/to/t90a.png   # the tank, from MCSP's T-90A (its jar's assets/mcsp/...)
python3 tools/import_sounds.py "path/to/Ghidorah sound pack" path/to/tank_firing_sound.ogg   # Ghidorah's sounds, the tank's gunshot
python3 -I tools/import_moment_sounds.py path/to/the/unpacked/pack   # the second pack: a sound for each moment
python3 tools/make_full_power_burns.py  # Minus Zero's Full Power burns and scars (--preview out.png: his head and chest with them)
python3 tools/make_tail_whip.py         # Godzilla's tail whips, left and right, and the paths his tail takes in them (--preview DIR)
python3 tools/make_intimidation.py path/to/intimidation.ogg path/to/intimidation_END.ogg   # Minus Zero's display: its sounds, their levels, its glow masks
python3 tools/make_transformation.py    # Ghidorah turning into King Ghidorah: both in one model, its minute baked, its glow (--preview DIR)
                                        # (reads the wyvern's and King Ghidorah's generated models and animations: run it after them)
```

```
python3 tools/make_cloud_sprites.py     # the atomic blast's smoke, fire and flash sprites, from Alex's Caves' cloud textures
```

(Alex's Caves' mushroom cloud textures, `tools/reference/alexs_caves/mushroom_cloud*.png`, are its own, unchanged;
the game uses the sprites made from them, `textures/effect/nuclear_cloud.png`.)

Previews without starting the game: `tools/render_preview.py` renders a cube model with its texture (and any
animation frame, optionally on a one-block grid with a player for scale, from a perspective camera with glowing
parts); `tools/preview_poses.py` renders the statues as you see them in game (`tools/preview_grapple.py` the grapple's three); `tools/preview_blast.py` renders the
atomic blast (`tools/nuclear_cloud_model.py`, the same cloud as the game's `NuclearCloud` and `BlastTimeline`) at
given times and viewpoints.

## Credits

King Ghidorah's storm clouds follow two pages by the mod's owner: **Stormfront IV** (how it's laid out, turns, comes and goes) and
**Ashfront** (its soft billows). The storm's lighting for shader packs was made with **Solas** by **Septonious** (the owner's G1 preset of
it), which isn't included here.

Original Bedrock add-on (models, textures, animations, sounds): **GojiDraw**. The add-on is marked
"Bedrock only"; this port is for personal use. Ask GojiDraw before publishing it anywhere.

The Odo Island Monster is **Monster122**'s Godzillasaurus (model, skins and animations) from the "G-1" Bedrock
add-on.

The atomic blast's mushroom cloud is built from **Alex's Caves**' (by **AlexModGuy**, GNU LGPL): its smoke and fire
sprites are cut from its `mushroom_cloud` and `mushroom_cloud_glow` textures, and it's drawn in layers as its
`MushroomCloudParticle` draws its cloud (the texture, then the glow texture added on while it's hot). Its sequence
and look follow the Ginza blast in *Godzilla Minus One*.

Playing as Godzilla works with **Walkers** and **ReMorphed** by **To_Craft** (MIT licence), through their public
APIs, looked up by name only when they're installed; nothing of theirs is included in this mod.

The new sounds (Godzilla's bite and distant roars; the Odo Island Monster's roar, spotted cry, spawn cry, bite, nuked
cry and distant roar) were supplied with the mod's sound archives (`GodzillaMinusOne sounds`, `Odomonster Sounds`)
by the mod's owner; their original source and licence weren't given with them. They're converted to mono (so they
fade with distance in game), otherwise unchanged. The Shinsei Maru's motor is synthesized by `tools/make_sounds.py`
(no recording: the supplied archives hold only creature sounds). Godzilla Minus Zero's charged-again, second-beam and
tail-fin sounds were supplied by the mod's owner too (their source and licence weren't given either), converted to mono
(the two channels averaged), otherwise unchanged. So was Godzilla's **tail whip** sound (`godzilla_tail_whip.ogg`, for
Minus One and Minus Zero alike), converted to mono the same way and otherwise unchanged; it replaces the synthesized
whoosh his tail used to make. Godzilla Minus Zero's underwater intimidation recordings
(`godzilla_minus_zero_intimidation.ogg` and its closing `..._end.ogg`) are the mod owner's too (source and licence
not given): the game plays them converted to mono (the two channels averaged; nothing else changed: not its timing,
pitch, speed, quiet stretches or loudness), and the glow is measured on the owner's stereo originals, kept as they
were in `tools/reference/sounds/`.

King Ghidorah's model, texture and animations are the mod's own, generated by `tools/make_ghidorah.py`; his
proportions and skeleton were studied from "King Ghidorah" by **I HATE YOU WINDOWS XP**
(https://sketchfab.com/3d-models/king-ghidorah-6e52b076ab6249558702dcbe1c615aac, licensed CC-BY 4.0), whose
model is not included and nothing of which is copied. His sounds (his roars, growl, hurt and death cries, bite,
gravity beam, flying and three footsteps) are from the King Ghidorah sound pack supplied by the mod's owner, and 25
more of the creatures' sounds from the owner's second pack (listed in `tools/import_moment_sounds.py`); their
original source and licence weren't given with it. They're converted to mono (the two channels averaged, so they fade
with distance in game) and evened out in loudness (the flying loop raised 8 dB), otherwise unchanged. The rumble,
cracking earth and wing rush of his entrance are synthesized by `tools/make_sounds.py`.

G-Ghidorah's model, textures and animations are the mod's own, generated by `tools/make_g_ghidorah.py` from King
Ghidorah's; his design follows concept sheets by **@the.creature.keeper**, supplied by the mod's owner (none of the
artwork is included).

Ghidorah the wyvern's model, texture and animations are the mod's own too, generated by `tools/make_wyvern.py` after a
reference picture supplied by the mod's owner (nothing of it is copied). Its sounds are its own: the Ghidorah sound pack
supplied by the mod's owner (its original source and licence weren't given with it), converted to mono (the two
channels averaged, so they fade with distance) by `tools/import_sounds.py`, the first idle sound raised 9 dB to match the
second, otherwise unchanged; with the game's own thunder and stone, and the rumble, cracking earth and wing rush
synthesized for King Ghidorah's entrance. The tank's gunshot is the tank firing sound supplied by the mod's owner (its
source and licence weren't given either), converted to mono the same way. The Lightning Rod Spear's model and texture are the mod's own.

The tank's model and texture are the T-90A from **MCSP: Military Vehicle**
(https://www.curseforge.com/minecraft/mc-mods/mcsp-military-vehicle) by **v2rayz, Tornqvista and MrMulle**, MIT
licence (as its `mods.toml` declares it): the model as it is (`geo/entity/tank.geo.json`), the texture with its olive
paint repainted greyish white (`textures/entity/tank.png`, by `tools/make_tank.py`). None of MCSP's code is used: the
tank's behaviour, driving and rendering are the mod's own. The licence's terms are in `LICENSES/MCSP-MIT.txt`.

The 0.2.0 combat moves (Minus One's and Minus Zero's tail swipe, two stomps, two scratches and claw-up; Minus Zero's
three roars and his atomic charge's plate-by-plate timing) are retargeted from the animations of the **"Godzilla -0.0
Add-On" v0.1.0 by GojiDraw and Wan Mine** (Bedrock), supplied by the mod's owner, by `tools/retarget_bedrock.py`: their
movement is carried onto the mod's own models. The add-on's model, textures, sounds and scripts aren't included. As
with GojiDraw's other add-on, ask before publishing.

The Kawanishi H8K2 "Emily" (model, texture, animation file, and the flight figures its behaviour is built on) is the mod's
owner's own Emily V2; the files are used unchanged. Her sounds are synthesized by `tools/make_emily_assets.py`.

The IJN Takao (model, texture and animation file) is the mod's owner's own Takao V2.1; the files are used unchanged, and
her firing arcs grew out of its `Battery.java`.

Ghidorah's meteor (its shape, blocks, textures and renderer) is the mod's own. Its look was guided by **"Oh My,
Meteors!"** v1.6.0 by **Emafire003 and SlayerTheChikken** (MIT licence), supplied by the mod's owner. Nothing of it is
copied, and it isn't needed.

Godzilla and King Ghidorah are trademarks of Toho Co., Ltd.
