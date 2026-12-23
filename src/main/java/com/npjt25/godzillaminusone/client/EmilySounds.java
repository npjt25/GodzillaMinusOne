package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.EmilyEntity;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The Emily's engines, spray and wind, client side: six loops that follow her, each started once when it's first heard
 * and let go once it's faded out, never one on top of itself. They cross over as her propellers speed up: idling, gaining
 * speed, at full power, and the drone of flight; louder with the throttle, higher with the rpm. (Her engines starting and
 * stopping, and her coming down on the water, are played by the server: EmilyEntity.)
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EmilySounds {
    private static final double HEARD_WITHIN = 160.0;
    private static final Map<Integer, Map<Kind, Loop>> LOOPS = new HashMap<>();

    /** Each loop: its sound, and the rpm (or the speed) it was made at, at which its pitch is 1. */
    enum Kind {
        IDLE(ModSounds.EMILY_IDLE::get, 360.0F),
        ACCELERATION(ModSounds.EMILY_ACCELERATION::get, 620.0F),
        TAKEOFF(ModSounds.EMILY_TAKEOFF::get, 820.0F),
        FLIGHT(ModSounds.EMILY_FLIGHT::get, 880.0F),
        SPRAY(ModSounds.EMILY_WATER_SPLASH::get, 0.0F),
        WIND(ModSounds.EMILY_WIND::get, 0.0F);

        final Supplier<SoundEvent> sound;
        final float madeAt;

        Kind(Supplier<SoundEvent> sound, float madeAt) {
            this.sound = sound;
            this.madeAt = madeAt;
        }

        /** How loud it should be now (0 to 1). */
        float level(EmilyEntity plane) {
            float rpm = plane.getDrawnRPM();
            float speed = plane.getCurrentSpeed();
            float power = 0.6F + 0.4F * plane.getThrottle();
            float up = plane.isAirborne() && !plane.isTakingOff() ? 1.0F : 0.0F;
            float busy = ramp(rpm, 420.0F, 620.0F);
            float hard = ramp(rpm, 640.0F, 800.0F);
            return switch (this) {
                case IDLE -> ramp(rpm, 0.0F, 250.0F) * (1.0F - busy) * 0.6F;
                case ACCELERATION -> busy * (1.0F - hard) * power * 0.85F;
                case TAKEOFF -> hard * (1.0F - up) * power;
                case FLIGHT -> hard * up * power * 0.8F;
                case SPRAY -> plane.isOnWater() ? ramp(speed, 3.0F, 22.0F) * 0.55F : 0.0F;
                case WIND -> plane.isAirborne() ? ramp(speed, 18.0F, 48.0F) * 0.5F : 0.0F;
            };
        }

        float pitch(EmilyEntity plane) {
            return this.madeAt > 0.0F ? Mth.clamp(plane.getDrawnRPM() / this.madeAt, 0.6F, 1.5F)
                    : 0.85F + 0.3F * ramp(plane.getCurrentSpeed(), 4.0F, 48.0F);
        }
    }

    static float ramp(float x, float from, float to) {
        float t = Mth.clamp((x - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            LOOPS.clear();
            return;
        }
        LOOPS.values().forEach(loops -> loops.values().removeIf(Loop::isStopped));
        LOOPS.values().removeIf(Map::isEmpty);
        if (ClientConfig.EMILY_ENGINE_VOLUME.get() <= 0.0) {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof EmilyEntity plane && plane.distanceToSqr(mc.player) < HEARD_WITHIN * HEARD_WITHIN) {
                for (Kind kind : Kind.values()) {
                    if (kind.level(plane) > 0.01F && !playing(plane, kind)) {
                        Loop loop = new Loop(plane, kind);
                        LOOPS.computeIfAbsent(plane.getId(), id -> new EnumMap<>(Kind.class)).put(kind, loop);
                        mc.getSoundManager().play(loop);
                    }
                }
            }
        }
    }

    private static boolean playing(EmilyEntity plane, Kind kind) {
        Map<Kind, Loop> loops = LOOPS.get(plane.getId());
        Loop loop = loops == null ? null : loops.get(kind);
        return loop != null && loop.plane == plane && !loop.isStopped();
    }

    /** How many of her loops are playing (for the in-game checks: never more than one of each). */
    public static int playing(EmilyEntity plane) {
        int n = 0;
        for (Kind kind : Kind.values()) {
            n += playing(plane, kind) ? 1 : 0;
        }
        return n;
    }

    static final class Loop extends AbstractTickableSoundInstance {
        /** (Over 1, it carries further: it's a big plane.) */
        private static final float LOUDEST = 1.5F;
        private final EmilyEntity plane;
        private final Kind kind;
        private float level;

        Loop(EmilyEntity plane, Kind kind) {
            super(kind.sound.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.plane = plane;
            this.kind = kind;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = kind.pitch(plane);
            follow();
        }

        private void follow() {
            this.x = this.plane.getX();
            this.y = this.plane.getY() + 4.0;
            this.z = this.plane.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.plane.isRemoved()) {
                stop();
                return;
            }
            follow();
            float wanted = this.kind.level(this.plane);
            this.level += Mth.clamp(wanted - this.level, -0.05F, 0.05F);
            if (this.level <= 0.005F && wanted <= 0.01F) {
                stop();
                return;
            }
            this.volume = this.level * LOUDEST * ClientConfig.EMILY_ENGINE_VOLUME.get().floatValue();
            this.pitch += (this.kind.pitch(this.plane) - this.pitch) * 0.2F;
        }
    }

    private EmilySounds() {
    }
}
