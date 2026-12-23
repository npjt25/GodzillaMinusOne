package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntPredicate;

/**
 * One chase worked out before it starts ({@link #solve}): when each part of it comes, how fast he swims flat out, how
 * steeply she's able to climb. Her whole takeoff, full power held, is flown on paper with her own flight model
 * ({@link EmilyFlight}, a copy) and his along with it ({@link EmilyChasePose}); his top speed is what brings his jaws
 * under her tail on the tick they shut, and her climb what takes her tail just clear of them by then. Nothing's changed
 * once it's begun: a pilot who does worse than that is caught, one way or another, by the same swimming.
 *
 * <p>No world in it, so it can be tested (and {@link #report}ed) on its own. Speeds in blocks a tick.
 */
public final class EmilyChasePlan {
    /** How far his snout is past her tail's end as his jaws shut on a clean takeoff's empty air: under her, not behind her. */
    private static final double UNDER_TAIL = 2.5;
    /** What she gains in the air with him after her (blocks a second, each second), at most: she's barely flying. */
    private static final double LABOURED_AIR = 0.5;
    /** Snout this much further than that past her tail if he bit now: he's caught up with her early. */
    private static final double OVERSHOOT = 8.0;
    /** How near a tooth has to be to a part of her to have her. */
    private static final double TOUCH = 0.3;
    /** How far down he can throw his bite from where it goes by itself (blocks), and how fast he turns it (blocks a tick). */
    private static final double DEEPEST = 24.0;
    static final double AIMING = 0.7;
    /** How long her help up off the water lasts past his bite (ticks). */
    private static final int CLIMB_AFTER = 30;

    /** When each part of it starts, ticks from her first moving. */
    public record Timeline(int reveal, int breach, int dive, int accelerate, int top, int prepare, int lunge, int bite, int recover, int end) {
        public static final Timeline DEFAULT = checked(4.0, 6.0, 8.0, 10.0, 13.0, 29.0, 30.75, 31.25, 33.15);

        /** From seconds, each made to come (a quarter of a second at least) after the one before it. */
        public static Timeline checked(double reveal, double breach, double dive, double accelerate, double top, double prepare, double bite,
                                       double recover, double end) {
            double[] at = {reveal, breach, dive, accelerate, top, prepare, bite, recover, end};
            int[] tick = new int[at.length];
            int before = 0;
            for (int i = 0; i < at.length; i++) {
                int least = i == 6 ? 15 : 5;                        // (his lunge is part of the way to his bite: room for both)
                before = tick[i] = Math.max(before + least, (int) Math.round(at[i] * 20.0));
            }
            // (his head comes up for a second of the 1.75 there are from there to his bite, in the film)
            int lunge = tick[5] + (int) Math.round((tick[6] - tick[5]) * 20.0 / 35.0);
            return new Timeline(tick[0], tick[1], tick[2], tick[3], tick[4], tick[5], lunge, tick[6], tick[7], tick[8]);
        }

        /** How long {@code state} lasts, ticks (his swim flat out: till his bite's due; going under after: his clip's own length). */
        public int ticks(EmilyChaseState state) {
            return switch (state) {
                case UNDERWATER_APPROACH -> this.reveal;
                case DORSAL_REVEAL -> this.breach - this.reveal;
                case SURFACE_BREACH -> this.dive - this.breach;
                case FORWARD_DIVE -> this.accelerate - this.dive;
                case SWIM_ACCELERATION -> this.top - this.accelerate;
                case HIGH_SPEED_PURSUIT -> this.prepare - this.top;
                case BITE_PREPARATION -> this.lunge - this.prepare;
                case UPWARD_LUNGE -> this.bite - this.lunge;
                case BITE_CLOSURE -> this.recover - this.bite;
                case MISSED_BITE_RECOVERY -> this.end - this.recover;
                case SUCCESSFUL_BITE -> 50;
                case SUBMERGE -> 50;
                default -> 1;
            };
        }

