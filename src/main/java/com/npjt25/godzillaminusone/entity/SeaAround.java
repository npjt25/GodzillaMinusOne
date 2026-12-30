package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the sea round a submerged Godzilla does. Fish as far as 200 blocks off take fright, thrash about and die, the
 * nearer him the sooner, and float up dead (entity.FishCorpseEntity): nobody's told why. Small boats near him are pushed
 * aside by the water he moves. Loaded fish are looked over once a second, all of them once, however many Godzillas; no
 * chunk is ever loaded for it.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class SeaAround {
    /** Fish that die near him (whatever other mods or datapacks put in it), and those that never do. */
    public static final TagKey<EntityType<?>> AFFECTED = TagKey.create(Registries.ENTITY_TYPE, GodzillaMinusOne.id("dead_fish_affected"));
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE, GodzillaMinusOne.id("dead_fish_immune"));
    private static final int SCAN = 20;

    /** How far gone a fish is (1: dead), when it dies (game time; -1: not yet settled), and whom it's fleeing. */
    private static final class Dose {
        double taken;
        long dies = -1L;
        Vec3 from = Vec3.ZERO;
        GodzillaEntity of;
    }

    private static final Map<ServerLevel, Map<LivingEntity, Dose>> DOSES = new WeakHashMap<>();

    /** Whether {@code entity} is a fish that dies near him. */
    public static boolean affects(Entity entity) {
        EntityType<?> type = entity.getType();
        return entity instanceof LivingEntity && !type.is(IMMUNE) && (type.is(AFFECTED) || Config.MODDED_FISH.get() && entity instanceof AbstractFish
                && !"minecraft".equals(EntityType.getKey(type).getNamespace()));
    }

    /**
     * How long a fish {@code distance} blocks from him has (seconds), by its own {@code luck}, 0 to 1. (The bands go with
     * the radius set: a quarter of it each.)
     */
    public static double seconds(double distance, double luck) {
        double quarter = distance / (Config.DEAD_FISH_RADIUS.get() / 4.0);
        return quarter < 1.0 ? Mth.lerp(luck, 0.1, 1.0) : quarter < 2.0 ? Mth.lerp(luck, 2.0, 5.0) : quarter < 3.0 ? Mth.lerp(luck, 5.0, 10.0) : Mth.lerp(luck, 10.0, 20.0);
    }

    /**
     * Whether he's really in the sea: swimming (his back awash, all the rest of him under), or the water well over half
     * way up him. Not wading, most of him out of it.
     */
    public static boolean submerged(GodzillaEntity him) {
        if (!him.isAlive() || !him.isInWater()) {
            return false;
        }
        return him.isSwimmingAtSurface() && !him.isReared()
                || him.level().getFluidState(BlockPos.containing(him.getX(), him.getY() + him.getBbHeight() * 0.6, him.getZ())).is(FluidTags.WATER);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (now % SCAN == 0) {
            scan(level, now);
        }
        Map<LivingEntity, Dose> doses = DOSES.get(level);
        if (doses == null) {
            return;
        }
        List<LivingEntity> dying = new ArrayList<>();
        for (Iterator<Map.Entry<LivingEntity, Dose>> i = doses.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<LivingEntity, Dose> entry = i.next();
            LivingEntity fish = entry.getKey();
            Dose dose = entry.getValue();
            if (!fish.isAlive() || fish.isRemoved()) {
                i.remove();
            } else if (dose.dies >= 0L && dose.dies <= now) {
                dying.add(fish);
                i.remove();
            } else if (Config.FISH_DISTRESS.get() && fish.isInWater()) {
                thrash(fish, dose, level.getRandom());
            }
        }
        for (LivingEntity fish : dying) {
            die(level, fish);
        }
    }

    /** (The fish hold on to their level, so it'd never be let go of by itself.) */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DOSES.clear();
    }

    private static void scan(ServerLevel level, long now) {
        double radius = Config.DEAD_FISH_RADIUS.get();
        List<GodzillaEntity> all = new ArrayList<>();
        if (Config.DEAD_FISH.get()) {
            for (EntityType<? extends GodzillaEntity> type : List.of(ModEntities.GODZILLA.get(), ModEntities.GODZILLA_MINUS_ZERO.get())) {
                all.addAll(level.getEntities(type, SeaAround::submerged));
            }
        }
        if (all.isEmpty()) {
            DOSES.remove(level);
            return;
        }
        Map<LivingEntity, Dose> before = DOSES.getOrDefault(level, Map.of());
        Map<LivingEntity, Dose> doses = new HashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (e == null || !affects(e) || !e.isAlive() || !e.isInWater()) {
                continue;
            }
            GodzillaEntity him = null;
            double nearest = radius * radius;
            for (GodzillaEntity g : all) {
                double d = g.position().add(0.0, 4.0 * g.bodyScale(), 0.0).distanceToSqr(e.position());
                if (d <= nearest) {
                    nearest = d;
                    him = g;
                }
            }
            if (him == null) {
                continue;       // (out of his reach again, it gets over it)
            }
            LivingEntity fish = (LivingEntity) e;
            Dose dose = before.getOrDefault(fish, new Dose());
            doses.put(fish, dose);
            dose.from = him.position();
            dose.of = him;
            if (dose.dies < 0L) {
                double luck = (fish.getUUID().getLeastSignificantBits() & 0xFFFF) / 65535.0;
                double left = (1.0 - dose.taken) * seconds(Math.sqrt(nearest), luck) * 20.0;
                dose.taken += SCAN * (1.0 - dose.taken) / Math.max(left, 1.0);
                if (left <= SCAN) {
                    dose.dies = now + (long) left;
                }
            }
        }
        DOSES.put(level, doses);
    }

    /** In distress: darting every which way, on the whole away from him. */
    private static void thrash(LivingEntity fish, Dose dose, RandomSource random) {
        if (random.nextInt(9) != 0) {
            return;
        }
        Vec3 away = fish.position().subtract(dose.from).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 dart = new Vec3(random.nextGaussian() * 0.16 + away.x * 0.1, random.nextGaussian() * 0.07, random.nextGaussian() * 0.16 + away.z * 0.1);
        fish.setDeltaMovement(fish.getDeltaMovement().scale(0.4).add(dart));
        fish.setYRot((float) (Mth.atan2(dart.z, dart.x) * Mth.RAD_TO_DEG) - 90.0F);
        fish.yBodyRot = fish.getYRot();
        fish.hasImpulse = true;
    }

    /**
     * {@code fish} dies of him: its body's left floating. No more than so many bodies round one place: past that, whichever
     * is furthest from any player goes, this one or one of theirs.
     */
    static void die(ServerLevel level, LivingEntity fish) {
        double radius = Config.DEAD_FISH_RADIUS.get();
        List<? extends FishCorpseEntity> there = level.getEntities(ModEntities.FISH_CORPSE.get(), c -> c.distanceToSqr(fish) < radius * radius);
        if (there.size() >= Config.MAX_FISH_CORPSES.get()) {
            FishCorpseEntity furthest = there.stream().max(Comparator.comparingDouble(c -> toPlayer(level, c))).orElse(null);
            if (furthest == null || toPlayer(level, furthest) <= toPlayer(level, fish)) {
                fish.discard();
                return;
            }
            furthest.discard();
        }
        FishCorpseEntity.of(level, fish);
    }

    private static double toPlayer(ServerLevel level, Entity e) {
        double nearest = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            nearest = Math.min(nearest, player.distanceToSqr(e));
        }
        return nearest;
    }

    /**
     * The water he shoulders aside, swimming, carries small boats off with it. Called each tick on every side, for every
     * Godzilla: whichever side steers a boat moves it. (The Shinsei Maru only rocks in it: ShinseiMaruEntity#ride.)
     */
    static void shoulderBoats(GodzillaEntity him) {
        double pace = Math.hypot(him.getX() - him.xo, him.getZ() - him.zo);
        if (pace < 0.03 || pace > 3.0 || !him.isSwimmingAtSurface()) {
            return;
        }
        double reach = 18.0 * him.bodyScale();
        for (Boat boat : him.level().getEntitiesOfClass(Boat.class, him.getBoundingBox().inflate(reach), Entity::isControlledByLocalInstance)) {
            Vec3 out = boat.position().subtract(him.position()).multiply(1.0, 0.0, 1.0);
            double near = 1.0 - out.length() / reach;
            if (near > 0.0) {
                boat.push(out.normalize().x * near * 0.05, 0.0, out.normalize().z * near * 0.05);
            }
        }
    }

    private SeaAround() {
    }
}
