package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.encounter.Presets;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How much there is to see, all at once (the settings screen's Graphics page). Each only sets settings there are anyway,
 * which can still be changed one by one: it isn't kept which was chosen, only told from what they're at. (The last two,
 * how much of a building flies as it comes down and the breath's debris, are the world's: a server keeps its own.)
 */
public enum GraphicsPresets {
    CUSTOM, LOW, MEDIUM, HIGH, CINEMATIC;

    /** What this one sets, and to what (CUSTOM: nothing; HIGH: everything as the mod comes). */
    private Map<ForgeConfigSpec.ConfigValue<?>, Object> settings() {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> v = new LinkedHashMap<>();
        if (this == CUSTOM) {
            return v;
        }
        put(v, ClientConfig.EFFECT_PARTICLES, 0.35, 0.7, 1.5);
        put(v, ClientConfig.MOST_PARTICLES, 3000, 7000, 16000);
        put(v, ClientConfig.LEAST_DETAIL, 3.0, 1.5, 0.0);
        put(v, ClientConfig.ENV_PARTICLES, 0.25, 0.6, 1.5);
        put(v, ClientConfig.STORM_PARTICLES, 0.3, 0.6, 1.5);
        put(v, ClientConfig.EMILY_PARTICLE_MULTIPLIER, 0.4, 0.7, 1.5);
        put(v, ClientConfig.TAKAO_PARTICLE_MULTIPLIER, 0.4, 0.7, 1.5);
        put(v, ClientConfig.STORM_QUALITY, ClientConfig.StormQuality.LOW, ClientConfig.StormQuality.MEDIUM, ClientConfig.StormQuality.HIGH);
        put(v, ClientConfig.STORM_BILLOW_QUALITY, ClientConfig.BillowQuality.LOW, ClientConfig.BillowQuality.MEDIUM, ClientConfig.BillowQuality.ULTRA);
        put(v, ClientConfig.STORM_INNER_LIGHTNING, false, true, true);
        put(v, ClientConfig.GOLDEN_LIGHTNING, false, true, true);
        put(v, Config.COLLAPSE_DEBRIS, 20, 50, 160);
        put(v, Config.TRENCH_DEBRIS, false, true, true);
        return v;
    }

    private <T> void put(Map<ForgeConfigSpec.ConfigValue<?>, Object> v, ForgeConfigSpec.ConfigValue<T> setting, T low, T medium, T cinematic) {
        v.put(setting, switch (this) {
            case LOW -> low;
            case MEDIUM -> medium;
            case CINEMATIC -> cinematic;
            default -> setting.getDefault();
        });
    }

    public void apply() {
        if (this != CUSTOM) {
            Presets.apply("graphics " + name(), settings(), ClientConfig.SPEC, Config.SPEC);
        }
    }

    /** The one the settings are at now (CUSTOM: none of them). */
    public static GraphicsPresets current() {
        for (GraphicsPresets preset : values()) {
            if (preset != CUSTOM && preset.settings().entrySet().stream().allMatch(e -> e.getValue().equals(e.getKey().get()))) {
                return preset;
            }
        }
        return CUSTOM;
    }
}
