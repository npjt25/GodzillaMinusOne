package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * One of the two scenes Godzilla Minus Zero and King Ghidorah have together, tick by tick: where each of them is, which of his
 * clips he's in, and what the beam does (tools/make_rival_scenes.py bakes all of it: rival_scenes/*.json, and the clips in
 * animations/entity/*_rivals.animation.json). Its space: Godzilla at the origin facing -z, x to his right, blocks.
 */
public final class RivalSceneScript {
    /** Their first meeting (42.4 s), and King Ghidorah finishing him off at the end of round one (26.65 s). */
    public enum Kind {
        FIRST_CONTACT, ROUND_ONE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    // first contact's moments (ticks: tools/rival_first_contact.py)
    public static final int CHALLENGE = 170;
    public static final int RESPONSE = 210;
    public static final int IGNITION = 268;
    public static final int TAKEOFF = 648;
    public static final int RETRACT = 678;
    public static final int FIRE = 698;
    public static final int DODGE = 710;
    public static final int NEAR_MISS = 723;
    public static final int CLOUDS = 778;
    public static final int THIN = 800;
    public static final int SPENT = 822;
    public static final int DESCENT = 856;
    public static final int LAND = 884;
    // ...and round one's (tools/rival_round_one.py)
    public static final int SHOVE = 11;
    public static final int SURGE = 76;
    public static final int HOLD = 136;
    public static final int FIRST_BEAM = 270;
    public static final int SECOND_BEAM = 350;
    public static final int BEAM_FOR = 13;
    public static final int RELEASE = 384;
    public static final int IMPACT = 462;

    /**
     * Parts of the first told quicker than they're laid out, for them to be at their own pace as they're seen: from, till, how many of
     * the script's ticks go by in one of the game's. (Laid out as the film has it, his beam crawls out and King Ghidorah hangs beside it.)
     */
    private static final double[][] QUICKER = {{TAKEOFF, FIRE, 1.5}, {FIRE, SPENT, 2.0}};

    /** The script's tick, {@code ticks} of the game's into it. */
    public static double tick(Kind kind, double ticks) {
        double n = ticks;
        if (kind == Kind.FIRST_CONTACT) {
            for (double[] part : QUICKER) {
                n += Mth.clamp((n - part[0]) * (part[2] - 1.0), 0.0, (part[1] - part[0]) * (1.0 - 1.0 / part[2]));
            }
        }
        return n;
    }

    /** How many of the game's ticks into it the script's {@code n} comes. */
    public static double when(Kind kind, double n) {
        double ticks = n;
        if (kind == Kind.FIRST_CONTACT) {
            for (double[] part : QUICKER) {
                ticks -= Mth.clamp(n - part[0], 0.0, part[1] - part[0]) * (1.0 - 1.0 / part[2]);
            }
        }
        return ticks;
    }

    /** A phase of one, by the tick it begins at. */
    private record Phase(int from, String name) {
    }

    private static final Phase[] FIRST_CONTACT_PHASES = {new Phase(0, "initial standoff"), new Phase(CHALLENGE, "ghidorah's challenge"), new Phase(RESPONSE, "godzilla's response"),
            new Phase(IGNITION, "tail ignition"), new Phase(388, "threat recognised"), new Phase(428, "dorsal charge"), new Phase(570, "atomic compression"), new Phase(610, "skyward raise"),
            new Phase(TAKEOFF, "ghidorah's takeoff"), new Phase(RETRACT, "dorsal retraction"), new Phase(690, "atomic discharge"), new Phase(DODGE, "the dodge"),
            new Phase(750, "beam observed"), new Phase(CLOUDS, "cloud penetration"), new Phase(SPENT, "atmospheric explosion"), new Phase(DESCENT, "emergency descent"), new Phase(894, "recovery")};
    private static final Phase[] ROUND_ONE_PHASES = {new Phase(0, "combat shove"), new Phase(50, "opening stance"), new Phase(SURGE, "surge and capture"), new Phase(HOLD, "restraint"),
            new Phase(210, "chest inspection"), new Phase(268, "first point-blank beam"), new Phase(290, "head repositioned"), new Phase(348, "second point-blank beam"),
            new Phase(RELEASE, "release"), new Phase(440, "collapse"), new Phase(472, "defeated"), new Phase(504, "ghidorah victorious")};

    private static final class Poses extends ModelPoses {
        Poses(String model, JsonObject places) {
            super("geo/entity/" + model + ".geo.json");
            JsonObject clips = read("animations/entity/" + model + "_rivals.animation.json").getAsJsonObject("animations");
            for (String name : clips.keySet()) {
                clip(name.substring(name.lastIndexOf('.') + 1), clips.getAsJsonObject(name), null, true);
            }
            points(places);
        }
    }

    /** (Read the first time either's wanted: a big file each.) */
    private static final class All {
        private static final JsonObject FIRST = ModelPoses.read("rival_scenes/first_contact.json");
        private static final ModelPoses ZERO = new Poses("godzilla_minus_zero", FIRST.getAsJsonObject("points").getAsJsonObject("zero"));
        private static final ModelPoses KING = new Poses("king_ghidorah", FIRST.getAsJsonObject("points").getAsJsonObject("king"));
        private static final RivalSceneScript FIRST_CONTACT = new RivalSceneScript(Kind.FIRST_CONTACT, FIRST);
        private static final RivalSceneScript ROUND_ONE = new RivalSceneScript(Kind.ROUND_ONE, ModelPoses.read("rival_scenes/round_one.json"));
    }

    public static RivalSceneScript of(Kind kind) {
        return kind == Kind.FIRST_CONTACT ? All.FIRST_CONTACT : All.ROUND_ONE;
    }

