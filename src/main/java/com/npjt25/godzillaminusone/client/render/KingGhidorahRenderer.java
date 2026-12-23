package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * King Ghidorah (entity.KingGhidorahEntity): his model, drawn as tall as Godzilla Minus Zero, and his beams, from each
 * firing head's mouth (bone mouth_c / _r / _l, where it really is in the animation) to where it strikes (EnergyBeams): his
 * gravity beams, Godzilla's own beam in gold with lightning crackling round it; his anti-gravity beams, wisps of blue
 * light twisting round each other. (The world round them is lit up by the server: light along the beams,
 * KingGhidorahEntity.lightBeams.) {@link #drawBeam} and {@link #drawBolt} are Ghidorah's lightning (GhidorahRenderer).
 */
public class KingGhidorahRenderer extends GeoEntityRenderer<KingGhidorahEntity> {
    /**
     * The crackling bolts, outermost first: {half width (blocks), red, green, blue, alpha, added on (1) or laid over
     * (0)}. The golden body is laid over what's behind it (light added to a blue sky only whitens it); the glow round
     * it and the white-hot core are added on.
     */
    private static final float[][] LAYERS = {
            {2.6F, 1.0F, 0.6F, 0.1F, 0.35F, 1.0F},
            {0.95F, 0.98F, 0.76F, 0.18F, 0.85F, 0.0F},
            {0.4F, 1.0F, 0.96F, 0.7F, 0.95F, 1.0F}};
    /**
     * The beam itself: {half width, red, green, blue, alpha, emissive (1: glowing, added on, as Godzilla's breath; 0:
     * the golden body, laid over what's behind it so it stays gold against a bright sky)}. A wide glow, a nearer one,
     * the golden body, its white-hot core.
     */
    private static final float[][] BEAM = {
            {7.0F, 0.75F, 0.5F, 0.08F, 1.0F, 1.0F},
            {3.6F, 1.0F, 0.78F, 0.2F, 1.0F, 1.0F},
            {2.0F, 1.0F, 0.8F, 0.22F, 0.9F, 0.0F},
            {0.9F, 1.0F, 1.0F, 0.88F, 1.0F, 1.0F}};
    /** How wide each of his gravity beams is, as many times Godzilla Minus One's breath (G-Ghidorah's: 1.25). */
    static final float GRAVITY_BEAM_WIDTH = 1.2F;
    static final ResourceLocation BEAM_GLOW = GodzillaMinusOne.id("textures/entity/king_ghidorah_beam.png");
    /** (0.2.0) His six eyes, lit (the rest of it clear): drawn emissive over him while he lives. */
    private static final ResourceLocation EYES = GodzillaMinusOne.id("textures/entity/king_ghidorah_glow.png");

    /** (0.2.0) Him as he turns into G-Ghidorah: drawn by this instead. */
    private final GTransformRenderer gTransform;

    public KingGhidorahRenderer(EntityRendererProvider.Context context) {
        this(context, new KingGhidorahModel());
    }

    /** (G-Ghidorah's: his own model) */
    protected KingGhidorahRenderer(EntityRendererProvider.Context context, KingGhidorahModel model) {
        super(context, model);
        withScale(KingGhidorahEntity.RENDER_SCALE);
        this.shadowRadius = 10.0F;
        addRenderLayer(new EyesLayer(this));
        this.gTransform = new GTransformRenderer(context);
    }

    /** What draws him as he turns into G-Ghidorah. */
    public GTransformRenderer gTransform() {
        return this.gTransform;
    }

    @Override
    public void render(KingGhidorahEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        if (entity.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM && TransformationClip.gTransform() != null) {
            this.gTransform.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    /** Drawing his eyes' glow (only his heads' cubes: the rest of the glow texture is clear). */
    protected boolean eyesPass;

    /** The bones his eyes are on (their glow's drawn on these alone). */
    protected boolean eyesOn(String bone) {
        return bone.startsWith("head_");
    }

    /** His eyes' glow texture. */
    protected ResourceLocation eyesTexture() {
        return EYES;
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (this.eyesPass && !eyesOn(bone.getName())) {
            return;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    @Override
    protected void applyRotations(KingGhidorahEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick);
        float roll = entity.flightBank(partialTick);
        if (roll != 0.0F) {
            // banked into his turn, flying (the model faces -z here, his right along +x: a negative turn about z drops
            // his right wing), about his middle
            poseStack.translate(0.0F, KingGhidorahEntity.BANK_PIVOT, 0.0F);
            poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-roll));
            poseStack.translate(0.0F, -KingGhidorahEntity.BANK_PIVOT, 0.0F);
        }
    }

    @Override
    public void preRender(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            // (kept from his own pass only, not the glow layer's: that draws him again inside his scaled pose)
            model.getBone("mouth_" + head.bone).ifPresent(bone -> bone.setTrackingMatrices(!isReRender));
            model.getBone("head_" + head.bone).ifPresent(bone -> bone.setTrackingMatrices(!isReRender));
        }
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
    }

    @Override
    public void renderFinal(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        super.renderFinal(poseStack, entity, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        Vec3 origin = new Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            GeoBone bone = model.getBone("mouth_" + head.bone).orElse(null);
            if (bone == null) {
                continue;
            }
            Vector3d local = bone.getLocalPosition();
            Vec3 mouth = new Vec3(local.x, local.y, local.z);
            entity.drawnMouths[head.ordinal()] = mouth;
            model.getBone("head_" + head.bone).ifPresent(b -> {
                Vector3d at = b.getLocalPosition();
                entity.drawnHeads[head.ordinal()] = new Vec3(at.x, at.y, at.z);
            });
            Vec3 gape = gape(model, entity, head, mouth, 0.55);
            entity.drawnGapes[head.ordinal()] = gape;
            if (!entity.isFiring(head)) {
                continue;
            }
            Vec3 end = entity.beamEnd(head, origin.add(mouth), entity.getAim()).subtract(origin);
            int ticks = entity.getActionTicks() - head.fireAt;
            float grow = Mth.clamp((ticks + partialTick) / 3.0F, 0.0F, 1.0F);
            Vec3 to = gape.lerp(end, grow);
            float time = entity.level().getGameTime() % 24000L + partialTick;
            // (dying out, narrower and narrower, over its last five ticks)
            int over = KingGhidorahEntity.beamEndAt(entity.getAction()) + head.ordinal() * 2;
            float fade = Mth.clamp((over - entity.getActionTicks() - partialTick) / 5.0F, 0.15F, 1.0F);
            EnergyBeams beams = new EnergyBeams(poseStack, bufferSource, origin);
            if (entity.getAction() == KingGhidorahEntity.ACTION_LIFT) {
                beams.blue(gape, to, fade, time, head.ordinal());
                continue;
            }
            // (its lightning struck anew every other tick)
            long seed = entity.getId() * 31L + head.ordinal() * 7919L + entity.level().getGameTime() / 2L;
            beams.gold(gape, to, GRAVITY_BEAM_WIDTH * fade, time + head.ordinal() * 1.7F, seed);
            if (grow >= 1.0F) {
                beams.goldStrike(to, 9.0F * fade * (0.88F + 0.12F * Mth.sin(time * 2.3F + head.ordinal() * 1.7F)), seed);
            }
        }
    }

    /** From where his jaws hinge to the tip of his snout (jaw_* to mouth_* in his model). */
    private static final double JAW = 14.1 * KingGhidorahEntity.UNIT;

    /**
     * Between a head's open jaws (relative to him), {@code out} of the way (0 to 1) from where they hinge to their tips:
     * its upper jaw is where its mouth is drawn, its lower one as far below that as it's open.
     */
    static Vec3 gape(BakedGeoModel model, KingGhidorahEntity entity, KingGhidorahEntity.Head head, Vec3 mouth, double out) {
        Vec3 neck = entity.drawnHeads[head.ordinal()];
        if (neck == null || neck.distanceToSqr(mouth) < 1.0E-4) {
            return mouth;
        }
        Vec3 ahead = mouth.subtract(neck).normalize();
        Vec3 right = ahead.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 0.01) {
            right = Vec3.directionFromRotation(0.0F, entity.yBodyRot + 90.0F);      // (its mouth straight up)
        }
        Vec3 down = ahead.cross(right.normalize());
        double half = -0.5 * model.getBone("jaw_" + head.bone).map(b -> (double) b.getRotX()).orElse(0.0);
        return mouth.subtract(ahead.scale(JAW)).add(ahead.scale(JAW * out * Math.cos(half))).add(down.scale(JAW * out * Math.sin(half)));
    }

    /**
     * The beam from a to b (relative to him): a bolt of lightning, zigzagging about the straight line between them (its
     * kinks a few blocks apart, furthest out in the middle, none at either end), in layers, each three ways round so
     * it's round from any side.
     */
    static void drawBeam(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, float scale, RandomSource random) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = dir.cross(u).normalize();
        int n = Mth.clamp((int) (length / 5.0), 3, 64);
        Vec3[] pts = new Vec3[n + 1];
        double zig = Math.min(2.6, 0.35 + length * 0.02) * scale;
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n;
            double jag = (i == 0 || i == n) ? 0.0 : zig * (0.35 + 0.65 * Math.sin(Math.PI * f));
            double side = (i % 2 == 0 ? 1.0 : -1.0) * (0.4 + 0.6 * random.nextDouble());
            pts[i] = a.add(d.scale(f)).add(u.scale(side * jag)).add(v.scale((random.nextDouble() - 0.5) * 1.4 * jag));
        }
        for (float[] layer : BEAM) {
            boolean glows = layer[5] > 0.0F;
            VertexConsumer vc = buffers.getBuffer(glows ? RenderType.eyes(BEAM_GLOW) : RenderType.debugQuads());
            float w = layer[0] * scale;
            for (int i = 0; i < n; i++) {
                Vec3 seg = pts[i + 1].subtract(pts[i]).normalize();
                Vec3 su = seg.cross(Math.abs(seg.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                Vec3 sv = seg.cross(su).normalize();
                for (int k = 0; k < 3; k++) {
                    double angle = k * Math.PI / 3.0;
                    Vec3 side = su.scale(Math.cos(angle) * w).add(sv.scale(Math.sin(angle) * w));
                    // (each joint a little longer, so the zigzag's kinks are closed)
                    Vec3 p = pts[i].subtract(seg.scale(w * 0.3));
                    Vec3 q = pts[i + 1].add(seg.scale(w * 0.3));
                    if (glows) {
                        glowQuad(vc, pose, normal, p, q, side, layer);
                    } else {
                        quad(vc, pose, p, q, side, layer);
                    }
                }
            }
        }
    }

    /** A quad of glowing light (RenderType.eyes, BEAM_GLOW across its width: brightest down its middle). */
    static void glowQuad(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p, Vec3 q, Vec3 side, float[] c) {
        glowVertex(vc, pose, normal, p.add(side), c, 0.0F, 0.0F);
        glowVertex(vc, pose, normal, p.subtract(side), c, 1.0F, 0.0F);
        glowVertex(vc, pose, normal, q.subtract(side), c, 1.0F, 1.0F);
        glowVertex(vc, pose, normal, q.add(side), c, 0.0F, 1.0F);
    }

    private static void glowVertex(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p, float[] c, float u, float v) {
        vc.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(c[1], c[2], c[3], c[4]).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** A blaze of light where a beam strikes: a few crossed quads, glowing. */
    static void drawFlare(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(BEAM_GLOW));
        float[] hot = {0.0F, 1.0F, 0.95F, 0.7F, 1.0F};
        float[] glow = {0.0F, 0.9F, 0.6F, 0.12F, 1.0F};
        Vec3[] axes = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        for (int i = 0; i < 3; i++) {
            Vec3 p = axes[i].scale(size);
            Vec3 q = axes[(i + 1) % 3];
            glowQuad(vc, pose, normal, at.subtract(p), at.add(p), q.scale(size), glow);
            glowQuad(vc, pose, normal, at.subtract(p.scale(0.45)), at.add(p.scale(0.45)), q.scale(size * 0.45), hot);
        }
    }

    /** A jagged bolt from a to b (relative to him), in layers of glow, with a couple of forks off it. */
    static void drawBolt(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, RandomSource random, float scale) {
        Matrix4f pose = poseStack.last().pose();
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = dir.cross(u).normalize();
        int n = Mth.clamp((int) (length / 4.0), 4, 48);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n;
            double jag = (i == 0 || i == n) ? 0.0 : 2.2 * scale * Math.sin(Math.PI * f) + 0.6;
            pts[i] = a.add(d.scale(f)).add(u.scale((random.nextDouble() - 0.5) * 2 * jag)).add(v.scale((random.nextDouble() - 0.5) * 2 * jag));
        }
        for (float[] layer : LAYERS) {
            VertexConsumer vc = buffers.getBuffer(layer[5] > 0.0F ? RenderType.lightning() : RenderType.debugQuads());
            float w = layer[0] * scale;
            for (int i = 0; i < n; i++) {
                quad(vc, pose, pts[i], pts[i + 1], u.scale(w), layer);
                quad(vc, pose, pts[i], pts[i + 1], v.scale(w), layer);
            }
        }
        // forks: short jagged branches off the bolt
        if (scale > 0.4F) {
            for (int k = 0; k < 4; k++) {
                int at = 1 + random.nextInt(Math.max(1, n - 1));
                Vec3 off = dir.scale(length * 0.08).add(u.scale((random.nextDouble() - 0.5) * length * 0.12))
                        .add(v.scale((random.nextDouble() - 0.5) * length * 0.12));
                drawBolt(poseStack, buffers, pts[at], pts[at].add(off), random, 0.35F);
            }
        }
    }

    static void quad(VertexConsumer vc, Matrix4f pose, Vec3 p, Vec3 q, Vec3 side, float[] c) {
        vertex(vc, pose, p.add(side), c);
        vertex(vc, pose, p.subtract(side), c);
        vertex(vc, pose, q.subtract(side), c);
        vertex(vc, pose, q.add(side), c);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, Vec3 p, float[] c) {
        vc.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(c[1], c[2], c[3], c[4]).endVertex();
    }

    /** While he fires, drawn whenever his beams are in view, not only his body. */
    @Override
    public boolean shouldRender(KingGhidorahEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, frustum, camX, camY, camZ)) {
            return true;
        }
        if (entity.getAction() != KingGhidorahEntity.ACTION_BEAM && entity.getAction() != KingGhidorahEntity.ACTION_LIFT) {
            return false;
        }
        Vec3 aim = entity.getAim();
        return frustum.isVisible(entity.getBoundingBox().minmax(new AABB(aim, aim)).inflate(8.0));
    }

    /** Brought down, he falls where he stands (not over sideways as small mobs do). */
    @Override
    protected float getDeathMaxRotation(KingGhidorahEntity animatable) {
        return 0.0F;
    }

    /**
     * Red as he's hurt, and for the first second of his fall, as any mob: not his corpse, which lies there (a minute, by
     * default) in his own gold.
     */
    @Override
    public int getPackedOverlay(KingGhidorahEntity animatable, float u, float partialTick) {
        boolean red = animatable.hurtTime > 0 || animatable.deathTime > 0 && animatable.deathTime <= 20;
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(red));
    }

    /** His eyes glowing while he lives, brighter as his beams blaze. */
    private static class EyesLayer extends GeoRenderLayer<KingGhidorahEntity> {
        private final KingGhidorahRenderer king;

        EyesLayer(KingGhidorahRenderer renderer) {
            super(renderer);
            this.king = renderer;
        }

        @Override
        public void render(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (entity.isDeadOrDying()) {
                return;
            }
            float k = entity.isFiringAny() ? 1.0F : 0.8F;
            RenderType eyes = RenderType.eyes(this.king.eyesTexture());
            this.king.eyesPass = true;
            try {
                getRenderer().reRender(model, poseStack, buffers, entity, eyes, buffers.getBuffer(eyes), partialTick,
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, k, k, k, 1.0F);
            } finally {
                this.king.eyesPass = false;
            }
        }
    }
}
