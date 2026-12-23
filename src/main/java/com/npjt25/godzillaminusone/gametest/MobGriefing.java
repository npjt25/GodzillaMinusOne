package com.npjt25.godzillaminusone.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

import java.lang.reflect.Field;

/**
 * The mobGriefing rule off for one test. It's the whole world's: left off by a test that failed part way, it would fail
 * every test after it that breaks blocks. So it's put back as that test ends, however it ends.
 */
final class MobGriefing {
    private MobGriefing() {
    }

    static void off(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean was = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        whenOver(helper, () -> set(level, was));
        set(level, false);
    }

    /** Does {@code putBack} as {@code helper}'s test ends, however it ends. */
    static void whenOver(GameTestHelper helper, Runnable putBack) {
        test(helper).addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {
            }

            @Override
            public void testPassed(GameTestInfo info) {
                putBack.run();
            }

            @Override
            public void testFailed(GameTestInfo info) {
                putBack.run();
            }
        });
    }

    private static void set(ServerLevel level, boolean on) {
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(on, level.getServer());
    }

    /** The test {@code helper} is for (it doesn't say; found by its type, whatever it's called). */
    private static GameTestInfo test(GameTestHelper helper) {
        try {
            for (Field field : GameTestHelper.class.getDeclaredFields()) {
                if (field.getType() == GameTestInfo.class) {
                    field.setAccessible(true);
                    return (GameTestInfo) field.get(helper);
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("no test in its helper");
    }
}
