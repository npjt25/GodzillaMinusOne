package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;

/**
 * How the Kawanishi H8K2 "Emily" flies: one {@link #step} a server tick (speeds in blocks a second, angles in degrees),
 * no world in it, so it can be tested on its own. After the flight model that came with the owner's Emily model.
 *
 * <p>From rest on the water, full power held, she gains takeoff speed / (takeoff time x 20) every tick, so she's at
 * 24 blocks a second on tick 240 exactly, and lifts off then: by her speed alone, never by how long she's been running
 * (let go of the power and she loses way; hit something and it's lost). She's then helped into a climb for two seconds,
 * and her nose handed over to the pilot over the next two.
 */
public final class EmilyFlight {
    /** What she's doing, for the instruments, the sounds and the monsters. */
    public enum State {
        ENGINE_OFF, STARTING, TAXIING, ACCELERATING, PLANING, ROTATING, TAKING_OFF, AIRBORNE, STALL, LANDING
    }

    /** Her figures (the config's, made to agree with each other: {@link #checked}). */
    public record Settings(int takeoffTicks, double takeoffSpeed, double cruiseSpeed, double maximumSpeed, double minimumSpeed,
                           double airAcceleration, double maximumBank, double maximumPitch, double takeoffRpm, double maximumRpm,
                           double idleRpm, double spoolUp, double spoolDown) {
        public static final Settings DEFAULT = checked(12.0, 24.0, 32.0, 48.0, 20.0, 2.4, 24.0, 18.0, 820.0, 980.0, 360.0, 240.0, 140.0);

        /** Contradictions ironed out: slowest flight &lt; takeoff &lt; top speed, cruise between them, idle &lt;= takeoff &lt;= top rpm. */
        public static Settings checked(double takeoffSeconds, double takeoff, double cruise, double maximum, double minimum, double air,
                                       double bank, double pitch, double takeoffRpm, double maximumRpm, double idleRpm, double up, double down) {
            double off = Math.max(4.0, takeoff);
            double max = Math.max(off + 1.0, maximum);
            double min = Mth.clamp(minimum, 2.0, off - 1.0);
            double rpmOff = Math.max(1.0, takeoffRpm);
            return new Settings(Math.max(20, (int) Math.round(takeoffSeconds * 20.0)), off, Mth.clamp(cruise, min, max), max, min,
                    Math.max(0.1, air), Math.max(0.0, bank), Math.max(1.0, pitch), rpmOff, Math.max(rpmOff, maximumRpm),
                    Mth.clamp(idleRpm, 0.0, rpmOff), Math.max(1.0, up), Math.max(1.0, down));
        }

        /** The same aircraft, taking off in {@code ticks} and gaining {@code air} blocks a second a second once she's up. */
        public Settings laboured(int ticks, double air) {
            return new Settings(Math.max(20, ticks), this.takeoffSpeed, this.cruiseSpeed, this.maximumSpeed, this.minimumSpeed, air, this.maximumBank,
                    this.maximumPitch, this.takeoffRpm, this.maximumRpm, this.idleRpm, this.spoolUp, this.spoolDown);
        }
    }

    public static final float FLAPS_DOWN = 24.0F;
    /** Ticks she's helped up off the water for, and over how many more her nose is handed to the pilot. */
    public static final int CLIMB_TICKS = 40;
    private static final int HAND_OVER = 40;
    public static final double CLIMB_PITCH = 10.0;
    /** Resting on the water, planing she rides this much higher (blocks). */
    private static final double PLANING_RISE = 0.3;
    private static final double TOLERANCE = 1.0E-7;
    /** What her cruise control can be set to, percent of full throttle, in the order its key goes through them. */
    public static final int[] CRUISES = {67, 55, 45, 35};
    /** Cruising, she stays up at speeds this much under the one it's set to (its flaps out, slower than she'd fly otherwise). */
    private static final double CRUISE_MARGIN = 0.9;

    /** What its key sets it to next after {@code percent}: each in turn, then off (0). */
    public static int nextCruise(int percent) {
        for (int i = 0; i < CRUISES.length; i++) {
            if (percent == CRUISES[i]) {
                return i + 1 < CRUISES.length ? CRUISES[i + 1] : 0;
            }
        }
        return CRUISES[0];
    }

    public Settings settings = Settings.DEFAULT;
    /** How steeply, and how long (ticks), she's helped up off the water: Godzilla after her, she's slower to get away. */
    public double climbPitch = CLIMB_PITCH;
    public int climbTicks = CLIMB_TICKS;
    public double speed;
    public double rpm;
    /** Nose up. */
    public double pitch;
    /** Leaning to the right. */
    public double bank;
    /** Up, blocks a tick. */
    public double vy;
    public double flap;
    public double throttle;
    /** The rudder, right 1, left -1. */
    public double steer;
    /** Turning to the right, degrees a tick. */
    public double yawRate;
    public boolean flying;
    /**
     * Her cruise control: the share of full throttle she's to hold by herself in the air (one of {@link #CRUISES}); 0: off.
     * It holds the speed that share of her top speed is, up or down to it. W still opens her right up for as long as it's
     * held; S takes it off.
     */
    public double cruise;
    /** Ticks of her climb out left (from CLIMB_TICKS), then on down to -HAND_OVER as it's handed over. */
    public int climb = -HAND_OVER;
    /** Down on the water and still running off her speed: she can't lift off again till she has. */
    public boolean landing;
    private boolean onWater;
    private boolean powered;
    private double altitude;

