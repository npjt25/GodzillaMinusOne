package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.ModConfigScreen;
import com.npjt25.godzillaminusone.entity.OdoChecks;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.OdoMove;
import com.npjt25.godzillaminusone.entity.SearchlightEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * The Odo Island Monster in the game (CI's "odo" client job): standing, each of his moves shot as it lands, his jaws drawn
 * where the server has them, his start at a searchlight, him running at it (his feet staying where he puts them), and,
 * every frame of all of it, no joint of his jumping from one frame to the next; and his settings.
 */
final class OdoScenes {
    private static final Vec3 AT = new Vec3(900.5, -60.0, 900.5);
    /** Bones whose turns are followed frame to frame. */
    private static final String[] JOINTS = {"bone", "bone2", "bone4", "bone10", "bone11", "bone12", "bone5", "bone56", "bone46", "bone93",
            "bone7", "bone8", "bone9", "bone23", "bone24", "bone25", "bone52", "bone37"};
    private static final String[] FEET = {"bone13", "bone26"};

    /** Each joint's turn in the last frame, and the fastest any's turned (degrees a tick), and which. */
    private static final Map<String, double[]> last = new HashMap<>();
    private static double fastest;
    private static String fastestOf = "";
    private static double lastFrame;
    /** How far his planted foot's slid while running, and how far he's gone meanwhile. */
    private static final Vec3[] foot = new Vec3[2];
    private static double slid;
    private static double gone;
    private static Vec3 was;

    private OdoScenes() {
    }

    static void script() {
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "time set 6000", "weather clear",
                "forceload add 840 840 960 1060");
        waitTicks(20);
        spawn();
        look("standing", 24.0, 9.0, 10.0, 0.0, 5.0, 1.0);
        until("odo: him on the client", () -> onClient() != null, 300);
        waitTicks(60);
        once("odo: watching every joint of his, every frame", () -> ShotsHarness.eachFrame = OdoScenes::watch);
        shot("odo_1_standing");
        move(OdoMove.BITE, 1.0, 7.0, 0.35, 0.75, 1.0);
        move(OdoMove.SWEEP, 0.0, 7.5, 0.5, OdoMove.SWEEP.shut, 1.2);
        move(OdoMove.STOMP, 2.0, 4.0, 0.8, 1.1, 1.6);
        move(OdoMove.GRAB, 0.0, 6.8, 0.6, 1.8, 2.5, 3.0);
        light();
        settled("standing about and at each of his moves");
        look("close on his face", 9.0, 11.0, 15.0, 0.0, 9.5, 6.0);
        waitTicks(20);
        shot("odo_6_face");
        run();
        once("odo: his settings", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 5)));
        waitTicks(5);
        shot("odo_8_settings");
        once("odo: his fighting's", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 6)));
        waitTicks(5);
        shot("odo_9_settings_more");
        once("odo: settings shut", () -> Minecraft.getInstance().setScreen(null));
        commands("kill @e[type=godzillaminusone:odo_island_monster]", "kill @e[type=minecraft:pig]", "forceload remove all");
    }

    private static void spawn() {
        server("odo: him", level -> {
            OdoIslandMonsterEntity odo = ModEntities.ODO_ISLAND_MONSTER.get().create(level);
            if (odo != null) {
                odo.moveTo(AT.x, AT.y, AT.z, 0.0F, 0.0F);
                odo.setYBodyRot(0.0F);
                odo.setYHeadRot(0.0F);
                odo.setNoAi(true);
                level.addFreshEntity(odo);
            }
        });
    }

    /** From {@code x} to his left, {@code y} up and {@code z} ahead of him, at a point got at the same way. (He faces south: +x's his left.) */
    private static void look(String label, double x, double y, double z, double tx, double ty, double tz) {
        camera("odo " + label, AT.add(x, y, z), AT.add(tx, ty, tz), 60);
    }

    /** A move of his at a pig {@code right} of him and {@code ahead}, shot so many seconds into it. */
    private static void move(OdoMove move, double right, double ahead, double... seconds) {
        String name = "odo_2_" + move.name().toLowerCase(java.util.Locale.ROOT);
        look(name, 17.0, 6.0, 14.0, 0.0, 4.0, 4.5);
        server(name + ": a pig, and at it", level -> {
            OdoIslandMonsterEntity odo = onServer(level);
            Pig pig = EntityType.PIG.create(level);
            if (odo == null || pig == null) {
                return;
            }
            Vec3 at = odo.locator(right, 0.0, ahead);
            pig.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
            pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
            pig.setHealth(1000.0F);
            pig.goalSelector.removeAllGoals(g -> true);
            pig.setNoAi(move != OdoMove.GRAB);
            level.addFreshEntity(pig);
            OdoChecks.begin(odo, move, pig);
        });
        for (double at : seconds) {
            until(name + " " + at, () -> onClient() != null && onClient().getMove() == move && onClient().moveSeconds(0.0F) >= at, 200);
            if (move == OdoMove.BITE && at == 1.0) {
                check("odo: his jaws drawn where the server shut them", OdoScenes::atTheMouth);
            }
            shot(name + "_" + (int) Math.round(at * 100.0));
        }
        checkServer(name + ": the pig hurt", level -> {
            List<Pig> pigs = level.getEntitiesOfClass(Pig.class, new AABB(AT, AT).inflate(50.0));
            return pigs.isEmpty() ? "no pig" : pigs.get(0).getHealth() < 1000.0F ? null : "not a scratch";
        });
        until(name + ": done with it", () -> onClient() != null && onClient().getMove() == OdoMove.NONE, 200);
        commands("kill @e[type=minecraft:pig]");
        waitTicks(30);
    }

    /** How far his jaw's been drawn from where the server has it, at most, as his jaws came down on something and shut. */
    private static double jawOff = -1.0;

    @Nullable
    private static String atTheMouth() {
        log(String.format("odo: his jaw drawn at most %.2f from where the server has it", jawOff));
        // (his breathing's on top: a block, of his 14)
        return jawOff < 0.0 ? "not watched" : jawOff < 1.5 ? null : jawOff + " off";
    }

    /** (A frame of it.) */
    private static void jaw(OdoIslandMonsterEntity odo) {
        double t = odo.moveSeconds(Minecraft.getInstance().getFrameTime());
        GeoBone jaw = bone(odo, "bone5");
        if (jaw != null && odo.getMove() == OdoMove.BITE && t > 0.5 && t < 0.9) {
            Vec3 drawn = place(odo, jaw).subtract(AT);
            Vec3 meant = OdoChecks.jaw(odo, t).subtract(AT);
            if (drawn.distanceTo(meant) > jawOff) {
                jawOff = drawn.distanceTo(meant);
                log(String.format("odo: %.2f s: his jaw drawn at %s, meant at %s", t, drawn, meant));
            }
        }
    }

    /** A searchlight on him: he whips round, rears up roaring, then drops his head to charge. */
    private static void light() {
        look("the light on him", 20.0, 7.0, 16.0, 0.0, 5.5, 1.0);
        server("odo: a searchlight, 100 blocks on", level -> {
            SearchlightEntity light = ModEntities.SEARCHLIGHT.get().create(level);
            OdoIslandMonsterEntity odo = onServer(level);
            if (light != null && odo != null) {
                light.moveTo(AT.x, AT.y, AT.z + 100.0, 180.0F, 0.0F);
                level.addFreshEntity(light);
                odo.spottedBy(light, null);
            }
        });
        for (double at : new double[] {0.2, 0.7, 1.3, 1.85}) {
            until("odo: his roar at it " + at, () -> onClient() != null && onClient().getMove() == OdoMove.REACT && onClient().moveSeconds(0.0F) >= at, 200);
            shot("odo_3_light_" + (int) Math.round(at * 100.0));
        }
        until("odo: over it", () -> onClient() != null && onClient().getMove() == OdoMove.NONE, 200);
        waitTicks(20);
    }

    /** At a run at the light, past the camera. */
    private static void run() {
        camera("odo running", AT.add(26.0, 5.0, 45.0), AT.add(0.0, 5.0, 42.0), 60);
        server("odo: off he goes", level -> {
            OdoIslandMonsterEntity odo = onServer(level);
            if (odo != null) {
                odo.setNoAi(false);
            }
        });
        until("odo: at a run", () -> onClient() != null && onClient().getZ() > AT.z + 26.0, 400);
        once("odo: watching his feet", () -> {
            foot[0] = foot[1] = was = null;
            slid = gone = 0.0;
        });
        until("odo: past the camera", () -> onClient() != null && onClient().getZ() > AT.z + 40.0, 200);
        once("odo: at it", () -> log("odo: running: " + (onClient() == null ? "gone" : onClient().drawnState())));
        shot("odo_5_running_a");
        waitTicks(4);
        shot("odo_5_running_b");
        waitTicks(4);
        shot("odo_5_running_c");
        until("odo: on past it", () -> onClient() != null && onClient().getZ() > AT.z + 62.0, 200);
        check("odo: his feet stay where he puts them", () -> {
            log(String.format("odo: ran %.1f blocks, the foot he had down sliding %.2f of them", gone, slid));
            return gone < 5.0 ? "hardly watched: " + gone : slid < gone * 0.4 ? null : "slid " + slid + " of " + gone;
        });
        until("odo: the light smashed, looking about him", () -> {
            var level = Minecraft.getInstance().level;
            if (level == null) {
                return false;
            }
            for (Entity e : level.entitiesForRendering()) {
                if (e instanceof SearchlightEntity) {
                    return false;
                }
            }
            return true;
        }, 600);
        camera("odo looking about", AT.add(20.0, 6.0, 110.0), AT.add(0.0, 5.0, 94.0), 60);
        waitTicks(40);
        shot("odo_7_looking_about");
        settled("running and stopping");
    }

    private static void settled(String what) {
        check("odo: " + what + ", no joint of his jumps", () -> {
            double most = fastest;
            String of = fastestOf;
            fastest = 0.0;
            fastestOf = "";
            log(String.format("odo: %s: his fastest joint %.1f degrees a tick (%s)", what, most, of));
            return most == 0.0 ? "not watched" : most < 45.0 ? null : of + ": " + most + " degrees a tick";
        });
    }

    /** (Every frame drawn) how each joint of his has turned since the last, and his feet. */
    private static void watch() {
        OdoIslandMonsterEntity odo = onClient();
        Minecraft mc = Minecraft.getInstance();
        if (odo == null) {
            return;
        }
        double now = odo.tickCount + mc.getFrameTime();
        double since = now - lastFrame;
        lastFrame = now;
        if (Float.isNaN(odo.drawnPartial)) {
            last.clear();       // (out of the picture, so not drawn: his joints are as they were when he left it)
            was = foot[0] = foot[1] = null;
            return;
        }
        odo.drawnPartial = Float.NaN;       // (his renderer sets it each time it draws him)
        for (String name : JOINTS) {
            GeoBone bone = bone(odo, name);
            if (bone == null) {
                continue;
            }
            double[] v = {bone.getRotX() * Mth.RAD_TO_DEG, bone.getRotY() * Mth.RAD_TO_DEG, bone.getRotZ() * Mth.RAD_TO_DEG};
            double[] before = last.put(name, v);
            if (before == null || since <= 0.0) {
                continue;
            }
            // (how far it's really turned, not each angle: the same turn can be told in quite different ones)
            double turned = Math.toDegrees(turn(before).difference(turn(v)).angle());
            // (a frame's worth of a tick at least: two frames in quick succession aren't a jump)
            double speed = Math.abs(Mth.wrapDegrees(turned)) / Math.max(since, 0.5);
            if (speed > fastest) {
                fastest = speed;
                fastestOf = String.format("%s, %.2f ticks, at %s %.2f s, from %.0f %.0f %.0f to %.0f %.0f %.0f, drawn as %s", name, since, odo.getMove(),
                        odo.moveSeconds(0.0F), before[0], before[1], before[2], v[0], v[1], v[2], odo.drawnState());
            }
        }
        jaw(odo);
        Vec3 here = odo.getPosition(mc.getFrameTime());
        double low = Double.MAX_VALUE;
        int down = -1;
        Vec3[] feet = new Vec3[2];
        for (int i = 0; i < 2; i++) {
            GeoBone bone = bone(odo, FEET[i]);
            if (bone == null) {
                return;
            }
            feet[i] = place(odo, bone);
            if (feet[i].y < low) {
                low = feet[i].y;
                down = i;
            }
        }
        if (was != null && foot[down] != null && odo.isRunning()) {
            gone += here.subtract(was).horizontalDistance();
            slid += feet[down].subtract(foot[down]).horizontalDistance();
        }
        was = here;
        foot[0] = feet[0];
        foot[1] = feet[1];
    }

    private static org.joml.Quaterniond turn(double[] degrees) {
        return new org.joml.Quaterniond().rotationZYX(Math.toRadians(degrees[2]), Math.toRadians(degrees[1]), Math.toRadians(degrees[0]));
    }

    /** Where a joint of his is, as last drawn. (A tracked bone's place is in blocks already, his scale in it.) */
    private static Vec3 place(OdoIslandMonsterEntity odo, GeoBone bone) {
        Vector3d p = bone.getLocalPosition();
        return odo.getPosition(Minecraft.getInstance().getFrameTime()).add(p.x, p.y, p.z);
    }

    @Nullable
    private static GeoBone bone(OdoIslandMonsterEntity odo, String name) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(odo) instanceof GeoEntityRenderer<?> r)) {
            return null;
        }
        GeoBone bone = r.getGeoModel().getBone(name).orElse(null);
        if (bone != null) {
            bone.setTrackingMatrices(true);
        }
        return bone;
    }

    @Nullable
    private static OdoIslandMonsterEntity onServer(ServerLevel level) {
        List<OdoIslandMonsterEntity> all = level.getEntitiesOfClass(OdoIslandMonsterEntity.class, new AABB(AT, AT).inflate(200.0));
        return all.isEmpty() ? null : all.get(0);
    }

    @Nullable
    private static OdoIslandMonsterEntity onClient() {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            for (Entity e : level.entitiesForRendering()) {
                if (e instanceof OdoIslandMonsterEntity odo && odo.isAlive()) {
                    return odo;
                }
            }
        }
        return null;
    }
}
