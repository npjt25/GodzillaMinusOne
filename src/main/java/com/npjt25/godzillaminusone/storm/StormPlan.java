package com.npjt25.godzillaminusone.storm;

/**
 * When and where of King Ghidorah's storm and his flights through it, as sums alone (no class of the game's in here): how
 * much of the storm there is, how far it's turned, its journeys, his way down out of it to the ground and up into it. The
 * server and every client work the same sums from the same few numbers, so they agree about him to the fraction of a tick,
 * whoever comes along half way through.
 */
public final class StormPlan {
    /** 0 to 1, gently away from the one and gently up to the other. */
    public static double smooth(double u) {
        double k = Math.max(0.0, Math.min(1.0, u));
        return k * k * (3.0 - 2.0 * k);
    }

    /** What {@link #smooth} was at when it gave {@code value}: to turn a storm half gone back into one half come. */
    public static double unsmooth(double value) {
        double v = Math.max(0.0, Math.min(1.0, value));
        return 0.5 - Math.sin(Math.asin(1.0 - 2.0 * v) / 3.0);
    }

    /** How solid it is {@code born} ticks after it began to gather: all of it at once, its size never changing. */
    public static double gathering(double born, double formation) {
        return smooth(formation <= 0.0 ? 1.0 : born / formation);
    }

    /** ...and {@code fading} ticks after it began to go, from as solid as it was then: the same, run backwards. */
    public static double fading(double from, double fading, double dissipation) {
        return from * (1.0 - smooth(dissipation <= 0.0 ? 1.0 : fading / dissipation));
    }

    /** How far out the pieces of it come from (blocks), those that come from nearest; and how much further the furthest do. */
    public static final double COMES_FROM = 70.0;
    public static final double COMES_FURTHER = 110.0;

    /**
     * How far one piece of it has come into its place (0: not begun; 1: there), {@code together} being how much of the whole storm
     * has gathered and {@code own} a number of the piece's own, 0 to 1: they come one after another, not all at once. As it goes, the
     * same backwards: they drift off again and thin away. (Shaders storm_billow.vsh and storm_cloud.vsh have the same sums.)
     */
    public static double come(double together, double own) {
        return smooth((together - 0.55 * own) / 0.45);
    }

    /** How solid all of it's drawn (0 to 1): it fades in over the first two thirds, as the first of it drifts in. */
    public static double solid(double together) {
        return smooth(together / 0.65);
    }

    /**
     * How long its layers have been turning, in seconds at their full speed: they gather speed as it comes, and lose it
     * as it goes (the page's cloud time).
     *
     * @param born   seconds since it began to gather, to when it began to go (or now)
     * @param going  seconds since it began to go (under 0: it hasn't)
     */
    public static double turning(double born, double formation, double going, double dissipation) {
        double t = born < formation ? born * born / (2.0 * formation) : born - formation * 0.5;
        if (going > 0.0) {
            double g = Math.min(going, dissipation);
            t += g * (1.0 - g / (2.0 * dissipation)) * Math.min(1.0, born / Math.max(0.01, formation));
        }
        return t;
    }

    // ------------------------------------------------------------------ its journeys

    /** A journey: gathering speed, at its speed, slowing to a stop exactly there. Blocks, and seconds. */
    public static final class Trip {
        public final double fromX;
        public final double fromZ;
        public final double toX;
        public final double toZ;
        public final double length;
        private final double top;
        private final double up;
        private final double down;
        private final double cruise;

        public Trip(double fromX, double fromZ, double toX, double toZ, double speed, double accelerate, double decelerate) {
            this.fromX = fromX;
            this.fromZ = fromZ;
            this.toX = toX;
            this.toZ = toZ;
            this.length = Math.hypot(toX - fromX, toZ - fromZ);
            double ends = speed * (accelerate + decelerate) * 0.5;
            // (too short to get up to its speed: as far up as it gets, and quicker about it)
            double k = this.length < ends ? Math.sqrt(this.length / Math.max(ends, 1.0E-6)) : 1.0;
            this.top = speed * k;
            this.up = accelerate * k;
            this.down = decelerate * k;
            this.cruise = this.length < ends ? 0.0 : (this.length - ends) / speed;
        }