        /** What he's at {@code tick} ticks in, if nothing hurries him. */
        public EmilyChaseState at(int tick) {
            return tick < this.reveal ? EmilyChaseState.UNDERWATER_APPROACH : tick < this.breach ? EmilyChaseState.DORSAL_REVEAL
                    : tick < this.dive ? EmilyChaseState.SURFACE_BREACH : tick < this.accelerate ? EmilyChaseState.FORWARD_DIVE
                    : tick < this.top ? EmilyChaseState.SWIM_ACCELERATION : tick < this.prepare ? EmilyChaseState.HIGH_SPEED_PURSUIT
                    : tick < this.lunge ? EmilyChaseState.BITE_PREPARATION : tick < this.bite ? EmilyChaseState.UPWARD_LUNGE
                    : tick < this.recover ? EmilyChaseState.BITE_CLOSURE : EmilyChaseState.MISSED_BITE_RECOVERY;
        }

        public int start(EmilyChaseState state) {
            return switch (state) {
                case DORSAL_REVEAL -> this.reveal;
                case SURFACE_BREACH -> this.breach;
                case FORWARD_DIVE -> this.dive;
                case SWIM_ACCELERATION -> this.accelerate;
                case HIGH_SPEED_PURSUIT -> this.top;
                case BITE_PREPARATION -> this.prepare;
                case UPWARD_LUNGE -> this.lunge;
                case BITE_CLOSURE -> this.bite;
                case MISSED_BITE_RECOVERY -> this.recover;
                default -> 0;
            };
        }

        /** How far into {@code state}'s clip (seconds) {@code in} ticks of it are: stretched to however long it's to last. */
        public double clip(EmilyChaseState state, double in) {
            return EmilyChasePose.get().clip(state, in, ticks(state));
        }
    }

    /**
     * How fast he's going, a share of his top speed, {@code part} (0 to 1) of the way through {@code state}: gathering way
     * under the water, to half of it (so that he's near enough to be seen as he breaches), less of it as he goes up instead
     * of on, then 25% as he throws himself forward, 35%, 50% as he's down, 70%, 90%, all of it; and all of it until his jaws
     * have shut.
     */
    public static double factor(EmilyChaseState state, double part) {
        return switch (state) {
            case UNDERWATER_APPROACH -> along(part, 0.0, 0.18, 0.34, 0.46, 0.52);
            case DORSAL_REVEAL -> along(part, 0.52, 0.50);
            case SURFACE_BREACH -> along(part, 0.50, 0.38, 0.25);
            case FORWARD_DIVE -> along(part, 0.25, 0.35, 0.50);
            case SWIM_ACCELERATION -> along(part, 0.50, 0.70, 0.90, 1.0);
            case HIGH_SPEED_PURSUIT, BITE_PREPARATION, UPWARD_LUNGE, BITE_CLOSURE -> 1.0;
            case MISSED_BITE_RECOVERY -> along(part, 1.0, 0.80, 0.55, 0.36);
            case SUCCESSFUL_BITE -> along(part, 1.0, 0.45, 0.30, 0.24);
            case SUBMERGE -> along(part, 0.36, 0.22);
            default -> 0.0;
        };
    }

    private static double along(double part, double... values) {
        double x = Mth.clamp(part, 0.0, 1.0) * (values.length - 1);
        int i = Math.min((int) x, values.length - 2);
        return Mth.lerp(x - i, values[i], values[i + 1]);
    }

    public final Timeline timeline;
    public final double scale;
    /** His top speed, blocks a tick. */
    public final double speed;
    /** Her figures with him after her, and how steeply and how long she's helped up off the water. */
    public final EmilyFlight.Settings settings;
    public final double climbPitch;
    public final int climbTicks;
    /** How much lower than his clip has it he bites (blocks): only where her figures won't have her climb clear of it. */
    public final double lower;
    /** How far ahead of his model's origin his snout is as he swims flat out. */
    public final double swims;
    /** How high his jaws are as they start to shut, by his clip. */
    private final double jawsUp;

    private EmilyChasePlan(Timeline timeline, double scale, double speed, EmilyFlight.Settings settings, double climbPitch, int climbTicks, double lower) {
        this.lower = lower;
        this.timeline = timeline;
        this.scale = scale;
        this.speed = speed;
        this.settings = settings;
        this.climbPitch = climbPitch;
        this.climbTicks = climbTicks;
        EmilyChasePose.Pose shut = EmilyChasePose.get().pose(EmilyChaseState.BITE_CLOSURE, 0.0);
        this.swims = EmilyChasePose.get().pose(EmilyChaseState.HIGH_SPEED_PURSUIT, 0.0).at("snout", scale).z;
        this.jawsUp = grip(shut, new Vec3(0.0, shut.rise, 0.0), 0.0F, scale).y;
    }

