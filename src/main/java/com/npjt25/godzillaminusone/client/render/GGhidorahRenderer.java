package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * G-Ghidorah (GGhidorahModel). His dorsal plates glow atomic cyan (his glow texture, emissive): a slow pulse as he
 * stands; lighting up from his shoulders back through his charge; blazing as he fires; fading back through his
 * recovery. His small eyes glow. His three atomic beams, each from its own mouth (where it really is in the
 * animation) to where the server has it end, straight and searing: a wide cyan glow, a brighter one, a white-hot core,
 * each three ways round, pulsing; a blaze where each strikes; and as he charges, light gathering in his mouths. As he
 * dies by Minus Zero's breath, cracks of atomic light spread through him (his cracks texture), brighter and brighter
 * until he blows apart.
 */
public class GGhidorahRenderer extends KingGhidorahRenderer {
    private static final ResourceLocation GLOW = GodzillaMinusOne.id("textures/entity/g_ghidorah_glow.png");
    private static final ResourceLocation CRACKS = GodzillaMinusOne.id("textures/entity/g_ghidorah_cracks.png");
    /** His beams: {half width (blocks), red, green, blue, alpha}, outermost first. */
    private static final float[][] BEAM = {
            {3.4F, 0.0F, 0.45F, 0.75F, 0.45F},
            {1.9F, 0.1F, 0.78F, 1.0F, 0.8F},
            {0.85F, 0.75F, 0.98F, 1.0F, 1.0F}};

    /**
     * Their cyan body, laid over what's behind it (light added on a bright sky only whitens it, and the beams were all
     * but lost against it by day), under the glow and the white-hot core.
     */
    private static final float[] BEAM_BODY = {1.25F, 0.1F, 0.75F, 0.98F, 0.85F};

    private enum Pass { NONE, PLATES, CRACKS }

    private Pass pass = Pass.NONE;
    private float plateSeconds;
    private float plateBase;

    public GGhidorahRenderer(EntityRendererProvider.Context context) {
        super(context, new GGhidorahModel());
        addRenderLayer(new GlowLayer(this));
    }

    @Override
    protected boolean eyesOn(String bone) {
        return bone.startsWith("ghead_");
    }

