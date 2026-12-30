package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.core.animation.RawAnimation;

/**
 * G-Ghidorah (0.2.0): King Ghidorah mutated by Godzilla Minus Zero's atomic energy (tools/make_g_ghidorah.py: his
 * skeleton, Minus Zero's dark armoured skin, Godzilla-like faces and crystalline dorsal plates). He's King Ghidorah in
 * all else (every attack, his flight, his AI and his controls are King Ghidorah's), and has his own:
 * <ul>
 * <li>His triple atomic breath: a charge ({@link #ACTION_G_CHARGE}, gGhidorahAtomicChargeDurationTicks) as his plates
 * light up from his shoulders back, then three atomic beams, one from each mouth ({@link #ACTION_G_FIRE}): unstable,
 * each head's recoil throwing its beam about its target within the config's deviations (the middle head least), the
 * same on every client (where each beam ends is the server's, synced); everything along each beam is burnt, the ground
 * it runs along trenched (BreathTrench), and where each ends when they stop, an atomic blast
 * (gGhidorahAtomicBlastRadiusMultiplier of Godzilla Minus One's). Then his recovery ({@link #ACTION_G_RECOVER}).
 * Straight after his transformation he charges it at once (gGhidorahImmediateAtomicBreath); a Godzilla he fights starts
 * charging his own at the same moment (gGhidorahSynchronizedGodzillaBreath).</li>
 * <li>His clash with Godzilla Minus Zero ({@link #answerBreath}): both charge at once, Minus Zero breathing in and firing
 * first. G-Ghidorah breathes in after him, his jaws a little open and blue light gathering in them, and fires an
 * instant before Minus Zero's beam lands on him: too late. It begins as his transformation ends: King Ghidorah has
 * flown 60 blocks back from Minus Zero to turn into him, and Minus Zero has waited there for him.</li>
 * <li>His death ({@link #ACTION_G_DEATH}, gGhidorahCinematicDeath): struck by Godzilla Minus Zero's atomic breath, he's
 * driven back by it on his feet, his own three beams torn up into the sky, the ground ripped open behind him: at
 * gGhidorahPushBackSpeed (10 blocks a second) by Minus Zero's first beam, at gGhidorahSecondPushBackSpeed (30) by his
 * second, cracks of atomic light spreading through him (the renderer's), until he blows apart with it: an atomic
 * blast, his loot dropped once, nothing left of him. Any other death is King Ghidorah's.</li>
 * </ul>
 * He never transforms again, nor is he finished off by Minus Zero's finishing beam as King Ghidorah is.
 */
public class GGhidorahEntity extends KingGhidorahEntity {
    public static final int ACTION_G_CHARGE = 17;
    public static final int ACTION_G_FIRE = 18;
    public static final int ACTION_G_RECOVER = 19;
    public static final int ACTION_G_DEATH = 20;
    /** ...and a bite at something small on the ground in front of him: + the head, as King Ghidorah's ACTION_BITE. */
    public static final int ACTION_G_BITE = 33;
    /** How fast he walks and flies, of King Ghidorah's (the config's multipliers on top): heavier than he was. */
    private static final double WALKS = 0.90;
    private static final double FLIES = 0.95;
    /** How fast his bites, stomps and whips come, and how slowly he's himself again after them, of King Ghidorah's. */
    private static final double STRIKES = 1.05;
    private static final double RECOVERS = 1.10;
    /** How far round his jaws' middle a bite of his gets (blocks). */
    public static final double JAWS_REACH = 4.5;
    /** How far his tails reach (blocks): what's built is swept away out to there. */
    private static final double TAILS_REACH = 48.0;
    /** From the end of his neck to his mouth (blocks). */
    private static final double SNOUT = 19.6 * UNIT;
    /** How far off he fires his beams at what he's after (blocks: they reach {@link BeamPath#REACH}). */
    public static final double BEAM_RANGE = 240.0;
    /** How wide each beam burns (blocks round its line, times gGhidorahAtomicBeamWidth). */
    public static final double BEAM_RADIUS = 3.0;

    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_charge");
    /** ...answering Minus Zero's from the start of it (15 s): his plates punched up, then braced, then the long breath in. */
    private static final RawAnimation CLASH_CHARGE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_clash_charge");
    private static final int CLASH_CLIP_FROM = 280;
    private static final RawAnimation FIRE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_fire");
    private static final RawAnimation FIRE_UNSTABLE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_fire_unstable");
    private static final RawAnimation RECOVER = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_recovery");
    private static final RawAnimation[] LOW_BITES = {RawAnimation.begin().thenPlay("animation.g_ghidorah.bite_low_c"),
            RawAnimation.begin().thenPlay("animation.g_ghidorah.bite_low_r"), RawAnimation.begin().thenPlay("animation.g_ghidorah.bite_low_l")};
    private static final RawAnimation WHIP = RawAnimation.begin().thenPlay("animation.g_ghidorah.tail_whip");
    /** The seconds of those of his own clips (his configured times are stretched over them). */
    private static final double CHARGE_CLIP = 8.0;
    private static final double CLASH_CLIP = 15.1;
    private static final double FIRE_CLIP = 5.0;
    private static final double RECOVER_CLIP = 4.0;
    private static final double DEATH_CLIP_FIRST = 6.0;
    private static final double DEATH_CLIP_SECOND = 2.0;
    private static final RawAnimation DEATH_CLIP = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_death");

