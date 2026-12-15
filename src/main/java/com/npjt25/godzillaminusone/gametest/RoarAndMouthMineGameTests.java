package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * A roar (Godzilla's, King Ghidorah's) shatters the glass round him, out to roarShattersGlassRadius (70 blocks); and a
 * naval mine in Godzilla Minus One's mouth: caught there only with his head up out of the water, held through his own
 * radiation, and shot there it takes three quarters of his health, blows his upper jaw off and stuns him 8 seconds,
 * after which his jaw has grown back and he roars. Up in the open air, over the tests' underground pockets.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class RoarAndMouthMineGameTests {
    private static final String FLOOR = "test_floor";

    // ------------------------------------------------------------------ glass

    /** Glass to shatter (within 70 blocks of him: just past his feet, out to 66 along the ground, up level with his head) and glass to stay. */
    private static final int[][] SHATTERS = {{13, 1, 0}, {0, 2, 30}, {-45, 1, 20}, {66, 1, 0}, {40, 40, 0}};
    private static final int[][] STAYS = {{76, 1, 0}, {0, 1, -90}, {60, 1, 60}};

    private static List<BlockPos> placeGlass(GameTestHelper helper, int[][] where) {
        ServerLevel level = helper.getLevel();
        BlockPos base = ShinseiMaruGameTests.base(helper);
        Block[] kinds = {Blocks.GLASS, Blocks.GLASS_PANE, Blocks.RED_STAINED_GLASS, Blocks.WHITE_STAINED_GLASS_PANE, Blocks.TINTED_GLASS};
        List<BlockPos> placed = new ArrayList<>();
        for (int i = 0; i < where.length; i++) {
            BlockPos pos = base.offset(where[i][0], where[i][1], where[i][2]);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(pos, kinds[i % kinds.length].defaultBlockState(), 2);
            placed.add(pos);
        }
        return placed;
    }

    private static void platform(GameTestHelper helper, boolean on) {
        BlockPos base = ShinseiMaruGameTests.base(helper);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-8, 0, -8), base.offset(8, 0, 8))) {
            helper.getLevel().setBlock(p, on ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static void glassChecked(GameTestHelper helper, List<BlockPos> shatter, List<BlockPos> stay, String who) {
        ServerLevel level = helper.getLevel();
        BlockPos base = ShinseiMaruGameTests.base(helper);
        for (BlockPos pos : shatter) {
            helper.assertTrue(level.getBlockState(pos).isAir(), who + "'s roar should shatter the glass at " + pos.subtract(base));
        }
        for (BlockPos pos : stay) {
            helper.assertFalse(level.getBlockState(pos).isAir(), who + "'s roar shouldn't reach the glass at " + pos.subtract(base)
                    + " (beyond 70 blocks)");
        }
    }

    private static void glassGone(GameTestHelper helper, List<BlockPos> all) {
        for (BlockPos pos : all) {
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            helper.getLevel().setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Godzilla's roar shatters every block and pane of glass within 70 blocks of him (his feet to his head), and no further. */
    @GameTest(template = FLOOR, batch = "gmo_roar_glass", timeoutTicks = 120)
    public static void godzillasRoarShattersTheGlassRoundHim(GameTestHelper helper) {
        Runnable let = ShinseiMaruGameTests.keep(helper, 6);
        platform(helper, true);
        List<BlockPos> shatter = placeGlass(helper, SHATTERS);
        List<BlockPos> stay = placeGlass(helper, STAYS);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        for (GodzillaEntity leftover : helper.getLevel().getEntities(ModEntities.GODZILLA.get(), e -> true)) {
            leftover.discard();
        }
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(helper.getLevel());
        godzilla.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(godzilla);
        godzilla.skipIntro();
        godzilla.setNoAi(true);
        godzilla.setRoarTimer(5);
        helper.runAtTickTime(15, () -> helper.assertTrue(godzilla.isRoaring(), "he should be roaring"));
        helper.runAtTickTime(40, () -> {
            glassChecked(helper, shatter, stay, "Godzilla");
            godzilla.discard();
            glassGone(helper, shatter);
            glassGone(helper, stay);
            platform(helper, false);
            let.run();
            helper.succeed();
        });
    }

    /** So does King Ghidorah's. */
    @GameTest(template = FLOOR, batch = "gmo_roar_glass_ghidorah", timeoutTicks = 120)
    public static void kingGhidorahsRoarShattersTheGlassRoundHim(GameTestHelper helper) {
        Runnable let = ShinseiMaruGameTests.keep(helper, 6);
        platform(helper, true);
        List<BlockPos> shatter = placeGlass(helper, SHATTERS);
        List<BlockPos> stay = placeGlass(helper, STAYS);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        for (KingGhidorahEntity leftover : helper.getLevel().getEntities(ModEntities.KING_GHIDORAH.get(), e -> true)) {
            leftover.discard();
        }
        KingGhidorahEntity ghidorah = ModEntities.KING_GHIDORAH.get().create(helper.getLevel());
        ghidorah.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5, 0.0F, 0.0F);
        helper.getLevel().addFreshEntity(ghidorah);
        ghidorah.setNoAi(true);
        ghidorah.setDigs(false);
        ghidorah.startRoar();
        helper.runAtTickTime(40, () -> {
            glassChecked(helper, shatter, stay, "King Ghidorah");
            ghidorah.discard();
            glassGone(helper, shatter);
            glassGone(helper, stay);
            platform(helper, false);
            let.run();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ a mine in his mouth

    private static GodzillaEntity swimming(GameTestHelper helper, int depth) {
        double surface = ShinseiMaruGameTests.surface(helper, depth);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        for (GodzillaEntity leftover : helper.getLevel().getEntities(ModEntities.GODZILLA.get(), e -> true)) {
            leftover.discard();
        }
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(helper.getLevel());
        godzilla.moveTo(base.getX() + 0.5, surface - GodzillaEntity.SWIM_SINK, base.getZ() + 0.5, 0.0F, 0.0F);
        godzilla.setYBodyRot(0.0F);
        godzilla.setYHeadRot(0.0F);
        helper.getLevel().addFreshEntity(godzilla);
        godzilla.skipIntro();
        godzilla.setNoAi(true);         // (he stays where he is: no hunting, no swimming off)
        return godzilla;
    }

    /** A naval mine floating where his mouth comes up when he peeks (GodzillaEntity.PEEK_MOUTH). */
    private static NavalMineEntity mineAtHisMouth(GameTestHelper helper, GodzillaEntity godzilla) {
        Vec3 mouth = godzilla.locator(GodzillaEntity.PEEK_MOUTH.x, GodzillaEntity.PEEK_MOUTH.y, GodzillaEntity.PEEK_MOUTH.z);
        NavalMineEntity mine = ModEntities.NAVAL_MINE.get().create(helper.getLevel());
        mine.moveTo(mouth.x, mouth.y - 1.5, mouth.z, 0.0F, 0.0F);
        mine.setNoGravity(true);
        helper.getLevel().addFreshEntity(mine);
        return mine;
    }

    /**
     * Swimming with his head down, a mine at his mouth isn't caught; his head up out of the water (a peek), it is: held
     * in his jaws, it goes where his mouth goes, and neither his radiation nor his own blows set it off. Shot there, it
     * takes three quarters of his health (the blast spares him otherwise: no rearing up), blows his upper jaw off and
     * stuns him for 8 seconds; then his jaw has grown back and he roars, reared up out of the water (his last stand,
     * if that's left him at a quarter of his health or less).
     */
    @GameTest(template = FLOOR, batch = "gmo_mouth_mine", timeoutTicks = 600)
    public static void aMineShotInHisMouthBlowsHisJawOff(GameTestHelper helper) {
        int depth = 20;
        Runnable undo = ShinseiMaruGameTests.water(helper, -14, -10, 14, 44, depth);
        GodzillaEntity godzilla = swimming(helper, depth);
        Steps steps = new Steps();
        NavalMineEntity[] mine = {null};
        long[] shot = {-1L};
        float[] before = {0.0F};
        steps.at(20, () -> {
            helper.assertTrue(godzilla.isSwimmingAtSurface(), "he should be swimming");
            godzilla.setPeekAge(-1);
            mine[0] = mineAtHisMouth(helper, godzilla);
        });
        steps.at(26, () -> {
            helper.assertFalse(godzilla.holdsMine() || mine[0].isHeld(), "his head down under the water, the mine shouldn't be caught");
            godzilla.setPeekAge(30);    // (his head up out of the water, his mouth at the surface)
        });
        steps.at(30, () -> {
            helper.assertTrue(godzilla.holdsMine() && godzilla.heldMine() == mine[0] && mine[0].isHeld(),
                    "his head up, the mine at his mouth should be caught in his jaws");
            helper.assertFalse(mine[0].addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 3)),
                    "in his jaws his radiation shouldn't take hold of it");
            helper.assertFalse(mine[0].hurt(helper.getLevel().damageSources().mobAttack(godzilla), 50.0F) || !mine[0].isAlive(),
                    "nothing of his should set it off");
        });
        steps.at(80, () -> {
            helper.assertTrue(mine[0].isAlive() && godzilla.heldMine() == mine[0], "he should still hold it");
            Vec3 centre = mine[0].getBoundingBox().getCenter();
            helper.assertTrue(centre.distanceTo(godzilla.mouthMineCentre()) < 0.2,
                    "it should be held between his jaws, " + centre.distanceTo(godzilla.mouthMineCentre()) + " off");
            before[0] = godzilla.getHealth();
            helper.assertTrue(before[0] == godzilla.getMaxHealth(), "at full health to start with");
            // shot (a round, an arrow: anyone else's)
            mine[0].hurt(helper.getLevel().damageSources().generic(), 10.0F);
            shot[0] = helper.getTick();
            helper.assertTrue(mine[0].isRemoved(), "the shot should set it off");
            float expected = before[0] - godzilla.getMaxHealth() * GodzillaEntity.MOUTH_MINE_DAMAGE;
            helper.assertTrue(Math.abs(godzilla.getHealth() - expected) < 1.0F,
                    "it should take three quarters of his health: " + godzilla.getHealth() + " left of " + before[0] + ", expected " + expected);
            helper.assertTrue(godzilla.getJawTicks() == GodzillaEntity.JAW_TICKS && godzilla.upperJaw(0.0F) == 0.0F,
                    "his upper jaw should be blown off");
            helper.assertTrue(godzilla.isStunned() && !godzilla.holdsMine(), "he should be stunned, the mine gone from his jaws");
        });
        steps.at(80 + GodzillaEntity.JAW_TICKS - 20, () -> {
            helper.assertTrue(godzilla.isStunned() && godzilla.getJawTicks() > 0, "stunned for 8 seconds, his jaw still growing back");
            helper.assertTrue(godzilla.getRearTicks() < 0 && godzilla.isSwimmingAtSurface(), "no rearing up while he's stunned");
        });
        steps.at(80 + GodzillaEntity.JAW_TICKS + 20, () -> {
            helper.assertTrue(godzilla.getJawTicks() == 0 && godzilla.upperJaw(0.0F) == 1.0F, "after 8 seconds his jaw should have grown back");
            helper.assertTrue(!godzilla.isStunned(), "and he's no longer stunned");
            helper.assertTrue(godzilla.getRearTicks() >= 0 && godzilla.isRoaring(),
                    "his jaw grown back, he should rear up and roar, rear ticks " + godzilla.getRearTicks() + ", roaring " + godzilla.isRoaring());
            // (his last stand too, if he's still at a quarter of his health or less: calm, he heals a little meanwhile)
            helper.assertTrue(godzilla.inLastStand() == godzilla.getHealth() <= godzilla.getMaxHealth() * GodzillaEntity.LAST_STAND_HEALTH,
                    "his last stand if, and only if, he's at a quarter of his health or less: " + godzilla.getHealth() + " of " + godzilla.getMaxHealth());
            remove(godzilla);
            undo.run();
            helper.succeed();
        });
        steps.whenSwimming(helper, godzilla);
    }

    /** A mine he's caught and nobody sets off, he spits out after 10 seconds, still live. */
    @GameTest(template = FLOOR, batch = "gmo_mouth_mine_spat", timeoutTicks = 600)
    public static void heSpitsOutAMineNobodyShoots(GameTestHelper helper) {
        int depth = 20;
        Runnable undo = ShinseiMaruGameTests.water(helper, -14, -10, 14, 44, depth);
        GodzillaEntity godzilla = swimming(helper, depth);
        Steps steps = new Steps();
        NavalMineEntity[] mine = {null};
        steps.at(20, () -> {
            godzilla.setPeekAge(30);
            mine[0] = mineAtHisMouth(helper, godzilla);
        });
        steps.at(25, () -> helper.assertTrue(godzilla.heldMine() == mine[0], "it should be caught"));
        steps.at(25 + GodzillaEntity.MINE_HOLD_TICKS + 10, () -> {
            helper.assertTrue(!godzilla.holdsMine() && !mine[0].isHeld() && mine[0].isAlive(),
                    "after 10 seconds he should have spat it out, still live");
            helper.assertTrue(godzilla.getHealth() == godzilla.getMaxHealth() && godzilla.getJawTicks() == 0, "and it did nothing to him");
            remove(mine[0], godzilla);
            undo.run();
            helper.succeed();
        });
        steps.whenSwimming(helper, godzilla);
    }

    /**
     * A test's steps, each run at its tick counted from when he's swimming (as if from the test's start): his chunk
     * ticking his entities, and him with it. (The water's chunks are newly forced: they load in their own time, which
     * the game test server, running its ticks as fast as it can, doesn't wait for: ChunkWaits.)
     */
    private static final class Steps {
        /** The first step's tick, counted from the test's start, if he's swimming by then. */
        private static final int FIRST = 20;
        /** By when (test ticks) to go on anyway, for the steps to say what's wrong. */
        private static final int GIVE_UP = 200;
        private final java.util.List<Integer> ticks = new java.util.ArrayList<>();
        private final java.util.List<Runnable> runs = new java.util.ArrayList<>();

        Steps at(int tick, Runnable run) {
            this.ticks.add(tick);
            this.runs.add(run);
            return this;
        }

        void whenSwimming(GameTestHelper helper, GodzillaEntity godzilla) {
            long[] start = {-1L};
            boolean[] done = new boolean[this.runs.size()];
            helper.onEachTick(() -> {
                long now = helper.getTick();
                if (start[0] < 0L) {
                    boolean ticking = ChunkWaits.notTicking(helper.getLevel(), java.util.List.of(godzilla.blockPosition())).isEmpty();
                    if (now >= FIRST && (ticking && godzilla.tickCount > 5 && godzilla.isSwimmingAtSurface() || now >= GIVE_UP)) {
                        start[0] = now - FIRST;
                    } else {
                        return;
                    }
                }
                for (int i = 0; i < done.length; i++) {
                    if (!done[i] && now >= start[0] + this.ticks.get(i)) {
                        done[i] = true;
                        this.runs.get(i).run();
                    }
                }
            });
        }
    }

    private static void remove(Entity... entities) {
        for (Entity e : entities) {
            if (e != null) {
                e.discard();
            }
        }
        if (entities.length > 0 && entities[entities.length - 1] instanceof LivingEntity living
                && living.level() instanceof ServerLevel level) {
            com.npjt25.godzillaminusone.entity.Destruction.stopBlasts(level);
        }
    }
}
