package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Every monster's spawn egg, on every difficulty: what comes out of it is there, and still there after. */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class SpawnEggGameTests {
    /** How long (ticks) each is given to be gone again. */
    private static final int STAYS = 6;

    /** The mod's monsters, and their eggs. */
    public static Map<Supplier<? extends EntityType<?>>, Supplier<? extends Item>> eggs() {
        Map<Supplier<? extends EntityType<?>>, Supplier<? extends Item>> eggs = new LinkedHashMap<>();
        eggs.put(ModEntities.GODZILLA, ModItems.GODZILLA_SPAWN_EGG);
        eggs.put(ModEntities.GODZILLA_MINUS_ZERO, ModItems.GODZILLA_MINUS_ZERO_SPAWN_EGG);
        eggs.put(ModEntities.GHIDORAH, ModItems.GHIDORAH_SPAWN_EGG);
        eggs.put(ModEntities.KING_GHIDORAH, ModItems.KING_GHIDORAH_SPAWN_EGG);
        eggs.put(ModEntities.G_GHIDORAH, ModItems.G_GHIDORAH_SPAWN_EGG);
        eggs.put(ModEntities.ODO_ISLAND_MONSTER, ModItems.ODO_ISLAND_MONSTER_SPAWN_EGG);
        return eggs;
    }

    @GameTest(template = "test_floor", batch = "gmo_eggs_easy", timeoutTicks = 200)
    public static void everyMonstersEggWorksOnEasy(GameTestHelper helper) {
        everyEgg(helper, Difficulty.EASY);
    }

    @GameTest(template = "test_floor", batch = "gmo_eggs_hard", timeoutTicks = 200)
    public static void everyMonstersEggWorksOnHard(GameTestHelper helper) {
        everyEgg(helper, Difficulty.HARD);
    }

    @GameTest(template = "test_floor", batch = "gmo_eggs_peaceful", timeoutTicks = 200)
    public static void everyMonstersEggWorksOnPeaceful(GameTestHelper helper) {
        everyEgg(helper, Difficulty.PEACEFUL);
    }

    private static void everyEgg(GameTestHelper helper, Difficulty difficulty) {
        ServerLevel level = helper.getLevel();
        Difficulty was = level.getDifficulty();
        boolean meteor = Config.METEOR_ENTRANCE.get();
        level.getServer().setDifficulty(difficulty, true);
        Config.METEOR_ENTRANCE.set(false);
        MobGriefing.whenOver(helper, () -> {
            level.getServer().setDifficulty(was, true);
            Config.METEOR_ENTRANCE.set(meteor);
        });
        BlockPos ground = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer();
        List<Map.Entry<Supplier<? extends EntityType<?>>, Supplier<? extends Item>>> eggs = new ArrayList<>(eggs().entrySet());
        List<String> gone = new ArrayList<>();
        int[] t = {0};
        helper.onEachTick(() -> {
            int i = t[0] / STAYS;
            int now = t[0]++ % STAYS;
            if (i >= eggs.size()) {
                if (!gone.isEmpty()) {
                    helper.fail("on " + difficulty.getKey() + ": " + String.join("; ", gone));
                }
                helper.succeed();
                return;
            }
            EntityType<?> type = eggs.get(i).getKey().get();
            if (now == 0) {
                clear(level, type);
                ItemStack egg = new ItemStack(eggs.get(i).getValue().get());
                player.setItemInHand(InteractionHand.MAIN_HAND, egg);
                egg.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(ground).add(0.0, 0.5, 0.0), Direction.UP, ground, false)));
                if (level.getEntities(type, Entity::isAlive).size() != 1) {
                    gone.add(type.toShortString() + " never came out of its egg");
                }
            } else if (now == STAYS - 1) {
                if (level.getEntities(type, Entity::isAlive).isEmpty()) {
                    gone.add(type.toShortString() + " was gone at once");
                }
                clear(level, type);
            }
        });
    }

    private static void clear(ServerLevel level, EntityType<?> type) {
        for (Entity e : new ArrayList<Entity>(level.getEntities(type, e -> true))) {
            e.discard();
        }
    }
}
