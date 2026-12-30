package com.npjt25.godzillaminusone.encounter;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.entity.ShinseiMaruEntity;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TankEntity;
import net.minecraft.advancements.Advancement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The advancements that come of what a player sees and lives through (data/godzillaminusone/advancements; those for having
 * something in hand are Minecraft's own kind). Each player's looked at once a second. None waits on another.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class Milestones {
    /** The ones given here. */
    public static final List<String> GIVEN = List.of("odo_island_monster", "godzilla", "minus_zero", "ghidorah", "king_ghidorah", "g_ghidorah",
            "minus_one_down", "ocean_encounter", "settlement", "military_vehicle", "survivor");
    private static final double SEEN_FROM = 200.0;
    /** A confrontation: this long (seconds, all told) this near one that's after somebody; over with none this far round. */
    private static final int CONFRONTED = 60;
    private static final double CONFRONTED_WITHIN = 120.0;
    private static final String SECONDS = GodzillaMinusOne.MODID + "_confronted";

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && (player.tickCount + player.getId()) % 20 == 0
                && player.isAlive() && !player.isSpectator()) {
            for (String name : reached(player.serverLevel(), player)) {
                give(player, name);
            }
        }
    }

    private static void give(ServerPlayer player, String name) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(new ResourceLocation(GodzillaMinusOne.MODID, name));
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
            player.getAdvancements().award(advancement, "reached");
        }
    }

    /** What {@code player} has come to now, a second on from the last look. */
    public static Set<String> reached(ServerLevel level, Player player) {
        Set<String> reached = new LinkedHashSet<>();
        Entity on = player.getRootVehicle();
        if (on instanceof ShindenEntity || on instanceof TankEntity || on instanceof EmilyEntity || on instanceof TakaoEntity) {
            reached.add("military_vehicle");
        }
        boolean atSea = on instanceof Boat || on instanceof ShinseiMaruEntity || on instanceof TakaoEntity || on instanceof EmilyEntity && on.isInWater()
                || player.isInWater();
        boolean near = false;
        boolean fought = false;
        for (Entity e : level.getEntities(player, player.getBoundingBox().inflate(SEEN_FROM), Milestones::monster)) {
            near = true;
            double away = Math.sqrt(e.distanceToSqr(player));
            fought |= away < CONFRONTED_WITHIN && !(e instanceof OdoIslandMonsterEntity) && ((Mob) e).getTarget() != null;
            if (away > SEEN_FROM || !sees(level, player, e)) {
                continue;
            }
            if (e instanceof GodzillaEntity godzilla) {
                boolean zero = godzilla instanceof GodzillaMinusZeroEntity;
                reached.add(zero ? "minus_zero" : "godzilla");
                if (!zero && (godzilla.getPhase() == GodzillaEntity.Phase.COLLAPSING || godzilla.getPhase() == GodzillaEntity.Phase.DEAD)) {
                    reached.add("minus_one_down");
                }
                if (atSea && godzilla.isSwimmingAtSurface() && away < CONFRONTED_WITHIN) {
                    reached.add("ocean_encounter");
                }
            } else if (e instanceof KingGhidorahEntity king) {
                boolean g = king instanceof GGhidorahEntity;
                if (g || king.isTransformingToG()) {
                    reached.add("g_ghidorah");
                }
                if (!g) {
                    reached.add("king_ghidorah");
                }
            } else {
                reached.add(e instanceof GhidorahEntity ? "ghidorah" : "odo_island_monster");
            }
        }
        // (kept with the player, and lost with their life: it has to be lived through)
        CompoundTag kept = player.getPersistentData();
        int seconds = kept.getInt(SECONDS);
        if (fought && seconds < CONFRONTED) {
            kept.putInt(SECONDS, seconds + 1);
        } else if (!near && seconds > 0) {
            kept.remove(SECONDS);
            if (seconds >= CONFRONTED) {
                reached.add("survivor");
            }
        }
        for (EncounterData.Active a : EncounterData.get(level.getServer()).active(level.dimension().location())) {
            if (a.type == EncounterData.Type.VILLAGE && a.stage == EncounterData.Stage.AFTERMATH && a.participants.contains(player.getUUID())) {
                reached.add("settlement");
            }
        }
        return reached;
    }

    private static boolean monster(Entity e) {
        return e.isAlive() && (e instanceof GodzillaEntity || e instanceof OdoIslandMonsterEntity
                || e instanceof GhidorahEntity ghidorah && !ghidorah.inEntrance() || e instanceof KingGhidorahEntity king && !king.isShape());
    }

    /** Whether it's before {@code player}'s eyes, its head or the middle of it, with nothing in the way. (LivingEntity.hasLineOfSight stops at 128 blocks.) */
    private static boolean sees(ServerLevel level, Player player, Entity e) {
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        for (double up : new double[] {0.95, 0.5}) {
            Vec3 at = e.position().add(0.0, e.getBbHeight() * up, 0.0);
            if (look.dot(at.subtract(eyes).normalize()) > 0.5
                    && level.clip(new ClipContext(eyes, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }

    private Milestones() {
    }
}
