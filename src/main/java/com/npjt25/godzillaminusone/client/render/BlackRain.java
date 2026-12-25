package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.ClientFx;
import com.npjt25.godzillaminusone.client.StormClient;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import com.npjt25.godzillaminusone.storm.StormShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Black rain round whoever's looking, as thick as {@link ClientFx#blackRain} has it: soft streaks of it, thin and close together, at every depth
 * from arm's length out; further off, veils of it hanging and falling one behind the next, till it closes in; and the air gone grey with
 * it. Every drop has its own place in the world and falls by the clock: walking through it doesn't drag it along. None of it's under a roof.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class BlackRain {
    private static final ResourceLocation STREAKS = GodzillaMinusOne.id("textures/effect/black_rain_streaks.png");
    private static final ResourceLocation VEIL = GodzillaMinusOne.id("textures/effect/black_rain_veil.png");
    /** The drops nearby: how many, in a box how wide and how high, over and over. */
    private static final int DROPS = 5200;
    private static final double WIDE = 36.0;
    private static final double HIGH = 26.0;
    private static final int VEILS = 130;
    private static final double VEILS_WIDE = 170.0;
    private static final double VEILS_HIGH = 64.0;
    /** How it leans as it falls: blocks along for each block down. */
    private static final double LEAN_X = 0.11;
    private static final double LEAN_Z = 0.04;

    private static int drawn;

    @javax.annotation.Nullable
    private static net.minecraft.client.renderer.ShaderInstance soft;

    /** Its own, that leaves its faintest edges in; the game's if that couldn't be had, or a shader pack puts its own in the place of the game's. */
    @javax.annotation.Nullable
    private static net.minecraft.client.renderer.ShaderInstance shader() {
        return soft == null || SearchlightRenderer.ShaderPacks.inUse() ? GameRenderer.getPositionTexColorShader() : soft;
    }

    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Shader {
        @SubscribeEvent
        public static void onRegister(net.minecraftforge.client.event.RegisterShadersEvent event) {
            soft = null;
            try {
                event.registerShader(new net.minecraft.client.renderer.ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("black_rain"),
                        DefaultVertexFormat.POSITION_TEX_COLOR), it -> soft = it);
            } catch (java.io.IOException e) {
                GodzillaMinusOne.LOGGER.error("No soft black rain", e);
            }
        }

        private Shader() {
        }
    }

    /** How many streaks and veils were in the last frame (the in-game checks). */
    public static int drawn() {
        return drawn;
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ShadowPass.is(event)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float pt = event.getPartialTick();
        float how = ClientFx.blackRain(pt);
        drawn = 0;
        if (level == null || how <= 0.004F) {
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        org.joml.Vector3f look = event.getCamera().getLookVector();
        double seconds = ScriptClock.now(level, pt) / 20.0;
        float day = StormClient.bright(level, pt);
        double most = mc.options.particles().get() == ParticleStatus.MINIMAL ? 0.4 : mc.options.particles().get() == ParticleStatus.DECREASED ? 0.7 : 1.0;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Matrix4f at = pose.last().pose();

        VertexConsumer veils = buffers.getBuffer(Types.VEILS);
        for (int i = 0; i < VEILS * most; i++) {
            double fall = seconds * (9.0 + 3.0 * n(i, 1));
            double x = around(n(i, 2) * VEILS_WIDE + LEAN_X * fall, eye.x, VEILS_WIDE);
            double y = around(n(i, 3) * VEILS_HIGH - fall, eye.y + 6.0, VEILS_HIGH);
            double z = around(n(i, 4) * VEILS_WIDE + LEAN_Z * fall, eye.z, VEILS_WIDE);
            double dx = x - eye.x;
            double dy = y - eye.y;
            double dz = z - eye.z;
            double far = Math.hypot(dx, dz);
            if (far < 12.0 || dx * look.x() + dy * look.y() + dz * look.z() < -24.0 || y < roof(level, x, z) - 14.0) {
                continue;
            }
            float a = how * 0.17F * fade(far, 12.0, 30.0, 62.0, 84.0) * (float) ends(y - eye.y - 6.0, VEILS_HIGH, 16.0);
            streak(veils, at, dx, dy, dz, 26.0 + 18.0 * n(i, 5), 30.0 + 14.0 * n(i, 6), 0.0F, 1.0F, shade(0.105F + 0.04F * (float) n(i, 7), day), a);
        }
        buffers.endBatch(Types.VEILS);

        VertexConsumer drops = buffers.getBuffer(Types.STREAKS);
        for (int i = 0; i < DROPS * most * Math.min(1.0F, 0.25F + how); i++) {
            double fall = seconds * (17.0 + 7.0 * n(i, 11));
            double x = around(n(i, 12) * WIDE + LEAN_X * fall, eye.x, WIDE);
            double y = around(n(i, 13) * HIGH - fall, eye.y + 4.0, HIGH);
            double z = around(n(i, 14) * WIDE + LEAN_Z * fall, eye.z, WIDE);
            double dx = x - eye.x;
            double dy = y - eye.y;
            double dz = z - eye.z;
            double far = Math.hypot(dx, dz);
            if (far < 0.7 || dx * look.x() + dy * look.y() + dz * look.z() < -1.5 || y < roof(level, x, z) + 0.3) {
                continue;
            }
            float a = how * 0.46F * fade(far, 0.7, 2.5, 10.0, 18.0) * (float) ends(y - eye.y - 4.0, HIGH, 4.0);
            float u = (int) (n(i, 15) * 4.0) * 0.25F;
            streak(drops, at, dx, dy, dz, 0.04 + 0.04 * n(i, 16) + 0.004 * far, 0.9 + 0.9 * n(i, 17), u, u + 0.25F, shade(0.05F + 0.05F * (float) n(i, 18), day), a);
        }
        buffers.endBatch(Types.STREAKS);
    }

    /** The air's thicker and greyer with it. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOW, receiveCanceled = true)
    public static void onFog(ViewportEvent.RenderFog event) {
        float how = outside(event) * ClientFx.blackRain((float) event.getPartialTick());
        if (how > 0.0F && event.getMode() == net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN) {
            event.setFarPlaneDistance(Mth.lerp(how, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 170.0F)));
            event.setNearPlaneDistance(Mth.lerp(how, event.getNearPlaneDistance(), Math.min(event.getNearPlaneDistance(), 14.0F)));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOW)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float how = outside(event) * 0.55F * ClientFx.blackRain((float) event.getPartialTick());
        ClientLevel level = Minecraft.getInstance().level;
        if (how > 0.0F && level != null) {
            float day = StormClient.bright(level, (float) event.getPartialTick());
            event.setRed(Mth.lerp(how, event.getRed(), 0.250F * day));
            event.setGreen(Mth.lerp(how, event.getGreen(), 0.262F * day));
            event.setBlue(Mth.lerp(how, event.getBlue(), 0.290F * day));
        }
    }

    private static float outside(ViewportEvent event) {
        return event.getCamera().getFluidInCamera() == net.minecraft.world.level.material.FogType.NONE ? 1.0F : 0.0F;
    }

    private static double n(int i, int what) {
        return StormShape.Mix.of(77L, i, what, 5);
    }

    /** {@code v}, over and over every {@code wide} blocks: the one of them nearest {@code eye}. */
    private static double around(double v, double eye, double wide) {
        return v + wide * Math.round((eye - v) / wide);
    }

    private static double roof(ClientLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** Nothing right up close, all there from {@code b} to {@code c}, gone at {@code d}. */
    private static float fade(double far, double a, double b, double c, double d) {
        return (float) (Mth.clamp((far - a) / (b - a), 0.0, 1.0) * Mth.clamp((d - far) / (d - c), 0.0, 1.0));
    }

    /** None at the top and foot of the box they're in, where they go from one to the other. */
    private static double ends(double y, double high, double over) {
        return Mth.clamp((high * 0.5 - Math.abs(y)) / over, 0.0, 1.0);
    }

    private static float shade(float s, float day) {
        return s * (0.35F + 0.65F * day);
    }

    /** One of them, standing up along its fall and turned about that to whoever's looking. */
    private static void streak(VertexConsumer vc, Matrix4f at, double x, double y, double z, double wide, double high, float u0, float u1, float shade, float a) {
        if (a < 0.004F) {
            return;
        }
        drawn++;
        double far = Math.hypot(x, z);
        float sx = (float) (-z / far * wide * 0.5);
        float sz = (float) (x / far * wide * 0.5);
        float lx = (float) (LEAN_X * high * 0.5);
        float lz = (float) (LEAN_Z * high * 0.5);
        float h = (float) (high * 0.5);
        float px = (float) x;
        float py = (float) y;
        float pz = (float) z;
        float b = shade * 1.12F;
        vc.vertex(at, px - lx - sx, py + h, pz - lz - sz).uv(u0, 0.0F).color(shade, shade, b, a).endVertex();
        vc.vertex(at, px + lx - sx, py - h, pz + lz - sz).uv(u0, 1.0F).color(shade, shade, b, a).endVertex();
        vc.vertex(at, px + lx + sx, py - h, pz + lz + sz).uv(u1, 1.0F).color(shade, shade, b, a).endVertex();
        vc.vertex(at, px - lx + sx, py + h, pz - lz + sz).uv(u1, 0.0F).color(shade, shade, b, a).endVertex();
    }

    private static final class Types extends RenderType {
        static final RenderType STREAKS = of("black_rain_streaks", BlackRain.STREAKS);
        static final RenderType VEILS = of("black_rain_veils", VEIL);

        private static RenderType of(String name, ResourceLocation texture) {
            return create(GodzillaMinusOne.MODID + ":" + name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1 << 17, false, false,
                    CompositeState.builder()
                            .setShaderState(new ShaderStateShard(BlackRain::shader))
                            .setTextureState(new TextureStateShard(texture, true, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
        }

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
        }
    }

    private BlackRain() {
    }
}
