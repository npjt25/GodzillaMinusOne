package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A fish dead of Godzilla's radiation (entity.SeaAround): the fish it was, to look at, and nothing else. It twitches, goes
 * still, rolls belly up and rises to the surface, a bubble escaping now and then, where it drifts, three quarters under,
 * for a few minutes. No AI, no drops.
 */
public class FishCorpseEntity extends Entity {
    /** It twitches this long, then has rolled over by the second (ticks). */
    public static final int TWITCHES = 16;
    public static final int ROLLED = 80;
    /** How much of it is under water, afloat. */
    public static final double UNDER = 0.75;
    /** What a fish saves that's nothing to do with how it looks (all of it goes to every player who sees the corpse). */
    private static final List<String> NOT_LOOKS = List.of("UUID", "Pos", "Motion", "Rotation", "Attributes", "Brain", "ArmorItems", "HandItems",
            "ArmorDropChances", "HandDropChances", "ActiveEffects", "Passengers", "Leash", "CustomName", "ForgeCaps", "ForgeData", "Health", "Tags");

    private static final EntityDataAccessor<CompoundTag> DATA_FISH = SynchedEntityData.defineId(FishCorpseEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Long> DATA_DIED = SynchedEntityData.defineId(FishCorpseEntity.class, EntityDataSerializers.LONG);

    /** (Client) the fish itself, never in the world, only drawn. */
    @Nullable
    private Entity fish;
    private Vec3 lerpTo = Vec3.ZERO;
    private int lerpSteps;

    public FishCorpseEntity(EntityType<? extends FishCorpseEntity> type, Level level) {
        super(type, level);
    }

    /** What's left of {@code fish}, where it was: it's gone itself. */
    @Nullable
    static FishCorpseEntity of(ServerLevel level, LivingEntity fish) {
        FishCorpseEntity corpse = ModEntities.FISH_CORPSE.get().create(level);
        if (corpse == null) {
            return null;
        }
        CompoundTag tag = fish.saveWithoutId(new CompoundTag());
        NOT_LOOKS.forEach(tag::remove);
        tag.putString("id", EntityType.getKey(fish.getType()).toString());
        corpse.entityData.set(DATA_FISH, tag);
        corpse.entityData.set(DATA_DIED, level.getGameTime());
        corpse.moveTo(fish.getX(), fish.getY(), fish.getZ(), fish.getYRot(), 0.0F);
        corpse.setDeltaMovement(fish.getDeltaMovement().scale(0.4));
        fish.discard();
        level.addFreshEntity(corpse);
        return corpse;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_FISH, new CompoundTag());
        this.entityData.define(DATA_DIED, 0L);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_FISH.equals(key)) {
            this.fish = null;
            refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityType.byString(this.entityData.get(DATA_FISH).getString("id")).map(EntityType::getDimensions).orElseGet(() -> super.getDimensions(pose));
    }

    /** How long it's been dead (ticks), between ticks. */
    public float age(float partialTick) {
        return level().getGameTime() - this.entityData.get(DATA_DIED) + partialTick;
    }

    /** Its own number, 0 to 1, the same on every side: no two drift, tilt and bob alike. */
    public float luck() {
        return (getUUID().getLeastSignificantBits() & 0xFFFF) / 65535.0F;
    }

    /** What it was, as it's drawn (client). */
    @Nullable
    public Entity fish() {
        if (this.fish == null) {
            this.fish = EntityType.create(this.entityData.get(DATA_FISH), level()).orElse(null);
            if (this.fish != null) {
                this.fish.setPos(getX(), getY(), getZ());
                this.fish.baseTick();       // (in water, or a fish is drawn flat on its side, flopping)
            }
        }
        return this.fish;
    }

    @Override
    public void tick() {
        // (not super.tick: fire, portals, bubble columns and the rest of it are nothing to it, and there may be hundreds)
        if (level().isClientSide) {
            if (this.lerpSteps > 0) {
                setPos(position().add(this.lerpTo.subtract(position()).scale(1.0 / this.lerpSteps--)));
            }
            float age = age(0.0F);
            if (Config.FISH_BUBBLES.get() && age > TWITCHES && getY() - this.yo > 0.004 && this.random.nextInt(24) == 0) {
                level().addParticle(ParticleTypes.BUBBLE, getX(), getY() + 0.3, getZ(), 0.0, 0.05, 0.0);
            }
            return;
        }
        float age = age(0.0F);
        // (each its own time, three fifths of the setting to all of it; at the end it sinks out of sight)
        double life = Config.DEAD_FISH_LIFETIME.get() * 20.0 * (0.6 + 0.4 * luck());
        if (age > life || getY() < level().getMinBuildHeight() - 8) {
            discard();
            return;
        }
        Vec3 v = getDeltaMovement();
        BlockPos pos = blockPosition();
        FluidState water = level().getFluidState(pos);
        if (!water.is(FluidTags.WATER)) {
            move(MoverType.SELF, v = new Vec3(v.x * 0.9, Math.max(v.y - 0.04, -1.0), v.z * 0.9));
            setDeltaMovement(v);
            return;
        }
        double up;
        FluidState above = level().getFluidState(pos.above());
        if (above.is(FluidTags.WATER) && !above.getValue(FlowingFluid.FALLING)) {     // (not up a waterfall)
            up = age < TWITCHES * 2 ? 0.0 : 0.035 + 0.03 * luck();
        } else {
            double line = pos.getY() + water.getHeight(level(), pos) - UNDER * getBbHeight();
            up = Mth.clamp((line - getY()) * 0.15, -0.05, 0.05);
        }
        if (age > life - 80.0) {
            up = -0.04;
        }
        double way = (level().getGameTime() * 0.0015 + luck() * 10.0) * Mth.TWO_PI;
        Vec3 drift = water.getFlow(level(), pos).scale(0.012).add(Math.cos(way) * 0.0006, 0.0, Math.sin(way) * 0.0006);
        v = new Vec3((v.x + drift.x) * 0.92, Mth.lerp(0.15, v.y, up), (v.z + drift.z) * 0.92);
        move(MoverType.SELF, v);
        setDeltaMovement(this.horizontalCollision ? new Vec3(v.x * 0.3, v.y, v.z * 0.3) : v);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        this.lerpTo = new Vec3(x, y, z);
        this.lerpSteps = steps + 2;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_FISH, tag.getCompound("Fish"));
        this.entityData.set(DATA_DIED, tag.getLong("Died"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Fish", this.entityData.get(DATA_FISH));
        tag.putLong("Died", this.entityData.get(DATA_DIED));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
