package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;

/**
 * Godzilla Minus Zero: what Godzilla Minus One becomes when he's brought down (GodzillaEntity's evolve, once per Minus
 * One), or what his own spawn egg brings. He is Minus One in every way but his size, one and a half times Minus One's
 * standing height ({@link #SCALE}: his whole body, and with it every point on it and every reach that comes from it: his
 * mouth and beam, his claws, tail, feet, face; his hitbox is one and a half times Minus One's), and his end: brought down, he collapses and
 * never gets up again (no evolving, no regenerating). His numbers (health, damage, speed, cooldowns) and every move,
 * sound and rule are Minus One's.
 */
public class GodzillaMinusZeroEntity extends GodzillaEntity {
    /**
     * One and a half times Minus One's standing height (the same model, client.render.GodzillaMinusZeroRenderer, scaled
     * by it); King Ghidorah stands as much taller than Ghidorah (KingGhidorahEntity.REAL_HEIGHT).
     */
    public static final double SCALE = 1.5;

    public GodzillaMinusZeroEntity(EntityType<? extends GodzillaMinusZeroEntity> type, Level level) {
        super(type, level);
        bossBarName(Component.translatable("boss." + GodzillaMinusOne.MODID + ".godzilla_minus_zero"));
    }

    /** A naval mine is nothing in his mouth: he doesn't catch them (Minus One does). */
    @Override
    protected boolean catchesMines() {
        return false;
    }

    @Override
    public double bodyScale() {
        return SCALE;
    }

    /**
     * His breath has a second blast: his first beam lasts 2 s longer; after its explosion his plates dim for 2 s, light
     * up again for 2 s, then punch down as he fires a second beam (wider by SURGE_WIDTH, hitting twice as often), and 2
     * s after it lands, a second explosion...
     */
    @Override
    public boolean surges() {
        return true;
    }

    /** ...each twice as big as Minus One's (every radius: kill, radiation, crater, scorch, ruins, flattening; the cloud). */
    @Override
    public double blastScale() {
        return 2.0;
    }

    /** Every other spin of his, his tail strike instead (the tip of his tail punched up and glowing, then twice as hard). */
    @Override
    public boolean tailStrikes() {
        return true;
    }

    /** His charge from the Godzilla -0.0 add-on's heat ray (tools/retarget_bedrock.py), his second blast in it... */
    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlayAndHold("animation.gojira.charge_zero");
    /** ...his Full Power breath's, one beam... */
    private static final RawAnimation CHARGE_FULL = RawAnimation.begin().thenPlayAndHold("animation.gojira.charge_zero_full");
    /** ...and his charge of 0.1.0 (tools/make_minus_zero_animations.py; Full Power: Minus One's charge). */
    private static final RawAnimation CHARGE_LEGACY = RawAnimation.begin().thenPlayAndHold("animation.gojira.charge_zero_legacy");

    /**
     * His charge: the add-on's heat ray on his own model (charging, firing, the recoil and the recovery, his second blast
     * in it; his Full Power breath one beam), or, with Config minusZeroChargeAnimation off, his charge of 0.1.0. Either
     * way his plates light as client.render.GodzillaMinusZeroRenderer has them.
     */
    @Override
    protected RawAnimation chargeAnimation() {
        if (legacyStyle(STYLE_LEGACY_CHARGE)) {
            return isFullPower() ? super.chargeAnimation() : CHARGE_LEGACY;
        }
        return isFullPower() ? CHARGE_FULL : CHARGE;
    }

    /** Firing in his own charge (both of them), crouched forward: his mouth 11 blocks lower than Minus One's (17 at his size). */
    private static final BeamPose CROUCHED_POSE = new BeamPose(new Vec3(-0.02, 24.62, 21.21),
            new Vec3(-0.12, 24.62, 24.42), new Vec3(-7.71, 5.40, 218.34));

    @Override
    protected BeamPose beamPose() {
        return legacyStyle(STYLE_LEGACY_CHARGE) ? CHARGE_POSE : CROUCHED_POSE;
    }

    @Override
    protected boolean legacyCharge() {
        return !Config.ANIM_MINUS_ZERO_CHARGE.get();
    }

    /**
     * His three roars from the add-on (Config minusZeroRoarVariants), by why he roars: roar_1 his territory, roar_2 a
     * challenge, roar_3 to cow someone; each its own length (ticks, the action blend in) and its roar's sound as its
     * jaws open (ticks in).
     */
    public static final String[] ROARS = {"roar_1", "roar_2", "roar_3"};
    public static final int[] ROAR_LENGTHS = {ACTION_BLEND + 140, ACTION_BLEND + 165, ACTION_BLEND + 165};
    public static final int[] ROAR_SOUND_AT = {ACTION_BLEND + 23, ACTION_BLEND + 26, ACTION_BLEND + 32};

