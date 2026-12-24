package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.EmilyEffects;
import com.npjt25.godzillaminusone.client.EmilyHud;
import com.npjt25.godzillaminusone.client.EmilySounds;
import com.npjt25.godzillaminusone.client.ShindenControls;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.EmilyFlight;
import com.npjt25.godzillaminusone.item.EmilyItem;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * The Emily, in the game (CI's client job), flown by the player's own keys: put down on a long lake, boarded (third
 * person, 31 blocks back), W held till she's off the water and climbing, the pilot's instruments, a turn, a look behind,
 * and coming down again.
 */
final class EmilyScenes {
    /** Where she's put down: she heads south, up the lake. */
    private static final BlockPos AT = new BlockPos(6000, -61, 6000);
    private static final int HALF = 34;
    private static final int BACK = 40;
    private static final int ALONG = 640;
    private static final double SURFACE = -61.0 + 8.0 / 9.0;

    private EmilyScenes() {
    }

    private static EmilyEntity plane() {
        return find(EmilyEntity.class);
    }

    /** The camera beside her ({@code eye}, {@code target}: to starboard, up, forward of her) for {@code n} ticks, as she goes. */
    private static void beside(String name, Vec3 eye, Vec3 target, int n) {
        during("emily: " + name, n, () -> {
            EmilyEntity plane = plane();
            if (plane == null) {
                return "she's not there";
            }
            Vec3 fore = Vec3.directionFromRotation(0.0F, plane.getYRot());
            Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
            Vec3 from = plane.position();
            view(from.add(right.scale(eye.x)).add(0.0, eye.y, 0.0).add(fore.scale(eye.z)),
                    from.add(right.scale(target.x)).add(0.0, target.y, 0.0).add(fore.scale(target.z)));
            return null;
        }, () -> String.valueOf(plane() == null ? null : EmilyHud.lines(plane()).stream().map(net.minecraft.network.chat.Component::getString).toList()));
    }

    private static void game() {
        once("emily: the game's own camera", () -> {
            view(null, null);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
    }

    static void script() {
        Minecraft mc = Minecraft.getInstance();
        commands("time set 6000", "weather clear");
        once("emily: seeing 12 chunks", () -> {
            mc.options.renderDistance().set(12);
            mc.options.simulationDistance().set(12);
        });
        Vec3 at = new Vec3(AT.getX() + 0.5, SURFACE, AT.getZ() + 0.5);
        camera("emily: the lake", at.add(-34.0, 14.0, 34.0), at.add(0.0, 3.0, 0.0), 70);
        waitTicks(40);
        for (int strip = -BACK; strip < ALONG; strip += 40) {
            int from = strip;
            server("emily: the lake, from " + from, level -> {
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                for (int z = from; z < from + 40; z++) {
                    for (int x = -HALF; x <= HALF; x++) {
                        for (int y = -2; y <= 0; y++) {
                            level.setBlock(pos.set(AT.getX() + x, AT.getY() + y, AT.getZ() + z), Blocks.WATER.defaultBlockState(), 18);
                        }
                    }
                }
            });
        }
        waitTicks(60);
        server("emily: put down on the water", level -> {
            if (EmilyItem.place(level, at, 0.0F, null) == null) {
                throw new IllegalStateException("no room for her");
            }
        });
        until("emily: she's there", () -> plane() != null, 100);
        waitTicks(60);
        shot("emily_01_afloat");
        check("emily: afloat at her waterline, still", () -> {
            EmilyEntity plane = plane();
            double y = plane.getY() + EmilyEntity.DRAFT - SURFACE;
            return Math.abs(y) < 0.1 && plane.position().subtract(at).horizontalDistance() < 0.2 && plane.getFlightState() == EmilyFlight.State.ENGINE_OFF
                    ? null : "at " + plane.position() + ", " + plane.getFlightState();
        });
        beside("from the side", new Vec3(-34.0, 6.0, 0.0), new Vec3(0.0, 3.0, 0.0), 2);
        shot("emily_02_side");
        beside("her bow", new Vec3(9.0, 5.0, 24.0), new Vec3(0.0, 3.0, 5.0), 2);
        shot("emily_03_bow");
        once("emily: camera back", () -> {
            view(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        });

        server("emily: aboard", level -> {
            var player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.startRiding(only(level), true);
        });
        until("emily: in the pilot's seat", () -> mc.player != null && mc.player.getVehicle() instanceof EmilyEntity, 60);
        waitTicks(20);
        once("emily: HUD on", () -> mc.options.hideGui = false);
        waitTicks(5);
        check("emily: third person at once, about 31 blocks back", () -> {
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
            double away = eye.distanceTo(plane().position().add(0.0, 3.6, 0.0));
            return mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && Math.abs(away - 31.0) < 1.5 && eye.y - SURFACE > 6.0 && eye.y - SURFACE < 11.0
                    ? null : String.format("%s, %.1f away, %.1f over the water", mc.options.getCameraType(), away, eye.y - SURFACE);
        });
        check("emily: her instruments show", () -> EmilyHud.shown(mc) ? null : "not shown");
        shot("emily_04_pilot_view");
        once("emily: W down", () -> mc.options.keyUp.setDown(true));
        float[] most = {0.0F};
        double[] last = {Double.NaN};
        during("emily: gathering way", 60, () -> smooth(last), () -> "smooth");
        shot("emily_05_gathering_way");
        during("emily: up on her step", 80, () -> smooth(last), () -> "smooth");
        check("emily: spray, and one of each of her loops", () -> {
            int loops = EmilySounds.playing(plane());
            return EmilyEffects.thrown() > 0 && loops >= 2 && loops <= 4 ? null : EmilyEffects.thrown() + " particles, " + loops + " loops";
        });
        shot("emily_06_planing");
        beside("planing, from ahead", new Vec3(20.0, 5.0, 26.0), new Vec3(0.0, 2.5, 0.0), 40);
        shot("emily_07_planing_from_ahead");
        beside("her nose coming up, from the side", new Vec3(-36.0, 4.0, 2.0), new Vec3(0.0, 3.0, 0.0), 30);
        shot("emily_08_rotating");
        until("emily: off the water by herself", () -> plane() != null && plane().isAirborne(), 120);
        beside("just off", new Vec3(-34.0, 1.0, 6.0), new Vec3(0.0, 3.0, 0.0), 14);
        shot("emily_09_off_the_water");
        game();
        waitTicks(10);      // (the pause a picture makes over)
        once("emily: how she moves, from here", () -> last[0] = Double.NaN);
        during("emily: climbing", 60, () -> smooth(last), () -> "smooth");
        shot("emily_10_climbing");
        // (and in a game that sticks every so often, as one with a mod like the Physics Mod in it does: what the server's sent
        // meanwhile is all read at once then, and as many ticks go by at once)
        waitTicks(10);
        once("emily: how she moves, the game sticking", () -> last[0] = Double.NaN);
        int[] ticks = {0};
        during("emily: climbing, the game sticking", 90, () -> {
            if (++ticks[0] % 15 == 0) {
                stick(ticks[0] % 30 == 0 ? 260 : 160);
            }
            return smooth(last);
        }, () -> "smooth");
        // (the frames she'd have been missing from, flying into what isn't built yet)
        check("emily: drawn all the way, on this client", () -> plane().drawn ? null : "not drawn; filled in " + com.npjt25.godzillaminusone.client.render.EmilyUnbuilt.filled());
        once("emily: D down", () -> mc.options.keyRight.setDown(true));
        during("emily: turning right", 40, () -> {
            most[0] = Math.max(most[0], plane() == null ? 0.0F : plane().getBank(1.0F));
            return null;
        }, () -> "leaned " + most[0] + " degrees");
        shot("emily_11_turning");
        check("emily: she leans into it", () -> most[0] > 18.0F && most[0] < 24.5F && plane().getYRot() > 10.0F ? null : "leaned " + most[0] + ", heading " + plane().getYRot());
        // (her right wing goes down: its aileron up, the left one's down)
        beside("turning right, her right aileron", new Vec3(20.0, 9.0, -8.0), new Vec3(15.5, 4.8, 0.5), 3);
        shot("emily_15_right_aileron");
        beside("turning right, her left aileron", new Vec3(-20.0, 9.0, -8.0), new Vec3(-15.5, 4.8, 0.5), 3);
        shot("emily_16_left_aileron");
        beside("turning right, her tail", new Vec3(5.0, 9.0, -23.0), new Vec3(0.0, 5.0, -13.0), 3);
        shot("emily_17_tail");
        game();
        once("emily: D up", () -> mc.options.keyRight.setDown(false));
        waitTicks(50);
        float[] heading = {0.0F};
        once("emily: Free Look, round behind", () -> {
            heading[0] = plane().getYRot();
            ShindenControls.FREE_LOOK.setDown(true);
        });
        waitTicks(3);
        once("emily: look behind", () -> {
            LocalPlayer player = mc.player;
            player.setYRot(plane().getYRot() + 180.0F);
            player.setXRot(20.0F);
        });
        waitTicks(25);
        shot("emily_12_looking_behind");
        check("emily: looking about doesn't turn her nor dip her nose", () -> Math.abs(Mth.wrapDegrees(plane().getYRot() - heading[0])) < 1.0F
                && Math.abs(plane().getNosePitch(1.0F)) < 1.5F ? null : "heading " + heading[0] + " to " + plane().getYRot() + ", nose " + plane().getNosePitch(1.0F));
        once("emily: Free Look up", () -> ShindenControls.FREE_LOOK.setDown(false));
        waitTicks(40);
        check("emily: the view's back on her nose", () -> Math.abs(Mth.wrapDegrees(mc.player.getYRot() - plane().getYRot())) < 3.0F ? null : "it's not");
        beside("in the air, from ahead", new Vec3(16.0, 6.0, 24.0), new Vec3(0.0, 3.5, 2.0), 4);
        shot("emily_13_flying");
        once("emily: W up", () -> mc.options.keyUp.setDown(false));

        // back to the lake, and down
        // (another of her: there's nothing loaded for her to be moved to, till the player's back there)
        server("emily: back to the lake", level -> {
            serverPlayer(level).stopRiding();
            level.getEntitiesOfClass(EmilyEntity.class, new AABB(AT).inflate(4000.0)).forEach(Entity::discard);
            serverPlayer(level).teleportTo(at.x, SURFACE + 7.0, at.z + 20.0);
        });
        waitTicks(100);
        server("emily: over the lake again, low", level -> {
            EmilyEntity plane = com.npjt25.godzillaminusone.registry.ModEntities.EMILY.get().create(level);
            plane.moveTo(at.x, SURFACE + 7.0, at.z + 20.0, 0.0F, 0.0F);
            plane.flight().flying = true;
            plane.flight().speed = 27.0;
            plane.flight().rpm = 600.0;
            level.addFreshEntity(plane);
            serverPlayer(level).startRiding(plane, true);
        });
        until("emily: aboard her again", () -> mc.player != null && mc.player.getVehicle() instanceof EmilyEntity, 60);
        waitTicks(5);
        game();
        once("emily: nose down a little", () -> mc.player.setXRot(6.0F));
        until("emily: down on the water", () -> plane() != null && plane().isOnWater(), 200);
        waitTicks(4);
        shot("emily_14_coming_down");
        waitTicks(200);
        check("emily: stopped, afloat", () -> plane().isOnWater() && plane().getCurrentSpeed() < 2.0F
                && Math.abs(plane().getY() + EmilyEntity.DRAFT - SURFACE) < 0.3 ? null : "at " + plane().position() + ", " + plane().getCurrentSpeed());
        server("emily: ashore", level -> {
            serverPlayer(level).stopRiding();
            level.getEntitiesOfClass(EmilyEntity.class, new AABB(AT).inflate(2000.0)).forEach(Entity::discard);
        });
        waitTicks(10);
        check("emily: first person again", () -> mc.options.getCameraType().isFirstPerson() ? null : "still " + mc.options.getCameraType());
        once("emily: frames the game left her out of", () -> log("emily: drawn in " + com.npjt25.godzillaminusone.client.render.EmilyUnbuilt.filled()
                + " frames the game left her out of"));
        once("emily: HUD off", () -> mc.options.hideGui = true);
    }

    /** She never jumps on the screen: tick to tick, no more than her speed and a bit. */
    private static String smooth(double[] last) {
        EmilyEntity plane = plane();
        if (plane == null) {
            return "she's gone";
        }
        double moved = plane.position().subtract(plane.xo, plane.yo, plane.zo).length();
        String wrong = !Double.isNaN(last[0]) && Math.abs(moved - last[0]) > 0.6 ? String.format("moved %.2f, then %.2f", last[0], moved) : null;
        last[0] = moved;
        return wrong;
    }

    private static void stick(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static EmilyEntity only(ServerLevel level) {
        return level.getEntitiesOfClass(EmilyEntity.class, new AABB(AT).inflate(2000.0)).get(0);
    }
}
