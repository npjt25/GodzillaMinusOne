package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.TankEntity;
import com.npjt25.godzillaminusone.entity.TankShellEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.untilServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * The tank, in game: how it looks (greyish white, its turret turned); driven (in by right-click, W drives it on, D
 * turns it, the turret and the gun follow the driver's look, right-click fires, the camera behind it); and on its own
 * against Godzilla: shelling him from 47 blocks (a 500th of his health a shell), backing off as he comes within 10,
 * firing still, and wrecked once he comes for it.
 */
final class TankScenes {
    /** Where the tank's first scenes are (ground of their own) and where it meets Godzilla. */
    private static final Vec3 AT = new Vec3(1600.5, -60.0, 1000.5);
    private static final Vec3 FIELD = new Vec3(1600.5, -60.0, 1200.5);
    /** Godzilla, ahead of the tank: 47 blocks to his near side (his hitbox is 10 across). */
    private static final double GODZILLA_AHEAD = 47.0 + 5.0;

    private TankScenes() {
    }

    static void script() {
        commands("time set 6000", "weather clear");
        looks();
        driving();
        againstGodzilla();
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    @Nullable
    private static TankEntity tankOn(ServerLevel level, Vec3 near) {
        List<TankEntity> tanks = level.getEntitiesOfClass(TankEntity.class, new AABB(near, near).inflate(120.0, 40.0, 120.0), TankEntity::isAlive);
        return tanks.isEmpty() ? null : tanks.get(0);
    }

    @Nullable
    private static GodzillaEntity godzillaOn(ServerLevel level) {
        List<GodzillaEntity> all = level.getEntitiesOfClass(GodzillaEntity.class, new AABB(FIELD, FIELD).inflate(150.0, 80.0, 150.0));
        return all.isEmpty() ? null : all.get(0);
    }

    /** The tank, from in front and to its side, its turret turned and its gun up a little. */
    private static void looks() {
        camera("tank: the look", AT.add(-7.5, 3.2, -11.0), AT.add(0.0, 1.3, 0.0), 60);
        waitTicks(30);
        server("tank: one put down", level -> {
            TankEntity tank = TankEntity.create(level, AT, 150.0F);
            tank.setNoAi(true);
            level.addFreshEntity(tank);
            tank.aim(118.0F, 7.0F);
        });
        until("tank: here (on this client)", () -> find(TankEntity.class) != null, 100);
        waitTicks(50);
        check("tank: its turret has turned (this client)", () -> {
            TankEntity tank = find(TankEntity.class);
            if (tank == null) {
                return "no tank";
            }
            float turret = tank.getTurretYaw(1.0F);
            log(String.format(Locale.ROOT, "tank: hull %.1f, turret %.1f, gun %.1f", tank.getYRot(), turret, tank.getGunPitch(1.0F)));
            return Math.abs(Mth.wrapDegrees(turret - 118.0F)) < 2.0F ? null : "turret at " + turret;
        });
        shot("tank");
    }

    /** Driven: in, forwards, a turn, the turret after the driver's look, a shell; and out. */
    private static void driving() {
        server("tank: the driver climbs in", level -> {
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.teleportTo(level, AT.x + 4.0, AT.y, AT.z, 0.0F, 0.0F);
            TankEntity tank = tankOn(level, AT);
            if (tank != null) {
                tank.setNoAi(false);
                player.startRiding(tank, true);
            }
        });
        until("tank: driving it (this client)", () -> {
            LocalPlayer player = mc().player;
            return player != null && player.getVehicle() instanceof TankEntity tank && tank.getControllingPassenger() == player;
        }, 60);
        once("tank: the game's camera", () -> view(null, null));
        waitTicks(20);
        check("tank: third person while driving", () -> mc().options.getCameraType() != CameraType.FIRST_PERSON ? null : "first person");
        check("tank: the camera stands back to frame the tank", () -> {
            TankEntity tank = find(TankEntity.class);
            if (tank == null) {
                return "no tank";
            }
            double d = mc().gameRenderer.getMainCamera().getPosition().distanceTo(tank.position().add(0.0, 3.0, 0.0));
            return d > 7.0 ? null : String.format(Locale.ROOT, "camera only %.1f blocks from the tank", d);
        });
        double[] from = new double[4];
        once("tank: W", () -> {
            TankEntity tank = find(TankEntity.class);
            LocalPlayer player = mc().player;
            if (tank != null && player != null) {
                from[0] = tank.getX();
                from[1] = tank.getZ();
                from[2] = tank.getYRot();
                player.setYRot(tank.getYRot());
                player.setXRot(12.0F);
            }
            mc().options.keyUp.setDown(true);
        });
        waitTicks(60);
        once("tank: W let go", () -> mc().options.keyUp.setDown(false));
        waitTicks(20);
        check("tank: W drove it forwards", () -> {
            TankEntity tank = find(TankEntity.class);
            if (tank == null) {
                return "no tank";
            }
            Vec3 ahead = Vec3.directionFromRotation(0.0F, (float) from[2]);
            double along = (tank.getX() - from[0]) * ahead.x + (tank.getZ() - from[1]) * ahead.z;
            double across = Math.abs((tank.getX() - from[0]) * ahead.z - (tank.getZ() - from[1]) * ahead.x);
            log(String.format(Locale.ROOT, "tank: W: %.2f blocks on, %.2f to the side", along, across));
            return along > 6.0 && across < 1.0 ? null : String.format(Locale.ROOT, "%.2f on, %.2f across", along, across);
        });
        once("tank: D", () -> {
            TankEntity tank = find(TankEntity.class);
            from[3] = tank != null ? tank.getYRot() : 0.0;
            mc().options.keyRight.setDown(true);
        });
        waitTicks(20);
        once("tank: D let go", () -> mc().options.keyRight.setDown(false));
        waitTicks(5);
        check("tank: D turned it to the right, on the spot", () -> {
            TankEntity tank = find(TankEntity.class);
            if (tank == null) {
                return "no tank";
            }
            float turned = Mth.wrapDegrees(tank.getYRot() - (float) from[3]);
            log(String.format(Locale.ROOT, "tank: D: turned %.1f degrees", turned));
            return turned > 30.0F && turned < 80.0F ? null : "turned " + turned;
        });
        once("tank: the driver looks off to the left and up", () -> {
            TankEntity tank = find(TankEntity.class);
            LocalPlayer player = mc().player;
            if (tank != null && player != null) {
                player.setYRot(tank.getYRot() - 60.0F);
                player.setXRot(-10.0F);
            }
        });
        waitTicks(40);
        check("tank: the turret and the gun follow the driver's look", () -> {
            TankEntity tank = find(TankEntity.class);
            LocalPlayer player = mc().player;
            if (tank == null || player == null) {
                return "no tank";
            }
            float off = Mth.wrapDegrees(tank.getTurretYaw(1.0F) - player.getYRot());
            float up = tank.getGunPitch(1.0F);
            log(String.format(Locale.ROOT, "tank: turret %.1f off the look, gun %.1f up", off, up));
            return Math.abs(off) < 2.0F && Math.abs(up - 10.0F) < 2.0F ? null : String.format(Locale.ROOT, "turret %.1f off, gun %.1f", off, up);
        });
        shot("tank_driving");
        once("tank: the driver looks ahead and a little down (the camera over the turret, the gun in sight)", () -> {
            TankEntity tank = find(TankEntity.class);
            LocalPlayer player = mc().player;
            if (tank != null && player != null) {
                player.setYRot(tank.getYRot() + 25.0F);
                player.setXRot(4.0F);
            }
        });
        waitTicks(20);
        once("tank: right-click", () -> mc().options.keyUse.setDown(true));
        until("tank: a shell out of the gun (this client)", () -> find(TankShellEntity.class) != null, 40);
        shot("tank_firing");
        check("tank: its gun heard (the tank firing sound)", () -> ShotsHarness.heard(0, "tank.fire").isEmpty() ? "not heard" : null);
        once("tank: right-click let go", () -> mc().options.keyUse.setDown(false));
        checkServer("tank: one shell, and it's reloading", level -> {
            TankEntity tank = tankOn(level, AT);
            return tank != null && tank.getReload() > 0 ? null : "not reloading";
        });
        server("tank: the driver gets out", level -> serverPlayer(level).stopRiding());
        waitTicks(10);
        check("tank: first person again out of it", () -> mc().options.getCameraType() == CameraType.FIRST_PERSON ? null
                : "still " + mc().options.getCameraType());
        server("tank: put away", level -> {
            TankEntity tank = tankOn(level, AT);
            if (tank != null) {
                tank.discard();
            }
        });
    }

    /**
     * On its own against Godzilla (held still, then let go): it shells him from 47 blocks off, a 500th of his health
     * a shell; brought to 10 blocks, it backs away, firing still; then he comes for it, and it's wrecked.
     */
    private static void againstGodzilla() {
        server("tank: a tank, and Godzilla ahead of it", level -> {
            TankEntity tank = TankEntity.create(level, FIELD, 0.0F);
            level.addFreshEntity(tank);
            GodzillaEntity g = ModEntities.GODZILLA.get().create(level);
            if (g != null) {
                g.moveTo(FIELD.x, FIELD.y, FIELD.z + GODZILLA_AHEAD, 180.0F, 0.0F);
                level.addFreshEntity(g);
                g.skipIntro();
                g.setNoAi(true);
                g.setWalkFloorY(Integer.MIN_VALUE);
            }
        });
        camera("tank: behind it and to the side, Godzilla ahead", FIELD.add(-16.0, 7.0, -10.0), FIELD.add(0.0, 12.0, 30.0), 70);
        float[] health = new float[2];
        int[] shots = new int[1];
        untilServer("tank: it shells Godzilla", level -> {
            GodzillaEntity g = godzillaOn(level);
            if (g == null) {
                return false;
            }
            if (health[0] == 0.0F) {
                health[0] = g.getHealth();
            }
            return g.getHealth() < health[0] - 0.1F;
        }, 300);
        checkServer("tank: a shell takes a 500th of his health", level -> {
            GodzillaEntity g = godzillaOn(level);
            if (g == null) {
                return "no Godzilla";
            }
            float share = g.getMaxHealth() / 500.0F;
            float lost = health[0] - g.getHealth();
            float shells = Math.round(lost / share);
            log(String.format(Locale.ROOT, "tank: Godzilla lost %.3f of %.1f (a 500th is %.3f)", lost, g.getMaxHealth(), share));
            return shells >= 1 && Math.abs(lost - shells * share) < share * 0.05F ? null : String.format(Locale.ROOT, "lost %.3f", lost);
        });
        checkServer("tank: it held its ground, 40 to 50 blocks off", level -> {
            TankEntity tank = tankOn(level, FIELD);
            GodzillaEntity g = godzillaOn(level);
            if (tank == null || g == null) {
                return "missing";
            }
            double d = tank.distanceAcross(g);
            log(String.format(Locale.ROOT, "tank: %.1f blocks from Godzilla", d));
            return d >= 40.0 && d <= 50.0 ? null : String.format(Locale.ROOT, "%.1f blocks off", d);
        });
        until("tank: a shell in the air (this client)", () -> find(TankShellEntity.class) != null, 80);
        shot("tank_vs_godzilla");

        server("tank: Godzilla brought up to 10 blocks off", level -> {
            GodzillaEntity g = godzillaOn(level);
            TankEntity tank = tankOn(level, FIELD);
            if (g != null && tank != null) {
                g.teleportTo(tank.getX(), tank.getY(), tank.getZ() + 10.0 + g.getBbWidth() / 2.0);
                health[1] = g.getHealth();
                shots[0] = tank.shotsFired();
                tank.reloadNow();       // (loaded as he comes: a shell's three seconds wouldn't fit in its backing off)
            }
        });
        camera("tank: from the side, backing off", FIELD.add(-22.0, 9.0, 4.0), FIELD.add(0.0, 8.0, 6.0), 70);
        waitTicks(30);
        shot("tank_backing_off");
        checkServer("tank: it fires on him while it backs off", level -> {
            TankEntity tank = tankOn(level, FIELD);
            int fired = tank == null ? 0 : tank.shotsFired() - shots[0];
            double off = tank == null || godzillaOn(level) == null ? -1.0 : tank.distanceAcross(godzillaOn(level));
            log(String.format(Locale.ROOT, "tank: %d shells fired backing off; %.1f blocks off now", fired, off));
            return fired >= 1 && off < 19.5 ? null : "fired " + fired + ", " + off + " blocks off";
        });
        untilServer("tank: it backs off to 20 blocks", level -> {
            GodzillaEntity g = godzillaOn(level);
            TankEntity tank = tankOn(level, FIELD);
            return g != null && tank != null && tank.distanceAcross(g) >= 19.5;
        }, 400);
        untilServer("tank: and its shells land on him, close in", level -> {
            GodzillaEntity g = godzillaOn(level);
            return g != null && g.getHealth() < health[1] - 0.1F;
        }, 200);

        // brought down to just over 3/4 of his health: the next shell to hit him brings his breath on the tanks
        server("tank: Godzilla at just over 3/4 of his health, after the tank (as a shelled Godzilla is)", level -> {
            GodzillaEntity g = godzillaOn(level);
            TankEntity tank = tankOn(level, FIELD);
            if (g != null && tank != null) {
                // (with nothing to go after, a calm Godzilla heals, a little at a time: shelled, he's after the tank)
                g.setTarget(tank);
                g.setHealth(g.getMaxHealth() * GodzillaEntity.TANKS_ANSWERED_AT + 1.0F);
            }
        });
        camera("tank: Godzilla turns his breath on it", FIELD.add(-40.0, 16.0, -20.0), FIELD.add(0.0, 10.0, 20.0), 70);
        int[] waited = {0};
        TankEntity[] watched = new TankEntity[1];
        untilServer("tank: a shell takes him to 3/4, and he answers the tanks with his breath", level -> {
            GodzillaEntity g = godzillaOn(level);
            TankEntity tank = tankOn(level, FIELD);
            if (g != null && waited[0]++ % 40 == 0) {
                log(String.format(Locale.ROOT, "tank: Godzilla at %.1f of %.1f, answered %s, charging %s, after %s; the tank: shells %d, reload %d",
                        g.getHealth(), g.getMaxHealth(), g.answeredTanks(), g.isCharging(), g.getTarget(),
                        tank == null ? -1 : tank.shotsFired(), tank == null ? -1 : tank.getReload()));
            }
            if (g != null && g.answeredTanks() && g.isCharging() && g.getTarget() instanceof TankEntity aimed) {
                watched[0] = aimed;
                return true;
            }
            return false;
        }, 200);
        server("tank: Godzilla's own again (his breath goes on)", level -> {
            GodzillaEntity g = godzillaOn(level);
            if (g != null) {
                g.setNoAi(false);
            }
        });
        int[] chargeAtWreck = {-1};
        untilServer("tank: and it's wrecked", level -> {
            GodzillaEntity g = godzillaOn(level);
            TankEntity tank = watched[0];
            if (tank != null && tank.wasWrecked()) {
                chargeAtWreck[0] = g == null ? -1 : g.getChargeTicks();
                return true;
            }
            return tank == null || tank.isRemoved();
        }, 500);
        check("tank: it was his atomic breath that wrecked it", () -> {
            TankEntity tank = watched[0];
            String by = tank == null ? null : tank.wreckedBy();
            log("tank: wrecked by " + by + ", " + chargeAtWreck[0] + " ticks into his charge (his beam's out at "
                    + GodzillaEntity.BEAM_START_TICK + ")");
            return by != null && by.contains("atomic_breath") ? null : "wrecked by " + by;
        });
        shot("tank_godzilla_breathes_at_it");
        waitTicks(6);
        shot("tank_wrecked");
        server("tank: Godzilla gone", level -> {
            GodzillaEntity g = godzillaOn(level);
            if (g != null) {
                g.discard();
            }
            TankEntity tank = tankOn(level, FIELD);
            if (tank != null) {
                tank.discard();
            }
        });
    }
}
