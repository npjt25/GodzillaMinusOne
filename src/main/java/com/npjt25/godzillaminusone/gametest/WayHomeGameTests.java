package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.EncounterData;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** The Godzillas going back to the sea (WayHome): what sends them, that they go under and are gone, and who comes back. */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class WayHomeGameTests {
    private static final String TOWN = "gmo_way_home";

    private static <T extends GodzillaEntity> T put(ServerLevel level, EntityType<T> type, Vec3 at) {
        T g = type.create(level);
        g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        g.skipIntro();
        level.addFreshEntity(g);
        return g;
    }

    @GameTest(template = "test_floor", batch = "gmo_way_home_breath", timeoutTicks = 100)
    public static void aBreathNearACitySendsMinusOneHome(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        Settlements towns = Settlements.get(level.getServer());
        towns.register(TOWN, level, at.offset(60, 0, 0), 30);
        GodzillaEntity one = put(level, ModEntities.GODZILLA.get(), Vec3.atBottomCenterOf(at));
        GodzillaMinusZeroEntity zero = put(level, ModEntities.GODZILLA_MINUS_ZERO.get(), Vec3.atBottomCenterOf(at));
        MobGriefing.whenOver(helper, () -> {
            towns.remove(TOWN);
            one.discard();
            zero.discard();
        });
        boolean[] sent = {false};
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(one.wayHome().owed(), "he's off before he's breathed");
            for (GodzillaEntity g : new GodzillaEntity[] {one, zero}) {
                g.startCharging();
                g.setChargeTicks(10000);        // (the end of it, whatever its length)
            }
        });
        helper.onEachTick(() -> {
            sent[0] |= one.wayHome().owed();
            helper.assertFalse(zero.wayHome().owed(), "it's only Minus One a breath near a city sends home");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(sent[0], "his breath near a city over, he isn't off back to the sea");
            helper.succeed();
        });
    }

    @GameTest(template = "test_floor", batch = "gmo_way_home_one", timeoutTicks = 500)
    public static void minusOneGoesUnderAndComesBackWithTheSameHealth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EncounterData data = EncounterData.get(level.getServer());
        BlockPos base = ShinseiMaruGameTests.base(helper);
        Runnable drain = ShinseiMaruGameTests.water(helper, -34, -34, 34, 34, 32);
        GodzillaEntity g = put(level, ModEntities.GODZILLA.get(), Vec3.atBottomCenterOf(base).add(0.0, 32.0 - GodzillaEntity.SWIM_SINK, 0.0));
        UUID id = g.getUUID();
        EncounterData.Active a = new EncounterData.Active();
        a.id = UUID.randomUUID();
        MobGriefing.whenOver(helper, () -> {
            data.end(a.id);
            data.away().removeIf(w -> w.him().getUUID("UUID").equals(id));
            for (Entity e : new Entity[] {g, level.getEntity(id)}) {
                if (e != null) {
                    e.discard();
                }
            }
            drain.run();
        });
        float health = g.getMaxHealth() * 0.4F;
        g.setHealth(health);
        g.wayHome().owe();
        boolean[] back = {false};
        helper.onEachTick(() -> {
            if (back[0] || !g.isRemoved()) {
                return;
            }
            back[0] = true;
            EncounterData.Away away = EncounterData.load(data.save(new CompoundTag())).away().stream()
                    .filter(w -> w.him().getUUID("UUID").equals(id)).findFirst().orElse(null);
            helper.assertTrue(away != null, "gone, he isn't kept for another time (saved and loaded again)");
            helper.assertTrue(away.due() > level.getGameTime(), "he's to come back at once");
            // another day: a natural encounter with him, brought on over the same water
            a.type = EncounterData.Type.INVESTIGATION;
            a.dimension = level.dimension().location();
            a.natural = true;
            a.paused = true;
            a.center = base.offset(-70, 0, 0);
            a.vx = a.center.getX() + 1.5;
            a.vz = a.center.getZ() + 0.5;
            data.begin(a);
            KaijuEncounterManager.jump(level, a, EncounterData.Stage.INVESTIGATION);
            helper.assertTrue(id.equals(a.kaiju), "it's another Godzilla who came");
            helper.assertTrue(data.away().stream().noneMatch(w -> w.him().getUUID("UUID").equals(id)), "he's here, and still away");
            helper.runAfterDelay(5, () -> {
                GodzillaEntity again = (GodzillaEntity) level.getEntity(id);
                helper.assertTrue(again != null && Math.abs(again.getHealth() - health) < 1.0F,
                        "he's to come back with the " + health + " health he went with, not " + (again == null ? "at all" : again.getHealth()));
                helper.assertFalse(again.wayHome().owed(), "he's off again at once");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "test_floor", batch = "gmo_way_home_zero", timeoutTicks = 500)
    public static void theFightWithKingGhidorahOverMinusZeroGoesUnderForGood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EncounterData data = EncounterData.get(level.getServer());
        BlockPos base = ShinseiMaruGameTests.base(helper);
        Runnable drain = ShinseiMaruGameTests.water(helper, -46, -46, 46, 46, 32);
        GodzillaMinusZeroEntity zero = put(level, ModEntities.GODZILLA_MINUS_ZERO.get(), Vec3.atBottomCenterOf(base).add(0.0, 32.0 - GodzillaEntity.SWIM_SINK * 1.5, 0.0));
        GGhidorahEntity king = ModEntities.G_GHIDORAH.get().create(level);
        king.setNoAi(true);
        king.moveTo(base.getX() + 40.0, base.getY() + 40.0, base.getZ());
        MobGriefing.whenOver(helper, () -> {
            zero.discard();
            king.discard();
            drain.run();
        });
        int kept = data.away().size();
        king.startAtomicDeath(null, ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, zero));
        helper.assertTrue(zero.wayHome().owed(), "King Ghidorah dying of his breath, he's done here");
        helper.succeedWhen(() -> {
            helper.assertTrue(zero.isRemoved(), "he isn't gone under the water");
            helper.assertTrue(data.away().size() == kept, "Minus Zero's gone for good");
        });
    }
}