    @Override
    protected ResourceLocation eyesTexture() {
        return GLOW;
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (this.pass == Pass.PLATES) {
            String name = bone.getName();
            if (!name.startsWith("gplate_")) {
                return;
            }
            float k = plateGlow(name);
            if (k <= 0.01F) {
                return;
            }
            red *= k;
            green *= k;
            blue *= k;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /**
     * How brightly a plate glows: dark till he charges his breath, then lit as it punches up (over 0.4 s, a flash as it's
     * thrown up, pulsing as the charge builds: as Godzilla's), all of them ablaze as he fires, out as he's done.
     */
    private float plateGlow(String name) {
        float since = this.plateSeconds - GGhidorahEntity.punchTime(name);
        if (since <= 0.0F) {
            return this.plateBase;
        }
        float x = Mth.clamp(since / 0.4F, 0.0F, 1.0F);
        float lit = x * x * (3.0F - 2.0F * x) * (0.8F + 0.12F * Mth.sin(this.plateSeconds * 7.0F)) + 0.25F * (float) Math.exp(-since * 5.0F) * x;
        return Math.max(this.plateBase, Math.min(1.0F, lit));
    }

    @Override
    public void renderFinal(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        super.renderFinal(poseStack, entity, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        if (!(entity instanceof GGhidorahEntity g)) {
            return;
        }
        Vec3 origin = new Vec3(Mth.lerp(partialTick, g.xo, g.getX()), Mth.lerp(partialTick, g.yo, g.getY()),
                Mth.lerp(partialTick, g.zo, g.getZ()));
        float now = g.level().getGameTime() % 24000L + partialTick;
        if (g.isCharging()) {
            // light gathering in his mouths as his charge ends
            float k = Mth.clamp((float) (g.getActionTicks(partialTick) / Math.max(1, g.chargeLength())) * 1.6F - 0.6F, 0.0F, 1.0F);
            if (k > 0.0F) {
                for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                    Vec3 mouth = g.drawnMouths[head.ordinal()];
                    if (mouth != null && !g.isSevered(head)) {
                        flare(poseStack, bufferSource, mouth, (1.2F + 1.4F * k) * (0.85F + 0.15F * Mth.sin(now * 1.7F + head.ordinal())), k);
                    }
                }
            }
            return;
        }
        if (!g.isFiringAtomic()) {
            return;
        }
        float grow = Mth.clamp((float) g.getActionTicks(partialTick) / 3.0F, 0.0F, 1.0F);
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            Vec3 mouth = g.drawnMouths[head.ordinal()];
            if (mouth == null || !g.isFiringAtomic(head)) {
                continue;
            }
            Vec3 end = g.beamEnd(head).subtract(origin);
            Vec3 to = mouth.lerp(end, grow);
            float pulse = 0.9F + 0.1F * Mth.sin(now * 2.1F + head.ordinal() * 2.0F);
            float width = (float) (com.npjt25.godzillaminusone.Config.G_BEAM_WIDTH.get() * pulse);
            beam(poseStack, bufferSource, mouth, to, width);
            flare(poseStack, bufferSource, mouth, 2.2F * width, 1.0F);
            if (grow >= 1.0F) {
                flare(poseStack, bufferSource, to, 7.0F * width, 1.0F);
            }
        }
    }

    /** A straight atomic beam from a to b (relative to him), its layers each three ways round. */
    static void beam(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, float scale) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 0.25) {
            return;
        }
        Vec3 dir = d.normalize();
        Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = dir.cross(u).normalize();
        VertexConsumer body = buffers.getBuffer(RenderType.debugQuads());
        for (int k = 0; k < 3; k++) {
            double angle = k * Math.PI / 3.0;
            float w = BEAM_BODY[0] * scale;
            quad(body, pose, a, b, u.scale(Math.cos(angle) * w).add(v.scale(Math.sin(angle) * w)), BEAM_BODY);
        }
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(BEAM_GLOW));
        for (float[] layer : BEAM) {
            float w = layer[0] * scale;
            for (int k = 0; k < 3; k++) {
                double angle = k * Math.PI / 3.0;
                Vec3 side = u.scale(Math.cos(angle) * w).add(v.scale(Math.sin(angle) * w));
                glowQuad(vc, pose, normal, a, b, side, layer);
            }
        }
    }

    /** A blaze of cyan light at a point: crossed quads, a glow and a white-hot middle. */
    static void flare(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, float k) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(BEAM_GLOW));
        float[] glow = {0.0F, 0.0F, 0.6F * k, 0.9F * k, 1.0F};
        float[] hot = {0.0F, 0.75F * k, 0.98F * k, 1.0F * k, 1.0F};
        Vec3[] axes = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        for (int i = 0; i < 3; i++) {
            Vec3 p = axes[i].scale(size);
            Vec3 q = axes[(i + 1) % 3];
            glowQuad(vc, pose, normal, at.subtract(p), at.add(p), q.scale(size), glow);
            glowQuad(vc, pose, normal, at.subtract(p.scale(0.45)), at.add(p.scale(0.45)), q.scale(size * 0.45), hot);
        }
    }

    /** While he fires, drawn whenever his beams are in view, not only his body. */
    @Override
    public boolean shouldRender(KingGhidorahEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, frustum, camX, camY, camZ)) {
            return true;
        }
        if (!(entity instanceof GGhidorahEntity g) || !g.isFiringAtomic()) {
            return false;
        }
        AABB box = g.getBoundingBox();
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            Vec3 end = g.beamEnd(head);
            box = box.minmax(new AABB(end, end));
        }
        return frustum.isVisible(box.inflate(8.0));
    }

    /** His plates' glow, and as he dies the cracks of light through him. */
    private static class GlowLayer extends GeoRenderLayer<KingGhidorahEntity> {
        private final GGhidorahRenderer g;

        GlowLayer(GGhidorahRenderer renderer) {
            super(renderer);
            this.g = renderer;
        }

        @Override
        public void render(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (!(entity instanceof GGhidorahEntity gg) || entity.isDeadOrDying() && !gg.isDyingAtomic()) {
                return;
            }
            float now = entity.level().getGameTime() % 24000L + partialTick;
            float t = (float) gg.getActionTicks(partialTick);
            // (dark, his own black, unless he's charging his breath, firing it or dying of Minus Zero's)
            float base = 0.0F;
            float charge = 0.0F;
            if (gg.isCharging()) {
                charge = t / 20.0F;
            } else if (gg.isFiringAtomic() || gg.isDyingAtomic()) {
                base = 0.9F + 0.1F * Mth.sin(now * 1.9F);
            } else if (gg.getAction() == GGhidorahEntity.ACTION_G_RECOVER) {
                base = 1.0F - Mth.clamp(t / 24.0F, 0.0F, 1.0F);     // (out as they slam back in)
            }
            this.g.plateSeconds = charge;
            this.g.plateBase = base;
            if (charge > 0.0F || base > 0.01F) {
                pass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(GLOW), partialTick, 1.0F);
            }
            if (gg.isDyingAtomic()) {
                float k = Mth.clamp((t - 10.0F) / (gg.deathLength() * 0.7F), 0.0F, 1.0F);
                k = k * (0.85F + 0.15F * Mth.sin(now * 2.7F));
                if (k > 0.01F) {
                    pass(Pass.CRACKS, poseStack, entity, model, buffers, RenderType.eyes(CRACKS), partialTick, k);
                }
            }
        }

        private void pass(Pass pass, PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource buffers,
                          RenderType type, float partialTick, float k) {
            this.g.pass = pass;
            try {
                getRenderer().reRender(model, poseStack, buffers, entity, type, buffers.getBuffer(type), partialTick,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, k, k, k, 1.0F);
            } finally {
                this.g.pass = Pass.NONE;
            }
        }
    }
}
