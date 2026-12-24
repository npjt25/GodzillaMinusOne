package com.npjt25.godzillaminusone.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * What's been built, wherever it stands: a village's houses, a player's, a tower or a town another mod's put there. Found
 * by what it's made of (GodzillaEntity.isBuilt: not the land, its trees or its plants), looking down the columns of what's
 * loaded round somebody; nothing's loaded to look. (Villages go by their beds and bells too: SettlementFinder.)
 */
public final class Structures {
    /** How far apart the columns looked down are; how high something has to stand over its ground, and how many columns of it. */
    private static final int EVERY = 4;
    private static final int STANDS = 3;
    private static final int COLUMNS = 12;
    /** (how far round a column those are counted) */
    private static final int ROUND = 4;

    /** The nearest building to {@code from} between {@code near} and {@code far} blocks off (level), but for what's skipped, or null. */
    @Nullable
    public static BlockPos nearest(ServerLevel level, BlockPos from, double near, double far, Predicate<BlockPos> skip) {
        BlockPos best = null;
        double bestD = far * far;
        int r = Mth.floor(far) / EVERY;
        LevelChunk chunk = null;
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                double d = (double) (i * i + j * j) * EVERY * EVERY;
                if (d >= bestD || d < near * near) {
                    continue;
                }
                int x = from.getX() + i * EVERY;
                int z = from.getZ() + j * EVERY;
                if (chunk == null || chunk.getPos().x != x >> 4 || chunk.getPos().z != z >> 4) {
                    chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                }
                if (chunk == null) {
                    continue;
                }
                int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos at = new BlockPos(x, top, z);
                if (GodzillaEntity.isBuilt(chunk.getBlockState(at)) && stands(level, x, z) && columns(level, x, z, COLUMNS) >= COLUMNS && !skip.test(at)) {
                    best = at;
                    bestD = d;
                }
            }
        }
        return best;
    }

    /** Every building within {@code range} of {@code center} (level): one point on each, no two closer than {@code apart}. */
    public static List<BlockPos> all(ServerLevel level, BlockPos center, int range, double apart) {
        List<BlockPos> found = new ArrayList<>();
        int r = range / EVERY;
        for (int i = -r; i <= r; i++) {
            for (int j = -r; j <= r; j++) {
                int x = center.getX() + i * EVERY;
                int z = center.getZ() + j * EVERY;
                if (i * i + j * j > r * r || !level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                BlockPos at = top(level, x, z);
                if (GodzillaEntity.isBuilt(level.getBlockState(at)) && stands(level, x, z)
                        && found.stream().noneMatch(p -> flat(p, at) < apart * apart) && columns(level, x, z, COLUMNS) >= COLUMNS) {
                    found.add(at);
                }
            }
        }
        return found;
    }

    /** The ground a building stands on, just over it (going down through it from {@code at}). */
    public static BlockPos foot(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos p = at.mutable();
        for (int down = 0; down < 200 && p.getY() > level.getMinBuildHeight(); down++) {
            BlockState state = level.getBlockState(p);
            if (Destruction.isGround(state) || !state.getFluidState().isEmpty() && !GodzillaEntity.isBuilt(state)) {
                return p.above().immutable();
            }
            p.move(0, -1, 0);
        }
        return at;
    }

    /** Whether a building still stands at {@code at} (or within a few blocks of it). */
    public static boolean standing(ServerLevel level, BlockPos at) {
        return level.hasChunk(at.getX() >> 4, at.getZ() >> 4) && columns(level, at.getX(), at.getZ(), COLUMNS) >= COLUMNS;
    }

    /** How many of the columns round one have something built standing in them (up to {@code most}: no need to count on). */
    private static int columns(ServerLevel level, int x, int z, int most) {
        int n = 0;
        for (int dx = -ROUND; dx <= ROUND; dx++) {
            for (int dz = -ROUND; dz <= ROUND; dz++) {
                if (stands(level, x + dx, z + dz) && ++n >= most) {
                    return n;
                }
            }
        }
        return n;
    }

    /** Whether what tops this column is built, and stands at least {@link #STANDS} blocks over the ground under it. */
    private static boolean stands(ServerLevel level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return false;
        }
        BlockPos.MutableBlockPos p = top(level, x, z).mutable();
        if (!GodzillaEntity.isBuilt(level.getBlockState(p))) {
            return false;
        }
        for (int down = 1; down < STANDS; down++) {
            BlockState state = level.getBlockState(p.move(0, -1, 0));
            if (Destruction.isGround(state) || !state.getFluidState().isEmpty()) {
                return false;       // (a path, a floor, a pier: nothing standing)
            }
        }
        return true;
    }

    private static BlockPos top(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
    }

    static double flat(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private Structures() {
    }
}
