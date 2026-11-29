package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The naval mine. Caught in Godzilla's jaws (NavalMineEntity#isHeld), it's drawn where his mouth was drawn a moment ago
 * (GodzillaRenderer hands it to him: the head's "Y" locator, as his head moves in his animations), a little smaller
 * there, between his teeth; where the server has it (GodzillaEntity#mouthMineCentre) only until he's been drawn.
 */
public class NavalMineRenderer extends GeoEntityRenderer<NavalMineEntity> {
    /** How big it's drawn in his jaws (its own size: 3 blocks across, as big as his head). */
    private static final float HELD_SCALE = 0.75F;
    /** Its middle, below his mouth's locator: between his jaws, open round it. */
    private static final double HELD_DROP = 0.4;

    public NavalMineRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(GodzillaMinusOne.id("naval_mine")));
        withScale(1.3F); // add-on: minecraft:scale 1.3
        this.shadowRadius = 1.5F;
    }

    @Override
    public void render(NavalMineEntity mine, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        GodzillaEntity holder = mine.isHeld() ? mine.holder() : null;
        if (holder == null) {
            super.render(mine, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }
        Vec3 mouth = holder.drawnMouth();
        Vec3 centre = mouth != null ? mouth.subtract(0.0, HELD_DROP * holder.bodyScale(), 0.0) : holder.mouthMineCentre();
        double x = Mth.lerp(partialTick, mine.xo, mine.getX());
        double y = Mth.lerp(partialTick, mine.yo, mine.getY());
        double z = Mth.lerp(partialTick, mine.zo, mine.getZ());
        double half = mine.getBbHeight() / 2.0;
        poseStack.pushPose();
        poseStack.translate(centre.x - x, centre.y - y, centre.z - z);
        poseStack.scale(HELD_SCALE, HELD_SCALE, HELD_SCALE);
        poseStack.translate(0.0, -half, 0.0);
        super.render(mine, holder.yBodyRot, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    /** It rocks when it's hit, like a boat. */
    @Override
    protected void applyRotations(NavalMineEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick);
        float wobble = entity.getWobble() - partialTick;
        if (wobble > 0.0F) {
            poseStack.translate(0.0F, 1.0F, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(wobble) * wobble * 1.2F));
            poseStack.translate(0.0F, -1.0F, 0.0F);
        }
    }
}
