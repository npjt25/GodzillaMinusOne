package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.LivingMotion;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.OdoMove;
import com.npjt25.godzillaminusone.entity.OdoPose;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/**
 * The Odo Island Monster's model: one clip going over into the next, his neck bent to what he's biting at just as the
 * server has it (OdoPose), and what his body does of itself over it all: his head leading, his neck, his back and his
 * tail each a little after the last, how he holds himself by what he's about, his habits. Less of it the further off he is.
 */
public class OdoIslandMonsterModel extends DefaultedEntityGeoModel<OdoIslandMonsterEntity> {
    private static final ResourceLocation NORMAL = GodzillaMinusOne.id("textures/entity/odo_island_monster.png");
    private static final ResourceLocation BURNT = GodzillaMinusOne.id("textures/entity/odo_island_monster_burnt.png");
    /** From this far off (blocks): no habits; nothing but his clips, blended; not even that. */
    private static final double FAR = 64.0;
    private static final double FARTHER = 128.0;
    private static final double FARTHEST = 256.0;
    /** How much of a turn of his head each of OdoPose.NECK takes, and how long after his head (ticks). */
    private static final double[] LOOKS = {0.0, 0.0, 0.15, 0.2, 0.25, 0.4};
    private static final double[] AFTER = {7.0, 5.0, 3.2, 2.4, 1.6, 0.0};
    private static final String[] TAIL = {"bone", "bone3", "bone56", "bone44", "bone45", "bone46", "bone47", "bone48", "bone93"};
    /** How long after his body each joint of his tail comes round (ticks). */
    private static final double[] TRAILS = {0.0, 0.0, 9.0, 10.5, 12.0, 13.5, 16.0, 19.0, 22.0};

    private final PoseBlend<OdoIslandMonsterEntity> blend = new PoseBlend<>();

    public OdoIslandMonsterModel() {
        super(GodzillaMinusOne.id("odo_island_monster"));
    }

    @Override
    public ResourceLocation getTextureResource(OdoIslandMonsterEntity entity) {
        return entity.isBurnt() ? BURNT : NORMAL;
    }

    @Override
    public void setCustomAnimations(OdoIslandMonsterEntity odo, long instanceId, AnimationState<OdoIslandMonsterEntity> state) {
        super.setCustomAnimations(odo, instanceId, state);
        if (odo.drawnTick() == 0) {
            return;             // (in a picture: he's never moved)
        }
        float partial = state.getPartialTick();
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(odo.position());
        if (away > FARTHEST) {
            return;
        }
        this.blend.apply(odo, getAnimationProcessor().getRegisteredBones(), odo.blendKey(), odo.blendTicks(), odo.drawnTick() + partial);
        double[] aim = odo.aim(partial);
        if (aim[0] != 0.0 || aim[1] != 0.0) {
            chain(OdoPose.NECK, (i, r, parent) -> OdoPose.bent(parent, r, aim[0] * OdoPose.SHARE[i], aim[1] * OdoPose.SHARE[i]));
        }
        if (away < FARTHER && odo.motion().alive() && Config.ODO_PROCEDURAL.get() && !odo.isBurnt() && !odo.isDeadOrDying()) {
            live(odo, odo.motion(), partial, away < FAR);
        }
    }

