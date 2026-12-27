package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.SettlementFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * A Godzilla's way back to the sea once he's done here: Minus One after a breath near a city, Minus Zero after his fight with
 * King Ghidorah. He makes for the nearest water he can swim in, after nobody on the way, goes under, and is gone: Minus One
 * to come again another day as he is now (EncounterData.Away), Minus Zero for good. With no such water about he stays.
 */
public final class WayHome {
    /** How far round him a city is near, how many buildings make one, and how far apart those are. */
    private static final int CITY = 160;
    private static final int BUILDINGS = 4;
    private static final double APART = 24.0;
    /** How far he looks for water, in rings so far apart, for so long a tick. */
    private static final int RANGE = 2048;
    private static final int RING = 32;
    private static final long NANOS = 2_000_000L;
    /** How deep it is where he swims (SWIM_START_DEPTH, and one for the bed), and how far round him; times his size. */
    private static final double DEEP = 18.0;
    private static final double ROOM = 12.0;
    /** So long under the water (ticks), he's gone; not in it after so long, or there and it's too shallow, he looks again. */
    private static final int UNDER = 100;
    private static final int LONG = 12000;
    private static final double THERE = 16.0;

    private final GodzillaEntity g;
    private boolean owed;
    @Nullable
    private Vec3 to;
    private int ring;
    private int turn;
    private int ticks;
    private int under;

    WayHome(GodzillaEntity g) {
        this.g = g;
    }

    /** Whether there's a city or a village round {@code at}: a settlement, or buildings enough of any kind. */
    static boolean nearCity(ServerLevel level, BlockPos at) {
        return SettlementFinder.nearest(level, at, CITY, false, null) != null || Structures.all(level, at, CITY, APART).size() >= BUILDINGS;
    }

    /** He's done here: he goes as soon as he's free to (his roar over, whoever he's fighting dealt with). */
    public void owe() {
        this.owed = !this.g.isNoAi() && !this.g.isHarmless();
    }

    /** Whether he's to go, or going. */
    public boolean owed() {
        return this.owed;
    }

    /** Where he's going, once he is. */
    @Nullable
    public Vec3 to() {
        return this.to;
    }

    void tick(ServerLevel level) {
        if (!this.owed) {
            return;
        }
        if (this.to == null) {
            if (this.g.isImmobile() || this.g.battlePending() || this.g.getHunted() != null || Rivals.foes(this.g, this.g.getTarget())
                    || this.g.warship.engaged() != null) {
                this.ring = 0;
                this.turn = 0;
                return;
            }
            look(level);
            if (this.to != null) {
                this.ticks = 0;
                this.under = 0;
                this.g.setTarget(null);
            }
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            KingGhidorahEntity.keepLoaded(level, this.g.position());       // (on his way with no player about)
        }
        if (this.g.getTarget() != null) {
            this.under = 0;
            return;             // (King Ghidorah, on the way: he fights him first)
        }
        this.under = this.g.isSwimmingUnder() ? this.under + 1 : 0;
        if (this.under >= UNDER) {
            this.owed = false;
            this.to = null;
            KaijuEncounterManager.wentHome(level, this.g, !(this.g instanceof GodzillaMinusZeroEntity));
        } else if (++this.ticks > LONG || !this.g.isSwimmingAtSurface() && this.to.subtract(this.g.position()).horizontalDistance() < THERE) {
            this.to = null;
            this.ring = 0;
            this.turn = 0;
        }
    }

    /** Looks for it on from where he'd got to, nearest first: found, he's on his way; nowhere in reach, he stays. */
    private void look(ServerLevel level) {
        long till = System.nanoTime() + NANOS;
        while (this.ring <= RANGE) {
            int turns = Math.max(1, Mth.ceil(Math.PI * 2.0 * this.ring / (RING * 1.5)));
            for (; this.turn < turns; this.turn++) {
                if (System.nanoTime() > till) {
                    return;
                }
                double angle = Math.PI * 2.0 * this.turn / turns;
                double x = this.g.getX() + Math.cos(angle) * this.ring;
                double z = this.g.getZ() + Math.sin(angle) * this.ring;
                double room = ROOM * this.g.bodyScale();
                if (deep(level, x, z) && deep(level, x + room, z) && deep(level, x - room, z) && deep(level, x, z + room) && deep(level, x, z - room)) {
                    this.to = new Vec3(x, level.getSeaLevel(), z);
                    return;
                }
            }
            this.turn = 0;
            this.ring += RING;
        }
        this.owed = false;
    }

    /** Whether the water's deep enough for him at (x, z). What isn't loaded isn't: the world's generator says, of the sea alone. */
    private boolean deep(ServerLevel level, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        double least = DEEP * this.g.bodyScale();
        LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        if (chunk != null) {
            int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
            return top - chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, bx, bz) >= least
                    && chunk.getFluidState(new BlockPos(bx, top, bz)).is(FluidTags.WATER);
        }
        return KaijuEncounterManager.isSea(level, new BlockPos(bx, 0, bz)) && level.getSeaLevel() - level.getChunkSource().getGenerator().getBaseHeight(
                bx, bz, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()) >= least;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("GoesHome", this.owed);      // (where to, he looks for again)
    }

    void load(CompoundTag tag) {
        this.owed = tag.getBoolean("GoesHome");
        this.to = null;
    }
}
