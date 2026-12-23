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
 * How Godzilla Minus Zero holds himself, chasing the Emily, at any moment of it: worked out from the very clips he's
 * animated by (animation.gojira.emily_*) and his model's own joints, with nothing of GeckoLib's or the client's in it. The
 * server finds his jaws by it (so what he bites is what's drawn between them), and each client draws him by it
 * (client.render.GodzillaMinusZeroModel), so both have the same pose from the same clock.
 */
public final class EmilyChasePose {
    private static final String PREFIX = "animation.gojira.emily_";
    /** Blocks a model unit, at Minus One's size (GodzillaRenderer: 7.83 / 16). */
    public static final double UNIT = 7.83 / 16.0;
    /** How long one clip's blended into the next (ticks) where they aren't one movement: a bite begun early. */
    public static final double BLEND = 6.0;

    /** A bone of his model: its parent (-1: none), pivot and turn as the geometry file has them. */
    private record Bone(String name, int parent, double[] pivot, double[] turn) {
    }

    /** What one bone does in a clip: null, or one value (times null), or keys. */
    private record Channel(double[] times, double[][] values) {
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

    private record Clip(double length, boolean loop, Channel[] turns, Channel[] moves, double[] rise) {
        double time(double seconds) {
            return this.loop ? seconds - Math.floor(seconds / this.length) * this.length : Mth.clamp(seconds, 0.0, this.length);
        }
    }

    /** A place on him: carried by a bone, in the model's units (x to his left, y up, z behind, as the geometry file has them). */
    private record Point(int bone, double x, double y, double z) {
    }

    private static volatile EmilyChasePose loaded;

    private final List<Bone> bones = new ArrayList<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, Clip> clips = new HashMap<>();
    private final Map<String, Point> points = new HashMap<>();
    private final int jaw;

    public static EmilyChasePose get() {
        EmilyChasePose pose = loaded;
        if (pose == null) {
            synchronized (EmilyChasePose.class) {
                if (loaded == null) {
                    loaded = new EmilyChasePose();
                }
                pose = loaded;
            }
        }
        return pose;
    }

    private EmilyChasePose() {
        JsonObject geometry = read("geo/entity/godzilla_minus_zero.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for (JsonElement e : geometry.getAsJsonArray("bones")) {
            JsonObject bone = e.getAsJsonObject();
            String name = bone.get("name").getAsString();
            int parent = bone.has("parent") ? this.index.getOrDefault(bone.get("parent").getAsString(), -1) : -1;
            this.index.put(name, this.bones.size());
            this.bones.add(new Bone(name, parent, three(bone.get("pivot")), three(bone.get("rotation"))));
        }
        this.jaw = this.index.get("Jew");
        JsonObject motion = read("emily_chase/motion.json");
        JsonObject rises = motion.getAsJsonObject("rise");
        JsonObject animations = read("animations/entity/godzilla_minus_zero.animation.json").getAsJsonObject("animations");
        for (String name : rises.keySet()) {
            JsonObject clip = animations.getAsJsonObject(PREFIX + name);
            Channel[] turns = new Channel[this.bones.size()];
            Channel[] moves = new Channel[this.bones.size()];
            JsonObject moved = clip.getAsJsonObject("bones");
            for (String bone : moved.keySet()) {
                int i = this.index.get(bone);
                turns[i] = channel(moved.getAsJsonObject(bone).get("rotation"));
                moves[i] = channel(moved.getAsJsonObject(bone).get("position"));
            }
            JsonArray r = rises.getAsJsonArray(name);
            double[] rise = new double[r.size()];
            for (int i = 0; i < rise.length; i++) {
                rise[i] = r.get(i).getAsDouble();
            }
            boolean loop = clip.has("loop") && clip.get("loop").getAsString().equals("true");
            this.clips.put(name, new Clip(clip.get("animation_length").getAsDouble(), loop, turns, moves, rise));
        }
        JsonObject places = motion.getAsJsonObject("points");
        for (String name : places.keySet()) {
            JsonArray p = places.getAsJsonArray(name);
            this.points.put(name, new Point(this.index.get(p.get(0).getAsString()), p.get(1).getAsDouble(), p.get(2).getAsDouble(), p.get(3).getAsDouble()));
        }
    }

    private static JsonObject read(String path) {
        String file = "/assets/" + GodzillaMinusOne.MODID + "/" + path;
        try (InputStream in = EmilyChasePose.class.getResourceAsStream(file)) {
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

    private static Channel channel(JsonElement e) {
        if (e == null) {
            return null;
        }
        if (e.isJsonArray()) {
            return new Channel(null, new double[][] {three(e)});
        }
        JsonObject keys = e.getAsJsonObject();
        double[] times = new double[keys.size()];
        double[][] values = new double[times.length][];
        int i = 0;
        for (String key : keys.keySet()) {      // (written in order: tools/make_emily_chase_animations.py)
            times[i] = Double.parseDouble(key);
            JsonElement value = keys.get(key);
            values[i++] = three(value.isJsonObject() ? value.getAsJsonObject().get("post") : value);
        }
        return new Channel(times, values);
    }

    // ------------------------------------------------------------------ a pose

    /** Every joint of his at one moment: turned (degrees) and moved (units) from how his model has it. */
    public final class Pose {
        final double[][] turn = new double[EmilyChasePose.this.bones.size()][3];
        final double[][] move = new double[EmilyChasePose.this.bones.size()][3];
        /** How far his model's origin is above the water (blocks, at Minus Zero's size). */
        public double rise;
        private final Matrix4d[] placed = new Matrix4d[EmilyChasePose.this.bones.size()];

        /** Bone {@code name}'s turn from its rest, degrees; null: no such bone. */
        public double[] turn(String name) {
            Integer i = EmilyChasePose.this.index.get(name);
            return i == null ? null : this.turn[i];
        }

        public double[] move(String name) {
            Integer i = EmilyChasePose.this.index.get(name);
            return i == null ? null : this.move[i];
        }

        /** Jaws no further shut than this (degrees): something's between them. */
        public Pose jawsHeld(double open) {
            double[] j = this.turn[EmilyChasePose.this.jaw];
            j[0] = Math.max(j[0], open);
            this.placed[EmilyChasePose.this.jaw] = null;
            return this;
        }

        public double jaws() {
            return this.turn[EmilyChasePose.this.jaw][0];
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
            return out;
        }

        /** As GeckoLib places it: x the other way round from the file's. */
        private Matrix4d placed(int i) {
            Matrix4d m = this.placed[i];
            if (m == null) {
                Bone b = EmilyChasePose.this.bones.get(i);
                double[] r = this.turn[i];
                double[] p = this.move[i];
                m = b.parent < 0 ? new Matrix4d() : new Matrix4d(placed(b.parent));
                m.translate(-p[0] - b.pivot[0], p[1] + b.pivot[1], p[2] + b.pivot[2]);
                m.rotateZ(Math.toRadians(b.turn[2] + r[2]));
                m.rotateY(Math.toRadians(-(b.turn[1] + r[1])));
                m.rotateX(Math.toRadians(-(b.turn[0] + r[0])));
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

        /** A named place on him (emily_chase/motion.json): to his right, up, ahead of his model's origin, blocks. */
        public Vec3 at(String point, double scale) {
            Point p = point(point);
            return at(p.bone, p.x, p.y, p.z, scale);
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

    /** Whether he has a place called {@code name}. */
    public boolean has(String name) {
        return this.points.containsKey(name);
    }

    /** How long {@code state}'s clip is, seconds; 0: it has none. */
    public double length(EmilyChaseState state) {
        Clip clip = state.clip() == null ? null : this.clips.get(state.clip());
        return clip == null ? 0.0 : clip.length;
    }

    /**
     * How far into {@code state}'s clip (seconds) {@code in} ticks of it are, {@code ticks} being how long it's to last:
     * the clip stretched to that (but those that go round: at their own pace).
     */
    public double clip(EmilyChaseState state, double in, int ticks) {
        if (state.loops()) {
            return in / 20.0;
        }
        return length(state) * Mth.clamp(in / Math.max(1, ticks), 0.0, 1.0);
    }

    /**
     * What he was at before what he's at now, and how far into it he'd got as he went over to the other: his clips follow
     * straight on from each other ({@code cut} false), but not where one was broken off part way ({@code cut}), where he's
     * brought out of the one into the next over {@link #BLEND} ticks, the one still running on meanwhile.
     */
    public record Before(EmilyChaseState state, double in, int ticks, boolean cut) {
        /** Leaving {@code state} for {@code to}, {@code in} of its {@code ticks} ticks in. */
        public static Before leaving(EmilyChaseState state, double in, int ticks, EmilyChaseState to) {
            boolean on = in >= ticks && !state.loops() && to != EmilyChaseState.AFTER_HER && EmilyChasePlan.next(state) == to;
            return new Before(state, in, ticks, !on);
        }
    }

    /**
     * How he is {@code in} ticks into {@code state}, which is to last {@code ticks}. (A little before it's begun, {@code
     * in} below 0, he's still finishing the one before.) The same sum on the server, for his jaws, and on every client, to
     * draw him.
     */
    public Pose posed(EmilyChaseState state, double in, int ticks, Before before) {
        boolean from = before != null && before.state.engaged();
        if (from && in < 0.0) {
            return pose(before.state, clip(before.state, before.in + in, before.ticks));
        }
        Pose pose = pose(state, clip(state, Math.max(0.0, in), ticks));
        // (up again from under the water and on after her, or going under from the top of it: that takes him longer)
        double blend = state == EmilyChaseState.AFTER_HER || state == EmilyChaseState.SUBMERGE ? BLEND * 5.0 : BLEND;
        if (from && before.cut && in < blend) {
            double k = in / blend;
            return pose(before.state, clip(before.state, before.in + in, before.ticks)).blended(pose, k * k * (3.0 - 2.0 * k));
        }
        return pose;
    }

    /** How he is {@code seconds} into {@code state}'s clip (round again, if it goes round). */
    public Pose pose(EmilyChaseState state, double seconds) {
        Clip clip = this.clips.get(state.clip());
        Pose out = new Pose();
        double t = clip.time(seconds);
        for (int i = 0; i < out.turn.length; i++) {
            if (clip.turns[i] != null) {
                clip.turns[i].at(t, out.turn[i]);
            }
            if (clip.moves[i] != null) {
                clip.moves[i].at(t, out.move[i]);
            }
        }
        out.rise = rise(clip, t);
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
