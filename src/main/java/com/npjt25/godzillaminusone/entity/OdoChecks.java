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

    /** Where the server has the hinge of his jaw, {@code seconds} into his bite. */
    public static Vec3 jaw(OdoIslandMonsterEntity odo, double seconds) {
        double[] aim = odo.aimed();
        return OdoIslandMonsterEntity.world(odo.position(), odo.yBodyRot, OdoPose.jaws(odo.getMove(), seconds, aim[0], aim[1]).hinge());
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

    /** How he stands to {@code prey}, for a test's message: what might be holding him back. */
    public static String standing(OdoIslandMonsterEntity odo, LivingEntity prey) {
        return "the pig " + prey.position().subtract(odo.position()) + " from him, he faces " + odo.getYRot() + ", his body " + odo.yBodyRot
                + ", in reach to bite " + odo.inBiteReach(prey) + ", to stomp " + odo.inStompReach(prey) + ", ready " + odo.attacks().ready() + "; " + odo.debugState();
    }
}
