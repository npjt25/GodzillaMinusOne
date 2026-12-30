package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where G-Ghidorah's jaws, tails and necks are in his bites, his tail whip and his breath, from the very clips he's drawn by
 * (tools/make_g_ghidorah.py writes them out: strikes): the server strikes there. {To his right, up, ahead} of his feet, blocks.
 */
public final class GGhidorahStrikes {
    private static final JsonObject DATA = ModelPoses.read("g_ghidorah/strikes.json");
    private static final Vec3[][][] TAILS = points3(DATA.getAsJsonArray("tails"));
    /** His necks' ends as he fires, every quarter of a second: steady, and unsteady. */
    private static final Vec3[][][][] NECKS = {points3(DATA.getAsJsonArray("fire_necks").get(0).getAsJsonArray()),
            points3(DATA.getAsJsonArray("fire_necks").get(1).getAsJsonArray())};
    private static final Vec3[][][] JAWS = new Vec3[2][3][];
    /** The ticks of his whip his tails are sweeping round. */
    static final int WHIP_FROM = DATA.get("tails_from").getAsInt();
    static final int WHIP_TO = WHIP_FROM + TAILS.length - 1;
    /** How far round a tail's middle it strikes, near his body and at its end (blocks). */
    private static final double TAIL_THICK = 4.0;
    private static final double TAIL_THIN = 2.5;

    static {
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            JAWS[0][head.ordinal()] = points(DATA.getAsJsonObject("jaws").getAsJsonArray("bite_" + head.bone));
            JAWS[1][head.ordinal()] = points(DATA.getAsJsonObject("jaws").getAsJsonArray("bite_low_" + head.bone));
        }
    }

    private static Vec3[] points(JsonArray a) {
        Vec3[] out = new Vec3[a.size()];
        for (int i = 0; i < out.length; i++) {
            double[] v = ModelPoses.numbers(a.get(i).getAsJsonArray());
            out[i] = new Vec3(v[0], v[1], v[2]).scale(KingGhidorahEntity.UNIT);
        }
        return out;
    }

    private static Vec3[][][] points3(JsonArray a) {
        Vec3[][][] out = new Vec3[a.size()][][];
        int i = 0;
        for (JsonElement moment : a) {
            JsonArray m = moment.getAsJsonArray();
            // (a tail's joints, or the one end of a neck)
            boolean one = m.get(0).getAsJsonArray().get(0).isJsonPrimitive();
            out[i] = new Vec3[one ? 1 : m.size()][];
            for (int j = 0; j < out[i].length; j++) {
                out[i][j] = points(one ? m : m.get(j).getAsJsonArray());
            }
            i++;
        }
        return out;
    }

    /** Midway between a head's jaws, a tick before they snap shut in its bite (or its bite at the ground), as they do, and a tick after. */
    public static Vec3[] jaws(KingGhidorahEntity.Head head, boolean low) {
        return JAWS[low ? 1 : 0][head.ordinal()];
    }

    /** Whether either tail is on {@code box} (in the world), {@code tick} into his whip, him at {@code pos} facing {@code yaw}. */
    static boolean tailOn(AABB box, Vec3 pos, float yaw, double tick) {
        double at = Mth.clamp(tick - WHIP_FROM, 0.0, TAILS.length - 1.0);
        int i = Math.min((int) at, TAILS.length - 2);
        for (int side = 0; side < 2; side++) {
            Vec3[] a = TAILS[i][side];
            Vec3[] b = TAILS[i + 1][side];
            Vec3 last = null;
            for (int j = 0; j < a.length; j++) {
                Vec3 joint = KingGhidorahEntity.locate(pos, yaw, a[j].lerp(b[j], at - i));
                if (last != null && meets(box, last, joint, Mth.lerp(j / (a.length - 1.0), TAIL_THICK, TAIL_THIN))) {
                    return true;
                }
                last = joint;
            }
        }
        return false;
    }

    /** Whether anything within {@code radius} of the line from {@code a} to {@code b} is in {@code box}. */
    static boolean meets(AABB box, Vec3 a, Vec3 b, double radius) {
        AABB round = box.inflate(radius);
        return round.contains(a) || round.clip(a, b).isPresent();
    }

    /** Where a head's neck ends, {@code seconds} into his breath's clip. */
    static Vec3 neck(KingGhidorahEntity.Head head, double seconds, boolean unstable) {
        Vec3[][][] necks = NECKS[unstable ? 1 : 0];
        double at = Mth.clamp(seconds * 4.0, 0.0, necks.length - 1.0);
        int i = Math.min((int) at, necks.length - 2);
        return necks[i][0][head.ordinal()].lerp(necks[i + 1][0][head.ordinal()], at - i);
    }

    private GGhidorahStrikes() {
    }
}
