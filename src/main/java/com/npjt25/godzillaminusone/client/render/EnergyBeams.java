package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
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
 * <p>His gravity beam ({@link #gold}): Godzilla's own beam (one solid column, white-hot at its heart, energy swirling along
 * it, the same flicker) in gold, with forked lightning crackling round it.
 *
 * <p>His anti-gravity beam ({@link #blue}): no column at all, but wisps of bright blue energy twisting round each other,
 * wider and wider apart towards what it has hold of; {@link #wisps} is the same light standing round what floats in it.
 *
 * <p>Everything here is soft-edged by its texture (a gradient across each strip), never by its corners' colours: shader
 * packs give a whole triangle one colour, and would draw it as a flat plank. Each strip faces whoever's looking. Where a
 * beam has to keep its colour against a bright sky (light added to it only whitens), its heart is laid over it, solid; and
 * hides what's behind it: the dust and clouds drawn after it would be painted over it otherwise.
 */
final class EnergyBeams {
    /** Light, brightest down its middle, nothing at its edges: added to what's behind it (black: none). */
    private static final ResourceLocation LIGHT = KingGhidorahRenderer.BEAM_GLOW;
    /** The same, white, its opacity what fades: laid over what's behind it. */
    private static final ResourceLocation BODY = GodzillaMinusOne.id("textures/entity/energy_beam_body.png");
    /** Across his golden beam's solid heart: yellow, then deep gold, then nothing at its edges. */
    private static final ResourceLocation GOLD_BEAM = GodzillaMinusOne.id("textures/entity/energy_beam_gold.png");
    /** Across a wisp's, or a bolt's: white-hot, then its colour, then nothing at its edges. */
    private static final ResourceLocation GOLD_HEART = GodzillaMinusOne.id("textures/entity/energy_heart_gold.png");
    private static final ResourceLocation BLUE_HEART = GodzillaMinusOne.id("textures/entity/energy_heart_blue.png");
    /** A round puff of haze, white, its opacity what fades. */
    private static final ResourceLocation HAZE = GodzillaMinusOne.id("textures/entity/energy_haze.png");
    /** A round blaze of light. */
    private static final ResourceLocation GOLD_FLARE = GodzillaMinusOne.id("textures/entity/gravity_flare.png");
    private static final ResourceLocation BLUE_FLARE = GodzillaMinusOne.id("textures/entity/atomic_flare.png");

    /** Godzilla's beam's flicker (as GGhidorahRenderer's). */
    private static final float[] FLICKER = {1.98F, 2.5F, 2.24F, 2.24F, 2.5F};

    /** How each layer of a strip is coloured: red, green, blue. */
    private static final float[] GOLD_BODY = {1.0F, 0.76F, 0.03F};
    /** (round his lightning: laid over what's behind it, as the haze is) */
    private static final float[] GOLD_GLOW = {1.0F, 0.82F, 0.12F, 0.3F};
    /** (round the beam itself: a golden haze over what's behind it, by day too, where light added to a blue sky is only white) */
    private static final float[] GOLD_HAZE = {1.0F, 0.80F, 0.10F, 0.4F};
    private static final float[] GOLD_BEAM_GLOW = {0.14F, 0.07F, 0.0F};
    private static final float[] BLUE_BODY = {0.10F, 0.46F, 1.0F, 0.26F};
    /** (his anti-gravity beam's heart and wisps: what's behind them shows through a little) */
    private static final float[] SEEN_THROUGH = {1.0F, 1.0F, 1.0F, 0.55F};
    /** How wide his anti-gravity beam is, next to what it was. */
    private static final float BLUE_WIDTH = 0.7F;
    private static final float[] BLUE_GLOW = {0.06F, 0.30F, 0.72F};
    /** (a heart's colours are its texture's own) */
    private static final float[] AS_IT_IS = {1.0F, 1.0F, 1.0F};

    /**
     * With a shader pack on, the light laid on his golden beam, and on its lightning. (Whatever's drawn as glowing, as all
     * of it is without one, a pack adds to what's behind it, solid or not, and yellow and a day's blue sky make white. So
     * with one it's drawn as a beacon's beam is, hiding the sky, and only then is its light added, to its own yellow.)
     */
    private static final float[][] PACK_LIGHT = {{0.62F, 0.50F, 0.03F}, {0.60F, 0.52F, 0.10F}};
    /** How much nearer than what it's laid on that light is drawn (blocks), so it isn't lost in it. */
    private static final double NEARER = 0.35;

    private final PoseStack.Pose pose;
    private final MultiBufferSource buffers;
    /** Where whoever's looking is, from the drawn thing's own place. */
    private final Vec3 eye;
    private final boolean pack = SearchlightRenderer.ShaderPacks.inUse();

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
        // the glow round it, its golden body, and its heart: solid, bright yellow
        strip(light(LIGHT), true, a, b, half * 4.2F, GOLD_BEAM_GLOW);
        if (this.pack) {
            // (no haze: a pack draws what's half clear in stripes)
            strip(this.buffers.getBuffer(Types.PACK_GOLD_BEAM), false, a, b, half * 1.8F, AS_IT_IS);
            strips(this.buffers.getBuffer(Types.GOLD_BEAM), false, nearer(along(a, b)), half * 1.8F, PACK_LIGHT[0]);
        } else {
            strip(body(), false, a, b, half * 3.6F, GOLD_HAZE);
            strip(body(), false, a, b, half * 2.3F, GOLD_BODY);
            strip(this.buffers.getBuffer(Types.GOLD_BEAM), false, a, b, half * 1.5F, AS_IT_IS);
        }
        // energy swirling along it, out from his jaws
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = level(dir);
        Vec3 v = dir.cross(u).normalize();
        int n = Mth.clamp((int) (length / 1.6), 8, 96);
        for (int k = 0; k < 3; k++) {
            Vec3[] pts = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) {
                double f = (double) i / n;
                double angle = k * Mth.TWO_PI / 3.0 + f * length * 0.34 / Math.max(0.5, width) - time * 0.9;
                double r = half * 1.5 * Math.min(1.0, 0.35 + f * 12.0);
                pts[i] = a.add(d.scale(f)).add(u.scale(Math.cos(angle) * r)).add(v.scale(Math.sin(angle) * r));
            }
            line(pts, 0.24F * width, true);
        }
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
            bolt(at, at.add(off), 0.42F, size * 0.13, random, true);
        }
        drawLines();
    }

    /**
     * A bolt of the storm's lightning down to where this is drawn from {@code high} blocks over it: ten jagged lengths of it, thinner as
     * it comes down, two shorter ones forking off; {@code k}: how much of it's left (0 to 1).
     */
    void strike(double high, long seed, float k) {
        RandomSource random = RandomSource.create(seed);
        double lean = 0.10 * high;
        Vec3 top = new Vec3((random.nextDouble() - 0.5) * 2.0 * lean, high, (random.nextDouble() - 0.5) * 2.0 * lean);
        Vec3[] pts = new Vec3[11];
        for (int i = 0; i <= 10; i++) {
            double jag = i == 0 || i == 10 ? 0.0 : 0.075 * high;
            pts[i] = top.lerp(Vec3.ZERO, i / 10.0).add((random.nextDouble() - 0.5) * jag, (random.nextDouble() - 0.5) * jag * 0.4, (random.nextDouble() - 0.5) * jag);
        }
        line(pts, 0.95F * k, true);
        for (int b = 0; b < 2; b++) {
            int from = 3 + b * 3 + random.nextInt(2);
            double a = random.nextDouble() * Mth.TWO_PI;
            double out = high * (0.14 + 0.10 * random.nextDouble());
            Vec3 way = new Vec3(Math.cos(a) * out, -high * (0.13 + 0.07 * random.nextDouble()), Math.sin(a) * out);
            Vec3[] fork = new Vec3[5];
            for (int i = 0; i < 5; i++) {
                double jag = i == 0 ? 0.0 : 0.035 * high;
                fork[i] = pts[from].add(way.scale(i / 4.0)).add((random.nextDouble() - 0.5) * jag, (random.nextDouble() - 0.5) * jag, (random.nextDouble() - 0.5) * jag);
            }
            line(fork, 0.45F * k, true);
        }
        drawLines();
        flare(GOLD_FLARE, new Vec3(0.0, 0.6, 0.0), 8.0F * k, k);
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
                bolt(pts[i], pts[i].add(away.scale(reach)), 0.26F, reach * 0.14, random, true);
            }
        }
        line(pts, 0.36F, true);
    }

    /**
     * His anti-gravity beam from {@code a} to {@code b}: five wisps twisting round each other, closing at his jaws,
     * spreading apart towards what it has hold of. A little of what's behind it shows through it.
     */
    void blue(Vec3 a, Vec3 b, float fade, float time, int which) {
        float width = fade * BLUE_WIDTH;
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        Vec3 dir = d.scale(1.0 / length);
        Vec3 u = level(dir);
        Vec3 v = dir.cross(u).normalize();
        strip(light(LIGHT), true, a, b, 4.2F * width, new float[] {0.04F, 0.16F, 0.40F});
        strip(body(), false, a, b, 2.9F * width, BLUE_BODY);
        strip(heart(false), false, a, b, (0.75F + 0.12F * Mth.sin(time * 1.9F + which)) * width, SEEN_THROUGH);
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
            line(pts, (k % 2 == 0 ? 0.68F : 0.46F) * width, false);
        }
        drawLines(SEEN_THROUGH);
        flare(BLUE_FLARE, a, 3.6F * width, 1.0F);
    }

    /**
     * The same light round what floats in it: a blue haze, and wisps twisting up off the ground, round and round, out to {@code radius}
     * and up to {@code high}; {@code k} (0 to 1): how much of it there is.
     */
    void wisps(float radius, float high, float time, float k, int seed) {
        RandomSource random = RandomSource.create(seed);
        VertexConsumer haze = this.buffers.getBuffer(RenderType.entityTranslucentEmissive(HAZE));
        for (int s = 0; s < 9; s++) {
            double angle = s * 2.4 + time * 0.012;
            double out = radius * (0.25 + 0.6 * random.nextDouble());
            double up = high * k * (0.12 + 0.6 * random.nextDouble());
            blaze(haze, new Vec3(Math.cos(angle) * out, up, Math.sin(angle) * out), radius * (0.45F + 0.3F * random.nextFloat()),
                    new float[] {0.12F, 0.42F, 1.0F, 0.17F * k}, 1);
        }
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
            line(pts, (s % 3 == 0 ? 0.62F : 0.42F) * (0.6F + 0.4F * k), false);
        }
        // thin blue lightning between them, struck anew every other tick
        RandomSource struck = RandomSource.create(seed * 31L + Mth.floor(time / 2.0F));
        for (int s = 0; s < 5; s++) {
            Vec3 p = inside(struck, radius, high * k);
            bolt(p, p.add(new Vec3(struck.nextGaussian(), struck.nextGaussian() * 0.8, struck.nextGaussian()).scale(5.0)), 0.2F, 0.9, struck, false);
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

    private VertexConsumer heart(boolean gold) {
        return this.buffers.getBuffer(!gold ? Types.BLUE : this.pack ? Types.PACK_GOLD : Types.GOLD);
    }

    /** The solid heart of a blue beam, for G-Ghidorah's atomic ones too (white-hot at u 0.5): clouds and smoke behind it stay behind it. */
    static VertexConsumer solidBlue(MultiBufferSource buffers) {
        return buffers.getBuffer(Types.BLUE);
    }

    /** A jagged bolt from a to b: {@code jag} blocks either way at its middle. */
    private void bolt(Vec3 a, Vec3 b, float half, double jag, RandomSource random, boolean gold) {
        int n = Mth.clamp((int) (a.distanceTo(b) / 1.4), 3, 12);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double k = i == 0 || i == n ? 0.0 : jag * 2.0;
            pts[i] = a.lerp(b, (double) i / n).add((random.nextDouble() - 0.5) * k, (random.nextDouble() - 0.5) * k, (random.nextDouble() - 0.5) * k);
        }
        line(pts, half, gold);
    }

    private record Line(Vec3[] pts, float half, boolean gold) {
    }

    private final List<Line> lines = new ArrayList<>();

    /** A line of light through these points: a wide glow, and its solid heart, white-hot down its middle. */
    private void line(Vec3[] pts, float half, boolean gold) {
        this.lines.add(new Line(pts, half, gold));
    }

    /** Draws the lines asked for so far (all gold, or all blue), all of them a layer at a time (each change of layer costs). */
    private void drawLines() {
        drawLines(AS_IT_IS);
    }

    /** ...their hearts tinted (or half clear). */
    private void drawLines(float[] heartColour) {
        if (this.lines.isEmpty()) {
            return;
        }
        boolean gold = this.lines.get(0).gold;
        if (!gold || !this.pack) {
            VertexConsumer glow = gold ? body() : light(LIGHT);
            for (Line line : this.lines) {
                strips(glow, !gold, line.pts, line.half * 3.4F, gold ? GOLD_GLOW : BLUE_GLOW);
            }
        }
        VertexConsumer heart = heart(gold);
        for (Line line : this.lines) {
            strips(heart, false, line.pts, line.half * 1.3F, heartColour);
        }
        if (gold && this.pack) {
            VertexConsumer lit = this.buffers.getBuffer(Types.GOLD);
            for (Line line : this.lines) {
                strips(lit, false, nearer(line.pts), line.half * 1.3F, PACK_LIGHT[1]);
            }
        }
        this.lines.clear();
    }

    /** Only the electric blue light round a beam, from a to b. */
    void glow(Vec3 a, Vec3 b, float half) {
        strip(light(LIGHT), true, a, b, half, BLUE_GLOW);
    }

    private void strip(VertexConsumer vc, boolean bothWays, Vec3 a, Vec3 b, float half, float[] c) {
        strips(vc, bothWays, along(a, b), half, c);
    }

    /** From a to b in lengths (a strip through them faces whoever's looking all along it, however near one end they are). */
    private static Vec3[] along(Vec3 a, Vec3 b) {
        int n = Mth.clamp((int) (a.distanceTo(b) / 10.0), 1, 20);
        Vec3[] pts = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            pts[i] = a.lerp(b, (double) i / n);
        }
        return pts;
    }

    /** The same points, each {@link #NEARER} whoever's looking. */
    private Vec3[] nearer(Vec3[] pts) {
        Vec3[] to = new Vec3[pts.length];
        for (int i = 0; i < pts.length; i++) {
            to[i] = pts[i].add(this.eye.subtract(pts[i]).normalize().scale(NEARER));
        }
        return to;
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

    /** A round blaze of light, facing whoever's looking. */
    private void flare(ResourceLocation texture, Vec3 at, float size, float k) {
        blaze(light(texture), at, size, new float[] {k, k, k}, 2);
    }

    /** The whole of a texture at a point, facing whoever's looking ({@code ways}: 2, its back too, where backs aren't drawn). */
    private void blaze(VertexConsumer vc, Vec3 at, float size, float[] c, int ways) {
        Vec3 to = this.eye.subtract(at);
        if (to.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 dir = to.normalize();
        Vec3 right = level(dir).scale(size);
        Vec3 up = dir.cross(right).normalize().scale(size);
        Vec3[] corner = {at.subtract(right).subtract(up), at.add(right).subtract(up), at.add(right).add(up), at.subtract(right).add(up)};
        for (int way = 0; way < ways; way++) {
            for (int i = 0; i < 4; i++) {
                int n = way == 0 ? i : 3 - i;
                vertex(vc, corner[n], n == 0 || n == 3 ? 0.0F : 1.0F, n < 2 ? 1.0F : 0.0F, c);
            }
        }
    }

    /** p0, p1 across its start, p2, p3 back across its end; u0 to u1 across it. */
    private void quad(VertexConsumer vc, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float u1, float[] c) {
        vertex(vc, p0, u0, 0.1F, c);
        vertex(vc, p1, u1, 0.1F, c);
        vertex(vc, p2, u1, 0.9F, c);
        vertex(vc, p3, u0, 0.9F, c);
    }

    private void vertex(VertexConsumer vc, Vec3 p, float u, float v, float[] c) {
        Matrix4f at = this.pose.pose();
        Matrix3f normal = this.pose.normal();
        vc.vertex(at, (float) p.x, (float) p.y, (float) p.z).color(c[0], c[1], c[2], c.length > 3 ? c[3] : 1.0F).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    /** A beam's heart: as bright whatever the light, and hiding what's behind it (what's drawn after it, too). */
    private static final class Types extends RenderType {
        static final RenderType GOLD_BEAM = heart("gold_beam", EnergyBeams.GOLD_BEAM);
        static final RenderType GOLD = heart("gold", GOLD_HEART);
        static final RenderType BLUE = heart("blue", BLUE_HEART);

        // (with a shader pack on: as a beacon's beam)
        static final RenderType PACK_GOLD_BEAM = beacon("gold_beam", EnergyBeams.GOLD_BEAM);
        static final RenderType PACK_GOLD = beacon("gold", GOLD_HEART);

        private static RenderType beacon(String name, ResourceLocation texture) {
            return create(GodzillaMinusOne.MODID + ":energy_beacon_" + name, DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 16, false, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_DEPTH_WRITE)
                            .createCompositeState(false));
        }

        private static RenderType heart(String name, ResourceLocation texture) {
            return create(GodzillaMinusOne.MODID + ":energy_heart_" + name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 16, true, false,
                    CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                            .setTextureState(new TextureStateShard(texture, false, false))
                            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setCullState(NO_CULL)
                            .setOverlayState(OVERLAY)
                            .setWriteMaskState(COLOR_DEPTH_WRITE)
                            .createCompositeState(false));
        }

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
        }
    }
}
