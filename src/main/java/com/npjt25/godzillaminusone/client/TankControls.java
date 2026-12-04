package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.TankFirePacket;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The tank's driver, client side: right-click fires the main gun (held, it fires each time it's loaded; whatever is
 * in your hand isn't used), and driving it you see it from behind (third person, forced; the camera pulled back far
 * enough for the whole tank), back to first person when you get out. Driving itself (W/S, A/D, the turret following
 * where you look) is the tank's own (TankEntity).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TankControls {
    /** Ticks between "fire" requests while right-click is held (the tank fires as soon as it's loaded). */
    private static final int REQUEST_INTERVAL = 4;
    /** Driving, the camera looks at the middle of the tank from this far away. */
    static final double CAMERA_DISTANCE = 9.0;
    private static int requestCooldown;
    private static boolean forcedThirdPerson;

    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && driving(Minecraft.getInstance()) != null) {
            event.setCanceled(true);   // (fired from the client tick below, for as long as it's held)
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (requestCooldown > 0) {
            requestCooldown--;
        }
        TankEntity tank = driving(mc);
        thirdPerson(mc, tank != null);
        if (tank == null || mc.screen != null || !mc.options.keyUse.isDown() || requestCooldown > 0) {
            return;
        }
        requestCooldown = REQUEST_INTERVAL;
        ModNetwork.CHANNEL.sendToServer(new TankFirePacket(tank.getId()));
    }

    /** The tank this client's player is driving, or null. */
    static TankEntity driving(Minecraft mc) {
        return mc.player != null && mc.player.getVehicle() instanceof TankEntity tank && tank.getControllingPassenger() == mc.player ? tank : null;
    }

    private static void thirdPerson(Minecraft mc, boolean driving) {
        if (driving && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            forcedThirdPerson = true;
        } else if (!driving && forcedThirdPerson) {
            forcedThirdPerson = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    /** Driving, in third person: the camera pulled back to frame the whole tank (not Minecraft's 4 blocks, inside it). */
    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (!camera.isDetached() || !(camera.getEntity() instanceof Player player) || !(player.getVehicle() instanceof TankEntity tank)) {
            return;
        }
        Vec3 middle = tank.getPosition((float) event.getPartialTick()).add(0.0, 3.0, 0.0);
        CameraPlacement.pullBack(camera, tank, middle, CAMERA_DISTANCE);
    }

    private TankControls() {
    }
}
