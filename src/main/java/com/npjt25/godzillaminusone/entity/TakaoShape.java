package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The shape of the Takao, as measured off her own model (tools/make_takao.py): how high she's solid, block column by block
 * column, how wide her hull is, and where each of her turrets can point its barrels and fire without any of her in the way.
 * Places are (to starboard, up from her waterline, forward of her middle), as {@link TakaoPose}'s.
 */
public final class TakaoShape {
    /** Half her length, her keel, and the top of her masts. */
    public static final double HALF = 102.0;
    public static final double KEEL = -8.0;
    public static final double TOP = 41.0;
    /** Her five turrets, bow to stern: how far forward each stands, and the height of the ring it turns on. */
    public static final int TURRETS = 5;
    public static final double[] TURRET_FORWARD = {63.0, 47.0, 32.0, -54.0, -70.0};
    public static final double[] TURRET_UP = {6.0, 10.0, 6.0, 10.0, 6.0};
    /** Their barrels: pivoted this far ahead of the turret's middle and up from its ring, this long, this far to each side. */
    public static final double TRUNNION = 4.65;
    public static final double TRUNNION_UP = 3.42;
    public static final double BARREL = 10.0;
    public static final double APART = 2.01;
    /** The height of a turret's roof over its ring, and how far round its middle it's solid. */
    public static final double ROOF = 5.87;
    public static final double ROUND = 4.7;
    /** Her funnels' mouths (up, forward): what the exhaust comes out of. */
    public static final Vec3[] FUNNELS = {new Vec3(0.0, 24.2, -4.6), new Vec3(0.0, 24.2, -19.6)};
    static final int LONG = 204;
    static final int WIDE = 22;
    private static final double RESOLUTION = 16.0;

    private static volatile TakaoShape shape;

    /** By column (index: {@link #column}), from the bottom up: bottom, top, bottom, top... */
    private final float[][] spans = new float[LONG * WIDE][];
    private final float[] beam = new float[LONG];
    private final float[] deck = new float[LONG];
    private final byte[][] least = new byte[TURRETS][180];
    private final long[][] fire = new long[TURRETS][180];

    public static TakaoShape get() {
        TakaoShape s = shape;
        if (s == null) {
            synchronized (TakaoShape.class) {
                s = shape;
                if (s == null) {
                    s = shape = new TakaoShape();
                }
            }
        }
        return s;
    }

