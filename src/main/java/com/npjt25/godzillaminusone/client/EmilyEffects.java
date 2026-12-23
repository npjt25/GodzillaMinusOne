package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * The water the Emily throws up, on each client by itself (ordinary particles: nothing for shader packs to trip over).
 * Where her hull and floats really meet the water, and more by her speed: ripples (under 4 blocks a second), foam and a
 * small wake (to 10), spray off her bow and floats (to 16), sheets of it (to 20), and the most as she lifts off, with a
 * long V of foam spreading behind her. In the air there's none, but the drips off her for a couple of seconds, and a
 * great splash as she comes down. Less of it further away, by emilyParticleMultiplier and by Minecraft's own Particles
 * setting.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EmilyEffects {
    private static final double SEEN_WITHIN = 200.0;
    /** How long her wake lasts behind her (ticks). */
    private static final int WAKE = 120;
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static int thrown;

    /** Where she's lately been on the water, the newest first. */
    private static final class Trail {
        final Deque<double[]> been = new ArrayDeque<>();
        boolean wasFlying;
        int sinceWater = 1000;
        int seen;
    }

    /** How many particles she threw up last tick, all told (for the in-game checks). */
    public static int thrown() {
        return thrown;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            TRAILS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        thrown = 0;
        TRAILS.values().removeIf(trail -> ++trail.seen > 5);
        double much = !ClientConfig.EMILY_WATER_PARTICLES.get() ? 0.0 : ClientConfig.EMILY_PARTICLE_MULTIPLIER.get() * switch (mc.options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.15;
        };
        if (much <= 0.0) {
            return;
        }
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof EmilyEntity plane) {
                double away = plane.position().distanceTo(eye);
                if (away < SEEN_WITHIN) {
                    water(mc.level, plane, much * Mth.clamp(1.4 - away / 120.0, 0.15, 1.0));
                }
            }
        }
    }

    private static void water(ClientLevel level, EmilyEntity plane, double much) {
        Trail trail = TRAILS.computeIfAbsent(plane.getId(), id -> new Trail());
        trail.seen = 0;
        RandomSource random = level.random;
        double speed = plane.getCurrentSpeed();
        boolean flying = plane.isAirborne();
        Vec3 fore = Vec3.directionFromRotation(0.0F, plane.getYRot());
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        Vec3 carried = fore.scale(speed / 20.0);

        if (plane.isOnWater()) {
            if (trail.wasFlying) {
                splash(level, plane, much, fore, right);
            }
            trail.sinceWater = 0;
            double surface = plane.waterSurface(plane.getX(), plane.getZ(), plane.getY());
            if (!Double.isNaN(surface)) {
                hull(level, plane, much, speed, surface, right, carried, random);
                if (speed > 1.0) {
                    trail.been.addFirst(new double[] {plane.getX() - fore.x * 5.0, surface, plane.getZ() - fore.z * 5.0, right.x, right.z, speed, 0.0});
                }
            }
        } else if (trail.sinceWater < 50) {
            trail.sinceWater++;
            // what's left on her running off
            int n = count(random, much * 5.0 * (1.0 - trail.sinceWater / 50.0));
            for (int i = 0; i < n; i++) {
                boolean fromFloat = random.nextInt(3) == 0;
                double f = Mth.lerp(random.nextDouble(), -9.0, 8.0);
                Vec3 at = plane.at(fromFloat ? new Vec3(random.nextBoolean() ? 14.5 : -14.5, 0.4, 1.7 + random.nextDouble())
                        : new Vec3((random.nextDouble() - 0.5) * 2.4, 0.7, f));
                put(level, ParticleTypes.FALLING_WATER, at, Vec3.ZERO);
            }
        }
        trail.wasFlying = flying;
        wake(level, trail, much, random);
    }

    /** Along her hull and floats, where they're in the water. */
    private static void hull(ClientLevel level, EmilyEntity plane, double much, double speed, double surface, Vec3 right, Vec3 carried, RandomSource random) {
        if (speed < 0.3) {
            if (random.nextInt(6) == 0) {
                ripple(level, plane, surface, random);
            }
            return;
        }
        for (int i = count(random, much * 1.5); i > 0; i--) {
            ripple(level, plane, surface, random);
        }
        // where her bow cuts in: further back the faster she goes (she lifts, and runs on her step)
        double cut = Mth.lerp(Mth.clamp(speed / 24.0, 0.0, 1.0), 8.0, 1.0);
        double foam = Mth.clamp((speed - 3.0) / 7.0, 0.0, 1.0);
        double spray = Mth.clamp((speed - 9.0) / 11.0, 0.0, 1.0);
        double sheets = Mth.clamp((speed - 15.0) / 9.0, 0.0, 1.0);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = count(random, much * (4.0 * foam + 8.0 * spray + 10.0 * sheets)); i > 0; i--) {
                Vec3 at = on(plane, side * (1.7 + random.nextDouble() * 0.5), cut - random.nextDouble() * 6.0, surface);
                put(level, ParticleTypes.SPLASH, at.add(right.scale(side * random.nextDouble() * 1.5 * (1.0 + sheets))).add(0.0, random.nextDouble() * (0.4 + sheets), 0.0),
                        Vec3.ZERO);
            }
            for (int i = count(random, much * (0.8 * foam + 1.6 * spray + 3.5 * sheets)); i > 0; i--) {
                Vec3 at = on(plane, side * 2.0, cut - random.nextDouble() * 5.0, surface);
                double out = 0.06 + 0.22 * spray + 0.2 * sheets * random.nextDouble();
                put(level, ParticleTypes.CLOUD, at, right.scale(side * out).add(carried.scale(0.45)).add(0.0, 0.03 + 0.16 * spray * random.nextDouble() + 0.1 * sheets, 0.0));
            }
            // her floats
            for (int i = count(random, much * (3.0 * foam + 5.0 * spray)); i > 0; i--) {
                Vec3 at = on(plane, side * 14.5 + (random.nextDouble() - 0.5) * 1.4, 3.4 - random.nextDouble() * 4.0, surface);
                put(level, ParticleTypes.SPLASH, at, Vec3.ZERO);
            }
            for (int i = count(random, much * (0.3 * foam + 0.9 * spray)); i > 0; i--) {
                Vec3 at = on(plane, side * 14.5, 1.0 - random.nextDouble() * 2.0, surface);
                put(level, ParticleTypes.CLOUD, at, right.scale((random.nextDouble() - 0.5) * 0.2).add(carried.scale(0.4)).add(0.0, 0.08 * spray, 0.0));
            }
        }
        // astern, off her step
        for (int i = count(random, much * (1.0 * foam + 2.5 * sheets)); i > 0; i--) {
            Vec3 at = on(plane, (random.nextDouble() - 0.5) * 3.0, -2.0 - random.nextDouble() * 5.0, surface);
            put(level, ParticleTypes.CLOUD, at, carried.scale(0.25).add(0.0, 0.02 + 0.1 * sheets, 0.0));
        }
    }

    private static void ripple(ClientLevel level, EmilyEntity plane, double surface, RandomSource random) {
        double side = (random.nextBoolean() ? 1 : -1) * (random.nextInt(3) == 0 ? 14.5 : 1.9);
        Vec3 at = on(plane, side, Mth.lerp(random.nextDouble(), Math.abs(side) > 5.0 ? 0.0 : -8.0, Math.abs(side) > 5.0 ? 3.5 : 8.0), surface);
        put(level, ParticleTypes.FISHING, at, new Vec3((random.nextDouble() - 0.5) * 0.06, 0.01, (random.nextDouble() - 0.5) * 0.06));
    }

    /** The V of foam spreading behind her, and the churned water down its middle. */
    private static void wake(ClientLevel level, Trail trail, double much, RandomSource random) {
        while (trail.been.size() > WAKE) {
            trail.been.removeLast();
        }
        int i = 0;
        for (double[] was : trail.been) {
            double age = ++was[6];
            if ((i++ + (int) age) % 3 != 0 || age > WAKE) {
                continue;
            }
            double strength = Mth.clamp(was[5] / 24.0, 0.05, 1.0) * (1.0 - age / WAKE);
            double wide = 1.5 + age * (0.05 + 0.004 * was[5]);
            for (int side = -1; side <= 1; side++) {
                if (random.nextDouble() < much * strength * (side == 0 ? 0.35 : 0.8)) {
                    double off = side * wide + (random.nextDouble() - 0.5) * (side == 0 ? 2.4 : 0.8);
                    put(level, side == 0 || random.nextInt(3) > 0 ? ParticleTypes.CLOUD : ParticleTypes.FISHING,
                            new Vec3(was[0] + was[3] * off, was[1] + 0.06, was[2] + was[4] * off), new Vec3(was[3] * side * 0.02, 0.003, was[4] * side * 0.02));
                }
            }
        }
        trail.been.removeIf(was -> was[6] > WAKE);
    }

    /** She comes down on the water. */
    private static void splash(ClientLevel level, EmilyEntity plane, double much, Vec3 fore, Vec3 right) {
        RandomSource random = level.random;
        double force = Mth.clamp(plane.getCurrentSpeed() / 24.0, 0.25, 1.3);
        double surface = plane.waterSurface(plane.getX(), plane.getZ(), plane.getY());
        if (Double.isNaN(surface)) {
            return;
        }
        for (int i = count(random, much * 220.0 * force); i > 0; i--) {
            int side = random.nextBoolean() ? 1 : -1;
            Vec3 at = on(plane, side * (1.8 + random.nextDouble() * 2.5), 1.0 - random.nextDouble() * 9.0, surface).add(0.0, random.nextDouble() * 1.5, 0.0);
            put(level, ParticleTypes.SPLASH, at, Vec3.ZERO);
            if (i % 4 == 0) {
                put(level, ParticleTypes.CLOUD, at, right.scale(side * (0.1 + random.nextDouble() * 0.35)).add(fore.scale(random.nextDouble() * 0.6 * force))
                        .add(0.0, random.nextDouble() * 0.45 * force, 0.0));
            }
        }
    }

    /** On the water's surface beside her: {@code side} to starboard, {@code forward} of her middle. */
    private static Vec3 on(EmilyEntity plane, double side, double forward, double surface) {
        Vec3 at = plane.at(new Vec3(side, 0.0, forward));
        return new Vec3(at.x, surface + 0.08, at.z);
    }

    private static int count(RandomSource random, double n) {
        int whole = (int) n;
        return whole + (random.nextDouble() < n - whole ? 1 : 0);
    }

    private static void put(ClientLevel level, ParticleOptions particle, Vec3 at, Vec3 going) {
        thrown++;
        // (told to show at any distance: it's thinned out by how far she is already)
        level.addAlwaysVisibleParticle(particle, true, at.x, at.y, at.z, going.x, going.y, going.z);
    }

    private EmilyEffects() {
    }
}
