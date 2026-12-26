package com.npjt25.godzillaminusone.storm;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One of King Ghidorah's storms: which it is and whose, where it is and where it's going, how it was set as it gathered, and
 * when it began to come and to go. The server keeps it (KingGhidorahStormController, saved with the world) and sends whoever
 * can see it the same thing; how solid it is, how far it's turned and where a journey's got to are sums on the time
 * (StormPlan), worked out alike on both sides. Times are the world's, in ticks.
 */
public final class Storm {
    public final UUID id;
    /** Whose it is (null: nobody's any more, and it's going). */
    @Nullable
    public UUID owner;
    public final long seed;

    // as it was set when it gathered: it keeps to that for as long as it's there
    public double radius = 300.0;
    public double thickness = 50.0;
    public double most = 1.0;
    public int layers = 3;
    public final double[] spin = {0.034, -0.024, 0.016};
    public double formation = 300.0;
    public double dissipation = 300.0;

    // where it is: its middle, its underside; and how fast that's changing (blocks a tick)
    public double x;
    public double z;
    public double base;
    public double vx;
    public double vz;
    public double vBase;

    /** When it began to gather; when it began to go (-1: it hasn't), and how solid it was then. */
    public long born;
    public long going = -1L;
    public double goingFrom;
    /** How far it had turned already as it began to gather (seconds: one brought back as it was going). */
    public double turnedBefore;

    /** The journey it's on, and when it set off (null: none). */
    @Nullable
    public StormPlan.Trip trip;
    public long tripFrom;
    private double tripSpeed;
    private double tripUp;
    private double tripDown;
    /** It churns and flashes more than usual from then till then: over a village, before he comes down. */
    public long stirFrom = -1L;
    public long stirTo = -1L;
    /** What he's at, for the debug overlay and the commands. */
    public StormPhase phase = StormPhase.INACTIVE;
    public StormFlight flight = StormFlight.NORMAL_FLIGHT;

    // ---- the server's alone
    /** When the next lot of lightning's due (-1: not drawn yet), and what's left to strike of the last: {when, x, z}. */
    public long nextLightning = -1L;
    public final List<double[]> strikes = new ArrayList<>();
    /** He himself, out of the world, carried on in it where nothing's loaded (null: he's in the world). */
    @Nullable
    public CompoundTag carried;
    /** Whether he's hidden inside it on its journey (else he's flying under it, in plain sight). */
    public boolean hides;
    /** The village it's bound for, and the ones he's destroyed. */
    @Nullable
    public BlockPos village;
    /** The ground's height under it, evened out; and where he was last (to know him gone from there). */
    public double ground = Double.NaN;
    @Nullable
    public Vec3 lastSeen;
    public int missing;
    /** Whether his entrance still needed it when he was last seen (KingGhidorahStormScript.needsStorm). */
    public boolean needed = true;
    /** Till then the world's kept running here and there ({@code keepHere}, {@code keepThere}: null, nowhere), wherever the players are. */
    public long keepUntil = -1L;
    @Nullable
    public Vec3 keepHere;
    @Nullable
    public Vec3 keepThere;
    /** Told those watching about it since anything but where it is changed. */
    public boolean told;

    /** He's about to go from {@code here} to {@code there}: neither's to stop dead for want of somebody near, for that long (ticks). */
    public void keep(Vec3 here, Vec3 there, long until) {
        this.keepHere = here;
        this.keepThere = there;
        this.keepUntil = until;
    }

    public Storm(UUID id, long seed) {
        this.id = id;
        this.seed = seed;
    }

    // ------------------------------------------------------------------ what it's like at a moment

    /** How solid it is (0 to 1). */
    public double opacity(double now) {
        if (this.going >= 0L) {
            return StormPlan.fading(this.goingFrom, now - this.going, this.dissipation);
        }
        return this.most * StormPlan.gathering(now - this.born, this.formation);
    }

    /** How much of it has still to gather (0: none, it's whole): coming together as it comes, coming apart as it goes. */
    public double apart(double now) {
        return 1.0 - Math.min(1.0, opacity(now) / Math.max(0.01, this.most));
    }

    /** How long its layers have been turning, in seconds at their full speed. */
    public double turning(double now) {
        double until = this.going >= 0L ? Math.min(now, this.going) : now;
        return this.turnedBefore + StormPlan.turning(Math.max(0.0, until - this.born) / 20.0, this.formation / 20.0,
                this.going >= 0L ? (now - this.going) / 20.0 : -1.0, this.dissipation / 20.0);
    }

    public boolean isGoing() {
        return this.going >= 0L;
    }

    public boolean isGone(double now) {
        return this.going >= 0L && now - this.going >= this.dissipation;
    }

