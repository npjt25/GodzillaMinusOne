package com.npjt25.godzillaminusone.network;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.GameData;
import net.minecraftforge.registries.RegistryManager;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Which number stands for which creature, block, item and sound in a single-player world, so that a replay of it (Replay
 * Mod, ReForgedPlay Mod) shows the same things it was recorded with.
 *
 * <p>A world keeps the numbers it was made with, whatever mods come, go or grow afterwards, and what's sent to a player
 * names things only by them. A server tells whoever joins it its numbers as they sign in (Forge does that), and a replay
 * has that in it; but in a single-player world there's nobody to tell, so a replay of one doesn't, and it's played back
 * with the game's own numbers instead: Godzilla's is someone else's (a minecart's, or another mod's car's), or
 * nobody's, and he isn't there at all.
 *
 * <p>So a single-player world tells its own player too, before anything in it is sent. The game itself takes no notice (the
 * numbers are its own already), but whatever's recording has it, and played back it puts the world's numbers in place, as
 * Forge does on joining a server, before anything else in the replay is read. Leaving the replay puts the game's own back
 * (Forge does that too, as on leaving a server).
 */
public final class RegistryNumbersPacket {
    /** The harness's: takes no notice of the numbers in a replay, to show what it's like without them. */
    public static boolean ignored;
    /** How many times numbers other than the game's own have been put in place (the harness's, to check). */
    public static int applied;

    /** (Each packet has to be under a megabyte; one of these is a registry's, packed.) */
    private final ResourceLocation registry;
    private final byte[] packed;
    private final boolean last;

    /** What's come so far, till the last of them does. */
    private static final Map<ResourceLocation, byte[]> COMING = new HashMap<>();

    private RegistryNumbersPacket(ResourceLocation registry, byte[] packed, boolean last) {
        this.registry = registry;
        this.packed = packed;
        this.last = last;
    }

    void encode(FriendlyByteBuf buf) {
        buf.writeResourceLocation(registry);
        buf.writeByteArray(packed);
        buf.writeBoolean(last);
    }

    static RegistryNumbersPacket decode(FriendlyByteBuf buf) {
        return new RegistryNumbersPacket(buf.readResourceLocation(), buf.readByteArray(), buf.readBoolean());
    }

    /**
     * On the network's thread, which waits for the numbers to be put in place: the very next packet's read with them.
     * (Replays are read a packet at a time, on a thread of their own or on the game's.)
     */
    void handle(Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.setPacketHandled(true);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.take(this, ctx));
    }

    /** All of a world's numbers, a packet to each registry. */
    static List<RegistryNumbersPacket> ofThisWorld() {
        List<RegistryNumbersPacket> out = new ArrayList<>();
        Iterator<Map.Entry<ResourceLocation, ForgeRegistry.Snapshot>> it = RegistryManager.ACTIVE.takeSnapshot(false).entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, ForgeRegistry.Snapshot> e = it.next();
            FriendlyByteBuf data = e.getValue().getPacketData();
            byte[] bytes = new byte[data.readableBytes()];
            data.readBytes(bytes);
            out.add(new RegistryNumbersPacket(e.getKey(), pack(bytes), !it.hasNext()));
        }
        return out;
    }

    private static byte[] pack(byte[] bytes) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflate = new DeflaterOutputStream(out)) {
            deflate.write(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static byte[] unpack(byte[] packed) {
        try (InflaterInputStream inflate = new InflaterInputStream(new ByteArrayInputStream(packed))) {
            return inflate.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** (Only ever loaded on a client.) */
    private static final class Client {
        static void take(RegistryNumbersPacket packet, NetworkEvent.Context ctx) {
            if (ignored || Minecraft.getInstance().hasSingleplayerServer()) {
                return; // (the world's being played: its numbers are the game's own)
            }
            Map<ResourceLocation, byte[]> all;
            synchronized (COMING) {
                COMING.put(packet.registry, packet.packed);
                if (!packet.last) {
                    return;
                }
                all = new HashMap<>(COMING);
                COMING.clear();
            }
            try {
                ctx.enqueueWork(() -> apply(all)).get(20, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException | TimeoutException e) {
                GodzillaMinusOne.LOGGER.error("Couldn't put a replay's numbers in place", e);
            }
        }

        private static void apply(Map<ResourceLocation, byte[]> all) {
            Map<ResourceLocation, ForgeRegistry.Snapshot> numbers = new HashMap<>();
            int different = 0;
            int gone = 0;
            for (Map.Entry<ResourceLocation, byte[]> e : all.entrySet()) {
                ForgeRegistry<?> registry = RegistryManager.ACTIVE.getRegistry(e.getKey());
                if (registry == null) {
                    continue; // (a mod's that's been taken out since)
                }
                ForgeRegistry.Snapshot snapshot = ForgeRegistry.Snapshot.read(new FriendlyByteBuf(Unpooled.wrappedBuffer(unpack(e.getValue()))));
                int had = snapshot.ids.size();
                snapshot.ids.keySet().removeIf(name -> !registry.containsKey(name));
                gone += had - snapshot.ids.size();
                for (Map.Entry<ResourceLocation, Integer> id : snapshot.ids.entrySet()) {
                    if (registry.getID(id.getKey()) != id.getValue()) {
                        different++;
                    }
                }
                numbers.put(e.getKey(), snapshot);
            }
            if (different == 0) {
                return;
            }
            GodzillaMinusOne.LOGGER.info("This replay's world has its own numbers for {} things ({} more aren't in the game any more): using them",
                    different, gone);
            GameData.injectSnapshot(numbers, true, false);
            applied++;
        }
    }

    /** Before anything in the world is sent: whoever's playing it alone is told its numbers, for what's recording. */
    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
    public static final class Sender {
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void onJoining(OnDatapackSyncEvent event) {
            ServerPlayer player = event.getPlayer();
            if (player == null || player.connection == null || !player.connection.connection.isMemoryConnection()) {
                return; // (a server's players have been told already, as they signed in)
            }
            for (RegistryNumbersPacket packet : ofThisWorld()) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }

        private Sender() {
        }
    }
}
