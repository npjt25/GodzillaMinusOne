package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.SeaBreathEffects;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.SeaBreath;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.add;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/** Godzilla Minus One's breath at the surface of the sea (entity.SeaBreath) as a player sees it, tick by tick: to lay beside the owner's film. */
final class SeaBreathScenes {
    private static final double SURFACE = -1.0 + 8.0 / 9.0;
    private static final int PACE = 5;

    private SeaBreathScenes() {
    }

    private static GodzillaEntity him() {
        return find(GodzillaEntity.class);
    }

    /** A picture as it gets to {@code at}, from {@code eye} at {@code target}: {to his right, up from the water, ahead of him}. */
    private static void seen(String name, int at, Vec3 eye, Vec3 target) {
        until("seabreath: " + name + " (" + at + ")", () -> {
            GodzillaEntity him = him();
            if (him == null) {
                return false;
            }
            double up = GodzillaEntity.SWIM_SINK;
            view(him.locator(eye.x, eye.y + up, eye.z), him.locator(target.x, target.y + up, target.z));
            return him.isSeaBreathing() && him.seaTick(1.0F) >= at;
        }, 2400);
        shot("seabreath_" + String.format(Locale.ROOT, "%03d", at) + "_" + name);
    }

    static void script() {
        commands("gamerule doMobSpawning false", "gamerule mobGriefing false", "time set 5000", "weather clear", "gamemode spectator @a");
        once("seabreath: seeing 16 chunks", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.renderDistance().set(16);
            mc.options.simulationDistance().set(12);
            mc.options.fov().set(70);
        });
        server("seabreath: him, and what he's after", level -> {
            serverPlayer(level).teleportTo(level, 30.0, SURFACE + 30.0, 30.0, 0.0F, 20.0F);
            GodzillaEntity him = ModEntities.GODZILLA.get().create(level);
            him.moveTo(0.5, SURFACE - GodzillaEntity.SWIM_SINK, -40.0, 0.0F, 0.0F);
            level.addFreshEntity(him);
            him.skipIntro();
            him.setPersistenceRequired();
            him.setBreathCooldown(0);
            him.setFirstBreathDelay(0);
            IronGolem golem = EntityType.IRON_GOLEM.create(level);
            golem.setNoAi(true);
            golem.setNoGravity(true);
            golem.moveTo(0.5, SURFACE, 125.0, 180.0F, 0.0F);
            level.addFreshEntity(golem);
            him.setTarget(golem);
        });
        until("seabreath: he's there", () -> him() != null && him().isSwimmingAtSurface(), 400);
        slow(PACE);
        int[] since = {0};
        once("seabreath: from now", () -> since[0] = now());
        until("seabreath: he begins by himself", () -> him() != null && him().isSeaBreathing(), 300);
        // (three-quarters on from before him, as the film has him; from close; from his side)
        Vec3 front = new Vec3(-26.0, 9.0, 62.0);
        seen("swimming", 30, front, new Vec3(0.0, 2.0, 10.0));
        seen("first_plates", 70, new Vec3(-34.0, 16.0, -30.0), new Vec3(0.0, 0.0, -40.0));
        seen("up_his_tail", 130, new Vec3(-46.0, 22.0, 4.0), new Vec3(0.0, 0.0, -18.0));
        seen("his_back", 180, new Vec3(-40.0, 16.0, 30.0), new Vec3(0.0, 3.0, -6.0));
        seen("all_of_them_out", 215, front, new Vec3(0.0, 5.0, 0.0));
        seen("all_of_them_from_above", 226, new Vec3(-50.0, 60.0, 20.0), new Vec3(0.0, 0.0, -14.0));
        check("seabreath: each of his plates went out once", () -> SeaBreathEffects.plates() == 22 ? null : SeaBreathEffects.plates() + " did");
        seen("torso_first", 252, front, new Vec3(0.0, 10.0, 6.0));
        seen("up", 268, front, new Vec3(0.0, 14.0, 8.0));
        seen("curled_over", 292, new Vec3(-44.0, 14.0, 40.0), new Vec3(0.0, 14.0, 8.0));
        seen("thrown_back", 317, new Vec3(-44.0, 14.0, 40.0), new Vec3(0.0, 18.0, 8.0));
        seen("snapped_forward", 321, new Vec3(-44.0, 14.0, 40.0), new Vec3(0.0, 14.0, 12.0));
        check("seabreath: no beam before its tick", () -> him() != null && him().seaTick(1.0F) < SeaBreath.FIRE && him().isBeamOn() ? "it's out at " + him().seaTick(1.0F) : null);
        seen("firing", 330, new Vec3(-44.0, 14.0, 52.0), new Vec3(0.0, 11.0, 20.0));
        seen("his_mouth", 340, new Vec3(-16.0, 9.0, 42.0), new Vec3(0.0, 8.0, 28.0));
        seen("across_the_sea", 352, new Vec3(-58.0, 26.0, -30.0), new Vec3(0.0, 6.0, 50.0));
        seen("the_flash", 376, new Vec3(-44.0, 22.0, -30.0), new Vec3(0.0, 10.0, 60.0));
        seen("smoke_off_his_mouth", 394, front, new Vec3(0.0, 10.0, 10.0));
        seen("going_under", 424, front, new Vec3(0.0, 5.0, 10.0));
        check("seabreath: what's heard of it", () -> {
            int punches = heard(since[0], "godzilla.charge").size();
            int blasts = heard(since[0], "godzilla.full_charge").size();
            return punches == 13 && blasts == 1 && heard(since[0], "godzilla.inhale").size() == 1 ? null
                    : punches + " plates, " + blasts + " beams, " + heard(since[0], "godzilla.inhale").size() + " breaths in";
        });
        until("seabreath: over, and he's swimming", () -> him() != null && !him().isSeaBreathing() && him().isSwimmingAtSurface(), 300);
        slow(1);
        waitTicks(40);
        once("seabreath: where he is", () -> view(him().locator(-26.0, 13.0, 62.0), him().locator(0.0, 5.0, 10.0)));
        waitTicks(2);
        shot("seabreath_500_swimming_on");
        once("seabreath: done", () -> view(null, null));
        add("seabreath: end", () -> true);
    }
}
