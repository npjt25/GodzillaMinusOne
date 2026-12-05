package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.render.WingWebs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Ghidorah's and King Ghidorah's wing membranes on their wings as they're drawn, frame after frame (client.render.WingWebs),
 * whatever they're doing and as one animation blends into the next: by GeckoLib's own matrices for the bones, as drawn,
 * how far any membrane was from the points on the wing it's pinned to.
 */
final class WingChecks {
    /** How far (model units) a membrane may be from its points: none at all but for rounding. */
    private static final double TORN = 0.5;

    private WingChecks() {
    }

    @Nullable
    private static GeoModel<?> model(Class<? extends Entity> type) {
        Entity e = find(type);
        if (e == null) {
            return null;
        }
        EntityRenderer<? super Entity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
        return renderer instanceof GeoEntityRenderer<?> geo ? geo.getGeoModel() : null;
    }

    /** For {@code ticks}, its membranes checked on its wings each tick (as last drawn); then that they never tore free. */
    static void hold(String name, Class<? extends Entity> type, int ticks) {
        hold(name, type, ticks, () -> {
        });
    }

    /** As {@link #hold(String, Class, int)}, with {@code eachTick} done each tick too (a camera kept on it). */
    static void hold(String name, Class<? extends Entity> type, int ticks, Runnable eachTick) {
        double[] worst = {0.0};
        int[] seen = {0};
        once(name + ": its wing bones' matrices kept", () -> {
            GeoModel<?> model = model(type);
            if (model != null) {
                WingWebs.track(model);
            }
        });
        waitTicks(3);
        during(name, ticks, () -> {
            eachTick.run();
            GeoModel<?> model = model(type);
            double gap = model == null ? -1.0 : WingWebs.wingGap(model);
            if (gap >= 0.0) {
                worst[0] = Math.max(worst[0], gap);
                seen[0]++;
            }
            return null;
        }, () -> String.format("its membranes at most %.4f model units off the points they're pinned to, over %d ticks", worst[0], seen[0]));
        check(name + ": never torn free of its wings", () -> seen[0] == 0 ? "not drawn"
                : worst[0] <= TORN ? null : String.format("a membrane %.2f model units off its wing", worst[0]));
    }
}
