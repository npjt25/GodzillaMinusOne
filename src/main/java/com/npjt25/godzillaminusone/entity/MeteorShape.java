package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;

/**
 * The shape of Ghidorah's meteor (GhidorahMeteor): worked out the same from its seed and size on the server (its blocks)
 * and on the client (the rock seen falling, client.render.MeteorRenderer), so what lands is what was seen coming down.
 * Pure arithmetic: nothing here touches a world, so the client may work it out off its render thread.
 *
 * <p>In its own frame: x to Ghidorah's left, y up, z ahead of him (the way he faces inside it), in blocks, from the middle
 * of the floor of the hollow he lies curled up in. Its outside is a rounded lump (a signed distance: negative inside),
 * roughened by noise, cut by flat fracture faces, swollen by knobs and pitted by scorched dents; under it, its hollow
 * (CAV_*), always walled by at least MIN_WALL blocks of rock, so nothing of him shows. Its blocks are chosen by depth
 * and by clusters (codes M_*): a crust of meteorite, blackstone, basalt, tuff and deepslate, glazed black where it met
 * the air coming down, its cracks running with veins of gold (meteorite vein: dark until he wakes) and the odd ember of
 * magma, gilded blackstone and obsidian bedded in it.
 *
 * <p>His hollow is his size curled up (tools/make_wyvern.py's meteor_breakout, measured: 36 blocks across his folded
 * wings, 33 high, 48 from his tail to his head, his head ahead), with a little room. The meteor round it is the
 * configured size (Ghidorah Meteor, meteorScale: 1 is the 48 by 48 by 42 asked for) but never less than the hollow and
 * SHELL blocks of rock all round it: at scale 1 that's 52 wide, 64 long and 48 high.
 */
public final class MeteorShape {
    /** His hollow: half its width, height and length, and its middle (up from its floor, ahead). */
    public static final double CAV_X = 19.0;
    public static final double CAV_Y = 17.0;
    public static final double CAV_Z = 25.0;
    public static final double CAV_CY = 17.0;
    public static final double CAV_CZ = 1.6;
    private static final double CAV_ROUND = 8.0;
    /** Rock round his hollow, at least (its outside's noise and fractures may take a little of it, never below MIN_WALL). */
    public static final double SHELL = 7.0;
    public static final double MIN_WALL = 3.0;
    /** The size asked for (half of 48 by 42 by 48), at scale 1. */
    private static final double ASKED_X = 24.0;
    private static final double ASKED_Y = 21.0;
    private static final double ASKED_Z = 24.0;
    /** How much of its height is buried. */
    public static final double BURIED = 0.3;

    // its blocks
    public static final int M_AIR = 0;
    public static final int M_METEORITE = 1;
    public static final int M_VEIN = 2;
    public static final int M_BLACKSTONE = 3;
    public static final int M_BASALT = 4;
    public static final int M_SMOOTH_BASALT = 5;
    public static final int M_TUFF = 6;
    public static final int M_DEEPSLATE = 7;
    public static final int M_COBBLED_DEEPSLATE = 8;
    public static final int M_OBSIDIAN = 9;
    public static final int M_MAGMA = 10;
    public static final int M_GILDED = 11;
    /** Oh My Meteors' meteoric rock where it's installed and wanted (else meteorite). */
    public static final int M_OMM_ROCK = 12;
    /** Inside: his hollow (air, not rock; dug out of the ground where it's below it). */
    public static final int M_HOLLOW = 13;

    public final long seed;
    public final double scale;
    /** Half its width, height and length (outside, before its roughening). */
    public final double ox;
    public final double oy;
    public final double oz;
    private final double round;
    /** Its fracture faces: normals and how far out each cuts. */
    private final double[][] facets;
    /** Knobs (x, y, z, radius) and dents (x, y, z, radius). */
    private final double[][] knobs;
    private final double[][] dents;
    /** The way it came down (in its own frame, unit: it fell along this), its leading face glazed black. */
    public final double fx;
    public final double fy;
    public final double fz;
    private final long noiseSeed;

