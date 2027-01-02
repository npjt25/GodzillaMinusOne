# Commands (0.2.0)

There are two kinds of command:

- **Admin commands** need operator permission (level 2). They're for filming, testing and running encounters by hand.
- **Move commands** can be used by any player, but only while playing as that monster through Walkers or ReMorphed.

All of them live under `/godzilla` and `/kingghidorah`, and the game suggests the words as you type.

A Godzilla command given without a selector applies to the nearest Godzilla within 512 blocks.

## Encounters (`/godzilla encounter`, admin)

| Command | What it does |
|---|---|
| `/godzilla encounter start <type>` | Starts an encounter for you, where you are. `<type>` is `ocean`, `village`, `coastal` or `investigation`. |
| `/godzilla encounter start <type> <player>` | Starts it for another player. |
| `/godzilla encounter start <type> <player> minus_one\|minus_zero` | Chooses which Godzilla comes. Without this, the selection weights in the config decide. |
| `/godzilla encounter stop` | Ends the encounters under way in this dimension, and his Godzilla goes with them. |
| `/godzilla encounter pause` / `resume` | Freezes the encounters here where they are, or lets them go on. |
| `/godzilla encounter status` | Shows whether natural encounters are on, when the next natural and next sea encounter can come, and the encounters under way here. |
| `/godzilla encounter history` | Shows the last 10 encounters remembered: who, what kind, where, how long, how it ended and how many players. |
| `/godzilla encounter resetcooldown` | Lets the next natural encounter come at the next check. |

- **A village encounter** goes to the nearest village, or to the nearest settlement registered by hand. "Nowhere suits" means none was found, or there's nowhere for him to come from.
- **Stages:** WARNING, then APPROACHING, APPEARANCE, INVESTIGATION, HUNTING or RAMPAGE, then WITHDRAWAL, AFTERMATH and COMPLETED.
- **At sea:** DISTURBANCE, then OBSERVATION, CIRCLING, INTIMIDATION, PURSUIT, DISAPPEARANCE, and GONE (or he comes back).

## Cinematic control (`/godzilla cinematic`, admin)

| Command | What it does |
|---|---|
| `/godzilla cinematic enable` / `disable` | Cinematic mode. While it's on, no encounter comes by itself; you move them on with the commands below. With no encounter under way, those commands start an investigation where you are. |
| `/godzilla cinematic warning` | The signs of him again (the WARNING stage). |
| `/godzilla cinematic approach` | He's on his way, unseen. |
| `/godzilla cinematic investigate` | He's put in sight if he isn't already, and comes to look. |
| `/godzilla cinematic withdraw` | He goes back to the sea. If he was never seen, it moves straight to its aftermath. |

Set `cinematicSeed` in the config to make an encounter's random choices repeat exactly, take after take.

## His behaviour (`/godzilla behavior`, admin)

| Command | What it does |
|---|---|
| `/godzilla behavior set <state> [godzillas]` | Puts him in a state (and gives him a personality if he has none). |
| `/godzilla behavior reset [godzillas]` | Back to his own mood. |
| `/godzilla display` | The nearest Minus Zero does his underwater display at you now, whatever's left of his 2-minute wait. Be under water within 100 blocks of him, with him in at least 8 blocks of water; if something's in the way, it says what. |

The states are:

