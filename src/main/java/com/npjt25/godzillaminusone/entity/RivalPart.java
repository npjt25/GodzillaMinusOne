package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The part one of them, Godzilla Minus Zero or King Ghidorah, has in a scene of theirs ({@link RivalScene}), on both sides:
 * moved by it every tick while it's on, and (client) posed by it, taken up out of what he was at and let go into what he's at
 * next without a jump.
 */
public final class RivalPart {
    private final Mob who;
    private final boolean king;
    @Nullable
    private RivalScene scene;
    // (client) how it last had him, and when it let him go
    @Nullable
    private ModelPoses.Pose last;
    @Nullable
    private RivalScene was;
    private double overAt = Double.NaN;
    private double posedAt = Double.NaN;

    RivalPart(Mob who) {
        this.who = who;
        this.king = who instanceof KingGhidorahEntity;
    }

    @Nullable
    public RivalScene scene() {
        return this.scene;
    }

    public boolean on() {
        return this.scene != null;
    }

    /** Told of one, or (an empty tag) that it's over. */
    void take(CompoundTag tag) {
        RivalScene now = RivalScene.load(tag);
        if (now == null && this.scene != null) {
            this.was = this.scene;
            if (this.who.level().isClientSide) {
                this.last = this.scene.pose(this.scene.n(this.who.level()), this.king);
                this.overAt = ScriptClock.now(this.who.level());
            }
        }
        this.scene = now;
        this.posedAt = Double.NaN;
        this.who.noPhysics = now != null;
        if (now != null) {
            this.who.setNoGravity(false);
        }
    }

    /** (Both sides, once a tick) where it has him now. */
    void place() {
        RivalScene scene = this.scene;
        if (scene == null) {
            return;
        }
        double n = scene.n(this.who.level());
        Vec3 at = scene.place(n, this.king);
        float yaw = scene.yaw(n, this.king);
        Vec3 before = this.who.position();
        this.who.setPos(at.x, at.y, at.z);
        while (yaw - this.who.yRotO >= 180.0F) {
            this.who.yRotO += 360.0F;
        }
        while (yaw - this.who.yRotO < -180.0F) {
            this.who.yRotO -= 360.0F;
        }
        this.who.setYRot(yaw);
        this.who.yBodyRotO = this.who.yRotO;
        this.who.yHeadRotO = this.who.yRotO;
        this.who.yBodyRot = yaw;
        this.who.yHeadRot = yaw;
        this.who.setXRot(0.0F);
        this.who.setDeltaMovement(at.subtract(before));
        this.who.resetFallDistance();
        this.who.setOnGround(!this.king || at.y - scene.ground(n) < 1.0);
        if (!this.who.level().isClientSide) {
            this.who.hasImpulse = true;
        }
    }

    private double blend(RivalScene scene) {
        return scene.kind() == RivalSceneScript.Kind.FIRST_CONTACT ? 20.0 : 8.0;
    }

    /** (Client) every joint of his as it has him this frame; null: it hasn't. */
    @Nullable
    public ModelPoses.Pose pose(float partialTick) {
        if (this.scene == null) {
            return this.last;
        }
        double n = this.scene.n(this.who.level(), partialTick);
        if (n != this.posedAt || this.last == null) {
            this.last = this.scene.pose(n, this.king);
            this.posedAt = n;
        }
        return this.last;
    }

    /** (Client) how much of him's as {@link #pose} has him: 0 none, 1 all. */
    public double much(float partialTick) {
        double now = ScriptClock.now(this.who.level(), partialTick);
        if (this.scene != null) {
            return TakaoBattle.ramp(now - this.scene.start(), 0.0, blend(this.scene));
        }
        return Double.isNaN(this.overAt) ? 0.0 : 1.0 - TakaoBattle.ramp(now - this.overAt, 0.0, blend(this.was) + 8.0);
    }

    /** (Client) a place on him as he's drawn this frame, in the world; only while it's on. */
    public Vec3 at(String point, float partialTick) {
        return ModelPoses.world(this.who.getPosition(partialTick), net.minecraft.util.Mth.rotLerp(partialTick, this.who.yBodyRotO, this.who.yBodyRot),
                pose(partialTick).at(point, RivalScene.scale(this.king)));
    }
}
