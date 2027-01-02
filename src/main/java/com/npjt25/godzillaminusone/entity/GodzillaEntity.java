package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.encounter.EncounterOrder;
import com.npjt25.godzillaminusone.encounter.KaijuBehavior;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.KaijuPersonality;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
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
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.keyframe.event.ParticleKeyframeEvent;
import software.bernie.geckolib.core.keyframe.event.SoundKeyframeEvent;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Godzilla (goji:gojira and its gojira_dead / gojira_dead2 / gojira_spawn1 / gojira_spawn2 stages from the
 * add-on, merged into one entity with a {@link Phase}).
 *
 * <ul>
 *   <li>Spawning plays the emerge + roar sequence before he becomes active.</li>
 *   <li>Radiation aura: Radiation (entity.Radiation; a hazmat suit keeps it off), and any Shinden that gets too close
 *       blows up.</li>
 *   <li>Every footfall shakes the camera, hurts everything around him and crushes a footprint into the ground.</li>
 *   <li>In deep water he swims at the surface, dorsal plates out of the water, and bites at boats.</li>
 *   <li>With a target he charges his atomic breath (the plates light up from the tail to the neck), breathes
 *       in, and fires; where the beam lands a nuclear blast leaves a crater and a mushroom cloud. Then he
 *       needs {@link Config#ATOMIC_BREATH_COOLDOWN} seconds to recharge. A plane in the air always comes first.</li>
 *   <li>Only naval mine blasts hurt him. At zero health he collapses, lies dead, then regenerates.</li>
 * </ul>
 */
public class GodzillaEntity extends Monster implements GeoEntity {
    public enum Phase {
        EMERGING, RISING, ACTIVE, COLLAPSING, DEAD
    }

    public static final int CHARGE_NONE = 0;
    public static final int CHARGE_GLOWING = 1;
    public static final int CHARGE_COOLING = 2;

    /**
     * Ticks GeckoLib blends into a move (the "action" controller's transition length, and the mouth's): none, each
     * move cutting in at once over whatever he was doing (or over the move it cuts short), its first frame straight away.
     */
    public static final int ACTION_BLEND = 0;
    /** Ticks GeckoLib blends into a new looping animation (the "main" controller's transition length). */
    public static final int ANIM_TRANSITION = 5;

    // Timings in ticks, taken from the add-on's timers and animation timelines.
    private static final int EMERGE_TICKS = 180;        // gojira_spawn1 timer: 9 s
    private static final int RISE_TICKS = 120;          // gojira_spawn2 timer: 6 s
    private static final int COLLAPSE_TICKS = 100;      // gojira_dead timer: 5 s
    private static final int ANGER_DELAY = 40;          // angry timeline: charge starts at 2.0 s
    public static final int BEAM_START_TICK = 304;     // charge animation: the beam appears at 14.96 s (after the in-breath)
    /**
     * ...the in-breath: from 9.95 s into the charge animation (a tick is 1/20 s, and the animation starts ANIM_TRANSITION
     * ticks in), once all his plates have lit up (the last at 8.29 s), as his jaw drops (from 9.92 s) and his head goes
     * back to breathe in, until the beam.
     */
    public static final int INHALE_START_TICK = 204;
    public static final int INHALE_TICKS = BEAM_START_TICK - INHALE_START_TICK;
    public static final int CHARGE_BLAST_TICK = 344;   // ...and 2 s later its impact goes up in a nuclear blast
    public static final int BEAM_END_TICK = 388;       // charge animation: the beam is gone at 19.17 s
    /**
     * Minus Zero's second blast: his first beam lasts 2 s longer than Minus One's; after its explosion (CHARGE_BLAST_TICK)
     * his plates dim for 2 s, light up again for 2 s (rising as they do), then punch back down as he fires again: a
     * second beam, wider and hitting harder (from this tick), and 2 s after it lands a second explosion.
     */
    public static final int SURGE_TICK = CHARGE_BLAST_TICK + 80;
    /** ...his second explosion... */
    public static final int SECOND_BLAST_TICK = SURGE_TICK + (CHARGE_BLAST_TICK - BEAM_START_TICK);
    /** ...and his second beam as long as his first would have been, ending here (then his roar, as Minus One's). */
    public static final int SECOND_BEAM_END_TICK = SURGE_TICK + (BEAM_END_TICK - BEAM_START_TICK);
    public static final int ROAR_TICKS = 109;           // animation.gojira.roar: 5.46 s
    /**
     * The charge is over once the roar he lets out as the beam ends (at BEAM_END_TICK) has played out: then he's back
     * on his feet, jaw shut, free to move (the charge animation is back at rest by then; its last 0.8 s of settling
     * legs is covered by the blend into idle).
     */
    public static final int CHARGE_LENGTH = BEAM_END_TICK + ROAR_TICKS;
    private static final int AURA_INTERVAL = 10;        // idle timeline loops every 0.5 s
    private static final int REGEN_INTERVAL = 100;      // calm timeline loops every 5 s
    private static final int STUN_TICKS = 100;          // naval mine: slowness for 5 s

    /** A player's shape of him isn't ticked: its walk's played at this. */
    private static final double SHAPE_WALK_SPEED = 0.7;
    /** How long his walk clip is, and when his feet come down in it (ticks: 0.95 s and 2.15 s in). */
    private static final int WALK_CYCLE = 50;
    private static final int RIGHT_STEP = 19;
    private static final int LEFT_STEP = 43;
    /**
     * How far his planted foot goes back under him in a tick of his walk clip (blocks, times his size; measured off the
     * clip): his walk's played as fast as he's covering the ground, so his feet stay where they're put.
     */
    public static final double STRIDE = 0.30;
    /** Where his feet land (blocks right, forward) and the footprint's half width and half length. */
    public static final double FOOT_SIDE = 7.96;
    public static final double FOOT_FORWARD = 4.17;
    /**
     * Where his foot comes down in his stomps from the Godzilla -0.0 add-on (stomp_1 his right, stomp_2 his left: blocks
     * to the side, ahead of where he stands; tools/retarget_bedrock.py's contacts), when (ticks into its animation, as
     * triggered: the action controller's blend, ACTION_BLEND, then 1.6 s), and how long it is (4.17 s).
     */
    public static final double STOMP_FOOT_SIDE = 6.8;
    /** Ticks into the add-on's stomps (as triggered) his foot comes down: 1.6 s, after the action blend. */
    public static final int STOMP_HIT = 32 + ACTION_BLEND;
    /** Ticks into the add-on's scratches (as triggered) his claws cross in front of him: 1.0 s, after the action blend. */
    public static final int SCRATCH_HIT = 20 + ACTION_BLEND;
    public static final double STOMP_FOOT_FORWARD = 9.0;
    /**
     * His claws in his scratches (scratch_1 his left hand raking across to his right, scratch_2 his right to his left), as
     * they cross in front of him (1.0 s in: blocks to the side, up, ahead).
     */
    public static final double SCRATCH_SIDE = 4.4;
    public static final double SCRATCH_UP = 19.5;
    public static final double SCRATCH_FORWARD = 22.0;
    public static final double FOOT_HALF_WIDTH = 2.85;
    public static final double FOOT_HALF_LENGTH = 5.05;

    // Swimming: in water at least this deep he floats with his back just under the surface (his belly hangs
    // 12 blocks below his back in the swimming pose).
    private static final double SWIM_START_DEPTH = 17.0;
    private static final double SWIM_STOP_DEPTH = 14.0;
    /** How far below the water surface his feet (the entity position) are while swimming. */
    public static final double SWIM_SINK = 4.3;
    /**
     * Reared up out of the water (a naval mine went off on him as he swam), he stands upright with his feet this far
     * under the surface: his knees (12 blocks up as he stands, where his shins hinge: Leg_bone) well clear of it.
     */
    public static final double REAR_SINK = 7.5;
    /** He's up (standing, from swimming: ANIM_TRANSITION, and settling) this long before he roars... */
    public static final int REAR_ROAR_AT = 10;
    /** ...and swims again when his roar (animation.gojira.roar) is over. */
    public static final int REAR_TICKS = REAR_ROAR_AT + 109;
    /**
     * Minus One, a naval mine gone off on him as he swims (not in his mouth): he swims on, a little slower (SNARL_PACE of
     * his pace), his head up out of the water, snarling, this long (animation.gojira.swim_snarl); then as fast as before.
     */
    public static final int SNARL_TICKS = 80;
    public static final double SNARL_PACE = 0.72;
    /** How long he takes to slow, and to pick up his pace again. */
    private static final int SNARL_EASE = 14;
    /**
     * Naval mines bring him down to this share of his health or less: his last stand. He roars (in deep water, reared up
     * out of it, his knees clear of the surface: {@link #rearUp}), then charges his atomic breath and fires, whatever
     * the distance or his breath's recharge. Once a life (again once he's healed to half his health).
     */
    public static final float LAST_STAND_HEALTH = 0.25F;
    /** Swimming speed relative to walking: fast enough to run down a boat. */
    private static final double SWIM_SPEED = 1.17;
    /**
     * How fast he really swims going after something (blocks a tick): his movement speed, 0.36, which his move control
     * hands on as his forward input, damped as every mob's is before it moves (LivingEntity.aiStep: x0.98), times
     * SWIM_SPEED (travel).
     */
    public static final double SWIM_TOP_SPEED = 0.36 * 0.98 * SWIM_SPEED;
    static final EntityDimensions SWIM_SIZE = EntityDimensions.scalable(10.0F, 10.0F);
    /** Up out of the sea to fire his breath: from as deep as he swims to the top of his head. */
    private static final EntityDimensions SEA_BREATH_SIZE = EntityDimensions.scalable(10.0F, 28.0F);
    /** How far ahead of him the swimming bite lands (the jaw in animation.gojira.swim_bite). */
    public static final double SWIM_BITE_REACH = 26.4;

    // The atomic breath, measured on the charge animation (blocks: right, up, forward). The head pivots about
    // HEAD; the beam leaves his open mouth at BEAM_NEAR and reaches out to BEAM_FAR: he rears his head up above his
    // chest to fire, the beam slopes down ~5.9 degrees from there, and on flat ground it ends ~16 blocks up,
    // 195 blocks ahead, where the blast drops to the ground.
    private static final Vec3 HEAD = new Vec3(-0.08, 35.81, 14.35);
    private static final Vec3 BEAM_NEAR = new Vec3(-0.17, 35.80, 17.83);
    private static final Vec3 BEAM_FAR = new Vec3(-7.76, 15.91, 211.68);
    /**
     * Where a charge animation has his head's pivot and his beam's near and far ends as he fires (blocks on Minus One:
     * right, up, forward). tools/check_beam_pose.py measures them on the animations, and checks these.
     */
    protected record BeamPose(Vec3 head, Vec3 near, Vec3 far) {
        /** How steeply the beam slopes with his head as the animation has it (degrees, up). */
        double slope() {
            return Math.toDegrees(Math.atan2(this.far.y - this.near.y, this.far.z - this.near.z));
        }
    }

    protected static final BeamPose CHARGE_POSE = new BeamPose(HEAD, BEAM_NEAR, BEAM_FAR);

    /** The charge he's playing's (Minus Zero's own charge: he fires crouched). */
    protected BeamPose beamPose() {
        return CHARGE_POSE;
    }

    private static final double BEAM_REACH = 195.0;
    /** The beam veers this far left of where he faces, so he turns this far right to aim it. */
    private static final float BEAM_YAW = (float) Math.toDegrees(Math.atan2(7.59, 193.85));
    /** Extra head pitch to aim at a target (degrees, up): from well down at the ground to steeply up at planes. */
    private static final float MIN_AIM = -30.0F;
    private static final float MAX_AIM = 60.0F;
    /** How far he turns his head left or right of where his body faces to aim the beam (degrees). */
    public static final float MAX_AIM_YAW = 50.0F;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.gojira.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.gojira.walking");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("animation.gojira.swim2");
    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlayAndHold("animation.gojira.charge");
    private static final RawAnimation EMERGE = RawAnimation.begin().thenPlayAndHold("animation.gojira.spawn");
    private static final RawAnimation RISE = RawAnimation.begin().thenPlayAndHold("animation.gojira.roar2");
    /** His entrance roar played on its own (by a player as Minus One: PlayerGodzilla's Roar 2). */
    private static final RawAnimation ENTRANCE_ROAR = RawAnimation.begin().thenPlay("animation.gojira.roar2");
    private static final RawAnimation COLLAPSE = RawAnimation.begin().thenPlayAndHold("animation.gojira.dead2");
    private static final RawAnimation LIE_DEAD = RawAnimation.begin().thenLoop("animation.gojira.dead");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.gojira.attack");
    private static final RawAnimation BITE_ANIM = RawAnimation.begin().thenPlay("animation.gojira.bite");
    private static final RawAnimation STOMP = RawAnimation.begin().thenPlay("animation.gojira.stomp");
    private static final RawAnimation SWIPE_RIGHT = RawAnimation.begin().thenPlay("animation.gojira.swipe_right");
    private static final RawAnimation SWIPE_LEFT = RawAnimation.begin().thenPlay("animation.gojira.swipe_left");
    private static final RawAnimation SPIN_WHIP = RawAnimation.begin().thenPlay("animation.gojira.spin_whip");
    /** His tail whip, round to his left and to his right (entity.TailWhip: on the main controller, on the whip's clock). */
    private static final RawAnimation TAIL_WHIP_LEFT = RawAnimation.begin().thenPlayAndHold("animation.gojira.tail_whip_left");
    private static final RawAnimation TAIL_WHIP_RIGHT = RawAnimation.begin().thenPlayAndHold("animation.gojira.tail_whip_right");
    /** ...and as they were in 0.1.0 (the config's legacy animations: updatedMinusOneTailSwipe / ...MinusZero... off). */
    private static final RawAnimation TAIL_WHIP_LEGACY_LEFT = RawAnimation.begin().thenPlayAndHold("animation.gojira.tail_whip_legacy_left");
    private static final RawAnimation TAIL_WHIP_LEGACY_RIGHT = RawAnimation.begin().thenPlayAndHold("animation.gojira.tail_whip_legacy_right");
    /** The Godzilla -0.0 add-on's stomps and scratches on his own model (tools/retarget_bedrock.py). */
    private static final RawAnimation STOMP_1 = RawAnimation.begin().thenPlay("animation.gojira.stomp_1");
    private static final RawAnimation STOMP_2 = RawAnimation.begin().thenPlay("animation.gojira.stomp_2");
    private static final RawAnimation SCRATCH_1 = RawAnimation.begin().thenPlay("animation.gojira.scratch_1");
    private static final RawAnimation SCRATCH_2 = RawAnimation.begin().thenPlay("animation.gojira.scratch_2");
    /**
     * The add-on's claw_up: its held hand pose (claws raised), over his idle, once through (6.25 s). The add-on never
     * plays it; here only /godzilla animation preview claw_up does.
     */
    private static final RawAnimation CLAW_UP = RawAnimation.begin().thenPlay("animation.gojira.claw_up");
    private static final int CLAW_UP_TICKS = 125;
    /** Minus Zero's three roars (GodzillaMinusZeroEntity: only his animations have them). */
    protected static final RawAnimation ROAR_1 = RawAnimation.begin().thenPlay("animation.gojira.roar_1");
    protected static final RawAnimation ROAR_2 = RawAnimation.begin().thenPlay("animation.gojira.roar_2");
    protected static final RawAnimation ROAR_3 = RawAnimation.begin().thenPlay("animation.gojira.roar_3");
    private static final RawAnimation TAIL_STRIKE_ANIM = RawAnimation.begin().thenPlay("animation.gojira.tail_strike");
    /** The tail strike's start before the tail swipe: the plate at the tip of his tail punched up and lit (Minus Zero's animations). */
    private static final RawAnimation TAIL_STRIKE_GLOW_ANIM = RawAnimation.begin().thenPlay("animation.gojira.tail_strike_glow");
    /** How long the plate at the tip of his tail glows before his tail strike's swipe, at its animation's own speed ({@link #strikeGlowTicks}). */
    public static final int STRIKE_GLOW_TICKS = 20;
    private static final RawAnimation SWIM_PEEK = RawAnimation.begin().thenPlay("animation.gojira.swim_peek");
    /** While he swims, his head comes up out of the water every 10 seconds to glare around (for 4 of them). */
    public static final int SWIM_PEEK_INTERVAL = 10 * 20;
    private static final RawAnimation SWIM_SNARL = RawAnimation.begin().thenPlay("animation.gojira.swim_snarl");
    private static final RawAnimation SWIM_HEAD_UP = RawAnimation.begin().thenLoop("animation.gojira.swim_head_up");
    private static final RawAnimation SWIM_SNAP = RawAnimation.begin().thenPlay("animation.gojira.swim_snap");
    /** How long his head stays up once he's after nobody any more, and in how long he snaps at the air once (3 times in 2 minutes). */
    private static final int HEAD_UP_TICKS = 100;
    public static final int SNAP_EVERY = 800;
    /** How long a growl of his lasts (ticks), and the entity event that tells his clients of one. */
    private static final int GROWL_TICKS = 92;
    private static final byte GROWLS = 101;
    private static final RawAnimation SWIM_BITE_ANIM = RawAnimation.begin().thenPlay("animation.gojira.swim_bite");
    /** A naval mine caught in his jaws as he swims, his head held up out of the water (tools/edit_animations.py). */
    private static final RawAnimation SWIM_MINE_HOLD = RawAnimation.begin().thenLoop("animation.gojira.swim_mine_hold");
    /**
     * His mouth with his head up out of the water as he peeks (the head's "Y" locator in animation.gojira.swim_peek:
     * blocks right, up, forward of his feet), and how near it a naval mine has to be to be caught there.
     */
    public static final Vec3 PEEK_MOUTH = new Vec3(0.0, 4.35, 26.85);
    public static final double MOUTH_CATCH_REACH = 2.5;
    /** Ticks into a peek that his head is up out of the water (animation.gojira.swim_peek: up by 0.7 s, under from 4.7 s). */
    public static final int PEEK_HEAD_UP_FROM = 12;
    public static final int PEEK_HEAD_UP_TO = 94;
    /**
     * Holding a mine he's caught, his head raised high out of the water (animation.gojira.swim_mine_hold), his mouth
     * (the head's "Y" locator) and the middle of the mine, between his jaws and clear of the water: right, up, forward.
     */
    public static final Vec3 HOLD_MOUTH = new Vec3(0.0, 7.75, 24.4);
    public static final Vec3 MOUTH_MINE = new Vec3(0.0, 6.2, 23.9);
    /** How long he holds a mine he's caught before he spits it out (still live), if nobody sets it off first. */
    public static final int MINE_HOLD_TICKS = 10 * 20;
    /** A mine set off in his jaws: this share of his max health, his upper jaw blown off, and stunned this long... */
    public static final float MOUTH_MINE_DAMAGE = 0.75F;
    public static final int JAW_TICKS = 8 * 20;
    /** ...the last of which his jaw takes to grow back, before he roars. */
    public static final int JAW_REGROW_TICKS = 30;
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("animation.gojira.roar");
    /** (Minus Zero: tools/make_minus_zero_fight.py) driven back by King Ghidorah; bitten by him as he lies there; his breath spent. */
    private static final RawAnimation KNOCKED_BACK = RawAnimation.begin().thenPlay("animation.gojira.knocked_back");
    // (tools/make_godzilla_falls.py)
    private static final RawAnimation HURLED = RawAnimation.begin().thenPlayAndHold("animation.gojira.hurled");
    private static final RawAnimation SLAMMED = RawAnimation.begin().thenPlay("animation.gojira.slammed");
    private static final RawAnimation KNOCKED_OUT = RawAnimation.begin().thenPlay("animation.gojira.knocked_out");
    private static final RawAnimation MAULED = RawAnimation.begin().thenPlay("animation.gojira.mauled");
    private static final RawAnimation BEAM_SPENT = RawAnimation.begin().thenPlayAndHold("animation.gojira.beam_spent");
    /** How long he looks down, getting over the breath that killed G-Ghidorah, before he roars (animation.gojira.beam_spent: 5 s). */
    public static final int SPENT_TICKS = 100;
    /** His idle, once: an action (a preview) stopped short, and back to himself. */
    private static final RawAnimation REST = RawAnimation.begin().thenPlay("animation.gojira.idle");

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    /** His breath at the surface of the sea (entity.SeaBreath): the game time it began; 0: he isn't at it. */
    private static final EntityDataAccessor<Long> DATA_SEA_BREATH = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> DATA_AIM = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.FLOAT);
    /** His head turned left or right of his body to aim the beam (degrees, to his right). */
    private static final EntityDataAccessor<Float> DATA_AIM_YAW = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SWIMMING = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    /** Swimming, he's reared up out of the water to roar (a naval mine went off on him): standing, not swimming. */
    private static final EntityDataAccessor<Boolean> DATA_REARED = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BURNS = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    /** Minus Zero's charge under way is his Full Power Atomic Breath (fullPower). */
    private static final EntityDataAccessor<Boolean> DATA_FULL_POWER = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until the raw burns and scars his Full Power breath left on him have healed (0: none). */
    private static final EntityDataAccessor<Integer> DATA_FULL_BURNS = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    /** Minus Zero's tail strike wound up: the plate at the end of his tail punched up and glowing. */
    private static final EntityDataAccessor<Boolean> DATA_TAIL_GLOW = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    /** (0.2.0) His beam held where it is (on G-Ghidorah's chest as he dies: GGhidorahEntity), his charge's clock stopped. */
    /** Held up off the ground by King Ghidorah: seized in his talons, or hauled up by his lift's beams (heldAnimation). */
    private static final EntityDataAccessor<Boolean> DATA_HELD = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    /** His breath spent on G-Ghidorah, he's looking down, getting over it (SPENT_TICKS), before he roars. */
    private static final EntityDataAccessor<Boolean> DATA_SPENT = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    /** The naval mine he's caught in his jaws (its entity id), or -1. */
    private static final EntityDataAccessor<Boolean> DATA_HEAD_UP = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_MOUTH_MINE = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    /** Ticks until his upper jaw, blown off by a mine set off in his mouth, has grown back (0: whole). */
    private static final EntityDataAccessor<Integer> DATA_JAW = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    /**
     * His tail whip (entity.TailWhip): 0 none, 1 round to his left, 2 round to his right; the game time its clock starts,
     * how long it takes (ticks), which way he faced as it began, and where the foot he pivots on is planted. Every client
     * turns him through it from these, as the server does, from the same clock.
     */
    private static final EntityDataAccessor<Integer> DATA_WHIP = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WHIP_START = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WHIP_TICKS = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_WHIP_YAW = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<org.joml.Vector3f> DATA_WHIP_FOOT = SynchedEntityData.defineId(GodzillaEntity.class,
            EntityDataSerializers.VECTOR3);
    /**
     * Which of his animations are 0.1.0's (the config's legacy ones), as the server set them as each began (the config
     * is the server's): {@link #STYLE_LEGACY_WHIP}, {@link #STYLE_LEGACY_CHARGE}.
     */
    private static final EntityDataAccessor<Integer> DATA_STYLE = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    public static final int STYLE_LEGACY_WHIP = 1;
    /** (Minus One) his battle with the Takao ({@link TakaoBattle}); empty: none. */
    private static final EntityDataAccessor<CompoundTag> DATA_BATTLE = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** (Minus One) the game time the burns it left all over him have healed, and how long that takes (ticks). */
    private static final EntityDataAccessor<Long> DATA_CHARRED = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_CHARRED_TICKS = SynchedEntityData.defineId(GodzillaEntity.class, EntityDataSerializers.INT);
    public static final int STYLE_LEGACY_CHARGE = 2;

    /** After the beam his mouth is left burnt raw: it smokes, blisters and heals over this many ticks. */
    public static final int BURN_TICKS = 40 * 20;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("boss." + GodzillaMinusOne.MODID + ".godzilla"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    private int phaseTicks;
    private int angryTicks;
    private int chargeTicks = -1;
    private double breathMinDistance = -1.0;
    private int breathCooldown;
    /** Ticks after he appears before he may use his atomic breath for the first time (firstBreathMin/MaxSeconds). */
    private int firstBreathDelay;
    /** Ticks until he roars on his own again (roarIntervalSeconds). */
    private int roarTimer;
    /** Ticks left of a roar he let out on his own (he stands his ground while it lasts). */
    private int roaringTicks;
    private int attackCooldown;
    private int stunTicks;
    /** When (game time) his charge began, and how many attacks he's made: which attack a blow of his is (Rivals). */
    private long chargeStartTime = -1L;
    /** Ticks till Minus Zero may use his Full Power Atomic Breath again (FULL_POWER_COOLDOWN after his last). */
    private int fullPowerCooldown;
    private int attackSerial;
    /** The rival he's seen and roared at (Minus Zero: King Ghidorah), and whether his breath follows that roar. */
    @Nullable
    private UUID rivalSeen;
    private boolean breathAfterRoar;
    /** Where he is in his walk (ticks of its clip, counting on), how fast it's going, and how fast he is (both sides: footstep). */
    private double walkClock;
    private double walkPace;
    private double groundSpeed;
    private int stillTicks;
    private int pendingHitTicks = -1;
    @Nullable
    private Attack pendingAttack;
    private int comboStep;
    private int swimPeekTicks;
    /** Server side: ticks since his last peek began (his head up out of the water: PEEK_HEAD_UP_FROM to _TO), or -1. */
    private int peekAge = -1;
    /** Server side: ticks he's held the mine in his jaws. */
    private int mineHeldTicks;
    /** Where the mine that blew his jaw off went off (his last stand's breath goes there, with nobody else to aim at). */
    @Nullable
    private Vec3 mouthBlastAt;
    /** Client side: where his mouth was last drawn (the head's "Y" locator, client.render.GodzillaRenderer), and when. */
    @Nullable
    private Vec3 drawnMouth;
    private int drawnMouthTick;
    /** Server side: ticks since he reared up out of the water to roar (-1: he hasn't). */
    private int rearTicks = -1;
    /** His last stand (mines brought him down to a quarter of his health): under way, and had this life. */
    private boolean lastStand;
    private boolean lastStandUsed;
    /** Whether he's answered the tanks with his breath this life (they brought him down to 3/4 of his health). */
    private boolean answeredTanks;
    /** Where his breath goes with nobody to aim it at (his last stand at the boat, say): null, straight ahead. */
    @Nullable
    private Vec3 breathAt;
    private int swimPeeks;
    private int blackRainTicks = -1;
    private Vec3 blackRainPos = Vec3.ZERO;
    private double swimY;
    /** A tall building he is knocking down, or null. */
    @Nullable
    private Building demolishing;
    /** ...and the one he's just knocked down to size: he leaves be what he left of it till his swipe's done (ticks). */
    @Nullable
    private Building cutDown;
    private int cutDownTicks;
    private static final int CUT_DOWN_TICKS = 10;
    /** A Shinsei Maru he's hunting while he swims (see {@link #huntBoats}). */
    @Nullable
    private ShinseiMaruEntity huntedBoat;
    /** What there is between him and a Takao that's shelled him. */
    final WarshipFight warship = new WarshipFight(this);
    /** What he's rearing up out of the water to do to her (null: he's rearing up for something else). */
    @Nullable
    private Attack rearedBlow;
    private int demolitionSwipes;
    /** After failing to bring a building down (it won't break), he leaves buildings alone for a while. */
    private int demolitionRest;
    /** What becomes of him once he's down (set as his health runs out; kept in his save while he lies there). */
    private Defeat defeat = Defeat.NONE;
    /** Whoever brought him down (or he was fighting): Minus Zero takes them on once he's up. */
    @Nullable
    private UUID foe;
    /** The blow that brought him down (Minus Zero, falling for good: who gets the credit). */
    @Nullable
    private DamageSource finalBlow;
    /** For the tests: his own evolvesIntoMinusZero and downed time, instead of the config's (null / -1: the config's). */
    @Nullable
    private Boolean evolvesOverride;
    private int downedTicksOverride = -1;

    /**
     * What happens when his health runs out: he collapses (5 s), lies there, and then...
     * <ul>
     *   <li>{@code EVOLVE}: Minus One gets up as Godzilla Minus Zero (entity.GodzillaMinusZeroEntity), once, in his place;</li>
     *   <li>{@code REGENERATE}: he gets up again himself, at full health (Minus One with evolvesIntoMinusZero off);</li>
     *   <li>{@code FALL}: he never gets up (Minus Zero: the end of the encounter).</li>
     * </ul>
     */
    public enum Defeat {
        /** RECOVER: Minus One brought down by King Ghidorah the first time; he gets up again after GHIDORAH_DOWNED_TICKS. */
        NONE, EVOLVE, REGENERATE, FALL, RECOVER
    }

    /** How long Minus One lies there, brought down by King Ghidorah, before he gets up again (the once he does): a minute. */
    public static final int GHIDORAH_DOWNED_TICKS = 1200;
    /** How many times King Ghidorah has brought him down (the second time, he doesn't get up). */
    private int ghidorahDowns;
    /** ...and which one it was, the last time. (Saved.) */
    @Nullable
    private UUID downedBy;
    /**
     * The King Ghidorahs he's fired his breath at: he does so the once at each, when they first face off (his roar, then
     * his breath); meeting him again after that, he doesn't breathe at him: they just fight.
     */
    private final Set<UUID> breathedAt = new HashSet<>();

    // Client side: when the charge state last changed (for the plate glow), and the smoothed head aim.
    private int chargeChangedTick;
    private float aimO;
    private float aimClient;
    private float aimYawO;
    private float aimYawClient;
    private boolean walkAnimation;
    /** As a player's shape: whether the player is swimming (client side). */
    private boolean shapeSwimming;

    private enum Attack {
        BITE("bite", 10, 20), STOMP("stomp", 25, 65), SWIM_BITE("swim_bite", 14, 26),
        // the add-on's stomps (his right foot, his left) and scratches (his left hand, his right): each blow as the foot
        // comes down (1.6 s in) or the claws cross in front of him (1.0 s in), the action blend (none) before it
        STOMP_1("stomp_1", STOMP_HIT, 83 + ACTION_BLEND), STOMP_2("stomp_2", STOMP_HIT, 83 + ACTION_BLEND),
        SCRATCH_1("scratch_1", SCRATCH_HIT, 58 + ACTION_BLEND), SCRATCH_2("scratch_2", SCRATCH_HIT, 58 + ACTION_BLEND),
        // the melee combo: two claw swipes, then a heavy spin whose tail sweeps round him and then snaps
        SWIPE_RIGHT("swipe_right", 10, 22), SWIPE_LEFT("swipe_left", 10, 22), SPIN("spin_whip", 17, 44), TAIL_SNAP(null, 9, 0),
        // Minus Zero's tail strike: the plate at the tip of his tail punches up and glows (1 s), then the spin and whip,
        // twice as hard, destroying whatever it hits
        TAIL_STRIKE("tail_strike", 37, 64), TAIL_STRIKE_SNAP(null, 9, 0),
        // ...or, with the add-on's tail swipe (Config minusZeroTailSwipe), the plate punched up and lit (1 s), then the
        // tail swipe (entity.TailWhip) as the strike: twice as hard, destroying whatever it hits, the plate lit through it
        TAIL_STRIKE_GLOW("tail_strike_glow", STRIKE_GLOW_TICKS, STRIKE_GLOW_TICKS),
        // his tail whip (entity.TailWhip): his whole body turning to sweep his tail round through what's beside or behind
        // him (its length is the config's; it's busy as long as it lasts)
        TAIL_WHIP(null, 0, 0);

        final String anim;
        final int hitDelay;
        final int length;

        Attack(String anim, int hitDelay, int length) {
            this.anim = anim;
            this.hitDelay = hitDelay;
            this.length = length;
        }
    }

    public GodzillaEntity(EntityType<? extends GodzillaEntity> type, Level level) {
        super(type, level);
        this.xpReward = 45;
        this.noCulling = true; // the model (tail, atomic breath) reaches far outside the hitbox
        this.setMaxUpStep(4.0F);
        this.moveControl = new GodzillaMoveControl(this);
        this.setPersistenceRequired();
        if (!level.isClientSide) {
            applyConfig();
            int min = Config.FIRST_BREATH_MIN_DELAY.get();
            int max = Math.max(min, Config.FIRST_BREATH_MAX_DELAY.get());
            this.firstBreathDelay = (min + this.random.nextInt(max - min + 1)) * 20;
            this.roarTimer = Config.ROAR_INTERVAL.get() * 20;
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ATTACK_DAMAGE, 2000.0D)
                .add(Attributes.ATTACK_KNOCKBACK, 3.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.36D)
                .add(Attributes.FOLLOW_RANGE, 128.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ARMOR, 20.0D);
    }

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
        this.entityData.define(DATA_PHASE, Phase.EMERGING.ordinal());
        this.entityData.define(DATA_CHARGE, CHARGE_NONE);
        this.entityData.define(DATA_SEA_BREATH, 0L);
        this.entityData.define(DATA_AIM, 0.0F);
        this.entityData.define(DATA_AIM_YAW, 0.0F);
        this.entityData.define(DATA_SWIMMING, false);
        this.entityData.define(DATA_REARED, false);
        this.entityData.define(DATA_BURNS, 0);
        this.entityData.define(DATA_FULL_POWER, false);
        this.entityData.define(DATA_FULL_BURNS, 0);
        this.entityData.define(DATA_TAIL_GLOW, false);
        this.entityData.define(DATA_SPENT, false);
        this.entityData.define(DATA_HELD, false);
        this.entityData.define(DATA_MOUTH_MINE, -1);
        this.entityData.define(DATA_HEAD_UP, false);
        this.entityData.define(DATA_JAW, 0);
        this.entityData.define(DATA_WHIP, 0);
        this.entityData.define(DATA_WHIP_START, 0);
        this.entityData.define(DATA_WHIP_TICKS, 90);
        this.entityData.define(DATA_WHIP_YAW, 0.0F);
        this.entityData.define(DATA_WHIP_FOOT, new org.joml.Vector3f());
        this.entityData.define(DATA_STYLE, 0);
        this.entityData.define(DATA_BATTLE, new CompoundTag());
        this.entityData.define(DATA_CHARRED, 0L);
        this.entityData.define(DATA_CHARRED_TICKS, 1);
    }

    /** Whether {@code bit} (STYLE_...) is set: that animation is 0.1.0's. */
    public boolean legacyStyle(int bit) {
        return (this.entityData.get(DATA_STYLE) & bit) != 0;
    }

    private void setStyle(int bit, boolean legacy) {
        int style = this.entityData.get(DATA_STYLE);
        this.entityData.set(DATA_STYLE, legacy ? style | bit : style & ~bit);
    }

    /** Server side: whether his charge is to be 0.1.0's (only Minus Zero has another). */
    protected boolean legacyCharge() {
        return false;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor) && level().isClientSide && getPhase() == Phase.COLLAPSING && actionController() != null) {
            actionController().cut();       // (brought down as he fell, say: his collapse, and nothing over it)
        }
        if (DATA_CHARGE.equals(accessor)) {
            this.chargeChangedTick = this.tickCount;
            if (getChargeState() == CHARGE_GLOWING && level().isClientSide && actionController() != null) {
                // (whatever he was doing cut there and then: his roar at seeing a rival, up to 8 s of it, played on over
                // his charge when G-Ghidorah's breath set his off part way through it)
                actionController().cut();
            }
        } else if (DATA_SWIMMING.equals(accessor) || DATA_REARED.equals(accessor)) {
            refreshDimensions();
        } else if (DATA_BATTLE.equals(accessor)) {
            tookOnBattle(TakaoBattle.load(this.entityData.get(DATA_BATTLE)));
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new EncounterGoal(this));
        this.goalSelector.addGoal(2, new ChaseGoal(this));
        this.goalSelector.addGoal(3, new WarshipFight.After(this));
        this.goalSelector.addGoal(3, new GodzillaInstincts.Watch(this));
        this.goalSelector.addGoal(4, new DemolishGoal(this));
        this.goalSelector.addGoal(5, new RuinGoal(this));
        this.goalSelector.addGoal(6, new WanderGoal(this));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 48.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new GodzillaTargetGoal(this));
    }

    public final GodzillaInstincts instincts = new GodzillaInstincts(this);

    /** Whether nothing's got him just now, no fight, no move, no orders, no building he's bringing down: he's about his own business. */
    boolean onHisOwnTime() {
        return isActive() && !isNoAi() && getTarget() == null && this.hunted == null && getHuntedBoat() == null && !isIntimidating() && !isCharging()
                && this.whip == null && this.pendingHitTicks < 0 && this.roaringTicks <= 0 && this.stunTicks <= 0 && this.knocked == null && !this.hurledDown
                && this.rearTicks < 0 && this.battle == null && !inChase() && !heldForScene() && !isPassenger() && !isHeldAloft() && !holdsMine()
                && getJawTicks() <= 0 && !isKeepingAway() && !this.wayHome.owed() && currentOrder() == null && this.warship.engaged() == null
                && !isHarmless() && this.demolishing == null && this.ruining == null;
    }

    /** {@code king}'s blow has gone wide of him: he's quicker with his next (his own move played out first). */
    void sees(KingGhidorahEntity king) {
        if (getTarget() == king && this.pendingHitTicks < 0 && this.whip == null) {
            this.attackCooldown = Math.min(this.attackCooldown, 12);
        }
    }

    /**
     * King Ghidorah's jaws in him as he charges, before he's let it out: it's gone, for a while (not his opening breath at
     * him, nor the last one that ends him: KingGhidorahEntity.breaksOff).
     */
    void breathBroken() {
        if (isCharging() && this.chargeTicks < fireTick()) {
            cancelBreath();
            this.breathCooldown = Math.min(this.breathCooldown, 10 * 20);
        }
    }

    /** How many blows he's struck. */
    int attacksMade() {
        return this.attackSerial;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.instincts.look();
    }

    /** The name over his health bar (Minus Zero has his own). */
    protected void bossBarName(Component name) {
        this.bossEvent.setName(name);
    }

    // ------------------------------------------------------------------ size

    /**
     * How much bigger than Godzilla Minus One this Godzilla is: 1 for him, 2 for Minus Zero
     * (entity.GodzillaMinusZeroEntity). Every point on his body ({@link #locator}) and every reach that comes from his
     * body (his feet, claws, tail, jaws, face, how deep he swims) is that much further out; his numbers (health,
     * damage, speed, cooldowns, the config's radii) are left as they are.
     */
    public double bodyScale() {
        return 1.0;
    }

    // ------------------------------------------------------------------ state

    public Phase getPhase() {
        int i = this.entityData.get(DATA_PHASE);
        return Phase.values()[Mth.clamp(i, 0, Phase.values().length - 1)];
    }

    public boolean isActive() {
        return getPhase() == Phase.ACTIVE;
    }

    public int getChargeState() {
        return this.entityData.get(DATA_CHARGE);
    }

    public boolean isCharging() {
        return getChargeState() != CHARGE_NONE;
    }

    /**
     * Server side: he's taking his deep breath in, his plates all lit and his mouth open, the last 5 s of the charge
     * before the beam ({@link #INHALE_START_TICK}). Then a piloted Shinden (or one its pilot has just bailed out of)
     * brings him down in one hit (shindenInhaleKnockout): see {@link #shindenStrike}, {@link #torridBurst},
     * {@link #shindenBlownUp} and {@link #kamikaze}.
     */
    public boolean isInhaling() {
        return this.chargeTicks >= fireTick() - INHALE_TICKS && this.chargeTicks < fireTick();
    }

    private boolean inhaleKnockout() {
        return isInhaling() && Config.SHINDEN_INHALE_KNOCKOUT.get();
    }

    /** For the in-game checks: he starts charging his atomic breath now, from the beginning (at nothing in particular). */
    public void startCharging() {
        beginCharge(false);
    }

    /** For the in-game checks and tests: Minus Zero starts his Full Power breath now, from the beginning. */
    public void startFullPower() {
        beginCharge(true);
    }

    /**
     * His breath stopped short (seized and carried off by King Ghidorah, or carried by anything): the charge is over,
     * the glow and beam gone, and he's back to himself, his breath ready again only after its cooldown.
     */
    public void cancelBreath() {
        if (this.chargeTicks < 0) {
            return;
        }
        this.chargeTicks = -1;
        this.breathVictim = null;
        this.breathAfterRoar = false;
        this.warship.breathOver();
        this.entityData.set(DATA_SPENT, false);
        this.breathCooldown = Math.max(this.breathCooldown, Config.ATOMIC_BREATH_COOLDOWN.get() * 20);
        this.entityData.set(DATA_AIM, 0.0F);
        this.entityData.set(DATA_AIM_YAW, 0.0F);
        setChargeState(CHARGE_NONE);
        this.entityData.set(DATA_FULL_POWER, false);
    }

    /**
     * Whether he's up in the air (hauled up by King Ghidorah's lift, thrown, falling): not on the ground, not in water,
     * and nothing solid within 5 blocks under him.
     */
    public boolean offTheGround() {
        if (onGround() || isInWater() || isSwimmingAtSurface()) {
            return false;
        }
        BlockPos.MutableBlockPos p = BlockPos.containing(getX(), getY() - 0.01, getZ()).mutable();
        for (int k = 0; k < 5; k++) {
            if (!level().getBlockState(p).getCollisionShape(level(), p).isEmpty() || !level().getFluidState(p).isEmpty()) {
                return false;
            }
            p.move(0, -1, 0);
        }
        return true;
    }

    /**
     * Whether he won't use his breath on {@code target}: Minus Zero never fires it at a Shinden (or at its pilot), he
     * chases it (King Ghidorah coming near, he goes for him instead: preferRival); and neither Godzilla fires it at a King
     * Ghidorah again once he has (breathedAt).
     */
    protected boolean holdsBreathAt(@Nullable LivingEntity target) {
        if (waitsForTransformation(target)) {
            return true;        // (nothing hurts him as he turns into G-Ghidorah: his breath waits till he's done)
        }
        if (target instanceof KingGhidorahEntity && !(target instanceof GGhidorahEntity) && breathedAt(target) && !finishingBreathAt(target)) {
            return true;        // (his one breath at King Ghidorah fired: they just fight now)
        }
        return this instanceof GodzillaMinusZeroEntity && target != null
                && (target instanceof ShindenEntity || target.getVehicle() instanceof ShindenEntity);
    }

    /**
     * Whether {@code target} is King Ghidorah turning into G-Ghidorah (or flying back from him to do it): he waits for
     * him where he stands, facing him, till it's done. Then it's their breaths ({@link GGhidorahEntity#fromTransformation}).
     */
    public boolean waitsForTransformation(@Nullable LivingEntity target) {
        return target instanceof KingGhidorahEntity ghidorah && ghidorah.isTransformingToG();
    }

    /**
     * Whether Minus Zero fires his breath at {@code target} to finish him off: King Ghidorah, down to a sixth of his
     * health or less ({@link KingGhidorahEntity#finishable}). One last beam, whatever the distance, his breath's recharge,
     * or that he's fired at him before: when it strikes him, his middle head is ripped off and he collapses.
     */
    public boolean finishingBreathAt(@Nullable LivingEntity target) {
        return this instanceof GodzillaMinusZeroEntity && target instanceof KingGhidorahEntity ghidorah && ghidorah.finishable();
    }

    /**
     * Whether his underwater display is due (Godzilla Minus Zero's: a player under water in his sight, and he under
     * water himself): nothing new is started (no breath, attack or roar) so it can begin; a breath not yet fired is
     * given up for it.
     */
    protected boolean displayDue() {
        return false;
    }

    // ------------------------------------------------------------------ (0.2.0) with G-Ghidorah

    /**
     * Server side: G-Ghidorah, struck by this breath of his (Minus Zero's) and dying of it: both his beams stay on his
     * chest as he's driven back, and neither sets off a blast of its own (he blows apart as his second would have).
     */
    @Nullable
    private GGhidorahEntity breathVictim;
    /** ...and where his chest was last. */
    @Nullable
    private Vec3 breathVictimAt;

    /** Whether his beam is out (firing, not yet dying away). */
    public boolean isBeamFiring() {
        return this.chargeTicks >= fireTick() && this.chargeTicks < beamEndTick();
    }

    /** Server side: his beam, firing now, has struck G-Ghidorah and is the end of him: it stays on him to the last. */
    void keepBeamOn(GGhidorahEntity g) {
        if (isBeamFiring()) {
            this.breathVictim = g;
            this.breathVictimAt = g.chest();
        }
    }

    /** For the game tests and the in-game checks: whether his beam's on G-Ghidorah, dying of it. */
    public boolean isBeamKept() {
        return this.breathVictim != null && isBeamFiring();
    }

    /**
     * Server side: he starts charging his breath at {@code target} now, if he can (on his feet on the ground, not
     * charging already, carried, swimming or brought down): what he was about cut short. G-Ghidorah's triple atomic
     * breath sets his off (gGhidorahSynchronizedGodzillaBreath). Whether he did.
     */
    public boolean startBreathAt(LivingEntity target) {
        if (!(level() instanceof ServerLevel) || isCharging() || !isActive() || isPassenger() || isSwimmingAtSurface() || !onGround()
                || isNoAi() || this.stunTicks > 0 || heldMine() != null || isIntimidating()) {
            return false;
        }
        if (this.whip != null) {
            endTailWhip();
        }
        this.pendingAttack = null;
        this.pendingHitTicks = -1;
        this.roaringTicks = 0;
        this.delayedRoar = null;
        this.breathAfterRoar = false;       // (this is it)
        this.entityData.set(DATA_TAIL_GLOW, false);
        setTarget(target);
        if (Rivals.rivals(this, target)) {
            this.rivalSeen = target.getUUID();      // (no roar at seeing him for the first time, after it: he was King Ghidorah)
        }
        beginCharge(false);
        return true;
    }

    /** Whether he's charging his breath and hasn't fired yet (King Ghidorah waits for it: the beam's not out). */
    public boolean isBreathCharging() {
        return this.chargeTicks >= 0 && this.chargeTicks < fireTick() && getChargeState() == CHARGE_GLOWING;
    }

    /** A charge, his Full Power breath if it's his to use now (Minus Zero), else his ordinary one. */
    private void beginCharge() {
        beginCharge(fullPowerReady());
    }

    private void beginCharge(boolean fullPower) {
        // (looked for before it, not after: his breath may leave nothing of it)
        this.breathNearCity = !(this instanceof GodzillaMinusZeroEntity) && level() instanceof ServerLevel level && isAddedToWorld()
                && WayHome.nearCity(level, blockPosition());
        this.chargeTicks = 0;
        this.breathVictim = null;
        setStyle(STYLE_LEGACY_CHARGE, legacyCharge());
        this.chargeStartTime = level().getGameTime();
        this.entityData.set(DATA_FULL_POWER, fullPower && hasFullPower());
        setChargeState(CHARGE_GLOWING);
    }

    // ------------------------------------------------------------------ his breath at the surface of the sea (SeaBreath)

    /** (Server) how fast he's going through the water as he charges, and how deep it was under him last it was looked at. */
    private double seaPace;
    private double swimDepth;
    /** (Server) his beam as it was last, out at sea: where the blast goes. */
    @Nullable
    private Vec3[] seaLine;
    private boolean seaUpright;
    /** (Client) how far into it he was last, and, cut short, when that was: he's eased out of it. */
    private double seaLast = Double.NaN;
    private double seaCutAt = Double.NaN;
    private static final double SEA_CUT = 16.0;

    /** Whether he's at his breath at the surface of the sea: charging, firing, or sinking back from it (both sides). */
    public boolean isSeaBreathing() {
        return this.entityData.get(DATA_SEA_BREATH) != 0L;
    }

    /** How far into it he is (ticks): the server by his charge's count, a client by the world's clock, so whoever comes late sees it where it is. */
    public double seaTick(float partialTick) {
        return !level().isClientSide ? this.chargeTicks
                : Mth.clamp(ScriptClock.now(level(), partialTick) - this.entityData.get(DATA_SEA_BREATH), 0.0, SeaBreath.END);
    }

    /**
     * Whether it's time for it: what his breath on land waits for (its recharge, his anger, his target far enough off), and
     * he's swimming at the surface of water deep enough to stand up in, at nothing else. Minus One's only.
     */
    private boolean seaBreathReady(ServerLevel level, LivingEntity target) {
        return !(this instanceof GodzillaMinusZeroEntity) && isSwimmingAtSurface() && !this.swimsUnder && this.swimDepth >= SeaBreath.DEPTH
                && this.angryTicks >= ANGER_DELAY && this.breathCooldown <= 0 && this.firstBreathDelay <= 0 && farEnoughToBreathe(target)
                && !inScriptedAction() && !isSnarling() && !this.battlePending && !inChase() && !heldForScene() && !isHarmless()
                && !holdsBreathAt(target) && !isIntimidating() && !displayDue() && !strikesFirst(target)
                && this.warship.engaged() == null && seaDeepAhead(level);
    }

    /** ({@link SeaBreath#DEPTH_AHEAD} of water, a body's length on.) */
    private boolean seaDeepAhead(ServerLevel level) {
        Vec3 at = locator(0.0, 0.0, 30.0);
        int top = Mth.floor(this.swimY + SWIM_SINK - 0.5);
        for (int down = 0; down < SeaBreath.DEPTH_AHEAD; down += 2) {
            if (!level.getFluidState(BlockPos.containing(at.x, top - down, at.z)).is(FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }

    private void beginSeaBreath() {
        getNavigation().stop();
        beginCharge(false);
        this.peekAge = -1;
        this.seaPace = getDeltaMovement().horizontalDistance();
        this.entityData.set(DATA_SEA_BREATH, level().getGameTime());
    }

    /** For the game tests and the in-game checks: he's {@code ticks} into it now, swimming where he is, at his target (or straight ahead). */
    public void startSeaBreath(int ticks) {
        beginSeaBreath();
        this.chargeTicks = ticks;
        this.entityData.set(DATA_SEA_BREATH, level().getGameTime() - ticks);
    }

    /**
     * (Server, each tick of it) swims on, slower and slower, not up to his target nor into the shallows, coming round to face
     * it; his aim settled before he's thrown forward, and left alone till what he fired at has gone up.
     */
    private void seaAim(ServerLevel level, @Nullable LivingEntity target) {
        int n = this.chargeTicks;
        if (target != null && n < SeaBreath.LOCK) {
            this.breathAt = target.getBoundingBox().getCenter();        // (gone or dead by the time he fires: where it was)
        }
        double wanted = SWIM_TOP_SPEED * SeaBreath.pace(n);
        if (this.breathAt != null && n < SeaBreath.STOP) {
            // (not so close to it that what he sets off there takes him too: as far as he keeps on land)
            wanted *= Mth.clamp((this.breathAt.subtract(position()).horizontalDistance() - Config.BREATH_MIN_TARGET_DISTANCE.get() - 10.0) / 40.0, 0.2, 1.0);
        }
        if (n % 4 == 0 && !seaDeepAhead(level) || this.horizontalCollision) {
            this.seaPace = wanted = 0.0;
        } else if (n % 4 == 0 || this.seaPace > 0.0) {
            this.seaPace = Mth.lerp(0.15, this.seaPace, wanted);
        }
        if (n < SeaBreath.LOCK) {
            if (this.breathAt != null) {
                faceTowards(this.breathAt.x, this.breathAt.z, n < SeaBreath.RISES ? 1.6F : 0.8F);
                // (from where his mouth will be as he fires)
                Vec3 mouth = locator(SeaBreath.mouth(SeaBreath.get().pose(SeaBreath.FIRE, 0.0F, 0.0F)));
                Vec3 to = this.breathAt.subtract(mouth);
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
                float up = (float) Math.toDegrees(Math.atan2(to.y, Math.max(1.0, to.horizontalDistance())));
                this.entityData.set(DATA_AIM, Mth.approach(this.entityData.get(DATA_AIM), Mth.clamp(up, SeaBreath.MIN_AIM, SeaBreath.MAX_AIM), 1.5F));
                this.entityData.set(DATA_AIM_YAW, Mth.approach(this.entityData.get(DATA_AIM_YAW),
                        Mth.clamp(Mth.wrapDegrees(yaw - this.yBodyRot), -SeaBreath.MAX_AIM_YAW, SeaBreath.MAX_AIM_YAW), 3.0F));
            }
        } else if (n > SeaBreath.BLAST) {
            updateAim((Vec3) null);
        }
        if (n >= SeaBreath.FIRE && n < SeaBreath.STOP) {
            this.seaLine = seaBeam(1.0F);
        }
        if (n == SeaBreath.SNAP) {
            ModNetwork.shake(level, position(), 220.0, 1.1F, 2.5F);
        } else if (n == SeaBreath.RISES + 8) {
            ModNetwork.shake(level, position(), 150.0, 0.5F, 2.0F);
        }
    }

    /** (Both sides) as tall as he stands in the water; and (client) when it was cut short. */
    private void seaBreathTick() {
        boolean on = isSeaBreathing();
        double n = on ? seaTick(1.0F) : Double.NaN;
        if (this.seaUpright != (on && SeaBreath.upright(n))) {
            this.seaUpright = !this.seaUpright;
            refreshDimensions();
        }
        if (level().isClientSide) {
            if (on) {
                this.seaLast = n;
                this.seaCutAt = Double.NaN;
            } else if (!Double.isNaN(this.seaLast) && Double.isNaN(this.seaCutAt)) {
                this.seaCutAt = ScriptClock.now(level());
            }
        }
    }

    /** (Client) how much of his pose it has this frame, 0 to 1. */
    public double seaPosed(float partialTick) {
        if (isSeaBreathing()) {
            return SeaBreath.has(seaTick(partialTick));
        }
        return Double.isNaN(this.seaLast) || Double.isNaN(this.seaCutAt) ? 0.0 : SeaBreath.has(this.seaLast)
                * (1.0 - TakaoBattle.ramp(ScriptClock.now(level(), partialTick) - this.seaCutAt, 0.0, SEA_CUT));
    }

    /** How he holds himself in it now (cut short: as it had him last). */
    public ModelPoses.Pose seaPose(float partialTick) {
        return SeaBreath.get().pose(isSeaBreathing() || Double.isNaN(this.seaLast) ? seaTick(partialTick) : this.seaLast, getAimPitch(partialTick), getAimYaw(partialTick));
    }

    /** A place on him (ModelPoses' points) in the world, in it. */
    public Vec3 seaPoint(String point) {
        return locator(seaPose(1.0F).at(point, 1.0));
    }

    /** His beam in it: {his open mouth, {@link #BEAM_REACH} on the way it's aimed}. His head shakes with it; it doesn't. */
    public Vec3[] seaBeam(float partialTick) {
        float yaw = Mth.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot);
        Vec3 mouth = ModelPoses.world(getPosition(partialTick), yaw, SeaBreath.mouth(seaPose(partialTick)));
        return new Vec3[] {mouth, mouth.add(Vec3.directionFromRotation(-getAimPitch(partialTick), yaw + getAimYaw(partialTick)).scale(BEAM_REACH))};
    }

    private Vec3 locator(Vec3 local) {
        return locator(local.x, local.y, local.z);
    }

    /** For the in-game checks: ticks into his charge (-1: not charging). */
    public int getChargeTicks() {
        return this.chargeTicks;
    }

    /** For the game tests: he starts his charge's in-breath now (as if he'd been charging at someone). */
    public void startInhaling() {
        setChargeTicks(INHALE_START_TICK);
    }

    /** For the game tests: {@code ticks} into his charge, as if he'd been charging at someone. */
    public void setChargeTicks(int ticks) {
        this.chargeTicks = ticks;
        setStyle(STYLE_LEGACY_CHARGE, legacyCharge());
        setChargeState(CHARGE_GLOWING);
    }

    public boolean isStunned() {
        return this.stunTicks > 0;
    }

    /** Swimming at the surface of deep water (back awash, dorsal plates out). */
    public boolean isSwimmingAtSurface() {
        return this.entityData.get(DATA_SWIMMING);
    }

    /**
     * Reared up out of deep water he was swimming in, standing upright with his knees clear of the surface, to roar (a
     * naval mine went off on him): {@link #rearUp}. He swims on when his roar is over.
     */
    public boolean isReared() {
        return this.entityData.get(DATA_REARED);
    }

    /** Held up off the ground by King Ghidorah (in his talons, or by his lift's beams): Minus Zero struggles. */
    public boolean isHeldAloft() {
        return this.entityData.get(DATA_HELD);
    }

    /** King Ghidorah's lift has him in its beams this tick (it keeps telling him, for as long as it hauls him up). */
    public void heldByLift() {
        this.liftHeldTicks = 3;
    }

    private int liftHeldTicks;

    // ------------------------------------------------------------------ his fight with King Ghidorah: thrown about

    /** Driven back by his third blow, or staggering where he was slammed: null, he isn't. */
    @Nullable
    private KnockedBack knocked;
    /** Ticks he still just strides at his rival, one of them just knocked back by the other: no breath meanwhile. */
    private int closingInTicks;
    /**
     * Knocked down by King Ghidorah, his next attack on him, once he's up, is his tail strike (Minus One's: his tail whip);
     * the only time he uses it by himself, once each time he's been down: every other time his tail comes round it's his whip:
     * how many ticks more he holds everything else back for it (0: he owes him none).
     */
    private int strikeOwed;
    /** How long he goes for him with it before he gives it up, and how far off King Ghidorah can be and he still will. */
    private static final int STRIKE_OWED_TICKS = 30 * 20;
    private static final double STRIKE_OWED_RANGE = 120.0;
    /** Hurled down out of his lift's beams, not on the ground yet. */
    private boolean hurledDown;
    /** How fast he comes down, hurled (blocks a tick, and faster as he falls). */
    static final double HURLED_SPEED = 2.2;

    /** Every third blow of {@code by}'s (Rivals): driven back 40 blocks, whatever he was doing cut short. False: not now. */
    boolean knockBack(LivingEntity by) {
        if (!isActive() || isCharging() && !isRoaringAfterBreath() || isPassenger() || isHeldAloft() || this.hurledDown || this.knocked != null || offTheGround()
                || isSwimmingAtSurface() || isReared() || holdsMine() || getJawTicks() > 0 || isIntimidating()) {
            return false;
        }
        stagger(by, KnockedBack.Kind.STAGGERED);
        return true;
    }

    /**
     * A building flung at his head by {@code by}, King Ghidorah (HurledBuilding): it knocks him out. Driven back 50 blocks,
     * he goes down and lies there for 4 s, whatever he was doing (his breath too) cut short. False: not now (held, in the
     * water, off the ground, down already).
     */
    boolean strikeDown(LivingEntity by) {
        if (!isActive() || isPassenger() || isHeldAloft() || this.hurledDown || this.knocked != null && this.knocked.kind().fells()
                || offTheGround() || isSwimmingAtSurface() || isReared() || inChase()) {
            return false;
        }
        stagger(by, KnockedBack.Kind.KNOCKED_OUT);
        return true;
    }

    /** Staggered (or felled) by {@code by}. Whatever he was at is over, that instant. */
    void stagger(LivingEntity by, KnockedBack.Kind kind) {
        if (!(level() instanceof ServerLevel level) || !isActive()) {
            return;
        }
        cancelBreath();         // (roaring after his breath, say: all of that's over)
        if (this.whip != null) {
            endTailWhip();
        }
        this.pendingHitTicks = -1;
        this.pendingAttack = null;
        this.entityData.set(DATA_TAIL_GLOW, false);
        this.roaringTicks = 0;
        this.delayedRoar = null;
        this.delayedRoarTicks = 0;
        getNavigation().stop();
        this.knocked = new KnockedBack(this, by, kind);
        if (kind.fells()) {
            this.strikeOwed = STRIKE_OWED_TICKS;
        }
        if (kind.distance > 0.0) {
            this.knocked.begin(level);
        }
        this.attackCooldown = Math.max(this.attackCooldown, kind.ticks);
        closeIn(kind.ticks + KnockedBack.CLOSING_IN);
        triggerAnim("action", kind.clip);
    }

    /**
     * Whether his next attack at {@code target} is the tail strike he owes him: King Ghidorah, who's just had him on the
     * ground, on the ground himself and not too far off. (Not G-Ghidorah, nor one turning into him: that's his breath's.)
     */
    public boolean strikesFirst(@Nullable LivingEntity target) {
        return this.strikeOwed > 0 && target instanceof KingGhidorahEntity ghidorah && !(target instanceof GGhidorahEntity)
                && ghidorah.isAlive() && !ghidorah.isFlying() && !ghidorah.isTransformingToG()
                && distanceToSqr(target) < STRIKE_OWED_RANGE * STRIKE_OWED_RANGE;
    }

    /** Whether {@code target}'s near enough for it: his tail comes right round him, further out than his claws reach. */
    private boolean inTailReach(LivingEntity target) {
        double d = target.position().subtract(position()).horizontalDistance();
        double dy = target.getY() - getY();
        return onGround() && !isSwimmingAtSurface() && nearSide(target, d) <= tailWhipReach() && Math.abs(dy) < 12.0 * bodyScale();
    }

    /** For this long he does nothing but walk at his rival (his own blow drove him back, or he's been driven back himself). */
    void closeIn(int ticks) {
        this.closingInTicks = Math.max(this.closingInTicks, ticks);
    }

    /** Let go of at the top of King Ghidorah's lift: hurled down at the ground (not left to drop), struggling as he goes. */
    void hurlDown() {
        this.hurledDown = true;
        this.liftHeldTicks = 0;
        triggerAnim("action", "hurled");        // (his body swinging level: it's what hits the ground)
    }

    /** Whether he's lying on the ground, slammed down or knocked out by King Ghidorah, to get up in a moment. */
    public boolean isFelled() {
        return this.knocked != null && this.knocked.lying();
    }

    /** Whether he's staggering, driven back (or slammed) by King Ghidorah (the game tests, the harness). */
    public boolean isKnockedBack() {
        return this.knocked != null;
    }

    /** Whether he's closing in on his rival again, after one of them was knocked back. */
    public boolean isClosingIn() {
        return this.closingInTicks > 0;
    }

    private void tickThrown(ServerLevel level) {
        if (this.closingInTicks > 0) {
            this.closingInTicks--;
        }
        if (this.strikeOwed > 0 && this.knocked == null && getTarget() instanceof KingGhidorahEntity) {
            this.strikeOwed--;
        }
        if (this.knocked != null) {
            if (this.knocked.by().isAlive() && !this.knocked.kind().fells()) {
                faceTowards(this.knocked.by(), 10.0F, 0.0F);        // (not turning as he lies there)
            }
            if (this.knocked.sliding()) {
                smashBlocks(level, this.knocked.away());
            }
            if (!this.knocked.tick(level)) {
                this.knocked = null;
            }
        }
    }

    /** Hurled down: straight at the ground, and the crash as he hits it. */
    private void tickHurled(ServerLevel level) {
        if (!this.hurledDown) {
            return;
        }
        if (offTheGround() && isAlive() && !isPassenger()) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x * 0.5, Math.min(v.y, -HURLED_SPEED), v.z * 0.5);
            return;
        }
        this.hurledDown = false;
        KnockedBack.crash(level, this);
        LivingEntity by = getTarget() != null ? getTarget() : this;
        // (on dry land his whole body hits it: he lies there 2 s, and gets up. Into the sea, he's only jolted)
        stagger(by, isInWater() || isSwimmingAtSurface() ? KnockedBack.Kind.JOLTED : KnockedBack.Kind.SLAMMED);
    }

    /** Seconds into the charge animation (client side), for the dorsal plates lighting up one by one. */
    public float getChargeSeconds(float partialTick) {
        if (isSeaBreathing()) {
            // (at sea his plates go by the script's own ticks: this is how far off his firing is, for whatever goes by that)
            return Math.max(0.0F, (float) (seaTick(partialTick) - SeaBreath.FIRE) / 20.0F + BEAM_SECONDS);
        }
        return Math.max(0.0F, this.tickCount - this.chargeChangedTick + partialTick - ANIM_TRANSITION) / 20.0F;
    }

    /** (Client) whether his beam's out. */
    public boolean isBeamOn() {
        return getChargeState() == CHARGE_GLOWING && getChargeSeconds(0.0F) >= BEAM_SECONDS;
    }

    /** Seconds since the beam ended (client side), for the plates fading out. */
    public float getCoolingSeconds(float partialTick) {
        if (isSeaBreathing()) {
            return Math.max(0.0F, (float) (seaTick(partialTick) - SeaBreath.STOP) / 20.0F);
        }
        return Math.max(0.0F, this.tickCount - this.chargeChangedTick + partialTick) / 20.0F;
    }

    /** Extra head pitch (degrees, up) aiming the atomic breath at his target. */
    public float getAimPitch(float partialTick) {
        return level().isClientSide ? Mth.lerp(partialTick, this.aimO, this.aimClient) : this.entityData.get(DATA_AIM);
    }

    /** His head turned left or right of his body, aiming the atomic breath (degrees, to his right). */
    public float getAimYaw(float partialTick) {
        return level().isClientSide ? Mth.lerp(partialTick, this.aimYawO, this.aimYawClient) : this.entityData.get(DATA_AIM_YAW);
    }

    /** Whether the walk cycle (played at {@link #WALK_ANIM_SPEED}) is the current animation. */
    public boolean isWalkAnimation() {
        return this.walkAnimation;
    }

    /** Skips the emerge-and-roar entrance (used by the game tests). */
    public void skipIntro() {
        setPhase(Phase.ACTIVE);
    }

    /** Starts him off rising to his feet with a roar instead of emerging from the ground (a burnt Odo Island Monster). */
    public void awaken() {
        setPhase(Phase.RISING);
    }

    public int getBreathCooldown() {
        return this.breathCooldown;
    }

    /** For the game tests: keeps him from charging his atomic breath. */
    public void setBreathCooldown(int ticks) {
        this.breathCooldown = ticks;
    }

    /** Ticks before he may use his atomic breath for the first time since he appeared. */
    public int getFirstBreathDelay() {
        return this.firstBreathDelay;
    }

    /** For the game tests: lets him use his atomic breath right away (or not for a while). */
    public void setFirstBreathDelay(int ticks) {
        this.firstBreathDelay = ticks;
    }

    private void setChargeState(int state) {
        if (state == CHARGE_NONE && isSeaBreathing()) {
            this.entityData.set(DATA_SEA_BREATH, 0L);       // (over, or cut short, whatever by)
            this.breathAt = null;
            this.seaLine = null;
        }
        this.entityData.set(DATA_CHARGE, state);
    }

    private void setSurfaceSwimming(boolean swimming) {
        if (swimming != isSwimmingAtSurface()) {
            this.entityData.set(DATA_SWIMMING, swimming);
        }
    }

    private void setPhase(Phase phase) {
        this.entityData.set(DATA_PHASE, phase.ordinal());
        this.phaseTicks = 0;
        if (phase != Phase.ACTIVE && this.rearTicks >= 0) {
            endRear();
        }
        switch (phase) {
            case COLLAPSING -> {
                this.chargeTicks = -1;
                this.pendingHitTicks = -1;
                this.entityData.set(DATA_TAIL_GLOW, false);
                this.stunTicks = 0;
                this.knocked = null;
                this.closingInTicks = 0;
                this.entityData.set(DATA_SPENT, false);
                setChargeState(CHARGE_NONE);
                this.entityData.set(DATA_AIM, 0.0F);
                this.entityData.set(DATA_AIM_YAW, 0.0F);
                setTarget(null);
                this.bossEvent.setVisible(false);
            }
            case DEAD -> this.bossEvent.setVisible(false);
            case EMERGING -> {
                setHealth(getMaxHealth());
                this.lastStandUsed = false;
                this.answeredTanks = false;
                this.bossEvent.setVisible(true);
            }
            case RISING -> {
                this.bossEvent.setVisible(true);
                if (level() instanceof ServerLevel level) {
                    broadcastRoar(level, ModSounds.GODZILLA_ROAR2.get());   // (animation.gojira.roar2)
                    roarShatters(level);
                }
            }
            case ACTIVE -> {
                this.bossEvent.setVisible(true);
                this.angryTicks = 0;
                this.breathCooldown = 0;
                takeOnFoe();
            }
        }
    }

    /** Everything that isn't the active phase, charging, or a naval-mine stun keeps him rooted. */
    @Override
    protected boolean isImmobile() {
        boolean rootedByAttack = this.pendingHitTicks >= 0 && this.pendingAttack != Attack.SWIM_BITE;
        return super.isImmobile() || inChase() || heldForScene() || !isActive() || isCharging() || this.stunTicks > 0 || rootedByAttack || this.roaringTicks > 0
                || this.rearTicks >= 0 || this.knocked != null || this.hurledDown;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (this.battle != null) {
            return this.battleUpright ? super.getDimensions(pose) : SWIM_SIZE.scale((float) bodyScale());
        }
        if (this.seaUpright) {
            return SEA_BREATH_SIZE;
        }
        return isSwimmingAtSurface() && !isReared() ? SWIM_SIZE.scale((float) bodyScale()) : super.getDimensions(pose);
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (this.battle != null) {
            fight(this.battle);
        }
        SeaAround.shoulderBoats(this);
        walkTick();
        seaBreathTick();
        if (!(level() instanceof ServerLevel level)) {
            liveTick();
            this.aimO = this.aimClient;
            this.aimClient = Mth.approach(this.aimClient, this.entityData.get(DATA_AIM), 4.0F);
            this.aimYawO = this.aimYawClient;
            this.aimYawClient = Mth.approach(this.aimYawClient, this.entityData.get(DATA_AIM_YAW), 5.0F);
            updateBeamReach(isBeamOn());
            if (getBurnTicks() > 0) {
                burnEffects();
            }
            if (getJawTicks() > 0) {
                jawWoundEffects();
            }
            float whipYaw = tailWhipYaw(1.0F);
            if (!Float.isNaN(whipYaw)) {
                // (his yaw kept on the whip's own on this client too, so he's facing as it left him when it ends)
                setYRot(whipYaw);
                this.yBodyRot = whipYaw;
                this.yHeadRot = whipYaw;
            }
            return;
        }
        this.phaseTicks++;
        TakaoEncounterController.look(level, this);
        if (!isActive() && (holdsMine() || getJawTicks() > 0)) {
            letGoOfMine(false);                 // (brought down: whatever he held drops, his jaw's whole again as he lies)
            this.entityData.set(DATA_JAW, 0);
        }
        if (getBurnTicks() > 0) {
            this.entityData.set(DATA_BURNS, getBurnTicks() - 1);
        }
        if (getFullBurnTicks() > 0) {
            this.entityData.set(DATA_FULL_BURNS, getFullBurnTicks() - 1);
        }
        if (this.fullPowerCooldown > 0) {
            this.fullPowerCooldown--;
        }
        if (this.liftHeldTicks > 0) {
            this.liftHeldTicks--;
        }
        tickHurled(level);
        boolean held = isAlive() && (getVehicle() instanceof KingGhidorahEntity || this.liftHeldTicks > 0 || this.hurledDown);
        if (held != isHeldAloft()) {
            this.entityData.set(DATA_HELD, held);
        }
        this.bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        if (this.tickCount % 4 == 0 && !inChase()) {
            updateSwimming(level);
        }

        switch (getPhase()) {
            case EMERGING -> {
                if (this.phaseTicks == 1) {
                    ModNetwork.shake(level, position(), 96.0, 0.5F, 7.0F);
                }
                if (this.phaseTicks >= EMERGE_TICKS) {
                    setPhase(Phase.RISING);
                }
            }
            case RISING -> {
                if (this.phaseTicks == 16) {
                    ModNetwork.shake(level, position(), 128.0, 1.0F, 2.5F);
                }
                if (this.phaseTicks >= RISE_TICKS) {
                    setPhase(Phase.ACTIVE);
                }
            }
            case COLLAPSING -> {
                if (this.phaseTicks == 15) {
                    ModNetwork.shake(level, position(), 128.0, 1.5F, 2.0F);
                    ModNetwork.sendNear(level, position(), 256.0, new FxPacket(FxPacket.Type.STOMP, position(), 3.0F, 0.0F));
                }
                if (this.phaseTicks >= COLLAPSE_TICKS) {
                    setPhase(Phase.DEAD);
                }
            }
            case DEAD -> {
                if (isDeadOrDying()) {
                    break;                      // (he's not getting up: tickDeath)
                }
                if (this.defeat == Defeat.FALL) {
                    if (this.phaseTicks >= FALLEN_TICKS) {
                        fallForGood();
                    }
                } else if (this.phaseTicks >= (this.defeat == Defeat.RECOVER ? recoverTicks() : downedTicks())) {
                    if (this.defeat == Defeat.EVOLVE) {
                        evolve(level);
                    } else {
                        if (this.defeat == Defeat.RECOVER) {
                            this.strikeOwed = STRIKE_OWED_TICKS;        // (King Ghidorah's doing: he'll have his tail for it)
                            this.hunted = this.foe;
                            this.huntedAt = position();
                        }
                        this.defeat = Defeat.NONE;
                        setPhase(Phase.EMERGING);
                    }
                }
            }
            case ACTIVE -> {
                if (!inChase() && !heldForScene()) {
                    activeTick(level);
                }
            }
        }

        if (this.blackRainTicks >= 0 && --this.blackRainTicks < 0) {
            startBlackRain(level);
        }
    }

    /** How far on his walk is now, by how far he's just gone (both sides, each by what it sees of him). */
    private void walkTick() {
        double dx = getX() - this.xo;
        double dy = Math.max(0.0, getY() - this.yo);
        double dz = getZ() - this.zo;
        this.groundSpeed += (Math.sqrt(dx * dx + dy * dy + dz * dz) - this.groundSpeed) * 0.35;
        this.walkPace = Mth.clamp(this.groundSpeed / (STRIDE * bodyScale()), 0.25, 1.5);
        this.walkClock += this.walkPace;
    }

    /** Whether his walk has just gone past {@code at} in its clip, from {@code before}. */
    private boolean stepped(double before, int at) {
        return this.walkClock >= at && Math.floor((this.walkClock - at) / WALK_CYCLE) > Math.floor((before - at) / WALK_CYCLE);
    }

    /** (Client side) where he is in his walk, for its clip. */
    double walkClock(double partialTick) {
        return this.walkClock - this.walkPace * (1.0 - partialTick);
    }

    /** How fast his walk's going (1: as its clip was made), for the in-game checks. */
    public double walkPace() {
        return this.walkPace;
    }

    private void activeTick(ServerLevel level) {
        if ((this.tickCount + getId()) % 20 == 0) {
            tickPersonality(level); // (once a second, each Godzilla on his own tick of it)
        }
        if ((this.tickCount + getId()) % 10 == 0) {
            irradiateSeaLife(level, this, position().add(0.0, 4.0 * bodyScale(), 0.0), SEA_LIFE_RADIUS * bodyScale());
        }
        tickPreview();
        this.instincts.tick(level);
        if (this.tickCount % 5 == 0 && !preferRival(level) && this.tickCount % 10 == 0 && !huntBoats(level)) {
            preferPlanes(level);
        }
        this.warship.tick(level);
        this.wayHome.tick(level);
        if (isRemoved()) {
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !isValidTarget(target))) {
            setTarget(null);
            target = null;
        }
        if (target != null && Rivals.rivals(this, target) && !isNoAi()) {
            seeRival(target);
        }

        if (this.tickCount % AURA_INTERVAL == 0) {
            radiationAura(level);
        } else if (inhaleKnockout()) {
            kamikaze(level); // (breathing in, every tick: a plane flown in fast is caught before it's through him)
        }
        if (isTailGlowing() && this.pendingAttack != Attack.TAIL_STRIKE && this.pendingAttack != Attack.TAIL_STRIKE_SNAP
                && this.pendingAttack != Attack.TAIL_STRIKE_GLOW && !isStrikeWhip()) {
            this.entityData.set(DATA_TAIL_GLOW, false); // (a tail strike cut short)
        }
        tickFaceStrikes(level);

        if (this.answeredTanks && getHealth() >= getMaxHealth()) {
            this.answeredTanks = false; // (healed whole again: the tanks can bring it on him again)
        }
        if (this.lastStandUsed && !this.lastStand && getHealth() >= getMaxHealth() * 0.5F) {
            this.lastStandUsed = false; // (healed to half his health: another last stand's his, if mines bring him low again)
        }
        if (target == null) {
            this.angryTicks = 0;
            // (going back to the sea he keeps his wounds, to come back with)
            if (this.tickCount % REGEN_INTERVAL == 0 && getHealth() < getMaxHealth() && !this.wayHome.owed()) {
                heal((float) (getMaxHealth() * Config.CALM_REGEN_PERCENT.get() / 100.0));
            }
        } else {
            this.angryTicks++;
        }

        if (this.firstBreathDelay > 0) {
            this.firstBreathDelay--;
        }
        if (this.breathCooldown > 0) {
            // (a shorter interval set in the config menu takes effect right away)
            this.breathCooldown = Math.min(this.breathCooldown - 1, Config.ATOMIC_BREATH_COOLDOWN.get() * 20);
        }
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        if (this.demolitionRest > 0) {
            this.demolitionRest--;
        }
        if (this.cutDownTicks > 0) {
            this.cutDownTicks--;
        }
        if (this.stunTicks > 0) {
            this.stunTicks--;
        }
        tickThrown(level);
        tickRoarTimer();

        if (this.chargeTicks >= 0) {
            tickCharge(level, target);
        } else {
            updateAim((Vec3) null);
            // (Minus Zero's breath at King Ghidorah the moment his roar at seeing him is over: no waiting, near or far)
            boolean atRival = this.breathAfterRoar && target != null && Rivals.rivals(this, target)
                    || finishingBreathAt(target);
            // (only with his feet on the ground: not carried, not hauled up or falling, so it's from his mouth, where he stands)
            if (target != null && seaBreathReady(level, target)) {
                beginSeaBreath();
            } else if (target != null && this.stunTicks <= 0 && this.pendingHitTicks < 0 && this.roaringTicks <= 0 && !isSwimmingAtSurface()
                    && this.entityData.get(DATA_MOUTH_MINE) < 0 && this.knocked == null && !this.hurledDown
                    && this.closingInTicks <= 0 && !isPassenger() && onGround() && !holdsBreathAt(target) && !isIntimidating() && !displayDue()
                    && !strikesFirst(target)
                    && (atRival || this.angryTicks >= ANGER_DELAY && this.breathCooldown <= 0 && this.firstBreathDelay <= 0
                    && farEnoughToBreathe(target))) {
                this.breathAfterRoar = false;
                // (his Full Power breath if it's his to use: always so after his roar on first seeing King Ghidorah;
                // his finishing beam at King Ghidorah is his ordinary one)
                // (and G-Ghidorah's is his ordinary one: it's his two beams that end him)
                beginCharge(fullPowerReady() && !finishingBreathAt(target) && !(target instanceof GGhidorahEntity));
                if (target instanceof GGhidorahEntity g && this instanceof GodzillaMinusZeroEntity zero) {
                    g.answerBreath(zero);
                }
            }
        }

        if (this.rearTicks >= 0) {
            tickRear();
        }
        tickSnarl();
        tickHeadUp();
        if (isSwimmingAtSurface() && !this.swimsUnder && this.pendingHitTicks < 0 && !isReared() && heldMine() == null && getJawTicks() <= 0
                && !isIntimidating() && !isSnarling() && !keepsHeadUp() && !isSeaBreathing()) {
            if (++this.swimPeekTicks >= SWIM_PEEK_INTERVAL) {
                startPeek();
            } else if (this.peekAge >= 0) {
                this.peekAge++;
            }
        } else {
            this.swimPeekTicks = 0;
            this.peekAge = -1;
        }
        tickMouthMine(level);
        tickJaw();

        if (this.pendingHitTicks >= 0) {
            if (this.pendingAttack == Attack.TAIL_WHIP) {
                // (his whip turns him itself)
            } else if (target != null) {
                faceTowards(target, 3.0F, 0.0F);
            } else if (getHuntedBoat() != null) {
                faceTowards(getHuntedBoat(), 3.0F, 0.0F);
            } else if (this.warship.engaged() != null) {
                Vec3 side = WarshipFight.side(this.warship.engaged(), this);
                faceTowards(side.x, side.z, 3.0F);
            }
            if (--this.pendingHitTicks < 0 && this.pendingAttack != null) {
                Attack attack = this.pendingAttack;
                this.pendingAttack = null;
                performAttack(level, attack, target); // (it may line up a follow-up hit)
                if (target instanceof KingGhidorahEntity king && this.pendingAttack == null && this.whip == null && !isHarmless()
                        && !Rivals.struck(king, this, this.attackSerial)) {
                    king.sees(this);            // (a miss: he's open)
                }
            }
        }
        if (this.whip != null) {
            // (anything that cut it short, a charge, a mine in his mouth, a roar, being brought down, ends it here)
            if (this.pendingAttack != Attack.TAIL_WHIP || this.pendingHitTicks < 0 || !isActive() || isPassenger()
                    || !this.whip.tick(level)) {
                endTailWhip();
            }
        }

        double dx = getX() - this.xo;
        double dz = getZ() - this.zo;
        boolean moving = dx * dx + dz * dz > 0.0004;
        if (moving && !isSwimmingAtSurface() && this.whip == null && this.knocked == null) {
            // (walking: not turned round by his tail whip, which has its own footwork, TailWhip's)
            this.stillTicks = 0;
            double before = this.walkClock - this.walkPace;
            if (stepped(before, RIGHT_STEP)) {
                footfall(level, 1.0);
            } else if (stepped(before, LEFT_STEP)) {
                footfall(level, -1.0);
            }
        } else if (++this.stillTicks > 6) {
            this.walkClock = -ANIM_TRANSITION;
        }
        climb();
        if ((moving || this.horizontalCollision) && this.tickCount % 5 == 0) {
            smashBlocks(level);
        } else if (this.tickCount % 40 == 0 && !isNoAi() && onGround() && !isSwimmingAtSurface()) {
            smashBlocks(level, Vec3.ZERO);          // (standing on something built: it doesn't bear him)
        }
    }

    /**
     * Minus Zero: King Ghidorah within Rivals.RANGE of him comes before anything else (mobs, players, boats, planes): he's
     * his target. Returns whether he's after him.
     */
    private boolean preferRival(ServerLevel level) {
        LivingEntity rival = isNoAi() ? null : Rivals.nearest(level, this);     // (with no AI, he goes for nothing)
        if (rival == null && hunt(level)) {
            return true;
        }
        if (rival == null) {
            if (!(getTarget() != null && Rivals.rivals(this, getTarget()))) {
                this.rivalSeen = null;      // (gone: the next time he comes, he's seen anew; his breath at him not owed)
                this.breathAfterRoar = false;
            }
            return false;
        }
        if (getTarget() != rival) {
            setTarget(rival);
        }
        return true;
    }

    /** The King Ghidorah who brought him down, whom he's after wherever in the world he goes, and where he was last. (Saved.) */
    @Nullable
    private UUID hunted;
    @Nullable
    private Vec3 huntedAt;

    /** The King Ghidorah he's hunting since he got up again, or null (game tests). */
    @Nullable
    public UUID getHunted() {
        return this.hunted;
    }

    /**
     * Up again after King Ghidorah brought him down: after him, however far, till one of them's dead. Where he is, loaded
     * or not, his storm's or his flight's record says. Returns whether he's hunting him.
     */
    private boolean hunt(ServerLevel level) {
        if (this.hunted == null || isNoAi()) {
            return false;
        }
        Entity e = level.getEntity(this.hunted);
        Vec3 at = e != null ? e.position() : KingGhidorahConquest.whereabouts(level, this.hunted);
        if (at == null && this.huntedAt != null && !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(BlockPos.containing(this.huntedAt)))) {
            at = this.huntedAt;         // (where he was last: nobody's near there)
        }
        if (at == null || e != null && !e.isAlive()) {
            this.hunted = null;
            this.huntedAt = null;
            return false;
        }
        this.huntedAt = at;
        KingGhidorahEntity.keepLoaded(level, position());       // (on his way with no player about)
        LivingEntity king = e instanceof KingGhidorahEntity g && Rivals.fighting(g) ? g : null;
        if (getTarget() != king) {
            setTarget(king);
        }
        return true;
    }

    /** How far Minus Zero follows King Ghidorah when he flies off to get away (his retreat: he follows him all the way). */
    public static final double CHASE_RANGE = 480.0;

    /**
     * Minus Zero doesn't let King Ghidorah go while he's flying off to get away (his retreat): no other target, and
     * not out of range (his target goals would drop him past their range); he follows him till he lands.
     */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity current = getTarget();
        if (current != null && current != target && followingRetreat(current)) {
            return;
        }
        if (target != null && !level().isClientSide && (this.battle != null || isKeepingAway() && !Rivals.foes(this, target))) {
            return; // (his battle with the Takao, and as he makes off after it: nobody)
        }
        if (target != null && !level().isClientSide && this.hunted != null && !Rivals.foes(this, target)) {
            return; // (hunting King Ghidorah: nobody else)
        }
        if (target != null && !level().isClientSide && distractsFromBoat(target)) {
            return; // (after the Shinsei Maru in the water: nothing else will do until she's gone)
        }
        super.setTarget(target);
    }

    /**
     * The Shinsei Maru he's after in the water: his main focus, until she's gone (sunk, or out of the water or his
     * reach), when he's swimming or in the water and she's afloat. Null when there's none.
     */
    @Nullable
    public ShinseiMaruEntity boatInFocus() {
        ShinseiMaruEntity boat = getHuntedBoat();
        return boat != null && boat.isAfloat() && (isSwimmingAtSurface() || isInWater()) ? boat : null;
    }

    /**
     * Whether going after {@code entity} would take him off the Shinsei Maru he's hunting ({@link #boatInFocus}): it's
     * not one of her crew (aboard her), nor King Ghidorah, so fish, other mobs, players swimming or on the shore,
     * planes overhead all wait until she's destroyed.
     */
    private boolean distractsFromBoat(LivingEntity entity) {
        ShinseiMaruEntity boat = boatInFocus();
        return boat != null && entity.getVehicle() != boat && !Rivals.foes(this, entity);
    }

    private boolean followingRetreat(LivingEntity rival) {
        return !level().isClientSide && !isNoAi() && isActive() && rival instanceof KingGhidorahEntity ghidorah
                && Rivals.rivals(this, ghidorah) && Rivals.fighting(ghidorah) && ghidorah.isRetreating()
                && distanceToSqr(ghidorah) < CHASE_RANGE * CHASE_RANGE;
    }

    /**
     * Minus Zero, his rival seen (within Rivals.RANGE: at their size, over whatever's between them) for the first time:
     * he roars (the roar animation), and his breath follows the moment it's over (breathAfterRoar: charged and fired at
     * him, however near or far, whatever the cooldown).
     */
    private void seeRival(LivingEntity rival) {
        if (this instanceof GodzillaMinusZeroEntity zero && rival instanceof KingGhidorahEntity king && level() instanceof ServerLevel level
                && RivalSceneController.meet(level, zero, king)) {
            return;
        }
        if (rival.getUUID().equals(this.rivalSeen) || isCharging() || this.pendingHitTicks >= 0 || this.stunTicks > 0
                || isSwimmingAtSurface()) {
            return;
        }
        this.rivalSeen = rival.getUUID();
        this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
        getNavigation().stop();
        this.roaringTicks = roarFor(RoarMood.AGGRESSIVE);
        this.breathAfterRoar = true;
    }

    /**
     * King Ghidorah, struck down to a quarter of his health, flies back from him to turn into G-Ghidorah
     * ({@link KingGhidorahEntity#startGTransform}): he stands where he is and roars after him, whatever he was about cut
     * short, and waits. (A beam of his that's out already isn't.)
     */
    void roarAfter(KingGhidorahEntity g) {
        this.rivalSeen = g.getUUID();
        if (!isActive() || isNoAi() || isBeamFiring() || this.stunTicks > 0 || isSwimmingAtSurface() || isPassenger() || isIntimidating()) {
            return;
        }
        if (isCharging()) {
            cancelBreath();
        }
        if (this.whip != null) {
            endTailWhip();
        }
        this.pendingAttack = null;
        this.pendingHitTicks = -1;
        this.breathAfterRoar = false;
        setTarget(g);
        getNavigation().stop();
        this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
        this.roaringTicks = roarFor(RoarMood.AGGRESSIVE);
    }

    /** Minus One: King Ghidorah, met for the first time, roars at him, and he roars back (Minus Zero roars of himself: seeRival). */
    void roarBackAt(KingGhidorahEntity g) {
        if (this instanceof GodzillaMinusZeroEntity || !isActive() || isNoAi() || isCharging() || this.pendingHitTicks >= 0 || this.stunTicks > 0
                || this.battle != null || isSwimmingAtSurface() || isPassenger()) {
            return;
        }
        setTarget(g);
        getNavigation().stop();
        this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
        this.roaringTicks = roarFor(RoarMood.AGGRESSIVE);
    }

    /** For the in-game checks and tests: whether his breath is to follow his roar at his rival. */
    public boolean breathesAfterRoar() {
        return this.breathAfterRoar;
    }

    /**
     * Which attack of his a blow is (Rivals: an attack lands once): his breath's first beam and blast, or its second
     * (Minus Zero's), by when he began charging; else the attack he made.
     */
    public long rivalAttackId(DamageSource source) {
        if (source.is(ModDamageTypes.ATOMIC_BREATH)) {
            boolean second = doubleBeam() && this.chargeTicks >= SURGE_TICK;
            return (1L << 40) + this.chargeStartTime * 2 + (second ? 1 : 0);
        }
        return this.attackSerial;
    }

    /** Whether a blow of his is a heavy one (Rivals.HEAVY): his atomic breath (its beams, their blasts). */
    public boolean heavyRivalAttack(DamageSource source) {
        return source.is(ModDamageTypes.ATOMIC_BREATH);
    }

    /**
     * In the water, the Shinsei Maru is his main focus: the nearest one afloat within his follow range comes before
     * anything else (planes too). Whoever is aboard her (her helmsman first) is his target; with nobody aboard, he goes
     * for the boat itself and bites (or claws) her to pieces. Returns whether he's hunting one.
     */
    private boolean huntBoats(ServerLevel level) {
        if (!isInWater() && !isSwimmingAtSurface() || isKeepingAway()) {
            this.huntedBoat = null;
            return false;
        }
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        ShinseiMaruEntity nearest = null;
        double best = range * range;
        for (ShinseiMaruEntity boat : level.getEntitiesOfClass(ShinseiMaruEntity.class, getBoundingBox().inflate(range),
                b -> b.isAlive() && b.isAfloat())) {
            double d = boat.distanceToSqr(this);
            if (d < best) {
                best = d;
                nearest = boat;
            }
        }
        this.huntedBoat = nearest;
        if (nearest == null) {
            return false;
        }
        LivingEntity crew = null;
        for (Entity rider : nearest.getPassengers()) {
            if (rider instanceof LivingEntity living && living.isAlive() && isValidTarget(living)) {
                crew = living;
                break;
            }
        }
        if (getTarget() != crew) {
            setTarget(crew);
        }
        return true;
    }

    /** The Shinsei Maru he's hunting, if he still is. */
    @Nullable
    public ShinseiMaruEntity getHuntedBoat() {
        ShinseiMaruEntity boat = this.huntedBoat;
        return boat != null && boat.isAlive() ? boat : null;
    }

    /** Whoever is flying a Shinden becomes his target (the plane itself, not its pilot). */
    private void preferPlanes(ServerLevel level) {
        LivingEntity target = getTarget();
        if (target != null && target.getVehicle() instanceof ShindenEntity plane && plane.isAlive()) {
            setTarget(plane);
            return;
        }
        if (target instanceof ShindenEntity) {
            return;
        }
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        ShindenEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (ShindenEntity plane : level.getEntitiesOfClass(ShindenEntity.class, getBoundingBox().inflate(range),
                p -> p.isAlive() && p.isVehicle() && isValidTarget(p))) {
            double d = plane.distanceToSqr(this);
            if (d < best && d <= range * range) {
                best = d;
                nearest = plane;
            }
        }
        if (nearest != null) {
            setTarget(nearest);
        }
    }

    /**
     * animation.gojira.idle timeline: everything near him gets Radiation (unless it's in a hazmat suit), and planes
     * that fly too close explode.
     */
    private void radiationAura(ServerLevel level) {
        int radius = Config.AURA_RADIUS.get();
        if (radius > 0) {
            int amplifier = Config.AURA_WITHER_AMPLIFIER.get();
            for (LivingEntity entity : nearby(radius)) {
                if (!(entity instanceof GodzillaEntity)) {
                    Radiation.irradiate(entity, 600, amplifier, this);
                }
            }
            if (this.tickCount % 80 == 0) {
                level.playSound(null, getX(), getY() + 4.0, getZ(), ModSounds.GODZILLA_RADIATION.get(), SoundSource.HOSTILE,
                        Math.max(1.0F, (radius + 8) / 16.0F), 1.0F);
            }
        }

        kamikaze(level);
    }

    /**
     * Planes flown within shindenKamikazeDistance of him blow up (and breathing in, one with a pilot, or just bailed out
     * of, brings him down as it does: {@link #shindenBlownUp}).
     */
    private void kamikaze(ServerLevel level) {
        int kamikaze = Config.SHINDEN_KAMIKAZE_DISTANCE.get();
        if (kamikaze > 0) {
            for (ShindenEntity shinden : level.getEntitiesOfClass(ShindenEntity.class, getBoundingBox().inflate(kamikaze))) {
                if ((getBurnTicks() > 0 || inhaleKnockout()) && headingForFace(shinden)) {
                    continue; // burnt, or breathing in: let it through to his face (checked every tick: tickFaceStrikes)
                }
                shinden.explode();
            }
        }
    }

    /**
     * A Shinden flown by {@code pilot} (or that {@code pilot} has just bailed out of) has blown up: any Godzilla breathing
     * in before his beam ({@link #isInhaling}, shindenInhaleKnockout) that it went off on (as close as
     * shindenKamikazeDistance, or touching him) is brought down by it, all his health gone at once.
     */
    public static void shindenBlownUp(ServerLevel level, ShindenEntity plane, Player pilot) {
        double reach = Math.max(Config.SHINDEN_KAMIKAZE_DISTANCE.get(), PLANE_TOUCHING);
        AABB box = plane.getBoundingBox();
        for (GodzillaEntity godzilla : level.getEntitiesOfClass(GodzillaEntity.class, box.inflate(reach + 128.0))) {
            if (!godzilla.isActive() || !godzilla.inhaleKnockout()) {
                continue;
            }
            Vec3 face = godzilla.facePosition();
            Vec3 nearest = new Vec3(Mth.clamp(face.x, box.minX, box.maxX), Mth.clamp(face.y, box.minY, box.maxY),
                    Mth.clamp(face.z, box.minZ, box.maxZ));
            boolean onHim = godzilla.getBoundingBox().inflate(reach).intersects(box)
                    || nearest.distanceTo(face) <= godzilla.faceRadius() + reach;
            if (onHim) {
                godzilla.knockOut(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, plane, pilot));
            }
        }
    }

    /** (with shindenKamikazeDistance 0: a plane going off this close to him has gone off on him) */
    private static final double PLANE_TOUCHING = 4.0;

    /**
     * One of his feet comes down (animation.gojira.walking's footfalls, add-on big_steps timeline): the ground
     * shakes, everything close by is hurt, and what he stepped on is crushed into a footprint.
     */
    private void footfall(ServerLevel level, double side) {
        Vec3 foot = locator(side * FOOT_SIDE, 0.0, FOOT_FORWARD);
        ModNetwork.shake(level, foot, 100.0, 0.3F, 1.2F);
        float damage = Config.STEP_DAMAGE.get().floatValue();
        int radius = Config.STEP_RADIUS.get();
        if (radius > 0) {
            DamageSource source = ModDamageTypes.source(level, ModDamageTypes.STOMP, this);
            for (LivingEntity entity : nearby(radius)) {
                if (entity instanceof TankEntity tank && entity.getY() < getY() + 8.0) {
                    tank.wreck(source);     // (in his stomping radius: wrecked, whatever stepDamage is)
                } else if (damage > 0 && !(entity instanceof GodzillaEntity) && !Blasts.isPilot(entity) && entity.getY() < getY() + 8.0) {
                    entity.hurt(source, damage);
                }
            }
        }
        Building spared = sparedBuilding();
        boolean onIt = spared != null && Math.abs(foot.x - spared.x()) <= KNOCK_RADIUS + FOOT_HALF_LENGTH
                && Math.abs(foot.z - spared.z()) <= KNOCK_RADIUS + FOOT_HALF_LENGTH;
        if (!onIt && Config.FOOTPRINTS.get() && Config.GODZILLA_BREAKS_BLOCKS.get() && ForgeEventFactory.getMobGriefingEvent(level, this)) {
            Destruction.footprint(level, this, foot, this.yBodyRot, FOOT_HALF_WIDTH * bodyScale(), FOOT_HALF_LENGTH * bodyScale());
        }
    }

    // ------------------------------------------------------------------ swimming

    /** How deep the water has to be for him to swim rather than wade, and how shallow for him to stand again. */
    protected double swimStartDepth() {
        return SWIM_START_DEPTH * bodyScale();
    }

    protected double swimStopDepth() {
        return SWIM_STOP_DEPTH * bodyScale();
    }

    /** How deep the water is where he is (server side, blocks; 0: he isn't in it). */
    protected double waterDepth() {
        return this.swimDepth;
    }

    /** Finds the water surface and depth under him; deep water makes him swim at the surface. */
    private void updateSwimming(ServerLevel level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(getX(), getY() + 0.5, getZ());
        if (!isActive() || !level.getFluidState(pos).is(FluidTags.WATER)) {
            this.swimDepth = 0.0;
            setSurfaceSwimming(false);
            return;
        }
        int y0 = pos.getY();
        int top = y0;
        while (top < y0 + 64 && level.getFluidState(pos.setY(top + 1)).is(FluidTags.WATER)) {
            top++;
        }
        int bed = y0;
        while (bed > level.getMinBuildHeight() && level.getFluidState(pos.setY(bed - 1)).is(FluidTags.WATER)) {
            bed--;
        }
        double surface = top + 0.9;
        double depth = surface - bed;
        // (an encounter's or his own: kept under, out of sight, where the water's deep enough; else at the surface)
        this.swimsUnder = swimsUnder(depth) && !isSnarling() && !keepsHeadUp() && !isSeaBreathing();
        this.swimDepth = depth;
        double sink = this.swimsUnder ? Math.max(SWIM_SINK * bodyScale(), Math.min(SUBMERGED_SINK * bodyScale(), depth - 2.0))
                : SWIM_SINK * bodyScale();
        this.swimY = surface - sink;
        if (isSwimmingAtSurface()) {
            // (reared up in the water for his last stand, he charges standing there: he doesn't sink to the bottom)
            if (depth < swimStopDepth() || isCharging() && !isReared() && !isSeaBreathing()) {
                setSurfaceSwimming(false);
            }
        } else if (depth >= swimStartDepth() && !isCharging()) {
            setSurfaceSwimming(true);
        }
    }

    /** While swimming he glides along the surface with no gravity; otherwise he walks (on the sea floor too). */
    @Override
    public void travel(Vec3 input) {
        if (this.battle != null) {
            calculateEntityAnimation(false);
            return;
        }
        if (!isSwimmingAtSurface()) {
            super.travel(input);
            return;
        }
        if (isControlledByLocalInstance()) {
            Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
            boolean reared = isReared();
            double speed = reared ? 0.0 : isSeaBreathing() ? this.seaPace : Math.max(0.0, input.z) * SWIM_SPEED * snarlPace();
            Vec3 v = getDeltaMovement();
            double vx = Mth.lerp(reared ? 0.3 : 0.08, v.x, forward.x * speed);
            double vz = Mth.lerp(reared ? 0.3 : 0.08, v.z, forward.z * speed);
            // (reared up, his feet sink to REAR_SINK, as he stands: quicker than he rises and falls swimming)
            double wantedY = reared ? this.swimY - (REAR_SINK - SWIM_SINK) * bodyScale() : this.swimY;
            double vy = reared ? Mth.clamp((wantedY - getY()) * 0.3, -0.8, 0.8) : Mth.clamp((wantedY - getY()) * 0.08, -0.25, 0.25);
            setDeltaMovement(vx, vy, vz);
            move(MoverType.SELF, getDeltaMovement());
            resetFallDistance();
        }
        calculateEntityAnimation(false);
    }

    // ------------------------------------------------------------------ atomic breath

    /**
     * The atomic breath is for things far off (minTargetDistance, 75 blocks by default): anything closer he walks up to
     * and attacks in melee (ChaseGoal). Only asked when he decides whether to start a charge, never during one.
     */
    boolean farEnoughToBreathe(LivingEntity target) {
        double min = this.breathMinDistance >= 0 ? this.breathMinDistance : Config.BREATH_MIN_TARGET_DISTANCE.get();
        return distanceToSqr(target) >= min * min;
    }

    /** For the game tests: overrides minTargetDistance for this Godzilla (a negative value goes back to the config's). */
    public void setBreathMinDistance(double blocks) {
        this.breathMinDistance = blocks;
    }

    /** Whether he's about to breathe on {@code target}, from where he stands: no climbing towards it first. */
    private boolean breathComing(@Nullable LivingEntity target) {
        return target != null && this.breathCooldown <= 0 && this.firstBreathDelay <= 40 && this.closingInTicks <= 0
                && !holdsBreathAt(target) && !strikesFirst(target) && farEnoughToBreathe(target);
    }

    private void tickCharge(ServerLevel level, @Nullable LivingEntity target) {
        boolean sea = isSeaBreathing();
        if (isPassenger() || offTheGround() || this.chargeTicks < fireTick() && holdsBreathAt(target)
                || sea && (!isSwimmingAtSurface() || isReared() || this.stunTicks > 0 || getJawTicks() > 0)) {
            // (carried off in King Ghidorah's talons or by anything, hauled up by his lift, falling: his breath is over;
            // it never fires from the air. Nor at a Shinden: Minus Zero, his target turned to one, chases it instead)
            cancelBreath();
            return;
        }
        if (this.breathVictim != null) {
            // (his beams on G-Ghidorah as they drive him back, and on where he was once he's blown apart)
            boolean there = this.breathVictim.isAlive() && !this.breathVictim.isRemoved();
            if (there) {
                this.breathVictimAt = this.breathVictim.chest();
            }
            target = there ? this.breathVictim : null;
        }
        this.chargeTicks++;
        TakaoEntity warship = this.warship.breathingOn();
        if (warship != null) {
            target = null;
            this.breathAt = WarshipFight.middle(warship);       // (she's under way: it goes where she goes)
        }
        if (this.chargeTicks == fireTick() && target instanceof KingGhidorahEntity) {
            this.breathedAt.add(target.getUUID());      // (his one breath at him: it's out)
        }
        if (sea) {
            seaAim(level, target);
        } else if (target != null) {
            if (this.chargeTicks < BEAM_START_TICK) {
                faceTowards(target, 4.0F, BEAM_YAW);
            } else if (this.chargeTicks < beamEndTick()) {
                faceTowards(target, 1.0F, BEAM_YAW); // the beam follows, slowly
            }
        } else if (this.breathAt != null && this.chargeTicks < BEAM_START_TICK) {
            faceTowards(this.breathAt.x, this.breathAt.z, 4.0F);
        } else if (warship != null && this.chargeTicks < beamEndTick()) {
            faceTowards(this.breathAt.x, this.breathAt.z, 1.0F);
        }
        if (!sea) {
            updateAim(this.chargeTicks >= beamEndTick() ? null : this.breathVictim != null ? this.breathVictimAt
                    : target instanceof GGhidorahEntity g ? g.chest() : target != null ? target.getBoundingBox().getCenter() : this.breathAt);
        }

        if (this.chargeTicks % 4 == 0 && this.chargeTicks >= (sea ? SeaBreath.LIGHTS : 0) && this.chargeTicks < fireTick() && !isHarmless()) {
            // animation.gojira.powered timeline: everything freezes, and it burns to stand close to him.
            int freeze = Config.CHARGE_FREEZE_RADIUS.get();
            if (freeze > 0) {
                for (Mob mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(freeze),
                        m -> !(m instanceof GodzillaEntity) && !(m instanceof ShindenEntity) && !(m instanceof NavalMineEntity))) {
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 255, false, false), this);
                }
            }
            DamageSource heat = ModDamageTypes.source(level, ModDamageTypes.RADIATION, this);
            for (LivingEntity entity : nearby(20)) {
                // (it burns the living: not a Shinden, which would otherwise be set off out of reach of bringing him
                // down as it closes in: see kamikaze)
                if (!(entity instanceof GodzillaEntity) && !Blasts.isPilot(entity) && !(entity instanceof ShindenEntity)) {
                    entity.hurt(heat, 1.0F);
                }
            }
            ModNetwork.shake(level, position(), 150.0, 0.05F + 0.3F * this.chargeTicks / fireTick(), 0.5F);
        }

        boolean surging = doubleBeam() && !sea && this.chargeTicks >= SURGE_TICK;
        if (this.chargeTicks >= fireTick() && this.chargeTicks < beamEndTick()
                && (this.chargeTicks - fireTick()) % (surging ? 2 : 4) == 0) {
            beamHits(level);
        }
        if (doubleBeam() && this.chargeTicks == SURGE_TICK) {
            // his second blast: plates punched down, and the ground shakes again as it fires (its sound, his own, is in
            // his charge animation: godzilla_minus_zero.2nd_fire_beam)
            ModNetwork.shake(level, position(), 220.0, 1.2F, 3.0F);
        }
        if (blastsAt(this.chargeTicks)) {
            if (this.breathVictim != null) {
                this.breathCooldown = Config.ATOMIC_BREATH_COOLDOWN.get() * 20;     // (his blast is G-Ghidorah's end: blowApart)
            } else {
                fireAtomicBlast(level);
            }
        }
        if (this.chargeTicks == beamEndTick()) {
            setChargeState(CHARGE_COOLING);
            // His roar as the beam dies out is a roar like any other: he stands until it's over (the charge ends with it),
            // and the roar he'd have let out on his own meanwhile is not owed afterwards.
            this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
            if (this.breathVictim != null && roarsOverTheDead()) {
                // (G-Ghidorah blown apart by it: he looks down, spent, SPENT_TICKS, and then he roars)
                this.entityData.set(DATA_SPENT, true);
                this.roaringTicks = SPENT_TICKS;
            } else if (!sea) {      // (at sea he sinks back into it, getting his breath)
                this.roaringTicks = breathRoarTicks();
                roarAfterBreath();
            }
            if (isFullPower()) {
                // his Full Power breath: raw burns and scars on his mouth, lips, round his eyes, over his head and his
                // chest, that stay a while, then slowly heal; and not again for 3 minutes
                this.fullPowerCooldown = FULL_POWER_COOLDOWN;
                this.entityData.set(DATA_FULL_BURNS, FULL_BURN_HOLD + FULL_BURN_HEAL);
                this.entityData.set(DATA_BURNS, FULL_BURN_HOLD + FULL_BURN_HEAL);
            } else {
                // the breath has burnt his own mouth raw
                this.entityData.set(DATA_BURNS, BURN_TICKS);
            }
            Vec3 mouth = mouthPosition();
            level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 8.0F, 0.5F);
        } else if (this.chargeTicks >= (isSpent() ? beamEndTick() + SPENT_TICKS : chargeLength())) {
            // back to his normal stance: nothing left over from before the charge, and on his way again
            boolean overTheDead = isSpent();
            this.entityData.set(DATA_SPENT, false);
            this.chargeTicks = -1;
            this.breathAt = null;
            this.breathVictim = null;
            this.warship.breathOver();
            this.angryTicks = 0;
            this.roaringTicks = 0;
            this.pendingHitTicks = -1;
            this.pendingAttack = null;
            this.entityData.set(DATA_AIM, 0.0F);
            this.entityData.set(DATA_AIM_YAW, 0.0F);
            getNavigation().stop();
            setChargeState(CHARGE_NONE);
            this.entityData.set(DATA_FULL_POWER, false);
            if (this.breathNearCity) {
                this.wayHome.owe();
            }
            if (overTheDead) {
                this.roaringTicks = victoryRoar();
                this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, this.roaringTicks);
            }
        }
    }

    /** Whether he looks down, spent, after the breath that killed G-Ghidorah, and then roars (Minus Zero). */
    protected boolean roarsOverTheDead() {
        return false;
    }

    /** His roar over G-Ghidorah's death: how long it has him standing (ticks). */
    protected int victoryRoar() {
        return roarFor(RoarMood.DOMINANCE);
    }

    /** Whether he's looking down, getting over the breath that killed G-Ghidorah (both sides). */
    public boolean isSpent() {
        return this.entityData.get(DATA_SPENT);
    }

    /**
     * Points his head at the target: tilted up at planes and down at things close by, and turned left or right
     * (up to {@link #MAX_AIM_YAW}) wherever it is, his body following round more slowly.
     */
    /** His head turned and tilted (slowly) towards {@code at}, where his beam's to go (null: straight ahead). */
    private void updateAim(@Nullable Vec3 at) {
        float wanted = 0.0F;
        float wantedYaw = 0.0F;
        if (at != null) {
            BeamPose pose = beamPose();
            Vec3 head = locator(pose.head().x, pose.head().y, pose.head().z);
            Vec3 to = at.subtract(head);
            float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
            wantedYaw = Mth.clamp(Mth.wrapDegrees(yaw - this.yBodyRot) + BEAM_YAW, -MAX_AIM_YAW, MAX_AIM_YAW);
            Vec3 mouth = locator(pose.near().x, pose.near().y, pose.near().z);
            double horizontal = Math.max(1.0, Math.sqrt(Mth.square(at.x - mouth.x) + Mth.square(at.z - mouth.z)));
            double slope = Math.toDegrees(Math.atan2(at.y - mouth.y, horizontal));
            wanted = Mth.clamp((float) (slope - pose.slope()), MIN_AIM, MAX_AIM);
        }
        float aim = this.entityData.get(DATA_AIM);
        if (aim != wanted) {
            this.entityData.set(DATA_AIM, Mth.approach(aim, wanted, 1.5F));
        }
        float aimYaw = this.entityData.get(DATA_AIM_YAW);
        if (aimYaw != wantedYaw) {
            this.entityData.set(DATA_AIM_YAW, Mth.approach(aimYaw, wantedYaw, 3.0F));
        }
    }

    /**
     * The beam with his head tilted by {@code aim} degrees (and turned as it is now): {start, end} in world space
     * ({@link #BEAM_REACH} long).
     */
    public Vec3[] beamLine(float aim) {
        if (isSeaBreathing()) {
            return seaBeam(1.0F);
        }
        double a = Math.toRadians(aim);
        double cos = Math.cos(a);
        double sin = Math.sin(a);
        double y = Math.toRadians(level().isClientSide ? this.aimYawClient : this.entityData.get(DATA_AIM_YAW));
        BeamPose pose = beamPose();
        Vec3 near = turnAboutHead(tiltAboutHead(pose.near(), pose.head(), cos, sin), pose.head(), Math.cos(y), Math.sin(y));
        Vec3 far = turnAboutHead(tiltAboutHead(pose.far(), pose.head(), cos, sin), pose.head(), Math.cos(y), Math.sin(y));
        Vec3 dir = far.subtract(near).normalize();
        Vec3 end = near.add(dir.scale(BEAM_REACH));
        return new Vec3[]{locator(near.x, near.y, near.z), locator(end.x, end.y, end.z)};
    }

    /** Turns a point (right, up, forward of him) to his right about his head's pivot. */
    private static Vec3 turnAboutHead(Vec3 p, Vec3 head, double cos, double sin) {
        double side = p.x - head.x;
        double fwd = p.z - head.z;
        return new Vec3(head.x + side * cos + fwd * sin, p.y, head.z - side * sin + fwd * cos);
    }

    private static Vec3 tiltAboutHead(Vec3 p, Vec3 head, double cos, double sin) {
        double up = p.y - head.y;
        double fwd = p.z - head.z;
        return new Vec3(p.x, head.y + up * cos + fwd * sin, head.z + fwd * cos - up * sin);
    }

    /** Client side: how much of the beam's full length is drawn (0 to 1), last tick and this: up to the first block it hits. */
    private float beamReachO = 1.0F;
    private float beamReach = 1.0F;
    /** Charge animation seconds the beam appears (BEAM_START_TICK, less the blend into the charge). */
    public static final float BEAM_SECONDS = (BEAM_START_TICK - ANIM_TRANSITION) / 20.0F;

    /** Client side: how much of his beam's full length is drawn (0 to 1): it stops at the first block in its way. */
    public float getBeamReach(float partialTick) {
        return Mth.lerp(partialTick, this.beamReachO, this.beamReach);
    }

    /**
     * Client side, each tick (the mob's own; a player's shape, from client.PlayerGodzillaControls): where his beam is
     * stopped, as the server stops it (beamHit: the first block in its way, a building, a hillside, anything; it never
     * goes through), so it's drawn that far and no further; {@code beamOn}: while it's firing, its impact there.
     */
    public void updateBeamReach(boolean beamOn) {
        this.beamReachO = this.beamReach;
        if (getChargeState() != CHARGE_GLOWING) {
            this.beamReach = 1.0F;
            return;
        }
        Vec3[] line = beamLine(getAimPitch(1.0F));
        BlockHitResult hit = level().clip(new ClipContext(line[0], line[1], ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        double full = line[0].distanceTo(line[1]);
        EntityHitResult body = bodyInBeam(level(), line[0], hit.getType() == HitResult.Type.MISS ? line[1] : hit.getLocation());
        if (body != null && full > 1.0E-3) {
            // (stopped on King Ghidorah's body, as the server stops it)
            this.beamReach = (float) Mth.clamp(line[0].distanceTo(body.getLocation()) / full, 0.005, 1.0);
            if (this.beamReachO >= 0.999F) {
                this.beamReachO = this.beamReach;
            }
            if (beamOn && body.getEntity() instanceof TakaoEntity) {
                EffectHooks.beamImpact.spawn(bodyScale(), body.getLocation(), line[0].subtract(line[1]).normalize(),
                        net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState());
            }
            return;
        }
        if (hit.getType() == HitResult.Type.MISS || full < 1.0E-3) {
            this.beamReach = 1.0F;
            return;
        }
        this.beamReach = (float) Mth.clamp(line[0].distanceTo(hit.getLocation()) / full, 0.005, 1.0);
        if (this.beamReachO >= 0.999F) {
            this.beamReachO = this.beamReach; // (not drawn growing back from its full length)
        }
        if (beamOn) {
            Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            EffectHooks.beamImpact.spawn(bodyScale(), hit.getLocation(), normal, level().getBlockState(hit.getBlockPos()));
        }
    }

    /** Where the beam currently ends: the first block it hits, or its far end. */
    private HitResult beamHit(ServerLevel level, Vec3[] line) {
        BlockHitResult block = level.clip(new ClipContext(line[0], line[1], ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        EntityHitResult body = bodyInBeam(level, line[0], block.getType() == HitResult.Type.MISS ? line[1] : block.getLocation());
        return body != null ? body : block;
    }

    /**
     * King Ghidorah's body in the way of a beam from {@code start} to {@code end}: where it meets him (the nearest of
     * them), or null. His body stops a beam (it's struck there, and its blast goes off there, on him, not at the ground
     * past him); anything smaller it goes through. (Both sides: the client draws it stopping there too.)
     */
    @Nullable
    public static EntityHitResult bodyInBeam(Level level, Vec3 start, Vec3 end) {
        EntityHitResult best = null;
        double bestD = Double.MAX_VALUE;
        for (KingGhidorahEntity ghidorah : Blasts.inBox(level, KingGhidorahEntity.class, new AABB(start, end).inflate(8.0),
                g -> g.isAlive() && !g.isRemoved())) {
            java.util.Optional<Vec3> at = ghidorah.getBoundingBox().clip(start, end);
            if (at.isPresent() && at.get().distanceToSqr(start) < bestD) {
                bestD = at.get().distanceToSqr(start);
                best = new EntityHitResult(ghidorah, at.get());
            }
        }
        // (and a Takao's: two hundred blocks of steel)
        TakaoDecks.ShipHit ship = TakaoDecks.clip(level, start, end, null);
        if (ship != null && ship.at().distanceToSqr(start) < bestD) {
            best = new EntityHitResult(ship.ship(), ship.at());
        }
        return best;
    }

    /** Anything caught in the beam itself is vaporised; a plane it touches blows up (its pilot bails out). */
    private void beamHits(ServerLevel level) {
        if (isHarmless()) {
            return; // (a preview: the beam's seen, nothing's hurt or broken)
        }
        Vec3[] line = beamLine(this.entityData.get(DATA_AIM));
        Vec3 start = line[0];
        HitResult stop = beamHit(level, line);
        Vec3 end = stop.getLocation();
        if (stop instanceof EntityHitResult on && on.getEntity() instanceof TakaoEntity ship) {
            ship.atomicHit(level, end, this);
        }
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this);
        double radius = beamRadius(this.chargeTicks);
        AABB box = new AABB(start, end).inflate(radius);
        LivingEntity stopper = stop instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity living ? living : null;
        for (LivingEntity entity : Blasts.inBox(level, LivingEntity.class, box, e -> e != this && e.isAlive())) {
            if (entity == stopper || distanceSqrToSegment(entity.getBoundingBox().getCenter(), start, end) > radius * radius) {
                continue;
            }
            beamStrikes(entity, source);
        }
        if (stopper != null && stopper.isAlive()) {
            beamStrikes(stopper, source);        // (what stopped it: King Ghidorah, struck where it meets him)
        }
        // and where it runs along the ground or into it, the trench it tears (BreathTrench)
        BreathTrench.carve(level, this, start, end, radius, meleeBreaks(level));
    }

    /** His beam strikes {@code entity} (on its way, or where it lands). */
    private void beamStrikes(LivingEntity entity, DamageSource source) {
        if (entity instanceof ShindenEntity plane && plane.isVehicle()) {
            plane.explode();
        } else if (entity instanceof GGhidorahEntity g && this instanceof GodzillaMinusZeroEntity zero) {
            g.slainByBeam(zero, source);        // (one of Minus Zero's beams is the end of him)
        } else if (entity instanceof KingGhidorahEntity ghidorah && finishingBreathAt(ghidorah)) {
            ghidorah.finishOff(source); // (Minus Zero's last beam: his middle head ripped off by it, he collapses)
        } else {
            atomicHit(entity, source);
        }
    }

    /** For the game tests: his atomic breath's beam strikes {@code entity} now. */
    public void strikeWithBeam(LivingEntity entity) {
        if (level() instanceof ServerLevel level) {
            beamStrikes(entity, ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this));
        }
    }

    /**
     * The nuclear blast where the beam lands: everything nearby dies, radiation, a crater and blast wave, the
     * 3D fireball and mushroom cloud (client.render.NuclearCloud), a blurred view for everyone who saw it, then
     * black rain (particles only: the weather isn't touched).
     */
    private void fireAtomicBlast(ServerLevel level) {
        if (isHarmless()) {
            return;
        }
        // (at sea it goes off once the beam's over and he's moved: where that struck)
        Vec3[] line = this.seaLine != null ? this.seaLine : beamLine(this.entityData.get(DATA_AIM));
        HitResult hit = beamHit(level, line);
        Vec3 impact = hit.getLocation();
        boolean grounded = hit.getType() == HitResult.Type.BLOCK;
        if (hit.getType() == HitResult.Type.MISS) {
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(impact.x), Mth.floor(impact.z));
            if (impact.y - ground < 20.0) {
                impact = new Vec3(impact.x, ground, impact.z);
                grounded = true;
            }
        }

        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this);
        // (on a Takao: what's round her's left as it was, unless takaoBlockDestruction says otherwise)
        boolean grief = ForgeEventFactory.getMobGriefingEvent(level, this)
                && (!(hit instanceof EntityHitResult on && on.getEntity() instanceof TakaoEntity) || Config.TAKAO_BLOCK_DESTRUCTION.get());
        double scale = chargeBlastScale();
        int depth = chargeBlastDepth();
        Vec3 zero = Blasts.nuclear(level, impact, grounded, source, this, this, grief, false, getYRot(), scale, depth);
        if (grief) {
            // and for hundreds of blocks around, everything standing above the flatten level is swept away (his Full
            // Power blast: nothing more than FULL_POWER_DEPTH below where it went off)
            Flattening.start(level, impact, (int) Math.round(Config.ATOMIC_FLATTEN_RADIUS.get() * scale), flattenTo(zero, depth));
        }
        ModNetwork.blur(level, position(), 120.0, 1.0F, 0.15F, 2.5F, 4.0F);

        this.breathCooldown = Config.ATOMIC_BREATH_COOLDOWN.get() * 20;
        this.blackRainPos = impact;
        this.blackRainTicks = 80;
    }

    /** How far round his beam it hits (as wide as he is big; once Minus Zero's second laser joins it, wider still). */
    public double beamRadius(int chargeTick) {
        if (isFullPower()) {
            return 4.0 * bodyScale() * FULL_POWER_WIDTH;     // (his Full Power beam: half as wide again, all the way)
        }
        return 4.0 * bodyScale() * (surges() && chargeTick >= SURGE_TICK ? SURGE_WIDTH : 1.0);
    }

    /** How much wider Minus Zero's beam is once his second laser joins it (client.render: the beam drawn as much wider). */
    public static final double SURGE_WIDTH = 1.35;

    /** Whether his breath surges: a second laser joining the first (Minus Zero's; Minus One's doesn't). */
    public boolean surges() {
        return false;
    }

    /**
     * Minus Zero's Full Power Atomic Breath: every dorsal fin he has lights up as he charges, and he fires one beam
     * {@link #FULL_POWER_WIDTH} times as wide as his ordinary one, whose blast is {@link #FULL_POWER_BLAST} times as big
     * and reaches no more than {@link #FULL_POWER_DEPTH} blocks down;
     * then not again for {@link #FULL_POWER_COOLDOWN} ticks (his ordinary breath, two lasers, meanwhile). His raw
     * burns and scars from it (mouth, lips, round his eyes and over his head, his chest) stay {@link #FULL_BURN_HOLD}
     * ticks, then heal slowly, over {@link #FULL_BURN_HEAL}.
     */
    public static final double FULL_POWER_WIDTH = 1.5;
    public static final double FULL_POWER_BLAST = 1.25;
    /** How far down his Full Power blast reaches (blocks below where it goes off): its crater, and the land levelled round it. */
    public static final int FULL_POWER_DEPTH = 10;
    public static final int FULL_POWER_COOLDOWN = 3 * 60 * 20;
    public static final int FULL_BURN_HOLD = 6 * 20;
    public static final int FULL_BURN_HEAL = 30 * 20;

    /** Whether he has a Full Power Atomic Breath (Minus Zero). */
    public boolean hasFullPower() {
        return false;
    }

    /** Whether his Full Power breath is his to use now (Minus Zero's, 3 minutes after his last). */
    public boolean fullPowerReady() {
        return hasFullPower() && this.fullPowerCooldown <= 0;
    }

    /** Ticks till his Full Power breath is his again. */
    public int getFullPowerCooldown() {
        return this.fullPowerCooldown;
    }

    /** For the game tests: his Full Power breath's wait set (0: ready). */
    public void setFullPowerCooldown(int ticks) {
        this.fullPowerCooldown = ticks;
    }

    /** Whether the charge under way (or just over) is his Full Power breath (both sides). */
    public boolean isFullPower() {
        return this.entityData.get(DATA_FULL_POWER);
    }

    /** Whether this charge fires two lasers: Minus Zero's ordinary breath (not his Full Power one). */
    public boolean doubleBeam() {
        return surges() && !isFullPower();
    }

    /** How big this charge's blast is, as many times the config's (Minus Zero's Full Power: 1.25 times his own). */
    public double chargeBlastScale() {
        return blastScale() * (isFullPower() ? FULL_POWER_BLAST : 1.0);
    }

    /** How far down this charge's blast reaches, blocks below where it goes off (-1: as far as its crater's bowl goes). */
    public int chargeBlastDepth() {
        return isFullPower() ? FULL_POWER_DEPTH : -1;
    }

    /** The height a blast at {@code zero} levels the land round it down to: the config's, but no lower than {@code depth} below it. */
    public static int flattenTo(Vec3 zero, int depth) {
        int y = Config.ATOMIC_FLATTEN_LEVEL.get();
        return depth >= 0 ? Math.max(y, Mth.floor(zero.y) - depth) : y;
    }

    /** Ticks until his Full Power burns have healed (0: none). */
    public int getFullBurnTicks() {
        return this.entityData.get(DATA_FULL_BURNS);
    }

    /** How much of his Full Power burns is there to see: all of it for FULL_BURN_HOLD, then less as they heal (1 to 0). */
    public float getFullBurns(float partialTick) {
        float left = getFullBurnTicks() - partialTick;
        if (left <= 0.0F) {
            return 0.0F;
        }
        return Mth.clamp(left / FULL_BURN_HEAL, 0.0F, 1.0F);
    }

    /** How much bigger his nuclear blast is than the config's (Minus Zero's: twice). */
    public double blastScale() {
        return 1.0;
    }

    /** Whether his beam's blast goes off at this tick of his charge: 2 s after it lands (Minus Zero: after each beam). */
    public boolean blastsAt(int chargeTick) {
        return isSeaBreathing() ? chargeTick == SeaBreath.BLAST : chargeTick == CHARGE_BLAST_TICK || doubleBeam() && chargeTick == SECOND_BLAST_TICK;
    }

    /** The tick of his charge his beam ends (Minus Zero's, his second beam's), and his roar begins. */
    public int beamEndTick() {
        return isSeaBreathing() ? SeaBreath.STOP : doubleBeam() ? SECOND_BEAM_END_TICK : BEAM_END_TICK;
    }

    /** ...and the tick it begins. */
    public int fireTick() {
        return isSeaBreathing() ? SeaBreath.FIRE : BEAM_START_TICK;
    }

    /** His whole charge, to the end of the roar after his beam. */
    public int chargeLength() {
        return isSeaBreathing() ? SeaBreath.END : beamEndTick() + breathRoarTicks();
    }

    /** The roar after his beam: how long it is (ticks)... */
    public int breathRoarTicks() {
        return ROAR_TICKS;
    }

    /** ...its clip (the "action" controller's)... */
    public String breathRoarClip() {
        return "roar";
    }

    /** ...how far into it its jaws open, and it's heard... */
    public int breathRoarSoundAt() {
        return 0;
    }

    /**
     * ...and whether his charge's clip is left the moment his beam is out, that roar played over him standing (Minus
     * Zero's: his charge's clip from the add-on ends in a crouch, his jaws wide, held for seconds). Minus One's charge has
     * its roar's stance in it.
     */
    protected boolean standsToRoar() {
        return false;
    }

    private void atomicHit(LivingEntity entity, DamageSource source) {
        Blasts.nuclearHit(entity, source, false);
    }

    // ------------------------------------------------------------------ a Shinden in the face

    /** The middle of his face (locator: right, up, forward), over his snout in front of his eyes... */
    private static final Vec3 FACE = new Vec3(0.0, 35.6, 16.5);
    /** ...and how close to it a Shinden has to get to have flown into it (his head is ~7 blocks long, ~5 tall). */
    private static final double FACE_RADIUS = 4.5;

    private double faceRadius() {
        return FACE_RADIUS * bodyScale();
    }

    /** Every tick: a piloted Shinden (or one its pilot has just bailed out of) flying into his face (only the face) crashes there. */
    private void tickFaceStrikes(ServerLevel level) {
        Vec3 face = locator(FACE.x, FACE.y, FACE.z);
        for (ShindenEntity plane : level.getEntitiesOfClass(ShindenEntity.class, new AABB(face, face).inflate(faceRadius() + 4.0),
                p -> p.isAlive() && p.pilot() != null)) {
            shindenStrike(plane, plane.getFlightMotion());
        }
    }

    /**
     * A Shinden, piloted and moving at {@code motion} (blocks per tick), checked against his face. Flown into it at crash
     * speed, head on (from in front of his head, towards it), it crashes there: like any crash it goes off as a naval
     * mine, but if his mouth is still burnt raw from his atomic breath ({@link #getBurnTicks()} > 0) it finishes him:
     * all his health gone, and he collapses as when mines bring him down (an exception to "only naval mines hurt him").
     * So does it while he takes his deep breath in before the beam ({@link #isInhaling}, shindenInhaleKnockout), and then
     * at any speed. A hit anywhere else (chest, tail, legs...), or on a face that isn't burnt, is no such thing (though
     * breathing in, a Shinden blown up anywhere on or near him also brings him down: {@link #shindenBlownUp}). The
     * plane's pilot may have just bailed out of it ({@link ShindenEntity#pilot}). Returns whether it hit his face.
     */
    public boolean shindenStrike(ShindenEntity plane, Vec3 motion) {
        Player pilot = plane.pilot();
        if (!(level() instanceof ServerLevel level) || !isActive() || pilot == null) {
            return false;
        }
        Vec3 face = locator(FACE.x, FACE.y, FACE.z);
        AABB box = plane.getBoundingBox();
        Vec3 nearest = new Vec3(Mth.clamp(face.x, box.minX, box.maxX), Mth.clamp(face.y, box.minY, box.maxY),
                Mth.clamp(face.z, box.minZ, box.maxZ));
        double speed = inhaleKnockout() ? 0.05 : ShindenEntity.crashSpeed();
        if (nearest.distanceToSqr(face) > faceRadius() * faceRadius() || motion.length() < speed) {
            return false;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 from = box.getCenter();
        boolean inFront = from.subtract(face).dot(forward) > -2.0;
        boolean towards = motion.dot(face.subtract(from)) > 0.0;
        if (!inFront || !towards) {
            return false;
        }
        if (getBurnTicks() > 0 || inhaleKnockout()) {
            knockOut(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, plane, pilot));
        }
        plane.crash(pilot);
        return true;
    }

    /**
     * A Shinden's Torrid burst from {@code origin} along {@code aim}, as far as {@code range}: while he's breathing in
     * before the beam ({@link #isInhaling}, shindenInhaleKnockout), a burst that hits him (his head, or the rest of him;
     * nothing solid in the way) brings him down in one. Returns whether it did.
     */
    public boolean torridBurst(ShindenEntity plane, Player pilot, Vec3 origin, Vec3 aim, double range) {
        if (!(level() instanceof ServerLevel level) || !isActive() || !inhaleKnockout()) {
            return false;
        }
        Vec3 end = origin.add(aim.scale(range));
        Vec3 face = locator(FACE.x, FACE.y, FACE.z);
        Vec3 at;
        if (distanceSqrToSegment(face, origin, end) <= Mth.square(faceRadius() + 1.0)) {
            at = face; // (his head sticks out in front of his box)
        } else {
            Optional<Vec3> hit = getBoundingBox().inflate(1.0).clip(origin, end);
            if (hit.isEmpty()) {
                return false;
            }
            at = hit.get();
        }
        HitResult blocked = level.clip(new ClipContext(origin, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, plane));
        if (blocked.getType() == HitResult.Type.BLOCK && blocked.getLocation().distanceTo(origin) < at.distanceTo(origin) - 1.5) {
            return false;
        }
        knockOut(ModDamageTypes.source(level, ModDamageTypes.TORRID, plane, pilot));
        return true;
    }

    /** All his health gone at once: he collapses, as when mines bring him down (then rests for downedSeconds). */
    private void knockOut(DamageSource source) {
        setHealth(0.0F);
        die(source);
    }

    /** A piloted Shinden (or one just bailed out of) in front of his face, closing on it on a course that hits it. */
    private boolean headingForFace(ShindenEntity plane) {
        if (plane.pilot() == null) {
            return false;
        }
        Vec3 face = facePosition();
        Vec3 from = plane.getBoundingBox().getCenter();
        Vec3 motion = plane.getFlightMotion();
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        if (motion.lengthSqr() < 1.0E-4 || from.subtract(face).dot(forward) <= 0.0 || motion.dot(face.subtract(from)) <= 0.0) {
            return false;
        }
        Vec3 ahead = from.add(motion.normalize().scale(from.distanceTo(face) + faceRadius()));
        return distanceSqrToSegment(face, from, ahead) <= Mth.square(faceRadius() + 1.5);
    }

    /** For the game tests: where a Shinden would fly into his face. */
    public Vec3 facePosition() {
        return isSeaBreathing() ? seaPoint("upper_teeth") : locator(FACE.x, FACE.y, FACE.z);
    }

    // ------------------------------------------------------------------ roaring

    /** His roar carries this far (fading out linearly: sounds.json gives the roars this attenuation distance). */
    public static final double ROAR_RANGE = 3000.0;
    /** How loud a roar is up close: loud, not deafening. */
    private static final float ROAR_VOLUME = 0.8F;

    /** Every roarIntervalSeconds he stops and roars (when he isn't busy charging, attacking, stunned or swimming). */
    private void tickRoarTimer() {
        if (this.roaringTicks > 0) {
            this.roaringTicks--;
        }
        if (this.delayedRoarTicks > 0 && --this.delayedRoarTicks == 0) {
            // (a roar's sound as its jaws open: not if it's been cut short)
            if (this.delayedRoar != null && this.roaringTicks > 0 && level() instanceof ServerLevel level) {
                broadcastRoar(level, this.delayedRoar);
                roarShatters(level);
            }
            this.delayedRoar = null;
        }
        int interval = Config.ROAR_INTERVAL.get() * 20;
        if (interval <= 0) {
            return;
        }
        // (a shorter interval set in the config menu takes effect right away)
        this.roarTimer = Math.min(this.roarTimer, interval);
        if (--this.roarTimer > 0) {
            return;
        }
        if (isCharging() || this.pendingHitTicks >= 0 || this.stunTicks > 0 || isSwimmingAtSurface() || displayDue()
                || this.knocked != null || this.hurledDown || this.closingInTicks > 0 || waitsForTransformation(getTarget())) {
            this.roarTimer = 20; // not now: another try in a second
            return;
        }
        this.roarTimer = interval;
        getNavigation().stop();
        LivingEntity target = getTarget();
        // (nobody about: his territory; a rival: a challenge; anyone else he's after: to cow them)
        this.roaringTicks = roarFor(target == null ? RoarMood.TERRITORIAL
                : Rivals.foes(this, target) && !(target instanceof net.minecraft.world.entity.player.Player) ? RoarMood.AGGRESSIVE
                : RoarMood.DOMINANCE);
    }

    // ------------------------------------------------------------------ a naval mine in his mouth

    /** His head comes up out of the water to glare round (animation.gojira.swim_peek). */
    private void startPeek() {
        this.swimPeekTicks = 0;
        this.swimPeeks++;
        this.peekAge = 0;
        triggerAnim("action", "swim_peek");
    }

    /** For the game tests and the harness: his head comes up out of the water now, as it does every 10 seconds. */
    public void peekNow() {
        if (isSwimmingAtSurface()) {
            startPeek();
        }
    }

    /** For the game tests: his head up out of the water already (as if {@code ticks} into a peek). */
    public void setPeekAge(int ticks) {
        this.peekAge = ticks;
    }

    /**
     * Server side: whether his head is up out of the water, his mouth at the surface (swimming, in a peek, or ever since a
     * mine went off on him): a naval mine that touches it there is caught in his jaws. (Swimming with his head down, he's under it; standing, it's far above.)
     */
    public boolean headUpAtTheSurface() {
        return isSwimmingAtSurface() && !isReared() && (keepsHeadUp() && !isSnarling()
                || this.peekAge >= PEEK_HEAD_UP_FROM && this.peekAge <= PEEK_HEAD_UP_TO);
    }

    /** Only Godzilla Minus One catches mines in his mouth (Minus Zero, twice his size, would make nothing of one). */
    protected boolean catchesMines() {
        return true;
    }

    /** Whether he has a naval mine in his mouth (his head held up, his jaw open round it: animation.gojira.swim_mine_hold). */
    public boolean holdsMine() {
        return this.entityData.get(DATA_MOUTH_MINE) >= 0;
    }

    /** The naval mine caught in his jaws, or null. */
    @Nullable
    public NavalMineEntity heldMine() {
        int id = this.entityData.get(DATA_MOUTH_MINE);
        return id >= 0 && level().getEntity(id) instanceof NavalMineEntity mine && mine.isAlive() ? mine : null;
    }

    /** Where the middle of the mine he holds is (between his jaws, his head up: {@link #MOUTH_MINE}). */
    public Vec3 mouthMineCentre() {
        return locator(MOUTH_MINE.x, MOUTH_MINE.y, MOUTH_MINE.z);
    }

    /**
     * Client side: where the middle of the mine he holds is drawn: where his mouth was drawn (as his head moves in his
     * animation), and from it as far as {@link #MOUTH_MINE} is from {@link #HOLD_MOUTH}; until he's been drawn, where
     * the server has it.
     */
    public Vec3 heldMineDrawnCentre() {
        Vec3 mouth = drawnMouth();
        if (mouth == null) {
            return mouthMineCentre();
        }
        Vec3 off = locator(MOUTH_MINE.x - HOLD_MOUTH.x, MOUTH_MINE.y - HOLD_MOUTH.y, MOUTH_MINE.z - HOLD_MOUTH.z).subtract(position());
        return mouth.add(off);
    }

    /**
     * A mine in his jaws: held for {@link #MINE_HOLD_TICKS} (his radiation, his heat and his own blows don't set it off:
     * NavalMineEntity), then spat out, still live; let go of at once if he's no longer swimming with his head up. With
     * none, his head up at the surface: a naval mine touching his mouth is caught.
     */
    private void tickMouthMine(ServerLevel level) {
        NavalMineEntity held = heldMine();
        if (this.entityData.get(DATA_MOUTH_MINE) >= 0 && held == null) {
            letGoOfMine(false); // (gone: set off, picked up...)
            return;
        }
        if (held != null) {
            if (!isSwimmingAtSurface() || isReared() || this.stunTicks > 0) {
                letGoOfMine(false);
            } else if (++this.mineHeldTicks >= MINE_HOLD_TICKS) {
                letGoOfMine(true);
            }
            return;
        }
        if (!catchesMines() || !headUpAtTheSurface() || getJawTicks() > 0 || this.stunTicks > 0 || isCharging()
                || this.pendingHitTicks >= 0) {
            return;
        }
        Vec3 mouth = locator(PEEK_MOUTH.x, PEEK_MOUTH.y, PEEK_MOUTH.z);
        double reach = MOUTH_CATCH_REACH * bodyScale();
        for (NavalMineEntity mine : level.getEntitiesOfClass(NavalMineEntity.class, new AABB(mouth, mouth).inflate(reach + 2.0),
                m -> m.isAlive() && !m.isHeld())) {
            AABB box = mine.getBoundingBox();
            Vec3 nearest = new Vec3(Mth.clamp(mouth.x, box.minX, box.maxX), Mth.clamp(mouth.y, box.minY, box.maxY),
                    Mth.clamp(mouth.z, box.minZ, box.maxZ));
            if (nearest.distanceToSqr(mouth) <= reach * reach) {
                catchMine(mine);
                return;
            }
        }
    }

    /** The mine is caught between his jaws: his head stays up, his jaw open round it ("mouth" controller: swim_mine_hold). */
    public void catchMine(NavalMineEntity mine) {
        mine.hold(this);
        this.entityData.set(DATA_MOUTH_MINE, mine.getId());
        this.mineHeldTicks = 0;
        this.peekAge = -1;
        Vec3 at = mouthMineCentre();
        level().playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_EAT_MINE.get(), SoundSource.HOSTILE, 6.0F * (float) bodyScale(), 1.0F);
    }

    /** He lets go of the mine: spat out ahead of him (still live), or just dropped. */
    private void letGoOfMine(boolean spit) {
        NavalMineEntity mine = heldMine();
        this.entityData.set(DATA_MOUTH_MINE, -1);
        this.mineHeldTicks = 0;
        if (mine != null) {
            mine.release();
            if (spit) {
                Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                mine.setDeltaMovement(forward.scale(0.6).add(0.0, 0.35, 0.0));
                mine.hurtMarked = true;
            }
        }
    }

    /**
     * The mine in his jaws set off (shot, or by any means but his own): it takes {@link #MOUTH_MINE_DAMAGE} of his max
     * health, blows his upper jaw off, and stuns him for {@link #JAW_TICKS} (8 s), all of which his jaw takes to grow
     * back; then he roars (rearing up out of the water, swimming) or, if that's left him at a quarter of his health or
     * less, makes his last stand: the roar, then his breath. Called by NavalMineEntity#detonate, before the blast
     * (Blasts#navalMine), which spares him: this is all it does to him.
     */
    public void mouthMineBlast(NavalMineEntity mine, @Nullable Entity by) {
        letGoOfMine(false);
        if (!(level() instanceof ServerLevel level) || !isActive() || this.battle != null) {
            return;
        }
        boolean shotDown = TakaoEncounterController.shotInTheMouth(level, this, mine, by);
        this.mouthBlastAt = mine.position();
        this.peekAge = -1;
        this.pendingHitTicks = -1;
        this.pendingAttack = null;
        this.stunTicks = JAW_TICKS;
        this.entityData.set(DATA_JAW, JAW_TICKS);
        getNavigation().stop();
        Vec3 at = mouthMineCentre();
        level.playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_BITE.get(), SoundSource.HOSTILE, 6.0F, 0.6F);
        ModNetwork.shake(level, at, 64.0, 0.8F, 1.5F);
        this.invulnerableTime = 0;
        // (the Takao's coming: it leaves him a little, however low it finds him)
        float most = shotDown ? Math.max(0.0F, getHealth() - getMaxHealth() * 0.05F) : Float.MAX_VALUE;
        this.battlePending = shotDown;
        hurt(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, mine, by), Math.min(most, getMaxHealth() * MOUTH_MINE_DAMAGE));
    }

    /** Ticks until his upper jaw has grown back (0: whole). */
    public int getJawTicks() {
        return this.entityData.get(DATA_JAW);
    }

    /** How much of his upper jaw there is to draw: none once it's blown off, growing back over the last 1.5 s. */
    public float upperJaw(float partialTick) {
        int ticks = getJawTicks();
        if (ticks <= 0) {
            return 1.0F;
        }
        return Mth.clamp(1.0F - (ticks - partialTick) / JAW_REGROW_TICKS, 0.0F, 1.0F);
    }

    /** His jaw grows back; when it has, he roars (or makes his last stand, brought that low). */
    private void tickJaw() {
        int ticks = getJawTicks();
        if (ticks <= 0) {
            return;
        }
        this.entityData.set(DATA_JAW, --ticks);
        if (ticks == 0) {
            if (this.battlePending && level() instanceof ServerLevel level && TakaoEncounterController.jawWhole(level, this)) {
                return;         // (and she's on her way: TakaoEncounterController)
            }
            if (!this.lastStandUsed && !isCharging() && getHealth() <= getMaxHealth() * LAST_STAND_HEALTH) {
                lastStand(this.mouthBlastAt != null ? this.mouthBlastAt : position());
            } else {
                rearUp();
            }
        }
    }

    /** Client side: where his mouth was drawn (GodzillaRenderer, as it draws him). */
    public void setDrawnMouth(Vec3 mouth) {
        this.drawnMouth = mouth;
        this.drawnMouthTick = this.tickCount;
    }

    /** Client side: where his mouth was drawn a moment ago, or null if he hasn't been lately. */
    @Nullable
    public Vec3 drawnMouth() {
        return this.drawnMouth != null && this.tickCount - this.drawnMouthTick <= 2 ? this.drawnMouth : null;
    }

    /** For the game tests: whether he's in the middle of a roar he let out on his own. */
    public boolean isRoaring() {
        return this.roaringTicks > 0;
    }

    /** For the game tests: the ticks until he roars on his own. */
    public void setRoarTimer(int ticks) {
        this.roarTimer = ticks;
    }

    /** Why he roars (Minus Zero's three roars differ by it: GodzillaMinusZeroEntity). */
    public enum RoarMood {
        /** On his own, nobody about: his territory. */
        TERRITORIAL,
        /** At a rival, or a foe he's going for: a challenge. */
        AGGRESSIVE,
        /** At someone he has at his mercy, to cow them. */
        DOMINANCE
    }

    /** A roar's sound still to come (as its jaws open), and in how many ticks. */
    @Nullable
    private SoundEvent delayedRoar;
    private int delayedRoarTicks;

    /** He roars, for {@code mood}: its animation, its sound, the glass it shatters. How long it has him standing (ticks). */
    protected int roarFor(RoarMood mood) {
        roar();
        return ROAR_TICKS;
    }

    /** His roar as his beam dies out (breathRoarClip, breathRoarTicks long). */
    protected void roarAfterBreath() {
        roar();
    }

    /** {@code anim} (an action, a roar) triggered now, its roar's {@code sound} (and the glass it shatters) {@code delay} ticks on. */
    protected void roarWith(String anim, SoundEvent sound, int delay) {
        if (anim != null) {
            triggerAnim("action", anim);
        }
        if (delay <= 0) {
            if (level() instanceof ServerLevel level) {
                broadcastRoar(level, sound);
                roarShatters(level);
            }
            return;
        }
        this.delayedRoar = sound;
        this.delayedRoarTicks = delay;
    }

    private void roar() {
        triggerAnim("action", "roar");
        if (level() instanceof ServerLevel level) {
            broadcastRoar(level, ModSounds.GODZILLA_ROAR.get());
            roarShatters(level);
        }
    }

    /**
     * His roar shatters every block and pane of glass within roarShattersGlassRadius (70) blocks of him, from his feet
     * to the top of his head (with breaksBlocks and mobGriefing, as the rest of what he breaks).
     */
    private void roarShatters(ServerLevel level) {
        if (!isHarmless() && Config.GODZILLA_BREAKS_BLOCKS.get() && ForgeEventFactory.getMobGriefingEvent(level, this)) {
            Destruction.shatterGlass(level, position(), REAL_HEIGHT * bodyScale(), Config.ROAR_SHATTERS_GLASS_RADIUS.get(), this);
        }
    }

    /**
     * Sends a roar to every player within {@link #ROAR_RANGE} blocks (vanilla only sends a sound as far as 16 blocks
     * times its volume, and a volume above 1 would make it deafening up close): faint at the edge of that range,
     * louder and louder closer in.
     */
    private void broadcastRoar(ServerLevel level, SoundEvent sound) {
        broadcastRoar(level, getX(), getY() + 30.0 * bodyScale(), getZ(), sound, this.random.nextLong(), roarVolume(bodyScale()));
    }

    /**
     * How loud a Godzilla of this size roars up close: Minus One's {@link #ROAR_VOLUME}; Minus Zero (twice his size) a
     * little louder (a quarter again: full volume).
     */
    public static float roarVolume(double bodyScale) {
        return bodyScale > 1.0 ? ROAR_VOLUME * 1.25F : ROAR_VOLUME;
    }

    /**
     * A roar from (x, y, z), heard {@link #ROAR_RANGE} blocks away (also a player playing as Godzilla's). Each listener
     * gets one sound, picked by their own distance: up to {@link #FAR_ROAR_DISTANCE} blocks the roar itself, from there
     * on a distant roar (godzilla.roar_far and godzilla.roar_far2 by turns, one roar to the next).
     */
    public static void broadcastRoar(ServerLevel level, double x, double y, double z, SoundEvent sound, long seed) {
        broadcastRoar(level, x, y, z, sound, seed, ROAR_VOLUME);
    }

    /** The same, {@code volume} loud up close (Minus Zero's: roarVolume). */
    public static void broadcastRoar(ServerLevel level, double x, double y, double z, SoundEvent sound, long seed, float volume) {
        boolean roar = sound == ModSounds.GODZILLA_ROAR.get() || sound == ModSounds.GODZILLA_ROAR2.get()
                || sound == ModSounds.MINUS_ZERO_ROAR_2.get() || sound == ModSounds.MINUS_ZERO_ROAR_3.get();
        SoundEvent far = null;
        if (roar) {
            far = (farRoars++ & 1) == 0 ? ModSounds.GODZILLA_ROAR_FAR.get() : ModSounds.GODZILLA_ROAR_FAR2.get();
        }
        broadcast(level, x, y, z, sound, far, FAR_ROAR_DISTANCE, ROAR_RANGE, volume, seed);
    }

    /** Listeners this far away or more hear a distant roar instead of the roar itself. */
    public static final double FAR_ROAR_DISTANCE = 200.0;
    /** Counts the roars that had distant versions, so they take turns. */
    private static int farRoars;

    /**
     * Sends a sound from (x, y, z) to every player within {@code range} blocks, each getting exactly one of the two:
     * {@code near}, or {@code far} (when there is one) if they are {@code farDistance} blocks away or more. How loud it
     * is follows the sound's attenuation distance in sounds.json, so it still fades with distance.
     */
    public static void broadcast(ServerLevel level, double x, double y, double z, SoundEvent near, @Nullable SoundEvent far,
                                 double farDistance, double range, float volume, long seed) {
        Holder<SoundEvent> nearHolder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(near);
        Holder<SoundEvent> farHolder = far != null ? BuiltInRegistries.SOUND_EVENT.wrapAsHolder(far) : nearHolder;
        for (ServerPlayer player : level.players()) {
            double d = player.distanceToSqr(x, y, z);
            if (d < range * range) {
                Holder<SoundEvent> holder = isFarListener(d, farDistance) ? farHolder : nearHolder;
                player.connection.send(new ClientboundSoundPacket(holder, SoundSource.HOSTILE, x, y, z, volume, 1.0F, seed));
            }
        }
    }

    /** Whether a listener {@code sqrt(distanceSqr)} blocks away hears the distant version (the game tests check this). */
    public static boolean isFarListener(double distanceSqr, double farDistance) {
        return distanceSqr >= farDistance * farDistance;
    }

    /** For the game tests: the distant roar the next roar would send. */
    public static SoundEvent nextFarRoar() {
        return (farRoars & 1) == 0 ? ModSounds.GODZILLA_ROAR_FAR.get() : ModSounds.GODZILLA_ROAR_FAR2.get();
    }

    // ------------------------------------------------------------------ burns

    /** Ticks until the burns round his mouth have healed (0: no burns). */
    public int getBurnTicks() {
        return this.entityData.get(DATA_BURNS);
    }

    /** How fresh the burns are: 1 just after the beam, down to 0 once healed. */
    public float getBurns(float partialTick) {
        return Mth.clamp((getBurnTicks() - partialTick) / BURN_TICKS, 0.0F, 1.0F);
    }

    /** For the game tests. */
    public void setBurnTicks(int ticks) {
        this.entityData.set(DATA_BURNS, ticks);
    }

    /** Client side: where his upper jaw was blown off, it smokes and steams, and shreds of it drip, until it's grown back. */
    private void jawWoundEffects() {
        Vec3 mouth = drawnMouth() != null ? drawnMouth() : mouthMineCentre();
        Level level = level();
        boolean regrowing = getJawTicks() <= JAW_REGROW_TICKS;
        for (int i = 0; i < (regrowing ? 1 : 3); i++) {
            level.addParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, mouth.x + this.random.nextGaussian() * 0.8,
                    mouth.y + this.random.nextGaussian() * 0.5, mouth.z + this.random.nextGaussian() * 0.8, 0.0, 0.06, 0.0);
        }
        if (!regrowing && this.random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.DAMAGE_INDICATOR, mouth.x + this.random.nextGaussian() * 0.6, mouth.y,
                    mouth.z + this.random.nextGaussian() * 0.6, 0.0, -0.05, 0.0);
        }
        if (regrowing && this.random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.CRIMSON_SPORE, mouth.x + this.random.nextGaussian() * 0.7, mouth.y + this.random.nextGaussian() * 0.4,
                    mouth.z + this.random.nextGaussian() * 0.7, 0.0, 0.0, 0.0);
        }
    }

    /** Client side: his burnt mouth smokes, spits embers while still hot, and blisters pop as it heals. */
    private void burnEffects() {
        float burns = getBurns(0.0F);
        Vec3 mouth;
        if (isSeaBreathing()) {
            mouth = mouthPosition();
        } else if (isSwimmingAtSurface()) {
            mouth = locator(0.0, SWIM_SINK + 1.0, 22.0);
        } else if (isCharging()) {
            Vec3 near = beamPose().near();
            mouth = locator(near.x, near.y + 4.0, near.z - 2.0);
        } else {
            mouth = locator(0.0, 38.5, 13.7);
        }
        Level level = level();
        if (this.random.nextFloat() < 0.3F + burns) {
            level.addParticle(burns > 0.5F ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    mouth.x + this.random.nextGaussian() * 1.4, mouth.y + this.random.nextGaussian() * 1.0,
                    mouth.z + this.random.nextGaussian() * 1.4, 0.0, 0.08 + 0.1 * burns, 0.0);
        }
        if (this.random.nextFloat() < burns * 0.25F) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                    mouth.x + this.random.nextGaussian(), mouth.y + 1.0, mouth.z + this.random.nextGaussian(), 0.0, 0.05, 0.0);
        }
        if (burns > 0.75F && this.random.nextFloat() < 0.5F) {
            level.addParticle(ParticleTypes.LAVA, mouth.x + this.random.nextGaussian(), mouth.y, mouth.z + this.random.nextGaussian(), 0.0, 0.0, 0.0);
        }
        if (this.random.nextFloat() < 0.15F * burns) {
            level.addParticle(ParticleTypes.BUBBLE_POP, mouth.x + this.random.nextGaussian() * 1.2, mouth.y + this.random.nextGaussian() * 0.8,
                    mouth.z + this.random.nextGaussian() * 1.2, 0.0, 0.0, 0.0);
            if (this.random.nextInt(4) == 0) {
                level.playLocalSound(mouth.x, mouth.y, mouth.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3.0F, 0.6F + this.random.nextFloat() * 0.3F, false);
            }
        }
    }

    private void startBlackRain(ServerLevel level) {
        ModNetwork.sendNear(level, this.blackRainPos, 640.0, new FxPacket(FxPacket.Type.BLACK_RAIN, this.blackRainPos, -150.0F, 20.0F));
        Component rain = Component.translatable("message." + GodzillaMinusOne.MODID + ".black_rain").withStyle(ChatFormatting.BOLD);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this.blackRainPos) < 640.0 * 640.0) {
                player.displayClientMessage(rain, true);
            }
        }
    }

    // ------------------------------------------------------------------ melee

    /** How high above his feet his tail, sweeping round, takes what's built. */
    private static final int TAIL_HEIGHT = 10;

    /** Whether his claws and tail tear down what's built (godzillaBreaksBlocks and mobGriefing). */
    boolean meleeBreaks(ServerLevel level) {
        return Config.GODZILLA_BREAKS_BLOCKS.get() && ForgeEventFactory.getMobGriefingEvent(level, this);
    }

    /** His melee combo, in order: a swipe of each hand, then the spin and tail whip. */
    private static final Attack[] COMBO = {Attack.SWIPE_RIGHT, Attack.SWIPE_LEFT, Attack.SPIN};

    private void startAttack(@Nullable LivingEntity target) {
        if (this.entityData.get(DATA_MOUTH_MINE) >= 0) {
            return; // (his mouth full of naval mine: no biting until he's let go of it)
        }
        if (displayDue() || isSnarling()) {
            return; // (Minus Zero: his underwater display at the diver first; Minus One: snarling at a mine, no biting yet)
        }
        if (strikesFirst(target) && inTailReach(target)) {
            // (up again after King Ghidorah knocked him down: his tail first, wherever round him he is)
            this.strikeOwed = 0;
            this.comboStep = 0;
            if (tailStrikes()) {
                begin(Attack.TAIL_STRIKE);
            } else if (Config.TAIL_WHIP_IMPROVED.get()) {
                startTailWhip(whipsLeftAt(target));
            } else {
                begin(Attack.SPIN);
            }
            return;
        }
        if (finishingBreathAt(target) && onGround() && !isSwimmingAtSurface()) {
            return; // (King Ghidorah down to his last: Minus Zero's one last beam finishes him, not his claws or tail)
        }
        Attack attack;
        if (isSwimmingAtSurface()) {
            attack = Attack.SWIM_BITE;
        } else if (target == null) {
            attack = styled(COMBO[this.comboStep]);     // an empty boat in the shallows: his claws
            this.comboStep = (this.comboStep + 1) % COMBO.length;
        } else {
            double heightAbove = target.getY() - getY();
            Vec3 offset = target.position().subtract(position()).multiply(1.0, 0.0, 1.0);
            Vec3 facing = Vec3.directionFromRotation(0.0F, getYRot());
            if (heightAbove > 10.0 * bodyScale()) {
                attack = Attack.BITE;           // up on a roof or a hill: he bites
            } else if (offset.length() < getBbWidth() * 0.5 + 4.0 * bodyScale()) {
                attack = stompAt(target);       // right under his feet
            } else if (canTailWhip(target)) {
                // beside him or behind him: his tail whip, round on that side (his whole body turning to bring it round)
                this.comboStep = 0;
                startTailWhip(whipsLeftAt(target));
                return;
            } else if (offset.normalize().dot(facing) < -0.3) {
                attack = Attack.SPIN;           // behind him (the improved whip off, or not where it reaches): the spin
                this.comboStep = 0;
            } else {
                attack = styled(COMBO[this.comboStep]);
                if (attack == Attack.SPIN && Config.TAIL_WHIP_IMPROVED.get()) {
                    attack = Attack.BITE;       // (in front of him, the end of his combo: no spinning round like a top)
                }
                this.comboStep = (this.comboStep + 1) % COMBO.length;
            }
        }
        begin(attack);
    }

    /** For the game tests: his next attack at {@code target}, the one he'd choose himself. */
    public void attackAsHeWould(LivingEntity target) {
        startAttack(target);
    }

    private void begin(Attack attack) {
        if (attack == Attack.TAIL_STRIKE && Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get()) {
            attack = Attack.TAIL_STRIKE_GLOW; // (lit, then the add-on's tail swipe as the strike)
        }
        this.pendingAttack = attack;
        if (attack == Attack.TAIL_STRIKE || attack == Attack.TAIL_STRIKE_GLOW) {
            this.entityData.set(DATA_TAIL_GLOW, true);
        }
        this.pendingHitTicks = attackTicks(attack, false);
        this.attackCooldown = attackTicks(attack, true) + (isClaws(attack) ? 4 : 10);
        triggerAnim("action", attack.anim);
    }

    // ------------------------------------------------------------------ against a warship

    /** Whether he's free to go at her now: nothing under way, on his feet or at the surface. */
    boolean readyToStrike() {
        return isActive() && this.attackCooldown <= 0 && this.roaringTicks <= 0 && this.pendingHitTicks < 0 && this.whip == null && !isCharging()
                && this.rearTicks < 0 && this.stunTicks <= 0 && this.knocked == null && !this.hurledDown && this.closingInTicks <= 0
                && !holdsMine() && getJawTicks() <= 0 && !isPassenger() && !displayDue()
                && (isSwimmingAtSurface() ? !this.swimsUnder : onGround());
    }

    /** Whether he has a breath to breathe on her. */
    boolean breathReady() {
        return this.breathCooldown <= 0 && this.firstBreathDelay <= 0;
    }

    /** Whether, for all his moods and the rest of what he's about, {@code player}'s one he'd go for. */
    boolean minds(Player player) {
        return personalityLets(player) && !distractsFromBoat(player);
    }

    /** At her side: his jaws, his tail, or his claws. Swimming, it's his jaws; for the others he rears up out of the water first. */
    void strikeShip(boolean bites, boolean tail) {
        Attack attack = bites ? isSwimmingAtSurface() ? Attack.SWIM_BITE : Attack.BITE
                : tail ? Attack.SPIN : styled(this.random.nextBoolean() ? Attack.SWIPE_RIGHT : Attack.SWIPE_LEFT);
        if (isSwimmingAtSurface() && !bites) {
            rearUp();
            this.rearedBlow = attack;
            return;
        }
        strikeNow(attack);
    }

    private void strikeNow(Attack attack) {
        if (attack == Attack.SPIN && Config.TAIL_WHIP_IMPROVED.get()) {
            startTailWhip(Config.TAIL_WHIP_LEFT_AND_RIGHT.get() && this.random.nextBoolean());
        } else {
            begin(attack);
        }
    }

    /** For the game tests and the in-game checks: he breathes on her now, whatever she's done to him. */
    public void startBreathAt(TakaoEntity ship) {
        this.warship.breathe(ship);
    }

    /** His breath on her: where he stands, or reared up out of the water (his roar first). */
    void breatheOnShip(TakaoEntity ship) {
        this.breathAt = WarshipFight.middle(ship);
        getNavigation().stop();
        if (isSwimmingAtSurface()) {
            rearUp();
        } else {
            beginCharge(false);
        }
    }

    /** Up out of the water, he brings it down on her; and once it's done, he's swimming again. */
    private void tickRearedBlow() {
        if (this.rearTicks == REARED_BLOW_AT) {
            strikeNow(this.rearedBlow);
        } else if (this.rearTicks > REARED_BLOW_AT && this.pendingHitTicks < 0 && this.whip == null && this.attackCooldown <= 0) {
            endRear();
        }
    }

    /** Ticks from his rearing up for it till his blow starts. */
    private static final int REARED_BLOW_AT = 16;

    // ------------------------------------------------------------------ where a shell finds him

    /** Where his head is (server side: worked out, no animation looked at). */
    public Vec3 headPosition() {
        if (isSeaBreathing()) {
            return seaPoint("crown");
        }
        if (isSwimmingAtSurface() && !isReared()) {
            return headUpAtTheSurface() || holdsMine() ? locator(0.0, PEEK_MOUTH.y + 1.0, PEEK_MOUTH.z - 5.0) : locator(0.0, SWIM_SINK - 1.0, 17.0);
        }
        Vec3 head = isCharging() ? beamPose().head() : HEAD;
        return locator(head.x, head.y, head.z);
    }

    /** Where his mouth is. */
    public Vec3 mouthPosition() {
        if (isSeaBreathing()) {
            return seaBeam(1.0F)[0];
        }
        if (isSwimmingAtSurface() && !isReared()) {
            return headUpAtTheSurface() || holdsMine() ? locator(PEEK_MOUTH.x, PEEK_MOUTH.y, PEEK_MOUTH.z) : locator(0.0, SWIM_SINK - 0.5, 22.0);
        }
        Vec3 mouth = isCharging() ? beamPose().near() : BEAM_NEAR;
        return locator(mouth.x, mouth.y, mouth.z);
    }

    /** Whether his jaws are open (server side): roaring, breathing in, breathing out, about to bite, round a mine. */
    public boolean isMouthOpen() {
        if (isCharging()) {
            return this.chargeTicks >= fireTick() - INHALE_TICKS && this.chargeTicks < beamEndTick() || isRoaringAfterBreath();
        }
        return this.roaringTicks > 0 || holdsMine() || getJawTicks() > 0
                || this.pendingHitTicks >= 0 && (this.pendingAttack == Attack.BITE || this.pendingAttack == Attack.SWIM_BITE);
    }

    private static boolean isClaws(Attack attack) {
        return attack == Attack.SWIPE_RIGHT || attack == Attack.SWIPE_LEFT || attack == Attack.SCRATCH_1 || attack == Attack.SCRATCH_2;
    }

    /**
     * His stomp at {@code target}: the add-on's (Config updatedStomps), with the foot on its side (stomp_1 his right,
     * stomp_2 his left), or his old one.
     */
    private Attack stompAt(@Nullable Entity target) {
        if (!Config.ANIM_STOMPS.get()) {
            return Attack.STOMP;
        }
        return target == null || bearingOf(target) >= 0.0F ? Attack.STOMP_1 : Attack.STOMP_2;
    }

    /** His claw swipes as the add-on's scratches (Config updatedScratches): his right hand's scratch_2, his left's scratch_1. */
    private static Attack styled(Attack attack) {
        if (!Config.ANIM_SCRATCHES.get()) {
            return attack;
        }
        return attack == Attack.SWIPE_RIGHT ? Attack.SCRATCH_2 : attack == Attack.SWIPE_LEFT ? Attack.SCRATCH_1 : attack;
    }

    /** His tail strike hits this many times as hard as his spin. */
    public static final float TAIL_STRIKE_POWER = 2.0F;

    /** Whether he has the tail strike (Minus Zero). */
    public boolean tailStrikes() {
        return false;
    }

    /** Client side: the plate at the tip of his tail punched up and glowing for his tail strike. */
    public boolean isTailGlowing() {
        return this.entityData.get(DATA_TAIL_GLOW);
    }

    /** For the game tests: how many times his head has come up to peek while swimming. */
    public int getSwimPeeks() {
        return this.swimPeeks;
    }

    /** For the game tests: his blow from the named attack (its animation's name) lands now. */
    public void strikeNow(String anim) {
        if (level() instanceof ServerLevel level) {
            for (Attack attack : Attack.values()) {
                if (anim.equals(attack.anim)) {
                    performAttack(level, attack, null);
                    return;
                }
            }
        }
    }

    /** An attack's ticks till its blow lands ({@code length} false) or till it's over, his tail attacks' at Minus Zero's speed. */
    private int attackTicks(Attack attack, boolean length) {
        int ticks = length ? attack.length : attack.hitDelay;
        return ticks > 0 && isFastTail(attack) ? TailWhip.minusZeroTicks(ticks) : ticks;
    }

    /** Whether it's one of Minus Zero's tail attacks besides his whip (which has its own length: TailWhip.ticks). */
    private boolean isFastTail(Attack attack) {
        return switch (attack) {
            case TAIL_STRIKE, TAIL_STRIKE_SNAP, TAIL_STRIKE_GLOW -> true;
            case SPIN, TAIL_SNAP -> tailStrikes();
            default -> false;
        };
    }

    /** How long the plate at the tip of Minus Zero's tail lights for before his tail strike's swipe (13 ticks, by default). */
    public static int strikeGlowTicks() {
        return TailWhip.minusZeroTicks(STRIKE_GLOW_TICKS);
    }

    /** For the harness: his tail strike from its start (the plate at the tip of his tail up and glowing, then the whip). */
    public void startTailStrike() {
        Attack attack = Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get() ? Attack.TAIL_STRIKE_GLOW : Attack.TAIL_STRIKE;
        this.pendingAttack = attack;
        this.entityData.set(DATA_TAIL_GLOW, true);
        this.pendingHitTicks = attackTicks(attack, false);
        this.attackCooldown = attackTicks(attack, true) + 10;
        triggerAnim("action", attack.anim);
    }

    /** Whether his tail swipe under way is his tail strike's (the plate at the tip of his tail lit through it). */
    public boolean isStrikeWhip() {
        return this.whip != null && this.whip.strike;
    }

    // ------------------------------------------------------------------ the tail whip (entity.TailWhip)

    /** The whip under way (server side), or null. */
    @Nullable
    private TailWhip whip;

    /** How far round from his facing (degrees, clockwise: + to his right) {@code target} is. */
    private float bearingOf(Entity target) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        float toward = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        return Mth.wrapDegrees(toward - this.yBodyRot);
    }

    /**
     * How far out his tail comes round low enough to hit what's on the ground (blocks from where he stands): the add-on's
     * swipe goes round at knee height, and takes what's under it (TailWhip's downwash) as far out as this; his 0.1.0
     * whip swept low as far as its tip.
     */
    public double tailWhipReach() {
        boolean swipe = tailStrikes() ? Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get() : Config.ANIM_MINUS_ONE_TAIL_SWIPE.get();
        return (swipe ? TAIL_SWIPE_REACH : TAIL_WHIP_REACH) * bodyScale();
    }

    /**
     * Blocks out his tail reaches, low, through its sweep (on Minus One: tools/make_tail_whip.py), and in from; and the
     * add-on's swipe's, what's on the ground (a man's height) taken all round him out to here (its path, the downwash 10).
     */
    private static final double TAIL_WHIP_REACH = 58.0;
    private static final double TAIL_SWIPE_REACH = 26.0;
    private static final double TAIL_WHIP_NEAR = 10.0;

    /**
     * Whether {@code target} is where his tail whip goes: beside him or behind him (60 degrees or more round from where
     * he faces), out where his tail sweeps low (not right under his feet, where he stomps), not high above the ground
     * he stands on, and he's up on his feet on the ground (not swimming, not carried), with the whip on.
     */
    public boolean canTailWhip(LivingEntity target) {
        if (!Config.TAIL_WHIP_IMPROVED.get() || isSwimmingAtSurface() || isPassenger() || !onGround() || !isActive()) {
            return false;
        }
        double d = Math.sqrt(target.position().subtract(position()).horizontalDistanceSqr());
        double s = bodyScale();
        double dy = target.getY() - getY();
        return Math.abs(bearingOf(target)) >= 60.0F && d >= TAIL_WHIP_NEAR * s && nearSide(target, d) <= tailWhipReach() && dy > -4.0 * s && dy < 12.0 * s;
    }

    /** How far off the near side of {@code target} is, its middle {@code d} away: King Ghidorah's a good way across, and it's that his tail meets first. */
    private static double nearSide(LivingEntity target, double d) {
        return d - target.getBbWidth() / 2.0;
    }

    /** The side his whip comes round on for {@code target}: to his left if it's on his left (and the config lets it). */
    private boolean whipsLeftAt(LivingEntity target) {
        return Config.TAIL_WHIP_LEFT_AND_RIGHT.get() && bearingOf(target) < 0.0F;
    }

    /** Starts his tail whip round to his left or his right (the harness and the game tests call it too). */
    public void startTailWhip(boolean left) {
        startTailWhip(left, false);
    }

    /** ...{@code strike}: as Minus Zero's tail strike (entity.TailWhip's strike: the plate at the tip of his tail lit through it). */
    public void startTailWhip(boolean left, boolean strike) {
        if (!(level() instanceof ServerLevel level) || this.whip != null) {
            return;
        }
        int ticks = TailWhip.ticks(tailStrikes());
        boolean legacy = !(tailStrikes() ? Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get() : Config.ANIM_MINUS_ONE_TAIL_SWIPE.get());
        setStyle(STYLE_LEGACY_WHIP, legacy);
        this.whip = new TailWhip(this, left, legacy, ticks, level.getGameTime(), strike);
        this.pendingAttack = Attack.TAIL_WHIP;
        this.pendingHitTicks = TailWhip.LEAD_IN + ticks;
        this.attackCooldown = TailWhip.LEAD_IN + ticks + 10;
        getNavigation().stop();
        this.entityData.set(DATA_WHIP_START, (int) this.whip.start);
        this.entityData.set(DATA_WHIP_TICKS, ticks);
        this.entityData.set(DATA_WHIP_YAW, this.whip.yaw0);
        this.entityData.set(DATA_WHIP_FOOT, new org.joml.Vector3f((float) this.whip.planted.x, (float) this.whip.planted.y,
                (float) this.whip.planted.z));
        this.entityData.set(DATA_WHIP, left ? 1 : 2);
    }

    /** His whip over (or cut short): his normal stance again, facing as it left him. */
    /** After his heavier blows at King Ghidorah, while he can't strike again yet: how long he shifts his ground round him (ticks). */
    private int shiftsGround;

    private void endTailWhip() {
        this.whip = null;
        this.shiftsGround = 40;
        if (this.pendingAttack == Attack.TAIL_WHIP) {
            this.pendingAttack = null;
            this.pendingHitTicks = -1;
        }
        this.entityData.set(DATA_WHIP, 0);
    }

    /** Server side, each tick of his whip: him where it puts him, turned as it turns him. */
    void placeForTailWhip(Vec3 at, float yaw) {
        setPos(at.x, getY(), at.z);
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    /**
     * Whether he's in the middle of something that has him: charging or firing his breath, a blow under way (his tail
     * whip too), roaring, reared up, stunned, carried or held up, a mine in his jaws.
     */
    public boolean inScriptedAction() {
        return this.battle != null || this.chargeTicks >= 0 || this.pendingHitTicks >= 0 || this.roaringTicks > 0 || this.rearTicks >= 0
                || this.stunTicks > 0 || isTailWhipping() || isPassenger() || isHeldAloft() || heldMine() != null
                || this.knocked != null || getJawTicks() > 0;
    }

    /**
     * Whether he's in his underwater intimidation display (Godzilla Minus Zero's: GodzillaMinusZeroEntity), or turning
     * away after it: his own goals (chasing, demolishing, wandering), his breath and his peeks out of the water wait.
     */
    public boolean isIntimidating() {
        return false;
    }

    /**
     * Whether something scripted has all of him: the chase after an Emily (Godzilla Minus Zero's: EmilyChaseController),
     * lying in wait for her, or after her; or the battle with the Takao (Minus One's: TakaoEncounterController). Moved and
     * posed by it alone; none of his own goals, attacks, breath, roars or swimming meanwhile.
     */
    public boolean inChase() {
        return this.battle != null;
    }

    /** (Client) whether it has the whole of his pose (not still easing him out of his own swimming). */
    protected boolean chasePosed() {
        return this.battle != null && battleIn(0.0F) >= 1.0;
    }

    // ------------------------------------------------------------------ his battle with the Takao

    /** Taking him out of what he was at, and letting him go again, takes this long (ticks). */
    private static final int BATTLE_BLEND = 24;

    @Nullable
    private TakaoBattle battle;
    /** (Server) a player's shot a mine off in his mouth: it begins when his jaw's grown back. */
    private boolean battlePending;
    /** ...and he's had his (triggerOncePerGodzilla). */
    private boolean battled;
    /** As he was saved in the middle of it: how it was laid out, and how far through it he was (ticks). */
    @Nullable
    private CompoundTag battleSaved;
    /** (Server) making off after it: till when (game time), and to where. */
    private long keepsAwayTill;
    @Nullable
    private Vec3 keepsAwayAt;
    /** Up out of the water, or on her; not swimming. */
    private boolean battleUpright;
    /** (Client) how it last had him, as it let him go, and when. */
    @Nullable
    private TakaoEncounterPlan.Him battleLast;
    private double battleOverAt = Double.NaN;
    @Nullable
    private TakaoEncounterPlan.Him battleDrawn;

    /** His battle with the Takao, if he's in it. */
    @Nullable
    public TakaoBattle battle() {
        return this.battle;
    }

    private void tookOnBattle(@Nullable TakaoBattle now) {
        if (level().isClientSide) {
            if (now == null && this.battle != null) {
                this.battleLast = this.battle.plan().him(this.battle.n(level()));
                this.battleOverAt = ScriptClock.now(level());
                this.lerpSteps = 0;
            }
            if (now != null && this.battle == null && actionController() != null) {
                actionController().cut();
            }
        }
        this.battle = now;
        this.battleUpright = now != null && upright(now.n(level()));
        this.noPhysics = now != null;
        refreshDimensions();
    }

    private static boolean upright(double n) {
        return n < 420.0 || n >= 752.0 && n < 1240.0 || n >= 1540.0 && n < 1810.0;
    }

    /** (Both sides) where the battle has him now. */
    private void fight(TakaoBattle battle) {
        double n = battle.n(level());
        Vec3 at = battle.plan().origin(n);
        float yaw = battle.plan().yaw(n);
        Vec3 was = position();
        setPos(at.x, at.y, at.z);
        while (yaw - this.yRotO >= 180.0F) {
            this.yRotO += 360.0F;
        }
        while (yaw - this.yRotO < -180.0F) {
            this.yRotO -= 360.0F;
        }
        setYRot(yaw);
        this.yBodyRotO = this.yRotO;
        this.yHeadRotO = this.yRotO;
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        setXRot(0.0F);
        setDeltaMovement(at.subtract(was));
        resetFallDistance();
        boolean upright = upright(n);
        if (upright != this.battleUpright) {
            this.battleUpright = upright;
            refreshDimensions();
        }
        if (!level().isClientSide) {
            this.hasImpulse = true;
            // (gone, as far as anyone can tell, from the blast till he comes up out of the smoke)
            showBossBar(n < 1350.0 || n > 1540.0);
        }
    }

    /** (Server) moved on by it all the same, where nothing's ticking. */
    void fightOn() {
        if (this.battle != null) {
            fight(this.battle);
        }
    }

    /** (Server) {@code battle} has him from here. */
    void beginBattle(TakaoBattle battle) {
        this.battlePending = false;
        this.battleSaved = null;
        this.battled = true;
        dropEverything();
        cancelBreath();
        if (this.whip != null) {
            endTailWhip();
        }
        if (holdsMine()) {
            letGoOfMine(false);
        }
        if (this.rearTicks >= 0) {
            endRear();
        }
        this.stunTicks = 0;
        this.roaringTicks = 0;
        this.pendingHitTicks = -1;
        this.pendingAttack = null;
        this.knocked = null;
        this.peekAge = -1;
        this.huntedBoat = null;
        this.warship.forget();
        this.entityData.set(DATA_JAW, 0);
        this.entityData.set(DATA_BATTLE, battle.save());
    }

    /** (Server) the same battle, laid out a little otherwise from here on. */
    void changeBattle(TakaoBattle battle) {
        this.entityData.set(DATA_BATTLE, battle.save());
    }

    /** (Server) burnt black, all over: healed {@code ticks} from now. */
    void burnBlack(int ticks) {
        this.entityData.set(DATA_CHARRED_TICKS, Math.max(1, ticks));
        this.entityData.set(DATA_CHARRED, ticks <= 0 ? 0L : level().getGameTime() + ticks);
    }

    /** (Server) it lets him go: his own master again, but making off to {@code to} (null: nowhere) for {@code ticks}. */
    void endBattle(@Nullable Vec3 to, int ticks) {
        this.battlePending = false;
        this.battleSaved = null;
        if (this.battle != null) {
            this.entityData.set(DATA_BATTLE, new CompoundTag());
            this.battle = null;
            this.noPhysics = false;
            setDeltaMovement(getDeltaMovement().scale(0.4));
        }
        this.keepsAwayAt = to;
        this.keepsAwayTill = to == null ? 0L : level().getGameTime() + ticks;
        if (isActive() && level() instanceof ServerLevel level) {
            showBossBar(true);
            swimAgain(level);
        }
        refreshDimensions();
    }

    /** (Server) his way back to the sea, once he's done here. */
    final WayHome wayHome = new WayHome(this);
    /** Whether there was a city or a village about as he began this breath. */
    private boolean breathNearCity;

    /** For the game tests and the encounters: his way back to the sea. */
    public WayHome wayHome() {
        return this.wayHome;
    }

    /** (Server) making off, after his battle with the Takao or back to the sea: after nobody till it's over. */
    public boolean isKeepingAway() {
        return this.wayHome.to() != null || keepsAwayFromTakao();
    }

    private boolean keepsAwayFromTakao() {
        return this.keepsAwayAt != null && level().getGameTime() < this.keepsAwayTill;
    }

    /** Whether he's yet to have his battle, so far as triggerOncePerGodzilla goes; and (the command) that he is. */
    boolean battled() {
        return this.battled;
    }

    void forgetBattle() {
        this.battled = false;
        this.keepsAwayAt = null;
    }

    /** Whether it's to begin once his jaw's whole; and (saved in the middle of one) the one he was in. */
    public boolean battlePending() {
        return this.battlePending;
    }

    void battlePending(boolean pending) {
        this.battlePending = pending;
    }

    @Nullable
    CompoundTag takeSavedBattle() {
        CompoundTag saved = this.battleSaved;
        this.battleSaved = null;
        return saved;
    }

    /** (Client) him as the battle has him this frame; null: it hasn't. */
    @Nullable
    public TakaoEncounterPlan.Him battleView(float partialTick) {
        if (this.battle == null || !level().isClientSide) {
            return null;
        }
        double n = this.battle.n(level(), partialTick);
        if (this.battleDrawn == null || this.battleDrawn.n() != n) {
            this.battleDrawn = this.battle.plan().him(n);
        }
        return this.battleDrawn;
    }

    /** (Client) how he was as it let him go. */
    @Nullable
    public TakaoEncounterPlan.Him lastBattleView() {
        return this.battleLast;
    }

    /** (Client) how far it has him by now, out of whatever he was at before: 0 as it begins, 1 when it has all of him. */
    public double battleIn(float partialTick) {
        return this.battle == null ? 0.0 : TakaoBattle.ramp(ScriptClock.now(level(), partialTick) - this.battle.start(), 0.0, BATTLE_BLEND);
    }

    /** (Client) how much of it's left in him once it's let him go: 1 at first, 0 when he's all his own. */
    public double battleLeft(float partialTick) {
        return this.battle != null || Double.isNaN(this.battleOverAt) ? 0.0
                : 1.0 - TakaoBattle.ramp(ScriptClock.now(level(), partialTick) - this.battleOverAt, 0.0, BATTLE_BLEND);
    }

    /** How charred he is, all over: 1 up out of the smoke, less as he heals, 0 not at all. */
    public double charred(float partialTick) {
        if (this.battle != null) {
            return this.battle.n(level(), partialTick) >= 1500.0 ? 1.0 : 0.0;       // (as he's out of sight under the smoke)
        }
        double left = this.entityData.get(DATA_CHARRED) - level().getGameTime() - partialTick;
        return Mth.clamp(left / this.entityData.get(DATA_CHARRED_TICKS), 0.0, 1.0);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (this.battle == null) {
            super.lerpTo(x, y, z, yRot, xRot, steps, teleport);
        }
    }

    @Override
    protected void pushEntities() {
        if (this.battle == null) {
            super.pushEntities();
        }
    }

    @Override
    protected void doWaterSplashEffect() {
        if (this.battle == null) {
            super.doWaterSplashEffect();
        }
    }

    /** (Under her keel he's down where it's dark: drawn, still, as lit as the water over him.) */
    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        Vec3 at = super.getLightProbePosition(partialTick);
        TakaoEncounterPlan.Him him = battleView(partialTick);
        if (him == null) {
            return at;
        }
        Vec3 chest = him.at("chest");
        return new Vec3(chest.x, Math.max(chest.y, this.battle.plan().sea - 7.0), chest.z);
    }

    /** Lying in wait for one: not to be seen, heard, touched or struck (by a radar only). */
    public boolean isLyingInWait() {
        return false;
    }

    /** (The chase's) his boss bar shown or not; straight back to swimming, if the water's deep enough, as it lets him go. */
    void showBossBar(boolean shown) {
        this.bossEvent.setVisible(shown);
    }

    void swimAgain(ServerLevel level) {
        updateSwimming(level);
    }

    /** (The chase's) nothing left on of whatever he was at. */
    void dropEverything() {
        setTarget(null);
        getNavigation().stop();
        this.personalOrder = null;
    }

    public boolean isTailWhipping() {
        return this.entityData.get(DATA_WHIP) != 0;
    }

    /** His tail whip: 0 none, 1 to his left, 2 to his right. */
    public int getTailWhip() {
        return this.entityData.get(DATA_WHIP);
    }

    /** The whip under way, server side (for the game tests), or null. */
    @Nullable
    public TailWhip tailWhipUnderWay() {
        return this.whip;
    }

    /** Game ticks since his whip's clock started (from the synced start; {@code partial} between ticks). */
    private double tailWhipElapsed(float partial) {
        int now = (int) level().getGameTime();
        return (now - this.entityData.get(DATA_WHIP_START)) + partial;
    }

    /** How far through its lead-in his whip is (0 as it's called, 1 as its clock starts and from then on): for his renderer. */
    public float tailWhipLeadIn(float partial) {
        return (float) Mth.clamp(1.0 + tailWhipElapsed(partial) / TailWhip.LEAD_IN, 0.0, 1.0);
    }

    /** (Client side) how he was last drawn, so he goes into his whip and comes out of it without a jump: his renderer's. */
    public final WhipDrawn whipDrawn = new WhipDrawn();

    /** Where and which way he was drawn: out of his whip, and in it (NaN: not yet). */
    public static final class WhipDrawn {
        public double x = Double.NaN;
        public double z;
        public float yaw;
        public boolean whipping;
        public double whipX;
        public double whipZ;
        public float whipYaw;
        /** When he was last drawn in his whip (game ticks), or below 0: long over. */
        public double whipAt = -1.0;
    }

    @Nullable
    private TailWhip.Path tailWhipPath() {
        int side = getTailWhip();
        return side == 0 ? null : TailWhip.path(this instanceof GodzillaMinusZeroEntity, side == 1, legacyStyle(STYLE_LEGACY_WHIP));
    }

    /** Its own clock (its animation's ticks) for where his whip is, {@code partial} between ticks. */
    public double tailWhipAnimTick(double partial) {
        TailWhip.Path path = tailWhipPath();
        if (path == null) {
            return 0.0;
        }
        double elapsed = tailWhipElapsed((float) partial);
        return Mth.clamp(elapsed * path.ticks / Math.max(1, this.entityData.get(DATA_WHIP_TICKS)), 0.0, path.ticks);
    }

    /** Which way his whip has him facing ({@code partial} between ticks), or NaN when he isn't whipping. */
    public float tailWhipYaw(float partial) {
        TailWhip.Path path = tailWhipPath();
        if (path == null) {
            return Float.NaN;
        }
        return this.entityData.get(DATA_WHIP_YAW) + path.turn(tailWhipAnimTick(partial));
    }

    /** Where his whip has him standing ({@code partial} between ticks; his height as it is), or null when he isn't whipping. */
    @Nullable
    public Vec3 tailWhipOrigin(float partial, double y) {
        TailWhip.Path path = tailWhipPath();
        if (path == null) {
            return null;
        }
        org.joml.Vector3f foot = this.entityData.get(DATA_WHIP_FOOT);
        return TailWhip.origin(new Vec3(foot.x(), foot.y(), foot.z()), path.pivot(), tailWhipYaw(partial), bodyScale(), y);
    }

    /** For the game tests: where his tail's joints are now, from his hips to the tip (world), or null when he isn't whipping. */
    @Nullable
    public Vec3[] tailWhipJoints() {
        TailWhip.Path path = tailWhipPath();
        if (path == null) {
            return null;
        }
        double clock = tailWhipAnimTick(0.0);
        Vec3[] out = new Vec3[TailWhip.JOINTS];
        Vec3 at = position();
        float yaw = tailWhipYaw(0.0F);
        for (int j = 0; j < TailWhip.JOINTS; j++) {
            out[j] = TailWhip.world(at, yaw, bodyScale(), path.joint(clock, j));
        }
        return out;
    }

    /** For the game tests: his attack at {@code target} (as his melee would start it). */
    public void attackNow(@Nullable LivingEntity target) {
        startAttack(target);
    }

    /** For the game tests: where his claws rake in a swipe (right: 1, left: -1). */
    public Vec3 clawPosition(double side) {
        return locator(2.2 * side, 10.0, 16.5);
    }

    /** For the game tests: the attack he makes next against a target in front of him. */
    public String nextComboAttack() {
        Attack next = styled(COMBO[this.comboStep]);
        // (in front of him the improved whip has no spin: the end of his combo is a bite)
        return next == Attack.SPIN && Config.TAIL_WHIP_IMPROVED.get() ? Attack.BITE.anim : next.anim;
    }

    /** The crater his stomp leaves where that foot came down: bigger than his footprints (stompCraterScale). */
    private void stompCrater(ServerLevel level, Vec3 foot) {
        if (Config.FOOTPRINTS.get() && meleeBreaks(level)) {
            Destruction.stompCrater(level, this, foot, this.yBodyRot, bodyScale());
        }
    }

    /** For the game tests: as if he'd made another attack (a blow from it is a new one: Rivals). */
    public void beginAnotherBlow() {
        this.attackSerial++;
    }

    private void performAttack(ServerLevel level, Attack attack, @Nullable LivingEntity target) {
        this.attackSerial++;
        if (isHarmless()) {
            return; // (a preview: the move's seen, its blow lands on nothing)
        }
        switch (attack) {
            case BITE -> {
                if (target != null && target.isAlive() && canReach(target, 4.0 * bodyScale())) {
                    doHurtTarget(target);
                }
                Vec3 jaws = locator(BEAM_NEAR.x, BEAM_NEAR.y, BEAM_NEAR.z);
                this.warship.blow(level, jaws, 12.0, WarshipFight.BITE);
                level.playSound(null, jaws.x, jaws.y, jaws.z, biteSound(), SoundSource.HOSTILE, 8.0F * (float) bodyScale(), 1.0F);
                ModNetwork.shake(level, position(), 48.0, 0.4F, 1.0F);
            }
            case STOMP -> {
                Vec3 foot = locator(FOOT_SIDE, 0.4, FOOT_FORWARD);
                areaAttack(level, foot, 12.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F);
                ModNetwork.sendNear(level, foot, 256.0, new FxPacket(FxPacket.Type.STOMP, foot, 1.5F, 0.0F));
                ModNetwork.shake(level, foot, 128.0, 1.2F, 2.0F);
                stompCrater(level, foot);
            }
            case STOMP_1, STOMP_2 -> {
                // the add-on's stomps: the blow where that foot comes down, as it does
                double side = attack == Attack.STOMP_1 ? 1.0 : -1.0;
                Vec3 foot = locator(side * STOMP_FOOT_SIDE, 0.4, STOMP_FOOT_FORWARD);
                areaAttack(level, foot, 12.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F);
                if (Config.ANIM_CONTACT_EFFECTS.get()) {
                    ModNetwork.sendNear(level, foot, 256.0, new FxPacket(FxPacket.Type.STOMP, foot, 1.5F, 0.0F));
                }
                ModNetwork.shake(level, foot, 128.0, 1.2F, 2.0F);
                stompCrater(level, foot);
            }
            case SCRATCH_1, SCRATCH_2 -> {
                if (target == null && this.demolishing != null) {
                    knockDown(level);
                }
                // the add-on's scratches: his claws rake across in front of him (scratch_1 his left hand, from his left
                // across to his right; scratch_2 his right, the other way), flinging what they hit the way they go
                double side = attack == Attack.SCRATCH_2 ? 1.0 : -1.0;
                Vec3 claws = locator(0.0, SCRATCH_UP, SCRATCH_FORWARD);
                if (target != null && target.isAlive() && canReach(target, 4.0 * bodyScale())) {
                    doHurtTarget(target);
                }
                Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                // (his right is (-fwd.z, 0, fwd.x): the claws go from their own side across to the other)
                Vec3 across = new Vec3(fwd.z, 0.0, -fwd.x).scale(side * 2.2).add(0.0, 0.7, 0.0);
                areaAttack(level, locator(0.0, 14.0, 21.0), 15.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6F,
                        target, across);
                this.warship.blow(level, locator(0.0, 14.0, 21.0), 15.0, WarshipFight.CLAWS);
                if (meleeBreaks(level)) {
                    Destruction.tearThrough(level, this, claws, 7.0 * bodyScale(), across.add(fwd.scale(0.4)).scale(0.3)); // through walls too
                }
                if (Config.ANIM_CONTACT_EFFECTS.get()) {
                    // (the air they drag across with them: a little dust along their way, no slash marks)
                    for (int i = -2; i <= 2; i++) {
                        Vec3 p = locator(-side * SCRATCH_SIDE * i * 0.5, SCRATCH_UP - Math.abs(i) * 0.8, SCRATCH_FORWARD - Math.abs(i) * 0.6);
                        level.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 3, 0.8 * bodyScale(), 0.5 * bodyScale(), 0.8 * bodyScale(), 0.02);
                    }
                }
                if (scratchSound() == null) {
                    level.playSound(null, claws.x, claws.y, claws.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 8.0F * (float) bodyScale(), 0.45F);
                }
                ModNetwork.shake(level, claws, 48.0, 0.4F, 0.8F);
            }
            case SWIPE_RIGHT, SWIPE_LEFT -> {
                if (target == null && this.demolishing != null) {
                    knockDown(level);
                }
                // the claws rake across in front of him, flinging what they hit aside
                double side = attack == Attack.SWIPE_RIGHT ? 1.0 : -1.0;
                Vec3 claws = locator(2.2 * side, 10.0, 16.5);
                if (target != null && target.isAlive() && canReach(target, 4.0 * bodyScale())) {
                    doHurtTarget(target);
                }
                Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
                Vec3 across = new Vec3(fwd.z, 0.0, -fwd.x).scale(side * 2.2).add(0.0, 0.7, 0.0);
                areaAttack(level, claws, 15.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6F, target, across);
                this.warship.blow(level, claws, 15.0, WarshipFight.CLAWS);
                if (meleeBreaks(level)) {
                    Destruction.tearThrough(level, this, claws, 7.0 * bodyScale(), across.add(fwd.scale(0.4)).scale(0.3)); // through walls too
                }
                if (scratchSound() == null) {
                    level.playSound(null, claws.x, claws.y, claws.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 8.0F * (float) bodyScale(), 0.45F);
                }
                ModNetwork.shake(level, claws, 48.0, 0.4F, 0.8F);
            }
            case SPIN -> {
                // the tail sweeps round him at the ground...
                areaAttack(level, position(), 30.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.4F, null, null);
                this.warship.blow(level, position(), 30.0, WarshipFight.TAIL * 0.6F);
                if (!tailStrikes()) {
                    tailCutsHead(level, position(), 38.0 * bodyScale()); // (Minus One's tail attack: Minus Zero's is his tail strike)
                }
                if (meleeBreaks(level)) {
                    Destruction.tailSweep(level, this, position(), getBbWidth() / 2.0, 30.0 * bodyScale(), (int) Math.round(TAIL_HEIGHT * bodyScale()));
                }
                ModNetwork.shake(level, position(), 64.0, 0.7F, 1.2F);
                // ...and then snaps
                this.pendingAttack = Attack.TAIL_SNAP;
                this.pendingHitTicks = attackTicks(Attack.TAIL_SNAP, false);
            }
            case TAIL_SNAP -> {
                areaAttack(level, position(), 38.0 * bodyScale(), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.35F, null, null);
                this.warship.blow(level, position(), 38.0, WarshipFight.TAIL * 0.4F);
                if (meleeBreaks(level)) {
                    Destruction.tailSweep(level, this, position(), 30.0 * bodyScale(), 38.0 * bodyScale(),
                            (int) Math.round(TAIL_HEIGHT * bodyScale())); // (its tip, further out)
                }
                ModNetwork.shake(level, position(), 96.0, 1.0F, 1.0F);
            }
            case TAIL_STRIKE -> {
                // the tail sweeps round him, twice as hard as his spin, and destroys whatever it hits...
                float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.4F * TAIL_STRIKE_POWER;
                tailStrike(level, getBbWidth() / 2.0, 30.0 * bodyScale(), damage);
                this.warship.blow(level, position(), 30.0, WarshipFight.TAIL);
                tailCutsHead(level, position(), 38.0 * bodyScale());
                ModNetwork.shake(level, position(), 96.0, 1.2F, 1.4F);
                this.pendingAttack = Attack.TAIL_STRIKE_SNAP;
                this.pendingHitTicks = attackTicks(Attack.TAIL_STRIKE_SNAP, false);
            }
            case TAIL_STRIKE_SNAP -> {
                // ...and then snaps, its tip as far out as his tail reaches
                float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.35F * TAIL_STRIKE_POWER;
                tailStrike(level, 30.0 * bodyScale(), 38.0 * bodyScale(), damage);
                this.warship.blow(level, position(), 38.0, WarshipFight.TAIL * 0.5F);
                ModNetwork.shake(level, position(), 128.0, 1.5F, 1.2F);
                this.entityData.set(DATA_TAIL_GLOW, false);
            }
            case TAIL_STRIKE_GLOW -> {
                // the plate lit: his tail swipe comes round as the strike, on the side the target's on
                this.pendingHitTicks = -1;
                startTailWhip(target != null ? whipsLeftAt(target) : this.random.nextBoolean(), true);
            }
            case SWIM_BITE -> swimBite(level, target);
            case TAIL_WHIP -> endTailWhip();
        }
    }

    /**
     * His tail coming round (Minus Zero's tail strike, Minus One's tail whip, as the mob or played) onto King Ghidorah,
     * within {@code reach} of {@code center}: it cuts off his left head, which grows back in a minute
     * (KingGhidorahEntity.HEAD_REGROW_TICKS).
     */
    public static void tailCutsHead(ServerLevel level, Vec3 center, double reach) {
        for (KingGhidorahEntity ghidorah : level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(center, center).inflate(reach + 64.0),
                LivingEntity::isAlive)) {
            AABB box = ghidorah.getBoundingBox();
            double dx = Math.max(0.0, Math.max(box.minX - center.x, center.x - box.maxX));
            double dz = Math.max(0.0, Math.max(box.minZ - center.z, center.z - box.maxZ));
            if (dx * dx + dz * dz <= reach * reach) {
                ghidorah.severHead(KingGhidorahEntity.Head.LEFT, KingGhidorahEntity.HEAD_REGROW_TICKS);
            }
        }
    }

    /**
     * Minus Zero's tail strike, between {@code inner} and {@code outer} blocks round him: what's alive takes
     * {@code damage} (twice his spin's) and is flung; whatever else is there is destroyed (boats wrecked, a manned
     * Shinden blown up, anything else gone) and so is every block above the ground he stands on, built or not, up to
     * as high as his tail sweeps (needs breaksBlocks and mobGriefing for the blocks).
     */
    private void tailStrike(ServerLevel level, double inner, double outer, float damage) {
        double height = TAIL_HEIGHT * bodyScale();
        strikeAround(level, this, position(), inner, outer, height, damage, damageSources().mobAttack(this));
        if (meleeBreaks(level)) {
            Destruction.tailSweep(level, this, position(), inner, outer, (int) Math.round(height), true);
        }
    }

    /**
     * The tail strike's blow (Minus Zero's, or a player's playing as him: entity.PlayerGodzilla), between {@code inner}
     * and {@code outer} blocks round {@code c}, up to {@code height} above it: what's alive takes {@code damage} and is
     * flung; whatever else is there is destroyed (an armor stand, boats wrecked, a manned Shinden blown up, anything else
     * gone). Not {@code striker}, any Godzilla, a pilot (his plane takes the blow) or a spectator.
     */
    static void strikeAround(ServerLevel level, Entity striker, Vec3 c, double inner, double outer, double height, float damage,
                             DamageSource source) {
        AABB box = new AABB(c.x - outer, c.y - 2.0, c.z - outer, c.x + outer, c.y + height + 2.0, c.z + outer);
        for (Entity e : level.getEntities(striker, box, e -> e.isAlive() && !e.isSpectator() && !(e instanceof GodzillaEntity) && !(e instanceof TakaoEntity))) {
            double d = Math.sqrt(e.position().subtract(c).horizontalDistanceSqr());
            if (d < inner - 2.0 || d > outer + 2.0) {
                continue;
            }
            if (e instanceof net.minecraft.world.entity.decoration.ArmorStand stand) {
                stand.kill(); // (no mob's blow breaks one)
            } else if (e instanceof LivingEntity living) {
                if (Blasts.isPilot(living)) {
                    continue;
                }
                living.hurt(source, damage);
                if (!Rivals.shoves(striker, living)) {
                    continue;
                }
                Vec3 away = e.position().subtract(c).multiply(1.0, 0.0, 1.0).normalize().scale(3.0).add(0.0, 1.0, 0.0);
                living.setDeltaMovement(living.getDeltaMovement().add(away));
                living.hurtMarked = true;
            } else if (e instanceof ShinseiMaruEntity boat) {
                boat.hurt(source, 100000.0F);
            } else {
                destroyStruck(e, striker);
            }
        }
    }

    /**
     * Something not alive the tail strike hits (its sweep, or the tail swipe it ends in: entity.TailWhip), destroyed: an
     * armor stand broken, a manned Shinden blown up, anything else gone (not part of the Shinsei Maru, nor what
     * {@code striker} rides or carries).
     */
    static void destroyStruck(Entity e, Entity striker) {
        if (e instanceof net.minecraft.world.entity.decoration.ArmorStand stand) {
            stand.kill();
        } else if (e instanceof ShindenEntity plane && plane.isVehicle()) {
            plane.explode();
        } else if (!(e instanceof ShinseiMaruPart) && !(e instanceof ShinseiMaruEntity) && !(e instanceof TakaoEntity) && !e.hasPassenger(striker)
                && e != striker.getVehicle()) {
            e.kill();
        }
    }

    /** Client side, as a player's shape: the tip of his tail glowing for his tail strike (Minus Zero). */
    public void setShapeTailGlow(boolean on) {
        if (isTailGlowing() != on) {
            this.entityData.set(DATA_TAIL_GLOW, on);
        }
    }

    /** The jaws snap shut at the surface ahead of him: boats are smashed and whoever was in them bitten. */
    private void swimBite(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 jaws = locator(0.0, SWIM_SINK, SWIM_BITE_REACH);
        AABB box = new AABB(jaws, jaws).inflate(9.0 * bodyScale(), 7.0 * bodyScale(), 9.0 * bodyScale());
        DamageSource source = damageSources().mobAttack(this);
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (Boat boat : level.getEntitiesOfClass(Boat.class, box)) {
            for (Entity rider : boat.getPassengers()) {
                if (rider instanceof LivingEntity living && !(living instanceof GodzillaEntity)) {
                    living.hurt(source, damage);
                }
            }
            boat.hurt(source, 1000.0F);
        }
        for (ShinseiMaruEntity boat : level.getEntitiesOfClass(ShinseiMaruEntity.class, box.inflate(4.0, 2.0, 4.0))) {
            boat.hurt(source, 1000.0F); // (wrecked: her crew go in the water, to be bitten next)
        }
        this.warship.blow(level, jaws, 9.0, WarshipFight.BITE);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
            if (entity == target) {
                doHurtTarget(entity);
            } else if (!(entity instanceof GodzillaEntity) && !Blasts.isPilot(entity)) {
                entity.hurt(source, damage);
            }
        }
        level.playSound(null, jaws.x, jaws.y, jaws.z, SoundEvents.GENERIC_SPLASH, SoundSource.HOSTILE, 6.0F * (float) bodyScale(), 0.5F);
        level.playSound(null, jaws.x, jaws.y, jaws.z, biteSound(), SoundSource.HOSTILE, 8.0F * (float) bodyScale(), 1.0F);
        ModNetwork.shake(level, jaws, 48.0, 0.4F, 1.0F);
    }

    private void areaAttack(ServerLevel level, Vec3 center, double radius, float damage) {
        areaAttack(level, center, radius, damage, null, null);
    }

    /** Hurts everything within radius (but {@code spared}) and knocks it away from the centre, or along {@code push}. */
    private void areaAttack(ServerLevel level, Vec3 center, double radius, float damage, @Nullable LivingEntity spared, @Nullable Vec3 push) {
        DamageSource source = damageSources().mobAttack(this);
        for (ShinseiMaruEntity boat : level.getEntitiesOfClass(ShinseiMaruEntity.class, new AABB(center, center).inflate(radius),
                b -> b.distanceToSqr(center) <= (radius + 4.0) * (radius + 4.0))) {
            boat.hurt(source, 1000.0F);
        }
        for (LivingEntity entity : Blasts.livingNear(level, center, radius, this)) {
            if (entity != spared && !(entity instanceof GodzillaEntity) && !Blasts.isPilot(entity)) {
                entity.hurt(source, damage);
                if (!Rivals.shoves(this, entity)) {
                    continue;
                }
                Vec3 away = push != null ? push
                        : entity.position().subtract(center).multiply(1.0, 0.0, 1.0).normalize().scale(2.0).add(0.0, 0.8, 0.0);
                entity.setDeltaMovement(entity.getDeltaMovement().add(away));
                entity.hurtMarked = true;
            }
        }
    }

    boolean canReach(Entity target, double extra) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double dy = target.getY() - getY();
        if (isSwimmingAtSurface()) {
            // the swimming bite reaches along the surface in front of him
            Vec3 facing = Vec3.directionFromRotation(0.0F, getYRot());
            double dist = Math.sqrt(dx * dx + dz * dz);
            double ahead = (dx * facing.x + dz * facing.z) / Math.max(dist, 1.0E-3);
            double s = bodyScale();
            double reach = (SWIM_BITE_REACH + 7.0) * s + extra;
            return dist <= reach && (dist < 10.0 * s || ahead > 0.8) && dy > -4.0 * s && dy < (SWIM_SINK + 10.0) * s;
        }
        double reach = getBbWidth() * 0.5 + 14.0 * bodyScale() + extra;
        return dx * dx + dz * dz <= reach * reach && dy > -6.0 * bodyScale() && dy < getBbHeight() + 4.0 * bodyScale();
    }

    // ------------------------------------------------------------------ damage & death

    /** Whether, swimming, he only snarls at a mine and swims on (Minus One); Minus Zero rears up out of the water and roars. */
    protected boolean snarlsAtMines() {
        return true;
    }

    /** (Server) how long he's been snarling at a mine as he swims, or -1. */
    private int snarlTicks = -1;

    /**
     * A naval mine's gone off on him as he swims: up comes his head, snarling, and he swims on, slowed a little
     * (snarlPace). (Another while he's at it, and he's at it again.) With a mine in his mouth, or his jaw blown off, his
     * head's up already, and he's enough to do.
     */
    private void snarl() {
        if (this.snarlTicks >= 0 && this.snarlTicks < SNARL_EASE || isSeaBreathing()) {
            return;
        }
        this.snarlTicks = 0;
        this.headUpTicks = SNARL_TICKS + HEAD_UP_TICKS;
        this.entityData.set(DATA_HEAD_UP, true);
        if (heldMine() == null && getJawTicks() <= 0) {
            this.pendingHitTicks = -1;          // (his bite at her cut short)
            this.pendingAttack = null;
            triggerAnim("action", "swim_snarl");
            if (level() instanceof ServerLevel level) {
                hush(level, ModSounds.GODZILLA_HURT.get());     // (the blast's own cry of pain: this is what's heard of him)
            }
        }
    }

    /** (Server) whether he's snarling at a mine that went off on him, swimming on. */
    public boolean isSnarling() {
        return this.snarlTicks >= 0;
    }

    private void tickSnarl() {
        if (this.snarlTicks >= 0 && (++this.snarlTicks > SNARL_TICKS || !isActive() || !isSwimmingAtSurface())) {
            this.snarlTicks = -1;
        }
    }

    /** (Server) how long yet his head stays up after a mine; how far he is through these SNAP_EVERY ticks, and when in them he snaps. */
    private int headUpTicks;
    private int snapClock;
    private int snapAt;
    private int snaps;

    /** Whether he keeps his head up out of the water as he swims: a mine's gone off on him, and he's after whoever it was. */
    public boolean keepsHeadUp() {
        return this.entityData.get(DATA_HEAD_UP);
    }

    /** For the game tests: how often he's snapped at the air. */
    public int snaps() {
        return this.snaps;
    }

    /** His head up for as long as he's after somebody, and, at a moment of its own in every 40 seconds, a little snap of his jaws. */
    public void tickHeadUp() {
        if (!keepsHeadUp()) {
            return;
        }
        if (getTarget() != null || getHuntedBoat() != null) {
            this.headUpTicks = Math.max(this.headUpTicks, HEAD_UP_TICKS);
        } else if (--this.headUpTicks <= 0 || !isActive()) {
            this.entityData.set(DATA_HEAD_UP, false);
            this.snapClock = 0;
            return;
        }
        if (this.snapClock == 0) {
            this.snapAt = 1 + this.random.nextInt(SNAP_EVERY - 100);
        }
        if (this.snapClock >= this.snapAt && this.snapAt > 0 && isSwimmingAtSurface() && !isReared() && !isSnarling() && !isCharging()
                && this.pendingHitTicks < 0 && this.attackCooldown <= 0 && !holdsMine() && getJawTicks() <= 0 && this.stunTicks <= 0) {
            this.snapAt = 0;
            this.snaps++;
            triggerAnim("action", "swim_snap");
        }
        this.snapClock = (this.snapClock + 1) % SNAP_EVERY;
    }

    /** His pace swimming (1: his own), down to SNARL_PACE as he snarls at a mine, eased into and out of. */
    public double snarlPace() {
        if (this.snarlTicks < 0) {
            return 1.0;
        }
        double k = Mth.clamp(Math.min(this.snarlTicks, SNARL_TICKS - this.snarlTicks) / (double) SNARL_EASE, 0.0, 1.0);
        return Mth.lerp(k * k * (3.0 - 2.0 * k), 1.0, SNARL_PACE);
    }

    /**
     * Called by {@link Blasts#navalMine}: a flat share of his max health. Swimming, Minus One snarls at it and swims on
     * ({@link #snarl}); else a 5 s stun, and a roar.
     */
    public void hitByNavalMine(DamageSource source) {
        if (!isActive() || this.battle != null) {
            return;
        }
        float amount = (float) (getMaxHealth() * Config.MINE_DAMAGE_PERCENT.get() / 100.0);
        this.invulnerableTime = 0;
        boolean swimsOn = snarlsAtMines() && isSwimmingAtSurface() && !isReared();
        if (!swimsOn) {
            this.stunTicks = STUN_TICKS;
        }
        if (amount > 0.0F) {
            hurt(source, amount);
        }
        if (isActive() && !this.lastStandUsed && !isCharging() && getHealth() <= getMaxHealth() * LAST_STAND_HEALTH) {
            lastStand(source.getSourcePosition());
        } else if (isActive() && swimsOn) {
            snarl();
        } else if (isActive() && isSwimmingAtSurface()) {
            rearUp();
        } else if (isActive() && !isCharging()) {
            roar();
        }
    }

    /**
     * Mines have brought him down to a quarter of his health or less ({@link #LAST_STAND_HEALTH}): he shakes off the
     * stun, roars (in deep water reared up out of it, standing with his knees clear of the surface), then charges his
     * atomic breath and fires: at his target, or with none (the Shinsei Maru empty) at the boat, or where the mine went
     * off. In the water he stays standing up through it all, and swims again when it's over.
     */
    private void lastStand(@Nullable Vec3 from) {
        this.lastStandUsed = true;
        this.lastStand = true;
        if (this.rearedBlow != null) {
            this.rearedBlow = null;     // (up out of the water for a blow at a ship: that's forgotten, and it's from here)
            this.rearTicks = 0;
        }
        this.stunTicks = 0;
        if (getTarget() == null) {
            ShinseiMaruEntity boat = getHuntedBoat();
            this.breathAt = boat != null ? boat.position().add(0.0, 2.0, 0.0) : from;
        }
        if (this.rearTicks >= 0) {
            return; // (already reared up: his last stand follows on from it)
        }
        rearUp();
    }

    /** Tanks bring him down to this share of his health (3/4), and he answers them with his breath. */
    public static final float TANKS_ANSWERED_AT = 0.75F;
    /** The tanks "stationed" round the one that fired: those this close to it (blocks). */
    private static final double TANK_POSITION = 24.0;

    /** Whether the tanks' shells bring his breath on them (Godzilla Minus One: not Minus Zero), and he hasn't yet. */
    protected boolean answersTanks() {
        return !(this instanceof GodzillaMinusZeroEntity) && !this.answeredTanks;
    }

    /**
     * The tanks have brought him down to 3/4 of his health ({@link #TANKS_ANSWERED_AT}): he turns on them and fires his
     * atomic breath where they're stationed (at the tank nearest the middle of those round the one that fired; the
     * breath's blast wrecks every one of them it reaches), whatever he was doing and however soon after his last.
     */
    private void answerTanks(DamageSource source) {
        Entity by = source.getEntity();
        TankEntity fired = by instanceof TankEntity tank ? tank : by != null && by.getVehicle() instanceof TankEntity tank ? tank : null;
        if (fired == null || !fired.isAlive()) {
            return;
        }
        List<TankEntity> stationed = level().getEntitiesOfClass(TankEntity.class, fired.getBoundingBox().inflate(TANK_POSITION), TankEntity::isAlive);
        Vec3 middle = Vec3.ZERO;
        for (TankEntity tank : stationed) {
            middle = middle.add(tank.position());
        }
        middle = middle.scale(1.0 / stationed.size());
        Vec3 m = middle;
        TankEntity aim = stationed.stream().min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(m))).orElse(fired);
        this.answeredTanks = true;
        this.stunTicks = 0;
        this.pendingHitTicks = -1;
        this.pendingAttack = null;
        setTarget(aim);
        this.breathAt = middle.add(0.0, 1.5, 0.0);
        getNavigation().stop();
        beginCharge();
    }

    /** Whether he's answered the tanks with his breath this life (game tests, harness). */
    public boolean answeredTanks() {
        return this.answeredTanks;
    }

    /** Whether his last stand is under way (game tests, harness). */
    public boolean inLastStand() {
        return this.lastStand;
    }

    /**
     * (Minus Zero: a naval mine has gone off on him as he swims; either, his last stand, or a blow at a ship.) He rears up out of the water, standing upright with his knees clear
     * of it (feet {@link #REAR_SINK} under the surface), roars, and when his roar is over goes back to swimming. (Hit
     * again meanwhile, he's already up: it changes nothing.)
     */
    private void rearUp() {
        if (this.rearTicks >= 0) {
            return;
        }
        this.rearTicks = 0;
        this.rearedBlow = null;
        if (isSwimmingAtSurface()) {
            this.entityData.set(DATA_REARED, true); // (on land he's on his feet already: he just roars)
        }
        this.pendingHitTicks = -1;
        this.pendingAttack = null;
        getNavigation().stop();
    }

    private void tickRear() {
        if (!isActive() || isReared() && !isSwimmingAtSurface()) {
            endRear(); // (brought down, or out of the deep water: he's no longer swimming to rear up from)
            return;
        }
        this.rearTicks++;
        if (this.rearedBlow != null) {
            tickRearedBlow();
            return;
        }
        if (this.rearTicks == REAR_ROAR_AT) {
            this.roaringTicks = ROAR_TICKS;
            this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
            roar();
        }
        if (this.rearTicks == REAR_TICKS && this.lastStand) {
            this.roaringTicks = 0;
            this.stunTicks = 0;
            this.warship.breathOver();
            beginCharge(); // his last stand: his breath, standing where he is
        } else if (this.rearTicks == REAR_TICKS && this.warship.breathingOn() != null) {
            this.roaringTicks = 0;
            beginCharge(false);
        }
        if (this.rearTicks >= REAR_TICKS && !isCharging()) {
            endRear();
        }
    }

    private void endRear() {
        this.rearTicks = -1;
        this.rearedBlow = null;
        this.lastStand = false;
        this.entityData.set(DATA_REARED, false);
    }

    /** Server side: ticks since he reared up out of the water to roar, or -1. */
    public int getRearTicks() {
        return this.rearTicks;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount); // /kill and the void
        }
        if (!isActive()) {
            return false;
        }
        if (!level().isClientSide && amount > 0.0F && !source.is(DamageTypeTags.IS_FALL)) {
            this.instincts.hitFrom(source, amount);
        }
        if (this.battle != null) {
            if (level() instanceof ServerLevel level && amount > 0.0F) {
                TakaoEncounterController.hitInBattle(level, this, source);
            }
            return false;       // (it's his till it's over: what hits him is seen and heard, and no more)
        }
        if (!level().isClientSide && amount > 0.0F && !source.is(DamageTypeTags.IS_FALL)) {
            personality().hurt(amount / getMaxHealth()); // (whatever hurt him: it makes him angry)
        }
        // Minus Zero: King Ghidorah's attacks take a share of his health (Rivals), once an attack
        Float rival = Rivals.blow(this, source);
        if (rival != null) {
            if (rival <= 0.0F) {
                return false;
            }
            this.invulnerableTime = 0;
            if (source.getEntity() instanceof KingGhidorahEntity king && winsAgainst(king)) {
                // (his blows still land, and count, but the last tenth of him's not theirs to take)
                rival = Math.min(rival, Math.max(0.01F, getHealth() - getMaxHealth() * 0.1F));
            }
            boolean hit = super.hurt(Rivals.damage(this, source), rival);
            if (hit) {
                Rivals.landed(this, source);
            }
            return hit;
        }
        if (source.is(ModDamageTypes.TANK_SHELL)) {
            this.invulnerableTime = 0;      // (a tank's shell: a 500th of his health each, every one of them: TankShellEntity)
            boolean hit = super.hurt(source, amount);
            if (hit && answersTanks() && isActive() && !isCharging() && getHealth() <= getMaxHealth() * TANKS_ANSWERED_AT) {
                answerTanks(source);
            }
            return hit;
        }
        if (source.is(ModDamageTypes.TAKAO_SHELL)) {
            this.invulnerableTime = 0;      // (a Takao's: a share of his health each, by where it hits him, every one of them: TakaoShellEntity)
            boolean hit = super.hurt(source, amount);
            if (hit && source.getDirectEntity() instanceof TakaoShellEntity shell && shell.ship() != null) {
                this.warship.shelled(shell.ship(), amount / getMaxHealth());
            }
            return hit;
        }
        if (!source.is(ModDamageTypes.NAVAL_MINE) && Config.GODZILLA_ONLY_HURT_BY_EXPLOSIVES.get()) {
            return false;
        }
        return super.hurt(source, amount);
    }

    // ------------------------------------------------------------------ his scenes with King Ghidorah (Minus Zero's: RivalSceneController)

    /** (Server) held where he stands while one's got ready: at nothing, but standing there as he ever does. */
    protected boolean heldForScene() {
        return false;
    }

    /** (Server) whether one can have him: up on his feet, and at nothing that can't be cut short (a roar can, and a breath he's not let out). */
    boolean freeForScene() {
        return isAlive() && isActive() && !isNoAi() && !isPassenger() && !inChase() && !isIntimidating() && !isBeamFiring() && getChargeState() != CHARGE_COOLING
                && this.stunTicks <= 0 && this.knocked == null && !isHeldAloft() && !this.hurledDown && this.rearTicks < 0 && this.pendingHitTicks < 0
                && this.whip == null && !holdsMine() && getJawTicks() <= 0 && !isSwimmingAtSurface() && !offTheGround();
    }

    /** (Server) whatever he was at is over. */
    void dropForScene() {
        dropEverything();
        cancelBreath();
        this.roaringTicks = 0;
        this.delayedRoar = null;
        this.breathAfterRoar = false;
        this.pendingAttack = null;
        this.closingInTicks = 0;
        this.peekAge = -1;
        this.huntedBoat = null;
        this.warship.forget();
    }

    /** (Server) burnt as his Full Power breath burns him, with {@code ticks} of it to go (FULL_BURN_HEAL or more: all of it). */
    void burnByBreath(int ticks) {
        this.entityData.set(DATA_FULL_BURNS, Math.max(getFullBurnTicks(), ticks));
    }

    /** (Server) he's had his breath at him: as long till the next as after any. */
    void breathSpent() {
        this.breathCooldown = Config.ATOMIC_BREATH_COOLDOWN.get() * 20;
    }

    /** (Server) as if he'd never met {@code king}. */
    void neverMet(KingGhidorahEntity king) {
        this.breathedAt.remove(king.getUUID());
        if (king.getUUID().equals(this.rivalSeen)) {
            this.rivalSeen = null;
        }
    }

    /**
     * (Server) finished off by {@code king} (null: he's gone since), and lying there already: down as he ever is brought down by
     * him, his minute from now, but nothing of his falling over again.
     */
    void fellTo(@Nullable KingGhidorahEntity king) {
        this.ghidorahDowns = Math.max(this.ghidorahDowns, 1);
        this.downedBy = king == null ? null : king.getUUID();
        this.defeat = Defeat.RECOVER;
        this.finalBlow = king == null ? damageSources().generic() : damageSources().mobAttack(king);
        if (king != null) {
            this.foe = king.getUUID();
        }
        this.hunted = null;
        setHealth(1.0F);
        setPhase(Phase.COLLAPSING);     // (all he was at, over)
        setPhase(Phase.DEAD);
    }

    /** (Server) how long he's yet to lie there, brought down by King Ghidorah (ticks). */
    public int recoversIn() {
        return this.defeat == Defeat.RECOVER && getPhase() == Phase.DEAD ? Math.max(0, recoverTicks() - this.phaseTicks) : 0;
    }

    /** (Server) what's built where he's driven, or falls, goes. */
    void smashInScene(ServerLevel level) {
        smashBlocks(level, getDeltaMovement().multiply(1.0, 0.0, 1.0).lengthSqr() > 1.0E-4 ? getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize() : Vec3.ZERO);
    }

    @Override
    public void die(DamageSource source) {
        boolean kill = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY); // (/kill and the void: just gone)
        if (!level().isClientSide && !kill && (getPhase() == Phase.COLLAPSING || getPhase() == Phase.DEAD)) {
            setHealth(1.0F); // already down: a second blow in the same moment changes nothing
            return;
        }
        if (!level().isClientSide && source.getEntity() instanceof Player player && creditsDefeat()) {
            Shapes.creditDefeat(player, this); // (ReMorphed: bringing him down unlocks his shape)
        }
        Defeat outcome = kill || level().isClientSide ? Defeat.NONE
                : source.getEntity() instanceof KingGhidorahEntity king ? downedByGhidorah(king)
                : defeatOutcome();
        if (outcome != Defeat.NONE) {
            // gojira -> gojira_dead: collapse, lie dead, then whatever comes next (see tick())
            LivingEntity was = getTarget();
            this.foe = source.getEntity() instanceof LivingEntity attacker && attacker != this ? attacker.getUUID()
                    : was != null ? was.getUUID() : null;
            this.finalBlow = source;
            this.defeat = outcome;
            this.hunted = null;
            setHealth(1.0F);
            setPhase(Phase.COLLAPSING);
            return;
        }
        if (!level().isClientSide) {
            if (getPhase() == Phase.COLLAPSING || getPhase() == Phase.DEAD) {
                this.deathTime = DYING_TICKS - 20;      // (down already)
            } else {
                setPhase(Phase.COLLAPSING);
            }
        }
        super.die(source);
    }

    /** However he dies: his collapse, and lying there a while, before he's gone (not toppled over and gone in a second, as a mob is). */
    public static final int DYING_TICKS = COLLAPSE_TICKS + 60;

    @Override
    protected void tickDeath() {
        if (++this.deathTime >= DYING_TICKS && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);      // (its puff of smoke)
            remove(RemovalReason.KILLED);
        }
    }

    /**
     * Brought down by King Ghidorah (Minus One or Minus Zero): the first time he lies there a minute
     * (GHIDORAH_DOWNED_TICKS) and gets up again, whatever evolvesIntoMinusZero, regenerates (or Minus Zero's falling
     * for good) say; the next time, he's dead. (Minus Zero: that one doesn't bring him down again, {@link #winsAgainst},
     * and another starts from the first round with him.)
     */
    private Defeat downedByGhidorah(KingGhidorahEntity king) {
        if (this instanceof GodzillaMinusZeroEntity && this.downedBy != null && !this.downedBy.equals(king.getUUID())) {
            this.ghidorahDowns = 0;
        }
        this.downedBy = king.getUUID();
        return this.ghidorahDowns++ == 0 ? Defeat.RECOVER : Defeat.FALL;
    }

    /**
     * Whether this fight's Minus Zero's to win: {@code king} has brought him down, and he's got up again. King Ghidorah has no
     * beams for him from there on, and never gets him down a second time. (G-Ghidorah: it's the same one, turned.)
     */
    public boolean winsAgainst(KingGhidorahEntity king) {
        return this instanceof GodzillaMinusZeroEntity && this.ghidorahDowns > 0
                && (this.downedBy == null || king instanceof GGhidorahEntity || this.downedBy.equals(king.getUUID()));
    }

    /** How many times King Ghidorah has brought him down. */
    public int ghidorahDowns() {
        return this.ghidorahDowns;
    }

    /**
     * Whether this charge is his opening breath at {@code ghidorah}: his first at him (his Full Power breath, after
     * his roar on first seeing him), before it fires. King Ghidorah takes to the air as he breathes in for it.
     */
    public boolean openingBreathAt(Entity ghidorah) {
        return isCharging() && this.chargeTicks < fireTick() && !breathedAt(ghidorah) && getTarget() == ghidorah;
    }

    /** Whether he's had his one breath at {@code ghidorah} (this King Ghidorah: another one he hasn't met gets his own). */
    public boolean breathedAt(Entity ghidorah) {
        return this.breathedAt.contains(ghidorah.getUUID());
    }

    /** For the game tests and the harness: as if he'd met {@code ghidorah} before, and had his one breath at him. */
    public void hasMet(Entity ghidorah) {
        this.rivalSeen = ghidorah.getUUID();
        this.breathedAt.add(ghidorah.getUUID());
        this.breathAfterRoar = false;
        this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
    }

    /** Whether he's letting out the roar that follows his breath (his beam out: not looking down, spent, over G-Ghidorah). */
    public boolean isRoaringAfterBreath() {
        return getChargeState() == CHARGE_COOLING && !isSpent();
    }

    /**
     * Ordinary explosions (TNT, creepers, King Ghidorah's beams going off where they strike) neither hurt nor shove
     * him while only naval mines can hurt him (onlyHurtByNavalMines): his own rules decide what does (his rivals'
     * blows: Rivals).
     */
    @Override
    public boolean ignoreExplosion() {
        return Config.GODZILLA_ONLY_HURT_BY_EXPLOSIVES.get();
    }

    /** How long he lies there brought down by King Ghidorah (the tests shorten it as they do downedSeconds). */
    private int recoverTicks() {
        return this.downedTicksOverride >= 0 ? this.downedTicksOverride : GHIDORAH_DOWNED_TICKS;
    }

    /** What becomes of him once he's down: Minus One evolves (evolvesIntoMinusZero) or gets up again (regenerates). */
    protected Defeat defeatOutcome() {
        boolean evolves = this.evolvesOverride != null ? this.evolvesOverride : Config.EVOLVES_INTO_MINUS_ZERO.get();
        return evolves ? Defeat.EVOLVE : Config.GODZILLA_REGENERATES.get() ? Defeat.REGENERATE : Defeat.NONE;
    }

    /** How long he lies there once down (downedSeconds), before he gets up or evolves. */
    private int downedTicks() {
        return this.downedTicksOverride >= 0 ? this.downedTicksOverride : Config.DOWNED_SECONDS.get() * 20;
    }

    /**
     * For the tests: whether this Godzilla evolves when brought down, whatever the config says (null: as it says).
     * (Setting the config itself in a test isn't safe: Forge saves it and reads it back from the file a moment later, on
     * a thread of its own, and the value then lands in whatever test runs next.)
     */
    public void setEvolves(@Nullable Boolean evolves) {
        this.evolvesOverride = evolves;
    }

    /** For the game tests: the lowest Y he destroys anything at as he walks, on him alone (null: walkBreaksFromY). */
    public void setWalkFloorY(@Nullable Integer y) {
        this.walkFloorYOverride = y;
    }

    @Nullable
    private Integer walkFloorYOverride;

    /** The lowest Y he destroys anything at as he walks (walkBreaksFromY: 60): his path and his footprints. */
    public int walkFloorY() {
        return this.walkFloorYOverride != null ? this.walkFloorYOverride : Config.WALK_BREAKS_FROM_Y.get();
    }

    /** For the game tests: what's in his path cleared now, as he does it every few ticks while he walks. */
    public void smashPathNow() {
        if (level() instanceof ServerLevel level) {
            smashBlocks(level);
        }
    }

    /** For the tests and the in-game checks: how long this Godzilla lies there once down (ticks; -1: the config's). */
    public void setDownedTicks(int ticks) {
        this.downedTicksOverride = ticks;
    }

    /** Whether bringing him down unlocks his shape (ReMorphed): Minus One's. */
    protected boolean creditsDefeat() {
        return true;
    }

    /** What's to become of him, while he's down (NONE otherwise). */
    public Defeat getDefeat() {
        return this.defeat;
    }

    /** How long Minus Zero lies there, fallen, before he's gone for good (3 s after his collapse). */
    private static final int FALLEN_TICKS = 60;

    /**
     * Lying down, Minus One gets up as Godzilla Minus Zero: in the same tick, exactly one Minus Zero takes his place
     * (where he lies, facing as he faces, his maximum health and at full health, his name), rising and roaring as
     * Godzilla does when he gets up, and goes after whoever brought Minus One down; Minus One is gone. On the server
     * only (everyone sees the new one as any new mob). His pending evolution is saved with him while he lies there, so
     * leaving and coming back, or the world saving, neither loses it nor makes two.
     */
    private void evolve(ServerLevel level) {
        if (isRemoved()) {
            return;
        }
        this.defeat = Defeat.NONE;
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        if (zero == null) {
            setPhase(Phase.EMERGING); // (can't be: but then he gets up himself rather than staying down for ever)
            return;
        }
        zero.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
        zero.setYBodyRot(this.yBodyRot);
        zero.setYHeadRot(this.yBodyRot);
        AttributeInstance health = zero.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH));
        }
        if (hasCustomName()) {
            zero.setCustomName(getCustomName());
        }
        ((GodzillaEntity) zero).foe = this.foe;
        zero.risesFromEvolution();
        level.addFreshEntity(zero);
        GodzillaMinusOne.LOGGER.debug("Godzilla Minus One became Godzilla Minus Zero at {}", blockPosition());
        discard();
    }

    /** As he rises from Minus One: getting up, at full health. */
    void risesFromEvolution() {
        setPhase(Phase.EMERGING);
        setHealth(getMaxHealth());
    }

    /** Once up: after whoever brought Minus One down (or he was fighting), if they're still about. */
    private void takeOnFoe() {
        UUID who = this.foe;
        this.foe = null;
        if (who != null && level() instanceof ServerLevel level && level.getEntity(who) instanceof LivingEntity living
                && living.isAlive() && isValidTarget(living) && distanceTo(living) <= getAttributeValue(Attributes.FOLLOW_RANGE)) {
            setTarget(living);
        }
    }

    /** Minus Zero, down for good: he dies as any mob does (his experience, nothing else), and the encounter is over. */
    private void fallForGood() {
        this.defeat = Defeat.NONE;
        DamageSource source = this.finalBlow != null ? this.finalBlow : damageSources().generic();
        if (this.lastHurtByPlayer != null) {
            this.lastHurtByPlayerTime = 100; // (the credit for bringing him down, a while ago now)
        }
        setHealth(0.0F);
        this.deathTime = DYING_TICKS - 20;
        super.die(source);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false; // naval mine "slowness" is handled as stunTicks
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** Water doesn't push him about: he walks along the sea floor, or swims at the surface of deep water. */
    @Override
    public boolean isAffectedByFluids() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** He wades and swims straight through boats (the Shinsei Maru's decks are solid to everyone else). */
    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof ShinseiMaruPart) && super.canCollideWith(other);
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
    public boolean canChangeDimensions() {
        return false;
    }

    // ------------------------------------------------------------------ targeting helpers

    public boolean isValidTarget(LivingEntity entity) {
        if (entity instanceof GodzillaEntity || entity instanceof NavalMineEntity || entity instanceof ArmorStand) {
            return false;
        }
        if (isSeaLife(entity)) {
            return false; // (fish, squid and the like: not worth his while; his radiation sees to them: irradiateSeaLife)
        }
        if (entity instanceof ShindenEntity shinden && !shinden.isVehicle()) {
            return false;
        }
        if (entity instanceof Player player && Peace.spares(player)) {
            return false;
        }
        if (distractsFromBoat(entity) || !level().isClientSide && this.warship.ignores(entity)) {
            return false;
        }
        if (!personalityLets(entity) || !level().isClientSide && this.instincts.leavesAlone(entity)) {
            return false;
        }
        return Config.GODZILLA_TARGETS_ALL_MOBS.get() || entity instanceof Player || entity instanceof ShindenEntity
                || entity instanceof Enemy || entity instanceof IronGolem || entity instanceof TankEntity;
    }

    /** How close (blocks, times his size) fish, squid and the like die of his radiation. */
    public static final double SEA_LIFE_RADIUS = 24.0;

    /** Fish, squid, dolphins, axolotls, turtles, frogs and tadpoles: what he never goes after. */
    public static boolean isSeaLife(Entity entity) {
        return entity instanceof net.minecraft.world.entity.animal.WaterAnimal || entity instanceof net.minecraft.world.entity.animal.axolotl.Axolotl
                || entity instanceof net.minecraft.world.entity.animal.Turtle || entity instanceof net.minecraft.world.entity.animal.frog.Frog;
    }

    /**
     * Godzilla's radiation (the mob's, or a player's as him): the fish and squid within {@code radius} of {@code at} die at
     * once, a puff of their last breath rising; a fish's body's left floating (entity.SeaAround).
     */
    public static void irradiateSeaLife(ServerLevel level, @Nullable Entity source, Vec3 at, double radius) {
        AABB box = new AABB(at, at).inflate(radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive()
                && (SeaAround.affects(e) || e instanceof net.minecraft.world.entity.animal.Squid)
                && e.position().distanceToSqr(at) <= radius * radius)) {
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, e.getX(), e.getY() + 0.3, e.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
            if (com.npjt25.godzillaminusone.Config.DEAD_FISH.get() && SeaAround.affects(e)) {
                SeaAround.die(level, e);
                continue;
            }
            e.hurt(com.npjt25.godzillaminusone.registry.ModDamageTypes.source(level,
                    com.npjt25.godzillaminusone.registry.ModDamageTypes.RADIATION, source), Float.MAX_VALUE);
            if (e.isAlive()) {
                e.kill();
            }
        }
    }

    /** Living entities whose hitbox is within {@code radius} blocks of his hitbox. */
    private List<LivingEntity> nearby(double radius) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius), e -> e != this && e.isAlive());
    }

    /** Turns towards (x, z), at most {@code maxTurn} degrees; returns how far he still has to turn. */
    float faceTowards(double x, double z, float maxTurn) {
        float yaw = (float) (Mth.atan2(z - getZ(), x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float newYaw = Mth.approachDegrees(getYRot(), yaw, maxTurn);
        setYRot(newYaw);
        this.yBodyRot = newYaw;
        this.yHeadRot = newYaw;
        return Mth.degreesDifferenceAbs(newYaw, yaw);
    }

    /** Turns towards {@code target} (plus {@code offset} degrees to the right), at most {@code maxTurn} degrees. */
    void faceTowards(Entity target, float maxTurn, float offset) {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F + offset;
        float newYaw = Mth.approachDegrees(getYRot(), yaw, maxTurn);
        setYRot(newYaw);
        this.yBodyRot = newYaw;
        this.yHeadRot = newYaw;
    }

    /** World position of a point on the model: {@code side} to the right, {@code up}, {@code forward}. */
    public Vec3 locator(double side, double up, double forward) {
        double s = bodyScale(); // (measured on Minus One: further out on a bigger Godzilla)
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.yBodyRot);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        return position().add(fwd.scale(forward * s)).add(right.scale(side * s)).add(0.0, up * s, 0.0);
    }

    static double distanceSqrToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / Math.max(ab.lengthSqr(), 1.0E-6), 0.0, 1.0);
        return p.distanceToSqr(a.add(ab.scale(t)));
    }

    /**
     * Clears what's in his path (Destruction.trample): everything built, wherever it stands, under his feet too (he never
     * walks about on a village's roofs), and trees; hills and mountains he climbs ({@link #climb}). Only what's built
     * below {@link #walkFloorY} (walkBreaksFromY, 60).
     */
    private void smashBlocks(ServerLevel level) {
        smashBlocks(level, Vec3.directionFromRotation(0.0F, getYRot()));
    }

    /** ...going this way (he may be driven backwards: knockBack). */
    private void smashBlocks(ServerLevel level, Vec3 forward) {
        if (!Config.GODZILLA_BREAKS_BLOCKS.get() || !ForgeEventFactory.getMobGriefingEvent(level, this)) {
            return;
        }
        AABB box = getBoundingBox().expandTowards(forward.x * 3.0, 0.0, forward.z * 3.0).inflate(1.5, 0.0, 1.5);
        int minX = Mth.floor(box.minX);
        int maxX = Mth.floor(box.maxX);
        int maxY = Mth.floor(box.maxY);
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.floor(box.maxZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] toppled = {0};
        // (the building he's knocking down to size keeps what he means to leave of it, even if he walks into it)
        Building spared = sparedBuilding();
        int sparedTop = spared != null ? spared.ground() + keptHeight() : Integer.MIN_VALUE;
        int broken = Destruction.trample(level, this, box, maxY, this.ploughTicks <= 0, (int) (400 * bodyScale()), (at, state) -> {
            if (at.getY() <= sparedTop && Math.abs(at.getX() - spared.x()) <= KNOCK_RADIUS && Math.abs(at.getZ() - spared.z()) <= KNOCK_RADIUS) {
                return true;
            }
            // what he barges through high up is flung on ahead of him; the rest crumbles
            if (at.getY() > getY() + 6.0 && toppled[0] < 48 && Destruction.godzillaBreaks(state) && this.random.nextInt(3) == 0
                    && Destruction.topple(level, at.immutable(), state, throwAhead(forward, at.getY() - getY()), true)) {
                toppled[0]++;
                return true;
            }
            return false;
        });
        if (broken == 0 && toppled[0] == 0) {
            return;
        }
        // and what stood above the gap he has torn through comes crashing down
        int over = 0;
        for (int x = minX; x <= maxX && over < 64; x++) {
            for (int z = minZ; z <= maxZ && over < 64; z++) {
                for (int y = maxY + 1; y <= maxY + 24 && over < 64; y++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (!Destruction.godzillaBreaks(state) || !Destruction.canBreak(level, pos, state, this)) {
                        break;
                    }
                    if (Destruction.topple(level, pos, state, throwAhead(forward, y - getY()).scale(0.4), true)) {
                        over++;
                    }
                }
            }
        }
    }

    /** How fast he climbs a hillside too steep to stride up (blocks a tick), and how long he's pushed on over its edge (ticks). */
    private static final double CLIMB_SPEED = 0.42;
    private static final int OVER_THE_EDGE = 12;
    /** How long he's been held up by what he's walking at, and how high he was; how long he's still pushed on; and goes through it. */
    private int blockedTicks;
    private double blockedAt;
    private int climbingOn;
    private int ploughTicks;

    /**
     * Hills and mountains don't stop him, nor does he dig through them: what he can't stride up he climbs, straight up
     * its face and on over the edge. (Something over his head, an arch of rock say, keeping him from getting any higher:
     * then he does go through it.)
     */
    private void climb() {
        if (this.ploughTicks > 0) {
            this.ploughTicks--;
        }
        boolean walks = this.zza > 0.0F && !isImmobile() && !isSwimmingAtSurface() && !isPassenger() && !isHeldAloft();
        if (!walks || this.climbingOn <= 0 && breathComing(getTarget())) {      // (his breath first, his feet on the ground)
            this.blockedTicks = 0;
            this.climbingOn = 0;
            return;
        }
        if (this.horizontalCollision) {
            if (this.blockedTicks++ == 0) {
                this.blockedAt = getY();
            }
            if (this.blockedTicks > 10) {
                this.climbingOn = OVER_THE_EDGE;
            }
            if (this.blockedTicks % 60 == 0) {
                if (getY() < this.blockedAt + 1.0) {
                    this.ploughTicks = 60;
                }
                this.blockedAt = getY();
            }
        } else if (this.climbingOn > 0) {
            this.climbingOn--;
        } else {
            this.blockedTicks = 0;
        }
        if (this.climbingOn > 0 && this.ploughTicks <= 0) {
            Vec3 on = Vec3.directionFromRotation(0.0F, getYRot()).scale(0.22);
            setDeltaMovement(on.x, this.horizontalCollision ? CLIMB_SPEED : Math.max(getDeltaMovement().y, 0.0), on.z);
            this.hasImpulse = true;
            this.fallDistance = 0.0F;
        }
    }

    /** How a block he hits at {@code height} above his feet is thrown: on ahead of him, higher ones further, scattering. */
    private Vec3 throwAhead(Vec3 forward, double height) {
        double strength = 0.3 + 0.5 * Mth.clamp(height / getBbHeight(), 0.0, 1.0);
        return new Vec3(forward.x * strength + (this.random.nextDouble() - 0.5) * 0.3, 0.1 + this.random.nextDouble() * 0.15,
                forward.z * strength + (this.random.nextDouble() - 0.5) * 0.3);
    }

    // ------------------------------------------------------------------ knocking down tall buildings

    /** How far he looks for tall buildings. */
    private static final int BUILDING_SIGHT = 64;
    /** Each swipe brings down what stands within this many blocks of the building's tallest point... */
    private static final int KNOCK_RADIUS = 8;
    /** ...this many layers at a time. */
    private static final int KNOCK_LAYERS = 10;

    /** A building: the column (x, z) where it stands tallest, the ground it stands on and its top. */
    record Building(int x, int z, int ground, int top) {
        int height() {
            return this.top - this.ground;
        }
    }

    /** Whether something he'd go after is in sight: then it's not the time to knock buildings down. */
    boolean hasPreyInSight() {
        double range = Math.min(getAttributeValue(Attributes.FOLLOW_RANGE), 64.0);
        return !level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range),
                e -> e != this && e.isAlive() && isValidTarget(e) && hasLineOfSight(e)).isEmpty();
    }

    boolean canDemolish() {
        return isActive() && getTarget() == null && !isCharging() && !isSwimmingAtSurface() && this.demolitionRest <= 0
                && Config.KNOCKS_DOWN_TALL_BUILDINGS.get() && Config.GODZILLA_BREAKS_BLOCKS.get()
                && level() instanceof ServerLevel level && ForgeEventFactory.getMobGriefingEvent(level, this);
    }

    /** The nearest building in sight standing demolishFromHeight blocks or more above the ground, if any. */
    @Nullable
    private Building findTallBuilding(ServerLevel level) {
        int threshold = tallBuildingHeight();
        int cx = Mth.floor(getX());
        int cz = Mth.floor(getZ());
        Building best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -BUILDING_SIGHT; dx <= BUILDING_SIGHT; dx += 3) {
            for (int dz = -BUILDING_SIGHT; dz <= BUILDING_SIGHT; dz += 3) {
                double d2 = dx * dx + dz * dz;
                int x = cx + dx;
                int z = cz + dz;
                if (d2 > BUILDING_SIGHT * BUILDING_SIGHT || d2 >= bestDistance || !level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                Building building = measure(level, x, top, z);
                if (building != null && building.height() >= threshold && canSee(level, building)) {
                    best = building;
                    bestDistance = d2;
                }
            }
        }
        return best;
    }

    /** The building whose top is at (x, top, z): down through what's built (and the rooms inside) to the ground. */
    @Nullable
    private static Building measure(Level level, int x, int top, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
        if (!isBuilt(level.getBlockState(pos))) {
            return null;
        }
        for (int y = top - 1; y > top - 256 && y >= level.getMinBuildHeight(); y--) {
            BlockState state = level.getBlockState(pos.setY(y));
            if (!state.isAir() && !isBuilt(state)) {
                return new Building(x, z, y, top);
            }
        }
        return null;
    }

    /** Whether a block was (most likely) put there by someone: not the ground, water, trees (stripped logs don't grow) or plants. */
    static boolean isBuilt(BlockState state) {
        return !state.isAir() && !(state.getBlock() instanceof LiquidBlock) && !state.canBeReplaced() && !Destruction.isGround(state)
                && !state.is(BlockTags.LEAVES) && (!state.is(BlockTags.LOGS) || isStripped(state)) && !state.is(BlockTags.FLOWERS) && !state.is(BlockTags.SAPLINGS)
                && !state.is(BlockTags.CORAL_BLOCKS) && !state.is(Blocks.BAMBOO) && !state.is(Blocks.CACTUS) && !state.is(Blocks.SUGAR_CANE)
                && !state.is(Blocks.KELP) && !state.is(Blocks.KELP_PLANT) && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.POINTED_DRIPSTONE)
                && !state.is(Blocks.BROWN_MUSHROOM_BLOCK) && !state.is(Blocks.RED_MUSHROOM_BLOCK) && !state.is(Blocks.MUSHROOM_STEM)
                && !state.is(Blocks.MANGROVE_ROOTS) && !state.is(Blocks.BEDROCK);
    }

    /** (There's no tag for them: by name, other mods' too.) */
    private static boolean isStripped(BlockState log) {
        return BuiltInRegistries.BLOCK.getKey(log.getBlock()).getPath().startsWith("stripped_");
    }

    private boolean canSee(ServerLevel level, Building building) {
        Vec3 top = new Vec3(building.x() + 0.5, building.top() + 0.5, building.z() + 0.5);
        BlockHitResult hit = level.clip(new ClipContext(getEyePosition(), top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().distSqr(BlockPos.containing(top)) <= 16.0;
    }

    private void startDemolitionSwipe() {
        Attack attack = (this.demolitionSwipes++ & 1) == 0 ? Attack.SWIPE_RIGHT : Attack.SWIPE_LEFT;
        this.pendingAttack = attack;
        this.pendingHitTicks = attack.hitDelay;
        this.attackCooldown = attack.length + 6;
        triggerAnim("action", attack.anim);
    }

    /**
     * How tall he really stands (blocks): his model is 92.7 pixels tall, drawn at GodzillaRenderer.SCALE (7.83) sixteenths
     * of a block per pixel. (His hitbox is a little shorter, 40.)
     */
    public static final double REAL_HEIGHT = 92.7 * 7.83 / 16.0;

    /** How tall (blocks above its ground) a building has to be for him to knock it down: demolishFromHeight, or half his height. */
    public static int tallBuildingHeight() {
        int set = Config.TALL_BUILDING_HEIGHT.get();
        return set >= 0 ? Math.max(4, set) : (int) Math.round(REAL_HEIGHT / 2.0);
    }

    /** How tall (blocks above its ground) he leaves a building he knocks down: demolishDownToHeight (or a quarter of his height), below the threshold. */
    public static int keptHeight() {
        int set = Config.KNOCK_DOWN_TO_HEIGHT.get();
        return Math.min(set >= 0 ? set : (int) Math.round(REAL_HEIGHT / 4.0), tallBuildingHeight() - 1);
    }

    /** However he comes to stop knocking {@code building} down, what's left of it isn't his to walk down in the same breath. */
    private void leaveBuilding(@Nullable Building building) {
        this.demolishing = null;
        if (building != null) {
            this.cutDown = building;
            this.cutDownTicks = CUT_DOWN_TICKS;
        }
    }

    /** Done with a building (or giving up on it): he leaves buildings alone for demolitionIntervalSeconds. */
    private void restFromDemolition() {
        leaveBuilding(this.demolishing);
        this.demolitionRest = Config.DEMOLITION_INTERVAL.get() * 20;
    }

    /**
     * A swipe at the building he's knocking down: the top {@link #KNOCK_LAYERS} layers of what stands within
     * {@link #KNOCK_RADIUS} blocks of its tallest point come down, but never below {@link #keptHeight} blocks above its
     * ground. Then he sizes up what is left of it.
     */
    private void knockDown(ServerLevel level) {
        Building building = this.demolishing;
        int keep = building.ground() + keptHeight();
        int bottom = Math.max(keep + 1, building.top() - KNOCK_LAYERS + 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int knocked = 0;
        int toppled = 0;
        // the swipe throws what it hits away from him: it topples over and comes down as rubble beyond
        Vec3 away = new Vec3(building.x() + 0.5 - getX(), 0.0, building.z() + 0.5 - getZ());
        away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, getYRot()) : away.normalize();
        for (int y = building.top(); y >= bottom; y--) {
            for (int dx = -KNOCK_RADIUS; dx <= KNOCK_RADIUS; dx++) {
                for (int dz = -KNOCK_RADIUS; dz <= KNOCK_RADIUS; dz++) {
                    if (dx * dx + dz * dz > KNOCK_RADIUS * KNOCK_RADIUS) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos.set(building.x() + dx, y, building.z() + dz));
                    if (state.isAir() || state.getBlock() instanceof LiquidBlock || !Destruction.godzillaBreaks(state)
                            || !Destruction.canBreak(level, pos, state, this)) {
                        continue;
                    }
                    double up = (y - bottom + 1) / (double) Math.max(1, building.top() - bottom + 1);
                    Vec3 push = new Vec3(away.x * (0.35 + 0.45 * up) + (this.random.nextDouble() - 0.5) * 0.25, 0.12 + 0.2 * up,
                            away.z * (0.35 + 0.45 * up) + (this.random.nextDouble() - 0.5) * 0.25);
                    if (toppled < 160 && this.random.nextInt(3) != 0 && Destruction.topple(level, pos, state, push, true)) {
                        toppled++;
                    } else if (knocked % 4 == 0 || Destruction.physicsMod()) {
                        // Minecraft's own breaking: with Physics Mod, it's what shows the pieces flying (so every block
                        // goes this way then, and nothing of ours is added on top: no doubled debris)
                        level.destroyBlock(pos, false, this);
                    } else {
                        if (knocked % 6 == 0) {
                            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5,
                                    pos.getZ() + 0.5, 4, 0.6, 0.6, 0.6, 0.2);
                        }
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                    knocked++;
                }
            }
        }
        if (knocked == 0) {
            // it won't come down: he gives up on it
            restFromDemolition();
            return;
        }
        level.playSound(null, building.x() + 0.5, bottom, building.z() + 0.5, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 6.0F, 0.5F);
        this.demolishing = tallestStanding(level, building, keep);
        if (this.demolishing == null) {
            restFromDemolition(); // down to size
            leaveBuilding(building);
        }
    }

    /** The building he's not to walk down just now, whatever he meant to leave of it: the one he's knocking down, or just has. */
    @Nullable
    private Building sparedBuilding() {
        return this.demolishing != null ? this.demolishing : this.cutDownTicks > 0 ? this.cutDown : null;
    }

    /** What is left of a building after a swipe: its tallest column still standing above {@link #keptHeight}, if any. */
    @Nullable
    private static Building tallestStanding(ServerLevel level, Building was, int keep) {
        int threshold = keptHeight() + 1;
        int reach = KNOCK_RADIUS + 4;
        int from = Math.min(level.getMaxBuildHeight() - 1, was.top() + 40);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Building best = null;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = was.x() + dx;
                int z = was.z() + dz;
                for (int y = from; y > keep; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) {
                        continue;
                    }
                    if (isBuilt(state)) {
                        Building building = measure(level, x, y, z);
                        if (building != null && building.height() >= threshold && (best == null || building.top() > best.top())) {
                            best = building;
                        }
                    }
                    break;
                }
            }
        }
        return best;
    }

    /** For the game tests: knock down the building standing on {@code base} (its lowest block). */
    public void knockDown(BlockPos base) {
        int top = base.getY();
        BlockPos.MutableBlockPos pos = base.mutable();
        for (int y = base.getY(); y < base.getY() + 128; y++) {
            BlockState state = level().getBlockState(pos.setY(y));
            if (isBuilt(state)) {
                top = y;
            } else if (!state.isAir()) {
                break;
            }
        }
        this.demolishing = new Building(base.getX(), base.getZ(), base.getY() - 1, top);
        this.demolitionRest = 0; // (told to: no waiting)
    }

    /** For the game tests: ticks until he'll look for another building to knock down. */
    public int getDemolitionRest() {
        return this.demolitionRest;
    }

    /** For the game tests: whether he's still busy knocking a building down. */
    public boolean isDemolishing() {
        return this.demolishing != null;
    }

    // ------------------------------------------------------------------ boss bar, sounds, saving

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

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        // (nor over a roar of his)
        return isActive() && !isCharging() && !inChase() && this.roaringTicks <= 0 && !isSnarling() ? nextIdle() : null;
    }

    /** Which of his two idle growls is next. */
    private boolean secondIdle;

    /** His idle growls by turns: one, then the other, never the same one twice running. */
    public SoundEvent nextIdle() {
        SoundEvent sound = (this.secondIdle ? ModSounds.GODZILLA_IDLE_2 : ModSounds.GODZILLA_IDLE_1).get();
        this.secondIdle = !this.secondIdle;
        if (level().isClientSide) {
            this.growledAt = this.tickCount;
        } else {
            level().broadcastEntityEvent(this, GROWLS);
        }
        return sound;
    }

    /** (Client) the tick he last began to growl. */
    private int growledAt = -1000;

    @Override
    public void handleEntityEvent(byte id) {
        if (id == GROWLS) {
            this.growledAt = this.tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** (Client) how far he's into a growl, his mouth open a little: 0 (shut) to 1. */
    public float growl(float partial) {
        float t = this.tickCount - this.growledAt + partial;
        return Mth.clamp(Math.min(t / 5.0F, (GROWL_TICKS - t) / 20.0F), 0.0F, 1.0F);
    }

    /** His jaws closing on something: only this, nothing of his over it. */
    protected SoundEvent biteSound() {
        return ModSounds.GODZILLA_BITE.get();
    }

    /** His claws raking across, or null: the air they cut through, and his own animation's sound, are all there is to hear. */
    @Nullable
    protected SoundEvent scratchSound() {
        return null;
    }

    /** {@code sound} cut short for whoever's near him: there's another to be heard instead. */
    private void hush(ServerLevel level, SoundEvent sound) {
        hush(level, position(), sound);
    }

    static void hush(ServerLevel level, Vec3 at, SoundEvent sound) {
        net.minecraft.network.protocol.game.ClientboundStopSoundPacket stop =
                new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(sound.getLocation(), SoundSource.HOSTILE);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < 400.0 * 400.0) {
                player.connection.send(stop);
            }
        }
    }

    @Override
    public int getAmbientSoundInterval() {
        return 500;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GODZILLA_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GODZILLA_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 12.0F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // footsteps come from the walking animation's sound keyframes
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.personality != null) {
            tag.put("Personality", this.personality.save());
        }
        if (this.encounterId != null) {
            tag.putUUID("Encounter", this.encounterId);
        }
        tag.putInt("Phase", getPhase().ordinal());
        tag.putInt("PhaseTicks", this.phaseTicks);
        tag.putInt("BreathCooldown", this.breathCooldown);
        tag.putInt("FirstBreathDelay", this.firstBreathDelay);
        tag.putInt("RoarTimer", this.roarTimer);
        tag.putInt("Burns", getBurnTicks());
        tag.putString("Defeat", this.defeat.name());
        tag.putInt("GhidorahDowns", this.ghidorahDowns);
        if (this.downedBy != null) {
            tag.putUUID("DownedBy", this.downedBy);
        }
        tag.putInt("StrikeOwed", this.strikeOwed);
        ListTag breathed = new ListTag();
        this.breathedAt.forEach(id -> breathed.add(NbtUtils.createUUID(id)));
        tag.put("BreathedAt", breathed);
        tag.putBoolean("LastStandUsed", this.lastStandUsed);
        tag.putBoolean("AnsweredTanks", this.answeredTanks);
        tag.putInt("FullPowerCooldown", this.fullPowerCooldown);
        if (this.foe != null) {
            tag.putUUID("Foe", this.foe);
        }
        if (this.hunted != null && this.huntedAt != null) {
            tag.putUUID("Hunted", this.hunted);
            tag.putDouble("HuntedX", this.huntedAt.x);
            tag.putDouble("HuntedZ", this.huntedAt.z);
        }
        long now = level().getGameTime();
        tag.putBoolean("TakaoBattled", this.battled);
        if (this.battlePending) {
            tag.putInt("TakaoPendingJaw", Math.max(1, getJawTicks()));
        }
        CompoundTag fought = this.battle != null ? this.battle.save() : this.battleSaved;
        if (fought != null) {
            if (this.battle != null) {
                fought.putInt("Elapsed", (int) (now - this.battle.start()));
            }
            tag.put("TakaoBattle", fought);
        }
        if (this.entityData.get(DATA_CHARRED) > now) {
            tag.putInt("Charred", (int) (this.entityData.get(DATA_CHARRED) - now));
            tag.putInt("CharredTicks", this.entityData.get(DATA_CHARRED_TICKS));
        }
        this.wayHome.save(tag);
        if (keepsAwayFromTakao()) {
            tag.putInt("KeepsAway", (int) (this.keepsAwayTill - now));
            tag.putDouble("KeepsAwayX", this.keepsAwayAt.x);
            tag.putDouble("KeepsAwayY", this.keepsAwayAt.y);
            tag.putDouble("KeepsAwayZ", this.keepsAwayAt.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Personality")) {
            this.personality = KaijuPersonality.load(tag.getCompound("Personality"), this instanceof GodzillaMinusZeroEntity
                    ? KaijuPersonality.Profile.MINUS_ZERO : KaijuPersonality.Profile.MINUS_ONE);
        }
        this.wayHome.load(tag);
        this.encounterId = tag.hasUUID("Encounter") ? tag.getUUID("Encounter") : null;
        if (tag.contains("Phase")) {
            int phase = Mth.clamp(tag.getInt("Phase"), 0, Phase.values().length - 1);
            this.entityData.set(DATA_PHASE, phase);
            this.phaseTicks = tag.getInt("PhaseTicks");
            this.bossEvent.setVisible(phase != Phase.COLLAPSING.ordinal() && phase != Phase.DEAD.ordinal());
        }
        this.breathCooldown = tag.getInt("BreathCooldown");
        this.firstBreathDelay = tag.getInt("FirstBreathDelay");   // (0 for a Godzilla saved before there was a delay)
        if (tag.contains("RoarTimer")) {
            this.roarTimer = tag.getInt("RoarTimer");
        }
        this.entityData.set(DATA_BURNS, Mth.clamp(tag.getInt("Burns"), 0, BURN_TICKS));
        try {
            this.defeat = tag.contains("Defeat") ? Defeat.valueOf(tag.getString("Defeat")) : Defeat.NONE;
        } catch (IllegalArgumentException e) {
            this.defeat = Defeat.NONE;
        }
        if (this.defeat == Defeat.NONE && (getPhase() == Phase.COLLAPSING || getPhase() == Phase.DEAD)) {
            this.defeat = Defeat.REGENERATE; // (saved by a version from before evolving: he gets up as he would have)
        }
        this.foe = tag.hasUUID("Foe") ? tag.getUUID("Foe") : null;
        this.hunted = tag.hasUUID("Hunted") ? tag.getUUID("Hunted") : null;
        this.huntedAt = this.hunted != null ? new Vec3(tag.getDouble("HuntedX"), 0.0, tag.getDouble("HuntedZ")) : null;
        this.ghidorahDowns = tag.getInt("GhidorahDowns");
        this.downedBy = tag.hasUUID("DownedBy") ? tag.getUUID("DownedBy") : null;
        this.strikeOwed = tag.getInt("StrikeOwed");
        this.breathedAt.clear();
        for (Tag id : tag.getList("BreathedAt", Tag.TAG_INT_ARRAY)) {
            this.breathedAt.add(NbtUtils.loadUUID(id));
        }
        this.lastStandUsed = tag.getBoolean("LastStandUsed");
        this.answeredTanks = tag.getBoolean("AnsweredTanks");
        this.fullPowerCooldown = tag.getInt("FullPowerCooldown");
        long now = level().getGameTime();
        this.battled = tag.getBoolean("TakaoBattled");
        this.battlePending = tag.contains("TakaoPendingJaw");
        if (this.battlePending) {
            this.stunTicks = tag.getInt("TakaoPendingJaw");
            this.entityData.set(DATA_JAW, this.stunTicks);
        }
        this.battleSaved = tag.contains("TakaoBattle") ? tag.getCompound("TakaoBattle") : null;
        if (tag.contains("Charred")) {
            this.entityData.set(DATA_CHARRED_TICKS, Math.max(1, tag.getInt("CharredTicks")));
            this.entityData.set(DATA_CHARRED, now + tag.getInt("Charred"));
        }
        if (tag.contains("KeepsAway")) {
            this.keepsAwayTill = now + tag.getInt("KeepsAway");
            this.keepsAwayAt = new Vec3(tag.getDouble("KeepsAwayX"), tag.getDouble("KeepsAwayY"), tag.getDouble("KeepsAwayZ"));
        }
        // Godzillas saved by an older version of the mod walked faster.
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(0.36D);
        }
    }

    // ------------------------------------------------------------------ encounters (encounter.KaijuEncounterManager)

    /**
     * How far under the water he's kept (blocks, times his size) while an encounter or his personality keeps him out of
     * sight: his back and plates well under the surface.
     */
    public static final double SUBMERGED_SINK = 13.0;
    /** The moves a preview (/godzilla animation preview) shows, for filming: seen, but harming nothing. */
    public static final String[] PREVIEWS = {"tail_swipe", "stomp_1", "stomp_2", "scratch_1", "scratch_2", "claw_up", "roar_1", "roar_2",
            "roar_3", "atomic_charge", "atomic_fire"};

    /** What he's like and what he's about (meters, his state): every Godzilla has one; made when first wanted. */
    @Nullable
    private KaijuPersonality personality;
    /** The natural encounter he's part of (the manager's), or null: a Godzilla from a spawn egg or a command. */
    @Nullable
    private UUID encounterId;
    /** What the encounter has him do (it's not saved: the manager gives it again each time it looks in). */
    @Nullable
    private EncounterOrder encounterOrder;
    /** What his personality has him do on his own (worked out once a second), or null: his usual goals. */
    @Nullable
    private EncounterOrder personalOrder;
    /** A preview under way: the ticks it has left (harmless meanwhile). */
    private int previewTicks;
    /** An atomic_charge preview: where his charge is stopped, before the beam (charge ticks), -1 none. */
    private int previewChargeStop = -1;

    public KaijuPersonality personality() {
        if (this.personality == null) {
            this.personality = new KaijuPersonality(this instanceof GodzillaMinusZeroEntity ? KaijuPersonality.Profile.MINUS_ZERO
                    : KaijuPersonality.Profile.MINUS_ONE);
        }
        return this.personality;
    }

    @Nullable
    public UUID encounterId() {
        return this.encounterId;
    }

    public void setEncounter(@Nullable UUID id) {
        this.encounterId = id;
        if (id == null) {
            this.encounterOrder = null;
        }
    }

    public void setEncounterOrder(@Nullable EncounterOrder order) {
        this.encounterOrder = order;
    }

    @Nullable
    public EncounterOrder encounterOrder() {
        return this.encounterOrder;
    }

    /**
     * Whether his personality has a say in what he does: he came in a natural encounter, or /godzilla behavior set has
     * put him in a state. (A Godzilla from a spawn egg or a command, left alone, behaves as he always has; his meters
     * still move, for /godzilla debug behavior.) Never while a player plays as him.
     */
    public boolean steeredByPersonality() {
        return !isNoAi() && (this.encounterId != null && Config.PERSONALITIES.get()
                || this.personality != null && this.personality.forced() != null);
    }

    /** What he's to do now, for EncounterGoal: the encounter's order, else his own; null, his usual goals. */
    @Nullable
    EncounterOrder currentOrder() {
        if (isKeepingAway() && !isNoAi()) {
            return EncounterOrder.withdraw(this.wayHome.to() != null ? this.wayHome.to() : this.keepsAwayAt);
        }
        if (!steeredByPersonality()) {
            return null;
        }
        return this.encounterOrder != null ? this.encounterOrder : this.personalOrder;
    }

    /** (Server) whether he's swimming under the water, fins and all, rather than along its surface. */
    private boolean swimsUnder;

    /** Whether he's swimming under the water, fins and all (server side), rather than with them out of it. */
    public boolean isSwimmingUnder() {
        return isSwimmingAtSurface() && this.swimsUnder;
    }

    /**
     * Whether, in water {@code depth} blocks deep, he swims under it. Minus One: only when he's kept out of sight; Minus
     * Zero: wherever it's deeper than he is tall, and never where it isn't (GodzillaMinusZeroEntity).
     */
    protected boolean swimsUnder(double depth) {
        return keepsUnder();
    }

    /** Whether he's kept under the water (swimming lower, out of sight). */
    boolean keepsUnder() {
        EncounterOrder order = currentOrder();
        return (order != null && order.submerged() || this.instincts.dives()) && getTarget() == null && !isCharging();
    }

    /** A preview under way: his moves seen, nothing hurt or broken by them. */
    public boolean isHarmless() {
        return this.previewTicks > 0;
    }

    /** Whether, as his personality has him now, he goes after {@code entity}. */
    private boolean personalityLets(LivingEntity entity) {
        if (!steeredByPersonality() || Rivals.rivals(this, entity)) {
            return true;
        }
        KaijuBehavior state = personality().state();
        if (state.hunts()) {
            return true;
        }
        // (whoever's just hurt him, he answers, whatever he's about)
        if (entity == getLastHurtByMob() && this.tickCount - getLastHurtByMobTimestamp() < 400) {
            return true;
        }
        double near = 40.0 * bodyScale();
        return state == KaijuBehavior.TERRITORIAL && entity instanceof Player && distanceToSqr(entity) < near * near;
    }

    /** The nearest player he'd notice (not spectating, not in creative) within {@code range}, or null. */
    @Nullable
    private Player noticed(ServerLevel level, double range) {
        Player best = null;
        double bestD = range * range;
        for (Player p : level.players()) {
            if (p.isSpectator() || p.isCreative() || !p.isAlive()) {
                continue;
            }
            double d = p.distanceToSqr(this);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** Once a second: his meters, his state, what he does about it (if his personality has a say). */
    private void tickPersonality(ServerLevel level) {
        KaijuPersonality me = personality();
        me.rates(Config.PERSONALITY_AGGRESSION.get().floatValue(), Config.PERSONALITY_CURIOSITY.get().floatValue());
        Player p = noticed(level, 160.0 * bodyScale());
        double d = p == null ? -1.0 : Math.sqrt(p.distanceToSqr(this));
        boolean seen = p != null && hasLineOfSight(p);
        boolean water = isSwimmingAtSurface() || isInWater();
        KaijuBehavior entered = me.tick(new KaijuPersonality.Stimulus(d, seen, getTarget() != null, getHealth() / getMaxHealth(), water,
                isCharging()), this.random, 1);
        if (this.encounterId != null && !KaijuEncounterManager.exists(level, this.encounterId)) {
            // (his encounter's over: he went, while he was unloaded; he's not to stay, nor to come back as a second one)
            discard();
            return;
        }
        // out of sight under the water, following them: no boss bar to give him away
        boolean hidden = steeredByPersonality() && keepsUnder() && (this.swimsUnder || !isSwimmingAtSurface());
        if (this.bossEvent.isVisible() == hidden) {
            this.bossEvent.setVisible(!hidden);
        }
        if (!steeredByPersonality()) {
            this.personalOrder = null;
            return;
        }
        this.personalOrder = orderFor(level, me.state(), p, water);
        if (entered != null) {
            voice(entered);
        }
    }

    /** What his own state has him do (when no encounter tells him), or null: his usual goals. */
    @Nullable
    private EncounterOrder orderFor(ServerLevel level, KaijuBehavior state, @Nullable Player p, boolean water) {
        double s = bodyScale();
        UUID who = p == null ? null : p.getUUID();
        return switch (state) {
            case CURIOUS -> p == null ? null : EncounterOrder.observe(who, 48.0 * s, false);
            case ALERT -> EncounterOrder.hold(who, water);
            case STALKING -> p == null ? null : EncounterOrder.stalk(who, 64.0 * s, water);
            case INTIMIDATING -> p == null ? null : EncounterOrder.observe(who, 36.0 * s, water);
            case TERRITORIAL -> p == null ? null : EncounterOrder.observe(who, 30.0 * s, false);
            case RETREATING -> {
                Vec3 sea = KaijuEncounterManager.seaward(level, position(), p == null ? null : p.position(), 160.0);
                yield sea == null ? null : EncounterOrder.withdraw(sea);
            }
            case EXHAUSTED, DORMANT -> EncounterOrder.hold(who, water);
            default -> null;
        };
    }

    /** Going into {@code state}: a roar that says so, now and then (not mid-move). */
    private void voice(KaijuBehavior state) {
        if (isCharging() || this.pendingHitTicks >= 0 || this.stunTicks > 0 || isSwimmingAtSurface() || this.roaringTicks > 0
                || this.whip != null || isIntimidating()) {
            return;
        }
        if (!personality().roarFor(state, level().getGameTime())) {
            return;
        }
        RoarMood mood = state == KaijuBehavior.TERRITORIAL ? RoarMood.TERRITORIAL
                : state == KaijuBehavior.INTIMIDATING ? RoarMood.DOMINANCE : RoarMood.AGGRESSIVE;
        getNavigation().stop();
        this.roaringTicks = roarFor(mood);
        this.roarTimer = Math.max(Config.ROAR_INTERVAL.get() * 20, 1);
    }

    /** One of Minus Zero's three roars ({@code i}: 0-2), as it is; the ticks it has him standing, -1 not his. */
    protected int roarNumber(int i) {
        return -1;
    }

    /**
     * A preview of one of his moves ({@link #PREVIEWS}), for filming: it plays out as it would, its blows landing on
     * nothing and breaking nothing. Returns null if it's begun, else why not (a key under commands...preview.).
     */
    @Nullable
    public String preview(String what) {
        if (!isActive()) {
            return "not_ready";
        }
        stopActions();
        switch (what) {
            case "tail_swipe" -> {
                int ticks = TailWhip.ticks(tailStrikes());
                this.previewTicks = TailWhip.LEAD_IN + ticks + 20;
                startTailWhip(tailStrikes());
            }
            case "stomp_1", "stomp_2", "scratch_1", "scratch_2" -> {
                Attack attack = Attack.valueOf(what.toUpperCase(java.util.Locale.ROOT));
                this.previewTicks = attack.length + 10;
                this.pendingAttack = attack;
                this.pendingHitTicks = attack.hitDelay;
                this.attackCooldown = attack.length + 10;
                getNavigation().stop();
                triggerAnim("action", attack.anim);
            }
            case "claw_up" -> {
                this.previewTicks = CLAW_UP_TICKS + 10;
                getNavigation().stop();
                triggerAnim("action", "claw_up");
            }
            case "roar_1", "roar_2", "roar_3" -> {
                this.previewTicks = 400;
                int ticks = roarNumber(what.charAt(5) - '1');
                if (ticks < 0) {
                    this.previewTicks = 0;
                    return "minus_zero_only";
                }
                getNavigation().stop();
                this.roaringTicks = ticks;
                this.previewTicks = ticks + 10;
            }
            case "atomic_charge", "atomic_fire" -> {
                if (what.equals("atomic_charge")) {
                    this.previewChargeStop = BEAM_START_TICK - 1;
                    this.previewTicks = BEAM_START_TICK + 20;
                } else {
                    this.previewTicks = chargeLength() + 20;
                }
                getNavigation().stop();
                startCharging();
            }
            default -> {
                return "unknown";
            }
        }
        return null;
    }

    /** Whatever move he's in the middle of stopped (a preview, a charge, a whip, a roar): himself again. */
    public void stopActions() {
        cancelBreath();
        if (this.whip != null) {
            endTailWhip();
        }
        this.pendingAttack = null;
        this.pendingHitTicks = -1;
        this.roaringTicks = 0;
        this.delayedRoar = null;
        this.previewTicks = 0;
        this.previewChargeStop = -1;
        triggerAnim("action", "rest");
    }

    private void tickPreview() {
        if (this.previewTicks <= 0) {
            return;
        }
        if (this.previewChargeStop >= 0 && this.chargeTicks >= this.previewChargeStop) {
            this.previewChargeStop = -1;
            cancelBreath();
            this.breathCooldown = 0;
        }
        this.previewTicks--;
    }

    /**
     * What an encounter (or his own state) has him do, before his usual goals: go somewhere, keep his distance and watch
     * someone, circle them, follow them unseen, head back out to sea, or stay still. Not while he has something to
     * fight (his usual goals fight it), not mid-move.
     */
    static class EncounterGoal extends Goal {
        private final GodzillaEntity godzilla;
        private int repath;

        EncounterGoal(GodzillaEntity godzilla) {
            this.godzilla = godzilla;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private boolean free() {
            GodzillaEntity g = this.godzilla;
            return g.isActive() && !g.isIntimidating() && g.getTarget() == null && !g.isCharging() && g.whip == null
                    && g.pendingHitTicks < 0 && g.roaringTicks <= 0 && g.currentOrder() != null;
        }

        @Override
        public boolean canUse() {
            return free();
        }

        @Override
        public boolean canContinueToUse() {
            return free();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.repath = 0;
        }

        @Override
        public void stop() {
            this.godzilla.getNavigation().stop();
        }

        @Override
        public void tick() {
            GodzillaEntity g = this.godzilla;
            EncounterOrder order = g.currentOrder();
            if (order == null || !(g.level() instanceof ServerLevel level)) {
                return;
            }
            Player p = order.player() == null ? null : level.getPlayerByUUID(order.player());
            if (p != null && (p.isSpectator() || !p.isAlive())) {
                p = null;
            }
            if (p != null) {
                g.getLookControl().setLookAt(p, 10.0F, 10.0F);
            }
            if (--this.repath > 0) {
                return;
            }
            this.repath = 10;
            Vec3 to = switch (order.kind()) {
                case GO_TO, WITHDRAW -> order.pos();
                case OBSERVE -> p == null ? null : keepAt(g, p.position(), order.radius());
                case CIRCLE -> p == null ? null : round(g, p.position(), order.radius(), order.dir());
                case STALK -> p == null ? null : behind(p, order.radius());
                case HOLD -> null;
            };
            if (to == null) {
                g.getNavigation().stop();
                g.getMoveControl().setWantedPosition(g.getX(), g.getY(), g.getZ(), 0.0);
                if (p != null) {
                    g.faceTowards(p.getX(), p.getZ(), 2.0F);
                }
                return;
            }
            g.getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.8 * order.speed());
        }

        /** Where he keeps about {@code radius} from {@code who}: nearer if he's further, back off if closer; null, stay. */
        @Nullable
        private static Vec3 keepAt(GodzillaEntity g, Vec3 who, double radius) {
            Vec3 off = g.position().subtract(who).multiply(1.0, 0.0, 1.0);
            double d = off.length();
            if (Math.abs(d - radius) < 10.0 * g.bodyScale()) {
                return null;
            }
            Vec3 dir = d > 1.0E-3 ? off.scale(1.0 / d) : new Vec3(1.0, 0.0, 0.0);
            Vec3 spot = who.add(dir.scale(radius));
            return new Vec3(spot.x, g.getY(), spot.z);
        }

        /** The next point round {@code who} at {@code radius}, the way {@code dir} goes. */
        private static Vec3 round(GodzillaEntity g, Vec3 who, double radius, int dir) {
            double a = Math.atan2(g.getZ() - who.z, g.getX() - who.x) + dir * Math.min(0.6, 18.0 / Math.max(radius, 1.0));
            return new Vec3(who.x + Math.cos(a) * radius, g.getY(), who.z + Math.sin(a) * radius);
        }

        /** About {@code radius} behind {@code p}, the way they're facing. */
        private static Vec3 behind(Player p, double radius) {
            Vec3 look = Vec3.directionFromRotation(0.0F, p.getYRot());
            return p.position().subtract(look.scale(radius));
        }
    }

    // ------------------------------------------------------------------ GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new MainController(this, "main", ANIM_TRANSITION, this::mainAnimation)
                .setAnimationSpeedHandler(g -> g.isWalkAnimation() && !g.motion().alive() ? SHAPE_WALK_SPEED : 1.0)
                .setSoundKeyframeHandler(this::onSoundKeyframe)
                .setParticleKeyframeHandler(this::onParticleKeyframe));
        // (before his actions: a bite or a snarl of his goes over it)
        controllers.add(new AnimationController<>(this, "head", ACTION_BLEND,
                state -> keepsHeadUp() && isSwimmingAtSurface() && !isReared() ? state.setAndContinue(SWIM_HEAD_UP) : PlayState.STOP));
        controllers.add(new ActionController(this, "action", ACTION_BLEND, state -> PlayState.STOP)
                .triggerableAnim("attack", ATTACK)
                .triggerableAnim("bite", BITE_ANIM)
                .triggerableAnim("stomp", STOMP)
                .triggerableAnim("swipe_right", SWIPE_RIGHT)
                .triggerableAnim("swipe_left", SWIPE_LEFT)
                .triggerableAnim("spin_whip", SPIN_WHIP)
                .triggerableAnim("tail_strike", TAIL_STRIKE_ANIM)
                .triggerableAnim("tail_strike_glow", TAIL_STRIKE_GLOW_ANIM)
                .triggerableAnim("swim_peek", SWIM_PEEK)
                .triggerableAnim("swim_bite", SWIM_BITE_ANIM)
                .triggerableAnim("swim_snarl", SWIM_SNARL)
                .triggerableAnim("swim_snap", SWIM_SNAP)
                .triggerableAnim("roar", ROAR)
                .triggerableAnim("stomp_1", STOMP_1)
                .triggerableAnim("stomp_2", STOMP_2)
                .triggerableAnim("scratch_1", SCRATCH_1)
                .triggerableAnim("scratch_2", SCRATCH_2)
                .triggerableAnim("claw_up", CLAW_UP)
                .triggerableAnim("roar_1", ROAR_1)
                .triggerableAnim("roar_2", ROAR_2)
                .triggerableAnim("roar_3", ROAR_3)
                .triggerableAnim("entrance_roar", ENTRANCE_ROAR)
                .triggerableAnim("rest", REST)
                .triggerableAnim("knocked_back", KNOCKED_BACK)
                .triggerableAnim("hurled", HURLED)
                .triggerableAnim("slammed", SLAMMED)
                .triggerableAnim("knocked_out", KNOCKED_OUT)
                .triggerableAnim("mauled", MAULED)
                .setAnimationSpeedHandler(GodzillaEntity::actionSpeed)
                .setSoundKeyframeHandler(this::onSoundKeyframe)
                .setParticleKeyframeHandler(this::onParticleKeyframe));
        // (last: over the others' neck, head and jaw while he has a mine in his mouth, and, swimming, while his upper jaw
        // is blown off and grows back: his head up out of the water, the wound in the air)
        controllers.add(new AnimationController<>(this, "mouth", ACTION_BLEND,
                state -> holdsMine() || getJawTicks() > 0 && isSwimmingAtSurface() && !isReared()
                        ? state.setAndContinue(SWIM_MINE_HOLD) : PlayState.STOP));
    }

    /** His actions' controller (his attacks and roars, triggered): what's playing can be cut. */
    static final class ActionController extends AnimationController<GodzillaEntity> {
        ActionController(GodzillaEntity animatable, String name, int transition, AnimationStateHandler<GodzillaEntity> handler) {
            super(animatable, name, transition, handler);
        }

        void cut() {
            stopTriggeredAnimation();
        }
    }

    @Nullable
    ActionController actionController() {
        Object controller = getAnimatableInstanceCache().getManagerForId(getId()).getAnimationControllers().get("action");
        return controller instanceof ActionController c ? c : null;
    }

    /** How fast the action playing goes: Minus Zero's tail attacks faster (godzillaMinusZeroTailAttackSpeed). */
    private double actionSpeed() {
        ActionController c = actionController();
        RawAnimation playing = c == null ? null : c.getCurrentRawAnimation();
        return playing == TAIL_STRIKE_ANIM || playing == TAIL_STRIKE_GLOW_ANIM || playing == SPIN_WHIP && tailStrikes()
                ? Config.MINUS_ZERO_TAIL_SPEED.get() : 1.0;
    }

    /** (Client side) whether an action of his (an attack, a roar) is playing over his main clip, for the in-game checks. */
    public boolean isActionPlaying() {
        ActionController c = actionController();
        return c != null && c.isPlayingTriggeredAnimation();
    }

    /**
     * His main controller: his tail whip played on the whip's own clock (from the synced game time it started: every
     * client at the same point in it, a player who's only just come along too, however long the config makes it).
     */
    static final class MainController extends AnimationController<GodzillaEntity> {
        private static final String WALK_NAME = "animation.gojira.walking";
        /** Where his walk's clock was as the walk clip was last started. */
        private double walkFrom;

        MainController(GodzillaEntity animatable, String name, int transition, AnimationStateHandler<GodzillaEntity> handler) {
            super(animatable, name, transition, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            double t = super.adjustTick(tick);
            // (PAUSED too: a clip that holds its last frame is paused once it gets there, and is asked again next frame.
            // On plain time then, a whip played faster than its clip would jump back into the middle of its swing, every
            // other frame, till it's over)
            State now = getAnimationState();
            boolean playing = now == State.RUNNING || now == State.PAUSED;
            if (playing && this.currentAnimation != null && this.animatable.isTailWhipping()
                    && this.currentAnimation.animation().name().startsWith("animation.gojira.tail_whip")) {
                return this.animatable.tailWhipAnimTick(tick - Math.floor(tick));
            }
            if (now == State.RUNNING && this.currentAnimation != null && this.animatable.motion().alive()
                    && WALK_NAME.equals(this.currentAnimation.animation().name())) {
                // (by how far he's gone. 0: GeckoLib starting it, or starting it over: on from where the last time round
                // left off, so his footsteps, its keyframes, come again each time)
                double walked = this.animatable.walkClock(tick - Math.floor(tick));
                if (t <= 0.0) {
                    double since = walked - this.walkFrom;
                    this.walkFrom = since >= WALK_CYCLE && since < 2.0 * WALK_CYCLE ? this.walkFrom + WALK_CYCLE : walked;
                }
                return Math.max(0.0, walked - this.walkFrom);
            }
            return t;
        }
    }

    private PlayState mainAnimation(AnimationState<GodzillaEntity> state) {
        this.walkAnimation = false;
        if (chasePosed()) {
            return state.setAndContinue(IDLE);      // (under his "emily_chase" controller's: GodzillaMinusZeroEntity)
        }
        if (isTailWhipping() && getPhase() == Phase.ACTIVE) {
            boolean left = getTailWhip() == 1;
            if (legacyStyle(STYLE_LEGACY_WHIP)) {
                return state.setAndContinue(left ? TAIL_WHIP_LEGACY_LEFT : TAIL_WHIP_LEGACY_RIGHT);
            }
            return state.setAndContinue(left ? TAIL_WHIP_LEFT : TAIL_WHIP_RIGHT);
        }
        switch (getPhase()) {
            case EMERGING:
                return state.setAndContinue(EMERGE);
            case RISING:
                return state.setAndContinue(RISE);
            case COLLAPSING:
                return state.setAndContinue(COLLAPSE);
            case DEAD:
                return state.setAndContinue(LIE_DEAD);
            default:
                break;
        }
        RawAnimation held = isHeldAloft() ? heldAnimation() : null;
        if (held != null) {
            return state.setAndContinue(held);
        }
        if (isSpent()) {
            return state.setAndContinue(BEAM_SPENT);    // (his beam died out: his head hung, breathing hard)
        }
        if (isCharging() && !isSeaBreathing() && !(getChargeState() == CHARGE_COOLING && standsToRoar())) {
            return state.setAndContinue(chargeAnimation());
        }
        if (isReared()) {
            return state.setAndContinue(IDLE); // (standing up in the water, to roar)
        }
        if (isSwimmingAtSurface() || this.shapeSwimming) {
            return state.setAndContinue(SWIM);
        }
        if ((state.isMoving() || getY() - this.yo > 0.1) && !staggering()) {     // (or climbing: straight up a steep hillside)
            this.walkAnimation = true;
            return state.setAndContinue(WALK);
        }
        return state.setAndContinue(IDLE);
    }

    /** (Client side) his stagger or his fall playing: he's being driven back over the ground, or lies there; not walking. */
    private boolean staggering() {
        ActionController c = actionController();
        RawAnimation playing = c == null || !c.isPlayingTriggeredAnimation() ? null : c.getCurrentRawAnimation();
        return playing != null && (playing == KNOCKED_BACK || playing == HURLED || playing == SLAMMED || playing == KNOCKED_OUT);
    }

    /** (Client side) whether he's down on the ground, slammed or knocked out, or getting up again: for the in-game checks. */
    public boolean isFalling() {
        ActionController c = actionController();
        RawAnimation playing = c == null || !c.isPlayingTriggeredAnimation() ? null : c.getCurrentRawAnimation();
        return playing != null && (playing == SLAMMED || playing == KNOCKED_OUT);
    }

    /** His charge (Minus Zero's has his second blast in it: animation.gojira.charge_zero). */
    protected RawAnimation chargeAnimation() {
        return CHARGE;
    }

    /** Held up off the ground by King Ghidorah, his struggle, if he has one (Minus Zero: animation.gojira.lifted). */
    @Nullable
    protected RawAnimation heldAnimation() {
        return null;
    }

    // ------------------------------------------------------------------ (client side) what his body does of itself (LivingMotion; his model turns his bones by it)

    /** How much there is of each now: walking, swimming, busy (a move, a charge, a whip), spent by what he's just done, braced for a blow. */
    public static final int WALKING = 0;
    public static final int SWIMMING = 1;
    public static final int BUSY = 2;
    public static final int SPENT = 3;
    public static final int BRACED = 4;
    /** His habits: his head up, tasting the air; his shoulders worked loose; the end of his tail flicked. */
    public static final int SNIFFS = 0;
    public static final int ROLLS_SHOULDERS = 1;
    public static final int FLICKS_TAIL = 2;

    @Nullable
    private LivingMotion motion;
    private float healthSeen = Float.NaN;
    private int joltedAt = -1000;
    private float jolt;
    private float joltSide;
    /** How spent he is (1 to 0), and how far on his breathing is (radians): quicker and deeper, spent or hurt. */
    private float spent;
    private double breathed;
    private double breathedO;
    private boolean threatened;

    public LivingMotion motion() {
        if (this.motion == null) {
            this.motion = new LivingMotion(getUUID().getMostSignificantBits(), 5, new LivingMotion.Habit(260, 620, 56, true),
                    new LivingMotion.Habit(340, 800, 44, true), new LivingMotion.Habit(120, 320, 22, false));
        }
        return this.motion;
    }

    /** How hard he's breathing, 0 to 1: spent, or badly hurt. */
    public float breathesHard() {
        return Math.max(this.spent, Mth.clamp(1.1F - 1.6F * getHealth() / getMaxHealth(), 0.0F, 1.0F));
    }

    public double breathed(float partial) {
        return Mth.lerp(partial, this.breathedO, this.breathed);
    }

    private void liveTick() {
        float health = getHealth();
        float lost = this.healthSeen - health;
        KingGhidorahEntity foe = null;
        if (this.tickCount % 5 == 0 || lost > getMaxHealth() * 0.01F) {
            for (KingGhidorahEntity k : level().getEntitiesOfClass(KingGhidorahEntity.class, getBoundingBox().inflate(100.0), LivingEntity::isAlive)) {
                if (foe == null || k.distanceToSqr(this) < foe.distanceToSqr(this)) {
                    foe = k;
                }
            }
            this.threatened = foe != null && foe.comesAt(this);
        }
        if (lost > getMaxHealth() * 0.01F) {
            this.jolt = Mth.clamp(0.35F + lost / getMaxHealth() * 7.0F, 0.0F, 1.0F);
            this.joltedAt = this.tickCount;
            Vec3 from = foe == null ? Vec3.ZERO : foe.position().subtract(position()).yRot(this.yBodyRot * Mth.DEG_TO_RAD);
            this.joltSide = foe == null ? (this.tickCount % 2 == 0 ? 1.0F : -1.0F) : from.x < 0.0 ? 1.0F : -1.0F;      // (1: hit from his right)
        }
        this.healthSeen = health;
        boolean busy = isCharging() || isTailWhipping() || isActionPlaying() || isHeldAloft() || isReared() || getJawTicks() > 0 || !isActive();
        this.spent = getChargeState() == CHARGE_COOLING || isStrikeWhip() ? 1.0F : Math.max(0.0F, this.spent - 1.0F / 160.0F);
        this.breathedO = this.breathed;
        this.breathed += 0.075 + 0.11 * Math.max(breathesHard(), this.walkAnimation ? 0.2F : 0.0F);
        if (breathesHard() > 0.35F && !busy && !isUnderWater() && Mth.floor(this.breathed / Mth.TWO_PI) > Mth.floor(this.breathedO / Mth.TWO_PI)) {
            Vec3 mouth = locator(0.0, 36.0, 12.0);
            level().playLocalSound(mouth.x, mouth.y, mouth.z, SoundEvents.HORSE_BREATHE, SoundSource.HOSTILE, 1.0F + 3.0F * breathesHard(),
                    0.5F - 0.08F * (float) Math.min(1.0, bodyScale() - 1.0), false);
        }
        motion().tick(this.yBodyRot, Mth.wrapDegrees(this.yHeadRot - this.yBodyRot), getXRot(), getY() - this.yo, !busy,
                this.walkAnimation ? 1.0F : 0.0F, isSwimmingAtSurface() ? 1.0F : 0.0F, busy ? 1.0F : 0.0F, this.spent, this.threatened && !busy ? 1.0F : 0.0F);
    }

    /** A blow just taken, throwing him: how far, from 1 down to nothing in a second or so; and from which side (1 his right, -1 his left). */
    public float jolt(float partial) {
        float t = this.tickCount - this.joltedAt + partial;
        return t < 0.0F || t > 30.0F ? 0.0F : this.jolt * Math.min(1.0F, t / 2.0F) * (float) Math.exp(-t / 7.0F);
    }

    public float joltSide() {
        return this.joltSide;
    }

    /** How hard it is on him to hold his beam (0 to 1): more the longer, and his second (Minus Zero's) most. */
    public float strain(float partial) {
        if (getChargeState() != CHARGE_GLOWING) {
            return 0.0F;
        }
        float t = getChargeSeconds(partial) * 20.0F - BEAM_SECONDS * 20.0F;
        float surge = SURGE_TICK - BEAM_START_TICK;
        return t < 0.0F ? 0.0F : surges() && t >= surge ? Math.min(1.0F, 0.6F + (t - surge) / 80.0F) : Math.min(0.35F, t / 200.0F);
    }

    /** What he's at, for his model: when it changes, one's drawn going over into the other. */
    public int blendKey() {
        ActionController c = actionController();
        if (c != null && c.isPlayingTriggeredAnimation()) {
            return System.identityHashCode(c.getCurrentRawAnimation());
        }
        return getPhase() != Phase.ACTIVE ? -1 - getPhase().ordinal() : isTailWhipping() ? 4 : getChargeState() == CHARGE_GLOWING && !isSeaBreathing() ? 3
                : isSwimmingAtSurface() || this.shapeSwimming ? keepsHeadUp() ? 5 : 2 : this.walkAnimation ? 1 : 0;
    }

    /** ...and over how long (ticks): into a move in a quarter of a second, out of one in rather more than half, off walking in half, to a stand in rather more. */
    public float blendTicks() {
        return getPhase() == Phase.EMERGING || getPhase() == Phase.RISING ? 0.0F
                : staggering() || isHeldAloft() || getPhase() != Phase.ACTIVE ? 3.0F
                : isActionPlaying() || isTailWhipping() || getChargeState() == CHARGE_GLOWING ? 5.0F
                : isSwimmingAtSurface() ? 8.0F : this.walkAnimation ? 10.0F : 13.0F;
    }

    // ------------------------------------------------------------------ played by a player (Walkers: entity.PlayerGodzilla)

    /**
     * Client side, as a player's shape (Walkers draws it in their place, but never ticks it): up and about (not emerging
     * from the ground), where the player is (so its sounds come from them), swimming when they are.
     */
    public void prepareAsShape(Player player) {
        if (getPhase() != Phase.ACTIVE) {
            this.entityData.set(DATA_PHASE, Phase.ACTIVE.ordinal());
        }
        setPosRaw(player.getX(), player.getY(), player.getZ());
        this.shapeSwimming = player.isInWater() && !player.onGround();
        // (his tail swipe played out: turning with the player again)
        if (getTailWhip() != 0 && tailWhipElapsed(0.0F) > this.entityData.get(DATA_WHIP_TICKS) + 2) {
            this.entityData.set(DATA_WHIP, 0);
        }
        // charging, his head follows where the player looks (the beam goes where they look)
        float pitch = 0.0F;
        float yaw = 0.0F;
        if (getChargeState() == CHARGE_GLOWING) {
            pitch = Mth.clamp((float) (-player.getXRot() - beamPose().slope()), MIN_AIM, MAX_AIM);
            yaw = Mth.clamp(Mth.wrapDegrees(player.getYHeadRot() - player.yBodyRot), -MAX_AIM_YAW, MAX_AIM_YAW);
        }
        this.aimO = this.aimClient;
        this.aimClient = pitch;
        this.aimYawO = this.aimYawClient;
        this.aimYawClient = yaw;
    }

    /** Client side, as a player's shape: one of the moves (an animation of the "action" controller). */
    public void playShapeMove(String animation) {
        triggerAnim("action", animation);
    }

    /**
     * Client side, as {@code player}'s shape: his tail swipe (the add-on's, as the mob's: entity.TailWhip), round to his
     * left or right from now, his body turned through it about the foot he pivots on (the main controller plays it from
     * this clock; GodzillaRenderer turns and places him), the player's own view staying put. Over once it's played out
     * ({@link #prepareAsShape}).
     */
    public void startShapeWhip(Player player, boolean left) {
        int ticks = TailWhip.ticks(tailStrikes());
        TailWhip.Path path = TailWhip.path(this instanceof GodzillaMinusZeroEntity, left, false);
        float yaw0 = player.yBodyRot;
        Vec3 planted = TailWhip.world(player.position(), yaw0, bodyScale(), path.pivot());
        setStyle(STYLE_LEGACY_WHIP, false);
        this.entityData.set(DATA_WHIP_START, (int) (level().getGameTime() + TailWhip.LEAD_IN));
        this.entityData.set(DATA_WHIP_TICKS, ticks);
        this.entityData.set(DATA_WHIP_YAW, yaw0);
        this.entityData.set(DATA_WHIP_FOOT, new org.joml.Vector3f((float) planted.x, (float) planted.y, (float) planted.z));
        this.entityData.set(DATA_WHIP, left ? 1 : 2);
    }

    /** As a player's shape (either side): whether the breath he's charging is his Full Power breath (Minus Zero's). */
    public void setShapeFullPower(boolean on) {
        boolean full = on && hasFullPower();
        if (isFullPower() != full) {
            this.entityData.set(DATA_FULL_POWER, full);
        }
    }

    /** Client side, as a player's shape: his Full Power burns, this many ticks from healed (Walkers never ticks him). */
    public void setShapeFullBurns(int ticks) {
        if (getFullBurnTicks() != ticks) {
            this.entityData.set(DATA_FULL_BURNS, Math.max(0, ticks));
        }
    }

    /** Client side, as a player's shape: the atomic breath's charge (CHARGE_GLOWING, CHARGE_COOLING or CHARGE_NONE). */
    public void setShapeCharge(int state) {
        if (getChargeState() != state) {
            setChargeState(state);
        }
    }

    private void onSoundKeyframe(SoundKeyframeEvent<GodzillaEntity> event) {
        String name = event.getKeyframeData().getSound();
        if (name.equals("godzilla.roar") || name.equals("godzilla.roar2")) {
            return; // the server sends his roars, so they carry for thousands of blocks (broadcastRoar)
        }
        if (name.equals("godzilla.death")) {
            return; // (the server's, as he dies: it isn't to be heard twice over)
        }
        RegistryObject<SoundEvent> known = ModSounds.BY_NAME.get(name);
        SoundEvent sound = known == null ? null : name.startsWith("godzilla.idle") ? nextIdle() : known.get();
        String clip = event.getController().getCurrentAnimation() == null ? "" : event.getController().getCurrentAnimation().animation().name();
        if (name.equals("godzilla.attack") && scratchSound() != null && (clip.contains("scratch") || clip.contains("swipe"))) {
            sound = scratchSound();
        }
        if (sound != null) {
            // (a bigger Godzilla's carry as much further as he's bigger, from as much higher up: Minus Zero's claws, jaws
            // and tail are heard as Minus One's are, from twice as far off)
            double s = bodyScale();
            float volume = (name.equals("godzilla.attack") ? 6.0F : 12.0F) * (float) s;
            level().playLocalSound(getX(), getY() + 6.0 * s, getZ(), sound, SoundSource.HOSTILE, volume,
                    0.95F + this.random.nextFloat() * 0.1F, false);
            if (name.equals("godzilla.step")) {
                Disturbances.tread(level(), locator(0.0, 0.0, FOOT_FORWARD), (float) (2.5 * s));
            }
        }
    }

    private void onParticleKeyframe(ParticleKeyframeEvent<GodzillaEntity> event) {
        EffectHooks.particleKeyframe.spawn(this, event.getKeyframeData().getEffect(), event.getKeyframeData().getLocator());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    // ------------------------------------------------------------------ AI

    /**
     * Walks straight at the wanted position, no pathfinding. Vanilla MoveControl turns up to 90 degrees a tick; a
     * 45 block kaiju turns slowly (add-on: max_turn 15).
     */
    static class GodzillaMoveControl extends MoveControl {
        /** Ticks to get up to his pace, and to stop. */
        private static final float GETS_GOING = 12.0F;
        private static final float PULLS_UP = 7.0F;
        private final float maxTurn;
        /** How fast he's going (as setSpeed takes it) and turning (degrees a tick): so much of him doesn't start, stop or come round all at once. */
        private float pace;
        private float turning;
        private int lastTick;

        GodzillaMoveControl(Mob mob) {
            this(mob, 5.0F);
        }

        GodzillaMoveControl(Mob mob, float maxTurn) {
            super(mob);
            this.maxTurn = maxTurn;
        }

        @Override
        public void tick() {
            if (this.mob.tickCount - this.lastTick > 3) {
                this.pace = 0.0F;           // (rooted to the spot meanwhile by something: from a standstill again)
                this.turning = 0.0F;
            }
            this.lastTick = this.mob.tickCount;
            if (this.operation == MoveControl.Operation.MOVE_TO) {
                this.operation = MoveControl.Operation.WAIT;
                double dx = this.wantedX - this.mob.getX();
                double dz = this.wantedZ - this.mob.getZ();
                if (dx * dx + dz * dz < 9.0) {
                    pullUp();
                    return;
                }
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
                float off = Mth.wrapDegrees(yaw - this.mob.getYRot());
                this.turning = Mth.approach(this.turning, Mth.clamp(off * 0.4F, -this.maxTurn, this.maxTurn), this.maxTurn * 0.25F);
                this.mob.setYRot(this.rotlerp(this.mob.getYRot(), this.mob.getYRot() + this.turning, this.maxTurn));
                float speed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
                float want = Math.abs(off) > 60.0F ? speed * 0.25F : speed;
                this.pace = Mth.approach(this.pace, want,
                        (float) this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) / (want > this.pace ? GETS_GOING : PULLS_UP));
                this.mob.setSpeed(this.pace);
            } else {
                pullUp();
            }
        }

        /** Nowhere to go (now): a last pace or two on, slower and slower, if he's on his feet and free to. */
        private void pullUp() {
            this.turning = 0.0F;
            if (this.pace <= 0.01F || !this.mob.onGround()) {
                this.pace = 0.0F;
                this.mob.setZza(0.0F);
                return;
            }
            this.pace = Math.max(0.0F, this.pace - (float) this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) / PULLS_UP);
            this.mob.setSpeed(this.pace);
        }
    }

    /** Walks (or swims) straight at his target and attacks when in reach (no pathfinding: he goes through things). */
    static class ChaseGoal extends Goal {
        private final GodzillaEntity godzilla;

        ChaseGoal(GodzillaEntity godzilla) {
            this.godzilla = godzilla;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.godzilla.getTarget();
            return this.godzilla.isActive() && !this.godzilla.isIntimidating()
                    && (target != null && target.isAlive() || this.godzilla.getHuntedBoat() != null || this.godzilla.hunted != null);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = this.godzilla.getTarget();
            ShinseiMaruEntity boat = this.godzilla.getHuntedBoat();
            if (target == null && boat != null) {
                // nobody aboard her: he goes for the boat itself
                this.godzilla.getLookControl().setLookAt(boat, 10.0F, 10.0F);
                if (this.godzilla.canReach(boat, 0.0) && this.godzilla.attackCooldown <= 0 && this.godzilla.roaringTicks <= 0
                        && this.godzilla.pendingHitTicks < 0) {
                    this.godzilla.startAttack(null);
                }
                this.godzilla.getMoveControl().setWantedPosition(boat.getX(), boat.getY(), boat.getZ(), 1.0);
                return;
            }
            if (target == null) {
                Vec3 at = this.godzilla.huntedAt;
                if (this.godzilla.hunted != null && at != null) {
                    this.godzilla.getMoveControl().setWantedPosition(at.x, this.godzilla.getY(), at.z, 1.0);
                }
                return;
            }
            this.godzilla.getLookControl().setLookAt(target, 10.0F, 10.0F);
            if (this.godzilla.waitsForTransformation(target)) {
                // (he can't be hurt till it's done: he stands and waits for him, watching)
                this.godzilla.getNavigation().stop();
                this.godzilla.faceTowards(target, 3.0F, 0.0F);
                return;
            }
            if (this.godzilla.strikesFirst(target)) {
                // (his tail strike before anything else: up to him till his tail reaches him, and round with it)
                if (!this.godzilla.inTailReach(target)) {
                    this.godzilla.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
                } else if (this.godzilla.attackCooldown <= 0 && this.godzilla.roaringTicks <= 0 && this.godzilla.pendingHitTicks < 0) {
                    this.godzilla.startAttack(target);
                } else {
                    this.godzilla.faceTowards(target, 3.0F, 0.0F);
                }
                return;
            }
            if (this.godzilla.canTailWhip(target) && !this.godzilla.canReach(target, 0.0)) {
                // beside or behind him, out where his tail reaches: no turning round to it, his tail comes round on it
                if (this.godzilla.attackCooldown <= 0 && this.godzilla.roaringTicks <= 0 && this.godzilla.pendingHitTicks < 0) {
                    this.godzilla.startAttack(target);
                }
                return;
            }
            if (target instanceof KingGhidorahEntity king && this.godzilla.attackCooldown > 10 && this.godzilla.roaringTicks <= 0
                    && !this.godzilla.isSwimmingAtSurface()) {
                if (king.comesAt(this.godzilla)) {
                    this.godzilla.faceTowards(target, 3.0F, 0.0F);      // (he sets himself for it, where he stands)
                    return;
                }
                if (this.godzilla.shiftsGround-- > 0) {
                    Vec3 to = Rivals.round(this.godzilla, king, (this.godzilla.attackSerial & 1) == 0 ? 1 : -1);
                    this.godzilla.getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.9);
                    return;
                }
            }
            if (this.godzilla.canReach(target, 0.0)) {
                if (this.godzilla.attackCooldown <= 0 && this.godzilla.roaringTicks <= 0) {
                    this.godzilla.startAttack(target);
                } else {
                    this.godzilla.faceTowards(target, 3.0F, 0.0F);
                }
                if (this.godzilla.isSwimmingAtSurface()) {
                    // keep after a fleeing boat while snapping at it
                    this.godzilla.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
                }
            } else {
                this.godzilla.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
            }
        }
    }

    /**
     * When there's nothing for him to kill, a building he sees standing half his height (demolishFromHeight) or more gets
     * knocked down, a swipe at a time, to a quarter of his height (demolishDownToHeight); then he leaves it alone.
     */
    static class DemolishGoal extends Goal {
        /** He stops this close to the building (horizontally) and swipes at it. */
        private static final double REACH = 16.0;
        private final GodzillaEntity godzilla;
        private int scanDelay;
        private int timeout;

        DemolishGoal(GodzillaEntity godzilla) {
            this.godzilla = godzilla;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.godzilla.isIntimidating()) {
                return false;
            }
            if (this.godzilla.demolishing == null) {
                if (--this.scanDelay > 0 || !this.godzilla.canDemolish()) {
                    return false;
                }
                this.scanDelay = 20;
                if (this.godzilla.hasPreyInSight()) {
                    return false; // (his targeting picks it up; the killing comes first)
                }
                this.godzilla.demolishing = this.godzilla.findTallBuilding((ServerLevel) this.godzilla.level());
            }
            return this.godzilla.demolishing != null && this.godzilla.canDemolish();
        }

        @Override
        public void start() {
            this.timeout = 120 * 20;
        }

        @Override
        public boolean canContinueToUse() {
            return this.godzilla.demolishing != null && this.godzilla.canDemolish() && !this.godzilla.isIntimidating() && --this.timeout > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Building building = this.godzilla.demolishing;
            if (building == null) {
                return;
            }
            double x = building.x() + 0.5;
            double z = building.z() + 0.5;
            double dx = x - this.godzilla.getX();
            double dz = z - this.godzilla.getZ();
            this.godzilla.getLookControl().setLookAt(x, building.top(), z);
            if (dx * dx + dz * dz > REACH * REACH) {
                this.godzilla.getMoveControl().setWantedPosition(x, building.ground() + 1, z, 0.8);
            } else if (this.godzilla.faceTowards(x, z, 4.0F) < 25.0F && this.godzilla.attackCooldown <= 0
                    && this.godzilla.pendingHitTicks < 0 && this.godzilla.roaringTicks <= 0) {
                this.godzilla.startDemolitionSwipe();
            }
        }

        @Override
        public void stop() {
            if (this.timeout <= 0) {
                this.godzilla.restFromDemolition(); // (taking too long: he gives up on it)
            } else {
                this.godzilla.leaveBuilding(this.godzilla.demolishing);
            }
        }
    }

    /** How far off he sees something built to go and destroy, and how long he'll be at one building at most (ticks). */
    private static final int RUIN_SIGHT = 128;
    /** ...and how far below where he stands, or above it: anything further down a cliff or up a mountain, he can't get at. */
    private static final double RUIN_HEIGHT = 64.0;
    private static final int RUIN_PATIENCE = 45 * 20;
    /** What he couldn't bring down (somebody's claim, say): left alone. */
    private final List<BlockPos> leftStanding = new ArrayList<>();
    @Nullable
    private BlockPos ruining;
    private int ruinAttacks;

    /** What he's doing, for a failed game test to say. */
    public String whatHesAt() {
        return "at " + position() + ", target " + getTarget() + ", ruining " + this.ruining + ", left " + this.leftStanding + ", demolishing " + this.demolishing
                + ", phase " + getPhase() + ", immobile " + isImmobile() + ", walking " + this.zza + ", on the ground " + onGround() + ", held up "
                + this.horizontalCollision + " " + this.blockedTicks + ", roaring " + this.roaringTicks + ", hit in " + this.pendingHitTicks + ", goals "
                + this.goalSelector.getRunningGoals().map(goal -> goal.getGoal().getClass().getSimpleName()).toList();
    }

    /** The building he's destroying, or on his way to destroy (null: none). */
    @Nullable
    public BlockPos getRuining() {
        return this.ruining;
    }

    private boolean canRuin() {
        return isActive() && getTarget() == null && getHuntedBoat() == null && !isCharging() && !isSwimmingAtSurface() && !isIntimidating()
                && this.demolishing == null && !inChase() && Config.GODZILLA_DESTROYS_VILLAGES.get() && Config.GODZILLA_BREAKS_BLOCKS.get()
                && level() instanceof ServerLevel level && ForgeEventFactory.getMobGriefingEvent(level, this);
    }

    /** A blow at the building he's at: his feet, his claws if it's tall enough for them, and every third one his tail. */
    private void startRuinAttack(ServerLevel level) {
        int height = this.ruining.getY() - Mth.floor(getY());
        int n = this.ruinAttacks++;
        if (n % 3 == 2 && onGround() && Config.TAIL_WHIP_IMPROVED.get()) {
            startTailWhip(this.random.nextBoolean());
            return;
        }
        Attack attack = height > 8.0 * bodyScale() ? styled(n % 2 == 0 ? Attack.SWIPE_RIGHT : Attack.SWIPE_LEFT)
                : !Config.ANIM_STOMPS.get() ? Attack.STOMP : n % 2 == 0 ? Attack.STOMP_1 : Attack.STOMP_2;
        this.pendingAttack = attack;
        this.pendingHitTicks = attackTicks(attack, false);
        this.attackCooldown = attackTicks(attack, true) + 10;
        triggerAnim("action", attack.anim);
    }

    /**
     * With nothing to hunt, whatever's built within sight of him is destroyed, building by building, the nearest first: a
     * village, a town, another mod's towers. He walks to it (through whatever's in between) and over it, stamping on it,
     * raking it down and sweeping it away with his tail, till there's nothing of it standing; then the next.
     */
    static class RuinGoal extends Goal {
        private final GodzillaEntity godzilla;
        private int scanDelay;
        private int ticks;

        RuinGoal(GodzillaEntity godzilla) {
            this.godzilla = godzilla;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            GodzillaEntity g = this.godzilla;
            if (--this.scanDelay > 0 || !g.canRuin()) {
                return false;
            }
            this.scanDelay = 20;
            if (g.hasPreyInSight()) {
                return false;
            }
            g.ruining = next();
            return g.ruining != null;
        }

        @Nullable
        private BlockPos next() {
            GodzillaEntity g = this.godzilla;
            // (as a rule the nearest; now and then off another way)
            BlockPos from = g.blockPosition();
            if (g.getRandom().nextInt(4) == 0) {
                from = from.offset(g.getRandom().nextInt(81) - 40, 0, g.getRandom().nextInt(81) - 40);
            }
            return Structures.nearest((ServerLevel) g.level(), from, 0.0, RUIN_SIGHT,
                    p -> p.getY() < g.getY() - RUIN_HEIGHT || g.leftStanding.stream().anyMatch(q -> Structures.flat(p, q) < 12.0 * 12.0)
                            || p.getY() > g.getY() + RUIN_HEIGHT && Structures.foot((ServerLevel) g.level(), p).getY() > g.getY() + RUIN_HEIGHT);
        }

        @Override
        public void start() {
            this.ticks = 0;
        }

        @Override
        public boolean canContinueToUse() {
            return this.godzilla.ruining != null && this.godzilla.canRuin();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            GodzillaEntity g = this.godzilla;
            if (g.ruining == null || !(g.level() instanceof ServerLevel level)) {
                return;
            }
            this.ticks++;
            if (this.ticks % 10 == 0 && !Structures.standing(level, g.ruining)) {
                g.ruining = next();             // (flat: on to the next)
                this.ticks = 0;
                return;
            }
            double x = g.ruining.getX() + 0.5;
            double z = g.ruining.getZ() + 0.5;
            double d = Math.hypot(x - g.getX(), z - g.getZ());
            if (d < 24.0 * g.bodyScale() && this.ticks > RUIN_PATIENCE || this.ticks > 4 * RUIN_PATIENCE) {
                if (g.leftStanding.size() > 32) {
                    g.leftStanding.remove(0);
                }
                g.leftStanding.add(g.ruining);  // (it won't come down, or he can't get at it)
                g.ruining = null;
                return;
            }
            g.getLookControl().setLookAt(x, g.ruining.getY(), z);
            if (g.pendingHitTicks >= 0 || g.roaringTicks > 0) {
                return;
            }
            if (d < 17.0 * g.bodyScale() && g.attackCooldown <= 0 && (d < 4.0 || g.faceTowards(x, z, 4.0F) < 30.0F)) {
                g.startRuinAttack(level);
                return;
            }
            g.getMoveControl().setWantedPosition(x, g.getY(), z, 0.9);
        }

        @Override
        public void stop() {
            this.godzilla.ruining = null;
            this.scanDelay = 10;
        }
    }

    /** Calm wandering; like the add-on's move_to_water behaviour he likes to head for water. */
    static class WanderGoal extends Goal {
        private final GodzillaEntity godzilla;
        @Nullable
        private Vec3 destination;
        private int timeout;

        WanderGoal(GodzillaEntity godzilla) {
            this.godzilla = godzilla;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!this.godzilla.isActive() || this.godzilla.isIntimidating() || this.godzilla.getTarget() != null
                    || this.godzilla.getRandom().nextInt(100) != 0) {
                return false;
            }
            this.destination = pickDestination();
            return this.destination != null;
        }

        @Nullable
        private Vec3 pickDestination() {
            Level level = this.godzilla.level();
            Vec3 fallback = null;
            for (int i = 0; i < 12; i++) {
                double angle = this.godzilla.getRandom().nextDouble() * Math.PI * 2.0;
                double dist = 16.0 + this.godzilla.getRandom().nextDouble() * 32.0;
                int x = Mth.floor(this.godzilla.getX() + Math.cos(angle) * dist);
                int z = Mth.floor(this.godzilla.getZ() + Math.sin(angle) * dist);
                BlockPos top = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(x, 0, z));
                Vec3 candidate = Vec3.atBottomCenterOf(top);
                if (level.getFluidState(top.below()).is(FluidTags.WATER)) {
                    return candidate;
                }
                if (fallback == null) {
                    fallback = candidate;
                }
            }
            return fallback;
        }

        @Override
        public void start() {
            this.timeout = 600;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.destination == null || !this.godzilla.isActive() || this.godzilla.getTarget() != null || this.godzilla.isIntimidating()
                    || --this.timeout <= 0) {
                return false;
            }
            double dx = this.destination.x - this.godzilla.getX();
            double dz = this.destination.z - this.godzilla.getZ();
            return dx * dx + dz * dz > 16.0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (this.destination != null) {
                this.godzilla.getMoveControl().setWantedPosition(this.destination.x, this.destination.y, this.destination.z, 0.8);
            }
        }

        @Override
        public void stop() {
            this.destination = null;
        }
    }

    /** Like the add-on's nearest_attackable_target: anything that isn't another Godzilla, within 128 blocks. */
    static class GodzillaTargetGoal extends NearestAttackableTargetGoal<LivingEntity> {
        GodzillaTargetGoal(GodzillaEntity godzilla) {
            super(godzilla, LivingEntity.class, 20, true, false, godzilla::isValidTarget);
        }

        @Override
        protected AABB getTargetSearchArea(double range) {
            return this.mob.getBoundingBox().inflate(range, range, range);
        }

        @Override
        public boolean canUse() {
            GodzillaEntity g = (GodzillaEntity) this.mob;
            return g.isActive() && super.canUse() && !(this.target instanceof Player p && g.instincts.sizesUp(p));
        }
    }
}