    /** Her figures {@code s} as they are for a chase, taking off in {@code seconds}. */
    public static EmilyFlight.Settings laboured(EmilyFlight.Settings s, double seconds) {
        return s.laboured((int) Math.round(seconds * 20.0), Math.min(LABOURED_AIR, s.airAcceleration()));
    }

    /**
     * Works one out.
     *
     * @param her        as she is now (she isn't touched), at rest or barely moving on the water
     * @param settings   her figures for the chase ({@link #laboured})
     * @param distance   from his snout to her tail, on the level
     * @param scale      his size ({@code GodzillaEntity.bodyScale})
     * @param clearance  how far a clean takeoff's to pass from his teeth
     * @param multiplier his speed, times what's worked out
     */
    public static EmilyChasePlan solve(EmilyFlight her, EmilyFlight.Settings settings, Timeline timeline, double distance, double scale, double clearance,
                                       double multiplier) {
        int climbTicks = Math.max(EmilyFlight.CLIMB_TICKS, timeline.bite - settings.takeoffTicks() + CLIMB_AFTER);
        // his jaws are where they are; the steeper she climbs, the further over them she passes
        double low = 0.5;
        double high = settings.maximumPitch();
        EmilyChasePlan plan = null;
        for (int i = 0; i < 12; i++) {
            double pitch = (low + high) * 0.5;
            plan = with(her, settings, timeline, distance, scale, pitch, climbTicks, 0.0);
            if (plan.simulate(her, distance, tick -> true, false, false).clearance < clearance) {
                low = pitch;
            } else {
                high = pitch;
            }
        }
        double pitch = high;
        plan = with(her, settings, timeline, distance, scale, pitch, climbTicks, 0.0);
        double lower = 0.0;
        double missed = plan.simulate(her, distance, tick -> true, false, false).clearance;
        if (missed < clearance - 0.1) {
            // (she's not able to: he bites that much lower)
            low = 0.0;
            high = DEEPEST;
            for (int i = 0; i < 10; i++) {
                lower = (low + high) * 0.5;
                plan = with(her, settings, timeline, distance, scale, pitch, climbTicks, lower);
                if (plan.simulate(her, distance, tick -> true, false, false).clearance < clearance) {
                    low = lower;
                } else {
                    high = lower;
                }
            }
            lower = high;
        }
        return new EmilyChasePlan(timeline, scale, plan.speed * multiplier, settings, pitch, climbTicks, lower);
    }

    /** With her climb settled: his top speed is how far his body has to go to have its jaws under her tail at his bite, over how long he has. */
    private static EmilyChasePlan with(EmilyFlight her, EmilyFlight.Settings settings, Timeline timeline, double distance, double scale, double pitch,
                                       int climbTicks, double lower) {
        EmilyChasePose poses = EmilyChasePose.get();
        Flown flown = new Flown(her, settings, pitch, climbTicks);
        double from = flown.tail().z - distance - poses.pose(EmilyChaseState.AMBUSH_WAITING, 0.0).at("snout", scale).z;
        double share = 0.0;
        double most = Double.MAX_VALUE;
        double bites = poses.pose(EmilyChaseState.BITE_CLOSURE, 0.0).at("snout", scale).z;
        int early = timeline.ticks(EmilyChaseState.BITE_PREPARATION) + timeline.ticks(EmilyChaseState.UPWARD_LUNGE);
        for (int t = 1; t <= timeline.bite; t++) {
            flown.tick(true);
            EmilyChaseState state = timeline.at(t);
            share += factor(state, (t - timeline.start(state)) / (double) timeline.ticks(state));
            if (t >= timeline.accelerate && t < timeline.prepare) {
                // (nor so fast that he's caught up with her before her time, and falls back from her again: caughtUp)
                most = Math.min(most, (flown.tail().z - bites - from + flown.flight.speed / 20.0 * early + UNDER_TAIL + OVERSHOOT - 2.0) / (share + early));
            }
        }
        double to = flown.tail().z + UNDER_TAIL - bites;
        return new EmilyChasePlan(timeline, scale, Math.max(0.05, Math.min(most, (to - from) / share)), settings, pitch, climbTicks, lower);
    }

