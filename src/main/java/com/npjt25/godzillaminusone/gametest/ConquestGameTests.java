package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.SettlementFinder;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.KingGhidorahConquest;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * King Ghidorah, risen from Ghidorah, making for the nearest village and destroying it (KingGhidorahEntity.seekVillage):
 * its villagers killed and its buildings' hearts broken, then himself again; and his flight there out of where anything's
 * simulated (KingGhidorahConquest): the same one of him, carried on and put back.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class ConquestGameTests {
    private static final String FLOOR = "test_floor";
    /** Played up in the open air over the test, on a platform of stone (its pocket's deep underground). */
    private static final int SKY = 200;

    private static void platform(ServerLevel level, BlockPos base, boolean there) {
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-20, -4, -32), base.offset(20, -1, 80))) {
            level.setBlock(p, (there ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    /** The chunks {@code r} round {@code at}, kept ticking or let go; their middles. */
    private static List<BlockPos> force(ServerLevel level, BlockPos at, int r, boolean on) {
        List<BlockPos> middles = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
                middles.add(at.offset(x * 16, 0, z * 16));
            }
        }
        return middles;
    }

    /** None of him left anywhere: one from a failed test would go on, village after village, through the rest of them. */
    private static void noKings(ServerLevel level) {
        for (KingGhidorahEntity leftover : level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> true)) {
            leftover.discard();
        }
        KingGhidorahConquest.get(level.getServer()).forget();
    }

    private static KingGhidorahEntity king(ServerLevel level, BlockPos base) {
        noKings(level);
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        king.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        king.setYBodyRot(0.0F);
        king.setYHeadRot(0.0F);
        king.setDigs(false);
        level.addFreshEntity(king);
        return king;
    }

    /**
     * A villager and a bell 50 blocks off: risen, he goes for them, his anti-gravity beams first; the villager's dead and
     * the bell's gone, and he's done with it: himself again, or (there's another village somewhere) off to the next. (The
     * world's a new one every time: with a real village on the ground below, he'd rightly go for that first, so he's told.)
     */
    @GameTest(template = FLOOR, batch = "gmo_conquest", timeoutTicks = 3600)
    public static void kingGhidorahDestroysTheNearestVillage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
        List<BlockPos> chunks = force(level, base, 7, true);
        platform(level, base, true);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        Villager[] villager = new Villager[1];
        BlockPos bell = base.offset(4, 0, 54);
        boolean[] targeted = {false};
        MobGriefing.whenOver(helper, () -> noKings(level));
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (!ChunkWaits.notTicking(level, chunks).isEmpty()) {
                    return;
                }
                level.setBlock(bell, Blocks.BELL.defaultBlockState(), 3);
                villager[0] = EntityType.VILLAGER.create(level);
                villager[0].moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 50.5);
                villager[0].setNoAi(true);
                level.addFreshEntity(villager[0]);
                king[0] = king(level, base);
                helper.assertTrue(!king[0].isConquering(), "not one who hasn't risen from Ghidorah");
                SettlementFinder.Found real = SettlementFinder.nearest(level, base, Config.KING_GHIDORAH_VILLAGE_SEARCH.get(), false, null);
                if (real == null) {
                    king[0].seekVillage();
                } else {
                    GodzillaMinusOne.LOGGER.info("conquest test: a real village at {}: he's sent to the villager", real.center());
                    king[0].seekVillage(villager[0].blockPosition());
                }
                helper.assertTrue(king[0].isConquering(), "he should be after a village");
                return;
            }
            targeted[0] |= king[0].getTarget() == villager[0] || king[0].antiGravity() != null;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(king[0] != null, "the ground isn't all ticking yet");
            String state = " (" + king[0].conquestState() + "; " + king[0].flightState() + ", target " + king[0].getTarget() + ")";
            helper.assertTrue(targeted[0], "he should have gone for the villager, or lifted the lot of them" + state);
            helper.assertTrue(!villager[0].isAlive(), "the villager should be dead" + state);
            helper.assertTrue(!level.getBlockState(bell).is(Blocks.BELL), "the bell should be gone" + state);
            helper.assertTrue(!king[0].isConquering() || king[0].razedVillages().size() == 1, "he should be done with it" + state);
            king[0].discard();
            Destruction.stopBlasts(level);
            platform(level, base, false);
            force(level, base, 7, false);
        });
    }

    /**
     * A village far off, nothing simulated between: he takes off for it, is carried on once he's out of what is (gone
     * from the world, in its record: saved with him in it), and is put back, the same one, near it, and lands there.
     */
    @GameTest(template = FLOOR, batch = "gmo_conquest_far", timeoutTicks = 3600)
    public static void kingGhidorahFliesToAVillageFarOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
        BlockPos village = base.offset(0, 0, 480);
        List<BlockPos> chunks = force(level, base, 4, true);
        chunks.addAll(force(level, village, 5, true));
        platform(level, base, true);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        KingGhidorahEntity[] there = new KingGhidorahEntity[1];
        boolean[] carried = {false};
        MobGriefing.whenOver(helper, () -> noKings(level));
        UUID[] id = new UUID[1];
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ChunkWaits.notTicking(level, chunks).isEmpty()) {
                    king[0] = king(level, base);
                    id[0] = king[0].getUUID();
                    king[0].seekVillage(village);
                }
                return;
            }
            KingGhidorahConquest record = KingGhidorahConquest.get(level.getServer());
            if (!carried[0] && record.carried() == 1) {
                carried[0] = true;
                helper.assertTrue(king[0].isRemoved(), "carried, he should be out of the world");
                helper.assertTrue(record.save(new CompoundTag()).getList("Fliers", 10).size() == 1, "and saved with it");
            }
            if (carried[0] && there[0] == null && record.carried() == 0) {
                List<? extends KingGhidorahEntity> all = level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> !e.isRemoved());
                helper.assertTrue(all.size() == 1 && all.get(0).getUUID().equals(id[0]), "the same one put back, once: " + all);
                there[0] = all.get(0);
                there[0].setDigs(false);
                helper.assertTrue(there[0].isFlying(), "put back flying");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(king[0] != null, "the ground isn't all ticking yet");
            helper.assertTrue(carried[0], "he should have been carried on (" + king[0].conquestState() + "; " + king[0].flightState() + ")");
            helper.assertTrue(there[0] != null, "he should have been put back near it");
            Vec3 off = there[0].position().subtract(Vec3.atBottomCenterOf(village));
            helper.assertTrue(!there[0].isFlying() && off.horizontalDistance() < 70.0, "he should have landed there, "
                    + off.horizontalDistance() + " off (" + there[0].conquestState() + "; " + there[0].flightState() + ")");
            there[0].discard();
            Destruction.stopBlasts(level);
            platform(level, base, false);
            force(level, base, 4, false);
            force(level, village, 5, false);
        });
    }
}
