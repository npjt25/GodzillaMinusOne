package com.npjt25.godzillaminusone.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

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
}
