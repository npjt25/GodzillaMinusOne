package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * A player's ears ringing after something enormous went off near them (Ghidorah's meteor striking the ground, or
 * waking inside it): for a few seconds the world's sounds start out muffled, quiet, and come back as it wears off.
 * Music, the menus' sounds and sounds that follow their source about (a boat's motor, his intimidation) are left alone.
 * The server says when (FxPacket.METEOR, a = 1).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ClientMuffle {
    /** How quiet the world goes at first. */
    private static final float DEEPEST = 0.2F;

    private static int ticks;
    private static int total;

    private ClientMuffle() {
    }

    /** Muffles the world's sounds for {@code seconds} (unless they're muffled for longer already). */
    public static void ring(float seconds) {
        int t = Math.round(Math.min(seconds, 10.0F) * 20.0F);
        if (t > ticks) {
            ticks = total = t;
        }
    }

    /** How loud the world's sounds are now: 1 not muffled. */
    public static float volume() {
        if (ticks <= 0 || total <= 0) {
            return 1.0F;
        }
        float left = (float) ticks / total;
        // (it holds at its quietest for the first part, then comes back)
        float k = Math.min(1.0F, left / 0.6F);
        return 1.0F - (1.0F - DEEPEST) * k;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ticks > 0 && !Minecraft.getInstance().isPaused()) {
            ticks--;
        }
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (ticks <= 0 || sound == null || sound instanceof TickableSoundInstance || sound instanceof Muffled
                || sound.isRelative() || sound.getSource() == SoundSource.MUSIC || sound.getSource() == SoundSource.RECORDS
                || sound.getSource() == SoundSource.MASTER) {
            return;
        }
        event.setSound(new Muffled(sound, volume()));
    }

    /** {@code inner}, {@code k} as loud. */
    private record Muffled(SoundInstance inner, float k) implements SoundInstance {
        @Override
        public ResourceLocation getLocation() {
            return inner.getLocation();
        }

        @Override
        @Nullable
        public WeighedSoundEvents resolve(SoundManager manager) {
            return inner.resolve(manager);
        }

        @Override
        public Sound getSound() {
            return inner.getSound();
        }

        @Override
        public SoundSource getSource() {
            return inner.getSource();
        }

        @Override
        public boolean isLooping() {
            return inner.isLooping();
        }

        @Override
        public boolean isRelative() {
            return inner.isRelative();
        }

        @Override
        public int getDelay() {
            return inner.getDelay();
        }

        @Override
        public float getVolume() {
            return inner.getVolume() * k;
        }

        @Override
        public float getPitch() {
            return inner.getPitch();
        }

        @Override
        public double getX() {
            return inner.getX();
        }

        @Override
        public double getY() {
            return inner.getY();
        }

        @Override
        public double getZ() {
            return inner.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return inner.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return inner.canStartSilent();
        }

        @Override
        public boolean canPlaySound() {
            return inner.canPlaySound();
        }
    }
}