    public boolean isWhole(double now) {
        return this.going < 0L && now - this.born >= this.formation;
    }

    /** How much more than usual it churns and flashes (0 to 1). */
    public double stir(double now) {
        if (this.stirFrom < 0L || now < this.stirFrom || now > this.stirTo + 60.0) {
            return 0.0;
        }
        return Math.min(StormPlan.smooth((now - this.stirFrom) / 30.0), 1.0 - StormPlan.smooth((now - this.stirTo) / 60.0));
    }

    public double top() {
        return this.base + this.thickness;
    }

    // ------------------------------------------------------------------ journeys

    /** Off to {@code toX}, {@code toZ} from where it is, at {@code speed} blocks a second. */
    public void setOff(double toX, double toZ, double speed, double accelerate, double decelerate, long now) {
        this.trip = new StormPlan.Trip(this.x, this.z, toX, toZ, speed, accelerate, decelerate);
        this.tripFrom = now;
        this.tripSpeed = speed;
        this.tripUp = accelerate;
        this.tripDown = decelerate;
        this.told = false;
    }

    /** On its way somewhere: it goes to {@code at} instead, from where it's got to, as fast. */
    public void redirect(BlockPos at, long now) {
        this.village = at;
        setOff(at.getX() + 0.5, at.getZ() + 0.5, this.tripSpeed, this.tripUp, this.tripDown, now);
    }

    /** Its journey's over, wherever it's got to: it goes on a little with the speed it had. */
    public void stopTrip(double now) {
        if (this.trip != null) {
            double t = (now - this.tripFrom) / 20.0;
            double v = this.trip.speed(t) / 20.0;
            double l = Math.max(1.0E-6, this.trip.length);
            this.vx = (this.trip.toX - this.trip.fromX) / l * v;
            this.vz = (this.trip.toZ - this.trip.fromZ) / l * v;
            this.trip = null;
            this.told = false;
        }
    }

    public double tripSeconds(double now) {
        return (now - this.tripFrom) / 20.0;
    }

    public boolean hasArrived(double now) {
        return this.trip != null && tripSeconds(now) >= this.trip.seconds();
    }

    /** How far it has to go still (blocks). */
    public double toGo(double now) {
        return this.trip == null ? 0.0 : this.trip.length - this.trip.along(tripSeconds(now));
    }

    // ------------------------------------------------------------------ coming and going

    /** From now on it fades away, from however solid it is. */
    public void go(long now) {
        if (this.going < 0L) {
            this.goingFrom = opacity(now);
            this.going = now;
            this.strikes.clear();
            this.nextLightning = -1L;
            this.stirFrom = -1L;
            this.phase = StormPhase.STORM_DISSIPATING;
            this.told = false;
        }
    }

    /** ...and, going, it comes back: gathers again, from however much of it's left. */
    public void comeBack(long now) {
        if (this.going >= 0L) {
            double solid = opacity(now);
            double turned = turning(now);
            this.going = -1L;
            this.born = now - Math.round(StormPlan.unsmooth(solid / Math.max(0.01, this.most)) * this.formation);
            this.turnedBefore = 0.0;
            this.turnedBefore = turned - turning(now);
            this.phase = StormPhase.STORM_FORMING;
            this.told = false;
        }
    }

    // ------------------------------------------------------------------ saved, and sent

