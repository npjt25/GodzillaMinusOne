package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A nuclear bomb called in with the Nuclear Bomb item: it is dropped from high above its target and falls for
 * faster and faster (from {@link #DROP_HEIGHT} up, 16 seconds; from lower, sooner and slower), with a red flare marking where it will land, a countdown for everyone
 * nearby and an air-raid siren wailing for all of them until it lands (the only sound it makes until then). Then it
 * goes off like Godzilla's atomic blast; an Odo Island Monster
 * caught in it is burnt to a crisp instead of killed, and rises again as Godzilla.
 */
public class NuclearBombEntity extends Entity implements GeoEntity {
    public static final double DROP_HEIGHT = 200.0;
    /** What it's let go at (blocks a tick): 1.3 blocks a second. Gathering 1.4 more each (nuclearBombAcceleration), 200 blocks take 16 s and it lands at 23.7. */
    public static final double START_SPEED = 1.3 / 20.0;
    /** It passes through whatever it's let go in for this long (ticks). */
    private static final int CLEAR = 20;
    /** The siren's volume (heard the same by everyone warned: it plays at each of them). */
    private static final float ALARM_VOLUME = 0.55F;
    private static final double WARN_RADIUS = 320.0;

    private static final EntityDataAccessor<Float> DATA_TARGET_Y = SynchedEntityData.defineId(NuclearBombEntity.class, EntityDataSerializers.FLOAT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Vec3 target = Vec3.ZERO;
    private int fuse;
    private double fallSpeed;
    private double gathers;
    @Nullable
    private UUID ownerId;
    /** Players who have heard the siren start (newcomers in range hear it from when they arrive). */
    private final Set<UUID> alarmed = new HashSet<>();

    public NuclearBombEntity(EntityType<? extends NuclearBombEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /** Drops a bomb on {@code target}, from as high over it as it goes: it lands when it's fallen that far. */
    @Nullable
    public static NuclearBombEntity drop(ServerLevel level, Vec3 target, @Nullable Entity owner) {
        return drop(level, target, owner, 0, DROP_HEIGHT);
    }

    /** How long a fall of {@code height} blocks takes (ticks). */
    public static int fallTicks(double height) {
        double gathers = Config.BOMB_ACCELERATION.get() / 400.0;
        return Math.max(1, (int) Math.round((Math.sqrt(START_SPEED * START_SPEED + 2.0 * gathers * height) - START_SPEED) / gathers));
    }

    /**
     * Drops a bomb from {@code height} blocks above {@code target} (at most), to land {@code fallTicks} from now (0: as
     * long as the fall takes). What it'll land on, {@code target} or a roof over it, is found now: that's what's marked
     * and counted down to.
     */
    @Nullable
    public static NuclearBombEntity drop(ServerLevel level, Vec3 target, @Nullable Entity owner, int fallTicks, double height) {
        NuclearBombEntity bomb = ModEntities.NUCLEAR_BOMB.get().create(level);
        if (bomb == null) {
            return null;
        }
        double top = Math.max(target.y + Math.min(8.0, height), Math.min(target.y + height, level.getMaxBuildHeight() - 4.0));
        bomb.moveTo(target.x, top, target.z, owner != null ? owner.getYRot() : 0.0F, 0.0F);
        BlockHitResult landing = bomb.inTheWay(top - START_SPEED * CLEAR, level.getMinBuildHeight());
        bomb.target = landing.getType() == HitResult.Type.MISS ? target : landing.getLocation();
        double fall = top - bomb.target.y;
        bomb.fuse = fallTicks > 0 ? fallTicks : fallTicks(fall);
        // (exactly there as the count runs out: a hair off nuclearBombAcceleration, or whatever a set time takes)
        bomb.fallSpeed = Math.min(START_SPEED, fall / bomb.fuse);
        bomb.gathers = 2.0 * (fall - bomb.fallSpeed * bomb.fuse) / ((double) bomb.fuse * bomb.fuse);
        bomb.ownerId = owner != null ? owner.getUUID() : null;
        bomb.entityData.set(DATA_TARGET_Y, (float) bomb.target.y);
        level.addFreshEntity(bomb);
        GodzillaMinusOne.LOGGER.debug("Nuclear bomb dropped on {} by {}", bomb.target, owner);
        return bomb;
    }

    /** The first thing between two heights where it is (blocks, or the surface of water). */
    private BlockHitResult inTheWay(double from, double to) {
        return level().clip(new ClipContext(new Vec3(getX(), from, getZ()), new Vec3(getX(), to, getZ()), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_TARGET_Y, 0.0F);
    }

    public int getFuse() {
        return this.fuse;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientEffects();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        this.fuse--;
        double from = getY();
        double to = from - this.fallSpeed - this.gathers * 0.5;
        this.fallSpeed += this.gathers;
        setDeltaMovement(0.0, to - from, 0.0);
        setPos(getX(), to, getZ());
        if (this.fuse % 20 == 0 && this.fuse > 0) {
            warn(level, this.fuse / 20);
        }
        if (this.tickCount % 10 == 1) {
            soundAlarm(level);
        }
        // it goes off on whatever it comes to on the way down, however fast; with what it was to land on gone, further down
        BlockHitResult hit = this.tickCount > CLEAR ? inTheWay(from, to - 0.05) : null;
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            detonate(level, hit.getLocation());
        } else if (to < level.getMinBuildHeight() - 16.0) {
            silenceAlarm(level);
            discard();
        }
    }

    /** How fast it's falling (blocks a tick). */
    public double fallSpeed() {
        return this.fallSpeed;
    }

    private void warn(ServerLevel level, int seconds) {
        Component message = Component.translatable("message." + GodzillaMinusOne.MODID + ".nuke_incoming", seconds)
                .withStyle(seconds <= 5 ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(this.target.x, player.getY(), this.target.z) < WARN_RADIUS * WARN_RADIUS) {
                player.displayClientMessage(message, true);
            }
        }
    }

    /** The air-raid siren, for everyone who hasn't heard it yet within the warning radius, following them about. */
    private void soundAlarm(ServerLevel level) {
        Holder<SoundEvent> siren = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.NUKE_ALARM.get());
        for (ServerPlayer player : level.players()) {
            if (!this.alarmed.contains(player.getUUID())
                    && player.position().distanceToSqr(this.target.x, player.getY(), this.target.z) < WARN_RADIUS * WARN_RADIUS) {
                this.alarmed.add(player.getUUID());
                player.connection.send(new ClientboundSoundEntityPacket(siren, SoundSource.HOSTILE, player, ALARM_VOLUME, 1.0F,
                        level.getRandom().nextLong()));
            }
        }
    }

    /** The siren stops when the bomb goes off. */
    private void silenceAlarm(ServerLevel level) {
        ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(ModSounds.NUKE_ALARM.getId(), SoundSource.HOSTILE);
        for (ServerPlayer player : level.players()) {
            if (this.alarmed.contains(player.getUUID())) {
                player.connection.send(stop);
            }
        }
    }

    private void detonate(ServerLevel level, Vec3 at) {
        silenceAlarm(level);
        Entity owner = this.ownerId != null ? level.getEntity(this.ownerId) : null;
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.NUCLEAR_BOMB, this, owner);
        Vec3 zero = Blasts.nuclear(level, at, true, source, this, null, Config.ATOMIC_BLAST_CRATER_RADIUS.get() > 0, true, getYRot());
        ModNetwork.sendNear(level, zero, 640.0, new FxPacket(FxPacket.Type.BLACK_RAIN, zero, 150.0F, 20.0F));
        discard();
    }

    /** A red flare marks where it will land; a thin trail of smoke follows it down. */
    private void clientEffects() {
        float targetY = this.entityData.get(DATA_TARGET_Y);
        if (this.tickCount % 6 == 0) {
            level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, getX(), targetY + 0.5, getZ(),
                    0.0, 0.07, 0.0);
        }
        if (this.tickCount % 2 == 0) {
            for (int i = 0; i < 3; i++) {
                level().addParticle(new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.05F), 2.0F),
                        getX() + (this.random.nextDouble() - 0.5) * 1.5, targetY + 0.3 + this.random.nextDouble(),
                        getZ() + (this.random.nextDouble() - 0.5) * 1.5, 0.0, 0.05, 0.0);
            }
        }
        // (all the way along what it's fallen since the last tick: no gaps, however fast)
        double fallen = Math.max(0.0, this.yo - getY());
        for (double up = this.random.nextDouble(); up <= Math.max(0.5, fallen); up++) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 3.2 + up, getZ(), 0.0, 0.02, 0.0);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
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
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.target = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        this.fuse = tag.getInt("Fuse");
        this.fallSpeed = tag.getDouble("FallSpeed");
        this.gathers = tag.getDouble("Gathers");
        this.ownerId = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        this.entityData.set(DATA_TARGET_Y, (float) this.target.y);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("TargetX", this.target.x);
        tag.putDouble("TargetY", this.target.y);
        tag.putDouble("TargetZ", this.target.z);
        tag.putInt("Fuse", this.fuse);
        tag.putDouble("FallSpeed", this.fallSpeed);
        tag.putDouble("Gathers", this.gathers);
        if (this.ownerId != null) {
            tag.putUUID("Owner", this.ownerId);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
