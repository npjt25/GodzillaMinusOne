package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ModelPoses;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPlan;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.GeoModel;

/** geo/entity/godzilla.geo.json + animations/entity/godzilla.animation.json; the scorched skin once he collapses. */
public class GodzillaModel extends DefaultedEntityGeoModel<GodzillaEntity> {
    static final ResourceLocation NORMAL = GodzillaMinusOne.id("textures/entity/godzilla.png");
    static final ResourceLocation DEAD = GodzillaMinusOne.id("textures/entity/godzilla_dead.png");

    public GodzillaModel() {
        super(GodzillaMinusOne.id("godzilla"));
    }

    @Override
    public ResourceLocation getTextureResource(GodzillaEntity entity) {
        return switch (entity.getPhase()) {
            case COLLAPSING, DEAD -> DEAD;
            default -> NORMAL;
        };
    }

    /**
     * Points the head (and with it the atomic breath, bone "B") at his target: tilted up or down, turned left or right.
     * The beam is set down and forward in his head, so that it pours out between his jaws (not out of the top of his
     * snout).
     */
    @Override
    public void setCustomAnimations(GodzillaEntity entity, long instanceId, AnimationState<GodzillaEntity> animationState) {
        super.setCustomAnimations(entity, instanceId, animationState);
        TakaoEncounterPlan.Him battle = entity.battleView(animationState.getPartialTick());
        if (battle != null) {
            // his battle with the Takao has every joint of his (taken up as he swam: out of that, not at a jump); his head isn't
            // aimed, his breath's not this one, nothing's eased out of an attack
            entity.actionPose.clear();
            pose(battle.pose(), (float) entity.battleIn(animationState.getPartialTick()));
            return;
        }
        double left = entity.battleLeft(animationState.getPartialTick());
        if (left > 0.0 && entity.lastBattleView() != null) {
            entity.actionPose.clear();
            pose(entity.lastBattleView().pose(), (float) left);         // (and out of it into his own swimming)
            return;
        }
        easeOutOfAction(entity, animationState);
        float aim = entity.getAimPitch(animationState.getPartialTick());
        float yaw = entity.getAimYaw(animationState.getPartialTick());
        if (aim != 0.0F || yaw != 0.0F) {
            getBone("Head").ifPresent(head -> {
                head.setRotX(head.getRotX() + aim * Mth.DEG_TO_RAD);
                head.setRotY(head.getRotY() - yaw * Mth.DEG_TO_RAD);
            });
        }
        // the beam (a cube on his mouth, stretched out ahead of it) drawn only as far as the first block in its way:
        // its length and how far it's pushed out ahead (down as well as forward: the charge animation tilts it down
        // from his mouth, and pushes it out along that tilt) cut down alike, so it still starts at his mouth. (Cutting
        // down only how far forward it went left it pushed down as far as ever: a short beam, at something close,
        // came out of his chest.)
        float reach = entity.getBeamReach(animationState.getPartialTick());
        getBone("B").ifPresent(beam -> {
            beam.setPosX(beam.getPosX() * reach);
            beam.setPosY(beam.getPosY() * reach - BEAM_DOWN);
            beam.setPosZ(beam.getPosZ() * reach - BEAM_FORWARD);
            beam.setScaleZ(beam.getScaleZ() * reach);
        });
    }

    /** Every joint of his put {@code k} of the way (1: all of it) from how it is to {@code pose}. */
    protected final void pose(ModelPoses.Pose pose, float k) {
        pose(this, pose, k);
    }

    /** ({@code model}'s: his, or King Ghidorah's in the scenes the two of them have.) */
    static void pose(GeoModel<?> model, ModelPoses.Pose pose, float k) {
        for (CoreGeoBone bone : model.getAnimationProcessor().getRegisteredBones()) {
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
            bone.setScaleX(Mth.lerp(k, bone.getScaleX(), (float) pose.size(bone.getName(), 0)));
            bone.setScaleY(Mth.lerp(k, bone.getScaleY(), (float) pose.size(bone.getName(), 1)));
            bone.setScaleZ(Mth.lerp(k, bone.getScaleZ(), (float) pose.size(bone.getName(), 2)));
            bone.resetStateChanges();       // (not GeckoLib's doing: next frame it puts back what no clip moves, as ever)
        }
    }

    /** Ticks an attack or a roar takes to ease back into what he does after it. */
    private static final double ACTION_OUT_TICKS = 7.0;

    /**
     * An action of his (an attack, a roar: the "action" controller's) over: its last pose eased into what he's doing now,
     * rather than dropped for it in one frame. Starting another, his tail whip or his breath still cuts straight in.
     */
    private void easeOutOfAction(GodzillaEntity entity, AnimationState<GodzillaEntity> state) {
        double now = entity.tickCount + (double) state.getPartialTick();
        if (entity.isActionPlaying()) {
            for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) {
                float[] p = entity.actionPose.computeIfAbsent(bone.getName(), name -> new float[9]);
                p[0] = bone.getRotX();
                p[1] = bone.getRotY();
                p[2] = bone.getRotZ();
                p[3] = bone.getPosX();
                p[4] = bone.getPosY();
                p[5] = bone.getPosZ();
                p[6] = bone.getScaleX();
                p[7] = bone.getScaleY();
                p[8] = bone.getScaleZ();
            }
            entity.actionEndedAt = now;
            return;
        }
        if (entity.actionPose.isEmpty()) {
            return;
        }
        double since = now - entity.actionEndedAt;
        if (since < 0.0 || since >= ACTION_OUT_TICKS || entity.isTailWhipping() || entity.getChargeState() == GodzillaEntity.CHARGE_GLOWING) {
            entity.actionPose.clear();
            return;
        }
        float k = (float) (since / ACTION_OUT_TICKS);
        k = k * k * (3.0F - 2.0F * k);
        for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) {
            float[] p = entity.actionPose.get(bone.getName());
            if (p == null) {
                continue;
            }
            bone.setRotX(turn(k, p[0], bone.getRotX()));
            bone.setRotY(turn(k, p[1], bone.getRotY()));
            bone.setRotZ(turn(k, p[2], bone.getRotZ()));
            bone.setPosX(Mth.lerp(k, p[3], bone.getPosX()));
            bone.setPosY(Mth.lerp(k, p[4], bone.getPosY()));
            bone.setPosZ(Mth.lerp(k, p[5], bone.getPosZ()));
            bone.setScaleX(Mth.lerp(k, p[6], bone.getScaleX()));
            bone.setScaleY(Mth.lerp(k, p[7], bone.getScaleY()));
            bone.setScaleZ(Mth.lerp(k, p[8], bone.getScaleZ()));
            // (not GeckoLib's doing: next frame it puts back what no clip moves, as ever)
            bone.resetStateChanges();
        }
    }

    /** From one angle to another (radians), the short way round. */
    private static float turn(float k, float from, float to) {
        float d = (to - from) % (2.0F * Mth.PI);
        if (d > Mth.PI) {
            d -= 2.0F * Mth.PI;
        } else if (d < -Mth.PI) {
            d += 2.0F * Mth.PI;
        }
        return to - d * (1.0F - k);
    }

    /** How far the beam is set down and forward in his head (model pixels), into his open mouth. */
    private static final float BEAM_DOWN = 1.5F;
    private static final float BEAM_FORWARD = 7.0F;
}
