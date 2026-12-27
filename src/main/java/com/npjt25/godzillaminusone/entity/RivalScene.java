package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One scene of Godzilla Minus Zero's and King Ghidorah's as each of the two carries it (synced once, as it begins, to everyone
 * who can see either): which, the game time it began, who's in it (entity ids), and how it lies in the world. Where they are and
 * how they hold themselves follows from that and the time alone, so whoever comes late sees it as it is by then.
 *
 * @param origin   its own origin (RivalSceneScript), Godzilla's feet on the ground there; {@code yaw}: the way it (and he) faces
 * @param distance how far off King Ghidorah stands to begin with (first contact)
 * @param kingY    the ground he's on as it begins, and {@code landY} where he comes down (blocks, the world's)
 * @param zeroOff  how far off his place in it Godzilla was as it took him (world's axes) and {@code zeroTurn} (degrees): gone over the first moments; King Ghidorah's likewise
 */
public record RivalScene(RivalSceneScript.Kind kind, long start, int zero, int king, Vec3 origin, float yaw, double distance, double kingY, double landY,
                         Vec3 zeroOff, float zeroTurn, Vec3 kingOff, float kingTurn) {
    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Kind", this.kind.ordinal());
        tag.putLong("Start", this.start);
        tag.putInt("Zero", this.zero);
        tag.putInt("King", this.king);
        put(tag, "Origin", this.origin);
        tag.putFloat("Yaw", this.yaw);
        tag.putDouble("Distance", this.distance);
        tag.putDouble("KingY", this.kingY);
        tag.putDouble("LandY", this.landY);
        put(tag, "ZeroOff", this.zeroOff);
        tag.putFloat("ZeroTurn", this.zeroTurn);
        put(tag, "KingOff", this.kingOff);
        tag.putFloat("KingTurn", this.kingTurn);
        return tag;
    }

    /** Null: {@code tag} has none in it. */
    @Nullable
    static RivalScene load(CompoundTag tag) {
        return !tag.contains("Start") ? null : new RivalScene(RivalSceneScript.Kind.values()[tag.getInt("Kind")], tag.getLong("Start"), tag.getInt("Zero"), tag.getInt("King"),
                get(tag, "Origin"), tag.getFloat("Yaw"), tag.getDouble("Distance"), tag.getDouble("KingY"), tag.getDouble("LandY"),
                get(tag, "ZeroOff"), tag.getFloat("ZeroTurn"), get(tag, "KingOff"), tag.getFloat("KingTurn"));
    }

    private static void put(CompoundTag tag, String name, Vec3 v) {
        tag.putDouble(name + "X", v.x);
        tag.putDouble(name + "Y", v.y);
        tag.putDouble(name + "Z", v.z);
    }

    private static Vec3 get(CompoundTag tag, String name) {
        return new Vec3(tag.getDouble(name + "X"), tag.getDouble(name + "Y"), tag.getDouble(name + "Z"));
    }

    public RivalSceneScript script() {
        return RivalSceneScript.of(this.kind);
    }

    /** Its tick, now. */
    public double n(Level level) {
        return Mth.clamp(RivalSceneScript.tick(this.kind, ScriptClock.now(level) - this.start), 0.0, script().length);
    }

    /** (Client) its tick, this frame. */
    public double n(Level level, float partialTick) {
        return Mth.clamp(RivalSceneScript.tick(this.kind, ScriptClock.now(level, partialTick) - this.start), 0.0, script().length);
    }

    /** A place of its own, in the world. */
    public Vec3 world(Vec3 own) {
        return ModelPoses.world(this.origin, this.yaw, new Vec3(own.x, own.y, -own.z));
    }

    /** A way of its own, in the world. */
    public Vec3 way(Vec3 own) {
        return world(own).subtract(this.origin);
    }

    /** How long it takes to bring them from where they were to where it has them (ticks): King Ghidorah's there by the time he shoves him. */
    private double settling(boolean king) {
        return this.kind == RivalSceneScript.Kind.FIRST_CONTACT ? 24.0 : king ? RivalSceneScript.SHOVE : 20.0;
    }

    private double off(double n, boolean king) {
        return 1.0 - TakaoBattle.ramp(n, 0.0, settling(king));
    }

    /** Where {@code king} (or Godzilla) is at {@code n}. */
    public Vec3 place(double n, boolean king) {
        if (!king) {
            return world(script().zero(n)).add(this.zeroOff.scale(off(n, false)));
        }
        Vec3 at = world(script().king(n, this.distance)).add(this.kingOff.scale(off(n, true)));
        return at.add(0.0, ground(n) - this.origin.y, 0.0);
    }

    /** The ground under King Ghidorah: what he began on, Godzilla's own while he's up by his beam, and what he comes down on. */
    double ground(double n) {
        if (this.kind == RivalSceneScript.Kind.FIRST_CONTACT) {
            return n < RivalSceneScript.SPENT ? Mth.lerp(TakaoBattle.ramp(n, RivalSceneScript.TAKEOFF, RivalSceneScript.TAKEOFF + 42.0), this.kingY, this.origin.y)
                    : Mth.lerp(TakaoBattle.ramp(n, RivalSceneScript.DESCENT, RivalSceneScript.LAND), this.origin.y, this.landY);
        }
        return Mth.lerp(TakaoBattle.ramp(n, RivalSceneScript.SURGE, RivalSceneScript.SURGE + 36.0), this.kingY, this.landY);
    }

    public float yaw(double n, boolean king) {
        return this.yaw + (king ? script().kingYaw(n) + this.kingTurn * (float) off(n, true) : this.zeroTurn * (float) off(n, false));
    }

    public ModelPoses.Pose pose(double n, boolean king) {
        return king ? script().kingPose(n) : script().zeroPose(n);
    }

    /** What {@code ModelPoses} calls the size of each. */
    public static double scale(boolean king) {
        return king ? KingGhidorahEntity.UNIT / ModelPoses.UNIT : GodzillaMinusZeroEntity.SCALE;
    }

    /** A place on one of them (RivalSceneScript's points) at {@code n}, in the world. */
    public Vec3 on(double n, boolean king, String point) {
        return ModelPoses.world(place(n, king), yaw(n, king), pose(n, king).at(point, scale(king)));
    }

    /** His beam's own line, locked where it was as he fired: from his mouth to as far as it's got; null: there's none. */
    @Nullable
    public Vec3 beamEnd(double n) {
        double reach = script().beamReach(n);
        return reach <= 0.0 ? null : world(script().beamFrom.add(script().beamWay.scale(reach)));
    }
}
