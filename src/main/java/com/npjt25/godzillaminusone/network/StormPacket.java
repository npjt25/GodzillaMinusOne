package com.npjt25.godzillaminusone.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Server to client: King Ghidorah's storms (storm.Storm). Never their clouds: those come out of the storm's seed. */
public final class StormPacket {
    /** All there is to know of one: as it comes into sight, and whenever more than where it is has changed. (Empty: see {@link #gone}.) */
    public record State(CompoundTag storm) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeNbt(storm);
        }

        public static State decode(FriendlyByteBuf buf) {
            CompoundTag tag = buf.readNbt();
            return new State(tag == null ? new CompoundTag() : tag);
        }

        public static void handle(State msg, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.StormClient.state(msg.storm()));
        }
    }

    /** That one's over, or out of sight. */
    public static State gone(UUID id) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Gone", id);
        return new State(tag);
    }

    /** Where it's got to, and how fast it's going (blocks a tick). */
    public record Move(UUID id, double x, double z, double base, double vx, double vz, double vBase) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeDouble(x);
            buf.writeDouble(z);
            buf.writeDouble(base);
            buf.writeFloat((float) vx);
            buf.writeFloat((float) vz);
            buf.writeFloat((float) vBase);
        }

        public static Move decode(FriendlyByteBuf buf) {
            return new Move(buf.readUUID(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }

        public static void handle(Move msg, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.StormClient.move(msg));
        }
    }

    /** A bolt of its lightning strikes there. {@code seed}: which way it forks, the same for everyone. */
    public record Bolt(UUID id, Vec3 at, long seed) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeDouble(at.x);
            buf.writeDouble(at.y);
            buf.writeDouble(at.z);
            buf.writeLong(seed);
        }

        public static Bolt decode(FriendlyByteBuf buf) {
            return new Bolt(buf.readUUID(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readLong());
        }

        public static void handle(Bolt msg, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.StormClient.bolt(msg));
        }
    }

    /** What /godzilla ghidorah debug shows (no lines: it's off). */
    public record Debug(List<String> lines) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeCollection(lines, FriendlyByteBuf::writeUtf);
        }

        public static Debug decode(FriendlyByteBuf buf) {
            return new Debug(buf.readList(FriendlyByteBuf::readUtf));
        }

        public static void handle(Debug msg, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.StormClient.debug(msg.lines()));
        }
    }

    private StormPacket() {
    }
}
