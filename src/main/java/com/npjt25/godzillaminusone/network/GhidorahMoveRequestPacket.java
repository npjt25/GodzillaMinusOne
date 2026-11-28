package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.entity.PlayerGhidorah;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** A player playing as King Ghidorah, client to server: one of his moves (client.PlayerGhidorahControls). */
public record GhidorahMoveRequestPacket(int move) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(move);
    }

    public static GhidorahMoveRequestPacket decode(FriendlyByteBuf buf) {
        return new GhidorahMoveRequestPacket(buf.readVarInt());
    }

    public static void handle(GhidorahMoveRequestPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        PlayerGhidorah.Move[] moves = PlayerGhidorah.Move.values();
        if (player != null && msg.move() >= 0 && msg.move() < moves.length) {
            PlayerGhidorah.use(player, moves[msg.move()]);
        }
    }
}
