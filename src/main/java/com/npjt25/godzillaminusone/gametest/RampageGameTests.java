package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.entity.BeamPath;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahConquest;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.LiftedBlocksEntity;
import com.npjt25.godzillaminusone.entity.Structures;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * What's built, destroyed: by both Godzillas as they walk (hills climbed, not dug through), and by King Ghidorah's
 * anti-gravity beams, village after village; a building flung at Godzilla's head; how far their beams reach; and a head
 * growing back as he turns into G-Ghidorah. Played up in the open air over the test, on a platform of stone.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class RampageGameTests {
    private static final String FLOOR = "test_floor";
    private static final int SKY = 220;

    /** Chunks kept ticking, their ground a layer of stone (bedrock under it), and everything cleared away again after. */
    private static final class Ground {
        private final ServerLevel level;
        private final List<BlockPos> spots = new ArrayList<>();
        private boolean closed;

        Ground(GameTestHelper helper, int across, int behind, int ahead) {
            this.level = helper.getLevel();
            MobGriefing.whenOver(helper, this::close);      // (failed or not: what's left of it would be in the way of the tests after it)
            BlockPos base = at(helper, 0, 0, 0);
            for (int x = -across; x <= across; x++) {
                for (int z = -behind; z <= ahead; z++) {
                    int cx = (base.getX() >> 4) + x;
                    int cz = (base.getZ() >> 4) + z;
                    this.level.setChunkForced(cx, cz, true);
                    this.spots.add(new BlockPos(cx * 16 + 8, SKY, cz * 16 + 8));
                }
            }
            ChunkWaits.notTicking(this.level, this.spots);
            lay(-2, Blocks.BEDROCK);
            lay(-1, Blocks.STONE);
            // (nothing over it: a floor another test had left up there was a tall building to him, and he went off to bring it down)
            clear(0);
        }

        private void clear(int from) {
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, from, -8), p.offset(7, 64, 7))) {
                    if (!this.level.getBlockState(at).isAir()) {
                        this.level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }

        private void lay(int y, Block block) {
            for (BlockPos p : this.spots) {
                for (BlockPos at : BlockPos.betweenClosed(p.offset(-8, y, -8), p.offset(7, y, 7))) {
                    this.level.setBlock(at, block.defaultBlockState(), 2);
                }
            }
        }

        boolean ready() {
            return ChunkWaits.notTicking(this.level, this.spots).isEmpty();
        }

        void close(LivingEntity... all) {
            for (LivingEntity e : all) {
                if (e != null) {
                    e.discard();
                }
            }
            if (this.closed) {
                return;
            }
            this.closed = true;
            for (BlockPos p : this.spots) {
                for (Entity e : this.level.getEntitiesOfClass(Entity.class, new AABB(p).inflate(9.0, 90.0, 9.0), e -> e instanceof LiftedBlocksEntity
                        || e instanceof net.minecraft.world.entity.item.FallingBlockEntity || e instanceof net.minecraft.world.entity.item.ItemEntity)) {
                    e.discard();
                }
            }
            clear(-2);
            for (BlockPos p : this.spots) {
                this.level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false);
            }
            Destruction.stopBlasts(this.level);
        }
    }

    private static BlockPos at(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY).offset(x, y, z);
    }

    private static void clear(GameTestHelper helper) {
        MobGriefing.whenOver(helper, () -> discardMonsters(helper));    // (one left over from a failed test would go on razing villages through the rest)
        discardMonsters(helper);
    }

    private static void discardMonsters(GameTestHelper helper) {
        for (Entity e : helper.getLevel().getEntitiesOfClass(Entity.class, new AABB(at(helper, 0, 0, 0)).inflate(700.0),
                e -> e instanceof KingGhidorahEntity || e instanceof GodzillaEntity
                        || e instanceof com.npjt25.godzillaminusone.entity.AntiGravityFieldEntity)) {
            e.discard();
        }
        KingGhidorahConquest.get(helper.getLevel().getServer()).forget();
    }

    private static <T extends Mob> T put(GameTestHelper helper, EntityType<T> type, int ahead, float yaw) {
        T e = type.create(helper.getLevel());
        if (e == null) {
            throw new IllegalStateException("no " + type);
        }
        BlockPos at = at(helper, 0, 0, ahead);
        e.moveTo(at.getX() + 0.5, SKY, at.getZ() + 0.5, yaw, 0.0F);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    private static KingGhidorahEntity ghidorah(GameTestHelper helper, int ahead, float yaw, boolean ai) {
        KingGhidorahEntity g = put(helper, ModEntities.KING_GHIDORAH.get(), ahead, yaw);
        g.setNoAi(!ai);
        g.setWalkFloorY(Integer.MIN_VALUE);
        g.setDigs(false);
        return g;
    }

    /** A house of planks, its walls of bricks, 9 by 9 and 8 high, its near left corner there. */
    private static BlockPos house(ServerLevel level, BlockPos corner) {
        return house(level, corner, Blocks.BRICKS, Blocks.OAK_PLANKS);
    }

    private static BlockPos house(ServerLevel level, BlockPos corner, Block walls, Block roof) {
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(8, 7, 8))) {
            int x = p.getX() - corner.getX();
            int y = p.getY() - corner.getY();
            int z = p.getZ() - corner.getZ();
            boolean wall = x == 0 || z == 0 || x == 8 || z == 8;
            if (y == 7 || y == 0) {
                level.setBlock(p, (y == 7 ? roof : Blocks.OAK_PLANKS).defaultBlockState(), 2);
            } else if (wall) {
                level.setBlock(p, walls.defaultBlockState(), 2);
            }
        }
        return corner.offset(4, 7, 4);
    }

    /** Of a house's 354 blocks, at most this many left once it's flat to him: its floor, two courses of its walls and a post or so (Structures.STANDS). */
    private static final int FLAT = 160;

    private static int standing(ServerLevel level, BlockPos corner) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(corner, corner.offset(8, 7, 8))) {
            n += level.getBlockState(p).isAir() ? 0 : 1;
        }
        return n;
    }

    // ------------------------------------------------------------------ the Godzillas

    /** Nothing about to hunt but a village: Minus One walks over and flattens it, house by house, and stands on the ground at the end. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_one", timeoutTicks = 4200)
    public static void minusOneFlattensTheVillageHeSees(GameTestHelper helper) {
        flattens(helper, ModEntities.GODZILLA.get());
    }

    @GameTest(template = FLOOR, batch = "gmo_rampage_zero", timeoutTicks = 4200)
    public static void minusZeroFlattensTheVillageHeSees(GameTestHelper helper) {
        flattens(helper, ModEntities.GODZILLA_MINUS_ZERO.get());
    }

    private static void flattens(GameTestHelper helper, EntityType<? extends GodzillaEntity> type) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 4, 3, 8);
        BlockPos[] corners = {at(helper, -14, 0, 44), at(helper, 6, 0, 52), at(helper, -4, 0, 70)};
        for (BlockPos corner : corners) {
            house(level, corner);
        }
        // (one he stands in the middle of, as he's put there: he's not to stand on its roof)
        BlockPos under = at(helper, -4, 0, -4);
        house(level, under);
        GodzillaEntity[] godzilla = {null};
        helper.onEachTick(() -> {
            if (godzilla[0] == null && ground.ready()) {
                GodzillaEntity g = type.create(level);
                BlockPos on = at(helper, 0, 8, 0);
                g.moveTo(on.getX() + 0.5, on.getY(), on.getZ() + 0.5, 0.0F, 0.0F);
                g.skipIntro();
                g.setBreathCooldown(1000000);
                level.addFreshEntity(g);
                godzilla[0] = g;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla[0] != null, "the ground isn't all ticking yet");
            GodzillaEntity g = godzilla[0];
            String state = " (he's at " + g.position().subtract(Vec3.atBottomCenterOf(at(helper, 0, 0, 0))) + ", after " + g.getRuining()
                    + ", target " + g.getTarget() + ")";
            helper.assertTrue(standing(level, under) < FLAT, "the house under his feet's to go, " + standing(level, under) + " blocks left" + state);
            for (BlockPos corner : corners) {
                helper.assertTrue(!Structures.standing(level, corner.offset(4, 7, 4)) && standing(level, corner) < FLAT,
                        "every house is to be flattened, " + standing(level, corner) + " blocks left of one" + state);
            }
            helper.assertTrue(g.getY() < SKY + 2.0, "and he's to stand on the ground, not up on what's left" + state);
            ground.close(g);
        });
    }

    /** Put down on lamp posts and a bare wall, a house's with its roof gone: they don't bear him, he's on the ground at once. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_posts", timeoutTicks = 1200)
    public static void godzillaDoesntStandOnPostsOrBareWalls(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 3, 3, 3);
        List<BlockPos> built = new ArrayList<>();
        for (int y = 0; y < 3; y++) {
            for (int[] post : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                built.add(at(helper, post[0], y, post[1]));
                level.setBlock(at(helper, post[0], y, post[1]), Blocks.COBBLESTONE_WALL.defaultBlockState(), 3);
            }
            for (int x = -5; x <= 5; x++) {
                built.add(at(helper, x, y, 0));
                level.setBlock(at(helper, x, y, 0), Blocks.BRICKS.defaultBlockState(), 2);
            }
        }
        GodzillaEntity[] godzilla = {null};
        int[] since = {0};
        helper.onEachTick(() -> {
            if (godzilla[0] == null && ground.ready()) {
                BlockPos on = at(helper, 0, 3, 0);
                GodzillaEntity g = ModEntities.GODZILLA.get().create(level);
                g.moveTo(on.getX() + 0.5, on.getY() + 0.5, on.getZ() + 0.5, 0.0F, 0.0F);
                g.skipIntro();
                g.setBreathCooldown(1000000);
                level.addFreshEntity(g);
                godzilla[0] = g;
            } else if (godzilla[0] != null) {
                since[0]++;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla[0] != null, "the ground isn't all ticking yet");
            long left = built.stream().filter(p -> !level.getBlockState(p).isAir()).count();
            double up = godzilla[0].getY() - SKY;
            helper.assertTrue(left == 0 && up < 0.5, left + " blocks still under him, he's " + up + " up, " + since[0] + " ticks on");
            helper.assertTrue(since[0] <= 100, "it took him " + since[0] + " ticks to come down off them");
            ground.close(godzilla[0]);
        });
    }

    /**
     * Houses of what the world makes too (terracotta, sandstone, stone, logs), and lower than walkBreaksFromY, as all of a flat
     * world is: he goes through them as through any other, and never climbs up onto one.
     */
    @GameTest(template = FLOOR, batch = "gmo_rampage_terracotta", timeoutTicks = 4200)
    public static void godzillaGoesThroughHousesOfTerracottaAndSandstone(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 4, 3, 8);
        BlockPos[] corners = {at(helper, -4, 0, 40), at(helper, -4, 0, 58), at(helper, -4, 0, 76), at(helper, 9, 0, 58)};
        Block[] walls = {Blocks.WHITE_TERRACOTTA, Blocks.SANDSTONE, Blocks.STONE, Blocks.STRIPPED_OAK_LOG};
        for (int i = 0; i < corners.length; i++) {
            house(level, corners[i], walls[i], Blocks.SPRUCE_PLANKS);
        }
        BlockPos under = at(helper, -4, 0, -4);
        house(level, under, Blocks.TERRACOTTA, Blocks.SANDSTONE);
        GodzillaEntity[] godzilla = {null};
        double[] top = {-1.0};
        int[] since = {0};
        helper.onEachTick(() -> {
            if (godzilla[0] == null && ground.ready()) {
                GodzillaEntity g = ModEntities.GODZILLA.get().create(level);
                BlockPos on = at(helper, 0, 8, 0);
                g.moveTo(on.getX() + 0.5, on.getY(), on.getZ() + 0.5, 0.0F, 0.0F);
                g.skipIntro();
                g.setBreathCooldown(1000000);
                g.setWalkFloorY(level.getMaxBuildHeight());
                level.addFreshEntity(g);
                godzilla[0] = g;
            } else if (godzilla[0] != null) {
                double up = godzilla[0].getY() - SKY;
                since[0]++;
                if (top[0] >= 0.0 || up < 0.5) {
                    top[0] = Math.max(top[0], up);      // (once he's come down off the first)
                } else if (since[0] > 200) {
                    helper.fail("he's still " + up + " up on a sandstone roof, " + since[0] + " ticks on");
                }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla[0] != null, "the ground isn't all ticking yet");
            GodzillaEntity g = godzilla[0];
            String state = " (he's at " + g.position().subtract(Vec3.atBottomCenterOf(at(helper, 0, 0, 0))) + ", after " + g.getRuining()
                    + ", been " + top[0] + " up)";
            helper.assertTrue(top[0] >= 0.0 && standing(level, under) < FLAT, "the house under his feet's to go, " + standing(level, under) + " left" + state);
            for (int i = 0; i < corners.length; i++) {
                helper.assertTrue(!Structures.standing(level, corners[i].offset(4, 7, 4)) && standing(level, corners[i]) < FLAT,
                        "the house of " + walls[i] + " is to be flattened, " + standing(level, corners[i]) + " blocks left" + state);
            }
            helper.assertTrue(top[0] < 3.0, "and he's never to climb up onto one" + state);
            ground.close(g);
        });
    }

    /** A cabin of stripped logs with its roof gone is still a building to him; the same of logs may be trees. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_cabin")
    public static void bareWallsOfStrippedLogsStillStand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Block log : new Block[] {Blocks.STRIPPED_OAK_LOG, Blocks.OAK_LOG}) {
            for (BlockPos p : BlockPos.betweenClosed(at(helper, 0, 0, 0), at(helper, 8, 5, 8))) {
                if (p.getX() == at(helper, 0, 0, 0).getX() || p.getZ() == at(helper, 0, 0, 0).getZ()) {
                    level.setBlock(p, log.defaultBlockState(), 2);
                }
            }
            boolean stands = Structures.standing(level, at(helper, 4, 5, 4));
            BlockPos.betweenClosed(at(helper, 0, 0, 0), at(helper, 8, 5, 8)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            helper.assertTrue(stands == (log == Blocks.STRIPPED_OAK_LOG), log + " walls: " + stands);
        }
        helper.succeed();
    }

    /** A hill of rock between him and a house: he climbs over it, and the hill's still there. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_hill", timeoutTicks = 2400)
    public static void godzillaClimbsAHillAndDoesntDigThroughIt(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 3, 2, 7);
        // (a steep one, sheer in front, 12 high, 88 wide: no way round it)
        int[] made = {0};
        BlockPos from = at(helper, -44, 0, 30);
        for (BlockPos p : BlockPos.betweenClosed(from, from.offset(88, 11, 15))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            made[0]++;
        }
        house(level, at(helper, -4, 0, 84));
        GodzillaEntity[] godzilla = {null};
        double[] top = {0.0};
        helper.onEachTick(() -> {
            if (godzilla[0] == null && ground.ready()) {
                GodzillaEntity g = put(helper, ModEntities.GODZILLA.get(), 0, 0.0F);
                g.skipIntro();
                g.setBreathCooldown(1000000);
                g.setWalkFloorY(Integer.MIN_VALUE);
                godzilla[0] = g;
            }
            if (godzilla[0] != null) {
                top[0] = Math.max(top[0], godzilla[0].getY() - SKY);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla[0] != null, "the ground isn't all ticking yet");
            GodzillaEntity g = godzilla[0];
            double z = g.getZ() - at(helper, 0, 0, 0).getZ();
            helper.assertTrue(z > 50.0, "he should be over it by now, not at " + z + " (as high as " + top[0] + "): " + g.whatHesAt());
            helper.assertTrue(top[0] > 10.0, "over the top of it, no higher than " + top[0]);
            int left = 0;
            for (BlockPos p : BlockPos.betweenClosed(from, from.offset(88, 11, 15))) {
                left += level.getBlockState(p).isAir() ? 0 : 1;
            }
            helper.assertTrue(left > made[0] * 0.93, "and it should still be there, " + left + " of " + made[0] + " blocks");
            ground.close(g);
        });
    }

    // ------------------------------------------------------------------ King Ghidorah, village after village

    /**
     * Risen, he makes for a village: his anti-gravity beams before anything else, the moment he's there; and with no
     * villagers in it, he's off to the next (one's registered far off), whatever's left standing.
     */
    @GameTest(template = FLOOR, batch = "gmo_rampage_villages", timeoutTicks = 6000)
    public static void kingGhidorahLiftsAVillageAndGoesOnToTheNext(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 5, 3, 10);
        BlockPos village = at(helper, 0, 0, 90);
        BlockPos next = at(helper, 0, 0, 900);
        BlockPos[] corners = {at(helper, -16, 0, 80), at(helper, 4, 0, 78), at(helper, -4, 0, 100)};
        for (BlockPos corner : corners) {
            house(level, corner);
        }
        Settlements.get(level.getServer()).register("rampage_test_next", level, next, 32);
        KingGhidorahEntity[] king = {null};
        int[] first = {0};
        int[] lifts = {0};
        int[] was = {0};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = ghidorah(helper, 0, 0.0F, true);
                    king[0].seekVillage(village);
                }
                return;
            }
            int action = king[0].getAction();
            if (king[0].atVillage() && first[0] == 0 && action != 0 && action != KingGhidorahEntity.ACTION_CONQUER) {
                first[0] = action;
            }
            if (action != was[0] && action == KingGhidorahEntity.ACTION_LIFT) {
                lifts[0]++;
            }
            was[0] = action;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(king[0] != null, "the ground isn't all ticking yet");
            String state = " (" + king[0].conquestState() + "; " + king[0].flightState() + ", action " + king[0].getAction() + ", " + lifts[0] + " lifts)";
            helper.assertTrue(first[0] == 0 || first[0] == KingGhidorahEntity.ACTION_LIFT, "his anti-gravity beams are to come first, not " + first[0] + state);
            helper.assertTrue(lifts[0] > 0, "he should have used his anti-gravity beams on it" + state);
            helper.assertTrue(java.util.Arrays.stream(corners).anyMatch(c -> !Structures.standing(level, c.offset(4, 7, 4))), "with houses of it down" + state);
            // (the nearest: the one registered, or one of the world's own that's nearer still)
            BlockPos to = king[0].conquestVillage();
            helper.assertTrue(king[0].razedVillages().size() == 1 && to != null && !to.equals(king[0].razedVillages().get(0))
                    && (next.equals(to) || village.distSqr(to.atY(village.getY())) < village.distSqr(next)), "and he's to go on to the next" + state);
            helper.assertTrue(king[0].isFlying() || king[0].isRemoved(), "flying there" + state);
            Settlements.get(level.getServer()).remove("rampage_test_next");
            ground.close(king[0]);
        });
    }

    /** Nobody to hunt, no village he's making for: a building in sight, and he tears it up. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_sight", timeoutTicks = 3000)
    public static void kingGhidorahLiftsWhateverHeSeesBuilt(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 3, 2, 8);
        BlockPos corner = at(helper, -4, 0, 60);
        house(level, corner);
        KingGhidorahEntity[] king = {null};
        boolean[] lifted = {false};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = ghidorah(helper, 0, 0.0F, true);
                }
                return;
            }
            lifted[0] |= king[0].antiGravity() != null && king[0].antiGravity().torn() > 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(king[0] != null, "the ground isn't all ticking yet");
            String state = " (" + king[0].conquestState() + ", action " + king[0].getAction() + ")";
            helper.assertTrue(lifted[0], "he should have torn it up with his anti-gravity beams" + state);
            helper.assertTrue(!Structures.standing(level, corner.offset(4, 7, 4)), "and brought it down" + state);
            helper.assertTrue(!king[0].isConquering(), "then he's done with it" + state);
            ground.close(king[0]);
        });
    }

    /** Destroying something, he sees a player: they're what he's after, then, not the building; and Minus Zero comes before them. */
    @GameTest(template = FLOOR, batch = "gmo_rampage_notices", timeoutTicks = 2400)
    public static void destroyingSomethingHeTurnsOnAPlayerHeSeesAndOnMinusZeroFirst(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 3, 2, 8);
        for (int i = 0; i < 3; i++) {
            house(level, at(helper, -18 + 14 * i, 0, 78));
        }
        KingGhidorahEntity[] king = {null};
        net.minecraft.world.entity.player.Player player = GhidorahGameTests.survivalPlayer(helper);
        GodzillaMinusZeroEntity[] zero = {null};
        long[] came = {-1L};
        helper.onEachTick(() -> {
            if (king[0] == null) {
                if (ground.ready()) {
                    king[0] = ghidorah(helper, 0, 0.0F, true);
                    king[0].seekVillage(at(helper, 0, 0, 82));
                }
            } else if (came[0] < 0L && king[0].atVillage() && king[0].antiGravity() != null) {
                // (his beams at it already: now there's somebody there)
                came[0] = helper.getTick();
                Vec3 at = king[0].position().add(24.0, 0.0, 10.0);
                player.moveTo(at.x, at.y, at.z);
                player.setInvulnerable(true);
                level.addFreshEntity(player);
            } else if (came[0] >= 0L && zero[0] == null && king[0].getTarget() == player) {
                zero[0] = put(helper, ModEntities.GODZILLA_MINUS_ZERO.get(), 110, 180.0F);
                zero[0].skipIntro();
                zero[0].setNoAi(true);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(king[0] != null, "the ground isn't all ticking yet");
            String state = " (" + king[0].conquestState() + ", action " + king[0].getAction() + ", target " + king[0].getTarget() + ")";
            helper.assertTrue(came[0] >= 0L, "he should be at it" + state);
            helper.assertTrue(zero[0] != null, "he's to go for the player" + state);
            helper.assertTrue(king[0].getTarget() == zero[0], "and for Minus Zero before them" + state);
            player.discard();
            ground.close(king[0], zero[0]);
        });
    }

    // ------------------------------------------------------------------ a building in the face

    @GameTest(template = FLOOR, batch = "gmo_rampage_throw", timeoutTicks = 700)
    public static void kingGhidorahThrowsABuildingAtGodzillasHead(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 3, 2, 11);
        BlockPos corner = at(helper, 24, 0, 30);
        BlockPos roof = house(level, corner);
        KingGhidorahEntity g = ghidorah(helper, 0, 0.0F, false);
        GodzillaMinusZeroEntity zero = put(helper, ModEntities.GODZILLA_MINUS_ZERO.get(), 80, 180.0F);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        long[] from = {-1};
        long[] hit = {-1};
        double[] was = {0.0};
        int[] lay = {0};
        int[] most = {0};
        double[] high = {0.0};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    helper.assertTrue(roof.equals(Structures.nearest(level, g.blockPosition(), 14.0, 140.0, p -> false))
                            || Structures.standing(level, roof), "he should see the house");
                    g.startThrow(zero, roof);
                }
                return;
            }
            long t = helper.getTick() - from[0];
            List<LiftedBlocksEntity> pieces = level.getEntitiesOfClass(LiftedBlocksEntity.class, new AABB(g.blockPosition()).inflate(200.0), LiftedBlocksEntity::isWhole);
            most[0] = Math.max(most[0], pieces.size());
            for (LiftedBlocksEntity piece : pieces) {
                high[0] = Math.max(high[0], piece.getY() - SKY);
            }
            if (hit[0] < 0) {
                helper.assertTrue(t < KingGhidorahEntity.BEAM_END_AT + 45, "it should have hit him by now: " + most[0] + " pieces, up to " + high[0]);
                if (zero.isKnockedBack()) {
                    hit[0] = helper.getTick();
                    was[0] = zero.getZ();
                    helper.assertTrue(most[0] >= 8 && high[0] > 40.0, "a whole house, held up high first: " + most[0] + " pieces, " + high[0] + " up");
                    helper.assertTrue(standing(level, corner) < 60, "torn off its ground, " + standing(level, corner) + " blocks left");
                    helper.assertTrue(g.hasThrown(), "and that's his one throw of the fight");
                    helper.assertTrue(zero.getHealth() < zero.getMaxHealth(), "it should have hurt him");
                }
                return;
            }
            long since = helper.getTick() - hit[0];
            lay[0] += zero.isFelled() ? 1 : 0;
            if (since == 60) {
                double back = zero.getZ() - was[0];
                helper.assertTrue(back > 46.0 && back < 53.0, "knocked 50 blocks back, went " + back);
                helper.assertTrue(zero.isFelled(), "and lying there, out cold");
            }
            if (since > 60 && !zero.isKnockedBack()) {
                helper.assertTrue(lay[0] >= 76 && lay[0] <= 84, "out for 4 s, was for " + lay[0] + " ticks");
                helper.assertTrue(since < 150, "on his feet again soon after: " + since);
                ground.close(g, zero);
                helper.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ how far their beams reach

    @GameTest(template = FLOOR, batch = "gmo_rampage_reach", timeoutTicks = 500)
    public static void kingGhidorahsBeamsReachWellOver200Blocks(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 1, 1, 18);
        BlockPos wall = at(helper, 0, 0, 250);
        // (far deeper than the hole their first strike makes in it: there's still some for them to blow up)
        for (BlockPos p : BlockPos.betweenClosed(wall.offset(-12, 0, 0), wall.offset(12, 30, 35))) {
            level.setBlock(p, Blocks.BRICKS.defaultBlockState(), 2);
        }
        KingGhidorahEntity g = ghidorah(helper, 0, 0.0F, false);
        long[] from = {-1};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    g.startBeam(Vec3.atCenterOf(wall.offset(0, 12, 0)));
                }
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == KingGhidorahEntity.Head.MIDDLE.fireAt + 1) {
                Vec3 mouth = g.beamMouth(KingGhidorahEntity.Head.MIDDLE);
                BeamPath.Strike strike = g.beamStrike(KingGhidorahEntity.Head.MIDDLE, mouth, g.getAim());
                helper.assertTrue(strike.struck() && strike.at().distanceTo(mouth) > 200.0,
                        "his beam should strike the wall 250 blocks off, not " + strike.at().distanceTo(mouth) + " off");
            }
            if (t == KingGhidorahEntity.Head.MIDDLE.fireAt + 60) {
                helper.assertTrue(g.trailBlasts() > 0, "and explode there");
                helper.assertTrue(level.getBlockState(wall.offset(0, 12, 0)).isAir(), "the wall there blown away");
                // (and with nothing in their way at all, nothing blows up in mid-air)
                int blasts = g.trailBlasts();
                g.startBeam(g.position().add(0.0, 120.0, 100.0));
                from[0] = Long.MAX_VALUE;
                helper.runAfterDelay(KingGhidorahEntity.Head.MIDDLE.fireAt + 60, () -> {
                    helper.assertTrue(g.isFiringAny(), "his beams should be up in the sky");
                    helper.assertTrue(g.trailBlasts() == blasts, "with nothing there to blow up: " + (g.trailBlasts() - blasts));
                    ground.close(g);
                    for (BlockPos p : BlockPos.betweenClosed(wall.offset(-12, 0, 0), wall.offset(12, 30, 35))) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                    }
                    helper.succeed();
                });
            }
        });
    }

    // ------------------------------------------------------------------ a head growing back

    @GameTest(template = FLOOR, batch = "gmo_rampage_regrow", timeoutTicks = 700)
    public static void aHeadCutOffGrowsBackSlowlyAsHeTransforms(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Ground ground = new Ground(helper, 2, 2, 2);
        KingGhidorahEntity g = ghidorah(helper, 0, 0.0F, false);
        long[] from = {-1};
        float last = -1.0F;
        for (float t = 0.0F; t <= KingGhidorahEntity.G_TRANSFORM_SECONDS; t += 0.05F) {
            float k = KingGhidorahEntity.regrown(t);
            helper.assertTrue(k >= last - 1.0E-4F && k - last < 0.03F || last < 0.0F, "it's to grow little by little, " + last + " to " + k + " at " + t);
            last = k;
        }
        helper.assertTrue(last == 1.0F && KingGhidorahEntity.regrown(1.0F) == 0.0F, "from nothing to all of it");
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (ground.ready()) {
                    from[0] = helper.getTick();
                    g.severHead(KingGhidorahEntity.Head.LEFT, 60);      // (due back in 4 s: not before he's G-Ghidorah, all the same)
                    g.startGTransform();
                }
                return;
            }
            long t = helper.getTick() - from[0];
            int length = com.npjt25.godzillaminusone.Config.G_TRANSFORM_TICKS.get();
            if (t == length / 2) {
                helper.assertTrue(g.isTransformingToG() && g.isSevered(KingGhidorahEntity.Head.LEFT), "half way through, it's still growing");
            }
            List<GGhidorahEntity> done = level.getEntitiesOfClass(GGhidorahEntity.class, new AABB(at(helper, 0, 0, 0)).inflate(60.0));
            if (!done.isEmpty()) {
                helper.assertTrue(!done.get(0).isSevered(KingGhidorahEntity.Head.LEFT), "G-Ghidorah should have all his heads");
                ground.close(g, done.get(0));
                helper.succeed();
            }
        });
    }
}
