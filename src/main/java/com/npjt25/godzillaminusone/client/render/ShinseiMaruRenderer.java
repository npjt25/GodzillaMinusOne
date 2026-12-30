package com.npjt25.godzillaminusone.client.render;

import net.minecraft.world.phys.Vec3;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The Shinsei Maru (tools/make_props.py, built at half size): she faces her heading and lies as she does on the waves, the stern gun
 * turns and tilts the way it's aimed, her stern deck shows as many of her naval mines as she carries (up to three),
 * and she rocks when she's hit.
 */
public class ShinseiMaruRenderer extends GeoEntityRenderer<ShinseiMaruEntity> {
    /** How far the gun jumps back as it fires (blocks). */
    public static final float KICK = 0.07F;

    public ShinseiMaruRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<ShinseiMaruEntity>(GodzillaMinusOne.id("shinsei_maru")) {
            @Override
            public void setCustomAnimations(ShinseiMaruEntity boat, long instanceId, AnimationState<ShinseiMaruEntity> state) {
                super.setCustomAnimations(boat, instanceId, state);
                float partialTick = state.getPartialTick();
                Vec3 gun = boat.gunOnHer(partialTick);
                getBone("gun").ifPresent(b -> b.setRotY((float) -Mth.atan2(-gun.x, -gun.z)));
                getBone("gun_barrel").ifPresent(b -> {
                    b.setRotX((float) -Math.asin(gun.y));
                    b.setPosZ(-KICK * 8.0F * boat.recoil(partialTick));
                });
                int mines = boat.getMinesAboard();
                for (int i = 1; i <= 3; i++) {
                    int n = i;
                    getBone("mine" + i).ifPresent(b -> b.setHidden(mines < n));
                }
            }
        });
        withScale(2.0F);
        this.shadowRadius = 3.0F;
    }

    /**
     * She turns with her heading (GeckoLib only turns living things by their body: she'd always face the same way), and
     * rocks when she's hit.
     */
    @Override
    protected void applyRotations(ShinseiMaruEntity boat, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        // (as everyone aboard stands on her: ShinseiMaruEntity#pose)
        TakaoPose pose = boat.pose(partialTick);
        poseStack.translate(0.0, pose.pos().y - boat.getPosition(partialTick).y, 0.0);
        super.applyRotations(boat, poseStack, ageInTicks, pose.yaw(), partialTick);
        poseStack.mulPose(Axis.XP.rotationDegrees((float) pose.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) -pose.roll()));
        float wobble = boat.getWobble() - partialTick;
        if (wobble > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(wobble) * wobble * 0.3F));
        }
    }
}
