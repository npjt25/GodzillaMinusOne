package com.npjt25.godzillaminusone.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * G-Ghidorah (0.2.0): his model and assets, his egg and /summon, King Ghidorah's transformation into him (at his
 * threshold, a killing blow included; 400 ticks; saved part way; the handoff), his triple atomic breath (its 160-tick
 * charge, three beams with their recoil, a blast where each ends), his death by Minus Zero's breath (and any other),
 * and that he never transforms again.
 */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class GGhidorahGameTests {
    private static final String FLOOR = "test_floor";

    private static int floorY(GameTestHelper helper) {
        for (int y = -1; y <= 3; y++) {
            if (helper.getBlockState(new BlockPos(4, y, 4)).is(Blocks.STONE)) {
                return y;
            }
        }
        throw new IllegalStateException("no test floor");
    }

    private static void clearGhidorahs(GameTestHelper helper) {
        for (KingGhidorahEntity leftover : helper.getLevel().getEntitiesOfClass(KingGhidorahEntity.class,
                new AABB(helper.absoluteVec(new Vec3(4, 0, 4)), helper.absoluteVec(new Vec3(4, 0, 4))).inflate(600.0), e -> true)) {
            leftover.discard();
        }
    }

    private static <T extends KingGhidorahEntity> T spawn(GameTestHelper helper, EntityType<T> type) {
        clearGhidorahs(helper);
        T g = helper.spawn(type, 4, floorY(helper) + 1, 4);
        helper.getLevel().setChunkForced(g.getBlockX() >> 4, g.getBlockZ() >> 4, true);
        g.setNoAi(true);
        g.setWalkFloorY(Integer.MIN_VALUE);
        g.setDigs(false);
        g.setYRot(0.0F);
        g.setYBodyRot(0.0F);
        return g;
    }

    private static JsonObject json(String path) {
        try (InputStream in = GGhidorahGameTests.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing " + path);
            }
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static java.util.Map<String, JsonObject> bones(String geo) {
        java.util.Map<String, JsonObject> out = new java.util.HashMap<>();
        for (JsonElement b : json(geo).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            out.put(b.getAsJsonObject().get("name").getAsString(), b.getAsJsonObject());
        }
        return out;
    }

    private static int cubes(JsonObject bone) {
        return bone.has("cubes") ? bone.getAsJsonArray("cubes").size() : 0;
    }

    /**
     * His model: King Ghidorah's skeleton (every bone of his), three new heads and jaws, his plates each on its own bone,
     * none of King Ghidorah's own parts (his heads, horns, back spikes and barbs: their bones empty); the transformation's
     * model holds both; every bone his animations and the transformation's move is in its model; his egg spawns him.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_assets", timeoutTicks = 40)
    public static void gGhidorahsModelAnimationsAndEgg(GameTestHelper helper) {
        java.util.Map<String, JsonObject> kg = bones("/assets/godzillaminusone/geo/entity/king_ghidorah.geo.json");
        java.util.Map<String, JsonObject> g = bones("/assets/godzillaminusone/geo/entity/g_ghidorah.geo.json");
        java.util.Map<String, JsonObject> union = bones("/assets/godzillaminusone/geo/entity/king_ghidorah_g_transformation.geo.json");
        helper.assertTrue(g.keySet().containsAll(kg.keySet()), "G-Ghidorah should have every bone of King Ghidorah's");
        int plates = 0;
        for (String h : new String[] {"c", "r", "l"}) {
            helper.assertTrue(cubes(g.get("ghead_" + h)) >= 60 && cubes(g.get("gjaw_" + h)) >= 20, "his " + h + " head should be his own");
            helper.assertTrue(cubes(g.get("kghead_" + h)) == 0 && cubes(g.get("kgjaw_" + h)) == 0, "no King Ghidorah head on him (" + h + ")");
            helper.assertTrue(cubes(union.get("kghead_" + h)) > 100 && cubes(union.get("ghead_" + h)) >= 60, "the transformation holds both heads");
        }
        for (String name : g.keySet()) {
            if (name.startsWith("gplate_") && cubes(g.get(name)) > 0) {
                plates++;
            }
        }
        helper.assertTrue(plates >= 20, "his dorsal plates, each on a bone of its own: " + plates);
        helper.assertTrue(cubes(g.get("back_spikes")) == 0, "King Ghidorah's back spikes aren't his");
        JsonObject anims = json("/assets/godzillaminusone/animations/entity/g_ghidorah.animation.json").getAsJsonObject("animations");
        for (String clip : new String[] {"atomic_charge", "atomic_fire", "atomic_fire_unstable", "atomic_recovery", "atomic_death"}) {
            helper.assertTrue(anims.has("animation.g_ghidorah." + clip), "his " + clip + " clip");
        }
        helper.assertTrue(Math.abs(anims.getAsJsonObject("animation.g_ghidorah.atomic_charge").get("animation_length").getAsDouble() - 8.0) < 1e-6,
                "his charge's clip 8 s (160 ticks)");
        helper.assertTrue(Math.abs(anims.getAsJsonObject("animation.g_ghidorah.atomic_death").get("animation_length").getAsDouble() - 8.0) < 1e-6,
                "his death's clip 8 s (160 ticks)");
        helper.assertTrue(anims.has("animation.king_ghidorah.idle") && anims.has("animation.king_ghidorah.gravity_beam"),
                "King Ghidorah's clips his too");
        Set<String> missing = new HashSet<>();
        for (String name : anims.keySet()) {
            for (String bone : anims.getAsJsonObject(name).getAsJsonObject("bones").keySet()) {
                if (!g.containsKey(bone)) {
                    missing.add(bone);
                }
            }
        }
        JsonObject transform = json("/assets/godzillaminusone/animations/entity/king_ghidorah_g_transformation.animation.json")
                .getAsJsonObject("animations").getAsJsonObject("animation.king_ghidorah.transform_g_ghidorah");
        helper.assertTrue(transform != null && Math.abs(transform.get("animation_length").getAsDouble() - 20.0) < 1e-6, "the transformation's clip, 20 s");
        for (String bone : transform.getAsJsonObject("bones").keySet()) {
            if (!union.containsKey(bone)) {
                missing.add(bone);
            }
        }
        helper.assertTrue(missing.isEmpty(), "bones animated that aren't in the models: " + missing);
        helper.assertTrue(ModItems.G_GHIDORAH_SPAWN_EGG.get() instanceof ForgeSpawnEggItem egg
                && egg.getType(null) == ModEntities.G_GHIDORAH.get(), "his egg should spawn him");
        helper.assertTrue(egg(0) == 0x303437 && egg(1) == 0x00D9FF, "his egg's colours: charcoal, atomic cyan");
        helper.succeed();
    }

    private static int egg(int layer) {
        return ((ForgeSpawnEggItem) ModItems.G_GHIDORAH_SPAWN_EGG.get()).getColor(layer);
    }

    /** /summon godzillaminusone:g_ghidorah: G-Ghidorah, finished, at full health, not transforming nor rising out of the ground. */
    @GameTest(template = FLOOR, batch = "gmo_g_summon", timeoutTicks = 60)
    public static void summonCommandGivesAFinishedGGhidorah(GameTestHelper helper) {
        clearGhidorahs(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floorY(helper) + 1, 4.5));
        level.setChunkForced(BlockPos.containing(at).getX() >> 4, BlockPos.containing(at).getZ() >> 4, true);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput()
                .withLevel(level).withPosition(at), "summon godzillaminusone:g_ghidorah ~ ~ ~");
        // (until his chunk is up and running, he's there but can't be found)
        helper.succeedWhen(() -> {
            List<GGhidorahEntity> found = level.getEntitiesOfClass(GGhidorahEntity.class, new AABB(at, at).inflate(4.0));
            helper.assertTrue(found.size() == 1, "one G-Ghidorah, found " + found.size());
            GGhidorahEntity g = found.get(0);
            helper.assertTrue(g.getHealth() == g.getMaxHealth() && !g.isTransformingToG() && !g.inEntrance() && g.tickCount > 1,
                    "whole, not transforming, not rising out of the ground");
            g.discard();
        });
    }

    /**
     * King Ghidorah brought to a quarter of his health turns into G-Ghidorah: a blow that would kill him outright can't
     * skip it (he's held at his threshold); nothing hurts him through it; it happens once.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_threshold", timeoutTicks = 60)
    public static void kingGhidorahTransformsAtAQuarterEvenFromAKillingBlow(GameTestHelper helper) {
        KingGhidorahEntity king = spawn(helper, ModEntities.KING_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        double threshold = Config.G_TRANSFORM_THRESHOLD.get();
        helper.assertTrue(Math.abs(threshold - 0.25) < 1e-9 && Config.G_TRANSFORM_TICKS.get() == 400, "(the config's defaults)");
        float max = king.getMaxHealth();
        // a blow that leaves him above his threshold: nothing yet
        king.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), max * 0.5F);
        helper.assertTrue(!king.isTransformingToG() && king.getHealth() > max * threshold, "at half his health, still King Ghidorah");
        // a blow far past killing him: he's held at his threshold, alive, and transforms
        king.invulnerableTime = 0;
        king.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), max * 10.0F);
        helper.assertTrue(king.isAlive() && !king.isDeadOrDying(), "a killing blow shouldn't kill him before he transforms");
        helper.assertTrue(Math.abs(king.getHealth() - max * threshold) < 1.0F, "held at his threshold, " + king.getHealth());
        helper.assertTrue(king.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM && king.gTransformStarted(), "transforming");
        float held = king.getHealth();
        king.invulnerableTime = 0;
        helper.assertFalse(king.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), 50.0F), "nothing hurts him as he transforms");
        helper.assertTrue(king.getHealth() == held, "his health as it was");
        king.discard();
        helper.succeed();
    }

    /**
     * His transformation lasts exactly gGhidorahTransformationDurationTicks (400): at its end King Ghidorah is gone
     * (no corpse, no loot), and exactly one G-Ghidorah stands where he stood, facing as he faced, a quarter of his
     * health left (gGhidorahHealthLeftAfterTransformation), already charging his triple atomic breath.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_handoff", timeoutTicks = 480)
    public static void theTransformationLasts400TicksThenGGhidorahTakesOver(GameTestHelper helper) {
        KingGhidorahEntity king = spawn(helper, ModEntities.KING_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        int length = Config.G_TRANSFORM_TICKS.get();
        long[] from = {-1};
        Vec3[] where = {null};
        float[] yaw = {0.0F};
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                king.setYRot(37.0F);
                king.setYBodyRot(37.0F);
                king.startGTransform();
                helper.assertTrue(king.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM, "it should have begun");
                from[0] = helper.getTick();
                where[0] = king.position();
                yaw[0] = king.yBodyRot;
                return;
            }
            long t = helper.getTick() - from[0];
            if (!king.isRemoved()) {
                // (where he is and how he faces, as long as he's there: G-Ghidorah takes his place as he left it)
                helper.assertTrue(t <= length + 1, "he should be gone at " + length + " ticks, still there at " + t);
                if (t <= length - 2) {
                    helper.assertTrue(king.getActionTicks() == t, "still transforming at " + t + " (" + king.getActionTicks() + ")");
                    helper.assertTrue(king.gTransformSeconds(0.0F) <= KingGhidorahEntity.G_TRANSFORM_SECONDS, "within its 20 s");
                    helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(king.yBodyRot - yaw[0])) < 0.5F,
                            "he shouldn't turn as he transforms: " + yaw[0] + ", now " + king.yBodyRot);
                }
                where[0] = king.position();
                return;
            }
            List<GGhidorahEntity> gs = level.getEntitiesOfClass(GGhidorahEntity.class, new AABB(where[0], where[0]).inflate(8.0));
            helper.assertTrue(gs.size() == 1, "exactly one G-Ghidorah, " + gs.size());
            GGhidorahEntity g = gs.get(0);
            helper.assertTrue(g.position().distanceTo(where[0]) < 0.05, "where he stood: " + where[0] + ", " + g.position());
            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(g.yBodyRot - yaw[0])) < 0.5F && g.isNoAi(),
                    "facing as he faced (" + yaw[0] + ", " + g.yBodyRot + "), his AI off as King Ghidorah's was");
            helper.assertTrue(Config.G_POST_HEALTH.get() == 0.25 && Math.abs(g.getHealth() - g.getMaxHealth() * 0.25F) < 1.0F,
                    "a quarter of his health left, not " + g.getHealth() + " of " + g.getMaxHealth());
            helper.assertTrue(!Config.G_IMMEDIATE_BREATH.get() || g.isCharging(), "charging his triple atomic breath at once");
            // (gone without dying, so no loot, no XP: not by what's lying about, which the tests round this one drop too)
            helper.assertTrue(king.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED && !king.isDeadOrDying(),
                    "King Ghidorah should be gone without dying (no loot), was " + king.getRemovalReason());
            g.discard();
            helper.succeed();
        });
    }

    /** Saved part way through his transformation and loaded again, it goes on from where it was. */
    @GameTest(template = FLOOR, batch = "gmo_g_saved", timeoutTicks = 80)
    public static void aTransformationSavedPartWayGoesOnFromThere(GameTestHelper helper) {
        KingGhidorahEntity king = spawn(helper, ModEntities.KING_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        king.startGTransform();
        helper.runAfterDelay(30, () -> {
            int at = king.getActionTicks();
            CompoundTag tag = king.saveWithoutId(new CompoundTag());
            king.discard();
            KingGhidorahEntity loaded = ModEntities.KING_GHIDORAH.get().create(level);
            loaded.load(tag);
            helper.assertTrue(loaded.getAction() == KingGhidorahEntity.ACTION_G_TRANSFORM, "transforming, loaded");
            helper.assertTrue(Math.abs(loaded.getActionTicks() - at) <= 1, "as far through it as he was: " + at + ", " + loaded.getActionTicks());
            helper.assertTrue(loaded.gTransformStarted(), "it's happened (once)");
            helper.succeed();
        });
    }

    /**
     * His triple atomic breath: a charge of exactly gGhidorahAtomicChargeDurationTicks (160), then three beams, one from
     * each head, each thrown about by its recoil within its deviations (the middle head's within 20 degrees each way and
     * -20 to 45, the outer two's within 45 and -35 to 55); then an atomic blast where each beam ended
     * (gGhidorahAtomicBlastRadiusMultiplier, 0.70 of Minus One's), and his recovery.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_breath", timeoutTicks = 520)
    public static void gGhidorahsTripleAtomicBreath(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        helper.assertTrue(Math.abs(Config.G_BLAST_MULTIPLIER.get() - 0.70) < 1e-9 && Config.G_CHARGE_TICKS.get() == 160,
                "(the config's defaults: 0.70 of Minus One's blast, a 160-tick charge)");
        g.setSparesTerrain(true);       // (the tests' world: no craters)
        int charge = Config.G_CHARGE_TICKS.get();
        int fire = Config.G_FIRE_TICKS.get();
        long[] from = {-1};
        Set<String> spread = new HashSet<>();
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                g.startAtomicBreath(null);
                from[0] = helper.getTick();
                return;
            }
            long t = helper.getTick() - from[0];
            if (t < charge) {
                helper.assertTrue(g.isCharging(), "charging at " + t);
                return;
            }
            if (t < charge + fire) {
                if (t >= charge + 1) {
                    helper.assertTrue(g.isFiringAtomic(), "firing at " + t);
                    for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                        Vec3 end = g.beamEnd(head);
                        spread.add(head + ":" + Math.round(end.x) + "," + Math.round(end.z));
                    }
                }
                return;
            }
            if (t < charge + fire + 3) {
                return;
            }
            helper.assertTrue(g.getAction() == GGhidorahEntity.ACTION_G_RECOVER || !g.isBusy(), "recovering after his beams");
            helper.assertTrue(g.beamBlasts() == 3, "a blast where each of his three beams ended, " + g.beamBlasts());
            helper.assertTrue(spread.size() > 12, "his unstable beams moving about, " + spread.size() + " places");
            g.discard();
            com.npjt25.godzillaminusone.entity.Destruction.stopBlasts(helper.getLevel());
            helper.succeed();
        });
    }

    /** Each head's recoil stays within its deviations, and the three move each its own way. */
    @GameTest(template = FLOOR, batch = "gmo_g_recoil", timeoutTicks = 20)
    public static void eachHeadsRecoilStaysWithinItsDeviations(GameTestHelper helper) {
        for (int seed = 0; seed < 20; seed++) {
            for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                boolean middle = head == KingGhidorahEntity.Head.MIDDLE;
                double h = (middle ? Config.G_CENTER_H_DEVIATION.get() : Config.G_SIDE_H_DEVIATION.get()) * Config.G_RECOIL.get();
                double up = (middle ? Config.G_CENTER_V_UP.get() : Config.G_SIDE_V_UP.get()) * Config.G_RECOIL.get();
                double down = (middle ? Config.G_CENTER_V_DOWN.get() : Config.G_SIDE_V_DOWN.get()) * Config.G_RECOIL.get();
                for (int t = 0; t < 200; t++) {
                    double[] r = GGhidorahEntity.recoil(seed * 7919, head, t, true);
                    helper.assertTrue(Math.abs(r[0]) <= h + 1e-6 && r[1] <= up + 1e-6 && r[1] >= -down - 1e-6,
                            head + " out of its deviations at " + t + ": " + r[0] + ", " + r[1]);
                }
            }
            double[] a = GGhidorahEntity.recoil(seed, KingGhidorahEntity.Head.RIGHT, 100, true);
            double[] b = GGhidorahEntity.recoil(seed, KingGhidorahEntity.Head.LEFT, 100, true);
            helper.assertTrue(a[0] != b[0] || a[1] != b[1], "each head its own way");
            double[] still = GGhidorahEntity.recoil(seed, KingGhidorahEntity.Head.MIDDLE, 100, false);
            helper.assertTrue(still[0] == 0.0 && still[1] == 0.0, "stable beams hold steady");
        }
        helper.succeed();
    }

    /**
     * One beam of Godzilla Minus Zero's atomic breath kills him, all his health left or not: he dies on his feet
     * (gGhidorahAtomicDeathDurationTicks, 160), driven back 10 blocks a second, then 30 for the last 2 seconds, nothing
     * more hurting him, then blows apart: gone, his loot dropped once, no corpse.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_atomic_death", timeoutTicks = 260)
    public static void minusZerosBreathKillsHimOnHisFeetThenHeBlowsApart(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        Vec3 zat = helper.absoluteVec(new Vec3(4.5, floorY(helper) + 1, 90.5));
        zero.moveTo(zat.x, zat.y, zat.z, 180.0F, 0.0F);
        zero.setNoAi(true);
        level.addFreshEntity(zero);
        g.setSparesTerrain(true);
        int length = Config.G_DEATH_TICKS.get();
        long[] from = {-1};
        Vec3 stood = g.position();
        helper.onEachTick(() -> {
            if (from[0] < 0) {
                helper.assertTrue(g.getHealth() == g.getMaxHealth(), "all his health to begin with");
                zero.strikeWithBeam(g);
                helper.assertTrue(g.isAlive() && g.isDyingAtomic(), "dying on his feet, not fallen");
                g.invulnerableTime = 0;
                helper.assertFalse(g.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), 100.0F), "nothing more hurts him");
                // dead is dead: healed, set to another move or sent away, he goes on dying; saved and loaded too
                g.heal(1.0E6F);
                g.setHealth(g.getMaxHealth());
                helper.assertTrue(g.getHealth() <= 1.0F, "nothing heals him now: " + g.getHealth());
                g.startStomp();
                g.startAtomicBreath(zero);
                helper.assertTrue(g.getAction() == GGhidorahEntity.ACTION_G_DEATH, "no other move cuts it short: " + g.getAction());
                GGhidorahEntity loaded = ModEntities.G_GHIDORAH.get().create(level);
                loaded.load(g.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
                loaded.setHealth(loaded.getMaxHealth());
                helper.assertTrue(loaded.isDyingAtomic() && loaded.getAction() == GGhidorahEntity.ACTION_G_DEATH && loaded.getHealth() <= 1.0F,
                        "saved and loaded, he's still dying");
                loaded.discard();
                from[0] = helper.getTick();
                return;
            }
            long t = helper.getTick() - from[0];
            if (t < length - 1) {
                helper.assertTrue(!g.isRemoved() && g.isDyingAtomic(), "still dying at " + t);
                helper.assertTrue(Math.abs(g.pushSpeed((int) t) - (t < length - GGhidorahEntity.SECOND_PUSH_TICKS ? 0.5 : 1.5)) < 1.0E-6,
                        "driven back at " + g.pushSpeed((int) t) * 20.0 + " blocks a second at " + t);
                if (t == length - 3) {
                    double away = stood.z - g.getZ();
                    helper.assertTrue(away > 40.0 && Math.abs(away - g.pushedFar()) < 1.0, "driven straight back from him: " + away
                            + ", " + g.pushedFar());
                }
                return;
            }
            if (!g.isRemoved()) {
                helper.assertTrue(t <= length + 2, "he should have blown apart by " + length + " ticks");
                return;
            }
            helper.assertTrue(g.lootDrops() == 1, "his loot dropped once, " + g.lootDrops());
            helper.assertTrue(level.getEntitiesOfClass(GGhidorahEntity.class, g.getBoundingBox().inflate(4.0)).isEmpty(), "nothing left of him");
            zero.discard();
            com.npjt25.godzillaminusone.entity.Destruction.stopBlasts(level);
            helper.succeed();
        });
    }

    /**
     * Turned into G-Ghidorah near Minus Zero, he isn't charging where he stands: he flies off from him till he's 150
     * blocks away (gGhidorahWithdrawDistance), comes down there, and only then charges his breath, Minus Zero his too.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_withdraw", timeoutTicks = 1000)
    public static void justTransformedHeFliesOffBeforeTheirClash(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        g.setNoAi(false);
        g.setSparesTerrain(true);
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        Vec3 zat = helper.absoluteVec(new Vec3(4.5, floorY(helper) + 1, 60.5));
        zero.moveTo(zat.x, zat.y, zat.z, 180.0F, 0.0F);
        zero.skipIntro();
        ChunkWaits.notTicking(level, List.of(BlockPos.containing(zat)));
        level.setChunkForced(BlockPos.containing(zat).getX() >> 4, BlockPos.containing(zat).getZ() >> 4, true);
        boolean grief = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
        // (the way he flies: away from Minus Zero, to about 100 blocks north)
        List<BlockPos> way = new java.util.ArrayList<>();
        for (int z = 0; z <= 160; z += 16) {
            way.add(helper.absolutePos(new BlockPos(4, floorY(helper), 4)).offset(0, 0, -z));
        }
        way.forEach(p -> level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true));
        ChunkWaits.notTicking(level, way);
        level.addFreshEntity(zero);
        boolean[] flew = {false};
        // (all of it from one step every tick: the game test framework crashes if a step sets up others)
        boolean[] begun = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 20 || g.isRemoved() && !begun[0]) {
                return;
            }
            if (!begun[0]) {
                begun[0] = true;
                g.fromTransformation(zero);
                helper.assertTrue(g.isWithdrawing() && !g.isRetreating() && !g.isCharging(), "off to face him from further away");
                return;
            }
            flew[0] |= g.isFlying();
            if (helper.getTick() == 900) {
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(grief, level.getServer());
                helper.fail("still not there: flying " + g.isFlying() + ", " + g.position().subtract(zero.position()).horizontalDistance()
                        + " blocks off, his chunk ticking " + level.isPositionEntityTicking(g.blockPosition()) + ", action " + g.getAction());
            }
            if (g.isWithdrawing()) {
                helper.assertFalse(g.isCharging(), "not charging before he's there");
                return;
            }
            double away = g.position().subtract(zero.position()).horizontalDistance();
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(grief, level.getServer());
            helper.assertTrue(flew[0] && away >= Config.G_WITHDRAW_DISTANCE.get() - 5.0 && away < Config.G_WITHDRAW_DISTANCE.get() + 40.0,
                    "about 150 blocks off, " + away + (flew[0] ? "" : ", without flying"));
            helper.assertTrue(g.isCharging() && !g.isFlying(), "down, charging his breath: " + g.getAction());
            level.setChunkForced(BlockPos.containing(zat).getX() >> 4, BlockPos.containing(zat).getZ() >> 4, false);
            way.forEach(p -> level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
            zero.discard();
            g.discard();
            helper.succeed();
        });
    }

    /**
     * Their clash: Minus Zero begins his breath at him and he answers it; he breathes in after Minus Zero has begun to,
     * fires an instant before Minus Zero's beam's out, and it's too late: dying the moment it is, till Minus Zero's
     * second beam ends him.
     */
    @GameTest(template = FLOOR, batch = "gmo_g_clash", timeoutTicks = 620)
    public static void heFiresAnInstantTooLateAndDiesOfBothBeams(GameTestHelper helper) {
        // (up in the open air, along a strip of stone: the tests' own pockets are underground, rock between the two of
        // them, and his beam stops at rock)
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(4, 0, 4)).atY(200);
        List<BlockPos> strip = new java.util.ArrayList<>();
        for (int z = -176; z <= 112; z += 16) {
            strip.add(base.offset(0, 0, z));
        }
        strip.forEach(p -> level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true));
        ChunkWaits.notTicking(level, strip);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-8, -1, -170), base.offset(8, -1, 104))) {
            level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2);
        }
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        g.moveTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        g.setYBodyRot(0.0F);
        g.setSparesTerrain(true);
        g.setHealth(g.getMaxHealth() * 0.25F);
        GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
        Vec3 zat = new Vec3(base.getX() + 0.5, base.getY(), base.getZ() + 86.5);
        zero.moveTo(zat.x, zat.y, zat.z, 180.0F, 0.0F);
        zero.setYBodyRot(180.0F);
        zero.skipIntro();
        BlockPos under = BlockPos.containing(zat).below();
        boolean grief = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
        level.addFreshEntity(zero);
        double[] far = {0.0};
        int[] seen = {-1, -1, -1};     // Minus Zero's charge ticks as G-Ghidorah breathes in, fires and is struck
        // (all of it from one step every tick: the game test framework crashes if a step sets up others)
        boolean[] begun = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() < 40 || g.isRemoved() && !begun[0]) {
                return;
            }
            if (!begun[0]) {
                begun[0] = true;
                helper.assertTrue(level.isPositionEntityTicking(under) && zero.onGround(), "Minus Zero should be on his feet, ticking");
                g.startAtomicBreath(zero);
                helper.assertTrue(zero.isBreathCharging(), "Minus Zero charges as he does");
                helper.assertTrue(g.isClashing() && g.getAction() == GGhidorahEntity.ACTION_G_CHARGE, "he's answering him");
                return;
            }
            int z = zero.getChargeTicks();
            if (helper.getTick() == 610) {
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(grief, level.getServer());
                helper.fail("still there: Minus Zero's charge at " + z + ", G-Ghidorah's action " + g.getAction());
            }
            if (seen[0] < 0 && g.inhale(1.0F) > 0.0F) {
                seen[0] = z;
            }
            if (seen[1] < 0 && g.isFiringAtomic()) {
                seen[1] = z;
            }
            if (seen[2] < 0 && g.isDyingAtomic()) {
                seen[2] = z;
            }
            far[0] = Math.max(far[0], g.pushedFar());
            if (g.isRemoved()) {
                String at = "breathed in at " + seen[0] + ", fired at " + seen[1] + ", struck at " + seen[2] + ", gone at " + z + ", driven " + (int) far[0] + " blocks";
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(grief, level.getServer());
                helper.assertTrue(seen[0] > com.npjt25.godzillaminusone.entity.GodzillaEntity.INHALE_START_TICK && seen[1] > seen[0]
                        && seen[1] < com.npjt25.godzillaminusone.entity.GodzillaEntity.BEAM_START_TICK && seen[2] > seen[1]
                        && seen[2] <= com.npjt25.godzillaminusone.entity.GodzillaEntity.BEAM_START_TICK + 4 && far[0] > 110.0 && far[0] < 125.0
                        && z > com.npjt25.godzillaminusone.entity.GodzillaEntity.SURGE_TICK, at);
                zero.discard();
                for (BlockPos p : BlockPos.betweenClosed(base.offset(-8, -1, -170), base.offset(8, -1, 104))) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
                strip.forEach(p -> level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false));
                com.npjt25.godzillaminusone.entity.Destruction.stopBlasts(level);
                helper.succeed();
            }
        });
    }

    /** Only Minus Zero's beam does it: Minus One's hurts him no more than it does King Ghidorah. */
    @GameTest(template = FLOOR, batch = "gmo_g_minus_one_beam", timeoutTicks = 40)
    public static void minusOnesBeamDoesNotKillHimAtOnce(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        com.npjt25.godzillaminusone.entity.GodzillaEntity one = ModEntities.GODZILLA.get().create(level);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, floorY(helper) + 1, 90.5));
        one.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
        one.setNoAi(true);
        level.addFreshEntity(one);
        one.strikeWithBeam(g);
        helper.assertTrue(g.isAlive() && !g.isDyingAtomic() && g.getHealth() > g.getMaxHealth() * 0.5F, "still up: " + g.getHealth());
        one.discard();
        g.discard();
        helper.succeed();
    }

    /** Killed any other way, he falls as King Ghidorah does (his corpse lies there); and he never transforms again. */
    @GameTest(template = FLOOR, batch = "gmo_g_ordinary_death", timeoutTicks = 40)
    public static void anyOtherDeathIsKingGhidorahsAndHeNeverTransforms(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        ServerLevel level = helper.getLevel();
        g.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), g.getMaxHealth() * 0.85F);
        helper.assertTrue(g.isAlive() && !g.isTransformingToG() && !g.gTransformStarted(), "below a quarter, he doesn't transform again");
        float left = g.getHealth();
        g.heal(1000.0F);
        helper.assertTrue(g.getHealth() == left, "he never heals");
        g.invulnerableTime = 0;
        g.hurt(ModDamageTypes.source(level, ModDamageTypes.TANK_SHELL, null), g.getMaxHealth());
        helper.assertTrue(g.isDeadOrDying() && !g.isDyingAtomic() && !g.isRemoved(), "he falls, and lies there");
        helper.assertFalse(g.corpseGetsUp(), "his corpse never gets up again");
        g.discard();
        helper.succeed();
    }

    /** King Ghidorah's moves are still his (his bites, his stomp), but not the gravity beams or the lift: nobody can have him fire them. */
    @GameTest(template = FLOOR, batch = "gmo_g_inherits", timeoutTicks = 20)
    public static void kingGhidorahsAttacksAreStillHis(GameTestHelper helper) {
        GGhidorahEntity g = spawn(helper, ModEntities.G_GHIDORAH.get());
        g.startBite(KingGhidorahEntity.Head.MIDDLE);
        helper.assertTrue(g.getAction() == KingGhidorahEntity.ACTION_BITE, "his bite");
        g.startStomp();
        helper.assertTrue(g.getAction() == KingGhidorahEntity.ACTION_STOMP, "his stomp");
        net.minecraft.world.entity.animal.Pig pig = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 3, 4);
        pig.moveTo(g.getX(), g.getY(), g.getZ() + 80.0);
        g.startBeam(pig.position());
        g.startLift(pig);
        helper.assertTrue(g.getAction() == KingGhidorahEntity.ACTION_STOMP && !g.canFireBeam(pig), "no gravity beams, no lift: " + g.getAction());
        pig.discard();
        helper.assertFalse(g.finishable(), "not finished off by Minus Zero's finishing beam (his breath kills him its own way)");
        g.discard();
        helper.succeed();
    }
}
