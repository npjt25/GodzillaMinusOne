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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

import javax.annotation.Nullable;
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
        roarWith(ROARS[i], i == 1 ? ModSounds.GODZILLA_ROAR2.get() : ModSounds.GODZILLA_ROAR.get(), ROAR_SOUND_AT[i]);
        return ROAR_LENGTHS[i];
    }

    @Override
    protected int roarNumber(int i) {
        this.lastRoar = i;
        roarWith(ROARS[i], i == 1 ? ModSounds.GODZILLA_ROAR2.get() : ModSounds.GODZILLA_ROAR.get(), ROAR_SOUND_AT[i]);
        return ROAR_LENGTHS[i];
    }

    /** For the in-game checks and the commands: the roar he let out last (0-2), -1 none yet. */
    public int lastRoar() {
        return this.lastRoar;
    }

    /** His charge from the add-on has his recovery in it, his jaws wide: his roar as his beam dies out is its sound alone. */
    @Override
    protected void roarAfterBreath() {
        if (legacyStyle(STYLE_LEGACY_CHARGE)) {
            super.roarAfterBreath();
            return;
        }
        roarWith(null, ModSounds.GODZILLA_ROAR.get(), 0);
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
     * Under water himself: swimming (his back awash, the rest of him under), his eyes under, or wading the sea floor with
     * the water up to a quarter of his height or more (his head above it: in most seas he's too tall for it to close
     * over him, and he'd never get to show himself to a diver there).
     */
    public boolean submerged() {
        if (this.submergedForTests != null) {
            return this.submergedForTests;
        }
        if (!isInWater()) {
            return false;
        }
        if (isSwimmingAtSurface() || isUnderWater()) {
            return true;
        }
        BlockPos waist = BlockPos.containing(getX(), getY() + getBbHeight() * 0.25, getZ());
        return level().getFluidState(waist).is(FluidTags.WATER);
    }

    /** Whatever he's after within this far of him (blocks, on the level) at the surface, he comes up for. */
    private static final double SURFACES_FOR = 60.0;

    /**
     * He swims under the water only where it's deeper than he is tall (minusZeroDiveDepth); anywhere shallower he's at
     * the surface, his dorsal fins out of it, whoever would have him hide. Down there he comes up for something he's
     * after once he's near it, to breathe his breath, and with a mine gone off in his face.
     */
    @Override
    protected boolean swimsUnder(double depth) {
        int least = Config.MINUS_ZERO_DIVE_DEPTH.get();
        if (depth <= (least > 0 ? least : REAL_HEIGHT * bodyScale()) || isCharging() || isReared() || isStunned() || getJawTicks() > 0) {
            return false;
        }
        if (isIntimidating()) {
            return true;
        }
        Entity after = getHuntedBoat() != null ? getHuntedBoat() : getTarget();
        if (after == null || eyesUnderWater(after)) {
            return true;
        }
        return after.position().subtract(position()).horizontalDistance() > SURFACES_FOR;
    }

    /** Whether {@code entity}'s eyes are under water (all the way: not in a pocket of air, not at the surface). */
    public static boolean eyesUnderWater(Entity entity) {
        Vec3 eye = entity.getEyePosition();
        BlockPos at = BlockPos.containing(eye);
        FluidState fluid = entity.level().getFluidState(at);
        return fluid.is(FluidTags.WATER) && eye.y < at.getY() + fluid.getHeight(entity.level(), at) - 0.11;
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
        if (level() instanceof ServerLevel level) {
            intimidationTick(level);
            upAgain();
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

    /** Hurt by anyone (or anything thrown or fired), he breaks it off and fights as he always does. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && intimidationOn() && source.getEntity() != null) {
            cancelIntimidation();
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

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("IntimidationCooldown", Math.max(this.intimidationCooldown,
                intimidationOn() ? Config.INTIMIDATION_COOLDOWN.get() : 0));     // (a display isn't picked up again: its wait is)
        tag.putInt("Scars", scars());
        tag.putBoolean("Mauled", this.mauledThisTime);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.intimidationCooldown = tag.getInt("IntimidationCooldown");
        setScars(tag.getInt("Scars"));
        this.mauledThisTime = tag.getBoolean("Mauled");
    }
}
