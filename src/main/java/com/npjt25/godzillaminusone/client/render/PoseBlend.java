package com.npjt25.godzillaminusone.client.render;

import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * One move going over into the next as they're drawn: the new clip begins at once (so what the server times by it, the
 * jaws closing or the foot coming down, still comes when it should), and the pose last drawn goes over into it.
 */
public final class PoseBlend<T> {
    private static final class Drawn {
        int key;
        float from = Float.NaN;
        float over;
        Map<String, float[]> last = new HashMap<>();
        Map<String, float[]> start = Map.of();
    }

    private final Map<T, Drawn> drawn = new WeakHashMap<>();

    /** {@code bones} as the clip has them now, at {@code time} (ticks), blended from what was drawn when {@code key} last changed, over {@code over} ticks. */
    public void apply(T who, Collection<? extends CoreGeoBone> bones, int key, float over, float time) {
        Drawn d = this.drawn.get(who);
        if (d == null) {
            this.drawn.put(who, d = new Drawn());
            d.key = key;
        }
        if (key != d.key) {
            d.key = key;
            d.from = time;
            d.over = over;
            Map<String, float[]> start = new HashMap<>();
            d.last.forEach((name, pose) -> start.put(name, pose.clone()));
            d.start = start;
        }
        float k = Float.isNaN(d.from) || d.over <= 0.0F ? 1.0F : Mth.clamp((time - d.from) / d.over, 0.0F, 1.0F);
        k = k * k * (3.0F - 2.0F * k);
        for (CoreGeoBone bone : bones) {
            if (k < 1.0F) {
                float[] a = d.start.get(bone.getName());
                if (a != null) {
                    turn(bone, new Quaternionf().rotationZYX(a[2], a[1], a[0]), 1.0F - k);
                    bone.setPosX(Mth.lerp(k, a[3], bone.getPosX()));
                    bone.setPosY(Mth.lerp(k, a[4], bone.getPosY()));
                    bone.setPosZ(Mth.lerp(k, a[5], bone.getPosZ()));
                    bone.setScaleX(Mth.lerp(k, a[6], bone.getScaleX()));
                    bone.setScaleY(Mth.lerp(k, a[7], bone.getScaleY()));
                    bone.setScaleZ(Mth.lerp(k, a[8], bone.getScaleZ()));
                    bone.resetStateChanges();       // (not GeckoLib's doing: next frame it puts back what no clip moves)
                }
            }
            float[] p = d.last.computeIfAbsent(bone.getName(), n -> new float[9]);
            p[0] = bone.getRotX();
            p[1] = bone.getRotY();
            p[2] = bone.getRotZ();
            p[3] = bone.getPosX();
            p[4] = bone.getPosY();
            p[5] = bone.getPosZ();
            p[6] = bone.getScaleX();
            p[7] = bone.getScaleY();
            p[8] = bone.getScaleZ();
        }
    }

    /** {@code bone} of {@code model}'s turned further than its clips have it (degrees; +x nose down or a limb back, +y to its right). */
    static void add(software.bernie.geckolib.model.GeoModel<?> model, String bone, double x, double y, double z) {
        if (x == 0.0 && y == 0.0 && z == 0.0) {
            return;
        }
        model.getBone(bone).ifPresent(b -> {
            b.setRotX(b.getRotX() - (float) Math.toRadians(x));
            b.setRotY(b.getRotY() - (float) Math.toRadians(y));
            b.setRotZ(b.getRotZ() + (float) Math.toRadians(z));
            b.resetStateChanges();
        });
    }

    /** {@code bone} turned {@code k} of the way to {@code to}, the short way round. */
    static void turn(CoreGeoBone bone, Quaternionf to, float k) {
        Vector3f r = new Quaternionf().rotationZYX(bone.getRotZ(), bone.getRotY(), bone.getRotX()).slerp(to, k).getEulerAnglesZYX(new Vector3f());
        bone.setRotX(r.x);
        bone.setRotY(r.y);
        bone.setRotZ(r.z);
    }
}
