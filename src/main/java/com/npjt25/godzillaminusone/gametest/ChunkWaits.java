package com.npjt25.godzillaminusone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.Collection;
import java.util.List;

/**
 * Waiting for newly forced chunks to tick their entities. The game test server runs its ticks as fast as it can (900
 * of them can be over in a second), while chunks load on worker threads in their own time: a wait counted in ticks
 * alone can be over before they have. So each chunk still waited for is loaded here and now, with the chunks round it
 * that it needs loaded to tick (two out), the server waiting for them; once they are, it ticks within a tick or two.
 */
final class ChunkWaits {
    private ChunkWaits() {
    }

    /** Of {@code spots}, those not ticking their entities yet (none: all are); the chunks they need loaded now. */
    static List<BlockPos> notTicking(ServerLevel level, Collection<BlockPos> spots) {
        List<BlockPos> waiting = spots.stream().filter(p -> !level.isPositionEntityTicking(p)).toList();
        for (BlockPos p : waiting) {
            int cx = p.getX() >> 4;
            int cz = p.getZ() >> 4;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.getChunk(cx + dx, cz + dz);
                }
            }
        }
        return waiting;
    }

    /**
     * Lets go of {@code spots}' chunks as a test that's just ended is cleared up after: all but those about its room, at
     * {@code room}. The next test's room is there already (rooms are put down in the same place, batch after batch, before
     * the last one's listeners hear it's over), and with its chunks let go nothing in it would tick.
     */
    static void release(ServerLevel level, BlockPos room, Collection<BlockPos> spots) {
        for (BlockPos p : spots) {
            int dx = (p.getX() >> 4) - (room.getX() >> 4);
            int dz = (p.getZ() >> 4) - (room.getZ() >> 4);
            if (dx < -2 || dx > 8 || dz < -2 || dz > 4) {
                level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false);
            }
        }
    }

    /** Loads {@code spot} and what's round it now, for what's about to be put there to move at once. */
    static void ready(ServerLevel level, BlockPos spot) {
        level.setChunkForced(spot.getX() >> 4, spot.getZ() >> 4, true);
        notTicking(level, List.of(spot));
    }

    /** Runs {@code what} once, {@code ticks} ticks after {@code of} first ticked. */
    static void atAge(GameTestHelper helper, Entity of, int ticks, Runnable what) {
        int[] age = {0};
        helper.onEachTick(() -> {
            if (of.tickCount > 0 && ++age[0] == ticks) {
                what.run();
            }
        });
    }
}
