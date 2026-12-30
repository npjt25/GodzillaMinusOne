package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Aftermath;
import com.npjt25.godzillaminusone.entity.Collapse;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** What the monsters' destruction leads to: buildings that stand on nothing come down, trees fall over, water runs in, and a blast's crater stays hot. */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class DestructionGameTests {
    private static final String FLOOR = "test_floor";

    /** A floor of bedrock up in the open air over the test, nothing on it; taken away again as it ends. */
    private static BlockPos ground(GameTestHelper helper, int y) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(4, 0, 4)).atY(y);
        lay(level, at, Blocks.BEDROCK);
        MobGriefing.whenOver(helper, () -> {
            Destruction.stopBlasts(level);
            lay(level, at, Blocks.AIR);
        });
        return at;
    }

    private static void lay(ServerLevel level, BlockPos at, Block floor) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-12, -1, -12), at.offset(12, 14, 12))) {
            level.setBlock(p, (p.getY() < at.getY() ? floor : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    private static int count(ServerLevel level, BlockPos from, BlockPos to, Block of) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            n += level.getBlockState(p).is(of) ? 1 : 0;
        }
        return n;
    }

    /** A room up on one post, the post gone: down it comes. The hut beside it, on the ground, stands. */
    @GameTest(template = FLOOR, batch = "gmo_collapse", timeoutTicks = 200)
    public static void whatStandsOnNothingComesDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = ground(helper, 284);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, 5, -2), at.offset(-2, 7, 2))) {
            level.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(2, 0, -2), at.offset(5, 3, 2))) {
            level.setBlock(p, Blocks.OAK_PLANKS.defaultBlockState(), 2);
        }
        AABB both = new AABB(at.offset(-6, 0, -2), at.offset(5, 7, 2));
        Collapse.undermined(level, null, both, new Vec3(-1.0, 0.0, 0.0));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(count(level, at.offset(-6, 5, -2), at.offset(-2, 7, 2), Blocks.STONE_BRICKS) == 0, "the room's still up there");
            helper.assertTrue(count(level, at.offset(2, 0, -2), at.offset(5, 3, 2), Blocks.OAK_PLANKS) == 80, "the hut didn't stand");
            helper.succeed();
        });
    }

    /** A tree cut down falls over the way it's pushed, its trunk along the ground; a house's beams aren't a tree. */
    @GameTest(template = FLOOR, batch = "gmo_tree_falls", timeoutTicks = 200)
    public static void treesFallAwayFromTheBlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = ground(helper, 284);
        BlockPos beam = at.offset(-8, 0, -8);
        BlockPos tree = at.offset(-4, 0, 0);
        for (int y = 0; y < 6; y++) {
            level.setBlock(beam.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
            level.setBlock(tree.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(tree.offset(-1, 4, -1), tree.offset(1, 6, 1))) {
            if (level.getBlockState(p).isAir()) {
                level.setBlock(p, Blocks.OAK_LEAVES.defaultBlockState(), 2);
            }
        }
        helper.assertTrue(Collapse.fellTree(level, null, beam, new Vec3(1.0, 0.0, 0.0)) == 0, "a beam fell as if it were a tree");
        helper.assertTrue(Collapse.fellTree(level, null, tree, new Vec3(1.0, 0.0, 0.0)) > 6, "it's no tree");
        helper.runAtTickTime(80, () -> {
            int along = 0;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, 0, -1), at.offset(8, 1, 1))) {
                along += level.getBlockState(p).is(BlockTags.LOGS) ? 1 : 0;
            }
            helper.assertTrue(level.getBlockState(tree.above(3)).isAir(), "it's still standing");
            helper.assertTrue(along >= 3, "only " + along + " of its trunk lying the way it fell");
            helper.succeed();
        });
    }

    /** Water standing beside a hole that's just been dug runs into it. */
    @GameTest(template = FLOOR, batch = "gmo_crater_water", timeoutTicks = 100)
    public static void waterRunsIntoCraters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = ground(helper, 284);
        level.setBlock(at, Blocks.WATER.defaultBlockState(), 2);
        BlockPos dug = at.east();
        Destruction.letIn(level, dug.getX(), dug.getZ(), dug.getY(), dug.getY());
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(level.getFluidState(dug).is(FluidTags.WATER), "it's dry");
            helper.succeed();
        });
    }

    /** A blast's crater is radioactive for as long as it's set to be, whoever's in it; saved with the world. */
    @GameTest(template = FLOOR, batch = "gmo_aftermath", timeoutTicks = 100)
    public static void aBlastsCraterStaysHot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = ground(helper, 284);
        Vec3 middle = Vec3.atBottomCenterOf(at);
        Aftermath.clear(level);
        Aftermath.begin(level, middle, 5, 10);
        helper.assertTrue(Aftermath.radiation(level, middle) > 0.9, "it isn't hot");
        helper.assertTrue(Aftermath.radiation(level, middle.add(30.0, 0.0, 0.0)) == 0.0, "nor should it be out here");
        CompoundTag saved = Aftermath.of(level).save(new CompoundTag());
        helper.assertTrue(Aftermath.load(saved).save(new CompoundTag()).equals(saved), "it isn't saved as it is");
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(middle.x, middle.y, middle.z);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        helper.runAtTickTime(50, () -> {
            boolean sick = pig.hasEffect(ModEffects.RADIATION.get());
            pig.discard();
            Aftermath.clear(level);
            // (there's nobody in a game test's world: where nobody is, nothing's done)
            helper.assertTrue(sick == (!level.players().isEmpty() && Config.AFTERMATH_RADIATION.get()), "sick: " + sick);
            helper.succeed();
        });
    }

    /** Blasts at once share a tick's work; and one's columns come nearest first, all of them, once each. */
    @GameTest(template = FLOOR, batch = "gmo_blast_budget")
    public static void blastsShareATicksWork(GameTestHelper helper) {
        helper.assertTrue(Destruction.share(24000, 1) == 24000 && Destruction.share(24000, 4) == 6000 && Destruction.share(24000, 100) == 1000,
                "one gets all of it, four a quarter each, and never less than 1000");
        Destruction.Rings rings = Destruction.rings(40);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int i = 0; i < rings.columns().length; i++) {
            int dx = (short) (rings.columns()[i] >> 16);
            int dz = (short) rings.columns()[i];
            helper.assertTrue(seen.add(rings.columns()[i]) && Math.abs(rings.distances()[i] - Math.hypot(dx, dz)) < 1.0E-3
                    && (i == 0 || rings.distances()[i] >= rings.distances()[i - 1]), "column " + i + ": " + dx + ", " + dz + " at " + rings.distances()[i]);
        }
        int disc = 0;
        for (int dx = -40; dx <= 40; dx++) {
            for (int dz = -40; dz <= 40; dz++) {
                disc += dx * dx + dz * dz <= 1600 ? 1 : 0;
            }
        }
        helper.assertTrue(seen.size() == disc && Destruction.rings(40) == rings, seen.size() + " columns of " + disc + ", and kept");
        helper.succeed();
    }
}
