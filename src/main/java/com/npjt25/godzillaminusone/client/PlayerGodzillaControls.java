package com.npjt25.godzillaminusone.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaStride;
import com.npjt25.godzillaminusone.entity.PlayerGodzilla;
import com.npjt25.godzillaminusone.network.GodzillaMovePacket;
import com.npjt25.godzillaminusone.network.GodzillaMoveRequestPacket;
import com.npjt25.godzillaminusone.network.GodzillaStridePacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Playing as Godzilla (Walkers / ReMorphed: entity.PlayerGodzilla), client side: his moves' keys, a small list of them
 * in the top left corner of the screen (with the breath's recharge time), and his animations on every player playing
 * as him: Walkers draws him in their place but never runs him, so here he's told what they're doing.
 *
 * <p>His moves are ordinary key bindings, the only say in which key does what: Options, Controls, Key Binds, Godzilla
 * Minus One ("Godzilla: Tail Whip" Z, "Scratch" H, "Bite" J, "Roar" K, "Atomic Breath" B, and as Godzilla Minus Zero
 * "Tail Strike" X, "Stomp" Y, and as Minus Zero "Roar 2" I and "Roar 3" O, by default; each is also a command, entity.GodzillaCommands; Walkers' own keys
 * are G, U, R and V, ReMorphed's `), saved with the rest of the game's (options.txt), and the list on screen shows
 * whatever they're bound to. They only count while you're playing as him ({@link ModKeyContexts#GODZILLA_SHAPE}), as
 * whichever of Walkers or ReMorphed made you him: otherwise their keys are free for whatever else is bound to them.
 * One more key ("Godzilla: Walk Through / Climb", M) switches between climbing onto whatever is in his way and walking
 * through it (entity.GodzillaStride), as does the config screen; the list on screen shows which.
 * As him (or King Ghidorah) you see yourself from behind (third person, forced: back to the view you had, first person
 * as a rule, when you change back), the camera pulled far enough back for all of him to be in the picture.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class PlayerGodzillaControls {
    private static final String KEY = "key." + GodzillaMinusOne.MODID + ".godzilla_";
    private static final String CATEGORY = "key.categories.godzillaminusone";
    public static final KeyMapping TAIL_WHIP = key("tail_whip", GLFW.GLFW_KEY_Z);
    public static final KeyMapping SCRATCH = key("scratch", GLFW.GLFW_KEY_H);
    public static final KeyMapping BITE = key("bite", GLFW.GLFW_KEY_J);
    public static final KeyMapping ROAR = key("roar", GLFW.GLFW_KEY_K);
    public static final KeyMapping ATOMIC_BREATH = key("atomic_breath", GLFW.GLFW_KEY_B);
    /** Godzilla Minus Zero's tail strike (PlayerGodzilla.Move.TAIL_STRIKE; as Minus One it does nothing). */
    public static final KeyMapping TAIL_STRIKE = key("tail_strike", GLFW.GLFW_KEY_X);
    /** Walk through things, or climb them (entity.GodzillaStride; ClientConfig.PLAYER_GODZILLA_WALK_THROUGH). */
    public static final KeyMapping STRIDE = key("stride", GLFW.GLFW_KEY_M);
    /** Godzilla Minus Zero's Full Power Atomic Breath (PlayerGodzilla.Move.FULL_POWER; as Minus One it does nothing). */
    public static final KeyMapping FULL_POWER = key("full_power", GLFW.GLFW_KEY_N);
    /** His stomp (PlayerGodzilla.Move.STOMP: the add-on's, his right foot and his left by turns). */
    public static final KeyMapping STOMP = key("stomp", GLFW.GLFW_KEY_Y);
    /** Godzilla Minus Zero's second and third roars from the add-on (his Roar key's is his first; as Minus One they do nothing). */
    public static final KeyMapping ROAR_2 = key("roar_2", GLFW.GLFW_KEY_I);
    public static final KeyMapping ROAR_3 = key("roar_3", GLFW.GLFW_KEY_O);
    /** In the order of PlayerGodzilla.Move (each key asks for the move of its place in it). */
    private static final KeyMapping[] KEYS = {TAIL_WHIP, SCRATCH, BITE, ROAR, ATOMIC_BREATH, TAIL_STRIKE, FULL_POWER, STOMP, ROAR_2, ROAR_3};
    private static final String HUD = "hud." + GodzillaMinusOne.MODID + ".godzilla.";
    private static final float HUD_SCALE = 0.7F;

    private static int clientTicks;
    /** When this player's atomic breath is ready (client ticks), as the server last told us. */
    private static int breathReadyAt;
    /** When this player's Full Power breath is theirs again (client ticks): 3 minutes after it was last over. */
    private static int fullPowerReadyAt;
    /** Players as Minus Zero whose Full Power burns are healing: when they came (client ticks). */
    private static final Map<Integer, Integer> BURNING = new HashMap<>();
    /** Whether this player was one of the giants last tick (Godzilla, Minus Zero, King Ghidorah: seen in third person). */
    private static boolean wasBig;
    /**
     * The view the player had before becoming a giant, put back when they change back (kept from the tick before: Walkers
     * or ReMorphed may switch the view themselves as the shape comes in).
     */
    private static CameraType viewBefore = CameraType.FIRST_PERSON;
    /** Whether this player was Godzilla last tick (on becoming him, the server is told how he gets about). */
    private static boolean wasGodzilla;
    /** Players playing as Godzilla who are charging their breath: when they started (client ticks). */
    private static final Map<Integer, Integer> CHARGING = new HashMap<>();
    /** Players playing as Minus Zero making his tail strike: when they started (client ticks). */
    private static final Map<Integer, Integer> STRIKING = new HashMap<>();
    /** How long the tip of his tail glows in his tail strike: until its snap (GodzillaEntity's TAIL_STRIKE and its snap). */
    private static final int TAIL_GLOW_TICKS = 46;

    private static KeyMapping key(String name, int key) {
        return new KeyMapping(KEY + name, ModKeyContexts.GODZILLA_SHAPE, InputConstants.Type.KEYSYM, key, CATEGORY);
    }


    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clientTicks++;
        Minecraft mc = Minecraft.getInstance();
        boolean godzilla = mc.player != null && Shapes.godzillaOf(mc.player) != null;
        boolean big = mc.player != null && bigShape(mc.player);
        if (big) {
            if (mc.options.getCameraType().isFirstPerson()) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (wasBig) {
            if (mc.player != null) {
                mc.options.setCameraType(viewBefore);
            }
        } else {
            viewBefore = mc.options.getCameraType();
        }
        wasBig = big;
        for (int i = 0; i < KEYS.length; i++) {
            while (KEYS[i].consumeClick()) {
                if (godzilla) {
                    ModNetwork.CHANNEL.sendToServer(new GodzillaMoveRequestPacket(i));
                }
            }
        }
        boolean toggled = false;
        while (STRIDE.consumeClick()) {
            if (godzilla) {
                ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.set(!ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.get());
                ClientConfig.SPEC.save();
                toggled = true;
            }
        }
        if (godzilla && (toggled || !wasGodzilla || clientTicks % 100 == 0)) {
            stride(toggled);
        }
        wasGodzilla = godzilla;
        if (mc.level == null) {
            CHARGING.clear();
            STRIKING.clear();
            return;
        }
        // the charge of a played Godzilla runs as the mob's does: glowing, the beam, cooling down
        for (Iterator<Map.Entry<Integer, Integer>> it = CHARGING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Integer> charge = it.next();
            Entity entity = mc.level.getEntity(charge.getKey());
            GodzillaEntity shape = entity instanceof Player player ? Shapes.godzillaOf(player) : null;
            int t = clientTicks - charge.getValue();
            if (shape == null) {
                it.remove();
            } else if (t >= shape.chargeLength()) {
                shape.setShapeCharge(GodzillaEntity.CHARGE_NONE);
                shape.setShapeFullPower(false);
                it.remove();
            } else {
                if (shape.isFullPower() && t == shape.beamEndTick()) {
                    BURNING.put(charge.getKey(), clientTicks);      // (his Full Power breath's burns, from its end)
                }
                shape.setShapeCharge(t >= shape.beamEndTick() ? GodzillaEntity.CHARGE_COOLING : GodzillaEntity.CHARGE_GLOWING);
                // (his beam stopped by what's in its way, as the mob's: Walkers never ticks him)
                shape.updateBeamReach(t >= GodzillaEntity.BEAM_START_TICK && t < shape.beamEndTick());
            }
        }
        // his Full Power burns: all there for 6 s, then healing (as the mob's)
        for (Iterator<Map.Entry<Integer, Integer>> it = BURNING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Integer> burn = it.next();
            Entity entity = mc.level.getEntity(burn.getKey());
            GodzillaEntity shape = entity instanceof Player player ? Shapes.godzillaOf(player) : null;
            int left = GodzillaEntity.FULL_BURN_HOLD + GodzillaEntity.FULL_BURN_HEAL - (clientTicks - burn.getValue());
            if (shape != null) {
                shape.setShapeFullBurns(left);
            }
            if (shape == null || left <= 0) {
                it.remove();
            }
        }
        // Minus Zero's tail strike: the tip of his tail glowing until the whip has snapped
        for (Iterator<Map.Entry<Integer, Integer>> it = STRIKING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Integer> strike = it.next();
            Entity entity = mc.level.getEntity(strike.getKey());
            GodzillaEntity shape = entity instanceof Player player ? Shapes.godzillaOf(player) : null;
            // (with the add-on's tail swipe as its blow: lit until the swipe has come round)
            boolean over = clientTicks - strike.getValue() >= TAIL_GLOW_TICKS && (shape == null || !shape.isTailWhipping());
            if (shape != null) {
                shape.setShapeTailGlow(!over);
            }
            if (shape == null || over) {
                it.remove();
            }
        }
    }

    /**
     * Tells the server (and this client's own movement) whether he walks through things or climbs them, as the
     * config says; {@code announce}: also says so above the hotbar.
     */
    public static void stride(boolean announce) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) {
            return;
        }
        boolean through = ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.get();
        GodzillaStride.setWalkThrough(mc.player, through);
        ModNetwork.CHANNEL.sendToServer(new GodzillaStridePacket(through));
        if (announce && ClientConfig.SHOW_MESSAGES.get()) {
            mc.player.displayClientMessage(Component.translatable(HUD + (through ? "stride_through" : "stride_climb"))
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }

    /**
     * As Godzilla, in third person: the camera looks at the middle of him from {@link #cameraDistance} away (instead of
     * Minecraft's 4 blocks from the eyes, which is inside him), closer if the ground or a wall is in the way.
     */
    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (!camera.isDetached() || !(camera.getEntity() instanceof Player player) || !bigShape(player)) {
            return;
        }
        Vec3 middle = player.getPosition((float) event.getPartialTick()).add(0.0, player.getBbHeight() * 0.55, 0.0);
        if (GodzillaStride.walksThrough(player)) {
            // walking through things, walls don't pull the camera in to him (he's often half inside one)
            CameraPlacement.place(camera, middle.subtract(new Vec3(camera.getLookVector()).scale(cameraDistance(player))));
            return;
        }
        CameraPlacement.pullBack(camera, player, middle, cameraDistance(player));
    }

    /**
     * How far back the camera has to be for all of him, tail and all, to fit in the picture (King Ghidorah: his wings
     * too, spread over twice as wide as he's tall).
     */
    static double cameraDistance(Player player) {
        double distance = Math.max(4.0, player.getBbHeight() * 1.3 + 6.0);
        return Shapes.ghidorahOf(player) != null ? distance * 1.15 : distance;
    }

    /**
     * Whether {@code player} is playing as one of the giants (Godzilla, Minus Zero, King Ghidorah): seen from behind
     * (third person, forced), the camera pulled back to fit all of him in.
     */
    public static boolean bigShape(Player player) {
        return Shapes.godzillaOf(player) != null || Shapes.ghidorahOf(player) != null;
    }

    /** Before a player is drawn: if they're Godzilla, he's got ready to be drawn as them. */
    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        GodzillaEntity shape = Shapes.godzillaOf(event.getEntity());
        if (shape != null) {
            shape.prepareAsShape(event.getEntity());
        }
    }

    /** A move by a player playing as Godzilla (or the recharge time of this player's breath). */
    public static void handle(GodzillaMovePacket msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.player != null && msg.playerId() == mc.player.getId()) {
            breathReadyAt = clientTicks + msg.breathCooldown();
        }
        if (msg.move() < 0 || !(mc.level.getEntity(msg.playerId()) instanceof Player player)) {
            return;
        }
        GodzillaEntity shape = Shapes.godzillaOf(player);
        if (shape == null) {
            return;
        }
        shape.prepareAsShape(player);
        if (msg.animation().equals(PlayerGodzilla.SWIPE_LEFT) || msg.animation().equals(PlayerGodzilla.SWIPE_RIGHT)) {
            // (the add-on's tail swipe: played from its own clock, his body turning through it)
            shape.startShapeWhip(player, msg.animation().equals(PlayerGodzilla.SWIPE_LEFT));
        } else if (!msg.animation().isEmpty()) {
            shape.playShapeMove(msg.animation());
        }
        if (msg.move() == PlayerGodzilla.Move.TAIL_STRIKE.ordinal()) {
            STRIKING.put(player.getId(), clientTicks);
            shape.setShapeTailGlow(true);
        }
        if (msg.move() == PlayerGodzilla.Move.FULL_POWER.ordinal()) {
            CHARGING.put(player.getId(), clientTicks);
            shape.setShapeFullPower(true);
            shape.setShapeCharge(GodzillaEntity.CHARGE_GLOWING);
            if (player == mc.player) {
                fullPowerReadyAt = clientTicks + shape.chargeLength() + GodzillaEntity.FULL_POWER_COOLDOWN;
            }
        }
        if (msg.move() == PlayerGodzilla.Move.ATOMIC_BREATH.ordinal()) {
            CHARGING.put(player.getId(), clientTicks);
            shape.setShapeFullPower(false);
            shape.setShapeCharge(GodzillaEntity.CHARGE_GLOWING);
            if (player == mc.player) {
                // (the recharge starts once the breath is over)
                breathReadyAt = clientTicks + msg.breathCooldown();
            }
        }
    }

    /** His moves and their keys, small, in the top left corner, while you're playing as him. */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || Shapes.godzillaOf(mc.player) == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        graphics.pose().pushPose();
        graphics.pose().translate(4.0F, 4.0F, 0.0F);
        graphics.pose().scale(HUD_SCALE, HUD_SCALE, 1.0F);
        int y = 0;
        graphics.drawString(mc.font, Component.translatable(HUD + "title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), 0, y, 0xFFFFFF);
        y += 11;
        String[] names = {"tail_whip", "scratch", "bite", "roar"};
        for (int i = 0; i < names.length; i++) {
            graphics.drawString(mc.font, line(KEYS[i], Component.translatable(HUD + names[i])), 0, y, 0xFFFFFF);
            y += 10;
        }
        graphics.drawString(mc.font, line(STOMP, Component.translatable(HUD + "stomp")), 0, y, 0xFFFFFF);
        y += 10;
        GodzillaEntity shape = Shapes.godzillaOf(mc.player);
        if (!shape.tailStrikes()) {
            // (Minus One: his entrance roar)
            graphics.drawString(mc.font, line(ROAR_2, Component.translatable(HUD + "entrance_roar")), 0, y, 0xFFFFFF);
            y += 10;
        }
        if (shape.tailStrikes()) {
            graphics.drawString(mc.font, line(TAIL_STRIKE, Component.translatable(HUD + "tail_strike")), 0, y, 0xFFFFFF);
            y += 10;
            graphics.drawString(mc.font, line(ROAR_2, Component.translatable(HUD + "roar_2")), 0, y, 0xFFFFFF);
            y += 10;
            graphics.drawString(mc.font, line(ROAR_3, Component.translatable(HUD + "roar_3")), 0, y, 0xFFFFFF);
            y += 10;
        }
        Component breath;
        Integer charging = CHARGING.get(mc.player.getId());
        int left = breathReadyAt - clientTicks;
        if (charging != null && clientTicks - charging < shape.beamEndTick()) {
            breath = Component.translatable(HUD + "charging").withStyle(ChatFormatting.AQUA);
        } else if (left > 0) {
            int seconds = (left + 19) / 20;
            breath = Component.translatable(HUD + "recharging", seconds / 60, String.format("%02d", seconds % 60)).withStyle(ChatFormatting.GRAY);
        } else {
            breath = Component.translatable(HUD + "ready").withStyle(ChatFormatting.GREEN);
        }
        graphics.drawString(mc.font, line(ATOMIC_BREATH, Component.translatable(HUD + "atomic_breath").append(": ").append(breath)), 0, y, 0xFFFFFF);
        y += 10;
        if (shape.hasFullPower()) {
            Component full;
            int wait = fullPowerReadyAt - clientTicks;
            if (charging != null && shape.isFullPower() && clientTicks - charging < shape.beamEndTick()) {
                full = Component.translatable(HUD + "charging").withStyle(ChatFormatting.AQUA);
            } else if (wait > 0) {
                int seconds = (wait + 19) / 20;
                full = Component.translatable(HUD + "recharging", seconds / 60, String.format("%02d", seconds % 60)).withStyle(ChatFormatting.GRAY);
            } else {
                full = Component.translatable(HUD + "ready").withStyle(ChatFormatting.GREEN);
            }
            graphics.drawString(mc.font, line(FULL_POWER, Component.translatable(HUD + "full_power").append(": ").append(full)), 0, y, 0xFFFFFF);
            y += 10;
        }
        boolean through = ClientConfig.PLAYER_GODZILLA_WALK_THROUGH.get();
        graphics.drawString(mc.font, line(STRIDE, Component.translatable(HUD + "stride").append(": ")
                .append(Component.translatable(HUD + (through ? "stride_through_short" : "stride_climb_short")).withStyle(ChatFormatting.AQUA))),
                0, y, 0xFFFFFF);
        graphics.pose().popPose();
    }

    private static Component line(KeyMapping key, Component name) {
        return Component.literal("[").append(key.getTranslatedKeyMessage()).append("] ").withStyle(ChatFormatting.YELLOW).append(name.copy()
                .withStyle(style -> style.getColor() == null ? style.withColor(ChatFormatting.WHITE) : style));
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        CHARGING.clear();
        STRIKING.clear();
        BURNING.clear();
        fullPowerReadyAt = 0;
        wasBig = false;
        viewBefore = CameraType.FIRST_PERSON;
        breathReadyAt = 0;
        wasGodzilla = false;
    }

    private PlayerGodzillaControls() {
    }
}