    public MeteorShape(long seed, double scale) {
        this.seed = seed;
        this.scale = scale;
        this.ox = Math.max(CAV_X + SHELL, ASKED_X * scale);
        this.oy = Math.max(CAV_Y + SHELL, ASKED_Y * scale);
        this.oz = Math.max(CAV_Z + SHELL, ASKED_Z * scale);
        this.round = Math.min(this.ox, Math.min(this.oy, this.oz)) * 0.55;
        java.util.Random r = new java.util.Random(seed ^ 0x6E7A0F3DL);
        this.noiseSeed = r.nextLong();
        // fracture faces: flat cuts across its outside, never deeper than leaves MIN_WALL + a little over his hollow
        int nf = 5 + r.nextInt(3);
        this.facets = new double[nf][4];
        for (int i = 0; i < nf; i++) {
            double[] n = unit(r.nextGaussian(), r.nextGaussian() * 0.8 + 0.3, r.nextGaussian());
            double outer = Math.abs(n[0]) * this.ox + Math.abs(n[1]) * this.oy + Math.abs(n[2]) * this.oz;
            double inner = Math.abs(n[0]) * CAV_X + Math.abs(n[1]) * CAV_Y + Math.abs(n[2]) * CAV_Z;
            double cut = outer * (0.80 + 0.06 * r.nextDouble());
            this.facets[i] = new double[]{n[0], n[1], n[2], Math.max(cut, inner + MIN_WALL + 2.0)};
        }
        // knobs standing out of it, dents scorched into it (on its surface, more or less)
        this.knobs = new double[6 + r.nextInt(4)][];
        for (int i = 0; i < this.knobs.length; i++) {
            double[] d = unit(r.nextGaussian(), r.nextGaussian() * 0.7 + 0.2, r.nextGaussian());
            double at = 0.82 + 0.08 * r.nextDouble();
            this.knobs[i] = new double[]{d[0] * this.ox * at, d[1] * this.oy * at, d[2] * this.oz * at, 4.0 + 3.5 * r.nextDouble()};
        }
        this.dents = new double[4 + r.nextInt(4)][];
        for (int i = 0; i < this.dents.length; i++) {
            double[] d = unit(r.nextGaussian(), Math.abs(r.nextGaussian()) * 0.8 + 0.2, r.nextGaussian());
            double at = 0.95 + 0.1 * r.nextDouble();
            this.dents[i] = new double[]{d[0] * this.ox * at, d[1] * this.oy * at, d[2] * this.oz * at, 2.5 + 2.5 * r.nextDouble()};
        }
        // it came down from behind and above (ahead and down along its path), a little to one side
        double[] f = unit(0.25 * (r.nextDouble() - 0.5), -0.8, 0.6);
        this.fx = f[0];
        this.fy = f[1];
        this.fz = f[2];
    }

    private static double[] unit(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return l < 1.0E-6 ? new double[]{0.0, 1.0, 0.0} : new double[]{x / l, y / l, z / l};
    }

    // ------------------------------------------------------------------ where it is

    /** Its middle (outside), from the floor of his hollow. */
    public double centerY() {
        return CAV_CY;
    }

    public double centerZ() {
        return CAV_CZ;
    }

    /** The bottom of it, and its top (unroughened), from the floor of his hollow. */
    public double bottom() {
        return CAV_CY - this.oy;
    }

    public double top() {
        return CAV_CY + this.oy;
    }

    /** Where the ground is (around it, as it lies buried BURIED of its height deep), from the floor of his hollow. */
    public double groundLevel() {
        return bottom() + BURIED * 2.0 * this.oy;
    }

    /** How far out of its middle anything of it reaches (knobs and noise included): a box to look in. */
    public double reachX() {
        return this.ox + 6.0;
    }

    public double reachY() {
        return this.oy + 6.0;
    }

    public double reachZ() {
        return this.oz + 6.0;
    }

