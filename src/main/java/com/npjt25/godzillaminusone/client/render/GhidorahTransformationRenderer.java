package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Ghidorah's corpse as it turns into King Ghidorah (GhidorahTransformationModel), drawn at his scale (the wyvern's
 * bones in it scaled to match, so it's the size it was). Over it, a golden glow pulsing up through it from its chest
 * (the glow texture, emissive: along the seams between the wyvern's scales, over his golden ones): none while it lies
 * dead; faint and slow as it stirs (10 s), stronger and quicker as it grows (18 s), flaring at each strike, fading
 * as he stands (52-60 s), gone as he takes over. And the flash over it after each strike, as over the wyvern's corpse.
 */
public class GhidorahTransformationRenderer extends GeoEntityRenderer<GhidorahEntity> {
    private static final ResourceLocation GLOW = GodzillaMinusOne.id("textures/entity/ghidorah_transformation_glow.png");
    private static final ResourceLocation SKIN = GodzillaMinusOne.id("textures/entity/ghidorah_transformation.png");
    private static final int FLASH_TICKS = 12;
    /** How fast the glow's pulses run out through it (model units a second), and how long each is (units). */
    private static final float PULSE_WAVE = 14.0F;

    private enum Pass { MODEL, GLOW, FLASH }

    private Pass pass = Pass.MODEL;
    private float glowTime;
    private final Map<String, Float> fromChest = new HashMap<>();

    public GhidorahTransformationRenderer(EntityRendererProvider.Context context) {
        super(context, new GhidorahTransformationModel());
        withScale(KingGhidorahEntity.RENDER_SCALE);
        this.shadowRadius = 12.0F;
        addRenderLayer(new Layer(this));
    }

    @Override
    protected float getDeathMaxRotation(GhidorahEntity animatable) {
        return 0.0F;
    }

    @Override
    public int getPackedOverlay(GhidorahEntity animatable, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(false));
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (this.pass == Pass.GLOW) {
            float k = glow(bone, this.glowTime);
            if (k <= 0.01F) {
                return;
            }
            red *= k;
            green *= k;
            blue *= k;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** How bright the glow is at t (seconds), all through it: its strength now, and each strike's flare. */
    public static float glowStrength(float t) {
        float base;
        if (t < 10.0F) {
            base = 0.0F;
        } else if (t < 18.0F) {
            base = Mth.lerp(smooth((t - 10.0F) / 8.0F), 0.1F, 0.45F);
        } else {
            base = 0.6F * (1.0F - smooth((t - 52.0F) / 7.5F));
        }
        return base;
    }

    /** The flare from the strikes (0 to 1), dying away after each. */
    public static float flare(float t) {
        TransformationClip clip = TransformationClip.get();
        if (clip == null || t < 18.0F) {
            return 0.0F;
        }
        float f = 0.0F;
        for (float s : clip.strikes()) {
            float d = t - s;
            if (d >= 0.0F && d < 2.5F) {
                f = Math.max(f, d < 0.08F ? d / 0.08F : (float) Math.exp(-(d - 0.08F) / 0.5F));
            }
        }
        return f * (1.0F - smooth((t - 55.0F) / 4.0F));
    }

    /** How many pulses have gone out through it by t (seconds): slow as it stirs, quickening as it grows. */
    static float pulses(float t) {
        if (t < 10.0F) {
            return 0.0F;
        }
        if (t < 18.0F) {
            float u = t - 10.0F;
            return 0.35F * u + 0.75F * u * u / 16.0F;
        }
        return 5.8F + 1.1F * (t - 18.0F);
    }

    private float glow(GeoBone bone, float t) {
        float base = glowStrength(t);
        float flare = flare(t);
        if (base <= 0.0F && flare <= 0.0F) {
            return 0.0F;
        }
        float d = this.fromChest.computeIfAbsent(bone.getName(), name -> distanceFromChest(bone));
        float wave = 0.5F + 0.5F * Mth.sin(Mth.TWO_PI * (pulses(t) - d / PULSE_WAVE));
        return Math.min(1.0F, base * (0.3F + 0.7F * wave) + 0.7F * flare);
    }

    /** How far a bone sits from his chest, as the model lies built (model units). */
    private float distanceFromChest(GeoBone bone) {
        GeoBone chest = getGeoModel().getBone("chest").orElse(null);
        if (chest == null) {
            return 0.0F;
        }
        float dx = bone.getPivotX() - chest.getPivotX();
        float dy = bone.getPivotY() - chest.getPivotY();
        float dz = bone.getPivotZ() - chest.getPivotZ();
        return Mth.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** Its glow, and the flash after each strike. */
    private static class Layer extends GeoRenderLayer<GhidorahEntity> {
        private final GhidorahTransformationRenderer renderer;

        Layer(GhidorahTransformationRenderer renderer) {
            super(renderer);
            this.renderer = renderer;
        }

        @Override
        public void render(PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            float t = entity.transformationSeconds(partialTick);
            if (glowStrength(t) > 0.0F || flare(t) > 0.0F) {
                this.renderer.glowTime = t;
                pass(Pass.GLOW, poseStack, entity, model, buffers, RenderType.eyes(GLOW), partialTick, 1.0F, 0.85F, 0.55F);
            }
            int flash = entity.flashAge();
            if (flash >= 0 && flash < FLASH_TICKS) {
                float k = 1.0F - flash / (float) FLASH_TICKS;
                k *= k;
                pass(Pass.FLASH, poseStack, entity, model, buffers, RenderType.eyes(SKIN), partialTick, 0.75F * k, 0.85F * k, 1.0F * k);
            }
        }

        private void pass(Pass pass, PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, MultiBufferSource buffers,
                          RenderType type, float partialTick, float r, float g, float b) {
            this.renderer.pass = pass;
            try {
                getRenderer().reRender(model, poseStack, buffers, entity, type, buffers.getBuffer(type), partialTick,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, r, g, b, 1.0F);
            } finally {
                this.renderer.pass = Pass.MODEL;
            }
        }
    }
}
