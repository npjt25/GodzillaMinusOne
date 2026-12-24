package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Where the Takao can come from: courses looked over one after another, a few milliseconds a tick while his jaw grows back,
 * till there are enough good ones to choose from. Each has to have deep, open water for the whole of her, all the way she
 * goes, with nobody in her way. What isn't loaded isn't: how deep it'll be is asked of the world's generator.
 */
final class TakaoWaters {
    /** One that'll do: which side of him she's on, which way from him she comes from (a yaw), from how far, how near him she passes; and how good it is. */
    record Course(int side, float from, double distance, double closest, double good) {
    }

    /** How deep it has to be under all of her; and it's best to be, where he goes for her. */
    private static final double DEEP_ENOUGH = 12.0;
    private static final double DEEP = 26.0;
    private static final int CELL = 8;
    /** Courses enough. */
    private static final int ENOUGH = 6;
    /** Off to one side of the way he faces, as he comes up: from, to, and if there's no other way (degrees). */
    static final double[] BEARINGS = {60.0, 90.0};
    static final double[] ANY_BEARINGS = {35.0, 130.0};

    private final ServerLevel level;
    private final Vec3 at;
    private final double sea;
    private final Long2FloatOpenHashMap depths = new Long2FloatOpenHashMap();
    private final List<Course> tries = new ArrayList<>();
    private final List<Course> found = new ArrayList<>();
    private int next;

    TakaoWaters(ServerLevel level, Vec3 at, double sea, float face) {
        this.level = level;
        this.at = at;
        this.sea = sea;
        this.depths.defaultReturnValue(Float.NaN);
        double far = Config.ENCOUNTER_DISTANCE.get();
        for (int side = -1; side <= 1; side += 2) {
            for (double bearing = ANY_BEARINGS[0]; bearing <= ANY_BEARINGS[1]; bearing += 9.5) {
                for (double more = 0.0; more <= 40.0; more += 20.0) {
                    for (double closest : new double[] {110.0, 98.0, 124.0}) {
                        double off = Math.abs(bearing - 75.0) + more * 0.3 + Math.abs(closest - 110.0) * 0.5 + this.tries.size() * 1.0E-3;
                        this.tries.add(new Course(side, Mth.wrapDegrees(face + (float) (bearing * side)), far + more, closest, -off));
                    }
                }
            }
        }
        this.tries.sort(Comparator.comparingDouble(c -> -c.good()));
    }

    /** Looks for {@code nanos} more: true once there's no more to look for. */
    boolean look(long nanos) {
        long till = System.nanoTime() + nanos;
        while (this.next < this.tries.size() && this.found.size() < ENOUGH) {
            Course course = judge(this.tries.get(this.next++));
            if (course != null) {
                this.found.add(course);
            }
            if (System.nanoTime() > till) {
                break;
            }
        }
        return this.next >= this.tries.size() || this.found.size() >= ENOUGH;
    }

    int found() {
        return this.found.size();
    }

    /** The best of them with him facing {@code face}: from 60 to 90 degrees off that if there's one; null: there's none at all. */
    @Nullable
    Course best(float face) {
        Course best = null;
        double most = -Double.MAX_VALUE;
        for (Course c : this.found) {
            double bearing = Mth.wrapDegrees(c.from() - face) * c.side();
            if (bearing < ANY_BEARINGS[0] - 15.0 || bearing > ANY_BEARINGS[1] + 15.0) {
                continue;
            }
            double out = Math.max(0.0, Math.max(BEARINGS[0] - bearing, bearing - BEARINGS[1]));
            if (c.good() - out * 2.0 > most) {
                most = c.good() - out * 2.0;
                best = c;
            }
        }
        return best;
    }

    static TakaoEncounterPlan plan(Vec3 at, float yaw, double sea, float face, double surge, Course course) {
        double bearing = Mth.wrapDegrees(course.from() - face) * course.side();
        return TakaoEncounterPlan.lay(at, yaw, sea, face, surge, course.side(), bearing, course.distance(), course.closest(), Config.ENCOUNTER_APPROACH.get(),
                Config.ENCOUNTER_ROLL.get(), Config.ENCOUNTER_PURSUIT.get(), Config.ENCOUNTER_BREACH.get(), Config.ENCOUNTER_BOARDING_ROAR.get(),
                Config.ENCOUNTER_FINAL_ROAR.get());
    }

