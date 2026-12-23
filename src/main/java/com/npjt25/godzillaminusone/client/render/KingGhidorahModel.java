package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * King Ghidorah's model (tools/make_ghidorah.py: geo, texture and animations). On top of whatever he's doing, each
 * head has a mind of its own: it looks about at its own pace (its own rhythms, out of step with the others), turns
 * towards what he's looking at (the middle head most, the outer two less, and not quite where it looks), and settles
 * down while he bites, roars or fires. A head cut off (KingGhidorahEntity.isSevered) isn't drawn, nor the top of its
 * neck (neck_*_8): its neck ends in a stump. His wing membranes are stretched over his wings as he's drawn (WingWebs).
 */
public class KingGhidorahModel extends DefaultedEntityGeoModel<KingGhidorahEntity> {
    /** Per head (middle, right, left): yaw and pitch rhythms (radians a second), phases, how far it wanders, how much it follows his gaze. */
    private static final float[][] MINDS = {
            {0.53F, 0.31F, 0.0F, 1.0F, 0.75F},
            {0.71F, 0.43F, 2.1F, 1.25F, 0.5F},
            {0.37F, 0.59F, 4.0F, 1.15F, 0.5F}};
    private static final String[] HEADS = {"c", "r", "l"};

    public KingGhidorahModel() {
        super(GodzillaMinusOne.id("king_ghidorah"));
    }

    /** (G-Ghidorah's: his own geo, texture and animations, under his name) */
    protected KingGhidorahModel(net.minecraft.resources.ResourceLocation id) {
        super(id);
    }

