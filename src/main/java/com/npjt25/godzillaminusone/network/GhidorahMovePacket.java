package com.npjt25.godzillaminusone.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to clients: a player playing as King Ghidorah made a move (entity.PlayerGhidorah): what he's doing, to play on
 * their shape ({@code action}: KingGhidorahEntity.ACTION_*; -1, nothing, just the recharge times for the player
 * themselves), and how long until his gravity beams and his lift are ready again (ticks).
 */
public record GhidorahMovePacket(int playerId, int action, int beamCooldown, int liftCooldown) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(playerId);
        buf.writeVarInt(action);
        buf.writeVarInt(beamCooldown);
        buf.writeVarInt(liftCooldown);
    }

    public static GhidorahMovePacket decode(FriendlyByteBuf buf) {
        return new GhidorahMovePacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(GhidorahMovePacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.PlayerGhidorahControls.handle(msg));
    }
}
