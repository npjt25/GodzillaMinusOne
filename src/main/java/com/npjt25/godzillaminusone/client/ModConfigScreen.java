package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * The mod's settings screen (Mods, Godzilla Minus One, Config). Changes are saved right away. The atomic breath's
 * and the roar's intervals, how long he lies defeated and what becomes of Minus One then are gameplay settings
 * (config/godzillaminusone-common.toml): they apply to worlds played
 * on this computer; a dedicated server keeps its own. The atomic blast's settings are this player's own
 * (config/godzillaminusone-client.toml, which also has the flash's, fireball's, dust wave's and cooling's times).
 */
public class ModConfigScreen extends Screen {
    private static final String KEY = "config." + GodzillaMinusOne.MODID;
    private static final int WIDTH = 150;

    @Nullable
    private final Screen parent;
    /** 0: the monsters' own settings; 1: Pursuit &amp; Encounters (0.2.0: his visits, the siren, the radar, Ghidorah's meteor); 2: King Ghidorah's storm; 3: its clouds and light, messages and black rain; 4: graphics, sound and what destruction leaves; 5, 6: the Odo Island Monster; 7, 8: Ghidorah. */
    private final int page;

    public ModConfigScreen(@Nullable Screen parent) {
        this(parent, 0);
    }

    public ModConfigScreen(@Nullable Screen parent, int page) {
        super(Component.translatable(page == 1 ? KEY + ".encounters.title" : page == 2 ? KEY + ".storm.title" : page == 3 ? KEY + ".sky.title"
                : page == 4 ? KEY + ".graphics.title" : page >= 7 ? KEY + ".wyvern.title" : page >= 5 ? KEY + ".odo.title" : KEY + ".title"));
        this.parent = parent;
        this.page = page;
    }

