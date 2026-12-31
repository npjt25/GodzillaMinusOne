# The Ghidorah overhaul: development report

Only the one-headed Ghidorah was changed. King Ghidorah and G-Ghidorah have none of this. Ghidorah's model, texture, size, health, lightning (look,
sound, damage, 15 to 20 second recharge), meteor, struggle, spear and resurrection are as they were.

## What's new

| | |
|---|---|
| **Feet** | What a foot comes down on is crushed, with no stomp, no stop and no change of target. Villagers and animals usually die. Iron golems are badly hurt and thrown aside. Players take half as much. Nothing is hurt twice in a second. Whatever's between its feet isn't touched. |
| **Small mobs in its way** | Pushed outward from the foot they're beside, the smaller the further. They can't block it. |
| **Stuck** | Counted from when it's stopped: at 0.5 s it pushes small mobs away, at 1 s it steps round, at 1.5 s it breaks what's there, at 2.5 s it flies over something solid, at 4 s it tries the other side. |
| **Body** | Each part breaks what it touches, as it's drawn: legs and chest everything breakable, claws, neck and tail all but metal, wings only glass and leaves. The tail sweeps mobs aside. |
| **Footprints** | One block deep, once for each step. |
| **Landing** | Down through roofs to the ground. Each foot smashes 3 to 5 blocks round it settling, 5 to 8 landing, 8 to 12 coming down on what it's after. |
| **Crash** | Brought down in the air: it falls through what's under it, leaves a crater, ruins 15 to 22 blocks round, hurts what's within 8 and throws back what's within 24, slides a little, then struggles its 800 ticks from when it hit the ground. |
| **Aircraft** | The states below. It sees them at 400 blocks, hears engines at 500, keeps after them to 800, and remembers where it lost one for 25 seconds. It never loads chunks to follow. |
| **Bite in the air** | 1.7 seconds, jaws shut at 0.95. It has to touch the aircraft (any part of an Emily) and not through a solid wall. It hurts the aircraft once, never the pilot. 4 to 7 seconds between bites. |
| **Lightning at aircraft** | Aimed where the aircraft will be when it fires, at most 60 degrees off its own heading. While it blazes the beam turns only 1.2 degrees a tick, so a hard turn escapes it. |
| **Flight** | It gathers and loses speed over seconds, banks up to 30 degrees (55 when it's pressing), stretches out as it speeds up, and drops its feet and tail as it brakes. |

**The states** (`GhidorahHunt.Maneuver`), each with a least and most time, and a rest before it's used again:

| State | When |
|---|---|
| Detecting | It has just noticed an aircraft |
| Takeoff pursuit | Getting off the ground after it |
| Approaching | More than about 75 blocks off |
| Rear pursuit | Behind it, 16 to 34 blocks off, closing to about 9 when its bite's ready |
| Side interception | Out wide to one side, then across to where you'll be |
| Parallel flight | 2 to 5 seconds beside the cockpit, jaws a little open |
| Climbing | Up to at least 60 blocks above you |
| Diving attack | Down on you, wings folded, pulling out above the ground |
| Close range bite | Its jaws are at you |
| Lightning attack | Dropped back to 25 blocks or more, and firing |
| Low altitude pursuit | You're less than 28 blocks above the ground or the sea |
| Evasive recovery | On past you after a pass, in a wide turn |
| Repositioning | You've got behind it |
| Searching | It's lost sight and sound of you |
| Disengaging | It gives up |

## What was wrong, and why

| What you'd see | Cause | Now |
|---|---|---|
| Stuck stamping while small mobs crowded its feet | Before looking at its target each tick, it looked for anything within reach of its foot and stamped on it, "straight on to the next" | That rule is gone. Its steps crush what they land on, and it stomps only on what it's after |
| Lightning wasted on a golem by its feet | The old way out of being stuck was to fire at the nearest thing | Its lightning is only for what it's after |
| Stopped by walls its legs would clear | Its whole 24 by 46 block box had to fit | Only its legs, and its chest against cliffs, are stopped |
| Its feet weren't where the server thought | Each side kept its own count of its stride, and the server's restarted whenever it stopped | One count, from the ground it's really covered, shared with every client |
| Flying behind a plane, never biting | It closed to 10 blocks and fell back | It bites |
| Standing for good with its chest in a cliff | Turning beside a wall put its chest inside, and from there the wall no longer counted | A wall ahead stops it wherever its chest is, so it notices it's stuck and flies over |
| Flying into the side of a hill after a plane | It looked at the ground straight ahead, under its middle, every 14 to 19 blocks | It looks as wide as its body, round the way it's turning, every 4 to 6 blocks |

## Settings

27 new ones, listed in [CONFIGURATION.md](CONFIGURATION.md) under `ghidorah`, and on two pages of the settings screen. `ghidorahPlayerAimAccuracy` wasn't
added: `ghidorahAccuracyOnFoot` (85%) already does that.

## Performance

- Every Ghidorah there is shares 500 broken blocks a tick for body, feet and landings. The rest waits for the next tick.
- Each part of its body looks for blocks every fourth tick, in turn, and only if it has moved.
- Feet look for mobs every third tick, only round the feet.
- The ground ahead is looked at every third tick, in loaded chunks only.
- New aircraft are looked for once a second.
- Only its manoeuvre and its stride are new on the network, not its bones.

## Tests

### Run and passed

It compiles, and all 367 game tests passed on the last code change (GitHub run 52947694905), as did all 18 checks of the hunt in the real game.
The whole game's other checks (three long runs) all passed on the change before it, which differs only in how it climbs over hills. On the last
change 510 of 510, 583 of 584 and 510 of 512 passed. The three that failed:

- "Its jaws drawn where the server bites", 4.8 blocks off, limit 4. With enough frames drawn in the bite it measures 0.3, in another run of the
  same code too; that run drew too few to tell.
- King Ghidorah not seen after his egg and after `/summon` on Easy, in one run of three. Most likely his storm entrance had come back on in that
  run's settings, which has him up in the clouds at first. Not proved. His code wasn't changed.

- Through 50 mobs in its way: past them all in 5.4 seconds, 34 dead under its feet by then, never stopping, stomping or firing.
- Over a ridge in its way: 7.4 blocks clear at the least.
- Crashing with `mobGriefing` off: not one block of the houses broken.

Game tests of what's new (a real server, no picture): walking through 50 villagers and animals; the foot's own reach; walking through a building;
over a wall it can't break; down through roofs; crashing on houses, and with `mobGriefing` off (nothing broken); on a Shinden's tail, biting it
once, diving on it, flying beside it and cutting in; biting an Emily, once, without bringing her down; its lightning leading a moving plane, and going by one it's to miss (35% strikes); over a
ridge in its way; leaving off when the plane's gone, and being forced down in the middle of a hunt; a Shinden flown into it taking a fifteenth.
Its older tests (half health, the spear, the ritual, the meteor, where its bite lands, accuracy on foot) ran with them.

In the game itself, with pictures looked at: over a crowd, through a house, down onto a street of houses, on a Shinden's tail, biting, beside it,
cutting in, diving, low over the land, firing, and both settings pages. The stride drawn stayed within about 2 ticks of 48 of the server's.

### Not tested, only written and compiled

- Two aircraft at once, changing aircraft, a pilot getting out in the air, slowing down on purpose.
- Losing it behind a hill, and its searching. Low over the sea.
- Landing on a glass roof or a thin platform. A tank or hostile mobs round its feet.
- A real server with several players, and how heavy it is on one. The limits on its work are in the code; nobody timed them.
- Other mods' aircraft.

### Worth trying yourself

- Fly a Shinden past it and turn hard: whether it feels dangerous but fair is yours to judge. The speeds are on the second settings page.
- Lead it over real mountains and a real village.
- Fight it with a friend in a second plane.

## Known limits

- An aircraft has no roll or pitch it can read, only its position and movement.
- Other mods' aircraft are recognised if they carry somebody, aren't creatures, and are off the ground. None was tested.
- It clears hills with its body and legs. A wing tip can still pass through a peak beside it.
- A landing or crash smashes what's built and trees, not hills. Only the crater goes into the ground.
- `ghidorahAggressivePursuitSpeedMultiplier` and the others are of the aircraft's cruising speed. Far faster modded aircraft will simply outrun it.

## Files

**Java, new** (`src/main/java/com/npjt25/godzillaminusone/`): `entity/GhidorahBody`, `entity/GhidorahHunt`, `client/harness/HuntScenes`.

**Java, changed:** `entity/GhidorahEntity`, `entity/WyvernPose`, `entity/Destruction` (footprints), `entity/Collapse` (its switch),
`client/render/GhidorahModel`, `client/ModConfigScreen`, `client/harness/ShotsHarness`, `Config`.

**Tests changed:** `gametest/GhidorahGameTests`, `gametest/GhidorahMeteorGameTests`, `gametest/ModGameTests`, `gametest/OdoGameTests`, `entity/OdoChecks`,
`client/harness/GGhidorahScenes`. In `entity/EmilyEntity` one method was made public for a test, nothing else.

**Animation:** `animations/entity/ghidorah.animation.json`. New: `fly_bite`, made by `tools/make_wyvern.py`. The others are untouched.

**Other:** `lang/en_us.json`, `.github/workflows/build.yml` (the `hunt` picture job), `README.md`, `CHANGELOG.md`, `CONFIGURATION.md`.
