package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyChaseState;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KaijuBody;
import com.npjt25.godzillaminusone.entity.TakaoDamage;
import com.npjt25.godzillaminusone.entity.TakaoDecks;
import com.npjt25.godzillaminusone.entity.TakaoEggs;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoFate;
import com.npjt25.godzillaminusone.entity.TakaoGuns;
import com.npjt25.godzillaminusone.entity.TakaoHelm;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.entity.TakaoShellEntity;
import com.npjt25.godzillaminusone.item.TakaoItem;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The Takao: how she's put down, how she lies, sails, turns and stops; who's aboard her and what she carries; her guns
 * (where they can fire, how they train, their broadside, what their shells do to each Godzilla); what's done to her, and
 * how she's lost. Afloat for real on seas made for it up in the open air; her helm and her arcs also on paper, by the same
 * code.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class TakaoGameTests {
    private static final String FLOOR = "test_floor";
    private static final int DEPTH = 14;
    /** Just over the bottom, from the surface (any lower, and he's in the floor, and drops through it). */
    private static final double STANDING = -DEPTH + 0.5;

    private static void need(GameTestHelper helper, boolean ok, String otherwise) {
        if (!ok) {
            helper.fail(otherwise);
        }
    }

    private static void near(GameTestHelper helper, String what, double is, double wanted, double within) {
        need(helper, Math.abs(is - wanted) <= within, String.format("%s: %.3f, not %.3f (within %.3f)", what, is, wanted, within));
    }

    /** A sea from (x0, z0) to (x1, z1) of the test, up in the open, its chunks ticking till it's {@link #close}d (which it is as the test ends). */
    private static final class Sea {
        final ServerLevel level;
        final BlockPos base;
        final double surface;
        private final int x0;
        private final int z0;
        private final int x1;
        private final int z1;
        private final List<BlockPos> spots = new ArrayList<>();
        private int[] deep;

        Sea(GameTestHelper helper, int x0, int z0, int x1, int z1) {
            this(helper, x0, z0, x1, z1, 0);
        }

        /** ({@code round}: how much further it's loaded all round.) */
        Sea(GameTestHelper helper, int x0, int z0, int x1, int z1, int round) {
            this.level = helper.getLevel();
            this.base = ShinseiMaruGameTests.base(helper);
            this.surface = this.base.getY() + DEPTH + 8.0 / 9.0;
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
            for (int cx = (this.base.getX() + x0 - 1 - round) >> 4; cx <= (this.base.getX() + x1 + 1 + round) >> 4; cx++) {
                for (int cz = (this.base.getZ() + z0 - 1 - round) >> 4; cz <= (this.base.getZ() + z1 + 1 + round) >> 4; cz++) {
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, this.base.getY(), cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            clear();
            fill(x0, z0, x1, z1, DEPTH, false);
            MobGriefing.whenOver(helper, this::close);
        }

        /** (Straight into the chunks: a block at a time, each told to its neighbours, would take all day.) */
        private void fill(int x0, int z0, int x1, int z1, int depth, boolean gone) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    int bx = this.base.getX() + x;
                    int bz = this.base.getZ() + z;
                    LevelChunk chunk = this.level.getChunk(bx >> 4, bz >> 4);
                    boolean edge = x < x0 || x > x1 || z < z0 || z > z1;
                    for (int y = 0; y <= DEPTH; y++) {
                        int by = this.base.getY() + y;
                        BlockState state = gone ? air : edge || y <= DEPTH - depth ? Blocks.BEDROCK.defaultBlockState() : Blocks.WATER.defaultBlockState();
                        chunk.getSection(chunk.getSectionIndex(by)).setBlockState(bx & 15, SectionPos.sectionRelative(by), bz & 15, state, false);
                    }
                    chunk.setUnsaved(true);
                }
            }
        }

        /** The water gone, the bottom left. (With that gone too she falls to the world underneath, and rides whatever sea she finds there.) */
        void drain() {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = this.x0; x <= this.x1; x++) {
                for (int z = this.z0; z <= this.z1; z++) {
                    int bx = this.base.getX() + x;
                    int bz = this.base.getZ() + z;
                    LevelChunk chunk = this.level.getChunk(bx >> 4, bz >> 4);
                    for (int by = this.base.getY() + 1; by <= this.base.getY() + DEPTH; by++) {
                        chunk.getSection(chunk.getSectionIndex(by)).setBlockState(bx & 15, SectionPos.sectionRelative(by), bz & 15, air, false);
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
                if (!(e instanceof Player) && (e instanceof TakaoEntity || e instanceof TakaoShellEntity || e.getType().getDescriptionId().contains(GodzillaMinusOne.MODID)
                        || e instanceof ArmorStand)) {
                    old.add(e);
                }
            });
            old.forEach(Entity::discard);
        }

        Vec3 at(double x, double up, double z) {
            return new Vec3(this.base.getX() + 0.5 + x, this.surface + up, this.base.getZ() + 0.5 + z);
        }

        TakaoEntity ship(double x, double z, float yaw) {
            TakaoEntity ship = ModEntities.TAKAO.get().create(this.level);
            Vec3 at = at(x, 0.0, z);
            ship.moveTo(at.x, at.y, at.z, yaw, 0.0F);
            this.level.addFreshEntity(ship);
            return ship;
        }

        <T extends GodzillaEntity> T godzilla(EntityType<T> type, double x, double up, double z, boolean ai) {
            T g = type.create(this.level);
            Vec3 at = at(x, up, z);
            g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            this.level.addFreshEntity(g);
            g.skipIntro();
            g.setNoAi(!ai);
            g.setPersistenceRequired();
            return g;
        }

        /** {@code more} blocks deeper from (x0, z0) to (x1, z1) of it. */
        Sea deeper(int x0, int z0, int x1, int z1, int more) {
            this.deep = new int[] {x0, z0, x1, z1, more};
            dig(false);
            return this;
        }

        private void dig(boolean gone) {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int x = this.deep[0] - 1; x <= this.deep[2] + 1; x++) {
                for (int z = this.deep[1] - 1; z <= this.deep[3] + 1; z++) {
                    int bx = this.base.getX() + x;
                    int bz = this.base.getZ() + z;
                    LevelChunk chunk = this.level.getChunk(bx >> 4, bz >> 4);
                    boolean edge = x < this.deep[0] || x > this.deep[2] || z < this.deep[1] || z > this.deep[3];
                    for (int y = -this.deep[4]; y <= 0; y++) {
                        int by = this.base.getY() + y;
                        BlockState state = gone ? air : edge || y == -this.deep[4] ? Blocks.BEDROCK.defaultBlockState() : Blocks.WATER.defaultBlockState();
                        chunk.getSection(chunk.getSectionIndex(by)).setBlockState(bx & 15, SectionPos.sectionRelative(by), bz & 15, state, false);
                    }
                    chunk.setUnsaved(true);
                }
            }
        }

        private void close() {
            clear();
            fill(this.x0, this.z0, this.x1, this.z1, DEPTH, true);
            if (this.deep != null) {
                dig(true);
            }
            ChunkWaits.release(this.level, this.base, this.spots);
        }
    }

    // ------------------------------------------------------------------ on paper

    /** Her engines, her rudder and her weight, at the figures she's to have. */
    @GameTest(template = FLOOR, batch = "gmo_takao_paper")
    public static void herHelmKeepsToItsFigures(GameTestHelper helper) {
        TakaoHelm helm = new TakaoHelm();
        double gone = 0.0;
        for (int t = 1; t <= 600; t++) {
            helm.step(TakaoHelm.Throttle.FULL, 1.0, false, 0.0);
            gone += helm.speed / 20.0;
            if (t % 100 == 0) {
                near(helper, "speed after " + t + " ticks", helm.speed, 16.0 * t / 600.0, 0.05);
            }
        }
        near(helper, "how far she's gone in reaching full speed", gone, 240.0, 4.0);
        // each notch of the telegraph
        double[] wanted = {-5.0, -2.5, -1.25, 0.0, 1.6, 4.0, 8.0, 12.0, 16.0};
        for (TakaoHelm.Throttle notch : TakaoHelm.Throttle.values()) {
            TakaoHelm h = new TakaoHelm();
            for (int t = 0; t < 1200; t++) {
                h.step(notch, 1.0, false, 0.0);
            }
            near(helper, notch + "'s speed", h.speed, wanted[notch.ordinal()], 0.01);
        }
        // her engines stopped, she takes about forty seconds to lose her way; astern, less; and never turns about at once
        TakaoHelm coasting = new TakaoHelm();
        coasting.speed = 16.0;
        int t = 0;
        while (coasting.speed > 0.0 && t < 2000) {
            coasting.step(TakaoHelm.Throttle.STOP, 1.0, false, 0.0);
            t++;
        }
        near(helper, "ticks to a stop by herself", t, 800, 20);
        TakaoHelm astern = new TakaoHelm();
        astern.speed = 16.0;
        int back = 0;
        double was = 16.0;
        while (astern.speed > -4.99 && back < 3000) {
            astern.step(TakaoHelm.Throttle.FULL_ASTERN, 1.0, false, 0.0);
            need(helper, was - astern.speed < 0.08, "her speed dropped by " + (was - astern.speed) + " in a tick");
            need(helper, !(was > 0.0 && astern.speed < 0.0), "straight from ahead to astern");
            was = astern.speed;
            back++;
            if (astern.speed == 0.0 && t > 0) {
                need(helper, back < t * 0.6, "full astern, still " + back + " ticks to a stop");
                t = 0;
            }
        }
        need(helper, back < 3000, "never went astern");
        // no turning on the spot; and how fast she turns by her speed
        TakaoHelm still = new TakaoHelm();
        for (int i = 0; i < 400; i++) {
            still.step(TakaoHelm.Throttle.STOP, 1.0, false, 1.0);
            need(helper, still.turning == 0.0, "turning on the spot");
        }
        double[][] rates = {{1.6, 0.6}, {4.0, 1.2}, {8.0, 2.2}, {12.0, 3.0}, {16.0, 3.5}};
        for (double[] rate : rates) {
            TakaoHelm h = new TakaoHelm();
            h.settings = new TakaoHelm.Settings(16.0, 5.0, 30.0, 40.0, 3.5, 35.0, 3.0);
            for (int i = 0; i < 600; i++) {
                h.speed = rate[0];
                h.step(TakaoHelm.Throttle.FULL, 1.0, false, 1.0);
            }
            near(helper, "how fast she turns at " + rate[0], h.turning, rate[1], 0.12);
        }
        // half round at full speed, from when her rudder's right over: 51 to 55 seconds; and she leans out of it, never over 3 degrees
        TakaoHelm turning = new TakaoHelm();
        turning.speed = 16.0;
        int over = 0;
        while (Math.abs(turning.rudder) < 34.99) {
            turning.step(TakaoHelm.Throttle.FULL, 1.0, false, 1.0);
            over++;
        }
        near(helper, "ticks to put her rudder right over", over, 60, 3);
        double round = 0.0;
        double lean = 0.0;
        int took = 0;
        while (round < 180.0 && took < 3000) {
            turning.step(TakaoHelm.Throttle.FULL, 1.0, false, 1.0);
            round += turning.turning / 20.0;
            lean = Math.min(lean, turning.heel);
            took++;
        }
        need(helper, took >= 1020 && took <= 1100, "half round in " + took / 20.0 + " s, not 51 to 55");
        need(helper, lean < -1.5 && lean >= -3.0, "leaning " + lean + " degrees in a turn to starboard (to port: less than 0)");
        need(helper, turning.speed < 15.9 && turning.speed > 14.5, "her speed in the turn: " + turning.speed);
        int centred = 0;
        while (Math.abs(turning.rudder) > 0.01) {
            turning.step(TakaoHelm.Throttle.FULL, 1.0, false, 0.0);
            centred++;
        }
        near(helper, "ticks to centre her rudder", centred, 50, 3);
        need(helper, turning.turning > 1.0, "her turning gone at once as her rudder's centred: " + turning.turning);
        helper.succeed();
    }

    /** Every way any of her guns may fire is clear of her; all ten barrels bear on either beam; none fires through her bridge. */
    @GameTest(template = FLOOR, batch = "gmo_takao_paper")
    public static void herGunsNeverFireThroughHer(GameTestHelper helper) {
        TakaoShape shape = TakaoShape.get();
        int ways = 0;
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            for (double yaw = -180.0; yaw < 180.0; yaw += 3.0) {
                for (double pitch : new double[] {-6.0, 0.0, 4.0, 10.0, 25.0, 45.0, 62.0}) {
                    if (!shape.canFire(i, yaw, pitch)) {
                        continue;
                    }
                    ways++;
                    Vec3 along = TakaoGuns.along(yaw, pitch);
                    for (int side = -1; side <= 1; side += 2) {
                        Vec3 muzzle = TakaoGuns.muzzle(i, yaw, pitch, side);
                        Vec3 hit = shape.clip(muzzle.add(along.scale(0.5)), muzzle.add(along.scale(220.0)));
                        need(helper, hit == null, "turret " + (i + 1) + ", trained " + yaw + ", raised " + pitch + ", fires into her at " + hit);
                    }
                }
            }
            for (double beam : new double[] {-90.0, 90.0}) {
                need(helper, shape.canFire(i, beam, 3.0), "turret " + (i + 1) + " can't fire on the beam (" + beam + ")");
            }
            need(helper, shape.canFire(i, TakaoGuns.rest(i), 0.0) || shape.leastPitch(i, TakaoGuns.rest(i)) < 0.0, "turret " + (i + 1) + " rests in her at " + TakaoGuns.rest(i));
        }
        need(helper, shape.canFire(0, 0.0, 4.0) && shape.canFire(1, 0.0, 6.0), "her two foremost turrets can't fire ahead");
        need(helper, shape.canFire(3, 180.0, 6.0) && shape.canFire(4, 180.0, 2.0), "her two aftermost turrets can't fire astern");
        need(helper, !shape.canFire(2, 0.0, 0.0) || TakaoShape.TURRET_UP[2] > TakaoShape.TURRET_UP[1], "turret 3 fires through turret 2");
        for (int i = 0; i < 3; i++) {
            need(helper, !shape.canFire(i, 180.0, 0.0), "turret " + (i + 1) + " fires through her bridge");
        }
        need(helper, ways > 1500, "hardly any way her guns can fire: " + ways);
        // from the muzzles as they're drawn: 10 blocks along from their trunnions, two barrels about 4 apart
        Vec3 a = TakaoGuns.muzzle(0, 30.0, 20.0, -1);
        Vec3 b = TakaoGuns.muzzle(0, 30.0, 20.0, 1);
        near(helper, "how far apart her barrels are", a.distanceTo(b), TakaoShape.APART * 2.0, 0.01);
        near(helper, "how long her barrels are", a.add(b).scale(0.5).distanceTo(TakaoGuns.trunnion(0, 30.0)), TakaoShape.BARREL, 0.01);
        helper.succeed();
    }

    /** Going down, she never stops short, comes back up or jumps. */
    @GameTest(template = FLOOR, batch = "gmo_takao_paper")
    public static void sheGoesDownWithoutAJump(GameTestHelper helper) {
        for (int fate : new int[] {TakaoFate.SINKING, TakaoFate.ATOMIC}) {
            int ticks = fate == TakaoFate.SINKING ? 600 : 200;
            TakaoFate.Lie was = TakaoFate.lie(fate, 0.0);
            near(helper, "how deep she is as it begins", was.depth(), 0.0, 1.0E-6);
            for (int t = 1; t <= ticks; t++) {
                TakaoFate.Lie now = TakaoFate.lie(fate, t / (double) ticks);
                need(helper, now.depth() >= was.depth() - 1.0E-9 && now.list() >= was.list() - 1.0E-9, "she comes back up at tick " + t);
                need(helper, now.depth() - was.depth() < 1.6 && now.list() - was.list() < 0.35, "she jumps at tick " + t);
                was = now;
            }
            need(helper, was.depth() > 60.0, "she isn't out of sight at the end: " + was.depth());
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------ put down

    @GameTest(template = FLOOR, batch = "gmo_takao_place", timeoutTicks = 600)
    public static void sheIsPutDownWhereTheresRoomAndNowhereElse(GameTestHelper helper) {
        Sea sea = new Sea(helper, -45, -120, 45, 130);
        Player player = helper.makeMockPlayer();
        TakaoEntity[] ship = {null};
        Vec3[] at = {null};
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                Vec3 there = sea.at(0.0, 0.0, 0.0);
                player.setPos(there.x, there.y, there.z);
                player.setYRot(0.0F);
                TakaoItem.Placed placed = TakaoItem.place(sea.level, sea.at(0.0, 0.0, 3.0), 0.0F, player);
                need(helper, placed.ship() != null, "not put down in open sea: " + placed.trouble());
                ship[0] = placed.ship();
                near(helper, "her waterline", ship[0].getY(), sea.surface, 0.15);
                near(helper, "her heading", Mth.wrapDegrees(ship[0].getYRot()), 0.0, 0.01);
                Vec3 on = new Vec3(ship[0].getX() - player.getX(), 0.0, ship[0].getZ() - player.getZ());
                need(helper, Math.abs(on.x) > 12.0 || Math.abs(on.z) > 102.0, "put down on top of whoever put her there: " + on);
                // another won't go in on top of her, nor on land, nor where it's too shallow
                need(helper, TakaoItem.place(sea.level, ship[0].position(), 0.0F, null).ship() == null, "a second one put down in the first");
                TakaoItem.Placed across = TakaoItem.place(sea.level, sea.at(0.0, 0.0, 0.0), 90.0F, null);
                need(helper, across.ship() == null, "put down across a sea she doesn't fit in");
                TakaoItem.Placed dry = TakaoItem.place(sea.level, sea.at(0.0, 30.0, 0.0), 0.0F, null);
                need(helper, dry.ship() == null && dry.trouble() == TakaoItem.Trouble.NO_WATER, "put down in the air: " + dry.trouble());
                at[0] = ship[0].position();
            } else if (now == 200) {
                TakaoEntity s = ship[0];
                need(helper, !s.isRemoved() && s.position().distanceTo(at[0]) < 0.02, "she's drifted " + s.position().distanceTo(at[0]));
                need(helper, !s.areEnginesOn() && s.getThrottle() == TakaoHelm.Throttle.STOP && s.getSpeed() == 0.0, "her engines are on");
                need(helper, s.getMode() == TakaoGuns.Mode.HOLD_FIRE, "not holding her fire: " + s.getMode());
                for (int i = 0; i < TakaoShape.TURRETS; i++) {
                    near(helper, "turret " + (i + 1) + " at rest", Mth.wrapDegrees(s.guns().turret(i).yaw - TakaoGuns.rest(i)), 0.0, 0.1);
                }
                near(helper, "her health", s.getHullIntegrity(), 1.0, 1.0E-6);
                s.discard();
                sea.fill(sea.x0, sea.z0, sea.x1, sea.z1, 6, false);
                TakaoItem.Placed shallow = TakaoItem.place(sea.level, sea.at(0.0, 0.0, 0.0), 0.0F, null);
                need(helper, shallow.ship() == null && shallow.trouble() == TakaoItem.Trouble.NO_ROOM, "put down in six blocks of water: " + shallow.trouble());
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ under way

    /** From a standstill to full speed in 600 ticks; what stands on her deck goes with her; and at the far shore she stops, and doesn't go through it. */
    @GameTest(template = FLOOR, batch = "gmo_takao_sail", timeoutTicks = 1900)
    public static void sheSailsWithWhatsOnHerAndStopsAtTheShore(GameTestHelper helper) {
        Sea sea = new Sea(helper, -40, -110, 40, 440);
        TakaoEntity ship = sea.ship(0.0, 0.0, 0.0F);
        ArmorStand[] stood = {null, null};
        Vec3[] put = {null, null};
        int[] t = {0};
        double[] low = {0.0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                // one amidships on her main deck, one up on her bridge
                double[][] spots = {{6.5, 6.1, 40.0}, {0.0, 26.1, 18.0}};
                for (int i = 0; i < 2; i++) {
                    double floor = TakaoShape.get().floor(spots[i][0], spots[i][2], spots[i][1] + 1.0);
                    need(helper, !Double.isNaN(floor), "no deck at " + spots[i][0] + ", " + spots[i][2]);
                    Vec3 at = ship.pose().at(spots[i][0], floor + 0.05, spots[i][2]);
                    stood[i] = new ArmorStand(sea.level, at.x, at.y, at.z);
                    sea.level.addFreshEntity(stood[i]);
                }
            } else if (now == 40) {
                for (int i = 0; i < 2; i++) {
                    put[i] = ship.pose().on(stood[i].position());
                    double floor = TakaoShape.get().floor(put[i].x, put[i].z, put[i].y + 0.5);
                    near(helper, "how high the one put on her stands over her deck", put[i].y - floor, 0.0, 0.12);
                }
                ship.autopilot(true, TakaoHelm.Throttle.FULL, 0.0);
            } else if (now > 40) {
                for (int i = 0; i < 2; i++) {
                    Vec3 on = ship.pose().on(stood[i].position());
                    need(helper, stood[i].isAlive() && on.distanceTo(put[i]) < 0.35, "what stood on her has slid from " + put[i] + " to " + on + ", " + now + " ticks in, at "
                            + ship.getSpeed() + " blocks a second");
                }
                if (now == 40 + 660) {
                    // (ten ticks and a bit of raising steam first)
                    near(helper, "her speed after 33 seconds", ship.getSpeed(), 16.0, 0.05);
                    double gone = ship.getZ() - sea.at(0.0, 0.0, 0.0).z;
                    need(helper, gone > 235.0 && gone < 300.0, "gone " + gone + " blocks");
                    near(helper, "how far she's gone aside", ship.getX() - sea.at(0.0, 0.0, 0.0).x, 0.0, 0.01);
                    low[0] = ship.getHullIntegrity();
                }
                if (now > 40 + 700 && ship.getSpeed() == 0.0) {
                    double bow = ship.getZ() + TakaoShape.HALF - sea.at(0.0, 0.0, 440.5).z;
                    need(helper, bow < 0.6 && bow > -4.0, "stopped with her bow " + bow + " past the shore");
                    need(helper, ship.getHullIntegrity() < low[0], "run ashore at full speed, and not a scratch");
                    helper.succeed();
                }
            }
        });
    }

    /** Hard over, she comes round, her stern swinging out, and what stands on her comes round with her. */
    @GameTest(template = FLOOR, batch = "gmo_takao_turn", timeoutTicks = 1200)
    public static void sheTurnsAndWhatsOnHerTurnsWithHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, -270, -130, 60, 310);     // (she comes round in a circle of some 230 blocks)
        TakaoEntity ship = sea.ship(0.0, -10.0, 0.0F);
        ArmorStand[] stood = {null};
        Vec3[] put = {null};
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                ship.helm().speed = 12.0;
                ship.autopilot(true, TakaoHelm.Throttle.THREE_QUARTER, 1.0);
                double floor = TakaoShape.get().floor(6.0, 60.0, 7.0);
                Vec3 at = ship.pose().at(6.0, floor + 0.05, 60.0);
                stood[0] = new ArmorStand(sea.level, at.x, at.y, at.z);
                sea.level.addFreshEntity(stood[0]);
            } else if (now == 20) {
                put[0] = ship.pose().on(stood[0].position());
            } else if (now > 20) {
                Vec3 on = ship.pose().on(stood[0].position());
                need(helper, on.distanceTo(put[0]) < 0.4, "what stood on her has slid from " + put[0] + " to " + on + " as she turned");
                if (now == 500) {
                    float round = Mth.wrapDegrees(ship.getYRot());
                    need(helper, round > 45.0F && round < 85.0F, "she's come round " + round + " degrees to starboard in 25 seconds");
                    // (the waves in her can lean her a little the other way)
                    need(helper, ship.helm().heel < -1.0 && ship.pose().roll() < ship.helm().heel + 1.7, "she leans into her turn: " + ship.helm().heel + ", "
                            + ship.pose().roll());
                    helper.succeed();
                }
            }
        });
    }

    /** At rest on the sea she moves with it, gently; run dry, she doesn't. */
    @GameTest(template = FLOOR, batch = "gmo_takao_waves", timeoutTicks = 1600)
    public static void sheMovesGentlyWithTheWaves(GameTestHelper helper) {
        Sea sea = new Sea(helper, -45, -110, 45, 110);
        TakaoEntity ship = sea.ship(0.0, 0.0, 0.0F);
        double[] low = {9.0, 9.0, 9.0};
        double[] high = {-9.0, -9.0, -9.0};
        double[] last = {Double.NaN, 0.0};
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            double bow = ship.pose().at(0.0, 0.0, 100.0).y - sea.surface;
            double[] is = {ship.pose().roll(), ship.pose().pitch(), bow};
            if (now >= 20 && now < 620 || now >= 1200) {
                for (int i = 0; i < 3; i++) {
                    low[i] = Math.min(low[i], is[i]);
                    high[i] = Math.max(high[i], is[i]);
                }
            }
            if (now > 20 && now < 620) {
                last[1] = Math.max(last[1], Math.abs(bow - last[0]));
            }
            last[0] = bow;
            if (now == 620) {
                String how = String.format("she rolls %.2f to %.2f and pitches %.2f to %.2f degrees, her bow %.2f to %.2f blocks up, %.3f a tick at most", low[0], high[0],
                        low[1], high[1], low[2], high[2], last[1]);
                GodzillaMinusOne.LOGGER.info("takao: at rest {}", how);
                need(helper, high[0] - low[0] > 1.4 && high[2] - low[2] > 0.9, "nobody'd see it: " + how);
                need(helper, high[0] < 1.7 && low[0] > -1.7 && high[2] < 1.6 && low[2] > -1.6 && last[1] < 0.05, "too much: " + how);
                near(helper, "her waterline", ship.getY(), sea.surface, 0.15);
                sea.drain();
                java.util.Arrays.fill(low, 999.0);
                java.util.Arrays.fill(high, -999.0);
            } else if (now == 1300) {
                need(helper, high[0] - low[0] < 0.05 && high[1] - low[1] < 0.05, "dry, she still rolls " + (high[0] - low[0]) + " and pitches " + (high[1] - low[1])
                        + ", lying " + (ship.getY() - sea.surface) + " blocks from where the sea was");
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ her crew

    /** An egg used on her deck puts a small creature there, a giant in the sea off her; and it's used up. */
    @GameTest(template = FLOOR, batch = "gmo_takao_eggs", timeoutTicks = 600)
    public static void spawnEggsWorkAboardHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, -110, -110, 30, 110);
        TakaoEntity ship = sea.ship(0.0, 0.0, 0.0F);
        Player player = GhidorahGameTests.survivalPlayer(helper);
        Entity[] out = {null, null};
        List<ArmorStand> stands = new ArrayList<>();
        int[] t = {0};
        MobGriefing.whenOver(helper, () -> {
            for (Entity e : out) {
                if (e != null) {
                    e.discard();
                }
            }
        });
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            double floor = TakaoShape.get().floor(6.5, 36.0, 8.0);
            if (now == 5) {
                Vec3 at = ship.pose().at(4.5, floor, 36.0);
                player.setPos(at.x, at.y, at.z);
                player.setYRot(90.0F);      // (out to starboard)
                ItemStack egg = new ItemStack(Items.HUSK_SPAWN_EGG, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, egg);
                out[0] = TakaoEggs.use(sea.level, ship, player, InteractionHand.MAIN_HAND, new Vec3(6.5, floor, 36.0));
                need(helper, out[0] instanceof Husk && egg.getCount() == 1, "on her deck: " + out[0] + ", and " + egg.getCount() + " eggs left of 2");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GODZILLA_MINUS_ZERO_SPAWN_EGG.get()));
                out[1] = TakaoEggs.use(sea.level, ship, player, InteractionHand.MAIN_HAND, new Vec3(6.5, floor, 36.0));
                need(helper, out[1] instanceof GodzillaMinusZeroEntity && player.getMainHandItem().isEmpty(), "off her: " + out[1]);
                Vec3 on = ship.pose().on(out[1].position());
                need(helper, on.x > 55.0 && on.x < 80.0 && Math.abs(on.z - 36.0) < 6.0, "he's put at " + on + " on her");
                near(helper, "how high he's put", out[1].getY(), sea.surface, 1.1);
                out[1].discard();
            }
            if (now >= 5 && now < 17) {
                // whatever moment something comes aboard at, it stays there
                Vec3 at = ship.pose().at(6.5, floor + 0.02, 40.0);
                stands.add(new ArmorStand(sea.level, at.x, at.y, at.z));
                sea.level.addFreshEntity(stands.get(stands.size() - 1));
            } else if (now == 40) {
                for (int i = 0; i < stands.size(); i++) {
                    Vec3 on = ship.pose().on(stands.get(i).position());
                    need(helper, Math.abs(on.y - TakaoShape.get().floor(6.5, 40.0, 8.0)) < 0.3, "put on her deck at tick " + (5 + i) + ", it's at " + on);
                }
                Vec3 on = ship.pose().on(out[0].position());
                need(helper, out[0].isAlive() && Math.abs(on.x) < 10.5 && Math.abs(on.y - floor) < 1.5, "the husk's at " + on + " on her");
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_takao_crew", timeoutTicks = 600)
    public static void twelveCanBoardHerEachWithTheirOwnSeat(GameTestHelper helper) {
        Sea sea = new Sea(helper, -30, -110, 30, 110);
        TakaoEntity ship = sea.ship(0.0, 0.0, 0.0F);
        List<Player> crew = new ArrayList<>();
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                for (int i = 0; i < 13; i++) {
                    Player p = helper.makeMockPlayer();
                    p.setUUID(java.util.UUID.randomUUID());
                    p.setPos(ship.getX(), ship.getY() + 8.0, ship.getZ());
                    boolean on = p.startRiding(ship);
                    need(helper, on == i < 12, "player " + (i + 1) + (on ? " got a thirteenth seat" : " couldn't board"));
                    crew.add(p);
                }
                need(helper, ship.helmsman() == crew.get(0), "the first aboard isn't her captain");
                need(helper, ship.directsGuns(crew.get(0)) && ship.directsGuns(crew.get(1)) && !ship.directsGuns(crew.get(9)), "who directs her guns");
                for (int i = 0; i < TakaoShape.TURRETS; i++) {
                    Player gunner = crew.get(TakaoEntity.GUNNERS + i);
                    need(helper, ship.gunner(i) == gunner && ship.controls(gunner, i) && !ship.controls(crew.get(0), i), "turret " + (i + 1) + " isn't its own gunner's");
                }
            } else if (now == 5) {
                for (int i = 0; i < 12; i++) {
                    Vec3 on = ship.pose().on(crew.get(i).position());
                    Vec3 seat = ship.place(ship.seatOf(crew.get(i)));
                    need(helper, on.distanceTo(seat) < 0.2, "seat " + (i + 1) + " is at " + seat + ", and whoever's in it at " + on);
                    double floor = TakaoShape.get().floor(seat.x, seat.z, seat.y + 0.3);
                    near(helper, "how far seat " + (i + 1) + " is over what's under it", seat.y - floor, 0.0, 0.6);
                }
                // a gunner gone, his turret's the captain's again; and he's left standing on her
                Player gunner = crew.get(TakaoEntity.GUNNERS);
                gunner.stopRiding();
                need(helper, ship.controls(crew.get(0), 0), "turret 1 is nobody's, its gunner gone");
                Vec3 on = ship.pose().on(gunner.position());
                need(helper, !Double.isNaN(TakaoShape.get().floor(on.x, on.z, on.y + 0.5)) && on.y > 5.0, "put off her at " + on);
                // the captain gone too, her navigation officer has her
                crew.get(0).stopRiding();
                need(helper, ship.helmsman() == crew.get(TakaoEntity.NAVIGATION), "nobody at her helm, with her navigation officer aboard");
                crew.forEach(Entity::stopRiding);
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ her guns

    /** Set to find him herself: every turret comes round, and the broadside's ten shells, a quarter of a second between turrets, hurt him by what they should; and not again till they've loaded. */
    @GameTest(template = FLOOR, batch = "gmo_takao_guns", timeoutTicks = 1500)
    public static void herBroadsideHitsMinusOne(GameTestHelper helper) {
        broadside(helper, false);
    }

    @GameTest(template = FLOOR, batch = "gmo_takao_guns_zero", timeoutTicks = 1500)
    public static void herBroadsideHitsMinusZero(GameTestHelper helper) {
        broadside(helper, true);
    }

    private static void broadside(GameTestHelper helper, boolean minusZero) {
        // (Minus One to port of her: +x, with her heading +z; Minus Zero to starboard)
        Sea sea = minusZero ? new Sea(helper, -150, -110, 30, 110) : new Sea(helper, -30, -110, 150, 110);
        TakaoEntity ship = sea.ship(minusZero ? 10.0 : -10.0, 0.0, 0.0F);
        GodzillaEntity g = minusZero ? sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), -120.0, -12.0, 10.0, false)
                : sea.godzilla(ModEntities.GODZILLA.get(), 120.0, -12.0, 10.0, false);
        int[] t = {0};
        int[] firedAt = {0};
        int[] last = {0};
        float[] had = {0.0F};
        List<Integer> when = new ArrayList<>();
        double body = (minusZero ? Config.TAKAO_ZERO_BODY : Config.TAKAO_ONE_BODY).get() / 100.0;
        double mouth = (minusZero ? Config.TAKAO_ZERO_MOUTH : Config.TAKAO_ONE_MOUTH).get() / 100.0;
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 5) {
                // what a shell's to do, wherever it hits him
                float most = g.getMaxHealth();
                near(helper, "a shell on his body", TakaoShellEntity.damageTo(g, KaijuBody.Region.BODY) / most, minusZero ? 0.0025 : 0.005, 1.0E-5);
                near(helper, "a shell on his head", TakaoShellEntity.damageTo(g, KaijuBody.Region.HEAD) / most, minusZero ? 0.005 : 0.01, 1.0E-5);
                near(helper, "a shell in his mouth", TakaoShellEntity.damageTo(g, KaijuBody.Region.MOUTH) / most, minusZero ? 0.0075 : 0.015, 1.0E-5);
            }
            if (now < 60) {
                need(helper, ship.guns().fired() == 0 && ship.guns().target() == null, "holding her fire, she fires");
                return;
            }
            if (now == 60) {
                had[0] = g.getHealth();
                ship.guns().setMode(minusZero ? TakaoGuns.Mode.MINUS_ONE_ONLY : TakaoGuns.Mode.MINUS_ZERO_ONLY);
            }
            if (now == 100) {
                need(helper, ship.guns().target() == null, "after the wrong one of them");
                ship.guns().setMode(TakaoGuns.Mode.AUTOMATIC);
            }
            int fired = ship.guns().fired() / 2;
            if (fired > last[0]) {
                need(helper, fired == last[0] + 1 && ship.guns().fired() % 2 == 0, "not one turret's two barrels in one tick: " + last[0] + " turrets, then " + ship.guns().fired() + " shells");
                fromHerMuzzles(helper, sea, ship, g);
                when.add(now);
                last[0] = fired;
                if (firedAt[0] == 0) {
                    firedAt[0] = now;
                }
            }
            if (firedAt[0] == 0) {
                need(helper, now < 900, "she hasn't fired in 40 seconds: " + states(ship) + ", target " + ship.guns().target());
                return;
            }
            if (now == firedAt[0] + 110) {
                need(helper, when.size() == 5, when.size() + " turrets fired, not 5: " + states(ship));
                for (int i = 1; i < 5; i++) {
                    near(helper, "ticks between turrets", when.get(i) - when.get(i - 1), 5, 1);
                }
                double lost = (had[0] - g.getHealth()) / g.getMaxHealth();
                need(helper, lost >= 8 * body * 0.99 && lost <= 10 * mouth * 1.01, "ten shells cost him " + lost * 100.0 + "% of his health");
                need(helper, ship.guns().turret(0).reload > 0, "loaded again already");
            }
            if (now > firedAt[0] + 110 && when.size() > 5) {
                need(helper, when.get(5) - when.get(0) >= 160, "fired again after " + (when.get(5) - when.get(0)) + " ticks, not the 160 loading takes");
                need(helper, ship.getHullIntegrity() == 1.0F, "her own shells hit her");
                if (minusZero) {
                    helper.succeed();
                    return;
                }
                // (all but dead: her next shells bring him down as anything would, into his own defeat, not out of the world)
                if (g.isActive() && g.getHealth() > 5.0F) {
                    g.setHealth(5.0F);
                }
                if (!g.isActive()) {
                    need(helper, !g.isRemoved() && g.getPhase() != GodzillaEntity.Phase.ACTIVE, "brought down by her shells, he's " + g.getPhase());
                    helper.succeed();
                }
            }
        });
    }

    /** The two shells just fired: each from the end of one of a turret's barrels, along it. */
    private static void fromHerMuzzles(GameTestHelper helper, Sea sea, TakaoEntity ship, GodzillaEntity at) {
        int fresh = 0;
        for (TakaoShellEntity shell : sea.level.getEntitiesOfClass(TakaoShellEntity.class, new AABB(ship.position(), ship.position()).inflate(320.0), e -> e.tickCount == 0)) {
            fresh++;
            double near = 1.0E9;
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                TakaoGuns.Turret turret = ship.guns().turret(i);
                for (int side = -1; side <= 1; side += 2) {
                    near = Math.min(near, ship.pose().at(TakaoGuns.muzzle(i, turret.yaw, turret.pitch, side)).distanceTo(shell.position()));
                }
            }
            need(helper, near < 0.3, "a shell fired from " + near + " blocks off the nearest of her muzzles");
            Vec3 way = shell.velocity().normalize();
            double along = way.dot(at.position().add(0.0, 20.0, 0.0).subtract(shell.position()).multiply(1.0, 0.0, 1.0).normalize());
            need(helper, along > 0.9, "a shell not going his way: " + way);
            near(helper, "how fast a shell goes, blocks a tick", shell.velocity().length(), 5.0, 0.1);
        }
        need(helper, fresh == 2, fresh + " shells just fired, not 2");
    }

    /** On the move, both of them: she's under way, and he's crossing in front of her guns; they allow for it. */
    @GameTest(template = FLOOR, batch = "gmo_takao_moving", timeoutTicks = 1200)
    public static void herGunsAllowForHowBothOfThemMove(GameTestHelper helper) {
        Sea sea = new Sea(helper, -30, -110, 160, 320);
        TakaoEntity ship = sea.ship(-10.0, 0.0, 0.0F);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA.get(), 130.0, -12.0, -40.0, false);
        int[] t = {0};
        float[] had = {0.0F};
        int[] hits = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                ship.helm().speed = 8.0;
                ship.autopilot(true, TakaoHelm.Throttle.HALF, 0.0);
                ship.guns().setMode(TakaoGuns.Mode.AUTOMATIC);
                had[0] = g.getHealth();
            }
            // (six blocks a second along the shore, the other way about from her every so often)
            g.setPos(g.getX(), g.getY(), g.getZ() + 0.3);
            if (g.getHealth() < had[0]) {
                hits[0] += Math.round((had[0] - g.getHealth()) / g.getMaxHealth() / 0.005F);
                had[0] = g.getHealth();
            }
            if (ship.guns().fired() >= 20 && now > 100 && sea.level.getEntitiesOfClass(TakaoShellEntity.class, new AABB(ship.position(), ship.position()).inflate(320.0)).isEmpty()) {
                GodzillaMinusOne.LOGGER.info("[takao] under way, at one moving: {} shells fired, {} body hits' worth of damage", ship.guns().fired(), hits[0]);
                need(helper, hits[0] >= ship.guns().fired() * 0.8, "only " + hits[0] + " hits' worth of damage from " + ship.guns().fired() + " shells");
                helper.succeed();
            }
        });
    }

    /** Minus Zero lying in wait for an Emily: her guns leave him be, set to find a target or not, and he goes on lying there. */
    @GameTest(template = FLOOR, batch = "gmo_takao_ambush", timeoutTicks = 1500)
    public static void sheLeavesOneLyingInWaitAlone(GameTestHelper helper) {
        Sea sea = new Sea(helper, -70, -150, 90, 110);
        TakaoEntity ship = sea.ship(-45.0, 0.0, 0.0F);
        ship.guns().setMode(TakaoGuns.Mode.AUTOMATIC);
        EmilyEntity plane = ModEntities.EMILY.get().create(sea.level);
        Vec3 at = sea.at(40.0, -EmilyEntity.DRAFT, 30.0);
        plane.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        sea.level.addFreshEntity(plane);
        GodzillaMinusZeroEntity[] zero = {null};
        int[] t = {0};
        int[] waited = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                Player pilot = helper.makeMockPlayer();
                pilot.setPos(plane.getX(), plane.getY() + 2.0, plane.getZ());
                need(helper, pilot.startRiding(plane, true), "couldn't get aboard the Emily");
                ship.guns().setMode(TakaoGuns.Mode.HOLD_FIRE);
                zero[0] = sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), 40.0, STANDING, -100.0, true);
            }
            if (zero[0].chaseState() == EmilyChaseState.AMBUSH_WAITING) {
                if (waited[0]++ == 0) {
                    ship.guns().setMode(TakaoGuns.Mode.AUTOMATIC);
                }
                need(helper, ship.guns().target() == null && ship.guns().fired() == 0, "her guns are on one lying in wait");
                if (waited[0] == 260) {
                    helper.succeed();
                }
            } else {
                need(helper, waited[0] == 0, "he was lying in wait, and with her there he's " + zero[0].chaseState());
                need(helper, now < 900, "not lying in wait after " + now + " ticks: " + zero[0].chaseState());
            }
        });
    }

    private static String states(TakaoEntity ship) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoGuns.Turret turret = ship.guns().turret(i);
            out.append(String.format("%d: %s (%.1f, %.1f), ", i + 1, turret.state, turret.yaw, turret.pitch));
        }
        return out.toString();
    }

    /** Under fire from her, he turns on her, comes for her and hurts her. */
    @GameTest(template = FLOOR, batch = "gmo_takao_fight", timeoutTicks = 3600)
    public static void shelledHeComesForHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, -40, -110, 150, 110);
        MobGriefing.off(helper);
        TakaoEntity ship = sea.ship(-10.0, 0.0, 0.0F);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA.get(), 125.0, -12.0, 0.0, true);
        int[] t = {0};
        double[] nearest = {1.0E9};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            g.setHealth(g.getMaxHealth());
            if (g.getY() < sea.base.getY() - 2.0 || g.getX() > sea.at(149.0, 0.0, 0.0).x) {
                g.moveTo(sea.at(125.0, -12.0, 0.0));    // (wandered off the edge of it, or up on its rim and past: back in)
            }
            if (now == 20) {
                ship.guns().setMode(TakaoGuns.Mode.AUTOMATIC);
            }
            nearest[0] = Math.min(nearest[0], TakaoShape.get().nearest(ship.pose().on(g.position())).distanceTo(ship.pose().on(g.position())));
            if (ship.getHullIntegrity() < 0.999F || ship.isDoomed()) {
                GodzillaMinusOne.LOGGER.info("[takao] he's hurt her after {} ticks: hull {}, doomed {}, the nearest he's come {}, {}", now, ship.getHullIntegrity(), ship.isDoomed(), nearest[0], g.whatHesAt());
                helper.succeed();
            } else if (now > 3400) {
                helper.fail("not a blow on her in " + now + " ticks: the nearest he's come is " + nearest[0] + " blocks; " + g.whatHesAt() + "; fired " + ship.guns().fired());
            }
        });
    }

    // ------------------------------------------------------------------ hurt, and lost

    @GameTest(template = FLOOR, batch = "gmo_takao_sink", timeoutTicks = 1500)
    public static void hurtWhereSheIsStruckAndSunkInThirtySeconds(GameTestHelper helper) {
        Sea sea = new Sea(helper, -45, -110, 45, 110);
        TakaoEntity ship = sea.ship(0.0, 0.0, 0.0F);
        Player captain = helper.makeMockPlayer();
        int[] t = {0};
        int[] began = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 0) {
                captain.setPos(ship.getX(), ship.getY() + 8.0, ship.getZ());
                need(helper, captain.startRiding(ship), "couldn't board her");
            } else if (now == 5) {
                // her engine room; a turret; and, saved and loaded, it's all still so
                need(helper, ship.struck(sea.level, ship.pose().at(4.0, 8.0, -12.0), 600.0F, null), "struck, and nothing came of it");
                ship.guns().turret(1).health = 0.0F;
            } else if (now == 10) {
                need(helper, ship.getEngineIntegrity() < 0.45F && ship.getIntegrity(TakaoDamage.Region.BOW) == 1.0, "her engines " + ship.getEngineIntegrity() + ", her bow "
                        + ship.getIntegrity(TakaoDamage.Region.BOW));
                near(helper, "her hull", ship.getHullIntegrity(), 1.0 - 600.0 / Config.TAKAO_HEALTH.get(), 0.01);
                need(helper, ship.getTurretState(1) == TakaoGuns.State.DISABLED && !ship.guns().fire(sea.level, 1, null), "a turret destroyed, and it still fires");
                CompoundTag tag = ship.saveWithoutId(new CompoundTag());
                TakaoEntity again = ModEntities.TAKAO.get().create(sea.level);
                again.load(tag);
                CompoundTag back = again.saveWithoutId(new CompoundTag());
                need(helper, back.getCompound("Damage").equals(tag.getCompound("Damage")) && back.getCompound("Turret1").equals(tag.getCompound("Turret1")),
                        "saved " + tag.getCompound("Damage") + ", loaded " + back.getCompound("Damage"));
            } else if (now == 12) {
                ship.struck(sea.level, ship.pose().at(-6.0, 3.0, 60.0), 20000.0F, null);
                began[0] = now;
                need(helper, ship.isDoomed() && ship.getFate() == TakaoFate.SINKING, "her hull gone, and she isn't sinking");
            } else if (now == 12 + 450) {
                need(helper, !captain.isPassenger(), "her captain's still aboard, 22 seconds down");
                Vec3 on = ship.pose().on(captain.position());
                need(helper, captain.getY() > sea.surface - 3.0, "taken off her under the sea, at " + on);
                need(helper, ship.pose().roll() < -8.0 && ship.pose().pitch() < -4.0, "struck forward to port, she lists " + ship.pose().roll() + " and trims " + ship.pose().pitch());
            } else if (now > 12 && ship.isRemoved()) {
                near(helper, "ticks she took to go down", now - began[0], Config.TAKAO_SINKING_TIME.get() * 20.0, 6.0);
                helper.succeed();
            }
        });
    }

    /** His breath, breathed: it strikes her side (it doesn't go through her), and that's the end of her. */
    @GameTest(template = FLOOR, batch = "gmo_takao_breath", timeoutTicks = 1200)
    public static void hisBreathStrikesHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, -40, -110, 150, 110);
        MobGriefing.off(helper);
        TakaoEntity ship = sea.ship(-10.0, 0.0, 0.0F);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA_MINUS_ZERO.get(), 120.0, STANDING, 0.0, true);
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 20) {
                g.startBreathAt(ship);
            }
            if (ship.getFate() == TakaoFate.ATOMIC) {
                Vec3 at = ship.pose().on(ship.pose().at(ship.getStruckAt()));
                GodzillaMinusOne.LOGGER.info("[takao] his breath struck her after {} ticks, at {}", now, at);
                need(helper, now > 60 && TakaoShape.get().nearest(at).distanceTo(at) < 4.0, "struck after " + now + " ticks, at " + at + ", which isn't on her");
                helper.succeed();
            } else if (now > 1100) {
                helper.fail("his breath hasn't touched her: " + g.whatHesAt() + ", " + g.getChargeTicks() + " ticks into it, at " + g.position() + ", her fate " + ship.getFate());
            }
        });
    }

    /** The same from water too deep for him to stand in: he rears up out of it, roars, and breathes; it doesn't fall short of her. */
    @GameTest(template = FLOOR, batch = "gmo_takao_breath_deep_zero", timeoutTicks = 1200)
    public static void minusZerosBreathStrikesHerFromDeepWater(GameTestHelper helper) {
        breathesFromTheDeep(helper, ModEntities.GODZILLA_MINUS_ZERO.get());
    }

    @GameTest(template = FLOOR, batch = "gmo_takao_breath_deep_one", timeoutTicks = 1200)
    public static void minusOnesBreathStrikesHerFromDeepWater(GameTestHelper helper) {
        breathesFromTheDeep(helper, ModEntities.GODZILLA.get());
    }

    private static void breathesFromTheDeep(GameTestHelper helper, EntityType<? extends GodzillaEntity> which) {
        Sea sea = new Sea(helper, -40, -110, 170, 110).deeper(70, -45, 165, 45, 24);
        MobGriefing.off(helper);
        TakaoEntity ship = sea.ship(-10.0, 0.0, 0.0F);
        GodzillaEntity g = sea.godzilla(which, 125.0, -6.0, 0.0, true);
        int[] t = {0};
        boolean[] reared = {false};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 40) {
                need(helper, g.isSwimmingAtSurface(), "he isn't swimming: " + g.whatHesAt());
                g.startBreathAt(ship);
            }
            reared[0] |= now > 40 && g.isReared();
            if (ship.getFate() == TakaoFate.ATOMIC) {
                GodzillaMinusOne.LOGGER.info("[takao] from the deep, his breath struck her after {} ticks, at {}", now, ship.getStruckAt());
                need(helper, reared[0], "he didn't rear up out of the water to do it");
                need(helper, now > 300, "struck after " + now + " ticks: he can't have fired yet");
                helper.succeed();
            } else if (now > 1100) {
                helper.fail("his breath hasn't touched her: " + g.whatHesAt() + ", " + g.getChargeTicks() + " ticks into it, reared " + reared[0] + ", her fate " + ship.getFate());
            }
        });
    }

    /** Whoever finds themselves inside one of her walls is put out on the nearest open deck. */
    @GameTest(template = FLOOR, batch = "gmo_takao_paper")
    public static void nobodyIsLeftInsideHerWalls(GameTestHelper helper) {
        TakaoShape shape = TakaoShape.get();
        int inside = 0;
        for (double f = -90.0; f <= 90.0; f += 1.5) {
            for (double s = -9.5; s <= 9.5; s += 1.0) {
                for (double y = 6.2; y < 24.0; y += 1.7) {
                    Vec3 on = new Vec3(s, y, f);
                    boolean in = shape.solid(on.add(0.0, 0.6, 0.0)) && shape.solid(on.add(0.0, 1.2, 0.0));
                    Vec3 out = shape.freed(on);
                    need(helper, in == (out != null), (in ? "nowhere to go from inside her at " : "moved, and there was nothing round them at ") + on);
                    if (out != null) {
                        inside++;
                        for (double up = 0.1; up < 1.85; up += 0.25) {
                            need(helper, !shape.solid(out.add(0.0, up, 0.0)), "from " + on + " to " + out + ", which is inside her too");
                        }
                        need(helper, Math.abs(shape.floor(out.x, out.z, out.y + 0.2) - out.y) < 0.01, "from " + on + " to " + out + ", with no floor there");
                    }
                }
            }
        }
        need(helper, inside > 300, "only " + inside + " places inside her tried");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_takao_atomic", timeoutTicks = 900)
    public static void anAtomicBreathIsTheEndOfHer(GameTestHelper helper) {
        Sea sea = new Sea(helper, -45, -110, 130, 110);
        MobGriefing.off(helper);
        TakaoEntity ship = sea.ship(-10.0, 0.0, 0.0F);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA.get(), 100.0, -10.0, 0.0, false);
        int[] t = {0};
        int[] began = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 10) {
                // where a beam from his mouth to her side first meets her
                TakaoDecks.ShipHit hit = TakaoDecks.clip(sea.level, g.mouthPosition(), ship.pose().at(0.0, 8.0, 0.0), null);
                need(helper, hit != null && hit.ship() == ship, "his breath would go through her");
                ship.atomicHit(sea.level, hit.at(), g);
                began[0] = now;
                need(helper, ship.getFate() == TakaoFate.ATOMIC, "an atomic breath, and she's still afloat");
            } else if (now == 14) {
                need(helper, !ship.areEnginesOn() && ship.guns().broadside(null) <= 0, "torn apart, and her guns still fire");
                ship.atomicHit(sea.level, ship.pose().at(0.0, 8.0, 0.0), g);
            } else if (now > 14 && ship.isRemoved()) {
                near(helper, "ticks it took", now - began[0], Config.TAKAO_ATOMIC_TIME.get() * 20.0, 6.0);
                int left = sea.level.getEntitiesOfClass(TakaoEntity.class, new AABB(sea.at(0.0, 0.0, 0.0), sea.at(0.0, 0.0, 0.0)).inflate(300.0)).size();
                need(helper, left == 0, left + " of her left");
                helper.succeed();
            }
        });
    }
}
