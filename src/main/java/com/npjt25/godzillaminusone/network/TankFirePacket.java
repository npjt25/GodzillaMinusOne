package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.entity.TankEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Driver's client to server: "fire the main gun" (sent while right-click is held: client.TankControls; the tank reloads). */
public record TankFirePacket(int entityId) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
    }

    public static TankFirePacket decode(FriendlyByteBuf buf) {
        return new TankFirePacket(buf.readVarInt());
    }

    public static void handle(TankFirePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.getVehicle() instanceof TankEntity tank && tank.getId() == msg.entityId()
                && tank.getControllingPassenger() == player) {
            tank.fire(player);
        }
    }
}
