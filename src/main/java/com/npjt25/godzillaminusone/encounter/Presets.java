package com.npjt25.godzillaminusone.encounter;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The presets (/godzilla preset, and the settings screen): each sets the settings it's about and leaves the rest as
 * they are. Nothing's applied by itself: a world updated from 0.1.0 keeps every setting it had, the new ones at their
 * defaults, until a preset's applied by hand.
 * <ul>
 *   <li>SURVIVAL: the defaults: balanced encounters, settlements' buildings spared.</li>
 *   <li>HORROR: longer warnings and stalking, more sightings that come to nothing, more false departures, a radar
 *       that's less sure of itself and loses him more.</li>
 *   <li>CINEMATIC: cinematic mode (nothing natural, encounters moved on by hand), stages half as long again, a wider
 *       scar from his breath, a radar that's always sure.</li>
 *   <li>PERFORMANCE: fewer checks, the signs of him nearer only, less digging and building a tick.</li>
 * </ul>
 */
public final class Presets {
    /** How long (ms) the settings must stay as set before they count as set, looked at every SETTLE_STEP. */
    private static final int SETTLE_STEP = 50;
    private static final int SETTLED_LOOKS = 3;
    private static final int MOST_LOOKS = 20;

    /**
     * Sets a preset's settings, and sees that they stay set. (Each one set writes the whole file, and Forge's watcher
     * reads it back on its own thread: read while the rest are still being set, it puts those back as they were. So
     * they're looked at again until they've stayed put, any put back set again: a moment, once, as it's applied.)
     */
    public static void apply(Config.Preset preset) {
        apply(preset.name(), values(preset), Config.SPEC);
    }

    /** ...any settings, {@code specs} the files they're in. */
    public static void apply(String name, Map<ForgeConfigSpec.ConfigValue<?>, Object> values, ForgeConfigSpec... specs) {
        int settled = 0;
        for (int look = 0; look < MOST_LOOKS && settled < SETTLED_LOOKS; look++) {
            if (look > 0) {
                try {
                    Thread.sleep(SETTLE_STEP);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            boolean changed = false;
            for (Map.Entry<ForgeConfigSpec.ConfigValue<?>, Object> e : values.entrySet()) {
                if (!e.getValue().equals(e.getKey().get())) {
                    set(e.getKey(), e.getValue());
                    changed = true;
                }
            }
            if (changed) {
                for (ForgeConfigSpec spec : specs) {
                    spec.save();
                }
                settled = 0;
            } else {
                settled++;
            }
        }
        if (settled < SETTLED_LOOKS) {
            GodzillaMinusOne.LOGGER.warn("The {} preset's settings wouldn't stay set: something else is changing the config file", name);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(ForgeConfigSpec.ConfigValue<T> setting, Object value) {
        setting.set((T) value);
    }

    private static <T> void put(Map<ForgeConfigSpec.ConfigValue<?>, Object> values, ForgeConfigSpec.ConfigValue<T> setting, T value) {
        values.put(setting, value);
    }

    /** What a preset sets, and to what. */
    private static Map<ForgeConfigSpec.ConfigValue<?>, Object> values(Config.Preset preset) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> values = new LinkedHashMap<>();
        switch (preset) {
            case SURVIVAL -> {
                put(values, Config.NATURAL_ENCOUNTERS, true);
                put(values, Config.ENCOUNTER_CHANCE, 0.15);
                put(values, Config.ENCOUNTER_COOLDOWN_MIN_DAYS, 3);
                put(values, Config.ENCOUNTER_COOLDOWN_MAX_DAYS, 5);
                put(values, Config.ENCOUNTER_CHECK_SECONDS, 120);
                put(values, Config.ENCOUNTER_WARNING_MIN, 20);
                put(values, Config.ENCOUNTER_WARNING_MAX, 60);
                put(values, Config.ENCOUNTER_PEACEFUL_CHANCE, 0.35);
                put(values, Config.OCEAN_FALSE_DEPARTURE_MINUS_ONE, 0.10);
                put(values, Config.OCEAN_FALSE_DEPARTURE_MINUS_ZERO, 0.35);
                put(values, Config.OCEAN_MAX_FALSE_DEPARTURES, 1);
                put(values, Config.OCEAN_REAPPEAR_MIN, 30);
                put(values, Config.OCEAN_REAPPEAR_MAX, 120);
                put(values, Config.SETTLEMENT_TERRAIN_DAMAGE, false);
                put(values, Config.RADAR_CERTAINTY, 0.8);
                put(values, Config.RADAR_INTERFERENCE, true);
                put(values, Config.CINEMATIC_MODE, false);
                put(values, Config.CINEMATIC_STAGE_TIME, 1.0);
                put(values, Config.ENVIRONMENT_EFFECTS, true);
                put(values, Config.ENVIRONMENT_RANGE, 180);
            }
            case HORROR -> {
                put(values, Config.NATURAL_ENCOUNTERS, true);
                put(values, Config.ENCOUNTER_CHANCE, 0.2);
                put(values, Config.ENCOUNTER_WARNING_MIN, 40);
                put(values, Config.ENCOUNTER_WARNING_MAX, 90);
                put(values, Config.ENCOUNTER_PEACEFUL_CHANCE, 0.5);
                put(values, Config.OCEAN_INTIMIDATION_MINUS_ONE, 0.4);
                put(values, Config.OCEAN_INTIMIDATION_MINUS_ZERO, 0.8);
                put(values, Config.OCEAN_FALSE_DEPARTURE_MINUS_ONE, 0.3);
                put(values, Config.OCEAN_FALSE_DEPARTURE_MINUS_ZERO, 0.6);
                put(values, Config.OCEAN_MAX_FALSE_DEPARTURES, 2);
                put(values, Config.OCEAN_REAPPEAR_MIN, 45);
                put(values, Config.OCEAN_REAPPEAR_MAX, 180);
                put(values, Config.RADAR_CERTAINTY, 0.4);
                put(values, Config.RADAR_INTERFERENCE, true);
                put(values, Config.PERSONALITY_AGGRESSION, 0.8);
                put(values, Config.PERSONALITY_CURIOSITY, 1.5);
                put(values, Config.CINEMATIC_STAGE_TIME, 1.25);
                put(values, Config.ENVIRONMENT_EFFECTS, true);
                put(values, Config.ENVIRONMENT_RANGE, 240);
            }
            case CINEMATIC -> {
                put(values, Config.CINEMATIC_MODE, true);
                put(values, Config.CINEMATIC_STAGE_TIME, 1.5);
                put(values, Config.ENVIRONMENT_EFFECTS, true);
                put(values, Config.ENVIRONMENT_RANGE, 240);
                put(values, Config.TRENCH_SCALE, 2.0);
                put(values, Config.RADAR_CERTAINTY, 1.0);
            }
            case PERFORMANCE -> {
                put(values, Config.ENCOUNTER_CHECK_SECONDS, 300);
                put(values, Config.ENVIRONMENT_RANGE, 96);
                put(values, Config.TRENCH_BUDGET, 1000);
                put(values, Config.METEOR_BLOCK_BUDGET, 800);
                put(values, Config.TRENCH_DEBRIS, false);
            }
            case CUSTOM -> {
            }
        }
        put(values, Config.PRESET, preset);
        return values;
    }

    private Presets() {
    }
}
