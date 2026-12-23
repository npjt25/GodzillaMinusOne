package com.npjt25.godzillaminusone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.network.EmilyPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Aboard the Emily, client side. The pilot's keys and look reach the server as any passenger's do; here the view is kept
 * to her: turning with her as she turns, its up and down (her nose) kept to what she can do. Holding Free Look (Left
 * Control: the Shinden's key) the view is the pilot's own, all the way round and behind, and she flies on as she was
 * (A and D still steer her); let go, and it swings back to her nose before the mouse has her again.
 *
 * <p>Climbing aboard puts you in third person, 31 blocks behind her and a little over her tail (F5 still changes it, and
 * you're put back in first person as you leave, if that's where you were). The camera eases along after her, comes in
 * closer if there's ground or water in the way (or Godzilla, right behind her: {@link #beforeHim}), and in first person
 * looks out from over her nose, not from inside her.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EmilyControls {
    private static final float EASE_BACK = 0.3F;
    /** What the camera looks at is this far over her keel, and it looks down on it this much (degrees). */
    private static final double FOCUS = 3.6;
    private static final float LOOK_DOWN = 9.0F;
    private static boolean forcedThirdPerson;
    private static EmilyEntity aboard;
    /** What the server's been told: whether we're looking about. */
    private static boolean looking;
    /** Where her nose was pointed when we began to (the view's pitch). */
    private static float nose;
    /** How far back the camera is now (eased: it never jumps in or out). */
    private static double distance;
    private static double distanceO;
    private static double clear;
    /** No nearer to her than this for Godzilla's sake: all of her's still in the frame. */
    private static final double NEAREST = 17.0;
    /** The places on him it's kept clear of, and by how much (blocks). */
    private static final String[] HIM = {"snout", "crown", "neck", "chest", "fin_1", "root_1", "fin_4", "root_4", "fin_2", "root_2", "fin_3", "root_3"};
    private static final double ROOM = 7.0;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        EmilyEntity plane = player != null && player.getVehicle() instanceof EmilyEntity p ? p : null;
        if (plane != aboard) {
            if (plane != null) {
                board(mc, player, plane);
            } else if (forcedThirdPerson) {
                forcedThirdPerson = false;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            }
            aboard = plane;
            looking = false;
        }
        if (plane == null) {
            return;
        }
        distanceO = distance;
        distance += (Math.min(clear, ClientConfig.EMILY_CAMERA_DISTANCE.get()) - distance) * 0.25;
        if (plane.getPilot() == player) {
            steer(mc, player, plane);
        }
    }

    private static void board(Minecraft mc, LocalPlayer player, EmilyEntity plane) {
        player.setYRot(plane.getYRot());
        player.yRotO = plane.getYRot();
        player.setXRot(0.0F);
        player.xRotO = 0.0F;
        player.setYHeadRot(plane.getYRot());
        distance = distanceO = clear = ClientConfig.EMILY_CAMERA_DISTANCE.get();
        if (mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            forcedThirdPerson = true;
        }
    }

    private static void steer(Minecraft mc, LocalPlayer player, EmilyEntity plane) {
        float most = Config.EMILY_MAXIMUM_PITCH.get().floatValue();
        float yaw = Mth.wrapDegrees(plane.getYRot() - player.getYRot());
        if (ShindenControls.FREE_LOOK.isDown() && mc.screen == null) {
            if (!looking) {
                nose = Mth.clamp(player.getXRot(), -most, most);
                tell(plane, true);
            }
            return;
        }
        if (looking) {
            float pitch = nose - player.getXRot();
            if (Math.abs(yaw) < 3.0F && Math.abs(pitch) < 1.0F) {
                player.setXRot(nose);
                tell(plane, false);
            } else {
                player.setXRot(player.getXRot() + pitch * EASE_BACK);
            }
        } else {
            player.setXRot(Mth.clamp(player.getXRot(), -most, most));
        }
        player.setYRot(player.getYRot() + yaw * EASE_BACK);
    }

    private static void tell(EmilyEntity plane, boolean free) {
        looking = free;
        ModNetwork.CHANNEL.sendToServer(new EmilyPacket(plane.getId(), free, false));
    }

    /** Vehicle Action, at her controls: her cruise control's next setting. */
    static void nextCruise(EmilyEntity plane) {
        ModNetwork.CHANNEL.sendToServer(new EmilyPacket(plane.getId(), looking, true));
    }

    /** Whether the view's away from her nose (Free Look held, or still swinging back from it). */
    public static boolean isLooking() {
        return looking;
    }

    /** (Before the screen's shaking and rolling are added, which this leaves as they are.) */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (!(camera.getEntity() instanceof Player player) || !(player.getVehicle() instanceof EmilyEntity plane)) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        if (!camera.isDetached()) {
            CameraPlacement.place(camera, plane.at(EmilyEntity.WINDSCREEN, partialTick));
            vibrate(event, plane, partialTick);
            return;
        }
        boolean front = Minecraft.getInstance().options.getCameraType().isMirrored();
        float pitch = Mth.clamp(event.getPitch() + (front ? 0.0F : LOOK_DOWN), -90.0F, 90.0F);
        event.setPitch(pitch);
        Vec3 focus = plane.getPosition(partialTick).add(0.0, FOCUS, 0.0);
        Vec3 look = Vec3.directionFromRotation(pitch, event.getYaw());
        double wanted = ClientConfig.EMILY_CAMERA_DISTANCE.get();
        // (its corners as well as its middle: it isn't left half in a cliff)
        double free = wanted;
        for (int i = 0; i < 5; i++) {
            Vec3 off = i == 0 ? Vec3.ZERO : new Vec3((i & 1) == 0 ? 0.4 : -0.4, i > 2 ? 0.4 : -0.4, (i & 1) == 0 ? -0.4 : 0.4);
            Vec3 from = focus.add(off);
            HitResult hit = plane.level().clip(new ClipContext(from, from.subtract(look.scale(wanted)), ClipContext.Block.VISUAL,
                    ClipContext.Fluid.ANY, player));
            if (hit.getType() != HitResult.Type.MISS) {
                free = Math.min(free, hit.getLocation().distanceTo(from) - 0.6);
            }
        }
        clear = Math.max(2.0, Math.min(free, beforeHim(plane, focus, look, wanted, partialTick)));
        // (in at once when there's ground in the way, gently for Godzilla, and back out gently)
        double back = Math.min(Math.max(2.0, free), Mth.lerp(partialTick, distanceO, distance));
        CameraPlacement.place(camera, focus.subtract(look.scale(back)));
        vibrate(event, plane, partialTick);
    }

    /**
     * How far back from {@code focus}, looking along {@code look}, the camera can be and still be in front of Godzilla Minus
     * Zero, on her tail, not in the middle of him or of what he throws up ({@code wanted}, if he's nowhere near).
     */
    private static double beforeHim(EmilyEntity plane, Vec3 focus, Vec3 look, double wanted, float partialTick) {
        double room = wanted;
        for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
            if (!(entity instanceof GodzillaMinusZeroEntity zero) || zero.distanceToSqr(plane) > 160.0 * 160.0) {
                continue;
            }
            GodzillaMinusZeroEntity.ChaseView him = zero.chaseView(partialTick);
            if (him == null || him.state().hidden()) {
                continue;
            }
            for (String place : HIM) {
                Vec3 at = him.at(place);
                Vec3 off = at.subtract(focus);
                double back = -off.dot(look);
                if (back > 0.0 && at.y > him.surface() - 2.0 && off.add(look.scale(back)).lengthSqr() < ROOM * ROOM * 2.0) {
                    room = Math.min(room, back - ROOM);
                }
            }
        }
        return Math.max(Math.min(wanted, NEAREST), room);
    }

    /** A very slight tremble at high power. */
    private static void vibrate(ViewportEvent.ComputeCameraAngles event, EmilyEntity plane, float partialTick) {
        float power = Mth.clamp((plane.getDrawnRPM() - 600.0F) / 380.0F, 0.0F, 1.0F);
        if (power <= 0.0F || !ClientConfig.EMILY_CAMERA_VIBRATION.get()) {
            return;
        }
        float t = plane.tickCount + partialTick;
        event.setPitch(event.getPitch() + Mth.sin(t * 2.3F) * 0.05F * power);
        event.setRoll(event.getRoll() + Mth.sin(t * 1.9F + 1.0F) * 0.05F * power);
    }

    /** Her crew lean and pitch with her, so they stay inside her. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderCrew(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity().getVehicle() instanceof EmilyEntity plane)) {
            return;
        }
        float partialTick = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        float yaw = 180.0F - Mth.rotLerp(partialTick, plane.yRotO, plane.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(plane.getNosePitch(partialTick)));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-plane.getBank(partialTick)));
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderCrewDone(RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof EmilyEntity) {
            event.getPoseStack().popPose();
        }
    }

    private EmilyControls() {
    }
}
