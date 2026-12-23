package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * King Ghidorah's two beams, out of each of his mouths.
 *
 * <p>His gravity beam ({@link #gold}): Godzilla's own beam (a solid round column, nested square ones turned about each
 * other, its light adding up to white-hot at its heart, the same swirl of energy running along it and the same flicker) in
 * gold, with forked lightning crackling round it.
 *
 * <p>His anti-gravity beam ({@link #blue}): no column at all, but wisps of bright blue energy twisting round each other,
 * wider and wider apart towards what it has hold of; {@link #wisps} is the same light standing round what floats in it.
 *
 * <p>Everything here is soft-edged by its texture (a gradient across each strip), never by its corners' colours: shader
 * packs give a whole triangle one colour, and would draw it as a flat plank. Each strip faces whoever's looking. Where a
 * beam has to keep its colour against a bright sky (light added to it only whitens), a strip laid over it carries it.
 */
final class EnergyBeams {
    /** Light, brightest down its middle, nothing at its edges: added to what's behind it (black: none). */
    private static final ResourceLocation LIGHT = KingGhidorahRenderer.BEAM_GLOW;
    /** The same, white, its opacity what fades: laid over what's behind it. */
    private static final ResourceLocation BODY = GodzillaMinusOne.id("textures/entity/energy_beam_body.png");
    /** A round blaze of light. */
    private static final ResourceLocation GOLD_FLARE = GodzillaMinusOne.id("textures/entity/gravity_flare.png");
    private static final ResourceLocation BLUE_FLARE = GodzillaMinusOne.id("textures/entity/atomic_flare.png");

    /** Godzilla's beam's columns, each turned about it by one of these, and its flicker (as GGhidorahRenderer's). */
    private static final double[] TURNS = {0.0, 177.5, -142.5, -142.5};
    private static final float[] FLICKER = {1.98F, 2.5F, 2.24F, 2.24F, 2.5F};

    /** How each layer of a strip is coloured: red, green, blue. */
    private static final float[] GOLD_BODY = {1.0F, 0.70F, 0.06F};
    private static final float[] GOLD_GLOW = {0.62F, 0.38F, 0.03F};
    private static final float[] GOLD_HOT = {1.0F, 0.93F, 0.62F};
    private static final float[] BLUE_BODY = {0.10F, 0.46F, 1.0F};
    private static final float[] BLUE_GLOW = {0.06F, 0.30F, 0.72F};
    private static final float[] BLUE_HOT = {0.80F, 0.96F, 1.0F};

    private final PoseStack.Pose pose;
    private final MultiBufferSource buffers;
    /** Where whoever's looking is, from the drawn thing's own place. */
    private final Vec3 eye;

    EnergyBeams(PoseStack poseStack, MultiBufferSource buffers, Vec3 origin) {
        this.pose = poseStack.last();
        this.buffers = buffers;
        this.eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
    }

    // ------------------------------------------------------------------ the two of them

    /**
     * His gravity beam from {@code a} to {@code b}: {@code width} times as wide as Minus One's breath.
     *
     * @param time ticks, for its flicker and its swirl
     * @param seed the lightning's: struck anew whenever it changes
     */
    void gold(Vec3 a, Vec3 b, float width, float time, long seed) {
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        int tick = Mth.floor(time);
        float now = Mth.lerp(time - tick, FLICKER[Math.floorMod(tick, FLICKER.length)], FLICKER[Math.floorMod(tick + 1, FLICKER.length)]);
        float half = now * GodzillaRenderer.SCALE / 16.0F * width;
        // the glow round it, and its golden body (what stays gold against the sky)
        strip(light(LIGHT), true, a, b, half * 4.2F, GOLD_GLOW);
        strip(body(), false, a, b, half * 1.9F, GOLD_BODY);
        // Godzilla's column: its swirl, then its heart, white-hot
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = level(dir);
        Vec3 v = dir.cross(u).normalize();
        column(this.buffers.getBuffer(RenderType.eyes(LIGHT)), a, b, u.scale(half), v.scale(half), 0.34F, 0.20F, 0.02F);
        column(this.buffers.getBuffer(RenderType.energySwirl(GodzillaRenderer.BEAM_SWIRL, (time * 0.03F) % 1.0F, (time * 0.02F) % 1.0F)),
                a, b, u.scale(half * 1.04), v.scale(half * 1.04), 1.0F, 0.62F, 0.08F);
        column(this.buffers.getBuffer(RenderType.eyes(LIGHT)), a, b, u.scale(half * 0.5), v.scale(half * 0.5), 0.5F, 0.46F, 0.3F);
        // lightning crackling round it, some of it forking away
        RandomSource random = RandomSource.create(seed);
        for (int k = 0; k < 4; k++) {
            arc(a, b, u, v, half, k * Math.PI / 2.0 + random.nextDouble(), random);
        }
        drawLines();
        flare(GOLD_FLARE, a, half * 3.4F, 1.0F);
    }

    /** Where his gravity beam strikes. */
    void goldStrike(Vec3 at, float size, long seed) {
        flare(GOLD_FLARE, at, size, 1.0F);
        RandomSource random = RandomSource.create(seed * 31L + 7L);
        for (int k = 0; k < 5; k++) {
            Vec3 off = new Vec3(random.nextGaussian(), random.nextDouble() * 1.2, random.nextGaussian()).normalize().scale(size * (0.7 + random.nextDouble() * 0.8));
            bolt(at, at.add(off), 0.42F, size * 0.13, random, GOLD_GLOW, GOLD_BODY, GOLD_HOT);
        }
        drawLines();
    }

    /** Lightning running along the beam, round it, a few blocks off it, now nearer, now further. */
    private void arc(Vec3 a, Vec3 b, Vec3 u, Vec3 v, double half, double from, RandomSource random) {
        Vec3 d = b.subtract(a);
        double length = d.length();
        int n = Mth.clamp((int) (length / 3.2), 4, 56);
        Vec3[] pts = new Vec3[n + 1];
        double angle = from;
        double out = half * 1.2;
        for (int i = 0; i <= n; i++) {
            double f = (double) i / n;
            angle += (random.nextDouble() - 0.35) * 0.9;
            out = Mth.clamp(out + (random.nextDouble() - 0.5) * half * 1.7, half * 0.9, half * 2.9);
            double r = out * Math.min(1.0, Math.min(f, 1.0 - f) * 9.0);
            pts[i] = a.add(d.scale(f)).add(u.scale(Math.cos(angle) * r)).add(v.scale(Math.sin(angle) * r));
            if (i > 1 && i < n - 1 && random.nextInt(9) == 0) {
                Vec3 away = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle))).add(d.scale(0.5 / length)).normalize();
                double reach = half * (2.0 + random.nextDouble() * 4.0);
                bolt(pts[i], pts[i].add(away.scale(reach)), 0.26F, reach * 0.14, random, GOLD_GLOW, GOLD_BODY, GOLD_HOT);
            }
        }
        line(pts, 0.36F, GOLD_GLOW, GOLD_BODY, GOLD_HOT);
    }

    /**
     * His anti-gravity beam from {@code a} to {@code b}: five wisps twisting round each other, closing at his jaws,
     * spreading apart towards what it has hold of.
     */
    void blue(Vec3 a, Vec3 b, float width, float time, int which) {
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = level(dir);
        Vec3 v = dir.cross(u).normalize();
        strip(light(LIGHT), true, a, b, 3.4F * width, new float[] {0.04F, 0.17F, 0.42F});
        int n = Mth.clamp((int) (length / 1.8), 8, 72);
        for (int k = 0; k < 5; k++) {
            Vec3[] pts = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                double f = (double) i / n;
                double along = f * length;
                double angle = k * Mth.TWO_PI / 5.0 + which * 0.7 + along * 0.16 * (k % 2 == 0 ? 1.0 : 0.82) - time * 0.42;
                double r = width * (0.35 + 1.9 * Math.pow(f, 0.7) + 0.4 * Math.sin(along * 0.33 + k * 1.9 + time * 0.23) * Math.min(1.0, f * 6.0));
                pts[i] = a.add(d.scale(f)).add(u.scale(Math.cos(angle) * r)).add(v.scale(Math.sin(angle) * r));
            }
            line(pts, (k % 2 == 0 ? 0.55F : 0.38F) * width, BLUE_GLOW, BLUE_BODY, BLUE_HOT);
        }
        drawLines();
        flare(BLUE_FLARE, a, 3.6F * width, 1.0F);
    }

    /**
     * The same light round what floats in it: wisps twisting up off the ground, round and round, out to {@code radius}
     * and up to {@code high}; {@code k} (0 to 1): how much of it there is.
     */
    void wisps(float radius, float high, float time, float k, int seed) {
        RandomSource random = RandomSource.create(seed);
        for (int s = 0; s < 14; s++) {
            double start = random.nextDouble() * Mth.TWO_PI;
            double out = radius * (0.35 + 0.65 * random.nextDouble());
            double turns = (0.7 + random.nextDouble() * 0.9) * (s % 4 == 3 ? -1.0 : 1.0);
            double speed = 0.03 + random.nextDouble() * 0.035;
            double top = high * (0.55 + 0.45 * random.nextDouble()) * k;
            double sway = random.nextDouble() * Mth.TWO_PI;
            int n = 26;
            Vec3[] pts = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                double f = (double) i / n;
                double angle = start + f * turns * Mth.TWO_PI + time * speed * (turns < 0 ? -1.0 : 1.0);
                double r = out * (0.8 + 0.2 * Math.sin(f * 7.0 + sway + time * 0.07));
                pts[i] = new Vec3(Math.cos(angle) * r, f * top + 0.3, Math.sin(angle) * r);
            }
            line(pts, 0.42F * (0.6F + 0.4F * k), BLUE_GLOW, BLUE_BODY, BLUE_HOT);
        }
        // thin blue lightning between them, struck anew every other tick
        RandomSource struck = RandomSource.create(seed * 31L + Mth.floor(time / 2.0F));
        for (int s = 0; s < 5; s++) {
            Vec3 p = inside(struck, radius, high * k);
            bolt(p, p.add(new Vec3(struck.nextGaussian(), struck.nextGaussian() * 0.8, struck.nextGaussian()).scale(5.0)), 0.18F, 0.9, struck,
                    BLUE_GLOW, BLUE_BODY, BLUE_HOT);
        }
        drawLines();
    }

    private static Vec3 inside(RandomSource random, float radius, float high) {
        double angle = random.nextDouble() * Mth.TWO_PI;
        double r = radius * Math.sqrt(random.nextDouble());
        return new Vec3(Math.cos(angle) * r, random.nextDouble() * high, Math.sin(angle) * r);
    }

    void blueFlare(Vec3 at, float size, float k) {
        flare(BLUE_FLARE, at, size, k);
    }

    // ------------------------------------------------------------------ strips of light

    private static Vec3 level(Vec3 dir) {
        return dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
    }

    private VertexConsumer light(ResourceLocation texture) {
        return this.buffers.getBuffer(RenderType.eyes(texture));
    }

    private VertexConsumer body() {
        return this.buffers.getBuffer(RenderType.entityTranslucentEmissive(BODY));
    }

    /** A jagged bolt from a to b: {@code jag} blocks either way at its middle. */
    private void bolt(Vec3 a, Vec3 b, float half, double jag, RandomSource random, float[] glow, float[] body, float[] hot) {
        int n = Mth.clamp((int) (a.distanceTo(b) / 1.4), 3, 12);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double k = i == 0 || i == n ? 0.0 : jag * 2.0;
            pts[i] = a.lerp(b, (double) i / n).add((random.nextDouble() - 0.5) * k, (random.nextDouble() - 0.5) * k, (random.nextDouble() - 0.5) * k);
        }
        line(pts, half, glow, body, hot);
    }

    private record Line(Vec3[] pts, float half, float[] glow, float[] body, float[] hot) {
    }

    private final List<Line> lines = new ArrayList<>();

    /** A line of light through these points: a wide glow, its coloured body, a white-hot thread down the middle. */
    private void line(Vec3[] pts, float half, float[] glow, float[] body, float[] hot) {
        this.lines.add(new Line(pts, half, glow, body, hot));
    }

    /** Draws the lines asked for so far, all of them a layer at a time (each change of layer costs). */
    private void drawLines() {
        VertexConsumer glow = light(LIGHT);
        for (Line line : this.lines) {
            strips(glow, true, line.pts, line.half * 3.4F, line.glow);
        }
        VertexConsumer body = body();
        for (Line line : this.lines) {
            strips(body, false, line.pts, line.half * 1.35F, line.body);
        }
        VertexConsumer hot = light(LIGHT);
        for (Line line : this.lines) {
            strips(hot, true, line.pts, line.half * 0.7F, line.hot);
        }
        this.lines.clear();
    }

    private void strip(VertexConsumer vc, boolean bothWays, Vec3 a, Vec3 b, float half, float[] c) {
        // (in lengths: facing whoever's looking all along it, however near one end of it they are)
        int n = Mth.clamp((int) (a.distanceTo(b) / 10.0), 1, 20);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            pts[i] = a.lerp(b, (double) i / n);
        }
        strips(vc, bothWays, pts, half, c);
    }

    /** One strip through all of them, facing whoever's looking, its joints closed. */
    private void strips(VertexConsumer vc, boolean bothWays, Vec3[] pts, float half, float[] c) {
        Vec3 side = null;
        for (int i = 0; i < pts.length; i++) {
            Vec3 along = pts[Math.min(i + 1, pts.length - 1)].subtract(pts[Math.max(i - 1, 0)]);
            Vec3 across = along.cross(this.eye.subtract(pts[i]));
            Vec3 next = across.lengthSqr() < 1.0E-8 ? (side != null ? side : level(along.normalize()).scale(half)) : across.normalize().scale(half);
            if (side != null) {
                if (next.dot(side) < 0.0) {
                    next = next.reverse();
                }
                Vec3 p = pts[i - 1];
                Vec3 q = pts[i];
                quad(vc, p.subtract(side), p.add(side), q.add(next), q.subtract(next), 0.0F, 1.0F, c);
                if (bothWays) {
                    quad(vc, q.subtract(next), q.add(next), p.add(side), p.subtract(side), 0.0F, 1.0F, c);     // (its back's not drawn)
                }
            }
            side = next;
        }
    }

    /** Godzilla's column: square ones nested, each turned about it. */
    private void column(VertexConsumer vc, Vec3 a, Vec3 b, Vec3 across, Vec3 up, float red, float green, float blue) {
        float[] c = {red, green, blue};
        for (double turn : TURNS) {
            Vec3[] corner = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(turn + 45.0 + 90.0 * i);
                corner[i] = across.scale(Math.sqrt(2.0) * Math.cos(angle)).add(up.scale(Math.sqrt(2.0) * Math.sin(angle)));
            }
            for (int i = 0; i < 4; i++) {
                Vec3 p = corner[i];
                Vec3 q = corner[(i + 1) % 4];
                // (the middle of the gradient: all of a face as bright)
                quad(vc, a.add(p), a.add(q), b.add(q), b.add(p), 0.47F, 0.53F, c);
            }
            quad(vc, b.add(corner[0]), b.add(corner[1]), b.add(corner[2]), b.add(corner[3]), 0.47F, 0.53F, c);
            quad(vc, a.add(corner[3]), a.add(corner[2]), a.add(corner[1]), a.add(corner[0]), 0.47F, 0.53F, c);
        }
    }

    /** A round blaze of light, facing whoever's looking. */
    private void flare(ResourceLocation texture, Vec3 at, float size, float k) {
        Vec3 to = this.eye.subtract(at);
        if (to.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 dir = to.normalize();
        Vec3 right = level(dir).scale(size);
        Vec3 up = dir.cross(right).normalize().scale(size);
        VertexConsumer vc = light(texture);
        Vec3[] corner = {at.subtract(right).subtract(up), at.add(right).subtract(up), at.add(right).add(up), at.subtract(right).add(up)};
        for (int way = 0; way < 2; way++) {
            for (int i = 0; i < 4; i++) {
                int c = way == 0 ? i : 3 - i;
                vertex(vc, corner[c], c == 0 || c == 3 ? 0.0F : 1.0F, c < 2 ? 1.0F : 0.0F, k, k, k);
            }
        }
    }

    /** p0, p1 across its start, p2, p3 back across its end; u0 to u1 across it. */
    private void quad(VertexConsumer vc, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float u1, float[] c) {
        vertex(vc, p0, u0, 0.1F, c[0], c[1], c[2]);
        vertex(vc, p1, u1, 0.1F, c[0], c[1], c[2]);
        vertex(vc, p2, u1, 0.9F, c[0], c[1], c[2]);
        vertex(vc, p3, u0, 0.9F, c[0], c[1], c[2]);
    }

    private void vertex(VertexConsumer vc, Vec3 p, float u, float v, float red, float green, float blue) {
        Matrix4f at = this.pose.pose();
        Matrix3f normal = this.pose.normal();
        vc.vertex(at, (float) p.x, (float) p.y, (float) p.z).color(red, green, blue, 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }
}
