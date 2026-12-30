package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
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
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Ghidorah (entity.GhidorahEntity), drawn 43.6 blocks tall standing (RENDER_SCALE): banked into its turns and pitched
 * as it climbs and dives (about its middle, not its feet); its lightning from its mouth (bone mouth, where the
 * animation has it) to where it strikes, one of King Ghidorah's gravity beams (EnergyBeams.gold); in its entrance, its meteor's
 * seams and leading edge glowing (the glow texture, emissive), and lightning flickering in its jaws as it roars; and
 * the flash over its wings and neck when lightning strikes its corpse.
 */
public class GhidorahRenderer extends GeoEntityRenderer<GhidorahEntity> {
    private static final ResourceLocation GLOW = GodzillaMinusOne.id("textures/entity/ghidorah_glow.png");
    private static final ResourceLocation SKIN = GodzillaMinusOne.id("textures/entity/ghidorah.png");
    /** How wide its lightning is, as many times Godzilla Minus One's breath (King Ghidorah's three beams: 1.2 each). */
    private static final float LIGHTNING_WIDTH = 1.0F;
    /** How long (ticks) the flash over its corpse lasts after each strike. */
    private static final int FLASH_TICKS = 12;
    /** The height of its middle above its feet, in its model's units over 16 (what it banks and pitches about). */
    private static final float PIVOT = 1.6F;

    private enum Pass { MODEL, GLOW, FLASH }

    private Pass pass = Pass.MODEL;
    /** Its corpse as it turns into King Ghidorah (its ritual, when he's what rises): drawn by this instead. */
    private final GhidorahTransformationRenderer transformation;

    public GhidorahRenderer(EntityRendererProvider.Context context) {
        super(context, new GhidorahModel());
        withScale(GhidorahEntity.RENDER_SCALE);
        this.shadowRadius = 12.0F;
        addRenderLayer(new Layer(this));
        this.transformation = new GhidorahTransformationRenderer(context);
    }

    /** What draws its corpse as it turns into King Ghidorah. */
    public GhidorahTransformationRenderer transformation() {
        return this.transformation;
    }

    @Override
    public void render(GhidorahEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        EmilyUnbuilt.drew(entity);
        if (entity.isTransforming() && TransformationClip.get() != null) {
            this.transformation.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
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
    public void preRender(PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        // (where its mouth is kept from its own pass only: the glow pass draws it again inside its scaled pose, which
        // would leave its mouth's place 1/RENDER_SCALE of where it is)
        for (String name : THROAT) {
            model.getBone(name).ifPresent(bone -> bone.setTrackingMatrices(!isReRender));
        }
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
        this.detail.measure(poseStack, isReRender);
    }

    @Override
    protected void applyRotations(GhidorahEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick);
        float roll = entity.getRoll();
        float pitch = entity.getFlightPitch();
        if (roll != 0.0F || pitch != 0.0F) {
            // (the model faces -z here, its right along +x: a negative turn about z drops its right wing, a negative
            // turn about x its nose)
            poseStack.translate(0.0F, PIVOT, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));
            poseStack.translate(0.0F, -PIVOT, 0.0F);
        }
    }

