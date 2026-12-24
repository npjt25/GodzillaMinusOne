package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The Takao's engines, the sea along her and her gun houses' machinery, client side: loops that go where she goes, each
 * started once when it's first heard and let go once it's faded out, never one on top of itself. (Her guns, her horn, her
 * engines starting and stopping and what's done to her are played by the server; the echo of her guns comes back from here.)
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TakaoSounds {
    private static final double HEARD_WITHIN = 200.0;
    private static final Map<Integer, Map<Kind, Loop>> LOOPS = new HashMap<>();
    /** How fast each ship's turrets are being trained and their barrels raised (degrees a tick, the most of the five). */
    private static final Map<Integer, float[]> WORKING = new HashMap<>();

    enum Kind {
        IDLE(ModSounds.TAKAO_ENGINE_IDLE::get, 3.0F),
        CRUISE(ModSounds.TAKAO_ENGINE_CRUISE::get, 4.5F),
        FULL(ModSounds.TAKAO_ENGINE_FULL::get, 6.0F),
        WAKE(ModSounds.TAKAO_WATER_WAKE::get, 3.5F),
        TRAINING(ModSounds.TAKAO_TURRET_ROTATION::get, 3.0F),
        RAISING(ModSounds.TAKAO_CANNON_ELEVATION::get, 2.0F);

        final Supplier<SoundEvent> sound;
        /** (Over 1, it carries further, not louder: 16 blocks for each.) */
        final float carries;

        Kind(Supplier<SoundEvent> sound, float carries) {
            this.sound = sound;
            this.carries = carries;
        }

        /** How loud it should be now (0 to 1). */
        float level(TakaoEntity ship) {
            if (ship.isDoomed() || ship.isBlownApart()) {
                return 0.0F;
            }
            float steam = ship.haveEnginesFailed() ? 0.0F : ship.getSteam();
            float power = (float) Math.max(Math.abs(ship.getSpeed()) / 16.0, steam * Math.abs(ship.getThrottle().share) * (ship.areEnginesOn() ? 1.0 : 0.0));
            float busy = ramp(power, 0.08F, 0.35F);
            float hard = ramp(power, 0.6F, 0.95F);
            float[] working = WORKING.getOrDefault(ship.getId(), STILL);
            return switch (this) {
                case IDLE -> steam * (1.0F - busy) * 0.55F;
                case CRUISE -> steam * busy * (1.0F - hard) * 0.75F;
                case FULL -> steam * hard;
                case WAKE -> ramp((float) Math.abs(ship.getSpeed()), 0.8F, 14.0F) * 0.8F;
                case TRAINING -> ramp(working[0], 0.03F, 0.6F) * 0.8F;
                case RAISING -> ramp(working[1], 0.03F, 0.4F) * 0.6F;
            };
        }

        float pitch(TakaoEntity ship) {
            float speed = (float) Mth.clamp(Math.abs(ship.getSpeed()) / 16.0, 0.0, 1.1);
            return switch (this) {
                case IDLE -> 0.5F;
                case CRUISE -> 0.55F + 0.12F * speed;
                case FULL -> 0.6F + 0.12F * speed;
                case WAKE -> 0.7F + 0.3F * speed;
                case TRAINING -> 0.55F;
                case RAISING -> 0.8F;
            };
        }
    }

    private static final float[] STILL = {0.0F, 0.0F};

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
            WORKING.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        LOOPS.values().forEach(loops -> loops.values().removeIf(Loop::isStopped));
        LOOPS.values().removeIf(Map::isEmpty);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof TakaoEntity ship)) {
                continue;
            }
            float training = 0.0F;
            float raising = 0.0F;
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                training = Math.max(training, Math.abs(Mth.wrapDegrees(ship.getTurretYaw(i, 1.0F) - ship.getTurretYaw(i, 0.0F))));
                raising = Math.max(raising, Math.abs(ship.getTurretPitch(i, 1.0F) - ship.getTurretPitch(i, 0.0F)));
            }
            WORKING.put(ship.getId(), new float[] {training, raising});
            if (ClientConfig.TAKAO_VOLUME.get() <= 0.0 || nearest(ship).distanceToSqr(ear()) > HEARD_WITHIN * HEARD_WITHIN) {
                continue;
            }
            for (Kind kind : Kind.values()) {
                if (kind.level(ship) > 0.01F && !playing(ship, kind)) {
                    Loop loop = new Loop(ship, kind);
                    LOOPS.computeIfAbsent(ship.getId(), id -> new EnumMap<>(Kind.class)).put(kind, loop);
                    mc.getSoundManager().play(loop);
                }
            }
        }
    }

    private static Vec3 ear() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /** The nearest of her to whoever's listening (she's 204 blocks long: the sea's heard all along her). */
    private static Vec3 nearest(TakaoEntity ship) {
        TakaoPose pose = ship.pose();
        double forward = pose.on(ear()).z;
        return pose.at(0.0, 3.0, Mth.clamp(forward, -TakaoShape.HALF, TakaoShape.HALF));
    }

    private static boolean playing(TakaoEntity ship, Kind kind) {
        Map<Kind, Loop> loops = LOOPS.get(ship.getId());
        Loop loop = loops == null ? null : loops.get(kind);
        return loop != null && loop.ship == ship && !loop.isStopped();
    }

    /** How many of her loops are playing (for the in-game checks: never more than one of each). */
    public static int playing(TakaoEntity ship) {
        int n = 0;
        for (Kind kind : Kind.values()) {
            n += playing(ship, kind) ? 1 : 0;
        }
        return n;
    }

    /** Her guns' report coming back off the clouds and the coast, a while after ({@code at}: where they fired). */
    static void echo(Vec3 at) {
        double away = at.distanceTo(ear());
        if (ClientConfig.TAKAO_VOLUME.get() <= 0.0 || away > 420.0) {
            return;
        }
        int wait = 16 + (int) (away / 12.0);
        ClientFx.addEmitter(wait + 15, tick -> {
            if (tick == wait || tick == wait + 14) {
                boolean second = tick != wait;
                Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ModSounds.TAKAO_CANNON_FIRE.get(), SoundSource.NEUTRAL,
                        second ? 0.12F : 0.24F, second ? 0.5F : 0.56F, SoundInstance.createUnseededRandom(), ear().x, ear().y + 6.0, ear().z));
            }
        });
    }

    static final class Loop extends AbstractTickableSoundInstance {
        private final TakaoEntity ship;
        private final Kind kind;
        private float level;

        Loop(TakaoEntity ship, Kind kind) {
            super(kind.sound.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.ship = ship;
            this.kind = kind;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = kind.pitch(ship);
            follow();
        }

        private void follow() {
            Vec3 at = this.kind == Kind.WAKE || this.kind.ordinal() >= Kind.TRAINING.ordinal() ? nearest(this.ship)
                    : this.ship.pose().at(0.0, 9.0, Mth.clamp(this.ship.pose().on(ear()).z, -40.0, 4.0));
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.ship.isRemoved()) {
                stop();
                return;
            }
            follow();
            float wanted = this.kind.level(this.ship);
            this.level += Mth.clamp(wanted - this.level, -0.05F, 0.05F);
            if (this.level <= 0.005F && wanted <= 0.01F) {
                stop();
                return;
            }
            this.volume = this.level * this.kind.carries * ClientConfig.TAKAO_VOLUME.get().floatValue();
            this.pitch += (this.kind.pitch(this.ship) - this.pitch) * 0.1F;
        }
    }

    private TakaoSounds() {
    }
}
