package com.npjt25.godzillaminusone.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Ghidorah's meteor coming down (GhidorahMeteor's ATMOSPHERIC_ENTRY), as players see it: the same rock as lands
 * (MeteorShape, from the same seed and size), burning, tumbling, trailing fire and smoke, down a slant out of the sky
 * onto where it lands. It stands where it lands (so everyone near there sees it all the way down) and is drawn where it
 * is in its fall (client.render.MeteorRenderer); it's only a sight, never saved (its meteor's record is: it's put back if
 * the world's reloaded mid-fall), and goes once the meteor's own blocks are down.
 */
public class MeteorEntity extends Entity implements IEntityAdditionalSpawnData {
    /** How it falls: (time into its fall, 0 to 1) to this power (slow far off, ever faster). */
    public static final double FALL_POWER = 1.6;

    private long seed;
    private double scale = 1.0;
    private float meteorYaw;
    /** Its fall: when it began (game time), how long it lasts, and where (relative to where it lands) it begins. */
    private long fallStart;
    private int fallTicks = 240;
    private Vec3 from = new Vec3(0.0, 180.0, -150.0);
    /** (Server) whose meteor it is. */
    @Nullable
    private UUID meteor;
    /** (Client) its shape, once wanted. */
    @Nullable
    private MeteorShape shape;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
    }

    /** (Server) its fall, set before it's added. */
    public void setup(UUID meteor, long seed, double scale, float yaw, long fallStart, int fallTicks, Vec3 from) {
        this.meteor = meteor;
        this.seed = seed;
        this.scale = scale;
        this.meteorYaw = yaw;
        this.fallStart = fallStart;
        this.fallTicks = Math.max(1, fallTicks);
        this.from = from;
    }

    @Nullable
    public UUID meteor() {
        return this.meteor;
    }

    public long seed() {
        return this.seed;
    }

    public double scale() {
        return this.scale;
    }

    public float meteorYaw() {
        return this.meteorYaw;
    }

    public MeteorShape shape() {
        if (this.shape == null) {
            this.shape = new MeteorShape(this.seed, this.scale);
        }
        return this.shape;
    }

    /** How far down it is (0 just appeared, 1 landed). */
    public double progress(float partialTick) {
        return Mth.clamp((level().getGameTime() + partialTick - this.fallStart) / this.fallTicks, 0.0, 1.0);
    }

    public boolean landed(float partialTick) {
        return progress(partialTick) >= 1.0;
    }

    /** Where it is in its fall (relative to where it lands). */
    public Vec3 offset(float partialTick) {
        double k = Math.pow(progress(partialTick), FALL_POWER);
        return this.from.scale(1.0 - k);
    }

    /** Its tumble (degrees about its own axis), till it lands as it lies. */
    public float tumble(float partialTick) {
        double p = progress(partialTick);
        return (float) (Math.pow(1.0 - p, 1.3) * (140.0 + (this.seed & 63)));
    }

    /** Which way it's falling (unit). */
    public Vec3 heading() {
        return this.from.reverse().normalize();
    }

    /** Its middle, where it is in its fall (the world). */
    public Vec3 center(float partialTick) {
        MeteorShape s = shape();
        double cy = s.centerY();
        double cz = s.centerZ();
        return position().add(offset(partialTick)).add(MeteorShape.worldX(0.0, cz, this.meteorYaw), cy,
                MeteorShape.worldZ(0.0, cz, this.meteorYaw));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            trail();
            return;
        }
        // (its meteor's record keeps it: it's gone once its blocks are down, or if its record's gone)
        if (this.meteor == null || !GhidorahMeteor.wantsSight(this)) {
            discard();
        }
    }

    /** (Client) fire, lava and smoke streaming back along its path, and burning bits falling off it. */
    private void trail() {
        double p = progress(0.0F);
        if (p >= 1.0) {
            return;
        }
        MeteorShape s = shape();
        Vec3 c = center(0.0F);
        Vec3 back = this.from.normalize();
        double size = Math.max(s.ox, s.oz);
        int count = 10 + (int) (24 * p);
        for (int i = 0; i < count; i++) {
            Vec3 at = c.add(back.scale(size * 0.6 + this.random.nextDouble() * size * 2.5))
                    .add((this.random.nextDouble() - 0.5) * size, (this.random.nextDouble() - 0.5) * size * 0.8,
                            (this.random.nextDouble() - 0.5) * size);
            // (black smoke above all: the burning rock's)
            int kind = i % 6;
            ParticleOptions type = kind == 0 ? ParticleTypes.LAVA : kind == 1 ? ParticleTypes.FLAME
                    : kind == 2 ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE;
            level().addAlwaysVisibleParticle(type, true, at.x, at.y, at.z, back.x * 0.5, back.y * 0.5 + 0.05, back.z * 0.5);
        }
        // its leading face, burning: flames and sparks of lava (never a white flash: it's a black rock on fire)
        Vec3 ahead = back.reverse();
        for (int i = 0; i < 8; i++) {
            Vec3 at = c.add(ahead.scale(size * 0.8)).add((this.random.nextDouble() - 0.5) * size, (this.random.nextDouble() - 0.5) * size * 0.6,
                    (this.random.nextDouble() - 0.5) * size);
            level().addAlwaysVisibleParticle(i % 3 == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, true, at.x, at.y, at.z,
                    back.x * 0.3, back.y * 0.3 + 0.1, back.z * 0.3);
        }
        // burning bits breaking off it, falling behind
        if (this.random.nextInt(3) == 0) {
            Vec3 at = c.add((this.random.nextDouble() - 0.5) * size, -size * 0.3, (this.random.nextDouble() - 0.5) * size);
            level().addAlwaysVisibleParticle(ParticleTypes.FALLING_LAVA, true, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // (all of its fall)
        Vec3 a = position();
        Vec3 b = a.add(this.from);
        return new AABB(a, b).inflate(80.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 1024.0 * 1024.0;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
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
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeLong(this.seed);
        buf.writeDouble(this.scale);
        buf.writeFloat(this.meteorYaw);
        buf.writeLong(this.fallStart);
        buf.writeVarInt(this.fallTicks);
        buf.writeDouble(this.from.x);
        buf.writeDouble(this.from.y);
        buf.writeDouble(this.from.z);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        this.seed = buf.readLong();
        this.scale = buf.readDouble();
        this.meteorYaw = buf.readFloat();
        this.fallStart = buf.readLong();
        this.fallTicks = buf.readVarInt();
        this.from = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        this.shape = null;
    }
}
