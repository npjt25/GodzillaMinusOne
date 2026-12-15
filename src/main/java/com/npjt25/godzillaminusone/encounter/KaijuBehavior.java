package com.npjt25.godzillaminusone.encounter;

import java.util.Locale;

/**
 * What a Godzilla with a personality (KaijuPersonality: one of a natural encounter, or one given a behaviour with
 * {@code /godzilla behavior set}) is about. A Godzilla without one (a spawn egg's, a command's) goes about as he always
 * has.
 */
public enum KaijuBehavior {
    /** Nothing's bothering him: he wanders, heads for water. Leaves people alone unless they hurt him. */
    CALM,
    /** Something's caught his eye: he comes to look at whoever it is, from a distance, and watches. */
    CURIOUS,
    /** He's heard or seen something: he stops and turns to it. */
    ALERT,
    /** This is his: he roars his claim (Minus Zero's first roar) and anything coming near gets it. */
    TERRITORIAL,
    /** He stares whoever it is down and roars (Minus Zero's third roar: dominance); under water, his display. */
    INTIMIDATING,
    /** He follows whoever it is, keeping his distance, under water if he can. */
    STALKING,
    /** He hunts (his own hunting, as ever). */
    AGGRESSIVE,
    /** He hunts, and goes for anything. */
    ENRAGED,
    /** Worn out: slower, no breath, and he gives up a chase sooner. */
    EXHAUSTED,
    /** He's had enough: back to the sea, and down out of sight. */
    RETREATING,
    /** Perfectly still (under water if he can be): Minus Zero's long silences. */
    DORMANT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether he hunts in this state (picks his own targets, as ever). */
    public boolean hunts() {
        return this == AGGRESSIVE || this == ENRAGED;
    }

    public static KaijuBehavior byId(String id) {
        return valueOf(id.toUpperCase(Locale.ROOT));
    }
}
