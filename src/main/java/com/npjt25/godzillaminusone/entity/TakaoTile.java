package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.TakaoPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * One block's breadth of the Takao, from the bottom of what's solid there to the top: a piece of a deck, a wall or a gun
 * house. It's in no world: {@link TakaoDecks} puts it before whoever asks what's near them, to stand on, walk into, click
 * or shoot, where she is right then.
 */
public class TakaoTile extends PartEntity<TakaoEntity> {
    TakaoTile(TakaoEntity ship) {
        super(ship);
        setId(ship.getId());
        this.noPhysics = true;
    }

    void put(AABB box) {
        setPosRaw((box.minX + box.maxX) * 0.5, box.minY, (box.minZ + box.maxZ) * 0.5);
        setBoundingBox(box);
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
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !getParent().isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;                // (they're counted once, against all of her: TakaoDecks#onExplosion)
    }

    /** (An arrow, a bullet: it stops there, and that's all it does to her.) */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return true;
    }

    @Override
    public void kill() {
    }

    @Override
    public void setSecondsOnFire(int seconds) {
    }

    /** Right-clicked: come aboard. (Asked of the server by hand: she's hit where she's drawn, far from where the game thinks she is.) */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || player.isPassenger() || getParent().isDoomed()) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide && hand == InteractionHand.MAIN_HAND) {
            ModNetwork.CHANNEL.sendToServer(new TakaoPacket(getParent(), TakaoPacket.Action.BOARD));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean skipAttackInteraction(Entity by) {
        if (level().isClientSide && by instanceof Player player && player.isSecondaryUseActive()) {
            ModNetwork.CHANNEL.sendToServer(new TakaoPacket(getParent(), TakaoPacket.Action.STRIKE));
        }
        return true;
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        throw new UnsupportedOperationException();
    }
}