    /** Where each head's beam ends now (world), by Head ordinal: the server's, so it's the same everywhere. */
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Vector3f>[] DATA_ENDS = new EntityDataAccessor[] {
            SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.VECTOR3)};
    /** His charge's, his beams', his recovery's and his death's lengths (ticks: the server's config, for the clients). */
    private static final EntityDataAccessor<Integer> DATA_CHARGE_LEN = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FIRE_LEN = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RECOVER_LEN = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DEATH_LEN = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.INT);
    /** Whether his beams are unstable (the recoil's), for the clients' animations. */
    private static final EntityDataAccessor<Boolean> DATA_UNSTABLE = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.BOOLEAN);

    /** Whether the breath he's charging answers Minus Zero's (their clash). */
    private static final EntityDataAccessor<Boolean> DATA_CLASH = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.BOOLEAN);
    /** Whether, dying, his three beams are out (torn up into the sky). */
    private static final EntityDataAccessor<Boolean> DATA_SKYWARD = SynchedEntityData.defineId(GGhidorahEntity.class, EntityDataSerializers.BOOLEAN);

    /** In their clash, how long before Minus Zero's beam lands he fires (ticks): an instant. */
    private static final int FIRES_BEFORE = 2;
    /** ...how long he breathes in for before that: from a second and a half after Minus Zero starts to. */
    public static final int INHALE_TICKS = GodzillaEntity.INHALE_TICKS - 30 - FIRES_BEFORE;
    /** Dying: how long Minus Zero's second beam drives him back before he blows apart (his second blast's moment). */
    public static final int SECOND_PUSH_TICKS = GodzillaEntity.SECOND_BLAST_TICK - GodzillaEntity.SURGE_TICK;

    private int breathCooldown = 40;
    /** Dying: the way he's driven back, and from which tick of it Minus Zero's second beam does it. */
    @Nullable
    private Vec3 pushedAlong;
    private int secondPushAt;
    /** Dying: how far he's been driven since the ground was last ripped up under him, and altogether. */
    private double sinceRipped;
    private double pushedFar;
    /** This breath's recoil (its seed: each breath's own). */
    private int recoilSeed;
    @Nullable
    private LivingEntity breathTarget;
    /** Whether the blow being taken is Godzilla Minus Zero's atomic breath (or its blast). */
    private boolean zeroBreathBlow;
    @Nullable
    private GodzillaMinusZeroEntity killer;
    @Nullable
    private DamageSource deathSource;
    private boolean lootDropped;
    /** Killed by Minus Zero's breath: his death's begun and nothing takes it back (saved with him). */
    private boolean doomed;
    /** (Game tests, the harness) his beams, blasts and death leave the ground and what's built alone. */
    private boolean sparesTerrain;
    /** For the game tests: how many blasts his beams have set off, and his loot drops. */
    private int beamBlasts;
    private int lootDrops;

    public GGhidorahEntity(EntityType<? extends KingGhidorahEntity> type, Level level) {
        super(type, level);
        this.xpReward = 800;
        this.moveControl = new GodzillaEntity.GodzillaMoveControl(this, 3.5F);      // (King Ghidorah's: 4)
        bossBar().setName(Component.translatable("boss." + GodzillaMinusOne.MODID + ".g_ghidorah"));
        bossBar().setColor(BossEvent.BossBarColor.BLUE);
        if (!level.isClientSide) {
            AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue() * Config.G_HEALTH_MULTIPLIER.get());
            }
            AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(speed.getBaseValue() * WALKS * Config.G_SPEED_MULTIPLIER.get());
            }
            setHealth(getMaxHealth());
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        for (EntityDataAccessor<Vector3f> end : DATA_ENDS) {
            this.entityData.define(end, new Vector3f());
        }
        this.entityData.define(DATA_CHARGE_LEN, 160);
        this.entityData.define(DATA_FIRE_LEN, 100);
        this.entityData.define(DATA_RECOVER_LEN, 80);
        this.entityData.define(DATA_DEATH_LEN, 160);
        this.entityData.define(DATA_UNSTABLE, true);
        this.entityData.define(DATA_CLASH, false);
        this.entityData.define(DATA_SKYWARD, false);
    }

    /** (He's no anti-gravity beams.) */
    @Override
    protected boolean liftsBuildings() {
        return false;
    }

    @Override
    protected double flySpeed() {
        return super.flySpeed() * FLIES * Config.G_FLIGHT_SPEED_MULTIPLIER.get();
    }

    // ------------------------------------------------------------------ what he isn't

    /** He's G-Ghidorah already: he never transforms again. */
    @Override
    protected boolean canTransformToG() {
        return false;
    }

    /** Spawned (his egg, /summon), he stands there finished: no rising out of the ground, no transformation. */
    @Override
    protected boolean risesFromTheGround() {
        return false;
    }

    /** Minus Zero's finishing beam (King Ghidorah's end) isn't his: Minus Zero's breath kills him its own way. */
    @Override
    public boolean finishable() {
        return false;
    }

    // ------------------------------------------------------------------ his state, for the clients

    /** (They've met before: he was King Ghidorah.) */
    @Override
    public boolean awaitsFirstBreath(GodzillaEntity godzilla) {
        return false;
    }

    public int chargeLength() {
        return this.entityData.get(DATA_CHARGE_LEN);
    }

    public int fireLength() {
        return this.entityData.get(DATA_FIRE_LEN);
    }

    public int recoverLength() {
        return this.entityData.get(DATA_RECOVER_LEN);
    }

    public int deathLength() {
        return this.entityData.get(DATA_DEATH_LEN);
    }

    public boolean isUnstable() {
        return this.entityData.get(DATA_UNSTABLE);
    }

    public boolean isCharging() {
        return getAction() == ACTION_G_CHARGE;
    }

    public boolean isFiringAtomic() {
        return getAction() == ACTION_G_FIRE;
    }

    /** Whether his atomic beams are out: he's firing them, or being driven back with them torn up into the sky. */
    public boolean beamsOut() {
        return isFiringAtomic() || isDyingAtomic() && this.entityData.get(DATA_SKYWARD);
    }

    /** Whether this head's atomic beam is out. (They don't all give out at once: {@link #stopsAt}.) */
    public boolean isFiringAtomic(Head head) {
        return beamsOut() && !isSevered(head) && (!isFiringAtomic() || getActionTicks() < stopsAt(head, fireLength()));
    }

    /** When a head's beam gives out, of a breath {@code length} ticks long: his right one's first, his middle one's last, at the end of it. */
    public static int stopsAt(Head head, int length) {
        return length - (int) (length * (head == Head.RIGHT ? 0.06 : head == Head.LEFT ? 0.03 : 0.0));
    }

    /** How long this head's beam is out for, this time (ticks of what he's doing). */
    public int beamLength(Head head) {
        return isFiringAtomic() ? stopsAt(head, fireLength()) : deathLength();
    }

    /** Whether he's charging, or firing, in answer to Minus Zero's breath (their clash). */
    public boolean isClashing() {
        return this.entityData.get(DATA_CLASH);
    }

    /** How far into his in-breath he is, in their clash (0: not breathing in yet, to 1: about to fire). */
    public float inhale(float partialTick) {
        if (!isCharging() || !isClashing()) {
            return 0.0F;
        }
        return Mth.clamp((float) (getActionTicks(partialTick) - (chargeLength() - INHALE_TICKS)) / INHALE_TICKS, 0.0F, 1.0F);
    }

    /**
     * How brightly blue light glows in his open mouths as he charges (0 to 1): lit within the first second and a half of
     * any charge of his, growing all through it, and, in his clash with Minus Zero, ablaze as he breathes in.
     */
    public float mouthGlow(float partialTick) {
        if (!isCharging()) {
            return 0.0F;
        }
        float t = (float) getActionTicks(partialTick);
        float lit = Mth.clamp((t - 6.0F) / 30.0F, 0.0F, 1.0F);
        lit = lit * lit * (3.0F - 2.0F * lit);
        float built = Mth.clamp(t / Math.max(1, chargeLength()), 0.0F, 1.0F);
        return lit * (isClashing() ? 0.4F + 0.2F * built + 0.4F * inhale(partialTick) : 0.4F + 0.6F * built);
    }

    public boolean isDyingAtomic() {
        return this.doomed || getAction() == ACTION_G_DEATH;
    }

    /** Where this head's beam ends now (world: the server's). */
    public Vec3 beamEnd(Head head) {
        Vector3f v = this.entityData.get(DATA_ENDS[head.ordinal()]);
        return new Vec3(v.x(), v.y(), v.z());
    }

    /** Client side: where each beam ended as the server last had it and the time before, and when that was. */
    private final Vec3[] shownEnd = new Vec3[3];
    private final Vec3[] shownEndO = new Vec3[3];
    private final long[] shownAt = {Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE};
    /** Client side: where each beam ended as it was last drawn, from where he was drawn (as {@link #drawnMouths}). */
    public final Vec3[] drawnEnds = new Vec3[3];

    /** Client side: where this head's beam ends, smoothly from tick to tick (the server says once a tick), as it's drawn. */
    public Vec3 drawnBeamEnd(Head head, float partialTick) {
        int i = head.ordinal();
        long now = level().getGameTime();
        if (this.shownAt[i] != now) {
            Vec3 end = beamEnd(head);
            boolean goingOn = this.shownEnd[i] != null && now > this.shownAt[i] && now - this.shownAt[i] <= 5L;
            this.shownEndO[i] = goingOn ? this.shownEnd[i] : end;
            this.shownEnd[i] = end;
            this.shownAt[i] = now;
        }
        return this.shownEndO[i].lerp(this.shownEnd[i], partialTick);
    }

    /** For the game tests: ticks until his breath is ready again. */
    public int breathCooldown() {
        return this.breathCooldown;
    }

    public void setBreathCooldown(int ticks) {
        this.breathCooldown = ticks;
    }

    public int beamBlasts() {
        return this.beamBlasts;
    }

    public int lootDrops() {
        return this.lootDrops;
    }

    /** (Game tests, the harness) whether his beams, blasts and death leave the ground and what's built alone. */
    public void setSparesTerrain(boolean spares) {
        this.sparesTerrain = spares;
    }

    private boolean grief(ServerLevel level) {
        return !this.sparesTerrain && breaksBlocks(level);
    }

    // ------------------------------------------------------------------ his animations

    @Override
    @Nullable
    protected RawAnimation actionClip(int action, boolean flying) {
        return switch (action) {
            case ACTION_G_CHARGE -> isClashing() && chargeLength() >= CLASH_CLIP_FROM ? CLASH_CHARGE : CHARGE;
            case ACTION_G_FIRE -> isUnstable() ? FIRE_UNSTABLE : FIRE;
            case ACTION_G_RECOVER -> RECOVER;
            case ACTION_G_DEATH -> DEATH_CLIP;
            case ACTION_G_BITE, ACTION_G_BITE + 1, ACTION_G_BITE + 2 -> LOW_BITES[action - ACTION_G_BITE];
            case ACTION_WHIP -> flying ? super.actionClip(action, true) : WHIP;
            default -> super.actionClip(action, flying);
        };
    }

    /** His bites, stomps and whips: faster than King Ghidorah's till they land, slower after. (A player's, as he was.) */
    @Override
    protected double attackClock(int action, double t) {
        int hit = isLowBite(action) || action >= ACTION_BITE && action < ACTION_BITE + 3 ? BITE_SNAP_AT
                : action == ACTION_STOMP ? STOMP_HIT_AT : action == ACTION_WHIP ? WHIP_HIT_AT : 0;
        if (hit == 0 || isShape()) {
            return t;
        }
        double at = hit / STRIKES;
        return t <= at ? t * STRIKES : hit + (t - at) / RECOVERS;
    }

    /** His own moves' clips go by how long the config makes them: all of each, however long that is. */
    @Override
    protected double clipTicks(int action, double t) {
        return switch (action) {
            case ACTION_G_CHARGE -> t / Math.max(1, chargeLength())
                    * (isClashing() && chargeLength() >= CLASH_CLIP_FROM ? CLASH_CLIP : CHARGE_CLIP) * 20.0;
            case ACTION_G_FIRE -> t / Math.max(1, fireLength()) * FIRE_CLIP * 20.0;
            case ACTION_G_RECOVER -> t / Math.max(1, recoverLength()) * RECOVER_CLIP * 20.0;
            case ACTION_G_DEATH -> {
                // (driven back by the first beam, then by the second)
                double second = Math.max(1, deathLength() - SECOND_PUSH_TICKS);
                yield t < second ? t / second * DEATH_CLIP_FIRST * 20.0
                        : (DEATH_CLIP_FIRST + (t - second) / SECOND_PUSH_TICKS * DEATH_CLIP_SECOND) * 20.0;
            }
            default -> super.clipTicks(action, t);
        };
    }

    /** How far into the clip of what he's doing he is (seconds): his plates' light goes by it as they do. */
    public float clipSeconds(float partialTick) {
        return (float) (clipTicks(getAction(), getActionTicks(partialTick)) / 20.0);
    }

    @Override
    protected float turnRate() {
        return 5.25F;
    }

    // ------------------------------------------------------------------ wearing out

    /**
     * How far gone he is, his health running out (gGhidorahDeterioration): 0 as he came out of his transformation, down to a
     * fifth of it; 1 to 15%: a twitch now and then, light leaking from his plates; 2 to 10%: breathing hard, his recoil
     * worse; 3 to 5%: his wings unsteady, cracks of light in him; 4 below: desperate.
     */
    public int deterioration() {
        if (!Config.G_DETERIORATION.get() || isShape()) {
            return 0;
        }
        float left = getHealth() / getMaxHealth();
        return left > 0.20F ? 0 : left > 0.15F ? 1 : left > 0.10F ? 2 : left > 0.05F ? 3 : 4;
    }

    /** (At the end of him he bites as fast as he can.) */
    @Override
    protected int biteEvery() {
        return deterioration() == 4 ? 28 : super.biteEvery();
    }

    /** His habits, after King Ghidorah's: the energy in him getting the better of him. */
    public static final int NECK_TWITCH = 2;
    public static final int FIN_FLICKER = 3;
    public static final int JAW_OPENS = 4;
    public static final int WEB_TIGHTENS = 5;
    public static final int HEAD_SHAKE = 6;
    public static final int OFF_BALANCE = 7;
    public static final int MOUTH_SMOKE = 8;
    public static final int FIN_SPARK = 9;
    /** Client side: when his last breath's recovery was over. */
    private int spentSince = -10000;

    @Override
    protected LivingMotion newMotion(long seed) {
        return new LivingMotion(seed, 4, new LivingMotion.Habit(100, 240, 18, false), new LivingMotion.Habit(260, 560, 34, true),
                new LivingMotion.Habit(160, 360, 11, false), new LivingMotion.Habit(100, 300, 14, false), new LivingMotion.Habit(200, 500, 26, false),
                new LivingMotion.Habit(240, 500, 30, false), new LivingMotion.Habit(400, 800, 26, true), new LivingMotion.Habit(600, 1200, 46, true),
                new LivingMotion.Habit(200, 400, 40, false), new LivingMotion.Habit(300, 700, 9, false));
    }

    @Override
    protected float worn() {
        return deterioration() / 4.0F;
    }

    @Override
    protected float spent() {
        if (getAction() == ACTION_G_RECOVER) {
            this.spentSince = this.tickCount;
        }
        if (deterioration() > 0 && this.tickCount % 2 == 0) {
            motion().hasten(NECK_TWITCH, deterioration());
            motion().hasten(FIN_FLICKER, deterioration());
        }
        return Mth.clamp(1.0F - (this.tickCount - this.spentSince) / 240.0F, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ his bites and his whip, where they're seen

    private static boolean isLowBite(int action) {
        return action >= ACTION_G_BITE && action < ACTION_G_BITE + 3;
    }

    /** Which bite of {@code head}'s would get {@code target}, once he's turned to it: 0 his bite, 1 the one at the ground; -1 neither. */
    private int biteFor(Entity target, Head head) {
        Vec3 local = localOf(target.getBoundingBox().getCenter());
        Vec3 forward = Vec3.directionFromRotation(0.0F, bearing(target));
        for (int low = 0; low < 2; low++) {
            Vec3 jaws = GGhidorahStrikes.jaws(head, low == 1)[1];
            double off = Math.atan2(local.x, local.z) - Math.atan2(jaws.x, jaws.z);
            Vec3 at = position().add(forward.scale(jaws.horizontalDistance())).add(0.0, jaws.y, 0.0);
            if (Math.abs(Mth.wrapDegrees(Math.toDegrees(off))) < 35.0 && GGhidorahStrikes.meets(target.getBoundingBox(), at, at.add(0.0, 0.01, 0.0), JAWS_REACH)) {
                return low;
            }
        }
        return -1;
    }

    private float bearing(Entity target) {
        Vec3 d = target.getBoundingBox().getCenter().subtract(position());
        return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    @Override
    boolean inBiteReach(Entity target, Head head) {
        return isFlying() ? super.inBiteReach(target, head) : biteFor(target, head) >= 0;
    }

    @Override
    public void startBite(Head head) {
        super.startBite(head);
        if (getTarget() != null && !isFlying() && biteFor(getTarget(), head) == 1) {
            startAction(ACTION_G_BITE + head.ordinal());
        }
    }

    /** Drawing back to bite, he turns so that the head that's biting comes down on it; from a moment before, he's committed. */
    private void aimBite() {
        int action = getAction();
        boolean low = isLowBite(action);
        LivingEntity target = getTarget();
        if (!low && (action < ACTION_BITE || action >= ACTION_BITE + 3) || isFlying() || target == null
                || attackClock(action, getActionTicks()) > BITE_SNAP_AT - 4) {
            return;
        }
        Vec3 jaws = GGhidorahStrikes.jaws(Head.values()[action - (low ? ACTION_G_BITE : ACTION_BITE)], low)[1];
        float off = (float) Math.toDegrees(Math.atan2(jaws.x, jaws.z));
        faceTowards(position().add(Vec3.directionFromRotation(0.0F, bearing(target) - off).scale(20.0)));
    }

    @Override
    protected void bite(ServerLevel level, Head head) {
        if (isFlying()) {
            super.bite(level, head);
        } else {
            snap(level, head, false);
        }
    }

    /** A head's jaws snapping shut: whatever's between them, or within {@link #JAWS_REACH} of there, and not behind a wall from them, is bitten, once. */
    private void snap(ServerLevel level, Head head, boolean low) {
        if (isSevered(head)) {
            return;
        }
        Vec3[] jaws = GGhidorahStrikes.jaws(head, low);
        Vec3 before = locator(jaws[0]);
        Vec3 at = locator(jaws[1]);
        Vec3 after = locator(jaws[2]);
        // (not all the way down his head's fall: only where his jaws are nearly shut)
        Vec3 from = at.add(before.subtract(at).scale(Math.min(1.0, 3.0 / Math.max(before.distanceTo(at), 0.01))));
        for (LivingEntity e : victims(level, new AABB(from, at).minmax(new AABB(at, after)).inflate(JAWS_REACH))) {
            AABB box = e.getBoundingBox();
            if ((GGhidorahStrikes.meets(box, from, at, JAWS_REACH) || GGhidorahStrikes.meets(box, at, after, JAWS_REACH)) && seenFrom(at.add(0.0, 6.0, 0.0), box)) {
                strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), e.position().subtract(position()), 2.0, 0.8);
            }
        }
        if (breaksBlocks(level) && !this.sparesTerrain) {
            Vec3 push = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(0.6).add(0.0, 0.4, 0.0);
            Destruction.tearThrough(level, this, at, low ? 5.0 : 7.0, push);
        }
    }

    /** Whether nothing's in the way between {@code eye} and the middle of {@code box}, or the nearest of it. */
    private boolean seenFrom(Vec3 eye, AABB box) {
        Vec3 near = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
        return clearLine(eye, near) || clearLine(eye, box.getCenter());
    }

    /** Whom his tails have struck, this whip. */
    private final java.util.Set<Integer> whipped = new java.util.HashSet<>();

    @Override
    public void startWhip() {
        this.whipped.clear();
        super.startWhip();
    }

    @Override
    protected boolean whipReaches(Entity target, Vec3 local) {
        if (local.horizontalDistance() < 60.0) {
            for (double t = GGhidorahStrikes.WHIP_FROM; t <= GGhidorahStrikes.WHIP_TO; t += 0.25) {
                if (GGhidorahStrikes.tailOn(target.getBoundingBox(), position(), this.yBodyRot, t)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** His tails striking what they go through, as they go through it, once each. */
    @Override
    protected void whipping(ServerLevel level) {
        if (reached(WHIP_HIT_AT)) {
            level.playSound(null, getX(), getY() + 6.0, getZ(), ModSounds.GODZILLA_ATTACK.get(), net.minecraft.sounds.SoundSource.HOSTILE, 12.0F, 0.7F);
            if (breaksBlocks(level) && !this.sparesTerrain) {
                Destruction.tailSweep(level, this, position(), WHIP_INNER, TAILS_REACH, 24);
            }
        }
        double from = Math.max(this.actionFrom, GGhidorahStrikes.WHIP_FROM);
        double to = Math.min(this.actionTo, GGhidorahStrikes.WHIP_TO);
        if (from >= to) {
            return;
        }
        for (LivingEntity e : victims(level, getBoundingBox().inflate(TAILS_REACH, 10.0, TAILS_REACH))) {
            for (double t = from; t <= to && !this.whipped.contains(e.getId()); t += 0.125) {
                if (GGhidorahStrikes.tailOn(e.getBoundingBox(), position(), this.yBodyRot, t)) {
                    this.whipped.add(e.getId());
                    strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE), e.position().subtract(position()), 3.0, 1.0);
                }
            }
        }
    }

    // ------------------------------------------------------------------ born of King Ghidorah

    /**
     * Server side, as King Ghidorah's transformation ends with him standing where King Ghidorah stood: his health
     * (gGhidorahHealthLeftAfterTransformation: a quarter), King Ghidorah's target his (Minus Zero, if he's near: he's been
     * waiting for him), and his triple atomic breath at once (gGhidorahImmediateAtomicBreath): with Minus Zero, their clash.
     */
    public void fromTransformation(@Nullable LivingEntity target) {
        setHealth((float) (getMaxHealth() * Config.G_POST_HEALTH.get()));
        LivingEntity rival = level() instanceof ServerLevel level && !isNoAi() ? Rivals.nearest(level, this) : null;
        LivingEntity at = rival != null ? rival : target != null && target.isAlive() ? target : null;
        if (at != null) {
            setTarget(at);
        }
        if (Config.G_IMMEDIATE_BREATH.get()) {
            this.breathCooldown = 0;
            startAtomicBreath(at);
        }
    }

    /** (Their scenes are King Ghidorah's, who he was till now: to Godzilla he's nobody new to meet.) */
    @Override
    boolean freeForScene() {
        return false;
    }

    /** Not as their clash runs its course. */
    @Override
    protected boolean canBeKnockedBack() {
        return !this.doomed && !isClashing() && super.canBeKnockedBack();
    }

    /** (That's King Ghidorah's way.) */
    @Override
    protected boolean maulsTheFallen() {
        return false;
    }

    // ------------------------------------------------------------------ their clash

    /** The world kept running round where the two of them are, however far that is from anyone watching. */
    private void keepClashLoaded(ServerLevel level, Vec3 at) {
        if (this.tickCount % 10 == 0 || isDyingAtomic() && getActionTicks() <= 1) {
            keepLoaded(level, at);
        }
    }

    /**
     * Godzilla Minus Zero has begun charging his breath at him: he charges his own in answer, if he can (their clash).
     * Whether he is.
     */
    public boolean answerBreath(GodzillaMinusZeroEntity zero) {
        if (level().isClientSide || this.doomed || isFlying() || isBusy() || !onGround() || !isAlive()
                || !Config.G_SYNC_GODZILLA_BREATH.get()) {
            return isClashing() && this.breathTarget == zero;
        }
        startAtomicBreath(zero);
        return isClashing();
    }

    /** He never flees: he comes out of his transformation near where King Ghidorah would, and it's his last stand. */
    @Override
    boolean shouldRetreat() {
        return false;
    }

    // ------------------------------------------------------------------ no gravity beams

    /** He has no gravity beams (nor the lift, which is them too): his atomic breath's what he fires. */
    @Override
    public boolean canFireBeam(LivingEntity target) {
        return false;
    }

    @Override
    public void startBeam(Vec3 aim) {
    }

    @Override
    public void startLift(LivingEntity target) {
    }

    // ------------------------------------------------------------------ his triple atomic breath

    /** When his plates punch up in his charge (seconds): his tails' from their ends up, then his back's to his shoulders. */
    public static final float PUNCH_FROM = 0.4F;
    public static final float PUNCH_TAILS = 2.6F;
    public static final float PUNCH_BACK = 3.0F;
    public static final float PUNCH_TO = 6.6F;
    private static final int TAIL_ROWS = 6;
    private static final int BACK_ROWS = 7;

    /** When a plate punches up (its bone's name), seconds into his charge (tools/make_g_ghidorah.py punch_times). */
    public static float punchTime(String plate) {
        int i;
        try {
            i = Integer.parseInt(plate.substring(plate.lastIndexOf('_') + 1)) - 1;
        } catch (NumberFormatException e) {
            i = 0;
        }
        if (plate.startsWith("gplate_t")) {
            return PUNCH_TAILS - (PUNCH_TAILS - PUNCH_FROM) * i / (TAIL_ROWS - 1);
        }
        float row = plate.startsWith("gplate_m_") ? i : i + 0.5F;
        return PUNCH_TO - (PUNCH_TO - PUNCH_BACK) * row / (BACK_ROWS - 1);
    }

    @Override
    protected boolean tryAtomicBreath(LivingEntity target) {
        if (this.breathCooldown > 0 || isFlying() || isBusy() || !onGround()) {
            return false;
        }
        double d = target.position().subtract(position()).horizontalDistance();
        if (d < 20.0 || d > BEAM_RANGE) {
            return false;
        }
        if (!clearLine(locator(Head.MIDDLE.beamMouth), target.getBoundingBox().getCenter())) {
            return false;
        }
        startAtomicBreath(target);
        return true;
    }

    /** His triple atomic breath at {@code target} (null: straight ahead of him): its charge begins now. */
    public void startAtomicBreath(@Nullable LivingEntity target) {
        if (!(level() instanceof ServerLevel level) || this.doomed) {
            return;
        }
        this.breathTarget = target;
        setAimPoint(target != null ? target.getBoundingBox().getCenter() : locator(new Vec3(0.0, 10.0, 80.0)));
        this.entityData.set(DATA_CHARGE_LEN, Config.G_CHARGE_TICKS.get());
        this.entityData.set(DATA_FIRE_LEN, Config.G_FIRE_TICKS.get());
        this.entityData.set(DATA_RECOVER_LEN, Config.G_RECOVERY_TICKS.get());
        this.entityData.set(DATA_UNSTABLE, Config.G_UNSTABLE.get());
        this.recoilSeed = this.random.nextInt(100000);
        if (isFlying()) {
            setFlying(false);
        }
        getNavigation().stop();
        startAction(ACTION_G_CHARGE);
        sound(level, locator(new Vec3(0.0, 60.0, 0.0).scale(UNIT)), ModSounds.GODZILLA_CHARGE.get(), 18.0F, 0.75F);
        this.entityData.set(DATA_CLASH, false);
        if (target instanceof GodzillaEntity godzilla && Config.G_SYNC_GODZILLA_BREATH.get()) {
            godzilla.startBreathAt(this);       // (Godzilla, facing him, starts his own at the same moment)
            if (godzilla instanceof GodzillaMinusZeroEntity zero && zero.isBreathCharging() && !zero.isFullPower()) {
                // their clash: he goes by Minus Zero's charge, to fire an instant before his beam's on him
                int left = GodzillaEntity.BEAM_START_TICK - FIRES_BEFORE - zero.getChargeTicks();
                if (left >= INHALE_TICKS + 20) {
                    this.entityData.set(DATA_CHARGE_LEN, left);
                    this.entityData.set(DATA_CLASH, true);
                }
            }
        }
    }

    @Override
    protected boolean tickOwnAction(ServerLevel level, int action, int t, @Nullable LivingEntity target) {
        switch (action) {
            case ACTION_G_CHARGE -> chargeTick(level, t, target);
            case ACTION_G_FIRE -> fireTick(level, t, target);
            case ACTION_G_RECOVER -> {
                if (t >= recoverLength()) {
                    endAction();
                    this.breathCooldown = Config.G_BREATH_COOLDOWN.get() * 20;
                }
            }
            case ACTION_G_DEATH -> deathTick(level, t);
            case ACTION_G_BITE, ACTION_G_BITE + 1, ACTION_G_BITE + 2 -> {
                Head head = Head.values()[action - ACTION_G_BITE];
                if (reached(BITE_SNAP_AT - 5)) {
                    sound(level, locator(GGhidorahStrikes.jaws(head, true)[1]), ModSounds.KING_GHIDORAH_BITE.get(), 10.0F, 1.0F);
                }
                if (reached(BITE_SNAP_AT)) {
                    snap(level, head, true);
                }
                if (t >= BITE_TICKS) {
                    endAction();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (this.breathCooldown > 0 && !isBusy()) {
                this.breathCooldown--;
            }
            aimBite();
        }
    }

    /** The aim following what he's breathing at, a step behind it. */
    private void follow(@Nullable LivingEntity target, double rate) {
        LivingEntity at = this.breathTarget != null && this.breathTarget.isAlive() ? this.breathTarget : target;
        if (at != null) {
            Vec3 aim = getAim();
            setAimPoint(aim.lerp(at.getBoundingBox().getCenter(), rate));
            faceTowards(at.position());
        }
    }

    private void chargeTick(ServerLevel level, int t, @Nullable LivingEntity target) {
        getNavigation().stop();
        setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
        follow(target, 0.2);
        int length = chargeLength();
        float k = Mth.clamp(t / (float) length, 0.0F, 1.0F);
        if (Config.G_PARTICLES.get() && t % 2 == 0) {
            // sparks crackling up off his plates, more and more of them, from his shoulders back
            Vec3 back = locator(new Vec3(0.0, 66.0, 8.0 + 16.0 * k).scale(UNIT));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, back.x, back.y, back.z, 2 + (int) (10 * k), 4.0, 6.0, 9.0, 0.15);
            if (k > 0.5F) {
                level.sendParticles(ParticleTypes.GLOW, back.x, back.y + 6.0, back.z, (int) (6 * k), 3.0, 5.0, 8.0, 0.02);
            }
        }
        if (Config.G_SHAKE.get() && t % 10 == 0) {
            ModNetwork.shake(level, position(), 160.0, 0.2F + 0.6F * k, 0.6F);
        }
        // his plates punching up, a row at a time, his tails' and then his back's
        for (int row = 0; row < TAIL_ROWS + BACK_ROWS; row++) {
            boolean tail = row < TAIL_ROWS;
            float at = punchTime(tail ? "gplate_tr_" + (row + 1) : "gplate_m_" + (row - TAIL_ROWS + 1));
            if (clipTicks(ACTION_G_CHARGE, t - 1) < at * 20.0 && at * 20.0 <= clipTicks(ACTION_G_CHARGE, t)) {
                Vec3 from = locator(new Vec3(0.0, tail ? 20.0 : 40.0 + 26.0 * (at - PUNCH_BACK) / (PUNCH_TO - PUNCH_BACK), tail ? -40.0 : -8.0).scale(UNIT));
                sound(level, from, ModSounds.MINUS_ZERO_DORSAL_FIN_PUNCH_UP.get(), tail ? 6.0F : 12.0F, 0.75F + 0.25F * k);
            }
        }
        if (isClashing()) {
            keepClashLoaded(level, position());
            if (this.breathTarget != null) {
                keepClashLoaded(level, this.breathTarget.position());
            }
            if (t == length - INHALE_TICKS) {
                sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.GODZILLA_CHARGE.get(), 14.0F, 1.25F);
            }
        }
        if (t == length - 20) {
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.G_GHIDORAH_ROAR.get(), 20.0F, 1.0F);
        }
        // (in their clash by Minus Zero's own charge, whatever either's been held up by: an instant before his beam)
        boolean now = isClashing() && this.breathTarget instanceof GodzillaMinusZeroEntity zero && zero.isBreathCharging()
                ? zero.getChargeTicks() >= GodzillaEntity.BEAM_START_TICK - FIRES_BEFORE : t >= length;
        if (now) {
            startAction(ACTION_G_FIRE);
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 24.0F, 0.9F);
            if (Config.G_SHAKE.get()) {
                ModNetwork.shake(level, position(), 320.0, 1.6F, 2.0F);
            }
        }
    }

    /** How hard his recoil is, second by second of his 5 of firing: he holds them on their target, fights to, loses it, is thrown about to his limits. */
    private static final double[][] RECOIL = {{0.0, 0.04}, {0.75, 0.15}, {2.0, 0.45}, {4.0, 0.9}, {5.0, 1.0}};

    /**
     * How far (degrees: {yaw right, pitch up}) a head's beam is thrown off its aim {@code t} ticks into his {@code length} of
     * firing: smooth, never still, each head its own way (a sum of slow and quick swings from this breath's seed), more and
     * more of it as he goes on ({@link #RECOIL}); from two fifths of the way to four, one of his outer heads (which, the
     * seed says) is thrown up and the other down, its beam tearing along the ground, the middle one fighting to hold its own.
     * {@code strength}: gGhidorahRecoilStrength, or 0, held steady. Never past gGhidorah*Deviation, however strong.
     */
    public static double[] recoil(int seed, Head head, double t, int length, double strength) {
        if (strength <= 0.0) {
            return new double[] {0.0, 0.0};
        }
        double s = 5.0 * t / Math.max(1, length);
        double much = RECOIL[RECOIL.length - 1][1];
        for (int i = RECOIL.length - 1; i > 0 && s < RECOIL[i][0]; i--) {
            much = Mth.lerp(Mth.clamp((s - RECOIL[i - 1][0]) / (RECOIL[i][0] - RECOIL[i - 1][0]), 0.0, 1.0), RECOIL[i - 1][1], RECOIL[i][1]);
        }
        much *= strength;
        double a = (seed % 997) * 0.618 + head.ordinal() * 2.4;
        double nx = 0.66 * Math.sin(t * 0.13 + a) + 0.27 * Math.sin(t * 0.31 + a * 1.7) + 0.07 * Math.sin(t * 0.77 + a * 2.3);
        double ny = 0.66 * Math.sin(t * 0.11 + a * 1.3 + 1.0) + 0.27 * Math.sin(t * 0.37 + a * 0.7) + 0.07 * Math.sin(t * 0.83 + a * 3.1);
        boolean middle = head == Head.MIDDLE;
        double h = middle ? Config.G_CENTER_H_DEVIATION.get() : Config.G_SIDE_H_DEVIATION.get();
        double up = middle ? Config.G_CENTER_V_UP.get() : Config.G_SIDE_V_UP.get();
        double down = middle ? Config.G_CENTER_V_DOWN.get() : Config.G_SIDE_V_DOWN.get();
        if (!middle) {
            // (the outer heads thrown outwards more than in: their necks' own recoil)
            nx += head == Head.RIGHT ? 0.25 : -0.25;
            double thrown = Math.sin(Math.PI * Mth.clamp((s - 2.0) / 2.2, 0.0, 1.0));
            ny = Mth.lerp(0.85 * thrown * thrown, ny, (head == Head.RIGHT) == (seed % 2 == 0) ? 1.0 : -1.0);
        }
        return new double[] {Mth.clamp(nx * much, -1.0, 1.0) * h, Mth.clamp(ny * much, -1.0, 1.0) * (ny >= 0.0 ? up : down)};
    }

    /** How hard this breath of his recoils: harder the nearer the end of him he is. */
    private double recoilStrength() {
        return isUnstable() ? Config.G_RECOIL.get() * (1.0 + 0.1 * Math.max(0, deterioration() - 1)) : 0.0;
    }

    /**
     * A head's beam's direction, from the end of its {@code neck} towards the {@code aim} (or, right on it, the way he faces),
     * thrown off it by its recoil. (The mob's and a player's: PlayerGhidorah.)
     */
    static Vec3 beamDirection(Head head, Vec3 neck, Vec3 aim, float facing, int seed, int t, int length, double strength) {
        Vec3 d = aim.subtract(neck);
        if (d.lengthSqr() < 1.0E-4) {
            d = Vec3.directionFromRotation(0.0F, facing);
        }
        d = d.normalize();
        double[] off = recoil(seed, head, t, length, strength);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        return Vec3.directionFromRotation(Mth.clamp(pitch - (float) off[1], -89.0F, 89.0F), yaw + (float) off[0]);
    }

    /** Where the end of a head's neck is, {@code t} ticks into {@code length} of firing: {right, up, ahead} of his feet, as it's drawn. */
    static Vec3 firingNeck(Head head, int t, int length, boolean unstable) {
        return GGhidorahStrikes.neck(head, FIRE_CLIP * t / Math.max(1, length), unstable);
    }

    /** ...and his mouth, his head turned the way its beam goes. */
    static Vec3 mouthFrom(Vec3 neck, Vec3 dir) {
        return neck.add(dir.scale(SNOUT));
    }

    /** Where a head's beam stops: the first solid block in its way, or as far as it reaches (a miss). */
    static BlockHitResult castBeam(ServerLevel level, Entity firing, Vec3 mouth, Vec3 dir) {
        return BeamPath.cast(level, firing, mouth.add(dir.scale(3.0)), dir, BeamPath.REACH);
    }

    /** One head's beam, a tick of it, from {@code mouth} to where it stops: what it strikes there, the ground trenched. */
    static void strikeWithBeam(ServerLevel level, LivingEntity firing, Vec3 mouth, BlockHitResult hit, boolean grief) {
        if (hit.getType() == HitResult.Type.MISS) {
            return;
        }
        Vec3 end = hit.getLocation();
        // (its impact, Godzilla's own, is each client's: client.GhidorahEffects)
        BreathTrench.carve(level, firing, mouth, end, BEAM_RADIUS * Config.G_BEAM_WIDTH.get(), grief);
    }

    /**
     * A beam over: an atomic blast where it ended, gGhidorahAtomicBlastRadiusMultiplier of Godzilla Minus One's (0:
     * none). Whether there was one.
     */
    static boolean blastWhereItEnded(ServerLevel level, LivingEntity firing, Vec3 end, boolean grief) {
        double scale = Config.G_BLAST_MULTIPLIER.get();
        if (scale <= 0.0) {
            return false;
        }
        boolean grounded = end.y - level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mth.floor(end.x), Mth.floor(end.z)) < 20.0;
        Blasts.nuclear(level, end, grounded, ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, firing), firing, firing, grief,
                false, firing.getYRot(), scale);
        return true;
    }

    private void fireTick(ServerLevel level, int t, @Nullable LivingEntity target) {
        getNavigation().stop();
        setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
        follow(target, 0.06);
        int length = fireLength();
        double radius = BEAM_RADIUS * Config.G_BEAM_WIDTH.get();
        float damage = Config.G_BREATH_DAMAGE.get().floatValue();
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this);
        boolean grief = grief(level);
        java.util.Map<LivingEntity, Integer> burnt = new java.util.HashMap<>();
        for (Head head : Head.values()) {
            if (isSevered(head)) {
                continue;
            }
            int stops = stopsAt(head, length);
            if (reached(stops) && blastWhereItEnded(level, this, beamEnd(head), grief)) {
                this.beamBlasts++;
            }
            if (t >= stops) {
                continue;
            }
            Vec3 neck = locator(firingNeck(head, t, length, isUnstable()));
            Vec3 dir = beamDirection(head, neck, getAim(), getYRot(), this.recoilSeed, t, length, recoilStrength());
            Vec3 mouth = mouthFrom(neck, dir);
            BlockHitResult hit = castBeam(level, this, mouth, dir);
            Vec3 end = hit.getLocation();
            this.entityData.set(DATA_ENDS[head.ordinal()], end.toVector3f());
            if (t % 2 == 0) {
                burnAlong(victims(level, new AABB(mouth, end).inflate(radius + 2.0)), mouth, end, radius, damage, source, burnt);
            }
            strikeWithBeam(level, this, mouth, hit, grief);
        }
        double s = 5.0 * t / Math.max(1, length);
        if (isUnstable() && !isClashing() && s > 2.0 && t < length) {
            // (more than he can stand up to: forced back on his heels)
            move(net.minecraft.world.entity.MoverType.SELF, Vec3.directionFromRotation(0.0F, getYRot()).scale(-0.04 - 0.03 * (s - 2.0)));
            if (Config.G_PARTICLES.get() && t % 4 == 0) {
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 foot = locator(new Vec3(side * PUSH_FOOT, 0.5, 0.0));
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, foot.x, foot.y, foot.z, 4, 2.5, 0.3, 2.5, 0.03);
                }
            }
        }
        if (Config.G_SHAKE.get() && t % 5 == 0) {
            ModNetwork.shake(level, position(), 240.0, 0.8F, 0.6F);
        }
        if (t > 0 && t % 40 == 0) {
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 18.0F, 1.0F);
        }
        if (t >= length) {
            startAction(ACTION_G_RECOVER);
        }
    }

    /** How much of a beam's harm the {@code nth} (1, 2, 3) of his beams on somebody at once does them (gGhidorahSecondBeamDamageShare, ...Third...). */
    public static double share(int nth) {
        return nth <= 1 ? 1.0 : nth == 2 ? Config.G_SECOND_BEAM_SHARE.get() : Config.G_THIRD_BEAM_SHARE.get();
    }

    /**
     * What his beam passes through (of {@code near}), burnt: from {@code from} to {@code to}, {@code radius} round it.
     * {@code burnt}: how many of his beams have had each of them already, this time round.
     */
    public static void burnAlong(java.util.List<LivingEntity> near, Vec3 from, Vec3 to, double radius, float damage, DamageSource source,
                          java.util.Map<LivingEntity, Integer> burnt) {
        for (LivingEntity e : near) {
            if (!GGhidorahStrikes.meets(e.getBoundingBox(), from, to, radius) || Blasts.isPilot(e)) {
                continue;
            }
            float harm = (float) (damage * share(burnt.merge(e, 1, Integer::sum)));
            e.invulnerableTime = 0;
            if (harm > 0.0F) {
                e.hurt(source, harm);
            }
            e.setSecondsOnFire(8);
        }
    }

    // ------------------------------------------------------------------ played by a player (Walkers / ReMorphed: PlayerGhidorah)

    /** Client side, as a player's shape: his triple atomic breath as the server has it (what he's at, its beams' ends). */
    public void setShapeBreath(com.npjt25.godzillaminusone.network.GhidorahBreathPacket msg) {
        this.entityData.set(DATA_CHARGE_LEN, msg.charge());
        this.entityData.set(DATA_FIRE_LEN, msg.fire());
        this.entityData.set(DATA_RECOVER_LEN, msg.recover());
        this.entityData.set(DATA_UNSTABLE, msg.unstable());
        this.entityData.set(DATA_ENDS[Head.MIDDLE.ordinal()], msg.middle().toVector3f());
        this.entityData.set(DATA_ENDS[Head.RIGHT.ordinal()], msg.right().toVector3f());
        this.entityData.set(DATA_ENDS[Head.LEFT.ordinal()], msg.left().toVector3f());
        if (msg.action() >= 0 && getAction() != msg.action()) {
            playShapeAction(msg.action());
        }
    }

    /** (His charge and his beams a little over: the server's word that the next part's begun takes over.) */
    @Override
    protected int shapeLength(int action) {
        return switch (action) {
            case ACTION_G_CHARGE -> chargeLength() + 10;
            case ACTION_G_FIRE -> fireLength() + 10;
            case ACTION_G_RECOVER -> recoverLength();
            default -> super.shapeLength(action);
        };
    }

    // ------------------------------------------------------------------ his death

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDyingAtomic()) {
            // (dying on his feet: nothing more hurts him, but /kill)
            return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
        }
        Entity attacker = source.getEntity();
        this.zeroBreathBlow = attacker instanceof GodzillaMinusZeroEntity zero
                && (source.is(ModDamageTypes.ATOMIC_BREATH) || zero.isBeamFiring() || zero.heavyRivalAttack(source));
        try {
            return super.hurt(source, amount);
        } finally {
            this.zeroBreathBlow = false;
        }
    }

    @Override
    protected net.minecraft.sounds.SoundEvent roarSound() {
        return ModSounds.G_GHIDORAH_ROAR.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        // (killed by Minus Zero's breath he doesn't fall dead: startAtomicDeath sounds it, once)
        return this.zeroBreathBlow && Config.G_CINEMATIC_DEATH.get() ? null : ModSounds.G_GHIDORAH_DEATH.get();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isRemoved() && !isDyingAtomic() && this.zeroBreathBlow && Config.G_CINEMATIC_DEATH.get()
                && source.getEntity() instanceof GodzillaMinusZeroEntity zero) {
            // killed by Minus Zero's atomic breath: he dies on his feet, the beam held on his chest
            setHealth(1.0F);
            this.dead = false;
            startAtomicDeath(zero, source);
            return;
        }
        dieForReal(source);
    }

    /**
     * Godzilla Minus Zero's atomic beam strikes him: one is enough, whatever health he has left. He dies on his feet
     * (gGhidorahCinematicDeath), or falls dead. {@code zero}: whose beam it is, to be held on him (null: a player's, as
     * Minus Zero). Whether it killed him.
     */
    public boolean slainByBeam(@Nullable GodzillaMinusZeroEntity zero, DamageSource source) {
        if (level().isClientSide || !isAlive() || isRemoved() || isDyingAtomic() || isInvulnerableTo(source)) {
            return false;
        }
        if (Config.G_CINEMATIC_DEATH.get()) {
            setHealth(1.0F);
            startAtomicDeath(zero, source);
        } else {
            setHealth(0.0F);
            dieForReal(source);
        }
        return true;
    }

    /** His death by Minus Zero's atomic breath begins (the game tests call it too). */
    public void startAtomicDeath(@Nullable GodzillaMinusZeroEntity zero, DamageSource source) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        this.doomed = true;
        Rivals.over(this, source);
        this.killer = zero;
        this.deathSource = source;
        boolean firing = isFiringAtomic();
        int length = Config.G_DEATH_TICKS.get();
        this.secondPushAt = Math.max(0, length - SECOND_PUSH_TICKS);
        if (zero != null && zero.isBeamFiring()) {
            // by Minus Zero's own two beams: driven back by the first till the second joins it, and gone as that one's
            // blast would go off (his Full Power breath, one beam: the same, squeezed into it)
            boolean two = zero.doubleBeam();
            int now = zero.getChargeTicks();
            int second = two ? GodzillaEntity.SURGE_TICK : GodzillaEntity.CHARGE_BLAST_TICK;
            int end = two ? GodzillaEntity.SECOND_BLAST_TICK : GodzillaEntity.BEAM_END_TICK - 4;
            if (now > end - 20) {
                end = now + 20;         // (caught by the very end of it)
            }
            length = end - now;
            this.secondPushAt = Math.max(0, second - now);
        }
        this.pushedAlong = awayFrom(zero != null ? zero : source.getEntity());
        this.sinceRipped = 0.0;
        this.pushedFar = 0.0;
        this.entityData.set(DATA_DEATH_LEN, length);
        this.entityData.set(DATA_SKYWARD, true);
        if (isFlying()) {
            setFlying(false);
        }
        ejectPassengers();
        getNavigation().stop();
        startAction(ACTION_G_DEATH);
        if (zero != null) {
            zero.keepBeamOn(this);
        }
        if (!firing) {
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 18.0F, 0.9F);
        }
        sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.G_GHIDORAH_DEATH.get(), 24.0F, 1.0F);
        if (Config.G_SHAKE.get()) {
            ModNetwork.shake(level, position(), 320.0, 1.5F, 3.0F);
        }
    }

    // Dead is dead: once Minus Zero's breath has killed him he dies to the end, whatever else happens to him meanwhile,
    // and however he's killed he never recovers.

    /** (His death's begun: no other move of his cuts it short.) */
    @Override
    protected void startAction(int action) {
        if (!this.doomed || action == ACTION_G_DEATH) {
            super.startAction(action);
        }
    }

    @Override
    protected void endAction() {
        if (!this.doomed) {
            super.endAction();
        }
    }

    /** (His death's begun: his health only goes down.) */
    @Override
    public void setHealth(float health) {
        super.setHealth(this.doomed ? Math.min(health, 1.0F) : health);
    }

    /** He never heals: not when he's calm, as King Ghidorah does, nor by anything else. */
    @Override
    public void heal(float amount) {
    }

    /** His corpse never gets up again, whatever ghidorahGetsUp says: it crumbles away. */
    @Override
    public boolean corpseGetsUp() {
        return false;
    }

    /** Where his chest is (the beam's held on it). */
    public Vec3 chest() {
        return locator(new Vec3(0.0, 54.0, 2.0).scale(UNIT));
    }

    /** The way he's driven back: from {@code from} to him, on the level (nobody: the way he faces, backwards). */
    private Vec3 awayFrom(@Nullable Entity from) {
        Vec3 d = from == null ? Vec3.ZERO : position().subtract(from.position()).multiply(1.0, 0.0, 1.0);
        return d.lengthSqr() > 1.0E-4 ? d.normalize() : Vec3.directionFromRotation(0.0F, getYRot()).reverse();
    }

    /** For the game tests and the in-game checks: how far he's been driven back (blocks). */
    public double pushedFar() {
        return this.pushedFar;
    }

    /** How fast he's driven back {@code t} ticks into his death (blocks a tick). */
    public double pushSpeed(int t) {
        return (t < this.secondPushAt ? Config.G_PUSH_SPEED.get() : Config.G_SECOND_PUSH_SPEED.get()) / 20.0;
    }

    /** Half as far apart as his feet are (blocks). */
    private static final double PUSH_FOOT = WALK_FOOT.x * UNIT;

    /**
     * Driven back a tick's worth, along the ground, on his feet: what stands in his way knocked down, and behind him the
     * ground ripped open where his feet were dragged through it (deeper by the second beam).
     */
    private void pushBack(ServerLevel level, int t) {
        double speed = pushSpeed(t);
        Vec3 along = this.pushedAlong != null ? this.pushedAlong : awayFrom(this.killer);
        Vec3 side = new Vec3(-along.z, 0.0, along.x);
        Vec3 to = position().add(along.scale(speed));
        boolean second = t >= this.secondPushAt;
        if (speed > 0.0 && level.isPositionEntityTicking(BlockPos.containing(to))) {
            // (the ground ahead of him: the lowest of three spots, so no tree or house lifts him onto it)
            int ground = Integer.MAX_VALUE;
            for (int i = -1; i <= 1; i++) {
                Vec3 p = to.add(along.scale(PUSH_FOOT)).add(side.scale(i * PUSH_FOOT));
                ground = Math.min(ground, groundBelow(p.x, p.z));
            }
            boolean grief = grief(level) && Config.G_PUSH_RIPS.get();
            this.sinceRipped += speed;
            if (this.sinceRipped >= 3.0) {
                this.sinceRipped = 0.0;
                if (grief) {
                    for (int i = -1; i <= 1; i += 2) {
                        // (deeper and deeper; and behind him, his tails dug in)
                        double k = second ? 1.0 : t / (double) Math.max(1, this.secondPushAt);
                        Destruction.crater(level, this, position().add(side.scale(i * PUSH_FOOT)), second ? 8.0 : 4.0 + 2.0 * k, second ? 7 : 3 + (int) (3.0 * k),
                                level.getMinBuildHeight());
                        if (!second) {
                            Destruction.crater(level, this, position().add(along.scale(34.0)).add(side.scale(i * 9.0)), 3.0, 2, level.getMinBuildHeight());
                        }
                    }
                    Destruction.tearThrough(level, this, to.add(0.0, 14.0, 0.0), 13.0, along.scale(0.8).add(0.0, 0.5, 0.0));
                }
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 foot = position().add(side.scale(i * PUSH_FOOT));
                    level.sendParticles(ParticleTypes.EXPLOSION, foot.x, foot.y + 1.0, foot.z, second ? 6 : 3, 3.0, 1.0, 3.0, 0.0);
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, foot.x, foot.y + 1.0, foot.z, 8, 3.0, 0.5, 3.0, 0.04);
                }
            }
            setPos(to.x, Mth.approach((float) getY(), ground, 1.2F), to.z);
            this.pushedFar += speed;
        }
        // (held up by the beam, not falling into what's ripped open under him)
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        this.hasImpulse = true;
        keepClashLoaded(level, position());
        for (int ahead = 40; ahead <= 120; ahead += 40) {
            keepClashLoaded(level, position().add(along.scale(ahead)));     // (where he's going, ready before he's there)
        }
        if (this.killer != null) {
            keepClashLoaded(level, this.killer.position());
        }
    }

    /**
     * His three beams as he's driven back: he'd only just fired them at Minus Zero; his heads are thrown back and they
     * swing up off him into the sky, each its own way, till he's gone.
     */
    private void beamsSkyward(ServerLevel level, int t) {
        Vec3 along = this.pushedAlong != null ? this.pushedAlong : awayFrom(this.killer);
        float facing = (float) (Mth.atan2(-along.z, -along.x) * Mth.RAD_TO_DEG) - 90.0F;
        double thrown = Mth.clamp((t - 2) / 12.0, 0.0, 1.0);
        thrown = thrown * thrown * (3.0 - 2.0 * thrown);
        boolean grief = grief(level);
        for (Head head : Head.values()) {
            if (isSevered(head)) {
                continue;
            }
            double out = head == Head.RIGHT ? 1.0 : head == Head.LEFT ? -1.0 : 0.0;
            double up = 66.0 + 6.0 * Math.sin(t * 0.19 + head.ordinal() * 2.1) + 4.0 * Math.sin(t * 0.47 + head.ordinal());
            double yaw = 14.0 * out + 9.0 * Math.sin(t * 0.15 + head.ordinal() * 1.7);
            Vec3 mouth = locator(head.beamMouth);
            Vec3 dir = Vec3.directionFromRotation((float) -(up * thrown), facing + (float) (yaw * thrown));
            BlockHitResult hit = castBeam(level, this, mouth, dir);
            this.entityData.set(DATA_ENDS[head.ordinal()], hit.getLocation().toVector3f());
            strikeWithBeam(level, this, mouth, hit, grief);
        }
    }

    private void deathTick(ServerLevel level, int t) {
        getNavigation().stop();
        int length = deathLength();
        float k = Mth.clamp(t / (float) length, 0.0F, 1.0F);
        GodzillaMinusZeroEntity zero = this.killer;
        if (this.pushedAlong != null) {
            faceTowards(position().subtract(this.pushedAlong.scale(20.0)));     // (he's driven back facing the beam)
        }
        pushBack(level, t);
        beamsSkyward(level, t);
        if (t == this.secondPushAt) {
            if (Config.G_SHAKE.get()) {
                ModNetwork.shake(level, position(), 420.0, 3.0F, 2.5F);
            }
            if (Config.G_PARTICLES.get()) {
                Vec3 at = chest();
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 8, 9.0, 9.0, 9.0, 0.0);
                level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 160, 6.0, 6.0, 6.0, 1.4);
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 2.0, getZ(), 120, 6.0, 0.5, 6.0, 1.6);
            }
        }
        if (zero != null && zero.isAlive() && zero.isBeamFiring() && Config.G_PARTICLES.get() && t % 2 == 0) {
            Vec3 at = chest();
            level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        Vec3 c = chest();
        if (Config.G_PARTICLES.get()) {
            // light breaking out of him, more and more of it; at the last, pieces of him coming away
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 4 + (int) (20 * k), 8.0, 14.0, 12.0, 0.3);
            level.sendParticles(ParticleTypes.GLOW, c.x, c.y, c.z, (int) (14 * k), 8.0, 14.0, 12.0, 0.1);
            if (k > 0.75F) {
                level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, (int) (30 * k), 9.0, 16.0, 14.0, 0.4);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y - 10.0, c.z, 6, 8.0, 10.0, 10.0, 0.05);
            }
        }
        if (Config.G_SHAKE.get() && t % 8 == 0) {
            ModNetwork.shake(level, c, 240.0, 0.4F + 1.2F * k, 0.8F);
        }
        if (t >= length) {
            blowApart(level);
        }
    }

    /** The end of his death: he blows apart (an atomic blast where his chest was), his loot once, nothing left of him. */
    private void blowApart(ServerLevel level) {
        Vec3 c = chest();
        DamageSource source = this.deathSource != null ? this.deathSource
                : ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this.killer != null ? this.killer : this);
        double scale = Config.G_DEATH_RADIUS.get();
        if (scale > 0.0) {
            boolean grief = Config.G_DEATH_TERRAIN.get() && grief(level);
            Blasts.nuclear(level, c, true, ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, this), this.killer, this, grief,
                    false, getYRot(), scale);
        }
        if (Config.G_PARTICLES.get()) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 6, 10.0, 14.0, 10.0, 0.0);
            level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 200, 14.0, 20.0, 14.0, 0.8);
        }
        if (!this.lootDropped) {
            this.lootDropped = true;
            this.lootDrops++;
            this.dead = true;
            if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT)) {
                dropAllDeathLoot(source);
            }
        }
        bossBar().removeAllPlayers();
        level.broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // ------------------------------------------------------------------ saved

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GBreathCooldown", this.breathCooldown);
        if (isDyingAtomic()) {
            tag.putInt("GDeathTicks", getActionTicks());
            tag.putInt("GDeathLength", deathLength());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.breathCooldown = tag.getInt("GBreathCooldown");
        if (tag.contains("GDeathTicks")) {
            // (saved as he died: he goes on dying from there, driven back the way he faces away from)
            this.doomed = true;
            restartAction(ACTION_G_DEATH, tag.getInt("GDeathTicks"));
            int length = tag.contains("GDeathLength") ? tag.getInt("GDeathLength") : Config.G_DEATH_TICKS.get();
            this.entityData.set(DATA_DEATH_LEN, length);
            this.entityData.set(DATA_SKYWARD, true);
            this.secondPushAt = Math.max(0, length - SECOND_PUSH_TICKS);
        }
    }
}
