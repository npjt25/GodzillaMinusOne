package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.RenderUtils;

/**
 * The Emily: the owner's model exactly as supplied (geo/entity/emily.geo.json), with everything that moves on her moved
 * here by what she's doing, not by a clip: four propellers, each about its own hub, by how far it has turned; flaps,
 * ailerons (one up, one down), elevators and rudder. She pitches and leans about her hull's step, as
 * EmilyEntity#at works out for everything placed on her.
 *
 * <p>(The model keeps its bow aerials in its port_elevator bone, beside the elevator itself: 46 cubes of 47. The file's
 * left as it is, so that bone isn't turned: only its cube that is the elevator is.)
 */
public class EmilyRenderer extends GeoEntityRenderer<EmilyEntity> {
    private static final ResourceLocation BLUR = GodzillaMinusOne.id("textures/entity/emily_prop_blur.png");
    private static final String AERIALS_AND_ELEVATOR = "port_elevator";
    /** Her propellers' bones, and where their hubs are (pixels, in the model as it's drawn: the bow towards -z). */
    private static final String[] PROPELLERS = {"port_inner_prop", "port_outer_prop", "starboard_inner_prop", "starboard_outer_prop"};
    private static final float[][] HUBS = {{63.04F, 70.88F, -109.28F}, {135.68F, 74.24F, -99.36F}, {-63.04F, 70.88F, -109.28F},
            {-135.68F, 74.24F, -99.36F}};
    private static final float DISC = 1.95F;
    /** Their discs show from this speed, and are full by the second (rpm). */
    private static final float BLUR_FROM = 420.0F;
    private static final float BLUR_FULL = 860.0F;
    private static final float BLUR_ALPHA = 0.34F;

    /** How far her elevators are turned this frame (radians). */
    private float elevator;

