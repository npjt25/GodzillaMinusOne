package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animatable.model.CoreGeoModel;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.keyframe.event.ParticleKeyframeEvent;
import software.bernie.geckolib.core.keyframe.event.SoundKeyframeEvent;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

/**
 * The Odo Island Monster: Godzilla Minus One in his earlier, dinosaur-like form (Monster122's Godzillasaurus,
 * about 14 blocks tall).
 *
 * <ul>
 *   <li>Left alone he wanders. Come within {@link #PROXIMITY} blocks and he charges you, biting and stomping.</li>
 *   <li>Spotted, he goes into a frenzy: seen by a player (a player looking at him within {@link #SPOT_RANGE} blocks,
 *       or one in his own sight within {@link #SIGHT_RANGE}), he roars, then runs down whoever spotted him, faster,
 *       biting and stomping harder and twice as often, and doesn't let up for {@link #FRENZY_TICKS} ticks, crashing
 *       through whatever is in his way.</li>
 *   <li>Caught in the beam of a searchlight someone is working, he whips round to it and rears up roaring ({@link OdoMove#REACT}),
 *       then
 *       charges the searchlight and smashes it. He calms down a moment, looking about him where it was
 *       ({@link #LOOK_ABOUT_TICKS}). Then he hunts whoever was working it: he doesn't know where they are, he searches
 *       round where they were ({@link #SEARCH_TICKS}) until he sees them. (A searchlight sweeping on its own, with nobody
 *       at it, doesn't bother him.)</li>
 *   <li>What he sees and hears, and what he makes of it: {@link OdoMind}, {@link OdoSenses}. His bites, his stomp and his
 *       grab: {@link OdoAttacks}. How he gets about: {@link OdoMoveControl}.</li>
 *   <li>Once he's killed a player he calms down and goes back to wandering.</li>
 *   <li>As hard to kill as the Wither (its 300 health, its armour). Down to a quarter of it, he gives up: he runs for
 *       the sea, goes under and is gone (no sea near: he runs from whoever's about and is gone once nobody's near).</li>
 *   <li>Caught in a nuclear bomb's blast he doesn't die: he collapses, burnt to a crisp, and three minutes later he
 *       rises again as Godzilla.</li>
 * </ul>
 */
public class OdoIslandMonsterEntity extends Monster implements GeoEntity {
    public static final int STATE_CALM = 0;
    public static final int STATE_ANGRY = 1;
    public static final int STATE_BURNT = 2;

