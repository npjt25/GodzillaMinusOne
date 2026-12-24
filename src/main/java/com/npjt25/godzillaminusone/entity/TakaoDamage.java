package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What's been done to the Takao, and where: she has so much health in all, and each part of her its share of it, which
 * says how badly that part's hurt. (Her turrets have their own: {@link TakaoGuns.Turret#health}.)
 */
public final class TakaoDamage {
    /** The parts of her, and how much of her health's worth of blows each can take before it's wrecked. */
    public enum Region {
        BOW(0.12), FORWARD_GUNS(0.18), BRIDGE(0.15), ENGINES(0.2), REAR_GUNS(0.15), STERN(0.1), UNDERWATER(0.1);

        public final double share;

        Region(double share) {
            this.share = share;
        }

        /** Which part {@code local} is in (to starboard, up, forward). */
        public static Region at(Vec3 local) {
            if (local.y < -1.0) {
                return UNDERWATER;
            }
            double f = local.z;
            return f > 74.0 ? BOW : f > 25.0 ? FORWARD_GUNS : f > 3.0 ? BRIDGE : f > -42.0 ? ENGINES : f > -82.0 ? REAR_GUNS : STERN;
        }

        /** The middle of it, where it burns from (to starboard, up, forward). */
        public Vec3 middle() {
            return switch (this) {
                case BOW -> new Vec3(0.0, 9.0, 86.0);
                case FORWARD_GUNS -> new Vec3(0.0, 6.5, 40.0);
                case BRIDGE -> new Vec3(0.0, 19.0, 9.0);
                case ENGINES -> new Vec3(0.0, 11.0, -12.0);
                case REAR_GUNS -> new Vec3(0.0, 6.0, -62.0);
                case STERN -> new Vec3(0.0, 4.5, -90.0);
                case UNDERWATER -> new Vec3(0.0, -3.0, 0.0);
            };
        }
    }

    private float health = -1.0F;
    private final float[] taken = new float[Region.values().length];
    /** On each side of her, and by the bow and by the stern: which way she lists, and which end goes down first. */
    private double port;
    private double starboard;
    private double bow;
    private double stern;

    static float max() {
        return Config.TAKAO_HEALTH.get().floatValue();
    }

    public float health() {
        return this.health < 0.0F ? max() : this.health;
    }

    /** Of all her health (0 to 1). */
    public double share() {
        return Mth.clamp(health() / max(), 0.0, 1.0);
    }

    /** How whole {@code region} is (0 to 1). */
    public double integrity(Region region) {
        return Mth.clamp(1.0 - this.taken[region.ordinal()] / (region.share * max()), 0.0, 1.0);
    }

    /** {@code amount} of it at {@code local}. */
    void take(Vec3 local, float amount) {
        this.health = Math.max(0.0F, health() - amount);
        this.taken[Region.at(local).ordinal()] += amount;
        if (local.x < -1.0) {
            this.port += amount;
        } else if (local.x > 1.0) {
            this.starboard += amount;
        }
        if (local.z > 0.0) {
            this.bow += amount * local.z / TakaoShape.HALF;
        } else {
            this.stern -= amount * local.z / TakaoShape.HALF;
        }
    }

    /** The side worst hurt: -1 port, 1 starboard. */
    int side() {
        return this.port > this.starboard ? -1 : 1;
    }

    /** The end worst hurt: 1 the bow, -1 the stern. */
    int end() {
        return this.stern > this.bow ? -1 : 1;
    }

    /** How she lies for what's been done to her, still afloat. */
    TakaoFate.Lie lie() {
        double h = share();
        double bad = Mth.clamp((0.5 - h) / 0.25, 0.0, 1.0);
        double worse = Mth.clamp((0.25 - h) / 0.25, 0.0, 1.0);
        double floods = 1.0 - integrity(Region.UNDERWATER);
        return new TakaoFate.Lie(1.0 * bad + 3.5 * worse + floods, 0.3 * bad + 0.6 * worse, 0.35 * bad + 1.2 * worse + 0.25 * floods);
    }

    /** What her engines can still give her (0 to 1 of her full speed). */
    double engines() {
        double i = integrity(Region.ENGINES);
        return i <= 0.0 ? 0.0 : i < 0.25 ? 0.3 : i < 0.5 ? 0.6 : i < 0.75 ? 0.85 : 1.0;
    }

    /** Every region's integrity in one number (4 bits each), for everyone's screens. */
    int packed() {
        int bits = 0;
        for (Region region : Region.values()) {
            bits |= (int) Math.ceil(integrity(region) * 15.0) << region.ordinal() * 4;
        }
        return bits;
    }

    static double unpack(int bits, Region region) {
        return (bits >> region.ordinal() * 4 & 15) / 15.0;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Health", this.health);
        for (Region region : Region.values()) {
            tag.putFloat(region.name(), this.taken[region.ordinal()]);
        }
        tag.putDouble("Port", this.port);
        tag.putDouble("Starboard", this.starboard);
        tag.putDouble("BowEnd", this.bow);
        tag.putDouble("SternEnd", this.stern);
        return tag;
    }

    void load(CompoundTag tag) {
        this.health = tag.contains("Health") ? tag.getFloat("Health") : -1.0F;
        for (Region region : Region.values()) {
            this.taken[region.ordinal()] = tag.getFloat(region.name());
        }
        this.port = tag.getDouble("Port");
        this.starboard = tag.getDouble("Starboard");
        this.bow = tag.getDouble("BowEnd");
        this.stern = tag.getDouble("SternEnd");
    }
}
