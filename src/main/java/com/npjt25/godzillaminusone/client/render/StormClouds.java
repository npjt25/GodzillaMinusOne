package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.StormClient;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormPlan;
import com.npjt25.godzillaminusone.storm.StormShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL32;

import java.io.IOException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

/**
 * The clouds of King Ghidorah's storms (client.StormClient), after the owner's Stormfront IV page: three slowly turning layers of
 * overlapping boxes (storm.StormShape), dark and flecked, lit gold from inside. The boxes are worked out once and stay in the
 * graphics card's memory; its program (shaders/core/storm_cloud) turns, heaves, parts and lights them. All of a storm's one see-through
 * thing as it comes and goes: how far off its nearest face is goes in first, then its colour, once.
 *
 * <p>It goes in before the world's creatures, so what's drawn as light (his beams) shows in front of it; but after them while he's in it
 * himself, or it's half gone: what's of him then shows through where it's lit.
 *
 * <p>With a shader pack on, or enableOptimizedCloudRendering off, it's drawn as the game's own things are, its boxes worked out here each frame.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StormClouds {
    // (measured off the owner's picture of a storm: overhead it's 69 76 82 of 255 on the whole, and nowhere far from that)
    private static final Vec3 DARK = new Vec3(0.235, 0.264, 0.292);
    private static final Vec3 PALE = new Vec3(0.317, 0.347, 0.372);
    /** How fast its undersides heave (radians a second of its turning). */
    private static final double HEAVES = 0.22;
    /** How wide it opens round him on his way through (blocks either side), and how far up him that's about. */
    private static final float OPENS = 46.0F;
    private static final double MIDDLE = 34.0;
    /** Grey flecks, for when it's drawn without its own program. */
    private static final ResourceLocation FLECKS = GodzillaMinusOne.id("textures/entity/storm_cloud.png");

    @Nullable
    private static ShaderInstance cloud;
    @Nullable
    private static ShaderInstance sky;
    @Nullable
    private static VertexBuffer dome;
    private static final Map<UUID, Mesh[]> MESHES = new HashMap<>();
    private static final Set<UUID> DRAWN = new HashSet<>();
    /** What was drawn last frame, for the in-game checks: how many boxes, and how. */
    private static int boxes;
    private static boolean own;

    /** Its boxes at one fineness: (0) near, (1) far off, (2) further. */
    private static final class Mesh {
        final StormShape shape;
        final double radius;
        @Nullable
        VertexBuffer buffer;

        Mesh(StormShape shape, double radius) {
            this.shape = shape;
            this.radius = radius;
        }

        VertexBuffer buffer() {
            if (this.buffer == null) {
                this.buffer = build(this.shape);
            }
            return this.buffer;
        }

        void close() {
            if (this.buffer != null) {
                this.buffer.close();
                this.buffer = null;
            }
        }
    }

    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Programs {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("storm_cloud"),
                    DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), s -> cloud = s);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("storm_sky"),
                    DefaultVertexFormat.POSITION), s -> sky = s);
        }

        private Programs() {
        }
    }

    /** How many of its boxes were in the last frame drawn. */
    public static int boxesDrawn() {
        return boxes;
    }

    /** Whether there's a shader pack on. */
    public static boolean shaderPack() {
        return SearchlightRenderer.ShaderPacks.inUse();
    }

    /** ...and whether by its own program. */
    public static boolean byItsOwnProgram() {
        return own;
    }

    // ------------------------------------------------------------------ when

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        boolean first = stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        boolean last = stage == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || StormClient.storms().isEmpty()) {
            if (last) {
                boxes = 0;
                forget();
            }
            return;
        }
        boolean mine = ClientConfig.STORM_OPTIMIZED.get() && !SearchlightRenderer.ShaderPacks.inUse() && cloud != null;
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (mine && sky != null && StormClient.cover(event.getPartialTick()) > 0.0F && !ShadowPass.is(event)) {
                sky(level, event);
            }
            return;
        }
        if (!first && !last || ShadowPass.is(event)) {
            return;
        }
        if (first) {
            DRAWN.clear();
            boxes = 0;
        }
        for (StormClient.Seen s : StormClient.storms()) {
            double now = ScriptClock.now(level, event.getPartialTick());
            boolean wait = !mine || s.holdsHim() || s.storm.opacity(now) < 0.985 * s.storm.most || s.storm.most < 0.985;
            if (first && wait || DRAWN.contains(s.storm.id)) {
                continue;
            }
            DRAWN.add(s.storm.id);
            draw(level, s, event, now, mine);
        }
        if (last) {
            DRAWN.clear();
            if (level.getGameTime() % 40 == 0) {
                forget();
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        RenderSystem.recordRenderCall(() -> {
            MESHES.values().forEach(StormClouds::close);
            MESHES.clear();
        });
    }

    /** Let go of the boxes of storms that are over. */
    private static void forget() {
        for (Iterator<Map.Entry<UUID, Mesh[]>> it = MESHES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Mesh[]> e = it.next();
            if (StormClient.storms().stream().noneMatch(s -> s.storm.id.equals(e.getKey()))) {
                close(e.getValue());
                it.remove();
            }
        }
    }

    private static void close(Mesh[] meshes) {
        for (Mesh m : meshes) {
            if (m != null) {
                m.close();
            }
        }
    }

    // ------------------------------------------------------------------ one of them

    private static void draw(ClientLevel level, StormClient.Seen seen, RenderLevelStageEvent event, double now, boolean mine) {
        Storm storm = seen.storm;
        float pt = event.getPartialTick();
        Vec3 eye = event.getCamera().getPosition();
        double dx = seen.x(pt) - eye.x;
        double dy = seen.base(pt) - eye.y;
        double dz = seen.z(pt) - eye.z;
        double off = Math.hypot(dx, dz) - storm.radius;
        double limit = ClientConfig.STORM_RENDER_DISTANCE.get();
        float opacity = (float) (storm.opacity(now) * (1.0 - StormPlan.smooth((off - limit + 80.0) / 80.0)));
        if (opacity < 0.004F || off > 30.0 && behind(event, dx, dy, dz, storm.radius)) {
            return;
        }
        Mesh mesh = mesh(storm, off, mine);
        boxes += mesh.shape.count();
        own = mine;
        double turned = storm.turning(now);
        double[] turns = {turned * storm.spin[0], turned * storm.spin[1], turned * storm.spin[2]};
        double churn = 0.12 + 0.88 * storm.stir(now);
        float high = (float) (storm.thickness / StormShape.THICKNESS);
        float[][] lamps = seen.lamps(pt);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(dx, dy, dz);
        if (mine) {
            ShaderInstance shader = cloud;
            float light = StormClient.bright(level, pt) * (1.0F + 0.5F * StormClient.flash(pt)) * (float) (1.0 - 0.10 * storm.stir(now));
            shader.safeGetUniform("Turned").set((float) turns[0], (float) turns[1], (float) turns[2], (float) (turned * HEAVES));
            shader.safeGetUniform("Spacing").set((float) (StormShape.STEP[0] * mesh.shape.coarse), (float) (StormShape.STEP[1] * mesh.shape.coarse),
                    (float) (StormShape.STEP[2] * mesh.shape.coarse), high);
            shader.safeGetUniform("Fading").set((float) storm.apart(now), (float) churn, (float) StormPlan.smooth((off + 30.0) / 90.0), 0.0F);
            opening(seen, pt, shader);
            colour(shader, "Dark", DARK, light, 1.0F);
            colour(shader, "Pale", PALE, light, 1.0F);
            colour(shader, "Haze", StormClient.HAZE, light, 620.0F + 880.0F * (float) StormPlan.smooth(off / 200.0));
            for (int i = 0; i < 4; i++) {
                shader.safeGetUniform("Lamp" + i).set(lamps[i][0], lamps[i][1], lamps[i][2], lamps[i][3]);
            }
            boolean amidst = off < 20.0 && dy < 10.0 && dy > -storm.thickness - 30.0;
            boxes(mesh.buffer(), pose.last().pose(), event.getProjectionMatrix(), shader, opacity, amidst);
        } else {
            plain(seen, mesh.shape, pose.last(), new Vec3(-dx, -dy, -dz), turns, turned * HEAVES, churn, high, opacity, lamps, (float) storm.apart(now), pt);
        }
        pose.popPose();
        bolts(seen, pose, eye, pt);
    }

    /** Whether all of it's out of sight behind whoever's looking. */
    private static boolean behind(RenderLevelStageEvent event, double dx, double dy, double dz, double radius) {
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        org.joml.Vector3f look = event.getCamera().getLookVector();
        double ahead = (look.x() * dx + look.y() * dy + look.z() * dz) / far;
        double half = Math.asin(Math.min(1.0, (radius + 60.0) / far));
        return Math.acos(Mth.clamp(ahead, -1.0, 1.0)) > half + Math.toRadians(80.0);
    }

    private static Mesh mesh(Storm storm, double off, boolean mine) {
        int level = !ClientConfig.STORM_LOD.get() || off < 220.0 ? 0 : off < 480.0 ? 1 : 2;
        double coarse = ClientConfig.STORM_QUALITY.get().coarse * (level == 0 ? 1.0 : level == 1 ? 1.4 : 1.9);
        if (!mine) {
            coarse = Math.max(coarse, 1.25);        // (each of them costs more)
        }
        Mesh[] all = MESHES.computeIfAbsent(storm.id, id -> new Mesh[3]);
        Mesh m = all[level];
        if (m == null || m.shape.coarse != coarse || m.radius != storm.radius || m.shape.layers != Mth.clamp(storm.layers, 1, 3)) {
            if (m != null) {
                m.close();
            }
            all[level] = m = new Mesh(new StormShape(storm.seed, storm.radius, storm.layers, coarse), storm.radius);
        }
        return m;
    }

    private static void colour(ShaderInstance shader, String name, Vec3 c, float light, float fourth) {
        shader.safeGetUniform(name).set((float) Math.min(1.0, c.x * light), (float) Math.min(1.0, c.y * light), (float) Math.min(1.0, c.z * light), fourth);
    }

    private static void opening(StormClient.Seen seen, float pt, ShaderInstance shader) {
        KingGhidorahEntity king = seen.king;
        float open = seen.open(pt);
        if (king == null || open <= 0.0F) {
            shader.safeGetUniform("Opening").set(0.0F, 0.0F, 0.0F, 0.0F);
            return;
        }
        Vec3 at = king.getPosition(pt);
        shader.safeGetUniform("Opening").set((float) (at.x - seen.x(pt)), (float) (at.z - seen.z(pt)), OPENS * (float) StormPlan.smooth(open),
                (float) (at.y + MIDDLE - seen.base(pt)));
    }

    // ------------------------------------------------------------------ by its own program

    private static void boxes(VertexBuffer buffer, Matrix4f view, Matrix4f projection, ShaderInstance shader, float opacity, boolean amidst) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (amidst) {
            RenderSystem.disableCull();
        } else {
            RenderSystem.enableCull();
        }
        // (its far side may be further off than the game draws anything: that's all put at the furthest there is)
        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, opacity);
        buffer.bind();
        // how far off its nearest face is, a hair further back; then the colour of what's nearer than that, which puts its own
        // depth in as it goes: so only the first of two faces at one depth, and each place just once (or it'd come out twice as thick
        // there while it's see-through)
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.polygonOffset(0.0F, 1.0F);
        RenderSystem.enablePolygonOffset();
        buffer.drawWithShader(view, projection, shader);
        RenderSystem.disablePolygonOffset();
        RenderSystem.polygonOffset(0.0F, 0.0F);
        RenderSystem.colorMask(true, true, true, true);
        // (what's put at the furthest there is is put there after it's set back, so that's no further back than the rest of it: the
        // furthest there is is a hair nearer now, or nothing beyond it would be drawn at all)
        GL11.glDepthRange(0.0, 0.9999998);
        RenderSystem.depthFunc(GL11.GL_LESS);
        buffer.drawWithShader(view, projection, shader);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glDepthRange(0.0, 1.0);
        GL11.glDisable(GL32.GL_DEPTH_CLAMP);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** x, y, z of each face's normal, then of the two ways along it (the first turned to the second is the normal's way). */
    private static final int[][] FACES = {{0, 1, 0, 0, 0, 1, 1, 0, 0}, {0, -1, 0, 1, 0, 0, 0, 0, 1}, {1, 0, 0, 0, 1, 0, 0, 0, 1},
            {-1, 0, 0, 0, 0, 1, 0, 1, 0}, {0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, 0, 1, 0, 1, 0, 0}};
    private static final int[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private static VertexBuffer build(StormShape shape) {
        BufferBuilder b = new BufferBuilder(shape.count() * 24 * 24 + 1024);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        float[] c = shape.cells();
        for (int i = 0; i < shape.count(); i++) {
            int o = i * StormShape.FIELDS;
            for (int[] f : FACES) {
                for (int[] k : CORNERS) {
                    int x = f[0] + f[3] * k[0] + f[6] * k[1];
                    int y = f[1] + f[4] * k[0] + f[7] * k[1];
                    int z = f[2] + f[5] * k[0] + f[8] * k[1];
                    b.vertex(c[o], y > 0 ? 1.0 : 0.0, c[o + 1]).uv(x, z).color(c[o + 3], c[o + 4], c[o + 2] * 0.5F, c[o + 5])
                            .normal(f[0], f[1], f[2]).endVertex();
                }
            }
        }
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(b.end());
        VertexBuffer.unbind();
        return buffer;
    }

    // ------------------------------------------------------------------ the sky under it

    private static void sky(ClientLevel level, RenderLevelStageEvent event) {
        float pt = event.getPartialTick();
        if (dome == null) {
            BufferBuilder b = new BufferBuilder(1 << 14);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            for (int i = 0; i < 24; i++) {
                for (int j = 0; j < 9; j++) {
                    ball(b, i, j);
                    ball(b, i + 1, j);
                    ball(b, i + 1, j + 1);
                    ball(b, i, j + 1);
                }
            }
            dome = new VertexBuffer(VertexBuffer.Usage.STATIC);
            dome.bind();
            dome.upload(b.end());
            VertexBuffer.unbind();
        }
        Vec3 eye = event.getCamera().getPosition();
        double base = eye.y + 150.0;
        for (StormClient.Seen s : StormClient.storms()) {
            base = s.base(pt);
        }
        float light = StormClient.bright(level, pt);
        ShaderInstance shader = sky;
        colour(shader, "Dark", DARK, light, 1.0F);
        colour(shader, "Pale", PALE, light, 1.0F);
        colour(shader, "Haze", StormClient.HAZE, light, 1.0F);
        double drift = ScriptClock.now(level, pt) * 0.05 % 8192.0;
        shader.safeGetUniform("Drift").set((float) (Mth.positiveModulo(eye.x, 8192.0) + drift), (float) (Mth.positiveModulo(eye.z, 8192.0) + drift * 0.6),
                (float) Mth.clamp(base - eye.y, 24.0, 260.0), StormClient.flash(pt) * 0.5F);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, StormClient.cover(pt));
        dome.bind();
        dome.drawWithShader(event.getPoseStack().last().pose(), event.getProjectionMatrix(), shader);
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
    }

    private static void ball(BufferBuilder b, int i, int j) {
        double a = i * Mth.TWO_PI / 24.0;
        double up = Math.toRadians(-8.0 + j * 98.0 / 9.0);
        b.vertex(Math.cos(a) * Math.cos(up) * 50.0, Math.sin(up) * 50.0, Math.sin(a) * Math.cos(up) * 50.0).endVertex();
    }

    // ------------------------------------------------------------------ as the game draws its own

    private static void plain(StormClient.Seen seen, StormShape shape, PoseStack.Pose pose, Vec3 eye, double[] turns, double drift, double churn, float high,
                              float opacity, float[][] lamps, float apart, float pt) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        boolean whole = opacity > 0.985F && !seen.holdsHim();
        RenderType type = whole ? RenderType.entityCutoutNoCull(FLECKS) : RenderType.entityTranslucent(FLECKS);
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f at = pose.pose();
        Matrix3f normal = pose.normal();
        KingGhidorahEntity king = seen.king;
        float open = OPENS * (float) StormPlan.smooth(seen.open(pt));
        Vec3 k = king == null || open <= 0.0F ? null : king.getPosition(pt).subtract(seen.x(pt), seen.base(pt) - MIDDLE, seen.z(pt));
        float[] cells = shape.cells();
        for (int i = 0; i < shape.count(); i++) {
            double[] b = shape.box(i, turns, drift, churn, high);
            int l = (int) cells[i * StormShape.FIELDS + 2];
            double own = cells[i * StormShape.FIELDS + 3];
            double x = b[0] + apart * (l - 1) * 56.0;
            double z = b[1] + apart * (own - 0.5) * 15.0;
            double low = b[2] + apart * l * 7.0;
            double top = b[3] + apart * l * 7.0;
            double half = b[4] * 0.5;
            if (k != null) {
                // (parted round him, as storm_cloud.vsh has it)
                double wide = open * StormPlan.smooth(Mth.clamp(1.0 - Math.abs((low + top) * 0.5 - k.y) / 60.0, 0.0, 1.0) / 0.6);
                double fx = x - k.x;
                double fz = z - k.z;
                double away = Math.hypot(fx, fz);
                if (away < wide && away > 0.01) {
                    double to = Mth.lerp(0.86, away, wide);
                    half *= Mth.lerp(1.0 - away / wide, 1.0, 0.62);
                    x = k.x + fx / away * to;
                    z = k.z + fz / away * to;
                }
            }
            double lit = 0.0;
            for (float[] lamp : lamps) {
                if (lamp[3] > 0.0F) {
                    double d = (x - lamp[0]) * (x - lamp[0]) + (low - lamp[1]) * (low - lamp[1]) + (z - lamp[2]) * (z - lamp[2]);
                    lit += lamp[3] / (1.0 + d * 0.00053);
                }
            }
            double tone = Mth.clamp(0.24 + 0.52 * (b[5] - 0.1), 0.0, 1.0);
            float red = (float) Math.min(1.0, Mth.lerp(tone, DARK.x, PALE.x) + lit * 0.5);
            float green = (float) Math.min(1.0, Mth.lerp(tone, DARK.y, PALE.y) + lit * 0.32);
            float blue = (float) Math.min(1.0, Mth.lerp(tone, DARK.z, PALE.z) + lit * 0.10);
            float alpha = whole ? 1.0F : opacity * (float) (1.0 - 0.34 * Mth.clamp(lit * 1.4 - 0.12, 0.0, 1.0));
            int glow = LightTexture.pack((int) Math.min(15.0, lit * 12.0), 15);
            double c = Math.cos(b[6]);
            double s = Math.sin(b[6]);
            for (int[] f : FACES) {
                double nx = f[0] * c - f[2] * s;
                double nz = f[2] * c + f[0] * s;
                // (only what faces whoever's looking)
                if ((eye.x - x) * nx + (eye.z - z) * nz + (f[1] == 0 ? 0.0 : f[1] > 0 ? eye.y - top : low - eye.y) <= (f[1] == 0 ? half : 0.0)) {
                    continue;
                }
                for (int n = 0; n < 4; n++) {
                    int[] q = CORNERS[n];
                    double px = (f[0] + f[3] * q[0] + f[6] * q[1]) * half;
                    int py = f[1] + f[4] * q[0] + f[7] * q[1];
                    double pz = (f[2] + f[5] * q[0] + f[8] * q[1]) * half;
                    vc.vertex(at, (float) (x + px * c - pz * s), (float) (py > 0 ? top : low), (float) (z + pz * c + px * s))
                            .color(red, green, blue, alpha).uv((q[0] + 1) * 0.5F, (q[1] + 1) * 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(glow)
                            .normal(normal, (float) nx, f[1], (float) nz).endVertex();
                }
            }
        }
        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        buffers.endBatch(type);
        GL11.glDisable(GL32.GL_DEPTH_CLAMP);
    }

    // ------------------------------------------------------------------ its lightning

    private static void bolts(StormClient.Seen seen, PoseStack pose, Vec3 eye, float pt) {
        if (seen.flashes.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        boolean any = false;
        for (StormClient.Flash f : seen.flashes) {
            float age = f.age(pt);
            if (age > StormClient.BOLT_TICKS) {
                continue;
            }
            any = true;
            pose.pushPose();
            pose.translate(f.at().x - eye.x, f.at().y - eye.y, f.at().z - eye.z);
            // (it flickers once as it goes, unless flashes are off: then it only dies away)
            float k = 1.0F - Math.max(0.0F, age - 3.0F) / (StormClient.BOLT_TICKS - 3.0F);
            if (!ClientConfig.NO_FLASHING.get() && age > 1.6F && age < 2.6F) {
                k *= 0.35F;
            }
            new EnergyBeams(pose, buffers, f.at()).strike(f.top() - f.at().y, f.seed(), Math.max(0.05F, k));
            pose.popPose();
        }
        if (any) {
            buffers.endBatch();
        }
    }

    private StormClouds() {
    }
}
