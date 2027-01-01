package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.client.render.ShinseiMaruRenderer;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * How whoever's at the Shinsei Maru's stern gun is drawn: standing square behind it, feet planted, leaning in a little,
 * a hand on each of its grips wherever it points, rocked back by each round and the grips with them. Set on the plain
 * body, so the skin's outer layer and armour (which copy it) follow; from what every client has of the boat already.
 * And whoever has her wheel: facing her bow, however they look round her.
 */
public final class GunnerPose {
    /** A player is drawn at 15/16 of their model's size, and the model stands this far (its own blocks) below its origin. */
    private static final double SIZE = 0.9375;
    private static final double STANDS = 1.501;
    /** Shoulder to palm (model pixels). */
    private static final double ARM = 10.0;

    public static void pose(HumanoidModel<?> model, LivingEntity gunner, float ageInTicks) {
        if (!(gunner.getVehicle() instanceof ShinseiMaruEntity boat)) {
            return;
        }
        if (boat.getControllingPassenger() == gunner) {
            model.head.setRotation(0.0F, 0.0F, 0.0F);       // (at her wheel: eyes front, wherever they're looking)
            model.hat.copyFrom(model.head);
            return;
        }
        if (boat.getGunner() != gunner) {
            return;
        }
        float partialTick = Mth.clamp(ageInTicks - gunner.tickCount, 0.0F, 1.0F);
        float kick = boat.recoil(partialTick);
        TakaoPose pose = boat.pose(partialTick);
        Vec3 gun = boat.gunOnHer(partialTick);
        Vec3 right = new Vec3(-gun.z, 0.0, gun.x).normalize();       // (across it, level on her)
        Vec3 up = right.cross(gun);
        up = up.y < 0.0 ? up.scale(-1.0) : up;
        Vec3 grips = ShinseiMaruEntity.GUN_PIVOT.subtract(gun.scale(ShinseiMaruEntity.GRIP_BACK + ShinseiMaruRenderer.KICK * kick))
                .subtract(up.scale(ShinseiMaruEntity.GRIP_DOWN));
        Vec3 one = onModel(pose.at(grips.add(right.scale(ShinseiMaruEntity.GRIP_SIDE))), gunner, partialTick);
        Vec3 other = onModel(pose.at(grips.subtract(right.scale(ShinseiMaruEntity.GRIP_SIDE))), gunner, partialTick);
        Vec3 left = one.x > other.x ? one : other;      // (a model's left arm is at x > 0)
        Vec3 rightHand = one.x > other.x ? other : one;
        // he leans in from the hips, just as far as he has to to reach
        double lean = 0.1 - 0.07 * kick;
        while (lean < 0.6 && Math.max(shoulder(5.0, lean).distanceTo(left), shoulder(-5.0, lean).distanceTo(rightHand)) > ARM) {
            lean += 0.02;
        }
        Vec3 neck = shoulder(0.0, lean).add(0.0, -2.0, 0.0);
        model.body.setPos(0.0F, (float) neck.y, (float) neck.z);
        model.body.setRotation((float) lean, 0.0F, 0.0F);
        model.head.setPos(0.0F, (float) neck.y, (float) neck.z);
        model.hat.copyFrom(model.head);
        reach(model.leftArm, shoulder(5.0, lean), left);
        reach(model.rightArm, shoulder(-5.0, lean), rightHand);
        plant(model.leftLeg, 1.0F);
        plant(model.rightLeg, -1.0F);
    }

    /** A shoulder (the model's: pixels, down, its back at z > 0), {@code x} to the left, leaning forward {@code lean} from the hips. */
    private static Vec3 shoulder(double x, double lean) {
        return new Vec3(x, 2.0 + 12.0 * (1.0 - Math.cos(lean)), -12.0 * Math.sin(lean));
    }

    private static void reach(ModelPart arm, Vec3 shoulder, Vec3 hand) {
        Vec3 to = hand.subtract(shoulder).normalize();
        arm.setPos((float) shoulder.x, (float) shoulder.y, (float) shoulder.z);
        arm.setRotation((float) -Math.acos(Mth.clamp(to.y, -1.0, 1.0)), (float) Mth.atan2(-to.x, -to.z), 0.0F);
    }

    private static void plant(ModelPart leg, float side) {
        leg.setPos(1.9F * side, 12.0F, 0.0F);
        leg.setRotation(0.12F * side, -0.12F * side, -0.05F * side);
    }

    /** A place in the world, on the model of {@code who} as they're drawn (LivingEntityRenderer's turning and scaling, undone). */
    private static Vec3 onModel(Vec3 at, LivingEntity who, float partialTick) {
        Vec3 off = at.subtract(who.getPosition(partialTick));
        double yaw = Math.toRadians(Mth.rotLerp(partialTick, who.yBodyRotO, who.yBodyRot));
        double ahead = off.z * Math.cos(yaw) - off.x * Math.sin(yaw);
        double toLeft = off.x * Math.cos(yaw) + off.z * Math.sin(yaw);
        return new Vec3(toLeft / SIZE * 16.0, (STANDS - off.y / SIZE) * 16.0, -ahead / SIZE * 16.0);
    }

    private GunnerPose() {
    }
}
