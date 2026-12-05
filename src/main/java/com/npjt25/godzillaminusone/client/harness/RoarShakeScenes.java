package com.npjt25.godzillaminusone.client.harness;

import com.npjt25.godzillaminusone.client.ClientFx;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.check;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.commands;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.during;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.log;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.once;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.server;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.serverPlayer;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.until;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.view;
import static com.npjt25.godzillaminusone.client.harness.ShotsHarness.waitTicks;

/**
 * King Ghidorah's roar shakes the view of a player standing on the ground near him, and not of one flying.
 */
final class RoarShakeScenes {
    /** Ground of their own. */
    private static final Vec3 AT = new Vec3(1800.5, -60.0, 1000.5);

    private RoarShakeScenes() {
    }

    @Nullable
    private static KingGhidorahEntity ghidorah(ServerLevel level) {
        List<KingGhidorahEntity> all = level.getEntitiesOfClass(KingGhidorahEntity.class, new AABB(AT, AT).inflate(120.0, 80.0, 120.0));
        return all.isEmpty() ? null : all.get(0);
    }

    static void script() {
        commands("time set 6000", "weather clear");
        once("roar: the game's camera", () -> view(null, null));
        server("roar: King Ghidorah, and a player on the ground 60 blocks off", level -> {
            KingGhidorahEntity g = ModEntities.KING_GHIDORAH.get().create(level);
            if (g != null) {
                g.moveTo(AT.x, AT.y, AT.z, 180.0F, 0.0F);
                g.setNoAi(true);
                g.setDigs(false);
                level.addFreshEntity(g);
            }
            ServerPlayer player = serverPlayer(level);
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(level, AT.x, AT.y, AT.z - 60.0, 0.0F, -10.0F);
        });
        waitTicks(60);
        until("roar: the view steady before he roars", () -> ClientFx.shakeTicksLeft() == 0, 200);
        server("roar: he roars", level -> {
            KingGhidorahEntity g = ghidorah(level);
            if (g != null) {
                g.startRoar();
            }
        });
        until("roar: on the ground, the view shakes", () -> ClientFx.shakeTicksLeft() > 0, KingGhidorahEntity.ROAR_TICKS);
        check("roar: the player was on the ground", () -> {
            var player = Minecraft.getInstance().player;
            return player != null && player.onGround() && !player.getAbilities().flying ? null : "not on the ground";
        });
        until("roar: the shake over", () -> ClientFx.shakeTicksLeft() == 0, 200);
        waitTicks(KingGhidorahEntity.ROAR_TICKS);
        server("roar: the player flying, 15 blocks up", level -> {
            ServerPlayer player = serverPlayer(level);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(level, AT.x, AT.y + 15.0, AT.z - 60.0, 0.0F, -10.0F);
        });
        waitTicks(30);
        server("roar: he roars again", level -> {
            KingGhidorahEntity g = ghidorah(level);
            if (g != null) {
                g.startRoar();
            }
        });
        during("roar: flying, the view doesn't shake", KingGhidorahEntity.ROAR_TICKS + 10,
                () -> ClientFx.shakeTicksLeft() > 0 ? "it shook" : null, () -> "steady through his roar");
        server("roar: done", level -> {
            KingGhidorahEntity g = ghidorah(level);
            if (g != null) {
                g.discard();
            }
            ServerPlayer player = serverPlayer(level);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        log("roar: King Ghidorah's roar shake checked");
    }
}
