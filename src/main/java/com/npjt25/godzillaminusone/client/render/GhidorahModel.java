package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.LivingMotion;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

import java.util.Map;

/**
 * Ghidorah's model (tools/make_wyvern.py: geo, texture and animations). The meteor it arrives in is part of it (the
 * meteor bone and the slabs under it), shown only in its entrance. Its wing membranes are stretched over its wings as
 * it's drawn (WingWebs).
 */
public class GhidorahModel extends DefaultedEntityGeoModel<GhidorahEntity> {
    private static final int NECK = 8;
    /** How much of a turn of its head each joint of its neck takes, from its chest up; its head the rest. */
    private static final double[] NECK_SHARE = {0.03, 0.04, 0.05, 0.06, 0.08, 0.10, 0.12, 0.14};
    private static final double HEAD_SHARE = 0.38;
    private static final int TAIL = 12;
    /** Its wings held up and out (tools/make_wyvern.py's DISPLAY). */
    private static final Map<String, double[]> OPEN = Map.of("wing_shoulder", new double[] {0.0, -14.0, 36.0}, "wing_upper", new double[] {0.0, 0.0, 8.0},
            "wing_fore", new double[] {0.0, 0.0, -8.0}, "wing_hand", new double[] {0.0, 0.0, 6.0}, "wing_finger1", new double[] {0.0, 0.0, 12.0},
            "wing_finger2", new double[] {0.0, 0.0, 0.0}, "wing_finger3", new double[] {0.0, 0.0, -12.0});

    private final PoseBlend<GhidorahEntity> blend = new PoseBlend<>();

    public GhidorahModel() {
        super(GodzillaMinusOne.id("ghidorah"));
    }

    @Override
    public void setCustomAnimations(GhidorahEntity entity, long instanceId, AnimationState<GhidorahEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        // (its 0.1.0 entrance's meteor, part of the model; not in a real meteor's breakout: GhidorahMeteor's rock is there)
        boolean meteor = entity.getPhase() == GhidorahEntity.Phase.ENTRANCE;
        getBone("meteor").ifPresent(b -> b.setHidden(!meteor));
        if (entity.motion().alive()) {      // (not a shape a player's in, nor one in a picture: they aren't ticked)
            float partial = state.getPartialTick();
            if (Config.PROCEDURAL_MOVEMENT.get() && !entity.isDeadOrDying() && !entity.inEntrance()) {
                live(entity, entity.motion(), partial);
            }
            this.blend.apply(entity, getAnimationProcessor().getRegisteredBones(), entity.blendKey(), entity.blendTicks(), entity.tickCount + partial);
        }
        // its wing membranes stretched over its wings as they are now (whatever the animation, or a blend between two)
        WingWebs.solve(this);
    }

