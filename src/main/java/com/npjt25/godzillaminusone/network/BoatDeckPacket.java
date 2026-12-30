package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.entity.BoatDecks;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Who's standing where on a Shinsei Maru's decks (to starboard, up, forward: entity.BoatDecks), by entity id: from a
 * player's client, itself, every other tick while it is; from the server, everyone, every tick.
 */
public record BoatDeckPacket(int boat, Map<Integer, Vec3> aboard) {
    private static final int MOST = 256;

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(boat);
        buf.writeVarInt(Math.min(MOST, aboard.size()));
        aboard.entrySet().stream().limit(MOST).forEach(e -> {
            buf.writeVarInt(e.getKey());
            buf.writeFloat((float) e.getValue().x);
            buf.writeFloat((float) e.getValue().y);
            buf.writeFloat((float) e.getValue().z);
        });
    }

    public static BoatDeckPacket decode(FriendlyByteBuf buf) {
        int boat = buf.readVarInt();
        int n = Math.min(MOST, buf.readVarInt());
        Map<Integer, Vec3> aboard = new HashMap<>();
        for (int i = 0; i < n; i++) {
            aboard.put(buf.readVarInt(), new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        return new BoatDeckPacket(boat, aboard);
    }

    public static void handle(BoatDeckPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer player = ctx.get().getSender();
        if (player == null) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.ShinseiMaruControls.told(msg));
        } else if (msg.aboard.get(player.getId()) != null && player.level().getEntity(msg.boat) instanceof ShinseiMaruEntity boat) {
            BoatDecks.standing(boat, player, msg.aboard.get(player.getId()));
        }
    }
}
