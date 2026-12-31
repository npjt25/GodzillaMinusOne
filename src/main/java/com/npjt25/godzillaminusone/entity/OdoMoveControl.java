package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * How the Odo Island Monster gets about (straight at where he's going: he goes through things): getting up to speed and
 * stopping over a second or so, wide round at a run and pulling up for a sharp turn, nothing of him turned at once.
 */
final class OdoMoveControl extends MoveControl {
    /** Blocks a tick that a pace of 1 comes to, squared (a mob's speed goes by the square of it; ground's drag). */
    private static final double GROUND = 0.98 / (1.0 - 0.546);
    private static final double RUN = 1.75;
    /** Within this of where he's going, he's there. */
    private static final double THERE = 1.0;
    private final OdoIslandMonsterEntity odo;
    /** How fast he's going (blocks a tick) and turning (degrees a tick). */
    private double speed;
    private float turning;
    private double least;
    private boolean facing;
    private float face;
    private float quickest;

    OdoMoveControl(OdoIslandMonsterEntity odo) {
        super(odo);
        this.odo = odo;
    }

    double speed() {
        return this.speed;
    }

    /** Turns to face {@code yaw} this tick, no quicker than {@code most} degrees, going somewhere or not. */
    void face(float yaw, float most) {
        this.facing = true;
        this.face = yaw;
        this.quickest = most;
    }

    /** Whips round to face {@code yaw}: in a quarter of a second, whatever his weight. */
    void whip(float yaw) {
        this.turning = 0.0F;
        this.odo.setYRot(this.odo.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - this.odo.getYRot()) * 0.5F, -45.0F, 45.0F));
    }

    /** Off to {@code x}, {@code z}: pulling up as he gets there, but no slower than {@code least} blocks a tick. */
    void go(double x, double z, double modifier, double least) {
        setWantedPosition(x, this.odo.getY(), z, modifier);
        this.least = least;
    }

    private double blocks(double modifier) {
        double pace = modifier * this.odo.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return pace * pace * GROUND;
    }

    @Override
    public void tick() {
        boolean momentum = Config.ODO_MOMENTUM.get();
        double full = blocks(RUN);
        double up = full / (momentum ? Math.max(1.0, Config.ODO_ACCELERATION.get() * 20.0) : 6.0);
        double down = full / (momentum ? Math.max(1.0, Config.ODO_DECELERATION.get() * 20.0 * (this.odo.isFrenzied() ? 1.4 : 1.0)) : 4.0);
        double want = 0.0;
        boolean going = this.operation == Operation.MOVE_TO;
        float off = 0.0F;
        if (going) {
            this.operation = Operation.WAIT;
            double dx = this.wantedX - this.odo.getX();
            double dz = this.wantedZ - this.odo.getZ();
            double left = Math.sqrt(dx * dx + dz * dz) - THERE;
            if (left > 0.0 && !this.odo.planted()) {
                off = Mth.wrapDegrees((float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F - this.odo.getYRot());
                want = blocks(this.speedModifier);
                want = Math.min(want, Math.max(Math.max(this.least, blocks(0.7)), Math.sqrt(2.0 * down * left)));
                // (so much of him doesn't come about at a run: he pulls up, and round, and off again)
                float sharp = Math.abs(off);
                want *= sharp > 100.0F ? 0.12 : sharp > 55.0F ? 0.35 : 1.0;
            }
        }
        this.least = 0.0;
        float most = momentum ? (float) Mth.clampedLerp(8.0, this.odo.isFrenzied() ? 3.2 : 4.0, this.speed / full) : 10.0F;
        if (this.facing) {
            off = Mth.wrapDegrees(this.face - this.odo.getYRot());
            most = Math.min(most, this.quickest);
            this.facing = false;
        }
        this.turning = Mth.approach(this.turning, Mth.clamp(off * 0.25F, -most, most), momentum ? 1.2F : 2.5F);
        if (Math.abs(this.turning) > 0.02F) {
            this.odo.setYRot(this.odo.getYRot() + this.turning);
        }
        this.speed = this.speed < want ? Math.min(want, this.speed + up) : Math.max(want, this.speed - down);
        if (this.speed < 0.004 || !this.odo.onGround() && !this.odo.isInWater() && !going) {
            this.speed = 0.0;
            this.odo.setSpeed(0.0F);
            this.odo.setZza(0.0F);
            return;
        }
        this.odo.setSpeed((float) Math.sqrt(this.speed / GROUND));
    }

    /** Stopped dead (burnt; or put somewhere else). */
    void halt() {
        this.speed = 0.0;
        this.turning = 0.0F;
        this.operation = Operation.WAIT;
        this.facing = false;
        this.odo.setSpeed(0.0F);
        this.odo.setZza(0.0F);
    }
}
