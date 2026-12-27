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
import com.npjt25.godzillaminusone.storm.StormBillows;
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
import net.minecraft.util.RandomSource;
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
 * The clouds of King Ghidorah's storms (client.StormClient), after the owner's Ashfront page with its Billows on: thousands of overlapping
 * puffs of the mushroom cloud's grey smoke, each turned to whoever's looking (storm.StormBillows, shaders/core/storm_billow), over three
 * slowly turning layers of boxes (storm.StormShape, shaders/core/storm_cloud) that lay it out and stay hidden well inside, all as dark as the
 * creases between the puffs. Both are worked out once and stay in the graphics card's memory; its programs turn, roll, part and light them. All
 * of a storm's one see-through thing as it comes and goes: how far off the nearest of it is goes in first, then its colour, once; and last the
 * puffs' soft edges, over that.
 *
 * <p>With enableVolumetricStormBillows off it's the boxes themselves, as on the owner's Stormfront IV page.
 *
 * <p>It goes in before the world's creatures, so what's drawn as light (his beams) shows in front of it; but after them while he's in it
 * himself, or it's half gone: what's of him then shows through where it's lit.
 *
 * <p>With a shader pack on, or enableOptimizedCloudRendering off, it's drawn as the game's own things are, its puffs worked out here each frame.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StormClouds {
    // (measured off the owner's picture of a storm: overhead it's 69 76 82 of 255 on the whole, and nowhere far from that)
    private static final Vec3 DARK = new Vec3(0.235, 0.264, 0.292);
    private static final Vec3 PALE = new Vec3(0.317, 0.347, 0.372);
    /** How fast its undersides heave (radians a second of its turning). */
    private static final double HEAVES = 0.22;
    /** How wide it opens round him on his way through (blocks either side), and how far up him that's about. */
    public static final float OPENS = 46.0F;
    public static final double MIDDLE = 34.0;
    /** The darkest and the lightest of the sky over whoever's under it, with its billows on. */
    private static final Vec3 SKY_DARK = new Vec3(0.085, 0.102, 0.130);
    private static final Vec3 SKY_PALE = new Vec3(0.235, 0.262, 0.300);
    /** What's hidden in its billows: the colour of their creases. */
    private static final Vec3 CREASE = new Vec3(0.040, 0.052, 0.074);
    /** The mushroom cloud's four grey puffs, a little softer (tools/make_storm_billows.py); and with a hard edge. */
    private static final ResourceLocation PUFFS = GodzillaMinusOne.id("textures/effect/storm_billows.png");
    private static final ResourceLocation PUFFS_SOLID = GodzillaMinusOne.id("textures/effect/storm_billows_solid.png");
    /** Grey flecks, for when it's drawn without its own program. */
    private static final ResourceLocation FLECKS = GodzillaMinusOne.id("textures/entity/storm_cloud.png");

    @Nullable
    private static ShaderInstance cloud;
    @Nullable
    private static ShaderInstance billow;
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
        /** Its billows (null: none, it's all boxes). */
        @Nullable
        final StormBillows billows;
        final String made;
        @Nullable
        VertexBuffer puffs;

        Mesh(StormShape shape, double radius, @Nullable StormBillows billows, String made) {
            this.shape = shape;
            this.radius = radius;
            this.billows = billows;
            this.made = made;
        }

        VertexBuffer puffs() {
            if (this.puffs == null) {
                this.puffs = build(this.billows);
            }
            return this.puffs;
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
            if (this.puffs != null) {
                this.puffs.close();
                this.puffs = null;
            }
        }
    }

    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Programs {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("storm_cloud"),
                    DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), s -> cloud = s);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("storm_billow"),
                    DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), s -> billow = s);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), GodzillaMinusOne.id("storm_sky"),
                    DefaultVertexFormat.POSITION), s -> sky = s);
        }

        private Programs() {
        }
    }

    /** How many of its boxes and billows were in the last frame drawn. */
    public static int boxesDrawn() {
        return boxes;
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
        boolean mine = ClientConfig.STORM_OPTIMIZED.get() && !SearchlightRenderer.ShaderPacks.inUse() && cloud != null && billow != null;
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
        float opacity = (float) (storm.most * StormPlan.solid(1.0 - storm.apart(now)) * (1.0 - StormPlan.smooth((off - limit + 80.0) / 80.0)));
        if (opacity < 0.004F || off > 30.0 && behind(event, dx, dy, dz,
                storm.radius + storm.apart(now) * (StormPlan.COMES_FROM + StormPlan.COMES_FURTHER))) {
            return;
        }
        Mesh mesh = mesh(storm, off, mine);
        boxes += mesh.billows != null ? mesh.billows.count() : mesh.shape.count();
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
            float light = StormClient.bright(level, pt) * (1.0F + 0.5F * StormClient.flash(pt)) * (float) (1.0 - 0.10 * storm.stir(now));
            boolean hidden = mesh.billows != null;
            for (ShaderInstance shader : hidden ? new ShaderInstance[] {cloud, billow} : new ShaderInstance[] {cloud}) {
                shader.safeGetUniform("Turned").set((float) turns[0], (float) turns[1], (float) turns[2], (float) (turned * HEAVES));
                shader.safeGetUniform("Spacing").set((float) (StormShape.STEP[0] * mesh.shape.coarse), (float) (StormShape.STEP[1] * mesh.shape.coarse),
                        (float) (StormShape.STEP[2] * mesh.shape.coarse), high);
                shader.safeGetUniform("Fading").set((float) storm.apart(now), (float) churn, (float) StormPlan.smooth((off + 30.0) / 90.0),
                        hidden ? 1.0F : 0.0F);
                opening(seen, pt, shader);
                float[] tint = seen.tint(pt);
                shader.safeGetUniform("Tint").set(tint[0], tint[1], tint[2], tint[3]);
                colour(shader, "Dark", hidden ? CREASE : DARK, light, 1.0F);
                colour(shader, "Pale", PALE, light, 1.0F);
                colour(shader, "Haze", StormClient.HAZE, light, 620.0F + 880.0F * (float) StormPlan.smooth(off / 200.0));
                for (int i = 0; i < 4; i++) {
                    shader.safeGetUniform("Lamp" + i).set(lamps[i][0], lamps[i][1], lamps[i][2], lamps[i][3]);
                }
            }
            boolean amidst = off < 20.0 && dy < 10.0 && dy > -storm.thickness - 30.0;
            float[] clock = {(float) seconds(storm, now), ClientConfig.STORM_BILLOW_DARKNESS.get().floatValue(), light};
            clouds(mesh, pose.last().pose(), event.getProjectionMatrix(), opacity, amidst, clock);
        } else if (mesh.billows != null) {
            org.joml.Vector3f look = event.getCamera().getLookVector();
            puffs(seen, mesh.billows, pose.last(), new Vec3(-dx, -dy, -dz), new Vec3(look), turns, turned * HEAVES, churn, high, opacity, lamps,
                    (float) storm.apart(now), seconds(storm, now), pt);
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
        ClientConfig.BillowQuality how = ClientConfig.STORM_BILLOWS.get() ? ClientConfig.STORM_BILLOW_QUALITY.get() : null;
        double density = ClientConfig.STORM_BILLOW_DENSITY.get();
        if (how != null) {
            coarse *= how.coarse;
        }
        if (!mine) {
            coarse = Math.max(coarse, 1.25);        // (each of them costs more)
        }
        Mesh[] all = MESHES.computeIfAbsent(storm.id, id -> new Mesh[3]);
        Mesh m = all[level];
        String made = how == null ? "" : how + " " + density + " " + mine;
        if (m == null || !m.made.equals(made) || m.shape.coarse != coarse || m.radius != storm.radius || m.shape.layers != Mth.clamp(storm.layers, 1, 3)) {
            if (m != null) {
                m.close();
            }
            StormShape shape = new StormShape(storm.seed, storm.radius, storm.layers, coarse);
            // (fewer of the small ones from further off, or when each is worked out here)
            StormBillows billows = how == null ? null : new StormBillows(shape, storm.seed, how.middling * (mine && level < 2 ? 1.0 : 0.5),
                    mine && level == 0 ? how.small : 0.0, density);
            all[level] = m = new Mesh(shape, storm.radius, billows, made);
        }
        return m;
    }

    /** How long its billows have been rolling, at the pace they're set to (seconds). */
    private static double seconds(Storm storm, double now) {
        return (now - storm.born) / 20.0 * ClientConfig.STORM_BILLOW_SPEED.get();
    }

    private static void colour(ShaderInstance shader, String name, Vec3 c, float light, float fourth) {
        shader.safeGetUniform(name).set((float) Math.min(1.0, c.x * light), (float) Math.min(1.0, c.y * light), (float) Math.min(1.0, c.z * light), fourth);
    }

    private static void opening(StormClient.Seen seen, float pt, ShaderInstance shader) {
        StormClient.Hole hole = seen.hole(pt);
        if (hole == null) {
            shader.safeGetUniform("Opening").set(0.0F, 0.0F, 0.0F, 0.0F);
            return;
        }
        shader.safeGetUniform("Opening").set((float) (hole.at().x - seen.x(pt)), (float) (hole.at().z - seen.z(pt)), hole.wide(), (float) (hole.at().y - seen.base(pt)));
    }

    // ------------------------------------------------------------------ by its own program

    /** All that's solid of it: its boxes, and over them its billows. */
    private static void solid(Mesh mesh, Matrix4f view, Matrix4f projection, boolean amidst, float[] clock) {
        if (!amidst || mesh.billows == null) {      // (in among its billows, the boxes that fill it would be seen for what they are)
            mesh.buffer().bind();
            mesh.buffer().drawWithShader(view, projection, cloud);
        }
        if (mesh.billows != null) {
            RenderSystem.setShaderTexture(0, PUFFS);
            billow.safeGetUniform("Clock").set(clock[0], clock[1], clock[2], 0.0F);
            mesh.puffs().bind();
            mesh.puffs().drawWithShader(view, projection, billow);
        }
    }

    private static void clouds(Mesh mesh, Matrix4f view, Matrix4f projection, float opacity, boolean amidst, float[] clock) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (amidst || mesh.billows != null) {
            RenderSystem.disableCull();
        } else {
            RenderSystem.enableCull();
        }
        // (its far side may be further off than the game draws anything: that's all put at the furthest there is)
        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, opacity);
        // how far off its nearest face is, a hair further back; then the colour of what's nearer than that, which puts its own
        // depth in as it goes: so only the first of two faces at one depth, and each place just once (or it'd come out twice as thick
        // there while it's see-through)
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.polygonOffset(0.0F, 1.0F);
        RenderSystem.enablePolygonOffset();
        solid(mesh, view, projection, amidst, clock);
        RenderSystem.disablePolygonOffset();
        RenderSystem.polygonOffset(0.0F, 0.0F);
        RenderSystem.colorMask(true, true, true, true);
        // (what's put at the furthest there is is put there after it's set back, so that's no further back than the rest of it: the
        // furthest there is is a hair nearer now, or nothing beyond it would be drawn at all)
        GL11.glDepthRange(0.0, 0.9999998);
        RenderSystem.depthFunc(GL11.GL_LESS);
        solid(mesh, view, projection, amidst, clock);
        if (mesh.billows != null) {
            // (their soft edges, over whatever's behind them: a little of each, so in whatever order)
            RenderSystem.depthMask(false);
            billow.safeGetUniform("Clock").set(clock[0], clock[1], clock[2], 1.0F);
            mesh.puffs().bind();
            mesh.puffs().drawWithShader(view, projection, billow);
            RenderSystem.depthMask(true);
        }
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
        return upload(b);
    }

    private static VertexBuffer build(StormBillows billows) {
        BufferBuilder b = new BufferBuilder(billows.count() * 4 * 24 + 1024);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        float[] a = billows.all();
        for (int i = 0; i < billows.count(); i++) {
            int o = i * StormBillows.FIELDS;
            for (int[] k : CORNERS) {
                b.vertex(a[o], a[o + 1], a[o + 2]).uv(k[0], k[1]).color(a[o + 3], a[o + 4], a[o + 5] * 0.5F, a[o + 6])
                        .normal(a[o + 7], a[o + 8], a[o + 9]).endVertex();
            }
        }
        return upload(b);
    }

    private static VertexBuffer upload(BufferBuilder b) {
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
        colour(shader, "Dark", SKY_DARK, light, 1.0F);
        colour(shader, "Pale", SKY_PALE, light, 1.0F);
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
        boolean whole = opacity > 0.985F && apart <= 0.0F && !seen.holdsHim();
        RenderType type = whole ? RenderType.entityCutoutNoCull(FLECKS) : RenderType.entityTranslucent(FLECKS);
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f at = pose.pose();
        Matrix3f normal = pose.normal();
        StormClient.Hole hole = seen.hole(pt);
        float open = hole == null ? 0.0F : hole.wide();
        Vec3 k = hole == null ? null : hole.at().subtract(seen.x(pt), seen.base(pt), seen.z(pt));
        float[] tint = seen.tint(pt);
        float[] cells = shape.cells();
        for (int i = 0; i < shape.count(); i++) {
            double[] b = shape.box(i, turns, drift, churn, high);
            int l = (int) cells[i * StormShape.FIELDS + 2];
            double own = cells[i * StormShape.FIELDS + 3];
            double x = b[0];
            double z = b[1];
            double low = b[2];
            double top = b[3];
            double half = b[4] * 0.5;
            if (apart > 0.0F) {
                double whose = fraction(own * 5.3 + cells[i * StormShape.FIELDS + 4] * 3.1);
                double come = StormPlan.come(1.0 - apart, whose);
                if (come <= 0.001) {
                    continue;
                }
                double[] in = comingIn(x, z, come, whose);
                x = in[0];
                z = in[1];
                half *= come;
                double core = (low + top) * 0.5;
                low = Mth.lerp(come, core, low);
                top = Mth.lerp(come, core, top);
            }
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
            float red = (float) Math.min(1.0, Mth.lerp(tone, DARK.x, PALE.x) + lit * Mth.lerp(tint[3], 0.5, 0.6 * tint[0]));
            float green = (float) Math.min(1.0, Mth.lerp(tone, DARK.y, PALE.y) + lit * Mth.lerp(tint[3], 0.32, 0.6 * tint[1]));
            float blue = (float) Math.min(1.0, Mth.lerp(tone, DARK.z, PALE.z) + lit * Mth.lerp(tint[3], 0.10, 0.6 * tint[2]));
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

    private static double fraction(double v) {
        return v - Math.floor(v);
    }

    /** A piece of it whose place is ({@code x}, {@code z}), on its way in: further out, and round (as storm_billow.vsh has it). */
    private static double[] comingIn(double x, double z, double come, double whose) {
        double left = 1.0 - come;
        double far = Math.hypot(x, z);
        double out = left * (StormPlan.COMES_FROM + StormPlan.COMES_FURTHER * fraction(whose * 7.3));
        double ox = x + (far > 0.01 ? x / far : 1.0) * out;
        double oz = z + (far > 0.01 ? z / far : 0.0) * out;
        double c = Math.cos(left * 0.9);
        double s = Math.sin(left * 0.9);
        return new double[] {ox * c - oz * s, oz * c + ox * s};
    }

    /** From its deepest creases to the edges the light catches (as storm_billow.fsh's smoke). */
    private static final float[][] SMOKE = {{0.031F, 0.043F, 0.063F}, {0.063F, 0.078F, 0.106F}, {0.094F, 0.114F, 0.145F}, {0.145F, 0.169F, 0.204F},
            {0.204F, 0.231F, 0.275F}, {0.282F, 0.310F, 0.349F}, {0.376F, 0.408F, 0.455F}};

    /** Its billows, as the game draws its own: each turned to whoever's looking here, lit at its corners. */
    private static void puffs(StormClient.Seen seen, StormBillows billows, PoseStack.Pose pose, Vec3 eye, Vec3 look, double[] turns, double drift, double churn,
                              float high, float opacity, float[][] lamps, float apart, double clock, float pt) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        boolean whole = opacity > 0.985F && apart <= 0.0F && !seen.holdsHim();
        RenderType type = whole ? RenderType.entityCutoutNoCull(PUFFS_SOLID) : RenderType.entityTranslucent(PUFFS_SOLID);
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f at = pose.pose();
        Matrix3f normal = pose.normal();
        StormClient.Hole hole = seen.hole(pt);
        float open = hole == null ? 0.0F : hole.wide();
        Vec3 k = hole == null ? null : hole.at().subtract(seen.x(pt), seen.base(pt), seen.z(pt));
        float[] tint = seen.tint(pt);
        double darkness = ClientConfig.STORM_BILLOW_DARKNESS.get();
        float[] all = billows.all();
        for (int i = 0; i < billows.count(); i++) {
            double[] b = billows.at(i, turns, drift, churn, high, clock);
            int l = (int) all[i * StormBillows.FIELDS + 5];
            double x = b[0];
            double y = b[1];
            double z = b[2];
            double radius = b[3];
            double there = 1.0;
            if (apart > 0.0F) {
                double whose = fraction(billows.own(i) * 0.377);
                double come = StormPlan.come(1.0 - apart, whose);
                if (come <= 0.001) {
                    continue;
                }
                double[] in = comingIn(x, z, come, whose);
                x = in[0];
                z = in[1];
                y += (1.0 - come) * (fraction(whose * 3.7) - 0.3) * 40.0;
                radius *= 0.45 + 0.55 * come;
                there = come;
            }
            if (k != null) {
                double wide = open * StormPlan.smooth(Mth.clamp(1.0 - Math.abs(y - k.y) / 60.0, 0.0, 1.0) / 0.6);
                double fx = x - k.x;
                double fz = z - k.z;
                double away = Math.hypot(fx, fz);
                if (away < wide && away > 0.01) {
                    double to = Mth.lerp(0.86, away, wide);
                    radius *= Mth.lerp(1.0 - away / wide, 1.0, 0.5);
                    x = k.x + fx / away * to;
                    z = k.z + fz / away * to;
                }
            }
            double tx = x - eye.x;
            double ty = y - eye.y;
            double tz = z - eye.z;
            if (tx * look.x + ty * look.y + tz * look.z < -radius) {
                continue;       // (behind whoever's looking)
            }
            double far = Math.max(0.01, Math.sqrt(tx * tx + ty * ty + tz * tz));
            tx /= far;
            ty /= far;
            tz /= far;
            double round = Math.max(1.0 + ty, 0.002);
            double c = Math.cos(b[4]);
            double s = Math.sin(b[4]);
            double ax = 1.0 - tx * tx / round;
            double az = -tx * tz / round;
            double bz = 1.0 - tz * tz / round;
            double rx = ax * c + az * s;
            double ry = -tx * c - tz * s;
            double rz = az * c + bz * s;
            double ux = az * c - ax * s;
            double uy = -tz * c + tx * s;
            double uz = bz * c - az * s;
            double nearer = Math.min(radius * 0.39, far * 0.4);
            double lit = 0.0;
            for (float[] lamp : lamps) {
                if (lamp[3] > 0.0F) {
                    lit += lamp[3] * Math.exp(-0.030 * Math.sqrt((x - lamp[0]) * (x - lamp[0]) + (y - lamp[1]) * (y - lamp[1]) + (z - lamp[2]) * (z - lamp[2])));
                }
            }
            double gold = Mth.clamp(lit, 0.0, 1.0);
            float alpha = whole ? 1.0F : opacity * (float) (there * (1.0 - 0.34 * Mth.clamp(lit * 1.4 - 0.12, 0.0, 1.0)));
            int glow = LightTexture.pack((int) Math.min(15.0, lit * 12.0), 15);
            int which = (int) b[6];
            double height = Mth.clamp(y / (62.0 * high), 0.0, 1.0);
            for (int[] q : CORNERS) {
                double ox = rx * q[0] + ux * q[1];
                double oy = ry * q[0] + uy * q[1];
                double oz = rz * q[0] + uz * q[1];
                // (its texture's about two thirds light on the whole: made up for here)
                double t = Math.pow(Mth.clamp(0.31 + 0.29 * height + 0.10 * oy + 0.42 * (b[5] - 0.42), 0.0, 1.0), darkness) * 6.0;
                int step = (int) Math.min(5.0, t);
                float f = (float) (t - step);
                float red = (float) Math.min(1.0, 1.5 * Mth.lerp(f, SMOKE[step][0], SMOKE[step + 1][0]) + lit * Mth.lerp(tint[3], Mth.lerp(gold, 0.85, 1.0), tint[0]));
                float green = (float) Math.min(1.0, 1.5 * Mth.lerp(f, SMOKE[step][1], SMOKE[step + 1][1]) + lit * Mth.lerp(tint[3], Mth.lerp(gold, 0.36, 0.74), tint[1]));
                float blue = (float) Math.min(1.0, 1.5 * Mth.lerp(f, SMOKE[step][2], SMOKE[step + 1][2]) + lit * Mth.lerp(tint[3], Mth.lerp(gold, 0.05, 0.30), tint[2]));
                double nx = ox * 0.6 - tx * 0.5;
                double ny = oy * 0.6 - ty * 0.5;
                double nz = oz * 0.6 - tz * 0.5;
                double size = Math.sqrt(nx * nx + ny * ny + nz * nz);
                vc.vertex(at, (float) (x + ox * radius - tx * nearer), (float) (y + oy * radius - ty * nearer), (float) (z + oz * radius - tz * nearer))
                        .color(red, green, blue, alpha).uv((which % 2 + 0.5F + q[0] * 0.49F) * 0.5F, (which / 2 + 0.5F + q[1] * 0.49F) * 0.5F)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(glow).normal(normal, (float) (nx / size), (float) (ny / size), (float) (nz / size)).endVertex();
            }
        }
        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        buffers.endBatch(type);
        GL11.glDisable(GL32.GL_DEPTH_CLAMP);
    }

    // ------------------------------------------------------------------ its lightning

    /** Its bolts, as the game draws its own lightning (LightningBoltRenderer), but gold: from as high up as the cloud is. */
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
            // (it flickers as it goes, and strikes again another way, as the game's does; unless flashes are off: then it only dies away)
            float k = 1.0F - Math.max(0.0F, age - 3.0F) / (StormClient.BOLT_TICKS - 3.0F);
            long seed = f.seed();
            if (!ClientConfig.NO_FLASHING.get() && !ClientConfig.REDUCED_FLASHES.get()) {
                if (age > 1.6F && age < 2.4F) {
                    k *= 0.25F;
                }
                seed += age < 2.0F ? 0 : 1;
            }
            bolt(pose.last().pose(), buffers.getBuffer(RenderType.lightning()), (float) (f.top() - f.at().y), seed, Math.max(0.05F, k));
            pose.popPose();
        }
        if (any) {
            // (seen from as far off as the storm is: the fog of the ground would hide all of them that's further off than the ground's drawn)
            float fog = RenderSystem.getShaderFogStart();
            float fogEnd = RenderSystem.getShaderFogEnd();
            RenderSystem.setShaderFogStart(1.0E6F);
            RenderSystem.setShaderFogEnd(2.0E6F);
            buffers.endBatch(RenderType.lightning());
            RenderSystem.setShaderFogStart(fog);
            RenderSystem.setShaderFogEnd(fogEnd);
        }
    }

    /** How high each straight piece of a bolt is, and how thick it is, as many times as the game's own: it's seen from further off. */
    private static final float PIECE = 16.0F;
    private static final float THICK = 1.5F;

    private static void bolt(Matrix4f at, VertexConsumer vc, float high, long seed, float k) {
        int pieces = Mth.clamp(Math.round(high / PIECE), 3, 16);
        float piece = high / pieces;
        float[] xs = new float[pieces];
        float[] zs = new float[pieces];
        float x = 0.0F;
        float z = 0.0F;
        RandomSource random = RandomSource.create(seed);
        for (int i = pieces - 1; i >= 0; i--) {
            xs[i] = x;
            zs[i] = z;
            x += random.nextInt(11) - 5;
            z += random.nextInt(11) - 5;
        }
        for (int layer = 0; layer < 4; layer++) {
            RandomSource own = RandomSource.create(seed);
            for (int fork = 0; fork < 3; fork++) {
                int from = fork > 0 ? pieces - 1 - fork : pieces - 1;
                int to = fork > 0 ? Math.max(0, from - 2) : 0;
                float px = xs[from] - x;
                float pz = zs[from] - z;
                for (int i = from; i >= to; i--) {
                    float qx = px;
                    float qz = pz;
                    if (fork == 0) {
                        px += own.nextInt(11) - 5;
                        pz += own.nextInt(11) - 5;
                    } else {
                        px += own.nextInt(31) - 15;
                        pz += own.nextInt(31) - 15;
                    }
                    float low = (0.1F + layer * 0.2F) * THICK * (fork == 0 ? i * 0.1F + 1.0F : 1.0F);
                    float top = (0.1F + layer * 0.2F) * THICK * (fork == 0 ? (i - 1.0F) * 0.1F + 1.0F : 1.0F);
                    float y0 = i * piece;
                    float y1 = y0 + piece;
                    side(at, vc, px, pz, y0, qx, qz, y1, low, top, false, false, true, false, k);
                    side(at, vc, px, pz, y0, qx, qz, y1, low, top, true, false, true, true, k);
                    side(at, vc, px, pz, y0, qx, qz, y1, low, top, true, true, false, true, k);
                    side(at, vc, px, pz, y0, qx, qz, y1, low, top, false, true, false, false, k);
                }
            }
        }
    }

    private static void side(Matrix4f at, VertexConsumer vc, float px, float pz, float y0, float qx, float qz, float y1, float low, float top,
                             boolean ax, boolean az, boolean bx, boolean bz, float k) {
        float a = 0.3F * k;
        vc.vertex(at, px + (ax ? low : -low), y0, pz + (az ? low : -low)).color(0.78F, 0.56F, 0.10F, a).endVertex();
        vc.vertex(at, qx + (ax ? top : -top), y1, qz + (az ? top : -top)).color(0.78F, 0.56F, 0.10F, a).endVertex();
        vc.vertex(at, qx + (bx ? top : -top), y1, qz + (bz ? top : -top)).color(0.78F, 0.56F, 0.10F, a).endVertex();
        vc.vertex(at, px + (bx ? low : -low), y0, pz + (bz ? low : -low)).color(0.78F, 0.56F, 0.10F, a).endVertex();
    }

    private StormClouds() {
    }
}
