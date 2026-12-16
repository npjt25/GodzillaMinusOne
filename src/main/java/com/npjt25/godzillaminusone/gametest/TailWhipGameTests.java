package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.TailWhip;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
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
     * His tail whip (both of them, to his left and to his right) is the Godzilla -0.0 add-on's tail swipe on his own
     * model: 5.5 s; a whole turn round on the foot he pivots on (from 1.5 s, at the add-on's even pace), the left the
     * right's mirror image, his tail clear of his legs all through it and coming round low enough (within the downwash)
     * to take what's on the ground. His 0.1.0 whips (the legacy ones) are still there as they were: a sweep, not a
     * spin, Minus One's 90 ticks, Minus Zero's 110.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_whip_paths", timeoutTicks = 20)
    public static void tailWhipsAreTheAddOnsTailSwipe(GameTestHelper helper) {
        for (boolean zero : new boolean[] {false, true}) {
            String who = zero ? "Minus Zero" : "Minus One";
            TailWhip.Path right = TailWhip.path(zero, false);
            TailWhip.Path left = TailWhip.path(zero, true);
            helper.assertTrue(right.ticks == 110 && left.ticks == 110, who + "'s swipe should take 110 ticks, was " + right.ticks);
            helper.assertTrue(Math.abs(right.phaseEnd(1) - 1.5) < 0.01 && Math.abs(right.phaseEnd(3) - 4.5) < 0.01,
                    who + ": his turn from 1.5 s to 4.5 s, was " + right.phaseEnd(1) + "-" + right.phaseEnd(3));
            float last = 0.0F;
            double sweepLow = Double.MAX_VALUE;
            for (int t = 0; t <= right.ticks; t++) {
                float turn = right.turn(t);
                helper.assertTrue(Math.abs(left.turn(t) + turn) < 0.01F, who + ": the left swipe should turn him the other way, at " + t);
                helper.assertTrue(turn <= last + 0.01F, who + ": his turn should never go back on itself, at " + t + ": " + last + " then " + turn);
                last = turn;
                for (int j = 0; j < TailWhip.JOINTS; j++) {
                    double[] r = right.joint(t, j);
                    double[] l = left.joint(t, j);
                    double out = Math.sqrt(r[0] * r[0] + r[2] * r[2]);
                    double off = Math.sqrt((r[0] + l[0]) * (r[0] + l[0]) + (r[1] - l[1]) * (r[1] - l[1]) + (r[2] - l[2]) * (r[2] - l[2]));
                    helper.assertTrue(off < 0.06 * out + 0.5,
                            who + ": the left swipe's tail should be the right's mirror image, at " + t + ", joint " + j + ": " + off);
                    if (j >= 2) {
                        helper.assertTrue(out > 12.0, who + ": his tail should stay clear of his legs, joint " + j + " at " + t);
                    }
                }
                double seconds = t / 20.0;
                if (seconds >= right.phaseEnd(2) && seconds <= right.phaseEnd(3)) {
                    for (int j = 2; j < 5; j++) {
                        sweepLow = Math.min(sweepLow, right.joint(t, j)[1] - right.radius(j));
                    }
                }
            }
            helper.assertTrue(Math.abs(right.turn(right.ticks) + 360.0F) < 0.5F, who + ": a whole turn round, was " + right.turn(right.ticks));
            helper.assertTrue(Math.abs(right.turn(0)) < 0.01F && Math.abs(right.turn(30)) < 0.01F, who + ": no turning before 1.5 s");
            helper.assertTrue(sweepLow < Config.TAIL_WHIP_DOWNWASH.get(), who + "'s tail should come round within the downwash of the"
                    + " ground, its underside lowest " + sweepLow);
            // his 0.1.0 whips, unchanged
            TailWhip.Path legacy = TailWhip.path(zero, false, true);
            float min = Float.MAX_VALUE;
            float max = -Float.MAX_VALUE;
            for (int t = 0; t <= legacy.ticks; t++) {
                min = Math.min(min, legacy.turn(t));
                max = Math.max(max, legacy.turn(t));
            }
            helper.assertTrue(legacy.ticks == (zero ? 110 : 90), who + "'s legacy whip should take " + (zero ? 110 : 90) + " ticks, was "
                    + legacy.ticks);
            helper.assertTrue(max - min >= 110.0F && max - min <= 150.0F, who + "'s legacy whip should turn him through 110-150 degrees, was "
                    + (max - min));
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
     * Where his tail swipe's path (the same as its animation) says his tail reaches {@code column} (blocks {@code high} up
     * from {@code at}): the first game tick of the swipe ({@code duration} long, its lead-in aside) its tail sweeps
     * through any of it, while its blows are on; -1 never.
     */
    private static int predictedContact(TailWhip.Path path, Vec3 at, BlockPos column, int high, int duration) {
        // (as the swipe itself goes: each tick, the space the tail swept since the last one, in steps no further apart
        // than its tip is thick; game ticks, its clock at the path's pace)
        Vec3 planted = TailWhip.world(at, 0.0F, 1.0, path.pivot());
        Vec3[] last = null;
        double thinnest = path.radius(TailWhip.JOINTS - 2) * 0.6;
        for (int k = 0; k <= duration; k++) {
            double clock = Mth.clamp(k * path.ticks / (double) duration, 0.0, path.ticks);
            float yaw = path.turn(clock);
            Vec3 o = TailWhip.origin(planted, path.pivot(), yaw, 1.0, at.y);
            Vec3[] now = new Vec3[TailWhip.JOINTS];
            for (int j = 0; j < TailWhip.JOINTS; j++) {
                now[j] = TailWhip.world(o, yaw, 1.0, path.joint(clock, j));
            }
            double seconds = clock / path.ticks * path.seconds;
            if (last != null && seconds > path.phaseEnd(1) && seconds <= path.phaseEnd(3) + 0.35 * (path.phaseEnd(4) - path.phaseEnd(3))) {
                double moved = 0.0;
                for (int j = 0; j < TailWhip.JOINTS; j++) {
                    moved = Math.max(moved, last[j].distanceTo(now[j]));
                }
                int steps = Mth.clamp(Mth.ceil(moved / Math.max(0.75, thinnest)), 1, 10);
                for (int st = 1; st <= steps; st++) {
                    double f = st / (double) steps;
                    for (int i = 0; i < TailWhip.JOINTS - 1; i++) {
                        Vec3 a = last[i].lerp(now[i], f);
                        Vec3 b = last[i + 1].lerp(now[i + 1], f);
                        double r = (i == TailWhip.JOINTS - 2 ? path.radius(i) * 0.8 : path.radius(i)) + 0.35;
                        Vec3 ab = b.subtract(a);
                        for (int y = 0; y < high; y++) {
                            Vec3 p = Vec3.atCenterOf(column.atY((int) at.y + y));
                            double g = Mth.clamp(p.subtract(a).dot(ab) / Math.max(ab.lengthSqr(), 1.0E-6), 0.0, 1.0);
                            if (a.add(ab.scale(g)).distanceTo(p) <= r) {
                                return k;
                            }
                        }
                    }
                }
            }
            last = now;
        }
        return -1;
    }

    /**
     * Up in the open air (nothing but what's put there for it to hit), Minus One's swipe to his right, a whole turn: a
     * column of planks all round him breaks as his tail gets to it (within a few ticks of when its path, the same as
     * its animation, puts the tail there; nothing before it starts to come round); a pig on the ground beside him, out
     * where the tail comes round low over it, is hit once and flung on round the way the tail's going; the foot he
     * pivots on stays where it was, and he ends up facing the way he started.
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
        // columns of planks 16 high, all round him: behind him to his right, to his right, ahead of him, to his left (30
        // blocks out), behind him to his left (24 out: behind him, as it comes round from its windup and as it settles,
        // his tail's up off the ground further out)
        float[] bearings = {150.0F, 100.0F, 25.0F, -60.0F, -150.0F};
        double[] out = {24.0, 30.0, 30.0, 30.0, 24.0};
        int high = 16;
        TailWhip.Path path = TailWhip.path(false, false);
        List<BlockPos> columns = new ArrayList<>();
        int[] predicted = new int[bearings.length];
        for (int i = 0; i < bearings.length; i++) {
            BlockPos c = BlockPos.containing(around(at, 0.0F, bearings[i], out[i]));
            for (int y = 0; y < high; y++) {
                level.setBlock(c.atY((int) at.y + y), Blocks.OAK_PLANKS.defaultBlockState(), 2);
            }
            columns.add(c);
            predicted[i] = predictedContact(path, at, c, high, com.npjt25.godzillaminusone.entity.TailWhip.ticks(false));
            helper.assertTrue(predicted[i] > 0, "his tail should go through the column " + bearings[i] + " degrees round");
        }
        int[] broke = new int[bearings.length];
        java.util.Arrays.fill(broke, -1);
        GodzillaEntity g = spawn(helper, ModEntities.GODZILLA.get(), at);
        Pig pig = EntityType.PIG.create(level);
        // (on the ground beside him, to his right: where the tail comes round low over it, within its downwash)
        Vec3 pigAt = around(at, 0.0F, 100.0F, 18.0);
        pig.moveTo(pigAt.x, at.y, pigAt.z);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        pig.setHealth(1000.0F);
        // (in a hazmat suit: standing this near him, radiation would take its own toll, a point every 2 s)
        pig.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.HAZMAT_HOOD.get()));
        pig.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.HAZMAT_SUIT.get()));
        pig.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.HAZMAT_TROUSERS.get()));
        pig.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.HAZMAT_BOOTS.get()));
        level.addFreshEntity(pig);
        List<BlockPos> spots = new ArrayList<>(columns);
        spots.add(BlockPos.containing(at));
        spots.add(pig.blockPosition());
        long[] started = {-1};
        float[] yaw0 = {0.0F};
        Vec3[] planted = {null};
        Vec3[] flung = {null};
        double[] pigHealth = {Double.NaN};
        int duration = com.npjt25.godzillaminusone.entity.TailWhip.ticks(false);
        helper.onEachTick(() -> {
            if (started[0] < 0) {
                if (!ChunkWaits.notTicking(level, spots).isEmpty()) {
                    return;
                }
                g.setYRot(0.0F);
                g.setYBodyRot(0.0F);
                yaw0[0] = g.yBodyRot;
                planted[0] = TailWhip.world(g.position(), yaw0[0], g.bodyScale(), path.pivot());
                g.startTailWhip(false);
                helper.assertTrue(g.getTailWhip() == 2 && g.tailWhipUnderWay() != null, "his right swipe should be under way");
                helper.assertFalse(g.legacyStyle(GodzillaEntity.STYLE_LEGACY_WHIP), "the add-on's swipe, not his 0.1.0 whip");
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
                    GodzillaMinusOne.LOGGER.info("tail whip test: the column {} degrees round broke at tick {} (its path: {})", bearings[i], t,
                            TailWhip.LEAD_IN + predicted[i]);
                }
            }
            if (whip != null && flung[0] == null && whip.hasStruck(pig)) {
                flung[0] = pig.getDeltaMovement();
                pigHealth[0] = pig.getHealth();
                GodzillaMinusOne.LOGGER.info("tail whip test: the pig hit at tick {}, flung {}", t, flung[0]);
            }
            if (g.isTailWhipping()) {
                helper.assertTrue(t <= TailWhip.LEAD_IN + duration + 2, "his swipe should be over by now");
                return;
            }
            // it's over
            double windupEnd = TailWhip.LEAD_IN + duration * path.phaseEnd(1) / path.seconds;
            for (int i = 0; i < bearings.length; i++) {
                double expected = TailWhip.LEAD_IN + predicted[i];
                helper.assertTrue(broke[i] > windupEnd, "nothing should break before the tail comes round (after tick " + windupEnd
                        + "): the column " + bearings[i] + " degrees round broke at " + broke[i]);
                helper.assertTrue(Math.abs(broke[i] - expected) <= 4.0, "the column " + bearings[i] + " degrees round should break as the"
                        + " tail gets there (tick " + expected + "), broke at " + broke[i]);
            }
            helper.assertTrue(flung[0] != null, "the pig under its way should have been hit");
            // (what his hit comes to through the pig's hazmat suit: armour takes its usual share)
            float damage = CombatRules.getDamageAfterAbsorb((float) (g.getAttributeValue(Attributes.ATTACK_DAMAGE) * TailWhip.DAMAGE_SHARE),
                    (float) pig.getArmorValue(), (float) pig.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            helper.assertTrue(Math.abs(1000.0 - pig.getHealth() - damage) < 0.05 && Math.abs(pigHealth[0] - pig.getHealth()) < 0.01,
                    "hit once (" + damage + "), its health " + pig.getHealth());
            // (his right swipe: his tail comes round from behind him through his right, the way he faced: +z at his right)
            helper.assertTrue(flung[0].z > 0.5 && flung[0].y > 0.0, "flung on round the way the tail's going (and up a little): " + flung[0]);
            float end = yaw0[0] + path.turn(path.ticks);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(g.yBodyRot - end)) < 1.0F, "turned round as the swipe leaves him: " + end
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

    /**
     * Minus Zero's tail strike (the add-on's tail swipe on): the plate at the tip of his tail punches up and lights
     * (1 s, GodzillaEntity.STRIKE_GLOW_TICKS), then his tail swipe comes round as the strike (TailWhip's strike: twice
     * as hard), the plate lit all through it, and dark again once it's over. Minus One has no tail strike.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_strike_swipe", timeoutTicks = 400)
    public static void minusZerosTailStrikeLightsThenSwipes(GameTestHelper helper) {
        int floor = floorY(helper);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5));
        GodzillaEntity g = spawn(helper, com.npjt25.godzillaminusone.registry.ModEntities.GODZILLA_MINUS_ZERO.get(), at);
        helper.assertTrue(g.tailStrikes(), "Minus Zero has the tail strike");
        boolean swipeOn = com.npjt25.godzillaminusone.Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get();
        int glow = GodzillaEntity.STRIKE_GLOW_TICKS;
        int duration = TailWhip.ticks(true);
        long[] started = {-1};
        boolean[] swiped = {false};
        helper.onEachTick(() -> {
            if (started[0] < 0) {
                g.startTailStrike();
                helper.assertTrue(g.isTailGlowing(), "the plate at the tip of his tail should light as his tail strike starts");
                started[0] = helper.getTick();
                return;
            }
            long t = helper.getTick() - started[0];
            if (!swipeOn) {
                helper.succeed(); // (his 0.1.0 tail strike: its own game test)
                return;
            }
            if (t < glow) {
                helper.assertTrue(g.isTailGlowing() && !g.isTailWhipping(), "lit, his tail not yet swung, at tick " + t);
                return;
            }
            if (g.isTailWhipping()) {
                swiped[0] = true;
                helper.assertTrue(g.isStrikeWhip(), "his swipe should be his tail strike's");
                helper.assertTrue(g.isTailGlowing(), "the plate lit through his swipe, at tick " + t);
                helper.assertTrue(t <= glow + TailWhip.LEAD_IN + duration + 3, "his swipe should be over by tick "
                        + (glow + TailWhip.LEAD_IN + duration) + ", tick " + t);
                return;
            }
            if (t <= glow + 1) {
                return; // (the swipe starting)
            }
            helper.assertTrue(swiped[0], "his tail swipe should have come round after the plate lit");
            if (g.isTailGlowing()) {
                helper.assertTrue(t <= glow + TailWhip.LEAD_IN + duration + 6, "the plate should go dark once his swipe's over, tick " + t);
                return;
            }
            g.discard();
            helper.succeed();
        });
    }
}
