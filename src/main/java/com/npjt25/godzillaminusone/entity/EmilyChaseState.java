package com.npjt25.godzillaminusone.entity;

import org.jetbrains.annotations.Nullable;

/**
 * What Godzilla Minus Zero is at with an Emily ({@link EmilyChaseController}), with the clip he plays in it
 * (tools/make_emily_chase_animations.py). In the order of the owner's reference film.
 */
public enum EmilyChaseState {
    /** His own master: no chase. */
    NORMAL(null),
    /** An Emily's parked, manned, near enough: finding a place behind her (or still in someone's sight). As he always is. */
    AMBUSH_POSITIONING(null),
    /** On the sea floor behind her, unseen and still, till she moves. */
    AMBUSH_WAITING("ambush"),
    UNDERWATER_APPROACH("underwater_approach"),
    DORSAL_REVEAL("dorsal_reveal"),
    SURFACE_BREACH("surface_breach"),
    FORWARD_DIVE("forward_dive"),
    SWIM_ACCELERATION("swim_acceleration"),
    HIGH_SPEED_PURSUIT("high_speed_swim"),
    BITE_PREPARATION("bite_prepare"),
    UPWARD_LUNGE("bite_lunge"),
    BITE_CLOSURE("bite_snap"),
    MISSED_BITE_RECOVERY("bite_recovery"),
    /** Her tail in his jaws, going down with it. */
    SUCCESSFUL_BITE("bite_recovery"),
    SUBMERGE("submerge"),
    /** Himself again: no other Emily till emilyChaseCooldownSeconds are up. */
    COOLDOWN(null);

    private static final EmilyChaseState[] ALL = values();

    @Nullable
    private final String clip;

    EmilyChaseState(@Nullable String clip) {
        this.clip = clip;
    }

    /** The clip he plays (its name after "animation.gojira.emily_"); null: whatever he'd play anyway. */
    @Nullable
    public String clip() {
        return this.clip;
    }

    /** Whether the chase has him: moved, posed and kept from anything else by it. */
    public boolean engaged() {
        return this.clip != null;
    }

    /** Lying in wait: not to be seen, heard or touched. */
    public boolean hidden() {
        return this == AMBUSH_WAITING;
    }

    /** After her: from her first moving to his bite. */
    public boolean chasing() {
        return ordinal() >= UNDERWATER_APPROACH.ordinal() && ordinal() <= BITE_CLOSURE.ordinal();
    }

    public static EmilyChaseState of(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : NORMAL;
    }
}
