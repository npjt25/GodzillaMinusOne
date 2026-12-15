package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.BreathTrench;
import com.npjt25.godzillaminusone.entity.Destruction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * His atomic breath's trench (entity.BreathTrench), up in the open air over slabs of stone laid for it: the beam run
 * along the ground leaves a continuous, ragged, scorched trench just as wide as the beam, and nothing beyond it; it
 * leaves bedrock, a chest and the water of a pool; a beam passing high over a valley leaves the valley's floor, one fired
 * up into the sky leaves the ground under it, and one coming down at a slant only scars the ground where it comes down
 * to it.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class BreathTrenchGameTests {
    private static final String FLOOR = "test_floor";
    /** How high up (the slabs' tops are at {@code Y + 4}; the ground above them, the heightmap, at {@code Y + 5}). */
    private static final int Y = 198;

    /** A slab of stone {@code Y} to {@code Y + 4}, x from {@code x0} to {@code x1}, z from {@code z0} to {@code z1}. */
    private static void slab(ServerLevel level, BlockPos o, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = Y; y <= Y + 4; y++) {
                    level.setBlock(o.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }
    }

    /** Clears everything the test put up (and what the trench left of it), so the next test there finds open air. */
    private static void clear(ServerLevel level, BlockPos o) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -24; x <= 75; x++) {
            for (int z = -40; z <= 40; z++) {
                for (int y = Y - 28; y <= Y + 8; y++) {
                    if (!level.getBlockState(pos.set(o.getX() + x, y, o.getZ() + z)).isAir()) {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static boolean scorched(BlockState s) {
        return s.is(Blocks.BLACKSTONE) || s.is(Blocks.BASALT) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.TUFF)
                || s.is(Blocks.DEEPSLATE) || s.is(Blocks.COBBLED_DEEPSLATE);
    }

    /** The chunks under {@code o} out to {@code reach} blocks kept loaded; returns how to let them go. */
    private static Runnable load(ServerLevel level, BlockPos o, int reach) {
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - reach) >> 4; cx <= (o.getX() + reach) >> 4; cx++) {
            for (int cz = (o.getZ() - reach) >> 4; cz <= (o.getZ() + reach) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
            }
        }
        return () -> forced.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
    }

    /** Whoever breathes the beam: a stand well off to one side (out of its way). */
    private static ArmorStand breaker(ServerLevel level, BlockPos o) {
        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        stand.moveTo(o.getX() - 40.5, Y + 5, o.getZ() - 60.5);
        stand.setNoGravity(true);
        level.addFreshEntity(stand);
        return stand;
    }

    /**
     * A beam (as wide as Minus One's) run along a slab of stone a block and a half over it: all the way along, a trench
     * is dug out of it, scorched at its floor, its width wandering along it and nothing dug more than 7 blocks to either
     * side; bedrock in its way, a chest on it and a pool of water on it are left as they were.
     */
    @GameTest(template = FLOOR, batch = "gmo_trench_along", timeoutTicks = 100)
    public static void aBeamAlongTheGroundLeavesAScorchedTrench(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(4, 0, 4)).atY(0);
        Runnable release = load(level, o, 90);
        slab(level, o, 0, 60, -12, 12);
        for (int x = 40; x <= 45; x++) {
            level.setBlock(o.offset(x, Y + 3, 0), Blocks.BEDROCK.defaultBlockState(), 2);
        }
        level.setBlock(o.offset(30, Y + 5, 0), Blocks.CHEST.defaultBlockState(), 2);
        for (int x = 5; x <= 8; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(o.offset(x, Y + 4, z), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        ArmorStand stand = breaker(level, o);
        try {
            checkAlong(helper, level, o, stand);
        } finally {
            stand.discard();
            Destruction.stopBlasts(level);
            clear(level, o);
            release.run();
        }
        helper.succeed();
    }

    private static void checkAlong(GameTestHelper helper, ServerLevel level, BlockPos o, ArmorStand stand) {
        Vec3 start = new Vec3(o.getX() - 20.0, Y + 6.5, o.getZ() + 0.5);
        Vec3 end = new Vec3(o.getX() + 62.0, Y + 6.5, o.getZ() + 0.5);
        BreathTrench.carve(level, stand, start, end, 4.0, true);
        BreathTrench.finish(level);

        int dug = 0;
        int scorchedFloors = 0;
        int run = 0;
        int longestUndug = 0;
        int narrowest = Integer.MAX_VALUE;
        int widest = 0;
        for (int x = 2; x <= 58; x++) {
            if (x >= 5 && x <= 8 || x >= 40 && x <= 45 || x == 30) {
                continue;     // (the pool, the bedrock, the chest)
            }
            if (level.getBlockState(o.offset(x, Y + 4, 0)).isAir()) {
                dug++;
                run = 0;
                int y = Y + 4;
                while (y > Y && level.getBlockState(o.offset(x, y, 0)).isAir()) {
                    y--;
                }
                if (scorched(level.getBlockState(o.offset(x, y, 0)))) {
                    scorchedFloors++;
                }
            } else {
                longestUndug = Math.max(longestUndug, ++run);
            }
            int width = 0;
            for (int z = -12; z <= 12; z++) {
                if (level.getBlockState(o.offset(x, Y + 4, z)).isAir()) {
                    width++;
                }
            }
            narrowest = Math.min(narrowest, width);
            widest = Math.max(widest, width);
            for (int z : new int[] {-12, -11, -10, -9, -8, 8, 9, 10, 11, 12}) {
                helper.assertTrue(level.getBlockState(o.offset(x, Y + 4, z)).is(Blocks.STONE),
                        "nothing should be dug " + Math.abs(z) + " blocks to the side of the beam (x " + x + ")");
            }
        }
        helper.assertTrue(dug >= 44, "the ground all along under the beam should be dug out: " + dug + " of 46 columns");
        helper.assertTrue(longestUndug <= 1, "the trench should run on unbroken, not " + longestUndug + " blocks undug in a row");
        helper.assertTrue(scorchedFloors >= dug / 2, "its floor should be scorched black: " + scorchedFloors + " of " + dug);
        helper.assertTrue(widest - narrowest >= 2, "its width should wander, not stay " + narrowest + " to " + widest + " wide");
        for (int x = 40; x <= 45; x++) {
            helper.assertTrue(level.getBlockState(o.offset(x, Y + 3, 0)).is(Blocks.BEDROCK), "bedrock should be left");
        }
        helper.assertTrue(level.getBlockState(o.offset(30, Y + 5, 0)).is(Blocks.CHEST), "the chest should be left");
        for (int x = 5; x <= 8; x++) {
            helper.assertTrue(level.getBlockState(o.offset(x, Y + 4, 0)).is(Blocks.WATER)
                    && level.getBlockState(o.offset(x, Y + 3, 0)).is(Blocks.STONE), "the pool and its bed should be left");
        }
    }

    /**
     * Beams that don't come down to the ground leave it as it is: one passing over a valley 30 blocks deep (the ground
     * either side of it is dug, its floor isn't), one fired up into the sky over a slab, and one coming down at a slant
     * onto a slab (only where it comes down to it, at its far end).
     */
    @GameTest(template = FLOOR, batch = "gmo_trench_air", timeoutTicks = 100)
    public static void onlyTheGroundTheBeamComesDownToIsScarred(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(4, 0, 4)).atY(0);
        Runnable release = load(level, o, 120);
        // the valley: ground at x 0-20 and 40-60, its floor 30 below between
        slab(level, o, 0, 20, -4, 4);
        slab(level, o, 40, 60, -4, 4);
        for (int x = 21; x <= 39; x++) {
            for (int z = -4; z <= 4; z++) {
                level.setBlock(o.offset(x, Y - 26, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        // the sky shot's slab, and the slanting one's
        slab(level, o, 0, 60, 26, 34);
        slab(level, o, 0, 60, -34, -26);
        List<ArmorStand> stands = new ArrayList<>();
        try {
            checkAir(helper, level, o, stands);
        } finally {
            stands.forEach(ArmorStand::discard);
            Destruction.stopBlasts(level);
            clear(level, o);
            release.run();
        }
        helper.succeed();
    }

    private static void checkAir(GameTestHelper helper, ServerLevel level, BlockPos o, List<ArmorStand> stands) {
        ArmorStand stand = breaker(level, o);
        stands.add(stand);
        BreathTrench.carve(level, stand, new Vec3(o.getX() - 10.0, Y + 6.5, o.getZ() + 0.5),
                new Vec3(o.getX() + 70.0, Y + 6.5, o.getZ() + 0.5), 4.0, true);
        BreathTrench.finish(level);
        BreathTrench.stop(level);
        // (a new beam each: another stand)
        ArmorStand up = breaker(level, o);
        stands.add(up);
        BreathTrench.carve(level, up, new Vec3(o.getX(), Y + 17.0, o.getZ() + 30.5),
                new Vec3(o.getX() + 60.0, Y + 77.0, o.getZ() + 30.5), 4.0, true);
        BreathTrench.finish(level);
        BreathTrench.stop(level);
        ArmorStand slant = breaker(level, o);
        stands.add(slant);
        // from 40 blocks up at x 0 down to the slab's top at x 60: within reach of it (7 blocks) from about x 49 on
        BreathTrench.carve(level, slant, new Vec3(o.getX(), Y + 45.0, o.getZ() - 29.5),
                new Vec3(o.getX() + 60.0, Y + 5.0, o.getZ() - 29.5), 4.0, true);
        BreathTrench.finish(level);

        int sides = 0;
        for (int x = 2; x <= 58; x++) {
            boolean valley = x >= 21 && x <= 39;
            if (valley) {
                helper.assertTrue(level.getBlockState(o.offset(x, Y - 26, 0)).is(Blocks.STONE),
                        "the valley's floor, 30 blocks under the beam, should be left (x " + x + ")");
            } else if (level.getBlockState(o.offset(x, Y + 4, 0)).isAir()) {
                sides++;
            }
            for (int z = 26; z <= 34; z++) {
                helper.assertTrue(level.getBlockState(o.offset(x, Y + 4, z)).is(Blocks.STONE),
                        "a beam fired up into the sky should leave the ground under it (x " + x + ")");
            }
            if (x <= 44) {
                for (int z = -34; z <= -26; z++) {
                    helper.assertTrue(level.getBlockState(o.offset(x, Y + 4, z)).is(Blocks.STONE),
                            "the slanting beam, still high over the ground at x " + x + ", should leave it");
                }
            }
        }
        helper.assertTrue(sides >= 36, "the ground either side of the valley should be dug: " + sides + " of 38");
        int scarred = 0;
        for (int x = 52; x <= 60; x++) {
            if (level.getBlockState(o.offset(x, Y + 4, -30)).isAir()) {
                scarred++;
            }
        }
        helper.assertTrue(scarred >= 6, "where the slanting beam comes down to the ground it should be scarred: " + scarred + " of 9");
    }
}