    @Override
    protected void init() {
        if (this.page == 1) {
            encounters();
            return;
        }
        if (this.page == 2) {
            storm();
            return;
        }
        if (this.page == 3) {
            sky();
            return;
        }
        if (this.page == 4) {
            graphics();
            return;
        }
        if (this.page >= 7) {
            wyvern();
            return;
        }
        if (this.page >= 5) {
            odo();
            return;
        }
        // two columns of eight rows, clear of the Done button even on a small window
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        addRenderableWidget(CycleButton.onOffBuilder(ClientConfig.SHOW_BOSS_BAR.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".show_boss_bar.tooltip")))
                .create(left, y, WIDTH, 20, Component.translatable(KEY + ".show_boss_bar"), (button, value) -> {
                    ClientConfig.SHOW_BOSS_BAR.set(value);
                    ClientConfig.SPEC.save();
                }));
        addSlider(new NumberSlider(right, y, Config.SPEC, Config.ATOMIC_BREATH_COOLDOWN, 10, 600, 10, "breath_interval", ModConfigScreen::time));
        addSlider(new NumberSlider(left, y + row, Config.SPEC, Config.ROAR_INTERVAL, 0, 600, 30, "roar_interval", ModConfigScreen::time));
        // the atomic blast's look
        addSlider(new NumberSlider(right, y + row, ClientConfig.SPEC, ClientConfig.CLOUD_HEIGHT, 40, 600, 10, "cloud_height",
                blocks -> Component.translatable(KEY + ".blocks", blocks)));
        addSlider(new NumberSlider(left, y + 2 * row, ClientConfig.SPEC, ClientConfig.FLASH_STRENGTH, 0, 100, 5, "flash_strength",
                percent -> percent == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".percent", percent)));
        addSlider(new NumberSlider(right, y + 2 * row, ClientConfig.SPEC, ClientConfig.RISE_SECONDS, 5, 120, 5, "cloud_rise", ModConfigScreen::time));
        addSlider(new NumberSlider(left, y + 3 * row, ClientConfig.SPEC, ClientConfig.MATURE_SECONDS, 0, 600, 10, "cloud_mature", ModConfigScreen::time));
        addSlider(new NumberSlider(right, y + 3 * row, ClientConfig.SPEC, ClientConfig.DISSIPATE_SECONDS, 10, 600, 10, "cloud_dissipate",
                ModConfigScreen::time));
        // how long he lies defeated when his health runs out
        addSlider(new NumberSlider(left, y + 4 * row, Config.SPEC, Config.DOWNED_SECONDS, 0, 600, 5, "downed_time",
                seconds -> seconds == 0 ? Component.translatable(KEY + ".seconds", 0) : time(seconds)));
        // playing as Godzilla: climb onto things, or walk through them
        addRenderableWidget(CycleButton.booleanBuilder(Component.translatable(KEY + ".stride.through"), Component.translatable(KEY + ".stride.climb"))
                .withInitialValue(ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".stride.tooltip")))
                .create(right, y + 4 * row, WIDTH, 20, Component.translatable(KEY + ".stride"), (button, value) -> {
                    ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.set(value);
                    ClientConfig.SPEC.save();
                    PlayerGodzillaControls.stride(false);
                }));
        // King Ghidorah: whether he flies off when his health runs low, and how hard his entrance shakes your view
        addRenderableWidget(CycleButton.onOffBuilder(Config.GHIDORAH_RETREATS.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".ghidorah_retreats.tooltip")))
                .create(left, y + 5 * row, WIDTH, 20, Component.translatable(KEY + ".ghidorah_retreats"), (button, value) -> {
                    Config.GHIDORAH_RETREATS.set(value);
                    Config.SPEC.save();
                }));
        addSlider(new NumberSlider(right, y + 5 * row, ClientConfig.SPEC, ClientConfig.GHIDORAH_SHAKE, 0, 100, 10, "ghidorah_shake",
                percent -> percent == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".percent", percent)));
        // King Ghidorah dead: how long his corpse lies there, and whether he then gets up or disintegrates
        addSlider(new NumberSlider(left, y + 6 * row, Config.SPEC, Config.GHIDORAH_CORPSE_SECONDS, 0, 600, 10, "ghidorah_corpse",
                seconds -> seconds == 0 ? Component.translatable(KEY + ".seconds", 0) : time(seconds)));
        addRenderableWidget(CycleButton.booleanBuilder(Component.translatable(KEY + ".ghidorah_gets_up.yes"),
                        Component.translatable(KEY + ".ghidorah_gets_up.no"))
                .withInitialValue(Config.GHIDORAH_GETS_UP.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".ghidorah_gets_up.tooltip")))
                .create(right, y + 6 * row, WIDTH, 20, Component.translatable(KEY + ".ghidorah_gets_up"), (button, value) -> {
                    Config.GHIDORAH_GETS_UP.set(value);
                    Config.SPEC.save();
                }));
        // Ghidorah: how fast it flies (the server reads it every tick)
        addSlider(new NumberSlider(left, y + 7 * row, Config.SPEC, Config.BOSS_FLIGHT_SPEED, 25, 400, 5, "boss_flight_speed",
                percent -> Component.translatable(KEY + ".percent", percent)));
        // Godzilla Minus One brought down: rises as Minus Zero, gets back up as himself, or dies
        addRenderableWidget(CycleButton.builder(Downed::label)
                .withValues(Downed.values())
                .withInitialValue(Downed.current())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".minus_one_downed.tooltip")))
                .create(right, y + 7 * row, WIDTH, 20, Component.translatable(KEY + ".minus_one_downed"), (button, value) -> value.apply()));
        addRenderableWidget(Button.builder(Component.translatable(KEY + ".encounters.open"), button -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new ModConfigScreen(this.parent, 1));
                    }
                })
                .tooltip(Tooltip.create(Component.translatable(KEY + ".encounters.open.tooltip")))
                .bounds(this.width / 2 - 155, this.height - 40, WIDTH, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 5, this.height - 40, WIDTH, 20)
                .build());
    }

    /**
     * Pursuit &amp; Encounters: a preset, whether he comes on his own (and how likely, and how long between), at sea,
     * and to settlements (and whether their buildings suffer), personalities, the signs of him (animals fleeing,
     * villagers hiding), the radar's readout and its interference, the air raid siren's reach, cinematic mode, and
     * Ghidorah's meteor (whether he comes as one, how near wakes him, whether creative players do).
     */
    private void encounters() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        addRenderableWidget(CycleButton.builder((Config.Preset p) -> Component.translatable(KEY + ".preset." + p.name().toLowerCase(java.util.Locale.ROOT)))
                .withValues(Config.Preset.values())
                .withInitialValue(Config.PRESET.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".preset.tooltip")))
                .create(left, y, WIDTH, 20, Component.translatable(KEY + ".preset"), (button, value) -> {
                    if (value == Config.Preset.CUSTOM) {
                        Config.PRESET.set(value);
                        Config.SPEC.save();
                    } else {
                        com.npjt25.godzillaminusone.encounter.Presets.apply(value);
                    }
                    // (the rest of this page shows what the preset set)
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(new ModConfigScreen(this.parent, 1));
                    }
                }));
        toggle(right, y, Config.NATURAL_ENCOUNTERS, "natural_encounters");
        addSlider(new NumberSlider(left, y + row, Config.SPEC, (int) Math.round(Config.ENCOUNTER_CHANCE.get() * 100.0),
                percent -> Config.ENCOUNTER_CHANCE.set(percent / 100.0), 0, 100, 5, "encounter_chance",
                percent -> percent == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".percent", percent)));
        addSlider(new NumberSlider(right, y + row, Config.SPEC, Config.ENCOUNTER_COOLDOWN_MIN_DAYS, 0, 30, 1, "encounter_cooldown",
                days -> Component.translatable(KEY + ".days", days)));
        toggle(left, y + 2 * row, Config.OCEAN_ENCOUNTERS, "ocean_encounters");
        toggle(right, y + 2 * row, Config.SETTLEMENT_INVASIONS, "settlement_invasions");
        toggle(left, y + 3 * row, Config.SETTLEMENT_TERRAIN_DAMAGE, "settlement_damage");
        toggle(right, y + 3 * row, Config.PERSONALITIES, "personalities");
        toggle(left, y + 4 * row, Config.ENVIRONMENT_EFFECTS, "environment_effects");
        toggle(right, y + 4 * row, Config.RADAR_ADVANCED, "advanced_radar");
        toggle(left, y + 5 * row, Config.RADAR_INTERFERENCE, "radar_interference");
        addSlider(new NumberSlider(right, y + 5 * row, Config.SPEC, Config.SIREN_DETECTION, 50, 500, 10, "siren_detection",
                blocks -> Component.translatable(KEY + ".blocks", blocks)));
        toggle(left, y + 6 * row, Config.CINEMATIC_MODE, "cinematic_mode");
        toggle(right, y + 6 * row, Config.METEOR_ENTRANCE, "meteor_entrance");
        addSlider(new NumberSlider(left, y + 7 * row, Config.SPEC, Config.METEOR_ACTIVATION_DISTANCE, 10, 120, 5, "meteor_wake_distance",
                blocks -> Component.translatable(KEY + ".blocks", blocks)));
        toggle(right, y + 7 * row, Config.METEOR_CREATIVE_WAKES, "meteor_creative_wakes");
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> open(0))
                .bounds(this.width / 2 - 155, this.height - 40, 70, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + ".storm.open"), button -> open(2))
                .tooltip(Tooltip.create(Component.translatable(KEY + ".storm.open.tooltip")))
                .bounds(this.width / 2 - 80, this.height - 40, 160, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 85, this.height - 40, 70, 20)
                .build());
    }

    private void open(int page) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(new ModConfigScreen(this.parent, page));
        }
    }

    /**
     * King Ghidorah's storm: whether he comes in out of it, and whether it then stays (this one at once, whatever he's at:
     * off, it fades away; on, it gathers over him again); what he does with it; its height, its size and its lightning; and
     * how this player sees it.
     */
    private void storm() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        plain(left, y, Config.SPEC, Config.STORM_PERSISTENT, "storm_persistent");
        plain(right, y, Config.SPEC, Config.STORM_ENTRANCE, "storm_entrance");
        plain(left, y + row, Config.SPEC, Config.STORM_VILLAGE_TRAVEL, "storm_travel");
        plain(right, y + row, Config.SPEC, Config.STORM_VILLAGE_DESTRUCTION, "storm_villages");
        addSlider(new NumberSlider(left, y + 2 * row, Config.SPEC, Config.KING_GHIDORAH_MAX_FLIGHT, 100, 400, 10, "storm_flight_height",
                blocks -> Component.translatable(KEY + ".blocks", blocks)));
        addSlider(new NumberSlider(right, y + 2 * row, Config.SPEC, (int) Math.round(Config.STORM_RADIUS.get()),
                blocks -> Config.STORM_RADIUS.set((double) blocks), 100, 400, 10, "storm_radius", blocks -> Component.translatable(KEY + ".blocks", blocks)));
        plain(left, y + 3 * row, Config.SPEC, Config.STORM_LIGHTNING, "storm_lightning");
        plain(right, y + 3 * row, Config.SPEC, Config.STORM_LIGHTNING_FIRE, "storm_lightning_fire");
        plain(left, y + 4 * row, Config.SPEC, Config.LANDING_BREAKS, "storm_landing_breaks");
        addSlider(new NumberSlider(right, y + 4 * row, Config.SPEC, Config.VILLAGE_AERIAL_PASSES, 0, 8, 1, "storm_passes",
                n -> n == 0 ? CommonComponents.OPTION_OFF : Component.literal(Integer.toString(n))));
        plain(left, y + 5 * row, ClientConfig.SPEC, ClientConfig.STORM_DARKNESS, "storm_darkness");
        plain(right, y + 5 * row, ClientConfig.SPEC, ClientConfig.STORM_FOG, "storm_fog");
        plain(left, y + 6 * row, ClientConfig.SPEC, ClientConfig.STORM_RAIN, "storm_rain");
        plain(right, y + 6 * row, ClientConfig.SPEC, ClientConfig.STORM_INNER_LIGHTNING, "storm_inner_lightning");
        addRenderableWidget(CycleButton.builder((ClientConfig.StormQuality q) -> Component.translatable(KEY + ".storm_quality." + q.name().toLowerCase(java.util.Locale.ROOT)))
                .withValues(ClientConfig.StormQuality.values())
                .withInitialValue(ClientConfig.STORM_QUALITY.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".storm_quality.tooltip")))
                .create(left, y + 7 * row, WIDTH, 20, Component.translatable(KEY + ".storm_quality"), (button, value) -> {
                    ClientConfig.STORM_QUALITY.set(value);
                    ClientConfig.SPEC.save();
                }));
        plain(right, y + 7 * row, ClientConfig.SPEC, ClientConfig.STORM_SHAKE, "storm_shake");
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> open(1))
                .bounds(this.width / 2 - 155, this.height - 40, 70, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + ".sky.open"), button -> open(3))
                .tooltip(Tooltip.create(Component.translatable(KEY + ".sky.open.tooltip")))
                .bounds(this.width / 2 - 80, this.height - 40, 160, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 85, this.height - 40, 70, 20)
                .build());
    }

    /** What the mod says and its black rain; the storm's billows, and its light over the land: all this player's own. */
    private void sky() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        plain(left, y, ClientConfig.SPEC, ClientConfig.SHOW_MESSAGES, "show_messages");
        plain(right, y, ClientConfig.SPEC, ClientConfig.SHOW_BLACK_RAIN_MESSAGE, "show_black_rain_message");
        plain(left, y + row, ClientConfig.SPEC, ClientConfig.BLACK_RAIN, "black_rain");
        plain(right, y + row, ClientConfig.SPEC, ClientConfig.BLACK_RAIN_AFTER_BREATH, "black_rain_after_breath");
        plain(left, y + 2 * row, ClientConfig.SPEC, ClientConfig.STORM_BILLOWS, "storm_billows");
        addRenderableWidget(CycleButton.builder((ClientConfig.BillowQuality q) -> Component.translatable(KEY + ".billow_quality." + q.name().toLowerCase(java.util.Locale.ROOT)))
                .withValues(ClientConfig.BillowQuality.values())
                .withInitialValue(ClientConfig.STORM_BILLOW_QUALITY.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".billow_quality.tooltip")))
                .create(right, y + 2 * row, WIDTH, 20, Component.translatable(KEY + ".billow_quality"), (button, value) -> {
                    ClientConfig.STORM_BILLOW_QUALITY.set(value);
                    ClientConfig.SPEC.save();
                }));
        percent(left, y + 3 * row, ClientConfig.STORM_BILLOW_DENSITY, 25, 200, "billow_density");
        percent(right, y + 3 * row, ClientConfig.STORM_BILLOW_SPEED, 0, 400, "billow_speed");
        percent(left, y + 4 * row, ClientConfig.STORM_BILLOW_DARKNESS, 50, 200, "billow_darkness");
        plain(right, y + 4 * row, ClientConfig.SPEC, ClientConfig.GOLDEN_LIGHTNING, "golden_lightning");
        plain(left, y + 5 * row, ClientConfig.SPEC, ClientConfig.ATMOSPHERE, "storm_atmosphere");
        plain(right, y + 5 * row, ClientConfig.SPEC, ClientConfig.SHADER_INTEGRATION, "shader_integration");
        percent(left, y + 6 * row, ClientConfig.ATMOSPHERE_SKY, 0, 100, "storm_sky_darkness");
        percent(right, y + 6 * row, ClientConfig.ATMOSPHERE_FOG, 100, 300, "storm_fog_multiplier");
        percent(left, y + 7 * row, ClientConfig.ATMOSPHERE_SUNLIGHT, 0, 100, "storm_sunlight");
        plain(right, y + 7 * row, ClientConfig.SPEC, ClientConfig.REDUCED_FLASHES, "reduced_flashes");
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> open(2))
                .bounds(this.width / 2 - 155, this.height - 40, 70, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + ".graphics.open"), button -> open(4))
                .tooltip(Tooltip.create(Component.translatable(KEY + ".graphics.open.tooltip")))
                .bounds(this.width / 2 - 80, this.height - 40, 160, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 85, this.height - 40, 70, 20)
                .build());
    }

    /** How much is drawn (all at once by a preset, or one by one), his breath and the monsters' sounds; and what their destruction leads to. */
    private void graphics() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        addRenderableWidget(CycleButton.builder((GraphicsPresets p) -> Component.translatable(KEY + ".graphics." + p.name().toLowerCase(java.util.Locale.ROOT)))
                .withValues(GraphicsPresets.values())
                .withInitialValue(GraphicsPresets.current())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + ".graphics.tooltip")))
                .create(left, y, WIDTH, 20, Component.translatable(KEY + ".graphics"), (button, value) -> {
                    if (value != GraphicsPresets.CUSTOM) {
                        value.apply();
                        open(4);        // (the rest of this page shows what it set)
                    }
                }));
        percent(right, y, ClientConfig.EFFECT_PARTICLES, 10, 200, "effect_particles");
        percent(left, y + row, ClientConfig.ENV_PARTICLES, 0, 200, "environment_particles");
        percent(right, y + row, ClientConfig.STORM_PARTICLES, 0, 200, "storm_particles");
        addSlider(new NumberSlider(left, y + 2 * row, ClientConfig.SPEC, ClientConfig.MOST_PARTICLES, 500, 16000, 500, "most_particles",
                n -> Component.literal(Integer.toString(n))));
        addSlider(new NumberSlider(right, y + 2 * row, ClientConfig.SPEC, (int) Math.round(ClientConfig.LEAST_DETAIL.get() * 10.0),
                n -> ClientConfig.LEAST_DETAIL.set(n / 10.0), 0, 60, 5, "least_detail",
                n -> n == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".pixels", Float.toString(n / 10.0F))));
        percent(left, y + 3 * row, ClientConfig.BREATH_DARKNESS, 0, 100, "breath_darkness");
        addSlider(new NumberSlider(right, y + 3 * row, ClientConfig.SPEC, ClientConfig.BREATH_FLASH, 0, 100, 5, "breath_flash",
                percent -> percent == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".percent", percent)));
        plain(left, y + 4 * row, ClientConfig.SPEC, ClientConfig.BREATH_HUSH, "breath_hush");
        plain(right, y + 4 * row, ClientConfig.SPEC, ClientConfig.SOUND_TRAVELS, "sound_travels");
        plain(left, y + 5 * row, ClientConfig.SPEC, ClientConfig.UNDERWATER_MUFFLING, "underwater_muffling");
        plain(right, y + 5 * row, ClientConfig.SPEC, ClientConfig.ECHOES, "roar_echoes");
        plain(left, y + 6 * row, Config.SPEC, Config.STRUCTURAL_COLLAPSE, "structural_collapse");
        plain(right, y + 6 * row, Config.SPEC, Config.TREES_FALL, "trees_fall");
        plain(left, y + 7 * row, Config.SPEC, Config.SHOCKWAVES_SHATTER, "shockwaves_shatter");
        addSlider(new NumberSlider(right, y + 7 * row, Config.SPEC, Config.AFTERMATH_MINUTES, 0, 60, 5, "aftermath",
                minutes -> minutes == 0 ? CommonComponents.OPTION_OFF : Component.translatable(KEY + ".minutes", minutes)));
        bottom(3, "odo", 5);
    }

    /** The Odo Island Monster: what he does (5), and how long, how far and how quick (6). */
    private void odo() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - 7 * row - 20));
        if (this.page == 5) {
            plain(left, y, Config.SPEC, Config.ODO_ADVANCED, "odo_advanced");
            plain(right, y, Config.SPEC, Config.ODO_STALKING, "odo_stalking");
            plain(left, y + row, Config.SPEC, Config.ODO_STEALTH, "odo_stealth");
            plain(right, y + row, Config.SPEC, Config.ODO_SOUND, "odo_sound");
            plain(left, y + 2 * row, Config.SPEC, Config.ODO_LIGHT_REACTION, "odo_light");
            plain(right, y + 2 * row, Config.SPEC, Config.ODO_MANNERISMS, "odo_mannerisms");
            plain(left, y + 3 * row, Config.SPEC, Config.ODO_PROCEDURAL, "odo_procedural");
            plain(right, y + 3 * row, Config.SPEC, Config.ODO_MOMENTUM, "odo_momentum");
            plain(left, y + 4 * row, Config.SPEC, Config.ODO_ENVIRONMENT, "odo_environment");
            plain(right, y + 4 * row, Config.SPEC, Config.ODO_HITS, "odo_hits");
            plain(left, y + 5 * row, Config.SPEC, Config.ODO_OVERSHOOT, "odo_overshoot");
            tenths(right, y + 5 * row, Config.ODO_ACCURACY, 100, 0, 100, 5, "odo_accuracy", ".percent");
            plain(left, y + 6 * row, Config.SPEC, Config.ODO_GRAB, "odo_grab");
            tenths(right, y + 6 * row, Config.ODO_GRAB_CHANCE, 100, 0, 100, 1, "odo_grab_chance", ".percent");
            addSlider(new NumberSlider(left, y + 7 * row, Config.SPEC, Config.ODO_GRAB_COOLDOWN, 0, 300, 5, "odo_grab_cooldown", ModConfigScreen::time));
            tenths(right, y + 7 * row, Config.ODO_GRAB_THROW, 1, 0, 32, 1, "odo_grab_throw", ".blocks");
            bottom(4, "odo.more", 6);
            return;
        }
        addSlider(new NumberSlider(left, y, Config.SPEC, Config.ODO_SEARCH_MIN, 1, 120, 1, "odo_search_min", ModConfigScreen::time));
        addSlider(new NumberSlider(right, y, Config.SPEC, Config.ODO_SEARCH_MAX, 1, 120, 1, "odo_search_max", ModConfigScreen::time));
        addSlider(new NumberSlider(left, y + row, Config.SPEC, Config.ODO_STALK_MIN, 1, 60, 1, "odo_stalk_min", ModConfigScreen::time));
        addSlider(new NumberSlider(right, y + row, Config.SPEC, Config.ODO_STALK_MAX, 1, 60, 1, "odo_stalk_max", ModConfigScreen::time));
        tenths(left, y + 2 * row, Config.ODO_STOMP_RADIUS, 10, 5, 120, 5, "odo_stomp_radius", ".blocks");
        tenths(right, y + 2 * row, Config.ODO_STOMP_PUSH, 10, 5, 160, 5, "odo_stomp_push", ".blocks");
        tenths(left, y + 3 * row, Config.ODO_ACCELERATION, 10, 1, 50, 1, "odo_acceleration", ".seconds");
        tenths(right, y + 3 * row, Config.ODO_DECELERATION, 10, 1, 50, 1, "odo_deceleration", ".seconds");
        tenths(left, y + 4 * row, Config.ODO_BITE_PADDING, 100, 0, 600, 25, "odo_bite_padding", ".blocks");
        bottom(5, "wyvern", 7);
    }

    /** Ghidorah, the one-headed one: what it does (7), and how far, how fast and how often (8). */
    private void wyvern() {
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int row = 22;
        int y = Math.max(24, Math.min(this.height / 6 + 16, this.height - 44 - (this.page == 7 ? 7 : 8) * row - 20));
        if (this.page == 7) {
            plain(left, y, Config.SPEC, Config.GHIDORAH_TRAMPLING, "wyvern_trampling");
            plain(right, y, Config.SPEC, Config.GHIDORAH_DISPLACEMENT, "wyvern_displacement");
            plain(left, y + row, Config.SPEC, Config.GHIDORAH_STUCK_RECOVERY, "wyvern_stuck_recovery");
            plain(right, y + row, Config.SPEC, Config.GHIDORAH_BODY_BREAKS, "wyvern_body_breaks");
            plain(left, y + 2 * row, Config.SPEC, Config.GHIDORAH_LANDING_BREAKS, "wyvern_landing_breaks");
            plain(right, y + 2 * row, Config.SPEC, Config.GHIDORAH_COLLAPSE, "wyvern_collapse");
            plain(left, y + 3 * row, Config.SPEC, Config.GHIDORAH_PURSUIT, "wyvern_pursuit");
            plain(right, y + 3 * row, Config.SPEC, Config.GHIDORAH_AIR_BITE, "wyvern_air_bite");
            plain(left, y + 4 * row, Config.SPEC, Config.GHIDORAH_INTERCEPTION, "wyvern_interception");
            plain(right, y + 4 * row, Config.SPEC, Config.GHIDORAH_DIVE, "wyvern_dive");
            plain(left, y + 5 * row, Config.SPEC, Config.GHIDORAH_PARALLEL, "wyvern_parallel");
            plain(right, y + 5 * row, Config.SPEC, Config.GHIDORAH_LOW, "wyvern_low");
            plain(left, y + 6 * row, Config.SPEC, Config.GHIDORAH_LEADS, "wyvern_leads");
            plain(right, y + 6 * row, Config.SPEC, Config.GHIDORAH_FLIGHT, "wyvern_flight");
            bottom(6, "wyvern.more", 8);
            return;
        }
        tenths(left, y, Config.GHIDORAH_SEES, 1, 50, 1000, 25, "wyvern_sees", ".blocks");
        tenths(right, y, Config.GHIDORAH_HEARS, 1, 50, 1000, 25, "wyvern_hears", ".blocks");
        tenths(left, y + row, Config.GHIDORAH_KEEPS, 1, 100, 1500, 50, "wyvern_keeps", ".blocks");
        addSlider(new NumberSlider(right, y + row, Config.SPEC, Config.GHIDORAH_REMEMBERS, 5, 120, 5, "wyvern_remembers", ModConfigScreen::time));
        tenths(left, y + 2 * row, Config.GHIDORAH_SPEED_NORMAL, 100, 50, 200, 5, "wyvern_speed_normal", ".percent");
        tenths(right, y + 2 * row, Config.GHIDORAH_SPEED_CLOSING, 100, 50, 250, 5, "wyvern_speed_closing", ".percent");
        tenths(left, y + 3 * row, Config.GHIDORAH_SPEED_AGGRESSIVE, 100, 50, 250, 5, "wyvern_speed_aggressive", ".percent");
        tenths(right, y + 3 * row, Config.GHIDORAH_SPEED_DIVE, 100, 50, 300, 5, "wyvern_speed_dive", ".percent");
        tenths(left, y + 4 * row, Config.GHIDORAH_BITE_COOLDOWN_MIN, 10, 10, 600, 5, "wyvern_bite_cooldown_min", ".seconds");
        tenths(right, y + 4 * row, Config.GHIDORAH_BITE_COOLDOWN_MAX, 10, 10, 600, 5, "wyvern_bite_cooldown_max", ".seconds");
        tenths(left, y + 5 * row, Config.GHIDORAH_BANK, 1, 0, 60, 5, "wyvern_bank", ".degrees");
        tenths(right, y + 5 * row, Config.GHIDORAH_BANK_MOST, 1, 0, 80, 5, "wyvern_bank_most", ".degrees");
        addSlider(new NumberSlider(left, y + 6 * row, Config.SPEC, Config.GHIDORAH_TRAMPLE_TICKS, 1, 20, 1, "wyvern_trample_ticks", n -> Component.literal(Integer.toString(n))));
        addSlider(new NumberSlider(right, y + 6 * row, Config.SPEC, Config.GHIDORAH_ACCURACY, 50, 100, 5, "wyvern_accuracy",
                percent -> Component.translatable(KEY + ".percent", percent)));
        tenths(left, y + 7 * row, Config.GHIDORAH_BITE_REACH, 1, 30, 45, 1, "wyvern_bite_reach", ".blocks");
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> open(7))
                .bounds(this.width / 2 - 155, this.height - 40, WIDTH, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 5, this.height - 40, WIDTH, 20)
                .build());
    }

    /** Back, on to page {@code next}, and Done. */
    private void bottom(int back, String name, int next) {
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> open(back))
                .bounds(this.width / 2 - 155, this.height - 40, 70, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable(KEY + "." + name + ".open"), button -> open(next))
                .tooltip(Tooltip.create(Component.translatable(KEY + "." + name + ".open.tooltip")))
                .bounds(this.width / 2 - 80, this.height - 40, 160, 20)
                .build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 + 85, this.height - 40, 70, 20)
                .build());
    }

    /** A gameplay setting that isn't a whole number, slid along in {@code of}ths of one (a percentage: hundredths, shown whole). */
    private void tenths(int x, int y, ForgeConfigSpec.DoubleValue setting, int of, int min, int max, int step, String name, String unit) {
        addSlider(new NumberSlider(x, y, Config.SPEC, (int) Math.round(setting.get() * of), n -> setting.set(n / (double) of), min, max, step, name,
                n -> Component.translatable(KEY + unit, unit.equals(".percent") || of == 1 ? Integer.toString(n) : Double.toString(n / (double) of))));
    }

    private void percent(int x, int y, ForgeConfigSpec.DoubleValue setting, int min, int max, String name) {
        addSlider(new NumberSlider(x, y, ClientConfig.SPEC, (int) Math.round(setting.get() * 100.0), n -> setting.set(n / 100.0), min, max, 5, name,
                n -> Component.literal(n + "%")));
    }

    /** An on/off setting, saved as it's clicked. */
    private void plain(int x, int y, ForgeConfigSpec spec, ForgeConfigSpec.BooleanValue setting, String name) {
        addRenderableWidget(CycleButton.onOffBuilder(setting.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + "." + name + ".tooltip")))
                .create(x, y, WIDTH, 20, Component.translatable(KEY + "." + name), (button, value) -> {
                    setting.set(value);
                    spec.save();
                }));
    }

    /** An on/off gameplay setting, saved as it's clicked (any change makes the preset CUSTOM). */
    private void toggle(int x, int y, ForgeConfigSpec.BooleanValue setting, String name) {
        addRenderableWidget(CycleButton.onOffBuilder(setting.get())
                .withTooltip(value -> Tooltip.create(Component.translatable(KEY + "." + name + ".tooltip")))
                .create(x, y, WIDTH, 20, Component.translatable(KEY + "." + name), (button, value) -> {
                    setting.set(value);
                    Config.PRESET.set(Config.Preset.CUSTOM);
                    Config.SPEC.save();
                }));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int top = 34;       // (over the first row of them, wherever that is)
        for (net.minecraft.client.gui.components.events.GuiEventListener child : children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                top = Math.min(top, widget.getY());
            }
        }
        graphics.drawCenteredString(this.font, this.title, this.width / 2, Math.max(2, top - 14), 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void addSlider(NumberSlider slider) {
        slider.setTooltip(Tooltip.create(Component.translatable(KEY + "." + slider.name + ".tooltip")));
        addRenderableWidget(slider);
    }

    /**
     * What becomes of Godzilla Minus One when his health runs out and he's lain there (Lies Downed): he rises as
     * Godzilla Minus Zero in his place (evolvesIntoMinusZero), gets back up as Minus One at full health
     * (evolvesIntoMinusZero off, regenerates on), or dies (both off).
     */
    private enum Downed {
        MINUS_ZERO("minus_zero"), GETS_UP("gets_up"), DIES("dies");

        private final String key;

        Downed(String key) {
            this.key = key;
        }

        Component label() {
            return Component.translatable(KEY + ".minus_one_downed." + this.key);
        }

        static Downed current() {
            return Config.EVOLVES_INTO_MINUS_ZERO.get() ? MINUS_ZERO : Config.GODZILLA_REGENERATES.get() ? GETS_UP : DIES;
        }

        void apply() {
            Config.EVOLVES_INTO_MINUS_ZERO.set(this == MINUS_ZERO);
            if (this != MINUS_ZERO) {
                Config.GODZILLA_REGENERATES.set(this == GETS_UP);
            }
            Config.SPEC.save();
        }
    }

    /** A number of seconds as minutes and seconds (0 is off). */
    private static Component time(int seconds) {
        return seconds == 0 ? CommonComponents.OPTION_OFF
                : seconds % 60 == 0 ? Component.translatable(KEY + ".minutes", seconds / 60)
                : seconds < 60 ? Component.translatable(KEY + ".seconds", seconds)
                : Component.translatable(KEY + ".minutes_seconds", seconds / 60, seconds % 60);
    }

    /**
     * A whole-number setting from {@code min} to {@code max} in steps of {@code step}, saved as it's moved: how long
     * Godzilla takes to recharge his atomic breath, how often he roars, how long he lies defeated, how tall the mushroom cloud grows, how hard
     * the flash whites out the view, and how long the cloud takes to rise, stays full-grown and takes to break up.
     */
    private static final class NumberSlider extends AbstractSliderButton {
        private final ForgeConfigSpec spec;
        private final IntConsumer setting;
        private final int min;
        private final int max;
        private final int step;
        private final String name;
        private final IntFunction<Component> format;

        NumberSlider(int x, int y, ForgeConfigSpec spec, ForgeConfigSpec.IntValue setting, int min, int max, int step, String name,
                     IntFunction<Component> format) {
            this(x, y, spec, setting.get(), setting::set, min, max, step, name, format);
        }

        NumberSlider(int x, int y, ForgeConfigSpec spec, int current, IntConsumer setting, int min, int max, int step, String name,
                     IntFunction<Component> format) {
            super(x, y, WIDTH, 20, Component.empty(), Mth.clamp((current - min) / (double) (max - min), 0.0, 1.0));
            this.spec = spec;
            this.setting = setting;
            this.min = min;
            this.max = max;
            this.step = step;
            this.name = name;
            this.format = format;
            updateMessage();
        }

        private int number() {
            int raw = (int) Math.round(this.min + this.value * (this.max - this.min));
            return Math.round(raw / (float) this.step) * this.step;
        }

        @Override
        protected void updateMessage() {
            if (this.format != null) {
                setMessage(Component.translatable(KEY + "." + this.name, this.format.apply(number())));
            }
        }

        @Override
        protected void applyValue() {
            this.setting.accept(number());
            if (this.spec == Config.SPEC && (this.name.startsWith("encounter") || this.name.startsWith("siren") || this.name.startsWith("meteor"))) {
                Config.PRESET.set(Config.Preset.CUSTOM);
            }
            this.spec.save();
        }
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }
}
