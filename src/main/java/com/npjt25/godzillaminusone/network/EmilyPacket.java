package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.entity.EmilyEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * An Emily's pilot starts or stops looking about freely (Left Control): sent only as it changes. (Their keys and look the
 * game sends itself, as any passenger's.) Only heeded from her pilot: EmilyEntity#setFreeLook.
 */
public record EmilyPacket(int entityId, boolean freeLook) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeBoolean(freeLook);
    }

    public static EmilyPacket decode(FriendlyByteBuf buf) {
        return new EmilyPacket(buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(EmilyPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player != null && player.getVehicle() instanceof EmilyEntity plane && plane.getId() == msg.entityId()) {
            plane.setFreeLook(player, msg.freeLook());
        }
    }
}
