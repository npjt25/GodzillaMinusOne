package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.client.IntimidationClient;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.look;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.untilServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Minus Zero's underwater intimidation display in the game (CI's client jobs), at night: a pool 100 blocks across and
 * 28 deep, the player (in creative, not a spectator: spectators don't set it off) diving in the middle of it, 13
 * blocks down, Minus Zero put in 40 blocks off, swimming, his AI on. Checked: he starts it for the player himself; the
 * recording heard once, from its start; the client's timeline the server's; his glow the recording's, through its
 * first pulse (2.2 s), the quiet after it (4.5 s, dark), the loud stretch after that (6.3 s, Minecraft muted: no
 * difference to the glow) and its loudest (13.3 s, plates and eyes both near full), a shot at each, the diver looking
 * at him; then the player up out of the water: it's broken off, its sound and glow gone within a second or so.
 */
final class IntimidationScenes {
    private static final Vec3 AT = new Vec3(3200.5, -60.0, 1000.5);
    /** The pool: x and z from AT - 50 to AT + 49; water from -60 up to -33 (its surface at -33 + 8/9). */
    private static final int HALF = 50;
    private static final int TOP = -33;
    private static final double SURFACE = TOP + 8.0 / 9.0;
    /** Where the diver's feet are (13 blocks under the surface), and how far off Minus Zero is put in. */
    private static final double DIVER_Y = -47.0;
    private static final double OFF = 40.0;

    private IntimidationScenes() {
    }

    static void script() {
        int x0 = (int) Math.floor(AT.x) - HALF;
        int z0 = (int) Math.floor(AT.z) - HALF;
        int x1 = x0 + 2 * HALF - 1;
        int z1 = z0 + 2 * HALF - 1;
        camera("intimidation: the pool", new Vec3(AT.x, -10.0, AT.z - 20.0), AT, 70);
        waitTicks(80);
        List<String> fills = new ArrayList<>();
        fills.add("gamerule mobGriefing false");
        fills.add("time set 18000");
        fills.add("weather clear");
        // (stone brick walls a block above the water; the ground's its floor)
        fills.add(String.format("fill %d -61 %d %d %d %d minecraft:stone_bricks", x0 - 1, z0 - 1, x1 + 1, TOP + 1, z0 - 1));
        fills.add(String.format("fill %d -61 %d %d %d %d minecraft:stone_bricks", x0 - 1, z1 + 1, x1 + 1, TOP + 1, z1 + 1));
        fills.add(String.format("fill %d -61 %d %d %d %d minecraft:stone_bricks", x0 - 1, z0, x0 - 1, TOP + 1, z1));
        fills.add(String.format("fill %d -61 %d %d %d %d minecraft:stone_bricks", x1 + 1, z0, x1 + 1, TOP + 1, z1));
        for (int y = -60; y <= TOP; y += 3) {
            fills.add(String.format("fill %d %d %d %d %d %d minecraft:water", x0, y, z0, x1, Math.min(TOP, y + 2), z1));
        }
        commands(fills.toArray(new String[0]));
        waitTicks(20);
        // the diver: in the middle, 13 blocks down, in creative (still, as if treading water), looking east to where
        // Minus Zero comes in; under long enough for his eyes to get used to the water
        Vec3 eye = new Vec3(AT.x, DIVER_Y + 1.62, AT.z);
        Vec3 zeroAt = new Vec3(AT.x + OFF, SURFACE - GodzillaEntity.SWIM_SINK * GodzillaMinusZeroEntity.SCALE, AT.z);
        float[] angles = look(eye, zeroAt.add(0.0, 6.0, 0.0));
        once("intimidation: the game's camera", () -> view(null, null));
        server("intimidation: the diver", level -> {
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.teleportTo(level, eye.x, DIVER_Y, eye.z, angles[0], angles[1]);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        once("intimidation: first person, looking east", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.fov().set(70);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (mc.player != null) {
                mc.player.setYRot(angles[0]);
                mc.player.setXRot(angles[1]);
            }
        });
        waitTicks(220);
        check("intimidation: the diver under water, not a spectator", () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && GodzillaMinusZeroEntity.eyesUnderWater(mc.player) && !mc.player.isSpectator() ? null
                    : "not under water as a player";
        });
        int[] start = {0};
        once("intimidation: mark", () -> start[0] = now());
        server("intimidation: Minus Zero put in, 40 blocks off, his AI on", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            if (zero != null) {
                zero.moveTo(zeroAt.x, zeroAt.y, zeroAt.z, 90.0F, 0.0F);
                zero.setYBodyRot(90.0F);
                zero.setYHeadRot(90.0F);
                zero.skipIntro();
                zero.setBreathCooldown(20 * 600);
                level.addFreshEntity(zero);
            }
        });
        untilServer("intimidation: he starts it for the diver himself", level -> {
            GodzillaMinusZeroEntity zero = onServer(level);
            return zero != null && zero.intimidationOn() && zero.intimidationTargetId() == serverPlayer(level).getId();
        }, 200);
        until("intimidation: on the client", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            return zero != null && !Double.isNaN(IntimidationClient.secondsInto(zero));
        }, 100);
        check("intimidation: the recording heard, once, from its start", () -> {
            int whole = heard(start[0], "godzilla_minus_zero_intimidation").size();
            int parts = 0;
            for (int i = 1; i <= 6; i++) {
                parts += heard(start[0], "godzilla_minus_zero_intimidation_part_" + i).size();
            }
            return whole == 1 && parts == 0 ? null : "the recording " + whole + " times, its parts " + parts;
        });
        check("intimidation: the client's timeline the server's", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            Minecraft mc = Minecraft.getInstance();
            if (zero == null || mc.level == null) {
                return "gone";
            }
            double client = IntimidationClient.secondsInto(zero);
            double server = ((int) mc.level.getGameTime() - zero.intimidationStart()) / 20.0;
            log(String.format("intimidation: %.3f s into it on the client, %.3f by the game's time", client, server));
            return Math.abs(client - server) < 0.3 ? null : String.format("%.3f / %.3f", client, server);
        });
        // through it: a shot at each moment, the diver turned on him
        moment("1_first_pulse", 2.17, 0.10F, false);
        double[] volume = {1.0};
        once("intimidation: Minecraft muted", () -> {
            volume[0] = Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.MASTER).get();
            Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        });
        moment("2_quiet", 4.50, -1.0F, false);
        moment("3_loud", 6.25, 0.60F, false);
        once("intimidation: Minecraft's sound back on", () -> Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.MASTER).set(volume[0]));
        moment("4_loudest", 13.24, 0.85F, true);
        // up out of the water: broken off, faded out
        List<SoundInstance> sounds = new ArrayList<>();
        once("intimidation: its sounds", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            if (zero != null) {
                sounds.addAll(IntimidationClient.sounds(zero));
            }
        });
        server("intimidation: the diver up out of the water", level -> {
            ServerPlayer player = serverPlayer(level);
            player.teleportTo(level, AT.x, SURFACE + 1.0, AT.z, player.getYRot(), 20.0F);
        });
        untilServer("intimidation: broken off as he surfaces", level -> {
            GodzillaMinusZeroEntity zero = onServer(level);
            return zero != null && (zero.intimidationCancelled() >= 0 || !zero.intimidationOn() && zero.intimidationCooldown() > 0);
        }, 40);
        until("intimidation: its sound and glow gone", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            return zero != null && IntimidationClient.glow(zero) == null;
        }, 80);
        check("intimidation: no sound of it left playing", () -> {
            Minecraft mc = Minecraft.getInstance();
            int playing = 0;
            for (SoundInstance s : sounds) {
                if (mc.getSoundManager().isActive(s)) {
                    playing++;
                }
            }
            return !sounds.isEmpty() && playing == 0 ? null : sounds.size() + " sounds, " + playing + " still playing";
        });
        checkServer("intimidation: over, and he waits before another", level -> {
            GodzillaMinusZeroEntity zero = onServer(level);
            return zero != null && !zero.intimidationOn() && zero.intimidationCooldown() > 0 ? null : "still on, or no wait";
        });
        commands("kill @e[type=godzillaminusone:godzilla_minus_zero]", "time set 6000");
        waitTicks(10);
    }

    /**
     * {@code seconds} into it: the diver turned on him, his glow checked (plates at least {@code least}; or, -1, dark;
     * his eyes near full with his plates too if {@code eyes}), and a shot.
     */
    private static void moment(String name, double seconds, float least, boolean eyes) {
        until("intimidation: " + seconds + " s into it", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            return zero != null && IntimidationClient.secondsInto(zero) >= seconds;
        }, 20 * 20);
        once("intimidation: the diver looks at him (" + name + ")", () -> {
            Minecraft mc = Minecraft.getInstance();
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            if (mc.player != null && zero != null) {
                float[] a = look(mc.player.getEyePosition(), IntimidationClient.back(zero));
                mc.player.setYRot(a[0]);
                mc.player.setXRot(a[1]);
            }
        });
        check("intimidation: his glow " + seconds + " s in", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            if (zero == null) {
                return "gone";
            }
            float[] g = IntimidationClient.glow(zero);
            if (g == null) {
                return "no glow";
            }
            log(String.format("intimidation: %.2f s in: plates %.3f, eyes %.3f, the water %.3f, %.1f blocks off", IntimidationClient.secondsInto(zero),
                    g[0], g[1], g[2], Minecraft.getInstance().player.distanceTo(zero)));
            if (least < 0.0F) {
                return g[0] < 0.02F && g[1] < 0.02F ? null : "should be dark: " + g[0] + ", " + g[1];
            }
            return g[0] >= least && (!eyes || g[1] >= least) ? null : "plates " + g[0] + ", eyes " + g[1] + ", wanted " + least;
        });
        shot("minus_zero_intimidation_" + name);
    }

    @Nullable
    private static GodzillaMinusZeroEntity onServer(ServerLevel level) {
        List<GodzillaMinusZeroEntity> all = level.getEntitiesOfClass(GodzillaMinusZeroEntity.class, new AABB(AT, AT).inflate(120.0));
        return all.isEmpty() ? null : all.get(0);
    }
}
