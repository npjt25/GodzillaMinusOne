package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlock;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity;
import com.npjt25.godzillaminusone.encounter.EncounterData;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.Presets;
import com.npjt25.godzillaminusone.encounter.SettlementFinder;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.item.MonsterRadarItem;
import com.npjt25.godzillaminusone.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Natural encounters (encounter.KaijuEncounterManager), as far as they go without a player to come for (the test
 * server has none): an encounter's record (its stages, saved and read back, paused, moved on by hand, written down
 * when it's over), the unseen Godzilla on the radar (an unnamed contact), a settlement's invasion (it heads there, its
 * ground spared while it lasts, the settlement not invaded again till its cooldown's past), the air-raid siren (warned,
 * it sounds, then winds down; switched on and off by hand), the presets (each sets what it's about, leaving the
 * rest), the advanced radar's lights, and /godzilla animation preview (every move it offers starts, on the Godzilla
 * it's his). Every setting a test changes is put back as it was.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class EncounterGameTests {
    private static final String FLOOR = "test_floor";
    private static final String TOWN = "encounter_test_town";

    /** Every setting as it is now (to put them all back after a test changes some). */
    private static final class Settings {
        private final List<ForgeConfigSpec.ConfigValue<Object>> values = new ArrayList<>();
        private final List<Object> was = new ArrayList<>();

        @SuppressWarnings("unchecked")
        Settings() {
            for (Field f : Config.class.getFields()) {
                if (Modifier.isStatic(f.getModifiers()) && ForgeConfigSpec.ConfigValue.class.isAssignableFrom(f.getType())) {
                    try {
                        ForgeConfigSpec.ConfigValue<Object> v = (ForgeConfigSpec.ConfigValue<Object>) f.get(null);
                        this.values.add(v);
                        this.was.add(v.get());
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }

        void restore() {
            for (int i = 0; i < this.values.size(); i++) {
                if (!this.values.get(i).get().equals(this.was.get(i))) {
                    this.values.get(i).set(this.was.get(i));
                }
            }
        }
    }

    /** Runs {@code check}; if it fails, puts the settings back first (and the failure stands). */
    private static void guarded(Settings settings, Runnable cleanUp, Runnable check) {
        try {
            check.run();
        } catch (RuntimeException | Error e) {
            cleanUp.run();
            settings.restore();
            throw e;
        }
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_record", timeoutTicks = 300)
    public static void anEncounterIsSavedMovedOnAndWrittenDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Settings settings = new Settings();
        Config.ENCOUNTER_SPAWN_PROTECTION.set(0);
        Config.CINEMATIC_STAGE_TIME.set(0.1);
        EncounterData data = EncounterData.get(level.getServer());
        ResourceLocation dim = level.dimension().location();
        int before = data.active(dim).size();
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        EncounterData.Active a = KaijuEncounterManager.start(level, EncounterData.Type.INVESTIGATION, null, at, false, true);
        Runnable cleanUp = () -> {
            if (a != null && data.byId(a.id) != null) {
                KaijuEncounterManager.stop(level, a);
            }
        };
        int[] ticks = {0};
        guarded(settings, cleanUp, () -> {
            helper.assertTrue(a != null, "an encounter should start where it's asked to");
            helper.assertTrue(a.stage == EncounterData.Stage.WARNING && a.stageLength > 0, "it should open with its warning, not " + a.stage);
            helper.assertTrue(a.minusZero && a.kaiju == null, "Minus Zero's, as asked, and him not in the world yet");
            helper.assertTrue(data.byId(a.id) == a && data.active(dim).size() == before + 1, "it should be kept, once");
            double from = flat(Vec3.atCenterOf(a.from), Vec3.atCenterOf(a.center));
            helper.assertTrue(from >= Config.ENCOUNTER_MIN_DISTANCE.get() - 2 && from <= Config.ENCOUNTER_MAX_DISTANCE.get() + 2,
                    "he should come from " + Config.ENCOUNTER_MIN_DISTANCE.get() + "-" + Config.ENCOUNTER_MAX_DISTANCE.get()
                            + " blocks off, not " + from);

            // saved and read back (the world saved, or the server restarted, mid-encounter): the same, where it was
            EncounterData copy = EncounterData.load(data.save(new CompoundTag()));
            EncounterData.Active b = copy.byId(a.id);
            helper.assertTrue(b != null, "it should be in what's saved");
            helper.assertTrue(b.type == a.type && b.stage == a.stage && b.stageTicks == a.stageTicks && b.stageLength == a.stageLength
                            && b.center.equals(a.center) && b.from.equals(a.from) && b.seed == a.seed && b.minusZero == a.minusZero
                            && b.natural == a.natural && b.vx == a.vx && b.vz == a.vz,
                    "read back, it should be just as it was");

            // unseen, he's on the radar as something it can't name, where he is
            Vec3 him = a.virtual();
            boolean signal = KaijuEncounterManager.signals(level).stream()
                    .anyMatch(s -> s.name() == null && flat(s.pos(), him) < 1.0);
            helper.assertTrue(signal, "while he's unseen there should be an unnamed signal where he is");
            Vec3 near = him.add(10.0, 0.0, 0.0);
            boolean contact = MonsterRadarItem.contacts(level, near).stream()
                    .anyMatch(c -> c.entity() == null && c.name() == null && flat(c.pos(), near) < 11.0);
            helper.assertTrue(contact, "the radar should pick him up, unidentified");

            // paused, it waits
            a.paused = true;
            ticks[0] = a.totalTicks;
        });
        helper.runAfterDelay(6, () -> guarded(settings, cleanUp, () -> {
            helper.assertTrue(a.totalTicks == ticks[0], "paused, it shouldn't go on (" + ticks[0] + " -> " + a.totalTicks + ")");
            a.paused = false;
        }));
        helper.runAfterDelay(12, () -> guarded(settings, cleanUp, () -> {
            helper.assertTrue(a.totalTicks > ticks[0], "resumed, it should go on");
            // moved on by hand (/godzilla cinematic): on his way, then gone back to the sea before he's shown himself
            KaijuEncounterManager.jump(level, a, EncounterData.Stage.APPROACHING);
            helper.assertTrue(a.stage == EncounterData.Stage.APPROACHING, "it should be on to his approach, not " + a.stage);
            KaijuEncounterManager.jump(level, a, EncounterData.Stage.WITHDRAWAL);
            helper.assertTrue(a.stage == EncounterData.Stage.AFTERMATH, "with him not in sight, withdrawing is its aftermath, not " + a.stage);
        }));
        helper.runAfterDelay(110, () -> guarded(settings, cleanUp, () -> {
            helper.assertTrue(data.byId(a.id) == null, "its aftermath over, it should be over (" + a.stage + ", " + a.stageTicks + " of "
                    + a.stageLength + " ticks, cinematicStageTime " + Config.CINEMATIC_STAGE_TIME.get() + ")");
            helper.assertTrue(data.active(dim).size() == before, "nothing of it should be left under way");
            List<EncounterData.Entry> history = data.history();
            helper.assertTrue(!history.isEmpty(), "it should be written down");
            EncounterData.Entry e = history.get(history.size() - 1);
            helper.assertTrue(e.kaiju().equals("godzilla_minus_zero") && e.type() == EncounterData.Type.INVESTIGATION && !e.natural()
                            && e.outcome().equals("withdrew") && e.ticks() == a.totalTicks,
                    "its record should say what it was: " + e);
            settings.restore();
            helper.succeed();
        }));
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_town", timeoutTicks = 200)
    public static void aTownIsInvadedSparedAndThenLeftAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Settings settings = new Settings();
        Config.ENCOUNTER_SPAWN_PROTECTION.set(0);
        Config.SETTLEMENT_MANUAL.set(true);
        Config.SETTLEMENT_TERRAIN_DAMAGE.set(false);
        Config.SETTLEMENT_COOLDOWN_DAYS.set(5);
        EncounterData data = EncounterData.get(level.getServer());
        Settlements towns = Settlements.get(level.getServer());
        BlockPos town = helper.absolutePos(new BlockPos(4, 1, 4)).offset(0, 0, 600);
        towns.remove(TOWN);
        towns.register(TOWN, level, town, 40);
        EncounterData.Active[] a = {null};
        Runnable cleanUp = () -> {
            if (a[0] != null && data.byId(a[0].id) != null) {
                KaijuEncounterManager.stop(level, a[0]);
            }
            towns.remove(TOWN);
        };
        guarded(settings, cleanUp, () -> {
            // kept with the world
            Settlements copy = Settlements.load(towns.save(new CompoundTag()));
            Settlements.Settlement kept = copy.find(TOWN);
            helper.assertTrue(kept != null && kept.center.equals(town) && kept.radius == 40, "a registered settlement should be saved");
            // its ground: the atomic trench leaves it alone (within its radius only)
            helper.assertTrue(Settlements.within(level, town.offset(25, 0, 0)), "inside the settlement should count as in it");
            helper.assertFalse(Settlements.within(level, town.offset(60, 0, 0)), "60 blocks off shouldn't");

            a[0] = KaijuEncounterManager.start(level, EncounterData.Type.VILLAGE, null, town.offset(30, 0, 0), true, false);
            helper.assertTrue(a[0] != null, "a village encounter should find the registered settlement");
            helper.assertTrue(TOWN.equals(a[0].settlement) && a[0].center.equals(town), "it should be about the settlement, at its middle");
        });
        helper.runAfterDelay(25, () -> guarded(settings, cleanUp, () -> {
            helper.assertTrue(KaijuEncounterManager.spared(level, town.offset(5, 0, 5)),
                    "under a natural invasion (naturalSettlementTerrainDamage off) its ground should be spared");
            helper.assertFalse(KaijuEncounterManager.spared(level, town.offset(200, 0, 0)), "but not ground far outside it");
            KaijuEncounterManager.stop(level, a[0]);
            helper.assertTrue(data.byId(a[0].id) == null, "stopped, it should be over");
            EncounterData.Entry e = data.history().get(data.history().size() - 1);
            helper.assertTrue(TOWN.equals(e.settlement()) && e.outcome().equals("stopped") && e.natural(), "its record: " + e);
            Settlements.Settlement s = towns.find(TOWN);
            helper.assertTrue(s != null && s.lastInvaded == level.getGameTime(), "the settlement should remember when it was invaded");
            SettlementFinder.Found cooled = SettlementFinder.nearest(level, town, 300, true, data);
            helper.assertTrue(cooled == null || !TOWN.equals(cooled.name()), "it shouldn't be invaded again before its cooldown's past");
            SettlementFinder.Found asked = SettlementFinder.nearest(level, town, 300, false, data);
            helper.assertTrue(asked != null && TOWN.equals(asked.name()), "a command can still send him there");
        }));
        helper.runAfterDelay(50, () -> guarded(settings, cleanUp, () -> {
            helper.assertFalse(KaijuEncounterManager.spared(level, town.offset(5, 0, 5)), "the invasion over, nothing should be spared any more");
            towns.remove(TOWN);
            settings.restore();
            helper.succeed();
        }));
    }

    private static boolean sounding(GameTestHelper helper, BlockPos rel) {
        return helper.getBlockState(rel).getValue(AirRaidSirenBlock.ACTIVE);
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_siren", timeoutTicks = 260)
    public static void theSirenSoundsWhenWarnedThenWindsDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Settings settings = new Settings();
        Config.SIREN_DETECTION.set(8);
        Config.SIREN_LINGER.set(5);
        BlockPos rel = new BlockPos(2, 2, 2);
        helper.setBlock(rel, ModBlocks.AIR_RAID_SIREN.get());
        BlockPos abs = helper.absolutePos(rel);
        Runnable cleanUp = () -> helper.setBlock(rel, net.minecraft.world.level.block.Blocks.AIR);
        long[] warned = {0L};
        helper.runAfterDelay(5, () -> guarded(settings, cleanUp, () -> {
            helper.assertFalse(sounding(helper, rel), "with nothing near, it should be quiet");
            AirRaidSirenBlockEntity.alert(level, abs.offset(10, 0, 0), 16);
            helper.assertTrue(sounding(helper, rel), "a warning within its radius should set it going");
            warned[0] = level.getGameTime();
        }));
        helper.runAfterDelay(60, () -> guarded(settings, cleanUp, () ->
                helper.assertTrue(sounding(helper, rel), "it should keep sounding a while (automaticDeactivationSeconds)")));
        helper.runAfterDelay(5 + 5 * 20 + 30, () -> guarded(settings, cleanUp, () -> {
            helper.assertFalse(sounding(helper, rel), "nothing keeping it on, it should have wound down (lingering " + Config.SIREN_LINGER.get() + " s, detecting to "
                    + Config.SIREN_DETECTION.get() + " blocks, warned " + (level.getGameTime() - warned[0]) + " ticks ago, monsters about: "
                    + com.npjt25.godzillaminusone.encounter.KaijuEncounterManager.monsters(level).stream().map(m -> m.getType().toShortString() + " "
                    + Math.round(Math.sqrt(m.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(abs)))) + " off").toList() + ")");
            AirRaidSirenBlockEntity siren = (AirRaidSirenBlockEntity) level.getBlockEntity(abs);
            helper.assertTrue(siren != null, "it should have its block entity");
            helper.assertTrue(siren.toggle(level.getGameTime()) && sounding(helper, rel), "switched on by hand, it should sound");
            helper.assertFalse(siren.toggle(level.getGameTime()) || sounding(helper, rel), "switched off by hand, it should stop at once");
            AirRaidSirenBlockEntity.alert(level, abs.offset(100, 0, 0), 16);
            helper.assertFalse(sounding(helper, rel), "a warning out of its radius shouldn't set it going");
            cleanUp.run();
            settings.restore();
            helper.succeed();
        }));
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_presets", timeoutTicks = 120)
    public static void eachPresetSetsWhatItsAboutAndLeavesTheRest(GameTestHelper helper) {
        Settings settings = new Settings();
        Consumer<Runnable> check = c -> guarded(settings, () -> { }, c);
        // (each saves the config file, which Forge's watcher reads back on its own thread: apply sees that they stay set)
        int gap = 20;
        check.accept(() -> {
            Config.CINEMATIC_MODE.set(false);
            Presets.apply(Config.Preset.HORROR);
            helper.assertTrue(Config.PRESET.get() == Config.Preset.HORROR, "the preset applied should be remembered");
            helper.assertTrue(Config.ENCOUNTER_WARNING_MIN.get() == 40 && Config.ENCOUNTER_WARNING_MAX.get() == 90
                    && Config.RADAR_CERTAINTY.get() == 0.4 && Config.OCEAN_MAX_FALSE_DEPARTURES.get() == 2, "horror: longer warnings, a less sure radar");
            helper.assertFalse(Config.CINEMATIC_MODE.get(), "horror shouldn't touch cinematic mode");
        });
        helper.runAfterDelay(gap, () -> check.accept(() -> {
            Presets.apply(Config.Preset.CINEMATIC);
            helper.assertTrue(Config.CINEMATIC_MODE.get() && Config.CINEMATIC_STAGE_TIME.get() == 1.5 && Config.RADAR_CERTAINTY.get() == 1.0,
                    "cinematic: encounters by hand, longer stages, a sure radar");
            helper.assertTrue(Config.ENCOUNTER_WARNING_MIN.get() == 40, "cinematic should leave horror's warnings as they were");
        }));
        helper.runAfterDelay(2 * gap, () -> check.accept(() -> {
            Presets.apply(Config.Preset.PERFORMANCE);
            helper.assertTrue(Config.ENCOUNTER_CHECK_SECONDS.get() == 300 && !Config.TRENCH_DEBRIS.get(), "performance: fewer checks, no debris");
            helper.assertTrue(Config.CINEMATIC_MODE.get(), "performance should leave cinematic mode as it was");
        }));
        helper.runAfterDelay(3 * gap, () -> check.accept(() -> {
            Presets.apply(Config.Preset.SURVIVAL);
            helper.assertTrue(!Config.CINEMATIC_MODE.get() && Config.ENCOUNTER_WARNING_MIN.get() == 20 && Config.RADAR_CERTAINTY.get() == 0.8,
                    "survival: the defaults again");
        }));
        helper.runAfterDelay(4 * gap, () -> {
            settings.restore();
            Config.SPEC.save();
            helper.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_radar", timeoutTicks = 20)
    public static void theAdvancedRadarsLights(GameTestHelper helper) {
        Settings settings = new Settings();
        guarded(settings, () -> { }, () -> {
            Config.RADAR_ADVANCED_RED_DISTANCE.set(100);
            Config.RADAR_ORANGE_DISTANCE.set(200);
            Config.RADAR_YELLOW_DISTANCE.set(400);
            helper.assertTrue(MonsterRadarItem.advancedLightFor(50.0, true, false, true) == MonsterRadarItem.WHITE, "interference: white");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(-1.0, false, false, false) == MonsterRadarItem.GREEN, "nothing: green");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(50.0, false, false, false) == MonsterRadarItem.PURPLE,
                    "something it can't name, however near: purple");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(100.0, true, false, false) == MonsterRadarItem.RED, "within 100: red");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(150.0, true, false, false) == MonsterRadarItem.ORANGE, "within 200: orange");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(300.0, true, true, false) == MonsterRadarItem.ORANGE, "closing in within 400: orange");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(300.0, true, false, false) == MonsterRadarItem.YELLOW, "within 400: yellow");
            helper.assertTrue(MonsterRadarItem.advancedLightFor(500.0, true, true, false) == MonsterRadarItem.GREEN, "further: green");
        });
        settings.restore();
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_encounter_preview", timeoutTicks = 40)
    public static void everyPreviewIsAMoveHeHas(GameTestHelper helper) {
        GodzillaEntity one = helper.spawn(ModEntities.GODZILLA.get(), 4, 1, 4);
        GodzillaEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, 1, 12);
        one.skipIntro();
        zero.skipIntro();
        helper.runAfterDelay(2, () -> {
            try {
                for (String move : GodzillaEntity.PREVIEWS) {
                    String why = one.preview(move);
                    boolean roar = move.startsWith("roar_");
                    helper.assertTrue(roar ? "minus_zero_only".equals(why) : why == null,
                            "Minus One's preview of " + move + ": " + (why == null ? "started" : why));
                    helper.assertTrue(zero.preview(move) == null, "Minus Zero's preview of " + move + " should start");
                }
                helper.assertTrue(one.preview("no_such_move") != null, "a move he hasn't got shouldn't start");
            } finally {
                one.stopActions();
                zero.stopActions();
                one.discard();
                zero.discard();
            }
            helper.succeed();
        });
    }

    /**
     * The advancements: each one there is to be given is there, under the mod's own; and what a player sees and lives
     * through counts for what it is: Godzilla before them, not behind them, down; a minute of his fury, and out of it.
     */
    @GameTest(template = FLOOR, batch = "gmo_milestones", timeoutTicks = 100)
    public static void whatAPlayerLivesThroughIsMarked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var advancements = level.getServer().getAdvancements();
        for (String name : com.npjt25.godzillaminusone.encounter.Milestones.GIVEN) {
            var one = advancements.getAdvancement(new ResourceLocation(GodzillaMinusOne.MODID, name));
            helper.assertTrue(one != null && one.getCriteria().containsKey("reached"), "no advancement " + name);
        }
        long all = advancements.getAllAdvancements().stream().filter(a -> a.getId().getNamespace().equals(GodzillaMinusOne.MODID)
                && a.getDisplay() != null).count();
        helper.assertTrue(all == 16, all + " advancements, not 16");
        // (over the highest mountain: one between them would hide him)
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 0, 4)).atY(260));
        var player = helper.makeMockPlayer();
        player.moveTo(at.x, at.y + 20.0, at.z - 60.0, 0.0F, 0.0F);
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
        godzilla.setNoAi(true);
        godzilla.setNoGravity(true);
        godzilla.skipIntro();
        godzilla.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(godzilla);
        helper.runAfterDelay(2, () -> {
            var seen = com.npjt25.godzillaminusone.encounter.Milestones.reached(level, player);
            helper.assertTrue(seen.contains("godzilla") && !seen.contains("minus_zero") && !seen.contains("minus_one_down"), "Godzilla before them: " + seen);
            // (they look where their head's turned; one who's never ticked doesn't turn it with them)
            player.setYHeadRot(180.0F);
            helper.assertFalse(com.npjt25.godzillaminusone.encounter.Milestones.reached(level, player).contains("godzilla"), "and not with their back to him");
            godzilla.setTarget(player);
            for (int second = 0; second < 60; second++) {
                helper.assertFalse(com.npjt25.godzillaminusone.encounter.Milestones.reached(level, player).contains("survivor"), "not over yet");
            }
            godzilla.discard();
            helper.assertTrue(com.npjt25.godzillaminusone.encounter.Milestones.reached(level, player).contains("survivor"), "a minute of him, and out of it");
            helper.assertFalse(com.npjt25.godzillaminusone.encounter.Milestones.reached(level, player).contains("survivor"), "once");
            helper.succeed();
        });
    }
}