    /** Her, on paper: on the water at 0, running and flying along z. */
    private static final class Flown {
        final EmilyFlight flight;
        double y = -EmilyEntity.DRAFT;
        double z;

        Flown(EmilyFlight her, EmilyFlight.Settings settings, double climbPitch, int climbTicks) {
            this.flight = her.copy();
            this.flight.settings = settings;
            this.flight.climbPitch = climbPitch;
            this.flight.climbTicks = climbTicks;
        }

        void tick(boolean power) {
            this.flight.step(power, false, 0.0, 0.0, this.y + EmilyEntity.DRAFT, Math.max(0.0, this.y), true);
            this.y += this.flight.vy;
            this.z += this.flight.speed / 20.0;
        }

        Vec3 base() {
            return new Vec3(0.0, this.y, this.z);
        }

        Vec3 tail() {
            return EmilyEntity.at(EmilyEntity.TAIL, base(), 0.0F, this.flight.pitch, 0.0);
        }

        List<AABB> boxes() {
            return EmilyEntity.boxes(base(), 0.0F, this.flight.pitch, 0.0);
        }
    }

    // ------------------------------------------------------------------ his jaws

    /** Across his mouth (units to each side), and from its hinge to its front. */
    private static final double[] ACROSS = {-3.6, 0.0, 3.6};
    private static final double[] OUT = {0.45, 0.75, 1.0};

    /**
     * How far his jaws, posed so with his model's origin at {@code origin}, are from the nearest of {@code boxes}: his upper
     * and lower teeth, the top of his muzzle, and what's between his jaws (0 or less: he has it).
     */
    public static double reach(EmilyChasePose.Pose pose, Vec3 origin, float yaw, double scale, List<AABB> boxes) {
        double best = Double.MAX_VALUE;
        for (double side : ACROSS) {
            for (double k : OUT) {
                Vec3 upper = EmilyChasePose.world(origin, yaw, pose.jaw(true, k, side, scale));
                Vec3 lower = EmilyChasePose.world(origin, yaw, pose.jaw(false, k, side, scale));
                best = Math.min(best, nearest(upper, boxes));
                best = Math.min(best, nearest(lower, boxes));
                best = Math.min(best, nearest(upper.add(lower).scale(0.5), boxes));
            }
        }
        best = Math.min(best, nearest(EmilyChasePose.world(origin, yaw, pose.at("snout_top", scale)), boxes));
        return best - TOUCH;
    }

    /**
     * How far from where his clip has it he throws his bite, up (never: 0 at most) or down, for her tail to be between his
     * teeth as they shut: down at the water, if she's still on it.
     *
     * @param tail how high her tail will be then, above the water
     */
    public double aim(double tail) {
        double jaws = this.jawsUp - this.lower;
        return -this.lower + Mth.clamp(tail - jaws, -DEEPEST, 0.0);
    }

    /** What's left of {@link #aim} in {@code state}: he's turning to it as his head comes up, and back from it after. */
    public static boolean aiming(EmilyChaseState state) {
        return state == EmilyChaseState.BITE_PREPARATION || state == EmilyChaseState.UPWARD_LUNGE || state == EmilyChaseState.BITE_CLOSURE;
    }

    /** The middle of his bite: between his teeth, most of the way out. */
    public static Vec3 grip(EmilyChasePose.Pose pose, Vec3 origin, float yaw, double scale) {
        return EmilyChasePose.world(origin, yaw, pose.jaw(true, 0.75, 0.0, scale).add(pose.jaw(false, 0.75, 0.0, scale)).scale(0.5));
    }

    private static double nearest(Vec3 p, List<AABB> boxes) {
        double best = Double.MAX_VALUE;
        for (AABB box : boxes) {
            double x = Math.max(0.0, Math.max(box.minX - p.x, p.x - box.maxX));
            double y = Math.max(0.0, Math.max(box.minY - p.y, p.y - box.maxY));
            double z = Math.max(0.0, Math.max(box.minZ - p.z, p.z - box.maxZ));
            best = Math.min(best, x * x + y * y + z * z);
        }
        return Math.sqrt(best);
    }

    /** Whether his jaws can close on anything {@code in} ticks into {@code state}: as he lunges, till they're shut. */
    public boolean biting(EmilyChaseState state, double in) {
        return state == EmilyChaseState.UPWARD_LUNGE && in >= this.timeline.ticks(state) * 0.2
                || state == EmilyChaseState.BITE_CLOSURE && in <= this.timeline.ticks(state) * 0.55;
    }

