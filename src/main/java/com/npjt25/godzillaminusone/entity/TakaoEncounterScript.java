package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The battle of Godzilla Minus One and the Takao as it was worked out (tools/make_takao_encounter.py): his clips
 * (animation.godzilla.takao_*), how high he is in the water, how she leans, sinks and is shoved by him, where he is against
 * her, each shell of hers and where it lands, all by the tick from his jaw's growing back. One particular battle, somewhere
 * in the world, is a {@link TakaoEncounterPlan}.
 */
public final class TakaoEncounterScript extends ModelPoses {
    private static final String PREFIX = "animation.godzilla.takao_";

    /**
     * One shell of hers: the tick it lands ({@code at}), what it lands on (a "hit_..." place on him, or "water"), the turret
     * and the barrel (-1, 0, 1) it's from, and how far off that place (blocks: to his right, up, ahead).
     */
    public record Shot(int at, String what, int turret, int barrel, double right, double up, double ahead) {
        public boolean water() {
            return this.what.equals("water");
        }

        /** The place on him it lands on ({@link ModelPoses#has}). */
        public String point() {
            return switch (this.what) {
                case "face" -> "upper_teeth";
                case "throat" -> "throat";
                default -> "hit_" + this.what;
            };
        }
    }

    private static volatile TakaoEncounterScript loaded;

    private final Map<TakaoEncounterPhase, Integer> starts = new EnumMap<>(TakaoEncounterPhase.class);
    private final List<TakaoEncounterPhase> order = new ArrayList<>();
    private final String[] clips;
    private final int[] clipStarts;
    /** Every tick: his model's origin above the water, and out from her middle line on the side he boards her from (blocks). */
    private final double[] rise;
    private final double[] out;
    /** ...her lean towards him, bow up (degrees), down in the water, shoved off by him (blocks), and how fast, of the speed she comes at. */
    private final double[] roll;
    private final double[] bow;
    private final double[] dip;
    private final double[] shove;
    private final double[] way;
    /** How far she's come by each tick, in ticks at the speed she comes at. */
    private final double[] gone;
    private final List<Shot> shots = new ArrayList<>();
    private final Map<String, Vec3> anchors = new HashMap<>();
    /** How far forward of her middle he boards her (blocks). */
    public final double along;

    public static TakaoEncounterScript get() {
        TakaoEncounterScript script = loaded;
        if (script == null) {
            synchronized (TakaoEncounterScript.class) {
                if (loaded == null) {
                    loaded = new TakaoEncounterScript();
                }
                script = loaded;
            }
        }
        return script;
    }

    private TakaoEncounterScript() {
        super("geo/entity/godzilla.geo.json");
        JsonObject motion = read("takao_encounter/motion.json");
        for (JsonElement e : motion.getAsJsonArray("phases")) {
            TakaoEncounterPhase phase = TakaoEncounterPhase.valueOf(e.getAsJsonArray().get(0).getAsString());
            this.starts.put(phase, e.getAsJsonArray().get(1).getAsInt());
            this.order.add(phase);
        }
        this.rise = numbers(motion.getAsJsonArray("rise"));
        this.out = numbers(motion.getAsJsonArray("out"));
        this.roll = numbers(motion.getAsJsonArray("roll"));
        this.bow = numbers(motion.getAsJsonArray("bow"));
        this.dip = numbers(motion.getAsJsonArray("dip"));
        this.shove = numbers(motion.getAsJsonArray("shove"));
        this.way = numbers(motion.getAsJsonArray("way"));
        this.gone = new double[this.way.length];
        for (int i = 1; i < this.gone.length; i++) {
            this.gone[i] = this.gone[i - 1] + (this.way[i - 1] + this.way[i]) / 2.0;
        }
        this.along = motion.get("along").getAsDouble();
        JsonObject animations = read("animations/entity/godzilla.animation.json").getAsJsonObject("animations");
        JsonArray list = motion.getAsJsonArray("clips");
        this.clips = new String[list.size()];
        this.clipStarts = new int[this.clips.length];
        for (int i = 0; i < this.clips.length; i++) {
            this.clips[i] = list.get(i).getAsJsonArray().get(0).getAsString();
            this.clipStarts[i] = list.get(i).getAsJsonArray().get(1).getAsInt();
            clip(this.clips[i], animations.getAsJsonObject(PREFIX + this.clips[i]), null);
        }
        for (JsonElement e : motion.getAsJsonArray("shots")) {
            JsonArray s = e.getAsJsonArray();
            this.shots.add(new Shot(s.get(0).getAsInt(), s.get(1).getAsString(), s.get(2).getAsInt(), s.get(3).getAsInt(),
                    s.get(4).getAsDouble(), s.get(5).getAsDouble(), s.get(6).getAsDouble()));
        }
        JsonObject on = motion.getAsJsonObject("anchors");
        for (String name : on.keySet()) {
            double[] p = numbers(on.getAsJsonArray(name));
            this.anchors.put(name, new Vec3(p[0], p[1], p[2]));
        }
        points(motion.getAsJsonObject("points"));
    }