        public double seconds() {
            return this.up + this.cruise + this.down;
        }

        /** How far along it is, {@code t} seconds in (blocks). */
        public double along(double t) {
            if (t <= 0.0 || this.length <= 0.0) {
                return 0.0;
            }
            if (t >= seconds()) {
                return this.length;
            }
            double gone = this.top * this.up * covered(Math.min(1.0, t / Math.max(this.up, 1.0E-6)));
            if (t > this.up) {
                gone += this.top * Math.min(t - this.up, this.cruise);
            }
            double left = seconds() - t;
            return left < this.down ? this.length - this.top * this.down * covered(left / this.down) : gone;
        }

        /** How fast it's going then (blocks a second). */
        public double speed(double t) {
            if (t <= 0.0 || t >= seconds()) {
                return 0.0;
            }
            return this.top * Math.min(smooth(t / Math.max(this.up, 1.0E-6)), smooth((seconds() - t) / Math.max(this.down, 1.0E-6)));
        }

        public double x(double t) {
            return this.length <= 0.0 ? this.toX : this.fromX + (this.toX - this.fromX) * along(t) / this.length;
        }

        public double z(double t) {
            return this.length <= 0.0 ? this.toZ : this.fromZ + (this.toZ - this.fromZ) * along(t) / this.length;
        }

        /** How far {@link #smooth}'s speed has carried it, {@code u} of the way through. */
        private static double covered(double u) {
            return u * u * u - u * u * u * u * 0.5;
        }
    }

    // ------------------------------------------------------------------ his flights through it

    /** How a flight goes: how fast at each point of it, as shares of its time and of its fastest; how far that takes him. */
    static final class Pace {
        private static final int STEPS = 512;
        private final double[] gone = new double[STEPS + 1];
        private final double[][] keys;
        private final double all;

        /** {when (0 to 1), how fast}, in order. */
        Pace(double[]... keys) {
            this.keys = keys;
            double sum = 0.0;
            for (int i = 0; i < STEPS; i++) {
                sum += speedAt((i + 0.5) / STEPS) / STEPS;
                this.gone[i + 1] = sum;
            }
            this.all = sum;
        }

        private double speedAt(double u) {
            for (int i = 1; i < this.keys.length; i++) {
                if (u <= this.keys[i][0]) {
                    double[] a = this.keys[i - 1];
                    double[] b = this.keys[i];
                    return a[1] + (b[1] - a[1]) * smooth((u - a[0]) / (b[0] - a[0]));
                }
            }
            return this.keys[this.keys.length - 1][1];
        }

        /** How much of the way he's come, {@code u} (0 to 1) of the time in. */
        double at(double u) {
            if (u <= 0.0) {
                return 0.0;
            }
            if (u >= 1.0) {
                return 1.0;
            }
            double i = u * STEPS;
            int n = (int) i;
            return (this.gone[n] + (this.gone[n + 1] - this.gone[n]) * (i - n)) / this.all;
        }

        /** How fast that is just then: shares of the way for each share of the time. */
        double speed(double u) {
            return speedAt(Math.max(0.0, Math.min(1.0, u))) / this.all;
        }
    }

