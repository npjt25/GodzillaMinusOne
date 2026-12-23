package com.npjt25.godzillaminusone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.render.ShadowPass;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.IntimidationAudio;
import com.npjt25.godzillaminusone.network.CameraPacket;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Godzilla Minus Zero's underwater intimidation display, as each player sees and hears it.
 *
 * <p>Its timeline is the owner's recording (and the closing one after it), from the moment the server began it
 * (GodzillaMinusZeroEntity: the game time it began, synced). Here it runs on the computer's own clock from the moment
 * the recording starts playing, so his glow keeps time with what's heard, sound for sound, whatever the frame rate or
 * the server's pace. The recording plays from him as he moves (mono, positional), heard to 112 blocks, more quietly by
 * whoever isn't under water. A player who comes along after it's begun (or whose game was busy as it began) can't hear
 * it from where it's got to (Minecraft can't start a sound part of the way in): he hears it from its next quiet
 * stretch on, a part at a time, each starting when that part of it comes round (the parts are cut in its silences), and
 * his glow is where the server's display is from the moment he sees it.
 *
 * <p>His glow ({@link #glow}): his plates and eyes as loud as the recording is (IntimidationAudio's envelopes, from the
 * levels measured on it), never as loud as it's heard. The water round him lights up blue with it (its fog tinted and
 * thinned, so that the loudest of it shows his whole bulk, and he sinks back into the dark as it quietens); specks and
 * bubbles about his back glint; the loudest of it gently shakes the view of those near him. Broken off, it all fades
 * out over a second.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class IntimidationClient {
    /** One of his displays, as this player has it. */
    static final class Display {
        final int entityId;
        final int sequence;
        final boolean ending;
        /** System.nanoTime() at the start of its timeline (its recording's first moment). */
        long anchor;
        /** System.nanoTime() it began fading out (broken off; or he's gone), or 0. */
        long fadeFrom;
        /** Whether it's playing (from its start, or from a part on), and which part comes next. */
        boolean whole;
        int nextPart;
        boolean endPlayed;
        final List<Sound> sounds = new ArrayList<>();
        /** Whether the server's still got it on (seen this tick). */
        boolean live = true;

        Display(int entityId, int sequence, boolean ending) {
            this.entityId = entityId;
            this.sequence = sequence;
            this.ending = ending;
        }

        /** Seconds into its timeline now (the config's offset shifting the glow). */
        double seconds(long now) {
            return (now - this.anchor) / 1.0E9 + Config.INTIMIDATION_AV_OFFSET.get() / 1000.0;
        }

        /** How much of it is left, fading out (1: none of it faded). */
        float fade(long now) {
            if (this.fadeFrom == 0L) {
                return 1.0F;
            }
            return Mth.clamp(1.0F - (now - this.fadeFrom) / (GodzillaMinusZeroEntity.INTIMIDATION_FADE * 5.0E7F), 0.0F, 1.0F);
        }
    }

    private static final Map<Integer, Display> DISPLAYS = new HashMap<>();
    /** A soft round glow (client: drawn on his back, as bright as the water round him is lit). */
    private static final ResourceLocation HALO = GodzillaMinusOne.id("textures/effect/intimidation_glow.png");

    private IntimidationClient() {
    }

    /** The recording playing from him: follows him; fades out with the display; quieter above water. */
    static final class Sound extends AbstractTickableSoundInstance {
        private final GodzillaMinusZeroEntity godzilla;
        private final Display display;

        Sound(SoundEvent event, GodzillaMinusZeroEntity godzilla, Display display) {
            super(event, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.godzilla = godzilla;
            this.display = display;
            this.looping = false;
            this.delay = 0;
            this.pitch = 1.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
            follow();
            this.volume = loudness();
        }

        private void follow() {
            Vec3 at = back(this.godzilla);
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        private float loudness() {
            Entity viewer = Minecraft.getInstance().getCameraEntity();
            boolean under = viewer != null && GodzillaMinusZeroEntity.eyesUnderWater(viewer);
            return (float) (Config.INTIMIDATION_VOLUME.get() * (under ? 1.0 : 0.4)) * this.display.fade(System.nanoTime());
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.godzilla.isRemoved()) {
                stop();
                return;
            }
            follow();
            this.volume = loudness();
            if (this.display.fadeFrom != 0L && this.volume <= 0.0F) {
                stop();
            }
        }

        void end() {
            stop();
        }
    }

    /** The middle of his back (between his plates): where his recording comes from and the water's lit round. */
    public static Vec3 back(Entity godzilla) {
        AABB box = godzilla.getBoundingBox();
        return new Vec3((box.minX + box.maxX) / 2.0, box.maxY - box.getYsize() * 0.2, (box.minZ + box.maxZ) / 2.0);
    }

    // ------------------------------------------------------------------ keeping time

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            if (level == null) {
                stopAll();
            }
            return;
        }
        long now = System.nanoTime();
        for (Display display : DISPLAYS.values()) {
            display.live = false;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof GodzillaMinusZeroEntity godzilla && godzilla.intimidationOn()) {
                follow(level, godzilla, now);
            }
        }
        Iterator<Display> it = DISPLAYS.values().iterator();
        while (it.hasNext()) {
            Display display = it.next();
            Entity entity = level.getEntity(display.entityId);
            if (!display.live) {
                // over on the server: if it was cut short (or he's gone), its sound stops (fading); otherwise it's
                // played out, and his glow fades with its last
                if (!(entity instanceof GodzillaMinusZeroEntity) || display.seconds(now) < IntimidationAudio.seconds(display.ending) - 0.5) {
                    if (display.fadeFrom == 0L) {
                        display.fadeFrom = now;
                    }
                }
                boolean dark = display.fade(now) <= 0.0F
                        || display.seconds(now) > IntimidationAudio.seconds(display.ending) + 1.5;
                if (dark || !(entity instanceof GodzillaMinusZeroEntity)) {
                    display.sounds.forEach(Sound::end);
                    it.remove();
                }
            }
        }
    }

    private static void follow(ClientLevel level, GodzillaMinusZeroEntity godzilla, long now) {
        int sequence = godzilla.intimidationSequence();
        Display display = DISPLAYS.get(godzilla.getId());
        if (display == null || display.sequence != sequence) {
            if (display != null) {
                display.sounds.forEach(Sound::end);
            }
            display = new Display(godzilla.getId(), sequence, godzilla.intimidationEnding());
            // how far into it the server is (as this game has it): within half a second, it starts here and now, the
            // recording from its beginning; later than that, it's where the server's got to
            double late = Math.max(0.0, ((int) level.getGameTime() - godzilla.intimidationStart()) / 20.0);
            if (late <= 0.5) {
                display.anchor = now;
                display.whole = true;
                play(display, godzilla, ModSounds.MINUS_ZERO_INTIMIDATION.get());
                display.nextPart = Integer.MAX_VALUE;
            } else {
                display.anchor = now - (long) (late * 1.0E9);
                double[] parts = IntimidationAudio.main().partStarts;
                display.nextPart = 0;
                while (display.nextPart < parts.length && parts[display.nextPart] < late + 0.05) {
                    display.nextPart++;
                }
            }
            DISPLAYS.put(godzilla.getId(), display);
        }
        display.live = true;
        if (godzilla.intimidationCancelled() >= 0 && display.fadeFrom == 0L) {
            display.fadeFrom = now;
        }
        if (display.fadeFrom != 0L) {
            return;
        }
        double t = (now - display.anchor) / 1.0E9;
        double[] parts = IntimidationAudio.main().partStarts;
        if (!display.whole && display.nextPart < parts.length && t >= parts[display.nextPart] - 0.025) {
            // the next part of it, on cue (and the parts after it, each on its own cue)
            play(display, godzilla, ModSounds.MINUS_ZERO_INTIMIDATION_PARTS.get(display.nextPart).get());
            display.nextPart++;
        }
        if (display.ending && !display.endPlayed && t >= IntimidationAudio.main().seconds - 0.025
                && t < IntimidationAudio.main().seconds + 0.5) {
            display.endPlayed = true;
            play(display, godzilla, ModSounds.MINUS_ZERO_INTIMIDATION_END.get());
        }
        effects(level, godzilla, display, now);
    }

    private static void play(Display display, GodzillaMinusZeroEntity godzilla, SoundEvent event) {
        Sound sound = new Sound(event, godzilla, display);
        display.sounds.add(sound);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    private static void stopAll() {
        for (Display display : DISPLAYS.values()) {
            display.sounds.forEach(Sound::end);
        }
        DISPLAYS.clear();
    }

    // ------------------------------------------------------------------ his glow

    /**
     * How brightly he glows now: {his plates, his eyes, the water round him}, each 0 to 1 (the config's intensities
     * applied to the first two), or null with no display of his on (or his glow turned off).
     */
    @Nullable
    public static float[] glow(Entity godzilla) {
        Display display = DISPLAYS.get(godzilla.getId());
        if (display == null || !Config.INTIMIDATION_GLOW.get()) {
            return null;
        }
        long now = System.nanoTime();
        double t = display.seconds(now);
        float fade = display.fade(now);
        float dorsal = IntimidationAudio.dorsal(display.ending).at(t) * fade;
        float eyes = IntimidationAudio.eyes(display.ending).at(t) * fade;
        float ambient = IntimidationAudio.ambient(display.ending).at(t) * fade;
        return new float[] {dorsal * Config.INTIMIDATION_GLOW_INTENSITY.get().floatValue(),
                eyes * Config.INTIMIDATION_EYE_INTENSITY.get().floatValue(), ambient};
    }

    /** The brightest the water's lit round any display near the camera, weighed by how near (0 to 1), and its colour. */
    private static float nearGlow(Vec3 camera, float[] colour) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || DISPLAYS.isEmpty() || !Config.INTIMIDATION_GLOW.get()) {
            return 0.0F;
        }
        float best = 0.0F;
        float radius = Config.INTIMIDATION_GLOW_RADIUS.get();
        for (Display display : DISPLAYS.values()) {
            Entity entity = mc.level.getEntity(display.entityId);
            if (entity == null) {
                continue;
            }
            float[] g = glow(entity);
            if (g == null) {
                continue;
            }
            double d = camera.distanceTo(back(entity));
            float near = (float) Mth.clamp(1.0 - (d - radius * 1.5) / 100.0, 0.0, 1.0);
            float lit = g[2] * near;
            if (lit > best) {
                best = lit;
                float[] c = IntimidationAudio.colour(g[2]);
                System.arraycopy(c, 0, colour, 0, 3);
            }
        }
        return best;
    }

    /** Under water near him, the water itself lit: its colour tinted towards his glow (and darker between). */
    @SubscribeEvent
    public static void onFogColour(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.WATER || DISPLAYS.isEmpty()) {
            return;
        }
        float[] colour = new float[3];
        float lit = nearGlow(event.getCamera().getPosition(), colour);
        // (the deep dark of the water round him while it's quiet: a little darker than it was)
        float dark = 0.25F * nearPresence(event.getCamera().getPosition());
        float r = event.getRed() * (1.0F - dark);
        float g = event.getGreen() * (1.0F - dark);
        float b = event.getBlue() * (1.0F - dark);
        float mix = 0.7F * lit;
        event.setRed(r + (colour[0] - r) * mix);
        event.setGreen(g + (colour[1] - g) * mix);
        event.setBlue(b + (colour[2] - b) * mix);
    }

    /** ...and thinned, so that the loudest of it shows his whole bulk out in the murk. */
    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.WATER || DISPLAYS.isEmpty()) {
            return;
        }
        float lit = nearGlow(event.getCamera().getPosition(), new float[3]);
        if (lit <= 0.01F) {
            return;
        }
        event.setFarPlaneDistance(event.getFarPlaneDistance() * (1.0F + 0.9F * lit));
        event.setCanceled(true);
    }

    /** How near the camera is to a display (0 to 1), whatever its glow. */
    private static float nearPresence(Vec3 camera) {
        Minecraft mc = Minecraft.getInstance();
        float best = 0.0F;
        for (Display display : DISPLAYS.values()) {
            Entity entity = mc.level == null ? null : mc.level.getEntity(display.entityId);
            if (entity != null) {
                double d = camera.distanceTo(back(entity));
                best = Math.max(best, (float) Mth.clamp(1.0 - (d - 40.0) / 80.0, 0.0, 1.0) * display.fade(System.nanoTime()));
            }
        }
        return best;
    }

    /** The glow on his back: a soft halo, as wide as the config's radius, as bright as the water round him is lit. */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || DISPLAYS.isEmpty() || ShadowPass.is(event)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.eyes(HALO);
        boolean drew = false;
        for (Display display : DISPLAYS.values()) {
            Entity entity = mc.level.getEntity(display.entityId);
            float[] g = entity == null ? null : glow(entity);
            if (g == null || g[2] <= 0.01F) {
                continue;
            }
            float radius = Config.INTIMIDATION_GLOW_RADIUS.get() * (0.6F + 0.4F * g[2]);
            if (radius <= 0.0F) {
                continue;
            }
            float[] c = IntimidationAudio.colour(g[2]);
            float k = 0.55F * g[2];
            Vec3 at = back(entity);
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            pose.mulPose(camera.rotation());
            Matrix4f m = pose.last().pose();
            VertexConsumer v = buffers.getBuffer(type);
            quad(v, m, radius, c[0] * k, c[1] * k, c[2] * k);
            pose.popPose();
            drew = true;
        }
        if (drew) {
            buffers.endBatch(type);
        }
    }

    private static void quad(VertexConsumer v, Matrix4f m, float r, float red, float green, float blue) {
        // (wound as the game's particles are: facing the camera)
        vertex(v, m, -r, -r, red, green, blue, 1.0F, 1.0F);
        vertex(v, m, -r, r, red, green, blue, 1.0F, 0.0F);
        vertex(v, m, r, r, red, green, blue, 0.0F, 0.0F);
        vertex(v, m, r, -r, red, green, blue, 0.0F, 1.0F);
    }

    private static void vertex(VertexConsumer v, Matrix4f m, float x, float y, float r, float g, float b, float u, float w) {
        v.vertex(m, x, y, 0.0F).color(r, g, b, 1.0F).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(0.0F, 0.0F, 1.0F).endVertex();
    }

    // ------------------------------------------------------------------ specks, bubbles and a shaking view

    private static void effects(ClientLevel level, GodzillaMinusZeroEntity godzilla, Display display, long now) {
        Minecraft mc = Minecraft.getInstance();
        Entity viewer = mc.getCameraEntity();
        if (viewer == null) {
            return;
        }
        double t = display.seconds(now);
        Vec3 at = back(godzilla);
        double d = viewer.position().distanceTo(at);
        float[] g = glow(godzilla);
        if (g != null && Config.INTIMIDATION_PARTICLES.get() && d < 128.0) {
            ParticleStatus status = mc.options.particles().get();
            float density = status == ParticleStatus.ALL ? 1.0F : status == ParticleStatus.DECREASED ? 0.45F : 0.12F;
            float lit = Math.max(g[0], g[2]);
            int n = (int) (lit * 5.0F * density + level.random.nextFloat());
            RandomSource random = level.random;
            double spread = 10.0 * godzilla.bodyScale();
            for (int i = 0; i < n; i++) {
                double x = at.x + (random.nextDouble() - 0.5) * spread * 2.0;
                double y = at.y + (random.nextDouble() - 0.7) * spread;
                double z = at.z + (random.nextDouble() - 0.5) * spread * 2.0;
                if (!level.getFluidState(net.minecraft.core.BlockPos.containing(x, y, z)).isEmpty()) {
                    level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.BUBBLE : ParticleTypes.GLOW, x, y, z,
                            0.0, 0.02 + random.nextDouble() * 0.03, 0.0);
                }
            }
            if (random.nextFloat() < 0.3F * density) {
                // the murk about him: sediment hanging in the water, seen as he lights it
                level.addParticle(ParticleTypes.UNDERWATER, at.x + (random.nextDouble() - 0.5) * spread * 3.0,
                        at.y + (random.nextDouble() - 0.5) * spread, at.z + (random.nextDouble() - 0.5) * spread * 3.0, 0.0, 0.0, 0.0);
            }
        }
        if (Config.INTIMIDATION_SHAKE.get() && display.fadeFrom == 0L) {
            float db = IntimidationAudio.levelAt(t, display.ending);
            float threshold = Config.INTIMIDATION_SHAKE_DB.get().floatValue();
            if (db > threshold) {
                float near = d < 15.0 ? 1.0F : d < 30.0 ? 0.7F : d < 50.0 ? 0.4F : d < 80.0 ? 0.18F : d < 100.0 ? 0.05F : 0.0F;
                float strength = (db - threshold) / Math.max(0.5F, -threshold) * near * Config.INTIMIDATION_SHAKE_INTENSITY.get().floatValue();
                if (strength > 0.005F) {
                    ClientFx.handle(CameraPacket.shake(strength, 0.2F));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the readout

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        if (!Config.INTIMIDATION_DEBUG.get() || DISPLAYS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int y = 4;
        long now = System.nanoTime();
        for (Display display : DISPLAYS.values()) {
            Entity entity = mc.level == null ? null : mc.level.getEntity(display.entityId);
            if (entity == null) {
                continue;
            }
            double t = display.seconds(now);
            float db = IntimidationAudio.levelAt(t, display.ending);
            float[] g = glow(entity);
            String state = display.fadeFrom != 0L ? "fading out" : display.live ? (display.whole ? "on" : "on (joined late)") : "over";
            String[] lines = {
                    String.format("Intimidation #%d: %s", display.sequence, state),
                    String.format("time %.2f s  level %.1f dBFS  target %.2f", t, db, IntimidationAudio.brightness(db)),
                    g == null ? "glow off" : String.format("plates %.2f  eyes %.2f  water %.2f", g[0], g[1], g[2]),
            };
            for (String line : lines) {
                event.getGuiGraphics().drawString(mc.font, line, 4, y, 0x9FE8FF);
                y += 10;
            }
            y += 4;
        }
    }

    /** For the harness: how far into the display of {@code godzilla} this player is (seconds), or NaN. */
    public static double secondsInto(Entity godzilla) {
        Display display = DISPLAYS.get(godzilla.getId());
        return display == null ? Double.NaN : display.seconds(System.nanoTime());
    }

    /** For the harness: how many of the display's sounds this player has had played (the recording, its parts, the end). */
    public static int soundsPlayed(Entity godzilla) {
        Display display = DISPLAYS.get(godzilla.getId());
        return display == null ? 0 : display.sounds.size();
    }

    /** For the harness: the sounds it's played (the recording, its parts, the end), to see they've stopped once it's over. */
    public static List<SoundInstance> sounds(Entity godzilla) {
        Display display = DISPLAYS.get(godzilla.getId());
        return display == null ? List.of() : new ArrayList<>(display.sounds);
    }

    /** For the harness: how many of its sounds are still playing (on any of his displays this player has). */
    public static int soundsPlaying(Entity godzilla) {
        Display display = DISPLAYS.get(godzilla.getId());
        if (display == null) {
            return 0;
        }
        int n = 0;
        for (Sound sound : display.sounds) {
            if (Minecraft.getInstance().getSoundManager().isActive(sound)) {
                n++;
            }
        }
        return n;
    }
}
