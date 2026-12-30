package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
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
 *
 * <p>And how the monsters are heard from where the player is ({@link #onSound}): what's far off is heard later, his
 * footsteps deeper; anything on the other side of the water's surface dull; a roar comes before the crash of whatever's
 * falling down; and the world holds its breath as he's about to breathe out his. (Settings: "sound".)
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
        if (event.phase == TickEvent.Phase.END && !Minecraft.getInstance().isPaused()) {
            ticks = Math.max(0, ticks - 1);
            hush = Math.max(0, hush - 1);
            voice = Math.max(0, voice - 1);
        }
    }

    /** How far sound goes in a tick (blocks), what's near enough to be heard at once, and how late anything's ever heard. */
    private static final double SOUND = 17.0;
    private static final double AT_ONCE = 40.0;
    private static final int LATEST = 40;

    /** Ticks yet of the hush before a breath, and of a voice nothing's to drown. */
    private static int hush;
    private static int voice;

    /** Birds, wind, water: next to nothing of them for {@code ticks}. */
    static void hush(int ticks) {
        hush = Math.max(hush, ticks);
    }

    /** Whether it's one of these, played (a second time) as it's heard from here. */
    public static boolean altered(@Nullable SoundInstance sound) {
        return sound instanceof Altered;
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        Minecraft mc = Minecraft.getInstance();
        if (sound == null || sound instanceof TickableSoundInstance || sound instanceof Altered || mc.level == null
                || sound.isRelative() || sound.getSource() == SoundSource.MUSIC || sound.getSource() == SoundSource.RECORDS
                || sound.getSource() == SoundSource.MASTER) {
            return;
        }
        String name = sound.getLocation().getPath();
        boolean ours = sound.getLocation().getNamespace().equals(GodzillaMinusOne.MODID);
        boolean blast = name.contains("explo") || name.contains("blast") || name.contains("nuke_");
        boolean speaks = ours && (name.contains("roar") || name.contains("snarl") || name.contains("death") || name.contains("intimidation"));
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        double away = ear.distanceTo(new Vec3(sound.getX(), sound.getY(), sound.getZ()));
        float loud = volume();
        float pitch = 1.0F;
        if (ClientConfig.VOICES_FIRST.get()) {
            if (speaks) {
                voice = 60;
            } else if (voice > 0 && (!ours || blast) && (blast || sound.getSource() == SoundSource.BLOCKS || sound.getSource() == SoundSource.WEATHER)) {
                loud *= 0.45F;
            }
        }
        if (hush > 0 && !ours && (sound.getSource() == SoundSource.AMBIENT || sound.getSource() == SoundSource.WEATHER
                || sound.getSource() == SoundSource.BLOCKS || sound.getSource() == SoundSource.NEUTRAL)) {
            loud *= 0.08F;
        }
        if (ClientConfig.UNDERWATER_MUFFLING.get() && (ours || blast)) {
            boolean under = mc.gameRenderer.getMainCamera().getFluidInCamera() == FogType.WATER;
            boolean from = mc.level.getFluidState(BlockPos.containing(sound.getX(), sound.getY(), sound.getZ())).is(FluidTags.WATER);
            if (under != from) {
                loud *= 0.45F;
                pitch *= 0.8F;
            } else if (under) {
                pitch *= 0.9F;
            }
        }
        if (ours && (name.contains("step") || name.contains("tread")) && away > 48.0) {
            pitch *= (float) Mth.clampedLerp(1.0, 0.6, (away - 48.0) / 100.0);        // (from afar, only the depth of them)
        }
        // (the storm's thunder comes late as it is)
        int later = !ClientConfig.SOUND_TRAVELS.get() || !ours && !blast || name.contains("storm") || away < AT_ONCE ? 0
                : Math.min(LATEST, (int) (away / SOUND));
        if (ClientConfig.ECHOES.get() && away > 70.0 && ours && name.contains("roar")) {
            mc.getSoundManager().playDelayed(new Altered(sound, loud * 0.2F, pitch * 0.94F), later + 16 + (int) (away / 14.0) % 14);
        }
        if (later > 0) {
            mc.getSoundManager().playDelayed(new Altered(sound, loud, pitch), later);
            event.setSound(null);
        } else if (loud < 1.0F || pitch != 1.0F) {
            event.setSound(new Altered(sound, loud, pitch));
        }
    }

    /** {@code inner}, {@code k} as loud and {@code p} as high. */
    private record Altered(SoundInstance inner, float k, float p) implements SoundInstance {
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
            return inner.getPitch() * p;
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