| State | What he does |
|---|---|
| `calm` | Wanders and heads for water. He leaves people alone unless they hurt him. |
| `curious` | Comes to look at someone from a distance, and watches. |
| `alert` | Stops and turns to what he heard. |
| `territorial` | Roars his claim (Minus Zero's first roar) and attacks anything that comes near. |
| `intimidating` | Stares someone down and roars (Minus Zero's third roar). Under water, he does his display. |
| `stalking` | Follows someone at a distance, under water if he can. |
| `aggressive` | Hunts, as he always has. |
| `enraged` | Hunts, and goes for anything. |
| `exhausted` | Slower, with no breath, and gives up a chase sooner. |
| `retreating` | Goes back to the sea and sinks out of sight. |
| `dormant` | Perfectly still, under water if he can be. |

A Godzilla with no personality (from a spawn egg or a summon) behaves as he did in 0.1.0.

## Settlements (`/godzilla settlement`, admin)

| Command | What it does |
|---|---|
| `/godzilla settlement register <name> <radius> [center]` | Registers a player-built town, for example a Ginza map. A natural invasion can head there as it would for a village, and the atomic breath's trench leaves its ground alone. `<radius>` is 8–1024 blocks. `[center]` defaults to where you stand. |
| `/godzilla settlement remove <name>` | Removes it. |
| `/godzilla settlement list` | Lists them: where each is, its dimension and its radius. |

Settlements are saved with the world. A settlement isn't invaded naturally again until `settlementCooldownDays` have
passed, but a command can still send him there.

## Animation previews (`/godzilla animation`, admin)

`/godzilla animation preview <move> [godzillas]` plays a move as it would play in a fight. Its blows land on nothing and
break nothing. `/godzilla animation stop [godzillas]` ends it.

| Move | Who | From the Bedrock add-on's |
|---|---|---|
| `tail_swipe` | both | `tail_swinng` + `tail_swing_g` |
| `stomp_1`, `stomp_2` | both | `stomp`, `stomp2` |
| `scratch_1`, `scratch_2` | both | `attack1`, `attack2` |
| `claw_up` | both | `claw_up`: a held hand pose, which the add-on itself never plays |
| `roar_1`, `roar_2`, `roar_3` | Minus Zero only | `roar2`, `roar3`, `roar4` |
| `atomic_charge` | both | `heat_ray` (Minus Zero), his own charge (Minus One). The preview stops before the beam. |
| `atomic_fire` | both | the whole charge and breath. Its trench is dug only where `godzillaBreaksBlocks` and `mobGriefing` allow. |

## Debugging (`/godzilla debug`, admin)

| Command | What it shows |
|---|---|
| `/godzilla debug encounter` | The same as `encounter status`. |
| `/godzilla debug animation` | The nearest Godzilla's charge (in ticks), whether he's in a preview, whether he's charging, and his health. |
| `/godzilla debug behavior` | His personality's meters (0–100) and the state they give him. |
| `/godzilla debug radar` | The unseen signals near you (an encounter's Godzilla before he shows himself, a sleeping meteor), up to 8: what each is, how far, and whether it's submerged or jammed. |

## Presets (`/godzilla preset`, admin)

`/godzilla preset survival|horror|cinematic|performance` sets the settings that preset is about and leaves the rest
alone. The Pursuit & Encounters page of the settings screen does the same. Details are in
[CONFIGURATION.md](CONFIGURATION.md).

| Preset | What it sets |
|---|---|
| `survival` | The defaults: balanced encounters, and settlements' buildings spared. |
| `horror` | Longer warnings and stalking, more sightings that come to nothing, more false departures, and a radar that's less sure of itself. |
| `cinematic` | Cinematic mode (nothing comes by itself), stages half as long again, a wider breath scar, and a radar that's always sure. |
| `performance` | Fewer checks, signs of him only nearer by, and less digging and building per tick. |

A world updated from 0.1.0 keeps all its settings until you apply a preset yourself.

## Ghidorah's meteor (`/godzilla ghidorah`, admin)

| Command | What it does |
|---|---|
| `/godzilla ghidorah meteor summon [pos]` | Brings a Ghidorah meteor down at your position or at `[pos]`. |
| `/godzilla ghidorah meteor land` | Lands the latest meteor now. |
| `/godzilla ghidorah meteor dormant` | Lands it and puts it to sleep, built all at once. |
| `/godzilla ghidorah meteor awaken` | Wakes him inside it. |
| `/godzilla ghidorah meteor breakout` / `reveal` / `roar` / `takeoff` | Jumps to that stage of his emergence. |
| `/godzilla ghidorah meteor status` | Each meteor's stage, where it is, and its village. |
| `/godzilla ghidorah village nearest` | Picks the nearest village or settlement for him. |
| `/godzilla ghidorah village target <name>` | Sends him to a registered settlement. |
| `/godzilla ghidorah village fly` | He flies there now. |
| `/godzilla ghidorah village invade` | His invasion starts now. |
| `/godzilla ghidorah encounter pause` / `resume` | Freezes the meteor's stages, or lets them go on. |
| `/godzilla ghidorah encounter status` | The same as `meteor status`. |
| `/godzilla ghidorah encounter reset` | Forgets the meteors. Their rock stays in the world. |
| `/godzilla ghidorah cinematic enable` / `disable` | While enabled, only a command wakes him; a player coming near does nothing. |

## King Ghidorah's storm (`/godzilla ghidorah`, admin)

For the nearest King Ghidorah within 512 blocks. More about each in [storm/](storm/README.md#filming-it).

| Command | What it does |
|---|---|
| `/godzilla ghidorah entrance` | His entrance, over where you stand; with none near, a new King Ghidorah's. |
| `/godzilla ghidorah replay` | The same from the start, as often as you like. |
| `/godzilla ghidorah storm start` / `stop` | His storm there at once, or gone at once. |
| `/godzilla ghidorah storm fadein` / `fadeout` | The same, over 15 seconds. |
| `/godzilla ghidorah storm persistent true\|false` | Whether it stays after his entrance. |
| `/godzilla ghidorah lightning` | Two bolts, now. |
| `/godzilla ghidorah village search` / `travel` / `attack` / `raid` | Finds him a village; he leaves for it; he goes for it now; he takes to the air over the one he's at. |
| `/godzilla ghidorah phase <phase>` | Straight to a part of it. |
| `/godzilla ghidorah debug` | A readout on your screen, on and off. |

## The Emily

| Command | |
|---|---|
| `/give @s godzillaminusone:emily` | Her item: right-click open water with it. |
| `/summon godzillaminusone:emily` | Puts her where you stand (on water, or she drops). |

For trying out the [chase](emily_chase/README.md) (operators, permission level 2):

| Command | |
|---|---|
| `/godzilla emily start` | The nearest Minus Zero goes to lie in wait for the Emily you're in, or the nearest one with someone aboard, whatever the range and however lately he's chased one. |
| `/godzilla emily go` | She takes off by herself at full power, and he's after her. |
| `/godzilla emily stop` | He gives it up and is himself again. |
| `/godzilla emily status` | What he's at, how long he has been, and how far behind her. |
| `/godzilla emily report [ticks]` | The last chase, a line every so many ticks, in the server's log. |
| `/godzilla emily simulate [distance]` | The chase worked out on paper with your settings (he starts that many blocks behind her, 2 to 100): speeds, distances and by how much she gets away. All of it is in the server's log. Nothing in the world moves. |

## The Takao

| Command | |
|---|---|
| `/give @s godzillaminusone:takao` | Her item: right-click deep, open water with it. She's put down facing the way you are. |
| `/summon godzillaminusone:takao` | Puts her where you stand, facing south (`{Rotation:[90f,0f]}` after the position: west). |
| `/kill @e[type=godzillaminusone:takao]` | Takes her away at once. |

## Godzilla Minus One and the Takao

Admin. All of these are about the nearest Godzilla Minus One. He has to be out in deep, open water.

| Command | |
|---|---|
| `/godzilla takao start` | The battle, from the beginning, without the mine. It needs a second or so to find her a way in. |
| `/godzilla takao stop` | Ends it: she's gone, and he's himself again. |
| `/godzilla takao reset` | The same, and he can have it again (and stops keeping away). For having it over and over. |
| `/godzilla takao status` | Where it's got to, and everything about it. |
| `/godzilla takao debug` | Tells you the same every second, till you give it again: tick, phase, where they both are and how far apart, what her turrets are on, her roll, his animation, where his hands are on her, and how far charged he is. |
| `/godzilla takao phase <phase>` | Goes straight to a part of it, both of them where they are then, with the damage there is by then. |
| `/godzilla takao testroar <1\|2\|3>` | Only that roar: the one that's cut off, the one over her deck, the last. |

The phases: `emerging`, `interrupted_roar`, `takao_bombardment`, `forced_submerge`, `underwater_approach`, `breaching`,
`grabbing_ship`, `boarding_roar`, `bridge_destruction`, `point_blank_bombardment`, `falling_backward`,
`underwater_atomic_charge`, `underwater_atomic_fire`, `takao_destruction`, `smoke_aftermath`, `charred_emergence`,
`final_roar`, `retreat`.

## Godzilla Minus Zero's scenes with King Ghidorah

`firstcontact` is their first meeting, `roundone` the end of their first round. Each is for the nearest pair of them.

| Command | What it does |
|---|---|
| `/godzilla firstcontact start`, `/godzilla roundone start` | Begins it, whether or not they've had it (`roundone` takes Minus Zero's health down to where it begins). |
| `… stop` | Breaks it off: both are their own masters again. After the second beam of `roundone`, he's down all the same. |
| `… reset` | That pair can have it again by itself. |
| `… debug` | Tells you about it every second, till you give it again: tick, phase, animations, places, health. |

## Moves while playing as a monster (any player)

These are the same moves as the keys, with the same waits and recharge.

| Command | Move |
|---|---|
| `/godzilla tailwhip` | Tail whip |
| `/godzilla scratch` | Claw scratch |
| `/godzilla bite` | Bite |
| `/godzilla roar` | Roar |
| `/godzilla breath` | Atomic breath (as Minus Zero, with its second blast) |
| `/godzilla tailstrike` | Minus Zero's tail strike (only as him) |
| `/godzilla fullpower` | Minus Zero's Full Power Atomic Breath (only as him) |
| `/godzilla stomp` | Stomp |
| `/godzilla roar2`, `/godzilla roar3` | Minus Zero's second and third roars (only as him) |
| `/kingghidorah bite` / `stomp` / `tailwhip` / `roar` | King Ghidorah's moves |
| `/kingghidorah beam` | His golden gravity beams, which destroy |
| `/kingghidorah lift` | His blue anti-gravity beams, which pick everything up and slam it down |
| `/kingghidorah breath` | G-Ghidorah's triple atomic breath (only as G-Ghidorah, who has all of these but the two kinds of beams; also **N**) |
