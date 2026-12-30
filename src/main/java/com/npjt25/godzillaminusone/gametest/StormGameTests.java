package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.GhidorahWeather;
import com.npjt25.godzillaminusone.entity.KingGhidorahConquest;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStormScript;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.storm.CopperPyramid;
import com.npjt25.godzillaminusone.storm.KingGhidorahStormController;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormDebug;
import com.npjt25.godzillaminusone.storm.StormPhase;
import com.npjt25.godzillaminusone.storm.StormPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * King Ghidorah's storm: his entrance out of it, whether it stays, its lightning, how it follows him, his journeys in it from
 * village to village, what brings him down out of it, his passes over a village, and the commands. All on a floor of stone high
 * up over the tests, with an open sky over it. (What it looks like is for the harness: client.harness.StormScenes.)
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class StormGameTests {
    private static final String FLOOR = "test_floor";
    /** The floor's top (feet): over most land, and low enough for the storm to hang its full height over it. */
    private static final int UP = 120;

    // ------------------------------------------------------------------ where it's played

    /** A floor {@code r} blocks each way round {@code middle} (feet), its chunks running; gone when the test's over. */
    private static final class Ground {
        final ServerLevel level;
        final BlockPos middle;
        private final int r;
        private final List<BlockPos> chunks = new ArrayList<>();
        private boolean laid;
        /** What it's of: bedrock where he fires at it (the floor's thin, and hangs in the sky: with a hole in it he'd be down through that). */
        private Block of = Blocks.STONE;

        Ground(GameTestHelper helper, BlockPos middle, int r) {
            this.level = helper.getLevel();
            this.middle = middle;
            this.r = r;
            int c = (r >> 4) + 1;
            for (int x = -c; x <= c; x++) {
                for (int z = -c; z <= c; z++) {
                    this.level.setChunkForced((middle.getX() >> 4) + x, (middle.getZ() >> 4) + z, true);
                    this.chunks.add(middle.offset(x * 16, 0, z * 16));
                }
            }
            BlockPos room = helper.absolutePos(BlockPos.ZERO);
            MobGriefing.whenOver(helper, () -> {
                if (this.laid) {
                    lay(false);
                }
                ChunkWaits.release(this.level, room, this.chunks);
            });
        }

        /** Whether it's there and running (laid as soon as its chunks are). */
        boolean ready() {
            if (!ChunkWaits.notTicking(this.level, this.chunks).isEmpty()) {
                return false;
            }
            if (!this.laid) {
                this.laid = true;
                lay(true);
            }
            return true;
        }

        private void lay(boolean there) {
            for (BlockPos p : BlockPos.betweenClosed(this.middle.offset(-this.r, -2, -this.r), this.middle.offset(this.r, there ? -1 : 24, this.r))) {
                if (there || !this.level.getBlockState(p).isAir()) {
                    this.level.setBlock(p, (there ? this.of : Blocks.AIR).defaultBlockState(), 2);
                }
            }
        }

        Vec3 feet() {
            return Vec3.atBottomCenterOf(this.middle);
        }
    }

    private static BlockPos middle(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4, 0, 4)).atY(UP);
    }

    /** No King Ghidorah and no storm, before it and after it. */
    private static void clean(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        none(level);
        with(helper, Config.STORM_FORMATION, 15.0);         // (not 25, for what's timed below)
        with(helper, Config.STORM_DISSIPATION, 15.0);
        MobGriefing.whenOver(helper, () -> {
            none(level);
            Destruction.stopBlasts(level);
        });
    }

    private static void none(ServerLevel level) {
        for (KingGhidorahEntity leftover : level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> true)) {
            leftover.discard();
        }
        KingGhidorahConquest.get(level.getServer()).forget();
        KingGhidorahStormController.get(level).clear();
    }

    /** A setting for as long as the test lasts. */
    private static <T> void with(GameTestHelper helper, ForgeConfigSpec.ConfigValue<T> setting, T value) {
        T was = setting.get();
        setting.set(value);
        MobGriefing.whenOver(helper, () -> setting.set(was));
    }

    /** One of him there, himself, no entrance; {@code still}: not to do anything of his own accord. */
    private static KingGhidorahEntity king(ServerLevel level, Vec3 at, boolean still) {
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        king.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        king.setYBodyRot(0.0F);
        king.setYHeadRot(0.0F);
        king.setDigs(false);
        king.setNoAi(still);
        king.enterNow();
        level.addFreshEntity(king);
        return king;
    }

    /** ...with a storm over him, all there. */
    private static Storm storm(ServerLevel level, KingGhidorahEntity king) {
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        Storm s = storms.gather(level, king, king.getX(), king.getZ());
        storms.makeWhole(level, s);
        king.stormScript().makeStormy(false);
        return s;
    }

    private static List<? extends KingGhidorahEntity> kings(ServerLevel level) {
        return level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> !e.isRemoved());
    }

    private static boolean near(double a, double b, double by) {
        return Math.abs(a - b) <= by;
    }

    private static String state(KingGhidorahEntity k) {
        return " (" + k.stormScript().phase() + ", action " + k.getAction() + " at " + k.getActionTicks() + ", at " + k.position() + ", target " + k.getTarget() + ")";
    }

    // ------------------------------------------------------------------ called by a pyramid of copper

    /** Squares of these widths from the bottom up, then {@code posts} single blocks, and a rod: the rod. */
    private static BlockPos pyramid(ServerLevel level, BlockPos foot, Block of, int posts, int... wide) {
        int y = 0;
        for (int w : wide) {
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < w; z++) {
                    level.setBlock(foot.offset(x - (w - 1) / 2, y, z - (w - 1) / 2), of.defaultBlockState(), 2);
                }
            }
            y++;
        }
        for (int i = 0; i < posts; i++) {
            level.setBlock(foot.above(y++), of.defaultBlockState(), 2);
        }
        level.setBlock(foot.above(y), Blocks.LIGHTNING_ROD.defaultBlockState(), 2);
        return foot.above(y);
    }

    /**
     * A copper pyramid with a rod on it, six wide or as in the owner's picture, is known for one; a floor, one of iron, or one with a gap in it, isn't.
     * Twenty seconds after it's finished a storm gathers over it, and he's to land 70 blocks from it.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_pyramid", timeoutTicks = 1200)
    public static void aCopperPyramidWithARodOnItCallsHim(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, middle(helper), 96);
        BlockPos[] rod = {null};
        long[] when = {0L};
        helper.onEachTick(() -> {
            if (rod[0] != null || !ground.ready()) {
                return;
            }
            BlockPos m = ground.middle;
            helper.assertTrue(CopperPyramid.under(level, pyramid(level, m.offset(40, 0, 0), Blocks.CUT_COPPER, 0, 6, 4, 2)), "6, 4 and 2 wide");
            helper.assertTrue(CopperPyramid.under(level, pyramid(level, m.offset(40, 0, 20), Blocks.WAXED_OXIDIZED_COPPER, 0, 6, 5, 4, 3, 2, 1)), "6 down to 1");
            helper.assertTrue(CopperPyramid.under(level, pyramid(level, m.offset(-40, 0, 0), Blocks.COPPER_BLOCK, 2, 7, 5, 3)), "the picture's");
            helper.assertTrue(!CopperPyramid.under(level, pyramid(level, m.offset(-40, 0, 20), Blocks.IRON_BLOCK, 0, 7, 5, 3)), "not of iron");
            helper.assertTrue(!CopperPyramid.under(level, pyramid(level, m.offset(-40, 0, -20), Blocks.COPPER_BLOCK, 1, 7)), "not a floor");
            BlockPos gap = pyramid(level, m.offset(40, 0, -20), Blocks.COPPER_BLOCK, 0, 6, 3);
            level.setBlock(gap.offset(3, -2, 3), Blocks.AIR.defaultBlockState(), 2);
            helper.assertTrue(!CopperPyramid.under(level, gap), "not with its corner gone");
            rod[0] = pyramid(level, m, Blocks.CUT_COPPER, 0, 6, 4, 2);
            when[0] = level.getGameTime();
            helper.assertTrue(CopperPyramid.finished(level, rod[0]), "and he's on his way");
        });
        long[] gathered = {-1L};
        helper.succeedWhen(() -> {
            long since = rod[0] == null ? -1L : level.getGameTime() - when[0];
            if (gathered[0] < 0L && !KingGhidorahStormController.get(level).all().isEmpty()) {
                gathered[0] = since;
            }
            called(helper, level, rod[0], since);
            helper.assertTrue(gathered[0] >= 400L && gathered[0] < 440L, "the storm at twenty seconds, not " + gathered[0]);
        });
    }

    /** With a King Ghidorah about already, 300 blocks off, a pyramid calls him, in his storm, and no other: down he comes 70 blocks from it. */
    @GameTest(template = FLOOR, batch = "gmo_storm_pyramid_existing", timeoutTicks = 2400)
    public static void aCopperPyramidCallsTheKingGhidorahThereIs(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        with(helper, Config.STORM_VILLAGE_TRAVEL, true);
        with(helper, Config.COPPER_PYRAMID_DELAY, 1);
        BlockPos foot = middle(helper).offset(0, 0, 300);
        Ground here = new Ground(helper, middle(helper), 48);
        Ground there = new Ground(helper, foot, 96);
        UUID[] id = {null};
        helper.onEachTick(() -> {
            if (id[0] == null && here.ready() && there.ready()) {
                KingGhidorahEntity k = king(level, here.feet(), false);
                id[0] = k.getUUID();
                storm(level, k);
                helper.assertTrue(CopperPyramid.finished(level, pyramid(level, foot, Blocks.CUT_COPPER, 0, 6, 4, 2)), "it's one");
            }
            helper.assertTrue(kings(level).size() <= 1, "never another of him");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(id[0] != null, "the ground isn't all ticking yet");
            List<? extends KingGhidorahEntity> kings = kings(level);
            helper.assertTrue(kings.size() == 1 && kings.get(0).getUUID().equals(id[0]), "the same King Ghidorah, in the world");
            KingGhidorahEntity k = kings.get(0);
            double off = k.position().subtract(Vec3.atBottomCenterOf(foot)).horizontalDistance();
            helper.assertTrue(!k.isCalled() && !k.stormScript().active() && near(off, 70.0, 12.0), "down 70 blocks from it, not " + off + state(k));
        });
    }

    /** (He's up in the clouds as far as 160 blocks off at first, which may be beyond what's running here: the world there's loaded for him, and he's there then.) */
    private static void called(GameTestHelper helper, ServerLevel level, BlockPos rod, long t) {
        helper.assertTrue(rod != null, "the ground isn't all ticking yet");
        List<? extends KingGhidorahEntity> kings = kings(level);
        helper.assertTrue(kings.isEmpty() || t >= 400L, "not before twenty seconds: " + t);
        helper.assertTrue(kings.size() == 1, "he's to have been called: " + kings.size() + " at " + t);
        KingGhidorahEntity k = kings.get(0);
        Vec3 land = k.stormScript().landsAt();
        double off = Math.hypot(land.x - rod.getX() - 0.5, land.z - rod.getZ() - 0.5);
        Storm s = KingGhidorahStormController.get(level).of(k.getUUID());
        helper.assertTrue(k.inEntrance() && s != null && near(s.x, rod.getX(), 3.0) && near(s.z, rod.getZ(), 3.0), "in his storm, over it" + state(k));
        helper.assertTrue(near(off, 70.0, 1.5), "to land 70 blocks from it, not " + off);
    }

    // ------------------------------------------------------------------ the plan itself: no world to it

    /**
     * It's all there from its first moment, only not solid (so it can't grow out from the middle): solid in fifteen seconds, and
     * gone in fifteen the same way backwards; two bolts a lot, clear of him and of each other, 3 to 20 seconds between lots;
     * its journeys gathering speed and losing it, exactly as far as they're to go.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_plan", timeoutTicks = 20)
    public static void theStormsPlanIsWhatItsSettingsSay(GameTestHelper helper) {
        helper.assertTrue(Config.STORM_FORMATION.getDefault() == 25.0 && Config.STORM_DISSIPATION.getDefault() == 25.0, "25 seconds, unless it's set otherwise");
        helper.assertTrue(StormPlan.gathering(0.0, 300.0) == 0.0 && near(StormPlan.gathering(150.0, 300.0), 0.5, 1.0E-6) && StormPlan.gathering(300.0, 300.0) == 1.0,
                "solid in fifteen seconds");
        for (int t = 0; t <= 300; t += 5) {
            double in = StormPlan.gathering(t, 300.0);
            helper.assertTrue(near(StormPlan.fading(1.0, 300.0 - t, 300.0), in, 1.0E-6), "going should be coming backwards, at " + t);
            helper.assertTrue(near(StormPlan.gathering(StormPlan.unsmooth(in) * 300.0, 300.0), in, 1.0E-3), "and it comes back from where it had got to, at " + t);
        }
        Random random = new Random(5L);
        for (int i = 0; i < 2000; i++) {
            double x = (random.nextDouble() - 0.5) * 120.0;
            double z = (random.nextDouble() - 0.5) * 120.0;
            double[][] at = StormPlan.strikes(random::nextDouble, 2, 200.0, x, z, 15.0, 10.0);
            helper.assertTrue(at.length == 2, "two bolts, not " + at.length);
            for (double[] p : at) {
                helper.assertTrue(Math.hypot(p[0], p[1]) <= 200.001 && Math.hypot(p[0] - x, p[1] - z) >= 14.999, "within 200 blocks, 15 clear of him");
            }
            helper.assertTrue(Math.hypot(at[0][0] - at[1][0], at[0][1] - at[1][1]) >= 9.999, "10 blocks apart");
            int next = StormPlan.nextLightning(random.nextDouble(), 60, 400);
            helper.assertTrue(next >= 60 && next <= 400, "3 to 20 seconds, not " + next + " ticks");
        }
        StormPlan.Trip trip = new StormPlan.Trip(10.0, 20.0, 10.0, 620.0, 25.0, 4.0, 4.0);
        helper.assertTrue(near(trip.seconds(), 28.0, 1.0E-6), "600 blocks at 25 a second, 4 s to get up to it and 4 to stop: 28 s, not " + trip.seconds());
        helper.assertTrue(near(trip.along(0.0), 0.0, 1.0E-9) && near(trip.along(trip.seconds()), 600.0, 1.0E-6), "from there to there");
        double last = 0.0;
        for (double t = 0.05; t <= trip.seconds(); t += 0.05) {
            double v = (trip.along(t) - trip.along(t - 0.05)) / 0.05;
            helper.assertTrue(v >= -1.0E-6 && v <= 25.001 && Math.abs(v - last) < 0.7, "never faster than its speed, nor all at once: " + v + " after " + last);
            last = v;
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ his entrance

    /**
     * Out of his egg: he isn't there to be seen. A storm gathers over where he was put, its full size from the first; he's up in
     * it, unhurt by anything, going for nobody. After 22 seconds he comes down through it, evenly, and lands, once, 40 to 70
     * blocks off, at 30; is up off his knees at 33; roars, with six bolts of lightning, two at a time; and at 38 he's himself. The
     * world's own weather is as it was. Saved half way through, he goes on from there.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_entrance", timeoutTicks = 1400)
    public static void kingGhidorahComesDownOutOfTheStormThatGathersWithHim(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_ENTRANCE, true);
        with(helper, Config.STORM_PERSISTENT, true);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        Vec3[] last = new Vec3[1];
        long[] began = {-1L};
        int[] bolts = new int[3];
        boolean[] weather = {level.isRaining(), level.isThundering()};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (!ground.ready()) {
                    return;
                }
                Player player = helper.makeMockPlayer();
                ItemStack egg = new ItemStack(ModItems.KING_GHIDORAH_SPAWN_EGG.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, egg);
                BlockPos on = ground.middle.below();
                egg.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(ground.feet(), Direction.UP, on, false)));
                List<? extends KingGhidorahEntity> all = kings(level);
                helper.assertTrue(all.size() == 1, "one King Ghidorah out of one egg, not " + all.size());
                king[0] = all.get(0);
                king[0].setDigs(false);
                bolts[2] = storms.struck() - 2 * storms.lots();
                return;
            }
            KingGhidorahEntity k = king[0];
            ChunkWaits.notTicking(level, List.of(k.blockPosition()));     // (he starts beyond the ground: these ticks are too quick for his chunk)
            KingGhidorahStormScript script = k.stormScript();
            if (began[0] < 0L) {
                helper.assertTrue(script.heldBack() || script.entering(), "till it begins he shouldn't be there to be seen" + state(k));
                if (!script.entering()) {
                    return;
                }
                began[0] = level.getGameTime() - k.getActionTicks();
            }
            int t = (int) (level.getGameTime() - began[0]);
            Storm s = storms.of(k.getUUID());
            helper.assertTrue(s != null && storms.all().size() == 1, "one storm, his: " + storms.all().size());
            if (script.entering()) {
                helper.assertTrue(near(s.radius, Config.STORM_RADIUS.get(), 1.0E-9) && Math.hypot(s.x - ground.feet().x, s.z - ground.feet().z) < 1.0,
                        "its full size, over where he was put, all along: radius " + s.radius + " at " + s.x + ", " + s.z);
                helper.assertTrue(k.getTarget() == null, "he goes for nobody" + state(k));
                helper.assertTrue(k.getActionTicks() == t, "it shouldn't begin again" + state(k));
                if (t < 440) {
                    helper.assertTrue(script.hidden() && k.getY() >= s.base, "he's up in it" + state(k));
                }
                if (last[0] != null && t > 440 && t <= 600) {
                    Vec3 by = k.position().subtract(last[0]);
                    helper.assertTrue(by.y <= 1.0E-6 && by.length() < 4.0, "down, evenly: " + by + " in a tick, " + t + " in");
                }
                last[0] = k.position();
            }
            if (t == 5) {
                helper.assertTrue(s.opacity(level.getGameTime()) < 0.02, "hardly there yet");
                helper.assertTrue(near(s.base, UP + Config.KING_GHIDORAH_MAX_FLIGHT.get(), 3.0), "as high as he flies: " + s.base);
            } else if (t == 100 || t == 500 || t == 620) {
                float health = k.getHealth();
                k.hurt(level.damageSources().generic(), 500.0F);
                helper.assertTrue(k.getHealth() == health, "nothing hurts him yet, at " + t);
            } else if (t == 150) {
                helper.assertTrue(near(s.opacity(level.getGameTime()) / s.most, 0.5, 0.03), "half solid half way: " + s.opacity(level.getGameTime()));
            } else if (t == 301) {
                helper.assertTrue(s.isWhole(level.getGameTime()), "solid after fifteen seconds");
            } else if (t == 480) {
                // saved, and loaded: on from there
                CompoundTag tag = k.saveWithoutId(new CompoundTag());
                KingGhidorahEntity again = ModEntities.KING_GHIDORAH.get().create(level);
                again.load(tag);
                helper.assertTrue(again.stormScript().entering() && near(again.getActionTicks(), t, 1.0) && again.stormScript().landsAt().equals(script.landsAt()),
                        "loaded, he should be where he'd got to" + state(again));
                Storm copy = Storm.read((CompoundTag) storms.save(new CompoundTag()).getList("Storms", Tag.TAG_COMPOUND).get(0));
                helper.assertTrue(copy.write(true).equals(s.write(true)), "and so should his storm");
            } else if (t == 598) {
                helper.assertTrue(script.landings() == 0, "not down yet");
            } else if (t == 602) {
                Vec3 off = k.position().subtract(ground.feet());
                helper.assertTrue(script.landings() == 1 && near(k.getY(), UP, 0.01), "down, on the ground, at 30 seconds" + state(k));
                helper.assertTrue(off.horizontalDistance() > 39.0 && off.horizontalDistance() < 71.0, "40 to 70 blocks off, not " + off.horizontalDistance());
            } else if (t == 655) {
                bolts[0] = storms.struck() - 2 * storms.lots();
            }
            if (t < 640) {
                bolts[1] = storms.lots();
            }
            if (!script.entering()) {
                helper.assertTrue(near(t, 760, 2.0), "himself at 38 seconds, not " + t + " ticks");
                helper.assertTrue(script.landings() == 1, "down once, not " + script.landings());
                helper.assertTrue(storms.struck() - 2 * storms.lots() - bolts[0] == 6, "six bolts as he roared, two at a time, not "
                        + (storms.struck() - 2 * storms.lots() - bolts[0]));
                helper.assertTrue(storms.lots() == bolts[1], "and none at random meanwhile");
                helper.assertTrue(!s.isGoing() && script.isStormy() && !k.isNoGravity() && !k.isFlying() && !k.isNoAi(), "his storm stays, and he's on his feet" + state(k));
                helper.assertTrue(level.isRaining() == weather[0] && level.isThundering() == weather[1] && !GhidorahWeather.active(level), "the world's weather's left alone");
                CompoundTag tag = k.saveWithoutId(new CompoundTag());
                helper.assertTrue(tag.getBoolean("EntranceDone") && !tag.getCompound("Storm").contains("Action"), "loaded again, he doesn't come in again");
                none(level);
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ whether it stays

    /**
     * enablePersistentKingGhidorahStorm off: his entrance is all there, and when he's done with it the storm fades away in fifteen
     * seconds, evenly, where it is, and doesn't come back. Put on, one gathers over him, without his entrance over again; off
     * again, it goes.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_stays", timeoutTicks = 2400)
    public static void theStormGoesAfterHisEntranceUnlessItsToStay(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, false);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        int[] stage = {0};
        long[] since = {0L};
        double[] solid = {1.0};
        UUID[] first = new UUID[1];
        int[] landings = {0};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = king(level, ground.feet(), false);
                    king[0].stormScript().startEntrance(level, ground.feet());
                    String no = king[0].stormScript().jump(level, StormPhase.ENTRANCE_ROAR, ground.feet());
                    helper.assertTrue(no == null, "straight to his roar: " + no);
                    first[0] = storms.of(king[0].getUUID()).id;
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            long now = level.getGameTime();
            Storm s = storms.of(k.getUUID());
            helper.assertTrue(storms.all().size() <= 1, "never two of them");
            switch (stage[0]) {
                case 0 -> {
                    if (k.stormScript().entering()) {
                        helper.assertTrue(s != null && !s.isGoing(), "it's there till he's done, whatever the setting");
                        return;
                    }
                    k.setNoAi(true);
                    landings[0] = k.stormScript().landings();
                    stage[0] = 1;
                    since[0] = now;
                }
                case 1 -> {
                    if (s == null) {
                        helper.assertTrue(near(now - since[0], 300, 4), "gone in fifteen seconds, not " + (now - since[0]) + " ticks");
                        stage[0] = 2;
                        since[0] = now;
                        return;
                    }
                    helper.assertTrue(s.isGoing() || now - since[0] < 3, "it should be going");
                    double is = s.opacity(now);
                    helper.assertTrue(is <= solid[0] + 1.0E-9 && solid[0] - is < 0.01, "evenly: " + solid[0] + " to " + is);
                    solid[0] = is;
                }
                case 2 -> {
                    helper.assertTrue(s == null, "it doesn't come back by itself");
                    if (now - since[0] > 60) {
                        Config.STORM_PERSISTENT.set(true);
                        stage[0] = 3;
                        since[0] = now;
                    }
                }
                case 3 -> {
                    if (s != null) {
                        helper.assertTrue(now - since[0] <= 22 && s.opacity(now) < 0.05 && !s.id.equals(first[0]), "on: another begins to gather, " + (now - since[0]) + " ticks later");
                        stage[0] = 4;
                        since[0] = now;
                    } else {
                        helper.assertTrue(now - since[0] < 40, "on, one should gather over him");
                    }
                }
                case 4 -> {
                    helper.assertTrue(s != null && k.stormScript().landings() == landings[0] && !k.stormScript().active(), "no entrance over again" + state(k));
                    if (now - since[0] > 300) {
                        helper.assertTrue(s.isWhole(now), "all there in fifteen seconds");
                        Config.STORM_PERSISTENT.set(false);
                        stage[0] = 5;
                        since[0] = now;
                    }
                }
                default -> {
                    if (s == null) {
                        helper.assertTrue(near(now - since[0], 300, 4), "off: gone in fifteen seconds, not " + (now - since[0]) + " ticks");
                        none(level);
                        helper.succeed();
                    }
                }
            }
        });
    }

    /** Its setting put off while he's out of the world with his chunk, nobody near: it goes all the same. On, it waits for him. */
    @GameTest(template = FLOOR, batch = "gmo_storm_unloaded", timeoutTicks = 400)
    public static void theStormGoesWhenItsNotToStayThoughHeIsntLoaded(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        Vec3 here = Vec3.atBottomCenterOf(middle(helper));
        Vec3 away = here.add(20000.0, 0.0, 0.0);
        UUID unloaded = UUID.randomUUID();
        KingGhidorahEntity king = king(level, here, true);
        storms.gather(level, king, king.getX(), king.getZ());
        long from = level.getGameTime();
        helper.onEachTick(() -> {
            long t = level.getGameTime() - from;
            if (t == 5) {
                storms.handOver(king.getUUID(), unloaded);      // (whose it is now isn't in any chunk that's running)
                storms.of(unloaded).lastSeen = away;
                king.discard();
            } else if (t > 5 && t < 100) {
                helper.assertTrue(storms.of(unloaded) != null && !storms.of(unloaded).isGoing(), "to stay, it waits for him");
            } else if (t == 100) {
                Config.STORM_PERSISTENT.set(false);
            } else if (t > 105) {
                helper.assertTrue(storms.of(unloaded) == null || storms.of(unloaded).isGoing(), "not to stay, it goes without him");
                none(level);
                helper.succeed();
            }
        });
    }

    /**
     * He's only ever the one storm; it goes, in fifteen seconds and not at once, when he's taken out of the world, and when he
     * dies. (His chunk being put away is neither: it's still his.) Had over again, his entrance has a new one.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_goes", timeoutTicks = 1600)
    public static void theStormGoesWithHimAndHeHasOnlyTheOne(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        Storm[] its = new Storm[1];
        int[] stage = {0};
        long[] since = {0L};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            switch (stage[0]) {
                case 0 -> {
                    if (!ground.ready()) {
                        return;
                    }
                    king[0] = king(level, ground.feet(), true);
                    its[0] = storm(level, king[0]);
                    helper.assertTrue(storms.gather(level, king[0], 0.0, 0.0) == its[0] && storms.all().size() == 1, "asked for again, it's the one he has");
                    king[0].stormScript().replay(level, ground.feet());
                    helper.assertTrue(storms.all().size() == 1 && storms.of(king[0].getUUID()) != its[0] && storms.of(king[0].getUUID()).opacity(now) == 0.0,
                            "his entrance over again: a new one, from nothing, the old one gone");
                    its[0] = storms.of(king[0].getUUID());
                    storms.makeWhole(level, its[0]);
                    stage[0] = 1;
                    since[0] = now;
                }
                case 1 -> {
                    if (now - since[0] == 10) {
                        king[0].discard();
                    } else if (now - since[0] > 14) {
                        helper.assertTrue(its[0].isGoing() && storms.all().contains(its[0]) && its[0].opacity(now) > 0.8, "taken out of the world: it's going, not gone");
                        stage[0] = 2;
                    }
                }
                case 2 -> {
                    if (storms.all().isEmpty()) {
                        helper.assertTrue(near(now - since[0], 311, 5), "gone fifteen seconds after him, not " + (now - since[0] - 10) + " ticks");
                        king[0] = king(level, ground.feet(), true);
                        its[0] = storm(level, king[0]);
                        king[0].hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                        helper.assertTrue(king[0].isDeadOrDying(), "dead");
                        stage[0] = 3;
                        since[0] = now;
                    }
                }
                default -> {
                    if (now - since[0] == 4) {
                        helper.assertTrue(its[0].isGoing() && its[0].opacity(now) > 0.9, "dead: it's going, not gone");
                    }
                    if (storms.all().isEmpty()) {
                        helper.assertTrue(near(now - since[0], 301, 5), "gone fifteen seconds after his death, not " + (now - since[0]) + " ticks");
                        none(level);
                        helper.succeed();
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------------ over him

    /**
     * It follows him, smoothly, never far behind, and is over him again soon after he stops. Its lightning comes by itself, two
     * bolts at a time; it hurts what it strikes, but never him, and sets nothing alight.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_follows", timeoutTicks = 1700)
    public static void theStormFollowsHimAndItsLightningSparesHim(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        Storm[] its = new Storm[1];
        long[] began = {0L};
        int[] before = new int[2];
        double[] was = new double[4];
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = king(level, ground.feet().add(-60.0, 0.0, 0.0), true);
                    its[0] = storm(level, king[0]);
                    began[0] = now;
                    before[0] = storms.lots();
                    before[1] = storms.struck();
                    was[0] = its[0].x;
                    was[1] = its[0].z;
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            Storm s = its[0];
            int t = (int) (now - began[0]);
            double vx = s.x - was[0];
            double vz = s.z - was[1];
            helper.assertTrue(t < 2 || Math.hypot(vx - was[2], vz - was[3]) < 0.12, "never a jerk: " + was[2] + " to " + vx + " in a tick, " + t + " in");
            was[0] = s.x;
            was[1] = s.z;
            was[2] = vx;
            was[3] = vz;
            double off = Math.hypot(s.x - k.getX(), s.z - k.getZ());
            if (t <= 240) {
                k.setPos(k.getX() + 0.5, k.getY(), k.getZ());
                helper.assertTrue(off < 40.0, "never far behind him: " + off);
                helper.assertTrue(t < 200 || off > 20.0, "drifting after him, not fixed to him: " + off);
            } else if (t == 480) {
                helper.assertTrue(off < 1.5, "over him again: " + off + " off");
                float health = k.getHealth();
                Cow cow = EntityType.COW.create(level);
                cow.moveTo(ground.feet().add(0.0, 0.0, 60.0));
                cow.setNoAi(true);
                level.addFreshEntity(cow);
                storms.strikeAt(level, s, k.getX(), k.getZ(), now);
                storms.strikeAt(level, s, cow.getX(), cow.getZ(), now);
                before[1] += 2;
                helper.assertTrue(k.getHealth() == health, "his own lightning doesn't hurt him");
                helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "it does a cow");
                helper.assertTrue(!level.getBlockState(cow.blockPosition()).is(Blocks.FIRE), "and starts no fires");
                cow.discard();
            } else if (t >= 1300 && s.strikes.isEmpty()) {
                int lots = storms.lots() - before[0];
                helper.assertTrue(lots >= 3 && lots <= 22, "every 3 to 20 seconds: " + lots + " times in 65");
                helper.assertTrue(storms.struck() - before[1] == 2 * lots, "two bolts each: " + (storms.struck() - before[1]) + " in " + lots);
                none(level);
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ village to village

    /**
     * A village 480 blocks off, nobody near: he turns to it, crouches, goes up into his storm, and it goes there with him in it,
     * gathering speed and losing it, no faster than it's to; he's in the world or carried in the storm, never both. Over the
     * village it stops, two bolts strike by it, and five seconds later down he comes, lands by it, and sets about it.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_travels", timeoutTicks = 4000)
    public static void heTravelsFromVillageToVillageInsideHisStorm(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        with(helper, Config.STORM_VILLAGE_TRAVEL, true);
        Ground here = new Ground(helper, middle(helper), 48);
        BlockPos village = middle(helper).offset(0, 0, 480);
        Ground there = new Ground(helper, village, 80);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        UUID[] id = new UUID[1];
        Storm[] its = new Storm[1];
        double[] fast = {0.0, 0.0, 0.0};
        long[] when = new long[4];      // (left, set off, arrived, on the ground)
        int[] struck = {0, 0};
        boolean[] carried = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (id[0] == null) {
                if (here.ready() && there.ready()) {
                    level.setBlock(village, Blocks.BELL.defaultBlockState(), 3);
                    KingGhidorahEntity k = king(level, here.feet(), false);
                    id[0] = k.getUUID();
                    its[0] = storm(level, k);
                    k.seekVillage(village);
                    when[0] = now;
                }
                return;
            }
            Storm s = its[0];
            List<? extends KingGhidorahEntity> all = kings(level);
            helper.assertTrue(all.size() + (s.carried != null ? 1 : 0) == 1, "one of him, there or in it: " + all.size() + ", carried " + (s.carried != null));
            helper.assertTrue(storms.all().size() == 1 && !s.isGoing(), "the same storm all the way");
            KingGhidorahEntity k = all.isEmpty() ? null : all.get(0);
            if (k != null) {
                k.setDigs(false);
                helper.assertTrue(k.getUUID().equals(id[0]), "and the same King Ghidorah");
            }
            String at = "; the storm at " + s.x + ", " + s.z + ", " + (now - when[0]) + " ticks in" + (k == null ? ", carried" : state(k) + "; " + k.conquestState());
            carried[0] |= s.carried != null;
            if (s.trip != null) {
                if (when[1] == 0L) {
                    when[1] = now;
                }
                double v = Math.hypot(s.vx, s.vz) * 20.0;
                helper.assertTrue(Math.abs(v - fast[1]) < 1.0, "gathering speed, not all at once: " + fast[1] + " to " + v);
                fast[1] = v;
                fast[0] = Math.max(fast[0], v);
            } else if (when[1] > 0L && when[2] == 0L && k != null && k.getAction() == KingGhidorahEntity.ACTION_STORM_ARRIVE) {
                when[2] = now;
                struck[0] = storms.struck() + s.strikes.size() - 2 * storms.lots();     // (a lot's second bolt may yet be on its way)
                helper.assertTrue(Math.hypot(s.x - village.getX() - 0.5, s.z - village.getZ() - 0.5) < 1.0, "right over the village" + at);
                helper.assertTrue(k.stormScript().hidden(), "he waits up there" + at);
            }
            if (when[2] > 0L && now - when[2] == 98) {
                helper.assertTrue(k != null && k.stormScript().hidden() && storms.struck() + s.strikes.size() - 2 * storms.lots() - struck[0] == 2, "two bolts by the village first" + at);
            }
            if (when[2] > 0L && when[3] == 0L && k != null && !k.stormScript().active()) {
                when[3] = now;
                double off = k.position().subtract(there.feet()).horizontalDistance();
                helper.assertTrue(off > 20.0 && off < 64.0 && near(k.getY(), UP, 1.0) && k.atVillage(), "down by the village, at it" + at);
                helper.assertTrue(carried[0], "carried in it on the way, nobody being near");
                helper.assertTrue(fast[0] > 22.0 && fast[0] < 25.5, "25 blocks a second at its fastest, not " + fast[0]);
                double trip = (when[2] - when[1]) / 20.0;
                helper.assertTrue(near(trip, (480.0 + 100.0) / 25.0, 4.0), "480 blocks in about 23 seconds, not " + trip);
                helper.assertTrue(when[1] - when[0] >= 258 && when[1] - when[0] < 330, "13 seconds to turn, crouch and be up in it (if he sets off at once), not " + (when[1] - when[0]) / 20.0);
                GodzillaMinusOne.LOGGER.info("storm test: left {} ticks, on its way {} s, {} b/s at the most, down {} blocks from the village", when[1] - when[0], trip, fast[0], off);
                level.setBlock(village, Blocks.AIR.defaultBlockState(), 3);
                none(level);
                helper.succeed();
            }
            helper.assertTrue(now - when[0] < 2600L, "he should be there by now" + at);
        });
    }

    /** Struck, on his way up into it: he comes down again to fight whoever it was, his storm staying where it is over him. */
    @GameTest(template = FLOOR, batch = "gmo_storm_combat", timeoutTicks = 1800)
    public static void somethingToFightBringsHimDownOutOfIt(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        with(helper, Config.STORM_VILLAGE_TRAVEL, true);
        with(helper, Config.STORM_TRAVEL_CANCELS, true);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        IronGolem[] golem = new IronGolem[1];
        Storm[] its = new Storm[1];
        long[] when = new long[2];
        boolean[] plunged = {false};
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = king(level, ground.feet(), false);
                    its[0] = storm(level, king[0]);
                    golem[0] = EntityType.IRON_GOLEM.create(level);
                    golem[0].moveTo(ground.feet().add(12.0, 0.0, -8.0));       // (he lands up to 75 blocks from it: on the floor, wherever that is)
                    golem[0].setNoAi(true);
                    golem[0].setInvulnerable(true);
                    king[0].seekVillage(ground.middle.offset(0, 0, 900));
                    when[0] = now;
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            helper.assertTrue(!k.isRemoved() && its[0].carried == null, "he shouldn't have gone" + state(k));
            if (when[1] == 0L) {
                if (k.getAction() == KingGhidorahEntity.ACTION_STORM_DEPART && k.getActionTicks() >= 235) {
                    level.addFreshEntity(golem[0]);
                    // (a tank's shell: what a golem does with its fists is nothing to him)
                    helper.assertTrue(k.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, golem[0]), 20.0F), "it should hurt him" + state(k));
                    when[1] = now;
                }
                helper.assertTrue(now - when[0] < 600L, "he should have left by now" + state(k));
                return;
            }
            plunged[0] |= k.getAction() == KingGhidorahEntity.ACTION_STORM_PLUNGE;
            if (now - when[1] > 5) {
                helper.assertTrue(k.getAction() != KingGhidorahEntity.ACTION_STORM_DEPART && k.getAction() != KingGhidorahEntity.ACTION_STORM_TRAVEL,
                        "he should have broken it off" + state(k));
            }
            if (!k.isFlying() && !k.stormScript().active()) {
                helper.assertTrue(plunged[0], "down out of the clouds in a hurry");
                helper.assertTrue(near(k.getY(), UP, 2.0) && now - when[1] < 260, "on the ground within a few seconds, " + (now - when[1]) + " ticks" + state(k));
                helper.assertTrue(storms.of(k.getUUID()) == its[0] && !its[0].isGoing() && its[0].trip == null, "his storm's still there, over him");
                golem[0].discard();
                none(level);
                helper.succeed();
            }
            helper.assertTrue(now - when[1] < 600L, "he should be down by now" + state(k));
        });
    }

    // ------------------------------------------------------------------ over the village

    /**
     * At a village: up he goes, round it, below the clouds and in plain sight, and in over it twice, his golden beams bringing its
     * houses down; then he lands and goes on with it on foot.
     */
    @GameTest(template = FLOOR, batch = "gmo_storm_raid", timeoutTicks = 4000)
    public static void hePassesOverTheVillageWithHisBeams(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        with(helper, Config.VILLAGE_AERIAL_PASSES, 2);
        Ground ground = new Ground(helper, middle(helper), 170);
        ground.of = Blocks.BEDROCK;
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        Storm[] its = new Storm[1];
        long[] when = new long[3];
        double[] high = {0.0, 1000.0};
        int[] walls = new int[3];
        helper.onEachTick(() -> {
            long now = level.getGameTime();
            if (king[0] == null) {
                if (ground.ready()) {
                    for (int i = 0; i < 9; i++) {
                        house(level, ground.middle.offset((i % 3 - 1) * 26 - 4, 0, (i / 3 - 1) * 26 - 4));
                    }
                    walls[0] = planks(level, ground.middle);
                    king[0] = king(level, ground.feet().add(-60.0, 0.0, 0.0), false);
                    its[0] = storm(level, king[0]);
                    king[0].seekVillage(ground.middle);
                    when[0] = now;
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            String at = state(k) + "; " + k.conquestState() + "; " + k.flightState() + ", passes " + k.passesMade() + ", " + (now - when[0]) + " ticks in";
            if (when[1] == 0L) {
                if (k.atVillage() && !k.isBusy() && !k.isFlying() && k.raidNow(level)) {
                    when[1] = now;
                    walls[1] = planks(level, ground.middle);
                }
                helper.assertTrue(now - when[0] < 900L, "he should be at the village by now" + at);
                return;
            }
            if (k.isRaiding()) {
                high[0] = Math.max(high[0], k.getY());
                helper.assertTrue(!k.stormScript().hidden() && k.getY() + KingGhidorahStormScript.FLIES_TALL < its[0].base, "in plain sight, clear of the clouds" + at);
                helper.assertTrue(k.getY() >= UP - 0.5, "over the ground" + at);
            } else if (!k.isFlying()) {
                walls[2] = planks(level, ground.middle);
                GodzillaMinusOne.LOGGER.info("storm test: {} passes in {} ticks, {} blocks up at the most; of {} blocks of the village {} stood before them and {} after",
                        k.passesMade(), now - when[1], high[0] - UP, walls[0], walls[1], walls[2]);
                helper.assertTrue(k.passesMade() == 2, "twice over it" + at);
                helper.assertTrue(high[0] > UP + 20.0, "well up in the air: " + (high[0] - UP));
                helper.assertTrue(walls[2] < walls[1] * 0.8, "bringing its houses down: " + walls[1] + " blocks of them before, " + walls[2] + " after");
                helper.assertTrue(k.isConquering() || !k.razedVillages().isEmpty(), "and on with it on foot" + at);
                none(level);
                helper.succeed();
                return;
            }
            helper.assertTrue(now - when[1] < 2600L, "he should be done with it by now" + at);
        });
    }

    private static void house(ServerLevel level, BlockPos corner) {
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(8, 6, 8))) {
            int x = p.getX() - corner.getX();
            int y = p.getY() - corner.getY();
            int z = p.getZ() - corner.getZ();
            if (x == 0 || x == 8 || z == 0 || z == 8 || y == 6) {
                level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            }
        }
    }

    private static int planks(ServerLevel level, BlockPos middle) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-40, 0, -40), middle.offset(40, 8, 40))) {
            n += level.getBlockState(p).is(Blocks.SPRUCE_PLANKS) ? 1 : 0;
        }
        return n;
    }

    // ------------------------------------------------------------------ by hand

    /** /godzilla ghidorah ...: every one of them does what it says; and for operators only. */
    @GameTest(template = FLOOR, batch = "gmo_storm_commands", timeoutTicks = 1200)
    public static void theStormCommandsDoWhatTheySay(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.STORM_PERSISTENT, true);
        with(helper, Config.STORM_VILLAGE_TRAVEL, true);
        Ground ground = new Ground(helper, middle(helper), 96);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        Villager[] villager = new Villager[1];
        int[] step = {0};
        helper.onEachTick(() -> {
            if (!ground.ready()) {
                return;
            }
            if (step[0]++ == 0) {
                say(helper, ground, "storm start", 0);
                say(helper, ground, "lightning", 0);
                helper.assertTrue(level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput()
                        .withPermission(0).withLevel(level).withPosition(ground.feet()), "godzilla ghidorah entrance") == 0 && kings(level).isEmpty(), "operators only");
                say(helper, ground, "entrance", 1);
                return;
            }
            List<? extends KingGhidorahEntity> all = kings(level);
            helper.assertTrue(all.size() == 1, "one King Ghidorah, not " + all.size());
            KingGhidorahEntity k = all.get(0);
            k.setDigs(false);
            KingGhidorahStormScript script = k.stormScript();
            if (step[0] == 2) {
                helper.assertTrue(script.entering() && storms.all().size() == 1 && !tag(k).getBoolean("Held"), "entrance: he's on his way" + state(k));
                say(helper, ground, "entrance", 0);
            } else if (step[0] == 12) {
                UUID was = storms.of(k.getUUID()).id;
                say(helper, ground, "replay", 1);
                helper.assertTrue(script.entering() && k.getActionTicks() == 0 && storms.all().size() == 1 && !storms.of(k.getUUID()).id.equals(was), "replay: from the start" + state(k));
                for (StormPhase phase : List.of(StormPhase.STORM_HOLD, StormPhase.CLOUD_DESCENT, StormPhase.LANDING_PREPARATION, StormPhase.LANDING_RECOVERY)) {
                    say(helper, ground, "phase " + phase.name().toLowerCase(java.util.Locale.ROOT), 1);
                    helper.assertTrue(script.phase() == phase || phase == StormPhase.CLOUD_DESCENT && script.phase() == StormPhase.STORM_HOLD,
                            "phase " + phase + ": not " + script.phase());
                }
                say(helper, ground, "phase nonsense", 0);
                say(helper, ground, "phase battle_stance", 1);
            } else if (step[0] == 20) {
                helper.assertTrue(!script.active(), "he's himself" + state(k));
                k.setNoAi(true);
                int lots = storms.lots();
                say(helper, ground, "lightning", 1);
                helper.assertTrue(storms.lots() == lots + 1, "lightning");
                List<String> lines = StormDebug.lines(level, ground.feet());
                for (String has : List.of("Encounter:", "Storm:", "Flight:", "Centre:", "radius", "Opacity:", "Altitude:", "Maximum flying height:", "Speed:",
                        "Destination:", "Next lightning:", "Animation:", "Persistent storm: on")) {
                    helper.assertTrue(lines.stream().anyMatch(l -> l.contains(has)), "debug: no '" + has + "' in " + lines);
                }
                say(helper, ground, "debug", 1);
                say(helper, ground, "storm fadeout", 1);
                helper.assertTrue(storms.of(k.getUUID()).isGoing(), "fadeout: going");
            } else if (step[0] == 60) {
                helper.assertTrue(storms.of(k.getUUID()).isGoing(), "and it doesn't come back by itself");
                say(helper, ground, "storm stop", 1);
                helper.assertTrue(storms.all().isEmpty(), "stop: gone at once");
                say(helper, ground, "storm start", 1);
                helper.assertTrue(storms.of(k.getUUID()).isWhole(level.getGameTime()), "start: there at once");
                say(helper, ground, "storm fadein", 1);
                helper.assertTrue(storms.all().size() == 1 && storms.of(k.getUUID()).opacity(level.getGameTime()) == 0.0, "fadein: from nothing");
                say(helper, ground, "storm persistent false", 1);
                helper.assertTrue(!Config.STORM_PERSISTENT.get(), "persistent false");
                say(helper, ground, "storm start", 0);
            } else if (step[0] == 64) {
                helper.assertTrue(storms.of(k.getUUID()) == null || storms.of(k.getUUID()).isGoing(), "not to stay: it goes");
                say(helper, ground, "storm persistent true", 1);
                helper.assertTrue(Config.STORM_PERSISTENT.get(), "persistent true");
                villager[0] = EntityType.VILLAGER.create(level);
                villager[0].moveTo(ground.feet());
                villager[0].setNoAi(true);
                villager[0].setInvulnerable(true);
                level.addFreshEntity(villager[0]);
            } else if (step[0] == 70) {
                k.setNoAi(false);
                k.setPos(ground.feet().add(60.0, 0.0, 0.0));
                say(helper, ground, "village search", 1);
                helper.assertTrue(!k.isConquering(), "search: only looking");
                say(helper, ground, "village attack", 1);
                helper.assertTrue(k.isConquering(), "attack: he's after it");
                say(helper, ground, "phase village_arrival", 1);
                helper.assertTrue(script.phase() == StormPhase.VILLAGE_ARRIVAL, "over a village: " + script.phase());
                k.discard();
                villager[0].discard();
                none(level);
                helper.succeed();
            }
        });
    }

    /** Risen out of Ghidorah: he stands, he roars, and only when he's done do the clouds begin, from nothing. */
    @GameTest(template = FLOOR, batch = "gmo_storm_risen", timeoutTicks = 700)
    public static void risenHeRoarsAndThenHisStormGathers(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, middle(helper), 48);
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        boolean[] roaring = {false};
        long[] since = {0L};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = king(level, ground.feet(), true);
                    king[0].stormScript().rise();
                    since[0] = level.getGameTime();
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            int action = k.getAction();
            Storm s = storms.of(k.getUUID());
            boolean roars = action == KingGhidorahEntity.ACTION_ROAR || action == KingGhidorahEntity.ACTION_ROAR_2;
            if (roars && !roaring[0]) {
                roaring[0] = true;
                helper.assertTrue(level.getGameTime() - since[0] >= 10, "not the moment he's up");
            }
            if (s != null) {
                helper.assertTrue(roaring[0] && !roars, "his storm should wait for his roar's end" + state(k));
                helper.assertTrue(s.opacity(level.getGameTime()) < 0.05, "from nothing");
                helper.succeed();
            } else {
                helper.assertTrue(level.getGameTime() - since[0] < 500, "roared " + roaring[0] + ", and no storm" + state(k));
            }
        });
    }

    /** Down out of his storm: a crater where he lands, and he's standing in it. With landingCrater off, the ground's as it was. */
    @GameTest(template = FLOOR, batch = "gmo_storm_crater", timeoutTicks = 1400)
    public static void hisLandingLeavesACrater(GameTestHelper helper) {
        clean(helper);
        ServerLevel level = helper.getLevel();
        with(helper, Config.LANDING_BREAKS, true);
        with(helper, Config.STORM_LANDS_FROM, 0.0);     // (right on the middle of the floor)
        with(helper, Config.STORM_LANDS_TO, 0.0);
        Ground ground = new Ground(helper, middle(helper), 48);
        BlockPos under = ground.middle.offset(-24, -9, -24);
        BlockPos to = ground.middle.offset(24, -3, 24);
        MobGriefing.whenOver(helper, () -> BlockPos.betweenClosed(under, to).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2)));
        KingGhidorahEntity[] king = new KingGhidorahEntity[1];
        long[] landed = {0L};
        BlockPos[] land = new BlockPos[1];
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    BlockPos.betweenClosed(under, to).forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
                    king[0] = king(level, ground.feet(), false);
                    king[0].setDigs(true);
                    king[0].stormScript().startEntrance(level, ground.feet());
                    land[0] = BlockPos.containing(king[0].stormScript().landsAt());
                    helper.assertTrue(land[0].distSqr(ground.middle) < 100, "over the floor: " + land[0]);
                }
                return;
            }
            KingGhidorahEntity k = king[0];
            if (k.stormScript().landings() == 0) {
                helper.assertTrue(level.getBlockState(land[0].below()).is(Blocks.STONE), "nothing's dug before he's down");
                return;
            }
            if (landed[0] == 0L) {
                landed[0] = level.getGameTime();
            }
            if (level.getGameTime() - landed[0] < 20) {
                return;
            }
            int dug = 0;
            for (int x = -13; x <= 13; x++) {
                if (level.getBlockState(land[0].offset(x, -1, 0)).isAir()) {
                    dug++;
                }
            }
            helper.assertTrue(dug >= 18, "a crater across: only " + dug + " blocks of it");
            helper.assertTrue(k.getY() < UP - 1.5 && k.getY() > UP - 7.0 && !level.noCollision(new net.minecraft.world.phys.AABB(
                    k.getX() - 1.0, k.getY() - 0.6, k.getZ() - 1.0, k.getX() + 1.0, k.getY(), k.getZ() + 1.0)), "standing in it" + state(k));
            helper.succeed();
        });
    }

    private static CompoundTag tag(KingGhidorahEntity k) {
        return k.saveWithoutId(new CompoundTag()).getCompound("Storm").getCompound("Plan");
    }

    private static void say(GameTestHelper helper, Ground ground, String command, int does) {
        ServerLevel level = helper.getLevel();
        int did = level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput()
                .withLevel(level).withPosition(ground.feet()), "godzilla ghidorah " + command);
        helper.assertTrue(did == does, "'" + command + "' should " + (does == 1 ? "work" : "be refused") + ", gave " + did);
    }
}
