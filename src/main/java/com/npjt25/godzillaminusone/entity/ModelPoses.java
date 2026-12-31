package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How one of the Godzillas holds himself at any moment of a clip of his: worked out from the clips he's animated by and his
 * model's own joints, with nothing of GeckoLib's or the client's in it, so that the server and every client have the same
 * pose from the same clock. What's done with it: {@link EmilyChasePose} (Minus Zero after an Emily) and {@link
 * TakaoEncounterScript} (Minus One and the Takao), and {@link RivalSceneScript} (Minus Zero and King Ghidorah).
 */
public abstract class ModelPoses {
    /** Blocks a model unit, at Minus One's size (GodzillaRenderer: 7.83 / 16). */
    public static final double UNIT = 7.83 / 16.0;

    /** A bone of his model: its parent (-1: none), pivot and turn as the geometry file has them. */
    private record Bone(String name, int parent, double[] pivot, double[] turn) {
    }

    /** What one bone does in a clip: null, or one value (times null), or keys. */
    private record Channel(double[] times, double[][] values, boolean linear) {
        void at(double t, double[] out) {
            int n = this.values.length;
            if (this.times == null || t <= this.times[0]) {
                System.arraycopy(this.values[0], 0, out, 0, 3);
                return;
            }
            if (t >= this.times[n - 1]) {
                System.arraycopy(this.values[n - 1], 0, out, 0, 3);
                return;
            }
            int i = 0;
            int hi = n - 1;
            while (hi - i > 1) {
                int mid = (i + hi) >>> 1;
                if (this.times[mid] <= t) {
                    i = mid;
                } else {
                    hi = mid;
                }
            }
            double f = (t - this.times[i]) / (this.times[i + 1] - this.times[i]);
            if (this.linear) {
                for (int c = 0; c < 3; c++) {
                    out[c] = Mth.lerp(f, this.values[i][c], this.values[i + 1][c]);
                }
                return;
            }
            for (int c = 0; c < 3; c++) {
                double a = this.values[i][c];
                double b = this.values[i + 1][c];
                double before = i > 0 ? this.values[i - 1][c] : a;
                double after = i + 2 < n ? this.values[i + 2][c] : b;
                // (Catmull-Rom, as the clips ask for)
                out[c] = 0.5 * (2.0 * a + (b - before) * f + (2.0 * before - 5.0 * a + 4.0 * b - after) * f * f
                        + (3.0 * a - before - 3.0 * b + after) * f * f * f);
            }
        }
    }

    private record Clip(double length, boolean loop, Channel[] turns, Channel[] moves, Channel[] sizes, double[] rise) {
        double time(double seconds) {
            return this.loop ? seconds - Math.floor(seconds / this.length) * this.length : Mth.clamp(seconds, 0.0, this.length);
        }
    }

    /** A place on him: carried by a bone, in the model's units (x to his left, y up, z behind, as the geometry file has them). */
    private record Point(int bone, double x, double y, double z) {
    }

    private final List<Bone> bones = new ArrayList<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, Clip> clips = new HashMap<>();
    private final Map<String, Point> points = new HashMap<>();
    /** Each bone's opposite number across his middle (itself, on it): what plays its part when he's the other way round. */
    private final int[] across;
    private final int jaw;

    /** The model in {@code geometry} (a file of the mod's own). */
    protected ModelPoses(String geometry) {
        for (JsonElement e : read(geometry).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            JsonObject bone = e.getAsJsonObject();
            String name = bone.get("name").getAsString();
            int parent = bone.has("parent") ? this.index.getOrDefault(bone.get("parent").getAsString(), -1) : -1;
            this.index.put(name, this.bones.size());
            this.bones.add(new Bone(name, parent, three(bone.get("pivot")), three(bone.get("rotation"))));
        }
        this.jaw = this.index.getOrDefault("Jew", -1);       // (King Ghidorah has three, none of them this)
        this.across = new int[this.bones.size()];
        for (int i = 0; i < this.across.length; i++) {
            this.across[i] = i;
        }
        for (String[] pair : PAIRS) {
            Integer a = this.index.get(pair[0]);
            Integer b = this.index.get(pair[1]);
            if (a != null && b != null) {
                this.across[a] = b;
                this.across[b] = a;
            }
        }
    }

    /** His right side's bones and his left's (the claws' joints aren't quite each other's mirror, but near enough). */
    private static final String[][] PAIRS = {{"Leg", "Leg2"}, {"Leg_bone", "Leg_bone2"}, {"Foot", "Foot2"}, {"Foot3", "Foot4"}, {"Right_arm", "Left_arm"},
            {"bone", "bone4"}, {"bone2", "bone5"}, {"Finger", "Finger2"}, {"bone3", "bone6"}, {"o7", "o8"}, {"o4", "o"}, {"o5", "o2"}, {"o6", "o3"}};

    /** Reads clip {@code name}, {@code from} the animation file's own, with how far his origin is above the water each tick of it (null: not told). */
    protected final void clip(String name, JsonObject from, double[] rise) {
        clip(name, from, rise, false);
    }

