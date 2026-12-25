package com.npjt25.godzillaminusone.storm;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.StormPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** /godzilla ghidorah debug: what the nearest storm, and its King Ghidorah, are at, twice a second, for whoever's asked to see it. */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class StormDebug {
    private static final int EVERY = 10;
    private static final double NEAR = 512.0;
    private static final Set<UUID> WATCHING = new HashSet<>();

    /** On for them, or off again. True: on. */
    public static boolean toggle(ServerPlayer player) {
        if (WATCHING.remove(player.getUUID())) {
            ModNetwork.send(player, new StormPacket.Debug(List.of()));
            return false;
        }
        WATCHING.add(player.getUUID());
        ModNetwork.send(player, new StormPacket.Debug(lines(player.serverLevel(), player.position())));
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % EVERY == 0
                && WATCHING.contains(player.getUUID())) {
            ModNetwork.send(player, new StormPacket.Debug(lines(player.serverLevel(), player.position())));
        }
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        WATCHING.remove(event.getEntity().getUUID());
    }

    /** The storm nearest {@code from}, or null: there's none in this dimension. */
    @Nullable
    public static Storm nearestStorm(ServerLevel level, Vec3 from) {
        Storm best = null;
        for (Storm s : KingGhidorahStormController.get(level).all()) {
            if (best == null || Math.hypot(s.x - from.x, s.z - from.z) < Math.hypot(best.x - from.x, best.z - from.z)) {
                best = s;
            }
        }
        return best;
    }

    /** The King Ghidorah nearest {@code from} within 512 blocks (alive; not a G-Ghidorah), or null. */
    @Nullable
    public static KingGhidorahEntity nearestKing(ServerLevel level, Vec3 from) {
        KingGhidorahEntity best = null;
        for (KingGhidorahEntity k : level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(from, from).inflate(NEAR),
                k -> !k.isDeadOrDying() && !(k instanceof GGhidorahEntity))) {
            if (best == null || k.distanceToSqr(from) < best.distanceToSqr(from)) {
                best = k;
            }
        }
        return best;
    }

    /** All of it, a line each (the overlay's, and what the command says without one). */
    public static List<String> lines(ServerLevel level, Vec3 from) {
        long now = level.getGameTime();
        Storm s = nearestStorm(level, from);
        KingGhidorahEntity king = s != null && s.owner != null && level.getEntity(s.owner) instanceof KingGhidorahEntity k ? k
                : s == null || s.owner == null ? nearestKing(level, from) : null;
        List<String> out = new ArrayList<>();
        out.add("King Ghidorah's storm");
        out.add("Encounter: " + (king != null ? name(king.stormScript().phase()) : s != null && s.carried != null ? "carried on inside it (nobody near)"
                : s != null ? name(s.phase) : "no King Ghidorah near"));
        out.add("Storm: " + (s == null ? "none" : s.isGoing() ? "fading away, " + left(s.dissipation - (now - s.going)) + " to go"
                : !s.isWhole(now) ? "gathering, " + left(s.formation - (now - s.born)) + " to go" : s.trip != null ? "travelling"
                : s.stir(now) > 0.0 ? "over a village, stirring" : "whole"));
        out.add("Flight: " + (king != null ? name(king.stormScript().flight()) : s != null ? name(s.flight) : "-"));
        if (s != null) {
            out.add(String.format(Locale.ROOT, "Centre: %.0f, %.0f   radius %.0f", s.x, s.z, s.radius));
            out.add(String.format(Locale.ROOT, "Opacity: %.0f%%", s.opacity(now) * 100.0));
            out.add(String.format(Locale.ROOT, "Altitude: y %.0f (%.0f above the ground) to y %.0f", s.base, s.base - s.ground, s.top()));
        }
        out.add("Maximum flying height: " + Config.KING_GHIDORAH_MAX_FLIGHT.get() + " above the ground");
        double his = king != null ? king.position().distanceTo(new Vec3(king.xo, king.yo, king.zo)) * 20.0 : 0.0;
        out.add(String.format(Locale.ROOT, "Speed: he %.1f b/s, the storm %.1f b/s", his, s != null ? Math.hypot(s.vx, s.vz) * 20.0 : 0.0));
        BlockPos to = s != null && s.trip != null ? s.village : king != null && king.isConquering() ? king.conquestVillage() : null;
        double togo = s != null && s.trip != null ? s.toGo(now) : to != null ? Math.hypot(to.getX() - king.getX(), to.getZ() - king.getZ()) : 0.0;
        out.add("Destination: " + (to == null ? "none" : to.getX() + ", " + to.getZ() + String.format(Locale.ROOT, " (%.0f blocks to go)", togo)));
        out.add("Next lightning: " + (s == null || s.nextLightning < 0L || s.isGoing() ? "none due" : left(s.nextLightning - now)));
        out.add("Animation: " + (king != null ? king.animationNow() : "-"));
        out.add("Persistent storm: " + (Config.STORM_PERSISTENT.get() ? "on" : "off") + ", travel inside it: " + (Config.STORM_VILLAGE_TRAVEL.get() ? "on" : "off"));
        return out;
    }

    private static String name(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String left(double ticks) {
        return String.format(Locale.ROOT, "%.1f s", Math.max(0.0, ticks) / 20.0);
    }

    private StormDebug() {
    }
}
