package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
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

/**
 * King Ghidorah as he turns into G-Ghidorah (GTransformModel), drawn at his scale. Over his golden skin, G-Ghidorah's
 * dark one comes in (his texture on the same sheet, drawn again over it, more opaque as it spreads), part by part
 * ({@link #greyed}): from his chest out over his back, hips and thighs, up his necks a segment at a time, down his tails,
 * out along his wings, his heads last, 3 to 7 s into it; what's G-Ghidorah's alone (his plates, his new faces, his neck
 * armour) dark from the start. His plates glow atomic cyan as they erupt, brightest as each comes through, settling;
 * his new eyes light as his faces change. At 20 s it's G-Ghidorah exactly as he's drawn himself, and he takes over.
 */
public class GTransformRenderer extends GeoEntityRenderer<KingGhidorahEntity> {
    private static final ResourceLocation G_SKIN = GodzillaMinusOne.id("textures/entity/g_ghidorah.png");
    private static final ResourceLocation G_GLOW = GodzillaMinusOne.id("textures/entity/g_ghidorah_glow.png");

    private enum Pass { MODEL, GREY, GLOW }

    private Pass pass = Pass.MODEL;
    private float time;

    public GTransformRenderer(EntityRendererProvider.Context context) {
        super(context, new GTransformModel());
        withScale(KingGhidorahEntity.RENDER_SCALE);
        this.shadowRadius = 10.0F;
        addRenderLayer(new Layer(this));
    }

    @Override
    protected float getDeathMaxRotation(KingGhidorahEntity animatable) {
        return 0.0F;
    }

