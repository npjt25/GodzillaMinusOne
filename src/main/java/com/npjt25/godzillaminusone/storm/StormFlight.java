package com.npjt25.godzillaminusone.storm;

/** How he's flying. Only the three STORM_ ones take him into the clouds; in all the others he's kept below them, in sight. */
public enum StormFlight {
    NORMAL_FLIGHT, COMBAT_FLIGHT, VILLAGE_DESTRUCTION, STORM_ASCENT, STORM_TRAVEL, STORM_DESCENT, VISIBLE_VILLAGE_TRAVEL, EMERGENCY_DESCENT;

    public static StormFlight of(String name) {
        for (StormFlight f : values()) {
            if (f.name().equalsIgnoreCase(name)) {
                return f;
            }
        }
        return NORMAL_FLIGHT;
    }
}