    // ------------------------------------------------------------------ by the tick ({@code n}: the script's own)

    /** The tick {@code phase} begins. */
    public int start(TakaoEncounterPhase phase) {
        return this.starts.getOrDefault(phase, 0);
    }

    /** The phases it has, in order. */
    public List<TakaoEncounterPhase> phases() {
        return List.copyOf(this.order);
    }

    public TakaoEncounterPhase phase(double n) {
        TakaoEncounterPhase now = this.order.get(0);
        for (TakaoEncounterPhase phase : this.order) {
            if (this.starts.get(phase) <= n) {
                now = phase;
            }
        }
        return now;
    }

    /** The last tick of it. */
    public int end() {
        return start(TakaoEncounterPhase.COMPLETE);
    }

    public List<Shot> shots() {
        return this.shots;
    }

    private int clipAt(double n) {
        int i = 0;
        while (i + 1 < this.clips.length && this.clipStarts[i + 1] <= n) {
            i++;
        }
        return i;
    }

    /** The name of the clip he's at (animation.godzilla.takao_...). */
    public String clip(double n) {
        return PREFIX + this.clips[clipAt(n)];
    }

    /** How he is; on {@code side} -1 (she's on his left, and he boards her from port) the other way round. */
    public Pose posed(double n, int side) {
        int i = clipAt(n);
        Pose pose = pose(this.clips[i], (Math.max(0.0, n) - this.clipStarts[i]) / 20.0);
        pose.rise = rise(n);
        return side < 0 ? pose.mirrored() : pose;
    }

    private static double at(double[] of, double n) {
        double x = Mth.clamp(n, 0.0, of.length - 1.0);
        int i = (int) x;
        return i + 1 >= of.length ? of[of.length - 1] : Mth.lerp(x - i, of[i], of[i + 1]);
    }

    public double rise(double n) {
        return at(this.rise, n);
    }

    public double out(double n) {
        return at(this.out, n);
    }

    public double roll(double n) {
        return at(this.roll, n);
    }

    public double bow(double n) {
        return at(this.bow, n);
    }

    public double dip(double n) {
        return at(this.dip, n);
    }

    public double shove(double n) {
        return at(this.shove, n);
    }

    public double way(double n) {
        return at(this.way, n);
    }

    public double gone(double n) {
        return at(this.gone, n);
    }

    /** A place on her he, or his breath, comes to (to the side he boards from, up, forward). */
    public Vec3 anchor(String name) {
        Vec3 at = this.anchors.get(name);
        if (at == null) {
            throw new IllegalArgumentException(name);
        }
        return at;
    }

    public Map<String, Vec3> anchors() {
        return Map.copyOf(this.anchors);
    }
}
