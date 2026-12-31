package com.npjt25.godzillaminusone.client.render;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LivingMotion;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * King Ghidorah's model (tools/make_ghidorah.py: geo, texture and animations). On top of whatever he's doing, each
 * head has a mind of its own: it looks about at its own pace (its own rhythms, out of step with the others), turns
 * towards what he's looking at (the middle head most, the outer two less, and not quite where it looks), and settles
 * down while he bites, roars or fires. A head cut off (KingGhidorahEntity.isSevered) isn't drawn, nor the top of its
 * neck (neck_*_8): its neck ends in a stump; growing back, they come out of it (regrow). His wing membranes are stretched over his wings as he's drawn (WingWebs).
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

    private final PoseBlend<KingGhidorahEntity> blend = new PoseBlend<>();
    private static final int TAIL = 10;

    @Override
    public void setCustomAnimations(KingGhidorahEntity entity, long instanceId, AnimationState<KingGhidorahEntity> state) {
        super.setCustomAnimations(entity, instanceId, state);
        boolean alive = entity.motion().alive();        // (not a shape a player's in, nor a statue: they aren't ticked)
        float t = (entity.tickCount + state.getPartialTick()) / 20.0F + (entity.getId() % 97);
        // (his entrance has its heads' every move worked out: they're left to it; anything else he does, they settle)
        // (and Roar 2's necks and heads are all its own: no looking about over it)
        float calm = entity.inEntrance() || entity.isDeadOrDying() || entity.getAction() == KingGhidorahEntity.ACTION_ROAR_2 ? 0.0F
                : entity.isBusy() ? 0.25F : 1.0F;
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        float follow = calm > 0.0F ? 1.0F : 0.0F;
        float lookYaw = data != null ? Mth.clamp(data.netHeadYaw(), -60.0F, 60.0F) * follow : 0.0F;
        float lookPitch = data != null ? Mth.clamp(data.headPitch(), -30.0F, 30.0F) * follow : 0.0F;
        float scene = (float) entity.scene().much(state.getPartialTick());
        if (scene > 0.0F) {
            // (in one of his scenes with Godzilla Minus Zero: every joint of his as it has him, his heads too)
            GodzillaModel.pose(this, entity.scene().pose(state.getPartialTick()), scene);
            calm *= 1.0F - scene;
            follow *= 1.0F - scene;
            lookYaw *= follow;
            lookPitch *= follow;
        }
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            float grown = entity.isSevered(head) ? entity.headGrowth(head, state.getPartialTick()) : 1.0F;
            getBone("neck_" + head.bone + "_8").ifPresent(b -> b.setHidden(grown <= 0.0F));
            if (scene <= 0.0F || grown < 1.0F) {       // (whole, it's the size the scene has it)
                regrow(head.bone, grown, t);
            }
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
        if (alive && com.npjt25.godzillaminusone.Config.PROCEDURAL_MOVEMENT.get() && entity.movesFreely()) {
            live(entity, entity.motion(), state.getPartialTick());
        }
        aimAlongBeams(entity, state.getPartialTick());
        if (alive) {
            // (last, so his heads' own looking about goes over from one move into the next too, not only his clips)
            this.blend.apply(entity, getAnimationProcessor().getRegisteredBones(), entity.blendKey(), entity.blendTicks(),
                    entity.tickCount + state.getPartialTick());
        }
        // (none of it GeckoLib's doing: next frame it puts back what no clip moves; left marked, his heads' turns piled up)
        getAnimationProcessor().getRegisteredBones().forEach(software.bernie.geckolib.core.animatable.model.CoreGeoBone::resetStateChanges);
        // his wing membranes stretched over his wings as they are now (whatever the animation, or a blend between two)
        WingWebs.solve(this);
    }

    /**
     * What his body does of itself, on top of the clip he's playing: his chest coming round after his hips, each tail
     * swinging after him in its own time, dragged up and down as he goes up and down, thrown back by a blow.
     */
    protected void live(KingGhidorahEntity entity, LivingMotion m, float partial) {
        double t = entity.tickCount + partial;
        double free = 1.0 - m.weight(KingGhidorahEntity.BUSY, partial);
        double flying = m.weight(KingGhidorahEntity.FLYING, partial);
        double twitch = m.habit(KingGhidorahEntity.TWITCH_TAIL, partial) * free;
        int whose = m.which(KingGhidorahEntity.TWITCH_TAIL, 2);
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_r_" : "_l_";
            double before = 0.0;
            for (int i = 1; i <= TAIL; i++) {
                double most = 7.0 + 2.5 * i;
                double here = Mth.clamp(m.bodyLag((side == 0 ? 7.0 : 10.0) + (i - 1) * 1.4, partial), -most, most) * (0.35 + 0.65 * free);
                double pitch = Mth.clamp(m.climbLag(6.0 + side * 3.0 + i, partial) * 10.0, -14.0, 14.0) / TAIL * flying;
                turn("tail" + s + i, pitch, here - before + (i > 6 && side == whose ? 7.0 * twitch * Math.sin(t * 1.1 - i * 0.7) : 0.0), 0.0);
                before = here;
            }
        }
        double settle = m.habit(KingGhidorahEntity.SETTLE_WINGS, partial) * Math.sin(t * 0.7) * free * (1.0 - flying);
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_r" : "_l";
            double sign = side == 0 ? 1.0 : -1.0;
            turn("wing_finger1" + s, 0.0, 0.0, sign * 2.2 * settle);
            turn("wing_finger3" + s, 0.0, 0.0, sign * -2.2 * settle);
        }
        double jolt = entity.jolt(partial);
        turn("chest", -7.0 * jolt, Mth.clamp(m.bodyLag(6.0, partial) * 0.2, -4.0, 4.0) * free, 3.0 * jolt * Math.sin(t * 0.9));
        if (jolt > 0.0) {
            for (int k = 0; k < 3; k++) {
                for (int seg = 1; seg <= 8; seg++) {
                    turn("neck_" + HEADS[k] + "_" + seg, jolt * (seg <= 4 ? -2.2 : 3.0) + jolt * 1.5 * Math.sin(t * 0.8 - seg * 0.5 + k), 0.0, 0.0);
                }
            }
        }
    }

    /** A bone turned further, as its clips have it (degrees; +x nose down or a limb back, +y to its right). */
    protected final void turn(String bone, double x, double y, double z) {
        PoseBlend.add(this, bone, x, y, z);
    }

    /**
     * A head cut off growing back, {@code k} of the way there (0 to 1; 1: whole, as he's any other time): the end of his neck
     * pushes out of the stump, thin at first, his head swelling out of the end of it, in surges, his neck writhing under it;
     * nearly whole, it throws its jaws open and roars, shaking, and settles.
     */
    private void regrow(String h, float k, float t) {
        // (surging: fast, then nearly still, five times over, and never back)
        float x = k < 1.0F ? k - 0.03F * Mth.sin(k * Mth.TWO_PI * 5.0F) : 1.0F;
        float neck = k < 1.0F ? 0.06F + 0.94F * smooth(x / 0.5F) : 1.0F;
        float skull = k < 1.0F ? (0.1F + 0.9F * smooth((x - 0.18F) / 0.6F)) * (1.0F + 0.07F * Mth.sin(Mth.PI * Mth.clamp((k - 0.7F) / 0.3F, 0.0F, 1.0F))) : 1.0F;
        getBone("neck_" + h + "_8").ifPresent(b -> scale(b, neck, k < 1.0F ? Mth.lerp(k, Math.min(1.0F, neck * 1.25F), 1.0F) : 1.0F));
        getBone("head_" + h).ifPresent(b -> scale(b, skull, skull));
        if (k <= 0.0F || k >= 1.0F) {
            return;
        }
        float writhe = Mth.sin(Mth.PI * k) * Mth.DEG_TO_RAD;
        for (int seg = 3; seg <= 8; seg++) {
            float bend = 5.0F * Mth.sin(t * 9.0F - seg * 0.8F) * writhe;
            float sway = 4.0F * Mth.sin(t * 6.1F - seg * 0.6F) * writhe;
            getBone("neck_" + h + "_" + seg).ifPresent(b -> {
                b.setRotX(b.getRotX() + bend);
                b.setRotZ(b.getRotZ() + sway);
            });
        }
        float roar = smooth((k - 0.72F) / 0.08F) * (1.0F - smooth((k - 0.93F) / 0.07F));
        getBone("jaw_" + h).ifPresent(b -> b.setRotX(b.getRotX() - 34.0F * Mth.DEG_TO_RAD * roar));
        getBone("head_" + h).ifPresent(b -> {
            b.setRotX(b.getRotX() + (16.0F * roar + 2.5F * roar * Mth.sin(t * 40.0F)) * Mth.DEG_TO_RAD);
            b.setRotZ(b.getRotZ() + 9.0F * Mth.sin(t * 13.0F) * writhe);
        });
    }

    private static void scale(GeoBone b, float wide, float high) {
        b.setScaleX(wide);
        b.setScaleY(high);
        b.setScaleZ(wide);
    }

    /** Firing (his gravity beams or his anti-gravity ones), each head faces the way its own beam goes, turned to it as it fires. */
    protected void aimAlongBeams(KingGhidorahEntity entity, float partialTick) {
        int action = entity.getAction();
        if (action != KingGhidorahEntity.ACTION_BEAM && action != KingGhidorahEntity.ACTION_LIFT) {
            return;
        }
        float t = entity.getActionTicks() + partialTick;
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            float over = KingGhidorahEntity.beamEndAt(action) + head.ordinal() * 2;
            float w = Math.min(smooth((t - head.fireAt + 6.0F) / 8.0F), 1.0F - smooth((t - over) / 10.0F));
            if (w > 0.0F && !entity.isSevered(head)) {
                Vec3 end = entity.beamEnd(head, entity.beamMouth(head), entity.getAim());
                face(entity, head, end.subtract(neckEnd(entity, head, partialTick)), w, partialTick);
            }
        }
    }

    /**
     * Where a head turns from, in the world: the end of its neck as it was last drawn (his real one, however he's posed: from
     * a guess at where his mouth is, a head was turned well off a beam that ends near him).
     */
    protected static Vec3 neckEnd(KingGhidorahEntity entity, KingGhidorahEntity.Head head, float partialTick) {
        Vec3 drawn = entity.drawnHeads[head.ordinal()];
        return drawn != null ? entity.getPosition(partialTick).add(drawn) : entity.beamMouth(head);
    }

    private static float smooth(float t) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** How far a head's thrown back as it fires, as a share of how wide its jaws are: its beam comes out between them. */
    private static final float THROWN_BACK = 0.3F;

    /**
     * Turns a head, and the top of its neck with it, to face along {@code way} (in the world), {@code w} (0 to 1) of the
     * way there from however his animation has it: worked out from his whole neck as it's bent now.
     */
    protected void face(KingGhidorahEntity entity, KingGhidorahEntity.Head head, Vec3 way, float w, float partialTick) {
        GeoBone bone = getBone("head_" + head.bone).orElse(null);
        double flat = Math.sqrt(way.x * way.x + way.z * way.z);
        if (bone == null || flat < 1.0E-3 && Math.abs(way.y) < 1.0E-3) {
            return;
        }
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float to = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.clamp(Mth.wrapDegrees(to - bodyYaw), -75.0F, 75.0F);
        float pitch = Math.min(80.0F, Math.max(-70.0F, (float) (Mth.atan2(way.y, flat) * Mth.RAD_TO_DEG))
                - THROWN_BACK * getBone("jaw_" + head.bone).map(GeoBone::getRotX).orElse(0.0F) * Mth.RAD_TO_DEG);
        float[] now = facing(bone);
        yaw = now[0] + Mth.wrapDegrees(yaw - now[0]) * w;
        pitch = Mth.lerp(w, now[1], pitch);
        // the top of its neck takes nearly half of it, the head the rest
        // (as a bone's turned: up is more about x, to his right less about y)
        float share = 0.1125F;
        float neckYaw = Mth.wrapDegrees(yaw - now[0]) * share;
        float neckPitch = (pitch - now[1]) * share;
        for (int seg = 5; seg <= 8; seg++) {
            getBone("neck_" + head.bone + "_" + seg).ifPresent(b -> {
                b.setRotY(b.getRotY() - neckYaw * Mth.DEG_TO_RAD);
                b.setRotX(b.getRotX() + neckPitch * Mth.DEG_TO_RAD);
            });
        }
        // (its neck's bent every way at once: that way as it is from the end of its neck, and the head turned to it)
        float up = Mth.cos(pitch * Mth.DEG_TO_RAD);
        Vector3f v = new Vector3f(Mth.sin(yaw * Mth.DEG_TO_RAD) * up, Mth.sin(pitch * Mth.DEG_TO_RAD), -Mth.cos(yaw * Mth.DEG_TO_RAD) * up);
        intoNeck(bone.getParent(), v);
        v.rotateZ(-bone.getRotZ());
        float y = (float) Mth.atan2(-v.x, -v.z);
        float x = (float) Math.asin(Mth.clamp(v.y, -1.0F, 1.0F));
        if (Math.abs(y) > Mth.HALF_PI) {
            // (further back than straight up from its neck: bent on over, not turned about)
            y -= Math.signum(y) * Mth.PI;
            x = Mth.PI - x;
        }
        bone.setRotY(y);
        bone.setRotX(x);
    }

    /** {@code v}, a way in his own space, as it is in {@code bone}'s as he's posed now. */
    private static void intoNeck(GeoBone bone, Vector3f v) {
        if (bone != null) {
            intoNeck(bone.getParent(), v);
            v.rotateZ(-bone.getRotZ()).rotateY(-bone.getRotY()).rotateX(-bone.getRotX());
        }
    }

    /** Which way a bone faces in his own space as he's posed now: degrees to his right, and up. */
    private static float[] facing(GeoBone bone) {
        Vector3f v = new Vector3f(0.0F, 0.0F, -1.0F);
        for (GeoBone b = bone; b != null; b = b.getParent()) {
            v.rotateX(b.getRotX()).rotateY(b.getRotY()).rotateZ(b.getRotZ());
        }
        return new float[] {(float) (Mth.atan2(v.x, -v.z) * Mth.RAD_TO_DEG), (float) (Math.asin(Mth.clamp(v.y, -1.0F, 1.0F)) * Mth.RAD_TO_DEG)};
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
            Vec3 eye = seen.getEyePosition(partialTick);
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
