package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A thrown Lightning Rod Spear (item.LightningRodSpearItem): it flies point first, and what it does when it strikes is
 * its own (not an arrow's hit, which Ghidorah shrugs off once it's been brought down): striking Ghidorah, it executes it
 * if it's (still, as it strikes) below half its health (GhidorahEntity.spearHit), else glances off; striking anything
 * else, it wounds it as a trident would. Then it drops, and lies where it fell until it's picked up again (it never
 * despawns): a miss loses nothing.
 */
public class LightningRodSpearEntity extends AbstractArrow {
    private static final float DAMAGE = 8.0F;
    /**
     * How far below it to look for what it might strike: the game files each creature under where its feet are, and
     * looks only round the spear for them, so a creature as tall as Ghidorah (46 blocks) would be missed anywhere but
     * its feet. (What it strikes is still only what its path meets.)
     */
    public static final double TALL = 96.0;

    private ItemStack spear = new ItemStack(ModItems.LIGHTNING_ROD_SPEAR.get());
    private boolean struck;
    /** Whether it executed a Ghidorah (game tests). */
    private boolean executed;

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
                getBoundingBox().expandTowards(getDeltaMovement()).inflate(1.0).expandTowards(0.0, -TALL, 0.0), this::canHitEntity);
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
        // it drops away from what it struck, to be picked up again
        setDeltaMovement(getDeltaMovement().multiply(-0.01, -0.1, -0.01));
        playSound(sound, 1.0F, 1.0F);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Spear", 10)) {
            this.spear = ItemStack.of(tag.getCompound("Spear"));
        }
        this.struck = tag.getBoolean("Struck");
    }
}