    /** All of it anyone watching needs; and, {@code saved}, what only the server does. */
    public CompoundTag write(boolean saved) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", this.id);
        if (this.owner != null) {
            t.putUUID("Owner", this.owner);
        }
        t.putLong("Seed", this.seed);
        t.putDouble("Radius", this.radius);
        t.putDouble("Thickness", this.thickness);
        t.putDouble("Most", this.most);
        t.putInt("Layers", this.layers);
        for (int i = 0; i < 3; i++) {
            t.putDouble("Spin" + i, this.spin[i]);
        }
        t.putDouble("Formation", this.formation);
        t.putDouble("Dissipation", this.dissipation);
        t.putDouble("X", this.x);
        t.putDouble("Z", this.z);
        t.putDouble("Base", this.base);
        t.putDouble("Vx", this.vx);
        t.putDouble("Vz", this.vz);
        t.putDouble("VBase", this.vBase);
        t.putLong("Born", this.born);
        t.putLong("Going", this.going);
        t.putDouble("GoingFrom", this.goingFrom);
        t.putDouble("TurnedBefore", this.turnedBefore);
        if (this.trip != null) {
            t.putDouble("TripFromX", this.trip.fromX);
            t.putDouble("TripFromZ", this.trip.fromZ);
            t.putDouble("TripToX", this.trip.toX);
            t.putDouble("TripToZ", this.trip.toZ);
            t.putDouble("TripSpeed", this.tripSpeed);
            t.putDouble("TripUp", this.tripUp);
            t.putDouble("TripDown", this.tripDown);
            t.putLong("TripStart", this.tripFrom);
        }
        t.putLong("StirFrom", this.stirFrom);
        t.putLong("StirTo", this.stirTo);
        t.putString("Phase", this.phase.name());
        t.putString("Flight", this.flight.name());
        if (saved) {
            t.putLong("NextLightning", this.nextLightning);
            ListTag list = new ListTag();
            for (double[] s : this.strikes) {
                CompoundTag c = new CompoundTag();
                c.putDouble("At", s[0]);
                c.putDouble("X", s[1]);
                c.putDouble("Z", s[2]);
                list.add(c);
            }
            t.put("Strikes", list);
            if (this.carried != null) {
                t.put("Carried", this.carried.copy());
            }
            t.putBoolean("Hides", this.hides);
            t.putBoolean("Needed", this.needed);
            if (this.keepHere != null && this.keepThere != null) {
                t.putLong("KeepUntil", this.keepUntil);
                t.put("KeepHere", spot(this.keepHere));
                t.put("KeepThere", spot(this.keepThere));
            }
            if (this.village != null) {
                t.put("Village", NbtUtils.writeBlockPos(this.village));
            }
            if (!Double.isNaN(this.ground)) {
                t.putDouble("Ground", this.ground);
            }
        }
        return t;
    }

    public static Storm read(CompoundTag t) {
        Storm s = new Storm(t.getUUID("Id"), t.getLong("Seed"));
        s.update(t);
        s.nextLightning = t.contains("NextLightning") ? t.getLong("NextLightning") : -1L;
        for (Tag c : t.getList("Strikes", Tag.TAG_COMPOUND)) {
            CompoundTag k = (CompoundTag) c;
            s.strikes.add(new double[] {k.getDouble("At"), k.getDouble("X"), k.getDouble("Z")});
        }
        s.carried = t.contains("Carried") ? t.getCompound("Carried") : null;
        s.hides = t.getBoolean("Hides");
        s.needed = !t.contains("Needed") || t.getBoolean("Needed");
        if (t.contains("KeepUntil")) {
            s.keep(spot(t.getCompound("KeepHere")), spot(t.getCompound("KeepThere")), t.getLong("KeepUntil"));
        }
        s.village = t.contains("Village") ? NbtUtils.readBlockPos(t.getCompound("Village")) : null;
        s.ground = t.contains("Ground") ? t.getDouble("Ground") : Double.NaN;
        return s;
    }

    private static CompoundTag spot(Vec3 v) {
        CompoundTag t = new CompoundTag();
        t.putDouble("X", v.x);
        t.putDouble("Y", v.y);
        t.putDouble("Z", v.z);
        return t;
    }

    private static Vec3 spot(CompoundTag t) {
        return new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
    }

    /** (Client) what's new about it, as sent. */
    public void update(CompoundTag t) {
        this.owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
        this.radius = t.getDouble("Radius");
        this.thickness = t.getDouble("Thickness");
        this.most = t.getDouble("Most");
        this.layers = t.getInt("Layers");
        for (int i = 0; i < 3; i++) {
            this.spin[i] = t.getDouble("Spin" + i);
        }
        this.formation = t.getDouble("Formation");
        this.dissipation = t.getDouble("Dissipation");
        this.x = t.getDouble("X");
        this.z = t.getDouble("Z");
        this.base = t.getDouble("Base");
        this.vx = t.getDouble("Vx");
        this.vz = t.getDouble("Vz");
        this.vBase = t.getDouble("VBase");
        this.born = t.getLong("Born");
        this.going = t.getLong("Going");
        this.goingFrom = t.getDouble("GoingFrom");
        this.turnedBefore = t.getDouble("TurnedBefore");
        if (t.contains("TripStart")) {
            this.tripSpeed = t.getDouble("TripSpeed");
            this.tripUp = t.getDouble("TripUp");
            this.tripDown = t.getDouble("TripDown");
            this.trip = new StormPlan.Trip(t.getDouble("TripFromX"), t.getDouble("TripFromZ"), t.getDouble("TripToX"), t.getDouble("TripToZ"),
                    this.tripSpeed, this.tripUp, this.tripDown);
            this.tripFrom = t.getLong("TripStart");
        } else {
            this.trip = null;
        }
        this.stirFrom = t.getLong("StirFrom");
        this.stirTo = t.getLong("StirTo");
        this.phase = StormPhase.of(t.getString("Phase"));
        this.flight = StormFlight.of(t.getString("Flight"));
    }
}
