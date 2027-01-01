package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.RivalScene;
import com.npjt25.godzillaminusone.entity.RivalSceneScript;
import com.npjt25.godzillaminusone.entity.SeaBreath;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.entity.TakaoEncounterController;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPlan;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.Map;
import java.util.Set;

/**
 * Renders Godzilla (GojiDraw's add-on model and textures, unchanged) in these passes:
 * <ol>
 *   <li>the model (cut-out),</li>
 *   <li>the glowing eyes,</li>
 *   <li>after the atomic breath, the burns round his mouth (head, jaw and upper neck only): raw, blistered flesh
 *       that closes up as it heals (godzilla_burns.png's alpha is the order it heals in: fading the pass cuts
 *       away its rim first), and glows hot for the first seconds,</li>
 *   <li>while charging, the dorsal plates lighting up blue one after another, from the tail tip to the neck, at the
 *       moment the charge animation punches each of them up,</li>
 *   <li>the atomic breath: bone "B", which the charge animation stretches into the beam, drawn as glowing energy.</li>
 * </ol>
 * His upper jaw (the head's snout and upper teeth) is left out while it's blown off (a naval mine set off in his
 * mouth: GodzillaEntity#mouthMineBlast), the wound raw (the burns pass), and grows back from where it broke. Where his
 * mouth is drawn (the head's "Y" locator) is handed to him, for the mine held in it (NavalMineRenderer).
 * The add-on draws him at 6.1x (about 35 blocks tall); here he is scaled up evenly, 7.83x, to stand 10 blocks
 * taller: about 45 blocks tall, 22 wide and 76 long, tail and dorsal plates included.
 */
public class GodzillaRenderer extends GeoEntityRenderer<GodzillaEntity> {
    public static final float SCALE = 7.83F;

    private static final ResourceLocation EYES = GodzillaMinusOne.id("textures/entity/godzilla_glow.png");
    private static final ResourceLocation PLATE_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_charged_glow.png");
    /** The inside of his mouth (tools/godzilla_mouth_glow.py), lit as he breathes in and while he fires. */
    private static final ResourceLocation MOUTH_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_mouth_glow.png");
    private static final Set<String> MOUTH_BONES = Set.of("Head", "Jew");
    /** Charge animation seconds: the in-breath begins (jaw opening), and the beam appears (tools/edit_animations.py). */
    private static final float INHALE_START = 10.42F;
    protected static final float FIRE = 14.92F;
    static final ResourceLocation BEAM_CORE = GodzillaMinusOne.id("textures/entity/godzilla_beam.png");
    static final ResourceLocation BEAM_SWIRL = new ResourceLocation("textures/entity/creeper/creeper_armor.png");
    private static final ResourceLocation BURNS = GodzillaMinusOne.id("textures/entity/godzilla_burns.png");
    private static final ResourceLocation BURNS_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_burns_glow.png");
    /** Burnt black by the Takao blowing up on him, healing in the order its alpha has; and what's still glowing (tools/make_charred.py). */
    private static final ResourceLocation CHARRED = GodzillaMinusOne.id("textures/entity/godzilla_charred.png");
    private static final ResourceLocation CHARRED_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_charred_glow.png");
    private static final String BEAM_BONE = "B";
    /** The plate at the tip of his tail (Minus Zero's tail strike: punched up and glowing). */
    private static final String TAIL_TIP_BONE = "T22";
    /**
     * Its glow, drawn over itself (additive): {across, up, along} size, as many times the plate's own, and {red, green,
     * blue}: twice at its own size, white-hot, then ever bigger and bluer.
     */
    private static final float[][] TAIL_HALO = {
            {1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F}, {1.0F, 1.0F, 1.0F, 0.8F, 0.95F, 1.0F},
            {2.6F, 1.18F, 1.18F, 0.45F, 0.8F, 1.0F}, {4.5F, 1.4F, 1.4F, 0.3F, 0.6F, 1.0F}, {7.0F, 1.7F, 1.7F, 0.15F, 0.35F, 0.9F}};
    private static final Set<String> BURN_BONES = Set.of("Head", "Jew", "neck2");
    /** The bone his upper jaw is part of, and the locator at his mouth (between his jaws). */
    private static final String HEAD_BONE = "Head";
    private static final String MOUTH_BONE = "Y";
    /**
     * His upper jaw: the head's cubes this far forward (model pixels, z; his face is towards -z), before they're turned:
     * the snout and upper teeth, forward of his eyes. It grows back from the point {@link #JAW_ROOT} (pixels).
     */
    private static final float UPPER_JAW_Z = -30.0F;
    private static final float[] JAW_ROOT = {0.0F, 73.5F, -30.0F};
    /** Seconds the burnt flesh keeps glowing hot. */
    private static final float BURN_HEAT_SECONDS = 8.0F;

    /** Dorsal plate bones and the time (s into the charge animation) each one is punched up. */
    protected static final Map<String, Float> PLATE_TIMES = Map.ofEntries(
            Map.entry("T22", 0.08F), Map.entry("T21", 0.17F), Map.entry("T20", 0.25F), Map.entry("T19", 3.29F),
            Map.entry("T18", 4.38F), Map.entry("T17", 5.12F), Map.entry("T16", 5.58F), Map.entry("T15", 6.0F),
            Map.entry("T12", 6.29F), Map.entry("T13", 6.29F), Map.entry("T14", 6.29F),
            Map.entry("T7", 6.67F), Map.entry("T8", 6.67F), Map.entry("T9", 6.67F),
            Map.entry("T4", 7.21F), Map.entry("T5", 7.21F), Map.entry("T6", 7.21F),
            Map.entry("T", 7.88F), Map.entry("T2", 7.88F), Map.entry("T3", 7.88F),
            Map.entry("T10", 8.54F), Map.entry("T11", 8.54F));

    private enum Pass {
        MODEL, EYES, BURNS, PLATES, SIDES, MOUTH, BEAM, TAIL_TIP, INTIMIDATION_PLATES, RIM, SCARS
    }

