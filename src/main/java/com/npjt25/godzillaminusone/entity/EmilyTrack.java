package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a client has an Emily from one of its ticks to the next. The server says where she is once a tick of its own, but
 * that's not when it's heard: after a frame that took long, all that's come meanwhile is read at once, and then as many
 * ticks go by with nothing new; and a server that's behind says nothing for a while, and then everything. So each of its
 * words has the tick it's of with it ({@link #stamped}), and the client a clock of those ticks of its own, which goes evenly
 * and is only drawn, gently, towards what's heard: where she is by that clock is where she's to be, whenever it was heard.
 */
public final class EmilyTrack {
    /** Of how far the clock's off, what's put right in a tick; and the most that is: a tenth faster or slower, which nobody sees. */
    private static final double DRAWN = 0.05;
    private static final double MOST = 0.1;
    /** Further off than this (ticks), it's put right at once. */
    private static final double LOST = 25.0;

    @Nullable
    private Vec3 told;
    @Nullable
    private Vec3 known;
    private double at;
    private boolean fresh;
    private double clock = Double.NaN;

    /** The server's told where she is; of when comes after it. */
    public void told(Vec3 position) {
        this.told = position;
    }

    /** ...and that's where she was at the end of its tick {@code tick}. */
    public void stamped(int tick) {
        if (this.told != null) {
            this.known = this.told;
            this.at = tick;
            this.fresh = true;
        }
    }

    /** Another tick here, she having been at {@code from} and flying at {@code v} (blocks a tick): where she is now. */
    public Vec3 next(Vec3 from, Vec3 v) {
        if (this.known == null) {
            return from;
        }
        double gone = 1.0;
        if (Double.isNaN(this.clock)) {
            this.clock = this.at;
        } else {
            double off = this.fresh ? this.at - (this.clock + 1.0) : 0.0;
            if (Math.abs(off) > LOST) {
                this.clock = this.at;
            } else {
                gone += Mth.clamp(off * DRAWN, -MOST, MOST);
                this.clock += gone;
            }
        }
        this.fresh = false;
        Vec3 is = this.known.add(v.scale(this.clock - this.at));
        Vec3 on = from.add(v.scale(gone));
        Vec3 off = is.subtract(on);
        // (what's left is from her turning, climbing, gathering way: worked off gently; further out than that, she's really
        // elsewhere, and goes there quicker)
        double tick = v.length();
        double ease = 0.1 + 0.2 * Mth.clamp((off.length() - 1.25 * tick) / (1.0 + tick), 0.0, 1.0);
        return off.lengthSqr() > 256.0 ? is : off.lengthSqr() < 1.0E-6 ? on : on.add(off.scale(ease));
    }
}
