package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.npc.AbstractVillager;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity;
import com.npjt25.godzillaminusone.encounter.SettlementFinder;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.EncounterData;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import com.npjt25.godzillaminusone.storm.StormPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;

/**
 * King Ghidorah: an enormous, ancient three-headed golden dragon, as tall as Godzilla Minus Zero (his heads 68.06
 * blocks up as he stands: his model, tools/make_ghidorah.py, drawn at {@link #RENDER_SCALE}), with Minus Zero's
 * hitbox (15 x 60), his health (maxHealth) and his durability: only naval mines hurt him (each a tenth of his health:
 * onlyHurtByNavalMines, mineDamagePercent), nothing of a nuclear blast does, and while he has nothing to fight he heals
 * (calmRegenPercent). He hunts as Minus Zero does (every creature, or with targetsAllMobs off the dangerous ones), and
 * Godzilla too, roars as often (roarIntervalSeconds), and tears through what's built as he goes (walkBreaksFromY up).
 *
 * <p>He stands crouched with his wings raised and half spread, never folded (but as he digs himself out of the
 * ground), and he fights with:
 * <ul>
 *   <li>a bite from whichever of his three heads is nearest;</li>
 *   <li>a stomp of his right foot on whatever is under him;</li>
 *   <li>a whip of both his tails round behind him;</li>
 *   <li>his gravity beams, from 40 to 240 blocks (they reach 320): three golden beams wrapped in lightning that bore through whatever is
 *       in their way, blow up where they strike and vaporize every block 12 blocks round it, and what's caught there;</li>
 *   <li>his anti-gravity beams (ACTION_LIFT): three twisting blue ones that destroy nothing, but take away gravity where
 *       they strike ({@link AntiGravityFieldEntity}): their target and everything round it, creatures, vehicles, the street
 *       and its buildings, float up into the air, and he slams them down;</li>
 *   <li>a grab: he takes off, seizes his target (a player, Godzilla, anything) in his talons, carries it high and dives,
 *       slamming it into the ground.</li>
 * </ul>
 * With his health low he flies off and away (retreats, retreatHealthPercent).
 *
 * <p>Spawned (his egg, /summon), he rises out of the ground ({@link #ENTRANCE_TICKS}, client.GhidorahEffects), once:
 * not when he's loaded again. A thunderstorm follows {@code entranceStormDelayTicks} after it ends.
 *
 * <p>Everything he does runs on the server's clock ({@link #getActionTicks}): his animations and their effects are
 * where the server is in them, for a player who starts watching halfway through as for one who saw it begin.
 */
public class KingGhidorahEntity extends Monster implements GeoEntity {
    /**
     * His model's height standing (tools/make_ghidorah.py: the tops of his heads' horns, idling in his crouch). (0.2.0:
     * his redesigned crowns reach 105.0; kept at 105.5, so he's drawn exactly as large as he was.)
     */
    public static final double MODEL_HEIGHT = 105.5;
    /** As tall as Godzilla Minus Zero (one and a half times Minus One's standing height, and Ghidorah's). */
    public static final double REAL_HEIGHT = GodzillaEntity.REAL_HEIGHT * GodzillaMinusZeroEntity.SCALE;
    /** How big his renderer draws him (sixteenths of a block per model unit). */
    public static final float RENDER_SCALE = (float) (REAL_HEIGHT * 16.0 / MODEL_HEIGHT);
    /** Blocks per model unit. */
    public static final double UNIT = RENDER_SCALE / 16.0;
    /**
     * His size against the size he was first made at (twice Minus One's height): his measures below in blocks were taken
     * on him then (his ditches, his stomp's and his tail's reach, the pace his walk's stride is made for), so at any other
     * size each is as much bigger or smaller.
     */
    static final double SIZE = GodzillaMinusZeroEntity.SCALE / 2.0;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_ROAR = 1;
    public static final int ACTION_BITE = 2;   // + the head: 2 middle, 3 right, 4 left
    public static final int ACTION_BEAM = 5;
    public static final int ACTION_LIFT = 6;
    public static final int ACTION_STOMP = 7;
    public static final int ACTION_WHIP = 8;
    public static final int ACTION_ENTRANCE = 9;
    public static final int ACTION_GRAB = 10;
    public static final int ACTION_RETREAT = 11;
    /** After a Shinden in the air: he flies after it and bites it out of the sky (Flight.CHASE). */
    public static final int ACTION_PURSUE = 12;
    /** Flying over to a player he's seen on the ground far off, to have a look at him, and down near him (Flight.VISIT). */
    public static final int ACTION_VISIT = 13;
    /** Flying to the village he's going to destroy (seekVillage). (17 to 20 are G-Ghidorah's.) */
    public static final int ACTION_CONQUER = 21;
    /**
     * Up off the ground as Godzilla Minus Zero breathes in for his opening breath at him, hanging there, wings beating,
     * as he fires, and down again once the breath is done (Flight.HOVER).
     */
    public static final int ACTION_HOVER = 14;
    /**
     * His second roar (animation.king_ghidorah.roar_2, 3.8 s): grounded, his necks collapsing low, whipping up, thrown
     * back, then the three of them lunging forward roaring. His standard roars (the AI's: on a new target, and now and
     * then) alternate Roar 1, Roar 2, Roar 1... ({@link #standardRoar}).
     */
    public static final int ACTION_ROAR_2 = 15;
    /**
     * (0.2.0) His transformation into G-Ghidorah (GGhidorahEntity): brought down to kingGhidorahTransformationHealthThreshold
     * of his health, once; gGhidorahTransformationDurationTicks long; drawn by client.render.GTransformRenderer.
     */
    public static final int ACTION_G_TRANSFORM = 16;
    /** Driven back by Minus Zero's third blow (Rivals.landed, KnockedBack: animation.king_ghidorah.knocked_back). */
    public static final int ACTION_KNOCKED = 22;
    /** His jaws at Minus Zero, brought down and lying there: + the head, as his bites (23 middle, 24 right, 25 left). */
    public static final int ACTION_MAUL = 23;
    /** Struck down to his threshold: flying back from whoever he's fighting, to turn into G-Ghidorah there (Flight.FLY_BACK). */
    public static final int ACTION_G_FLY_BACK = 26;
    /**
     * His storm's (KingGhidorahStormScript): his entrance out of it, his leaving for a village in it, his way there inside it,
     * his coming down on the village, and his coming down out of it in a hurry.
     */
    public static final int ACTION_STORM_ENTRANCE = 27;
    public static final int ACTION_STORM_DEPART = 28;
    public static final int ACTION_STORM_TRAVEL = 29;
    public static final int ACTION_STORM_ARRIVE = 30;
    public static final int ACTION_STORM_PLUNGE = 31;
    /** Up over the village he's destroying: round it, and across it with his golden beams raking the ground below (raid). */
    public static final int ACTION_RAID = 32;
    /** How long each of those bites lasts, and when in it his jaws shut (animation.king_ghidorah.maul_c, _r, _l). */
    public static final int MAUL_TICKS = 38;
    public static final int MAUL_SNAP_AT = 14;
    /** Where each head's jaws are then ({right, up, forward} blocks: measured on the clips; middle, right, left). */
    static final Vec3[] MAUL_JAWS = {new Vec3(0.0, 13.3, 66.0).scale(UNIT), new Vec3(34.0, 16.0, 55.6).scale(UNIT),
            new Vec3(-34.0, 16.0, 55.6).scale(UNIT)};
    /** He bites him this many times where he lies, and then he's done with him. */
    public static final int MAUL_BITES = 6;
    /** How high he hangs as Minus Zero fires his opening breath at him (his feet, blocks above the ground). */
    public static final double HOVER_ALTITUDE = 30.0;

    /**
     * A player he sees on the ground, he's curious about first: he comes over (walking, or flying over from further off
     * than CURIOUS_FLY), stops this far from him (blocks), and looks him over with his left head, bent down to him, for
     * CURIOUS_TICKS (20 s); then he goes for him. Once a player (and not at all for one who's hurt him).
     */
    public static final double CURIOUS_DISTANCE = 32.0;
    public static final double CURIOUS_FLY = 150.0;
    public static final int CURIOUS_TICKS = 20 * 20;

    /** Ticks each animation lasts (animation.king_ghidorah.*). */
    public static final int ROAR_TICKS = 64;
    /** Roar 2's length and its roar (tick 39, 1.95 s in: as its jaws open, its heads lunging). */
    public static final int ROAR_2_TICKS = 76;
    public static final int ROAR_2_SOUND_AT = 39;
    public static final int BITE_TICKS = 26;
    public static final int BEAM_TICKS = 156;
    public static final int STOMP_TICKS = 32;
    public static final int WHIP_TICKS = 36;
    public static final int ENTRANCE_TICKS = 292;
    private static final int ROAR_SOUND_AT = 6;
    public static final int BITE_SNAP_AT = 12;
    /** His walk animation's stride (animation.king_ghidorah.walk, 2.4 s at its own pace), in ticks. */
    public static final int WALK_TICKS = 48;
    /**
     * When in his stride each hind foot comes down (measured on his walk animation: his left foot touches the ground 3
     * ticks in, his right 27), a couple of ticks early: the pack's footsteps thud about 0.15 s in.
     */
    public static final int[] WALK_FOOTFALLS = {1, 25};
    /** When in his stride each hind foot is down on the ground (his left, then his right): its footprint is pressed then. */
    public static final int[] WALK_TOUCHDOWNS = {3, 27};
    /**
     * Where each hind foot comes down as he walks (his right; his left is its mirror), and how big its footprint is, half
     * its width and half its length: model units (UNIT), measured on his walk animation (his three toes spread, the
     * spur behind).
     */
    public static final Vec3 WALK_FOOT = new Vec3(11.4, 0.0, 7.5);
    public static final double WALK_FOOT_HALF_WIDTH = 5.2;
    public static final double WALK_FOOT_HALF_LENGTH = 8.1;
    /**
     * The small craters his feet leave (blocks): as he walks, {@link #WALK_CRATER_RADIUS} round and
     * {@link #WALK_CRATER_DEPTH} deep at the middle; Godzilla's footprints are bigger. His stomp's is another matter:
     * as big as Minus Zero's stomp leaves (Destruction.stompCrater).
     */
    public static final double WALK_CRATER_RADIUS = 3.5;
    public static final int WALK_CRATER_DEPTH = 2;
    /**
     * The ditch he drives into the ground coming down out of the sky (Destruction.ditch: flat-bottomed out to its floor
     * radius, sloping up to the ground at its radius; blocks), and the hole he hauls himself out of at his entrance, dug
     * as he starts to (ENTRANCE_HOLE_AT, as the earth gives way with its loudest crack).
     */
    public static final double LANDING_DITCH_FLOOR = 15.0 * SIZE;
    public static final double LANDING_DITCH_RADIUS = 26.0 * SIZE;
    public static final int LANDING_DITCH_DEPTH = (int) Math.round(5 * SIZE);
    public static final double ENTRANCE_HOLE_FLOOR = 24.0 * SIZE;
    public static final double ENTRANCE_HOLE_RADIUS = 50.0 * SIZE;
    public static final int ENTRANCE_HOLE_DEPTH = (int) Math.round(13 * SIZE);
    public static final int ENTRANCE_HOLE_AT = 160;
    /** How fast his walk animation carries him over the ground at its own pace (his planted feet, measured): blocks a tick. */
    public static final double WALK_BLOCKS_PER_TICK = 0.35 * SIZE;
    /** How long his animations take to blend from one into the next (his main controller's transition). */
    private static final int MAIN_TRANSITION = 6;
    /** How long his flying sound (his wingbeats) lasts: it plays again as it ends while he's in the air. */
    private static final int FLYING_SOUND_TICKS = 164;
    public static final int STOMP_HIT_AT = 17;
    public static final int WHIP_HIT_AT = 15;
    /** The tick his beams stop (the animation's BEAM_END: as long as his gravity beam sound roars, before it fades). */
    public static final int BEAM_END_AT = 136;
    /**
     * His gravity beams (to destroy: not his lift) blaze this much longer, 4 s, and so does their trail of explosions
     * (animation.king_ghidorah.gravity_beam holds them that much longer; their sound sounds again to last it out).
     */
    public static final int BEAM_EXTRA_TICKS = 80;
    public static final int GRAVITY_BEAM_TICKS = BEAM_TICKS + BEAM_EXTRA_TICKS;
    public static final int GRAVITY_BEAM_END_AT = BEAM_END_AT + BEAM_EXTRA_TICKS;
    /** A head cut off (Godzilla's tail: GodzillaEntity.tailCutsHead) grows back after a minute. */
    public static final int HEAD_REGROW_TICKS = 60 * 20;
    /** The last of that, 4 s, it's seen to grow: out of the stump, little by little, till it's whole and roars ({@link #headGrowth}). */
    public static final int HEAD_GROWS_TICKS = 4 * 20;
    /** At a sixth of his health or less, Minus Zero's beam finishes him (GodzillaEntity.finishingBreathAt). */
    public static final float FINISHABLE_HEALTH = 1.0F / 6.0F;
    /** His collapse (animation.king_ghidorah.death, 3.6 s); then his corpse lies there (ghidorahCorpseSeconds). */
    public static final int DEATH_TICKS = 72;
    /** Disintegrating, his corpse crumbles away over this long. */
    public static final int CRUMBLE_TICKS = 50;

    /** His anti-gravity beams' older sound, under the newer one: his golden beams', this much lower. */
    static final float ANTI_GRAVITY_PITCH = 0.62F;

    /** When his beams stop: his gravity beams' {@link #GRAVITY_BEAM_END_AT}, his lift's {@link #BEAM_END_AT}. */
    public static int beamEndAt(int action) {
        return action == ACTION_BEAM ? GRAVITY_BEAM_END_AT : BEAM_END_AT;
    }

    /** How long his gravity beams ({@link #GRAVITY_BEAM_TICKS}) or his lift ({@link #BEAM_TICKS}) lasts in all. */
    public static int beamTicks(int action) {
        return action == ACTION_BEAM ? GRAVITY_BEAM_TICKS : BEAM_TICKS;
    }

    public static final double BEAM_MIN_RANGE = 40.0;
    /** At Minus Zero he sometimes fires them (or lifts him) from nearer than that, but no nearer than this. */
    private static final double POINT_BLANK = 24.0;
    /** How far off he fires them at what he's after (they reach {@link BeamPath#REACH}). */
    public static final double BEAM_RANGE = 240.0;
    /** Every block this far round where a beam strikes is vaporized. */
    public static final double VAPORIZE_RADIUS = 12.0;
    /** And this far round its path, all the way there. */
    private static final double BORE_RADIUS = 2.5;
    /** How high his lift hauls what it holds before it lets go. */
    public static final double LIFT_HEIGHT = 34.0;
    /** A bite lands within this far (blocks, across the ground) of the point below where its jaws close: close in. */
    public static final double BITE_RADIUS = 8.0;
    static final double STOMP_RADIUS = 16.0 * SIZE;
    static final double WHIP_INNER = 8.0 * SIZE;
    static final double WHIP_OUTER = 66.0 * SIZE;
    /** How high over the ground he carries what he's grabbed before he slams it down. */
    public static final double GRAB_ALTITUDE = 48.0;
    /** How far off Godzilla he climbs, to come over him and take hold of him (blocks, on the level). */
    private static final double CLIMB_CLEAR = 32.0;
    private static final double FLY_SPEED = 1.6;
    private static final int BEAM_COOLDOWN = 15 * 20;
    private static final int LIFT_COOLDOWN = 20 * 20;
    private static final int GRAB_COOLDOWN = 45 * 20;
    private static final int RETREAT_COOLDOWN = 2 * 60 * 20;

    /**
     * His three heads, and where their mouths are (model units: his right, up, forward) as they fire their beams
     * (animation.king_ghidorah.gravity_beam, 2 s in), and as they snap shut on a bite (bite_*, 0.62 s), and when their
     * beams fire (animation seconds).
     */
    public enum Head {
        // (0.2.0: a fifth of a unit lower than they were, his model set down that much onto his new talons)
        // (their bites reached 12.4 units, 8 blocks, further out once: further than Godzilla could hit him from)
        MIDDLE("c", 0.0, 69.9, 55.4, 0.0, 48.9, 52.5, 1.2, 0.0, 96.3, 11.8),
        RIGHT("r", 19.4, 66.4, 51.2, 22.8, 48.1, 45.8, 1.35, 18.4, 91.1, 9.7),
        LEFT("l", -19.4, 66.7, 51.4, -22.8, 48.1, 45.8, 1.5, -18.4, 91.1, 9.7);

        public final String bone;
        final Vec3 beamMouth;
        public final Vec3 biteMouth;
        /** Where its neck ends, cut off (where its last neck bone, neck_*_8, hinges, as he stands). */
        final Vec3 stump;
        /** The tick its beam fires. */
        public final int fireAt;

        Head(String bone, double bx, double by, double bz, double kx, double ky, double kz, double fireSeconds,
             double sx, double sy, double sz) {
            this.bone = bone;
            this.beamMouth = new Vec3(bx, by, bz).scale(UNIT);
            this.biteMouth = new Vec3(kx, ky, kz).scale(UNIT);
            this.stump = new Vec3(sx, sy, sz).scale(UNIT);
            this.fireAt = (int) Math.round(fireSeconds * 20);
        }

        /** Each head's beam strikes a little apart from the others': {right, up} blocks off the aim. */
        public Vec3 spread(int tick) {
            double wobble = Math.sin(tick * 0.31 + ordinal() * 2.1) * 1.2;
            return switch (this) {
                case MIDDLE -> new Vec3(wobble, 0.0, 0.0);
                case RIGHT -> new Vec3(4.0 + wobble, -0.5, 0.0);
                case LEFT -> new Vec3(-4.0 + wobble, -0.5, 0.0);
            };
        }
    }

    /** Where a flight is: up off the ground, after its prey, carrying it up, diving, landing; or fleeing. */
    private enum Flight {
        TAKEOFF, APPROACH, ASCEND, DIVE, FLEE, CHASE, VISIT, HOVER, CONQUER, FLY_BACK, CIRCLE, PASS, CROSS, LAND
    }

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.king_ghidorah.idle");
    private static final String WALK_NAME = "animation.king_ghidorah.walk";
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(WALK_NAME);
    private static final RawAnimation FLY_CARRY = RawAnimation.begin().thenLoop("animation.king_ghidorah.fly_carry");
    private static final RawAnimation TAKEOFF = RawAnimation.begin().thenPlay("animation.king_ghidorah.takeoff")
            .thenLoop("animation.king_ghidorah.fly_ascend");
    private static final RawAnimation TOUCHDOWN = RawAnimation.begin().thenPlay("animation.king_ghidorah.touchdown")
            .thenLoop("animation.king_ghidorah.idle");
    /** His flight clips (FlightRhythm picks among them as he flies). */
    private static final java.util.EnumMap<FlightRhythm.Clip, RawAnimation> FLIGHT = new java.util.EnumMap<>(FlightRhythm.Clip.class);

    static {
        for (FlightRhythm.Clip c : FlightRhythm.Clip.values()) {
            FLIGHT.put(c, RawAnimation.begin().thenLoop("animation.king_ghidorah." + c.clip));
        }
    }

