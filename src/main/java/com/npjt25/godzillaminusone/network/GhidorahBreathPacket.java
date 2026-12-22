package com.npjt25.godzillaminusone.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server to clients: a player playing as G-Ghidorah at his triple atomic breath (entity.PlayerGhidorah): what he's at
 * ({@code action}: GGhidorahEntity.ACTION_G_CHARGE, _FIRE or _RECOVER; -1: nothing, just his recharge), how long each
 * part lasts (the server's config, ticks), whether his beams are unstable, how long till it's ready again, and where
 * his three beams end (by Head ordinal; sent every tick they're out, so they're drawn where they burn).
 */
public record GhidorahBreathPacket(int playerId, int action, int charge, int fire, int recover, boolean unstable, int cooldown,
                                   Vec3 middle, Vec3 right, Vec3 left) {
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(playerId);
        buf.writeVarInt(action);
        buf.writeVarInt(charge);
        buf.writeVarInt(fire);
        buf.writeVarInt(recover);
        buf.writeBoolean(unstable);
        buf.writeVarInt(cooldown);
        write(buf, middle);
        write(buf, right);
        write(buf, left);
    }

    public static GhidorahBreathPacket decode(FriendlyByteBuf buf) {
        return new GhidorahBreathPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readVarInt(), read(buf), read(buf), read(buf));
    }

    private static void write(FriendlyByteBuf buf, Vec3 v) {
        buf.writeFloat((float) v.x);
        buf.writeFloat((float) v.y);
        buf.writeFloat((float) v.z);
    }

    private static Vec3 read(FriendlyByteBuf buf) {
        return new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(GhidorahBreathPacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.PlayerGhidorahControls.handle(msg));
    }
}
