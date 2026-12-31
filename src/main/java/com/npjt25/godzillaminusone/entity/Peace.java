package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The mod's monsters on Peaceful: there are none. Those there go as the game's own do, and none comes into the world,
 * however it's brought; whoever tried is told why.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class Peace {
    private static final double TOLD_WITHIN = 200.0;
    private static final int TOLD_EVERY = 1200;
    private static long toldAt = Long.MIN_VALUE / 2;

    /** Whether the monsters leave {@code player} alone: in creative, spectating, or on Peaceful. */
    public static boolean spares(Player player) {
        return player.isCreative() || player.isSpectator() || player.level().getDifficulty() == Difficulty.PEACEFUL;
    }

    public static boolean in(Level level) {
        return level.getDifficulty() == Difficulty.PEACEFUL;
    }

    /** None is let into the world on Peaceful; whoever's near one just spawned is told why it didn't come. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !in(level) || !KaijuEncounterManager.isMonster(e)) {
            return;
        }
        event.setCanceled(true);
        if (event.loadedFromDisk()) {
            return;
        }
        long now = level.getGameTime();
        if (now >= toldAt && now - toldAt < TOLD_EVERY) {
            return;
        }
        toldAt = now;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(e) < TOLD_WITHIN * TOLD_WITHIN) {
                player.sendSystemMessage(Component.translatable("message.godzillaminusone.peaceful", e.getName()));
            }
        }
    }

    private Peace() {
    }
}
