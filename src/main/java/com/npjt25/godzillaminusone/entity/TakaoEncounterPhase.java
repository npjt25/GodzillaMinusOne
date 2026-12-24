package com.npjt25.godzillaminusone.entity;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * What the battle of Godzilla Minus One and the Takao is at ({@link TakaoEncounterController}). When each begins is in
 * takao_encounter/motion.json ({@link TakaoEncounterScript}).
 */
public enum TakaoEncounterPhase {
    /** No battle. */
    INACTIVE,
    /** A player's shot has set a mine off in his mouth: his jaw's growing back, and a place is being found for the Takao. */
    WAITING_FOR_JAW_REGENERATION,
    EMERGING,
    INTERRUPTED_ROAR,
    TAKAO_BOMBARDMENT,
    FORCED_SUBMERGE,
    UNDERWATER_APPROACH,
    BREACHING,
    GRABBING_SHIP,
    BOARDING_ROAR,
    BRIDGE_DESTRUCTION,
    POINT_BLANK_BOMBARDMENT,
    FALLING_BACKWARD,
    UNDERWATER_ATOMIC_CHARGE,
    UNDERWATER_ATOMIC_FIRE,
    TAKAO_DESTRUCTION,
    SMOKE_AFTERMATH,
    CHARRED_EMERGENCE,
    FINAL_ROAR,
    RETREAT,
    COMPLETE;

    /** Whether it's one of those the script has them act out. */
    public boolean scripted() {
        return this.ordinal() >= EMERGING.ordinal() && this != COMPLETE;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static TakaoEncounterPhase byId(String id) {
        for (TakaoEncounterPhase phase : values()) {
            if (phase.id().equalsIgnoreCase(id)) {
                return phase;
            }
        }
        return null;
    }
}
