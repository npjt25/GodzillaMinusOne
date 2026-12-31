package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Where Ghidorah's body is at any moment of what it's at, from the very clips it's drawn by: the server bites, treads and breaks things there. */
public final class WyvernPose extends ModelPoses {
    private static final String BITE = "bite";
    static final double SCALE = GhidorahEntity.UNIT / ModelPoses.UNIT;
    /** How high up its body the point it banks and pitches about is (blocks): GhidorahRenderer's. */
    public static final double PIVOT = 1.6 * GhidorahEntity.RENDER_SCALE;
    private static final String[] CLIPS = {BITE, "walk", "idle", "stomp", "lightning", "roar", "threat", "land", "takeoff", "fly_glide", "fly_land",
            "fly_lightning", "fly_bite", "fly_dive", "descent", "struggle", "recover"};
    private static final WyvernPose POSE = new WyvernPose();

    private WyvernPose() {
        super("geo/entity/ghidorah.geo.json");
        JsonObject clips = read("animations/entity/ghidorah.animation.json").getAsJsonObject("animations");
        for (String c : CLIPS) {
            clip(c, clips.getAsJsonObject("animation.ghidorah." + c), null);
        }
        // (its joints, and its model's own marker bones: tools/make_wyvern.py)
        StringBuilder p = new StringBuilder("{\"upper\": [\"mouth\", 0.0, 81.942, -43.495], \"lower\": [\"jaw_tip\", 0.0, 80.542, -41.895],"
                + "\"rump\": [\"pelvis\", 0.0, 33.0, 28.0], \"breast\": [\"chest\", 0.0, 36.0, -14.0], \"nape\": [\"neck_4\", 0.0, 54.9, -24.3],"
                + "\"head\": [\"head\", 0.0, 84.0, -26.0], \"tail_a\": [\"tail_4\", 0.0, 28.6, 54.9], \"tail_b\": [\"tail_8\", 0.0, 27.9, 82.4],"
                + "\"tail_tip\": [\"tail_tip\", 0.0, 42.0, 103.1]");
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_r" : "_l";
            int x = side == 0 ? -1 : 1;
            for (String[] at : new String[][] {{"hip", "leg_thigh", "10.0", "31.4", "24.0"}, {"knee", "leg_shin", "12.5", "20.4", "13.0"},
                    {"ankle", "leg_foot", "12.5", "9.4", "27.0"}, {"sole", "leg_toes", "12.8565", "1.004", "18.514"},
                    {"shoulder", "wing_shoulder", "14.0", "41.4", "-9.0"}, {"elbow", "wing_fore", "38.0", "51.4", "-6.0"},
                    {"hand", "wing_hand", "68.0", "62.4", "-6.0"}, {"claw", "wing_claw", "68.0", "57.0", "-11.0"},
                    {"tip1", "wing_tip1", "112.0", "51.4", "-6.0"}, {"tip2", "wing_tip2", "100.0", "23.4", "-6.0"}, {"tip3", "wing_tip3", "78.0", "7.4", "-6.0"}}) {
                p.append(", \"").append(at[0]).append(s).append("\": [\"").append(at[1]).append(s).append("\", ").append(x < 0 ? "-" : "").append(at[2])
                        .append(", ").append(at[3]).append(", ").append(at[4]).append(']');
            }
        }
        points(JsonParser.parseString(p.append('}').toString()).getAsJsonObject());
    }

    /** How it's drawn {@code seconds} into {@code clip}. */
    static Pose of(String clip, double seconds) {
        return POSE.pose(clip, seconds);
    }

    /** Midway between the ends of its jaws, {@code seconds} into its bite, standing at {@code at} facing {@code yaw}. */
    public static Vec3 jaws(Vec3 at, float yaw, double seconds) {
        return world(at, yaw, jaws(of(BITE, seconds)));
    }

    /** ...to its right, up, ahead of it, in any pose. */
    static Vec3 jaws(Pose pose) {
        return pose.at("upper", SCALE).lerp(pose.at("lower", SCALE), 0.5);
    }

    /** A place on it (to its right, up, ahead), it banked {@code roll} to its right and its nose {@code pitch} down (degrees): as GhidorahRenderer turns it. */
    static Vec3 tilted(Vec3 p, float pitch, float roll) {
        if (pitch == 0.0F && roll == 0.0F) {
            return p;
        }
        double cr = Mth.cos(roll * Mth.DEG_TO_RAD);
        double sr = Mth.sin(roll * Mth.DEG_TO_RAD);
        double cp = Mth.cos(pitch * Mth.DEG_TO_RAD);
        double sp = Mth.sin(pitch * Mth.DEG_TO_RAD);
        double y = p.y - PIVOT;
        double x = p.x * cr + y * sr;
        double up = y * cr - p.x * sr;
        return new Vec3(x, PIVOT + up * cp - p.z * sp, p.z * cp + up * sp);
    }
}
