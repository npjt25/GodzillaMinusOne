package com.npjt25.godzillaminusone.encounter;

import com.npjt25.godzillaminusone.Config;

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
    public static void apply(Config.Preset preset) {
        switch (preset) {
            case SURVIVAL -> {
                Config.NATURAL_ENCOUNTERS.set(true);
                Config.ENCOUNTER_CHANCE.set(0.15);
                Config.ENCOUNTER_COOLDOWN_MIN_DAYS.set(3);
                Config.ENCOUNTER_COOLDOWN_MAX_DAYS.set(5);
                Config.ENCOUNTER_CHECK_SECONDS.set(120);
                Config.ENCOUNTER_WARNING_MIN.set(20);
                Config.ENCOUNTER_WARNING_MAX.set(60);
                Config.ENCOUNTER_PEACEFUL_CHANCE.set(0.35);
                Config.OCEAN_FALSE_DEPARTURE_MINUS_ONE.set(0.10);
                Config.OCEAN_FALSE_DEPARTURE_MINUS_ZERO.set(0.35);
                Config.OCEAN_MAX_FALSE_DEPARTURES.set(1);
                Config.OCEAN_REAPPEAR_MIN.set(30);
                Config.OCEAN_REAPPEAR_MAX.set(120);
                Config.SETTLEMENT_TERRAIN_DAMAGE.set(false);
                Config.RADAR_CERTAINTY.set(0.8);
                Config.RADAR_INTERFERENCE.set(true);
                Config.CINEMATIC_MODE.set(false);
                Config.CINEMATIC_STAGE_TIME.set(1.0);
                Config.ENVIRONMENT_EFFECTS.set(true);
                Config.ENVIRONMENT_RANGE.set(180);
            }
            case HORROR -> {
                Config.NATURAL_ENCOUNTERS.set(true);
                Config.ENCOUNTER_CHANCE.set(0.2);
                Config.ENCOUNTER_WARNING_MIN.set(40);
                Config.ENCOUNTER_WARNING_MAX.set(90);
                Config.ENCOUNTER_PEACEFUL_CHANCE.set(0.5);
                Config.OCEAN_INTIMIDATION_MINUS_ONE.set(0.4);
                Config.OCEAN_INTIMIDATION_MINUS_ZERO.set(0.8);
                Config.OCEAN_FALSE_DEPARTURE_MINUS_ONE.set(0.3);
                Config.OCEAN_FALSE_DEPARTURE_MINUS_ZERO.set(0.6);
                Config.OCEAN_MAX_FALSE_DEPARTURES.set(2);
                Config.OCEAN_REAPPEAR_MIN.set(45);
                Config.OCEAN_REAPPEAR_MAX.set(180);
                Config.RADAR_CERTAINTY.set(0.4);
                Config.RADAR_INTERFERENCE.set(true);
                Config.PERSONALITY_AGGRESSION.set(0.8);
                Config.PERSONALITY_CURIOSITY.set(1.5);
                Config.CINEMATIC_STAGE_TIME.set(1.25);
                Config.ENVIRONMENT_EFFECTS.set(true);
                Config.ENVIRONMENT_RANGE.set(240);
            }
            case CINEMATIC -> {
                Config.CINEMATIC_MODE.set(true);
                Config.CINEMATIC_STAGE_TIME.set(1.5);
                Config.ENVIRONMENT_EFFECTS.set(true);
                Config.ENVIRONMENT_RANGE.set(240);
                Config.TRENCH_SCALE.set(2.0);
                Config.RADAR_CERTAINTY.set(1.0);
            }
            case PERFORMANCE -> {
                Config.ENCOUNTER_CHECK_SECONDS.set(300);
                Config.ENVIRONMENT_RANGE.set(96);
                Config.TRENCH_BUDGET.set(1000);
                Config.METEOR_BLOCK_BUDGET.set(800);
                Config.TRENCH_DEBRIS.set(false);
            }
            case CUSTOM -> {
            }
        }
        Config.PRESET.set(preset);
        Config.SPEC.save();
    }

    private Presets() {
    }
}
