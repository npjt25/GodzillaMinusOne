package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.TailWhip;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.camera;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Godzilla's tail whip in the game (CI's client job): the Godzilla -0.0 add-on's tail swipe, a whole turn round, Minus
 * One's to his right and Minus Zero's to his left, through three houses round him (behind him, ahead of him, ahead on
 * his other side), in close where the thick of his tail comes round low through them; each shot through its phases, and
 * checked: the houses broken, the client turning him as the server does, its sound heard.
 */
final class TailWhipScenes {
    private static final Vec3 ONE_AT = new Vec3(2400.5, -60.0, 1000.5);
    private static final Vec3 ZERO_AT = new Vec3(2700.5, -60.0, 1000.5);
    /** Houses: degrees round from where he faces (clockwise: + to his right), and how far out (as many times his size). */
    private static final float[] HOUSE_BEARINGS = {-120.0F, -15.0F, 45.0F};
    private static final double[] HOUSE_OUT = {16.0, 16.0, 14.0};

    private TailWhipScenes() {
    }

    static void script() {
        commands("gamerule mobGriefing true", "time set 6000", "weather clear");
        whip("minus one", ModEntities.GODZILLA.get(), ONE_AT, false, 1.0);
        whip("minus zero", ModEntities.GODZILLA_MINUS_ZERO.get(), ZERO_AT, true, GodzillaMinusZeroEntity.SCALE);
    }

    /** A house's middle: {@code bearing} degrees round from south (where he faces), {@code out} blocks off. */
    private static BlockPos house(Vec3 at, float bearing, double out) {
        return BlockPos.containing(at.add(Vec3.directionFromRotation(0.0F, bearing).scale(out)));
    }

