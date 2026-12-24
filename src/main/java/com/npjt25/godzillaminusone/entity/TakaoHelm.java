package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;

/**
 * How the Takao moves: thousands of tons of her. Her speed builds up evenly over half a minute and dies away over longer;
 * going astern while she has way on she's braked to a stop first, and lies there a moment before she gathers way the other
 * way. Her rudder takes seconds to go over, she turns by how fast she's going and how far it's over, slowly takes up the
 * turn and slowly gives it up, and leans out of it. Nothing here knows about the world: tested by itself.
 */
public final class TakaoHelm {
    /** Her engine telegraph. */
    public enum Throttle {
        FULL_ASTERN(-1.0), HALF_ASTERN(-0.5), SLOW_ASTERN(-0.25), STOP(0.0), DEAD_SLOW(0.1), SLOW(0.25), HALF(0.5), THREE_QUARTER(0.75), FULL(1.0);

        /** Of her full speed (ahead, or astern). */
        public final double share;

        Throttle(double share) {
            this.share = share;
        }

        public Throttle next(int by) {
            return values()[Mth.clamp(ordinal() + by, 0, values().length - 1)];
        }
    }

    /**
     * Blocks a second, seconds and degrees: her speeds ahead and astern, how long she takes to reach full speed and to lose
     * it, how fast she turns at full speed, how far her rudder goes over and how far she leans.
     */
    public record Settings(double speed, double astern, double accelerationTime, double stoppingTime, double turnRate, double rudder, double roll) {
        public static final Settings DEFAULT = new Settings(16.0, 5.0, 30.0, 40.0, 3.5, 35.0, 3.0);
    }

    /** How fast she turns (degrees a second of 3.5) by her speed (of full). */
    private static final double[][] TURNS = {{0.0, 0.0}, {0.1, 0.6}, {0.25, 1.2}, {0.5, 2.2}, {0.75, 3.0}, {1.0, 3.5}};
    private static final double RUDDER_OUT = 3.0;
    private static final double RUDDER_BACK = 2.5;
    /** Stopped, she lies this long before she gathers way the other way (ticks). */
    static final int PAUSE = 20;
    /** At full rudder she loses this much of her speed. */
    private static final double DRAG = 0.04;
    /** How slowly she takes up a turn, and comes out of it (seconds). */
    private static final double TURN_LAG = 2.0;
    private static final double HEEL_LAG = 1.6;
    /** She turns about a place this far ahead of her middle: her stern swings out. */
    public static final double PIVOT = 30.0;

    public Settings settings = Settings.DEFAULT;
    /** Blocks a second (astern: less than 0); degrees (to starboard: more than 0); degrees a second; degrees (leaning to starboard: more than 0). */
    public double speed;
    public double rudder;
    public double turning;
    public double heel;
    private int pause;

    /**
     * One tick. {@code power}: how much of her full speed her engines can give her (0: they're stopped, or dead);
     * {@code turn}: -1 hard to port, 1 hard to starboard.
     */
    public void step(Throttle throttle, double power, boolean anchored, double turn) {
        Settings s = this.settings;
        double gain = s.speed / s.accelerationTime / 20.0;
        double loss = s.speed / s.stoppingTime / 20.0;
        double wanted = power <= 0.0 || anchored ? 0.0
                : throttle.share >= 0.0 ? Math.min(throttle.share, power) * s.speed : Math.max(throttle.share, -power) * s.astern;
        wanted *= 1.0 - DRAG * Math.abs(this.rudder) / s.rudder * Math.min(1.0, Math.abs(this.speed) / s.speed * 1.5);
        if (this.pause > 0) {
            this.pause--;
        }
        if (this.speed != 0.0 && (wanted == 0.0 || Math.signum(wanted) != Math.signum(this.speed))) {
            // (dying away by itself; harder with her engines against it, or her anchor down)
            double brake = loss * (anchored ? 5.0 : wanted == 0.0 ? 1.0 : 1.0 + 1.5 * Math.min(1.0, Math.abs(throttle.share)));
            double was = this.speed;
            this.speed = approach(this.speed, 0.0, brake);
            if (this.speed == 0.0 && was != 0.0) {
                this.pause = PAUSE;
            }
        } else if (Math.abs(this.speed) < Math.abs(wanted)) {
            if (this.pause <= 0) {
                this.speed = approach(this.speed, wanted, wanted > 0.0 ? gain : gain * 0.6);
            }
        } else {
            this.speed = approach(this.speed, wanted, loss);
        }

        double over = Mth.clamp(turn, -1.0, 1.0) * s.rudder;
        boolean back = Math.abs(over) < Math.abs(this.rudder) || over * this.rudder < 0.0;
        this.rudder = approach(this.rudder, over, s.rudder / (back ? RUDDER_BACK : RUDDER_OUT) / 20.0);

        double rate = turnRate(Math.abs(this.speed) / s.speed) * s.turnRate / 3.5 * this.rudder / s.rudder * Math.signum(this.speed);
        this.turning += (rate - this.turning) / (TURN_LAG * 20.0);
        if (Math.abs(this.turning) < 0.002 && rate == 0.0) {
            this.turning = 0.0;
        }
        // (no way on her: she can't turn on the spot)
        double most = turnRate(Math.abs(this.speed) / s.speed) * s.turnRate / 3.5 + 0.05 * Math.min(1.0, Math.abs(this.speed));
        this.turning = Mth.clamp(this.turning, -most, most);

        double lean = -s.roll * (this.turning / s.turnRate) * Math.min(1.0, Math.abs(this.speed) / s.speed);
        this.heel += (Mth.clamp(lean, -s.roll, s.roll) - this.heel) / (HEEL_LAG * 20.0);
    }

    /** Runs into something: her way is gone. */
    public void stopped() {
        this.speed = 0.0;
        this.turning = 0.0;
        this.pause = PAUSE;
    }

    static double turnRate(double share) {
        for (int i = 1; i < TURNS.length; i++) {
            if (share <= TURNS[i][0]) {
                return Mth.lerp((share - TURNS[i - 1][0]) / (TURNS[i][0] - TURNS[i - 1][0]), TURNS[i - 1][1], TURNS[i][1]);
            }
        }
        return TURNS[TURNS.length - 1][1];
    }

    static double approach(double from, double to, double by) {
        return from < to ? Math.min(to, from + by) : Math.max(to, from - by);
    }
}