    private TakaoShape() {
        try (InputStream in = TakaoShape.class.getResourceAsStream("/data/godzillaminusone/takao/shape.bin")) {
            if (in == null) {
                throw new IOException("missing");
            }
            DataInputStream data = new DataInputStream(new java.io.BufferedInputStream(in));
            data.readInt();
            for (int i = 0; i < this.spans.length; i++) {
                float[] levels = new float[data.readByte() * 2];
                for (int j = 0; j < levels.length; j++) {
                    levels[j] = (float) (data.readShort() / RESOLUTION);
                }
                this.spans[i] = levels;
            }
            for (float[] half : new float[][] {this.beam, this.deck}) {
                for (int i = 0; i < LONG; i++) {
                    half[i] = (float) (data.readShort() / RESOLUTION);
                }
            }
            for (int i = 0; i < TURRETS; i++) {
                data.readFully(this.least[i]);
                for (int j = 0; j < 180; j++) {
                    this.fire[i][j] = data.readLong();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("The Takao's shape can't be read", e);
        }
    }

    // (in the file: x to port, z astern, from -11 and -102)

    /** The column {@code side} to starboard and {@code forward} is in; -1: outside her. */
    static int column(double side, double forward) {
        int x = Mth.floor(-side + 11.0);
        int z = Mth.floor(-forward + 102.0);
        return x < 0 || x >= WIDE || z < 0 || z >= LONG ? -1 : z * WIDE + x;
    }

    static double sideOf(int column) {
        return 11.0 - (column % WIDE + 0.5);
    }

    static double forwardOf(int column) {
        return 102.0 - (column / WIDE + 0.5);
    }

    float[] levels(int column) {
        return this.spans[column];
    }

    /** Whether she's solid at {@code local}. */
    public boolean solid(Vec3 local) {
        int c = column(local.x, local.z);
        if (c < 0) {
            return false;
        }
        float[] s = this.spans[c];
        for (int i = 0; i < s.length; i += 2) {
            if (local.y >= s[i] && local.y <= s[i + 1]) {
                return true;
            }
        }
        return false;
    }

    /** The highest thing there is to stand on at (side, forward) no higher than {@code under}; NaN: none. */
    public double floor(double side, double forward, double under) {
        int c = column(side, forward);
        double best = Double.NaN;
        if (c >= 0) {
            float[] s = this.spans[c];
            for (int i = 1; i < s.length; i += 2) {
                if (s[i] <= under) {
                    best = s[i];
                }
            }
        }
        return best;
    }

    /**
     * Where somebody at {@code on} who's in the thick of her (inside a wall, a deckhouse, a gun house: put there, or she's
     * a little further on than whoever put them there thought) is to stand instead: the nearest open floor there's room to
     * stand up on. Null: they aren't in the thick of her, or there's none near.
     */
    @Nullable
    public Vec3 freed(Vec3 on) {
        if (!solid(on.add(0.0, 0.6, 0.0)) || !solid(on.add(0.0, 1.2, 0.0))) {
            return null;
        }
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int f = -9; f <= 9; f++) {
            for (int s = -9; s <= 9; s++) {
                int c = column(on.x + s, on.z + f);
                if (c < 0) {
                    continue;
                }
                float[] levels = this.spans[c];
                for (int i = 1; i < levels.length; i += 2) {
                    double up = levels[i] - on.y;
                    if (levels[i] < 5.0F || Math.abs(up) > 9.0 || i + 1 < levels.length && levels[i + 1] < levels[i] + 1.9F) {
                        continue;
                    }
                    Vec3 at = new Vec3(sideOf(c), levels[i], forwardOf(c));
                    double d = Mth.square(at.x - on.x) + Mth.square(at.z - on.z) + Mth.square(up * 1.5);
                    if (d < bestD) {
                        best = at;
                        bestD = d;
                    }
                }
            }
        }
        return best;
    }

    /** The top of her at (side, forward): the highest she's solid there; NaN: outside her. */
    public double top(double side, double forward) {
        return floor(side, forward, 100.0);
    }

    /** Half her width, {@code forward} of her middle, at her waterline or ({@code up}) at her deck; 0 beyond her ends. */
    public double halfBeam(double forward, boolean up) {
        double z = 101.5 - forward;
        if (z < -0.5 || z > LONG - 0.5) {
            return 0.0;
        }
        int i = Mth.clamp(Mth.floor(z), 0, LONG - 1);
        int j = Math.min(i + 1, LONG - 1);
        float[] half = up ? this.deck : this.beam;
        return Mth.lerp(Mth.clamp(z - i, 0.0, 1.0), half[i], half[j]);
    }

    /** The nearest place on her hull (as a box as wide as she is there, from keel to deck) to {@code local}. */
    public Vec3 nearest(Vec3 local) {
        double f = Mth.clamp(local.z, -HALF + 0.5, HALF - 0.5);
        double half = halfBeam(f, true);
        double s = Mth.clamp(local.x, -half, half);
        double top = top(s * 0.95, f);
        return new Vec3(s, Mth.clamp(local.y, KEEL, Double.isNaN(top) ? 6.0 : top), f);
    }

    /** Where a straight line on her, from {@code from} to {@code to}, first meets her; null: it misses. */
    @Nullable
    public Vec3 clip(Vec3 from, Vec3 to) {
        // (only what of it is within her length, width and height)
        double[] a = {from.x, from.y, from.z};
        double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
        double[] low = {-11.0, KEEL - 0.5, -HALF};
        double[] high = {11.0, TOP, HALF};
        double start = 0.0;
        double end = 1.0;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1.0E-9) {
                if (a[i] < low[i] || a[i] > high[i]) {
                    return null;
                }
                continue;
            }
            double t0 = (low[i] - a[i]) / d[i];
            double t1 = (high[i] - a[i]) / d[i];
            start = Math.max(start, Math.min(t0, t1));
            end = Math.min(end, Math.max(t0, t1));
        }
        if (start > end) {
            return null;
        }
        double length = to.subtract(from).length();
        double step = length < 1.0E-6 ? 1.0 : 0.25 / length;
        for (double t = start; t <= end + step; t += step) {
            Vec3 p = from.lerp(to, Math.min(t, end));
            if (solid(p)) {
                return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ her turrets

    private static int bearing(double relative) {
        // (relative: degrees to starboard of her bow; the file's go round to port)
        return Math.floorMod(Math.round((float) ((-relative + 180.0) / 2.0)), 180);
    }

    /** How far up turret {@code i}'s barrels have to point, trained {@code relative} degrees to starboard of her bow, to clear her. */
    public double leastPitch(int i, double relative) {
        return this.least[i][bearing(relative)];
    }

    /** Whether turret {@code i}, so trained and with its barrels {@code pitch} up, can fire without the shells passing through any of her. */
    public boolean canFire(int i, double relative, double pitch) {
        int up = Math.round((float) ((pitch + 8.0) / 2.0));
        return up >= 0 && up <= 35 && (this.fire[i][bearing(relative)] >> up & 1L) != 0L;
    }
}