    /** What its body does of itself, on top of the clip it's playing. */
    private void live(GhidorahEntity entity, LivingMotion m, float partial) {
        double t = entity.tickCount + partial;
        double seed = entity.getId() * 0.7;
        double gaze = m.weight(GhidorahEntity.GAZING, partial);
        double stalk = m.weight(GhidorahEntity.STALKING, partial);
        double curious = m.weight(GhidorahEntity.CURIOUS, partial);
        double hurt = m.weight(GhidorahEntity.HURT, partial);
        double flying = m.weight(GhidorahEntity.FLYING, partial);
        double speed = m.weight(GhidorahEntity.AT_SPEED, partial);
        double standing = 1.0 - flying;
        double round = 36.0 * m.habit(GhidorahEntity.LOOK_ROUND, partial) * Math.sin(2.0 * Math.PI * m.through(GhidorahEntity.LOOK_ROUND, partial));
        double sniff = m.habit(GhidorahEntity.SNIFF, partial) * standing;
        double stretch = m.habit(GhidorahEntity.STRETCH_NECK, partial);
        double low = Math.max(stalk, curious * 0.7) * standing;
        // flying: stretched out as it gathers speed; its feet down and forward, its tail low, as it brakes
        double surge = entity.surge(partial) * flying * gaze;
        double haste = Math.max(0.0, surge);
        double brake = Math.max(0.0, -surge);

        // its neck, each joint a little behind the one above it, its head first
        for (int i = 1; i <= NECK; i++) {
            double ago = 4.8 - (i - 1) * 3.2 / (NECK - 1);
            double share = NECK_SHARE[i - 1];
            double pitch = m.lookPitch(ago, partial) * share * gaze + (i <= 3 ? 9.0 : i >= 6 ? -7.0 : 0.0) * low
                    + (i <= 5 ? 13.0 : 2.0) * sniff - (i >= 5 ? 4.0 : 1.5) * stretch
                    + hurt * 1.3 * Math.sin(t * 0.16 - i * 0.5) + (i <= 3 ? 2.5 : i >= 6 ? -2.5 : 0.0) * (haste - brake);
            double yaw = (m.lookYaw(ago, partial) * gaze + round) * share + 5.0 * sniff * Math.sin(t * 0.11 - i * 0.3) * (i >= 5 ? 1.0 : 0.0);
            turn("neck_" + i, pitch, yaw, 0.0);
        }
        turn("head", m.lookPitch(0.0, partial) * HEAD_SHARE * gaze + 14.0 * stretch + 8.0 * sniff,
                (m.lookYaw(0.0, partial) * gaze + round) * HEAD_SHARE,
                13.0 * Math.max(curious, m.habit(GhidorahEntity.TILT, partial)) + 2.0 * hurt * LivingMotion.wander(t, 50.0, seed));
        turn("jaw", entity.agape + 11.0 * m.habit(GhidorahEntity.OPEN_JAW, partial) + 5.0 * stretch + hurt * (4.0 + 3.0 * Math.sin(t * 0.16)), 0.0, 0.0);
        double shut = m.habit(GhidorahEntity.BLINK, partial);
        if (shut > 0.0) {
            getBone("eyes").ifPresent(b -> {
                b.setScaleY((float) (1.0 - 0.94 * shut));
                b.resetStateChanges();
            });
        }

        // its body, a little behind; breathing hard when it's hurt, and favouring one side
        turn("chest", 0.0, Mth.clamp(m.bodyLag(6.0, partial) * 0.25, -6.0, 6.0), hurt * standing * 2.2 * Math.sin(t * 0.11));
        double breath = hurt * 0.022 * Math.sin(t * 0.16);
        getBone("chest").ifPresent(b -> {
            b.setScaleX((float) (b.getScaleX() * (1.0 + breath)));
            b.setScaleY((float) (b.getScaleY() * (1.0 + breath)));
            b.resetStateChanges();
        });

        // its tail: where its body was facing, further back towards its tip, and dragged up and down as it goes up and down
        double before = 0.0;
        double twitch = m.habit(GhidorahEntity.TWITCH_TAIL, partial);
        for (int i = 1; i <= TAIL; i++) {
            double most = 10.0 + 3.0 * i;
            double here = Mth.clamp(m.bodyLag(8.0 + (i - 1) * 12.0 / (TAIL - 1), partial), -most, most);
            double pitch = Mth.clamp(m.climbLag(6.0 + i, partial) * 14.0, -14.0, 14.0) / TAIL - 1.6 * brake;
            turn("tail_" + i, pitch, (here - before) * (1.0 - 0.5 * haste) + (i > 7 ? 7.0 * twitch * Math.sin(t * 1.1 - i * 0.7) : 0.0), 0.0);
            before = here;
        }

        // its wings: settled, opened for a moment, its claws flexed; flying, no two beats quite alike, nor its two wings
        double open = 0.34 * m.habit(GhidorahEntity.OPEN_WINGS, partial) * standing;
        double settle = m.habit(GhidorahEntity.SETTLE_WINGS, partial) * Math.sin(t * 0.7) * standing;
        double flex = 13.0 * m.habit(GhidorahEntity.FLEX_CLAWS, partial) * standing;
        double falter = m.habit(GhidorahEntity.FALTER, partial) * hurt * flying;
        double fold = 6.0 * stalk * standing;
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_r" : "_l";
            double sign = side == 0 ? 1.0 : -1.0;
            if (open > 0.0) {
                OPEN.forEach((name, to) -> getBone(name + s).ifPresent(b -> {
                    PoseBlend.turn(b, new Quaternionf().rotationZYX((float) Math.toRadians(sign * to[2]), (float) Math.toRadians(-sign * to[1]),
                            (float) Math.toRadians(-to[0])), (float) open);
                    b.resetStateChanges();
                }));
            }
            turn("wing_finger1" + s, 0.0, 0.0, sign * (2.5 * settle - fold * 0.5));
            turn("wing_finger3" + s, 0.0, 0.0, sign * (-2.5 * settle + fold * 0.5));
            turn("wing_claw" + s, 0.0, 0.0, sign * flex);
            turn("leg_toes" + s, flex * 0.5, 0.0, 0.0);
            turn("leg_thigh" + s, 8.0 * Math.max(0.0, speed - 0.4) * flying + 9.0 * haste - 16.0 * brake, 0.0, 0.0);
            double more = flying * (0.10 * LivingMotion.wander(t, 47.0, seed) + 0.05 * LivingMotion.wander(t, 31.0, seed + 2.0 * sign));
            double drop = falter * (side == 0 ? -4.0 : -15.0);
            getBone("wing_shoulder" + s).ifPresent(b -> {
                b.setRotZ((float) (b.getRotZ() * (1.0 + more) + Math.toRadians(sign * drop)));
                b.resetStateChanges();
            });
        }

        // the air it's in
        turn("root", 0.8 * flying * LivingMotion.wander(t, 23.0, seed + 1.0), 0.0,
                flying * (1.3 * LivingMotion.wander(t, 29.0, seed)) + 7.0 * falter);
    }

    /** {@code bone} turned further, as its clips have it (degrees; +x nose down or a limb back, +y to its right). */
    private void turn(String bone, double x, double y, double z) {
        PoseBlend.add(this, bone, x, y, z);
    }
}
