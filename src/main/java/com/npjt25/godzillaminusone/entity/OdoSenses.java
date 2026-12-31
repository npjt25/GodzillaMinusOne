package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

/**
 * What the Odo Island Monsters hear: told as it happens (the game's own events, and sounds of guns), only while there's one
 * loaded to hear it. How far each carries, blocks; what each of them makes of it: {@link OdoMind#hear}.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class OdoSenses {
    /** (Server side) those loaded. */
    static final Set<OdoIslandMonsterEntity> THERE = Collections.newSetFromMap(new WeakHashMap<>());

    static final double WALKING = 10.0;
    static final double SPRINTING = 22.0;
    static final double GUN = 100.0;
    static final double BLAST = 175.0;
    /** What carries how far (a crouching player's steps aren't told of at all: he has to be all but over them). */
    private static final Map<GameEvent, Double> CARRIES = Map.ofEntries(
            Map.entry(GameEvent.HIT_GROUND, 20.0), Map.entry(GameEvent.SPLASH, 18.0), Map.entry(GameEvent.SWIM, 14.0),
            Map.entry(GameEvent.BLOCK_OPEN, 14.0), Map.entry(GameEvent.BLOCK_CLOSE, 14.0),
            Map.entry(GameEvent.CONTAINER_OPEN, 10.0), Map.entry(GameEvent.CONTAINER_CLOSE, 10.0),
            Map.entry(GameEvent.BLOCK_ACTIVATE, 10.0), Map.entry(GameEvent.BLOCK_DESTROY, 25.0), Map.entry(GameEvent.BLOCK_PLACE, 16.0),
            Map.entry(GameEvent.PROJECTILE_SHOOT, 24.0));
    /** A gun going off, the mod's or any other's, by what its sound's called. */
    private static final Pattern GUNS = Pattern.compile(".*(gun|shoot|shot|cannon_fire|tank\\.fire|rifle|pistol).*");

    private OdoSenses() {
    }

    /** How far that carries, made by {@code by}; 0: it doesn't, or it's nobody he'd mind. */
    static double carries(GameEvent event, @Nullable Entity by) {
        if (event == GameEvent.EXPLODE) {
            return BLAST;
        }
        if (!(by instanceof Player player) || Peace.spares(player)) {
            return 0.0;
        }
        if (event == GameEvent.STEP) {
            return player.isCrouching() ? 3.0 : player.isSprinting() ? SPRINTING : WALKING;
        }
        return CARRIES.getOrDefault(event, 0.0);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEvent(VanillaGameEvent event) {
        if (!event.getLevel().isClientSide && !THERE.isEmpty()) {
            Entity by = event.getContext() == null ? null : event.getContext().sourceEntity();
            double range = carries(event.getVanillaEvent(), by);
            if (range > 0.0) {
                tell(event.getLevel(), event.getEventPosition(), range, by);
            }
        }
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        gun(event.getLevel(), event.getSound(), event.getPosition(), null);
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtEntity event) {
        gun(event.getLevel(), event.getSound(), event.getEntity().position(), event.getEntity());
    }

    private static void gun(Level level, @Nullable Holder<SoundEvent> sound, Vec3 at, @Nullable Entity by) {
        if (level.isClientSide || THERE.isEmpty() || sound == null) {      // (the set is the server thread's)
            return;
        }
        ResourceLocation name = sound.value().getLocation();
        if (!name.getNamespace().equals("minecraft") && !name.getPath().contains("odo") && GUNS.matcher(name.getPath()).matches()) {
            tell(level, at, GUN, by);
        }
    }

    /** The engine of what {@code player}'s in, if it's running: how far it carries. */
    static double engine(Player player) {
        Entity ride = player.getRootVehicle();
        if (ride == player || Peace.spares(player) || ride.getDeltaMovement().lengthSqr() < 0.0025) {
            return 0.0;
        }
        return ride instanceof EmilyEntity || ride instanceof ShindenEntity ? 80.0
                : ride instanceof TankEntity ? 50.0 : ride instanceof ShinseiMaruEntity || ride instanceof TakaoEntity ? 60.0 : 0.0;
    }

    private static void tell(Level level, Vec3 at, double range, @Nullable Entity by) {
        if (!Config.ODO_SOUND.get()) {
            return;
        }
        for (OdoIslandMonsterEntity odo : THERE) {
            if (odo.level() == level && odo != by && odo.distanceToSqr(at) < range * range) {
                odo.mind().hear(at, range, by);
            }
        }
    }
}
