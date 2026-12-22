package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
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
import net.minecraft.world.level.ClipContext;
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
 * <li>His death ({@link #ACTION_G_DEATH}, gGhidorahCinematicDeath): killed by Godzilla Minus Zero's atomic breath, he
 * dies on his feet, Minus Zero's beam held on his chest (GodzillaEntity.holdBeamOn), cracks of atomic light spreading
 * through him (the renderer's), until he blows apart: an atomic blast, his loot dropped once, nothing left of him. Any
 * other death is King Ghidorah's.</li>
 * </ul>
 * He never transforms again, nor is he finished off by Minus Zero's finishing beam as King Ghidorah is.
 */
public class GGhidorahEntity extends KingGhidorahEntity {
    public static final int ACTION_G_CHARGE = 17;
    public static final int ACTION_G_FIRE = 18;
    public static final int ACTION_G_RECOVER = 19;
    public static final int ACTION_G_DEATH = 20;
    /** How far his beams reach (blocks). */
    public static final double BEAM_RANGE = 160.0;
    /** How wide each beam burns (blocks round its line, times gGhidorahAtomicBeamWidth). */
    public static final double BEAM_RADIUS = 3.0;
    /** Ticks for his recoil to come on fully once his beams are out. */
    private static final int RECOIL_RAMP = 20;

    private static final RawAnimation CHARGE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_charge");
    private static final RawAnimation FIRE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_fire");
    private static final RawAnimation FIRE_UNSTABLE = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_fire_unstable");
    private static final RawAnimation RECOVER = RawAnimation.begin().thenPlayAndHold("animation.g_ghidorah.atomic_recovery");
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

    private int breathCooldown = 40;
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
        bossBar().setName(Component.translatable("boss." + GodzillaMinusOne.MODID + ".g_ghidorah"));
        bossBar().setColor(BossEvent.BossBarColor.BLUE);
        if (!level.isClientSide) {
            AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.setBaseValue(health.getBaseValue() * Config.G_HEALTH_MULTIPLIER.get());
            }
            AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.setBaseValue(speed.getBaseValue() * Config.G_SPEED_MULTIPLIER.get());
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
    }

    @Override
    protected double flySpeed() {
        return super.flySpeed() * Config.G_FLIGHT_SPEED_MULTIPLIER.get();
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

    /** Whether this head's atomic beam is out. */
    public boolean isFiringAtomic(Head head) {
        return isFiringAtomic() && !isSevered(head);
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
            case ACTION_G_CHARGE -> CHARGE;
            case ACTION_G_FIRE -> isUnstable() ? FIRE_UNSTABLE : FIRE;
            case ACTION_G_RECOVER -> RECOVER;
            case ACTION_G_DEATH -> DEATH_CLIP;
            default -> super.actionClip(action, flying);
        };
    }

    // ------------------------------------------------------------------ born of King Ghidorah

    /**
     * Server side, as King Ghidorah's transformation ends with him standing where King Ghidorah stood: his health
     * (gGhidorahHealthLeftAfterTransformation: a quarter), King Ghidorah's target his, and his triple atomic breath at once
     * (gGhidorahImmediateAtomicBreath).
     */
    public void fromTransformation(@Nullable LivingEntity target) {
        setHealth((float) (getMaxHealth() * Config.G_POST_HEALTH.get()));
        if (target != null && target.isAlive()) {
            setTarget(target);
        }
        if (Config.G_IMMEDIATE_BREATH.get()) {
            this.breathCooldown = 0;
            startAtomicBreath(target);
        }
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
        if (target instanceof GodzillaEntity godzilla && Config.G_SYNC_GODZILLA_BREATH.get()) {
            godzilla.startBreathAt(this);       // (Minus Zero, facing him, starts his own at the same moment)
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
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && this.breathCooldown > 0 && !isBusy()) {
            this.breathCooldown--;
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
            if (t == Math.round(at * 20.0F)) {
                Vec3 from = locator(new Vec3(0.0, tail ? 20.0 : 40.0 + 26.0 * (at - PUNCH_BACK) / (PUNCH_TO - PUNCH_BACK), tail ? -40.0 : -8.0).scale(UNIT));
                sound(level, from, ModSounds.MINUS_ZERO_DORSAL_FIN_PUNCH_UP.get(), tail ? 6.0F : 12.0F, 0.75F + 0.25F * k);
            }
        }
        if (t == length - 20) {
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.KING_GHIDORAH_WING_SPAN_ROAR.get(), 20.0F, 0.7F);
        }
        if (t >= length) {
            startAction(ACTION_G_FIRE);
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 24.0F, 0.9F);
            if (Config.G_SHAKE.get()) {
                ModNetwork.shake(level, position(), 320.0, 1.6F, 2.0F);
            }
        }
    }

    /**
     * How far (degrees: {yaw right, pitch up}) a head's beam is thrown off its aim {@code t} ticks into his firing:
     * smooth, never still, each head its own way (a sum of slow and quick swings from this breath's seed), the middle
     * head's within gGhidorahCenterHead*Deviation, the outer two's within gGhidorahSideHead*Deviation, the recoil coming
     * on over its first second; 0 if his beams are stable.
     */
    public static double[] recoil(int seed, Head head, double t, boolean unstable) {
        if (!unstable) {
            return new double[] {0.0, 0.0};
        }
        double ramp = Mth.clamp(t / RECOIL_RAMP, 0.0, 1.0) * Config.G_RECOIL.get();
        double a = (seed % 997) * 0.618 + head.ordinal() * 2.4;
        double nx = 0.55 * Math.sin(t * 0.13 + a) + 0.3 * Math.sin(t * 0.31 + a * 1.7) + 0.15 * Math.sin(t * 0.77 + a * 2.3);
        double ny = 0.55 * Math.sin(t * 0.11 + a * 1.3 + 1.0) + 0.3 * Math.sin(t * 0.37 + a * 0.7) + 0.15 * Math.sin(t * 0.83 + a * 3.1);
        boolean middle = head == Head.MIDDLE;
        double h = middle ? Config.G_CENTER_H_DEVIATION.get() : Config.G_SIDE_H_DEVIATION.get();
        double up = middle ? Config.G_CENTER_V_UP.get() : Config.G_SIDE_V_UP.get();
        double down = middle ? Config.G_CENTER_V_DOWN.get() : Config.G_SIDE_V_DOWN.get();
        // (the outer heads thrown outwards more than in: their necks' own recoil)
        double side = head == Head.RIGHT ? 1.0 : head == Head.LEFT ? -1.0 : 0.0;
        double yaw = Mth.clamp(nx + 0.25 * side, -1.0, 1.0) * h * ramp;
        double pitch = (ny >= 0.0 ? ny * up : ny * down) * ramp;
        return new double[] {yaw, pitch};
    }

    /**
     * A head's beam's direction, from its {@code mouth} towards the {@code aim} (or, right on it, the way he faces),
     * thrown off it by its recoil. (The mob's and a player's: PlayerGhidorah.)
     */
    static Vec3 beamDirection(Head head, Vec3 mouth, Vec3 aim, float facing, int seed, int t, boolean unstable) {
        Vec3 d = aim.subtract(mouth);
        if (d.lengthSqr() < 1.0E-4) {
            d = Vec3.directionFromRotation(0.0F, facing);
        }
        d = d.normalize();
        double[] off = recoil(seed, head, t, unstable);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        return Vec3.directionFromRotation(Mth.clamp(pitch - (float) off[1], -89.0F, 89.0F), yaw + (float) off[0]);
    }

    /** Where a head's beam stops: the first solid block in its way, or as far as it reaches (a miss). */
    static BlockHitResult castBeam(ServerLevel level, Entity firing, Vec3 mouth, Vec3 dir) {
        return level.clip(new ClipContext(mouth.add(dir.scale(3.0)), mouth.add(dir.scale(BEAM_RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, firing));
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
        for (Head head : Head.values()) {
            if (isSevered(head)) {
                continue;
            }
            Vec3 mouth = locator(head.beamMouth);
            Vec3 dir = beamDirection(head, mouth, getAim(), getYRot(), this.recoilSeed, t, isUnstable());
            BlockHitResult hit = castBeam(level, this, mouth, dir);
            Vec3 end = hit.getLocation();
            this.entityData.set(DATA_ENDS[head.ordinal()], end.toVector3f());
            if (t % 2 == 0) {
                burnAlong(victims(level, new AABB(mouth, end).inflate(radius + 2.0)), mouth, end, radius, damage, source);
            }
            strikeWithBeam(level, this, mouth, hit, grief);
        }
        if (Config.G_SHAKE.get() && t % 5 == 0) {
            ModNetwork.shake(level, position(), 240.0, 0.8F, 0.6F);
        }
        if (t > 0 && t % 40 == 0) {
            sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 18.0F, 1.0F);
        }
        if (t >= length) {
            beamBlasts(level);
            startAction(ACTION_G_RECOVER);
        }
    }

    /** What his beam passes through (of {@code near}), burnt: from {@code from} to {@code to}, {@code radius} round it. */
    static void burnAlong(java.util.List<LivingEntity> near, Vec3 from, Vec3 to, double radius, float damage, DamageSource source) {
        Vec3 d = to.subtract(from);
        double len2 = d.lengthSqr();
        for (LivingEntity e : near) {
            Vec3 c = e.getBoundingBox().getCenter();
            double f = len2 > 0 ? Mth.clamp(c.subtract(from).dot(d) / len2, 0.0, 1.0) : 0.0;
            if (from.add(d.scale(f)).distanceTo(c) > radius + e.getBbWidth() / 2.0) {
                continue;
            }
            if (Blasts.isPilot(e)) {
                continue;
            }
            e.invulnerableTime = 0;
            if (damage > 0.0F) {
                e.hurt(source, damage);
            }
            e.setSecondsOnFire(8);
        }
    }

    /** His beams over: an atomic blast where each ends (gGhidorahAtomicBlastRadiusMultiplier of Minus One's). */
    private void beamBlasts(ServerLevel level) {
        boolean grief = grief(level);
        for (Head head : Head.values()) {
            if (!isSevered(head) && blastWhereItEnded(level, this, beamEnd(head), grief)) {
                this.beamBlasts++;
            }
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
        this.killer = zero;
        this.deathSource = source;
        int length = Config.G_DEATH_TICKS.get();
        this.entityData.set(DATA_DEATH_LEN, length);
        if (isFlying()) {
            setFlying(false);
        }
        ejectPassengers();
        getNavigation().stop();
        startAction(ACTION_G_DEATH);
        if (zero != null) {
            zero.holdBeamOn(this, length);
        }
        sound(level, locator(Head.MIDDLE.beamMouth), ModSounds.KING_GHIDORAH_DEATH.get(), 24.0F, 0.6F);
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

    private void deathTick(ServerLevel level, int t) {
        getNavigation().stop();
        setDeltaMovement(0.0, Math.min(0.0, getDeltaMovement().y), 0.0);
        int length = deathLength();
        float k = Mth.clamp(t / (float) length, 0.0F, 1.0F);
        GodzillaMinusZeroEntity zero = this.killer;
        if (zero != null && zero.isAlive()) {
            if (t % 10 == 0) {
                zero.holdBeamOn(this, length - t);
            }
            Vec3 c = chest();
            if (zero.distanceTo(this) < 400.0F) {
                faceTowards(zero.position());
            }
            if (Config.G_PARTICLES.get() && t % 2 == 0) {
                level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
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
        if (t % 16 == 0 && t < length - 20) {
            sound(level, locator(Head.values()[(t / 16) % 3].beamMouth), ModSounds.KING_GHIDORAH_HURT.get(), 16.0F,
                    0.5F + this.random.nextFloat() * 0.3F);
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
        if (this.killer != null && this.killer.isAlive()) {
            this.killer.holdBeamOn(this, 0);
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
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.breathCooldown = tag.getInt("GBreathCooldown");
        if (tag.contains("GDeathTicks")) {
            // (saved as he died: he goes on dying from there; the beam that killed him isn't held again)
            this.doomed = true;
            restartAction(ACTION_G_DEATH, tag.getInt("GDeathTicks"));
            this.entityData.set(DATA_DEATH_LEN, Config.G_DEATH_TICKS.get());
        }
    }
}
