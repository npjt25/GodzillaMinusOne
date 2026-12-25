package com.npjt25.godzillaminusone.gametest;

import com.electronwill.nightconfig.core.file.FileWatcher;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

/**
 * A setting a game test changes holds till it's put back. Forge writes the settings' file each time one's changed, and a thread
 * of its own reads the file in again whenever it's been written: with one test changing settings right after another, what was
 * read could be older than what had just been set, and put it back in the middle of a test (Ghidorah's meteor on again, an
 * encounter's stages their full length). So the game test server doesn't watch the file. (Nothing but that server's touched.)
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SettingsHold {
    private SettingsHold() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        MinecraftForge.EVENT_BUS.unregister(SettingsHold.class);        // (the first tick of the first world, and no more)
        if (!(event.getServer() instanceof GameTestServer)) {
            return;
        }
        for (ModConfig config : ConfigTracker.INSTANCE.fileMap().values()) {
            if (config.getModId().equals(GodzillaMinusOne.MODID) && config.getConfigData() != null) {
                FileWatcher.defaultInstance().removeWatch(config.getFullPath());
                GodzillaMinusOne.LOGGER.info("game tests: {} isn't watched", config.getFileName());
            }
        }
    }
}