    @Override
    public void setCustomAnimations(KingGhidorahEntity entity, long instanceId, AnimationState<KingGhidorahEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        float t = (entity.tickCount + state.getPartialTick()) / 20.0F + (entity.getId() % 97);
        // (his entrance has its heads' every move worked out: they're left to it; anything else he does, they settle)
        // (and Roar 2's necks and heads are all its own: no looking about over it)
        float calm = entity.inEntrance() || entity.isDeadOrDying() || entity.getAction() == KingGhidorahEntity.ACTION_ROAR_2 ? 0.0F
                : entity.isBusy() ? 0.25F : 1.0F;
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float follow = calm > 0.0F ? 1.0F : 0.0F;
        float lookYaw = data != null ? Mth.clamp(data.netHeadYaw(), -60.0F, 60.0F) * follow : 0.0F;
        float lookPitch = data != null ? Mth.clamp(data.headPitch(), -30.0F, 30.0F) * follow : 0.0F;
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            boolean severed = entity.isSevered(head);
            getBone("neck_" + head.bone + "_8").ifPresent(b -> b.setHidden(severed));
        }
        // curious about a player: his left head bent down to him, looking him over (KingGhidorahEntity.curiousOf), its
        // look coming on and going off smoothly
        float[] stare = stare(entity, state.getPartialTick());
        for (int k = 0; k < 3; k++) {
            float[] m = MINDS[k];
            // its own glances about: a slow sweep, a quicker twitch, now and then a long look one way
            float yaw = (14.0F * Mth.sin(t * m[0] + m[2]) + 5.0F * Mth.sin(t * m[0] * 3.7F + m[2] * 1.3F)
                    + 8.0F * Mth.sin(t * 0.11F + m[2]) * Mth.sin(t * 0.11F + m[2])) * m[3] * calm;
            float pitch = (6.0F * Mth.sin(t * m[1] + m[2] * 0.7F) + 2.0F * Mth.sin(t * m[1] * 2.9F)) * m[3] * calm;
            float tilt = 6.0F * Mth.sin(t * m[1] * 0.8F + m[2]) * calm;
            float followYaw = lookYaw * m[4] * (k == 0 ? 1.0F : 0.85F);
            float followPitch = lookPitch * m[4];
            String h = HEADS[k];
            float headYaw = yaw * 0.55F + followYaw * 0.6F;
            float headPitch = pitch * 0.6F + followPitch * 0.6F;
            if (k == 2 && stare[0] > 0.0F) {
                float w = stare[0];
                headYaw = Mth.lerp(w, headYaw, stare[1] * 0.45F);
                headPitch = Mth.lerp(w, headPitch, stare[2] * 0.5F);
                tilt = Mth.lerp(w, tilt, 14.0F + 8.0F * Mth.sin(t * 0.7F));
                yaw *= 1.0F - w;
                pitch *= 1.0F - w;
                followYaw *= 1.0F - w;
                followPitch *= 1.0F - w;
                for (int seg = 2; seg <= 8; seg++) {
                    // (his neck lowering his head to him, turned his way down its top)
                    float bend = (seg <= 4 ? 0.12F : 0.06F) * stare[2] * w;
                    float turn = (seg >= 5 ? 0.1F : 0.0F) * stare[1] * w;
                    getBone("neck_l_" + seg).ifPresent(b -> {
                        b.setRotX(b.getRotX() + bend * Mth.DEG_TO_RAD);
                        b.setRotY(b.getRotY() + turn * Mth.DEG_TO_RAD);
                    });
                }
            }
            float tiltFinal = tilt;
            float yawFinal = headYaw;
            float pitchFinal = headPitch;
            getBone("head_" + h).ifPresent(b -> {
                b.setRotY(b.getRotY() + yawFinal * Mth.DEG_TO_RAD);
                b.setRotX(b.getRotX() + pitchFinal * Mth.DEG_TO_RAD);
                b.setRotZ(b.getRotZ() + tiltFinal * Mth.DEG_TO_RAD);
            });
            // the rest of the turn spread down the top of its neck
            for (int seg = 5; seg <= 8; seg++) {
                float share = (seg - 4) / 10.0F;
                float neckYaw = (yaw * 0.45F + followYaw * 0.4F) * share;
                float neckPitch = (pitch * 0.4F + followPitch * 0.4F) * share;
                getBone("neck_" + h + "_" + seg).ifPresent(b -> {
                    b.setRotY(b.getRotY() + neckYaw * Mth.DEG_TO_RAD);
                    b.setRotX(b.getRotX() + neckPitch * Mth.DEG_TO_RAD);
                });
            }
        }
        // his wing membranes stretched over his wings as they are now (whatever the animation, or a blend between two)
        WingWebs.solve(this);
    }

    /**
     * His left head's look at the player he's curious about: {how much (0 to 1), its turn to them (degrees, to his
     * left +), how far up it looks (degrees; down at them, mostly: less than 0)}. Smoothed (on him, for this client: it comes on and goes off over
     * about a second).
     */
    private static float[] stare(KingGhidorahEntity entity, float partialTick) {
        int id = entity.curiousOf();
        net.minecraft.world.entity.Entity seen = id >= 0 ? entity.level().getEntity(id) : null;
        float now = entity.tickCount + partialTick;
        float dt = Mth.clamp(now - entity.stareTime, 0.0F, 10.0F);
        entity.stareTime = now;
        float want = seen != null ? 1.0F : 0.0F;
        entity.stareBlend += (want - entity.stareBlend) * (1.0F - (float) Math.exp(-dt * 0.15F));
        if (seen != null) {
            net.minecraft.world.phys.Vec3 eye = seen.getEyePosition(partialTick);
            double dx = eye.x - entity.getX();
            double dz = eye.z - entity.getZ();
            float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            float to = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
            entity.stareYaw = Mth.clamp(Mth.wrapDegrees(to - bodyYaw), -80.0F, 80.0F);
            double headY = entity.getY() + KingGhidorahEntity.REAL_HEIGHT * 0.8;
            entity.starePitch = Mth.clamp((float) (Mth.atan2(headY - eye.y, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG), -20.0F, 70.0F);
        }
        // (as a bone's turned: to his right is less about y, down less about x)
        return new float[] {entity.stareBlend, -entity.stareYaw, -entity.starePitch};
    }
}
