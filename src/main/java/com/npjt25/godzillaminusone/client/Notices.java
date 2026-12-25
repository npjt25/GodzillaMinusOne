package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * What the mod says of its own accord, over the hotbar or in the chat ("Black Rain?", a bomb on its way, a ship sinking, what your keys
 * do in a seat): shown, or not, as this player's settings have it (showModMessages, showBlackRainMessage). What's been asked for (a command's
 * answer, the radar's reading) is always shown.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class Notices {
    private static final String OURS = "message." + GodzillaMinusOne.MODID + ".";
    private static final String PENDING = "entity." + GodzillaMinusOne.MODID + ".ghidorah.resurrection_pending";

    @SubscribeEvent
    public static void onMessage(ClientChatReceivedEvent.System event) {
        if (!shown(event.getMessage())) {
            event.setCanceled(true);
        }
    }

    public static boolean shown(Component message) {
        if (!(message.getContents() instanceof TranslatableContents said)) {
            return true;
        }
        String key = said.getKey();
        if (!key.startsWith(OURS) && !key.equals(PENDING)) {
            return true;
        }
        return ClientConfig.SHOW_MESSAGES.get()
                && (!key.equals(OURS + "black_rain") || ClientConfig.SHOW_BLACK_RAIN_MESSAGE.get() && ClientConfig.BLACK_RAIN.get() && ClientConfig.BLACK_RAIN_AFTER_BREATH.get());
    }

    private Notices() {
    }
}
