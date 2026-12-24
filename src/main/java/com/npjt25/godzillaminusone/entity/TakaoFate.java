package com.npjt25.godzillaminusone.entity;

/**
 * How the Takao goes down: how far she lists, how far her damaged end drops, and how deep she is, by how far through it she
 * is. Worked out alike on the server and on everyone's screen, from when it began.
 */
public final class TakaoFate {
    /** Afloat; sinking by what's been done to her; torn apart by an atomic breath. */
    public static final int AFLOAT = 0;
    public static final int SINKING = 1;
    public static final int ATOMIC = 2;

    /** How she lies: listing and trimming (degrees, to the side and by the end that's worst hurt), and how much lower (blocks). */
    public record Lie(double list, double trim, double depth) {
        static final Lie NONE = new Lie(0.0, 0.0, 0.0);
    }

    // (how far through it: list, trim, depth)
    /** Of 30 seconds: 5, 10, 20, 27 and all of them. */
    private static final double[][] SINKS = {{0.0, 0.0, 0.0, 0.0}, {1.0 / 6.0, 2.0, 0.4, 0.6}, {1.0 / 3.0, 9.0, 1.5, 2.2},
            {2.0 / 3.0, 17.0, 8.5, 12.0}, {0.9, 24.0, 13.5, 46.0}, {1.0, 27.0, 15.0, 90.0}};
    /** Of 10 seconds: 1.5, 3, 5, 7.5 and all of them. */
    private static final double[][] TORN = {{0.0, 0.0, 0.0, 0.0}, {0.15, 1.0, 0.1, 0.3}, {0.3, 4.0, 1.2, 1.4},
            {0.5, 13.0, 5.5, 8.0}, {0.75, 20.0, 11.0, 38.0}, {1.0, 24.0, 14.0, 90.0}};

    /** How she lies {@code share} of the way through {@code fate}. */
    public static Lie lie(int fate, double share) {
        if (fate == AFLOAT) {
            return Lie.NONE;
        }
        double[][] keys = fate == ATOMIC ? TORN : SINKS;
        double t = Math.max(0.0, Math.min(1.0, share));
        return new Lie(at(keys, 1, t), at(keys, 2, t), at(keys, 3, t));
    }

    /** Through the keys, never stopping at one or going back on itself (a monotone cubic). */
    private static double at(double[][] keys, int of, double t) {
        int i = 1;
        while (i < keys.length - 1 && t > keys[i][0]) {
            i++;
        }
        double width = keys[i][0] - keys[i - 1][0];
        double x = (t - keys[i - 1][0]) / width;
        double a = slope(keys, of, i - 1) * width;
        double b = slope(keys, of, i) * width;
        double x2 = x * x;
        double x3 = x2 * x;
        return keys[i - 1][of] * (2.0 * x3 - 3.0 * x2 + 1.0) + a * (x3 - 2.0 * x2 + x) + keys[i][of] * (3.0 * x2 - 2.0 * x3) + b * (x3 - x2);
    }

    private static double slope(double[][] keys, int of, int i) {
        if (i == 0) {
            return 0.0;
        }
        double before = (keys[i][of] - keys[i - 1][of]) / (keys[i][0] - keys[i - 1][0]);
        if (i == keys.length - 1) {
            return before;
        }
        double after = (keys[i + 1][of] - keys[i][of]) / (keys[i + 1][0] - keys[i][0]);
        return before <= 0.0 || after <= 0.0 ? 0.0 : 2.0 * before * after / (before + after);
    }

    private TakaoFate() {
    }
}
