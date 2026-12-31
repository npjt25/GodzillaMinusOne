package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.ModConfigScreen;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GhidorahHunt.Maneuver;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Ghidorah on its feet and after an aircraft (CI's "hunt" client job): over a crowd and through a street, its feet drawn
 * where the server has them; brought down out of the sky on houses; and each of its ways at a Shinden flown round and
 * round by nobody (a villager's aboard, for it to be after); and its settings.
 */
final class HuntScenes {
    private static final Vec3 AT = new Vec3(3000.5, -60.0, 3000.5);
    /** The Shinden's round: this far out (blocks), this fast (blocks a tick), this high up. */
    private static final double ROUND = 60.0;
    private static final double SPEED = 1.4;
    private static volatile double height = 75.0;

    @Nullable
    private static GhidorahEntity ghidorah;
    @Nullable
    private static ShindenEntity plane;
    @Nullable
    private static Villager aboard;
    private static double round;

    private HuntScenes() {
    }

    static void script() {
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "gamerule doMobLoot false", "time set 6000", "weather clear",
                "forceload add 2880 2880 3120 3120");
        camera("hunt: there", AT.add(60.0, 20.0, 20.0), AT, 70);
        once("hunt: every server tick", () -> MinecraftForge.EVENT_BUS.addListener(HuntScenes::everyTick));
        waitTicks(60);
        crowd();
        crash();
        air();
        once("hunt: its settings", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 7)));
        waitTicks(5);
        shot("hunt_8_settings");
        once("hunt: more of them", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 8)));
        waitTicks(5);
        shot("hunt_9_settings_more");
        once("hunt: settings shut", () -> Minecraft.getInstance().setScreen(null));
        commands("forceload remove all");
    }

    /**
     * Ghidorah left to itself round a village (CI's "life" jobs, with and without a shader pack and the Physics Mod):
     * a picture every few seconds, and where its wings' joints are as drawn; out of sight and back; then the way an egg
     * brings it.
     */
    static void life() {
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "gamerule doMobLoot false", "time set 6000", "weather clear",
                "difficulty normal", "forceload add 2880 2880 3120 3120");
        camera("life: there", AT.add(60.0, 20.0, 20.0), AT, 70);
        waitTicks(60);
        server("life: a village, and it", level -> {
            villageOf(level);
            spawn(level, AT.add(0.0, 0.0, -50.0));
            ghidorah.setScripted(false);
        });
        until("life: it on the client", () -> onClient() != null, 200);
        watch("life_1_", 11, 100);
        commands("tp @a 5000 -40 5000");
        waitTicks(100);
        camera("life: back", AT.add(60.0, 20.0, 20.0), AT, 70);
        until("life: it on the client again", () -> onClient() != null, 300);
        watch("life_2_", 5, 60);
        once("life: the camera back", () -> view(null, null));
        clear();
        for (boolean zero : new boolean[] {false, true}) {
            death(zero);
        }
        commands("forceload remove all");
    }

    /** Either Godzilla dying, by /kill: he collapses and lies there. */
    private static void death(boolean zero) {
        String name = zero ? "zero" : "one";
        camera("life: " + name + " dying", AT.add(75.0, 26.0, 45.0), AT.add(0.0, 16.0, 0.0), 70);
        server("life: " + name, level -> {
            GodzillaEntity g = (zero ? ModEntities.GODZILLA_MINUS_ZERO.get() : ModEntities.GODZILLA.get()).create(level);
            g.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
            g.skipIntro();
            g.setNoAi(true);
            level.addFreshEntity(g);
        });
        waitTicks(60);
        shot("life_3_" + name + "_a_stands");
        server("life: " + name + " killed", level -> level.getEntities(EntityTypeTest.forClass(GodzillaEntity.class), e -> true).forEach(GodzillaEntity::kill));
        for (String at : new String[] {"b", "c", "d", "e"}) {
            waitTicks(at.equals("e") ? 60 : 12);
            shot("life_3_" + name + "_" + at);
        }
        waitTicks(100);
        checkServer("life: " + name + " gone after it", level -> level.getEntities(EntityTypeTest.forClass(GodzillaEntity.class), e -> true).isEmpty() ? null : "still there");
    }

    private static void villageOf(ServerLevel level) {
        for (int i = 0; i < 6; i++) {
            house(level, AT.add(i % 2 == 0 ? -20.0 : 12.0, 0.0, -14.0 + (i / 2) * 18.0));
            EntityType.VILLAGER.spawn(level, BlockPos.containing(AT.add(i * 3.0 - 8.0, 0.0, i * 6.0)), net.minecraft.world.entity.MobSpawnType.COMMAND);
        }
        EntityType.IRON_GOLEM.spawn(level, BlockPos.containing(AT.add(4.0, 0.0, -8.0)), net.minecraft.world.entity.MobSpawnType.COMMAND);
    }

    /** {@code n} pictures of it, {@code every} so many ticks, followed from in front and to one side. */
    private static void watch(String name, int n, int every) {
        for (int i = 0; i < n; i++) {
            int[] left = {every};
            until(name + i, () -> {
                GhidorahEntity g = onClient();
                if (g != null) {
                    Vec3 middle = g.position().add(0.0, 18.0, 0.0);
                    double a = Math.toRadians(g.yBodyRot + 35.0);
                    view(middle.add(-Math.sin(a) * 62.0, 8.0, Math.cos(a) * 62.0), middle);
                    if (left[0] % 20 == 0) {
                        ShotsHarness.keepPlayerAt(middle.add(-Math.sin(a) * 70.0, 20.0, Math.cos(a) * 70.0));
                    }
                }
                return --left[0] <= 0;
            }, every + 20);
            once(name + i + ": its joints", HuntScenes::joints);
            shot(name + (char) ('a' + i));
        }
    }

    private static void joints() {
        GhidorahEntity g = onClient();
        if (g == null) {
            log("life: gone");
            return;
        }
        StringBuilder s = new StringBuilder("life: " + g.getPhase() + " action " + g.getAction() + " walking " + (g.walkAnimation.speed() > 0.05F) + " key " + g.blendKey());
        if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(g) instanceof software.bernie.geckolib.renderer.GeoEntityRenderer<?> r) {
            for (String b : new String[] {"wing_shoulder_l", "wing_upper_l", "wing_fore_l", "wing_hand_l", "wing_finger1_l", "tail_1", "tail_8"}) {
                r.getGeoModel().getBone(b).ifPresent(x -> s.append(String.format(" %s %.0f %.0f %.0f x%.2f", b, Math.toDegrees(x.getRotX()),
                        Math.toDegrees(x.getRotY()), Math.toDegrees(x.getRotZ()), x.getScaleX())));
            }
        }
        log(s.toString());
    }

    private static void spawn(ServerLevel level, Vec3 at) {
        GhidorahEntity g = ModEntities.GHIDORAH.get().create(level);
        if (g == null) {
            return;
        }
        g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(g);
        g.setScripted(true);
        g.skipEntrance();
        g.setYRot(0.0F);
        g.setYBodyRot(0.0F);
        g.setYHeadRot(0.0F);
        ghidorah = g;
    }

    private static <T extends Mob> T mob(ServerLevel level, EntityType<T> type, Vec3 at) {
        T m = type.create(level);
        m.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        m.setNoAi(true);
        level.addFreshEntity(m);
        return m;
    }

    /** A house of two floors, 11 by 11, its near corner at {@code at}. */
    private static void house(ServerLevel level, Vec3 at) {
        BlockPos base = BlockPos.containing(at);
        BlockPos.betweenClosed(base, base.offset(10, 10, 10)).forEach(p -> {
            int x = p.getX() - base.getX();
            int y = p.getY() - base.getY();
            int z = p.getZ() - base.getZ();
            boolean wall = x == 0 || x == 10 || z == 0 || z == 10;
            if (y == 5 || y == 10) {
                level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
            } else if (wall) {
                level.setBlock(p, (y % 5 == 2 && (x + z) % 4 == 2 ? Blocks.GLASS : (x == 0 || x == 10) && (z == 0 || z == 10) ? Blocks.OAK_LOG : Blocks.OAK_PLANKS).defaultBlockState(), 2);
            }
        });
    }

    // ------------------------------------------------------------------ on its feet
    private static double drift;

    private static void crowd() {
        server("hunt: it, a crowd and two houses", level -> {
            spawn(level, AT.add(0.0, 0.0, -45.0));
            for (int i = 0; i < 40; i++) {
                Vec3 at = AT.add((i % 4 < 2 ? 1 : -1) * (3.0 + i % 7), 0.0, -30.0 + i * 0.7);
                if (i % 2 == 0) {
                    mob(level, EntityType.VILLAGER, at);
                } else {
                    mob(level, EntityType.COW, at);
                }
            }
            house(level, AT.add(-5.0, 0.0, 12.0));         // (squarely in its way)
            house(level, AT.add(4.0, 0.0, 30.0));          // (its left foot's)
            aboard = mob(level, EntityType.VILLAGER, AT.add(0.0, 0.0, 25.0));
            aboard.setInvulnerable(true);
        });
        camera("hunt: the crowd", AT.add(48.0, 14.0, -8.0), AT.add(0.0, 12.0, -14.0), 70);
        until("hunt: it on the client", () -> onClient() != null, 200);
        waitTicks(20);
        server("hunt: off it goes", level -> {
            ghidorah.rechargeLightning();
            ghidorah.setScripted(false);
            ghidorah.setTarget(aboard);
            fleeing = true;
        });
        until("hunt: over the crowd", () -> watchStride(-28.0), 300);
        shot("hunt_1_crowd_a");
        until("hunt: on over it", () -> watchStride(-16.0), 200);
        shot("hunt_1_crowd_b");
        camera("hunt: the houses", AT.add(62.0, 24.0, 40.0), AT.add(0.0, 12.0, 24.0), 70);
        until("hunt: into the houses", () -> watchStride(4.0), 400);
        shot("hunt_2_houses_a");
        until("hunt: through them", () -> watchStride(48.0), 600);
        shot("hunt_2_houses_b");
        check("hunt: still on its feet", () -> onClient().getPhase() == GhidorahEntity.Phase.GROUND ? null : "it's " + onClient().getPhase());
        check("hunt: its stride drawn as the server has it", () -> {
            log(String.format("hunt: its stride at most %.1f ticks of 48 from the server's", drift));
            return drift < 6.0 ? null : drift + " ticks off";
        });
        once("hunt: caught up", () -> fleeing = false);
        clear();
    }

    /** The villager it walks after is kept this far ahead of it: near enough to walk to, too far to bite. */
    private static final double FLEES = 70.0;
    private static volatile boolean fleeing;

    private static boolean watchStride(double z) {
        GhidorahEntity g = onClient();
        if (g == null) {
            return false;
        }
        if (g.getZ() > AT.z - 38.0) {       // (well under way)
            drift = Math.max(drift, Math.abs(g.strideOff));
        }
        return g.getZ() > AT.z + z;
    }

    private static void clear() {
        server("hunt: cleared away", level -> {
            if (ghidorah != null) {
                ghidorah.discard();
            }
            if (aboard != null) {
                aboard.discard();
            }
        });
        commands("kill @e[type=!minecraft:player]");
        waitTicks(10);
    }

    // ------------------------------------------------------------------ brought down
    private static void crash() {
        commands("fill 2985 -60 3000 3030 -49 3045 air", "fill 2970 -60 2970 3030 -49 2999 air");
        server("hunt: it over a street", level -> {
            for (int i = 0; i < 6; i++) {
                house(level, AT.add(i % 2 == 0 ? -15.0 : 5.0, 0.0, -20.0 + (i / 2) * 14.0));
            }
            spawn(level, AT.add(0.0, 45.0, -12.0));
            ghidorah.startFlying();
        });
        camera("hunt: the street", AT.add(75.0, 26.0, 40.0), AT.add(0.0, 12.0, 0.0), 70);
        until("hunt: it on the client, up there", () -> onClient() != null, 200);
        server("hunt: brought down", level -> ghidorah.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, null), ghidorah.getMaxHealth()));
        until("hunt: falling", () -> onClient() != null && onClient().getPhase() == GhidorahEntity.Phase.DESCENT && onClient().getY() < AT.y + 25.0, 300);
        shot("hunt_3_falling");
        until("hunt: down", () -> onClient() != null && onClient().getPhase() == GhidorahEntity.Phase.STRUGGLE, 200);
        waitTicks(5);
        shot("hunt_3_crash_a");
        waitTicks(12);
        shot("hunt_3_crash_b");
        waitTicks(80);
        shot("hunt_3_ruins");
        clear();
    }

    // ------------------------------------------------------------------ after a plane
    private static void air() {
        server("hunt: a Shinden, and it after it", level -> {
            plane = ModEntities.SHINDEN.get().create(level);
            plane.setInvulnerable(true);
            plane.setNoGravity(true);       // (nobody's flying it: it'd fall out from under fly())
            fly();
            level.addFreshEntity(plane);
            aboard = mob(level, EntityType.VILLAGER, plane.position());
            aboard.setInvulnerable(true);
            aboard.startRiding(plane, true);
            spawn(level, plane.position().add(0.0, -10.0, -70.0));
            ghidorah.startFlying();
            ghidorah.rechargeLightning();
            ghidorah.hunt().only(Maneuver.REAR_PURSUIT);
            ghidorah.setScripted(false);
            ghidorah.setTarget(aboard);
        });
        camera("hunt: up there", AT.add(0.0, 60.0, 0.0), AT.add(60.0, 75.0, 0.0), 75);
        until("hunt: both on the client", () -> onClient() != null && planeOnClient() != null, 200);
        seen("on its tail", "hunt_4_tail", Maneuver.REAR_PURSUIT, () -> apart() < 30.0 && onClient().getDeltaMovement().horizontalDistance() > 1.2, 500);
        seen("its jaws at it", "hunt_4_bite", Maneuver.CLOSE_RANGE_BITE, () -> onClient().getAction() == GhidorahEntity.ACTION_AIR_BITE && onClient().actionAge() >= GhidorahEntity.AIR_BITE_TICK - 1, 600);
        want(Maneuver.PARALLEL_FLIGHT);
        seen("beside it", "hunt_5_beside", Maneuver.PARALLEL_FLIGHT, () -> onClient().agape > 8.0F && apart() < 30.0 && Math.abs(onClient().mouth().y - planeOnClient().getY()) < 8.0, 600);
        want(Maneuver.SIDE_INTERCEPTION);
        seen("in from its side", "hunt_5_cutting_in", Maneuver.SIDE_INTERCEPTION, () -> apart() < 34.0, 600);
        want(Maneuver.CLIMBING);
        seen("down on it", "hunt_6_dive", Maneuver.DIVING_ATTACK, () -> apart() < 60.0, 900);
        once("hunt: lower", () -> height = 20.0);
        want(Maneuver.LOW_ALTITUDE_PURSUIT);
        seen("low over the land", "hunt_7_low", Maneuver.LOW_ALTITUDE_PURSUIT, () -> apart() < 45.0 && onClient().getY() < AT.y + 16.0, 700);
        server("hunt: its lightning ready", level -> {
            height = 60.0;
            ghidorah.readyLightning();
            ghidorah.hunt().only(Maneuver.LIGHTNING_ATTACK);
        });
        seen("its lightning at it", "hunt_7_lightning", Maneuver.LIGHTNING_ATTACK, () -> onClient().isFiring() && onClient().actionAge() >= GhidorahEntity.LIGHTNING_FIRE_TICK + 6, 700);
        once("hunt: the camera back", () -> view(null, null));
        server("hunt: that's all", level -> {
            plane.discard();
            plane = null;
        });
        clear();
    }

    private static void everyTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START && fleeing && ghidorah != null && aboard != null) {
            aboard.moveTo(AT.x, AT.y, ghidorah.getZ() + FLEES);
            ghidorah.setTarget(aboard);
        }
        if (event.phase == TickEvent.Phase.START && plane != null) {
            fly();
            if (ghidorah != null && ghidorah.isAlive() && aboard != null) {
                ghidorah.setTarget(aboard);
            }
        }
    }

    private static void fly() {
        round += SPEED / ROUND;
        plane.setDeltaMovement(Vec3.ZERO);
        double was = plane.getY() - AT.y;
        double up = was < 1.0 || was > 200.0 ? height : was + Math.max(-0.4, Math.min(0.4, height - was));
        plane.moveTo(AT.x + Math.cos(round) * ROUND, AT.y + up, AT.z + Math.sin(round) * ROUND, (float) Math.toDegrees(round), 0.0F);
    }

    private static void want(Maneuver m) {
        server("hunt: now " + m, level -> ghidorah.hunt().only(m));
    }

    /** The two of them followed from inside the round, till it's at {@code m} and {@code there}; a picture, and how far its jaws are off. */
    private static void seen(String what, String name, Maneuver m, BooleanSupplier there, int timeout) {
        until("hunt: " + what, () -> {
            GhidorahEntity g = onClient();
            ShindenEntity p = planeOnClient();
            if (g == null || p == null) {
                return false;
            }
            Vec3 middle = g.position().add(0.0, 14.0, 0.0).lerp(p.position(), 0.45);
            Vec3 in = AT.subtract(middle).multiply(1.0, 0.0, 1.0).normalize();
            view(middle.add(in.scale(55.0 + apart() * 0.5)).add(0.0, 8.0, 0.0), middle);
            return g.getManeuver() == m && there.getAsBoolean();
        }, timeout);
        once("hunt: " + what + ", how near", () -> log(String.format("hunt: %s: its jaws %.1f from the plane, %.1f up on it, going %.2f, pitch %.0f, roll %.0f", what, apart(),
                onClient().getY() - planeOnClient().getY(), onClient().getDeltaMovement().length(), onClient().getFlightPitch(), onClient().getRoll())));
        shot(name);
    }

    private static double apart() {
        return onClient() == null || planeOnClient() == null ? 1000.0 : onClient().mouth().distanceTo(planeOnClient().position());
    }

    @Nullable
    private static GhidorahEntity onClient() {
        return find(GhidorahEntity.class);
    }

    @Nullable
    private static ShindenEntity planeOnClient() {
        return find(ShindenEntity.class);
    }

    @Nullable
    private static <T extends Entity> T find(Class<T> type) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            for (Entity e : level.entitiesForRendering()) {
                if (type.isInstance(e) && !e.isRemoved()) {
                    return type.cast(e);
                }
            }
        }
        return null;
    }
}
