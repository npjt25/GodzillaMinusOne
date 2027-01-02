# 0.2.0: The Pursuit & Combat Overhaul Update

For Minecraft 1.20.1, Forge 47.3.0 and GeckoLib 4.8.4, as before. Existing worlds load as they are: everything new
starts at its defaults, and no preset is applied until you choose one.

## Thirty-sixth round: a mine's effect on Minus One, and Minus Zero's underwater display

- **Once a naval mine has gone off on Godzilla Minus One as he swims, his head stays up out of the water** for as long as he's after you, instead of
  going back under when he's done snarling. It goes down a few seconds after he's lost you. His mouth being up there, a second mine that touches it is caught
  in his jaws.
- **He snaps at the air** 3 times every 2 minutes of that chase, at random moments.
- **His mouth opens a little whenever he growls,** in the water or on land.
- **Minus Zero's underwater display lights up again.** The pictures his plates' and eyes' glow is drawn from were made for an earlier model of his and
  never remade for the one he has now, so since then nothing on him lit up. They fit him again, and a game test fails if they ever don't.
- **It works in ordinary oceans.** He was too tall to swim in less than about 25 blocks of water, so in most of
  Minecraft's seas he stood: a diver saw his legs at best, his glowing plates and eyes were up in the air, and under 15 blocks it never
  started at all. Now he lies down and swims for it, as low as the bed allows, in any water from 8 blocks deep.
- **It no longer breaks off as you swim up or down.** Your eyes passing the top of any block of water used to count as coming up for air.
- **His head no longer ends up on top of you during it.** He kept his distance by his hips, and lying down to
  swim his head is some 35 blocks ahead of them; he now turns aside before it's within 20 blocks of you.
- **New command, `/godzilla display`** (operators): he does it at you now, or you're told what's in the way.

## Thirty-fifth round: Godzilla Minus One's breath out of the sea

- **Swimming in deep water, Godzilla Minus One now breathes his atomic breath there,** in an animation of its own after the owner's film. He only
  ever did it standing before. It waits for just what his breath on land waits for (the same recharge, `rechargeSeconds`, the same distance to
  his target, `minTargetDistance`), and also for 20 blocks of water under him.
- **What he does** (22 seconds, 4 of them getting his breath back): swims on, lower and slower, as his plates are driven out one by one from the tip
  of his tail to his neck; heaves his body up out of the water, his head last; curls over till his snout points down and his shoulders are above his
  skull; throws himself back, arms up through the water; and snaps forward to fire, 16.1 seconds in. The beam's out 2¼ seconds. What it struck goes
  up a quarter of a second after it ends. Then he sinks back and swims on.
- **His plates slide out along their own length and slam home as he fires.** None of them is stretched.
- **The sea answers wherever his body is:** a bow wave and wake, a burst of water off each plate, the water lit cyan from below, sheets of it
  running off him as he rises, drips from his jaw, steam under the beam. It follows `takaoParticleMultiplier` and the game's particle setting, and thins out
  with distance. No blocks are changed for it.
- **The water's soft-edged:** its own spray, foam and mist, instead of hard squares. The steam any breath raises where it crosses water uses them too.
- His breath on land, its damage and its explosion are as they were, and so is Minus Zero.
- **Dead fish no longer float up waterfalls.**
- **Ghidorah's bite lands where it's drawn:** one he began while sniffing the ground or looking round was drawn off to one side or into the ground. All the monsters' idle habits now die away as they attack.
- **King Ghidorah no longer steps up on a building he's just walked through:** his footprints now and then heaped earth on its fallen planks, under his own foot.

## Thirty-fourth round

- **No more white dots round Godzilla as he charges his breath.** (Both Godzillas.)
- **New setting, `ghidorahBiteReach`:** how far Ghidorah's bite reaches on foot, 30 to 45 blocks (38, as it was). It's on his second settings page too.
- **Minus Zero heals in round two.** Up again after King Ghidorah has brought him down, and at half his health or less, he gets back what each
  blow takes 5 seconds after it. It never takes him above half.

## Thirty-third round: the Shinsei Maru's crew

- **You can look all round her from the wheel again.** Your character still faces her bow; only your view turns.
- **Her gun fires faster:** nearly seven rounds a second with the trigger held, up from five.

## Thirty-second round: Ghidorah's lightning at planes

- **35% of Ghidorah's lightning breath at a player in a plane strikes.** All of it used to be aimed true. One that's to miss goes by 8 to 12
  blocks clear of the wings. On foot nothing's changed.

## Thirty-first round: glitches put right

- **Animations no longer jerk or twist as one goes over into another.** The maths library the game comes with (JOML 1.10.5) has a sign wrong in the
  function that turns a joint's rotation into angles. A joint turned far to one side, such as Ghidorah's folded shoulders, could be drawn up to half a
  turn out during every fade. The mod now works it out itself (`entity/Turns.java`).
- **King Ghidorah's heads stay steady as a scene ends.** They took the long way round from the scene's pose to his own.
- **Ghidorah has its eyes back.** An earlier round had tilted them twice, which sank them behind its lids.
- **King Ghidorah never fires behind himself.** He turns to where he's aiming, and backs off first if it's too close under his necks.
- **Godzilla's death animation is back,** both Godzillas, however they die: he collapses, lies there, and only then is gone. He used to topple over
  sideways like an ordinary mob.
- **The Odo monster's searchlight jumpscare is back,** after the owner's clip: the light finds him, he whips round to it, rears up roaring with his
  arms out, then drops his head and charges it. Two seconds from light to charge.
- **The Odo monster no longer flashes an attack's first pose for a frame** when he comes into view partway through it.
- **Minus Zero breaches higher** as his chase after the Emily begins, by about 9 blocks, and then goes after her as before.

## Thirtieth round: no monsters on Peaceful

- **On Peaceful none of the six monsters can come into the world at all,** by egg, command, encounter, meteor or storm. They used to appear for a
  moment and then vanish. Any already there when you switch still despawn, as Minecraft's own monsters do.
- **What was on its way waits.** A sleeping meteor doesn't wake, a coming encounter holds, and a Godzilla Minus One who went back to the sea keeps
  his record, wounds and all, until the world is on Easy, Normal or Hard.
- The commands that begin an encounter, a meteor or King Ghidorah's entrance say so on Peaceful instead of starting.

## Twenty-ninth round: Ghidorah on its feet, coming down, and after aircraft

Only the one-headed Ghidorah: King Ghidorah and G-Ghidorah are as they were. What was tested and how is in [GHIDORAH_REPORT.md](GHIDORAH_REPORT.md).

- **Small mobs can't hold it up.** It used to stop and stamp on each one by its feet, over and over. Now it walks on: what a foot comes down on is
  crushed, what's beside a foot is pushed aside, and what's between its feet is left alone.
- **It gets itself unstuck** in steps: it pushes small mobs away, goes round, breaks what it can, flies over what it can't, then tries the other side.
  It no longer spends its lightning on whatever it's up against.
- **Its body breaks what it touches:** legs, chest, claws, neck and tail go through houses, its wings only through glass and leaves. Metal stands up to
  all but its legs and chest. Each foot leaves a shallow print. Flying over a house does nothing to it.
- **It lands through roofs,** and harder landings smash more. Brought down at half health, it **crashes**: a crater, houses within 15 to 22 blocks in
  ruins, and a short slide before it starts struggling.
- **It hunts aircraft** in more ways than from behind: cutting in from the side, climbing and diving, flying beside the cockpit to look in, and
  following low over land and sea. It banks, gathers and loses speed with weight, and can be shaken off.
- **It bites aircraft in the air.** One bite damages a healthy plane but doesn't bring it down. A second bite on the same Shinden does more.
- **Its lightning leads an aircraft,** then follows it only slowly, so a hard turn as it fires can get you clear.
- **It loses sight of you.** Out of its sight and hearing for 25 seconds, it gives up.
- **27 settings,** on two pages of the settings screen.

## Twenty-eighth round: the Odo Island Monster, hunter

Only him: Godzilla, the Ghidorahs and everything else are as they were. What was tested and how is in [ODO_REPORT.md](ODO_REPORT.md).

