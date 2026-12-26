package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.client.TakaoEncounterEffects;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.entity.TakaoEncounterController;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPlan;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShellEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.add;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.heard;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.now;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Godzilla Minus One's battle with the Takao, in the game from first to last (CI's battle job), on a sea as far as anyone
 * goes: a picture of each part of it, from the boat or from beside whichever of them it's about, and whether what's to be
 * heard and seen then is. (What it does by the figures is in gametest.TakaoEncounterGameTests.)
 */
final class TakaoBattleScenes {
    private static final double SURFACE = -1.0 + 8.0 / 9.0;
    /** How many times slower than real it goes here (there's no graphics card to draw it with). */
    private static final int PACE = 5;
    private static TakaoBattle battle;

    private TakaoBattleScenes() {
    }

    private static GodzillaEntity him() {
        return find(GodzillaEntity.class);
    }

    private static GodzillaEntity him(ServerLevel level) {
        for (Entity e : level.getAllEntities()) {
            if (e instanceof GodzillaEntity him && !him.isRemoved()) {
                return him;
            }
        }
        throw new IllegalStateException("he's not there");
    }

    private static double n() {
        GodzillaEntity him = him();
        if (him != null && him.battle() != null) {
            battle = him.battle();
        }
        return battle == null ? -1.0 : battle.n(Minecraft.getInstance().level);
    }

    /** From him: {to his right, up from the water, ahead}. */
    private static Vec3 byHim(double n, Vec3 off) {
        TakaoEncounterPlan plan = battle.plan();
        TakaoEncounterPlan.Him him = plan.him(n);
        return new Vec3(him.origin().x, plan.sea, him.origin().z).add(him.off(off.x, off.y, off.z));
    }

    /** From her: {out to the side he's on, up from the water, forward}. */
    private static Vec3 byHer(double n, Vec3 off) {
        TakaoEncounterPlan plan = battle.plan();
        return new TakaoPose(plan.shipBase(n), plan.heading(n), 0.0, 0.0).at(new Vec3(off.x * plan.side, off.y, off.z));
    }

    /** Whoever's looking put midway between him and her as they'll be at {@code n} (what's too far from them isn't sent to them, the sea neither). */
    private static void goTo(double n) {
        server("battle: along to where they'll be at " + Math.round(n), level -> {
            Vec3 at = battle.plan().shipBase(n).add(battle.plan().origin(n)).scale(0.5);
            serverPlayer(level).teleportTo(level, at.x, SURFACE + 50.0, at.z, 0.0F, 20.0F);
        });
    }

    /** A picture as it gets to {@code at}, the camera by him or by her. */
    private static void seen(String name, double at, boolean her, Vec3 eye, Vec3 target) {
        seen(name, at, her, her, eye, target);
    }

    private static void seen(String name, double at, boolean her, boolean ofHer, Vec3 eye, Vec3 target) {
        until("battle: " + name + " (" + Math.round(at) + ")", () -> {
            double n = n();
            if (n < 0.0) {
                return false;
            }
            view(her ? byHer(n, eye) : byHim(n, eye), ofHer ? byHer(n, target) : byHim(n, target));
            return n >= at;
        }, 1200);
        shot("battle_" + String.format(Locale.ROOT, "%04d", Math.round(at)) + "_" + name);
    }

    private static void him(String name, double at, Vec3 eye, Vec3 target) {
        seen(name, at, false, eye, target);
    }

    private static void her(String name, double at, Vec3 eye, Vec3 target) {
        seen(name, at, true, eye, target);
    }

    /** Both of them, from {@code eye} by him as he faces the boat ({to his right, up, ahead}), looking {@code part} of the way from him to her. */
    private static void abreast(String name, double at, Vec3 eye, double part) {
        until("battle: " + name + " (" + Math.round(at) + ")", () -> {
            double n = n();
            if (n < 0.0) {
                return false;
            }
            TakaoEncounterPlan plan = battle.plan();
            Vec3 him = plan.origin(n);
            // (he began facing the boat, which lay due south of him)
            Vec3 from = new Vec3(him.x + eye.x, plan.sea + eye.y, him.z + eye.z);
            Vec3 a = new Vec3(him.x, plan.sea + 16.0, him.z).subtract(from).normalize();
            Vec3 b = plan.shipBase(n).add(0.0, 14.0, 0.0).subtract(from).normalize();
            view(from, from.add(a.lerp(b, part).normalize().scale(60.0)));
            return n >= at;
        }, 1200);
        shot("battle_" + String.format(Locale.ROOT, "%04d", Math.round(at)) + "_" + name);
    }

