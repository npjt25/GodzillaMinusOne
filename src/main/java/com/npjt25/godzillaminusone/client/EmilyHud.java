package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Locale;

/**
 * The Emily's pilot's instruments, at the left of the screen: speed, rpm, altitude, throttle, cruise control, what she's doing, and,
 * running up along the water, how near she is to taking off (by her speed). Not drawn with the HUD hidden (F1), nor with
 * emilyEnableHUD off.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EmilyHud {
    private static final int TEXT = 0xE8F0E0;
    private static final int WARNING = 0xFF6A55;

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("emily", (gui, graphics, partialTick, width, height) -> draw(graphics, height));
    }

    /** Whether they're showing. */
    public static boolean shown(Minecraft mc) {
        return !mc.options.hideGui && ClientConfig.EMILY_ENABLE_HUD.get() && mc.player != null
                && mc.player.getVehicle() instanceof EmilyEntity plane && plane.getPilot() == mc.player;
    }

    /** What they say. */
    public static List<Component> lines(EmilyEntity plane) {
        String key = "hud.godzillaminusone.emily.";
        return List.of(Component.translatable(key + "speed", String.format(Locale.ROOT, "%.1f", plane.getCurrentSpeed())),
                Component.translatable(key + "rpm", Math.round(plane.getCurrentRPM())),
                Component.translatable(key + "altitude", Mth.floor(plane.getAltitude() + 0.01)),
                Component.translatable(key + "throttle", Math.round(plane.getThrottle() * 100.0F)),
                plane.getCruise() > 0 ? Component.translatable(key + "cruise", plane.getCruise()) : Component.translatable(key + "cruise_off"),
                Component.translatable(key + "status", Component.translatable(key + "state." + plane.getFlightState().name().toLowerCase(Locale.ROOT))));
    }

    private static void draw(GuiGraphics graphics, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) {
            return;
        }
        EmilyEntity plane = (EmilyEntity) mc.player.getVehicle();
        Font font = mc.font;
        List<Component> lines = lines(plane);
        int wide = 104;
        for (Component line : lines) {
            wide = Math.max(wide, font.width(line));
        }
        EmilyFlight.State state = plane.getFlightState();
        boolean running = !plane.isAirborne() && state != EmilyFlight.State.LANDING && plane.getCurrentSpeed() > 0.05F;
        int tall = lines.size() * 11 + (running ? 20 : 0);
        int x = 10;
        int y = height / 2 - tall / 2;
        graphics.fill(x - 5, y - 5, x + wide + 5, y + tall + 3, 0x70101810);
        graphics.fill(x - 5, y - 5, x - 4, y + tall + 3, 0xC0B8C8A0);
        for (int i = 0; i < lines.size(); i++) {
            boolean warn = i == lines.size() - 1 && state == EmilyFlight.State.STALL;
            graphics.drawString(font, lines.get(i), x, y + i * 11, warn ? WARNING : TEXT, true);
        }
        if (running) {
            int top = y + lines.size() * 11 + 1;
            float done = plane.getTakeoffProgress();
            graphics.drawString(font, Component.translatable("hud.godzillaminusone.emily.takeoff").append(" " + Math.round(done * 100.0F) + "%"), x, top, TEXT, true);
            graphics.fill(x, top + 11, x + wide, top + 15, 0x90000000);
            graphics.fill(x, top + 11, x + Math.round(wide * done), top + 15, 0xFFE2C34A);
        }
    }

    private EmilyHud() {
    }
}