    private Pass pass = Pass.MODEL;
    /** The PLATES pass, in his first meeting with King Ghidorah: its tick (each plate lit from its own: RivalSceneScript#lit); NaN: any other time. */
    private double sceneTick = Double.NaN;
    /** ...in his breath at the surface of the sea: its tick (SeaBreath#glow); NaN: any other time. */
    private double seaTick = Double.NaN;
    /** How much of his upper jaw is drawn this frame (1: whole; GodzillaEntity#upperJaw). */
    private float upperJaw = 1.0F;
    private final Map<GeoCube, Boolean> upperJawCubes = new java.util.IdentityHashMap<>();
    /** This frame: his mouth's locator, from where he's drawn (blocks), or null. */
    @org.jetbrains.annotations.Nullable
    private org.joml.Vector3d mouthLocal;
    /** The SCARS pass: how many of King Ghidorah's bites have scarred him (Minus Zero). */
    private int scars;
    /** The TAIL_TIP pass's size (across, up, along his tail), as many times the plate's own. */
    private float[] tipHalo = {1.0F, 1.0F, 1.0F};
    private float chargeSeconds;
    private float coolingFade;
    /** This frame: whether his charge is Minus Zero's Full Power breath (every plate lit, one beam). */
    protected boolean fullPower;
    /** This frame: whether his charge is 0.1.0's (GodzillaEntity.STYLE_LEGACY_CHARGE: Minus Zero's has another). */
    protected boolean legacyCharge;

    public GodzillaRenderer(EntityRendererProvider.Context context) {
        this(context, new GodzillaModel());
    }

    /** With {@code model} (Minus Zero's: client.render.GodzillaMinusZeroModel). */
    protected GodzillaRenderer(EntityRendererProvider.Context context, GodzillaModel model) {
        super(context, model);
        withScale(SCALE);
        this.shadowRadius = 8.0F;
        addRenderLayer(new GlowLayer(this));
        addRenderLayer(new BeamLayer(this));
    }

    /** Ticks he takes to come out of his whip into how he'd be drawn without it (if there's any difference left). */
    private static final double WHIP_OUT_TICKS = 6.0;
    /** This frame: which way his whip has him turned (or is letting him go from), or NaN. */
    private float drawYaw = Float.NaN;

