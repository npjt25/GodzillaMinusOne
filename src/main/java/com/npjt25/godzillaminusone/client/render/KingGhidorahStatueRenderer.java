package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStatueEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * A posed King Ghidorah statue: his model at his size, in its stance; in his airborne attack, his right head (on your
 * left as he faces you) firing a gravity beam out ahead of it (drawn as his own are: KingGhidorahRenderer.drawBeam).
 */
public class KingGhidorahStatueRenderer extends GeoEntityRenderer<KingGhidorahStatueEntity> {
    /** How far the airborne attack's beam reaches (blocks). */
    private static final double BEAM_REACH = 110.0;
    private static final String BEAM_HEAD = "head_r";
    private static final String BEAM_MOUTH = "mouth_r";

    public KingGhidorahStatueRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(GodzillaMinusOne.id("king_ghidorah")));
        withScale(KingGhidorahEntity.RENDER_SCALE);
        this.shadowRadius = 10.0F;
    }

    @Override
    protected void applyRotations(KingGhidorahStatueEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(entity, poseStack, ageInTicks, entity.getYRot(), partialTick);
    }

    @Override
    public void preRender(PoseStack poseStack, KingGhidorahStatueEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        if (entity.getStance() == KingGhidorahStatueEntity.Stance.AIR_ATTACK) {
            model.getBone(BEAM_HEAD).ifPresent(bone -> bone.setTrackingMatrices(true));
            model.getBone(BEAM_MOUTH).ifPresent(bone -> bone.setTrackingMatrices(true));
        }
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderFinal(PoseStack poseStack, KingGhidorahStatueEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        super.renderFinal(poseStack, entity, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        if (entity.getStance() != KingGhidorahStatueEntity.Stance.AIR_ATTACK) {
            return;
        }
        GeoBone head = model.getBone(BEAM_HEAD).orElse(null);
        GeoBone mouth = model.getBone(BEAM_MOUTH).orElse(null);
        if (head == null || mouth == null) {
            return;
        }
        Vector3d h = head.getLocalPosition();
        Vector3d m = mouth.getLocalPosition();
        Vec3 from = new Vec3(m.x, m.y, m.z);
        Vec3 dir = from.subtract(h.x, h.y, h.z);
        if (dir.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 to = from.add(dir.normalize().scale(BEAM_REACH));
        float flicker = 0.88F + 0.12F * Mth.sin((entity.tickCount + partialTick) * 2.3F);
        // (struck anew every other tick, as his own beams flicker)
        RandomSource random = RandomSource.create(entity.getId() * 31L + entity.tickCount / 2);
        KingGhidorahRenderer.drawBeam(poseStack, bufferSource, from, to, flicker, random);
        for (int k = 0; k < 3; k++) {
            KingGhidorahRenderer.drawBolt(poseStack, bufferSource, from, to, random, 0.5F);
        }
        KingGhidorahRenderer.drawFlare(poseStack, bufferSource, from, 6.0F * flicker);
    }
}
