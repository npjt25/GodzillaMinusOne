package com.npjt25.godzillaminusone.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Where King Ghidorah comes down out of his storm: the clearest, flattest ground he fits on, so far from whoever it's about. */
final class StormLanding {
    private static final int TRIES = 64;
    /** How far out from his middle his feet are, and his wings, spread (blocks); how high up those are. */
    private static final double FEET = 9.0;
    private static final double WINGS = 60.0;
    private static final double WINGS_UP = 26.0;

    /** {@code least} to {@code most} blocks from {@code about}, on the ground; the best there is of them. */
    static Vec3 find(ServerLevel level, Vec3 about, double least, double most, KingGhidorahEntity king) {
        Vec3 best = null;
        double lowest = Double.MAX_VALUE;
        double from = Math.min(least, most);
        double to = Math.max(least, most);
        double turn = level.getRandom().nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < TRIES; i++) {
            // (round and round, a golden angle on each time, further out and in)
            double a = turn + i * 2.399963;
            double r = from + (to - from) * ((i * 0.618034) % 1.0);
            double x = about.x + Math.cos(a) * r;
            double z = about.z + Math.sin(a) * r;
            double bad = howBad(level, x, z);
            if (bad < lowest) {
                lowest = bad;
                best = new Vec3(x, top(level, x, z), z);
            }
            if (bad < 0.5) {
                break;
            }
        }
        return best;
    }

    /** How bad a place that is to come down: 0 is open level ground. */
    private static double howBad(ServerLevel level, double x, double z) {
        BlockPos middle = BlockPos.containing(x, 0.0, z);
        if (!level.hasChunkAt(middle) || !level.getWorldBorder().isWithinBounds(middle)) {
            return 10000.0;
        }
        int ground = top(level, x, z);
        double bad = 0.0;
        if (ground <= level.getMinBuildHeight() + 1) {
            bad += 5000.0;                              // (nothing there to stand on)
        }
        if (!level.getFluidState(new BlockPos(middle.getX(), ground - 1, middle.getZ())).isEmpty()) {
            bad += 60.0;                                // (water: only if there's nothing else)
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Mth.TWO_PI / 8.0;
            bad += rough(level, x + Math.cos(a) * FEET, z + Math.sin(a) * FEET, ground, 1.0) * 2.0;
            bad += rough(level, x + Math.cos(a) * FEET * 2.0, z + Math.sin(a) * FEET * 2.0, ground, 3.0);
            // (what stands high enough out there to meet his wings)
            double wx = x + Math.cos(a) * WINGS;
            double wz = z + Math.sin(a) * WINGS;
            if (level.hasChunkAt(BlockPos.containing(wx, 0.0, wz))) {
                bad += Math.max(0.0, top(level, wx, wz) - ground - WINGS_UP) * 0.5;
            }
        }
        for (ServerPlayer p : level.players()) {
            double d = Math.hypot(p.getX() - x, p.getZ() - z);
            if (d < 24.0 && !p.isSpectator()) {
                bad += (24.0 - d) * 20.0;               // (never right on top of anyone)
            }
        }
        return bad;
    }

    private static double rough(ServerLevel level, double x, double z, int ground, double spare) {
        return level.hasChunkAt(BlockPos.containing(x, 0.0, z)) ? Math.max(0.0, Math.abs(top(level, x, z) - ground) - spare) : 20.0;
    }

    private static int top(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    private StormLanding() {
    }
}
