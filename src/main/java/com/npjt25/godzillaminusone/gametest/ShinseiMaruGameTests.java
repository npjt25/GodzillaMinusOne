package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruPart;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Shinsei Maru as she is now, after the film (entity.ShinseiMaruEntity, tools/make_props.py): flat out, the gap to
 * Godzilla swimming after her holds for twenty seconds; her mines go in behind her stern while she turns, with nobody at
 * the gun or a gunner there; her gun's rounds come from its muzzle wherever it points, across her own decks too; her
 * gunner goes round the gun with it; her side passages have room for whoever walks them.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class ShinseiMaruGameTests {
    private static final String FLOOR = "test_floor";
    /** Played up in the open air (the tests' own pockets are underground, in whatever rock the world has there). */
    static final int SKY = 200;

    /** Where a test's water is laid out: over its structure, up at {@link #SKY}. */
    static BlockPos base(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
    }

    /**
     * Deep water from (x0, z0) to (x1, z1) blocks off {@code base}, {@code depth} deep over a floor, walled round with
     * barriers a block above the surface, its chunks kept loaded and ticking; returns what undoes it all (air again).
     */
    static Runnable water(GameTestHelper helper, int x0, int z0, int x1, int z1, int depth) {
        ServerLevel level = helper.getLevel();
        BlockPos base = base(helper);
        List<long[]> chunks = new ArrayList<>();
        for (int cx = (base.getX() + x0 - 1) >> 4; cx <= (base.getX() + x1 + 1) >> 4; cx++) {
            for (int cz = (base.getZ() + z0 - 1) >> 4; cz <= (base.getZ() + z1 + 1) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    chunks.add(new long[]{cx, cz});
                }
            }
        }
        fill(level, base, x0, z0, x1, z1, depth, false);
        return () -> {
            fill(level, base, x0, z0, x1, z1, depth, true);
            chunks.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
        };
    }

    private static void fill(ServerLevel level, BlockPos base, int x0, int z0, int x1, int z1, int depth, boolean clear) {
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean wall = x < x0 || x > x1 || z < z0 || z > z1;
                for (int y = 0; y <= depth + 1; y++) {
                    BlockState state = clear ? air : y == 0 || wall ? barrier : y <= depth ? water : air;
                    level.setBlock(pos.set(base.getX() + x, base.getY() + y, base.getZ() + z), state, 2);
                }
            }
        }
    }

    /** The height of the surface of water {@code depth} deep laid by {@link #water}. */
    static double surface(GameTestHelper helper, int depth) {
        return base(helper).getY() + depth + 8.0 / 9.0;
    }

    private static ShinseiMaruEntity boat(GameTestHelper helper, double x, double y, double z, float yaw) {
        ShinseiMaruEntity boat = ModEntities.SHINSEI_MARU.get().create(helper.getLevel());
        BlockPos base = base(helper);
        boat.moveTo(base.getX() + 0.5 + x, y, base.getZ() + 0.5 + z, yaw, 0.0F);
        helper.getLevel().addFreshEntity(boat);
        boat.placeParts();
        return boat;
    }

    /** Keeps the chunks round {@link #base} ({@code r} out) loaded and ticking; returns what lets them go. */
    static Runnable keep(GameTestHelper helper, int r) {
        ServerLevel level = helper.getLevel();
        BlockPos base = base(helper);
        List<long[]> chunks = new ArrayList<>();
        for (int cx = (base.getX() >> 4) - r; cx <= (base.getX() >> 4) + r; cx++) {
            for (int cz = (base.getZ() >> 4) - r; cz <= (base.getZ() >> 4) + r; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    chunks.add(new long[]{cx, cz});
                }
            }
        }
        return () -> chunks.forEach(c -> level.setChunkForced((int) c[0], (int) c[1], false));
    }

    /**
     * Clears what other tests (laid out round this one, and each with its own build up at {@link #SKY}) may have left
     * over water laid by {@link #water} (x0, z0)-(x1, z1), {@code depth} deep: any block above it, to {@code above} over
     * its surface, and anything (but a player) in the water or over it.
     */
    static void clearOver(GameTestHelper helper, int x0, int z0, int x1, int z1, int depth, int above) {
        ServerLevel level = helper.getLevel();
        BlockPos base = base(helper);
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                for (int y = depth + 2; y <= depth + 1 + above; y++) {
                    if (!level.getBlockState(pos.set(base.getX() + x, base.getY() + y, base.getZ() + z)).isAir()) {
                        level.setBlock(pos, air, 2);
                    }
                }
            }
        }
        AABB box = new AABB(base.getX() + x0 - 1, base.getY(), base.getZ() + z0 - 1,
                base.getX() + x1 + 2, base.getY() + depth + 2 + above, base.getZ() + z1 + 2);
        level.getEntities((Entity) null, box, e -> !(e instanceof Player) && !(e instanceof ShinseiMaruPart)).forEach(e -> {
            GodzillaMinusOne.LOGGER.info("cleared away, left over from another test: {}", e);
            e.discard();
        });
    }

    private static void gone(Entity... entities) {
        for (Entity e : entities) {
            if (e != null) {
                e.stopRiding();
                e.ejectPassengers();
                e.discard();
            }
        }
    }

    // ------------------------------------------------------------------ the chase

    /**
     * Flat out, she's exactly as fast as Godzilla swimming after her: with him right behind her in open water (no
     * further to one side than her own beam), once both are up to speed she runs straight for twenty seconds and the
     * gap between them stays as it was (within a block, over the 165 or so they both cover).
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_chase", timeoutTicks = 1100)
    public static void flatOutTheGapToGodzillaHoldsForTwentySeconds(GameTestHelper helper) {
        int depth = 20;
        Runnable undo = water(helper, -6, -8, 6, 310, depth);
        clearOver(helper, -6, -8, 6, 310, depth, 14);
        double surface = surface(helper, depth);
        ServerLevel level = helper.getLevel();
        // (anything another test left that he'd go for first, or instead: Godzillas, King Ghidorah, boats, mines)
        for (GodzillaEntity leftover : level.getEntities(ModEntities.GODZILLA.get(), e -> true)) {
            leftover.discard();
        }
        level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> true).forEach(Entity::discard);
        level.getEntities(ModEntities.SHINSEI_MARU.get(), e -> true).forEach(Entity::discard);
        level.getEntities(ModEntities.NAVAL_MINE.get(), e -> true).forEach(Entity::discard);
        BlockPos base = base(helper);
        // Every chunk along her water has to be up and running (its entities ticking) before she sets off: one that
        // isn't yet when she gets to it (newly loaded, a long way from anything) holds her still there until it is.
        List<BlockPos> chunks = new ArrayList<>();
        for (int cx = (base.getX() - 7) >> 4; cx <= (base.getX() + 7) >> 4; cx++) {
            for (int cz = (base.getZ() - 9) >> 4; cz <= (base.getZ() + 311) >> 4; cz++) {
                chunks.add(new BlockPos(cx * 16 + 8, base.getY() + depth, cz * 16 + 8));
            }
        }
        long[] go = {-1L};
        GodzillaEntity[] him = {null};
        ShinseiMaruEntity[] her = {null};
        long[] swimming = {-1L};
        long[] from = {-1L};
        // the gap at the start and after twenty seconds; her speed over them; how far he strayed from right behind her
        double[] gap = {0.0, Double.NaN};
        double[] speed = {Double.NaN};
        double[] straying = {0.0};
        Vec3[] start = {null};
        Vec3[] last = {null};
        int[] herTicks = {0};
        boolean[] stalled = {false};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (go[0] < 0) {
                List<BlockPos> waiting = ChunkWaits.notTicking(level, chunks);
                if (!waiting.isEmpty()) {
                    if (now % 40 == 0) {
                        GodzillaMinusOne.LOGGER.info("the chase, tick {}: {} of {} chunks along her water not ticking yet", now,
                                waiting.size(), chunks.size());
                    }
                    helper.assertTrue(now < 400, "the chunks along her water should be up and running: still waiting for " + waiting);
                    return;
                }
                go[0] = now;
                GodzillaMinusOne.LOGGER.info("the chase: all {} chunks along her water ticking at tick {}", chunks.size(), now);
                // (again, now that what was left in chunks only just loaded has loaded too)
                AABB box = new AABB(base.getX() - 7, base.getY(), base.getZ() - 9, base.getX() + 8, base.getY() + depth + 16, base.getZ() + 312);
                level.getEntities((Entity) null, box, e -> !(e instanceof Player) && !(e instanceof ShinseiMaruPart)).forEach(e -> {
                    GodzillaMinusOne.LOGGER.info("the chase: cleared away, left over from another test: {}", e);
                    e.discard();
                });
                GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
                godzilla.moveTo(base.getX() + 0.5, surface - GodzillaEntity.SWIM_SINK, base.getZ() + 4.5, 0.0F, 0.0F);
                godzilla.setYBodyRot(0.0F);
                godzilla.setYHeadRot(0.0F);
                level.addFreshEntity(godzilla);
                godzilla.skipIntro();
                // 48 blocks ahead of him: well clear of his bite (swimming, it reaches some 33 blocks), which he'd
                // otherwise get her in as he picks up speed faster than she does
                ShinseiMaruEntity boat = boat(helper, 0.0, surface - ShinseiMaruEntity.DRAFT, 52.0, 0.0F);
                boat.autopilot(1.0F, 0.0F);
                him[0] = godzilla;
                her[0] = boat;
                return;
            }
            GodzillaEntity godzilla = him[0];
            ShinseiMaruEntity boat = her[0];
            long t = now - go[0];
            if (!stalled[0] && t >= 50 && t <= 600 && !boat.isRemoved() && last[0] != null
                    && boat.position().distanceTo(last[0]) < 0.01) {
                // under way she shouldn't stop: is she still being ticked, and is anything in her way?
                stalled[0] = true;
                Vec3 bow = boat.at(new Vec3(0.0, 0.0, ShinseiMaruEntity.BOW));
                List<String> blocks = new ArrayList<>();
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(bow.add(-3, -2, -3)), BlockPos.containing(bow.add(3, 8, 4)))) {
                    BlockState state = level.getBlockState(p);
                    if (!state.isAir() && !state.is(Blocks.WATER)) {
                        blocks.add(state.getBlock() + " at " + p.subtract(base).toShortString());
                    }
                }
                GodzillaMinusOne.LOGGER.info("the chase, {} ticks in: she's stopped at {} (her bow {} from the start of the water); "
                                + "ticked {} ({} -> {}); her chunk {} entity-ticking {}; her speed {}, afloat {}; blocks round her bow: {}; "
                                + "round her: {}", t, boat.position(), bow.subtract(Vec3.atLowerCornerOf(base)),
                        boat.tickCount != herTicks[0], herTicks[0], boat.tickCount, boat.chunkPosition(),
                        level.isPositionEntityTicking(boat.blockPosition()), boat.getDeltaMovement(), boat.isAfloat(), blocks,
                        level.getEntities(boat, boat.getBoundingBox().inflate(6.0), e -> !(e instanceof ShinseiMaruPart)));
            }
            last[0] = boat.position();
            herTicks[0] = boat.tickCount;
            if (swimming[0] < 0 && godzilla.isSwimmingAtSurface()) {
                swimming[0] = t;
            }
            if (from[0] < 0 && swimming[0] >= 0 && t >= swimming[0] + 80 && t >= 100 && godzilla.getHuntedBoat() == boat) {
                // both up to speed: him swimming 4 seconds, her 5 seconds flat out
                from[0] = t;
                gap[0] = boat.getZ() - godzilla.getZ();
                start[0] = boat.position();
            }
            if (boat.isRemoved() && gap[0] >= 0.0 && !Double.isNaN(gap[0])) {
                gap[0] = Double.NaN;    // (logged once)
                GodzillaMinusOne.LOGGER.info("the chase, {} ticks in: she's gone ({}), at z {}; him at z {}; round her: {}", t,
                        boat.getRemovalReason(), String.format("%.1f", boat.getZ() - base.getZ()),
                        String.format("%.1f", godzilla.getZ() - base.getZ()),
                        level.getEntities(boat, boat.getBoundingBox().inflate(24.0), e -> !(e instanceof ShinseiMaruPart)));
            }
            if (t % 100 == 0 || t < 200 && t % 20 == 0) {
                GodzillaMinusOne.LOGGER.info("the chase, {} ticks in: him at z {} swimming {} hunting her {} target {}; her at z {} afloat {}",
                        t, String.format("%.1f", godzilla.getZ() - base.getZ()), godzilla.isSwimmingAtSurface(),
                        godzilla.getHuntedBoat() == boat, godzilla.getTarget(), String.format("%.1f", boat.getZ() - base.getZ()), boat.isAfloat());
            }
            if (from[0] >= 0 && t <= from[0] + 400) {
                straying[0] = Math.max(straying[0], Math.abs(godzilla.getX() - boat.getX()));
            }
            if (from[0] >= 0 && t == from[0] + 400) {
                gap[1] = boat.getZ() - godzilla.getZ();
                Vec3 run = boat.position().subtract(start[0]);
                speed[0] = Math.sqrt(run.x * run.x + run.z * run.z) / 400.0;
                GodzillaMinusOne.LOGGER.info("the chase: gap {} -> {} over 20 s, her speed {} (top {}), him at most {} aside",
                        gap[0], gap[1], speed[0], ShinseiMaruEntity.MAX_SPEED, straying[0]);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(her[0] != null, "under way");
            ShinseiMaruEntity boat = her[0];
            helper.assertTrue(!Double.isNaN(gap[1]), "running twenty seconds (she afloat: " + (boat.isAlive() && boat.isAfloat()) + ")");
            helper.assertTrue(Math.abs(speed[0] - ShinseiMaruEntity.MAX_SPEED) < 0.002,
                    String.format("flat out she should make %.4f blocks a tick, made %.4f", ShinseiMaruEntity.MAX_SPEED, speed[0]));
            // (right behind her: never further to one side of her centreline than her own side is)
            helper.assertTrue(straying[0] < ShinseiMaruEntity.BEAM, "he should be right behind her, at most " + straying[0] + " aside");
            helper.assertTrue(Math.abs(gap[1] - gap[0]) < 1.0,
                    String.format("the gap should hold: %.2f blocks behind her at the start, %.2f after twenty seconds", gap[0], gap[1]));
            helper.assertTrue(boat.isAlive() && boat.isAfloat(), "she should be afloat");
            gone(boat, him[0]);
            undo.run();
        });
    }

    // ------------------------------------------------------------------ her mines, turning

    /**
     * Under way, the wheel hard over one way and then the other, each mine she drops (the helmsman's key: one mine a
     * press) goes into the water behind her stern, on her centreline as she then lies, and stays there clear of her as
     * she swings away; with a gunner at the gun as well as without.
     */
    /**
     * Full ahead with nobody at the wheel (her cruise: what the helmsman letting go of the wheel flat out sets going, so
     * he can man the gun): she holds her course flat out, saved as cruising; with nobody aboard her at all she gives it
     * up after ShinseiMaruEntity.CRUISE_ALONE ticks. (No player can be at her wheel here: it's started as letting go of
     * it starts it.)
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_cruise", timeoutTicks = 700)
    public static void fullAheadSheHoldsHerCourseWithNobodyAtTheWheel(GameTestHelper helper) {
        int depth = 6;
        Runnable undo = water(helper, -6, -8, 6, 200, depth);
        clearOver(helper, -6, -8, 6, 200, depth, 14);
        double surface = surface(helper, depth);
        ServerLevel level = helper.getLevel();
        BlockPos base = base(helper);
        List<BlockPos> chunks = new ArrayList<>();
        for (int cx = (base.getX() - 7) >> 4; cx <= (base.getX() + 7) >> 4; cx++) {
            for (int cz = (base.getZ() - 9) >> 4; cz <= (base.getZ() + 201) >> 4; cz++) {
                chunks.add(new BlockPos(cx * 16 + 8, base.getY() + depth, cz * 16 + 8));
            }
        }
        long[] go = {-1L};
        ShinseiMaruEntity[] her = {null};
        Vec3[] start = {null};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (go[0] < 0) {
                if (!ChunkWaits.notTicking(level, chunks).isEmpty()) {
                    helper.assertTrue(now < 400, "the chunks along her water should be up and running");
                    return;
                }
                go[0] = now;
                ShinseiMaruEntity boat = boat(helper, 0.0, surface - ShinseiMaruEntity.DRAFT, 6.0, 0.0F);
                boat.startCruise();
                her[0] = boat;
                start[0] = boat.position();
                return;
            }
            ShinseiMaruEntity boat = her[0];
            long t = now - go[0];
            if (t == 60) {
                double run = boat.position().subtract(start[0]).horizontalDistance();
                helper.assertTrue(boat.isCruising(), "she should still be holding her course");
                helper.assertTrue(run > ShinseiMaruEntity.MAX_SPEED * 60 * 0.7, "flat out she'd have run some "
                        + Math.round(ShinseiMaruEntity.MAX_SPEED * 60) + " blocks in 3 s, not " + Math.round(run));
                helper.assertTrue(Math.abs(boat.position().x - start[0].x) < 1.5, "on her course, not off it by "
                        + (boat.position().x - start[0].x));
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                boat.saveWithoutId(tag);
                ShinseiMaruEntity copy = ModEntities.SHINSEI_MARU.get().create(level);
                copy.load(tag);
                helper.assertTrue(copy.isCruising(), "saved and loaded, she should still be cruising");
            }
            if (t == ShinseiMaruEntity.CRUISE_ALONE + 40) {
                helper.assertFalse(boat.isCruising(), "with nobody aboard her for " + ShinseiMaruEntity.CRUISE_ALONE
                        + " ticks she should have given up her course");
                boat.discard();
                undo.run();
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_boat_mines_turning", timeoutTicks = 600)
    public static void herMinesGoInBehindHerTurningWithNobodyAtTheGun(GameTestHelper helper) {
        minesWhileTurning(helper, false);
    }

    @GameTest(template = FLOOR, batch = "gmo_boat_mines_turning_gunner", timeoutTicks = 600)
    public static void herMinesGoInBehindHerTurningWithAGunnerAtTheGun(GameTestHelper helper) {
        minesWhileTurning(helper, true);
    }

    private static void minesWhileTurning(GameTestHelper helper, boolean manned) {
        int depth = 4;
        Runnable undo = water(helper, -26, -26, 26, 26, depth);
        double surface = surface(helper, depth);
        ShinseiMaruEntity boat = boat(helper, 0.0, surface - ShinseiMaruEntity.DRAFT, -16.0, 0.0F);
        boat.getMines().setItem(0, new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get(), 4));
        Player gunner = null;
        if (manned) {
            gunner = helper.makeMockPlayer();
            gunner.moveTo(boat.position());
            ShinseiMaruPart[] parts = boat.getParts();
            helper.assertTrue(parts[parts.length - 1].interact(gunner, InteractionHand.MAIN_HAND).consumesAction(), "the gunner should board her");
            helper.assertTrue(boat.getGunner() == gunner && boat.getControllingPassenger() == null, "at the gun, not the wheel");
        }
        Player crew = gunner;
        List<NavalMineEntity> dropped = new ArrayList<>();
        Set<Entity> known = new HashSet<>();
        // (its timeline counted from when all her water's chunks tick their entities: the server runs ahead of them
        // loading, and she'd sit still meanwhile, with less way on than she should have when she turns)
        BlockPos base = base(helper);
        List<BlockPos> spots = new ArrayList<>();
        for (int x = -26; x <= 26; x += 13) {
            for (int z = -26; z <= 26; z += 13) {
                spots.add(base.offset(x, 0, z));
            }
        }
        int[] start = {-1};
        helper.onEachTick(() -> {
            if (start[0] < 0) {
                if (!ChunkWaits.notTicking(helper.getLevel(), spots).isEmpty()) {
                    return;
                }
                start[0] = (int) helper.getTick();
                boat.autopilot(1.0F, 0.0F);
            }
            int t = (int) helper.getTick() - start[0];
            // ahead to get way on, hard to port and drop one, hard to starboard and drop another
            switch (t) {
                case 50 -> boat.autopilot(1.0F, 1.0F);
                case 75 -> drop(helper, boat, dropped, known, "turning to port");
                case 80 -> boat.autopilot(1.0F, -1.0F);
                // a second after each drop, she's swung away from it and left it behind (later she may well come
                // round over it again: that's her helmsman's business)
                case 95 -> leftBehind(helper, boat, dropped.get(0), "turning to port");
                case 115 -> drop(helper, boat, dropped, known, "turning to starboard");
                case 135 -> {
                    leftBehind(helper, boat, dropped.get(1), "turning to starboard");
                    helper.assertTrue(dropped.size() == 2 && boat.getMinesAboard() == 2,
                            "two presses, two mines over the side: " + dropped.size() + " dropped, " + boat.getMinesAboard() + " left aboard");
                    if (crew != null) {
                        helper.assertTrue(boat.getGunner() == crew, "the gunner should still be at the gun");
                    }
                    dropped.forEach(Entity::discard);
                    gone(crew, boat);
                    undo.run();
                    helper.succeed();
                }
                default -> {
                }
            }
        });
    }

    private static void leftBehind(GameTestHelper helper, ShinseiMaruEntity boat, NavalMineEntity mine, String what) {
        helper.assertTrue(mine.isAlive(), "a mine she dropped " + what + " should still be there, not set off");
        for (ShinseiMaruPart part : boat.getParts()) {
            helper.assertFalse(part.getBoundingBox().intersects(mine.getBoundingBox()), "her hull swinging into the mine she dropped " + what);
        }
        helper.assertTrue(mine.distanceTo(boat) > 9.0,
                "she should be leaving the mine she dropped " + what + " behind: " + mine.distanceTo(boat) + " from her middle");
    }

    private static void drop(GameTestHelper helper, ShinseiMaruEntity boat, List<NavalMineEntity> dropped, Set<Entity> known, String what) {
        AABB around = boat.getBoundingBox().inflate(16.0);
        known.addAll(helper.getLevel().getEntitiesOfClass(NavalMineEntity.class, around));
        float turnedFrom = boat.yRotO;
        helper.assertTrue(Math.abs(Mth.wrapDegrees(boat.getYRot() - turnedFrom)) > 1.0F, "she should be turning, " + what);
        helper.assertTrue(boat.dropMine(null), "with mines aboard she should drop one, " + what);
        List<NavalMineEntity> fresh = new ArrayList<>(helper.getLevel().getEntitiesOfClass(NavalMineEntity.class, around, m -> !known.contains(m)));
        helper.assertTrue(fresh.size() == 1, "one press should put one mine over the side, " + what + ": " + fresh.size());
        NavalMineEntity mine = fresh.get(0);
        double astern = boat.forwardOf(mine.position());
        double side = boat.sideOf(mine.position());
        helper.assertTrue(astern < ShinseiMaruEntity.TRANSOM - 0.4 && astern > ShinseiMaruEntity.TRANSOM - 2.0 && Math.abs(side) < 0.3,
                String.format("%s, the mine should go in just behind her stern: %.2f forward of her middle (her transom %.1f), %.2f to starboard",
                        what, astern, ShinseiMaruEntity.TRANSOM, side));
        helper.assertTrue(mine.getY() < boat.waterSurface(), "it should go into the water, " + what);
        dropped.add(mine);
        known.add(mine);
    }

    // ------------------------------------------------------------------ her gun

    /**
     * Wherever her gun points (all round its arc, up and down), its rounds come from its muzzle, the barrel's length
     * out from where it turns, along it; they pass over her own decks (her parts don't stop them) and hit what's there.
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_gun_arc", timeoutTicks = 40)
    public static void herGunFiresFromItsMuzzleWhereverItPoints(GameTestHelper helper) {
        // (up in the open air, all done before she has a tick to fall in)
        Runnable let = keep(helper, 2);
        ShinseiMaruEntity boat = boat(helper, 0.0, SKY + 40.0, 0.0, 30.0F);
        List<Pig> pigs = new ArrayList<>();
        for (float yaw = -ShinseiMaruEntity.GUN_ARC; yaw <= ShinseiMaruEntity.GUN_ARC; yaw += 45.0F) {
            for (float pitch : new float[] {-45.0F, -20.0F, 0.0F, 15.0F}) {
                boat.pointGun(yaw, pitch);
                Vec3 pivot = boat.at(ShinseiMaruEntity.GUN_PIVOT);
                Vec3 dir = boat.gunDirection();
                Vec3 muzzle = boat.muzzle();
                // (to within the game's own trigonometry: a lookup table, good to a ten-thousandth or so)
                helper.assertTrue(Math.abs(muzzle.distanceTo(pivot) - ShinseiMaruEntity.BARREL) < 0.005
                                && muzzle.subtract(pivot).normalize().dot(dir) > 0.999,
                        "the muzzle should be the barrel's length along it from where it turns, yaw " + yaw + " pitch " + pitch);
                Vec3 at = muzzle.add(dir.scale(20.0));
                Pig pig = EntityType.PIG.create(helper.getLevel());
                pig.moveTo(at.x, at.y - pig.getBbHeight() / 2.0, at.z, 0.0F, 0.0F);
                pig.setNoAi(true);
                helper.getLevel().addFreshEntity(pig);
                pigs.add(pig);
                helper.assertTrue(boat.fireGun(null, true), "the gun should fire");
                helper.assertTrue(pig.getHealth() < pig.getMaxHealth(),
                        String.format("a round from the gun at yaw %.0f, pitch %.0f should hit what it points at, over her own decks", yaw, pitch));
                pig.discard();
            }
        }
        // and the gunner stands behind it, at its grips, wherever it points
        Player gunner = helper.makeMockPlayer();
        gunner.moveTo(boat.position());
        ShinseiMaruPart[] parts = boat.getParts();
        parts[parts.length - 1].interact(gunner, InteractionHand.MAIN_HAND);
        helper.assertTrue(boat.getGunner() == gunner, "the gunner should be at the gun");
        for (float yaw : new float[] {-135.0F, -60.0F, 0.0F, 60.0F, 135.0F}) {
            gunner.setYRot(boat.getYRot() + 180.0F + yaw);
            gunner.setXRot(0.0F);
            boat.pointGun(yaw, 0.0F);
            boat.positionRider(gunner);
            Vec3 pivot = boat.at(ShinseiMaruEntity.GUN_PIVOT);
            Vec3 off = gunner.position().subtract(pivot);
            Vec3 flat = boat.gunDirection().multiply(1.0, 0.0, 1.0).normalize();
            double behind = -(off.x * flat.x + off.z * flat.z);
            double aside = Math.abs(off.x * flat.z - off.z * flat.x);
            double feet = gunner.getY() - boat.getY();
            helper.assertTrue(behind > 0.9 && behind < 1.1 && aside < 0.05 && Math.abs(feet - ShinseiMaruEntity.GUN_DECK) < 0.01,
                    String.format("with the gun at %.0f the gunner should stand behind it on its platform: %.2f behind, %.2f aside, feet %.2f up",
                            yaw, behind, aside, feet));
            double forward = boat.forwardOf(gunner.position());
            helper.assertTrue(forward < ShinseiMaruEntity.PLATFORM_FORE && forward > ShinseiMaruEntity.PLATFORM_AFT
                            && Math.abs(boat.sideOf(gunner.position())) < ShinseiMaruEntity.PLATFORM_HALF,
                    "he should stay on the gun platform, yaw " + yaw);
        }
        gone(gunner, boat);
        let.run();
        helper.succeed();
    }

    // ------------------------------------------------------------------ her decks

    private static net.minecraft.world.entity.decoration.ArmorStand stand(ShinseiMaruEntity boat, Vec3 on) {
        // (it falls, stands and is stopped by what's solid as a player is, and does nothing of its own)
        var stand = EntityType.ARMOR_STAND.create(boat.level());
        Vec3 at = boat.at(on);
        stand.moveTo(at.x, at.y + 0.02, at.z, 0.0F, 0.0F);
        boat.level().addFreshEntity(stand);
        return stand;
    }

    /**
     * In twice the usual sea, gathering way, hard round one way and the other, going astern and stopping: everyone
     * standing on her, bow to stern, on the platform and the roof, stays where they stood on her, at the height of her
     * deck there, tilted as it is; a thing no bigger than a dropped item finds no seam; whoever walks the deck gets as
     * far on her as on land; whoever jumps lands where they jumped; and over her side they go on with the way she had.
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_aboard", timeoutTicks = 700)
    public static void everyoneAboardGoesWithHerThroughWavesAndTurns(GameTestHelper helper) {
        int depth = 4;
        Runnable undo = water(helper, -44, -44, 44, 44, depth);
        clearOver(helper, -44, -44, 44, 44, depth, 10);
        double waves = com.npjt25.godzillaminusone.Config.SHINSEI_MARU_WAVES.get();
        com.npjt25.godzillaminusone.Config.SHINSEI_MARU_WAVES.set(2.0);
        // (her course takes her 67 blocks east and 29 north of where she sets off: from here, all of it's in the pool)
        ShinseiMaruEntity boat = boat(helper, -33.0, surface(helper, depth) - ShinseiMaruEntity.DRAFT, -12.0, 0.0F);
        Vec3[] places = {
                new Vec3(0.0, 1.8, 7.1), new Vec3(0.3, ShinseiMaruEntity.FOREDECK, 5.0), new Vec3(1.35, ShinseiMaruEntity.DECK, 1.5),
                new Vec3(-1.35, ShinseiMaruEntity.DECK, 1.0), new Vec3(0.2, ShinseiMaruEntity.ROOF, 3.0), new Vec3(-0.2, ShinseiMaruEntity.ROOF, -0.5),
                new Vec3(-0.7, ShinseiMaruEntity.AFT_DECK, -1.9), new Vec3(0.6, ShinseiMaruEntity.GUN_DECK, -4.4), new Vec3(-0.8, ShinseiMaruEntity.STERN_DECK, -7.2)};
        List<Entity> still = new ArrayList<>();
        Entity[] others = new Entity[5];        // a dropped item, a walker, a jumper, one who goes over the side, one walking into the roof's railing
        double[] seen = new double[3];          // the most she pitched, rolled and turned
        double[] walked = {0.0};
        int[] step = {0};
        List<BlockPos> chunks = new ArrayList<>();
        for (int x = -48; x <= 48; x += 16) {
            for (int z = -48; z <= 48; z += 16) {
                chunks.add(base(helper).offset(Mth.clamp(x, -44, 44), 0, Mth.clamp(z, -44, 44)));
            }
        }
        Runnable end = () -> {
            com.npjt25.godzillaminusone.Config.SHINSEI_MARU_WAVES.set(waves);
            still.forEach(Entity::discard);
            gone(others);
            gone(boat);
            undo.run();
        };
        MobGriefing.whenOver(helper, end);
        helper.onEachTick(() -> {
            if (step[0] == 0 && !ChunkWaits.notTicking(helper.getLevel(), chunks).isEmpty()) {
                return;
            }
            int t = step[0]++;
            if (t == 20) {
                for (Vec3 on : places) {
                    still.add(stand(boat, on));
                }
                Vec3 at = boat.at(new Vec3(0.37, ShinseiMaruEntity.AFT_DECK, -1.45));
                others[0] = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), at.x, at.y + 0.05, at.z, new ItemStack(net.minecraft.world.item.Items.BRICK), 0, 0, 0);
                ((net.minecraft.world.entity.item.ItemEntity) others[0]).setNeverPickUp();
                helper.getLevel().addFreshEntity(others[0]);
                others[1] = stand(boat, new Vec3(-1.35, ShinseiMaruEntity.DECK, 3.4));
                others[2] = stand(boat, new Vec3(-0.6, ShinseiMaruEntity.FOREDECK, 4.6));
                others[4] = stand(boat, new Vec3(-0.3, ShinseiMaruEntity.ROOF, 2.0));
            }
            boat.autopilot(t < 30 ? 0.0F : t < 330 ? 1.0F : t < 400 ? -1.0F : 0.0F, t < 60 ? 0.0F : t < 170 ? 0.5F : t < 210 ? -1.0F : t < 330 ? 0.6F : 0.3F);
            if (t < 40) {
                return;
            }
            seen[0] = Math.max(seen[0], Math.abs(boat.pose().pitch()));
            seen[1] = Math.max(seen[1], Math.abs(boat.pose().roll()));
            for (int i = 0; i < places.length; i++) {
                Entity e = still.get(i);
                Vec3 on = boat.pose().on(e.position());
                helper.assertTrue(Math.hypot(on.x - places[i].x, on.z - places[i].z) < 0.25 && Math.abs(on.y - places[i].y) < 0.12 && !e.isInWater(),
                        String.format("tick %d: whoever stood at %s on her is at %s", t, places[i], on));
            }
            Vec3 item = boat.pose().on(others[0].position());
            helper.assertTrue(others[0].isAlive() && Math.abs(item.y - ShinseiMaruEntity.AFT_DECK) < 0.2 && Math.hypot(item.x - 0.37, item.z + 1.45) < 0.5,
                    "tick " + t + ": the dropped item should lie where it fell on her deck, not at " + item);
            // the walker: 60 ticks aft down her port passage, as a player's keys would take them
            if (t >= 100 && t < 160) {
                Vec3 aft = boat.pose().out(new Vec3(0.0, 0.0, -0.05));
                others[1].setDeltaMovement(aft.x, others[1].getDeltaMovement().y, aft.z);
                walked[0] = 3.4 - boat.pose().on(others[1].position()).z;
            }
            if (t == 160) {
                helper.assertTrue(walked[0] > 2.4 && walked[0] < 3.6, "60 ticks' walk aft at 0.05 a tick should be about 3 blocks on her, " + walked[0]);
            }
            if (t >= 100) {
                Vec3 on = boat.pose().on(others[4].position());
                helper.assertTrue(on.z < ShinseiMaruEntity.WHEELHOUSE_FORE && Math.abs(on.x) < 1.1 && Math.abs(on.y - ShinseiMaruEntity.ROOF) < 0.2,
                        "tick " + t + ": the roof's railing should hold whoever walks into it: " + on);
                helper.assertTrue(t != 200 || on.z > 3.0, "they should have got as far as the railing: " + on);
                Vec3 out = boat.pose().out(new Vec3(0.05, 0.0, 0.15));
                others[4].setDeltaMovement(out.x, others[4].getDeltaMovement().y, out.z);
            }
            Vec3 hop = boat.pose().on(others[2].position());
            if (t == 180 || t == 250) {
                others[2].setDeltaMovement(0.0, 0.42, 0.0);
                others[2].hasImpulse = true;
            }
            if (t == 186) {
                helper.assertTrue(hop.y > ShinseiMaruEntity.FOREDECK + 0.4, "the jumper should be up in the air, not held to her deck: " + hop);
            }
            if (t == 179 || t == 220 || t == 300) {
                helper.assertTrue(Math.hypot(hop.x + 0.6, hop.z - 4.6) < 0.35 && Math.abs(hop.y - ShinseiMaruEntity.FOREDECK) < 0.12, "the jumper should land where they jumped: " + hop);
            }
            if (t == 300) {
                others[3] = stand(boat, new Vec3(1.2, ShinseiMaruEntity.FOREDECK, 4.4));
            }
            if (t == 310) {
                Vec3 out = boat.pose().out(new Vec3(0.45, 0.0, 0.0));
                others[3].setDeltaMovement(out.x, 0.5, out.z);
            }
            if (t == 322) {
                Vec3 v = others[3].getDeltaMovement();
                Vec3 ahead = Vec3.directionFromRotation(0.0F, boat.getYRot());
                Vec3 on = boat.pose().on(others[3].position());
                helper.assertTrue(on.x > 1.6, "they should be over her side: " + on);
                helper.assertTrue(v.x * ahead.x + v.z * ahead.z > 0.08, "over her side, they should have the way she had: " + v + ", she's making " + boat.getDeltaMovement());
            }
            if (t == 430) {
                helper.assertTrue(seen[0] > 0.6 && seen[0] <= 5.0 && seen[1] > 0.6 && seen[1] <= 4.0,
                        String.format("she should pitch (%.1f) and roll (%.1f) with the sea, no more than 5 and 4 degrees", seen[0], seen[1]));
                helper.succeed();
            }
        });
    }

    /** Bearing down on somebody in the water, she shoulders them aside: never up onto her deck, never left inside her. */
    @GameTest(template = FLOOR, batch = "gmo_boat_swimmer", timeoutTicks = 400)
    public static void whoeverIsInHerWayInTheWaterIsShoulderedAside(GameTestHelper helper) {
        int depth = 5;
        Runnable undo = water(helper, -8, -10, 8, 50, depth);
        clearOver(helper, -8, -10, 8, 50, depth, 8);
        double keel = surface(helper, depth) - ShinseiMaruEntity.DRAFT;
        ShinseiMaruEntity boat = boat(helper, 0.0, keel, 0.0, 0.0F);
        Entity[] swimmer = {null};
        int[] inside = {0};
        int[] step = {0};
        MobGriefing.whenOver(helper, () -> {
            gone(boat);
            gone(swimmer);
            undo.run();
        });
        List<BlockPos> chunks = List.of(base(helper), base(helper).offset(0, 0, 24), base(helper).offset(0, 0, 48));
        helper.onEachTick(() -> {
            if (step[0] == 0 && !ChunkWaits.notTicking(helper.getLevel(), chunks).isEmpty()) {
                return;
            }
            int t = step[0]++;
            if (t == 0) {
                swimmer[0] = stand(boat, new Vec3(0.2, -0.9, 14.0));
                swimmer[0].setNoGravity(true);
                boat.autopilot(1.0F, 0.0F);
            }
            Vec3 on = boat.pose().on(swimmer[0].position());
            helper.assertTrue(on.y < 0.5, "she shouldn't scoop up a swimmer: " + on);
            boolean in = on.z > ShinseiMaruEntity.TRANSOM && on.z < 6.0 && Math.abs(on.x) < ShinseiMaruEntity.halfBeam(on.z) - 0.2 && on.y + 1.9 > 0.2;
            inside[0] = in ? inside[0] + 1 : 0;
            helper.assertTrue(inside[0] < 3, "a swimmer left inside her hull: " + on);
            if (on.z < ShinseiMaruEntity.TRANSOM - 1.0) {
                helper.succeed();
            }
        });
    }

    /** The helmsman's body faces her bow all the way round, past due north and back, never the long way about; they look where they like. */
    @GameTest(template = FLOOR, batch = "gmo_boat_helm")
    public static void theHelmsmanFacesHerBowAndLooksAbout(GameTestHelper helper) {
        ShinseiMaruEntity boat = boat(helper, 0.0, SKY + 40.0, 0.0, 170.0F);
        Player helmsman = helper.makeMockPlayer();
        helmsman.moveTo(boat.position());
        boat.interact(helmsman, InteractionHand.MAIN_HAND);
        helper.assertTrue(boat.getControllingPassenger() == helmsman, "they should have the wheel");
        for (float yaw : new float[] {173.0F, 176.0F, 179.0F, -178.0F, -175.0F, -178.0F, 179.0F, 176.0F}) {
            boat.yRotO = boat.getYRot();
            boat.setYRot(yaw);
            helmsman.setYRot(20.0F);        // (their mouse)
            helmsman.setXRot(15.0F);
            boat.onPassengerTurned(helmsman);
            boat.positionRider(helmsman);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(helmsman.yBodyRot - yaw)) < 0.01F, "heading " + yaw + ", the helmsman's body faces " + helmsman.yBodyRot);
            helper.assertTrue(Math.abs(helmsman.yBodyRot - helmsman.yBodyRotO) < 13.0F, "heading " + yaw + ", drawn turning the long way round from " + helmsman.yBodyRotO);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(helmsman.getYRot() - 20.0F)) < 0.01F && helmsman.getXRot() == 15.0F, "where they look is theirs, not " + helmsman.getYRot());
        }
        helmsman.stopRiding();
        gone(helmsman, boat);
        helper.succeed();
    }

    /** Her gun, its trigger held: a round every 3 ticks. */
    @GameTest(template = FLOOR, batch = "gmo_boat_gun_rate")
    public static void herGunFiresAlmostSevenRoundsASecond(GameTestHelper helper) {
        ShinseiMaruEntity boat = boat(helper, 0.0, SKY + 40.0, 0.0, 0.0F);
        boat.setNoGravity(true);
        int[] rounds = {0};
        helper.onEachTick(() -> rounds[0] += boat.fireGun(null, false) ? 1 : 0);
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(rounds[0] >= 19 && rounds[0] <= 22, "about 20 rounds in 3 seconds, not " + rounds[0]);
            gone(null, boat);
            helper.succeed();
        });
    }

    /**
     * Whichever way she heads, there's deck under anyone anywhere on her decks, at each one's height: the foredeck, her
     * side passages either side of the cabin, the cabin's roof, the aft working deck, the gun platform, the low stern;
     * none well out past her side; and her side passages have room for a player to walk them, clear of the cabin.
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_decks_new", timeoutTicks = 20)
    public static void herDecksHoldAndHerSidePassagesHaveRoomAtAnyHeading(GameTestHelper helper) {
        ShinseiMaruEntity boat = boat(helper, 0.0, SKY + 40.0, 0.0, 0.0F);
        // (forward from, to; half the width tested; the deck's height)
        double[][] decks = {
                {6.0, 6.8, 0.4, ShinseiMaruEntity.FOREDECK},
                {4.2, 5.6, 1.05, ShinseiMaruEntity.FOREDECK},
                {-0.8, 3.6, 0.65, ShinseiMaruEntity.ROOF},
                {-2.4, -1.4, 1.4, ShinseiMaruEntity.AFT_DECK},
                {-4.6, -3.0, 0.85, ShinseiMaruEntity.GUN_DECK},
                {-7.4, -5.2, 1.15, ShinseiMaruEntity.STERN_DECK},
        };
        for (float heading = 0.0F; heading < 360.0F; heading += 22.5F) {
            boat.setYRot(heading);
            boat.placeParts();
            for (double[] deck : decks) {
                for (double f = deck[0]; f <= deck[1] + 1.0E-6; f += 0.2) {
                    for (double s = -deck[2]; s <= deck[2] + 1.0E-6; s += deck[2] / 3.0) {
                        helper.assertTrue(standsOn(boat, f, s, deck[3]),
                                String.format("no deck under (%.1f forward, %.2f to starboard) at %.2f, heading %.1f", f, s, deck[3], heading));
                    }
                }
            }
            for (double f = -0.8; f <= 3.6; f += 0.2) {
                for (int side : new int[] {-1, 1}) {
                    double s = side * 1.35;
                    helper.assertTrue(standsOn(boat, f, s, ShinseiMaruEntity.DECK),
                            String.format("no deck in her side passage at (%.1f, %.2f), heading %.1f", f, s, heading));
                    Vec3 at = boat.at(new Vec3(s, ShinseiMaruEntity.DECK, f));
                    AABB body = new AABB(at.x - 0.3, at.y + 0.01, at.z - 0.3, at.x + 0.3, at.y + 1.8, at.z + 0.3);
                    for (ShinseiMaruPart part : boat.getParts()) {
                        // (more than a step up: the cabin, not the foredeck's edge)
                        helper.assertFalse(part.getBoundingBox().maxY - boat.getY() > ShinseiMaruEntity.DECK + 0.6 && part.getBoundingBox().intersects(body),
                                String.format("the cabin in the way in her side passage at (%.1f, %.2f), heading %.1f", f, s, heading));
                    }
                }
            }
            helper.assertFalse(standsOn(boat, 0.0, ShinseiMaruEntity.BEAM + 0.9, ShinseiMaruEntity.DECK),
                    "deck reaching out past her side, heading " + heading);
        }
        gone(boat);
        helper.succeed();
    }

    /** Whether a player's feet (0.6 wide) at (forward, to starboard) on her, at {@code top} above her keel, rest on a deck tile. */
    private static boolean standsOn(ShinseiMaruEntity boat, double forward, double side, double top) {
        Vec3 at = boat.at(new Vec3(side, top, forward));
        AABB feet = new AABB(at.x - 0.3, at.y - 0.05, at.z - 0.3, at.x + 0.3, at.y + 0.05, at.z + 0.3);
        for (ShinseiMaruPart part : boat.getParts()) {
            AABB deck = part.getBoundingBox();
            if (deck.intersects(feet) && Math.abs(deck.maxY - at.y) < 0.12) {
                return true;
            }
        }
        return false;
    }
}
