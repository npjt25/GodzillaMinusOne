package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * One section of the Shinsei Maru's hull and decks (like the ender dragon's parts): a solid box the crew can walk and
 * stand on, kept in place along her as she moves and turns. Hits and clicks on it go to the boat; a click on a section
 * astern takes the gunner's seat (ShinseiMaruEntity#interactFromPart).
 */
public class ShinseiMaruPart extends PartEntity<ShinseiMaruEntity> {
    /** Where it sits on her: blocks to starboard (0: on her centreline) and forward of her middle. */
    final double side;
    final double forward;
    /** The heights above her keel of its underside, and of its top (the deck or roof there). */
    final double bottom;
    final double top;
    /** How far it goes to each side of there, athwart her and fore and aft. */
    final double halfSide;
    final double halfForward;
    private final EntityDimensions size;

    public ShinseiMaruPart(ShinseiMaruEntity boat, double side, double forward, double halfSide, double halfForward, double bottom, double top) {
        super(boat);
        this.side = side;
        this.forward = forward;
        this.halfSide = halfSide;
        this.halfForward = halfForward;
        this.bottom = bottom;
        this.top = top;
        this.size = EntityDimensions.scalable((float) (2.0 * Math.max(halfSide, halfForward)), (float) (top - bottom));
        refreshDimensions();
    }

    /**
     * Puts it in its place on her as she lies in {@code pose}: the box round it, however she's heading (so no two ever
     * come apart as she turns), its top the height of its deck at {@code by}, a place on her: the deck slopes as she
     * pitches and rolls, a box can't, and whoever's there is to stand on the deck and not on steps in it. Null: at its
     * own middle.
     */
    void lay(TakaoPose pose, @Nullable Vec3 by) {
        Vec3 at = pose.at(this.side, this.top, this.forward);
        double low = pose.at(this.side, this.bottom, this.forward).y;
        double high = by == null ? at.y : pose.at(by.x, this.top, by.z).y;
        double sin = Math.abs(Math.sin(Math.toRadians(pose.yaw())));
        double cos = Math.abs(Math.cos(Math.toRadians(pose.yaw())));
        double x = this.halfSide * cos + this.halfForward * sin;
        double z = this.halfSide * sin + this.halfForward * cos;
        setPosRaw(at.x, Math.min(low, high - 0.1), at.z);
        setBoundingBox(new AABB(at.x - x, Math.min(low, high - 0.1), at.z - z, at.x + x, high, at.z + z));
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
        return !rail() && !getParent().isRemoved(); // (clicks and shots go between the rails)
    }

    /** A length of the railing round her roof: stops whoever's up there walking off it, and nothing else. */
    boolean rail() {
        return this.bottom >= ShinseiMaruEntity.ROOF;
    }

    /**
     * Not by a player on the server: their own client has walked them clear of her where it has her, and she's not quite
     * there for the server (entity.BoatDecks). Nor by a dropped item: overlapping one of these boxes, bigger than its tile
     * as she heads across the grid, it would stop colliding with anything and slide off; BoatDecks keeps it on her decks.
     */
    @Override
    public boolean canBeCollidedWith() {
        return !(getParent().laidFor instanceof ServerPlayer || getParent().laidFor instanceof ItemEntity)
                && (!rail() || getParent().railed);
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
        return getParent().interactFromPart(this, player, hand);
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