    /** Its outside's signed distance (negative inside it), at a point in its frame. */
    public double outside(double x, double y, double z) {
        double px = x;
        double py = y - CAV_CY;
        double pz = z - CAV_CZ;
        double d = roundBox(px, py, pz, this.ox, this.oy, this.oz, this.round);
        // roughened: big lumps, smaller ones, grit
        d += 2.2 * noise(x * 0.055, y * 0.055, z * 0.055, 0) + 1.0 * noise(x * 0.13, y * 0.13, z * 0.13, 1)
                + 0.35 * noise(x * 0.33, y * 0.33, z * 0.33, 2);
        for (double[] f : this.facets) {
            d = Math.max(d, px * f[0] + py * f[1] + pz * f[2] - f[3]);
        }
        for (double[] k : this.knobs) {
            d = smin(d, len(px - k[0], py - k[1], pz - k[2]) - k[3] + 0.8 * noise(x * 0.2, y * 0.2, z * 0.2, 3), 3.0);
        }
        for (double[] k : this.dents) {
            d = Math.max(d, -(len(px - k[0], py - k[1], pz - k[2]) - k[3]));
        }
        return d;
    }

    /** His hollow's signed distance (negative inside it). */
    public static double hollow(double x, double y, double z) {
        return roundBox(x, y - CAV_CY, z - CAV_CZ, CAV_X, CAV_Y, CAV_Z, CAV_ROUND);
    }

    /** What's at a point in its frame: M_AIR (not part of it), M_HOLLOW (his hollow), or one of its rocks. */
    public int at(double x, double y, double z) {
        double h = hollow(x, y, z);
        if (h < 0.0) {
            return M_HOLLOW;
        }
        double d = outside(x, y, z);
        if (d > 0.0 && h >= MIN_WALL) {
            return M_AIR;
        }
        double depth = Math.max(0.0, -d);
        // its cracks: thin sheets through it (a ridged noise near nought), open at the surface, gold in their depths
        double crack = Math.abs(noise(x * 0.085, y * 0.085, z * 0.085, 4) + 0.35 * noise(x * 0.21, y * 0.21, z * 0.21, 5));
        if (crack < 0.075 && depth < 3.2) {
            if (depth < 0.9 && h >= MIN_WALL + 0.5) {
                return M_AIR;           // (the crack open)
            }
            if (crack < 0.03 && depth >= 2.0 && hash(x, y, z, 7) < 0.14) {
                return M_MAGMA;
            }
            return M_VEIN;
        }
        double kind = noise(x * 0.09, y * 0.09, z * 0.09, 6);
        double grain = hash(x, y, z, 8);
        // its leading face (that met the air coming down): glazed, burnt black
        double nx = x;
        double ny = y - CAV_CY;
        double nz = z - CAV_CZ;
        double nl = Math.max(1.0E-6, len(nx / this.ox, ny / this.oy, nz / this.oz));
        double lead = (nx / this.ox * this.fx + ny / this.oy * this.fy + nz / this.oz * this.fz) / nl;
        if (depth < 1.6) {
            if (lead > 0.4 && grain < 0.55) {
                return grain < 0.12 ? M_OBSIDIAN : grain < 0.16 ? M_MAGMA : M_BLACKSTONE;
            }
            double mineral = noise(x * 0.16, y * 0.16, z * 0.16, 9);
            if (mineral > 0.62) {
                return grain < 0.5 ? M_GILDED : M_OBSIDIAN;
            }
            if (kind < -0.45) {
                return grain < 0.6 ? M_BASALT : M_SMOOTH_BASALT;
            }
            if (kind < -0.15) {
                return grain < 0.55 ? M_BLACKSTONE : grain < 0.8 ? M_METEORITE : M_COBBLED_DEEPSLATE;
            }
            if (kind < 0.2) {
                return grain < 0.62 ? M_METEORITE : grain < 0.78 ? M_OMM_ROCK : M_TUFF;
            }
            if (kind < 0.45) {
                return grain < 0.5 ? M_TUFF : grain < 0.8 ? M_METEORITE : M_SMOOTH_BASALT;
            }
            return grain < 0.45 ? M_COBBLED_DEEPSLATE : grain < 0.75 ? M_DEEPSLATE : M_BLACKSTONE;
        }
        // its body: meteorite through and through, with deepslate, tuff and blackstone in it
        if (kind < -0.3) {
            return grain < 0.7 ? M_DEEPSLATE : M_TUFF;
        }
        if (kind > 0.4) {
            return grain < 0.7 ? M_BLACKSTONE : M_METEORITE;
        }
        return grain < 0.85 ? M_METEORITE : M_OMM_ROCK;
    }

    // ------------------------------------------------------------------ its frame and the world's

