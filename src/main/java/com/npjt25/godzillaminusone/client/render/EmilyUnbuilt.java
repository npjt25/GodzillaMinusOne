package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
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

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * The game leaves out whatever's in a part of the world it hasn't built the look of yet. The Emily's fast enough to fly
 * into those before they're built, and vanished under her pilot; so when the game's left her out, she's drawn here. So is
 * the Takao, the sea under whose middle may be in no part that's built, and so is
 * Godzilla Minus Zero after the Emily: the part of the sea his feet are in is down out of sight, and may never be built.
 * And so are all the giants: each goes by the one part of the world his feet are in, deep in the sea or behind a hill his
 * head's far above.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, value = Dist.CLIENT)
public final class EmilyUnbuilt {
    /** Frames she was left out of and drawn here (the in-game checks). */
    private static int filled;
    /** ...and the giants. */
    private static int giants;
    /** The giants drawn already this frame. */
    private static final Set<Entity> DRAWN = Collections.newSetFromMap(new IdentityHashMap<>());

    /** (from their renderers) */
    static void drew(Entity giant) {
        DRAWN.add(giant);
    }

    /** Whether {@code giant} was drawn in the last frame (the in-game checks). */
    public static boolean wasDrawn(Entity giant) {
        return DRAWN.contains(giant);
    }

    /** Frames a giant was left out of and drawn here (the in-game checks). */
    public static int giants() {
        return giants;
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        boolean before = event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY;
        if (!before && event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (before) {
            DRAWN.clear();      // (after any shader's shadows, which draw them too)
        }
        if (mc.level == null) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof TakaoEntity ship) {
                // (all of her goes by the one part of the sea her middle's in)
                if (before) {
                    ship.drawn = false;
                } else if (!ship.drawn) {
                    draw(mc, event, ship, new AABB(ship.position(), ship.position()).inflate(106.0, 46.0, 106.0));
                }
            } else if (entity instanceof EmilyEntity plane) {
                if (before) {
                    plane.drawn = false;        // (after any shader's shadows, which draw her too)
                } else if (!plane.drawn) {
                    draw(mc, event, plane);
                }
            } else if (entity instanceof GodzillaMinusZeroEntity zero && (before || zero.inChase())) {
                if (before) {
                    zero.drawn = false;
                } else if (!zero.drawn && !zero.isLyingInWait()) {
                    GodzillaMinusZeroEntity.ChaseView view = zero.chaseView(event.getPartialTick());
                    if (view != null) {
                        draw(mc, event, zero, new AABB(view.origin(), view.origin()).inflate(110.0, 90.0, 110.0));
                    }
                }
            } else if (!before && (entity instanceof GodzillaEntity || entity instanceof GhidorahEntity || entity instanceof KingGhidorahEntity)
                    && !DRAWN.contains(entity) && (entity != event.getCamera().getEntity() || event.getCamera().isDetached())) {
                draw(mc, event, entity, null);
                giants += DRAWN.contains(entity) ? 1 : 0;
            }
        }
    }

    private static void draw(Minecraft mc, RenderLevelStageEvent event, EmilyEntity plane) {
        Vec3 at = plane.getPosition(event.getPartialTick());
        draw(mc, event, plane, new AABB(at, at).inflate(22.0, 14.0, 22.0));
    }

    /** @param all all of it there is to see; null: seen from anywhere, as the game has it (a breath reaches hundreds of blocks) */
    private static void draw(Minecraft mc, RenderLevelStageEvent event, Entity entity, @Nullable AABB all) {
        float partialTick = event.getPartialTick();
        Vec3 eye = event.getCamera().getPosition();
        Vec3 at = entity.getPosition(partialTick);
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        if (all == null ? !dispatcher.shouldRender(entity, event.getFrustum(), eye.x, eye.y, eye.z)
                : !entity.shouldRender(eye.x, eye.y, eye.z) || !event.getFrustum().isVisible(all)) {
            return;
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        dispatcher.render(entity, at.x - eye.x, at.y - eye.y, at.z - eye.z, Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()), partialTick,
                event.getPoseStack(), buffers, dispatcher.getPackedLightCoords(entity, partialTick));
        buffers.endBatch();
        filled++;
    }

    public static int filled() {
        return filled;
    }

    private EmilyUnbuilt() {
    }
}
