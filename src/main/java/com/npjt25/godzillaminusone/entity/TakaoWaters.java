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
    /**
     * One that'll do: which side of him she's on; which way he's taken to face (a yaw: she ends up going the other way from
     * that); how far she comes round, how far off him she's then, how far ahead of him (TakaoEncounterPlan); how good it is.
     */
    record Course(int side, float front, double swing, double closest, double ahead, double good) {
        /** How far round towards behind him it is, with him facing {@code face} (degrees). */
        double turned(float face) {
            return Mth.wrapDegrees(this.front - face) * this.side;
        }
    }

    /** How deep it has to be under all of her; and it's best to be, where he goes for her. */
    private static final double DEEP_ENOUGH = 12.0;
    private static final double DEEP = 26.0;
    private static final int CELL = 8;
    /** Courses enough. */
    private static final int ENOUGH = 6;
    /**
     * She's to come from his side, and stay there: how far round towards ahead of him all of it may be turned if the sea has
     * no room for her else, and how far towards behind him (degrees), which is next to nothing.
     */
    static final double AHEAD = 45.0;
    static final double BEHIND = 9.0;
    /** Coming into sight nearer than this to straight ahead of him she'd not be coming from his side at all (degrees). */
    private static final double STRAIGHT_AHEAD = 14.0;
    /** He's turned (to whoever he's after) so far from where he faced as the courses were laid out: they're laid out again (degrees). */
    private static final double TURNED = 10.0;
    /** ...or he's gone so far from where he was (blocks). */
    private static final double MOVED = 16.0;
    /** How far she comes round, and how far off him she's then: the best of each first. */
    private static final double[] SWINGS = {60.0, 45.0, 75.0, 30.0};
    private static final double[] CLOSEST = {125.0, 112.0, 140.0};

    private final ServerLevel level;
    private Vec3 at;
    private final double sea;
    private final Long2FloatOpenHashMap depths = new Long2FloatOpenHashMap();
    private final List<Course> tries = new ArrayList<>();
    private final List<Course> found = new ArrayList<>();
    private int next;
    private float face = Float.NaN;
    private final double[][] sooner = new double[SWINGS.length][CLOSEST.length];
    private final double[][] bearings = new double[SWINGS.length][CLOSEST.length];

    TakaoWaters(ServerLevel level, Vec3 at, double sea, float face) {
        this.level = level;
        this.at = at;
        this.sea = sea;
        this.depths.defaultReturnValue(Float.NaN);
        double far = Config.ENCOUNTER_DISTANCE.get();
        for (int i = 0; i < SWINGS.length; i++) {
            for (int k = 0; k < CLOSEST.length; k++) {
                TakaoEncounterPlan plan = plan(at, face, sea, face, 0.0, new Course(1, face, SWINGS[i], CLOSEST[k], 0.0, 0.0));
                double lacking = far - plan.appearsAt();
                this.bearings[i][k] = plan.bearing(0.0);
                // (told to have her come from further off than she'd be: that much sooner. It's the same whichever side, and however it's turned)
                this.sooner[i][k] = lacking <= 0.0 ? 0.0 : Math.min(150.0, lacking * 1.3);
            }
        }
        aim(at, face);
    }

    /** He's at {@code at}, to face {@code face}: courses to be looked for from his side as he does, if either's much changed. */
    void aim(Vec3 at, float face) {
        if (Math.abs(Mth.wrapDegrees(face - this.face)) <= TURNED && at.subtract(this.at).horizontalDistance() < MOVED) {
            return;
        }
        this.at = at;
        this.face = face;
        this.next = 0;
        this.tries.clear();
        this.found.clear();
        for (int side = -1; side <= 1; side += 2) {
            for (double turned = 8.0; turned >= -40.0; turned -= 8.0) {
                for (int i = 0; i < SWINGS.length; i++) {
                    for (int k = 0; k < CLOSEST.length; k++) {
                        if (this.bearings[i][k] + turned < STRAIGHT_AHEAD) {
                            continue;
                        }
                        double off = Math.abs(turned) * 0.6 + Math.abs(SWINGS[i] - SWINGS[0]) * 0.25 + Math.abs(CLOSEST[k] - CLOSEST[0]) * 0.4 + this.tries.size() * 1.0E-3;
                        this.tries.add(new Course(side, Mth.wrapDegrees(face + (float) (turned * side)), SWINGS[i], CLOSEST[k], this.sooner[i][k], -off));
                    }
                }
            }
        }
        this.tries.sort(Comparator.comparingDouble(c -> -c.good()));
    }

    private static boolean suits(Course c, float face) {
        double turned = c.turned(face);
        return turned >= -AHEAD && turned <= BEHIND;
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

    /** The best of them with him facing {@code face}, nearest square to his side; null: there's none at all. */
    @Nullable
    Course best(float face) {
        Course best = null;
        double most = -Double.MAX_VALUE;
        for (Course c : this.found) {
            double good = c.good() - Math.abs(c.turned(face)) * 0.6;
            if (suits(c, face) && good > most) {
                most = good;
                best = c;
            }
        }
        return best;
    }

    static TakaoEncounterPlan plan(Vec3 at, float yaw, double sea, float face, double surge, Course course) {
        return TakaoEncounterPlan.lay(at, yaw, sea, face, surge, course.side(), course.turned(face), course.closest(), course.swing(), course.ahead(),
                Config.ENCOUNTER_APPROACH.get(), Config.ENCOUNTER_ROLL.get(), Config.ENCOUNTER_PURSUIT.get(), Config.ENCOUNTER_BREACH.get(),
                Config.ENCOUNTER_BOARDING_ROAR.get(), Config.ENCOUNTER_WAIT.get(), Config.ENCOUNTER_FINAL_ROAR.get());
    }

    /** {@code c} with how good it is; null: it won't do. */
    @Nullable
    private Course judge(Course c) {
        TakaoEncounterPlan plan = plan(this.at, c.front(), this.sea, c.front(), 0.0, c);
        // all of her, from stem to stern and a good way past both, everywhere she goes
        List<Vec3[]> lies = new ArrayList<>();
        Vec3 last = null;
        for (double n = 0.0; n <= 1100.0; n += 10.0) {
            Vec3 is = plan.shipBase(n);
            if (last != null && n < 1100.0 && is.distanceTo(last) < 20.0) {
                continue;
            }
            last = is;
            Vec3 on = Vec3.directionFromRotation(0.0F, plan.heading(n));
            lies.add(new Vec3[] {is, on});
            for (double d = -112.0; d <= 112.0; d += CELL) {
                for (double w = -14.0; w <= 14.0; w += 14.0) {
                    if (depth(is.x + on.x * d - on.z * w, is.z + on.z * d + on.x * w) < DEEP_ENOUGH) {
                        return null;
                    }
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
            double off = Double.MAX_VALUE;
            for (Vec3[] her : lies) {
                double along = Mth.clamp(p.subtract(her[0]).multiply(1.0, 0.0, 1.0).dot(her[1]), -112.0, 112.0);
                off = Math.min(off, p.subtract(her[0].add(her[1].scale(along))).horizontalDistance());
            }
            if (off < 28.0) {
                return null;            // (she'd be on top of them)
            }
            good -= off < 55.0 ? (55.0 - off) * 0.6 : 0.0;
            // (best from where nobody's looking)
            Vec3 to = plan.shipBase(0.0).subtract(player.getEyePosition());
            double seen = to.normalize().dot(player.getViewVector(1.0F));
            good -= Math.max(0.0, seen - 0.2) * 14.0;
        }
        return new Course(c.side(), c.front(), c.swing(), c.closest(), c.ahead(), good);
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
