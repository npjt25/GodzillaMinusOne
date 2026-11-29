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
 * The naval mine (its model's origin is its middle: afloat, half of it is under water). Caught in Godzilla's jaws
 * (NavalMineEntity#isHeld), it's drawn between them, by where his mouth was drawn a moment ago (GodzillaRenderer hands
 * it to him: the head's "Y" locator, as his head moves in his animations: GodzillaEntity#heldMineDrawnCentre), smaller
 * there, so that it fits between his teeth and clears the water; where the server has it (GodzillaEntity#mouthMineCentre)
 * only until he's been drawn.
 */
public class NavalMineRenderer extends GeoEntityRenderer<NavalMineEntity> {
    /** How big it's drawn in his jaws (its own size: some 5 blocks across, its horns 7: bigger than his head)... */
    public static final float HELD_SCALE = 0.55F;
    /** ...and so the radius of its body there (the model's plates: 30 pixels out, drawn 1.3 times; not its horns). */
    public static final double HELD_RADIUS = 30.0 / 16.0 * 1.3 * HELD_SCALE;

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
        Vec3 centre = holder.heldMineDrawnCentre();
        double x = Mth.lerp(partialTick, mine.xo, mine.getX());
        double y = Mth.lerp(partialTick, mine.yo, mine.getY());
        double z = Mth.lerp(partialTick, mine.zo, mine.getZ());
        float scale = (float) (HELD_SCALE * holder.bodyScale());
        poseStack.pushPose();
        poseStack.translate(centre.x - x, centre.y - y, centre.z - z);
        poseStack.scale(scale, scale, scale);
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
