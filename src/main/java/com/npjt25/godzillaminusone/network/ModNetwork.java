package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class ModNetwork {
    private static final String VERSION = "13";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            GodzillaMinusOne.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(FxPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FxPacket::encode).decoder(FxPacket::decode).consumerMainThread(FxPacket::handle).add();
        CHANNEL.messageBuilder(CameraPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CameraPacket::encode).decoder(CameraPacket::decode).consumerMainThread(CameraPacket::handle).add();
        CHANNEL.messageBuilder(ShindenCrashPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShindenCrashPacket::encode).decoder(ShindenCrashPacket::decode).consumerMainThread(ShindenCrashPacket::handle).add();
        CHANNEL.messageBuilder(ShindenFirePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShindenFirePacket::encode).decoder(ShindenFirePacket::decode).consumerMainThread(ShindenFirePacket::handle).add();
        CHANNEL.messageBuilder(ShinseiMaruPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShinseiMaruPacket::encode).decoder(ShinseiMaruPacket::decode).consumerMainThread(ShinseiMaruPacket::handle).add();
        CHANNEL.messageBuilder(SearchlightPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SearchlightPacket::encode).decoder(SearchlightPacket::decode).consumerMainThread(SearchlightPacket::handle).add();
        CHANNEL.messageBuilder(GodzillaMoveRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GodzillaMoveRequestPacket::encode).decoder(GodzillaMoveRequestPacket::decode)
                .consumerMainThread(GodzillaMoveRequestPacket::handle).add();
        CHANNEL.messageBuilder(GodzillaMovePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GodzillaMovePacket::encode).decoder(GodzillaMovePacket::decode).consumerMainThread(GodzillaMovePacket::handle).add();
        CHANNEL.messageBuilder(OdoMoveRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OdoMoveRequestPacket::encode).decoder(OdoMoveRequestPacket::decode).consumerMainThread(OdoMoveRequestPacket::handle).add();
        CHANNEL.messageBuilder(ShapeAnimPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShapeAnimPacket::encode).decoder(ShapeAnimPacket::decode).consumerMainThread(ShapeAnimPacket::handle).add();
        CHANNEL.messageBuilder(GodzillaStridePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GodzillaStridePacket::encode).decoder(GodzillaStridePacket::decode)
                .consumerMainThread(GodzillaStridePacket::handle).add();
        CHANNEL.messageBuilder(GhidorahWeatherPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GhidorahWeatherPacket::encode).decoder(GhidorahWeatherPacket::decode)
                .consumerMainThread(GhidorahWeatherPacket::handle).add();
        CHANNEL.messageBuilder(GhidorahMoveRequestPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GhidorahMoveRequestPacket::encode).decoder(GhidorahMoveRequestPacket::decode)
                .consumerMainThread(GhidorahMoveRequestPacket::handle).add();
        CHANNEL.messageBuilder(GhidorahMovePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GhidorahMovePacket::encode).decoder(GhidorahMovePacket::decode).consumerMainThread(GhidorahMovePacket::handle).add();
        CHANNEL.messageBuilder(TankFirePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TankFirePacket::encode).decoder(TankFirePacket::decode).consumerMainThread(TankFirePacket::handle).add();
        CHANNEL.messageBuilder(GhidorahBreathPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(GhidorahBreathPacket::encode).decoder(GhidorahBreathPacket::decode)
                .consumerMainThread(GhidorahBreathPacket::handle).add();
        CHANNEL.messageBuilder(EmilyPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(EmilyPacket::encode).decoder(EmilyPacket::decode).consumerMainThread(EmilyPacket::handle).add();
        CHANNEL.messageBuilder(TakaoPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TakaoPacket::encode).decoder(TakaoPacket::decode).consumerMainThread(TakaoPacket::handle).add();
        // (on the network's own thread: whatever comes next is read with these)
        CHANNEL.messageBuilder(RegistryNumbersPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RegistryNumbersPacket::encode).decoder(RegistryNumbersPacket::decode)
                .consumerNetworkThread((BiConsumer<RegistryNumbersPacket, Supplier<NetworkEvent.Context>>) RegistryNumbersPacket::handle).add();
        CHANNEL.messageBuilder(StormPacket.State.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StormPacket.State::encode).decoder(StormPacket.State::decode).consumerMainThread(StormPacket.State::handle).add();
        CHANNEL.messageBuilder(StormPacket.Move.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StormPacket.Move::encode).decoder(StormPacket.Move::decode).consumerMainThread(StormPacket.Move::handle).add();
        CHANNEL.messageBuilder(StormPacket.Bolt.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StormPacket.Bolt::encode).decoder(StormPacket.Bolt::decode).consumerMainThread(StormPacket.Bolt::handle).add();
        CHANNEL.messageBuilder(StormPacket.Debug.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StormPacket.Debug::encode).decoder(StormPacket.Debug::decode).consumerMainThread(StormPacket.Debug::handle).add();
        CHANNEL.messageBuilder(BoatDeckPacket.class, id++)      // (either way)
                .encoder(BoatDeckPacket::encode).decoder(BoatDeckPacket::decode).consumerMainThread(BoatDeckPacket::handle).add();
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** Sends to every player within {@code radius} blocks of {@code pos} in the same dimension. */
    public static void sendNear(ServerLevel level, Vec3 pos, double radius, Object message) {
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(pos.x, pos.y, pos.z, radius, level.dimension())), message);
    }

    /** Camera shake for every player within {@code radius}; strength fades out towards the edge. */
    public static void shake(ServerLevel level, Vec3 pos, double radius, float intensity, float seconds) {
        for (ServerPlayer player : level.players()) {
            double dist = player.position().distanceTo(pos);
            if (dist <= radius) {
                float falloff = (float) (1.0 - 0.6 * dist / radius);
                send(player, CameraPacket.shake(intensity * falloff, seconds));
            }
        }
    }

    /** As above, from the Takao: her guns, or what's done to her. */
    public static void shakeFromTakao(ServerLevel level, Vec3 pos, double radius, float intensity, float seconds) {
        for (ServerPlayer player : level.players()) {
            double dist = player.position().distanceTo(pos);
            if (dist <= radius) {
                send(player, CameraPacket.fromTakao(intensity * (float) (1.0 - 0.6 * dist / radius), seconds));
            }
        }
    }

    /**
     * A shake felt only by those standing on the ground (or on what stands on it: a boat, a tank) within {@code radius}:
     * not by anyone flying (creative flight, an elytra, a plane in the air) or otherwise up in the air.
     */
    public static void shakeGrounded(ServerLevel level, Vec3 pos, double radius, float intensity, float seconds) {
        for (ServerPlayer player : level.players()) {
            double dist = player.position().distanceTo(pos);
            if (dist <= radius && onTheGround(player)) {
                float falloff = (float) (1.0 - 0.6 * dist / radius);
                send(player, CameraPacket.shake(intensity * falloff, seconds));
            }
        }
    }

    /** Whether {@code player} is on the ground: not flying, not gliding, and their feet (or what carries them) on or just over it. */
    public static boolean onTheGround(net.minecraft.world.entity.player.Player player) {
        if (player.isSpectator() || player.getAbilities().flying || player.isFallFlying()) {
            return false;
        }
        net.minecraft.world.entity.Entity body = player.getRootVehicle();
        if (body.onGround() || body.isInWater()) {
            return true;
        }
        // (a hop, a step down: solid ground within a block and a half under their feet)
        net.minecraft.world.phys.AABB below = body.getBoundingBox().move(0.0, -1.5, 0.0).setMaxY(body.getY());
        return !body.level().noCollision(body, below);
    }

    /** Blurred vision for every player within {@code radius}; weaker towards the edge. */
    public static void blur(ServerLevel level, Vec3 pos, double radius, float strength, float in, float hold, float out) {
        for (ServerPlayer player : level.players()) {
            double dist = player.position().distanceTo(pos);
            if (dist <= radius) {
                float falloff = (float) (1.0 - 0.5 * dist / radius);
                send(player, CameraPacket.blur(strength * falloff, in, hold, out));
            }
        }
    }

    private ModNetwork() {
    }
}
