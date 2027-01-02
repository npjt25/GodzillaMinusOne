package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.LivingMotion;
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
            pose(battle.pose(), (float) entity.battleIn(animationState.getPartialTick()));
            return;
        }
        double left = entity.battleLeft(animationState.getPartialTick());
        if (left > 0.0 && entity.lastBattleView() != null) {
            pose(entity.lastBattleView().pose(), (float) left);         // (and out of it into his own swimming)
            return;
        }
        float partial = animationState.getPartialTick();
        this.blend.apply(entity, getAnimationProcessor().getRegisteredBones(), entity.blendKey(), entity.blendTicks(), entity.tickCount + partial);
        if (entity.motion().alive() && Config.PROCEDURAL_MOVEMENT.get()) {        // (not a shape a player's in, nor a statue: they aren't ticked)
            live(entity, entity.motion(), partial);
        }
        if (!(entity instanceof GodzillaMinusZeroEntity)) {
            growl(entity, partial);
        }
        float sea = (float) entity.seaPosed(partial);
        if (sea > 0.0F) {
            // his breath at the surface of the sea has every joint of his, out of his swimming and back into it (aimed already;
            // its beam isn't this one: GodzillaRenderer.renderSeaBeam)
            pose(entity.seaPose(partial), sea);
            return;
        }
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
            float x = bone.getInitialSnapshot().getRotX() - (float) Math.toRadians(turn[0]);
            float y = bone.getInitialSnapshot().getRotY() - (float) Math.toRadians(turn[1]);
            float z = bone.getInitialSnapshot().getRotZ() + (float) Math.toRadians(turn[2]);
            if (k < 1.0F) {     // (the turn as a whole: angle by angle, King Ghidorah's heads swung right round as a scene let go of him)
                PoseBlend.turn(bone, new org.joml.Quaternionf().rotationZYX(z, y, x), k);
            } else {
                bone.setRotX(x);
                bone.setRotY(y);
                bone.setRotZ(z);
            }
            bone.setPosX(Mth.lerp(k, bone.getPosX(), (float) move[0]));
            bone.setPosY(Mth.lerp(k, bone.getPosY(), (float) move[1]));
            bone.setPosZ(Mth.lerp(k, bone.getPosZ(), (float) move[2]));
            bone.setScaleX(Mth.lerp(k, bone.getScaleX(), (float) pose.size(bone.getName(), 0)));
            bone.setScaleY(Mth.lerp(k, bone.getScaleY(), (float) pose.size(bone.getName(), 1)));
            bone.setScaleZ(Mth.lerp(k, bone.getScaleZ(), (float) pose.size(bone.getName(), 2)));
            bone.resetStateChanges();       // (not GeckoLib's doing: next frame it puts back what no clip moves, as ever)
        }
    }

    /** One thing he does going over into the next (GodzillaEntity.blendKey): an attack or a roar into his walk, his walk into a stand. */
    private final PoseBlend<GodzillaEntity> blend = new PoseBlend<>();
    private static final String[] TAIL = {"bone11", "bone13", "bone14", "bone16", "bone17", "bone18"};

    /**
     * What his body does of itself, on top of the clip he's playing (put on afresh every frame): his head turning to what
     * he's minding first, his neck after it, his chest last, his head kept steady over his walk; his tail swinging after
     * him, joint by joint; his chest and shoulders filling and falling; set low against a charge; thrown by a blow; his
     * head hung, breathing hard, when he's spent.
     */
    private void live(GodzillaEntity entity, LivingMotion m, float partial) {
        double free = 1.0 - m.weight(GodzillaEntity.BUSY, partial);
        double jolt = entity.getChargeState() == GodzillaEntity.CHARGE_GLOWING ? 0.0 : entity.jolt(partial);
        double t = entity.tickCount + partial;
        if (jolt > 0.0) {
            double side = entity.joltSide();
            turn("Chest", -5.0 * jolt, -7.0 * jolt * side, -5.0 * jolt * side);
            turn("Neck", 6.0 * jolt * Math.sin(t * 0.8), -6.0 * jolt * side, 0.0);
            turn("Head", 8.0 * jolt * Math.sin(t * 0.8 - 0.8), -8.0 * jolt * side * Math.cos(t * 0.6), 7.0 * jolt * side);
            turn("bone14", 0.0, 9.0 * jolt * side * Math.sin(t * 0.7), 0.0);
        }
        double strain = entity.strain(partial);
        if (strain > 0.0) {
            // (his arms and his tail, not his head: his beam's to go where he aims it)
            double shiver = Math.sin(t * 2.9) * 0.6 + Math.sin(t * 4.7 + 1.0) * 0.4;
            turn("Right_arm", 4.0 * strain * shiver, 0.0, 5.0 * strain + 2.0 * strain * shiver);
            turn("Left_arm", 4.0 * strain * shiver, 0.0, -5.0 * strain + 2.0 * strain * shiver);
            for (int i = 2; i < TAIL.length; i++) {
                turn(TAIL[i], 1.5 * strain * Math.sin(t * 1.7 - i), 2.2 * strain * Math.sin(t * 1.1 - i * 0.8), 0.0);
            }
        }
        if (free <= 0.0) {
            return;
        }
        double walking = m.weight(GodzillaEntity.WALKING, partial) * free;
        double swimming = m.weight(GodzillaEntity.SWIMMING, partial) * free;
        double spent = m.weight(GodzillaEntity.SPENT, partial) * free;
        double braced = m.weight(GodzillaEntity.BRACED, partial) * free * (1.0 - swimming);

        // his head: where he's looking, his neck after it; as level and as still as he can hold it over his own steps
        double sway = Math.toDegrees(swing("Body", 1) + swing("Chest", 1)) * walking;
        double roll = Math.toDegrees(swing("Body", 2) + swing("Chest", 2)) * walking;
        double sniff = m.habit(GodzillaEntity.SNIFFS, partial) * free * (1.0 - braced);
        double sniffing = Math.sin(m.through(GodzillaEntity.SNIFFS, partial) * Math.PI * 6.0);
        double[] share = {0.25, 0.3, 0.45};
        String[] neck = {"Neck", "neck2", "Head"};
        for (int i = 0; i < 3; i++) {
            double late = (2 - i) * 4.0;
            double yaw = Mth.clamp(m.lookYaw(late, partial), -65.0F, 65.0F) * free * share[i];
            double pitch = Mth.clamp(m.lookPitch(late, partial), -45.0F, 30.0F) * free * share[i] * (1.0 - 0.6 * swimming);
            turn(neck[i], pitch + (i == 0 ? 5.0 : i == 2 ? 6.0 : 0.0) * spent - (3.0 * i + 1.5 * sniffing * i) * sniff - (i == 0 ? 7.0 : 1.5) * braced,
                    yaw + sway * share[i] * 0.7 + 3.0 * i * sniffing * sniff, -roll * share[i] * 0.7);
        }

        // his chest: his breathing, harder when he's spent or hurt; coming round after his hips
        double hard = entity.breathesHard();
        double breath = Math.sin(entity.breathed(partial)) * free * (1.0 - 0.5 * swimming);
        double after = Math.sin(entity.breathed(partial) - 0.6) * free;
        double shoulders = m.habit(GodzillaEntity.ROLLS_SHOULDERS, partial) * free;
        double rolling = Math.sin(m.through(GodzillaEntity.ROLLS_SHOULDERS, partial) * Math.PI * 4.0) * shoulders;
        turn("Body", 3.0 * spent + 7.0 * braced, 0.0, 0.0);
        turn("Chest", -breath * (0.8 + 1.6 * hard) + 4.0 * braced, Mth.clamp(m.bodyLag(6.0, partial) * 0.25, -6.0, 6.0) * free + 2.5 * rolling, 0.0);
        double lift = after * (0.9 + 1.8 * hard);
        turn("Right_arm", -14.0 * braced + 3.0 * rolling, 0.0, lift + 3.0 * shoulders + 7.0 * braced);
        turn("Left_arm", -14.0 * braced - 3.0 * rolling, 0.0, -lift - 3.0 * shoulders - 7.0 * braced);

        // his tail, each joint of it a little after the one before
        double flick = m.habit(GodzillaEntity.FLICKS_TAIL, partial) * free * (1.0 - 0.7 * swimming);
        double before = 0.0;
        for (int i = 0; i < TAIL.length; i++) {
            double most = 8.0 + 6.0 * i;
            double here = Mth.clamp(m.bodyLag(5.0 + i * 2.6, partial), -most, most) * free;
            double pitch = Mth.clamp(m.climbLag(5.0 + i * 2.0, partial) * 14.0, -18.0, 18.0) / TAIL.length * free;
            turn(TAIL[i], pitch, here - before + (i > 3 ? 9.0 * flick * Math.sin(t * 0.55 - i * 0.9) : 0.0), 0.0);
            before = here;
        }
    }

    /** His mouth a little open, trembling, as he growls (not over a clip that has it further open). */
    private void growl(GodzillaEntity entity, float partial) {
        float k = entity.growl(partial);
        if (k > 0.0F) {
            double open = k * (11.0 + 2.0 * Math.sin((entity.tickCount + partial) * 1.9));
            getBone("Jew").filter(b -> b.getInitialSnapshot() != null).ifPresent(jaw ->
                    turn("Jew", Math.max(0.0, open - Math.toDegrees(jaw.getInitialSnapshot().getRotX() - jaw.getRotX())), 0.0, 0.0));
        }
    }

    /** How far {@code bone}'s turned from its rest (radians, as GeckoLib has it), about y (1) or z (2). */
    private float swing(String bone, int axis) {
        return getBone(bone).map(b -> b.getInitialSnapshot() == null ? 0.0F
                : axis == 1 ? b.getRotY() - b.getInitialSnapshot().getRotY() : b.getRotZ() - b.getInitialSnapshot().getRotZ()).orElse(0.0F);
    }

    /** A bone turned further, as its clips have it (degrees; +x nose down or a limb back, +y to its right). */
    private void turn(String bone, double x, double y, double z) {
        PoseBlend.add(this, bone, x, y, z);
    }

    /** How far the beam is set down and forward in his head (model pixels), into his open mouth. */
    private static final float BEAM_DOWN = 1.5F;
    private static final float BEAM_FORWARD = 7.0F;
}
