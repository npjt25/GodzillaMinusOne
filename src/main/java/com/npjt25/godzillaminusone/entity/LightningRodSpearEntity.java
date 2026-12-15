package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A thrown Lightning Rod Spear (item.LightningRodSpearItem): it flies point first, and what it does when it strikes is
 * its own (not an arrow's hit, which Ghidorah shrugs off once it's been brought down): striking Ghidorah, it executes it
 * if it's (still, as it strikes) at half its health or below (GhidorahEntity.spearHit), else glances off; striking
 * anything else, it wounds it as a trident would. Wherever it first lands (a creature, the ground, a wall), lightning
 * strikes it there: a real bolt, which it draws as a lightning rod does and which (like fire) does it no harm. Then it
 * drops: off a creature, or down out of a wall or ceiling it stuck in, to the ground below (in the ground, it stays
 * where it stuck); and lies there until it's picked up again (it never despawns): a miss loses nothing.
 */
public class LightningRodSpearEntity extends AbstractArrow {
    private static final float DAMAGE = 8.0F;
    /**
     * How far below it to look for what it might strike: the game files each creature under where its feet are, and
     * looks only round the spear for them, so a creature as tall as Ghidorah (46 blocks) would be missed anywhere but
     * its feet. (What it strikes is still only what its path meets.)
     */
    public static final double TALL = 96.0;
    /**
     * And how far round it: the game finds creatures by where they stand, within 2 blocks of where it looks, so one as
     * wide as Ghidorah (24 blocks) whose middle stood in the next 16 blocks over would be missed striking its side.
     */
    public static final double WIDE = 16.0;

    /** How long it stays stuck in a wall or ceiling, the lightning striking it there, before it drops (ticks). */
    public static final int DROP_TICKS = 12;

    private ItemStack spear = new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get());
    private boolean struck;
    /** Whether it executed a Ghidorah (game tests). */
    private boolean executed;
    /** Where lightning struck it (where it first landed), or null if it hasn't yet. */
    @Nullable
    private Vec3 lightningAt;
    /** Ticks until it drops out of the wall or ceiling it's stuck in (0: it isn't to), and the face it's stuck in. */
    private int dropIn;
    private Direction stuckIn = Direction.DOWN;

    public LightningRodSpearEntity(EntityType<? extends LightningRodSpearEntity> type, Level level) {
        super(type, level);
    }

    public LightningRodSpearEntity(Level level, LivingEntity thrower, ItemStack stack) {
        super(ModEntities.LIGHTNING_ROD_SPEAR.get(), thrower, level);
        this.spear = stack.copy();
        this.spear.setCount(1);
    }

    public boolean hasExecuted() {
        return this.executed;
    }

    /** Where lightning struck it, as it first landed (null: it hasn't landed yet). */
    @Nullable
    public Vec3 lightningAt() {
        return this.lightningAt;
    }

    /** Whether it lies in (or on) the ground, to be picked up. */
    public boolean isLanded() {
        return this.inGround;
    }

    @Override
    protected ItemStack getPickupItem() {
        return this.spear.copy();
    }

    @Nullable
    @Override
    protected EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        if (this.struck) {
            return null;
        }
        return net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level(), this, from, to,
                getBoundingBox().expandTowards(getDeltaMovement()).inflate(WIDE, 1.0, WIDE).expandTowards(0.0, -TALL, 0.0), this::canHitEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity thrower = getOwner();
        this.struck = true;
        SoundEvent sound = SoundEvents.TRIDENT_HIT;
        if (target instanceof GhidorahEntity ghidorah) {
            // (checked again as it strikes: it may have healed since it was thrown)
            if (ghidorah.spearHit(this, thrower)) {
                this.executed = true;
                sound = SoundEvents.TRIDENT_THUNDER;
            } else {
                sound = SoundEvents.TRIDENT_HIT_GROUND;
            }
        } else if (target != thrower) {
            target.hurt(ModDamageTypes.source(level(), ModDamageTypes.LIGHTNING_ROD_SPEAR, this, thrower == null ? this : thrower), DAMAGE);
        }
        // it drops away from what it struck, to be picked up again; lightning strikes it there
        setDeltaMovement(getDeltaMovement().multiply(-0.01, -0.1, -0.01));
        playSound(sound, 1.0F, 1.0F);
        callLightning(result.getLocation());
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!level().isClientSide && this.lightningAt == null && result.getDirection() != Direction.UP) {
            this.dropIn = DROP_TICKS;   // (in a wall or a ceiling: it drops once the lightning has struck it)
            this.stuckIn = result.getDirection();
        }
        callLightning(result.getLocation());
    }

    /**
     * Lightning strikes it where it lands ({@code at}: where it meets what it hit; it's moved there by the end of the
     * tick): once, where it first lands (the bolt is its thrower's doing).
     */
    private void callLightning(Vec3 at) {
        if (this.lightningAt != null || !(level() instanceof ServerLevel level)) {
            return;
        }
        this.lightningAt = at;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(this.lightningAt.x, this.lightningAt.y, this.lightningAt.z);
        if (getOwner() instanceof ServerPlayer player) {
            bolt.setCause(player);
        }
        level.addFreshEntity(bolt);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && this.dropIn > 0 && --this.dropIn == 0 && this.inGround) {
            // out of the wall or ceiling, down to the ground below, to be picked up (a little clear of it first, and
            // told to the players about at once: they then see it fall too)
            setPos(position().add(Vec3.atLowerCornerOf(this.stuckIn.getNormal()).scale(0.2)));
            this.inGround = false;
            setDeltaMovement(0.0, -0.05, 0.0);
            this.hasImpulse = true;
        }
    }

    /** It's a lightning rod: the lightning it draws does it no harm (and sets it on no fire). */
    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
    }

    @Override
    protected boolean tryPickup(Player player) {
        return super.tryPickup(player) || isNoPhysics() && ownedBy(player) && player.getInventory().add(getPickupItem());
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    public void playerTouch(Player player) {
        if (ownedBy(player) || getOwner() == null) {
            super.playerTouch(player);
        }
    }

    /** It lies where it fell until it's picked up (thrown from creative mode, it goes as an arrow does). */
    @Override
    protected void tickDespawn() {
        if (this.pickup != Pickup.ALLOWED) {
            super.tickDespawn();
        }
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Spear", this.spear.save(new CompoundTag()));
        tag.putBoolean("Struck", this.struck);
        if (this.lightningAt != null) {
            tag.putDouble("LightningX", this.lightningAt.x);
            tag.putDouble("LightningY", this.lightningAt.y);
            tag.putDouble("LightningZ", this.lightningAt.z);
        }
        tag.putInt("DropIn", this.dropIn);
        tag.putInt("StuckIn", this.stuckIn.get3DDataValue());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Spear", 10)) {
            this.spear = ItemStack.of(tag.getCompound("Spear"));
        }
        this.struck = tag.getBoolean("Struck");
        if (tag.contains("LightningY")) {
            this.lightningAt = new Vec3(tag.getDouble("LightningX"), tag.getDouble("LightningY"), tag.getDouble("LightningZ"));
        }
        this.dropIn = tag.getInt("DropIn");
        this.stuckIn = Direction.from3DDataValue(tag.getInt("StuckIn"));
    }
}