    /** ...straight from key to key ({@code linear}: a clip with a key every tick or two), or in the curves GeckoLib makes of Catmull-Rom ones. */
    protected final void clip(String name, JsonObject from, double[] rise, boolean linear) {
        Channel[] turns = new Channel[this.bones.size()];
        Channel[] moves = new Channel[this.bones.size()];
        Channel[] sizes = new Channel[this.bones.size()];
        JsonObject moved = from.getAsJsonObject("bones");
        for (String bone : moved.keySet()) {
            int i = this.index.get(bone);
            turns[i] = channel(moved.getAsJsonObject(bone).get("rotation"), linear);
            moves[i] = channel(moved.getAsJsonObject(bone).get("position"), linear);
            if (linear) {
                sizes[i] = channel(moved.getAsJsonObject(bone).get("scale"), true);        // (the others' clips were made with none told of here)
            }
        }
        boolean loop = from.has("loop") && from.get("loop").getAsString().equals("true");
        this.clips.put(name, new Clip(from.get("animation_length").getAsDouble(), loop, turns, moves, sizes, rise));
    }

    /** Reads the named places on him. */
    protected final void points(JsonObject places) {
        for (String name : places.keySet()) {
            JsonArray p = places.getAsJsonArray(name);
            this.points.put(name, new Point(this.index.get(p.get(0).getAsString()), p.get(1).getAsDouble(), p.get(2).getAsDouble(), p.get(3).getAsDouble()));
        }
    }

    protected static double[] numbers(JsonArray a) {
        double[] out = new double[a.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = a.get(i).getAsDouble();
        }
        return out;
    }

