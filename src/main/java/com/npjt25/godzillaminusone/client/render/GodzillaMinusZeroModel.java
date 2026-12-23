package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animation.AnimationState;

/**
 * Godzilla Minus Zero's look (tools/make_minus_zero.py): Minus One's model, every bone of it (so every animation of
 * Minus One's plays on him), as the owner made it in Blockbench (tools/make_minus_zero_owner_model.py): spikes on his
 * head, neck, shoulders and arms, dark grey dorsal fins, and a darker skin (and scorched skin, when he's down).
 */
public class GodzillaMinusZeroModel extends GodzillaModel {
    private static final ResourceLocation MODEL = GodzillaMinusOne.id("geo/entity/godzilla_minus_zero.geo.json");
    /** Minus One's animations and his own: his charge with its second blast, his tail strike (tools/make_minus_zero_animations.py). */
    private static final ResourceLocation ANIMATIONS = GodzillaMinusOne.id("animations/entity/godzilla_minus_zero.animation.json");
    private static final ResourceLocation NORMAL = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero.png");
    private static final ResourceLocation DEAD = GodzillaMinusOne.id("textures/entity/godzilla_minus_zero_dead.png");
    /** How much further open his jaw rests in the owner's model than in the one his moves were made for (25 degrees, not 5). */
    private static final float JAW_FURTHER = 20.0F * Mth.DEG_TO_RAD;
    /** T22's punch in his tail strike (tools/make_minus_zero_animations.py TIP_UP). */
    private static final float TIP_UP_Y = 5.25F;
    private static final float TIP_UP_Z = 7.0F;

    /**
     * As in Minus One's, his head aimed at what he's breathing at; his tail strike's plate held up through its tail swipe;
     * and once he fires his second beam
     * (GodzillaMinusZeroRenderer.SURGE seconds into his charge), the beam (bone "B") as much wider as it then hits
     * (GodzillaEntity.SURGE_WIDTH), growing out over 0.15 s.
     */
    @Override
    public void setCustomAnimations(GodzillaEntity entity, long instanceId, AnimationState<GodzillaEntity> animationState) {
        super.setCustomAnimations(entity, instanceId, animationState);
        // (his moves open his jaw from where it rests: they open it as wide as they were made to, not as much wider as
        // it now hangs open at rest, and it never closes further than that)
        getBone("Jew").ifPresent(jaw -> {
            jaw.setRotX(jawAngle(jaw.getRotX(), jaw.getInitialSnapshot().getRotX()));
            jaw.resetStateChanges();        // (so GeckoLib still eases it back to rest once no move turns it)
        });
        if (entity.isTailGlowing() && entity.isTailWhipping()) {
            // his tail strike's tail swipe: the plate at the tip of his tail held up and lit through it, as it punched up
            // (animation.gojira.tail_strike_glow's TIP_UP, tools/make_minus_zero_animations.py)
            getBone("T22").ifPresent(tip -> {
                tip.setPosY(TIP_UP_Y);
                tip.setPosZ(TIP_UP_Z);
            });
        }
        if (entity.getChargeState() != GodzillaEntity.CHARGE_GLOWING) {
            return;
        }
        float seconds = entity.getChargeSeconds(animationState.getPartialTick());
        boolean full = entity.isFullPower();
        // (his Full Power beam: half as wide again as his ordinary one, from the moment he fires)
        float from = full ? GodzillaMinusZeroRenderer.FIRE_SECONDS : GodzillaMinusZeroRenderer.SURGE_SECONDS;
        double width = full ? GodzillaEntity.FULL_POWER_WIDTH : GodzillaEntity.SURGE_WIDTH;
        float surge = Mth.clamp((seconds - from) / 0.15F, 0.0F, 1.0F);
        if (surge > 0.0F) {
            float wider = 1.0F + (float) (width - 1.0) * surge;
            getBone("B").ifPresent(beam -> {
                beam.setScaleX(beam.getScaleX() * wider);
                beam.setScaleY(beam.getScaleY() * wider);
            });
        }
    }

    /** His jaw's turn (radians, open is negative), of the turn his move gives it and the one it rests at. */
    static float jawAngle(float moved, float rest) {
        return Math.min(rest, moved + JAW_FURTHER);
    }

    @Override
    public ResourceLocation getAnimationResource(GodzillaEntity entity) {
        return ANIMATIONS;
    }

    @Override
    public ResourceLocation getModelResource(GodzillaEntity entity) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GodzillaEntity entity) {
        return switch (entity.getPhase()) {
            case COLLAPSING, DEAD -> DEAD;
            default -> NORMAL;
        };
    }
}
