package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimationState;

/**
 * G-Ghidorah's model (tools/make_g_ghidorah.py: geo/entity/g_ghidorah.geo.json, his texture and his animations, King
 * Ghidorah's and his own). Everything King Ghidorah's model does (his heads' minds of their own, his membranes), and as
 * he fires his triple atomic breath each head is thrown about by its own beam's recoil: turned and pitched (its neck's
 * top with it) to where its beam is going now (GGhidorahEntity.drawnBeamEnd, the server's), each on its own: so too, driven back by
 * Minus Zero's breath, up into the sky.
 */
public class GGhidorahModel extends KingGhidorahModel {
    public GGhidorahModel() {
        super(GodzillaMinusOne.id("g_ghidorah"));
    }

    @Override
    public void setCustomAnimations(KingGhidorahEntity entity, long instanceId, AnimationState<KingGhidorahEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        if (!(entity instanceof GGhidorahEntity g) || !g.beamsOut()) {
            return;
        }
        float partial = state.getPartialTick();
        float bodyYaw = Mth.rotLerp(partial, g.yBodyRotO, g.yBodyRot);
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            if (g.isSevered(head)) {
                continue;
            }
            Vec3 mouth = g.beamMouth(head);
            Vec3 d = g.drawnBeamEnd(head, partial).subtract(mouth);
            double flat = Math.sqrt(d.x * d.x + d.z * d.z);
            if (flat < 1.0E-3 && Math.abs(d.y) < 1.0E-3) {
                continue;
            }
            float to = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
            float yaw = Mth.clamp(Mth.wrapDegrees(to - bodyYaw), -75.0F, 75.0F);
            float pitch = Mth.clamp((float) (Mth.atan2(d.y, flat) * Mth.RAD_TO_DEG), -60.0F, 78.0F);
            // (its fire pose holds it level and ahead: its head takes most of the turn, the top of its neck the rest.
            // As a bone's turned here: up is more about x, to his right less about y: GodzillaModel's aim)
            float headYaw = -yaw * 0.55F;
            float headPitch = pitch * 0.55F;
            getBone("head_" + head.bone).ifPresent(b -> {
                b.setRotY(b.getRotY() + headYaw * Mth.DEG_TO_RAD);
                b.setRotX(b.getRotX() + headPitch * Mth.DEG_TO_RAD);
            });
            for (int seg = 5; seg <= 8; seg++) {
                float share = 0.1125F;
                getBone("neck_" + head.bone + "_" + seg).ifPresent(b -> {
                    b.setRotY(b.getRotY() - yaw * share * Mth.DEG_TO_RAD);
                    b.setRotX(b.getRotX() + pitch * share * Mth.DEG_TO_RAD);
                });
            }
        }
    }
}
