package com.npjt25.godzillaminusone.gametest;

import com.mojang.authlib.GameProfile;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.render.BlastTimeline;
import com.npjt25.godzillaminusone.entity.Blasts;
import com.npjt25.godzillaminusone.entity.Destruction;
import com.npjt25.godzillaminusone.entity.Rivals;
import com.npjt25.godzillaminusone.entity.GhidorahWeather;
import com.npjt25.godzillaminusone.entity.Flattening;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaStatueEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStatueEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.entity.NuclearBombEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.PlayerGodzilla;
import com.npjt25.godzillaminusone.entity.PlayerOdo;
import com.npjt25.godzillaminusone.entity.Radiation;
import com.npjt25.godzillaminusone.entity.SeaAround;
import com.npjt25.godzillaminusone.entity.FishCorpseEntity;
import com.npjt25.godzillaminusone.entity.SearchlightEntity;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruPart;
import com.npjt25.godzillaminusone.item.RemoteDetonatorItem;
import com.npjt25.godzillaminusone.menu.ShinseiMaruMenu;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEffects;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side checks of the add-on behaviour, run headless in CI with {@code ./gradlew runGameTestServer}.
 * Forge only loads game tests in development/test runs, never in a normal game.
 *
 * <p>Every batch reuses the same spot, and a 45 block Godzilla easily outlives the test that spawned him (he can
 * stand or swim above the area that gets cleared), so each test removes what it spawned when it passes, and any
 * Godzilla left over from a failed test is removed before the next one starts.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public final class ModGameTests {
    private static final String FLOOR = "test_floor";

    /**
     * (The tests' pocket is at y -60: below walkBreaksFromY, 60, he'd destroy nothing as he walks there. Each test's
     * Godzilla walks as he did before that rule, through whatever is in his way; walkingHeDestroysOnlyFromY60Up checks the
     * rule itself.)
     */
    /**
     * The chunk where {@code entity} is kept loaded and ticking: a test's own ground is, but what's spawned 4 blocks into it
     * can be over the line into the next chunk, where it might not be found for hundreds of ticks (or ever). Loaded now:
     * else the test could be over before it moved.
     */
    private static void keepTicking(GameTestHelper helper, Entity entity) {
        ChunkWaits.ready(helper.getLevel(), entity.blockPosition());
    }

    private static GodzillaEntity spawnGodzilla(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        GodzillaEntity godzilla = helper.spawn(ModEntities.GODZILLA.get(), 4, 1, 4);
        keepTicking(helper, godzilla);
        godzilla.setWalkFloorY(Integer.MIN_VALUE);
        return godzilla;
    }

    /**
     * Air in place of everything round {@code center} (absolute), {@code radius} out and from its row to {@code height}
     * above. (A Godzilla spawned at y 1 stands in the floor's own row: clear from the row above his feet.)
     */
    private static void clearAround(GameTestHelper helper, Vec3 center, int radius, int height) {
        BlockPos middle = BlockPos.containing(center);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, height, radius))) {
            if (!helper.getLevel().getBlockState(pos).isAir()) {
                helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static void removeLeftoverGodzillas(GameTestHelper helper) {
        List<GodzillaEntity> leftovers = new ArrayList<>(helper.getLevel().getEntities(ModEntities.GODZILLA.get(), e -> true));
        leftovers.addAll(helper.getLevel().getEntities(ModEntities.GODZILLA_MINUS_ZERO.get(), e -> true));
        for (GodzillaEntity leftover : leftovers) {
            GodzillaMinusOne.LOGGER.info("test at {}: removing a leftover {} at {}", helper.absolutePos(BlockPos.ZERO),
                    leftover.getType().toShortString(), leftover.position());
            leftover.discard();
        }
        removeLeftoverGhidorahs(helper);
    }

    private static GodzillaEntity spawnActiveGodzilla(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnGodzilla(helper);
        godzilla.skipIntro();
        return godzilla;
    }

    /** The layer of the test floor (the template sits one block above the test's structure block). */
    static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    /**
     * The test floor is only 9 x 9, in a pocket of a normal world: anything put beyond it sits in whatever rock, cave,
     * lava or ruin the world has there, in a chunk the test doesn't keep loaded. This keeps the chunks from (x0, z0)
     * to (x1, z1) loaded and ticking and carves a sealed room of air there, {@code height} blocks high, walled in
     * stone; the returned action lets go of the chunks it forced.
     */
    static Runnable room(GameTestHelper helper, int floor, int x0, int z0, int x1, int z1, int height) {
        BlockPos a = helper.absolutePos(new BlockPos(x0 - 1, floor, z0 - 1));
        BlockPos b = helper.absolutePos(new BlockPos(x1 + 1, floor, z1 + 1));
        List<long[]> chunks = new ArrayList<>();
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++) {
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                if (helper.getLevel().setChunkForced(cx, cz, true)) {
                    chunks.add(new long[]{cx, cz});
                }
            }
        }
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                for (int y = floor; y <= floor + height + 1; y++) {
                    boolean inside = x >= x0 && x <= x1 && z >= z0 && z <= z1 && y > floor && y <= floor + height;
                    helper.setBlock(new BlockPos(x, y, z), (inside ? Blocks.AIR : Blocks.STONE).defaultBlockState());
                }
            }
        }
        return () -> chunks.forEach(c -> helper.getLevel().setChunkForced((int) c[0], (int) c[1], false));
    }

    /**
     * At the end of a test: its entities go, and so does whatever its blasts set going that would carry on into the
     * next test's ground (the tests run one after another, on ground near each other): blast waves still spreading, and
     * blocks still flying as rubble. (An atomic breath test's ruins once buried the Odo Island Monster of the test after
     * it, in the corridor it had just cleared.)
     */
    static void remove(Entity... entities) {
        for (Entity entity : entities) {
            entity.discard();
        }
        if (entities.length > 0 && entities[0].level() instanceof ServerLevel level) {
            Destruction.stopBlasts(level);
            List<Entity> flying = new ArrayList<>();
            level.getAllEntities().forEach(e -> {
                if (e instanceof FallingBlockEntity) {
                    flying.add(e);
                }
            });
            flying.forEach(Entity::discard);
        }
    }

    private static void detonateMine(GameTestHelper helper, int x, int z) {
        NavalMineEntity mine = helper.spawn(ModEntities.NAVAL_MINE.get(), x, 1, z);
        mine.hurt(helper.getLevel().damageSources().generic(), 5.0F);
        helper.assertTrue(mine.isRemoved(), "a hurt naval mine should detonate");
    }

    /**
     * When each of Godzilla's phases began, by his own ticks. Not the test's: the tests stand in a world that's still
     * being generated round them, and a mob can go a while before its chunk lets it tick (once, Godzilla was still
     * emerging when the test had counted his 9 s), so a timer of his runs behind the test's.
     */
    private static Map<GodzillaEntity.Phase, Integer> phaseStarts(GameTestHelper helper, GodzillaEntity godzilla) {
        Map<GodzillaEntity.Phase, Integer> starts = new EnumMap<>(GodzillaEntity.Phase.class);
        starts.put(godzilla.getPhase(), godzilla.tickCount);
        GodzillaEntity.Phase[] last = {godzilla.getPhase()};
        helper.onEachTick(() -> {
            if (godzilla.getPhase() != last[0]) {
                last[0] = godzilla.getPhase();
                starts.putIfAbsent(last[0], godzilla.tickCount);
            }
        });
        return starts;
    }

    /** How many of his ticks went by from the start of phase {@code from} to the start of {@code to} (-1: not yet). */
    private static int ticksBetween(Map<GodzillaEntity.Phase, Integer> starts, GodzillaEntity.Phase from, GodzillaEntity.Phase to) {
        return starts.containsKey(from) && starts.containsKey(to) ? starts.get(to) - starts.get(from) : -1;
    }

    @GameTest(template = FLOOR, batch = "gmo_emerge", timeoutTicks = 1200)
    public static void godzillaEmergesThenBecomesActive(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnGodzilla(helper);
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.EMERGING, "Godzilla should start by emerging");
        Map<GodzillaEntity.Phase, Integer> starts = phaseStarts(helper, godzilla);
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.isActive(), "Godzilla should become active, was " + godzilla.getPhase());
            int emerging = ticksBetween(starts, GodzillaEntity.Phase.EMERGING, GodzillaEntity.Phase.RISING);
            helper.assertTrue(Math.abs(emerging - 180) <= 2, "he should emerge for 9 s (180 of his ticks) before he roars, took " + emerging);
            remove(godzilla);
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_immune")
    public static void godzillaIgnoresOrdinaryDamage(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        float before = godzilla.getHealth();
        helper.assertFalse(godzilla.hurt(helper.getLevel().damageSources().generic(), 500.0F), "generic damage should be ignored");
        helper.assertFalse(godzilla.hurt(helper.getLevel().damageSources().explosion(null, null), 500.0F), "TNT should be ignored");
        helper.assertFalse(godzilla.hurt(helper.getLevel().damageSources().lava(), 500.0F), "lava should be ignored");
        helper.assertTrue(godzilla.getHealth() == before, "health should be unchanged");
        remove(godzilla);
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_mine")
    public static void navalMineTakesATenthOfHisHealth(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        float expected = godzilla.getMaxHealth() * 0.9F;
        detonateMine(helper, 4, 14);
        helper.assertTrue(Math.abs(godzilla.getHealth() - expected) < 1.0F,
                "one mine should take 10% of his health: expected " + expected + ", was " + godzilla.getHealth());
        helper.assertTrue(godzilla.isStunned(), "a mine blast should stun him");
        remove(godzilla);
        helper.succeed();
    }

    /** With evolvesIntoMinusZero off, he gets up again himself, as before there was a Minus Zero. */
    @GameTest(template = FLOOR, batch = "gmo_regenerate", timeoutTicks = 1600)
    public static void godzillaCollapsesAndRegenerates(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setEvolves(false);
        Map<GodzillaEntity.Phase, Integer> starts = phaseStarts(helper, godzilla);
        boolean[] blown = {false};
        helper.onEachTick(() -> {
            // (the mine goes off once he can be found where he stands: before then its blast would pass him by)
            if (blown[0] || !findable(helper, godzilla)) {
                return;
            }
            blown[0] = true;
            godzilla.setHealth(10.0F);
            detonateMine(helper, 4, 14);
            helper.assertTrue(godzilla.getDefeat() == GodzillaEntity.Defeat.REGENERATE, "evolving off, he should regenerate, was " + godzilla.getDefeat());
            helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "at zero health he should collapse, was " + godzilla.getPhase());
            helper.assertTrue(godzilla.isAlive(), "he should not really die");
        });
        // downedSeconds counts from the end of his 5 s collapse
        int downed = Config.DOWNED_SECONDS.get() * 20;
        helper.succeedWhen(() -> {
            helper.assertTrue(blown[0], "the mine hasn't gone off yet");
            helper.assertTrue(godzilla.isActive() && godzilla.getHealth() >= godzilla.getMaxHealth() - 0.5F,
                    "he should rise again at full health, was " + godzilla.getPhase() + " / " + godzilla.getHealth());
            int collapse = ticksBetween(starts, GodzillaEntity.Phase.COLLAPSING, GodzillaEntity.Phase.DEAD);
            int down = ticksBetween(starts, GodzillaEntity.Phase.DEAD, GodzillaEntity.Phase.EMERGING);
            helper.assertTrue(Math.abs(collapse - 100) <= 2, "his collapse should take 5 s (100 of his ticks), took " + collapse);
            helper.assertTrue(Math.abs(down - downed) <= 2, "he should lie down " + downed / 20 + " s (" + downed + " of his ticks) after his collapse, lay " + down);
            remove(godzilla);
        });
    }

    /**
     * The config screen's "Minus One Downed: Gets Up" (evolvesIntoMinusZero off, regenerates on), set in the config
     * itself: brought down, Minus One lies there and then stands back up as Minus One, at full health, and no Minus
     * Zero rises. (What becomes of him is settled as he collapses, so the config is put back as it was straight away.)
     */
    @GameTest(template = FLOOR, batch = "gmo_downed_gets_up", timeoutTicks = 2400)
    public static void minusOneSetToGetUpStandsBackUpAsMinusOne(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        boolean[] blown = {false};
        GodzillaEntity.Defeat[] outcome = {null};
        boolean[] was = new boolean[2];
        long[] setAt = {-1L};
        helper.onEachTick(() -> {
            if (blown[0] || !findable(helper, godzilla)) {
                return;
            }
            // (Forge saves the config file as a value is set, and reads the file back on a thread of its own when it
            // changes: a reload under way as it's set here, set off by any test setting any of the config, can put the
            // old value back. So it's set, let settle half a second by the clock, and set again if it didn't hold)
            if (setAt[0] < 0L) {
                was[0] = Config.EVOLVES_INTO_MINUS_ZERO.get();
                was[1] = Config.GODZILLA_REGENERATES.get();
                godzilla.setNoAi(true);         // (where he is, for the mine, meanwhile)
            }
            if (setAt[0] < 0L || Config.EVOLVES_INTO_MINUS_ZERO.get() || !Config.GODZILLA_REGENERATES.get()) {
                Config.EVOLVES_INTO_MINUS_ZERO.set(false);
                Config.GODZILLA_REGENERATES.set(true);
                setAt[0] = System.nanoTime();
                return;
            }
            if (System.nanoTime() - setAt[0] < 500_000_000L) {
                return;
            }
            blown[0] = true;
            godzilla.setNoAi(false);
            boolean evolves = was[0];
            boolean regenerates = was[1];
            try {
                godzilla.setHealth(10.0F);
                detonateMine(helper, 4, 14);
                outcome[0] = godzilla.getDefeat();
            } finally {
                Config.EVOLVES_INTO_MINUS_ZERO.set(evolves);
                Config.GODZILLA_REGENERATES.set(regenerates);
            }
            helper.assertTrue(outcome[0] == GodzillaEntity.Defeat.REGENERATE, "set to get up, he should regenerate, was " + outcome[0]);
            helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "at zero health he should collapse, was " + godzilla.getPhase());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(blown[0], "the mine hasn't gone off yet");
            helper.assertTrue(minusZeros(helper, godzilla.position(), 200.0).isEmpty(), "no Minus Zero should rise");
            helper.assertTrue(godzilla.isAlive() && godzilla.getType() == ModEntities.GODZILLA.get(), "he should still be Minus One");
            helper.assertTrue(godzilla.isActive() && godzilla.getHealth() >= godzilla.getMaxHealth() - 0.5F,
                    "he should stand back up at full health, was " + godzilla.getPhase() + " / " + godzilla.getHealth());
            remove(godzilla);
        });
    }

    /** The Minus Zeros (alive) in the world within {@code radius} of {@code at}. */
    private static List<GodzillaMinusZeroEntity> minusZeros(GameTestHelper helper, Vec3 at, double radius) {
        return new ArrayList<>(helper.getLevel().getEntities(ModEntities.GODZILLA_MINUS_ZERO.get(),
                z -> z.isAlive() && z.position().distanceTo(at) < radius));
    }

    /**
     * Brought down once, Minus One gets up as Godzilla Minus Zero: exactly one, where he lay, facing as he faced, at
     * full health (Minus One's maximum), twice his size; Minus One is gone. More blows while he's down change nothing.
     * Minus Zero rises and roars, then fights.
     */
    @GameTest(template = FLOOR, batch = "gmo_evolve", timeoutTicks = 900)
    public static void oneDefeatMakesExactlyOneMinusZero(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setEvolves(true);
        godzilla.setDownedTicks(20);
        godzilla.setYRot(37.0F);
        godzilla.setYBodyRot(37.0F);
        Vec3 at = godzilla.position();
        float max = godzilla.getMaxHealth();
        godzilla.setHealth(10.0F);
        detonateMine(helper, 4, 14);
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING && godzilla.getDefeat() == GodzillaEntity.Defeat.EVOLVE,
                "brought down, he should collapse to evolve, was " + godzilla.getPhase() + " / " + godzilla.getDefeat());
        // more blows while he's down, as a crowd of players or a chain of mines would land them
        detonateMine(helper, 4, 14);
        godzilla.die(helper.getLevel().damageSources().generic());
        godzilla.hurt(helper.getLevel().damageSources().generic(), 10000.0F);
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING && godzilla.isAlive(), "more blows shouldn't change anything");
        GodzillaMinusZeroEntity[] zero = {null};
        helper.onEachTick(() -> {
            List<GodzillaMinusZeroEntity> zeros = minusZeros(helper, at, 64.0);
            if (zeros.size() > 1) {
                helper.fail(zeros.size() + " Minus Zeros");
            }
            if (zero[0] == null && !zeros.isEmpty()) {
                zero[0] = zeros.get(0);
                helper.assertTrue(godzilla.isRemoved(), "Minus One should be gone the moment Minus Zero is there");
                helper.assertTrue(zero[0].position().distanceTo(at) < 0.01, "Minus Zero should be where Minus One lay, was "
                        + zero[0].position() + " not " + at);
                helper.assertTrue(Math.abs(Mth.wrapDegrees(zero[0].getYRot() - 37.0F)) < 0.5F, "facing as Minus One faced, was " + zero[0].getYRot());
                helper.assertTrue(zero[0].getMaxHealth() == max && zero[0].getHealth() == max,
                        "at full health, Minus One's maximum " + max + ", was " + zero[0].getHealth() + " / " + zero[0].getMaxHealth());
                helper.assertTrue(zero[0].getPhase() == GodzillaEntity.Phase.EMERGING, "getting up, was " + zero[0].getPhase());
                double k = GodzillaMinusZeroEntity.SCALE;
                helper.assertTrue(Math.abs(zero[0].getBbHeight() - k * godzilla.getBbHeight()) < 1.0E-3
                        && Math.abs(zero[0].getBbWidth() - k * godzilla.getBbWidth()) < 1.0E-3, "one and a half times his size (hitbox)");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(zero[0] != null && zero[0].isActive(), "Minus Zero should be up and about");
            helper.assertTrue(minusZeros(helper, at, 64.0).size() == 1, "exactly one Minus Zero");
            remove(zero[0]);
        });
    }

    /**
     * Saved while he lies there to evolve (the world saved, or his chunk unloaded and loaded again), he's read back
     * still going to evolve: one Minus Zero comes of it, no more, none fewer.
     */
    @GameTest(template = FLOOR, batch = "gmo_evolve_reload", timeoutTicks = 900)
    public static void aPendingEvolutionSurvivesSavingAndLoading(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        Vec3 at = godzilla.position();
        godzilla.setEvolves(true);
        godzilla.setHealth(10.0F);
        detonateMine(helper, 4, 14);
        helper.assertTrue(godzilla.getDefeat() == GodzillaEntity.Defeat.EVOLVE, "he should be going to evolve");
        GodzillaEntity[] loaded = {null};
        helper.onEachTick(() -> {
            if (loaded[0] == null && godzilla.getPhase() == GodzillaEntity.Phase.DEAD) {
                // as a chunk does: saved, gone from the world, then read back and in it again
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                godzilla.saveWithoutId(tag);
                godzilla.discard();
                GodzillaEntity copy = ModEntities.GODZILLA.get().create(helper.getLevel());
                copy.load(tag);
                copy.setDownedTicks(20); // (the test's own short rest; the evolution is what was saved)
                helper.getLevel().addFreshEntity(copy);
                loaded[0] = copy;
                helper.assertTrue(copy.getDefeat() == GodzillaEntity.Defeat.EVOLVE && copy.getPhase() == GodzillaEntity.Phase.DEAD,
                        "read back, he should still be lying there to evolve, was " + copy.getPhase() + " / " + copy.getDefeat());
            }
            if (minusZeros(helper, at, 64.0).size() > 1) {
                helper.fail("more than one Minus Zero");
            }
        });
        helper.succeedWhen(() -> {
            List<GodzillaMinusZeroEntity> zeros = minusZeros(helper, at, 64.0);
            helper.assertTrue(loaded[0] != null && loaded[0].isRemoved() && zeros.size() == 1,
                    "one Minus Zero, from the Minus One read back, was " + zeros.size());
            remove(zeros.get(0));
        });
    }

    /**
     * Minus Zero brought down collapses and falls for good: no Godzilla rises after him, and he doesn't get up again.
     * (And he's one and a half times Minus One wherever it counts: his mouth, where the beam starts, his claws, his face, his reach.)
     */
    @GameTest(template = FLOOR, batch = "gmo_minus_zero_falls", timeoutTicks = 400)
    public static void minusZeroBroughtDownFallsForGood(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        GodzillaMinusZeroEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, 1, 4);
        GodzillaEntity one = helper.spawn(ModEntities.GODZILLA.get(), 4, 1, 4);
        zero.skipIntro();
        one.skipIntro();
        for (GodzillaEntity g : new GodzillaEntity[] {zero, one}) {
            g.setYRot(0.0F);
            g.setYBodyRot(0.0F);
        }
        Vec3 at = zero.position();
        for (Vec3 point : new Vec3[] {new Vec3(-0.17, 35.80, 17.83), new Vec3(0.0, 35.6, 16.5), new Vec3(2.2, 10.0, 16.5)}) {
            Vec3 a = one.locator(point.x, point.y, point.z).subtract(at);
            Vec3 b = zero.locator(point.x, point.y, point.z).subtract(at);
            helper.assertTrue(b.distanceTo(a.scale(GodzillaMinusZeroEntity.SCALE)) < 1.0E-6,
                    "a point on him should be one and a half times as far out on Minus Zero: " + a + " / " + b);
        }
        helper.assertTrue(zero.facePosition().subtract(at).distanceTo(one.facePosition().subtract(at).scale(GodzillaMinusZeroEntity.SCALE)) < 1.0E-6,
                "his face, one and a half times as high and far");
        helper.assertTrue(zero.clawPosition(1.0).subtract(at).distanceTo(one.clawPosition(1.0).subtract(at).scale(GodzillaMinusZeroEntity.SCALE)) < 1.0E-6, "his claws");
        helper.assertTrue(zero.getMaxHealth() == one.getMaxHealth() && zero.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                == one.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), "his numbers are Minus One's");
        // his breath: Minus One's as it was (one blast); Minus Zero's first beam lasts until his plates are lit again, then
        // he fires a second laser (wider, hitting twice as often) and a second blast goes up: both twice as big
        helper.assertTrue(!one.surges() && one.blastScale() == 1.0 && one.blastsAt(GodzillaEntity.CHARGE_BLAST_TICK)
                && !one.blastsAt(GodzillaEntity.SECOND_BLAST_TICK) && one.beamEndTick() == GodzillaEntity.BEAM_END_TICK
                && one.chargeLength() == GodzillaEntity.CHARGE_LENGTH && one.beamRadius(GodzillaEntity.SURGE_TICK) == 4.0,
                "Minus One's breath should be as it was");
        helper.assertTrue(zero.surges() && zero.blastScale() == 2.0 && zero.blastsAt(GodzillaEntity.CHARGE_BLAST_TICK)
                && zero.blastsAt(GodzillaEntity.SECOND_BLAST_TICK) && !zero.blastsAt(GodzillaEntity.SURGE_TICK)
                && GodzillaEntity.SURGE_TICK == GodzillaEntity.CHARGE_BLAST_TICK + 80
                && zero.beamEndTick() > GodzillaEntity.SECOND_BLAST_TICK && zero.chargeLength() == zero.beamEndTick() + GodzillaMinusZeroEntity.ROAR_LENGTHS[0],
                "Minus Zero's breath: a blast, his plates dimmed and lit again (4 s), his second laser and a second blast, twice as big");
        helper.assertTrue(zero.beamRadius(GodzillaEntity.SURGE_TICK) > zero.beamRadius(GodzillaEntity.SURGE_TICK - 1)
                && Math.abs(zero.beamRadius(GodzillaEntity.SURGE_TICK - 1) - 4.0 * GodzillaMinusZeroEntity.SCALE) < 1.0E-9,
                "his second laser should hit wider than his first (his first as wide as Minus One's, one and a half times over)");
        one.discard();
        zero.setHealth(10.0F);
        boolean[] mined = {false};
        helper.onEachTick(() -> {
            if (!mined[0]) {
                // (once the level finds him where he stands: his chunk only just loaded, a blast can miss him)
                if (helper.getLevel().getEntitiesOfClass(GodzillaMinusZeroEntity.class, zero.getBoundingBox()).contains(zero)) {
                    mined[0] = true;
                    detonateMine(helper, 4, 14);
                    helper.assertTrue(zero.getPhase() == GodzillaEntity.Phase.COLLAPSING && zero.getDefeat() == GodzillaEntity.Defeat.FALL,
                            "brought down, Minus Zero should collapse to fall for good, was " + zero.getPhase() + " / " + zero.getDefeat());
                }
                return;
            }
            int godzillas = helper.getLevel().getEntities(ModEntities.GODZILLA.get(), g -> g.isAlive() && g.position().distanceTo(at) < 64.0).size();
            if (godzillas > 0 || minusZeros(helper, at, 64.0).stream().anyMatch(z -> z != zero)) {
                helper.fail("a Godzilla rose after Minus Zero");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(zero.isRemoved() || zero.isDeadOrDying(), "he should die, was " + zero.getPhase() + " / " + zero.getHealth());
            helper.assertTrue(zero.getPhase() != GodzillaEntity.Phase.EMERGING && zero.getPhase() != GodzillaEntity.Phase.ACTIVE, "and never get up");
        });
    }

    /** Godzilla Minus Zero's spawn egg brings one Minus Zero, rising out of the ground as Godzilla does from his. */
    @GameTest(template = FLOOR, batch = "gmo_minus_zero_egg", timeoutTicks = 20)
    public static void minusZerosSpawnEggBringsOneMinusZero(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer();
        ItemStack egg = new ItemStack(ModItems.GODZILLA_MINUS_ZERO_SPAWN_EGG.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        BlockPos ground = helper.absolutePos(new BlockPos(4, floorY(helper), 4));
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        egg.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), Direction.UP, ground, false)));
        List<GodzillaMinusZeroEntity> zeros = minusZeros(helper, Vec3.atCenterOf(ground), 8.0);
        helper.assertTrue(zeros.size() == 1, "one Minus Zero, was " + zeros.size());
        helper.assertTrue(zeros.get(0).getPhase() == GodzillaEntity.Phase.EMERGING, "rising out of the ground, was " + zeros.get(0).getPhase());
        helper.assertTrue(level.getEntities(ModEntities.GODZILLA.get(), g -> g.position().distanceTo(Vec3.atCenterOf(ground)) < 8.0).isEmpty(),
                "and no Minus One");
        remove(zeros.get(0));
        helper.succeed();
    }

    /**
     * His resting time is whatever downedSeconds says (here 3 s, not the 15 of the default), counted from the end of
     * his 5 s collapse, which is left as it is.
     */
    @GameTest(template = FLOOR, batch = "gmo_regenerate_config", timeoutTicks = 1200)
    public static void hisRestingTimeComesFromTheConfig(GameTestHelper helper) {
        int was = Config.DOWNED_SECONDS.get();
        Config.DOWNED_SECONDS.set(3);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setHealth(10.0F);
        godzilla.setEvolves(false);
        detonateMine(helper, 4, 14);
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "at zero health he should collapse, was " + godzilla.getPhase());
        Map<GodzillaEntity.Phase, Integer> starts = phaseStarts(helper, godzilla);
        helper.onEachTick(() -> {
            if (starts.containsKey(GodzillaEntity.Phase.EMERGING)) {
                Config.DOWNED_SECONDS.set(was); // (he's up: the other tests get the file's own value back)
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.isActive(), "he should get back up, was " + godzilla.getPhase());
            Config.DOWNED_SECONDS.set(was);
            int collapse = ticksBetween(starts, GodzillaEntity.Phase.COLLAPSING, GodzillaEntity.Phase.DEAD);
            int down = ticksBetween(starts, GodzillaEntity.Phase.DEAD, GodzillaEntity.Phase.EMERGING);
            helper.assertTrue(Math.abs(collapse - 100) <= 2, "his collapse should still take its 5 s (100 of his ticks), took " + collapse);
            helper.assertTrue(Math.abs(down - 60) <= 2, "with downedSeconds = 3 he should lie down 60 of his ticks after his collapse, lay " + down);
            remove(godzilla);
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_kamikaze", timeoutTicks = 60)
    public static void shindenFlownIntoGodzillaDetonates(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        ShindenEntity shinden = helper.spawn(ModEntities.SHINDEN.get(), 4, 3, 16);
        float before = godzilla.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(shinden.isRemoved(), "a Shinden this close to Godzilla should blow up");
            helper.assertTrue(godzilla.getHealth() < before, "the blast should hurt Godzilla");
            remove(godzilla);
        });
    }

    /** A piloted Shinden, its box centred on {@code at}, for flying into Godzilla. */
    private static ShindenEntity planeAt(GameTestHelper helper, Vec3 at, Player pilot) {
        ShindenEntity plane = helper.spawn(ModEntities.SHINDEN.get(), 4, 3, 4);
        plane.moveTo(at.x, at.y - plane.getBbHeight() / 2.0, at.z, 0.0F, 0.0F);
        pilot.startRiding(plane, true);
        return plane;
    }

    /** Burnt from his breath, a Shinden flown into his face at full speed takes all his health: he collapses. */
    @GameTest(template = FLOOR, batch = "gmo_face_crash", timeoutTicks = 20)
    public static void aShindenInHisBurntFaceBringsHimDown(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBurnTicks(GodzillaEntity.BURN_TICKS);
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, godzilla.facePosition().add(forward.scale(3.0)), pilot);
        helper.assertTrue(godzilla.shindenStrike(plane, forward.scale(-1.6)), "flying into his face should hit it");
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "burnt, he should collapse, was " + godzilla.getPhase());
        helper.assertTrue(plane.isRemoved(), "the plane should crash");
        pilot.stopRiding();
        remove(godzilla);
        helper.succeed();
    }

    /** ...but not when his mouth isn't burnt: then it's an ordinary crash (a naval mine's worth). */
    @GameTest(template = FLOOR, batch = "gmo_face_crash_unburnt", timeoutTicks = 20)
    public static void aShindenInHisUnburntFaceIsAnOrdinaryCrash(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        helper.assertTrue(godzilla.getBurnTicks() == 0, "he shouldn't start out burnt");
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, godzilla.facePosition().add(forward.scale(3.0)), pilot);
        helper.assertTrue(godzilla.shindenStrike(plane, forward.scale(-1.6)), "flying into his face should hit it");
        helper.assertTrue(godzilla.isActive() && godzilla.getHealth() > godzilla.getMaxHealth() * 0.5F,
                "unburnt, he should only lose a mine's worth, was " + godzilla.getPhase() + " / " + godzilla.getHealth());
        pilot.stopRiding();
        remove(godzilla);
        helper.succeed();
    }

    /**
     * Near him, a mob gets Radiation (not Wither); one in the whole hazmat suit gets nothing, and radiation can't hurt
     * it (his charge's heat included).
     */
    @GameTest(template = FLOOR, batch = "gmo_radiation", timeoutTicks = 100)
    public static void hisRadiationGivesRadiationAndTheHazmatSuitKeepsItOff(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        Zombie bare = helper.spawn(EntityType.ZOMBIE, 2, 3, 2);
        Zombie suited = helper.spawn(EntityType.ZOMBIE, 6, 3, 2);
        for (Zombie zombie : new Zombie[] {bare, suited}) {
            zombie.setNoAi(true);
            zombie.setSilent(true);
        }
        suited.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.HAZMAT_HOOD.get()));
        suited.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.HAZMAT_SUIT.get()));
        suited.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.HAZMAT_TROUSERS.get()));
        suited.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.HAZMAT_BOOTS.get()));
        helper.assertTrue(Radiation.shielded(suited) && !Radiation.shielded(bare), "only the suited one should be shielded");
        float before = suited.getHealth();
        suited.hurt(ModDamageTypes.source(helper.getLevel(), ModDamageTypes.RADIATION, godzilla), 5.0F);
        helper.assertTrue(suited.getHealth() == before, "radiation shouldn't hurt someone in the suit");
        helper.succeedWhen(() -> {
            helper.assertTrue(bare.hasEffect(ModEffects.RADIATION.get()), "near him, Radiation");
            helper.assertFalse(bare.hasEffect(MobEffects.WITHER), "Radiation, not Wither");
            helper.assertFalse(suited.hasEffect(ModEffects.RADIATION.get()), "the hazmat suit should keep Radiation off");
            remove(godzilla, bare, suited);
        });
    }

    /** Taking his deep breath in before the beam, a Shinden flown into his face brings him down in one hit. */
    @GameTest(template = FLOOR, batch = "gmo_inhale_crash", timeoutTicks = 20)
    public static void aShindenInHisFaceWhileHeBreathesInBringsHimDown(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.startInhaling();
        helper.assertTrue(godzilla.isInhaling() && godzilla.getBurnTicks() == 0, "he should be breathing in, unburnt");
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, godzilla.facePosition().add(forward.scale(3.0)), pilot);
        helper.assertTrue(godzilla.shindenStrike(plane, forward.scale(-1.6)), "flying into his face should hit it");
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "breathing in, he should collapse, was " + godzilla.getPhase());
        helper.assertFalse(godzilla.isCharging(), "his charge should be over");
        pilot.stopRiding();
        remove(godzilla);
        helper.succeed();
    }

    /** ...and so does one blown up by his radiation anywhere near him then (not only in his face)... */
    @GameTest(template = FLOOR, batch = "gmo_inhale_kamikaze", timeoutTicks = 120)
    public static void aShindenBlownUpOnHimWhileHeBreathesInBringsHimDown(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.startInhaling();
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, godzilla.position().add(side.scale(godzilla.getBbWidth() / 2.0 + 6.0)).add(0.0, 20.0, 0.0), pilot);
        helper.succeedWhen(() -> {
            helper.assertTrue(plane.isRemoved(), "the Shinden should blow up so close to him");
            helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "breathing in, he should collapse, was "
                    + godzilla.getPhase() + " / " + godzilla.getHealth());
            pilot.stopRiding();
            remove(godzilla);
        });
    }

    /** ...and so does a Torrid burst into him; outside the in-breath the Torrid does nothing to him. */
    @GameTest(template = FLOOR, batch = "gmo_inhale_torrid", timeoutTicks = 20)
    public static void aTorridBurstWhileHeBreathesInBringsHimDown(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Player pilot = helper.makeMockPlayer();
        Vec3 face = godzilla.facePosition();
        ShindenEntity plane = planeAt(helper, face.add(forward.scale(24.0)), pilot);
        plane.moveTo(plane.getX(), plane.getY(), plane.getZ(), godzilla.yBodyRot + 180.0F, 0.0F);
        plane.setXRot(0.0F);
        // (the test's pocket is deep in the rock: a clear line of fire from the plane to his face, as in the open air)
        Vec3 muzzle = plane.position().add(0.0, 1.5, 0.0);
        for (double t = 0.0; t <= 1.0; t += 0.02) {
            BlockPos at = BlockPos.containing(muzzle.add(face.subtract(muzzle).scale(t)));
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        plane.fireGuns(pilot);
        helper.assertTrue(godzilla.isActive() && godzilla.getHealth() == godzilla.getMaxHealth(),
                "not breathing in, the Torrid shouldn't hurt him, was " + godzilla.getPhase() + " / " + godzilla.getHealth());
        godzilla.startInhaling();
        plane.fireGuns(pilot);
        helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "breathing in, one burst should bring him down, was "
                + godzilla.getPhase() + " / " + godzilla.getHealth());
        pilot.stopRiding();
        remove(godzilla, plane);
        helper.succeed();
    }

    /** Burnt or not, a Shinden into his chest, or one only drifting into his face, doesn't count as a face crash. */
    @GameTest(template = FLOOR, batch = "gmo_face_crash_miss", timeoutTicks = 20)
    public static void onlyAFullSpeedHitOnHisFaceCounts(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBurnTicks(GodzillaEntity.BURN_TICKS);
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity chest = planeAt(helper, godzilla.position().add(forward.scale(7.0)).add(0.0, 20.0, 0.0), pilot);
        helper.assertFalse(godzilla.shindenStrike(chest, forward.scale(-1.6)), "his chest is not his face");
        pilot.stopRiding();
        ShindenEntity slow = planeAt(helper, godzilla.facePosition().add(forward.scale(3.0)), pilot);
        helper.assertFalse(godzilla.shindenStrike(slow, forward.scale(-0.3)), "drifting into him is no crash");
        helper.assertFalse(godzilla.shindenStrike(slow, forward.scale(1.6)), "flying away from his face is no crash");
        helper.assertTrue(godzilla.isActive() && godzilla.getHealth() == godzilla.getMaxHealth(), "he should be unhurt");
        pilot.stopRiding();
        remove(godzilla, chest, slow);
        helper.succeed();
    }

    /**
     * Naval mines turn up in end city, nether fortress and ancient city chests, on top of their usual loot (added by a
     * global loot modifier, nothing replaced): 1 to 3 of them, three the rarest (weights 6:3:1).
     */
    @GameTest(template = FLOOR, batch = "gmo_loot", timeoutTicks = 20)
    public static void navalMinesTurnUpInEndCityFortressAndAncientCityChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(new Vec3(4, 4, 4)))
                .create(LootContextParamSets.CHEST);
        int[] sizes = new int[4];
        ItemStack found = ItemStack.EMPTY;
        for (ResourceLocation id : new ResourceLocation[]{BuiltInLootTables.END_CITY_TREASURE, BuiltInLootTables.NETHER_BRIDGE,
                BuiltInLootTables.ANCIENT_CITY}) {
            LootTable table = level.getServer().getLootData().getLootTable(id);
            int chests = 1000;
            int withMines = 0;
            int others = 0;
            for (int i = 0; i < chests; i++) {
                int mines = 0;
                for (ItemStack stack : table.getRandomItems(params)) {
                    if (stack.is(ModItems.NAVAL_MINE_SPAWN_EGG.get())) {
                        mines += stack.getCount();
                        found = stack;
                    } else {
                        others++;
                    }
                }
                if (mines > 0) {
                    withMines++;
                    helper.assertTrue(mines <= 3, id + ": " + mines + " mines in one chest");
                    sizes[mines]++;
                }
            }
            helper.assertTrue(withMines > chests / 20 && withMines < chests / 2, id + ": mines in " + withMines + " of " + chests + " chests");
            helper.assertTrue(others > chests, id + " should still hold its usual loot");
        }
        helper.assertTrue(sizes[1] > sizes[2] && sizes[2] > sizes[3] && sizes[3] > 0,
                "1 mine most often, 3 the rarest: " + sizes[1] + " / " + sizes[2] + " / " + sizes[3]);
        ItemStack mine = new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get());
        helper.assertTrue(level.getRecipeManager().getRecipes().stream().anyMatch(r -> ItemStack.isSameItem(r.getResultItem(level.registryAccess()), mine)),
                "the naval mine's recipe should still be there");
        // what a chest gives is the mod's own naval mine, the one its recipe makes: used on the ground, it puts a mine there
        Player player = helper.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, found.copyWithCount(1));
        BlockPos ground = helper.absolutePos(new BlockPos(4, floorY(helper), 4));
        // (its own bit of floor, clear above: the tests run on ground near each other, and a crash or a blast next door
        // can have holed this one)
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        for (int up = 1; up <= 3; up++) {
            level.setBlockAndUpdate(ground.above(up), Blocks.AIR.defaultBlockState());
        }
        found.copyWithCount(1).useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), Direction.UP, ground, false)));
        List<NavalMineEntity> placed = level.getEntitiesOfClass(NavalMineEntity.class, new AABB(ground).inflate(2.0));
        helper.assertTrue(placed.size() == 1, "a naval mine from a chest should put a naval mine down, put " + placed.size());
        remove(placed.toArray(new Entity[0]));
        helper.succeed();
    }

    /**
     * A freshly spawned Odo Island Monster's spawn cry is all that's heard: his growl waits its full interval (vanilla
     * starts it at zero, which made it come within a couple of seconds), and he doesn't roar over the cry.
     */
    @GameTest(template = FLOOR, batch = "gmo_odo_spawn", timeoutTicks = 20)
    public static void theOdoMonstersSpawnCryIsHeardAlone(GameTestHelper helper) {
        OdoIslandMonsterEntity odo = spawnOdo(helper, floorY(helper), 6);
        odo.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(odo.blockPosition()), MobSpawnType.SPAWN_EGG, null, null);
        helper.assertTrue(odo.getAmbientSoundTime() <= -odo.getAmbientSoundInterval() + 1, "his growl should wait, timer " + odo.getAmbientSoundTime());
        helper.assertTrue(odo.getSpawnCryTicks() > 60, "he shouldn't roar over his spawn cry");
        remove(odo);
        helper.succeed();
    }

    /**
     * Playing as Godzilla, his third key (J) is his bite, and plays his bite (not the claw swing he came with); playing
     * as the Odo Island Monster, running is made 12 blocks a second on level ground (a player walks 4.317 at 0.1; the
     * real distance a second is measured in the game itself, client.harness.ShapeScenes).
     */
    @GameTest(template = FLOOR, batch = "gmo_playable", timeoutTicks = 20)
    public static void thePlayableShapesMovesAreWiredUp(GameTestHelper helper) {
        PlayerGodzilla.Move bite = PlayerGodzilla.Move.values()[2];
        helper.assertTrue(bite == PlayerGodzilla.Move.BITE && "bite".equals(bite.animation),
                "J (the third key) should bite with his bite animation, was " + bite + " / " + bite.animation);
        helper.assertTrue(PlayerGodzilla.Move.ATOMIC_BREATH.length == GodzillaEntity.BEAM_END_TICK + GodzillaEntity.ROAR_TICKS,
                "his breath (and his being rooted) should last until the roar after the beam is over");
        PlayerGodzilla.Move strike = PlayerGodzilla.Move.values()[5];
        helper.assertTrue(strike == PlayerGodzilla.Move.TAIL_STRIKE && "tail_strike".equals(strike.animation)
                        && strike.length == 64, "X (the sixth key) should be Minus Zero's tail strike, was " + strike + " / " + strike.animation);
        helper.assertTrue(Math.abs(PlayerOdo.runSpeedAttribute() * 43.17 - 12.0) < 1.0E-6, "the Odo should run at 12 blocks a second");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_kill")
    public static void killCommandStillWorks(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.kill();
        helper.assertFalse(godzilla.isAlive(), "/kill should kill him for good");
        helper.succeed();
    }

    /** A pig sealed in a one-block cell at (4, floor + 1, z), its chunk kept loaded until {@code release} runs. */
    private static Pig cellPig(GameTestHelper helper, int z, List<Runnable> release) {
        int floor = floorY(helper);
        BlockPos cell = new BlockPos(4, floor + 1, z);
        for (BlockPos wall : new BlockPos[]{cell.below(), cell.above(), cell.north(), cell.south(), cell.east(), cell.west()}) {
            helper.setBlock(wall, Blocks.STONE.defaultBlockState());
        }
        helper.setBlock(cell, Blocks.AIR.defaultBlockState());
        BlockPos abs = helper.absolutePos(cell);
        helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, true);
        release.add(() -> helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, false));
        return helper.spawn(EntityType.PIG, cell);
    }

    /**
     * Game tests run in a pocket dug out at y -60 of a normal world, so the beam hits rock right at his mouth.
     * The pig waits in a sealed cell 40 blocks ahead: out of his sight and beyond his footsteps and the heat around him
     * while he charges, but well inside the blast (closer than minTargetDistance, so that's lifted for this test).
     */
    @GameTest(template = FLOOR, batch = "gmo_atomic_breath", timeoutTicks = 560)
    public static void atomicBreathKillsHisTargetThenRecharges(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setFirstBreathDelay(0);
        godzilla.setBreathMinDistance(0.0);
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 44, release);
        godzilla.setTarget(pig);
        helper.runAtTickTime(120, () -> helper.assertTrue(godzilla.isCharging(), "with a target he should be charging his atomic breath"));
        // The charge starts ~2 s after he spots his target; with the 4 s in-breath the blast is ~17.6 s later.
        helper.runAtTickTime(320, () -> {
            helper.assertTrue(godzilla.getBreathCooldown() == 0, "the 4 s in-breath comes before the blast, but he already fired");
            helper.assertTrue(pig.isAlive(), "nothing but the blast should have killed the pig");
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(pig.isAlive(), "the atomic breath should kill his target");
            helper.assertTrue(godzilla.getBreathCooldown() > 170 * 20, "after firing he needs ~3 minutes to recharge, cooldown "
                    + godzilla.getBreathCooldown());
            helper.assertTrue(godzilla.getBurnTicks() > 0, "once the beam is over his mouth should be burnt");
            remove(godzilla);
            release.forEach(Runnable::run);
        });
    }

    /** A target closer than minTargetDistance (75 blocks) gets walked up to and bitten or clawed, not breathed on. */
    @GameTest(template = FLOOR, batch = "gmo_breath_near", timeoutTicks = 200)
    public static void heUsesMeleeOnTargetsCloserThan75Blocks(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setFirstBreathDelay(0);
        helper.assertTrue(Config.BREATH_MIN_TARGET_DISTANCE.get() == 75, "the default minTargetDistance should be 75");
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 44, release);
        pig.setInvulnerable(true);
        godzilla.setTarget(pig);
        helper.runAtTickTime(160, () -> {
            helper.assertFalse(godzilla.isCharging(), "a target 40 blocks away is too close for his atomic breath");
            helper.assertTrue(godzilla.getTarget() == pig, "he should still be after it");
            remove(godzilla, pig);
            release.forEach(Runnable::run);
            helper.succeed();
        });
    }

    /** A target 75 blocks away or more is fair game for the atomic breath. */
    @GameTest(template = FLOOR, batch = "gmo_breath_far", timeoutTicks = 200)
    public static void heBreathesAtTargets75BlocksAwayOrMore(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setFirstBreathDelay(0);
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 120, release); // (~115 blocks: he closes in a little before he decides)
        pig.setInvulnerable(true);
        godzilla.setTarget(pig);
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(godzilla.isCharging(), "a target this far off should get his atomic breath, distance "
                    + (int) godzilla.distanceTo(pig));
            remove(godzilla, pig);
            release.forEach(Runnable::run);
            helper.succeed();
        });
    }

    /**
     * After the beam he roars once, the whole roar, and then he's done: not charging, not roaring (a roar of his own
     * that fell due during the charge isn't tacked on), free to move again.
     */
    @GameTest(template = FLOOR, batch = "gmo_breath_recovery", timeoutTicks = 700)
    public static void afterHisBreathHeRoarsOnceThenMovesOn(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setFirstBreathDelay(0);
        godzilla.setBreathMinDistance(0.0);
        godzilla.setRoarTimer(60); // falls due while he charges
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 44, release);
        godzilla.setTarget(pig);
        long[] roarAt = {-1};
        long[] endAt = {-1};
        helper.succeedWhen(() -> {
            long now = helper.getTick();
            if (roarAt[0] < 0 && godzilla.getChargeState() == GodzillaEntity.CHARGE_COOLING) {
                helper.assertTrue(godzilla.isRoaring(), "he should roar as the beam ends");
                roarAt[0] = now;
            }
            if (roarAt[0] >= 0 && endAt[0] < 0 && !godzilla.isCharging()) {
                endAt[0] = now;
                helper.assertTrue(now - roarAt[0] >= GodzillaEntity.ROAR_TICKS - 2, "the roar was cut short: "
                        + (now - roarAt[0]) + " ticks");
            }
            helper.assertTrue(endAt[0] >= 0 && now >= endAt[0] + 60, "waiting for the charge to end, then 3 s more");
            helper.assertFalse(godzilla.isCharging(), "the charge should be over");
            helper.assertFalse(godzilla.isRoaring(), "he shouldn't roar again right after his post-breath roar");
            helper.assertTrue(godzilla.getChargeState() == GodzillaEntity.CHARGE_NONE, "his charge state should be reset");
            remove(godzilla, pig);
            release.forEach(Runnable::run);
        });
    }

    /** Within 200 blocks a roar is the roar itself; from 200 on it's a distant roar, the two taking turns. */
    @GameTest(template = FLOOR, batch = "gmo_far_roar", timeoutTicks = 20)
    public static void listenersFarAwayHearTheDistantRoars(GameTestHelper helper) {
        double far = GodzillaEntity.FAR_ROAR_DISTANCE;
        helper.assertTrue(far == 200.0, "the distant roars should start at 200 blocks");
        helper.assertFalse(GodzillaEntity.isFarListener(199.9 * 199.9, far), "199.9 blocks away should hear the roar itself");
        helper.assertTrue(GodzillaEntity.isFarListener(200.0 * 200.0, far), "200 blocks away should hear a distant roar");
        helper.assertTrue(GodzillaEntity.isFarListener(2500.0 * 2500.0, far), "2500 blocks away should hear a distant roar");
        Vec3 at = helper.absoluteVec(new Vec3(4, 4, 4));
        var first = GodzillaEntity.nextFarRoar();
        GodzillaEntity.broadcastRoar(helper.getLevel(), at.x, at.y, at.z, ModSounds.GODZILLA_ROAR.get(), 0L);
        var second = GodzillaEntity.nextFarRoar();
        GodzillaEntity.broadcastRoar(helper.getLevel(), at.x, at.y, at.z, ModSounds.GODZILLA_ROAR.get(), 0L);
        helper.assertTrue(first != second, "the two distant roars should take turns");
        helper.assertTrue(GodzillaEntity.nextFarRoar() == first, "...back to the first one");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_plane_first", timeoutTicks = 60)
    public static void aPilotedPlaneBecomesHisTarget(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int floor = floorY(helper);
        Runnable pigRoom = room(helper, floor, 3, 19, 5, 21, 2);
        Runnable hangar = room(helper, floor, 1, 41, 7, 47, 4);
        Pig pig = helper.spawn(EntityType.PIG, 4, floor + 1, 20);
        godzilla.setTarget(pig);
        ShindenEntity plane = helper.spawn(ModEntities.SHINDEN.get(), 4, floor + 1, 44);
        Pig pilot = helper.spawn(EntityType.PIG, 4, floor + 1, 44);
        pilot.startRiding(plane, true);
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.getTarget() == plane, "a plane with someone in it should come first, target was " + godzilla.getTarget());
            remove(godzilla, pig, pilot, plane);
            pigRoom.run();
            hangar.run();
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_swim", timeoutTicks = 420)
    public static void godzillaSwimsAtTheSurfaceOfDeepWater(GameTestHelper helper) {
        // A 20 deep pool with unbreakable walls and bottom.
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        double surface = helper.absoluteVec(new Vec3(0, floor + depth + 1, 0)).y - 0.1;
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.isSwimmingAtSurface(), "in water this deep he should swim");
            double expected = surface - GodzillaEntity.SWIM_SINK;
            helper.assertTrue(Math.abs(godzilla.getY() - expected) < 1.0,
                    "he should float with his back just under the surface: y " + godzilla.getY() + ", expected ~" + expected);
            helper.assertTrue(godzilla.getSwimPeeks() >= 1, "every 10 seconds his head should come up out of the water");
            remove(godzilla);
            fillPool(helper, floor, depth, true);
        });
    }

    /**
     * Floating at the surface, his 40 block tall hitbox reaches far above the test's pocket into whatever rock the
     * (random) test world has there, which would stop him rising: the pool gets a clear, walled shaft above it.
     */
    private static final int POOL_HEADROOM = 44;

    private static void fillPool(GameTestHelper helper, int floor, int depth, boolean drain) {
        fillChannel(helper, floor, depth, 11, drain);
    }

    /** The pool, {@code end} blocks long (z -3 to end, walls included). */
    private static void fillChannel(GameTestHelper helper, int floor, int depth, int end, boolean drain) {
        for (int y = floor + depth + POOL_HEADROOM; y >= floor; y--) {
            for (int x = -3; x <= 11; x++) {
                for (int z = -3; z <= end; z++) {
                    boolean wall = x == -3 || x == 11 || z == -3 || z == end || y == floor;
                    BlockState state;
                    if (drain) {
                        state = y == floor && x >= 0 && x <= 8 && z >= 0 && z <= 8 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    } else if (y > floor + depth) {
                        state = wall ? Blocks.BARRIER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    } else {
                        state = wall ? Blocks.BARRIER.defaultBlockState() : Blocks.WATER.defaultBlockState();
                    }
                    helper.setBlock(new BlockPos(x, y, z), state);
                }
            }
        }
    }

    @GameTest(template = FLOOR, batch = "gmo_footprint")
    public static void footstepsLeaveAFootprint(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int floor = floorY(helper);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        helper.setBlock(new BlockPos(4, floor + 1, 6), Blocks.POPPY.defaultBlockState());
        Vec3 foot = helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5));
        // below walkBreaksFromY (60; the test is at -60) his foot comes down and nothing gives
        godzilla.setWalkFloorY(null);
        helper.assertTrue(godzilla.walkFloorY() == 60, "by default he should destroy nothing below Y 60 as he walks, was " + godzilla.walkFloorY());
        Destruction.footprint(helper.getLevel(), godzilla, foot, 0.0F, 2.6, 4.6);
        helper.assertBlockPresent(Blocks.POPPY, new BlockPos(4, floor + 1, 6));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, floor, 4));
        // at it or above, the footprint
        godzilla.setWalkFloorY(floor - 10 + helper.absolutePos(BlockPos.ZERO).getY());
        Destruction.footprint(helper.getLevel(), godzilla, foot, 0.0F, 2.6, 4.6);
        remove(godzilla);
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, floor + 1, 6));
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, floor, 4));
        helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(4, floor, 7));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(0, floor, 4));
        helper.succeed();
    }

    /** The crater his stomp leaves: his footprint half as wide, as long and as deep again (stompCraterScale), at any height. */
    @GameTest(template = FLOOR, batch = "gmo_stomp_crater", timeoutTicks = 60)
    public static void hisStompsCraterIsHalfAsBigAgainAsHisFootprint(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setNoAi(true);
        godzilla.setNoGravity(true);
        ServerLevel level = helper.getLevel();
        // (on two slabs of stone, up in the open air over the test)
        BlockPos at = helper.absolutePos(new BlockPos(4, 0, 4)).atY(280);
        int[][] size = new int[2][];
        for (int i = 0; i < 2; i++) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-14, -6, -14), at.offset(14, -1, 14))) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            }
            Vec3 foot = new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            godzilla.moveTo(foot.x, foot.y, foot.z);
            if (i == 0) {
                godzilla.setWalkFloorY(level.getMinBuildHeight());
                Destruction.footprint(level, godzilla, foot, 0.0F, GodzillaEntity.FOOT_HALF_WIDTH, GodzillaEntity.FOOT_HALF_LENGTH);
            } else {
                godzilla.setWalkFloorY(null);
                Destruction.stompCrater(level, godzilla, foot, 0.0F, 1.0);
            }
            int wide = 0;
            int longs = 0;
            int deep = 0;
            for (int k = -14; k <= 14; k++) {
                wide += level.getBlockState(at.offset(k, -1, 0)).isAir() ? 1 : 0;
                longs += level.getBlockState(at.offset(0, -1, k)).isAir() ? 1 : 0;
            }
            while (deep < 6 && level.getBlockState(at.offset(0, -1 - deep, 0)).isAir()) {
                deep++;
            }
            size[i] = new int[] {wide, longs, deep};
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-14, -6, -14), at.offset(14, 3, 14))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        remove(godzilla);
        String sizes = "footprint " + java.util.Arrays.toString(size[0]) + ", crater " + java.util.Arrays.toString(size[1]);
        GodzillaMinusOne.LOGGER.info("stomp: {}", sizes);
        helper.assertTrue(size[0][0] > 0 && size[0][1] > 0 && size[0][2] > 0, sizes);
        helper.assertTrue(Math.abs(size[1][0] - size[0][0] * 1.5) <= 1.5 && Math.abs(size[1][1] - size[0][1] * 1.5) <= 1.5
                && size[1][2] == Math.round(size[0][2] * 1.5), "half as big again: " + sizes);
        helper.succeed();
    }

    /** King Ghidorah's stomp leaves the crater Minus Zero's stomp does: as wide, as long, as deep. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_stomp_crater", timeoutTicks = 100)
    public static void kingGhidorahsStompCraterIsMinusZeros(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // (on a slab of stone, up in the open air over the test)
        BlockPos at = helper.absolutePos(new BlockPos(4, 0, 4)).atY(270);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ghidorah.setNoGravity(true);
        ghidorah.setWalkFloorY(Integer.MIN_VALUE);
        ghidorah.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        ghidorah.setYBodyRot(0.0F);
        BlockPos foot = BlockPos.containing(ghidorah.stompFoot()).atY(at.getY());
        BlockPos from = foot.offset(-22, -6, -22);
        BlockPos to = foot.offset(22, -1, 22);
        java.util.function.IntSupplier dug = () -> {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(from, to)) {
                n += level.getBlockState(p).isAir() ? 1 : 0;
            }
            return n;
        };
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        Destruction.stompCrater(level, ghidorah, ghidorah.stompFoot(), 0.0F, GodzillaMinusZeroEntity.SCALE);
        int zeros = dug.getAsInt();
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        long[] began = {-1};
        helper.onEachTick(() -> {
            if (began[0] < 0) {
                if (!findable(helper, ghidorah)) {
                    return;
                }
                ghidorah.startStomp();
                began[0] = helper.getTick();
            }
            if (helper.getTick() - began[0] < KingGhidorahEntity.STOMP_HIT_AT + 4) {
                return;
            }
            int his = dug.getAsInt();
            for (BlockPos p : BlockPos.betweenClosed(from, to.above(4))) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
            remove(ghidorah);
            GodzillaMinusOne.LOGGER.info("stomp: Minus Zero's crater {} blocks, King Ghidorah's {}", zeros, his);
            helper.assertTrue(zeros > 200 && Math.abs(his - zeros) <= zeros / 10, "his crater, " + his + " blocks, Minus Zero's, " + zeros);
            helper.succeed();
        });
    }

    /**
     * Minus Zero's roars: his clips end as he's done roaring (no long pause at the end of them), and he's rooted for just
     * as long as they last.
     */
    @GameTest(template = FLOOR, batch = "gmo_zero_roars", timeoutTicks = 40)
    public static void minusZeroIsRootedNoLongerThanHeRoars(GameTestHelper helper) {
        com.google.gson.JsonObject clips;
        try (java.io.Reader in = new java.io.InputStreamReader(ModGameTests.class.getResourceAsStream(
                "/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json"), java.nio.charset.StandardCharsets.UTF_8)) {
            clips = com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("animations");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        for (int i = 0; i < GodzillaMinusZeroEntity.ROARS.length; i++) {
            String name = GodzillaMinusZeroEntity.ROARS[i];
            String clip = clips.keySet().stream().filter(k -> k.endsWith("." + name)).findFirst().orElseThrow();
            double ticks = clips.getAsJsonObject(clip).get("animation_length").getAsDouble() * 20.0;
            helper.assertTrue(ticks <= 170.0 && Math.abs(GodzillaMinusZeroEntity.ROAR_LENGTHS[i] - GodzillaEntity.ACTION_BLEND - ticks) <= 1.0,
                    name + ": rooted for " + GodzillaMinusZeroEntity.ROAR_LENGTHS[i] + " ticks, its clip " + ticks);
        }
        helper.succeed();
    }

    /** Minus Zero swims under water only where it's deeper than he's tall (or minusZeroDiveDepth): else along its surface. */
    @GameTest(template = FLOOR, batch = "gmo_zero_swim_depth", timeoutTicks = 500)
    public static void minusZeroSwimsUnderOnlyInWaterDeeperThanHim(GameTestHelper helper) {
        int depth = 40;
        // (15 blocks wide himself: room for him all round)
        Runnable drain = ShinseiMaruGameTests.water(helper, -14, -14, 14, 14, depth);
        BlockPos base = ShinseiMaruGameTests.base(helper);
        ChunkWaits.notTicking(helper.getLevel(), List.of(base));
        removeLeftoverGodzillas(helper);
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(helper.getLevel());
        zero.moveTo(base.getX() + 0.5, base.getY() + 2.0, base.getZ() + 0.5, 0.0F, 0.0F);
        zero.skipIntro();
        helper.getLevel().addFreshEntity(zero);
        double surface = base.getY() + depth + 0.9;
        double high = surface - GodzillaEntity.SWIM_SINK * GodzillaMinusZeroEntity.SCALE;
        int before = Config.MINUS_ZERO_DIVE_DEPTH.get();
        Config.MINUS_ZERO_DIVE_DEPTH.set(0);
        long[] up = {-1};
        helper.onEachTick(() -> {
            if (up[0] < 0) {
                if (zero.isSwimmingAtSurface() && Math.abs(zero.getY() - high) < 1.0) {
                    helper.assertFalse(zero.isSwimmingUnder(), "40 blocks of water is less than he's tall: along its surface");
                    up[0] = helper.getTick();
                    Config.MINUS_ZERO_DIVE_DEPTH.set(30);       // (deep enough now: under he goes)
                }
                return;
            }
            if (zero.isSwimmingUnder() && zero.getY() < high - 4.0) {
                Config.MINUS_ZERO_DIVE_DEPTH.set(before);
                remove(zero);
                drain.run();
                helper.succeed();
            }
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_plane_item")
    public static void hittingAPlaneKnocksItIntoItsItem(GameTestHelper helper) {
        ShindenEntity plane = helper.spawn(ModEntities.SHINDEN.get(), 4, 1, 4);
        Player player = helper.makeMockPlayer();
        float health = plane.getHealth();
        plane.hurt(helper.getLevel().damageSources().playerAttack(player), 1.0F);
        helper.assertFalse(plane.isRemoved(), "one light hit should only rock it");
        helper.assertTrue(plane.getHealth() == health, "it isn't hurt like a mob");
        helper.assertTrue(plane.getWobbleTime() > 0, "it should wobble");
        plane.hurt(helper.getLevel().damageSources().playerAttack(player), 5.0F);
        helper.assertTrue(plane.isRemoved(), "a few hits should knock it down like a boat");
        helper.assertItemEntityPresent(ModItems.SHINDEN_SPAWN_EGG.get(), new BlockPos(4, 1, 4), 3.0);
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_combo", timeoutTicks = 300)
    public static void meleeComboIsTwoSwipesThenABite(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.setYRot(0.0F);
        godzilla.setYBodyRot(0.0F);
        godzilla.setYHeadRot(0.0F);
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, floorY(helper) + 1, 20.5));   // right in front of him
        pig.setNoAi(true);
        pig.setInvulnerable(true);
        godzilla.setTarget(pig);
        List<String> seen = new ArrayList<>();
        seen.add(godzilla.nextComboAttack());
        helper.succeedWhen(() -> {
            String next = godzilla.nextComboAttack();
            if (!next.equals(seen.get(seen.size() - 1))) {
                seen.add(next);
            }
            helper.assertTrue(seen.size() >= 4, "waiting for three attacks, so far " + seen);
            // (in front of him: no spinning round like a top; his tail whip is for what's beside or behind him)
            // (the Godzilla -0.0 add-on's scratches: his right hand's, scratch_2, then his left's, scratch_1)
            helper.assertTrue(seen.subList(0, 4).equals(List.of("scratch_2", "scratch_1", "bite", "scratch_2")),
                    "a scratch of each hand, then a bite: " + seen);
            remove(godzilla, pig);
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_mine_pickup")
    public static void hittingANavalMineKnocksItLoose(GameTestHelper helper) {
        NavalMineEntity mine = helper.spawn(ModEntities.NAVAL_MINE.get(), new Vec3(4.5, floorY(helper) + 1, 4.5));
        Player player = helper.makeMockPlayer();
        for (int i = 1; i < NavalMineEntity.HITS_TO_PICK_UP; i++) {
            mine.hurt(helper.getLevel().damageSources().playerAttack(player), 3.0F);
            helper.assertFalse(mine.isRemoved(), "hit " + i + " should only rock it");
        }
        helper.assertTrue(mine.getHealth() == mine.getMaxHealth(), "hitting it by hand mustn't hurt (or set off) the mine");
        mine.hurt(helper.getLevel().damageSources().playerAttack(player), 3.0F);
        helper.assertTrue(mine.isRemoved(), "a few hits should knock it loose");
        helper.assertItemEntityPresent(ModItems.NAVAL_MINE_SPAWN_EGG.get(), new BlockPos(4, floorY(helper) + 1, 4), 3.0);
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_detonator")
    public static void theRemoteDetonatorSetsOffTheMineInSight(GameTestHelper helper) {
        int floor = floorY(helper);
        for (int x = 2; x <= 6; x++) {
            for (int y = floor + 1; y <= floor + 4; y++) {
                for (int z = 0; z <= 12; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        NavalMineEntity mine = helper.spawn(ModEntities.NAVAL_MINE.get(), new Vec3(4.5, floor + 1, 10.5));
        Player player = helper.makeMockPlayer();
        player.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 1.5)));
        player.lookAt(EntityAnchorArgument.Anchor.EYES, mine.getBoundingBox().getCenter());
        ItemStack remote = new ItemStack(ModItems.REMOTE_DETONATOR.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        helper.assertTrue(RemoteDetonatorItem.aimedMine(helper.getLevel(), player) == mine, "the mine should be in its sights");
        remote.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(mine.isRemoved(), "the mine should go off");
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_statue")
    public static void aPoseStatueHoldsStill(GameTestHelper helper) {
        List<GodzillaStatueEntity> statues = new ArrayList<>();
        List<Vec3> spots = new ArrayList<>();
        int y = floorY(helper) + 4;
        for (EntityType<GodzillaStatueEntity> type : List.of(ModEntities.GODZILLA_POSE_CHARGING_ROAR.get(), ModEntities.GODZILLA_POSE_TAIL_WHIP.get(),
                ModEntities.GODZILLA_POSE_SKY_ROAR.get(), ModEntities.GODZILLA_POSE_POSTER_SNARL.get(), ModEntities.GODZILLA_POSE_TAIL_HOOK.get(),
                ModEntities.GODZILLA_POSE_HUNCHED_SNARL.get())) {
            GodzillaStatueEntity statue = helper.spawn(type, new Vec3(4.5, y + 2 * statues.size(), 4.5));
            helper.assertFalse(statue.hurt(helper.getLevel().damageSources().generic(), 1000.0F), "a statue can't be hurt");
            statues.add(statue);
            spots.add(statue.position());
        }
        helper.assertTrue(statues.get(3).getStance().glow == GodzillaStatueEntity.Glow.CHARGED, "the poster's statue should be fully charged");
        helper.assertTrue(statues.get(4).getStance().glow == GodzillaStatueEntity.Glow.NONE, "the tail hook's statue should be unlit");
        helper.runAfterDelay(20, () -> {
            for (int i = 0; i < statues.size(); i++) {
                GodzillaStatueEntity statue = statues.get(i);
                helper.assertTrue(statue.isAlive() && statue.position().equals(spots.get(i)),
                        statue.getStance().id + " should stay just where it was put, even in mid-air");
                statue.discard();
            }
            helper.succeed();
        });
    }

    /**
     * The grapple without beams (minus_zero_pose_grapple2): the same pose as the grapple's (both of them), and Minus
     * Zero sets King Ghidorah's half of it in place just as the grapple's, only that half fires no beam; removing Minus
     * Zero removes him too.
     */
    @GameTest(template = FLOOR, batch = "gmo_grapple2", timeoutTicks = 400)
    public static void theGrappleWithoutBeams(GameTestHelper helper) {
        helper.assertTrue(KingGhidorahStatueEntity.Stance.GRAPPLE2.beamHeads.isEmpty()
                && KingGhidorahStatueEntity.Stance.GRAPPLE.beamHeads.size() == 3, "the grapple's King Ghidorah should fire three beams, grapple2's none");
        helper.assertTrue(KingGhidorahStatueEntity.Stance.GRAPPLE2.id.equals(KingGhidorahStatueEntity.Stance.GRAPPLE.id)
                && GodzillaStatueEntity.Stance.GRAPPLE2.id.equals(GodzillaStatueEntity.Stance.GRAPPLE.id), "grapple2 should be the grapple's pose");
        ServerLevel level = helper.getLevel();
        int y = floorY(helper) + 1;
        GodzillaStatueEntity zero = ModEntities.MINUS_ZERO_POSE_GRAPPLE2.get().create(level);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, y, 4.5));
        zero.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
        Vec3 expected = GodzillaStatueEntity.grappleGhidorahAt(at, 90.0F);
        ChunkWaits.ready(level, BlockPos.containing(expected));
        level.addFreshEntity(zero);
        UUID[] partner = {null};
        long[] gone = {-1L};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (partner[0] == null) {
                if (zero.getPartner() == null || !(level.getEntity(zero.getPartner()) instanceof KingGhidorahStatueEntity ghidorah)) {
                    return;
                }
                partner[0] = zero.getPartner();
                helper.assertTrue(ghidorah.getType() == ModEntities.KING_GHIDORAH_POSE_GRAPPLE2.get()
                        && ghidorah.getStance() == KingGhidorahStatueEntity.Stance.GRAPPLE2, "his King Ghidorah should be the one without beams");
                Vec3 want = GodzillaStatueEntity.grappleGhidorahAt(zero.position(), zero.getYRot());
                helper.assertTrue(ghidorah.position().distanceTo(want) < 0.01
                                && Math.abs(Mth.wrapDegrees(ghidorah.getYRot() - zero.getYRot() - GodzillaStatueEntity.GRAPPLE_GHIDORAH_YAW)) < 0.01,
                        "King Ghidorah should stand where the grapple's does: " + want + ", not " + ghidorah.position());
                helper.assertTrue(level.getEntities(ModEntities.KING_GHIDORAH_POSE_GRAPPLE.get(), e -> true).isEmpty(),
                        "no King Ghidorah with beams should come with grapple2");
                zero.discard();
                gone[0] = t;
                return;
            }
            if (level.getEntity(partner[0]) == null) {
                level.setChunkForced(Mth.floor(expected.x) >> 4, Mth.floor(expected.z) >> 4, false);
                helper.succeed();
            } else {
                helper.assertTrue(t - gone[0] < 100, "with Minus Zero gone, grapple2's King Ghidorah should go too");
            }
        });
    }

    /**
     * The King Ghidorah statues: his airborne attack holds still (as Godzilla's), and the grapple's Minus Zero sets
     * King Ghidorah's half of it in place behind him (where his pose is worked out for: tools/grapple_pose.py's place
     * and turn), takes him with him when he's removed; Minus Zero's statue on his own (the grapple roar) sets nobody,
     * and King Ghidorah's grapple statue on his own stays; their poses are in their animations.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_statues", timeoutTicks = 400)
    public static void kingGhidorahStatuesAndTheGrapple(GameTestHelper helper) {
        com.google.gson.JsonObject ghidorahAnims = resourceJson("/assets/godzillaminusone/animations/entity/king_ghidorah.animation.json")
                .getAsJsonObject("animations");
        for (KingGhidorahStatueEntity.Stance stance : KingGhidorahStatueEntity.Stance.values()) {
            helper.assertTrue(ghidorahAnims.has("animation.king_ghidorah." + stance.id), "King Ghidorah's " + stance.id + " should be in his animations");
        }
        helper.assertTrue(resourceJson("/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json")
                .getAsJsonObject("animations").has("animation.gojira.pose_grapple"), "Minus Zero's grapple pose should be in his animations");
        ServerLevel level = helper.getLevel();
        int y = floorY(helper) + 1;
        KingGhidorahStatueEntity air = helper.spawn(ModEntities.KING_GHIDORAH_POSE_AIR_ATTACK.get(), new Vec3(4.5, y + 30, 4.5));
        helper.assertFalse(air.hurt(level.damageSources().generic(), 1000.0F), "a statue can't be hurt");
        Vec3 airAt = air.position();
        // the two on their own: Minus Zero in his grapple roar, King Ghidorah in his grapple pose
        // (their chunks kept loaded and ticking: Minus Zero would set his King Ghidorah on his first tick, if he did)
        List<ChunkPos> aloneChunks = List.of(new ChunkPos(BlockPos.containing(helper.absoluteVec(new Vec3(4.5, y, -40.5)))),
                new ChunkPos(BlockPos.containing(helper.absoluteVec(new Vec3(4.5, y, 50.5)))));
        aloneChunks.forEach(c -> level.setChunkForced(c.x, c.z, true));
        GodzillaStatueEntity alone = helper.spawn(ModEntities.MINUS_ZERO_POSE_GRAPPLE_ROAR.get(), new Vec3(4.5, y, -40.5));
        KingGhidorahStatueEntity ghidorahAlone = helper.spawn(ModEntities.KING_GHIDORAH_POSE_GRAPPLE.get(), new Vec3(4.5, y, 50.5));
        helper.assertTrue(alone.getStance() == GodzillaStatueEntity.Stance.GRAPPLE_ROAR
                && alone.getStance().id.equals(GodzillaStatueEntity.Stance.GRAPPLE.id), "the grapple roar should be Minus Zero's grapple pose");
        GodzillaStatueEntity zero = ModEntities.MINUS_ZERO_POSE_GRAPPLE.get().create(level);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, y, 4.5));
        zero.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
        // (where King Ghidorah will be, kept loaded and ticking: he goes when his Minus Zero does)
        Vec3 expected = GodzillaStatueEntity.grappleGhidorahAt(at, 90.0F);
        level.setChunkForced(net.minecraft.util.Mth.floor(expected.x) >> 4, net.minecraft.util.Mth.floor(expected.z) >> 4, true);
        level.addFreshEntity(zero);
        UUID[] partner = {null};
        long[] gone = {-1L};
        helper.onEachTick(() -> {
            long t = helper.getTick();
            if (partner[0] == null) {
                if (zero.getPartner() == null || !(level.getEntity(zero.getPartner()) instanceof KingGhidorahStatueEntity ghidorah)
                        || alone.tickCount < 5) {
                    return; // (set in place on Minus Zero's first tick; found once its chunk is up and running)
                }
                partner[0] = zero.getPartner();
                helper.assertTrue(air.isAlive() && air.position().equals(airAt), "the airborne attack should stay just where it was put, in mid-air");
                Vec3 want = GodzillaStatueEntity.grappleGhidorahAt(zero.position(), zero.getYRot());
                helper.assertTrue(ghidorah.position().distanceTo(want) < 0.01 && ghidorah.getStance() == KingGhidorahStatueEntity.Stance.GRAPPLE
                                && Math.abs(Mth.wrapDegrees(ghidorah.getYRot() - zero.getYRot() - GodzillaStatueEntity.GRAPPLE_GHIDORAH_YAW)) < 0.01,
                        "King Ghidorah should be at " + want + ", turned " + GodzillaStatueEntity.GRAPPLE_GHIDORAH_YAW + " from Minus Zero: "
                                + ghidorah.position() + ", " + ghidorah.getYRot());
                Vec3 ahead = new Vec3(-Math.sin(Math.toRadians(zero.getYRot())), 0.0, Math.cos(Math.toRadians(zero.getYRot())));
                helper.assertTrue(ghidorah.position().subtract(zero.position()).dot(ahead) < -10.0, "King Ghidorah should be behind Minus Zero");
                helper.assertTrue(alone.getPartner() == null && level.getEntities(ModEntities.KING_GHIDORAH_POSE_GRAPPLE.get(),
                                e -> e != ghidorah && e != ghidorahAlone).isEmpty(),
                        "Minus Zero's statue on his own (the grapple roar) should set no King Ghidorah");
                zero.discard();
                air.discard();
                alone.discard();
                gone[0] = t;
                return;
            }
            if (level.getEntity(partner[0]) == null) {
                helper.assertTrue(ghidorahAlone.isAlive(), "King Ghidorah's grapple statue on his own should stay");
                ghidorahAlone.discard();
                aloneChunks.forEach(c -> level.setChunkForced(c.x, c.z, false));
                level.setChunkForced(net.minecraft.util.Mth.floor(expected.x) >> 4, net.minecraft.util.Mth.floor(expected.z) >> 4, false);
                helper.succeed();
            } else {
                helper.assertTrue(t - gone[0] < 100, "with Minus Zero gone, the grapple's King Ghidorah should go too");
            }
        });
    }

    static OdoIslandMonsterEntity spawnOdo(GameTestHelper helper, int floor, int z) {
        return spawnOdo(helper, floor, 4.5, z);
    }

    private static OdoIslandMonsterEntity spawnOdo(GameTestHelper helper, int floor, double x, int z) {
        for (GodzillaEntity leftover : helper.getLevel().getEntities(ModEntities.GODZILLA.get(), e -> true)) {
            leftover.discard();
        }
        for (OdoIslandMonsterEntity leftover : helper.getLevel().getEntities(ModEntities.ODO_ISLAND_MONSTER.get(), e -> true)) {
            leftover.discard();
        }
        return helper.spawn(ModEntities.ODO_ISLAND_MONSTER.get(), new Vec3(x, floor + 1, z + 0.5));
    }

    @GameTest(template = FLOOR, batch = "gmo_odo_burnt", timeoutTicks = 120)
    public static void aNukedOdoMonsterLiesBurntThenRisesAsGodzilla(GameTestHelper helper) {
        OdoIslandMonsterEntity odo = spawnOdo(helper, floorY(helper), 4);
        Blasts.nuclearHit(odo, ModDamageTypes.source(helper.getLevel(), ModDamageTypes.NUCLEAR_BOMB, null), true);
        helper.assertTrue(odo.isBurnt() && odo.isAlive(), "a nuke should burn him, not kill him");
        helper.assertTrue(odo.getBurntTicksLeft() == 3 * 60 * 20, "he should lie burnt for 3 minutes, " + odo.getBurntTicksLeft() + " ticks");
        helper.assertFalse(odo.hurt(helper.getLevel().damageSources().generic(), 1000.0F), "burnt, he can't be hurt any more");
        odo.setBurntTicksLeft(20);
        Vec3 where = odo.position();
        helper.succeedWhen(() -> {
            helper.assertTrue(odo.isRemoved(), "after lying burnt he should be gone");
            List<GodzillaEntity> godzillas = helper.getLevel().getEntitiesOfClass(GodzillaEntity.class, new AABB(where, where).inflate(4.0));
            helper.assertTrue(godzillas.size() == 1, "he should rise again as Godzilla");
            helper.assertTrue(godzillas.get(0).getPhase() == GodzillaEntity.Phase.RISING, "Godzilla should rise roaring, was "
                    + godzillas.get(0).getPhase());
            remove(godzillas.get(0));
        });
    }

    /**
     * A bomb falls faster and faster: 200 blocks in 16 seconds, at 12.5 blocks a second half way and 23.7 as it lands; 50 in
  and loaded on the way
     * down it goes on as it was. (Ticked here by hand, over nothing: what it would blow up is another test's.)
     */
    @GameTest(template = FLOOR, batch = "gmo_bomb_fall")
    public static void aNuclearBombGathersSpeedAsItFalls(GameTestHelper helper) {
        helper.assertTrue(NuclearBombEntity.fallTicks(200.0) == 320, "200 blocks should take 16 s: " + NuclearBombEntity.fallTicks(200.0) + " ticks");
        ServerLevel level = helper.getLevel();
        Vec3 target = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 0, 4)).atY(130));
        BlockPos under = BlockPos.containing(target).below();
        BlockState was = level.getBlockState(under);
        for (int y = 130; y < 320; y++) {
            level.setBlock(under.atY(y), Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(under, Blocks.STONE.defaultBlockState(), 2);
        double[] landed = new double[2];
        int[] took = new int[2];
        for (int i = 0; i < 2; i++) {
            NuclearBombEntity bomb = NuclearBombEntity.drop(level, target, null, 0, i == 0 ? 180.0 : 50.0);
            took[i] = bomb.getFuse();
            double fall = i == 0 ? 180.0 : 50.0;
            double last = bomb.fallSpeed();
            for (int t = 1; t < took[i] - 1; t++) {
                bomb.tick();
                helper.assertTrue(!bomb.isRemoved() && bomb.fallSpeed() > last, "tick " + t + ": it should still be falling, and faster");
                last = bomb.fallSpeed();
                if (t == took[i] / 2) {
                    CompoundTag saved = bomb.saveWithoutId(new CompoundTag());
                    bomb.discard();
                    bomb = ModEntities.NUCLEAR_BOMB.get().create(level);
                    bomb.load(saved);
                    helper.assertTrue(Math.abs(bomb.fallSpeed() - last) < 1.0E-9, "saved and loaded, it should fall as fast as before");
                }
            }
            landed[i] = last * 20.0;
            helper.assertTrue(bomb.getY() - target.y > 0.0 && bomb.getY() - target.y < 3.0, "two ticks from landing it should be just over its target, "
                    + (bomb.getY() - target.y) + " of " + fall);
            bomb.discard();
        }
        helper.assertTrue(took[1] < took[0] && landed[1] < landed[0] - 5.0 && Math.abs(landed[0] - 22.5) < 0.6,
                String.format("180 blocks: %d ticks, %.1f b/s; 50: %d ticks, %.1f b/s", took[0], landed[0], took[1], landed[1]));
        // a roof over it: that's what it counts down to
        level.setBlock(under.atY(180), Blocks.STONE.defaultBlockState(), 2);
        NuclearBombEntity roofed = NuclearBombEntity.drop(level, target, null, 0, 180.0);
        int count = roofed.getFuse();
        roofed.discard();
        level.setBlock(under.atY(180), Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(count == NuclearBombEntity.fallTicks(180.0 - 51.0), "it should land on the roof, sooner: " + count + " ticks");
        // something put in its way as it falls, however thin: it goes off on that, never past it
        BlockPos thin = under.atY(150);
        NuclearBombEntity stopped = NuclearBombEntity.drop(level, target, null, 0, 180.0);
        stopped.tickCount = 100;
        level.setBlock(thin, Blocks.STONE_SLAB.defaultBlockState(), 2);
        while (!stopped.isRemoved() && stopped.getY() > 131.0) {
            stopped.tick();
        }
        double off = stopped.getY() - 150.5;
        helper.assertTrue(stopped.isRemoved() && off < 0.1 && off > -stopped.fallSpeed(), "it should go off on the slab, was " + off + " from it");
        level.setBlock(under, was, 2);
        helper.succeed();
    }

    /** A bomb dropped from a few blocks up (it falls from 200 in the game): the monster is burnt, a pig is not so lucky. */
    @GameTest(template = FLOOR, batch = "gmo_bomb", timeoutTicks = 160)
    public static void aNuclearBombBurnsTheOdoMonster(GameTestHelper helper) {
        int floor = floorY(helper);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 4);
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 16.5));
        NuclearBombEntity bomb = NuclearBombEntity.drop(helper.getLevel(), helper.absoluteVec(new Vec3(4.5, floor + 1, 10.5)), null, 30, 8.0);
        helper.assertTrue(bomb != null, "the bomb should be dropped");
        helper.runAtTickTime(25, () -> {
            helper.assertFalse(bomb.isRemoved(), "the bomb should still be falling");
            helper.assertFalse(odo.isBurnt(), "nothing should have happened yet");
        });
        long[] boom = {-1};
        helper.succeedWhen(() -> {
            helper.assertTrue(bomb.isRemoved(), "the bomb should have gone off");
            helper.assertTrue(odo.isBurnt() && odo.isAlive(), "the monster should be burnt, not dead");
            helper.assertFalse(pig.isAlive(), "the blast should kill the pig");
            if (boom[0] < 0) {
                boom[0] = helper.getTick();
            }
            // let the blast wave finish before the next test is set up next door
            helper.assertTrue(helper.getTick() - boom[0] >= 60, "waiting for the blast wave to pass");
            remove(odo);
        });
    }

    /**
     * A searchlight shining down on water lights up its surface, where the beam is seen to land (the light sources go in
     * the air over it), not the bottom of the pool, which it can't reach for the water in the way.
     */
    @GameTest(template = FLOOR, batch = "gmo_searchlight_water", timeoutTicks = 80)
    public static void aSearchlightOnWaterLightsItsSurface(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 16, 8);
        for (int x = 0; x <= 8; x++) {
            for (int z = 2; z <= 16; z++) {
                for (int y = floor + 1; y <= floor + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        for (int y = floor + 1; y <= floor + 4; y++) {
            helper.setBlock(new BlockPos(4, y, 1), Blocks.STONE.defaultBlockState());
        }
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 5, 1.5));
        Pig operator = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 5, 0.5));
        operator.setNoAi(true);
        helper.assertTrue(operator.startRiding(light), "the searchlight should be mountable");
        operator.setYRot(0.0F); // south, down at the water
        operator.setXRot(30.0F);
        int surface = helper.absolutePos(new BlockPos(0, floor + 5, 0)).getY();
        helper.succeedWhen(() -> {
            helper.assertTrue(light.isLit(), "manned, the searchlight should be lit");
            helper.assertTrue(light.getLights().size() >= 2, "the beam should light up the water where it lands, lights " + light.getLights());
            for (BlockPos pos : light.getLights()) {
                helper.assertTrue(pos.getY() == surface && helper.getLevel().getFluidState(pos.below()).is(FluidTags.WATER),
                        "its lights should be just over the water, one at " + pos + " (surface " + surface + ")");
            }
            remove(light, operator);
            release.run();
        });
    }

    @GameTest(template = FLOOR, batch = "gmo_searchlight", timeoutTicks = 400)
    public static void aSearchlightOnTheOdoMonsterEnragesIt(GameTestHelper helper) {
        int floor = floorY(helper);
        // a clear view down to him (the test's pocket may end before he does), and over the lamp: the world round the
        // tests is real terrain, different every run, and a hill at its height would stop the beam
        for (int x = 0; x <= 8; x++) {
            for (int y = floor + 1; y <= floor + 12; y++) {
                for (int z = 0; z <= 18; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // (all three where the ground ticks, once it does: he's a chunk or so on from the lamp)
        ServerLevel ground = helper.getLevel();
        List<BlockPos> spots = List.of(helper.absolutePos(new BlockPos(4, floor + 1, 2)), helper.absolutePos(new BlockPos(4, floor + 1, 14)));
        spots.forEach(p -> ground.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true));
        ChunkWaits.notTicking(ground, spots);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 14);
        odo.setNoAi(true);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 2.5));
        Pig operator = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 1.5));
        operator.setNoAi(true);
        helper.assertTrue(operator.startRiding(light), "the searchlight should be mountable");
        operator.setYRot(0.0F); // looking south, down the corridor at him
        operator.setXRot(0.0F);
        helper.assertFalse(odo.getTarget() == operator, "he shouldn't be after anyone yet");
        boolean[] startled = {false};
        helper.onEachTick(() -> startled[0] |= odo.isStartled());
        helper.succeedWhen(() -> {
            helper.assertTrue(light.isLit(), "manned, the searchlight should be lit");
            helper.assertTrue(odo.getHuntedLight() == light, "caught in the beam he should go for the searchlight first: him at "
                    + odo.position() + " (" + odo.isAlive() + ", ticking " + ground.isPositionEntityTicking(odo.blockPosition()) + "), the lamp at "
                    + light.position() + ", its beam " + light.beamDirection() + " to " + light.beamHit().getType() + " "
                    + light.beamHit().getLocation() + ", " + light.tickCount + " ticks old, worked by " + light.getOperator());
            helper.assertTrue(odo.getState() == OdoIslandMonsterEntity.STATE_ANGRY, "he should be enraged");
            helper.assertTrue(odo.isFrenzied(), "a searchlight should send him into a frenzy");
            helper.assertTrue(startled[0] && !odo.isStartled(), "...round on it roaring, and then be done with that");
            helper.assertTrue(light.getLights().size() >= 2, "the beam should light up a pool around where it lands, lights "
                    + light.getLights());
            // his jaws come down on it: it's smashed, and he goes looking for whoever was working it (he doesn't know
            // where they are: he searches round where they were)
            odo.smashLight();
            // (from here on, off it: they get off to one side of it, and his guess is up to 14 blocks from that)
            Vec3 was = operator.position();
            helper.assertTrue(light.isRemoved(), "he should smash the searchlight");
            helper.assertFalse(odo.getTarget() == operator, "he shouldn't know straight away where its operator is");
            helper.assertTrue(odo.isSearching() && odo.searchingAt() != null && odo.searchingAt().distanceTo(was) < 15.0,
                    "he should search round where they were, at " + odo.searchingAt());
            remove(odo, operator);
            spots.forEach(p -> ground.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
        });
    }

    /** As hard to kill as the Wither; once he's killed a player he calms down; down to a quarter of his health he flees. */
    @GameTest(template = FLOOR, batch = "gmo_odo_wither", timeoutTicks = 60)
    public static void theOdoMonsterIsTheWithersMatchCalmsAfterAKillAndFleesHurt(GameTestHelper helper) {
        int floor = floorY(helper);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 8);
        helper.assertTrue(odo.getMaxHealth() == 300.0F && odo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == 4.0,
                "the Wither's health and armour, not " + odo.getMaxHealth() + " and " + odo.getAttributeValue(
                        net.minecraft.world.entity.ai.attributes.Attributes.ARMOR));
        odo.calmDown();
        helper.assertTrue(odo.getState() == OdoIslandMonsterEntity.STATE_CALM && !odo.isFrenzied() && odo.getTarget() == null,
                "having killed a player he should calm down and wander");
        odo.hurt(helper.getLevel().damageSources().generic(), odo.getHealth() - odo.getMaxHealth() * 0.2F);
        helper.assertTrue(odo.isAlive() && odo.isFleeing(), "down to a quarter of his health he should flee, health " + odo.getHealth());
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 4.5));
        odo.setTarget(pig);
        helper.assertTrue(odo.getTarget() == null, "fleeing, he shouldn't go after anything");
        remove(odo, pig);
        helper.succeed();
    }

    /**
     * A searchlight up on a brick tower inside a brick shed, behind a brick wall, over 20 blocks off: having been
     * caught in its beam, he tears through the wall, the shed and the tower, and the light comes down and is smashed
     * (he doesn't get stuck at the wall).
     */
    @GameTest(template = FLOOR, batch = "gmo_odo_tower", timeoutTicks = 900)
    public static void theOdoMonsterTearsDownTheBuildingHoldingASearchlight(GameTestHelper helper) {
        odoTower(helper, "straight on", 4.5);
    }

    /**
     * The same, coming at the wall at an angle from either side: he used to climb onto the stubs of wall he'd left
     * (his breaking stopped a row above his feet) until he was wedged against one too tall to climb, and gave up.
     */
    @GameTest(template = FLOOR, batch = "gmo_odo_tower_right", timeoutTicks = 900)
    public static void theOdoMonsterTearsDownTheBuildingHoldingASearchlightFromTheRight(GameTestHelper helper) {
        odoTower(helper, "from the right", 9.5);
    }

    @GameTest(template = FLOOR, batch = "gmo_odo_tower_left", timeoutTicks = 900)
    public static void theOdoMonsterTearsDownTheBuildingHoldingASearchlightFromTheLeft(GameTestHelper helper) {
        odoTower(helper, "from the left", 0.5);
    }

    @GameTest(template = FLOOR, batch = "gmo_odo_tower_far_right", timeoutTicks = 900)
    public static void theOdoMonsterTearsDownTheBuildingHoldingASearchlightFromFarRight(GameTestHelper helper) {
        odoTower(helper, "from far right", 11.0);
    }

    private static void odoTower(GameTestHelper helper, String run, double startX) {
        int floor = floorY(helper);
        // sealed in first, roof and walls of stone: the test's pocket is deep in a normal world, and with the rock over
        // the room cleared from under it, the gravel in it fell in, in his way (ground, which he doesn't break: twice he
        // stood stuck behind a pile of it till he gave up on the light); lava or water in a cave beside it could flow in
        for (int x = -8; x <= 16; x++) {
            for (int z = -5; z <= 35; z++) {
                helper.setBlock(new BlockPos(x, floor + 17, z), Blocks.STONE.defaultBlockState());
                boolean side = x == -8 || x == 16 || z == -5 || z == 35;
                for (int y = floor; side && y <= floor + 16; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
                }
            }
        }
        // room to move: he's 9 wide and 14 tall, and the rock round the test's pocket is ground he doesn't break
        for (int x = -7; x <= 15; x++) {
            for (int y = floor + 1; y <= floor + 16; y++) {
                for (int z = -4; z <= 34; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
            for (int z = -4; z <= 34; z++) {
                helper.setBlock(new BlockPos(x, floor, z), Blocks.STONE.defaultBlockState());
            }
        }
        List<Runnable> release = new ArrayList<>();
        // (every chunk the room reaches into, across as well as along: started far to the right, he once stood in one
        // that wasn't ticking, and never moved)
        for (int x : new int[]{-7, 4, 15}) {
            for (int z : new int[]{0, 16, 34}) {
                BlockPos abs = helper.absolutePos(new BlockPos(x, floor, z));
                // (only let go of what this forced: the test framework keeps its tests' chunks forced too)
                if (helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, true)) {
                    release.add(() -> helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, false));
                }
            }
        }
        for (int x = -7; x <= 15; x++) {
            for (int y = floor + 1; y <= floor + 12; y++) {
                helper.setBlock(new BlockPos(x, y, 14), Blocks.STONE_BRICKS.defaultBlockState()); // the wall
            }
        }
        for (int x = 1; x <= 7; x++) {
            for (int z = 24; z <= 30; z++) {
                for (int y = floor + 1; y <= floor + 12; y++) {
                    boolean shell = x == 1 || x == 7 || z == 24 || z == 30 || y == floor + 12;
                    boolean tower = x == 4 && z == 27 && y <= floor + 8;
                    if (shell || tower) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.BRICKS.defaultBlockState());
                    }
                }
            }
        }
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, startX, 4);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 9, 27.5));
        // (behind him, clear of him: one inside his box shoved him aside, a different way every time)
        Pig operator = helper.spawn(EntityType.PIG, new Vec3(startX, floor + 1, -3.0));
        operator.setNoAi(true);
        odo.spottedBy(light, operator);
        helper.assertTrue(odo.getHuntedLight() == light, "caught in its beam he should go for the searchlight");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        helper.onEachTick(() -> {
            // (every 20 ticks at first, naming what's in his box: that's how the gravel falling into the room showed up)
            if (helper.getTick() % 100 == 0 || helper.getTick() < 200 && helper.getTick() % 20 == 0 || light.isRemoved() && !odoTowerDone(run)) {
                BlockPos at = BlockPos.containing(odo.position()).subtract(origin);
                GodzillaMinusOne.LOGGER.info("odo tower {} tick {}: odo at {} (yaw {}), hunting the light {}, stuck {}, target {}, light {} at y {}, tower {} blocks",
                        run, helper.getTick(), at.toShortString(), Math.round(odo.getYRot()), odo.getHuntedLight() != null,
                        odo.getLightStuckTicks(), odo.getTarget() == null ? "none" : odo.getTarget().getType().toShortString(),
                        light.isRemoved() ? "smashed" : "standing", String.format("%.1f", light.getY() - origin.getY()),
                        countBlocks(helper, Blocks.BRICKS, 4, floor + 1, 27, 4, floor + 8, 27));
                GodzillaMinusOne.LOGGER.info("odo tower {} tick {}: {}", run, helper.getTick(), odo.debugState());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(light.isRemoved(), "he should bring the building down and smash the searchlight");
            remove(odo, operator);
            release.forEach(Runnable::run);
        });
    }

    /**
     * The searchlight smashed: he stands calm where it was, looking about him, after nobody, though whoever worked it is
     * right there; then he goes looking for them.
     */
    @GameTest(template = FLOOR, batch = "gmo_odo_looks_about", timeoutTicks = 400)
    public static void theOdoMonsterLooksAboutBeforeHeSearches(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, -7, -4, 15, 34, 16);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 10);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 17.5));
        Pig operator = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 24.5));
        operator.setNoAi(true);
        odo.spottedBy(light, operator);
        Vec3[] from = {null};
        float[] turned = {0.0F, 0.0F};
        int[] began = {0};
        helper.onEachTick(() -> {
            if (from[0] == null) {
                if (light.isRemoved()) {
                    began[0] = (int) helper.getTick();
                    from[0] = odo.position();
                }
                return;
            }
            helper.assertTrue(odo.getTarget() == null, "he shouldn't know where they are, " + (helper.getTick() - began[0]) + " ticks on");
            if (odo.isLookingAbout()) {
                helper.assertTrue(odo.getState() == OdoIslandMonsterEntity.STATE_CALM && !odo.isRunning(), "calm, standing there");
                helper.assertTrue(odo.position().distanceTo(from[0]) < 3.0, "where it was, not " + odo.position().distanceTo(from[0]) + " off");
                turned[0] = Math.min(turned[0], odo.getYHeadRot());
                turned[1] = Math.max(turned[1], odo.getYHeadRot());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(from[0] != null && !odo.isLookingAbout(), "looked about him by now");
            helper.assertTrue(helper.getTick() - began[0] >= OdoIslandMonsterEntity.LOOK_ABOUT_TICKS - 2, "for five seconds");
            helper.assertTrue(turned[1] - turned[0] > 40.0F, "his head going from side to side: " + turned[0] + " to " + turned[1]);
            helper.assertTrue(odo.isSearching() && odo.getState() == OdoIslandMonsterEntity.STATE_ANGRY && odo.position().distanceTo(from[0]) > 2.0,
                    "then off looking for them: " + odo.position().distanceTo(from[0]) + " from there, " + odo.debugState());
            remove(odo, operator);
            release.run();
        });
    }

    /** At someone in front of him he both bites and stomps, walking up over them to do it. */
    @GameTest(template = FLOOR, batch = "gmo_odo_stomps", timeoutTicks = 500)
    public static void theOdoMonsterBitesAndStomps(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, -7, -4, 15, 34, 16);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 4);
        Pig prey = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 20.5));
        prey.setNoAi(true);
        prey.setInvulnerable(true);
        // (thrown, a pig without a mind of its own hangs in the air where he can't get at it)
        boolean grabs = Config.ODO_GRAB.get();
        Config.ODO_GRAB.set(false);
        MobGriefing.whenOver(helper, () -> Config.ODO_GRAB.set(grabs));
        boolean[] did = new boolean[2];
        helper.onEachTick(() -> {
            odo.setTarget(prey);
            did[0] |= odo.isBiting();
            did[1] |= odo.isStomping();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(did[0] && did[1], "bitten " + did[0] + ", stomped " + did[1] + "; " + com.npjt25.godzillaminusone.entity.OdoChecks.standing(odo, prey));
            remove(odo, prey);
            release.run();
        });
    }

    /**
     * Going for someone with a building in the way (a wall of deepslate bricks and polished deepslate, which he used to
     * take for rock and stand stuck behind), the Odo Island Monster breaks and bites his way through it to them.
     */
    @GameTest(template = FLOOR, batch = "gmo_odo_wall", timeoutTicks = 600)
    public static void theOdoMonsterBreaksThroughAWallToWhoeverHesAfter(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, -7, -4, 15, 34, 16);
        for (int x = -7; x <= 15; x++) {
            for (int y = floor + 1; y <= floor + 12; y++) {
                helper.setBlock(new BlockPos(x, y, 14), (y % 2 == 0 ? Blocks.DEEPSLATE_BRICKS : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
            }
        }
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 4);
        Pig prey = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 24.5));
        prey.setNoAi(true);
        odo.setTarget(prey);
        float full = prey.getHealth();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        helper.onEachTick(() -> {
            if (helper.getTick() % 40 == 0) {
                GodzillaMinusOne.LOGGER.info("odo wall tick {}: odo at {}, target {}, wall {} blocks; {}", helper.getTick(),
                        BlockPos.containing(odo.position()).subtract(origin).toShortString(), odo.getTarget() == null ? "none" : "the pig",
                        countBlocks(helper, Blocks.DEEPSLATE_BRICKS, -7, floor + 1, 14, 15, floor + 12, 14)
                                + countBlocks(helper, Blocks.POLISHED_DEEPSLATE, -7, floor + 1, 14, 15, floor + 12, 14), odo.debugState());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!prey.isAlive() || prey.getHealth() < full, "he should break through the wall and get his jaws on the pig");
            remove(odo, prey);
            release.run();
        });
    }

    /** His claw swipe tears through a wall where his claws rake, and his tail whip knocks away what's built round him. */
    @GameTest(template = FLOOR, batch = "gmo_melee_breaks", timeoutTicks = 40)
    public static void godzillasClawsAndTailTearDownBuildings(GameTestHelper helper) {
        int floor = floorY(helper);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        // standing on the floor (his tail sweeps from his feet up: the ground he stands on stays), and the rock round the
        // tests' pocket, something his tail breaks now too, cleared, so the pillars are what it reaches
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        clearAround(helper, godzilla.position(), 30, 11);
        Vec3 claws = godzilla.clawPosition(1.0);
        BlockPos rake = BlockPos.containing(claws);
        // a wall of stone bricks where his claws rake...
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                helper.getLevel().setBlockAndUpdate(rake.offset(dx, dy, 0), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        // ...and pillars of polished andesite and bricks round him, 12 to 25 blocks out, within his tail's reach
        Vec3 feet = godzilla.position();
        List<BlockPos> pillars = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            double r = 12.0 + i * 1.8;
            BlockPos base = BlockPos.containing(feet.x + Math.cos(a) * r, feet.y, feet.z + Math.sin(a) * r);
            for (int y = 0; y < 4; y++) {
                helper.getLevel().setBlockAndUpdate(base.above(y), (i % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.BRICKS).defaultBlockState());
            }
            pillars.add(base);
        }
        godzilla.strikeNow("swipe_right");
        int wall = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                if (helper.getLevel().getBlockState(rake.offset(dx, dy, 0)).is(Blocks.STONE_BRICKS)) {
                    wall++;
                }
            }
        }
        helper.assertTrue(wall == 0, "his claws should tear through the wall, " + wall + " of 25 blocks left");
        godzilla.strikeNow("spin_whip");
        int standing = 0;
        for (BlockPos base : pillars) {
            for (int y = 0; y < 4; y++) {
                BlockState state = helper.getLevel().getBlockState(base.above(y));
                if (state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.BRICKS)) {
                    standing++;
                }
            }
        }
        helper.assertTrue(standing == 0, "his tail should knock away what's built round him, " + standing + " of 32 blocks left");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, floor, 4)).is(Blocks.STONE), "the ground should stay");
        remove(godzilla);
        helper.succeed();
    }

    /**
     * Walking, he destroys everything in his path at walkBreaksFromY (60) and above, a wall of earth and rock too (here,
     * with that level set on him a few blocks above his feet: the tests are at y -60), and no earth below it; but what's
     * built he destroys wherever it is, and rock, terracotta and logs that stand as a wall does.
     */
    @GameTest(template = FLOOR, batch = "gmo_walk_floor", timeoutTicks = 40)
    public static void walkingHeDestroysOnlyFromY60Up(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int floor = floorY(helper);
        godzilla.setYRot(0.0F);
        godzilla.setYBodyRot(0.0F);
        Vec3 feet = godzilla.position();
        clearAround(helper, feet.add(0.0, 1.0, 0.0), 16, 12);
        int feetY = BlockPos.containing(feet).getY();
        // a wall in his path, 6 high: rock, earth, logs, terracotta, mud...
        BlockState[] kinds = {Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.GRANITE.defaultBlockState(),
                Blocks.TERRACOTTA.defaultBlockState(), Blocks.MUD.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState()};
        BlockPos wall = BlockPos.containing(feet.x, feetY, feet.z + 7.0);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 1; dy <= 6; dy++) {
                helper.getLevel().setBlockAndUpdate(wall.offset(dx, dy, 0), kinds[(dx + 2 + dy) % kinds.length]);
            }
        }
        godzilla.setWalkFloorY(feetY + 4);
        godzilla.smashPathNow();
        int below = 0;
        int above = 0;
        int earth = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 1; dy <= 6; dy++) {
                boolean standing = !helper.getLevel().getBlockState(wall.offset(dx, dy, 0)).isAir();
                if (dy < 4 && (dx + 2 + dy) % kinds.length == 0) {
                    earth += standing ? 1 : 0;
                } else if (dy < 4 && standing) {
                    below++;
                } else if (dy >= 4 && standing) {
                    above++;
                }
            }
        }
        helper.assertTrue(above == 0, "walking, he should destroy everything in his path from that level up, " + above + " of 15 left");
        helper.assertTrue(earth == 2, "and no earth below it, " + (2 - earth) + " of 2 gone");
        helper.assertTrue(below == 0, "but a wall of rock, terracotta and logs, however low: " + below + " of 13 left");
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 1; dy <= 3; dy++) {
                helper.getLevel().setBlockAndUpdate(wall.offset(dx, dy, 0), (dy == 2 ? Blocks.BRICKS : Blocks.OAK_PLANKS).defaultBlockState());
            }
        }
        godzilla.smashPathNow();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 1; dy <= 3; dy++) {
                helper.assertTrue(helper.getLevel().getBlockState(wall.offset(dx, dy, 0)).isAir(), "a wall somebody built goes, however low");
            }
        }
        remove(godzilla);
        helper.succeed();
    }

    /**
     * His blows break the Building Blocks as well as what's built: terracotta (glazed too), mud, granite, andesite, stone,
     * deepslate, logs and stripped wood. Not the ground proper (dirt).
     */
    @GameTest(template = FLOOR, batch = "gmo_building_blocks", timeoutTicks = 40)
    public static void hisClawsBreakTheBuildingBlocks(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        BlockPos rake = BlockPos.containing(godzilla.clawPosition(1.0));
        Block[] kinds = {Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.CYAN_GLAZED_TERRACOTTA, Blocks.MUD, Blocks.PACKED_MUD,
                Blocks.MUD_BRICKS, Blocks.GRANITE, Blocks.ANDESITE, Blocks.STONE, Blocks.DEEPSLATE, Blocks.OAK_LOG, Blocks.STRIPPED_OAK_LOG,
                Blocks.STRIPPED_SPRUCE_WOOD, Blocks.SANDSTONE, Blocks.DIORITE};
        List<BlockPos> wall = new ArrayList<>();
        int i = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos pos = rake.offset(dx, dy, 0);
                helper.getLevel().setBlockAndUpdate(pos, kinds[i++ % kinds.length].defaultBlockState());
                wall.add(pos);
            }
        }
        BlockPos dirt = rake.offset(0, 2, 0);
        helper.getLevel().setBlockAndUpdate(dirt, Blocks.DIRT.defaultBlockState());
        for (Block kind : kinds) {
            helper.assertTrue(Destruction.godzillaBreaks(kind.defaultBlockState()), kind + " should be among what his blows break");
        }
        helper.assertFalse(Destruction.godzillaBreaks(Blocks.DIRT.defaultBlockState()), "the ground proper (dirt) shouldn't be");
        godzilla.strikeNow("swipe_right");
        List<String> left = new ArrayList<>();
        for (BlockPos pos : wall) {
            BlockState state = helper.getLevel().getBlockState(pos);
            if (!state.isAir()) {
                left.add(state.getBlock().toString());
            }
        }
        helper.assertTrue(left.isEmpty(), "his claws should tear through all of it, left: " + left);
        helper.assertTrue(helper.getLevel().getBlockState(dirt).is(Blocks.DIRT), "and leave the ground proper");
        remove(godzilla);
        helper.succeed();
    }

    /** The owner's second sound pack: every one of them registered, in sounds.json, with its file, mono; his idle growls by turns. */
    @GameTest(template = FLOOR, batch = "gmo_moment_sounds")
    public static void theMomentSoundsAreWiredUp(GameTestHelper helper) {
        com.google.gson.JsonObject sounds = resourceJson("/assets/godzillaminusone/sounds.json");
        com.google.gson.JsonObject lang = resourceJson("/assets/godzillaminusone/lang/en_us.json");
        for (String sound : new String[] {"godzilla.idle_1", "godzilla.idle_2", "godzilla.death", "godzilla.eat_mine", "godzilla.mine_snarl",
                "godzilla.roar_before_takao", "godzilla.roar_after_takao", "godzilla.atomic_blast_2", "godzilla_minus_zero.bite",
                "godzilla_minus_zero.scratch", "godzilla_minus_zero.roar_2", "godzilla_minus_zero.roar_3", "nuke.explode", "king_ghidorah.roar_2",
                "king_ghidorah.roar_far", "king_ghidorah.anti_gravity_beam", "king_ghidorah.fly_lift", "king_ghidorah.knockback_hurt",
                "king_ghidorah.heavy_landing", "king_ghidorah.stand_up", "king_ghidorah.head_regrows", "king_ghidorah.transform_g",
                "g_ghidorah.heads_transform", "g_ghidorah.roar", "g_ghidorah.death"}) {
            helper.assertTrue(ModSounds.BY_NAME.containsKey(sound) && sounds.has(sound) && lang.has("subtitles.godzillaminusone." + sound), sound + " isn't registered");
            com.google.gson.JsonArray files = sounds.getAsJsonObject(sound).getAsJsonArray("sounds");
            helper.assertTrue(files.size() == 1, sound + " should be the one recording");
            byte[] ogg = resourceBytes("/assets/godzillaminusone/sounds/" + files.get(0).getAsJsonObject().get("name").getAsString().split(":")[1] + ".ogg");
            int header = indexOf(ogg, new byte[] {1, 'v', 'o', 'r', 'b', 'i', 's'});
            helper.assertTrue(header >= 0 && ogg[header + 11] == 1, sound + " should be mono Ogg Vorbis");
        }
        helper.assertTrue(!sounds.has("godzilla.ambient") && !ModSounds.BY_NAME.containsKey("godzilla.ambient"), "the old idle growls are gone");
        GodzillaEntity godzilla = ModEntities.GODZILLA.get().create(helper.getLevel());
        for (int i = 0; i < 6; i++) {
            helper.assertTrue(godzilla.nextIdle() == (i % 2 == 0 ? ModSounds.GODZILLA_IDLE_1 : ModSounds.GODZILLA_IDLE_2).get(), "one, then the other");
        }
        helper.succeed();
    }

    /**
     * Minus Zero's own sounds are wired up: every sound his animations play (his charge's charged-again and second-beam
     * sounds, his tail strike's fin punching up and the tail whip) is registered, in sounds.json, and has its file,
     * mono (one channel: heard from where he is); at their moments (charged again 0.6 s before his second beam fires,
     * the second beam's sound as it does; the fin's as the tail strike starts, the whip's crack as its sweep lands).
     */
    @GameTest(template = FLOOR, batch = "gmo_minus_zero_sounds")
    public static void minusZerosSoundsAreWiredUp(GameTestHelper helper) {
        com.google.gson.JsonObject sounds = resourceJson("/assets/godzillaminusone/sounds.json");
        com.google.gson.JsonObject animations = resourceJson("/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json")
                .getAsJsonObject("animations");
        java.util.Map<String, Double> at = new java.util.HashMap<>();
        for (String name : new String[] {"animation.gojira.charge_zero", "animation.gojira.tail_strike"}) {
            com.google.gson.JsonObject effects = animations.getAsJsonObject(name).getAsJsonObject("sound_effects");
            for (java.util.Map.Entry<String, com.google.gson.JsonElement> keyframe : effects.entrySet()) {
                String sound = keyframe.getValue().getAsJsonObject().get("effect").getAsString();
                helper.assertTrue(ModSounds.BY_NAME.containsKey(sound) && sounds.has(sound), name + " plays " + sound + ", which isn't registered");
                for (com.google.gson.JsonElement file : sounds.getAsJsonObject(sound).getAsJsonArray("sounds")) {
                    String path = "/assets/godzillaminusone/sounds/" + file.getAsJsonObject().get("name").getAsString().split(":")[1] + ".ogg";
                    byte[] ogg = resourceBytes(path);
                    // (an Ogg Vorbis identification header: "\u0001vorbis", then the version, then the channel count)
                    int header = indexOf(ogg, new byte[] {1, 'v', 'o', 'r', 'b', 'i', 's'});
                    helper.assertTrue(header >= 0 && ogg[header + 11] == 1, path + " should be mono Ogg Vorbis");
                }
                if (sound.startsWith("godzilla_minus_zero.") || sound.equals("godzilla.tail_whip")) {
                    at.put(sound, Double.parseDouble(keyframe.getKey()));
                }
            }
        }
        double fire = (GodzillaEntity.SURGE_TICK - GodzillaEntity.ANIM_TRANSITION) / 20.0;
        helper.assertTrue(Math.abs(at.getOrDefault("godzilla_minus_zero.2nd_fire_beam", -9.0) - fire) < 0.1,
                "his second beam's sound should play as it fires (" + fire + " s), was " + at.get("godzilla_minus_zero.2nd_fire_beam"));
        helper.assertTrue(Math.abs(at.getOrDefault("godzilla_minus_zero.charged_2nd_time", -9.0) - (fire - 0.6)) < 0.1,
                "charged again 0.6 s before it, was " + at.get("godzilla_minus_zero.charged_2nd_time"));
        helper.assertTrue(at.getOrDefault("godzilla_minus_zero.dorsal_fin_punch_up", -9.0) < 0.05,
                "the fin's sound as his tail strike starts, was " + at.get("godzilla_minus_zero.dorsal_fin_punch_up"));
        // (the tail whip's sound, its crack ModSounds.TAIL_WHIP_CRACK into it, on the sweep's blow: 1.85 s)
        double crack = at.getOrDefault("godzilla.tail_whip", -9.0) + ModSounds.TAIL_WHIP_CRACK;
        helper.assertTrue(Math.abs(crack - 1.85) < 0.15, "the tail whip's crack as its sweep lands (1.85 s), was " + crack);
        helper.assertFalse(sounds.has("godzilla_minus_zero.tail_swing"), "the old tail swing sound is gone");
        helper.succeed();
    }

    private static com.google.gson.JsonObject resourceJson(String path) {
        return com.google.gson.JsonParser.parseString(new String(resourceBytes(path), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] resourceBytes(String path) {
        try (java.io.InputStream in = ModGameTests.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            return in.readAllBytes();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    private static int indexOf(byte[] data, byte[] part) {
        outer:
        for (int i = 0; i + part.length <= data.length; i++) {
            for (int j = 0; j < part.length; j++) {
                if (data[i + j] != part[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    /**
     * Minus Zero's tail strike hits twice as hard as his spin, and destroys whatever it hits: an armor stand and a boat
     * (which no mob's blow breaks), and every block in its sweep, rock, earth and trees as well as what's built, but not
     * the ground he stands on.
     */
    @GameTest(template = FLOOR, batch = "gmo_minus_zero_tail_strike", timeoutTicks = 120)
    public static void minusZerosTailStrikeDestroysWhatItHits(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        int floor = floorY(helper);
        ServerLevel level = helper.getLevel();
        GodzillaMinusZeroEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, floor + 1, 4);
        zero.skipIntro();
        GodzillaEntity one = helper.spawn(ModEntities.GODZILLA.get(), 4, floor + 1, 4);
        helper.assertTrue(zero.tailStrikes() && !one.tailStrikes(), "only Minus Zero should have the tail strike");
        one.discard();
        Vec3 feet = zero.position();
        // his spin, on a pig as tough as a pig can be made (1024 health): it takes his spin's blow (0.4 of his attack) and lives...
        float blow = (float) zero.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.4F;
        Pig spun = toughPig(level, feet.add(0.0, 0.0, 20.0));
        helper.assertTrue(blow < 1024.0F && blow * GodzillaEntity.TAIL_STRIKE_POWER >= 1024.0F && GodzillaEntity.TAIL_STRIKE_POWER == 2.0F,
                "(the test's pig: his spin's blow should leave it standing, twice that not)");
        zero.strikeNow("spin_whip");
        helper.assertTrue(spun.isAlive() && Math.abs(spun.getHealth() - (1024.0F - blow)) < 1.0F,
                "his spin should take " + blow + " of the pig's 1024 health, left " + spun.getHealth());
        spun.discard();
        // ...his tail strike, twice as hard: the same pig doesn't
        Pig struck = toughPig(level, feet.add(0.0, 0.0, 20.0));
        net.minecraft.world.entity.decoration.ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        stand.moveTo(feet.x + 18.0, feet.y, feet.z + 6.0, 0.0F, 0.0F);
        level.addFreshEntity(stand);
        net.minecraft.world.entity.vehicle.Boat boat = EntityType.BOAT.create(level);
        boat.moveTo(feet.x - 22.0, feet.y, feet.z + 4.0, 0.0F, 0.0F);
        level.addFreshEntity(boat);
        // pillars of rock, earth and tree round him, 11 to 16 blocks out, on ground of stone (what it takes at once,
        // however much else is round him), and a block further out, 45 blocks off, on its own high up (what it goes on to
        // clear over the next ticks, here, where the tests round this one have left it close to 200,000 blocks to sweep)
        List<BlockPos> pillars = new ArrayList<>();
        BlockState[] layers = {Blocks.STONE.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState(),
                Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true)};
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0 + 0.3;
            double r = 11.5 + i * 0.6;
            BlockPos base = BlockPos.containing(feet.x + Math.cos(a) * r, feet.y, feet.z + Math.sin(a) * r);
            level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
            for (int y = 0; y < layers.length; y++) {
                level.setBlockAndUpdate(base.above(y), layers[y]);
            }
            pillars.add(base);
        }
        BlockPos far = BlockPos.containing(feet.x - 45.0, feet.y + 10.0, feet.z + 3.0);
        level.setBlockAndUpdate(far, Blocks.OAK_LOG.defaultBlockState());
        // (what else is in his sweep: the tests round this one, built and left there)
        int around = 0;
        BlockPos middle = BlockPos.containing(feet);
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-60, 0, -60), middle.offset(60, 20, 60))) {
            int dx = p.getX() - middle.getX();
            int dz = p.getZ() - middle.getZ();
            if (dx * dx + dz * dz <= 3600 && dx * dx + dz * dz >= 100 && !level.getBlockState(p).isAir()) {
                around++;
            }
        }
        zero.strikeNow("tail_strike");
        helper.assertTrue(!struck.isAlive(), "his tail strike should hit twice as hard: the pig should be dead, has " + struck.getHealth());
        helper.assertTrue(stand.isRemoved(), "his tail strike should destroy an armor stand");
        helper.assertTrue(boat.isRemoved(), "his tail strike should destroy a boat");
        int standing = 0;
        int ground = 0;
        for (BlockPos base : pillars) {
            for (int y = 0; y < layers.length; y++) {
                if (!level.getBlockState(base.above(y)).isAir()) {
                    standing++;
                }
            }
            if (level.getBlockState(base.below()).is(Blocks.STONE)) {
                ground++;
            }
        }
        helper.assertTrue(standing == 0, "his tail strike should destroy every block it sweeps through, " + standing + " of 32 left ("
                + around + " blocks in his sweep before it)");
        helper.assertTrue(ground == pillars.size() && helper.getBlockState(new BlockPos(4, floor, 4)).is(Blocks.STONE),
                "the ground he stands on should stay, " + ground + " of " + pillars.size());
        int[] waited = {0};
        int inSweep = around;
        helper.onEachTick(() -> waited[0]++);
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(far).isAir(), "his tail strike should go on to clear its whole sweep, 45 blocks out too ("
                    + inSweep + " blocks in it)");
            GodzillaMinusOne.LOGGER.info("tail strike test: its sweep cleared {} blocks out {} ticks after, {} blocks in it", 45, waited[0], inSweep);
            remove(zero, struck);
        });
    }

    private static Pig toughPig(ServerLevel level, Vec3 at) {
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1024.0);
        pig.setHealth(1024.0F);
        level.addFreshEntity(pig);
        return pig;
    }

    private static final java.util.Set<String> ODO_TOWERS_DONE = new java.util.HashSet<>();

    /** (logs the tick the light went, once per run) */
    private static boolean odoTowerDone(String run) {
        return !ODO_TOWERS_DONE.add(run);
    }

    private static int countBlocks(GameTestHelper helper, net.minecraft.world.level.block.Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            if (helper.getBlockState(pos).is(block)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Left alone, a searchlight sweeps round on its own, lit, without bothering the Odo Island Monster in its path; its
     * switch turns it off.
     */
    @GameTest(template = FLOOR, batch = "gmo_searchlight_sweep", timeoutTicks = 200)
    public static void anUnmannedSearchlightSweepsOnItsOwn(GameTestHelper helper) {
        int floor = floorY(helper);
        for (int x = 0; x <= 8; x++) {
            for (int y = floor + 1; y <= floor + 4; y++) {
                for (int z = 0; z <= 18; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 14);
        odo.setNoAi(true);
        SearchlightEntity light = helper.spawn(ModEntities.SEARCHLIGHT.get(), new Vec3(4.5, floor + 1, 2.5));
        light.setAim(0.0F, 0.0F); // starting down the corridor, at him
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(light.isLit(), "unmanned, it should still be lit");
            helper.assertTrue(Math.abs(light.getAimYaw()) > 20.0F, "it should have swept round, yaw " + light.getAimYaw());
            helper.assertTrue(odo.getHuntedLight() == null && !odo.isFrenzied(), "sweeping on its own, it shouldn't bother him");
            light.setSwitchedOn(false);
        });
        helper.runAtTickTime(110, () -> {
            helper.assertFalse(light.isLit(), "switched off, it should go dark");
            float yaw = light.getAimYaw();
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(light.getAimYaw() == yaw, "switched off, it should stop sweeping");
                helper.assertTrue(light.getLights().isEmpty(), "and its pool of light should go out");
                remove(odo, light);
                helper.succeed();
            });
        });
    }

    /** He waits two to three minutes after he appears before he can use his atomic breath, target or not. */
    @GameTest(template = FLOOR, batch = "gmo_first_breath", timeoutTicks = 120)
    public static void heWaitsBeforeHisFirstAtomicBreath(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int delay = godzilla.getFirstBreathDelay();
        helper.assertTrue(delay >= Config.FIRST_BREATH_MIN_DELAY.get() * 20 - 1 && delay <= Config.FIRST_BREATH_MAX_DELAY.get() * 20,
                "the first breath should be 2 to 3 minutes off, " + delay + " ticks");
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, floorY(helper) + 1, 4.5));
        pig.setInvulnerable(true);
        godzilla.setTarget(pig);
        helper.runAtTickTime(100, () -> {
            helper.assertFalse(godzilla.isCharging(), "he shouldn't charge his atomic breath so soon after appearing");
            remove(godzilla, pig);
            helper.succeed();
        });
    }

    /** Every roarIntervalSeconds he stops and roars. */
    @GameTest(template = FLOOR, batch = "gmo_roar", timeoutTicks = 60)
    public static void heRoarsNowAndThen(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        helper.assertTrue(Config.ROAR_INTERVAL.get() > 0, "roaring should be on by default");
        helper.assertFalse(godzilla.isRoaring(), "he shouldn't roar straight away");
        godzilla.setRoarTimer(5);
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.isRoaring(), "when the time comes he should roar");
            remove(godzilla);
        });
    }

    /** A player coming into his sight sends the Odo Island Monster into a frenzy after them. */
    @GameTest(template = FLOOR, batch = "gmo_odo_frenzy", timeoutTicks = 40)
    public static void theOdoMonsterGoesIntoAFrenzyWhenSeen(GameTestHelper helper) {
        int floor = floorY(helper);
        // room for all 14 blocks of him, so he and the player can see each other
        Runnable release = room(helper, floor, 0, 0, 8, 12, 16);
        OdoIslandMonsterEntity odo = spawnOdo(helper, floor, 2);
        odo.setNoAi(true);
        // (helper.makeMockPlayer() is in creative mode, and creative players don't set him off)
        Player player = new Player(helper.getLevel(), BlockPos.ZERO, 0.0F, new GameProfile(UUID.randomUUID(), "odo-spotter")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floor + 1, 8.5));
        player.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);   // looking north, at him
        helper.assertFalse(odo.isFrenzied(), "he shouldn't be in a frenzy yet");
        helper.assertTrue(odo.noticePlayer(player), "he should notice a player looking at him from close by");
        helper.assertTrue(odo.isFrenzied() && odo.getTarget() == player, "seen, he should go into a frenzy after the player");
        helper.assertTrue(odo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0.3,
                "in a frenzy he should be faster");
        remove(odo);
        release.run();
        helper.succeed();
    }

    /** Put in the water, the Shinsei Maru floats with her keel DRAFT below the surface. */
    @GameTest(template = FLOOR, batch = "gmo_boat_float", timeoutTicks = 100)
    public static void theShinseiMaruFloats(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 14, 6);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 14; z++) {
                for (int y = floor + 1; y <= floor + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + 2, 7.5));
        helper.runAtTickTime(60, () -> {
            double surface = boat.waterSurface();
            helper.assertFalse(Double.isNaN(surface), "she should be in the water");
            helper.assertTrue(Math.abs(boat.getY() - (surface - ShinseiMaruEntity.DRAFT)) < 0.3,
                    "she should ride with her keel " + ShinseiMaruEntity.DRAFT + " below the surface, y " + boat.getY() + ", surface " + surface);
            remove(boat);
            release.run();
            helper.succeed();
        });
    }

    /**
     * Afloat she keeps still: no bobbing of her own (Physics Mod, where its ocean runs, moves her on its waves itself).
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_steady", timeoutTicks = 160)
    public static void theShinseiMaruRidesSteady(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 14, 6);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 14; z++) {
                for (int y = floor + 1; y <= floor + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + 2, 7.5));
        double[] low = {Double.MAX_VALUE};
        double[] high = {-Double.MAX_VALUE};
        helper.onEachTick(() -> {
            if (helper.getTick() >= 60) {
                low[0] = Math.min(low[0], boat.getY());
                high[0] = Math.max(high[0], boat.getY());
            }
        });
        helper.runAtTickTime(140, () -> {
            helper.assertTrue(high[0] - low[0] < 0.02, "settled, she shouldn't bob: y from " + low[0] + " to " + high[0]);
            remove(boat);
            release.run();
            helper.succeed();
        });
    }

    // (her decks at any heading: ShinseiMaruGameTests#herDecksHoldAndHerSidePassagesHaveRoomAtAnyHeading)

    /**
     * Turning, she takes whoever stands on her round with her: a pig on her foredeck is still on her foredeck after she
     * has swung through 50 degrees or so (the wheel hard over, no way on). (She used to swing them round the other way,
     * which only those near her middle got away with.)
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_carry", timeoutTicks = 200)
    public static void theShinseiMaruTakesHerCrewRoundAsSheTurns(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, -6, -6, 14, 14, 7);
        for (int x = -6; x <= 14; x++) {
            for (int z = -6; z <= 14; z++) {
                for (int y = floor + 1; y <= floor + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                }
            }
        }
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + 2, 4.5));
        Pig[] pig = {null};
        float[] heading = {0.0F};
        helper.runAtTickTime(40, () -> {
            Vec3 at = boat.at(new Vec3(0.0, ShinseiMaruEntity.FOREDECK + 0.05, 4.5));
            pig[0] = EntityType.PIG.create(helper.getLevel());
            pig[0].moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            pig[0].setNoAi(true);
            helper.getLevel().addFreshEntity(pig[0]);
            heading[0] = boat.getYRot();
            boat.autopilot(0.0F, 1.0F);
        });
        helper.runAtTickTime(130, () -> {
            float turned = Math.abs(Mth.wrapDegrees(boat.getYRot() - heading[0]));
            Vec3 rel = pig[0].position().subtract(boat.position());
            Vec3 forward = Vec3.directionFromRotation(0.0F, boat.getYRot());
            double side = -rel.x * forward.z + rel.z * forward.x;
            double ahead = rel.x * forward.x + rel.z * forward.z;
            helper.assertTrue(turned > 30.0F, "she should have turned, turned " + turned);
            helper.assertTrue(Math.abs(side) < 1.0 && Math.abs(ahead - 4.5) < 1.0 && rel.y > ShinseiMaruEntity.FOREDECK - 0.3,
                    String.format("the pig should still be on her foredeck after she turned %.0f degrees: %.2f to starboard, %.2f forward, %.2f up",
                            turned, side, ahead, rel.y));
            remove(pig[0], boat);
            release.run();
            helper.succeed();
        });
    }

    /** The helmsman's key drops a naval mine from her hold over the stern. */
    @GameTest(template = FLOOR, batch = "gmo_boat_mine")
    public static void theShinseiMaruDropsAMineAstern(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 16, 5);
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + 1, 4.5));
        boat.setYRot(180.0F); // bow to the north: her stern is towards the far end of the room
        boat.getMines().setItem(0, new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get(), 2));
        helper.assertTrue(boat.getMinesAboard() == 2, "two mines should be aboard, " + boat.getMinesAboard());
        helper.assertTrue(boat.dropMine(null), "with mines aboard she should drop one");
        List<NavalMineEntity> mines = helper.getLevel().getEntitiesOfClass(NavalMineEntity.class, boat.getBoundingBox().inflate(12.0));
        helper.assertTrue(mines.size() == 1, "one mine should be over the side, " + mines.size());
        helper.assertTrue(mines.get(0).getZ() > boat.getZ() + 5.0, "it should go over the stern");
        helper.assertTrue(boat.getMinesAboard() == 1, "it should come out of her hold, " + boat.getMinesAboard() + " left");
        mines.forEach(Entity::discard);
        remove(boat);
        release.run();
        helper.succeed();
    }

    /** A round from her stern gun sets off a naval mine floating astern. */
    @GameTest(template = FLOOR, batch = "gmo_boat_gun")
    public static void theShinseiMarusGunSetsOffAMine(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 20, 7);
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + 1, 3.5));
        boat.setYRot(180.0F); // her stern (and the gun, dead astern) towards the mine
        NavalMineEntity mine = helper.spawn(ModEntities.NAVAL_MINE.get(), new Vec3(4.5, floor + 3, 16.5));
        mine.setNoAi(true);
        mine.setNoGravity(true);
        helper.assertTrue(boat.fireGun(null, true), "the gun should fire");
        helper.assertTrue(mine.isRemoved(), "the round should set the mine off");
        remove(boat);
        release.run();
        helper.succeed();
    }

    /** Her hold takes naval mines and nothing else. */
    @GameTest(template = FLOOR, batch = "gmo_boat_hold")
    public static void theShinseiMarusHoldOnlyTakesMines(GameTestHelper helper) {
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floorY(helper) + 1, 4.5));
        Player player = helper.makeMockPlayer();
        ShinseiMaruMenu menu = new ShinseiMaruMenu(0, player.getInventory(), boat.getMines(), boat);
        helper.assertFalse(menu.holdSlot(0).mayPlace(new ItemStack(Items.DIRT)), "the hold shouldn't take dirt");
        helper.assertTrue(menu.holdSlot(0).mayPlace(new ItemStack(ModItems.NAVAL_MINE_SPAWN_EGG.get())), "the hold should take a naval mine");
        helper.assertTrue(ShinseiMaruEntity.MAX_SPEED == GodzillaEntity.SWIM_TOP_SPEED, "she should be as fast as Godzilla swims");
        remove(boat);
        helper.succeed();
    }

    @GameTest(template = FLOOR, batch = "gmo_crash")
    public static void aCrashExplosionSparesThePilot(GameTestHelper helper) {
        int floor = floorY(helper);
        ShindenEntity plane = helper.spawn(ModEntities.SHINDEN.get(), new Vec3(4.5, floor + 1, 4.5));
        Pig pilot = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 4.5));
        Pig bystander = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 1, 8.5));
        // (a crashing plane is already done for when its explosion goes off; this one, left whole, would be set off
        // by the blast like a naval mine and reach the tests next door)
        plane.discard();
        // (items already lying about, dropped by the tests next door, aren't the blast's)
        List<ItemEntity> before = helper.getLevel().getEntitiesOfClass(ItemEntity.class, plane.getBoundingBox().inflate(16.0));
        Blasts.impact(helper.getLevel(), plane.position(), ShindenEntity.CRASH_EXPLOSION_POWER, plane, pilot);
        helper.assertTrue(pilot.isAlive() && pilot.getHealth() == pilot.getMaxHealth(), "the pilot should be spared");
        helper.assertFalse(bystander.isAlive(), "a 3x TNT blast should kill a pig 4 blocks away");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, floor, 4)).isAir(), "the blast should blow a hole in the floor");
        // (the game test framework's own start buttons, on neighbouring tests' structure blocks, pop off when the blast
        // shakes their support and drop as items: they aren't blocks the blast broke)
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, plane.getBoundingBox().inflate(16.0),
                item -> item.getItem().getItem() instanceof BlockItem && !item.getItem().is(Items.STONE_BUTTON) && !before.contains(item));
        helper.assertTrue(drops.isEmpty(), "the blocks it breaks should vanish, not drop: " + drops);
        remove(pilot);
        helper.succeed();
    }

    /**
     * A tower 26 blocks tall (more than half his height) right in front of him: he swipes at it until it stands a
     * quarter of his height (demolishDownToHeight, 11), and no lower. (Kept on task: whatever's living near him, left over
     * from another test, would catch his eye, and going for it instead he'd sweep the tower's foot away with what's round
     * his own feet, as he should: so there's nothing. And clearing what's round his feet every tick, which he does now and
     * then: it swept away what he'd left if it came on the very tick he was done.)
     */
    @GameTest(template = FLOOR, batch = "gmo_demolish", timeoutTicks = 400)
    public static void heKnocksTallBuildingsDownToSize(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int floor = floorY(helper);
        int kept = GodzillaEntity.keptHeight();
        helper.assertTrue(GodzillaEntity.tallBuildingHeight() == 23 && kept == 11,
                "by default the thresholds should be half and a quarter of his real height (23, 11): " + GodzillaEntity.tallBuildingHeight() + ", " + kept);
        towerRoom(helper, floor, godzilla);
        for (int y = floor + 1; y <= floor + 26; y++) {
            helper.setBlock(new BlockPos(4, y, 10), Blocks.STONE_BRICKS.defaultBlockState());
        }
        BlockPos base = helper.absolutePos(new BlockPos(4, floor + 1, 10));
        BlockPos tooHigh = new BlockPos(4, floor + kept + 1, 10);
        godzilla.knockDown(base);
        String[] gone = {null};
        helper.onEachTick(() -> {
            if (gone[0] == null && !helper.getBlockState(tooHigh.below()).is(Blocks.STONE_BRICKS)) {
                gone[0] = "at " + helper.getTick() + ": " + godzilla.whatHesAt();
            }
            helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, godzilla.getBoundingBox().inflate(160.0),
                    e -> e != godzilla && !(e instanceof Player)).forEach(net.minecraft.world.entity.Entity::discard);
            godzilla.setTarget(null);
            godzilla.tickCount = 39;
            if (!godzilla.isDemolishing() && !helper.getBlockState(tooHigh).isAir()) {
                godzilla.knockDown(base);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(tooHigh).isAir(), "the tower should be knocked down to " + kept + " blocks");
            helper.assertTrue(helper.getBlockState(tooHigh.below()).is(Blocks.STONE_BRICKS), "he should only knock it down to size: " + gone[0]);
            helper.assertFalse(godzilla.isDemolishing(), "then he should move on");
            helper.assertTrue(godzilla.getDemolitionRest() > (Config.DEMOLITION_INTERVAL.get() - 5) * 20,
                    "and leave buildings alone for demolitionIntervalSeconds, rest " + godzilla.getDemolitionRest());
            remove(godzilla);
        });
    }

    /**
     * A building with nothing left on it to knock down (he's walked through its top, say): he gives up on it, and doesn't
     * walk down what's left in the same breath.
     */
    @GameTest(template = FLOOR, batch = "gmo_demolish_nothing", timeoutTicks = 400)
    public static void whatHeLeavesStandingIsLeftHoweverHeStops(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        int floor = floorY(helper);
        towerRoom(helper, floor, godzilla);
        for (int y = floor + 1; y <= floor + GodzillaEntity.keptHeight(); y++) {
            helper.setBlock(new BlockPos(4, y, 10), Blocks.STONE_BRICKS.defaultBlockState());
        }
        godzilla.knockDown(helper.absolutePos(new BlockPos(4, floor + 1, 10)));
        int[] since = {0};
        helper.onEachTick(() -> {
            godzilla.setTarget(null);
            godzilla.tickCount = 39;    // (what's round his feet cleared every tick)
            helper.assertTrue(helper.getBlockState(new BlockPos(4, floor + GodzillaEntity.keptHeight(), 10)).is(Blocks.STONE_BRICKS),
                    "he should leave it standing, " + since[0] + " ticks after giving up on it");
            if (!godzilla.isDemolishing() && ++since[0] == 8) {
                remove(godzilla);
                helper.succeed();
            }
        });
    }

    /**
     * Room for a tower at (4, 10), all of what he looks over after a swipe for what's left of it (12 blocks round it, 40
     * over its top): on ground as high as its own, with nothing built hanging in a cave over it. (Its
     * chunks aren't let go of: the next test stands in them.) He's gone when the test's over, however it ends.
     */
    private static void towerRoom(GameTestHelper helper, int floor, GodzillaEntity godzilla) {
        room(helper, floor, -8, -8, 16, 22, 68);
        MobGriefing.whenOver(helper, () -> remove(godzilla));
    }

    /**
     * The atomic breath's flattening (here with a radius of 3 blocks around the middle of the floor, down to the
     * floor): a tower with a chest of diamonds on top is erased without a single item dropping.
     */
    @GameTest(template = FLOOR, batch = "gmo_flatten", timeoutTicks = 200)
    public static void flatteningErasesEverythingAboveTheLevelWithoutDrops(GameTestHelper helper) {
        int floor = floorY(helper);
        for (int y = floor + 1; y <= floor + 6; y++) {
            helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG.defaultBlockState());
        }
        BlockPos top = new BlockPos(3, floor + 7, 3);
        helper.setBlock(top, Blocks.CHEST.defaultBlockState());
        if (helper.getBlockEntity(top) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.DIAMOND, 5));
        }
        BlockPos middle = helper.absolutePos(new BlockPos(4, floor, 4));
        Flattening.start(helper.getLevel(), Vec3.atBottomCenterOf(middle), 3, middle.getY());
        helper.succeedWhen(() -> {
            for (int y = floor + 1; y <= floor + 7; y++) {
                helper.assertTrue(helper.getBlockState(new BlockPos(3, y, 3)).isAir(), "everything above the level should be gone, y " + y);
            }
            helper.assertTrue(helper.getBlockState(new BlockPos(3, floor, 3)).is(Blocks.STONE), "the ground at the level should stay");
            helper.assertTrue(helper.getBlockState(new BlockPos(4, floor, 4)).is(Blocks.STONE), "the ground at the level should stay");
            // (only round the flattened ground: neighbouring tests' frames can shed their buttons as they're cleared)
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(4.0, 10.0, 4.0));
            helper.assertTrue(drops.isEmpty(), "nothing should drop: " + drops);
        });
    }

    /**
     * The atomic blast's look, as its timeline sets it out (client.render.BlastTimeline, at the default settings: a
     * cloud 240 blocks tall; flash 1.5 s, fireball 4, dust wave 8, rising 30, cooled by 30, towering 60, breaking up
     * 90): the flash blinding at once and over first; the dust wave rolling out, fast then slowing, to its full reach;
     * the fireball rising into a cap far wider than the stem, as tall as the cloud should be; its fire out before it
     * breaks up, broadening as it goes; the black rain falling from it after the fireball, until it breaks up.
     */
    @GameTest(template = FLOOR, batch = "gmo_blast_timeline")
    public static void atomicBlastFollowsItsTimeline(GameTestHelper helper) {
        float height = 240.0F;
        BlastTimeline blast = new BlastTimeline(height, 1.5F, 4.0F, 8.0F, 30.0F, 30.0F, 60.0F, 90.0F);
        helper.assertTrue(blast.flash(0.1F) > 0.8F, "the flash should be blinding at once, was " + blast.flash(0.1F));
        helper.assertTrue(blast.flash(1.0F) < blast.flash(0.2F), "the flash should die away");
        helper.assertTrue(blast.flash(1.5F) == 0.0F && blast.flash(2.0F) == 0.0F, "the flash should be over by 1.5 s");

        float w1 = blast.waveRadius(1.0F);
        float w4 = blast.waveRadius(4.0F);
        float w8 = blast.waveRadius(8.0F);
        helper.assertTrue(blast.waveRadius(0.0F) == 0.0F && w1 > 0.0F && w1 < w4 && w4 < w8, "the dust wave should roll outwards");
        helper.assertTrue(w1 > w8 - w4, "the dust wave should slow down: " + w1 + " in its first second, " + (w8 - w4) + " in its last four");
        helper.assertTrue(Math.abs(w8 - BlastTimeline.WAVE_REACH * height) < 1.0F, "the dust wave should reach its full reach in 8 s, was " + w8);
        float half = blast.wavePasses(0.5F);
        helper.assertTrue(half > 0.0F && half < 8.0F && Math.abs(blast.waveRadius(half) - 0.5F * w8) < 1.0F,
                "the haze should appear where the dust wave has got to, at " + half + " s");

        helper.assertTrue(blast.capCentre(2.0F) < blast.capCentre(10.0F) && blast.capCentre(10.0F) < blast.capCentre(30.0F),
                "the fireball should rise");
        float top = blast.capCentre(30.0F) + blast.capHalfHeight(30.0F);
        helper.assertTrue(top > 0.85F * height && top <= height, "the risen cap's top should be near the cloud's height, was " + top);
        helper.assertTrue(blast.capRadius(30.0F) > 1.5F * blast.capHalfHeight(30.0F) * 2.0F, "the cap should be broad and flat");
        helper.assertTrue(blast.capRadius(30.0F) > 4.0F * BlastTimeline.STEM_RADIUS * height, "the cap should be far wider than the stem");

        helper.assertTrue(blast.heat(0.2F) == 1.0F && blast.heat(10.0F) > 0.0F && blast.heat(30.0F) == 0.0F,
                "the cloud's fire should cool by 30 s");
        helper.assertTrue(blast.dissipated(90.0F) == 0.0F && blast.dissipated(135.0F) > 0.0F, "it should break up after 90 s");
        helper.assertTrue(blast.capRadius(170.0F) > blast.capRadius(90.0F), "the cap should broaden as it breaks up");
        helper.assertTrue(blast.lifetime() == 180.0F, "it should be gone after 3 minutes, was " + blast.lifetime());
        helper.assertTrue(blast.fallout(3.0F) == 0.0F && blast.fallout(60.0F) == 1.0F && blast.fallout(179.0F) == 0.0F,
                "black rain should fall from the cloud after the fireball, until it breaks up");
        helper.succeed();
    }

    /** In the water the Shinsei Maru is his main focus: he hunts her, and whoever is aboard her is his target. */
    @GameTest(template = FLOOR, batch = "gmo_boat_focus", timeoutTicks = 200)
    public static void inTheWaterHeGoesForTheShinseiMaru(GameTestHelper helper) {
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        Pig bystander = helper.spawn(EntityType.PIG, new Vec3(1.5, floor + depth + 1, 1.5));
        bystander.setNoAi(true);
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + depth, 9.5));
        Pig crew = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + depth + 2, 9.5));
        crew.setNoAi(true);
        helper.assertTrue(crew.startRiding(boat, true), "a pig should be able to board her");
        helper.succeedWhen(() -> {
            helper.assertTrue(godzilla.getHuntedBoat() == boat, "in the water he should be after the Shinsei Maru");
            helper.assertTrue(godzilla.getTarget() == crew, "whoever is aboard her should be his target, was " + godzilla.getTarget());
            remove(godzilla, boat, crew, bystander);
            fillPool(helper, floor, depth, true);
        });
    }

    /**
     * After the Shinsei Maru in the water, he leaves the fish and every other mob alone, whatever catches his eye, until
     * she's destroyed: then he goes for them again.
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_only", timeoutTicks = 300)
    public static void afterTheShinseiMaruHeLeavesFishAndMobsAlone(GameTestHelper helper) {
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floor + depth, 9.5));
        Cod cod = helper.spawn(EntityType.COD, new Vec3(1.5, floor + depth - 2, 1.5));
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(7.5, floor + depth + 1, 1.5));
        for (Mob mob : new Mob[] {cod, pig}) {
            mob.setNoAi(true);
            mob.setInvulnerable(true); // (his radiation, his bites at her)
        }
        long[] since = {-1L};
        boolean[] sunk = {false};
        helper.onEachTick(() -> {
            if (sunk[0]) {
                return;
            }
            if (since[0] < 0) {
                if (godzilla.boatInFocus() != boat) {
                    return;
                }
                since[0] = helper.getTick();
            }
            if (!boat.isAlive()) {
                sunk[0] = true; // (he's bitten her to pieces himself)
                return;
            }
            helper.assertTrue(godzilla.boatInFocus() == boat, "he should stay after the Shinsei Maru while she's afloat");
            // (as if the fish, then the pig, had caught his eye)
            godzilla.setTarget(helper.getTick() % 2 == 0 ? cod : pig);
            LivingEntity target = godzilla.getTarget();
            helper.assertFalse(target == cod || target == pig, "after the Shinsei Maru he shouldn't go for " + target);
            if (helper.getTick() >= since[0] + 60) {
                sunk[0] = true;
                boat.discard(); // she's destroyed
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sunk[0], "waiting for him to go after her, and her to go down");
            godzilla.setTarget(pig);
            helper.assertTrue(godzilla.getTarget() == pig, "with her gone, the pig is fair game again, his target " + godzilla.getTarget());
            // (fish, squid and the like never are: his radiation sees to them)
            helper.assertFalse(godzilla.isValidTarget(cod), "a fish is never worth his while");
            remove(godzilla, cod, pig);
            fillPool(helper, floor, depth, true);
        });
    }

    /**
     * Fish and squid near him die of his radiation at once (never his targets); out of its reach they live on.
     */
    @GameTest(template = FLOOR, batch = "gmo_sea_life", timeoutTicks = 200)
    public static void fishAndSquidNearHimDieOfHisRadiation(GameTestHelper helper) {
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        Cod cod = helper.spawn(EntityType.COD, new Vec3(1.5, floor + depth - 2, 1.5));
        net.minecraft.world.entity.animal.Squid squid = helper.spawn(EntityType.SQUID, new Vec3(7.5, floor + 6, 7.5));
        helper.assertFalse(godzilla.isValidTarget(cod) || godzilla.isValidTarget(squid), "fish and squid are never his targets");
        helper.succeedWhen(() -> {
            helper.assertTrue(!cod.isAlive() && !squid.isAlive(), "the fish and the squid by him should have died of his radiation");
            remove(godzilla);
            fillPool(helper, floor, depth, true);
        });
    }

    /**
     * The sea round a submerged Godzilla: how long fish have goes by how near he is; a salmon near him is left as one body,
     * the fish it was (a tropical fish keeps its colours), with nothing dropped, that floats up and lies at the surface
     * about three quarters under, him there or not; a dolphin takes no harm; and one wading, most of him out of the water,
     * doesn't count.
     */
    @GameTest(template = FLOOR, batch = "gmo_dead_fish", timeoutTicks = 500)
    public static void fishDieRoundHimAndFloatUpDead(GameTestHelper helper) {
        double[][] bands = {{30, 0.1, 1}, {80, 2, 5}, {130, 5, 10}, {180, 10, 20}};
        for (double[] band : bands) {
            helper.assertTrue(SeaAround.seconds(band[0], 0.0) == band[1] && SeaAround.seconds(band[0], 1.0) == band[2], band[0] + " blocks off");
        }
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        net.minecraft.world.entity.animal.TropicalFish fish = helper.spawn(EntityType.TROPICAL_FISH, new Vec3(1.5, floor + depth - 6, 9.5));
        net.minecraft.nbt.CompoundTag colours = fish.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        colours.putInt("Variant", 65536 * 3 + 257);
        fish.load(colours);
        net.minecraft.world.entity.animal.Dolphin dolphin = helper.spawn(EntityType.DOLPHIN, new Vec3(6.5, floor + depth - 3, 9.5));
        dolphin.setNoAi(true);
        helper.assertTrue(SeaAround.affects(fish) && !SeaAround.affects(dolphin), "fish, not dolphins");
        helper.onEachTick(dolphin::removeAllEffects);      // (so near him his radiation makes it ill, as it does anything; that's not what this is about)
        AABB pool = new AABB(helper.absolutePos(new BlockPos(0, floor, 0)), helper.absolutePos(new BlockPos(8, floor + depth + 6, 16))).inflate(2.0);
        double surface = helper.absolutePos(new BlockPos(0, floor + depth, 0)).getY() + 8.0 / 9.0;
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, pool.inflate(16.0)).forEach(Entity::discard);     // (some other test's)
        boolean[] gone = {false};
        helper.succeedWhen(() -> {
            helper.assertFalse(fish.isAlive(), "the fish by him should have died");
            List<FishCorpseEntity> bodies = helper.getLevel().getEntitiesOfClass(FishCorpseEntity.class, pool);
            helper.assertTrue(bodies.size() == 1, "one fish, one body: " + bodies.size());
            // (fish or bones: whatever else lies about there, some other test dropped)
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, pool, i -> i.getItem().is(net.minecraft.tags.ItemTags.FISHES)
                    || i.getItem().is(Items.BONE_MEAL));
            helper.assertTrue(dropped.isEmpty(), "nothing dropped, but " + dropped.stream().map(i -> i.getItem() + " aged " + i.getAge()).toList());
            helper.assertTrue(dolphin.isAlive(), "the dolphin should take no harm");
            FishCorpseEntity body = bodies.get(0);
            helper.assertTrue(body.fish() instanceof net.minecraft.world.entity.animal.TropicalFish was
                            && was.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getInt("Variant") == 65536 * 3 + 257,
                    "it should be the fish it was, colours and all");
            if (!gone[0]) {
                helper.assertTrue(SeaAround.submerged(godzilla), "he's swimming: submerged");
                gone[0] = true;
                remove(godzilla);
            }
            double under = (surface - body.getY()) / body.getBbHeight();
            helper.assertTrue(body.age(0.0F) > 160.0F && under > 0.65 && under < 0.85, String.format("it should float %.2f under, about three quarters", under));
            remove(dolphin);
            bodies.forEach(Entity::discard);
            fillPool(helper, floor, depth, true);
        });
    }

    /**
     * 200 blocks is as far as he reaches: of two fish, each in water of its own high over him, the one 185 blocks off dies
     * and the one 240 off comes to no harm (he may swim up a little). The body is gone when its time's up.
     */
    @GameTest(template = FLOOR, batch = "gmo_dead_fish_far", timeoutTicks = 700)
    public static void fishPastTwoHundredBlocksComeToNoHarm(GameTestHelper helper) {
        int depth = 20;
        int floor = floorY(helper);
        ServerLevel level = helper.getLevel();
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        int life = Config.DEAD_FISH_LIFETIME.get();
        BlockPos[] cups = {godzilla.blockPosition().above(185), godzilla.blockPosition().above(240)};
        net.minecraft.world.entity.animal.Salmon[] fish = new net.minecraft.world.entity.animal.Salmon[2];
        for (int i = 0; i < 2; i++) {
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                level.setBlock(cups[i].relative(side), Blocks.BARRIER.defaultBlockState(), 2);
            }
            level.setBlock(cups[i], Blocks.WATER.defaultBlockState(), 2);
            fish[i] = EntityType.SALMON.create(level);
            fish[i].moveTo(Vec3.atBottomCenterOf(cups[i]));
            fish[i].setNoAi(true);
            fish[i].setPersistenceRequired();
            level.addFreshEntity(fish[i]);
        }
        MobGriefing.whenOver(helper, () -> {
            Config.DEAD_FISH_LIFETIME.set(life);
            remove(godzilla);
            for (int i = 0; i < 2; i++) {
                fish[i].discard();
                level.getEntitiesOfClass(FishCorpseEntity.class, new AABB(cups[i]).inflate(2.0)).forEach(Entity::discard);
                level.setBlock(cups[i], Blocks.AIR.defaultBlockState(), 2);
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                    level.setBlock(cups[i].relative(side), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            fillPool(helper, floor, depth, true);
        });
        boolean[] body = {false};
        helper.succeedWhen(() -> {
            helper.assertFalse(fish[0].isAlive(), "the fish 185 blocks off should have died");
            helper.assertTrue(fish[1].isAlive() && fish[1].getHealth() == fish[1].getMaxHealth(), "the one 240 blocks off should come to no harm");
            int bodies = level.getEntitiesOfClass(FishCorpseEntity.class, new AABB(cups[0]).inflate(2.0)).size();
            if (!body[0]) {
                helper.assertTrue(bodies == 1, "one body, " + bodies);
                body[0] = true;
                Config.DEAD_FISH_LIFETIME.set(5);
            }
            helper.assertTrue(bodies == 0, "the body should be gone when its time's up");
        });
    }

    /** Wading, the water no higher than his shins, he isn't submerged. */
    @GameTest(template = FLOOR, batch = "gmo_dead_fish_shallow", timeoutTicks = 60)
    public static void wadingHeIsNotSubmerged(GameTestHelper helper) {
        int floor = floorY(helper);
        fillPool(helper, floor, 6, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.moveTo(helper.absoluteVec(new Vec3(4.5, floor + 1, 4.5)));
        helper.runAtTickTime(20, () -> {
            boolean wading = godzilla.isInWater() && !SeaAround.submerged(godzilla);
            remove(godzilla);
            fillPool(helper, floor, 6, true);
            helper.assertTrue(wading, "in 6 blocks of water he's only wading");
            helper.succeed();
        });
    }

    /**
     * A naval mine going off on Minus One as he swims after something, not in his mouth: he swims on, a little slower,
     * snarling, never standing up in the water nor stopping, and is back to his own pace when he's done.
     */
    @GameTest(template = FLOOR, batch = "gmo_swim_mine_snarl", timeoutTicks = 400)
    public static void aMineWhileHeSwimsOnlySlowsHimSnarling(GameTestHelper helper) {
        int depth = 20;
        int end = 75;
        int floor = floorY(helper);
        List<Runnable> release = new ArrayList<>();
        for (int x = -3; x <= 11; x += 8) {
            for (int z = -3; z <= 108; z += 8) {
                BlockPos abs = helper.absolutePos(new BlockPos(x, floor, z));
                if (helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, true)) {
                    release.add(() -> helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, false));
                }
            }
        }
        fillChannel(helper, floor, depth, end, false);
        release.add(room(helper, floor + depth, 3, 98, 5, 100, 3));
        Zombie quarry = helper.spawn(EntityType.ZOMBIE, new Vec3(4.5, floor + depth + 1, 99.5));
        quarry.setNoAi(true);
        quarry.setSilent(true);
        quarry.setInvulnerable(true);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floor + depth + 1 - 0.11 - GodzillaEntity.SWIM_SINK, 4.5));
        Vec3 to = quarry.position();
        float yaw = (float) (Mth.atan2(-(to.x - at.x), to.z - at.z) * Mth.RAD_TO_DEG);
        godzilla.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        godzilla.setYBodyRot(yaw);
        godzilla.setYHeadRot(yaw);
        godzilla.setTarget(quarry);
        long[] swimming = {-1L};
        long[] hit = {-1L};
        double[] speed = new double[3];         // (his own, snarling, and after)
        float[] health = {0.0F};
        Vec3[] was = {godzilla.position()};
        java.util.ArrayDeque<Double> steps = new java.util.ArrayDeque<>();
        helper.onEachTick(() -> {
            long now = helper.getTick();
            Vec3 d = godzilla.position().subtract(was[0]);
            was[0] = godzilla.position();
            steps.addLast(Math.sqrt(d.x * d.x + d.z * d.z));
            if (steps.size() > 8) {
                steps.removeFirst();
            }
            double pace = steps.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            if (swimming[0] < 0) {
                swimming[0] = godzilla.isSwimmingAtSurface() ? now : -1L;
                return;
            }
            if (hit[0] < 0) {
                if (now >= swimming[0] + 50) {
                    speed[0] = pace;
                    health[0] = godzilla.getHealth();
                    godzilla.hitByNavalMine(ModDamageTypes.source(helper.getLevel(), ModDamageTypes.NAVAL_MINE, null));
                    hit[0] = now;
                    helper.assertTrue(godzilla.isSnarling() && godzilla.getHealth() < health[0], "the mine should hurt him, and he should snarl at it");
                }
                return;
            }
            long t = now - hit[0];
            helper.assertFalse(godzilla.isReared() || godzilla.isRoaring() || godzilla.isStunned(), "he shouldn't stand up in the water, nor stop");
            helper.assertTrue(godzilla.isSwimmingAtSurface() && Math.abs(godzilla.getY() - at.y) < 0.8,
                    "he should swim on, as deep in the water as before: " + (godzilla.getY() - at.y));
            if (t == GodzillaEntity.SNARL_TICKS / 2 + 15) {
                speed[1] = pace;
                helper.assertTrue(godzilla.isSnarling(), "he should still be snarling");
            }
            if (t == GodzillaEntity.SNARL_TICKS + 30) {
                speed[2] = pace;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(hit[0] >= 0 && helper.getTick() > hit[0] + GodzillaEntity.SNARL_TICKS + 32, "waiting for him to swim, snarl and swim on");
            String went = String.format("swimming %.3f blocks a tick, snarling %.3f, after %.3f", speed[0], speed[1], speed[2]);
            helper.assertTrue(speed[1] > speed[0] * 0.62 && speed[1] < speed[0] * 0.85, "he should slow down just a little: " + went);
            helper.assertTrue(speed[2] > speed[0] * 0.95, "and pick up his pace again: " + went);
            helper.assertFalse(godzilla.isSnarling(), "his snarl over");
            helper.assertTrue(godzilla.keepsHeadUp(), "his head should stay up as long as he's after it");
            int snapped = godzilla.snaps();
            for (int i = 0; i < 3 * GodzillaEntity.SNAP_EVERY; i++) {
                godzilla.tickHeadUp();
            }
            int snaps = godzilla.snaps() - snapped;
            godzilla.setTarget(null);
            for (int i = 0; i < 200; i++) {
                godzilla.tickHeadUp();
            }
            // (one every 40 s, when in it he likes: in any 2 minutes 3, give or take one that fell just outside)
            helper.assertTrue(snaps >= 2 && snaps <= 4, "he should snap at the air 3 times in 2 minutes: " + snaps);
            helper.assertFalse(godzilla.keepsHeadUp(), "and his head should go down when he's after nobody");
            remove(godzilla, quarry);
            fillChannel(helper, floor, depth, end, true);
            release.forEach(Runnable::run);
        });
    }

    /**
     * The Shinsei Maru has two stations: a click on her stern takes the machine gun, anywhere else the wheel (and the
     * mines); her decks are solid sections along her whole length, not just her middle.
     */
    @GameTest(template = FLOOR, batch = "gmo_boat_seats")
    public static void theShinseiMaruHasAHelmAndAGun(GameTestHelper helper) {
        ShinseiMaruEntity boat = helper.spawn(ModEntities.SHINSEI_MARU.get(), new Vec3(4.5, floorY(helper) + 1, 4.5));
        ShinseiMaruPart[] parts = boat.getParts();
        ShinseiMaruPart stern = parts[parts.length - 1];
        Player gunner = helper.makeMockPlayer();
        Player helmsman = helper.makeMockPlayer();
        helper.assertTrue(stern.interact(gunner, InteractionHand.MAIN_HAND).consumesAction(), "a click on her stern should board her");
        helper.assertTrue(boat.getGunner() == gunner && boat.getControllingPassenger() == null,
                "a click on her stern should take the gun, not the wheel");
        helper.assertTrue(boat.interact(helmsman, InteractionHand.MAIN_HAND).consumesAction(), "the second aboard should board her");
        helper.assertTrue(boat.getControllingPassenger() == helmsman && boat.getGunner() == gunner,
                "the second aboard should take the wheel, the gunner keep the gun");
        helper.assertTrue(!boat.canBeCollidedWith() && stern.canBeCollidedWith(), "her decks (her parts) should be what's solid");
        helper.succeedWhen(() -> {
            double length = parts[0].position().distanceTo(stern.position());
            helper.assertTrue(length > 10.0, "her decks should run her whole length, bow to stern " + length);
            helper.assertTrue(stern.getBoundingBox().maxY - boat.getY() > ShinseiMaruEntity.DRAFT + 0.2, "her low stern should stand above the water");
            gunner.stopRiding();
            helmsman.stopRiding();
            remove(boat);
        });
    }

    // ------------------------------------------------------------------ King Ghidorah

    /** A pig sealed in a cell of stone at a point in the world. */
    private static Pig cellPigAt(GameTestHelper helper, Vec3 at, List<Runnable> release) {
        ServerLevel level = helper.getLevel();
        BlockPos cell = BlockPos.containing(at);
        level.setChunkForced(cell.getX() >> 4, cell.getZ() >> 4, true);
        release.add(() -> level.setChunkForced(cell.getX() >> 4, cell.getZ() >> 4, false));
        for (BlockPos wall : new BlockPos[]{cell.below(), cell.above(), cell.north(), cell.south(), cell.east(), cell.west()}) {
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
        }
        level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(Vec3.atBottomCenterOf(cell));
        level.addFreshEntity(pig);
        return pig;
    }

    /**
     * Whether the game can find each of {@code entities} where it stands. The tests stand in a world still being
     * generated round them, and for a few ticks after its chunk loads (a forced chunk far off, or even the test's own)
     * an entity is there but can't be found by anything: a bite, a blast or a beam would pass it by. Tests that strike
     * something wait for this first.
     */
    private static boolean findable(GameTestHelper helper, Entity... entities) {
        for (Entity e : entities) {
            if (helper.getLevel().getEntitiesOfClass(Entity.class, e.getBoundingBox().inflate(0.5), x -> x == e).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** (A King Ghidorah left over from a failed test would go on hunting through the next ones.) */
    private static void removeLeftoverGhidorahs(GameTestHelper helper) {
        for (KingGhidorahEntity leftover : helper.getLevel().getEntities(ModEntities.KING_GHIDORAH.get(), e -> true)) {
            GodzillaMinusOne.LOGGER.info("test at {}: removing a leftover King Ghidorah at {}", helper.absolutePos(BlockPos.ZERO),
                    leftover.position());
            leftover.discard();
        }
    }

    /** King Ghidorah, standing still (no AI: he hunts nothing, but what he's told to do, he does). */
    private static KingGhidorahEntity spawnGhidorah(GameTestHelper helper) {
        removeLeftoverGhidorahs(helper);
        KingGhidorahEntity ghidorah = helper.spawn(ModEntities.KING_GHIDORAH.get(), 4, floorY(helper) + 1, 4);
        keepTicking(helper, ghidorah);
        ghidorah.setNoAi(true);
        ghidorah.setWalkFloorY(Integer.MIN_VALUE);
        ghidorah.setDigs(false);       // (his landing's ditch would dig up the pocket the tests share: kingGhidorahsDitches checks it)
        ghidorah.setYRot(0.0F);
        ghidorah.setYBodyRot(0.0F);
        ghidorah.setYHeadRot(0.0F);
        return ghidorah;
    }

    /**
     * A player he's seen on the ground, King Ghidorah comes over to, stops CURIOUS_DISTANCE short of, and looks over with
     * his left head for 20 s (CURIOUS_TICKS); then he's done looking, and goes for him. Not at all for one who's hurt him.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_curious", timeoutTicks = 700)
    public static void kingGhidorahLooksAPlayerOverBeforeHeGoesForHim(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer();
        Vec3 at = ghidorah.position().add(0.0, 0.0, 26.0);
        player.moveTo(at.x, at.y, at.z);
        player.setOnGround(true);
        helper.assertTrue(ghidorah.curiousAbout(player), "a player on the ground he's not seen before: he's curious about him");
        ghidorah.setNoAi(false);
        ghidorah.setTarget(player);
        long[] looked = {-1L};
        int[] seen = {-1};
        helper.onEachTick(() -> {
            if (ghidorah.getTarget() != player) {
                ghidorah.setTarget(player);      // (a mock player, not in the world: his own looking about wouldn't find him)
            }
            if (looked[0] < 0 && ghidorah.curiousOf() == player.getId()) {
                looked[0] = helper.getTick();
            }
            seen[0] = Math.max(seen[0], ghidorah.curiousTicks());
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(looked[0] >= 0, "within reach of his left head, he should be looking him over (curious of " + ghidorah.curiousOf() + ")");
            helper.assertFalse(ghidorah.hasInspected(player), "not done looking yet");
        });
        helper.runAfterDelay(80 + KingGhidorahEntity.CURIOUS_TICKS + 20, () -> {
            helper.assertTrue(ghidorah.hasInspected(player) && ghidorah.curiousOf() == -1,
                    "20 s on he's seen enough, and goes for him (looked over for " + seen[0] + " ticks)");
            helper.assertFalse(ghidorah.curiousAbout(player), "and isn't curious about him again");
            net.minecraft.world.entity.player.Player attacker = helper.makeMockPlayer();
            attacker.moveTo(at.x + 4.0, at.y, at.z);
            helper.assertTrue(ghidorah.curiousAbout(attacker), "a new player: curious");
            ghidorah.hurt(helper.getLevel().damageSources().playerAttack(attacker), 1.0F);
            helper.assertFalse(ghidorah.curiousAbout(attacker), "one who's hurt him: no looking him over");
            ghidorah.setNoAi(true);
            remove(ghidorah);
            helper.succeed();
        });
    }

    /**
     * Godzilla's beam stops at King Ghidorah's body (struck there, its blast going off there, on him), not going on
     * through him to the ground at his feet; past anything smaller, it goes on.
     */
    @GameTest(template = FLOOR, batch = "gmo_beam_stops_at_ghidorah", timeoutTicks = 20)
    public static void godzillasBeamStopsAtKingGhidorahsBody(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Vec3 c = ghidorah.getBoundingBox().getCenter();
        Vec3 start = c.add(0.0, 30.0, -90.0);
        Vec3 end = c.add(0.0, -40.0, 60.0);           // (aimed down at him: on through him, it'd hit the ground behind his feet)
        net.minecraft.world.phys.EntityHitResult hit = GodzillaEntity.bodyInBeam(helper.getLevel(), start, end);
        helper.assertTrue(hit != null && hit.getEntity() == ghidorah, "the beam should stop at King Ghidorah");
        helper.assertTrue(ghidorah.getBoundingBox().inflate(0.01).contains(hit.getLocation())
                        && hit.getLocation().distanceTo(start) < c.distanceTo(start),
                "where it meets him, on his near side: " + hit.getLocation());
        helper.assertTrue(hit.getLocation().y > ghidorah.getY() + 10.0, "on his body, well up off the ground: " + hit.getLocation());
        helper.assertTrue(GodzillaEntity.bodyInBeam(helper.getLevel(), start.add(200.0, 0.0, 0.0), end.add(200.0, 0.0, 0.0)) == null,
                "with him not in the way, nothing stops it");
        remove(ghidorah);
        helper.succeed();
    }

    /**
     * King Ghidorah waits out Godzilla's breath (its charge and its beam), and AFTER_BREATH_WAIT (3 s) more after it's
     * done, before he's at him again.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_waits_after", timeoutTicks = 20)
    public static void kingGhidorahWaitsThreeSecondsAfterTheBreath(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        helper.assertFalse(ghidorah.waitsOnBreath(zero), "no breath: no waiting");
        zero.startCharging();
        helper.assertTrue(ghidorah.waitsOnBreath(zero), "charging: he waits");
        zero.setChargeTicks(GodzillaEntity.BEAM_START_TICK + 10);
        helper.assertTrue(ghidorah.waitsOnBreath(zero), "firing: he waits");
        zero.cancelBreath();
        for (int i = 0; i < KingGhidorahEntity.AFTER_BREATH_WAIT; i++) {
            helper.assertTrue(ghidorah.waitsOnBreath(zero), "the breath done, he still waits, " + i + " ticks on");
        }
        helper.assertFalse(ghidorah.waitsOnBreath(zero), "3 s on, he's at him again");
        remove(ghidorah, zero);
        helper.succeed();
    }

    /** The monster radar: red within 150 blocks of a Godzilla or Ghidorah, yellow within 400, else (or none) green. */
    @GameTest(template = FLOOR, batch = "gmo_radar", timeoutTicks = 20)
    public static void theMonsterRadarsLight(GameTestHelper helper) {
        helper.assertTrue(com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(100.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.RED
                && com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(150.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.RED, "red within 150");
        helper.assertTrue(com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(151.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.YELLOW
                && com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(399.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.YELLOW, "yellow getting close");
        helper.assertTrue(com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(401.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.GREEN
                && com.npjt25.godzillaminusone.item.MonsterRadarItem.lightFor(-1.0) == com.npjt25.godzillaminusone.item.MonsterRadarItem.GREEN, "green far off, or none");
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Vec3 from = ghidorah.position().add(0.0, 0.0, 120.0);
        net.minecraft.world.entity.LivingEntity found = com.npjt25.godzillaminusone.item.MonsterRadarItem.nearest(helper.getLevel(), from);
        helper.assertTrue(found != null && com.npjt25.godzillaminusone.item.MonsterRadarItem.isMonster(found), "it should find the nearest monster, not " + found);
        helper.assertTrue(com.npjt25.godzillaminusone.item.MonsterRadarItem.isMonster(ghidorah)
                && !com.npjt25.godzillaminusone.item.MonsterRadarItem.isMonster(EntityType.PIG.create(helper.getLevel())), "Godzilla or Ghidorah only");
        remove(ghidorah);
        helper.succeed();
    }

    /** Godzilla's bites (on land and swimming, Minus One's and Minus Zero's) sound only as his bite: no roar over it. */
    @GameTest(template = FLOOR, batch = "gmo_bite_sound", timeoutTicks = 20)
    public static void godzillasBiteIsOnlyHisBite(GameTestHelper helper) {
        for (String model : new String[] {"godzilla", "godzilla_minus_zero"}) {
            com.google.gson.JsonObject anims = resourceJson("/assets/godzillaminusone/animations/entity/" + model + ".animation.json")
                    .getAsJsonObject("animations");
            for (String bite : new String[] {"animation.gojira.bite", "animation.gojira.swim_bite"}) {
                helper.assertTrue(!anims.getAsJsonObject(bite).has("sound_effects"), model + "'s " + bite + " should have no sound of its own over the bite");
            }
        }
        helper.succeed();
    }

    /**
     * King Ghidorah stands as tall as Godzilla Minus Zero (his model, 105.5 units to the tips of his heads' horns as he
     * stands, drawn at his renderer's scale: 68.06 blocks), with Minus Zero's hitbox, health and blows.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_size", timeoutTicks = 20)
    public static void kingGhidorahIsAsTallAsMinusZero(GameTestHelper helper) {
        double zero = GodzillaEntity.REAL_HEIGHT * GodzillaMinusZeroEntity.SCALE;
        double him = KingGhidorahEntity.MODEL_HEIGHT * KingGhidorahEntity.RENDER_SCALE / 16.0;
        helper.assertTrue(Math.abs(him - zero) < 0.01 && Math.abs(him - 68.06) < 0.05, "his height " + him + " vs Minus Zero's " + zero);
        EntityType<?> ghidorah = ModEntities.KING_GHIDORAH.get();
        EntityType<?> minusZero = ModEntities.GODZILLA_MINUS_ZERO.get();
        helper.assertTrue(ghidorah.getWidth() == minusZero.getWidth() && ghidorah.getHeight() == minusZero.getHeight(),
                "his hitbox " + ghidorah.getWidth() + " x " + ghidorah.getHeight() + " should be Minus Zero's");
        KingGhidorahEntity g = spawnGhidorah(helper);
        helper.assertTrue(g.getMaxHealth() == Config.GODZILLA_MAX_HEALTH.get().floatValue(), "Minus Zero's health (maxHealth), was " + g.getMaxHealth());
        remove(g);
        helper.succeed();
    }

    /**
     * Ghidorah's and King Ghidorah's wing membranes can be stretched over their wings as they're drawn
     * (client.render.WingWebs): each membrane's two bones there, and the points it's pinned to (empty bones of their own)
     * on the bones they belong to, in its own plane as it lies (as WingWebs works it out).
     */
    @GameTest(template = FLOOR, batch = "gmo_wing_webs", timeoutTicks = 20)
    public static void bothGhidorahsWingMembranesHaveWhatTheyrePinnedTo(GameTestHelper helper) {
        String[][] panels = {{"1", "wing_tip1", "wing_tip2"}, {"2", "wing_tip2", "wing_tip3"}, {"3", "wing_tip3", "wing_elbow"},
                {"4", "wing_elbow", "wing_flank"}, {"5", "wing_tip3", "wing_flank"}};
        java.util.Map<String, String> owner = java.util.Map.of("wing_tip1", "wing_finger1", "wing_tip2", "wing_finger2",
                "wing_tip3", "wing_finger3", "wing_elbow", "wing_upper", "wing_flank", "chest");
        for (String model : new String[] {"ghidorah", "king_ghidorah"}) {
            com.google.gson.JsonObject geo = resourceJson("/assets/godzillaminusone/geo/entity/" + model + ".geo.json");
            java.util.Map<String, com.google.gson.JsonObject> bones = new java.util.HashMap<>();
            for (com.google.gson.JsonElement b : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                bones.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
            }
            for (String side : new String[] {"r", "l"}) {
                for (String[] panel : panels) {
                    String outer = "wing_web" + panel[0] + "_" + side;
                    helper.assertTrue(bones.containsKey(outer) && bones.containsKey("wing_web" + panel[0] + "_skin_" + side),
                            model + ": membrane " + outer + " and its skin");
                    double z = bones.get(outer).getAsJsonArray("pivot").get(2).getAsDouble();
                    for (int k = 1; k <= 2; k++) {
                        String point = panel[k] + "_" + side;
                        com.google.gson.JsonObject bone = bones.get(point);
                        helper.assertTrue(bone != null, model + ": " + outer + " pinned to " + point);
                        String parent = owner.get(panel[k]).equals("chest") ? "chest" : owner.get(panel[k]) + "_" + side;
                        helper.assertTrue(parent.equals(bone.get("parent").getAsString()), model + ": " + point + " on " + parent);
                        helper.assertTrue(bone.getAsJsonArray("cubes") == null || bone.getAsJsonArray("cubes").isEmpty(), model + ": " + point + " empty");
                        double pz = bone.getAsJsonArray("pivot").get(2).getAsDouble();
                        helper.assertTrue(Math.abs(pz - z) < 1.0e-3, model + ": " + point + " in " + outer + "'s plane (z " + pz + " vs " + z + ")");
                    }
                }
            }
        }
        helper.succeed();
    }

    /** However he dies (/kill here), Godzilla collapses and lies there before he's gone: he isn't toppled over and gone in a second. */
    @GameTest(template = FLOOR, batch = "gmo_godzilla_dies", timeoutTicks = 260)
    public static void godzillaCollapsesAsHeDies(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.kill();
        helper.assertTrue(godzilla.isDeadOrDying() && godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "dying, he should collapse, was " + godzilla.getPhase());
        helper.runAfterDelay(GodzillaEntity.DYING_TICKS - 20, () ->
                helper.assertTrue(!godzilla.isRemoved() && godzilla.getPhase() == GodzillaEntity.Phase.DEAD, "he should be lying there, was " + godzilla.getPhase()));
        helper.runAfterDelay(GodzillaEntity.DYING_TICKS + 20, () -> {
            helper.assertTrue(godzilla.isRemoved(), "he should be gone by now, dead " + godzilla.deathTime);
            helper.succeed();
        });
    }

    /** A joint's turn, told either of its two ways, comes out the way nearest its clip's (King Ghidorah's heads swung round when it didn't). */
    @GameTest(template = FLOOR, batch = "gmo_pose_near", timeoutTicks = 20)
    public static void aJointsTurnIsToldTheWayNearestItsClip(GameTestHelper helper) {
        org.joml.Vector3f clip = new org.joml.Vector3f(-0.49F, 2.01F, -1.0F);      // (Ghidorah's folded shoulder: past a quarter turn)
        org.joml.Vector3f told = new org.joml.Vector3f().set(com.npjt25.godzillaminusone.entity.Turns.zyx(
                new org.joml.Quaterniond().rotationZYX(clip.z, clip.y, clip.x), new org.joml.Vector3d()));
        helper.assertTrue(told.distance(clip) > 1.0F, "told the other way by itself, was " + told);
        org.joml.Vector3f near = com.npjt25.godzillaminusone.client.render.PoseBlend.near(told, clip);
        helper.assertTrue(near.distance(clip) < 1.0E-3F, "the clip's own way, was " + near);
        helper.succeed();
    }

    /** Ghidorah's eyes lie in their sockets: their bone has no turn of its own (the head's once more sank them behind its lids). */
    @GameTest(template = FLOOR, batch = "gmo_wyvern_eyes", timeoutTicks = 20)
    public static void ghidorahsEyesLieInTheirSockets(GameTestHelper helper) {
        int seen = 0;
        for (com.google.gson.JsonElement b : resourceJson("/assets/godzillaminusone/geo/entity/ghidorah.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones")) {
            com.google.gson.JsonObject bone = b.getAsJsonObject();
            if (bone.get("name").getAsString().equals("eyes")) {
                seen = bone.getAsJsonArray("cubes").size();
                helper.assertTrue(bone.get("parent").getAsString().equals("head") && !bone.has("rotation"), "the eyes turned only as the head is");
            }
        }
        helper.assertTrue(seen == 2, "two eyes, were " + seen);
        helper.succeed();
    }

    /** His model, texture, animations and sounds are all there and wired up (mono sounds, so they come from him). */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_assets", timeoutTicks = 20)
    public static void kingGhidorahsAssetsAreWiredUp(GameTestHelper helper) {
        com.google.gson.JsonObject geo = resourceJson("/assets/godzillaminusone/geo/entity/king_ghidorah.geo.json");
        java.util.Set<String> bones = new java.util.HashSet<>();
        for (com.google.gson.JsonElement bone : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            bones.add(bone.getAsJsonObject().get("name").getAsString());
        }
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            for (String bone : new String[] {"head_", "jaw_", "mouth_", "neck_"}) {
                String name = bone + head.bone + (bone.equals("neck_") ? "_8" : "");
                helper.assertTrue(bones.contains(name), "his model should have bone " + name);
            }
        }
        for (String bone : new String[] {"root", "wing_shoulder_r", "wing_finger3_l", "wing_web4_l", "wing_web4_skin_l", "wing_web1_skin_r",
                "wing_web5_r", "wing_web5_skin_l",
                "leg_toes_r", "tail_l_10", "tail_r_tip", "back_spikes"}) {
            helper.assertTrue(bones.contains(bone), "his model should have bone " + bone);
        }
        com.google.gson.JsonObject animations = resourceJson("/assets/godzillaminusone/animations/entity/king_ghidorah.animation.json")
                .getAsJsonObject("animations");
        for (String name : new String[] {"idle", "walk", "roar", "bite_c", "bite_r", "bite_l", "stomp", "tail_whip", "gravity_beam",
                "gravity_lift", "fly", "fly_carry", "death", "entrance", "fly_flap", "fly_glide", "fly_hover", "fly_ascend",
                "fly_descend", "fly_dive", "fly_bank_left", "fly_bank_right", "fly_land", "takeoff", "touchdown", "roar_air",
                "bite_c_air", "gravity_beam_air", "tail_whip_air", "roar_2", "roar_2_air"}) {
            helper.assertTrue(animations.has("animation.king_ghidorah." + name), "his animations should include " + name);
        }
        // (Roar 2: as long as its action, every bone it moves one of his)
        com.google.gson.JsonObject roar2 = animations.getAsJsonObject("animation.king_ghidorah.roar_2");
        helper.assertTrue(Math.abs(roar2.get("animation_length").getAsDouble() * 20.0 - KingGhidorahEntity.ROAR_2_TICKS) < 0.5,
                "Roar 2 lasts " + roar2.get("animation_length").getAsDouble() + " s");
        for (String bone : roar2.getAsJsonObject("bones").keySet()) {
            helper.assertTrue(bones.contains(bone), "Roar 2 moves a bone he hasn't: " + bone);
        }
        // (his flight's beats as long as FlightRhythm counts them: its runs of beats end where a beat does)
        double flap = animations.getAsJsonObject("animation.king_ghidorah.fly_flap").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(flap * 20.0 - KingGhidorahEntity.FLAP_TICKS) < 0.5, "a beat of his wings lasts " + flap + " s");
        com.google.gson.JsonObject wyvern = resourceJson("/assets/godzillaminusone/animations/entity/ghidorah.animation.json")
                .getAsJsonObject("animations");
        double beat = wyvern.getAsJsonObject("animation.ghidorah.fly_flap").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(beat * 20.0 - com.npjt25.godzillaminusone.entity.GhidorahEntity.FLAP_TICKS) < 0.5,
                "a beat of Ghidorah's wings lasts " + beat + " s");
        double entrance = animations.getAsJsonObject("animation.king_ghidorah.entrance").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(entrance * 20.0 - KingGhidorahEntity.ENTRANCE_TICKS) < 1.0, "his entrance lasts " + entrance + " s");
        double beam = animations.getAsJsonObject("animation.king_ghidorah.gravity_beam").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(beam * 20.0 - KingGhidorahEntity.GRAVITY_BEAM_TICKS) < 1.0, "his gravity beams last " + beam + " s");
        double lift = animations.getAsJsonObject("animation.king_ghidorah.gravity_lift").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(lift * 20.0 - KingGhidorahEntity.BEAM_TICKS) < 1.0, "his lift lasts " + lift + " s");
        helper.assertTrue(KingGhidorahEntity.GRAVITY_BEAM_TICKS - KingGhidorahEntity.BEAM_TICKS == 80,
                "his gravity beams should last 4 s longer than his lift");
        // his walk sounds a footstep as each hind foot comes down: two a stride, half a stride apart
        double walk = animations.getAsJsonObject("animation.king_ghidorah.walk").get("animation_length").getAsDouble();
        helper.assertTrue(Math.abs(walk * 20.0 - KingGhidorahEntity.WALK_TICKS) < 1.0, "his stride lasts " + walk + " s");
        int[] feet = KingGhidorahEntity.WALK_FOOTFALLS;
        helper.assertTrue(feet.length == 2 && feet[1] - feet[0] == KingGhidorahEntity.WALK_TICKS / 2 && feet[0] >= 0
                && feet[1] < KingGhidorahEntity.WALK_TICKS, "his footfalls should be half a stride apart");
        // and his footsteps take turns: 1, 2, 3, 1, ..., never the same one twice running
        for (int k = 0; k < 6; k++) {
            helper.assertTrue(KingGhidorahEntity.footstepSound(k) == KingGhidorahEntity.footstepSound(k + 3)
                    && KingGhidorahEntity.footstepSound(k) != KingGhidorahEntity.footstepSound(k + 1), "his footsteps should take turns");
        }
        helper.assertTrue(KingGhidorahEntity.footstepSound(0) == ModSounds.KING_GHIDORAH_FOOTSTEP_1.get(), "footstep 1 first");
        helper.assertTrue(resourceBytes("/assets/godzillaminusone/textures/entity/king_ghidorah.png").length > 1000, "his texture");
        com.google.gson.JsonObject sounds = resourceJson("/assets/godzillaminusone/sounds.json");
        for (String sound : new String[] {"king_ghidorah.wing_span_roar", "king_ghidorah.entrance_roar", "king_ghidorah.idle",
                "king_ghidorah.hurt", "king_ghidorah.death", "king_ghidorah.bite", "king_ghidorah.gravity_beam", "king_ghidorah.flying",
                "king_ghidorah.footstep_1", "king_ghidorah.footstep_2", "king_ghidorah.footstep_3", "king_ghidorah.rumble",
                "king_ghidorah.earth_crack", "king_ghidorah.wing_spread"}) {
            helper.assertTrue(ModSounds.BY_NAME.containsKey(sound) && sounds.has(sound), sound + " isn't registered");
            String file = sounds.getAsJsonObject(sound).getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString();
            byte[] ogg = resourceBytes("/assets/godzillaminusone/sounds/" + file.split(":")[1] + ".ogg");
            int header = indexOf(ogg, new byte[] {1, 'v', 'o', 'r', 'b', 'i', 's'});
            helper.assertTrue(header >= 0 && ogg[header + 11] == 1, file + " should be mono Ogg Vorbis");
        }
        helper.succeed();
    }

    /** Minus Zero's durability: blows and arrows do nothing, a naval mine takes a tenth of his health. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_durable", timeoutTicks = 20)
    public static void kingGhidorahIsOnlyHurtByNavalMines(GameTestHelper helper) {
        KingGhidorahEntity g = spawnGhidorah(helper);
        Player player = helper.makeMockPlayer();
        float full = g.getHealth();
        g.hurt(helper.getLevel().damageSources().playerAttack(player), 500.0F);
        g.hurt(helper.getLevel().damageSources().explosion(null, null), 500.0F);
        helper.assertTrue(g.getHealth() == full, "only naval mines should hurt him, health " + g.getHealth() + " of " + full);
        g.hitByNavalMine(ModDamageTypes.source(helper.getLevel(), ModDamageTypes.NAVAL_MINE, null));
        float expected = full - (float) (g.getMaxHealth() * Config.MINE_DAMAGE_PERCENT.get() / 100.0);
        helper.assertTrue(Math.abs(g.getHealth() - expected) < 1.0F, "a naval mine should take a tenth of his health, " + g.getHealth() + " not " + expected);
        remove(g);
        helper.succeed();
    }

    /**
     * (enableKingGhidorahStormEntrance off) spawned from his egg, he rises out of the ground: the entrance plays once (14.6 s), with him on the ground,
     * unmoving and unhurt by anything; three seconds after it ends his weather comes (overcast, no rain, lightning:
     * GhidorahWeather), saved with the level; loaded again, he doesn't rise again.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_entrance", timeoutTicks = 420)
    public static void kingGhidorahRisesOnceThenTheStormBreaks(GameTestHelper helper) {
        removeLeftoverGhidorahs(helper);
        ServerLevel level = helper.getLevel();
        boolean storm = Config.STORM_ENTRANCE.get();
        Config.STORM_ENTRANCE.set(false);
        MobGriefing.whenOver(helper, () -> Config.STORM_ENTRANCE.set(storm));
        level.setWeatherParameters(6000, 0, false, false);
        Player player = helper.makeMockPlayer();
        ItemStack egg = new ItemStack(ModItems.KING_GHIDORAH_SPAWN_EGG.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        BlockPos ground = helper.absolutePos(new BlockPos(4, floorY(helper), 4));
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        egg.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), Direction.UP, ground, false)));
        List<KingGhidorahEntity> spawned = level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(ground).inflate(8.0));
        helper.assertTrue(spawned.size() == 1, "his egg should bring one King Ghidorah, was " + spawned.size());
        KingGhidorahEntity g = spawned.get(0);
        g.setWalkFloorY(Integer.MIN_VALUE);
        g.setDigs(false);      // (the hole he comes out of would be dug in the tests' own pocket: kingGhidorahsDitches checks it)
        g.setNoAi(true);       // (his entrance plays all the same; this keeps him from hunting into the other tests after it)
        Vec3 start = g.position();
        long[] ended = {-1};
        helper.runAtTickTime(3, () -> helper.assertTrue(g.inEntrance(), "he should be rising out of the ground"));
        helper.runAtTickTime(100, () -> {
            float health = g.getHealth();
            g.hitByNavalMine(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, null));
            helper.assertTrue(g.getHealth() == health, "nothing should hurt him while he rises");
            helper.assertTrue(g.position().distanceTo(start) < 0.5, "he should rise where he is, moved " + g.position().distanceTo(start));
            helper.assertTrue(g.getAction() == KingGhidorahEntity.ACTION_ENTRANCE, "his entrance should still be under way");
        });
        helper.onEachTick(() -> {
            if (ended[0] < 0 && g.getAction() != KingGhidorahEntity.ACTION_ENTRANCE && helper.getTick() > 5) {
                ended[0] = level.getGameTime();
                helper.assertTrue(g.stormAt() == ended[0] + Config.GHIDORAH_STORM_DELAY_TICKS.get(),
                        "the storm should be due " + Config.GHIDORAH_STORM_DELAY_TICKS.get() + " ticks after his entrance ends, was "
                                + (g.stormAt() - ended[0]));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(ended[0] > 0 && level.getGameTime() >= ended[0] + Config.GHIDORAH_STORM_DELAY_TICKS.get() + 1,
                    "waiting for the end of his entrance and the storm after it");
            helper.assertTrue(GhidorahWeather.active(level) && !level.isRaining() && !level.isThundering(),
                    "his weather should have come: no rain, no thunderstorm of the game's own (raining " + level.isRaining() + ")");
            long until = GhidorahWeather.until(level);
            helper.assertTrue(until - level.getGameTime() > Config.GHIDORAH_STORM_DURATION_TICKS.get() - 10, "it should last entranceStormDurationTicks");
            CompoundTag weather = GhidorahWeather.get(level).save(new CompoundTag());
            helper.assertTrue(weather.getLong("Until") == until, "it should be saved with the level");
            helper.assertTrue(GhidorahWeather.STRIKE_ONE_IN * 2 == GhidorahWeather.THUNDERSTORM_ONE_IN, "twice a thunderstorm's lightning");
            GhidorahWeather.stop(level);
            helper.assertFalse(GhidorahWeather.active(level), "stopped, it should be over");
            CompoundTag tag = g.saveWithoutId(new CompoundTag());
            helper.assertTrue(tag.getBoolean("EntranceDone") && !tag.contains("EntranceTicks"), "loaded again, he shouldn't rise again");
            level.setWeatherParameters(6000, 0, false, false);
            remove(g);
        });
    }

    /**
     * A bite from his middle head hurts what's in front of him, down on the ground below where its jaws snap shut; and
     * only close by there (8 blocks): not what's 13 blocks off to the side of it.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_bite", timeoutTicks = 400)
    public static void kingGhidorahsBiteHurtsWhatsInFrontOfHim(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        List<Runnable> release = new ArrayList<>();
        // (in front of him as he faces: the test's structure may be turned in the world)
        // (under where his middle head's jaws snap shut, at his size; and well to one side of that)
        double ahead = KingGhidorahEntity.Head.MIDDLE.biteMouth.z;
        helper.assertTrue(ahead + KingGhidorahEntity.BITE_RADIUS < 42.5, "his bite should reach 42 blocks, no further: " + (ahead + KingGhidorahEntity.BITE_RADIUS));
        Pig pig = cellPigAt(helper, ghidorah.locator(new Vec3(0.0, 0.0, ahead)), release);
        float health = pig.getHealth();
        Pig aside = cellPigAt(helper, ghidorah.locator(new Vec3(KingGhidorahEntity.BITE_RADIUS + 5.0, 0.0, ahead)), release);
        float asideHealth = aside.getHealth();
        long[] from = {-1};
        String[] atSnap = {"no tick at the snap"};
        helper.onEachTick(() -> {
            // (he bites once the pig, in its chunk only just loaded, can be found: until then nothing could bite it)
            if (from[0] < 0) {
                if (!findable(helper, ghidorah, pig, aside)) {
                    // (its chunk kept loaded meanwhile, whatever else has let go of it; and why it can't be found, now and then)
                    ServerLevel level = helper.getLevel();
                    ChunkPos chunk = pig.chunkPosition();
                    level.setChunkForced(chunk.x, chunk.z, true);
                    if (helper.getTick() % 20 == 0) {
                        GodzillaMinusOne.LOGGER.info("bite test tick {}: the pig can't be found yet: removed {}, its chunk {} forced {},"
                                        + " loaded {}, entities ticking there {}; King Ghidorah findable {}", helper.getTick(), pig.isRemoved(),
                                chunk, level.getForcedChunks().contains(chunk.toLong()), level.hasChunk(chunk.x, chunk.z),
                                level.isPositionEntityTicking(pig.blockPosition()), findable(helper, ghidorah));
                    }
                    return;
                }
                from[0] = helper.getTick();
                GodzillaMinusOne.LOGGER.info("bite test: the pig can be found from tick {}", from[0]);
                ghidorah.startBite(KingGhidorahEntity.Head.MIDDLE);
            }
            if (ghidorah.getAction() == KingGhidorahEntity.ACTION_BITE && ghidorah.getActionTicks() == KingGhidorahEntity.BITE_SNAP_AT) {
                Vec3 jaws = ghidorah.locator(KingGhidorahEntity.Head.MIDDLE.biteMouth);
                atSnap[0] = String.format("at the snap (test tick %d, %d after it began): him at %s facing %.1f (body %.1f), jaws at %s,"
                                + " pig at %s (%.1f from below the jaws)", helper.getTick(), helper.getTick() - from[0], ghidorah.position(),
                        ghidorah.getYRot(), ghidorah.yBodyRot, jaws, pig.position(), pig.position().subtract(jaws).horizontalDistance());
            }
            if (helper.getTick() == from[0] + KingGhidorahEntity.BITE_SNAP_AT + 4) {
                GodzillaMinusOne.LOGGER.info("bite test: {}", atSnap[0]);
                helper.assertTrue(!pig.isAlive() || pig.getHealth() < health, "the pig in front of him should have been bitten; " + atSnap[0]);
                helper.assertTrue(aside.isAlive() && aside.getHealth() == asideHealth,
                        "the pig 13 blocks to the side of where his jaws close should be out of his bite's reach; " + atSnap[0]);
                remove(ghidorah, pig, aside);
                release.forEach(Runnable::run);
                helper.succeed();
            }
        });
    }

    /**
     * His standard roars alternate, Roar 1 then Roar 2 then Roar 1 (whoever they're at), each played out over its own
     * length (Roar 2: 76 ticks), and where he is in it is saved with him.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_roar_2", timeoutTicks = 400)
    public static void kingGhidorahsRoarsAlternate(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        int[] seen = new int[4];
        int[] n = {0};
        long[] started = {-1L};
        helper.onEachTick(() -> {
            if (n[0] >= 4 || ghidorah.isBusy()) {
                return;
            }
            if (started[0] >= 0 && n[0] > 0) {
                long took = helper.getTick() - started[0];
                int want = seen[n[0] - 1] == KingGhidorahEntity.ACTION_ROAR_2 ? KingGhidorahEntity.ROAR_2_TICKS : KingGhidorahEntity.ROAR_TICKS;
                helper.assertTrue(Math.abs(took - want) <= 2, "roar " + n[0] + " should last " + want + " ticks, not " + took);
            }
            ghidorah.standardRoar();
            seen[n[0]++] = ghidorah.getAction();
            started[0] = helper.getTick();
            if (n[0] == 1) {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                ghidorah.saveWithoutId(tag);
                KingGhidorahEntity copy = ModEntities.KING_GHIDORAH.get().create(helper.getLevel());
                copy.load(tag);
                helper.assertTrue(copy.nextRoarIsRoar2(), "saved after Roar 1, his next should still be Roar 2");
                copy.discard();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(n[0] >= 4, "waiting for four roars, " + n[0] + " so far");
            int one = KingGhidorahEntity.ACTION_ROAR;
            int two = KingGhidorahEntity.ACTION_ROAR_2;
            helper.assertTrue(seen[0] == one && seen[1] == two && seen[2] == one && seen[3] == two,
                    "his roars should go Roar 1, Roar 2, Roar 1, Roar 2, not " + java.util.Arrays.toString(seen));
            remove(ghidorah);
        });
    }

    /** His stomp crushes what's at his right foot; his tails' whip strikes what's behind him. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_stomp_whip", timeoutTicks = 140)
    public static void kingGhidorahsStompAndTailWhipStrike(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ServerLevel level = helper.getLevel();
        Vec3 foot = ghidorah.stompFoot();
        Pig under = EntityType.PIG.create(level);
        under.moveTo(foot.x + 3.0, ghidorah.getY(), foot.z);
        level.addFreshEntity(under);
        Vec3 behind = ghidorah.locator(new Vec3(0.0, 0.0, -30.0));
        BlockPos.betweenClosed(BlockPos.containing(behind).offset(-2, 0, -2), BlockPos.containing(behind).offset(2, 3, 2))
                .forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        level.setChunkForced(Mth.floor(behind.x) >> 4, Mth.floor(behind.z) >> 4, true);
        Pig back = EntityType.PIG.create(level);
        back.moveTo(behind.x, ghidorah.getY(), behind.z);
        level.addFreshEntity(back);
        long[] from = {-1};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, ghidorah, under, back)) {
                    return;
                }
                from[0] = helper.getTick();
                ghidorah.startStomp();
            }
            long t = helper.getTick() - from[0];
            if (t == KingGhidorahEntity.STOMP_HIT_AT + 3) {
                helper.assertTrue(!under.isAlive(), "the pig at his foot should be crushed");
                ghidorah.startWhip();
            }
            if (t == KingGhidorahEntity.STOMP_HIT_AT + 6 + KingGhidorahEntity.WHIP_HIT_AT) {
                helper.assertTrue(!back.isAlive(), "the pig behind him should be struck by his tails");
                level.setChunkForced(Mth.floor(behind.x) >> 4, Mth.floor(behind.z) >> 4, false);
                remove(ghidorah, under, back);
                helper.succeed();
            }
        });
    }

    /**
     * His gravity beams, fired into the rock ahead of him (the test's pocket is deep underground): they bore through,
     * and every block 12 round where they strike is vaporized, along with what's caught there.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_beam", timeoutTicks = 400)
    public static void kingGhidorahsGravityBeamVaporizesWhereItStrikes(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ServerLevel level = helper.getLevel();
        Vec3 aim = ghidorah.locator(new Vec3(0.0, 24.0, 60.0));
        BlockPos at = BlockPos.containing(aim);
        level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        // (his beams strike the first thing in their way, and this is deep underground: a way for them through the rock)
        for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
            Vec3 mouth = ghidorah.beamMouth(head);
            double length = mouth.distanceTo(aim);
            for (double d = 0.0; d < length - 5.0; d += 2.0) {
                BlockPos middle = BlockPos.containing(mouth.lerp(aim, d / length));
                for (BlockPos p : BlockPos.betweenClosed(middle.offset(-3, -3, -3), middle.offset(3, 3, 3))) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        }
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(Vec3.atBottomCenterOf(at));
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        long[] from = {-1};
        // (what's there as his beams fire: the strike is out beyond the test's own ground, where the tests running
        // alongside it may put up their own blocks after his beams have been)
        java.util.Map<BlockPos, BlockState> there = new java.util.HashMap<>();
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, ghidorah, pig)) {
                    return;
                }
                from[0] = helper.getTick();
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -8, -8), at.offset(8, 8, 8))) {
                    BlockState state = level.getBlockState(p);
                    if (p.distSqr(at) <= 8 * 8 && !state.isAir() && state.getFluidState().isEmpty()
                            && state.getDestroySpeed(level, p) >= 0.0F) {
                        there.put(p.immutable(), state);
                    }
                }
                ghidorah.startBeam(aim);
            }
            if (helper.getTick() != from[0] + KingGhidorahEntity.Head.LEFT.fireAt + 10) {
                return;
            }
            helper.assertTrue(ghidorah.isFiring(KingGhidorahEntity.Head.MIDDLE), "his middle head should be firing");
            helper.assertTrue(!pig.isAlive(), "the pig where his beams strike should be gone");
            helper.assertTrue(ghidorah.beamLightCount() > 0, "his beams should light up the air about them");
            helper.assertTrue(ghidorah.trailBlasts() > 0, "his gravity beams should leave a trail of explosions where they strike");
            int solid = 0;
            for (java.util.Map.Entry<BlockPos, BlockState> e : there.entrySet()) {
                if (level.getBlockState(e.getKey()) == e.getValue()) {
                    solid++;
                }
            }
            helper.assertTrue(there.size() >= 26, "the stone round where his beams strike should be there as they fire, "
                    + there.size() + " blocks");
            helper.assertTrue(solid == 0, solid + " of the " + there.size() + " breakable blocks within 8 of where his beams strike are still there");
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            remove(ghidorah, pig);
            int lights = 0;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-12, -12, -12), at.offset(12, 12, 12))) {
                if (level.getBlockState(p).is(Blocks.LIGHT)) {
                    lights++;
                }
            }
            helper.assertTrue(lights == 0, "his beams' light should go with him, " + lights + " left");
            helper.succeed();
        });
    }

    /** His gravity beams never go out behind him: he's round to what's behind him by the time they fire, and it come in under his chins, they still go ahead of him. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_beams_ahead", timeoutTicks = 120)
    public static void kingGhidorahNeverFiresBehindHim(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        float was = ghidorah.yBodyRot;
        Vec3 behind = ghidorah.locator(new Vec3(5.0, 10.0, -60.0));
        ghidorah.startBeam(behind);
        int[] fired = {0};
        helper.onEachTick(() -> {
            if (!ghidorah.isFiring(KingGhidorahEntity.Head.MIDDLE)) {
                return;
            }
            Vec3 forward = Vec3.directionFromRotation(0.0F, ghidorah.yBodyRot);
            if (++fired[0] == 1) {
                helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(ghidorah.yBodyRot - was)) > 120.0F, "round to it as he fires, from " + was + " to " + ghidorah.yBodyRot);
            }
            for (Vec3 aim : new Vec3[] {ghidorah.getAim(), ghidorah.position(), ghidorah.locator(new Vec3(30.0, 0.0, -40.0)), ghidorah.locator(new Vec3(0.0, 0.0, 45.0))}) {
                for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                    Vec3 mouth = ghidorah.beamMouth(head);
                    double on = ghidorah.beamEnd(head, mouth, aim).subtract(mouth).dot(forward);
                    helper.assertTrue(on > -2.0, head + "'s beam at " + aim + " goes " + on + " ahead of its mouth");
                }
            }
            if (fired[0] == 5) {
                remove(ghidorah);
                helper.succeed();
            }
        });
    }

    /** His lift: his beams seize a pig and haul it high into the air (it falls when they let go). */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_lift", timeoutTicks = 260)
    public static void kingGhidorahsLiftHaulsItsTargetUp(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ServerLevel level = helper.getLevel();
        Vec3 spot = ghidorah.locator(new Vec3(0.0, 1.0, 50.0));
        BlockPos base = BlockPos.containing(spot);
        level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, true);
        // a shaft of air above it for it to rise up
        BlockPos.betweenClosed(base.offset(-3, 0, -3), base.offset(3, 45, 3)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 2);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(Vec3.atBottomCenterOf(base));
        pig.setInvulnerable(true);
        level.addFreshEntity(pig);   // (with its AI: a mob without any doesn't move at all, lifted or not)
        double startY = pig.getY();
        double[] highest = {startY};
        long[] from = {-1};
        helper.onEachTick(() -> {
            highest[0] = Math.max(highest[0], pig.getY());
            if (from[0] < 0) {
                if (!findable(helper, ghidorah, pig)) {
                    return;
                }
                from[0] = helper.getTick();
                ghidorah.startLift(pig);
            }
            if (helper.getTick() == from[0] + KingGhidorahEntity.BEAM_END_AT) {
                helper.assertTrue(highest[0] - startY > 20.0, "the pig should have been hauled high up, " + (highest[0] - startY) + " blocks");
                level.setChunkForced(base.getX() >> 4, base.getZ() >> 4, false);
                remove(ghidorah, pig);
                helper.succeed();
            }
        });
    }

    /** His grab: he takes off, seizes a pig in his talons, carries it up, and dives, slamming it into the ground. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_grab", timeoutTicks = 600)
    public static void kingGhidorahGrabsCarriesAndSlams(GameTestHelper helper) {
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ghidorah.setNoAi(false);
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 4 + 30, release);
        pig.setInvulnerable(false);
        // (the ground he flies over, up to 80 blocks on past the pig, kept ticking: carrying it up and diving he flies on
        // ahead, and in a chunk that isn't ticking he'd hang there, mid-flight; so he only goes for it once they all are,
        // a newly loaded one taking a while; the columns either side too: he stands within a block of the next one, and
        // flies a hair to one side or the other)
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 0));
        List<ChunkPos> path = new ArrayList<>();
        for (int z = base.getZ() - 16; z <= base.getZ() + 4 + 30 + 80; z += 16) {
            for (int side = -1; side <= 1; side++) {
                int cx = (base.getX() >> 4) + side;
                int cz = z >> 4;
                level.setChunkForced(cx, cz, true);
                release.add(() -> level.setChunkForced(cx, cz, false));
                path.add(new ChunkPos(cx, cz));
            }
        }
        boolean[] carried = {false};
        boolean[] flew = {false};
        boolean[] started = {false};
        boolean[] slammed = {false};
        boolean[] landed = {false};
        boolean[] letGo = {false};
        helper.onEachTick(() -> {
            if (!started[0] && findable(helper, ghidorah, pig)
                    && ChunkWaits.notTicking(level, path.stream().map(c -> c.getMiddleBlockPosition(base.getY())).toList()).isEmpty()) {
                started[0] = true;
                ghidorah.startGrab(pig);
            }
            carried[0] |= pig.getVehicle() == ghidorah;
            flew[0] |= ghidorah.isFlying();
            slammed[0] |= ghidorah.hasSlammed();
            if (slammed[0] && !landed[0] && !ghidorah.isFlying() && ghidorah.getAction() == KingGhidorahEntity.ACTION_NONE) {
                landed[0] = true;
                letGo[0] = !pig.isAlive() || pig.getVehicle() == null;
                ghidorah.setNoAi(true);     // (once is enough)
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0], "the pig can't be found yet, or the ground he'd fly over isn't all ticking yet");
            helper.assertTrue(flew[0], "he should have taken off");
            helper.assertTrue(carried[0], "he should have seized the pig in his talons");
            helper.assertTrue(slammed[0], "he should have dived and slammed it down (flying " + ghidorah.isFlying() + ", action "
                    + ghidorah.getAction() + ", at " + ghidorah.position() + ")");
            helper.assertTrue(landed[0], "he should have landed (" + ghidorah.flightState() + ")");
            helper.assertTrue(letGo[0], "he should have let it go");
            remove(ghidorah, pig);
            release.forEach(Runnable::run);
        });
    }

    /**
     * Godzilla Minus Zero and King Ghidorah's blows on each other (Rivals): an attack takes a twentieth of the other's
     * health, and lands once however often it touches him; the heavy ones (Minus Zero's atomic breath, a beam at a time;
     * King Ghidorah's gravity beams, lift and slam) four times that; the heat round Minus Zero as he charges, nothing.
     */
    @GameTest(template = FLOOR, batch = "gmo_rivals_blows", timeoutTicks = 40)
    public static void minusZeroAndKingGhidorahTakeShares(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        GodzillaMinusZeroEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, floorY(helper) + 1, 4);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        ServerLevel level = helper.getLevel();
        float share = ghidorah.getMaxHealth() / 20.0F;
        float zeroShare = zero.getMaxHealth() / 20.0F;
        helper.assertTrue(Math.abs(ghidorah.getMaxHealth() - zero.getMaxHealth()) < 1.0F, "they should have the same health");

        // a blow of Minus Zero's: a twentieth; the same attack touching him again: nothing more
        float before = ghidorah.getHealth();
        ghidorah.hurt(level.damageSources().mobAttack(zero), 5.0F);
        helper.assertTrue(Math.abs(before - ghidorah.getHealth() - share) < 1.0F, "his blow should take a twentieth, took " + (before - ghidorah.getHealth()));
        before = ghidorah.getHealth();
        ghidorah.hurt(level.damageSources().mobAttack(zero), 5.0F);
        helper.assertTrue(ghidorah.getHealth() == before, "the same attack shouldn't land twice");
        // the heat round him as he charges: nothing
        zero.startCharging();
        ghidorah.hurt(ModDamageTypes.source(level, ModDamageTypes.RADIATION, zero), 50.0F);
        helper.assertTrue(ghidorah.getHealth() == before, "the heat of his charge shouldn't hurt King Ghidorah");
        // his atomic breath (its beam, as it burns on him, and its blast): four times a twentieth, once
        DamageSource breath = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, zero);
        Blasts.nuclearHit(ghidorah, breath, false);
        helper.assertTrue(Math.abs(before - ghidorah.getHealth() - 4.0F * share) < 1.0F, "his breath should take a fifth, took " + (before - ghidorah.getHealth()));
        before = ghidorah.getHealth();
        Blasts.nuclearHit(ghidorah, breath, false);
        helper.assertTrue(ghidorah.getHealth() == before, "his beam burning on should take nothing more");

        // King Ghidorah's bite: a twentieth of Minus Zero's
        float zBefore = zero.getHealth();
        ghidorah.startBite(KingGhidorahEntity.Head.MIDDLE);
        zero.hurt(level.damageSources().mobAttack(ghidorah), 5.0F);
        helper.assertTrue(Math.abs(zBefore - zero.getHealth() - zeroShare) < 1.0F, "his bite should take a twentieth, took " + (zBefore - zero.getHealth()));
        // his gravity beam: a fifth, once however many times it zaps him
        zBefore = zero.getHealth();
        ghidorah.startBeam(zero.position());
        zero.hurt(level.damageSources().indirectMagic(ghidorah, ghidorah), 2000.0F);
        helper.assertTrue(Math.abs(zBefore - zero.getHealth() - 4.0F * zeroShare) < 1.0F, "his beam should take a fifth, took " + (zBefore - zero.getHealth()));
        zBefore = zero.getHealth();
        zero.hurt(level.damageSources().indirectMagic(ghidorah, ghidorah), 2000.0F);
        helper.assertTrue(zero.getHealth() == zBefore, "his beam zapping again shouldn't land again");
        // a new attack of his lands anew: his stomp, a twentieth
        ghidorah.startStomp();
        zero.hurt(level.damageSources().mobAttack(ghidorah), 5.0F);
        helper.assertTrue(Math.abs(zBefore - zero.getHealth() - zeroShare) < 1.0F, "his stomp should take a twentieth, took " + (zBefore - zero.getHealth()));
        remove(ghidorah, zero);
        helper.succeed();
    }

    /**
     * Near each other, Godzilla Minus Zero and King Ghidorah go for each other before anything else (a zombie right at
     * Minus Zero's feet included); Minus Zero, seeing him, roars, and charges his breath the moment the roar is over.
     */
    @GameTest(template = FLOOR, batch = "gmo_rivals_target", timeoutTicks = 900)
    public static void minusZeroAndKingGhidorahGoForEachOther(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        ServerLevel level = helper.getLevel();
        GodzillaMinusZeroEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, floorY(helper) + 1, 4);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 4, floorY(helper) + 1, 6);
        zombie.setNoAi(true);
        zombie.setInvulnerable(true);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        // (up on open ground of their own: in the rock round the test, different every time, he isn't sure of his footing)
        BlockPos base = ShinseiMaruGameTests.base(helper);
        Runnable let = ShinseiMaruGameTests.keep(helper, 5);
        java.util.function.Consumer<Block> lay = block -> BlockPos.betweenClosed(base.offset(-24, 0, -24), base.offset(24, 0, 69))
                .forEach(p -> level.setBlock(p, block.defaultBlockState(), 2));
        lay.accept(Blocks.BEDROCK);
        MobGriefing.whenOver(helper, () -> {
            remove(ghidorah, zero, zombie);
            lay.accept(Blocks.AIR);
            let.run();
        });
        zero.moveTo(Vec3.atBottomCenterOf(base.above()));
        zombie.moveTo(zero.position().add(0.0, 0.0, 2.0));
        Vec3 off = zero.position().add(0.0, 0.0, 45.0);
        ghidorah.moveTo(off.x, zero.getY(), off.z, 180.0F, 0.0F);
        ghidorah.setWalkFloorY(Integer.MIN_VALUE);
        boolean[] started = {false};
        int[] roarEnded = {-1};
        int[] charged = {-1};
        boolean[] roared = {false};
        String[] then = {""};
        helper.onEachTick(() -> {
            if (!started[0]) {
                // (once both can be found where they stand: Ghidorah's chunk only just loaded)
                if (!findable(helper, zero, ghidorah, zombie)) {
                    return;
                }
                started[0] = true;
                zero.setNoAi(false);
                ghidorah.setNoAi(false);
            }
            if (ghidorah.getTarget() == zero && !ghidorah.isNoAi()) {
                // (he's found him: he stays after him, but goes no further, so he doesn't seize him before his charge)
                ghidorah.setNoAi(true);
            }
            boolean roaring = zero.isRoaring();
            roared[0] |= roaring;
            if (roared[0] && !roaring && roarEnded[0] < 0) {
                roarEnded[0] = (int) helper.getTick();
                then[0] = "on the ground " + zero.onGround() + ", moving " + zero.getDeltaMovement() + ", at " + zero.position();
            }
            if (charged[0] < 0 && zero.getChargeTicks() >= 0) {
                charged[0] = (int) helper.getTick();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0], "waiting for them to be found");
            helper.assertTrue(zero.getTarget() == ghidorah, "Minus Zero should be after King Ghidorah, not " + zero.getTarget());
            helper.assertTrue(ghidorah.getTarget() == zero, "King Ghidorah should be after Minus Zero, not " + ghidorah.getTarget());
            helper.assertTrue(roared[0], "Minus Zero should have roared at the sight of him");
            helper.assertTrue(charged[0] >= 0, "Minus Zero should be charging his breath after his roar");
            helper.assertTrue(charged[0] - roarEnded[0] <= 3, "his charge should follow his roar at once: " + (charged[0] - roarEnded[0]) + " ticks after (" + then[0] + ")");
        });
    }

    /**
     * Godzilla Minus Zero's dorsal plates: his first charge is his middle row (down the middle of his back from his
     * shoulders, and all his tail's, the plates either side of each of its own, on bones of their own at its place,
     * T12_side ..., with it), up for his first beam and down for his second; his second charge is the two rows either
     * side of it on his back (a V from his hips to his neck), down for his first beam and up for his second.
     */
    @GameTest(template = FLOOR, batch = "gmo_minus_zero_plates", timeoutTicks = 20)
    public static void minusZerosFirstChargeIsHisMiddleRowHisSecondHisSideRows(GameTestHelper helper) {
        com.google.gson.JsonObject geo = resourceJson("/assets/godzillaminusone/geo/entity/godzilla_minus_zero.geo.json");
        java.util.Map<String, com.google.gson.JsonObject> bones = new java.util.HashMap<>();
        for (com.google.gson.JsonElement b : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            bones.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        }
        String[] flanked = {"T12", "T15", "T16", "T17", "T18", "T19", "T20", "T21", "T22"};
        for (String plate : flanked) {
            com.google.gson.JsonObject side = bones.get(plate + "_side");
            helper.assertTrue(side != null && side.getAsJsonArray("cubes").size() >= 4, plate + "_side should hold the plates either side of " + plate);
            helper.assertTrue(side.get("parent").equals(bones.get(plate).get("parent")) && side.get("pivot").equals(bones.get(plate).get("pivot")),
                    plate + "_side should sit where " + plate + " does");
        }
        com.google.gson.JsonObject charge = resourceJson("/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json")
                .getAsJsonObject("animations").getAsJsonObject("animation.gojira.charge_zero").getAsJsonObject("bones");
        double first = GodzillaEntity.BEAM_START_TICK / 20.0 - 0.3;           // (his first beam about to fire)
        double second = 14.9167 + (GodzillaEntity.SURGE_TICK - GodzillaEntity.BEAM_START_TICK) / 20.0 - 0.1;   // (his second)
        java.util.List<String> middle = new java.util.ArrayList<>(java.util.List.of("T", "T4", "T7", "T13", "T14"));
        for (String plate : flanked) {
            middle.add(plate);
            middle.add(plate + "_side");
        }
        for (String plate : middle) {
            double up = positionY(charge.getAsJsonObject(plate), first);
            double after = positionY(charge.getAsJsonObject(plate), second);
            helper.assertTrue(up > 2.0 && after == 0.0, plate + " (his middle row) should be up for his first beam (" + up
                    + ") and down for his second (" + after + ")");
        }
        for (String plate : new String[] {"T2", "T3", "T5", "T6", "T8", "T9", "T10", "T11"}) {
            double before = positionY(charge.getAsJsonObject(plate), first);
            double up = positionY(charge.getAsJsonObject(plate), second);
            helper.assertTrue(before == 0.0 && up > 2.0, plate + " (his side rows) should be down for his first beam (" + before
                    + ") and up for his second (" + up + ")");
        }
        helper.succeed();
    }

    /**
     * Godzilla Minus Zero held up by King Ghidorah, in his talons or hauled up by his lift's beams, struggles (his
     * animation.gojira.lifted, a loop: a suspended, backward-arched struggle); let go, he doesn't.
     */
    @GameTest(template = FLOOR, batch = "gmo_zero_held_aloft", timeoutTicks = 500)
    public static void minusZeroStrugglesHeldUpByKingGhidorah(GameTestHelper helper) {
        com.google.gson.JsonObject lifted = resourceJson("/assets/godzillaminusone/animations/entity/godzilla_minus_zero.animation.json")
                .getAsJsonObject("animations").getAsJsonObject("animation.gojira.lifted");
        helper.assertTrue(lifted != null && lifted.get("loop").getAsBoolean(), "Minus Zero should have his struggle, looping");
        com.google.gson.JsonObject bones = lifted.getAsJsonObject("bones");
        for (String bone : new String[] {"Body", "Head", "Jew", "Right_arm", "Left_arm", "Leg", "Leg2", "bone11"}) {
            helper.assertTrue(bones.has(bone), "his struggle should move " + bone);
        }
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        int lift = 4 + KingGhidorahEntity.Head.MIDDLE.fireAt + 4;
        int dropped = 4 + KingGhidorahEntity.BEAM_END_AT + 8;
        long[] from = {-1L};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, zero, ghidorah)) {
                    return;
                }
                from[0] = helper.getTick();
                helper.assertFalse(zero.isHeldAloft(), "on the ground, nothing has him");
                helper.assertTrue(zero.startRiding(ghidorah, true), "King Ghidorah's talons should take him");
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == 2) {
                helper.assertTrue(zero.getVehicle() == ghidorah && zero.isHeldAloft(), "in King Ghidorah's talons, he's held up");
                zero.stopRiding();
            } else if (t == 4) {
                helper.assertFalse(zero.isHeldAloft(), "let go, nothing has him");
                ghidorah.startLift(zero);
            } else if (t == lift) {
                helper.assertTrue(zero.isHeldAloft(), "hauled up by King Ghidorah's lift, he's held up");
            } else if (t == dropped) {
                helper.assertFalse(zero.isHeldAloft(), "dropped from the lift, nothing has him");
                remove(ghidorah, zero);
                helper.succeed();
            }
        });
    }

    /** A bone's position channel's y at a time (the last keyframe at or before it). */
    private static double positionY(com.google.gson.JsonObject bone, double time) {
        double y = 0.0;
        double at = -1.0;
        for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : bone.getAsJsonObject("position").entrySet()) {
            double t = Double.parseDouble(e.getKey());
            if (t <= time && t > at) {
                at = t;
                com.google.gson.JsonElement v = e.getValue();
                com.google.gson.JsonArray a = v.isJsonArray() ? v.getAsJsonArray() : v.getAsJsonObject().getAsJsonArray("post");
                y = a.get(1).getAsDouble();
            }
        }
        return y;
    }

    /** His health low, he flies off away from what he's fighting (retreats on), or fights on (retreats off). */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_retreat", timeoutTicks = 200)
    public static void kingGhidorahRetreatsWhenHisHealthRunsLow(GameTestHelper helper) {
        boolean was = Config.GHIDORAH_RETREATS.get();
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        ghidorah.setNoAi(false);
        List<Runnable> release = new ArrayList<>();
        Pig pig = cellPig(helper, 4 + 120, release);
        pig.setInvulnerable(true);
        ghidorah.setHealth(ghidorah.getMaxHealth() * 0.1F);
        Config.GHIDORAH_RETREATS.set(false);
        ghidorah.setTarget(pig);
        helper.runAtTickTime(10, () -> {
            helper.assertTrue(ghidorah.getAction() != KingGhidorahEntity.ACTION_RETREAT, "with retreats off he should fight on");
            Config.GHIDORAH_RETREATS.set(true);
        });
        // (once his roar at finding it is over: he flies off as soon as he's free to)
        helper.succeedWhen(() -> {
            helper.assertTrue(ghidorah.getAction() == KingGhidorahEntity.ACTION_RETREAT && ghidorah.isFlying(),
                    "with his health low he should be flying off, action " + ghidorah.getAction());
            Config.GHIDORAH_RETREATS.set(was);
            remove(ghidorah, pig);
            release.forEach(Runnable::run);
        });
    }

    /** Godzilla Minus Zero for the rival tests: on his feet, no AI (each test turns on what it needs). */
    private static GodzillaMinusZeroEntity spawnZero(GameTestHelper helper) {
        removeLeftoverGodzillas(helper);
        GodzillaMinusZeroEntity zero = helper.spawn(ModEntities.GODZILLA_MINUS_ZERO.get(), 4, floorY(helper) + 1, 4);
        keepTicking(helper, zero);
        zero.skipIntro();
        zero.setNoAi(true);
        zero.setWalkFloorY(Integer.MIN_VALUE);
        return zero;
    }

    /** Seized in King Ghidorah's talons (carried off by him), Minus Zero's breath is over before it fires. */
    @GameTest(template = FLOOR, batch = "gmo_grab_cancels_breath", timeoutTicks = 40)
    public static void kingGhidorahSeizingMinusZeroCancelsHisBreath(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        zero.startCharging();
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(zero.isBreathCharging(), "he should be charging his breath, at " + zero.getChargeTicks());
            helper.assertTrue(zero.startRiding(ghidorah, true), "King Ghidorah should have him in his talons");
        });
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(zero.getChargeTicks() < 0 && zero.getChargeState() == GodzillaEntity.CHARGE_NONE,
                    "carried off, his breath should be over, at " + zero.getChargeTicks() + " state " + zero.getChargeState());
            zero.stopRiding();
            remove(ghidorah, zero);
            helper.succeed();
        });
    }

    /** King Ghidorah flying off (his retreat), Minus Zero keeps after him: nothing else becomes his target till it's over. */
    @GameTest(template = FLOOR, batch = "gmo_zero_follows_retreat", timeoutTicks = 20)
    public static void minusZeroFollowsKingGhidorahsRetreat(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, 4, floorY(helper) + 1, 7);
        zombie.setNoAi(true);
        zombie.setInvulnerable(true);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        helper.runAtTickTime(1, () -> {
            zero.setNoAi(false);
            zero.setTarget(ghidorah);
            ghidorah.startRetreat(zero.position());
            helper.assertTrue(ghidorah.isRetreating(), "King Ghidorah should be retreating");
            zero.setTarget(zombie);
            helper.assertTrue(zero.getTarget() == ghidorah, "he should keep after King Ghidorah, not " + zero.getTarget());
            zero.setTarget(null);
            helper.assertTrue(zero.getTarget() == ghidorah, "he shouldn't lose King Ghidorah as he flies off");
            ghidorah.discard();
            zero.setTarget(zombie);
            helper.assertTrue(zero.getTarget() == zombie, "with King Ghidorah gone, he should be free to go after something else");
            zero.setTarget(null);
            zero.setNoAi(true);
            remove(zero, zombie);
            helper.succeed();
        });
    }

    /** Minus Zero charging his breath, King Ghidorah holds where he is, facing him, and waits for it (he attacks nothing). */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_waits", timeoutTicks = 400)
    public static void kingGhidorahWaitsThroughMinusZerosCharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Vec3 off = zero.position().add(0.0, 0.0, 45.0);
        BlockPos at = BlockPos.containing(off);
        level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        ghidorah.moveTo(off.x, zero.getY(), off.z, 180.0F, 0.0F);
        Vec3[] from = {null};
        long[] since = {-1L};
        int[] attacked = {-1};
        helper.onEachTick(() -> {
            if (from[0] == null) {
                if (!findable(helper, zero, ghidorah)) {
                    return; // (King Ghidorah's chunk, 45 blocks off, can take a while to be up and running)
                }
                from[0] = ghidorah.position();
                since[0] = helper.getTick();
                zero.startCharging();
                ghidorah.setNoAi(false);
                ghidorah.setTarget(zero);
            }
            int action = ghidorah.getAction();
            if (action != KingGhidorahEntity.ACTION_NONE && action != KingGhidorahEntity.ACTION_ROAR && attacked[0] < 0) {
                attacked[0] = action;
            }
            if (helper.getTick() != since[0] + 80) {
                return;
            }
            helper.assertTrue(zero.isBreathCharging(), "Minus Zero should still be charging, at " + zero.getChargeTicks());
            double moved = ghidorah.position().subtract(from[0]).horizontalDistance();
            helper.assertTrue(moved < 1.5, "King Ghidorah should hold where he is while Minus Zero charges, moved " + moved);
            helper.assertTrue(attacked[0] < 0, "King Ghidorah should wait, not attack (action " + attacked[0] + ")");
            helper.assertTrue(ghidorah.getTarget() == zero, "he should still be after Minus Zero, not " + ghidorah.getTarget());
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            ghidorah.setNoAi(true);
            remove(ghidorah, zero);
            helper.succeed();
        });
    }

    /**
     * King Ghidorah's ditches (coming down out of the sky, and the hole he climbs out of at his entrance): flat-bottomed
     * and as deep as they're dug in the middle, shallower up their sides to the ground at their edge (so he walks up out
     * of them), their floor ground still; a column of water is left as it is. (Small, for the test floor.) Also: the
     * sizes he digs them, and where his feet come down as he walks.
     */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_ditch", timeoutTicks = 20)
    public static void kingGhidorahsDitches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = floorY(helper);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                for (int y = floor + 1; y <= floor + 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
                }
            }
        }
        helper.setBlock(new BlockPos(6, floor + 4, 4), Blocks.WATER.defaultBlockState());
        Vec3 center = helper.absoluteVec(new Vec3(4.5, floor + 5, 4.5));
        int removed = Destruction.ditch(level, null, center, 1.5, 3.5, 3, 2);
        helper.assertTrue(removed > 0, "the ditch should have been dug");
        for (int y = floor + 2; y <= floor + 4; y++) {
            helper.assertTrue(helper.getBlockState(new BlockPos(4, y, 4)).isAir(), "its middle should be dug 3 deep: not at " + (y - floor));
        }
        helper.assertFalse(helper.getBlockState(new BlockPos(4, floor + 1, 4)).isAir(), "its floor should be ground");
        helper.assertFalse(helper.getBlockState(new BlockPos(4, floor + 3, 7)).isAir(), "its side should be shallower");
        helper.assertTrue(helper.getBlockState(new BlockPos(4, floor + 4, 8)).is(Blocks.STONE), "beyond its edge the ground should be as it was");
        helper.assertTrue(helper.getBlockState(new BlockPos(6, floor + 4, 4)).is(Blocks.WATER)
                && helper.getBlockState(new BlockPos(6, floor + 3, 4)).is(Blocks.STONE), "the water's column should be left");
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                for (int y = floor + 1; y <= floor + 7; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // his own: wide and deep enough to sink his hitbox in (its floor out past his corners), sloping gently enough to walk out of
        double halfDiagonal = ModEntities.KING_GHIDORAH.get().getWidth() / 2.0 * Math.sqrt(2.0);
        helper.assertTrue(KingGhidorahEntity.LANDING_DITCH_FLOOR > halfDiagonal && KingGhidorahEntity.ENTRANCE_HOLE_FLOOR > halfDiagonal,
                "his ditches' floors should be wider than his hitbox");
        // (steepest halfway up its side, at its narrowest: 1.5 times its depth over its side's width; its edge is ragged, 10%)
        double hole = 1.5 * KingGhidorahEntity.ENTRANCE_HOLE_DEPTH / (KingGhidorahEntity.ENTRANCE_HOLE_RADIUS * 0.9 - KingGhidorahEntity.ENTRANCE_HOLE_FLOOR);
        double ditch = 1.5 * KingGhidorahEntity.LANDING_DITCH_DEPTH / (KingGhidorahEntity.LANDING_DITCH_RADIUS * 0.9 - KingGhidorahEntity.LANDING_DITCH_FLOOR);
        helper.assertTrue(hole < 1.0 && ditch < 1.0, "his ditches should slope gently enough to walk out of: " + hole + ", " + ditch + " a block");
        KingGhidorahEntity g = spawnGhidorah(helper);
        Vec3 left = g.localOf(g.walkFoot(-1.0));
        Vec3 right = g.localOf(g.walkFoot(1.0));
        helper.assertTrue(left.x < -5.0 && right.x > 5.0 && Math.abs(left.x + right.x) < 0.01 && right.z > 3.0,
                "his feet should come down either side of him, ahead of his middle: " + left + ", " + right);
        int[] down = KingGhidorahEntity.WALK_TOUCHDOWNS;
        helper.assertTrue(down.length == 2 && down[1] - down[0] == KingGhidorahEntity.WALK_TICKS / 2
                        && down[0] - KingGhidorahEntity.WALK_FOOTFALLS[0] == down[1] - KingGhidorahEntity.WALK_FOOTFALLS[1],
                "a footprint for each footstep, half a stride apart");
        remove(g);
        helper.succeed();
    }

    /**
     * Godzilla Minus One brought down by King Ghidorah (his blows take their share of his health, Rivals.foes): he
     * gets up again, the once (after GHIDORAH_DOWNED_TICKS: shortened here); brought down by him again, he's dead.
     */
    @GameTest(template = FLOOR, batch = "gmo_one_downed_by_ghidorah", timeoutTicks = 1000)
    public static void minusOneDownedByKingGhidorahGetsUpOnceThenDies(GameTestHelper helper) {
        GodzillaEntity one = spawnActiveGodzilla(helper);
        one.setNoAi(true);
        one.setDownedTicks(20);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        one.setHealth(1.0F);
        Rivals.forget(one);
        helper.assertTrue(one.hurt(ghidorah.damageSources().mobAttack(ghidorah), 5.0F), "King Ghidorah's blow should land on Minus One");
        helper.assertTrue(one.getPhase() == GodzillaEntity.Phase.COLLAPSING && one.getDefeat() == GodzillaEntity.Defeat.RECOVER
                && one.ghidorahDowns() == 1, "brought down by him the first time, he should be going to get up again: "
                + one.getPhase() + " / " + one.getDefeat() + " / " + one.ghidorahDowns());
        boolean[] again = {false};
        helper.onEachTick(() -> {
            if (!again[0] && one.getPhase() == GodzillaEntity.Phase.ACTIVE) {
                again[0] = true;
                helper.assertTrue(one.getHealth() == one.getMaxHealth(), "up again, he should have all his health back");
                one.setHealth(1.0F);
                Rivals.forget(one);
                one.hurt(ghidorah.damageSources().mobAttack(ghidorah), 5.0F);
                helper.assertTrue(one.getPhase() == GodzillaEntity.Phase.COLLAPSING && one.getDefeat() == GodzillaEntity.Defeat.FALL
                        && one.ghidorahDowns() == 2, "brought down by him again, he should be falling for good: "
                        + one.getPhase() + " / " + one.getDefeat());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(again[0], "waiting for him to get up again");
            helper.assertTrue(!one.isAlive(), "the second time, he should be dead");
            remove(ghidorah, one);
        });
    }

    /** Godzilla Minus Zero never fires his breath at a Shinden: charging, his target turned to one, he stops. */
    @GameTest(template = FLOOR, batch = "gmo_zero_no_breath_at_planes", timeoutTicks = 40)
    public static void minusZeroNeverBreathesAtAShinden(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, zero.position().add(0.0, 4.0, 40.0), pilot);
        plane.setNoAi(true);
        plane.setNoGravity(true);
        zero.startCharging();
        zero.setTarget(plane);
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(zero.getChargeTicks() < 0 && zero.getChargeState() == GodzillaEntity.CHARGE_NONE,
                    "Minus Zero should never breathe at a Shinden, charge at " + zero.getChargeTicks());
            pilot.stopRiding();
            remove(zero, plane);
            helper.succeed();
        });
    }

    /** A Shinden up in the air: King Ghidorah takes off and flies after it. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_pursues_plane", timeoutTicks = 300)
    public static void kingGhidorahFliesAfterAShindenInTheAir(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 8, 20);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(4.5, floor + 14, 4.5)), pilot);
        plane.setNoAi(true);
        plane.setNoGravity(true);
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0] && findable(helper, ghidorah, plane)) {
                started[0] = true;
                helper.assertTrue(KingGhidorahEntity.airbornePlane(plane) != null, "the plane should count as up in the air");
                ghidorah.setNoAi(false);
                ghidorah.setTarget(plane);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0], "waiting for them to be found");
            helper.assertTrue(ghidorah.isPursuing() && ghidorah.isFlying(), "he should be flying after the plane, action " + ghidorah.getAction());
            ghidorah.setNoAi(true);
            pilot.stopRiding();
            remove(ghidorah, plane);
            release.run();
        });
    }

    /** Flying after a Shinden, King Ghidorah leaves it for Godzilla Minus Zero near him: comes down, after him. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_plane_or_zero", timeoutTicks = 300)
    public static void kingGhidorahLeavesThePlaneForMinusZero(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 8, 20);
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(4.5, floor + 14, 4.5)), pilot);
        plane.setNoAi(true);
        plane.setNoGravity(true);
        boolean[] started = {false};
        boolean[] pursued = {false};
        helper.onEachTick(() -> {
            if (!started[0] && findable(helper, ghidorah, plane, zero)) {
                started[0] = true;
                ghidorah.setNoAi(false);
                ghidorah.startPursuit(plane);
            }
            pursued[0] |= ghidorah.isPursuing();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(started[0] && pursued[0], "waiting for him to fly after the plane");
            helper.assertTrue(ghidorah.getTarget() == zero, "he should be after Minus Zero, not " + ghidorah.getTarget());
            helper.assertTrue(!ghidorah.isPursuing() && !ghidorah.isFlying(), "he should have left the plane and come down");
            ghidorah.setNoAi(true);
            pilot.stopRiding();
            remove(ghidorah, zero, plane);
            release.run();
        });
    }

    /** Godzilla Minus Zero brought down by King Ghidorah the first time lies there to get up again (not gone for good). */
    @GameTest(template = FLOOR, batch = "gmo_zero_downed_by_ghidorah", timeoutTicks = 20)
    public static void minusZeroDownedByKingGhidorahGetsUpAgainOnce(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        zero.setHealth(1.0F);
        Rivals.forget(zero);
        helper.assertTrue(zero.hurt(ghidorah.damageSources().mobAttack(ghidorah), 5.0F), "King Ghidorah's blow should land on Minus Zero");
        helper.assertTrue(zero.getPhase() == GodzillaEntity.Phase.COLLAPSING && zero.getDefeat() == GodzillaEntity.Defeat.RECOVER,
                "brought down by him the first time, Minus Zero should lie there to get up again, was " + zero.getDefeat());
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(zero.isAlive() && !zero.isRemoved(), "he should be lying there, not gone");
            remove(ghidorah, zero);
            helper.succeed();
        });
    }

    /**
     * A Godzilla's breath at a King Ghidorah is had the once: when they first face off. Once he's fired it, he doesn't
     * again (a charge at him stops before the beam): they just fight. One that hasn't charges on, as he does at another.
     */
    @GameTest(template = FLOOR, batch = "gmo_one_breath_at_ghidorah", timeoutTicks = 40)
    public static void godzillaBreathesAtKingGhidorahOnlyOnce(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        helper.assertFalse(zero.breathedAt(ghidorah), "a new Minus Zero hasn't breathed at him yet");
        zero.setTarget(ghidorah);
        zero.startCharging();
        helper.runAtTickTime(4, () -> {
            helper.assertTrue(zero.isBreathCharging(), "the first time, he should be charging at him, at " + zero.getChargeTicks());
            // (as if that breath had been fired: saved and loaded with it)
            CompoundTag tag = zero.saveWithoutId(new CompoundTag());
            net.minecraft.nbt.ListTag breathed = new net.minecraft.nbt.ListTag();
            breathed.add(net.minecraft.nbt.NbtUtils.createUUID(ghidorah.getUUID()));
            tag.put("BreathedAt", breathed);
            zero.load(tag);
            zero.cancelBreath();
            zero.setTarget(ghidorah);
            zero.startCharging();
        });
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(zero.breathedAt(ghidorah) && !zero.breathedAt(zero), "it should be kept with him, and be that one's");
            helper.assertTrue(zero.getChargeTicks() < 0, "having breathed at him once, he shouldn't again, at " + zero.getChargeTicks());
            remove(ghidorah, zero);
            helper.succeed();
        });
    }

    /**
     * The models are the game's own geo.json files (GeckoLib reads no other kind: a jar with Blockbench projects in their
     * place can't find them and crashes), and they carry the mod owner's own Blockbench edits (tools/owner_edits):
     * Minus Zero's tilted jaw (his plates remodelled since: 0.2.0's dorsal fins), King Ghidorah without his knee spurs
     * (nothing sticking out from his knees).
     */
    @GameTest(template = FLOOR, batch = "gmo_owner_edits", timeoutTicks = 20)
    public static void theModelsCarryTheOwnersEdits(GameTestHelper helper) {
        java.util.Map<String, com.google.gson.JsonObject> zero = new java.util.HashMap<>();
        for (String model : new String[] {"godzilla", "godzilla_minus_zero", "king_ghidorah"}) {
            com.google.gson.JsonObject geo = resourceJson("/assets/godzillaminusone/geo/entity/" + model + ".geo.json");
            helper.assertTrue(geo != null && geo.has("minecraft:geometry"), model + "'s model should be a geo.json");
            if (model.equals("godzilla_minus_zero")) {
                for (com.google.gson.JsonElement b : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                    zero.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
                }
            }
            if (model.equals("king_ghidorah")) {
                for (com.google.gson.JsonElement b : geo.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                    com.google.gson.JsonObject bone = b.getAsJsonObject();
                    if (bone.get("name").getAsString().startsWith("leg_shin_")) {
                        // (0.2.0: his shins have a kneecap, a calf and plates down them now, but nothing sticks out
                        // from his knee: every cube within the knee's armour, 3.5 units either side of it)
                        double knee = bone.getAsJsonArray("pivot").get(0).getAsDouble();
                        for (com.google.gson.JsonElement c : bone.getAsJsonArray("cubes")) {
                            double x0 = c.getAsJsonObject().getAsJsonArray("origin").get(0).getAsDouble() - knee;
                            double x1 = x0 + c.getAsJsonObject().getAsJsonArray("size").get(0).getAsDouble();
                            helper.assertTrue(Math.max(Math.abs(x0), Math.abs(x1)) <= 3.6, "King Ghidorah's shins shouldn't have their spurs: "
                                    + bone.get("name").getAsString() + " has a cube " + Math.max(Math.abs(x0), Math.abs(x1)) + " out from his knee");
                        }
                    }
                }
            }
        }
        com.google.gson.JsonObject jaw = zero.get("Jew");
        helper.assertTrue(jaw != null && (!jaw.has("rotation") || Math.abs(jaw.getAsJsonArray("rotation").get(0).getAsDouble()) < 1e-6),
                "Minus Zero's mouth should be shut at rest (his moves open his jaw from there)");
        for (String spiked : new String[] {"Head", "Neck", "Right_arm", "Left_arm"}) {
            helper.assertTrue(zero.get(spiked).getAsJsonArray("cubes").size() >= 30, "Minus Zero's " + spiked + " should have the owner's spikes");
        }
        // (0.2.0: his dorsal fins remodelled over the owner's plates, tools/make_minus_zero_dorsals.py: branching
        // formations, each cube's faces on the dorsal swatches, and a three-pronged crown near the end of his tail;
        // Minus One's plates as they were)
        com.google.gson.JsonObject one = resourceJson("/assets/godzillaminusone/geo/entity/godzilla.geo.json");
        java.util.Map<String, com.google.gson.JsonObject> oneBones = new java.util.HashMap<>();
        for (com.google.gson.JsonElement b : one.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            oneBones.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        }
        for (String plate : new String[] {"T", "T4", "T12", "T22"}) {
            com.google.gson.JsonArray cubes = zero.get(plate).getAsJsonArray("cubes");
            helper.assertTrue(cubes.size() > oneBones.get(plate).getAsJsonArray("cubes").size() + 8,
                    "Minus Zero's " + plate + " should be a branching formation, not Minus One's plate (" + cubes.size() + " cubes)");
            for (com.google.gson.JsonElement c : cubes) {
                helper.assertTrue(c.getAsJsonObject().get("uv").isJsonObject(), "Minus Zero's " + plate + " cubes should be on the dorsal swatches");
            }
        }
        helper.assertTrue(zero.get("T22").getAsJsonArray("cubes").size() >= 20, "Minus Zero's tail should have its three-pronged crown");
        helper.assertTrue(oneBones.get("T12").getAsJsonArray("cubes").size() == 14, "Minus One's plates should be as they were");
        helper.succeed();
    }

    // ------------------------------------------------------------------ ejecting from a Shinden

    /** Which way the test's +z runs, in the world. */
    private static Vec3 testForward(GameTestHelper helper) {
        return helper.absoluteVec(new Vec3(4.5, 0.0, 10.0)).subtract(helper.absoluteVec(new Vec3(4.5, 0.0, 0.0))).normalize();
    }

    /**
     * Its pilot ejects in flight: they're thrown up and clear with a "parachute" (Slow Falling), while the plane flies on
     * by itself, straight and level the way it was going, for 3 s; then it noses over into a dive and blows up where it
     * comes down.
     */
    @GameTest(template = FLOOR, batch = "gmo_eject_dive", timeoutTicks = 200)
    public static void anEjectedShindenFliesOnThenDivesAndBlowsUp(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 64, 9);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(4.5, floor + 6.5, 3.5)), pilot);
        Vec3 along = testForward(helper);
        Vec3 start = plane.position();
        plane.eject(pilot, along.scale(0.5));
        helper.assertFalse(pilot.isPassenger(), "the pilot should be out of the plane");
        helper.assertTrue(pilot.hasEffect(MobEffects.SLOW_FALLING) && pilot.getDeltaMovement().y > 1.0,
                "the pilot should be thrown up and clear with a parachute, " + pilot.getDeltaMovement());
        helper.assertTrue(plane.isEjected() && plane.pilot() == pilot, "the plane should fly on alone, still the pilot's");
        helper.runAtTickTime(ShindenEntity.EJECT_GLIDE_TICKS - 5, () -> {
            helper.assertFalse(plane.isRemoved(), "after nearly 3 s on its own it should still be flying");
            double flown = plane.position().subtract(start).dot(along);
            helper.assertTrue(Math.abs(plane.getY() - start.y) < 0.01 && Math.abs(flown - 0.5 * plane.getEjectTicks()) < 1.0,
                    "it should fly straight on as it was going: " + flown + " blocks in " + plane.getEjectTicks() + " ticks, "
                            + (plane.getY() - start.y) + " up");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(plane.isRemoved(), "it should nose-dive and blow up");
            helper.assertTrue(plane.getEjectTicks() > ShindenEntity.EJECT_GLIDE_TICKS,
                    "not before its 3 s are up, went off after " + plane.getEjectTicks() + " ticks");
            helper.assertTrue(plane.getY() < start.y - 2.0, "it should have dived into the ground, " + (plane.getY() - start.y) + " up");
            remove(plane);
            release.run();
        });
    }

    /** Flying on alone, it blows up on the first thing it touches: a wall... */
    @GameTest(template = FLOOR, batch = "gmo_eject_wall", timeoutTicks = 100)
    public static void anEjectedShindenBlowsUpOnAWall(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 16, 9);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(4.5, floor + 6.5, 3.5)), pilot);
        plane.eject(pilot, testForward(helper).scale(0.5));
        helper.succeedWhen(() -> {
            helper.assertTrue(plane.isRemoved(), "flown into the wall, it should blow up");
            helper.assertTrue(plane.getEjectTicks() < ShindenEntity.EJECT_GLIDE_TICKS,
                    "there and then, not after its 3 s: went off after " + plane.getEjectTicks() + " ticks");
            remove(plane);
            release.run();
        });
    }

    /** ...or anyone in its way. */
    @GameTest(template = FLOOR, batch = "gmo_eject_contact", timeoutTicks = 100)
    public static void anEjectedShindenBlowsUpOnAnyoneInItsWay(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 8, 40, 9);
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(4.5, floor + 6.5, 3.5)), pilot);
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(4.5, floor + 6, 16.5));
        pig.setNoAi(true);
        pig.setNoGravity(true);
        Vec3 along = testForward(helper);
        Vec3 start = plane.position();
        plane.eject(pilot, along.scale(0.5));
        helper.succeedWhen(() -> {
            helper.assertTrue(plane.isRemoved(), "flown into the pig, it should blow up");
            double flown = plane.position().subtract(start).dot(along);
            helper.assertTrue(plane.getEjectTicks() < ShindenEntity.EJECT_GLIDE_TICKS && flown < 13.0,
                    "on the pig, not further on: went off after " + plane.getEjectTicks() + " ticks, " + flown + " blocks on");
            remove(plane, pig);
            release.run();
        });
    }

    /** Getting out in flight (the dismount key) is ejecting; getting out of a plane rolling along the ground isn't. */
    @GameTest(template = FLOOR, batch = "gmo_eject_dismount", timeoutTicks = 200)
    public static void gettingOutInFlightEjects(GameTestHelper helper) {
        int floor = floorY(helper);
        Runnable release = room(helper, floor, 0, 0, 14, 40, 9);
        Player pilot = helper.makeMockPlayer();
        Player driver = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, helper.absoluteVec(new Vec3(3.5, floor + 6.5, 3.5)), pilot);
        ShindenEntity rolling = planeAt(helper, helper.absoluteVec(new Vec3(10.5, floor + 2.5, 3.5)), driver);
        Vec3 along = testForward(helper);
        // (their pilots' clients fly them: the server only sees them move, 0.8 blocks a tick; once they tick, the
        // tunnel's chunks only just forced)
        int[] moves = {0};
        boolean[] out = {false};
        helper.onEachTick(() -> {
            if (out[0] || moves[0] == 0 && !findable(helper, plane, rolling)) {
                return;
            }
            if (moves[0]++ < 5) {
                plane.setPos(plane.position().add(along.scale(0.8)));
                rolling.setPos(rolling.position().add(along.scale(0.8)));
                return;
            }
            out[0] = true;
            pilot.stopRiding();
            driver.stopRiding();
            helper.assertTrue(plane.isEjected() && pilot.hasEffect(MobEffects.SLOW_FALLING), "getting out in flight should eject");
            helper.assertFalse(rolling.isEjected() || driver.hasEffect(MobEffects.SLOW_FALLING),
                    "getting out of a plane on the ground is just getting out");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(out[0], "waiting for them to fly");
            helper.assertTrue(plane.isRemoved(), "the plane flying on alone should end up blowing up");
            remove(plane, rolling);
            release.run();
        });
    }

    /**
     * Breathing in before his beam, Godzilla is brought down by a Shinden its pilot has ejected from, flying on into him
     * (it goes off as it gets close, as any piloted one does).
     */
    @GameTest(template = FLOOR, batch = "gmo_eject_inhale", timeoutTicks = 100)
    public static void anEjectedShindenFlownIntoHimWhileHeBreathesInBringsHimDown(GameTestHelper helper) {
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.startInhaling();
        Vec3 forward = Vec3.directionFromRotation(0.0F, godzilla.yBodyRot);
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
        Vec3 from = godzilla.position().add(side.scale(godzilla.getBbWidth() / 2.0 + 24.0)).add(0.0, 20.0, 0.0);
        Vec3 to = godzilla.position().add(side.scale(godzilla.getBbWidth() / 2.0)).add(0.0, 20.0, 0.0);
        // (the test's pocket is deep in the rock: clear air from the plane to him, as in the open)
        for (double t = 0.0; t <= 1.0; t += 0.02) {
            BlockPos at = BlockPos.containing(from.add(to.subtract(from).scale(t)));
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-4, -3, -4), at.offset(4, 3, 4))) {
                helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        Player pilot = helper.makeMockPlayer();
        ShindenEntity plane = planeAt(helper, from, pilot);
        plane.eject(pilot, side.scale(-0.8));
        helper.assertTrue(plane.pilot() == pilot, "it should still count as the pilot's plane");
        helper.succeedWhen(() -> {
            helper.assertTrue(plane.isRemoved(), "the plane should blow up on him");
            helper.assertTrue(godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING, "breathing in, he should collapse, was "
                    + godzilla.getPhase() + " / " + godzilla.getHealth());
            remove(godzilla);
        });
    }

    /**
     * His in-breath (when one Shinden hit brings him down) starts when his mouth opens to breathe in, after all his plates
     * have lit up, in the charge animation (Minus One's and Minus Zero's), and lasts until the beam.
     */
    @GameTest(template = FLOOR, batch = "gmo_inhale_window", timeoutTicks = 20)
    public static void hisInBreathStartsAsHisMouthOpens(GameTestHelper helper) {
        double start = (GodzillaEntity.INHALE_START_TICK - GodzillaEntity.ANIM_TRANSITION) / 20.0;
        for (String model : new String[] {"godzilla", "godzilla_minus_zero"}) {
            com.google.gson.JsonObject charge = resourceJson("/assets/godzillaminusone/animations/entity/" + model + ".animation.json")
                    .getAsJsonObject("animations").getAsJsonObject("animation.gojira.charge");
            double lastPlate = -1.0;
            double inhale = -1.0;
            for (Map.Entry<String, com.google.gson.JsonElement> e : charge.getAsJsonObject("sound_effects").entrySet()) {
                double t = Double.parseDouble(e.getKey());
                String sound = e.getValue().getAsJsonObject().get("effect").getAsString();
                if (sound.equals("godzilla.charge") && t > lastPlate) {
                    lastPlate = t; // (each of his plates lights up with one)
                } else if (sound.equals("godzilla.inhale")) {
                    inhale = t;
                }
            }
            // his jaw (bone "Jew"): when it starts to open, after his plates are lit
            List<double[]> jaw = new ArrayList<>();
            for (Map.Entry<String, com.google.gson.JsonElement> e : charge.getAsJsonObject("bones").getAsJsonObject("Jew")
                    .getAsJsonObject("rotation").entrySet()) {
                com.google.gson.JsonElement v = e.getValue();
                if (v.isJsonObject()) {
                    v = v.getAsJsonObject().has("post") ? v.getAsJsonObject().get("post") : v.getAsJsonObject().get("vector");
                }
                jaw.add(new double[] {Double.parseDouble(e.getKey()), v.getAsJsonArray().get(0).getAsDouble()});
            }
            jaw.sort((a, b) -> Double.compare(a[0], b[0]));
            double opens = -1.0;
            for (int i = 0; i + 1 < jaw.size(); i++) {
                if (jaw.get(i)[0] > lastPlate && Math.abs(jaw.get(i)[1]) < 0.01 && jaw.get(i + 1)[1] > 1.0) {
                    opens = jaw.get(i)[0];
                    break;
                }
            }
            helper.assertTrue(lastPlate > 0.0 && start > lastPlate, model + ": after his last plate lights up (" + lastPlate + " s), from " + start + " s");
            helper.assertTrue(opens > 0.0 && start >= opens && start <= opens + 0.1,
                    model + ": as his jaw starts to open (" + opens + " s), from " + start + " s");
            helper.assertTrue(start < inhale, model + ": before the in-breath's sound (" + inhale + " s), from " + start + " s");
        }
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setChargeTicks(GodzillaEntity.INHALE_START_TICK - 1);
        helper.assertFalse(godzilla.isInhaling(), "not yet, his mouth still shut");
        godzilla.setChargeTicks(GodzillaEntity.INHALE_START_TICK);
        helper.assertTrue(godzilla.isInhaling(), "from when his mouth opens");
        godzilla.setChargeTicks(GodzillaEntity.BEAM_START_TICK - 1);
        helper.assertTrue(godzilla.isInhaling(), "until the beam");
        godzilla.setChargeTicks(GodzillaEntity.BEAM_START_TICK);
        helper.assertFalse(godzilla.isInhaling(), "not once the beam is out");
        remove(godzilla);
        helper.succeed();
    }

    /**
     * Flat out, the Shinsei Maru is as fast as Godzilla Minus One really swims after something: measured on him, swimming
     * down a long channel of deep water after a zombie, against her top speed.
     */
    @GameTest(template = FLOOR, batch = "gmo_swim_speed", timeoutTicks = 300)
    public static void theShinseiMaruIsAsFastAsGodzillaSwims(GameTestHelper helper) {
        int depth = 20;
        int end = 51;
        int floor = floorY(helper);
        List<Runnable> release = new ArrayList<>();
        for (int x = -3; x <= 11; x += 8) {
            for (int z = -3; z <= 80; z += 8) {
                BlockPos abs = helper.absolutePos(new BlockPos(x, floor, z));
                if (helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, true)) {
                    release.add(() -> helper.getLevel().setChunkForced(abs.getX() >> 4, abs.getZ() >> 4, false));
                }
            }
        }
        fillChannel(helper, floor, depth, end, false);
        release.add(room(helper, floor + depth, 3, 72, 5, 74, 3));
        Zombie quarry = helper.spawn(EntityType.ZOMBIE, new Vec3(4.5, floor + depth + 1, 73.5));
        quarry.setNoAi(true);
        quarry.setSilent(true);
        quarry.setInvulnerable(true);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floor + depth + 1 - 0.11 - GodzillaEntity.SWIM_SINK, 4.5));
        Vec3 to = quarry.position();
        float yaw = (float) (Mth.atan2(-(to.x - at.x), to.z - at.z) * Mth.RAD_TO_DEG);
        godzilla.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        godzilla.setYBodyRot(yaw);
        godzilla.setYHeadRot(yaw);
        godzilla.setTarget(quarry);
        long[] swimming = {-1L};
        long[] since = {-1L};
        Vec3[] from = {null};
        helper.succeedWhen(() -> {
            long now = helper.getTick();
            if (swimming[0] < 0 && godzilla.isSwimmingAtSurface()) {
                swimming[0] = now;
            }
            helper.assertTrue(swimming[0] >= 0, "waiting for him to swim");
            helper.assertTrue(godzilla.getTarget() == quarry, "he should be after the zombie, not " + godzilla.getTarget());
            if (from[0] == null && now >= swimming[0] + 70) {
                from[0] = godzilla.position(); // (up to speed by now)
                since[0] = now;
            }
            helper.assertTrue(from[0] != null && now >= since[0] + 10, "measuring");
            Vec3 d = godzilla.position().subtract(from[0]);
            double speed = Math.sqrt(d.x * d.x + d.z * d.z) / (now - since[0]);
            helper.assertTrue(Math.abs(speed - ShinseiMaruEntity.MAX_SPEED) < 0.003,
                    "he swims " + speed + " blocks a tick, she makes " + ShinseiMaruEntity.MAX_SPEED);
            remove(godzilla, quarry);
            fillChannel(helper, floor, depth, end, true);
            release.forEach(Runnable::run);
        });
    }
    // ------------------------------------------------------------------ King Ghidorah's heads, his end, Godzilla's last stand

    /**
     * Godzilla Minus One's tail attack (his tail whip coming round) cuts off King Ghidorah's left head: it neither bites
     * nor fires, and grows back in a minute.
     */
    @GameTest(template = FLOOR, batch = "gmo_tail_cuts_head", timeoutTicks = 400)
    public static void minusOnesTailCutsOffKingGhidorahsLeftHead(GameTestHelper helper) {
        // (Godzilla first: spawning him clears away any King Ghidorah left over from another test, which this one would be)
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        godzilla.setNoAi(true);
        helper.assertFalse(godzilla.tailStrikes(), "Minus One has no tail strike: his tail whip it is");
        long[] from = {-1L};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, ghidorah, godzilla)) {
                    return; // (his tail finds King Ghidorah only once the test's ground is up and running)
                }
                from[0] = helper.getTick();
                godzilla.strikeNow("spin_whip");
                helper.assertTrue(ghidorah.isSevered(KingGhidorahEntity.Head.LEFT), "his tail should cut off King Ghidorah's left head");
                helper.assertFalse(ghidorah.isSevered(KingGhidorahEntity.Head.MIDDLE) || ghidorah.isSevered(KingGhidorahEntity.Head.RIGHT),
                        "only his left head");
                helper.assertTrue(ghidorah.regrowsIn(KingGhidorahEntity.Head.LEFT) == KingGhidorahEntity.HEAD_REGROW_TICKS
                        && KingGhidorahEntity.HEAD_REGROW_TICKS == 60 * 20, "it should grow back in a minute");
                helper.assertTrue(ghidorah.nearestHead(ghidorah.locator(new Vec3(-30.0, 0.0, 20.0))) != KingGhidorahEntity.Head.LEFT,
                        "a head that's gone doesn't bite: another bites instead");
                ghidorah.startBeam(ghidorah.locator(new Vec3(0.0, 20.0, 80.0)));
                // (it grows back: shown here on the right one, starting to straight away)
                ghidorah.severHead(KingGhidorahEntity.Head.RIGHT, KingGhidorahEntity.HEAD_GROWS_TICKS);
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == KingGhidorahEntity.Head.LEFT.fireAt + 2) {
                helper.assertTrue(ghidorah.isFiring(KingGhidorahEntity.Head.MIDDLE), "his middle head should fire");
                helper.assertFalse(ghidorah.isFiring(KingGhidorahEntity.Head.LEFT), "a head that's gone doesn't fire");
            }
            float grown = ghidorah.headGrowth(KingGhidorahEntity.Head.RIGHT, 1.0F);
            if (t > 2 && t < 78) {
                helper.assertTrue(ghidorah.isSevered(KingGhidorahEntity.Head.RIGHT) && Math.abs(grown - t / 80.0F) < 0.04F,
                        "a head growing back should take 4 s over it: " + grown + " of it there " + t + " ticks on");
                helper.assertTrue(ghidorah.headGrowth(KingGhidorahEntity.Head.LEFT, 1.0F) == 0.0F, "his left head isn't growing yet");
            }
            if (t == 84) {
                helper.assertFalse(ghidorah.isSevered(KingGhidorahEntity.Head.RIGHT), "a head cut off should grow back when its time's up");
                helper.assertTrue(ghidorah.isSevered(KingGhidorahEntity.Head.LEFT), "his left head isn't back yet");
                remove(ghidorah, godzilla);
                helper.succeed();
            }
        });
    }

    /** ...and so does Godzilla Minus Zero's tail strike. */
    @GameTest(template = FLOOR, batch = "gmo_tail_strike_cuts_head", timeoutTicks = 200)
    public static void minusZerosTailStrikeCutsOffKingGhidorahsLeftHead(GameTestHelper helper) {
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(findable(helper, ghidorah, zero), "waiting for the test's ground to be up and running");
            zero.strikeNow("tail_strike");
            helper.assertTrue(ghidorah.isSevered(KingGhidorahEntity.Head.LEFT), "his tail strike should cut off King Ghidorah's left head");
            remove(ghidorah, zero);
        });
    }

    /**
     * King Ghidorah down to a sixth of his health: Minus Zero fires at him one last time (even having fired at him
     * before), and his beam rips King Ghidorah's middle head off; he collapses, and his corpse lies where he fell. (In a
     * room of their own: digging about in the rock, he might open it on a cave or water, and he doesn't fire swimming.)
     */
    @GameTest(template = FLOOR, batch = "gmo_zero_finishes_ghidorah", timeoutTicks = 800)
    public static void minusZerosLastBeamFinishesKingGhidorah(GameTestHelper helper) {
        // (gGhidorahTransformation off: that's when there's a King Ghidorah to finish. With it on, any blow of Minus Zero's
        // before his breath, and he's turning into G-Ghidorah instead: his health's under a quarter)
        boolean transforms = Config.G_TRANSFORMATION.get();
        MobGriefing.whenOver(helper, () -> Config.G_TRANSFORMATION.set(transforms));
        Config.G_TRANSFORMATION.set(false);
        MobGriefing.whenOver(helper, room(helper, floorY(helper), -16, -16, 24, 24, 60));
        GodzillaMinusZeroEntity zero = spawnZero(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        CompoundTag tag = zero.saveWithoutId(new CompoundTag());
        tag.putBoolean("BreathedAtGhidorah", true);     // (his one breath at him already fired)
        zero.load(tag);
        zero.setWalkFloorY(helper.getLevel().getMaxBuildHeight());
        helper.assertFalse(zero.finishingBreathAt(ghidorah), "at full health, King Ghidorah isn't to be finished off");
        ghidorah.setHealth(ghidorah.getMaxHealth() / 6.0F - 1.0F);
        helper.assertTrue(ghidorah.finishable() && zero.finishingBreathAt(ghidorah), "at a sixth of his health, Minus Zero finishes him");
        zero.setNoAi(false);
        zero.setBreathCooldown(100000);
        zero.setFirstBreathDelay(100000);
        zero.setTarget(ghidorah);
        long[] struck = {-1L};
        helper.onEachTick(() -> {
            if (struck[0] < 0) {
                // (seeing his rival he roars first; then, whatever his recharge, his breath. With nobody to fight, King Ghidorah
                // heals meanwhile, every 5 s, and might be over a sixth of his health again by then)
                ghidorah.setHealth(ghidorah.getMaxHealth() / 6.0F - 1.0F);
                if (!zero.isCharging()) {
                    helper.assertTrue(helper.getTick() < 600, "he should have fired at him by now: " + zero.whatHesAt() + ", swimming "
                            + zero.isSwimmingAtSurface() + ", in water " + zero.isInWater() + "; King Ghidorah at " + ghidorah.position());
                    return;
                }
                struck[0] = helper.getTick();
                zero.setNoAi(true);
                zero.strikeWithBeam(ghidorah);
                helper.assertTrue(ghidorah.isDeadOrDying(), "his beam should finish King Ghidorah off: his health " + ghidorah.getHealth() + " of "
                        + ghidorah.getMaxHealth() + ", doing " + ghidorah.getAction() + ", gone " + ghidorah.isRemoved());
                helper.assertTrue(ghidorah.isSevered(KingGhidorahEntity.Head.MIDDLE), "it rips his middle head off");
                zero.cancelBreath();
                return;
            }
            if (helper.getTick() == struck[0] + KingGhidorahEntity.DEATH_TICKS + 20) {
                helper.assertFalse(ghidorah.isRemoved(), "his corpse should lie where he fell");
                helper.assertTrue(ghidorah.corpseTicks() > KingGhidorahEntity.DEATH_TICKS, "it's lain there since, " + ghidorah.corpseTicks());
                remove(ghidorah, zero);
                helper.succeed();
            }
        });
    }

    /** King Ghidorah's corpse, ghidorahCorpseSeconds after he falls: disintegrates, or (ghidorahGetsUp) he gets up again whole. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_corpse", timeoutTicks = 500)
    public static void kingGhidorahsCorpseDisintegratesOrHeGetsUp(GameTestHelper helper) {
        int seconds = Config.GHIDORAH_CORPSE_SECONDS.get();
        boolean getsUp = Config.GHIDORAH_GETS_UP.get();
        Config.GHIDORAH_CORPSE_SECONDS.set(1);
        Config.GHIDORAH_GETS_UP.set(false);
        KingGhidorahEntity first = spawnGhidorah(helper);
        int crumbled = KingGhidorahEntity.DEATH_TICKS + 20 + KingGhidorahEntity.CRUMBLE_TICKS + 5;
        long[] from = {-1L};
        KingGhidorahEntity[] second = {null};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, first)) {
                    return; // (his corpse only lies, and crumbles, once the test's ground is up and running)
                }
                from[0] = helper.getTick();
                first.severHead(KingGhidorahEntity.Head.LEFT, 0);
                first.kill();
                helper.assertTrue(first.isDeadOrDying() && !first.isRemoved(), "dead, he lies there");
                return;
            }
            long t = helper.getTick() - from[0];
            if (t == KingGhidorahEntity.DEATH_TICKS + 10) {
                helper.assertFalse(first.isRemoved(), "his corpse should lie there a second");
            }
            if (t == crumbled) {
                helper.assertTrue(first.isRemoved(), "his corpse should have crumbled away");
                Config.GHIDORAH_GETS_UP.set(true);
                second[0] = spawnGhidorah(helper);
                second[0].severHead(KingGhidorahEntity.Head.MIDDLE, 0);
                second[0].kill();
            }
            if (t == crumbled + KingGhidorahEntity.DEATH_TICKS + 25) {
                KingGhidorahEntity g = second[0];
                Config.GHIDORAH_CORPSE_SECONDS.set(seconds);
                Config.GHIDORAH_GETS_UP.set(getsUp);
                helper.assertTrue(g.isAlive() && g.getHealth() == g.getMaxHealth(), "he should be up again, whole, health " + g.getHealth());
                helper.assertFalse(g.isSevered(KingGhidorahEntity.Head.MIDDLE), "with all his heads");
                remove(g);
                helper.succeed();
            }
        });
    }

    /** His gravity beams (to destroy, not his lift; at the ground ahead of him) blaze 4 s longer than they did, their trail of explosions too. */
    @GameTest(template = FLOOR, batch = "gmo_ghidorah_long_beam", timeoutTicks = 300)
    public static void kingGhidorahsGravityBeamsLastFourSecondsLonger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean griefing = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        MobGriefing.off(helper);
        KingGhidorahEntity ghidorah = spawnGhidorah(helper);
        Vec3 struck = ghidorah.locator(new Vec3(0.0, -0.5, 60.0));
        level.setChunkForced(Mth.floor(struck.x) >> 4, Mth.floor(struck.z) >> 4, true);
        level.setBlock(BlockPos.containing(struck), Blocks.STONE.defaultBlockState(), 2);
        long[] from = {-1};
        int[] blasts = {0};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                if (!findable(helper, ghidorah)) {
                    return;
                }
                from[0] = helper.getTick();
                ghidorah.startBeam(struck);
            }
            long t = helper.getTick() - from[0];
            if (t == KingGhidorahEntity.BEAM_END_AT + 20) {
                blasts[0] = ghidorah.trailBlasts();
                helper.assertTrue(ghidorah.isFiring(KingGhidorahEntity.Head.MIDDLE), "past where they used to stop, his beams should still blaze");
            }
            if (t == KingGhidorahEntity.GRAVITY_BEAM_END_AT - 4) {
                helper.assertTrue(ghidorah.trailBlasts() > blasts[0], "and their explosions go on");
            }
            if (t == KingGhidorahEntity.GRAVITY_BEAM_END_AT + 10) {
                helper.assertFalse(ghidorah.isFiringAny(), "4 s on, they should have stopped");
                level.setChunkForced(Mth.floor(struck.x) >> 4, Mth.floor(struck.z) >> 4, false);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(griefing, level.getServer());
                remove(ghidorah);
                helper.succeed();
            }
        });
    }

    /**
     * Naval mines bring Godzilla down to a quarter of his health: his last stand. On land he roars, then charges his
     * atomic breath (whatever its recharge, with nothing to aim at) and fires.
     */
    @GameTest(template = FLOOR, batch = "gmo_last_stand", timeoutTicks = 500)
    public static void aQuarterOfHisHealthLeftHeRoarsChargesAndFires(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean griefing = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        MobGriefing.off(helper);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.setFirstBreathDelay(100000);
        float mine = (float) (godzilla.getMaxHealth() * Config.MINE_DAMAGE_PERCENT.get() / 100.0);
        godzilla.setHealth(godzilla.getMaxHealth() * GodzillaEntity.LAST_STAND_HEALTH + mine * 0.5F);
        godzilla.hitByNavalMine(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, null));
        helper.assertTrue(godzilla.getHealth() <= godzilla.getMaxHealth() * GodzillaEntity.LAST_STAND_HEALTH && godzilla.inLastStand(),
                "a mine bringing him down to a quarter of his health should start his last stand");
        ChunkWaits.atAge(helper, godzilla, GodzillaEntity.REAR_ROAR_AT + 5, () -> helper.assertTrue(godzilla.isRoaring(), "he should roar"));
        ChunkWaits.atAge(helper, godzilla, GodzillaEntity.REAR_TICKS + 5, () -> helper.assertTrue(godzilla.isCharging(),
                "then charge his breath, charge " + godzilla.getChargeTicks()));
        ChunkWaits.atAge(helper, godzilla, GodzillaEntity.REAR_TICKS + GodzillaEntity.BEAM_START_TICK + 5, () -> {
            helper.assertTrue(godzilla.getChargeTicks() >= GodzillaEntity.BEAM_START_TICK, "and fire it, charge " + godzilla.getChargeTicks());
            remove(godzilla); // (before its blast)
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(griefing, level.getServer());
            helper.succeed();
        });
    }

    /** ...and swimming, he rears up out of the water, his knees clear of it, roars, and charges and fires standing there. */
    @GameTest(template = FLOOR, batch = "gmo_last_stand_in_water", timeoutTicks = 600)
    public static void aQuarterOfHisHealthLeftHeStandsUpInTheWaterAndFires(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean griefing = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        MobGriefing.off(helper);
        int depth = 20;
        int floor = floorY(helper);
        fillPool(helper, floor, depth, false);
        GodzillaEntity godzilla = spawnActiveGodzilla(helper);
        godzilla.setBreathCooldown(100000);
        godzilla.setFirstBreathDelay(100000);
        double surface = helper.absoluteVec(new Vec3(0, floor + depth + 1, 0)).y - 0.1;
        double swimY = surface - GodzillaEntity.SWIM_SINK;
        Vec3 middle = helper.absoluteVec(new Vec3(4.5, 0.0, 4.5));
        godzilla.moveTo(middle.x, swimY, middle.z, 0.0F, 0.0F);
        float mine = (float) (godzilla.getMaxHealth() * Config.MINE_DAMAGE_PERCENT.get() / 100.0);
        long[] hit = {-1L};
        helper.onEachTick(() -> {
            long now = helper.getTick();
            if (hit[0] < 0) {
                if (godzilla.isSwimmingAtSurface() && Math.abs(godzilla.getY() - swimY) < 0.5) {
                    godzilla.setHealth(godzilla.getMaxHealth() * GodzillaEntity.LAST_STAND_HEALTH + mine * 0.5F);
                    godzilla.hitByNavalMine(ModDamageTypes.source(level, ModDamageTypes.NAVAL_MINE, null));
                    helper.assertTrue(godzilla.inLastStand() && godzilla.isReared(), "his last stand, swimming: he should rear up");
                    hit[0] = now;
                }
                return;
            }
            long t = now - hit[0];
            if (t == GodzillaEntity.REAR_TICKS + 20) {
                helper.assertTrue(godzilla.isCharging() && godzilla.isReared() && godzilla.isSwimmingAtSurface(),
                        "he should charge standing up in the water: charging " + godzilla.isCharging() + ", reared " + godzilla.isReared());
                helper.assertTrue(Math.abs(godzilla.getY() - (surface - GodzillaEntity.REAR_SINK)) < 0.5,
                        "his knees clear of the water, feet " + (surface - godzilla.getY()) + " under");
            }
            if (t == GodzillaEntity.REAR_TICKS + GodzillaEntity.BEAM_START_TICK + 5) {
                helper.assertTrue(godzilla.getChargeTicks() >= GodzillaEntity.BEAM_START_TICK && godzilla.isReared(),
                        "and fire it standing there, charge " + godzilla.getChargeTicks());
                remove(godzilla); // (before its blast)
                fillPool(helper, floor, depth, true);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(griefing, level.getServer());
                helper.succeed();
            }
        });
    }
}