    /** World offset (from where its frame's origin is) of a point in its frame, its yaw (degrees, as an entity's). */
    public static double worldX(double x, double z, float yaw) {
        double a = yaw * Mth.DEG_TO_RAD;
        return x * Math.cos(a) - z * Math.sin(a);
    }

    public static double worldZ(double x, double z, float yaw) {
        double a = yaw * Mth.DEG_TO_RAD;
        return x * Math.sin(a) + z * Math.cos(a);
    }

    /** Its frame's x and z of a world offset (from its frame's origin). */
    public static double localX(double wx, double wz, float yaw) {
        double a = yaw * Mth.DEG_TO_RAD;
        return wx * Math.cos(a) + wz * Math.sin(a);
    }

    public static double localZ(double wx, double wz, float yaw) {
        double a = yaw * Mth.DEG_TO_RAD;
        return -wx * Math.sin(a) + wz * Math.cos(a);
    }

    /**
     * How far a point (in its frame) is from its outside (0 on it or in it): the distance a player is from the meteor
     * itself, not from its middle (for waking him). Its signed distance is near enough a true distance out here (its
     * roughening is small beside it), and is floored at nought.
     */
    public double distanceOutside(double x, double y, double z) {
        return Math.max(0.0, outside(x, y, z));
    }

    // ------------------------------------------------------------------ arithmetic

    private static double len(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** A box with rounded edges: its signed distance (half extents hx, hy, hz; edges rounded by r). */
    private static double roundBox(double x, double y, double z, double hx, double hy, double hz, double r) {
        double qx = Math.abs(x) - (hx - r);
        double qy = Math.abs(y) - (hy - r);
        double qz = Math.abs(z) - (hz - r);
        double out = len(Math.max(qx, 0.0), Math.max(qy, 0.0), Math.max(qz, 0.0));
        return out + Math.min(Math.max(qx, Math.max(qy, qz)), 0.0) - r;
    }

    /** A smooth union of two distances (k: how broad the fillet between them). */
    private static double smin(double a, double b, double k) {
        double h = Mth.clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
        return b + (a - b) * h - k * h * (1.0 - h);
    }

    /** Smooth value noise (-1 to 1), its own for each {@code channel}. */
    public double noise(double x, double y, double z, int channel) {
        int x0 = Mth.floor(x);
        int y0 = Mth.floor(y);
        int z0 = Mth.floor(z);
        double tx = fade(x - x0);
        double ty = fade(y - y0);
        double tz = fade(z - z0);
        double c000 = lattice(x0, y0, z0, channel);
        double c100 = lattice(x0 + 1, y0, z0, channel);
        double c010 = lattice(x0, y0 + 1, z0, channel);
        double c110 = lattice(x0 + 1, y0 + 1, z0, channel);
        double c001 = lattice(x0, y0, z0 + 1, channel);
        double c101 = lattice(x0 + 1, y0, z0 + 1, channel);
        double c011 = lattice(x0, y0 + 1, z0 + 1, channel);
        double c111 = lattice(x0 + 1, y0 + 1, z0 + 1, channel);
        double a = Mth.lerp(tx, c000, c100);
        double b = Mth.lerp(tx, c010, c110);
        double c = Mth.lerp(tx, c001, c101);
        double d = Mth.lerp(tx, c011, c111);
        return Mth.lerp(tz, Mth.lerp(ty, a, b), Mth.lerp(ty, c, d));
    }

    private static double fade(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private double lattice(int x, int y, int z, int channel) {
        long h = mix(this.noiseSeed + channel * 0x9E3779B97F4A7C15L, x, y, z);
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    /** A grain of chance (0 to 1) for the block at a point, its own for each {@code channel}. */
    public double hash(double x, double y, double z, int channel) {
        long h = mix(this.noiseSeed ^ (channel * 0xC2B2AE3D27D4EB4FL), Mth.floor(x), Mth.floor(y), Mth.floor(z));
        return (h >>> 11) * 0x1.0p-53;
    }

    private static long mix(long seed, int x, int y, int z) {
        long h = seed ^ (x * 0x632BE59BD9B4E019L) ^ (y * 0x8CB92BA72F3D8DD7L) ^ (z * 0x52DCE729DA3ED87BL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }
}
