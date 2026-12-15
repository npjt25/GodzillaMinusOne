package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.TailWhip;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Godzilla's tail whip (entity.TailWhip): his whole body turning to sweep his tail round on the side what he's after is
 * on; what it breaks and whom it hits where the tail actually goes, as it gets there; once each; the foot he pivots
 * on staying put.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class TailWhipGameTests {
    private static final String FLOOR = "test_floor";

    private static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    private static GodzillaEntity spawn(GameTestHelper helper, EntityType<? extends GodzillaEntity> type, Vec3 at) {
        ServerLevel level = helper.getLevel();
        level.setChunkForced(BlockPos.containing(at).getX() >> 4, BlockPos.containing(at).getZ() >> 4, true);
        GodzillaEntity g = type.create(level);
        g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        g.setYBodyRot(0.0F);
        g.setYHeadRot(0.0F);
        level.addFreshEntity(g);
        g.skipIntro();
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        return g;
    }

    /** A point {@code bearing} degrees round from {@code yaw} (clockwise: + to his right), {@code distance} out. */
    private static Vec3 around(Vec3 at, float yaw, float bearing, double distance) {
        return at.add(Vec3.directionFromRotation(0.0F, yaw + bearing).scale(distance));
    }

    /**
     * Each whip (Minus One's 90 ticks, Minus Zero's 110; to his left and to his right) is a whole-body sweep, not a
     * spin: his body turned through 110-150 degrees all told, his tail's tip round through 180-220, the left the right's
     * mirror image, his tail clear of his legs all through it and low through its sweep.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_whip_paths", timeoutTicks = 20)
    public static void tailWhipsAreWholeBodySweeps(GameTestHelper helper) {
        for (boolean zero : new boolean[] {false, true}) {
            TailWhip.Path right = TailWhip.path(zero, false);
            TailWhip.Path left = TailWhip.path(zero, true);
            String who = zero ? "Minus Zero" : "Minus One";
            helper.assertTrue(right.ticks == (zero ? 110 : 90) && left.ticks == right.ticks,
                    who + "'s whip should take " + (zero ? 110 : 90) + " ticks, was " + right.ticks);
            float min = Float.MAX_VALUE;
            float max = -Float.MAX_VALUE;
            double tipMin = Double.MAX_VALUE;
            double tipMax = -Double.MAX_VALUE;
            double previous = Double.NaN;
            double unwrapped = 0.0;
            double sweepLow = Double.MAX_VALUE;
            for (int t = 0; t <= right.ticks; t++) {
                float turn = right.turn(t);
                min = Math.min(min, turn);
                max = Math.max(max, turn);
                helper.assertTrue(Math.abs(left.turn(t) + turn) < 0.01F, who + ": the left whip should turn him the other way, at " + t);
                for (int j = 0; j < TailWhip.JOINTS; j++) {
                    double[] r = right.joint(t, j);
                    double[] l = left.joint(t, j);
                    // (to within the model's own lopsidedness: two of his tail's bones sit turned a degree or less
                    // off straight in the geometry, which a mirrored animation doesn't straighten; 6% of how far out)
                    double out = Math.sqrt(r[0] * r[0] + r[2] * r[2]);
                    double off = Math.sqrt((r[0] + l[0]) * (r[0] + l[0]) + (r[1] - l[1]) * (r[1] - l[1]) + (r[2] - l[2]) * (r[2] - l[2]));
                    helper.assertTrue(off < 0.06 * out + 0.05,
                            who + ": the left whip's tail should be the right's mirror image, at " + t + ", joint " + j + ": " + off);
                    if (j >= 2) {
                        helper.assertTrue(Math.sqrt(r[0] * r[0] + r[2] * r[2]) > 12.0,
                                who + ": his tail should stay clear of his legs, joint " + j + " at " + t);
                    }
                }
                double[] tip = right.joint(t, TailWhip.JOINTS - 1);
                double bearing = Math.toDegrees(Math.atan2(tip[0], tip[2])) + turn;
                if (!Double.isNaN(previous)) {
                    unwrapped += Mth.wrapDegrees(bearing - previous);
                }
                previous = bearing;
                tipMin = Math.min(tipMin, unwrapped);
                tipMax = Math.max(tipMax, unwrapped);
                double seconds = t / 20.0;
                if (seconds >= right.phaseEnd(2) && seconds <= right.phaseEnd(3)) {
                    sweepLow = Math.min(sweepLow, tip[1]);
                }
            }
            float body = max - min;
            double arc = tipMax - tipMin;
            helper.assertTrue(body >= 110.0F && body <= 150.0F, who + "'s body should turn through 110-150 degrees, was " + body);
            helper.assertTrue(right.turn(right.ticks) < -90.0F, who + "'s right whip should leave him turned well round to his left, was "
                    + right.turn(right.ticks));
            helper.assertTrue(arc >= 180.0 && arc <= 220.0, who + "'s tail should sweep through 180-220 degrees, was " + arc);
            helper.assertTrue(sweepLow < 4.0, who + "'s tail tip should be down near the ground through the sweep, lowest " + sweepLow);
        }
        helper.succeed();
    }

    /**
     * What he's after beside him or behind him, out where his tail reaches, gets his tail whip, round on its side (to
     * his right, his right whip; to his left, his left); in front of him, it doesn't.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_whip_side", timeoutTicks = 60)
    public static void heWhipsRoundOnTheSideItsOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floorY(helper) + 1, 4)));
        List<GodzillaEntity> made = new ArrayList<>();
        helper.runAfterDelay(5, () -> {
            for (EntityType<? extends GodzillaEntity> type : List.of(ModEntities.GODZILLA.get(), ModEntities.GODZILLA_MINUS_ZERO.get())) {
                for (float bearing : new float[] {100.0F, -100.0F, 150.0F, -150.0F, 0.0F}) {
                    GodzillaEntity g = spawn(helper, type, at);
                    g.setOnGround(true);
                    made.add(g);
                    Pig pig = EntityType.PIG.create(level);
                    double d = 0.5 * g.tailWhipReach();
                    Vec3 p = around(at, 0.0F, bearing, d);
                    pig.moveTo(p.x, at.y, p.z);
                    boolean beside = Math.abs(bearing) >= 60.0F;
                    helper.assertTrue(g.canTailWhip(pig) == beside, type.toShortString() + ": " + bearing + " degrees round, "
                            + d + " out: whip " + beside + ", was " + g.canTailWhip(pig));
                    g.attackNow(pig);
                    int expected = !beside ? 0 : bearing > 0.0F ? 2 : 1;
                    helper.assertTrue(g.getTailWhip() == expected, type.toShortString() + ": " + bearing
                            + " degrees round: whip " + expected + " (1 left, 2 right), was " + g.getTailWhip());
                    g.discard();
                }
            }
            helper.succeed();
        });
    }

    /**
     * Up in the open air (nothing but what's put there for it to hit), Minus One's whip round to his right: what's
     * built where his tail goes breaks as it gets there (behind him to his right first, then beside him), nothing
     * before it comes round, nothing where it never goes (to his left, ahead of him); a pig in its way is hit once and
     * flung on round the way the tail's going; the foot he pivots on stays where it was, and he ends up turned round
     * to his left, as far as the whip turns him.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_whip_world", timeoutTicks = 600)
    public static void hisTailBreaksWhatItGoesThroughAsItGetsThere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4));
        Vec3 at = new Vec3(base.getX() + 0.5, 200.0, base.getZ() + 0.5);
        // (the chunks round him, as far as his tail reaches, kept loaded)
        List<long[]> forced = new ArrayList<>();
        int cx = base.getX() >> 4;
        int cz = base.getZ() >> 4;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (level.setChunkForced(cx + dx, cz + dz, true)) {
                    forced.add(new long[] {cx + dx, cz + dz});
                }
            }
        }
        Runnable release = () -> forced.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                level.setBlock(BlockPos.containing(at.x + x, at.y - 1.0, at.z + z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        // columns of planks 12 high, 35 blocks out: behind him to his right, to his right, to his left, ahead of him (to
        // his right). (Behind him the tail's still rising out of the windup: it takes the top of that one.)
        float[] bearings = {150.0F, 100.0F, -60.0F, 25.0F};
        int high = 12;
        List<BlockPos> columns = new ArrayList<>();
        for (float bearing : bearings) {
            BlockPos c = BlockPos.containing(around(at, 0.0F, bearing, 35.0));
            for (int y = 0; y < high; y++) {
                level.setBlock(c.atY((int) at.y + y), Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
            columns.add(c);
        }
        int[] broke = new int[bearings.length];
        java.util.Arrays.fill(broke, -1);
        GodzillaEntity g = spawn(helper, ModEntities.GODZILLA.get(), at);
        Pig pig = EntityType.PIG.create(level);
        Vec3 pigAt = around(at, 0.0F, 115.0F, 42.0);
        // (held up where the tail goes by out there, 3-5 blocks up as it sweeps round: TailWhip.Path)
        pig.moveTo(pigAt.x, at.y + 3.0, pigAt.z);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        pig.setHealth(1000.0F);
        level.addFreshEntity(pig);
        List<BlockPos> spots = new ArrayList<>(columns);
        spots.add(BlockPos.containing(at));
        spots.add(pig.blockPosition());
        long[] started = {-1};
        float[] yaw0 = {0.0F};
        Vec3[] planted = {null};
        Vec3[] flung = {null};
        double[] pigHealth = {Double.NaN};
        helper.onEachTick(() -> {
            if (started[0] < 0) {
                if (!ChunkWaits.notTicking(level, spots).isEmpty()) {
                    return;
                }
                g.setYRot(0.0F);
                g.setYBodyRot(0.0F);
                yaw0[0] = g.yBodyRot;
                TailWhip.Path path = TailWhip.path(false, false);
                planted[0] = TailWhip.world(g.position(), yaw0[0], g.bodyScale(), path.pivot());
                g.startTailWhip(false);
                helper.assertTrue(g.getTailWhip() == 2 && g.tailWhipUnderWay() != null, "his right whip should be under way");
                started[0] = helper.getTick();
                return;
            }
            long t = helper.getTick() - started[0];
            TailWhip whip = g.tailWhipUnderWay();
            for (int i = 0; i < bearings.length; i++) {
                boolean whole = true;
                for (int y = 0; y < high && whole; y++) {
                    whole = level.getBlockState(columns.get(i).atY((int) at.y + y)).is(Blocks.OAK_PLANKS);
                }
                if (broke[i] < 0 && !whole) {
                    broke[i] = (int) t;
                    GodzillaMinusOne.LOGGER.info("tail whip test: the column {} degrees round broke at tick {}", bearings[i], t);
                }
            }
            if (whip != null && flung[0] == null && whip.hasStruck(pig)) {
                flung[0] = pig.getDeltaMovement();
                pigHealth[0] = pig.getHealth();
                GodzillaMinusOne.LOGGER.info("tail whip test: the pig hit at tick {}, flung {}", t, flung[0]);
            }
            if (g.isTailWhipping()) {
                helper.assertTrue(t <= TailWhip.LEAD_IN + 90 + 2, "his whip should be over by now");
                return;
            }
            // it's over
            double windupEnd = TailWhip.LEAD_IN + 20.0 * TailWhip.path(false, false).phaseEnd(1);
            helper.assertTrue(broke[0] > windupEnd && broke[1] > windupEnd, "nothing should break before the tail comes round (after tick "
                    + windupEnd + "): " + broke[0] + ", " + broke[1]);
            helper.assertTrue(broke[0] < broke[1], "behind him to his right should break before beside him (as the tail gets there): "
                    + broke[0] + ", " + broke[1]);
            helper.assertTrue(broke[2] < 0, "to his left, where his right whip never goes, should stand, broke at " + broke[2]);
            helper.assertTrue(broke[3] < 0, "ahead of him, where it never gets to, should stand, broke at " + broke[3]);
            helper.assertTrue(flung[0] != null, "the pig in its way should have been hit");
            float damage = (float) (g.getAttributeValue(Attributes.ATTACK_DAMAGE) * TailWhip.DAMAGE_SHARE);
            helper.assertTrue(Math.abs(1000.0 - pig.getHealth() - damage) < 0.01 && Math.abs(pigHealth[0] - pig.getHealth()) < 0.01,
                    "hit once (" + damage + "), its health " + pig.getHealth());
            // (his right whip: his tail comes round from behind him through his right, the way he faced: +z at his right)
            helper.assertTrue(flung[0].z > 0.5 && flung[0].y > 0.0, "flung on round the way the tail's going (and up a little): " + flung[0]);
            TailWhip.Path path = TailWhip.path(false, false);
            float end = yaw0[0] + path.turn(path.ticks);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(g.yBodyRot - end)) < 1.0F, "turned round as the whip leaves him: " + end
                    + ", was " + g.yBodyRot);
            Vec3 foot = TailWhip.world(g.position(), g.yBodyRot, g.bodyScale(), path.pivot());
            helper.assertTrue(foot.subtract(planted[0]).horizontalDistance() < 0.3, "the foot he pivots on shouldn't slide: "
                    + planted[0] + " then " + foot);
            g.discard();
            pig.discard();
            release.run();
            helper.succeed();
        });
    }
}
