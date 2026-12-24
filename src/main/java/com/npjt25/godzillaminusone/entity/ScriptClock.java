package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * The time, for what goes by it alone. On the server it's the world's own; on a client the world's own jumps a tick on or
 * back whenever the server puts it right, so there it's brought round to it a little at a time (client.TakaoEncounterClient
 * winds it, once a tick).
 */
public final class ScriptClock {
    private static double now = Double.NaN;
    private static double before;

    private ScriptClock() {
    }

    /** (Client) another tick, the world's time being {@code time}. */
    public static void wind(long time) {
        double off = time - (now + 1.0);
        if (Double.isNaN(now) || Math.abs(off) > 10.0) {
            now = time;
            before = time - 1.0;
            return;
        }
        before = now;
        now += 1.0 + Mth.clamp(off * 0.1, -0.3, 0.3);
    }

    /** (Client) out of the world. */
    public static void stop() {
        now = Double.NaN;
    }

    /** The time this tick. */
    public static double now(Level level) {
        return level.isClientSide && !Double.isNaN(now) ? now : level.getGameTime();
    }

    /** (Client) the time this frame. */
    public static double now(Level level, float partialTick) {
        return level.isClientSide && !Double.isNaN(now) ? Mth.lerp(partialTick, before, now) : level.getGameTime() + partialTick - 1.0;
    }
}
