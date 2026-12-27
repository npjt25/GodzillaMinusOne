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
    public static final Vec3 JAW_BITE = new Vec3(0.0, 1.42, 32.73);
    public static final double BITE_RADIUS = 7.0;
    /** Where its right foot comes down in its stomp, and how far round it the stomp reaches. */
    public static final Vec3 STOMP_FOOT = new Vec3(-5.84, 1.57, -9.82);
    public static final double STOMP_RADIUS = 16.0;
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
    public static final int BITE_TICKS = 26;
    public static final int BITE_TICK = 13;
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
    /** The odds its lightning at a player is aimed true at them; else it's aimed off to one side, to miss them. */
    public static final float LIGHTNING_HIT_CHANCE = 0.4F;
    /**
     * How far to one side of a player a lightning aimed to miss them strikes the ground (blocks): close, but clear of its
     * blast (LIGHTNING_POWER's reach, 8 blocks).
     */
    public static final double LIGHTNING_MISS_MIN = 8.0;
    public static final double LIGHTNING_MISS_MAX = 12.0;
    /**
     * After what it's after on foot, while that's on the ground and no further than this (blocks); further off (or up in
     * the air), it flies after it, gets in front of it and comes down there.
     */
    public static final double GROUND_CHASE_RANGE = 90.0;
    /** Coming down ahead of what it's after: this far in front of it (blocks), facing it, with a stomp. */
    public static final double LAND_AHEAD = 8.0;
    /** Its landing stomp: hurts what's this close to where it comes down, and pushes back what's this close (blocks). */
    public static final double LANDING_STOMP_HURT = 5.0;
    public static final double LANDING_STOMP_PUSH = 14.0;
    private static final int BITE_COOLDOWN = 50;
    private static final int STOMP_COOLDOWN = 90;
    private static final int ROAR_COOLDOWN = 900;
    private static final int PASS_COOLDOWN_MIN = 140;
    private static final int PASS_COOLDOWN_MAX = 240;

    /** Its flight (blocks a tick, at Boss Flight Speed 100%), its walk, its circle round what it's after. */
    public static final double FLY_SPEED = 1.3;
    public static final double WALK_SPEED = 0.26;
    private static final double CIRCLE_RADIUS = 75.0;
    private static final double CIRCLE_HEIGHT = 55.0;
    private static final float TURN_RATE = 3.5F;
    /** Damage of its attacks. */
    private static final float LIGHTNING_DAMAGE = 40.0F;
    private static final float LIGHTNING_POWER = 4.0F;
    private static final float BITE_DAMAGE = 60.0F;
    private static final float STOMP_DAMAGE = 45.0F;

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
    private static final EntityDataAccessor<Boolean> DATA_WALKING = SynchedEntityData.defineId(GhidorahEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.ghidorah.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.ghidorah.walk");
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
    private static final RawAnimation BITE = RawAnimation.begin().thenPlay("animation.ghidorah.bite").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation STOMP = RawAnimation.begin().thenPlay("animation.ghidorah.stomp").thenLoop("animation.ghidorah.idle");
    private static final RawAnimation DESCENT = RawAnimation.begin().thenLoop("animation.ghidorah.descent");
    private static final RawAnimation STRUGGLE = RawAnimation.begin().thenLoop("animation.ghidorah.struggle");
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
    private int walkClock;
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
    private float lastYaw;
    private int targetScan;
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

    public GhidorahEntity(EntityType<? extends GhidorahEntity> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.noCulling = true;
        setMaxUpStep(6.0F);
        setPersistenceRequired();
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
        this.noPhysics = flying && phase != Phase.TAKEOFF;
        if (!flying) {
            this.entityData.set(DATA_ROLL, 0.0F);
            this.entityData.set(DATA_PITCH, 0.0F);
        }
        this.stayTicks = 0;
    }

    private void setAction(int action) {
        this.action = action;
        this.actionTicks = 0;
        this.inTheWay = null;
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

    /** This long getting nowhere on the ground, or stood over what it's after (ticks), and it does something about it. */
    private static final int STUCK_TICKS = 40;
    private int stuckTicks;
    /** What its lightning's at, to be rid of it, whether or not it's recharged. */
    @Nullable
    private Entity inTheWay;

    /** The nearest creature or vehicle up against it: not a player, nor one of its own size. */
    @Nullable
    private Entity upAgainstIt(ServerLevel level) {
        Entity nearest = null;
        for (Entity e : level.getEntities(this, getBoundingBox().inflate(8.0), GhidorahEntity::canClear)) {
            if (nearest == null || distanceToSqr(e) < distanceToSqr(nearest)) {
                nearest = e;
            }
        }
        return nearest;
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
        if (!this.scripted && --this.targetScan <= 0) {
            this.targetScan = 20;
            findTarget(level);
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
        this.lastYaw = getYRot();
        if (this.walkHold > 0) {
            this.walkHold--;
        }
        this.entityData.set(DATA_WALKING, this.phase == Phase.GROUND && this.action == ACTION_NONE && this.walkHold > 0);
    }

    private void tickCooldowns() {
        this.lightningCooldown--;
        this.biteCooldown--;
        this.stompCooldown--;
        this.roarCooldown--;
        this.passCooldown--;
    }

    private double speedFactor() {
        return Config.BOSS_FLIGHT_SPEED.get() / 100.0;
    }

    /** How fast it flies now (blocks a tick): Boss Flight Speed. */
    public double flightSpeed() {
        return FLY_SPEED * speedFactor();
    }

    /**
     * What it's after: a player who's hurt it (by anything: claws, arrows, the spear...) above all, while they're about;
     * else whatever it was after, while that's still about; else the nearest player or villager it can see. It hunts
     * players (not in creative or spectating) and villagers, nothing else: not animals, not other mobs.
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
        if (getTarget() != null) {
            return;
        }
        if (this.destination != null || this.phase == Phase.BREAKOUT) {
            return;     // (on its way to its village, or breaking out: nothing turns it aside but whoever hurts it)
        }
        LivingEntity best = null;
        double bestD = 200.0 * 200.0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(200.0, 120.0, 200.0), GhidorahEntity::isPrey)) {
            double d = distanceToSqr(e);
            if (d < bestD && hasLineOfSight(e)) {
                bestD = d;
                best = e;
            }
        }
        if (best != null) {
            setTarget(best);
        }
    }

    /** What it hunts: players (not in creative, not spectating) and villagers. */
    public static boolean isPrey(LivingEntity e) {
        return e.isAlive() && (e instanceof Player p && !Peace.spares(p) || e instanceof AbstractVillager);
    }

    /** Whether it stays after {@code t}: still alive and about (not too far off, not a creative player or a spectator). */
    private boolean keeps(LivingEntity t) {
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
        return new Vec3(spot.x, groundAt(spot), spot.z);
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
        if (isFiring()) {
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

    // ---- on the ground
    private void tickGround(ServerLevel level) {
        setNoGravity(false);
        this.noPhysics = false;
        LivingEntity target = getTarget();
        if (this.action != ACTION_NONE) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(0.0, v.y, 0.0);
            if (this.inTheWay != null) {
                faceTowards(this.inTheWay.position(), 8.0F);
            } else if (target != null && (this.action == ACTION_LIGHTNING && this.actionTicks < LIGHTNING_FIRE_TICK || this.action == ACTION_BITE
                    && this.actionTicks < BITE_TICK - 4)) {
                faceTowards(target.position(), 4.0F);
            }
            return;
        }
        if (this.scripted) {
            return;
        }
        if (target == null) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(0.0, v.y, 0.0);
            if (this.stayTicks > 900 || this.destination != null) {
                takeOff();
            }
            return;
        }
        double d = horizontal(target.position());
        float off = Math.abs(Mth.wrapDegrees(yawTo(target.position()) - getYRot()));
        // its attacks, each when it's ready and what it's after is where that attack reaches
        if (this.biteCooldown <= 0 && d > 22.0 && d < 44.0 && off < 25.0F) {
            this.biteCooldown = BITE_COOLDOWN;
            startBite();
            return;
        }
        if (this.stompCooldown <= 0 && d < 22.0) {
            this.stompCooldown = STOMP_COOLDOWN;
            startStomp();
            return;
        }
        if (lightningReady() && d > 30.0 && d < 180.0 && off < 30.0F && hasLineOfSight(target)) {
            startLightning();
            return;
        }
        if (this.roarCooldown <= 0 && d > 60.0) {
            this.roarCooldown = ROAR_COOLDOWN;
            startRoar();
            return;
        }
        // into the air again when what it's after is out of reach on foot (gone far off, or up in the air): it flies
        // after it, gets in front of it and comes down there (tickAir)
        if (d > GROUND_CHASE_RANGE || !grounded(target)) {
            takeOff();
            return;
        }
        // stuck: something up against it holding it up, or a mob at its feet none of its attacks has got: its lightning, at once;
        // nothing alive there, only walls: up and over
        boolean close = d <= 34.0;
        boolean stuck = close ? target instanceof Mob
                : this.walkHold > 0 && Math.hypot(getX() - this.xo, getZ() - this.zo) < WALK_SPEED * 0.25;
        this.stuckTicks = stuck ? this.stuckTicks + 1 : 0;
        if (this.stuckTicks >= STUCK_TICKS) {
            this.stuckTicks = 0;
            Entity e = close && canClear(target) ? target : upAgainstIt(level);
            if (e != null && startLightning()) {
                this.inTheWay = e;
                return;
            }
            if (!close) {
                takeOff();
                return;
            }
        }
        // walk up to it (to its bite's reach), turning as it goes
        faceTowards(target.position(), 3.0F);
        Vec3 v = getDeltaMovement();
        if (d > 34.0 && off < 50.0F) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(WALK_SPEED);
            setDeltaMovement(fwd.x, v.y, fwd.z);
            walkStep();
            this.walkHold = 8;
        } else {
            setDeltaMovement(0.0, v.y, 0.0);
            this.walkClock = 0;
        }
    }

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
        if (this.action == ACTION_LIGHTNING) {
            // firing from the air: on as it was, its head turned on what it's after
            glide = false;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot()).scale(speed * 0.8);
            setDeltaMovement(fwd.x, 0.0, fwd.z);
            bank(0.0F, 0.0F);
        } else if (!this.scripted && target != null && grounded(target)) {
            // what it's after is on the ground: it flies after it, its lightning when it's in reach and recharged, to get in
            // front of it, and comes down there (tickApproach), facing it, with a stomp
            glide = false;
            Vec3 spot = aheadOf(target);
            double toSpot = horizontal(spot);
            steer(spot.add(0.0, Mth.clamp(toSpot * 0.4, 12.0, CIRCLE_HEIGHT), 0.0), speed * 1.1);
            double d = horizontal(target.position());
            if (d < 110.0 && d > 40.0 && lightningReady() && hasLineOfSight(target) && startLightning()) {
                return;
            }
            if (toSpot < 45.0) {
                this.landAt = spot;
                this.landingAhead = true;
                this.passing = false;
                setPhase(Phase.APPROACH);
                return;
            }
        } else if (this.passing && target != null) {
            // an attack pass: straight at it, a little above it, and its lightning when it's in reach
            glide = false;
            steer(target.position().add(0.0, 42.0, 0.0), speed * 1.1);
            double d = horizontal(target.position());
            if (d < 110.0 && d > 40.0 && lightningReady() && hasLineOfSight(target) && startLightning()) {
                this.passing = false;
                this.passCooldown = PASS_COOLDOWN_MIN + this.random.nextInt(PASS_COOLDOWN_MAX - PASS_COOLDOWN_MIN);
            } else if (d < 30.0 || this.stayTicks % 400 == 399) {
                this.passing = false;
                this.passCooldown = PASS_COOLDOWN_MIN;
            }
        } else {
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

    /** Coming down to fight on the ground: to a spot short of what it's after (or where it is), down onto it. */
    private void tickApproach(ServerLevel level) {
        LivingEntity target = getTarget();
        if (this.landingAhead && target != null && this.landAt != null && horizontal(this.landAt) > 25.0) {
            this.landAt = aheadOf(target);      // (in front of it as it goes, until it's nearly down)
        }
        if (this.landAt == null) {
            Vec3 c = target != null ? target.position() : position();
            Vec3 toUs = position().subtract(c).multiply(1.0, 0.0, 1.0);
            toUs = toUs.lengthSqr() > 1.0 ? toUs.normalize() : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
            Vec3 spot = target != null ? c.add(toUs.scale(45.0)) : c.add(Vec3.directionFromRotation(0.0F, getYRot()).scale(40.0));
            this.landAt = new Vec3(spot.x, groundAt(spot), spot.z);
        }
        double d = horizontal(this.landAt);
        double f = speedFactor();
        double ground = groundAt(position());
        double height = getY() - ground;
        this.entityData.set(DATA_GLIDE, true);
        if (d > (this.landingAhead ? 15.0 : 25.0)) {
            steer(new Vec3(this.landAt.x, this.landAt.y + Math.max(6.0, Math.min(CIRCLE_HEIGHT, d * 0.35)), this.landAt.z),
                    flightSpeed() * Mth.clamp(d / 80.0, 0.45, 1.0));
        } else if (this.landingAhead) {
            // down onto its spot in front of what it's after: on to it as it comes down, to arrive there as it lands
            if (target != null) {
                faceTowards(target.position(), 6.0F);
            }
            double descent = Math.min(0.9 * Math.max(0.6, f), 0.1 + height * 0.05);
            Vec3 to = this.landAt.subtract(position()).multiply(1.0, 0.0, 1.0);
            Vec3 h = to.scale(1.0 / Math.max(1.0, height / descent));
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
        if (height <= 2.5 || this.phaseTicks > 600) {
            setPos(getX(), ground, getZ());
            setDeltaMovement(Vec3.ZERO);
            if (target != null) {
                setYawAll(yawTo(target.position()));        // (down facing it)
            }
            setPhase(Phase.LANDING);
            landingStomp(level);
            this.landingAhead = false;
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
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(LANDING_STOMP_PUSH, 8.0, LANDING_STOMP_PUSH),
                e -> e != this && e.isAlive())) {
            Vec3 away = e.position().subtract(at).multiply(1.0, 0.0, 1.0);
            double d = away.length();
            if (d > LANDING_STOMP_PUSH) {
                continue;
            }
            away = d > 1.0E-3 ? away.scale(1.0 / d) : new Vec3(1.0, 0.0, 0.0);
            if (d < LANDING_STOMP_HURT) {
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this), STOMP_DAMAGE * 0.5F);
            }
            float k = (float) (1.0 - d / LANDING_STOMP_PUSH * 0.7);
            e.push(away.x * 1.4 * k, 0.5 * k, away.z * 1.4 * k);
            e.hurtMarked = true;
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
        setDeltaMovement(v.x * 0.92, Math.max(v.y - 0.1, -1.5), v.z * 0.92);
        float wob = Mth.sin(this.phaseTicks * 0.5F);
        this.entityData.set(DATA_ROLL, 18.0F * wob);
        this.entityData.set(DATA_PITCH, 14.0F + 6.0F * Mth.sin(this.phaseTicks * 0.3F));
        if (onGround() || isInWater() || getY() - groundAt(position()) < 0.6 || this.phaseTicks > 600) {
            touchDown(level);
        }
    }

    private void touchDown(ServerLevel level) {
        setPhase(Phase.STRUGGLE);         // (its 800 ticks from now: from when it hit the ground)
        setDeltaMovement(Vec3.ZERO);
        sound(SoundEvents.GENERIC_EXPLODE, position(), 25.0F, 0.5F);
        sound(struggleSound(), position(), 25.0F, 1.0F);
        ModNetwork.shake(level, position(), 160.0, 2.0F, 1.2F);
        dust(level, position(), 26.0, 120);
    }

    private void tickStruggle(ServerLevel level) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, v.y, 0.0);
        if (this.phaseTicks % 60 == 20) {
            sound(struggleSound(), mouth(), 14.0F, 1.0F);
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
            case ACTION_LIGHTNING -> {
                if (t == LIGHTNING_FIRE_TICK) {
                    fireLightning(level);
                }
                if (t >= LIGHTNING_TICKS) {
                    setAction(ACTION_NONE);
                }
            }
            case ACTION_BITE -> {
                if (t == BITE_TICK) {
                    bite(level);
                }
                if (t >= BITE_TICKS) {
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

    /** Where its mouth is now (as it fires: standing or flying). */
    public Vec3 mouth() {
        return position().add(local(isAirborne() || this.phase == Phase.AIR ? MOUTH_FLYING : MOUTH_STANDING));
    }

    /**
     * Its lightning: a ray from its mouth the way its head is turned (at what it's after, or straight ahead), to the
     * first thing or block in its way; an explosion there (breaking blocks only as mobGriefing allows), what it hit hurt
     * too; the beam drawn to it (GhidorahRenderer).
     */
    private void fireLightning(ServerLevel level) {
        Vec3 from = mouth();
        Entity clear = this.inTheWay;
        LivingEntity target = getTarget();
        Vec3 dir = target != null ? aimAt(from, target).subtract(from).normalize()
                : Vec3.directionFromRotation(this.phase == Phase.AIR ? 30.0F : 15.0F, getYRot());
        BeamPath.Strike strike = clear != null ? new BeamPath.Strike(clear.getBoundingBox().getCenter(), true) : lightningStrike(level, from, dir);
        Vec3 impact = strike.at();
        this.entityData.set(DATA_BEAM_END, impact.toVector3f());
        this.entityData.set(DATA_BEAM_STRUCK, strike.struck());
        sound(SoundEvents.LIGHTNING_BOLT_THUNDER, from, 30.0F, 1.2F);
        if (!strike.struck()) {
            return;             // (nothing in its way: gone into the distance)
        }
        if (clear != null) {
            clear.hurt(damageSources().indirectMagic(this, this), Float.MAX_VALUE);       // (at one stroke)
        }
        level.explode(this, impact.x, impact.y, impact.z, LIGHTNING_POWER, Level.ExplosionInteraction.MOB);
        for (LivingEntity e : Blasts.inBox(level, LivingEntity.class, new AABB(impact, impact).inflate(4.0), e -> e != this)) {
            e.hurt(damageSources().lightningBolt(), LIGHTNING_DAMAGE);
        }
        sound(SoundEvents.LIGHTNING_BOLT_IMPACT, impact, 20.0F, 0.8F);
    }

    /**
     * Where its lightning from {@code from} at {@code target} is aimed, on the ground or from the air alike: at a player,
     * true {@link #LIGHTNING_HIT_CHANCE} of the time, else to miss them (lightningAim); at anything else, true.
     */
    public Vec3 aimAt(Vec3 from, LivingEntity target) {
        return lightningAim(from, target, !(target instanceof Player) || lightningTrue());
    }

    /** Whether this lightning at a player is aimed true at them ({@link #LIGHTNING_HIT_CHANCE} of the time). */
    public boolean lightningTrue() {
        return this.random.nextFloat() < LIGHTNING_HIT_CHANCE;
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
        double off = LIGHTNING_MISS_MIN + this.random.nextDouble() * (LIGHTNING_MISS_MAX - LIGHTNING_MISS_MIN);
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

    /** Its bite: as its jaws close, what's where they close (ahead of it; never round its tail). */
    private void bite(ServerLevel level) {
        Vec3 jaw = position().add(local(JAW_BITE));
        sound(ModSounds.GHIDORAH_BITE.get(), jaw, 20.0F, 1.0F);
        for (LivingEntity e : biteVictims(level)) {
            e.hurt(damageSources().mobAttack(this), BITE_DAMAGE);
            Vec3 away = e.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize();
            e.push(away.x * 1.2, 0.5, away.z * 1.2);
            e.hurtMarked = true;
        }
    }

    /** What its bite would catch now (game tests). */
    public List<LivingEntity> biteVictims(ServerLevel level) {
        Vec3 jaw = position().add(local(JAW_BITE));
        AABB zone = new AABB(jaw, jaw).inflate(BITE_RADIUS);
        return Blasts.inBox(level, LivingEntity.class, zone, e -> e != this && e.isAlive()
                && e.getBoundingBox().distanceToSqr(jaw) <= BITE_RADIUS * BITE_RADIUS);
    }

    /** Its stomp: round its right foot as it comes down, everything knocked flying, debris thrown up. */
    private void stomp(ServerLevel level) {
        Vec3 foot = position().add(local(STOMP_FOOT));
        sound(ModSounds.GODZILLA_STOMP.get(), foot, 25.0F, 0.8F);
        ModNetwork.shake(level, foot, 120.0, 1.6F, 0.8F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(foot, foot).inflate(STOMP_RADIUS, 8.0, STOMP_RADIUS),
                e -> e != this && e.isAlive())) {
            Vec3 away = e.position().subtract(foot).multiply(1.0, 0.0, 1.0);
            double d = away.length();
            if (d > STOMP_RADIUS) {
                continue;
            }
            away = d > 1.0E-3 ? away.scale(1.0 / d) : new Vec3(1.0, 0.0, 0.0);
            float k = (float) (1.0 - d / STOMP_RADIUS * 0.6);
            e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this), STOMP_DAMAGE * k);
            e.push(away.x * 2.6 * k, 0.9 * k, away.z * 2.6 * k);
            e.hurtMarked = true;
        }
        dust(level, foot, STOMP_RADIUS, 60);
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

    private void steer(Vec3 way, double speed) {
        float want = yawTo(way);
        float yaw = Mth.approachDegrees(getYRot(), want, (float) (TURN_RATE * Math.max(0.5, speedFactor())));
        setYawAll(yaw);
        double climb = Mth.clamp((way.y - getY()) * 0.05, -0.9, 0.9) * Math.max(0.6, speedFactor());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw).scale(speed);
        setDeltaMovement(fwd.x, climb, fwd.z);
        float rate = Mth.wrapDegrees(yaw - this.lastYaw);
        bank(FlightRhythm.bankFor(rate), (float) Mth.clamp(-climb * 22.0, -25.0, 25.0));
    }

    private void bank(float roll, float pitch) {
        this.entityData.set(DATA_ROLL, Mth.lerp(0.15F, getRoll(), roll));
        this.entityData.set(DATA_PITCH, Mth.lerp(0.1F, getFlightPitch(), pitch));
    }

    private void faceTowards(Vec3 p, float rate) {
        setYawAll(Mth.approachDegrees(getYRot(), yawTo(p), rate));
    }

    private void setYawAll(float yaw) {
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    private float yawTo(Vec3 p) {
        return (float) (Mth.atan2(p.z - getZ(), p.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private double horizontal(Vec3 p) {
        double dx = p.x - getX();
        double dz = p.z - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private double groundAt(Vec3 p) {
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
        this.incoming = source;
        try {
            boolean hurt = super.hurt(source, amount);
            if (hurt && source.getEntity() instanceof Player p && isPrey(p)) {
                // a player's hit it (claws, arrows, the spear, anything): it's after them now, above all
                this.focus = p.getUUID();
                setTarget(p);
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
    protected boolean shouldDespawnInPeaceful() {
        return Peace.endsHim(this);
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
     * Walking, a step each time a foot comes down (animation.ghidorah.walk: 2.4 s a stride, its feet down at 0.6 s and
     * 1.8 s), its four step sounds in turn.
     */
    private void walkStep() {
        if (this.walkClock++ % WALK_STEP_TICKS == WALK_STEP_TICKS / 2) {
            sound(inTurn(ModSounds.GHIDORAH_STEP, this.stepTurns++), position(), 12.0F, 1.0F);
        }
    }

    /** Ticks between its steps, walking (half its 2.4 s stride). */
    static final int WALK_STEP_TICKS = 24;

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
        this.noPhysics = flying;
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
            int stamp = phase.ordinal() * 31 + action * 7 + this.entityData.get(DATA_ACTION_START) * 131
                    + this.entityData.get(DATA_PHASE_START) * 17;
            boolean cut = false;
            if (stamp != this.animStamp) {
                this.animStamp = stamp;
                state.getController().forceAnimationReset();
                // (a move started, or over: it cuts in at once, as does what comes after it; no blend either way)
                cut = action != ACTION_NONE || this.animAction != ACTION_NONE;
                this.animAction = action;
            }
            boolean airborne = phase == Phase.AIR || phase == Phase.APPROACH;
            state.getController().transitionLength(cut ? 0 : airborne ? FLIGHT_TRANSITION : GROUND_TRANSITION);
            RawAnimation anim = switch (phase) {
                case ENTRANCE -> ENTRANCE;
                case BREAKOUT -> BREAKOUT;
                case TAKEOFF -> TAKEOFF;
                case AIR -> action == ACTION_LIGHTNING ? FLY_LIGHTNING : FLIGHT.get(this.rhythm.clip());
                case APPROACH -> FLIGHT.get(this.rhythm.clip());
                case LANDING -> LAND;
                case DESCENT -> DESCENT;
                case STRUGGLE -> STRUGGLE;
                case RECOVER -> RECOVER;
                case DEAD -> DEATH;
                case GROUND -> switch (action) {
                    case ACTION_LIGHTNING -> LIGHTNING;
                    case ACTION_BITE -> BITE;
                    case ACTION_STOMP -> STOMP;
                    case ACTION_ROAR -> ROAR;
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
            return t;
        }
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
