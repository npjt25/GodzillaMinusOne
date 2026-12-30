package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;

/** Where Ghidorah's jaws are at any moment of its bite, from the very clip it's drawn by: the server bites there. */
public final class WyvernPose extends ModelPoses {
    private static final String BITE = "bite";
    private static final double SCALE = GhidorahEntity.UNIT / ModelPoses.UNIT;
    private static final WyvernPose POSE = new WyvernPose();

    private WyvernPose() {
        super("geo/entity/ghidorah.geo.json");
        JsonObject clips = read("animations/entity/ghidorah.animation.json").getAsJsonObject("animations");
        clip(BITE, clips.getAsJsonObject("animation.ghidorah.bite"), null);
        // (its model's own marker bones: tools/make_wyvern.py)
        points(JsonParser.parseString("{\"upper\": [\"mouth\", 0.0, 81.942, -43.495], \"lower\": [\"jaw_tip\", 0.0, 80.542, -41.895]}").getAsJsonObject());
    }

    /** Midway between the ends of its jaws, {@code seconds} into its bite, standing at {@code at} facing {@code yaw}. */
    public static Vec3 jaws(Vec3 at, float yaw, double seconds) {
        Pose pose = POSE.pose(BITE, seconds);
        return world(at, yaw, pose.at("upper", SCALE).lerp(pose.at("lower", SCALE), 0.5));
    }
}