    /** Planks (and glass) left in the house round {@code middle} ({@code high} blocks to its roof). */
    private static int standing(ServerLevel level, BlockPos middle, int high) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-4, 0, -4), middle.offset(4, high + 1, 4))) {
            if (level.getBlockState(p).is(Blocks.OAK_PLANKS) || level.getBlockState(p).is(Blocks.GLASS)) {
                n++;
            }
        }
        return n;
    }

    /** A turn of a bone's, this frame: {last, least, most, moved in all}. */
    private static void sample(java.util.Map<String, float[]> moved, String key, float degrees) {
        float[] v = moved.computeIfAbsent(key, k -> new float[] {degrees, degrees, degrees, 0.0F});
        v[3] += Math.abs(degrees - v[0]);
        v[0] = degrees;
        v[1] = Math.min(v[1], degrees);
        v[2] = Math.max(v[2], degrees);
    }

    @Nullable
    private static GodzillaEntity onServer(ServerLevel level, Vec3 at) {
        List<GodzillaEntity> all = level.getEntitiesOfClass(GodzillaEntity.class, new AABB(at, at).inflate(60.0));
        return all.isEmpty() ? null : all.get(0);
    }

    @Nullable
    private static GodzillaEntity onClient(Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return null;
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof GodzillaEntity g && g.isAlive() && e.position().distanceTo(at) < 60.0) {
                return g;
            }
        }
        return null;
    }

    private static void whip(String name, EntityType<? extends GodzillaEntity> type, Vec3 at, boolean left, double scale) {
        double side = left ? -1.0 : 1.0;
        int[] before = new int[HOUSE_BEARINGS.length];
        int[] startedAt = {0};
        // (houses to his size: 11 blocks to the roof by Minus One, 16 by Minus Zero, his tail riding higher as he's bigger)
        int high = (int) Math.round(10.0 * scale);
        // houses (oak planks, a band of glass) round him, where his tail comes round (mirrored for his left swipe)
        server(name + ": houses round him", level -> {
            for (int i = 0; i < HOUSE_BEARINGS.length; i++) {
                BlockPos m = house(at, (float) (HOUSE_BEARINGS[i] * side), HOUSE_OUT[i] * scale);
                for (BlockPos p : BlockPos.betweenClosed(m.offset(-3, 0, -3), m.offset(3, high, 3))) {
                    boolean wall = Math.abs(p.getX() - m.getX()) == 3 || Math.abs(p.getZ() - m.getZ()) == 3 || p.getY() == m.getY() + high;
                    boolean window = p.getY() == m.getY() + 3 && Math.abs(p.getX() - m.getX()) != 3 | Math.abs(p.getZ() - m.getZ()) != 3;
                    level.setBlock(p, wall ? (window ? Blocks.GLASS : Blocks.OAK_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
            }
            GodzillaEntity g = type.create(level);
            if (g != null) {
                g.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
                g.setYBodyRot(0.0F);
                g.setYHeadRot(0.0F);
                g.skipIntro();
                g.setBreathCooldown(20 * 600);
                g.setNoAi(true);
                level.addFreshEntity(g);
            }
        });
        // (looking across his whip's side from in front of him, high enough to see over the houses: him, his tail, them)
        Vec3 eye = at.add(-side * 52.0 * scale, 36.0 * scale, 42.0 * scale);
        Vec3 target = at.add(-side * 16.0 * scale, 10.0 * scale, -10.0 * scale);
        camera(name + " tail whip", eye, target, 75);
        until(name + ": him on the client", () -> onClient(at) != null, 200);
        waitTicks(20);
        shot(name.replace(' ', '_') + "_tail_whip_before");
        checkServer(name + ": the houses standing", level -> {
            for (int i = 0; i < HOUSE_BEARINGS.length; i++) {
                before[i] = standing(level, house(at, (float) (HOUSE_BEARINGS[i] * side), HOUSE_OUT[i] * scale), high);
            }
            return before[0] > 100 && before[1] > 100 && before[2] > 100 ? null : "houses " + java.util.Arrays.toString(before);
        });
        once(name + ": mark the whip", () -> startedAt[0] = now());
        server(name + ": his tail whip, round to his " + (left ? "left" : "right"), level -> {
            GodzillaEntity g = onServer(level, at);
            if (g != null) {
                g.startTailWhip(left);
            }
        });
        double length = left ? com.npjt25.godzillaminusone.entity.TailWhip.ticks(true)
                : com.npjt25.godzillaminusone.entity.TailWhip.ticks(false);
        TailWhip.Path path = TailWhip.path(scale > 1.0, left);
        // a shot in each phase: getting ready, wound up, letting go, the sweep, the follow-through, settled
        String file = name.replace(' ', '_') + "_tail_whip_";
        // (the path's seconds are its animation's: it's played TAIL_WHIP_SPEED times as fast)
        double tick = length / path.seconds;
        int[] moments = {
                (int) (TailWhip.LEAD_IN + tick * path.phaseEnd(0) * 0.7),
                (int) (TailWhip.LEAD_IN + tick * path.phaseEnd(1)),
                (int) (TailWhip.LEAD_IN + tick * (path.phaseEnd(1) + path.phaseEnd(2)) / 2.0),
                (int) (TailWhip.LEAD_IN + tick * (path.phaseEnd(2) + 0.4 * (path.phaseEnd(3) - path.phaseEnd(2)))),
                (int) (TailWhip.LEAD_IN + tick * path.phaseEnd(3)),
                (int) (TailWhip.LEAD_IN + tick * (path.phaseEnd(3) + 0.5 * (path.phaseEnd(4) - path.phaseEnd(3))))};
        String[] names = {"1_preparation", "2_windup", "3_acceleration", "4_sweep", "5_sweep_end", "6_follow_through"};
        int done = 0;
        for (int i = 0; i < moments.length; i++) {
            waitTicks(Math.max(1, moments[i] - done));
            done = moments[i];
            shot(file + names[i]);
            if (i == 3) {
                check(name + ": the client turning him through his whip", () -> {
                    GodzillaEntity g = onClient(at);
                    if (g == null || !g.isTailWhipping()) {
                        return "not whipping on the client";
                    }
                    float yaw = g.tailWhipYaw(0.0F);
                    log(String.format("%s: mid-sweep on the client: whip %d, turned %.1f degrees", name, g.getTailWhip(), yaw));
                    return g.getTailWhip() == (left ? 1 : 2) && Math.abs(yaw) > 20.0F ? null : "whip " + g.getTailWhip() + ", turned " + yaw;
                });
            }
        }
        // (through its end, every frame drawn: he settles, never back and forth from one frame to the next)
        java.util.Map<String, float[]> moved = new java.util.HashMap<>();
        int[] frames = {0};
        int endsIn = (int) length + TailWhip.LEAD_IN - done;
        waitTicks(Math.max(1, endsIn - 12));
        once(name + ": watching him settle", () -> ShotsHarness.eachFrame = () -> {
            GodzillaEntity g = onClient(at);
            if (g != null && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(g)
                    instanceof software.bernie.geckolib.renderer.GeoEntityRenderer<?> r) {
                frames[0]++;
                for (var bone : r.getGeoModel().getAnimationProcessor().getRegisteredBones()) {
                    sample(moved, bone.getName() + " x", bone.getRotX() * Mth.RAD_TO_DEG);
                    sample(moved, bone.getName() + " y", bone.getRotY() * Mth.RAD_TO_DEG);
                    sample(moved, bone.getName() + " z", bone.getRotZ() * Mth.RAD_TO_DEG);
                }
            }
        });
        waitTicks(Math.min(12, Math.max(0, endsIn - 1)) + 10);
        check(name + ": he settles out of his whip without a flicker", () -> {
            ShotsHarness.eachFrame = null;
            String worst = "";
            float most = 0.0F;
            for (var e : moved.entrySet()) {
                float[] v = e.getValue();
                float range = v[2] - v[1];
                if (range > 4.0F && v[3] / range > most) {
                    most = v[3] / range;
                    worst = e.getKey() + ": " + v[3] + " degrees back and forth within " + range;
                }
            }
            log(name + ": settling, " + frames[0] + " frames, the most back and forth " + most + " (" + worst + ")");
            return frames[0] < 4 ? "only " + frames[0] + " frames drawn" : most <= 4.0F ? null : worst;
        });
        shot(file + "7_settled");
        checkServer(name + ": the houses round him broken as his tail came round", level -> {
            int[] after = new int[HOUSE_BEARINGS.length];
            for (int i = 0; i < HOUSE_BEARINGS.length; i++) {
                after[i] = standing(level, house(at, (float) (HOUSE_BEARINGS[i] * side), HOUSE_OUT[i] * scale), high);
            }
            log(name + ": houses before " + java.util.Arrays.toString(before) + ", after " + java.util.Arrays.toString(after));
            return after[0] < before[0] * 0.8 && after[1] < before[1] * 0.8 && after[2] < before[2] * 0.8 ? null
                    : "before " + java.util.Arrays.toString(before) + ", after " + java.util.Arrays.toString(after);
        });
        check(name + ": turned as the whip left him, on the client", () -> {
            GodzillaEntity g = onClient(at);
            if (g == null) {
                return "gone";
            }
            float end = path.turn(path.ticks);
            float yaw = Mth.wrapDegrees(g.yBodyRot - end);
            return !g.isTailWhipping() && Math.abs(yaw) < 3.0F ? null : "whipping " + g.isTailWhipping() + ", yaw " + g.yBodyRot + " not " + end;
        });
        check(name + ": its sound heard", () -> {
            int n = heard(startedAt[0], "godzilla.tail_whip").size();
            return n >= 1 ? null : "not heard";
        });
        commands("kill @e[type=godzillaminusone:" + (left ? "godzilla_minus_zero" : "godzilla") + "]", "kill @e[type=minecraft:falling_block]");
        waitTicks(10);
    }
}
