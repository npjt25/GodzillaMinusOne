package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The way a beam goes: along a line to the first solid block in it, however far off (to its reach), and on past whatever
 * it was aimed at if there's nothing solid there. (Stopped at a set distance, it would end in mid-air, and what it sets
 * off where it ends would go off there.)
 */
public final class BeamPath {
    /** How far King Ghidorah's beams reach (Ghidorah's lightning and G-Ghidorah's breath too): blocks. */
    public static final double REACH = 320.0;

    /** Where a beam ends, and whether there's anything there for it to strike (else it's gone as far as it goes). */
    public record Strike(Vec3 at, boolean struck) {
    }

    /**
     * Where a beam of {@code shooter}'s from {@code from} along {@code dir} (of length 1) ends: the first solid block, or a
     * miss, as far as it reaches. On the server, no further than what's loaded that way: a beam doesn't load the world.
     */
    public static BlockHitResult cast(Level level, Entity shooter, Vec3 from, Vec3 dir, double reach) {
        double far = level.isClientSide ? reach : loaded(level, from, dir, reach);
        return level.clip(new ClipContext(from, from.add(dir.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
    }

    /** How far along the line everything's loaded (chunk by chunk, each one it passes through). */
    static double loaded(Level level, Vec3 from, Vec3 dir, double reach) {
        int cx = Mth.floor(from.x) >> 4;
        int cz = Mth.floor(from.z) >> 4;
        int sx = dir.x > 0.0 ? 1 : -1;
        int sz = dir.z > 0.0 ? 1 : -1;
        double perX = Math.abs(dir.x) < 1.0E-9 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(dir.x);
        double perZ = Math.abs(dir.z) < 1.0E-9 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(dir.z);
        double nextX = Double.isInfinite(perX) ? perX : ((sx > 0 ? (cx + 1) * 16.0 : cx * 16.0) - from.x) / dir.x;
        double nextZ = Double.isInfinite(perZ) ? perZ : ((sz > 0 ? (cz + 1) * 16.0 : cz * 16.0) - from.z) / dir.z;
        double at = 0.0;
        while (at < reach) {
            if (!level.hasChunk(cx, cz)) {
                return Math.max(0.0, at - 0.05);
            }
            if (nextX < nextZ) {
                at = nextX;
                nextX += perX;
                cx += sx;
            } else {
                at = nextZ;
                nextZ += perZ;
                cz += sz;
            }
        }
        return reach;
    }

    private BeamPath() {
    }
}
