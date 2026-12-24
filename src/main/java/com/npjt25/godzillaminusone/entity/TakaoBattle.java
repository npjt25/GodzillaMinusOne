package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * One battle as Godzilla and the Takao each carry it (synced to everyone who can see either of them): how it's laid out,
 * the game time it began, and who's in it (entity ids: him, her, and the Shinsei Maru he was after, 0 if there was none).
 * What each of them is doing follows from that and the time alone, so whoever comes late sees it as it is by then.
 */
public record TakaoBattle(TakaoEncounterPlan plan, long start, int him, int her, int boat) {
    CompoundTag save() {
        CompoundTag tag = this.plan.save();
        tag.putLong("Start", this.start);
        tag.putInt("Him", this.him);
        tag.putInt("Her", this.her);
        tag.putInt("Boat", this.boat);
        return tag;
    }

    /** Null: {@code tag} has none in it. */
    @Nullable
    static TakaoBattle load(CompoundTag tag) {
        return tag.contains("Start") ? new TakaoBattle(TakaoEncounterPlan.load(tag), tag.getLong("Start"), tag.getInt("Him"), tag.getInt("Her"), tag.getInt("Boat"))
                : null;
    }

    /** The script's tick, now. */
    public double n(Level level) {
        return this.plan.nominal(Math.max(0.0, ScriptClock.now(level) - this.start));
    }

    /** (Client) the script's tick, this frame. */
    public double n(Level level, float partialTick) {
        return this.plan.nominal(Math.max(0.0, ScriptClock.now(level, partialTick) - this.start));
    }

    /** The game time the script's tick {@code n} is at. */
    public double at(double n) {
        return this.start + this.plan.actual(n);
    }

    public TakaoEncounterPhase phase(Level level) {
        return TakaoEncounterScript.get().phase(n(level));
    }

    /** 0 up to {@code from}, 1 from {@code to} on, smoothly between. */
    public static double ramp(double n, double from, double to) {
        double k = Mth.clamp((n - from) / (to - from), 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }
}
