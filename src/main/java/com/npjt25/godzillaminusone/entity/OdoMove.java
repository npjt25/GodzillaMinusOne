package com.npjt25.godzillaminusone.entity;

import net.minecraft.util.Mth;

/**
 * The Odo Island Monster's moves, by the clips they're drawn with (tools/make_odo_moves.py): how long each is, between
 * when its jaws bite (or his foot lands), and when they're shut. Seconds of the clip: both sides go by the same clock.
 */
public enum OdoMove {
    NONE("", 0.0, 0.0, 0.0, 0.0),
    /** A precise snap. */
    BITE("bite", 1.2, 0.70, 0.80, 0.75),
    /** A bite swept across, an arm raked in with it. */
    SWEEP("bite2", 1.5, 0.74, 0.86, 0.80),
    STOMP("stomp", 2.0, 1.0833, 1.0833, 1.0833),
    /** Snatched up, shaken and thrown. */
    GRAB("grab", 3.5, 0.74, 1.0, 0.92),
    /** A searchlight's found him: round to it, reared up roaring, then his head down to charge it. */
    REACT("light_reaction", 2.0, 0.0, 0.0, 0.0);

    /** From here on a bite goes where it's going, whatever whoever it's meant for does. */
    static final double COMMIT = 0.35;
    /** His arm's rake in the sweep, and when it's told on whoever it caught (and his jaws didn't). */
    static final double RAKE_FROM = 0.60;
    static final double RAKE_TO = 0.96;
    /** The grab: whoever he has is let go here; with nobody in his jaws he's done by there. */
    static final double RELEASE = 2.55;
    static final double GRAB_MISSED = 1.15;

    final String clip;
    public final double length;
    final double from;
    final double to;
    public final double shut;

    OdoMove(String clip, double length, double from, double to, double shut) {
        this.clip = clip;
        this.length = length;
        this.from = from;
        this.to = to;
        this.shut = shut;
    }

    boolean bites() {
        return this == BITE || this == SWEEP || this == GRAB;
    }

    /** How far his neck's bent to where he's aiming, {@code t} seconds in: 0 not, 1 all the way. */
    double aims(double t) {
        if (!bites()) {
            return 0.0;
        }
        double off = this == GRAB ? 1.0 : this.shut + 0.08;
        double done = this == GRAB ? 1.6 : this.length - 0.08;
        return smooth((t - 0.2) / 0.4) * (1.0 - smooth((t - off) / (done - off)));
    }

    private static double smooth(double k) {
        double x = Mth.clamp(k, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}
