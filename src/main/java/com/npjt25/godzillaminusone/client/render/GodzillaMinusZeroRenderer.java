package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Godzilla Minus Zero: Godzilla's renderer (his plates lighting up in the charge, his glowing mouth, his beam, his
 * burns) with his own look (client.render.GodzillaMinusZeroModel), scaled up to twice Minus One's height
 * ({@link GodzillaMinusZeroEntity#SCALE}: none of what he has that Minus One hasn't reaches above Minus One's top).
 */
public class GodzillaMinusZeroRenderer extends GodzillaRenderer {
    public GodzillaMinusZeroRenderer(EntityRendererProvider.Context context) {
        super(context, new GodzillaMinusZeroModel());
        withScale(SCALE * (float) GodzillaMinusZeroEntity.SCALE);
        this.shadowRadius *= (float) GodzillaMinusZeroEntity.SCALE;
    }

    /**
     * In a chase after an Emily (and coming out of it), drawn where the chase has his model: lower than he stands himself in
     * water shallower than he's tall, his feet through the sea bed, as he can't be.
     */
    @Override
    public void render(GodzillaEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        double lift = 0.0;
        if (entity instanceof GodzillaMinusZeroEntity zero) {
            zero.drawn = true;
            lift = zero.chaseLift(partialTick);
        }
        if (lift == 0.0) {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0, lift, 0.0);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    /** Charge animation seconds his second laser joins the first (for his model: the beam widening). */
    static final float SURGE_SECONDS = SURGE;
    /** ...and he fires (his Full Power beam, as wide as it'll be from then). */
    static final float FIRE_SECONDS = FIRE;

    /** His breath burns his chest too (tools/make_minus_zero.py: the burns over it). */
    private static final Set<String> BURN_BONES = Set.of("Head", "Jew", "neck2", "Neck", "Chest", "Metalbody");
    private static final ResourceLocation BURNS = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_burns.png");
    private static final ResourceLocation BURNS_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_burns_glow.png");

    @Override
    protected Set<String> burnBones() {
        return BURN_BONES;
    }

    @Override
    protected ResourceLocation burns() {
        return BURNS;
    }

    @Override
    protected ResourceLocation burnsGlow() {
        return BURNS_GLOW;
    }

    /** His Full Power breath's raw burns and scars (tools/make_full_power_burns.py), and their hot glow. */
    private static final ResourceLocation FULL_BURNS = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_full_power_burns.png");
    private static final ResourceLocation FULL_BURNS_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_full_power_burns_glow.png");

    @Override
    protected ResourceLocation fullPowerBurns() {
        return FULL_BURNS;
    }

    @Override
    protected ResourceLocation fullPowerBurnsGlow() {
        return FULL_BURNS_GLOW;
    }

    private static final ResourceLocation PLATE_GLOW = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_charged_glow.png");

    @Override
    protected ResourceLocation plateGlow() {
        return PLATE_GLOW;
    }

    /**
     * Not on him: the sheet has nothing for his eyes, but it's white where all his teeth take their colour (they shone,
     * day and night), and has faint light over his feet, legs and body, which shaders brighten.
     */
    @Override
    protected boolean hasEyeGlow() {
        return false;
    }

    /**
     * His first charge is his middle row of plates (down the middle of his back from his shoulders, and all his tail's,
     * the plates either side of each of its own with it: T12_side ..., when their plate does): the rows either side of
     * it on his back stay dark till his second (SIDE_TIMES).
     */
    private static final Set<String> SIDE_ROWS = Set.of("T2", "T3", "T5", "T6", "T8", "T9", "T10", "T11");
    private static final String[] FLANKED = {"T12", "T15", "T16", "T17", "T18", "T19", "T20", "T21", "T22"};
    private static final Map<String, Float> MIDDLE_TIMES = middleTimes();

    private static Map<String, Float> middleTimes() {
        Map<String, Float> times = new HashMap<>(PLATE_TIMES);
        times.keySet().removeAll(SIDE_ROWS);
        for (String plate : FLANKED) {
            times.put(plate + "_side", PLATE_TIMES.get(plate));
        }
        return Map.copyOf(times);
    }

    /** His Full Power breath: every plate he has (his middle row, the rows either side, the plates flanking his tail's), each as Minus One's. */
    private static final Map<String, Float> ALL_TIMES = allTimes();

    private static Map<String, Float> allTimes() {
        Map<String, Float> times = new HashMap<>(PLATE_TIMES);
        for (String plate : FLANKED) {
            times.put(plate + "_side", PLATE_TIMES.get(plate));
        }
        return Map.copyOf(times);
    }

    /** All his plates light at once in his underwater intimidation display. */
    @Override
    protected Set<String> intimidationPlates() {
        return ALL_TIMES.keySet();
    }

    /**
     * His charge from the Godzilla -0.0 add-on's heat ray: each plate lights as the add-on's twenty glow stages run from
     * the tip of its tail (0.5 s into the heat ray) to its neck (16 s), each of his plates at the stage as far along his
     * back as it is, in his own charge's time (tools/retarget_bedrock.py's BEDROCK_PLATE_TIMES: his plates punch up as
     * they light); the plates either side of one with it.
     */
    public static final Map<String, Float> BEDROCK_PLATE_TIMES = Map.ofEntries(
            Map.entry("T22", 0.32F), Map.entry("T21", 2.43F), Map.entry("T20", 3.72F), Map.entry("T19", 4.73F),
            Map.entry("T18", 5.26F), Map.entry("T17", 5.74F), Map.entry("T16", 6.5F), Map.entry("T15", 7.34F),
            Map.entry("T12", 7.65F), Map.entry("T13", 7.69F), Map.entry("T14", 7.69F),
            Map.entry("T7", 8.0F), Map.entry("T8", 7.99F), Map.entry("T9", 7.99F),
            Map.entry("T4", 8.43F), Map.entry("T5", 8.42F), Map.entry("T6", 8.42F),
            Map.entry("T", 8.52F), Map.entry("T2", 8.52F), Map.entry("T3", 8.51F),
            Map.entry("T10", 8.57F), Map.entry("T11", 8.57F));
    private static final Map<String, Float> BEDROCK_MIDDLE_TIMES = withSides(BEDROCK_PLATE_TIMES, true);
    private static final Map<String, Float> BEDROCK_ALL_TIMES = withSides(BEDROCK_PLATE_TIMES, false);

    /** {@code times} with the plates either side of each flanked plate at its time ({@code middle}: his side rows left out). */
    private static Map<String, Float> withSides(Map<String, Float> times, boolean middle) {
        Map<String, Float> out = new HashMap<>(times);
        if (middle) {
            out.keySet().removeAll(SIDE_ROWS);
        }
        for (String plate : FLANKED) {
            out.put(plate + "_side", times.get(plate));
        }
        return Map.copyOf(out);
    }

    @Override
    protected Map<String, Float> plateTimes() {
        if (!this.legacyCharge) {
            return this.fullPower ? BEDROCK_ALL_TIMES : BEDROCK_MIDDLE_TIMES;
        }
        return this.fullPower ? ALL_TIMES : MIDDLE_TIMES;
    }

    /**
     * His middle row's glow (his first charge's), once he's fired: on through his first beam, until its explosion, then
     * dimming out over 2 s; then lighting up again with the rows either side of it as they punch up (sidePlateTimes),
     * so that for his second blast every fin on his back and tail is lit, and on through his second beam.
     */
    @Override
    protected float firedGlow(float seconds) {
        if (this.fullPower || seconds < FIRST_BLAST) {
            return 1.0F;
        }
        if (seconds < DIMMED) {
            float x = Mth.clamp((seconds - FIRST_BLAST) / (DIMMED - FIRST_BLAST), 0.0F, 1.0F);
            return 1.0F - x * x * (3.0F - 2.0F * x);
        }
        float x = Mth.clamp((seconds - DIMMED) / RELIT, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /**
     * His second charge: the two rows of plates either side of his middle one on his back (a V from his hips up to his
     * neck, seen from above), punching up a pair at a time from his hips to his neck as his middle row goes dark
     * (tools/make_minus_zero_animations.py's SIDE_ROWS, SIDE_STEP apart from DIMMED + 0.05 s), each lighting as it
     * rises, and on through his second beam.
     */
    private static final String[][] SIDE_ORDER = {{"T8", "T9"}, {"T5", "T6"}, {"T2", "T3"}, {"T10", "T11"}};
    private static final float SIDE_STEP = 0.3F;
    /** How long his middle row takes to light up again for his second blast: as long as his side rows take, all told. */
    private static final float RELIT = 0.05F + (SIDE_ORDER.length - 1) * SIDE_STEP + 0.4F;
    private static final Map<String, Float> SIDE_TIMES = sideTimes();

    private static Map<String, Float> sideTimes() {
        Map<String, Float> times = new HashMap<>();
        for (int i = 0; i < SIDE_ORDER.length; i++) {
            for (String plate : SIDE_ORDER[i]) {
                times.put(plate, DIMMED + 0.05F + i * SIDE_STEP);
            }
        }
        return Map.copyOf(times);
    }

    @Override
    protected Map<String, Float> sidePlateTimes() {
        return this.fullPower ? Map.of() : SIDE_TIMES;     // (his Full Power breath's are all in plateTimes)
    }

    /** As his fins all light up again for his second blast, a sharper blue over them, full by his second beam and on through it. */
    @Override
    protected float sharpGlow(float seconds) {
        if (this.fullPower) {
            // every fin a sharper, colder blue over the last 3 s of the charge, blazing as he fires and on through it
            float x = Mth.clamp((seconds - (FIRE - 3.0F)) / 3.0F, 0.0F, 1.0F);
            return x * x * (3.0F - 2.0F * x);
        }
        float x = Mth.clamp((seconds - DIMMED) / (SURGE - DIMMED), 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** His first beam dying down to a thread between its blast and his second (as his clip thins it: tools/make_double_breath.py). */
    @Override
    protected float beamStrength(float seconds) {
        if (this.fullPower || seconds < FIRST_BLAST || seconds >= SURGE) {
            return 1.0F;
        }
        float x = Mth.clamp((seconds - FIRST_BLAST) / (19.9F - FIRST_BLAST), 0.0F, 1.0F);
        return 1.0F - 0.7F * x * x * (3.0F - 2.0F * x);
    }

    @Override
    protected float secondLaser(float seconds) {
        // (his Full Power beam: as bright as his two lasers together, from the moment he fires)
        return Mth.clamp((seconds - (this.fullPower ? FIRE : SURGE)) / 0.15F, 0.0F, 1.0F);
    }

    /** Fallen for good, he lies as his collapse left him (no toppling over sideways as other mobs do). */
    @Override
    protected float getDeathMaxRotation(GodzillaEntity animatable) {
        return 0.0F;
    }
}
