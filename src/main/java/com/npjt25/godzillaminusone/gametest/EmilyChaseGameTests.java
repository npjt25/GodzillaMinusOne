package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyChaseController;
import com.npjt25.godzillaminusone.entity.EmilyChasePlan;
import com.npjt25.godzillaminusone.entity.EmilyChasePose;
import com.npjt25.godzillaminusone.entity.EmilyChaseState;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.item.MonsterRadarItem;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Godzilla Minus Zero after an Emily (entity.EmilyChaseController): lying in wait unseen, for as long as she's parked, and
 * only then; off after her the moment her pilot is, right on her tail from first to last; every part of it on time; a clean
 * takeoff away by a whisker, anything less in his jaws; on after her across the sea once she's up, till there's land in his
 * way or King Ghidorah about; and himself again after it, however it ends. The chase really happens, over 750 blocks of sea;
 * what's said of its figures alone is worked out on paper by the same code (EmilyChasePlan).
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class EmilyChaseGameTests {
    private static final String FLOOR = "test_floor";
    private static final int DEPTH = 12;
    private static final int WIDE = 18;

    private static void near(GameTestHelper helper, String what, double is, double wanted, double within) {
        if (Math.abs(is - wanted) > within) {
            helper.fail(String.format("%s: %.4f, not %.4f (within %.4f)", what, is, wanted, within));
        }
    }

    private static void need(GameTestHelper helper, boolean ok, String otherwise) {
        if (!ok) {
            helper.fail(otherwise);
        }
    }

    // ------------------------------------------------------------------ on paper

    private static EmilyChasePlan solve(EmilyChasePlan.Timeline times, double takeoff, double distance, double clearance) {
        return EmilyChasePlan.solve(new EmilyFlight(), EmilyChasePlan.laboured(new EmilyFlight().settings, takeoff), times, distance, 8.0, 1.5, clearance, 1.0);
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_chase_paper")
    public static void aCleanTakeoffJustGetsAwayAndNothingLess(GameTestHelper helper) {
        EmilyChasePlan plan = solve(EmilyChasePlan.Timeline.DEFAULT, 26.0, 12.0, 2.0);
        EmilyChasePlan.Run clean = plan.simulate(new EmilyFlight(), 12.0, t -> true, true);
        GodzillaMinusOne.LOGGER.info("[emily chase] on paper, full power held:\n{}", plan.report(clean, 20));
        need(helper, clean.caught() < 0, "full power held, and he had her at tick " + clean.caught());
        need(helper, clean.clearance() >= 1.0 && clean.clearance() <= 3.0, "not by 1 to 3 blocks: " + clean.clearance());
        need(helper, clean.takeoff() >= 505 && clean.takeoff() <= 525, "off the water at tick " + clean.takeoff() + ", not about 520");
        // on her tail from first to last: no further than a length of his neck as he rears up, 8 blocks as he swims, never into her
        for (int t = 1; t < 600; t++) {
            double gap = clean.at(t).gap();
            need(helper, gap > 3.0 && gap < (t < 120 || t > 185 ? 16.0 : 34.0), "his snout " + gap + " blocks behind her tail at tick " + t);
            if (t >= 262 && t < 580) {
                near(helper, "how far behind her he swims, tick " + t, gap, 8.0, 0.6);
            }
        }
        // each part of it when the film has it
        Object[][] when = {{79, EmilyChaseState.UNDERWATER_APPROACH}, {81, EmilyChaseState.DORSAL_REVEAL}, {121, EmilyChaseState.SURFACE_BREACH},
                {161, EmilyChaseState.FORWARD_DIVE}, {201, EmilyChaseState.SWIM_ACCELERATION}, {261, EmilyChaseState.HIGH_SPEED_PURSUIT},
                {581, EmilyChaseState.BITE_PREPARATION}, {601, EmilyChaseState.UPWARD_LUNGE}, {616, EmilyChaseState.BITE_CLOSURE},
                {626, EmilyChaseState.MISSED_BITE_RECOVERY}};
        for (Object[] at : when) {
            need(helper, clean.at((int) at[0] - 1).state() == at[1], "tick " + at[0] + ": " + clean.at((int) at[0] - 1).state() + ", not " + at[1]);
        }
        // any lapse on the run-up, and he has her
        IntPredicate[] lapses = {t -> t < 200 || t > 210, t -> t < 300 || t > 340, t -> t < 480 || t > 500, t -> t < 100, t -> t < 5};
        for (int i = 0; i < lapses.length; i++) {
            need(helper, plan.simulate(new EmilyFlight(), 12.0, lapses[i], true).caught() > 0, "lapse " + i + ", and still she got away");
        }
        helper.succeed();
    }

    /** Other times, distances and takeoffs in the config: he's worked out afresh for each, and a clean takeoff always gets away. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_paper")
    public static void otherFiguresAreWorkedOutAfresh(GameTestHelper helper) {
        EmilyChasePlan.Timeline quick = EmilyChasePlan.Timeline.checked(3.0, 4.5, 6.0, 8.0, 10.0, 21.5, 23.0, 23.5, 26.0);
        EmilyChasePlan.Timeline muddled = EmilyChasePlan.Timeline.checked(4.0, 2.0, 8.0, 5.0, 13.0, 29.0, 20.0, 31.25, 10.0);
        need(helper, muddled.reveal() < muddled.breach() && muddled.breach() < muddled.dive() && muddled.dive() < muddled.accelerate() && muddled.accelerate() < muddled.top()
                && muddled.top() < muddled.prepare() && muddled.prepare() < muddled.lunge() && muddled.lunge() < muddled.bite() && muddled.bite() < muddled.recover()
                && muddled.recover() < muddled.end(), "times out of order left so: " + muddled);
        StringBuilder out = new StringBuilder();
        for (EmilyChasePlan.Timeline times : new EmilyChasePlan.Timeline[] {EmilyChasePlan.Timeline.DEFAULT, quick, muddled}) {
            for (double distance : new double[] {4.0, 12.0, 40.0}) {
                double takeoff = Math.min(26.0, times.bite() / 20.0 - 4.5);
                EmilyChasePlan plan = solve(times, takeoff, distance, 2.0);
                EmilyChasePlan.Run run = plan.simulate(new EmilyFlight(), distance, t -> true, true);
                out.append(String.format("%n%s, %.0f blocks, takeoff %.1f s: %.1f blocks/s, by %.2f blocks", times, distance, takeoff, plan.speed * 20.0, run.clearance()));
                need(helper, run.caught() < 0 && run.clearance() > 0.8, "a clean takeoff caught:" + out);
            }
        }
        GodzillaMinusOne.LOGGER.info("[emily chase] other figures:{}", out);
        helper.succeed();
    }

    /** From each clip into the next, and all along them, no place on him jumps. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_paper")
    public static void hisPosesRunOnWithoutAJump(GameTestHelper helper) {
        EmilyChasePose poses = EmilyChasePose.get();
        EmilyChasePlan.Timeline times = EmilyChasePlan.Timeline.DEFAULT;
        String[] places = {"snout", "chest", "hips", "hand_left", "hand_right", "tail_2", "tail_tip", "fin_1"};
        EmilyChaseState state = EmilyChaseState.UNDERWATER_APPROACH;
        EmilyChasePose.Before before = new EmilyChasePose.Before(EmilyChaseState.AMBUSH_WAITING, 0.0, 80, true);
        Vec3[] was = null;
        double most = 0.0;
        String where = "";
        while (state != EmilyChaseState.COOLDOWN) {
            int lasts = times.ticks(state);
            for (int in = 0; in < lasts; in++) {
                EmilyChasePose.Pose pose = poses.posed(state, in, lasts, before);
                Vec3[] now = new Vec3[places.length];
                for (int i = 0; i < places.length; i++) {
                    now[i] = pose.at(places[i], 1.5).add(0.0, pose.rise, 0.0);
                    double jump = was == null ? 0.0 : now[i].distanceTo(was[i]);
                    if (jump > most) {
                        most = jump;
                        where = places[i] + ", " + in + " ticks into " + state;
                    }
                }
                was = now;
            }
            EmilyChaseState next = EmilyChasePlan.next(state);
            before = EmilyChasePose.Before.leaving(state, lasts, lasts, next);
            state = next;
        }
        GodzillaMinusOne.LOGGER.info("[emily chase] the furthest any place on him goes in a tick, but for his swimming on: {} blocks ({})", most, where);
        need(helper, most < 9.0, "a jump of " + most + " blocks in a tick: " + where);
        helper.succeed();
    }

    // ------------------------------------------------------------------ for real

    /** A trough of sea up in the open air, {@code z0} to {@code z1} of the test, all of it loaded and ticking till {@link #close}. */
    private static final class Sea {
        final ServerLevel level;
        final BlockPos base;
        final double surface;
        private final int z0;
        private final int z1;
        private final List<BlockPos> spots = new ArrayList<>();

        Sea(GameTestHelper helper, int z0, int z1) {
            this(helper, z0, z1, 0);
        }

        /** ({@code beyond}: how much further on it's loaded, with no sea in it, for her to fly over.) */
        Sea(GameTestHelper helper, int z0, int z1, int beyond) {
            this.level = helper.getLevel();
            this.base = ShinseiMaruGameTests.base(helper);
            this.surface = this.base.getY() + DEPTH + 8.0 / 9.0;
            this.z0 = z0;
            this.z1 = z1;
            for (int cx = (this.base.getX() - WIDE - 1) >> 4; cx <= (this.base.getX() + WIDE + 1) >> 4; cx++) {
                for (int cz = (this.base.getZ() + z0 - 1) >> 4; cz <= (this.base.getZ() + z1 + 1 + beyond) >> 4; cz++) {
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, this.base.getY(), cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            fill(false);
        }

        /** (Straight into the chunks: 400,000 blocks one at a time, each told to its neighbours, would take all day.) */
        private void fill(boolean gone) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = -WIDE - 1; x <= WIDE + 1; x++) {
                for (int z = this.z0 - 1; z <= this.z1 + 1; z++) {
                    int bx = this.base.getX() + x;
                    int bz = this.base.getZ() + z;
                    LevelChunk chunk = this.level.getChunk(bx >> 4, bz >> 4);
                    boolean edge = Math.abs(x) > WIDE || z < this.z0 || z > this.z1;
                    for (int y = 0; y <= DEPTH; y++) {
                        int by = this.base.getY() + y;
                        BlockState state = gone ? air : edge || y == 0 ? Blocks.BEDROCK.defaultBlockState() : Blocks.WATER.defaultBlockState();
                        chunk.getSection(chunk.getSectionIndex(by)).setBlockState(bx & 15, SectionPos.sectionRelative(by), bz & 15, state, false);
                    }
                    chunk.setUnsaved(true);
                }
            }
        }

        boolean ready() {
            return ChunkWaits.notTicking(this.level, this.spots).isEmpty();
        }

        /** The monsters other tests may have left about would only get in the way. */
        void clear() {
            List<Entity> old = new ArrayList<>();
            this.level.getAllEntities().forEach(e -> {
                if (e instanceof GodzillaEntity || e instanceof KingGhidorahEntity || e instanceof GhidorahEntity || e instanceof EmilyEntity) {
                    old.add(e);
                }
            });
            old.forEach(Entity::discard);
        }

        Vec3 at(double x, double up, double z) {
            return new Vec3(this.base.getX() + 0.5 + x, this.surface + up, this.base.getZ() + 0.5 + z);
        }

        EmilyEntity plane(double z) {
            EmilyEntity plane = ModEntities.EMILY.get().create(this.level);
            Vec3 at = at(0.0, -EmilyEntity.DRAFT, z);
            plane.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            this.level.addFreshEntity(plane);
            return plane;
        }

        <T extends GodzillaEntity> T godzilla(net.minecraft.world.entity.EntityType<T> type, double z) {
            T g = type.create(this.level);
            Vec3 at = at(0.0, -DEPTH, z);
            g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            g.setYBodyRot(0.0F);
            g.setYHeadRot(0.0F);
            this.level.addFreshEntity(g);
            g.skipIntro();
            return g;
        }

        Player aboard(GameTestHelper helper, EmilyEntity plane) {
            return aboard(helper, plane, helper.makeMockPlayer());
        }

        Player aboard(GameTestHelper helper, EmilyEntity plane, Player player) {
            player.setPos(plane.getX(), plane.getY() + 2.0, plane.getZ());
            need(helper, player.startRiding(plane, true), "couldn't get aboard");
            return player;
        }

        int zeros() {
            int n = 0;
            for (Entity e : this.level.getAllEntities()) {
                n += e instanceof GodzillaMinusZeroEntity && !e.isRemoved() ? 1 : 0;
            }
            return n;
        }

        void close() {
            clear();
            fill(true);
            this.spots.forEach(p -> this.level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
        }
    }

    /** He's himself: no chase, seen, solid, in charge of himself, and there's one of him. */
    private static void himself(GameTestHelper helper, Sea sea, GodzillaMinusZeroEntity zero, String when) {
        need(helper, zero.chaseState() == EmilyChaseState.NORMAL && zero.chase() == null && !zero.inChase(), when + " he's still in it: " + zero.chaseState());
        need(helper, !zero.isLyingInWait() && !zero.isInvisible() && !zero.noPhysics && zero.isPickable(), when + " he's still unseen, or not solid");
        need(helper, !zero.isRemoved() && zero.isAlive() && sea.zeros() == 1, when + " there are " + sea.zeros() + " of him");
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_chase_wait", timeoutTicks = 3000)
    public static void heLiesInWaitUnseenTillShesOff(GameTestHelper helper) {
        Sea sea = new Sea(helper, -250, 90);
        sea.clear();
        int wasRange = Config.RADAR_MAX_DISTANCE.get();
        EmilyEntity plane = sea.plane(0.0);
        GodzillaEntity one = sea.godzilla(ModEntities.GODZILLA.get(), -110.0);
        List<Player> crew = new ArrayList<>();
        GodzillaMinusZeroEntity[] zero = {null};
        Vec3[] lay = {null};
        int[] step = {0};
        int[] since = {0};
        Runnable next = () -> {
            step[0]++;
            since[0] = 0;
        };
        helper.onEachTick(() -> {
            if (step[0] == 0 && !sea.ready() || step[0] > 7) {
                return;
            }
            int t = since[0]++;
            switch (step[0]) {
                case 0 -> {
                    crew.add(sea.aboard(helper, plane));
                    next.run();
                }
                case 1 -> {
                    // Minus One doesn't go in for it
                    need(helper, plane.chase() == null, "chased, with only Godzilla Minus One about");
                    if (t == 60) {
                        one.discard();
                        // nor does Minus Zero, out of the radar's range
                        Config.RADAR_MAX_DISTANCE.set(100);
                        zero[0] = sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), -140.0);
                        next.run();
                    }
                }
                case 2 -> {
                    need(helper, plane.chase() == null, "chased by one out of the radar's range");
                    if (t == 60) {
                        Config.RADAR_MAX_DISTANCE.set(wasRange);
                        next.run();
                    }
                }
                case 3 -> {
                    if (zero[0].chaseState() == EmilyChaseState.AMBUSH_WAITING) {
                        next.run();
                    } else if (t > 400) {
                        helper.fail("not lying in wait after 400 ticks: " + zero[0].chaseState() + ", " + (plane.chase() == null ? "no chase" : plane.chase().result()));
                    }
                }
                case 4 -> {
                    EmilyChaseController chase = plane.chase();
                    need(helper, chase != null && chase.state() == EmilyChaseState.AMBUSH_WAITING, "stopped lying in wait, " + t + " ticks on, and she'd not moved");
                    need(helper, zero[0].isLyingInWait() && !zero[0].isPickable() && !zero[0].shouldRenderAtSqrDistance(100.0), "he can be seen, or touched");
                    if (t == 5) {
                        near(helper, "from his snout to her tail", chase.gap(), 12.0, 2.0);
                        near(helper, "facing her way", zero[0].getYRot(), plane.getYRot(), 0.1);
                        near(helper, "straight behind her", zero[0].getX(), plane.getX(), 0.5);
                        need(helper, zero[0].getY() < sea.surface - DEPTH + 2.5 && zero[0].getY() >= sea.surface - DEPTH - 1.0,
                                "not on the sea floor: " + (zero[0].getY() - sea.surface));
                        need(helper, MonsterRadarItem.nearest(sea.level, plane.position()) == zero[0], "radars don't find him");
                        need(helper, !zero[0].hurt(sea.level.damageSources().explosion(null, null), 50.0F), "hurt, lying unseen");
                        lay[0] = zero[0].position();
                        // the co-pilot has no say; engines started and a nudge aren't setting off
                        crew.add(sea.aboard(helper, plane));
                        plane.flight().rpm = 240.0;
                    } else if (t > 5 && t < 700) {
                        crew.get(1).zza = 1.0F;
                        if (t == 300) {
                            plane.push(0.05, 0.0, 0.05);
                        }
                    } else if (t == 700) {
                        crew.get(1).zza = 0.0F;
                        near(helper, "he stirred, waiting", zero[0].position().distanceTo(lay[0]), 0.0, 2.5);
                        plane.setYRot(2.0F);        // (she swings a little at her mooring)
                    } else if (t == 740) {
                        near(helper, "round behind her: facing", zero[0].getYRot(), 2.0, 0.1);
                        Vec3 off = plane.getTailPosition().subtract(zero[0].position());
                        near(helper, "round behind her", Math.toDegrees(Math.atan2(-off.x, off.z)), 2.0, 0.5);
                        // they get out: he gives it up
                        crew.forEach(Entity::stopRiding);
                        next.run();
                    }
                }
                default -> {
                }
            }
            if (step[0] == 5 && t == 5) {
                himself(helper, sea, zero[0], "they left her:");
                need(helper, zero[0].canChase() || zero[0].inScriptedAction() || zero[0].getTarget() != null, "having waited for nothing, he won't wait again");
                crew.forEach(Entity::discard);
                sea.close();
                step[0] = 8;
                helper.succeed();
            }
        });
        helper.runAtTickTime(2990, () -> {
            Config.RADAR_MAX_DISTANCE.set(wasRange);
            helper.fail("got no further than step " + step[0] + (zero[0] == null ? "" : ", " + zero[0].chaseState()));
        });
    }

    /** As fast as he goes after her once she's away: as she does at 67% throttle. Blocks a tick. */
    private static final double AFTER = 48.0 * 0.67 / 20.0;

    /** One whole chase: {@code power} says on which ticks (from her setting off) her pilot holds W. */
    private abstract static class Chase {
        final GameTestHelper helper;
        final Sea sea;
        final EmilyEntity plane;
        final GodzillaMinusZeroEntity zero;
        final List<Player> crew = new ArrayList<>();
        final IntPredicate power;
        final Vec3 first;
        EmilyChaseController chase;
        /** Ticks since she was off (-1: not yet), and since it was over. */
        int t = -1;
        int over = -1;
        private Vec3 last;
        private EmilyChaseState was = EmilyChaseState.NORMAL;
        private int waited;
        private boolean done;
        final List<String> phases = new ArrayList<>();
        double furthest;

        Chase(GameTestHelper helper, int people, IntPredicate power) {
            this(helper, people, power, false);
        }

        Chase(GameTestHelper helper, int people, IntPredicate power, boolean survival) {
            this.helper = helper;
            this.power = power;
            this.sea = new Sea(helper, -260, 540, survival ? 260 : 0);
            this.sea.clear();
            this.plane = this.sea.plane(0.0);
            this.zero = this.sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), -150.0);
            this.first = this.plane.position();
            for (int i = 0; i < people; i++) {
                this.crew.add(this.sea.aboard(helper, this.plane, survival ? GhidorahGameTests.survivalPlayer(helper) : helper.makeMockPlayer()));
            }
            helper.onEachTick(this::tick);
            helper.runAtTickTime(2990, () -> helper.fail("not over: " + (this.chase == null ? "never began" : this.chase.report(20))));
        }

        private void tick() {
            if (this.done || this.chase == null && !this.sea.ready()) {
                return;
            }
            if (this.chase == null || this.t < 0 && this.chase.state() == EmilyChaseState.AMBUSH_POSITIONING) {
                this.chase = this.plane.chase();
                need(this.helper, this.waited++ < 600, "he never lay in wait for her");
                return;
            }
            if (this.t < 0) {
                if (this.waited++ < 40 && this.chase.state() == EmilyChaseState.AMBUSH_WAITING) {
                    return;
                }
                this.t = 0;
            }
            if (this.over < 0) {
                this.t++;
            }
            if (!this.crew.isEmpty() && this.crew.get(0).getVehicle() == this.plane) {
                this.crew.get(0).zza = this.power.test(this.t) ? 1.0F : 0.0F;
            }
            EmilyChaseState now = this.zero.chaseState();
            if (now != this.was) {
                this.phases.add(now + "@" + this.chase.elapsed());
                this.was = now;
            }
            if (this.chase.elapsed() > 0 && !this.chase.isOver()) {
                need(this.helper, !this.zero.isLyingInWait(), "after her, and still unseen");
                need(this.helper, this.zero.getTarget() == null || !this.zero.isBeamFiring(), "breathing fire in the middle of it");
                if (this.last != null && this.chase.elapsed() > 1) {
                    Vec3 went = this.zero.position().subtract(this.last);
                    this.furthest = Math.max(this.furthest, went.horizontalDistance());
                    need(this.helper, went.horizontalDistance() < Math.max(this.chase.plan().speed, AFTER) * 1.01 + 0.05,
                            "he went " + went.horizontalDistance() + " blocks in a tick, at " + this.chase.elapsed() + "\n" + this.chase.report(20));
                }
                this.last = this.zero.position();
                during(this.chase.elapsed());
            }
            if (this.chase.isOver()) {
                this.over++;
                if (after(this.over)) {
                    this.done = true;
                    this.crew.forEach(Entity::discard);
                    this.sea.close();
                    this.helper.succeed();
                }
            }
        }

        void during(int tick) {
        }

        /** {@code tick}s after it's over; true: all's been looked at. */
        abstract boolean after(int tick);

        void log(String name) {
            GodzillaMinusOne.LOGGER.info("[emily chase] {}: {}\n{}", name, this.phases, this.chase.report(20));
        }
    }

    /** Full power held all the way: away from his jaws by a whisker; he goes on after her; and at the end of the sea he's himself, and after her yet. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_escape", timeoutTicks = 3000)
    public static void fullPowerGetsAwayByAWhisker(GameTestHelper helper) {
        new Chase(helper, 1, t -> t < 670, true) {
            private int on;
            private double land;

            @Override
            void during(int tick) {
                double gap = this.chase.gap();
                if (tick < 600) {
                    need(this.helper, gap > 2.0 && gap < (tick < 120 || tick > 185 ? 16.0 : 34.0), "not on her tail at tick " + tick + ": " + gap + " blocks");
                    if (tick >= 262 && tick < 580) {
                        near(this.helper, "how far behind her he swims, tick " + tick, gap, 8.0, 1.0);
                    }
                }
                if (tick == 60) {
                    need(this.helper, this.chase.point("fin_1").y < this.sea.surface, "his fins are out already");
                } else if (tick == 118) {
                    need(this.helper, this.chase.point("fin_1").y > this.sea.surface + 2.0, "his fins aren't out by 6 s");
                } else if (tick == 145) {
                    need(this.helper, this.chase.point("snout").y > this.sea.surface + 15.0, "he hasn't reared up out of it: " + (this.chase.point("snout").y - this.sea.surface));
                } else if (tick == 400) {
                    need(this.helper, this.chase.point("fin_1").y > this.sea.surface && this.chase.point("chest").y < this.sea.surface, "not swimming, his back out");
                    need(this.helper, !this.plane.isAirborne(), "off already, at 20 s");
                    // (somebody coming into sight of him now is told what he's at)
                    CompoundTag tag = new CompoundTag();
                    this.zero.saveWithoutId(tag);
                    GodzillaMinusZeroEntity again = ModEntities.GODZILLA_MINUS_ZERO.get().create(this.sea.level);
                    again.load(tag);
                    need(this.helper, !again.inChase() && !again.isLyingInWait(), "saved in the middle of it, he'd come back in the middle of it");
                } else if (tick == 525) {
                    need(this.helper, this.plane.isAirborne(), "not off by tick 525: " + this.plane.getCurrentSpeed());
                }
                if (this.chase.state() == EmilyChaseState.AFTER_HER) {
                    this.on++;
                }
            }

            @Override
            boolean after(int tick) {
                if (tick == 0) {
                    log("full power held");
                    need(this.helper, this.chase.caughtAt() < 0, "he had her: " + this.chase.report(20));
                    need(this.helper, this.chase.clearance() >= 1.0 && this.chase.clearance() <= 3.0, "not by 1 to 3 blocks: " + this.chase.clearance());
                    need(this.helper, !this.plane.isRemoved() && this.plane.getHealth() == Config.EMILY_HEALTH.get().floatValue() && this.plane.isAirborne(), "she's hurt, or down");
                    String[] wanted = {"UNDERWATER_APPROACH@1", "DORSAL_REVEAL@80", "SURFACE_BREACH@120", "FORWARD_DIVE@160", "SWIM_ACCELERATION@200",
                            "HIGH_SPEED_PURSUIT@260", "BITE_PREPARATION@580", "UPWARD_LUNGE@600", "BITE_CLOSURE@615", "MISSED_BITE_RECOVERY@625", "AFTER_HER@663"};
                    for (String phase : wanted) {
                        String name = phase.substring(0, phase.indexOf('@'));
                        int at = Integer.parseInt(phase.substring(phase.indexOf('@') + 1));
                        need(this.helper, this.phases.stream().anyMatch(p -> p.startsWith(name + "@") && Math.abs(Integer.parseInt(p.substring(name.length() + 1)) - at) <= 2),
                                name + " not at " + at + ": " + this.phases);
                    }
                    need(this.helper, this.on > 15, "he went on after her for only " + this.on + " ticks");
                    himself(this.helper, this.sea, this.zero, "land in his way,");
                    need(this.helper, !this.zero.canChase(), "ready for another at once");
                    need(this.helper, this.plane.chase() == null, "she's still in it");
                    need(this.helper, this.zero.quarry() == this.plane, "himself again, he's forgotten her");
                    this.land = this.zero.getZ();
                } else if (tick == 25) {
                    need(this.helper, this.zero.getTarget() == this.crew.get(0), "himself again, it's not her pilot he's after: " + this.zero.getTarget());
                } else if (tick == 60) {
                    need(this.helper, this.zero.getZ() > this.land + 1.0, "himself again, he hasn't gone on after her: " + (this.zero.getZ() - this.land));
                    this.crew.get(0).stopRiding();
                } else if (tick == 75) {
                    need(this.helper, this.zero.quarry() == null, "nobody aboard her, and he's after her yet");
                }
                return tick >= 75;
            }
        };
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_chase_caught", timeoutTicks = 3000)
    public static void letUpAndHeHasHer(GameTestHelper helper) {
        new Chase(helper, 3, t -> t < 300 || t > 345) {
            private boolean seized;

            @Override
            void during(int tick) {
                this.seized |= this.plane.isSeized();
                if (this.plane.isSeized()) {
                    need(this.helper, this.chase.state() == EmilyChaseState.SUCCESSFUL_BITE, "seized, and he's at " + this.chase.state());
                    need(this.helper, this.plane.getTailPosition().distanceTo(this.chase.point("lower_teeth")) < 14.0,
                            "seized, and not in his jaws: " + this.plane.getTailPosition().distanceTo(this.chase.point("lower_teeth")));
                } else if (this.chase.caughtAt() < 0) {
                    need(this.helper, this.plane.getHealth() == Config.EMILY_HEALTH.get().floatValue(), "hurt before he had her");
                }
            }

            @Override
            boolean after(int tick) {
                if (tick == 0) {
                    log("power let go for 2 s");
                    need(this.helper, this.chase.caughtAt() > 0 && this.seized, "she got away: " + this.chase.report(20));
                    need(this.helper, this.plane.isRemoved(), "she isn't destroyed");
                    need(this.helper, this.phases.stream().filter(p -> p.startsWith("SUCCESSFUL_BITE")).count() == 1, "had her more than once: " + this.phases);
                    for (Player player : this.crew) {
                        need(this.helper, player.getVehicle() == null && player.isAlive() && player.getHealth() >= 1.0F, "someone aboard didn't come through it: " + player.getHealth());
                        need(this.helper, player.getY() > this.sea.surface - 6.0, "someone's under the sea bed: " + (player.getY() - this.sea.surface));
                    }
                    himself(this.helper, this.sea, this.zero, "after it");
                }
                return true;
            }
        };
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_chase_stopped", timeoutTicks = 3000)
    public static void stoppingDoesntCallHimOff(GameTestHelper helper) {
        new Chase(helper, 1, t -> t < 60) {
            @Override
            boolean after(int tick) {
                log("power let go for good at 3 s");
                need(this.helper, this.chase.caughtAt() > 0 && this.plane.isRemoved(), "stopped, and he didn't take her: " + this.chase.report(20));
                himself(this.helper, this.sea, this.zero, "after it");
                return true;
            }
        };
    }

    @GameTest(template = FLOOR, batch = "gmo_emily_chase_gone", timeoutTicks = 3000)
    public static void sheIsDestroyedOnTheWayAndHesHimself(GameTestHelper helper) {
        new Chase(helper, 1, t -> true) {
            @Override
            void during(int tick) {
                if (tick == 240) {
                    this.crew.get(0).stopRiding();      // (her pilot gone from the game: he's after her all the same)
                } else if (tick == 280) {
                    need(this.helper, this.chase.state().chasing(), "her pilot gone, he gave up: " + this.chase.state());
                    this.plane.discard();
                } else if (tick == 283) {
                    need(this.helper, this.chase.state() == EmilyChaseState.SUBMERGE, "nothing to chase, and he's at " + this.chase.state());
                }
            }

            @Override
            boolean after(int tick) {
                log("her pilot gone at 12 s, she herself at 14");
                need(this.helper, this.chase.elapsed() < 360, "he went on " + this.chase.elapsed() + " ticks after nothing");
                himself(this.helper, this.sea, this.zero, "after it");
                return true;
            }
        };
    }

    /** With him gone in the middle of it (killed, unloaded), she's let go of. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_nohim", timeoutTicks = 3000)
    public static void heIsGoneOnTheWayAndSheFliesOn(GameTestHelper helper) {
        new Chase(helper, 1, t -> true) {
            @Override
            void during(int tick) {
                if (tick == 150) {
                    this.zero.discard();
                }
            }

            @Override
            boolean after(int tick) {
                need(this.helper, this.plane.chase() == null, "she's still in it");
                if (tick == 0) {
                    need(this.helper, this.chase.result().startsWith("he was gone"), "it ended with: " + this.chase.result());
                    need(this.helper, this.plane.flight().settings.takeoffTicks() > EmilyEntity.settings().takeoffTicks() * 1.5, "she took off as ever, with him after her");
                } else if (tick == 70) {
                    // (her own figures again, a little after)
                    EmilyFlight.Settings now = this.plane.flight().settings;
                    need(this.helper, Math.abs(now.takeoffTicks() - EmilyEntity.settings().takeoffTicks()) < 1
                            && Math.abs(now.airAcceleration() - EmilyEntity.settings().airAcceleration()) < 1.0E-6, "she doesn't fly as she did: " + now);
                }
                return tick >= 70;
            }
        };
    }

    /**
     * She's in the air ({@code up} blocks over the sea, on cruise control at {@code percent}%) and he's in it behind her, and
     * after her as when there's been land in his way: back to swimming flat out. {@code each}: every tick, with how many since;
     * true: that's all.
     */
    private static void overTheSea(GameTestHelper helper, int z1, double up, int percent, String waiting, After each) {
        Sea sea = new Sea(helper, -70, z1);
        sea.clear();
        int[] t = {-1};
        EmilyEntity[] plane = {null};
        GodzillaMinusZeroEntity[] zero = {null};
        Player[] pilot = {null};
        helper.onEachTick(() -> {
            if (t[0] < 0) {
                if (!sea.ready()) {
                    return;
                }
                zero[0] = sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0);
                plane[0] = sea.plane(90.0);
                plane[0].setPos(plane[0].getX(), sea.surface + up, plane[0].getZ());
                pilot[0] = sea.aboard(helper, plane[0], GhidorahGameTests.survivalPlayer(helper));
                plane[0].flight().flying = true;
                plane[0].flight().speed = 48.0 * percent / 100.0;
                plane[0].flight().rpm = 820.0;
                plane[0].flight().cruise = percent / 100.0;
                zero[0].stillAfter(plane[0]);
                t[0] = 0;
                return;
            }
            if (t[0] >= 100000) {
                return;
            }
            if (each.done(t[0]++, sea, plane[0], zero[0])) {
                t[0] = 100000;
                pilot[0].discard();
                sea.close();
                helper.succeed();
            }
        });
        helper.runAtTickTime(2990, () -> helper.fail(waiting + ": " + t[0] + (zero[0] == null ? "" : ", " + zero[0].chaseState())));
    }

    private interface After {
        boolean done(int t, Sea sea, EmilyEntity plane, GodzillaMinusZeroEntity zero);
    }

    /** As fast as she goes at 67%, for as long as she does; slower as she is; and off after King Ghidorah the moment he's about. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_goes_on", timeoutTicks = 3000)
    public static void heSwimsOnAfterHerTillKingGhidorahComes(GameTestHelper helper) {
        KingGhidorahEntity[] rival = {null};
        double[] gap = {0.0};
        // (she covers 840 blocks of it: at the end of what's loaded she'd stop dead, and he'd run up on her)
        overTheSea(helper, 1070, 45.0, 67, "he never got that far after her", (t, sea, plane, zero) -> {
            EmilyChaseController chase = zero.chase();
            if (t >= 40 && t < 640) {
                need(helper, zero.chaseState() == EmilyChaseState.AFTER_HER && chase != null, "he isn't after her, " + t + " ticks on: " + zero.chaseState()
                        + (EmilyChaseController.last(sea.level) == null ? "" : ", " + EmilyChaseController.last(sea.level).result()));
                need(helper, plane.isAirborne() && !plane.isSeized(), "she's down");
                need(helper, chase.speed() <= AFTER * 20.0 + 1.0E-6, "faster than she goes at 67%: " + chase.speed());
            }
            if (t >= 130 && t <= 300) {
                near(helper, "his speed, she at 67%, tick " + t, chase.speed(), AFTER * 20.0, 0.01);
                near(helper, "hers", plane.getCurrentSpeed(), AFTER * 20.0, 0.01);
                if (t == 130) {
                    gap[0] = chase.gap();
                }
                near(helper, "how far behind her he is, tick " + t, chase.gap(), gap[0], 0.5);
            }
            if (t == 300) {
                GodzillaMinusOne.LOGGER.info("[emily chase] at 67%: {} blocks/s, {} behind her", chase.speed(), chase.gap());
                plane.flight().cruise = 0.35;
            }
            if (t == 630) {
                GodzillaMinusOne.LOGGER.info("[emily chase] at 35%: {} blocks/s, {} behind her", chase.speed(), chase.gap());
                near(helper, "his speed, she at 35%", chase.speed(), 48.0 * 0.35, 0.5);
                near(helper, "how far behind her he swims", chase.gap(), 8.0, 2.0);
            }
            if (t == 640) {
                rival[0] = ModEntities.KING_GHIDORAH.get().create(sea.level);
                // (behind him, over the sea: to either side of it the world isn't loaded, and nobody would find him)
                rival[0].moveTo(zero.getX(), sea.surface + 25.0, zero.getZ() - 90.0, 0.0F, 0.0F);
                rival[0].setNoAi(true);
                rival[0].setNoGravity(true);
                sea.level.addFreshEntity(rival[0]);
            }
            if (t == 641) {
                need(helper, sea.level.getEntitiesOfClass(KingGhidorahEntity.class, rival[0].getBoundingBox()).contains(rival[0]) && !rival[0].inEntrance(),
                        "King Ghidorah isn't there to be found");
            }
            if (t == 655) {
                need(helper, zero.getTarget() == rival[0], "King Ghidorah about, and he's after " + zero.getTarget());
                need(helper, zero.quarry() == null && plane.chase() == null, "King Ghidorah about, and he's after her yet");
                himself(helper, sea, zero, "King Ghidorah about,");
            }
            return t >= 655;
        });
    }

    /** She's away, but comes down too near the water with him under her: he tries again. */
    @GameTest(template = FLOOR, batch = "gmo_emily_chase_low", timeoutTicks = 3000)
    public static void flyingLowHeSnapsAtHerAgain(GameTestHelper helper) {
        overTheSea(helper, 760, 7.0, 35, "he never tried again", (t, sea, plane, zero) -> {
            EmilyChaseController chase = EmilyChaseController.last(sea.level);
            need(helper, t < 700, "low over him all that time, and he never had her: " + zero.chaseState() + (chase == null ? "" : ", " + chase.gap() + " behind, " + chase.clearance()));
            if (t < 40 || !plane.isRemoved()) {
                return false;
            }
            need(helper, chase != null && chase.caughtAt() > 0, "gone, and he never had her: " + (chase == null ? null : chase.result()));
            GodzillaMinusOne.LOGGER.info("[emily chase] flying low: {} after {} ticks", chase.result(), t);
            return true;
        });
    }
}
