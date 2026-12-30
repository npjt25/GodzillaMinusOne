package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.Config;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import javax.annotation.Nullable;

/**
 * G-Ghidorah (GGhidorahModel). His dorsal plates glow atomic cyan (his glow texture, emissive): a slow pulse as he
 * stands; lighting up from his shoulders back through his charge; blazing as he fires; fading back through his
 * recovery. His small eyes glow. His three atomic beams, one from each mouth (where it really is in the animation) to
 * where the server has it end: each a single solid column, Godzilla's own beam (its white-hot core, its swirl of energy,
 * its flicker), its impact Godzilla's too (client.GhidorahEffects); and as he charges, light gathering in his mouths. As he
 * dies by Minus Zero's breath, cracks of atomic light spread through him (his cracks texture), brighter and brighter
 * until he blows apart.
 */
public class GGhidorahRenderer extends KingGhidorahRenderer {
    private static final ResourceLocation GLOW = GodzillaMinusOne.id("textures/entity/g_ghidorah_glow.png");
    private static final ResourceLocation CRACKS = GodzillaMinusOne.id("textures/entity/g_ghidorah_cracks.png");
    /** Soft round light (white-hot in the middle, then cyan), on black: the light in his mouths. */
    private static final ResourceLocation FLARE = GodzillaMinusOne.id("textures/entity/atomic_flare.png");
    /**
     * Each of his beams is Godzilla's own (GodzillaRenderer's bone "B"): a solid column, four square ones nested, each
     * turned about it by one of these (degrees), its light added up to white-hot; the same swirl of energy over it.
     */
    private static final double[] COLUMN_TURNS = {0.0, 177.5, -142.5, -142.5};
    /** ...and its flicker (animation.gojira.charge_zero's scale of it, a tick apart: across, up). */
    private static final float[][] COLUMN_FLICKER = {{2.04F, 1.92F}, {2.616F, 2.4F}, {2.328F, 2.16F}, {2.328F, 2.16F}, {2.616F, 2.4F}};
    /** How wide each is, as many times Minus One's (Minus Zero's: 1.5). */
    private static final float COLUMN_WIDTH = 1.25F;
    /** Half a side of the column's cube (blocks) at a scale of 1: a pixel, as big as Godzilla's drawn. */
    static final float COLUMN_HALF = GodzillaRenderer.SCALE / 16.0F;