    private void live(OdoIslandMonsterEntity odo, LivingMotion m, float partial, boolean near) {
        double t = odo.tickCount + partial;
        double seed = odo.getId() * 0.7;
        // (none of it as his jaws shut: they're where the server has them)
        double free = m.weight(OdoIslandMonsterEntity.FREE, partial)
                * (odo.getMove() == OdoMove.NONE ? 1.0 : 1.0 - Mth.clamp(odo.moveSeconds(partial) / 0.3, 0.0, 1.0));
        double low = m.weight(OdoIslandMonsterEntity.LOW, partial) * free;
        double tense = m.weight(OdoIslandMonsterEntity.TENSE, partial) * free;
        double raging = m.weight(OdoIslandMonsterEntity.RAGING, partial) * free;
        double listening = m.weight(OdoIslandMonsterEntity.LISTENING, partial) * free;
        double curious = m.weight(OdoIslandMonsterEntity.CURIOUS, partial) * free;
        double habits = near && Config.ODO_MANNERISMS.get() ? free : 0.0;
        double sniff = habits * m.habit(OdoIslandMonsterEntity.SNIFF, partial);
        double stretch = habits * m.habit(OdoIslandMonsterEntity.STRETCH_NECK, partial);
        double tilt = Math.max(curious, habits * m.habit(OdoIslandMonsterEntity.TILT, partial)) * (m.which(OdoIslandMonsterEntity.TILT, 2) == 0 ? 13.0 : -13.0);
        double round = habits * 42.0 * m.habit(OdoIslandMonsterEntity.LOOK_ROUND, partial) * Math.sin(2.0 * Math.PI * m.through(OdoIslandMonsterEntity.LOOK_ROUND, partial));
        double shake = habits * 16.0 * m.habit(OdoIslandMonsterEntity.SHAKE_HEAD, partial) * Math.sin(t * 1.5);
        double breath = Math.sin(odo.breathed(partial)) * free;
        double heave = 0.5 + 0.9 * tense + 1.0 * raging;

        chain(OdoPose.NECK, (i, r, parent) -> {
            if (i == 0) {
                return;
            }
            double ago = AFTER[i];
            boolean top = i == OdoPose.NECK.length - 1;
            double lag = m.climbLag(ago + 2.0, partial);       // (blocks a tick faster than now: he's pulling up)
            double down;
            double right = 0.0;
            double roll = 0.0;
            if (i == 1) {
                // his back: leant back as he pulls up, forward as he sets off; round after his neck; breathing
                down = Mth.clamp(-34.0 * lag, -9.0, 9.0) * free + 5.0 * low + 3.0 * tense + 0.8 * heave * breath;
                right = Mth.clamp(m.bodyLag(5.0, partial) * 0.3, -8.0, 8.0) * free;
                roll = Mth.clamp(-m.bodyLag(7.0, partial) * 0.2, -5.0, 5.0) * free;
            } else {
                double look = LOOKS[i];
                down = Mth.clamp(m.lookPitch(ago, partial), -40.0, 40.0) * look * free + Mth.clamp(20.0 * lag, -7.0, 7.0) * free
                        + (top ? -26.0 : 14.0) * low + (top ? -7.0 : 4.0) * tense - (top ? -4.0 : 4.0) * listening
                        + (top ? 2.0 : 13.0) * sniff + (top ? 6.0 * sniff * Math.sin(t * 0.9) : 0.0) - (top ? 0.0 : 6.0) * stretch
                        - 0.4 * heave * breath;
                right = (Mth.clamp(m.lookYaw(ago, partial), -70.0F, 70.0F) * free + round) * look + Mth.clamp(m.bodyLag(ago, partial) * 0.12, -5.0, 5.0) * free
                        + (top ? shake : 0.3 * shake) + 0.8 * free * LivingMotion.wander(t - ago, 60.0, seed);
                roll = top ? tilt : 0.15 * tilt;
            }
            OdoPose.swung(parent, r, down, right, roll);
        });
        PoseBlend.add(this, "bone5", 5.0 * listening + 4.0 * tense + 5.0 * raging + 1.5 * heave * (1.0 + breath) * Math.max(tense, 0.25)
                + 9.0 * habits * m.habit(OdoIslandMonsterEntity.OPEN_JAW, partial) + 4.0 * stretch, 0.0, 0.0);

        // his tail: where his body was facing, further back towards its tip; carried on past him as he pulls up; swaying
        double twitch = near && Config.ODO_MANNERISMS.get() ? m.habit(OdoIslandMonsterEntity.TWITCH_TAIL, partial) : 0.0;
        double still = 1.0 - 0.8 * Math.max(listening, low);
        double[] before = {0.0};
        chain(TAIL, (i, r, parent) -> {
            if (i < 2) {
                return;
            }
            double most = 6.0 + 9.0 * (i - 1);
            double here = Mth.clamp(m.bodyLag(TRAILS[i], partial), -most, most);
            double right = here - before[0] + still * (0.6 + 0.8 * tense) * LivingMotion.wander(t - 5.0 * i, 45.0 - 15.0 * tense, seed + 1.0)
                    + (i > 5 ? 8.0 * twitch * Math.sin(t * 0.9 - i) : 0.0);
            before[0] = here;
            OdoPose.swung(parent, r, Mth.clamp(14.0 * m.climbLag(TRAILS[i] * 0.6, partial), -3.0, 3.0), right, 0.0);
        });

        if (habits <= 0.0) {
            return;
        }
        double shut = m.habit(OdoIslandMonsterEntity.BLINK, partial);
        double flex = habits * m.habit(OdoIslandMonsterEntity.FLEX_CLAWS, partial);
        double scratch = habits * m.habit(OdoIslandMonsterEntity.SCRATCH, partial);
        for (String eye : new String[] {"bone51", "bone65"}) {
            if (shut > 0.0) {
                getBone(eye).ifPresent(b -> {
                    b.setScaleY((float) (1.0 - 0.9 * shut));
                    b.resetStateChanges();
                });
            }
        }
        for (String finger : new String[] {"bone59", "bone61", "bone36", "bone63", "bone41", "bone43", "bone55", "bone67"}) {
            PoseBlend.add(this, finger, 26.0 * flex, 0.0, 0.0);
        }
        // (one foot raking the ground)
        double rake = Math.sin(t * 0.45);
        PoseBlend.add(this, "bone7", scratch * (-9.0 + 9.0 * rake), 0.0, 0.0);
        PoseBlend.add(this, "bone8", scratch * (12.0 - 8.0 * rake), 0.0, 0.0);
    }

    @FunctionalInterface
    private interface Joint {
        void turn(int i, Vector3d r, Quaterniond parent);
    }

    /** {@code bones}, each the parent of the next, from his root out: each turned by {@code by}, given how what it hangs from is turned. */
    private void chain(String[] bones, Joint by) {
        Quaterniond world = new Quaterniond();
        for (int i = 0; i < bones.length; i++) {
            var bone = getBone(bones[i]).orElse(null);
            if (bone == null) {
                return;
            }
            Vector3d r = new Vector3d(bone.getRotX(), bone.getRotY(), bone.getRotZ());
            Vector3d was = new Vector3d(r);
            by.turn(i, r, world);
            if (!r.equals(was)) {
                bone.setRotX((float) r.x);
                bone.setRotY((float) r.y);
                bone.setRotZ((float) r.z);
                bone.resetStateChanges();
            }
            world.mul(new Quaterniond().rotationZYX(r.z, r.y, r.x));
        }
    }
}
