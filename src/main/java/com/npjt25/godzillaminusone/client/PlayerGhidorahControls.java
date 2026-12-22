package com.npjt25.godzillaminusone.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.network.GhidorahBreathPacket;
import com.npjt25.godzillaminusone.network.GhidorahMovePacket;
import com.npjt25.godzillaminusone.network.GhidorahMoveRequestPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Playing as King Ghidorah (Walkers / ReMorphed: entity.PlayerGhidorah), client side: his moves' keys, a small list of
 * them in the top left corner (with his beams' and his lift's recharge times), and his animations on every player
 * playing as him (Walkers draws him in their place but never runs him: here he's told what they're doing, where they
 * look, whether they fly).
 *
 * <p>His moves are ordinary key bindings (Options, Controls, Key Binds, Godzilla Minus One: "King Ghidorah: Bite" J,
 * "Stomp" H, "Tail Whip" Z, "Roar" K, "Gravity Beams" B, "Lift" X, by default; each is also a command,
 * /kingghidorah ...), counting only while you're playing as him ({@link ModKeyContexts#GHIDORAH_SHAPE}), so they can
 * share Godzilla's keys. Playing as G-Ghidorah, all of them are his too, and "Triple Atomic Breath" (N; /kingghidorah
 * breath): his three beams drawn where the server has them end (GhidorahBreathPacket). He flies: double-tap Jump, as in creative (Jump climbs, Sneak dives). As him you see yourself
 * from behind (third person, forced; back to first person when you change back), the camera pulled back far enough
 * for all of him, wings and all, to be in the picture (client.PlayerGodzillaControls, shared with Godzilla).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PlayerGhidorahControls {
    private static final String KEY = "key." + GodzillaMinusOne.MODID + ".ghidorah_";
    private static final String CATEGORY = "key.categories.godzillaminusone";
    public static final KeyMapping BITE = key("bite", GLFW.GLFW_KEY_J);
    public static final KeyMapping STOMP = key("stomp", GLFW.GLFW_KEY_H);
    public static final KeyMapping TAIL_WHIP = key("tail_whip", GLFW.GLFW_KEY_Z);
    public static final KeyMapping ROAR = key("roar", GLFW.GLFW_KEY_K);
    public static final KeyMapping GRAVITY_BEAM = key("gravity_beam", GLFW.GLFW_KEY_B);
    public static final KeyMapping LIFT = key("lift", GLFW.GLFW_KEY_X);
    /** G-Ghidorah's alone: his triple atomic breath (as King Ghidorah it does nothing). */
    public static final KeyMapping ATOMIC_BREATH = key("atomic_breath", GLFW.GLFW_KEY_N);
    /** In the order of PlayerGhidorah.Move (each key asks for the move of its place in it). */
    private static final KeyMapping[] KEYS = {BITE, STOMP, TAIL_WHIP, ROAR, GRAVITY_BEAM, LIFT, ATOMIC_BREATH};
    private static final String[] NAMES = {"bite", "stomp", "tail_whip", "roar", "gravity_beam", "lift"};
    private static final String HUD = "hud." + GodzillaMinusOne.MODID + ".ghidorah.";
    private static final float HUD_SCALE = 0.7F;

    private static int clientTicks;
    /** When this player's gravity beams and lift are ready (client ticks), as the server last told us. */
    private static int beamReadyAt;
    private static int liftReadyAt;
    /** This player's beams blazing (or lifting) until then (client ticks). */
    private static int firingUntil;
    /** When this player's triple atomic breath (as G-Ghidorah) is ready, and it's under way until then (client ticks). */
    private static int breathReadyAt;
    private static int breathingUntil;

    private static KeyMapping key(String name, int key) {
        return new KeyMapping(KEY + name, ModKeyContexts.GHIDORAH_SHAPE, InputConstants.Type.KEYSYM, key, CATEGORY);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clientTicks++;
        Minecraft mc = Minecraft.getInstance();
        boolean ghidorah = mc.player != null && Shapes.ghidorahOf(mc.player) != null;
        for (int i = 0; i < KEYS.length; i++) {
            while (KEYS[i].consumeClick()) {
                if (ghidorah) {
                    ModNetwork.CHANNEL.sendToServer(new GhidorahMoveRequestPacket(i));
                }
            }
        }
    }

    /** Before a player is drawn: if they're King Ghidorah, he's got ready to be drawn as them. */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        KingGhidorahEntity shape = Shapes.ghidorahOf(event.getEntity());
        if (shape != null) {
            shape.prepareAsShape(event.getEntity());
        }
    }

    /** A move by a player playing as King Ghidorah (or this player's recharge times). */
    public static void handle(GhidorahMovePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.player != null && msg.playerId() == mc.player.getId()) {
            beamReadyAt = clientTicks + msg.beamCooldown();
            liftReadyAt = clientTicks + msg.liftCooldown();
            if (msg.action() == KingGhidorahEntity.ACTION_BEAM || msg.action() == KingGhidorahEntity.ACTION_LIFT) {
                firingUntil = clientTicks + KingGhidorahEntity.shapeActionTicks(msg.action());
            } else if (msg.action() < 0) {
                firingUntil = 0;
            }
        }
        if (msg.action() < 0 || !(mc.level.getEntity(msg.playerId()) instanceof Player player)) {
            return;
        }
        KingGhidorahEntity shape = Shapes.ghidorahOf(player);
        if (shape != null) {
            shape.prepareAsShape(player);
            shape.playShapeAction(msg.action());
        }
    }

    /** A player playing as G-Ghidorah at his triple atomic breath: what he's at, on his shape, and where his beams end. */
    public static void handle(GhidorahBreathPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.player != null && msg.playerId() == mc.player.getId()) {
            breathReadyAt = clientTicks + msg.cooldown();
            if (msg.action() < 0) {
                breathingUntil = 0;
            } else if (msg.action() == GGhidorahEntity.ACTION_G_CHARGE) {
                breathingUntil = clientTicks + msg.charge() + msg.fire() + msg.recover();
            }
        }
        if (mc.level.getEntity(msg.playerId()) instanceof Player player && Shapes.ghidorahOf(player) instanceof GGhidorahEntity shape) {
            shape.prepareAsShape(player);
            shape.setShapeBreath(msg);
        }
    }

    /** His moves and their keys, small, in the top left corner, while you're playing as him. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || Shapes.ghidorahOf(mc.player) == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.pose().pushPose();
        graphics.pose().translate(4.0F, 4.0F, 0.0F);
        graphics.pose().scale(HUD_SCALE, HUD_SCALE, 1.0F);
        int y = 0;
        boolean g = Shapes.ghidorahOf(mc.player) instanceof GGhidorahEntity;
        graphics.drawString(mc.font, Component.translatable(HUD + (g ? "title_g" : "title")).withStyle(g ? ChatFormatting.AQUA : ChatFormatting.GOLD,
                ChatFormatting.BOLD), 0, y, 0xFFFFFF);
        y += 11;
        for (int i = 0; i < 4; i++) {
            graphics.drawString(mc.font, line(KEYS[i], Component.translatable(HUD + NAMES[i])), 0, y, 0xFFFFFF);
            y += 10;
        }
        if (!g) {
            // (G-Ghidorah has no gravity beams, nor the lift)
            graphics.drawString(mc.font, line(GRAVITY_BEAM, Component.translatable(HUD + "gravity_beam").append(": ").append(state(beamReadyAt, firingUntil))),
                    0, y, 0xFFFFFF);
            y += 10;
            graphics.drawString(mc.font, line(LIFT, Component.translatable(HUD + "lift").append(": ").append(state(liftReadyAt, firingUntil))), 0, y, 0xFFFFFF);
            y += 10;
        } else {
            graphics.drawString(mc.font, line(ATOMIC_BREATH, Component.translatable(HUD + "atomic_breath").append(": ")
                    .append(state(breathReadyAt, breathingUntil))), 0, y, 0xFFFFFF);
            y += 10;
        }
        graphics.drawString(mc.font, Component.literal("[").append(mc.options.keyJump.getTranslatedKeyMessage()).append(" x2] ")
                .withStyle(ChatFormatting.YELLOW).append(Component.translatable(HUD + "fly").withStyle(ChatFormatting.WHITE)), 0, y, 0xFFFFFF);
        graphics.pose().popPose();
    }

    /** Ready, firing, or how long till it's ready again. */
    private static Component state(int readyAt, int busyUntil) {
        if (clientTicks < busyUntil) {
            return Component.translatable(HUD + "firing").withStyle(ChatFormatting.GOLD);
        }
        int left = readyAt - clientTicks;
        if (left > 0) {
            return Component.translatable(HUD + "recharging", (left + 19) / 20).withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable(HUD + "ready").withStyle(ChatFormatting.GREEN);
    }

    private static Component line(KeyMapping key, Component name) {
        return Component.literal("[").append(key.getTranslatedKeyMessage()).append("] ").withStyle(ChatFormatting.YELLOW).append(name.copy()
                .withStyle(style -> style.getColor() == null ? style.withColor(ChatFormatting.WHITE) : style));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        beamReadyAt = 0;
        liftReadyAt = 0;
        firingUntil = 0;
        breathReadyAt = 0;
        breathingUntil = 0;
    }

    private PlayerGhidorahControls() {
    }
}
