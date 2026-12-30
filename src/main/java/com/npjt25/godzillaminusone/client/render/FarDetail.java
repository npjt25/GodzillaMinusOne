package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.npjt25.godzillaminusone.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoCube;

/**
 * The pieces of a monster's model too small to see from where you are, left out (leastDetailPixels): King Ghidorah has
 * nearly 3,000, two thirds of them scales and small spikes.
 */
final class FarDetail {
    /** The nearest of him can be this much nearer than his middle (blocks). */
    private static final double REACH = 60.0;
    /** Model pixels a side. */
    private double least;

    /** As he's about to be drawn, {@code pose} scaled for him; {@code again}: a layer over him (his glow, his eyes: all of it). */
    void measure(PoseStack pose, boolean again) {
        double pixels = ClientConfig.LEAST_DETAIL.get();
        if (again || pixels <= 0.0) {
            this.least = 0.0;
            return;
        }
        Matrix4f m = pose.last().pose();
        double scale = Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
        double away = Math.sqrt(m.m30() * m.m30() + m.m31() * m.m31() + m.m32() * m.m32()) - REACH;
        // (how many of the screen's pixels a block comes to a block away)
        double view = RenderSystem.getProjectionMatrix().m11() * Minecraft.getInstance().getWindow().getHeight() / 2.0;
        this.least = away <= 0.0 || scale <= 0.0 || view <= 0.0 ? 0.0 : 16.0 * pixels * away / (view * scale);
    }

    boolean drops(GeoCube cube) {
        if (this.least <= 0.0) {
            return false;
        }
        Vec3 size = cube.size();
        return Math.max(size.x, Math.max(size.y, size.z)) < this.least;
    }
}