    /** One wingbeat flying on (ticks: tools/make_ghidorah.py's FLAP_LEN), and how long one flight clip blends into the next. */
    public static final int FLAP_TICKS = 80;
    public static final int FLIGHT_TRANSITION = 10;
    /** His takeoff (tools/make_ghidorah.py's TAKEOFF_LEN: the 18 ticks he goes straight up) and touchdown, ticks. */
    public static final int TAKEOFF_TICKS = 18;
    public static final int TOUCHDOWN_TICKS = 16;
    /** The height of his middle above his feet, in his model's units over 16 (what he banks about: the renderer). */
    public static final float BANK_PIVOT = 3.0F;
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("animation.king_ghidorah.death");

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.INT);
    /** The game time (its low 32 bits) the action began: both sides count from it. */
    private static final EntityDataAccessor<Integer> DATA_ACTION_START = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> DATA_AIM = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.VECTOR3);
    /** Whether what his gravity beams are aimed at stops them (as big as Godzilla). */
    private static final EntityDataAccessor<Boolean> DATA_AIM_STOPS = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CARRYING = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    /** Which of his heads are cut off (a bit for each, by Head ordinal). */
    private static final EntityDataAccessor<Integer> DATA_SEVERED = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.INT);
    /** The player his left head is looking over, curious (their entity id), or -1. */
    private static final EntityDataAccessor<Integer> DATA_CURIOUS = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.INT);
    /** What his storm script has him do, and when and where (KingGhidorahStormScript's plan). */
    static final EntityDataAccessor<CompoundTag> DATA_STORM_PLAN = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private final KingGhidorahStormScript storm = new KingGhidorahStormScript(this);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("boss." + GodzillaMinusOne.MODID + ".king_ghidorah"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);

    private int beamCooldown = 60;
    /** Server side: for each head cut off, ticks until it's grown back (0: it doesn't, or it's whole). */
    private final int[] regrowIn = new int[3];
    /** How many ticks of {@link #HEAD_GROWS_TICKS} each head cut off has been growing back for: a byte each (0: it isn't yet). */
    private static final EntityDataAccessor<Integer> DATA_GROWING = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.INT);
    /** (client) the same, smoothed for drawing: this tick's and the last's. */
    private final float[] growing = new float[3];
    private final float[] growingO = new float[3];
    /** Server side: ticks his corpse has lain there (since he started to collapse). */
    private int corpseTicks;
    private int liftCooldown = 200;
    private int grabCooldown = 200;
    private int biteCooldown;
    private int stompCooldown;
    private int whipCooldown;
    private int retreatCooldown;
    private int roarTimer;
    /** His next standard roar is Roar 2 (they alternate; saved with him). */
    private boolean roar2Next;
    private int decisionDelay;
    /** Footsteps the server has sounded (his landings, his heaves at his entrance), for their turns. */
    private int serverSteps;
    /** Footsteps his walk has sounded on this client, for their turns; footprints it has pressed on the server. */
    private int walkSteps;
    private int walkPrints;
    /**
     * On each side, client and server: how far into his walk he is (animation ticks: it runs at strideSpeed), how fast
     * he's going, and for how long he's walked (-1: he isn't). (The client's sounds his footsteps; the server's presses
     * his footprints.)
     */
    private double walkClock;
    private double walkClockSpeed;
    private double groundSpeed;
    /** (Client side) how his wings go flying (FlightRhythm), when he took off and landed (flightClock: his flight's own
     * ticks, counted on this client), his bank. */
    private final FlightRhythm rhythm = new FlightRhythm(FLAP_TICKS, FLIGHT_TRANSITION, getUUID().getMostSignificantBits());
    private boolean flightSeen;
    private boolean wasFlying;
    private int flightClock;
    private int tookOffAt = -1000;
    private int landedAt = -1000;
    private float bank;
    private float bankO;
    private long shapeFlightTick = Long.MIN_VALUE;
    private double shapeX;
    private double shapeY;
    private double shapeZ;
    private float shapeYaw;
    private int walkingFor = -1;
    /** Ticks till his flying sound plays again. */
    private int flyingSoundIn;
    /** How far into his action his last tick got (-1: not yet), and this tick's stretch of it (reached). */
    private int actionTickedTo = -1;
    protected int actionFrom = -1;
    protected int actionTo = -1;
    @Nullable
    private LivingEntity lastTarget;
    @Nullable
    private Integer walkFloorOverride;
    @Nullable
    private Vec3 walkTarget;
    // his entrance
    private boolean wantsEntrance;
    private boolean entranceDone;
    private long stormAt = -1L;
    private float entranceYaw;
    // a flight
    private Flight flight = Flight.TAKEOFF;
    private int flightTicks;
    @Nullable
    private LivingEntity prey;
    @Nullable
    private Vec3 fleeFrom;
    /** The Shinden he's flying after (ACTION_PURSUE). */
    @Nullable
    private ShindenEntity chased;
    private int pursueCooldown;
    private boolean slammed;
    // what his lift holds, and where it was taken from
    @Nullable
    private LivingEntity lifted;
    private double liftedFromY;
    /** Beams vaporizing what they strike, a bit at a time. */
    private final List<Vaporize> vaporizing = new ArrayList<>();
    /** (client) Where each head's mouth was last drawn, relative to him (client.render.KingGhidorahRenderer). */
    public final Vec3[] drawnMouths = new Vec3[3];
    /** ...and where each head joins its neck: the way from there to its mouth is the way it's facing (the harness). */
    public final Vec3[] drawnHeads = new Vec3[3];
    /** ...and the middle of each open mouth, between its jaws: where its light gathers, and its beam comes out of. */
    public final Vec3[] drawnGapes = new Vec3[3];

    public KingGhidorahEntity(EntityType<? extends KingGhidorahEntity> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.noCulling = true;          // (his wings and tails reach far outside his hitbox)
        this.setMaxUpStep(6.0F);
        this.setPersistenceRequired();
        this.moveControl = new GodzillaEntity.GodzillaMoveControl(this, 4.0F);
        if (!level.isClientSide) {
            applyConfig();
            this.roarTimer = Config.ROAR_INTERVAL.get() * 20;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ATTACK_DAMAGE, 2000.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 3.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.FOLLOW_RANGE, BEAM_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 20.0D);
    }

    /** Minus Zero's health and the damage of his blows (maxHealth, attackDamage). */
    private void applyConfig() {
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(Config.GODZILLA_MAX_HEALTH.get());
        }
        AttributeInstance damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.setBaseValue(Config.GODZILLA_ATTACK_DAMAGE.get());
        }
        setHealth(getMaxHealth());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, ACTION_NONE);
        this.entityData.define(DATA_ACTION_START, 0);
        this.entityData.define(DATA_AIM, new Vector3f());
        this.entityData.define(DATA_AIM_STOPS, false);
        this.entityData.define(DATA_FLYING, false);
        this.entityData.define(DATA_CARRYING, false);
        this.entityData.define(DATA_SEVERED, 0);
        this.entityData.define(DATA_GROWING, 0);
        this.entityData.define(DATA_CURIOUS, -1);
        this.entityData.define(DATA_STORM_PLAN, new CompoundTag());
        this.entityData.define(DATA_SCENE, new CompoundTag());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STORM_PLAN.equals(key) && this.storm != null) {
            this.storm.read(this.entityData.get(DATA_STORM_PLAN));
        } else if (DATA_SCENE.equals(key) && this.scene != null) {
            this.scene.take(this.entityData.get(DATA_SCENE));
            this.lerpSteps = 0;
        }
    }

    // ------------------------------------------------------------------ his scenes with Godzilla Minus Zero (RivalSceneController)

    private static final EntityDataAccessor<CompoundTag> DATA_SCENE = SynchedEntityData.defineId(KingGhidorahEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private final RivalPart scene = new RivalPart(this);
    /** (Server) held for one that's being got ready: he flies to his place in it, and stands there. */
    private boolean heldForScene;

    /** His part in the scene he's in with Godzilla Minus Zero, or was last. */
    public RivalPart scene() {
        return this.scene;
    }

    void setScene(@Nullable RivalScene scene) {
        for (Head head : Head.values()) {
            if (scene != null && isSevered(head) && growingTicks(head) == 0) {
                growBackNow(head);      // (he's to have the use of all three)
            }
        }
        this.entityData.set(DATA_SCENE, scene == null ? new CompoundTag() : scene.save());
    }

    /** In one, or (server) being got ready for one. */
    boolean inScene() {
        return this.heldForScene || this.scene != null && this.scene.on();
    }

    void holdForScene(boolean held) {
        this.heldForScene = held;
    }

    /** (Server) whether one can have him: at nothing that can't be cut short. */
    boolean freeForScene() {
        return isAlive() && !isShape() && !isNoAi() && !inEntrance() && !this.storm.active() && !isTransformingToG() && !this.scene.on() && !isFiringAny()
                && this.lifted == null && this.mauling == null && this.knocked == null && getPassengers().isEmpty() && !isInWater()
                && getAction() != ACTION_BEAM && getAction() != ACTION_LIFT;
    }

    /** (Server) whatever he was at is over; up in the air, he's still up there. */
    void dropForScene() {
        stopEverything();
        endAction();
    }

    /** (Server) he's met {@code godzilla}, roared at him and had his breath: no more of that. */
    void hasMet(GodzillaEntity godzilla) {
        this.greeted = godzilla.getUUID();
        this.greetingOwed = false;
        this.openingOver = godzilla.getUUID();
        this.lastTarget = godzilla;
    }

    /** (Server) off to {@code to}, facing {@code foe} all the way, there to land and stand. */
    void flyOff(LivingEntity foe, Vec3 to) {
        Vec3 way = to.subtract(position()).multiply(1.0, 0.0, 1.0);
        boolean up = isFlying();
        this.gFlyBackFoe = foe;
        this.gFlyBackFrom = position();
        this.gFlyBackFor = way.length();
        this.gFlyBackAlong = this.gFlyBackFor > 0.5 ? way.normalize() : Vec3.directionFromRotation(0.0F, getYRot());
        this.flyBackOnly = true;
        beginFlight(ACTION_G_FLY_BACK);
        if (up) {
            next(Flight.FLY_BACK);
        }
    }

    /** (Server) driven into the ground he's come down hard on. */
    void crushUnderLanding(ServerLevel level) {
        dig(level, LANDING_DITCH_FLOOR, LANDING_DITCH_RADIUS, LANDING_DITCH_DEPTH, 1.2);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || inScene();
    }

    @Override
    public void travel(Vec3 input) {
        if (this.scene.on()) {
            calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    @Override
    protected void pushEntities() {
        if (!this.scene.on()) {
            super.pushEntities();
        }
    }

    /** (In one, every client has him where it does by its own clock.) */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (!this.scene.on()) {
            super.lerpTo(x, y, z, yRot, xRot, steps, teleport);
        }
    }

    /** What he does with his storm. */
    public KingGhidorahStormScript stormScript() {
        return this.storm;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MaulGoal(this));
        this.goalSelector.addGoal(1, new KeepOffGoal(this));
        this.goalSelector.addGoal(2, new HuntGoal(this));
        this.goalSelector.addGoal(3, new RazeGoal(this));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 64.0F) {
            @Override
            public boolean canUse() {
                return !((KingGhidorahEntity) this.mob).isBusy() && super.canUse();
            }
        });
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isBusy() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new Revenge(this));
        this.targetSelector.addGoal(2, new Prey(this));
    }

    // ------------------------------------------------------------------ state

    /** What he's doing: {@link #ACTION_NONE}, a roar, a bite ({@link #ACTION_BITE} + a head), his beam... */
    public int getAction() {
        return this.entityData.get(DATA_ACTION);
    }

    /** Ticks into what he's doing, by the server's clock (on either side). */
    /** When (game time) what he's doing began: the server's, synced to every client watching. */
    public int getActionStart() {
        return this.entityData.get(DATA_ACTION_START);
    }

    public int getActionTicks() {
        return (int) level().getGameTime() - this.entityData.get(DATA_ACTION_START);
    }

    /** The same, to the fraction of a tick (for his animations). */
    public double getActionTicks(double partialTick) {
        return getActionTicks() + partialTick;
    }

    /** Where his beams are aimed (world). */
    public Vec3 getAim() {
        Vector3f v = this.entityData.get(DATA_AIM);
        return new Vec3(v.x(), v.y(), v.z());
    }

    public boolean isFlying() {
        return this.entityData.get(DATA_FLYING);
    }

    public boolean isCarrying() {
        return this.entityData.get(DATA_CARRYING);
    }

    /** Whether a beam fires from this head now (his gravity beams or his lift). */
    public boolean isFiring(Head head) {
        int action = getAction();
        int t = getActionTicks();
        return (action == ACTION_BEAM || action == ACTION_LIFT) && t >= head.fireAt && t < beamEndAt(action) + head.ordinal() * 2
                && !isSevered(head);
    }

    // ------------------------------------------------------------------ his heads cut off

    /** Whether {@code head} is cut off (Godzilla's tail; Minus Zero's finishing beam rips off his middle one). */
    public boolean isSevered(Head head) {
        return (this.entityData.get(DATA_SEVERED) & (1 << head.ordinal())) != 0;
    }

    /**
     * Server side: {@code head} cut off (nothing happens if it is already): blood sprays from the stump, it can neither
     * bite nor fire, and after {@code regrowTicks} it's grown back (0: it doesn't; never in less than HEAD_GROWS_TICKS).
     */
    public void severHead(Head head, int regrowTicks) {
        if (!(level() instanceof ServerLevel level) || isSevered(head)) {
            return;
        }
        this.entityData.set(DATA_SEVERED, this.entityData.get(DATA_SEVERED) | (1 << head.ordinal()));
        this.regrowIn[head.ordinal()] = regrowTicks <= 0 ? 0 : Math.max(regrowTicks, HEAD_GROWS_TICKS);
        setGrowing(head, 0);
        Vec3 stump = stump(head);
        level.sendParticles(BLOOD, stump.x, stump.y, stump.z, 160, 2.5, 2.5, 2.5, 0.0);
        level.sendParticles(ParticleTypes.LAVA, stump.x, stump.y, stump.z, 20, 1.5, 1.5, 1.5, 0.0);
        level.sendParticles(ParticleTypes.EXPLOSION, stump.x, stump.y, stump.z, 3, 1.0, 1.0, 1.0, 0.0);
        sound(level, stump, ModSounds.KING_GHIDORAH_HURT.get(), 20.0F, 0.6F);
        sound(level, stump, SoundEvents.PLAYER_ATTACK_CRIT, 16.0F, 0.5F);
        int action = getAction();
        if (action == ACTION_BITE + head.ordinal()) {
            endAction(); // (its bite stops short)
        }
    }

    /** Where {@code head}'s neck ends when it's cut off (world). */
    public Vec3 stump(Head head) {
        return locator(head.stump);
    }

    private void regrowTick(ServerLevel level) {
        for (Head head : Head.values()) {
            int k = head.ordinal();
            if (this.regrowIn[k] <= 0) {
                continue;
            }
            int left = --this.regrowIn[k];
            if (!isSevered(head)) {
                continue;
            }
            if (left == 0) {
                this.entityData.set(DATA_SEVERED, this.entityData.get(DATA_SEVERED) & ~(1 << k));
                setGrowing(head, 0);
                Vec3 stump = stump(head);
                level.sendParticles(ParticleTypes.GLOW, stump.x, stump.y, stump.z, 60, 2.0, 3.0, 2.0, 0.05);
            } else if (left < HEAD_GROWS_TICKS) {
                setGrowing(head, HEAD_GROWS_TICKS - left);
                growTick(level, head, HEAD_GROWS_TICKS - left);
            }
        }
    }

    private void setGrowing(Head head, int ticks) {
        int at = head.ordinal() * 8;
        this.entityData.set(DATA_GROWING, this.entityData.get(DATA_GROWING) & ~(0xFF << at) | ticks << at);
    }

    private int growingTicks(Head head) {
        return this.entityData.get(DATA_GROWING) >> head.ordinal() * 8 & 0xFF;
    }

    /**
     * How much of {@code head}, cut off, has grown back: 0 (a stump) to 1 (as good as whole). It takes
     * {@link #HEAD_GROWS_TICKS}; till it's done it's still cut off ({@link #isSevered}), and neither bites nor fires.
     */
    public float headGrowth(Head head, float partialTick) {
        int k = head.ordinal();
        float ticks = level().isClientSide ? Mth.lerp(partialTick, this.growingO[k], this.growing[k]) : growingTicks(head);
        return Mth.clamp(ticks / HEAD_GROWS_TICKS, 0.0F, 1.0F);
    }

    /** (client) each head's growth followed a tick at a time, however the server's word of it comes in. */
    private void followGrowth() {
        for (Head head : Head.values()) {
            int k = head.ordinal();
            this.growingO[k] = this.growing[k];
            int to = growingTicks(head);
            if (to == 0 || Math.abs(to - this.growing[k]) > 12.0F) {
                this.growing[k] = this.growingO[k] = to;            // (not growing, or seen only now, half way through)
            } else {
                this.growing[k] = Mth.clamp(to, this.growing[k], this.growing[k] + 1.6F);
            }
        }
    }

    /** When in its growth its jaws open and it roars (ticks). */
    public static final int GROWN_ROARS_AT = 60;

    /** A tick of a head growing back out of its stump: blood, less and less, golden sparks, the wet sound of it; then its roar. */
    private void growTick(ServerLevel level, Head head, int t) {
        Vec3 stump = stump(head);
        float k = t / (float) HEAD_GROWS_TICKS;
        if (t % 2 == 0) {
            level.sendParticles(BLOOD, stump.x, stump.y, stump.z, (int) (14 * (1.0F - k)) + 1, 1.6, 1.6, 1.6, 0.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, stump.x, stump.y + 4.0 * k, stump.z, 6, 1.5, 2.0 + 3.0 * k, 1.5, 0.2);
            level.sendParticles(GOLD_DUST, stump.x, stump.y + 4.0 * k, stump.z, 4, 1.5, 1.5 + 3.0 * k, 1.5, 0.0);
        }
        if (t == 1) {
            sound(level, stump, ModSounds.KING_GHIDORAH_HEAD_REGROWS.get(), 16.0F, 1.0F);     // (all of it, its cry as well)
        }
        if (t == GROWN_ROARS_AT) {
            roarShake(level, 1.5F);
        }
    }

    /**
     * Turning into G-Ghidorah, a head that's been cut off grows out of its stump again, slowly: how much of it's there
     * {@code t} seconds in, 0 to 1, in surges (all of it by {@link #REGROWN_AT}, in time for his roar).
     */
    public static float regrown(float t) {
        float x = Mth.clamp((t - REGROWS_FROM) / (REGROWN_AT - REGROWS_FROM), 0.0F, 1.0F);
        // (a surge every tenth of the way: fast, then nearly still, and never back)
        return Mth.clamp(x - 0.0155F * Mth.sin(x * Mth.TWO_PI * 10.0F), 0.0F, 1.0F);
    }

    /** From when, and by when, a cut-off head's grown back as he turns into G-Ghidorah (seconds in, of 20). */
    public static final float REGROWS_FROM = 1.5F;
    public static final float REGROWN_AT = 16.0F;

    /** The stump as a new head grows out of it: blood, then sparks and atomic light, and the wet sound of it. */
    private void regrowEffects(ServerLevel level, int t, float seconds) {
        if (seconds < REGROWS_FROM || seconds > REGROWN_AT) {
            return;
        }
        for (Head head : Head.values()) {
            if (!isSevered(head)) {
                continue;
            }
            Vec3 stump = stump(head);
            float k = regrown(seconds);
            if (Config.G_PARTICLES.get() && t % 3 == 0) {
                level.sendParticles(BLOOD, stump.x, stump.y, stump.z, (int) (10 * (1.0F - k)) + 1, 1.6, 1.6, 1.6, 0.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, stump.x, stump.y + 4.0 * k, stump.z, 4, 1.5, 2.0 + 3.0 * k, 1.5, 0.15);
            }
            if (t % 29 == 0) {
                sound(level, stump, SoundEvents.SLIME_SQUISH, 14.0F, 0.45F + 0.2F * k);
            }
        }
    }

    /** For the harness: {@code head}, cut off, starts growing back now. */
    public void growBackNow(Head head) {
        if (isSevered(head)) {
            this.regrowIn[head.ordinal()] = HEAD_GROWS_TICKS;
        }
    }

    /** Game tests: ticks until {@code head} grows back (0: it isn't growing back). */
    public int regrowsIn(Head head) {
        return this.regrowIn[head.ordinal()];
    }

    /** Blood (dark red). */
    public static final net.minecraft.core.particles.DustParticleOptions BLOOD =
            new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.45F, 0.02F, 0.02F), 2.5F);

    /** Whether Minus Zero's beam would finish him now: a sixth of his health or less ({@link #FINISHABLE_HEALTH}). */
    public boolean finishable() {
        return isAlive() && !inEntrance() && getHealth() <= getMaxHealth() * FINISHABLE_HEALTH;
    }

    /**
     * Minus Zero's last beam strikes him, a sixth of his health or less left: it rips his middle head off, and he
     * collapses (dead: then his corpse, ghidorahCorpseSeconds, ghidorahGetsUp).
     */
    public void finishOff(DamageSource source) {
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        severHead(Head.MIDDLE, 0);
        Vec3 stump = stump(Head.MIDDLE);
        level.sendParticles(BLOOD, stump.x, stump.y + 3.0, stump.z, 240, 4.0, 5.0, 4.0, 0.0);
        level.sendParticles(ParticleTypes.FLASH, stump.x, stump.y, stump.z, 2, 0.0, 0.0, 0.0, 0.0);
        ModNetwork.shake(level, stump, 160.0, 1.2F, 2.0F);
        endAction();
        this.lifted = null;
        setHealth(0.0F);
        dieForReal(source);         // (his end: no transformation now)
    }

    public boolean isBusy() {
        return getAction() != ACTION_NONE || inScene();
    }

    /** Whether any of his heads is firing. */
    public boolean isFiringAny() {
        for (Head head : Head.values()) {
            if (isFiring(head)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the light of his beams

    /** How far apart the lights along his beams are (blocks). */
    private static final double BEAM_LIGHT_STEP = 7.0;
    private static final int BEAM_LIGHTS = 24;
    /** The light blocks along his beams now (the server's), and where they'll be. */
    private final Set<BlockPos> beamLights = new HashSet<>();

    /**
     * While his beams blaze, the world about them is lit up as by any light (the game's block light, warm and yellow):
     * light blocks (Blocks.LIGHT, level 15) in the air along each beam and just short of where it strikes, moved as
     * the beams sweep and taken away as they stop (and when he's gone). Only in the air: nothing is replaced.
     */
    private void lightBeams(ServerLevel level) {
        Set<BlockPos> wanted = new HashSet<>();
        if (!isDeadOrDying() && !isRemoved()) {
            Vec3 aim = getAim();
            for (Head head : Head.values()) {
                if (!isFiring(head)) {
                    continue;
                }
                Vec3 mouth = beamMouth(head);
                Vec3 end = beamEnd(head, mouth, aim);
                double length = mouth.distanceTo(end);
                if (length < 1.0) {
                    continue;
                }
                // (further apart along a very long one: no more than BEAM_LIGHTS of them to a beam)
                for (double s = 3.0; s < length - 2.0; s += Math.max(BEAM_LIGHT_STEP, length / BEAM_LIGHTS)) {
                    beamLight(level, wanted, mouth.lerp(end, s / length));
                }
                beamLight(level, wanted, end.add(mouth.subtract(end).scale(1.5 / length)));
            }
        }
        for (java.util.Iterator<BlockPos> it = this.beamLights.iterator(); it.hasNext(); ) {
            BlockPos pos = it.next();
            if (!wanted.contains(pos)) {
                if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                it.remove();
            }
        }
        for (BlockPos pos : wanted) {
            if (!this.beamLights.contains(pos) && level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
                this.beamLights.add(pos);
            }
        }
    }

    private static void beamLight(ServerLevel level, Set<BlockPos> wanted, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        if (level.isLoaded(pos)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.LIGHT)) {
                wanted.add(pos);
            }
        }
    }

    /** How many light blocks his beams have lit now (game tests, harness). */
    public int beamLightCount() {
        return this.beamLights.size();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level && !this.beamLights.isEmpty()) {
            for (BlockPos pos : this.beamLights) {
                if (level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            this.beamLights.clear();
        }
        if (level() instanceof ServerLevel level && reason.shouldDestroy()) {
            com.npjt25.godzillaminusone.storm.KingGhidorahStormController.get(level).bereave(level, getUUID());
        }
        super.remove(reason);
    }

    public boolean inEntrance() {
        return getAction() == ACTION_ENTRANCE || getAction() == ACTION_STORM_ENTRANCE;
    }

    /** The lowest Y his stride destroys anything at (walkBreaksFromY; a game test sets its own). */
    public int walkFloorY() {
        return this.walkFloorOverride != null ? this.walkFloorOverride : Config.WALK_BREAKS_FROM_Y.get();
    }

    public void setWalkFloorY(@Nullable Integer y) {
        this.walkFloorOverride = y;
    }

    /** World position of a point on him: {@code x} blocks to his right, {@code y} up, {@code z} forward. */
    public Vec3 locator(Vec3 local) {
        return locate(position(), this.yBodyRot, local);
    }

    /** A point on him ({right, up, forward} blocks from his feet), standing at {@code pos} facing {@code yaw}. */
    public static Vec3 locate(Vec3 pos, float yaw, Vec3 local) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        return pos.add(fwd.scale(local.z)).add(right.scale(local.x)).add(0.0, local.y, 0.0);
    }

    public Vec3 beamMouth(Head head) {
        return locator(head.beamMouth);
    }

    /** Where a head's beam ends ({@link #beamStrike}). */
    public Vec3 beamEnd(Head head, Vec3 from, Vec3 aim) {
        return beamStrike(head, from, aim).at();
    }

    /**
     * Where a head's beam strikes, its aim spread a little from the others'. His gravity beams: through what he's aimed
     * at and on, to the first solid thing in their way, as far as they reach (BeamPath); something as big as Godzilla
     * stops them. His lift's beams end at what they hold.
     */
    public BeamPath.Strike beamStrike(Head head, Vec3 from, Vec3 aim) {
        boolean ahead = true;
        if (getAction() == ACTION_BEAM) {
            Vec3 before = before(from, aim);
            ahead = before == aim;
            aim = before;
        }
        Vec3 fwd = aim.subtract(from);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x).normalize();
        boolean lift = getAction() == ACTION_LIFT;
        Vec3 off = lift ? head.spread(this.tickCount).scale(0.15) : head.spread(this.tickCount);
        Vec3 through = aim.add(right.scale(off.x)).add(0.0, off.y, 0.0);
        Vec3 dir = through.subtract(from);
        if (lift || dir.lengthSqr() < 1.0) {
            return new BeamPath.Strike(through, true);
        }
        boolean stopped = ahead && this.entityData.get(DATA_AIM_STOPS);
        BlockHitResult hit = BeamPath.cast(level(), this, from, dir.normalize(), stopped ? dir.length() : BeamPath.REACH);
        return hit.getType() == HitResult.Type.MISS ? new BeamPath.Strike(stopped ? through : hit.getLocation(), stopped) : new BeamPath.Strike(hit.getLocation(), true);
    }

    /** How far round from the way he faces a beam leaves his mouth at most (degrees), and at least how far ahead of it it's aimed then. */
    public static final float BEAM_ROUND = 60.0F;
    private static final double BEAM_AHEAD = 8.0;

    /** {@code aim}, unless it's come round behind the mouth his beam's from (what he fires at in under his chins, say): then as far round as it goes. */
    private Vec3 before(Vec3 from, Vec3 aim) {
        Vec3 way = aim.subtract(from);
        double flat = way.horizontalDistance();
        float round = flat < 1.0E-3 ? 180.0F : Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F - this.yBodyRot);
        if (Math.abs(round) <= BEAM_ROUND) {
            return aim;
        }
        // (behind him: straight on; off to his side: as far to that side as his heads go)
        float to = Math.abs(round) > 120.0F ? 0.0F : Math.signum(round) * BEAM_ROUND;
        return from.add(Vec3.directionFromRotation(0.0F, this.yBodyRot + to).scale(Math.max(flat, BEAM_AHEAD))).add(0.0, way.y, 0.0);
    }

    /** As wide as this (blocks), what his gravity beams are aimed at stops them; anything smaller, they go on through. */
    private static final float STOPS_BEAMS = 3.0F;

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (!level().isClientSide && this.wantsEntrance && !this.entranceDone && getAction() == ACTION_NONE) {
            this.wantsEntrance = false;
            if (KingGhidorahStormScript.entersByStorm((ServerLevel) level())) {
                this.entranceDone = true;
                this.storm.startEntrance();
            } else {
                startEntrance();
            }
        }
        if (getAction() == ACTION_ENTRANCE) {
            // he rises where he is: no turning, no walking, nothing moves him
            setYRot(this.entranceYaw);
            this.yBodyRot = this.entranceYaw;
            this.yHeadRot = this.entranceYaw;
            setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
        }
        super.tick();
        this.scene.place();
        if (level().isClientSide) {
            if (this.dead && !isDeadOrDying()) {
                this.dead = false;      // (his corpse got up again: ghidorahGetsUp)
                this.deathTime = 0;
            }
            this.storm.clientTick();
            walkClockTick();
            followGrowth();
            liveTick();
            flightTick(getY() - this.yo, Math.sqrt((getX() - this.xo) * (getX() - this.xo) + (getZ() - this.zo) * (getZ() - this.zo)),
                    -Mth.wrapDegrees(getYRot() - this.yRotO));
            EffectHooks.ghidorah.tick(this);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        sinkTick();
        this.bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        if (this.stormAt >= 0 && level.getGameTime() >= this.stormAt) {
            this.stormAt = -1L;
            storm(level);
        }
        tickVaporizing(level);
        if (this.tickCount % 2 == 0 || !this.beamLights.isEmpty() && !isFiringAny()) {
            lightBeams(level);
        }
        if (isDeadOrDying()) {
            return;
        }
        if (inScene()) {
            RivalScene scene = this.scene.scene();
            if (scene == null && getAction() != ACTION_NONE) {
                tickAction(level, getAction(), getActionTicks(), null);
            } else if (scene != null && scene.kind() == RivalSceneScript.Kind.ROUND_ONE && Config.ROUND_ONE_DESTRUCTION.get() && this.tickCount % 4 == 0) {
                smashBlocks(level, getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 ? getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize() : Vec3.ZERO);
            }
            regrowTick(level);
            this.storm.idle(level);
            return;
        }
        if (isTransformingToG() && !isNoAi() && this.tickCount % 10 == 0) {
            keepLoaded(level, position());
            if (this.gFlyBackFoe != null && this.gFlyBackFoe.isAlive()) {
                keepLoaded(level, this.gFlyBackFoe.position());
            }
        }
        if (this.gDescending) {
            gDescendTick(level);
            return;
        }
        if (!isTransformingToG() || getAction() == ACTION_G_FLY_BACK) {
            regrowTick(level);          // (turning into G-Ghidorah, it grows back in its own time: regrown)
        }
        if (this.beamCooldown > 0) {
            this.beamCooldown--;
        }
        if (this.liftCooldown > 0) {
            this.liftCooldown--;
        }
        if (this.grabCooldown > 0) {
            this.grabCooldown--;
        }
        if (this.biteCooldown > 0) {
            this.biteCooldown--;
        }
        if (this.stompCooldown > 0) {
            this.stompCooldown--;
        }
        if (this.whipCooldown > 0) {
            this.whipCooldown--;
        }
        if (this.pursueCooldown > 0) {
            this.pursueCooldown--;
        }
        if (this.retreatCooldown > 0) {
            this.retreatCooldown--;
        }
        if (this.closingInTicks > 0) {
            this.closingInTicks--;
        }
        if (this.tickCount % 20 == 0) {
            this.beatenRival = isNoAi() ? null : beatenRival(level);
        }
        if (this.beatenRival == null && !isNoAi() && this.lastTarget instanceof GodzillaMinusZeroEntity z && z.liesBeaten()
                && distanceTo(z) < BEATEN_RANGE) {
            this.beatenRival = z;       // (seen at once that he's down, before he's off after somebody else)
        }
        if (this.tickCount % 5 == 0 && !isFlying() && !isNoAi()) {
            // Godzilla Minus Zero near him: he comes before anything else (Rivals; with no AI, he goes for nothing)
            LivingEntity rival = Rivals.nearest(level, this);
            if (rival != null && getTarget() != rival) {
                setTarget(rival);
            }
        }
        throwTick(level);
        this.storm.idle(level);
        if (this.mauling != null) {
            setTarget(null);        // (at Minus Zero where he lies: nobody else till he's had his fill of him)
        } else if (this.conquering && !isNoAi() && !isToMaul()) {
            conquestTick(level);
        } else if (getTarget() == null && this.tickCount % 40 == 0) {
            lookForStructures(level);
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !isValidTarget(target))) {
            setTarget(null);
            target = null;
        }
        if (target == null && !isBusy() && this.tickCount % 100 == 0 && getHealth() < getMaxHealth()) {
            heal((float) (getMaxHealth() * Config.CALM_REGEN_PERCENT.get() / 100.0));     // (as Godzilla does)
        }
        if (target instanceof GodzillaEntity godzilla && !godzilla.getUUID().equals(this.greeted)) {
            greet(godzilla);
        }
        if (target != null && !isBusy() && (this.greetingOwed || target != this.lastTarget
                && !(target instanceof AbstractVillager && this.lastTarget instanceof AbstractVillager))) {     // (one roar for them all)
            this.greetingOwed = false;
            standardRoar();                 // (he lets what he's found to hunt know it)
        }
        if (target != null) {
            this.lastTarget = target;       // (lost from sight a moment and found again, it isn't new to him: no roar)
        }
        int action = getAction();
        if (action != ACTION_NONE) {
            tickAction(level, action, getActionTicks(), target);
        } else {
            if (this.raiding) {
                endRaid();          // (cut short up there, whatever by: down he comes)
            }
            if (this.tickCount % 5 == 0 && this.stompCooldown <= 0 && !isNoAi() && !isBusy() && !isFlying() && this.mauling == null
                    && this.curiousOf == null && !(target instanceof GodzillaEntity) && somethingByHisFeet(level)) {
                startStomp();
            }
            int interval = Config.ROAR_INTERVAL.get() * 20;
            if (target == null && this.mauling == null && !this.conquering) {
                prowl();
            }
            if (interval > 0 && this.mauling == null && this.closingInTicks <= 0 && --this.roarTimer <= 0) {
                this.roarTimer = interval;
                standardRoar();
            }
            if (this.walkTarget != null && target == null) {
                if (position().distanceToSqr(this.walkTarget.x, getY(), this.walkTarget.z) < 16.0 || tooNearTheFallen(this.walkTarget)) {
                    this.walkTarget = null;
                } else {
                    getMoveControl().setWantedPosition(this.walkTarget.x, this.walkTarget.y, this.walkTarget.z, 1.0);
                }
            }
        }
        if (!isFlying()) {
            // (held up dead by a wall he has no speed left, but goes through it all the same)
            if (this.tickCount % 4 == 0 && (this.horizontalCollision || getDeltaMovement().horizontalDistanceSqr() > 1.0E-4)) {
                smashBlocks(level);
            } else if (this.tickCount % 40 == 0 && !isNoAi() && onGround()) {
                smashBlocks(level, Vec3.ZERO);      // (standing on something built: it doesn't bear him)
            }
        }
        walkClockTick();
    }

    private void tickAction(ServerLevel level, int action, int t, @Nullable LivingEntity target) {
        t = (int) attackClock(action, t);
        this.actionFrom = this.actionTickedTo;
        this.actionTo = t;
        this.actionTickedTo = t;
        if (KingGhidorahStormScript.is(action)) {
            this.storm.tick(level, action, t);
            return;
        }
        switch (action) {
            case ACTION_ROAR -> {
                if (reached(ROAR_SOUND_AT)) {
                    roar(level);
                }
                if (t >= ROAR_TICKS) {
                    endAction();
                }
            }
            case ACTION_ROAR_2 -> {
                // (turned to whoever he's roaring at as it starts; then held still, his feet planted, through it)
                if (t <= 3 && target != null) {
                    faceTowards(target.position());
                }
                if (reached(ROAR_2_SOUND_AT)) {
                    roar(level);
                }
                if (t >= ROAR_2_TICKS || isFlying()) {
                    endAction();
                }
            }
            case ACTION_BITE, ACTION_BITE + 1, ACTION_BITE + 2 -> {
                if (reached(BITE_SNAP_AT - 5)) {
                    Vec3 jaws = locator(Head.values()[action - ACTION_BITE].biteMouth);
                    sound(level, jaws, ModSounds.KING_GHIDORAH_BITE.get(), 10.0F, 1.0F);
                }
                if (reached(BITE_SNAP_AT)) {
                    bite(level, Head.values()[action - ACTION_BITE]);
                }
                if (t >= BITE_TICKS) {
                    endAction();
                }
            }
            case ACTION_STOMP -> {
                if (reached(STOMP_HIT_AT)) {
                    stomp(level);
                }
                if (t >= STOMP_TICKS) {
                    endAction();
                }
            }
            case ACTION_WHIP -> {
                if (reached(WHIP_HIT_AT - 6)) {
                    level.playSound(null, getX(), getY() + 10.0, getZ(), ModSounds.GODZILLA_TAIL_WHIP.get(), SoundSource.HOSTILE, 12.0F, 0.8F);
                }
                whipping(level);
                if (t >= WHIP_TICKS) {
                    endAction();
                }
            }
            case ACTION_BEAM, ACTION_LIFT -> {
                if (this.raiding) {
                    flightTick(level, action, null);        // (flying over the village as he fires down on it)
                    if (getAction() != action) {
                        return;
                    }
                }
                beamTick(level, action, t, this.raiding ? null : target);
                if (t >= beamTicks(action)) {
                    this.lifted = null;
                    if (this.raiding) {
                        passDone(level);
                    } else {
                        endAction();
                    }
                }
            }
            case ACTION_ENTRANCE -> entranceTick(level, t);
            case ACTION_KNOCKED -> {
                KnockedBack back = this.knocked;
                if (back != null && back.by().isAlive()) {
                    faceTowards(back.by().position());
                }
                if (back != null && back.sliding()) {
                    smashBlocks(level, back.away());
                }
                if (back == null || !back.tick(level)) {
                    this.knocked = null;
                    endAction();
                }
            }
            case ACTION_MAUL, ACTION_MAUL + 1, ACTION_MAUL + 2 -> {
                Vec3 jaws = locator(MAUL_JAWS[action - ACTION_MAUL]);
                if (reached(MAUL_SNAP_AT - 5)) {
                    sound(level, jaws, ModSounds.KING_GHIDORAH_BITE.get(), 10.0F, 1.0F);
                }
                if (reached(MAUL_SNAP_AT) && this.mauling != null) {
                    this.mauling.mauled(level, jaws);
                }
                if (t >= MAUL_TICKS) {
                    endAction();
                }
            }
            case ACTION_GRAB, ACTION_RETREAT, ACTION_PURSUE, ACTION_VISIT, ACTION_HOVER, ACTION_CONQUER, ACTION_G_FLY_BACK, ACTION_RAID ->
                    flightTick(level, action, target);
            case ACTION_G_TRANSFORM -> gTransformTick(level, t);
            default -> {
                if (!tickOwnAction(level, action, t, target)) {
                    endAction();
                }
            }
        }
    }

    /** (G-Ghidorah's bites, stomps and whips go at a pace of their own) How far into {@code action}'s own ticks he is, {@code t} after it began. */
    protected double attackClock(int action, double t) {
        return t;
    }

    /** How far into its clip {@code action} is drawn (ticks), {@code t} after it began. */
    protected double clipTicks(int action, double t) {
        return attackClock(action, t);
    }

    /** How fast he turns to face something (degrees a tick). */
    protected float turnRate() {
        return 6.0F;
    }

    /** How fast he flies (blocks a tick; G-Ghidorah's: the config's share of it). */
    protected double flySpeed() {
        return FLY_SPEED;
    }

    /** Where his beams are aimed (world), set. */
    protected void setAimPoint(Vec3 aim) {
        this.entityData.set(DATA_AIM, aim.toVector3f());
    }

    /** Loaded part way through an action: it goes on from {@code ticks} in (what of it was had isn't had again). */
    protected void restartAction(int action, int ticks) {
        this.entityData.set(DATA_ACTION_START, (int) level().getGameTime() - ticks);
        this.actionTickedTo = ticks;
        this.entityData.set(DATA_ACTION, action);
    }

    /** (G-Ghidorah) A tick of an action of his own, not King Ghidorah's: false if it isn't one. */
    protected boolean tickOwnAction(ServerLevel level, int action, int t, @Nullable LivingEntity target) {
        return false;
    }

    /** (G-Ghidorah) His triple atomic breath at {@code target}, if it's ready and he can: whether he started it. */
    protected boolean tryAtomicBreath(LivingEntity target) {
        return false;
    }

    /** His boss bar (G-Ghidorah's has his own name). */
    protected ServerBossEvent bossBar() {
        return this.bossEvent;
    }

    // ------------------------------------------------------------------ his fight with Minus Zero: thrown back, and mauling him

    @Nullable
    private KnockedBack knocked;
    /** Ticks he still just strides at Minus Zero, one of them just knocked back by the other (no beams, no flying at him). */
    private int closingInTicks;
    /** Minus Zero, brought down, whom he's going to bite (or biting): MaulGoal. */
    @Nullable
    private GodzillaMinusZeroEntity mauling;
    /** Minus Zero lying beaten near him: with him out of it, he looks round for whoever else there is. */
    @Nullable
    private GodzillaMinusZeroEntity beatenRival;
    /** Ticks till he strides off somewhere else, looking for them. */
    private int prowlIn = 40;

    /** Every third blow of {@code by}'s (Rivals): driven back 40 blocks, whatever he was doing cut short. False: not now. */
    boolean knockBack(LivingEntity by) {
        if (!(level() instanceof ServerLevel level) || !canBeKnockedBack()) {
            return false;
        }
        if (this.lifted instanceof GodzillaEntity held) {
            held.hurlDown();        // (his beams cut off: what they held falls)
        }
        this.lifted = null;
        setCurious(null);
        getNavigation().stop();
        this.knocked = new KnockedBack(this, by, KnockedBack.Kind.STAGGERED);
        this.knocked.begin(level);
        GodzillaEntity.hush(level, position(), ModSounds.KING_GHIDORAH_HURT.get());      // (the blow's own: this is what's heard of him)
        sound(level, position().add(0.0, 40.0, 0.0), ModSounds.KING_GHIDORAH_KNOCKBACK_HURT.get(), 18.0F, 1.0F);
        closeIn(KnockedBack.TICKS + KnockedBack.CLOSING_IN);
        startAction(ACTION_KNOCKED);
        return true;
    }

    /** Whether a blow can drive him back now: on his feet, and nothing he's at that has to run its course. */
    protected boolean canBeKnockedBack() {
        int action = getAction();
        return isAlive() && !isFlying() && !inEntrance() && !isTransformingToG() && !this.gDescending && !isCarrying()
                && (action < ACTION_G_TRANSFORM || action == ACTION_CONQUER) && action != ACTION_KNOCKED;
    }

    /** For this long he does nothing but walk at Minus Zero. */
    void closeIn(int ticks) {
        this.closingInTicks = Math.max(this.closingInTicks, ticks);
    }

    /** Whether he's staggering, driven back by Minus Zero. */
    public boolean isKnockedBack() {
        return getAction() == ACTION_KNOCKED;
    }

    /** Whether he's at Minus Zero where he lies (going over to him, or biting him). */
    public boolean isMauling() {
        return this.mauling != null;
    }

    /** Whether Minus Zero lies there waiting to be bitten: that comes before a village, or anyone else. */
    private boolean isToMaul() {
        return this.beatenRival != null && this.beatenRival.awaitsMauling() && maulsTheFallen();
    }

    /** Whether he goes for Minus Zero as he lies there (G-Ghidorah doesn't). */
    protected boolean maulsTheFallen() {
        return true;
    }

    /** Minus Zero lying beaten (to get up again) within {@link #BEATEN_RANGE} of him, or null. */
    @Nullable
    private GodzillaMinusZeroEntity beatenRival(ServerLevel level) {
        GodzillaMinusZeroEntity best = null;
        for (GodzillaMinusZeroEntity z : level.getEntitiesOfClass(GodzillaMinusZeroEntity.class,
                getBoundingBox().inflate(BEATEN_RANGE), GodzillaMinusZeroEntity::liesBeaten)) {
            if (best == null || z.distanceToSqr(this) < best.distanceToSqr(this)) {
                best = z;
            }
        }
        return best;
    }

    private static final double BEATEN_RANGE = 200.0;
    /** His fill of Minus Zero had, he keeps this many blocks clear between the two of them till Minus Zero's up again. */
    public static final double KEEP_OFF = 30.0;
    /** How much further off again he goes, once he's too near; and how far off, at most, he strides about, looking for others. */
    private static final double KEEP_OFF_MARGIN = 6.0;
    private static final double PROWL_RANGE = 65.0;
    /** Minus Zero as he lies: so far behind and ahead of his middle his tail and head come, and so far out his sides. */
    private static final double LIES_BEHIND = 50.0;
    private static final double LIES_AHEAD = 38.0;
    private static final double LIES_HALF_WIDTH = 8.0;

    /** Minus Zero lying there, bitten and done with, to be given a wide berth; or null. */
    @Nullable
    private GodzillaMinusZeroEntity leftLying() {
        GodzillaMinusZeroEntity z = this.beatenRival;
        return z != null && !z.isRemoved() && z.liesBeaten() && maulsTheFallen() && !z.awaitsMauling() ? z : null;
    }

    /** The clear ground between Minus Zero, lying there from tail to head, and something this wide at {@code at}. */
    private static double clearOf(GodzillaMinusZeroEntity z, Vec3 at, double halfWidth) {
        return at.subtract(nearestOf(z, at)).horizontalDistance() - LIES_HALF_WIDTH - halfWidth;
    }

    /** The point down the middle of him, tail to head, nearest {@code at}. */
    private static Vec3 nearestOf(GodzillaMinusZeroEntity z, Vec3 at) {
        Vec3 along = Vec3.directionFromRotation(0.0F, z.yBodyRot);
        Vec3 off = at.subtract(z.position());
        return z.position().add(along.scale(Mth.clamp(off.x * along.x + off.z * along.z, -LIES_BEHIND, LIES_AHEAD)));
    }

    /** The clear ground between him and Minus Zero lying there. (The game tests ask too.) */
    public double clearOf(GodzillaMinusZeroEntity z) {
        return clearOf(z, position(), getBbWidth() * 0.5);
    }

    /** Whether stepping towards {@code to} would bring him too near Minus Zero, left lying: he stays where he is instead. */
    private boolean tooNearTheFallen(Vec3 to) {
        GodzillaMinusZeroEntity z = leftLying();
        if (z == null) {
            return false;
        }
        Vec3 step = to.subtract(position()).multiply(1.0, 0.0, 1.0);
        Vec3 next = position().add(step.normalize().scale(Math.min(4.0, step.length())));
        return clearOf(z, next, getBbWidth() * 0.5) < KEEP_OFF + 1.0 && clearOf(z, next, 0.0) < clearOf(z, position(), 0.0);
    }

    /**
     * His fill of Minus Zero had, he turns his back on him and strides off till there's {@link #KEEP_OFF} blocks and more
     * between them; and again, whatever he's after, should he ever come nearer while he lies there. (Something in his way
     * that he can't break: he tries off to one side, and then the other.)
     */
    static class KeepOffGoal extends Goal {
        private static final int STUCK = 60;
        private static final float[] ASIDE = {0.0F, 60.0F, -60.0F, 110.0F, -110.0F};

        private final KingGhidorahEntity g;
        private int way;
        private int stuck;
        private double furthest;

        KeepOffGoal(KingGhidorahEntity g) {
            this.g = g;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean freeTo() {
            return !this.g.isFlying() && !this.g.isTransformingToG() && !this.g.gDescending && !this.g.inEntrance();
        }

        @Override
        public boolean canUse() {
            GodzillaMinusZeroEntity z = this.g.leftLying();
            return z != null && freeTo() && !this.g.isBusy() && this.g.clearOf(z) < KEEP_OFF;
        }

        @Override
        public boolean canContinueToUse() {
            GodzillaMinusZeroEntity z = this.g.leftLying();
            return z != null && freeTo() && this.g.clearOf(z) < KEEP_OFF + KEEP_OFF_MARGIN;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.g.walkTarget = null;
            this.g.getNavigation().stop();
            this.way = 0;
            this.stuck = 0;
            this.furthest = -Double.MAX_VALUE;
        }

        @Override
        public void stop() {
            this.g.getMoveControl().setWantedPosition(this.g.getX(), this.g.getY(), this.g.getZ(), 0.0);
        }

        @Override
        public void tick() {
            KingGhidorahEntity g = this.g;
            GodzillaMinusZeroEntity z = g.leftLying();
            if (z == null || g.isBusy()) {
                return;
            }
            double clear = g.clearOf(z);
            if (clear > this.furthest + 0.5) {
                this.furthest = clear;
                this.stuck = 0;
            } else if (++this.stuck > STUCK) {
                this.stuck = 0;
                this.way = (this.way + 1) % ASIDE.length;
            }
            Vec3 away = g.position().subtract(nearestOf(z, g.position())).multiply(1.0, 0.0, 1.0);
            if (away.lengthSqr() < 1.0) {
                away = Vec3.directionFromRotation(0.0F, z.yBodyRot + 90.0F);
            }
            Vec3 to = g.position().add(away.normalize().yRot(ASIDE[this.way] * Mth.DEG_TO_RAD).scale(24.0));
            g.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.0);
        }
    }

    /** Minus Zero down and done with, and nobody else in his sight: he strides about, looking for them. */
    private void prowl() {
        GodzillaMinusZeroEntity z = this.beatenRival;
        if (z == null || !z.liesBeaten() || z.awaitsMauling() && maulsTheFallen() || isFlying()) {
            return;
        }
        if (this.walkTarget == null && --this.prowlIn <= 0) {
            this.prowlIn = 60 + this.random.nextInt(60);        // (a while standing, looking about him, between)
            // (round on his own side of Minus Zero, never over him, and never nearer him than he's to keep)
            Vec3 nearest = nearestOf(z, position());
            Vec3 out = position().subtract(nearest).multiply(1.0, 0.0, 1.0);
            double r = LIES_HALF_WIDTH + getBbWidth() * 0.5 + KEEP_OFF + KEEP_OFF_MARGIN
                    + this.random.nextDouble() * (PROWL_RANGE - KEEP_OFF - KEEP_OFF_MARGIN);
            Vec3 to = nearest.add(out.normalize().yRot((this.random.nextFloat() - 0.5F) * 1.4F).scale(r));
            if (out.lengthSqr() > 1.0 && (!maulsTheFallen() || clearOf(z, to, getBbWidth() * 0.5) >= KEEP_OFF + 2.0)) {
                this.walkTarget = new Vec3(to.x, getY(), to.z);
            }
        }
    }

    /**
     * Minus Zero brought down, and to get up again: he strides over to him, plants himself at his flank by his neck, and
     * bites him MAUL_BITES times, one head after another; Minus Zero squirms at each, and is scarred by it
     * (GodzillaMinusZeroEntity.mauled). Then he leaves him lying. (Held up on his way to one flank he tries the other, and
     * then bites from where he's got to if he can reach.)
     */
    static class MaulGoal extends Goal {
        /** How far ahead of Minus Zero's middle his neck lies, and how far off it he plants himself (his jaws' reach). */
        private static final double NECK = 23.0;
        private static final double STAND = 41.0;
        private static final int GIVE_UP = 900;
        private static final int STUCK = 100;
        private static final int PAUSE = 7;
        /** Turning to him no longer than this between bites. */
        private static final int TURN = 50;
        /** Near enough to his neck to bite it from where he's got to. */
        private static final double REACH = STAND + 14.0;

        private final KingGhidorahEntity g;
        private int bitten;
        private int pause;
        private int turning;
        private boolean otherFlank;
        private boolean planted;
        private int ticks;
        private int stuck;
        private double nearest;
        private double side;

        MaulGoal(KingGhidorahEntity g) {
            this.g = g;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            GodzillaMinusZeroEntity z = this.g.beatenRival;
            return z != null && z.awaitsMauling() && this.g.maulsTheFallen() && !this.g.isFlying() && !this.g.isBusy()
                    && !this.g.inEntrance() && !this.g.gDescending;
        }

        @Override
        public boolean canContinueToUse() {
            GodzillaMinusZeroEntity z = this.g.mauling;
            return z != null && z.awaitsMauling() && !z.isRemoved() && !this.g.isFlying() && !this.g.isTransformingToG()
                    && !this.g.gDescending && this.g.distanceTo(z) < BEATEN_RANGE * 1.5;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.g.mauling = this.g.beatenRival;
            this.g.walkTarget = null;
            this.g.setTarget(null);
            this.g.setCurious(null);
            this.g.getNavigation().stop();
            this.bitten = 0;
            this.pause = 0;
            this.turning = 0;
            this.otherFlank = false;
            this.planted = false;
            this.ticks = 0;
            this.stuck = 0;
            this.nearest = Double.MAX_VALUE;
            this.side = 0.0;
        }

        @Override
        public void stop() {
            this.g.mauling = null;
            this.g.prowlIn = 40;
        }

        @Override
        public void tick() {
            KingGhidorahEntity g = this.g;
            GodzillaMinusZeroEntity z = g.mauling;
            if (z == null) {
                return;
            }
            Vec3 along = Vec3.directionFromRotation(0.0F, z.yBodyRot);
            Vec3 neck = z.position().add(along.scale(NECK));
            if (g.isBusy()) {
                hold(neck);
                return;
            }
            if (this.bitten >= MAUL_BITES || ++this.ticks > GIVE_UP) {
                z.doneMauling();
                return;
            }
            Vec3 across = new Vec3(-along.z, 0.0, along.x);
            if (this.side == 0.0) {
                this.side = g.position().subtract(neck).dot(across) >= 0.0 ? 1.0 : -1.0;     // (whichever flank's nearer)
            }
            Vec3 spot = neck.add(across.scale(this.side * STAND));
            double far = spot.subtract(g.position()).horizontalDistance();
            if (!this.planted && far > 3.0) {
                if (far < this.nearest - 0.5) {
                    this.nearest = far;
                    this.stuck = 0;
                } else if (++this.stuck > STUCK) {
                    // (something in his way that he can't break)
                    if (neck.subtract(g.position()).horizontalDistance() < REACH) {
                        this.planted = true;
                    } else if (!this.otherFlank) {
                        this.otherFlank = true;
                        this.side = -this.side;
                        this.nearest = Double.MAX_VALUE;
                        this.stuck = 0;
                    } else {
                        z.doneMauling();
                    }
                    return;
                }
                g.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 1.0);
                return;
            }
            this.planted = true;
            hold(neck);
            Vec3 local = g.localOf(neck);
            boolean facing = local.z > 0.0 && Math.abs(Math.atan2(local.x, local.z)) < Math.toRadians(5.0);
            if (z.getPhase() != GodzillaEntity.Phase.DEAD || !facing && ++this.turning < TURN) {
                return;     // (he's still going down; or turning to him)
            }
            if (--this.pause > 0) {
                return;
            }
            this.pause = PAUSE;
            Head[] order = {Head.MIDDLE, Head.RIGHT, Head.LEFT};
            for (int i = 0; i < order.length; i++) {
                Head head = order[(this.bitten + i) % order.length];
                if (!g.isSevered(head)) {
                    this.bitten++;
                    this.turning = 0;
                    g.startAction(ACTION_MAUL + head.ordinal());
                    return;
                }
            }
            z.doneMauling();        // (not a head left to bite with)
        }

        private void hold(Vec3 neck) {
            this.g.getNavigation().stop();
            this.g.getMoveControl().setWantedPosition(this.g.getX(), this.g.getY(), this.g.getZ(), 0.0);
            this.g.faceTowards(neck);
        }
    }

    // ------------------------------------------------------------------ his transformation into G-Ghidorah (0.2.0)

    /** Whether he's started turning into G-Ghidorah (it happens once: saved with him). */
    private boolean gTransformStarted;
    /** Struck down to his threshold in the air: coming down first, the transformation once he's landed. */
    private boolean gDescending;
    private int gDescendTicks;
    /** The way he faces through his transformation (he doesn't turn: G-Ghidorah faces the same way). */
    private float gTransformYaw;

    /** Whether he can still turn into G-Ghidorah (the config allowing; not already; G-Ghidorah himself never). */
    protected boolean canTransformToG() {
        return Config.G_ENABLED.get() && Config.G_TRANSFORMATION.get() && !this.gTransformStarted && !inEntrance() && !isShape();
    }

    /** Whether he's turning into G-Ghidorah (or flying back, or coming down, to). */
    public boolean isTransformingToG() {
        return getAction() == ACTION_G_TRANSFORM || isFlyingBackToTransform() || this.gDescending;
    }

    /** Whether he's flying back from whoever he's fighting, to turn into G-Ghidorah there. */
    public boolean isFlyingBackToTransform() {
        return getAction() == ACTION_G_FLY_BACK && !this.flyBackOnly;
    }

    /** (Server) ...or he's only flying to his place in a scene ({@link #flyOff}), and nothing's to come of it once he's down. */
    private boolean flyBackOnly;

    /** Whoever he's flying back from (Godzilla Minus Zero, or whoever struck him), from where, which way and how far. */
    @Nullable
    private LivingEntity gFlyBackFoe;
    private Vec3 gFlyBackFrom = Vec3.ZERO;
    private Vec3 gFlyBackAlong = Vec3.ZERO;
    private double gFlyBackFor;
    /** How high he flies, back from him (blocks above the ground), and how fast (a share of his own speed). */
    private static final double FLY_BACK_ALTITUDE = 26.0;
    private static final double FLY_BACK_PACE = 0.7;
    /** He comes down no further than this from Minus Zero: they put each other first within 240 blocks by then (Rivals). */
    private static final double FLY_BACK_FURTHEST = 195.0;
    /** With no room to fly back further than this, he doesn't: he transforms where he is. */
    private static final double FLY_BACK_LEAST = 12.0;

    /**
     * Whether he flies back first, before he transforms, and if so from whom, which way and how far
     * (gGhidorahTransformDistance: 110 blocks): Godzilla Minus Zero near him, or his target, or whoever struck him.
     */
    private boolean plansToFlyBack(ServerLevel level, @Nullable Entity struckBy) {
        double distance = Config.G_FLY_BACK_DISTANCE.get();
        if (distance <= 0.0 || isNoAi()) {
            return false;
        }
        LivingEntity foe = Rivals.nearest(level, this);
        if (foe == null) {
            foe = struckBy instanceof LivingEntity e && e.isAlive() ? e : getTarget();
        }
        Vec3 away = foe == null ? Vec3.ZERO : position().subtract(foe.position()).multiply(1.0, 0.0, 1.0);
        double off = away.length();
        this.gFlyBackFoe = foe;
        this.gFlyBackFrom = position();
        this.gFlyBackAlong = off > 1.0 ? away.scale(1.0 / off) : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
        this.gFlyBackFor = Math.min(distance, Math.max(0.0, FLY_BACK_FURTHEST - off));
        return this.gFlyBackFor >= FLY_BACK_LEAST;
    }

    /** How far through his transformation he is, as its animation's seconds (0 to 20), to the fraction of a tick. */
    public float gTransformSeconds(float partialTick) {
        if (getAction() != ACTION_G_TRANSFORM) {
            return 0.0F;
        }
        return (float) Mth.clamp(getActionTicks(partialTick) / Math.max(1, Config.G_TRANSFORM_TICKS.get()) * G_TRANSFORM_SECONDS,
                0.0, G_TRANSFORM_SECONDS);
    }

    /** The transformation's animation's length (seconds: tools/make_g_ghidorah.py TRANSFORM_LEN). */
    public static final float G_TRANSFORM_SECONDS = 20.0F;
    /** Its moments (animation seconds): his plates erupting, his three faces changing (middle, left, right), his roar. */
    private static final float[] G_PLATE_SURGES = {9.0F, 9.23F, 9.46F, 9.69F, 9.77F, 9.92F, 10.0F, 10.15F, 10.39F, 10.62F, 10.76F, 11.04F};
    private static final float[] G_FACES = {15.0F, 15.2F, 15.4F};
    private static final float G_FINAL_ROAR = 17.2F;

    /** Server side: his transformation begins, nobody having struck him ({@link #startGTransform(Entity)}). */
    public void startGTransform() {
        startGTransform(null);
    }

    /**
     * Server side: his transformation begins: first he flies back from whoever he's fighting (Godzilla roaring after
     * him, and waiting for him there: {@link GodzillaEntity#roarAfter}), and there he transforms. With nobody to fly
     * back from, or his AI off, he transforms where he is (on the ground: in the air, he comes down first).
     */
    public void startGTransform(@Nullable Entity struckBy) {
        if (!(level() instanceof ServerLevel level) || !canTransformToG()) {
            return;
        }
        this.gTransformStarted = true;
        for (Entity held : getPassengers()) {
            if (held instanceof GodzillaEntity godzilla) {
                godzilla.hurlDown();
            }
        }
        ejectPassengers();
        if (this.lifted instanceof GodzillaEntity held) {
            held.hurlDown();        // (his beams cut off: what they held falls)
        }
        this.lifted = null;
        this.prey = null;
        this.mauling = null;
        this.knocked = null;
        setCurious(null);
        endAction();
        if (plansToFlyBack(level, struckBy)) {
            sound(level, position().add(0.0, 40.0, 0.0), ModSounds.KING_GHIDORAH_HURT.get(), 16.0F, 0.7F);
            this.flyBackOnly = false;
            beginFlight(ACTION_G_FLY_BACK);
            keepLoaded(level, position());
            keepLoaded(level, position().add(this.gFlyBackAlong.scale(this.gFlyBackFor)));
            if (this.gFlyBackFoe instanceof GodzillaEntity godzilla) {
                godzilla.roarAfter(this);
            }
            return;
        }
        if (isFlying()) {
            setFlying(false);
            this.gDescending = true;
            this.gDescendTicks = 0;
            return;
        }
        beginGTransform(level);
    }

    /** Chunks kept running round him and Minus Zero as he transforms, and as they clash, however far from anyone watching. */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> CLASH_TICKET =
            net.minecraft.server.level.TicketType.create("godzillaminusone_clash",
                    Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 60);

    public static void keepLoaded(ServerLevel level, Vec3 at) {
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(BlockPos.containing(at));
        level.getChunkSource().addRegionTicket(CLASH_TICKET, chunk, 4, chunk);
    }

    private void beginGTransform(ServerLevel level) {
        this.gDescending = false;
        this.gTransformYaw = this.yBodyRot;
        getNavigation().stop();
        startAction(ACTION_G_TRANSFORM);
        sound(level, position().add(0.0, 40.0, 0.0), ModSounds.KING_GHIDORAH_TRANSFORM_G.get(), 24.0F, 1.0F);
        if (Config.G_SHAKE.get()) {
            ModNetwork.shake(level, position(), 220.0, 1.0F, 2.0F);
        }
    }

    /** Coming down to transform: straight down, no AI, until his feet are on the ground (or he's been at it a while). */
    private void gDescendTick(ServerLevel level) {
        getNavigation().stop();
        Vec3 v = getDeltaMovement();
        setDeltaMovement(0.0, Math.max(-1.6, Math.min(v.y, -0.4)), 0.0);
        if (onGround() || ++this.gDescendTicks > 400) {
            setDeltaMovement(0.0, 0.0, 0.0);
            beginGTransform(level);
        }
    }

    /**
     * His transformation, tick by tick (gGhidorahTransformationDurationTicks; the animation's 20 s over it): he stays
     * where he is, nothing hurts him; his pain, his plates erupting, his faces changing (their sounds, sparks and
     * shaking), his roar; and at its end G-Ghidorah stands where he stood, in his pose, and he's gone (no loot).
     */
    private void gTransformTick(ServerLevel level, int t) {
        getNavigation().stop();
        setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
        setYRot(this.gTransformYaw);        // (held facing the way he faced as it began)
        this.yBodyRot = this.gTransformYaw;
        this.yHeadRot = this.gTransformYaw;
        int length = Math.max(1, Config.G_TRANSFORM_TICKS.get());
        float from = (t - 1) * G_TRANSFORM_SECONDS / length;
        float to = t * G_TRANSFORM_SECONDS / length;
        Vec3 chest = locator(new Vec3(0.0, 52.0, 6.0).scale(UNIT));
        boolean fx = Config.G_PARTICLES.get();
        regrowEffects(level, t, to);
        if (t % 12 == 0 && to < 7.0F) {
            if (Config.G_SHAKE.get()) {
                ModNetwork.shake(level, chest, 160.0, 0.6F, 0.8F);
            }
        }
        if (fx && t % 2 == 0) {
            // sparks of atomic light round him, brighter as his plates come through
            float k = Mth.clamp((to - 6.0F) / 6.0F, 0.15F, 1.0F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y + 4.0, chest.z, (int) (6 * k) + 1, 6.0, 6.0, 8.0, 0.2);
            if (to > 9.0F) {
                level.sendParticles(ParticleTypes.GLOW, chest.x, chest.y + 10.0, chest.z, (int) (4 * k), 5.0, 5.0, 9.0, 0.05);
            }
        }
        for (float at : G_PLATE_SURGES) {
            if (from < at && at <= to) {
                sound(level, chest.add(0.0, 8.0, 0.0), ModSounds.MINUS_ZERO_DORSAL_FIN_PUNCH_UP.get(), 10.0F, 0.7F + this.random.nextFloat() * 0.2F);
                if (Config.G_SHAKE.get()) {
                    ModNetwork.shake(level, chest, 160.0, 0.5F, 0.4F);
                }
            }
        }
        for (int k = 0; k < G_FACES.length; k++) {
            float at = G_FACES[k];
            if (from < at && at <= to) {
                Vec3 head = locator(Head.values()[k == 0 ? 0 : k == 1 ? 2 : 1].beamMouth);
                if (k == 0) {
                    sound(level, chest.add(0.0, 30.0, 0.0), ModSounds.G_GHIDORAH_HEADS_TRANSFORM.get(), 20.0F, 1.0F);   // (all three)
                }
                if (fx) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, head.x, head.y, head.z, 30, 2.5, 2.5, 2.5, 0.3);
                }
            }
        }
        if (from < G_FINAL_ROAR && G_FINAL_ROAR <= to) {
            sound(level, chest.add(0.0, 30.0, 0.0), ModSounds.G_GHIDORAH_ROAR.get(), 24.0F, 1.0F);
            if (Config.G_SHAKE.get()) {
                ModNetwork.shake(level, chest, 320.0, 1.6F, 2.5F);
            }
        }
        if (t >= length) {
            completeGTransform(level);
        }
    }

    /** The transformation done: G-Ghidorah where he stood, as he stood, facing as he faced; he's gone (no loot, no XP). */
    private void completeGTransform(ServerLevel level) {
        GGhidorahEntity g = com.npjt25.godzillaminusone.registry.ModEntities.G_GHIDORAH.get().create(level);
        if (g == null) {
            endAction();
            return;
        }
        g.moveTo(getX(), getY(), getZ(), getYRot(), getXRot());
        g.setYBodyRot(this.yBodyRot);
        g.setYHeadRot(this.yHeadRot);
        g.yBodyRotO = this.yBodyRot;
        g.yRotO = getYRot();
        if (hasCustomName()) {
            g.setCustomName(getCustomName());
            g.setCustomNameVisible(isCustomNameVisible());
        }
        g.setWalkFloorY(this.walkFloorOverride);
        g.setNoAi(isNoAi());
        LivingEntity target = this.gFlyBackFoe != null && this.gFlyBackFoe.isAlive() ? this.gFlyBackFoe : getTarget();
        level.addFreshEntity(g);
        g.fromTransformation(target);
        if (this.storm.isStormy()) {
            // (his storm's his still, whatever he's turned into)
            g.stormScript().makeStormy(false);
            com.npjt25.godzillaminusone.storm.KingGhidorahStormController.get(level).handOver(getUUID(), g.getUUID());
        }
        this.bossEvent.removeAllPlayers();
        discard();
    }

    /** For the game tests: whether he's started turning into G-Ghidorah. */
    public boolean gTransformStarted() {
        return this.gTransformStarted;
    }

    /**
     * Whether his action has got to tick {@code at} this tick: each of its moments (a bite's snap, a footfall, a head
     * firing) happens once, when it's reached, even if he missed that very tick (his chunk loading, the server behind).
     */
    protected boolean reached(int at) {
        return this.actionFrom < at && at <= this.actionTo;
    }

    private boolean reachedAny(int[] ticks) {
        for (int at : ticks) {
            if (reached(at)) {
                return true;
            }
        }
        return false;
    }

    protected void startAction(int action) {
        this.actionTickedTo = -1;
        this.entityData.set(DATA_ACTION_START, (int) level().getGameTime());
        this.entityData.set(DATA_ACTION, action);
        if (action == ACTION_ROAR || action == ACTION_ROAR_2) {
            this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
        }
    }

    /**
     * One of his standard roars (the AI's own: on a new target, and now and then): Roar 1 and Roar 2 by turns, whoever
     * it's at (his own sequence, saved with him: a new King Ghidorah's first is Roar 1). Roar 2 is a grounded roar: in
     * the air he roars Roar 1, and Roar 2 is still the next one on the ground. (His scripted roars, as he rises and so
     * on, are his own and don't count.)
     */
    public void standardRoar() {
        if (this.roar2Next && !isFlying()) {
            this.roar2Next = false;
            startAction(ACTION_ROAR_2);
        } else {
            // (Roar 1, on the ground or in the air: Roar 2 next; or in the air with Roar 2 due: it stays due)
            this.roar2Next = true;
            startAction(ACTION_ROAR);
        }
    }

    /** Whether his next standard roar is Roar 2 (for the game tests). */
    public boolean nextRoarIsRoar2() {
        return this.roar2Next;
    }

    protected void endAction() {
        this.entityData.set(DATA_ACTION, ACTION_NONE);
    }

    // ------------------------------------------------------------------ his entrance

    /** Whether, spawned, he rises out of the ground (G-Ghidorah doesn't: he's there, finished). */
    protected boolean risesFromTheGround() {
        return true;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        // spawned (his egg, /summon, a spawner): he rises out of the ground, once (not when he's loaded again)
        this.wantsEntrance = risesFromTheGround();
        if (this.wantsEntrance && KingGhidorahStormScript.entersByStorm(level.getLevel())) {
            this.storm.holdBack();
        }
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    /** Rise out of the ground now (his spawn does this; the harness and game tests call it). */
    public void startEntrance() {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        this.entityData.set(DATA_STORM_PLAN, new CompoundTag());
        this.wantsEntrance = false;
        settleOnGround(level);
        this.entranceYaw = getYRot();
        this.entranceDone = true;
        getNavigation().stop();
        startAction(ACTION_ENTRANCE);
    }

    /** On solid ground: down onto it if he was put in the air, up out of it if he was put inside it. */
    private void settleOnGround(ServerLevel level) {
        BlockPos.MutableBlockPos p = BlockPos.containing(getX(), getY(), getZ()).mutable();
        int moved = 0;
        while (moved < 16 && !level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
            p.move(0, 1, 0);
            moved++;
        }
        if (moved == 0) {
            while (moved < 96 && p.getY() > level.getMinBuildHeight()
                    && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) {
                p.move(0, -1, 0);
                moved++;
            }
        }
        if (moved > 0) {
            setPos(getX(), p.getY(), getZ());
        }
    }

    /** His entrance's ticks: the earth cracking open (client.GhidorahEffects' bursts with them), his heaves out of it. */
    private static final int[] ENTRANCE_CRACKS = {18, 36, 52, 62, 112, 124, 160, 179, 197};
    private static final int[] ENTRANCE_HEAVES = {174, 193, 212};

    /** The sounds of his entrance, from the server so everyone in earshot hears them (the effects are the client's). */
    private void entranceTick(ServerLevel level, int t) {
        Vec3 at = position();
        if (reached(0) || reached(110)) {
            sound(level, at, ModSounds.KING_GHIDORAH_RUMBLE.get(), 14.0F, 0.85F);
        }
        if (reachedAny(ENTRANCE_CRACKS)) {
            sound(level, at, ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), t >= 160 ? 14.0F : 9.0F, 0.75F + this.random.nextFloat() * 0.25F);
        }
        if (reached(ENTRANCE_HOLE_AT)) {
            // as he starts hauling himself up and out, the earth gives way round him: the hole he comes out of
            dig(level, ENTRANCE_HOLE_FLOOR, ENTRANCE_HOLE_RADIUS, ENTRANCE_HOLE_DEPTH, 0.6);
            ModNetwork.shake(level, at, 120.0, 1.4F, 1.6F);
        }
        if (reachedAny(ENTRANCE_HEAVES)) {
            footstep(level, at, 16.0F);       // (each heave of him out of the ground)
        }
        if (reached(216)) {
            sound(level, at.add(0.0, 40.0, 0.0), ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 16.0F, 0.9F);
        }
        if (reached(250)) {
            roarOut(level, position(), ModSounds.KING_GHIDORAH_ENTRANCE_ROAR.get(), SoundSource.HOSTILE);
            roarShatters(level);
            roarShake(level, ROAR_SHAKE_SECONDS);
        }
        if (t >= ENTRANCE_TICKS) {
            endAction();
            // the storm follows the end of his entrance, not his spawning
            int duration = Config.GHIDORAH_STORM_DURATION_TICKS.get();
            if (duration > 0) {
                this.stormAt = level.getGameTime() + Config.GHIDORAH_STORM_DELAY_TICKS.get();
            }
        }
    }

    protected void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** His three footstep sounds, in turn (1, 2, 3, 1, ...): never the same one twice running. */
    public static SoundEvent footstepSound(int step) {
        return switch (Math.floorMod(step, 3)) {
            case 0 -> ModSounds.KING_GHIDORAH_FOOTSTEP_1.get();
            case 1 -> ModSounds.KING_GHIDORAH_FOOTSTEP_2.get();
            default -> ModSounds.KING_GHIDORAH_FOOTSTEP_3.get();
        };
    }

    /**
     * A footstep from the server (his landing, his heaves out of the ground at his entrance), the next of his three in
     * turn. (His walk's footsteps are on each client: walkClockTick. His stomp sounds as Godzilla's does.)
     */
    private void footstep(ServerLevel level, Vec3 at, float volume) {
        sound(level, at, footstepSound(this.serverSteps++), volume, 1.0F);
    }

    /**
     * His weather after his entrance (GhidorahWeather): over the whole dimension for entranceStormDurationTicks, no
     * rain, the sky overcast, and lightning twice as often as in a thunderstorm. Only where there's a sky (a dimension
     * with sky light and no ceiling: the Overworld).
     */
    private void storm(ServerLevel level) {
        GhidorahWeather.start(level, Config.GHIDORAH_STORM_DURATION_TICKS.get());
    }

    /** When his storm is due (game time), or -1. */
    public long stormAt() {
        return this.stormAt;
    }

    // ------------------------------------------------------------------ the roar

    private void roar(ServerLevel level) {
        // (his wings spread wide as he roars; loud enough to carry 400 blocks, from up where his heads are)
        roarOut(level, position(), roarSound(), SoundSource.HOSTILE);
        roarShatters(level);
        roarShake(level, ROAR_SHAKE_SECONDS);
    }

    /** Roar 1's and Roar 2's sounds (G-Ghidorah has his own). */
    protected SoundEvent roarSound() {
        return (getAction() == ACTION_ROAR_2 ? ModSounds.KING_GHIDORAH_ROAR_2 : ModSounds.KING_GHIDORAH_WING_SPAN_ROAR).get();
    }

    /** From this far off his roars are heard as distant ones (blocks), and how far they carry. */
    public static final double FAR_ROAR_DISTANCE = 250.0;
    public static final double FAR_ROAR_RANGE = 1000.0;

    /**
     * One of his roars, from his heads over {@code feet}: each listener hears just the one, {@code near}, or, 250 blocks off or
     * more, his distant roar.
     */
    static void roarOut(ServerLevel level, Vec3 feet, SoundEvent near, SoundSource as) {
        double y = feet.y + REAL_HEIGHT * 0.8;
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : level.players()) {
            double d = player.distanceToSqr(feet.x, y, feet.z);
            if (d < FAR_ROAR_RANGE * FAR_ROAR_RANGE) {
                boolean far = GodzillaEntity.isFarListener(d, FAR_ROAR_DISTANCE);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(far ? ModSounds.KING_GHIDORAH_ROAR_FAR.get() : near),
                        as, feet.x, y, feet.z, far ? 1.0F : 25.0F, 1.0F, seed));
            }
        }
    }

    /** How far his roar shakes the ground (blocks), how hard, and how long. */
    public static final double ROAR_SHAKE_RADIUS = 160.0;
    public static final float ROAR_SHAKE = 1.2F;
    public static final float ROAR_SHAKE_SECONDS = 3.0F;

    /** His roar shakes the view of everyone on the ground near him (not anyone flying). */
    void roarShake(ServerLevel level, float seconds) {
        ModNetwork.shakeGrounded(level, position(), ROAR_SHAKE_RADIUS, ROAR_SHAKE, seconds);
    }

    /**
     * His roar shatters every block and pane of glass within roarShattersGlassRadius (70) blocks of him, from his feet
     * to the tops of his heads (with breaksBlocks and mobGriefing, as the rest of what he breaks).
     */
    void roarShatters(ServerLevel level) {
        if (breaksBlocks(level)) {
            Destruction.shatterGlass(level, position(), REAL_HEIGHT, Config.ROAR_SHATTERS_GLASS_RADIUS.get(), this);
        }
    }

    /** Roar now (a game test, or the harness). */
    public void startRoar() {
        startAction(ACTION_ROAR);
    }

    // ------------------------------------------------------------------ (client side) what his body does of itself (LivingMotion; his model turns his bones by it)

    /** How much there is of each now: whether he's in the air, busy at something, how worn he is (G-Ghidorah), and spent, his breath just fired. */
    public static final int FLYING = 0;
    public static final int BUSY = 1;
    public static final int WORN = 2;
    public static final int SPENT = 3;
    /** His habits: the end of a tail twitching, his wings settled on his shoulders. */
    public static final int TWITCH_TAIL = 0;
    public static final int SETTLE_WINGS = 1;

    @Nullable
    private LivingMotion motion;
    private float healthSeen = Float.NaN;
    private int joltedAt = -1000;
    private float jolt;

    protected LivingMotion newMotion(long seed) {
        return new LivingMotion(seed, 4, new LivingMotion.Habit(120, 300, 18, false), new LivingMotion.Habit(260, 560, 34, true));
    }

    public LivingMotion motion() {
        if (this.motion == null) {
            this.motion = newMotion(getUUID().getMostSignificantBits());
        }
        return this.motion;
    }

    /** Whether his body's his own just now: nothing scripted has it. */
    public boolean movesFreely() {
        return !isDeadOrDying() && !inEntrance() && !inScene() && !this.storm.active() && !isTransformingToG();
    }

    private void liveTick() {
        float health = getHealth();
        float lost = this.healthSeen - health;
        if (lost > getMaxHealth() * 0.01F) {
            this.jolt = Mth.clamp(0.35F + lost / getMaxHealth() * 8.0F, 0.0F, 1.0F);
            this.joltedAt = this.tickCount;
        }
        this.healthSeen = health;
        motion().tick(this.yBodyRot, 0.0F, 0.0F, getY() - this.yo, !isBusy() && movesFreely(),
                isFlying() ? 1.0F : 0.0F, isBusy() || !movesFreely() ? 1.0F : 0.0F, worn(), spent());
    }

    /** (G-Ghidorah) How near the end of him he is, 0 to 1. */
    protected float worn() {
        return 0.0F;
    }

    /** (G-Ghidorah) How spent he is, his breath just fired, 0 to 1. */
    protected float spent() {
        return 0.0F;
    }

    /** A blow just taken, throwing him: how far, from 1 down to nothing in a second or so. */
    public float jolt(float partial) {
        float t = this.tickCount - this.joltedAt + partial;
        return t < 0.0F || t > 30.0F ? 0.0F : this.jolt * Math.min(1.0F, t / 2.0F) * (float) Math.exp(-t / 7.0F);
    }

    /** What he's at, for his model: when it changes, one's drawn going over into the other. */
    public int blendKey() {
        return isDeadOrDying() ? -1 : this.storm.active() ? -2 : getAction() * 2 + (isFlying() ? 1 : 0);
    }

    /** ...and over how long (ticks): into a move in a quarter of a second, out of it in more than half a one. */
    public float blendTicks() {
        return inEntrance() ? 0.0F : getAction() != ACTION_NONE ? 5.0F : isFlying() ? 8.0F : 13.0F;
    }

    // ------------------------------------------------------------------ bites, stomps, his tails

    /** The head nearest a point: the middle one unless it's well off to his right or left. */
    public Head nearestHead(Vec3 point) {
        double side = localOf(point).x;
        Head head = side > 10.0 ? Head.RIGHT : side < -10.0 ? Head.LEFT : Head.MIDDLE;
        if (!isSevered(head)) {
            return head;
        }
        // (that head cut off: the next one along bites instead)
        for (Head other : new Head[] {Head.MIDDLE, side > 0.0 ? Head.RIGHT : Head.LEFT, side > 0.0 ? Head.LEFT : Head.RIGHT}) {
            if (!isSevered(other)) {
                return other;
            }
        }
        return head;
    }

    /** A point relative to him: {right, up, forward} blocks. */
    public Vec3 localOf(Vec3 point) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 d = point.subtract(position());
        return new Vec3(d.dot(right), d.y, d.dot(fwd));
    }

    /** Where a head's bite reaches: round the point below where its jaws snap shut, from the ground up to them. */
    boolean inBiteReach(Entity target, Head head) {
        Vec3 jaws = locator(head.biteMouth);
        Vec3 c = target.getBoundingBox().getCenter();
        double dx = c.x - jaws.x;
        double dz = c.z - jaws.z;
        return dx * dx + dz * dz < BITE_RADIUS * BITE_RADIUS && c.y < jaws.y + 10.0 && c.y > getY() - 6.0;
    }

    /** His bite's at a Godzilla charging his breath, to break it off. */
    private boolean breaksOff;
    /** After his heavier moves at a Godzilla: how long he shifts his ground round him (ticks). */
    private int shiftsGround;

    /** (Either side) whether he's coming at {@code godzilla} now with something to set himself against: his beams drawn in, or swooping on him. */
    public boolean comesAt(GodzillaEntity godzilla) {
        int action = getAction();
        if (isVehicle() || action != ACTION_GRAB && !((action == ACTION_BEAM || action == ACTION_LIFT) && getActionTicks() < Head.MIDDLE.fireAt)) {
            return false;
        }
        Vec3 to = godzilla.position().subtract(position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() < 100.0 * 100.0 && to.normalize().dot(Vec3.directionFromRotation(0.0F, this.yBodyRot)) > 0.7;
    }

    /** {@code godzilla}'s blow has gone wide of him: his own next comes the sooner. */
    void sees(GodzillaEntity godzilla) {
        if (getTarget() == godzilla && !isBusy()) {
            this.biteCooldown = Math.min(this.biteCooldown, 5);
            this.whipCooldown = Math.min(this.whipCooldown, 5);
        }
    }

    /**
     * Whether he can get his jaws into {@code godzilla}, charging, before he lets it out: right by him, a bite ready and
     * time for it to land; only a breath that's an ordinary one, neither his opening one at him, which he waits out, nor
     * one that's to end him.
     */
    public boolean canBreakOff(GodzillaEntity godzilla) {
        return godzilla.getChargeState() == GodzillaEntity.CHARGE_GLOWING && godzilla.getChargeTicks() < GodzillaEntity.BEAM_START_TICK - BITE_SNAP_AT - 5
                && !isFlying() && this.biteCooldown <= 0 && !(this instanceof GGhidorahEntity) && !godzilla.isFullPower()
                && (!(godzilla instanceof GodzillaMinusZeroEntity) || godzilla.breathedAt(this)) && !godzilla.finishingBreathAt(this)
                && inBiteReach(godzilla, nearestHead(godzilla.position()));
    }

    /** Ticks from one bite to the next. */
    protected int biteEvery() {
        return 34;
    }

    public void startBite(Head head) {
        this.biteCooldown = biteEvery();
        startAction(ACTION_BITE + head.ordinal());
    }

    protected void bite(ServerLevel level, Head head) {
        Vec3 jaws = locator(head.biteMouth);
        AABB zone = new AABB(jaws.x - BITE_RADIUS, getY() - 6.0, jaws.z - BITE_RADIUS, jaws.x + BITE_RADIUS, jaws.y + 10.0, jaws.z + BITE_RADIUS);
        boolean missed = true;
        for (LivingEntity e : victims(level, zone)) {
            if (inBiteReach(e, head)) {
                missed &= e != getTarget();
                strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), e.position().subtract(position()), 2.0, 0.8);
                if (this.breaksOff && e instanceof GodzillaEntity godzilla) {
                    godzilla.breathBroken();
                    this.breathHold = 0;
                }
            }
        }
        this.breaksOff = false;
        if (missed && getTarget() instanceof GodzillaEntity godzilla) {
            godzilla.sees(this);
        }
        if (breaksBlocks(level)) {
            Vec3 push = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(0.6).add(0.0, 0.4, 0.0);
            Destruction.tearThrough(level, this, jaws, 7.0, push);
        }
    }

    /** Where his right foot comes down in his stomp ({right, up, forward} blocks). */
    public static final Vec3 STOMP_FOOT = new Vec3(11.4, 0.0, 2.2).scale(UNIT);

    /** Where his right foot comes down. */
    public Vec3 stompFoot() {
        return locator(STOMP_FOOT);
    }

    /** Whether there's a villager, a golem or the like by his feet, whoever he's after. */
    private boolean somethingByHisFeet(ServerLevel level) {
        return !level.getEntities(this, getBoundingBox().inflate(6.0, 0.0, 6.0), e -> GhidorahEntity.treadsOn(e) && e.getY() < getY() + 8.0).isEmpty();
    }

    public void startStomp() {
        this.stompCooldown = 60;
        startAction(ACTION_STOMP);
    }

    private void stomp(ServerLevel level) {
        Vec3 foot = stompFoot();
        // Godzilla's stomp, as Godzilla's sounds when his foot comes down (GodzillaEntity's sound keyframes: twelve times
        // his size; he's Minus Zero's)
        level.playSound(null, foot.x, foot.y + 6.0 * GodzillaMinusZeroEntity.SCALE, foot.z, ModSounds.GODZILLA_STOMP.get(),
                SoundSource.HOSTILE, 12.0F * (float) GodzillaMinusZeroEntity.SCALE, 0.95F + this.random.nextFloat() * 0.1F);
        ModNetwork.shake(level, foot, 80.0, 1.6F, 1.2F);
        for (LivingEntity e : victims(level, new AABB(foot, foot).inflate(STOMP_RADIUS, 8.0, STOMP_RADIUS))) {
            Vec3 d = e.position().subtract(foot);
            if (d.horizontalDistance() < STOMP_RADIUS + e.getBbWidth() / 2.0 && e.getY() < foot.y + 8.0) {
                strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), d, 1.6, 1.2);
            }
        }
        if (breaksBlocks(level) && Config.FOOTPRINTS.get()) {
            Destruction.stompCrater(level, this, foot, this.yBodyRot, GodzillaMinusZeroEntity.SCALE);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, foot.x, foot.y + 1.0, foot.z, 2, 4.0, 0.5, 4.0, 0.0);
    }

    public void startWhip() {
        this.whipCooldown = 100;
        startAction(ACTION_WHIP);
        this.shiftsGround = 40;
    }

    /** Whether his whip, begun now, would catch {@code target} ({@code local}: where it is from him). */
    protected boolean whipReaches(Entity target, Vec3 local) {
        double d = local.horizontalDistance();
        return local.z < -6.0 && d > WHIP_INNER && d < WHIP_OUTER - 6.0;
    }

    /** A tick of his whip (the ticks of it had: {@link #reached}). */
    protected void whipping(ServerLevel level) {
        if (reached(WHIP_HIT_AT)) {
            whip(level);
        }
    }

    /** Both tails swung round behind and about him: whatever's in their sweep is struck and flung, what's built swept away. */
    private void whip(ServerLevel level) {
        Vec3 c = position();
        level.playSound(null, c.x, c.y + 6.0, c.z, ModSounds.GODZILLA_ATTACK.get(), SoundSource.HOSTILE, 12.0F, 0.7F);
        for (LivingEntity e : victims(level, getBoundingBox().inflate(WHIP_OUTER, 10.0, WHIP_OUTER))) {
            Vec3 local = localOf(e.position());
            double d = local.horizontalDistance();
            if (d > WHIP_INNER && d < WHIP_OUTER && local.z < 20.0 && e.getY() < getY() + 30.0) {
                strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), e.position().subtract(c), 3.0, 1.0);
            }
        }
        if (breaksBlocks(level)) {
            Destruction.tailSweep(level, this, c, WHIP_INNER, WHIP_OUTER, 24);
        }
    }

    /** Hurt and fling something (spared: other King Ghidorahs, spectators). */
    protected void strike(LivingEntity e, float damage, Vec3 away, double push, double up) {
        if (e.hurt(damageSources().mobAttack(this), damage) && Rivals.shoves(this, e)) {
            Vec3 h = away.multiply(1, 0, 1);
            h = h.lengthSqr() > 1.0E-6 ? h.normalize() : Vec3.ZERO;
            e.setDeltaMovement(e.getDeltaMovement().add(h.scale(push)).add(0.0, up, 0.0));
            e.hurtMarked = true;
        }
    }

    protected List<LivingEntity> victims(ServerLevel level, AABB box) {
        return Blasts.inBox(level, LivingEntity.class, box, e -> e != this && e.isAlive() && !e.isSpectator()
                && !(e instanceof KingGhidorahEntity) && e.getVehicle() != this && !(e instanceof ArmorStand));
    }

    protected boolean breaksBlocks(ServerLevel level) {
        return Config.GODZILLA_BREAKS_BLOCKS.get() && ForgeEventFactory.getMobGriefingEvent(level, this);
    }

    // ------------------------------------------------------------------ gravity beams, and the lift

    public boolean canFireBeam(LivingEntity target) {
        double d = target.position().subtract(position()).horizontalDistance();
        return d >= BEAM_MIN_RANGE && d <= BEAM_RANGE;
    }

    protected boolean clearLine(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double far = d.length();
        return far < 1.0E-3 || BeamPath.loaded(level(), from, d.scale(1.0 / far), far) >= far
                && level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Fire his gravity beams at a point (a game test, or the harness; the hunt fires them at his target). */
    public void startBeam(Vec3 aim) {
        this.entityData.set(DATA_AIM, aim.toVector3f());
        this.beamCooldown = BEAM_COOLDOWN;
        this.beamFor = getTarget();
        startAction(ACTION_BEAM);
        this.shiftsGround = 40;
    }

    /** Whom he was after as he began firing his gravity beams. */
    @Nullable
    private LivingEntity beamFor;

    /** Seize something with his beams and lift it up high (a game test, the harness, or the hunt). */
    public void startLift(LivingEntity target) {
        this.entityData.set(DATA_AIM, target.getBoundingBox().getCenter().toVector3f());
        this.lifted = target;
        this.liftAt = null;
        this.throwAt = null;
        this.liftedFromY = target.getY();
        this.liftCooldown = LIFT_COOLDOWN;
        this.beamCooldown = Math.max(this.beamCooldown, BEAM_COOLDOWN / 2);
        startAction(ACTION_LIFT);
    }

    /**
     * His anti-gravity beams at a place, nobody in particular in them: a street, a building ({@code at}: its foot, or
     * anywhere on it). All that's built round there is torn up into the air and slammed down.
     */
    public void startLiftAt(BlockPos at) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos foot = Structures.foot(level, at);
        this.liftAt = Vec3.atBottomCenterOf(foot);
        this.lifted = null;
        this.throwAt = null;
        setAimPoint(this.liftAt.add(0.0, Mth.clamp((at.getY() - foot.getY()) * 0.6, 4.0, 24.0), 0.0));
        this.razeCooldown = RAZE_EVERY;
        startAction(ACTION_LIFT);
    }

    /**
     * Once a fight: his anti-gravity beams tear a whole building off the ground, bring it up in front of him, and fling
     * it at {@code godzilla}'s head ({@link HurledBuilding}).
     */
    public void startThrow(GodzillaEntity godzilla, BlockPos building) {
        this.lifted = null;
        this.liftAt = null;
        this.throwAt = godzilla;
        this.throwing = building;
        setAimPoint(Vec3.atCenterOf(building));
        this.razeCooldown = Math.max(this.razeCooldown, RAZE_EVERY);
        startAction(ACTION_LIFT);
    }

    /** How long after his anti-gravity beams at one building before the next (ticks: about five seconds between them). */
    private static final int RAZE_EVERY = 230;
    /** ...and with somebody to hunt, who comes first. */
    private static final int RAZE_EVERY_HUNTING = 440;
    /** How far off he sees something built, and how near him and how far off what he picks up to throw may stand. */
    private static final double SEES_BUILDINGS = 220.0;
    private static final double THROWS_FROM = 14.0;
    private static final double THROWS_TO = 140.0;
    /** The fight's over when he's had no Godzilla to fight this long (ticks): the next, he may throw a building again. */
    private static final int FIGHT_OVER = 60 * 20;

    private int razeCooldown;
    /** The place his lift's on (null: on somebody, or a building he's going to throw). */
    @Nullable
    private Vec3 liftAt;
    /** Whom he's throwing a building at, which, and it, once it's off the ground, till it's burst. */
    @Nullable
    private GodzillaEntity throwAt;
    @Nullable
    private BlockPos throwing;
    @Nullable
    private HurledBuilding hurled;
    /** He's thrown one in this fight; and how long he's had nobody to fight since. */
    private boolean threwBuilding;
    private int sinceFight;
    /** How many times he's fired his gravity beams at a Godzilla in this fight (kingGhidorahGravityBeamsPerFight at most). */
    private int beamsAtGodzilla;
    /** ...and his blue anti-gravity beams: LIFTS_PER_FIGHT of them. */
    private int liftsAtGodzilla;
    public static final int LIFTS_PER_FIGHT = 2;
    /** The Godzilla he's fighting, or fought last. */
    @Nullable
    private GodzillaEntity fought;

    /** Whether he may fire his gravity beams at {@code target}: at a Godzilla only so many times a fight; at anyone else, as he likes. */
    public boolean hasBeamsFor(LivingEntity target) {
        return !(target instanceof GodzillaEntity godzilla) || !godzilla.winsAgainst(this) && this.beamsAtGodzilla < Config.KING_GHIDORAH_BEAMS_PER_FIGHT.get();
    }

    /** How many times he's fired them at Godzilla in this fight (the game tests). */
    public int beamsAtGodzilla() {
        return this.beamsAtGodzilla;
    }

    /** ...and his blue ones. */
    public int liftsAtGodzilla() {
        return this.liftsAtGodzilla;
    }

    private boolean owesLift(LivingEntity target) {
        return target instanceof GodzillaEntity godzilla && !godzilla.winsAgainst(this) && this.liftCooldown <= 0 && this.liftsAtGodzilla < LIFTS_PER_FIGHT;
    }

    /**
     * Whether the fight he's in goes on, and if it's over, his building and his beams are his to use again: with no Godzilla
     * to fight for a minute (one he's knocked down, who'll be up again, is still in it), or up against another after the
     * first is gone.
     */
    private void fightTick() {
        if (getTarget() instanceof GodzillaEntity godzilla) {
            if (this.fought != null && this.fought != godzilla && !this.fought.isAlive()) {
                newFight();
            }
            this.fought = godzilla;
            this.sinceFight = 0;
        } else if ((this.threwBuilding || this.beamsAtGodzilla > 0 || this.liftsAtGodzilla > 0)
                && !(this.fought != null && this.fought.isAlive() && !this.fought.isActive()) && ++this.sinceFight > FIGHT_OVER) {
            newFight();
            this.fought = null;
        }
    }

    private void newFight() {
        this.threwBuilding = false;
        this.beamsAtGodzilla = 0;
        this.liftsAtGodzilla = 0;
        this.sinceFight = 0;
    }
    /** (as it bursts in his face: that blow's its own, and a heavy one) */
    private boolean buildingLanding;

    /** Whether he goes for what's built, and picks it up to throw it (G-Ghidorah has no such beams). */
    protected boolean liftsBuildings() {
        return Config.ANTI_GRAVITY_LIFTS_BLOCKS.get();
    }

    /** Whether he's got hold of a building to throw, or has thrown it and it's on its way (the game tests, the harness). */
    public boolean isThrowing() {
        return this.hurled != null;
    }

    /** Whether he's thrown a building at Godzilla in this fight: he does once. */
    public boolean hasThrown() {
        return this.threwBuilding;
    }

    /** A building for him to throw at {@code godzilla}: near enough to him, and not one Godzilla (or he) is standing at. */
    @Nullable
    private BlockPos buildingToThrow(ServerLevel level, GodzillaEntity godzilla) {
        double clear = godzilla.getBbWidth() * 0.5 + 14.0;
        return Structures.nearest(level, blockPosition(), THROWS_FROM, THROWS_TO,
                p -> Structures.flat(p, godzilla.blockPosition()) < clear * clear);
    }

    /** The building he threw bursts against {@code godzilla}'s head: down he goes, and it's as heavy a blow as his others. */
    void buildingLands(GodzillaEntity godzilla) {
        boolean down = godzilla.strikeDown(this);
        this.buildingLanding = true;
        try {
            godzilla.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.0F);
        } finally {
            this.buildingLanding = false;
        }
        if (down) {
            Rivals.even(this, godzilla);
            closeIn(KnockedBack.OUT_TICKS);     // (he strides over to him as he lies there)
        }
    }

    /** Each tick: what he's thrown on its way, and whether the fight he threw it in is over. */
    private void throwTick(ServerLevel level) {
        if (this.razeCooldown > 0) {
            this.razeCooldown--;
        }
        if (this.hurled != null) {
            if (!this.hurled.isHurled() && getAction() != ACTION_LIFT) {
                this.hurled.drop();             // (broken off: it falls where it hangs)
                this.hurled = null;
            } else if (!this.hurled.tick(level)) {
                this.hurled = null;
            }
        }
        fightTick();
    }

    /** His lift, a building in it to throw: torn loose, held up before him (his beams on it), and flung. */
    private void throwBeamTick(ServerLevel level) {
        if (reached(Head.MIDDLE.fireAt) && this.throwAt != null && this.throwing != null && breaksBlocks(level)) {
            this.hurled = HurledBuilding.tear(level, this, this.throwAt, this.throwing);
        }
        if (this.hurled == null) {
            if (getActionTicks() > Head.MIDDLE.fireAt && getActionTicks() < BEAM_END_AT - 1) {
                endAction();                    // (there's nothing of it left to throw)
            }
            return;
        }
        if (!this.hurled.isHurled()) {
            setAimPoint(this.hurled.middle());
            if (reached(BEAM_END_AT - 1)) {
                if (this.hurled.hurl(level)) {
                    this.threwBuilding = true;
                    this.sinceFight = 0;
                } else {
                    this.hurled.drop();
                    this.hurled = null;
                }
            }
        }
    }

    /** How far off (blocks) what his beams are aimed at should be: his mouths, his necks stretched out to fire, are 36 ahead of him. */
    private static final double BEAM_ROOM = 50.0;

    /** Drawing his beams in, too near what they're for: he surges back from it till there's room for them ahead of his heads. */
    private void makeRoom(ServerLevel level, int t) {
        Vec3 to = getAim().subtract(position()).multiply(1.0, 0.0, 1.0);
        double off = to.length();
        if (t >= Head.MIDDLE.fireAt || off >= BEAM_ROOM || isNoAi() || isFlying()) {
            return;
        }
        Vec3 away = off < 1.0 ? Vec3.directionFromRotation(0.0F, getYRot()).scale(-1.0) : to.scale(-1.0 / off);
        smashBlocks(level, away);
        move(MoverType.SELF, away.scale((BEAM_ROOM - off) / (Head.MIDDLE.fireAt - t)));
    }

    private void beamTick(ServerLevel level, int action, int t, @Nullable LivingEntity target) {
        // (Godzilla come into sight as he fires at something else: they don't swing round onto him)
        LivingEntity follow = action == ACTION_LIFT ? this.lifted : target instanceof GodzillaEntity && target != this.beamFor ? null : target;
        if (follow != null && follow.isAlive() && t < beamEndAt(action)) {
            // the aim follows what it's after (a step behind, the beams: at once, the lift)
            Vec3 c = follow.getBoundingBox().getCenter();
            this.entityData.set(DATA_AIM, (action == ACTION_LIFT ? c : getAim().lerp(c, 0.15)).toVector3f());
        }
        if (!this.raiding) {
            // (himself, to what they're aimed at and nobody else, and round to it by the time they're out: he never fires behind him)
            faceTowards(getAim(), Head.MIDDLE.fireAt - 2 - t);
            makeRoom(level, t);
        }
        this.entityData.set(DATA_AIM_STOPS, action == ACTION_BEAM && follow != null && follow.isAlive() && follow.getBbWidth() >= STOPS_BEAMS
                && follow.getBoundingBox().inflate(1.0).contains(getAim()));
        Vec3 aim = getAim();
        if (reached(Head.MIDDLE.fireAt) || action == ACTION_BEAM && reached(Head.MIDDLE.fireAt + BEAM_EXTRA_TICKS)) {
            // (the sound of all three firing: it roars as long as they do, and dies away as they stop; his gravity beams
            // blaze 4 s longer than it lasts, so it sounds again to last them out)
            Vec3 m = beamMouth(Head.MIDDLE);
            sound(level, m, ModSounds.KING_GHIDORAH_GRAVITY_BEAM.get(), 25.0F, action == ACTION_LIFT ? ANTI_GRAVITY_PITCH : 1.0F);
            if (action == ACTION_LIFT) {
                sound(level, m, ModSounds.KING_GHIDORAH_ANTI_GRAVITY_BEAM.get(), 25.0F, 1.0F);
            }
        }
        for (Head head : Head.values()) {
            if (reached(head.fireAt) && !isSevered(head)) {
                Vec3 m = beamMouth(head);
                if (action == ACTION_BEAM && breaksBlocks(level)) {
                    BeamPath.Strike first = beamStrike(head, m, aim);
                    if (first.struck()) {
                        // (aimed at a building, it's the middle of it that goes, not just the wall they come in by)
                        this.vaporizing.add(new Vaporize(level, m, first.at().distanceToSqr(aim) < 24.0 * 24.0 ? aim : first.at()));
                    }
                }
            }
            if (!isFiring(head)) {
                continue;
            }
            Vec3 from = beamMouth(head);
            BeamPath.Strike strike = beamStrike(head, from, aim);
            Vec3 end = strike.at();
            if (action == ACTION_BEAM && (t - head.fireAt) % 8 == 0) {      // (as hard over his long beam as Minus Zero's)
                zap(level, from, end);
            }
            if (action == ACTION_BEAM && strike.struck() && t - head.fireAt >= 2 && (t - head.fireAt) % TRAIL_EVERY == 0) {
                // (his gravity beams, not his lift: a trail of explosions where they strike, as they sweep along; nothing in
                // their way, there's nothing to blow up: none in mid-air)
                level.explode(this, end.x, end.y, end.z, TRAIL_POWER,
                        breaksBlocks(level) ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
                this.trailBlasts++;
            }
        }
        if (action == ACTION_LIFT && this.throwAt != null) {
            throwBeamTick(level);
        } else if (action == ACTION_LIFT) {
            if (reached(Head.MIDDLE.fireAt)) {
                this.antiGravity = AntiGravityFieldEntity.open(level, this, this.lifted,
                        this.lifted != null ? this.lifted.position() : this.liftAt != null ? this.liftAt : aim,
                        breaksBlocks(level), () -> isAlive() && !isRemoved() && getAction() == ACTION_LIFT);
            }
            if (this.lifted != null) {
                lift(level, t);
            }
            if (reached(BEAM_END_AT - 1) && this.antiGravity != null) {
                this.antiGravity.slam();
                this.antiGravity = null;
            }
        }
    }


    /** Where his anti-gravity beams have hold of the world, while they do (server side). */
    @Nullable
    private AntiGravityFieldEntity antiGravity;

    /** The same, for the game tests and the harness. */
    @Nullable
    public AntiGravityFieldEntity antiGravity() {
        return this.antiGravity;
    }

    /** How often (ticks) each of his gravity beams sets off an explosion where it strikes, and how big (TNT is 4). */
    private static final int TRAIL_EVERY = 4;
    private static final float TRAIL_POWER = 4.5F;
    private int trailBlasts;

    /** How many explosions his gravity beams have set off (game tests). */
    public int trailBlasts() {
        return this.trailBlasts;
    }

    /** What his beams touch, and everything round where they strike, is struck down and flung. */
    private void zap(ServerLevel level, Vec3 from, Vec3 to) {
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB box = new AABB(from, to).inflate(VAPORIZE_RADIUS);
        Vec3 d = to.subtract(from);
        double len2 = d.lengthSqr();
        for (LivingEntity e : victims(level, box)) {
            Vec3 c = e.getBoundingBox().getCenter();
            double f = len2 > 0 ? Mth.clamp(c.subtract(from).dot(d) / len2, 0.0, 1.0) : 0.0;
            boolean onBeam = from.add(d.scale(f)).distanceTo(c) < BORE_RADIUS + 1.0 + e.getBbWidth() / 2.0;
            boolean atStrike = c.distanceTo(to) < VAPORIZE_RADIUS + e.getBbWidth() / 2.0;
            if ((onBeam || atStrike) && e.hurt(damageSources().indirectMagic(this, this), damage)) {
                Vec3 away = c.subtract(to);
                e.setDeltaMovement(e.getDeltaMovement().add(away.normalize().scale(0.8)).add(0.0, 1.0, 0.0));
                e.hurtMarked = true;
            }
        }
        level.sendParticles(ParticleTypes.FLASH, to.x, to.y, to.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    /** His lift: the beams haul what they hold straight up, hold it there, and slam it down. */
    private void lift(ServerLevel level, int t) {
        LivingEntity e = this.lifted;
        if (e == null || !e.isAlive()) {
            this.lifted = null;
            return;
        }
        int first = Head.MIDDLE.fireAt;
        if (t < first || t >= BEAM_END_AT || AntiGravityFieldEntity.isVehicle(e)) {
            return;         // (a vehicle's floated by what his beams have opened there: antiGravity)
        }
        if (e instanceof GodzillaEntity godzilla) {
            godzilla.heldByLift();     // (hauled up in his beams: Minus Zero struggles, GodzillaEntity.isHeldAloft)
        }
        double rise = e.getY() - this.liftedFromY;
        double vy = rise < LIFT_HEIGHT ? 0.95 : 0.06;
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, vy, 0.0));
        e.hurtMarked = true;
        e.fallDistance = 0.0F;
        if ((t - first) % 20 == 0) {
            e.hurt(damageSources().indirectMagic(this, this), 2.0F);     // (it's the fall that does the harm)
        }
        if (reached(BEAM_END_AT - 1)) {
            if (e instanceof GodzillaEntity godzilla) {
                godzilla.hurlDown();        // (dashed at the ground, not left to sink down to it)
            }
            e.setDeltaMovement(e.getDeltaMovement().multiply(1.0, 0.0, 1.0)
                    .add(0.0, e instanceof GodzillaEntity ? -GodzillaEntity.HURLED_SPEED : -2.0, 0.0));
            e.hurtMarked = true;
        }
    }

    /** What's being lifted, if anything. */
    @Nullable
    public LivingEntity getLifted() {
        return this.lifted;
    }

    /**
     * Where a gravity beam strikes, every block within {@link #VAPORIZE_RADIUS} goes, and every block within
     * {@link #BORE_RADIUS} of its path there (all but liquids and what can't be broken: bedrock); nearest first, a few
     * thousand a tick, so a strike into a hillside doesn't stall the server.
     */
    private static final class Vaporize {
        private static final int PER_TICK = 2500;
        private final ServerLevel level;
        private final List<BlockPos> blocks = new ArrayList<>();
        private int next;

        Vaporize(ServerLevel level, Vec3 from, Vec3 to) {
            this.level = level;
            BlockPos c = BlockPos.containing(to);
            int r = Mth.ceil(VAPORIZE_RADIUS);
            List<BlockPos> sphere = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
                if (p.distSqr(c) <= VAPORIZE_RADIUS * VAPORIZE_RADIUS) {
                    sphere.add(p.immutable());
                }
            }
            sphere.sort(Comparator.comparingDouble(p -> p.distSqr(c)));
            // the bore along the path, from the strike back towards his mouth (only near the strike's end: 40 blocks)
            Vec3 d = from.subtract(to);
            double len = Math.min(d.length(), 40.0);
            Vec3 step = d.normalize();
            for (double s = VAPORIZE_RADIUS; s < len; s += 1.0) {
                BlockPos m = BlockPos.containing(to.add(step.scale(s)));
                int b = Mth.ceil(BORE_RADIUS);
                for (BlockPos p : BlockPos.betweenClosed(m.offset(-b, -b, -b), m.offset(b, b, b))) {
                    if (p.distSqr(m) <= BORE_RADIUS * BORE_RADIUS) {
                        this.blocks.add(p.immutable());
                    }
                }
            }
            this.blocks.addAll(0, sphere);
        }

        /** Vaporize the next lot; true once all of it is gone. */
        boolean run(Entity breaker) {
            int end = Math.min(this.blocks.size(), this.next + PER_TICK);
            for (; this.next < end; this.next++) {
                BlockPos p = this.blocks.get(this.next);
                BlockState state = this.level.getBlockState(p);
                if (state.isAir() || !state.getFluidState().isEmpty() || state.getBlock() instanceof LiquidBlock) {
                    continue;
                }
                if (Destruction.canBreak(this.level, p, state, breaker instanceof LivingEntity l ? l : null)) {
                    this.level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            return this.next >= this.blocks.size();
        }
    }

    private void tickVaporizing(ServerLevel level) {
        this.vaporizing.removeIf(v -> v.run(this));
    }

    // ------------------------------------------------------------------ flight: the grab, and his retreat

    /** Take off, seize {@code target} in his talons, carry it up and dive, slamming it into the ground. */
    public void startGrab(LivingEntity target) {
        this.prey = target;
        this.slammed = false;
        this.droppedOff = false;
        this.grabCooldown = GRAB_COOLDOWN;
        beginFlight(ACTION_GRAB);
    }

    /** How long he chases a plane before he gives up and lands (ticks), and how soon after that he'll fly after one again. */
    public static final int PURSUE_TICKS = 600;
    private static final int PURSUE_COOLDOWN = 100;
    /** How fast he flies after a plane (a Shinden's top speed is shindenMaxSpeed, 1.6: he's faster). */
    public static final double CHASE_SPEED = 2.2;
    /** How far below the plane his body flies (his heads up level with it), and how close it has to come to be bitten. */
    private static final double CHASE_BELOW = 40.0;
    private static final double CHASE_REACH = 22.0;

    /** Fly after the Shinden {@code plane}, up in the air, and bite it out of the sky. */
    public void startPursuit(ShindenEntity plane) {
        this.chased = plane;
        this.pursueCooldown = PURSUE_TICKS + PURSUE_COOLDOWN;
        beginFlight(ACTION_PURSUE);
    }

    /** The Shinden he's after, if it's up in the air: {@code target} itself, or what it's flying. Else null. */
    @Nullable
    public static ShindenEntity airbornePlane(@Nullable LivingEntity target) {
        ShindenEntity plane = target instanceof ShindenEntity s ? s : target != null && target.getVehicle() instanceof ShindenEntity s ? s : null;
        return plane != null && plane.isAlive() && plane.isVehicle() && airborne(plane) ? plane : null;
    }

    /** Up in the air: off the ground, with nothing solid (or water) in the 7 blocks under it. */
    private static boolean airborne(ShindenEntity plane) {
        if (plane.onGround() || plane.isInWater()) {
            return false;
        }
        Level level = plane.level();
        BlockPos.MutableBlockPos p = BlockPos.containing(plane.getX(), plane.getY() - 0.01, plane.getZ()).mutable();
        for (int k = 0; k < 7; k++) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getFluidState(p).isEmpty()) {
                return false;
            }
            p.move(0, -1, 0);
        }
        return true;
    }

    /** Whether he's flying after a plane. */
    public boolean isPursuing() {
        return getAction() == ACTION_PURSUE;
    }

    /** The plane caught: one of his heads seizes it in its jaws, and it blows up there (its pilot bails out). */
    private void bitePlane(ServerLevel level, ShindenEntity plane) {
        level.playSound(null, plane.getX(), plane.getY(), plane.getZ(), ModSounds.KING_GHIDORAH_BITE.get(), SoundSource.HOSTILE, 12.0F, 0.9F);
        plane.hurt(damageSources().mobAttack(this), 100.0F);
        this.planesBitten++;
    }

    private int planesBitten;

    /** How many planes he's bitten out of the sky (game tests, harness). */
    public int planesBitten() {
        return this.planesBitten;
    }

    /** Fly off away from {@code from} (his health low: retreatHealthPercent). */
    public void startRetreat(@Nullable Vec3 from) {
        this.fleeFrom = from != null ? from : position().add(Vec3.directionFromRotation(0.0F, getYRot()).scale(10.0));
        this.retreatCooldown = RETREAT_COOLDOWN;
        beginFlight(ACTION_RETREAT);
    }

    /** Whether he's still going down into the ditch he dug, landing. */
    protected boolean isSinking() {
        return !Double.isNaN(this.sinkTo);
    }

    /** How far from where he was hurt he comes down again, retreating (blocks, on the level). */
    private static final double FLEE_DISTANCE = 220.0;

    /** Whoever's near that he'd break off a journey to fight: Godzilla Minus Zero; or whoever's just hurt him. */
    @Nullable
    LivingEntity whoToFight(ServerLevel level) {
        LivingEntity rival = Rivals.nearest(level, this);
        if (rival != null) {
            return rival;
        }
        LivingEntity by = getLastHurtByMob();
        return by != null && by.isAlive() && this.tickCount - getLastHurtByMobTimestamp() < 100 && distanceTo(by) < 400.0F && isValidTarget(by) ? by : null;
    }

    /** Down he comes from wherever he's flying, and lands. */
    void comeDown() {
        beginFlight(ACTION_CONQUER);
        next(Flight.LAND);
    }

    /** Whatever he was at, he's done with it: about to begin something of his storm's. */
    void stopEverything() {
        this.raiding = false;
        this.lifted = null;
        this.prey = null;
        this.chased = null;
        this.sinkTo = Double.NaN;
        ejectPassengers();
        setCurious(null);
        setTarget(null);
        getNavigation().stop();
        this.walkTarget = null;
    }

    private void beginFlight(int action) {
        this.raiding = action == ACTION_RAID;
        this.flight = Flight.TAKEOFF;
        this.flightTicks = 0;
        getNavigation().stop();
        startAction(action);
        setFlying(true);
        level().playSound(null, getX(), getY() + 30.0, getZ(), ModSounds.KING_GHIDORAH_WING_SPREAD.get(), SoundSource.HOSTILE, 16.0F, 1.0F);
        this.flyingSoundIn = 0;
    }

    /** Whether he digs his ditches (landing, at his entrance): the game tests turn it off, sharing their pocket of ground. */
    private boolean digs = true;

    boolean digs() {
        return this.digs;
    }

    public void setDigs(boolean digs) {
        this.digs = digs;
    }

    /**
     * A ditch dug round where he stands (his landing, his entrance's hole), as everything he breaks: with mobGriefing
     * and godzillaBreaksBlocks. He comes down into it.
     */
    private void dig(ServerLevel level, double floorRadius, double radius, int depth, double drop) {
        if (!this.digs || !breaksBlocks(level)) {
            return;
        }
        Vec3 at = position();
        // (dug over the next few ticks, from the middle out: the ground giving way under him first)
        Destruction.digDitch(level, this, at, floorRadius, radius, depth);
        // down he goes into it as it opens under him, onto its floor (sinkTick: with his AI off too, which the game's
        // gravity passes by)
        this.sinkTo = Mth.floor(at.y + 0.01) - depth;
        this.sinkSpeed = drop;
        this.sinkWaited = 0;
        for (int i = 0; i < 8; i++) {
            double a = i * Mth.TWO_PI / 8.0;
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x + Math.cos(a) * radius * 0.7, at.y + 1.0,
                    at.z + Math.sin(a) * radius * 0.7, 1, 2.0, 0.5, 2.0, 0.0);
        }
        this.ditches++;
    }

    /** How many ditches he's dug (for the harness). */
    private int ditches;
    /** Where he's sinking to (the floor of the ditch he's just dug: NaN, he isn't), and how fast (blocks a tick). */
    private double sinkTo = Double.NaN;
    private double sinkSpeed;
    private int sinkWaited;

    /**
     * Each server tick: down into his new ditch as it's dug out under him, till he's on its floor (whatever's left
     * solid under him: bedrock, what can't be broken); still solid for half a second, that's as far as he goes.
     */
    private void sinkTick() {
        if (Double.isNaN(this.sinkTo)) {
            return;
        }
        if (isFlying() || getY() <= this.sinkTo + 1.0E-3) {
            this.sinkTo = Double.NaN;
            return;
        }
        BlockPos.MutableBlockPos p = BlockPos.containing(getX(), getY() - 0.01, getZ()).mutable();
        double floor = this.sinkTo;
        for (int k = 0; k <= Mth.ceil(this.sinkSpeed) + 1; k++) {
            if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty()) {
                floor = Math.max(floor, p.getY() + 1.0);
                break;
            }
            p.move(0, -1, 0);
        }
        if (floor >= getY() - 1.0E-3) {
            if (++this.sinkWaited > 10) {
                this.sinkTo = Double.NaN;
            }
            return;
        }
        this.sinkWaited = 0;
        setPos(getX(), Math.max(floor, getY() - this.sinkSpeed), getZ());
        setDeltaMovement(getDeltaMovement().x, 0.0, getDeltaMovement().z);
    }

    public int ditches() {
        return this.ditches;
    }

    protected void setFlying(boolean flying) {
        this.entityData.set(DATA_FLYING, flying);
        setNoGravity(flying);
        this.noPhysics = flying;        // (his wings and body clear what's below them: he flies over it, not into it)
        if (!flying) {
            this.entityData.set(DATA_CARRYING, false);
        }
    }

    /**
     * The ground he'd come down on: under the open sky, the top of what's below him; under something (an overhang, a
     * bridge, a cavern's roof), the floor below him there, not the top of what's over him; flying through something (he
     * flies through what's in his way), out of it the nearer way: up onto it, or down to the floor of the space under it.
     */
    private int groundBelow() {
        return groundBelow(getX(), getZ());
    }

    /** ...at (atX, atZ), from as high up as he is. */
    protected int groundBelow(double atX, double atZ) {
        Level level = level();
        int x = Mth.floor(atX);
        int z = Mth.floor(atZ);
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int y = Mth.floor(getY() + 0.01);
        if (y >= top) {
            return top;
        }
        int lowest = Math.max(level.getMinBuildHeight(), y - 320);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        if (!standsOn(level, p)) {
            return floorUnder(level, p, lowest);
        }
        int up = y;
        while (up < top && standsOn(level, p.setY(up))) {
            up++;
        }
        int down = y;
        while (down > lowest && standsOn(level, p.setY(down))) {
            down--;
        }
        if (down <= lowest) {
            return up;
        }
        int floor = floorUnder(level, p.setY(down), lowest);
        return up - y <= y - floor ? up : floor;
    }

    /** The floor under the open space {@code p} is in: the top of the first thing below it he'd come down on. */
    private static int floorUnder(Level level, BlockPos.MutableBlockPos p, int lowest) {
        while (p.getY() > lowest && !standsOn(level, p.move(0, -1, 0))) {
            // (down through the air to the first thing he'd come down on)
        }
        return p.getY() + 1;
    }

    /** Something he'd come down on (as the heightmap he goes by in the open: solid, or water). */
    private static boolean standsOn(Level level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || !level.getFluidState(pos).isEmpty();
    }

    private void flightTick(ServerLevel level, int action, @Nullable LivingEntity target) {
        this.flightTicks++;
        if (--this.flyingSoundIn <= 0) {
            // (his wingbeats, from takeoff, and again as each one ends, for as long as he's up)
            this.flyingSoundIn = FLYING_SOUND_TICKS;
            level.playSound(null, getX(), getY() + 30.0, getZ(), ModSounds.KING_GHIDORAH_FLYING.get(), SoundSource.HOSTILE, 16.0F, 1.0F);
        }
        int ground = groundBelow();
        Vec3 v = Vec3.ZERO;
        switch (this.flight) {
            case TAKEOFF -> {
                v = new Vec3(0.0, 1.1, 0.0);
                if (this.flightTicks >= 18) {
                    next(action == ACTION_GRAB ? Flight.APPROACH : action == ACTION_PURSUE ? Flight.CHASE
                            : action == ACTION_VISIT ? Flight.VISIT : action == ACTION_HOVER ? Flight.HOVER
                            : action == ACTION_CONQUER ? Flight.CONQUER : action == ACTION_G_FLY_BACK ? Flight.FLY_BACK
                            : action == ACTION_RAID ? Flight.CIRCLE : Flight.FLEE);
                }
            }
            case APPROACH -> {
                LivingEntity p = this.prey;
                if (p == null || !p.isAlive() || this.flightTicks > 240) {
                    next(Flight.LAND);
                    break;
                }
                // his talons (his feet) to just over its head
                Vec3 want = new Vec3(p.getX(), p.getY() + p.getBbHeight() + 1.0, p.getZ());
                Vec3 d = want.subtract(position());
                faceTowards(want);
                v = d.length() > flySpeed() ? d.normalize().scale(flySpeed()) : d;
                if (p instanceof GodzillaEntity && d.y > 4.0 && d.horizontalDistance() < CLIMB_CLEAR) {
                    // (beside him, up over his head first: not up through him)
                    v = new Vec3(-d.x, 0.0, -d.z).normalize().scale(0.4).add(0.0, Math.min(d.y, 1.2), 0.0);
                }
                if (d.length() < 3.5) {
                    p.stopRiding();
                    p.startRiding(this, true);
                    if (p instanceof GodzillaEntity godzilla) {
                        godzilla.cancelBreath();      // (seized, Godzilla's breath is over)
                    }
                    this.entityData.set(DATA_CARRYING, true);
                    level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.KING_GHIDORAH_FLY_LIFT.get(), SoundSource.HOSTILE, 14.0F, 1.0F);
                    next(Flight.ASCEND);
                }
            }
            case ASCEND -> {
                LivingEntity p = this.prey;
                regrip(p);
                double carried = p != null ? p.getBbHeight() : 0.0;
                v = new Vec3(0.0, 0.85, 0.0).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(0.3));
                if (getY() - ground >= GRAB_ALTITUDE + carried || this.flightTicks > 100 || p == null || !p.isAlive()) {
                    next(Flight.DIVE);
                }
            }
            case DIVE -> {
                LivingEntity p = this.prey;
                regrip(p);
                double carried = p != null && p.getVehicle() == this ? p.getBbHeight() : 0.0;
                v = new Vec3(0.0, -2.6, 0.0).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(0.6));
                if (getY() - ground <= carried + 2.0 || this.flightTicks > 60) {
                    slam(level, p);
                    next(Flight.LAND);
                }
            }
            case FLEE -> {
                Vec3 from = this.fleeFrom != null ? this.fleeFrom : position();
                Vec3 away = position().subtract(from).multiply(1, 0, 1);
                away = away.lengthSqr() > 1.0E-4 ? away.normalize() : Vec3.directionFromRotation(0.0F, getYRot());
                double climb = Mth.clamp((ground + 50.0 - getY()) * 0.05, -0.6, 0.9);
                v = away.scale(flySpeed()).add(0.0, climb, 0.0);
                faceTowards(position().add(away));
                if (this.flightTicks > 320 || position().subtract(from).horizontalDistance() >= FLEE_DISTANCE) {
                    setTarget(null);        // (that far away, he forgets whoever he fled from)
                    next(Flight.LAND);
                }
            }
            case CHASE -> {
                ShindenEntity plane = this.chased;
                if (this.flightTicks % 5 == 0 && !isNoAi()) {
                    // Godzilla Minus Zero near: he leaves the plane and comes down for him (Rivals)
                    LivingEntity rival = Rivals.nearest(level, this);
                    if (rival != null) {
                        setTarget(rival);
                        next(Flight.LAND);
                        break;
                    }
                }
                if (plane == null || !plane.isAlive() || !airborne(plane) || this.flightTicks > PURSUE_TICKS) {
                    next(Flight.LAND);
                    break;
                }
                // after it, flying for a little ahead of where it's going, his body below it so his heads reach it
                Vec3 lead = plane.position().add(plane.getFlightMotion().scale(6.0));
                Vec3 d = lead.subtract(0.0, CHASE_BELOW, 0.0).subtract(position());
                faceTowards(lead);
                v = d.length() > CHASE_SPEED ? d.normalize().scale(CHASE_SPEED) : d;
                if (plane.position().distanceTo(position().add(0.0, CHASE_BELOW, 0.0)) < CHASE_REACH) {
                    bitePlane(level, plane);
                    next(Flight.LAND);
                }
            }
            case VISIT -> {
                // over to a player he's seen on the ground, high up, and down CURIOUS_DISTANCE short of him
                LivingEntity p = target;
                if (p == null || !p.isAlive() || this.flightTicks > 600) {
                    next(Flight.LAND);
                    break;
                }
                Vec3 back = position().subtract(p.position()).multiply(1.0, 0.0, 1.0);
                back = back.lengthSqr() > 1.0E-4 ? back.normalize() : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
                Vec3 spot = p.position().add(back.scale(CURIOUS_DISTANCE));
                Vec3 d = spot.subtract(position()).multiply(1.0, 0.0, 1.0);
                double climb = Mth.clamp((ground + 40.0 - getY()) * 0.05, -0.6, 0.9);
                faceTowards(d.length() > 4.0 ? spot : p.position());
                v = (d.length() > flySpeed() ? d.normalize().scale(flySpeed()) : d).add(0.0, climb, 0.0);
                if (d.length() < 6.0) {
                    next(Flight.LAND);
                }
            }
            case HOVER -> {
                // up to HOVER_ALTITUDE, and there he stays, facing Minus Zero, as he breathes in and fires; down again
                // once his breath is done and AFTER_BREATH_WAIT after (waitsOnBreath)
                GodzillaEntity z = this.hoverFor;
                if (z == null || !z.isAlive() || z.isRemoved() || !waitsOnBreath(z) || this.flightTicks > 600) {
                    this.hoverFor = null;
                    next(Flight.LAND);
                    break;
                }
                double climb = Mth.clamp((ground + HOVER_ALTITUDE - getY()) * 0.2, -0.6, 1.0);
                v = new Vec3(0.0, Math.abs(climb) < 0.02 ? 0.0 : climb, 0.0);
                faceTowards(z.position());
            }
            case CONQUER -> {
                if (this.village == null || this.flightTicks % 5 == 0 && Rivals.nearest(level, this) != null) {
                    next(Flight.LAND);      // (Godzilla Minus Zero near: down he comes for him, and on to it afterwards)
                    break;
                }
                Vec3 to = Vec3.atBottomCenterOf(this.village).subtract(position()).multiply(1.0, 0.0, 1.0);
                double d = to.length();
                if (d < (this.called ? Config.COPPER_PYRAMID_DISTANCE.get() : CONQUEST_LANDS)) {
                    arriveAtVillage(level);
                    next(Flight.LAND);
                    break;
                }
                if (d < 200.0) {
                    alarmVillage(level);
                }
                Vec3 way = to.scale(1.0 / d);
                if (!level.isPositionEntityTicking(BlockPos.containing(position().add(way.scale(24.0))))) {
                    KingGhidorahConquest.carry(level, this);     // (out of where anything's simulated: on from there in the world's record)
                    return;
                }
                faceTowards(position().add(way.scale(20.0)));
                v = way.scale(flySpeed()).add(0.0, Mth.clamp((ground + CONQUEST_ALTITUDE - getY()) * 0.05, -0.6, 0.9), 0.0);
            }
            case FLY_BACK -> {
                // his wings beating him backwards, his faces on whoever he's backing off from, till he's far enough
                double left = this.gFlyBackFor - position().subtract(this.gFlyBackFrom).dot(this.gFlyBackAlong);
                double climb = Mth.clamp((ground + FLY_BACK_ALTITUDE - getY()) * 0.1, -0.6, 0.9);
                faceTowards(this.gFlyBackFoe != null && this.gFlyBackFoe.isAlive() ? this.gFlyBackFoe.position()
                        : position().subtract(this.gFlyBackAlong.scale(20.0)));
                if (left < 0.5 || this.flightTicks > 300) {
                    next(Flight.LAND);
                    break;
                }
                // (hovering till the world behind him is loaded and running: else he'd fly out of it and stop dead)
                boolean on = level.isPositionEntityTicking(BlockPos.containing(position().add(this.gFlyBackAlong.scale(16.0))));
                v = on ? this.gFlyBackAlong.scale(Math.min(left, flySpeed() * FLY_BACK_PACE)).add(0.0, climb, 0.0) : new Vec3(0.0, climb, 0.0);
            }
            case CIRCLE -> {
                if (this.flightTicks % 5 == 0 && !isNoAi() && Rivals.nearest(level, this) != null) {
                    next(Flight.LAND);      // (Godzilla Minus Zero: down to him, whatever's left of the village)
                    break;
                }
                v = circle(level, ground);
            }
            case PASS -> v = pass(level, action, ground);
            case CROSS -> v = cross(level, ground);
            case LAND -> {
                v = new Vec3(0.0, getY() - ground > 6.0 ? -1.4 : -0.5, 0.0);
                if (this.droppedOff && getY() - ground > 6.0) {
                    // (what he slammed lies right below: he beats back, clear of it, as he comes down, still facing it)
                    v = v.subtract(Vec3.directionFromRotation(0.0F, getYRot()).scale(SLAM_BACK_OFF));
                }
                if (getY() + v.y <= ground) {
                    this.droppedOff = false;
                    setPos(getX(), ground, getZ());
                    setFlying(false);
                    setDeltaMovement(Vec3.ZERO);
                    ejectPassengers();
                    this.prey = null;
                    this.chased = null;
                    this.raiding = false;
                    sound(level, position(), ModSounds.KING_GHIDORAH_HEAVY_LANDING.get(), 18.0F, 1.0F);
                    stopFlyingSound(level);
                    ModNetwork.shake(level, position(), 90.0, 1.2F, 1.0F);
                    if (action == ACTION_G_FLY_BACK && this.flyBackOnly) {
                        endAction();
                        return;
                    }
                    if (action == ACTION_G_FLY_BACK) {
                        // (far enough back: on his feet, and it begins)
                        endAction();
                        this.gDescending = true;
                        this.gDescendTicks = 0;
                        return;
                    }
                    // coming down out of the sky, all his weight: a ditch driven into the ground under him
                    dig(level, LANDING_DITCH_FLOOR, LANDING_DITCH_RADIUS, LANDING_DITCH_DEPTH, 1.2);
                    endAction();
                    return;
                }
                if (this.flightTicks > 200) {
                    setPos(getX(), ground, getZ());       // (somehow still up: down he comes)
                }
            }
        }
        boolean overGodzilla = this.flight == Flight.APPROACH && this.prey instanceof GodzillaEntity;
        if (this.flight != Flight.ASCEND && this.flight != Flight.DIVE && this.flight != Flight.LAND && !overGodzilla && v.y > -0.6) {
            // (no higher than all of him's under the clouds; seizing Godzilla, who's taller than that leaves room for, and
            // carrying him up, he has to go as high as he has to)
            double top = this.storm.ceiling(level, ground);
            v = new Vec3(v.x, Math.min(v.y, Mth.clamp((top - getY()) * 0.2, -0.6, 1.2)), v.z);
        }
        setDeltaMovement(v);       // (the game moves him by it next tick: he flies through whatever's below, noPhysics)
    }

    /** Down: his wingbeats stop with him (the sound would otherwise run on for up to 8 s), for those in earshot. */
    void stopFlyingSound(ServerLevel level) {
        ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(ModSounds.KING_GHIDORAH_FLYING.getId(), SoundSource.HOSTILE);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 400.0 * 400.0) {
                player.connection.send(stop);
            }
        }
    }

    private void next(Flight phase) {
        this.flight = phase;
        this.flightTicks = 0;
    }

    /** Keep hold of what he's carrying (a player can't wriggle free by sneaking). */
    private void regrip(@Nullable LivingEntity p) {
        if (p != null && p.isAlive() && p.getVehicle() != this && p.distanceTo(this) < 20.0 + p.getBbHeight()) {
            p.startRiding(this, true);
        }
    }

    /** How fast he beats back as he comes down after a slam (blocks a tick), and whether he's to. */
    private static final double SLAM_BACK_OFF = 0.7;
    private boolean droppedOff;

    /**
     * Let go of, it's where his talons had it. (The game's own way is to put a rider who gets off on top of what it rode:
     * Minus Zero, slammed, was up above his heads again, and sank down from there.)
     */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        double floor = isFlying() ? groundBelow() : getY();
        return new Vec3(passenger.getX(), Math.max(passenger.getY(), floor), passenger.getZ());
    }

    /** At the bottom of his dive he lets go: what he carried is dashed into the ground. */
    private void slam(ServerLevel level, @Nullable LivingEntity p) {
        Vec3 at = position();
        if (p != null && p.isAlive()) {
            p.stopRiding();
            at = p.position();
            this.droppedOff = true;
            if (p instanceof GodzillaEntity godzilla) {
                godzilla.hurlDown();
            }
            p.setDeltaMovement(0.0, -2.5, 0.0);
            p.hurtMarked = true;
            p.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        this.slammed = true;
        this.entityData.set(DATA_CARRYING, false);
        level.explode(this, at.x, at.y, at.z, 5.0F, Level.ExplosionInteraction.NONE);
        level.playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_STOMP.get(), SoundSource.HOSTILE, 16.0F, 0.5F);
        ModNetwork.shake(level, at, 100.0, 2.0F, 1.5F);
        for (LivingEntity e : victims(level, new AABB(at, at).inflate(12.0, 6.0, 12.0))) {
            if (e != p) {
                strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.25F, e.position().subtract(at), 1.5, 0.8);
            }
        }
    }

    /** For the game tests' messages: where he is in his flight. */
    public String flightState() {
        return "flying " + isFlying() + ", action " + getAction() + ", " + this.flight + " " + this.flightTicks + " ticks, ground "
                + groundBelow() + ", facing " + getYRot() + ", at " + position();
    }

    /** Whether his last dive slammed what he carried into the ground (game tests). */
    public boolean hasSlammed() {
        return this.slammed;
    }

    /** The players he's looked over already (or who've hurt him): he goes straight for them. (Saved.) */
    private final java.util.Set<UUID> inspected = new java.util.HashSet<>();
    @Nullable
    private UUID curiousOf;
    private int curiousTicks;

    /** Whether he's curious about {@code player}: on the ground, not yet looked over, never having hurt him. */
    public boolean curiousAbout(Player player) {
        return !this.inspected.contains(player.getUUID()) && !player.isFallFlying() && !player.getAbilities().flying
                && player.getY() - level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(player.getX()), Mth.floor(player.getZ())) < 6.0
                && airbornePlane(player) == null;
    }

    /** His left head looking {@code player} over (null: not). */
    void setCurious(@Nullable Player player) {
        UUID id = player == null ? null : player.getUUID();
        if (id == null || !id.equals(this.curiousOf)) {
            this.curiousTicks = 0;
        }
        this.curiousOf = id;
        this.entityData.set(DATA_CURIOUS, player == null ? -1 : player.getId());
    }

    /** (client: KingGhidorahModel's smoothing of his left head's curious look) */
    public float stareBlend;
    public float stareTime;
    public float stareYaw;
    public float starePitch;

    /** The player his left head is looking over, curious (entity id), or -1 (the client: KingGhidorahModel). */
    public int curiousOf() {
        return this.entityData.get(DATA_CURIOUS);
    }

    /** For the game tests: whether he's looked {@code player} over already. */
    public boolean hasInspected(Player player) {
        return this.inspected.contains(player.getUUID());
    }

    /** For the game tests and the harness: how long his left head's been looking a player over (ticks). */
    public int curiousTicks() {
        return this.curiousTicks;
    }

    /** How long he still waits after Godzilla's breath is done (ticks) before he's at him again. */
    public static final int AFTER_BREATH_WAIT = 3 * 20;
    private int breathHold;

    /** Whether he waits on {@code godzilla}'s breath: while it charges and fires, and AFTER_BREATH_WAIT after. */
    public boolean waitsOnBreath(GodzillaEntity godzilla) {
        int c = godzilla.getChargeTicks();
        if (godzilla.isCharging() && c >= 0 && c < godzilla.beamEndTick()) {
            this.breathHold = AFTER_BREATH_WAIT;
            return true;
        }
        if (this.breathHold > 0) {
            this.breathHold--;
            return true;
        }
        return false;
    }

    /** The Godzilla he's met last; whether his roar at him is still to come; and when he met him (tickCount). */
    @Nullable
    private UUID greeted;
    private boolean greetingOwed;
    private int greetedAt = -GREETING;
    /** Having met a Godzilla, no beams, lift or talons for this long (ticks). */
    private static final int GREETING = 15 * 20;

    /** The first sight of {@code godzilla}: they roar at each other, and that's all for now. */
    private void greet(GodzillaEntity godzilla) {
        this.greeted = godzilla.getUUID();
        if (godzilla.breathedAt(this)) {
            return;         // (they've met)
        }
        this.greetingOwed = true;
        this.greetedAt = this.tickCount;
        this.liftCooldown = Math.max(this.liftCooldown, GREETING);
        this.beamCooldown = Math.max(this.beamCooldown, GREETING);
        this.grabCooldown = Math.max(this.grabCooldown, GREETING);
        this.razeCooldown = Math.max(this.razeCooldown, GREETING);     // (nor a building thrown at him)
        godzilla.roarBackAt(this);
    }

    /** Whether they're still roaring at each other on meeting: nobody's attacked yet. */
    private boolean isGreeting(GodzillaEntity godzilla) {
        // (not greeted yet: his goals tick before customServerAiStep, which does it)
        return !godzilla.getUUID().equals(this.greeted)
                || this.tickCount - this.greetedAt < GREETING && (this.greetingOwed || godzilla.isRoaring());
    }

    /** How long he puts up with Minus Zero neither roaring at him nor charging, waiting for his first breath: 45 s. */
    public static final int FIRST_BREATH_PATIENCE = 45 * 20;
    /** Minus Zero he's done waiting for: struck by him, or out of patience with him. */
    @Nullable
    private UUID openingOver;
    private int openingWait;

    /**
     * Whether he holds off {@code godzilla}, Minus Zero, met for the first time: till he's roared, charged and fired his
     * breath at him ({@link GodzillaEntity#breathedAt}), or has struck him some other way, or doesn't get round to it.
     */
    public boolean awaitsFirstBreath(GodzillaEntity godzilla) {
        if (!(godzilla instanceof GodzillaMinusZeroEntity) || godzilla.isNoAi() || godzilla.breathedAt(this)
                || godzilla.getUUID().equals(this.openingOver)) {
            return false;
        }
        if (godzilla.isRoaring() || godzilla.isCharging()) {
            this.openingWait = 0;
        } else if (++this.openingWait > FIRST_BREATH_PATIENCE) {
            this.openingWait = 0;
            this.openingOver = godzilla.getUUID();
            return false;
        }
        return true;
    }

    /** For the game tests: how long he still waits after Godzilla's breath (ticks). */
    public int breathHold() {
        return this.breathHold;
    }

    /** The Godzilla whose opening breath he's up in the air for (Flight.HOVER). */
    @Nullable
    private GodzillaEntity hoverFor;

    /**
     * Up off the ground as {@code godzilla} (Minus Zero) breathes in for his opening breath at him, there to hang as he
     * fires (Flight.HOVER).
     */
    public void startHover(GodzillaEntity godzilla) {
        this.hoverFor = godzilla;
        beginFlight(ACTION_HOVER);
    }

    /** Whether he's up in the air for Minus Zero's opening breath (taking off, hanging there, or coming down after). */
    public boolean isHovering() {
        return getAction() == ACTION_HOVER;
    }

    /** Off to have a look at a player he's seen far off on the ground: flying over (Flight.VISIT). */
    public void startVisit() {
        beginFlight(ACTION_VISIT);
    }

    // ------------------------------------------------------------------ the nearest village, destroyed (0.2.0)

    /** How high he flies there, how near its middle he comes down, and how far off he'd rather fly than walk. */
    static final double CONQUEST_ALTITUDE = 55.0;
    private static final double CONQUEST_LANDS = 56.0;
    private static final double CONQUEST_WALKS = 76.0;
    /** His anti-gravity beams' nearest: what they lift's clear of him. */
    private static final double LIFTS_FROM = 30.0;
    /** How far from Godzilla he has to be to throw a building at him. */
    private static final double THROWS_AT = 30.0;
    /** A village he's destroyed is left alone, and whatever's this near it. */
    private static final double RAZED_RADIUS = 160.0;
    /** How far from its middle its villagers and buildings are his to destroy. */
    private static final int VILLAGE_RADIUS = 72;

    /** Risen, he's making for the nearest village to destroy it, or is there destroying it. (Saved, with where.) */
    private boolean conquering;
    @Nullable
    private BlockPos village;
    @Nullable
    private String villageName;
    /** How long he waits before he looks for it (ticks). */
    private int leavesAfter = 40;
    private boolean atVillage;
    private boolean alarmed;
    private int conquestTicks;
    /** What's left of it to knock down (null: not looked over yet), and which he's at, how long. */
    @Nullable
    private List<BlockPos> toRaze;
    @Nullable
    private BlockPos razing;
    private int razingTicks;

    /** Off to the nearest village, to destroy it: its villagers and its buildings (kingGhidorahDestroysNearestVillage). */
    public void seekVillage() {
        if (Config.KING_GHIDORAH_RAZES_VILLAGE.get() && !this.called) {
            setOutAfresh();
        }
    }

    private void setOutAfresh() {
        this.conquering = true;
        this.conquestTicks = 0;
        this.village = null;
        this.villageName = null;
        this.atVillage = false;
        this.alarmed = false;
        this.toRaze = null;
        this.razing = null;
        this.sideTrip = false;
        this.looking = 0;
        this.leavesAfter = 40;
    }

    /** It's a copper pyramid he's making for, not a village: he only comes down by it. (Saved.) */
    private boolean called;

    /** A copper pyramid's calling him: there he goes, from wherever he is (whoever he's fighting first). */
    public void comeTo(ServerLevel level, BlockPos pyramid) {
        setOutAfresh();
        this.village = pyramid;
        this.called = true;
        if (this.raiding) {
            next(Flight.LAND);
        }
        this.storm.redirect(level, pyramid);
    }

    public boolean isCalled() {
        return this.called;
    }

    /** ...the same, of one who's out of the world: {@code king} as he was saved. */
    public static void comeTo(CompoundTag king, BlockPos pyramid) {
        king.putBoolean("Called", true);
        king.putBoolean("Conquering", true);
        king.putBoolean("AtVillage", false);
        king.putBoolean("SideTrip", false);
        king.putLong("Village", pyramid.asLong());
        king.remove("VillageName");
    }

    /** ...or to a village there (game tests). */
    public void seekVillage(BlockPos at) {
        seekVillage();
        this.village = at;
    }

    /** (By hand, or as his entrance begins over again) no village on his mind, and none he's destroyed. */
    void forgetVillages() {
        endConquest();
        this.village = null;
        this.atVillage = false;
        this.razed.clear();
    }

    /** The nearest village he hasn't destroyed, looked for here and now (/godzilla ghidorah village): null, there's none. */
    @Nullable
    public BlockPos findVillage(ServerLevel level) {
        if (this.conquering && this.village != null && !this.sideTrip) {
            return this.village;
        }
        boolean was = this.conquering;
        this.conquering = true;
        this.village = null;
        this.looking = 0;
        this.nearestLaidOut = null;
        for (int i = 0; i < 40 && this.conquering && this.village == null; i++) {
            chooseVillage(level);
        }
        BlockPos found = this.village;
        this.village = null;
        if (was) {
            endConquest();
        }
        this.conquering = false;
        return found;
    }

    /** ...and he's to leave for it, whoever he was after. */
    @Nullable
    public BlockPos goToVillage(ServerLevel level) {
        BlockPos at = findVillage(level);
        if (at == null) {
            return null;
        }
        this.conquering = true;
        this.conquestTicks = 0;
        this.village = at;
        this.villageName = null;
        this.atVillage = false;
        this.alarmed = false;
        this.toRaze = null;
        this.razing = null;
        this.sideTrip = false;
        setTarget(null);
        return at;
    }

    /** ...and he's at it at once, if he's there; or on his way there, in plain sight. */
    @Nullable
    public BlockPos attackVillage(ServerLevel level) {
        BlockPos at = goToVillage(level);
        if (at != null && !this.storm.active() && !isFlying()) {
            if (Structures.flat(at, blockPosition()) > CONQUEST_WALKS * CONQUEST_WALKS) {
                beginFlight(ACTION_CONQUER);
            } else {
                arriveAtVillage(level);
            }
        }
        return at;
    }

    /** Up over the village he's destroying, now. False: he isn't at one, on foot, with nobody to fight. */
    public boolean raidNow(ServerLevel level) {
        if (!this.conquering || !this.atVillage || isFlying() || this.storm.active()) {
            return false;
        }
        if (this.toRaze == null) {
            surveyVillage(level);
        }
        setTarget(null);
        return startRaid(level);
    }

    /** What's playing on him, by name (/godzilla ghidorah debug). */
    public String animationNow() {
        KingGhidorahStormScript.Playing now = this.storm.playing(0.0F);
        if (now != null) {
            return now.clip().name().toLowerCase(java.util.Locale.ROOT);
        }
        RawAnimation clip = actionClip(getAction(), isFlying());
        if (clip != null && !clip.getAnimationStages().isEmpty()) {
            return clip.getAnimationStages().get(0).animationName().replace("animation.king_ghidorah.", "");
        }
        return isFlying() ? "flying" : getDeltaMovement().horizontalDistanceSqr() > 1.0E-3 ? "walk" : "idle";
    }

    /** Put in the world by hand, and his entrance begun already: he isn't to rise out of the ground on top of it. */
    public void enterNow() {
        this.wantsEntrance = false;
        this.entranceDone = true;
    }

    /** For the game tests' messages: how far he's got with it. */
    public String conquestState() {
        return "conquering " + this.conquering + ", village " + this.village + ", there " + this.atVillage + ", " + this.conquestTicks
                + " ticks, left to raze " + this.toRaze;
    }

    public boolean isConquering() {
        return this.conquering;
    }

    /** The village he's after (null: none, or not chosen yet). */
    @Nullable
    public BlockPos conquestVillage() {
        return this.village;
    }

    public boolean atVillage() {
        return this.atVillage;
    }

    private void endConquest() {
        this.conquering = false;
        this.sideTrip = false;
        this.called = false;
        this.toRaze = null;
        this.razing = null;
    }

    /** Just something built that he's seen, not a village he was making for: it's destroyed, and he's himself again. */
    private boolean sideTrip;
    /** The villages he's destroyed since he rose: he goes on to the next from each. */
    private final List<BlockPos> razed = new ArrayList<>();
    /** What he couldn't bring down (somebody's claim, say): left alone. */
    private final List<BlockPos> leftStanding = new ArrayList<>();
    /** How far he's got with looking for the next village ({@link #chooseVillage}), and the nearest found so far. */
    private int looking;
    @Nullable
    private BlockPos nearestLaidOut;

    /** The villages he's destroyed so far (the game tests). */
    public List<BlockPos> razedVillages() {
        return List.copyOf(this.razed);
    }

    private boolean isRazed(BlockPos at) {
        return Config.STORM_REMEMBERS.get() && this.razed.stream().anyMatch(p -> Structures.flat(p, at) < RAZED_RADIUS * RAZED_RADIUS);
    }

    private boolean leavesStanding(BlockPos at) {
        return this.leftStanding.stream().anyMatch(p -> Structures.flat(p, at) < 12.0 * 12.0);
    }

    /** Nobody to hunt, nothing to do: anything built that he can see from where he is, he goes and destroys. */
    private void lookForStructures(ServerLevel level) {
        if (isNoAi() || isBusy() || isFlying() || inEntrance() || isTransformingToG() || !liftsBuildings() || this.walkTarget != null
                || this.beatenRival != null || isToMaul() || !Config.KING_GHIDORAH_DESTROYS_STRUCTURES.get() || !breaksBlocks(level)) {
            return;
        }
        BlockPos at = Structures.nearest(level, blockPosition(), 0.0, SEES_BUILDINGS, p -> leavesStanding(p) || isRazed(p));
        if (at != null) {
            this.conquering = true;
            this.sideTrip = true;
            this.conquestTicks = 0;
            this.village = at;
            this.villageName = null;
            this.atVillage = false;
            this.alarmed = false;
            this.toRaze = null;
            this.razing = null;
        }
    }

    /** Each tick of it, on the ground and at nothing else: choosing the village, setting off, his next victim, its end. */
    private void conquestTick(ServerLevel level) {
        if (isBusy() || isFlying() || isTransformingToG() || inEntrance() || getTarget() instanceof GodzillaEntity || this.storm.justRisen()) {
            return;
        }
        this.conquestTicks++;
        if (this.village == null) {
            // (a moment, risen; a good while, done with the last; then off)
            if (this.conquestTicks >= this.leavesAfter) {
                chooseVillage(level);
            }
            return;
        }
        if (this.called) {
            if (position().subtract(Vec3.atBottomCenterOf(this.village)).horizontalDistance() < Config.COPPER_PYRAMID_DISTANCE.get() + 40.0) {
                endConquest();              // (here he is; and after a while, the next village)
                seekVillage();
                this.leavesAfter = Math.max(40, this.storm.delay(level));
                return;
            }
            this.atVillage = false;         // (he'd been on his way down somewhere else)
        }
        lookOutForPlayers(level);
        LivingEntity target = getTarget();
        if (!this.atVillage) {
            if (target == null || Config.STORM_TRAVEL_IN_COMBAT.get() && !this.sideTrip) {
                if (position().subtract(Vec3.atBottomCenterOf(this.village)).horizontalDistance() > CONQUEST_WALKS) {
                    if (this.sideTrip || !this.storm.travelsHidden()) {
                        beginFlight(ACTION_CONQUER);
                    } else if (this.storm.canHide(level)) {
                        this.storm.depart(level, this.village);
                    }
                } else {
                    arriveAtVillage(level);
                }
            }
            return;
        }
        if (this.toRaze == null) {
            surveyVillage(level);
        }
        boolean busyWithSomebody = target instanceof Player || this.sawPlayer && target != null;
        if (this.razeCooldown <= 0 && (!busyWithSomebody || !this.liftedHere) && liftsBuildings() && breaksBlocks(level)) {
            // the moment he's there, and again as soon as he can: his anti-gravity beams, where there's most of it to lift
            BlockPos at = mostOfIt(level);
            if (at != null) {
                this.liftedHere = true;
                startLiftAt(at);
                return;
            }
        }
        if (this.conquestTicks % 400 == 0) {
            this.alarmed = false;
            alarmVillage(level);
        }
        if (!busyWithSomebody && !this.sideTrip && this.conquestTicks >= this.raidAt && startRaid(level)) {
            return;
        }
        if (target != null) {
            this.emptyChecks = 0;
        } else if (this.conquestTicks % 10 == 0) {
            this.toRaze.removeIf(p -> isDown(level, p));
            // (its villagers, and the iron golems that guard them)
            LivingEntity nearest = null;
            for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.village).inflate(VILLAGE_RADIUS, 48.0, VILLAGE_RADIUS),
                    e -> e instanceof AbstractVillager || e instanceof IronGolem)) {
                if (v.isAlive() && isValidTarget(v) && (nearest == null || v.distanceToSqr(this) < nearest.distanceToSqr(this))) {
                    nearest = v;
                }
            }
            if (nearest != null) {
                this.emptyChecks = 0;
                setTarget(nearest);
            } else if (!this.sideTrip && ++this.emptyChecks >= EMPTY_CHECKS && (this.liftedHere || this.conquestTicks > 400)) {
                villageDestroyed();         // (his beams have been at it, and there's no villager left: on to the next)
            } else if (this.toRaze.isEmpty()) {
                List<BlockPos> more = buildingsOf(level);
                if (more.isEmpty()) {
                    villageDestroyed();     // (nobody and nothing left of it: on to the next)
                } else {
                    this.toRaze = more;     // (what's come to light behind what stood before it)
                }
            }
        }
        if (this.conquestTicks > Config.VILLAGE_MAX_SECONDS.get() * 20) {
            villageDestroyed();
        }
    }

    /** Looked for villagers this many times running, every half second, and found none (time to see a player who's there first). */
    private static final int EMPTY_CHECKS = 4;
    private int emptyChecks;

    /** How far off he notices a player as he destroys something (blocks), and how long out of his sight till he goes back to it (ticks). */
    private static final double NOTICES_PLAYERS = 96.0;
    private static final int FORGETS_PLAYERS = 160;
    /** He's seen a player here: then they and the villagers come before what's built, till there are none of them left. */
    private boolean sawPlayer;
    /** His anti-gravity beams have been at it here: they come first, whoever's there. */
    private boolean liftedHere;
    private int sawPlayerAt;

    /**
     * In the middle of destroying a village, or anything else built: a player he can see is what he's after from then on, not the buildings; then
     * the villagers; then the rest of it. (Godzilla Minus Zero comes before any of them: aiStep, Rivals.)
     */
    private void lookOutForPlayers(ServerLevel level) {
        if (!this.atVillage) {
            this.sawPlayer = false;
            this.liftedHere = false;
            return;
        }
        if (this.tickCount % 5 != 0) {
            return;
        }
        if (getTarget() instanceof Player after) {
            if (hasLineOfSight(after)) {
                this.sawPlayerAt = this.tickCount;
            } else if (this.tickCount - this.sawPlayerAt > FORGETS_PLAYERS) {
                setTarget(null);
            }
            return;
        }
        Player nearest = null;
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(NOTICES_PLAYERS))) {
            double d = p.distanceToSqr(this);
            if (d < NOTICES_PLAYERS * NOTICES_PLAYERS && p.isAlive() && isValidTarget(p) && (nearest == null || d < nearest.distanceToSqr(this)) && hasLineOfSight(p)) {
                nearest = p;
            }
        }
        if (nearest != null) {
            this.sawPlayer = true;
            this.sawPlayerAt = this.tickCount;
            this.inspected.add(nearest.getUUID());      // (no looking him over first: he's at war here)
            setTarget(nearest);
        }
    }

    /** Done with this one: the next village, if he set out to destroy them; else he's himself again. */
    private void villageDestroyed() {
        if (this.sideTrip || this.village == null) {
            endConquest();
            return;
        }
        this.razed.add(this.village);
        this.leavesAfter = level() instanceof ServerLevel level ? Math.max(40, this.storm.delay(level)) : 40;
        this.village = null;
        this.villageName = null;
        this.atVillage = false;
        this.alarmed = false;
        this.toRaze = null;
        this.razing = null;
        this.conquestTicks = 0;
        this.looking = 0;
        this.nearestLaidOut = null;
    }

    /** (nothing standing there, he tears up the street once) */
    private boolean streetLifted;

    /** Where in the village his anti-gravity beams take the most with them: near enough, and not on top of himself. */
    @Nullable
    private BlockPos mostOfIt(ServerLevel level) {
        if (this.byHeart) {
            if (this.streetLifted) {
                return null;
            }
            this.streetLifted = true;
        }
        double reach = Config.ANTI_GRAVITY_RADIUS.get();
        BlockPos best = null;
        int bestN = 0;
        for (BlockPos p : this.toRaze) {
            double d = Math.sqrt(Structures.flat(p, blockPosition()));
            if (d < LIFTS_FROM || d > SEES_BUILDINGS || !level.isLoaded(p) || isDown(level, p)) {
                continue;
            }
            int n = 0;
            for (BlockPos q : this.toRaze) {
                n += Structures.flat(p, q) < reach * reach ? 1 : 0;
            }
            if (n > bestN) {
                bestN = n;
                best = p;
            }
        }
        return best;
    }

    /** How far off the ring of places is that he looks for the next village from (blocks), each time round, and how many. */
    private static final int[] LOOKS_FROM = {640, 1300};
    private static final int LOOKS = 8;

    /**
     * The nearest village or registered settlement to him that he hasn't destroyed; or, with none that counts as one near,
     * or a villager living a good way nearer than it, that nearest villager's home; or the nearest village the world's
     * laid out (as /locate finds it: from round about too, one place a tick, the nearest being one he's done with). With
     * none anywhere, he's done.
     */
    private void chooseVillage(ServerLevel level) {
        int range = Config.KING_GHIDORAH_VILLAGE_SEARCH.get();
        if (this.looking == 0) {
            SettlementFinder.Found f = SettlementFinder.nearest(level, blockPosition(), range, false, EncounterData.get(level.getServer()), this::isRazed);
            AbstractVillager v = level.getNearestEntity(level.getEntitiesOfClass(AbstractVillager.class, getBoundingBox().inflate(128.0, 64.0, 128.0),
                            e -> !isRazed(e.blockPosition())),
                    TargetingConditions.forNonCombat().ignoreLineOfSight().ignoreInvisibilityTesting().range(200.0), this, getX(), getY(), getZ());
            // (a villager a good way nearer than that village, not one of its own: that one's home first)
            if (f != null && (v == null || v.position().subtract(position()).horizontalDistance()
                    > Vec3.atBottomCenterOf(f.center()).subtract(position()).horizontalDistance() - VILLAGE_RADIUS * 1.5)) {
                makeFor(f.center(), f.name());
                return;
            }
            if (v != null) {
                makeFor(v.blockPosition(), null);
                return;
            }
        }
        BlockPos from = blockPosition();
        if (this.looking > 0) {
            double a = Mth.TWO_PI * ((this.looking - 1) % LOOKS) / LOOKS;
            int out = LOOKS_FROM[(this.looking - 1) / LOOKS];
            from = from.offset((int) (Math.cos(a) * out), 0, (int) (Math.sin(a) * out));
        }
        BlockPos laidOut = SettlementFinder.locate(level, from, range);
        boolean fresh = laidOut != null && !isRazed(laidOut) && Structures.flat(laidOut, blockPosition()) <= (double) range * range;
        if (fresh && (this.nearestLaidOut == null || Structures.flat(laidOut, blockPosition()) < Structures.flat(this.nearestLaidOut, blockPosition()))) {
            this.nearestLaidOut = laidOut;
        }
        boolean nowhere = this.looking == 0 && laidOut == null;         // (none that far off at all)
        if (this.nearestLaidOut != null && this.looking % LOOKS == 0) {
            makeFor(this.nearestLaidOut, null);
        } else if (nowhere || ++this.looking > LOOKS_FROM.length * LOOKS) {
            endConquest();
        }
    }

    private void makeFor(BlockPos at, @Nullable String name) {
        this.village = at;
        this.villageName = name;
        this.looking = 0;
        this.nearestLaidOut = null;
    }

    void arriveAtVillage(ServerLevel level) {
        alarmVillage(level);
        this.razeCooldown = 0;          // (his anti-gravity beams at once)
        this.streetLifted = false;
        this.liftedHere = false;
        this.emptyChecks = 0;
        this.sawPlayer = false;
        this.atVillage = true;
        this.conquestTicks = 1;
        this.raidAt = RAID_AFTER;
        if (this.villageName != null) {
            Settlements data = Settlements.get(level.getServer());
            Settlements.Settlement s = data.find(this.villageName);
            if (s != null) {
                data.invaded(s, level.getGameTime());
            }
        }
    }

    /** Its sirens, its villagers running for shelter (once as he comes, and now and then while he's there). */
    void alarmVillage(ServerLevel level) {
        if (this.alarmed || this.village == null || this.called) {
            return;
        }
        this.alarmed = true;
        Vec3 at = Vec3.atBottomCenterOf(this.village);
        AirRaidSirenBlockEntity.alert(level, this.village, 220);
        KaijuEncounterManager.shelter(level, at, 96.0);
        KaijuEncounterManager.scatter(level, at, position(), 96.0, false);
    }

    /** What there is to knock down: every building of it; or, with nothing standing, its beds, bells and places of work, or all about it. */
    private void surveyVillage(ServerLevel level) {
        this.toRaze = buildingsOf(level);
        if (!this.toRaze.isEmpty() || this.sideTrip) {
            return;
        }
        for (BlockPos p : SettlementFinder.buildings(level, this.village, VILLAGE_RADIUS)) {
            if (this.toRaze.stream().noneMatch(q -> q.distSqr(p) < 25.0)) {       // (one for each building, not each bed)
                this.toRaze.add(p);
            }
        }
        if (this.toRaze.isEmpty()) {
            for (int i = 0; i < 12; i++) {
                double r = i < 4 ? 20.0 : 44.0;
                double a = Mth.TWO_PI * (i < 4 ? i / 4.0 : (i - 4) / 8.0);
                BlockPos p = this.village.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                if (level.isLoaded(p)) {
                    this.toRaze.add(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p).below());
                }
            }
        }
        this.byHeart = true;
    }

    /** Whether what he's to knock down is a list of blocks (nothing stood there), not of buildings. */
    private boolean byHeart;

    /** Every building standing in the village (or round what he's seen), but for what he couldn't bring down. */
    private List<BlockPos> buildingsOf(ServerLevel level) {
        this.byHeart = false;
        List<BlockPos> all = Structures.all(level, this.village, this.sideTrip ? VILLAGE_RADIUS / 2 : VILLAGE_RADIUS, 8.0);
        all.removeIf(this::leavesStanding);
        return all;
    }

    // ------------------------------------------------------------------ over the village: round it, and down on it with his beams

    /** How long he's on foot in a village before he takes to the air over it, and between that and the next time (ticks). */
    private static final int RAID_AFTER = 20 * 20;
    private static final int RAID_EVERY = 45 * 20;
    /** How far out from its middle he circles it, how high over the ground, and how long before each pass over it (ticks). */
    static final double RAID_CIRCLE = 130.0;
    static final double RAID_ALTITUDE = 30.0;
    private static final int RAID_ROUND = 150;
    /**
     * How fast he comes on as he fires (blocks a tick), and how far to either side of its middle his beams rake. (His mouths
     * are 45 blocks over his feet and 36 on ahead of him: so they strike 35 to 55 blocks on from them all the way across, his
     * heads bent down at it, not hanging.)
     */
    private static final double RAID_PACE = 0.38;
    private static final double RAID_RAKE = 48.0;

    /** He's up over the village, his beams' next (or at work); how many passes he's still to make; which way round he goes. */
    private boolean raiding;
    private int passes;
    private int passesMade;
    private int raidAt = RAID_AFTER;
    private int raidRound = 1;
    /** Which way he crosses it, once he's begun to. */
    private Vec3 passAlong = Vec3.ZERO;

    /** Whether he's up over the village he's destroying (circling it, or on a pass over it). */
    public boolean isRaiding() {
        return this.raiding;
    }

    /** How many passes over a village he's made, firing (game tests). */
    public int passesMade() {
        return this.passesMade;
    }

    /** Off the ground and at it from above, if there's enough of it left to be worth it. */
    boolean startRaid(ServerLevel level) {
        this.raidAt = this.conquestTicks + RAID_EVERY;
        if (Config.VILLAGE_AERIAL_PASSES.get() <= 0 || getTarget() instanceof Player || this.village == null || this.toRaze == null || !liftsBuildings() || whoToFight(level) != null
                || Structures.flat(this.village, blockPosition()) > 200.0 * 200.0) {
            return false;
        }
        this.passes = Config.VILLAGE_AERIAL_PASSES.get();
        Vec3 out = position().subtract(Vec3.atBottomCenterOf(this.village));
        Vec3 facing = Vec3.directionFromRotation(0.0F, getYRot());
        this.raidRound = out.x * facing.z - out.z * facing.x >= 0.0 ? 1 : -1;        // (on round it the way he's facing)
        setTarget(null);
        this.lifted = null;
        beginFlight(ACTION_RAID);
        return true;
    }

    /** Whether something's come up that he comes down for: somebody to fight, no village, his AI off. */
    private boolean raidOver(ServerLevel level) {
        if (this.flightTicks % 10 == 1) {
            keepLoaded(level, position());      // (it's a wide circle: he's not to stop dead at the edge of what's running)
        }
        return this.village == null || !this.conquering || this.flightTicks % 5 == 0 && whoToFight(level) != null;
    }

    /** Down out of it, whatever he was at up there. */
    private void endRaid() {
        this.passes = 0;
        if (getAction() != ACTION_RAID) {
            startAction(ACTION_RAID);
        }
        next(Flight.LAND);
    }

    /** Round the village, high over it, banking into the turn; then across it. */
    private Vec3 circle(ServerLevel level, int ground) {
        if (raidOver(level)) {
            endRaid();
            return Vec3.ZERO;
        }
        Vec3 out = position().subtract(Vec3.atBottomCenterOf(this.village)).multiply(1.0, 0.0, 1.0);
        double d = out.length();
        out = d > 1.0 ? out.scale(1.0 / d) : Vec3.directionFromRotation(0.0F, getYRot());
        Vec3 round = new Vec3(-out.z, 0.0, out.x).scale(this.raidRound);
        // (out to his circle, or in to it, as he goes round)
        Vec3 way = round.add(out.scale(Mth.clamp((RAID_CIRCLE - d) * 0.04, -1.2, 1.2))).normalize();
        double climb = Mth.clamp((ground + RAID_ALTITUDE - getY()) * 0.05, -0.6, 0.9);
        if (this.flightTicks >= RAID_ROUND && Math.abs(d - RAID_CIRCLE) < 14.0 || this.flightTicks > RAID_ROUND * 3) {
            if (this.passes <= 0) {
                endRaid();
                return Vec3.ZERO;
            }
            this.passAlong = out.scale(-1.0);
            next(Flight.PASS);
            return way.scale(RAID_PACE).add(0.0, climb, 0.0);
        }
        faceTowards(position().add(way.scale(20.0)));
        return onLoadedGround(level, way) ? way.scale(flySpeed() * 0.8).add(0.0, climb, 0.0) : new Vec3(0.0, climb, 0.0);
    }

    /** At it: turned to it first; then on over it, slowly, his beams raking the ground ahead of him from its near side to its far side. */
    private Vec3 pass(ServerLevel level, int action, int ground) {
        if (raidOver(level) || this.flightTicks > 500) {
            endRaid();
            return Vec3.ZERO;
        }
        double climb = Mth.clamp((ground + RAID_ALTITUDE - getY()) * 0.05, -0.6, 0.9);
        faceTowards(position().add(this.passAlong.scale(20.0)));
        if (action == ACTION_RAID) {
            if (Vec3.directionFromRotation(0.0F, getYRot()).dot(this.passAlong) < 0.97 && this.flightTicks < 80) {
                return this.passAlong.scale(0.15).add(0.0, climb, 0.0);
            }
            setAimPoint(raked(level, 0.0));
            startAction(ACTION_BEAM);       // (his beams, from the air: raiding, he flies on as he fires)
            return this.passAlong.scale(RAID_PACE).add(0.0, climb, 0.0);
        }
        double t = (getActionTicks() - Head.MIDDLE.fireAt) / (double) (beamEndAt(ACTION_BEAM) - Head.MIDDLE.fireAt);
        setAimPoint(getAim().lerp(raked(level, Mth.clamp(t, 0.0, 1.0)), 0.12));
        return onLoadedGround(level, this.passAlong) ? this.passAlong.scale(RAID_PACE).add(0.0, climb, 0.0) : new Vec3(0.0, climb, 0.0);
    }

    /** His beams spent: on over the rest of it, at full speed, to come round again; or, that his last, down at the far side of it. */
    private Vec3 cross(ServerLevel level, int ground) {
        double on = position().subtract(Vec3.atBottomCenterOf(this.village != null ? this.village : blockPosition())).dot(this.passAlong);
        if (raidOver(level) || this.flightTicks > 300 || !onLoadedGround(level, this.passAlong) || this.passes <= 0 && on >= CONQUEST_LANDS) {
            endRaid();
            return Vec3.ZERO;
        }
        if (on >= RAID_CIRCLE - 14.0) {
            next(Flight.CIRCLE);
        }
        faceTowards(position().add(this.passAlong.scale(20.0)));
        double pace = Mth.lerp(StormPlan.smooth(this.flightTicks / 40.0), RAID_PACE, flySpeed());
        return this.passAlong.scale(pace).add(0.0, Mth.clamp((ground + RAID_ALTITUDE - getY()) * 0.05, -0.6, 0.9), 0.0);
    }

    /**
     * Where his beams are to strike, {@code t} of the way through a pass (0 to 1): so far across the village on his line, or
     * the building standing nearest there.
     */
    private Vec3 raked(ServerLevel level, double t) {
        Vec3 there = Vec3.atBottomCenterOf(this.village).add(this.passAlong.scale(RAID_RAKE * (2.0 * t - 1.0)));
        BlockPos at = BlockPos.containing(there);
        BlockPos best = null;
        double nearest = 24.0 * 24.0;
        if (this.toRaze != null) {
            for (BlockPos p : this.toRaze) {
                double d = Structures.flat(p, at);
                if (d < nearest && !isDown(level, p)) {
                    nearest = d;
                    best = p;
                }
            }
        }
        if (best != null) {
            return Vec3.atCenterOf(best);
        }
        double y = level.hasChunkAt(at) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : this.village.getY();
        return new Vec3(there.x, y, there.z);
    }

    /** His beams have died away: that pass is made. */
    private void passDone(ServerLevel level) {
        this.passesMade++;
        this.passes--;
        startAction(ACTION_RAID);
        next(Flight.CROSS);
    }

    /** Whether the world that way's loaded and running (else he'd fly out of it and stop dead). */
    private boolean onLoadedGround(ServerLevel level, Vec3 way) {
        return level.isPositionEntityTicking(BlockPos.containing(position().add(way.scale(20.0))));
    }

    private boolean isDown(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && (this.byHeart ? level.getBlockState(p).isAir() : !Structures.standing(level, p));
    }

    /** Loaded or put back where he's got to, on his way: he flies on (KingGhidorahConquest). */
    void resumeConquest() {
        beginFlight(ACTION_CONQUER);
        this.flight = Flight.CONQUER;
    }

    /**
     * Its villagers dead or not to be found, he knocks down its buildings, the nearest first: his beams from off, his
     * feet on what he's come to, and all he walks through (smashBlocks).
     */
    static class RazeGoal extends Goal {
        private final KingGhidorahEntity g;

        RazeGoal(KingGhidorahEntity ghidorah) {
            this.g = ghidorah;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.g.conquering && this.g.atVillage && this.g.toRaze != null && !this.g.toRaze.isEmpty()
                    && this.g.getTarget() == null && !this.g.isBusy() && !this.g.isFlying();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            KingGhidorahEntity g = this.g;
            if (!(g.level() instanceof ServerLevel level) || g.toRaze == null) {
                return;
            }
            if (g.tickCount % 5 == 0) {
                g.toRaze.removeIf(p -> g.isDown(level, p));       // (gone already)
            }
            if (g.razing == null || !g.toRaze.contains(g.razing) || ++g.razingTicks > 400) {
                if (g.razing != null && g.toRaze.remove(g.razing)) {
                    if (g.leftStanding.size() > 48) {
                        g.leftStanding.remove(0);
                    }
                    g.leftStanding.add(g.razing);       // (it won't come down)
                }
                g.razing = g.toRaze.stream().min(java.util.Comparator.comparingDouble(p -> p.distSqr(g.blockPosition()))).orElse(null);
                g.razingTicks = 0;
                if (g.razing == null) {
                    return;
                }
            }
            Vec3 at = Vec3.atCenterOf(g.razing);
            double d = at.subtract(g.position()).horizontalDistance();
            if (g.beamCooldown <= 0 && d > BEAM_MIN_RANGE && d < BEAM_RANGE) {
                g.faceTowards(at);
                g.startBeam(at);
                return;
            }
            if (d < STOMP_RADIUS * 0.6) {
                if (g.stompCooldown <= 0) {
                    g.startStomp();
                    if (g.byHeart) {
                        g.toRaze.remove(g.razing);
                    }
                }
                return;
            }
            g.getMoveControl().setWantedPosition(at.x, at.y, at.z, 1.0);
        }
    }

    protected void faceTowards(Vec3 point) {
        faceTowards(point, 0);
    }

    /** The same, faster if he must to be round to it {@code within} so many ticks (0 or less: at his own pace). */
    private void faceTowards(Vec3 point, int within) {
        double dx = point.x - getX();
        double dz = point.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) {
            return;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float rate = Math.max(turnRate(), within > 0 ? Math.abs(Mth.wrapDegrees(yaw - getYRot())) / within : 0.0F);
        float turned = Mth.approachDegrees(getYRot(), yaw, rate);
        setYRot(turned);
        this.yBodyRot = turned;
        this.yHeadRot = turned;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        // held in his talons, hanging below him
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        move.accept(passenger, getX() + fwd.x * 2.0, getY() - passenger.getBbHeight() + 1.5, getZ() + fwd.z * 2.0);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;     // (what he carries doesn't steer him)
    }

    // ------------------------------------------------------------------ walking through things

    private void smashBlocks(ServerLevel level) {
        smashBlocks(level, Vec3.directionFromRotation(0.0F, getYRot()));
    }

    /** ...going this way (he may be driven backwards: knockBack). */
    private void smashBlocks(ServerLevel level, Vec3 forward) {
        if (!breaksBlocks(level)) {
            return;
        }
        // (as high as he's solid: any lower and what's left of a tower's top would hold him up)
        AABB box = getBoundingBox().expandTowards(forward.x * 4.0, 0.0, forward.z * 4.0).inflate(1.0, 0.0, 1.0);
        Destruction.trample(level, this, box, Mth.floor(box.maxY), false, 700, null);
    }

    /** Stride to a point and stop there (the harness; with nothing to hunt). */
    public void walkTo(@Nullable Vec3 at) {
        this.walkTarget = at;
    }

    // ------------------------------------------------------------------ damage, death

    /**
     * Minus Zero's durability: only naval mines hurt him (onlyHurtByNavalMines), /kill and the void aside; nothing
     * does while he rises out of the ground, nor another King Ghidorah.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (inEntrance() || source.getEntity() instanceof KingGhidorahEntity || isTransformingToG() || this.scene.on()) {
            return false;       // (rising out of the ground, or turning into G-Ghidorah, or in a scene with Godzilla: nothing hurts him)
        }
        if (!level().isClientSide && canTransformToG()) {
            // (0.2.0) brought down to his threshold: he turns into G-Ghidorah. However hard the blow, it takes him no
            // lower than that (it can't kill him first)
            float floor = (float) (getMaxHealth() * Config.G_TRANSFORM_THRESHOLD.get());
            float before = getHealth();
            boolean hit = hurtBody(source, amount);
            if (hit && getHealth() <= floor) {
                setHealth(Math.max(Math.min(before, floor), 1.0F));
                this.dead = false;
                startGTransform(source.getEntity());
            }
            return hit;
        }
        return hurtBody(source, amount);
    }

    /** (A blow that would kill him, with the transformation still to come, is cheated here: GGhidorahEntity too.) */
    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isRemoved() && canTransformToG() && Config.G_TRANSFORM_THRESHOLD.get() > 0.0
                && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // (a killing blow before his threshold could stop it: he's held at it, and transforms)
            setHealth((float) Math.max(1.0, getMaxHealth() * Config.G_TRANSFORM_THRESHOLD.get()));
            startGTransform(source.getEntity());
            return;
        }
        dieForReal(source);
    }

    private boolean hurtBody(DamageSource source, float amount) {
        boolean hit = hurtHim(source, amount);
        if (hit) {
            this.storm.struck(source);
        }
        return hit;
    }

    private boolean hurtHim(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player attacker) {
            this.inspected.add(attacker.getUUID());       // (hurt by him: no looking him over, he goes for him)
            if (attacker.getUUID().equals(this.curiousOf)) {
                setCurious(null);
            }
        }
        // Godzilla Minus Zero's attacks take a share of his health (Rivals), once an attack
        Float rival = Rivals.blow(this, source);
        if (rival != null) {
            if (rival <= 0.0F) {
                return false;
            }
            this.invulnerableTime = 0;
            boolean hit = super.hurt(Rivals.damage(this, source), rival);
            if (hit) {
                if (source.getEntity() instanceof GodzillaMinusZeroEntity zero) {
                    this.openingOver = zero.getUUID();      // (struck by him: no waiting for his breath any more)
                }
                Rivals.landed(this, source);
            }
            return hit;
        }
        if (source.is(ModDamageTypes.TANK_SHELL) || source.is(ModDamageTypes.TAKAO_SHELL)) {
            this.invulnerableTime = 0;      // (a tank's shell: a 500th of his health each, every one of them: TankShellEntity)
            return super.hurt(source, amount);
        }
        if (!source.is(ModDamageTypes.NAVAL_MINE) && Config.GODZILLA_ONLY_HURT_BY_EXPLOSIVES.get()) {
            return false;
        }
        return super.hurt(source, amount);
    }

    /** Whether he's flying off to get away (his retreat: Minus Zero follows him). */
    public boolean isRetreating() {
        return getAction() == ACTION_RETREAT;
    }

    /** Which attack of his a blow is from (Rivals: an attack lands once): what he's doing, and when he began it. */
    public long rivalAttackId() {
        if (this.buildingLanding) {
            return -1L - getActionStart();      // (a blow of its own: not his beams')
        }
        return ((long) getActionStart() << 4) | getAction();
    }

    /** Whether what he's doing is his lift (Rivals.LIFT), not a building thrown. */
    boolean isLiftBlow() {
        return !this.buildingLanding && getAction() == ACTION_LIFT;
    }

    /** Whether what he's doing is one of his heavy attacks (Rivals.HEAVY): his gravity beams, his grab's slam. */
    public boolean heavyRivalAttack() {
        int action = getAction();
        return this.buildingLanding || action == ACTION_BEAM || action == ACTION_GRAB;
    }

    /** Called by {@link Blasts#navalMine}: as for Minus Zero, a flat share of his max health (mineDamagePercent). */
    public void hitByNavalMine(DamageSource source) {
        if (inEntrance()) {
            return;
        }
        float amount = (float) (getMaxHealth() * Config.MINE_DAMAGE_PERCENT.get() / 100.0);
        this.invulnerableTime = 0;
        if (amount > 0.0F) {
            hurt(source, amount);
        }
    }

    /** Whether he should fly off: his health low, retreats on, and not just back from a retreat. */
    boolean shouldRetreat() {
        return Config.GHIDORAH_RETREATS.get() && this.retreatCooldown <= 0
                && getHealth() <= getMaxHealth() * Config.GHIDORAH_RETREAT_HEALTH_PERCENT.get() / 100.0;
    }

    protected void dieForReal(DamageSource source) {
        ejectPassengers();
        if (isFlying() && !level().isClientSide) {
            setFlying(false);
            setNoGravity(false);
        }
        Rivals.over(this, source);
        super.die(source);
    }

    /**
     * Brought down, he collapses (animation.king_ghidorah.death, 3.6 s) and his corpse lies there, ghidorahCorpseSeconds;
     * then he gets up again (ghidorahGetsUp: his heads all back, his health whole) or disintegrates, crumbling away into
     * golden dust over a couple of seconds.
     */
    @Override
    protected void tickDeath() {
        if (this.deathTime < DEATH_TICKS) {
            this.deathTime++;       // (his collapse; his corpse then lies as it fell)
        }
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        this.corpseTicks++;
        this.bossEvent.setVisible(false);
        int lies = DEATH_TICKS + Config.GHIDORAH_CORPSE_SECONDS.get() * 20;
        if (this.corpseTicks < lies) {
            return;
        }
        if (corpseGetsUp()) {
            getUp(level);
            return;
        }
        int t = this.corpseTicks - lies;
        AABB box = getBoundingBox();
        double w = box.getXsize() / 2.0;
        double h = box.getYsize() / 2.0;
        Vec3 c = box.getCenter();
        level.sendParticles(GOLD_DUST, c.x, c.y - h * 0.5, c.z, 60, w * 0.8, h * 0.6, w * 0.8, 0.02);
        level.sendParticles(ParticleTypes.ASH, c.x, c.y - h * 0.5, c.z, 40, w * 0.8, h * 0.6, w * 0.8, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y - h * 0.7, c.z, 8, w * 0.6, h * 0.3, w * 0.6, 0.01);
        if (t == 0) {
            sound(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 20.0F, 0.5F);
            sound(level, c, ModSounds.KING_GHIDORAH_DEATH.get(), 14.0F, 0.6F);
        }
        if (t >= CRUMBLE_TICKS) {
            level.broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    /** Whether his corpse gets up again once it's lain there (ghidorahGetsUp); never G-Ghidorah's. */
    public boolean corpseGetsUp() {
        return Config.GHIDORAH_GETS_UP.get();
    }

    /** Golden dust (his corpse crumbling away). */
    public static final net.minecraft.core.particles.DustParticleOptions GOLD_DUST =
            new net.minecraft.core.particles.DustParticleOptions(new Vector3f(0.95F, 0.75F, 0.2F), 2.0F);

    /** His corpse gets up again (ghidorahGetsUp): his heads all back, his health whole, and he roars. */
    private void getUp(ServerLevel level) {
        this.dead = false;
        this.deathTime = 0;
        this.corpseTicks = 0;
        this.entityData.set(DATA_SEVERED, 0);
        this.entityData.set(DATA_GROWING, 0);
        java.util.Arrays.fill(this.regrowIn, 0);
        setHealth(getMaxHealth());
        this.hurtTime = 0;
        this.bossEvent.setVisible(true);
        setTarget(null);
        this.lastTarget = null;
        startAction(ACTION_ROAR);
    }

    /** Game tests: how long his corpse has lain (ticks since he started to collapse), 0 while he's alive. */
    public int corpseTicks() {
        return this.corpseTicks;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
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

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return inEntrance() ? null : ModSounds.KING_GHIDORAH_IDLE.get();     // (not a peep from under the ground)
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.KING_GHIDORAH_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.KING_GHIDORAH_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 12.0F;
    }

    /** Not the game's: his footsteps come as his feet come down in his walk (walkFootstep). */
    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
    }

    /**
     * (Client side) his flight, a tick of it: his wings' rhythm from how he moved (climb and speed, blocks; turnLeft,
     * degrees: FlightRhythm), his bank into his turns (the renderer's roll), and when he took off or came down (his
     * takeoff and touchdown clips: not for one already up when he's first seen).
     */
    private void flightTick(double climb, double speed, float turnLeft) {
        boolean flying = isFlying();
        this.flightClock++;
        if (!this.flightSeen) {
            this.flightSeen = true;
            this.wasFlying = flying;
        } else if (flying != this.wasFlying) {
            this.wasFlying = flying;
            if (flying) {
                this.tookOffAt = this.flightClock;
            } else {
                this.landedAt = this.flightClock;
            }
        }
        this.bankO = this.bank;
        if (!flying) {
            this.rhythm.reset();
            this.bank += (0.0F - this.bank) * 0.15F;
            return;
        }
        // (flying backwards, his wings beat deep and quick, holding him up, as when he hangs in the air: no gliding)
        this.rhythm.tick(climb, isFlyingBackToTransform() ? 0.0 : speed, turnLeft, false);
        this.bank += (FlightRhythm.bankFor(-this.rhythm.turn()) - this.bank) * 0.15F;
    }

    /** (Client side) his bank into a turn (degrees, his right wing down), between ticks. */
    public float flightBank(float partialTick) {
        return Mth.lerp(partialTick, this.bankO, this.bank);
    }

    /** (Client side) the flight clip he's playing (FlightRhythm), for the harness. */
    public FlightRhythm.Clip flightClip() {
        return this.rhythm.clip();
    }

    /**
     * On each client, every tick: his walk's own clock, which his walk animation (WalkClockController) and its footsteps
     * both go by, so each footstep comes as a hind foot comes down (WALK_FOOTFALLS), the next of his three in turn so no
     * two running sound the same. It runs whether he's being drawn or not (GeckoLib only animates what's drawn), so he's
     * heard walking behind you too. Walking is what GeckoLib's own test takes it to be (moving, not doing anything else).
     */
    private void walkClockTick() {
        Vec3 v = getDeltaMovement();
        boolean client = level().isClientSide;
        boolean walking = !isFlying() && !isDeadOrDying() && !isBusy() && !isPassenger()
                && (!client || this.walkAnimation.speed() != 0.0F) && (Math.abs(v.x) + Math.abs(v.z)) / 2.0 >= 0.015;
        if (!walking) {
            this.walkingFor = -1;
            this.walkClock = 0.0;
            this.walkClockSpeed = 0.0;
            this.groundSpeed = 0.0;
            return;
        }
        if (++this.walkingFor < MAIN_TRANSITION) {
            strideSpeed();
            return;         // (blending into his walk first: it starts once that's done)
        }
        double before = this.walkClock;
        this.walkClockSpeed = strideSpeed();
        this.walkClock += this.walkClockSpeed;
        if (client) {
            for (int foot : WALK_FOOTFALLS) {
                if (crossed(before, this.walkClock, foot)) {
                    level().playLocalSound(getX(), getY(), getZ(), footstepSound(this.walkSteps++), SoundSource.HOSTILE, 10.0F, 1.0F, false);
                }
            }
            return;
        }
        for (int i = 0; i < WALK_TOUCHDOWNS.length; i++) {
            if (crossed(before, this.walkClock, WALK_TOUCHDOWNS[i])) {
                walkFootfall((ServerLevel) level(), i == 0 ? -1.0 : 1.0);
            }
        }
    }

    /** Whether his walk's clock went past {@code tick} of his stride, going from {@code from} to {@code to}. */
    private static boolean crossed(double from, double to, int tick) {
        return Math.floor((from - tick) / WALK_TICKS) != Math.floor((to - tick) / WALK_TICKS);
    }

    /** Where his hind foot on {@code side} (1 his right, -1 his left) comes down as he walks. */
    public Vec3 walkFoot(double side) {
        return locator(new Vec3(side * WALK_FOOT.x, WALK_FOOT.y, WALK_FOOT.z).scale(UNIT));
    }

    /**
     * One of his hind feet comes down as he walks (WALK_TOUCHDOWNS), as Godzilla's do: the ground shakes, what's close
     * by is hurt (stepDamage, within stepRadius; not Minus Zero: Rivals), and what he stepped on is crushed into a
     * small crater (WALK_CRATER_RADIUS), its ground sunk into a bowl.
     */
    private void walkFootfall(ServerLevel level, double side) {
        Vec3 foot = walkFoot(side);
        this.walkPrints++;
        ModNetwork.shake(level, foot, 100.0, 0.3F, 1.2F);
        Disturbances.tread(level, foot, 3.0F);
        float damage = Config.STEP_DAMAGE.get().floatValue();
        int radius = Config.STEP_RADIUS.get();
        if (damage > 0 && radius > 0) {
            DamageSource source = ModDamageTypes.source(level, ModDamageTypes.STOMP, this);
            for (LivingEntity e : victims(level, getBoundingBox().inflate(radius))) {
                if (!Blasts.isPilot(e) && e.getY() < getY() + 8.0) {
                    e.hurt(source, damage);
                }
            }
        }
        if (Config.FOOTPRINTS.get() && breaksBlocks(level)) {
            // (a small crater: his feet come down hard, but he's no Godzilla)
            Destruction.crater(level, this, foot, WALK_CRATER_RADIUS, WALK_CRATER_DEPTH);
        }
    }

    /** How many footprints his walk has pressed (the server's count), for the game tests. */
    public int walkPrints() {
        return this.walkPrints;
    }

    /** Where in his stride he is on this client, {@code partialTick} on from the last tick (animation ticks, 0 to WALK_TICKS). */
    public double walkClock(double partialTick) {
        if (this.walkingFor < MAIN_TRANSITION) {
            return 0.0;
        }
        double t = (this.walkClock + partialTick * this.walkClockSpeed) % WALK_TICKS;
        return t < 0.0 ? t + WALK_TICKS : t;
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BeamCooldown", this.beamCooldown);
        tag.putInt("LiftCooldown", this.liftCooldown);
        tag.putInt("GrabCooldown", this.grabCooldown);
        tag.putBoolean("Roar2Next", this.roar2Next);
        // (his entrance is had once: a reload neither replays it nor loses one under way)
        tag.putBoolean("EntranceDone", this.entranceDone || this.wantsEntrance);
        if (inEntrance()) {
            tag.putInt("EntranceTicks", getActionTicks());
        }
        tag.putLong("StormAt", this.stormAt);
        tag.putInt("RetreatCooldown", this.retreatCooldown);
        tag.putInt("Severed", this.entityData.get(DATA_SEVERED));
        tag.putIntArray("RegrowIn", this.regrowIn);
        tag.putInt("CorpseTicks", this.corpseTicks);
        tag.putBoolean("GTransformStarted", this.gTransformStarted);
        // (saved as he flies back: a flight isn't, so he comes down where he's got to and transforms there)
        tag.putBoolean("GDescending", this.gDescending || isFlyingBackToTransform());
        if (getAction() == ACTION_G_TRANSFORM) {
            tag.putInt("GTransformTicks", getActionTicks());
            tag.putFloat("GTransformYaw", this.gTransformYaw);
        }
        // (the light blocks his beams lit, if he's saved as they blaze: taken away again when he's loaded)
        tag.putLongArray("BeamLights", this.beamLights.stream().mapToLong(BlockPos::asLong).toArray());
        net.minecraft.nbt.ListTag seen = new net.minecraft.nbt.ListTag();
        for (UUID id : this.inspected) {
            seen.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        }
        tag.put("Inspected", seen);
        tag.putBoolean("ThrewBuilding", this.threwBuilding);
        tag.putInt("BeamsAtGodzilla", this.beamsAtGodzilla);
        tag.putInt("LiftsAtGodzilla", this.liftsAtGodzilla);
        if (this.greeted != null) {
            tag.putUUID("Greeted", this.greeted);
        }
        tag.putLongArray("Razed", this.razed.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putBoolean("SideTrip", this.sideTrip);
        tag.putBoolean("Called", this.called);
        tag.putBoolean("Conquering", this.conquering);
        tag.putInt("LeavesAfter", this.leavesAfter);
        this.storm.save(tag);
        if (this.conquering) {
            tag.putInt("ConquestTicks", this.conquestTicks);
            tag.putBoolean("AtVillage", this.atVillage);
            if (this.village != null) {
                tag.putLong("Village", this.village.asLong());
            }
            if (this.villageName != null) {
                tag.putString("VillageName", this.villageName);
            }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.roar2Next = tag.getBoolean("Roar2Next");
        this.inspected.clear();
        for (net.minecraft.nbt.Tag id : tag.getList("Inspected", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            this.inspected.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        }
        this.beamCooldown = tag.getInt("BeamCooldown");
        if (tag.contains("LiftCooldown")) {
            this.liftCooldown = tag.getInt("LiftCooldown");
        }
        if (tag.contains("GrabCooldown")) {
            this.grabCooldown = tag.getInt("GrabCooldown");
        }
        this.threwBuilding = tag.getBoolean("ThrewBuilding");
        this.beamsAtGodzilla = tag.getInt("BeamsAtGodzilla");
        this.liftsAtGodzilla = tag.getInt("LiftsAtGodzilla");
        this.greeted = tag.hasUUID("Greeted") ? tag.getUUID("Greeted") : null;
        this.razed.clear();
        for (long at : tag.getLongArray("Razed")) {
            this.razed.add(BlockPos.of(at));
        }
        this.sideTrip = tag.getBoolean("SideTrip");
        this.called = tag.getBoolean("Called");
        this.conquering = tag.getBoolean("Conquering");
        this.conquestTicks = tag.getInt("ConquestTicks");
        this.atVillage = tag.getBoolean("AtVillage");
        this.village = tag.contains("Village") ? BlockPos.of(tag.getLong("Village")) : null;
        this.villageName = tag.contains("VillageName") ? tag.getString("VillageName") : null;
        this.toRaze = null;                 // (looked over again: what's still standing)
        this.entranceDone = tag.getBoolean("EntranceDone");
        this.wantsEntrance = false;
        if (tag.contains("EntranceTicks")) {
            this.entranceYaw = getYRot();
            this.entityData.set(DATA_ACTION_START, (int) level().getGameTime() - tag.getInt("EntranceTicks"));
            this.actionTickedTo = tag.getInt("EntranceTicks");     // (what of it was had before isn't had again)
            this.entityData.set(DATA_ACTION, ACTION_ENTRANCE);
        }
        this.stormAt = tag.contains("StormAt") ? tag.getLong("StormAt") : -1L;
        this.retreatCooldown = tag.getInt("RetreatCooldown");
        this.entityData.set(DATA_SEVERED, tag.getInt("Severed"));
        int[] regrow = tag.getIntArray("RegrowIn");
        System.arraycopy(regrow, 0, this.regrowIn, 0, Math.min(regrow.length, this.regrowIn.length));
        this.corpseTicks = tag.getInt("CorpseTicks");
        this.gTransformStarted = tag.getBoolean("GTransformStarted");
        this.gDescending = tag.getBoolean("GDescending");
        if (tag.contains("GTransformTicks")) {
            // (saved part way through his transformation: it goes on from where it was)
            int ticks = tag.getInt("GTransformTicks");
            this.gTransformYaw = tag.contains("GTransformYaw") ? tag.getFloat("GTransformYaw") : getYRot();
            this.entityData.set(DATA_ACTION_START, (int) level().getGameTime() - ticks);
            this.actionTickedTo = ticks;
            this.entityData.set(DATA_ACTION, ACTION_G_TRANSFORM);
        }
        if (getHealth() <= 0.0F) {
            this.deathTime = DEATH_TICKS; // (loaded as a corpse: it lies as it fell, the collapse not played again)
        }
        for (long pos : tag.getLongArray("BeamLights")) {
            this.beamLights.add(BlockPos.of(pos));
        }
        // (a flight isn't saved: loaded mid-air, he comes down and carries on from the ground)
        setNoGravity(false);
        this.noPhysics = false;
        this.leavesAfter = tag.contains("LeavesAfter") ? tag.getInt("LeavesAfter") : 40;
        this.storm.load(tag);
        if (hasCustomName()) {
            this.bossEvent.setName(getDisplayName());
        }
    }

    // ------------------------------------------------------------------ played by a player (Walkers / ReMorphed: PlayerGhidorah)

    /** Client side, as a player's shape: whose. */
    @Nullable
    private Player shapeOf;

    /** Whether this is a player's shape (drawn in their place by Walkers), not a King Ghidorah of his own. */
    public boolean isShape() {
        return this.shapeOf != null;
    }

    /**
     * Client side, as a player's shape (Walkers draws it in their place, but never ticks it): where they are, flying as
     * they fly, his beams where they look; whatever he's doing over when its animation is.
     */
    public void prepareAsShape(Player player) {
        this.shapeOf = player;
        setPosRaw(player.getX(), player.getY(), player.getZ());
        boolean flying = player.getAbilities().flying;
        if (isFlying() != flying) {
            this.entityData.set(DATA_FLYING, flying);
        }
        long now = player.level().getGameTime();
        if (now != this.shapeFlightTick) {
            // (once a tick, however often he's drawn: his flight from how the player moved since the last)
            if (this.shapeFlightTick != Long.MIN_VALUE) {
                flightTick(player.getY() - this.shapeY, Math.sqrt((player.getX() - this.shapeX) * (player.getX() - this.shapeX)
                        + (player.getZ() - this.shapeZ) * (player.getZ() - this.shapeZ)), -Mth.wrapDegrees(player.getYRot() - this.shapeYaw));
            }
            this.shapeFlightTick = now;
            this.shapeX = player.getX();
            this.shapeY = player.getY();
            this.shapeZ = player.getZ();
            this.shapeYaw = player.getYRot();
        }
        int action = getAction();
        if (action != ACTION_NONE && getActionTicks() >= shapeLength(action)) {
            this.entityData.set(DATA_ACTION, ACTION_NONE);
        } else if (action == ACTION_BEAM || action == ACTION_LIFT) {
            Vec3 held = action == ACTION_LIFT ? AntiGravityFieldEntity.heldBy(player.getId()) : null;
            this.entityData.set(DATA_AIM, (held != null ? held : PlayerGhidorah.aim(player)).toVector3f());
        }
    }

    /** Client side, as a player's shape: they've made a move ({@code action}: ACTION_BITE + a head, ACTION_BEAM...), now. */
    public void playShapeAction(int action) {
        this.entityData.set(DATA_ACTION_START, (int) level().getGameTime());
        this.entityData.set(DATA_ACTION, action);
    }

    /** (As a player's shape) how long one of his moves is played for; G-Ghidorah has his own besides. */
    protected int shapeLength(int action) {
        return shapeActionTicks(action);
    }

    /** How long each of his moves lasts (its animation). */
    public static int shapeActionTicks(int action) {
        return switch (action) {
            case ACTION_ROAR -> ROAR_TICKS;
            case ACTION_ROAR_2 -> ROAR_2_TICKS;
            case ACTION_BITE, ACTION_BITE + 1, ACTION_BITE + 2 -> BITE_TICKS;
            case ACTION_BEAM, ACTION_LIFT -> beamTicks(action);
            case ACTION_STOMP -> STOMP_TICKS;
            case ACTION_WHIP -> WHIP_TICKS;
            case ACTION_KNOCKED -> KnockedBack.TICKS;
            case ACTION_MAUL, ACTION_MAUL + 1, ACTION_MAUL + 2 -> MAUL_TICKS;
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WalkClockController(this, "main", MAIN_TRANSITION, this::mainAnimation));
        // (his moves cut in at once, no blend: each from its first frame, on the server's clock)
        controllers.add(new ServerClockController(this, "action", 0, this::actionAnimation));
    }

    /**
     * How fast his walk goes: as fast as he's actually going over the ground, so his feet keep pace with it
     * (WALK_BLOCKS_PER_TICK at its own pace). (Measured by how far he moves on this client, not his motion: the server sends that after the
     * ground's friction, about half what he covers.)
     */
    private double strideSpeed() {
        double moved = Math.sqrt((getX() - this.xo) * (getX() - this.xo) + (getZ() - this.zo) * (getZ() - this.zo));
        this.groundSpeed += (moved - this.groundSpeed) * 0.35;
        return Mth.clamp(this.groundSpeed / WALK_BLOCKS_PER_TICK, 0.25, 1.6);
    }

    /** How fast his walk is going on this client (1: its own pace), for the harness. */
    public double walkPace() {
        return this.walkClockSpeed;
    }

    private PlayState mainAnimation(AnimationState<KingGhidorahEntity> state) {
        if (isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        if (this.storm.inStance() && !isBusy() && !isFlying() && !state.isMoving()) {
            state.getController().transitionLength(0);
            return state.setAndContinue(STANCE);
        }
        boolean flying = isFlying();
        // (just come into the world, as when Ghidorah's corpse has turned into him: straight into his pose, not
        // blended in from his model's bind pose)
        state.getController().transitionLength(this.tickCount < 3 ? 0 : flying ? FLIGHT_TRANSITION : MAIN_TRANSITION);
        if (flying) {
            if (isCarrying()) {
                return state.setAndContinue(FLY_CARRY);
            }
            if (this.flightClock - this.tookOffAt < TAKEOFF_TICKS) {
                return state.setAndContinue(TAKEOFF);
            }
            return state.setAndContinue(FLIGHT.get(this.rhythm.clip()));
        }
        if (this.flightClock - this.landedAt < TOUCHDOWN_TICKS && !isBusy()) {
            return state.setAndContinue(TOUCHDOWN);
        }
        return state.setAndContinue(state.isMoving() && !isBusy() ? WALK : IDLE);
    }

    private static final RawAnimation[] ACTIONS = {null,
            RawAnimation.begin().thenPlay("animation.king_ghidorah.roar"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_c"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_r"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_l"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.gravity_beam"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.gravity_lift"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.stomp"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.tail_whip"),
            RawAnimation.begin().thenPlayAndHold("animation.king_ghidorah.entrance"),
            null, null, null, null, null,
            RawAnimation.begin().thenPlay("animation.king_ghidorah.roar_2")};
    /** His moves in the air: the same, his necks, heads and jaws (a stomp's legs, a whip's tails) but not his wings,
     * which go on beating under them (tools/make_ghidorah.py's "_air" clips). */
    private static final RawAnimation[] AIR_ACTIONS = {null,
            RawAnimation.begin().thenPlay("animation.king_ghidorah.roar_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_c_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_r_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.bite_l_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.gravity_beam_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.gravity_lift_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.stomp_air"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.tail_whip_air"),
            RawAnimation.begin().thenPlayAndHold("animation.king_ghidorah.entrance"),
            null, null, null, null, null,
            RawAnimation.begin().thenPlay("animation.king_ghidorah.roar_2_air")};

    /** His roar out of the storm done with, how he stands, till he does something: then he's as he always stands. */
    private static final RawAnimation STANCE = RawAnimation.begin().thenPlay("animation.king_ghidorah.battle_stance")
            .thenLoop("animation.king_ghidorah.idle");
    private static final RawAnimation KNOCKED_BACK = RawAnimation.begin().thenPlay("animation.king_ghidorah.knocked_back");
    private static final RawAnimation[] MAUL = {RawAnimation.begin().thenPlay("animation.king_ghidorah.maul_c"),
            RawAnimation.begin().thenPlay("animation.king_ghidorah.maul_r"), RawAnimation.begin().thenPlay("animation.king_ghidorah.maul_l")};

    private int playing = ACTION_NONE;

    private PlayState actionAnimation(AnimationState<KingGhidorahEntity> state) {
        int action = getAction();
        KingGhidorahStormScript.Playing now = isDeadOrDying() ? null : this.storm.playing(state.getPartialTick());
        RawAnimation clip = now != null ? now.clip().animation : isDeadOrDying() ? null : actionClip(action, isFlying());
        if (clip == null) {
            this.playing = ACTION_NONE;
            return PlayState.STOP;
        }
        if (action != this.playing) {
            this.playing = action;
            state.getController().forceAnimationReset();
        }
        return state.setAndContinue(clip);
    }

    /** What plays on his action controller for {@code action} (null: nothing). G-Ghidorah adds his own. */
    @Nullable
    protected RawAnimation actionClip(int action, boolean flying) {
        if (action == ACTION_KNOCKED) {
            return KNOCKED_BACK;
        }
        if (action >= ACTION_MAUL && action < ACTION_MAUL + MAUL.length) {
            return MAUL[action - ACTION_MAUL];
        }
        if (action < 0 || action >= ACTIONS.length || ACTIONS[action] == null) {
            return null;
        }
        return flying ? AIR_ACTIONS[action] : ACTIONS[action];
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    /** Plays his walk where his walk's clock is (walkClock: the same clock his footsteps go by), the rest as GeckoLib does. */
    static final class WalkClockController extends AnimationController<KingGhidorahEntity> {
        WalkClockController(KingGhidorahEntity animatable, String name, int transition,
                            AnimationStateHandler<KingGhidorahEntity> handler) {
            super(animatable, name, transition, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            if (getAnimationState() == State.RUNNING && this.currentAnimation != null && !this.animatable.isShape()
                    && WALK_NAME.equals(this.currentAnimation.animation().name())) {
                return this.animatable.walkClock(tick - Math.floor(tick));
            }
            return t;
        }
    }

    /**
     * Plays what he's doing at the point the server is in it (DATA_ACTION_START): a player who starts watching him
     * halfway through his entrance (or anything else) sees it from there, not from its beginning.
     */
    static final class ServerClockController extends AnimationController<KingGhidorahEntity> {
        ServerClockController(KingGhidorahEntity animatable, String name, int transition,
                              AnimationStateHandler<KingGhidorahEntity> handler) {
            super(animatable, name, transition, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            if (getAnimationState() == State.TRANSITIONING) {
                return t;       // (it takes up its next clip only at 0: told anything else it goes on with the last one)
            }
            KingGhidorahStormScript.Playing now = this.animatable.stormScript().playing((float) (tick - Math.floor(tick)));
            if (now != null) {
                return now.at();
            }
            if (getAnimationState() == State.RUNNING && this.currentAnimation != null && this.animatable.isBusy()) {
                return Math.max(0.0, this.animatable.clipTicks(this.animatable.getAction(), this.animatable.getActionTicks(tick - Math.floor(tick))));
            }
            return t;
        }
    }

    // ------------------------------------------------------------------ AI

    /**
     * Whom he hunts, as Minus Zero: every creature (targetsAllMobs), or else players, Shinden fighters, iron golems and
     * hostile mobs; Godzilla too (not other King Ghidorahs, naval mines, unmanned planes, creative or spectating players).
     */
    boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof KingGhidorahEntity || entity instanceof NavalMineEntity || entity instanceof ArmorStand) {
            return false;
        }
        if (entity instanceof ShindenEntity shinden && !shinden.isVehicle()) {
            return false;
        }
        if (entity instanceof Player player && Peace.spares(player)) {
            return false;
        }
        if (entity instanceof GodzillaEntity godzilla && !godzilla.isActive()) {
            return false;       // (down, collapsing or lying dead: nothing more to fight)
        }
        GodzillaMinusZeroEntity fallen = entity == getLastHurtByMob() ? null : leftLying();
        if (fallen != null && clearOf(fallen, entity.position(), 0.0) < KEEP_OFF) {
            return false;       // (by Minus Zero where he lies: he keeps clear of him, but for whoever strikes him)
        }
        return Config.GODZILLA_TARGETS_ALL_MOBS.get() || entity instanceof Player || entity instanceof ShindenEntity
                || entity instanceof Enemy || entity instanceof IronGolem || entity instanceof GodzillaEntity || entity instanceof TankEntity
                || (this.conquering || this.beatenRival != null && this.beatenRival.liesBeaten()) && entity instanceof AbstractVillager;
    }

    /**
     * Whoever struck him last is his target, for as long as he's one he may go for. (Vanilla's goal hands him back every
     * tick for as long as he's alive and in sight: Minus Zero, whom he'd brought down, was his target again and again as
     * he lay there, and he never got away from him.)
     */
    static class Revenge extends HurtByTargetGoal {
        private final KingGhidorahEntity ghidorah;

        Revenge(KingGhidorahEntity ghidorah) {
            super(ghidorah);
            this.ghidorah = ghidorah;
        }

        @Override
        public boolean canUse() {
            LivingEntity by = this.ghidorah.getLastHurtByMob();
            return by != null && this.ghidorah.isValidTarget(by) && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.ghidorah.getTarget() != null ? this.ghidorah.getTarget() : this.targetMob;
            return target != null && this.ghidorah.isValidTarget(target) && super.canContinueToUse();
        }
    }

    static class Prey extends NearestAttackableTargetGoal<LivingEntity> {
        Prey(KingGhidorahEntity ghidorah) {
            super(ghidorah, LivingEntity.class, 20, true, false, ghidorah::isValidTarget);
        }

        @Override
        protected AABB getTargetSearchArea(double range) {
            return this.mob.getBoundingBox().inflate(range, range / 2.0, range);
        }

        @Override
        public boolean canUse() {
            // (making for a village, or destroying it, he goes for its villagers and whoever hurts him: nobody else)
            KingGhidorahEntity g = (KingGhidorahEntity) this.mob;
            return !g.inEntrance() && (!g.conquering || g.sideTrip) && g.mauling == null && !g.isToMaul() && super.canUse();
        }
    }

    /**
     * Strides at his target and fights it: bites what's in reach of a head, stomps what's under him, whips his tails
     * at what's behind him, and from further off fires his beams, lifts it with them, or flies at it and grabs it.
     */
    static class HuntGoal extends Goal {
        private final KingGhidorahEntity ghidorah;

        HuntGoal(KingGhidorahEntity ghidorah) {
            this.ghidorah = ghidorah;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.ghidorah.getTarget();
            return target != null && target.isAlive() || this.ghidorah.isBusy();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            KingGhidorahEntity g = this.ghidorah;
            if (g.gDescending) {
                return;             // (coming down to turn into G-Ghidorah: nothing else)
            }
            if ((g.getAction() == ACTION_ROAR || g.getAction() == ACTION_ROAR_2) && g.getTarget() instanceof GodzillaEntity godzilla
                    && godzilla.openingBreathAt(g)
                    && godzilla.isInhaling() && !g.isFlying()) {
                // (still roaring as Minus Zero breathes in for his opening breath at him: he breaks off and takes to the air)
                g.startHover(godzilla);
                return;
            }
            if (g.isBusy()) {
                g.getNavigation().stop();
                if (!g.isFlying()) {
                    g.getMoveControl().setWantedPosition(g.getX(), g.getY(), g.getZ(), 0.0);
                }
                return;         // (firing, beamTick turns him)
            }
            LivingEntity target = g.getTarget();
            if (target == null) {
                return;
            }
            g.getLookControl().setLookAt(target, 10.0F, 10.0F);
            if (g.shouldRetreat()) {
                g.startRetreat(target.position());
                return;
            }
            ShindenEntity plane = airbornePlane(target);
            if (plane != null && g.pursueCooldown <= 0 && !g.isNoAi()) {
                // a Shinden up in the air: he takes off after it
                g.startPursuit(plane);
                return;
            }
            if (target instanceof Player player && g.curiousAbout(player)) {
                // a player on the ground he's not seen before: he comes over and looks him over first, with his left head
                double dist = g.position().subtract(player.position()).horizontalDistance();
                if (dist > CURIOUS_FLY && !g.isNoAi()) {
                    g.setCurious(null);
                    g.startVisit();
                    return;
                }
                if (dist > CURIOUS_DISTANCE) {
                    g.setCurious(null);
                    g.getMoveControl().setWantedPosition(player.getX(), player.getY(), player.getZ(), 0.8);
                    return;
                }
                g.getNavigation().stop();
                g.getMoveControl().setWantedPosition(g.getX(), g.getY(), g.getZ(), 0.0);
                g.faceTowards(player.position());
                g.setCurious(player);
                if (++g.curiousTicks >= CURIOUS_TICKS) {
                    g.inspected.add(player.getUUID());      // (seen enough: now he goes for him)
                    g.setCurious(null);
                }
                return;
            }
            if (g.curiousOf != null) {
                g.setCurious(null);
            }
            if (target instanceof GodzillaEntity godzilla
                    && (g.awaitsFirstBreath(godzilla) | g.waitsOnBreath(godzilla) || godzilla.isRoaringAfterBreath() || g.isGreeting(godzilla))) {
                // Minus Zero yet to fire at him, or either Godzilla charging and firing his breath: he holds where he is,
                // facing him, and waits, and for AFTER_BREATH_WAIT after his beam's done and till his roar after it is over;
                // then he's at him again. Minus Zero's opening breath at him:
                // as he breathes in, up he goes, to hang in the air as he fires
                if (godzilla.openingBreathAt(g) && godzilla.isInhaling() && !g.isFlying()) {
                    g.startHover(godzilla);
                    return;
                }
                if (!g.isGreeting(godzilla) && g.canBreakOff(godzilla)) {
                    g.startBite(g.nearestHead(target.position()));
                    g.breaksOff = true;
                    return;
                }
                g.getNavigation().stop();
                g.getMoveControl().setWantedPosition(g.getX(), g.getY(), g.getZ(), 0.0);
                g.faceTowards(target.position());
                return;
            }
            Vec3 local = g.localOf(target.position());
            double d = local.horizontalDistance();
            Head head = g.nearestHead(target.position());
            if (g.biteCooldown <= 0 && g.inBiteReach(target, head)) {
                g.startBite(head);
                return;
            }
            if (g.stompCooldown <= 0 && d < STOMP_RADIUS + 8.0 && local.z > -10.0 && target.getY() < g.getY() + 10.0) {
                g.startStomp();
                return;
            }
            if (g.whipCooldown <= 0 && g.whipReaches(target, local)) {
                g.startWhip();
                return;
            }
            // (one of them just knocked back by the other: he only walks at him, till they've closed in again)
            boolean closingIn = g.closingInTicks > 0 && Rivals.rivals(g, target);
            if (--g.decisionDelay <= 0 && !closingIn) {
                g.decisionDelay = 20;
                if (g.tryAtomicBreath(target)) {
                    return;         // (G-Ghidorah: his triple atomic breath)
                }
                if (g.liftsBuildings() && g.razeCooldown <= 0 && !g.isNoAi() && g.level() instanceof ServerLevel level && g.breaksBlocks(level)) {
                    if (target instanceof GodzillaEntity godzilla) {
                        // (once a fight, with a building about: up it goes, and into Godzilla's face)
                        if (!g.threwBuilding && !godzilla.winsAgainst(g) && d > THROWS_AT && g.random.nextInt(2) == 0) {
                            BlockPos building = g.buildingToThrow(level, godzilla);
                            if (building != null) {
                                g.startThrow(godzilla, building);
                                return;
                            }
                        }
                    } else if (Config.KING_GHIDORAH_DESTROYS_STRUCTURES.get()) {
                        BlockPos building = Structures.nearest(level, g.blockPosition(), LIFTS_FROM, SEES_BUILDINGS, p -> g.leavesStanding(p));
                        if (building != null) {
                            g.startLiftAt(building);
                            g.razeCooldown = RAZE_EVERY_HUNTING;
                            return;
                        }
                    }
                }
                // (Godzilla up again after he brought him down: no beams, so it's all teeth, feet and hauling him up in the air)
                boolean noBeams = target instanceof GodzillaEntity up && up.winsAgainst(g);
                if (g.grabCooldown <= 0 && d > 20.0 && d < 90.0 && local.z > d * 0.4 && (noBeams || g.random.nextInt(3) == 0)) {
                    g.startGrab(target);
                    return;
                }
                // (toe to toe with his rival, now and then: they'd never be 40 blocks apart again but for a third blow)
                boolean pointBlank = Rivals.rivals(g, target) && d >= POINT_BLANK && d < BEAM_MIN_RANGE
                        && g.random.nextInt(g.owesLift(target) ? 3 : 8) == 0;
                if ((g.canFireBeam(target) || pointBlank) && g.clearLine(g.beamMouth(Head.MIDDLE), target.getBoundingBox().getCenter())) {
                    if (target instanceof GodzillaEntity ? g.owesLift(target) : g.liftCooldown <= 0 && g.random.nextInt(5) < 2) {
                        if (target instanceof GodzillaEntity) {
                            g.liftsAtGodzilla++;
                        }
                        g.faceTowards(target.position());
                        g.startLift(target);
                        return;
                    }
                    if (g.beamCooldown <= 0 && g.hasBeamsFor(target)) {
                        if (target instanceof GodzillaEntity) {
                            g.beamsAtGodzilla++;
                        }
                        g.faceTowards(target.position());
                        g.startBeam(target.getBoundingBox().getCenter());
                        return;
                    }
                }
            }
            if (g.tooNearTheFallen(target.position())) {
                // (Minus Zero lying between them, or beside it: no nearer him than he keeps)
                g.getMoveControl().setWantedPosition(g.getX(), g.getY(), g.getZ(), 0.0);
                g.faceTowards(target.position());
                return;
            }
            if (target instanceof GodzillaEntity && !closingIn && d < 60.0 && g.biteCooldown > 5 && g.shiftsGround-- > 0) {
                Vec3 to = Rivals.round(g, target, (g.getId() + g.tickCount / 200 & 1) == 0 ? 1 : -1);
                g.getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.9);
                return;
            }
            g.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
        }
    }
}
