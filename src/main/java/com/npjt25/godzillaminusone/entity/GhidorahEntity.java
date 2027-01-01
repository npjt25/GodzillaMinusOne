package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Ghidorah: the one-headed wyvern, a boss (tools/make_wyvern.py builds its model, texture and animations). It stands
 * on its hind legs and its folded wings, nearly as tall as Godzilla Minus One is drawn (43.6 blocks to the top of its head; he is 45.5), and flies.
 * <ul>
 *   <li><b>Its meteor</b>: the first Ghidorah spawned in a world comes down out of the sky inside a meteor (once a
 *   world: GhidorahEncounter remembers): 4 s falling at a slant, white-hot, trailing fire; 2 s struck and embedded, a
 *   ring of dust, a thud and a crack of light; 5 s breaking out (its claw through the front, a slab pulled away, its
 *   head, its throat, a foot, dragging itself free, its tail last); 3 s standing, wings thrown open, roaring with
 *   lightning in its jaws; then it takes off. It's held where it struck all the while, and can't be hurt.</li>
 *   <li><b>Flying</b>: takeoff, circling and banking round what it's after, attack passes (lightning from the air), and
 *   coming down again of its own accord to fight on the ground. How fast: Boss Flight Speed (the config's
 *   bossFlightSpeedPercent, read every tick).</li>
 *   <li><b>Its attacks</b>, each with its windup and cooldown: lightning from its mouth (a ray from its mouth the way
 *   its head is aimed, to the first thing or block it meets: an explosion there, breaking blocks as mobGriefing
 *   allows, the beam drawn to it); its bite (where its jaws close, as they close: ahead of it, never round its tail);
 *   its stomp (round its right foot as it comes down: knocked flying, debris thrown up).</li>
 *   <li><b>Half its health</b>: the blow that takes it to half stops there (exactly half), and while it's down arrows
 *   and guns can't hurt it (all projectiles, this mod's Torrid and machine guns, and other mods' bullets and shots: by
 *   damage type and by what hit it), though blows and the Lightning Rod Spear still can. Forced down out of the air
 *   (if it's up), it's pinned to the ground struggling for 800 ticks from when it hits it (hits meanwhile don't start
 *   them again), then gets up with a sixth of its health back (half and a sixth: more if it was above half), and takes
 *   off; once it's up, everything hurts it again, and half its health brings it down again.</li>
 *   <li><b>Its end</b>: brought down (half its health or below), the Lightning Rod Spear (LightningRodSpearEntity) executes it. However it dies, it
 *   collapses where it is and its corpse lies there, held, while lightning strikes it 5 to 10 times (how many, and
 *   when, chosen as it dies: the first moments after, the last a minute after), thunder and a flash over its wings and
 *   neck each time; at the last, the corpse is gone and King Ghidorah stands there (the config's ghidorahResurrectsAs:
 *   exactly one, ever, from a corpse; if that isn't an entity in the game, the corpse waits, and says so).</li>
 * </ul>
 * Everything is the server's: its phase, timers, the strikes' schedule and its immunity are saved with it, and its
 * phase and when it began are sent to the client (the game's time, so they agree).
 */
public class GhidorahEntity extends Monster implements GeoEntity {
    // ------------------------------------------------------------------ its size (tools/make_wyvern.py measures it)
    /** How much its model is drawn up (0.1.0: 97.3 units to the top of its head, 45.5 blocks; 0.2.0's shorter neck
     *  brings its head to 93.2 units, 43.6 blocks, its body, footprint and wingspan the same). */
    public static final float RENDER_SCALE = 7.4808F;
    /** Blocks per model unit. */
    public static final double UNIT = RENDER_SCALE / 16.0;
    /** Where its mouth is (left, up, ahead of it: blocks) as it fires its lightning, standing and flying. */
    public static final Vec3 MOUTH_STANDING = new Vec3(0.0, 32.90, 26.31);
    public static final Vec3 MOUTH_FLYING = new Vec3(0.0, 19.37, 35.98);
    /** Where its jaws close in its bite, and how far round that it bites. */
    public static final Vec3 JAW_BITE = new Vec3(0.0, 0.92, 33.06);
    public static final double BITE_RADIUS = 3.75;
    /** Where its right foot comes down in its stomp, and how far round it the stomp reaches. */
    public static final Vec3 STOMP_FOOT = new Vec3(-4.41, 1.23, -9.82);
    public static final double STOMP_RADIUS = 10.0;
    /** ...and pushes back what it doesn't hurt (blocks), as its bigger dust ring reaches. */
    public static final double STOMP_PUSH = 12.0;
    private static final double STOMP_DUST = 25.0;
    /** The meteor's fall (model units from where it strikes: from behind it and high up), and how deep it's sunk. */
    public static final Vec3 METEOR_FROM = new Vec3(0.0, 320.0, 214.0);
    public static final double METEOR_SUNK = -12.0;

    // ------------------------------------------------------------------ its timings (ticks: its clips')
    // (Its lightning, bite and stomp land at their moment in the clip, at 20 ticks a second: each move cuts in at once,
    // no blend before it, so that is when the jaws close or the foot comes down on screen.)
    public static final int ENTRANCE_TICKS = 280;
    public static final int ENTRANCE_IMPACT = 80;
    public static final int ENTRANCE_BREAKOUT = 120;
    public static final int ENTRANCE_REVEAL = 220;
    /** The lightning flickering in its jaws as it roars at the end of its entrance. */
    public static final int ENTRANCE_FLICKER_FROM = 244;
    public static final int ENTRANCE_FLICKER_TO = 268;
    public static final int TAKEOFF_TICKS = 40;
    /** (when its feet leave the ground) */
    public static final int TAKEOFF_LIFT = 14;
    public static final int LAND_TICKS = 36;
    public static final int LIGHTNING_TICKS = 44;
    public static final int LIGHTNING_FIRE_TICK = 15;
    public static final int LIGHTNING_FIRE_TICKS = 18;
    public static final int BITE_TICKS = 33;
    /** Its jaws shut (the end of its lunge): it bites from the tick before to the tick after. */
    public static final int BITE_TICK = 17;
    /** It's settled where it'll bite a player on foot, and doesn't turn after them any more. */
    public static final int BITE_COMMIT = 12;
    /** Its lightning at a player on foot is aimed this long before it fires. */
    public static final int LIGHTNING_COMMIT = 5;
    public static final int THREAT_TICKS = 32;
    /** Getting its balance back after an attack that hit nothing (ticks). */
    private static final int MISSED_TICKS = 12;
    /** Its bite in the air (animation.ghidorah.fly_bite), its jaws shut at AIR_BITE_TICK. */
    public static final int AIR_BITE_TICKS = 34;
    public static final int AIR_BITE_TICK = 19;
    public static final int STOMP_TICKS = 34;
    public static final int STOMP_TICK = 20;
    public static final int ROAR_TICKS = 64;
    public static final int STRUGGLE_TICKS = 800;
    public static final int RECOVER_TICKS = 52;
    /** What it gets back as it gets up from its struggle: a sixth of its health. */
    public static final float RECOVER_HEAL = 1.0F / 6.0F;
    /** Its resurrection ritual: the last strike, this long (ticks) after it dies; the first within these. */
    public static final int RITUAL_TICKS = 1200;
    /**
     * Its ritual's strikes when it turns into King Ghidorah through it (ghidorahTransformation): each on a stage of his
     * growth (tools/make_transformation.py's STRIKES): its collapse, as it begins, as it stirs, as it's grown over, as
     * his body comes through its hide, as each new neck pushes out, as its tail splits, as his spikes and wings come,
     * and the last as he stands there whole.
     */
    public static final int[] TRANSFORMATION_STRIKES;
    /**
     * Turning into King Ghidorah, first it lies still: down (its collapse, 3 s), then this long as it fell, nothing
     * stirring; then it begins, with a strike. (In the transformation's own time, its clip's, it's held at HELD_AT
     * meanwhile and goes on from STIRS_AT, its corpse lying just the same at both.)
     */
    public static final int LIE_STILL_TICKS = 200;
    public static final int TRANSFORMATION_BEGINS = 60 + LIE_STILL_TICKS;
    private static final int HELD_AT = 80;
    private static final int STIRS_AT = 200;
    /** All of it, from its death to King Ghidorah standing there (ticks). */
    public static final int TRANSFORMATION_TICKS = TRANSFORMATION_BEGINS + RITUAL_TICKS - STIRS_AT;

    static {
        int[] at = {30, 200, 280, 400, 560, 596, 760, 860, 960, RITUAL_TICKS};
        TRANSFORMATION_STRIKES = Arrays.stream(at).map(GhidorahEntity::ritualTickOf).toArray();
    }

    /** How far into its transformation's own time (its clip: ticks, to RITUAL_TICKS) it is, {@code ticks} after it died. */
    public static float transformationTime(float ticks) {
        return ticks < TRANSFORMATION_BEGINS ? Math.min(ticks, HELD_AT) : STIRS_AT + ticks - TRANSFORMATION_BEGINS;
    }

    /** When (ticks after it died) its transformation's own time comes to {@code time} (ticks). */
    public static int ritualTickOf(int time) {
        return time <= HELD_AT ? time : TRANSFORMATION_BEGINS + Math.max(0, time - STIRS_AT);
    }

    private static final int FIRST_STRIKE_MIN = 20;
    private static final int FIRST_STRIKE_MAX = 50;
    private static final int RESURRECT_RETRY = 100;

    /**
     * Its lightning breath recharging after each, on the ground or in the air: at least 15 s, to 20 s (no lightning
     * meanwhile, an attack pass a fly-by).
     */
    public static final int LIGHTNING_RECHARGE = 15 * 20;
    private static final int LIGHTNING_RECHARGE_SPREAD = 5 * 20;
    /**
     * How far to one side of a player a lightning aimed to miss them strikes the ground (blocks): close, but clear of its
     * blast (LIGHTNING_POWER's reach, 8 blocks).
     */
    public static final double LIGHTNING_MISS_MIN = 8.0;
    public static final double LIGHTNING_MISS_MAX = 12.0;
    /** How much of its lightning at anyone in an aircraft strikes it; the rest goes by beside it. */
    public static final double LIGHTNING_AT_AIRCRAFT = 0.35;
    /**
     * After what it's after on foot, while that's on the ground and no further than this (blocks); further off (or up in
     * the air), it flies after it, gets in front of it and comes down there.
     */
    public static final double GROUND_CHASE_RANGE = 90.0;
    /** Coming down ahead of what it's after: this far in front of it (blocks), facing it, with a stomp. */
    public static final double LAND_AHEAD = 8.0;
    /** Its landing stomp: hurts what's this close to where it comes down, and pushes back what's this close (blocks). */
    public static final double LANDING_STOMP_HURT = 4.0;
    public static final double LANDING_STOMP_PUSH = 11.0;
    private static final int BITE_COOLDOWN = 50;
    private static final int STOMP_COOLDOWN = 90;
    private static final int ROAR_COOLDOWN = 900;
    private static final int THREAT_COOLDOWN = 500;
    private static final int RETREAT_COOLDOWN = 600;
    private static final int PASS_COOLDOWN_MIN = 140;
    private static final int PASS_COOLDOWN_MAX = 240;

    /** Its flight (blocks a tick, at Boss Flight Speed 100%), its walk, its circle round what it's after. */
    public static final double FLY_SPEED = 1.3;
    public static final double WALK_SPEED = 0.26;
    private static final double CIRCLE_RADIUS = 75.0;
    private static final double CIRCLE_HEIGHT = 55.0;
    private static final float TURN_RATE = 3.5F;
    /** How fast it turns on its feet, at most (degrees a tick). */
    private static final float GROUND_TURN = 2.6F;
    /** How long it takes up to its full speed flying, and down from it (ticks). */
    private static final double FLY_GATHER = 80.0;
    private static final double FLY_SLOW = 45.0;
    /** How far to either side it turns its head, on its neck (degrees). */
    private static final float GAZE_MOST = 55.0F;
    /** Damage of its attacks. */
    private static final float LIGHTNING_DAMAGE = 40.0F;
    private static final float LIGHTNING_POWER = 4.0F;
    private static final float BITE_DAMAGE = 60.0F;
    static final float STOMP_DAMAGE = 45.0F;

    // ------------------------------------------------------------------ what it's doing
    /**
     * Its phases. BREAKOUT: breaking out of its meteor (GhidorahMeteor: the meteor's real rock round it, torn away by
     * the meteor as it moves), tools/make_wyvern.py's meteor_breakout, BREAKOUT_TICKS long; then its roar, then up.
     */
    public enum Phase { ENTRANCE, GROUND, TAKEOFF, AIR, APPROACH, LANDING, DESCENT, STRUGGLE, RECOVER, DEAD, BREAKOUT }

    /** Its breakout from its meteor (GhidorahMeteor's FRACTURE_END to EMERGED, then standing revealed till this). */
    public static final int BREAKOUT_TICKS = 190;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_LIGHTNING = 1;
    public static final int ACTION_BITE = 2;
    public static final int ACTION_STOMP = 3;
    public static final int ACTION_ROAR = 4;
    /** Its wings half opened, its jaws snapped at whoever's there. */
    public static final int ACTION_THREAT = 5;
    /** Its bite at an aircraft, flying. */
    public static final int ACTION_AIR_BITE = 6;

    /** What it's about: how it carries itself, and how it goes after what it's after. */
    public enum Mood { CALM, INVESTIGATING, STALKING, HUNTING, AGITATED, INJURED }

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE_START = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_START = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> DATA_BEAM_END = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.VECTOR3);
    /** Whether there was anything there for its lightning to strike. */
    private static final EntityDataAccessor<Boolean> DATA_BEAM_STRUCK = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_IMMUNE = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FLASH = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TRANSFORMING = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    /** (the game time its ritual began at: where the transformation is, for every client, joining when it may) */
    private static final EntityDataAccessor<Integer> DATA_RITUAL_START = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_GLIDE = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    /** Walking (the server's say: what its walk animation goes by, so it doesn't flicker between walking and standing). */
    private static final EntityDataAccessor<Integer> DATA_MOOD = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_WALKING = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    /** Where the server has its feet in their stride (ticks of its walk clip), every few ticks: the client's keep to it. */
    private static final EntityDataAccessor<Float> DATA_STRIDE_AT = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.FLOAT);
    /** What it's at, hunting an aircraft (GhidorahHunt.Maneuver). */
    private static final EntityDataAccessor<Integer> DATA_MANEUVER = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.ghidorah.idle");
    private static final String WALK_CLIP = "animation.ghidorah.walk";
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(WALK_CLIP);
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.ghidorah.roar").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation TAKEOFF = RawAnimation.begin().thenPlay("animation.ghidorah.takeoff").thenLoop("animation.ghidorah.fly_flap");
    /** Its flight clips (FlightRhythm picks among them as it flies). */
    private static final java.util.EnumMap<FlightRhythm.Clip, RawAnimation> FLIGHT = new java.util.EnumMap<>(FlightRhythm.Clip.class);

    static {
        for (FlightRhythm.Clip c : FlightRhythm.Clip.values()) {
            FLIGHT.put(c, RawAnimation.begin().thenLoop("animation.ghidorah." + c.clip));
        }
    }

    private static final RawAnimation LAND = RawAnimation.begin().thenPlay("animation.ghidorah.land").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation LIGHTNING = RawAnimation.begin().thenPlay("animation.ghidorah.lightning").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation FLY_LIGHTNING = RawAnimation.begin().thenPlay("animation.ghidorah.fly_lightning").thenLoop("animation.ghidorah.fly_flap");
    private static final RawAnimation FLY_BITE = RawAnimation.begin().thenPlay("animation.ghidorah.fly_bite").thenLoop("animation.ghidorah.fly_flap");
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("animation.ghidorah.bite").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation STOMP = RawAnimation.begin().thenPlay("animation.ghidorah.stomp").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation DESCENT = RawAnimation.begin().thenLoop("animation.ghidorah.descent");
    private static final RawAnimation STRUGGLE = RawAnimation.begin().thenLoop("animation.ghidorah.struggle");
    private static final RawAnimation STRUGGLE_WINGS = RawAnimation.begin().thenLoop("animation.ghidorah.struggle_wings");
    private static final RawAnimation STRUGGLE_SNAP = RawAnimation.begin().thenLoop("animation.ghidorah.struggle_snap");
    private static final RawAnimation STRUGGLE_GATHER = RawAnimation.begin().thenLoop("animation.ghidorah.struggle_gather");
    private static final RawAnimation STRUGGLE_RISE = RawAnimation.begin().thenPlayAndHold("animation.ghidorah.struggle_rise");
    private static final RawAnimation STRUGGLE_SPREAD = RawAnimation.begin().thenPlayAndHold("animation.ghidorah.struggle_spread");
    private static final RawAnimation THREAT = RawAnimation.begin().thenPlay("animation.ghidorah.threat").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation RECOVER = RawAnimation.begin().thenPlay("animation.ghidorah.recover").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("animation.ghidorah.collapse").thenLoop("animation.ghidorah.corpse");
    private static final RawAnimation ENTRANCE = RawAnimation.begin().thenPlay("animation.ghidorah.entrance").thenLoop("animation.ghidorah.idle");
    private static final String BREAKOUT_CLIP = "animation.ghidorah.meteor_breakout";
    private static final RawAnimation BREAKOUT = RawAnimation.begin().thenPlay(BREAKOUT_CLIP).thenLoop("animation.ghidorah.idle");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.translatable("entity.godzillaminusone.ghidorah"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    // ---- server state (saved)
    private Phase phase = Phase.GROUND;
    private int phaseTicks;
    private int action = ACTION_NONE;
    private int actionTicks;
    /**
     * Half its health stops the next blow that crosses it (armed again only once it's above half). (True from the
     * start: set after the game's constructor has set its health.)
     */
    private boolean armed = true;
    private boolean immune;
    private int lightningCooldown = 60;
    private int biteCooldown;
    private int stompCooldown;
    private int roarCooldown = 200;
    private int passCooldown = PASS_COOLDOWN_MIN;
    private int stayTicks;
    /** Where it's got to in each set of its sounds (each taken in turn: inTurn), and in its walk (for its steps). */
    private int idleTurns;
    private int flightIdleTurns;
    private int struggleTurns;
    private int stepTurns;
    private double walkClock;
    private float walkedYaw;
    /** Its feet and the rest of its body, on what they meet; and its hunting of aircraft. */
    private final GhidorahBody body = new GhidorahBody(this);
    private final GhidorahHunt hunt = new GhidorahHunt(this);
    /** How it's drawn this tick (place()). */
    @Nullable
    private ModelPoses.Pose pose;
    private int posedAt = -1;
    /** The fastest it's been sinking lately (blocks a tick): how hard it comes down. */
    private double sunk;
    /** Brought down, still sliding on. */
    private Vec3 slide = Vec3.ZERO;
    /** What of what's built it last broke through, coming down (ticks since). */
    private int crashedThrough;
    /** Its lightning at an aircraft: the way it's drawn, and whether it's struck it. */
    @Nullable
    private Vec3 ray;
    private boolean rayStruck;
    /** Aircraft its jaws have been on before. */
    private final java.util.Set<UUID> mauled = new java.util.HashSet<>();
    /** Getting by what's stopping it: how far it was from what it's after when it was stopped; round it, this side, this long; on past what's under it. */
    private double stuckAt;
    private boolean held;
    private double detourSide = 1.0;
    private int detour;
    private int overTicks;
    private int walkOn;
    private int stayFor = 400;
    private boolean passing;
    /** The player who last hurt it: whom it's after, above all, while they're about (saved). */
    @Nullable
    private UUID focus;
    /** Coming down ahead of what it's after (its landing spot kept in front of it as it comes). */
    private boolean landingAhead;
    /** Ticks it goes on walking (its walk animation) after it last moved: no flicker between walking and standing. */
    private int walkHold;
    @Nullable
    private Vec3 home;
    @Nullable
    private Vec3 landAt;
    /** Where it struck, in its entrance (it's held there). */
    @Nullable
    private Vec3 anchor;
    private boolean wantsEntrance;
    /** Its meteor (GhidorahMeteor), if it came in one; where it's flying to (a village) and how high over the ground. */
    @Nullable
    private UUID meteorId;
    @Nullable
    private Vec3 destination;
    private double cruise = 80.0;
    /** Out of its meteor: its roar, then up (and away). */
    private boolean roarThenFly;
    /** (Game tests and the harness: it decides nothing for itself, only does what it's told and what's forced on it.) */
    private boolean scripted;
    // its ritual
    private int[] strikes = new int[0];
    private int strikesDone;
    private int ritualTicks;
    private boolean ritualChunkForced;
    private boolean resurrected;
    /** Its ritual is its turning into King Ghidorah (decided as it dies: ghidorahTransformation, and he's what rises). */
    private boolean transforming;
    @Nullable
    private String pendingReported;
    // ---- not saved
    @Nullable
    private DamageSource incoming;
    private int targetScan;
    /** How fast it's going on its feet (a share of its walk; back, below 0) and flying (of its flight speed), and turning (degrees a tick). */
    private double stride;
    private double pace;
    private float turning;
    private double rising;
    /** Which way it's looking, from the way its body faces (degrees: right, down). */
    private float gazeYaw;
    private float gazePitch;
    private Mood mood = Mood.CALM;
    private int moodTicks;
    private int threatCooldown;
    private int retreatCooldown;
    /** Getting its balance back (ticks left): it neither turns nor walks nor attacks. */
    private int recovering;
    /** Its last attack at a player on foot was one it misjudged: its next isn't. */
    private boolean misjudgedLast;
    /** Where the attack it's at is going, once it's settled; how far beside it a misjudged one goes. */
    @Nullable
    private Vec3 aim;
    @Nullable
    private Vec3 misjudged;
    private final java.util.Set<Entity> bitten = new java.util.HashSet<>();
    /** What it's after, where it last was, and how it's been going since (blocks a tick). */
    @Nullable
    private LivingEntity tracked;
    private Vec3 trackedAt = Vec3.ZERO;
    private Vec3 trackedGoing = Vec3.ZERO;
    /** Whom it's had its first good look at. */
    @Nullable
    private UUID studied;
    /** Something it heard, which it's looking at or going to look at. */
    @Nullable
    private Vec3 heard;
    /** Circling before it comes down on what it's after (ticks left); keeping low on its way there; going on past it. */
    private int orbit;
    private boolean low;
    private boolean overshooting;
    /** (client: the phase and action its animation was last started for) */
    private int animStamp = Integer.MIN_VALUE;
    /** (client side) The move its clip was last reset for. */
    private int animAction = ACTION_NONE;
    /** (Client side) how its wings go flying: a few beats, a long glide, banking, climbing... (tools/make_wyvern.py's clips) */
    private final FlightRhythm rhythm = new FlightRhythm(FLAP_TICKS, FLIGHT_TRANSITION, getUUID().getLeastSignificantBits());
    /** One wingbeat flying on (ticks: tools/make_wyvern.py's FLY_LEN), and how long one flight clip blends into the next. */
    public static final int FLAP_TICKS = 60;
    public static final int FLIGHT_TRANSITION = 10;
    /** On the ground (not flying), how long its clips blend into each other. */
    private static final int GROUND_TRANSITION = 4;
    /** How low over the ground it comes down braking as it lands (blocks). */
    private static final double BRAKE_HEIGHT = 22.0;
    /** Where its mouth is drawn (the renderer: the bone's position, relative to it), for its beam. */
    public Vec3 drawnMouth = Vec3.ZERO;
    /** ...and how it stood then: which way it faced, and how far into what it was doing (ticks). (The harness.) */
    public float drawnYaw;
    public float drawnAge;

    public GhidorahEntity(EntityType<? extends GhidorahEntity> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.noCulling = true;
        setMaxUpStep(6.0F);
        setPersistenceRequired();
        // (where it looks is its own doing, on its long neck: tickGaze)
        this.lookControl = new net.minecraft.world.entity.ai.control.LookControl(this) {
            @Override
            public void tick() {
            }
        };
    }

    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override
            public void clientTick() {
                GhidorahEntity.this.yBodyRot = getYRot();
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 200.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 10.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, Phase.GROUND.ordinal());
        this.entityData.define(DATA_PHASE_START, 0);
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_ACTION_START, 0);
        this.entityData.define(DATA_ROLL, 0.0F);
        this.entityData.define(DATA_PITCH, 0.0F);
        this.entityData.define(DATA_BEAM_END, new Vector3f());
        this.entityData.define(DATA_BEAM_STRUCK, false);
        this.entityData.define(DATA_IMMUNE, false);
        this.entityData.define(DATA_FLASH, Integer.MIN_VALUE / 2);
        this.entityData.define(DATA_TRANSFORMING, false);
        this.entityData.define(DATA_RITUAL_START, 0);
        this.entityData.define(DATA_GLIDE, false);
        this.entityData.define(DATA_WALKING, false);
        this.entityData.define(DATA_STRIDE_AT, 0.0F);
        this.entityData.define(DATA_MANEUVER, 0);
        this.entityData.define(DATA_MOOD, Mood.CALM.ordinal());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        // spawned (its egg, /summon, a spawner): the world's first comes down in its meteor
        this.wantsEntrance = true;
        applyMaxHealth();
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    private void applyMaxHealth() {
        double max = Config.WYVERN_MAX_HEALTH.get();
        if (getAttributeBaseValue(Attributes.MAX_HEALTH) != max) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
            setHealth((float) max);
        }
        this.armed = true;
    }

    // ------------------------------------------------------------------ what the client sees

    public Phase getPhase() {
        return Phase.values()[Mth.clamp(this.entityData.get(DATA_PHASE), 0, Phase.values().length - 1)];
    }

    /** Ticks since its phase began (the game's time: the same on server and client). */
    public int phaseAge(float partialTick) {
        return (int) (level().getGameTime() - this.entityData.get(DATA_PHASE_START));
    }

    public int getAction() {
        return this.entityData.get(DATA_ACTION);
    }

    public int actionAge() {
        return (int) (level().getGameTime() - this.entityData.get(DATA_ACTION_START));
    }

    /** In its meteor: coming down in it (its 0.1.0 entrance) or breaking out of it (BREAKOUT). Nothing hurts it. */
    public boolean inEntrance() {
        Phase p = getPhase();
        return p == Phase.ENTRANCE || p == Phase.BREAKOUT;
    }

    /** (Server) its phase in its meteor. */
    private boolean inMeteor() {
        return this.phase == Phase.ENTRANCE || this.phase == Phase.BREAKOUT;
    }

    /** Ticks (and the part of one) since its phase began, the game's clock: the same on server and client. */
    public double phaseClock(double partialTick) {
        return level().getGameTime() - this.entityData.get(DATA_PHASE_START) + partialTick;
    }

    public boolean isAirborne() {
        Phase p = getPhase();
        return p == Phase.AIR || p == Phase.APPROACH || p == Phase.DESCENT || p == Phase.TAKEOFF && phaseAge(0) >= TAKEOFF_LIFT;
    }

    /** Its lightning blazing from its mouth now. */
    public boolean isFiring() {
        int age = actionAge();
        return getAction() == ACTION_LIGHTNING && age >= LIGHTNING_FIRE_TICK && age < LIGHTNING_FIRE_TICK + LIGHTNING_FIRE_TICKS;
    }

    /** Where its lightning struck, as it was sent out. */
    public BeamPath.Strike getBeamStrike() {
        return new BeamPath.Strike(getBeamEnd(), this.entityData.get(DATA_BEAM_STRUCK));
    }

    public Vec3 getBeamEnd() {
        return new Vec3(this.entityData.get(DATA_BEAM_END));
    }

    /** Its bank (degrees, its right wing down) and pitch (nose down), for the renderer. */
    public float getRoll() {
        return this.entityData.get(DATA_ROLL);
    }

    public float getFlightPitch() {
        return this.entityData.get(DATA_PITCH);
    }

    /** Arrows and guns can't hurt it now (while it's down: from when it's brought down to half till it's up again). */
    public boolean isImmuneToShots() {
        return this.entityData.get(DATA_IMMUNE);
    }

    /** Ticks since lightning last struck its corpse (its flash: the renderer). */
    public int flashAge() {
        return (int) (level().getGameTime() - this.entityData.get(DATA_FLASH));
    }

    // ------------------------------------------------------------------ phases

    private void setPhase(Phase phase) {
        this.phase = phase;
        this.phaseTicks = 0;
        this.entityData.set(DATA_PHASE, phase.ordinal());
        this.entityData.set(DATA_PHASE_START, (int) level().getGameTime());
        setAction(ACTION_NONE);
        boolean flying = phase == Phase.AIR || phase == Phase.APPROACH || phase == Phase.TAKEOFF || phase == Phase.ENTRANCE
                || phase == Phase.BREAKOUT;
        setNoGravity(flying);
        this.noPhysics = flying && phase != Phase.TAKEOFF || phase == Phase.DESCENT;      // (falling: through what it breaks, down to the land)
        if (phase != Phase.AIR && phase != Phase.TAKEOFF) {
            this.hunt.end();
        }
        this.stuckTicks = 0;
        this.detour = 0;
        this.walkOn = 0;
        if (!flying) {
            this.entityData.set(DATA_ROLL, 0.0F);
            this.entityData.set(DATA_PITCH, 0.0F);
        }
        this.stayTicks = 0;
        this.hung = 0;
        this.stride = 0.0;
        if (!flying || phase == Phase.TAKEOFF) {
            this.turning = 0.0F;
            this.pace = 0.3;
            this.rising = 0.0;
        }
    }

    private void setAction(int action) {
        this.action = action;
        this.actionTicks = 0;
        this.ray = null;
        this.rayStruck = false;
        this.aim = null;
        this.misjudged = null;
        this.bitten.clear();
        this.entityData.set(DATA_ACTION, action);
        this.entityData.set(DATA_ACTION_START, (int) level().getGameTime());
    }

    /** Its phase now (server). */
    public Phase phase() {
        return this.phase;
    }

    /** Ticks into its phase (server). */
    public int phaseTicks() {
        return this.phaseTicks;
    }

    // ---- for game tests and the harness

    public void setScripted(boolean scripted) {
        this.scripted = scripted;
    }

    /** Skip its meteor (it's spawned as if the world had seen it already). */
    public void skipEntrance() {
        this.wantsEntrance = false;
        if (this.phase == Phase.ENTRANCE) {
            setPhase(Phase.GROUND);
        }
    }

    public void startEntrance() {
        this.wantsEntrance = false;
        this.anchor = position();
        setPhase(Phase.ENTRANCE);
    }

    // ---- its meteor (GhidorahMeteor)

    /** A new one, for a meteor (as if spawned, but not to come in a meteor of its own). */
    public void prepareForMeteor() {
        this.wantsEntrance = false;
        applyMaxHealth();
    }

    /** Curled up in its meteor's hollow, where it is now: it breaks out (BREAKOUT), roars, and takes off. */
    public void startBreakout(UUID meteor) {
        this.wantsEntrance = false;
        this.meteorId = meteor;
        this.anchor = position();
        this.roarThenFly = true;
        setTarget(null);
        setPhase(Phase.BREAKOUT);
    }

    /** (Commands) its breakout as far as {@code ticks} in (BREAKOUT_TICKS or more: over, and roaring). */
    public void skipBreakoutTo(int ticks) {
        if (this.phase != Phase.BREAKOUT) {
            return;
        }
        this.phaseTicks = Math.max(this.phaseTicks, ticks);
        this.entityData.set(DATA_PHASE_START, (int) (level().getGameTime() - this.phaseTicks));
        if (this.phaseTicks >= BREAKOUT_TICKS) {
            endBreakout();
        }
    }

    /** (Commands) up into the air now, whatever it's doing on the ground. */
    public void takeOffNow() {
        if (this.phase == Phase.BREAKOUT) {
            endBreakout();
        }
        this.roarThenFly = false;
        if (this.phase == Phase.GROUND) {
            setAction(ACTION_NONE);
            setPhase(Phase.TAKEOFF);
        }
    }

    @Nullable
    public UUID meteorId() {
        return this.meteorId;
    }

    /** Where it's flying to (a village), or null. */
    @Nullable
    public Vec3 destination() {
        return this.destination;
    }

    /**
     * Off to {@code to}, flying {@code cruise} blocks over the ground on the way (up over hills and mountains): nothing
     * but a player who's hurt it turns it aside, and it doesn't come down till it's there (GhidorahMeteor's village).
     */
    public void flyTo(Vec3 to, double cruise) {
        this.destination = to;
        this.cruise = cruise;
        this.home = to;
        if (getTarget() != null && (this.focus == null || !getTarget().getUUID().equals(this.focus))) {
            setTarget(null);
        }
    }

    /** Put back in the world in the air, on its way to {@code to} (GhidorahMeteor: carried there in its record). */
    public void resumeFlight(Vec3 to, double cruise) {
        this.wantsEntrance = false;
        this.anchor = null;
        setPhase(Phase.AIR);
        this.pace = 1.0;
        flyTo(to, cruise);
        this.stayFor = 600;
    }

    /** It's at its village: it stays round it (its home), hunting what's there, as it does anywhere. */
    public void arriveAt(Vec3 village) {
        this.destination = null;
        this.home = village;
        this.stayTicks = 0;
        this.stayFor = 400 + this.random.nextInt(300);
    }

    /** Left to itself again (its village done with): as any Ghidorah, about wherever it is. */
    public void freeRoam() {
        this.destination = null;
        this.home = position();
    }

    private void endBreakout() {
        this.anchor = null;
        setPhase(Phase.GROUND);
        setNoGravity(false);
        this.noPhysics = false;
        if (this.roarThenFly && !startRoar()) {
            this.roarThenFly = false;
            takeOff();
        }
    }

    public void takeOff() {
        if (this.phase == Phase.GROUND) {
            setPhase(Phase.TAKEOFF);
        }
    }

    /** Up in the air at once (game tests): flying, circling where it is. */
    public void startFlying() {
        setPhase(Phase.AIR);
        this.pace = 1.0;
        this.home = position();
    }

    public void land() {
        if (this.phase == Phase.AIR) {
            this.landAt = null;
            setPhase(Phase.APPROACH);
        }
    }

    public boolean startBite() {
        return startGroundAction(ACTION_BITE);
    }

    public boolean startStomp() {
        return startGroundAction(ACTION_STOMP);
    }

    public boolean startRoar() {
        return startGroundAction(ACTION_ROAR);
    }

    public boolean startThreat() {
        return startGroundAction(ACTION_THREAT);
    }

    /**
     * Its lightning, at whatever it's after (or straight ahead), on the ground or in the air, whether or not it's
     * recharged (its own attacks wait for it: lightningReady); its recharge starts again from now.
     */
    public boolean startLightning() {
        if (this.action != ACTION_NONE || this.phase != Phase.GROUND && this.phase != Phase.AIR) {
            return false;
        }
        setAction(ACTION_LIGHTNING);
        this.lightningCooldown = LIGHTNING_RECHARGE + this.random.nextInt(LIGHTNING_RECHARGE_SPREAD + 1);
        sound(ModSounds.GHIDORAH_LIGHTNING_FIRE.get(), mouth(), 15.0F, 1.0F);
        return true;
    }

    /** Whether it can see {@code e}, however far off (through what's loaded). */
    boolean sees(Entity e) {
        Vec3 from = position().add(local(new Vec3(0.0, isAirborne() ? MOUTH_FLYING.y : MOUTH_STANDING.y + 4.0, 0.0)));
        Vec3 to = e.getBoundingBox().getCenter().subtract(from);
        return level() instanceof ServerLevel level && BeamPath.cast(level, this, from, to.normalize(), to.length()).getType() == HitResult.Type.MISS;
    }

    /** Its bite at the aircraft it's after, in the air. */
    boolean startAirBite() {
        if (this.phase != Phase.AIR || this.action != ACTION_NONE) {
            return false;
        }
        setAction(ACTION_AIR_BITE);
        return true;
    }

    /**
     * Getting nowhere on the ground, this long after it was stopped (ticks): what's small at its feet is pushed out of
     * its way; it steps round to one side; what can be broken there is; it flies over it; it tries the other way.
     */
    private static final int STUCK_SHOVE = 10;
    private static final int STUCK_ROUND = 20;
    private static final int STUCK_BREAK = 30;
    private static final int STUCK_FLY = 50;
    private static final int STUCK_REROUTE = 80;
    /** This long over a mob that neither its bite nor its stomp has got, it walks on over it, and comes back. */
    private static final int OVER_IT_TICKS = 100;
    private static final int WALK_ON_TICKS = 70;
    private int stuckTicks;

    /** Small enough to be trodden on, and not a player's nor a vehicle: what's by its feet (or King Ghidorah's) is stamped on, whoever it's after. */
    static boolean treadsOn(Entity e) {
        return e instanceof Mob && canClear(e) && !AntiGravityFieldEntity.isVehicle(e) && !(e instanceof NavalMineEntity)
                && e.getVehicle() == null && e.getBbHeight() < 8.0F;
    }

    private static boolean canClear(Entity e) {
        if (!e.isAlive() || e.isInvulnerable() || e instanceof GodzillaEntity || e instanceof KingGhidorahEntity || e instanceof GhidorahEntity) {
            return false;
        }
        // (other mods' tanks and the like needn't be creatures: anything solid enough to be aimed at that isn't on a wall)
        return e instanceof Mob || AntiGravityFieldEntity.isVehicle(e) || !(e instanceof LivingEntity) && e.isPickable()
                && !(e instanceof net.minecraft.world.entity.decoration.HangingEntity)
                && !GodzillaMinusOne.MODID.equals(EntityType.getKey(e.getType()).getNamespace());
    }

    /** Whether its lightning breath has recharged (LIGHTNING_RECHARGE after its last). */
    public boolean lightningReady() {
        return this.lightningCooldown <= 0;
    }

    /** (The harness: it fires as soon as it can.) */
    public void readyLightning() {
        this.lightningCooldown = 0;
    }

    /** (Game tests: just fired, so it's its teeth and feet for now.) */
    public void rechargeLightning() {
        this.lightningCooldown = LIGHTNING_RECHARGE + LIGHTNING_RECHARGE_SPREAD;
    }

    /** Ticks till its lightning breath has recharged. */
    public int getLightningCooldown() {
        return Math.max(0, this.lightningCooldown);
    }

    private boolean startGroundAction(int action) {
        if (this.phase != Phase.GROUND || this.action != ACTION_NONE) {
            return false;
        }
        setAction(action);
        return true;
    }

    /** How many ticks of its struggle are left (game tests: cut short). */
    public int struggleLeft() {
        return this.phase == Phase.STRUGGLE ? STRUGGLE_TICKS - this.phaseTicks : 0;
    }

    public void setStruggleLeft(int ticks) {
        if (this.phase == Phase.STRUGGLE) {
            this.phaseTicks = Math.max(0, STRUGGLE_TICKS - ticks);
            this.entityData.set(DATA_PHASE_START, (int) (level().getGameTime() - this.phaseTicks));
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (!level().isClientSide && inMeteor() && this.anchor != null) {
            // held where it struck: nothing moves it
            setPos(this.anchor.x, this.anchor.y, this.anchor.z);
            setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        walked();
        if (inMeteor() && this.anchor != null) {
            setPos(this.anchor.x, this.anchor.y, this.anchor.z);       // (and held there after the game's moving it)
            setDeltaMovement(Vec3.ZERO);
        }
        ServerLevel level = (ServerLevel) level();
        this.bossEvent.setProgress(getHealth() / getMaxHealth());
        if (isDeadOrDying()) {
            return;
        }
        if (this.wantsEntrance) {
            this.wantsEntrance = false;
            if (GhidorahEncounter.get(level.getServer()).claimMeteor(getUUID())) {
                if (Config.METEOR_ENTRANCE.get()) {
                    // it comes as a meteor, and lies in it till someone comes near (GhidorahMeteor: it leaves the
                    // world now, kept in the meteor's record)
                    GhidorahMeteor.begin(level, this);
                    return;
                }
                startEntrance();
            }
        }
        if (this.home == null) {
            this.home = position();
        }
        if (getTarget() != null && this.tickCount % 20 == 0) {
            // where it last had what it's after: lost, it circles there, not back where it first came (which may be
            // far off, out where nothing ticks, where it'd hang still in the sky)
            this.home = getTarget().position();
        }
        if (!this.armed && getHealth() > getMaxHealth() * 0.5F) {
            this.armed = true;
        }
        this.phaseTicks++;
        this.actionTicks++;
        this.stayTicks++;
        tickCooldowns();
        track();
        if (!this.scripted && --this.targetScan <= 0) {
            this.targetScan = 20;
            findTarget(level);
        }
        if (this.phase == Phase.GROUND || this.phase == Phase.LANDING || this.phase == Phase.STRUGGLE || this.phase == Phase.RECOVER) {
            if (this.tickCount % (Math.abs(this.stride) > 0.05 || this.horizontalCollision ? 5 : Config.GHIDORAH_BODY_BREAKS.get() ? 40 : 10) == 0) {
                treadDown(level);
            }
        }
        switch (this.phase) {
            case ENTRANCE -> tickEntrance(level);
            case BREAKOUT -> tickBreakout(level);
            case GROUND -> tickGround(level);
            case TAKEOFF -> tickTakeoff(level);
            case AIR -> tickAir(level);
            case APPROACH -> tickApproach(level);
            case LANDING -> tickLanding(level);
            case DESCENT -> tickDescent(level);
            case STRUGGLE -> tickStruggle(level);
            case RECOVER -> tickRecover(level);
            default -> {
            }
        }
        tickAction(level);
        this.sunk = Math.max(this.sunk * 0.97, -getDeltaMovement().y);
        int broken = this.body.tick(level, breaksBlocks(level));
        if (broken >= 12 && (this.phase == Phase.APPROACH || this.phase == Phase.DESCENT) && this.tickCount - this.crashedThrough > 6) {
            // (down through a floor)
            this.crashedThrough = this.tickCount;
            sound(SoundEvents.GENERIC_EXPLODE, position(), 12.0F, 0.6F);
            ModNetwork.shake(level, position(), 80.0, 0.8F, 0.4F);
            dust(level, position(), 12.0, 24);
        }
        tickMood(level);
        tickGaze(level);
        if (this.walkHold > 0) {
            this.walkHold--;
        }
        this.entityData.set(DATA_WALKING, this.phase == Phase.GROUND && (this.action == ACTION_NONE || this.action == ACTION_BITE
                || this.action == ACTION_STOMP) && this.walkHold > 0);
    }

    private void tickCooldowns() {
        this.lightningCooldown--;
        // (roused, it's at them half as often again; and twice as often at villagers, golems and guards)
        int quick = getTarget() instanceof Mob || this.mood == Mood.AGITATED && this.tickCount % 2 == 0 ? 2 : 1;
        this.biteCooldown -= quick;
        this.stompCooldown -= quick;
        this.threatCooldown--;
        this.retreatCooldown--;
        this.roarCooldown--;
        this.passCooldown--;
    }

    double speedFactor() {
        return Config.BOSS_FLIGHT_SPEED.get() / 100.0;
    }

    /** How fast it flies now (blocks a tick): Boss Flight Speed. */
    public double flightSpeed() {
        return FLY_SPEED * speedFactor();
    }

    /**
     * What it's after: a player who's hurt it (by anything: claws, arrows, the spear...) above all, while they're about;
     * else a player flying a plane; else whatever it was after, while that's still about; else the nearest of its prey
     * ({@link #isPrey}) it can see, or, villagers and those who guard them, that's close by, indoors or not.
     */
    private void findTarget(ServerLevel level) {
        LivingEntity t = getTarget();
        if (t != null && !keeps(t)) {
            setTarget(null);
        }
        if (this.focus != null) {
            Player p = level.getPlayerByUUID(this.focus);
            if (p != null && keeps(p) && isPrey(p)) {
                setTarget(p);
                return;
            }
            this.focus = null;
        }
        if (this.destination != null || this.phase == Phase.BREAKOUT) {
            return;     // (on its way to its village, or breaking out: nothing turns it aside but whoever hurts it)
        }
        if (planeOf(getTarget()) == null) {
            for (Player p : level.players()) {
                Entity plane = isPrey(p) ? planeOf(p) : null;
                if (plane != null && (Config.GHIDORAH_PURSUIT.get() ? this.hunt.senses(plane) : distanceToSqr(p) < 200.0 * 200.0)) {
                    setTarget(p);
                    return;
                }
            }
        }
        if (getTarget() != null) {
            return;
        }
        LivingEntity best = null;
        double bestD = 200.0 * 200.0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(200.0, 120.0, 200.0), GhidorahEntity::isPrey)) {
            double d = distanceToSqr(e);
            if (d < bestD && (!(e instanceof Player) && d < SMELLS * SMELLS || hasLineOfSight(e))) {
                bestD = d;
                best = e;
            }
        }
        if (best != null) {
            setTarget(best);
        }
    }

    /** How close by villagers and their guards needn't be seen: no hiding indoors (blocks). */
    private static final double SMELLS = 64.0;

    /** What it hunts: players (not in creative, not spectating), villagers, and the iron golems and guards who look after them. */
    public static boolean isPrey(LivingEntity e) {
        return e.isAlive() && (e instanceof Player p && !Peace.spares(p) || e instanceof AbstractVillager
                || e instanceof net.minecraft.world.entity.animal.IronGolem || isGuard(e));
    }

    /** Another mod's village guard (Guard Villagers', and any other that's called one). */
    private static boolean isGuard(LivingEntity e) {
        ResourceLocation id = EntityType.getKey(e.getType());
        return e instanceof Mob && (id.getNamespace().equals("guardvillagers") || id.getPath().equals("guard") || id.getPath().endsWith("_guard"));
    }

    /** The plane {@code t} is up in the air in, or null. */
    @Nullable
    private Entity planeOf(@Nullable LivingEntity t) {
        Entity on = t == null ? null : t.getRootVehicle();
        if (on == null || on == t || !GhidorahHunt.isAircraft(on) || on instanceof EmilyEntity e && e.chase() != null) {
            return null;        // (nor one Godzilla Minus Zero's chasing)
        }
        // (skimming the ground or the sea at speed, it's flying too)
        return !grounded(t) || t == this.tracked && !on.onGround() && this.trackedGoing.horizontalDistance() > 0.7 ? on : null;
    }

    /** Whether it stays after {@code t}: still alive and about (not too far off, not a creative player or a spectator). */
    private boolean keeps(LivingEntity t) {
        Entity plane = Config.GHIDORAH_PURSUIT.get() ? planeOf(t) : null;
        if (plane != null) {
            return t.isAlive() && t.level() == level() && !t.isSpectator() && !(t instanceof Player p && Peace.spares(p)) && this.hunt.keeps(plane);
        }
        return t.isAlive() && !t.isRemoved() && !t.isSpectator() && !(t instanceof Player p && Peace.spares(p))
                && distanceToSqr(t) < 260.0 * 260.0 && t.level() == level();
    }

    /** The player it's after above all (who last hurt it), or null. */
    @Nullable
    public UUID getFocus() {
        return this.focus;
    }

    /** Whether {@code t} is on the ground (or in the water): not flying, not high up off it. */
    public boolean grounded(LivingEntity t) {
        if (t instanceof Player p && (p.isFallFlying() || p.getAbilities().flying)) {
            return false;
        }
        return t.getY() - groundAt(t.position()) < 6.0;
    }

    /** Where it comes down ahead of {@code t}: LAND_AHEAD in front of it (the way it faces), on the ground. */
    public Vec3 aheadOf(LivingEntity t) {
        Vec3 facing = Vec3.directionFromRotation(0.0F, t instanceof Player ? t.getYRot() : t.yBodyRot);
        Vec3 spot = t.position().add(facing.scale(LAND_AHEAD));
        return onGround(spot);
    }

    /** (Client side) its wings' rhythm, from how it moved this tick (FlightRhythm); started afresh each flight. */
    private void flightTick() {
        Phase p = getPhase();       // (the synced phase: its own field is the server's)
        if (p != Phase.AIR && p != Phase.APPROACH) {
            if (p != Phase.TAKEOFF) {
                this.rhythm.reset();
            }
            return;
        }
        double climb = getY() - this.yo;
        double speed = Math.sqrt((getX() - this.xo) * (getX() - this.xo) + (getZ() - this.zo) * (getZ() - this.zo));
        float turnLeft = -Mth.wrapDegrees(getYRot() - this.yRotO);
        boolean landing = p == Phase.APPROACH && getY() - groundAt(position()) < BRAKE_HEIGHT;
        this.rhythm.tick(climb, speed, turnLeft, landing);
    }

    // ---- (client side) what its body does of itself (LivingMotion; GhidorahModel turns its bones by it)
    /** Its habits, by their places in {@link #HABITS}. */
    public static final int BLINK = 0;
    public static final int TILT = 1;
    public static final int LOOK_ROUND = 2;
    public static final int SETTLE_WINGS = 3;
    public static final int OPEN_JAW = 4;
    public static final int TWITCH_TAIL = 5;
    public static final int FLEX_CLAWS = 6;
    public static final int STRETCH_NECK = 7;
    public static final int SNIFF = 8;
    public static final int OPEN_WINGS = 9;
    public static final int FALTER = 10;
    private static final LivingMotion.Habit[] HABITS = {
            new LivingMotion.Habit(100, 300, 5, false), new LivingMotion.Habit(240, 600, 40, true), new LivingMotion.Habit(160, 400, 70, true),
            new LivingMotion.Habit(300, 700, 30, true), new LivingMotion.Habit(300, 600, 30, true), new LivingMotion.Habit(120, 300, 18, true),
            new LivingMotion.Habit(240, 500, 26, true), new LivingMotion.Habit(600, 1200, 54, true), new LivingMotion.Habit(700, 1600, 90, true),
            new LivingMotion.Habit(900, 1800, 56, true), new LivingMotion.Habit(60, 160, 26, false)};
    /** How much of each there is of it now, by its place in LivingMotion's weights. */
    public static final int GAZING = 0;
    public static final int STALKING = 1;
    public static final int CURIOUS = 2;
    public static final int HURT = 3;
    public static final int FLYING = 4;
    public static final int AT_SPEED = 5;
    private final LivingMotion motion = new LivingMotion(getUUID().getMostSignificantBits(), 6, HABITS);
    /** How far it's walked (ticks of its walk at its own speed): where its feet are in their stride. */
    private double walked;
    private double walkedBefore;
    /** (client side) How far its jaws hang open beside a cockpit (degrees). */
    public float agape;
    /** (client side) Gathering speed in the air, up to 1, or losing it, down to -1; and the tick before. */
    private float surge;
    private float surgeBefore;
    private double flew;
    private float strideSeen;
    /** (client side) How far its stride is from where the server has it (ticks of it), as it's eased back. */
    public double strideOff;
    private long lastFired = Long.MIN_VALUE / 2;

    private void motionTick() {
        Phase p = getPhase();
        int a = getAction();
        boolean flying = p == Phase.AIR || p == Phase.APPROACH;
        double dx = getX() - this.xo;
        double dz = getZ() - this.zo;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
        double ahead = dx * fwd.x + dz * fwd.z;
        this.walkedBefore = this.walked;
        double turned = Math.abs(Mth.wrapDegrees(getYRot() - this.yRotO)) * Mth.DEG_TO_RAD * TURN_ARM;
        this.walked += ((ahead < 0.0 ? Math.min(ahead, -turned) : Math.max(ahead, turned))) / WALK_SPEED;
        if (p == Phase.GROUND) {
            // (its feet where the server has them, which is where they come down on things)
            float at = this.entityData.get(DATA_STRIDE_AT);
            if (at != this.strideSeen) {
                this.strideSeen = at;
                double round = 2.0 * WALK_STEP_TICKS;
                // (less what its body here has still to go to where the server has it)
                double behind = this.lerpSteps > 0 ? (this.lerpX - getX()) * fwd.x + (this.lerpZ - getZ()) * fwd.z : 0.0;
                double off = at - behind / WALK_SPEED - this.walked;
                this.strideOff = off - Math.round(off / round) * round;
            }
            this.walked += this.strideOff * 0.2;
            this.strideOff *= 0.8;
        }
        float gaze = switch (p) {
            case GROUND, AIR, APPROACH, LANDING -> a == ACTION_NONE ? 1.0F : a == ACTION_LIGHTNING ? 0.45F : a == ACTION_THREAT ? 0.6F : 0.0F;
            case STRUGGLE -> struggleStage(phaseAge(0.0F)) == 2 ? 1.0F : 0.25F;
            default -> 0.0F;
        };
        Mood m = getMood();
        this.agape = Mth.approach(this.agape, flying && getManeuver() == GhidorahHunt.Maneuver.PARALLEL_FLIGHT ? 9.0F : 0.0F, 0.7F);
        this.surgeBefore = this.surge;
        double pace = Math.sqrt(dx * dx + dz * dz);
        this.surge += ((flying ? (float) Mth.clamp((pace - this.flew) * 30.0, -1.0, 1.0) : 0.0F) - this.surge) * 0.07F;
        this.flew = pace;
        boolean own = Config.PROCEDURAL_MOVEMENT.get();
        this.motion.tick(getYRot(), Mth.wrapDegrees(this.yHeadRot - getYRot()), getXRot(), getY() - this.yo,
                own && a == ACTION_NONE && (p == Phase.GROUND && !walking() || flying) && (m == Mood.CALM || m == Mood.INJURED),
                gaze, m == Mood.STALKING ? 1.0F : 0.0F, m == Mood.INVESTIGATING && !walking() ? 1.0F : 0.0F,
                m == Mood.INJURED ? 1.0F : 0.0F, flying ? 1.0F : 0.0F,
                flying ? (float) Mth.clamp(Math.sqrt(dx * dx + dz * dz) / FLY_SPEED, 0.0, 1.2) : 0.0F);
    }

    /** (client side) Gathering speed in the air, up to 1, or losing it, down to -1. */
    public float surge(float partialTick) {
        return Mth.lerp(partialTick, this.surgeBefore, this.surge);
    }

    /** What its body does of itself, for its model. */
    public LivingMotion motion() {
        return this.motion;
    }

    /** (client side) ticks since its lightning last went: what's left of it flickers round its mouth. */
    public float sinceFired(float partialTick) {
        return level().getGameTime() - this.lastFired + partialTick;
    }

    public Mood getMood() {
        return Mood.values()[Mth.clamp(this.entityData.get(DATA_MOOD), 0, Mood.values().length - 1)];
    }

    /** Where in its 800 ticks down it is: 0 stunned, 1 at its wings, 2 snapping, 3 getting its strength back, 4 rising, 5 its wings out. */
    public static int struggleStage(int ticks) {
        return ticks < 160 ? 0 : ticks < 300 ? 1 : ticks < 500 ? 2 : ticks < 640 ? 3 : ticks < 740 ? 4 : 5;
    }

    /** (Client side) the flight clip it's playing (FlightRhythm), for the harness. */
    public FlightRhythm.Clip flightClip() {
        return this.rhythm.clip();
    }

    /** (Client side) how long it's been playing that clip (ticks), for the harness. */
    public int flightClipTicks() {
        return this.rhythm.clipTicks();
    }

    /**
     * (client) Its meteor's trail as it comes down: fire, lava and smoke streaming back along its path from where it is
     * in its animation (the root's fall in tools/make_wyvern.py's entrance: METEOR_FROM to METEOR_SUNK); and its wings'
     * rhythm flying (flightTick).
     */
    private void clientTick() {
        if (isTransforming()) {
            EffectHooks.transformation.tick(this);
            return;
        }
        flightTick();
        motionTick();
        if (isFiring()) {
            this.lastFired = level().getGameTime();
            EffectHooks.ghidorahLightning.tick(this);
        }
        if (getPhase() != Phase.ENTRANCE) {
            return;
        }
        int age = phaseAge(0.0F);
        if (age >= ENTRANCE_IMPACT) {
            return;
        }
        double k = Math.pow(Math.max(0, age) / (double) ENTRANCE_IMPACT, 1.6);
        Vec3 m = METEOR_FROM.scale(1.0 - k).add(0.0, METEOR_SUNK * k + 30.0, 0.0);      // (its middle, model units)
        Vec3 center = position().add(local(new Vec3(m.x, m.y, -m.z).scale(UNIT)));
        Vec3 back = local(new Vec3(METEOR_FROM.x, METEOR_FROM.y, -METEOR_FROM.z)).normalize();
        for (int i = 0; i < 14; i++) {
            Vec3 p = center.add(back.scale(this.random.nextDouble() * 40.0))
                    .add((this.random.nextDouble() - 0.5) * 14.0, (this.random.nextDouble() - 0.5) * 14.0, (this.random.nextDouble() - 0.5) * 14.0);
            ParticleOptions type = i % 4 == 0 ? ParticleTypes.LAVA : i % 4 == 1 ? ParticleTypes.FLAME : ParticleTypes.LARGE_SMOKE;
            level().addAlwaysVisibleParticle(type, true, p.x, p.y, p.z, back.x * 0.4, back.y * 0.4, back.z * 0.4);
        }
    }

    // ---- breaking out of its meteor (the meteor's rock torn away round it by GhidorahMeteor, by the same clock)
    private void tickBreakout(ServerLevel level) {
        int t = this.phaseTicks;
        setDeltaMovement(Vec3.ZERO);
        if (t == GhidorahMeteor.FRACTURE_END + 4) {
            // its claw out through the front: a strained growl from inside
            sound(ModSounds.GHIDORAH_STRUGGLE.get(0).get(), position().add(0.0, 14.0, 0.0), 12.0F, 0.85F);
        }
        if (t == GhidorahMeteor.CLAW_END + 6) {
            sound(ModSounds.GHIDORAH_STRUGGLE.get(ModSounds.GHIDORAH_STRUGGLE.size() - 1).get(), mouth(), 16.0F, 0.95F);
        }
        if (t == GhidorahMeteor.HEAD_END + 24) {
            // its wings opening as it stands
            sound(ModSounds.KING_GHIDORAH_WING_SPREAD.get(), position().add(0.0, 16.0, 0.0), 16.0F, 0.9F);
        }
        if (t == GhidorahMeteor.EMERGED + 10) {
            sound(ModSounds.KING_GHIDORAH_WING_SPREAD.get(), position().add(0.0, 20.0, 0.0), 20.0F, 0.75F);
        }
        if (t >= BREAKOUT_TICKS) {
            endBreakout();
        }
    }

    // ---- its meteor (its 0.1.0 entrance: the meteor part of its model, coming down and breaking open on its own)
    private void tickEntrance(ServerLevel level) {
        int t = this.phaseTicks;
        Vec3 at = position();
        if (t == 1) {
            sound(SoundEvents.FIRECHARGE_USE, at.add(local(new Vec3(0.0, METEOR_FROM.y, -METEOR_FROM.z).scale(UNIT))), 30.0F, 0.4F);
            sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), at, 30.0F, 0.6F);
        }
        if (t == ENTRANCE_IMPACT) {
            // struck: a thud, the ground shaking, a crack of light, a ring of dust; what's close is flung away
            sound(SoundEvents.GENERIC_EXPLODE, at, 30.0F, 0.5F);
            sound(ModSounds.GODZILLA_STOMP.get(), at, 30.0F, 0.6F);
            sound(ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), at, 30.0F, 0.8F);
            ModNetwork.shake(level, at, 220.0, 2.5F, 2.0F);
            far(level, ParticleTypes.FLASH, at.add(0.0, 8.0, 0.0), 3, 4.0, 0.0);
            far(level, ParticleTypes.EXPLOSION_EMITTER, at.add(0.0, 4.0, 0.0), 4, 8.0, 0.0);
            dust(level, at, 30.0, 160);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(14.0, 6.0, 14.0), e -> e != this)) {
                Vec3 away = e.position().subtract(at).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() > 1.0E-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.KAIJU, this), 20.0F);
                e.push(away.x * 2.5, 0.9, away.z * 2.5);
                e.hurtMarked = true;
            }
        }
        // breaking out: the rock cracking and giving
        if (t == 124 || t == 140 || t == 160 || t == 182 || t == 198 || t == 210) {
            sound(t == 160 ? ModSounds.KING_GHIDORAH_EARTH_CRACK.get() : SoundEvents.DEEPSLATE_BREAK, at, 20.0F, 0.5F);
            sound(SoundEvents.STONE_BREAK, at, 20.0F, 0.6F);
            far(level, new BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.BLACKSTONE.defaultBlockState()),
                    at.add(local(new Vec3(0.0, 14.0, t < 170 ? 10.0 : 0.0))), 60, 10.0, 0.25);
            if (t == 210) {
                ModNetwork.shake(level, at, 120.0, 1.0F, 0.6F);
            }
        }
        if (t == 236) {
            sound(ModSounds.GHIDORAH_ENTRANCE_ROAR.get(), at, 30.0F, 1.0F);
        }
        if (t >= ENTRANCE_TICKS) {
            this.anchor = null;
            setPhase(Phase.TAKEOFF);
        }
    }

    // ---- what it's after, and how it's going
    /** How what it's after has been going lately (blocks a tick, smoothed): what its attacks at anything but a player on foot lead it by. */
    private void track() {
        LivingEntity t = getTarget();
        if (t != this.tracked) {
            this.tracked = t;
            this.trackedGoing = Vec3.ZERO;
        } else if (t != null) {
            Vec3 went = t.position().subtract(this.trackedAt);
            this.trackedGoing = went.lengthSqr() > 9.0 ? Vec3.ZERO : this.trackedGoing.lerp(went, 0.25);       // (moved at a stroke: a teleport)
        }
        if (t != null) {
            this.trackedAt = t.position();
        }
    }

    /** A player on their own two feet: what it can misjudge. One in or on anything is as sure a target as that is. */
    public static boolean onFoot(Entity e) {
        return e instanceof Player && !e.isPassenger();
    }

    /**
     * Whether its next attack at {@code target} is aimed true: always, but at a player on foot, whom it now and then
     * misjudges (ghidorahAccuracyOnFoot of them true), never twice running.
     */
    public boolean aimsTrue(Entity target) {
        if (!onFoot(target)) {
            return true;
        }
        double share = Config.GHIDORAH_ACCURACY.get() / 100.0;
        // (none misjudged after a misjudged one: so more of the rest are, to come to that share of all)
        this.misjudgedLast = !this.misjudgedLast && this.random.nextDouble() < 1.0 / share - 1.0;
        return !this.misjudgedLast;
    }

    /** Settles, as an attack at {@code target} begins, whether it misjudges them, and how far to one side. */
    private void judge(LivingEntity target, double off) {
        if (aimsTrue(target)) {
            return;
        }
        Vec3 along = target.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 going = this.trackedGoing.multiply(1.0, 0.0, 1.0);
        double side = going.dot(new Vec3(-along.z, 0.0, along.x));
        // (it takes them to be going the other way; standing still, either way)
        double way = Math.abs(side) > 0.02 ? -Math.signum(side) : this.random.nextBoolean() ? 1.0 : -1.0;
        this.misjudged = new Vec3(-along.z, 0.0, along.x).scale(way * off);
    }

    /** Where an attack that lands in {@code ticks} goes for {@code target}: where it'll be, if it goes on as it's going. */
    private Vec3 lead(LivingEntity target, double ticks) {
        Vec3 at = target.position().add(this.trackedGoing.multiply(1.0, 0.0, 1.0).scale(Math.max(0.0, ticks)));
        return this.misjudged == null ? at : at.add(this.misjudged);
    }

    // ---- on the ground
    /** What's built in its way, and under its feet where it's come down on it, is trodden flat, as Godzilla does (Destruction.trample). */
    private void treadDown(ServerLevel level) {
        if (!breaksBlocks(level)) {
            return;
        }
        Vec3 on = Vec3.directionFromRotation(0.0F, getYRot()).scale(this.stride < 0.0 ? -3.0 : this.stride > 0.05 ? 3.0 : 0.0);
        // (its legs: the rest of it breaks what it really meets, GhidorahBody)
        AABB box = (Config.GHIDORAH_BODY_BREAKS.get() ? legs() : getBoundingBox()).expandTowards(on).inflate(1.0, 0.0, 1.0);
        Destruction.trample(level, this, box, Mth.floor(box.maxY), true, 600, null);
    }

    /** Where its two legs are, near enough, under and behind it: what stands in the way of its walking. */
    private AABB legs() {
        Vec3 middle = position().add(local(new Vec3(0.0, 0.0, -8.5)));
        return new AABB(middle.x - 7.0, middle.y, middle.z - 7.0, middle.x + 7.0, middle.y + 22.0, middle.z + 7.0);
    }

    /** On its feet it's its legs that walk into things, not the box round all of it; and its chest, that a cliff stops. */
    @Override
    public void move(net.minecraft.world.entity.MoverType type, Vec3 by) {
        if (level().isClientSide || this.noPhysics || isAirborne() || isDeadOrDying() || !Config.GHIDORAH_BODY_BREAKS.get()) {
            super.move(type, by);
            return;
        }
        this.held = false;
        if (by.horizontalDistanceSqr() > 1.0E-6) {
            Vec3 c = position().add(local(new Vec3(0.0, 16.0, 3.0)));
            boolean x = barred(c, by.x, 0.0);
            boolean z = barred(c, 0.0, by.z);
            if (x || z) {
                this.held = Math.abs(by.x) > Math.abs(by.z) ? x : z;
                this.body.pressed = true;
                by = new Vec3(x ? 0.0 : by.x, by.y, z ? 0.0 : by.z);
            }
        }
        setBoundingBox(legs());
        super.move(type, by);
        setBoundingBox(makeBoundingBox());
    }

    /** Whether something solid's in its chest's way, going so (along one axis): in the front half of it too, that turning may have put into a wall. */
    private boolean barred(Vec3 chest, double x, double z) {
        return Math.abs(x + z) > 1.0E-3 && level().getBlockCollisions(this, new AABB(chest, chest.add(x + Math.signum(x) * 5.0, 0.0, z + Math.signum(z) * 5.0))
                .inflate(x == 0.0 ? 3.0 : 0.0, 5.0, z == 0.0 ? 3.0 : 0.0)).iterator().hasNext();
    }

    /** Nothing small stands in its way: it's trodden on, or pushed aside (GhidorahBody). */
    @Override
    public boolean canCollideWith(Entity other) {
        return super.canCollideWith(other) && other.getBbWidth() > 8.0F;
    }

    /** On its feet, at {@code want} of its walk (below 0: backwards), gathering way and losing it over half a second or so. */
    private void stride(double want) {
        this.stride += Mth.clamp(want - this.stride, -1.0 / 12.0, 0.1);
        go(this.stride * WALK_SPEED);
        if (Math.abs(this.stride) > 0.12 || Math.abs(this.turning) > 0.7F) {
            this.walkHold = 6;
        }
    }

    private void go(double speed) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(speed);
        setDeltaMovement(fwd.x, getDeltaMovement().y, fwd.z);
    }

    /** Round on its feet towards {@code p}: into its turn and out of it gradually, {@code most} degrees a tick at most. */
    private void turnTowards(Vec3 p, float most) {
        float off = Mth.wrapDegrees(yawTo(p) - getYRot());
        turn(Mth.clamp(off * 0.18F, -most, most));
    }

    private void turn(float rate) {
        this.turning = Mth.approach(this.turning, rate, 0.4F);
        setYawAll(getYRot() + this.turning);
    }

    private void tickGround(ServerLevel level) {
        setNoGravity(false);
        this.noPhysics = false;
        LivingEntity target = getTarget();
        if (this.action != ACTION_NONE) {
            actOnFeet(target);
            return;
        }
        if (this.scripted) {
            return;
        }
        if (this.recovering > 0) {
            this.recovering--;
            turn(0.0F);
            stride(0.0);
            return;
        }
        if (this.walkOn > 0) {
            this.walkOn--;
            turn(0.0F);
            stride(1.0);
            return;
        }
        if (target == null) {
            if (this.stayTicks > 900 || this.destination != null) {
                takeOff();
                return;
            }
            // something went off: it goes to see, part of the way, and stands looking
            if (this.heard != null) {
                turnTowards(this.heard, 1.2F);
                boolean far = horizontal(this.heard) > 45.0 && Math.abs(Mth.wrapDegrees(yawTo(this.heard) - getYRot())) < 40.0F;
                stride(far && this.moodTicks > 40 ? 0.5 : 0.0);
            } else {
                turn(0.0F);
                stride(0.0);
            }
            return;
        }
        Entity plane = planeOf(target);
        if (plane != null) {
            if (!Config.GHIDORAH_PURSUIT.get() || this.hunt.noticed(plane)) {
                takeOff();
            } else {
                turnTowards(target.position(), 1.2F);       // (its head up after it first)
                stride(0.0);
            }
            return;
        }
        double d = horizontal(target.position());
        float off = Math.abs(Mth.wrapDegrees(yawTo(target.position()) - getYRot()));
        if (this.mood == Mood.INVESTIGATING && getLastHurtByMob() != target) {
            // (a player, standing there: it looks them over a moment first)
            turnTowards(target.position(), 1.0F);
            stride(0.0);
            return;
        }
        // its attacks, each when it's ready and what it's after is where that attack reaches
        if (this.biteCooldown <= 0 && d >= BITE_NEAR && d <= biteFar() && off < 15.0F && Math.abs(target.getY() - getY()) < 5.0) {
            this.biteCooldown = BITE_COOLDOWN;
            startBite();
            judge(target, 7.0);
            return;
        }
        if (this.stompCooldown <= 0 && stompable(target.position(), 6.0)) {
            this.stompCooldown = STOMP_COOLDOWN;
            startStomp();
            judge(target, 11.0);
            return;
        }
        if (lightningReady() && d > 40.0 && d < 180.0 && off < 30.0F && hasLineOfSight(target)) {
            startLightning();
            return;
        }
        if (this.threatCooldown <= 0 && d > 44.0 && d < 80.0 && off < 40.0F && this.mood == Mood.AGITATED) {
            this.threatCooldown = THREAT_COOLDOWN;
            startThreat();
            return;
        }
        if (this.roarCooldown <= 0 && d > 60.0 && this.mood != Mood.STALKING) {
            this.roarCooldown = ROAR_COOLDOWN;
            startRoar();
            return;
        }
        // into the air again when what it's after is out of reach on foot (gone far off, or up in the air): it flies
        // after it, gets in front of it and comes down there (tickAir). Hurt badly, it gets some way off now and then too
        if (d > GROUND_CHASE_RANGE || !grounded(target)) {
            takeOff();
            return;
        }
        if (this.mood == Mood.INJURED && this.retreatCooldown <= 0 && d < 40.0 && this.stayTicks > 300) {
            this.retreatCooldown = RETREAT_COOLDOWN;
            takeOff();
            return;
        }
        // something small it can't get at with its teeth or its foot: on over it, and round
        this.overTicks = d <= biteFar() && target instanceof Mob ? this.overTicks + 1 : 0;
        if (this.overTicks > OVER_IT_TICKS) {
            this.overTicks = 0;
            this.walkOn = WALK_ON_TICKS;
        }
        if (d > biteFar() && unstick(level, target, d)) {
            return;
        }
        // walk up to it (to its bite's reach), turning as it goes; in under its jaws, on over it to stamp on it, or back from it
        // till its foot's ready again
        turnTowards(target.position(), GROUND_TURN);
        double quick = target instanceof Mob ? 1.3 : this.mood == Mood.STALKING ? 0.55 : this.mood == Mood.INJURED ? 0.8 : 1.0;
        if (d > biteFar() - 3.0) {
            stride(off < 50.0F ? quick * Mth.clamp((d - biteFar() + 5.0) / 8.0, 0.4, 1.0) : 0.0);
        } else {
            stride(d >= BITE_NEAR + 2.0 || off >= 70.0F ? 0.0 : this.stompCooldown <= 0 ? 0.7 : -0.6);
        }
    }

    /** Held up on its way to what it's after, {@code d} blocks off: one thing after another to get by, till it's under way again. True: it's doing one of them. */
    private boolean unstick(ServerLevel level, LivingEntity target, double d) {
        boolean stopped = Math.abs(this.stride) > 0.3
                && Math.hypot(getX() - this.xo, getZ() - this.zo) < WALK_SPEED * 0.25 * Math.abs(this.stride) || this.held;
        if (this.stuckTicks == 0) {
            this.detour = 0;
            if (!stopped) {
                return false;
            }
            this.stuckAt = d;
        } else if (d < this.stuckAt - 4.0) {
            this.stuckTicks = 0;        // (on its way again)
            return false;
        }
        this.stuckTicks++;
        if (!Config.GHIDORAH_STUCK_RECOVERY.get()) {
            if (this.stuckTicks > 40) {
                takeOff();
                return true;
            }
            return false;
        }
        if (this.stuckTicks == STUCK_SHOVE) {
            this.body.clearFeet(level);
        } else if (this.stuckTicks == STUCK_ROUND) {
            this.detourSide = -this.detourSide;
            this.detour = STUCK_BREAK - STUCK_ROUND;
        } else if (this.stuckTicks >= STUCK_BREAK && this.stuckTicks < STUCK_FLY && this.stuckTicks % 5 == 0) {
            treadDown(level);
            this.body.pressed = true;
        } else if (this.stuckTicks == STUCK_FLY && (stopped || this.horizontalCollision)) {
            // (something solid: it's never something small it takes off for, that can't stop it)
            takeOff();
            return true;
        } else if (this.stuckTicks >= STUCK_REROUTE) {
            this.detourSide = -this.detourSide;
            this.detour = 60;
            this.stuckTicks = 1;
            this.stuckAt = d;
        }
        if (this.detour > 0) {
            this.detour--;
            Vec3 way = target.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize().yRot((float) (this.detourSide * 1.1));
            turnTowards(position().add(way.scale(30.0)), GROUND_TURN);
            stride(1.0);
            return true;
        }
        return false;
    }

    /** Where it begins a bite from (blocks from what it's after): its reach (JAW_BITE), and as far as it goes for it in its lunge. */
    public static final double BITE_NEAR = 26.0;

    /** ...to this far: ghidorahBiteReach. */
    private static double biteFar() {
        return Config.GHIDORAH_BITE_REACH.get();
    }

    /** Its lunge, and its stride into a stomp: how far, at most, and how fast (blocks a tick). */
    private static final double LUNGE = 6.0;
    /** Its jaws shut this much nearer than its bite reaches, where it stands: the rest's its lunge. */
    private static final double BITE_STANDING = 32.0;
    private static final double LUNGE_SPEED = 0.6;
    private static final double STOMP_STRIDE = 14.0;
    private static final double STOMP_STRIDE_SPEED = 0.85;

    /** Where it was as it began its lunge, or its stride into a stomp: what it may go is from there. */
    @Nullable
    private Vec3 strideFrom;

    /** Whether its foot would come down close enough to {@code p}, with the stride it takes into it. */
    private boolean stompable(Vec3 p, double reach) {
        Vec3 l = seen(p);
        double go = Mth.clamp(l.z - STOMP_FOOT.z, 0.0, STOMP_STRIDE);
        return Math.hypot(l.x - STOMP_FOOT.x, l.z - STOMP_FOOT.z - go) < reach;
    }

    /** A place in the world as it has it: (left, up, ahead of it). */
    private Vec3 seen(Vec3 p) {
        Vec3 d = p.subtract(position());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
        return new Vec3(d.x * fwd.z - d.z * fwd.x, d.y, d.x * fwd.x + d.z * fwd.z);
    }

    /** What its feet do in what it's at: brought to a stand, or its weight put into its bite or its stomp. */
    private void actOnFeet(@Nullable LivingEntity target) {
        int t = this.actionTicks;
        if (target == null || this.scripted && this.action != ACTION_LIGHTNING) {
            turn(0.0F);
            stride(0.0);
            return;
        }
        switch (this.action) {
            case ACTION_LIGHTNING -> {
                if (t < LIGHTNING_FIRE_TICK - (onFoot(target) ? LIGHTNING_COMMIT : 0)) {
                    turnTowards(target.position(), GROUND_TURN);
                } else {
                    turn(0.0F);
                }
                stride(0.0);
            }
            case ACTION_BITE -> {
                double on = biteFar() - BITE_STANDING;      // (below 0, a short reach: it draws back as it bites)
                attack(target, t, BITE_TICK, 6, JAW_BITE, LUNGE, on, Math.max(LUNGE_SPEED, on / 10.0));
            }
            case ACTION_STOMP -> attack(target, t, STOMP_TICK, 2, STOMP_FOOT, STOMP_STRIDE, STOMP_STRIDE, STOMP_STRIDE_SPEED);
            case ACTION_THREAT -> {
                turnTowards(target.position(), 1.2F);
                stride(0.0);
            }
            default -> {
                turn(0.0F);
                stride(0.0);
            }
        }
    }

    /**
     * An attack that comes down {@code at} (left, up, ahead of it) at tick {@code hits}: round to where what it's after
     * will be, and on (or back) from tick {@code from} so that it comes down on that, no further than {@code back}
     * or {@code on} nor faster than {@code speed}. At a player on foot it's settled a moment before (BITE_COMMIT): they can dodge it.
     */
    private void attack(LivingEntity target, int t, int hits, int from, Vec3 at, double back, double on, double speed) {
        if (t >= hits) {
            this.strideFrom = null;
            turn(0.0F);
            stride(0.0);
            return;
        }
        if (!onFoot(target) || t <= hits - (BITE_TICK - BITE_COMMIT) || this.aim == null) {
            this.aim = lead(target, hits - t);
        }
        if (hits == BITE_TICK || seen(this.aim).z > 6.0) {
            turnTowards(this.aim, GROUND_TURN);
        } else {
            turn(0.0F);         // (at its feet already)
        }
        if (t < from || this.strideFrom == null) {
            this.strideFrom = position();
            stride(0.0);
            return;
        }
        double gone = -seen(this.strideFrom).z;
        double go = Mth.clamp(seen(this.aim).z - at.z, -back - gone, on - gone) / (hits - t);
        this.stride += Mth.clamp(Mth.clamp(go, -speed, speed) / WALK_SPEED - this.stride, -0.6, 0.6);
        go(this.stride * WALK_SPEED);
    }

    /** (The harness: how it carries itself.) */
    public void showMood(Mood mood) {
        setMood(mood);
    }

    // ---- its mood, and where it looks
    private void setMood(Mood mood) {
        if (mood != this.mood) {
            this.mood = mood;
            this.moodTicks = 0;
            this.entityData.set(DATA_MOOD, mood.ordinal());
        }
    }

    /** What it's about now: from what it's after, what it's heard, and how it's faring. */
    private void tickMood(ServerLevel level) {
        this.moodTicks++;
        boolean about = this.phase == Phase.GROUND || this.phase == Phase.AIR || this.phase == Phase.APPROACH;
        if (this.scripted || !about) {
            return;
        }
        LivingEntity target = getTarget();
        if (target == null) {
            if (this.tickCount % 10 == 0 && this.destination == null) {
                this.heard = Disturbances.latest(this, 160.0);
                if (this.heard != null && this.phase == Phase.AIR) {
                    this.home = this.heard;     // (round over it, looking)
                }
            }
            setMood(this.heard != null ? Mood.INVESTIGATING : failing() ? Mood.INJURED : Mood.CALM);
            return;
        }
        this.heard = null;
        double d = horizontal(target.position());
        if (!target.getUUID().equals(this.studied)) {
            // (new to it)
            this.studied = target.getUUID();
            boolean hurtIt = target.getUUID().equals(this.focus);
            this.studyFor = 20 + this.random.nextInt(41);
            setMood(!hurtIt && onFoot(target) && this.phase == Phase.GROUND && this.trackedGoing.horizontalDistance() < 0.05 && d > 20.0 && d < 90.0
                    ? Mood.INVESTIGATING : hurtIt || d < 60.0 ? Mood.HUNTING : Mood.STALKING);
        }
        switch (this.mood) {
            case INVESTIGATING -> {
                if (this.moodTicks > this.studyFor) {
                    setMood(this.random.nextFloat() < 0.6F ? Mood.STALKING : Mood.HUNTING);
                }
            }
            case STALKING -> {
                if (this.moodTicks > 160 || d < 48.0 || this.phase != Phase.GROUND || target.getUUID().equals(this.focus)) {
                    setMood(Mood.HUNTING);
                }
            }
            case AGITATED -> {
                if (this.moodTicks > 240) {
                    setMood(Mood.HUNTING);
                }
            }
            case INJURED -> {
                if (!failing()) {
                    setMood(Mood.HUNTING);
                }
            }
            default -> setMood(failing() ? Mood.INJURED : Mood.HUNTING);
        }
    }

    private int studyFor;
    /** How much it's been hurt since it was last roused. */
    private float stung;

    /** Badly hurt: near the half that brings it down. */
    private boolean failing() {
        return getHealth() < getMaxHealth() * 0.62F;
    }

    /** Its head turned to what it's minding, on its own neck, before the rest of it. */
    private void tickGaze(ServerLevel level) {
        Vec3 at = null;
        LivingEntity target = getTarget();
        if (this.phase == Phase.STRUGGLE) {
            if (struggleStage(this.phaseTicks) == 2) {
                // (whoever's nearest its jaws)
                if (this.phaseTicks % 20 == 0 || this.threat != null && !this.threat.isAlive()) {
                    this.threat = level.getNearestEntity(LivingEntity.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat()
                            .ignoreLineOfSight().ignoreInvisibilityTesting().range(70.0), this, getX(), getY(), getZ(), getBoundingBox().inflate(60.0, 30.0, 60.0));
                }
                at = this.threat == null ? null : this.threat.getEyePosition();
            }
        } else if (target != null) {
            at = target.getEyePosition();
        } else if (this.heard != null) {
            at = this.heard;
        }
        float yaw = 0.0F;
        float pitch = 0.0F;
        if (at != null) {
            double up = getY() + (isAirborne() ? MOUTH_FLYING.y : MOUTH_STANDING.y) - at.y;
            yaw = Mth.clamp(Mth.wrapDegrees(yawTo(at) - getYRot()), -GAZE_MOST, GAZE_MOST);
            pitch = (float) Mth.clamp(Math.atan2(up, horizontal(at)) * Mth.RAD_TO_DEG, -35.0, 42.0);
        }
        this.gazeYaw += Mth.clamp((yaw - this.gazeYaw) * 0.22F, -7.0F, 7.0F);
        this.gazePitch += Mth.clamp((pitch - this.gazePitch) * 0.18F, -4.0F, 4.0F);
        this.yHeadRot = getYRot() + this.gazeYaw;
        setXRot(this.gazePitch);
    }

    @Nullable
    private LivingEntity threat;

    private void tickTakeoff(ServerLevel level) {
        int t = this.phaseTicks;
        double f = speedFactor();
        if (t == 6) {
            sound(ModSounds.GHIDORAH_ROAR_TAKE_OFF.get(), mouth(), 25.0F, 1.0F);
            sound(ModSounds.KING_GHIDORAH_WING_SPREAD.get(), position(), 20.0F, 0.8F);    // (the rush of its wings: the mod's own)
        }
        if (t < TAKEOFF_LIFT) {
            setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
            return;
        }
        if (t == TAKEOFF_LIFT) {
            this.noPhysics = true;
            setNoGravity(true);
        }
        double climb = Math.min(1.3, 0.09 * (t - TAKEOFF_LIFT)) * Math.max(0.6, f);
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(0.35 * f);
        setDeltaMovement(fwd.x, climb, fwd.z);
        this.entityData.set(DATA_PITCH, -10.0F);
        if (t >= TAKEOFF_TICKS) {
            setPhase(Phase.AIR);
            this.passCooldown = PASS_COOLDOWN_MIN;
            this.stayFor = 500 + this.random.nextInt(300);
            this.rising = 0.9;
            // how it goes about it this time: a pass over them first, a turn or two round them, or low and straight there
            float r = this.random.nextFloat();
            this.passing = r < 0.3F && lightningReady();
            this.orbit = r > 0.55F ? 60 + this.random.nextInt(100) : this.mood == Mood.INJURED ? 160 : 0;
            this.low = this.random.nextBoolean();
        }
    }

    private void tickAir(ServerLevel level) {
        LivingEntity target = getTarget();
        Vec3 center = target != null ? target.position() : this.home;
        double ground = groundAt(center);
        double speed = flightSpeed();
        boolean glide = true;
        if (this.destination != null && target == null && this.action == ACTION_NONE) {
            // on its way to its village: high over the ground (higher over what's ahead), straight there
            Vec3 to = this.destination;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
            double under = Math.max(groundAt(position()), Math.max(groundAt(position().add(fwd.scale(48.0))), groundAt(position().add(fwd.scale(96.0)))));
            double far = horizontal(to);
            double height = far > 160.0 ? under + this.cruise : Math.max(under, groundAt(to)) + Mth.lerp(far / 160.0, CIRCLE_HEIGHT, this.cruise);
            steer(new Vec3(to.x, height, to.z), speed);
            this.entityData.set(DATA_GLIDE, this.tickCount % 200 > 120);
            return;
        }
        Entity plane = this.scripted ? null : planeOf(target);
        if (plane == null && target == null && !this.scripted && this.hunt.search(level)) {
            this.entityData.set(DATA_GLIDE, true);
            return;
        }
        if (plane == null) {
            this.hunt.end();
        }
        if (plane != null) {
            glide = false;
            if (Config.GHIDORAH_PURSUIT.get()) {
                this.hunt.tick(level, plane);
            } else {
                tail(plane);
            }
        } else if (this.action == ACTION_LIGHTNING) {
            // firing from the air: on as it was, its head turned on what it's after
            glide = false;
            this.pace = Mth.approach((float) this.pace, 0.8F, (float) (1.0 / FLY_SLOW));
            this.rising *= 0.85;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(speed * this.pace);
            setDeltaMovement(fwd.x, this.rising, fwd.z);
            this.turning *= 0.8F;
            bank(0.0F, 0.0F);
        } else if (!this.scripted && target != null && grounded(target) && !this.passing && this.orbit <= 0) {
            // what it's after is on the ground: it flies after it, its lightning when it's in reach and recharged, to get in
            // front of it, and comes down there (tickApproach), facing it, with a stomp
            glide = false;
            Vec3 spot = aheadOf(target);
            double toSpot = horizontal(spot);
            steer(spot.add(0.0, this.low ? 14.0 : Mth.clamp(toSpot * 0.6, 12.0, CIRCLE_HEIGHT), 0.0), speed * 1.1);
            double d = horizontal(target.position());
            if (d < 110.0 && d > 40.0 && lightningReady() && hasLineOfSight(target) && startLightning()) {
                return;
            }
            if (toSpot < 45.0) {
                this.landAt = spot;
                this.landingAhead = true;
                this.passing = false;
                this.overshooting = !aimsTrue(target);
                if (this.overshooting) {
                    if (this.random.nextFloat() < 0.4F) {
                        // (thinks better of it: up again, and round)
                        this.landingAhead = false;
                        this.overshooting = false;
                        this.orbit = 100;
                        return;
                    }
                    Vec3 on = target.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize();
                    this.landAt = onGround(spot.add(on.scale(24.0)));
                }
                setPhase(Phase.APPROACH);
                return;
            }
        } else if (this.passing && target != null) {
            // an attack pass: straight at it, a little above it, and its lightning when it's in reach
            glide = false;
            steer(target.position().add(0.0, horizontal(target.position()) > 90.0 ? CIRCLE_HEIGHT : 38.0, 0.0), speed * 1.1);
            double d = horizontal(target.position());
            if (d < 110.0 && d > 40.0 && lightningReady() && hasLineOfSight(target) && startLightning()) {
                this.passing = false;
                this.orbit = 80;        // (pulling up out of it, and round for another go)
                this.passCooldown = PASS_COOLDOWN_MIN + this.random.nextInt(PASS_COOLDOWN_MAX - PASS_COOLDOWN_MIN);
            } else if (d < 30.0 || this.stayTicks % 400 == 399) {
                this.passing = false;
                this.orbit = 80;
                this.passCooldown = PASS_COOLDOWN_MIN;
            }
        } else {
            this.orbit--;
            // circling round it, banking into the turn
            Vec3 off = position().subtract(center).multiply(1.0, 0.0, 1.0);
            double a = Math.atan2(off.z, off.x) + 0.45;
            Vec3 way = new Vec3(center.x + Math.cos(a) * CIRCLE_RADIUS, Math.max(ground, groundAt(position())) + CIRCLE_HEIGHT,
                    center.z + Math.sin(a) * CIRCLE_RADIUS);
            steer(way, speed);
            if (!this.scripted && target != null && this.passCooldown <= 0) {
                this.passing = true;
            }
        }
        this.entityData.set(DATA_GLIDE, glide);
        if (!this.scripted && this.stayTicks > this.stayFor && this.action == ACTION_NONE && target == null && this.destination == null) {
            this.landAt = null;
            this.landingAhead = false;
            setPhase(Phase.APPROACH);
        }
    }

    /** Behind a plane, from its jaws to it (blocks): as near as it gets, and falling back 15 to fire. */
    public static final double TAIL_CLOSE = 10.0;
    public static final double TAIL_FIRE = TAIL_CLOSE + 15.0;

    /**
     * On a plane's tail, as fast as it goes: snapping at it, closing to TAIL_CLOSE and dropping back a little, over and
     * over; its lightning recharged, it falls back to TAIL_FIRE, and fires.
     */
    private void tail(Entity plane) {
        Vec3 going = this.trackedGoing;
        Vec3 way = going.multiply(1.0, 0.0, 1.0);
        way = way.length() > 0.2 ? way.normalize() : Vec3.directionFromRotation(0.0F, plane.getYRot());
        boolean firing = this.action == ACTION_LIGHTNING;
        double gap = firing || lightningReady() ? TAIL_FIRE : TAIL_CLOSE + 4.0 * (1.0 - Math.cos(this.stayTicks * 0.05));
        double most = Math.max(flightSpeed() * 1.5, going.length() * 1.5 * Math.min(1.0, speedFactor()));
        float turn = Mth.wrapDegrees(yawTo(plane.position()) - getYRot());
        keepUp(plane.position().subtract(way.scale(gap)), plane.position(), going, most, this.hunt.clear((ServerLevel) level(), 4.0));
        double away = mouth().distanceTo(plane.position());
        if (!firing && lightningReady() && away > TAIL_FIRE - 4.0 && away < 110.0 && Math.abs(turn) < 30.0F && hasLineOfSight(getTarget())) {
            startLightning();
        }
    }

    /**
     * Flying with something: its mouth to {@code mouthAt}, itself turned to {@code facing}, going as it goes ({@code going}),
     * at no more than {@code most} blocks a tick, and no lower than {@code floor}.
     */
    void keepUp(Vec3 mouthAt, Vec3 facing, Vec3 going, double most, double floor) {
        // (its head up or down as the way it's to go, not as it happens to be: that'd have it bobbing after its own mouth)
        Vec3 want = mouthAt.subtract(mouthFrom(pitchOf(going.y, going.horizontalDistance()), getRoll()));
        want = new Vec3(want.x, Math.max(want.y, floor), want.z);
        Vec3 v = going.add(want.subtract(position()).scale(0.15));
        Vec3 more = getDeltaMovement().lerp(v.length() > most ? v.normalize().scale(most) : v, 0.3).subtract(getDeltaMovement());
        if (Config.GHIDORAH_FLIGHT.get() && more.length() > 0.14) {
            more = more.normalize().scale(0.14);        // (it's too heavy to dart about)
        }
        v = getDeltaMovement().add(more);
        if (getY() < floor) {
            // (up over a hill in time, however far behind it is: catching up takes nearly all it's got)
            v = new Vec3(v.x, Math.max(v.y, Math.min(getDeltaMovement().y + 0.1, Mth.clamp((floor - getY()) * 0.15, 0.15, 1.3))), v.z);
        }
        setDeltaMovement(v);
        float turn = Mth.wrapDegrees(yawTo(facing) - getYRot());
        faceTowards(facing, 5.0F);
        float over = Config.GHIDORAH_BANK_MOST.get().floatValue();
        bank(Mth.clamp(turn * 3.0F, -over, over), pitchOf(v.y, v.horizontalDistance()));
        // (as it was going, when it leaves off)
        this.turning = 0.0F;
        this.pace = v.horizontalDistance() / flightSpeed();
        this.rising = Mth.clamp(v.y, -1.9, 1.3);
    }

    // (what GhidorahHunt flies it by)
    Vec3 trackedGoing() {
        return this.trackedGoing;
    }

    double airspeed() {
        return this.pace * flightSpeed();
    }

    double rising() {
        return this.rising;
    }

    boolean badlyHurt() {
        return failing();
    }

    /** On, turning towards {@code turn} degrees a tick by {@code give} of the way, at {@code speed}, {@code up}; banked {@code roll}. */
    void flyOn(float turn, float give, double speed, double up, float roll) {
        this.turning += (turn - this.turning) * give;
        setYawAll(getYRot() + this.turning);
        this.pace = speed / flightSpeed();
        this.rising = up;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(speed);
        setDeltaMovement(fwd.x, up, fwd.z);
        bank(roll, pitchOf(up, speed));
    }

    void showManeuver(GhidorahHunt.Maneuver m) {
        this.entityData.set(DATA_MANEUVER, m.ordinal());
    }

    /** What it's at, hunting an aircraft (either side). */
    public GhidorahHunt.Maneuver getManeuver() {
        return GhidorahHunt.Maneuver.values()[Mth.clamp(this.entityData.get(DATA_MANEUVER), 0, GhidorahHunt.Maneuver.values().length - 1)];
    }

    /** (Game tests and the harness.) */
    public GhidorahHunt hunt() {
        return this.hunt;
    }

    int getActionTicks() {
        return this.actionTicks;
    }

    /** How long it's hung on its wings just over the ground, coming down, to turn to what it's after; and how long it may (ticks). */
    private int hung;
    private static final int HANGS = 40;

    /** Coming down to fight on the ground: to a spot short of what it's after (or where it is), down onto it. */
    private void tickApproach(ServerLevel level) {
        LivingEntity target = getTarget();
        if (!this.scripted && planeOf(target) != null) {
            setPhase(Phase.AIR);        // (they're up and away)
            return;
        }
        if (this.landingAhead && !this.overshooting && target != null && this.landAt != null && horizontal(this.landAt) > 25.0) {
            this.landAt = aheadOf(target);      // (in front of it as it goes, until it's nearly down)
        }
        if (this.landAt == null) {
            Vec3 c = target != null ? target.position() : position();
            Vec3 toUs = position().subtract(c).multiply(1.0, 0.0, 1.0);
            toUs = toUs.lengthSqr() > 1.0 ? toUs.normalize() : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
            Vec3 spot = target != null ? c.add(toUs.scale(45.0)) : c.add(Vec3.directionFromRotation(0.0F, getYRot()).scale(40.0));
            this.landAt = onGround(spot);
        }
        double d = horizontal(this.landAt);
        double f = speedFactor();
        double ground = landAt(position());
        double height = getY() - ground;
        if (height < 16.0 && this.phaseTicks % 4 == 0 && !Config.GHIDORAH_BODY_BREAKS.get()) {
            treadDown(level);       // (down through whatever's built there)
        }
        this.entityData.set(DATA_GLIDE, true);
        if (d > (this.landingAhead ? 15.0 : 25.0)) {
            steer(new Vec3(this.landAt.x, this.landAt.y + Math.max(6.0, Math.min(CIRCLE_HEIGHT, d * 0.35)), this.landAt.z),
                    flightSpeed() * Mth.clamp(d / 80.0, 0.45, 1.0));
        } else if (this.landingAhead) {
            // down onto its spot in front of what it's after: on to it as it comes down, to arrive there as it lands
            if (target != null && !this.overshooting) {
                faceTowards(target.position(), 5.0F);
            }
            double descent = Math.min(0.9 * Math.max(0.6, f), 0.1 + height * 0.05);
            if (target != null && !this.overshooting && height < 9.0 && this.hung < HANGS
                    && Math.abs(Mth.wrapDegrees(yawTo(target.position()) - getYRot())) > 15.0F) {
                descent = 0.05;         // (held on its wings till it's come round to face it, or a moment at most)
                this.hung++;
            }
            Vec3 to = this.landAt.subtract(position()).multiply(1.0, 0.0, 1.0);
            Vec3 h = to.scale(1.0 / Math.max(1.0, height / descent));
            this.turning = 0.0F;
            this.rising = -descent;
            if (h.length() > flightSpeed()) {
                h = h.normalize().scale(flightSpeed());
            }
            setDeltaMovement(h.x, -descent, h.z);
            bank(0.0F, -8.0F);
        } else {
            if (target != null) {
                faceTowards(target.position(), 2.0F);
            }
            Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(0.25 * f * Mth.clamp(d / 25.0, 0.0, 1.0));
            setDeltaMovement(fwd.x, -Math.min(0.9 * Math.max(0.6, f), 0.1 + height * 0.05), fwd.z);
            bank(0.0F, -8.0F);
        }
        if (height <= 0.6 || this.phaseTicks > 600) {
            double hard = Mth.clamp(this.sunk + getDeltaMovement().horizontalDistance() * 0.4, 0.0, 1.0);
            boolean onThem = this.landingAhead && target != null;
            setPos(getX(), ground, getZ());
            setDeltaMovement(Vec3.ZERO);
            setPhase(Phase.LANDING);
            treadDown(level);
            if (Config.GHIDORAH_LANDING_BREAKS.get()) {
                // each foot, as far round as it's come down hard: settling, landing, or down on what it's after
                double r = onThem ? Mth.lerp(hard, 8.0, 12.0) : target != null ? Mth.lerp(hard, 5.0, 8.0) : Mth.lerp(hard, 3.0, 5.0);
                this.body.strike(place("sole_r"), r, r * 1.5, 6);
                this.body.strike(place("sole_l"), r, r * 1.5, 6);
            }
            landingStomp(level);
            this.landingAhead = false;
            this.recovering = this.overshooting ? 30 : 0;      // (past them: a moment to get its feet under it)
            this.overshooting = false;
        }
    }

    /**
     * Coming down with a stomp: the ground shakes, dust and what's loose round it thrown up; what's right under it hurt
     * (LANDING_STOMP_HURT), what's further (out to LANDING_STOMP_PUSH: a player it's come down in front of) pushed back.
     */
    private void landingStomp(ServerLevel level) {
        Vec3 at = position();
        sound(ModSounds.GODZILLA_STOMP.get(), at, 25.0F, 0.7F);
        ModNetwork.shake(level, at, 140.0, 1.8F, 1.0F);
        for (Entity e : struck(level, at, LANDING_STOMP_PUSH)) {
            double d = e.position().subtract(at).horizontalDistance();
            if (d < LANDING_STOMP_HURT) {
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this), STOMP_DAMAGE * 0.5F);
                this.body.hit(e);
            }
            fling(e, at, 1.4 * (1.0 - d / LANDING_STOMP_PUSH * 0.7), 0.5 * (1.0 - d / LANDING_STOMP_PUSH * 0.7));
        }
        dust(level, at, 18.0, 70);
    }

    private void tickLanding(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
        if (this.phaseTicks >= LAND_TICKS) {
            setPhase(Phase.GROUND);
            this.stayFor = 360 + this.random.nextInt(300);
            this.roarCooldown = Math.min(this.roarCooldown, 10);
        }
    }

    // ---- brought down at half its health
    private void tickDescent(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        // its wings failing it: a while of lurching on and sinking, then down
        int t = this.phaseTicks;
        double still = t < FALTER_TICKS ? 0.985 : 0.96;
        setDeltaMovement(v.x * still, t < FALTER_TICKS ? Math.max(v.y - 0.02, -0.35) + 0.12 * Mth.sin(t * 0.35F) : Math.max(v.y - 0.06, -1.5), v.z * still);
        float worse = Math.min(1.0F, t / (float) FALTER_TICKS);
        this.entityData.set(DATA_ROLL, (6.0F + 16.0F * worse) * Mth.sin(t * 0.19F) + 6.0F * worse * Mth.sin(t * 0.43F));
        this.entityData.set(DATA_PITCH, 4.0F + 24.0F * worse * worse + 5.0F * Mth.sin(t * 0.27F));
        double land = landAt(position());
        BlockPos under = BlockPos.containing(getX(), getY() - 1.0, getZ());
        boolean stopped = getY() > land && !level.getBlockState(under).getCollisionShape(level, under).isEmpty()
                && !Destruction.canBreak(level, under, level.getBlockState(under), this);      // (something nothing breaks)
        if (stopped || isInWater() || getY() + getDeltaMovement().y < land + 0.6 || this.phaseTicks > 600) {
            this.slide = getDeltaMovement().multiply(0.7, 0.0, 0.7);
            if (!stopped && !isInWater()) {
                setPos(getX(), Math.max(land, getY() - 4.0), getZ());
            }
            touchDown(level);
            crash(level);
        }
    }

    /** How long its wings go on failing it before it drops (ticks). */
    private static final int FALTER_TICKS = 60;

    private void touchDown(ServerLevel level) {
        setPhase(Phase.STRUGGLE);         // (its 800 ticks from now: from when it hit the ground)
        setDeltaMovement(Vec3.ZERO);
        sound(SoundEvents.GENERIC_EXPLODE, position(), 25.0F, 0.5F);
        sound(struggleSound(), position(), 25.0F, 1.0F);
        ModNetwork.shake(level, position(), 160.0, 2.0F, 1.2F);
        dust(level, position(), 26.0, 120);
    }

    /** Out of the sky onto the ground: everything built round where it's come down smashed outward, a crater under it, what's near thrown back. */
    private void crash(ServerLevel level) {
        Vec3 at = position();
        double hard = Mth.clamp(this.sunk / 1.5, 0.0, 1.0);
        if (Config.GHIDORAH_LANDING_BREAKS.get() && breaksBlocks(level)) {
            double r = Mth.lerp(hard, CRASH_LEAST, CRASH_MOST);
            this.body.strike(at, r, r, 12);
            Destruction.crater(level, this, at, 8.0, 3);
        }
        for (Entity e : struck(level, at, CRASH_PUSH)) {
            double d = e.position().subtract(at).horizontalDistance();
            if (d < CRASH_HURT) {
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this), STOMP_DAMAGE);
                this.body.hit(e);
            }
            fling(e, at, 2.0 * (1.0 - d / CRASH_PUSH * 0.8), 0.7 * (1.0 - d / CRASH_PUSH * 0.7));
        }
        ModNetwork.shake(level, at, 200.0, (float) (2.0 + hard), 1.5F);
    }

    /** Crashing: how far round it smashes what's built, hurts what's there, and throws back the rest (blocks). */
    private static final double CRASH_LEAST = 15.0;
    private static final double CRASH_MOST = 22.0;
    private static final double CRASH_HURT = 8.0;
    private static final double CRASH_PUSH = 24.0;

    private void tickStruggle(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(this.slide.x, v.y, this.slide.z);
        this.slide = this.slide.lengthSqr() < 0.0025 ? Vec3.ZERO : this.slide.scale(0.86);
        if (this.phaseTicks % 60 == 20) {
            sound(struggleSound(), mouth(), 14.0F, 1.0F);
        }
        if (this.phaseTicks == 744) {
            sound(ModSounds.KING_GHIDORAH_WING_SPREAD.get(), position().add(0.0, 16.0, 0.0), 16.0F, 0.9F);
        }
        if (this.phaseTicks >= STRUGGLE_TICKS) {
            setPhase(Phase.RECOVER);
            float healed = Math.min(getMaxHealth(), Math.max(getHealth(), getMaxHealth() * 0.5F) + getMaxHealth() * RECOVER_HEAL);
            setHealth(healed);
            if (healed > getMaxHealth() * 0.5F) {
                this.armed = true;
            }
        }
    }

    private void tickRecover(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
        if (this.phaseTicks == 30) {
            sound(ModSounds.GHIDORAH_ROAR.get(), mouth(), 25.0F, 1.0F);
        }
        if (this.phaseTicks >= RECOVER_TICKS) {
            // up again: everything hurts it again (half its health brings it down again), and off it flies
            setImmune(false);
            setPhase(Phase.TAKEOFF);
        }
    }

    // ---- its attacks
    private void tickAction(ServerLevel level) {
        int t = this.actionTicks;
        switch (this.action) {
            case ACTION_AIR_BITE -> {
                airBite(level, t);
                if (t >= AIR_BITE_TICKS) {
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_LIGHTNING -> {
                Entity plane = this.phase == Phase.AIR && !this.scripted && Config.GHIDORAH_LEADS.get() ? planeOf(getTarget()) : null;
                if (plane != null) {
                    aimRay(level, plane, t);
                }
                if (t == LIGHTNING_FIRE_TICK - LIGHTNING_COMMIT && getTarget() != null && onFoot(getTarget())) {
                    // (at a player on foot, where they'd be if they kept on: it doesn't swing after them once it's drawn)
                    this.aim = aimAt(mouth(), getTarget()).add(this.trackedGoing.scale(LIGHTNING_COMMIT));
                }
                if (t == LIGHTNING_FIRE_TICK) {
                    fireLightning(level);
                }
                if (t >= LIGHTNING_TICKS) {
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_BITE -> {
                if (Math.abs(t - BITE_TICK) <= 1) {
                    bite(level);
                }
                if (t >= BITE_TICKS) {
                    this.recovering = this.bitten.isEmpty() ? MISSED_TICKS : 0;
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_STOMP -> {
                if (t == STOMP_TICK) {
                    stomp(level);
                }
                if (t >= STOMP_TICKS) {
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_THREAT -> {
                if (t == 5 || t == 13) {
                    sound(inTurn(ModSounds.GHIDORAH_IDLE, this.idleTurns++), mouth(), 16.0F, 1.25F);
                }
                if (t >= THREAT_TICKS) {
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_ROAR -> {
                if (t == 14) {
                    sound(ModSounds.GHIDORAH_ROAR.get(), mouth(), 30.0F, 1.0F);
                }
                if (t >= ROAR_TICKS) {
                    setAction(ACTION_NONE);
                    if (this.roarThenFly) {
                        // (out of its meteor: its roar over, up and away)
                        this.roarThenFly = false;
                        takeOff();
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Where its mouth is from where it is, flying so. */
    Vec3 mouthFrom(float pitch, float roll) {
        return ModelPoses.world(Vec3.ZERO, getYRot(), WyvernPose.tilted(new Vec3(-MOUTH_FLYING.x, MOUTH_FLYING.y, MOUTH_FLYING.z), pitch, roll));
    }

    /** How far its nose is down (degrees), going {@code up} and {@code on} (blocks a tick). */
    static float pitchOf(double up, double on) {
        return (float) Mth.clamp(-Math.atan2(up, Math.max(0.2, on)) * Mth.RAD_TO_DEG, -28.0, 60.0);
    }

    /** Where its mouth is now (as it fires: standing or flying). */
    public Vec3 mouth() {
        if (!isAirborne() && this.phase != Phase.AIR) {
            return position().add(local(MOUTH_STANDING));
        }
        return position().add(mouthFrom(getFlightPitch(), getRoll()));
    }

    /**
     * Its lightning: a ray from its mouth the way its head is turned (at what it's after, or straight ahead), to the
     * first thing or block in its way; an explosion there (breaking blocks only as mobGriefing allows), what it hit hurt
     * too; the beam drawn to it (GhidorahRenderer).
     */
    private void fireLightning(ServerLevel level) {
        Vec3 from = mouth();
        LivingEntity target = getTarget();
        Vec3 dir = this.ray != null ? this.ray : target != null ? (this.aim != null ? this.aim : aimAt(from, target)).subtract(from).normalize()
                : Vec3.directionFromRotation(this.phase == Phase.AIR ? 30.0F : 15.0F, getYRot());
        BeamPath.Strike strike = lightningStrike(level, from, dir);
        Vec3 impact = strike.at();
        this.entityData.set(DATA_BEAM_END, impact.toVector3f());
        this.entityData.set(DATA_BEAM_STRUCK, strike.struck());
        sound(SoundEvents.LIGHTNING_BOLT_THUNDER, from, 30.0F, 1.2F);
        if (!strike.struck()) {
            return;             // (nothing in its way: gone into the distance)
        }
        burst(level, impact);
        this.rayStruck = this.ray != null && target != null && Blasts.distanceSqrToBox(target.getRootVehicle().getBoundingBox(), impact) < 4.0;
    }

    /** Its lightning striking home: an explosion, and what's there hurt. */
    private void burst(ServerLevel level, Vec3 impact) {
        level.explode(this, impact.x, impact.y, impact.z, LIGHTNING_POWER, Level.ExplosionInteraction.MOB);
        for (LivingEntity e : Blasts.inBox(level, LivingEntity.class, new AABB(impact, impact).inflate(4.0), e -> e != this)) {
            e.hurt(damageSources().lightningBolt(), LIGHTNING_DAMAGE);
        }
        sound(SoundEvents.LIGHTNING_BOLT_IMPACT, impact, 20.0F, 0.8F);
    }

    /** How far off to a side its lightning goes from the way it's facing (degrees), and how fast it's brought round: gathering, and while it blazes. */
    private static final double RAY_WIDE = 60.0;
    private static final double RAY_GATHERING = 6.0;
    private static final double RAY_BLAZING = 1.2;

    /**
     * Its lightning at an aircraft: brought round, from straight ahead, to where that will be as it fires; and after it,
     * slowly, while it blazes. It strikes it once at the most; or, more often than not, goes by beside it (lightningTrue).
     */
    private void aimRay(ServerLevel level, Entity plane, int t) {
        int end = LIGHTNING_FIRE_TICK + LIGHTNING_FIRE_TICKS;
        if (t >= end) {
            return;
        }
        Vec3 from = mouth();
        Vec3 ahead = Vec3.directionFromRotation(getFlightPitch(), getYRot());
        if (this.ray == null) {
            this.ray = ahead;
            LivingEntity target = getTarget();
            if (target != null && !lightningTrue(target)) {
                this.misjudged = lightningAim(from, target, false).subtract(target.position());
            }
        }
        Vec3 want = plane.getBoundingBox().getCenter().add(this.trackedGoing.scale(Math.max(0, LIGHTNING_FIRE_TICK - t)))
                .add(this.misjudged == null ? Vec3.ZERO : this.misjudged).subtract(from).normalize();
        if (Math.acos(Mth.clamp(want.dot(ahead), -1.0, 1.0)) * Mth.RAD_TO_DEG < RAY_WIDE) {
            double off = Math.acos(Mth.clamp(want.dot(this.ray), -1.0, 1.0)) * Mth.RAD_TO_DEG;
            // (one that's to miss keeps beside it: it can't be flown into)
            double most = t <= LIGHTNING_FIRE_TICK || this.misjudged != null ? RAY_GATHERING : RAY_BLAZING;
            this.ray = off <= most ? want : this.ray.lerp(want, most / off).normalize();
        }
        if (t <= LIGHTNING_FIRE_TICK) {
            return;
        }
        BeamPath.Strike strike = lightningStrike(level, from, this.ray);
        this.entityData.set(DATA_BEAM_END, strike.at().toVector3f());
        this.entityData.set(DATA_BEAM_STRUCK, strike.struck());
        boolean there = strike.struck() && Blasts.distanceSqrToBox(plane.getBoundingBox(), strike.at()) < 4.0;
        if (there && !this.rayStruck) {
            this.rayStruck = true;
            burst(level, strike.at());
        }
    }

    /**
     * Where its lightning from {@code from} at {@code target} is aimed, on the ground or from the air alike: true, or
     * (now and then: lightningTrue) to miss them (lightningAim).
     */
    public Vec3 aimAt(Vec3 from, LivingEntity target) {
        return lightningAim(from, target, lightningTrue(target));
    }

    /** Whether its next lightning at {@code target} is to strike: LIGHTNING_AT_AIRCRAFT of it at anyone in an aircraft, else as any attack (aimsTrue). */
    public boolean lightningTrue(LivingEntity target) {
        return GhidorahHunt.isAircraft(target.getRootVehicle()) ? this.random.nextDouble() < LIGHTNING_AT_AIRCRAFT : aimsTrue(target);
    }

    /**
     * Where its lightning from {@code from} is aimed: at the middle of {@code target}, or, to miss it, the ground beside
     * its feet, off to one side across the line of fire ({@link #LIGHTNING_MISS_MIN} to {@link #LIGHTNING_MISS_MAX}
     * blocks): the beam comes down past it, and strikes there. (On the ground or from the air alike: fireLightning.)
     */
    public Vec3 lightningAim(Vec3 from, LivingEntity target, boolean hit) {
        Vec3 middle = target.getBoundingBox().getCenter();
        if (hit) {
            return middle;
        }
        Vec3 along = middle.subtract(from).multiply(1.0, 0.0, 1.0);
        along = along.lengthSqr() < 1.0e-6 ? Vec3.directionFromRotation(0.0F, getYRot()) : along.normalize();
        Vec3 side = new Vec3(-along.z, 0.0, along.x).scale(this.random.nextBoolean() ? 1.0 : -1.0);
        double off = LIGHTNING_MISS_MIN + this.random.nextDouble() * (LIGHTNING_MISS_MAX - LIGHTNING_MISS_MIN)
                + (target.isPassenger() ? target.getRootVehicle().getBbWidth() * 0.5 : 0.0);        // (clear of its wings)
        // (the ground beside their feet, off to one side across the line of fire: the beam comes down there, past them)
        return target.position().add(side.scale(off));
    }

    /** Where a ray from {@code from} along {@code dir} first meets something: an entity (not it) or a block. */
    public Vec3 lightningHit(ServerLevel level, Vec3 from, Vec3 dir) {
        return lightningStrike(level, from, dir).at();
    }

    private BeamPath.Strike lightningStrike(ServerLevel level, Vec3 from, Vec3 dir) {
        BlockHitResult block = BeamPath.cast(level, this, from, dir, BeamPath.REACH);
        Vec3 end = block.getLocation();
        // (looking well below its path too: the game files a creature under where its feet are, and Godzilla is tall)
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, this, from, end,
                new AABB(from, end).inflate(2.0).expandTowards(0.0, -LightningRodSpearEntity.TALL, 0.0),
                e -> e != this && !e.isSpectator() && e.isPickable() && !(e instanceof LightningRodSpearEntity));
        return new BeamPath.Strike(hit != null ? hit.getLocation() : end, hit != null || block.getType() != HitResult.Type.MISS);
    }

    /** Its bite: as its jaws close, what's between them (where they're drawn: WyvernPose), once each. */
    private void bite(ServerLevel level) {
        Vec3 jaw = jaws();
        if (this.actionTicks == BITE_TICK) {
            sound(ModSounds.GHIDORAH_BITE.get(), jaw, 20.0F, 1.0F);
        }
        for (Entity e : biteVictims(level)) {
            if (this.bitten.add(e)) {
                e.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
                fling(e, position(), 1.2, 0.5);
            }
        }
    }

    /** How hard its jaws are on an aircraft: a Shinden's shaken (its second bite of the same one brings it down), an Emily's holed (blocks of health). */
    private static final float AIR_BITE_SHINDEN = 3.0F;
    private static final float AIR_BITE_SHINDEN_AGAIN = 5.0F;
    private static final float AIR_BITE_EMILY = 60.0F;
    private static final float AIR_BITE_OTHER = 15.0F;

    /** Its bite in the air: as its jaws shut, the aircraft it's after, if they're really on it (all of it: an Emily's every part), once. */
    private void airBite(ServerLevel level, int t) {
        if (t == AIR_BITE_TICK) {
            sound(ModSounds.GHIDORAH_BITE.get(), airJaws(t / 20.0), 20.0F, 1.0F);
        }
        LivingEntity target = getTarget();
        Entity plane = target == null ? null : target.getRootVehicle();
        if (Math.abs(t - AIR_BITE_TICK) > 2 || plane == null || plane == target || !GhidorahHunt.isAircraft(plane) || !this.bitten.isEmpty()) {
            return;
        }
        Vec3 now = airJaws(t / 20.0);
        // (since last tick, as the aircraft sees it: both have moved on meanwhile)
        Vec3 was = airJaws((t - 1) / 20.0).subtract(getDeltaMovement()).add(this.trackedGoing);
        double r = Config.GHIDORAH_BITE_RADIUS.get();
        List<AABB> boxes = plane instanceof EmilyEntity e ? Arrays.stream(e.getParts()).map(Entity::getBoundingBox).toList() : List.of(plane.getBoundingBox());
        for (int s = 0; s <= 4; s++) {
            Vec3 jaw = was.lerp(now, s / 4.0);
            for (AABB box : boxes) {
                if (Blasts.distanceSqrToBox(box, jaw) <= r * r && open(level, jaw, box.getCenter())) {
                    this.bitten.add(plane);
                    boolean again = !this.mauled.add(plane.getUUID());
                    plane.hurt(damageSources().mobAttack(this), plane instanceof ShindenEntity ? again ? AIR_BITE_SHINDEN_AGAIN : AIR_BITE_SHINDEN
                            : plane instanceof EmilyEntity ? AIR_BITE_EMILY : AIR_BITE_OTHER);
                    far(level, ParticleTypes.CRIT, jaw, 40, 2.5, 0.6);
                    far(level, ParticleTypes.LARGE_SMOKE, jaw, 12, 1.5, 0.05);
                    ModNetwork.shake(level, jaw, 48.0, 1.4F, 0.5F);
                    return;
                }
            }
        }
    }

    /** Where its jaws are now, in its bite. */
    public Vec3 jaws() {
        return WyvernPose.jaws(position(), getYRot(), this.actionTicks / 20.0);
    }

    /** What its bite would catch now: whatever's within ghidorahBiteRadius of its jaws, with no wall between it and them. */
    public List<Entity> biteVictims(ServerLevel level) {
        double r = Config.GHIDORAH_BITE_RADIUS.get();
        Vec3 jaw = jaws();
        Vec3 throat = position().add(local(new Vec3(0.0, 14.0, 20.0)));
        return Blasts.inBox(level, Entity.class, new AABB(jaw, jaw).inflate(r), e -> strikes(e) && Blasts.distanceSqrToBox(e.getBoundingBox(), jaw) <= r * r
                && (open(level, throat, e.getBoundingBox().getCenter()) || open(level, throat, e.getEyePosition())));
    }

    /** What its attacks land on: creatures, and what's driven or sailed (its crew safe in it: it's that that's hit, not them). */
    private boolean strikes(Entity e) {
        if (e == this || !e.isAlive() || e.isSpectator()) {
            return false;
        }
        return AntiGravityFieldEntity.isVehicle(e)
                || e instanceof LivingEntity && (e.getVehicle() == null || e.getVehicle() instanceof LivingEntity);
    }

    /** Nothing solid between two places. */
    private boolean open(ServerLevel level, Vec3 a, Vec3 b) {
        return level.clip(new net.minecraft.world.level.ClipContext(a, b, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** What its foot coming down at {@code at} reaches, out to {@code reach}: not what's a floor below it, nor up on something. */
    private List<Entity> struck(ServerLevel level, Vec3 at, double reach) {
        return Blasts.inBox(level, Entity.class, new AABB(at, at).inflate(reach, 6.0, reach), e -> {
            if (!strikes(e) || e.position().subtract(at).horizontalDistance() > reach || e.getY() - at.y > 6.0) {
                return false;
            }
            Vec3 c = e.getBoundingBox().getCenter();
            return Math.abs(c.y - at.y) < 3.0 || open(level, new Vec3(c.x, Math.max(at.y, c.y) + 1.0, c.z), c)
                    && (c.y > at.y || open(level, new Vec3(c.x, at.y + 1.0, c.z), c));
        });
    }

    static void fling(Entity e, Vec3 from, double out, double up) {
        Vec3 away = e.position().subtract(from).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() > 1.0E-6 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
        e.push(away.x * out, up, away.z * out);
        e.hurtMarked = true;
    }

    /** Its stomp's damage {@code d} blocks from its foot, as a share of its worst: less and less, in rings, to STOMP_RADIUS. */
    public static float stompShare(double d) {
        return d <= 4.0 ? 1.0F : d <= 7.0 ? 0.6F : d <= STOMP_RADIUS ? 0.27F : 0.0F;
    }

    /** Its stomp: round its right foot as it comes down, everything knocked flying, debris thrown up. */
    private void stomp(ServerLevel level) {
        Vec3 foot = position().add(local(STOMP_FOOT));
        sound(ModSounds.GODZILLA_STOMP.get(), foot, 25.0F, 0.8F);
        ModNetwork.shake(level, foot, 120.0, 1.6F, 0.8F);
        boolean any = false;
        for (Entity e : struck(level, foot, STOMP_PUSH)) {
            double d = e.position().subtract(foot).horizontalDistance();
            float share = stompShare(d);
            if (share > 0.0F) {
                any = true;
                this.body.hit(e);
                // (a villager, a golem: flat)
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this),
                        treadsOn(e) ? Math.max(STOMP_DAMAGE, ((LivingEntity) e).getMaxHealth() * 5.0F) : STOMP_DAMAGE * share);
            }
            fling(e, foot, 0.8 + 1.8 * share, 0.3 + 0.6 * share);
        }
        if (!any && !this.scripted) {
            this.recovering = MISSED_TICKS;
        }
        dust(level, foot, STOMP_DUST, 60);
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            // the ground round its foot thrown up
            for (int i = 0; i < 8; i++) {
                double a = this.random.nextDouble() * Math.PI * 2;
                double r = 4.0 + this.random.nextDouble() * 8.0;
                BlockPos top = BlockPos.containing(foot.x + Math.cos(a) * r, 0, foot.z + Math.sin(a) * r);
                BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, top).below();
                BlockState state = level.getBlockState(p);
                if (state.isAir() || level.getBlockEntity(p) != null || !state.getFluidState().isEmpty()
                        || !Destruction.canBreak(level, p, state, this)) {
                    continue;
                }
                FallingBlockEntity chunk = FallingBlockEntity.fall(level, p, state);
                chunk.setDeltaMovement(Math.cos(a) * 0.5, 0.8 + this.random.nextDouble() * 0.5, Math.sin(a) * 0.5);
                chunk.hurtMarked = true;
            }
        }
    }

    private void dust(ServerLevel level, Vec3 at, double radius, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(at).below());
        ParticleOptions bits = new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState() : ground);
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            double r = radius * (0.6 + 0.4 * this.random.nextDouble());
            Vec3 p = at.add(Math.cos(a) * r, 0.5, Math.sin(a) * r);
            far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 1, 0.5, 0.02);
            far(level, bits, p, 3, 1.0, 0.2);
        }
    }

    private void far(ServerLevel level, ParticleOptions type, Vec3 p, int count, double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, type, true, p.x, p.y, p.z, count, spread, spread * 0.5, spread, speed);
        }
    }

    // ------------------------------------------------------------------ steering

    /**
     * Flying to {@code way}: up to {@code speed} and down from it over some seconds; banked into a turn before it's come
     * round (its wings turn it), a hard one costing it height; levelling out, climbing and diving by degrees.
     */
    private void steer(Vec3 way, double speed) {
        double f = Math.max(0.5, speedFactor());
        float want = Mth.clamp(Mth.wrapDegrees(yawTo(way) - getYRot()) * 0.12F, -TURN_RATE, TURN_RATE);
        this.turning += (want - this.turning) * 0.18F;
        setYawAll(getYRot() + (float) (this.turning * f));
        double pace = speed / flightSpeed();
        this.pace += Mth.clamp(pace - this.pace, -1.0 / FLY_SLOW, 1.0 / FLY_GATHER);
        float over = Config.GHIDORAH_BANK.get().floatValue();
        float roll = Mth.clamp(want * 15.0F, -over, over);
        double climb = Mth.clamp((way.y - getY()) * 0.05, -1.1, 0.9);
        climb -= Math.max(0.0, Math.abs(getRoll()) - 32.0) / 20.0 * 0.3;
        this.rising += (climb - this.rising) * 0.12;
        double go = flightSpeed() * this.pace;
        double up = this.rising * Math.max(0.6, speedFactor());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(go);
        setDeltaMovement(fwd.x, up, fwd.z);
        bank(roll, (float) Mth.clamp(-Math.atan2(up, Math.max(0.2, go)) * Mth.RAD_TO_DEG, -28.0, 60.0));
    }

    private void bank(float roll, float pitch) {
        this.entityData.set(DATA_ROLL, Mth.lerp(0.13F, getRoll(), roll));
        this.entityData.set(DATA_PITCH, Mth.lerp(0.1F, getFlightPitch(), pitch));
    }

    private void faceTowards(Vec3 p, float rate) {
        setYawAll(Mth.approachDegrees(getYRot(), yawTo(p), rate));
    }

    private void setYawAll(float yaw) {
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw + this.gazeYaw;
    }

    float yawTo(Vec3 p) {
        return (float) (Mth.atan2(p.z - getZ(), p.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private double horizontal(Vec3 p) {
        double dx = p.x - getX();
        double dz = p.z - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private Vec3 onGround(Vec3 p) {
        return new Vec3(p.x, landAt(p), p.z);
    }

    /** Where its feet come down there: on the land under a house or a tree, not on its roof (unless it's to break nothing). */
    double landAt(Vec3 p) {
        int top = (int) groundAt(p);
        BlockPos at = BlockPos.containing(p.x, top - 1, p.z);
        if (!(level() instanceof ServerLevel level) || !breaksBlocks(level) || !level.getFluidState(at).isEmpty()) {
            return top;
        }
        int land = Destruction.landUnder(level, at.getX(), at.getZ(), top);
        return land == Integer.MIN_VALUE ? top : Math.min(top, land + 1);
    }

    private boolean breaksBlocks(ServerLevel level) {
        return Config.GODZILLA_BREAKS_BLOCKS.get() && net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(level, this);
    }

    double groundAt(Vec3 p) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
    }

    /** A point given as (left, up, ahead of it), in the world (relative to it). */
    public Vec3 local(Vec3 l) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        double c = Mth.cos(yaw);
        double s = Mth.sin(yaw);
        return new Vec3(l.x * c - l.z * s, l.y, l.x * s + l.z * c);
    }

    private void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------------ half its health, and arrows and guns

    /** How many blows of a plane it'd take. */
    public static final float PLANE_HITS = 15.0F;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) {
            return false;
        }
        boolean forced = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (isDeadOrDying()) {
            // its corpse: nothing harms it (/kill clears it away)
            if (forced) {
                endRitual();
                discard();
            }
            return false;
        }
        if (inMeteor() && !forced) {
            return false;       // (in its meteor)
        }
        if (this.immune && !forced && isShot(source)) {
            return false;
        }
        if (source.is(ModDamageTypes.TANK_SHELL) || source.is(ModDamageTypes.TAKAO_SHELL)) {
            this.invulnerableTime = 0;      // (a tank's shell: a 500th of its health each, every one of them: TankShellEntity)
        }
        if (source.getDirectEntity() instanceof ShindenEntity || source.getDirectEntity() instanceof EmilyEntity) {
            // a plane's guns, or a plane flown into it: a fifteenth of its health, however hard
            amount = getMaxHealth() / PLANE_HITS;
            if (source.is(ModDamageTypes.NAVAL_MINE)) {
                this.invulnerableTime = 0;      // (crashed just after a burst of its guns: both count; its explosion after that's the same blow)
            }
        }
        this.incoming = source;
        try {
            boolean hurt = super.hurt(source, amount);
            if (hurt && source.getEntity() instanceof Player p && isPrey(p)) {
                // a player's hit it (claws, arrows, the spear, anything): it's after them now, above all
                this.focus = p.getUUID();
                setTarget(p);
            }
            if (hurt && (this.stung += amount) > getMaxHealth() * 0.08F && !this.scripted && this.phase == Phase.GROUND) {
                // (stung once too often)
                this.stung = 0.0F;
                if (!failing()) {
                    setMood(Mood.AGITATED);
                }
            }
            return hurt;
        } finally {
            this.incoming = null;
        }
    }

    /**
     * Whether a hit is an arrow or a gun's: any projectile (the game's damage types tagged so, anything that's a
     * Projectile), this mod's guns (the Torrid, the Shinsei Maru's machine gun), other mods' guns (damage types named
     * for bullets, guns or shots; and whatever's fired at it: a hit that came from something other than whoever fired
     * it, not a living thing and not an explosion). Not the Lightning Rod Spear, whose hits are its own.
     */
    public static boolean isShot(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof LightningRodSpearEntity) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(ModDamageTypes.TORRID) || source.is(ModDamageTypes.MACHINE_GUN)) {
            return true;
        }
        if (direct instanceof Projectile) {
            return true;
        }
        ResourceLocation id = source.typeHolder().unwrapKey().map(ResourceKey::location).orElse(null);
        if (id != null) {
            String path = id.getPath();
            for (String word : SHOT_WORDS) {
                if (path.contains(word)) {
                    return true;
                }
            }
        }
        return direct != null && direct != source.getEntity() && !(direct instanceof LivingEntity)
                && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.DAMAGES_HELMET);
    }

    private static final String[] SHOT_WORDS = {"bullet", "gun", "shot", "projectile", "firearm", "ballistic", "arrow", "bolt_"};

    /** Half its health stops the blow that crosses it, exactly there: it's brought down, and shots can't hurt it after. */
    @Override
    public void setHealth(float health) {
        float half = getMaxHealth() * 0.5F;
        if (this.armed && !level().isClientSide && getHealth() > half && health <= half
                && (this.incoming == null || !this.incoming.is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            super.setHealth(half);
            broughtDown();
            return;
        }
        super.setHealth(health);
    }

    private void broughtDown() {
        this.armed = false;
        setImmune(true);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        sound(struggleSound(), mouth(), 30.0F, 1.0F);
        boolean up = isAirborne() || getY() - groundAt(position()) > 3.0;
        if (up) {
            // forced down out of the sky, struggling all the way
            Vec3 v = getDeltaMovement();
            setPhase(Phase.DESCENT);
            setDeltaMovement(v.x, Math.min(v.y, 0.0), v.z);
        } else {
            touchDown(level);
        }
    }

    private void setImmune(boolean immune) {
        this.immune = immune;
        this.entityData.set(DATA_IMMUNE, immune);
    }

    /**
     * Brought down: at half its health or below (the blow that brings it down stops at exactly half, and it's held there
     * as it struggles). The Lightning Rod Spear can finish it then.
     */
    public boolean atOrBelowHalf() {
        return isAlive() && !isDeadOrDying() && getHealth() <= getMaxHealth() * 0.5F;
    }

    /**
     * The Lightning Rod Spear has struck it: if it's (still) at half its health or below, it's executed, and its ritual
     * begins. True if it was.
     */
    public boolean spearHit(Entity spear, @Nullable Entity thrower) {
        if (!(level() instanceof ServerLevel level) || !atOrBelowHalf() || inMeteor()) {
            return false;
        }
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.LIGHTNING_ROD_SPEAR, spear, thrower);
        if (thrower instanceof Player player) {
            setLastHurtByPlayer(player);
        }
        super.setHealth(0.0F);
        die(source);
        return true;
    }

    // ------------------------------------------------------------------ its end: the ritual

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        setPhase(Phase.DEAD);
        setNoGravity(false);
        this.noPhysics = false;
        setTarget(null);
        scheduleRitual();
        holdChunk(level, true);
        sound(struggleSound(), position(), 30.0F, 0.8F);    // (its last cry: the pack has no death of its own)
    }

    /** Its ritual's strikes: 5 to 10, the first in a moment or two, the last a minute after it dies (chosen once). */
    private void scheduleRitual() {
        this.ritualTicks = 0;
        this.strikesDone = 0;
        this.transforming = transformsHere();
        this.entityData.set(DATA_TRANSFORMING, this.transforming);
        if (this.transforming) {
            this.strikes = TRANSFORMATION_STRIKES.clone();
            return;
        }
        int n = 5 + this.random.nextInt(6);
        int[] t = new int[n];
        t[0] = FIRST_STRIKE_MIN + this.random.nextInt(FIRST_STRIKE_MAX - FIRST_STRIKE_MIN + 1);
        t[n - 1] = RITUAL_TICKS;
        for (int i = 1; i < n - 1; i++) {
            t[i] = t[0] + 1 + this.random.nextInt(RITUAL_TICKS - t[0] - 1);
        }
        Arrays.sort(t, 1, n - 1);
        for (int i = 1; i < n - 1; i++) {
            t[i] = Math.max(t[i], t[i - 1] + 1);     // (no two at once)
        }
        this.strikes = t;
        this.strikesDone = 0;
        this.ritualTicks = 0;
    }

    /** The strikes' times (ticks after it died), as chosen (game tests). */
    public int[] ritualStrikes() {
        return this.strikes.clone();
    }

    public int ritualTicks() {
        return this.ritualTicks;
    }

    /** (game tests: on to a moment of its ritual) */
    public void setRitualTicks(int ticks) {
        this.ritualTicks = ticks;
        this.entityData.set(DATA_RITUAL_START, (int) (level().getGameTime() - ticks));
    }

    /** Whether its ritual turns it into King Ghidorah, in sight: he's what rises, and ghidorahTransformation. */
    private static boolean transformsHere() {
        return Config.GHIDORAH_TRANSFORMATION.get()
                && resurrectionType(Config.WYVERN_RESURRECTS_AS.get()) == ModEntities.KING_GHIDORAH.get();
    }

    /** (both sides) Whether its corpse is turning into King Ghidorah (drawn so: GhidorahTransformationRenderer). */
    public boolean isTransforming() {
        return this.entityData.get(DATA_TRANSFORMING) && isDeadOrDying();
    }

    /**
     * (both sides) How far into its transformation it is (its clip's seconds, 0 to 60, held a while as it lies still
     * first: transformationTime): by the game's clock from when its ritual
     * began, the same on every client (one who comes along halfway through sees it from there).
     */
    public float transformationSeconds(float partialTick) {
        float ticks = (float) (level().getGameTime() - this.entityData.get(DATA_RITUAL_START)) + partialTick;
        return Mth.clamp(transformationTime(ticks) / 20.0F, 0.0F, RITUAL_TICKS / 20.0F);
    }

    public boolean isRitualPending() {
        return isDeadOrDying() && !this.resurrected;
    }

    @Override
    protected void tickDeath() {
        // its corpse lies there, held, while the ritual runs (not gone in a second, as a mob's is)
        this.deathTime = Math.min(this.deathTime + 1, 60);
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
        if (level() instanceof ServerLevel level && !isRemoved()) {
            tickRitual(level);
        }
    }

    private void tickRitual(ServerLevel level) {
        if (this.resurrected) {
            return;
        }
        if (this.strikes.length == 0) {
            // (dead some other way than dying: its health set to nothing; its ritual all the same)
            scheduleRitual();
            holdChunk(level, true);
        }
        this.ritualTicks++;
        int start = (int) (level.getGameTime() - this.ritualTicks);
        if (this.entityData.get(DATA_RITUAL_START) != start) {
            this.entityData.set(DATA_RITUAL_START, start);
        }
        if (this.transforming) {
            if (this.ritualTicks >= TRANSFORMATION_BEGINS) {
                transformationTick(level, (int) transformationTime(this.ritualTicks));
            }
        }
        while (this.strikesDone < this.strikes.length && this.ritualTicks >= this.strikes[this.strikesDone]) {
            strike(level, this.strikesDone);
            this.strikesDone++;
        }
        if (this.strikes.length > 0 && this.strikesDone >= this.strikes.length
                && (this.ritualTicks == this.strikes[this.strikes.length - 1] || this.ritualTicks % RESURRECT_RETRY == 0)) {
            resurrect(level);
        }
    }

    /**
     * Its transformation's sounds and the ground shaking under it (ghidorahTransformationCameraShake), at each stage of
     * it (ticks into its own time: transformationTime): rumbling inside it as it lies there; his body bursting through its hide; each new neck
     * pushing out, and its cries; the left head's and right head's first snaps; its tail splitting; his spikes coming;
     * his wings; his getting up; his wings spreading; and his roar. (tools/make_transformation.py: when each happens.)
     */
    private void transformationTick(ServerLevel level, int tick) {
        Vec3 at = position().add(0.0, 8.0, 0.0);
        switch (tick) {
            case 200, 300 -> sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), at, 10.0F, 0.55F);
            case 360 -> {
                sound(ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), at, 10.0F, 0.8F);
                transformationShake(level, 0.45F, 2.0F);
            }
            case 440, 500 -> transformationShake(level, 0.3F, 1.2F);
            case 560 -> {
                sound(struggleSound(), at, 24.0F, 0.72F);
                transformationShake(level, 0.4F, 1.5F);
            }
            case 596 -> sound(ModSounds.GHIDORAH_STRUGGLE.get(1).get(), at, 24.0F, 0.66F);
            case 680 -> {
                sound(ModSounds.GHIDORAH_STRUGGLE.get(0).get(), at, 24.0F, 0.9F);
                sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), at, 10.0F, 0.7F);
            }
            case 746, 782 -> sound(ModSounds.KING_GHIDORAH_BITE.get(), at, 14.0F, tick == 746 ? 1.15F : 1.05F);
            case 760 -> {
                sound(ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), at, 12.0F, 0.7F);
                transformationShake(level, 0.5F, 2.0F);
            }
            case 860 -> sound(ModSounds.GHIDORAH_LIGHTNING_FIRE.get(), at, 14.0F, 0.8F);
            case 960 -> sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), at, 12.0F, 0.9F);
            case 1040 -> {
                sound(ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), at, 14.0F, 0.9F);
                sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), at, 12.0F, 0.7F);
                transformationShake(level, 0.6F, 3.0F);
            }
            case 1120 -> sound(ModSounds.KING_GHIDORAH_WING_SPREAD.get(), at, 16.0F, 1.0F);
            case 1146 -> {
                sound(ModSounds.KING_GHIDORAH_ENTRANCE_ROAR.get(), at.add(0.0, 30.0, 0.0), 30.0F, 1.0F);
                transformationShake(level, 0.9F, 2.6F);
            }
            default -> {
            }
        }
    }

    /** The ground shaking for those within 160 blocks (less the further off), as ghidorahTransformationCameraShake says. */
    private void transformationShake(ServerLevel level, float intensity, float seconds) {
        if (!Config.GHIDORAH_TRANSFORMATION_SHAKE.get()) {
            return;
        }
        float k = Config.GHIDORAH_TRANSFORMATION_SHAKE_INTENSITY.get().floatValue();
        if (k > 0.0F) {
            ModNetwork.shakeGrounded(level, position(), 160.0, intensity * k, seconds);
        }
    }

    /** Lightning onto its corpse (its wings and neck, by turns): thunder, and the flash over it. */
    private void strike(ServerLevel level, int k) {
        Vec3[] spots = {new Vec3(0.0, 4.0, 22.0), new Vec3(26.0, 2.0, 0.0), new Vec3(-26.0, 2.0, 0.0), new Vec3(0.0, 8.0, 4.0)};
        Vec3 at = position().add(local(spots[k % spots.length]));
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(at.x, at.y, at.z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 10000.0F, 0.8F + this.random.nextFloat() * 0.2F);
        this.entityData.set(DATA_FLASH, (int) level.getGameTime());
        if (this.transforming) {
            transformationShake(level, 0.35F, 1.0F);
        }
    }

    /** How many strikes there have been. */
    public int strikesDone() {
        return this.strikesDone;
    }

    /**
     * The last strike: the corpse goes, and what it raises stands there (ghidorahResurrectsAs): exactly one, ever, from
     * this corpse. If that isn't an entity in the game, the corpse waits, and says so (once each time it's wrong in a
     * new way), trying again every 5 s.
     */
    private void resurrect(ServerLevel level) {
        GhidorahEncounter encounter = GhidorahEncounter.get(level.getServer());
        if (encounter.raisedFrom(getUUID()) != null) {
            this.resurrected = true;        // (its ritual ended already: a copy of the corpse, loaded again)
            endRitual();
            discard();
            return;
        }
        String name = Config.WYVERN_RESURRECTS_AS.get();
        EntityType<?> type = resurrectionType(name);
        if (type == null) {
            if (!name.equals(this.pendingReported)) {
                this.pendingReported = name;
                GodzillaMinusOne.LOGGER.warn("Ghidorah's resurrection is waiting: ghidorahResurrectsAs is '{}', which isn't an entity in this game", name);
                Component msg = Component.translatable("entity.godzillaminusone.ghidorah.resurrection_pending", name);
                for (ServerPlayer p : level.players()) {
                    if (p.distanceToSqr(this) < 300.0 * 300.0) {
                        p.sendSystemMessage(msg);
                    }
                }
            }
            return;
        }
        Entity raised = type.create(level);
        if (raised == null) {
            return;
        }
        // (turned into him: facing as its corpse lay, which is how he was drawn as it ended, so he stands just there)
        boolean turned = this.transforming && type == ModEntities.KING_GHIDORAH.get();     // (not if he was changed meanwhile)
        float yaw = turned ? this.yBodyRot : getYRot();
        raised.moveTo(getX(), getY(), getZ(), yaw, 0.0F);
        if (raised instanceof Mob mob) {
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            mob.yBodyRotO = yaw;
            mob.yHeadRotO = yaw;
            mob.setPersistenceRequired();
        }
        this.resurrected = true;
        encounter.recordRisen(getUUID(), raised.getUUID());
        level.addFreshEntity(raised);
        if (!turned) {
            sound(ModSounds.GHIDORAH_ENTRANCE_ROAR.get(), position(), 30.0F, 1.0F);   // (turned into him, he's roared already)
        }
        if (raised instanceof KingGhidorahEntity king) {
            if (Config.STORM_AFTER_RISING.get()) {
                king.stormScript().rise();       // (he roars, and then a storm gathers over him: he's risen, he doesn't come in out of it)
            }
            king.seekVillage();             // (off to the nearest village, to destroy it)
        }
        endRitual();
        discard();
    }

    /** The entity type an id names, if it names one (not the registry's fallback). */
    @Nullable
    public static EntityType<?> resurrectionType(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id != null && ForgeRegistries.ENTITY_TYPES.containsKey(id) ? ForgeRegistries.ENTITY_TYPES.getValue(id) : null;
    }

    private void holdChunk(ServerLevel level, boolean hold) {
        if (hold == this.ritualChunkForced) {
            return;
        }
        this.ritualChunkForced = hold;
        level.setChunkForced(chunkPosition().x, chunkPosition().z, hold);
    }

    private void endRitual() {
        if (level() instanceof ServerLevel level) {
            holdChunk(level, false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) {
            endRitual();
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------------ a kaiju

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 600.0 * 600.0;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    /** Its idle sounds, in turn: in the air its flight idle roars, on the ground its idle growls (none while it's down). */
    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        if (isDeadOrDying() || inEntrance() || this.phase == Phase.STRUGGLE || this.phase == Phase.DESCENT) {
            return null;
        }
        return isAirborne() ? inTurn(ModSounds.GHIDORAH_FLIGHT_IDLE, this.flightIdleTurns++) : inTurn(ModSounds.GHIDORAH_IDLE, this.idleTurns++);
    }

    /** Hurt, it cries out as it struggles (its pack's pained sounds, in turn). */
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return struggleSound();
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;    // (die() cries out itself)
    }

    /**
     * One of a set of its sounds (its idle sounds, flight idle roars, steps, struggle), taken in turn: the first, the
     * second, ..., the first again; never the same one twice running.
     */
    public static SoundEvent inTurn(List<RegistryObject<SoundEvent>> set, int turn) {
        return set.get(Math.floorMod(turn, set.size())).get();
    }

    /**
     * How far it's really walked and turned since the last tick, on its feet: where they are in their stride
     * (animation.ghidorah.walk: 2.4 s round, its feet down at 0.6 s and 1.8 s), a step each time one comes down, its four
     * step sounds in turn.
     */
    private void walked() {
        double turned = Math.abs(Mth.wrapDegrees(getYRot() - this.walkedYaw)) * Mth.DEG_TO_RAD * TURN_ARM;
        this.walkedYaw = getYRot();
        if (this.phase != Phase.GROUND || turned > 2.0) {
            return;
        }
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
        double ahead = (getX() - this.xo) * fwd.x + (getZ() - this.zo) * fwd.z;
        double before = this.walkClock;
        this.walkClock += Mth.clamp((ahead < 0.0 ? Math.min(ahead, -turned) : Math.max(ahead, turned)) / WALK_SPEED, -8.0, 8.0);
        if (this.walkHold > 0 && Math.floor((this.walkClock + WALK_STEP_TICKS * 0.5) / WALK_STEP_TICKS)
                != Math.floor((before + WALK_STEP_TICKS * 0.5) / WALK_STEP_TICKS)) {
            sound(inTurn(ModSounds.GHIDORAH_STEP, this.stepTurns++), position(), this.mood == Mood.STALKING ? 6.0F : 12.0F, 1.0F);
        }
        if (this.tickCount % 4 == 0) {
            double round = 2.0 * WALK_STEP_TICKS;
            this.entityData.set(DATA_STRIDE_AT, (float) (this.walkClock - Math.floor(this.walkClock / round) * round));
        }
    }

    /** Where a place on it (WyvernPose) is now, as it's drawn. (The server's.) */
    Vec3 place(String point) {
        if (this.posedAt != this.tickCount || this.pose == null) {
            this.posedAt = this.tickCount;
            double t = this.phaseTicks / 20.0;
            double a = this.actionTicks / 20.0;
            this.pose = switch (this.phase) {
                case GROUND -> switch (this.action) {
                    case ACTION_LIGHTNING -> WyvernPose.of("lightning", a);
                    case ACTION_BITE -> WyvernPose.of("bite", a);
                    case ACTION_STOMP -> WyvernPose.of("stomp", a);
                    case ACTION_ROAR -> WyvernPose.of("roar", a);
                    case ACTION_THREAT -> WyvernPose.of("threat", a);
                    default -> walking() ? WyvernPose.of("walk", Math.floorMod((long) Math.floor(this.walkClock * 16.0), 2L * WALK_STEP_TICKS * 16L) / 320.0)
                            : WyvernPose.of("idle", 0.0);
                };
                case TAKEOFF -> WyvernPose.of("takeoff", t);
                case AIR -> this.action == ACTION_LIGHTNING ? WyvernPose.of("fly_lightning", a) : this.action == ACTION_AIR_BITE ? WyvernPose.of("fly_bite", a)
                        : WyvernPose.of(this.getDeltaMovement().y < -1.2 ? "fly_dive" : "fly_glide", 0.0);
                case APPROACH -> WyvernPose.of(getY() - groundAt(position()) < BRAKE_HEIGHT ? "fly_land" : "fly_glide", 0.0);
                case LANDING -> WyvernPose.of("land", t);
                case DESCENT -> WyvernPose.of("descent", t);
                case STRUGGLE -> WyvernPose.of("struggle", t);
                case RECOVER -> WyvernPose.of("recover", t);
                default -> WyvernPose.of("idle", 0.0);
            };
        }
        return ModelPoses.world(position(), getYRot(), tilt(this.pose.at(point, WyvernPose.SCALE)));
    }

    private Vec3 tilt(Vec3 p) {
        return isAirborne() ? WyvernPose.tilted(p, getFlightPitch(), getRoll()) : p;
    }

    /** Where its jaws are {@code seconds} into its bite in the air, it being where it is now. */
    Vec3 airJaws(double seconds) {
        return ModelPoses.world(position(), getYRot(), tilt(WyvernPose.jaws(WyvernPose.of("fly_bite", seconds))));
    }

    /** Ticks between its steps, walking (half its 2.4 s stride). */
    static final int WALK_STEP_TICKS = 24;
    /** How far out its feet go round as it turns on the spot (blocks). */
    private static final double TURN_ARM = 6.0;

    /** Its struggle sounds, the next in turn. */
    private SoundEvent struggleSound() {
        return inTurn(ModSounds.GHIDORAH_STRUGGLE, this.struggleTurns++);
    }

    @Override
    protected float getSoundVolume() {
        return 8.0F;
    }

    // ------------------------------------------------------------------ saved

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Phase", this.phase.name());
        tag.putInt("PhaseTicks", this.phaseTicks);
        tag.putInt("Action", this.action);
        tag.putInt("ActionTicks", this.actionTicks);
        tag.putBoolean("Armed", this.armed);
        tag.putBoolean("Immune", this.immune);
        tag.putBoolean("WantsEntrance", this.wantsEntrance);
        tag.putBoolean("Scripted", this.scripted);
        if (this.meteorId != null) {
            tag.putUUID("Meteor", this.meteorId);
        }
        if (this.destination != null) {
            tag.putDouble("DestinationX", this.destination.x);
            tag.putDouble("DestinationY", this.destination.y);
            tag.putDouble("DestinationZ", this.destination.z);
        }
        tag.putDouble("Cruise", this.cruise);
        tag.putBoolean("RoarThenFly", this.roarThenFly);
        if (this.anchor != null) {
            tag.putDouble("AnchorX", this.anchor.x);
            tag.putDouble("AnchorY", this.anchor.y);
            tag.putDouble("AnchorZ", this.anchor.z);
        }
        if (this.home != null) {
            tag.putDouble("HomeX", this.home.x);
            tag.putDouble("HomeY", this.home.y);
            tag.putDouble("HomeZ", this.home.z);
        }
        tag.putIntArray("RitualStrikes", this.strikes);
        tag.putInt("RitualStrikesDone", this.strikesDone);
        tag.putInt("RitualTicks", this.ritualTicks);
        tag.putBoolean("RitualChunk", this.ritualChunkForced);
        tag.putBoolean("Resurrected", this.resurrected);
        tag.putBoolean("Transforming", this.transforming);
        if (this.focus != null) {
            tag.putUUID("Focus", this.focus);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        // (its health read back as it was saved: not stopped at half on the way down from a new one's full health,
        // which would bring a corpse back to life, brought down, and one below half up to half)
        this.armed = false;
        super.readAdditionalSaveData(tag);
        this.focus = tag.hasUUID("Focus") ? tag.getUUID("Focus") : null;
        try {
            this.phase = Phase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException e) {
            this.phase = Phase.GROUND;
        }
        this.phaseTicks = tag.getInt("PhaseTicks");
        this.action = tag.getInt("Action");
        this.actionTicks = tag.getInt("ActionTicks");
        this.armed = tag.getBoolean("Armed");
        // (shots stopped only while it's down: one saved by an earlier version, up and immune ever after, is put right)
        this.immune = tag.getBoolean("Immune") && (this.phase == Phase.DESCENT || this.phase == Phase.STRUGGLE
                || this.phase == Phase.RECOVER || this.phase == Phase.DEAD);
        this.wantsEntrance = tag.getBoolean("WantsEntrance");
        this.scripted = tag.getBoolean("Scripted");
        this.meteorId = tag.hasUUID("Meteor") ? tag.getUUID("Meteor") : null;
        this.destination = tag.contains("DestinationX") ? new Vec3(tag.getDouble("DestinationX"), tag.getDouble("DestinationY"),
                tag.getDouble("DestinationZ")) : null;
        this.cruise = tag.contains("Cruise") ? tag.getDouble("Cruise") : 80.0;
        this.roarThenFly = tag.getBoolean("RoarThenFly");
        this.anchor = tag.contains("AnchorX") ? new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ")) : null;
        this.home = tag.contains("HomeX") ? new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ")) : null;
        this.strikes = tag.getIntArray("RitualStrikes");
        this.strikesDone = tag.getInt("RitualStrikesDone");
        this.ritualTicks = tag.getInt("RitualTicks");
        this.ritualChunkForced = tag.getBoolean("RitualChunk");
        this.resurrected = tag.getBoolean("Resurrected");
        this.transforming = tag.getBoolean("Transforming");
        if (this.transforming && !this.resurrected && !Arrays.equals(this.strikes, TRANSFORMATION_STRIKES)) {
            // (saved as it turned, by a version that kept other time: on from the same moment of it, by this one's)
            this.ritualTicks = ritualTickOf(this.ritualTicks);
            this.strikes = TRANSFORMATION_STRIKES.clone();
            this.strikesDone = (int) Arrays.stream(this.strikes).filter(s -> s <= this.ritualTicks).count();
        }
        this.entityData.set(DATA_TRANSFORMING, this.transforming);
        this.entityData.set(DATA_RITUAL_START, (int) (level().getGameTime() - this.ritualTicks));
        // (its phase and action sent on, as if they began when they did)
        long now = level().getGameTime();
        this.entityData.set(DATA_PHASE, this.phase.ordinal());
        this.entityData.set(DATA_PHASE_START, (int) (now - this.phaseTicks));
        this.entityData.set(DATA_ACTION, this.action);
        this.entityData.set(DATA_ACTION_START, (int) (now - this.actionTicks));
        this.entityData.set(DATA_IMMUNE, this.immune);
        boolean flying = this.phase == Phase.AIR || this.phase == Phase.APPROACH || this.phase == Phase.ENTRANCE
                || this.phase == Phase.BREAKOUT || this.phase == Phase.TAKEOFF && this.phaseTicks >= TAKEOFF_LIFT;
        setNoGravity(flying);
        this.noPhysics = flying || this.phase == Phase.DESCENT;
        if (hasCustomName()) {
            this.bossEvent.setName(getDisplayName());
        }
    }

    // ------------------------------------------------------------------ its animations

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new BreakoutClockController(this, "main", GROUND_TRANSITION, state -> {
            Phase phase = getPhase();
            int action = getAction();
            boolean airborne = phase == Phase.AIR || phase == Phase.APPROACH;
            // (coming in to land it goes on with the beat it's at)
            int stamp = airborne && action == ACTION_NONE ? -1 : phase.ordinal() * 31 + action * 7 + this.entityData.get(DATA_ACTION_START) * 131
                    + this.entityData.get(DATA_PHASE_START) * 17;
            boolean cut = false;
            if (stamp != this.animStamp) {
                this.animStamp = stamp;
                state.getController().forceAnimationReset();
                cut = action != ACTION_NONE || this.animAction != ACTION_NONE;
                this.animAction = action;
            }
            // (on the ground, and in and out of its moves, one clip's drawn going over into the next by GhidorahModel, the
            // new one begun at once; flying, GeckoLib's own blend from one of its flight's clips to another)
            state.getController().transitionLength(airborne && !cut ? FLIGHT_TRANSITION : 0);
            RawAnimation anim = switch (phase) {
                case ENTRANCE -> ENTRANCE;
                case BREAKOUT -> BREAKOUT;
                case TAKEOFF -> TAKEOFF;
                case AIR -> action == ACTION_LIGHTNING ? FLY_LIGHTNING : action == ACTION_AIR_BITE ? FLY_BITE : FLIGHT.get(this.rhythm.clip());
                case APPROACH -> FLIGHT.get(this.rhythm.clip());
                case LANDING -> LAND;
                case DESCENT -> DESCENT;
                case STRUGGLE -> switch (struggleStage(phaseAge(0.0F))) {
                    case 0 -> STRUGGLE;
                    case 1 -> STRUGGLE_WINGS;
                    case 2 -> STRUGGLE_SNAP;
                    case 3 -> STRUGGLE_GATHER;
                    case 4 -> STRUGGLE_RISE;
                    default -> STRUGGLE_SPREAD;
                };
                case RECOVER -> RECOVER;
                case DEAD -> DEATH;
                case GROUND -> switch (action) {
                    case ACTION_LIGHTNING -> LIGHTNING;
                    case ACTION_BITE -> BITE;
                    case ACTION_STOMP -> STOMP;
                    case ACTION_ROAR -> ROAR;
                    case ACTION_THREAT -> THREAT;
                    default -> walking() ? WALK : IDLE;
                };
            };
            return state.setAndContinue(anim);
        }));
    }

    /**
     * Plays its breakout where the server is in it (its phase's clock: the same on every client), so a player who comes
     * to watch it halfway through sees it from there, as the meteor round it is (GhidorahMeteor tears its rock away by
     * the same clock); everything else as GeckoLib does.
     */
    static final class BreakoutClockController extends AnimationController<GhidorahEntity> {
        BreakoutClockController(GhidorahEntity animatable, String name, int transition, AnimationStateHandler<GhidorahEntity> handler) {
            super(animatable, name, transition, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            if (getAnimationState() == State.RUNNING && this.currentAnimation != null
                    && BREAKOUT_CLIP.equals(this.currentAnimation.animation().name())) {
                return Math.max(0.0, this.animatable.phaseClock(tick - Math.floor(tick)));
            }
            if (getAnimationState() == State.RUNNING && this.currentAnimation != null
                    && WALK_CLIP.equals(this.currentAnimation.animation().name())) {
                // (where its feet are by how far it's walked, so none slides, and back again walking backwards)
                double w = this.animatable.walkedAt((float) (tick - Math.floor(tick)));
                double round = 2.0 * WALK_STEP_TICKS;
                return w - Math.floor(w / round) * round;
            }
            return t;
        }
    }

    private double walkedAt(float partialTick) {
        return Mth.lerp(partialTick, this.walkedBefore, this.walked);
    }

    /** (client side) What it's at, for its model: when it changes, one's drawn going over into the other. */
    public int blendKey() {
        Phase p = getPhase();
        int a = getAction();
        if (p == Phase.AIR || p == Phase.APPROACH) {
            return a == ACTION_NONE ? 1 : 2;
        }
        int at = p == Phase.STRUGGLE ? struggleStage(phaseAge(0.0F)) : p == Phase.GROUND && a == ACTION_NONE ? walking() ? 1 : 0 : 2 + a;
        return 3 + p.ordinal() * 16 + at;
    }

    /** ...and over how long (ticks). */
    public float blendTicks() {
        Phase p = getPhase();
        int a = getAction();
        return switch (p) {
            case GROUND -> a != ACTION_NONE ? 5.0F : walking() ? 10.0F : 14.0F;
            case AIR, APPROACH -> a != ACTION_NONE ? 5.0F : 12.0F;
            case ENTRANCE, BREAKOUT -> 0.0F;
            case STRUGGLE -> 14.0F;
            case DEAD -> 6.0F;
            default -> 8.0F;
        };
    }

    /** Walking: the server's say (DATA_WALKING), held a little past its last step, so its walk doesn't flicker. */
    private boolean walking() {
        return this.entityData.get(DATA_WALKING);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
