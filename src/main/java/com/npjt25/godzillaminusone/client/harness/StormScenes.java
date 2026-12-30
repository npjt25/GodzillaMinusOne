package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.client.GraphicsPresets;
import com.npjt25.godzillaminusone.client.ModConfigScreen;
import com.npjt25.godzillaminusone.client.StormClient;
import com.npjt25.godzillaminusone.client.render.StormClouds;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStormScript;
import com.npjt25.godzillaminusone.storm.KingGhidorahStormController;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormPhase;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimationController;

import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.add;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.keepPlayerAt;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.probe;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * King Ghidorah's storm, in the game: gathering over the player, from under it and from far off; his coming down out of it, his
 * landing and his roar; the storm that stays, by day and by night, and its lightning; his journey in it to a village, his coming
 * down on it and his passes over it; and its fading away. (What they do is tested in gametest.StormGameTests; these are the
 * pictures, and what of it only a client knows: that he comes down evenly on the screen, that it gets dark under it and light
 * again after it. CI's storm job; and storm-shaders, the first part of it with a shader pack on.)
 */
final class StormScenes {
    private static final Vec3 AT = new Vec3(200.5, -60.0, 200.5);
    private static final Vec3 VILLAGE = AT.add(0.0, 0.0, 430.0);
    private static final boolean SHADERS = ShotsHarness.SCENE.equals("storm-shaders");
    private static final int PACE = SHADERS ? 6 : 3;

    private StormScenes() {
    }

    @Nullable
    private static KingGhidorahEntity king() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof KingGhidorahEntity k && !k.isRemoved()) {
                    return k;
                }
            }
        }
        return null;
    }

    @Nullable
    private static StormClient.Seen storm() {
        return StormClient.storms().stream().findFirst().orElse(null);
    }

    private static KingGhidorahEntity serverKing(ServerLevel level) {
        List<KingGhidorahEntity> all = level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(AT, AT).inflate(1500.0));
        return all.isEmpty() ? null : all.get(0);
    }

    /** Him as the server has him: this client isn't told of him from far off, where some of the pictures are taken from. */
    @Nullable
    private static volatile KingGhidorahEntity his;

    @Nullable
    private static KingGhidorahEntity him() {
        KingGhidorahEntity k = his;
        if (k == null || k.isRemoved()) {
            Minecraft.getInstance().getSingleplayerServer().execute(() -> his = serverKing(Minecraft.getInstance().getSingleplayerServer().overworld()));
            return null;
        }
        return k;
    }

    /** Till he's {@code t} ticks into what he's doing with his storm (or done with it). */
    private static void reach(String what, int action, int t) {
        int[] waited = {0};
        add("storm: " + what, () -> {
            KingGhidorahEntity k = him();
            boolean there = k != null && (k.getAction() == action ? k.getActionTicks() >= t : waited[0] > 40 && !k.stormScript().active());
            return there || ++waited[0] > 1500;
        });
    }

    /** The camera there from here on, looking there: worked out from him and his storm as they are then. */
    private static void look(String what, BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> from) {
        once("storm: camera " + what, () -> {
            KingGhidorahEntity k = king() != null ? king() : him();
            StormClient.Seen s = storm();
            if (k == null || s == null) {
                log("storm: camera " + what + ": " + (k == null ? "he isn't here" : "no storm"));
                return;
            }
            Vec3[] v = from.apply(k, s);
            view(v[0], v[1]);
            keepPlayerAt(v[0]);
        });
    }

    /** What GeckoLib has on him at this moment (his moves' controller): what's really on the screen, whatever his script has him at. */
    private static String drawn(KingGhidorahEntity k) {
        AnimationController<?> c = k.getAnimatableInstanceCache().getManagerForId(k.getId()).getAnimationControllers().get("action");
        return c == null || c.getCurrentAnimation() == null || c.getAnimationState() == AnimationController.State.STOPPED ? "none"
                : c.getCurrentAnimation().animation().name().replace("animation.king_ghidorah.", "");
    }

    /** How many frames in a row what's drawn on him has been something other than what his script has him at; the most; where. */
    private static int behind;
    private static int mostBehind;
    private static String behindAt = "";

    /** (Every frame) whether he's drawn doing what he's at: a frame's grace, a new clip being taken up as the last one's drawn. */
    private static void watchClips() {
        KingGhidorahEntity k = king();
        KingGhidorahStormScript.Playing now = k == null || k.stormScript().unseen() ? null : k.stormScript().playing(Minecraft.getInstance().getFrameTime());
        if (now == null || drawn(k).equals(now.clip().name().toLowerCase(Locale.ROOT))) {
            behind = 0;
        } else if (++behind > mostBehind) {
            mostBehind = behind;
            behindAt = "drawn in " + drawn(k) + " for " + behind + " frames on end while at " + now.clip() + " (" + k.getActionTicks() + " ticks in)";
        }
    }

    private static void checkClips(String when) {
        check("storm: he's drawn doing what he's at, " + when, () -> {
            String how = mostBehind > 3 ? behindAt : null;
            mostBehind = behind = 0;
            return how;
        });
    }

    private static void moment(int action, int t, String picture, BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> from) {
        reach(picture, action, t);
        look(picture, from);
        waitTicks(2);
        shot("storm_" + picture);
        once("storm: " + picture, () -> {
            KingGhidorahEntity k = king();
            StormClient.Seen s = storm();
            log("storm: " + picture + ": " + (k == null ? "he isn't here" : k.stormScript().phase() + " at " + k.getActionTicks() + ", " + k.animationNow() + " (drawn: " + drawn(k) + "), at "
                    + String.format(Locale.ROOT, "%.1f %.1f %.1f", k.getX(), k.getY(), k.getZ()))
                    + (s == null ? "; no storm" : String.format(Locale.ROOT, "; the storm %.2f solid at %.0f %.0f %.0f, %d boxes, dark %.2f", s.storm.opacity(s.storm.born < 0 ? 0 : Minecraft.getInstance().level.getGameTime()),
                    s.x(1.0F), s.base(1.0F), s.z(1.0F), StormClouds.boxesDrawn(), StormClient.darkness(1.0F))));
        });
    }

    /** Along from where he lands, square to the way he faces, and up. */
    private static Vec3 beside(KingGhidorahStormScript script, double on, double aside, double up) {
        Vec3 way = script.landsAt().subtract(script.comesFrom()).multiply(1.0, 0.0, 1.0).normalize();
        return script.landsAt().add(way.scale(on)).add(-way.z * aside, up, way.x * aside);
    }

    /** The average colour of the top half of a frame (the sky). */
    private static double[] sky(NativeImage image) {
        double r = 0.0;
        double g = 0.0;
        double b = 0.0;
        int n = 0;
        for (int y = 0; y < image.getHeight() / 2; y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                int p = image.getPixelRGBA(x, y);
                r += p & 0xFF;
                g += p >> 8 & 0xFF;
                b += p >> 16 & 0xFF;
                n++;
            }
        }
        return new double[] {r / n, g / n, b / n, (0.299 * r + 0.587 * g + 0.114 * b) / n};
    }

    private static final double[][] SKY = new double[4][];

    private static void sample(String what, int into) {
        probe("storm: the sky, " + what, image -> {
            SKY[into] = sky(image);
            log(String.format(Locale.ROOT, "storm: the sky, %s: %.0f %.0f %.0f, brightness %.0f", what, SKY[into][0], SKY[into][1], SKY[into][2], SKY[into][3]));
        });
    }

    static void script() {
        server("storm: as long gathering as these pictures are timed for", level -> {
            com.npjt25.godzillaminusone.Config.STORM_FORMATION.set(15.0);
            com.npjt25.godzillaminusone.Config.STORM_DISSIPATION.set(15.0);
        });
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "time set 6000", "weather clear");
        once("storm: how far's drawn", () -> Minecraft.getInstance().options.renderDistance().set(12));
        camera("storm: under it", AT.add(0.0, 2.0, 0.0), AT.add(0.0, 40.0, 100.0), 75);
        waitTicks(100);
        shot("storm_00_before");
        sample("before", 0);
        if (UNIFORMS) {
            uniforms();
            return;
        }
        slow(PACE);
        entrance();
        itStays();
        if (SHADERS) {
            check("storm: a shader pack can ask about it", () -> com.npjt25.godzillaminusone.client.ShaderStorm.told() ? null : "Oculus's uniforms couldn't be added to");
        }
        if (!SHADERS) {
            screens();
            journey();
        }
        itGoes();
        slow(1);
        blackRain();
    }

    // ------------------------------------------------------------------ what a shader pack's told (tools/ci/storm_check_pack)

    private static final boolean UNIFORMS = ShotsHarness.SCENE.equals("storm-uniforms");

    /** The three squares in the bottom left corner: nine numbers, 0 to 1. */
    private static void told(String what, java.util.function.Function<double[], String> wrong) {
        double[] got = new double[9];
        probe("storm: a shader pack's told: " + what, image -> {
            for (int i = 0; i < 3; i++) {
                int p = image.getPixelRGBA(8 + 16 * i, image.getHeight() - 8);
                got[3 * i] = (p & 0xFF) / 255.0;
                got[3 * i + 1] = (p >> 8 & 0xFF) / 255.0;
                got[3 * i + 2] = (p >> 16 & 0xFF) / 255.0;
            }
        });
        check("storm: a shader pack's told: " + what, () -> {
            String no = wrong.apply(got);
            log("storm: a shader pack's told: " + what + ": " + java.util.Arrays.toString(got));
            return no;
        });
    }

    private static void uniforms() {
        check("storm: a shader pack can ask about it", () -> com.npjt25.godzillaminusone.client.ShaderStorm.told() ? null : "Oculus's uniforms couldn't be added to");
        told("nothing, with none there", v -> v[0] == 0.0 && v[1] == 0.0 && v[2] == 0.0 ? null : "something");
        server("storm: he's called", level -> level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level).withPosition(AT), "godzilla ghidorah entrance"));
        until("storm: this client's told of it", () -> storm() != null, 200);
        waitTicks(150);
        told("half of it gathered", v -> v[0] == 1.0 && v[1] > 0.2 && v[1] < 0.8 && v[2] > 0.2 && v[2] < 0.8 ? null : "not half");
        waitTicks(210);
        told("all of it, under it", v -> v[0] == 1.0 && v[1] > 0.98 && v[2] > 0.98 && Math.abs(v[3] - 0.3) < 0.02 && Math.abs(v[4] - 0.5) < 0.02
                && v[6] < 0.05 && v[7] > 0.05 ? null : "not all");
        shot("uniforms_01_under");
        once("storm: not to be told", () -> com.npjt25.godzillaminusone.ClientConfig.SHADER_INTEGRATION.set(false));
        waitTicks(5);
        told("nothing, with that turned off", v -> v[0] == 0.0 && v[1] == 0.0 && v[2] == 0.0 ? null : "something");
        once("storm: told again", () -> com.npjt25.godzillaminusone.ClientConfig.SHADER_INTEGRATION.set(true));
        camera("storm: 400 blocks off", AT.add(-400.0, 30.0, 0.0), new Vec3(AT.x, 60.0, AT.z), 75);
        waitTicks(100);
        told("half of it, 400 blocks off", v -> Math.abs(v[1] - 0.5) < 0.04 && Math.abs(v[6] - 0.4) < 0.03 ? null : "not half");
        camera("storm: 700 blocks off", AT.add(-700.0, 30.0, 0.0), new Vec3(AT.x, 60.0, AT.z), 75);
        waitTicks(100);
        told("none of it, 700 blocks off", v -> v[1] < 0.01 ? null : "some");
        commands("kill @e[type=!player]");
        waitTicks(10);
    }

    // ------------------------------------------------------------------ black rain, and the messages

    private static void rain(String what, float radius, boolean falls) {
        once("rain: " + what, () -> com.npjt25.godzillaminusone.client.ClientFx.handle(new com.npjt25.godzillaminusone.network.FxPacket(
                com.npjt25.godzillaminusone.network.FxPacket.Type.BLACK_RAIN, AT, radius, 20.0F)));
        waitTicks(90);
        check("rain: " + what, () -> (com.npjt25.godzillaminusone.client.ClientFx.blackRain(1.0F) > 0.9F) == falls
                && (com.npjt25.godzillaminusone.client.render.BlackRain.drawn() > 100) == falls ? null
                : "settings " + com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN.get() + " " + com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN_AFTER_BREATH.get() + ", rain " + com.npjt25.godzillaminusone.client.ClientFx.blackRain(1.0F) + ", drawn " + com.npjt25.godzillaminusone.client.render.BlackRain.drawn());
    }

    private static void blackRain() {
        camera("rain: out in it", AT.add(0.0, 2.0, 0.0), AT.add(60.0, 8.0, 60.0), 75);
        waitTicks(40);
        shot("rain_00_before");
        once("rain: not after a breath", () -> com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN_AFTER_BREATH.set(false));
        rain("turned off after a breath, none falls", -150.0F, false);
        once("rain: after a breath too", () -> com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN_AFTER_BREATH.set(true));
        rain("after a breath, it falls", -150.0F, true);
        shot("rain_01");
        camera("rain: looking up", AT.add(0.0, 2.0, 0.0), AT.add(30.0, 30.0, 10.0), 75);
        waitTicks(10);
        shot("rain_02_up");
        once("rain: none at all", () -> com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN.set(false));
        waitTicks(80);
        check("rain: turned off as it falls, it stops", () -> com.npjt25.godzillaminusone.client.ClientFx.blackRain(1.0F) < 0.01F ? null
                : "rain " + com.npjt25.godzillaminusone.client.ClientFx.blackRain(1.0F));
        once("rain: (put back)", () -> com.npjt25.godzillaminusone.ClientConfig.BLACK_RAIN.set(true));
        check("rain: messages are shown, or not, as the settings say", () -> {
            net.minecraft.network.chat.Component ours = net.minecraft.network.chat.Component.translatable("message.godzillaminusone.black_rain");
            net.minecraft.network.chat.Component other = net.minecraft.network.chat.Component.translatable("chat.type.text");
            boolean on = com.npjt25.godzillaminusone.client.Notices.shown(ours);
            com.npjt25.godzillaminusone.ClientConfig.SHOW_MESSAGES.set(false);
            boolean off = com.npjt25.godzillaminusone.client.Notices.shown(ours);
            boolean theirs = com.npjt25.godzillaminusone.client.Notices.shown(other);
            com.npjt25.godzillaminusone.ClientConfig.SHOW_MESSAGES.set(true);
            return on && !off && theirs ? null : on + " " + off + " " + theirs;
        });
    }

    // ------------------------------------------------------------------ gathering, and out of it he comes

    private static final Vec3 FAR = AT.add(-470.0, 70.0, -60.0);
    private static final BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> FROM_FAR = (k, s) -> new Vec3[] {FAR, new Vec3(AT.x, 60.0, AT.z)};
    private static final BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> FROM_UNDER = (k, s) -> new Vec3[] {AT.add(0.0, 2.0, 0.0), AT.add(0.0, 40.0, 100.0)};

    private static final double[] LAST = {Double.NaN, 0.0, 0.0, 0.0, 0.0, 0.0};

    private static void entrance() {
        int action = KingGhidorahEntity.ACTION_STORM_ENTRANCE;
        int[] began = {0};
        server("storm: he's called", level -> level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level).withPosition(AT), "godzilla ghidorah entrance"));
        once("storm: mark", () -> began[0] = now());
        until("storm: this client's told of it", () -> storm() != null, 200);
        if (!SHADERS) {
            moment(action, 40, "01_gathering_far", FROM_FAR);
            moment(action, 110, "02_gathering_far", FROM_FAR);
            moment(action, 165, "03_gathering_far", FROM_FAR);
        } else {
            moment(action, 130, "02_gathering_far", FROM_FAR);
        }
        moment(action, 200, "04_gathering_under", FROM_UNDER);
        moment(action, 310, "05_whole_far", FROM_FAR);
        moment(action, 415, "06_whole_under", FROM_UNDER);       // (time for the ground to be drawn there again)
        waitTicks(4);
        sample("under it, whole", 1);
        check("storm: it's as dark under it as the picture it's made after", () -> SKY[0] == null || SKY[1] == null ? "nothing to go by"
                : SKY[1][3] < SKY[0][3] * (SHADERS ? 0.65 : 0.55) && SKY[1][3] > 15.0 ? null : String.format(Locale.ROOT, "brightness %.0f, was %.0f before it", SKY[1][3], SKY[0][3]));
        check("storm: no rain, and the world's own weather as it was", () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.level.isRaining() || mc.level.isThundering() || StormClient.rain(1.0F) > 0.0F ? "raining " + mc.level.isRaining() + ", under it " + StormClient.rain(1.0F) : null;
        });
        check("storm: he isn't to be seen yet", () -> {
            KingGhidorahEntity k = king();
            return k == null ? null : k.stormScript().hidden() ? null : "he's " + k.stormScript().phase();
        });
        // on his way down, every frame: where he's drawn, by the clock
        once("storm: his descent's watched", () -> {
            LAST[0] = Double.NaN;
            ShotsHarness.eachFrame = () -> {
                watchClips();
                KingGhidorahEntity k = king();
                if (k == null || k.getAction() != action || k.getActionTicks() < 442 || k.getActionTicks() > 598) {
                    return;
                }
                float partial = Minecraft.getInstance().getFrameTime();
                Vec3 p = k.getPosition(partial);
                double t = now() + partial;      // (this client's own ticks: the world's time jumps when the server puts it right)
                if (!Double.isNaN(LAST[0]) && t > LAST[0] + 0.5) {
                    double v = (p.y - LAST[1]) / (t - LAST[0]);
                    LAST[2] = Math.max(LAST[2], v);
                    LAST[3] = Math.min(LAST[3], v);
                    LAST[4]++;
                }
                if (Double.isNaN(LAST[0]) || t > LAST[0] + 0.5) {
                    LAST[0] = t;
                    LAST[1] = p.y;
                }
            };
        });
        moment(action, 462, "07_descent", (k, s) -> new Vec3[] {beside(k.stormScript(), 30.0, 110.0, 14.0), k.position().add(0.0, 20.0, 0.0)});
        moment(action, 490, "08_descent", (k, s) -> new Vec3[] {beside(k.stormScript(), 30.0, 110.0, 14.0), k.position().add(0.0, 25.0, 0.0)});
        moment(action, 515, "09_descent_front", (k, s) -> new Vec3[] {beside(k.stormScript(), 90.0, 20.0, 3.0), k.position().add(0.0, 28.0, 0.0)});
        moment(action, 540, "10_descent_front", (k, s) -> new Vec3[] {beside(k.stormScript(), 90.0, 20.0, 3.0), k.position().add(0.0, 28.0, 0.0)});
        moment(action, 565, "11_landing", (k, s) -> new Vec3[] {beside(k.stormScript(), 40.0, 100.0, 10.0), k.position().add(0.0, 28.0, 0.0)});
        moment(action, 588, "12_landing", (k, s) -> new Vec3[] {beside(k.stormScript(), 40.0, 100.0, 10.0), k.position().add(0.0, 28.0, 0.0)});
        moment(action, 603, "13_impact", (k, s) -> new Vec3[] {beside(k.stormScript(), 40.0, 100.0, 10.0), k.position().add(0.0, 24.0, 0.0)});
        moment(action, 611, "14_impact", (k, s) -> new Vec3[] {beside(k.stormScript(), 85.0, 30.0, 6.0), k.position().add(0.0, 22.0, 0.0)});
        moment(action, 635, "15_rising", (k, s) -> new Vec3[] {beside(k.stormScript(), 85.0, 30.0, 6.0), k.position().add(0.0, 26.0, 0.0)});
        check("storm: he came down evenly, never back up, as he was drawn", () -> {
            String how = String.format(Locale.ROOT, "%.0f frames: from %.2f to %.2f blocks a tick", LAST[4], LAST[3], LAST[2]);
            log("storm: his descent, " + how);
            return LAST[4] < 10 ? "hardly watched: " + how : LAST[2] < 0.05 && LAST[3] > -3.0 ? null : how;
        });
        moment(action, 672, "16_roar", (k, s) -> new Vec3[] {beside(k.stormScript(), 95.0, 24.0, 5.0), k.position().add(0.0, 34.0, 0.0)});
        moment(action, 702, "17_roar", (k, s) -> new Vec3[] {beside(k.stormScript(), 120.0, 10.0, 5.0), k.position().add(0.0, 36.0, 0.0)});
        moment(action, 730, "18_roar", (k, s) -> new Vec3[] {beside(k.stormScript(), 95.0, -40.0, 5.0), k.position().add(0.0, 34.0, 0.0)});
        until("storm: himself again", () -> king() != null && !king().stormScript().active(), 300);
        checkClips("coming down, landing, rising, roaring");
        once("storm: watched enough", () -> ShotsHarness.eachFrame = null);
        look("his stance", (k, s) -> new Vec3[] {beside(k.stormScript(), 95.0, 24.0, 5.0), k.position().add(0.0, 32.0, 0.0)});
        waitTicks(6);
        shot("storm_19_stance");
        check("storm: his landing and his roar are heard, once each", () -> {
            int lands = heard(began[0], "king_ghidorah.heavy_landing").size();
            int roars = heard(began[0], "king_ghidorah.entrance_roar").size();
            return lands >= 1 && roars == 1 ? null : lands + " landings, " + roars + " roars";
        });
    }

    // ------------------------------------------------------------------ the storm that stays, its lightning, by night

    private static void itStays() {
        server("storm: he stands still for the pictures", level -> {
            KingGhidorahEntity k = serverKing(level);
            if (k != null) {
                k.setNoAi(true);
            }
        });
        look("under it", (k, s) -> new Vec3[] {beside(k.stormScript(), 150.0, 30.0, 4.0), k.position().add(0.0, 45.0, 0.0)});
        waitTicks(20);
        shot("storm_20_stays");
        check("storm: it stays, whole, over him", () -> {
            StormClient.Seen s = storm();
            KingGhidorahEntity k = king();
            return s == null || k == null ? "gone" : s.storm.isGoing() ? "going" : Math.hypot(s.x(1.0F) - k.getX(), s.z(1.0F) - k.getZ()) > 90.0 ? "not over him" : null;
        });
        bolts("21_lightning");
        commands("time set 18000");
        waitTicks(30);
        shot("storm_22_night");
        bolts("23_lightning_night");
        look("from far off", FROM_FAR);
        waitTicks(30);
        shot("storm_24_night_far");
        commands("time set 6000");
        look("from further off than the game draws the ground", (k, s) -> new Vec3[] {AT.add(-960.0, 110.0, -120.0), new Vec3(AT.x, 80.0, AT.z)});
        waitTicks(60);
        shot("storm_24b_beyond_the_ground");
        // (so far off he's put away with his chunk: back to him, and till he's here again)
        once("storm: back to him", () -> keepPlayerAt(AT.add(60.0, 40.0, 0.0)));
        until("storm: he's back in the world", () -> king() != null, 400);
        look("from inside it", (k, s) -> new Vec3[] {new Vec3(AT.x, s.base(1.0F) + 22.0, AT.z), new Vec3(AT.x + 60.0, s.base(1.0F) + 24.0, AT.z + 60.0)});
        waitTicks(30);
        shot("storm_25_inside");
        look("from over it", (k, s) -> new Vec3[] {new Vec3(AT.x - 200.0, s.base(1.0F) + 110.0, AT.z), new Vec3(AT.x, s.base(1.0F) + 40.0, AT.z)});
        waitTicks(30);
        shot("storm_26_from_above");
        // (and he may have been put away again)
        once("storm: back to him", () -> keepPlayerAt(AT.add(60.0, 40.0, 0.0)));
        until("storm: he's still in the world", () -> king() != null, 400);
    }

    private static void bolts(String picture) {
        int[] before = {0};
        once("storm: bolts so far", () -> before[0] = StormClient.bolts());
        server("storm: lightning in front of the camera", level -> {
            KingGhidorahEntity k = serverKing(level);
            Storm s = k == null ? null : KingGhidorahStormController.get(level).of(k.getUUID());
            if (s != null) {
                Vec3 behind = beside(k.stormScript(), -40.0, 45.0, 0.0);
                Vec3 other = beside(k.stormScript(), -60.0, -70.0, 0.0);
                KingGhidorahStormController.get(level).strikeAt(level, s, behind.x, behind.z, level.getGameTime());
                KingGhidorahStormController.get(level).strikeAt(level, s, other.x, other.z, level.getGameTime());
            }
        });
        until("storm: " + picture + ": struck here", () -> StormClient.bolts() >= before[0] + 2, 40);
        shot("storm_" + picture);
    }

    // ------------------------------------------------------------------ the readout, and the settings

    private static void screens() {
        server("storm: the readout's asked for", level -> level.getServer().getCommands().performPrefixedCommand(
                serverPlayer(level).createCommandSourceStack().withSuppressedOutput().withPermission(4), "godzilla ghidorah debug"));
        look("under it", (k, s) -> new Vec3[] {beside(k.stormScript(), 150.0, 30.0, 4.0), k.position().add(0.0, 45.0, 0.0)});
        once("storm: its overlay drawn", () -> Minecraft.getInstance().options.hideGui = false);
        waitTicks(20);
        shot("storm_27_debug");
        check("storm: the readout says it all", () -> StormClient.debugLines().size() >= 13 ? null : StormClient.debugLines().toString());
        server("storm: the readout off", level -> level.getServer().getCommands().performPrefixedCommand(
                serverPlayer(level).createCommandSourceStack().withSuppressedOutput().withPermission(4), "godzilla ghidorah debug"));
        until("storm: the readout's gone", () -> StormClient.debugLines().isEmpty(), 60);
        once("storm: its settings", () -> {
            Minecraft.getInstance().options.hideGui = true;
            Minecraft.getInstance().setScreen(new ModConfigScreen(null, 2));
        });
        waitTicks(5);
        shot("storm_28_settings");
        once("storm: its clouds', the messages' and the rain's", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 3)));
        waitTicks(5);
        shot("storm_29_settings");
        once("settings: graphics", () -> Minecraft.getInstance().setScreen(new ModConfigScreen(null, 4)));
        waitTicks(5);
        shot("settings_graphics");
        check("settings: the graphics presets set what they say, High as the mod comes", () -> {
            GraphicsPresets was = GraphicsPresets.current();
            GraphicsPresets.LOW.apply();
            if (GraphicsPresets.current() != GraphicsPresets.LOW || ClientConfig.EFFECT_PARTICLES.get() != 0.35) {
                return "not low: " + GraphicsPresets.current();
            }
            GraphicsPresets.HIGH.apply();
            return GraphicsPresets.current() == GraphicsPresets.HIGH && ClientConfig.LEAST_DETAIL.get() == 1.0 ? null
                    : "not high after low (it was at " + was + "): " + GraphicsPresets.current();
        });
        once("storm: its settings closed", () -> Minecraft.getInstance().setScreen(null));
    }

    // ------------------------------------------------------------------ to a village in it, down on it, and over it

    private static final double[] MOVES = new double[6];

    private static void journey() {
        int departs = KingGhidorahEntity.ACTION_STORM_DEPART;
        int arrives = KingGhidorahEntity.ACTION_STORM_ARRIVE;
        once("storm: near him", () -> keepPlayerAt(AT.add(0.0, 4.0, 0.0)));
        until("storm: he's here, before he goes", () -> king() != null, 400);
        server("storm: a village", level -> {
            // (wherever he's come down, he's not to be left out of what's ticked as the camera's moved off from him)
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    level.setChunkForced((BlockPos.containing(AT).getX() >> 4) + x, (BlockPos.containing(AT).getZ() >> 4) + z, true);
                }
            }
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    level.setChunkForced((BlockPos.containing(VILLAGE).getX() >> 4) + x, (BlockPos.containing(VILLAGE).getZ() >> 4) + z, true);
                }
            }
            BeamScenes.street(level, VILLAGE);
            BeamScenes.street(level, VILLAGE.add(0.0, 0.0, 46.0));
            BeamScenes.street(level, VILLAGE.add(0.0, 0.0, -46.0));
            for (int i = 0; i < 6; i++) {
                Villager v = EntityType.VILLAGER.create(level);
                v.moveTo(VILLAGE.add(-25.0 + 10.0 * i, 0.0, i % 2 == 0 ? 2.0 : -2.0));
                level.addFreshEntity(v);
            }
        });
        look("him, before he goes", (k, s) -> new Vec3[] {k.position().add(115.0, 10.0, 30.0), k.position().add(0.0, 26.0, 0.0)});
        waitTicks(80);      // (for the ground there to be drawn)
        server("storm: off to it", level -> {
            KingGhidorahEntity k = serverKing(level);
            if (k != null) {
                k.setNoAi(false);
                k.setHealth(k.getMaxHealth());
                k.seekVillage(BlockPos.containing(VILLAGE));
            }
        });
        once("storm: he's watched", () -> ShotsHarness.eachFrame = StormScenes::watchClips);
        BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> side = (k, s) -> new Vec3[] {
                k.stormScript().comesFrom().add(115.0, 10.0, 30.0), k.position().add(0.0, 26.0, 0.0)};
        moment(departs, 50, "30_departure", side);
        moment(departs, 82, "31_departure", side);
        moment(departs, 98, "32_departure", side);
        moment(departs, 125, "33_ascent", side);
        moment(departs, 175, "34_ascent", side);
        moment(departs, 215, "35_into_the_clouds", side);
        until("storm: on its way", () -> storm() != null && storm().storm.trip != null, 300);
        checkClips("turning, crouching, off the ground, up into it");
        once("storm: its way's watched", () -> {
            java.util.Arrays.fill(MOVES, 0.0);
            MOVES[0] = Double.NaN;
            ShotsHarness.eachFrame = () -> {
                StormClient.Seen s = storm();
                if (s == null || s.storm.trip == null) {
                    MOVES[0] = Double.NaN;
                    return;
                }
                float partial = Minecraft.getInstance().getFrameTime();
                // (the client's own ticks, which it's moved by: the world's clock is put right by the server now and then)
                double t = Minecraft.getInstance().gui.getGuiTicks() + partial;
                if (Double.isNaN(MOVES[0]) || t > MOVES[0] + 0.5) {
                    double z = s.z(partial);
                    if (!Double.isNaN(MOVES[0])) {
                        double v = (z - MOVES[1]) / (t - MOVES[0]) * 20.0;
                        MOVES[2] = Math.max(MOVES[2], v);
                        MOVES[3] = Math.min(MOVES[3], v);
                        MOVES[4]++;
                    }
                    MOVES[0] = t;
                    MOVES[1] = z;
                }
            };
        });
        for (int i = 0; i < 3; i++) {
            look("along with it", (k, s) -> new Vec3[] {new Vec3(s.x(1.0F) + 40.0, -52.0, s.z(1.0F) + 60.0), new Vec3(s.x(1.0F), 40.0, s.z(1.0F) + 200.0)});
            waitTicks(50);
            if (i == 1) {
                shot("storm_36_travelling");
            }
        }
        check("storm: he's hidden in it on the way", () -> king() == null || king().stormScript().hidden() ? null : "he's " + king().stormScript().phase());
        once("storm: camera at the village", () -> {
            Vec3 eye = VILLAGE.add(-70.0, 8.0, -90.0);
            view(eye, VILLAGE.add(0.0, 60.0, 0.0));
            keepPlayerAt(eye);
        });
        moment(arrives, 60, "37_over_the_village", (k, s) -> new Vec3[] {VILLAGE.add(-70.0, 8.0, -90.0), VILLAGE.add(0.0, 60.0, 0.0)});
        check("storm: it moved evenly, as it was drawn", () -> {
            ShotsHarness.eachFrame = null;
            String how = String.format(Locale.ROOT, "%.0f times looked at: from %.1f to %.1f blocks a second", MOVES[4], MOVES[3], MOVES[2]);
            log("storm: its way, " + how);
            ShotsHarness.eachFrame = StormScenes::watchClips;
            return MOVES[4] < 10 ? "hardly watched: " + how : MOVES[3] > -1.0 && MOVES[2] < 32.0 ? null : how;
        });
        moment(arrives, 160, "38_village_descent", (k, s) -> new Vec3[] {VILLAGE.add(-70.0, 8.0, -90.0), k.position().add(0.0, 20.0, 0.0)});
        moment(arrives, 215, "39_village_descent", (k, s) -> new Vec3[] {VILLAGE.add(-70.0, 8.0, -90.0), k.position().add(0.0, 24.0, 0.0)});
        until("storm: at the village, on foot", () -> king() != null && king().stormScript().phase() == StormPhase.VILLAGE_DESTRUCTION || king() != null && !king().stormScript().active(), 500);
        checkClips("coming down on the village");
        once("storm: watched enough", () -> ShotsHarness.eachFrame = null);
        waitTicks(60);
        look("the village", (k, s) -> new Vec3[] {VILLAGE.add(-95.0, 30.0, -95.0), VILLAGE.add(0.0, 14.0, 0.0)});
        waitTicks(4);
        shot("storm_40_at_the_village");
        // up over it
        boolean[] up = {false};
        int[] waited = {0};
        server("storm: up over it", level -> up[0] = false);
        add("storm: up over it, as soon as he can", () -> {
            Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                ServerLevel level = Minecraft.getInstance().getSingleplayerServer().overworld();
                KingGhidorahEntity k = serverKing(level);
                if (k != null && !up[0]) {
                    up[0] = k.isRaiding() || !k.isBusy() && k.raidNow(level);
                }
            });
            return up[0] || ++waited[0] > 1200;
        });
        checkServer("storm: he took off over the village", level -> up[0] ? null : "he never did: " + (serverKing(level) == null ? "gone" : serverKing(level).conquestState()));
        waitTicks(110);
        look("him, circling", (k, s) -> new Vec3[] {VILLAGE.add(-95.0, 30.0, -95.0), k.position().add(VILLAGE).scale(0.5).add(0.0, 20.0, 0.0)});
        waitTicks(2);
        shot("storm_41_circling");
        until("storm: his beams, from the air", () -> king() != null && king().isFlying() && king().getAction() == KingGhidorahEntity.ACTION_BEAM && king().getActionTicks() > 45, 600);
        look("his pass", (k, s) -> new Vec3[] {VILLAGE.add(-95.0, 30.0, -95.0), k.position().add(VILLAGE).scale(0.5).add(0.0, 14.0, 0.0)});
        waitTicks(2);
        shot("storm_42_pass");
        waitTicks(25);
        look("his pass", (k, s) -> new Vec3[] {VILLAGE.add(-95.0, 30.0, -95.0), k.position().add(VILLAGE).scale(0.5).add(0.0, 14.0, 0.0)});
        waitTicks(1);
        shot("storm_43_pass");
        waitTicks(120);
        look("the village", (k, s) -> new Vec3[] {VILLAGE.add(-95.0, 30.0, -95.0), VILLAGE.add(0.0, 14.0, 0.0)});
        waitTicks(4);
        shot("storm_44_village_after");
    }

    // ------------------------------------------------------------------ and it goes

    private static void itGoes() {
        server("storm: he stands still", level -> {
            KingGhidorahEntity k = serverKing(level);
            if (k != null) {
                k.setNoAi(true);
            }
        });
        waitTicks(10);
        BiFunction<KingGhidorahEntity, StormClient.Seen, Vec3[]> under = (k, s) -> new Vec3[] {k.position().add(110.0, 40.0, 60.0), k.position().add(110.0, 78.0, 160.0)};
        // (off to one side of him, over the roofs, looking away from him: the same sky as before he came)
        look("under it", under);
        waitTicks(20);
        server("storm: he dies", level -> {
            KingGhidorahEntity k = serverKing(level);
            if (k != null) {
                k.kill();
            }
        });
        until("storm: it's going", () -> storm() == null || storm().storm.isGoing(), 60);
        waitTicks(75);
        shot("storm_50_going");
        waitTicks(75);
        shot("storm_51_going");
        waitTicks(75);
        shot("storm_52_going");
        until("storm: it's gone", () -> storm() == null, 200);
        waitTicks(60);
        sample("after it", 2);
        shot("storm_53_gone");
        check("storm: it's as light after it as before it", () -> SKY[0] == null || SKY[2] == null ? "nothing to go by"
                : Math.abs(SKY[2][3] - SKY[0][3]) < (SHADERS ? 60.0 : 25.0) && StormClient.darkness(1.0F) < 0.02F ? null
                : String.format(Locale.ROOT, "brightness %.0f, was %.0f; darkness %.2f", SKY[2][3], SKY[0][3], StormClient.darkness(1.0F)));
        commands("kill @e[type=!player]");
        waitTicks(10);
    }
}