    static double approach(double x, double goal, double by) {
        return x + Mth.clamp(goal - x, -by, by);
    }

    /** Another, flying exactly as she is now: what she'd do can be worked out on it without touching her. */
    public EmilyFlight copy() {
        EmilyFlight f = new EmilyFlight();
        f.settings = this.settings;
        f.climbPitch = this.climbPitch;
        f.climbTicks = this.climbTicks;
        f.speed = this.speed;
        f.rpm = this.rpm;
        f.pitch = this.pitch;
        f.bank = this.bank;
        f.vy = this.vy;
        f.flap = this.flap;
        f.throttle = this.throttle;
        f.steer = this.steer;
        f.yawRate = this.yawRate;
        f.flying = this.flying;
        f.cruise = this.cruise;
        f.climb = this.climb;
        f.landing = this.landing;
        f.onWater = this.onWater;
        f.powered = this.powered;
        f.altitude = this.altitude;
        return f;
    }

    /** Whether her engines were given full power last tick: by her pilot, never by the sea or whatever's struck her. */
    public boolean isPowered() {
        return this.powered;
    }

    /**
     * One tick.
     *
     * @param power    the pilot holding W; {@code brake} S (it wins)
     * @param turn     1 right, -1 left
     * @param nose     where the pilot points her nose (up)
     * @param gap      how far her hull is above where it rests on the water (negative: too deep); huge: no water near
     * @param altitude how far she is above whatever's below her
     * @param manned   whether there's a pilot
     * @return whether she came down on the water this tick
     */
    public boolean step(boolean power, boolean brake, double turn, double nose, double gap, double altitude, boolean manned) {
        Settings s = this.settings;
        power &= !brake;
        this.powered = power;
        if (brake) {
            this.cruise = 0.0;
        }
        this.altitude = altitude;
        boolean touched = false;
        if (this.flying && this.climb <= 0 && gap <= 0.0 && this.vy <= 0.0) {
            this.flying = false;
            this.landing = true;
            this.climb = -HAND_OVER;
            this.cruise = 0.0;
            touched = true;
        }
        this.onWater = gap <= 0.85;
        if (!this.flying && !this.onWater && altitude > 1.0) {
            this.flying = true;         // (nothing under her: off a fall, or put down in the air)
        }
        if (!this.flying) {
            onTheWater(s, power, brake, gap);
        } else {
            inTheAir(s, power, brake, nose, manned);
        }
        this.steer = approach(this.steer, turn, 0.06);
        this.bank = approach(this.bank, this.flying ? this.steer * s.maximumBank() : 0.0, 1.0);
        // (in the air she turns by leaning into it; on the water by her rudder, once there's way on her)
        double turning = this.flying ? (s.maximumBank() <= 0.0 ? this.steer : this.bank / s.maximumBank()) * 1.2 * Math.min(1.0, this.speed / 12.0)
                : this.onWater ? this.steer * 0.68 * Math.min(1.0, this.speed / 6.0) : 0.0;
        this.yawRate = approach(this.yawRate, turning, 0.08);
        double t = this.speed / s.takeoffSpeed();
        boolean flaps = !this.flying ? this.landing || power && t > 0.4 : this.climb > 0 || this.speed < s.minimumSpeed() + 3.0
                || altitude < 12.0 && this.vy < 0.0 && this.speed < s.takeoffSpeed() + 6.0;
        this.flap = approach(this.flap, flaps ? FLAPS_DOWN : 0.0, 0.3);
        this.throttle = approach(this.throttle, power ? 1.0 : brake || !manned ? 0.0
                : this.flying ? this.cruise > 0.0 ? this.cruise : s.cruiseSpeed() / s.maximumSpeed() : 0.0, 0.05);
        double target = power || this.flying || this.speed > 0.05 ? targetRpm(s, this.speed) : 0.0;
        this.rpm = approach(this.rpm, target, (target > this.rpm ? s.spoolUp() : s.spoolDown()) / 20.0);
        return touched;
    }

    public static double targetRpm(Settings s, double speed) {
        double over = Mth.clamp((speed - s.takeoffSpeed()) / (s.maximumSpeed() - s.takeoffSpeed()), 0.0, 1.0);
        return s.idleRpm() + Math.min(1.0, speed / s.takeoffSpeed()) * (s.takeoffRpm() - s.idleRpm()) + over * (s.maximumRpm() - s.takeoffRpm());
    }

