package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The mod's monsters on Peaceful. The game does away with every monster there the moment it's spawned; these stay, if
 * somebody spawned them (monstersStayOnPeaceful), but leave players alone. None come by themselves, and those that had go.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class Peace {
    private static final double TOLD_WITHIN = 200.0;
    private static final int TOLD_EVERY = 1200;
    private static long toldAt = Long.MIN_VALUE / 2;

    /** (Mob#shouldDespawnInPeaceful) */
    static boolean endsHim(Mob monster) {
        return !Config.MONSTERS_STAY_ON_PEACEFUL.get()
                || monster.level() instanceof ServerLevel level && KaijuEncounterManager.cameByHimself(level, monster.getUUID());
    }

    /** Whether the monsters leave {@code player} alone: in creative, spectating, or on Peaceful. */
    public static boolean spares(Player player) {
        return player.isCreative() || player.isSpectator() || player.level().getDifficulty() == Difficulty.PEACEFUL;
    }

    /** One spawned on Peaceful: whoever's near is told why he takes no notice of them. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || level.getDifficulty() != Difficulty.PEACEFUL
                || !KaijuEncounterManager.isMonster(e) || !(e instanceof Mob monster) || endsHim(monster)) {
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