    public EmilyRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<EmilyEntity>(GodzillaMinusOne.id("emily")) {
            @Override
            public void setCustomAnimations(EmilyEntity plane, long instanceId, AnimationState<EmilyEntity> state) {
                super.setCustomAnimations(plane, instanceId, state);
                float partialTick = state.getPartialTick();
                for (int i = 0; i < PROPELLERS.length; i++) {
                    // (its whole angle, never wrapped between two frames: it can't jump)
                    float angle = (float) Math.toRadians(plane.getPropellerAngle(i, partialTick) % 360.0);
                    getBone(PROPELLERS[i]).ifPresent(b -> b.setRotZ(angle));
                }
                float flap = plane.getFlap(partialTick) * Mth.DEG_TO_RAD;
                float steer = plane.getSteer(partialTick);
                for (String wing : new String[] {"port", "starboard"}) {
                    getBone(wing + "_flap").ifPresent(b -> b.setRotX(flap));
                }
                // steering right, the right wing's goes up and the left's down (the model's drawn mirrored: its "port"
                // is on her right)
                float aileron = steer * 13.0F * Mth.DEG_TO_RAD;
                getBone("port_aileron").ifPresent(b -> b.setRotX(-aileron));
                getBone("starboard_aileron").ifPresent(b -> b.setRotX(aileron));
                getBone("rudder").ifPresent(b -> b.setRotY(steer * 15.0F * Mth.DEG_TO_RAD));
                float elevator = elevator(plane, partialTick) * Mth.DEG_TO_RAD;
                getBone("starboard_elevator").ifPresent(b -> b.setRotX(elevator));
            }
        });
        this.shadowRadius = 0.0F;       // (a round shadow under a thing 38 blocks across would only look wrong)
    }

    /** Her elevators (degrees, trailing edge down): up as her nose comes up, further to lift her off the water. */
    static float elevator(EmilyEntity plane, float partialTick) {
        float up = plane.getNosePitch(partialTick);
        if (plane.getFlightState() == EmilyFlight.State.PLANING) {
            up += 4.0F * Mth.clamp((plane.getTakeoffProgress() - 0.6F) * 4.0F, 0.0F, 1.0F);
        } else if (plane.getFlightState() == EmilyFlight.State.ROTATING || plane.getFlightState() == EmilyFlight.State.TAKING_OFF) {
            up += 4.0F;
        }
        return Mth.clamp(-up, -20.0F, 20.0F);
    }

    @Override
    public void render(EmilyEntity plane, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        plane.drawn = true;
        this.elevator = elevator(plane, partialTick) * Mth.DEG_TO_RAD;
        super.render(plane, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        float rpm = plane.getDrawnRPM();
        if (rpm > BLUR_FROM && ClientConfig.EMILY_PROPELLER_BLUR.get()) {
            blur(plane, partialTick, poseStack, bufferSource, packedLight, Mth.clamp((rpm - BLUR_FROM) / (BLUR_FULL - BLUR_FROM), 0.0F, 1.0F));
        }
    }

    @Override
    protected void applyRotations(EmilyEntity plane, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(plane, poseStack, ageInTicks, Mth.rotLerp(partialTick, plane.yRotO, plane.getYRot()), partialTick);
        float wobble = plane.getWobble() - partialTick;
        float shake = wobble > 0.0F ? Mth.sin(wobble) * wobble * 0.12F : 0.0F;
        poseStack.translate(0.0, EmilyEntity.PIVOT_UP, -EmilyEntity.PIVOT_FORWARD);
        poseStack.mulPose(Axis.XP.rotationDegrees(plane.getNosePitch(partialTick)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(shake - plane.getBank(partialTick)));
        poseStack.translate(0.0, -EmilyEntity.PIVOT_UP, EmilyEntity.PIVOT_FORWARD);
    }

    /** The bone her port elevator shares with her aerials: they're drawn as they stand, only the elevator turned. */
    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (!bone.getName().equals(AERIALS_AND_ELEVATOR)) {
            super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            return;
        }
        for (GeoCube cube : bone.getCubes()) {
            poseStack.pushPose();
            if (isElevator(cube)) {
                RenderUtils.translateToPivotPoint(poseStack, bone);
                poseStack.mulPose(Axis.XP.rotation(this.elevator));
                RenderUtils.translateAwayFromPivotPoint(poseStack, bone);
            }
            renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            poseStack.popPose();
        }
    }

    /** (Her elevator is behind her middle, her aerials all ahead of it.) */
    private static boolean isElevator(GeoCube cube) {
        for (GeoQuad quad : cube.quads()) {
            if (quad != null) {
                return quad.vertices()[0].position().z() > 0.0F;
            }
        }
        return false;
    }

    /** A faint disc in front of each propeller, as its blades blur together (seen from both sides; it hides nothing). */
    private void blur(EmilyEntity plane, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, float strength) {
        poseStack.pushPose();
        applyRotations(plane, poseStack, plane.tickCount + partialTick, plane.getYRot(), partialTick);
        // (this kind isn't lit by the world, so it's darkened here)
        float light = Math.max(LightTexture.block(packedLight), LightTexture.sky(packedLight) * daylight(plane, partialTick)) / 15.0F;
        float shade = 0.12F + 0.88F * light;
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(BLUR));
        for (int i = 0; i < HUBS.length; i++) {
            poseStack.pushPose();
            poseStack.translate(HUBS[i][0] / 16.0F, HUBS[i][1] / 16.0F + 0.01F, HUBS[i][2] / 16.0F - 0.05F);
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) (plane.getPropellerAngle(i, partialTick) * 0.13 % 360.0)));
            Matrix4f pose = poseStack.last().pose();
            float a = BLUR_ALPHA * strength;
            corner(buffer, pose, poseStack, -DISC, -DISC, 0.0F, 1.0F, shade, a);
            corner(buffer, pose, poseStack, DISC, -DISC, 1.0F, 1.0F, shade, a);
            corner(buffer, pose, poseStack, DISC, DISC, 1.0F, 0.0F, shade, a);
            corner(buffer, pose, poseStack, -DISC, DISC, 0.0F, 0.0F, shade, a);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static float daylight(EmilyEntity plane, float partialTick) {
        return plane.level() instanceof net.minecraft.client.multiplayer.ClientLevel level ? level.getSkyDarken(partialTick) : 1.0F;
    }

    private static void corner(VertexConsumer buffer, Matrix4f pose, PoseStack poseStack, float x, float y, float u, float v, float shade, float alpha) {
        buffer.vertex(pose, x, y, 0.0F).color(shade, shade, shade, alpha).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(poseStack.last().normal(), 0.0F, 0.0F, 1.0F).endVertex();
    }
}
