package com.npjt25.godzillaminusone.gametest;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ModelPoses;
import com.npjt25.godzillaminusone.entity.SeaBreath;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

import static com.npjt25.godzillaminusone.gametest.TakaoGameTests.need;

/** Godzilla Minus One's atomic breath at the surface of the sea (entity.SeaBreath). */
@GameTestHolder(GodzillaMinusOne.MODID)
@PrefixGameTestTemplate(false)
public class SeaBreathGameTests {
    private static final String FLOOR = "test_floor";

    /** His plates go out one after another from the tip of his tail to his neck; his mouth's where it should be as he fires; no jolts but the one that's meant. */
    @GameTest(template = FLOOR, batch = "gmo_sea_breath_paper")
    public static void hisBreathAtSeaOnPaper(GameTestHelper helper) {
        SeaBreath it = SeaBreath.get();
        Map<String, Integer> lit = it.lit();
        need(helper, lit.size() == 22, lit.size() + " plates");
        need(helper, lit.get("T22") == SeaBreath.LIGHTS, "the tip of his tail's at " + lit.get("T22"));
        // (along his tail, then the middle of each row up his back)
        String[] order = {"T22", "T21", "T20", "T19", "T18", "T17", "T16", "T15", "T12", "T7", "T4", "T", "T10"};
        for (int i = 1; i < order.length; i++) {
            need(helper, lit.get(order[i - 1]) < lit.get(order[i]), order[i] + " doesn't come after " + order[i - 1]);
        }
        need(helper, lit.values().stream().allMatch(at -> at <= 200), "a plate after his charge is full: " + lit);
        Vec3 before = null;
        for (int n = 0; n <= SeaBreath.END; n++) {
            ModelPoses.Pose pose = it.pose(n, 0.0F, 0.0F);
            Vec3 mouth = SeaBreath.mouth(pose).subtract(0.0, GodzillaEntity.SWIM_SINK, 0.0);
            if (before != null) {
                need(helper, mouth.distanceTo(before) < (n > SeaBreath.THROWN_BACK && n <= SeaBreath.FIRE + 2 ? 14.0 : n > SeaBreath.INHALES && n <= SeaBreath.THROWN_BACK ? 3.0 : 1.6), "his mouth goes " + mouth.distanceTo(before) + " in tick " + n);
            }
            before = mouth;
            if (n == 20 || n == 120 || n == 200) {
                need(helper, mouth.y < 2.0, "his head's " + mouth.y + " out of the water at " + n);
            }
            if (n >= SeaBreath.FIRE && n < SeaBreath.STOP) {
                need(helper, mouth.y > 2.0 && mouth.y < 14.0 && mouth.z > 20.0, "his mouth's at " + mouth + " at " + n);
            }
        }
        helper.succeed();
    }

    /** Swimming in the deep, ready to breathe and his target far off: he does it, by the script's ticks, once; and swims on. */
    @GameTest(template = FLOOR, batch = "gmo_sea_breath", timeoutTicks = 1400)
    public static void hisBreathOutOfTheSea(GameTestHelper helper) {
        TakaoGameTests.Sea sea = new TakaoGameTests.Sea(helper, -28, -70, 28, 190).deeper(-26, -66, 26, 130, 14);
        MobGriefing.off(helper);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -GodzillaEntity.SWIM_SINK, -30.0, true);
        g.setBreathCooldown(0);
        g.setFirstBreathDelay(0);
        IronGolem[] golem = {null};
        int[] t = {0};
        int[] began = {-1};
        double[] y = {Double.NaN};
        boolean[] struck = {false};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 20) {
                golem[0] = EntityType.IRON_GOLEM.create(sea.level);
                golem[0].setNoAi(true);
                golem[0].setNoGravity(true);
                Vec3 at = sea.at(0.0, 0.5, 165.0);
                golem[0].moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
                sea.level.addFreshEntity(golem[0]);
            }
            if (now < 20) {
                return;
            }
            if (began[0] < 0) {
                g.setTarget(golem[0]);
                if (g.isSeaBreathing()) {
                    began[0] = now;
                    y[0] = g.getY();
                }
                need(helper, !g.isCharging() || g.isSeaBreathing(), "he charges as on land");
                need(helper, now < 400, "he hasn't begun: " + g.whatHesAt());
                return;
            }
            int n = g.getChargeTicks();
            boolean hit = !golem[0].isAlive() || golem[0].getHealth() < golem[0].getMaxHealth();
            need(helper, n >= SeaBreath.FIRE || !hit || n < 0, "struck before he fires, at " + n);
            need(helper, Math.abs(g.getY() - y[0]) < 0.3, "he goes " + (g.getY() - y[0]) + " up in a tick, at " + n);
            y[0] = g.getY();
            if (n >= SeaBreath.FIRE && n < SeaBreath.STOP) {
                struck[0] |= hit;
                Vec3[] line = g.seaBeam(1.0F);
                double up = line[1].subtract(line[0]).normalize().y;
                need(helper, g.isBeamFiring() && Math.abs(up) < 0.2, "his beam goes " + up + " up at " + n);
            }
            if (n == SeaBreath.BLAST - 1) {
                need(helper, struck[0], "his beam went by it; he's at " + g.position().subtract(sea.at(0.0, 0.0, 0.0)));
                need(helper, g.getBreathCooldown() <= 0, "the blast's gone off already");
            } else if (n == SeaBreath.BLAST) {
                need(helper, g.getBreathCooldown() > 0, "no blast");
            }
            if (n < 0) {
                int took = now - began[0];
                need(helper, Math.abs(took - SeaBreath.END) <= 2, "it took " + took + " ticks");
                need(helper, !g.isSeaBreathing() && g.isSwimmingAtSurface(), "he doesn't swim on: " + g.whatHesAt());
                helper.succeed();
            }
        });
    }

    /** Cut short while he's up out of the water: nothing of it's left, and he swims on. */
    @GameTest(template = FLOOR, batch = "gmo_sea_breath_cut", timeoutTicks = 600)
    public static void hisBreathAtSeaCutShort(GameTestHelper helper) {
        TakaoGameTests.Sea sea = new TakaoGameTests.Sea(helper, -28, -40, 28, 60).deeper(-26, -38, 26, 58, 14);
        MobGriefing.off(helper);
        GodzillaEntity g = sea.godzilla(ModEntities.GODZILLA.get(), 0.0, -GodzillaEntity.SWIM_SINK, 0.0, true);
        g.setBreathCooldown(100000);
        int[] t = {0};
        helper.onEachTick(() -> {
            if (t[0] == 0 && !sea.ready()) {
                return;
            }
            int now = t[0]++;
            if (now == 30) {
                need(helper, g.isSwimmingAtSurface(), "he isn't swimming: " + g.whatHesAt());
                g.startSeaBreath(300);
            } else if (now == 34) {
                need(helper, g.isSeaBreathing() && g.getBbHeight() > 20.0F, "up out of the water he's " + g.getBbHeight() + " tall");
                g.cancelBreath();
                need(helper, !g.isSeaBreathing() && !g.isCharging(), "it's not over");
            } else if (now == 60) {
                need(helper, g.isSwimmingAtSurface() && !g.isCharging() && g.getBbHeight() < 12.0F, "he isn't swimming on: " + g.whatHesAt() + ", " + g.getBbHeight() + " tall");
                helper.succeed();
            }
        });
    }
}