    static void script() {
        Minecraft mc = Minecraft.getInstance();
        commands("gamerule doMobSpawning false", "time set 5000", "weather clear", "gamemode spectator @a");
        once("battle: seeing 16 chunks", () -> {
            mc.options.renderDistance().set(16);
            mc.options.simulationDistance().set(12);
            mc.options.fov().set(70);
        });
        server("battle: the two of them, and the boat", level -> {
            serverPlayer(level).teleportTo(level, 12.0, SURFACE + 30.0, 20.0, 0.0F, 20.0F);
            GodzillaEntity him = ModEntities.GODZILLA.get().create(level);
            him.moveTo(0.5, SURFACE - GodzillaEntity.SWIM_SINK, -40.0, 0.0F, 0.0F);
            level.addFreshEntity(him);
            him.skipIntro();
            him.setPersistenceRequired();
            ShinseiMaruEntity boat = ModEntities.SHINSEI_MARU.get().create(level);
            boat.moveTo(0.5, SURFACE, 26.0, 0.0F, 0.0F);
            level.addFreshEntity(boat);
            boat.placeParts();
        });
        until("battle: they're there", () -> him() != null && find(ShinseiMaruEntity.class) != null, 400);
        waitTicks(100);
        slow(PACE);
        int[] since = {0};
        float[] whole = {0.0F};
        server("battle: begun", level -> {
            GodzillaEntity him = him(level);
            whole[0] = him.getHealth();
            TakaoEncounterController it = TakaoEncounterController.start(level, him, TakaoEncounterController.surface(level, him.position()), 0.0F, 24.0, -1, 0);
            log("battle: " + it.status());
            log("battle: the server sees " + level.getServer().getPlayerList().getViewDistance() + " chunks, the client " + mc.options.getEffectiveRenderDistance());
        });
        once("battle: from now", () -> since[0] = now());
        until("battle: it's begun here too", () -> n() >= 0.0, 40);

        him("emerging", 50.0, new Vec3(16.0, 7.0, 62.0), new Vec3(0.0, 12.0, 0.0));
        check("battle: the sea's coming off him", () -> TakaoEncounterEffects.thrown() > 10 ? null : TakaoEncounterEffects.thrown() + " particles");
        him("he_stands", 112.0, new Vec3(14.0, 7.0, 62.0), new Vec3(0.0, 26.0, 0.0));
        him("first_roar", 206.0, new Vec3(-26.0, 14.0, 52.0), new Vec3(0.0, 34.0, 0.0));
        check("battle: he's roaring", () -> TakaoEncounterEffects.roaring() && heard(since[0], "godzilla.roar_before_takao").size() == 1 ? null
                : "roaring " + TakaoEncounterEffects.roaring() + ", " + heard(since[0], "godzilla.roar_before_takao").size() + " roars heard");
        him("shell_on_his_neck", 218.0, new Vec3(-26.0, 14.0, 52.0), new Vec3(0.0, 34.0, 0.0));
        check("battle: the shell's cut his roar off", () -> TakaoEncounterEffects.roaring() ? "he's roaring yet, at " + n() : null);
        him("smoke_round_his_neck", 234.0, new Vec3(-26.0, 14.0, 52.0), new Vec3(0.0, 34.0, 0.0));
        // as whoever he's after sees them, and from high up: she's off to his side, not behind him
        abreast("from_the_boat_she_comes_from_his_side", 262.0, new Vec3(0.0, 7.0, 74.0), 0.5);
        seen("the_two_of_them_from_above", 276.0, false, new Vec3(0.0, 150.0, 60.0), new Vec3(-60.0, 0.0, 10.0));
        goTo(420.0);
        until("battle: her guns go off", () -> {
            view(byHer(n(), new Vec3(48.0, 22.0, 74.0)), byHer(n(), new Vec3(0.0, 10.0, 6.0)));
            TakaoShellEntity shell = find(TakaoShellEntity.class);
            return n() >= 334.0 || n() > 290.0 && shell != null && shell.tickCount <= 2;
        }, 1200);
        shot("battle_0320_her_guns");
        him("on_his_chest", 366.0, new Vec3(-30.0, 16.0, 56.0), new Vec3(0.0, 28.0, 0.0));
        him("columns_of_water", 410.0, new Vec3(-52.0, 20.0, 74.0), new Vec3(0.0, 24.0, 0.0));
        him("going_under", 444.0, new Vec3(-40.0, 18.0, 58.0), new Vec3(0.0, 10.0, 0.0));
        goTo(790.0);
        him("where_he_was", 500.0, new Vec3(-40.0, 22.0, 58.0), new Vec3(0.0, 0.0, 0.0));
        him("his_fins", 612.0, new Vec3(-34.0, 12.0, 34.0), new Vec3(0.0, 1.0, -6.0));
        him("under_water", 690.0, new Vec3(-34.0, -10.0, 34.0), new Vec3(0.0, -10.0, 0.0));
        her("breaching", 764.0, new Vec3(-10.0, 34.0, 92.0), new Vec3(18.0, 14.0, 10.0));
        her("the_sea_over_her", 776.0, new Vec3(-10.0, 34.0, 92.0), new Vec3(14.0, 20.0, 10.0));
        her("taking_hold", 786.0, new Vec3(-58.0, 26.0, 64.0), new Vec3(8.0, 22.0, 10.0));
        her("roaring_as_he_hauls_himself_up", 797.0, new Vec3(46.0, 24.0, 70.0), new Vec3(10.0, 26.0, 12.0));
        check("battle: his second roar's another one, and it's begun with his hands hardly on her", () -> TakaoEncounterEffects.roaring() && heard(since[0], "godzilla.roar2").size() == 1 ? null
                : "roaring " + TakaoEncounterEffects.roaring() + ", " + heard(since[0], "godzilla.roar2").size() + " heard");
        her("boarding_roar", 816.0, new Vec3(-34.0, 24.0, 58.0), new Vec3(10.0, 32.0, 12.0));
        her("boarding_roar_from_her_deck", 834.0, new Vec3(-4.0, 17.0, 62.0), new Vec3(5.0, 32.0, 12.0));
        her("boarding_roar_from_the_boat", 850.0, new Vec3(62.0, 9.0, 88.0), new Vec3(6.0, 26.0, 10.0));
        her("his_hands_on_her", 872.0, new Vec3(-12.0, 34.0, 48.0), new Vec3(8.0, 16.0, 12.0));
        her("fist_drawn_back", 916.0, new Vec3(-40.0, 30.0, 56.0), new Vec3(8.0, 26.0, 14.0));
        her("fist_through_her", 936.0, new Vec3(-40.0, 30.0, 56.0), new Vec3(6.0, 20.0, 14.0));
        her("fist_in_her", 948.0, new Vec3(-14.0, 40.0, 46.0), new Vec3(4.0, 14.0, 12.0));
        her("her_bridge_gone", 978.0, new Vec3(-40.0, 26.0, 60.0), new Vec3(4.0, 18.0, 10.0));
        her("guns_on_his_face", 1068.0, new Vec3(-30.0, 28.0, 66.0), new Vec3(6.0, 20.0, 24.0));
        her("point_blank", 1083.0, new Vec3(-44.0, 30.0, 76.0), new Vec3(8.0, 22.0, 20.0));
        her("thrown_off", 1112.0, new Vec3(-44.0, 30.0, 76.0), new Vec3(12.0, 20.0, 16.0));
        her("falling_back", 1162.0, new Vec3(-30.0, 34.0, 90.0), new Vec3(26.0, 14.0, 10.0));
        her("the_wave_over_her", 1200.0, new Vec3(-30.0, 38.0, 90.0), new Vec3(16.0, 8.0, 6.0));
        goTo(1350.0);
        int[] down = {0};
        until("battle: under", () -> n() >= 1220.0, 1200);
        once("battle: from here he waits", () -> down[0] = now());
        her("nothing_to_be_seen_of_him", 1245.0, new Vec3(-40.0, 34.0, 78.0), new Vec3(10.0, 0.0, 6.0));
        until("battle: he begins to charge", () -> n() >= 1260.0, 1200);
        check("battle: six seconds he's waited", () -> {
            double waited = battle.plan().actual(1260.0) - battle.plan().actual(1220.0);
            log(String.format(Locale.ROOT, "battle: he waited %.1f seconds under the water; %d ticks went by here", waited / 20.0, now() - down[0]));
            return Math.abs(waited - 120.0) < 1.0 ? null : waited / 20.0 + " seconds";
        });
        her("glow_starting", 1288.0, new Vec3(-70.0, 62.0, 78.0), new Vec3(0.0, 0.0, 6.0));
        check("battle: she's whole yet, over the glow", () -> {
            TakaoEntity ship = find(TakaoEntity.class);
            return ship != null && !ship.isBlownApart() ? null : "she's gone";
        });
        her("glow_going_cyan", 1310.0, new Vec3(-70.0, 62.0, 78.0), new Vec3(0.0, 0.0, 6.0));
        her("glow_from_above", 1332.0, new Vec3(-70.0, 62.0, 78.0), new Vec3(0.0, 0.0, 6.0));
        her("glow_alongside", 1338.0, new Vec3(-46.0, 14.0, 70.0), new Vec3(0.0, 4.0, 0.0));
        her("breath_through_her", 1346.0, new Vec3(-88.0, 24.0, 112.0), new Vec3(0.0, 34.0, 0.0));
        her("flash", 1352.0, new Vec3(-120.0, 34.0, 140.0), new Vec3(0.0, 34.0, 0.0));
        her("fireball", 1362.0, new Vec3(-120.0, 34.0, 140.0), new Vec3(0.0, 34.0, 0.0));
        her("she_breaks_apart", 1374.0, new Vec3(-120.0, 34.0, 140.0), new Vec3(0.0, 40.0, 0.0));
        check("battle: pieces of her everywhere", () -> TakaoEncounterEffects.piecesFlying() >= 100 ? null : TakaoEncounterEffects.piecesFlying() + " in the air");
        her("debris_close", 1384.0, new Vec3(-60.0, 12.0, 84.0), new Vec3(0.0, 36.0, 0.0));
        her("smoke_rolling_out", 1400.0, new Vec3(-120.0, 34.0, 140.0), new Vec3(0.0, 44.0, 0.0));
        her("debris_coming_down", 1416.0, new Vec3(-70.0, 8.0, 88.0), new Vec3(0.0, 18.0, 0.0));
        her("smoke_going_up", 1446.0, new Vec3(-140.0, 40.0, 164.0), new Vec3(0.0, 66.0, 0.0));
        her("wreckage", 1510.0, new Vec3(-60.0, 24.0, 80.0), new Vec3(0.0, 6.0, 0.0));
        him("charred_head", 1590.0, new Vec3(-20.0, 10.0, 46.0), new Vec3(0.0, 16.0, 0.0));
        him("last_roar", 1666.0, new Vec3(-28.0, 12.0, 52.0), new Vec3(0.0, 32.0, 0.0));
        check("battle: his last roar", () -> TakaoEncounterEffects.roaring() && heard(since[0], "godzilla.roar_after_takao").size() == 1 ? null
                : "roaring " + TakaoEncounterEffects.roaring() + ", " + heard(since[0], "godzilla.roar_after_takao").size() + " heard");
        him("last_roar_close", 1700.0, new Vec3(-20.0, 30.0, 32.0), new Vec3(0.0, 29.0, 4.0));
        him("smoke_off_his_back", 1736.0, new Vec3(56.0, 22.0, -18.0), new Vec3(0.0, 24.0, -6.0));
        him("last_roar_still", 1766.0, new Vec3(28.0, 10.0, 56.0), new Vec3(0.0, 32.0, 0.0));
        him("going_under_again", 1816.0, new Vec3(-34.0, 16.0, 52.0), new Vec3(0.0, 12.0, 0.0));
        him("his_tail", 1838.0, new Vec3(-34.0, 16.0, 52.0), new Vec3(0.0, 6.0, -10.0));
        until("battle: it's over", () -> him() != null && him().battle() == null, 400);
        slow(1);
        check("battle: everything in it's been heard and seen once", () -> TakaoEncounterEffects.cued() == TakaoEncounterEffects.cues() ? null
                : TakaoEncounterEffects.cued() + " of " + TakaoEncounterEffects.cues());
        checkServer("battle: he's off, burnt, and the boat's unhurt", level -> {
            GodzillaEntity him = him(level);
            ShinseiMaruEntity boat = null;
            for (Entity e : level.getAllEntities()) {
                if (e instanceof ShinseiMaruEntity it && !it.isRemoved()) {
                    boat = it;
                }
            }
            log(String.format(Locale.ROOT, "battle: over; his health %.0f of %.0f, burnt %.2f, keeping away %s", him.getHealth(), whole[0], him.charred(0.0F), him.isKeepingAway()));
            return !him.isAlive() ? "he's dead" : him.charred(0.0F) < 0.5 ? "burnt " + him.charred(0.0F) : !him.isKeepingAway() ? "he's not off"
                    : boat == null ? "the boat's gone" : boat.damage() > 0.0F ? "the boat's hurt: " + boat.damage() : null;
        });
        until("battle: he's back in the sea, himself", () -> {
            GodzillaEntity him = him();
            if (him != null) {
                Vec3 at = him.position();
                view(new Vec3(at.x - 34.0, SURFACE + 20.0, at.z + 44.0), new Vec3(at.x, SURFACE, at.z));
            }
            return him != null && him.tickCount % 60 == 0;
        }, 120);
        shot("battle_1990_away_burnt");
        once("battle: done", () -> view(null, null));
        add("battle: end", () -> true);
        if (!Config.ENCOUNTER_ENABLE.get()) {
            log("battle: (it's turned off in the configuration)");
        }
    }
}
