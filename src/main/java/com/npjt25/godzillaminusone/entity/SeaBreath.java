package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonObject;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Godzilla Minus One's atomic breath at the surface of the sea, by the tick (tools/make_sea_breath.py: after the owner's
 * film): his plates driven out from the tip of his tail to his neck as he swims, up out of the water, curled over, thrown
 * back, and snapped forward to fire. How he holds himself at any moment of it is worked out here, the same on the server
 * as on every client, so that his beam leaves the mouth that's drawn. What's done with it: GodzillaEntity (its state),
 * client.render (him, his plates, his beam), client.SeaBreathEffects (the water, the light, the sounds).
 */
public final class SeaBreath extends ModelPoses {
    private static final String CLIP = "animation.godzilla.sea_breath";

    /** The first of his plates is driven out. */
    public static final int LIGHTS = 46;
    /** He starts up out of the water... */
    public static final int RISES = 232;
    /** ...and it's all but done; he's upright from about here, till he sinks again. */
    private static final int UPRIGHT = 256;
    private static final int DOWN_AGAIN = 412;
    /** He breathes in, his throat alight. */
    public static final int INHALES = 295;
    /** His head starts back. */
    public static final int THROWN_BACK = 310;
    /** Where he's to fire is settled: from here on nothing turns him. */
    public static final int LOCK = 318;
    /** His body comes down on the water. */
    public static final int SNAP = 320;
    public static final int FIRE = 322;
    public static final int STOP = 367;
    /** What he fired at goes up. */
    public static final int BLAST = 372;
    public static final int END = 447;

    /** The water under him has to be this deep for it (blocks). */
    static final double DEPTH = 20.0;
    /** ...and as deep as this ahead of him, for him to swim on. */
    static final double DEPTH_AHEAD = 17.0;
    /** How far his head turns to aim: {down, up, either side} (degrees). */
    static final float MIN_AIM = -25.0F;
    static final float MAX_AIM = 45.0F;
    static final float MAX_AIM_YAW = 35.0F;

    private static final int IN = 12;
    private static final int OUT = 20;

    private static volatile SeaBreath loaded;
    private final Map<String, Integer> lit = new HashMap<>();

    private SeaBreath() {
        super("geo/entity/godzilla.geo.json");
        JsonObject motion = read("sea_breath/motion.json");
        points(motion.getAsJsonObject("points"));
        JsonObject when = motion.getAsJsonObject("lit");
        for (String plate : when.keySet()) {
            this.lit.put(plate, when.get(plate).getAsInt());
        }
        clip(CLIP, read("animations/entity/godzilla.animation.json").getAsJsonObject("animations").getAsJsonObject(CLIP), null);
    }

    public static SeaBreath get() {
        SeaBreath s = loaded;
        if (s == null) {
            synchronized (SeaBreath.class) {
                s = loaded;
                if (s == null) {
                    loaded = s = new SeaBreath();
                }
            }
        }
        return s;
    }

    /** The tick each of his plates is driven out (by its bone). */
    public Map<String, Integer> lit() {
        return this.lit;
    }

    /** How brightly {@code plate} glows at {@code n}: lit as it's driven out, pulsing; out as he cools. */
    public float glow(String plate, double n) {
        Integer at = this.lit.get(plate);
        return at == null ? 0.0F : (float) (TakaoBattle.ramp(n, at, at + 7.0) * (0.88 + 0.12 * Math.sin(n * 0.35)) * (1.0 - TakaoBattle.ramp(n, STOP, STOP + 30.0)));
    }

    /** How hard he's charged, 0 to 1: as his plates go out, and then as he draws it up into his throat. */
    public static double charge(double n) {
        return 0.75 * Mth.clamp((n - LIGHTS) / 154.0, 0.0, 1.0) + 0.25 * TakaoBattle.ramp(n, INHALES, FIRE);
    }

    /** Him at {@code n}, his head turned by {@code aim} (up) and {@code aimYaw} (to his right) from where it is in the clip. */
    public Pose pose(double n, float aim, float aimYaw) {
        Pose pose = pose(CLIP, n / 20.0);
        // (not while he's curled over: as his neck straightens)
        double k = TakaoBattle.ramp(n, 300.0, LOCK);
        double[] head = pose.turn("Head");
        head[0] -= aim * k;
        head[1] += aimYaw * k;
        return pose;
    }

    /** The middle of his open mouth (to his right, up, ahead of his origin: blocks). */
    public static Vec3 mouth(Pose pose) {
        return pose.at("upper_teeth", 1.0).add(pose.at("lower_teeth", 1.0)).scale(0.5);
    }

    /** How much of his pose it has: out of his own swimming as it begins, back into it at the end. */
    public static double has(double n) {
        return TakaoBattle.ramp(n, 0.0, IN) * (1.0 - TakaoBattle.ramp(n, END - OUT, END));
    }

    /** His way through the water, of his top speed: less and less as he charges, none once he's up out of it. */
    static double pace(double n) {
        return n < STOP ? 1.0 - 0.5 * TakaoBattle.ramp(n, 90.0, 190.0) - 0.28 * TakaoBattle.ramp(n, 190.0, RISES) - 0.22 * TakaoBattle.ramp(n, RISES, 275.0)
                : 0.35 * TakaoBattle.ramp(n, 405.0, END);
    }

    static boolean upright(double n) {
        return n >= UPRIGHT && n < DOWN_AGAIN;
    }
}
