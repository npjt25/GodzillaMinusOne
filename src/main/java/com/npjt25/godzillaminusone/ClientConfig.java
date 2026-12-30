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
    public static final ForgeConfigSpec.DoubleValue EFFECT_PARTICLES;
    public static final ForgeConfigSpec.IntValue MOST_PARTICLES;
    public static final ForgeConfigSpec.DoubleValue LEAST_DETAIL;
    public static final ForgeConfigSpec.DoubleValue BREATH_DARKNESS;
    public static final ForgeConfigSpec.IntValue BREATH_FLASH;
    public static final ForgeConfigSpec.BooleanValue BREATH_HUSH;
    public static final ForgeConfigSpec.BooleanValue SOUND_TRAVELS;
    public static final ForgeConfigSpec.BooleanValue UNDERWATER_MUFFLING;
    public static final ForgeConfigSpec.BooleanValue ECHOES;
    public static final ForgeConfigSpec.BooleanValue VOICES_FIRST;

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

        BUILDER.comment("How much is drawn, on this computer only. The settings screen's graphics presets (Low, Medium, High, Cinematic)",
                "set these together with the storm's, the vehicles' and the debris; High is how the mod comes.").push("graphics");
        EFFECT_PARTICLES = BUILDER
                .comment("How much smoke, spray, mist, fire and flying wreckage the mod's effects have (1.0: as the mod has it).")
                .defineInRange("effectParticleMultiplier", 1.0, 0.1, 2.0);
        MOST_PARTICLES = BUILDER
                .comment("With this many of the mod's particles about, no more smoke, spray, mist, fire or wreckage till some have gone.",
                        "(Light, shockwaves and the mushroom cloud always show.)")
                .defineInRange("mostEffectParticles", 12000, 500, 16000);
        LEAST_DETAIL = BUILDER
                .comment("From far off, the pieces of a monster's model (a scale, a small spike) that would come to less than this many",
                        "pixels on your screen aren't drawn. 0: every one always is.")
                .defineInRange("leastDetailPixels", 1.0, 0.0, 6.0);
        BUILDER.pop();

        BUILDER.comment("Godzilla's atomic breath as you see it, on this computer only.").push("atomic_breath_effects");
        BREATH_DARKNESS = BUILDER
                .comment("How far the day dims as he charges near you (0: not at all).")
                .defineInRange("breathDarkness", 0.45, 0.0, 1.0);
        BREATH_FLASH = BUILDER
                .comment("How strong the glare is as he fires, if you're looking (0: none; disableFlashingEffects goes for it too).")
                .defineInRange("breathFlash", 55, 0, 100);
        BREATH_HUSH = BUILDER
                .comment("The world goes quiet for a moment just before he fires.")
                .define("hushBeforeBreath", true);
        BUILDER.pop();

        BUILDER.comment("How the monsters sound from where you are, on this computer only.").push("sound");
        SOUND_TRAVELS = BUILDER
                .comment("What's far off is heard later: a second for every 340 blocks, two at most.")
                .define("soundTravels", true);
        UNDERWATER_MUFFLING = BUILDER
                .comment("With one of you under water and the other not, they sound dull and deep.")
                .define("underwaterMuffling", true);
        ECHOES = BUILDER
                .comment("A roar far off comes back once, faintly.")
                .define("roarEchoes", true);
        VOICES_FIRST = BUILDER
                .comment("While one of them roars, breaking blocks, explosions and weather are quieter.")
                .define("voicesFirst", true);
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

    public static final ForgeConfigSpec.BooleanValue STORM_BILLOWS;
    public static final ForgeConfigSpec.EnumValue<BillowQuality> STORM_BILLOW_QUALITY;
    public static final ForgeConfigSpec.DoubleValue STORM_BILLOW_DENSITY;
    public static final ForgeConfigSpec.DoubleValue STORM_BILLOW_SPEED;
    public static final ForgeConfigSpec.DoubleValue STORM_BILLOW_DARKNESS;
    // Its light over the land, with a shader pack that knows of it (client.StormAtmosphere, client.ShaderStorm)
    public static final ForgeConfigSpec.BooleanValue SHADER_INTEGRATION;
    public static final ForgeConfigSpec.BooleanValue ATMOSPHERE;
    public static final ForgeConfigSpec.IntValue ATMOSPHERE_RADIUS;
    public static final ForgeConfigSpec.IntValue ATMOSPHERE_FULL_RADIUS;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_SKY;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_SUNLIGHT;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_SUN;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_FOG;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_SATURATION;
    public static final ForgeConfigSpec.DoubleValue ATMOSPHERE_CLOUDS;
    public static final ForgeConfigSpec.BooleanValue GOLDEN_LIGHTNING;
    public static final ForgeConfigSpec.BooleanValue REDUCED_FLASHES;
    // What the mod says, and the black rain (client.Notices, client.render.BlackRain)
    public static final ForgeConfigSpec.BooleanValue SHOW_MESSAGES;
    public static final ForgeConfigSpec.BooleanValue SHOW_BLACK_RAIN_MESSAGE;
    public static final ForgeConfigSpec.BooleanValue BLACK_RAIN;
    public static final ForgeConfigSpec.BooleanValue BLACK_RAIN_AFTER_BREATH;

    /** How many billows its clouds are made of: how far apart the large ones are, and how many middling and small ones to each. */
    public enum BillowQuality {
        LOW(1.5, 0.0, 0.0), MEDIUM(1.2, 0.6, 0.0), HIGH(1.0, 1.0, 1.0), ULTRA(1.0, 1.8, 2.0);

        public final double coarse;
        public final double middling;
        public final double small;

        BillowQuality(double coarse, double middling, double small) {
            this.coarse = coarse;
            this.middling = middling;
            this.small = small;
        }
    }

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
                .define("enableInternalCloudIllumination", true);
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
        STORM_BILLOWS = BUILDER
                .comment("Its clouds are soft, rounded billows of smoke. Off: the plain boxes they're laid out by.")
                .define("enableVolumetricStormBillows", true);
        STORM_BILLOW_QUALITY = BUILDER
                .comment("How many billows there are: LOW, MEDIUM, HIGH or ULTRA. (Fewer from far off, and with a shader pack on.)")
                .defineEnum("stormBillowQuality", BillowQuality.HIGH);
        STORM_BILLOW_DENSITY = BUILDER
                .comment("How close together they are, as many times as usual.")
                .defineInRange("stormBillowDensity", 1.0, 0.25, 2.0);
        STORM_BILLOW_SPEED = BUILDER
                .comment("How fast they roll and drift, as many times as usual (0: not at all; the storm still turns).")
                .defineInRange("stormBillowMovementSpeed", 1.0, 0.0, 4.0);
        STORM_BILLOW_DARKNESS = BUILDER
                .comment("How dark they are: more is darker.")
                .defineInRange("stormBillowDarkness", 1.0, 0.5, 2.0);
        BUILDER.pop();

        BUILDER.comment("What King Ghidorah's storm does to the sky, the light and the air around it, on this computer only. With Oculus (or Iris) and a",
                "shader pack that knows of the storm (Solas_G1_Ghidorah_Storm.zip) the pack does it, from these; without, the game's own sky and fog do.")
                .push("king_ghidorah_storm_atmosphere");
        SHADER_INTEGRATION = BUILDER
                .comment("Tells the shader pack about the storm. Off, or with a pack that doesn't know of it: the pack looks as it always does.")
                .define("enableGhidorahShaderIntegration", true);
        ATMOSPHERE = BUILDER
                .comment("The storm darkens the sky and the land around it.")
                .define("enableGhidorahAtmosphere", true);
        ATMOSPHERE_RADIUS = BUILDER
                .comment("How far from its middle nothing's left of that (blocks).")
                .defineInRange("stormAtmosphereRadius", 600, 200, 2000);
        ATMOSPHERE_FULL_RADIUS = BUILDER
                .comment("How far from its middle it's at its fullest (blocks).")
                .defineInRange("stormFullIntensityRadius", 200, 0, 1000);
        ATMOSPHERE_SKY = BUILDER
                .comment("How dark and grey the sky gets (0 to 1).")
                .defineInRange("stormSkyDarkness", 0.75, 0.0, 1.0);
        ATMOSPHERE_SUNLIGHT = BUILDER
                .comment("How much of the direct sunlight (and moonlight) it takes away (0 to 1).")
                .defineInRange("stormSunlightReduction", 0.70, 0.0, 1.0);
        ATMOSPHERE_SUN = BUILDER
                .comment("How much of the sun itself, and the moon, it hides (0 to 1).")
                .defineInRange("stormSunVisibilityReduction", 0.90, 0.0, 1.0);
        ATMOSPHERE_FOG = BUILDER
                .comment("How thick the air gets, as many times as usual.")
                .defineInRange("stormFogMultiplier", 1.50, 1.0, 3.0);
        ATMOSPHERE_SATURATION = BUILDER
                .comment("How much of the colour goes out of everything (0 to 1).")
                .defineInRange("stormSaturationReduction", 0.25, 0.0, 1.0);
        ATMOSPHERE_CLOUDS = BUILDER
                .comment("How much of the sky the shader pack's own clouds cover (0 to 1).")
                .defineInRange("stormCloudCoverage", 0.95, 0.0, 1.0);
        GOLDEN_LIGHTNING = BUILDER
                .comment("The storm's lightning lights up the clouds, the land and the air gold for a moment.")
                .define("enableGoldenLightningIllumination", true);
        REDUCED_FLASHES = BUILDER
                .comment("Those flashes are far fainter and slower. (disableFlashingEffects, and Minecraft's own Hide Lightning Flashes, turn them off.)")
                .define("enableReducedLightningFlashes", false);
        BUILDER.pop();

        BUILDER.comment("What the mod says, and black rain, on this computer only.").push("messages_and_black_rain");
        SHOW_MESSAGES = BUILDER
                .comment("The messages the mod puts over the hotbar and in the chat when something happens (black rain, a bomb on its way, a ship sinking,",
                        "a breath recharging, what a seat's keys do...). Answers to commands and the radar's readings are always shown.")
                .define("showModMessages", true);
        SHOW_BLACK_RAIN_MESSAGE = BUILDER
                .comment("\"Black Rain?\", as it begins (showModMessages off hides it too).")
                .define("showBlackRainMessage", true);
        BLACK_RAIN = BUILDER
                .comment("Black rain falls at all: after an atomic breath's blast, and after a nuclear bomb.")
                .define("enableBlackRain", true);
        BLACK_RAIN_AFTER_BREATH = BUILDER
                .comment("Black rain falls after Godzilla's atomic breath. Off: only after a nuclear bomb.")
                .define("enableAtomicBreathBlackRain", true);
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