    /**
     * Whether, not yet at his bite, he's caught up with her: bringing his head up now, his jaws would shut well past her
     * tail's end.
     *
     * @param gap     from his snout to her tail, on the level, along the way he's going
     * @param closing how fast it's closing, blocks a tick
     */
    public boolean caughtUp(double gap, double closing) {
        int ticks = this.timeline.ticks(EmilyChaseState.BITE_PREPARATION) + this.timeline.ticks(EmilyChaseState.UPWARD_LUNGE);
        EmilyChasePose poses = EmilyChasePose.get();
        double thrown = poses.pose(EmilyChaseState.BITE_CLOSURE, 0.0).at("snout", this.scale).z - this.swims;
        return gap - closing * ticks - thrown < -UNDER_TAIL - OVERSHOOT;
    }

    // ------------------------------------------------------------------ on paper

    /** One tick of a chase on paper: blocks and blocks a second. */
    public record Row(int tick, EmilyChaseState state, double herSpeed, double hisSpeed, double altitude, double snout, double snoutUp, double tail,
                      double tailUp, double gap) {
    }

    /** A whole one: {@code caught} the tick he has her (-1: she's away), and how near his jaws came while they could close. */
    public record Run(List<Row> rows, int caught, double clearance, int takeoff) {
        public Row at(int tick) {
            return this.rows.get(Mth.clamp(tick, 0, this.rows.size() - 1));
        }
    }

    /**
     * The chase flown out on paper, straight ahead, her pilot holding full power on the ticks {@code power} says. As the
     * real one goes, tick by tick, his bite early if he's caught up with her early.
     *
     * @param stops whether it ends as he has her (else his jaws go through her, and how far is known)
     */
    public Run simulate(EmilyFlight her, double distance, IntPredicate power, boolean stops) {
        return simulate(her, distance, power, stops, true);
    }

    /** @param whole every tick of it written down; else only his bite's worked out in full (quicker) */
    private Run simulate(EmilyFlight her, double distance, IntPredicate power, boolean stops, boolean whole) {
        EmilyChasePose poses = EmilyChasePose.get();
        Flown flown = new Flown(her, this.settings, this.climbPitch, this.climbTicks);
        List<Row> rows = new ArrayList<>();
        double z = flown.tail().z - distance - poses.pose(EmilyChaseState.AMBUSH_WAITING, 0.0).at("snout", this.scale).z;
        EmilyChaseState state = EmilyChaseState.UNDERWATER_APPROACH;
        int in = 0;
        double clearance = Double.MAX_VALUE;
        int caught = -1;
        int takeoff = -1;
        double aim = 0.0;
        List<AABB> before = List.of();
        for (int t = 1; t <= this.timeline.end + 400; t++) {
            flown.tick(power.test(t));
            if (takeoff < 0 && flown.flight.flying) {
                takeoff = t;
            }
            in++;
            if (in >= this.timeline.ticks(state)) {
                state = next(state);
                in = 0;
                if (state == EmilyChaseState.SUBMERGE) {
                    break;
                }
            }
            double his = this.speed * factor(state, in / (double) this.timeline.ticks(state));
            z += his;
            Vec3 tail = flown.tail();
            List<AABB> boxes = state.ordinal() >= EmilyChaseState.BITE_PREPARATION.ordinal() ? flown.boxes() : List.of();
            double gap = tail.z - z - this.swims;
            if (whole || state.ordinal() >= EmilyChaseState.BITE_PREPARATION.ordinal()) {
                double aimed = aim;
                aim = EmilyFlight.approach(aim, aiming(state) ? aim(tail.y + flown.flight.vy * ticksToBite(state, in)) : 0.0, AIMING);
                EmilyChasePose.Pose pose = poses.pose(state, this.timeline.clip(state, in));
                Vec3 origin = new Vec3(0.0, pose.rise + aim, z);
                Vec3 snout = EmilyChasePose.world(origin, 0.0F, pose.at("snout", this.scale));
                gap = tail.z - snout.z;
                if (biting(state, in)) {
                    clearance = Math.min(clearance, reach(pose, origin, 0.0F, this.scale, boxes));
                    // (and half way since the last tick, as the real one looks)
                    double half = in - 0.5;
                    if (half > 0.0) {
                        EmilyChasePose.Pose mid = poses.pose(state, this.timeline.clip(state, half));
                        clearance = Math.min(clearance, reach(mid, new Vec3(0.0, mid.rise + (aim + aimed) * 0.5, z - his * 0.5), 0.0F, this.scale, halfway(before, boxes)));
                    }
                }
                rows.add(new Row(t, state, flown.flight.speed, his * 20.0, flown.y + EmilyEntity.DRAFT, snout.z, snout.y, tail.z, tail.y, gap));
            }
            before = boxes;
            if (clearance <= 0.0 && caught < 0) {
                caught = t;
                if (stops) {
                    break;
                }
            }
            if (state.ordinal() < EmilyChaseState.BITE_PREPARATION.ordinal() && state.ordinal() >= EmilyChaseState.SWIM_ACCELERATION.ordinal()
                    && caughtUp(gap, his - flown.flight.speed / 20.0)) {
                state = EmilyChaseState.BITE_PREPARATION;
                in = 0;
            }
        }
        return new Run(rows, caught, clearance, takeoff);
    }