    /** {@code c} with how good it is; null: it won't do. */
    @Nullable
    private Course judge(Course c) {
        TakaoEncounterPlan plan = plan(this.at, c.from() - 75.0F * c.side(), this.sea, c.from() - 75.0F * c.side(), 0.0, c);
        Vec3 on = Vec3.directionFromRotation(0.0F, plan.course);
        Vec3 aside = new Vec3(-on.z, 0.0, on.x);
        Vec3 a = plan.shipBase(0.0).add(on.scale(-112.0));
        Vec3 b = plan.shipBase(1500.0).add(on.scale(112.0));
        double far = b.subtract(a).horizontalDistance();
        for (double d = 0.0; d <= far; d += CELL) {
            for (double w = -14.0; w <= 14.0; w += 14.0) {
                if (depth(a.x + on.x * d + aside.x * w, a.z + on.z * d + aside.z * w) < DEEP_ENOUGH) {
                    return null;
                }
            }
        }
        double shallow = 0.0;
        for (double n = 300.0; n <= 760.0; n += 20.0) {
            Vec3 p = plan.origin(n);
            double deep = depth(p.x, p.z);
            if (deep < DEEP_ENOUGH) {
                return null;
            }
            shallow += Math.max(0.0, DEEP - deep) / 24.0;
        }
        double good = c.good() - shallow * 3.0;
        for (ServerPlayer player : this.level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            Vec3 p = player.position();
            double along = Mth.clamp(p.subtract(a).dot(on), 0.0, far);
            double off = p.subtract(a.add(on.scale(along))).horizontalDistance();
            if (off < 28.0) {
                return null;            // (she'd be on top of them)
            }
            good -= off < 55.0 ? (55.0 - off) * 0.6 : 0.0;
            // (best from where nobody's looking)
            Vec3 to = plan.shipBase(0.0).subtract(player.getEyePosition());
            double seen = to.normalize().dot(player.getViewVector(1.0F));
            good -= Math.max(0.0, seen - 0.2) * 14.0;
        }
        return new Course(c.side(), c.from(), c.distance(), c.closest(), good);
    }

    /** How deep the water is at (x, z) from the surface down (blocks); 0: it's land, or there's something in it, or none. */
    double depth(double x, double z) {
        int cx = Math.floorDiv(Mth.floor(x), CELL);
        int cz = Math.floorDiv(Mth.floor(z), CELL);
        long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
        float known = this.depths.get(key);
        if (!Float.isNaN(known)) {
            return known;
        }
        int bx = cx * CELL + CELL / 2;
        int bz = cz * CELL + CELL / 2;
        double deep;
        LevelChunk chunk = this.level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        if (chunk != null) {
            int bed = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, bx & 15, bz & 15) + 1;
            boolean wet = this.level.getFluidState(BlockPos.containing(bx, this.sea - 0.5, bz)).is(FluidTags.WATER);
            deep = wet ? this.sea - bed : 0.0;
        } else {
            int bed = this.level.getChunkSource().getGenerator().getBaseHeight(bx, bz, Heightmap.Types.OCEAN_FLOOR_WG, this.level,
                    this.level.getChunkSource().randomState());
            deep = bed <= this.level.getMinBuildHeight() ? 0.0 : this.sea - bed;
        }
        float is = (float) Math.max(0.0, deep);
        this.depths.put(key, is);
        return is;
    }

    /** From {@code from}, which way there's most open water, up to {@code far} blocks of it, sooner {@code like} than the other way; null: there's none. */
    @Nullable
    Vec3 away(Vec3 from, float like, double far) {
        Vec3 best = null;
        double most = 0.0;
        for (int i = 0; i < 16; i++) {
            Vec3 dir = Vec3.directionFromRotation(0.0F, like + i * 22.5F);
            double d = 0.0;
            while (d < far && depth(from.x + dir.x * (d + 16.0), from.z + dir.z * (d + 16.0)) > 14.0) {
                d += 16.0;
            }
            double good = d * (1.0 + 0.35 * Math.cos(Math.toRadians(i * 22.5)));
            if (d >= 48.0 && good > most) {
                most = good;
                best = from.add(dir.scale(d));
            }
        }
        return best;
    }
}