    @Override
    public void render(GodzillaEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        EmilyUnbuilt.drew(entity);
        this.upperJaw = entity.upperJaw(partialTick);
        getGeoModel().getBone(MOUTH_BONE).ifPresent(bone -> bone.setTrackingMatrices(true));
        this.mouthLocal = null;
        // in his tail whip, drawn where it has him (turning about the foot he pivots on), from its own clock; eased into it
        // over its lead-in from how he was drawn before it, and out of it from how it left him
        double x = Mth.lerp(partialTick, entity.xo, entity.getX());
        double z = Mth.lerp(partialTick, entity.zo, entity.getZ());
        float yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        double now = entity.level().getGameTime() + (double) partialTick;
        double drawX = x;
        double drawZ = z;
        float drawYaw = yaw;
        boolean turned = false;
        GodzillaEntity.WhipDrawn drawn = entity.whipDrawn;
        net.minecraft.world.phys.Vec3 whipAt = entity.tailWhipOrigin(partialTick, 0.0);
        if (whipAt != null) {
            drawX = whipAt.x;
            drawZ = whipAt.z;
            drawYaw = entity.tailWhipYaw(partialTick);
            float k = entity.tailWhipLeadIn(partialTick);
            if (k < 1.0F && !Double.isNaN(drawn.x) && Math.abs(drawn.x - drawX) + Math.abs(drawn.z - drawZ) < 16.0) {
                k = k * k * (3.0F - 2.0F * k);
                drawX = Mth.lerp(k, drawn.x, drawX);
                drawZ = Mth.lerp(k, drawn.z, drawZ);
                drawYaw = Mth.rotLerp(k, drawn.yaw, drawYaw);
            }
            drawn.whipX = drawX;
            drawn.whipZ = drawZ;
            drawn.whipYaw = drawYaw;
            drawn.whipAt = now;
            turned = true;
        } else {
            double since = now - drawn.whipAt;
            if (drawn.whipAt >= 0.0 && since >= 0.0 && since < WHIP_OUT_TICKS
                    && Math.abs(drawn.whipX - x) + Math.abs(drawn.whipZ - z) < 24.0) {
                float k = (float) (since / WHIP_OUT_TICKS);
                k = k * k * (3.0F - 2.0F * k);
                drawX = Mth.lerp(k, drawn.whipX, x);
                drawZ = Mth.lerp(k, drawn.whipZ, z);
                drawYaw = Mth.rotLerp(k, drawn.whipYaw, yaw);
                turned = true;
            }
            drawn.x = drawX;
            drawn.z = drawZ;
            drawn.yaw = drawYaw;
        }
        TakaoEncounterPlan.Him battle = entity.battleView(partialTick);
        double lift = 0.0;
        if (battle != null) {
            // (in his battle with the Takao, exactly where it has him: his hands are on her)
            drawX = battle.origin().x;
            drawZ = battle.origin().z;
            lift = battle.origin().y - Mth.lerp(partialTick, entity.yo, entity.getY());
            drawYaw = battle.yaw();
            turned = true;
        }
        this.drawYaw = turned ? drawYaw : Float.NaN;
        poseStack.pushPose();
        if (turned) {
            poseStack.translate(drawX - x, lift, drawZ - z);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        if (battle != null) {
            renderBreathUnderHer(battle, poseStack, bufferSource, (float) (now % 100000.0));
        }
        if (entity.isSeaBreathing()) {
            renderSeaBeam(entity, poseStack, bufferSource, partialTick);
        }
        if (entity instanceof GodzillaMinusZeroEntity zero && zero.scene().scene() != null) {
            renderSceneBeam(zero, zero.scene().scene(), poseStack, bufferSource, partialTick);
        }
        poseStack.popPose();
        this.drawYaw = Float.NaN;
        this.upperJaw = 1.0F;
        // where his mouth was just drawn (relative to where he's drawn), for a mine held in it
        org.joml.Vector3d local = this.mouthLocal;
        if (local != null) {
            entity.setDrawnMouth(new net.minecraft.world.phys.Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()) + local.x,
                    Mth.lerp(partialTick, entity.yo, entity.getY()) + local.y, Mth.lerp(partialTick, entity.zo, entity.getZ()) + local.z));
        }
    }

    /** His breath from the bottom of the sea, straight up through the Takao: how far up it goes above the water, and how long it's there (script ticks). */
    private static final double UP_THROUGH_HER = 420.0;
    private static final double BREATH_FROM = 1340.0;
    private static final double BREATH_TILL = 1362.0;

    private void renderBreathUnderHer(TakaoEncounterPlan.Him battle, PoseStack poseStack, MultiBufferSource buffers, float time) {
        double n = battle.n();
        if (n < BREATH_FROM || n >= BREATH_TILL) {
            return;
        }
        net.minecraft.world.phys.Vec3 mouth = battle.at("throat").add(battle.at("snout")).scale(0.5).subtract(battle.origin());
        // (from his mouth to the sky in four ticks: it's through her before she goes up)
        double far = (UP_THROUGH_HER - mouth.y) * Mth.clamp((n - BREATH_FROM) / 4.0, 0.0, 1.0);
        float width = 1.9F * (float) Mth.clamp((BREATH_TILL - n) / 8.0, 0.0, 1.0);
        GGhidorahRenderer.column(poseStack, buffers, mouth, mouth.add(0.0, far, 0.0), width, time);
        GGhidorahRenderer.flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, mouth, 7.0F * width, 1.0F);
    }

    /** How wide his beam is as he and King Ghidorah first meet (as many times Minus One's breath). */
    private static final float SCENE_BEAM = 1.9F;
    /** ...and how wide his breath out of the sea is. */
    private static final float SEA_BEAM = 1.5F;

    /**
     * His one breath as he and King Ghidorah first meet: from his mouth, wherever that is, along the line it's had since he let it
     * go (King Ghidorah dodges it: it doesn't go after him), ever thinner at its end.
     */
    private void renderSceneBeam(GodzillaMinusZeroEntity zero, RivalScene scene, PoseStack poseStack, MultiBufferSource buffers, float partialTick) {
        double n = scene.n(zero.level(), partialTick);
        net.minecraft.world.phys.Vec3 end = scene.beamEnd(n);
        if (end == null) {
            return;
        }
        net.minecraft.world.phys.Vec3 at = zero.getPosition(partialTick);
        net.minecraft.world.phys.Vec3 mouth = zero.scene().at("upper", partialTick).add(zero.scene().at("lower", partialTick)).scale(0.5).subtract(at);
        float width = SCENE_BEAM * (float) (1.0 - 0.85 * TakaoBattle.ramp(n, RivalSceneScript.THIN, RivalSceneScript.SPENT));
        GGhidorahRenderer.column(poseStack, buffers, mouth, end.subtract(at), width, (float) (n % 100000.0));
        new EnergyBeams(poseStack, buffers, at).glow(mouth, end.subtract(at), (float) (3.4 * GGhidorahRenderer.COLUMN_HALF * width));
        GGhidorahRenderer.flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, end.subtract(at), 4.0F * width, 1.0F);
        GGhidorahRenderer.flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, mouth, 5.5F * width, 1.0F);
    }

    /** His breath at the surface of the sea: from his open mouth, wherever that is, to whatever stops it; out in three ticks, thinning to nothing at its end. */
    private void renderSeaBeam(GodzillaEntity entity, PoseStack poseStack, MultiBufferSource buffers, float partialTick) {
        double n = entity.seaTick(partialTick);
        if (n < SeaBreath.FIRE || n >= SeaBreath.STOP) {
            return;
        }
        net.minecraft.world.phys.Vec3 at = entity.getPosition(partialTick);
        net.minecraft.world.phys.Vec3[] line = entity.seaBeam(partialTick);
        net.minecraft.world.phys.Vec3 mouth = line[0].subtract(at);
        net.minecraft.world.phys.Vec3 end = mouth.add(line[1].subtract(line[0]).scale(entity.getBeamReach(partialTick) * Mth.clamp((n - SeaBreath.FIRE + 0.5) / 3.0, 0.0, 1.0)));
        float width = SEA_BEAM * (float) Mth.clamp((SeaBreath.STOP - n) / 5.0, 0.0, 1.0);
        // (from back in his throat, its square end out of sight)
        GGhidorahRenderer.column(poseStack, buffers, mouth.subtract(end.subtract(mouth).normalize().scale(3.0)), end, width, (float) (n % 100000.0));
        new EnergyBeams(poseStack, buffers, at).glow(mouth, end, (float) (4.5 * GGhidorahRenderer.COLUMN_HALF * width));
        // (and its start, in the film, a ball of light as big as his head)
        net.minecraft.world.phys.Vec3 before = mouth.add(end.subtract(mouth).normalize().scale(1.5));
        GGhidorahRenderer.flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, before, 9.0F * width, 1.0F);
        GGhidorahRenderer.flare(this.entityRenderDispatcher.cameraOrientation(), poseStack, buffers, before, 4.0F * width, 1.0F);
    }

    /**
     * His plates in it, each from its own tick, from the tip of his tail to his neck: bluer at first and nearly white as he
     * fires; his throat and mouth from his in-breath on; all of it dying out of him after.
     */
    private void renderSeaGlow(GodzillaEntity entity, PoseStack poseStack, BakedGeoModel model, MultiBufferSource buffers, float partialTick) {
        double n = entity.seaTick(partialTick);
        float hot = (float) TakaoBattle.ramp(n, 170.0, SeaBreath.FIRE);
        RenderType plates = RenderType.eyes(plateGlow());
        this.seaTick = n;
        try {
            renderPass(Pass.PLATES, poseStack, entity, model, buffers, plates, partialTick, Mth.lerp(hot, 0.7F, 1.0F), Mth.lerp(hot, 0.85F, 1.0F), 1.0F);
            if (hot > 0.01F) {
                renderPass(Pass.PLATES, poseStack, entity, model, buffers, plates, partialTick, 0.35F * hot, 0.75F * hot, hot);
            }
        } finally {
            this.seaTick = Double.NaN;
        }
        float mouth = (float) (TakaoBattle.ramp(n, SeaBreath.INHALES, SeaBreath.FIRE) * (1.0 - TakaoBattle.ramp(n, SeaBreath.STOP, SeaBreath.STOP + 24)))
                * (0.94F + 0.06F * Mth.sin((float) n * 0.9F));
        for (float left = 2.2F * mouth; left > 0.01F; left -= 1.0F) {
            float k = Math.min(1.0F, left);
            renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick, k, k, k);
        }
    }

    /** His breath as he and King Ghidorah first meet is drawn whichever of it's in view, not only he. */
    @Override
    public boolean shouldRender(GodzillaEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double camX, double camY, double camZ) {
        return super.shouldRender(entity, frustum, camX, camY, camZ) || entity.isSeaBreathing() && entity.isBeamOn() || entity instanceof GodzillaMinusZeroEntity zero && zero.scene().scene() != null
                && zero.scene().scene().beamEnd(zero.scene().scene().n(zero.level())) != null;
    }

    /** In his tail whip, turned as it turns him (entity.TailWhip), between ticks too. */
    @Override
    protected void applyRotations(GodzillaEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(entity, poseStack, ageInTicks, Float.isNaN(this.drawYaw) ? rotationYaw : this.drawYaw, partialTick);
    }

    /**
     * Where his mouth's locator is, from the model's own pass (not a glow layer's, which GeckoLib draws inside the
     * model's scaling, so its tracked places come out at the model's own size, not his).
     */
    @Override
    public void renderRecursively(PoseStack poseStack, GodzillaEntity animatable, GeoBone bone, RenderType renderType, MultiBufferSource bufferSource,
                                  VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
        if (!isReRender && MOUTH_BONE.equals(bone.getName()) && bone.isTrackingMatrices()) {
            this.mouthLocal = new org.joml.Vector3d(bone.getLocalPosition());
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
    public void preRender(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource bufferSource,
                          VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        super.preRender(poseStack, entity, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay,
                red, green, blue, alpha);
        this.detail.measure(poseStack, isReRender);
    }

    /** A bone's cubes; the head's without its upper jaw while that's blown off (or growing back from where it broke). */
    private void renderCubes(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                             float red, float green, float blue, float alpha) {
        if (this.upperJaw >= 1.0F || !HEAD_BONE.equals(bone.getName()) || bone.isHidden()) {
            super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            return;
        }
        for (GeoCube cube : bone.getCubes()) {
            boolean jaw = this.upperJawCubes.computeIfAbsent(cube, GodzillaRenderer::isUpperJaw);
            if (jaw && this.upperJaw <= 0.0F) {
                continue;
            }
            poseStack.pushPose();
            if (jaw) {
                float x = JAW_ROOT[0] / 16.0F, y = JAW_ROOT[1] / 16.0F, z = JAW_ROOT[2] / 16.0F;
                poseStack.translate(x, y, z);
                poseStack.scale(this.upperJaw, this.upperJaw, this.upperJaw);
                poseStack.translate(-x, -y, -z);
            }
            renderCube(poseStack, cube, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            poseStack.popPose();
        }
    }

    /** Whether a cube of his head is part of his upper jaw: forward of {@link #UPPER_JAW_Z} (its middle, before it's turned). */
    private static boolean isUpperJaw(GeoCube cube) {
        double z = 0.0;
        int n = 0;
        for (GeoQuad quad : cube.quads()) {
            if (quad == null) {
                continue;
            }
            for (GeoVertex vertex : quad.vertices()) {
                z += vertex.position().z();
                n++;
            }
        }
        return n > 0 && z / n * 16.0 < UPPER_JAW_Z;
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay,
                                  float red, float green, float blue, float alpha) {
        String name = bone.getName();
        switch (this.pass) {
            case MODEL, EYES -> {
                if (!BEAM_BONE.equals(name)) {
                    renderCubes(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                }
            }
            case BURNS -> {
                if (burnBones().contains(name)) {
                    renderCubes(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                }
            }
            case PLATES -> {
                Float time = plateTimes().get(name);
                if (!Double.isNaN(this.seaTick)) {
                    float glow = SeaBreath.get().glow(name, this.seaTick);
                    if (glow > 0.01F) {
                        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, glow * red, glow * green, glow * blue, 1.0F);
                    }
                } else if (!Double.isNaN(this.sceneTick)) {
                    float glow = (float) TakaoBattle.ramp(this.sceneTick - RivalSceneScript.of(RivalSceneScript.Kind.FIRST_CONTACT).lit(name), 0.0, 8.0)
                            * (0.88F + 0.12F * Mth.sin((float) this.sceneTick * 0.33F));
                    if (glow > 0.01F) {
                        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, glow * red, glow * green, glow * blue, 1.0F);
                    }
                } else if (time != null) {
                    float glow = plateGlow(time);
                    if (glow > 0.01F) {
                        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, glow * red, glow * green, glow * blue, 1.0F);
                    }
                }
            }
            case SIDES -> {
                Float time = sidePlateTimes().get(name);
                if (time != null) {
                    float glow = sideGlow(time);
                    if (glow > 0.01F) {
                        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, glow * red, glow * green, glow * blue, 1.0F);
                    }
                }
            }
            case INTIMIDATION_PLATES -> {
                if (intimidationPlates().contains(name)) {
                    super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, 1.0F);
                }
            }
            case RIM -> {
                if (RIM_BONES.contains(name)) {
                    renderCubes(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                }
            }
            case SCARS -> BiteScars.draw(poseStack, name, this.scars, buffer, packedLight);
            case MOUTH -> {
                if (MOUTH_BONES.contains(name)) {
                    renderCubes(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                }
            }
            case BEAM -> {
                if (BEAM_BONE.equals(name)) {
                    super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                }
            }
            case TAIL_TIP -> {
                if (TAIL_TIP_BONE.equals(name)) {
                    // a halo: the plate drawn again, bigger (out from its foot on his tail; thicker most of all)
                    poseStack.pushPose();
                    poseStack.translate(bone.getPivotX() / 16.0F, bone.getPivotY() / 16.0F, bone.getPivotZ() / 16.0F);
                    poseStack.scale(this.tipHalo[0], this.tipHalo[1], this.tipHalo[2]);
                    poseStack.translate(-bone.getPivotX() / 16.0F, -bone.getPivotY() / 16.0F, -bone.getPivotZ() / 16.0F);
                    super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
                    poseStack.popPose();
                }
            }
        }
    }

    /** Where his breath burns him: his mouth (Minus Zero: his chest too). */
    protected Set<String> burnBones() {
        return BURN_BONES;
    }

    protected ResourceLocation burns() {
        return BURNS;
    }

    protected ResourceLocation burnsGlow() {
        return BURNS_GLOW;
    }

    /** The raw burns and scars his Full Power breath leaves (Minus Zero's; Minus One has none), and their hot glow. */
    @org.jetbrains.annotations.Nullable
    protected ResourceLocation fullPowerBurns() {
        return null;
    }

    protected ResourceLocation fullPowerBurnsGlow() {
        return burnsGlow();
    }

    /** The plates lit in his charge, and when each lights (Minus Zero: his first charge's, his middle row). */
    protected Map<String, Float> plateTimes() {
        return PLATE_TIMES;
    }

    /** Whether the add-on's eye glow is drawn over him, always (made for Minus One's model: not on Minus Zero). */
    protected boolean hasEyeGlow() {
        return true;
    }

    /** His plates' charge glow (Minus Zero's has his own plates in it). */
    protected ResourceLocation plateGlow() {
        return PLATE_GLOW;
    }

    /** How brightly a plate glows: it lights up over 0.4 s once punched up, and pulses while the charge builds. */
    private float plateGlow(float time) {
        if (this.coolingFade >= 0.0F) {
            return this.coolingFade;
        }
        float x = Mth.clamp((this.chargeSeconds - time) / 0.4F, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x) * (0.85F + 0.15F * Mth.sin(this.chargeSeconds * 7.0F)) * firedGlow(this.chargeSeconds);
    }

    /**
     * Minus Zero's second rows of plates (either side of his middle one on his back), lit for his second blast, and the
     * charge animation seconds each punches up (Minus One has none).
     */
    protected Map<String, Float> sidePlateTimes() {
        return Map.of();
    }

    /** How brightly a plate of the second row glows: lit over 0.4 s once punched up, pulsing; out as he cools down. */
    private float sideGlow(float time) {
        if (this.coolingFade >= 0.0F) {
            return this.coolingFade;
        }
        float x = Mth.clamp((this.chargeSeconds - time) / 0.4F, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x) * (0.85F + 0.15F * Mth.sin(this.chargeSeconds * 7.0F));
    }

    /**
     * Charge animation seconds of Minus Zero's second blast (entity.GodzillaEntity's ticks, less the blend into the
     * charge): his first explosion, when his plates start to dim...
     */
    protected static final float FIRST_BLAST = FIRE + (GodzillaEntity.CHARGE_BLAST_TICK - GodzillaEntity.BEAM_START_TICK) / 20.0F;
    /** ...dark 2 s later, when they start to light up again (and rise)... */
    protected static final float DIMMED = FIRST_BLAST + 2.0F;
    /** ...lit up again 2 s after that, when they punch down and he fires his second beam. */
    protected static final float SURGE = FIRE + (GodzillaEntity.SURGE_TICK - GodzillaEntity.BEAM_START_TICK) / 20.0F;

    /** How much of the plates' glow is left once he's fired (Minus One's stays; Minus Zero's fades, then comes back). */
    protected float firedGlow(float seconds) {
        return 1.0F;
    }

    /** How strong the sharper blue over his plates is (Minus Zero's, once his glow comes back: 0 to 1). */
    protected float sharpGlow(float seconds) {
        return 0.0F;
    }

    /** How strongly his beam shines {@code seconds} into his charge: 1; less as it dies down (Minus Zero's first, before his second). */
    protected float beamStrength(float seconds) {
        return 1.0F;
    }

    /** How strong the second laser is (Minus Zero's: 0 to 1; a second, brighter layer of the beam). */
    protected float secondLaser(float seconds) {
        return 0.0F;
    }

    /**
     * How brightly the inside of his mouth glows: from nothing as he starts to breathe in, slowly at first, then ever
     * faster and brighter until it blazes as he fires (and on while the beam lasts), fading as he cools down.
     */
    private float mouthGlow() {
        if (this.coolingFade >= 0.0F) {
            return this.coolingFade;
        }
        if (this.chargeSeconds >= FIRE) {
            return 1.0F;
        }
        float x = Mth.clamp((this.chargeSeconds - INHALE_START) / (FIRE - INHALE_START), 0.0F, 1.0F);
        float flicker = 0.92F + 0.08F * Mth.sin(this.chargeSeconds * (9.0F + 14.0F * x));
        return x * x * x * flicker;
    }

    private void renderPass(Pass pass, PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers,
                            RenderType type, float partialTick, float red, float green, float blue) {
        renderPass(pass, poseStack, entity, model, buffers, type, partialTick, LightTexture.FULL_BRIGHT, red, green, blue, 1.0F);
    }

    private void renderPass(Pass pass, PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers,
                            RenderType type, float partialTick, int light, float red, float green, float blue, float alpha) {
        this.pass = pass;
        try {
            reRender(model, poseStack, buffers, entity, type, buffers.getBuffer(type), partialTick, light,
                    OverlayTexture.NO_OVERLAY, red, green, blue, alpha);
        } finally {
            this.pass = Pass.MODEL;
        }
    }

    // ------------------------------------------------------------------ Minus Zero's underwater intimidation display

    /** His plates' glow in it: the plates' own glow as a mask (tools/make_intimidation.py), tinted as bright as it is. */
    private static final ResourceLocation INTIMIDATION_PLATES = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_intimidation_plates.png");
    /** His eyes' (only his eyes: not his mouth, not the rest of his face). */
    private static final ResourceLocation INTIMIDATION_EYES = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_intimidation_eyes.png");
    private static final ResourceLocation MINUS_ZERO_SKIN = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero.png");
    /** Where the water's glow catches him: his back, shoulders, chest and neck (not his head). */
    private static final Set<String> RIM_BONES = Set.of("Body", "Metalbody", "Chest", "Neck", "neck2");

    /** Every plate he has, for his display (Minus Zero's; Minus One has no display). */
    protected Set<String> intimidationPlates() {
        return Set.of();
    }

    /**
     * Godzilla Minus Zero's display (client.IntimidationClient's glow, from the owner's recording): all his plates at
     * once, and his eyes with them, as bright as it's loud, from a deep blue through electric blue to a white-hot cyan,
     * the cracks and ridges in his plates showing through at its brightest; the water's light catching his back,
     * shoulders and neck. Only on Minus Zero, only while it's on.
     */
    private void renderIntimidation(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers, float partialTick) {
        if (!(entity instanceof GodzillaMinusZeroEntity)) {
            return;
        }
        float[] glow = com.npjt25.godzillaminusone.client.IntimidationClient.glow(entity);
        if (glow == null) {
            return;
        }
        float plates = glow[0];
        if (plates > 0.004F) {
            float[] c = com.npjt25.godzillaminusone.entity.IntimidationAudio.colour(Math.min(1.0F, plates));
            float k = Math.min(plates * 3.0F, Math.max(1.0F, plates));
            renderPass(Pass.INTIMIDATION_PLATES, poseStack, entity, model, buffers, RenderType.eyes(INTIMIDATION_PLATES), partialTick,
                    c[0] * k, c[1] * k, c[2] * k);
            if (plates > 0.5F) {
                // at its brightest the plates' own glow over it, their cracks and ridges blazing cyan
                float hot = Math.min(1.0F, (plates - 0.5F) * 2.0F);
                renderPass(Pass.INTIMIDATION_PLATES, poseStack, entity, model, buffers, RenderType.eyes(plateGlow()), partialTick,
                        0.25F * hot, 0.8F * hot, hot);
            }
        }
        float eyes = glow[1];
        if (eyes > 0.004F) {
            float[] c = com.npjt25.godzillaminusone.entity.IntimidationAudio.colour(Math.min(1.0F, 0.25F + eyes));
            float k = Math.min(eyes * 3.0F, Math.max(1.0F, eyes)) * 1.4F;
            renderPass(Pass.EYES, poseStack, entity, model, buffers, RenderType.eyes(INTIMIDATION_EYES), partialTick, c[0] * k, c[1] * k, c[2] * k);
        }
        float water = glow[2];
        if (water > 0.01F) {
            renderPass(Pass.RIM, poseStack, entity, model, buffers, RenderType.eyes(MINUS_ZERO_SKIN), partialTick,
                    0.0F, 0.16F * water, 0.38F * water);
        }
    }

    // ------------------------------------------------------------------ his battle with the Takao

    /** Burnt black all over, and the cracks in him still glowing: both going as he heals. */
    private void renderCharred(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers, float partialTick, int packedLight) {
        float charred = (float) entity.charred(partialTick);
        if (charred <= 0.0F) {
            return;
        }
        renderPass(Pass.MODEL, poseStack, entity, model, buffers, RenderType.entityTranslucent(CHARRED), partialTick, packedLight, 1.0F, 1.0F, 1.0F,
                (float) Math.pow(charred, 0.6));
        // (they die down long before he's healed)
        float heat = Mth.clamp((charred - 0.55F) / 0.4F, 0.0F, 1.0F);
        if (heat > 0.0F) {
            float time = entity.tickCount + partialTick;
            heat *= 0.62F * (0.86F + 0.09F * Mth.sin(time * 0.21F) + 0.05F * Mth.sin(time * 0.83F));
            renderPass(Pass.EYES, poseStack, entity, model, buffers, RenderType.eyes(CHARRED_GLOW), partialTick, heat, heat, heat);
        }
    }

    /**
     * Under the Takao, about to fire: his plates lighting one after another from his tail to his neck, a deep faint blue at
     * first, brighter and paler till they're nearly white; then his mouth; and all of it dying out once he's fired.
     */
    private void renderBattleGlow(double n, PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers, float partialTick) {
        float charge = (float) TakaoEncounterController.charge(Math.min(n, 1349.0));
        float out = 1.0F - Mth.clamp((float) (n - BREATH_TILL) / 40.0F, 0.0F, 1.0F);
        if (charge <= 0.0F || out <= 0.0F) {
            return;
        }
        this.legacyCharge = false;
        this.fullPower = false;
        this.coolingFade = -1.0F;
        this.chargeSeconds = n >= BREATH_FROM ? FIRE : 0.1F + 9.4F * Mth.clamp((float) (n - 1276.0) / 46.0F, 0.0F, 1.0F)
                + (FIRE - 9.5F) * Mth.clamp((float) (n - 1318.0) / 22.0F, 0.0F, 1.0F);
        float k = out * (0.35F + 0.65F * charge);
        renderPass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(plateGlow()), partialTick,
                k * Mth.lerp(charge, 0.12F, 1.0F), k * Mth.lerp(charge, 0.38F, 1.0F), k);
        if (charge > 0.45F) {
            float hot = out * (charge - 0.45F) / 0.55F;
            renderPass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(plateGlow()), partialTick, 0.7F * hot, 0.95F * hot, hot);
            renderPass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(plateGlow()), partialTick, 0.5F * hot * hot, 0.7F * hot * hot, 0.8F * hot);
        }
        float mouth = mouthGlow() * out;
        if (mouth > 0.01F) {
            renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick, mouth, mouth, mouth);
            renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick, mouth * mouth, mouth, mouth);
        }
    }

    /**
     * Charging up at King Ghidorah the first time they meet: each plate from its own tick, from the tip of his tail to his neck,
     * bluer at first and nearly white by the time they snap back; his throat, as he throws his head up; all of it out as his
     * breath gives out.
     */
    private void renderSceneGlow(double n, PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers, float partialTick) {
        float out = 1.0F - (float) TakaoBattle.ramp(n, RivalSceneScript.THIN, RivalSceneScript.SPENT + 4);
        if (n < RivalSceneScript.IGNITION || out <= 0.0F) {
            return;
        }
        RenderType plates = RenderType.eyes(plateGlow());
        float hot = (float) TakaoBattle.ramp(n, 540.0, RivalSceneScript.RETRACT);
        float white = (float) (TakaoBattle.ramp(n, RivalSceneScript.RETRACT - 6, RivalSceneScript.RETRACT + 4) * (1.0 - 0.6 * TakaoBattle.ramp(n, RivalSceneScript.FIRE, RivalSceneScript.FIRE + 16)));
        this.sceneTick = n;
        try {
            renderPass(Pass.PLATES, poseStack, entity, model, buffers, plates, partialTick, out * Mth.lerp(hot, 0.7F, 1.0F), out * Mth.lerp(hot, 0.85F, 1.0F), out);
            if (hot > 0.01F) {
                renderPass(Pass.PLATES, poseStack, entity, model, buffers, plates, partialTick, 0.35F * hot * out, 0.75F * hot * out, hot * out);
            }
            if (white > 0.01F) {
                renderPass(Pass.PLATES, poseStack, entity, model, buffers, plates, partialTick, white * out, white * out, white * out);
            }
        } finally {
            this.sceneTick = Double.NaN;
        }
        float mouth = (float) Math.pow(TakaoBattle.ramp(n, 604.0, 650.0), 1.6) * out * (0.94F + 0.06F * Mth.sin((float) n * 0.9F));
        for (float left = 2.4F * mouth; left > 0.01F; left -= 1.0F) {
            float k = Math.min(1.0F, left);
            renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick, k, k, k);
        }
    }

    private boolean renderFullBurns(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, MultiBufferSource buffers, float partialTick, int packedLight) {
        float full = entity.getFullBurns(partialTick);
        ResourceLocation fullBurns = fullPowerBurns();
        if (full <= 0.0F || fullBurns == null) {
            return false;
        }
        {
            // Minus Zero's Full Power breath: raw burns and scars over his mouth, lips, round his eyes, his head and
            // chest; all there for its first 6 s, then healing slowly, from their edges in (the texture's alpha)
            float time = entity.tickCount + partialTick;
            float heal = (float) Math.pow(full, 0.45) * (0.95F + 0.05F * Mth.sin(time * 0.9F));
            renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.entityTranslucent(fullBurns), partialTick,
                    packedLight, 1.0F, 1.0F, 1.0F, heal);
            float seconds = (GodzillaEntity.FULL_BURN_HOLD + GodzillaEntity.FULL_BURN_HEAL - entity.getFullBurnTicks() + partialTick) / 20.0F;
            float heat = Mth.clamp(1.0F - seconds / BURN_HEAT_SECONDS, 0.0F, 1.0F);
            if (heat > 0.0F) {
                heat = heat * heat * (0.85F + 0.15F * Mth.sin(time * 1.7F));
                renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.eyes(fullPowerBurnsGlow()),
                        partialTick, heat, heat, heat);
            }
        }
        return true;
    }

    private static class GlowLayer extends GeoRenderLayer<GodzillaEntity> {
        private final GodzillaRenderer godzilla;

        GlowLayer(GodzillaRenderer renderer) {
            super(renderer);
            this.godzilla = renderer;
        }

        @Override
        public void render(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (entity instanceof GodzillaMinusZeroEntity zero && zero.scars() > 0) {
                // (standing or down: King Ghidorah's bites stay on him)
                this.godzilla.scars = zero.scars();
                this.godzilla.renderPass(Pass.SCARS, poseStack, entity, model, buffers, RenderType.entityCutoutNoCullZOffset(BiteScars.TEXTURE),
                        partialTick, packedLight, 1.0F, 1.0F, 1.0F, 1.0F);
            }
            GodzillaEntity.Phase phase = entity.getPhase();
            if (phase == GodzillaEntity.Phase.COLLAPSING || phase == GodzillaEntity.Phase.DEAD) {
                this.godzilla.renderFullBurns(poseStack, entity, model, buffers, partialTick, packedLight);
                return;
            }
            if (this.godzilla.hasEyeGlow()) {
                this.godzilla.renderPass(Pass.EYES, poseStack, entity, model, buffers, RenderType.eyes(EYES), partialTick, 1.0F, 1.0F, 1.0F);
            }
            this.godzilla.renderIntimidation(poseStack, entity, model, buffers, partialTick);
            this.godzilla.renderCharred(poseStack, entity, model, buffers, partialTick, packedLight);
            TakaoEncounterPlan.Him battle = entity.battleView(partialTick);
            if (battle != null) {
                this.godzilla.renderBattleGlow(battle.n(), poseStack, entity, model, buffers, partialTick);
                return;
            }
            float burns = entity.getBurns(partialTick);
            if (entity.getJawTicks() > 0) {
                // his upper jaw blown off: the wound raw and hot, closing up as the jaw grows back
                float raw = Mth.clamp((entity.getJawTicks() - partialTick) / GodzillaEntity.JAW_REGROW_TICKS, 0.0F, 1.0F);
                this.godzilla.renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.entityTranslucent(this.godzilla.burns()), partialTick,
                        packedLight, 1.0F, 1.0F, 1.0F, Math.max(raw, 0.35F));
                float glow = 0.6F * raw * (0.85F + 0.15F * Mth.sin((entity.tickCount + partialTick) * 1.7F));
                if (glow > 0.01F) {
                    this.godzilla.renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.burnsGlow()), partialTick,
                            glow, glow, glow);
                }
            }
            if (this.godzilla.renderFullBurns(poseStack, entity, model, buffers, partialTick, packedLight)) {
                burns = 0.0F;   // (his ordinary burns' texture not drawn over them)
            }
            if (burns > 0.0F) {
                // the wounds close up from their edges; the flesh still writhes as it knits
                float time = entity.tickCount + partialTick;
                float heal = (float) Math.pow(burns, 0.6) * (0.94F + 0.06F * Mth.sin(time * 0.9F));
                this.godzilla.renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.entityTranslucent(this.godzilla.burns()), partialTick,
                        packedLight, 1.0F, 1.0F, 1.0F, heal);
                float seconds = (1.0F - burns) * GodzillaEntity.BURN_TICKS / 20.0F;
                float heat = Mth.clamp(1.0F - seconds / BURN_HEAT_SECONDS, 0.0F, 1.0F);
                if (heat > 0.0F) {
                    heat = heat * heat * (0.85F + 0.15F * Mth.sin(time * 1.7F));
                    this.godzilla.renderPass(Pass.BURNS, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.burnsGlow()), partialTick,
                            heat, heat, heat);
                }
            }
            RivalScene scene = entity instanceof GodzillaMinusZeroEntity zero ? zero.scene().scene() : null;
            if (scene != null) {
                if (scene.kind() == RivalSceneScript.Kind.FIRST_CONTACT) {
                    this.godzilla.renderSceneGlow(scene.n(entity.level(), partialTick), poseStack, entity, model, buffers, partialTick);
                }
                return;
            }
            if (entity.isTailGlowing()) {
                // Minus Zero's tail strike wound up: the plate at the tip of his tail blazing blue-white, its glow spilling
                // out round it in a broad halo, pulsing
                float pulse = 0.85F + 0.15F * Mth.sin((entity.tickCount + partialTick) * 0.9F);
                RenderType glow = RenderType.eyes(this.godzilla.plateGlow());
                for (float[] layer : TAIL_HALO) {
                    this.godzilla.tipHalo = new float[] {layer[0], layer[1], layer[2]};
                    this.godzilla.renderPass(Pass.TAIL_TIP, poseStack, entity, model, buffers, glow, partialTick,
                            layer[3] * pulse, layer[4] * pulse, layer[5] * pulse);
                }
                this.godzilla.tipHalo = new float[] {1.0F, 1.0F, 1.0F};
            }
            if (entity.isSeaBreathing()) {
                this.godzilla.renderSeaGlow(entity, poseStack, model, buffers, partialTick);
                return;
            }
            int state = entity.getChargeState();
            if (state == GodzillaEntity.CHARGE_NONE) {
                return;
            }
            this.godzilla.chargeSeconds = entity.getChargeSeconds(partialTick);
            this.godzilla.fullPower = entity.isFullPower();
            this.godzilla.legacyCharge = entity.legacyStyle(GodzillaEntity.STYLE_LEGACY_CHARGE);
            this.godzilla.coolingFade = state == GodzillaEntity.CHARGE_COOLING
                    ? Mth.clamp(1.0F - entity.getCoolingSeconds(partialTick) / 1.5F, 0.0F, 1.0F) : -1.0F;
            this.godzilla.renderPass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.plateGlow()), partialTick,
                    1.0F, 1.0F, 1.0F);
            if (!this.godzilla.sidePlateTimes().isEmpty()) {
                // Minus Zero's second row, lit for his second blast
                this.godzilla.renderPass(Pass.SIDES, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.plateGlow()), partialTick,
                        1.0F, 1.0F, 1.0F);
            }
            float sharp = this.godzilla.sharpGlow(this.godzilla.chargeSeconds) * (this.godzilla.coolingFade >= 0.0F ? this.godzilla.coolingFade : 1.0F);
            if (sharp > 0.01F) {
                // Minus Zero's fins as they all light up for his second blast (his side rows and his middle row, lit
                // again), a sharper blue: a second layer over them, cold and bright
                this.godzilla.renderPass(Pass.SIDES, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.plateGlow()), partialTick,
                        0.35F * sharp, 0.75F * sharp, 1.0F * sharp);
                this.godzilla.renderPass(Pass.PLATES, poseStack, entity, model, buffers, RenderType.eyes(this.godzilla.plateGlow()), partialTick,
                        0.35F * sharp, 0.75F * sharp, 1.0F * sharp);
            }
            float mouth = this.godzilla.mouthGlow();
            if (mouth > 0.01F) {
                this.godzilla.renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick, mouth, mouth, mouth);
                if (mouth > 0.6F) {
                    // right before he fires: a second, brighter layer, the blue turning white-hot
                    float hot = (mouth - 0.6F) / 0.4F;
                    this.godzilla.renderPass(Pass.MOUTH, poseStack, entity, model, buffers, RenderType.eyes(MOUTH_GLOW), partialTick,
                            hot * 0.8F, hot, hot);
                }
            }
        }
    }

    private static class BeamLayer extends GeoRenderLayer<GodzillaEntity> {
        private final GodzillaRenderer godzilla;

        BeamLayer(GodzillaRenderer renderer) {
            super(renderer);
            this.godzilla = renderer;
        }

        @Override
        public void render(PoseStack poseStack, GodzillaEntity entity, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
            if (!entity.isCharging() || entity.isSeaBreathing()) {
                return;
            }
            float t = entity.tickCount + partialTick;
            this.godzilla.fullPower = entity.isFullPower();
            boolean firing = entity.getChargeState() == GodzillaEntity.CHARGE_GLOWING;
            float strength = firing ? this.godzilla.beamStrength(entity.getChargeSeconds(partialTick)) : 1.0F;
            this.godzilla.renderPass(Pass.BEAM, poseStack, entity, model, buffers, RenderType.eyes(BEAM_CORE), partialTick,
                    0.6F + 0.4F * strength, 0.75F + 0.25F * strength, 1.0F);
            float second = firing ? this.godzilla.secondLaser(entity.getChargeSeconds(partialTick)) : 0.0F;
            if (second > 0.01F) {
                // Minus Zero's second laser joining the first: the beam's core twice as bright
                this.godzilla.renderPass(Pass.BEAM, poseStack, entity, model, buffers, RenderType.eyes(BEAM_CORE), partialTick,
                        0.6F * second, 0.85F * second, 1.0F * second);
            }
            this.godzilla.renderPass(Pass.BEAM, poseStack, entity, model, buffers,
                    RenderType.energySwirl(BEAM_SWIRL, (t * 0.03F) % 1.0F, (t * 0.02F) % 1.0F), partialTick,
                    0.3F * strength, 0.7F * strength, strength);
            // (and how near it is, which light laid on leaves no mark of: the sea and the clouds, drawn after him, were laid over
            // the beam wherever they were behind it, and washed it out)
            this.godzilla.renderPass(Pass.BEAM, poseStack, entity, model, buffers, RenderType.waterMask(), partialTick, 1.0F, 1.0F, 1.0F);
        }
    }

    /** Dead, he collapses and lies as it left him (no toppling over sideways as other mobs do). */
    @Override
    protected float getDeathMaxRotation(GodzillaEntity animatable) {
        return 0.0F;
    }

    /** Red as he's hurt; not all the while he lies there dead. */
    @Override
    public int getPackedOverlay(GodzillaEntity animatable, float u, float partialTick) {
        return net.minecraft.client.renderer.texture.OverlayTexture.pack(net.minecraft.client.renderer.texture.OverlayTexture.u(u),
                net.minecraft.client.renderer.texture.OverlayTexture.v(animatable.hurtTime > 0));
    }
}
