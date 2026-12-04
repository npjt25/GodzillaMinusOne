package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Godzilla frozen in a pose from the film's posters, for screenshots and thumbnails. Statues never spawn on their
 * own and have no spawn egg: they're only made with /summon (e.g. {@code /summon godzillaminusone:godzilla_pose_sky_roar}).
 * They do nothing, don't fall and can't be hurt; a new statue turns to face the nearest player (unless the
 * /summon gives it a Rotation). Hit one in creative mode, or /kill it, to remove it.
 */
public class GodzillaStatueEntity extends Entity implements GeoEntity {
    /** What of him is aglow, as when he charges his atomic breath. */
    public enum Glow {
        /** Nothing but his eyes. */
        NONE,
        /** The dorsal plates along his tail (the first to light up). */
        TAIL,
        /** Fully charged: every dorsal plate, and the inside of his mouth. */
        CHARGED
    }

    public enum Stance {
        /** Roaring, one arm flung out, the glowing tail raised high round his side. */
        CHARGING_ROAR("pose_charging_roar", Glow.TAIL),
        /** The tail swung round in front of him, its tip rising. */
        TAIL_WHIP("pose_tail_whip", Glow.NONE),
        /** Roaring up at the sky, arms spread. */
        SKY_ROAR("pose_sky_roar", Glow.NONE),
        /**
         * The 70th anniversary poster: braced and snarling down at you, mouth and plates aglow, one arm reaching
         * forward, the tail rising behind him in a tall J. Best seen from low down in front of him.
         */
        POSTER_SNARL("pose_poster_snarl", Glow.CHARGED),
        /** Turned three-quarters, growling, the tail swept round in front of him in a broad open hook. */
        TAIL_HOOK("pose_tail_hook", Glow.NONE),
        /**
         * Square on, leaning forward, shoulders hunched and the head low between them, snarling; one arm bent with
         * its claw at his chest, the other lower and further out. Best seen from low down, almost straight in front.
         */
        HUNCHED_SNARL("pose_hunched_snarl", Glow.NONE),
        /**
         * Godzilla Minus Zero (his model) and King Ghidorah wrestling (tools/grapple_pose.py; the pose as the mod's owner
         * made it in Blockbench, tools/grapple_pose_blockbench.json): Minus Zero in his pose (GRAPPLE_ROAR's), and King
         * Ghidorah's half of it (KingGhidorahStatueEntity.Stance.GRAPPLE) set in place behind him, wrapped round him, his
         * three heads' beams blazing. He takes King Ghidorah with him when he goes.
         */
        GRAPPLE("pose_grapple", Glow.NONE),
        /** Godzilla Minus Zero on his own, in his pose from the grapple with King Ghidorah (GRAPPLE's). */
        GRAPPLE_ROAR("pose_grapple", Glow.NONE),
        /**
         * The grapple again (GRAPPLE's pose, both of them), with King Ghidorah's beams not firing: his half of it is
         * KingGhidorahStatueEntity.Stance.GRAPPLE2.
         */
        GRAPPLE2("pose_grapple", Glow.NONE);

        public final String id;
        public final Glow glow;
        final RawAnimation animation;

        Stance(String id, Glow glow) {
            this.id = id;
            this.glow = glow;
            this.animation = RawAnimation.begin().thenLoop("animation.gojira." + id);
        }
    }

    /**
     * Where the grapple's King Ghidorah stands from its Minus Zero (blocks: to Minus Zero's left, up, ahead of him) and
     * how he's turned from him (degrees): tools/grapple_pose.py's GHIDORAH_AT and GHIDORAH_YAW, which his pose is
     * worked out for.
     */
    public static final double GRAPPLE_GHIDORAH_LEFT = -3.0;
    public static final double GRAPPLE_GHIDORAH_UP = 0.0;
    public static final double GRAPPLE_GHIDORAH_AHEAD = -14.0;
    public static final float GRAPPLE_GHIDORAH_YAW = -12.0F;

    /** Where the grapple's King Ghidorah stands, for a Minus Zero at {@code at} facing {@code yaw}. */
    public static net.minecraft.world.phys.Vec3 grappleGhidorahAt(net.minecraft.world.phys.Vec3 at, float yaw) {
        double a = Math.toRadians(yaw);
        double x = GRAPPLE_GHIDORAH_LEFT;
        double z = GRAPPLE_GHIDORAH_AHEAD;
        return at.add(x * Math.cos(a) - z * Math.sin(a), GRAPPLE_GHIDORAH_UP, x * Math.sin(a) + z * Math.cos(a));
    }

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Stance stance;
    private boolean placed;
    /** The grapple's King Ghidorah, once he's set him in place. */
    @org.jetbrains.annotations.Nullable
    private java.util.UUID partner;

    public GodzillaStatueEntity(EntityType<? extends GodzillaStatueEntity> type, Level level, Stance stance) {
        super(type, level);
        this.stance = stance;
        this.noPhysics = true;
        this.noCulling = true;
        setNoGravity(true);
    }

    public Stance getStance() {
        return this.stance;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.placed && !level().isClientSide) {
            this.placed = true;
            Player player = level().getNearestPlayer(this, 128.0);
            if (player != null) {
                float yaw = (float) (Mth.atan2(player.getZ() - getZ(), player.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
                setYRot(yaw);
                this.yRotO = yaw;
            }
        }
        if ((this.stance == Stance.GRAPPLE || this.stance == Stance.GRAPPLE2) && this.partner == null && !level().isClientSide) {
            // his half of the grapple's King Ghidorah, set in place behind him (firing his beams, or not)
            KingGhidorahStatueEntity ghidorah = (this.stance == Stance.GRAPPLE2
                    ? com.npjt25.godzillaminusone.registry.ModEntities.KING_GHIDORAH_POSE_GRAPPLE2
                    : com.npjt25.godzillaminusone.registry.ModEntities.KING_GHIDORAH_POSE_GRAPPLE).get().create(level());
            if (ghidorah != null) {
                net.minecraft.world.phys.Vec3 at = grappleGhidorahAt(position(), getYRot());
                float yaw = getYRot() + GRAPPLE_GHIDORAH_YAW;
                ghidorah.moveTo(at.x, at.y, at.z, yaw, 0.0F);
                ghidorah.setYHeadRot(yaw);
                ghidorah.setPartner(getUUID());
                level().addFreshEntity(ghidorah);
                this.partner = ghidorah.getUUID();
            }
        }
    }

    /** The grapple's King Ghidorah, once he's been set in place (game tests). */
    @org.jetbrains.annotations.Nullable
    public java.util.UUID getPartner() {
        return this.partner;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isRemoved() && source.getEntity() instanceof Player player && player.getAbilities().instabuild) {
            if (this.partner != null && ((net.minecraft.server.level.ServerLevel) level()).getEntity(this.partner) instanceof KingGhidorahStatueEntity ghidorah) {
                ghidorah.discard();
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
