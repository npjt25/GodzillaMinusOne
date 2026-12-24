package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonObject;
import net.minecraft.util.Mth;

/**
 * How Godzilla Minus Zero holds himself, chasing the Emily, at any moment of it: worked out from the very clips he's
 * animated by (animation.gojira.emily_*) and his model's own joints, with nothing of GeckoLib's or the client's in it. The
 * server finds his jaws by it (so what he bites is what's drawn between them), and each client draws him by it
 * (client.render.GodzillaMinusZeroModel), so both have the same pose from the same clock.
 */
public final class EmilyChasePose extends ModelPoses {
    private static final String PREFIX = "animation.gojira.emily_";
    /** How long one clip's blended into the next (ticks) where they aren't one movement: a bite begun early. */
    public static final double BLEND = 6.0;

    private static volatile EmilyChasePose loaded;

    public static EmilyChasePose get() {
        EmilyChasePose pose = loaded;
        if (pose == null) {
            synchronized (EmilyChasePose.class) {
                if (loaded == null) {
                    loaded = new EmilyChasePose();
                }
                pose = loaded;
            }
        }
        return pose;
    }

    private EmilyChasePose() {
        super("geo/entity/godzilla_minus_zero.geo.json");
        JsonObject motion = read("emily_chase/motion.json");
        JsonObject rises = motion.getAsJsonObject("rise");
        JsonObject animations = read("animations/entity/godzilla_minus_zero.animation.json").getAsJsonObject("animations");
        for (String name : rises.keySet()) {
            clip(name, animations.getAsJsonObject(PREFIX + name), numbers(rises.getAsJsonArray(name)));
        }
        points(motion.getAsJsonObject("points"));
    }

    /** How long {@code state}'s clip is, seconds; 0: it has none. */
    public double length(EmilyChaseState state) {
        return state.clip() == null ? 0.0 : length(state.clip());
    }

    /**
     * How far into {@code state}'s clip (seconds) {@code in} ticks of it are, {@code ticks} being how long it's to last:
     * the clip stretched to that (but those that go round: at their own pace).
     */
    public double clip(EmilyChaseState state, double in, int ticks) {
        if (state.loops()) {
            return in / 20.0;
        }
        return length(state) * Mth.clamp(in / Math.max(1, ticks), 0.0, 1.0);
    }

    /**
     * What he was at before what he's at now, and how far into it he'd got as he went over to the other: his clips follow
     * straight on from each other ({@code cut} false), but not where one was broken off part way ({@code cut}), where he's
     * brought out of the one into the next over {@link #BLEND} ticks, the one still running on meanwhile.
     */
    public record Before(EmilyChaseState state, double in, int ticks, boolean cut) {
        /** Leaving {@code state} for {@code to}, {@code in} of its {@code ticks} ticks in. */
        public static Before leaving(EmilyChaseState state, double in, int ticks, EmilyChaseState to) {
            boolean on = in >= ticks && !state.loops() && to != EmilyChaseState.AFTER_HER && EmilyChasePlan.next(state) == to;
            return new Before(state, in, ticks, !on);
        }
    }

    /**
     * How he is {@code in} ticks into {@code state}, which is to last {@code ticks}. (A little before it's begun, {@code
     * in} below 0, he's still finishing the one before.) The same sum on the server, for his jaws, and on every client, to
     * draw him.
     */
    public Pose posed(EmilyChaseState state, double in, int ticks, Before before) {
        boolean from = before != null && before.state.engaged();
        if (from && in < 0.0) {
            return pose(before.state, clip(before.state, before.in + in, before.ticks));
        }
        Pose pose = pose(state, clip(state, Math.max(0.0, in), ticks));
        // (up again from under the water and on after her, or going under from the top of it: that takes him longer)
        double blend = state == EmilyChaseState.AFTER_HER || state == EmilyChaseState.SUBMERGE ? BLEND * 5.0 : BLEND;
        if (from && before.cut && in < blend) {
            double k = in / blend;
            return pose(before.state, clip(before.state, before.in + in, before.ticks)).blended(pose, k * k * (3.0 - 2.0 * k));
        }
        return pose;
    }

    /** How he is {@code seconds} into {@code state}'s clip (round again, if it goes round). */
    public Pose pose(EmilyChaseState state, double seconds) {
        return pose(state.clip(), seconds);
    }
}
