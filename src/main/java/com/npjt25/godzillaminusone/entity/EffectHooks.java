package com.npjt25.godzillaminusone.entity;

import net.minecraft.world.entity.Entity;

/**
 * Bridge from common entity code to client-only effect code. The client installs the real
 * implementations during client setup; on a dedicated server these stay no-ops.
 */
public final class EffectHooks {
    @FunctionalInterface
    public interface ParticleKeyframe {
        void spawn(Entity entity, String effect, String locator);
    }

    public static ParticleKeyframe particleKeyframe = (entity, effect, locator) -> {
    };

    /** Where an atomic beam (Godzilla's, {@code scale} times Minus One's size) is stopped by a block: its impact (client.particle.Fx.beamImpact). */
    @FunctionalInterface
    public interface BeamImpact {
        void spawn(double scale, net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 normal,
                   net.minecraft.world.level.block.state.BlockState block);
    }

    public static BeamImpact beamImpact = (scale, at, normal, block) -> {
    };

    /** King Ghidorah's effects on the client, each tick: his entrance's cracks and debris, his beams' sparks (client.GhidorahEffects). */
    @FunctionalInterface
    public interface Ghidorah {
        void tick(KingGhidorahEntity ghidorah);
    }

    public static Ghidorah ghidorah = ghidorah -> {
    };

    /** Ghidorah's corpse turning into King Ghidorah, on the client, each tick: its sparks, arcs, shed hide, dust (client.TransformationEffects). */
    @FunctionalInterface
    public interface Transformation {
        void tick(GhidorahEntity ghidorah);
    }

    public static Transformation transformation = ghidorah -> {
    };

    /** Ghidorah, on the client, each tick its lightning blazes: its sparks and where it strikes (client.GhidorahEffects). */
    public static Transformation ghidorahLightning = ghidorah -> {
    };

    /** Where King Ghidorah's anti-gravity beam strikes, on the client, each tick: its light, and this player's vehicle floated along in it (client.GhidorahEffects). */
    @FunctionalInterface
    public interface AntiGravity {
        void tick(AntiGravityFieldEntity field);
    }

    public static AntiGravity antiGravity = field -> {
    };

    private EffectHooks() {
    }
}
