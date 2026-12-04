package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * King Ghidorah frozen in a pose, as the Godzilla statues (GodzillaStatueEntity): /summon only, no egg, no spawns; it
 * does nothing, doesn't fall and can't be hurt; a new one turns to face the nearest player (unless the /summon gives it
 * a Rotation). Hit one in creative mode, or /kill it, to remove it.
 * <ul>
 *   <li>{@link Stance#AIR_ATTACK}: hovering in an aggressive aerial attack (tools/make_ghidorah.py's statue_air_attack),
 *   his right head (on your left) firing a gravity beam (client.render.KingGhidorahStatueRenderer draws it).</li>
 *   <li>{@link Stance#GRAPPLE}: his pose from the grapple with Godzilla Minus Zero (tools/grapple_pose.py): his body
 *   low, his wings spread high and wide, his tails coiled forward, his three heads in a broad upside-down triangle,
 *   each firing its gravity beam (the renderer draws them): the upper left level to the right, the upper right
 *   diagonally down to the left across it, the lower one straight to the left. On his own (/summon
 *   king_ghidorah_pose_grapple), or set in place behind the grapple's Minus Zero statue
 *   (GodzillaStatueEntity.Stance.GRAPPLE), wrapped round him, and gone with him.</li>
 * </ul>
 */
public class KingGhidorahStatueEntity extends Entity implements GeoEntity {
    public enum Stance {
        AIR_ATTACK("pose_air_attack"),
        GRAPPLE("pose_grapple");

        public final String id;
        final RawAnimation animation;

        Stance(String id) {
            this.id = id;
            this.animation = RawAnimation.begin().thenLoop("animation.king_ghidorah." + id);
        }
    }

    /** How long his Minus Zero can be missing (ticks) before he goes too (on loading, the two may come a little apart). */
    private static final int ALONE_TICKS = 40;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Stance stance;
    private boolean placed;
    /** The grapple's Minus Zero statue he's set beside, if he's half of one. */
    @Nullable
    private UUID partner;
    private int alone;

    public KingGhidorahStatueEntity(EntityType<? extends KingGhidorahStatueEntity> type, Level level, Stance stance) {
        super(type, level);
        this.stance = stance;
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
    }

    public Stance getStance() {
        return this.stance;
    }

    /** Set beside the grapple's Minus Zero statue {@code partner} (placed as it puts him: no turning to face you). */
    public void setPartner(UUID partner) {
        this.partner = partner;
        this.placed = true;
    }

    @Nullable
    public UUID getPartner() {
        return this.partner;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (!this.placed) {
            this.placed = true;
            Player player = level().getNearestPlayer(this, 128.0);
            if (player != null) {
                float yaw = (float) (Mth.atan2(player.getZ() - getZ(), player.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
                setYRot(yaw);
                this.yRotO = yaw;
            }
        }
        if (this.partner != null) {
            // half of a grapple: gone with his Minus Zero
            this.alone = ((ServerLevel) level()).getEntity(this.partner) == null ? this.alone + 1 : 0;
            if (this.alone > ALONE_TICKS) {
                discard();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRemoved() && source.getEntity() instanceof Player player && player.getAbilities().instabuild) {
            if (this.partner != null && ((ServerLevel) level()).getEntity(this.partner) instanceof GodzillaStatueEntity zero) {
                zero.discard();
            }
            discard();
            return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        // a /summon that sets its Rotation keeps it
        this.placed = tag.getBoolean("Placed") || tag.contains("Rotation");
        this.partner = tag.hasUUID("Partner") ? tag.getUUID("Partner") : null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Placed", this.placed);
        if (this.partner != null) {
            tag.putUUID("Partner", this.partner);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pose", 0, state -> state.setAndContinue(this.stance.animation)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
