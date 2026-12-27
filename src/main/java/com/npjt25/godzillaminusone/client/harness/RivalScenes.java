package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.RivalSceneEffects;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.RivalScene;
import com.npjt25.godzillaminusone.entity.RivalSceneController;
import com.npjt25.godzillaminusone.entity.RivalSceneScript.Kind;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.checkServer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.find;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.keepPlayerAt;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.shot;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.slow;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * Godzilla Minus Zero's two scenes with King Ghidorah, in the game from first to last (CI's rivals job): a picture of each part
 * of them, under King Ghidorah's storm, and whether they're drawn where the scene has them. (What they do by the figures is in
 * gametest.RivalSceneGameTests.)
 */
final class RivalScenes {
    private static final Vec3 AT = new Vec3(200.5, -60.0, 200.5);
    private static final int PACE = 5;
    private static RivalScene scene;
    private static int cued;

    private RivalScenes() {
    }

    private static <T extends Entity> T of(ServerLevel level, Class<T> what) {
        for (Entity e : level.getAllEntities()) {
            if (what.isInstance(e) && !e.isRemoved()) {
                return what.cast(e);
            }
        }
        throw new IllegalStateException("no " + what);
    }

    private static <T extends Mob> void put(ServerLevel level, EntityType<T> type, double ahead, float yaw) {
        T e = type.create(level);
        e.moveTo(AT.x, AT.y, AT.z + ahead, yaw, 0.0F);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        if (e instanceof GodzillaMinusZeroEntity zero) {
            zero.skipIntro();
        }
        e.setNoAi(true);        // (till it begins)
        level.addFreshEntity(e);
    }

    private static double n() {
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        if (zero != null && zero.scene().scene() != null) {
            scene = zero.scene().scene();
        }
        return scene == null ? -1.0 : scene.n(Minecraft.getInstance().level);
    }

    /** A picture as it gets to {@code at}: from {@code eye} to {@code target}, the scene's own places (right of Godzilla, up, and behind him). */
    private static void seen(String name, double at, Vec3 eye, Vec3 target) {
        until("rivals: " + name + " (" + Math.round(at) + ")", () -> {
            double n = n();
            if (n < 0.0) {
                return false;
            }
            view(scene.world(eye), scene.world(target));
            return n >= at;
        }, 2400);
        shot("rivals_" + name);
    }

    private static void begin(Kind kind) {
        server("rivals: " + kind.id(), level -> {
            List<String> why = new ArrayList<>();
            GodzillaMinusZeroEntity zero = of(level, GodzillaMinusZeroEntity.class);
            KingGhidorahEntity king = of(level, KingGhidorahEntity.class);
            zero.setNoAi(false);
            king.setNoAi(false);
            RivalSceneController it = RivalSceneController.start(level, kind, zero, king, why);
            log("rivals: " + (it == null ? "it hasn't begun: " + why : it.status()));
        });
        once("rivals: from now", () -> {
            scene = null;
            cued = RivalSceneEffects.cued();
        });
        until("rivals: " + kind.id() + " has begun here too", () -> n() >= 0.0 && scene.kind() == kind, 1200);
    }

