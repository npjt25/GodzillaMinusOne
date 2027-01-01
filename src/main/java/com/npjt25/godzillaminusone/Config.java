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
    public static final ForgeConfigSpec.BooleanValue GODZILLA_DESTROYS_VILLAGES;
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
    public static final ForgeConfigSpec.DoubleValue BOMB_ACCELERATION;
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

    // ---- The Odo Island Monster (entity.OdoIslandMonsterEntity)
    public static final ForgeConfigSpec.BooleanValue ODO_ADVANCED;
    public static final ForgeConfigSpec.BooleanValue ODO_STEALTH;
    public static final ForgeConfigSpec.BooleanValue ODO_SOUND;
    public static final ForgeConfigSpec.BooleanValue ODO_STALKING;
    public static final ForgeConfigSpec.BooleanValue ODO_MANNERISMS;
    public static final ForgeConfigSpec.BooleanValue ODO_PROCEDURAL;
    public static final ForgeConfigSpec.BooleanValue ODO_MOMENTUM;
    public static final ForgeConfigSpec.BooleanValue ODO_LIGHT_REACTION;
    public static final ForgeConfigSpec.BooleanValue ODO_ENVIRONMENT;
    public static final ForgeConfigSpec.BooleanValue ODO_HITS;
    public static final ForgeConfigSpec.BooleanValue ODO_OVERSHOOT;
    public static final ForgeConfigSpec.BooleanValue ODO_GRAB;
    public static final ForgeConfigSpec.IntValue ODO_SEARCH_MIN;
    public static final ForgeConfigSpec.IntValue ODO_SEARCH_MAX;
    public static final ForgeConfigSpec.IntValue ODO_STALK_MIN;
    public static final ForgeConfigSpec.IntValue ODO_STALK_MAX;
    public static final ForgeConfigSpec.DoubleValue ODO_BITE_PADDING;
    public static final ForgeConfigSpec.DoubleValue ODO_STOMP_RADIUS;
    public static final ForgeConfigSpec.DoubleValue ODO_STOMP_PUSH;
    public static final ForgeConfigSpec.DoubleValue ODO_ACCURACY;
    public static final ForgeConfigSpec.DoubleValue ODO_GRAB_CHANCE;
    public static final ForgeConfigSpec.IntValue ODO_GRAB_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue ODO_GRAB_THROW;
    public static final ForgeConfigSpec.DoubleValue ODO_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue ODO_DECELERATION;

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
    // ---- G-Ghidorah (0.2.0)
    public static final ForgeConfigSpec.BooleanValue G_ENABLED;
    public static final ForgeConfigSpec.BooleanValue G_TRANSFORMATION;
    public static final ForgeConfigSpec.DoubleValue G_TRANSFORM_THRESHOLD;
    public static final ForgeConfigSpec.IntValue G_TRANSFORM_TICKS;
    public static final ForgeConfigSpec.DoubleValue G_POST_HEALTH;
    public static final ForgeConfigSpec.DoubleValue G_HEALTH_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue G_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue G_FLIGHT_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue G_CHARGE_TICKS;
    public static final ForgeConfigSpec.IntValue G_FIRE_TICKS;
    public static final ForgeConfigSpec.IntValue G_RECOVERY_TICKS;
    public static final ForgeConfigSpec.IntValue G_BREATH_COOLDOWN;
    public static final ForgeConfigSpec.DoubleValue G_BREATH_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue G_BEAM_WIDTH;
    public static final ForgeConfigSpec.DoubleValue G_BLAST_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue G_UNSTABLE;
    public static final ForgeConfigSpec.DoubleValue G_RECOIL;
    public static final ForgeConfigSpec.DoubleValue G_SECOND_BEAM_SHARE;
    public static final ForgeConfigSpec.DoubleValue G_THIRD_BEAM_SHARE;
    public static final ForgeConfigSpec.BooleanValue G_DETERIORATION;
    public static final ForgeConfigSpec.IntValue SETTINGS_VERSION;
    public static final ForgeConfigSpec.DoubleValue G_CENTER_H_DEVIATION;
    public static final ForgeConfigSpec.DoubleValue G_SIDE_H_DEVIATION;
    public static final ForgeConfigSpec.DoubleValue G_CENTER_V_DOWN;
    public static final ForgeConfigSpec.DoubleValue G_CENTER_V_UP;
    public static final ForgeConfigSpec.DoubleValue G_SIDE_V_DOWN;
    public static final ForgeConfigSpec.DoubleValue G_SIDE_V_UP;
    public static final ForgeConfigSpec.BooleanValue G_IMMEDIATE_BREATH;
    public static final ForgeConfigSpec.BooleanValue G_SYNC_GODZILLA_BREATH;
    public static final ForgeConfigSpec.BooleanValue G_CINEMATIC_DEATH;
    public static final ForgeConfigSpec.DoubleValue EMILY_TAKEOFF_TIME;
    public static final ForgeConfigSpec.DoubleValue EMILY_TAKEOFF_SPEED;
    public static final ForgeConfigSpec.DoubleValue EMILY_CRUISE_SPEED;
    public static final ForgeConfigSpec.DoubleValue EMILY_MAXIMUM_SPEED;
    public static final ForgeConfigSpec.DoubleValue EMILY_MINIMUM_SPEED;
    public static final ForgeConfigSpec.DoubleValue EMILY_AIR_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue EMILY_MAXIMUM_BANK;
    public static final ForgeConfigSpec.DoubleValue EMILY_MAXIMUM_PITCH;
    public static final ForgeConfigSpec.DoubleValue EMILY_TAKEOFF_RPM;
    public static final ForgeConfigSpec.DoubleValue EMILY_MAXIMUM_RPM;
    public static final ForgeConfigSpec.DoubleValue EMILY_IDLE_RPM;
    public static final ForgeConfigSpec.DoubleValue EMILY_PROPELLER_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue EMILY_PROPELLER_DECELERATION;
    public static final ForgeConfigSpec.IntValue EMILY_CAPACITY;
    public static final ForgeConfigSpec.DoubleValue EMILY_HEALTH;
    public static final ForgeConfigSpec.DoubleValue EMILY_COLLISION_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue TAKAO_HEALTH;
    public static final ForgeConfigSpec.DoubleValue TAKAO_TURRET_HEALTH;
    public static final ForgeConfigSpec.DoubleValue TAKAO_SPEED;
    public static final ForgeConfigSpec.DoubleValue TAKAO_REVERSE;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue TAKAO_STOPPING;
    public static final ForgeConfigSpec.DoubleValue TAKAO_TURN;
    public static final ForgeConfigSpec.DoubleValue TAKAO_RUDDER;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ROLL;
    public static final ForgeConfigSpec.DoubleValue TAKAO_WAVES;
    public static final ForgeConfigSpec.DoubleValue SHINSEI_MARU_WAVES;
    public static final ForgeConfigSpec.BooleanValue DEAD_FISH;
    public static final ForgeConfigSpec.IntValue DEAD_FISH_RADIUS;
    public static final ForgeConfigSpec.IntValue DEAD_FISH_LIFETIME;
    public static final ForgeConfigSpec.IntValue MAX_FISH_CORPSES;
    public static final ForgeConfigSpec.BooleanValue FISH_DISTRESS;
    public static final ForgeConfigSpec.BooleanValue FISH_BUBBLES;
    public static final ForgeConfigSpec.BooleanValue MODDED_FISH;
    public static final ForgeConfigSpec.IntValue TAKAO_CAPACITY;
    public static final ForgeConfigSpec.DoubleValue TAKAO_TURRET_SPEED;
    public static final ForgeConfigSpec.DoubleValue TAKAO_BARREL_SPEED;
    public static final ForgeConfigSpec.DoubleValue TAKAO_RELOAD;
    public static final ForgeConfigSpec.DoubleValue TAKAO_BROADSIDE_DELAY;
    public static final ForgeConfigSpec.DoubleValue TAKAO_SHELL_SPEED;
    public static final ForgeConfigSpec.DoubleValue TAKAO_RANGE;
    public static final ForgeConfigSpec.DoubleValue TAKAO_TRACK_RANGE;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ONE_BODY;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ONE_HEAD;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ONE_MOUTH;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ZERO_BODY;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ZERO_HEAD;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ZERO_MOUTH;
    public static final ForgeConfigSpec.BooleanValue TAKAO_UNLIMITED_AMMO;
    public static final ForgeConfigSpec.BooleanValue TAKAO_AUTO_TARGETING;
    public static final ForgeConfigSpec.EnumValue<com.npjt25.godzillaminusone.entity.TakaoGuns.Mode> TAKAO_DEFAULT_MODE;
    public static final ForgeConfigSpec.BooleanValue TAKAO_RETALIATION;
    public static final ForgeConfigSpec.BooleanValue TAKAO_BREATH_KILLS;
    public static final ForgeConfigSpec.DoubleValue TAKAO_SINKING_TIME;
    public static final ForgeConfigSpec.DoubleValue TAKAO_ATOMIC_TIME;
    public static final ForgeConfigSpec.BooleanValue TAKAO_BLOCK_DESTRUCTION;
    /** Godzilla Minus One and the Takao (entity.TakaoEncounterController). */
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_ENABLE;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_ONCE;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_ADOPT;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_APPROACH;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_PURSUIT;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_BREACH;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_ROLL;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_BOARDING_ROAR;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_WAIT;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_FINAL_ROAR;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_GLOW;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_EXPLOSION;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_TERRAIN;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_HURTS;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_DAMAGE_RADIUS;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_KNOCKBACK;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_PROTECT_BOAT;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_DEBRIS;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_SHAKE;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_SHAKE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_PARTICLES;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_ROAR_RANGE;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_WRECK_TIME;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_COOLDOWN;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT;
    public static final ForgeConfigSpec.DoubleValue FIRST_CONTACT_RANGE;
    public static final ForgeConfigSpec.DoubleValue FIRST_CONTACT_SEPARATION;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT_SHAKE;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT_EXPLOSION;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT_CLOUDS;
    public static final ForgeConfigSpec.BooleanValue FIRST_CONTACT_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue ROUND_ONE;
    public static final ForgeConfigSpec.DoubleValue ROUND_ONE_HEALTH;
    public static final ForgeConfigSpec.BooleanValue ROUND_ONE_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue ROUND_ONE_SHAKE;
    public static final ForgeConfigSpec.BooleanValue ROUND_ONE_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue ROUND_ONE_ONCE;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_ENABLE;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_REQUIRES_RADAR;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_START_GAP;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_FOLLOW_GAP;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_GOES_ON;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_GOES_ON_THROTTLE;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_TAKEOFF;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_REVEAL;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_BREACH;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_DIVE;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_TOP_SPEED;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_BITE_PREPARE;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_BITE;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_RECOVERY;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_DURATION;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_CLEARANCE;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_SPEED;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_WATER;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_WATER_DENSITY;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_SHAKE;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_DESTROYS;
    public static final ForgeConfigSpec.BooleanValue EMILY_CHASE_LETHAL;
    public static final ForgeConfigSpec.DoubleValue EMILY_CHASE_COOLDOWN;
    public static final ForgeConfigSpec.IntValue G_DEATH_TICKS;
    public static final ForgeConfigSpec.DoubleValue G_PUSH_SPEED;
    public static final ForgeConfigSpec.DoubleValue G_SECOND_PUSH_SPEED;
    public static final ForgeConfigSpec.BooleanValue G_PUSH_RIPS;
    public static final ForgeConfigSpec.DoubleValue G_FLY_BACK_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue ANTI_GRAVITY_RADIUS;
    public static final ForgeConfigSpec.BooleanValue ANTI_GRAVITY_LIFTS_BLOCKS;
    public static final ForgeConfigSpec.IntValue ANTI_GRAVITY_MAX_PIECES;
    public static final ForgeConfigSpec.BooleanValue G_DEATH_TERRAIN;
    public static final ForgeConfigSpec.DoubleValue G_DEATH_RADIUS;
    public static final ForgeConfigSpec.BooleanValue G_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue G_SHAKE;
    public static final ForgeConfigSpec.IntValue GHIDORAH_STORM_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue GHIDORAH_STORM_DURATION_TICKS;

    // Ghidorah, the one-headed wyvern boss
    public static final ForgeConfigSpec.IntValue BOSS_FLIGHT_SPEED;
    public static final ForgeConfigSpec.DoubleValue WYVERN_MAX_HEALTH;
    public static final ForgeConfigSpec.ConfigValue<String> WYVERN_RESURRECTS_AS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_TRANSFORMATION;
    public static final ForgeConfigSpec.IntValue GHIDORAH_ACCURACY;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BITE_RADIUS;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BITE_REACH;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_TRAMPLING;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_DISPLACEMENT;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_STUCK_RECOVERY;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_BODY_BREAKS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_LANDING_BREAKS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_COLLAPSE;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_PURSUIT;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_AIR_BITE;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_INTERCEPTION;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_DIVE;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_PARALLEL;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_LOW;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_LEADS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_FLIGHT;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_SEES;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_HEARS;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_KEEPS;
    public static final ForgeConfigSpec.IntValue GHIDORAH_REMEMBERS;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_SPEED_NORMAL;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_SPEED_CLOSING;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_SPEED_AGGRESSIVE;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_SPEED_DIVE;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BITE_COOLDOWN_MIN;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BITE_COOLDOWN_MAX;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BANK;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_BANK_MOST;
    public static final ForgeConfigSpec.IntValue GHIDORAH_TRAMPLE_TICKS;
    public static final ForgeConfigSpec.BooleanValue PROCEDURAL_MOVEMENT;
    public static final ForgeConfigSpec.BooleanValue GODZILLA_INSTINCTS;
    public static final ForgeConfigSpec.BooleanValue GHIDORAH_TRANSFORMATION_SHAKE;
    public static final ForgeConfigSpec.BooleanValue KING_GHIDORAH_RAZES_VILLAGE;
    public static final ForgeConfigSpec.BooleanValue KING_GHIDORAH_DESTROYS_STRUCTURES;
    public static final ForgeConfigSpec.IntValue KING_GHIDORAH_BEAMS_PER_FIGHT;
    public static final ForgeConfigSpec.DoubleValue GHIDORAH_TRANSFORMATION_SHAKE_INTENSITY;

    // the monster radar
    public static final ForgeConfigSpec.IntValue RADAR_RED_DISTANCE;
    public static final ForgeConfigSpec.IntValue RADAR_YELLOW_DISTANCE;

    // Godzilla's tail whip (Minus One's and Minus Zero's: entity.TailWhip)
    public static final ForgeConfigSpec.BooleanValue TAIL_WHIP_IMPROVED;
    public static final ForgeConfigSpec.IntValue TAIL_WHIP_MINUS_ONE_TICKS;
    public static final ForgeConfigSpec.IntValue TAIL_WHIP_MINUS_ZERO_TICKS;
    public static final ForgeConfigSpec.DoubleValue TAIL_WHIP_SPEED;
    public static final ForgeConfigSpec.DoubleValue MINUS_ZERO_TAIL_SPEED;
    public static final ForgeConfigSpec.DoubleValue STOMP_CRATER_SCALE;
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
    public static final ForgeConfigSpec.BooleanValue STRUCTURAL_COLLAPSE;
    public static final ForgeConfigSpec.IntValue DESTRUCTION_BUDGET;
    public static final ForgeConfigSpec.IntValue COLLAPSE_BLOCKS;
    public static final ForgeConfigSpec.IntValue COLLAPSE_DEBRIS;
    public static final ForgeConfigSpec.BooleanValue TREES_FALL;
    public static final ForgeConfigSpec.BooleanValue SHOCKWAVES_SHATTER;
    public static final ForgeConfigSpec.BooleanValue WATER_ENTERS_CRATERS;
    public static final ForgeConfigSpec.IntValue AFTERMATH_MINUTES;
    public static final ForgeConfigSpec.BooleanValue AFTERMATH_RADIATION;
    public static final ForgeConfigSpec.BooleanValue AFTERMATH_RECOVERY;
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
    public static final ForgeConfigSpec.IntValue MINUS_ZERO_DIVE_DEPTH;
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
    // natural encounters
    public static final ForgeConfigSpec.EnumValue<Preset> PRESET;
    public static final ForgeConfigSpec.BooleanValue NATURAL_ENCOUNTERS;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MIN_WORLD_DAYS;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_COOLDOWN_MIN_DAYS;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_COOLDOWN_MAX_DAYS;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_CHECK_SECONDS;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_CHANCE;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MAX_PER_DIMENSION;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_SPAWN_PROTECTION;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MIN_DISTANCE;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MAX_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_OVERWORLD;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_NETHER;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_END;
    public static final ForgeConfigSpec.BooleanValue ENCOUNTER_OTHER_DIMENSIONS;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MINUS_ONE_WEIGHT;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_MINUS_ZERO_WEIGHT;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_WARNING_MIN;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_WARNING_MAX;
    public static final ForgeConfigSpec.DoubleValue ENCOUNTER_PEACEFUL_CHANCE;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_RAMPAGE_MIN;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_RAMPAGE_MAX;
    public static final ForgeConfigSpec.IntValue ENCOUNTER_HISTORY;
    // personalities
    public static final ForgeConfigSpec.BooleanValue PERSONALITIES;
    public static final ForgeConfigSpec.DoubleValue PERSONALITY_AGGRESSION;
    public static final ForgeConfigSpec.DoubleValue PERSONALITY_CURIOSITY;
    // ocean encounters
    public static final ForgeConfigSpec.BooleanValue OCEAN_ENCOUNTERS;
    public static final ForgeConfigSpec.IntValue OCEAN_MIN_DISTANCE;
    public static final ForgeConfigSpec.IntValue OCEAN_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue OCEAN_CIRCLE_MIN;
    public static final ForgeConfigSpec.IntValue OCEAN_CIRCLE_MAX;
    public static final ForgeConfigSpec.DoubleValue OCEAN_INTIMIDATION_MINUS_ONE;
    public static final ForgeConfigSpec.DoubleValue OCEAN_INTIMIDATION_MINUS_ZERO;
    public static final ForgeConfigSpec.DoubleValue OCEAN_FALSE_DEPARTURE_MINUS_ONE;
    public static final ForgeConfigSpec.DoubleValue OCEAN_FALSE_DEPARTURE_MINUS_ZERO;
    public static final ForgeConfigSpec.IntValue OCEAN_REAPPEAR_MIN;
    public static final ForgeConfigSpec.IntValue OCEAN_REAPPEAR_MAX;
    public static final ForgeConfigSpec.IntValue OCEAN_MAX_FALSE_DEPARTURES;
    // settlement invasions
    public static final ForgeConfigSpec.BooleanValue SETTLEMENT_INVASIONS;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_MIN_VILLAGERS;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_MIN_BEDS;
    public static final ForgeConfigSpec.BooleanValue SETTLEMENT_REQUIRE_BELL;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_APPROACH_MIN;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_APPROACH_MAX;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_WARNING;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_INVASION_MIN;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_INVASION_MAX;
    public static final ForgeConfigSpec.IntValue SETTLEMENT_COOLDOWN_DAYS;
    public static final ForgeConfigSpec.BooleanValue SETTLEMENT_MANUAL;
    public static final ForgeConfigSpec.BooleanValue SETTLEMENT_TERRAIN_DAMAGE;
    // environment (the server's side: what it sends)
    public static final ForgeConfigSpec.BooleanValue ENVIRONMENT_EFFECTS;
    public static final ForgeConfigSpec.BooleanValue ENVIRONMENT_ANIMALS_FLEE;
    public static final ForgeConfigSpec.BooleanValue ENVIRONMENT_VILLAGERS_HIDE;
    public static final ForgeConfigSpec.IntValue ENVIRONMENT_RANGE;
    // air-raid siren
    public static final ForgeConfigSpec.IntValue SIREN_DETECTION;
    public static final ForgeConfigSpec.IntValue SIREN_AUDIBLE;
    public static final ForgeConfigSpec.DoubleValue SIREN_VOLUME;
    public static final ForgeConfigSpec.IntValue SIREN_LINGER;
    // the radar's advanced readout
    public static final ForgeConfigSpec.BooleanValue RADAR_ADVANCED;
    public static final ForgeConfigSpec.IntValue RADAR_MAX_DISTANCE;
    public static final ForgeConfigSpec.IntValue RADAR_ORANGE_DISTANCE;
    public static final ForgeConfigSpec.IntValue RADAR_ADVANCED_RED_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue RADAR_INTERFERENCE;
    public static final ForgeConfigSpec.DoubleValue RADAR_CERTAINTY;
    // cinematic controls
    public static final ForgeConfigSpec.BooleanValue CINEMATIC_MODE;
    public static final ForgeConfigSpec.DoubleValue CINEMATIC_STAGE_TIME;
    public static final ForgeConfigSpec.LongValue CINEMATIC_SEED;
    // Ghidorah's meteor
    public static final ForgeConfigSpec.BooleanValue METEOR_ENTRANCE;
    public static final ForgeConfigSpec.DoubleValue METEOR_SCALE;
    public static final ForgeConfigSpec.IntValue METEOR_ENTRY_SECONDS;
    public static final ForgeConfigSpec.IntValue METEOR_ACTIVATION_DISTANCE;
    public static final ForgeConfigSpec.IntValue METEOR_ACTIVATION_DWELL;
    public static final ForgeConfigSpec.IntValue METEOR_SETTLING_SECONDS;
    public static final ForgeConfigSpec.BooleanValue METEOR_CREATIVE_WAKES;
    public static final ForgeConfigSpec.BooleanValue METEOR_DORMANT_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue METEOR_REMNANTS;
    public static final ForgeConfigSpec.IntValue METEOR_BLOCK_BUDGET;
    public static final ForgeConfigSpec.BooleanValue METEOR_OH_MY_METEORS_ROCK;
    public static final ForgeConfigSpec.BooleanValue METEOR_RADAR_SIGNAL;
    public static final ForgeConfigSpec.IntValue METEOR_VILLAGE_SEARCH;
    public static final ForgeConfigSpec.IntValue METEOR_CRUISE_MIN;
    public static final ForgeConfigSpec.IntValue METEOR_CRUISE_MAX;
    public static final ForgeConfigSpec.IntValue METEOR_INVASION_MIN;
    public static final ForgeConfigSpec.IntValue METEOR_INVASION_MAX;
    public static final ForgeConfigSpec.BooleanValue METEOR_INVASION_UNTIL_DONE;

    /** The presets /godzilla preset and the settings screen set (CUSTOM: whatever's been set by hand). */
    public enum Preset {
        CUSTOM, SURVIVAL, HORROR, CINEMATIC, PERFORMANCE
    }

    // ---- King Ghidorah's storm (storm.KingGhidorahStormController, entity.KingGhidorahStormScript)
    public static final ForgeConfigSpec.BooleanValue STORM_ENTRANCE;
    public static final ForgeConfigSpec.BooleanValue STORM_PERSISTENT;
    // a copper pyramid with a lightning rod on it calls him down (storm.CopperPyramid)
    public static final ForgeConfigSpec.BooleanValue COPPER_PYRAMID;
    public static final ForgeConfigSpec.IntValue COPPER_PYRAMID_DELAY;
    public static final ForgeConfigSpec.IntValue COPPER_PYRAMID_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue STORM_VILLAGE_TRAVEL;
    public static final ForgeConfigSpec.BooleanValue STORM_VILLAGE_DESTRUCTION;
    public static final ForgeConfigSpec.BooleanValue STORM_AFTER_RISING;
    public static final ForgeConfigSpec.IntValue KING_GHIDORAH_MAX_FLIGHT;
    public static final ForgeConfigSpec.BooleanValue STORM_HEIGHT_FLIES;
    public static final ForgeConfigSpec.IntValue STORM_BASE_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue STORM_RADIUS;
    public static final ForgeConfigSpec.DoubleValue STORM_THICKNESS;
    public static final ForgeConfigSpec.IntValue STORM_LAYERS;
    public static final ForgeConfigSpec.DoubleValue STORM_OPACITY;
    public static final ForgeConfigSpec.DoubleValue STORM_FORMATION;
    public static final ForgeConfigSpec.DoubleValue STORM_HOLD;
    public static final ForgeConfigSpec.DoubleValue STORM_DISSIPATION;
    public static final ForgeConfigSpec.BooleanValue STORM_FOLLOWS;
    public static final ForgeConfigSpec.DoubleValue STORM_SPIN_LOWER;
    public static final ForgeConfigSpec.DoubleValue STORM_SPIN_MIDDLE;
    public static final ForgeConfigSpec.DoubleValue STORM_SPIN_UPPER;
    public static final ForgeConfigSpec.DoubleValue STORM_TRAVEL_SPEED;
    public static final ForgeConfigSpec.DoubleValue STORM_ACCELERATION;
    public static final ForgeConfigSpec.DoubleValue STORM_DECELERATION;
    public static final ForgeConfigSpec.BooleanValue STORM_SMOOTH_MOVES;
    public static final ForgeConfigSpec.BooleanValue STORM_SMOOTH_HEIGHT;
    public static final ForgeConfigSpec.DoubleValue STORM_DESCENT;
    public static final ForgeConfigSpec.DoubleValue STORM_RECOVERY;
    public static final ForgeConfigSpec.DoubleValue STORM_ROAR;
    public static final ForgeConfigSpec.DoubleValue STORM_LANDS_FROM;
    public static final ForgeConfigSpec.DoubleValue STORM_LANDS_TO;
    public static final ForgeConfigSpec.BooleanValue STORM_LIGHTNING;
    public static final ForgeConfigSpec.DoubleValue STORM_LIGHTNING_MIN;
    public static final ForgeConfigSpec.DoubleValue STORM_LIGHTNING_MAX;
    public static final ForgeConfigSpec.IntValue STORM_STRIKES;
    public static final ForgeConfigSpec.DoubleValue STORM_LIGHTNING_RADIUS;
    public static final ForgeConfigSpec.DoubleValue STORM_LIGHTNING_CLEAR;
    public static final ForgeConfigSpec.DoubleValue STORM_LIGHTNING_APART;
    public static final ForgeConfigSpec.BooleanValue STORM_LIGHTNING_HURTS;
    public static final ForgeConfigSpec.BooleanValue STORM_LIGHTNING_FIRE;
    public static final ForgeConfigSpec.BooleanValue STORM_ROAR_LIGHTNING;
    public static final ForgeConfigSpec.DoubleValue LANDING_DUST;
    public static final ForgeConfigSpec.DoubleValue LANDING_SHOCKWAVE;
    public static final ForgeConfigSpec.DoubleValue LANDING_KNOCKBACK;
    public static final ForgeConfigSpec.DoubleValue LANDING_SHAKE;
    public static final ForgeConfigSpec.BooleanValue LANDING_BREAKS;
    public static final ForgeConfigSpec.DoubleValue LANDING_BREAKS_RADIUS;
    public static final ForgeConfigSpec.IntValue KING_GHIDORAH_VILLAGE_SEARCH;
    public static final ForgeConfigSpec.DoubleValue STORM_ASCENT;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_WARNING;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_DESCENT;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_RECOVERY;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_ROAR;
    public static final ForgeConfigSpec.DoubleValue STORM_CLEARANCE;
    public static final ForgeConfigSpec.BooleanValue STORM_TRAVEL_IN_COMBAT;
    public static final ForgeConfigSpec.BooleanValue STORM_TRAVEL_CANCELS;
    public static final ForgeConfigSpec.BooleanValue STORM_REMEMBERS;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_DELAY_MIN;
    public static final ForgeConfigSpec.DoubleValue VILLAGE_DELAY_MAX;
    public static final ForgeConfigSpec.IntValue VILLAGE_MAX_SECONDS;
    public static final ForgeConfigSpec.IntValue VILLAGE_AERIAL_PASSES;

    static {
        SETTINGS_VERSION = BUILDER
                .comment("(The mod's own: which version of its defaults this file was last brought up to. Leave it be.)")
                .defineInRange("settingsVersion", 0, 0, 1000);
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
                .comment("Godzilla and the Ghidorahs smash through blocks in their way (also needs the mobGriefing gamerule).")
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
        STOMP_CRATER_SCALE = BUILDER
                .comment("How big the crater a stomp attack of Godzilla's (or King Ghidorah's) leaves is, as many times Godzilla's footprint (as wide,",
                        "as long and as deep: it needs footprints and breaksBlocks on, and mobGriefing). 0: none.")
                .defineInRange("stompCraterScale", 1.5, 0.0, 4.0);
        FOOTPRINTS = BUILDER
                .comment("Each step crushes what he walks on into a footprint of rubble (also needs breaksBlocks and mobGriefing).")
                .define("footprints", true);
        WALK_BREAKS_FROM_Y = BUILDER
                .comment("Walking (Godzilla, Minus Zero, and a player playing as either), he destroys whatever's built in his path,",
                        "wherever it stands, and trees; and at this Y level or above all else in his way too, and stamps footprints",
                        "there (his blows and his breath are another matter). Hills and mountains he climbs.",
                        "Also needs breaksBlocks and mobGriefing.")
                .defineInRange("walkBreaksFromY", 60, -2048, 2048);
        GODZILLA_DESTROYS_VILLAGES = BUILDER
                .comment("With nothing to hunt, Godzilla (Minus One and Minus Zero) goes for whatever's built within 128 blocks of him,",
                        "a village's houses, yours, or another mod's structures, and flattens it, building after building (also needs",
                        "breaksBlocks and mobGriefing). What's in his way as he walks he destroys whether this is on or not.")
                .define("destroysVillages", true);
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
        BOMB_ACCELERATION = BUILDER
                .comment("How fast a dropped nuclear bomb gathers speed (blocks a second, each second): the higher it's dropped from,",
                        "the faster it lands. 1.4: 200 blocks in 16 seconds. More: sooner.")
                .defineInRange("nuclearBombAcceleration", 1.4, 0.1, 20.0);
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
        ANTI_GRAVITY_RADIUS = BUILDER
                .comment("How far round where his blue anti-gravity beams strike everything floats up into the air (creatures, players,",
                        "Godzilla, vehicles, the street and its buildings) before he slams it all down, in blocks.")
                .defineInRange("antiGravityBeamRadius", 24.0, 4.0, 40.0);
        ANTI_GRAVITY_LIFTS_BLOCKS = BUILDER
                .comment("Whether his anti-gravity beams tear blocks out of buildings and streets too (never with mobGriefing or",
                        "godzillaBreaksBlocks off).")
                .define("antiGravityBeamLiftsBlocks", true);
        ANTI_GRAVITY_MAX_PIECES = BUILDER
                .comment("How many pieces (up to 4 by 4 by 4 blocks each) of them it tears loose at most, each time: fewer is lighter on",
                        "a slow computer.")
                .defineInRange("antiGravityBeamMaxPieces", 160, 0, 400);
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
                        "(G-Ghidorah never gets up again, whatever this says.) Also on the in-game config screen.")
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

        BUILDER.comment("G-Ghidorah: King Ghidorah mutated by Godzilla Minus Zero's atomic energy (0.2.0).").push("g_ghidorah");
        G_ENABLED = BUILDER
                .comment("Whether G-Ghidorah exists at all: off, King Ghidorah never turns into him (his egg still spawns one).")
                .define("enableGGhidorah", true);
        G_TRANSFORMATION = BUILDER
                .comment("King Ghidorah, brought down to kingGhidorahTransformationHealthThreshold of his health, turns into",
                        "G-Ghidorah (once; whatever blow takes him there, even one that would kill him).")
                .define("enableKingGhidorahTransformation", true);
        G_TRANSFORM_THRESHOLD = BUILDER
                .comment("The share of his max health King Ghidorah transforms at (0.25: a quarter).")
                .defineInRange("kingGhidorahTransformationHealthThreshold", 0.25, 0.01, 0.95);
        G_TRANSFORM_TICKS = BUILDER
                .comment("How long the transformation takes (ticks, 20 a second); its animation plays over it.")
                .defineInRange("gGhidorahTransformationDurationTicks", 400, 100, 2400);
        G_POST_HEALTH = BUILDER
                .comment("G-Ghidorah's health when the transformation's done, a share of his max health (0.25: a quarter left; 1.0:",
                        "whole). (It was gGhidorahPostTransformationHealthPercent, 1.0, before: that's no longer read.)")
                .defineInRange("gGhidorahHealthLeftAfterTransformation", 0.25, 0.05, 1.0);
        G_HEALTH_MULTIPLIER = BUILDER
                .comment("His max health, as many times King Ghidorah's.")
                .defineInRange("gGhidorahHealthMultiplier", 1.0, 0.1, 20.0);
        G_SPEED_MULTIPLIER = BUILDER
                .comment("How fast he walks, as many times his own pace (nine tenths of King Ghidorah's: he is heavier).")
                .defineInRange("gGhidorahSpeedMultiplier", 1.0, 0.1, 5.0);
        G_FLIGHT_SPEED_MULTIPLIER = BUILDER
                .comment("How fast he flies, as many times his own speed (0.95 of King Ghidorah's).")
                .defineInRange("gGhidorahFlightSpeedMultiplier", 1.0, 0.1, 5.0);
        G_CHARGE_TICKS = BUILDER
                .comment("His triple atomic breath's charge (ticks): his dorsal plates lighting up, front to back.")
                .defineInRange("gGhidorahAtomicChargeDurationTicks", 160, 20, 1200);
        G_FIRE_TICKS = BUILDER
                .comment("How long his three beams fire (ticks).")
                .defineInRange("gGhidorahAtomicBreathDurationTicks", 100, 20, 600);
        G_RECOVERY_TICKS = BUILDER
                .comment("His recovery after firing (ticks): jaws closing, heads lowering, panting.")
                .defineInRange("gGhidorahAtomicRecoveryDurationTicks", 80, 10, 600);
        G_BREATH_COOLDOWN = BUILDER
                .comment("Seconds before he can use his triple atomic breath again (counted from the end of his recovery).")
                .defineInRange("gGhidorahAtomicBreathCooldownSeconds", 45, 0, 3600);
        G_BREATH_DAMAGE = BUILDER
                .comment("Damage each beam does each tick to what it passes through (Godzilla takes his share as a rival's blow).")
                .defineInRange("gGhidorahAtomicBreathDamage", 40.0, 0.0, 100000.0);
        G_BEAM_WIDTH = BUILDER
                .comment("How wide his beams are drawn and hit, as many times the standard width.")
                .defineInRange("gGhidorahAtomicBeamWidth", 1.0, 0.2, 5.0);
        G_BLAST_MULTIPLIER = BUILDER
                .comment("Each beam's blast where it ends, as many times Godzilla Minus One's atomic blast (radii).")
                .defineInRange("gGhidorahAtomicBlastRadiusMultiplier", 0.70, 0.0, 3.0);
        G_UNSTABLE = BUILDER
                .comment("His beams unstable: each head's recoil throws its beam about (within the deviations below), the",
                        "same on every client. false: the three hold steady on the target.")
                .define("gGhidorahUnstableBreath", true);
        G_RECOIL = BUILDER
                .comment("How hard the recoil throws his heads about, more and more as he goes on firing (1.0: up to the full deviations",
                        "at the end of it; more: sooner. Never past them).")
                .defineInRange("gGhidorahRecoilStrength", 1.1, 0.0, 2.0);
        G_CENTER_H_DEVIATION = BUILDER
                .comment("How far (degrees) his middle head's beam can swing left or right of the target.")
                .defineInRange("gGhidorahCenterHeadHorizontalDeviation", 15.0, 0.0, 90.0);
        G_SIDE_H_DEVIATION = BUILDER
                .comment("How far (degrees) his outer heads' beams can swing left or right.")
                .defineInRange("gGhidorahSideHeadHorizontalDeviation", 45.0, 0.0, 120.0);
        G_CENTER_V_DOWN = BUILDER
                .comment("How far (degrees) his middle head's beam can dip below the target...")
                .defineInRange("gGhidorahCenterHeadVerticalDownDeviation", 15.0, 0.0, 90.0);
        G_CENTER_V_UP = BUILDER
                .comment("...and rise above it.")
                .defineInRange("gGhidorahCenterHeadVerticalUpDeviation", 30.0, 0.0, 90.0);
        G_SIDE_V_DOWN = BUILDER
                .comment("How far (degrees) his outer heads' beams can dip below the target...")
                .defineInRange("gGhidorahSideHeadVerticalDownDeviation", 35.0, 0.0, 90.0);
        G_SIDE_V_UP = BUILDER
                .comment("...and rise above it.")
                .defineInRange("gGhidorahSideHeadVerticalUpDeviation", 60.0, 0.0, 90.0);
        G_SECOND_BEAM_SHARE = BUILDER
                .comment("Two of his beams on the same one at once: how much of its damage the second does (0.5: half)...")
                .defineInRange("gGhidorahSecondBeamDamageShare", 0.5, 0.0, 1.0);
        G_THIRD_BEAM_SHARE = BUILDER
                .comment("...and the third.")
                .defineInRange("gGhidorahThirdBeamDamageShare", 0.25, 0.0, 1.0);
        G_DETERIORATION = BUILDER
                .comment("Whether he wears out as his last quarter of health goes: twitching, light leaking from his plates and then",
                        "cracks of it in him, breathing hard, his recoil worse, his wings unsteady, and at the last biting faster.")
                .define("gGhidorahDeterioration", true);
        G_IMMEDIATE_BREATH = BUILDER
                .comment("Straight after his transformation, he charges his triple atomic breath.")
                .define("gGhidorahImmediateAtomicBreath", true);
        G_SYNC_GODZILLA_BREATH = BUILDER
                .comment("As he starts charging, a Godzilla he's fighting starts charging his own breath at him (if he can).")
                .define("gGhidorahSynchronizedGodzillaBreath", true);
        G_CINEMATIC_DEATH = BUILDER
                .comment("Killed by Godzilla Minus Zero's atomic breath, he is driven back on his feet, his own beams torn up",
                        "into the sky, cracks of light spreading through him, and blows apart (nothing left of him). false: he falls as King Ghidorah does.")
                .define("gGhidorahCinematicDeath", true);
        G_PUSH_SPEED = BUILDER
                .comment("How fast Minus Zero's first beam drives him back as he dies (blocks a second).")
                .defineInRange("gGhidorahPushBackSpeed", 10.0, 0.0, 60.0);
        G_SECOND_PUSH_SPEED = BUILDER
                .comment("...and how fast his second beam does, until he blows apart with it.")
                .defineInRange("gGhidorahSecondPushBackSpeed", 30.0, 0.0, 60.0);
        G_PUSH_RIPS = BUILDER
                .comment("Whether his feet rip the ground open as he's driven back (also needs mobGriefing).")
                .define("gGhidorahPushBackRipsTerrain", true);
        G_FLY_BACK_DISTANCE = BUILDER
                .comment("King Ghidorah, struck down to his transformation's threshold, flies this many blocks back from whoever he's",
                        "fighting, lands and turns into G-Ghidorah there (Godzilla waiting for him); then they charge their breaths at",
                        "each other from there. 0: he transforms where he stands. (It replaces gGhidorahFlyBackDistance, which was 60:",
                        "that's no longer read.)")
                .defineInRange("gGhidorahTransformDistance", 110.0, 0.0, 160.0);
        G_DEATH_TICKS = BUILDER
                .comment("How long that death takes (ticks), before he blows apart: by a player's breath as Minus Zero, or a blow.",
                        "(By Godzilla Minus Zero's own two beams it goes by them: 160 from the first, blowing apart with the second.)")
                .defineInRange("gGhidorahAtomicDeathDurationTicks", 160, 40, 1200);
        G_DEATH_TERRAIN = BUILDER
                .comment("Whether his death's explosion breaks the ground and what's built (also needs mobGriefing).")
                .define("gGhidorahDeathExplosionTerrainDamage", true);
        G_DEATH_RADIUS = BUILDER
                .comment("His death's explosion, as many times Godzilla Minus One's atomic blast (radii).")
                .defineInRange("gGhidorahDeathExplosionRadiusMultiplier", 0.8, 0.0, 3.0);
        G_PARTICLES = BUILDER
                .comment("His sparks, glow particles and smoke (his charge, his beams, his transformation and death).")
                .define("gGhidorahParticles", true);
        G_SHAKE = BUILDER
                .comment("The ground shaking (camera) with his transformation, his beams and his death.")
                .define("gGhidorahScreenShake", true);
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
        GHIDORAH_ACCURACY = BUILDER
                .comment("How many of Ghidorah's attacks at a player on foot are aimed true at them (percent): the rest it misjudges,",
                        "overshoots or thinks better of, never two running. Its attacks at villagers, golems, other mobs and anything",
                        "driven or sailed (whoever's in it) are always aimed true, but for its lightning at an aircraft: 35 percent of",
                        "that strikes. A true one can still be dodged.")
                .defineInRange("ghidorahAccuracyOnFoot", 85, 50, 100);
        GHIDORAH_BITE_RADIUS = BUILDER
                .comment("How close to Ghidorah's closing jaws something has to be to be bitten (blocks).")
                .defineInRange("ghidorahBiteRadius", 3.75, 2.0, 7.0);
        GHIDORAH_BITE_REACH = BUILDER
                .comment("How far Ghidorah's bite reaches on foot (blocks, from the middle of it): it bites at what's this near, and lunges",
                        "no further for it. (In the air, after an aircraft, it's as it was.)")
                .defineInRange("ghidorahBiteReach", 38.0, 30.0, 45.0);
        GHIDORAH_TRAMPLING = BUILDER
                .comment("Ghidorah (the one-headed one) crushes what its feet come down on as it walks, without stopping to stamp on it.")
                .define("enableGhidorahPassiveTrampling", true);
        GHIDORAH_DISPLACEMENT = BUILDER
                .comment("What's beside Ghidorah's legs as it walks is pushed out of their way.")
                .define("enableGhidorahMobDisplacement", true);
        GHIDORAH_STUCK_RECOVERY = BUILDER
                .comment("Ghidorah, getting nowhere, works out what's stopping it and gets by step by step: pushes small creatures aside, steps round,",
                        "breaks through, and only then takes off. Off: it takes off.")
                .define("enableGhidorahImprovedStuckRecovery", true);
        GHIDORAH_BODY_BREAKS = BUILDER
                .comment("Each part of Ghidorah's body (feet, legs, chest, neck, claws, wings, tail) breaks what it really touches. Off: whatever's built",
                        "in the box round it is trodden flat, as before. Either way only as mobGriefing and godzillaBreaksBlocks allow.")
                .define("enableGhidorahPhysicalDestruction", true);
        GHIDORAH_LANDING_BREAKS = BUILDER
                .comment("Ghidorah coming down breaks what's round its feet, more the harder it lands; brought down out of the sky it smashes a wide crater of ruin.")
                .define("enableGhidorahLandingDestruction", true);
        GHIDORAH_COLLAPSE = BUILDER
                .comment("What Ghidorah leaves without support falls in (only while enableStructuralCollapse is on too).")
                .define("enableGhidorahStructuralCollapse", true);
        GHIDORAH_PURSUIT = BUILDER
                .comment("Ghidorah hunts aircraft with its whole repertoire: from behind, from the side, from above, beside the cockpit, low over the land,",
                        "and looks for one it's lost. Off: it only hangs on their tail.")
                .define("enableGhidorahAircraftPursuit", true);
        GHIDORAH_AIR_BITE = BUILDER
                .comment("Ghidorah bites aircraft in the air.")
                .define("enableGhidorahAerialBite", true);
        GHIDORAH_INTERCEPTION = BUILDER
                .comment("Ghidorah cuts in on aircraft from the side.")
                .define("enableGhidorahAerialInterception", true);
        GHIDORAH_DIVE = BUILDER
                .comment("Ghidorah climbs above aircraft and dives on them.")
                .define("enableGhidorahDivingAttack", true);
        GHIDORAH_PARALLEL = BUILDER
                .comment("Ghidorah now and then flies beside an aircraft's cockpit for a few seconds.")
                .define("enableGhidorahParallelFlight", true);
        GHIDORAH_LOW = BUILDER
                .comment("Ghidorah follows aircraft down low, over treetops and roofs.")
                .define("enableGhidorahLowAltitudePursuit", true);
        GHIDORAH_LEADS = BUILDER
                .comment("Ghidorah aims its lightning where an aircraft will be when it fires, and follows it (slowly) with the beam.")
                .define("enableGhidorahPredictiveLightning", true);
        GHIDORAH_FLIGHT = BUILDER
                .comment("Ghidorah takes time to gather speed, slow down, bank and pull out of a dive as it hunts aircraft.")
                .define("enableGhidorahAdvancedFlightPhysics", true);
        GHIDORAH_SEES = BUILDER
                .comment("How far off Ghidorah sees an aircraft (blocks).")
                .defineInRange("ghidorahAircraftDetectionRange", 400.0, 50.0, 1000.0);
        GHIDORAH_HEARS = BUILDER
                .comment("How far off it hears one with its engine running, in sight or not (blocks).")
                .defineInRange("ghidorahAircraftEngineDetectionRange", 500.0, 50.0, 1000.0);
        GHIDORAH_KEEPS = BUILDER
                .comment("How far it follows one before it gives up (blocks). (It only goes where the world's loaded.)")
                .defineInRange("ghidorahAircraftPursuitRange", 800.0, 100.0, 1500.0);
        GHIDORAH_REMEMBERS = BUILDER
                .comment("How long it looks for an aircraft it's lost.")
                .defineInRange("ghidorahAircraftMemorySeconds", 25, 5, 120);
        GHIDORAH_SPEED_NORMAL = BUILDER
                .comment("How fast it goes after an aircraft, next to that aircraft's cruising speed.")
                .defineInRange("ghidorahNormalPursuitSpeedMultiplier", 1.05, 0.5, 2.0);
        GHIDORAH_SPEED_CLOSING = BUILDER
                .comment("...closing in on it.")
                .defineInRange("ghidorahClosingSpeedMultiplier", 1.15, 0.5, 2.5);
        GHIDORAH_SPEED_AGGRESSIVE = BUILDER
                .comment("...attacking it.")
                .defineInRange("ghidorahAggressivePursuitSpeedMultiplier", 1.25, 0.5, 2.5);
        GHIDORAH_SPEED_DIVE = BUILDER
                .comment("...diving on it.")
                .defineInRange("ghidorahDivingSpeedMultiplier", 1.45, 0.5, 3.0);
        GHIDORAH_BITE_COOLDOWN_MIN = BUILDER
                .comment("Between its bites in the air, at the least (seconds).")
                .defineInRange("ghidorahAerialBiteCooldownMin", 4.0, 1.0, 60.0);
        GHIDORAH_BITE_COOLDOWN_MAX = BUILDER
                .comment("...and at the most.")
                .defineInRange("ghidorahAerialBiteCooldownMax", 7.0, 1.0, 60.0);
        GHIDORAH_BANK = BUILDER
                .comment("How far over it banks, turning in flight (degrees).")
                .defineInRange("ghidorahNormalBankAngle", 30.0, 0.0, 60.0);
        GHIDORAH_BANK_MOST = BUILDER
                .comment("...and in a hard turn after an aircraft.")
                .defineInRange("ghidorahMaximumBankAngle", 55.0, 0.0, 80.0);
        GHIDORAH_TRAMPLE_TICKS = BUILDER
                .comment("How often what's at its feet is looked at (ticks; its feet coming down always are).")
                .defineInRange("ghidorahPassiveTramplingIntervalTicks", 3, 1, 20);
        WYVERN_RESURRECTS_AS = BUILDER
                .comment("What rises when Ghidorah's resurrection ritual ends (the last lightning strike on its corpse): an entity",
                        "id. Exactly one is spawned. If the id isn't an entity in this game, the corpse waits (the ritual stays",
                        "pending, the server log and nearby players are told) until it's set right.")
                .define("ghidorahResurrectsAs", "godzillaminusone:king_ghidorah",
                        o -> o instanceof String str && net.minecraft.resources.ResourceLocation.tryParse(str) != null);
        GHIDORAH_TRANSFORMATION = BUILDER
                .comment("When what rises is King Ghidorah: Ghidorah's corpse lies still for 10 seconds, then turns into him in sight",
                        "(two more necks and heads growing out of its shoulders, its tail splitting in two, his golden scales coming",
                        "through its hide, his back spikes and wings coming out; he gets up and roars), rather than him appearing",
                        "in its place at its end.")
                .define("ghidorahTransformation", true);
        KING_GHIDORAH_RAZES_VILLAGE = BUILDER
                .comment("Risen from Ghidorah, King Ghidorah makes for the nearest village (or settlement registered with",
                        "/godzilla settlement register) and destroys it, its villagers and its buildings, his anti-gravity beams first,",
                        "before anything else; then the next, and the next. Whoever hurts him he turns on. (What he breaks: as",
                        "anywhere, with mobGriefing and godzillaBreaksBlocks.)")
                .define("kingGhidorahDestroysNearestVillage", true);
        KING_GHIDORAH_DESTROYS_STRUCTURES = BUILDER
                .comment("Whatever's built that he can see (within 220 blocks: a village, your house, another mod's structures) King",
                        "Ghidorah tears up with his anti-gravity beams, with nobody to hunt, or now and then as he hunts them. (Not",
                        "with antiGravityBeamLiftsBlocks, mobGriefing or godzillaBreaksBlocks off.)")
                .define("kingGhidorahDestroysStructures", true);
        KING_GHIDORAH_BEAMS_PER_FIGHT = BUILDER
                .comment("How many times in a fight King Ghidorah fires his gravity beams (the golden ones, with lightning) at Godzilla.",
                        "The fight's over once he's had no Godzilla to fight for a minute. 0: never.")
                .defineInRange("kingGhidorahGravityBeamsPerFight", 2, 0, 100);
        GHIDORAH_TRANSFORMATION_SHAKE = BUILDER
                .comment("The ground shaking for those nearby (within 160 blocks, less the further off) as Ghidorah turns into",
                        "King Ghidorah: at each lightning strike, each surge of his growth, and as he gets up and roars.")
                .define("ghidorahTransformationCameraShake", true);
        GHIDORAH_TRANSFORMATION_SHAKE_INTENSITY = BUILDER
                .comment("How hard it shakes (1: as set; 0: not at all).")
                .defineInRange("ghidorahTransformationCameraShakeIntensity", 1.0, 0.0, 5.0);
        BUILDER.pop();

        BUILDER.push("kaiju_movement");
        PROCEDURAL_MOVEMENT = BUILDER
                .comment("The monsters' own movement over their animations: heads turning to what they're minding, necks and tails",
                        "following, breathing, blinking and the rest of their habits. (Only how they look: nothing they do.)")
                .define("proceduralMovement", true);
        GODZILLA_INSTINCTS = BUILDER
                .comment("What Godzilla (Minus One and Minus Zero) does on his own time: stops to look about him, turns to where he's hit from",
                        "and to what blows up near him and goes to see, looks a player far off over before he makes up his mind about them,",
                        "remembers for a minute who hurt him, tires of chasing something small, swims under for a while. Never while a fight,",
                        "a scene or an encounter has him.")
                .define("godzillaInstincts", true);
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
        TAIL_WHIP_SPEED = BUILDER
                .comment("How much faster than its duration above the tail whip plays (both of them): 1.5 is half as fast again",
                        "(110 ticks in 73). 1.0: as long as its duration says.")
                .defineInRange("tailWhipSpeed", 1.5, 0.25, 4.0);
        MINUS_ZERO_TAIL_SPEED = BUILDER
                .comment("How much faster again all of Minus Zero's tail attacks go (his tail whip, on top of tailWhipSpeed, and",
                        "his tail strike: the plate at the tip of his tail lighting, and its swipe): 1.5 is half as fast again.")
                .defineInRange("godzillaMinusZeroTailAttackSpeed", 1.5, 0.25, 4.0);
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

        BUILDER.comment("How much of a tick the mod's bigger work may take. (Graphics are each player's own: godzillaminusone-client.toml.)")
                .push("performance");
        DESTRUCTION_BUDGET = BUILDER
                .comment("How many blocks the blasts going on in a dimension look at in a tick, all of them together: with several at",
                        "once, or a lower number, they take longer to spread, and the server keeps up. (Buildings coming down:",
                        "collapseBlocksPerTick; the breath's trench: its own.)")
                .defineInRange("destructionBlocksPerTick", 24000, 1000, 200000);
        BUILDER.pop();

        BUILDER.comment("What the monsters' destruction leads to, and leaves behind. All of it follows mobGriefing and the settings for",
                "each monster's own destruction, and only ever happens near what they've just broken.").push("destruction_aftermath");
        STRUCTURAL_COLLAPSE = BUILDER
                .comment("What's left of a building that stands on nothing any more (or on far too little of itself) after one of them",
                        "has torn through it comes down a moment later, creaking first, the way it was hit.")
                .define("structuralCollapse", true);
        COLLAPSE_BLOCKS = BUILDER
                .comment("How many blocks of each falling building come down a tick. (Less: slower, and lighter on the server.)")
                .defineInRange("collapseBlocksPerTick", 160, 10, 2000);
        COLLAPSE_DEBRIS = BUILDER
                .comment("How many of a falling building's blocks fly as debris; the rest just break.")
                .defineInRange("collapseDebris", 90, 0, 500);
        TREES_FALL = BUILDER
                .comment("Trees they knock down fall over, away from the blow, instead of just breaking.")
                .define("treesFall", true);
        SHOCKWAVES_SHATTER = BUILDER
                .comment("Stomps, heavy landings and atomic blasts shatter the windows round them.")
                .define("shockwavesShatterWindows", true);
        WATER_ENTERS_CRATERS = BUILDER
                .comment("Water beside a crater, a trench or a deep footprint runs into it.")
                .define("waterEntersCraters", true);
        AFTERMATH_MINUTES = BUILDER
                .comment("For how many minutes an atomic blast's crater stays radioactive and smoking, less and less. 0: not at all.")
                .defineInRange("aftermathMinutes", 15, 0, 240);
        AFTERMATH_RADIATION = BUILDER
                .comment("Whether being there meanwhile (and in the water there, further out) gives you Radiation. The hazmat suit keeps",
                        "it off.")
                .define("aftermathRadiation", true);
        AFTERMATH_RECOVERY = BUILDER
                .comment("Whether the burnt ground slowly grows over again meanwhile. (What was built there is never put back.)")
                .define("aftermathRecovery", true);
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
        MINUS_ZERO_DIVE_DEPTH = BUILDER
                .comment("Minus Zero swims under the water only where it's deeper than this many blocks; anywhere shallower he swims at",
                        "the surface, his dorsal fins out of it. 0: his own height (about 68 blocks; most of Minecraft's oceans are",
                        "shallower, so there he's always at the surface).")
                .defineInRange("minusZeroDiveDepth", 0, 0, 320);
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

        BUILDER.comment("Natural encounters: now and then (days apart) Godzilla comes on his own, near a player: first the signs",
                "of him (rumbling, footsteps far off, the sea stirring, animals running), then himself. Not every encounter",
                "comes to a fight: he may only look, or follow, and go. Only in a world old enough, never near its spawn.",
                "Spawn eggs, commands and playing as him are unaffected by all of this.").push("natural_encounters");
        PRESET = BUILDER
                .comment("The last preset applied (/godzilla preset <name>, or the settings screen): SURVIVAL, HORROR, CINEMATIC,",
                        "PERFORMANCE, or CUSTOM. Changing it here does nothing by itself; applying one sets the settings it's for.")
                .defineEnum("preset", Preset.CUSTOM);
        NATURAL_ENCOUNTERS = BUILDER
                .comment("Godzilla comes on his own, now and then.")
                .define("naturalEncountersEnabled", true);
        ENCOUNTER_MIN_WORLD_DAYS = BUILDER
                .comment("Not until the world is this many days old (Minecraft days, 20 minutes each).")
                .defineInRange("minimumWorldAgeDays", 3, 0, 1000);
        ENCOUNTER_COOLDOWN_MIN_DAYS = BUILDER
                .comment("At least this many days between one natural encounter and the next...")
                .defineInRange("minimumCooldownDays", 3, 0, 1000);
        ENCOUNTER_COOLDOWN_MAX_DAYS = BUILDER
                .comment("...and at most this many (a random time between the two).")
                .defineInRange("maximumCooldownDays", 5, 0, 1000);
        ENCOUNTER_CHECK_SECONDS = BUILDER
                .comment("How often (seconds) the server considers starting one, once the cooldown's over.")
                .defineInRange("encounterCheckIntervalSeconds", 120, 5, 3600);
        ENCOUNTER_CHANCE = BUILDER
                .comment("The chance, each time it considers it, that one starts.")
                .defineInRange("encounterProbability", 0.15, 0.0, 1.0);
        ENCOUNTER_MAX_PER_DIMENSION = BUILDER
                .comment("At most this many natural Godzillas in a dimension at once (the encounter system's own; any others",
                        "aren't counted).")
                .defineInRange("maximumNaturalGodzillasPerDimension", 1, 1, 4);
        ENCOUNTER_SPAWN_PROTECTION = BUILDER
                .comment("None comes within this many blocks of the world's spawn.")
                .defineInRange("protectedWorldSpawnRadius", 300, 0, 10000);
        ENCOUNTER_MIN_DISTANCE = BUILDER
                .comment("He comes from at least this far (blocks) from the player he comes for...")
                .defineInRange("minimumSpawnDistance", 150, 32, 1000);
        ENCOUNTER_MAX_DISTANCE = BUILDER
                .comment("...and at most this far. Out at sea, an island or a coastline first.")
                .defineInRange("maximumSpawnDistance", 300, 48, 2000);
        ENCOUNTER_OVERWORLD = BUILDER.define("overworldSpawning", true);
        ENCOUNTER_NETHER = BUILDER.define("netherSpawning", false);
        ENCOUNTER_END = BUILDER.define("endSpawning", false);
        ENCOUNTER_OTHER_DIMENSIONS = BUILDER.comment("Any other mod's dimensions.").define("otherDimensionSpawning", false);
        ENCOUNTER_MINUS_ONE_WEIGHT = BUILDER
                .comment("How often it's Minus One that comes, against Minus Zero (out of the two weights together).")
                .defineInRange("minusOneSelectionWeight", 80, 0, 1000);
        ENCOUNTER_MINUS_ZERO_WEIGHT = BUILDER.defineInRange("minusZeroSelectionWeight", 20, 0, 1000);
        ENCOUNTER_WARNING_MIN = BUILDER
                .comment("How long (seconds) the signs of him last before he comes (a random time between the two).")
                .defineInRange("warningMinimumSeconds", 20, 0, 600);
        ENCOUNTER_WARNING_MAX = BUILDER.defineInRange("warningMaximumSeconds", 60, 0, 600);
        ENCOUNTER_PEACEFUL_CHANCE = BUILDER
                .comment("The chance (before his personality has its say) that, having looked, he only goes: a sighting, no fight.")
                .defineInRange("peacefulSightingChance", 0.35, 0.0, 1.0);
        ENCOUNTER_RAMPAGE_MIN = BUILDER
                .comment("How long (seconds) a rampage lasts out in the open, before he loses interest (a village's is set below).")
                .defineInRange("rampageMinimumSeconds", 60, 10, 3600);
        ENCOUNTER_RAMPAGE_MAX = BUILDER.defineInRange("rampageMaximumSeconds", 180, 10, 3600);
        ENCOUNTER_HISTORY = BUILDER
                .comment("How many past encounters are remembered (/godzilla encounter history; it steers who's chosen next).")
                .defineInRange("maximumHistoryEntries", 50, 1, 1000);
        BUILDER.pop();

        BUILDER.comment("What Godzilla is like: his state (calm, curious, alert, territorial, intimidating, stalking, aggressive,",
                "enraged, exhausted, retreating, dormant) moved by his meters (aggression, curiosity, awareness, territorial",
                "interest, exhaustion, interest in a target). Minus One: animal, territorial, quick to anger, loud. Minus Zero:",
                "patient, watchful, under the water, still for long spells, then not. Only a Godzilla from an encounter (or one",
                "put in a state by /godzilla behavior set) acts on it; never one a player plays as.").push("personalities");
        PERSONALITIES = BUILDER
                .comment("Encounter Godzillas act on their personality (off: they behave as any other Godzilla does).")
                .define("personalitiesEnabled", true);
        PERSONALITY_AGGRESSION = BUILDER
                .comment("How quickly his aggression rises (1: as made).")
                .defineInRange("aggressionMultiplier", 1.0, 0.0, 5.0);
        PERSONALITY_CURIOSITY = BUILDER
                .comment("How quickly his curiosity rises (1: as made).")
                .defineInRange("curiosityMultiplier", 1.0, 0.0, 5.0);
        BUILDER.pop();

        BUILDER.comment("At sea: a player on a boat (or out on the water) is stalked from under it: the water stirs, then he",
                "watches, circles, perhaps shows himself, comes after them, and sinks out of sight. Perhaps only to come back.")
                .push("ocean_encounters");
        OCEAN_ENCOUNTERS = BUILDER.define("oceanEncountersEnabled", true);
        OCEAN_MIN_DISTANCE = BUILDER
                .comment("He comes from at least this far (blocks) off...")
                .defineInRange("minimumEncounterDistance", 100, 32, 1000);
        OCEAN_MAX_DISTANCE = BUILDER.comment("...and at most this far.").defineInRange("maximumEncounterDistance", 200, 48, 2000);
        OCEAN_CIRCLE_MIN = BUILDER
                .comment("How far off (blocks) he circles them (somewhere between the two, changing as he goes).")
                .defineInRange("circlingMinimumDistance", 35, 8, 200);
        OCEAN_CIRCLE_MAX = BUILDER.defineInRange("circlingMaximumDistance", 75, 8, 300);
        OCEAN_INTIMIDATION_MINUS_ONE = BUILDER
                .comment("The chance he shows himself (his intimidation) before he comes after them: Minus One...")
                .defineInRange("minusOneIntimidationChance", 0.25, 0.0, 1.0);
        OCEAN_INTIMIDATION_MINUS_ZERO = BUILDER.comment("...Minus Zero.").defineInRange("minusZeroIntimidationChance", 0.65, 0.0, 1.0);
        OCEAN_FALSE_DEPARTURE_MINUS_ONE = BUILDER
                .comment("The chance that, gone, he isn't: he comes back. Minus One...")
                .defineInRange("minusOneFalseDepartureChance", 0.10, 0.0, 1.0);
        OCEAN_FALSE_DEPARTURE_MINUS_ZERO = BUILDER.comment("...Minus Zero.").defineInRange("minusZeroFalseDepartureChance", 0.35, 0.0, 1.0);
        OCEAN_REAPPEAR_MIN = BUILDER
                .comment("How long (seconds) he stays away before he's back (a random time between the two).")
                .defineInRange("minimumReappearanceDelaySeconds", 30, 0, 3600);
        OCEAN_REAPPEAR_MAX = BUILDER.defineInRange("maximumReappearanceDelaySeconds", 120, 0, 3600);
        OCEAN_MAX_FALSE_DEPARTURES = BUILDER
                .comment("At most this many times an encounter.")
                .defineInRange("maximumFalseDepartures", 1, 0, 10);
        BUILDER.pop();

        BUILDER.comment("Villages (villagers, beds and a bell) and registered settlements (/godzilla settlement register): the",
                "sirens and the bell, the villagers taking shelter and the animals running, then him, for minutes, then away",
                "to the sea; afterwards everyone comes back out.").push("settlement_invasions");
        SETTLEMENT_INVASIONS = BUILDER.define("settlementInvasionsEnabled", true);
        SETTLEMENT_MIN_VILLAGERS = BUILDER
                .comment("A village counts with at least this many villagers...")
                .defineInRange("minimumVillagers", 4, 0, 100);
        SETTLEMENT_MIN_BEDS = BUILDER.comment("...this many beds...").defineInRange("minimumBeds", 3, 0, 100);
        SETTLEMENT_REQUIRE_BELL = BUILDER.comment("...and a bell.").define("requireBell", true);
        SETTLEMENT_APPROACH_MIN = BUILDER
                .comment("He comes from at least this far (blocks) off...")
                .defineInRange("minimumApproachDistance", 175, 48, 2000);
        SETTLEMENT_APPROACH_MAX = BUILDER.comment("...at most this far.").defineInRange("maximumApproachDistance", 300, 48, 2000);
        SETTLEMENT_WARNING = BUILDER
                .comment("How long (seconds) the warning (sirens, the bell, footsteps) lasts before he's on his way in.")
                .defineInRange("warningDurationSeconds", 45, 0, 600);
        SETTLEMENT_INVASION_MIN = BUILDER
                .comment("How long (minutes) he stays (a random time between the two).")
                .defineInRange("minimumInvasionMinutes", 5, 1, 120);
        SETTLEMENT_INVASION_MAX = BUILDER.defineInRange("maximumInvasionMinutes", 10, 1, 120);
        SETTLEMENT_COOLDOWN_DAYS = BUILDER
                .comment("A settlement isn't invaded again for this many days.")
                .defineInRange("settlementCooldownDays", 5, 0, 1000);
        SETTLEMENT_MANUAL = BUILDER
                .comment("Settlements registered by hand (/godzilla settlement register; your own builds, a city map) can be invaded.")
                .define("manualSettlementRegistration", true);
        SETTLEMENT_TERRAIN_DAMAGE = BUILDER
                .comment("In a natural invasion, he breaks the settlement's blocks (off: he fights and roars there, but its",
                        "buildings stand). A fight you start yourself, or a command's, is unaffected.")
                .define("naturalSettlementTerrainDamage", false);
        BUILDER.pop();

        BUILDER.comment("The signs of him, near and far: footsteps and rumbling, dust and leaves shaken loose, the water rippling,",
                "animals running, villagers hiding. (How much you see and feel of it: the client settings, accessibility.)")
                .push("environmental_effects");
        ENVIRONMENT_EFFECTS = BUILDER.define("environmentalEffectsEnabled", true);
        ENVIRONMENT_ANIMALS_FLEE = BUILDER.comment("Animals run from him.").define("animalsFlee", true);
        ENVIRONMENT_VILLAGERS_HIDE = BUILDER.comment("Villagers take shelter (as at a rung bell) when he's near.").define("villagersHide", true);
        ENVIRONMENT_RANGE = BUILDER
                .comment("How far (blocks) from him his footsteps, rumbling and shaking reach (less the further off).")
                .defineInRange("environmentalRange", 180, 16, 512);
        BUILDER.pop();

        BUILDER.comment("The air-raid siren (a block): it sounds when Godzilla or Ghidorah comes near on his own, when a",
                "settlement's warning starts, when it's powered by redstone, or when used.").push("air_raid_siren");
        SIREN_DETECTION = BUILDER
                .comment("It sounds with a monster (not one a player plays as) this near (blocks).")
                .defineInRange("detectionRadius", 250, 8, 1024);
        SIREN_AUDIBLE = BUILDER.comment("How far (blocks) it's heard.").defineInRange("audibleRadius", 180, 16, 512);
        SIREN_VOLUME = BUILDER.comment("How loud (1: as recorded).").defineInRange("volume", 1.0, 0.0, 4.0);
        SIREN_LINGER = BUILDER
                .comment("How long (seconds) it keeps sounding once nothing's keeping it on (switched on by hand: this long).")
                .defineInRange("automaticDeactivationSeconds", 30, 5, 3600);
        BUILDER.pop();

        BUILDER.comment("The monster radar's advanced readout (over the hotbar): roughly which way and how far, what it is (if it",
                "can tell), whether it's coming or going, under the water, more than one, where it was last. Off: the plain",
                "radar (green, yellow, red at the radar settings above).").push("advanced_radar");
        RADAR_ADVANCED = BUILDER.define("advancedRadar", true);
        RADAR_MAX_DISTANCE = BUILDER
                .comment("It picks up nothing further than this (blocks).")
                .defineInRange("maximumDetectionDistance", 600, 32, 8192);
        RADAR_ORANGE_DISTANCE = BUILDER
                .comment("Orange (coming closer): one this near, or nearer than yellow and closing in.")
                .defineInRange("orangeDistance", 200, 8, 8192);
        RADAR_ADVANCED_RED_DISTANCE = BUILDER
                .comment("Red (immediate danger) this near. (Yellow: radarYellowDistance; the plain radar's red: radarRedDistance.)")
                .defineInRange("redDistance", 100, 4, 4096);
        RADAR_INTERFERENCE = BUILDER
                .comment("Interference (white): near an atomic blast or deep radiation it loses the signal for a while.")
                .define("signalInterference", true);
        RADAR_CERTAINTY = BUILDER
                .comment("How sure it is (1: exact; less, its direction and distance wander more, deep under water most).")
                .defineInRange("certainty", 0.8, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("For filming: with cinematic mode on, no natural encounter starts by itself (start them, and move them",
                "on, with /godzilla encounter and /godzilla cinematic), and an encounter's stages wait for you.").push("cinematic_controls");
        CINEMATIC_MODE = BUILDER.define("cinematicMode", false);
        CINEMATIC_STAGE_TIME = BUILDER
                .comment("An encounter's timed stages last this many times as long (1: as usual).")
                .defineInRange("stageTimeMultiplier", 1.0, 0.1, 10.0);
        CINEMATIC_SEED = BUILDER
                .comment("A seed for an encounter's random choices, so a scene can be done again the same (0: random every time).")
                .defineInRange("randomSeed", 0L, Long.MIN_VALUE, Long.MAX_VALUE);
        BUILDER.pop();

        BUILDER.comment("Ghidorah's meteor: it falls burning out of the sky, lands half buried in its crater and lies there, a dark",
                "lump of rock, for as long as it takes for someone to come close. Then it wakes: it cracks, glows gold, and he",
                "breaks out, roars, takes off and flies to the nearest village. (King Ghidorah's own entrance is unchanged.)")
                .push("ghidorah_meteor");
        METEOR_ENTRANCE = BUILDER
                .comment("Ghidorah comes as a meteor (off: his 0.1.0 entrance, his meteor breaking open on its own).")
                .define("meteorEntrance", true);
        METEOR_SCALE = BUILDER
                .comment("The meteor's size. At 1 it's about 55 by 51 blocks and 68 high, the smallest that hides him curled up inside",
                        "(48 by 48 by 42 at the least). It's never made smaller than he needs.")
                .defineInRange("meteorScale", 1.0, 0.75, 2.0);
        METEOR_ENTRY_SECONDS = BUILDER
                .comment("How long (seconds) it's seen falling before it lands.")
                .defineInRange("atmosphericEntrySeconds", 12, 5, 60);
        METEOR_ACTIVATION_DISTANCE = BUILDER
                .comment("A player this near (blocks) the meteor's outside wakes him...")
                .defineInRange("activationDistance", 35, 4, 256);
        METEOR_ACTIVATION_DWELL = BUILDER
                .comment("...having stayed that near this long (seconds).")
                .defineInRange("activationDwellSeconds", 2, 0, 60);
        METEOR_SETTLING_SECONDS = BUILDER
                .comment("Nothing wakes him until this long (seconds) after it lands.")
                .defineInRange("settlingSeconds", 15, 0, 600);
        METEOR_CREATIVE_WAKES = BUILDER
                .comment("A player in creative mode wakes him too (spectators never do).")
                .define("creativePlayersActivate", false);
        METEOR_DORMANT_EFFECTS = BUILDER
                .comment("Now and then, while he sleeps: smoke from its cracks, pebbles falling, rumbling inside, a flicker of gold.")
                .define("dormantEffects", true);
        METEOR_REMNANTS = BUILDER
                .comment("How much of the meteor is left standing once he's out (its broken shell, about).")
                .defineInRange("remnantFraction", 0.4, 0.0, 1.0);
        METEOR_BLOCK_BUDGET = BUILDER
                .comment("At most this many of its blocks are placed or broken a tick (lower it if it lags a server).")
                .defineInRange("blocksPerTick", 2500, 100, 50000);
        METEOR_OH_MY_METEORS_ROCK = BUILDER
                .comment("With Oh My Meteors installed, its meteoric rock goes into the meteor's crust (without it, the mod's own).")
                .define("useOhMyMeteorsRock", true);
        METEOR_RADAR_SIGNAL = BUILDER
                .comment("While he sleeps, a monster radar near the meteor now and then picks up something it can't name (purple).")
                .define("dormantRadarSignal", true);
        METEOR_VILLAGE_SEARCH = BUILDER
                .comment("Out of it, he flies to the nearest village or settlement within this many blocks.")
                .defineInRange("villageSearchDistance", 2000, 64, 10000);
        METEOR_CRUISE_MIN = BUILDER
                .comment("He flies there this high (blocks above the ground beneath him: between the two)...")
                .defineInRange("cruiseAltitudeMinimum", 60, 16, 256);
        METEOR_CRUISE_MAX = BUILDER.defineInRange("cruiseAltitudeMaximum", 100, 16, 256);
        METEOR_INVASION_MIN = BUILDER
                .comment("...and stays there this long (minutes, between the two).")
                .defineInRange("invasionMinimumMinutes", 5, 1, 120);
        METEOR_INVASION_MAX = BUILDER.defineInRange("invasionMaximumMinutes", 10, 1, 120);
        METEOR_INVASION_UNTIL_DONE = BUILDER
                .comment("He stays until the village is empty, or he's beaten, however long that takes.")
                .define("invasionUntilAbandoned", false);
        BUILDER.pop();

        BUILDER.comment("The Kawanishi H8K2 \"Emily\", the flying boat. Speeds are in blocks a second. Settings that contradict each other",
                "(a top speed under her takeoff speed, say) are brought into line as she flies.").push("emily");
        EMILY_TAKEOFF_TIME = BUILDER
                .comment("How long (seconds) she runs along the water, full power held from rest, before she lifts off: how fast she",
                        "gains speed is worked out from this and emilyTakeoffSpeed.")
                .defineInRange("emilyTakeoffTimeSeconds", 12.0, 1.0, 120.0);
        EMILY_TAKEOFF_SPEED = BUILDER
                .comment("The speed (blocks a second) she lifts off at.")
                .defineInRange("emilyTakeoffSpeed", 24.0, 5.0, 80.0);
        EMILY_CRUISE_SPEED = BUILDER
                .comment("What she settles to in the air with W let go.")
                .defineInRange("emilyCruiseSpeed", 32.0, 5.0, 100.0);
        EMILY_MAXIMUM_SPEED = BUILDER
                .comment("Her top speed (never less than her takeoff speed).")
                .defineInRange("emilyMaximumSpeed", 48.0, 6.0, 120.0);
        EMILY_MINIMUM_SPEED = BUILDER
                .comment("Slower than this in the air she loses lift, drops her nose and sinks (always under her takeoff speed).")
                .defineInRange("emilyMinimumFlightSpeed", 20.0, 2.0, 79.0);
        EMILY_AIR_ACCELERATION = BUILDER
                .comment("How fast she gains speed in the air at full power (blocks a second, each second).")
                .defineInRange("emilyAirAcceleration", 2.4, 0.1, 20.0);
        EMILY_MAXIMUM_BANK = BUILDER
                .comment("How far she leans into a turn (degrees).")
                .defineInRange("emilyMaximumBankAngle", 24.0, 0.0, 60.0);
        EMILY_MAXIMUM_PITCH = BUILDER
                .comment("How far her nose goes up and down (degrees).")
                .defineInRange("emilyMaximumPitchAngle", 18.0, 1.0, 45.0);
        EMILY_TAKEOFF_RPM = BUILDER
                .comment("Her propellers' speed as she lifts off.")
                .defineInRange("emilyTakeoffRPM", 820.0, 1.0, 3000.0);
        EMILY_MAXIMUM_RPM = BUILDER
                .comment("...flat out.")
                .defineInRange("emilyMaximumRPM", 980.0, 1.0, 3000.0);
        EMILY_IDLE_RPM = BUILDER
                .comment("...and barely moving, her engines running.")
                .defineInRange("emilyIdleRPM", 360.0, 0.0, 3000.0);
        EMILY_PROPELLER_ACCELERATION = BUILDER
                .comment("How fast they speed up at most (rpm, each second).")
                .defineInRange("emilyPropellerAcceleration", 240.0, 1.0, 5000.0);
        EMILY_PROPELLER_DECELERATION = BUILDER
                .comment("...and slow down.")
                .defineInRange("emilyPropellerDeceleration", 140.0, 1.0, 5000.0);
        EMILY_CAPACITY = BUILDER
                .comment("How many she takes: pilot, co-pilot, electronics operator, rear observer.")
                .defineInRange("emilyPassengerCapacity", 4, 1, 4);
        EMILY_HEALTH = BUILDER
                .comment("Her health.")
                .defineInRange("emilyHealth", 200.0, 1.0, 10000.0);
        EMILY_COLLISION_DAMAGE = BUILDER
                .comment("How much running into things hurts her (0: not at all; a crash at cruising speed takes about 65). Taking off",
                        "and landing on water never does.")
                .defineInRange("emilyCollisionDamage", 1.0, 0.0, 10.0);
        BUILDER.pop();

        BUILDER.comment("Fish round a submerged Godzilla: they take fright, die and float up dead, the nearer him the sooner. Which kinds:",
                "the entity tags godzillaminusone:dead_fish_affected and godzillaminusone:dead_fish_immune.").push("dead_fish");
        DEAD_FISH = BUILDER
                .comment("Whether they do. (Off, fish and squid right by him still die at once, as they always have.)")
                .define("enableDeadFishPhenomenon", true);
        DEAD_FISH_RADIUS = BUILDER
                .comment("How far from him (blocks, every way). The nearest quarter of it is death almost at once, the furthest 10 to 20 seconds.")
                .defineInRange("deadFishRadius", 200, 16, 256);
        DEAD_FISH_LIFETIME = BUILDER
                .comment("How long the dead fish float at most (seconds; each its own time, from three fifths of it).")
                .defineInRange("deadFishLifetimeSeconds", 300, 5, 3600);
        MAX_FISH_CORPSES = BUILDER
                .comment("How many at most round one place. Past that, those furthest from any player go.")
                .defineInRange("maximumFloatingFishCorpses", 200, 0, 1000);
        FISH_DISTRESS = BUILDER
                .comment("They thrash about and flee from him first.")
                .define("enableFishDistress", true);
        FISH_BUBBLES = BUILDER
                .comment("A bubble escapes them now and then as they rise.")
                .define("enableFishBubbles", true);
        MODDED_FISH = BUILDER
                .comment("Other mods' fish too (whatever's a fish to Minecraft: any more go in the tag).")
                .define("affectModdedFish", true);
        BUILDER.pop();

        BUILDER.comment("The Shinsei Maru, the wooden minesweeper.").push("shinsei_maru");
        SHINSEI_MARU_WAVES = BUILDER
                .comment("How much she moves with the waves, and everyone standing on her with her: 1 is gentle (up and down a quarter of a block, a degree or two",
                        "of pitch and roll, more in a storm), 0 none, 2 twice as much. (On a server, the same there and for whoever plays on it.)")
                .defineInRange("shinseiMaruWaveMotion", 1.0, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.comment("The IJN Takao, the heavy cruiser. Speeds are in blocks a second.").push("takao");
        TAKAO_HEALTH = BUILDER
                .comment("Her hull's health.")
                .defineInRange("takaoMaximumHealth", 5000.0, 1.0, 1000000.0);
        TAKAO_TURRET_HEALTH = BUILDER
                .comment("Each main turret's own: at none left it stops turning and firing (she's repaired by nothing but a new ship).")
                .defineInRange("takaoTurretHealth", 350.0, 1.0, 100000.0);
        TAKAO_SPEED = BUILDER
                .comment("Her full speed.")
                .defineInRange("takaoMaximumSpeed", 16.0, 1.0, 40.0);
        TAKAO_REVERSE = BUILDER
                .comment("...and full astern.")
                .defineInRange("takaoReverseSpeed", 5.0, 0.5, 20.0);
        TAKAO_ACCELERATION = BUILDER
                .comment("Seconds from rest to full speed.")
                .defineInRange("takaoAccelerationTime", 30.0, 1.0, 300.0);
        TAKAO_STOPPING = BUILDER
                .comment("Seconds from full speed to a stop, her engines stopped and nothing else done.")
                .defineInRange("takaoStoppingTime", 40.0, 1.0, 300.0);
        TAKAO_TURN = BUILDER
                .comment("How fast she turns at full speed, her rudder hard over (degrees a second; less the slower she goes, none at rest).")
                .defineInRange("takaoMaximumTurnRate", 3.5, 0.1, 20.0);
        TAKAO_RUDDER = BUILDER
                .comment("How far her rudder goes over (degrees).")
                .defineInRange("takaoMaximumRudderAngle", 35.0, 5.0, 60.0);
        TAKAO_ROLL = BUILDER
                .comment("How far she leans out of a turn at most (degrees).")
                .defineInRange("takaoMaximumRoll", 3.0, 0.0, 15.0);
        TAKAO_WAVES = BUILDER
                .comment("How much she moves with the waves, at rest too: 1 is gentle (her bow up and down about a block), 0 none, 2 twice as much.",
                        "(On a server, the same there and for whoever plays on it.)")
                .defineInRange("takaoWaveMotion", 1.0, 0.0, 3.0);
        TAKAO_CAPACITY = BUILDER
                .comment("How many she has places for: captain, fire control, five gunners, navigation, four more.")
                .defineInRange("takaoPassengerCapacity", 12, 1, 12);
        TAKAO_TURRET_SPEED = BUILDER
                .comment("How fast her turrets train (degrees a second).")
                .defineInRange("takaoTurretRotationSpeed", 18.0, 1.0, 180.0);
        TAKAO_BARREL_SPEED = BUILDER
                .comment("...and their barrels rise and fall.")
                .defineInRange("takaoBarrelElevationSpeed", 10.0, 1.0, 180.0);
        TAKAO_RELOAD = BUILDER
                .comment("Seconds a turret takes to load again.")
                .defineInRange("takaoReloadTime", 8.0, 0.5, 120.0);
        TAKAO_BROADSIDE_DELAY = BUILDER
                .comment("Seconds between one turret and the next in a broadside.")
                .defineInRange("takaoBroadsideDelay", 0.25, 0.0, 5.0);
        TAKAO_SHELL_SPEED = BUILDER
                .comment("How fast her shells fly (blocks a second).")
                .defineInRange("takaoShellVelocity", 100.0, 20.0, 400.0);
        TAKAO_RANGE = BUILDER
                .comment("How near a Godzilla has to come for her guns to pick him up by themselves (blocks).")
                .defineInRange("takaoTargetingRange", 250.0, 16.0, 512.0);
        TAKAO_TRACK_RANGE = BUILDER
                .comment("...and how far off they give him up (never less than takaoTargetingRange).")
                .defineInRange("takaoMaximumTrackingRange", 300.0, 16.0, 600.0);
        TAKAO_ONE_BODY = BUILDER
                .comment("What a shell takes off Godzilla Minus One, percent of his full health: on his body...")
                .defineInRange("takaoMinusOneBodyDamagePercent", 0.5, 0.0, 100.0);
        TAKAO_ONE_HEAD = BUILDER
                .comment("...his head...")
                .defineInRange("takaoMinusOneHeadDamagePercent", 1.0, 0.0, 100.0);
        TAKAO_ONE_MOUTH = BUILDER
                .comment("...his open mouth.")
                .defineInRange("takaoMinusOneMouthDamagePercent", 1.5, 0.0, 100.0);
        TAKAO_ZERO_BODY = BUILDER
                .comment("And off Godzilla Minus Zero: on his body...")
                .defineInRange("takaoMinusZeroBodyDamagePercent", 0.25, 0.0, 100.0);
        TAKAO_ZERO_HEAD = BUILDER
                .comment("...his head...")
                .defineInRange("takaoMinusZeroHeadDamagePercent", 0.5, 0.0, 100.0);
        TAKAO_ZERO_MOUTH = BUILDER
                .comment("...his open mouth.")
                .defineInRange("takaoMinusZeroMouthDamagePercent", 0.75, 0.0, 100.0);
        TAKAO_UNLIMITED_AMMO = BUILDER
                .comment("Her guns never run out. Off: each barrel takes a Takao Naval Shell (the item) a shot, from whoever fires it, or",
                        "from anyone else in her crew.")
                .define("takaoUnlimitedAmmo", true);
        TAKAO_AUTO_TARGETING = BUILDER
                .comment("Whether her guns can find a Godzilla and fire by themselves (the three automatic targeting modes).")
                .define("takaoAutomaticTargeting", true);
        TAKAO_DEFAULT_MODE = BUILDER
                .comment("What a new ship's guns are set to.")
                .defineEnum("takaoDefaultTargetingMode", com.npjt25.godzillaminusone.entity.TakaoGuns.Mode.HOLD_FIRE);
        TAKAO_RETALIATION = BUILDER
                .comment("A Godzilla her shells hurt comes after her: bites, claws, tail, and his atomic breath.")
                .define("takaoGodzillaRetaliation", true);
        TAKAO_BREATH_KILLS = BUILDER
                .comment("His atomic breath hitting her blows her up, whatever health she has. Off: it takes 1500 off it.")
                .define("takaoAtomicBreathInstantDestruction", true);
        TAKAO_SINKING_TIME = BUILDER
                .comment("Seconds she takes to go down, her health gone.")
                .defineInRange("takaoSinkingDuration", 30.0, 5.0, 300.0);
        TAKAO_ATOMIC_TIME = BUILDER
                .comment("...and hit by atomic breath.")
                .defineInRange("takaoAtomicDestructionDuration", 10.0, 3.0, 120.0);
        TAKAO_BLOCK_DESTRUCTION = BUILDER
                .comment("Whether her shells, and her own explosion as she's destroyed, break blocks (mobGriefing as well).")
                .define("takaoBlockDestruction", false);
        BUILDER.pop();

        BUILDER.comment("Godzilla Minus Zero chasing the Emily as she takes off. With one near enough and her parked on the sea with a player",
                "aboard, he lies in wait on the sea floor behind her, unseen (radars still find him), and comes after her the moment",
                "her pilot opens the throttle. The times are seconds from then, each after the one before it (any that aren't are",
                "moved along till they are); how fast he swims is worked out from them and from how she flies, so that he's on her tail",
                "the whole way and a clean takeoff just gets away. Once she's up he goes on after her, across the sea, till there's land",
                "in his way. Nothing here touches him, or her, outside a chase.").push("emily_chase");
        EMILY_CHASE_ENABLE = BUILDER
                .comment("Whether he does.")
                .define("enableEmilyChase", true);
        EMILY_CHASE_REQUIRES_RADAR = BUILDER
                .comment("Only a Godzilla Minus Zero a radar at the plane would find (within radar.maximumDistance blocks). Off: any that's",
                        "loaded in the same world.")
                .define("emilyChaseRequiresRadarRange", true);
        EMILY_CHASE_START_GAP = BUILDER
                .comment("How far behind her tail his snout is as he lies in wait (blocks). Where that's land, or too shallow, he waits further off.")
                .defineInRange("emilyChaseStartGap", 12.0, 2.0, 60.0);
        EMILY_CHASE_FOLLOW_GAP = BUILDER
                .comment("How far behind her tail his snout is as he swims after her (blocks), in the chase and after it.")
                .defineInRange("emilyChaseFollowGap", 8.0, 4.0, 40.0);
        EMILY_CHASE_GOES_ON = BUILDER
                .comment("Once she's away he goes on after her, wherever she flies, till there's land in his way (then he's himself again, and",
                        "still after her) or King Ghidorah's about. Off: he goes under, and leaves her be.")
                .define("emilyChaseGoesOn", true);
        EMILY_CHASE_GOES_ON_THROTTLE = BUILDER
                .comment("...as fast as she flies at this share of full throttle, at most (0.67: her cruise control's highest setting).")
                .defineInRange("emilyChaseGoesOnThrottle", 0.67, 0.1, 1.5);
        EMILY_CHASE_TAKEOFF = BUILDER
                .comment("How long her takeoff run is with him after her, full power held (outside a chase: emily.emilyTakeoffTimeSeconds).")
                .defineInRange("emilyChaseTakeoffSeconds", 26.0, 5.0, 120.0);
        EMILY_CHASE_REVEAL = BUILDER
                .comment("His dorsal fins start to come up out of the water.")
                .defineInRange("emilyChaseDorsalRevealSeconds", 4.0, 0.5, 120.0);
        EMILY_CHASE_BREACH = BUILDER
                .comment("He breaks the surface.")
                .defineInRange("emilyChaseBreachSeconds", 6.0, 1.0, 120.0);
        EMILY_CHASE_DIVE = BUILDER
                .comment("He throws himself forward.")
                .defineInRange("emilyChaseForwardDiveSeconds", 8.0, 1.5, 120.0);
        EMILY_CHASE_ACCELERATION = BUILDER
                .comment("Down and swimming, he gathers speed...")
                .defineInRange("emilyChaseAccelerationSeconds", 10.0, 2.0, 120.0);
        EMILY_CHASE_TOP_SPEED = BUILDER
                .comment("...and has all of it: he keeps it to the end.")
                .defineInRange("emilyChaseMaximumSpeedSeconds", 13.0, 2.5, 120.0);
        EMILY_CHASE_BITE_PREPARE = BUILDER
                .comment("His head comes up for the bite (sooner, if he's caught up with her sooner).")
                .defineInRange("emilyChaseBitePrepareSeconds", 29.0, 3.0, 180.0);
        EMILY_CHASE_BITE = BUILDER
                .comment("His jaws snap shut.")
                .defineInRange("emilyChaseBiteSeconds", 30.75, 3.5, 180.0);
        EMILY_CHASE_RECOVERY = BUILDER
                .comment("Having missed, he falls back.")
                .defineInRange("emilyChaseRecoverySeconds", 31.25, 4.0, 180.0);
        EMILY_CHASE_DURATION = BUILDER
                .comment("It's over: he goes down, and is himself again.")
                .defineInRange("emilyChaseDurationSeconds", 33.15, 5.0, 200.0);
        EMILY_CHASE_CLEARANCE = BUILDER
                .comment("How near a clean takeoff comes to his teeth (blocks): how steeply she's able to climb out is worked out from this.")
                .defineInRange("emilyChaseNearMissClearance", 2.0, 0.5, 12.0);
        EMILY_CHASE_SPEED = BUILDER
                .comment("How fast he swims, times what's worked out: more than 1 and even a clean takeoff is likely caught.")
                .defineInRange("emilyChaseSpeedMultiplier", 1.0, 0.25, 3.0);
        EMILY_CHASE_WATER = BUILDER
                .comment("The water he throws up (each player's own copy of this setting).")
                .define("emilyChaseWaterEffects", true);
        EMILY_CHASE_WATER_DENSITY = BUILDER
                .comment("How much of it (each player's own; Minecraft's Particles setting thins it out as well).")
                .defineInRange("emilyChaseWaterEffectDensity", 1.0, 0.0, 3.0);
        EMILY_CHASE_SHAKE = BUILDER
                .comment("Everyone near feels him breach, land and bite. Nobody's camera is ever moved or held otherwise.")
                .define("emilyChaseCameraShake", true);
        EMILY_CHASE_DESTROYS = BUILDER
                .comment("Caught, she's destroyed. Off: left on the water with her engines out and a tenth of her health.")
                .define("emilyChaseAircraftDestruction", true);
        EMILY_CHASE_LETHAL = BUILDER
                .comment("...and everyone aboard killed. Off: they're thrown clear, badly hurt.")
                .define("emilyChaseLethalPassengers", false);
        EMILY_CHASE_COOLDOWN = BUILDER
                .comment("How long the same Godzilla leaves Emilys alone after one (seconds).")
                .defineInRange("emilyChaseCooldownSeconds", 300.0, 0.0, 7200.0);
        BUILDER.pop();

        BUILDER.comment("The battle of Godzilla Minus One and the Takao. A player shoots a naval mine off in his mouth out at sea; once his jaw has",
                "grown back, the Takao comes to their rescue: about a minute and a half, all of it as it goes on around whoever's there. Distances",
                "in blocks, speeds in blocks a second, times in seconds. Nothing here touches either of them outside it.").push("takao_encounter");
        ENCOUNTER_ENABLE = BUILDER
                .comment("Whether it happens (/godzilla takao start works all the same).")
                .define("enableTakaoEncounter", true);
        ENCOUNTER_ONCE = BUILDER
                .comment("Only once for each Godzilla Minus One, till /godzilla takao reset. Off: every time.")
                .define("triggerOncePerGodzilla", true);
        ENCOUNTER_ADOPT = BUILDER
                .comment("Whether it may take an undamaged Takao with nobody aboard, if one's floating where the battle has her come from, rather than",
                        "bring its own (she's lost in it). One with a player aboard is never taken.")
                .define("useNearbyEmptyTakao", false);
        ENCOUNTER_DISTANCE = BUILDER
                .comment("How far off she comes from, at least: from his side, as he faces whoever he's after, never from behind him. (At the speed",
                        "below she has some 300 blocks to come.)")
                .defineInRange("takaoSpawnDistance", 180.0, 120.0, 400.0);
        ENCOUNTER_APPROACH = BUILDER
                .comment("How fast she comes.")
                .defineInRange("takaoApproachSpeed", 12.0, 2.0, 16.0);
        ENCOUNTER_PURSUIT = BUILDER
                .comment("How fast he swims to her, deep under the water (how long that takes him is worked out from it)...")
                .defineInRange("godzillaUnderwaterPursuitSpeed", 20.0, 8.0, 40.0);
        ENCOUNTER_BREACH = BUILDER
                .comment("...and at the last, coming up at her.")
                .defineInRange("godzillaBreachSpeed", 25.0, 8.0, 50.0);
        ENCOUNTER_ROLL = BUILDER
                .comment("How far his weight on her leans her over, at most (degrees).")
                .defineInRange("takaoMaximumRoll", 25.0, 0.0, 30.0);
        ENCOUNTER_BOARDING_ROAR = BUILDER
                .comment("How long he roars, his hands on her, before his fist goes through her.")
                .defineInRange("boardingRoarDuration", 4.0, 1.0, 10.0);
        ENCOUNTER_WAIT = BUILDER
                .comment("Shot off her at point-blank range, how long he's out of sight under the water, nothing to be seen of him, before he",
                        "charges his breath.")
                .defineInRange("underwaterWaitDuration", 6.0, 0.0, 30.0);
        ENCOUNTER_FINAL_ROAR = BUILDER
                .comment("How long his last roar is, burnt black, up out of the smoke.")
                .defineInRange("finalRoarDuration", 8.0, 2.0, 15.0);
        ENCOUNTER_GLOW = BUILDER
                .comment("How far round him the sea glows blue as he charges his breath under her.")
                .defineInRange("underwaterGlowRadius", 45.0, 10.0, 80.0);
        ENCOUNTER_EXPLOSION = BUILDER
                .comment("How far across from her middle the fireball that ends her reaches.")
                .defineInRange("explosionVisualRadius", 60.0, 20.0, 90.0);
        ENCOUNTER_TERRAIN = BUILDER
                .comment("Whether that explosion breaks blocks (mobGriefing as well).")
                .define("explosionTerrainDamage", false);
        ENCOUNTER_HURTS = BUILDER
                .comment("Whether it hurts players and everything else near it.")
                .define("explosionPlayerDamage", true);
        ENCOUNTER_DAMAGE_RADIUS = BUILDER
                .comment("...how near.")
                .defineInRange("explosionDamageRadius", 45.0, 0.0, 120.0);
        ENCOUNTER_KNOCKBACK = BUILDER
                .comment("How hard its shockwave throws whoever's near (0: not at all).")
                .defineInRange("explosionKnockback", 1.0, 0.0, 5.0);
        ENCOUNTER_PROTECT_BOAT = BUILDER
                .comment("The Shinsei Maru, and whoever's aboard her, come to no harm from the battle.")
                .define("protectEncounterShinseiMaru", true);
        ENCOUNTER_DEBRIS = BUILDER
                .comment("How many pieces of her are thrown up as she explodes, burning or not (each player's own copy of this setting).")
                .defineInRange("explosionDebrisPieces", 280, 0, 800);
        ENCOUNTER_SHAKE = BUILDER
                .comment("Whether it shakes the view of whoever's near. Nobody's camera is ever moved or held otherwise.")
                .define("enableCameraShake", true);
        ENCOUNTER_SHAKE_MULTIPLIER = BUILDER
                .comment("...how much (each player's own).")
                .defineInRange("cameraShakeMultiplier", 1.0, 0.0, 3.0);
        ENCOUNTER_PARTICLES = BUILDER
                .comment("How much water, smoke and fire there is (each player's own; Minecraft's Particles setting thins it out as well).")
                .defineInRange("particleDensity", 1.0, 0.1, 2.0);
        ENCOUNTER_ROAR_RANGE = BUILDER
                .comment("How far off his last roar is heard.")
                .defineInRange("finalRoarAudibleRange", 500.0, 64.0, 1000.0);
        ENCOUNTER_WRECK_TIME = BUILDER
                .comment("How long what's left of her burns on the water before it's gone.")
                .defineInRange("wreckageLifetime", 120.0, 10.0, 600.0);
        ENCOUNTER_COOLDOWN = BUILDER
                .comment("How long he keeps away afterwards, out at sea and after nobody, his burns healing.")
                .defineInRange("godzillaRetreatCooldown", 120.0, 0.0, 3600.0);
        BUILDER.pop();

        BUILDER.comment("Godzilla Minus Zero and King Ghidorah meeting for the first time (42.4 seconds): they stare each other down and roar, Godzilla",
                "charges up from the tip of his tail, King Ghidorah takes off and dodges his breath, and it goes off up in the clouds.").push("first_contact");
        FIRST_CONTACT = BUILDER
                .comment("Whether it happens, once to each pair of them (/godzilla firstcontact start works all the same). Off: they roar, and he breathes at him, as before.")
                .define("enabled", true);
        FIRST_CONTACT_RANGE = BUILDER
                .comment("How near they have to be to notice each other (blocks).")
                .defineInRange("detection_range", 256.0, 64.0, 400.0);
        FIRST_CONTACT_SEPARATION = BUILDER
                .comment("How far apart they stand for it (blocks): already between 95 and 160 on good ground, King Ghidorah stays where he is; else he flies there first.")
                .defineInRange("preferred_separation", 125.0, 100.0, 150.0);
        FIRST_CONTACT_PARTICLES = BUILDER
                .comment("Its vapour, dust, smoke and embers.")
                .define("cinematic_particles", true);
        FIRST_CONTACT_SHAKE = BUILDER
                .comment("The camera shaking with it.")
                .define("cinematic_screen_shake", true);
        FIRST_CONTACT_EXPLOSION = BUILDER
                .comment("The explosion up in the sky at the end of it (it harms nobody and nothing).")
                .define("atmospheric_explosion", true);
        FIRST_CONTACT_CLOUDS = BUILDER
                .comment("His beam opening the storm's clouds, if there's a storm over them.")
                .define("storm_cloud_penetration", true);
        FIRST_CONTACT_DESTRUCTION = BUILDER
                .comment("Whether King Ghidorah's landing leaves a crater.")
                .define("cinematic_terrain_destruction", false);
        BUILDER.pop();

        BUILDER.comment("King Ghidorah finishing Godzilla Minus Zero off at the end of their first round (26.65 seconds): from behind, two of his heads holding",
                "him, two gravity beams point blank. Then Godzilla lies there his minute, as ever he's brought down, and gets up.").push("king_ghidorah_round_one");
        ROUND_ONE = BUILDER
                .comment("Whether it happens (/godzilla roundone start works all the same). Off: he's brought down like any other time.")
                .define("enabled", true);
        ROUND_ONE_HEALTH = BUILDER
                .comment("The share of his health he's to be down to for it.")
                .defineInRange("activation_health_percentage", 0.10, 0.02, 0.5);
        ROUND_ONE_PARTICLES = BUILDER
                .comment("Its dust, smoke, embers and sparks.")
                .define("cinematic_particles", true);
        ROUND_ONE_SHAKE = BUILDER
                .comment("The camera shaking with it.")
                .define("cinematic_screen_shake", true);
        ROUND_ONE_DESTRUCTION = BUILDER
                .comment("Whether what's built where they go, and where he falls, goes (godzillaBreaksBlocks and the mobGriefing rule allowing).")
                .define("cinematic_terrain_destruction", true);
        ROUND_ONE_ONCE = BUILDER
                .comment("Only once to each pair of them.")
                .define("play_once_per_pair", true);
        BUILDER.pop();

        BUILDER.comment("King Ghidorah's storm: his entrance out of it, and his journeys from village to village inside it (0.2.0). All of these",
                "are the server's (or the world's, playing alone); how it looks and sounds to you is in the client settings.")
                .push("king_ghidorah_storm");
        COPPER_PYRAMID = BUILDER
                .comment("A pyramid of copper blocks, built as a beacon's is (five or more wide at the bottom), with a lightning rod on top,",
                        "calls King Ghidorah down out of his storm: the one there is, from wherever he is, or a new one if there's none.")
                .define("enableCopperPyramidSummoning", true);
        COPPER_PYRAMID_DELAY = BUILDER
                .comment("How long after it's finished his storm begins to gather over it (seconds).")
                .defineInRange("copperPyramidDelay", 20, 0, 600);
        COPPER_PYRAMID_DISTANCE = BUILDER
                .comment("How far from it he lands (blocks).")
                .defineInRange("copperPyramidDistance", 70, 24, 200);
        STORM_ENTRANCE = BUILDER
                .comment("Spawned (his egg, /summon, a script), King Ghidorah comes down out of a storm that gathers over whoever spawned him:",
                        "25 seconds of cloud, 7 of waiting, his descent, a heavy landing, a roar with lightning, and he fights. Off: he rises out",
                        "of the ground, as he did before. (Turned into from Ghidorah, he gets up from its corpse either way.)")
                .define("enableKingGhidorahStormEntrance", true);
        STORM_PERSISTENT = BUILDER
                .comment("The storm stays over him after his entrance, goes where he goes, and only clears once he's gone. Off: the entrance is",
                        "the same, then the storm fades away over stormFadeOutSeconds and doesn't come back, and he flies in plain sight from",
                        "village to village. Changed while he's alive it takes hold at once, either way. (Comes before enableVillageStormTravel.)")
                .define("enablePersistentKingGhidorahStorm", true);
        STORM_VILLAGE_TRAVEL = BUILDER
                .comment("With his storm staying, he goes from village to village hidden inside it. Off: he flies there in plain sight under it.")
                .define("enableVillageStormTravel", true);
        STORM_VILLAGE_DESTRUCTION = BUILDER
                .comment("With nobody to fight, King Ghidorah looks for the nearest village and destroys it, then the next. Off: he wanders. (One",
                        "who rose from Ghidorah also needs kingGhidorahDestroysNearestVillage. What he breaks: as anywhere, with mobGriefing and",
                        "godzillaBreaksBlocks.)")
                .define("enableVillageDestruction", true);
        STORM_AFTER_RISING = BUILDER
                .comment("One who rose from Ghidorah gets a storm too once he's up (enablePersistentKingGhidorahStorm), gathering over him without",
                        "the entrance. Off: he has none.")
                .define("stormAfterGhidorahTransformation", true);
        KING_GHIDORAH_MAX_FLIGHT = BUILDER
                .comment("How high King Ghidorah may fly, in blocks above the ground under him (evened out over hills and valleys): all of him, his",
                        "heads and raised wings too. His storm's underside is at this height, so raising it raises the clouds.")
                .defineInRange("kingGhidorahMaxFlightHeight", 150, 100, 400);
        STORM_HEIGHT_FLIES = BUILDER
                .comment("The storm's underside is at kingGhidorahMaxFlightHeight. Off: at stormBaseHeight.")
                .define("stormHeightUsesMaxFlightHeight", true);
        STORM_BASE_HEIGHT = BUILDER
                .comment("...only with stormHeightUsesMaxFlightHeight off: how high its underside is above the ground.")
                .defineInRange("stormBaseHeight", 150, 60, 400);
        STORM_RADIUS = BUILDER
                .comment("How far the storm reaches from its middle (blocks). It's this big from the moment it starts to show.")
                .defineInRange("stormRadius", 300.0, 100.0, 400.0);
        STORM_THICKNESS = BUILDER
                .comment("How thick it is, from its underside to its top (blocks). Under 45 he sticks out of it as he travels.")
                .defineInRange("stormThickness", 50.0, 20.0, 120.0);
        STORM_LAYERS = BUILDER
                .comment("How many layers of cloud it has.")
                .defineInRange("stormLayerCount", 3, 1, 3);
        STORM_OPACITY = BUILDER
                .comment("How solid it gets.")
                .defineInRange("stormMaximumOpacity", 1.0, 0.1, 1.0);
        STORM_FORMATION = BUILDER
                .comment("How long it takes to fade in (all of it at once; it never grows).")
                .defineInRange("stormFadeInSeconds", 25.0, 1.0, 120.0);
        STORM_HOLD = BUILDER
                .comment("How long it then hangs there, at his entrance, before he comes down through it.")
                .defineInRange("stormHoldSeconds", 7.0, 0.0, 120.0);
        STORM_DISSIPATION = BUILDER
                .comment("How long it takes to fade away.")
                .defineInRange("stormFadeOutSeconds", 25.0, 1.0, 120.0);
        STORM_FOLLOWS = BUILDER
                .comment("It goes where he goes. Off: it stays where it gathered (but for his journeys inside it).")
                .define("stormFollowsKingGhidorah", true);
        STORM_SPIN_LOWER = BUILDER
                .comment("How fast its lowest layer turns (radians a second; under 0: the other way).")
                .defineInRange("stormLowerLayerRotationSpeed", 0.034, -0.5, 0.5);
        STORM_SPIN_MIDDLE = BUILDER
                .comment("...its middle layer.")
                .defineInRange("stormMiddleLayerRotationSpeed", -0.024, -0.5, 0.5);
        STORM_SPIN_UPPER = BUILDER
                .comment("...its top layer.")
                .defineInRange("stormUpperLayerRotationSpeed", 0.016, -0.5, 0.5);
        STORM_TRAVEL_SPEED = BUILDER
                .comment("How fast it travels to a village with him inside (blocks a second).")
                .defineInRange("stormTravelSpeed", 25.0, 5.0, 80.0);
        STORM_ACCELERATION = BUILDER
                .comment("How long it takes to get up to that (less on a short trip).")
                .defineInRange("stormAccelerationSeconds", 4.0, 0.5, 30.0);
        STORM_DECELERATION = BUILDER
                .comment("...and to slow down to a stop over the village.")
                .defineInRange("stormDecelerationSeconds", 4.0, 0.5, 30.0);
        STORM_SMOOTH_MOVES = BUILDER
                .comment("Following him about, it drifts after him, slowly catching up. Off: it's always right over him.")
                .define("stormSmoothMovement", true);
        STORM_SMOOTH_HEIGHT = BUILDER
                .comment("It rises and sinks gently as the ground under it does. Off: at once.")
                .define("stormSmoothAltitude", true);
        STORM_DESCENT = BUILDER
                .comment("His entrance: how long he takes to come down, from the clouds to the ground.")
                .defineInRange("entranceDescentSeconds", 8.0, 4.0, 30.0);
        STORM_RECOVERY = BUILDER
                .comment("...to get up from his landing.")
                .defineInRange("landingRecoverySeconds", 3.0, 1.0, 15.0);
        STORM_ROAR = BUILDER
                .comment("...and to roar.")
                .defineInRange("entranceRoarSeconds", 5.0, 3.0, 15.0);
        STORM_LANDS_FROM = BUILDER
                .comment("How near whoever spawned him he lands, at the nearest (blocks).")
                .defineInRange("minimumLandingDistance", 40.0, 15.0, 200.0);
        STORM_LANDS_TO = BUILDER
                .comment("...and at the furthest.")
                .defineInRange("maximumLandingDistance", 70.0, 20.0, 250.0);
        STORM_LIGHTNING = BUILDER
                .comment("Lightning strikes from the storm at random while it's over him.")
                .define("enableStormLightning", true);
        STORM_LIGHTNING_MIN = BUILDER
                .comment("The shortest time from one lot of lightning to the next.")
                .defineInRange("lightningMinIntervalSeconds", 3.0, 0.5, 600.0);
        STORM_LIGHTNING_MAX = BUILDER
                .comment("...and the longest. A new time between the two is drawn after each.")
                .defineInRange("lightningMaxIntervalSeconds", 20.0, 0.5, 600.0);
        STORM_STRIKES = BUILDER
                .comment("How many bolts strike each time.")
                .defineInRange("lightningStrikesPerEvent", 2, 1, 6);
        STORM_LIGHTNING_RADIUS = BUILDER
                .comment("How far from the storm's middle they strike, at the furthest (blocks).")
                .defineInRange("lightningRadius", 200.0, 20.0, 400.0);
        STORM_LIGHTNING_CLEAR = BUILDER
                .comment("...and how near King Ghidorah, at the nearest. (They never hurt him.)")
                .defineInRange("lightningMinimumDistance", 15.0, 0.0, 100.0);
        STORM_LIGHTNING_APART = BUILDER
                .comment("How far apart the bolts of one lot are, at the least.")
                .defineInRange("lightningMinimumSeparation", 10.0, 0.0, 100.0);
        STORM_LIGHTNING_HURTS = BUILDER
                .comment("The bolts hurt whatever they strike, as any lightning does.")
                .define("lightningDamageEnabled", true);
        STORM_LIGHTNING_FIRE = BUILDER
                .comment("The bolts set fire to what they strike (doFireTick as well).")
                .define("lightningCreatesFire", false);
        STORM_ROAR_LIGHTNING = BUILDER
                .comment("Lightning strikes round him as he roars at the end of his entrance, twice behind, twice beside and twice about him.")
                .define("enableEntranceLightning", true);
        LANDING_DUST = BUILDER
                .comment("His landing: how far the dust is thrown up (blocks).")
                .defineInRange("landingDustRadius", 35.0, 0.0, 80.0);
        LANDING_SHOCKWAVE = BUILDER
                .comment("...how far its shockwave runs out over the ground.")
                .defineInRange("landingShockwaveRadius", 60.0, 0.0, 150.0);
        LANDING_KNOCKBACK = BUILDER
                .comment("...how near it throws you off your feet, and hurts.")
                .defineInRange("landingKnockbackRadius", 30.0, 0.0, 100.0);
        LANDING_SHAKE = BUILDER
                .comment("...how far off your view shakes.")
                .defineInRange("landingCameraShakeRadius", 100.0, 0.0, 300.0);
        LANDING_BREAKS = BUILDER
                .comment("...whether he leaves a crater in the ground where he comes down (mobGriefing and godzillaBreaksBlocks as well).")
                .define("landingCrater", true);
        LANDING_BREAKS_RADIUS = BUILDER
                .comment("...and how far round (blocks); it's a bit over a quarter of that deep.")
                .defineInRange("landingCraterRadius", 14.0, 1.0, 32.0);
        KING_GHIDORAH_VILLAGE_SEARCH = BUILDER
                .comment("How far off King Ghidorah looks for a village (blocks).")
                .defineInRange("villageSearchRadius", 2000, 64, 10000);
        STORM_ASCENT = BUILDER
                .comment("Leaving for a village in his storm: how long he takes to turn, crouch, take off and climb into the clouds.")
                .defineInRange("stormAscentSeconds", 13.0, 6.0, 40.0);
        VILLAGE_WARNING = BUILDER
                .comment("How long the storm hangs over the village, dark and flashing, before he comes down on it.")
                .defineInRange("villageArrivalWarningSeconds", 5.0, 0.0, 60.0);
        VILLAGE_DESCENT = BUILDER
                .comment("...how long he takes to come down.")
                .defineInRange("villageDescentSeconds", 8.0, 4.0, 30.0);
        VILLAGE_RECOVERY = BUILDER
                .comment("...to get up from his landing.")
                .defineInRange("villageLandingRecoverySeconds", 3.0, 1.0, 15.0);
        VILLAGE_ROAR = BUILDER
                .comment("...and to roar.")
                .defineInRange("villageArrivalRoarSeconds", 5.0, 3.0, 15.0);
        STORM_CLEARANCE = BUILDER
                .comment("How far below the clouds the top of him stays as he flies and fights (blocks).")
                .defineInRange("combatFlightCloudClearance", 10.0, 0.0, 60.0);
        STORM_TRAVEL_IN_COMBAT = BUILDER
                .comment("He may leave for a village in his storm while he has something to fight.")
                .define("allowStormTravelDuringCombat", false);
        STORM_TRAVEL_CANCELS = BUILDER
                .comment("Hurt, or Godzilla near, on his way, he comes down out of the clouds and fights.")
                .define("cancelVillageTravelOnCombat", true);
        STORM_REMEMBERS = BUILDER
                .comment("He doesn't go back to a village he's destroyed.")
                .define("rememberDestroyedVillages", true);
        VILLAGE_DELAY_MIN = BUILDER
                .comment("Done with a village, how long he waits before he leaves for the next, at the least.")
                .defineInRange("villageDepartureDelayMinSeconds", 10.0, 0.0, 600.0);
        VILLAGE_DELAY_MAX = BUILDER
                .comment("...and at the most.")
                .defineInRange("villageDepartureDelayMaxSeconds", 20.0, 0.0, 600.0);
        VILLAGE_MAX_SECONDS = BUILDER
                .comment("He's done with a village once his beams have been at it and it has no villagers left; or after this long, whatever's left of it.")
                .defineInRange("villageAttackMaxSeconds", 600, 30, 7200);
        VILLAGE_AERIAL_PASSES = BUILDER
                .comment("Destroying a village he takes to the air over it now and then: he circles it, and sweeps in over it this many",
                        "times, his golden beams raking it, before he comes down and goes on on foot. 0: he doesn't.")
                .defineInRange("villageAerialPasses", 2, 0, 8);
        BUILDER.pop();

        BUILDER.comment("The Odo Island Monster").push("odo_island_monster");
        ODO_ADVANCED = BUILDER
                .comment("He thinks before he acts: something moves and he stops and stares; he goes to look, slowly; he gives up on whoever he",
                        "can't get at; whoever gets out of his sight he looks for where he last saw them. Off: he goes straight for them.")
                .define("enableOdoAdvancedBehavior", true);
        ODO_STEALTH = BUILDER
                .comment("He has to see you to know where you are: less far in the dark, crouched, off to one side of him or behind something. Off:",
                        "anyone within 32 blocks with nothing in between.")
                .define("enableOdoStealthDetection", true);
        ODO_SOUND = BUILDER
                .comment("He hears: footsteps (not crouched ones), doors, chests, blocks broken and placed, splashes, engines, guns, explosions.")
                .define("enableOdoSoundDetection", true);
        ODO_STALKING = BUILDER
                .comment("He sometimes creeps up on someone who hasn't seen him before he goes for them.")
                .define("enableOdoStalking", true);
        ODO_MANNERISMS = BUILDER
                .comment("What he does with nothing to do: looks about, sniffs the ground, tilts his head, blinks, twitches his tail...")
                .define("enableOdoIdleMannerisms", true);
        ODO_PROCEDURAL = BUILDER
                .comment("His head, neck, body and tail each move a little after the last, over his animations.")
                .define("enableOdoProceduralMovement", true);
        ODO_MOMENTUM = BUILDER
                .comment("He takes a moment to get up to speed, to stop and to come round.")
                .define("enableOdoMovementMomentum", true);
        ODO_LIGHT_REACTION = BUILDER
                .comment("A searchlight finds him: he whips round to it, rears up roaring, then drops his head and charges it. Off: he strides at it as he roars.")
                .define("enableOdoSearchlightReaction", true);
        ODO_ENVIRONMENT = BUILDER
                .comment("Dust, leaves and splashes at his feet, the ground shaking near them; villagers run indoors from him.")
                .define("enableOdoEnvironmentalEffects", true);
        ODO_HITS = BUILDER
                .comment("His bite hurts who his jaws really shut on, his stomp who his foot really comes down on. Off: anyone near enough to them.")
                .define("enableOdoImprovedHitRegistration", true);
        ODO_OVERSHOOT = BUILDER
                .comment("At a full run he can't always pull up for a player on foot who gets out of his way: he goes on past.")
                .define("enableOdoPlayerOvershoot", true);
        ODO_GRAB = BUILDER
                .comment("Now and then he snatches someone up in his jaws, shakes them and throws them (nobody bigger than a player or a villager).")
                .define("enableOdoGrabAndThrow", true);
        ODO_SEARCH_MIN = BUILDER
                .comment("Whoever he was after out of his sight, how long he looks for them, at the least.")
                .defineInRange("odoSearchDurationMinSeconds", 15, 1, 300);
        ODO_SEARCH_MAX = BUILDER
                .comment("...and at the most (longer in a frenzy: till that's over).")
                .defineInRange("odoSearchDurationMaxSeconds", 30, 1, 600);
        ODO_STALK_MIN = BUILDER
                .comment("How long he creeps up on someone before he goes for them, at the least.")
                .defineInRange("odoStalkingDurationMinSeconds", 3, 1, 60);
        ODO_STALK_MAX = BUILDER
                .comment("...and at the most.")
                .defineInRange("odoStalkingDurationMaxSeconds", 12, 1, 120);
        ODO_BITE_PADDING = BUILDER
                .comment("How near his teeth (blocks) whoever he's biting at is bitten; half a block for anyone else.")
                .defineInRange("odoBiteHitboxPadding", 2.25, 0.0, 6.0);
        ODO_STOMP_RADIUS = BUILDER
                .comment("How far from his foot his stomp hurts (blocks): all of it within 2.5, half further out.")
                .defineInRange("odoStompDamageRadius", 4.0, 0.5, 12.0);
        ODO_STOMP_PUSH = BUILDER
                .comment("...and how far it still knocks back.")
                .defineInRange("odoStompKnockbackRadius", 6.0, 0.5, 16.0);
        ODO_ACCURACY = BUILDER
                .comment("How often he judges a player on foot, on the move, right (never wrong twice running; never wrong about anyone else).")
                .defineInRange("odoPlayerTargetAccuracy", 0.90, 0.0, 1.0);
        ODO_GRAB_CHANCE = BUILDER
                .comment("How many of his bites are a grab instead, where he can.")
                .defineInRange("odoGrabChance", 0.10, 0.0, 1.0);
        ODO_GRAB_COOLDOWN = BUILDER
                .comment("...and how long till the next one.")
                .defineInRange("odoGrabCooldownSeconds", 30, 0, 3600);
        ODO_GRAB_THROW = BUILDER
                .comment("...and how far he throws them (blocks, about).")
                .defineInRange("odoGrabThrowDistance", 9.0, 0.0, 32.0);
        ODO_ACCELERATION = BUILDER
                .comment("How long he takes to get up to a full run.")
                .defineInRange("odoMovementAccelerationSeconds", 1.0, 0.1, 5.0);
        ODO_DECELERATION = BUILDER
                .comment("...and to stop from one (half as long again in a frenzy).")
                .defineInRange("odoMovementDecelerationSeconds", 0.8, 0.1, 5.0);
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    /**
     * A file written before some defaults changed (settingsVersion says which): what's still at its old default goes to the
     * new one, what the player set stays. Once.
     */
    public static void renew() {
        if (SETTINGS_VERSION.get() < 1) {
            renew(G_RECOIL, 1.0, 1.1);
            renew(G_CENTER_H_DEVIATION, 20.0, 15.0);
            renew(G_CENTER_V_DOWN, 20.0, 15.0);
            renew(G_CENTER_V_UP, 45.0, 30.0);
            renew(G_SIDE_V_UP, 55.0, 60.0);
            SETTINGS_VERSION.set(1);
        }
    }

    private static void renew(ForgeConfigSpec.DoubleValue setting, double old, double now) {
        if (setting.get() == old) {
            setting.set(now);
        }
    }

    private Config() {
    }
}