    @Override
    public int getPackedOverlay(KingGhidorahEntity animatable, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(false));
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (this.pass == Pass.GREY) {
            float k = regrows(bone.getName()) ? 1.0F : greyed(bone.getName(), this.time);
            if (k <= 0.004F) {
                return;
            }
            alpha *= k;
        } else if (this.pass == Pass.GLOW) {
            float k = glow(bone.getName(), this.time);
            if (k <= 0.01F) {
                return;
            }
            red *= k;
            green *= k;
            blue *= k;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** Which of his heads had been cut off as he began (bits: KingGhidorahEntity.Head). */
    private int severed;

    /** Whether a bone's part of a head that was cut off: what grows back in its place is G-Ghidorah's, skin and all. */
    private boolean regrows(String name) {
        if (this.severed == 0) {
            return false;
        }
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            if ((this.severed & 1 << head.ordinal()) != 0 && (name.equals("neck_" + head.bone + "_8") || name.equals("head_" + head.bone)
                    || name.equals("jaw_" + head.bone) || name.equals("mouth_" + head.bone))) {
                return true;
            }
        }
        return false;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    private static float ramp(float t, float from, float to) {
        return smooth((t - from) / (to - from));
    }

    /** The segment number at the end of a bone's name ("neck_c_3": 3), or 0. */
    private static int index(String name) {
        int i = name.lastIndexOf('_');
        if (i < 0) {
            return 0;
        }
        try {
            return Integer.parseInt(name.substring(i + 1));
        } catch (NumberFormatException e) {
            return name.endsWith("_tip") ? 11 : 0;
        }
    }

    /**
     * How far G-Ghidorah's skin has come in over a bone at t (seconds into the transformation, 0 to 1): his chest and
     * back first (6 s), then his hips and thighs, his necks from their roots up, his tails from their roots out, his
     * wings from his shoulders out, his legs, his heads last (to 8.7 s); a membrane by 9 s. What's his alone, from the start.
     */
    public static float greyed(String name, float t) {
        if (name.startsWith("g") && !name.startsWith("gravity")) {
            return 1.0F;            // (ghead_, gjaw_, gplate_, gneck_, gleg_, gtip_: his alone)
        }
        t = 3.0F + (t - 6.0F) * 4.0F / 3.0F;
        if (name.equals("chest") || name.equals("torso") || name.equals("back_spikes") || name.startsWith("kgd_torso")) {
            return ramp(t, 3.0F, 4.4F);
        }
        if (name.equals("pelvis") || name.startsWith("kgd_pelvis") || name.startsWith("leg_thigh")) {
            return ramp(t, 3.5F, 5.0F);
        }
        if (name.startsWith("neck_")) {
            float a = 3.6F + 0.2F * index(name);
            return ramp(t, a, a + 1.4F);
        }
        if (name.startsWith("tail_") || name.startsWith("kgd_tail") || name.startsWith("kgtip_")) {
            float a = 4.2F + 0.22F * index(name);
            return ramp(t, a, a + 1.2F);
        }
        if (name.startsWith("head_") || name.startsWith("jaw_") || name.startsWith("kghead_") || name.startsWith("kgjaw_")
                || name.startsWith("mouth_")) {
            return ramp(t, 5.2F, 6.6F);
        }
        if (name.startsWith("wing_web") || name.startsWith("wing_tip")) {
            return ramp(t, 5.6F, 7.0F);
        }
        if (name.startsWith("wing_")) {
            float a = name.startsWith("wing_shoulder") ? 4.4F : name.startsWith("wing_upper") ? 4.8F : name.startsWith("wing_fore") ? 5.2F : 5.6F;
            return ramp(t, a, a + 1.2F);
        }
        if (name.startsWith("leg_")) {
            return ramp(t, 4.6F, 6.0F);
        }
        return ramp(t, 4.0F, 5.4F);
    }

    /**
     * How bright a bone's glow is at t: each plate as it erupts (tools/make_g_ghidorah.py plate_times: from 9 s, the
     * middle row front to back, then the rows either side, then down his tails), a flare settling to a steady glow
     * that's out as it ends; his new eyes, from as his faces change.
     */
    public static float glow(String name, float t) {
        float fade = 1.0F - ramp(t, 17.5F, 19.5F);
        if (name.startsWith("gplate_")) {
            float at = plateTime(name);
            if (t < at) {
                return 0.0F;
            }
            float d = t - at;
            float flare = d < 0.4F ? d / 0.4F : 0.45F + 0.55F * (float) Math.exp(-(d - 0.4F) / 0.8F);
            return flare * fade;            // (his plates black as it ends: they light again only as he charges)
        }
        if (name.startsWith("ghead_")) {
            return 0.9F * ramp(t, 15.2F, 17.0F);
        }
        return 0.0F;
    }

    /** When a plate erupts (seconds into the transformation: tools/make_g_ghidorah.py plate_times). */
    static float plateTime(String name) {
        int i = index(name) - 1;
        if (name.startsWith("gplate_m_")) {
            return 9.0F + 0.231F * i;
        }
        if (name.startsWith("gplate_r_") || name.startsWith("gplate_l_")) {
            return 9.77F + 0.22F * i + (name.startsWith("gplate_l_") ? 0.083F : 0.0F);
        }
        return 10.76F + 0.138F * i + (name.startsWith("gplate_tl_") ? 0.055F : 0.0F);
    }

    /** G-Ghidorah's skin coming in over King Ghidorah's, and his glow. */
    private static class Layer extends GeoRenderLayer<KingGhidorahEntity> {
        private final GTransformRenderer renderer;

        Layer(GTransformRenderer renderer) {
            super(renderer);
            this.renderer = renderer;
        }

        @Override
        public void render(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            float t = entity.gTransformSeconds(partialTick);
            this.renderer.time = t;
            this.renderer.severed = 0;
            for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                this.renderer.severed |= entity.isSevered(head) ? 1 << head.ordinal() : 0;
            }
            RenderType grey = RenderType.entityTranslucent(G_SKIN);
            pass(Pass.GREY, poseStack, entity, model, buffers, grey, partialTick, packedLight, 1.0F, 1.0F, 1.0F);
            if (t >= 8.9F) {
                pass(Pass.GLOW, poseStack, entity, model, buffers, RenderType.eyes(G_GLOW), partialTick, LightTexture.FULL_BRIGHT,
                        1.0F, 1.0F, 1.0F);
            }
        }

        private void pass(Pass pass, PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource buffers,
                          RenderType type, float partialTick, int light, float r, float g, float b) {
            this.renderer.pass = pass;
            try {
                getRenderer().reRender(model, poseStack, buffers, entity, type, buffers.getBuffer(type), partialTick,
                        light, OverlayTexture.NO_OVERLAY, r, g, b, 1.0F);
            } finally {
                this.renderer.pass = Pass.MODEL;
            }
        }
    }
}
