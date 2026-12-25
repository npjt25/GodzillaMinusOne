package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.storm.StormPlan;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What King Ghidorah's storm does to the sky and the light where whoever's looking is, by how far off the middle of it is along the ground: all of
 * it within stormFullIntensityRadius (200 blocks), 85, 50 and 20 hundredths of it a quarter, half and three quarters of the way out to
 * stormAtmosphereRadius (600), and nothing past that; as much of that as there is of the storm (it comes and goes with it: 15 seconds each
 * way), and wherever it goes. It's this client's own: the world's time and weather are left alone. The game's own sky and air go by it
 * (StormClient.air), and a shader pack that knows of it has it from {@link ShaderStorm}.
 */
public final class StormAtmosphere {
    private static final double[] SHARE = {1.0, 0.85, 0.50, 0.20, 0.0};
    private static final double[] SLOPE = {0.0, -1.0, -1.3, -1.0, 0.0};
    /** How much of it's come over whoever's looking, at the most, in a tick: however fast they, or it, are going. */
    private static final float COMES_OVER = 1.0F / 60.0F;

    private static float now;
    private static float before;
    private static StormClient.Seen nearest;

    /** How much of it there is {@code far} blocks from its middle (0 to 1). */
    public static double share(double far, double full, double none) {
        if (far <= full) {
            return 1.0;
        }
        double t = (far - full) / Math.max(1.0, none - full);
        if (t >= 1.0) {
            return 0.0;
        }
        int i = Math.min(3, (int) (t * 4.0));
        double s = t * 4.0 - i;
        double s2 = s * s;
        double s3 = s2 * s;
        return SHARE[i] * (2.0 * s3 - 3.0 * s2 + 1.0) + SLOPE[i] * 0.25 * (s3 - 2.0 * s2 + s)
                + SHARE[i + 1] * (3.0 * s2 - 2.0 * s3) + SLOPE[i + 1] * 0.25 * (s3 - s2);
    }

    static void tick(Vec3 eye, double time, boolean gone) {
        double most = 0.0;
        nearest = null;
        for (StormClient.Seen s : StormClient.storms()) {
            double here = s.storm.opacity(time) * share(Math.hypot(eye.x - s.x(1.0F), eye.z - s.z(1.0F)),
                    ClientConfig.ATMOSPHERE_FULL_RADIUS.get(), ClientConfig.ATMOSPHERE_RADIUS.get());
            if (nearest == null || here > most) {
                most = here;
                nearest = s;
            }
        }
        before = now;
        now = Mth.clamp((float) most, now - COMES_OVER, now + COMES_OVER);
        if (gone) {
            before = now = (float) most;
        }
    }

    static void clear() {
        now = before = 0.0F;
        nearest = null;
    }

    /** How much of it there is where whoever's looking is (0 to 1), eased. */
    public static float intensity(float partialTick) {
        return Mth.lerp(partialTick, before, now);
    }

    /** Its last bolt's light there (0 to 1). */
    public static float lightning(float partialTick) {
        return StormClient.flashed(partialTick) * (float) StormPlan.smooth(intensity(partialTick) * 1.6F);
    }

    /** The storm that's most over whoever's looking, or null. */
    static StormClient.Seen storm() {
        return Minecraft.getInstance().level == null ? null : nearest;
    }

    private StormAtmosphere() {
    }
}
