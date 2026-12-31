package com.npjt25.godzillaminusone.entity;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** For the game tests and the in-game checks: the Odo Island Monster made to do things, and asked what he makes of them. */
public final class OdoChecks {
    private OdoChecks() {
    }

    public static void begin(OdoIslandMonsterEntity odo, OdoMove move, LivingEntity target) {
        odo.attacks().begin(move, target);
    }

    public static void frenzy(OdoIslandMonsterEntity odo, LivingEntity at) {
        odo.enterFrenzy(at);
    }

    /** The game time his move began at. */
    public static int began(OdoIslandMonsterEntity odo) {
        return odo.moveBegan();
    }

    public static double noticeable(OdoIslandMonsterEntity odo, Player player) {
        return odo.mind().noticeable(player);
    }

    public static double visible(OdoIslandMonsterEntity odo, Player player) {
        return odo.mind().visible(player);
    }

    public static void hear(OdoIslandMonsterEntity odo, Vec3 at, double range) {
        odo.mind().hear(at, range, null);
    }

    public static String mood(OdoIslandMonsterEntity odo) {
        return odo.mind().mood().name();
    }
}
