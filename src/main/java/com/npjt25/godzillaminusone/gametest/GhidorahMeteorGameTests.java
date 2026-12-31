package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.entity.GhidorahEncounter;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GhidorahMeteor;
import com.npjt25.godzillaminusone.entity.MeteorShape;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Ghidorah's meteor (entity.GhidorahMeteor): it takes the world's first Ghidorah (he leaves the world, kept in its
 * record; a second Ghidorah isn't taken), lands as real blocks, buried, and lies asleep however long; its record
 * survives saving; he wakes, breaks out (only its own rock goes, some of it left standing), roars, takes off and makes
 * for the nearest settlement. Its shape: a player's distance from it is from its outside, not its middle. Played on a
 * stone floor up in the sky far off to one side (its own chunks, kept loaded), clear of every other test.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class GhidorahMeteorGameTests {
    private static final String FLOOR = "test_floor";
    /** Where it's played: this far off along x from its test, its floor this high. */
    private static final int AWAY = 1600;
    private static final int GROUND = 230;
    private static final int HALF = 72;

    private static BlockPos site(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4, 0, 4)).offset(AWAY, 0, 0).atY(GROUND);
    }

    private static void force(ServerLevel level, BlockPos at, int r, boolean on) {
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
            }
        }
    }

    /** A wide stone floor at GROUND round {@code at}, nothing above it. */
    private static void floor(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-HALF, 0, -HALF), at.offset(HALF, 0, HALF))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
    }

    private static void clear(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-HALF - 8, -40, -HALF - 8), at.offset(HALF + 8, 60, HALF + 8))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Its own rock, within its box. */
    private static int rock(ServerLevel level, GhidorahMeteor.Meteor m) {
        MeteorShape s = m.shape();
        int r = (int) Math.ceil(Math.hypot(s.reachX(), s.reachZ() + Math.abs(s.centerZ())));
        int n = 0;
        BlockPos o = m.origin;
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-r, (int) Math.floor(s.centerY() - s.reachY()), -r),
                o.offset(r, (int) Math.ceil(s.centerY() + s.reachY()), r))) {
            if (GhidorahMeteor.isMeteorRock(level.getBlockState(p))) {
                n++;
            }
        }
        return n;
    }

    @GameTest(template = FLOOR, batch = "gmo_meteor_star", timeoutTicks = 1400)
    public static void theFallenStarSleepsThenBreaksOutAndMakesForAVillage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean wasEntrance = Config.METEOR_ENTRANCE.get();
        Config.METEOR_ENTRANCE.set(true);
        // (only the village registered below: the test world has real terrain, and a real village near enough, its
        // villagers loaded, would rightly be his nearest; none counts while it needs more villagers than one has)
        int wasVillagers = Config.SETTLEMENT_MIN_VILLAGERS.get();
        Config.SETTLEMENT_MIN_VILLAGERS.set(100);
        for (GhidorahEntity leftover : level.getEntities(ModEntities.GHIDORAH.get(), e -> true)) {
            leftover.discard();
        }
        GhidorahEncounter.get(level.getServer()).reset();
        GhidorahMeteor data = GhidorahMeteor.get(level.getServer());
        data.reset();
        BlockPos at = site(helper);
        force(level, at, 6, true);
        floor(level, at);
        // (a village 400 blocks off, registered by hand: where he should head once he's out)
        BlockPos village = at.offset(400, 0, 0);
        Settlements.get(level.getServer()).remove("meteor_test_village");
        Settlements.get(level.getServer()).register("meteor_test_village", level, village, 60);

        GhidorahEntity first = ModEntities.GHIDORAH.get().spawn(level, at.above(), MobSpawnType.SPAWN_EGG);
        UUID id = first.getUUID();
        GhidorahEntity[] second = {null};
        GhidorahMeteor.Meteor[] meteor = {null};
        int[] before = {0};
        BlockPos[] glass = {null};
        Runnable end = () -> {
            Config.METEOR_ENTRANCE.set(wasEntrance);
            Config.SETTLEMENT_MIN_VILLAGERS.set(wasVillagers);
            Settlements.get(level.getServer()).remove("meteor_test_village");
            for (GhidorahEntity g : level.getEntities(ModEntities.GHIDORAH.get(), e -> true)) {
                g.discard();
            }
            data.reset();
        };

        helper.runAfterDelay(3, () -> {
            meteor[0] = data.byGhidorah(id);
            helper.assertTrue(meteor[0] != null, "the world's first Ghidorah should have come in a meteor");
            helper.assertTrue(level.getEntity(id) == null, "he should be in its record, out of the world, till he wakes");
            helper.assertTrue(meteor[0].stage == GhidorahMeteor.Stage.ATMOSPHERIC_ENTRY, "it should be coming down, not " + meteor[0].stage);
            helper.assertTrue(meteor[0].ghidorahTag != null, "who's in it should be kept with it");
            second[0] = ModEntities.GHIDORAH.get().spawn(level, at.offset(20, 1, 40), MobSpawnType.SPAWN_EGG);
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(second[0] != null && second[0].isAlive() && data.byGhidorah(second[0].getUUID()) == null
                    && !second[0].inEntrance(), "a second Ghidorah shouldn't come in a meteor");
            second[0].discard();
            // down at once, all of it, and settled: asleep
            GhidorahMeteor.Meteor m = meteor[0];
            helper.assertTrue(GhidorahMeteor.dormant(level, m), "it should land and lie asleep, not " + m.stage);
            MeteorShape s = m.shape();
            int ground = m.origin.getY() + (int) Math.round(s.groundLevel());
            helper.assertTrue(Math.abs(ground - GROUND) <= 2, "it should be buried to the ground (" + GROUND + "), its ground at " + ground);
            before[0] = rock(level, m);
            helper.assertTrue(before[0] > 30000, "it should be a mountain of rock, not " + before[0] + " blocks");
            // buried a quarter to a third of its height
            double buried = (s.groundLevel() - s.bottom()) / (s.top() - s.bottom());
            helper.assertTrue(buried >= 0.25 && buried <= 0.35, "it should lie 25-35% buried, not " + Math.round(buried * 100) + "%");
            // a block that isn't its own, in its hollow, in his way out: it must still be there after
            glass[0] = BlockPos.containing(m.world(0.0, 30.0, 12.0));
            level.setBlock(glass[0], Blocks.GLASS.defaultBlockState(), 2);
            // its record saved and read back
            GhidorahMeteor.Meteor copy = GhidorahMeteor.Meteor.load(m.save());
            helper.assertTrue(copy.stage == GhidorahMeteor.Stage.DORMANT && copy.origin.equals(m.origin) && copy.seed == m.seed
                    && copy.ghidorahTag != null && id.equals(copy.ghidorah), "its record should come back as it was saved");
            // a player's distance is from its outside: just off its side is near; its middle is far inside it
            Vec3 side = m.world(s.ox + 4.0, s.groundLevel() + 2.0, s.centerZ());
            double d = m.distanceFrom(side);
            helper.assertTrue(d < 10.0, "just off its side should be within a few blocks of it, not " + d);
        });
        // asleep: nothing wakes him with no one about, however long
        helper.runAfterDelay(200, () -> {
            GhidorahMeteor.Meteor m = meteor[0];
            helper.assertTrue(m.stage == GhidorahMeteor.Stage.DORMANT, "with no one near it should sleep on, not " + m.stage);
            helper.assertTrue(level.getEntity(id) == null, "he shouldn't be out while it sleeps");
            helper.assertTrue(GhidorahMeteor.awaken(level, m, null), "it should wake when told");
        });
        // waking, then out (the same Ghidorah: his own id)
        helper.runAfterDelay(200 + GhidorahMeteor.AWAKENING_TICKS + 10, () -> {
            GhidorahEntity g = GhidorahMeteor.ghidorah(level, meteor[0]);
            helper.assertTrue(g != null, "he should be out of it after waking, stage " + meteor[0].stage);
            helper.assertTrue(g.phase() == GhidorahEntity.Phase.BREAKOUT, "he should be breaking out, not " + g.phase());
            float health = g.getHealth();
            helper.assertTrue(!g.hurt(level.damageSources().generic(), 100.0F) && g.getHealth() == health, "he can't be hurt breaking out");
        });
        // (till he's out: once he's up, what his neck goes through breaks, glass and all)
        helper.runAfterDelay(200 + GhidorahMeteor.AWAKENING_TICKS + GhidorahEntity.BREAKOUT_TICKS - 5, () -> {
            helper.assertTrue(GhidorahMeteor.ghidorah(level, meteor[0]).phase() == GhidorahEntity.Phase.BREAKOUT, "still breaking out");
            helper.assertTrue(level.getBlockState(glass[0]).is(Blocks.GLASS), "only its own rock should go as he breaks out");
        });
        int out = 200 + GhidorahMeteor.AWAKENING_TICKS + GhidorahEntity.BREAKOUT_TICKS + 20;
        helper.runAfterDelay(out, () -> {
            GhidorahMeteor.Meteor m = meteor[0];
            int after = rock(level, m);
            double left = after / (double) before[0];
            helper.assertTrue(left > 0.2 && left < 0.85, "some of it should be left standing (" + Math.round(left * 100) + "% is)");
            GhidorahEntity g = GhidorahMeteor.ghidorah(level, m);
            helper.assertTrue(g != null && g.phase() != GhidorahEntity.Phase.BREAKOUT, "he should be out, roaring or away, not "
                    + (g == null ? "gone" : g.phase()));
        });
        helper.runAfterDelay(out + 160, () -> {
            GhidorahMeteor.Meteor m = meteor[0];
            GhidorahEntity g = GhidorahMeteor.ghidorah(level, m);
            String what = "stage " + m.stage + ", he " + (g == null ? "gone" : g.phase() + " at " + g.blockPosition() + " heading for "
                    + g.destination()) + ", its village " + m.village + " (" + m.villageName + "), it came down at " + m.origin
                    + ", the test's village at " + village;
            helper.assertTrue(m.village != null && m.village.distManhattan(village) < 8, "he should make for the village: " + what);
            helper.assertTrue(g != null && g.destination() != null && (g.phase() == GhidorahEntity.Phase.AIR
                    || g.phase() == GhidorahEntity.Phase.TAKEOFF), "he should be flying to it: " + what);
            end.run();
            clear(level, at);
            force(level, at, 6, false);
            helper.succeed();
        });
    }

    /**
     * Who may wake him: a survival or adventure player; not a spectator, a machine's fake player, or a creative player
     * (unless so set). (From what's known of a player: a mock player can't be made on this server.)
     */
    @GameTest(template = FLOOR, batch = "gmo_meteor_creative", timeoutTicks = 40)
    public static void creativePlayersDontWakeItUnlessSet(GameTestHelper helper) {
        boolean was = Config.METEOR_CREATIVE_WAKES.get();
        try {
            Config.METEOR_CREATIVE_WAKES.set(false);
            helper.assertTrue(GhidorahMeteor.eligible(true, false, false, false), "a survival player should wake him");
            helper.assertFalse(GhidorahMeteor.eligible(true, false, false, true), "a creative player shouldn't wake him");
            helper.assertFalse(GhidorahMeteor.eligible(true, true, false, false), "a spectator never should");
            helper.assertFalse(GhidorahMeteor.eligible(true, false, true, false), "nor a machine's fake player");
            helper.assertFalse(GhidorahMeteor.eligible(false, false, false, false), "nor a dead one");
            Config.METEOR_CREATIVE_WAKES.set(true);
            helper.assertTrue(GhidorahMeteor.eligible(true, false, false, true), "with creative players allowed, one should");
            helper.assertFalse(GhidorahMeteor.eligible(true, true, false, false), "a spectator still shouldn't");
        } finally {
            Config.METEOR_CREATIVE_WAKES.set(was);
        }
        helper.succeed();
    }

    /** Its shape: buried a quarter to a third, big enough for him, its hollow inside its rock, a few blocks thick at least. */
    @GameTest(template = FLOOR, batch = "gmo_meteor_shape", timeoutTicks = 40)
    public static void itsShapeHoldsHimAndIsNeverPaperThin(GameTestHelper helper) {
        MeteorShape s = new MeteorShape(12345L, 1.0);
        helper.assertTrue(2 * s.ox >= 48.0 && 2 * s.oz >= 48.0 && 2 * s.oy >= 42.0,
                "it should be at least 48 by 48 by 42, not " + 2 * s.ox + " by " + 2 * s.oz + " by " + 2 * s.oy);
        // his hollow is inside it, walled all round: from each side, through its wall, solid rock
        for (double[] d : new double[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}}) {
            int solid = 0;
            for (double r = 0.0; r < 60.0; r += 0.5) {
                double x = d[0] * r, y = MeteorShape.CAV_CY + d[1] * r, z = MeteorShape.CAV_CZ + d[2] * r;
                if (MeteorShape.hollow(x, y, z) > 0.0) {
                    int code = s.at(x, y, z);
                    if (code != MeteorShape.M_AIR && code != MeteorShape.M_HOLLOW) {
                        solid++;
                    } else if (solid > 0) {
                        break;
                    }
                }
            }
            helper.assertTrue(solid * 0.5 >= MeteorShape.MIN_WALL - 0.5, "its wall should be " + MeteorShape.MIN_WALL
                    + " thick at least toward " + d[0] + "," + d[1] + "," + d[2] + ", not " + solid * 0.5);
        }
        helper.succeed();
    }
}
