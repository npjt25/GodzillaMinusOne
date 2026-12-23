# Godzilla Minus Zero after the Emily

He lies in wait on the sea floor behind a parked Emily, and comes after her as she takes off. The timing follows the
33.15-second reference film, second for second.

## Setting it off

1. Find sea at least 8 blocks deep, with about 60 blocks of it behind the Emily and a long clear run ahead.
2. Have a living Godzilla Minus Zero within 600 blocks (`/summon godzillaminusone:godzilla_minus_zero`).
3. Get in. He goes under and can't be seen or heard, but a Monster Radar still finds him. Wait as long as you like.
4. Press **W**, and hold it.

To try it without the wait or the distance, get in and use `/godzilla emily start`. The other commands are in
[COMMANDS.md](../COMMANDS.md#the-emily), and every setting is in the `emily_chase` section of
[CONFIGURATION.md](../CONFIGURATION.md).

**To see him** from her controls, press **F5** twice for the view from in front, or hold **Left Control** and look behind.
In the usual view he's behind the camera.

## What happens when

| Seconds | Ticks | His stage | |
|---|---|---|---|
| 0–4 | 0–80 | `UNDERWATER_APPROACH` | He comes up off the bottom, all of him still under. |
| 4–6 | 80–120 | `DORSAL_REVEAL` | His fins cut up through the surface, the tallest first. |
| 6–8 | 120–160 | `SURFACE_BREACH` | Head, neck, chest and shoulders burst out. |
| 8–10 | 160–200 | `FORWARD_DIVE` | He throws himself forward and comes down on his chest. |
| 10–13 | 200–260 | `SWIM_ACCELERATION` | Level in the water, tail driving, faster and faster. |
| 13–29 | 260–580 | `HIGH_SPEED_PURSUIT` | About 8 blocks behind her tail, as fast as she goes. She leaves the water at 26 s. |
| 29–30 | 580–600 | `BITE_PREPARATION` | His head comes up and his jaw opens. |
| 30–30.75 | 600–615 | `UPWARD_LUNGE` | He lunges up at her tail. |
| 30.75–31.25 | 615–625 | `BITE_CLOSURE` | His jaws snap shut. |
| 31.25–33.15 | 625–663 | `MISSED_BITE_RECOVERY` | He falls back into the sea. |
| after | 663 on | `AFTER_HER` | He goes on after her, for as long as there's deep water ahead of him. |

Before it he's at `AMBUSH_POSITIONING` and `AMBUSH_WAITING`. If he catches her, `SUCCESSFUL_BITE` comes in place of the
rest, and he goes under (`SUBMERGE`). `COOLDOWN` is the 5 minutes he leaves Emilys alone afterwards.

## Once she's away

- **His speed** is hers, up to 32.2 blocks a second, which is hers at 67% throttle (`emilyChaseGoesOnThrottle`). Any faster
  and she leaves him behind.
- **Slower than that,** he closes to 8 blocks behind her tail and stays there, under her if she's high up.
- **Low over the water,** within his reach, he tries for her again, 8 seconds or more after the last time.
- **Land, shallows or ice ahead:** he's himself again, on his feet and still after her. Back in deep water, with her in the
  air, he swims after her again.
- **King Ghidorah within 160 blocks:** he drops her and goes for him.
- **On land with her over 480 blocks off,** he still heads her way, but goes for anyone he meets.
- **He gives her up** once there's nobody aboard.
- To have him go under after the bite instead, as before, turn `emilyChaseGoesOn` off.

## Pictures

Taken in the game by CI (`client/harness/ChaseScenes.java`), with the game slowed down so its software renderer keeps up
(run 51310324400, commit `da0bd33`). The bare and black patches are sea it hadn't drawn yet.

![His fins coming up, breaching, coming down on his chest, and that seen from the Emily](01_up_and_over.webp)

![Gathering speed, flat out, from the Emily, and close to](02_after_her.webp)

![She leaves the water; the lunge from ahead; his jaws at her tail; falling back](03_the_bite.webp)

![Caught, and broken up in his jaws](04_caught.webp)

With shaders (Oculus, Complementary):

![Breaching, coming down on his chest, flat out, and the lunge](05_with_shaders.webp)

**Against the film,** by eye: the order, the poses and the timing follow it. The water is the biggest difference. In the
film it's a bank of mist as high as his fins, that all but hides him. Here the white water comes about halfway up them,
with thinner mist above and behind, so you see more of him. The film also cuts between cameras; here it's one unbroken run, seen from wherever
you look.

## How fast he has to swim

As her pilot opens the throttle, the server works out her whole takeoff at full power from her real flight physics. From
that it finds the one swimming speed, and how steeply she climbs, that bring his teeth 2 blocks short of her as his jaws
shut. After that he keeps to it whatever she does. He's never moved up to her, sped up to catch her, or slowed to
spare her. His bite is tested against her real parts, four times a tick, where his jaws really are.

## Measured in the game

From the game tests of run 51304524231 (commit `30e9133`): a real world, him and her on the sea, and the throttle worked
by the test.

| Throttle | How it came out |
|---|---|
| Held from start to finish | She got away. The nearest his teeth came was **1.98 blocks**. |
| Let go for 2 seconds, at 15 s | He had her at 19.8 s. |
| Let go for good at 3 s | He had her at 13.5 s. |
| Held, and her pilot gone at 12 s | He came on just the same. |
| Held, and he's taken away | She flew on, with her usual flight figures back. |

On paper, letting go for half a second is enough for him to catch her.

**The clean run,** his top speed 24.8 blocks a second:

| Seconds | Her speed (blocks/s) | His speed | Snout to tail (blocks) | You suggested |
|---|---|---|---|---|
| 4 | 3.9 | 12.9 | 140 | 145 |
| 6 | 5.7 | 12.4 | 132 | 130 |
| 8 | 7.6 | 6.2 | 129 | 115 |
| 10 | 9.4 | 12.4 | 115 | 105 |
| 13 | 12.2 | 24.8 | 88 | 90 |
| 16 | 15.0 | 24.8 | 55 | 65 |
| 19 | 17.7 | 24.8 | 30 | 45 |
| 22 | 20.5 | 24.8 | 13 | 30 |
| 25 | 23.3 | 24.8 | 4 | 18 |
| 26 | 24.1 | 24.8 | 2.9 | 14 |
| 28 | 25.1 | 24.8 | 2.6 | 8 |

He closes sooner than you suggested between 16 and 28 seconds. Her speed goes up evenly over 26 seconds and his stays
the same, so this is where the two put him. Your spec put steady speed and the near miss ahead of these figures.
Between 28 and 30 seconds he drops back a little, as his head goes under to come up at her.

Other distances and timings (`/godzilla emily simulate`, and the game tests on paper) all come out as a miss by 2 blocks
or more with the throttle held.

`/godzilla emily report` gives this table for the last chase in your own world.

## His animations

Twelve new clips, `animation.gojira.emily_*`, in
`assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json`, on his own skeleton. His model, textures
and every clip he had before are as they were. One clip runs on into the next: in the test's whole chase, no part of him
moved more than 5.2 blocks in a tick beyond his swimming on (his tail's tip, lashing).
