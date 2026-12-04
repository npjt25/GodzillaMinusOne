package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.npjt25.godzillaminusone.entity.TankShellEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The tank (entity.TankEntity): its shells take a 500th of each monster's health; on its own it shells Godzilla from
 * 40 to 50 blocks off, drives in on him from further, and backs away (firing still) when he's closer than 15; one of
 * the monsters' blows (or walking into it) wrecks it at once, while a player takes a few blows to break it up and it
 * never turns on them; it guards villagers from hostile mobs. The tests with room to drive in are played on a stone
 * platform up in the open air over the test (the tests' own pockets are deep underground, and small).
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class TankGameTests {
    private static final String FLOOR = "test_floor";
    /** How high up the platform tests are played. */
    private static final int SKY = 250;

    private static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    /** The middle of a platform test: up over the test. */
    private static BlockPos base(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4, 0, 4)).atY(SKY);
    }

    /** A stone platform (or none again) over the test, from (x0, z0) to (x1, z1) about {@link #base}. */
    private static void platform(GameTestHelper helper, int x0, int z0, int x1, int z1, boolean on) {
        BlockPos b = base(helper);
        for (BlockPos p : BlockPos.betweenClosed(b.offset(x0, -1, z0), b.offset(x1, -1, z1))) {
            helper.getLevel().setBlock(p, (on ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
    }

    /** The chunks under (x0, z0) to (x1, z1) about {@link #base} kept loaded and ticking (or let go); one spot in each. */
    private static List<BlockPos> force(GameTestHelper helper, int x0, int z0, int x1, int z1, boolean on) {
        BlockPos b = base(helper);
        List<BlockPos> spots = new ArrayList<>();
        for (int cx = (b.getX() + x0) >> 4; cx <= (b.getX() + x1) >> 4; cx++) {
            for (int cz = (b.getZ() + z0) >> 4; cz <= (b.getZ() + z1) >> 4; cz++) {
                helper.getLevel().setChunkForced(cx, cz, on);
                spots.add(new BlockPos(cx * 16 + 8, SKY, cz * 16 + 8));
            }
        }
        return spots;
    }

    /**
     * Once every chunk in {@code spots} is ticking its entities (newly forced chunks take a while, and anything in one
     * that isn't yet stands frozen), runs {@code start}; from the tick after, {@code each}.
     */
    private static void whenReady(GameTestHelper helper, List<BlockPos> spots, Runnable start, Runnable each) {
        long[] began = {-1L};
        helper.onEachTick(() -> {
            if (began[0] < 0L) {
                if (!spots.stream().allMatch(p -> helper.getLevel().isPositionEntityTicking(p))) {
                    if (helper.getTick() % 100 == 0) {
                        GodzillaMinusOne.LOGGER.info("tank tests: tick {}: {} of {} platform chunks not ticking yet", helper.getTick(),
                                spots.stream().filter(p -> !helper.getLevel().isPositionEntityTicking(p)).count(), spots.size());
                    }
                    helper.assertTrue(helper.getTick() < 900, "the platform's chunks should be up and ticking");
                    return;
                }
                began[0] = helper.getTick();
                start.run();
                return;
            }
            each.run();
        });
    }

    private static TankEntity tankAt(ServerLevel level, Vec3 at, float yaw) {
        TankEntity tank = TankEntity.create(level, at, yaw);
        level.addFreshEntity(tank);
        return tank;
    }

    /** Godzilla, up and about (past his entrance) but standing still, at {@code at}, facing {@code yaw}. */
    private static GodzillaEntity stillGodzilla(ServerLevel level, EntityType<? extends GodzillaEntity> type, Vec3 at, float yaw) {
        GodzillaEntity g = type.create(level);
        g.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        level.addFreshEntity(g);
        g.skipIntro();
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        return g;
    }

    private static void gone(Entity... entities) {
        for (Entity e : entities) {
            if (e != null) {
                e.discard();
            }
        }
    }

    // ------------------------------------------------------------------ the shells

    /** A shell takes a 500th of each monster's health (through their armour), every shell counting, back to back. */
    @GameTest(template = FLOOR, batch = "gmo_tank_share", timeoutTicks = 100)
    public static void tankShellTakesA500thOfEachMonster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = floorY(helper);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floor + 1, 4)));
        TankEntity tank = tankAt(level, at.add(0.0, 0.0, -3.0), 0.0F);
        tank.setNoAi(true);
        TankShellEntity shell = new TankShellEntity(level, tank, null, at, Vec3.ZERO);
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, shell, tank);

        GodzillaEntity minusOne = stillGodzilla(level, ModEntities.GODZILLA.get(), at, 0.0F);
        GodzillaEntity minusZero = stillGodzilla(level, ModEntities.GODZILLA_MINUS_ZERO.get(), at, 0.0F);
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        king.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(king);
        king.setNoAi(true);
        king.setDigs(false);
        GhidorahEntity wyvern = ModEntities.GHIDORAH.get().create(level);
        wyvern.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(wyvern);
        wyvern.setScripted(true);
        wyvern.skipEntrance();

        List<String> wrong = new ArrayList<>();
        for (LivingEntity monster : List.of(minusOne, minusZero, king, wyvern)) {
            float share = monster.getMaxHealth() / 500.0F;
            helper.assertTrue(Math.abs(TankShellEntity.damageTo(monster) - share) < 1.0e-4F, "a shell's damage to " + monster + " should be a 500th");
            float before = monster.getHealth();
            boolean first = monster.hurt(source, TankShellEntity.damageTo(monster));
            boolean second = monster.hurt(source, TankShellEntity.damageTo(monster));
            float lost = before - monster.getHealth();
            GodzillaMinusOne.LOGGER.info("tank shells: {} lost {} of {} to two shells (a 500th is {})", monster.getType().toShortString(),
                    lost, monster.getMaxHealth(), share);
            if (!first || !second || Math.abs(lost - 2.0F * share) > share * 0.01F + 1.0e-3F) {
                wrong.add(String.format(Locale.ROOT, "%s lost %.4f (two 500ths: %.4f; hit %s, %s)", monster.getType().toShortString(),
                        lost, 2.0F * share, first, second));
            }
        }
        helper.assertTrue(wrong.isEmpty(), "two shells should take two 500ths of each monster's health: " + wrong);
        // (and the ordinary rules stand: nothing else but naval mines hurts Godzilla)
        float before = minusOne.getHealth();
        helper.assertFalse(minusOne.hurt(level.damageSources().generic(), 500.0F), "generic damage should still be ignored");
        helper.assertTrue(minusOne.getHealth() == before, "his health should be unchanged");
        gone(tank, minusOne, minusZero, king, wyvern);
        helper.succeed();
    }

    // ------------------------------------------------------------------ on its own, against Godzilla

    /** 47 blocks from Godzilla (to his near side), it stays where it is and shells him: a 500th of his health a shell. */
    @GameTest(template = FLOOR, batch = "gmo_tank_range", timeoutTicks = 1400)
    public static void tankShellsGodzillaFromItsRange(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, -10, -10, 10, 66, true);
        List<BlockPos> spots = force(helper, -10, -10, 10, 66, true);
        Vec3 at = Vec3.atBottomCenterOf(base(helper));
        TankEntity[] tank = new TankEntity[1];
        GodzillaEntity[] g = new GodzillaEntity[1];
        float[] last = new float[1];
        whenReady(helper, spots, () -> {
            tank[0] = tankAt(level, at, 0.0F);
            g[0] = stillGodzilla(level, ModEntities.GODZILLA.get(), at.add(0.0, 0.0, 52.0), 180.0F);
            last[0] = g[0].getHealth();
        }, () -> {
            float health = g[0].getHealth();
            if (helper.getTick() % 40 == 0) {
                GodzillaMinusOne.LOGGER.info("tank range: tick {}: target {}, reload {}, turret {}, gun {}, {} blocks off, shells {}",
                        helper.getTick(), tank[0].getTarget(), tank[0].getReload(), tank[0].getTurretYaw(1.0F), tank[0].getGunPitch(1.0F),
                        tank[0].distanceAcross(g[0]), level.getEntitiesOfClass(TankShellEntity.class, tank[0].getBoundingBox().inflate(120.0)).size());
            }
            if (health >= last[0] - 1.0e-3F) {
                return;
            }
            float share = g[0].getMaxHealth() / 500.0F;
            float lost = last[0] - health;
            double moved = tank[0].position().distanceTo(at);
            double across = tank[0].distanceAcross(g[0]);
            GodzillaMinusOne.LOGGER.info("tank range: hit, {} lost (a 500th is {}), tank moved {}, {} blocks off", lost, share, moved, across);
            gone(tank[0], g[0]);
            platform(helper, -10, -10, 10, 66, false);
            force(helper, -10, -10, 10, 66, false);
            helper.assertTrue(Math.abs(lost - share) < share * 0.02F, "one shell should take a 500th of his health: lost " + lost + ", a 500th " + share);
            helper.assertTrue(moved < 1.5, "from 47 blocks it should hold its ground, but it moved " + moved);
            helper.succeed();
        });
    }

    /** 75 blocks from Godzilla, it drives in on him to within 50 (not much closer than 45) and shells him from there. */
    @GameTest(template = FLOOR, batch = "gmo_tank_close_in", timeoutTicks = 1800)
    public static void tankClosesInOnGodzillaFromFarOff(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, -12, -10, 12, 92, true);
        List<BlockPos> spots = force(helper, -12, -10, 12, 92, true);
        Vec3 at = Vec3.atBottomCenterOf(base(helper));
        TankEntity[] tank = new TankEntity[1];
        GodzillaEntity[] g = new GodzillaEntity[1];
        float[] start = new float[1];
        double[] closest = {Double.MAX_VALUE};
        whenReady(helper, spots, () -> {
            tank[0] = tankAt(level, at, 0.0F);
            g[0] = stillGodzilla(level, ModEntities.GODZILLA.get(), at.add(0.0, 0.0, 80.0), 180.0F);
            start[0] = g[0].getHealth();
        }, () -> {
            double across = tank[0].distanceAcross(g[0]);
            closest[0] = Math.min(closest[0], across);
            if (helper.getTick() % 40 == 0) {
                GodzillaMinusOne.LOGGER.info("tank close in: tick {}: {} blocks off, at {}, speed {}", helper.getTick(), across,
                        tank[0].position(), tank[0].getSpeed2D());
            }
            if (across > TankEntity.FIRE_RANGE || g[0].getHealth() >= start[0] - 1.0e-3F) {
                return;
            }
            gone(tank[0], g[0]);
            platform(helper, -12, -10, 12, 92, false);
            force(helper, -12, -10, 12, 92, false);
            helper.assertTrue(closest[0] >= 38.0, "it should stop at about 45 blocks, not come in to " + closest[0]);
            helper.succeed();
        });
    }

    /** Godzilla 10 blocks off: it backs away to 20, firing at him still. */
    @GameTest(template = FLOOR, batch = "gmo_tank_back_off", timeoutTicks = 1600)
    public static void tankBacksAwayFromGodzillaFiringStill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, -12, -50, 12, 24, true);
        List<BlockPos> spots = force(helper, -12, -50, 12, 24, true);
        Vec3 at = Vec3.atBottomCenterOf(base(helper));
        TankEntity[] tank = new TankEntity[1];
        GodzillaEntity[] g = new GodzillaEntity[1];
        float[] start = new float[1];
        whenReady(helper, spots, () -> {
            tank[0] = tankAt(level, at, 0.0F);
            g[0] = stillGodzilla(level, ModEntities.GODZILLA.get(), at.add(0.0, 0.0, 15.0), 180.0F);
            start[0] = g[0].getHealth();
        }, () -> {
            double across = tank[0].distanceAcross(g[0]);
            if (helper.getTick() % 40 == 0) {
                GodzillaMinusOne.LOGGER.info("tank back off: tick {}: {} blocks off, at {}, facing {}, speed {}", helper.getTick(), across,
                        tank[0].position(), tank[0].getYRot(), tank[0].getSpeed2D());
            }
            helper.assertTrue(tank[0].isAlive(), "the tank should still be there");
            if (across < TankEntity.BACKED_OFF - 0.5 || g[0].getHealth() >= start[0] - 1.0e-3F) {
                return;
            }
            boolean away = tank[0].getZ() < at.z - 5.0;
            gone(tank[0], g[0]);
            platform(helper, -12, -50, 12, 24, false);
            force(helper, -12, -50, 12, 24, false);
            helper.assertTrue(away, "it should have backed away from him");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ wrecked, broken up

    /**
     * One of the monsters' blows wrecks it at once, whatever the blow: Godzilla's, King Ghidorah's stomp, Ghidorah's
     * bite; and so does one of them walking into it. Gone (and nothing dropped) a second later.
     */
    @GameTest(template = FLOOR, batch = "gmo_tank_wrecked", timeoutTicks = 140)
    public static void monstersWreckATankAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = floorY(helper);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floor + 1, 4)));
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(level);
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        GhidorahEntity wyvern = ModEntities.GHIDORAH.get().create(level);
        List<DamageSource> blows = List.of(level.damageSources().mobAttack(godzilla),
                ModDamageTypes.source(level, ModDamageTypes.STOMP, king), level.damageSources().mobAttack(wyvern));
        List<TankEntity> hit = new ArrayList<>();
        for (DamageSource blow : blows) {
            TankEntity tank = tankAt(level, at, 0.0F);
            tank.setNoAi(true);
            helper.assertTrue(tank.hurt(blow, 0.5F), "a monster's blow should land");
            helper.assertTrue(tank.isDeadOrDying() && tank.wasWrecked(), "a monster's blow (" + blow.getMsgId() + ") should wreck it at once");
            hit.add(tank);
        }
        // (his radiation, round him and as he charges his breath, is his but no blow: it doesn't touch a tank)
        TankEntity nearHim = tankAt(level, at, 0.0F);
        nearHim.setNoAi(true);
        helper.assertFalse(nearHim.hurt(ModDamageTypes.source(level, ModDamageTypes.RADIATION, godzilla), 5.0F),
                "Godzilla's radiation shouldn't touch a tank");
        helper.assertTrue(nearHim.isAlive() && !nearHim.wasWrecked() && nearHim.getHealth() == nearHim.getMaxHealth(),
                "a tank in Godzilla's radiation should be unharmed");
        nearHim.discard();
        TankEntity walkedInto = tankAt(level, at, 0.0F);
        walkedInto.setNoAi(true);
        GodzillaEntity standing = stillGodzilla(level, ModEntities.GODZILLA.get(), at.add(3.0, 0.0, 0.0), 0.0F);
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(walkedInto.isDeadOrDying() && walkedInto.wasWrecked(), "Godzilla standing on it should wreck it");
            standing.discard();
        });
        helper.runAfterDelay(TankEntity.WRECK_TICKS + 20, () -> {
            for (TankEntity tank : hit) {
                helper.assertTrue(tank.isRemoved(), "a wreck should be gone once it has smouldered a while");
            }
            List<ItemEntity> eggs = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(8.0),
                    e -> e.getItem().is(ModItems.TANK_SPAWN_EGG.get()));
            helper.assertTrue(eggs.isEmpty(), "a tank wrecked by a monster should leave nothing");
            helper.succeed();
        });
    }

    /**
     * A player's blows hurt it as a mob's would: a diamond sword's (7) takes six; it never turns on them for it; and
     * broken up by them, it drops its egg (as a boat does itself).
     */
    @GameTest(template = FLOOR, batch = "gmo_tank_player", timeoutTicks = 80)
    public static void aPlayerTakesAFewBlowsAndTheTankNeverTurnsOnThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = floorY(helper);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floor + 1, 4)));
        TankEntity tank = tankAt(level, at, 0.0F);
        Player player = helper.makeMockPlayer();
        player.moveTo(at.x + 4.0, at.y, at.z, 90.0F, 0.0F);
        DamageSource sword = level.damageSources().playerAttack(player);
        for (int i = 0; i < 5; i++) {
            tank.invulnerableTime = 0;
            helper.assertTrue(tank.hurt(sword, 7.0F), "a player's blow should hurt it");
        }
        helper.assertTrue(tank.isAlive() && Math.abs(tank.getHealth() - 5.0F) < 1.0e-3F,
                "five blows of 7 should leave it 5 of its 40: " + tank.getHealth());
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(tank.getTarget() == null, "it should never turn on a player: its target " + tank.getTarget());
            tank.invulnerableTime = 0;
            tank.hurt(sword, 7.0F);
            helper.assertTrue(tank.isDeadOrDying() && !tank.wasWrecked(), "the sixth blow should break it up");
            List<ItemEntity> eggs = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(8.0),
                    e -> e.getItem().is(ModItems.TANK_SPAWN_EGG.get()));
            helper.assertTrue(eggs.size() == 1, "broken up by a player it should drop its egg: " + eggs.size());
            eggs.forEach(Entity::discard);
            tank.discard();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ Godzilla answers

    /**
     * Tanks bring Godzilla Minus One down to 3/4 of his health: he turns on them and charges his atomic breath, at the
     * tank nearest the middle of those stationed round the one that fired; once (a second shell changes nothing).
     * Minus Zero doesn't.
     */
    @GameTest(template = FLOOR, batch = "gmo_tank_answered", timeoutTicks = 60)
    public static void godzillaAnswersTheTanksWithHisBreathAtThreeQuarters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = floorY(helper);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, floor + 1, 4)));
        level.setChunkForced(BlockPos.containing(at).getX() >> 4, BlockPos.containing(at).getZ() >> 4, true);
        // three tanks in a row, 10 blocks off: the one that fires on him at one end
        TankEntity fired = tankAt(level, at.add(-3.0, 0.0, -10.0), 0.0F);
        TankEntity middle = tankAt(level, at.add(0.5, 0.0, -10.0), 0.0F);
        TankEntity other = tankAt(level, at.add(4.0, 0.0, -10.0), 0.0F);
        for (TankEntity t : List.of(fired, middle, other)) {
            t.setNoAi(true);
        }
        TankShellEntity shell = new TankShellEntity(level, fired, null, at, Vec3.ZERO);
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, shell, fired);

        GodzillaEntity minusOne = stillGodzilla(level, ModEntities.GODZILLA.get(), at, 180.0F);
        float share = TankShellEntity.damageTo(minusOne);
        minusOne.setHealth(minusOne.getMaxHealth() * GodzillaEntity.TANKS_ANSWERED_AT + 1.5F * share);
        minusOne.hurt(source, share);
        helper.assertTrue(!minusOne.answeredTanks() && !minusOne.isCharging(), "above 3/4 of his health he shouldn't answer yet");
        minusOne.hurt(source, share);
        helper.assertTrue(minusOne.getHealth() <= minusOne.getMaxHealth() * GodzillaEntity.TANKS_ANSWERED_AT, "two shells should take him to 3/4");
        helper.assertTrue(minusOne.answeredTanks() && minusOne.isCharging() && minusOne.getChargeTicks() == 0,
                "at 3/4 of his health he should start charging his breath");
        helper.assertTrue(minusOne.getTarget() == middle, "his breath should be for where the tanks are (the middle one): " + minusOne.getTarget());
        minusOne.hurt(source, share);
        helper.assertTrue(minusOne.getChargeTicks() == 0, "another shell shouldn't start it over");
        minusOne.discard();

        GodzillaEntity minusZero = stillGodzilla(level, ModEntities.GODZILLA_MINUS_ZERO.get(), at, 180.0F);
        minusZero.setHealth(minusZero.getMaxHealth() * GodzillaEntity.TANKS_ANSWERED_AT + 0.5F * share);
        minusZero.hurt(source, share);
        helper.assertTrue(!minusZero.answeredTanks() && !minusZero.isCharging(), "Minus Zero shouldn't (only Minus One answers the tanks so)");
        gone(minusZero, fired, middle, other);
        level.setChunkForced(BlockPos.containing(at).getX() >> 4, BlockPos.containing(at).getZ() >> 4, false);
        helper.succeed();
    }

    // ------------------------------------------------------------------ Ghidorah's sounds

    /** Ghidorah's sets of sounds (its steps, idle sounds, flight idle roars, struggle) are taken in turn, each in order. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_sounds", timeoutTicks = 20)
    public static void ghidorahTakesItsSoundsInTurn(GameTestHelper helper) {
        for (List<RegistryObject<SoundEvent>> set : List.of(ModSounds.GHIDORAH_STEP, ModSounds.GHIDORAH_IDLE,
                ModSounds.GHIDORAH_FLIGHT_IDLE, ModSounds.GHIDORAH_STRUGGLE)) {
            for (int turn = 0; turn < set.size() * 2 + 1; turn++) {
                SoundEvent sound = GhidorahEntity.inTurn(set, turn);
                helper.assertTrue(sound == set.get(turn % set.size()).get(), "turn " + turn + " should be the next of the set: " + sound.getLocation());
                helper.assertTrue(turn == 0 || sound != GhidorahEntity.inTurn(set, turn - 1), "never the same one twice running");
            }
        }
        helper.assertTrue(ModSounds.GHIDORAH_STEP.size() == 4 && ModSounds.GHIDORAH_IDLE.size() == 2
                && ModSounds.GHIDORAH_FLIGHT_IDLE.size() == 2 && ModSounds.GHIDORAH_STRUGGLE.size() == 2, "the pack's sets: 4 steps, 2 of each other");
        helper.succeed();
    }

    // ------------------------------------------------------------------ guarding

    /** A husk 16 blocks off, beside a villager: the tank shells the husk dead; the villager isn't touched. */
    @GameTest(template = FLOOR, batch = "gmo_tank_guard", timeoutTicks = 1300)
    public static void tankGuardsAVillagerFromAHusk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, -8, -6, 8, 24, true);
        List<BlockPos> spots = force(helper, -8, -6, 8, 24, true);
        Vec3 at = Vec3.atBottomCenterOf(base(helper));
        TankEntity[] tank = new TankEntity[1];
        Husk[] husk = new Husk[1];
        Villager[] villager = new Villager[1];
        whenReady(helper, spots, () -> {
            tank[0] = tankAt(level, at, 0.0F);
            husk[0] = EntityType.HUSK.create(level);
            husk[0].moveTo(at.x - 1.0, at.y, at.z + 16.0, 180.0F, 0.0F);
            husk[0].setNoAi(true);
            level.addFreshEntity(husk[0]);
            villager[0] = EntityType.VILLAGER.create(level);
            villager[0].moveTo(at.x + 1.5, at.y, at.z + 17.0, 180.0F, 0.0F);
            villager[0].setNoAi(true);
            level.addFreshEntity(villager[0]);
        }, () -> {
            helper.assertTrue(tank[0].getTarget() != villager[0], "it should never go for a villager");
            if (husk[0].isAlive()) {
                return;
            }
            boolean unhurt = villager[0].getHealth() >= villager[0].getMaxHealth();
            gone(tank[0], villager[0]);
            platform(helper, -8, -6, 8, 24, false);
            force(helper, -8, -6, 8, 24, false);
            helper.assertTrue(unhurt, "the villager should be unhurt");
            helper.succeed();
        });
    }
}
