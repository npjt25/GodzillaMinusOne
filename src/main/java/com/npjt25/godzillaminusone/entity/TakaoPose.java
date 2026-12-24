package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the Takao is and how she lies: {@code pos} the middle of her at her waterline, {@code yaw} the way she heads,
 * {@code pitch} her bow up, {@code roll} leaning to starboard (degrees). Places on her are given as (to starboard, up from
 * her waterline, forward of her middle), in blocks.
 */
public record TakaoPose(Vec3 pos, float yaw, double pitch, double roll) {
    /** Where {@code local}, a place on her, is in the world. */
    public Vec3 at(Vec3 local) {
        return this.pos.add(out(local));
    }

    public Vec3 at(double side, double up, double forward) {
        return at(new Vec3(side, up, forward));
    }

    /** A direction on her (to starboard, up, forward), in the world. */
    public Vec3 out(Vec3 local) {
        double r = Math.toRadians(this.roll);
        double side = local.x * Math.cos(r) + local.y * Math.sin(r);
        double up = local.y * Math.cos(r) - local.x * Math.sin(r);
        double p = Math.toRadians(this.pitch);
        double y = up * Math.cos(p) + local.z * Math.sin(p);
        double fore = local.z * Math.cos(p) - up * Math.sin(p);
        double sin = Math.sin(Math.toRadians(this.yaw));
        double cos = Math.cos(Math.toRadians(this.yaw));
        return new Vec3(-sin * fore - cos * side, y, cos * fore - sin * side);
    }

    /** Where {@code world} is on her: {@link #at} the other way round. */
    public Vec3 on(Vec3 world) {
        return in(world.subtract(this.pos));
    }

    /** A direction in the world, as it is on her. */
    public Vec3 in(Vec3 dir) {
        double sin = Math.sin(Math.toRadians(this.yaw));
        double cos = Math.cos(Math.toRadians(this.yaw));
        double fore = cos * dir.z - sin * dir.x;
        double side = -cos * dir.x - sin * dir.z;
        double p = Math.toRadians(this.pitch);
        double up = dir.y * Math.cos(p) - fore * Math.sin(p);
        double f = dir.y * Math.sin(p) + fore * Math.cos(p);
        double r = Math.toRadians(this.roll);
        return new Vec3(side * Math.cos(r) - up * Math.sin(r), side * Math.sin(r) + up * Math.cos(r), f);
    }

    /** Between {@code from} and this one. */
    public TakaoPose since(TakaoPose from, float partialTick) {
        return new TakaoPose(from.pos.lerp(this.pos, partialTick), Mth.rotLerp(partialTick, from.yaw, this.yaw),
                Mth.lerp(partialTick, from.pitch, this.pitch), Mth.lerp(partialTick, from.roll, this.roll));
    }
}
