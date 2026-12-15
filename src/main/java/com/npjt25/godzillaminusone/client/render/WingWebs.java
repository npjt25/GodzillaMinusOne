package com.npjt25.godzillaminusone.client.render;

import org.joml.Matrix3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The wing membranes of Ghidorah and King Ghidorah, stretched over the wing as it's drawn, each frame
 * (tools/make_ghidorah.py's solve_webs, done here on the wing as it is): each panel of membrane spans its pivot and two
 * points on the bones it hangs between, empty bones of their own there (wing_tipN at the end of each finger,
 * wing_elbow, wing_flank on the chest), however the animation has the wing, and however a blend from one animation into
 * the next has it. Its two bones are turned and scaled so: wing_webN turned and stretched along its own two axes in
 * the wing's plane, holding wing_webN_skin, turned in that plane.
 *
 * <p>(The animations carry the membranes' poses too, each worked out for a tenth of a second; but taken between those,
 * and above all blended from one animation into another, they tear free of the wing and flip over. These don't.)
 */
public final class WingWebs {
    /** Each panel: its number, and the two bones it's pinned to besides its pivot (each side's: _r, _l). */
    private static final String[][] PANELS = {
            {"1", "wing_tip1", "wing_tip2"},
            {"2", "wing_tip2", "wing_tip3"},
            {"3", "wing_tip3", "wing_elbow"},
            {"4", "wing_elbow", "wing_flank"},
            {"5", "wing_tip3", "wing_flank"}};
    private static final String[] SIDES = {"r", "l"};
    /** A bone's matrix as it is before it's first drawn with its matrices kept. */
    private static final Matrix4f UNDRAWN = new Matrix4f();

    private WingWebs() {
    }

    /** Stretch every membrane of the model between its points, the wing as it's posed now. */
    public static void solve(GeoModel<?> model) {
        solve(model, "");
    }

    /**
     * The same, for the wings whose bones' names all start with {@code prefix} (the wyvern's in the model of its
     * turning into King Ghidorah: "w_").
     */
    public static void solve(GeoModel<?> model, String prefix) {
        Map<GeoBone, Matrix4d> mats = new IdentityHashMap<>();
        for (String side : SIDES) {
            for (String[] panel : PANELS) {
                GeoBone outer = model.getBone(prefix + "wing_web" + panel[0] + "_" + side).orElse(null);
                GeoBone skin = model.getBone(prefix + "wing_web" + panel[0] + "_skin_" + side).orElse(null);
                GeoBone a = model.getBone(prefix + panel[1] + "_" + side).orElse(null);
                GeoBone b = model.getBone(prefix + panel[2] + "_" + side).orElse(null);
                if (outer != null && skin != null && a != null && b != null) {
                    stretch(outer, skin, a, b, mats);
                }
            }
        }
    }

    /** Its bones' matrices kept as each frame draws them (GeckoLib's own), for wingGap. */
    public static void track(GeoModel<?> model) {
        for (String side : SIDES) {
            for (String[] panel : PANELS) {
                for (String name : new String[]{"wing_web" + panel[0] + "_skin_" + side, panel[1] + "_" + side, panel[2] + "_" + side}) {
                    model.getBone(name).ifPresent(bone -> bone.setTrackingMatrices(true));
                }
            }
        }
    }

    /**
     * For the in-game checks: how far (model units) any membrane, as last drawn, was from the points it's pinned to
     * (each point where its own bone had it, against where the membrane had it), by GeckoLib's own matrices
     * (track first). 0: none torn free; -1: not drawn since its matrices were kept (they're still as they start out).
     */
    public static double wingGap(GeoModel<?> model) {
        double worst = -1.0;
        for (String side : SIDES) {
            for (String[] panel : PANELS) {
                GeoBone skin = model.getBone("wing_web" + panel[0] + "_skin_" + side).orElse(null);
                if (skin == null) {
                    continue;
                }
                for (int k = 1; k <= 2; k++) {
                    GeoBone point = model.getBone(panel[k] + "_" + side).orElse(null);
                    if (point == null || UNDRAWN.equals(point.getModelSpaceMatrix()) || UNDRAWN.equals(skin.getModelSpaceMatrix())) {
                        continue;
                    }
                    Vector4f where = drawn(point, point);
                    Vector4f membrane = drawn(skin, point);
                    worst = Math.max(worst, 16.0 * Math.sqrt(Math.pow(where.x - membrane.x, 2) + Math.pow(where.y - membrane.y, 2)
                            + Math.pow(where.z - membrane.z, 2)));
                }
            }
        }
        return worst;
    }

    /**
     * For the in-game checks: how level its wings lay as last drawn (track first), both wings': each one's membrane
     * (the plane through the end of its first finger, the end of its third, and where it meets its flank), how near
     * straight up the way it faces is, in the model's frame (its yaw taken off): 1, lying flat, the wing spread level;
     * 0, on edge, the wing held straight up or straight down. -1: not drawn since its matrices were kept.
     */
    public static double wingLevel(GeoModel<?> model) {
        double sum = 0.0;
        int n = 0;
        for (String side : SIDES) {
            GeoBone flank = model.getBone("wing_flank_" + side).orElse(null);
            GeoBone first = model.getBone("wing_tip1_" + side).orElse(null);
            GeoBone third = model.getBone("wing_tip3_" + side).orElse(null);
            if (flank == null || first == null || third == null || UNDRAWN.equals(flank.getModelSpaceMatrix())
                    || UNDRAWN.equals(first.getModelSpaceMatrix()) || UNDRAWN.equals(third.getModelSpaceMatrix())) {
                return -1.0;
            }
            Vector4f f = drawn(flank, flank);
            Vector4f a = drawn(first, first);
            Vector4f c = drawn(third, third);
            Vector3d normal = new Vector3d(a.x - f.x, a.y - f.y, a.z - f.z).cross(c.x - f.x, c.y - f.y, c.z - f.z);
            double length = normal.length();
            if (length < 1.0E-9) {
                return -1.0;
            }
            sum += Math.abs(normal.y) / length;
            n++;
        }
        return n == 0 ? -1.0 : sum / n;
    }

    /** Where the point at {@code at}'s pivot (as the model lies) was drawn on {@code bone} (its matrix: at its own pivot). */
    private static Vector4f drawn(GeoBone bone, GeoBone at) {
        Matrix4f matrix = bone.getModelSpaceMatrix();
        return matrix.transform(new Vector4f((at.getPivotX() - bone.getPivotX()) / 16.0F, (at.getPivotY() - bone.getPivotY()) / 16.0F,
                (at.getPivotZ() - bone.getPivotZ()) / 16.0F, 1.0F));
    }

    /**
     * One panel: the map that takes it from where it lies (the wing spread, in its plane, z constant) to where its
     * points are now, in its parent bone's frame, taken apart into a turn in its plane (its skin bone's), a stretch
     * along its two axes, and a turn (its outer bone's, with the stretch).
     */
    private static void stretch(GeoBone outer, GeoBone skin, GeoBone boneA, GeoBone boneB, Map<GeoBone, Matrix4d> mats) {
        GeoBone parent = outer.getParent();
        Matrix4d frame = parent == null ? new Matrix4d() : model(parent, mats);
        Vector3d pivot = pivot(outer);
        Vector3d anchorA = pivot(boneA);
        Vector3d anchorB = pivot(boneB);
        Vector3d at = frame.transformPosition(new Vector3d(pivot));
        Vector3d toA = model(boneA, mats).transformPosition(new Vector3d(anchorA)).sub(at);
        Vector3d toB = model(boneB, mats).transformPosition(new Vector3d(anchorB)).sub(at);
        Matrix3d back = new Matrix3d();
        frame.get3x3(back);
        if (Math.abs(back.determinant()) < 1.0e-12) {
            return;
        }
        back.invert();
        back.transform(toA);
        back.transform(toB);
        // where its two points lay (in its plane, from its pivot), and so where its own two axes go
        double ax = anchorA.x - pivot.x;
        double ay = anchorA.y - pivot.y;
        double bx = anchorB.x - pivot.x;
        double by = anchorB.y - pivot.y;
        double det = ax * by - bx * ay;
        if (Math.abs(det) < 1.0e-6) {
            return;
        }
        Vector3d lx = new Vector3d(toA).mul(by / det).add(new Vector3d(toB).mul(-ay / det));
        Vector3d ly = new Vector3d(toA).mul(-bx / det).add(new Vector3d(toB).mul(ax / det));
        Vector3d n = new Vector3d(lx).cross(ly);
        if (n.length() < 1.0e-9 || lx.length() < 1.0e-9) {
            return;
        }
        n.normalize();
        Vector3d u = new Vector3d(lx).normalize();
        Vector3d v = new Vector3d(n).cross(u);
        // in its new plane (u, v): a turn, a stretch along two axes, a turn (two by two)
        double m00 = u.dot(lx);
        double m01 = u.dot(ly);
        double m10 = v.dot(lx);
        double m11 = v.dot(ly);
        double e = (m00 + m11) / 2.0;
        double f = (m00 - m11) / 2.0;
        double g = (m10 + m01) / 2.0;
        double h = (m10 - m01) / 2.0;
        double q = Math.sqrt(e * e + h * h);
        double r = Math.sqrt(f * f + g * g);
        double a1 = Math.atan2(g, f);
        double a2 = Math.atan2(h, e);
        double theta = (a2 - a1) / 2.0;
        double phi = (a2 + a1) / 2.0;
        double cos = Math.cos(phi);
        double sin = Math.sin(phi);
        Vector3d c0 = new Vector3d(u).mul(cos).add(new Vector3d(v).mul(sin));
        Vector3d c1 = new Vector3d(u).mul(-sin).add(new Vector3d(v).mul(cos));
        // its outer bone's turn, as GeckoLib turns a bone (about z, then y, then x)
        double rotY = Math.asin(Math.max(-1.0, Math.min(1.0, -c0.z)));
        double rotX;
        double rotZ;
        if (Math.abs(c0.z) < 0.99999) {
            rotX = Math.atan2(c1.z, n.z);
            rotZ = Math.atan2(c0.y, c0.x);
        } else {
            rotX = 0.0;
            rotZ = Math.atan2(-c1.x, c1.y);
        }
        outer.setRotX((float) rotX);
        outer.setRotY((float) rotY);
        outer.setRotZ((float) rotZ);
        outer.setScaleX((float) (q + r));
        outer.setScaleY((float) (q - r));
        outer.setScaleZ(1.0F);
        skin.setRotX(0.0F);
        skin.setRotY(0.0F);
        skin.setRotZ((float) theta);
    }

    private static Vector3d pivot(GeoBone bone) {
        return new Vector3d(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ());
    }

    /** A bone's matrix in the model (model units), as GeckoLib's RenderUtils.prepMatrixForBone sets it up, down from the root. */
    private static Matrix4d model(GeoBone bone, Map<GeoBone, Matrix4d> mats) {
        Matrix4d m = mats.get(bone);
        if (m != null) {
            return m;
        }
        GeoBone parent = bone.getParent();
        m = parent == null ? new Matrix4d() : new Matrix4d(model(parent, mats));
        m.translate(-bone.getPosX(), bone.getPosY(), bone.getPosZ())
                .translate(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())
                .rotateZ(bone.getRotZ())
                .rotateY(bone.getRotY())
                .rotateX(bone.getRotX())
                .scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ())
                .translate(-bone.getPivotX(), -bone.getPivotY(), -bone.getPivotZ());
        mats.put(bone, m);
        return m;
    }
}