- **His bites and stomps hurt what they touch.** His jaws are followed through the bite as they're drawn, and hurt whoever they shut on, once, as they
  shut. They don't reach through walls. His stomp comes from the foot that comes down (it used to come from beside the other one): all of it within
  2.5 blocks, half to 4, only a push to 6.
- **A player on foot can dodge.** He's committed from half way into a bite, and misjudges about one in ten at someone on the move, never twice
  running. Villagers, golems, tanks and planes he doesn't miss.
- **In a frenzy each attack finishes** before the next begins. They used to cut each other short.
- **He grabs and throws,** now and then: up in his jaws for a second and a half, then nine blocks off. At most every 30 seconds, and never enough
  to kill by itself.
- **His feet stay where he puts them.** He takes about a second to get to a run, pulls up over a few blocks, slows for sharp turns, and can
  overrun someone who dodges.
- **His head leads, and his neck, body and tail follow,** each a little later. He breathes, blinks, sniffs, tilts his head, scratches at the ground,
  and carries himself by his mood.
- **He can be hidden from.** He sees less in the dark, off to one side, behind cover, and when you crouch. He hears steps, doors, broken blocks, guns,
  engines and explosions, walls muffling them. Losing you, he goes where he last saw or heard you, and searches for 15 to 30 seconds.
- **He may stare, come to look, or creep up on you** before he charges.
- **A searchlight makes him start back first,** then roar and come for it. A second light no longer makes him begin again.
- **Lighter on the server:** each of them looks round on its own tick, and he breaks what's in his way in one pass instead of two.
- **25 settings,** all in a section of their own and on two pages of the settings screen.

## Twenty-seventh round: Ghidorah in villages, and after planes; the Odo Island Monster

- **Ghidorah comes down through a village, not onto it.** It took rooftops for the ground, came down on them, and could hang over them on its
  wings for up to 25 seconds. It now lands on the ground beneath, flattening what's in the way.
- **It's fiercer in villages.** Iron golems and other mods' village guards are its prey too, it finds villagers and guards indoors within
  64 blocks, walks faster at them, and bites and stomps twice as often.
- **It goes after planes** (the Shinden and the Emily): on their tail, its jaws closing to 10 blocks, then falling back 15 blocks to fire its
  lightning.
- **A plane no longer kills it in one hit.** Flying one into it, or a burst of the Shinden's guns, takes a fifteenth of its health.
- **The Odo Island Monster** chases people about a fifth slower; it's as fast as ever at a searchlight. It walks up over whoever it's after and
  stomps on them, as well as biting. Once it's smashed a searchlight it calms down and looks about for five seconds where the light was, and only
  then goes looking for whoever was working it. (It used to know at once where they were, and went straight for them.)

## Twenty-sixth round: the Ghidorahs' feet

- **Ghidorah no longer freezes over what's at its feet.** Villagers, golems and other small mobs by the feet of Ghidorah, King Ghidorah or
  G-Ghidorah are stamped on and killed, whoever he's after.
- **All three walk through buildings,** flattening them as Godzilla does, and don't stand on rooftops. `breaksBlocks` and the
  `mobGriefing` rule turn it off, as they do Godzilla's.

## Twenty-fifth round: refinement

No new monsters. What was there moves, hits, sounds and breaks more believably. The full account, with what was tested and how, is in
[DEVELOPMENT_REPORT.md](DEVELOPMENT_REPORT.md).

- **Shinsei Maru:** her hull is closed all round, she rides the waves, and everyone standing on her goes with her: no more falling through or
  being left behind. The helmsman always faces her bow. The gunner stands behind the gun with a hand on each grip and turns with it. The
  railing round her roof is solid.
- **Nuclear bomb:** it gathers speed as it falls: 200 blocks in 16 seconds, landing at 23.7 blocks a second. From lower it lands sooner and slower.
- **Fish die round a Godzilla under water,** out to 200 blocks: at once near him, in up to 20 seconds at the edge. They float up dead and sink
  again after a few minutes. Dolphins, turtles, axolotls and frogs no longer die of his radiation.
- **Ghidorah** bites where its jaws close and stomps where its foot lands. Its attacks at a player on foot are true 85% of the time, never missing
  twice running; at anything else, always. It moves and turns with weight, and getting up at half health goes through stages.
- **G-Ghidorah** is heavier than King Ghidorah. His bites and tail whip land where he's drawn. His three beams on one target do less each, their
  recoil grows as he fires, and he wears out as his last health goes.
- **Both Godzillas** gather pace, pull up and turn gradually, look about them, go to see explosions, and lose interest in what isn't worth it.
- **Godzilla and King Ghidorah** brace for each other's charges, answer misses, and shift their ground.
- **The atomic breath** draws light in, dims the day and hushes the world before it fires, and leaves smoke and steam after.
- **Destruction:** what stands on nothing comes down, trees fall away from the blow, shockwaves shatter windows, water runs into craters, and a
  blast's crater stays radioactive for a while. A cabin of stripped logs is flattened, walls and all.
- **Sound:** far-off sounds come late, underwater ones are dull, and roars aren't drowned out.
- **Sixteen advancements,** a **Graphics & Sound** settings page with Low, Medium, High and Cinematic presets, and limits on particles and on how
  many blocks blasts look at in a tick. High is the mod as it comes.
- **Existing settings files keep your values.** Only settings still at an old default move to the new one.

## Twenty-fourth round: Peaceful, and back to the sea

- **On Peaceful, every monster of the mod despawns,** whoever spawned it, and you're told why. The setting `monstersStayOnPeaceful` is gone. A
  copper pyramid finished on Peaceful waits for another difficulty.
- **Godzilla Minus One leaves after a breath near a city.** Near is within 160 blocks of a village, a registered settlement, or four or more
  buildings of any kind. He makes for the nearest water he can swim in (up to 2,048 blocks away), after nobody on the way, goes under, and is
  gone after five seconds down there. If he's fighting King Ghidorah or the Takao, he finishes that first.
