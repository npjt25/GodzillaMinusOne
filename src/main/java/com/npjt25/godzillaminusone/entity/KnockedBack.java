package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Godzilla Minus Zero or King Ghidorah driven back over the ground by the other's third blow ({@link Rivals#landed}):
 * {@link #DISTANCE} blocks straight away from him, fast and then slower, his feet dragging, over
 * {@link #SLIDE_TICKS}; his stagger ({@code knocked_back}) lasts {@link #TICKS}. Or a Godzilla felled by King Ghidorah
 * ({@link Kind}): slammed down on his body, or knocked out by a building flung at his head. Server side: moved by it each
 * tick (whatever he runs into stops him; the caller clears what he can break).
 */
final class KnockedBack {
    static final double DISTANCE = 40.0;
    static final int SLIDE_TICKS = 28;
    /** His stagger's length (animation knocked_back, 1.8 s). */
    static final int TICKS = 36;
    /**
     * How long after it the two of them just stride at each other (ticks): neither stands about, and neither stops to
     * fire a breath or beams, or takes to the air, till they've closed in again.
     */
    static final int CLOSING_IN = 100;

    /** How long he lies there, slammed down on his body, before he gets up; and till he's on his feet (animation slammed, 3.6 s). */
    static final int SLAMMED_LIES = 40;
    static final int SLAMMED_TICKS = 72;
    /** Knocked out: how far he's driven back, when he's down (and then for 4 s), and till he's on his feet (knocked_out, 7.1 s). */
    static final double OUT_DISTANCE = 50.0;
    static final int OUT_DOWN = 21;
    static final int OUT_TICKS = 142;

    /** What's become of him. */
    enum Kind {
        /** Driven back on his feet. */
        STAGGERED(DISTANCE, TICKS, "knocked_back"),
        /** Struck down where he is, or splashed into the sea: just his stagger. */
        JOLTED(0.0, TICKS, "knocked_back"),
        /** Slammed down out of King Ghidorah's lift (or his talons): his whole body hits the ground; up again after 2 s. */
        SLAMMED(0.0, SLAMMED_TICKS, "slammed"),
        /** A building in his face: driven back, and out cold on the ground for 4 s. */
        KNOCKED_OUT(OUT_DISTANCE, OUT_TICKS, "knocked_out");

        final double distance;
        final int ticks;
        /** (his clip: the action controller's) */
        final String clip;

        Kind(double distance, int ticks, String clip) {
            this.distance = distance;
            this.ticks = ticks;
            this.clip = clip;
        }

        /** Whether he ends up lying on the ground. */
        boolean fells() {
            return this == SLAMMED || this == KNOCKED_OUT;
        }
    }

    private final LivingEntity who;
    private final LivingEntity by;
    private final Vec3 away;
    private final Kind kind;
    private final double distance;
    private int ticks;

    KnockedBack(LivingEntity who, LivingEntity by, Kind kind) {
        this.who = who;
        this.by = by;
        this.kind = kind;
        this.distance = kind.distance;
        Vec3 d = who.position().subtract(by.position()).multiply(1.0, 0.0, 1.0);
        // (one on top of the other: the way the other faces)
        this.away = d.lengthSqr() > 1.0 ? d.normalize() : Vec3.directionFromRotation(0.0F, by.getYRot());
    }

    /** Which way he goes. */
    Vec3 away() {
        return this.away;
    }

    LivingEntity by() {
        return this.by;
    }

    Kind kind() {
        return this.kind;
    }

    /** Whether he's still being driven back (not just getting his feet under him again). */
    boolean sliding() {
        return this.distance > 0.0 && this.ticks < SLIDE_TICKS;
    }

    /** How far of the way he's gone, {@code t} ticks in (0 to 1): fast at first. */
    static double gone(int t) {
        return 1.0 - Math.pow(1.0 - Mth.clamp(t / (double) SLIDE_TICKS, 0.0, 1.0), 2.2);
    }

    /** Whether he's lying on the ground (felled, and not getting up yet). */
    boolean lying() {
        return this.kind == Kind.SLAMMED && this.ticks < SLAMMED_LIES
                || this.kind == Kind.KNOCKED_OUT && this.ticks >= OUT_DOWN && this.ticks < OUT_DOWN + 80;
    }

    /** The blow: heard and felt. */
    void begin(ServerLevel level) {
        Vec3 at = this.who.position().add(0.0, this.who.getBbHeight() * 0.55, 0.0).subtract(this.away.scale(this.who.getBbWidth() * 0.5));
        if (!(this.who instanceof KingGhidorahEntity)) {        // (he has a sound of his own for it: KingGhidorahEntity.knockBack)
            level.playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_STOMP.get(), SoundSource.HOSTILE, 16.0F, 0.6F);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 10, 3.0, 4.0, 3.0, 0.0);
        ModNetwork.shake(level, this.who.position(), 160.0, 1.8F, 1.0F);
    }

    /** A tick of it; false once it's over. */
    boolean tick(ServerLevel level) {
        this.ticks++;
        if (this.distance > 0.0 && this.ticks <= SLIDE_TICKS) {
            double step = this.distance * (gone(this.ticks) - gone(this.ticks - 1));
            this.who.move(MoverType.SELF, new Vec3(this.away.x * step, 0.0, this.away.z * step));
            Vec3 v = this.who.getDeltaMovement();
            this.who.setDeltaMovement(0.0, v.y, 0.0);
            if (this.ticks % 2 == 0 && step > 0.15) {
                scrape(level);
            }
            if (this.ticks % 6 == 0) {
                ModNetwork.shake(level, this.who.position(), 120.0, 0.5F, 0.4F);
            }
        }
        if (this.kind == Kind.KNOCKED_OUT && this.ticks == OUT_DOWN) {
            crash(level, this.who);         // (down he goes)
        }
        return this.ticks < this.kind.ticks && this.who.isAlive();
    }

    /** Earth thrown up where his feet drag through it. */
    private void scrape(ServerLevel level) {
        Vec3 side = new Vec3(-this.away.z, 0.0, this.away.x);
        for (double s : new double[] {-0.4, 0.4}) {
            Vec3 foot = this.who.position().add(side.scale(this.who.getBbWidth() * s));
            BlockPos below = BlockPos.containing(foot.x, foot.y - 0.5, foot.z);
            BlockState ground = level.getBlockState(below);
            if (!ground.isAir() && ground.getFluidState().isEmpty()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), foot.x, foot.y + 0.6, foot.z, 40, 2.0, 0.4, 2.0, 0.4);
            }
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, foot.x, foot.y + 0.6, foot.z, 3, 1.5, 0.3, 1.5, 0.02);
        }
    }

    /** Dashed into the ground ({@code who}: slammed, or hurled down by King Ghidorah): the crash. */
    static void crash(ServerLevel level, LivingEntity who) {
        Vec3 at = who.position();
        level.playSound(null, at.x, at.y, at.z, ModSounds.GODZILLA_STOMP.get(), SoundSource.HOSTILE, 16.0F, 0.5F);
        ModNetwork.shake(level, at, 160.0, 2.0F, 1.5F);
        ModNetwork.sendNear(level, at, 256.0, new FxPacket(FxPacket.Type.STOMP, at, 3.0F, 0.0F));
    }
}