    @Override
    public void renderFinal(PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                            VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        super.renderFinal(poseStack, entity, model, bufferSource, buffer, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        GeoBone bone = model.getBone("mouth").orElse(null);
        if (bone == null) {
            return;
        }
        Vector3d local = bone.getLocalPosition();
        Vec3 mouth = new Vec3(local.x, local.y, local.z);
        entity.drawnMouth = mouth;
        entity.drawnYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        entity.drawnAge = entity.actionAge() + partialTick;
        Vec3 origin = new Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()), Mth.lerp(partialTick, entity.yo, entity.getY()),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
        if (entity.isFiring()) {
            Vec3 end = entity.getBeamEnd().subtract(origin);
            int ticks = entity.actionAge() - GhidorahEntity.LIGHTNING_FIRE_TICK;
            float grow = Mth.clamp((ticks + partialTick) / 3.0F, 0.0F, 1.0F);
            Vec3 to = mouth.lerp(end, grow);
            float flicker = 0.85F + 0.15F * Mth.sin((entity.tickCount + partialTick) * 2.1F);
            // King Ghidorah's own golden beam, lightning crackling round it (struck anew every other tick)
            float time = entity.level().getGameTime() % 24000L + partialTick;
            float fade = Mth.clamp((GhidorahEntity.LIGHTNING_FIRE_TICKS - ticks - partialTick) / 4.0F, 0.15F, 1.0F);
            long seed = entity.getId() * 31L + entity.level().getGameTime() / 2L;
            EnergyBeams beam = new EnergyBeams(poseStack, bufferSource, origin);
            beam.gold(mouth, to, LIGHTNING_WIDTH * fade, time, seed);
            if (grow >= 1.0F && entity.getBeamStrike().struck()) {
                beam.goldStrike(to, 8.0F * fade * flicker, seed);
            }
        }
        crackle(poseStack, entity, model, bufferSource, mouth);
        int age = entity.phaseAge(partialTick);
        if (entity.getPhase() == GhidorahEntity.Phase.ENTRANCE && age >= GhidorahEntity.ENTRANCE_FLICKER_FROM && age < GhidorahEntity.ENTRANCE_FLICKER_TO) {
            // lightning flickering in its jaws as it roars
            RandomSource random = RandomSource.create(entity.getId() * 17L + entity.tickCount);
            for (int k = 0; k < 4; k++) {
                Vec3 off = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.6, random.nextDouble() - 0.5).scale(9.0);
                KingGhidorahRenderer.drawBolt(poseStack, bufferSource, mouth, mouth.add(off), random, 0.25F);
            }
        }
    }

    /** From its chest up its neck to its mouth: the way its lightning goes before it's out. */
    private static final String[] THROAT = {"neck_2", "neck_4", "neck_6", "neck_8", "mouth"};

    /** Its lightning on its way up its neck, before it fires; and what's left of it flickering round its mouth after. */
    private static void crackle(PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, MultiBufferSource bufferSource, Vec3 mouth) {
        RandomSource random = RandomSource.create(entity.getId() * 17L + entity.level().getGameTime() / 2L);
        int age = entity.actionAge();
        if (entity.getAction() == GhidorahEntity.ACTION_LIGHTNING && age > 1 && age < GhidorahEntity.LIGHTNING_FIRE_TICK) {
            int at = Math.min(THROAT.length - 1, age * THROAT.length / GhidorahEntity.LIGHTNING_FIRE_TICK);
            for (int i = Math.max(0, at - 1); i <= at; i++) {
                Vector3d p = model.getBone(THROAT[i]).map(GeoBone::getLocalPosition).orElse(null);
                if (p != null) {
                    Vec3 from = new Vec3(p.x, p.y, p.z);
                    for (int k = 0; k < 2; k++) {
                        KingGhidorahRenderer.drawBolt(poseStack, bufferSource, from, from.add(anywhere(random, 9.0)), random, 0.22F);
                    }
                }
            }
        }
        float since = entity.sinceFired(0.0F);
        if (since > 0.0F && since < 50.0F && !entity.isFiring() && random.nextFloat() > since / 50.0F) {
            KingGhidorahRenderer.drawBolt(poseStack, bufferSource, mouth, mouth.add(anywhere(random, 6.0)), random, 0.16F);
        }
    }

    private static Vec3 anywhere(RandomSource random, double size) {
        return new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(size);
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        if (this.pass == Pass.FLASH && !flashes(bone.getName())) {
            return;
        }
        if (this.pass == Pass.GLOW && !glows(bone.getName())) {
            return;     // (the glow texture's clear there: not drawn twice for nothing)
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** What its glow texture lights: its eyes (on its head) and its meteor. */
    private static boolean glows(String bone) {
        return bone.equals("eyes") || bone.startsWith("meteor_");
    }

    /** What the flash over its corpse lights: its wings (membranes and all) and its neck and head. */
    private static boolean flashes(String bone) {
        return bone.startsWith("wing_") || bone.startsWith("neck_") || bone.equals("head") || bone.equals("eyes") || bone.equals("jaw");
    }

    /** Wherever its lightning reaches, drawn (not only when its body's in view). */
    @Override
    public boolean shouldRender(GhidorahEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (entity.inEntrance()) {
            return true;      // (its meteor comes down from far off)
        }
        if (entity.isTransforming()) {
            // (King Ghidorah's wings and necks reach well beyond its corpse's box)
            return frustum.isVisible(entity.getBoundingBox().inflate(85.0, 75.0, 85.0));
        }
        if (super.shouldRender(entity, frustum, camX, camY, camZ)) {
            return true;
        }
        if (!entity.isFiring()) {
            return false;
        }
        Vec3 end = entity.getBeamEnd();
        return frustum.isVisible(entity.getBoundingBox().minmax(new AABB(end, end)).inflate(8.0));
    }

    @Override
    protected float getDeathMaxRotation(GhidorahEntity animatable) {
        return 0.0F;
    }

    /** Red as it's hurt; its corpse not (it lies there through its ritual). */
    @Override
    public int getPackedOverlay(GhidorahEntity animatable, float u, float partialTick) {
        boolean red = animatable.hurtTime > 0 && !animatable.isDeadOrDying();
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(red));
    }

    /** Its glowing parts: its eyes, the meteor's seams and leading edge (its entrance), the flash over its corpse. */
    private static class Layer extends GeoRenderLayer<GhidorahEntity> {
        private final GhidorahRenderer renderer;

        Layer(GhidorahRenderer renderer) {
            super(renderer);
            this.renderer = renderer;
        }

        @Override
        public void render(PoseStack poseStack, GhidorahEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            // (the glow texture lights only its meteor, shown in its entrance, and its eyes: those glow while it lives)
            if (entity.inEntrance() || !entity.isDeadOrDying()) {
                pass(Pass.GLOW, poseStack, entity, model, buffers, RenderType.eyes(GLOW), partialTick, 1.0F, 1.0F, 1.0F);
            }
            int flash = entity.flashAge();
            if (entity.isDeadOrDying() && flash >= 0 && flash < FLASH_TICKS) {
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
