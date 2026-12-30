package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.entity.BeamPath;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.RivalScene;
import com.npjt25.godzillaminusone.entity.RivalSceneScript;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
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
import org.joml.Matrix4f;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * King Ghidorah (entity.KingGhidorahEntity): his model, drawn as tall as Godzilla Minus Zero, and his beams, from each
 * firing head's mouth (bone mouth_c / _r / _l, where it really is in the animation) to where it strikes (EnergyBeams): his
 * gravity beams, Godzilla's own beam in gold with lightning crackling round it; his anti-gravity beams, wisps of blue
 * light twisting round each other. (The world round them is lit up by the server: light along the beams,
 * KingGhidorahEntity.lightBeams.) {@link #drawBolt} is the lightning flickering in Ghidorah's jaws (GhidorahRenderer).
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
        EmilyUnbuilt.drew(entity);
        if (entity.stormScript().unseen() || entity.stormScript().heldBack()) {
            return;         // (his storm's still gathering: he's not to be seen till it's thick enough to hide him)
        }
        float hidden = com.npjt25.godzillaminusone.client.StormClient.hides(entity.getPosition(partialTick).add(0.0, 30.0, 0.0));
        if (hidden > 0.0F) {
            // (in the clouds: little light gets to him)
            packedLight = LightTexture.pack(LightTexture.block(packedLight), Math.round(LightTexture.sky(packedLight) * (1.0F - 0.7F * hidden)));
        }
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
        float roll = entity.scene().on() ? 0.0F : entity.flightBank(partialTick);
        if (roll != 0.0F) {
            // banked into his turn, flying (the model faces -z here, his right along +x: a negative turn about z drops
            // his right wing), about his middle
            poseStack.translate(0.0F, KingGhidorahEntity.BANK_PIVOT, 0.0F);
            poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-roll));
            poseStack.translate(0.0F, -KingGhidorahEntity.BANK_PIVOT, 0.0F);
        }
    }

    private final FarDetail detail = new FarDetail();

    @Override
    public void renderCube(PoseStack poseStack, GeoCube cube, VertexConsumer buffer, int packedLight, int packedOverlay,
                           float red, float green, float blue, float alpha) {
        if (!this.detail.drops(cube)) {
            super.renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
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
        this.detail.measure(poseStack, isReRender);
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
            if (entity.scene().scene() != null) {
                renderSceneBeam(entity, entity.scene().scene(), head, gape, origin, poseStack, bufferSource, partialTick);
            }
            if (!entity.isFiring(head)) {
                continue;
            }
            BeamPath.Strike strike = entity.beamStrike(head, origin.add(mouth), entity.getAim());
            Vec3 end = strike.at().subtract(origin);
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
            if (grow >= 1.0F && strike.struck()) {
                beams.goldStrike(to, 9.0F * fade * (0.88F + 0.12F * Mth.sin(time * 2.3F + head.ordinal() * 1.7F)), seed);
            }
        }
    }

    /** Point blank, holding Godzilla Minus Zero at the end of their first round: his right head's gravity beam into his chest, then his middle one's into his throat. */
    private void renderSceneBeam(KingGhidorahEntity entity, RivalScene scene, KingGhidorahEntity.Head head, Vec3 gape, Vec3 origin, PoseStack poseStack,
                                 MultiBufferSource buffers, float partialTick) {
        boolean first = head == KingGhidorahEntity.Head.RIGHT;
        if (scene.kind() != RivalSceneScript.Kind.ROUND_ONE || head == KingGhidorahEntity.Head.LEFT) {
            return;
        }
        double n = scene.n(entity.level(), partialTick);
        double t = n - (first ? RivalSceneScript.FIRST_BEAM : RivalSceneScript.SECOND_BEAM);
        if (t < 0.0 || t >= RivalSceneScript.BEAM_FOR) {
            return;
        }
        Vec3 to = scene.on(n, false, first ? "chest" : "throat").subtract(origin);
        float fade = (float) (1.0 - 0.8 * TakaoBattle.ramp(t, RivalSceneScript.BEAM_FOR - 5, RivalSceneScript.BEAM_FOR));
        long seed = entity.getId() * 31L + head.ordinal() * 7919L + (long) n / 2L;
        EnergyBeams beams = new EnergyBeams(poseStack, buffers, origin);
        beams.gold(gape, to, 1.5F * fade, (float) n, seed);
        beams.goldStrike(to, 11.0F * fade, seed);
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

    /** A jagged bolt from a to b (relative to him), in layers of glow, with a couple of forks off it. */
    static void drawBolt(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, RandomSource random, float scale) {
        drawBolt(poseStack, buffers, a, b, random, scale, LAYERS);
    }

    /** ...in other colours. */
    static void drawBolt(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, RandomSource random, float scale, float[][] layers) {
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
        for (float[] layer : layers) {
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
                drawBolt(poseStack, buffers, pts[at], pts[at].add(off), random, 0.35F, layers);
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
        Vec3 end = entity.beamEnd(KingGhidorahEntity.Head.MIDDLE, entity.beamMouth(KingGhidorahEntity.Head.MIDDLE), entity.getAim());
        return frustum.isVisible(entity.getBoundingBox().minmax(new AABB(end, end)).inflate(8.0));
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
            RivalScene scene = entity.scene().scene();
            if (scene != null && scene.kind() == RivalSceneScript.Kind.FIRST_CONTACT) {
                // (Godzilla's breath going by him: its light on his scales, brightest as it's nearest)
                double n = scene.n(entity.level(), partialTick);
                float lit = (float) (TakaoBattle.ramp(n, RivalSceneScript.FIRE, RivalSceneScript.NEAR_MISS) * (1.0 - TakaoBattle.ramp(n, RivalSceneScript.THIN, RivalSceneScript.SPENT))
                        * (0.45 + 0.55 * Math.exp(-Math.abs(n - RivalSceneScript.NEAR_MISS) / 7.0)));
                if (lit > 0.01F) {
                    RenderType blue = RenderType.eyes(this.king.getTextureLocation(entity));
                    getRenderer().reRender(model, poseStack, buffers, entity, blue, buffers.getBuffer(blue), partialTick,
                            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0.10F * lit, 0.42F * lit, 0.95F * lit, 1.0F);
                }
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
