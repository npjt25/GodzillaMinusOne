package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where the Odo Island Monster's jaws, his raking arm and his stomping foot are at any moment of a move of his, from the
 * very clips he's drawn by, his neck bent to what he's biting at as it's drawn bent (client.render.OdoIslandMonsterModel):
 * the server bites there. {To his right, up, ahead} of his feet, blocks.
 */
public final class OdoPose extends ModelPoses {
    private static final double SCALE = 2.0 / 16.0 / ModelPoses.UNIT;       // (drawn at twice his model's size)
    /** Down his back and up his neck to his head, and how much of an aim each takes. */
    public static final String[] NECK = {"bone", "bone2", "bone4", "bone10", "bone11", "bone12"};
    public static final double[] SHARE = {0.0, 0.0, 0.2, 0.3, 0.3, 0.2};
    /** How far down, up and to either side he can bend it (degrees). */
    private static final double DOWN = 25.0;
    private static final double UP = 80.0;
    private static final double ASIDE = 45.0;
    private static final OdoPose POSE = new OdoPose();
    /** Where his foot lands in his stomp. */
    public static final Vec3 STOMPING_FOOT = POSE.pose(OdoMove.STOMP.clip, OdoMove.STOMP.shut).at("foot", SCALE).multiply(1.0, 0.0, 1.0);

    private OdoPose() {
        super("geo/entity/odo_island_monster.geo.json");
        JsonObject clips = read("animations/entity/odo_island_monster.animation.json").getAsJsonObject("animations");
        for (OdoMove move : OdoMove.values()) {
            if (move != OdoMove.NONE) {
                clip(move.clip, clips.getAsJsonObject("animation.odo." + move.clip), null, move != OdoMove.STOMP);
            }
        }
        points(JsonParser.parseString("{\"upper\": [\"bone12\", 0.0, 107.4, -19.9], \"lower\": [\"bone5\", 0.0, 107.6, -19.0],"
                + "\"hinge\": [\"bone12\", 0.0, 107.5, -7.0], \"neck\": [\"bone4\", -0.3, 91.2, 3.5],"
                + "\"foot\": [\"bone13\", -17.2, -4.0, -22.0], \"hand\": [\"bone43\", 13.5, 69.0, -27.0]}").getAsJsonObject());
    }

    /** His jaws: midway between their teeth, their hinge, and the bottom of his neck. */
    record Jaws(Vec3 teeth, Vec3 hinge, Vec3 neck) {
        Jaws in(Vec3 at, float yaw) {
            return new Jaws(world(at, yaw, this.teeth), world(at, yaw, this.hinge), world(at, yaw, this.neck));
        }
    }

    /** ...{@code seconds} into {@code move}, his neck bent {@code down} and {@code aside} (to his right; degrees). */
    static Jaws jaws(OdoMove move, double seconds, double down, double aside) {
        Pose pose = POSE.pose(move.clip, seconds);
        double k = move.aims(seconds);
        if (k > 0.0) {
            POSE.bend(pose, down * k, aside * k);
        }
        return new Jaws(pose.at("upper", SCALE).lerp(pose.at("lower", SCALE), 0.5), pose.at("hinge", SCALE), pose.at("neck", SCALE));
    }

    /** The hand he rakes in across with his sweeping bite. */
    static Vec3 hand(double seconds) {
        return POSE.pose(OdoMove.SWEEP.clip, seconds).at("hand", SCALE);
    }

    private void bend(Pose pose, double down, double aside) {
        Quaterniond world = new Quaterniond();
        for (int i = 0; i < NECK.length; i++) {
            double[] rest = rest(NECK[i]);
            double[] turn = pose.turn(NECK[i]);
            Vector3d r = new Vector3d(-Math.toRadians(rest[0] + turn[0]), -Math.toRadians(rest[1] + turn[1]), Math.toRadians(rest[2] + turn[2]));
            if (SHARE[i] > 0.0) {
                bent(world, r, down * SHARE[i], aside * SHARE[i]);
                turn[0] = -Math.toDegrees(r.x) - rest[0];
                turn[1] = -Math.toDegrees(r.y) - rest[1];
                turn[2] = Math.toDegrees(r.z) - rest[2];
            }
            world.mul(new Quaterniond().rotationZYX(r.z, r.y, r.x));
        }
    }

    /**
     * A joint of his neck turned {@code r} (radians, about x, y and z as GeckoLib has them) in a parent turned
     * {@code parent}, bent further down and aside: aside mostly a tilt, his head being down as he bites.
     */
    public static void bent(Quaterniond parent, Vector3d r, double down, double aside) {
        swung(parent, r, down, aside * 0.5, -aside * 0.866);
    }

    /** ...turned further as the world has it: nose down, round to his right, his right side down (degrees). */
    public static void swung(Quaterniond parent, Vector3d r, double down, double right, double roll) {
        Quaterniond by = new Quaterniond().rotateY(-Math.toRadians(right)).rotateX(-Math.toRadians(down)).rotateZ(-Math.toRadians(roll));
        new Quaterniond(parent).conjugate().mul(by).mul(parent).mul(new Quaterniond().rotationZYX(r.z, r.y, r.x)).getEulerAnglesZYX(r);
    }

    /** How his neck's to be bent for {@code move} to shut on {@code target} (right, up, ahead of him): {down, aside, how far off it'll still be}. */
    static double[] aim(OdoMove move, Vec3 target) {
        double down = 0.0;
        double aside = 0.0;
        double step = 4.0;
        for (int i = 0; i < 6; i++) {
            Vec3 at = jaws(move, move.shut, down, aside).teeth();
            Vec3 off = target.subtract(at);
            if (off.lengthSqr() < 0.04) {
                break;
            }
            // (which way each bend takes them, and the two that get them nearest: least squares, held back a little)
            Vec3 d = jaws(move, move.shut, down + step, aside).teeth().subtract(at).scale(1.0 / step);
            Vec3 a = jaws(move, move.shut, down, aside + step).teeth().subtract(at).scale(1.0 / step);
            double dd = d.dot(d) + 1.0E-3;
            double aa = a.dot(a) + 1.0E-3;
            double da = d.dot(a);
            double det = dd * aa - da * da;
            double x = d.dot(off);
            double y = a.dot(off);
            down = Mth.clamp(down + Mth.clamp((x * aa - y * da) / det, -30.0, 30.0), -UP, DOWN);
            aside = Mth.clamp(aside + Mth.clamp((y * dd - x * da) / det, -30.0, 30.0), -ASIDE, ASIDE);
        }
        return new double[] {down, aside, jaws(move, move.shut, down, aside).teeth().distanceTo(target)};
    }

    /** {@code point} of the world as he has it, standing at {@code at} facing {@code yaw}: to his right, up, ahead. */
    static Vec3 local(Vec3 at, float yaw, Vec3 point) {
        Vec3 fore = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 d = point.subtract(at);
        return new Vec3(-fore.z * d.x + fore.x * d.z, d.y, fore.x * d.x + fore.z * d.z);
    }
}
