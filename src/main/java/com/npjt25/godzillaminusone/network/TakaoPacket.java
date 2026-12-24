package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.entity.TakaoEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * What someone on (or beside) a Takao orders, as they press its key: heeded only from whoever has that to order
 * (TakaoEntity#order). Her rudder isn't among them: that's the walking keys, which the game sends itself.
 *
 * @param arg which way or which one ({@link Action})
 * @param at  a place: in the world ({@link Action#AIM}), or on her ({@link Action#DECK})
 */
public record TakaoPacket(int entityId, Action action, int arg, Vec3 at) {
    public enum Action {
        /** Come aboard and take a seat. */
        BOARD,
        /** Struck, crouching: back into her item. */
        STRIKE,
        /** Where on her decks I'm standing (at: on her), every other tick while I am. */
        DECK,
        /** arg: one up (1), one down (-1), or all stop (0). */
        THROTTLE,
        ENGINES,
        ANCHOR,
        HORN,
        /** On to the next targeting mode. */
        MODE,
        /** Point the turrets of arg (a bit each) at at. */
        AIM,
        /** Fire the turrets of arg (a bit each) that bear. */
        FIRE,
        BROADSIDE,
        /** arg: which seat; less than 0, the next free one. */
        SEAT,
        /** Use the spawn egg in hand arg (InteractionHand) at at, a place on her. */
        EGG
    }

    public TakaoPacket(TakaoEntity ship, Action action) {
        this(ship, action, 0);
    }

    public TakaoPacket(TakaoEntity ship, Action action, int arg) {
        this(ship.getId(), action, arg, Vec3.ZERO);
    }

    public TakaoPacket(TakaoEntity ship, Action action, int arg, Vec3 at) {
        this(ship.getId(), action, arg, at);
    }

    private boolean hasPlace() {
        return action == Action.DECK || action == Action.AIM || action == Action.EGG;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeEnum(action);
        buf.writeVarInt(arg);
        if (hasPlace()) {
            buf.writeDouble(at.x);
            buf.writeDouble(at.y);
            buf.writeDouble(at.z);
        }
    }

    public static TakaoPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        Action action = buf.readEnum(Action.class);
        int arg = buf.readVarInt();
        boolean place = action == Action.DECK || action == Action.AIM || action == Action.EGG;
        return new TakaoPacket(id, action, arg, place ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : Vec3.ZERO);
    }

    public static void handle(TakaoPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.isAlive() && player.level().getEntity(msg.entityId()) instanceof TakaoEntity ship) {
            ship.order(player, msg);
        }
    }
}
