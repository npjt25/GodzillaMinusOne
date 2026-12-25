package com.npjt25.godzillaminusone.storm;

/**
 * The shape of King Ghidorah's storm, after the owner's Stormfront IV page: three layers of overlapping boxes, each layer
 * coarser and wider than the one below it (10, 14 and 17 blocks from one to the next), its edge ragged, no two of its boxes
 * quite as wide or as deep, slowly turning, their undersides heaving. All of it comes from the storm's seed, so everyone
 * sees the same cloud for as long as it lasts: it's worked out once, and only turned, moved and faded after that. No
 * class of the game's in here: the server never needs it, the client draws it (client.render.StormClouds), and the
 * numbers can be tried without either.
 */
public final class StormShape {
    /** How far apart a layer's boxes are, the lowest first (blocks). */
    public static final double[] STEP = {10.0, 14.0, 17.0};
    /** How much of the storm's radius each layer covers: the top one's the widest and gives it its outline. */
    static final double[] REACH = {0.66, 0.84, 1.0};
    /** How thick it is as drawn below; a storm set thicker or thinner is stretched up or down to suit. */
    public static final double THICKNESS = 50.0;
    /** Boxes of a cell: {@link #FIELDS} numbers each. */
    public static final int FIELDS = 6;

    /** x, z (blocks from the middle, before its layer's turned), layer, two numbers from 0 to 1 of its own, how much it hangs. */
    private final float[] cells;
    /** How far apart its boxes are, as many times {@link #STEP} (coarser from far off, or on a lower quality). */
    public final double coarse;
    public final int layers;

    public StormShape(long seed, double radius, int layers, double coarse) {
        this.layers = Math.max(1, Math.min(3, layers));
        this.coarse = coarse;
        float[] out = new float[1 << 14];
        int n = 0;
        for (int l = 0; l < this.layers; l++) {
            double step = STEP[l] * coarse;
            // (fewer layers than three: the last of them's as wide as the storm)
            double reach = radius * (l == this.layers - 1 ? 1.0 : REACH[l]);
            int most = (int) Math.ceil(reach / step);
            double turn = Mix.of(seed, l, 0, 9) * Math.PI * 2.0;
            for (int i = -most; i <= most; i++) {
                for (int j = -most; j <= most; j++) {
                    double x = i * step;
                    double z = j * step;
                    double r = Math.hypot(x, z);
                    if (r > reach || r > reach * edge(Math.atan2(z, x) + turn, l, Mix.of(seed, i, j, l))) {
                        continue;
                    }
                    if (n + FIELDS > out.length) {
                        out = java.util.Arrays.copyOf(out, out.length * 2);
                    }
                    double k = Mix.of(seed, i, j, l + 3);
                    double v = Mix.of(seed, i, j, l + 6);
                    out[n++] = (float) x;
                    out[n++] = (float) z;
                    out[n++] = l;
                    out[n++] = (float) k;
                    out[n++] = (float) v;
                    // (one in nine of the lowest layer's hangs down below the rest of it)
                    out[n++] = l == 0 && Mix.of(seed, i, j, 12) < 0.11 ? (float) (0.4 + 0.6 * k) : 0.0F;
                }
            }
        }
        this.cells = java.util.Arrays.copyOf(out, n);
    }

    /** How far out a layer goes that way, as a share of its reach: lobes, and each box its own. (Never past it.) */
    private static double edge(double angle, int layer, double own) {
        return 0.87 + 0.08 * Math.sin(5.0 * angle + layer) + 0.05 * Math.cos(9.0 * angle) - 0.10 * own;
    }

    public int count() {
        return this.cells.length / FIELDS;
    }

    /** A box's numbers ({@link #FIELDS} from {@code at * FIELDS}). */
    public float[] cells() {
        return this.cells;
    }

    /**
     * Where a box is, and how light, at a moment: {x, z (its middle, turned), its bottom, its top (above the storm's base),
     * its width, how light it is (0 to 1), how it's turned (radians)}. The same sums as shaders/core/storm_cloud.vsh, for
     * drawing it without that (with a shader pack on), and for whoever needs to know where the cloud is.
     *
     * @param turned  how far each layer's turned (radians)
     * @param drift   how far the heaving of its undersides has got (radians)
     */
    public double[] box(int at, double[] turned, double drift, double churn, double high) {
        int o = at * FIELDS;
        double x = this.cells[o];
        double z = this.cells[o + 1];
        int l = (int) this.cells[o + 2];
        double k = this.cells[o + 3];
        double v = this.cells[o + 4];
        double hang = this.cells[o + 5];
        double step = STEP[l] * this.coarse;
        double bill = billow(x, z, step, turned[l], drift, churn, k);
        double low = lowest(l, bill, v, hang);
        double c = Math.cos(turned[l]);
        double s = Math.sin(turned[l]);
        return new double[] {x * c - z * s, z * c + x * s, low * high, (low + 10.0 + 10.0 * bill + 5.0 * v + 8.0 * hang) * high,
                step * (1.11 + 0.42 * k), light(l, k, bill), turned[l]};
    }

    static double billow(double x, double z, double step, double turned, double drift, double churn, double k) {
        double a = Math.atan2(z, x);
        double r = Math.hypot(x, z) / step;
        double b = (Math.sin(a * 4.0 + r * 0.6 + turned * 3.0) + Math.cos((x * 0.67 + z * 0.54) / step + drift) + 2.0) * 0.25;
        return Math.max(0.0, Math.min(1.0, b + churn * 0.22 * Math.sin(drift * 7.0 + k * 40.0)));
    }

    static double lowest(int layer, double bill, double v, double hang) {
        double low = layer * 12.0 + (1.0 - bill) * 11.0 + v * 2.0;
        return low * (1.0 - hang);
    }

    static double light(int layer, double k, double bill) {
        return 0.30 * layer * 0.5 + 0.20 * k + 0.50 * bill;
    }

    /** Numbers from 0 to 1 out of a seed and a place: always the same ones. */
    public static final class Mix {
        public static double of(long seed, int a, int b, int c) {
            long h = seed * 0x9E3779B97F4A7C15L + a * 0x632BE59BD9B4E019L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
            return (h >>> 11) * 0x1.0p-53;
        }

        private Mix() {
        }
    }
}
