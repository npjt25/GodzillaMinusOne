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
 * Godzilla Minus Zero's Full Power Atomic Breath (one beam half as wide again, a blast 1.25 times his own and no more
 * than 10 blocks deep, every fin; then his burns and scars, and 3 minutes before another), King Ghidorah up in the air
 * for his opening one, and who King Ghidorah's roar shakes (those on the ground).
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
     * beam, its blast 1.25 times his ordinary one, 10 blocks deep at most; at its end his burns (all there for 6 s, then healing) and 3 minutes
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
        helper.assertTrue(zero.chargeBlastDepth() == -1, "his ordinary blast's crater is as deep as it is: " + zero.chargeBlastDepth());
        zero.startFullPower();
        helper.assertTrue(zero.isFullPower() && zero.isCharging(), "he should be charging his Full Power breath");
        helper.assertTrue(!zero.doubleBeam() && zero.beamEndTick() == GodzillaEntity.BEAM_END_TICK
                        && zero.blastsAt(GodzillaEntity.CHARGE_BLAST_TICK) && !zero.blastsAt(GodzillaEntity.SECOND_BLAST_TICK),
                "one beam and one blast, no second");
        double width = zero.beamRadius(GodzillaEntity.BEAM_START_TICK);
        helper.assertTrue(Math.abs(width - ordinaryWidth * 1.5) < 1.0e-6, "his beam should be 1.5 times as wide: " + width + " vs " + ordinaryWidth);
        helper.assertTrue(Math.abs(zero.chargeBlastScale() - ordinaryBlast * 1.25) < 1.0e-6,
                "his blast should be 1.25 times his ordinary one: " + zero.chargeBlastScale() + " vs " + ordinaryBlast);
        helper.assertTrue(zero.chargeBlastDepth() == 10, "his Full Power blast reaches 10 blocks down: " + zero.chargeBlastDepth());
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

    /** Keeps the chunks round {@code at} loaded (radius {@code r} chunks); returns what to run to let them go. */
    private static Runnable force(ServerLevel level, BlockPos at, int r) {
        java.util.List<long[]> forced = new java.util.ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (level.setChunkForced((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz, true)) {
                    forced.add(new long[] {(at.getX() >> 4) + dx, (at.getZ() >> 4) + dz});
                }
            }
        }
        return () -> forced.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
    }

    /**
     * A blast with its depth held (as his Full Power one's is, to 10 blocks): its crater's floor no deeper than that,
     * however wide it is, and the land round it levelled no lower than that. (Here a crater 12 across held to 2 deep,
     * on a slab of stone up at Y 200, clear of the ground.)
     */
    @GameTest(template = FLOOR, batch = "gmo_full_power_depth", timeoutTicks = 100)
    public static void aHeldBlastDigsNoDeeperThanItsDepth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
        BlockPos center = new BlockPos(base.getX(), 200, base.getZ());
        Runnable release = force(level, center, 1);
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                for (int y = 1; y <= 8; y++) {
                    level.setBlock(center.offset(x, -y, z), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        com.npjt25.godzillaminusone.entity.Destruction.atomicBlast(level, null, Vec3.atBottomCenterOf(center), 12, 0, 0, 2);
        helper.assertTrue(GodzillaEntity.flattenTo(new Vec3(0.0, 150.0, 0.0), GodzillaEntity.FULL_POWER_DEPTH) == 140,
                "his Full Power blast on high ground levels it no lower than 10 blocks below where it went off");
        helper.assertTrue(GodzillaEntity.flattenTo(new Vec3(0.0, 150.0, 0.0), -1)
                        == com.npjt25.godzillaminusone.Config.ATOMIC_FLATTEN_LEVEL.get(), "his ordinary blast: as the config says");
        helper.runAfterDelay(20, () -> {
            try {
                for (int out : new int[] {0, 5, 8}) {
                    BlockPos column = center.offset(out, 0, 0);
                    // (blasted out: air, or one of the fires the blast leaves burning on its floor now and then)
                    net.minecraft.world.level.block.state.BlockState above = level.getBlockState(column.below(1));
                    helper.assertTrue(above.isAir() || above.is(net.minecraft.tags.BlockTags.FIRE),
                            "the crater should be blasted out " + out + " blocks from the middle: " + above);
                    helper.assertTrue(!level.getBlockState(column.below(2)).isAir(),
                            "its floor 2 blocks down, " + out + " blocks out: " + level.getBlockState(column.below(2)));
                    helper.assertTrue(level.getBlockState(column.below(3)).is(Blocks.STONE),
                            "and nothing deeper (its bowl would go 5 down in the middle): " + level.getBlockState(column.below(3)));
                }
                helper.succeed();
            } finally {
                for (int x = -14; x <= 14; x++) {
                    for (int z = -14; z <= 14; z++) {
                        for (int y = -8; y <= 24; y++) {
                            level.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                release.run();
            }
        });
    }

    /**
     * Minus Zero's opening breath at King Ghidorah: as he breathes in for it, King Ghidorah takes off and climbs to
     * HOVER_ALTITUDE, and there he hangs, in place, as the beam fires; once the breath is over (and AFTER_BREATH_WAIT
     * on) he comes down again. (Up at Y 200, on slabs of stone, clear of the ground; the breath called off before its
     * blast.)
     */
    @GameTest(template = FLOOR, batch = "gmo_full_power_hover", timeoutTicks = 500)
    public static void kingGhidorahTakesToTheAirForMinusZerosOpeningBreath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
        BlockPos kingAt = new BlockPos(base.getX(), 200, base.getZ());
        BlockPos zeroAt = kingAt.offset(0, 0, 90);
        Runnable release = force(level, kingAt.offset(0, 0, 45), 5);
        for (BlockPos slab : new BlockPos[] {kingAt, zeroAt}) {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    level.setBlock(slab.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
        com.npjt25.godzillaminusone.entity.KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        king.moveTo(kingAt.getX() + 0.5, kingAt.getY(), kingAt.getZ() + 0.5, 0.0F, 0.0F);
        king.setDigs(false);
        king.setWalkFloorY(Integer.MIN_VALUE);
        level.addFreshEntity(king);
        GodzillaEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        zero.moveTo(zeroAt.getX() + 0.5, zeroAt.getY(), zeroAt.getZ() + 0.5, 180.0F, 0.0F);
        level.addFreshEntity(zero);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        java.util.List<BlockPos> spots = java.util.List.of(kingAt, zeroAt, kingAt.offset(0, 0, 45));
        Runnable done = () -> {
            zero.cancelBreath();
            zero.discard();
            king.discard();
            for (BlockPos slab : new BlockPos[] {kingAt, zeroAt}) {
                for (int x = -12; x <= 12; x++) {
                    for (int z = -12; z <= 12; z++) {
                        level.setBlock(slab.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            release.run();
        };
        long[] started = {-1};
        Vec3[] hung = {null};
        int[] landedAt = {-1};
        helper.onEachTick(() -> {
            try {
                if (started[0] < 0) {
                    if (!ChunkWaits.notTicking(level, spots).isEmpty()) {
                        return;
                    }
                    zero.setTarget(king);
                    king.setTarget(zero);
                    zero.startFullPower();
                    helper.assertTrue(zero.openingBreathAt(king), "his first breath at King Ghidorah is his opening one");
                    zero.setChargeTicks(GodzillaEntity.INHALE_START_TICK - 10);
                    started[0] = helper.getTick();
                    return;
                }
                int c = zero.getChargeTicks();
                double up = king.getY() - kingAt.getY();
                if (zero.isCharging() && c < GodzillaEntity.INHALE_START_TICK) {
                    helper.assertTrue(!king.isFlying(), "before Minus Zero breathes in, King Ghidorah waits on the ground: " + c);
                } else if (zero.isCharging() && c == GodzillaEntity.BEAM_START_TICK - 20) {
                    helper.assertTrue(king.isFlying() && king.isHovering(), "as he breathes in, King Ghidorah is up in the air");
                    helper.assertTrue(up > com.npjt25.godzillaminusone.entity.KingGhidorahEntity.HOVER_ALTITUDE - 1.5,
                            "high up by now (" + up + " blocks)");
                    hung[0] = king.position();
                } else if (zero.isCharging() && c > GodzillaEntity.BEAM_START_TICK - 20 && c <= GodzillaEntity.BEAM_START_TICK + 20) {
                    double moved = king.position().distanceTo(hung[0]);
                    helper.assertTrue(king.isFlying() && moved < 1.0,
                            "he hangs where he is as Minus Zero fires: moved " + moved + " at " + c);
                    if (c == GodzillaEntity.BEAM_START_TICK + 20) {
                        zero.cancelBreath();       // (before its blast goes off up here)
                    }
                } else if (!zero.isCharging()) {
                    if (landedAt[0] < 0 && !king.isFlying()) {
                        landedAt[0] = (int) (helper.getTick() - started[0]);
                        helper.assertTrue(Math.abs(up) < 2.0, "he comes down again where he was: " + up);
                        helper.assertTrue(king.breathHold() == 0, "once the breath is over and 3 s on: " + king.breathHold());
                        done.run();
                        helper.succeed();
                    }
                }
            } catch (RuntimeException e) {
                done.run();
                throw e;
            }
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
