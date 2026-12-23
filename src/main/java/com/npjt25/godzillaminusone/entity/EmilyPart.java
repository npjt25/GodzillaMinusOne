package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/** One section of the Emily (a length of her hull, wing or tail): what's clicked, shot and hit; it all goes to her. */
public class EmilyPart extends PartEntity<EmilyEntity> {
    /** Where the middle of it is on her: to starboard, up, forward (blocks). */
    private final Vec3 middle;
    private final EntityDimensions size;

    EmilyPart(EmilyEntity plane, double side, double up, double forward, float width, float height) {
        super(plane);
        this.middle = new Vec3(side, up, forward);
        this.size = EntityDimensions.scalable(width, height);
        refreshDimensions();
    }

    /** Its size and place on a plane at {@code base}, turned to {@code yaw}, pitched and leaning so (the plane need not be there). */
    record Spec(double side, double up, double forward, float width, float height) {
        AABB box(Vec3 base, float yaw, double pitch, double bank) {
            Vec3 at = EmilyEntity.at(new Vec3(this.side, this.up, this.forward), base, yaw, pitch, bank);
            return AABB.ofSize(at, this.width, this.height, this.width);
        }
    }

    /** Puts it back in its place on her. */
    void follow() {
        Vec3 at = getParent().at(this.middle);
        this.xo = getX();
        this.yo = getY();
        this.zo = getZ();
        setPos(at.x, at.y - this.size.height * 0.5, at.z);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.size;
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
    public boolean isPickable() {
        return !getParent().isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && getParent().hurt(source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return getParent().interact(player, hand);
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