- **He comes back as he was.** A Minecraft day or two later he comes for a player as a natural encounter does, with the health, wounds and scars
  he left with: he doesn't heal while he's away, or on his way to the water. (`naturalEncountersEnabled` off: he doesn't come.) A Minus One who
  leaves at the end of a natural encounter is kept the same way for the next one.
- **Godzilla Minus Zero leaves once King Ghidorah is dead,** or G-Ghidorah, after looking down and roaring over him. He goes under wherever he can
  swim, and doesn't come back.

## Twenty-third round: the fight with King Ghidorah, put right

- **G-Ghidorah is no one new to Godzilla:** their first meeting no longer plays again once King Ghidorah has transformed.
- **While Godzilla charges in that scene, all you hear is his plates punching up.** His beam isn't heard until it's fired; nor are King
  Ghidorah's, at the end of round one.
- **No more slow motion:** King Ghidorah's takeoff goes half as quick again, and Godzilla's beam and the dodging of it twice as quick, so the
  scene is 42.4 seconds instead of 46.35. Voices and wingbeats in both scenes play at their own pitch, not slowed down.
- **Round two is Godzilla's.** Up again after King Ghidorah has brought him down, Minus Zero can't be brought down by that one again. King Ghidorah
  has no beams for him any more, gold or blue, and no building to throw: he bites, stomps, whips, and hauls him up into the air more often.
  Another King Ghidorah is a new fight, from round one. (Minus One is as he was: up once, and dead the second time.)
- **King Ghidorah flies 110 blocks back to transform**, not 60, and the one-beam kill begins from there. The setting is now
  `gGhidorahTransformDistance` (`gGhidorahFlyBackDistance` is no longer read). They keep sight of each other out to 240 blocks for it.
- **The end of round one:** King Ghidorah's middle head no longer turns right round on its neck for the second beam. It draws back off
  Godzilla's throat to beside his head, and fires from there.

## Twenty-second round: two scenes with King Ghidorah, and a better second breath

(The twenty-first round was taken back whole.)

- **Godzilla Minus Zero and King Ghidorah meet for the first time** (46.35 seconds). It begins by itself the first time a pair of them see
  each other, and never again for that pair, whatever happens to the world in between. They stare each other down and roar; Godzilla charges
  up plate by plate from the tip of his tail; King Ghidorah takes off, and twists his necks out of the way of the breath; it goes on through the
  storm's clouds, opens them, and goes off high above. King Ghidorah drops back to the ground, Godzilla is burnt by his own breath, and they fight.
- **The end of round one** (26.65 seconds). Down to a tenth of his health in his first fight with King Ghidorah, Godzilla is shoved off his
  stride and held from behind, and two of the heads finish him with a gravity beam each at point-blank range: 5 % left after the first, none
  after the second. He falls on his face, and his minute on the ground, as before, begins then.
- **Neither takes your camera.** Both are settings (`first_contact`, `king_ghidorah_round_one`), and both can be started, stopped and
  had again by command: see [COMMANDS.md](COMMANDS.md#godzilla-minus-zeros-scenes-with-king-ghidorah).
- **Minus Zero's double breath:** between his two beams he used to rear back as if he were beginning again. Now he keeps his head on
  what he's firing at and his mouth open from first to last; as the second lot of plates light he braces, and it drives his head and neck forward
  and kicks him back. Its damage, timing, reach and cooldown are as they were.

## Twentieth round: fairer fights with King Ghidorah

- **His blue anti-gravity beams** take a third of what they did from Godzilla (1/15 of his health, not 1/5), and he uses them on him twice a
  fight. Turned on a building or a player, they no longer catch a Godzilla standing near.
- **First sight:** he and either Godzilla roar at each other. No beams, lift or talons for 15 seconds, and beams already out at something else
  don't swing round onto Godzilla. He still waits for Minus Zero's first breath, as before.
- **Knocked down by him and up again, Godzilla hunts him** wherever in the world he goes, till one of them is dead, and goes after nobody else.
- **Seizing Godzilla in his talons:** he was kept too low, under his clouds, to get over Minus Zero's head, and hung inside him. He now climbs
  clear of him, comes over him and lifts him.
- **Ghidorah, stuck:** a mob or vehicle holding him up, or a mob at his feet, he kills at one stroke with his lightning breath, recharged or
  not. Only walls in his way: he takes off and flies over.

## Nineteenth round: King Ghidorah, village after village

- **A village with no villagers left** is done with once his blue beams have been at it: he goes on to another. He never goes back to one he's
  done with, not even for a building of it that he can still see. `villageDestroyedPercent` is gone.
- **His clouds** take 25 seconds to gather and 25 to disperse (`stormFadeInSeconds`, `stormFadeOutSeconds`, in place of
  `stormFormationSeconds` and `stormDissipationSeconds`), and drift along behind him, slowly catching up.
- **A copper pyramid** calls the King Ghidorah there is, from wherever he is; a new one comes only if there's none.
- **Sounds:** his blue beams' older sound is back, with the newer one; so is the sound of G-Ghidorah's dorsal fins growing. Minus One's roar
  after the Takao plays as it was recorded, not slowed. Minus Zero snarls as he breaches at the start of the Emily chase.

## Eighteenth round: clouds that gather, and new sounds

- **King Ghidorah's storm gathers**: its clouds fade in from nothing, drifting in from all round and growing as they come together, over
  15 seconds. When he dies they thin and drift apart the same way.
- **Risen out of Ghidorah**, King Ghidorah finishes his transformation, stands, roars, and only then do his clouds begin to gather.
- **A crater where he lands** out of the clouds (`landingCrater`, `landingCraterRadius`: 14 blocks. They replace
  `landingTerrainDestruction`, which was off).
- **25 new sounds** (the owner's), each at the moment it's named for, in place of what was there: Godzilla's two idle growls by turns, his
  death, the naval mine and the snarl after it, his roars before and after the Takao, a second atomic blast (by turns with the first); Minus
  Zero's bite, claws and roars 2 and 3; the nuclear bomb; King Ghidorah's Roar 2, his roar from 250 blocks off or more, blue beams, lift,
  knockback, landing, getting up, head growing back and change into G-Ghidorah; G-Ghidorah's heads, roar and death.
- **Sounds that played over one another** are gone: Godzilla's death (heard twice), the cries over King Ghidorah's change and G-Ghidorah's
  death, the claw swish under Minus Zero's, the second roar over the one after the Takao.

## Seventeenth round: soft storm clouds, a copper pyramid, and quieter messages

- **King Ghidorah's storm** is made of soft, round billows, as the owner's Ashfront page is, instead of boxes: nearly black underneath,
  charcoal above, with gold light inside ([more](storm/README.md)). Its bolts are shaped as Minecraft's own lightning is, in yellow.
- **The air round it** goes dark grey and hazy out to 600 blocks, more the nearer you are. A shader pack that asks can be told of the storm.
- **A copper pyramid with a lightning rod on top** calls him down: the storm begins after 20 seconds, and he lands 70 blocks away.
- **Destroying a village, he turns on a player he sees**, and then on the villagers, before the buildings (he still lifts one with his blue
  beams as he arrives). Godzilla Minus Zero comes before everybody.
- **Settings for the messages and the black rain** (client settings, and the last page of the settings screen): `showModMessages`,
  `showBlackRainMessage`, `enableBlackRain`, `enableAtomicBreathBlackRain`.
- **Black rain** is soft streaks and drifting veils of it, not specks.

## Fixes

- **Ghidorah at half health:**
  - **The spear missed:** the Lightning Rod Spear only looked for creatures within 2 blocks of each 16-block section of
    its path. A spear that struck Ghidorah's side (it's 24 blocks wide) while its middle stood in the next section
    missed. The spear now looks 16 blocks round.
  - **Unhurt and frozen:** it was shot-immune whenever it was up, and when it lost its target it flew back to where it
    first came from, out where nothing ticks, and stood there forever. Now:
    - it's shot-immune only while it's down;
    - it gets up with half its health plus a sixth (more if it was above half) and takes off;
    - once it's up, everything hurts it again, and half its health brings it down again;
    - if it loses its target, it circles where it last saw it.
- **Ghidorah's lightning:** it was drawn from the wrong place, because the new eye-glow pass overwrote where its mouth
  is. Both Ghidorahs' renderers are fixed.
- **Ghidorah's meteor built "at once":** used by the commands and by landing straight to sleep, it laid down nothing.
  A budget overflowed to a negative number.

## Combat animations (from the Godzilla -0.0 Bedrock add-on)

These moves were retargeted onto the mod's own Minus One and Minus Zero models by `tools/retarget_bedrock.py`. Their
models, textures and proportions are unchanged. Details are in [ANIMATION_REPORT.md](ANIMATION_REPORT.md).

- **Tail swipe (both):** a whole-body turn on the foot he pivots on, left or right. His tail's path drives its blows,
  and what's under the tail's downwash is hit too. Your tail-whip sound is timed to the crack.
- **Stomps (two, both):** they hit where and when the foot lands, with a ring and dust.
- **Scratches (two, both):** they hit as the claws cross in front of him.
- **Claw-up (both):** the add-on's held claw pose, played by `/godzilla animation preview claw_up`. The add-on never
  plays it either.
- **Three roars (Minus Zero):** territorial (on his own), aggressive (at a rival or a foe he's going for) and dominance
  (to cow someone at his mercy). Which one depends on his mood, never the same twice running.
- **Atomic charge and firing (Minus Zero):** his plates light on the add-on's 20-stage timing, tail to neck, each one
  punching up and crackling as it lights. It's fitted to the game's own breath timeline, including Full Power and his
  second blast.
- **Playing as Godzilla:** the scratch uses the new scratches (the tail whip is still the old spin). Three new keys: **Y** stomps, and as Minus
  Zero **I** and **O** are his challenge and dominance roars (**K** is still his territorial one). Each is also a
  command (`/godzilla stomp`, `roar2`, `roar3`) and can be rebound under Controls.
- **The 0.1.0 animations** are still there, as the config's legacy ones: `updatedMinusOneTailSwipe` and the
  `updatedMinusZero…` settings. Backups are in `backups/animations-0.1.0/`.

## The atomic breath's trench

- **Where:** wherever the beam runs along the ground, skims it or tears into it, a continuous trench follows it.
- **Its shape:** ragged at the edges, dug out in the middle, deepest where the beam runs along the ground.
- **What it leaves:** its floor and broken edges are scorched (blackstone, basalt, tuff, deepslate), with dust, smoke and
  debris, and steam over water.
- **What it leaves alone:**
  - a beam fired into the sky, or high over a valley;
  - bedrock and unbreakable blocks;
  - blocks with stored contents (chests and the like);
  - registered settlements;
  - anywhere `godzillaBreaksBlocks` or `mobGriefing` is off.
- **Its cost:** it digs a bounded number of blocks per tick (`terrainBudgetPerTick`).
- **Accessibility (client):** camera shake, reduced motion, no flashing, no blur, and particle amount.

## Natural encounters

**How one unfolds.** Now and then, days apart, a Godzilla comes for a player on his own:

1. **The signs of him:** rumbling, far-off footsteps, a roar, the sea stirring, animals running, villagers sheltering,
   and the radar crackling.
2. **His approach:** unseen. Nothing is force-loaded for him.
3. **He shows himself and looks.** Then he perhaps follows or fights.
4. **He goes back to the sea.** The village comes back out, and the encounter is written into the world's history.

**Types:**

- **Ocean:** stalking from under the water. He watches, circles, perhaps shows himself, comes after them and sinks out
  of sight, sometimes only to come back.
- **Village:** at a village or a registered settlement, with its warning and invasion.
- **Coastal:** he comes ashore.
- **Investigation:** inland.

**Personalities:**

- **Minus One** is territorial and animalistic: easily provoked, vocal, and drawn to where people are.
- **Minus Zero** is patient and unsettling. He watches from under the water, stalks, stares people down with his display
  or his roars, vanishes and comes back, and spends long spells perfectly still.
- **Their states:** calm, curious, alert, territorial, intimidating, stalking, aggressive, enraged, exhausted, retreating
  and dormant.

**Limits on when they come:**

- cooldowns of 3–5 days between natural encounters, and 5 days before a settlement is invaded again;
- none within 300 blocks of the world's spawn;
- one encounter per dimension at a time, with fewer for players who've had one lately;
- dimension switches.

**What's saved:** everything is the server's and saved with the world. An encounter carries on after a reload or a
restart where it was.

**Settlements:** register your own builds with `/godzilla settlement register`. By default, a natural invasion spares
the settlement's buildings (`naturalSettlementTerrainDamage`).

## The air-raid siren (new block)

- **When it sounds:**
  - a monster comes within its detection radius on his own;
  - a settlement's warning starts near it;
  - it's powered by redstone;
  - you switch it on by hand (using it while it's sounding switches it off).
- **Winding down:** it stops `automaticDeactivationSeconds` after the last thing that set it going: a warning, your
  hand, or a monster or redstone once they're gone.
- **Nearby sirens** sound together, and only one of them plays the wail.

## Monster Radar

- **The plain radar** is unchanged: green, then yellow within 400 blocks, then red within 150.
- **The advanced radar** (on by default) shows:
  - roughly which way (an arrow and a compass point) and how far;
  - what it is, if it can tell;
  - whether it's coming closer, and whether it's under the water;
  - how many more there are;
  - with nothing on it, where the last one was.
- **The advanced radar's colours:**
  - red within 100 blocks;
  - orange coming closer;
  - purple for something it can't name (an encounter's Godzilla before he shows himself, or Ghidorah asleep in his
    meteor);
  - white when the signal is lost (near an atomic blast or with radiation in you).
- **Its readings** wander more the less certain it is and the deeper he is, and it beeps as one comes into the red.

## Ghidorah: the fallen star (Section 27)

The world's first Ghidorah now arrives inside a meteor:

1. **The fall:** a burning, tumbling rock comes down a slant out of the sky, with fire, smoke and a growing roar.
2. **The impact:** it lands with a flash, a blast of dust and shaking ground, and your ears ring.
3. **The meteor:** it stays as a real structure of meteorite, blackstone, basalt, tuff, deepslate, obsidian and magma,
   with dark veins.
   - At scale 1 it's about 52 × 64 × 48 blocks before its knobs and fractures. That's the 48 × 48 × 42 asked for,
     enlarged so Ghidorah fits inside curled up, with at least 3 blocks of rock all round him.
   - It's partly buried.
   - It's laid a bounded number of blocks per tick, only where chunks are loaded.
4. **Asleep:** it lies dormant for as long as it takes. Now and then you hear a rumble, a pebble falls, or gold
   flickers in a crack. It shows on the radar as an unnamed blip.
5. **Waking:** when a player stays near its outside for a while (creative players too, if set), it wakes. A thud
   inside, cracks lighting gold, trembling and a muffled cry.
6. **The breakout:** he breaks out, taking only the meteor's own rock with him; your builds stay. He roars, spreads his
   wings and takes off.
7. **The invasion:** he flies to the nearest village or settlement. Its sirens wail and its villagers shelter, then his
   invasion begins.

The meteor's progress is saved and picks up where it was. The old entrance remains when `meteorEntrance` is off.
Admin commands run each stage by hand (see [COMMANDS.md](COMMANDS.md)).

## Ghidorah's redesign (Section 28)

- **The skeleton, body, footprint, wingspan and render scale** are kept.
- **Head:**
  - a tapered skull and jaw, and heavy V-shaped brows;
  - forward-set pale yellow-green eyes that glow while it lives;
  - a nose ridge, cheekbones and cheek spikes;
  - horns with roots and growth rings;
  - 22 upper and 20 lower teeth.
- **Neck:** a tenth shorter.
- **Armour and spikes:** armour plates and spikes on the neck and back, heavier shoulders and chest, and three rows of
  dorsal spikes.
- **Wings:** knuckle and elbow claws, and veined membranes.
- **Legs and tail:** armoured legs, clawed toes, and a barbed tail tip.
- **Before-and-after renders** are in `docs/v0.2.0/ghidorah/`.

## King Ghidorah's overhaul (Section 29)

- **Heads:**
  - broader skulls, tapered muzzles, and V brows over forward-set eyes;
  - six eyes, all visible from the front and glowing;
  - cheek spikes, and crowns of ridged horns;
  - 28 upper and 26 lower teeth, gums and tongues;
  - each head a little different.
- **Necks and body:** scaled necks with scutes beneath, an armoured chest and shoulders, darker dorsal spikes, sharper
  toe claws, and barbed tail tips.
- **Wing hands:** each wing hand is a palm with three jointed, taloned fingers, posed in every move.
- **Texture:** a 1024 texture with rounded, overlapping scales.
- **The Ghidorah → King Ghidorah transformation** is rebuilt from both new models.
- **Size:** his world size, health, beams and behaviour are unchanged.
- **Before-and-after renders** are in `docs/v0.2.0/king_ghidorah/`.

## Skins

Minus One's and Minus Zero's textures are now your repainted ones (red inside the mouth). Their corpses match. The
old textures are in `backups/textures-0.1.0/`.

## Commands, settings and presets

- **The `/godzilla` admin commands:** encounters, behaviour, settlements, cinematic control, animation previews,
  debugging, presets, and Ghidorah's meteor. See [COMMANDS.md](COMMANDS.md).
- **Settings:** 101 gameplay and 6 client settings are new. All of them are listed in
  [CONFIGURATION.md](CONFIGURATION.md).
- **The settings screen** has a new **Pursuit & Encounters** page.
- **Presets:** Survival, Horror, Cinematic and Performance. Changing a setting by hand switches it to Custom.

## Second round

**Godzilla**
- **Playing as Godzilla (Walkers / ReMorphed):** Z is now the Godzilla -0.0 add-on's tail swipe, as the mob's. His body
  turns round on the foot he pivots on, on every player's screen, while your own view stays put. His tail hits what
  it's drawn going through. The 0.1.0 spin is still there with the legacy setting.
- **Minus One's entrance roar:** I (or `/godzilla roar2`) when you play as Minus One.
- **Sea life:** fish, squid, dolphins, axolotls, turtles and frogs are never his targets. His radiation kills fish and squid
  within 24 blocks (times his size), the mob's and a player's alike. (Until the twenty-fifth round, the others too.)
- **Minus Zero's underwater display** now also starts while he wades with the water a quarter of his height up. In
  most seas he's too tall to swim, so before it hardly ever started.
- **Minus Zero's dorsal fins** are remodelled by `tools/make_minus_zero_dorsals.py`:
  - taller, sharper and branching, with the tallest over his upper back;
  - smaller rows either side, leaning out;
  - narrower, swept-back ones down his tail;
  - a three-pronged crown near the end of his tail on one shared foundation.

  Dark at rest; every part of them lights with its plate in his charge. Minus One's are unchanged. Renders are in
  [minus_zero_dorsals/](minus_zero_dorsals/README.md). The model before is in `backups/models-0.2.0-minus-zero/`.

**King Ghidorah**
- **Roar 2:** a second, grounded roar, 3.8 s long:
  - his necks collapse low;
  - they whip up and are thrown back into a trident;
  - all three heads lunge forward roaring, each its own way.

  His standard roars alternate Roar 1, Roar 2, whoever they're at. Where he is in the sequence is saved with him. In
  the air he roars Roar 1, and Roar 2 waits for the ground. Playing as him, K alternates the same way.
- **His faces:**
  - eyes set high and looking almost straight ahead, so all six show from the front, with slit pupils;
  - brows coming down in a V;
  - horns swept out and longer;
  - a spiked chin;
  - layered spikes down his lower cheeks and along his jaw.

  Renders are in [king_ghidorah_face/](king_ghidorah_face/README.md). The transformation is rebuilt from the new model.
- **Small craters** where his feet come down: 7 blocks across and 2 deep as he walks, 10 across and 3 deep for his
  stomp. They're smaller than Godzilla's footprints, and a player as him leaves them too.

**Ghidorah's falling meteor**
- It's black, scorched rock now, its leading side a dull molten red. The game's own fire burns over it and streams off
  behind it, with dark smoke. The white flashes and the additive glow that washed it out to white (under shaders
  especially) are gone.
- The older entrance (with "Meteor Entrance" off: the meteor of Ghidorah's own model) had a near-white shell on its
  leading edge. It's now fire, deep red through orange to yellow, over near-black rock (`tools/make_wyvern.py`). The
  transformation's sheet is rebuilt with it.

**The Shinsei Maru**
- **Full ahead:** once she's been flat out for a second, sneaking to let go of the wheel sends you straight to the gun.
  She holds her course full ahead with nobody at the wheel. Taking the wheel again ends it, and so does running aground
  or nobody being aboard her for 10 s.

**The Odo Island Monster**
- As hard to kill as the Wither: 300 health and armour 4 (it had 600 and 16).
- Once he's killed a player he calms down and goes back to wandering.
- After smashing a searchlight he searches round where its operator was, instead of knowing where they are.
- Down to a quarter of his health he runs for the sea, goes under and is gone.
- Caught in a searchlight, he shrieks at once and strides at the light as he roars (a new clip,
  `animation.odo.roar_stride`, made by `tools/make_odo_roar_stride.py`).

**New tests:**
- the cruise;
- sea life;
- the Odo monster's health, calming down, fleeing and search;
- King Ghidorah's roars alternating, and saved;
- Roar 2's length and bones;
- the remodelled dorsals in the model test;
- in-game checks of the player's swipe and of Minus One's entrance roar.

## Third round

**Godzilla**
- **Minus Zero's underwater display, fixed:** in real play it never got the chance. Seeing a player under water, he
  went on charging his breath, roaring or attacking, and each of those kept it from starting. Now a diver in his sight
  (when the display's chance comes up) cancels a breath not yet fired and holds off his attacks and roars until he's on
  display.
- **Tail whips 1.5x faster** (`tailWhipSpeed`, 1.5; the durations in the config are divided by it), for both of them,
  the mob's and a player's. The crack of the whip sound stays on the blow.
- **Minus Zero's Tail Strike:** the plate at the tip of his tail punches up and lights (1 s), then his tail swipe comes
  round as the strike: twice as hard, destroying what it hits. The plate stays lit through the swipe and goes dark once
  it's over. Playing as him (X) does the same. With the add-on's swipe off (`updatedMinusZeroTailSwipe`), the 0.1.0
  strike is still there.
- **Minus Zero's dorsal fins 15% smaller**, heights, widths and depths, each about its foot. The crooked tops are
  straightened: each central spike now tapers in one straight line (it used to step out and kink near its top).
- **Fixed:** his walk's footfalls (which hurt what's near) went off while the tail whip turned him round.

**King Ghidorah**
- **His eyes are back** as they were before the face rework: smaller, set out on the skull and turned 28 degrees out,
  under the original brows. The horns, chin and cheek spikes from the rework stay.
- **Roar 2 roars upwards:** through the roar his three snouts are held 35 degrees above the horizontal (they were
  about 60 degrees below it, at the ground), then come down smoothly into his stance.

**Every model: moves cut in at once.** Godzilla's, the Odo monster's and King Ghidorah's moves, and Ghidorah's, no longer
blend in from whatever came before: each starts on its first frame, and a move cut short by another is replaced at
once. The hit timings that counted the old blends (Godzilla's stomps and scratches, Minus Zero's roars' sounds,
Ghidorah's bite, stomp and lightning) moved with them, so the blows still land as the jaws close or the foot comes down.
Every animation file was checked against its model: no animation moves a bone its model doesn't have.
- **A charge cuts his roar:** a Godzilla set charging part way through a roar (G-Ghidorah's breath sets Minus Zero's off)
  played the rest of the roar over his charge, his beam going into the ground. The roar's now cut as he starts.
- **Minus Zero's breath hits where it's seen:** in his own charge he fires crouched, but his beam's hits, blast, trench
  and particles were still worked out from his old charge's pose, some 17 blocks above the beam as drawn (`tools/check_beam_pose.py`
  checks them against the animations).
- **Presets stay set:** applying one could lose some of its settings, as the config file was read back while they were
  still being set. It now checks that they stayed, a fraction of a second as it's applied.

## G-Ghidorah (new)

King Ghidorah mutated by Godzilla Minus Zero's atomic energy: a second-phase boss. Renders, the transformation's stages
and testing instructions are in [g_ghidorah/](g_ghidorah/README.md).

- **His model** (`tools/make_g_ghidorah.py`): King Ghidorah's skeleton (every bone of his, so every animation of his
  plays on him) with:
  - Godzilla-like heads: broad, blunt snouts with a flat front, small eyes deep under heavy brows, short jagged
    cranial spikes in place of horns, cheek blades, heavy square jaws, big uneven teeth;
  - thicker necks: armour bands down their sides, ventral scutes, spikes down their backs;
  - crystalline dorsal plates (Minus Zero's formations), each on its own bone: three rows down his back, the largest
    from his shoulders to the middle of his back, and one down each tail;
  - heavier thighs and calves; serrated blades at his tail tips;
  - a charcoal skin (#16191B to #666C6B, the underside #77766A), horns #25282B, claws #17191C, teeth #B9B3A0,
    reddish-brown wing membranes (#75423B), and atomic cyan (#00D9FF / #B3F9FF) in his plates and eyes.
- **His egg** (charcoal #303437, cyan #00D9FF, in the mod's creative tab) and `/summon godzillaminusone:g_ghidorah`
  give him finished, at full health, with his own AI.
- **The transformation:** King Ghidorah brought to a quarter of his health transforms
  (`kingGhidorahTransformationHealthThreshold`). A blow that would kill him outright can't skip it: he's held at his
  threshold. It happens once and lasts 400 ticks (`gGhidorahTransformationDurationTicks`). Nothing hurts him through
  it, and in the air he comes down first. It's drawn from one model holding both of them:
  - **0-3 s, pain:** convulsions, the heads thrashing out of step, wings flailing;
  - **3-7 s, the skin greying:** G-Ghidorah's dark skin spreads over the gold, from his chest out over his back and
    hips, up his necks a segment at a time, down his tails, out along his wings, his heads last;
  - **7-12 s, dorsal eruption:** his back spikes sink away as his plates punch up and light, the middle row front to
    back, then the rows either side, then down his tails, his back arching at each;
  - **12-17 s, faces and necks:** each head's horns and crown sink into it as its new face swells out (middle 12 s,
    left 12.7 s, right 13.4 s), the neck armour growing with it; his legs thicken, his tail tips change;
  - **17-20 s, completion:** he straightens into his stance.

  At its end he's replaced by G-Ghidorah where he stood, facing as he faced, in the same pose and look, a quarter of
  his health left (`gGhidorahHealthLeftAfterTransformation`). King Ghidorah drops no loot. Saved part way, it carries on from there.
- **His triple atomic breath:**
  - **Charge:** 160 ticks (`gGhidorahAtomicChargeDurationTicks`), his plates punching up and lighting from
    his tails' ends to his shoulders, and light gathering in his mouths.
  - **Firing:** three beams, one from each mouth (`gGhidorahAtomicBreathDurationTicks`, 100). Unstable
    (`gGhidorahUnstableBreath`): each head's recoil throws its beam about, the middle head within ±20 degrees across and
    -20 to +45 up and down, the outer two within ±45 and -35 to +55 (all configurable). Each neck turns with its own
    beam, the same on every client: where each beam ends is the server's. What each beam passes through is burnt
    (`gGhidorahAtomicBreathDamage` a hit, a Godzilla taking his share as a rival's blow), and the ground it runs along
    is trenched.
  - **Blasts:** where each beam ends, an atomic blast at 0.70 of Godzilla Minus One's
    (`gGhidorahAtomicBlastRadiusMultiplier`).
  - **Recovery:** 80 ticks (`gGhidorahAtomicRecoveryDurationTicks`).

  He uses it when it's ready (every 45 s, `gGhidorahAtomicBreathCooldownSeconds`) and charges it straight after his
  transformation (`gGhidorahImmediateAtomicBreath`). A Godzilla he's after starts charging his own breath at him at the
  same moment (`gGhidorahSynchronizedGodzillaBreath`). Otherwise he fights as King Ghidorah: his bites, stomp, tail,
  grab and flight are all his (not the gravity beams or the lift).
- **His death by Minus Zero's breath** (`gGhidorahCinematicDeath`): killed by it, he dies on his feet for 160 ticks
  (`gGhidorahAtomicDeathDurationTicks`), nothing more hurting him. Minus Zero's beam is held on his chest (his charge
  paused, the beam out), and cracks of atomic light spread through him. Then he blows apart: an atomic blast
  (`gGhidorahDeathExplosionRadiusMultiplier`; `gGhidorahDeathExplosionTerrainDamage`), his loot dropped once (a nether
  star), nothing left of him. Any other death is King Ghidorah's (he falls, and his corpse lies there). He never
  transforms again, and Minus Zero's finishing beam (King Ghidorah's end) isn't his.
- **Playing as him** (Walkers / ReMorphed): all of King Ghidorah's keys but the beams' and the lift's, and **N** (or `/kingghidorah breath`) for his
  triple atomic breath, standing on the ground.
- **Settings:** the new `g_ghidorah` section (health, speeds, beam width, recoil, particles and screen shake, and the
  ones above).

## Sixteenth round

**King Ghidorah's storm (new)** ([all of it, and its commands](storm/README.md))

- **He comes down out of a storm.** Spawned, he no longer rises out of the ground: a storm gathers over you for 15 seconds, hangs
  there for 7, and he comes down through it, lands hard 40 to 70 blocks off, gets up slowly and roars with all three heads as
  lightning strikes round him. 38 seconds. (`enableKingGhidorahStormEntrance` off: he rises out of the ground as before.)
- **The clouds are your Stormfront IV's:** three layers of boxes turning at their own speeds, as dark as your screenshot, no tornado
  and no rain. It fades in and out at its full size (300 blocks each way), and never grows from the middle.
- **It stays over him** and follows him (`enablePersistentKingGhidorahStorm`; off, it fades away after his entrance). Two bolts strike
  every 3 to 20 seconds. The world's own weather and time are left alone.
- **He travels inside it from village to village,** comes down on each as he did the first time, and destroys it. With the storm off, he
  flies there in plain sight.
- **He takes to the air over a village** now and then, and sweeps in over it with his golden beams. He goes for its iron golems too.
- **He never flies higher than `kingGhidorahMaxFlightHeight`** (new, 150 blocks above the ground), and the clouds hang at that height.
- **Commands** to have any part of it again for filming (`/godzilla ghidorah replay`, `phase`, `storm`, `debug`...), and a settings
  page for it.
- `villageSearchRadius` replaces `kingGhidorahVillageSearchDistance`.

**Godzilla Minus One and naval mines**

- **Hit by a mine anywhere but his mouth as he swims, he swims on:** he slows to three quarters of his speed, lifts his head out of
  the water, snarling and growling, for 3 seconds, and is up to speed again. He used to stand up in the water. (At a quarter of his health
  he still stands up, for his last stand.)

## Fifteenth round

**Godzilla Minus One and the Takao**

- **She comes from his side, never from behind him.** She turns in as she comes, and lies abreast of him while she shells him. If the
  sea's too shallow for that she may come in further towards ahead of him, never further round behind.
- **He roars as he hauls himself up her side,** 0.4 seconds after he takes hold of her. It was over 4 seconds.
- **Shot off her, he's under the water for 6 seconds before he charges his breath,** and there's nothing to be seen of him meanwhile
  (`underwaterWaitDuration`).
- **Far more smoke and debris as she blows up:** the fireball turns to black smoke, more of it rolls out over the sea, and the tower's
  thicker and taller. 280 pieces of her fly, not 70, and now they're plates, girders, pipes, railing and planks, some of them on
  fire. Some float for a while (`explosionDebrisPieces`, in place of `explosionDebrisCount`).
- **He smokes far more too,** burnt: off his back, his tail and out of his mouth, with sparks in it.
- All of it's about 95 seconds now.

**The Emily**

- **She climbs evenly with the Physics Mod on.** When the game stuck for a moment, she hung and then lunged: several of the server's
  words of where she was were read at once, and she was moved by when they were read. Now each says when it's from, and she's drawn
  along by that. That helps with any slow or uneven frame rate, not only the Physics Mod's.

## Fourteenth round

**Godzilla Minus One and the Takao (new):** the sea battle, about 98 seconds, going on around you in the ordinary game. Shoot a
naval mine off in his mouth out at sea; once his jaw has grown back, she comes. What happens, second by second, is in the
[README](../../README.md#godzilla-minus-one-and-the-takao), and [pictures of it here](takao_battle/README.md).

- **He has 25 new clips** (`animation.godzilla.takao_*`), for his own model as it is. His hands are fitted to her side as she rolls
  and moves, worked out for every tick. She's moved by curves rather than clips (coming on, leaning under him, rocking as he
  falls off her), as her V2.1 animation file is left as it was.
- **Three different roars:** the first cut dead by the shell on his neck, the second over her deck before his fist goes in, the
  last the longest, heard 500 blocks off.
- **She's wrecked piece by piece:** her bridge driven down into her, two turrets gone, then all of her in pieces.
- **The glow under her** is particles lying on the sea, seen from above without shaders. No light blocks are put down.
- **He's burnt black** when he comes up again: a skin of its own drawn over his, with embers in the cracks. It fades as he heals.
- **Everybody sees the same thing** at the same moment, also if they come along part way. Saved in the middle of it, it goes on.
- **Settings and commands:** the `takao_encounter` section, and `/godzilla takao`.
- **What's changed for the mine:** when a player's shot brings the battle on, it leaves Godzilla at least a twentieth of his health,
  and there's no last stand. Any other way of setting it off is as it was.
- **Smoke close to the camera** (hers too, in the ordinary game) no longer turns into big faint squares as it fades.

**King Ghidorah, Godzilla and replays**

- **King Ghidorah keeps at least 30 blocks away from Godzilla once he's had his six bites** at him lying there: he walks
  off, looks for others to go after, and doesn't come nearer again till Godzilla's up (unless whoever last hurt him is by
  him).
- **Minus Zero's tail strike only comes after King Ghidorah has knocked him down**, once, as his next attack. Any other time
  he swings his tail it's the ordinary tail whip (it used to be every other time). Only the tail strike cuts off King
  Ghidorah's left head, so from Minus Zero that now happens after a knockdown too. Minus One's tail whip still does it.
- **King Ghidorah's scales:** the plank and brick patterns on his skin are gone. He has the scales of his chest all over,
  smaller on his heads, hands and shins. G-Ghidorah and both transformations are painted the same way.
- **Replays (ReForgedPlay Mod / Replay Mod):** the mod's creatures, vehicles and effects show up in recordings of
  single-player worlds. A world keeps its own numbers for creatures and blocks, and a single-player recording didn't
  have them in it, so played back, Godzilla's number was someone else's. They're in it now. Recordings made before this
  version don't have them, and can't be put right.

## Thirteenth round

**Spawning monsters**
- **From aboard the Takao:** an egg did nothing there. On her deck the click put you in a seat; in a seat it went to her guns.
  Now a small creature comes out on the deck where you click, and a giant in the sea off the side you're looking, at least 45
  blocks clear of her.
- **On Peaceful** the game removes every monster the moment it's spawned, the mod's too. The mod's own now stay if you spawn
  them, and you're told that they won't hunt players there (`monstersStayOnPeaceful`). None come by themselves on Peaceful.

**The Takao moves with the waves**, gently: her bow goes up and down by about a block, and she rolls about a degree each way, over
ten seconds or so. Everyone and everything on her goes with her. `takaoWaveMotion` sets how much; run aground, she's still.
Things that come aboard while she's at rest no longer drop through her deck now and then.

**King Ghidorah and Godzilla**
- **His gravity beams (the golden ones, with lightning) at Godzilla: twice a fight**, no more
  (`kingGhidorahGravityBeamsPerFight`). The fight's over once he's had no Godzilla to fight for a minute; one he's knocked down,
  who'll get up again, is still in it. His beams at anything else are as they were.
- **His left head, cut off, is seen to grow back**, over 4 s, at the end of the minute it takes: his neck pushes out of the stump, a
  small head swells out of the end of it, throws its jaws open and roars. It used to be back all at once.
- **His bite reaches 8 blocks less far**, 42 blocks, in all three heads (`bite_c`, `bite_r`, `bite_l`, made again: he coils back and
  strikes down nearer him). At 50 he bit Godzilla from where Godzilla couldn't reach him.
- **Their blows don't shove each other any more**, but for every third one that lands (40 blocks, as before). Each bite threw
  Godzilla some 12 blocks back and off his feet, further than he could walk in before the next, so he could go on being bitten
  without ever getting near enough to hit back; his own claws and tail threw King Ghidorah out of his reach in the same way.
- **Godzilla, up again after King Ghidorah's knocked him down, hits him with his tail strike first** (Minus One: his tail whip).

## Twelfth round

**King Ghidorah**
- **His anti-gravity beams** are thinner, and you can see through them.
- **Risen, he goes straight for the nearest village and turns them on it**, then goes on to the next village, and the next.
- **Anything built he sees**, within 220 blocks, he tears up with them (`kingGhidorahDestroysStructures`).
- **His beams reach 320 blocks**, up from 160. The golden ones blew up in mid-air where they ran out, near him; now they only
  explode where they strike something.
- **He throws a building at Godzilla's head**, once a fight: 50 blocks back, and 4 seconds out cold.
- **Slammed down out of his lift, Godzilla lands on his body** and gets up after 2 seconds.
- **A head cut off grows back slowly** as he turns into G-Ghidorah, as G-Ghidorah's, over the whole transformation. It used to
  be there whole as it began.

**Ghidorah:** its lightning is drawn as King Ghidorah's golden beams are: one bright column with lightning round it.

**Both Godzillas**
- **Whatever's built in their way comes down**, at any height, another mod's structures too. They no longer float over
  a village on its roofs. Hills and mountains they climb. (Terracotta, sandstone, stone and logs used to pass for the land:
  they climbed up onto houses built of them.)
- **They go for villages** within 128 blocks when there's nothing to hunt (`destroysVillages`). What's built more than 64
  blocks above or below them they leave alone.
- **Their breath is as bright over the sea as against the sky.** The sea used to be drawn over it.

**All the giants** are drawn whenever they're in sight. One whose feet were in a part of the world your game hadn't drawn yet,
deep in the sea or behind a hill, used to vanish whole.

**The IJN Takao**, a heavy cruiser 204 blocks long, from the owner's Takao V2.1: twelve places, solid decks, five
cameras, five turrets that aim for themselves or by hand, broadsides of ten shells, damage by region, sinking, and her
end by atomic breath. Godzilla fights back. See the [README](../../README.md#ijn-takao--heavy-cruiser) and
[her pictures](takao/README.md).

## Eleventh round

**King Ghidorah's beams:**
- **The golden ones destroy.** They're Godzilla's own beam in gold, with lightning crackling round them and a golden blast
  where they strike. They were flat, opaque planks with a shader pack on; now they're bright yellow with one too, by day
  as by night.
- **The blue ones pick things up** (new, in place of his old lift): twisting wisps of blue energy. Where they strike,
  everything for 24 blocks round floats up into the air: creatures, players, Godzilla, vehicles, and the street and its
  buildings in pieces. Then he slams it all down. The same key and command as the lift when you play as him, and it
  works wherever you look.
- **Settings:** `antiGravityBeamRadius`, `antiGravityBeamLiftsBlocks`, `antiGravityBeamMaxPieces`.

**King Ghidorah into G-Ghidorah:**
- **He flies 60 blocks back first** (`gGhidorahFlyBackDistance`, in place of `gGhidorahWithdrawDistance`), facing Minus Zero,
  and transforms there. G-Ghidorah no longer flies off afterwards.
- **Minus Zero waits for him,** and the one-beam kill begins the moment he's done.
- **G-Ghidorah's mouths** open wide as he charges, with blue light blazing in them.
- **His heads look up** as he's blasted. They bowed: the code that aims his heads had up and down the wrong way round.

**After a knockback** neither of them stands waiting. They walk straight back at each other.

## Tenth round

**The Emily chase:**
- **On her tail from the start.** He lies in wait 12 blocks behind her, not 160, and swims about 8 blocks behind her tail.
- **The mist** is a thick white bank that covers most of his fins, spreads out to both sides and towers up behind him, as in
  the film.
- **He goes on after her** once she's away, in any deep water, as fast as she flies at 67% throttle. If she comes down within
  his reach, he tries for her again.
- **At land** he's himself again and still after her, on foot. Back in deep water he swims after her again.
- **King Ghidorah** within 160 blocks takes his mind off her.
- **The pilot's camera** stays between her and him, so he doesn't fill the view.
- **Settings:** `emilyChaseStartGap` replaces `emilyChaseInitialDistance`; `emilyChaseFollowGap`, `emilyChaseGoesOn` and
  `emilyChaseGoesOnThrottle` are new.

**The Emily's cruise control** (new): **R** goes through 67%, 55%, 45% and 35% of full throttle, then off.

**Godzilla Minus Zero against King Ghidorah:**
- **After his breath** Minus Zero gets up and gives his whole roar. He'd been held in the last pose of his breath, bent over
  with his jaws open, while only the roar's sound played.
- **King Ghidorah holds back** when they first meet, till Minus Zero has fired his breath. Struck first, or kept waiting 45
  seconds, he waits no longer.
- **Minus Zero breathes once at each King Ghidorah,** not once ever.
- **King Ghidorah bites him six times** where he lies, then leaves him. He'd kept coming back, because the game handed him
  whoever had last hurt him as his next target.
- **The third blow** knocks the one hit 40 blocks away, not 25.

## Ninth round

**The Emily chase** (new): Godzilla Minus Zero lies in wait behind a parked Emily, and comes after her as she takes off.
How to set it off, pictures and figures: [emily_chase/README.md](emily_chase/README.md).
Sitting down at her controls with **W** already held no longer sets her off: it counts from a second after you're in.

**Godzilla Minus Zero against King Ghidorah:**
- **Every third blow landed knocks the one hit about 25 blocks back.** They face each other again and come on afresh.
- **The lift and slam:** he no longer pops up above King Ghidorah and drifts down. The game was putting him on top of
  what had held him, as if he'd got off a horse.
- **King Ghidorah bites him where he lies:** 5 or 6 times, one head after another. He squirms, and each bite leaves a scar
  that stays on him, saved with the world. The bites take no more health: he's down already.
  They come before anything else, even for a King Ghidorah on his way to destroy a village.
  ![Bitten where he lies, the scars as he lies there, and on both sides of him once he's up](minus_zero_scars_in_game.webp)
- **Then he's left alone.** King Ghidorah hunts players and villagers till Minus Zero is up again.

**G-Ghidorah:**
- **Once he's dead,** Minus Zero looks down for 5 seconds, getting over his beam, and then does his roar 3.
- **His eyes** are the size of King Ghidorah's.

**The grapple statues:** Minus Zero's teeth no longer shine white. The glow made for Minus One's eyes was drawn on them.

**With shader packs,** the searchlight's beam, Minus Zero's underwater glow and the new water aren't drawn a second time,
as the sun sees them.

## Eighth round

**Godzilla Minus Zero:**
- **His mouth** is shut at rest, and opens for his roars, bites and breath from there. It hung 25 degrees open, as the
  Blockbench file had it.
- **His teeth don't shine.** They took their colour from a spot that an always-on glow layer had white.
- **No blue on his feet.** The same layer put faint light over his feet, legs and body, which shaders brighten. It's no
  longer drawn on him; it never lit his eyes. His fins, mouth and burns glow as before.

## Seventh round

**Godzilla Minus Zero looks as you made him** in Blockbench ([pictures](minus_zero_owner_model/README.md)): your spikes,
your fins, the pieces you took off.
- **His spikes match him:** they were flat blocks of near-black. Each has real scales off the part of him it grows from.
- **His dorsal fins are all one dark grey.** Their glow is unchanged.

**The Emily** no longer hitches on screen when one of the server's updates comes a little late.

## Sixth round

**The Kawanishi H8K2 "Emily"** (new): your flying boat, in the mod, from your Emily V2 (tinted windows) model, its files
unchanged. See the README's [Emily section](../../README.md#kawanishi-h8k2-emily).
- **12 seconds of W** and she's off the water: 240 ticks from rest, at 24 blocks a second, after about 145 blocks. It goes
  by her speed: let go of W, or hit something, and it takes longer.
- **Four aboard:** pilot, co-pilot, electronics operator, rear observer. Only the pilot flies her, and the server does the
  flying.
- **Her propellers, flaps, ailerons, elevators and rudder move** with what she's doing. She throws up spray and leaves a
  long wake, leans into turns, stalls when too slow, and comes down on the water and floats.
- **She doesn't vanish at speed:** the game leaves out anything in terrain it hasn't built yet, and she's fast enough to
  outrun that. She's drawn anyway.
- **The view** is 31 blocks back; **Left Control** looks round, behind her too, without turning her. The pilot has
  instruments (F1 hides them).
- **23 settings:** 16 in the `emily` section of the common config, 7 in the client's.

**G-Ghidorah and Minus Zero: the breath clash**
- **He flies off first:** changed in the middle of a fight with Minus Zero, G-Ghidorah flies about 150 blocks away from
  him (`gGhidorahWithdrawDistance`), lands and faces him. There they both charge.
- **Minus Zero fires first.** G-Ghidorah is still breathing in, his jaws a little open, blue light gathering in them. Two
  ticks before the beam reaches him he fires: too late.
- **The first beam** drives him back at 10 blocks a second, his own three beams thrown up into the sky, his feet ripping
  the ground open. **The second** drives him back at 30, and he blows apart with it. (`gGhidorahPushBackSpeed`,
  `gGhidorahSecondPushBackSpeed`, `gGhidorahPushBackRipsTerrain`.)

**Godzilla Minus Zero**
- **Roars 2 and 3 end when he's done:** their clips ran on for seconds after the roar was over, him standing there. Cut
  to the roar (8.25 s each, and 7 s for the first), they go straight back to walking.
- **He swims under water only where the sea's deeper than he is tall**, about 68 blocks. Anywhere shallower he's at the
  surface, his fins out of it. Most of Minecraft's oceans are shallower, so he'll nearly always be up; to have him dive
  in less water, set `minusZeroDiveDepth`.

**King Ghidorah**
- **His stomp leaves a crater like Minus Zero's.** (His footsteps' small ones are as they were.)
- **Risen, he goes for whoever's nearest:** a villager living a good way nearer than the nearest village comes first. He
  used to pass them by for the village.

**Beams that went through the giants:** the game looks for creatures by where their feet are, so a beam at chest height
could pass straight through a 60-block-tall one unnoticed. Minus Zero's could miss G-Ghidorah altogether. Every beam, bite
and blast now finds them by any part of their body.

## Fifth round

**G-Ghidorah**
- **One beam of Godzilla Minus Zero's atomic breath kills him**, however much health he has left; it took a fifth of his
  health before. A player's beam, as Minus Zero, does the same. Minus One's still only wounds him.
- **His beams are of Godzilla's own make:** they were flat strips of cyan. Each is now one solid column, drawn as Godzilla's
  is (the white-hot core, the swirl of energy over it, the flicker), 1.25 times as wide as Minus One's, bursting out and
  dying out as his does. Where it strikes there's Godzilla's flash, blue fire, debris and smoke. Its end glides over the
  ground instead of stepping along it. (Still one from each mouth, thrown about by its recoil.)

## Fourth round

**G-Ghidorah**
- **His eyes show:** they were buried in his muzzle. The muzzle's cut down in front of them, and they're bigger, in dark
  sockets under raised brows, glowing cyan.
- **His plates are on him:** some floated off his back, seated by the height of his back's highest corner where it
  slopes. Each now stands on the scale under it, and the build stops if any stands clear of him.
- **Black at rest:** his plates only light when he charges his breath. Then, as Godzilla's do, they punch up out of him
  and light a row at a time, from his tails' ends up to his shoulders (0.4 to 6.6 s of the 8), with the punch's sound,
  stay up and lit through his beams, and slam back in, dark, as he's done.
- **A quarter of his health** left when his transformation's done, not all of it (`gGhidorahHealthLeftAfterTransformation`,
  0.25: a new setting, so a config file from before gets it too).
- **No gravity beams**, nor the lift, which is made of them: not from him, and not playing as him.
- **Dead is dead:** once Minus Zero's breath has killed him and his death's begun, nothing takes it back: no healing, no
  other move, no leaving and coming back. His corpse, killed any other way, never gets up either, whatever
  `ghidorahGetsUp` says, and he never heals.
- **He never flees:** King Ghidorah does at 20% health, and G-Ghidorah would have almost as soon as he appeared.

**Ghidorah turning into King Ghidorah**
- **It lies still for 10 seconds** once it's down, then it begins, with a strike of lightning. (All of it now takes 63 s.)
- **It grows, one body throughout:** his neck, wings, tail and body used to move out to their places each on its own, so
  parts hung in the air beside him. Now each part grows out of the one it hangs from, at its joint, and the old hide
  rides on him till it's shed. The build checks it twice a second: nothing drawn apart from him.
- **King Ghidorah then destroys the nearest village** (`kingGhidorahDestroysNearestVillage`,
  now `villageSearchRadius`): he flies to the nearest village or registered settlement, its sirens sounding,
  kills its villagers, then breaks up its buildings with his beams and feet. Whoever hurts him he turns on; done, he's
  himself again. Where nobody's near, he's carried on in the world's record, and waits over it till somebody is.

**Godzilla**
- **Minus Zero's tail whip and tail strike 1.5x faster** again (`godzillaMinusZeroTailAttackSpeed`, 1.5): the whip takes
  2.5 s, was 3.7.
- **No glitch as an attack ends:** his tail whip's last pose jumped back and forth between two moments of it, and every
  other attack and roar dropped into his stance in one frame. They ease out of it now (0.35 s). Another attack still
  cuts straight in.
- **His tail whip leaves nothing standing in its way:** now and then something its tail went through was left whole. What
  it came near was marked as dealt with before it was reached.
- **His stomp leaves a crater** 1.5 times as wide, long and deep as his footprint (`stompCraterScale`), the player's too.

## Tests

- **New game tests:**
  - the trench (two);
  - the spear striking Ghidorah's side;
  - the meteor (three: it falls, sleeps, breaks out and makes for a village; creative players don't wake it unless set;
    its shape holds him and is never paper-thin);
  - encounters: saved and reloaded, staged and written down; a settlement invaded and spared and its cooldown; the
    siren; the presets; the advanced radar's lights; every preview move.
- **New in-game client checks:** the Pursuit & Encounters page.
- **Updated:** the tail whip tests, for the new swipe.

See [REPORT.md](REPORT.md) for what CI actually ran.
