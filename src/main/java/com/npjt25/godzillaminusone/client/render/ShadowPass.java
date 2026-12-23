package com.npjt25.godzillaminusone.client.render;

import net.minecraft.client.Camera;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * With a shader pack, the see-through parts of the world are drawn once more each frame as the sun sees them, for the
 * shadows, and Forge's AFTER_TRANSLUCENT_BLOCKS goes out then too. What's drawn at it then turned up a second time, seen
 * from the sun, in the sky.
 */
public final class ShadowPass {
    /** Whether {@code event} is of that: what's drawn isn't turned as the camera is, about where the camera is. */
    public static boolean is(RenderLevelStageEvent event) {
        Camera camera = event.getCamera();
        Matrix4f pose = event.getPoseStack().last().pose();
        Vector3f ahead = pose.transformDirection(new Vector3f(camera.getLookVector()));
        Vector3f up = pose.transformDirection(new Vector3f(camera.getUpVector()));
        Vector3f eye = pose.transformPosition(new Vector3f());
        // (a mod's roll of the camera is no matter: only which way is ahead)
        return ahead.z > -0.95F || Math.abs(up.z) > 0.3F || eye.length() > 4.0F;
    }

    private ShadowPass() {
    }
}