    /** The bolts between his plates: KingGhidorahRenderer's, atomic blue. */
    private static final float[][] SPARK = {
            {2.6F, 0.1F, 0.45F, 1.0F, 0.35F, 1.0F},
            {0.95F, 0.3F, 0.8F, 1.0F, 0.85F, 0.0F},
            {0.4F, 0.8F, 1.0F, 1.0F, 0.95F, 1.0F}};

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
            return Math.max(this.plateBase * plateLeft(name), leak(name));
        }
        float x = Mth.clamp(since / 0.4F, 0.0F, 1.0F);
        float lit = x * x * (3.0F - 2.0F * x) * (0.8F + 0.12F * Mth.sin(this.plateSeconds * 7.0F)) + 0.25F * (float) Math.exp(-since * 5.0F) * x;
        return Math.max(this.plateBase, Math.min(1.0F, lit));
    }

    /** A row of them flickering, dimly, for a moment, the energy in him getting out: how much, and which. */
    private float leaking;
    private int leakingRow;
    /** How far through his death he is (0 to 1). */
    private float dying;

    private float leak(String name) {
        return this.leaking > 0.0F && row(name) == this.leakingRow ? this.leaking : 0.0F;
    }

    private static int row(String plate) {
        return plate.charAt(plate.length() - 1) - '0';
    }

    /** Dying, his plates go out one at a time, his tails' first. */
    private float plateLeft(String name) {
        if (this.dying <= 0.0F) {
            return 1.0F;
        }
        float at = name.startsWith("gplate_t") ? 0.28F + 0.045F * (6 - row(name)) : 0.55F + 0.05F * row(name);
        at += name.charAt(7) == 'l' || name.startsWith("gplate_tl") ? 0.03F : 0.0F;
        return 1.0F - 0.92F * Mth.clamp((this.dying - at) / 0.05F, 0.0F, 1.0F);
    }

    /** Where bone {@code name} was drawn, from where he is (null: it wasn't). */
    @Nullable
    private static Vec3 drawnAt(BakedGeoModel model, String name) {
        GeoBone bone = model.getBone(name).orElse(null);
        if (bone == null || !bone.isTrackingMatrices()) {
            return null;
        }
        org.joml.Vector3d at = bone.getLocalPosition();
        return new Vec3(at.x, at.y, at.z);
    }

    @Override
    public void preRender(PoseStack poseStack, KingGhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        // (where his plates are, for the sparks between them)
        for (int i = 1; i <= 7; i++) {
            model.getBone("gplate_m_" + i).ifPresent(bone -> bone.setTrackingMatrices(!isReRender));
        }
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
    }

    /** A bolt of the energy in him jumping between two of his plates. */
    private void spark(PoseStack poseStack, GGhidorahEntity g, BakedGeoModel model, MultiBufferSource buffers, float partialTick) {
        if (!g.movesFreely() || g.isBusy() || !g.motion().alive() || g.motion().habit(GGhidorahEntity.FIN_SPARK, partialTick) <= 0.0F) {
            return;
        }
        int from = 1 + g.motion().which(GGhidorahEntity.FIN_SPARK, 6);
        Vec3 a = drawnAt(model, "gplate_m_" + from);
        Vec3 b = drawnAt(model, "gplate_m_" + (from + 1));
        if (a != null && b != null) {
            Vec3 up = new Vec3(0.0, 4.0, 0.0);
            drawBolt(poseStack, buffers, a.add(up), b.add(up), RandomSource.create(g.getId() * 31L + g.tickCount / 2), 0.3F, SPARK);
        }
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
        if (Config.G_PARTICLES.get()) {
            spark(poseStack, g, model, bufferSource, partialTick);
        }
        if (g.isCharging()) {
            // blue light between his open jaws from the start of it, growing (blazing as he breathes in at Minus Zero): a
            // wide glow, the heart of it, and deep in his throat
            float k = g.mouthGlow(partialTick);
            if (k > 0.0F) {
                for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                    Vec3 mouth = g.drawnMouths[head.ordinal()];
                    if (mouth != null && !g.isSevered(head)) {
                        float flicker = 0.88F + 0.12F * Mth.sin(now * 1.7F + head.ordinal() * 2.1F);
                        Vec3 between = gape(model, g, head, mouth, 0.75);
                        flare(poseStack, bufferSource, between, (2.6F + 3.8F * k) * flicker, 0.35F + 0.65F * k);
                        flare(poseStack, bufferSource, between, (1.2F + 1.8F * k) * flicker, 0.5F + 0.5F * k);
                        flare(poseStack, bufferSource, gape(model, g, head, mouth, 0.35), (1.6F + 1.6F * k) * flicker, 0.6F + 0.4F * k);
                    }
                }
            }
            return;
        }
        if (!g.beamsOut()) {
            return;
        }
        // (bursting out over two ticks; dying out, narrower and narrower, over his breath's last five)
        float t = (float) g.getActionTicks(partialTick);
        float grow = g.isFiringAtomic() ? Mth.clamp(t / 2.0F, 0.0F, 1.0F) : 1.0F;
        if (g.isDyingAtomic()) {
            // the last of it: light bursting out of his chest, and he's gone
            float last = Mth.clamp(1.0F - (g.deathLength() - t) / 9.0F, 0.0F, 1.0F);
            if (last > 0.0F) {
                Vec3 chest = g.chest().subtract(g.position());
                flare(poseStack, bufferSource, chest, 6.0F + 34.0F * last * last, last);
                flare(poseStack, bufferSource, chest, 3.0F + 15.0F * last, last);
            }
        }
        // (more than he can hold, at the last: his beams guttering, swelling and thinning)
        float gutter = g.isFiringAtomic() && g.isUnstable() ? Mth.clamp((t / g.fireLength() - 0.8F) / 0.08F, 0.0F, 1.0F) : 0.0F;
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            Vec3 mouth = g.drawnGapes[head.ordinal()];
            if (mouth == null || !g.isFiringAtomic(head)) {
                continue;
            }
            Vec3 end = g.drawnBeamEnd(head, partialTick).subtract(origin);
            g.drawnEnds[head.ordinal()] = end;
            float fade = Mth.clamp((g.beamLength(head) - t) / 5.0F, 0.2F, 1.0F);
            float width = (float) (COLUMN_WIDTH * Config.G_BEAM_WIDTH.get()) * fade
                    * (1.0F - gutter * (0.18F + 0.18F * Mth.sin(now * 1.9F + head.ordinal() * 2.3F)));
            // (each head's flickering in its own time)
            column(poseStack, bufferSource, mouth, mouth.lerp(end, grow), width, now + head.ordinal() * 1.7F);
            flare(poseStack, bufferSource, mouth, 3.4F * width, 1.0F);
        }
    }

    /** One atomic beam from a to b (relative to him), {@code width} times as wide as Minus One's: Godzilla's, drawn as his is. */
    static void column(PoseStack poseStack, MultiBufferSource buffers, Vec3 a, Vec3 b, float width, float time) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 0.25) {
            return;
        }
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        Vec3 dir = d.normalize();
        Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = dir.cross(u).normalize();
        int tick = Mth.floor(time);
        float[] from = COLUMN_FLICKER[Math.floorMod(tick, COLUMN_FLICKER.length)];
        float[] to = COLUMN_FLICKER[Math.floorMod(tick + 1, COLUMN_FLICKER.length)];
        Vec3 across = u.scale(Mth.lerp(time - tick, from[0], to[0]) * COLUMN_HALF * width);
        Vec3 up = v.scale(Mth.lerp(time - tick, from[1], to[1]) * COLUMN_HALF * width);
        // (light alone holds no place in the picture: the clouds behind his beams, drawn after them, cut them to pieces. So
        // there's a solid white heart inside the light)
        heart(EnergyBeams.solidBlue(buffers), pose, normal, a, b, across.scale(0.97), up.scale(0.97));
        columnLayer(buffers.getBuffer(RenderType.eyes(GodzillaRenderer.BEAM_CORE)), pose, normal, a, b, across, up, 1.0F, 1.0F, 1.0F);
        columnLayer(buffers.getBuffer(RenderType.energySwirl(GodzillaRenderer.BEAM_SWIRL, (time * 0.03F) % 1.0F, (time * 0.02F) % 1.0F)),
                pose, normal, a, b, across, up, 0.3F, 0.7F, 1.0F);
    }

    private static void heart(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 a, Vec3 b, Vec3 across, Vec3 up) {
        Vec3[] corner = {across.add(up), up.subtract(across), across.add(up).scale(-1.0), across.subtract(up)};
        for (int i = 0; i < 4; i++) {
            Vec3 p = corner[i];
            Vec3 q = corner[(i + 1) % 4];
            for (Vec3 at : new Vec3[] {a.add(p), a.add(q), b.add(q), b.add(p)}) {
                vertex(vc, pose, normal, at, 0.5F, 0.5F, 1.0F, 1.0F, 1.0F);
            }
        }
        for (Vec3 end : new Vec3[] {a, b}) {
            for (Vec3 c : corner) {
                vertex(vc, pose, normal, end.add(c), 0.5F, 0.5F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    private static void columnLayer(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 a, Vec3 b, Vec3 across, Vec3 up,
                                    float red, float green, float blue) {
        for (double turn : COLUMN_TURNS) {
            Vec3[] corner = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(turn + 45.0 + 90.0 * i);
                corner[i] = across.scale(Math.sqrt(2.0) * Math.cos(angle)).add(up.scale(Math.sqrt(2.0) * Math.sin(angle)));
            }
            for (int i = 0; i < 4; i++) {
                Vec3 p = corner[i];
                Vec3 q = corner[(i + 1) % 4];
                face(vc, pose, normal, a.add(p), a.add(q), b.add(q), b.add(p), red, green, blue);
            }
            face(vc, pose, normal, b.add(corner[0]), b.add(corner[1]), b.add(corner[2]), b.add(corner[3]), red, green, blue);
            face(vc, pose, normal, a.add(corner[3]), a.add(corner[2]), a.add(corner[1]), a.add(corner[0]), red, green, blue);
        }
    }

    /** A face of it, on the same bit of the textures as Godzilla's beam's (a cube's side at 131, 51 of 256). */
    private static void face(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                             float red, float green, float blue) {
        float u0 = 131.0F / 256.0F;
        float u1 = 133.0F / 256.0F;
        float v0 = 53.0F / 256.0F;
        float v1 = 55.0F / 256.0F;
        vertex(vc, pose, normal, p0, u0, v0, red, green, blue);
        vertex(vc, pose, normal, p1, u1, v0, red, green, blue);
        vertex(vc, pose, normal, p2, u1, v1, red, green, blue);
        vertex(vc, pose, normal, p3, u0, v1, red, green, blue);
    }

    private static void vertex(VertexConsumer vc, Matrix4f pose, Matrix3f normal, Vec3 p, float u, float v, float red, float green, float blue) {
        vc.vertex(pose, (float) p.x, (float) p.y, (float) p.z).color(red, green, blue, 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** A blaze of light at a point, always facing the camera. */
    private void flare(PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, float k) {
        flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, at, size, k);
    }

    static void flare(Quaternionf camera, PoseStack poseStack, MultiBufferSource buffers, Vec3 at, float size, float k) {
        Vec3 right = new Vec3(camera.transform(new Vector3f(size, 0.0F, 0.0F)));
        Vec3 up = new Vec3(camera.transform(new Vector3f(0.0F, size, 0.0F)));
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(FLARE));
        Vec3[] corner = {at.subtract(right).subtract(up), at.add(right).subtract(up), at.add(right).add(up), at.subtract(right).add(up)};
        // (both ways round: whichever faces him who's looking)
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                int c = side == 0 ? i : 3 - i;
                vertex(vc, pose, normal, corner[c], c == 0 || c == 3 ? 0.0F : 1.0F, c < 2 ? 1.0F : 0.0F, k, k, k);
            }
        }
    }

    /** While he fires, drawn whenever his beams are in view, not only his body. */
    @Override
    public boolean shouldRender(KingGhidorahEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (super.shouldRender(entity, frustum, camX, camY, camZ)) {
            return true;
        }
        if (!(entity instanceof GGhidorahEntity g) || !g.beamsOut()) {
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
                charge = gg.clipSeconds(partialTick);
            } else if (gg.isFiringAtomic() || gg.isDyingAtomic()) {
                base = 0.9F + 0.1F * Mth.sin(now * 1.9F);
            } else if (gg.getAction() == GGhidorahEntity.ACTION_G_RECOVER) {
                base = 1.0F - Mth.clamp(gg.clipSeconds(partialTick) / 1.9F, 0.0F, 1.0F);     // (cooling, out by two seconds)
            }
            this.g.plateSeconds = charge;
            this.g.plateBase = base;
            this.g.dying = gg.isDyingAtomic() ? Mth.clamp(t / gg.deathLength(), 0.0F, 1.0F) : 0.0F;
            boolean free = gg.motion().alive() && gg.movesFreely() && !gg.isBusy();
            float leak = free ? gg.motion().habit(GGhidorahEntity.FIN_FLICKER, partialTick) : 0.0F;
            this.g.leaking = leak * (0.22F + 0.12F * gg.deterioration() / 4.0F) * (0.6F + 0.4F * Mth.sin(now * 2.9F));
            this.g.leakingRow = 1 + gg.motion().which(GGhidorahEntity.FIN_FLICKER, 7);
            if (charge > 0.0F || base > 0.01F || leak > 0.0F) {
                pass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(GLOW), partialTick, 1.0F);
            }
            if (gg.isDyingAtomic()) {
                float k = Mth.clamp((t - 10.0F) / (gg.deathLength() * 0.7F), 0.0F, 1.0F);
                k = k * (0.85F + 0.15F * Mth.sin(now * 2.7F));
                if (k > 0.01F) {
                    pass(Pass.CRACKS, poseStack, entity, model, buffers, RenderType.eyes(CRACKS), partialTick, k);
                }
            } else if (gg.deterioration() >= 3) {
                // (coming apart: the light in him showing through)
                float k = (gg.deterioration() == 4 ? 0.42F : 0.2F) * (0.75F + 0.25F * Mth.sin(now * 0.13F));
                pass(Pass.CRACKS, poseStack, entity, model, buffers, RenderType.eyes(CRACKS), partialTick, k);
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