    /** Whether each is drawn as the scene has him: his mouth where it says. */
    private static void drawnAsItIs(String when) {
        check("rivals: they're drawn as the scene has them, " + when, () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            KingGhidorahEntity king = find(KingGhidorahEntity.class);
            if (zero == null || king == null || zero.scene().scene() == null) {
                return "they're not in it";
            }
            float pt = Minecraft.getInstance().getFrameTime();
            Vec3 his = king.drawnMouths[KingGhidorahEntity.Head.MIDDLE.ordinal()];
            double k = his == null ? 1.0E9 : king.getPosition(pt).add(his).distanceTo(king.scene().at("mouth_c", pt));
            log(String.format(Locale.ROOT, "rivals: at %.1f King Ghidorah's middle mouth is drawn %.2f blocks from where the scene has it", n(), k));
            return k < 4.0 ? null : "his mouth's " + k + " blocks off";
        });
    }

    private static void allHeard(Kind kind) {
        check("rivals: everything in it's been heard and seen once: " + kind.id(), () -> RivalSceneEffects.cued() - cued == RivalSceneEffects.cues(kind) ? null
                : RivalSceneEffects.cued() - cued + " of " + RivalSceneEffects.cues(kind));
    }

    private static void over(String what, Predicate<GodzillaMinusZeroEntity> how) {
        until("rivals: it's over", () -> {
            GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
            return zero != null && zero.scene().scene() == null;
        }, 2400);
        checkServer("rivals: " + what, level -> {
            GodzillaMinusZeroEntity zero = of(level, GodzillaMinusZeroEntity.class);
            KingGhidorahEntity king = of(level, KingGhidorahEntity.class);
            log(String.format(Locale.ROOT, "rivals: his health %.0f of %.0f, %s; King Ghidorah's %.0f of %.0f", zero.getHealth(), zero.getMaxHealth(), zero.getPhase(), king.getHealth(), king.getMaxHealth()));
            return king.isAlive() && how.test(zero) ? null : "they're not";
        });
    }

    static void script() {
        Minecraft mc = Minecraft.getInstance();
        commands("gamerule doMobSpawning false", "gamerule mobGriefing true", "time set 6000", "weather clear", "gamemode spectator @a");
        once("rivals: seeing 24 chunks", () -> {
            mc.options.renderDistance().set(24);
            mc.options.fov().set(70);
            keepPlayerAt(AT.add(40.0, 40.0, 50.0));
        });
        waitTicks(60);
        server("rivals: the two of them", level -> {
            put(level, ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0, 0.0F);
            put(level, ModEntities.KING_GHIDORAH.get(), 125.0, 180.0F);
        });
        until("rivals: they're there", () -> find(GodzillaMinusZeroEntity.class) != null && find(KingGhidorahEntity.class) != null, 400);
        commands("godzilla ghidorah storm start");
        waitTicks(100);
        slow(PACE);
        begin(Kind.FIRST_CONTACT);
        seen("0060_standoff", 60, new Vec3(110, 26, -10), new Vec3(0, 30, -62));
        drawnAsItIs("as it begins");
        seen("0190_his_challenge", 190, new Vec3(26, 22, -76), new Vec3(0, 40, -125));
        seen("0240_godzillas_answer", 240, new Vec3(-34, 24, -62), new Vec3(0, 40, -8));
        seen("0345_tail_lights_first", 345, new Vec3(70, 30, 74), new Vec3(0, 20, 26));
        seen("0410_he_sees_it", 410, new Vec3(26, 30, -72), new Vec3(0, 42, -125));
        seen("0500_up_his_back", 500, new Vec3(76, 46, 60), new Vec3(0, 34, 12));
        seen("0600_compressed", 600, new Vec3(84, 26, -22), new Vec3(0, 32, -8));
        seen("0644_head_to_the_sky", 644, new Vec3(46, 34, -66), new Vec3(0, 48, -14));
        seen("0666_takeoff", 666, new Vec3(76, 18, -84), new Vec3(0, 38, -118));
        seen("0686_plates_in", 686, new Vec3(76, 46, 60), new Vec3(0, 40, 6));
        seen("0702_fires", 702, new Vec3(70, 40, -50), new Vec3(0, 54, -44));
        seen("0716_before_the_dodge", 716, new Vec3(74, 52, -74), new Vec3(0, 72, -86));
        seen("0723_flash", 723, new Vec3(74, 52, -74), new Vec3(0, 72, -86));
        seen("0728_heads_clear", 728, new Vec3(74, 52, -74), new Vec3(0, 72, -86));
        seen("0736_from_the_front", 736, new Vec3(-10, 58, -6), new Vec3(0, 78, -86));
        drawnAsItIs("dodging");
        seen("0765_watching_it_go_by", 765, new Vec3(-66, 70, -58), new Vec3(0, 76, -90));
        seen("0792_into_the_clouds", 792, new Vec3(90, 40, -90), new Vec3(0, 140, -230));
        seen("0812_the_hole", 812, new Vec3(0, 20, -190), new Vec3(0, 170, -285));
        seen("0824_goes_off", 824, new Vec3(130, 20, 30), new Vec3(0, 130, -230));
        seen("0840_fireball", 840, new Vec3(130, 20, 30), new Vec3(0, 130, -230));
        seen("0852_from_under_it", 852, new Vec3(0, 20, -190), new Vec3(0, 170, -285));
        seen("0872_coming_down", 872, new Vec3(80, 30, -30), new Vec3(0, 36, -92));
        seen("0890_lands", 890, new Vec3(80, 30, -30), new Vec3(0, 30, -98));
        seen("0902_burnt", 902, new Vec3(26, 42, -56), new Vec3(0, 50, -14));
        seen("0922_staring", 922, new Vec3(76, 34, -56), new Vec3(0, 36, -30));
        over("they're at each other, both of them whole", zero -> zero.isActive() && zero.getHealth() > zero.getMaxHealth() * 0.9F);
        allHeard(Kind.FIRST_CONTACT);
        shot("rivals_0930_after");
        slow(1);
        server("rivals: two more of them, near each other", level -> {
            of(level, GodzillaMinusZeroEntity.class).discard();
            of(level, KingGhidorahEntity.class).discard();
            put(level, ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0, 0.0F);
            put(level, ModEntities.KING_GHIDORAH.get(), 46.0, 180.0F);
        });
        waitTicks(80);
        slow(PACE);
        begin(Kind.ROUND_ONE);
        seen("r014_shoved", 14, new Vec3(80, 26, -30), new Vec3(0, 34, -20));
        seen("r062_stance", 62, new Vec3(60, 30, -70), new Vec3(0, 36, -14));
        seen("r100_round_him", 100, new Vec3(-20, 60, -84), new Vec3(8, 34, 0));
        seen("r180_held", 180, new Vec3(40, 40, -74), new Vec3(0, 44, 4));
        drawnAsItIs("holding him");
        seen("r240_looking_him_over", 240, new Vec3(56, 40, -52), new Vec3(0, 44, 0));
        seen("r273_first_beam", 273, new Vec3(56, 40, -52), new Vec3(0, 44, 0));
        seen("r320_the_other_head", 320, new Vec3(-52, 42, -56), new Vec3(0, 46, 0));
        seen("r353_second_beam", 353, new Vec3(-52, 42, -56), new Vec3(0, 46, 0));
        seen("r400_let_go", 400, new Vec3(76, 34, -40), new Vec3(0, 34, 4));
        seen("r452_falling", 452, new Vec3(76, 26, -46), new Vec3(0, 24, -8));
        seen("r468_down", 468, new Vec3(76, 26, -46), new Vec3(0, 14, -16));
        seen("r525_over_him", 525, new Vec3(70, 30, -64), new Vec3(0, 26, 0));
        over("he's down, for his minute, and King Ghidorah isn't", GodzillaMinusZeroEntity::liesBeaten);
        allHeard(Kind.ROUND_ONE);
        waitTicks(6);
        shot("rivals_r540_lies_there");
        slow(1);
        doubleBreath();
        once("rivals: done", () -> view(null, null));
    }

    /** His ordinary breath, both beams of it, by himself: as his first dies down, his plates light again, and his second goes off. */
    private static void doubleBreath() {
        server("rivals: his ordinary double breath", level -> {
            of(level, GodzillaMinusZeroEntity.class).discard();
            of(level, KingGhidorahEntity.class).discard();
            put(level, ModEntities.GODZILLA_MINUS_ZERO.get(), 0.0, 0.0F);
        });
        waitTicks(60);
        server("rivals: he charges", level -> of(level, GodzillaMinusZeroEntity.class).startCharging());
        until("rivals: his first beam", () -> chargedFor() > 17.0, 2400);
        slow(PACE);
        breath("first_beam", 17.9, 70.0, 0.0);
        breath("dying_down", 19.0, 70.0, 0.0);
        breath("plates_again", 20.0, 70.0, 0.0);
        breath("braced", 20.7, 70.0, 0.0);
        breath("second_goes_off", 20.95, 70.0, 0.0);
        breath("recoil", 21.1, 70.0, 0.0);
        breath("second_beam", 22.5, 70.0, 0.0);
        breath("second_beam_from_ahead", 23.4, 42.0, 34.0);
        breath("over", 25.6, 70.0, 0.0);
        slow(1);
    }

    private static double chargedFor() {
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        return zero == null ? 0.0 : zero.getChargeSeconds(0.0F);
    }

    /** At {@code at} seconds of it, from {@code left} of him and {@code ahead}. */
    private static void breath(String name, double at, double left, double ahead) {
        until("rivals: breath, " + name, () -> {
            view(AT.add(left, 34.0, 22.0 + ahead), AT.add(0.0, 32.0, 22.0));
            return chargedFor() >= at;
        }, 2400);
        shot(String.format(Locale.ROOT, "rivals_s%04d_%s", Math.round(at * 100.0), name));
    }
}
