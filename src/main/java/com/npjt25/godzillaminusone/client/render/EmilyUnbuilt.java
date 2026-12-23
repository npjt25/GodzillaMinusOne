package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The game leaves out whatever's in a part of the world it hasn't built the look of yet. The Emily's fast enough to fly
 * into those before they're built, and vanished under her pilot; so when the game's left her out, she's drawn here.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, value = Dist.CLIENT)
public final class EmilyUnbuilt {
    /** Frames she was left out of and drawn here (the in-game checks). */
    private static int filled;

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        boolean before = event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY;
        if (!before && event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof EmilyEntity plane) {
                if (before) {
                    plane.drawn = false;        // (after any shader's shadows, which draw her too)
                } else if (!plane.drawn) {
                    draw(mc, event, plane);
                }
            }
        }
    }

    private static void draw(Minecraft mc, RenderLevelStageEvent event, EmilyEntity plane) {
        float partialTick = event.getPartialTick();
        Vec3 eye = event.getCamera().getPosition();
        Vec3 at = plane.getPosition(partialTick);
        AABB all = new AABB(at, at).inflate(22.0, 14.0, 22.0);
        if (!plane.shouldRender(eye.x, eye.y, eye.z) || !event.getFrustum().isVisible(all)) {
            return;
        }
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        dispatcher.render(plane, at.x - eye.x, at.y - eye.y, at.z - eye.z, Mth.rotLerp(partialTick, plane.yRotO, plane.getYRot()), partialTick,
                event.getPoseStack(), buffers, dispatcher.getPackedLightCoords(plane, partialTick));
        buffers.endBatch();
        filled++;
    }

    public static int filled() {
        return filled;
    }

    private EmilyUnbuilt() {
    }
}
