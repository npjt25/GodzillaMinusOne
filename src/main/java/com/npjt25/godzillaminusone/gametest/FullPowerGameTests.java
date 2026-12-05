package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Godzilla Minus Zero's Full Power Atomic Breath (one beam half as wide again, a blast 2.5 times his own, every fin;
 * then his burns and scars, and 3 minutes before another), and who King Ghidorah's roar shakes (those on the ground).
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class FullPowerGameTests {
    private static final String FLOOR = "test_floor";

    private static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    private static GodzillaEntity still(GameTestHelper helper, EntityType<? extends GodzillaEntity> type) {
        ServerLevel level = helper.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floorY(helper) + 1, 4)));
        level.setChunkForced(BlockPos.containing(at).getX() >> 4, BlockPos.containing(at).getZ() >> 4, true);
        GodzillaEntity g = type.create(level);
        g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(g);
        g.skipIntro();
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        return g;
    }

    /**
     * Minus Zero's Full Power breath: ready at first; one beam (no second), 1.5 times as wide as his ordinary first
     * beam, its blast 2.5 times his ordinary one; at its end his burns (all there for 6 s, then healing) and 3 minutes
     * before another, his ordinary breath meanwhile. Minus One has none.
     */
    @GameTest(template = FLOOR, batch = "gmo_full_power", timeoutTicks = 80)
    public static void minusZerosFullPowerBreath(GameTestHelper helper) {
        GodzillaEntity one = still(helper, ModEntities.GODZILLA.get());
        helper.assertTrue(!one.hasFullPower() && !one.fullPowerReady(), "Minus One has no Full Power breath");
        one.startFullPower();
        helper.assertTrue(!one.isFullPower(), "Minus One's breath is never Full Power");
        one.discard();

        GodzillaEntity zero = still(helper, ModEntities.GODZILLA_MINUS_ZERO.get());
        helper.assertTrue(zero.hasFullPower() && zero.fullPowerReady(), "Minus Zero's Full Power breath should be ready at first");
        double ordinaryWidth = zero.beamRadius(GodzillaEntity.BEAM_START_TICK);
        double ordinaryBlast = zero.chargeBlastScale();
        zero.startFullPower();
        helper.assertTrue(zero.isFullPower() && zero.isCharging(), "he should be charging his Full Power breath");
        helper.assertTrue(!zero.doubleBeam() && zero.beamEndTick() == GodzillaEntity.BEAM_END_TICK
                        && zero.blastsAt(GodzillaEntity.CHARGE_BLAST_TICK) && !zero.blastsAt(GodzillaEntity.SECOND_BLAST_TICK),
                "one beam and one blast, no second");
        double width = zero.beamRadius(GodzillaEntity.BEAM_START_TICK);
        helper.assertTrue(Math.abs(width - ordinaryWidth * 1.5) < 1.0e-6, "his beam should be 1.5 times as wide: " + width + " vs " + ordinaryWidth);
        helper.assertTrue(Math.abs(zero.chargeBlastScale() - ordinaryBlast * 2.5) < 1.0e-6,
                "his blast should be 2.5 times his ordinary one: " + zero.chargeBlastScale() + " vs " + ordinaryBlast);
        // (straight to the end of his beam: no beam, no blast in the test's pocket)
        zero.setChargeTicks(GodzillaEntity.BEAM_END_TICK - 1);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(zero.getChargeTicks() >= GodzillaEntity.BEAM_END_TICK, "his charge should have run on: " + zero.getChargeTicks());
            int wait = zero.getFullPowerCooldown();
            helper.assertTrue(wait > GodzillaEntity.FULL_POWER_COOLDOWN - 10 && wait <= GodzillaEntity.FULL_POWER_COOLDOWN,
                    "3 minutes before another: " + wait);
            helper.assertTrue(!zero.fullPowerReady(), "not ready again so soon");
            int burns = zero.getFullBurnTicks();
            helper.assertTrue(burns > GodzillaEntity.FULL_BURN_HOLD + GodzillaEntity.FULL_BURN_HEAL - 10, "his burns should be fresh: " + burns);
            helper.assertTrue(zero.getFullBurns(0.0F) == 1.0F, "all of them there for the first 6 s");
            zero.startCharging();
            helper.assertTrue(!zero.isFullPower() && zero.doubleBeam(), "meanwhile his breath is his ordinary one, two lasers");
            zero.setFullPowerCooldown(0);
            helper.assertTrue(zero.fullPowerReady(), "and 3 minutes on, it's his again");
            zero.discard();
            helper.succeed();
        });
    }

    /** King Ghidorah's roar shakes those on the ground: not a player flying (or gliding, or otherwise up in the air). */
    @GameTest(template = FLOOR, batch = "gmo_roar_shake", timeoutTicks = 20)
    public static void kingGhidorahsRoarShakesOnlyThoseOnTheGround(GameTestHelper helper) {
        // (a player not in the world: one in it would stay in the server's player list for the tests after)
        Player player = helper.makeMockPlayer();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floorY(helper) + 1, 4)));
        player.moveTo(at.x, at.y, at.z);
        player.setOnGround(true);
        player.getAbilities().flying = false;
        helper.assertTrue(ModNetwork.onTheGround(player), "standing on the floor, he's on the ground");
        player.getAbilities().flying = true;
        helper.assertFalse(ModNetwork.onTheGround(player), "flying, he isn't");
        player.getAbilities().flying = false;
        player.moveTo(at.x, at.y + 12.0, at.z);
        player.setOnGround(false);
        helper.assertFalse(ModNetwork.onTheGround(player), "12 blocks up in the air, he isn't");
        helper.succeed();
    }
}
