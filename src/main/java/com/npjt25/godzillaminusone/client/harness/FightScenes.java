package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.*;

/**
 * Godzilla Minus Zero brought down by King Ghidorah: bitten where he lies, squirming, a scar for each bite; and the scars
 * still on him when he's up again. (How it goes is tested in gametest.RivalFightGameTests: these are the pictures.)
 */
final class FightScenes {
    private static final Vec3 AT = new Vec3(2600.5, -60.0, 0.5);

    private FightScenes() {
    }

    private static void both(String label, Consumer<GodzillaMinusZeroEntity> zero, Consumer<KingGhidorahEntity> ghidorah) {
        server("fight: " + label, level -> {
            level.getEntities(ModEntities.GODZILLA_MINUS_ZERO.get(), e -> e.position().distanceTo(AT) < 200.0).forEach(zero);
            level.getEntities(ModEntities.KING_GHIDORAH.get(), e -> e.position().distanceTo(AT) < 200.0).forEach(ghidorah);
        });
    }

    private static int scars() {
        GodzillaMinusZeroEntity zero = find(GodzillaMinusZeroEntity.class);
        return zero == null ? -1 : zero.scars();
    }

    static void script() {
        commands("time set 6000", "weather clear", "kill @e[type=godzillaminusone:godzilla_minus_zero]", "kill @e[type=godzillaminusone:king_ghidorah]");
        // (near enough that all of it's within the 8 chunks the world runs in: he plants himself on the far flank)
        camera("fight", AT.add(-48.0, 32.0, 62.0), AT.add(12.0, 22.0, 22.0), 85);
        waitTicks(60);
        server("fight: the two of them", level -> {
            GodzillaMinusZeroEntity zero = ModEntities.GODZILLA_MINUS_ZERO.get().create(level);
            put(level, zero, AT, 0.0F);
            zero.skipIntro();
            zero.setNoAi(true);
            zero.setDownedTicks(2400);
            KingGhidorahEntity g = ModEntities.KING_GHIDORAH.get().create(level);
            put(level, g, AT.add(8.0, 0.0, 70.0), 180.0F);
            g.setNoAi(true);
            g.setDigs(false);
        });
        until("fight: both here, on this client", () -> find(GodzillaMinusZeroEntity.class) != null && find(KingGhidorahEntity.class) != null, 200);
        waitTicks(20);
        KingGhidorahEntity[] by = {null};
        both("he's brought down", zero -> zero.setHealth(1.0F), g -> by[0] = g);
        both("...by King Ghidorah", zero -> zero.hurt(by[0].damageSources().mobAttack(by[0]), 5.0F), g -> g.setNoAi(false));
        until("fight: bitten where he lies", () -> scars() >= 3, 1600);
        shot("fight_01_bitten_where_he_lies");
        until("fight: 5 or 6 scars, King Ghidorah done with him", () -> scars() >= KingGhidorahEntity.MAUL_BITES
                && !find(KingGhidorahEntity.class).isMauling(), 600);
        both("King Ghidorah gone", zero -> {
        }, KingGhidorahEntity::discard);
        camera("fight: his scars, lying there", AT.add(-48.0, 34.0, 60.0), AT.add(0.0, 6.0, 26.0), 70);
        waitTicks(30);
        shot("fight_02_scars_lying_there");
        both("up he gets", zero -> zero.setDownedTicks(1), g -> {
        });
        until("fight: up again", () -> find(GodzillaMinusZeroEntity.class) != null && find(GodzillaMinusZeroEntity.class).isActive(), 600);
        both("still", zero -> {
            zero.setNoAi(true);
            zero.setBreathCooldown(20 * 600);
            put((ServerLevel) zero.level(), zero, AT, 0.0F);
        }, g -> {
        });
        camera("fight: his scars, standing", AT.add(-52.0, 46.0, 62.0), AT.add(0.0, 42.0, 0.0), 70);
        waitTicks(60);
        shot("fight_03_scars_standing_left");
        camera("fight: his scars, standing, the other side", AT.add(52.0, 46.0, 62.0), AT.add(0.0, 42.0, 0.0), 70);
        waitTicks(30);
        shot("fight_04_scars_standing_right");
        check("fight: up again, the scars still on him", () -> scars() >= KingGhidorahEntity.MAUL_BITES ? null : scars() + " scars");
        commands("kill @e[type=godzillaminusone:godzilla_minus_zero]");
        waitTicks(5);
    }

    private static void put(ServerLevel level, net.minecraft.world.entity.LivingEntity e, Vec3 at, float yaw) {
        e.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        if (!e.isAddedToWorld()) {
            level.addFreshEntity(e);
        }
    }
}