    /** Which clip a tick's in: its name, and the tick it begins at. */
    private record Cue(String clip, int from) {
    }

    private final Kind kind;
    public final int length;
    private final Cue[] zeroClips;
    private final Cue[] kingClips;
    private final double[] zeroZ;
    private final double[] kingX;
    private final double[] kingY;
    private final double[] kingZ;
    /** How much of his place goes with how far off he stands (1 on the ground before him, 0 up by the beam); and how far that's baked as. */
    private final double[] away;
    private final double baked;
    /** Which way he faces: degrees clockwise from the way Godzilla does. */
    private final double[] kingYaw;
    /** Each dorsal plate of Godzilla's, by the tick it lights. */
    private final Map<String, Integer> plates = new HashMap<>();
    /** His beam: from where, which way, and how far it's got, tick by tick. */
    public final Vec3 beamFrom;
    public final Vec3 beamWay;
    private final double[] beamReach;

    private RivalSceneScript(Kind kind, JsonObject from) {
        this.kind = kind;
        this.length = from.get("length").getAsInt();
        this.zeroClips = cues(from.getAsJsonArray("zero_clips"));
        this.kingClips = cues(from.getAsJsonArray("king_clips"));
        this.zeroZ = ModelPoses.numbers(from.getAsJsonObject("zero").getAsJsonArray("z"));
        JsonObject king = from.getAsJsonObject("king");
        this.kingX = ModelPoses.numbers(king.getAsJsonArray("x"));
        this.kingY = ModelPoses.numbers(king.getAsJsonArray("y"));
        this.kingZ = ModelPoses.numbers(king.getAsJsonArray("z"));
        this.away = king.has("away") ? ModelPoses.numbers(king.getAsJsonArray("away")) : null;
        this.baked = from.has("away") ? from.get("away").getAsDouble() : 0.0;
        this.kingYaw = king.has("yaw") ? ModelPoses.numbers(king.getAsJsonArray("yaw")) : null;
        if (from.has("plates")) {
            JsonObject lit = from.getAsJsonObject("plates");
            lit.keySet().forEach(plate -> this.plates.put(plate, lit.get(plate).getAsInt()));
        }
        JsonObject beam = from.has("beam") ? from.getAsJsonObject("beam") : null;
        this.beamFrom = beam == null ? Vec3.ZERO : vec(beam.getAsJsonArray("from"));
        this.beamWay = beam == null ? Vec3.ZERO : vec(beam.getAsJsonArray("way"));
        this.beamReach = beam == null ? new double[] {0.0} : ModelPoses.numbers(beam.getAsJsonArray("reach"));
    }

    private static Vec3 vec(JsonArray a) {
        return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble());
    }

    private static Cue[] cues(JsonArray list) {
        Cue[] out = new Cue[list.size()];
        for (int i = 0; i < out.length; i++) {
            JsonElement cue = list.get(i);
            out[i] = new Cue(cue.getAsJsonArray().get(0).getAsString(), cue.getAsJsonArray().get(1).getAsInt());
        }
        return out;
    }

    private static double at(double[] list, double n) {
        double x = Mth.clamp(n, 0.0, list.length - 1.0);
        int i = Math.min((int) x, list.length - 1);
        return Mth.lerp(x - i, list[i], list[Math.min(i + 1, list.length - 1)]);
    }

    private static Cue cue(Cue[] list, double n) {
        int i = list.length - 1;
        while (i > 0 && list[i].from > n) {
            i--;
        }
        return list[i];
    }

    /** Where Godzilla is. */
    public Vec3 zero(double n) {
        return new Vec3(0.0, 0.0, at(this.zeroZ, n));
    }

    /** Where King Ghidorah is, over the ground, standing {@code distance} blocks off to begin with (first contact alone). */
    public Vec3 king(double n, double distance) {
        double z = at(this.kingZ, n);
        return new Vec3(at(this.kingX, n), at(this.kingY, n), this.away == null ? z : z + at(this.away, n) * (this.baked - distance));
    }

    public float kingYaw(double n) {
        return this.kingYaw == null ? 180.0F : (float) at(this.kingYaw, n);
    }

    public ModelPoses.Pose zeroPose(double n) {
        Cue cue = cue(this.zeroClips, n);
        return All.ZERO.pose(cue.clip, (n - cue.from) / 20.0);
    }

    public ModelPoses.Pose kingPose(double n) {
        Cue cue = cue(this.kingClips, n);
        return All.KING.pose(cue.clip, (n - cue.from) / 20.0);
    }

    public String zeroClip(double n) {
        return cue(this.zeroClips, n).clip;
    }

    public String kingClip(double n) {
        return cue(this.kingClips, n).clip;
    }

    /** The tick {@code plate} of his lights at; past the end of it: it never does. */
    public int lit(String plate) {
        return this.plates.getOrDefault(plate, Integer.MAX_VALUE);
    }

    public Map<String, Integer> plates() {
        return this.plates;
    }

    /** How far along his beam's line (blocks) it goes off, up in the sky, if there's no storm's cloud in its way before. */
    public static final double GOES_OFF = 312.0;

    /** How far his beam's got from his mouth, blocks; 0: there's none. */
    public double beamReach(double n) {
        return n < FIRE || n >= SPENT || this.kind != Kind.FIRST_CONTACT ? 0.0 : at(this.beamReach, n);
    }

    /** What part of it {@code n} is in. */
    public String phase(double n) {
        Phase[] list = this.kind == Kind.FIRST_CONTACT ? FIRST_CONTACT_PHASES : ROUND_ONE_PHASES;
        int i = list.length - 1;
        while (i > 0 && list[i].from > n) {
            i--;
        }
        return list[i].name;
    }
}
