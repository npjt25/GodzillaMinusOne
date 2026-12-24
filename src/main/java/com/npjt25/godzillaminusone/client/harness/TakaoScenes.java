package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.TakaoControls;
import com.npjt25.godzillaminusone.client.TakaoEffects;
import com.npjt25.godzillaminusone.client.TakaoHud;
import com.npjt25.godzillaminusone.client.TakaoSounds;
import com.npjt25.godzillaminusone.client.render.EmilyUnbuilt;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KaijuBody;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoFate;
import com.npjt25.godzillaminusone.entity.TakaoGuns;
import com.npjt25.godzillaminusone.entity.TakaoHelm;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.entity.TakaoShellEntity;
import com.npjt25.godzillaminusone.entity.TakaoTile;
import com.npjt25.godzillaminusone.item.TakaoItem;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServerAtTickEnd;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.look;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * The Takao, in the game (CI's takao and takao-shaders jobs), on a sea as far as anyone goes: afloat, boarded with a right
 * click on her side, sailed and fought by the player's own keys, walked about on under way, hurt, sunk, and torn apart by
 * Godzilla Minus Zero's breath. (What she does by the figures is in gametest.TakaoGameTests.)
 */
final class TakaoScenes {
    private static final double SURFACE = -1.0 + 8.0 / 9.0;
    private static final Vec3 AT = new Vec3(0.5, SURFACE, 0.5);
    /** How many times slower than real her guns fire here (there's no graphics card to draw them with). */
    private static final int PACE = 4;

    /** When she was last looked at ({@link #smooth}), how long this machine's still catching up, and how many ticks were judged. */
    private static long looked;
    private static int catchingUp;
    private static int steady;

    private TakaoScenes() {
    }

    private static TakaoEntity ship() {
        return find(TakaoEntity.class);
    }

    private static TakaoEntity ship(ServerLevel level) {
        for (Entity e : level.getAllEntities()) {
            if (e instanceof TakaoEntity ship && !ship.isRemoved()) {
                return ship;
            }
        }
        throw new IllegalStateException("she's not there");
    }

    private static GodzillaMinusZeroEntity zero(ServerLevel level) {
        for (Entity e : level.getAllEntities()) {
            if (e instanceof GodzillaMinusZeroEntity zero && !zero.isRemoved()) {
                return zero;
            }
        }
        throw new IllegalStateException("he's not there");
    }

    private static void press(KeyMapping key) {
        once("takao: " + key.getName() + " pressed", () -> KeyMapping.click(key.getKey()));
    }

    private static void hold(KeyMapping key, boolean down) {
        once("takao: " + key.getName() + (down ? " down" : " up"), () -> key.setDown(down));
    }

    /** The camera by her ({@code eye}, {@code target}: to starboard, up from the water, forward of her middle) for {@code n} ticks, going along with her. */
    private static void beside(String name, Vec3 eye, Vec3 target, int n) {
        during("takao: " + name, n, () -> along(eye, target), () -> "seen");
    }

    private static String along(Vec3 eye, Vec3 target) {
        TakaoEntity ship = ship();
        if (ship == null) {
            return "she's not there";
        }
        TakaoPose level = new TakaoPose(new Vec3(ship.getX(), SURFACE, ship.getZ()), ship.pose().yaw(), 0.0, 0.0);
        view(level.at(eye), level.at(target));
        return null;
    }

    private static void game() {
        once("takao: the game's own camera", () -> view(null, null));
    }

    private static void placed(String what) {
        server("takao: put down" + what, level -> {
            TakaoItem.Placed placed = TakaoItem.place(level, AT, 0.0F, null);
            if (placed.ship() == null) {
                throw new IllegalStateException("not put down: " + placed.trouble());
            }
        });
        until("takao: she's there" + what, () -> ship() != null, 100);
    }

    private static String instruments() {
        List<String> said = new ArrayList<>();
        TakaoHud.lines(ship()).forEach(line -> said.add(line.text().getString()));
        TakaoHud.battery(ship(), TakaoControls.picked()).forEach(line -> said.add(line.text().getString()));
        return String.join(" | ", said);
    }

    private static int ready(TakaoEntity ship) {
        int n = 0;
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            n += ship.getTurretState(i) == TakaoGuns.State.READY ? 1 : 0;
        }
        return n;
    }

    /** She never jumps on the screen: from tick to tick, no more than her speed, and a bit. */
    private static String smooth(Vec3[] last) {
        // (this machine stopped for a moment, building or drawing: she's a while catching up with the server after; judged
        // where it keeps up, in the job without shaders)
        long at = System.nanoTime();
        if (looked != 0L && at - looked > 250_000_000L) {
            catchingUp = 25;
        }
        looked = at;
        TakaoEntity ship = ship();
        if (ship == null) {
            return "she's gone";
        }
        Vec3 now = ship.pose().pos();
        String wrong = null;
        if (last[0] != null && --catchingUp <= 0) {
            steady++;
            double moved = now.subtract(last[0]).length();
            if (moved > Math.abs(ship.getSpeed()) / 20.0 + 0.6) {
                wrong = String.format("moved %.2f in a tick, at %.1f blocks a second", moved, ship.getSpeed());
            }
        }
        last[0] = now;
        return wrong;
    }

    static void script() {
        Minecraft mc = Minecraft.getInstance();
        commands("gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "time set 6000", "weather clear");
        once("takao: seeing 16 chunks", () -> {
            mc.options.renderDistance().set(16);
            mc.options.simulationDistance().set(14);
            mc.options.hideGui = true;
        });

        // ------------------------------------------------------------ afloat
        camera("takao: from her port bow", AT.add(95.0, 34.0, 150.0), AT.add(0.0, 11.0, 6.0), 60);
        waitTicks(100);
        placed("");
        waitTicks(60);
        shot("takao_01_afloat");
        check("takao: at her waterline, still, all of her drawn", () -> {
            TakaoEntity ship = ship();
            return Math.abs(ship.getY() - SURFACE) < 0.1 && ship.position().subtract(AT).horizontalDistance() < 0.1 && !ship.areEnginesOn()
                    && ship.getMode() == TakaoGuns.Mode.HOLD_FIRE ? null : "at " + ship.position() + ", " + ship.getMode();
        });
        camera("takao: broadside on", AT.add(128.0, 16.0, 0.0), AT.add(0.0, 13.0, 0.0), 56);
        waitTicks(30);
        shot("takao_02_side");
        camera("takao: her bridge and foremast", AT.add(34.0, 36.0, 52.0), AT.add(0.0, 25.0, 8.0), 60);
        waitTicks(30);
        shot("takao_03_bridge");
        camera("takao: her funnels, from aft", AT.add(-46.0, 36.0, -62.0), AT.add(0.0, 13.0, -14.0), 65);
        waitTicks(30);
        shot("takao_04_funnels");
        camera("takao: under the water", AT.add(48.0, -12.0, 84.0), AT.add(0.0, -3.0, 30.0), 70);
        waitTicks(30);
        shot("takao_05_hull_under_water");

        // ------------------------------------------------------------ aboard, by a right click on her side
        server("takao: by her side", level -> {
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            double half = TakaoShape.get().halfBeam(20.0, true);
            Vec3 at = ship(level).pose().at(-half - 3.0, 2.4, 20.0);
            Vec3 to = ship(level).pose().at(-half, 3.4, 20.0);
            float[] angles = look(at.add(0.0, 1.62, 0.0), to);
            player.teleportTo(level, at.x, at.y, at.z, angles[0], angles[1]);
        });
        waitTicks(20);
        check("takao: her side's under the crosshair", () -> mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof TakaoTile ? null
                : "it's " + mc.hitResult.getType() + " at " + mc.hitResult.getLocation() + ", from " + mc.player.getEyePosition());
        once("takao: right click", () -> KeyMapping.click(mc.options.keyUse.getKey()));
        until("takao: aboard, at her helm", () -> mc.player.getVehicle() instanceof TakaoEntity ship && ship.helmsman() == mc.player, 60);
        once("takao: HUD on", () -> mc.options.hideGui = false);
        waitTicks(25);
        check("takao: seen from about 125 blocks behind her, 45 up", () -> {
            Vec3 on = ship().pose().on(mc.gameRenderer.getMainCamera().getPosition());
            log(String.format("takao: the camera's at %.1f to starboard, %.1f up, %.1f forward", on.x, on.y, on.z));
            return TakaoControls.view() == TakaoControls.View.CHASE && Math.abs(on.x) < 25.0 && on.y > 30.0 && on.y < 60.0 && on.z < -95.0 && on.z > -150.0 ? null
                    : TakaoControls.view() + ", from " + on;
        });
        once("takao: her instruments", () -> log("takao: " + instruments()));
        shot("takao_06_captain");

        // ------------------------------------------------------------ under way
        press(TakaoControls.ENGINES);
        until("takao: her engines running", () -> ship().areEnginesOn(), 40);
        hold(mc.options.keyUp, true);
        until("takao: her telegraph at full ahead", () -> ship().getThrottle() == TakaoHelm.Throttle.FULL, 90);
        hold(mc.options.keyUp, false);
        Vec3[] last = {null};
        during("takao: gathering way", 200, () -> smooth(last), () -> "smooth (" + steady + " ticks judged)");
        check("takao: it's stayed at full, she's moving, and her engines and wake are heard", () -> {
            int loops = TakaoSounds.playing(ship());
            return ship().getThrottle() == TakaoHelm.Throttle.FULL && ship().getSpeed() > 2.0 && loops >= 1 ? null
                    : ship().getThrottle() + ", " + ship().getSpeed() + " blocks a second, " + loops + " loops";
        });
        shot("takao_07_gathering_way");
        server("takao: up to speed", level -> ship(level).helm().speed = 15.6);
        waitTicks(60);
        once("takao: from here", () -> {
            last[0] = null;
            looked = 0L;
            steady = 0;
        });
        during("takao: at full speed", 60, () -> smooth(last), () -> "smooth (" + steady + " ticks judged)");
        check("takao: her wake", () -> TakaoEffects.thrown() > 0 ? null : "no spray at all");
        shot("takao_08_full_speed");
        beside("at full speed, from ahead", new Vec3(-46.0, 13.0, 140.0), new Vec3(0.0, 9.0, 40.0), 30);
        shot("takao_09_bow_wave");
        beside("at full speed, from above and behind", new Vec3(60.0, 70.0, -165.0), new Vec3(0.0, 0.0, -30.0), 30);
        shot("takao_10_wake");
        game();
        hold(mc.options.keyRight, true);
        waitTicks(110);
        check("takao: her rudder's hard over to starboard, she's turning, and leaning out of it", () -> {
            TakaoEntity ship = ship();
            log(String.format("takao: rudder %.1f, turning %.2f degrees a second, leaning %.2f", ship.getRudder(), ship.getTurning(), ship.pose().roll()));
            return Math.abs(ship.getRudder()) > 34.0 && Math.abs(ship.getTurning()) > 1.0 ? null : "rudder " + ship.getRudder() + ", turning " + ship.getTurning();
        });
        shot("takao_11_turning");
        hold(mc.options.keyRight, false);

        // her cameras
        TakaoControls.View[] views = {TakaoControls.View.BRIDGE, TakaoControls.View.SIDE, TakaoControls.View.FIRE_CONTROL, TakaoControls.View.TURRET};
        for (TakaoControls.View to : views) {
            once("takao: " + to + " view", () -> TakaoControls.lookFrom(to));
            waitTicks(25);
            check("takao: " + to + " view", () -> TakaoControls.view() == to ? null : "it's " + TakaoControls.view());
            shot("takao_12_view_" + to.name().toLowerCase(java.util.Locale.ROOT));
        }
        press(TakaoControls.CAMERA);
        waitTicks(25);
        check("takao: the camera key goes round to her bridge", () -> TakaoControls.view() == TakaoControls.View.BRIDGE ? null : "it's " + TakaoControls.view());

        // ------------------------------------------------------------ walked about on, under way
        press(TakaoControls.ALL_STOP);
        until("takao: all stop", () -> ship().getThrottle() == TakaoHelm.Throttle.STOP, 60);
        server("takao: at half speed", level -> {
            TakaoEntity ship = ship(level);
            ship.helm().speed = 8.0;
            ship.setThrottle(TakaoHelm.Throttle.HALF);
        });
        waitTicks(60);
        server("takao: out of the seat, onto her main deck", level -> {
            ServerPlayer player = serverPlayer(level);
            player.stopRiding();
            player.setGameMode(GameType.SURVIVAL);
            TakaoEntity ship = ship(level);
            double floor = TakaoShape.get().floor(6.5, 36.0, 8.0);
            Vec3 at = ship.pose().at(6.5, floor + 0.1, 36.0);
            player.teleportTo(level, at.x, at.y, at.z, ship.pose().yaw(), 6.0F);
        });
        waitTicks(30);
        Vec3[] stood = {null};
        once("takao: where on her", () -> stood[0] = ship().pose().on(mc.player.position()));
        during("takao: stood on her deck, under way", 60, () -> {
            Vec3 on = ship().pose().on(mc.player.position());
            return on.distanceTo(stood[0]) < 0.3 ? null : "slid from " + stood[0] + " to " + on;
        }, () -> "still at " + stood[0]);
        check("takao: on her feet's level, on the ground", () -> mc.player.onGround() && ship().getSpeed() > 5.0 ? null
                : "on the ground: " + mc.player.onGround() + ", at " + ship().getSpeed() + " blocks a second");
        shot("takao_13_on_deck");
        hold(mc.options.keyUp, true);
        waitTicks(40);
        hold(mc.options.keyUp, false);
        waitTicks(10);
        check("takao: walked forward along her deck", () -> {
            Vec3 on = ship().pose().on(mc.player.position());
            double walked = on.z - stood[0].z;
            return walked > 5.0 && walked < 13.0 && Math.abs(on.y - stood[0].y) < 1.5 ? null : "from " + stood[0] + " to " + on;
        });
        Vec3[] here = {null};
        once("takao: where, on this client", () -> here[0] = ship().pose().on(mc.player.position()));
        checkServerAtTickEnd("takao: the server has the player where this client does", level -> {
            Vec3 on = ship(level).pose().on(serverPlayer(level).position());
            return on.distanceTo(here[0]) < 0.8 ? null : "here at " + here[0] + ", there at " + on;
        });
        beside("the one on her deck, from beside her", new Vec3(24.0, 11.0, 50.0), new Vec3(5.0, 7.0, 44.0), 6);
        shot("takao_14_on_deck_from_beside");
        game();
        server("takao: put inside her deckhouse", level -> {
            TakaoEntity ship = ship(level);
            Vec3 at = ship.pose().at(6.5, 6.3, 19.0);
            serverPlayer(level).teleportTo(level, at.x, at.y, at.z, ship.pose().yaw(), 6.0F);
        });
        waitTicks(30);
        check("takao: put out on deck again, not dropped through her", () -> {
            Vec3 on = ship().pose().on(mc.player.position());
            return on.y > 6.0 && on.y < 16.0 && Math.abs(on.x) < 10.0 && on.z > 9.0 && on.z < 30.0 && mc.player.onGround() ? null : "at " + on;
        });

        SpawnScenes.aboard();

        // ------------------------------------------------------------ her guns
        server("takao: her captain again, and Godzilla abeam", level -> {
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            TakaoEntity ship = ship(level);
            ship.setThrottle(TakaoHelm.Throttle.STOP);
            ship.helm().speed = 0.0;
            player.startRiding(ship, true);
            GodzillaEntity g = ModEntities.GODZILLA.get().create(level);
            Vec3 at = ship.pose().at(-125.0, 0.0, 14.0);
            // (on a shoal, so he stands there, the sea up to his thighs)
            BlockPos shoal = BlockPos.containing(at.x, SURFACE - 12.0, at.z);
            for (BlockPos p : BlockPos.betweenClosed(shoal.offset(-22, 0, -22), shoal.offset(22, 0, 22))) {
                level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            }
            g.moveTo(at.x, shoal.getY() + 1.0, at.z, ship.pose().yaw() - 90.0F, 0.0F);
            g.setYBodyRot(g.getYRot());
            g.setYHeadRot(g.getYRot());
            g.skipIntro();
            g.setNoAi(true);
            level.addFreshEntity(g);
        });
        until("takao: he's there, and she's stopped", () -> mc.player.getVehicle() instanceof TakaoEntity && find(GodzillaEntity.class) != null && ship().getSpeed() < 0.1, 100);
        waitTicks(20);
        press(TakaoControls.TARGETING);
        until("takao: her guns by hand", () -> ship().getMode() == TakaoGuns.Mode.MANUAL, 40);
        once("takao: the side view, at him", () -> TakaoControls.lookFrom(TakaoControls.View.FIRE_CONTROL));
        waitTicks(25);
        hold(mc.options.keyUse, true);
        during("takao: pointing her guns at him", 60, TakaoScenes::pointAtHim, () -> "aimed at " + TakaoControls.aim());
        until("takao: all five turrets ready", () -> {
            pointAtHim();
            return ready(ship()) == TakaoShape.TURRETS;
        }, 400);
        once("takao: her instruments, ready", () -> log("takao: " + instruments()));
        shot("takao_15_fire_control");
        hold(mc.options.keyUse, false);
        once("takao: from outside", () -> TakaoControls.lookFrom(TakaoControls.View.SIDE));
        beside("her guns trained on him", new Vec3(-58.0, 26.0, 108.0), new Vec3(-4.0, 9.0, 18.0), 20);
        shot("takao_16_trained");

        slow(PACE);
        int[] volleys = {0};
        float[] health = {0.0F};
        once("takao: before it", () -> {
            volleys[0] = TakaoEffects.volleys();
            health[0] = find(GodzillaEntity.class).getHealth();
        });
        press(TakaoControls.BROADSIDE);
        until("takao: her first turret fires", () -> along(new Vec3(-58.0, 26.0, 108.0), new Vec3(-4.0, 9.0, 18.0)) == null && TakaoEffects.volleys() > volleys[0], 60);
        waitTicks(1);
        shot("takao_17_first_salvo");
        until("takao: all of them have", () -> TakaoEffects.volleys() >= volleys[0] + TakaoShape.TURRETS, 60);
        waitTicks(1);
        shot("takao_18_broadside");
        beside("the smoke of it", new Vec3(-70.0, 40.0, 120.0), new Vec3(-4.0, 9.0, 0.0), 20);
        shot("takao_19_smoke");
        slow(1);
        waitTicks(40);
        check("takao: it hurt him", () -> {
            float now = find(GodzillaEntity.class).getHealth();
            float most = find(GodzillaEntity.class).getMaxHealth();
            log(String.format("takao: the broadside cost him %.2f%% of his health", (health[0] - now) / most * 100.0F));
            return health[0] - now > most * 0.035F ? null : "it cost him " + (health[0] - now) + " of " + most;
        });
        check("takao: no more shells about than there should be", () -> {
            int n = 0;
            for (Entity e : mc.level.entitiesForRendering()) {
                n += e instanceof TakaoShellEntity ? 1 : 0;
            }
            return n == 0 ? null : n + " still in the air";
        });

        // and again as it strikes him, and by night
        until("takao: loaded again", () -> ready(ship()) == TakaoShape.TURRETS, 300);
        server("takao: automatic", level -> ship(level).guns().setMode(TakaoGuns.Mode.HOLD_FIRE));
        commands("time set 18000");
        waitTicks(40);
        press(TakaoControls.TARGETING);
        press(TakaoControls.TARGETING);
        until("takao: finding him herself", () -> ship().getMode() == TakaoGuns.Mode.AUTOMATIC, 40);
        slow(PACE);
        once("takao: before the next", () -> volleys[0] = TakaoEffects.volleys());
        until("takao: firing by herself, by night", () -> along(new Vec3(-50.0, 18.0, 98.0), new Vec3(-4.0, 10.0, 24.0)) == null
                && TakaoEffects.volleys() >= volleys[0] + 2, 700);
        waitTicks(1);
        shot("takao_20_night_salvo");
        until("takao: where they strike him", () -> {
            GodzillaEntity g = find(GodzillaEntity.class);
            Vec3 at = g.position().add(0.0, 34.0, 0.0);
            view(ship().pose().at(-64.0, 30.0, 66.0), at);
            return g.hurtTime > 0 || TakaoEffects.volleys() >= volleys[0] + 5;
        }, 200);
        waitTicks(2);
        shot("takao_21_hits");
        slow(1);
        commands("time set 6000");
        server("takao: holding her fire", level -> ship(level).guns().setMode(TakaoGuns.Mode.HOLD_FIRE));
        commands("kill @e[type=godzillaminusone:godzilla]");
        game();

        // ------------------------------------------------------------ hurt, and sunk
        server("takao: hurt", level -> {
            TakaoEntity ship = ship(level);
            ship.struck(level, ship.pose().at(4.0, 8.0, -12.0), 900.0F, null);
            ship.struck(level, ship.pose().at(-5.0, 7.0, 60.0), 700.0F, null);
            ship.struck(level, ship.pose().at(0.0, 20.0, 14.0), 700.0F, null);
            ship.setEngines(true);
        });
        beside("burning", new Vec3(-70.0, 32.0, 116.0), new Vec3(0.0, 13.0, 10.0), 130);
        shot("takao_22_damaged");
        game();
        waitTicks(20);
        once("takao: her instruments, hurt", () -> log("takao: " + instruments()));
        shot("takao_23_damaged_hud");
        server("takao: her hull gone", level -> {
            TakaoEntity ship = ship(level);
            ship.struck(level, ship.pose().at(-6.0, 2.0, 50.0), 20000.0F, null);
        });
        until("takao: sinking", () -> ship() != null && ship().getFate() == TakaoFate.SINKING, 40);
        float[] down = {0.2F, 0.48F, 0.72F, 0.86F};
        for (int i = 0; i < down.length; i++) {
            float share = down[i];
            until("takao: going down, " + (i + 1), () -> along(new Vec3(-105.0, 36.0, 120.0), new Vec3(0.0, 8.0, 0.0)) == null && ship().getFateShare(0.0F) >= share, 700);
            shot("takao_24_sinking_" + (i + 1));
        }
        check("takao: the player's off her", () -> !mc.player.isPassenger() ? null : "still aboard");
        until("takao: gone", () -> ship() == null, 200);
        game();

        // ------------------------------------------------------------ and torn apart by his breath
        // (near enough to both: he's only sent to a client within 12 chunks of him)
        camera("takao: another, and Minus Zero", AT.add(18.0, 42.0, 92.0), AT.add(50.0, 16.0, 0.0), 75);
        waitTicks(60);
        placed(", another");
        server("takao: Minus Zero abeam of her", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            Vec3 where = AT.add(110.0, -8.0, 4.0);
            zero.moveTo(where.x, where.y, where.z, 90.0F, 0.0F);
            zero.setYBodyRot(90.0F);
            zero.setYHeadRot(90.0F);
            zero.skipIntro();
            level.addFreshEntity(zero);
        });
        waitTicks(80);
        slow(3);        // (or a client drawing two frames a second falls ticks behind the server, and she's gone before his beam's out)
        server("takao: he breathes on her", level -> {
            GodzillaMinusZeroEntity zero = zero(level);
            log("takao: he's " + (zero.isSwimmingAtSurface() ? "swimming, " : "not swimming, ") + zero.whatHesAt());
            zero.startBreathAt(ship(level));
        });
        until("takao: he's reared up out of the sea", () -> find(GodzillaMinusZeroEntity.class) != null && find(GodzillaMinusZeroEntity.class).isReared(), 60);
        waitTicks(60);
        check("takao: he's drawn, the sea he's standing in built yet or not", TakaoScenes::zeroDrawn);
        shot("takao_25_breath_0");
        until("takao: his breath's on her", () -> ship() != null && ship().getFate() == TakaoFate.ATOMIC, 900);
        server("takao: as it strikes", level -> log("takao: " + zero(level).getChargeTicks() + " ticks into his breath, " + zero(level).whatHesAt()));
        // (his head whips down as he fires, and his beam with it: on her within a fifth of a second. By this client's own clock,
        // which may be well behind the server's)
        once("takao: his breath, here", () -> log("takao: " + beamHere()));
        until("takao: his beam's on her here too", () -> find(GodzillaMinusZeroEntity.class) != null
                && find(GodzillaMinusZeroEntity.class).getChargeSeconds(0.0F) >= 15.4F, 120);
        waitTicks(1);
        check("takao: he's drawn, breathing on her", TakaoScenes::zeroDrawn);
        shot("takao_25_breath_1");
        once("takao: giants the game left out", () -> log("takao: giants drawn in " + EmilyUnbuilt.giants() + " frames the game left them out of"));
        camera("takao: from further off", AT.add(-130.0, 46.0, 120.0), AT.add(30.0, 18.0, 0.0), 75);
        int[] then = {11, 34, 50, 60};
        for (int i = 0; i < then.length; i++) {
            waitTicks(then[i]);
            shot("takao_25_breath_" + (i + 2));
        }
        slow(1);
        until("takao: nothing left of her", () -> ship() == null, 200);
        shot("takao_26_gone");
        commands("kill @e[type=godzillaminusone:godzilla_minus_zero]");
        once("takao: done", () -> {
            view(null, null);
            mc.options.hideGui = true;
        });
        waitTicks(5);
    }

    private static String beamHere() {
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        return zero == null ? "he's not here" : "on this client he's " + zero.getChargeSeconds(0.0F) + " s into his breath, state " + zero.getChargeState();
    }

    private static String zeroDrawn() {
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        return zero == null ? "he's not there" : EmilyUnbuilt.wasDrawn(zero) ? null : "not drawn; giants filled in " + EmilyUnbuilt.giants() + " times";
    }

    /** The player's own view turned onto the middle of him (from the camera they have). */
    private static String pointAtHim() {
        LocalPlayer me = Minecraft.getInstance().player;
        GodzillaEntity g = find(GodzillaEntity.class);
        if (g == null || me == null) {
            return "he's not there";
        }
        List<Vec3> aims = KaijuBody.aims(g, SURFACE);
        Vec3 from = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float[] angles = look(from, aims.isEmpty() ? g.position().add(0.0, 36.0, 0.0) : aims.get(0));
        me.setYRot(me.getYRot() + Mth.wrapDegrees(angles[0] - me.getYRot()));
        me.setXRot(angles[1]);
        return null;
    }
}
