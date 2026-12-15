package com.npjt25.godzillaminusone;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Gameplay settings (config/godzillaminusone-common.toml). Defaults follow the Bedrock add-on,
 * except where noted: the add-on's world-wide values (2000 block kill radius, Wither XXVI...)
 * are toned down but can be restored here.
 */
public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    // ---- Godzilla
    public static final ForgeConfigSpec.DoubleValue GODZILLA_MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue GODZILLA_ATTACK_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue GODZILLA_ONLY_HURT_BY_EXPLOSIVES;
    public static final ForgeConfigSpec.DoubleValue MINE_DAMAGE_PERCENT;
    public static final ForgeConfigSpec.BooleanValue GODZILLA_REGENERATES;
    public static final ForgeConfigSpec.BooleanValue EVOLVES_INTO_MINUS_ZERO;
    public static final ForgeConfigSpec.DoubleValue CALM_REGEN_PERCENT;
    public static final ForgeConfigSpec.BooleanValue GODZILLA_BREAKS_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue GODZILLA_TARGETS_ALL_MOBS;
    public static final ForgeConfigSpec.IntValue AURA_RADIUS;
    public static final ForgeConfigSpec.IntValue AURA_WITHER_AMPLIFIER;
    public static final ForgeConfigSpec.DoubleValue STEP_DAMAGE;
    public static final ForgeConfigSpec.IntValue STEP_RADIUS;
    public static final ForgeConfigSpec.BooleanValue FOOTPRINTS;
    public static final ForgeConfigSpec.IntValue WALK_BREAKS_FROM_Y;
    public static final ForgeConfigSpec.BooleanValue KNOCKS_DOWN_TALL_BUILDINGS;
    public static final ForgeConfigSpec.IntValue TALL_BUILDING_HEIGHT;
    public static final ForgeConfigSpec.IntValue KNOCK_DOWN_TO_HEIGHT;
    public static final ForgeConfigSpec.IntValue DEMOLITION_INTERVAL;
    public static final ForgeConfigSpec.IntValue ROAR_INTERVAL;
    public static final ForgeConfigSpec.IntValue ROAR_SHATTERS_GLASS_RADIUS;
    public static final ForgeConfigSpec.IntValue DOWNED_SECONDS;

    // ---- Atomic breath
    public static final ForgeConfigSpec.IntValue ATOMIC_BREATH_COOLDOWN;
    public static final ForgeConfigSpec.IntValue FIRST_BREATH_MIN_DELAY;
    public static final ForgeConfigSpec.IntValue FIRST_BREATH_MAX_DELAY;
    public static final ForgeConfigSpec.IntValue BREATH_MIN_TARGET_DISTANCE;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_KILL_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_RADIATION_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_RADIATION_AMPLIFIER;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_CRATER_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_DESTRUCTION_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_BLAST_RUIN_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_FLATTEN_RADIUS;
    public static final ForgeConfigSpec.IntValue ATOMIC_FLATTEN_LEVEL;
    public static final ForgeConfigSpec.IntValue CHARGE_FREEZE_RADIUS;

    // ---- Shinden / Torrid / naval mine
    public static final ForgeConfigSpec.DoubleValue SHINDEN_MAX_SPEED;
    public static final ForgeConfigSpec.IntValue SHINDEN_KAMIKAZE_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue SHINDEN_INHALE_KNOCKOUT;
    public static final ForgeConfigSpec.DoubleValue TORRID_DAMAGE;
    public static final ForgeConfigSpec.IntValue TORRID_RANGE;
    public static final ForgeConfigSpec.IntValue MINE_BLAST_RADIUS;
    public static final ForgeConfigSpec.DoubleValue MINE_BLAST_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue PILOT_BLAST_DAMAGE;

    // ---- Playing as Godzilla / the Odo Island Monster (Walkers or ReMorphed)
    public static final ForgeConfigSpec.BooleanValue PLAYER_GODZILLA_BREAKS_BLOCKS;
    public static final ForgeConfigSpec.BooleanValue PLAYER_GODZILLA_FOOTPRINTS;
    public static final ForgeConfigSpec.IntValue PLAYER_GODZILLA_STEP_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue PLAYER_ODO_SPEED;
    public static final ForgeConfigSpec.DoubleValue PLAYER_ODO_BITE_DAMAGE;

    // ---- King Ghidorah
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_RETREATS;
    public static final ForgeConfigSpec.IntValue GHIDORAH_RETREAT_HEALTH_PERCENT;
    public static final ForgeConfigSpec.IntValue GHIDORAH_CORPSE_SECONDS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_GETS_UP;
    public static final ForgeConfigSpec.IntValue GHIDORAH_STORM_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue GHIDORAH_STORM_DURATION_TICKS;

    // Ghidorah, the one-headed wyvern boss
    public static final ForgeConfigSpec.IntValue BOSS_FLIGHT_SPEED;
    public static final ForgeConfigSpec.DoubleValue WYVERN_MAX_HEALTH;
    public static final ForgeConfigSpec.ConfigValue<String> WYVERN_RESURRECTS_AS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_TRANSFORMATION;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_TRANSFORMATION_SHAKE;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_TRANSFORMATION_SHAKE_INTENSITY;

    // the monster radar
    public static final ForgeConfigSpec.IntValue RADAR_RED_DISTANCE;
    public static final ForgeConfigSpec.IntValue RADAR_YELLOW_DISTANCE;

    // Godzilla's tail whip (Minus One's and Minus Zero's: entity.TailWhip)
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_IMPROVED;
    public static final ForgeConfigSpec.IntValue TAIL_WHIP_MINUS_ONE_TICKS;
    public static final ForgeConfigSpec.IntValue TAIL_WHIP_MINUS_ZERO_TICKS;
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_BLOCK_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_DIRECTIONAL_KNOCKBACK;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_KNOCKBACK_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_CAMERA_SHAKE;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_CAMERA_SHAKE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_DEBRIS;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_PARTICLE_DENSITY;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_SOUND_VOLUME;
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_LEFT_AND_RIGHT;
    public static final ForgeConfigSpec.BooleanValue ANIM_MINUS_ONE_TAIL_SWIPE;
    public static final ForgeConfigSpec.BooleanValue ANIM_MINUS_ZERO_TAIL_SWIPE;
    public static final ForgeConfigSpec.BooleanValue ANIM_STOMPS;
    public static final ForgeConfigSpec.BooleanValue ANIM_SCRATCHES;
    public static final ForgeConfigSpec.BooleanValue ANIM_MINUS_ZERO_CHARGE;
    public static final ForgeConfigSpec.BooleanValue ANIM_MINUS_ZERO_ROARS;
    public static final ForgeConfigSpec.BooleanValue ANIM_CONTACT_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_DOWNWASH;
    public static final ForgeConfigSpec.BooleanValue TRENCH;
    public static final ForgeConfigSpec.BooleanValue TRENCH_SCORCH;
    public static final ForgeConfigSpec.BooleanValue TRENCH_DEBRIS;
    public static final ForgeConfigSpec.DoubleValue TRENCH_SCALE;
    public static final ForgeConfigSpec.IntValue TRENCH_DEPTH;
    public static final ForgeConfigSpec.IntValue TRENCH_BUDGET;
    public static final ForgeConfigSpec.BooleanValue TRENCH_SPARES_BLOCK_ENTITIES;
    public static final ForgeConfigSpec.BooleanValue TRENCH_SPARES_SETTLEMENTS;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_RANGE;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_MIN_DISTANCE;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_PREFERRED_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_CHANCE;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_SWIM_SPEED;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_LINE_OF_SIGHT;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_ENDING;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_GLOW;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_THRESHOLD_DB;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_FULL_DB;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_DORSAL_ATTACK;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_DORSAL_HOLD;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_DORSAL_RELEASE;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_EYE_ATTACK;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_EYE_HOLD;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_EYE_RELEASE;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_AV_OFFSET;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_GLOW_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_EYE_INTENSITY;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_VOLUME;
    public static final ForgeConfigSpec.IntValue INTIMIDATION_GLOW_RADIUS;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_SHAKE;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_SHAKE_DB;
    public static final ForgeConfigSpec.DoubleValue INTIMIDATION_SHAKE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue INTIMIDATION_DEBUG;

    static {
        BUILDER.push("godzilla");
        GODZILLA_MAX_HEALTH = BUILDER
                .comment("Godzilla's max health. Values above 1024 need the AttributeFix mod (the add-on used 2,500,000).",
                        "His health bar works the same either way because naval mines deal a percentage of it.")
                .defineInRange("maxHealth", 1000.0, 1.0, 1_000_000.0);
        GODZILLA_ATTACK_DAMAGE = BUILDER
                .comment("Melee damage (add-on: 15000; vanilla caps attack damage at 2048 without AttributeFix).")
                .defineInRange("attackDamage", 2000.0, 0.0, 1_000_000.0);
        GODZILLA_ONLY_HURT_BY_EXPLOSIVES = BUILDER
                .comment("Like the add-on, Godzilla ignores swords, arrows, fire, lava, explosions... and can only be hurt",
                        "by naval mine blasts (including a Shinden crashing into him) or /kill. Set false to make him mortal.")
                .define("onlyHurtByNavalMines", true);
        MINE_DAMAGE_PERCENT = BUILDER
                .comment("Percent of Godzilla's max health removed by one naval mine blast (add-on: ~10%, i.e. 10 mines).")
                .defineInRange("mineDamagePercent", 10.0, 0.0, 100.0);
        GODZILLA_REGENERATES = BUILDER
                .comment("When his health reaches zero he collapses, lies dead, then regenerates and rises again (add-on behaviour).",
                        "Set false to let him die for good.")
                .define("regenerates", true);
        EVOLVES_INTO_MINUS_ZERO = BUILDER
                .comment("When Godzilla Minus One's health reaches zero he collapses, lies there for downedSeconds, and then rises as",
                        "Godzilla Minus Zero (twice his height; every move and number his), once, in his place. Minus Zero brought",
                        "down falls for good. Set false for Minus One to regenerate (or die, with regenerates = false) as before.",
                        "In game: Mods, Godzilla Minus One, Config, Minus One Downed (Minus Zero / Gets Up / Dies).")
                .define("evolvesIntoMinusZero", true);
        CALM_REGEN_PERCENT = BUILDER
                .comment("Percent of max health healed every 5 seconds while he has no target.")
                .defineInRange("calmRegenPercent", 0.5, 0.0, 100.0);
        GODZILLA_BREAKS_BLOCKS = BUILDER
                .comment("Godzilla smashes through blocks in his way (also needs the mobGriefing gamerule).")
                .define("breaksBlocks", true);
        GODZILLA_TARGETS_ALL_MOBS = BUILDER
                .comment("Add-on behaviour: Godzilla attacks every creature he sees. If false he only targets players,",
                        "Shinden fighters, iron golems and hostile mobs.")
                .define("targetsAllMobs", true);
        AURA_RADIUS = BUILDER
                .comment("Radius of his radiation aura: everything in it gets Radiation (a whole hazmat suit keeps it off). Add-on: 16.")
                .defineInRange("auraRadius", 16, 0, 256);
        AURA_WITHER_AMPLIFIER = BUILDER
                .comment("Strength of the aura's Radiation (0 = Radiation I, which hurts like Wither I). Add-on: 25, which kills in seconds.")
                .defineInRange("auraWitherAmplifier", 3, 0, 255);
        STEP_DAMAGE = BUILDER
                .comment("Damage dealt every second to everything near him while he walks. Add-on: 150.")
                .defineInRange("stepDamage", 150.0, 0.0, 1_000_000.0);
        STEP_RADIUS = BUILDER
                .comment("Radius of the walking shockwave. Add-on: 20.")
                .defineInRange("stepRadius", 20, 0, 128);
        FOOTPRINTS = BUILDER
                .comment("Each step crushes what he walks on into a footprint of rubble (also needs breaksBlocks and mobGriefing).")
                .define("footprints", true);
        WALK_BREAKS_FROM_Y = BUILDER
                .comment("Walking (Godzilla, Minus Zero, and a player playing as either), he destroys everything in his path",
                        "at this Y level or above (buildings, trees, the hillside: anything but liquids and bedrock) and stamps",
                        "footprints there; below it he destroys nothing as he walks (his blows and his breath are another matter).",
                        "Also needs breaksBlocks and mobGriefing.")
                .defineInRange("walkBreaksFromY", 60, -2048, 2048);
        KNOCKS_DOWN_TALL_BUILDINGS = BUILDER
                .comment("When there's nothing for him to kill and he sees a building (or anything else built) standing",
                        "demolishFromHeight blocks or more above the ground, he goes over and smashes it down to demolishDownToHeight,",
                        "then leaves it alone (also needs breaksBlocks and mobGriefing).")
                .define("knocksDownTallBuildings", true);
        TALL_BUILDING_HEIGHT = BUILDER
                .comment("How tall (in blocks above the ground) a building must be for him to go and knock it down.",
                        "-1 = half his real height (he stands ~45 blocks tall: 23).")
                .defineInRange("demolishFromHeight", -1, -1, 256);
        KNOCK_DOWN_TO_HEIGHT = BUILDER
                .comment("How tall (in blocks above the ground) he leaves a building he knocks down. -1 = a quarter of his",
                        "real height (11). Always kept below demolishFromHeight.")
                .defineInRange("demolishDownToHeight", -1, -1, 256);
        DEMOLITION_INTERVAL = BUILDER
                .comment("How often he picks a building to demolish: after he's done with one (or given up on it) he waits this",
                        "many seconds before he looks for the next (0 = straight away). Only buildings, and only with nothing to",
                        "kill about; what he walks into or treads on is broken regardless (breaksBlocks, footprints).")
                .defineInRange("demolitionIntervalSeconds", 20, 0, 3600);
        ROAR_INTERVAL = BUILDER
                .comment("Seconds between the roars he lets out on his own (0 = only when he fires or is hit). Also in the",
                        "config menu: Mods, Godzilla Minus One, Config.")
                .defineInRange("roarIntervalSeconds", 120, 0, 3600);
        ROAR_SHATTERS_GLASS_RADIUS = BUILDER
                .comment("Blocks round Godzilla (Minus One, Minus Zero) and King Ghidorah, played or not, in which their roar",
                        "shatters every block and pane of glass (also needs breaksBlocks and the mobGriefing gamerule; 0 = never).")
                .defineInRange("roarShattersGlassRadius", 70, 0, 256);
        DOWNED_SECONDS = BUILDER
                .comment("Resting time, in seconds: when his health reaches zero he plays his collapse (5 s), then lies defeated",
                        "for this many seconds before he regenerates and gets back up (the timer starts once the collapse is over",
                        "and he lies still; his get-up animation follows it as usual). 0 = he gets up as soon as he's down.",
                        "Kept by the server (or the single-player world): only its copy of this file counts. Only used when",
                        "regenerates = true.")
                .defineInRange("downedSeconds", 15, 0, 3600);
        BUILDER.pop();

        BUILDER.push("atomic_breath");
        ATOMIC_BREATH_COOLDOWN = BUILDER
                .comment("Seconds he needs to recharge after an atomic breath before he can charge the next one (add-on: ~18).")
                .defineInRange("rechargeSeconds", 180, 0, 3600);
        FIRST_BREATH_MIN_DELAY = BUILDER
                .comment("After he appears, he waits between firstBreathMinSeconds and firstBreathMaxSeconds (picked at random)",
                        "before he can use his atomic breath for the first time.")
                .defineInRange("firstBreathMinSeconds", 120, 0, 3600);
        FIRST_BREATH_MAX_DELAY = BUILDER
                .comment("See firstBreathMinSeconds.")
                .defineInRange("firstBreathMaxSeconds", 180, 0, 3600);
        BREATH_MIN_TARGET_DISTANCE = BUILDER
                .comment("While he's after a target, he only starts an atomic breath at one at least this many blocks away",
                        "(measured from him to it, horizontally and vertically); anything closer he walks up to and attacks in",
                        "melee. Checked only when he decides to start charging: a charge already under way is never called off.")
                .defineInRange("minTargetDistance", 75, 0, 1000);
        ATOMIC_BLAST_KILL_RADIUS = BUILDER
                .comment("Everything within this many blocks of the blast is killed, except Shinden pilots (add-on: 2000 around Godzilla).")
                .defineInRange("killRadius", 64, 0, 2000);
        ATOMIC_BLAST_RADIATION_RADIUS = BUILDER
                .comment("Radius of the fallout after the blast: everything in it gets Radiation (a whole hazmat suit keeps it off; add-on: 300).")
                .defineInRange("radiationRadius", 96, 0, 2000);
        ATOMIC_BLAST_RADIATION_AMPLIFIER = BUILDER
                .comment("Strength of the fallout's Radiation (0 = Radiation I; add-on: 25).")
                .defineInRange("radiationAmplifier", 3, 0, 255);
        ATOMIC_BLAST_CRATER_RADIUS = BUILDER
                .comment("Radius of the crater blasted out where the atomic breath lands: a bowl about half as deep as it is",
                        "wide, floored with scorched rubble (0 = no block damage; also needs mobGriefing).")
                .defineInRange("craterRadius", 48, 0, 96);
        ATOMIC_BLAST_DESTRUCTION_RADIUS = BUILDER
                .comment("Around the crater the blast wave flattens trees and buildings and scorches the ground out to this radius.")
                .defineInRange("scorchRadius", 60, 0, 160);
        ATOMIC_BLAST_RUIN_RADIUS = BUILDER
                .comment("Out to this radius, whatever the blast wave leaves standing is left in ruins: trees burnt to bare, charred",
                        "trunks, windows blown in, holed walls and roofs, cracked stone, dead crops and grass, scattered fires (fewer further",
                        "out). 0 = off; also needs mobGriefing.")
                .defineInRange("ruinRadius", 100, 0, 200);
        ATOMIC_FLATTEN_RADIUS = BUILDER
                .comment("Everything above flattenDownToY within this many blocks of where the atomic breath lands (trees, grass,",
                        "buildings, hills) is erased, leaving the land flat; nothing drops. Chunks loaded later are flattened as they load.",
                        "0 = off; also needs mobGriefing.")
                .defineInRange("flattenRadius", 60, 0, 2000);
        ATOMIC_FLATTEN_LEVEL = BUILDER
                .comment("The height (Y) the atomic breath flattens the land down to: anything above it is obliterated.")
                .defineInRange("flattenDownToY", 65, -64, 320);
        CHARGE_FREEZE_RADIUS = BUILDER
                .comment("While he charges, mobs within this radius are frozen in place (add-on: 2000).")
                .defineInRange("freezeRadius", 128, 0, 2000);
        BUILDER.pop();

        BUILDER.push("weapons");
        SHINDEN_MAX_SPEED = BUILDER
                .comment("Top speed of the Kyushu J7W1 Shinden in blocks per tick.")
                .defineInRange("shindenMaxSpeed", 1.6, 0.1, 5.0);
        SHINDEN_KAMIKAZE_DISTANCE = BUILDER
                .comment("A Shinden flown this close to Godzilla detonates like a naval mine; its pilot bails out (add-on: 15).")
                .defineInRange("shindenKamikazeDistance", 15, 0, 128);
        SHINDEN_INHALE_KNOCKOUT = BUILDER
                .comment("While Godzilla takes his deep breath in just before the atomic breath's beam (from when his plates are",
                        "all lit and his mouth opens: the last 5 s), a piloted Shinden brings him down in one hit: crashed into him",
                        "(or blown up as it closes in, or flying on into him after its pilot ejected) or a Torrid burst into him takes",
                        "all his health, and he collapses (and rests for downedSeconds).")
                .define("shindenInhaleKnockout", true);
        TORRID_DAMAGE = BUILDER
                .comment("Damage of each Torrid (Shinden cannon) burst (add-on: 400).")
                .defineInRange("torridDamage", 400.0, 0.0, 1_000_000.0);
        TORRID_RANGE = BUILDER
                .comment("Range of the Torrid in blocks (add-on: 40, in every direction; here it fires forward).")
                .defineInRange("torridRange", 48, 1, 256);
        MINE_BLAST_RADIUS = BUILDER
                .comment("Naval mine blast radius (add-on: 30).")
                .defineInRange("mineBlastRadius", 30, 1, 128);
        MINE_BLAST_DAMAGE = BUILDER
                .comment("Naval mine blast damage to everything except Godzilla and Shinden pilots (add-on: 255000).")
                .defineInRange("mineBlastDamage", 255000.0, 0.0, Double.MAX_VALUE);
        PILOT_BLAST_DAMAGE = BUILDER
                .comment("Blast damage taken by Shinden pilots ('plot armour' in the add-on: 30).")
                .defineInRange("pilotBlastDamage", 30.0, 0.0, Double.MAX_VALUE);
        BUILDER.pop();

        BUILDER.push("playable");
        PLAYER_GODZILLA_BREAKS_BLOCKS = BUILDER
                .comment("Playing as Godzilla (Walkers / ReMorphed): walking through buildings breaks them, each stride crushes a",
                        "footprint, and his claws and jaws tear through what's built. Also needs breaksBlocks, the mobGriefing",
                        "gamerule, and the player being allowed to build there.")
                .define("playerGodzillaBreaksBlocks", true);
        PLAYER_GODZILLA_FOOTPRINTS = BUILDER
                .comment("Playing as Godzilla: his strides crush footprints (with playerGodzillaBreaksBlocks).")
                .define("playerGodzillaFootprints", true);
        PLAYER_GODZILLA_STEP_HEIGHT = BUILDER
                .comment("Playing as Godzilla and climbing (not walking through things: each player picks with a key, M by default,",
                        "or in the config screen): he steps straight up onto anything up to this many blocks high.")
                .defineInRange("playerGodzillaStepHeight", 20, 1, 64);
        PLAYER_ODO_SPEED = BUILDER
                .comment("Playing as the Odo Island Monster: how fast he moves, in blocks per second on level ground, whenever he",
                        "moves (no key to hold; sprinting doesn't add to it). Only the player playing as him. (Replaces",
                        "playerOdoRunBlocksPerSecond, his speed while a Run key was held, in earlier versions.)")
                .defineInRange("playerOdoBlocksPerSecond", 12.0, 1.0, 20.0);
        PLAYER_ODO_BITE_DAMAGE = BUILDER
                .comment("Playing as the Odo Island Monster: damage of his bite (left click).")
                .defineInRange("playerOdoBiteDamage", 30.0, 0.0, 1000.0);
        BUILDER.pop();

        BUILDER.push("king_ghidorah");
        GHIDORAH_RETREATS = BUILDER
                .comment("When his health runs low (retreatHealthPercent), King Ghidorah takes to the air and flies away from",
                        "whatever he's fighting, lands far off and lets it go (healing as Godzilla does while he has no target),",
                        "and comes back to fight another day. Set false and he fights on to the end. (Also on the in-game config screen.)")
                .define("retreats", true);
        GHIDORAH_RETREAT_HEALTH_PERCENT = BUILDER
                .comment("How low his health (percent of its max) must fall before he retreats.")
                .defineInRange("retreatHealthPercent", 20, 1, 99);
        GHIDORAH_CORPSE_SECONDS = BUILDER
                .comment("When King Ghidorah dies he collapses and his corpse lies where he fell for this many seconds; then he",
                        "gets up again or disintegrates (ghidorahGetsUp). Also on the in-game config screen.")
                .defineInRange("ghidorahCorpseSeconds", 60, 0, 36000);
        GHIDORAH_GETS_UP = BUILDER
                .comment("true: once ghidorahCorpseSeconds are up, King Ghidorah gets up again (his heads all back, his health",
                        "whole). false: his corpse disintegrates, crumbling away into golden dust, and he's gone for good.",
                        "Also on the in-game config screen.")
                .define("ghidorahGetsUp", false);
        GHIDORAH_STORM_DELAY_TICKS = BUILDER
                .comment("Ticks (20 a second) after his entrance has finished that his weather comes over the dimension he",
                        "rose in (no rain, the sky overcast, lightning twice as often as in a thunderstorm; only where there's",
                        "a sky: not the Nether or the End). Counted from the end of the entrance, not from his spawning.")
                .defineInRange("entranceStormDelayTicks", 60, 0, 12000);
        GHIDORAH_STORM_DURATION_TICKS = BUILDER
                .comment("How long (ticks) his weather after his entrance lasts. 0: none.")
                .defineInRange("entranceStormDurationTicks", 6000, 0, 1_000_000);
        BUILDER.pop();

        BUILDER.push("ghidorah");
        BOSS_FLIGHT_SPEED = BUILDER
                .comment("Boss Flight Speed: how fast Ghidorah (the one-headed wyvern) flies, as a percent of its own speed",
                        "(100: 26 blocks a second). Its takeoff, circling, banking, attack passes and landing all go by it. Read",
                        "by the server every tick, so a change takes hold at once, mid-flight. Also on the in-game config screen.")
                .defineInRange("bossFlightSpeedPercent", 100, 25, 400);
        WYVERN_MAX_HEALTH = BUILDER
                .comment("Ghidorah's health. At half of it the hit that crosses it stops there (exactly half), it's forced down",
                        "and pinned struggling for 800 ticks, and from then on arrows and guns can't hurt it (melee and the",
                        "Lightning Rod Spear still can).")
                .defineInRange("ghidorahMaxHealth", 1000.0, 2.0, 1_000_000.0);
        WYVERN_RESURRECTS_AS = BUILDER
                .comment("What rises when Ghidorah's resurrection ritual ends (the last lightning strike on its corpse): an entity",
                        "id. Exactly one is spawned. If the id isn't an entity in this game, the corpse waits (the ritual stays",
                        "pending, the server log and nearby players are told) until it's set right.")
                .define("ghidorahResurrectsAs", "godzillaminusone:king_ghidorah",
                        o -> o instanceof String str && net.minecraft.resources.ResourceLocation.tryParse(str) != null);
        GHIDORAH_TRANSFORMATION = BUILDER
                .comment("When what rises is King Ghidorah: Ghidorah's corpse turns into him through the ritual's minute, in sight",
                        "(two more necks and heads growing out of its shoulders, its tail splitting in two, his golden scales coming",
                        "through its hide, his back spikes and wings coming out; he gets up and roars), rather than him appearing",
                        "in its place at its end.")
                .define("ghidorahTransformation", true);
        GHIDORAH_TRANSFORMATION_SHAKE = BUILDER
                .comment("The ground shaking for those nearby (within 160 blocks, less the further off) as Ghidorah turns into",
                        "King Ghidorah: at each lightning strike, each surge of his growth, and as he gets up and roars.")
                .define("ghidorahTransformationCameraShake", true);
        GHIDORAH_TRANSFORMATION_SHAKE_INTENSITY = BUILDER
                .comment("How hard it shakes (1: as set; 0: not at all).")
                .defineInRange("ghidorahTransformationCameraShakeIntensity", 1.0, 0.0, 5.0);
        BUILDER.pop();

        BUILDER.push("radar");
        RADAR_RED_DISTANCE = BUILDER
                .comment("The monster radar's light turns red with Godzilla (Minus One or Minus Zero) or Ghidorah (the wyvern or",
                        "King Ghidorah) this close (blocks) to whoever holds it.")
                .defineInRange("radarRedDistance", 150, 8, 4096);
        RADAR_YELLOW_DISTANCE = BUILDER
                .comment("...and yellow with one this close (getting close); further off, or none about, it's green.")
                .defineInRange("radarYellowDistance", 400, 16, 8192);
        BUILDER.pop();

        BUILDER.push("tail_whip");
        TAIL_WHIP_IMPROVED = BUILDER
                .comment("Godzilla's (Minus One's and Minus Zero's) tail whip: his whole body turning to sweep his tail round",
                        "through what's beside or behind him, breaking what it actually passes through (left or right, whichever",
                        "side it's on). Off: his old spin and whip instead.")
                .define("enableImprovedTailWhip", true);
        TAIL_WHIP_MINUS_ONE_TICKS = BUILDER
                .comment("How long Minus One's tail whip takes (ticks; 20 a second). Everything in it, its blows, sounds and",
                        "shaking, keeps pace.")
                .defineInRange("godzillaMinusOneTailWhipDuration", 110, 30, 400);
        TAIL_WHIP_MINUS_ZERO_TICKS = BUILDER
                .comment("How long Minus Zero's tail whip takes (ticks). (The tail swipe from the Godzilla -0.0 add-on takes",
                        "110: 5.5 s, both of them. A world made before 0.2.0 keeps the length it had: 90 for Minus One.)")
                .defineInRange("godzillaMinusZeroTailWhipDuration", 110, 30, 400);
        TAIL_WHIP_BLOCK_DESTRUCTION = BUILDER
                .comment("Whether the tail whip breaks what's built where the tail goes through it (it also needs",
                        "godzilla.breaksBlocks and the mobGriefing game rule).")
                .define("tailWhipBlockDestruction", true);
        TAIL_WHIP_DIRECTIONAL_KNOCKBACK = BUILDER
                .comment("Whether what the tail hits is flung the way the tail is going (off: straight away from him).")
                .define("tailWhipDirectionalKnockback", true);
        TAIL_WHIP_DAMAGE_MULTIPLIER = BUILDER
                .comment("The tail whip's damage, as many times his spin's (0.4 of his attack damage).")
                .defineInRange("tailWhipDamageMultiplier", 1.0, 0.0, 100.0);
        TAIL_WHIP_KNOCKBACK_MULTIPLIER = BUILDER
                .comment("How hard the tail whip flings what it hits.")
                .defineInRange("tailWhipKnockbackMultiplier", 1.0, 0.0, 10.0);
        TAIL_WHIP_CAMERA_SHAKE = BUILDER
                .comment("Whether the tail whip shakes the view of players near the tail (none 100 blocks or more from it).")
                .define("tailWhipCameraShake", true);
        TAIL_WHIP_CAMERA_SHAKE_INTENSITY = BUILDER
                .comment("How hard it shakes it (1: as made).")
                .defineInRange("tailWhipCameraShakeIntensity", 1.0, 0.0, 5.0);
        TAIL_WHIP_DEBRIS = BUILDER
                .comment("Whether the tail whip throws up dust and debris (blocks thrown off along the tail, dust at his feet).")
                .define("tailWhipDebrisParticles", true);
        TAIL_WHIP_PARTICLE_DENSITY = BUILDER
                .comment("How much dust and debris (1: as made).")
                .defineInRange("tailWhipParticleDensity", 1.0, 0.0, 4.0);
        TAIL_WHIP_SOUND_VOLUME = BUILDER
                .comment("How loud the tail whip's sounds are (1: as made).")
                .defineInRange("tailWhipSoundVolume", 1.0, 0.0, 4.0);
        TAIL_WHIP_LEFT_AND_RIGHT = BUILDER
                .comment("Whether he whips to whichever side what he's after is on (off: always round to his right).")
                .define("tailWhipLeftAndRightVariations", true);
        TAIL_WHIP_DOWNWASH = BUILDER
                .comment("How far (blocks, at Minus One's size) below his tail what's under it is still hit as it sweeps round over",
                        "it (the tail swipe from the add-on goes round at knee height, over people on the ground; 0: only what",
                        "the tail itself goes through). Blocks break only where the tail itself goes.")
                .defineInRange("tailWhipDownwash", 10.0, 0.0, 40.0);
        BUILDER.pop();

        BUILDER.push("combat_animations");
        ANIM_MINUS_ONE_TAIL_SWIPE = BUILDER
                .comment("Minus One's tail whip as the tail swipe of the Godzilla -0.0 add-on (GojiDraw and Wan Mine), on his own",
                        "model: a whole turn round on the foot he pivots on, his tail swung round with it. Off: his tail whip of",
                        "0.1.0 (the legacy one, a sweep of 110-150 degrees).")
                .define("updatedMinusOneTailSwipe", true);
        ANIM_MINUS_ZERO_TAIL_SWIPE = BUILDER
                .comment("The same for Minus Zero's.")
                .define("updatedMinusZeroTailSwipe", true);
        ANIM_STOMPS = BUILDER
                .comment("Godzilla's stomp (Minus One's and Minus Zero's) as the add-on's two (stomp_1 with his right foot,",
                        "stomp_2 with his left, whichever side what he's after is on), its blow where and when that foot comes",
                        "down. Off: his old stomp.")
                .define("updatedStomps", true);
        ANIM_SCRATCHES = BUILDER
                .comment("His claw swipes as the add-on's two scratches (scratch_1 with his left hand, scratch_2 with his right),",
                        "his whole upper body in them, the blow as the claws go across in front of him. Off: his old swipes.")
                .define("updatedScratches", true);
        ANIM_MINUS_ZERO_CHARGE = BUILDER
                .comment("Minus Zero's atomic breath charge as the add-on's heat ray (charging, firing, the recoil and the",
                        "recovery), his plates lighting from his tail's tip to his neck as its twenty stages do. Off: his",
                        "charge of 0.1.0. (Minus One's charge is never changed.)")
                .define("minusZeroChargeAnimation", true);
        ANIM_MINUS_ZERO_ROARS = BUILDER
                .comment("Minus Zero's three roars from the add-on (roar_1 territorial, roar_2 aggressive, roar_3 dominance), each",
                        "as it fits what he's roaring at, never the same one twice running. Off: his one old roar.")
                .define("minusZeroRoarVariants", true);
        ANIM_CONTACT_EFFECTS = BUILDER
                .comment("Dust where his feet come down in his stomps and where his claws rake across.")
                .define("environmentalContactEffects", true);
        BUILDER.pop();

        BUILDER.comment("The scar his atomic breath (Minus One's and Minus Zero's, the mob's and a player's) leaves where its",
                "beam runs along or into the ground: a continuous, ragged trench following the beam, scorched black. A beam",
                "fired into the sky, or passing high over a valley, leaves nothing. Never bedrock or anything unbreakable; it",
                "follows mobGriefing and godzillaBreaksBlocks as his other destruction does.").push("atomic_trench");
        TRENCH = BUILDER
                .comment("His beam leaves a trench where it touches the ground.")
                .define("atomicGroundTrench", true);
        TRENCH_SCORCH = BUILDER
                .comment("The trench's floor and broken edges are scorched (blackstone, basalt, smooth basalt, tuff, deepslate,",
                        "cobbled deepslate). Off: it's only dug out.")
                .define("scorchedTerrain", true);
        TRENCH_DEBRIS = BUILDER
                .comment("Dust, smoke, debris and steam where the beam tears up the ground (and boiling where it runs over water).")
                .define("debrisParticles", true);
        TRENCH_SCALE = BUILDER
                .comment("How wide the trench is, times the beam's own width (1.0: as wide as the beam, the mod's own scale).",
                        "Raise it for a cinematic gash (the add-on's own is about 3).")
                .defineInRange("cinematicScale", 1.0, 0.25, 4.0);
        TRENCH_DEPTH = BUILDER
                .comment("How deep the trench is dug at its middle, in blocks, where the beam runs along the ground (shallower",
                        "where it only skims it, and at its edges).")
                .defineInRange("depth", 3, 1, 10);
        TRENCH_BUDGET = BUILDER
                .comment("At most this many blocks of trench are dug a tick, for every beam together (the rest wait for the next",
                        "tick): lower it if digging lags a server.")
                .defineInRange("terrainBudgetPerTick", 3000, 200, 50000);
        TRENCH_SPARES_BLOCK_ENTITIES = BUILDER
                .comment("Chests, furnaces, signs, command blocks and every other block with stored contents are left alone.")
                .define("sparesBlockEntities", true);
        TRENCH_SPARES_SETTLEMENTS = BUILDER
                .comment("The ground inside settlements registered with /godzilla settlement register is left alone.")
                .define("sparesSettlements", true);
        BUILDER.pop();

        BUILDER.push("intimidation");
        INTIMIDATION = BUILDER
                .comment("Godzilla Minus Zero's underwater intimidation display: a player under water (eyes and all) near him, in",
                        "his sight, and he slows, keeps his distance, and his plates and eyes pulse with the owner's recording,",
                        "as loud as it is. Only Minus Zero; only for a player under water.")
                .define("enableUnderwaterIntimidation", true);
        INTIMIDATION_RANGE = BUILDER
                .comment("How near (blocks) a player under water has to be for him to start it; further than this, it ends.")
                .defineInRange("underwaterIntimidationDetectionRange", 100, 8, 256);
        INTIMIDATION_MIN_DISTANCE = BUILDER
                .comment("He never comes closer than this (blocks) to the player while it lasts.")
                .defineInRange("underwaterIntimidationMinimumDistance", 20, 0, 200);
        INTIMIDATION_PREFERRED_DISTANCE = BUILDER
                .comment("How far off (blocks) he keeps, circling the player (30 to 60 about it as he goes).")
                .defineInRange("underwaterIntimidationPreferredDistance", 40, 4, 200);
        INTIMIDATION_CHANCE = BUILDER
                .comment("The chance he starts it when everything's right for it (1: every time).")
                .defineInRange("underwaterIntimidationActivationChance", 1.0, 0.0, 1.0);
        INTIMIDATION_COOLDOWN = BUILDER
                .comment("Ticks (20 a second) after one display ends or is broken off before he starts another (120 s).")
                .defineInRange("underwaterIntimidationCooldown", 2400, 0, 72000);
        INTIMIDATION_SWIM_SPEED = BUILDER
                .comment("How fast he swims during it, as many times his usual speed.")
                .defineInRange("underwaterIntimidationSwimmingSpeedMultiplier", 0.35, 0.0, 2.0);
        INTIMIDATION_LINE_OF_SIGHT = BUILDER
                .comment("Whether he has to be able to see the player to start it (water doesn't hide him; rock does).")
                .define("underwaterIntimidationRequiresLineOfSight", true);
        INTIMIDATION_ENDING = BUILDER
                .comment("Whether, once the recording is over, the owner's closing recording (...intimidation_end) follows, his",
                        "glow following it too, before he turns away. Off: he turns away when the first is over.")
                .define("underwaterIntimidationEndingRecording", true);
        INTIMIDATION_GLOW = BUILDER
                .comment("Whether his plates and eyes glow with the recording (off: he only slows and circles, and it plays).")
                .define("enableAudioReactiveGlow", true);
        INTIMIDATION_THRESHOLD_DB = BUILDER
                .comment("The recording's level (dBFS, its loudest sample in each 10 ms) above which his plates and eyes start to glow.")
                .defineInRange("intimidationAudioThresholdDbFS", -12.0, -60.0, 0.0);
        INTIMIDATION_FULL_DB = BUILDER
                .comment("The level (dBFS) at which they're as bright as they get.")
                .defineInRange("intimidationFullBrightnessDbFS", -2.0, -60.0, 0.0);
        INTIMIDATION_DORSAL_ATTACK = BUILDER
                .comment("How quickly his plates brighten as it gets louder (ms).")
                .defineInRange("intimidationDorsalAttackMilliseconds", 40, 1, 2000);
        INTIMIDATION_DORSAL_HOLD = BUILDER
                .comment("How long his plates hold their brightest at a peak (ms).")
                .defineInRange("intimidationDorsalPeakHoldMilliseconds", 60, 0, 2000);
        INTIMIDATION_DORSAL_RELEASE = BUILDER
                .comment("How long his plates take to fade as it gets quieter (ms).")
                .defineInRange("intimidationDorsalReleaseMilliseconds", 300, 1, 5000);
        INTIMIDATION_EYE_ATTACK = BUILDER
                .comment("The same for his eyes (ms).")
                .defineInRange("intimidationEyeAttackMilliseconds", 30, 1, 2000);
        INTIMIDATION_EYE_HOLD = BUILDER
                .defineInRange("intimidationEyePeakHoldMilliseconds", 80, 0, 2000);
        INTIMIDATION_EYE_RELEASE = BUILDER
                .defineInRange("intimidationEyeReleaseMilliseconds", 450, 1, 5000);
        INTIMIDATION_AV_OFFSET = BUILDER
                .comment("Shifts the glow against the sound (ms; more: the glow later), if your sound comes late or early.")
                .defineInRange("intimidationAudioVisualOffsetMilliseconds", 0, -2000, 2000);
        INTIMIDATION_GLOW_INTENSITY = BUILDER
                .comment("How bright his plates' glow is (1: as made).")
                .defineInRange("underwaterIntimidationGlowIntensity", 1.0, 0.0, 4.0);
        INTIMIDATION_EYE_INTENSITY = BUILDER
                .comment("How bright his eyes' glow is (1: as made).")
                .defineInRange("underwaterIntimidationEyeGlowIntensity", 1.0, 0.0, 4.0);
        INTIMIDATION_VOLUME = BUILDER
                .comment("How loud the recording is (1: as recorded). Only the sound: the glow follows the recording, whatever this is.")
                .defineInRange("underwaterIntimidationSoundVolume", 1.0, 0.0, 1.0);
        INTIMIDATION_GLOW_RADIUS = BUILDER
                .comment("How far round his back the water lights up blue with the loudest of it (blocks).")
                .defineInRange("underwaterIntimidationEnvironmentalGlowRadius", 25, 0, 100);
        INTIMIDATION_SHAKE = BUILDER
                .comment("Whether the loudest of it gently shakes your view (more the nearer him you are).")
                .define("underwaterIntimidationCameraShake", true);
        INTIMIDATION_SHAKE_DB = BUILDER
                .comment("The level (dBFS) above which it shakes your view.")
                .defineInRange("intimidationCameraShakeThresholdDbFS", -6.0, -60.0, 0.0);
        INTIMIDATION_SHAKE_INTENSITY = BUILDER
                .comment("How hard (0 to 2).")
                .defineInRange("underwaterIntimidationCameraShakeIntensity", 0.25, 0.0, 2.0);
        INTIMIDATION_PARTICLES = BUILDER
                .comment("Whether specks and bubbles in the water round him show up as he glows.")
                .define("underwaterIntimidationParticles", true);
        INTIMIDATION_DEBUG = BUILDER
                .comment("A readout on screen while a display is on: the recording's time and level, his glow, its state.")
                .define("underwaterIntimidationDebugDisplay", false);
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}