    /** Each of them has a sound of its own. */
    public static net.minecraft.sounds.SoundEvent roarSound(int i) {
        return (i == 1 ? ModSounds.MINUS_ZERO_ROAR_2 : i == 2 ? ModSounds.MINUS_ZERO_ROAR_3 : ModSounds.GODZILLA_ROAR).get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent biteSound() {
        return ModSounds.MINUS_ZERO_BITE.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent scratchSound() {
        return ModSounds.MINUS_ZERO_SCRATCH.get();
    }

    /** The last of them he let out (never the same one twice running), -1 none yet. */
    private int lastRoar = -1;

    @Override
    protected int roarFor(RoarMood mood) {
        if (!Config.ANIM_MINUS_ZERO_ROARS.get()) {
            return super.roarFor(mood);
        }
        int i = mood.ordinal();
        if (i == this.lastRoar) {
            i = (i + 1 + this.random.nextInt(2)) % ROARS.length;
        }
        this.lastRoar = i;
        roarWith(ROARS[i], roarSound(i), ROAR_SOUND_AT[i]);
        return ROAR_LENGTHS[i];
    }

    @Override
    protected int roarNumber(int i) {
        this.lastRoar = i;
        roarWith(ROARS[i], roarSound(i), ROAR_SOUND_AT[i]);
        return ROAR_LENGTHS[i];
    }

    /** For the in-game checks and the commands: the roar he let out last (0-2), -1 none yet. */
    public int lastRoar() {
        return this.lastRoar;
    }

    /** His roar as his beam dies out: his first (the territorial one), whole, on his feet, his crouch over the charge left at once. */
    @Override
    protected void roarAfterBreath() {
        if (ownBreathRoar()) {
            roarNumber(0);
        } else {
            super.roarAfterBreath();
        }
    }

    private boolean ownBreathRoar() {
        return standsToRoar() && Config.ANIM_MINUS_ZERO_ROARS.get();
    }

    @Override
    protected boolean standsToRoar() {
        return !legacyStyle(STYLE_LEGACY_CHARGE);
    }

    @Override
    public int breathRoarTicks() {
        return ownBreathRoar() ? ROAR_LENGTHS[0] : super.breathRoarTicks();
    }

    @Override
    public String breathRoarClip() {
        return ownBreathRoar() ? ROARS[0] : super.breathRoarClip();
    }

    @Override
    public int breathRoarSoundAt() {
        return ownBreathRoar() ? ROAR_SOUND_AT[0] : super.breathRoarSoundAt();
    }

    /** G-Ghidorah dead of his breath: he looks down, spent (5 s), and then his third roar. */
    @Override
    protected boolean roarsOverTheDead() {
        return true;
    }

    @Override
    protected int victoryRoar() {
        return roarNumber(2);
    }

    /** For the game tests: how long that roar is. */
    public int victoryRoarTicks() {
        return ROAR_LENGTHS[2];
    }

    // ------------------------------------------------------------------ mauled by King Ghidorah as he lies there

    /** How many of King Ghidorah's bites have scarred him (tools/make_bite_scars.py: up to SCARS). They stay on him. */
    private static final EntityDataAccessor<Integer> DATA_SCARS = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    public static final int SCARS = 6;
    /** King Ghidorah's had his fill of him, this time he's down. */
    private boolean mauledThisTime;

    /** How many scars King Ghidorah's jaws have left on him (both sides). */
    public int scars() {
        return this.entityData.get(DATA_SCARS);
    }

    /** For the harness and the commands: this many of them. */
    public void setScars(int scars) {
        this.entityData.set(DATA_SCARS, Mth.clamp(scars, 0, SCARS));
    }

    /** Brought down by King Ghidorah, and to get up again: lying there (or falling). */
    public boolean liesBeaten() {
        return getDefeat() == Defeat.RECOVER && (getPhase() == Phase.COLLAPSING || getPhase() == Phase.DEAD) && isAlive();
    }

    /** ...and King Ghidorah hasn't had his fill of him yet. */
    boolean awaitsMauling() {
        return liesBeaten() && !this.mauledThisTime;
    }

    void doneMauling() {
        this.mauledThisTime = true;
    }

    /**
     * King Ghidorah's jaws shut on him where he lies ({@code at}): he squirms (animation.gojira.mauled, over his pose
     * lying there), and has another scar to show for it. (It takes none of his health: he's down already.)
     */
    void mauled(ServerLevel level, Vec3 at) {
        if (!liesBeaten()) {
            return;
        }
        setScars(scars() + 1);
        triggerAnim("action", "mauled");
        level.playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_ROAR2.get(), SoundSource.HOSTILE, 5.0F, 1.35F);
        level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3F, 0.03F, 0.03F), 3.0F),
                at.x, at.y, at.z, 50, 2.5, 2.0, 2.5, 0.1);
        ModNetwork.shake(level, at, 120.0, 0.9F, 0.6F);
    }

    /** Getting up again: the next time he's down, King Ghidorah may be at him again. */
    private void upAgain() {
        if (this.mauledThisTime && isActive()) {
            this.mauledThisTime = false;
        }
    }

    /** He has a Full Power Atomic Breath (GodzillaEntity#hasFullPower): every fin lit, a beam half as wide again, a blast 1.25 times his own, 10 blocks deep at most. */
    @Override
    public boolean hasFullPower() {
        return true;
    }

    private static final RawAnimation LIFTED = RawAnimation.begin().thenLoop("animation.gojira.lifted");

    /**
     * Held up by King Ghidorah, a suspended, backward-arched struggle (tools/make_minus_zero_animations.py): his torso
     * tilted back, belly bared, head back and jaws open, arms flung out, legs loose and kicking, tail trailing below.
     */
    @Override
    protected RawAnimation heldAnimation() {
        return LIFTED;
    }

    /** Brought down, he falls for good: no Godzilla after him, and he doesn't regenerate. */
    @Override
    protected Defeat defeatOutcome() {
        return Defeat.FALL;
    }

    /**
     * Bringing him down unlocks his shape (ReMorphed), as Minus One's does: a player playing as him has his tail strike
     * and his breath with its second blast (entity.PlayerGodzilla).
     */
    @Override
    protected boolean creditsDefeat() {
        return true;
    }

    // ------------------------------------------------------------------ his underwater intimidation display

    /** The game time (low 32 bits) his display began, both sides counting from it: its sound and glow (-1: none). */
    private static final EntityDataAccessor<Integer> DATA_INTIM_START = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    /** The player it's for (entity id; -1: none). */
    private static final EntityDataAccessor<Integer> DATA_INTIM_TARGET = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    /** The game time it began fading out, broken off (-1: it isn't). */
    private static final EntityDataAccessor<Integer> DATA_INTIM_CANCEL = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    /** Which of his displays it is (one after another: a client tells a new one from the last by it). */
    private static final EntityDataAccessor<Integer> DATA_INTIM_SEQ = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    /** Whether the closing recording follows the first in it. */
    private static final EntityDataAccessor<Boolean> DATA_INTIM_ENDING = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.BOOLEAN);

    /** Broken off, it fades out over this long (ticks): the sound and his glow. */
    public static final int INTIMIDATION_FADE = 20;
    /** Done, he goes on watching the player a moment, then turns his head and body away and swims off (ticks). */
    public static final int TURN_AWAY_TICKS = 80;
    /** He keeps from this much nearer to this much further than the player than his preferred distance (30 to 60). */
    public static final double KEEP_NEAREST = 30.0;
    public static final double KEEP_FURTHEST = 60.0;

    @Nullable
    private UUID intimidationTarget;
    /** The player himself (dropped if he leaves; found again by his UUID if he's the same player back). */
    @Nullable
    private Player intimidationWho;
    private int intimidationTicks;
    private int intimidationCooldown;
    private int turnAwayTicks;
    @Nullable
    private Vec3 turnAwayFrom;
    /** How he moves now in his display: 0 circling, 1 closing in a little, 2 holding still, watching; and for how long. */
    private int intimidationMove;
    private int intimidationMoveTicks;
    private int circleSign = 1;
    /** For the game tests: treat him as under water (their pockets of ground have no sea deep enough to swim in). */
    @Nullable
    private Boolean submergedForTests;

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SCARS, 0);
        this.entityData.define(DATA_INTIM_START, -1);
        this.entityData.define(DATA_INTIM_TARGET, -1);
        this.entityData.define(DATA_INTIM_CANCEL, -1);
        this.entityData.define(DATA_INTIM_SEQ, 0);
        this.entityData.define(DATA_INTIM_ENDING, true);
        this.entityData.define(DATA_CHASE, 0);
        this.entityData.define(DATA_SCENE, new CompoundTag());
        this.entityData.define(DATA_CHASE_START, 0);
        this.entityData.define(DATA_CHASE_TICKS, 1);
        this.entityData.define(DATA_CHASE_SPEED, 0.0F);
        this.entityData.define(DATA_CHASE_YAW, 0.0F);
        this.entityData.define(DATA_CHASE_SURFACE, 0.0F);
        this.entityData.define(DATA_CHASE_AIM, 0.0F);
        this.entityData.define(DATA_CHASE_JAWS, 0.0F);
    }

    /** Whether his display is on (both sides; broken off and fading out too). */
    public boolean intimidationOn() {
        return this.entityData.get(DATA_INTIM_START) >= 0;
    }

    /** The game time (low 32 bits) his display began (-1: none). */
    public int intimidationStart() {
        return this.entityData.get(DATA_INTIM_START);
    }

    /** The game time it began fading out, broken off (-1: it isn't). */
    public int intimidationCancelled() {
        return this.entityData.get(DATA_INTIM_CANCEL);
    }

    /** Which display of his it is. */
    public int intimidationSequence() {
        return this.entityData.get(DATA_INTIM_SEQ);
    }

    /** Whether the closing recording follows. */
    public boolean intimidationEnding() {
        return this.entityData.get(DATA_INTIM_ENDING);
    }

    /** The player it's for (entity id), or -1. */
    public int intimidationTargetId() {
        return this.entityData.get(DATA_INTIM_TARGET);
    }

    @Override
    public boolean isIntimidating() {
        return intimidationOn() || this.turnAwayTicks > 0;
    }

    /** Ticks before he may start another display. */
    public int intimidationCooldown() {
        return this.intimidationCooldown;
    }

    /** For the game tests. */
    public void setIntimidationCooldown(int ticks) {
        this.intimidationCooldown = ticks;
    }

    /** For the game tests: treat him as under water (true), not (false), or as he is (null). */
    public void setSubmergedForTests(@Nullable Boolean submerged) {
        this.submergedForTests = submerged;
    }

    /** For the game tests: how long into his display he is (ticks), and how long he'll still turn away for. */
    public int intimidationTicks() {
        return this.intimidationTicks;
    }

    public int turnAwayTicks() {
        return this.turnAwayTicks;
    }

    /** For the game tests: on into his display (ticks), as if it had been going that long. */
    public void setIntimidationTicksForTests(int ticks) {
        this.intimidationTicks = ticks;
    }

    /** For the game tests: a tick of his swimming in it (where he makes for, how fast), his AI off. */
    public void intimidationSwimForTests() {
        Player player = intimidationPlayer();
        if (intimidationOn() && player != null) {
            swimAbout(player);
        }
    }

    /**
     * The shallowest water he'll show himself to a diver in (blocks): he lies down and swims in it for that, where he'd
     * otherwise wade. (Minecraft's oceans are mostly 10 to 25 deep: standing in them, his plates, his eyes and their glow
     * were all up in the air, and a diver saw a pair of legs.)
     */
    private static final double DISPLAY_DEPTH = 8.0;

    private boolean showsHimself() {
        return displayDue() || isIntimidating();
    }

    @Override
    protected double swimStartDepth() {
        return showsHimself() ? DISPLAY_DEPTH : super.swimStartDepth();
    }

    @Override
    protected double swimStopDepth() {
        return showsHimself() ? DISPLAY_DEPTH * 0.5 : super.swimStopDepth();     // (on over a rise in the bed, not up on his feet)
    }

    /** Under water himself: swimming (his back awash, the rest of him under), or in water he could swim his display in. */
    public boolean submerged() {
        if (this.submergedForTests != null) {
            return this.submergedForTests;
        }
        // (the water's depth under him, not how far up him it comes: his feet, as wide as they are, rest on the bed's highest bumps)
        return isInWater() && (isSwimmingAtSurface() || isUnderWater() || waterDepth() >= DISPLAY_DEPTH);
    }

    /** Whatever he's after within this far of him (blocks, on the level) at the surface, he comes up for. */
    private static final double SURFACES_FOR = 60.0;
    /** Swimming under water with nothing in mind, his fins come up out of it this often, this long (ticks). */
    private static final int FINS_EVERY = 1800;
    private static final int FINS_OUT = 200;

    /**
     * He swims under the water only where it's deeper than he is tall (minusZeroDiveDepth); anywhere shallower he's at
     * the surface, his dorsal fins out of it, whoever would have him hide. Down there he comes up for something he's
     * after once he's near it, to breathe his breath, and with a mine gone off in his face.
     */
    @Override
    protected boolean swimsUnder(double depth) {
        if (this.wayHome.to() != null) {
            return keepsUnder();        // (gone back to the sea, he's to go under wherever he can swim at all)
        }
        if (isIntimidating()) {
            return true;        // (as low as the bed lets him, however shallow: his plates are for a diver to see, under the water)
        }
        int least = Config.MINUS_ZERO_DIVE_DEPTH.get();
        if (depth <= (least > 0 ? least : REAL_HEIGHT * bodyScale()) || isCharging() || isReared() || isStunned() || getJawTicks() > 0) {
            return false;
        }
        TakaoEntity warship = this.warship.engaged();
        if (warship != null) {
            // (a ship that's shelled him: out of sight of her guns till he's nearly at her)
            return WarshipFight.side(warship, this).subtract(position()).horizontalDistance() > SURFACES_FOR;
        }
        Entity after = getHuntedBoat() != null ? getHuntedBoat() : getTarget();
        if (after == null) {
            // (nothing in mind: now and then his dorsal fins break the surface for a while, and are gone again)
            return this.tickCount % FINS_EVERY < FINS_EVERY - FINS_OUT;
        }
        if (eyesUnderWater(after)) {
            return true;
        }
        return after.position().subtract(position()).horizontalDistance() > SURFACES_FOR;
    }

    /** Whether {@code entity}'s eyes are under water (all the way: not in a pocket of air, not at the surface). */
    public static boolean eyesUnderWater(Entity entity) {
        Vec3 eye = entity.getEyePosition();
        BlockPos at = BlockPos.containing(eye);
        FluidState fluid = entity.level().getFluidState(at);
        float height = fluid.getHeight(entity.level(), at);
        // (1: more water above. It's only the surface he can have his eyes at, not the top of every block on the way down)
        return fluid.is(FluidTags.WATER) && (height >= 1.0F || eye.y < at.getY() + height - 0.11);
    }

    /** Whether he's free to start his display: on, under water, nothing else on, not waiting after the last. */
    public boolean readyToIntimidate() {
        return readyButBusy() && !inScriptedAction();
    }

    /** Whether he'd start his display but for something he's in the middle of (a bite, a roar, a charge). */
    private boolean readyButBusy() {
        return Config.INTIMIDATION.get() && isActive() && !intimidationOn() && this.turnAwayTicks <= 0
                && this.intimidationCooldown <= 0 && submerged() && !isReared();
    }

    /** A diver he'd show himself to is in his sight, under water as he is (checked twice a second). */
    private boolean diverSeen;

    @Override
    protected boolean displayDue() {
        return this.diverSeen && !intimidationOn();
    }

    /**
     * Whether {@code player} would set it off: alive, playing (not a spectator), under water, eyes and all (not at the
     * surface, in shallows or a pocket of air, not on land or in a boat), within range, and (if the config says so) in
     * his sight.
     */
    public boolean wouldIntimidate(Player player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.level() != level()) {
            return false;
        }
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof Boat || vehicle instanceof ShinseiMaruEntity || vehicle instanceof ShinseiMaruPart) {
            return false;
        }
        if (!eyesUnderWater(player) || !inRange(player)) {
            return false;
        }
        return !Config.INTIMIDATION_LINE_OF_SIGHT.get() || seesUnderWater(player);
    }

    private boolean inRange(Player player) {
        double range = Config.INTIMIDATION_RANGE.get();
        return player.distanceToSqr(this) <= range * range;
    }

    /** In his sight: nothing solid between his eyes and the player's (water doesn't hide him). */
    private boolean seesUnderWater(Player player) {
        Vec3 from = getEyePosition();
        Vec3 to = player.getEyePosition();
        return level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /**
     * What keeps him from his display for {@code player} now (a key of GodzillaCommands' messages), or null: he's begun it
     * (/godzilla display: whatever's left of his wait after the last one doesn't count).
     */
    @Nullable
    public String displayNow(Player player) {
        if (!Config.INTIMIDATION.get()) {
            return "display_off";
        }
        if (intimidationOn()) {
            return "display_on";
        }
        if (!eyesUnderWater(player)) {
            return "display_player_dry";
        }
        if (!inRange(player)) {
            return "display_far";
        }
        if (!isInWater()) {
            return "display_dry";
        }
        if (isActive() && !submerged()) {
            return "display_shallow";
        }
        if (!wouldIntimidate(player)) {
            return "display_unseen";
        }
        this.intimidationCooldown = 0;
        this.turnAwayTicks = 0;
        if (isBreathCharging()) {
            cancelBreath();
        }
        if (!readyToIntimidate()) {
            return "display_busy";
        }
        startIntimidation(player);
        return null;
    }

    /** The nearest of {@code players} that would set it off, or null. */
    @Nullable
    public Player intimidationCandidate(Iterable<? extends Player> players) {
        Player best = null;
        double bestD = Double.MAX_VALUE;
        for (Player player : players) {
            double d = player.distanceToSqr(this);
            if (d < bestD && wouldIntimidate(player)) {
                best = player;
                bestD = d;
            }
        }
        return best;
    }

    /** Starts his display for {@code player}. */
    public void startIntimidation(Player player) {
        this.intimidationTarget = player.getUUID();
        this.intimidationWho = player;
        this.intimidationTicks = 0;
        this.intimidationMove = 0;
        this.intimidationMoveTicks = 140 + this.random.nextInt(80);
        this.circleSign = this.random.nextBoolean() ? 1 : -1;
        this.entityData.set(DATA_INTIM_TARGET, player.getId());
        this.entityData.set(DATA_INTIM_CANCEL, -1);
        this.entityData.set(DATA_INTIM_ENDING, Config.INTIMIDATION_ENDING.get());
        this.entityData.set(DATA_INTIM_SEQ, this.entityData.get(DATA_INTIM_SEQ) + 1);
        this.entityData.set(DATA_INTIM_START, (int) level().getGameTime());
        getNavigation().stop();
    }

    /** Breaks it off: the sound and his glow fade out over a second; then he's free, and waits the cooldown before another. */
    public void cancelIntimidation() {
        if (intimidationOn() && this.entityData.get(DATA_INTIM_CANCEL) < 0) {
            this.entityData.set(DATA_INTIM_CANCEL, (int) level().getGameTime());
        }
    }

    private void endIntimidation(boolean turnAway, @Nullable Player player) {
        this.entityData.set(DATA_INTIM_START, -1);
        this.entityData.set(DATA_INTIM_TARGET, -1);
        this.entityData.set(DATA_INTIM_CANCEL, -1);
        this.intimidationTarget = null;
        this.intimidationWho = null;
        this.intimidationTicks = 0;
        this.intimidationCooldown = Config.INTIMIDATION_COOLDOWN.get();
        this.turnAwayTicks = turnAway ? TURN_AWAY_TICKS : 0;
        this.turnAwayFrom = player != null ? player.position() : null;
    }

    @Nullable
    private Player intimidationPlayer() {
        if (this.intimidationTarget == null || !(level() instanceof ServerLevel level)) {
            return null;
        }
        Player who = this.intimidationWho;
        if (who != null && !who.isRemoved() && who.level() == level) {
            return who;
        }
        return level.getPlayerByUUID(this.intimidationTarget);
    }

    @Override
    public void tick() {
        super.tick();
        this.scene.place();
        if (level() instanceof ServerLevel level) {
            if (this.chaseCooldown > 0) {
                this.chaseCooldown--;
            }
            sceneTick(level);
            mend();
            intimidationTick(level);
            upAgain();
            if (this.quarry != null && this.chase == null && this.tickCount % 10 == 0) {
                afterHer(level);
            }
        } else {
            followChase();
        }
    }

    private void intimidationTick(ServerLevel level) {
        if (this.intimidationCooldown > 0) {
            this.intimidationCooldown--;
        }
        if (this.turnAwayTicks > 0) {
            this.turnAwayTicks--;
        }
        if (!intimidationOn()) {
            if (this.tickCount % 10 == 0) {
                // (a diver in his sight, under water as he is: his display comes before anything else; a breath he
                // hasn't fired yet is given up for it; whatever else he's in the middle of, he finishes first)
                this.diverSeen = !isNoAi() && readyButBusy() && intimidationCandidate(level.players()) != null
                        && this.random.nextDouble() < Config.INTIMIDATION_CHANCE.get() + 1.0E-9;
                if (this.diverSeen && isBreathCharging()) {
                    cancelBreath();
                }
            }
            if (this.tickCount % 10 == 0 && !isNoAi() && readyToIntimidate()) {
                Player player = intimidationCandidate(level.players());
                if (player != null) {
                    if (this.random.nextDouble() < Config.INTIMIDATION_CHANCE.get()) {
                        startIntimidation(player);
                    } else {
                        this.intimidationCooldown = 200;    // (not this time: another look in 10 s)
                    }
                }
            }
            return;
        }
        this.intimidationTicks++;
        Player player = intimidationPlayer();
        int cancelled = this.entityData.get(DATA_INTIM_CANCEL);
        if (cancelled >= 0) {
            if ((int) level.getGameTime() - cancelled >= INTIMIDATION_FADE) {
                endIntimidation(false, player);
            }
            return;
        }
        // the player up out of the water, gone, dead, out of range, a spectator; he out of the water, or at something else
        if (player == null || !player.isAlive() || player.isSpectator() || !eyesUnderWater(player) || !inRange(player)
                || !Config.INTIMIDATION.get() || !isActive() || !submerged() || inScriptedAction() || isReared()) {
            cancelIntimidation();
            return;
        }
        if (this.intimidationTicks >= IntimidationAudio.ticks(intimidationEnding())) {
            endIntimidation(true, player);
        }
    }

    /** Up again against King Ghidorah, down to half his health: what each blow takes comes back this long after it (ticks), to half at most. */
    public static final int MENDS_AFTER = 100;

    private record Wound(int mends, float health) {
    }

    // (not saved: loaded again, what's still to mend of the last 5 seconds doesn't)
    private final ArrayDeque<Wound> wounds = new ArrayDeque<>();

    /** From his getting up again till that King Ghidorah (or the G-Ghidorah he turns into) is dead or gone. */
    private boolean inRoundTwo() {
        return getHunted() != null || getTarget() instanceof KingGhidorahEntity king && winsAgainst(king);
    }

    private void mend() {
        if (!isActive()) {
            this.wounds.clear();
        }
        while (!this.wounds.isEmpty() && this.wounds.peek().mends() <= this.tickCount) {
            heal(Math.max(0.0F, Math.min(this.wounds.poll().health(), getMaxHealth() * 0.5F - getHealth())));
        }
    }

    /** Hurt by anyone (or anything thrown or fired), he breaks it off and fights as he always does. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isLyingInWait() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (!level().isClientSide && intimidationOn() && source.getEntity() != null) {
            cancelIntimidation();
        }
        if (!level().isClientSide && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (this.scene.on() || source.getEntity() instanceof KingGhidorahEntity && RivalSceneController.isDue(this)) {
                return false;       // (the scene has him; or it's about to)
            }
            KingGhidorahEntity king = RivalSceneController.finisher(this);
            float before = getHealth();
            boolean hit = super.hurt(source, amount);
            float lost = before - getHealth();
            if (lost > 0.0F && isActive() && getHealth() <= getMaxHealth() * 0.5F && inRoundTwo()) {
                this.wounds.add(new Wound(this.tickCount + MENDS_AFTER, lost));
            }
            if (hit && king != null && isActive() && getHealth() <= RivalSceneController.finishedAt(this)) {
                heldUpFor(king);
            }
            return hit;
        }
        return super.hurt(source, amount);
    }

    /**
     * Swimming in his display: slowly ({@link Config#INTIMIDATION_SWIM_SPEED} of his speed), keeping 30 to 60 blocks
     * off the player (never nearer than the config's minimum), now circling him, now closing in a little, now holding
     * still, his head turned on him throughout; then turning away.
     */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (intimidationOn() && this.entityData.get(DATA_INTIM_CANCEL) < 0) {
            Player player = intimidationPlayer();
            if (player != null) {
                swimAbout(player);
            }
        } else if (this.turnAwayTicks > 0 && this.turnAwayFrom != null) {
            // a moment more watching; then his head, then his body turned away, picking up speed as he goes
            int done = TURN_AWAY_TICKS - this.turnAwayTicks;
            Vec3 away = position().subtract(this.turnAwayFrom).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() > 1.0E-4 ? away.normalize() : Vec3.directionFromRotation(0.0F, getYRot());
            if (done < 25) {
                getLookControl().setLookAt(this.turnAwayFrom.x, this.turnAwayFrom.y, this.turnAwayFrom.z, 2.0F, 2.0F);
                getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
            } else {
                Vec3 to = position().add(away.scale(60.0));
                getLookControl().setLookAt(to.x, getEyeY(), to.z, 3.0F, 3.0F);
                double speed = Config.INTIMIDATION_SWIM_SPEED.get() + (1.0 - Config.INTIMIDATION_SWIM_SPEED.get()) * Math.min(1.0, (done - 25) / 50.0);
                getMoveControl().setWantedPosition(to.x, getY(), to.z, speed);
            }
        }
    }

    private void swimAbout(Player player) {
        double preferred = Config.INTIMIDATION_PREFERRED_DISTANCE.get();
        double nearest = Math.max(Config.INTIMIDATION_MIN_DISTANCE.get(), Math.min(KEEP_NEAREST, preferred));
        double furthest = Math.max(KEEP_FURTHEST, preferred);
        Vec3 flat = position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        double d = flat.length();
        Vec3 dir = d > 1.0E-3 ? flat.scale(1.0 / d) : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
        if (--this.intimidationMoveTicks <= 0) {
            // now circling, now closing in a little, now holding still: as long again, give or take
            int[] next = {0, 0, 1, 2};
            this.intimidationMove = next[this.random.nextInt(next.length)];
            this.intimidationMoveTicks = 120 + this.random.nextInt(100);
            if (this.random.nextInt(4) == 0) {
                this.circleSign = -this.circleSign;
            }
        }
        double speed = Config.INTIMIDATION_SWIM_SPEED.get();
        double minimum = Config.INTIMIDATION_MIN_DISTANCE.get();
        // (lying down to swim he's some 35 blocks long ahead of where he is: facing the player, his head would be on top of them)
        if (this.intimidationMove != 0 && mouthPosition().subtract(player.position()).horizontalDistance() < minimum) {
            this.intimidationMove = 0;
        }
        Vec3 want;
        if (d < minimum + 2.0) {
            want = player.position().add(dir.scale(preferred));      // too near: back off
        } else if (this.intimidationMove == 2 && d >= nearest && d <= furthest) {
            want = null;                                             // still, watching
        } else {
            double r = this.intimidationMove == 1 ? Math.max(nearest, d - 10.0) : preferred + (d - preferred) * 0.8;
            r = Mth.clamp(r, nearest, furthest);
            double turn = Math.toRadians(this.intimidationMove == 1 ? 6.0 : 16.0) * this.circleSign;
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            Vec3 around = new Vec3(dir.x * cos - dir.z * sin, 0.0, dir.x * sin + dir.z * cos);
            want = player.position().add(around.scale(r));
        }
        if (want == null) {
            getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
        } else {
            getMoveControl().setWantedPosition(want.x, getY(), want.z, speed);
        }
        getLookControl().setLookAt(player, 2.0F, 2.0F);
    }

    // ------------------------------------------------------------------ after an Emily (EmilyChaseController)

    /** What the chase has him at (EmilyChaseState, and {@link #CUT} if he broke off the last thing part way), since when, and for how long. */
    private static final EntityDataAccessor<Integer> DATA_CHASE = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHASE_START = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHASE_TICKS = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.INT);
    /** How fast he's going (blocks a tick), which way he's facing, the water's surface, how much lower he's biting, his jaws held open. */
    private static final EntityDataAccessor<Float> DATA_CHASE_SPEED = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CHASE_YAW = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CHASE_SURFACE = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CHASE_AIM = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CHASE_JAWS = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.FLOAT);
    private static final int CUT = 64;
    /** (Client) how long he takes to come out of the chase's last pose into his own (ticks). */
    private static final double CHASE_OUT_TICKS = 24.0;

    /** (Server) the chase he's in; and how long till he'll go after another. */
    @Nullable
    private EmilyChaseController chase;
    private int chaseCooldown;
    /** (Server) an Emily he swam after till there was land in his way: he's himself, and after her still. */
    @Nullable
    private EmilyEntity quarry;

    // (client) what he's drawn at, and how far into it he was drawn last tick and this
    private EmilyChaseState shown = EmilyChaseState.NORMAL;
    @Nullable
    private EmilyChasePose.Before shownBefore;
    private int shownTicks = 1;
    private double shownIn;
    private double shownInO;
    private double shownAim;
    private double shownAimO;
    @Nullable
    private Vec3 chaseServerPos;
    private boolean chaseMoved;
    @Nullable
    private ChaseView view;
    private float viewAt = Float.NaN;
    private double chaseOverAt = -1.0E6;
    private double chaseBegunAt = -1.0E6;

    /** (Client) him as he's drawn at one moment of a chase: his pose, where his model's origin is, which way he faces. */
    public record ChaseView(EmilyChaseState state, double in, int ticks, EmilyChasePose.Pose pose, Vec3 origin, float yaw, double surface, double speed) {
        /** A place on him (EmilyChasePose), in the world. */
        public Vec3 at(String point) {
            return EmilyChasePose.world(this.origin, this.yaw, this.pose.at(point, SCALE));
        }

        /** How far through what he's at he is, 0 to 1. */
        public double part() {
            return Mth.clamp(this.in / Math.max(1, this.ticks), 0.0, 1.0);
        }
    }

    public EmilyChaseState chaseState() {
        return EmilyChaseState.of(this.entityData.get(DATA_CHASE) & (CUT - 1));
    }

    /** (Or a scene with King Ghidorah has him: either way none of what he does is his own.) */
    @Override
    public boolean inChase() {
        return chaseState().engaged() || this.scene != null && this.scene.on();
    }

    @Override
    protected boolean chasePosed() {
        return this.scene != null && this.scene.on() ? this.scene.much(0.0F) >= 1.0 : inChase() && chaseIn(0.0F) >= 1.0;
    }

    // ------------------------------------------------------------------ his scenes with King Ghidorah (RivalSceneController)

    private static final EntityDataAccessor<CompoundTag> DATA_SCENE = SynchedEntityData.defineId(GodzillaMinusZeroEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private final RivalPart scene = new RivalPart(this);
    private boolean heldForScene;
    /** Saved after the last of King Ghidorah's beams, before he was down: he's down. */
    private boolean sceneBeaten;

    /** His part in the scene he's in with King Ghidorah, or was last. */
    public RivalPart scene() {
        return this.scene;
    }

    void setScene(@Nullable RivalScene scene) {
        this.entityData.set(DATA_SCENE, scene == null ? new CompoundTag() : scene.save());
        refreshDimensions();
    }

    void holdForScene(boolean held) {
        this.heldForScene = held;
    }

    @Override
    protected boolean heldForScene() {
        return this.heldForScene;
    }

    /** (Server) one's been broken off, or came to nothing: no other for a minute, the two of them doing as they'd do without till then. */
    private long sceneOffTill;

    void putOffScenes() {
        this.sceneOffTill = level().getGameTime() + 60 * 20;
    }

    boolean sceneOff() {
        return level().getGameTime() < this.sceneOffTill;
    }

    private void sceneTick(ServerLevel level) {
        if (this.sceneBeaten) {
            this.sceneBeaten = false;
            fellTo(null);
            return;
        }
        RivalScene scene = this.scene.scene();
        if (scene == null) {
            if (this.tickCount % 10 == 0) {
                RivalSceneController.lookOut(level, this);
                KingGhidorahEntity king = getHealth() <= RivalSceneController.finishedAt(this) ? RivalSceneController.finisher(this) : null;
                if (king != null) {
                    RivalSceneController.due(this, king);
                }
            }
            return;
        }
        double n = scene.n(level);
        boolean first = scene.kind() == RivalSceneScript.Kind.FIRST_CONTACT;
        // (what his breath's done to him, there by the time the smoke's off him; and by the end of the round, all he's been through)
        double burnt = first ? TakaoBattle.ramp(n, RivalSceneScript.SPENT, RivalSceneScript.DESCENT) : TakaoBattle.ramp(n, 0.0, 40.0);
        burnByBreath((int) (burnt * (scene.script().length - n + FULL_BURN_HOLD + FULL_BURN_HEAL)));
        if (!first && Config.ROUND_ONE_DESTRUCTION.get() && this.tickCount % 4 == 0 && scene.n(level) < RivalSceneScript.HOLD) {
            smashInScene(level);
        }
    }

    /**
     * King Ghidorah's to finish him off himself (KingGhidorahRoundOneFinisher): nothing before that takes him any lower than where
     * it begins.
     */
    private boolean heldUpFor(@Nullable KingGhidorahEntity king) {
        if (king == null) {
            return false;
        }
        setHealth(RivalSceneController.finishedAt(this));
        RivalSceneController.due(this, king);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && heldUpFor(RivalSceneController.finisher(this))) {
            return;
        }
        super.die(source);
    }

    @Override
    public boolean isLyingInWait() {
        return chaseState().hidden();
    }

    /** How fast he's going in it, blocks a second. */
    public double chaseSpeed() {
        return this.entityData.get(DATA_CHASE_SPEED) * 20.0;
    }

    @Nullable
    public EmilyChaseController chase() {
        return this.chase;
    }

    void setChase(@Nullable EmilyChaseController chase) {
        this.chase = chase;
        if (chase != null) {
            this.quarry = null;
        }
    }

    /** The Emily he swam after till there was land in his way, and goes after still; null: none. */
    @Nullable
    public EmilyEntity quarry() {
        return this.quarry;
    }

    /** Land in his way: he's himself again, and after her still, over it; and in the sea beyond it, swimming flat out again. */
    public void stillAfter(EmilyEntity plane) {
        this.quarry = plane;
        if (level() instanceof ServerLevel level) {
            afterHer(level);
        }
    }

    /**
     * Every half second while he is: her crew his target (within CHASE_RANGE; further off he just heads for her:
     * AfterHerGoal), the world about him kept loaded so that he does get there; and back to the chase's own way of swimming
     * once he's in deep water with more of it before him. Till there's nobody aboard her, he's brought down, or King
     * Ghidorah's about: then he's forgotten her.
     */
    private void afterHer(ServerLevel level) {
        EmilyEntity plane = this.quarry;
        if (plane == null) {
            return;
        }
        if (!isAlive() || !isActive() || isNoAi() || plane.isRemoved() || plane.level() != level || !plane.isCrewed()
                || Rivals.foes(this, getTarget()) || Rivals.nearest(level, this) != null) {
            this.quarry = null;
            return;
        }
        EmilyChaseController.keep(level, position(), plane.position());
        if (distanceToSqr(plane) < CHASE_RANGE * CHASE_RANGE) {
            for (Entity rider : plane.getPassengers()) {
                if (rider instanceof LivingEntity crew && isValidTarget(crew)) {
                    if (getTarget() == null || getTarget().getVehicle() != plane) {
                        setTarget(crew);
                    }
                    break;
                }
            }
        }
        if (plane.isAirborne() && plane.chase() == null && isInWater() && fitToChase()) {
            EmilyChaseController.follow(level, this, plane);
        }
    }

    /** (After an Emily, with her anywhere near: nobody but her crew, and King Ghidorah.) */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        EmilyEntity plane = this.quarry;
        if (target != null && plane != null && !plane.isRemoved() && target.getVehicle() != plane && !Rivals.foes(this, target)
                && distanceToSqr(plane) < CHASE_RANGE * CHASE_RANGE) {
            return;
        }
        super.setTarget(target);
    }

    /** (Her crew, whatever sort of mood he's in.) */
    @Override
    public boolean isValidTarget(LivingEntity entity) {
        if (this.quarry != null && entity.getVehicle() == this.quarry && entity instanceof Player player && !Peace.spares(player)) {
            return true;
        }
        return super.isValidTarget(entity);
    }

    /** (While she flies he goes after her, as he does after a Shinden: he doesn't stop to breathe at her.) */
    @Override
    protected boolean holdsBreathAt(@Nullable LivingEntity target) {
        return super.holdsBreathAt(target) || target != null && this.quarry != null && target.getVehicle() == this.quarry && this.quarry.isAirborne();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new AfterHerGoal(this));
    }

    /** After an Emily with nobody aboard he can have for a target (too far off, or in creative mode): straight towards her. */
    private static class AfterHerGoal extends Goal {
        private final GodzillaMinusZeroEntity zero;

        AfterHerGoal(GodzillaMinusZeroEntity zero) {
            this.zero = zero;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.zero.quarry != null && this.zero.getTarget() == null && this.zero.isActive() && !this.zero.isIntimidating();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            EmilyEntity plane = this.zero.quarry;
            if (plane != null) {
                this.zero.getLookControl().setLookAt(plane, 10.0F, 10.0F);
                this.zero.getMoveControl().setWantedPosition(plane.getX(), plane.getY(), plane.getZ(), 1.0);
            }
        }
    }

    /** Whether he'd go after an Emily now: nothing else on, and not lately been after one. */
    public boolean canChase() {
        return this.chase == null && this.chaseCooldown <= 0 && fitToChase();
    }

    /** Whether he's free to: up and about, in the middle of nothing, no rival of his to fight. */
    boolean fitToChase() {
        return isActive() && isAlive() && !isNoAi() && !inScriptedAction() && !intimidationOn() && !Rivals.foes(this, getTarget());
    }

    /** For the game tests and the developers' command: ready for another at once. */
    public void forgetChase() {
        this.chaseCooldown = 0;
    }

    /** Whatever he was at, over: the chase has him from here. */
    void readyForChase() {
        dropEverything();
        if (intimidationOn()) {
            endIntimidation(false, null);
        }
        this.turnAwayTicks = 0;
        this.noPhysics = true;
        setDeltaMovement(Vec3.ZERO);
    }

    /** What he's at now, {@code in} of {@code ticks} ticks into it, out of {@code before}. */
    void showChase(EmilyChaseState state, int in, int ticks, @Nullable EmilyChasePose.Before before, double jaws) {
        int packed = state.ordinal() | (before != null && before.cut() ? CUT : 0);
        int start = (int) level().getGameTime() - in;
        if (packed != this.entityData.get(DATA_CHASE) || Math.abs(start - this.entityData.get(DATA_CHASE_START)) > 1) {
            this.entityData.set(DATA_CHASE_START, start);
            this.entityData.set(DATA_CHASE_TICKS, ticks);
            this.entityData.set(DATA_CHASE, packed);
            // (nothing to give him away till his fins are out of the water)
            showBossBar(state.ordinal() >= EmilyChaseState.DORSAL_REVEAL.ordinal());
        }
        this.entityData.set(DATA_CHASE_JAWS, (float) jaws);
    }

    /** He's at {@code at}, facing {@code yaw}: moved there by the chase, not by himself. */
    void placeInChase(Vec3 at, float yaw, double speed, double surface, double aim) {
        setPos(at.x, at.y, at.z);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        setXRot(0.0F);
        setDeltaMovement(Vec3.directionFromRotation(0.0F, yaw).scale(speed));
        resetFallDistance();
        this.hasImpulse = true;     // (its clients told every tick)
        this.entityData.set(DATA_CHASE_SPEED, (float) speed);
        this.entityData.set(DATA_CHASE_YAW, yaw);
        this.entityData.set(DATA_CHASE_SURFACE, (float) surface);
        this.entityData.set(DATA_CHASE_AIM, (float) aim);
    }

    /** It lets him go: seen, solid and his own master again; not after another for {@code cooldown} ticks. */
    void endChase(int cooldown) {
        this.chase = null;
        this.chaseCooldown = Math.max(this.chaseCooldown, cooldown);
        if (!chaseState().engaged()) {
            return;
        }
        this.noPhysics = false;
        this.entityData.set(DATA_CHASE, EmilyChaseState.NORMAL.ordinal());
        this.entityData.set(DATA_CHASE_SPEED, 0.0F);
        this.entityData.set(DATA_CHASE_JAWS, 0.0F);
        setDeltaMovement(getDeltaMovement().scale(0.4));
        if (isActive() && level() instanceof ServerLevel level) {
            showBossBar(true);
            swimAgain(level);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_CHASE.equals(accessor)) {
            refreshDimensions();
        } else if (DATA_SCENE.equals(accessor) && this.scene != null) {
            this.scene.take(this.entityData.get(DATA_SCENE));
            if (level().isClientSide && this.scene.on()) {
                if (actionController() != null) {
                    actionController().cut();
                }
            } else {
                this.lerpSteps = 0;
            }
        }
    }

    /** (As long as he swims flat, as when he swims anyway; up out of the water, he's as tall as he stands.) */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EmilyChaseState state = chaseState();
        return state.engaged() && state != EmilyChaseState.SURFACE_BREACH ? SWIM_SIZE.scale((float) bodyScale()) : super.getDimensions(pose);
    }

    @Override
    public void travel(Vec3 input) {
        if (inChase()) {
            calculateEntityAnimation(false);
            return;
        }
        super.travel(input);
    }

    @Override
    protected void pushEntities() {
        if (!inChase()) {
            super.pushEntities();
        }
    }

    @Override
    protected void doWaterSplashEffect() {
        if (!inChase()) {
            super.doWaterSplashEffect();
        }
    }

    @Override
    public boolean isPickable() {
        return !isLyingInWait() && super.isPickable();
    }

    @Override
    protected boolean snarlsAtMines() {
        return false;       // (he rears up out of the water and roars)
    }

    @Override
    public void hitByNavalMine(DamageSource source) {
        if (!inChase()) {
            super.hitByNavalMine(source);       // (after her, he doesn't stop for one: it hurts him, that's all)
        }
    }

    @Override
    public boolean inScriptedAction() {
        return inChase() || super.inScriptedAction();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return !isLyingInWait() && super.shouldRenderAtSqrDistance(distance);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (this.scene.on()) {
            this.lerpSteps = 0;         // (every client has him where the scene does by its own clock)
        } else if (inChase()) {
            this.lerpSteps = 0;
            this.chaseServerPos = new Vec3(x, y, z);
            this.chaseMoved = true;
        } else {
            super.lerpTo(x, y, z, yRot, xRot, steps, teleport);
        }
    }

    /** (Client) carried on at the chase's own speed between the server's updates, and eased to where it has him. */
    private void followChase() {
        EmilyChaseState now = chaseState();
        double age = level().getGameTime() - this.entityData.get(DATA_CHASE_START);
        if (now != this.shown) {
            boolean fresh = !this.shown.engaged() || this.shown.hidden();
            if (now.engaged()) {
                if (!this.shown.engaged() && !now.hidden()) {
                    this.chaseBegunAt = this.tickCount;
                }
                boolean cut = (this.entityData.get(DATA_CHASE) & CUT) != 0;
                this.shownBefore = !this.shown.engaged() ? null
                        : new EmilyChasePose.Before(this.shown, cut ? this.shownIn + 1.0 : this.shownTicks, this.shownTicks, cut);
                double in = Mth.clamp(age, 0.0, 1.0E6);
                // (as near where it should be as goes unseen: a moment behind, or straight there for whoever's only just come)
                this.shownIn = !this.shown.engaged() ? in : Mth.clamp(in, 0.0, 2.0);
                this.shownInO = this.shownIn - 1.0;
                this.shownTicks = Math.max(1, this.entityData.get(DATA_CHASE_TICKS));
            } else if (this.shown.engaged()) {
                this.chaseOverAt = this.tickCount;
                this.lerpSteps = 0;
            }
            if (fresh) {
                this.chaseServerPos = null;
                this.shownAim = this.shownAimO = this.entityData.get(DATA_CHASE_AIM);
            }
            this.shown = now;
        } else if (now.engaged()) {
            this.shownInO = this.shownIn;
            double behind = age - (this.shownIn + 1.0);
            this.shownIn += 1.0 + (Math.abs(behind) > 10.0 ? behind : Mth.clamp(behind * 0.1, -0.3, 0.3));
        }
        this.viewAt = Float.NaN;
        if (!now.engaged()) {
            return;
        }
        this.lerpSteps = 0;
        this.shownAimO = this.shownAim;
        this.shownAim += (this.entityData.get(DATA_CHASE_AIM) - this.shownAim) * 0.5;
        float yaw = this.entityData.get(DATA_CHASE_YAW);
        float turn = Mth.wrapDegrees(yaw - getYRot());
        yaw = getYRot() + (Math.abs(turn) > 45.0F || now.hidden() ? turn : turn * 0.5F);
        setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        Vec3 v = Vec3.directionFromRotation(0.0F, yaw).scale(this.entityData.get(DATA_CHASE_SPEED));
        if (this.chaseServerPos == null) {
            this.chaseServerPos = getPositionCodec().decode(0L, 0L, 0L);        // (where the server last had him)
        } else {
            if (!this.chaseMoved) {
                this.chaseServerPos = this.chaseServerPos.add(v);
            }
            this.chaseMoved = false;
            Vec3 on = position().add(v);
            Vec3 off = this.chaseServerPos.subtract(on);
            double tick = v.length();
            double ease = 0.1 + 0.2 * Mth.clamp((off.length() - 1.25 * tick) / (1.0 + tick), 0.0, 1.0);
            Vec3 to = now.hidden() || off.horizontalDistanceSqr() > 256.0 ? this.chaseServerPos : on.add(off.x * ease, off.y, off.z * ease);
            setPos(to.x, to.y, to.z);
        }
        setDeltaMovement(v);
    }

    /** (Client) drawn this frame (client.render.EmilyUnbuilt). */
    public boolean drawn;

    /** (Client) him as the chase has him {@code partialTick} through this tick; null: it hasn't. */
    @Nullable
    public ChaseView chaseView(float partialTick) {
        if (!this.shown.engaged() || !level().isClientSide) {
            return null;
        }
        if (this.view == null || this.viewAt != partialTick) {
            double in = Mth.lerp(partialTick, this.shownInO, this.shownIn);
            EmilyChasePose.Pose pose = EmilyChasePose.get().posed(this.shown, in, this.shownTicks, this.shownBefore);
            float jaws = this.entityData.get(DATA_CHASE_JAWS);
            if (jaws > 0.0F) {
                pose.jawsHeld(jaws);
            }
            double surface = this.entityData.get(DATA_CHASE_SURFACE);
            Vec3 origin = new Vec3(Mth.lerp(partialTick, this.xo, getX()), surface + pose.rise + Mth.lerp(partialTick, this.shownAimO, this.shownAim),
                    Mth.lerp(partialTick, this.zo, getZ()));
            this.view = new ChaseView(this.shown, in, this.shownTicks, pose, origin, Mth.rotLerp(partialTick, this.yBodyRotO, this.yBodyRot), surface,
                    this.entityData.get(DATA_CHASE_SPEED));
            this.viewAt = partialTick;
        }
        return this.view;
    }

    /** (Client) how he was last drawn in it. */
    @Nullable
    public ChaseView lastChaseView() {
        return this.view;
    }

    /** (Client) how much of the chase's last pose is left in him, once it's let him go: 1 at first, 0 when he's all his own. */
    public double chaseLeft(float partialTick) {
        double since = this.tickCount + partialTick - this.chaseOverAt;
        if (this.shown.engaged() || this.view == null || this.view.state().hidden() || since < 0.0 || since >= CHASE_OUT_TICKS) {
            return 0.0;
        }
        double k = 1.0 - since / CHASE_OUT_TICKS;
        return k * k * (3.0 - 2.0 * k);
    }

    /** (Client) how far out of his own way of going the chase has him by now: 0 as it takes him, 1 when it has all of him. */
    public double chaseIn(float partialTick) {
        double k = Mth.clamp((this.tickCount + partialTick - this.chaseBegunAt) / CHASE_OUT_TICKS, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** (Client) how far above where he really is he's drawn: down in shallower water than he's tall, his model's lower than he can be. */
    public double chaseLift(float partialTick) {
        double y = Mth.lerp(partialTick, this.yo, getY());
        ChaseView now = chaseView(partialTick);
        if (now != null) {
            return now.origin().y - y;
        }
        double left = chaseLeft(partialTick);
        return left <= 0.0 ? 0.0 : (this.view.origin().y - y) * left;
    }

    /** (Client) lit as the water's surface is once his back's out of it, not as it's dark down where his feet are. */
    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        Vec3 at = super.getLightProbePosition(partialTick);
        ChaseView now = chaseView(partialTick);
        if (now == null) {
            return at;
        }
        double out = switch (now.state()) {
            case AMBUSH_WAITING -> 0.0;
            case UNDERWATER_APPROACH -> 0.0;
            case DORSAL_REVEAL -> now.part();
            case SUBMERGE -> 1.0 - now.part();
            default -> 1.0;
        };
        return new Vec3(now.origin().x, Mth.lerp(out, now.surface() - 7.0, now.surface() + 1.5), now.origin().z);
    }

    /**
     * His clips for it, on a controller of their own over all his others (and out of the way when there's no chase):
     * each at the pace the chase has it go at. What he's drawn as is then set joint by joint from the same clips
     * (client.render.GodzillaMinusZeroModel), so that it's exactly what the server has him as.
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        controllers.add(new AnimationController<GodzillaMinusZeroEntity>(this, "emily_chase", 0, state -> {
            // (taken up in the middle of his own swimming, he's eased out of that first: chaseIn)
            RawAnimation clip = chaseIn(0.0F) < 1.0 ? null : CHASE_CLIPS.get(chaseState());
            return clip == null ? PlayState.STOP : state.setAndContinue(clip);
        }).setAnimationSpeedHandler(g -> {
            EmilyChaseState state = g.chaseState();
            return !state.engaged() || state.loops() ? 1.0
                    : EmilyChasePose.get().length(state) * 20.0 / Math.max(1, g.entityData.get(DATA_CHASE_TICKS));
        }));
    }

    private static final Map<EmilyChaseState, RawAnimation> CHASE_CLIPS = new EnumMap<>(EmilyChaseState.class);

    static {
        for (EmilyChaseState state : EmilyChaseState.values()) {
            if (state.engaged()) {
                String clip = "animation.gojira.emily_" + state.clip();
                CHASE_CLIPS.put(state, state.loops() ? RawAnimation.begin().thenLoop(clip)
                        : RawAnimation.begin().thenPlayAndHold(clip));
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("IntimidationCooldown", Math.max(this.intimidationCooldown,
                intimidationOn() ? Config.INTIMIDATION_COOLDOWN.get() : 0));     // (a display isn't picked up again: its wait is)
        tag.putInt("Scars", scars());
        RivalScene scene = this.scene.scene();
        tag.putBoolean("RoundOneLost", scene != null && scene.kind() == RivalSceneScript.Kind.ROUND_ONE && scene.n(level()) >= RivalSceneScript.SECOND_BEAM);
        tag.putBoolean("Mauled", this.mauledThisTime);
        tag.putInt("EmilyChaseCooldown", this.chaseCooldown);        // (a chase isn't picked up again: he's himself when he's back)
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.intimidationCooldown = tag.getInt("IntimidationCooldown");
        setScars(tag.getInt("Scars"));
        this.sceneBeaten = tag.getBoolean("RoundOneLost");
        this.mauledThisTime = tag.getBoolean("Mauled");
        this.chaseCooldown = tag.getInt("EmilyChaseCooldown");
    }
}