    /** How long it is, {@code in} ticks into {@code state}, till his jaws snap shut (ticks; 0: they are). */
    public double ticksToBite(EmilyChaseState state, double in) {
        return state == EmilyChaseState.BITE_PREPARATION ? this.timeline.ticks(state) - in + this.timeline.ticks(EmilyChaseState.UPWARD_LUNGE)
                : state == EmilyChaseState.UPWARD_LUNGE ? this.timeline.ticks(state) - in : 0.0;
    }

    /** What comes after {@code state}, his jaws having shut on nothing. */
    public static EmilyChaseState next(EmilyChaseState state) {
        return state == EmilyChaseState.MISSED_BITE_RECOVERY || state == EmilyChaseState.SUCCESSFUL_BITE ? EmilyChaseState.SUBMERGE
                : state == EmilyChaseState.SUBMERGE ? EmilyChaseState.COOLDOWN : EmilyChaseState.of(state.ordinal() + 1);
    }

    static List<AABB> halfway(List<AABB> a, List<AABB> b) {
        List<AABB> out = new ArrayList<>(a.size());
        for (int i = 0; i < a.size(); i++) {
            AABB p = a.get(i);
            AABB q = b.get(i);
            out.add(new AABB((p.minX + q.minX) * 0.5, (p.minY + q.minY) * 0.5, (p.minZ + q.minZ) * 0.5,
                    (p.maxX + q.maxX) * 0.5, (p.maxY + q.maxY) * 0.5, (p.maxZ + q.maxZ) * 0.5));
        }
        return out;
    }

    /** {@code run} as a table, a line every {@code every} ticks: what the developers' command and the tests write out. */
    public String report(Run run, int every) {
        StringBuilder s = new StringBuilder();
        s.append(String.format(Locale.ROOT, "his top speed %.2f blocks/s (%.4f a tick), his bite %.1f lower, her climb %.2f degrees for %d ticks, off the water at tick %d%n",
                this.speed * 20.0, this.speed, this.lower, this.climbPitch, this.climbTicks, run.takeoff()));
        s.append(" tick  seconds  state                 Emily b/s  Godzilla b/s  altitude  snout (ahead, up)   tail (ahead, up)    gap\n");
        for (int i = 0; i < run.rows().size(); i++) {
            Row r = run.rows().get(i);
            if (r.tick() % every != 0 && i != run.rows().size() - 1) {
                continue;
            }
            s.append(String.format(Locale.ROOT, "%5d  %7.2f  %-20s  %9.2f  %12.2f  %8.2f  %8.2f %7.2f    %8.2f %7.2f  %7.2f%n", r.tick(), r.tick() / 20.0,
                    r.state(), r.herSpeed(), r.hisSpeed(), r.altitude(), r.snout(), r.snoutUp(), r.tail(), r.tailUp(), r.gap()));
        }
        s.append(run.caught() < 0 ? String.format(Locale.ROOT, "away, %.2f blocks from his jaws", run.clearance())
                : String.format(Locale.ROOT, "caught at tick %d (%.2f s)", run.caught(), run.caught() / 20.0));
        return s.toString();
    }
}
