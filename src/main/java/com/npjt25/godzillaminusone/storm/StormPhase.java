package com.npjt25.godzillaminusone.storm;

/** What King Ghidorah and his storm are at, the two of them together (the debug overlay, /godzilla ghidorah phase). */
public enum StormPhase {
    INACTIVE, STORM_FORMING, STORM_HOLD, CLOUD_DESCENT, LANDING_PREPARATION, LANDING_IMPACT, LANDING_RECOVERY, ENTRANCE_ROAR,
    BATTLE_STANCE, ACTIVE, COMBAT_FLIGHT, VILLAGE_SEARCH, VILLAGE_DEPARTURE, STORM_ASCENT, STORM_TRAVEL, VISIBLE_VILLAGE_TRAVEL,
    VILLAGE_ARRIVAL, VILLAGE_DESCENT, VILLAGE_DESTRUCTION, EMERGENCY_DESCENT, STORM_DISSIPATING, COMPLETE;

    public static StormPhase of(String name) {
        for (StormPhase p : values()) {
            if (p.name().equalsIgnoreCase(name)) {
                return p;
            }
        }
        return INACTIVE;
    }
}