    /** How close you can get before he charges. */
    public static final double PROXIMITY = 16.0;
    /** The Wither's health and armour. */
    public static final double MAX_HEALTH = 300.0;
    public static final double ARMOR = 4.0;
    /** After the searchlight's smashed, he searches for whoever was working it this long (unless he sees them first). */
    public static final int SEARCH_TICKS = 45 * 20;
    /** How far off where they were that he starts looking (he doesn't know where they are). */
    private static final double SEARCH_GUESS = 14.0;
    /** The roar he strides at a searchlight with (animation.odo.roar_stride: 4.8 s). */
    public static final int STRIDE_ROAR_TICKS = 96;
    /** Having killed a player, this long before anyone else catches his eye. */
    private static final int SATED_TICKS = 100;
    /** How far (blocks) he looks for the sea to flee to. */
    private static final int SEA_SEARCH = 192;
    /** Fleeing with no sea to make for: he's gone once nobody's within this, or after this long. */
    private static final double FLEE_UNSEEN = 64.0;
    private static final int FLEE_GIVE_UP = 60 * 20;
    /** Three minutes lying burnt before he becomes Godzilla. */
    public static final int BURNT_TICKS = 3 * 60 * 20;
    private static final int SPOTLIGHT_RAGE = 60 * 20;
    private static final int PROXIMITY_RAGE = 20 * 20;
    /** At a searchlight, or for the sea. */
    private static final double RUN_SPEED = 1.75;
    /** After someone (his pace goes by the square of it: about a fifth slower). */
    private static final double CHASE_SPEED = 1.55;
    /** The searchlight smashed, he stands looking about him where it was this long before he goes looking for whoever worked it. */
    public static final int LOOK_ABOUT_TICKS = 5 * 20;
    /** Meaning to stomp, he walks right up to them; not there in this long, he bites. */
    private static final int STOMP_APPROACH_TICKS = 50;
    /** After someone, he runs till he's this close. */
    private static final double RUNS_TILL = 9.0;
    /** His jaws come down about this far ahead of him. */
    private static final double BITES_AT = 7.0;
    /** Caught in another beam this soon, he goes straight for it: he's only just roared at one. */
    private static final int LIGHT_ROARED = 12 * 20;
    /** This far into his roar at a searchlight (seconds, OdoMove.REACT) his head's down and he's off at it. */
    private static final double LIGHT_CHARGE = 1.6;
    /** The searchlight he's after hasn't been on him this long: another may draw him off it. */
    private static final int LIGHT_OFF = 60;
    /** A player looking at him from this far away (with nothing in between) sets him off... */
    public static final double SPOT_RANGE = 64.0;
    /** ...and so does a player he sees this close. */
    public static final double SIGHT_RANGE = 32.0;
    /** How long a frenzy lasts (renewed every time he's spotted again). */
    public static final int FRENZY_TICKS = 90 * 20;
    private static final UUID FRENZY_SPEED_ID = UUID.fromString("4f3b2a39-6d8e-4f7c-9a55-0d2b8a1f6c01");
    private static final UUID FRENZY_DAMAGE_ID = UUID.fromString("9c1d7e42-3b6a-4d18-8f2e-5a7c0b9e4d02");
    private static final AttributeModifier FRENZY_SPEED = new AttributeModifier(FRENZY_SPEED_ID, "Odo frenzy speed", 0.35,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final AttributeModifier FRENZY_DAMAGE = new AttributeModifier(FRENZY_DAMAGE_ID, "Odo frenzy damage", 0.6,
            AttributeModifier.Operation.MULTIPLY_TOTAL);

    // About where his jaws snap shut (blocks: right, up, forward): for a searchlight, or something built, as big as he bites
    // through. (Whoever's in them, really: OdoAttacks.)
    private static final Vec3 JAWS = new Vec3(0.6, 3.6, 7.2);
    private static final double BITE_RADIUS = 4.5;
    private static final double STOMP_RADIUS = 6.0;
    /** Going for a searchlight, a player who comes this close draws him off it. */
    private static final double DISTRACTED_BY_PLAYER = 12.0;
    /** Within this many blocks of a searchlight he can't reach, he tears down whatever it stands on or behind. */
    private static final double TEAR_DOWN_RANGE = 14.0;
    /** How long a roar holds him. */
    private static final int ROAR_LENGTH = 110;
    /** animation.odo.roar opens his jaws 1.5 s in: that's when the roar's sound goes out. */
    private static final int ROAR_SOUND_AT = ROAR_LENGTH - 30;
    /** His roars carry this far; from {@link #FAR_ROAR_DISTANCE} on, listeners hear the distant roar (odo.roar_far). */
    public static final double ROAR_RANGE = 400.0;
    public static final double FAR_ROAR_DISTANCE = 100.0;
    /** Hunting a searchlight, if he's made no headway for this long he tears down whatever's in the way... */
    private static final int STUCK_TICKS = 40;
    /** ...and if he still can't get at it after this long, he gives up on the light and goes for whoever worked it. */
    private static final int GIVE_UP_TICKS = 30 * 20;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.odo.idle");
    private static final RawAnimation IDLE_ANGRY = RawAnimation.begin().thenLoop("animation.odo.idle_angry");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.odo.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("animation.odo.run");
    private static final RawAnimation BURNT = RawAnimation.begin().thenPlayAndHold("animation.odo.burnt");
    /** Each of his moves (OdoMove). */
    private static final RawAnimation[] MOVES = new RawAnimation[OdoMove.values().length];
    static {
        for (OdoMove move : OdoMove.values()) {
            MOVES[move.ordinal()] = RawAnimation.begin().thenPlay("animation.odo." + move.clip);
        }
    }
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.odo.roar");
    private static final RawAnimation ROAR_STRIDE = RawAnimation.begin().thenPlay("animation.odo.roar_stride");

    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_RUNNING = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.BOOLEAN);
    /** The move he's at (OdoMove), the game time it began, how fast it goes, and how his neck's bent to aim it (down, aside). */
    private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MOVE_START = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MOVE_PACE = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DOWN = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ASIDE = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.FLOAT);
    /** What he's about (OdoMind.Mood; +16: his head on one side at it). */
    private static final EntityDataAccessor<Integer> DATA_MOOD = SynchedEntityData.defineId(OdoIslandMonsterEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int rageTicks;
    private int frenzyTicks;
    /** Whoever set off his frenzy: he keeps coming for them, even out of sight. */
    @Nullable
    private LivingEntity frenzyTarget;
    private int burntTicks;
    private final OdoAttacks attacks = new OdoAttacks(this);
    private final OdoMind mind = new OdoMind(this);
    private final OdoMoveControl legs;
    private int roarTicks;
    private int roarCooldown;
    /** After spawning: his spawn cry (odo.spawn, 4 s) is still going, so he doesn't roar over it. */
    private int spawnCryTicks;
    private static final int SPAWN_CRY_TICKS = 80;
    /** The sound the roar under way makes (odo.roar, or odo.spotted when a searchlight caught him). */
    @Nullable
    private SoundEvent roarSound;
    // headway towards the hunted searchlight: the closest he's come (horizontally) and how long since he got closer
    private double lightBest = Double.MAX_VALUE;
    private int lightStuckTicks;
    // and towards whoever he's going for: the closest he's come, how long since he got closer, and who it is
    private double chaseBest = Double.MAX_VALUE;
    private int chaseStuckTicks;
    private int chaseId = -1;
    /** Breaking through things: not again for this long (nothing in the way gave). */
    private int breakRest;
    /** How long he's been up against something he won't break calm. */
    private int against;
    /** Going too fast to stop: on past whoever got out of his way, to there. */
    @Nullable
    private Vec3 overrun;
    private boolean overran;
    /** The searchlight that caught him in its beam: he's going to smash it. */
    @Nullable
    private SearchlightEntity huntedLight;
    /** Whoever was working it: he goes after them next. */
    @Nullable
    private LivingEntity lightOperator;
    /** When the light he's after was last on him, and when he last roared at one; how many there've been. */
    private int litAt = -LIGHT_ROARED;
    private int roaredAt = -LIGHT_ROARED;
    private int lights;
    /** His roar is the stride at the searchlight (he moves as he roars). */
    private boolean striding;
    /** Searching for whoever worked the searchlight: where he's looking, and for how much longer. */
    @Nullable
    private Vec3 searchAt;
    private int searchTicks;
    /** Somewhere new to search: there first. */
    private boolean freshSearch;
    /** Looking about him where the searchlight was (ticks left), and where that was. */
    private int lookTicks;
    @Nullable
    private Vec3 lampAt;
    /** Whether his next attack's a stomp, and how long he's been walking up for it. */
    private boolean stompNext;
    private int stompApproach;
    /** Having killed a player: how long till anyone else catches his eye. */
    private int satedTicks;
    /** Down to a quarter of his health: running for the sea (where he's making for, if he's found it). */
    private boolean fleeing;
    @Nullable
    private Vec3 sea;
    private int fleeTicks;
    private int inSeaTicks;
    // client side: when he was burnt (for the embers cooling)
    private int burntSinceTick = -1;

    public OdoIslandMonsterEntity(EntityType<? extends OdoIslandMonsterEntity> type, Level level) {
        super(type, level);
        this.xpReward = 60;
        this.setMaxUpStep(2.5F);
        this.setPersistenceRequired();
        // far too big for vanilla pathfinding: he heads straight for where he's going (like Godzilla)
        this.legs = new OdoMoveControl(this);
        this.moveControl = this.legs;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 30.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.27D)
                .add(Attributes.FOLLOW_RANGE, 96.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, ARMOR);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, STATE_CALM);
        this.entityData.define(DATA_RUNNING, false);
        this.entityData.define(DATA_MOVE, OdoMove.NONE.ordinal());
        this.entityData.define(DATA_MOVE_START, 0);
        this.entityData.define(DATA_MOVE_PACE, 1.0F);
        this.entityData.define(DATA_DOWN, 0.0F);
        this.entityData.define(DATA_ASIDE, 0.0F);
        this.entityData.define(DATA_MOOD, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STATE.equals(accessor) && isBurnt()) {
            this.burntSinceTick = this.tickCount;
        }
        if (DATA_MOVE_START.equals(accessor) && level().isClientSide) {
            // (by his own ticks from here on: the world's clock jumps whenever the server puts it right)
            this.moveFrom = this.tickCount - (this.tickCount > 2 ? 0 : (int) level().getGameTime() - this.entityData.get(DATA_MOVE_START));
        }
        if (DATA_MOVE_START.equals(accessor) && level().isClientSide && getMove() != OdoMove.NONE) {
            Actions actions = actions();
            if (actions != null) {
                actions.cut();      // (the end of a roar, say: this now)
            }
        }
    }

    /** All of him goes the way his legs do (OdoMoveControl turns him); only his head turns by itself. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                OdoIslandMonsterEntity odo = OdoIslandMonsterEntity.this;
                odo.yBodyRot = odo.getYRot();
                odo.yHeadRot = Mth.rotateIfNecessary(odo.yHeadRot, odo.yBodyRot, odo.getMaxHeadYRot());
            }
        };
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide) {
            OdoSenses.THERE.add(this);
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        OdoSenses.THERE.remove(this);
        this.attacks.letGo(false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FleeGoal(this));
        this.goalSelector.addGoal(0, new LightGoal(this));
        this.goalSelector.addGoal(1, new ChargeGoal(this));
        this.goalSelector.addGoal(3, new SearchGoal(this));
        this.goalSelector.addGoal(4, new ProwlGoal(this));
        this.goalSelector.addGoal(5, new WanderGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Animal.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                p -> p.distanceTo(this) < PROXIMITY + 4.0 && !this.mind.leavesBe(p)
                        && (!Config.ODO_STEALTH.get() || this.mind.sees((Player) p) && this.mind.pounces((Player) p))));
    }

    // ------------------------------------------------------------------ state

    public int getState() {
        return this.entityData.get(DATA_STATE);
    }

    public boolean isBurnt() {
        return getState() == STATE_BURNT;
    }

    public boolean isRunning() {
        return this.entityData.get(DATA_RUNNING);
    }

    /**
     * Client side, as a player's shape (Walkers / ReMorphed: entity.PlayerOdo; Walkers draws it in their place but never
     * runs it): where the player is (so its sounds come from them), running or walking as they are.
     */
    public void prepareAsShape(Player player, boolean running) {
        setPosRaw(player.getX(), player.getY(), player.getZ());
        if (running != isRunning()) {
            this.entityData.set(DATA_RUNNING, running);
        }
        if (player.tickCount != this.drawnTick) {
            // (drawn every frame: a tick's walking once a tick)
            setYRot(player.yBodyRot);
            this.yBodyRot = player.yBodyRot;
            paced(Math.sqrt(Mth.square(player.getX() - player.xo) + Mth.square(player.getZ() - player.zo)), 0.0F, player.onGround(), player.tickCount);
        }
    }

    /** Seconds since he was burnt (client side), for the embers in his hide cooling down. */
    public float getBurntSeconds(float partialTick) {
        return this.burntSinceTick < 0 ? 0.0F : (this.tickCount - this.burntSinceTick + partialTick) / 20.0F;
    }

    public int getBurntTicksLeft() {
        return this.burntTicks;
    }

    /** For the game tests: how long until he rises as Godzilla. */
    public void setBurntTicksLeft(int ticks) {
        this.burntTicks = ticks;
    }

    private void setState(int state) {
        this.entityData.set(DATA_STATE, state);
    }

    /**
     * Caught in the beam of a searchlight someone is working: he goes into a frenzy, stares into the light and roars,
     * then charges it and smashes it ({@link LightGoal}); then he goes after whoever was working it.
     */
    public void spottedBy(SearchlightEntity light, @Nullable LivingEntity operator) {
        if (isBurnt() || !isAlive() || level().isClientSide) {
            return;
        }
        this.frenzyTicks = FRENZY_TICKS;
        setFrenzyModifiers(true);
        this.rageTicks = Math.max(this.rageTicks, SPOTLIGHT_RAGE);
        setState(STATE_ANGRY);
        SearchlightEntity after = getHuntedLight();
        if (after != null && after != light && (this.tickCount - this.litAt < LIGHT_OFF || distanceToSqr(light) > distanceToSqr(after) * 0.25)) {
            return; // (one at a time: he's on his way to another, and that one's on him, or this isn't so much nearer)
        }
        if (operator != null && operator.isAlive()) {
            this.lightOperator = operator;
            this.frenzyTarget = operator;
        }
        this.litAt = this.tickCount;
        if (after == light) {
            return; // (already on his way to it)
        }
        this.huntedLight = light;
        this.lampAt = light.position();
        this.lookTicks = 0;
        this.lightBest = Double.MAX_VALUE;
        this.lightStuckTicks = 0;
        this.searchAt = null;
        this.searchTicks = 0;
        this.mind.forget();
        this.overrun = null;
        this.attacks.cancel();
        super.setTarget(null);
        this.lights++;
        if (this.tickCount - this.roaredAt < LIGHT_ROARED) {
            return;
        }
        this.roaredAt = this.tickCount;
        this.roarCooldown = 200;
        this.roarSound = null;
        if (Config.ODO_LIGHT_REACTION.get()) {
            // round to it at once, reared up roaring; then his head down, and at it (LightGoal)
            this.roarTicks = 0;
            this.attacks.react();
        } else {
            lookAtLight(light, 180.0F);
            this.roarTicks = STRIDE_ROAR_TICKS;
            this.striding = true;
            triggerAnim("action", "roar_stride");
        }
        if (level() instanceof ServerLevel level) {
            roarOut(level, ModSounds.ODO_SPOTTED.get());
            ModNetwork.shake(level, position(), 48.0, Math.min(1.3F, 0.6F + 0.2F * this.lights), 0.6F);
        }
    }

    /** Whether he's done roaring at the searchlight, and off at it, his head coming down. */
    private boolean chargingLight() {
        return getMove() == OdoMove.REACT && moveSeconds(0.0F) > LIGHT_CHARGE;
    }

    /** Whether he's rounding on a searchlight that's just found him, reared up roaring. */
    public boolean isStartled() {
        return getMove() == OdoMove.REACT;
    }

    /** Whether he's roaring as he strides at a searchlight (for the game tests). */
    public boolean isStridingRoar() {
        return this.striding && this.roarTicks > 0;
    }

    /** Whether he's searching for whoever worked the searchlight (for the game tests). */
    public boolean isSearching() {
        return this.searchTicks > 0 && this.searchAt != null;
    }

    /** Where he's searching, or null (for the game tests). */
    @Nullable
    public Vec3 searchingAt() {
        return isSearching() ? this.searchAt : null;
    }

    /** Whether he's running for the sea (down to a quarter of his health). */
    public boolean isFleeing() {
        return this.fleeing;
    }

    /**
     * After the searchlight: he stands looking about him where it was, then goes looking for whoever worked it round
     * where they were (a guess: he doesn't know where they are), until he sees them or gives up.
     */
    private void searchFor(@Nullable LivingEntity who) {
        this.lightOperator = null;
        this.frenzyTarget = null;       // (or he'd be straight after them, wherever they are)
        super.setTarget(null);
        this.lookTicks = LOOK_ABOUT_TICKS;
        setState(STATE_CALM);
        if (who == null || !who.isAlive()) {
            return;
        }
        double a = this.random.nextDouble() * Math.PI * 2.0;
        double r = this.random.nextDouble() * SEARCH_GUESS;
        this.searchAt = who.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
        this.searchTicks = LOOK_ABOUT_TICKS + SEARCH_TICKS;
        this.rageTicks = Math.max(this.rageTicks, this.searchTicks);
    }

    /** Whether he's looking about him where the searchlight was (for the game tests). */
    public boolean isLookingAbout() {
        return this.lookTicks > 0;
    }

    /** Whether he's raising his foot to stomp, or lunging to bite (for the game tests). */
    public boolean isStomping() {
        return this.attacks.pending() && this.attacks.move() == OdoMove.STOMP;
    }

    public boolean isBiting() {
        return this.attacks.pending() && this.attacks.move().bites();
    }

    /** (Server side) his bites, stomp and grab; what he knows and means to do; how fast he's going, blocks a tick. */
    OdoAttacks attacks() {
        return this.attacks;
    }

    OdoMind mind() {
        return this.mind;
    }

    public double pace() {
        return this.legs.speed();
    }

    /** The move he's at, and how far into its clip he is (seconds). */
    public OdoMove getMove() {
        return OdoMove.values()[Mth.clamp(this.entityData.get(DATA_MOVE), 0, MOVES.length - 1)];
    }

    public double moveSeconds(float partialTick) {
        int ticks = level().isClientSide ? this.tickCount - this.moveFrom : (int) level().getGameTime() - this.entityData.get(DATA_MOVE_START);
        return Math.max(0.0, (ticks + partialTick) * this.entityData.get(DATA_MOVE_PACE) / 20.0);
    }

    int moveBegan() {
        return this.entityData.get(DATA_MOVE_START);
    }

    /** (OdoChecks) into a frenzy after {@code who}, as if they'd set him off. */
    void enterFrenzy(LivingEntity who) {
        frenzy(who, true);
    }

    void showMove(OdoMove move, double pace) {
        this.entityData.set(DATA_MOVE_START, (int) level().getGameTime());
        this.entityData.set(DATA_MOVE_PACE, (float) pace);
        this.entityData.set(DATA_MOVE, move.ordinal());
    }

    void showAim(float down, float aside) {
        this.entityData.set(DATA_DOWN, down);
        this.entityData.set(DATA_ASIDE, aside);
    }

    OdoMind.Mood getMood() {
        return OdoMind.Mood.of(this.entityData.get(DATA_MOOD) & 15);
    }

    /** Where his eyes are, his head as he has it turned. */
    Vec3 eyes() {
        double a = Mth.wrapDegrees(this.yHeadRot - this.yBodyRot) * Mth.DEG_TO_RAD;
        return locator(3.3 * Math.sin(a), 8.9, 4.7 + 3.3 * Math.cos(a));
    }

    /** For him he goes: out of his creeping up on them, or his staring. */
    void goFor(Player who) {
        this.mind.forget();
        frenzy(who, true);
    }

    /** Whoever he was after is out of his sight: he looks for them where he lost them. */
    void loseTrack(Vec3 at) {
        super.setTarget(null);
        this.overrun = null;
        this.searchAt = at;
        this.freshSearch = true;
        int least = Config.ODO_SEARCH_MIN.get() * 20;
        int ticks = least + this.random.nextInt(Math.max(1, Config.ODO_SEARCH_MAX.get() * 20 - least + 1));
        this.searchTicks = isFrenzied() ? Math.max(ticks, this.frenzyTicks) : ticks;
        this.rageTicks = Math.max(this.rageTicks, this.searchTicks);
        setState(STATE_ANGRY);
    }

    /** Something there, as he searches: there, then. */
    void searchAt(Vec3 at) {
        this.searchAt = at;
        this.searchTicks = Math.max(this.searchTicks, 200);
        this.freshSearch = true;
    }

    /** He's killed a player: his frenzy's over, and he goes back to wandering. */
    public void calmDown() {
        this.frenzyTicks = 0;
        this.frenzyTarget = null;
        setFrenzyModifiers(false);
        this.rageTicks = 0;
        this.lightOperator = null;
        this.huntedLight = null;
        this.searchAt = null;
        this.searchTicks = 0;
        this.lookTicks = 0;
        this.satedTicks = SATED_TICKS;
        this.overrun = null;
        this.mind.forget();
        super.setTarget(null);
        setState(STATE_CALM);
        this.entityData.set(DATA_RUNNING, false);
    }

    /** Down to a quarter of his health: he gives up, and runs for the sea. */
    private void startFleeing() {
        this.fleeing = true;
        this.fleeTicks = 0;
        this.inSeaTicks = 0;
        this.frenzyTicks = 0;
        this.frenzyTarget = null;
        setFrenzyModifiers(false);
        this.lightOperator = null;
        this.huntedLight = null;
        this.searchAt = null;
        this.searchTicks = 0;
        this.lookTicks = 0;
        this.attacks.cancel();
        this.mind.forget();
        this.overrun = null;
        super.setTarget(null);
        if (level() instanceof ServerLevel level) {
            this.sea = findSea(level);
        }
    }

    /**
     * The nearest open water deep enough to go under in (4 blocks or more), within {@link #SEA_SEARCH} blocks where it's
     * loaded, the sea's above all; or null.
     */
    @Nullable
    private Vec3 findSea(ServerLevel level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        int cx = getBlockX();
        int cz = getBlockZ();
        for (int dx = -SEA_SEARCH; dx <= SEA_SEARCH; dx += 8) {
            for (int dz = -SEA_SEARCH; dz <= SEA_SEARCH; dz += 8) {
                int x = cx + dx;
                int z = cz + dz;
                double d = (double) dx * dx + (double) dz * dz;
                if (d > (double) SEA_SEARCH * SEA_SEARCH || !level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (!level.getFluidState(pos.set(x, top, z)).is(net.minecraft.tags.FluidTags.WATER)
                        || !level.getFluidState(pos.set(x, top - 4, z)).is(net.minecraft.tags.FluidTags.WATER)) {
                    continue;
                }
                // (the sea before a pond)
                if (!level.getBiome(pos.set(x, top, z)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) {
                    d *= 4.0;
                }
                if (d < bestD) {
                    bestD = d;
                    best = new Vec3(x + 0.5, top, z + 0.5);
                }
            }
        }
        return best;
    }

    /** Fleeing: on for the sea, under it, and gone; or (no sea) from whoever's about, and gone once nobody's near. */
    private void tickFleeing(ServerLevel level) {
        this.fleeTicks++;
        if (this.sea == null && this.fleeTicks % 100 == 0) {
            this.sea = findSea(level);
        }
        if (this.sea != null) {
            if (isInWater()) {
                this.inSeaTicks++;
                // going under: down he goes, and is gone
                setDeltaMovement(getDeltaMovement().multiply(0.8, 1.0, 0.8).add(0.0, -0.08, 0.0));
                if (this.inSeaTicks % 5 == 0) {
                    level.sendParticles(ParticleTypes.BUBBLE, getX(), getY() + getBbHeight() * 0.6, getZ(), 30,
                            getBbWidth() * 0.5, 1.0, getBbWidth() * 0.5, 0.1);
                }
                if (isUnderWater() || this.inSeaTicks > 100) {
                    vanish(level);
                }
            }
            return;
        }
        Player near = level.getNearestPlayer(this, FLEE_UNSEEN);
        if (near == null && this.fleeTicks > 100 || this.fleeTicks > FLEE_GIVE_UP) {
            vanish(level);
        }
    }

    /** Gone (fled: under the sea, or away from everyone). */
    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 2.0, getZ(), 60, getBbWidth() * 0.5, 2.0, getBbWidth() * 0.5, 0.2);
        GodzillaMinusOne.LOGGER.debug("The Odo Island Monster fled at {}", blockPosition());
        discard();
    }

    /**
     * For the game tests' logs: what he's doing (running goals, where his move control is taking him, whether he's
     * walking into something or on the ground, his motion, how much of his box is inside blocks).
     */
    public String debugState() {
        StringBuilder goals = new StringBuilder();
        this.goalSelector.getRunningGoals().forEach(g -> goals.append(g.getGoal().getClass().getSimpleName()).append(' '));
        int inside = 0;
        StringBuilder which = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(getBoundingBox().minX, getBoundingBox().minY + 0.01, getBoundingBox().minZ),
                BlockPos.containing(getBoundingBox().maxX, getBoundingBox().maxY, getBoundingBox().maxZ))) {
            BlockState state = level().getBlockState(pos);
            if (!state.getCollisionShape(level(), pos).isEmpty()) {
                if (inside++ < 4) {
                    which.append(' ').append(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()).append('@').append(pos.toShortString());
                }
            }
        }
        StringBuilder solid = new StringBuilder();
        for (Entity entity : level().getEntities(this, getBoundingBox().inflate(1.0), Entity::canBeCollidedWith)) {
            solid.append(entity.getType().toShortString()).append(' ');
        }
        return String.format("goals [%s], move %s to (%.1f, %.1f, %.1f), collision h %b v %b, on ground %b, motion (%.2f, %.2f, %.2f), roar %d, "
                        + "blocks in his box %d%s, solid entities against him [%s], attack cooldown %d, move %s, mood %s, pace %.2f",
                goals.toString().trim(), getMoveControl().hasWanted() ? "wanted" : "idle", getMoveControl().getWantedX(),
                getMoveControl().getWantedY(), getMoveControl().getWantedZ(), this.horizontalCollision, this.verticalCollision, onGround(),
                getDeltaMovement().x, getDeltaMovement().y, getDeltaMovement().z, this.roarTicks, inside, which, solid.toString().trim(),
                this.attacks.cooldown(), this.attacks.move(), this.mind.mood(), pace());
    }

    /** For the game tests: for how many ticks he's made no headway towards the light he's after. */
    public int getLightStuckTicks() {
        return this.lightStuckTicks;
    }

    /** The searchlight he's going to smash, if any. */
    @Nullable
    public SearchlightEntity getHuntedLight() {
        SearchlightEntity light = this.huntedLight;
        return light != null && light.isAlive() ? light : null;
    }

    /** Turns (up to {@code maxTurn} degrees) to face the light, and looks into it. */
    private void lookAtLight(SearchlightEntity light, float maxTurn) {
        double dx = light.getX() - getX();
        double dz = light.getZ() - getZ();
        float yaw = Mth.approachDegrees(getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F, maxTurn);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        getLookControl().setLookAt(light.getX(), light.getY() + SearchlightEntity.LENS_HEIGHT, light.getZ(), 30.0F, 30.0F);
    }

    boolean inReachOfLight(SearchlightEntity light) {
        return inReachOfJaws(light) || light.getBoundingBox().getCenter().distanceTo(at(OdoPose.STOMPING_FOOT)) < STOMP_RADIUS + 1.0;
    }

    private boolean inReachOfJaws(Entity entity) {
        AABB box = entity.getBoundingBox();
        return box.inflate(BITE_RADIUS).contains(at(JAWS)) || box.getCenter().distanceTo(at(JAWS)) < BITE_RADIUS + 2.0;
    }

    /** A bite (or, if it's under his feet, a stomp) at the searchlight: it lands on {@link #smashLight}. */
    private void attackLight(SearchlightEntity light) {
        this.attacks.attackAt(inReachOfJaws(light) ? OdoMove.SWEEP : OdoMove.STOMP, light.getBoundingBox().getCenter());
    }

    /** His jaws (or foot) come down on the searchlight: it's smashed, and he turns on whoever was working it. */
    public void smashLight() {
        SearchlightEntity light = getHuntedLight();
        this.huntedLight = null;
        if (light != null) {
            light.smash(this);
        }
        // (he doesn't know where whoever was working it is: he goes looking)
        searchFor(this.lightOperator);
    }

    public boolean isFrenzied() {
        return this.frenzyTicks > 0;
    }

    /** Whether {@code player} has spotted him (looking at him from within {@link #SPOT_RANGE}) or he has spotted them
     * (within {@link #SIGHT_RANGE}), with nothing in between; if so, he goes into a frenzy after them. */
    public boolean noticePlayer(Player player) {
        if (isBurnt() || !isAlive() || !player.isAlive() || Peace.spares(player) || this.fleeing
                || this.satedTicks > 0 || this.lookTicks > 0 || this.mind.leavesBe(player)) {
            return false;
        }
        double distance = distanceTo(player);
        if (distance > SPOT_RANGE) {
            return false;
        }
        // looking at him: his middle within the angle he fills in the player's view (he's 14 blocks tall)
        Vec3 to = new Vec3(getX() - player.getX(), getY(0.5) - player.getEyeY(), getZ() - player.getZ());
        double d = Math.max(to.length(), 1.0);
        double within = Math.cos(Math.atan(Math.max(getBbWidth(), getBbHeight()) * 0.5 / d));
        boolean spotted = player.getViewVector(1.0F).dot(to.scale(1.0 / d)) > within && player.hasLineOfSight(this);
        if (spotted && Config.ODO_STEALTH.get() && player.isCrouching() && distance > 8.0 && this.mind.visible(player) < 0.5) {
            spotted = false;        // (peeping at him from behind something)
        }
        if (!spotted) {
            spotted = this.mind.sees(player) && this.mind.pounces(player);
        }
        if (spotted) {
            frenzy(player, false);
        }
        return spotted;
    }

    /** Starts (or renews) his frenzy after {@code who}; he only turns on them if {@code retarget}, or if whoever set
     * him off before is gone. */
    private void frenzy(@Nullable LivingEntity who, boolean retarget) {
        if (isBurnt() || level().isClientSide || this.fleeing) {
            return;
        }
        // (found: his search is over)
        this.mind.forget();
        this.searchAt = null;
        this.searchTicks = 0;
        this.lookTicks = 0;
        this.frenzyTicks = FRENZY_TICKS;
        boolean busy = this.frenzyTarget != null && this.frenzyTarget.isAlive() && this.frenzyTarget != who;
        if (who != null && (retarget || !busy) && who.isAlive() && !(who instanceof Player p && Peace.spares(p))) {
            this.frenzyTarget = who;
            if (getTarget() != who) {
                setTarget(who);
            }
        }
        enrage(FRENZY_TICKS);
        setFrenzyModifiers(true);
    }

    private void setFrenzyModifiers(boolean on) {
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (speed == null || damage == null) {
            return;
        }
        if (on) {
            if (!speed.hasModifier(FRENZY_SPEED)) {
                speed.addTransientModifier(FRENZY_SPEED);
            }
            if (!damage.hasModifier(FRENZY_DAMAGE)) {
                damage.addTransientModifier(FRENZY_DAMAGE);
            }
        } else {
            speed.removeModifier(FRENZY_SPEED_ID);
            damage.removeModifier(FRENZY_DAMAGE_ID);
        }
    }

    /** Caught in a nuclear blast: he doesn't die, he collapses, burnt to a crisp (then rises as Godzilla). */
    public void nuke() {
        if (isBurnt() || level().isClientSide) {
            return;
        }
        setState(STATE_BURNT);
        this.burntTicks = BURNT_TICKS;
        this.rageTicks = 0;
        this.frenzyTicks = 0;
        this.frenzyTarget = null;
        setFrenzyModifiers(false);
        this.attacks.cancel();
        this.mind.forget();
        this.legs.halt();
        this.entityData.set(DATA_RUNNING, false);
        setTarget(null);
        setHealth(getMaxHealth());
        clearFire();
        this.roarTicks = 0;
        this.roarSound = null;
        if (level() instanceof ServerLevel level) {
            GodzillaEntity.broadcast(level, getX(), getY() + 6.0, getZ(), ModSounds.ODO_NUKED.get(), null, 0.0, ROAR_RANGE, 1.0F,
                    this.random.nextLong());
        }
    }

    private void enrage(int ticks) {
        boolean wasCalm = this.rageTicks <= 0;
        this.rageTicks = Math.max(this.rageTicks, ticks);
        setState(STATE_ANGRY);
        if (wasCalm && this.roarCooldown <= 0 && this.spawnCryTicks <= 0 && !this.attacks.busy()) {
            startRoar(ModSounds.ODO_ROAR.get());
        }
    }

    private void startRoar(SoundEvent sound) {
        this.roarTicks = ROAR_LENGTH;
        this.roarCooldown = Config.ODO_ADVANCED.get() ? 400 + this.random.nextInt(400) : 200;
        this.roarSound = sound;
        triggerAnim("action", "roar");
    }

    /**
     * Sends his roar out (once per roar) to everyone within {@link #ROAR_RANGE} blocks: up to {@link #FAR_ROAR_DISTANCE}
     * the roar itself, further off the distant roar.
     */
    private void roarOut(ServerLevel level, SoundEvent sound) {
        GodzillaEntity.broadcast(level, getX(), getY() + 8.0, getZ(), sound, ModSounds.ODO_ROAR_FAR.get(), FAR_ROAR_DISTANCE,
                ROAR_RANGE, 1.0F, this.random.nextLong());
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && (this.fleeing || this.mind.leavesBe(target) && target != getLastHurtByMob() || (this.satedTicks > 0 || this.lookTicks > 0) && target != getLastHurtByMob())) {
            return; // (running for the sea; or just killed someone, or looking about him: nobody catches his eye yet)
        }
        LivingEntity old = getTarget();
        super.setTarget(target);
        if (target != null && target != old && !level().isClientSide && !isBurnt()) {
            enrage(PROXIMITY_RAGE);
        }
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isBurnt();
    }

    /** Standing to roar, or at a move that has his feet: he goes nowhere (OdoMoveControl pulls him up). */
    boolean planted() {
        return this.roarTicks > 0 && !this.striding || this.attacks.busy() && !this.attacks.closing() && !chargingLight();
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (isBurnt() && this.random.nextInt(3) == 0) {
                EffectHooks.particleKeyframe.spawn(this, "odo_smoke", "");
            }
            liveTick();
            return;
        }
        if (isDeadOrDying()) {
            this.attacks.cancel();
            return;
        }
        if (isBurnt()) {
            if (--this.burntTicks <= 0) {
                becomeGodzilla(level);
            }
            return;
        }
        this.attacks.tick(level);
        this.mind.tick();
        if (this.spawnCryTicks > 0) {
            this.spawnCryTicks--;
        }
        if (this.roarTicks > 0) {
            this.roarTicks--;
            if (this.roarTicks == ROAR_SOUND_AT && this.roarSound != null) {
                roarOut(level, this.roarSound);
                this.roarSound = null;
            }
        }
        if (this.roarTicks <= 0) {
            this.striding = false;
        }
        if (this.satedTicks > 0) {
            this.satedTicks--;
        }
        if (this.lookTicks > 0 && --this.lookTicks <= 0 && isSearching()) {
            setState(STATE_ANGRY);
        }
        if (this.searchTicks > 0 && --this.searchTicks <= 0) {
            this.searchAt = null;
        }
        int mood = this.mind.mood().ordinal() + (this.mind.curious() ? 16 : 0);
        if (mood != this.entityData.get(DATA_MOOD)) {
            this.entityData.set(DATA_MOOD, mood);
        }
        if (this.fleeing) {
            tickFleeing(level);
            boolean run = !isRemoved();
            if (run != isRunning()) {
                this.entityData.set(DATA_RUNNING, run);
            }
            return;
        }
        if (this.roarCooldown > 0) {
            this.roarCooldown--;
        }
        LivingEntity target = getTarget();
        if (target != null && !target.isAlive()) {
            setTarget(null);
            target = null;
        }
        if (this.rageTicks > 0) {
            this.rageTicks--;
        }
        if (this.frenzyTicks > 0) {
            if (--this.frenzyTicks <= 0 || this.frenzyTarget != null && !this.frenzyTarget.isAlive()) {
                this.frenzyTicks = 0;
                this.frenzyTarget = null;
                setFrenzyModifiers(false);
            } else if (target == null && this.frenzyTarget != null && distanceTo(this.frenzyTarget) < getAttributeValue(Attributes.FOLLOW_RANGE)
                    && this.mind.knows(this.frenzyTarget)) {
                // out of sight isn't out of mind (a player's another matter: he searches for them, loseTrack)
                setTarget(this.frenzyTarget);
                target = this.frenzyTarget;
            }
        }
        // (each of his looks round, and at what's in his way, on a tick of his own: not every monster's on the same one)
        int turn = this.tickCount + getId();
        if (turn % 10 == 0) {
            for (Player player : level.players()) {
                double d = player.distanceToSqr(this);
                if (d < SPOT_RANGE * SPOT_RANGE && noticePlayer(player)) {
                    break;
                }
                double engine = turn % 20 == 0 && Config.ODO_SOUND.get() ? OdoSenses.engine(player) : 0.0;
                if (d < engine * engine) {
                    this.mind.hear(player.position(), engine, player);
                }
            }
        }
        if (turn % 40 == 0 && Config.ODO_ENVIRONMENT.get() && (getState() == STATE_ANGRY || isRunning())) {
            KaijuEncounterManager.shelter(level, position(), 32.0);
        }
        if (this.rageTicks <= 0 && target == null && getState() == STATE_ANGRY) {
            setState(STATE_CALM);
        }
        boolean breaks = turn % 5 == 0 && --this.breakRest <= 0 && ForgeEventFactory.getMobGriefingEvent(level, this);
        int tried = -1;
        this.against = this.horizontalCollision ? this.against + 1 : 0;
        SearchlightEntity hunted = getHuntedLight();
        if (hunted != null && this.tickCount % 10 == 0 && this.roarTicks <= 0) {
            // a player coming up close draws him off the light, onto them
            Player near = level.getNearestPlayer(getX(), getY(), getZ(), DISTRACTED_BY_PLAYER,
                    p -> p.isAlive() && !Peace.spares((Player) p) && p != this.lightOperator
                            && p.getVehicle() != this.huntedLight && hasLineOfSight(p));
            if (near != null) {
                this.huntedLight = null;
                this.lightOperator = null;
                frenzy(near, true);
                hunted = null;
            }
        }
        boolean stuck = false;
        if (hunted != null && this.roarTicks <= 0) {
            // making headway? (a wall, a cliff or a building in the way: he's not)
            double d = Math.sqrt(hunted.position().subtract(position()).horizontalDistanceSqr());
            if (d < this.lightBest - 0.5 || inReachOfLight(hunted)) {
                this.lightBest = Math.min(this.lightBest, d);
                this.lightStuckTicks = 0;
            } else {
                this.lightStuckTicks++;
            }
            stuck = this.lightStuckTicks >= STUCK_TICKS || this.horizontalCollision;
            if (this.lightStuckTicks >= GIVE_UP_TICKS) {
                // nothing he can break gets him to it (it's up a cliff, say): he goes looking for whoever was working it
                LivingEntity operator = this.lightOperator;
                this.huntedLight = null;
                this.lightStuckTicks = 0;
                hunted = null;
                searchFor(operator);
            }
        }
        if (hunted != null && breaks && !inReachOfLight(hunted) && (stuck || hunted.position().distanceTo(position()) < TEAR_DOWN_RANGE)) {
            tried = tearDownTowards(level, hunted.position(), hunted, stuck);
        }
        if (hunted == null && target != null && this.roarTicks <= 0) {
            // going for someone: a building in the way (and he's made no headway for a while, or he's walked into it)
            // is torn down between him and them, the same as one in the way of a searchlight
            if (target.getId() != this.chaseId) {
                this.chaseId = target.getId();
                this.chaseBest = Double.MAX_VALUE;
                this.chaseStuckTicks = 0;
            }
            Vec3 where = this.mind.whereabouts(target);
            double d = Math.sqrt(where.subtract(position()).horizontalDistanceSqr());
            boolean reach = this.attacks.busy() || d < BITES_AT + 1.5 && this.mind.knows(target) && Math.abs(target.getY() - getY()) < 6.0;
            if (d < this.chaseBest - 0.5 || reach) {
                this.chaseBest = Math.min(this.chaseBest, d);
                this.chaseStuckTicks = 0;
            } else {
                this.chaseStuckTicks++;
            }
            boolean blocked = this.chaseStuckTicks >= STUCK_TICKS;
            if (!reach && (blocked || this.horizontalCollision) && breaks) {
                tried = tearDownTowards(level, where, null, blocked);
            }
            if (this.chaseStuckTicks >= GIVE_UP_TICKS && Config.ODO_ADVANCED.get()) {
                // (nothing he can do gets him there: he leaves them be)
                this.mind.leaveBe(target);
                this.frenzyTicks = 0;
                this.frenzyTarget = null;
                setFrenzyModifiers(false);
                super.setTarget(null);
                this.mind.lookInto(where);
                target = null;
            }
        } else if (target == null) {
            this.chaseId = -1;
        }
        if (this.huntedLight != null && !this.huntedLight.isAlive()) {
            // someone else broke it (or knocked it back into its item): he goes looking for whoever was working it
            this.huntedLight = null;
            searchFor(this.lightOperator);
        }
        if (tried < 0 && breaks && this.horizontalCollision) {
            tried = crashThrough(level, getState() == STATE_CALM && this.against < 100);
        }
        if (tried == 0) {
            this.breakRest = 2;
        }
        // (running as fast as he's going: his run's stride, and his walk's)
        boolean running = pace() > (isRunning() ? 0.24 : 0.31);
        if (running != isRunning()) {
            this.entityData.set(DATA_RUNNING, running);
        }
    }

    /** Three minutes after the bomb, he rises again: as Godzilla. */
    private void becomeGodzilla(ServerLevel level) {
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
        if (godzilla == null) {
            return;
        }
        godzilla.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
        godzilla.setYBodyRot(getYRot());
        godzilla.setYHeadRot(getYRot());
        godzilla.awaken();
        level.addFreshEntity(godzilla);
        ModNetwork.sendNear(level, position(), 256.0, new FxPacket(FxPacket.Type.STOMP, position(), 3.0F, 0.0F));
        ModNetwork.shake(level, position(), 160.0, 1.5F, 3.0F);
        GodzillaMinusOne.LOGGER.debug("An Odo Island Monster rose again as Godzilla at {}", blockPosition());
        discard();
    }

    /**
     * The searchlight (or whoever he's going for) is on or in a building he can't get his jaws to: he tears through
     * whatever stands between him and it, whatever it's made of (but not the ground), and once he's under it, the
     * building it stands on comes down, and a searchlight with it.
     */
    private int tearDownTowards(ServerLevel level, Vec3 goal, @Nullable SearchlightEntity light, boolean stuck) {
        Vec3 to = goal.subtract(position());
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        AABB box = getBoundingBox().expandTowards(Mth.clamp(to.x, -4.0, 4.0), 0.0, Mth.clamp(to.z, -4.0, 4.0)).inflate(0.5, 0.0, 0.5);
        if (horizontal < BITE_RADIUS + 4.0 && goal.y > getY()) {
            // close under it: bring down what it stands on
            box = box.minmax(new AABB(goal.x - 2.0, getY() + 1.0, goal.z - 2.0, goal.x + 2.0, goal.y, goal.z + 2.0));
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int broken = 0;
        // from the top down to where his feet are (not a row above them: that left the bottom of every wall standing,
        // and coming at one at an angle he'd climb onto the stubs until one was too tall to climb or reach); stuck,
        // whatever's built under him too, so he comes back down to the ground rather than staying perched on rubble
        int bottom = feetRow() - (stuck ? 3 : 0);
        for (int y = Mth.floor(box.maxY); y >= bottom; y--) {
            for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || !state.getFluidState().isEmpty() || Destruction.isGround(state)) {
                        continue;
                    }
                    float hardness = state.getDestroySpeed(level, pos);
                    if (hardness >= 0.0F && hardness < 50.0F && Destruction.canBreak(level, pos, state, this)) {
                        level.destroyBlock(pos, false, this);
                        if (++broken >= 80) {
                            return broken;
                        }
                    }
                }
            }
        }
        if (light != null && horizontal < BITE_RADIUS + 4.0 && light.getY() > getY() + 1.0) {
            BlockPos under = BlockPos.containing(light.getX(), light.getY() - 0.5, light.getZ());
            if (level.getBlockState(under).getCollisionShape(level, under).isEmpty()) {
                // nothing left holding it up: it comes down with the building
                smashLight();
            }
        }
        return broken;
    }

    /** The row of blocks his feet are in (not the one he stands on). */
    private int feetRow() {
        return Mth.floor(getY() + 1.0E-3);
    }

    /**
     * Walking into it, whatever is built in his way gives (walls of brick, stone, concrete, iron..., anything short of
     * obsidian), and so do trees and plants; the ground (rock and earth as the world made them) doesn't: he climbs it.
     * {@code calm}, only what's flimsy does: trees, fences, windows; he goes round a house he has no quarrel with.
     */
    private int crashThrough(ServerLevel level, boolean calm) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, getYRot());
        AABB box = getBoundingBox().expandTowards(fwd.x * 2.0, 0.0, fwd.z * 2.0).inflate(0.5, 0.0, 0.5);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int broken = 0;
        for (int y = feetRow(); y <= Mth.floor(box.maxY); y++) {
            for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) {
                for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || !state.getFluidState().isEmpty() || Destruction.isGround(state)) {
                        continue;
                    }
                    float hardness = state.getDestroySpeed(level, pos);
                    boolean built = GodzillaEntity.isBuilt(state) && !state.is(BlockTags.LOGS);
                    if (calm && built && hardness > 0.5F && !state.is(BlockTags.FENCES) && !state.is(BlockTags.FENCE_GATES)) {
                        continue;
                    }
                    if (hardness >= 0.0F && (built ? hardness < 50.0F : hardness <= 2.0F) && Destruction.canBreak(level, pos, state, this)) {
                        level.destroyBlock(pos, !built, this); // (a tree's wood drops; a building is just rubble)
                        if (++broken >= 60) {
                            return broken;
                        }
                    }
                }
            }
        }
        return broken;
    }

    // ------------------------------------------------------------------ attacks

    /** World position of a point on him: {@code side} to the right, {@code up}, {@code forward}. */
    public Vec3 locator(double side, double up, double forward) {
        return world(position(), this.yBodyRot, new Vec3(side, up, forward));
    }

    static Vec3 world(Vec3 at, float yaw, Vec3 local) {
        return ModelPoses.world(at, yaw, local);
    }

    Vec3 at(Vec3 local) {
        return locator(local.x, local.y, local.z);
    }

    /** By how near his jaws they are, whatever way they are (enableOdoImprovedHitRegistration off). */
    boolean nearJaws(LivingEntity target) {
        Vec3 jaws = at(JAWS);
        return target.getBoundingBox().inflate(BITE_RADIUS).contains(jaws)
                || target.getBoundingBox().getCenter().distanceTo(jaws) < BITE_RADIUS + 2.0;
    }

    boolean inBiteReach(LivingEntity target) {
        return this.mind.knows(target) && (Config.ODO_HITS.get() ? this.attacks.canBite(OdoMove.BITE, target) : nearJaws(target));
    }

    boolean inStompReach(LivingEntity target) {
        return this.mind.knows(target) && this.attacks.canStomp(target);
    }

    private void startAttack(LivingEntity target) {
        boolean stomp = inStompReach(target) && (this.stompNext || !inBiteReach(target));
        this.stompNext = !stomp && this.random.nextBoolean();
        this.stompApproach = 0;
        this.attacks.attack(target, stomp);
    }

    /** His jaws have shut, at {@code jaws}: what's built there's bitten through, and a searchlight in them's smashed. */
    void jawsShut(ServerLevel level, Vec3 jaws) {
        SearchlightEntity light = getHuntedLight();
        boolean caught = light != null && inReachOfLight(light);
        biteThrough(level, jaws);
        if (caught) {
            smashLight();
        }
    }

    /** A blow of his at {@code e}, {@code share} of his full strength, knocking them {@code push} blocks a tick along {@code way}. */
    void strike(LivingEntity e, float share, Vec3 way, double push, double up) {
        if (share > 0.0F) {
            e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
        }
        Vec3 along = way.multiply(1.0, 0.0, 1.0);
        along = along.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, this.yBodyRot) : along.normalize();
        e.setDeltaMovement(e.getDeltaMovement().add(along.scale(push)).add(0.0, up, 0.0));
        e.hurtMarked = true;
    }

    /**
     * His jaws close: whatever is built where they close is bitten through (anything short of obsidian; not what he's
     * standing on). So walled in, or with a building between him and whoever he's after, he bites his way through.
     */
    private void biteThrough(ServerLevel level, Vec3 jaws) {
        if (!ForgeEventFactory.getMobGriefingEvent(level, this)) {
            return;
        }
        int r = Mth.ceil(BITE_RADIUS);
        BlockPos middle = BlockPos.containing(jaws);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int broken = 0;
        for (int dy = r; dy >= -r; dy--) {
            if (middle.getY() + dy < feetRow()) {
                continue;
            }
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > BITE_RADIUS * BITE_RADIUS) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos.set(middle.getX() + dx, middle.getY() + dy, middle.getZ() + dz));
                    if (!GodzillaEntity.isBuilt(state)) {
                        continue;
                    }
                    float hardness = state.getDestroySpeed(level, pos);
                    if (hardness >= 0.0F && hardness < 50.0F && Destruction.canBreak(level, pos, state, this)) {
                        level.destroyBlock(pos, false, this);
                        if (++broken >= 120) {
                            return;
                        }
                    }
                }
            }
        }
    }

    /** Whether there's something built where his jaws would close (a wall in front of him): something to bite through. */
    boolean builtAtJaws() {
        BlockPos jaws = BlockPos.containing(at(JAWS.multiply(1.0, 1.0, 0.6)));
        for (BlockPos pos : BlockPos.betweenClosed(jaws.offset(-1, -1, -1), jaws.offset(1, 1, 1))) {
            if (GodzillaEntity.isBuilt(level().getBlockState(pos))) {
                return true;
            }
        }
        return false;
    }

    /** Up against a wall going for someone (or a searchlight): he bites into it. */
    void biteAtWall() {
        this.attacks.attackAt(this.random.nextBoolean() ? OdoMove.BITE : OdoMove.SWEEP, at(new Vec3(0.0, 4.0, 7.5)));
    }

    /**
     * His foot down at {@code foot}, as it's drawn coming down: whoever's under it ({@code full} blocks from it) gets all of
     * it, further out half and less of a push, further still (odoStompKnockbackRadius) only the push; nobody well above it,
     * or with a floor or a wall between. (Farther off the ground just shakes.)
     */
    void footDown(ServerLevel level, Vec3 foot, double full) {
        SearchlightEntity light = getHuntedLight();
        boolean caught = light != null && inReachOfLight(light);
        boolean measured = Config.ODO_HITS.get();
        double hurts = measured ? Config.ODO_STOMP_RADIUS.get() : STOMP_RADIUS;
        double pushes = measured ? Math.max(hurts, Config.ODO_STOMP_PUSH.get()) : STOMP_RADIUS;
        for (LivingEntity e : Blasts.livingNear(level, foot, pushes, this)) {
            if (e instanceof OdoIslandMonsterEntity || e instanceof GodzillaEntity || e.getVehicle() instanceof LivingEntity) {
                continue;
            }
            Vec3 away = e.position().subtract(foot);
            AABB box = e.getBoundingBox();
            double dx = Math.max(0.0, Math.max(box.minX - foot.x, foot.x - box.maxX));
            double dz = Math.max(0.0, Math.max(box.minZ - foot.z, foot.z - box.maxZ));
            double d = Math.sqrt(dx * dx + dz * dz);
            if (measured && (d > pushes || away.y > 2.5 || away.y < -2.5 || level.clip(new ClipContext(foot.add(0.0, 0.8, 0.0), box.getCenter(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS)) {
                continue;
            }
            if (!measured || d <= full) {
                strike(e, 0.7F, away, 1.4, 0.7);
            } else if (d <= hurts) {
                strike(e, 0.35F, away, 0.9, 0.5);
            } else {
                strike(e, 0.0F, away, 0.6, 0.3);
            }
        }
        ModNetwork.shake(level, foot, 48.0, 0.5F, 0.8F);
        ModNetwork.sendNear(level, foot, 128.0, new FxPacket(FxPacket.Type.STOMP, foot, 0.8F, 0.0F));
        if (caught) {
            smashLight();
        }
    }

    // ------------------------------------------------------------------ damage

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isBurnt() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && !this.fleeing && getHealth() <= getMaxHealth() * 0.25F && !level().isClientSide) {
            startFleeing();
            return hurt;
        }
        if (hurt && isAlive() && source.getEntity() instanceof Player player) {
            frenzy(player, false);
        }
        return hurt;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ------------------------------------------------------------------ in his jaws

    /** Nobody drives him: whoever's on him is in his jaws (OdoAttacks). */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (hasPassenger(passenger)) {
            Vec3 mouth = OdoAttacks.mouth(this, getMove() == OdoMove.GRAB ? Math.max(OdoMove.GRAB.from, moveSeconds(0.0F)) : OdoMove.GRAB.shut,
                    this.entityData.get(DATA_DOWN), this.entityData.get(DATA_ASIDE));
            move.accept(passenger, mouth.x, mouth.y - passenger.getBbHeight() * 0.5, mouth.z);
        }
    }

    /** Let go of, where he has them; or, that being in something, wherever by him there's room. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 here = passenger.position();
        for (Vec3 at : new Vec3[] {here, here.add(0.0, 1.5, 0.0), here.add(0.0, 3.0, 0.0), locator(0.0, 0.5, 5.0), locator(4.0, 0.5, 0.0),
                locator(-4.0, 0.5, 0.0), locator(0.0, 6.0, 0.0)}) {
            if (level().noCollision(passenger, passenger.getBoundingBox().move(at.subtract(here)))) {
                return at;
            }
        }
        return position();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    // ------------------------------------------------------------------ sounds & saving

    /**
     * Spawned (spawn egg, /summon, a spawner): his arrival cry (odo.spawn), heard ~64 blocks around, once, and nothing
     * else over it: his growl (vanilla starts a new mob's ambient sound timer at zero, so it used to come within a couple
     * of seconds, sounding like his spawn noise) waits its full interval, and he doesn't roar while the cry lasts.
     */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        level.getLevel().playSound(null, getX(), getY() + 4.0, getZ(), ModSounds.ODO_SPAWN.get(), SoundSource.HOSTILE, 4.0F, 1.0F);
        this.ambientSoundTime = -getAmbientSoundInterval();
        this.spawnCryTicks = SPAWN_CRY_TICKS;
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    /** For the game tests: ticks of his spawn cry still to go (no roaring meanwhile). */
    public int getSpawnCryTicks() {
        return this.spawnCryTicks;
    }

    /** For the game tests: ticks before his growl can come (negative: it can't yet). */
    public int getAmbientSoundTime() {
        return this.ambientSoundTime;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return isBurnt() || getMood() == OdoMind.Mood.STALKING ? null : ModSounds.ODO_AMBIENT.get();       // (not a sound, creeping up on someone)
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.ODO_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.ODO_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 5.0F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // footsteps come from the walking animation
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("OdoState", getState());
        tag.putInt("BurntTicks", this.burntTicks);
        tag.putInt("RageTicks", this.rageTicks);
        tag.putInt("FrenzyTicks", this.frenzyTicks);
        tag.putBoolean("Fleeing", this.fleeing);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setState(Mth.clamp(tag.getInt("OdoState"), STATE_CALM, STATE_BURNT));
        this.burntTicks = tag.getInt("BurntTicks");
        this.rageTicks = tag.getInt("RageTicks");
        this.frenzyTicks = tag.getInt("FrenzyTicks");
        if (this.frenzyTicks > 0) {
            setFrenzyModifiers(true);
        }
        this.fleeing = tag.getBoolean("Fleeing");
        // (one from before 0.2.0 had 600 health and armour 16: the Wither's now)
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != MAX_HEALTH) {
            health.setBaseValue(MAX_HEALTH);
            setHealth(Math.min(getHealth(), (float) MAX_HEALTH));
        }
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(ARMOR);
        }
    }

    // ------------------------------------------------------------------ GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // (neither blends by itself: client.render.OdoIslandMonsterModel does, from whatever was last drawn; so his jaws shut
        // and his foot comes down when they should)
        controllers.add(new Gait(this));
        controllers.add(new Actions(this)
                .triggerableAnim("bite", MOVES[OdoMove.BITE.ordinal()])
                .triggerableAnim("bite2", MOVES[OdoMove.SWEEP.ordinal()])
                .triggerableAnim("stomp", MOVES[OdoMove.STOMP.ordinal()])
                .triggerableAnim("roar", ROAR)
                .triggerableAnim("roar_stride", ROAR_STRIDE)
                .setSoundKeyframeHandler(this::onSoundKeyframe)
                .setParticleKeyframeHandler(this::onParticleKeyframe));
    }

    /** His legs: his walk and his run by how far he's gone, not by the clock, so his feet stay where he's put them. */
    private static final class Gait extends AnimationController<OdoIslandMonsterEntity> {
        Gait(OdoIslandMonsterEntity odo) {
            super(odo, "main", 0, odo::mainAnimation);
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            RawAnimation playing = getCurrentRawAnimation();
            if (getAnimationState() != State.RUNNING || playing != WALK && playing != RUN) {
                return t;
            }
            double strides = Mth.lerp(this.animatable.drawnPartial, this.animatable.strideO, this.animatable.stride);
            return playing == WALK ? (strides * 0.5 - Math.floor(strides * 0.5)) * WALK_TICKS : (strides - Math.floor(strides)) * RUN_TICKS;
        }
    }

    /** His moves (OdoMove), on the server's own clock for them; and his roars, triggered. */
    private static final class Actions extends AnimationController<OdoIslandMonsterEntity> {
        private int playing;

        Actions(OdoIslandMonsterEntity odo) {
            super(odo, "action", 0, state -> {
                OdoMove move = odo.getMove();
                if (move == OdoMove.NONE) {
                    return PlayState.STOP;
                }
                int start = odo.entityData.get(DATA_MOVE_START);
                Actions self = (Actions) state.getController();
                if (start != self.playing) {
                    self.playing = start;
                    self.forceAnimationReset();         // (the same again: from its beginning)
                }
                return state.setAndContinue(MOVES[move.ordinal()]);
            });
        }

        /** (GeckoLib draws a clip's first pose for the frame it starts on, however far into the move he is as he comes into view: on to where he is.) */
        @Override
        public void process(CoreGeoModel<OdoIslandMonsterEntity> model, AnimationState<OdoIslandMonsterEntity> state, Map<String, CoreGeoBone> bones,
                            Map<String, BoneSnapshot> snapshots, double seekTime, boolean crashWhenCantFindBone) {
            super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
            if (getAnimationState() == State.TRANSITIONING && getCurrentAnimation() != null) {
                super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
            }
        }

        void cut() {
            stopTriggeredAnimation();
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            OdoMove move = this.animatable.getMove();
            return getAnimationState() == State.RUNNING && move != OdoMove.NONE && getCurrentRawAnimation() == MOVES[move.ordinal()]
                    ? Math.min(this.animatable.moveSeconds(this.animatable.drawnPartial), move.length - 0.001) * 20.0 : t;
        }
    }

    @Nullable
    private Actions actions() {
        AnimationController<?> controller = getAnimatableInstanceCache().getManagerForId(getId()).getAnimationControllers().get("action");
        return controller instanceof Actions a ? a : null;
    }

    /** For the in-game checks: what each of his controllers is playing, and his strides. */
    public String drawnState() {
        StringBuilder s = new StringBuilder();
        getAnimatableInstanceCache().getManagerForId(getId()).getAnimationControllers().forEach((name, c) -> s.append(name).append(' ')
                .append(c.getAnimationState()).append(' ').append(c.getCurrentAnimation() == null ? "-" : c.getCurrentAnimation().animation().name())
                .append(c.isPlayingTriggeredAnimation() ? " (triggered)" : "").append(", "));
        return s + String.format("stride %.2f, running %b, pace %.2f, drawn as %d", this.stride, isRunning(), this.pace, this.doing);
    }

    /** What's playing over his legs, if anything's been triggered (a roar; a player's bite), cut short. */
    public void cutAction() {
        Actions actions = actions();
        if (actions != null) {
            actions.cut();
        }
    }

    private PlayState mainAnimation(AnimationState<OdoIslandMonsterEntity> state) {
        return state.setAndContinue(isBurnt() ? BURNT : this.pacing ? isRunning() ? RUN : WALK : getState() == STATE_ANGRY ? IDLE_ANGRY : IDLE);
    }

    // ------------------------------------------------------------------ (client side) how he moves, tick by tick (LivingMotion; his model turns his bones by it)

    /** A stride of his walk and of his run (tools/make_odo_moves.py), blocks, and how long their clips are (two strides, and one). */
    private static final double WALK_STRIDE = 8.8;
    private static final double RUN_STRIDE = 14.4;
    private static final double WALK_TICKS = 80.0;
    private static final double RUN_TICKS = 25.0;
    /** Turning on the spot he steps round: this much of a block for each degree. */
    private static final double STEPS_ROUND = 0.045;

    /** How much there is of each: free to look about (no move or roar has him), crouched low, on edge, in a rage, listening. */
    public static final int FREE = 0;
    public static final int LOW = 1;
    public static final int TENSE = 2;
    public static final int RAGING = 3;
    public static final int LISTENING = 4;
    public static final int CURIOUS = 5;
    /** His habits. */
    public static final int BLINK = 0;
    public static final int LOOK_ROUND = 1;
    public static final int TILT = 2;
    public static final int TWITCH_TAIL = 3;
    public static final int FLEX_CLAWS = 4;
    public static final int OPEN_JAW = 5;
    public static final int SNIFF = 6;
    public static final int STRETCH_NECK = 7;
    public static final int SCRATCH = 8;
    public static final int SHAKE_HEAD = 9;

    /** His strides so far: a whole one, his right foot down; and a half, his left. */
    private double stride;
    private double strideO;
    private boolean pacing;
    private int stillTicks;
    private double pace;
    private int drawnTick;
    /** (Client side) the tick of his the move he's at began on. */
    private int moveFrom;
    /** How far into the tick he's being drawn (set by his renderer: GeckoLib's own clock isn't at the same point of a tick as the world's). */
    public float drawnPartial;
    @Nullable
    private LivingMotion motion;
    private double breathed;
    private double breathedO;
    private int blendKey;
    private int doing;
    private float blendOver;

    public LivingMotion motion() {
        if (this.motion == null) {
            this.motion = new LivingMotion(getUUID().getMostSignificantBits(), 6, new LivingMotion.Habit(100, 300, 6, false),
                    new LivingMotion.Habit(160, 400, 64, true), new LivingMotion.Habit(300, 600, 40, true), new LivingMotion.Habit(120, 240, 22, false),
                    new LivingMotion.Habit(200, 500, 24, false), new LivingMotion.Habit(300, 600, 30, false), new LivingMotion.Habit(400, 900, 70, true),
                    new LivingMotion.Habit(600, 1200, 60, true), new LivingMotion.Habit(600, 1200, 56, true), new LivingMotion.Habit(400, 800, 22, true));
        }
        return this.motion;
    }

    /** {@code blocks} further, turned {@code degrees}: his feet with it. */
    private void paced(double blocks, float degrees, boolean footed, int tick) {
        this.drawnTick = tick;
        double by = blocks > 4.0 ? 0.0 : Math.max(blocks, Math.abs(degrees) * STEPS_ROUND);        // (put somewhere else: not walked)
        // (his place comes in packets, now and then a tick late: he's not stopped till he's been still a few)
        this.stillTicks = by > (this.pacing ? 0.015 : 0.03) ? 0 : this.stillTicks + 1;
        this.pacing = this.stillTicks == 0 || this.pacing && this.stillTicks < 4;
        this.pace = Mth.lerp(0.4, this.pace, by);
        this.strideO = this.stride;
        if (!this.pacing) {
            return;
        }
        this.stride += by / (isRunning() ? RUN_STRIDE : WALK_STRIDE);
        int step = Mth.floor(this.stride * 2.0);
        if (footed && step != Mth.floor(this.strideO * 2.0)) {
            float hard = isRunning() ? 1.0F : getMood() == OdoMind.Mood.STALKING ? 0.35F : 0.65F;
            Vec3 foot = locator(step % 2 == 0 ? 2.15 : -2.15, 0.2, isRunning() ? 3.6 : 2.2);
            level().playLocalSound(foot.x, foot.y, foot.z, ModSounds.BY_NAME.get("odo.step").get(), SoundSource.HOSTILE, 4.0F * hard,
                    (isRunning() ? 0.92F : 1.0F) + this.random.nextFloat() * 0.08F, false);
            EffectHooks.particleKeyframe.spawn(this, "odo_step", (step % 2 == 0 ? "r" : "l") + (isRunning() ? "2" : hard < 0.5F ? "0" : "1"));
        }
    }

    private void liveTick() {
        double was = this.pace;
        paced(Math.sqrt(Mth.square(getX() - this.xo) + Mth.square(getZ() - this.zo)), Mth.wrapDegrees(getYRot() - this.yRotO), onGround() || isInWater(),
                this.tickCount);
        OdoMind.Mood mood = getMood();
        OdoMove move = getMove();
        Actions actions = actions();
        boolean roaring = actions != null && actions.isPlayingTriggeredAnimation();
        boolean free = move == OdoMove.NONE && !roaring && !isBurnt() && isAlive();
        boolean easy = free && Config.ODO_MANNERISMS.get() && !this.pacing && (mood == OdoMind.Mood.CALM || mood == OdoMind.Mood.SEARCHING
                || mood == OdoMind.Mood.INVESTIGATING);
        boolean raging = mood == OdoMind.Mood.FRENZIED;
        if (mood == OdoMind.Mood.INVESTIGATING || mood == OdoMind.Mood.SEARCHING) {
            motion().hasten(SNIFF, 2);
            motion().hasten(TILT, 1);
        }
        // (how fast he's going, where a flyer's climb would be: what his body does as he pulls up or sets off)
        motion().tick(getYRot(), Mth.wrapDegrees(this.yHeadRot - getYRot()), getXRot(), this.pace, easy, free ? 1.0F : 0.0F,
                mood == OdoMind.Mood.STALKING ? 1.0F : mood == OdoMind.Mood.INVESTIGATING ? 0.7F : mood == OdoMind.Mood.SEARCHING ? 0.4F : 0.0F,
                mood == OdoMind.Mood.AGGRESSIVE || raging || mood == OdoMind.Mood.RETREATING ? 1.0F : 0.0F, raging ? 1.0F : 0.0F,
                mood == OdoMind.Mood.SUSPICIOUS ? 1.0F : 0.0F, (this.entityData.get(DATA_MOOD) & 16) != 0 ? 1.0F : 0.0F);
        if (isBurnt() || !isAlive()) {
            return;
        }
        if (this.pace < was - 0.02 && was > 0.28 && onGround()) {
            EffectHooks.particleKeyframe.spawn(this, "odo_skid", "");
        }
        // his breathing: slow, and quiet as he stalks; quick and heavy, running or raging
        double hard = raging ? 1.0 : this.pace > 0.25 || mood == OdoMind.Mood.RETREATING ? 0.8 : mood == OdoMind.Mood.STALKING ? 0.1 : 0.25;
        this.breathedO = this.breathed;
        this.breathed += 0.07 + 0.11 * hard;
        if (free && !isUnderWater() && Mth.floor(this.breathed / Mth.TWO_PI) > Mth.floor(this.breathedO / Mth.TWO_PI)) {
            Vec3 mouth = locator(0.0, 8.0, 7.5);
            level().playLocalSound(mouth.x, mouth.y, mouth.z, SoundEvents.HORSE_BREATHE, SoundSource.HOSTILE, (float) (0.9 + 1.6 * hard),
                    0.55F + this.random.nextFloat() * 0.06F, false);
        }
    }

    public double breathed(float partial) {
        return Mth.lerp(partial, this.breathedO, this.breathed);
    }

    /** How his neck's bent for the move he's at (OdoPose), {down, aside}. */
    public double[] aim(float partial) {
        double k = getMove().aims(moveSeconds(partial));
        double[] aim = aimed();
        return new double[] {aim[0] * k, aim[1] * k};
    }

    double[] aimed() {
        return new double[] {this.entityData.get(DATA_DOWN), this.entityData.get(DATA_ASIDE)};
    }

    /** The tick he's being drawn at (his own; or, a player's shape, theirs). */
    public int drawnTick() {
        return this.drawnTick;
    }

    /** What he's at, for his model: when it changes, one's drawn going over into the other, in {@link #blendTicks}. */
    public int blendKey() {
        OdoMove move = getMove();
        Actions actions = actions();
        boolean triggered = actions != null && actions.isPlayingTriggeredAnimation();
        RawAnimation playing = triggered ? actions.getCurrentRawAnimation() : null;
        // (0 to 3 standing, on edge, walking, running; 4 burnt; 5 roaring; 6 biting; 7 stomping; 8 starting back)
        // (whatever's been triggered is what's drawn, a tick before he's known to be done with what he was at)
        int now = isBurnt() ? 4 : triggered ? playing == ROAR || playing == ROAR_STRIDE ? 5 : playing == MOVES[OdoMove.STOMP.ordinal()] ? 7 : 6
                : move == OdoMove.STOMP ? 7 : move == OdoMove.REACT ? 8 : move != OdoMove.NONE ? 6
                : this.pacing ? isRunning() ? 3 : 2 : getState() == STATE_ANGRY ? 1 : 0;
        int key = now * 31 + (move != OdoMove.NONE && !triggered ? this.entityData.get(DATA_MOVE_START) * 17 : 0);
        if (key != this.blendKey) {
            this.blendKey = key;
            int was = this.doing;
            this.doing = now;
            this.blendOver = now == 8 ? 3.0F : now >= 6 || now == 4 ? 5.0F : now == 5 ? 7.0F : was == 7 ? 13.0F : was == 6 ? 8.0F : was >= 4 ? 11.0F
                    : now == 3 ? 9.0F : now == 2 ? was == 3 ? 11.0F : 8.0F : was == 3 ? 16.0F : 12.0F;
        }
        return key;
    }

    public float blendTicks() {
        return this.blendOver;
    }

    private void onSoundKeyframe(SoundKeyframeEvent<OdoIslandMonsterEntity> event) {
        String name = event.getKeyframeData().getSound();
        if (name.equals("odo.roar") || name.equals("odo.death")) {
            return; // the server sends his roars (so they carry, and the one that fits: see roarOut) and his nuked cry
        }
        RegistryObject<SoundEvent> sound = ModSounds.BY_NAME.get(name);
        if (sound != null) {
            float volume = 6.0F;
            level().playLocalSound(getX(), getY() + 4.0, getZ(), sound.get(), SoundSource.HOSTILE, volume,
                    0.95F + this.random.nextFloat() * 0.1F, false);
        }
    }

    private void onParticleKeyframe(ParticleKeyframeEvent<OdoIslandMonsterEntity> event) {
        EffectHooks.particleKeyframe.spawn(this, event.getKeyframeData().getEffect(), event.getKeyframeData().getLocator());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ------------------------------------------------------------------ AI

    /** One of his goals: every tick, his legs and (but for his strolls) his head. */
    private abstract static class OdoGoal extends Goal {
        protected final OdoIslandMonsterEntity odo;

        OdoGoal(OdoIslandMonsterEntity odo) {
            this.odo = odo;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        protected float yawTo(Vec3 at) {
            return (float) (Mth.atan2(at.z - this.odo.getZ(), at.x - this.odo.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        }

        /** Up against something built that his jaws would be in: he bites his way through. */
        protected void biteThroughWall() {
            if (this.odo.horizontalCollision && this.odo.attacks.ready() && this.odo.roarTicks <= 0 && this.odo.builtAtJaws()) {
                this.odo.biteAtWall();
            }
        }
    }

    /** Runs at his target when enraged (walks otherwise) and bites or stomps once in reach. */
    static class ChargeGoal extends OdoGoal {
        private int overrunFor;

        ChargeGoal(OdoIslandMonsterEntity odo) {
            super(odo);
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.odo.getTarget();
            return !this.odo.isBurnt() && target != null && target.isAlive();
        }

        @Override
        public void stop() {
            this.odo.overrun = null;
            this.odo.overran = false;
        }

        @Override
        public void tick() {
            LivingEntity target = this.odo.getTarget();
            if (target == null) {
                return;
            }
            OdoAttacks attacks = this.odo.attacks;
            Vec3 at = this.odo.mind.whereabouts(target);
            Vec3 to = at.subtract(this.odo.position()).multiply(1.0, 0.0, 1.0);
            double d = to.length();
            if (this.odo.mind.knows(target)) {
                this.odo.getLookControl().setLookAt(target, 30.0F, 30.0F);
            } else {
                this.odo.getLookControl().setLookAt(at.x, at.y + 1.0, at.z, 12.0F, 12.0F);
            }
            if (attacks.busy()) {
                float yaw = attacks.facing();
                if (attacks.closing() && d > 1.0) {
                    // (still winding up: on in till they're where his jaws, or his foot, come down)
                    Vec3 spot = attacks.move() == OdoMove.STOMP
                            ? at.subtract(OdoIslandMonsterEntity.world(Vec3.ZERO, attacks.towards(target, true), OdoPose.STOMPING_FOOT))
                            : at.subtract(to.scale((BITES_AT - 1.0) / d));
                    Vec3 left = spot.subtract(this.odo.position());
                    if (left.x * to.x + left.z * to.z > 0.0) {
                        this.odo.legs.go(spot.x, spot.z, 1.0, attacks.going().length());
                    }
                }
                if (!Float.isNaN(yaw)) {
                    this.odo.legs.face(yaw, 8.0F);
                }
                return;
            }
            if (this.odo.roarTicks > 0) {
                this.odo.legs.face(yawTo(at), 4.0F);
                return;
            }
            if (this.odo.overrun != null) {
                Vec3 on = this.odo.overrun.subtract(this.odo.position());
                if (--this.overrunFor <= 0 || this.odo.horizontalCollision || on.horizontalDistanceSqr() < 16.0) {
                    this.odo.overrun = null;
                } else {
                    this.odo.legs.go(this.odo.overrun.x, this.odo.overrun.z, CHASE_SPEED, 0.0);
                    return;
                }
            }
            // (his jaws reach out in front of him, his foot doesn't: to stomp on them he walks on over them)
            if (this.odo.stompNext && (target.getY() > this.odo.getY() + 4.0
                    || this.odo.inBiteReach(target) && ++this.odo.stompApproach > STOMP_APPROACH_TICKS)) {
                this.odo.stompNext = false;
            }
            if (this.odo.inStompReach(target) || !this.odo.stompNext && this.odo.inBiteReach(target)) {
                this.odo.legs.face(yawTo(at), 8.0F);
                if (attacks.ready()) {
                    this.odo.overran = false;
                    this.odo.startAttack(target);
                }
                return;
            }
            biteThroughWall();
            double going = attacks.going().length();
            boolean runs = this.odo.rageTicks > 0 && (d > RUNS_TILL || going > 0.12);
            if (Config.ODO_OVERSHOOT.get() && !this.odo.overran && runs && OdoAttacks.onFoot(target) && d < 13.0 && this.odo.pace() > 0.34) {
                // at them flat out: now and then he can't pull up, and goes on past
                this.odo.overran = true;
                if (this.odo.getRandom().nextFloat() < 0.12F) {
                    this.odo.overrun = at.add(to.scale((8.0 + this.odo.getRandom().nextDouble() * 4.0) / d));
                    this.overrunFor = 60;
                    return;
                }
            }
            // he stops short, so his jaws end up on them
            Vec3 goal = at.subtract(to.scale((BITES_AT - 0.5) / Math.max(d, 0.1)));
            if (this.odo.stompNext || d < BITES_AT) {
                // or (too close for those) where it's his foot that comes down on them, not they that end up between his feet;
                // nearer than his foot, on over them, and round
                if (d < OdoPose.STOMPING_FOOT.horizontalDistance() - 1.5) {
                    this.odo.overrun = this.odo.locator(0.0, 0.0, 12.0);
                    this.overrunFor = 60;
                    return;
                }
                float yaw = attacks.towards(target, true);
                goal = at.subtract(OdoIslandMonsterEntity.world(Vec3.ZERO, yaw, OdoPose.STOMPING_FOOT));
                if (goal.subtract(this.odo.position()).horizontalDistance() < 1.5) {
                    this.odo.legs.face(yaw, 8.0F);
                }
            }
            this.odo.legs.go(goal.x, goal.z, runs ? CHASE_SPEED : 1.0, going + 0.04);
        }
    }

    /**
     * Caught in a searchlight's beam: he starts back from it, roars into the light as he strides at it, then runs at the
     * searchlight and, once it's in reach, smashes it (bite or stomp). Comes before everything else.
     */
    static class LightGoal extends OdoGoal {
        LightGoal(OdoIslandMonsterEntity odo) {
            super(odo);
        }

        @Override
        public boolean canUse() {
            return !this.odo.isBurnt() && !this.odo.fleeing && this.odo.getHuntedLight() != null;
        }

        @Override
        public void tick() {
            SearchlightEntity light = this.odo.getHuntedLight();
            if (light == null) {
                return;
            }
            Vec3 at = light.position();
            if (this.odo.isStartled() && !this.odo.chargingLight()) {
                this.odo.legs.whip(yawTo(at));
                return;
            }
            this.odo.getLookControl().setLookAt(light.getX(), light.getY() + SearchlightEntity.LENS_HEIGHT, light.getZ(), 30.0F, 30.0F);
            if (this.odo.roarTicks > 0) {
                if (this.odo.striding && !this.odo.inReachOfLight(light)) {
                    this.odo.legs.go(at.x, at.z, 0.9, 0.0);     // (striding at it as he roars)
                } else {
                    this.odo.legs.face(yawTo(at), 8.0F);
                }
                return;
            }
            if (this.odo.inReachOfLight(light)) {
                this.odo.legs.face(yawTo(at), 8.0F);
                if (this.odo.attacks.ready()) {
                    this.odo.attackLight(light);
                }
                return;
            }
            biteThroughWall();
            Vec3 to = at.subtract(this.odo.position());
            // he stops short of a light at his head's height (his jaws reach out in front of him); one up on or in a
            // building he goes right up to, tearing his way in and bringing down what it stands on
            boolean raised = light.getY() > this.odo.getY() + 5.0;
            Vec3 goal = to.lengthSqr() > 100.0 && !raised ? at.subtract(to.normalize().scale(8.0)) : at;
            this.odo.legs.go(goal.x, goal.z, RUN_SPEED, 0.15);
        }
    }

    /**
     * After the searchlight: looking about him where it was; then for whoever was working it round where they were (or for
     * whoever got away from him, where he lost them), from one spot to the next, now and then stopping to look about him.
     * (He finds them when he sees them: noticePlayer.)
     */
    static class SearchGoal extends OdoGoal {
        @Nullable
        private Vec3 spot;
        private int pause;
        private boolean been;

        SearchGoal(OdoIslandMonsterEntity odo) {
            super(odo);
        }

        @Override
        public boolean canUse() {
            return (this.odo.isSearching() || this.odo.lookTicks > 0) && !this.odo.isBurnt() && !this.odo.fleeing && this.odo.getTarget() == null
                    && this.odo.getHuntedLight() == null;
        }

        @Override
        public void stop() {
            this.spot = null;
            this.pause = 0;
        }

        /** Standing there: a second at what's left of the searchlight, then slowly round to one side of it and the other. */
        private void lookAbout(int t) {
            Vec3 lamp = this.odo.lampAt == null ? this.odo.position().add(this.odo.getLookAngle()) : this.odo.lampAt;
            float side = t < 20 ? 0.0F : 70.0F * Mth.sin((t - 20) * Mth.TWO_PI / (LOOK_ABOUT_TICKS - 20));
            float yaw = yawTo(lamp) + side;
            Vec3 way = Vec3.directionFromRotation(0.0F, yaw).scale(16.0);
            this.odo.getLookControl().setLookAt(this.odo.getX() + way.x, this.odo.getY() + 3.0, this.odo.getZ() + way.z, 8.0F, 20.0F);
            // (the rest of him after his head, not so far)
            this.odo.legs.face(yaw - side * 0.4F, 2.0F);
        }

        @Override
        public void tick() {
            if (this.odo.lookTicks > 0) {
                if (!this.odo.attacks.busy()) {
                    lookAbout(LOOK_ABOUT_TICKS - this.odo.lookTicks);
                }
                return;
            }
            Vec3 at = this.odo.searchingAt();
            if (at == null) {
                return;
            }
            if (this.odo.freshSearch) {
                // (seen, or heard, there: straight there first)
                this.odo.freshSearch = false;
                this.spot = at;
                this.pause = 0;
                this.been = false;
            }
            if (this.pause > 0) {
                this.pause--;
                // (stopped, sniffing the air, looking about him)
                if (this.pause % 20 == 0) {
                    double a = this.odo.getRandom().nextDouble() * Math.PI * 2.0;
                    this.odo.getLookControl().setLookAt(this.odo.getX() + Math.cos(a) * 16.0, this.odo.getEyeY(),
                            this.odo.getZ() + Math.sin(a) * 16.0, 5.0F, 5.0F);
                }
                return;
            }
            if (this.spot == null || this.odo.position().subtract(this.spot).horizontalDistanceSqr() < 16.0) {
                if (this.spot != null) {
                    this.pause = 30 + this.odo.getRandom().nextInt(40);
                    this.been = true;
                }
                double a = this.odo.getRandom().nextDouble() * Math.PI * 2.0;
                double r = 4.0 + this.odo.getRandom().nextDouble() * SEARCH_GUESS;
                this.spot = at.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                return;
            }
            this.odo.getLookControl().setLookAt(this.spot.x, this.odo.getY() + 2.0, this.spot.z, 6.0F, 6.0F);
            biteThroughWall();
            // (quick to where he lost them, slowing as he comes near; quietly from there)
            double left = this.odo.position().subtract(this.spot).horizontalDistance();
            this.odo.legs.go(this.spot.x, this.spot.z, !this.been && left > 16.0 ? 1.3 : 0.9, 0.0);
        }
    }

    /** Something's caught his attention: staring at it, off to look into it, or creeping up on someone (OdoMind.prowl). */
    static class ProwlGoal extends OdoGoal {
        ProwlGoal(OdoIslandMonsterEntity odo) {
            super(odo);
        }

        @Override
        public boolean canUse() {
            return this.odo.mind.busy() && !this.odo.isBurnt() && !this.odo.fleeing && this.odo.getTarget() == null
                    && this.odo.getHuntedLight() == null && !this.odo.isSearching() && this.odo.lookTicks <= 0;
        }

        @Override
        public void tick() {
            this.odo.mind.prowl(this.odo.legs);
        }
    }

    /** Down to a quarter of his health: he runs for the sea (or, with none, away from whoever's about). */
    static class FleeGoal extends OdoGoal {
        FleeGoal(OdoIslandMonsterEntity odo) {
            super(odo);
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.odo.fleeing && !this.odo.isBurnt();
        }

        @Override
        public void tick() {
            Vec3 goal = this.odo.sea;
            Player near = this.odo.level().getNearestPlayer(this.odo, FLEE_UNSEEN);
            if (goal == null) {
                if (near == null) {
                    return;
                }
                Vec3 away = this.odo.position().subtract(near.position()).multiply(1.0, 0.0, 1.0);
                away = away.lengthSqr() > 1.0E-4 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
                goal = this.odo.position().add(away.scale(16.0));
            }
            this.odo.legs.go(goal.x, goal.z, RUN_SPEED, 0.3);
            // (over his shoulder at whoever's after him, now and then)
            Vec3 at = near != null && this.odo.tickCount % 110 < 30 ? near.position() : goal;
            this.odo.getLookControl().setLookAt(at.x, this.odo.getEyeY(), at.z, 8.0F, 8.0F);
        }
    }

    /** A player he's killed: his frenzy's over (calmDown). */
    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Kills {
        private Kills() {
        }

        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            if (event.getEntity() instanceof Player && event.getSource().getEntity() instanceof OdoIslandMonsterEntity odo
                    && !odo.level().isClientSide && odo.isAlive()) {
                odo.calmDown();
            }
        }
    }

    /** Calm: now and then strolls somewhere nearby, or over to have a look at a house. */
    static class WanderGoal extends OdoGoal {
        @Nullable
        private Vec3 destination;
        private int timeout;
        private double pace;

        WanderGoal(OdoIslandMonsterEntity odo) {
            super(odo);
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.odo.isBurnt() || this.odo.fleeing || this.odo.isSearching() || this.odo.getTarget() != null || this.odo.mind.busy()
                    || this.odo.getRandom().nextInt(120) != 0) {
                return false;
            }
            if (Config.ODO_ADVANCED.get() && this.odo.getRandom().nextInt(8) == 0 && this.odo.level() instanceof ServerLevel level) {
                BlockPos lived = level.getPoiManager().findClosest(t -> true, this.odo.blockPosition(), 48, PoiManager.Occupancy.ANY).orElse(null);
                if (lived != null) {
                    this.odo.mind.lookInto(Vec3.atBottomCenterOf(lived));
                    return false;
                }
            }
            double angle = this.odo.getRandom().nextDouble() * Math.PI * 2.0;
            double dist = 10.0 + this.odo.getRandom().nextDouble() * 24.0;
            this.destination = this.odo.position().add(Math.cos(angle) * dist, 0.0, Math.sin(angle) * dist);
            this.pace = 0.8 + this.odo.getRandom().nextDouble() * 0.2;
            return true;
        }

        @Override
        public void start() {
            this.timeout = 400;
        }

        @Override
        public boolean canContinueToUse() {
            return this.destination != null && !this.odo.isBurnt() && this.odo.getTarget() == null && --this.timeout > 0 && this.odo.against < 60
                    && this.odo.position().subtract(this.destination).horizontalDistanceSqr() > 9.0;
        }

        @Override
        public void tick() {
            if (this.destination != null) {
                this.odo.legs.go(this.destination.x, this.destination.z, this.pace, 0.0);
            }
        }

        @Override
        public void stop() {
            this.destination = null;
        }
    }
}
