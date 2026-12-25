package com.npjt25.godzillaminusone;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Per-player display settings (config/godzillaminusone-client.toml), also editable in game:
 * Mods, Godzilla Minus One, Config (client.ModConfigScreen).
 */
public final class ClientConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue SHOW_BOSS_BAR = BUILDER
            .comment("Show Godzilla's health bar at the top of the screen.")
            .define("showGodzillaHealthBar", true);

    public static final ForgeConfigSpec.BooleanValue PLAYER_GODZILLA_WALK_THROUGH = BUILDER
            .comment("Playing as Godzilla (Walkers / ReMorphed): true, you walk through anything (buildings, hills); false, you",
                    "climb straight up onto whatever is in your way (up to playerGodzillaStepHeight, in the common config). Also",
                    "switched in game with the \"Godzilla: Walk Through / Climb\" key (M by default).")
            .define("playerGodzillaWalkThrough", false);

    public static final ForgeConfigSpec.IntValue GHIDORAH_SHAKE = BUILDER
            .comment("How hard the ground shakes your view during King Ghidorah's entrance (percent; 0 = not at all).")
            .defineInRange("ghidorahEntranceShake", 60, 0, 100);

    // Accessibility and the world reacting round the monsters (client.ClientFx, client.particle.Fx, client.EnvironmentFx).
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ForgeConfigSpec.DoubleValue CAMERA_SHAKE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue REDUCED_MOTION;
    public static final ForgeConfigSpec.BooleanValue NO_FLASHING;
    public static final ForgeConfigSpec.BooleanValue NO_SCREEN_DISTORTION;
    public static final ForgeConfigSpec.DoubleValue ENV_PARTICLES;

    static {
        BUILDER.comment("Camera shake, flashes and the dust, debris and smoke round the monsters, on this computer only.")
                .push("environment");
        CAMERA_SHAKE = BUILDER
                .comment("Your view shakes with their footsteps, roars, stomps, tail and blasts. Off: never.")
                .define("cameraShake", true);
        CAMERA_SHAKE_MULTIPLIER = BUILDER
                .comment("How hard it shakes (1.0: as the mod has it).")
                .defineInRange("cameraShakeMultiplier", 1.0, 0.0, 3.0);
        REDUCED_MOTION = BUILDER
                .comment("Reduced motion: shakes a third as hard and no longer than a second.")
                .define("reducedMotion", false);
        NO_FLASHING = BUILDER
                .comment("No flashes: the atomic blast doesn't white out the view, nor does lightning flash the sky.")
                .define("disableFlashingEffects", false);
        NO_SCREEN_DISTORTION = BUILDER
                .comment("No blurring or warping of the view (after an atomic blast).")
                .define("disableScreenDistortion", false);
        ENV_PARTICLES = BUILDER
                .comment("How much dust, debris, smoke and steam round them (1.0: as the mod has it; Minecraft's own Particles",
                        "setting lowers it further).")
                .defineInRange("environmentalParticleMultiplier", 1.0, 0.0, 2.0);
        BUILDER.pop();
    }

    // The Emily (client.EmilyControls, client.EmilyHud, client.EmilySounds, client.EmilyEffects, client.render.EmilyRenderer).
    public static final ForgeConfigSpec.DoubleValue EMILY_CAMERA_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue EMILY_WATER_PARTICLES;
    public static final ForgeConfigSpec.DoubleValue EMILY_PARTICLE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue EMILY_PROPELLER_BLUR;
    public static final ForgeConfigSpec.DoubleValue EMILY_ENGINE_VOLUME;
    public static final ForgeConfigSpec.BooleanValue EMILY_ENABLE_HUD;
    public static final ForgeConfigSpec.BooleanValue EMILY_CAMERA_VIBRATION;

    static {
        BUILDER.comment("The Kawanishi H8K2 \"Emily\" as you see and hear her.").push("emily");
        EMILY_CAMERA_DISTANCE = BUILDER
                .comment("How far behind her the camera is (blocks).")
                .defineInRange("emilyCameraDistance", 31.0, 12.0, 80.0);
        EMILY_WATER_PARTICLES = BUILDER
                .comment("Her spray, wake and splashes.")
                .define("emilyWaterParticles", true);
        EMILY_PARTICLE_MULTIPLIER = BUILDER
                .comment("How much of them (Minecraft's own Particles setting lowers it further).")
                .defineInRange("emilyParticleMultiplier", 1.0, 0.0, 3.0);
        EMILY_PROPELLER_BLUR = BUILDER
                .comment("A faint disc where her propellers blur, turning fast (the blades themselves are always drawn).")
                .define("emilyPropellerBlur", true);
        EMILY_ENGINE_VOLUME = BUILDER
                .comment("How loud her engines, the spray and the wind are.")
                .defineInRange("emilyEngineVolume", 1.0, 0.0, 2.0);
        EMILY_ENABLE_HUD = BUILDER
                .comment("The pilot's instruments: speed, rpm, altitude, throttle and what she's doing. (F1 hides them too.)")
                .define("emilyEnableHUD", true);
        EMILY_CAMERA_VIBRATION = BUILDER
                .comment("Your view trembles very slightly at high power.")
                .define("emilyCameraVibration", true);
        BUILDER.pop();
    }

    // The Takao (client.TakaoControls, client.TakaoHud, client.TakaoEffects, client.TakaoSounds).
    public static final ForgeConfigSpec.BooleanValue TAKAO_WATER_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue TAKAO_EXHAUST_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue TAKAO_CAMERA_SHAKE;
    public static final ForgeConfigSpec.BooleanValue TAKAO_HUD;
    public static final ForgeConfigSpec.DoubleValue TAKAO_PARTICLE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue TAKAO_CAMERA_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue TAKAO_VOLUME;

    static {
        BUILDER.comment("The IJN Takao as you see and hear her.").push("takao");
        TAKAO_WATER_PARTICLES = BUILDER
                .comment("Her bow waves, foam and wake, and the water her shells throw up.")
                .define("takaoWaterParticles", true);
        TAKAO_EXHAUST_PARTICLES = BUILDER
                .comment("The smoke from her two funnels.")
                .define("takaoExhaustParticles", true);
        TAKAO_CAMERA_SHAKE = BUILDER
                .comment("Your view shakes as her guns fire, and as she's hit.")
                .define("takaoCameraShake", true);
        TAKAO_HUD = BUILDER
                .comment("Her instruments and the state of her guns, aboard her. (F1 hides them too.)")
                .define("takaoHUD", true);
        TAKAO_PARTICLE_MULTIPLIER = BUILDER
                .comment("How much smoke, fire and water she makes (Minecraft's own Particles setting lowers it further).")
                .defineInRange("takaoParticleMultiplier", 1.0, 0.0, 3.0);
        TAKAO_CAMERA_DISTANCE = BUILDER
                .comment("How far off the outside cameras are, times their own distance (the mouse wheel changes it too, aboard her).")
                .defineInRange("takaoCameraDistance", 1.0, 0.3, 1.6);
        TAKAO_VOLUME = BUILDER
                .comment("How loud her engines, her guns' machinery and her wake are.")
                .defineInRange("takaoEngineVolume", 1.0, 0.0, 2.0);
        BUILDER.pop();
    }

    // King Ghidorah's storm (client.StormClient, client.render.StormClouds).
    public static final ForgeConfigSpec.BooleanValue STORM_DARKNESS;
    public static final ForgeConfigSpec.BooleanValue STORM_RAIN;
    public static final ForgeConfigSpec.BooleanValue STORM_FOG;
    public static final ForgeConfigSpec.BooleanValue STORM_WIND;
    public static final ForgeConfigSpec.BooleanValue STORM_THUNDER;
    public static final ForgeConfigSpec.BooleanValue STORM_INNER_LIGHTNING;
    public static final ForgeConfigSpec.BooleanValue STORM_SHAKE;
    public static final ForgeConfigSpec.DoubleValue STORM_SHAKE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue STORM_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue STORM_LOD;
    public static final ForgeConfigSpec.BooleanValue STORM_OPTIMIZED;
    public static final ForgeConfigSpec.IntValue STORM_RENDER_DISTANCE;
    public static final ForgeConfigSpec.EnumValue<StormQuality> STORM_QUALITY;

    /** How finely its clouds are drawn: how far apart their boxes are, as many times as at the finest. */
    public enum StormQuality {
        LOW(1.8), MEDIUM(1.35), HIGH(1.0);

        public final double coarse;

        StormQuality(double coarse) {
            this.coarse = coarse;
        }
    }

    static {
        BUILDER.comment("King Ghidorah's storm as you see and hear it, on this computer only.").push("king_ghidorah_storm");
        STORM_DARKNESS = BUILDER
                .comment("The daylight dims under it (only for you, only while you're under it).")
                .define("enableStormDarkness", true);
        STORM_RAIN = BUILDER
                .comment("Rain falls under it. Off, as the storm in the picture it was made from has none.")
                .define("enableStormRain", false);
        STORM_FOG = BUILDER
                .comment("The horizon goes the storm's grey under it, and it's thick inside its clouds.")
                .define("enableStormFog", true);
        STORM_WIND = BUILDER
                .comment("The wind and the rumble of it.")
                .define("enableStormWind", true);
        STORM_THUNDER = BUILDER
                .comment("Thunder, near and far.")
                .define("enableStormThunder", true);
        STORM_INNER_LIGHTNING = BUILDER
                .comment("Golden flashes inside the clouds (disableFlashingEffects turns them off too).")
                .define("enableInternalCloudLightning", true);
        STORM_SHAKE = BUILDER
                .comment("Your view shakes as he lands. (cameraShake and the rest of the environment settings go for it too.)")
                .define("enableCameraShake", true);
        STORM_SHAKE_MULTIPLIER = BUILDER
                .comment("...how hard.")
                .defineInRange("cameraShakeMultiplier", 1.0, 0.0, 3.0);
        STORM_PARTICLES = BUILDER
                .comment("How much vapour, wind, dust and debris there is (Minecraft's own Particles setting lowers it further).")
                .defineInRange("stormParticleDensity", 1.0, 0.0, 2.0);
        STORM_LOD = BUILDER
                .comment("From far off it's drawn with fewer, bigger boxes.")
                .define("enableCloudLevelOfDetail", true);
        STORM_OPTIMIZED = BUILDER
                .comment("The cloud stays in the graphics card's memory, and is only moved and turned. Off: worked out again as it goes, which is",
                        "slower, if another mod's rendering doesn't get on with it. (With a shader pack on it's always done that way.)")
                .define("enableOptimizedCloudRendering", true);
        STORM_RENDER_DISTANCE = BUILDER
                .comment("How far off its nearest edge can be and still be seen (blocks).")
                .defineInRange("stormRenderDistance", 768, 256, 2048);
        STORM_QUALITY = BUILDER
                .comment("How finely it's drawn: LOW, MEDIUM or HIGH.")
                .defineEnum("stormQuality", StormQuality.HIGH);
        BUILDER.pop();
    }

    // The atomic blast (client.render.NuclearCloud, client.render.BlastTimeline). The defaults are a proposal for the
    // film's sequence at a playable pace, not timings measured from it.
    static {
        BUILDER.comment("What the atomic blast looks like (Godzilla's atomic breath landing, or a nuclear bomb). Only the look:",
                "the damage, crater and flattening happen at the moment of impact whatever these say. Times are counted",
                "from the impact.").push("atomicBlast");
    }

    public static final ForgeConfigSpec.IntValue CLOUD_HEIGHT = BUILDER
            .comment("How tall the mushroom cloud grows, in blocks above ground zero (the top of its cap). Everything else",
                    "is in proportion: at 240 its cap is about 290 blocks across and 80 deep, its stem about 70 thick, the",
                    "fireball about 70 across, and the dust wave rolls out about 230 blocks.")
            .defineInRange("cloudHeight", 240, 20, 1000);

    public static final ForgeConfigSpec.IntValue FLASH_STRENGTH = BUILDER
            .comment("How strongly the flash whites out your view, in percent (0 = not at all). The flash in the world stays,",
                    "dimmed at 0. Minecraft's \"Hide Lightning Flashes\" accessibility option also turns the white-out off.")
            .defineInRange("flashStrength", 100, 0, 100);

    public static final ForgeConfigSpec.DoubleValue FLASH_SECONDS = BUILDER
            .comment("How long the blinding flash lasts: white-hot at once, then dying away.")
            .defineInRange("flashSeconds", 1.5, 0.2, 5.0);

    public static final ForgeConfigSpec.DoubleValue FIREBALL_SECONDS = BUILDER
            .comment("How long the fireball blazes (expanding and rising) before it cools from the outside in.")
            .defineInRange("fireballSeconds", 4.0, 1.0, 20.0);

    public static final ForgeConfigSpec.DoubleValue SHOCKWAVE_SECONDS = BUILDER
            .comment("How long the ground-level dust wave takes to roll out to its full reach (fast at first, then slowing).")
            .defineInRange("shockwaveSeconds", 8.0, 1.0, 30.0);

    public static final ForgeConfigSpec.IntValue RISE_SECONDS = BUILDER
            .comment("How long the column takes to rise and the cap to spread to their full size.")
            .defineInRange("riseSeconds", 30, 5, 300);

    public static final ForgeConfigSpec.IntValue COOLING_SECONDS = BUILDER
            .comment("When the fire glowing inside the cloud has died out (before its smoke goes).")
            .defineInRange("coolingSeconds", 30, 2, 300);

    public static final ForgeConfigSpec.IntValue MATURE_SECONDS = BUILDER
            .comment("How long the full-grown cloud then towers over ground zero, slowly rising, spreading and rolling over.")
            .defineInRange("matureSeconds", 60, 0, 600);

    public static final ForgeConfigSpec.IntValue DISSIPATE_SECONDS = BUILDER
            .comment("How long it then takes to break up: the cap broadens and thins from its edges, then the stem and its",
                    "heart go, leaving scattered smoke and a haze over the ground that fade last.")
            .defineInRange("dissipateSeconds", 90, 5, 600);

    static {
        BUILDER.pop();
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
