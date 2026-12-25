package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TakaoEncounterController;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPhase;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPlan;
import com.npjt25.godzillaminusone.entity.TakaoEncounterScript;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShellEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Godzilla Minus One's battle with the Takao (entity.TakaoEncounterController): what brings it on and what doesn't; that
 * it waits for his jaw; everything in it in its order; neither of them to be brought down in the middle of it, nor the boat
 * hurt; and him himself again after it, saved in the middle of it or not. Where he and she are at any moment is worked out
 * on paper by the same code the game goes by (TakaoEncounterPlan); how it looks isn't judged here.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class TakaoEncounterGameTests {
    private static final String FLOOR = "test_floor";
    private static final int DEPTH = 26;

    private static void need(GameTestHelper helper, boolean ok, String otherwise) {
        if (!ok) {
            helper.fail(otherwise);
        }
    }

    /**
     * Water {@link #DEPTH} deep over whole chunks round the test, {@code r} chunks out each way, all of them ticking, and
     * two more all round that aren't; gone again after. (To whoever looks for a way for her, what isn't loaded is as deep
     * as the world: the ground's far below.)
     */
    private static final class Sea {
        final ServerLevel level;
        final BlockPos base;
        final double surface;
        private final List<BlockPos> spots = new ArrayList<>();
        private final int r;

        Sea(GameTestHelper helper, int r) {
            this.level = helper.getLevel();
            this.base = ShinseiMaruGameTests.base(helper);
            this.surface = this.base.getY() + DEPTH + 8.0 / 9.0;
            this.r = r;
            int bx = this.base.getX() >> 4;
            int bz = this.base.getZ() >> 4;
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    this.level.setChunkForced(bx + cx, bz + cz, true);
                    this.spots.add(new BlockPos((bx + cx) * 16 + 8, this.base.getY(), (bz + cz) * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            clear();
            fill(false);
            MobGriefing.whenOver(helper, () -> {
                clear();
                fill(true);
                ChunkWaits.release(this.level, this.base, this.spots);
            });
        }

        private void fill(boolean gone) {
            for (int cx = -this.r - 2; cx <= this.r + 2; cx++) {
                for (int cz = -this.r - 2; cz <= this.r + 2; cz++) {
                    LevelChunk chunk = this.level.getChunk((this.base.getX() >> 4) + cx, (this.base.getZ() >> 4) + cz);
                    for (int y = 0; y <= DEPTH; y++) {
                        int by = this.base.getY() + y;
                        BlockState state = gone ? Blocks.AIR.defaultBlockState() : y == 0 ? Blocks.BEDROCK.defaultBlockState() : Blocks.WATER.defaultBlockState();
                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                chunk.getSection(chunk.getSectionIndex(by)).setBlockState(x, SectionPos.sectionRelative(by), z, state, false);
                            }
                        }
                    }
                    chunk.setUnsaved(true);
                }
            }
        }

        boolean ready() {
            return ChunkWaits.notTicking(this.level, this.spots).isEmpty();
        }

        void clear() {
            List<Entity> old = new ArrayList<>();
            this.level.getAllEntities().forEach(e -> {
                if (!(e instanceof Player) && e.getType().getDescriptionId().contains(GodzillaMinusOne.MODID)) {
                    old.add(e);
                }
            });
            old.forEach(Entity::discard);
        }

        Vec3 at(double x, double up, double z) {
            return new Vec3(this.base.getX() + 0.5 + x, this.surface + up, this.base.getZ() + 0.5 + z);
        }

        <T extends GodzillaEntity> T godzilla(EntityType<T> type, double x, double z) {
            T g = type.create(this.level);
            Vec3 at = at(x, -GodzillaEntity.SWIM_SINK, z);
            g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            g.setYBodyRot(0.0F);
            g.setYHeadRot(0.0F);
            this.level.addFreshEntity(g);
            g.skipIntro();
            g.setNoAi(true);
            g.setPersistenceRequired();
            return g;
        }

        ShinseiMaruEntity boat(double x, double z) {
            ShinseiMaruEntity boat = ModEntities.SHINSEI_MARU.get().create(this.level);
            Vec3 at = at(x, 0.0, z);
            boat.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            this.level.addFreshEntity(boat);
            boat.placeParts();
            return boat;
        }

        /**
         * Those that are in the world for all to see. (One put down 200 blocks off isn't till the land there's loaded, which
         * takes no longer here than anywhere, but the ticks here go by as fast as they can: she's asked after by
         * {@link TakaoEncounterController#ship()} instead, where she's to be there.)
         */
        List<TakaoEntity> ships() {
            List<TakaoEntity> all = new ArrayList<>();
            this.level.getAllEntities().forEach(e -> {
                if (e instanceof TakaoEntity ship && !ship.isRemoved()) {
                    all.add(ship);
                }
            });
            return all;
        }
    }

    /** A mine in his jaws. */
    private static NavalMineEntity inHisMouth(ServerLevel level, GodzillaEntity him) {
        NavalMineEntity mine = ModEntities.NAVAL_MINE.get().create(level);
        Vec3 mouth = him.mouthMineCentre();
        mine.moveTo(mouth.x, mouth.y, mouth.z, 0.0F, 0.0F);
        level.addFreshEntity(mine);
        him.catchMine(mine);
        return mine;
    }

    /** Something {@code player} has shot. */
    private static DamageSource shotBy(ServerLevel level, Player player) {
        return level.damageSources().arrow(new Arrow(level, player), player);
    }

    // ------------------------------------------------------------------ on paper

    private static TakaoEncounterPlan plan(int side) {
        return TakaoEncounterPlan.lay(new Vec3(100.0, 60.5, -300.0), 20.0F, 62.9, 35.0F, 30.0, side, 0.0, 125.0, 60.0, 0.0, 12.0, 25.0, 20.0, 25.0, 4.0, 6.0, 8.0);
    }

    /**
     * Each part of it in its place, and when it's to be: the shell on his neck cuts the first roar off; he roars as he hauls
     * himself up her side, at once, and before his fist goes in; he's six seconds out of sight under the water, and not a
     * glimmer of him, before he charges; the sea lights up before she goes up.
     */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_paper")
    public static void everythingInItIsInItsOrder(GameTestHelper helper) {
        TakaoEncounterScript script = TakaoEncounterScript.get();
        Object[][] starts = {{TakaoEncounterPhase.EMERGING, 0}, {TakaoEncounterPhase.INTERRUPTED_ROAR, 120}, {TakaoEncounterPhase.TAKAO_BOMBARDMENT, 250},
                {TakaoEncounterPhase.BREACHING, 760}, {TakaoEncounterPhase.GRABBING_SHIP, 782}, {TakaoEncounterPhase.BOARDING_ROAR, 790},
                {TakaoEncounterPhase.BRIDGE_DESTRUCTION, 880}, {TakaoEncounterPhase.POINT_BLANK_BOMBARDMENT, 980}, {TakaoEncounterPhase.FALLING_BACKWARD, 1120},
                {TakaoEncounterPhase.UNDERWATER_ATOMIC_CHARGE, 1260}, {TakaoEncounterPhase.UNDERWATER_ATOMIC_FIRE, 1340}, {TakaoEncounterPhase.TAKAO_DESTRUCTION, 1350},
                {TakaoEncounterPhase.SMOKE_AFTERMATH, 1460}, {TakaoEncounterPhase.FINAL_ROAR, 1620}, {TakaoEncounterPhase.RETREAT, 1780}, {TakaoEncounterPhase.COMPLETE, 1860}};
        for (Object[] s : starts) {
            need(helper, script.start((TakaoEncounterPhase) s[0]) == (int) s[1], s[0] + " starts at " + script.start((TakaoEncounterPhase) s[0]) + ", not " + s[1]);
        }
        TakaoEncounterScript.Shot first = script.shots().get(0);
        need(helper, first.at() == 214 && first.point().equals("hit_neck"), "the first shell is on his " + first.point() + " at " + first.at());
        need(helper, script.clip(213).endsWith("takao_roar_start") && script.clip(215).endsWith("takao_roar_interrupted"), "his roar goes on: " + script.clip(213) + ", " + script.clip(215));
        need(helper, TakaoEncounterController.charge(1260.0) == 0.0 && TakaoEncounterController.charge(1300.0) > 0.2 && TakaoEncounterController.charge(1338.0) == 1.0
                && TakaoEncounterController.charge(1350.0) == 0.0, "the glow's not before she goes up");
        for (int side = -1; side <= 1; side += 2) {
            TakaoEncounterPlan plan = plan(side);
            need(helper, Math.abs(plan.length() / 20.0 - 95.5) < 1.0, "it's " + plan.length() / 20.0 + " seconds long, not about 95");
            // no sooner has he hold of her than he's roaring
            double takesHold = plan.actual(script.start(TakaoEncounterPhase.GRABBING_SHIP));
            need(helper, plan.actual(script.start(TakaoEncounterPhase.BOARDING_ROAR)) - takesHold <= 10.0, "he's " + (plan.actual(script.start(TakaoEncounterPhase.BOARDING_ROAR)) - takesHold)
                    + " ticks getting round to roaring over her");
            double shut = plan.him(740.0).at("upper_teeth").distanceTo(plan.him(740.0).at("lower_teeth"));
            double open = plan.him(plan.nominal(takesHold + 14.0)).at("upper_teeth").distanceTo(plan.him(plan.nominal(takesHold + 14.0)).at("lower_teeth"));
            need(helper, open > shut + 1.5 && open > 3.5, "his jaws are " + open + " apart as he begins to roar over her, " + shut + " as he came up");
            // under the water for six seconds before he charges, all of him
            double wait = plan.actual(script.start(TakaoEncounterPhase.UNDERWATER_ATOMIC_CHARGE)) - plan.actual(1220.0);
            need(helper, Math.abs(wait - 120.0) < 1.0, "he waits " + wait / 20.0 + " seconds under the water, not 6");
            for (double t = plan.actual(1220.0) + 1.0; t < plan.actual(1260.0); t++) {
                double n = plan.nominal(t);
                need(helper, plan.him(n).at("crown").y < plan.sea + 0.3 && TakaoEncounterController.charge(n) == 0.0, "he's to be seen as he waits, at " + n + ": his head's "
                        + (plan.him(n).at("crown").y - plan.sea) + " up, he glows " + TakaoEncounterController.charge(n));
            }
            // his hands on her from when he's up against her till he's thrown off, and she leans to him under him
            double leans = 0.0;
            for (int n = 790; n <= 900; n += 2) {
                TakaoPose lies = plan.ship(n);
                for (String palm : new String[] {"palm_right", "palm_left"}) {
                    if (palm.equals("palm_right") && n > 884) {
                        continue;       // (one of them's a fist by then, going up)
                    }
                    Vec3 on = lies.on(plan.him(n).at(palm));
                    need(helper, Math.abs(on.x) < 13.5 && on.y > 3.0 && on.y < 34.0 && on.z > -8.0 && on.z < 34.0, "tick " + n + ": his " + palm + " is nowhere on her, " + on);
                }
                leans = Math.max(leans, Math.abs(lies.roll()));
            }
            need(helper, leans > 19.0 && leans <= 25.5, "she leans " + leans + " degrees at the most, not 20 to 25");
            // his fist's in her
            Vec3 fist = plan.ship(936.0).on(plan.him(936.0).at("palm_right"));
            Vec3 other = plan.ship(936.0).on(plan.him(936.0).at("palm_left"));
            Vec3 lower = fist.y < other.y ? fist : other;
            need(helper, lower.y < 7.0 && Math.abs(lower.x) < 10.0, "his fist's not down through her deck: " + fist + ", " + other);
            // right under her as he fires, and under water
            Vec3 mouth = plan.him(1345.0).at("throat");
            Vec3 under = plan.ship(1345.0).on(mouth);
            need(helper, mouth.y < plan.sea - 5.0 && Math.abs(under.x) < 9.0 && Math.abs(under.z) < 60.0, "he isn't under her as he fires: " + under + ", " + (plan.sea - mouth.y) + " down");
        }
        helper.succeed();
    }

    /**
     * She comes from his side and stays there, whichever side it is and as far as she may be turned about where there's no
     * room for her else: never from behind him, nor anywhere round there; and to whoever he's after, ahead of him, none of
     * her is behind him either, all the while she's firing.
     */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_paper")
    public static void sheComesFromHisSideAndNeverBehindHim(GameTestHelper helper) {
        for (int side = -1; side <= 1; side += 2) {
            for (double turned : new double[] {8.0, 0.0, -16.0, -40.0}) {
                for (double swing : turned < -30.0 ? new double[] {60.0, 75.0} : new double[] {30.0, 45.0, 60.0, 75.0}) {
                    TakaoEncounterPlan plan = TakaoEncounterPlan.lay(new Vec3(100.0, 60.5, -300.0), 20.0F, 62.9, 35.0F, 30.0, side, turned, 125.0, swing, 0.0,
                            12.0, 25.0, 20.0, 25.0, 4.0, 6.0, 8.0);
                    String how = "(side " + side + ", turned " + turned + ", coming round " + swing + ")";
                    need(helper, plan.appearsAt() > 200.0 && plan.appearsAt() < 360.0, "she's " + plan.appearsAt() + " blocks off as it begins " + how);
                    for (double n = 0.0; n <= 460.0; n += 10.0) {
                        double bearing = plan.bearing(n);
                        need(helper, bearing < 101.0 && bearing > (turned < -8.0 ? 14.0 : 40.0), "at " + n + " she's " + bearing + " degrees round from ahead of him " + how);
                        // (his right's her side, or his left: she doesn't cross to the other)
                        Vec3 to = plan.shipBase(n).subtract(plan.origin(460.0));
                        need(helper, Mth.wrapDegrees(TakaoEncounterPlan.yawOf(to) - 35.0F) * side > 0.0, "at " + n + " she's on the other side of him " + how);
                    }
                    if (turned > 0.0 || turned < -8.0) {
                        continue;
                    }
                    Vec3 him = plan.origin(460.0);
                    Vec3 player = him.add(Vec3.directionFromRotation(0.0F, 35.0F).scale(60.0));
                    for (double n = 200.0; n <= 460.0; n += 10.0) {
                        for (double d = -100.0; d <= 100.0; d += 20.0) {
                            Vec3 part = plan.shipBase(n).add(Vec3.directionFromRotation(0.0F, plan.heading(n)).scale(d));
                            double from = Math.abs(Mth.wrapDegrees(TakaoEncounterPlan.yawOf(part.subtract(player)) - TakaoEncounterPlan.yawOf(him.subtract(player))));
                            need(helper, from > 25.0, "at " + n + " part of her's behind him, as the player he's after sees it, " + from + " degrees off him " + how);
                        }
                    }
                }
            }
        }
        helper.succeed();
    }

    /** From tick to tick, neither he nor any part of him jumps, nor does she; and he swims no faster than he's to. */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_paper")
    public static void nothingInItJumps(GameTestHelper helper) {
        String[] points = {"crown", "snout", "chest", "hips", "palm_right", "palm_left", "tail_tip", "fin_6"};
        for (int side = -1; side <= 1; side += 2) {
            TakaoEncounterPlan plan = plan(side);
            Vec3[] was = null;
            Vec3 lay = null;
            Vec3 stood = null;
            double worst = 0.0;
            String when = "";
            for (int t = 0; t < plan.length(); t++) {
                double n = plan.nominal(t);
                TakaoEncounterPlan.Him him = plan.him(n);
                Vec3[] now = new Vec3[points.length];
                for (int i = 0; i < points.length; i++) {
                    now[i] = him.at(points[i]);
                    double moved = was == null ? 0.0 : now[i].distanceTo(was[i]);
                    if (moved > worst) {
                        worst = moved;
                        when = points[i] + " at " + Math.round(n);
                    }
                }
                Vec3 ship = plan.ship(n).pos();
                need(helper, lay == null || ship.distanceTo(lay) < 1.2, "she jumps at " + Math.round(n) + ": " + (lay == null ? 0.0 : ship.distanceTo(lay)));
                double goes = stood == null ? 0.0 : him.origin().subtract(stood).horizontalDistance() * 20.0;
                need(helper, goes < 27.0, "he goes at " + goes + " blocks a second at " + Math.round(n));
                was = now;
                lay = ship;
                stood = him.origin();
            }
            GodzillaMinusOne.LOGGER.info("[takao battle] side {}: the most any part of him moves in a tick, {} blocks ({})", side, String.format(Locale.ROOT, "%.2f", worst), when);
            need(helper, worst < 10.0, "a part of him jumps " + worst + " blocks: " + when);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ what brings it on

    /** A mine going off in his mouth any other way, one going off outside it, a wound, Minus Zero, him on land: none of them. A player's shot at sea: that, and only the once. */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_trigger", timeoutTicks = 400)
    public static void onlyAPlayersShotInMinusOnesMouthBringsHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, 3);
        ServerLevel level = sea.level;
        Player player = helper.makeMockPlayer();
        ShinseiMaruEntity[] boat = {null};
        List<GodzillaEntity> all = new ArrayList<>();
        int[] t = {0};
        helper.onEachTick(() -> {
            if (!sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                boat[0] = sea.boat(0.0, 38.0);
                Vec3 at = boat[0].position();
                player.setPos(at.x, at.y + 2.0, at.z);
                need(helper, player.startRiding(boat[0], true), "she's to take the player aboard");
                for (int i = 0; i < 6; i++) {
                    all.add(sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -8.0));
                }
                all.add(sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0, -8.0));
            }
            if (now != 12) {
                return;
            }
            for (GodzillaEntity g : all) {
                need(helper, g.isInWater(), "he's to be in the water");
            }
            // somebody else's shot, whoever's it is
            inHisMouth(level, all.get(0)).hurt(level.damageSources().generic(), 20.0F);
            need(helper, all.get(0).getJawTicks() > 0 && !all.get(0).battlePending(), "nobody's shot brings her");
            // a player's explosion
            inHisMouth(level, all.get(1)).hurt(level.damageSources().explosion(null, player), 50.0F);
            need(helper, all.get(1).getJawTicks() > 0 && !all.get(1).battlePending(), "a blast of the player's brings her");
            // the Remote Detonator
            inHisMouth(level, all.get(2)).detonate(player);
            need(helper, all.get(2).getJawTicks() > 0 && !all.get(2).battlePending(), "the detonator brings her");
            // a wound; and a mine shot outside his mouth
            all.get(3).hurt(shotBy(level, player), 40.0F);
            NavalMineEntity outside = ModEntities.NAVAL_MINE.get().create(level);
            Vec3 mouth = all.get(3).mouthMineCentre();
            outside.moveTo(mouth.x + 4.0, mouth.y, mouth.z, 0.0F, 0.0F);
            level.addFreshEntity(outside);
            outside.hurt(shotBy(level, player), 50.0F);
            need(helper, outside.isRemoved() && all.get(3).getJawTicks() == 0 && !all.get(3).battlePending(), "a mine outside his mouth, or a wound, brings her");
            // Minus Zero
            inHisMouth(level, all.get(6)).hurt(shotBy(level, player), 20.0F);
            need(helper, all.get(6).getJawTicks() > 0 && !all.get(6).battlePending() && !TakaoEncounterController.canHave(all.get(6)), "Minus Zero brings her");
            // turned off
            boolean was = Config.ENCOUNTER_ENABLE.get();
            Config.ENCOUNTER_ENABLE.set(false);
            inHisMouth(level, all.get(4)).hurt(shotBy(level, player), 20.0F);
            boolean off = all.get(4).battlePending();
            Config.ENCOUNTER_ENABLE.set(was);
            need(helper, !off, "turned off, she's coming all the same");
            // and that
            GodzillaEntity him = all.get(5);
            him.setHealth(him.getMaxHealth() * 0.4F);
            inHisMouth(level, him).hurt(shotBy(level, player), 20.0F);
            need(helper, him.battlePending() && him.getJawTicks() == GodzillaEntity.JAW_TICKS && him.isAlive() && him.battle() == null,
                    "a player's shot in his mouth at sea is to bring her, once his jaw's whole: pending " + him.battlePending() + ", alive " + him.isAlive());
            need(helper, sea.ships().isEmpty(), "she's there already");
            helper.succeed();
        });
    }

    /** She comes as his jaw's whole and not before: from some 300 blocks off, on one side of him as he faces the boat, under way, turning her guns on him. And once each Godzilla. */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_begins", timeoutTicks = 700)
    public static void sheComesWhenHisJawsWholeAndNotBefore(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        ServerLevel level = sea.level;
        Player player = helper.makeMockPlayer();
        ShinseiMaruEntity[] boat = {null};
        GodzillaEntity[] him = {null};
        int[] t = {0};
        int[] began = {-1};
        float[] trained = new float[1];
        helper.onEachTick(() -> {
            if (!sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                him[0] = sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -8.0);
                boat[0] = sea.boat(0.0, 40.0);
                Vec3 at = boat[0].position();
                player.setPos(at.x, at.y + 2.0, at.z);
                need(helper, player.startRiding(boat[0], true), "she's to take the player aboard");
            } else if (now == 12) {
                inHisMouth(level, him[0]).hurt(shotBy(level, player), 20.0F);
                need(helper, him[0].battlePending(), "she's to be on her way");
            } else if (now > 12 && began[0] < 0) {
                int jaw = him[0].getJawTicks();
                need(helper, him[0].battle() == null || jaw == 0, "it's begun with " + jaw + " ticks of his jaw to go");
                need(helper, jaw == 0 || sea.ships().isEmpty(), "she's there with " + jaw + " ticks of his jaw to go");
                need(helper, now < 12 + GodzillaEntity.JAW_TICKS + 20, "his jaw's whole, and it hasn't begun: " + him[0].getJawTicks() + ", pending " + him[0].battlePending());
                if (him[0].battle() == null) {
                    return;
                }
                began[0] = now;
                TakaoEncounterController battle = TakaoEncounterController.of(him[0]);
                need(helper, battle != null && battle.ship() != null && !battle.ship().isRemoved() && sea.ships().size() <= 1, "she's not there");
                Vec3 off = battle.ship().position().subtract(him[0].position());
                double far = off.horizontalDistance();
                Vec3 to = boat[0].position().subtract(him[0].position());
                double bearing = Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-off.x, off.z)) - Math.toDegrees(Math.atan2(-to.x, to.z))));
                double speed = battle.battle().plan().shipSpeed(battle.n());
                GodzillaMinusOne.LOGGER.info("[takao battle] begun: she's {} blocks off, {} degrees to one side, at {} blocks a second", Math.round(far), Math.round(bearing), speed);
                need(helper, far > 200.0 && far < 370.0, "she's " + far + " blocks off");
                need(helper, bearing > 35.0 && bearing < 105.0, "she's " + bearing + " degrees to one side of him");
                need(helper, Math.abs(speed - Config.ENCOUNTER_APPROACH.get()) < 0.1, "she comes at " + speed);
                need(helper, him[0].getHealth() > 0.0F, "he's been brought down");
                // (the third of them, which rests pointing astern; the first two point ahead, and she's coming at him)
                trained[0] = (float) battle.ship().guns().turret(2).yaw;
            } else if (began[0] >= 0 && now == began[0] + 60) {
                TakaoEncounterController battle = TakaoEncounterController.of(him[0]);
                need(helper, battle != null && battle.phase() == TakaoEncounterPhase.EMERGING, "he's to be coming up out of the sea");
                need(helper, Math.abs(Mth.wrapDegrees(battle.ship().guns().turret(2).yaw - trained[0])) > 25.0, "her guns aren't turning to him: from " + trained[0] + " to "
                        + battle.ship().guns().turret(2).yaw);
                TakaoEntity ship = battle.ship();
                battle.stop("seen enough");
                need(helper, him[0].battle() == null && ship.isRemoved() && sea.ships().isEmpty(), "stopped, she's to be gone and he himself");
                // the same again: that's his one
                him[0].setHealth(him[0].getMaxHealth());
                inHisMouth(level, him[0]).hurt(shotBy(level, player), 20.0F);
                need(helper, him[0].getJawTicks() > 0 && !him[0].battlePending(), "he's had his battle: there's not to be another");
                TakaoEncounterController.reset(him[0]);
                him[0].setHealth(him[0].getMaxHealth());
                inHisMouth(level, him[0]).hurt(shotBy(level, player), 20.0F);
                need(helper, him[0].battlePending(), "but for the command to have it again");
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ all of it

    /** From first to last, for real: every part of it in turn; he and she shot at all the while for no harm; the boat and her crew whole at the end; he burnt black, making off, and she in pieces. */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_all", timeoutTicks = 2700)
    public static void itPlaysOutFromFirstToLast(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        ServerLevel level = sea.level;
        GodzillaEntity[] him = {null};
        ShinseiMaruEntity[] boat = {null};
        TakaoEncounterController[] battle = {null};
        TakaoEntity[] ship = {null};
        List<TakaoEncounterPhase> phases = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        float[] whole = new float[2];
        double[] off = {0.0};
        int[] shells = {0};
        int[] most = {0};
        long[] began = {0L};
        int[] t = {0};
        helper.onEachTick(() -> {
            if (!sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                him[0] = sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -20.0);
                him[0].setNoAi(false);
                boat[0] = sea.boat(0.0, 44.0);
            }
            if (now < 12) {
                return;
            }
            if (now == 12) {
                him[0].setHealth(him[0].getMaxHealth() * 0.5F);
                battle[0] = TakaoEncounterController.start(level, him[0], sea.surface, 0.0F, 10.0, -1, 0);
                ship[0] = battle[0].ship();
                whole[0] = him[0].getHealth();
                whole[1] = boat[0].damage();
                began[0] = level.getGameTime();
                need(helper, ship[0] != null && him[0].battle() != null, "it's to have begun: " + battle[0].why());
                return;
            }
            if (!battle[0].isOver()) {
                if (phases.isEmpty() || phases.get(phases.size() - 1) != battle[0].phase()) {
                    phases.add(battle[0].phase());
                }
                Vec3 to = battle[0].battle().plan().origin(battle[0].battle().n(level));
                off[0] = Math.max(off[0], him[0].position().distanceTo(to));
                int flying = level.getEntities(ModEntities.TAKAO_SHELL.get(), TakaoShellEntity::isAlive).size();
                shells[0] += flying > most[0] ? 1 : 0;
                most[0] = Math.max(most[0], flying);
                if (now % 40 == 0) {
                    him[0].invulnerableTime = 0;
                    him[0].hurt(level.damageSources().generic(), 1.0E5F);
                    if (!ship[0].isRemoved()) {
                        ship[0].hurt(level.damageSources().generic(), 1.0E5F);
                    }
                    if (!him[0].isAlive() || him[0].getHealth() < whole[0] - 1.0F) {
                        wrong.add("he's hurt at " + Math.round(battle[0].n()) + ": " + him[0].getHealth());
                    }
                    if (battle[0].n() < 1350.0 && (ship[0].isRemoved() || ship[0].isDoomed() || ship[0].isBlownApart())) {
                        wrong.add("she's lost at " + Math.round(battle[0].n()));
                    }
                }
                if (battle[0].n() > 1360.0 && !ship[0].isRemoved() && !ship[0].isBlownApart()) {
                    wrong.add("she's whole at " + Math.round(battle[0].n()));
                }
                if (boat[0].isRemoved() || boat[0].damage() > whole[1]) {
                    wrong.add("the boat's hurt at " + Math.round(battle[0].n()) + ": " + boat[0].damage());
                }
                need(helper, wrong.isEmpty(), String.join("; ", wrong));
                return;
            }
            long took = level.getGameTime() - began[0];
            GodzillaMinusOne.LOGGER.info("[takao battle] over ({}) after {} ticks: {}; never more than {} from where he's to be; {} shells in the air at most", battle[0].why(), took, phases,
                    String.format(Locale.ROOT, "%.2f", off[0]), most[0]);
            need(helper, battle[0].why().equals("played out"), "it ended because: " + battle[0].why() + ", " + phases);
            List<TakaoEncounterPhase> wanted = new ArrayList<>(TakaoEncounterScript.get().phases());
            wanted.remove(TakaoEncounterPhase.COMPLETE);
            List<TakaoEncounterPhase> had = new ArrayList<>(phases);
            had.remove(TakaoEncounterPhase.COMPLETE);
            need(helper, had.equals(wanted), "its parts were " + phases + ", not " + wanted);
            need(helper, Math.abs(took / 20.0 - 95.5) < 2.5, "it took " + took / 20.0 + " seconds");
            need(helper, off[0] < 2.0, "he was " + off[0] + " blocks from where he's to be");
            need(helper, most[0] >= 2, "her guns never fired");
            need(helper, him[0].isAlive() && him[0].battle() == null && him[0].isKeepingAway() && him[0].charred(0.0F) > 0.9, "he's to be alive, burnt, making off: keeping away "
                    + him[0].isKeepingAway() + ", burnt " + him[0].charred(0.0F));
            need(helper, boat[0].isAlive() && boat[0].damage() <= whole[1], "the boat's hurt: " + boat[0].damage());
            need(helper, sea.ships().isEmpty() || sea.ships().get(0).isBlownApart(), "she's whole after it");
            helper.succeed();
        });
    }

    /** Unloaded and saved in the middle of it, he's put back in it where he was, with one of her; not from the beginning, and not twice. */
    @GameTest(template = FLOOR, batch = "gmo_takao_battle_saved", timeoutTicks = 500)
    public static void savedInTheMiddleOfItItGoesOn(GameTestHelper helper) {
        Sea sea = new Sea(helper, 4);
        ServerLevel level = sea.level;
        GodzillaEntity[] him = {null};
        CompoundTag[] saved = {null};
        TakaoEntity[] ship = {null};
        double[] n = {0.0};
        int[] t = {0};
        helper.onEachTick(() -> {
            if (!sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                him[0] = sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -20.0);
                him[0].setNoAi(false);
            } else if (now == 12) {
                TakaoEncounterController.start(level, him[0], sea.surface, 0.0F, 10.0, 1, 300);          // (still where he was, on ground that's kept loaded)
            } else if (now == 40) {
                n[0] = him[0].battle().n(level);
                ship[0] = TakaoEncounterController.of(him[0]).ship();
                need(helper, ship[0] != null && !ship[0].isRemoved() && sea.ships().size() <= 1, "there's to be one of her: " + ship[0] + ", " + sea.ships().size());
                saved[0] = new CompoundTag();
                him[0].saveWithoutId(saved[0]);
                him[0].setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            } else if (now == 50) {
                need(helper, ship[0].isRemoved() && sea.ships().isEmpty(), "he's not there, and she is");
                GodzillaEntity back = ModEntities.GODZILLA.get().create(level);
                back.load(saved[0]);
                back.setUUID(java.util.UUID.randomUUID());
                level.addFreshEntity(back);
                him[0] = back;
            } else if (now > 50 && (him[0].battle() != null || now >= 250)) {
                need(helper, him[0].battle() != null, "it's to go on: he's " + him[0].tickCount + " ticks old, at " + him[0].position());
                TakaoEntity again = TakaoEncounterController.of(him[0]).ship();
                need(helper, again != null && again != ship[0] && !again.isRemoved() && sea.ships().size() <= 1, "she's to be there again: " + again + ", " + sea.ships().size());
                double on = him[0].battle().n(level);
                need(helper, on >= n[0] && on < n[0] + 30.0, "it was at " + n[0] + ", and goes on from " + on);
                TakaoEncounterController.of(him[0]).stop("seen enough");
                helper.succeed();
            }
        });
    }
}
