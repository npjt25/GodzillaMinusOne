package com.npjt25.godzillaminusone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KaijuBody;
import com.npjt25.godzillaminusone.entity.TakaoDecks;
import com.npjt25.godzillaminusone.entity.TakaoEggs;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.entity.TakaoTile;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.TakaoPacket;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Aboard the Takao, client side: on her decks, walking about her as she goes (your view turning with her); and in one of
 * her seats, at her helm and her guns, seen from any of five cameras. Every key's an order to the server, which heeds
 * only what's that seat's to order ({@link TakaoEntity#order}).
 *
 * <p>W and S work her engine telegraph a notch at a time, A and D her rudder (as any passenger's keys reach the server).
 * Holding the right button lays her guns on what's under the crosshair; the left fires those picked (1 to 5 one turret, 6
 * all of them), Space a broadside. Holding Free Look (Left Control) looks about without moving them, and the view comes
 * back as it's let go.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TakaoControls {
    /** Where she's seen from. */
    public enum View {
        BRIDGE, CHASE, SIDE, FIRE_CONTROL, TURRET;

        boolean outside() {
            return this == CHASE || this == SIDE;
        }
    }

    private static final String CATEGORY = "key.categories.godzillaminusone";
    public static final KeyMapping ENGINES = key("engines", GLFW.GLFW_KEY_R);
    public static final KeyMapping ALL_STOP = key("all_stop", GLFW.GLFW_KEY_X);
    public static final KeyMapping ANCHOR = key("anchor", GLFW.GLFW_KEY_B);
    public static final KeyMapping TARGETING = key("targeting", GLFW.GLFW_KEY_G);
    public static final KeyMapping CAMERA = key("camera", GLFW.GLFW_KEY_V);
    public static final KeyMapping FIRE_CONTROL = key("fire_control", GLFW.GLFW_KEY_C);
    public static final KeyMapping BROADSIDE = key("broadside", GLFW.GLFW_KEY_SPACE);
    public static final KeyMapping SEAT = key("seat", GLFW.GLFW_KEY_N);
    public static final KeyMapping HORN = key("horn", GLFW.GLFW_KEY_H);

    /** Held, W and S move the telegraph on again this often (ticks); and the guns are pointed, and fired, again. */
    private static final int NOTCH = 10;
    private static final int POINT = 2;
    private static final int SHOOT = 8;
    /** How far off the crosshair finds things (blocks); with nothing there, the guns are laid this far off. */
    private static final double SIGHT = 340.0;
    private static final double NOTHING = 250.0;
    private static final int ALL = (1 << TakaoShape.TURRETS) - 1;
    /** How long going from one camera to the next takes (ms). */
    private static final float GLIDE = 700.0F;

    @Nullable
    private static TakaoEntity seated;
    private static int seat = -1;
    @Nullable
    private static CameraType before;
    private static View view = View.CHASE;
    private static View back = View.CHASE;
    private static int picked = ALL;
    private static int upHeld;
    private static int downHeld;
    private static int pointing;
    private static int shooting;
    private static int ticks;
    /** What the guns were last pointed at. */
    @Nullable
    private static Vec3 aim;

    // the cameras
    private static double zoom = 1.0;
    private static double off = 1.0;
    private static double offO = 1.0;
    private static float magnified = 1.0F;
    private static float magnifiedO = 1.0F;
    private static float magnify = 2.0F;
    private static long glideFrom;
    private static Vec3 glideAt = Vec3.ZERO;
    private static float glideYaw;
    private static float glidePitch;
    private static Vec3 lastAt = Vec3.ZERO;
    private static float lastYaw;
    private static float lastPitch;

    // turning with her
    @Nullable
    private static TakaoEntity turningWith;
    private static float turnedTo;
    private static float mouseYaw;
    private static float mousePitch;
    private static boolean mouseKnown;
    // looking about
    private static boolean looking;
    private static float lookYaw;
    private static float lookPitch;

    private static KeyMapping key(String name, int key) {
        return new ContextKeyMapping("key.godzillaminusone.takao_" + name, ModKeyContexts.TAKAO_CREW, key, CATEGORY);
    }

    public static KeyMapping[] keys() {
        return new KeyMapping[] {ENGINES, ALL_STOP, ANCHOR, TARGETING, CAMERA, FIRE_CONTROL, BROADSIDE, SEAT, HORN};
    }

    // ------------------------------------------------------------------ for her instruments, and the in-game checks

    /** The Takao this client's player has a seat on; null: none. */
    @Nullable
    public static TakaoEntity ship() {
        return seated;
    }

    public static View view() {
        return view;
    }

    /** The turrets picked to be pointed and fired (a bit each). */
    public static int picked() {
        return picked;
    }

    @Nullable
    public static Vec3 aim() {
        return aim;
    }

    public static float magnified() {
        return magnified;
    }

    public static boolean isLooking() {
        return looking;
    }

    // ------------------------------------------------------------------ each tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (mc.level == null || me == null) {
            seated = null;
            turningWith = null;
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (seated != null && mc.screen == null) {
                pick(mc, seated);
            }
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        ticks++;
        TakaoEntity aboard = TakaoDecks.carryOnScreen(mc.level, me);
        TakaoEntity ship = me.getVehicle() instanceof TakaoEntity s ? s : null;
        if (ship != seated) {
            if (seated != null) {
                left(mc, me, seated);
            }
            if (ship != null) {
                board(mc, me, ship);
            }
            seated = ship;
        }
        if (ship == null) {
            seat = -1;
            if (aboard != null) {
                climb(mc, me, aboard);
                if (ticks % 2 == 0) {
                    ModNetwork.CHANNEL.sendToServer(new TakaoPacket(aboard, TakaoPacket.Action.DECK, 0, aboard.pose().on(me.position())));
                }
            } else {
                for (TakaoEntity near : TakaoDecks.ships(mc.level)) {
                    climb(mc, me, near);
                }
            }
            return;
        }
        int now = ship.seatOf(me);
        if (now != seat) {
            seat = now;
            if (ship.isGunner(me)) {
                picked = 1 << now - TakaoEntity.GUNNERS;
                look(me, ship, View.TURRET);
            } else {
                picked = ALL;
                if (view == View.TURRET) {
                    look(me, ship, View.CHASE);
                }
            }
        }
        offO = off;
        off += (zoom - off) * 0.3;
        magnifiedO = magnified;
        magnified += ((view == View.FIRE_CONTROL ? magnify : 1.0F) - magnified) * 0.4F;
        CameraType type = view.outside() ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
        if (mc.options.getCameraType() != type) {
            mc.options.setCameraType(type);
        }
        orders(mc, me, ship);
    }

    private static void board(Minecraft mc, LocalPlayer me, TakaoEntity ship) {
        before = mc.options.getCameraType();
        view = View.CHASE;
        glideFrom = 0L;
        zoom = off = offO = 1.0;
        magnified = magnifiedO = 1.0F;
        aim = null;
        looking = false;
        picked = ALL;
        seat = -1;
        me.setYRot(ship.pose().yaw());
        me.yRotO = me.getYRot();
        me.setXRot(DEFAULT_PITCH);
        me.xRotO = DEFAULT_PITCH;
        while (BROADSIDE.consumeClick()) {
            // (whatever was pressed before)
        }
    }

    private static final float DEFAULT_PITCH = 9.0F;

    /** Out of the seat: standing just where it was, on her as she is here. */
    private static void left(Minecraft mc, LocalPlayer me, TakaoEntity ship) {
        if (before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
        looking = false;
        if (!ship.isRemoved() && !ship.isDoomed() && ship.hasDecks() && seat >= 0 && !me.isPassenger() && me.isAlive()) {
            Vec3 at = ship.pose().at(ship.place(seat).add(0.0, 0.02, 0.0));
            if (at.distanceToSqr(me.position()) < 16.0 * 16.0) {
                me.setPos(at.x, at.y, at.z);
                me.setOldPosAndRot();
                me.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    /** Up her side, or a ladder on her: looking up and pushing into her. */
    private static void climb(Minecraft mc, LocalPlayer me, TakaoEntity ship) {
        if (me.horizontalCollision && me.input.up && me.getXRot() < -15.0F && !me.getAbilities().flying && !me.isPassenger()
                && ship.hasDecks() && TakaoDecks.near(me)) {
            Vec3 v = me.getDeltaMovement();
            me.setDeltaMovement(v.x, Math.max(v.y, 0.24), v.z);
            me.fallDistance = 0.0F;
        }
    }

    /** The number keys pick her turrets, not what's in your hand. (Before the game has them.) */
    private static void pick(Minecraft mc, TakaoEntity ship) {
        for (int i = 0; i < mc.options.keyHotbarSlots.length; i++) {
            boolean pressed = false;
            while (mc.options.keyHotbarSlots[i].consumeClick()) {
                pressed = true;
            }
            if (!pressed || mc.player == null || ship.isGunner(mc.player)) {
                continue;
            }
            if (i < TakaoShape.TURRETS) {
                picked = 1 << i;
            } else if (i == TakaoShape.TURRETS) {
                picked = ALL;
            }
        }
    }

    private static void orders(Minecraft mc, LocalPlayer me, TakaoEntity ship) {
        if (mc.screen != null) {
            upHeld = downHeld = 0;
            return;
        }
        upHeld = mc.options.keyUp.isDown() ? upHeld + 1 : 0;
        downHeld = mc.options.keyDown.isDown() ? downHeld + 1 : 0;
        boolean helm = ship.helmsman() == me;
        if (helm && upHeld % NOTCH == 1) {
            order(ship, TakaoPacket.Action.THROTTLE, 1);
        }
        if (helm && downHeld % NOTCH == 1) {
            order(ship, TakaoPacket.Action.THROTTLE, -1);
        }
        while (ALL_STOP.consumeClick()) {
            order(ship, TakaoPacket.Action.THROTTLE, 0);
        }
        while (ENGINES.consumeClick()) {
            order(ship, TakaoPacket.Action.ENGINES, 0);
        }
        while (ANCHOR.consumeClick()) {
            order(ship, TakaoPacket.Action.ANCHOR, 0);
        }
        while (HORN.consumeClick()) {
            order(ship, TakaoPacket.Action.HORN, 0);
        }
        while (TARGETING.consumeClick()) {
            order(ship, TakaoPacket.Action.MODE, 0);
        }
        while (SEAT.consumeClick()) {
            order(ship, TakaoPacket.Action.SEAT, -1);
        }
        while (BROADSIDE.consumeClick()) {
            order(ship, TakaoPacket.Action.BROADSIDE, 0);
        }
        while (CAMERA.consumeClick()) {
            View[] all = View.values();
            look(me, ship, all[(view.ordinal() + 1) % all.length]);
        }
        while (FIRE_CONTROL.consumeClick()) {
            if (view == View.FIRE_CONTROL) {
                look(me, ship, back == View.FIRE_CONTROL ? View.CHASE : back);
            } else {
                look(me, ship, View.FIRE_CONTROL);
            }
        }

        // looking about: the guns stay as they are, and the view's put back after
        boolean free = ShindenControls.FREE_LOOK.isDown();
        float heading = ship.pose().yaw();
        if (free && !looking) {
            looking = true;
            lookYaw = Mth.wrapDegrees(me.getYRot() - heading);
            lookPitch = me.getXRot();
        } else if (!free && looking) {
            float yaw = Mth.wrapDegrees(heading + lookYaw - me.getYRot());
            float pitch = lookPitch - me.getXRot();
            me.setYRot(me.getYRot() + yaw * 0.4F);
            me.setXRot(me.getXRot() + pitch * 0.4F);
            looking = Math.abs(yaw) > 1.5F || Math.abs(pitch) > 1.0F;
        }

        boolean guns = ship.directsGuns(me) || ship.isGunner(me);
        pointing = Math.max(0, pointing - 1);
        shooting = Math.max(0, shooting - 1);
        if (guns && !looking && mc.options.keyUse.isDown() && pointing == 0 && !(me.getMainHandItem().getItem() instanceof SpawnEggItem)) {
            pointing = POINT;
            aim = sighted(mc, me, ship);
            if (aim != null) {
                ModNetwork.CHANNEL.sendToServer(new TakaoPacket(ship, TakaoPacket.Action.AIM, picked, aim));
            }
        }
        if (guns && mc.options.keyAttack.isDown()) {
            if (shooting == 0) {
                shooting = SHOOT;
                order(ship, TakaoPacket.Action.FIRE, picked);
            }
        } else {
            shooting = 0;
        }
    }

    private static void order(TakaoEntity ship, TakaoPacket.Action action, int arg) {
        ModNetwork.CHANNEL.sendToServer(new TakaoPacket(ship, action, arg));
    }

    /** What's under the crosshair: Godzilla, the ground or the sea; or, with nothing there, somewhere off that way. */
    @Nullable
    private static Vec3 sighted(Minecraft mc, LocalPlayer me, TakaoEntity ship) {
        Camera camera = mc.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) {
            return null;
        }
        Vec3 from = camera.getPosition();
        Vec3 look = new Vec3(camera.getLookVector());
        Vec3 to = from.add(look.scale(SIGHT));
        HitResult hit = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, me));
        Vec3 best = hit.getType() == HitResult.Type.MISS ? from.add(look.scale(NOTHING)) : hit.getLocation();
        double near = hit.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : best.distanceToSqr(from);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof GodzillaEntity g && g.isAlive() && g.distanceToSqr(from) < SIGHT * SIGHT * 1.6) {
                KaijuBody.Hit on = KaijuBody.clip(g, from, to);
                if (on != null && on.at().distanceToSqr(from) < near) {
                    near = on.at().distanceToSqr(from);
                    best = on.at();
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ what the game would have done with them

    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && egg(event.getHand())) {
            event.setCanceled(true);
            return;
        }
        if (seated != null && (event.isUseItem() || event.isAttack())) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /**
     * A spawn egg in hand, in a seat of hers, on her deck, or clicking on her: it's used ({@link TakaoEggs}), not her guns
     * or her seats. False: it's not the Takao's business.
     */
    private static boolean egg(InteractionHand hand) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || !(me.getItemInHand(hand).getItem() instanceof SpawnEggItem)) {
            return false;
        }
        TakaoEntity ship = seated;
        Vec3 at = null;
        if (ship != null) {
            at = sighted(mc, me, ship);
        } else if (me.isPassenger()) {
            return false;
        } else if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof TakaoTile tile) {
            ship = tile.getParent();
            at = hit.getLocation();
        } else if (TakaoEggs.isGiants(me.getItemInHand(hand)) && (mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS)) {
            // (a giant's, held up at the sea from her deck)
            ship = TakaoDecks.shipOf(me);
            at = ship == null ? null : sighted(mc, me, ship);
        }
        if (ship == null || at == null) {
            return false;
        }
        // (held down, the game asks again every few ticks: one click, one egg)
        if (ticks - eggAt > 6) {
            ModNetwork.CHANNEL.sendToServer(new TakaoPacket(ship, TakaoPacket.Action.EGG, hand.ordinal(), ship.pose().on(at)));
        }
        eggAt = ticks;
        return true;
    }

    private static int eggAt = -100;

    /** (Space is the broadside's: it doesn't set someone in creative flying in their seat.) */
    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (event.getEntity().getVehicle() instanceof TakaoEntity) {
            event.getInput().jumping = false;
        }
    }

    /** The wheel: nearer to her and further off; in the fire control view, what it magnifies. */
    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (seated == null || Minecraft.getInstance().screen != null) {
            return;
        }
        double by = event.getScrollDelta();
        if (view == View.FIRE_CONTROL) {
            magnify = Mth.clamp((float) (magnify * Math.pow(1.25, by)), 1.0F, 10.0F);
        } else if (view.outside()) {
            zoom = Mth.clamp(zoom * Math.pow(0.9, by), 0.35, 1.7);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (seated != null) {
            event.setCanceled(true);
        }
    }

    /** (Her own sight's drawn instead, in every view: {@link TakaoHud}.) */
    @SubscribeEvent
    public static void onCrosshair(RenderGuiOverlayEvent.Pre event) {
        if (seated != null && event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ turning with her

    /** Each frame, before it's drawn: whoever's aboard is turned as she's turned; and with the sight magnified, the mouse turns it as much less. */
    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (event.phase != TickEvent.Phase.START || me == null || mc.level == null || mc.isPaused()) {
            return;
        }
        TakaoEntity ship = null;
        for (TakaoEntity s : TakaoDecks.ships(mc.level)) {
            if (me.getVehicle() == s || !me.isPassenger() && TakaoDecks.aboard(s, me)) {
                ship = s;
            }
        }
        if (mouseKnown && ship != null && ship == seated && magnified > 1.05F) {
            float keep = 1.0F / magnified - 1.0F;
            turn(me, Mth.wrapDegrees(me.getYRot() - mouseYaw) * keep);
            float up = (me.getXRot() - mousePitch) * keep;
            me.setXRot(me.getXRot() + up);
            me.xRotO += up;
        }
        if (ship != null) {
            float yaw = ship.pose(event.renderTickTime).yaw();
            if (ship == turningWith) {
                turn(me, Mth.wrapDegrees(yaw - turnedTo));
            }
            turnedTo = yaw;
        }
        turningWith = ship;
        mouseYaw = me.getYRot();
        mousePitch = me.getXRot();
        mouseKnown = true;
    }

    private static void turn(LocalPlayer me, float by) {
        if (by == 0.0F) {
            return;
        }
        me.setYRot(me.getYRot() + by);
        me.yRotO += by;
        me.yHeadRot += by;
        me.yHeadRotO += by;
        me.yBodyRot += by;
        me.yBodyRotO += by;
        me.yBob += by;
        me.yBobO += by;
    }

    // ------------------------------------------------------------------ her cameras

    /** On to another camera: it glides there, and looks the way that one's for. */
    private static void look(LocalPlayer me, TakaoEntity ship, View to) {
        if (view != View.FIRE_CONTROL) {
            back = view;
        }
        float yaw = me.getYRot();
        float pitch = me.getXRot();
        float heading = ship.pose().yaw();
        glideAt = lastAt;
        glideYaw = lastYaw;
        glidePitch = lastPitch;
        glideFrom = Util.getMillis();
        switch (to) {
            case BRIDGE -> {
                yaw = heading;
                pitch = 4.0F;
            }
            case CHASE -> {
                yaw = heading;
                pitch = DEFAULT_PITCH;
            }
            case SIDE -> {
                yaw = heading + 90.0F;
                pitch = 3.0F;
            }
            case TURRET -> {
                yaw = heading + ship.getTurretYaw(turret(), 1.0F);
                pitch = 2.0F;
            }
            case FIRE_CONTROL -> {
                // (on what the guns are on, if they're on anything)
                Entity target = ship.getGunTarget();
                Vec3 at = target != null ? target.position().add(0.0, target.getBbHeight() * 0.6, 0.0) : aim;
                if (at != null) {
                    Vec3 d = at.subtract(ship.pose().at(SIGHTS));
                    yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
                } else {
                    pitch = Math.min(pitch, 4.0F);
                }
            }
        }
        view = to;
        looking = false;
        float by = Mth.wrapDegrees(yaw - me.getYRot());
        turn(me, by);
        me.setXRot(pitch);
        me.xRotO = pitch;
        mouseYaw = me.getYRot();
        mousePitch = pitch;
    }

    /** (For the in-game checks.) */
    public static void lookFrom(View to) {
        Minecraft mc = Minecraft.getInstance();
        if (seated != null && mc.player != null) {
            look(mc.player, seated, to);
        }
    }

    /** The turret the turret camera's at: the one picked; with all of them, the first. */
    private static int turret() {
        return picked == ALL || picked == 0 ? 0 : Integer.numberOfTrailingZeros(picked);
    }

    /** Where the bridge's view is from (over its fore edge), and the fire control's (over the rangefinder). */
    private static final Vec3 WINDOWS = new Vec3(0.0, 28.4, 20.4);
    private static final Vec3 SIGHTS = new Vec3(0.0, 34.0, 12.6);
    /** How far behind each turret its camera is (what's behind them is not all alike), and how far over its roof. */
    private static final double[] BEHIND = {11.0, 9.0, 6.0, 9.0, 11.0};
    private static final double OVER = 5.4;

    private static Vec3 from(TakaoEntity ship, TakaoPose pose, float yaw, float partialTick) {
        return switch (view) {
            case BRIDGE -> pose.at(WINDOWS);
            case FIRE_CONTROL -> pose.at(SIGHTS);
            case TURRET -> {
                int i = turret();
                double a = Math.toRadians(ship.getTurretYaw(i, partialTick));
                yield pose.at(-Math.sin(a) * BEHIND[i], TakaoShape.TURRET_UP[i] + TakaoShape.ROOF + OVER, TakaoShape.TURRET_FORWARD[i] - Math.cos(a) * BEHIND[i]);
            }
            case CHASE, SIDE -> {
                // it goes round her at its own height, looking wherever you look: the crosshair's on the sea beyond her, not on her
                double far = Mth.lerp(partialTick, offO, off) * ClientConfig.TAKAO_CAMERA_DISTANCE.get();
                Vec3 out = Vec3.directionFromRotation(0.0F, yaw).scale(view == View.CHASE ? -125.0 : -130.0);
                Vec3 middle = new Vec3(pose.pos().x, ship.waterline(), pose.pos().z);
                Vec3 at = middle.add(out.scale(far)).add(0.0, (view == View.CHASE ? 45.0 : 20.0) * Math.max(far, 0.45), 0.0);
                Vec3 over = middle.add(0.0, 30.0, 0.0);
                HitResult hit = ship.level().clip(new ClipContext(over, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, ship));
                if (hit.getType() != HitResult.Type.MISS) {
                    Vec3 in = at.subtract(over).normalize();
                    at = hit.getLocation().subtract(in.scale(1.0));
                }
                yield new Vec3(at.x, Math.max(at.y, ship.waterline() + 3.0), at.z);
            }
        };
    }

    /** (Before the screen's shaking and rolling are added, which this leaves as they are.) */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (seated == null || !(camera.getEntity() instanceof Player player) || player.getVehicle() != seated) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        TakaoPose pose = seated.pose(partialTick);
        Vec3 at = from(seated, pose, event.getYaw(), partialTick).subtract(pose.pos());
        float yaw = event.getYaw();
        float pitch = event.getPitch();
        float t = glideFrom == 0L ? 1.0F : Mth.clamp((Util.getMillis() - glideFrom) / GLIDE, 0.0F, 1.0F);
        if (t < 1.0F) {
            float ease = t * t * (3.0F - 2.0F * t);
            at = glideAt.lerp(at, ease);
            yaw = Mth.rotLerp(ease, glideYaw, yaw);
            pitch = Mth.lerp(ease, glidePitch, pitch);
            event.setYaw(yaw);
            event.setPitch(pitch);
        }
        lastAt = at;
        lastYaw = yaw;
        lastPitch = pitch;
        CameraPlacement.place(camera, at.add(pose.pos()));
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (seated == null || !event.usedConfiguredFov()) {
            return;
        }
        float m = Mth.lerp((float) event.getPartialTick(), magnifiedO, magnified);
        if (m > 1.001F) {
            double half = Math.tan(Math.toRadians(event.getFOV() * 0.5)) / m;
            event.setFOV(Math.toDegrees(Math.atan(half)) * 2.0);
        }
    }

    /** Her crew lean with her. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderCrew(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity().getVehicle() instanceof TakaoEntity ship)) {
            return;
        }
        TakaoPose pose = ship.pose(event.getPartialTick());
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        float yaw = 180.0F - pose.yaw();
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) pose.pitch()));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) -pose.roll()));
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderCrewDone(RenderLivingEvent.Post<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof TakaoEntity) {
            event.getPoseStack().popPose();
        }
    }

    static String name(View view) {
        return view.name().toLowerCase(Locale.ROOT);
    }

    private TakaoControls() {
    }
}
