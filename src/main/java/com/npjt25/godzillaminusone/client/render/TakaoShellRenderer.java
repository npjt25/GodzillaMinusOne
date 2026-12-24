package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.entity.TakaoShellEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** One of the Takao's 20 cm shells: a dark, pointed body, and a thin tracer burning behind it. */
public class TakaoShellRenderer extends EntityRenderer<TakaoShellEntity> {
    private static final ResourceLocation BODY = new ResourceLocation("textures/block/polished_blackstone.png");
    /** (blocks) Its girth, how long its body is, and its point past that. */
    private static final float R = 0.2F;
    private static final float LONG = 0.95F;
    private static final float POINT = 0.55F;
    private static final float TRACER = 5.5F;

    public TakaoShellRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(TakaoShellEntity shell, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        Vec3 going = shell.velocity();
        if (going.lengthSqr() < 1.0E-6) {
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotation((float) Mth.atan2(going.x, going.z)));
        poseStack.mulPose(Axis.XP.rotation((float) -Mth.atan2(going.y, going.horizontalDistance())));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer body = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
        for (int i = 0; i < 4; i++) {
            float a = i * Mth.HALF_PI;
            float x0 = Mth.cos(a - Mth.PI / 4.0F) * R * 1.414F;
            float y0 = Mth.sin(a - Mth.PI / 4.0F) * R * 1.414F;
            float x1 = Mth.cos(a + Mth.PI / 4.0F) * R * 1.414F;
            float y1 = Mth.sin(a + Mth.PI / 4.0F) * R * 1.414F;
            float nx = Mth.cos(a);
            float ny = Mth.sin(a);
            solid(body, pose, normal, x0, y0, -LONG / 2.0F, 0.0F, 0.0F, nx, ny, packedLight);
            solid(body, pose, normal, x1, y1, -LONG / 2.0F, 0.4F, 0.0F, nx, ny, packedLight);
            solid(body, pose, normal, x1, y1, LONG / 2.0F, 0.4F, 1.0F, nx, ny, packedLight);
            solid(body, pose, normal, x0, y0, LONG / 2.0F, 0.0F, 1.0F, nx, ny, packedLight);
            // its point
            solid(body, pose, normal, x0, y0, LONG / 2.0F, 0.0F, 0.0F, nx, ny, packedLight);
            solid(body, pose, normal, x1, y1, LONG / 2.0F, 0.4F, 0.0F, nx, ny, packedLight);
            solid(body, pose, normal, 0.0F, 0.0F, LONG / 2.0F + POINT, 0.2F, 0.6F, nx, ny, packedLight);
            solid(body, pose, normal, 0.0F, 0.0F, LONG / 2.0F + POINT, 0.2F, 0.6F, nx, ny, packedLight);
        }
        solid(body, pose, normal, -R, -R, -LONG / 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, packedLight);
        solid(body, pose, normal, R, -R, -LONG / 2.0F, 0.4F, 0.0F, 0.0F, 0.0F, packedLight);
        solid(body, pose, normal, R, R, -LONG / 2.0F, 0.4F, 0.4F, 0.0F, 0.0F, packedLight);
        solid(body, pose, normal, -R, R, -LONG / 2.0F, 0.0F, 0.4F, 0.0F, 0.0F, packedLight);
        // (no further back than where it left the barrel)
        float back = Math.min(TRACER, (shell.tickCount + partialTick) * (float) going.length());
        VertexConsumer light = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < 2; i++) {
            float x = i == 0 ? 0.11F : 0.0F;
            float y = i == 0 ? 0.0F : 0.11F;
            float from = -LONG / 2.0F - 0.02F;
            light.vertex(pose, -x, -y, from).color(1.0F, 0.72F, 0.32F, 0.75F).endVertex();
            light.vertex(pose, x, y, from).color(1.0F, 0.72F, 0.32F, 0.75F).endVertex();
            light.vertex(pose, x * 0.2F, y * 0.2F, from - back).color(1.0F, 0.35F, 0.08F, 0.0F).endVertex();
            light.vertex(pose, -x * 0.2F, -y * 0.2F, from - back).color(1.0F, 0.35F, 0.08F, 0.0F).endVertex();
            // (and seen from its other side)
            light.vertex(pose, -x * 0.2F, -y * 0.2F, from - back).color(1.0F, 0.35F, 0.08F, 0.0F).endVertex();
            light.vertex(pose, x * 0.2F, y * 0.2F, from - back).color(1.0F, 0.35F, 0.08F, 0.0F).endVertex();
            light.vertex(pose, x, y, from).color(1.0F, 0.72F, 0.32F, 0.75F).endVertex();
            light.vertex(pose, -x, -y, from).color(1.0F, 0.72F, 0.32F, 0.75F).endVertex();
        }
        poseStack.popPose();
        super.render(shell, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    private static void solid(VertexConsumer buffer, Matrix4f pose, Matrix3f normal, float x, float y, float z, float u, float v, float nx, float ny, int light) {
        buffer.vertex(pose, x, y, z).color(0.55F, 0.55F, 0.58F, 1.0F).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(normal, nx, ny, nx == 0.0F && ny == 0.0F ? -1.0F : 0.0F).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(TakaoShellEntity shell) {
        return BODY;
    }
}
