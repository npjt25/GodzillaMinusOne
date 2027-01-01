package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.entity.BoatDecks;
import com.npjt25.godzillaminusone.network.BoatDeckPacket;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.SearchlightEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.SearchlightPacket;
import com.npjt25.godzillaminusone.network.ShinseiMaruPacket;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * The "Vehicle Action" key (R by default, in Controls, Godzilla Minus One) and the Shinsei Maru's gun, client side: the
 * Shinsei Maru's helmsman drops a naval mine over the stern with it, and whoever is at a searchlight switches its lamp
 * off and on. Whoever is in the gunner's seat fires the boat's stern gun by holding right-click: it's automatic, firing
 * as long as the button is held (the game repeats the click every 4 ticks, the gun's rate of fire).
 *
 * <p>Taking her wheel, the view goes to third person at once (from first person; back to first person on leaving the
 * wheel, unless the view's been changed meanwhile), the camera far enough back that all of her is in the picture, stem
 * to stern and keel to masthead, and kept above the water. F5 still changes the view at the wheel: first person, from
 * the wheelhouse, looking out through its windows.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ShinseiMaruControls {
    public static final KeyMapping VEHICLE_ACTION = new KeyMapping("key.godzillaminusone.vehicle_action", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.godzillaminusone");
    /**
     * At her wheel, in third person, the camera looks at her middle from this far away: all of her in the picture
     * (16.5 blocks stem to stern, 6.6 up to her masthead) at the game's field of view, from any side.
     */
    public static final double CAMERA_DISTANCE = 18.0;
    /** Her middle, where the camera looks: this far up from her keel, and forward of her origin. */
    public static final double MIDDLE_UP = 2.6;
    public static final double MIDDLE_FORE = -0.45;
    private static boolean atWheel;
    private static boolean switchedView;


    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || mc.player == null || !(mc.player.getVehicle() instanceof ShinseiMaruEntity boat)
                || boat.getGunner() != mc.player) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        ModNetwork.CHANNEL.sendToServer(new ShinseiMaruPacket(boat.getId(), false));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        thirdPerson(mc, helmsman(mc) != null);
        aboard(mc);
        if (mc.screen == null && mc.player != null && mc.options.keyUse.isDown() && mc.player.getVehicle() instanceof ShinseiMaruEntity boat
                && boat.getGunner() == mc.player) {
            // (held, the game itself only uses it every 4 ticks: the server keeps the gun to its rate of fire)
            ModNetwork.CHANNEL.sendToServer(new ShinseiMaruPacket(boat.getId(), false));
        }
        while (VEHICLE_ACTION.consumeClick()) {
            if (mc.player == null) {
                continue;
            }
            if (mc.player.getVehicle() instanceof ShinseiMaruEntity boat && boat.getControllingPassenger() == mc.player) {
                ModNetwork.CHANNEL.sendToServer(new ShinseiMaruPacket(boat.getId(), true));
            } else if (mc.player.getVehicle() instanceof com.npjt25.godzillaminusone.entity.EmilyEntity plane && plane.getPilot() == mc.player) {
                EmilyControls.nextCruise(plane);
            } else if (mc.player.getVehicle() instanceof SearchlightEntity light && light.getOperator() == mc.player) {
                ModNetwork.CHANNEL.sendToServer(new SearchlightPacket(light.getId()));
            }
        }
    }

    /** The Shinsei Maru this client's player has the wheel of, or null. */
    public static ShinseiMaruEntity helmsman(Minecraft mc) {
        return mc.player != null && mc.player.getVehicle() instanceof ShinseiMaruEntity boat && boat.getControllingPassenger() == mc.player
                ? boat : null;
    }

    /** The boat this client's player is standing on, how far she turned under them last tick, and where on her they were. */
    private static ShinseiMaruEntity deck;
    private static float turned;
    private static ShinseiMaruEntity leftSeat;
    private static Vec3 stood;
    private static int landing;

    /** Everyone aboard is carried along with her (entity.BoatDecks), and the server told where on her this player is. */
    private static void aboard(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            deck = null;
            return;
        }
        // (just up from a seat: put off her where the server had her, some way back at speed, they stay where they stood on her)
        if (mc.player.getVehicle() instanceof ShinseiMaruEntity seat) {
            leftSeat = seat;
            landing = 6;
        } else if (leftSeat != null && landing > 0 && !leftSeat.isRemoved() && !mc.player.isPassenger()) {
            Vec3 on = leftSeat.pose().on(mc.player.position());
            if (stood == null) {
                stood = on.z < ShinseiMaruEntity.GUN_STATION + 2.5 ? new Vec3(0.0, ShinseiMaruEntity.GUN_DECK, ShinseiMaruEntity.GUNNER.z) : ShinseiMaruEntity.DOOR;
            }
            if (Math.hypot(on.x - stood.x, on.z - stood.z) > 1.2) {
                Vec3 back = leftSeat.pose().at(stood);
                mc.player.setPos(back.x, back.y + 0.01, back.z);
                on = stood;
            }
            stood = on;
            landing--;
        } else {
            leftSeat = null;
            stood = null;
        }
        float before = mc.player.getYRot();
        deck = BoatDecks.carryOnScreen(mc.level, mc.player);
        turned = deck == null ? 0.0F : mc.player.getYRot() - before;
        if (deck != null && mc.player.tickCount % 2 == 0) {
            ModNetwork.CHANNEL.sendToServer(new BoatDeckPacket(deck.getId(), Map.of(mc.player.getId(), deck.pose().on(mc.player.position()))));
        }
    }

    /** From the server: where on her everybody is. */
    public static void told(BoatDeckPacket msg) {
        if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(msg.boat()) instanceof ShinseiMaruEntity boat) {
            BoatDecks.told(boat, msg.aboard());
        }
    }

    /** Taking the wheel in first person: third person; leaving it: first person again, if it's still as it was put. */
    private static void thirdPerson(Minecraft mc, boolean helm) {
        if (helm && !atWheel && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            switchedView = true;
        } else if (!helm && atWheel) {
            if (switchedView && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            switchedView = false;
        }
        atWheel = helm;
    }

    /** Where the camera looks at her from, at her wheel in third person: her middle. */
    public static Vec3 middle(ShinseiMaruEntity boat, float partialTick) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, boat.getViewYRot(partialTick));
        return boat.getPosition(partialTick).add(0.0, MIDDLE_UP, 0.0).add(forward.scale(MIDDLE_FORE));
    }

    /** At her wheel, in third person: the camera pulled back to have all of her in the picture, above the water. */
    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (turned != 0.0F && deck != null && camera.getEntity() == Minecraft.getInstance().player && !camera.isDetached()) {
            // (she turns them a tick at a time: the view goes round with her smoothly)
            event.setYaw(event.getYaw() - turned * (1.0F - (float) event.getPartialTick()));
        }
        if (!camera.isDetached() || !(camera.getEntity() instanceof Player player) || !(player.getVehicle() instanceof ShinseiMaruEntity boat)
                || boat.getControllingPassenger() != player) {
            return;
        }
        CameraPlacement.pullBack(camera, boat, middle(boat, (float) event.getPartialTick()), CAMERA_DISTANCE, ClipContext.Fluid.ANY);
    }

    private ShinseiMaruControls() {
    }
}
