package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoGuns;
import com.npjt25.godzillaminusone.entity.TakaoHelm;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Takao's instruments, for whoever has a seat on her: how she is and how she's going at the left, her main battery at
 * the right (green: ready; yellow: coming round or reloading; red: damaged or with her own superstructure in the way; grey:
 * out of action), and her guns' sight in the middle. Not drawn with the HUD hidden (F1), nor with takaoHUD off.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TakaoHud {
    private static final String KEY = "hud.godzillaminusone.takao.";
    private static final int TEXT = 0xE4EAEE;
    private static final int DIM = 0xA4B0B8;
    static final int GREEN = 0x5CE07A;
    static final int YELLOW = 0xF2C94C;
    static final int RED = 0xFF5C4A;
    static final int GREY = 0x8B9298;
    private static final int ROW = 11;

    /** One line of it. */
    public record Line(Component text, int colour) {
    }

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("takao", (gui, graphics, partialTick, width, height) -> draw(graphics, width, height, partialTick));
    }

    public static boolean shown(Minecraft mc) {
        return !mc.options.hideGui && ClientConfig.TAKAO_HUD.get() && mc.player != null && mc.player.getVehicle() instanceof TakaoEntity;
    }

    private static MutableComponent say(String key, Object... with) {
        return Component.translatable(KEY + key, with);
    }

    private static int health(double share) {
        return share > 0.5 ? TEXT : share > 0.25 ? YELLOW : RED;
    }

    /** How she is and how she's going. */
    public static List<Line> lines(TakaoEntity ship) {
        List<Line> out = new ArrayList<>();
        double hull = ship.getHullIntegrity();
        double engines = ship.getEngineIntegrity();
        out.add(new Line(say("hull", percent(hull)), health(hull)));
        out.add(new Line(say("engine", percent(engines)), health(engines)));
        out.add(new Line(say("speed", String.format(Locale.ROOT, "%.1f", Math.abs(ship.getSpeed()) < 0.05 ? 0.0 : ship.getSpeed())), TEXT));
        out.add(new Line(say("throttle", say("throttle." + ship.getThrottle().name().toLowerCase(Locale.ROOT))), TEXT));
        long over = Math.round(Math.abs(ship.getRudder()));
        out.add(new Line(say("rudder", over == 0 ? say("rudder.midships") : say(ship.getRudder() < 0.0 ? "rudder.port" : "rudder.starboard", over)), TEXT));
        out.add(new Line(say("heading", heading(ship.pose().yaw())), TEXT));
        out.add(new Line(say("engines", ship.haveEnginesFailed() ? say("engines.failed") : ship.areEnginesOn() ? ship.getSteam() < 0.95F ? say("engines.starting") : say("engines.running")
                : say("engines.stopped")), ship.haveEnginesFailed() ? RED : ship.areEnginesOn() ? TEXT : YELLOW));
        if (ship.isAnchored()) {
            out.add(new Line(say("anchored"), YELLOW));
        }
        out.add(new Line(say("targeting", say("mode." + ship.getMode().name().toLowerCase(Locale.ROOT))), ship.getMode() == TakaoGuns.Mode.HOLD_FIRE ? DIM : TEXT));
        Entity target = ship.getGunTarget();
        Vec3 aim = TakaoControls.aim();
        if (target != null) {
            out.add(new Line(say("target", target.getDisplayName()), TEXT));
            out.add(new Line(say("distance", Math.round(target.position().distanceTo(ship.pose().pos()))), TEXT));
        } else if (ship.getMode() == TakaoGuns.Mode.MANUAL && aim != null) {
            out.add(new Line(say("target", say("target.manual")), TEXT));
            out.add(new Line(say("distance", Math.round(aim.distanceTo(ship.pose().pos()))), TEXT));
        } else {
            out.add(new Line(say("target", say("target.none")), DIM));
        }
        return out;
    }

    /** Compass degrees: 0 north, 90 east. */
    static int heading(float yaw) {
        return Math.floorMod(Math.round(yaw + 180.0F), 360);
    }

    private static int percent(double share) {
        return share <= 0.0 ? 0 : Math.max(1, (int) Math.round(share * 100.0));
    }

    /** Her five turrets, and how many barrels a broadside would have now. */
    public static List<Line> battery(TakaoEntity ship, int picked) {
        List<Line> out = new ArrayList<>();
        int barrels = 0;
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoGuns.State state = ship.getTurretState(i);
            double health = ship.getTurretHealth(i);
            barrels += state == TakaoGuns.State.READY ? 2 : 0;
            MutableComponent what = state == TakaoGuns.State.RELOADING ? say("state.reloading", String.format(Locale.ROOT, "%.1f", ship.getReload(i) / 20.0F))
                    : say("state." + state.name().toLowerCase(Locale.ROOT));
            MutableComponent line = Component.literal((picked >> i & 1) != 0 ? "» " : "  ").append(say("turret", i + 1, what));
            if (health > 0.0 && health < 0.995) {
                line.append(" " + percent(health) + "%");
            }
            out.add(new Line(line, state == TakaoGuns.State.DISABLED ? GREY : state == TakaoGuns.State.OBSTRUCTED || health < 0.35 ? RED
                    : state == TakaoGuns.State.READY ? GREEN : state == TakaoGuns.State.RESTING ? DIM : YELLOW));
        }
        out.add(new Line(say("broadside", barrels, TakaoShape.TURRETS * 2), barrels == 0 ? DIM : barrels == TakaoShape.TURRETS * 2 ? GREEN : YELLOW));
        return out;
    }

    private static void panel(GuiGraphics graphics, Font font, Component title, List<Line> lines, int x, int y, int wide) {
        int tall = (lines.size() + 1) * ROW + 3;
        graphics.fill(x - 5, y - 5, x + wide + 5, y + tall, 0x780A1016);
        graphics.fill(x - 5, y - 5, x + wide + 5, y - 4, 0xC08FA6B8);
        graphics.drawString(font, title, x, y, 0xC8DCEA, true);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i).text(), x, y + 3 + (i + 1) * ROW, lines.get(i).colour(), true);
        }
    }

    private static int width(Font font, Component title, List<Line> lines) {
        int wide = font.width(title);
        for (Line line : lines) {
            wide = Math.max(wide, font.width(line.text()));
        }
        return wide;
    }

    private static void draw(GuiGraphics graphics, int width, int height, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc) || !(mc.player.getVehicle() instanceof TakaoEntity ship)) {
            return;
        }
        Font font = mc.font;
        Component title = say("title");
        List<Line> lines = lines(ship);
        int seat = ship.seatOf(mc.player);
        if (seat >= 0) {
            lines.add(0, new Line(say("seat." + seat).append("  ·  ").append(say("view." + TakaoControls.name(TakaoControls.view()))), DIM));
        }
        // (half as big as the rest of the screen's, in whole pixels, and smaller still where there's no room: it's her he's
        // to see; up in the corners, clear of her, of the bosses' bars and of the hotbar)
        int wide = Math.max(112, width(font, title, lines));
        Component main = say("battery");
        List<Line> guns = battery(ship, TakaoControls.picked());
        int gunsWide = width(font, main, guns);
        double gui = Math.max(1.0, mc.getWindow().getGuiScale());
        float scale = (float) Math.min(gui <= 2.0 ? 1.0 : Math.ceil(gui / 2.0) / gui, Math.min((width * 0.5F - 24.0F) / Math.max(wide, gunsWide), (height * 0.5F) / ((lines.size() + 2) * ROW)));
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        int w = Math.round(width / scale);
        panel(graphics, font, title, lines, 11, 11, wide);
        panel(graphics, font, main, guns, w - gunsWide - 11, 11, gunsWide);
        graphics.pose().popPose();

        sight(graphics, font, ship, width, height, partialTick);

        Component hint = hint(mc, ship, seat);
        if (hint != null) {
            graphics.drawCenteredString(font, hint, width / 2, height - 84, YELLOW);
        }
    }

    /** What to do next, while there's something that isn't plain. */
    @Nullable
    private static Component hint(Minecraft mc, TakaoEntity ship, int seat) {
        if (ship.isDoomed()) {
            return say("hint.abandon", mc.options.keyShift.getTranslatedKeyMessage());
        }
        if (ship.helmsman() != mc.player) {
            return null;
        }
        if (!ship.areEnginesOn() && ship.getEngineIntegrity() > 0.0F) {
            return say("hint.engines", TakaoControls.ENGINES.getTranslatedKeyMessage());
        }
        if (ship.isAnchored() && ship.getThrottle() != TakaoHelm.Throttle.STOP) {
            return say("hint.anchor", TakaoControls.ANCHOR.getTranslatedKeyMessage());
        }
        return null;
    }

    /** The sight: open in the middle; from the rangefinder, with its scales, the range and how nearly the guns are on. */
    private static void sight(GuiGraphics graphics, Font font, TakaoEntity ship, int width, int height, float partialTick) {
        int x = width / 2;
        int y = height / 2;
        boolean any = false;
        boolean all = true;
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            if ((TakaoControls.picked() >> i & 1) != 0) {
                boolean ready = ship.getTurretState(i) == TakaoGuns.State.READY;
                any |= ready;
                all &= ready;
            }
        }
        int colour = 0xE0000000 | (all ? GREEN : any ? YELLOW : 0xDDE6EC);
        graphics.fill(x - 9, y, x - 3, y + 1, colour);
        graphics.fill(x + 4, y, x + 10, y + 1, colour);
        graphics.fill(x, y + 4, x + 1, y + 10, colour);
        graphics.fill(x, y, x + 1, y + 1, colour);
        if (TakaoControls.view() != TakaoControls.View.FIRE_CONTROL) {
            return;
        }
        int thin = 0xA0DDE6EC;
        int half = Math.min(width, height) * 2 / 5;
        for (int side = -1; side <= 1; side += 2) {
            graphics.fill(side < 0 ? x - half : x + 14, y, side < 0 ? x - 13 : x + half + 1, y + 1, 0x60DDE6EC);
            for (int n = 1; n <= 8; n++) {
                int at = x + side * (12 + (half - 12) * n / 8);
                int tall = n % 4 == 0 ? 5 : n % 2 == 0 ? 3 : 2;
                graphics.fill(at, y - tall, at + 1, y + tall + 1, thin);
            }
        }
        for (int n = 1; n <= 6; n++) {
            int at = y + 12 + (half - 12) * n / 6;
            int out = n % 3 == 0 ? 7 : 4;
            graphics.fill(x - out, at, x + out + 1, at + 1, thin);
        }
        Entity target = ship.getGunTarget();
        Vec3 aim = target != null ? target.position().add(0.0, target.getBbHeight() * 0.5, 0.0) : TakaoControls.aim();
        int row = y + half / 2;
        graphics.drawString(font, say("range", aim == null ? "---" : String.valueOf(Math.round(aim.distanceTo(ship.pose().pos())))), x + 14, row, 0xDDE6EC, true);
        graphics.drawString(font, say("magnified", String.format(Locale.ROOT, "%.1f", TakaoControls.magnified())), x + 14, row + ROW, 0xDDE6EC, true);
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            // (each turret's own bearing, against where the sight's looking)
            Vec3 along = ship.pose(partialTick).out(TakaoGuns.along(ship.getTurretYaw(i, partialTick), 0.0));
            float gun = (float) Math.toDegrees(Math.atan2(-along.x, along.z));
            float apart = Mth.wrapDegrees(gun - Minecraft.getInstance().gameRenderer.getMainCamera().getYRot());
            TakaoGuns.State state = ship.getTurretState(i);
            int c = state == TakaoGuns.State.READY ? GREEN : state == TakaoGuns.State.DISABLED ? GREY : state == TakaoGuns.State.OBSTRUCTED ? RED : YELLOW;
            int at = x + Math.round(Mth.clamp(apart / 45.0F, -1.0F, 1.0F) * half);
            graphics.fill(at, y - half / 2 - 4 - (i % 2) * 3, at + 1, y - half / 2 + 3, 0xFF000000 | c);
            graphics.drawCenteredString(font, String.valueOf(i + 1), at + 1, y - half / 2 - 15 - (i % 2) * 9, c);
        }
        graphics.fill(x - half, y - half / 2 + 4, x + half + 1, y - half / 2 + 5, 0x60DDE6EC);
    }

    private TakaoHud() {
    }
}
