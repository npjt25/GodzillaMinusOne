package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One battle of Godzilla Minus One and the Takao, laid out where it's fought: where he was as it began, her course, and so
 * where each of them is and how they are at any moment of it ({@link #him}, {@link #ship}), out of {@link
 * TakaoEncounterScript}. The server makes it, and everyone's sent it: from there on it goes by the clock alone, the same
 * for all of them, however late they come.
 * <p>
 * Two sorts of time: {@code t}, ticks since it began; and {@code n}, the script's own ticks, which are the same but where
 * the script waits for something (his swim to her, as far as it is; his two roars, as long as they're set to be): {@link
 * #nominal}, {@link #actual}.
 */
public final class TakaoEncounterPlan {
    /** What of the script is stretched: his swim to her under the water, his roar aboard her, his last roar. */
    private static final double[][] STRETCHED = {{642.0, 742.0}, {900.0, 980.0}, {1720.0, 1880.0}};
    /** He turns to her guns; is off to her; has come to her; and, out of sight under the smoke, turns the way he'll come up. */
    private static final double TURNS = 232.0;
    private static final double TURNED = 340.0;
    private static final double SETS_OFF = 460.0;
    private static final double AT_HER = 760.0;
    /** Fighting back, how far off to the side he has her (degrees). */
    private static final double OFF_TO_THE_SIDE = 50.0;
    /** The tick her guns have him, for which way he turns. */
    private static final double UNDER_FIRE = 360.0;
    private static final int STEPS = 96;

    private final TakaoEncounterScript script = TakaoEncounterScript.get();

    /** Where he was as it began, which way he faced, and how far above where the script has him then. */
    private final double x;
    private final double z;
    private final float yaw;
    private final double lift;
    /** Which way he turns to whoever he's after, and how far on towards them he comes as he rises. */
    private final float face;
    private final double surge;
    /** 1: she's on his right, and he boards her from starboard; -1: the other way round. */
    public final int side;
    /** The water's surface. */
    public final double sea;
    /** Where she comes from, which way she's heading, and how fast (blocks a tick). */
    private final double shipX;
    private final double shipZ;
    public final float course;
    private final double speed;
    /** How far she leans, of what the script says. */
    private final double leans;
    /** How fast he swims to her, and comes up at her (blocks a tick). */
    private final double pursuit;
    private final double breach;
    /** How long each of {@link #STRETCHED} takes (ticks). */
    private final double[] lengths;
    /** Which way he comes up after it; NaN: as he went down. */
    private final float last;

    // his way to her
    private final float guns;
    private final Vec3[] way = new Vec3[4];
    private final double[] along = new double[STEPS + 1];
    private final double[] swum = new double[(int) (AT_HER - SETS_OFF) + 1];

    private TakaoEncounterPlan(double x, double z, float yaw, double lift, float face, double surge, int side, double sea, double shipX, double shipZ,
                               float course, double speed, double leans, double pursuit, double breach, double[] lengths, float last) {
        this.x = x;
        this.z = z;
        this.yaw = yaw;
        this.lift = lift;
        this.face = face;
        this.surge = surge;
        this.side = side < 0 ? -1 : 1;
        this.sea = sea;
        this.shipX = shipX;
        this.shipZ = shipZ;
        this.course = course;
        this.speed = speed;
        this.leans = leans;
        this.pursuit = pursuit;
        this.breach = breach;
        this.lengths = lengths.clone();
        this.last = last;

        Vec3 from = stands(SETS_OFF);
        Vec3 her = shipBase(UNDER_FIRE).subtract(from);
        this.guns = yawOf(her) - (float) (OFF_TO_THE_SIDE * this.side);
        Vec3 to = station(AT_HER);
        Vec3 ends = station(AT_HER + 1.0).subtract(station(AT_HER - 1.0)).scale(0.5);
        double far = to.distanceTo(from);
        this.way[0] = from;
        this.way[3] = to;
        this.way[2] = to.subtract(ends.normalize().scale(far * 0.35));
        this.way[1] = from.add(this.way[2].subtract(from).normalize().scale(far * 0.3));
        Vec3 last1 = from;
        for (int i = 1; i <= STEPS; i++) {
            Vec3 p = curve(i / (double) STEPS);
            this.along[i] = this.along[i - 1] + p.distanceTo(last1);
            last1 = p;
        }
        if (this.lengths[0] <= 0.0) {
            // (as long as it takes him at the speeds he's to go at, within reason)
            double apart = 0.0;
            double there = 0.0;
            for (int i = 0; i < this.swum.length - 1; i++) {
                double n = SETS_OFF + i + 0.5;
                if (n > STRETCHED[0][0] && n < STRETCHED[0][1]) {
                    there += pace(n, ends.length());
                } else {
                    apart += pace(n, ends.length());
                }
            }
            this.lengths[0] = (STRETCHED[0][1] - STRETCHED[0][0]) * Mth.clamp((this.along[STEPS] - apart) / there, 0.5, 2.2);
        }
        double f = this.lengths[0] / (STRETCHED[0][1] - STRETCHED[0][0]);
        for (int i = 1; i < this.swum.length; i++) {
            double n = SETS_OFF + i - 0.5;
            this.swum[i] = this.swum[i - 1] + pace(n, ends.length()) * (n > STRETCHED[0][0] && n < STRETCHED[0][1] ? f : 1.0);
        }
        double whole = this.along[STEPS] / this.swum[this.swum.length - 1];
        for (int i = 0; i < this.swum.length; i++) {
            this.swum[i] *= whole;
        }
    }

    /**
     * One laid out: he's at {@code at}, facing {@code yaw}, in water whose surface is at {@code sea}; turns to {@code face},
     * coming on {@code surge} blocks; she comes from {@code bearing} degrees off that way, on his right ({@code side} 1) or
     * his left (-1), {@code distance} blocks off, on a course that takes her past him at {@code closest} blocks, from ahead
     * of him to behind. The speeds in blocks a second, the lengths in seconds.
     */
    public static TakaoEncounterPlan lay(Vec3 at, float yaw, double sea, float face, double surge, int side, double bearing, double distance, double closest,
                                  double speed, double roll, double pursuit, double breach, double boardingRoar, double finalRoar) {
        double lift = at.y - sea - TakaoEncounterScript.get().rise(0.0);
        Vec3 middle = at.add(Vec3.directionFromRotation(0.0F, face).scale(surge));
        float to = face + (float) (bearing * side);
        Vec3 her = middle.add(Vec3.directionFromRotation(0.0F, to).scale(distance));
        // (straight at him, and off to the side that leaves him on her starboard side, or her port one)
        float course = Mth.wrapDegrees(to + 180.0F + (float) (Math.toDegrees(Math.asin(Math.min(0.95, closest / distance))) * -side));
        return new TakaoEncounterPlan(at.x, at.z, yaw, lift, face, surge, side, sea, her.x, her.z, course, speed / 20.0, roll / 25.0, pursuit / 20.0,
                breach / 20.0, new double[] {0.0, boardingRoar * 20.0, finalRoar * 20.0}, Float.NaN);
    }

    /** The same, but that he comes up facing {@code last}. */
    TakaoEncounterPlan comingUp(float last) {
        return new TakaoEncounterPlan(this.x, this.z, this.yaw, this.lift, this.face, this.surge, this.side, this.sea, this.shipX, this.shipZ, this.course,
                this.speed, this.leans, this.pursuit, this.breach, this.lengths, last);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("X", this.x);
        tag.putDouble("Z", this.z);
        tag.putFloat("Yaw", this.yaw);
        tag.putDouble("Lift", this.lift);
        tag.putFloat("Face", this.face);
        tag.putDouble("Surge", this.surge);
        tag.putInt("Side", this.side);
        tag.putDouble("Sea", this.sea);
        tag.putDouble("ShipX", this.shipX);
        tag.putDouble("ShipZ", this.shipZ);
        tag.putFloat("Course", this.course);
        tag.putDouble("Speed", this.speed);
        tag.putDouble("Leans", this.leans);
        tag.putDouble("Pursuit", this.pursuit);
        tag.putDouble("Breach", this.breach);
        for (int i = 0; i < this.lengths.length; i++) {
            tag.putDouble("Length" + i, this.lengths[i]);
        }
        tag.putBoolean("Turns", !Float.isNaN(this.last));
        tag.putFloat("Last", Float.isNaN(this.last) ? 0.0F : this.last);
        return tag;
    }

    static TakaoEncounterPlan load(CompoundTag tag) {
        double[] lengths = new double[STRETCHED.length];
        for (int i = 0; i < lengths.length; i++) {
            lengths[i] = Math.max(1.0, tag.getDouble("Length" + i));
        }
        return new TakaoEncounterPlan(tag.getDouble("X"), tag.getDouble("Z"), tag.getFloat("Yaw"), tag.getDouble("Lift"), tag.getFloat("Face"),
                tag.getDouble("Surge"), tag.getInt("Side"), tag.getDouble("Sea"), tag.getDouble("ShipX"), tag.getDouble("ShipZ"), tag.getFloat("Course"),
                tag.getDouble("Speed"), tag.getDouble("Leans"), tag.getDouble("Pursuit"), tag.getDouble("Breach"), lengths,
                tag.getBoolean("Turns") ? tag.getFloat("Last") : Float.NaN);
    }

    // ------------------------------------------------------------------ its time

    /** The script's tick, {@code t} ticks after it began. */
    public double nominal(double t) {
        double more = 0.0;
        for (int i = 0; i < STRETCHED.length; i++) {
            double a = STRETCHED[i][0];
            double b = STRETCHED[i][1];
            if (t <= a + more) {
                break;
            }
            if (t < a + more + this.lengths[i]) {
                return a + (t - a - more) * (b - a) / this.lengths[i];
            }
            more += this.lengths[i] - (b - a);
        }
        return t - more;
    }

    /** How long after it began (ticks) the script's tick {@code n} is. */
    public double actual(double n) {
        double t = n;
        for (int i = 0; i < STRETCHED.length; i++) {
            double a = STRETCHED[i][0];
            double b = STRETCHED[i][1];
            t += (Mth.clamp(n, a, b) - a) * (this.lengths[i] / (b - a) - 1.0);
        }
        return t;
    }

    /** How long it all is (ticks). */
    public int length() {
        return (int) Math.ceil(actual(this.script.end()));
    }

    // ------------------------------------------------------------------ her

    private static double smooth(double k) {
        double x = Mth.clamp(k, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }

    static float yawOf(Vec3 dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    /** Ahead of her; and to the side he boards her from. */
    private Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, this.course);
    }

    private Vec3 aside() {
        return Vec3.directionFromRotation(0.0F, this.course + 90.0F * this.side);
    }

    /** Her middle, on the water, at {@code n}. */
    public Vec3 shipBase(double n) {
        return new Vec3(this.shipX, this.sea, this.shipZ).add(forward().scale(this.speed * this.script.gone(n))).add(aside().scale(-this.script.shove(n)));
    }

    /** How she lies at {@code n} (the sea's own movement in her not in it: {@link #still}). */
    public TakaoPose ship(double n) {
        return new TakaoPose(shipBase(n).add(0.0, -this.script.dip(n), 0.0), this.course, this.script.bow(n), this.script.roll(n) * this.side * this.leans);
    }

    /** How much of the sea's own movement he keeps out of her by holding on to her: 0, none of it. */
    public double still(double n) {
        return smooth((n - 735.0) / 45.0) * (1.0 - smooth((n - 1260.0) / 60.0));
    }

    /** How fast she's going (blocks a second). */
    public double shipSpeed(double n) {
        return this.speed * 20.0 * this.script.way(n);
    }

    /** A place on her (to starboard, up, forward) that's {@code anchor} in the script, on the side he's boarded her from. */
    public Vec3 anchor(String anchor) {
        Vec3 at = this.script.anchor(anchor);
        return new Vec3(at.x * this.side, at.y, at.z);
    }

    // ------------------------------------------------------------------ him

    /** Him at one moment: where his model's origin is, which way he faces, how he holds himself. */
    public record Him(double n, Vec3 origin, float yaw, ModelPoses.Pose pose) {
        /** A place on him ({@link ModelPoses}), in the world. */
        public Vec3 at(String point) {
            return ModelPoses.world(this.origin, this.yaw, this.pose.at(point, 1.0));
        }

        /** {to his right, up, ahead} of him, in the world. */
        public Vec3 off(double right, double up, double ahead) {
            return ModelPoses.world(this.origin, this.yaw, new Vec3(right, up, ahead)).subtract(this.origin);
        }
    }

    public Him him(double n) {
        return new Him(n, origin(n), yaw(n), this.script.posed(n, this.side));
    }

    /** Where he stands, before he's off to her (on the water). */
    private Vec3 stands(double n) {
        return new Vec3(this.x, this.sea, this.z).add(Vec3.directionFromRotation(0.0F, this.face).scale(this.surge * smooth(n / 120.0)));
    }

    /** Where he is against her: beside her, at her, under her (on the water). */
    private Vec3 station(double n) {
        return shipBase(n).add(forward().scale(this.script.along)).add(aside().scale(this.script.out(n)));
    }

    /** How fast he goes to her: blocks, each of the script's ticks. */
    private double pace(double n, double ends) {
        double[][] keys = {{SETS_OFF, 0.0}, {500.0, 0.35}, {580.0, 0.7}, {642.0, 0.7}, {680.0, this.pursuit}, {715.0, this.pursuit}, {742.0, this.breach}, {AT_HER, ends}};
        for (int i = 1; i < keys.length; i++) {
            if (n <= keys[i][0]) {
                return Mth.lerp((n - keys[i - 1][0]) / (keys[i][0] - keys[i - 1][0]), keys[i - 1][1], keys[i][1]);
            }
        }
        return ends;
    }

    private Vec3 curve(double u) {
        double v = 1.0 - u;
        return this.way[0].scale(v * v * v).add(this.way[1].scale(3.0 * v * v * u)).add(this.way[2].scale(3.0 * v * u * u)).add(this.way[3].scale(u * u * u));
    }

    /** How far along his curve to her he is at {@code n}, 0 to 1. */
    private double part(double n) {
        double x = Mth.clamp(n - SETS_OFF, 0.0, this.swum.length - 1.0);
        int i = Math.min((int) x, this.swum.length - 2);
        double far = Mth.lerp(x - i, this.swum[i], this.swum[i + 1]);
        int lo = 0;
        int hi = STEPS;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (this.along[mid] <= far) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double step = this.along[hi] - this.along[lo];
        return (lo + (step < 1.0E-6 ? 0.0 : Mth.clamp((far - this.along[lo]) / step, 0.0, 1.0))) / STEPS;
    }

    public Vec3 origin(double n) {
        double up = this.script.rise(n) + this.lift * (1.0 - smooth(n / 24.0));
        Vec3 on = n <= SETS_OFF ? stands(n) : n < AT_HER ? curve(part(n)) : station(n);
        return on.add(0.0, up, 0.0);
    }

    /** Facing her side, square on. */
    private float boards() {
        return this.course - 90.0F * this.side;
    }

    public float yaw(double n) {
        if (n <= SETS_OFF) {
            float yaw = Mth.rotLerp((float) smooth((n - 10.0) / 90.0), this.yaw, this.face);
            return Mth.wrapDegrees(Mth.rotLerp((float) smooth((n - TURNS) / (TURNED - TURNS)), yaw, this.guns));
        }
        if (n < AT_HER) {
            double u = part(n);
            Vec3 on = curve(Math.min(1.0, u + 0.01)).subtract(curve(Math.max(0.0, u - 0.01)));
            float yaw = Mth.rotLerp((float) smooth((n - SETS_OFF) / 70.0), this.guns, yawOf(on));
            return Mth.wrapDegrees(Mth.rotLerp((float) smooth((n - 712.0) / 48.0), yaw, boards()));
        }
        return Mth.wrapDegrees(Float.isNaN(this.last) ? boards() : Mth.rotLerp((float) smooth((n - 1475.0) / 125.0), boards(), this.last));
    }

    /** Which way he'll have come up if nobody says otherwise. */
    float boardingYaw() {
        return Mth.wrapDegrees(boards());
    }

    /** Where {@code shot} lands, in the world. */
    public Vec3 lands(TakaoEncounterScript.Shot shot) {
        Him him = him(shot.at());
        Vec3 off = him.off(shot.right() * this.side, shot.up(), shot.ahead());
        if (shot.water()) {
            // (round about his back, which is where he is to be seen)
            Vec3 back = him.at("hips");
            return new Vec3(back.x + off.x, this.sea, back.z + off.z);
        }
        return him.at(shot.point()).add(off);
    }

    /** How far he swims to her (blocks), for {@code status}. */
    public double swim() {
        return this.along[STEPS];
    }

    public double approachSeconds() {
        return this.lengths[0] / 20.0;
    }
}