    protected static JsonObject read(String path) {
        String file = "/assets/" + GodzillaMinusOne.MODID + "/" + path;
        try (InputStream in = ModelPoses.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("missing " + file);
            }
            Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static double[] three(JsonElement e) {
        double[] out = new double[3];
        if (e != null) {
            JsonArray a = e.getAsJsonArray();
            for (int i = 0; i < 3; i++) {
                out[i] = a.get(i).getAsDouble();
            }
        }
        return out;
    }

    private static Channel channel(JsonElement e, boolean linear) {
        if (e == null) {
            return null;
        }
        if (e.isJsonArray()) {
            return new Channel(null, new double[][] {three(e)}, linear);
        }
        JsonObject keys = e.getAsJsonObject();
        double[] times = new double[keys.size()];
        double[][] values = new double[times.length][];
        int i = 0;
        for (String key : keys.keySet()) {      // (written in order: tools/make_emily_chase_animations.py, tools/make_takao_encounter.py)
            times[i] = Double.parseDouble(key);
            JsonElement value = keys.get(key);
            values[i++] = three(value.isJsonObject() ? value.getAsJsonObject().get("post") : value);
        }
        return new Channel(times, values, linear);
    }

    // ------------------------------------------------------------------ a pose

    /** Every joint of his at one moment: turned (degrees) and moved (units) from how his model has it. */
    public final class Pose {
        final double[][] turn = new double[ModelPoses.this.bones.size()][3];
        final double[][] move = new double[ModelPoses.this.bones.size()][3];
        /** How big each is, of its own size (null: that size). */
        double[][] size;
        /** How far his model's origin is above the water (blocks, at his size). */
        public double rise;
        private final Matrix4d[] placed = new Matrix4d[ModelPoses.this.bones.size()];

        private boolean mirrored;

        /** Him the other way round: his left doing what his right does here, and every turn and lean of his the other way. */
        public Pose mirrored() {
            Pose out = new Pose();
            for (int i = 0; i < out.turn.length; i++) {
                double[] t = this.turn[ModelPoses.this.across[i]];
                double[] m = this.move[ModelPoses.this.across[i]];
                out.turn[i][0] = t[0];
                out.turn[i][1] = -t[1];
                out.turn[i][2] = -t[2];
                out.move[i][0] = -m[0];
                out.move[i][1] = m[1];
                out.move[i][2] = m[2];
            }
            out.rise = this.rise;
            out.mirrored = !this.mirrored;
            return out;
        }

        /** Bone {@code name}'s turn from its rest, degrees; null: no such bone. */
        public double[] turn(String name) {
            Integer i = ModelPoses.this.index.get(name);
            return i == null ? null : this.turn[i];
        }

        public double[] move(String name) {
            Integer i = ModelPoses.this.index.get(name);
            return i == null ? null : this.move[i];
        }

        /** ...and how big it is, of its own size: 1, all but ever. */
        public double size(String name, int axis) {
            Integer i = ModelPoses.this.index.get(name);
            return i == null || this.size == null || this.size[i] == null ? 1.0 : this.size[i][axis];
        }

        /** Jaws no further shut than this (degrees): something's between them. */
        public Pose jawsHeld(double open) {
            double[] j = this.turn[ModelPoses.this.jaw];
            j[0] = Math.max(j[0], open);
            this.placed[ModelPoses.this.jaw] = null;
            return this;
        }

        public double jaws() {
            return this.turn[ModelPoses.this.jaw][0];
        }

        /** This pose going over into {@code to}: 0 this, 1 that. */
        Pose blended(Pose to, double k) {
            if (k >= 1.0) {
                return to;
            }
            Pose out = new Pose();
            for (int i = 0; i < out.turn.length; i++) {
                for (int c = 0; c < 3; c++) {
                    out.turn[i][c] = Mth.lerp(k, this.turn[i][c], to.turn[i][c]);
                    out.move[i][c] = Mth.lerp(k, this.move[i][c], to.move[i][c]);
                }
            }
            out.rise = Mth.lerp(k, this.rise, to.rise);
            out.size = to.size;
            return out;
        }

        /** As GeckoLib places it: x the other way round from the file's. */
        private Matrix4d placed(int i) {
            Matrix4d m = this.placed[i];
            if (m == null) {
                Bone b = ModelPoses.this.bones.get(i);
                double[] r = this.turn[i];
                double[] p = this.move[i];
                m = b.parent < 0 ? new Matrix4d() : new Matrix4d(placed(b.parent));
                m.translate(-p[0] - b.pivot[0], p[1] + b.pivot[1], p[2] + b.pivot[2]);
                m.rotateZ(Math.toRadians(b.turn[2] + r[2]));
                m.rotateY(Math.toRadians(-(b.turn[1] + r[1])));
                m.rotateX(Math.toRadians(-(b.turn[0] + r[0])));
                if (this.size != null && this.size[i] != null) {
                    m.scale(this.size[i][0], this.size[i][1], this.size[i][2]);
                }
                m.translate(b.pivot[0], -b.pivot[1], -b.pivot[2]);
                this.placed[i] = m;
            }
            return m;
        }

        /** A point of a bone: {to his right, up, ahead} of his model's origin, in blocks at {@code scale} times Minus One's size. */
        private Vec3 at(int bone, double x, double y, double z, double scale) {
            Vector3d v = placed(bone).transformPosition(new Vector3d(-x, y, z));
            double s = UNIT * scale;
            return new Vec3(v.x * s, v.y * s, -v.z * s);
        }

        /** A named place on him (its motion.json): to his right, up, ahead of his model's origin, blocks. */
        public Vec3 at(String point, double scale) {
            Point p = point(point);
            // (the other way round: the place that plays its part)
            return this.mirrored ? at(ModelPoses.this.across[p.bone], -p.x, p.y, p.z, scale) : at(p.bone, p.x, p.y, p.z, scale);
        }

        /** Part of the way ({@code k}) from his jaws' hinge to a tooth of his {@code upper} or lower jaw, {@code side} units to his left. */
        public Vec3 jaw(boolean upper, double k, double side, double scale) {
            Point hinge = point("hinge");
            Point tip = point(upper ? "upper_teeth" : "lower_teeth");
            return at(tip.bone, side, Mth.lerp(k, hinge.y, tip.y), Mth.lerp(k, hinge.z, tip.z), scale);
        }
    }

    private Point point(String name) {
        Point p = this.points.get(name);
        if (p == null) {
            throw new IllegalArgumentException(name);
        }
        return p;
    }

    /** How bone {@code name} is turned at rest, degrees, as the geometry file has it. */
    protected final double[] rest(String name) {
        return this.bones.get(this.index.get(name)).turn;
    }

    /** Whether he has a place called {@code name}. */
    public boolean has(String name) {
        return this.points.containsKey(name);
    }

    /** How long a clip is, seconds; 0: he has none such. */
    protected final double length(String clip) {
        Clip c = this.clips.get(clip);
        return c == null ? 0.0 : c.length;
    }

    /** How he is {@code seconds} into {@code name} (round again, if it goes round). */
    public final Pose pose(String name, double seconds) {
        Clip clip = this.clips.get(name);
        Pose out = new Pose();
        double t = clip.time(seconds);
        for (int i = 0; i < out.turn.length; i++) {
            if (clip.turns[i] != null) {
                clip.turns[i].at(t, out.turn[i]);
            }
            if (clip.moves[i] != null) {
                clip.moves[i].at(t, out.move[i]);
            }
            if (clip.sizes[i] != null) {
                if (out.size == null) {
                    out.size = new double[out.turn.length][];
                }
                clip.sizes[i].at(t, out.size[i] = new double[3]);
            }
        }
        out.rise = clip.rise == null ? 0.0 : rise(clip, t);
        return out;
    }

    private static double rise(Clip clip, double t) {
        double x = t * 20.0;
        int i = Math.min((int) x, clip.rise.length - 1);
        int j = Math.min(i + 1, clip.rise.length - 1);
        return Mth.lerp(x - (int) x, clip.rise[i], clip.rise[j]);
    }

    /** A place on him in the world: his model's origin at {@code origin}, facing {@code yaw}. */
    public static Vec3 world(Vec3 origin, float yaw, Vec3 local) {
        Vec3 fore = Vec3.directionFromRotation(0.0F, yaw);
        return new Vec3(origin.x - fore.z * local.x + fore.x * local.z, origin.y + local.y, origin.z + fore.x * local.x + fore.z * local.z);
    }
}
