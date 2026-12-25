package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.TakaoPacket;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * The heavy cruiser IJN Takao: the owner's own model (Takao V2.1: 3,619 cubes, 25 bones), 204 blocks long, 20.4 wide, 41
 * out of the water and 8 under it.
 *
 * <ul>
 *   <li>Put down on deep water with her item, she lies there with her engines stopped and her guns at rest until someone
 *       takes her out. Right-click any of her to come aboard: the first is her captain, then her fire control officer, a
 *       gunner on each of her five turrets, her navigation officer and four more.</li>
 *   <li>Her engine telegraph stays where it's put ({@link TakaoHelm}); she gathers way over half a minute and loses it over
 *       longer. The server sails her: nobody's client moves her, it sends the keys (network.TakaoPacket), and everyone's
 *       client draws her between the server's updates.</li>
 *   <li>She's as solid as she looks, deck by deck ({@link TakaoShape}, {@link TakaoDecks}), and what stands on her goes
 *       where she goes.</li>
 *   <li>Her guns are {@link TakaoGuns}'s, what's been done to her {@link TakaoDamage}'s, and how she goes down
 *       {@link TakaoFate}'s.</li>
 * </ul>
 */
public class TakaoEntity extends Entity implements GeoEntity {
    // her crew
    public static final int SEATS = 12;
    public static final int CAPTAIN = 0;
    public static final int FIRE_CONTROL = 1;
    /** The gunner of turret i sits in seat {@code GUNNERS + i}. */
    public static final int GUNNERS = 2;
    public static final int NAVIGATION = 7;
    /** Where they stand (to starboard, up, forward); the gunners on their turrets' roofs. */
    private static final Vec3[] PLACES = {new Vec3(0.0, 26.5, 16.0), new Vec3(2.8, 26.5, 15.0), null, null, null, null, null,
            new Vec3(-2.8, 26.5, 15.0), new Vec3(4.0, 13.6, 5.5), new Vec3(-4.0, 13.6, 5.5), new Vec3(1.7, 9.5, -31.5), new Vec3(-1.7, 9.5, -31.5)};

    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TURNING = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RUDDER = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HEEL = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    /** How far her engines are run up (0 to 1), whatever the telegraph says. */
    private static final EntityDataAccessor<Float> DATA_STEAM = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_THROTTLE = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    /** 1: her engines are on; 2: her anchor's down; 4: her engines have failed. */
    private static final EntityDataAccessor<Integer> DATA_FLAGS = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_HEALTH = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_REGIONS = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ENGINES = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.FLOAT);
    /** (list, trim, sunk) for what's been done to her; doomed, only which side and which end. */
    private static final EntityDataAccessor<Vector3f> DATA_LIE = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<CompoundTag> DATA_CREW = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> DATA_FATE = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DATA_FATE_AT = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_FATE_TICKS = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    /** Where the breath that did for her struck, on her. */
    private static final EntityDataAccessor<Vector3f> DATA_STRUCK = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3);
    /** Each turret's (yaw, pitch, ticks till it's loaded). */
    private static final List<EntityDataAccessor<Vector3f>> DATA_TURRETS = List.of(
            SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3), SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3), SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.VECTOR3));
    /** Each turret's state (3 bits each), and its health (6 bits each). */
    private static final EntityDataAccessor<Integer> DATA_STATES = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TURRET_HEALTH = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.INT);

    /** Her battle with Godzilla Minus One ({@link TakaoBattle}); empty: none. */
    private static final EntityDataAccessor<CompoundTag> DATA_BATTLE = SynchedEntityData.defineId(TakaoEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final byte EVENT_FIRED = 70;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final TakaoHelm helm = new TakaoHelm();
    private final TakaoDamage damage = new TakaoDamage();
    private final TakaoGuns guns = new TakaoGuns(this);
    private TakaoHelm.Throttle throttle = TakaoHelm.Throttle.STOP;
    private boolean enginesOn;
    private boolean anchored;
    private double steam;
    /** Ticks her engines are still out for (badly hurt, they fail now and then). */
    private int stalled;

    /** How she lies now, and lay a tick ago; and where she was as whatever stands on her was last carried along. */
    private TakaoPose pose = new TakaoPose(Vec3.ZERO, 0.0F, 0.0, 0.0);
    private TakaoPose poseO = this.pose;
    private TakaoPose deckPose = this.pose;
    private boolean posed;

    /** Leaning away from her own broadside: how far (degrees), and how fast it's changing (a second). */
    private double kick;
    private double kicking;
    /** The water under her: how it slopes along her and across her (degrees). */
    private double swellPitch;
    private double swellRoll;
    private boolean afloat = true;
    private double falling;

    /** Who's in each seat (entity ids; 0: nobody). */
    private int[] crew = new int[SEATS];
    /** As she was saved: whose each seat was. */
    private final UUID[] savedCrew = new UUID[SEATS];
    private int leftSeat = -1;

    private boolean healthKnown;
    private int blows;
    private int lastBlow = -1000;
    private int breathAt = -1000;
    private int warnedAt = -1000;
    private List<Entity> near = List.of();
    /** What's round her that may be standing on her (TakaoDecks). */
    List<Entity> round = List.of();
    private final TakaoTile[][] tiles = new TakaoTile[TakaoShape.LONG * TakaoShape.WIDE][];

    // with nobody at her helm: what the game tests and the in-game checks have her do
    private boolean auto;
    private double autoTurn;

    // (client) drawn between the server's updates
    @Nullable
    private Vec3 serverPos;
    private boolean moved;
    private double heel;
    private double rudderNow;
    private double rudderO;
    private final double[] lie = new double[3];
    private final float[] turretYaw = new float[TakaoShape.TURRETS];
    private final float[] turretYawO = new float[TakaoShape.TURRETS];
    private final float[] turretPitch = new float[TakaoShape.TURRETS];
    private final float[] turretPitchO = new float[TakaoShape.TURRETS];
    /** Ticks since each turret last fired. */
    private final int[] shotAge = {1000, 1000, 1000, 1000, 1000};
    private int freshShots;
    private int drawnTicks;

    public TakaoEntity(EntityType<? extends TakaoEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;      // (she reaches far outside her box)
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_SPEED, 0.0F);
        this.entityData.define(DATA_TURNING, 0.0F);
        this.entityData.define(DATA_RUDDER, 0.0F);
        this.entityData.define(DATA_HEEL, 0.0F);
        this.entityData.define(DATA_STEAM, 0.0F);
        this.entityData.define(DATA_THROTTLE, TakaoHelm.Throttle.STOP.ordinal());
        this.entityData.define(DATA_FLAGS, 0);
        this.entityData.define(DATA_MODE, 0);
        this.entityData.define(DATA_TARGET, 0);
        this.entityData.define(DATA_HEALTH, 1.0F);
        this.entityData.define(DATA_REGIONS, -1);
        this.entityData.define(DATA_ENGINES, 1.0F);
        this.entityData.define(DATA_LIE, new Vector3f());
        this.entityData.define(DATA_CREW, new CompoundTag());
        this.entityData.define(DATA_FATE, TakaoFate.AFLOAT);
        this.entityData.define(DATA_FATE_AT, 0L);
        this.entityData.define(DATA_FATE_TICKS, 600);
        this.entityData.define(DATA_STRUCK, new Vector3f());
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            this.entityData.define(DATA_TURRETS.get(i), new Vector3f((float) TakaoGuns.rest(i), 0.0F, 0.0F));
        }
        this.entityData.define(DATA_STATES, 0);
        this.entityData.define(DATA_TURRET_HEALTH, -1);
        this.entityData.define(DATA_BATTLE, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_CREW.equals(data) && level().isClientSide) {
            int[] ids = this.entityData.get(DATA_CREW).getIntArray("Ids");
            this.crew = Arrays.copyOf(ids, SEATS);
        } else if (DATA_BATTLE.equals(data)) {
            this.battle = TakaoBattle.load(this.entityData.get(DATA_BATTLE));
        }
    }

    // ------------------------------------------------------------------ her battle with Godzilla Minus One

    /** Her battle with him ({@link TakaoEncounterController}), if she's in it: she goes, lies and is drawn by it alone. */
    @Nullable
    private TakaoBattle battle;

    @Nullable
    public TakaoBattle battle() {
        return this.battle;
    }

    /** (Server) {@code battle} has her from here; null: she's an ordinary ship again. */
    void setBattle(@Nullable TakaoBattle battle) {
        this.entityData.set(DATA_BATTLE, battle == null ? new CompoundTag() : battle.save());
        this.battle = battle;
        if (battle != null) {
            ejectPassengers();
            this.throttle = TakaoHelm.Throttle.FULL;
            this.anchored = false;
            this.steam = 1.0;
            this.healthKnown = true;
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                this.guns.turret(i).health = Config.TAKAO_TURRET_HEALTH.get().floatValue();
            }
            this.guns.setMode(TakaoGuns.Mode.HOLD_FIRE);
        }
    }

    /** Blown apart in it: there's nothing left to stand on, or to hit. */
    public boolean isBlownApart() {
        return this.battle != null && this.battle.n(level()) >= TakaoEncounterScript.get().start(TakaoEncounterPhase.TAKAO_DESTRUCTION) + 4;
    }

    /** (Both sides) where the battle has her now. */
    void fight(TakaoBattle battle) {
        double n = battle.n(level());
        Vec3 at = battle.plan().shipBase(n);
        setPos(at.x, at.y, at.z);
        setYRot(battle.plan().heading(n));
        this.yRotO = getYRot();
        setDeltaMovement(at.subtract(this.xo, this.yo, this.zo));
        this.helm.stopped();
        this.heel = 0.0;
        this.afloat = true;
        if (!(level() instanceof ServerLevel)) {
            this.drawnTicks++;
            this.serverPos = null;
            this.rudderO = this.rudderNow;
            this.rudderNow *= 0.9;
            return;
        }
        TakaoEncounterScript script = TakaoEncounterScript.get();
        int ends = script.start(TakaoEncounterPhase.TAKAO_DESTRUCTION);
        boolean holed = n >= script.start(TakaoEncounterPhase.BRIDGE_DESTRUCTION) + 44;
        this.entityData.set(DATA_YAW, getYRot());
        this.entityData.set(DATA_FLAGS, n < ends && !holed ? 1 : 0);
        this.entityData.set(DATA_THROTTLE, (holed ? TakaoHelm.Throttle.STOP : TakaoHelm.Throttle.FULL).ordinal());
        sync(DATA_SPEED, battle.plan().shipSpeed(n), 0.01);
        sync(DATA_STEAM, holed ? Math.max(0.0, 1.0 - (n - script.start(TakaoEncounterPhase.BRIDGE_DESTRUCTION) - 44) / 200.0) : 1.0, 0.01);
        this.entityData.set(DATA_HEALTH, n < 768.0 ? 1.0F : n < 931.0 ? 0.7F : n < 1092.0 ? 0.45F : 0.22F);
        if (n >= 1096.0) {
            // (what they fired at him so close has done for the two nearest him)
            this.guns.turret(1).health = 0.0F;
            this.guns.turret(2).health = 0.0F;
        }
        if (n > ends && n > battle.plan().nominal(battle.plan().actual(ends) + Config.ENCOUNTER_WRECK_TIME.get() * 20.0)) {
            discard();
        }
    }

    /** (She's lost at the end of it, or it's begun again from where it was: TakaoEncounterController. Never kept without him.) */
    @Override
    public boolean shouldBeSaved() {
        return this.battle == null && super.shouldBeSaved();
    }

    // ------------------------------------------------------------------ for the rest of the mod

    /** How she lies now. */
    public TakaoPose pose() {
        return this.pose;
    }

    /** (Client) how she's drawn. */
    public TakaoPose pose(float partialTick) {
        return this.pose.since(this.poseO, partialTick);
    }

    /** Where whatever stands on her was last carried to. */
    public TakaoPose deckPose() {
        return this.deckPose;
    }

    public void setDeckPose(TakaoPose pose) {
        this.deckPose = pose;
    }

    /** Piece {@code n}, from the bottom, of column {@code column} of {@link TakaoShape}. */
    TakaoTile tile(int column, int n) {
        TakaoTile[] there = this.tiles[column];
        if (there == null) {
            there = this.tiles[column] = new TakaoTile[TakaoShape.get().levels(column).length / 2];
        }
        if (there[n] == null) {
            there[n] = new TakaoTile(this);
        }
        return there[n];
    }

    /** (Client) where the server has her, as far as it's known: what else it says of that tick is where she was then. */
    public TakaoPose serverPose() {
        return this.serverPos == null ? this.pose : new TakaoPose(this.serverPos.add(0.0, this.pose.pos().y - getY(), 0.0), getYRot(), this.pose.pitch(), this.pose.roll());
    }

    /** How {@code local}, a place on her, is moving (blocks a tick). */
    Vec3 velocityAt(Vec3 local) {
        return this.pose.at(local).subtract(this.poseO.at(local));
    }

    /** Blocks a second (astern: less than 0). */
    public double getSpeed() {
        return level().isClientSide ? this.entityData.get(DATA_SPEED) : this.helm.speed;
    }

    /** Degrees a second, to starboard. */
    public double getTurning() {
        return level().isClientSide ? this.entityData.get(DATA_TURNING) : this.helm.turning;
    }

    /** Degrees, to starboard. */
    public double getRudder() {
        return level().isClientSide ? this.entityData.get(DATA_RUDDER) : this.helm.rudder;
    }

    /** (Client) as drawn: degrees, to starboard. */
    public double getRudder(float partialTick) {
        return Mth.lerp(partialTick, this.rudderO, this.rudderNow);
    }

    public TakaoHelm.Throttle getThrottle() {
        TakaoHelm.Throttle[] all = TakaoHelm.Throttle.values();
        return all[Mth.clamp(this.entityData.get(DATA_THROTTLE), 0, all.length - 1)];
    }

    /** How far her engines are run up (0: cold, 1: running). */
    public float getSteam() {
        return this.entityData.get(DATA_STEAM);
    }

    public boolean areEnginesOn() {
        return (this.entityData.get(DATA_FLAGS) & 1) != 0;
    }

    public boolean isAnchored() {
        return (this.entityData.get(DATA_FLAGS) & 2) != 0;
    }

    public boolean haveEnginesFailed() {
        return (this.entityData.get(DATA_FLAGS) & 4) != 0;
    }

    public TakaoGuns.Mode getMode() {
        TakaoGuns.Mode[] all = TakaoGuns.Mode.values();
        return all[Mth.clamp(this.entityData.get(DATA_MODE), 0, all.length - 1)];
    }

    /** What her guns have found, or whoever aims them points them at. */
    @Nullable
    public Entity getGunTarget() {
        int id = this.entityData.get(DATA_TARGET);
        return id == 0 ? null : level().getEntity(id);
    }

    /** 0 to 1. */
    public float getHullIntegrity() {
        return this.entityData.get(DATA_HEALTH);
    }

    public float getEngineIntegrity() {
        return this.entityData.get(DATA_ENGINES);
    }

    public double getIntegrity(TakaoDamage.Region region) {
        return TakaoDamage.unpack(this.entityData.get(DATA_REGIONS), region);
    }

    public TakaoGuns.State getTurretState(int i) {
        TakaoGuns.State[] all = TakaoGuns.State.values();
        return all[Mth.clamp(this.entityData.get(DATA_STATES) >> i * 3 & 7, 0, all.length - 1)];
    }

    /** 0 to 1. */
    public double getTurretHealth(int i) {
        return (this.entityData.get(DATA_TURRET_HEALTH) >> i * 6 & 63) / 63.0;
    }

    /** Ticks till turret {@code i} is loaded. */
    public float getReload(int i) {
        return this.entityData.get(DATA_TURRETS.get(i)).z();
    }

    /** Where turret {@code i} is trained: degrees to starboard of her bow. */
    public float getTurretYaw(int i, float partialTick) {
        return level().isClientSide ? Mth.rotLerp(partialTick, this.turretYawO[i], this.turretYaw[i]) : (float) this.guns.turret(i).yaw;
    }

    public float getTurretPitch(int i, float partialTick) {
        return level().isClientSide ? Mth.lerp(partialTick, this.turretPitchO[i], this.turretPitch[i]) : (float) this.guns.turret(i).pitch;
    }

    /** (Client) ticks since turret {@code i} last fired. */
    public float getShotAge(int i, float partialTick) {
        return this.shotAge[i] + partialTick;
    }

    /** (Client) the turrets that have fired since this was last asked (a bit each). */
    public int takeFreshShots() {
        int fresh = this.freshShots;
        this.freshShots = 0;
        return fresh;
    }

    public TakaoGuns guns() {
        return this.guns;
    }

    public TakaoHelm helm() {
        return this.helm;
    }

    public TakaoDamage damage() {
        return this.damage;
    }

    /** The height of the water she's in. */
    public double waterline() {
        return getY();
    }

    /** {@link TakaoFate}'s. */
    public int getFate() {
        return this.entityData.get(DATA_FATE);
    }

    /** Going down, one way or the other: nothing on her answers any more. */
    public boolean isDoomed() {
        return getFate() != TakaoFate.AFLOAT;
    }

    /** Ticks since she began to go down. */
    public float getFateAge(float partialTick) {
        return isDoomed() ? Math.max(0.0F, level().getGameTime() - this.entityData.get(DATA_FATE_AT) + partialTick) : 0.0F;
    }

    /** How long going down takes her (ticks). */
    public int getFateLength() {
        return Math.max(1, this.entityData.get(DATA_FATE_TICKS));
    }

    /** How far through it she is (0 to 1). */
    public float getFateShare(float partialTick) {
        return Mth.clamp(getFateAge(partialTick) / getFateLength(), 0.0F, 1.0F);
    }

    /** Where the breath that did for her struck, on her. */
    public Vec3 getStruckAt() {
        return new Vec3(this.entityData.get(DATA_STRUCK));
    }

    /** Whether anyone's still able to stand on her. */
    public boolean hasDecks() {
        return !isRemoved() && !isBlownApart() && (getFate() == TakaoFate.AFLOAT || getFateShare(0.0F) < (getFate() == TakaoFate.ATOMIC ? 0.3F : 0.8F));
    }

    // ------------------------------------------------------------------ each tick

    @Override
    public void tick() {
        super.tick();
        this.poseO = this.pose;
        if (this.battle != null) {
            fight(this.battle);
            if (isRemoved()) {
                return;
            }
            followTurrets(this.drawnTicks <= 2);
        } else if (level() instanceof ServerLevel level) {
            sail(level);
            if (isRemoved()) {
                return;
            }
        } else {
            follow();
        }
        // (thrown over by her own guns, and coming back: gone in two or three seconds)
        this.kicking += (-KICK_STIFF * KICK_STIFF * this.kick - 2.0 * KICK_STIFF * this.kicking) / 20.0;
        this.kick += this.kicking / 20.0;
        this.pose = lies();
        if (!this.posed) {
            this.posed = true;
            this.poseO = this.pose;
            this.deckPose = this.pose;
        }
        if (level() instanceof ServerLevel level) {
            this.guns.tick(level);
            syncGuns();
        }
    }

    /** The sea's own movement in her, on open water (blocks, degrees; and ticks from one wave to the next, two for each so it never repeats). */
    private static final double[] HEAVE = {0.20, 170.0, 0.06, 101.0};
    private static final double[] ROLL = {1.05, 210.0, 0.30, 131.0};
    private static final double[] PITCH = {0.42, 250.0, 0.12, 97.0};
    /** How much of it's in her: all of it afloat, none run aground (and slowly from one to the other). */
    private double riding = 1.0;

    private static double swell(double[] of, double t, double first, double second) {
        double turn = 2.0 * Math.PI * t;
        return of[0] * Math.sin(turn / of[1] + first) + of[2] * Math.sin(turn / of[3] + second);
    }

    private static final double KICK_STIFF = 2.2;
    /** How hard one turret, fired straight abeam, sets her leaning (degrees a second). */
    private static final double KICK = 1.3;

    /** How she lies on the water: riding it, leaning out of a turn, and down where she's hurt. */
    private TakaoPose lies() {
        boolean client = level().isClientSide;
        double t = level().getGameTime() + getId() * 37L % 1000L;
        this.riding += (((this.entityData.get(DATA_FLAGS) & 8) == 0 ? 1.0 : 0.0) - this.riding) * 0.03;
        double sea = this.riding * Config.TAKAO_WAVES.get();
        if (this.battle != null) {
            // (his hands on her, she lies as he has her; the sea and her own guns move her otherwise)
            double n = this.battle.n(level());
            double free = 1.0 - this.battle.plan().still(n);
            TakaoPose as = this.battle.plan().ship(n);
            return new TakaoPose(as.pos().add(0.0, free * sea * swell(HEAVE, t, 0.0, 1.0), 0.0), as.yaw(), as.pitch() + free * sea * swell(PITCH, t, 0.7, 0.0),
                    as.roll() + free * (sea * swell(ROLL, t, 0.0, 2.0) + this.kick));
        }
        double up = sea * swell(HEAVE, t, 0.0, 1.0);
        double roll = sea * swell(ROLL, t, 0.0, 2.0) + this.swellRoll;
        double pitch = sea * swell(PITCH, t, 0.7, 0.0) + this.swellPitch;
        pitch += 0.25 * Mth.clamp(getSpeed() / Math.max(1.0, Config.TAKAO_SPEED.get()), -0.5, 1.0);     // (her bow lifted a little by her speed)
        roll += (client ? this.heel : this.helm.heel) + this.kick;
        Vector3f hurt = this.entityData.get(DATA_LIE);
        if (isDoomed()) {
            // (from how she lay as it began, on through how it goes)
            TakaoFate.Lie down = TakaoFate.lie(getFate(), getFateShare(0.0F));
            double calm = 1.0 - 0.8 * getFateShare(0.0F);
            double side = hurt.x() < 0.0F ? -1.0 : 1.0;
            double end = hurt.y() < 0.0F ? -1.0 : 1.0;
            roll = roll * calm + hurt.x() + side * down.list();
            pitch = pitch * calm - hurt.y() - end * down.trim();
            up = up * calm - hurt.z() - down.depth();
        } else {
            if (!client) {
                ease(this.lie, hurt, 1.0);
            } else {
                ease(this.lie, hurt, 0.1);
            }
            roll += this.lie[0];
            pitch -= this.lie[1];
            up -= this.lie[2];
        }
        return new TakaoPose(new Vec3(getX(), getY() + up, getZ()), getYRot(), pitch, roll);
    }

    private static void ease(double[] what, Vector3f to, double by) {
        what[0] += (to.x() - what[0]) * by;
        what[1] += (to.y() - what[1]) * by;
        what[2] += (to.z() - what[2]) * by;
    }

    /** Where she'd be, and heading, a tick on, at {@code speed} blocks a second and turning so (she turns about a place well ahead of her middle). */
    private static Vec3 ahead(Vec3 from, float yaw, double speed, double turning) {
        Vec3 now = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 next = Vec3.directionFromRotation(0.0F, yaw + (float) (turning / 20.0));
        return from.add(now.scale(TakaoHelm.PIVOT)).add(next.scale(speed / 20.0 - TakaoHelm.PIVOT));
    }

    /** For the game tests and the in-game checks (server side): sailed with nobody at her helm, as these orders would. */
    public void autopilot(boolean engines, TakaoHelm.Throttle throttle, double turn) {
        this.auto = true;
        this.enginesOn = engines;
        if (engines) {
            this.steam = Math.max(this.steam, 0.5);
        }
        this.throttle = throttle;
        this.autoTurn = turn;
    }

    private void sail(ServerLevel level) {
        if (!this.healthKnown) {
            this.healthKnown = true;
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                this.guns.turret(i).health = Config.TAKAO_TURRET_HEALTH.get().floatValue();
            }
            this.guns.setMode(Config.TAKAO_DEFAULT_MODE.get());
        }
        if (isDoomed()) {
            goDown(level);
            if (isRemoved()) {
                return;
            }
        }
        // her engines
        double whole = isDoomed() ? 0.0 : this.damage.engines();
        if (whole <= 0.0 && this.enginesOn) {
            this.enginesOn = false;
            engineSound(level, ModSounds.TAKAO_ENGINE_SHUTDOWN.get());
        }
        if (this.stalled > 0) {
            this.stalled--;
        } else if (whole > 0.0 && whole <= 0.3 && this.enginesOn && this.random.nextInt(500) == 0) {
            this.stalled = 60 + this.random.nextInt(80);
            engineSound(level, ModSounds.TAKAO_ENGINE_SHUTDOWN.get());
        }
        boolean running = this.enginesOn && this.stalled <= 0;
        this.steam = TakaoHelm.approach(this.steam, running ? 1.0 : 0.0, running ? 1.0 / 120.0 : 1.0 / 100.0);

        Player at = helmsman();
        double turn = this.auto ? this.autoTurn : at == null || Math.abs(at.xxa) < 0.01F ? 0.0 : -Math.signum(at.xxa);
        this.helm.settings = new TakaoHelm.Settings(Config.TAKAO_SPEED.get(), Config.TAKAO_REVERSE.get(), Config.TAKAO_ACCELERATION.get(),
                Config.TAKAO_STOPPING.get(), Config.TAKAO_TURN.get(), Config.TAKAO_RUDDER.get(), Config.TAKAO_ROLL.get());
        this.helm.step(this.throttle, running && this.steam >= 0.1 && this.afloat ? whole : 0.0, this.anchored, isDoomed() ? 0.0 : turn);
        if ((this.tickCount + getId()) % 10 == 0) {
            lookRound(level);
        }
        move(level);
        ride(level);

        this.entityData.set(DATA_YAW, getYRot());
        this.entityData.set(DATA_THROTTLE, this.throttle.ordinal());
        this.entityData.set(DATA_FLAGS, (this.enginesOn ? 1 : 0) | (this.anchored ? 2 : 0) | (this.stalled > 0 || whole <= 0.0 ? 4 : 0) | (this.afloat ? 0 : 8));
        sync(DATA_SPEED, this.helm.speed, 0.01);
        sync(DATA_TURNING, this.helm.turning, 0.002);
        sync(DATA_RUDDER, this.helm.rudder, 0.1);
        sync(DATA_HEEL, this.helm.heel, 0.01);
        sync(DATA_STEAM, this.steam, 0.01);
        if (!isDoomed()) {
            TakaoFate.Lie hurt = this.damage.lie();
            Vector3f was = this.entityData.get(DATA_LIE);
            Vector3f to = new Vector3f((float) (hurt.list() * this.damage.side()), (float) (hurt.trim() * this.damage.end()), (float) hurt.depth());
            if (was.distanceSquared(to) > 1.0E-6F) {
                // (she takes it on slowly)
                Vector3f next = new Vector3f(was).lerp(to, 0.01F);
                this.entityData.set(DATA_LIE, next.distanceSquared(to) < 1.0E-5F ? to : next);
            }
        }
        this.entityData.set(DATA_HEALTH, (float) this.damage.share());
        this.entityData.set(DATA_ENGINES, (float) this.damage.integrity(TakaoDamage.Region.ENGINES));
        this.entityData.set(DATA_REGIONS, this.damage.packed());
    }

    private void sync(EntityDataAccessor<Float> data, double value, double by) {
        float now = this.entityData.get(data);
        if (Math.abs(now - value) >= by || value == 0.0 && now != 0.0F) {
            this.entityData.set(data, (float) value);
        }
    }

    private void syncGuns() {
        int states = 0;
        int health = 0;
        float most = Config.TAKAO_TURRET_HEALTH.get().floatValue();
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoGuns.Turret turret = this.guns.turret(i);
            Vector3f was = this.entityData.get(DATA_TURRETS.get(i));
            if (Math.abs(was.x() - turret.yaw) > 0.01 || Math.abs(was.y() - turret.pitch) > 0.01 || was.z() != turret.reload) {
                this.entityData.set(DATA_TURRETS.get(i), new Vector3f((float) turret.yaw, (float) turret.pitch, turret.reload));
            }
            states |= turret.state.ordinal() << i * 3;
            health |= (int) Math.ceil(Mth.clamp(turret.health / most, 0.0F, 1.0F) * 63.0F) << i * 6;
        }
        this.entityData.set(DATA_STATES, states);
        this.entityData.set(DATA_TURRET_HEALTH, health);
        this.entityData.set(DATA_MODE, this.guns.mode().ordinal());
        Entity target = this.guns.mode().finds() ? this.guns.target() : this.guns.mode() == TakaoGuns.Mode.MANUAL ? pointedAt() : null;
        this.entityData.set(DATA_TARGET, target == null ? 0 : target.getId());
    }

    /** The Godzilla her guns are pointed at by hand, if it's at one. */
    @Nullable
    private Entity pointedAt() {
        Vec3 at = this.guns.pointedAt();
        if (at != null) {
            for (GodzillaEntity g : level().getEntitiesOfClass(GodzillaEntity.class, new AABB(at, at).inflate(14.0, 60.0, 14.0), GodzillaEntity::isAlive)) {
                return g;
            }
        }
        return null;
    }

    private void engineSound(ServerLevel level, SoundEvent sound) {
        Vec3 at = this.pose.at(0.0, 10.0, -12.0);
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 7.0F, 1.0F);
    }

    // ------------------------------------------------------------------ on the water

    /** Where she's on the water (to starboard, forward): bow, to port and to starboard forward, middle, to port and to starboard aft, stern. */
    static final double[][] FLOATS_AT = {{0.0, 88.0}, {-7.0, 48.0}, {7.0, 48.0}, {0.0, 0.0}, {-7.0, -52.0}, {7.0, -52.0}, {0.0, -90.0}};

    /** Carried by the water under her, and leaning and pitching with it; run aground, or with the sea gone, she comes to rest on what there is. */
    private void ride(ServerLevel level) {
        if ((this.tickCount + getId()) % 4 != 0) {
            settle();
            return;
        }
        double[] at = new double[FLOATS_AT.length];
        double sum = 0.0;
        int wet = 0;
        for (int i = 0; i < at.length; i++) {
            Vec3 p = flat(FLOATS_AT[i][0], FLOATS_AT[i][1], position(), getYRot());
            at[i] = level.hasChunkAt(BlockPos.containing(p)) ? waterSurface(p.x, p.z, getY()) : getY();
            if (!Double.isNaN(at[i])) {
                sum += at[i];
                wet++;
            }
        }
        this.afloat = wet >= 3;
        if (this.afloat) {
            this.wanted = sum / wet;
            this.pitchTo = Mth.clamp(slope(mean(at[0], at[1], at[2]), mean(at[4], at[5], at[6]), 124.0), -1.5, 1.5);
            this.rollTo = Mth.clamp(slope(mean(at[1], at[4], at[4]), mean(at[2], at[5], at[5]), 14.0), -2.0, 2.0);
        } else {
            this.pitchTo = 0.0;
            this.rollTo = 0.0;
        }
        settle();
    }

    private double wanted = Double.NaN;
    private double pitchTo;
    private double rollTo;

    private void settle() {
        this.swellPitch += (this.pitchTo - this.swellPitch) * 0.02;
        this.swellRoll += (this.rollTo - this.swellRoll) * 0.02;
        if (this.afloat) {
            this.falling = 0.0;
            if (!Double.isNaN(this.wanted) && Math.abs(this.wanted - getY()) > 1.0E-4) {
                setPos(getX(), Math.abs(this.wanted - getY()) < 0.02 ? this.wanted : getY() + Mth.clamp((this.wanted - getY()) * 0.08, -0.25, 0.25), getZ());
            }
            return;
        }
        if (isDoomed()) {
            return;
        }
        this.falling = Math.min(0.8, this.falling + 0.02);
        Vec3 down = position().add(0.0, -this.falling, 0.0);
        if (blocked(down, getYRot(), 4) < 4) {
            setPos(down.x, down.y, down.z);
        } else {
            this.falling = 0.0;
        }
    }

    private static double mean(double... of) {
        double sum = 0.0;
        int n = 0;
        for (double v : of) {
            if (!Double.isNaN(v)) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    /** Degrees, the first above the second over {@code length} blocks. */
    private static double slope(double a, double b, double length) {
        return Double.isNaN(a) || Double.isNaN(b) ? 0.0 : Math.toDegrees(Math.atan2(a - b, length));
    }

    /** Level at {@code base}, heading {@code yaw}: where (side, forward) is. */
    static Vec3 flat(double side, double forward, Vec3 base, float yaw) {
        double sin = Math.sin(Math.toRadians(yaw));
        double cos = Math.cos(Math.toRadians(yaw));
        return new Vec3(base.x - sin * forward - cos * side, base.y, base.z + cos * forward - sin * side);
    }

    /** The height of the water's surface at (x, z), within a few blocks of {@code y}; NaN: none. */
    public double waterSurface(double x, double z, double y) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        for (int by = Mth.floor(y) + 5; by >= Mth.floor(y) - 6; by--) {
            FluidState fluid = level().getFluidState(pos.set(bx, by, bz));
            if (fluid.is(FluidTags.WATER)) {
                return by + fluid.getHeight(level(), pos);
            }
        }
        return Double.NaN;
    }

    // ------------------------------------------------------------------ under way

    /** Points on her (to starboard, up, forward) that mustn't be in a solid block: her keel, her sides under water and above it, and her tower. */
    static final Vec3[] SOLID = solidPoints();

    private static Vec3[] solidPoints() {
        List<Vec3> points = new ArrayList<>();
        TakaoShape shape = TakaoShape.get();
        for (double f = -100.5; f <= 101.0; f += 3.1) {
            double low = shape.halfBeam(f, false);
            double high = shape.halfBeam(f, true);
            for (int side = -1; side <= 1; side += 2) {
                points.add(new Vec3(side * low * 0.95, -2.0, f));
                points.add(new Vec3(side * low * 0.7, -5.0, f));
                points.add(new Vec3(side * high * 0.98, 4.0, f));
            }
            if (Math.abs(f) < 92.0) {
                points.add(new Vec3(0.0, -7.0, f));
            }
        }
        for (double y : new double[] {12.0, 19.0, 26.0, 31.0}) {
            for (int side = -1; side <= 1; side += 2) {
                points.add(new Vec3(side * 5.0, y, 20.0));
                points.add(new Vec3(side * 5.0, y, 9.0));
            }
        }
        points.add(new Vec3(0.0, 15.0, 50.0));
        points.add(new Vec3(0.0, 15.0, -58.0));
        points.add(new Vec3(0.0, 22.0, -4.6));
        points.add(new Vec3(0.0, 22.0, -19.6));
        points.add(new Vec3(0.0, 38.0, 3.0));
        return points.toArray(new Vec3[0]);
    }

    /** How many of {@link #SOLID} would be in a solid block with her at {@code base}, heading {@code yaw} (stopping at {@code enough}). */
    int blocked(Vec3 base, float yaw, int enough) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int n = 0;
        for (Vec3 point : SOLID) {
            Vec3 p = flat(point.x, point.z, base, yaw);
            pos.set(Mth.floor(p.x), Mth.floor(p.y + point.y), Mth.floor(p.z));
            BlockState state = level().getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            VoxelShape solid = state.getCollisionShape(level(), pos);
            if (!solid.isEmpty() && solid.max(Direction.Axis.Y) > 0.25 && ++n >= enough) {     // (lily pads don't count)
                return n;
            }
        }
        return n;
    }

    /** Whether every chunk she'd be in at {@code base} is there. */
    /** Whether the ground (or sea) under all of her is loaded, at {@code base} heading {@code yaw}. */
    public static boolean loaded(Level level, Vec3 base, float yaw) {
        for (double f = -104.0; f <= 104.0; f += 26.0) {
            if (!level.hasChunkAt(BlockPos.containing(flat(0.0, f, base, yaw)))) {
                return false;
            }
        }
        return true;
    }

    /** Whether there's room for her at {@code base}: nothing solid anywhere along her, and none of another ship. */
    public boolean fits(Vec3 base, float yaw) {
        if (!loaded(level(), base, yaw) || blocked(base, yaw, 1) > 0) {
            return false;
        }
        TakaoPose there = new TakaoPose(base, yaw, 0.0, 0.0);
        for (TakaoEntity other : TakaoDecks.ships(level())) {
            if (other != this && !other.isRemoved() && touches(there, other.pose, 6.0)) {
                return false;
            }
        }
        for (Entity e : level().getEntities(this, new AABB(base, base).inflate(130.0, 45.0, 130.0), TakaoEntity::isVessel)) {
            if (vesselIn(there, e, 4.0)) {
                return false;
            }
        }
        return true;
    }

    /** Whether all of her would be over water at {@code base}, deep enough for her. */
    public boolean floatsAt(Vec3 base, float yaw) {
        for (double[] spot : FLOATS_AT) {
            Vec3 p = flat(spot[0], spot[1], base, yaw);
            double surface = waterSurface(p.x, p.z, base.y);
            if (Double.isNaN(surface) || Math.abs(surface - base.y) > 0.5) {
                return false;
            }
        }
        return true;
    }

    private static boolean isVessel(Entity e) {
        return e instanceof EmilyEntity || e instanceof ShinseiMaruEntity || e instanceof net.minecraft.world.entity.vehicle.Boat;
    }

    /** Whether {@code e} (an Emily, a boat) is within {@code room} of her hull at {@code there}. */
    private static boolean vesselIn(TakaoPose there, Entity e, double room) {
        if (e instanceof EmilyEntity plane) {
            for (AABB box : plane.boxes()) {
                Vec3 on = there.on(box.getCenter());
                double half = TakaoShape.get().halfBeam(on.z, true);
                if (half > 0.0 && Math.abs(on.x) < half + box.getXsize() * 0.5 + room) {
                    return true;
                }
            }
            return false;
        }
        Vec3 on = there.on(e.position());
        double long2 = e instanceof ShinseiMaruEntity ? 12.0 : 2.0;
        return Math.abs(on.z) < TakaoShape.HALF + long2 + room && Math.abs(on.x) < 10.0 + long2 + room;
    }

    /** Whether one of her at {@code a} would be within {@code room} of one at {@code b}. */
    private static boolean touches(TakaoPose a, TakaoPose b, double room) {
        if (a.pos().distanceToSqr(b.pos()) > 230.0 * 230.0) {
            return false;
        }
        for (double f = -100.0; f <= 100.0; f += 8.0) {
            for (int side = -1; side <= 1; side += 2) {
                double half = TakaoShape.get().halfBeam(f, true);
                Vec3 on = b.on(a.at(side * half, 2.0, f));
                double other = TakaoShape.get().halfBeam(Mth.clamp(on.z, -100.0, 100.0), true);
                if (Math.abs(on.z) < TakaoShape.HALF + room && Math.abs(on.x) < other + room) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Who's near enough to be run into: the monsters, other ships, and planes on the water. */
    private void lookRound(ServerLevel level) {
        if (Math.abs(this.helm.speed) < 0.05) {
            this.near = List.of();
            return;
        }
        this.near = level.getEntities(this, new AABB(position(), position()).inflate(170.0, 60.0, 170.0),
                e -> e instanceof GodzillaEntity g && g.isAlive() && !g.isLyingInWait() || e instanceof KingGhidorahEntity || e instanceof GhidorahEntity
                        || e instanceof EmilyEntity || e instanceof ShinseiMaruEntity);
    }

    /** Whether, at {@code to}, she'd run into one of them (and hadn't already). */
    private boolean runsInto(Vec3 to, float yaw) {
        TakaoPose there = new TakaoPose(to, yaw, 0.0, 0.0);
        TakaoPose here = new TakaoPose(position(), getYRot(), 0.0, 0.0);
        for (TakaoEntity other : TakaoDecks.ships(level())) {
            if (other != this && !other.isRemoved() && !other.isDoomed() && touches(there, other.pose, 0.5)
                    && there.pos().distanceToSqr(other.position()) < here.pos().distanceToSqr(other.position())) {
                return true;
            }
        }
        for (Entity e : this.near) {
            if (e.isRemoved() || e.isPassenger()) {
                continue;
            }
            if (e instanceof EmilyEntity || e instanceof ShinseiMaruEntity) {
                if (vesselIn(there, e, 0.0) && !(e instanceof EmilyEntity plane && plane.isAirborne()) && gains(here, there, e.position())) {
                    return true;
                }
                continue;
            }
            // (a monster: as thick as he is at the water)
            if (e.getY() > to.y + 12.0) {
                continue;
            }
            Vec3 on = there.on(e.position());
            double body = 5.0 * (e instanceof GodzillaEntity g ? g.bodyScale() : 1.0);
            if (Math.abs(on.z) < TakaoShape.HALF + body * 0.6 && Math.abs(on.x) < TakaoShape.get().halfBeam(Mth.clamp(on.z, -100.0, 100.0), true) + body
                    && gains(here, there, e.position())) {
                return true;
            }
        }
        return false;
    }

    /** Whether going from {@code here} to {@code there} takes her on into {@code at}, not off it. */
    private static boolean gains(TakaoPose here, TakaoPose there, Vec3 at) {
        Vec3 a = here.on(at);
        Vec3 b = there.on(at);
        return Math.abs(b.z) < Math.abs(a.z) || Math.abs(b.x) < Math.abs(a.x);
    }

    /** Goes where her speed takes her, unless something's in the way of any of her. */
    private void move(ServerLevel level) {
        double speed = this.helm.speed;
        double turning = this.helm.turning;
        if (Math.abs(speed) < 1.0E-4 && turning == 0.0) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        float yaw = Mth.wrapDegrees(getYRot() + (float) (turning / 20.0));
        Vec3 to = ahead(position(), getYRot(), speed, turning);
        setDeltaMovement(to.subtract(position()));
        if (!loaded(level, to, yaw)) {
            setDeltaMovement(Vec3.ZERO);
            return;             // (the world ahead isn't there yet: she waits for it, her way kept)
        }
        int hits = blocked(to, yaw, Integer.MAX_VALUE);
        if (hits == 0 || hits < blocked(position(), getYRot(), Integer.MAX_VALUE)) {
            if (!runsInto(to, yaw)) {
                go(to, yaw);
                return;
            }
        } else {
            // (only her turning in the way? then she goes straight on)
            Vec3 on = ahead(position(), getYRot(), speed, 0.0);
            if (turning != 0.0 && blocked(on, getYRot(), 1) == 0 && !runsInto(on, getYRot())) {
                this.helm.turning = 0.0;
                go(on, getYRot());
                return;
            }
        }
        setDeltaMovement(Vec3.ZERO);
        this.helm.stopped();
        double hard = Math.abs(speed);
        if (hard > 1.0) {
            Vec3 bow = this.pose.at(0.0, 0.0, Math.signum(speed) * 96.0);
            level.playSound(null, bow.x, bow.y, bow.z, ModSounds.TAKAO_METAL_DAMAGE.get(), SoundSource.NEUTRAL, 8.0F, 0.6F);
            ModNetwork.shakeFromTakao(level, bow, 120.0, (float) Math.min(1.5, hard * 0.1), 1.2F);
            if (hard > 4.0) {
                harm(level, new Vec3(0.0, 1.0, Math.signum(speed) * 96.0), (float) ((hard - 4.0) * 25.0));
            }
        }
    }

    private void go(Vec3 to, float yaw) {
        setPos(to.x, to.y, to.z);
        setYRot(yaw);
    }

    // ------------------------------------------------------------------ on everyone's screen

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.serverPos = new Vec3(x, y, z);
        this.moved = true;
    }

    /** (Client) carried on by her speed between the server's updates, and eased to where it has her. */
    private void follow() {
        double speed = getSpeed();
        double turning = getTurning();
        boolean first = this.drawnTicks++ < 2;
        Vec3 on = ahead(position(), getYRot(), speed, turning);
        float yaw = getYRot() + (float) (turning / 20.0);
        float off = Mth.wrapDegrees(this.entityData.get(DATA_YAW) - yaw);
        setYRot(Mth.wrapDegrees(yaw + (first || Math.abs(off) > 20.0F ? off : off * 0.3F)));
        while (getYRot() - this.yRotO >= 180.0F) {
            this.yRotO += 360.0F;
        }
        while (getYRot() - this.yRotO < -180.0F) {
            this.yRotO -= 360.0F;
        }
        if (this.serverPos != null) {
            if (!this.moved) {
                this.serverPos = ahead(this.serverPos, getYRot(), speed, turning);
            }
            this.moved = false;
            Vec3 left = this.serverPos.subtract(on);
            double tick = Math.abs(speed) / 20.0;
            double ease = 0.1 + 0.2 * Mth.clamp((left.length() - 1.25 * tick) / (1.0 + tick), 0.0, 1.0);
            Vec3 to = first || left.lengthSqr() > 256.0 ? this.serverPos : left.lengthSqr() < 1.0E-6 ? this.serverPos : on.add(left.scale(ease));
            setPos(to.x, to.y, to.z);
        }
        setDeltaMovement(position().subtract(this.xo, this.yo, this.zo));
        this.heel += (this.entityData.get(DATA_HEEL) - this.heel) * 0.3;
        this.rudderO = this.rudderNow;
        this.rudderNow += (this.entityData.get(DATA_RUDDER) - this.rudderNow) * 0.5;
        followTurrets(first);
    }

    private void followTurrets(boolean first) {
        if (!level().isClientSide) {
            return;
        }
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            Vector3f to = this.entityData.get(DATA_TURRETS.get(i));
            this.turretYawO[i] = this.turretYaw[i];
            this.turretPitchO[i] = this.turretPitch[i];
            float turn = Mth.wrapDegrees(to.x() - this.turretYaw[i]);
            this.turretYaw[i] = Mth.wrapDegrees(this.turretYaw[i] + (first ? turn : turn * 0.6F));
            this.turretPitch[i] += (to.y() - this.turretPitch[i]) * (first ? 1.0F : 0.6F);
            this.shotAge[i] = Math.min(1000, this.shotAge[i] + 1);
        }
    }

    /** Turret {@code i}, trained {@code yaw} degrees to starboard, has just fired: everyone sees it, hears it, and she's thrown over by it. */
    void fired(ServerLevel level, int i, double yaw) {
        level.broadcastEntityEvent(this, (byte) (EVENT_FIRED + i));
        kicked(yaw);
        Vec3 at = this.pose.at(TakaoGuns.muzzle(i, yaw, this.guns.turret(i).pitch, 0));
        level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_CANNON_FIRE.get(), SoundSource.NEUTRAL, 16.0F, 0.94F + this.random.nextFloat() * 0.1F);
        ModNetwork.shakeFromTakao(level, at, 90.0, 0.9F, 0.5F);
    }

    private void kicked(double yaw) {
        this.kicking -= Math.sin(Math.toRadians(yaw)) * KICK;
    }

    @Override
    public void handleEntityEvent(byte id) {
        int i = id - EVENT_FIRED;
        if (i >= 0 && i < TakaoShape.TURRETS) {
            this.shotAge[i] = 0;
            this.freshShots |= 1 << i;
            kicked(this.entityData.get(DATA_TURRETS.get(i)).x());
            return;
        }
        super.handleEntityEvent(id);
    }

    // ------------------------------------------------------------------ her crew

    private int capacity() {
        return Math.min(SEATS, Config.TAKAO_CAPACITY.get());
    }

    /** Which seat {@code who} is in; -1: none. */
    public int seatOf(@Nullable Entity who) {
        if (who != null) {
            for (int i = 0; i < SEATS; i++) {
                if (this.crew[i] == who.getId()) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Nullable
    public Player inSeat(int seat) {
        if (this.crew[seat] != 0) {
            for (Entity e : getPassengers()) {
                if (e.getId() == this.crew[seat]) {
                    return e instanceof Player player ? player : null;
                }
            }
        }
        return null;
    }

    /** Whoever has her helm: her captain, or, with nobody in that seat, her navigation officer. */
    @Nullable
    public Player helmsman() {
        Player captain = inSeat(CAPTAIN);
        return captain != null ? captain : inSeat(NAVIGATION);
    }

    /** Whoever sits at turret {@code i}. */
    @Nullable
    public Player gunner(int i) {
        return inSeat(GUNNERS + i);
    }

    public boolean isGunner(Player player) {
        int seat = seatOf(player);
        return seat >= GUNNERS && seat < GUNNERS + TakaoShape.TURRETS;
    }

    /** Whether {@code player} directs all her guns (her captain or her fire control officer). */
    public boolean directsGuns(Player player) {
        int seat = seatOf(player);
        return seat == CAPTAIN || seat == FIRE_CONTROL;
    }

    /** Whether turret {@code i} is {@code player}'s to point and fire: its own gunner's; with none, her captain's and her fire control officer's. */
    public boolean controls(Player player, int i) {
        Player gunner = gunner(i);
        return gunner != null ? gunner == player : directsGuns(player);
    }

    /** Where seat {@code seat} is on her. */
    public Vec3 place(int seat) {
        if (seat >= GUNNERS && seat < GUNNERS + TakaoShape.TURRETS) {
            int i = seat - GUNNERS;
            double yaw = Math.toRadians(getTurretYaw(i, 1.0F));
            return new Vec3(-Math.sin(yaw) * 1.4, TakaoShape.TURRET_UP[i] + TakaoShape.ROOF, TakaoShape.TURRET_FORWARD[i] - Math.cos(yaw) * 1.4);
        }
        Vec3 at = PLACES[Mth.clamp(seat, 0, SEATS - 1)];
        double floor = at == null ? Double.NaN : TakaoShape.get().floor(at.x, at.z, at.y + 0.5);
        return at == null ? new Vec3(0.0, 26.5, 16.0) : Double.isNaN(floor) ? at : new Vec3(at.x, floor, at.z);
    }

    private int freeSeat(int from) {
        int seats = capacity();
        for (int n = 0; n < seats; n++) {
            int seat = Math.floorMod(from + n, seats);
            if (this.crew[seat] == 0) {
                return seat;
            }
        }
        return -1;
    }

    private void syncCrew() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Ids", this.crew.clone());
        this.entityData.set(DATA_CREW, tag);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && !isDoomed() && (level().isClientSide || freeSeat(0) >= 0);
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (level().isClientSide) {
            return;
        }
        int seat = -1;
        for (int i = 0; i < SEATS; i++) {
            if (passenger.getUUID().equals(this.savedCrew[i])) {
                this.savedCrew[i] = null;
                if (this.crew[i] == 0) {
                    seat = i;
                }
            }
        }
        seat = seat >= 0 ? seat : freeSeat(0);
        if (seat >= 0) {
            this.crew[seat] = passenger.getId();
        }
        syncCrew();
        if (passenger instanceof LivingEntity living) {
            // (the server still has the keys he held on whatever he last rode, till his client next sends them)
            living.zza = 0.0F;
            living.xxa = 0.0F;
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        passenger.fallDistance = 0.0F;
        if (level().isClientSide) {
            return;
        }
        int seat = seatOf(passenger);
        this.leftSeat = seat;
        if (seat >= 0) {
            leave(seat);
            syncCrew();
        }
    }

    private void leave(int seat) {
        this.crew[seat] = 0;
        if (seat >= GUNNERS && seat < GUNNERS + TakaoShape.TURRETS) {
            this.guns.letGo(seat - GUNNERS);
        }
    }

    /** (Nobody's client moves her: the server does, by her captain's orders.) */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;               // (they stand to it)
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        int seat = seatOf(passenger);
        Vec3 at = this.pose.at(place(Math.max(0, seat)));
        move.accept(passenger, at.x, at.y, at.z);
    }

    /** Out of his seat, he's standing where it was; as she goes down, in the water well clear of her. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        int seat = this.leftSeat >= 0 ? this.leftSeat : Math.max(0, seatOf(passenger));
        if (isDoomed()) {
            return clearOfHer(place(seat), seat);
        }
        return this.pose.at(place(seat).add(0.0, 0.02, 0.0));
    }

    /** On the water abreast of {@code from} (a place on her), well out from her side. */
    private Vec3 clearOfHer(Vec3 from, int n) {
        Vector3f hurt = this.entityData.get(DATA_LIE);
        int side = hurt.x() < 0.0F ? 1 : -1;            // (off her high side)
        Vec3 best = null;
        for (int way : new int[] {side, -side}) {
            for (double out = 32.0 + n % 3 * 2.0; out >= 14.0; out -= 6.0) {
                Vec3 at = flat(way * out, from.z, position(), getYRot());
                BlockPos pos = BlockPos.containing(at);
                if (!level().hasChunkAt(pos)) {
                    continue;
                }
                double surface = waterSurface(at.x, at.z, getY());
                Vec3 on = new Vec3(at.x, Double.isNaN(surface) ? at.y : surface, at.z);
                if (level().getBlockState(BlockPos.containing(on)).getCollisionShape(level(), BlockPos.containing(on)).isEmpty()) {
                    return on;
                }
                best = best == null ? on : best;
            }
        }
        return best != null ? best : position().add(0.0, 1.0, 0.0);
    }

    /**
     * Whether she goes with her captain as they leave the game (as a boat does): only with nobody else on her at all.
     */
    @Override
    public boolean hasExactlyOnePlayerPassenger() {
        if (!super.hasExactlyOnePlayerPassenger() || getPassengers().size() != 1) {
            return false;
        }
        for (Player player : level().players()) {
            if (player.getVehicle() != this && over(player.position())) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code at} is over some of her, no more than a mast's height up. */
    boolean over(Vec3 at) {
        Vec3 on = this.pose.on(at);
        return TakaoShape.column(on.x, on.z) >= 0 && on.y > -1.0 && on.y < 60.0;
    }

    // ------------------------------------------------------------------ orders (network.TakaoPacket)

    /** Someone's client: only what's theirs to order is heeded. */
    public void order(ServerPlayer from, TakaoPacket order) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        switch (order.action()) {
            case BOARD -> board(from);
            case STRIKE -> knock(level, from);
            case DECK -> TakaoDecks.standing(this, from, order.at());
            case EGG -> {
                if (finite(order.at()) && (from.getVehicle() == this || !from.isPassenger() && inReach(from))
                        && TakaoEggs.use(level, this, from, order.arg() == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, order.at()) == null) {
                    say(from, "egg");
                }
            }
            default -> {
                if (from.getVehicle() == this && !isDoomed()) {
                    command(level, from, order);
                }
            }
        }
    }

    private void command(ServerLevel level, ServerPlayer from, TakaoPacket order) {
        boolean helmsman = from == helmsman();
        boolean guns = directsGuns(from) || isGunner(from);
        switch (order.action()) {
            case THROTTLE -> {
                if (helmsman) {
                    setThrottle(order.arg() == 0 ? TakaoHelm.Throttle.STOP : this.throttle.next(Mth.clamp(order.arg(), -1, 1)));
                }
            }
            case ENGINES -> {
                if (helmsman) {
                    toggleEngines(level, from);
                }
            }
            case ANCHOR -> {
                if (helmsman) {
                    this.anchored = !this.anchored;
                    say(from, this.anchored ? "anchor_down" : "anchor_up");
                    Vec3 bow = this.pose.at(0.0, 6.0, 90.0);
                    level.playSound(null, bow.x, bow.y, bow.z, SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 5.0F, 0.5F);
                }
            }
            case HORN -> {
                if (helmsman) {
                    Vec3 funnel = this.pose.at(0.0, 26.0, -4.6);
                    level.playSound(null, funnel.x, funnel.y, funnel.z, ModSounds.TAKAO_SHIP_HORN.get(), SoundSource.NEUTRAL, 16.0F, 1.0F);
                }
            }
            case MODE -> {
                if (directsGuns(from)) {
                    TakaoGuns.Mode[] all = TakaoGuns.Mode.values();
                    TakaoGuns.Mode next = all[(this.guns.mode().ordinal() + 1) % all.length];
                    this.guns.setMode(next.finds() && !Config.TAKAO_AUTO_TARGETING.get() ? TakaoGuns.Mode.HOLD_FIRE : next);
                    tellMode(from);
                }
            }
            case AIM -> {
                if (guns && finite(order.at()) && order.at().distanceTo(position()) < 520.0) {
                    this.guns.point(from, order.arg(), order.at());
                }
            }
            case FIRE -> {
                if (guns) {
                    this.guns.fire(level, from, order.arg());
                }
            }
            case BROADSIDE -> {
                if (guns && this.guns.broadside(from) == 0) {
                    say(from, "no_guns_bear");
                }
            }
            case SEAT -> change(from, order.arg());
            default -> {
            }
        }
    }

    private static boolean finite(Vec3 at) {
        return Double.isFinite(at.x) && Double.isFinite(at.y) && Double.isFinite(at.z);
    }

    public void setThrottle(TakaoHelm.Throttle throttle) {
        this.throttle = throttle;
    }

    /** (For the in-game checks too.) */
    public void setEngines(boolean on) {
        this.enginesOn = on;
    }

    public void setAnchored(boolean anchored) {
        this.anchored = anchored;
    }

    private void toggleEngines(ServerLevel level, Player from) {
        if (!this.enginesOn && this.damage.engines() <= 0.0) {
            say(from, "engines_dead");
            return;
        }
        this.enginesOn = !this.enginesOn;
        say(from, this.enginesOn ? "engines_started" : "engines_stopped");
        engineSound(level, this.enginesOn ? ModSounds.TAKAO_ENGINE_START.get() : ModSounds.TAKAO_ENGINE_SHUTDOWN.get());
    }

    private void say(Player to, String key, Object... with) {
        to.displayClientMessage(Component.translatable("message.godzillaminusone.takao." + key, with), true);
    }

    void tellMode(Player player) {
        say(player, "mode", Component.translatable("hud.godzillaminusone.takao.mode." + this.guns.mode().name().toLowerCase(java.util.Locale.ROOT)));
    }

    private boolean inReach(Player player) {
        Vec3 on = this.pose.on(player.getEyePosition());
        return TakaoShape.get().nearest(on).distanceTo(on) < 9.0 || over(player.position());
    }

    private void board(ServerPlayer player) {
        if (player.isPassenger() || player.isSpectator() || isDoomed() || this.battle != null || !inReach(player)) {
            return;
        }
        if (freeSeat(0) < 0) {
            say(player, "full");
            return;
        }
        if (player.startRiding(this)) {
            tellSeat(player);
        }
    }

    private void tellSeat(Player player) {
        int seat = seatOf(player);
        if (seat >= 0) {
            say(player, "seat", Component.translatable("hud.godzillaminusone.takao.seat." + seat));
        }
    }

    /** Along to the next free seat ({@code to} less than 0), or to that one if it's free. */
    private void change(Player player, int to) {
        int now = seatOf(player);
        if (now < 0) {
            return;
        }
        int seat = to < 0 ? freeSeat(now + 1) : to < capacity() && this.crew[to] == 0 ? to : -1;
        if (seat < 0) {
            say(player, "no_seat");
            return;
        }
        leave(now);
        this.crew[seat] = player.getId();
        syncCrew();
        tellSeat(player);
    }

    /** Struck by a player crouching: she goes back in her item (at once in creative; else a few blows, with nobody aboard). */
    private void knock(ServerLevel level, ServerPlayer player) {
        if (!inReach(player) || player.isSpectator() || isDoomed() || !player.isSecondaryUseActive()) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            if (!getPassengers().isEmpty()) {
                return;
            }
            if (this.tickCount - this.lastBlow > 60) {
                this.blows = 0;
            }
            if (this.tickCount - this.lastBlow < 4) {
                return;
            }
            this.lastBlow = this.tickCount;
            if (++this.blows < 8) {
                return;
            }
            if (this.damage.share() > 0.999 && level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                player.drop(new ItemStack(ModItems.TAKAO.get()), false);
            } else if (this.damage.share() <= 0.999) {
                say(player, "hurt");        // (no getting her repaired by picking her up)
                return;
            }
        }
        ejectPassengers();
        discard();
    }

    // ------------------------------------------------------------------ what's done to her

    /**
     * A blow of {@code amount} landing at {@code at}: that part of her is hurt by it, and the turret there if there is one.
     * False: she's past being hurt.
     */
    public boolean struck(ServerLevel level, Vec3 at, float amount, @Nullable Entity by) {
        if (isDoomed() || isRemoved() || isInvulnerable() || amount <= 0.0F) {
            return false;
        }
        if (isBlownApart()) {
            return false;
        }
        Vec3 on = TakaoShape.get().nearest(this.pose.on(at));
        harm(level, on, amount);
        Vec3 where = this.pose.at(on);
        level.playSound(null, where.x, where.y, where.z, ModSounds.TAKAO_METAL_DAMAGE.get(), SoundSource.NEUTRAL, 9.0F, 0.75F + this.random.nextFloat() * 0.2F);
        ModNetwork.sendNear(level, where, 256.0, new FxPacket(FxPacket.Type.TAKAO_HULL_HIT, where, Mth.clamp(amount / 150.0F, 0.4F, 1.6F), 0.0F));
        return true;
    }

    private void harm(ServerLevel level, Vec3 on, float amount) {
        if (isDoomed() || amount <= 0.0F || isInvulnerable() || this.battle != null) {
            return;             // (in her battle with him, it's he who's the end of her: anything else is only seen to hit her)
        }
        double before = this.damage.share();
        this.damage.take(on, amount);
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoGuns.Turret turret = this.guns.turret(i);
            if (turret.health > 0.0F && on.y > TakaoShape.TURRET_UP[i] - 4.0 && Math.hypot(on.x, on.z - TakaoShape.TURRET_FORWARD[i]) < 9.0) {
                turret.health = Math.max(0.0F, turret.health - amount);
                if (turret.health <= 0.0F) {
                    Vec3 at = this.pose.at(0.0, TakaoShape.TURRET_UP[i] + 3.0, TakaoShape.TURRET_FORWARD[i]);
                    level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, 8.0F, 1.2F);
                    ModNetwork.sendNear(level, at, 256.0, new FxPacket(FxPacket.Type.TANK_BLAST, at, 1.6F, 0.0F));
                }
            }
        }
        double now = this.damage.share();
        if (now <= 0.0) {
            sink(level);
        } else if ((before > 0.5 && now <= 0.5 || before > 0.25 && now <= 0.25) && this.tickCount - this.warnedAt > 100) {
            this.warnedAt = this.tickCount;
            Vec3 bridge = this.pose.at(0.0, 26.0, 12.0);
            level.playSound(null, bridge.x, bridge.y, bridge.z, ModSounds.TAKAO_ALARM.get(), SoundSource.NEUTRAL, 6.0F, 1.0F);
        }
    }

    /** An atomic breath's beam meets her at {@code at}: it's the end of her, whatever she had left. */
    public void atomicHit(ServerLevel level, Vec3 at, @Nullable Entity by) {
        if (isDoomed() || isRemoved() || isInvulnerable() || this.battle != null) {
            return;
        }
        Vec3 on = TakaoShape.get().nearest(this.pose.on(at));
        if (!Config.TAKAO_BREATH_KILLS.get()) {
            if (this.tickCount - this.breathAt > 100) {
                this.breathAt = this.tickCount;     // (once a breath)
                struck(level, at, ATOMIC_DAMAGE, by);
            }
            return;
        }
        this.damage.take(on, 1.0F);
        this.entityData.set(DATA_STRUCK, on.toVector3f());
        doom(level, TakaoFate.ATOMIC, Config.TAKAO_ATOMIC_TIME.get());
        Vec3 where = this.pose.at(on);
        ModNetwork.shakeFromTakao(level, where, 200.0, 2.5F, 1.5F);
        level.playSound(null, where.x, where.y, where.z, ModSounds.TAKAO_ATOMIC_DESTRUCTION.get(), SoundSource.NEUTRAL, 16.0F, 1.0F);
    }

    private static final float ATOMIC_DAMAGE = 1500.0F;

    /** (The battle broken off with her half wrecked) she goes down, slowly. */
    void founder(ServerLevel level, int side) {
        this.damage.take(new Vec3(8.0 * side, -2.0, 12.0), 1.0F);
        sink(level);
    }

    /** What's been done to her is too much: she goes down, slowly. */
    void sink(ServerLevel level) {
        doom(level, TakaoFate.SINKING, Config.TAKAO_SINKING_TIME.get());
        Vec3 at = this.pose.at(0.0, 5.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_SINKING.get(), SoundSource.NEUTRAL, 14.0F, 1.0F);
        engineSound(level, ModSounds.TAKAO_ENGINE_SHUTDOWN.get());
    }

    private void doom(ServerLevel level, int fate, double seconds) {
        Vector3f lie = this.entityData.get(DATA_LIE);
        // (never quite upright: it's from which way she already leans that everyone knows which way she goes)
        float list = Math.max(0.05F, Math.abs(lie.x())) * this.damage.side();
        float trim = Math.max(0.02F, Math.abs(lie.y())) * this.damage.end();
        this.entityData.set(DATA_LIE, new Vector3f(list, trim, lie.z()));
        this.entityData.set(DATA_FATE_AT, level.getGameTime());
        this.entityData.set(DATA_FATE_TICKS, (int) Math.round(seconds * 20.0));
        this.entityData.set(DATA_FATE, fate);
        this.enginesOn = false;
        this.throttle = TakaoHelm.Throttle.STOP;
        this.anchored = false;
        for (Entity e : getPassengers()) {
            if (e instanceof Player player) {
                say(player, fate == TakaoFate.ATOMIC ? "destroyed" : "sinking");
            }
        }
    }

    /** What bursts as an atomic breath tears her apart: when (a share of it all), where (to starboard, up, forward) and how big. */
    public static final double[][] BURSTS = {{0.05, 0.0, 5.0, 0.0, 3.0}, {0.08, 2.0, 7.0, -14.0, 1.6}, {0.11, -2.0, 8.0, 40.0, 1.8}, {0.14, 1.0, 8.0, -62.0, 1.8},
            {0.17, 3.0, 14.0, 9.0, 1.5}, {0.20, -3.0, 7.0, 63.0, 1.7}, {0.225, 0.0, 12.0, -5.0, 1.6}, {0.25, 2.0, 7.0, -82.0, 1.4},
            {0.30, 0.0, 9.0, 32.0, 4.2}, {0.315, 0.0, 9.0, -54.0, 3.6}, {0.36, 0.0, 20.0, 8.0, 2.0}, {0.42, 0.0, 6.0, 78.0, 1.8}, {0.48, 0.0, 6.0, -30.0, 2.2}};
    /** ...and as she sinks by herself: fires reaching her magazines and boilers. */
    public static final double[][] SINKING_BURSTS = {{0.03, 2.0, 7.0, -14.0, 1.5}, {0.09, -2.0, 7.0, 44.0, 1.4}, {0.2, 1.0, 9.0, -8.0, 1.6}, {0.34, 0.0, 8.0, 30.0, 1.7},
            {0.47, 0.0, 7.0, -58.0, 1.6}, {0.6, 0.0, 12.0, 6.0, 1.8}};

    /** Which bursts there are for {@code fate}, the first of an atomic breath's where it struck. */
    public Vec3 burstAt(double[] burst) {
        return getFate() == TakaoFate.ATOMIC && burst == BURSTS[0] ? getStruckAt() : new Vec3(burst[1], burst[2], burst[3]);
    }

    private void goDown(ServerLevel level) {
        float age = getFateAge(0.0F);
        int length = getFateLength();
        boolean atomic = getFate() == TakaoFate.ATOMIC;
        for (double[] burst : atomic ? BURSTS : SINKING_BURSTS) {
            if ((int) (burst[0] * length) == (int) age) {
                burst(level, this.pose.at(burstAt(burst)), burst[4], atomic);
            }
        }
        // whoever hasn't abandoned her by then is taken off her
        if (age >= length * (atomic ? 0.2 : 0.62) && !getPassengers().isEmpty()) {
            for (Entity e : List.copyOf(getPassengers())) {
                e.stopRiding();
                e.fallDistance = 0.0F;
            }
        }
        if (age >= length) {
            ejectPassengers();
            discard();
        }
    }

    /** One of them: seen by everyone (client.TakaoEffects draws it, off the same list), heard, felt, and no good to be near. */
    private void burst(ServerLevel level, Vec3 at, double size, boolean atomic) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, (float) (6.0 + 3.0 * size), (float) (1.15 - 0.1 * size));
        ModNetwork.shakeFromTakao(level, at, 60.0 + 40.0 * size, (float) (0.6 * size), 1.0F);
        DamageSource source = level.damageSources().explosion(null, null);
        double radius = 4.0 + 3.0 * size;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                e -> e.isAlive() && e.getVehicle() != this && !(e instanceof GodzillaEntity) && !(e instanceof KingGhidorahEntity) && !(e instanceof GhidorahEntity))) {
            e.hurt(source, (float) (8.0 * size));
        }
        if (Config.TAKAO_BLOCK_DESTRUCTION.get() && atomic && size > 2.0 && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            level.explode(null, at.x, Math.min(at.y, getY()), at.z, (float) (3.0 * size), Level.ExplosionInteraction.MOB);
        }
    }

    /** (Explosions and heavy blows are found against her hull, not her box: {@link TakaoDecks}, {@link #struck}.) */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    // ------------------------------------------------------------------ as an entity

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return InteractionResult.PASS;      // (her decks' own: TakaoTile, by way of network.TakaoPacket)
    }

    @Override
    public boolean skipAttackInteraction(Entity by) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.TAKAO.get());
    }

    @Override
    protected boolean updateInWaterStateAndDoFluidPushing() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    /** (client) Drawn this frame already: see client.render.EmilyUnbuilt. */
    public boolean drawn;

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 420.0 * 420.0;
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!this.posed) {
            // (where she is, from the moment she's there: not only once she's ticked)
            this.pose = this.poseO = this.deckPose = new TakaoPose(position(), getYRot(), 0.0, 0.0);
        }
        TakaoDecks.add(this);
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        TakaoDecks.remove(this);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.helm.speed = tag.getDouble("Speed");
        this.helm.turning = tag.getDouble("Turning");
        this.helm.rudder = tag.getDouble("Rudder");
        this.helm.heel = tag.getDouble("Heel");
        this.throttle = TakaoHelm.Throttle.values()[Mth.clamp(tag.contains("Throttle") ? tag.getInt("Throttle") : TakaoHelm.Throttle.STOP.ordinal(),
                0, TakaoHelm.Throttle.values().length - 1)];
        this.enginesOn = tag.getBoolean("Engines");
        this.steam = tag.getDouble("Steam");
        this.anchored = tag.getBoolean("Anchored");
        if (tag.contains("Damage")) {
            this.healthKnown = true;
            this.damage.load(tag.getCompound("Damage"));
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                CompoundTag t = tag.getCompound("Turret" + i);
                TakaoGuns.Turret turret = this.guns.turret(i);
                turret.health = t.getFloat("Health");
                turret.yaw = t.getDouble("Yaw");
                turret.pitch = t.getDouble("Pitch");
                turret.reload = t.getInt("Reload");
            }
            this.guns.setMode(TakaoGuns.Mode.values()[Mth.clamp(tag.getInt("Mode"), 0, TakaoGuns.Mode.values().length - 1)]);
        }
        for (int i = 0; i < SEATS; i++) {
            this.savedCrew[i] = tag.hasUUID("Seat" + i) ? tag.getUUID("Seat" + i) : null;
        }
        int fate = tag.getInt("Fate");
        if (fate != TakaoFate.AFLOAT) {
            this.entityData.set(DATA_FATE_AT, level().getGameTime() - tag.getInt("FateAge"));
            this.entityData.set(DATA_FATE_TICKS, Math.max(1, tag.getInt("FateLength")));
            this.entityData.set(DATA_STRUCK, new Vector3f(tag.getFloat("StruckX"), tag.getFloat("StruckY"), tag.getFloat("StruckZ")));
            this.entityData.set(DATA_FATE, fate);
        }
        this.entityData.set(DATA_LIE, new Vector3f(tag.getFloat("List"), tag.getFloat("Trim"), tag.getFloat("Sunk")));
        this.entityData.set(DATA_YAW, getYRot());
        this.posed = false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("Speed", this.helm.speed);
        tag.putDouble("Turning", this.helm.turning);
        tag.putDouble("Rudder", this.helm.rudder);
        tag.putDouble("Heel", this.helm.heel);
        tag.putInt("Throttle", this.throttle.ordinal());
        tag.putBoolean("Engines", this.enginesOn);
        tag.putDouble("Steam", this.steam);
        tag.putBoolean("Anchored", this.anchored);
        if (this.healthKnown) {
            tag.put("Damage", this.damage.save());
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                TakaoGuns.Turret turret = this.guns.turret(i);
                CompoundTag t = new CompoundTag();
                t.putFloat("Health", turret.health);
                t.putDouble("Yaw", turret.yaw);
                t.putDouble("Pitch", turret.pitch);
                t.putInt("Reload", turret.reload);
                tag.put("Turret" + i, t);
            }
            tag.putInt("Mode", this.guns.mode().ordinal());
        }
        for (Entity e : getPassengers()) {
            int seat = seatOf(e);
            if (seat >= 0) {
                tag.putUUID("Seat" + seat, e.getUUID());
            }
        }
        Vector3f lie = this.entityData.get(DATA_LIE);
        tag.putFloat("List", lie.x());
        tag.putFloat("Trim", lie.y());
        tag.putFloat("Sunk", lie.z());
        if (isDoomed()) {
            Vector3f struck = this.entityData.get(DATA_STRUCK);
            tag.putInt("Fate", getFate());
            tag.putInt("FateAge", (int) getFateAge(0.0F));
            tag.putInt("FateLength", getFateLength());
            tag.putFloat("StruckX", struck.x());
            tag.putFloat("StruckY", struck.y());
            tag.putFloat("StruckZ", struck.z());
        }
    }

    // ------------------------------------------------------------------ GeckoLib (posed by client.render.TakaoRenderer)

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
