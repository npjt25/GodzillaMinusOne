package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStatueEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * A posed King Ghidorah statue: his model at his size, in its stance, and his gravity beams out ahead of the heads that
 * fire them (drawn as his own are: EnergyBeams.gold), the way each head faces: in his airborne attack, his
 * right head's (on your left as he faces you); in the grapple, all three heads'; in the grapple without beams, none.
 */
public class KingGhidorahStatueRenderer extends GeoEntityRenderer<KingGhidorahStatueEntity> {
    /** The heads firing in his stance (KingGhidorahStatueEntity.Stance.beamHeads: none in the grapple without beams). */
    private static String[] firing(KingGhidorahStatueEntity entity) {
        return entity.getStance().beamHeads.toArray(new String[0]);
    }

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
        for (String h : firing(entity)) {
            model.getBone("head_" + h).ifPresent(bone -> bone.setTrackingMatrices(true));
            model.getBone("mouth_" + h).ifPresent(bone -> bone.setTrackingMatrices(true));
        }
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    public void renderFinal(PoseStack poseStack, KingGhidorahStatueEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        super.renderFinal(poseStack, entity, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        double reach = entity.getStance().beamReach;
        String[] heads = firing(entity);
        for (int i = 0; i < heads.length; i++) {
            GeoBone head = model.getBone("head_" + heads[i]).orElse(null);
            GeoBone mouth = model.getBone("mouth_" + heads[i]).orElse(null);
            if (head == null || mouth == null) {
                continue;
            }
            Vector3d h = head.getLocalPosition();
            Vector3d m = mouth.getLocalPosition();
            Vec3 from = new Vec3(m.x, m.y, m.z);
            Vec3 dir = from.subtract(h.x, h.y, h.z);
            if (dir.lengthSqr() < 1.0E-6) {
                continue;
            }
            Vec3 to = from.add(dir.normalize().scale(reach));
            // (its lightning struck anew every other tick, as his own beams' is)
            float time = entity.level().getGameTime() % 24000L + partialTick;
            new EnergyBeams(poseStack, bufferSource, entity.getPosition(partialTick)).gold(from, to, KingGhidorahRenderer.GRAVITY_BEAM_WIDTH,
                    time + i * 1.7F, entity.getId() * 31L + entity.level().getGameTime() / 2L + i * 7919L);
        }
    }
}