    /** This much of his way down is flying (5 seconds of 8); the rest he's getting his feet under him (3). */
    public static final double FLIES_FOR = 5.0 / 8.0;
    // (down through the clouds gathering speed, checked by one great wingbeat six eighths of the way through, and then he
    // drops: he's falling as his feet strike, he never hangs over the ground)
    private static final Pace DOWN = new Pace(new double[] {0.0, 0.12}, new double[] {0.14, 0.62}, new double[] {0.45, 1.25},
            new double[] {FLIES_FOR, 1.15}, new double[] {0.76, 0.85}, new double[] {0.875, 0.42}, new double[] {1.0, 1.05});
    private static final Pace FORWARD = new Pace(new double[] {0.0, 0.30}, new double[] {0.14, 0.80}, new double[] {0.45, 1.20},
            new double[] {FLIES_FOR, 1.05}, new double[] {0.76, 0.70}, new double[] {0.90, 0.16}, new double[] {1.0, 0.0});

    /** How much of the way down he's come, and how much of the way there. {@code u}: how much of his descent's time is gone. */
    public static double down(double u) {
        return DOWN.at(u);
    }

    public static double forward(double u) {
        return FORWARD.at(u);
    }

    /** How fast he's coming down just then, as many times the average of the whole of it. */
    public static double downSpeed(double u) {
        return DOWN.speed(u);
    }

    /** Leaving the ground: he's off it this much of the way through his departure (4.4 seconds of 13). */
    public static final double OFF_AT = 4.4 / 13.0;
    private static final Pace UP = new Pace(new double[] {0.0, 0.0}, new double[] {OFF_AT, 0.0}, new double[] {OFF_AT + 0.045, 1.35},
            new double[] {0.46, 1.05}, new double[] {0.75, 1.0}, new double[] {0.90, 0.70}, new double[] {1.0, 0.10});
    private static final Pace ONWARD = new Pace(new double[] {0.0, 0.0}, new double[] {OFF_AT, 0.0}, new double[] {0.55, 0.7},
            new double[] {0.85, 1.0}, new double[] {1.0, 0.9});

    /** Departing: how much of the way up into the clouds he's come, and of his way on. */
    public static double up(double u) {
        return UP.at(u);
    }

    public static double onward(double u) {
        return ONWARD.at(u);
    }

    /** Coming down in a hurry, out of the clouds at something to fight: straight down at it, and checked at the last. */
    private static final Pace PLUNGE = new Pace(new double[] {0.0, 0.10}, new double[] {0.22, 0.95}, new double[] {0.62, 1.30},
            new double[] {0.82, 0.62}, new double[] {1.0, 0.95});

    public static double plunge(double u) {
        return PLUNGE.at(u);
    }

    // ------------------------------------------------------------------ its lightning

    /** The time (ticks) from one lot of lightning to the next: anywhere from the least to the most, both of them too. */
    public static int nextLightning(double roll, int least, int most) {
        int a = Math.min(least, most);
        int b = Math.max(least, most);
        return a + (int) Math.min(b - a, Math.floor(roll * (b - a + 1)));
    }

    /**
     * Where a lot of bolts strike: {x, z} of each from the storm's middle. Anywhere in {@code radius}, none nearer
     * {@code clear} to him ({@code hisX}, {@code hisZ}, from the middle too), none nearer another than {@code apart}.
     */
    public static double[][] strikes(java.util.function.DoubleSupplier random, int count, double radius, double hisX, double hisZ,
                                     double clear, double apart) {
        double[][] out = new double[count][];
        for (int i = 0; i < count; i++) {
            double[] best = null;
            double room = -Double.MAX_VALUE;
            for (int tries = 0; tries < 64 && room < 0.0; tries++) {
                double a = random.getAsDouble() * Math.PI * 2.0;
                double r = Math.sqrt(random.getAsDouble()) * radius;
                double[] p = {Math.cos(a) * r, Math.sin(a) * r};
                double spare = Math.hypot(p[0] - hisX, p[1] - hisZ) - clear;
                for (int j = 0; j < i; j++) {
                    spare = Math.min(spare, Math.hypot(p[0] - out[j][0], p[1] - out[j][1]) - apart);
                }
                if (spare > room) {
                    room = spare;
                    best = p;
                }
            }
            out[i] = best;
        }
        return out;
    }

    private StormPlan() {
    }
}