    private void onTheWater(Settings s, boolean power, boolean brake, double gap) {
        double off = s.takeoffSpeed();
        if (!this.onWater) {
            this.speed = approach(this.speed, 0.0, 0.6);        // (aground: her engines won't shift her)
        } else if (this.landing) {
            this.speed = approach(this.speed, 0.0, brake ? 0.3 : 0.2);
            this.landing = this.speed > (power ? off - 2.0 : 4.0);
        } else if (power) {
            this.speed = approach(this.speed, off, off / s.takeoffTicks());
        } else {
            this.speed = approach(this.speed, 0.0, brake ? 0.25 : 0.08);
        }
        double t = this.speed / off;
        this.pitch = approach(this.pitch, 2.0 * Math.min(1.0, t * 1.5) + 7.0 * Mth.clamp((t - 5.0 / 6.0) * 6.0, 0.0, 1.0), 0.25);
        if (this.onWater) {
            this.vy = approach(this.vy, Mth.clamp((PLANING_RISE * Mth.clamp(t * 1.4 - 0.3, 0.0, 1.0) - gap) * 0.3, -0.15, 0.15), 0.12);
        } else {
            this.vy = approach(this.vy, -0.5, 0.04);
        }
        if (power && this.onWater && !this.landing && this.speed >= off - TOLERANCE) {
            this.speed = off;
            this.flying = true;
            this.climb = this.climbTicks;
            this.vy = Math.max(this.vy, 0.02);
        }
    }

    private void inTheAir(Settings s, boolean power, boolean brake, double nose, boolean manned) {
        boolean cruising = this.cruise > 0.0 && manned && !power && !brake;
        double wanted = brake || !manned ? 0.0 : power ? s.maximumSpeed() : cruising ? cruiseSpeed() : Math.min(this.speed, s.cruiseSpeed());
        this.speed = approach(this.speed, wanted, brake ? 0.17 : power || cruising && this.speed < wanted ? s.airAcceleration() / 20.0 : cruising ? 0.1 : 0.05);
        if (!power && !brake && this.speed < slowest()) {
            this.speed = Math.max(0.0, this.speed - 0.025);
        }
        double lift = lift();
        double target = Mth.clamp(manned ? nose : -3.0, -s.maximumPitch(), s.maximumPitch());
        if (brake && this.climb > 0) {
            this.climb = 0;
        }
        if (this.climb > -HAND_OVER) {
            double hers = Mth.clamp((this.climb + HAND_OVER) / (double) HAND_OVER, 0.0, 1.0);
            target = Mth.lerp(hers, target, Math.min(this.climbPitch, s.maximumPitch()));
            this.climb--;
        }
        // (too slow, her nose drops whatever he does)
        target = Math.min(target, Mth.lerp(lift, -14.0, s.maximumPitch()));
        this.pitch = approach(this.pitch, target, 0.55);
        this.vy = approach(this.vy, this.speed / 20.0 * Math.sin(Math.toRadians(this.pitch)) * lift - (1.0 - lift) * 0.48, 0.025);
    }

    /** What her cruise control holds her at, blocks a second; 0: it's off. */
    public double cruiseSpeed() {
        return this.cruise * this.settings.maximumSpeed();
    }

    /** How slowly she can fly: slower with her cruise control set to less than that, her flaps out. */
    public double slowest() {
        double min = this.settings.minimumSpeed();
        return this.cruise > 0.0 ? Math.min(min, Math.max(2.0, cruiseSpeed() * CRUISE_MARGIN)) : min;
    }

    /** How much of her weight her wings carry: all of it from her slowest flying speed, none 8 blocks a second under it. */
    public double lift() {
        double min = slowest();
        double none = Math.max(0.0, min - 8.0);
        return Mth.clamp((this.speed - none) / (min - none), 0.0, 1.0);
    }

    public boolean isOnWater() {
        return !this.flying && this.onWater;
    }

    /** How near she is to taking off, by her speed (0 to 1: 12 of 24 blocks a second is half way). */
    public double takeoffProgress() {
        return this.flying ? 1.0 : Mth.clamp(this.speed / this.settings.takeoffSpeed(), 0.0, 1.0);
    }

    /** She has run into something: {@code left} of her speed is left. */
    public void struck(double left) {
        this.speed *= left;
        this.climb = Math.min(this.climb, 0);
    }

    public State state() {
        Settings s = this.settings;
        if (this.flying) {
            return this.climb > 0 ? State.TAKING_OFF : this.speed < slowest() - 0.5 ? State.STALL
                    : this.altitude < 14.0 && this.vy < -0.02 && !this.powered ? State.LANDING : State.AIRBORNE;
        }
        double t = this.speed / s.takeoffSpeed();
        if (this.landing) {
            return State.LANDING;
        } else if (this.rpm < 1.0 && this.speed < 0.05) {
            return State.ENGINE_OFF;
        } else if (this.powered) {
            return t < 1.0 / 12.0 && this.rpm < s.idleRpm() ? State.STARTING : t < 5.0 / 12.0 ? State.ACCELERATING
                    : t < 5.0 / 6.0 ? State.PLANING : State.ROTATING;
        }
        return State.TAXIING;
    }
}
