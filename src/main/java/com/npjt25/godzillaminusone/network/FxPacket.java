package com.npjt25.godzillaminusone.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Tells clients to play one of the add-on's big particle effects (see client.particle.Fx). */
public record FxPacket(Type type, Vec3 pos, float a, float b) {
    public enum Type {
        /** goji:mind_explosion + goji:mine_shockwave. */
        MINE_BLAST,
        /**
         * An atomic blast at ground zero (Godzilla's atomic breath landing, or a nuclear bomb): its flash, fireball, dust
         * wave and mushroom cloud (client.render.NuclearCloud, one per packet) and sparks. a = yaw, b = 1 on the ground.
         */
        ATOMIC_BLAST,
        /** gojira:black_rain around pos. a = radius (less than nothing, after a Godzilla's breath), b = seconds. */
        BLACK_RAIN,
        /** Stomp / tail impact ring and dust. a = size. */
        STOMP,
        /** One round from the Shinsei Maru's machine gun: pos = its muzzle, a = yaw, b = pitch. */
        BOAT_GUN,
        /** A tank's shell bursting, or a tank blowing up: a ball of fire, then little puffs of smoke. a = size. */
        TANK_BLAST,
        /**
         * Where his atomic breath's beam tears up the ground (entity.BreathTrench): a flash of its light, dust, smoke
         * and debris of what's there (b = 1: over water, it boils and steams). a = the trench's half width.
         */
        TRENCH,
        /**
         * The signs of a monster near (encounter.KaijuEncounterManager) round a player at pos: a = 0, dust, grit and
         * leaves shaken loose round them; a = 1, the water rippling and bubbling round them. b = how near he is (0-1).
         */
        SIGNS,
        /**
         * Ghidorah's meteor (entity.GhidorahMeteor): a = 0, it strikes the ground at pos, b = its half width (a flash,
         * a ring of dust rolling out, rock and earth thrown up, smoke); a = 1, this player's ears ringing from it for b
         * seconds (the world's sounds muffled, client.ClientMuffle).
         */
        METEOR,
        /** One of the Takao's shells bursting (client.TakaoEffects). a = size, b = 1: on one of the monsters. */
        TAKAO_SHELL_HIT,
        /** One of them going into the water: a tall column of it thrown up. a = size. */
        TAKAO_SPLASH,
        /** A blow landing on her hull: sparks, splinters, smoke. a = size. */
        TAKAO_HULL_HIT,
        /** Dust hanging where a building's come down (entity.Collapse). a = size, b = what it was made of (Collapse.Material). */
        DUST
    }

    public FxPacket(Type type, Vec3 pos) {
        this(type, pos, 0.0F, 0.0F);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(type);
        buf.writeDouble(pos.x);
        buf.writeDouble(pos.y);
        buf.writeDouble(pos.z);
        buf.writeFloat(a);
        buf.writeFloat(b);
    }

    public static FxPacket decode(FriendlyByteBuf buf) {
        return new FxPacket(buf.readEnum(Type.class), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat(), buf.readFloat());
    }

    public static void handle(FxPacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.npjt25.godzillaminusone.client.ClientFx.handle(msg));
    }
}
