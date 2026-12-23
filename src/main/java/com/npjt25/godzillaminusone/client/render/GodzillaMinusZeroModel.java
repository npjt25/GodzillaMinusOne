package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyChasePose;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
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
        float partialTick = animationState.getPartialTick();
        GodzillaMinusZeroEntity zero = entity instanceof GodzillaMinusZeroEntity z ? z : null;
        GodzillaMinusZeroEntity.ChaseView chase = zero == null ? null : zero.chaseView(partialTick);
        if (chase != null) {
            // after an Emily: exactly as the server has him (his jaws where it looks for them), and none of what's below:
            // his head isn't aimed, his breath's not drawn, nothing's eased out of an attack
            entity.actionPose.clear();
            float in = (float) zero.chaseIn(partialTick);
            if (in < 1.0F) {
                super.setCustomAnimations(entity, instanceId, animationState);     // (taken up as he swam: out of that, not at a jump)
            }
            pose(chase.pose(), in);
            return;
        }
        super.setCustomAnimations(entity, instanceId, animationState);
        double left = zero == null ? 0.0 : zero.chaseLeft(partialTick);
        if (left > 0.0) {
            pose(zero.lastChaseView().pose(), (float) left);        // (and out of it into his own swimming)
        }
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

    /** Every joint of his put {@code k} of the way (1: all of it) from how it is to {@code pose}. */
    private void pose(EmilyChasePose.Pose pose, float k) {
        for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            double[] turn = pose.turn(bone.getName());
            double[] move = pose.move(bone.getName());
            if (turn == null || move == null || bone.getInitialSnapshot() == null) {
                continue;
            }
            // (as GeckoLib puts a clip's values on a bone: x and y the other way round from the file's)
            bone.setRotX(Mth.lerp(k, bone.getRotX(), bone.getInitialSnapshot().getRotX() - (float) Math.toRadians(turn[0])));
            bone.setRotY(Mth.lerp(k, bone.getRotY(), bone.getInitialSnapshot().getRotY() - (float) Math.toRadians(turn[1])));
            bone.setRotZ(Mth.lerp(k, bone.getRotZ(), bone.getInitialSnapshot().getRotZ() + (float) Math.toRadians(turn[2])));
            bone.setPosX(Mth.lerp(k, bone.getPosX(), (float) move[0]));
            bone.setPosY(Mth.lerp(k, bone.getPosY(), (float) move[1]));
            bone.setPosZ(Mth.lerp(k, bone.getPosZ(), (float) move[2]));
            bone.setScaleX(Mth.lerp(k, bone.getScaleX(), 1.0F));
            bone.setScaleY(Mth.lerp(k, bone.getScaleY(), 1.0F));
            bone.setScaleZ(Mth.lerp(k, bone.getScaleZ(), 1.0F));
            bone.resetStateChanges();       // (not GeckoLib's doing: next frame it puts back what no clip moves, as ever)
        }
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
