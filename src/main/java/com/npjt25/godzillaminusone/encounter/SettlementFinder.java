package com.npjt25.godzillaminusone.encounter;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Finds settlements for invasions: villages (a bell, beds and villagers enough: settlement_invasions' minimums), from
 * what's loaded (points of interest are only read in loaded chunks: nothing's loaded, let alone generated, to look),
 * and settlements registered by hand (/godzilla settlement register: a city map, your own town), loaded or not. Not one
 * invaded too lately (settlementCooldownDays: a registered one's own record, a village's in the encounter history).
 */
public final class SettlementFinder {
    /** A settlement found: its center, its name (registered ones; null for a village), how big it is. */
    public record Found(BlockPos center, @Nullable String name, int radius, int villagers, int beds, boolean bell) {
    }

    private static final Predicate<Holder<PoiType>> BELL = h -> h.is(PoiTypes.MEETING);
    private static final Predicate<Holder<PoiType>> BED = h -> h.is(PoiTypes.HOME);

    /**
     * The nearest settlement to {@code from} within {@code range} blocks, or null. {@code cooled}: only those not
     * invaded within the cooldown.
     */
    @Nullable
    public static Found nearest(ServerLevel level, BlockPos from, int range, boolean cooled, @Nullable EncounterData data) {
        return nearest(level, from, range, cooled, data, p -> false);
    }

    /** ...but for any whose center's to be skipped. */
    @Nullable
    public static Found nearest(ServerLevel level, BlockPos from, int range, boolean cooled, @Nullable EncounterData data, Predicate<BlockPos> skip) {
        long now = level.getGameTime();
        long cooldown = (long) Config.SETTLEMENT_COOLDOWN_DAYS.get() * KaijuEncounterManager.DAY;
        Found best = null;
        double bestD = (double) range * range;
        if (Config.SETTLEMENT_MANUAL.get()) {
            for (Settlements.Settlement s : Settlements.get(level.getServer()).all()) {
                if (!s.dimension.equals(level.dimension().location()) || skip.test(s.center)) {
                    continue;
                }
                double d = s.center.distSqr(from);
                if (d < bestD && (!cooled || s.lastInvaded == Long.MIN_VALUE || now - s.lastInvaded >= cooldown)) {
                    bestD = d;
                    best = new Found(s.center, s.name, s.radius, 0, 0, true);
                }
            }
        }
        for (BlockPos center : centers(level, from, Math.min(range, (int) Math.sqrt(bestD) + 1))) {
            double d = center.distSqr(from);
            if (d >= bestD) {
                break;
            }
            if (skip.test(center)) {
                continue;
            }
            Found v = village(level, center);
            if (v == null || cooled && recentlyInvaded(data, level, center, now - cooldown)) {
                continue;
            }
            bestD = d;
            best = v;
            break;
        }
        return best;
    }

    /** The village round {@code center} (a bell, or a bed: its heart), if it counts as one; else null. */
    @Nullable
    public static Found village(ServerLevel level, BlockPos center) {
        List<PoiRecord> beds = inLoaded(level, BED, center, 48);
        boolean bell = !inLoaded(level, BELL, center, 48).isEmpty();
        int villagers = level.getEntitiesOfClass(Villager.class, new AABB(center).inflate(48.0, 24.0, 48.0)).size();
        if (beds.size() < Config.SETTLEMENT_MIN_BEDS.get() || villagers < Config.SETTLEMENT_MIN_VILLAGERS.get()
                || Config.SETTLEMENT_REQUIRE_BELL.get() && !bell) {
            return null;
        }
        return new Found(center, null, 64, villagers, beds.size(), bell);
    }

    /** Where villages might be: their bells (or, with no bell needed, their beds), nearest first, in what's loaded. */
    private static List<BlockPos> centers(ServerLevel level, BlockPos from, int range) {
        List<PoiRecord> found = inLoaded(level, BELL, from, range);
        if (!Config.SETTLEMENT_REQUIRE_BELL.get()) {
            found.addAll(inLoaded(level, BED, from, range));
        }
        List<BlockPos> list = new ArrayList<>();
        for (PoiRecord r : found) {
            list.add(r.getPos());
        }
        list.sort(Comparator.comparingDouble(p -> p.distSqr(from)));
        return list;
    }

    /** The bells within {@code range} of {@code center} (loaded). */
    public static List<BlockPos> bells(ServerLevel level, BlockPos center, int range) {
        List<BlockPos> list = new ArrayList<>();
        for (PoiRecord r : inLoaded(level, BELL, center, range)) {
            list.add(r.getPos());
        }
        return list;
    }

    /** Points of interest of a type within {@code range} of {@code center}, in loaded chunks only. */
    private static List<PoiRecord> inLoaded(ServerLevel level, Predicate<Holder<PoiType>> type, BlockPos center, int range) {
        List<PoiRecord> list = new ArrayList<>();
        int r = (range >> 4) + 1;
        ChunkPos c = new ChunkPos(center);
        long rr = (long) range * range;
        PoiManager poi = level.getPoiManager();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (!level.hasChunk(c.x + dx, c.z + dz)) {
                    continue;
                }
                poi.getInChunk(type, new ChunkPos(c.x + dx, c.z + dz), PoiManager.Occupancy.ANY).forEach(rec -> {
                    if (rec.getPos().distSqr(center) <= rr) {
                        list.add(rec);
                    }
                });
            }
        }
        return list;
    }

    /** The heart of each building of a village: its beds, its bells, its villagers' places of work, where it's loaded. */
    public static List<BlockPos> buildings(ServerLevel level, BlockPos center, int range) {
        List<BlockPos> list = new ArrayList<>();
        for (PoiRecord r : inLoaded(level, h -> h.is(PoiTypeTags.VILLAGE), center, range)) {
            list.add(r.getPos());
        }
        return list;
    }

    private static boolean recentlyInvaded(@Nullable EncounterData data, ServerLevel level, BlockPos center, long since) {
        if (data == null) {
            return false;
        }
        for (EncounterData.Entry e : data.history()) {
            if (e.type() == EncounterData.Type.VILLAGE && e.worldTime() >= since && e.dimension().equals(level.dimension().location())
                    && e.pos().distSqr(center) < 400.0 * 400.0) {
                return true;
            }
        }
        for (EncounterData.Active a : data.active(level.dimension().location())) {
            if (a.type == EncounterData.Type.VILLAGE && a.center.distSqr(center) < 128.0 * 128.0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where the nearest village is within {@code range} blocks, as /locate finds it (from the world's own layout of
     * villages: their chunks may be read in to the point where it's known one starts there, nothing more), or null.
     * For Ghidorah, flying out of his meteor to the nearest village (it may be far off and not yet loaded).
     */
    @Nullable
    public static BlockPos locate(ServerLevel level, BlockPos from, int range) {
        if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) {
            return null;
        }
        BlockPos pos = level.findNearestMapStructure(StructureTags.VILLAGE, from, Math.max(1, range / 16), false);
        return pos != null && pos.distSqr(from) <= (double) range * range ? pos : null;
    }

    private SettlementFinder() {
    }
}
