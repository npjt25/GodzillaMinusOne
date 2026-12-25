package com.npjt25.godzillaminusone.storm;

/**
 * The billows of King Ghidorah's storm, after the owner's Ashfront page: puffs of smoke over every box of {@link StormShape},
 * which stays what the storm's laid out by and isn't seen itself. Each is one sprite turned to whoever's looking, with its own
 * place on its box, size, way round, lightness and drift: great ones that make its outline (55 to 80 blocks across), large ones
 * over each box (30 to 55), and middling and small ones rolling off its underside and its top (16 to 30 and 8 to 16). All out
 * of the storm's seed and worked out once; shaders/core/storm_billow.vsh moves them. No class of the game's in here either.
 */
public final class StormBillows {
    /** cell x, how far up its box (0 to 1, or a little past), cell z, its box's own two numbers, layer, hang, off its box's middle (x, z: in widths), radius. */
    public static final int FIELDS = 10;
    /** The biggest radius there is (blocks): they're kept as shares of it. */
    public static final double BIGGEST = 44.0;

    public final StormShape shape;
    private final float[] all;

    /**
     * @param extras how many middling ones to a box, on average (0: only the large ones)
     * @param small  ...and small ones
     */
    public StormBillows(StormShape shape, long seed, double extras, double small, double density) {
        this.shape = shape;
        float[] cells = shape.cells();
        float[] out = new float[shape.count() * FIELDS * 3];
        int n = 0;
        for (int i = 0; i < shape.count(); i++) {
            int layer = (int) cells[i * StormShape.FIELDS + 2];
            double step = StormShape.STEP[layer] * shape.coarse;
            int mid = whole(extras * density, StormShape.Mix.of(seed, i, 1, 40));
            int tiny = whole(small * density, StormShape.Mix.of(seed, i, 2, 40));
            boolean great = layer > 0 && StormShape.Mix.of(seed, i, 3, 40) < 0.045 * Math.min(1.5, density) * shape.coarse * shape.coarse;
            // (sparser than usual: now and then a large one's missing too)
            boolean large = density >= 1.0 || StormShape.Mix.of(seed, i, 4, 40) < 0.35 + 0.65 * density;
            for (int j = great ? -1 : 0; j <= mid + tiny; j++) {
                if (j == 0 && !large) {
                    continue;
                }
                double a = StormShape.Mix.of(seed, i, j, 41);
                double b = StormShape.Mix.of(seed, i, j, 42);
                double c = StormShape.Mix.of(seed, i, j, 43);
                double d = StormShape.Mix.of(seed, i, j, 44);
                double up;
                double radius;
                double wide;
                if (j < 0) {
                    up = 0.4 + 0.5 * a;
                    radius = 27.5 + 12.5 * d;
                    wide = 0.3;
                } else if (j == 0) {
                    up = 0.3 + 0.4 * a;
                    radius = step * (1.18 + 0.56 * d);
                    wide = 0.32;
                } else {
                    // (off its underside, or its top)
                    up = a < 0.55 ? -0.18 + 0.7 * a : 0.55 + 0.9 * (a - 0.4);
                    radius = (j <= mid ? 8.0 + 7.0 * d : 4.0 + 4.0 * d) * Math.min(1.6, shape.coarse);
                    wide = 0.95;
                }
                if (n + FIELDS > out.length) {
                    out = java.util.Arrays.copyOf(out, out.length * 2);
                }
                out[n++] = cells[i * StormShape.FIELDS];
                out[n++] = (float) up;
                out[n++] = cells[i * StormShape.FIELDS + 1];
                out[n++] = cells[i * StormShape.FIELDS + 3];
                out[n++] = cells[i * StormShape.FIELDS + 4];
                out[n++] = layer;
                out[n++] = cells[i * StormShape.FIELDS + 5];
                out[n++] = (float) ((b - 0.5) * 2.0 * wide);
                out[n++] = (float) ((c - 0.5) * 2.0 * wide);
                out[n++] = (float) (Math.min(BIGGEST, radius) / BIGGEST);
            }
        }
        this.all = java.util.Arrays.copyOf(out, n);
    }

    private static int whole(double n, double chance) {
        return (int) Math.floor(n + chance);
    }

    public int count() {
        return this.all.length / FIELDS;
    }

    public float[] all() {
        return this.all;
    }

    /**
     * One at a moment, as storm_billow.vsh has it: {x, y, z (its middle, above the storm's base), its radius, how it's rolled,
     * how light it is (0 to 1), which of the four sprites}.
     */
    public double[] at(int i, double[] turned, double drift, double churn, double high, double clock) {
        int o = i * FIELDS;
        double x = this.all[o];
        double z = this.all[o + 2];
        double k = this.all[o + 3];
        double v = this.all[o + 4];
        int layer = (int) this.all[o + 5];
        double hang = this.all[o + 6];
        double step = StormShape.STEP[layer] * this.shape.coarse;
        double bill = StormShape.billow(x, z, step, turned[layer], drift, churn, k);
        double low = StormShape.lowest(layer, bill, v, hang);
        double top = low + 10.0 + 10.0 * bill + 5.0 * v + 8.0 * hang;
        double own = own(i);
        double px = x + this.all[o + 7] * step;
        double pz = z + this.all[o + 8] * step;
        double c = Math.cos(turned[layer]);
        double s = Math.sin(turned[layer]);
        double radius = this.all[o + 9] * BIGGEST;
        double sway = radius * 0.13;
        return new double[] {
                px * c - pz * s + Math.cos(own + clock * 0.14) * sway,
                (low + (top - low) * this.all[o + 1]) * high + Math.sin(own * 1.7 + clock * 0.11) * sway * 0.6,
                pz * c + px * s + Math.sin(own * 2.0 + clock * 0.17) * sway,
                radius * (1.0 + 0.05 * Math.sin(clock * 0.33 + own)),
                own * 5.0 + clock * (Math.sin(own) < 0.0 ? -0.02 : 0.02),
                0.45 * bill + 0.35 * k + 0.2 * v,
                Math.floor((own * 3.7) - 4.0 * Math.floor(own * 3.7 / 4.0))};
    }

    /** A number of its own, for all that's different about it. */
    private double own(int i) {
        int o = i * FIELDS;
        return this.all[o + 3] * 51.3 + this.all[o + 4] * 97.7 + this.all[o + 7] * 31.0 + this.all[o + 8] * 17.0 + this.all[o + 9] * 11.0 + 60.0;
    }
}
