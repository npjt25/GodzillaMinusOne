package com.npjt25.godzillaminusone.entity;

import org.joml.Quaterniondc;
import org.joml.Vector3d;

/** A joint's turn, told in the angles GeckoLib has them in. */
public final class Turns {
    private Turns() {
    }

    /**
     * {@code q} about z, then y, then x (radians, into {@code out}). Not JOML's own getEulerAnglesZYX: the one the game
     * comes with (1.10.5) has a sign wrong in x, up to half a turn out for a joint turned far about y (a folded wing).
     */
    public static Vector3d zyx(Quaterniondc q, Vector3d out) {
        double x = q.x();
        double y = q.y();
        double z = q.z();
        double w = q.w();
        return out.set(Math.atan2(y * z + w * x, 0.5 - x * x - y * y), Math.asin(Math.max(-1.0, Math.min(1.0, -2.0 * (x * z - w * y)))),
                Math.atan2(x * y + w * z, 0.5 - y * y - z * z));
    }
}
