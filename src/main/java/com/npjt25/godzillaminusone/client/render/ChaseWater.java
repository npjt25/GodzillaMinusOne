package com.npjt25.godzillaminusone.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.EmilyChaseEffects;
import com.npjt25.godzillaminusone.client.EmilyChaseEffects.Crumb;
import com.npjt25.godzillaminusone.client.EmilyChaseEffects.Sea;
import com.npjt25.godzillaminusone.client.EmilyChaseEffects.Splash;
import com.npjt25.godzillaminusone.entity.EmilyChaseState;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity.ChaseView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * The surfaces of the sea Godzilla Minus Zero throws up after an Emily (client.EmilyChaseEffects keeps what's where): the
 * water domed up over him, the rings it's flung out in, the two walls of his bow wave, his fins' wakes, the sheets running
 * off him, his trail of foam. All one see-through texture that tiles (textures/entity/emily_chase_water.png), in the
 * game's own way of drawing see-through things on entities, so shader packs light it as they do those; but leaving no depth
 * behind it, or the spray and mist beyond it would be cut off along its see-through edges.
 */
public final class ChaseWater {
    private static final ResourceLocation WATER = GodzillaMinusOne.id("textures/entity/emily_chase_water.png");
    /** How long his bow wave's walls are, from where he cuts the water back (blocks). */
    public static final double WALL_LONG = 58.0;
    private static final int WALL_PIECES = 18;
    private static final int WALL_ROWS = 4;
    private static final int RING_PIECES = 30;
    private static final int RING_ROWS = 5;

    /** Drawn last frame, all told (for the in-game checks). */
    private static int quads;

    public static int quads() {
        return quads;
    }

    // (what's being drawn with, this frame)
    private static VertexConsumer out;
    private static Matrix4f pose;
    private static Matrix3f normal;
    private static Vec3 eye;
    private static int light;

    public static void draw(RenderLevelStageEvent event, Map<Integer, Sea> seas) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        quads = 0;
        float partialTick = event.getPartialTick();
        double now = EmilyChaseEffects.now(partialTick);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = Types.SEA;
        PoseStack stack = event.getPoseStack();
        out = buffers.getBuffer(type);
        pose = stack.last().pose();
        normal = stack.last().normal();
        eye = event.getCamera().getPosition();
        for (Map.Entry<Integer, Sea> entry : seas.entrySet()) {
            Sea sea = entry.getValue();
            trail(mc.level, sea, now);
            for (Splash s : sea.splashes) {
                light(mc.level, s.x(), s.y(), s.z());
                ring(s, now);
            }
            if (mc.level.getEntity(entry.getKey()) instanceof GodzillaMinusZeroEntity zero) {
                ChaseView view = zero.chaseView(partialTick);
                if (view != null && !view.state().hidden()) {
                    light(mc.level, view.origin().x, view.surface(), view.origin().z);
                    round(sea, view, now, partialTick);
                }
            }
        }
        buffers.endBatch(type);
        out = null;
    }

    private static void light(Level level, double x, double y, double z) {
        light = LevelRenderer.getLightColor(level, BlockPos.containing(x, y + 1.5, z));
    }

    // ------------------------------------------------------------------ round him

    private static void round(Sea sea, ChaseView view, double now, float partialTick) {
        EmilyChaseState state = view.state();
        Vec3 fore = Vec3.directionFromRotation(0.0F, view.yaw());
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        double fast = Mth.clamp(view.speed() / 1.3, 0.0, 1.3);
        if (state == EmilyChaseState.UNDERWATER_APPROACH || state == EmilyChaseState.DORSAL_REVEAL) {
            // the water heaped a little over something that big going by just under it
            double k = state == EmilyChaseState.DORSAL_REVEAL ? 1.0 : view.part() * view.part();
            swell(view.at("neck"), view.surface(), fore, right, 9.0, 24.0, 0.9 * k, 0.32 * k, now);
        }
        if (state == EmilyChaseState.DORSAL_REVEAL || state == EmilyChaseState.SURFACE_BREACH) {
            // ...and domed right up ahead of his head, till it's through
            double up = view.at("crown").y - view.surface();
            double k = Mth.clamp((up + 11.0) / 12.0, 0.0, 1.0) * Mth.clamp((5.0 - up) / 4.0, 0.0, 1.0);
            if (k > 0.0) {
                k = k * k * (3.0 - 2.0 * k);
                swell(view.at("crown"), view.surface(), fore, right, 6.0 + 7.0 * k, 7.0 + 8.0 * k, 7.5 * k, 0.45 + 0.4 * k, now);
            }
        }
        double wave = switch (state) {
            case FORWARD_DIVE -> Mth.clamp((view.part() - 0.5) * 2.0, 0.0, 1.0);
            case SWIM_ACCELERATION, HIGH_SPEED_PURSUIT, BITE_PREPARATION, AFTER_HER -> 1.0;
            case UPWARD_LUNGE -> 1.0 - 0.35 * view.part();
            case BITE_CLOSURE -> 0.65;
            case MISSED_BITE_RECOVERY, SUCCESSFUL_BITE -> 0.65 * (1.0 - view.part());
            default -> 0.0;
        };
        if (wave > 0.02 && fast > 0.05) {
            Vec3 from = cut(view);
            for (int side = -1; side <= 1; side += 2) {
                wall(from, fore, right, side, fast, wave, now, 1.0, 0.62);
                wall(from, fore, right, side, fast, wave, now + 40.0, 0.5, 0.95);       // (thicker, whiter, lower down)
            }
        }
        for (String fin : EmilyChaseEffects.FINS) {
            Vec3 at = EmilyChaseEffects.cut(view, fin);
            if (at != null) {
                fin(at, fore, right, (fin.length() == 1 ? 1.0 : 0.62), Math.max(fast, state == EmilyChaseState.DORSAL_REVEAL ? 0.35 : 0.0), now);
            }
        }
        double wet = sea.sinceBreach < 0.0 ? 0.0 : Math.exp(-(sea.sinceBreach + partialTick) / 38.0);
        boolean biting = state == EmilyChaseState.UPWARD_LUNGE || state == EmilyChaseState.BITE_CLOSURE;
        if (biting) {
            wet = Math.max(wet, 0.8);
        } else if (state == EmilyChaseState.MISSED_BITE_RECOVERY) {
            wet = Math.max(wet, 0.8 * (1.0 - view.part()));
        }
        if (wet > 0.04 && (biting || state == EmilyChaseState.SURFACE_BREACH || state == EmilyChaseState.FORWARD_DIVE || state == EmilyChaseState.MISSED_BITE_RECOVERY)) {
            for (int i = 0; i < EmilyChaseEffects.DRIPS.length; i++) {
                sheet(view.at(EmilyChaseEffects.DRIPS[i]), view.surface(), fore, right, view.speed(), wet, i, now);
            }
        }
    }

    /** Where he cuts the water, swimming: under his throat, at the surface. */
    public static Vec3 cut(ChaseView view) {
        Vec3 chest = view.at("chest");
        Vec3 snout = view.at("snout");
        return new Vec3(Mth.lerp(0.45, chest.x, snout.x), view.surface(), Mth.lerp(0.45, chest.z, snout.z));
    }

    /**
     * His bow wave's wall {@code s} (0 to 1) of the way back along it: how far out its foot is, how high it stands, how far
     * out past its foot its top curls.
     */
    public static double[] wall(double s, double fast, double time, int side) {
        double out = 2.2 + 21.0 * Math.pow(s, 0.72);
        double shape = Mth.clamp(s * 9.0, 0.0, 1.0) * Math.exp(-s * 2.1);
        double ragged = 0.82 + 0.18 * Math.sin(s * 23.0 + time * 9.0 + side) + 0.12 * Math.sin(s * 51.0 - time * 14.0 + side * 2.0);
        double high = (2.2 + 15.5 * fast) * shape * ragged;
        return new double[] {out, high, high * (0.5 + 0.5 * s)};
    }

    private static void wall(Vec3 from, Vec3 fore, Vec3 right, int side, double fast, double much, double now, double tall, double thick) {
        Vec3[][] at = new Vec3[WALL_PIECES + 1][WALL_ROWS + 1];
        float[] fade = new float[WALL_PIECES + 1];
        for (int i = 0; i <= WALL_PIECES; i++) {
            double s = i / (double) WALL_PIECES;
            double[] w = wall(s, fast, now * 0.05, side);
            Vec3 foot = from.add(right.scale(side * w[0])).subtract(fore.scale(s * WALL_LONG));
            for (int j = 0; j <= WALL_ROWS; j++) {
                double v = j / (double) WALL_ROWS;
                at[i][j] = foot.add(right.scale(side * w[2] * v * v * tall)).add(0.0, 0.04 + w[1] * much * tall * Math.sin(v * 1.45), 0.0);
            }
            fade[i] = (float) (thick * much * Mth.clamp(s * 14.0, 0.0, 1.0) * (1.0 - s) * Mth.clamp(0.35 + fast, 0.0, 1.0));
        }
        for (int i = 0; i < WALL_PIECES; i++) {
            float u0 = (float) (i * 0.42 - now * 0.055 * (0.5 + fast));
            float u1 = u0 + 0.42F;
            for (int j = 0; j < WALL_ROWS; j++) {
                float a0 = 1.0F - 0.62F * j / WALL_ROWS;
                float a1 = 1.0F - 0.62F * (j + 1) / WALL_ROWS;
                quad(at[i][j], at[i + 1][j], at[i + 1][j + 1], at[i][j + 1], u0, u1, j * 0.3F, (j + 1) * 0.3F, fade[i] * a0, fade[i + 1] * a0, fade[i + 1] * a1, fade[i] * a1);
            }
        }
    }

    /** The water a fin parts: a low V back from it. */
    private static void fin(Vec3 at, Vec3 fore, Vec3 right, double big, double fast, double now) {
        double length = (3.0 + 9.0 * fast) * big;
        double high = (0.35 + 1.5 * fast) * big;
        for (int side = -1; side <= 1; side += 2) {
            Vec3 last = at;
            Vec3 lastTop = at.add(0.0, high * 0.5, 0.0);
            for (int i = 1; i <= 3; i++) {
                double s = i / 3.0;
                Vec3 foot = at.subtract(fore.scale(s * length)).add(right.scale(side * s * length * 0.42));
                Vec3 top = foot.add(right.scale(side * high * 0.6)).add(0.0, high * (1.0 - s) + 0.05, 0.0);
                float a0 = (float) (0.9 * (1.0 - (i - 1) / 3.0));
                float a1 = (float) (0.9 * (1.0 - s));
                float u = (float) (i * 0.3 - now * 0.06);
                quad(last, foot, top, lastTop, u, u + 0.3F, 0.0F, 0.35F, a0, a1, a1 * 0.45F, a0 * 0.45F);
                last = foot;
                lastTop = top;
            }
        }
    }

    /** The surface heaped up over {@code over}: {@code wide} to each side and {@code far} ahead and behind, {@code high} in the middle. */
    private static void swell(Vec3 over, double surface, Vec3 fore, Vec3 right, double wide, double far, double high, double thick, double now) {
        if (high < 0.03) {
            return;
        }
        Vec3 c = new Vec3(over.x, surface + 0.04, over.z);
        Vec3[] ring = null;
        float inner = 0.0F;
        for (int j = 0; j <= 5; j++) {
            double r = j / 5.0;
            double up = high * Math.pow(Math.cos(r * Mth.HALF_PI), 1.2);
            Vec3[] next = new Vec3[25];
            for (int i = 0; i <= 24; i++) {
                double a = i / 24.0 * Mth.TWO_PI;
                double wobble = 1.0 + 0.05 * Math.sin(a * 5.0 + now * 0.35) + 0.04 * Math.sin(a * 9.0 - now * 0.5);
                next[i] = c.add(right.scale(Math.cos(a) * wide * r * wobble)).add(fore.scale(Math.sin(a) * far * r * wobble)).add(0.0, up, 0.0);
            }
            float outer = (float) (thick * (1.0 - Math.pow(r, 3.0)));
            if (ring != null) {
                for (int i = 0; i < 24; i++) {
                    float v = (float) (r * 1.3 - now * 0.012);
                    quad(ring[i], ring[i + 1], next[i + 1], next[i], i * 0.25F, (i + 1) * 0.25F, v - 0.26F, v, inner, inner, outer, outer);
                }
            }
            ring = next;
            inner = outer;
        }
    }

    /** A sheet of it hanging from {@code top} down to the sea, blown back as he goes, thinning. */
    private static void sheet(Vec3 top, double surface, Vec3 fore, Vec3 right, double speed, double wet, int which, double now) {
        double fall = top.y - surface;
        if (fall < 2.0) {
            return;
        }
        double wide = (1.0 + (which * 37 % 5) * 0.35) * (0.5 + 0.7 * wet);
        double long1 = Math.min(fall, 5.0 + 24.0 * wet);
        Vec3 l = null;
        Vec3 r = null;
        float a = 0.0F;
        for (int j = 0; j <= 5; j++) {
            double k = j / 5.0;
            double down = long1 * k;
            // (what's been falling longer has been left further behind)
            double behind = speed * Math.sqrt(down / 0.04) * 0.5;
            double sway = Math.sin(now * 0.3 + which * 1.7 + k * 4.0) * 0.35 * k;
            Vec3 c = top.subtract(fore.scale(behind)).add(right.scale(sway)).subtract(0.0, down, 0.0);
            Vec3 half = right.scale(wide * (0.6 + 0.9 * k));
            float next = (float) (0.75 * wet * (1.0 - k * k));
            if (l != null) {
                float v = (float) (k * long1 / 9.0 - now * 0.07);
                float dv = (float) (long1 / 45.0);
                quad(l, r, c.add(half), c.subtract(half), 0.0F, 0.35F, v - dv, v, a, a, next, next);
            }
            l = c.subtract(half);
            r = c.add(half);
            a = next;
        }
    }

    /** A ring of water flung up and out, falling back; and the foam it leaves. */
    private static void ring(Splash s, double now) {
        double age = now - s.born();
        double u = age / s.life();
        if (u < 0.0 || u >= 1.0) {
            return;
        }
        Vec3 fore = Vec3.directionFromRotation(0.0F, s.yaw());
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        // (carried on with him less and less)
        double went = age * (1.0 - 0.5 * u);
        Vec3 c = new Vec3(s.x() + s.vx() * went, s.y() + 0.04, s.z() + s.vz() * went);
        double t = Math.min(1.0, u / 0.85);
        double rise = 4.0 * t * (1.0 - t);
        double foot = 0.45 + 0.65 * Math.sqrt(u);
        float thick = (float) Math.pow(1.0 - u, 0.8);
        Vec3[][] at = new Vec3[RING_PIECES + 1][RING_ROWS + 1];
        for (int i = 0; i <= RING_PIECES; i++) {
            int n = i % RING_PIECES;
            double a = n / (double) RING_PIECES * Mth.TWO_PI;
            double jag = 0.55 + 0.45 * hash(s.seed(), n) + 0.25 * Math.sin(a * 3.0 + s.seed());
            double high = s.high() * Math.max(0.15, jag) * rise * (0.75 + 0.35 * Math.abs(Math.cos(a)));
            double spread = foot + (0.25 + 0.55 * hash(s.seed() + 31, n)) * t;
            for (int j = 0; j <= RING_ROWS; j++) {
                double v = j / (double) RING_ROWS;
                double r = Mth.lerp(Math.pow(v, 1.5), foot, spread);
                at[i][j] = c.add(right.scale(Math.cos(a) * s.aside() * r)).add(fore.scale(Math.sin(a) * s.ahead() * r)).add(0.0, high * (1.0 - Math.pow(1.0 - v, 1.7)), 0.0);
            }
        }
        for (int i = 0; i < RING_PIECES; i++) {
            float u0 = i * 0.34F;
            for (int j = 0; j < RING_ROWS; j++) {
                float a0 = thick * (0.95F - 0.6F * j / RING_ROWS);
                float a1 = thick * (0.95F - 0.6F * (j + 1) / RING_ROWS);
                float v = (float) (j * 0.32 - age * 0.02);
                quad(at[i][j], at[i + 1][j], at[i + 1][j + 1], at[i][j + 1], u0, u0 + 0.34F, v, v + 0.32F, a0, a0, a1, a1);
            }
            // the foam on the water inside it and round it
            double a = i / (double) RING_PIECES * Mth.TWO_PI;
            double b = (i + 1) / (double) RING_PIECES * Mth.TWO_PI;
            Vec3 p = right.scale(Math.cos(a) * s.aside()).add(fore.scale(Math.sin(a) * s.ahead()));
            Vec3 q = right.scale(Math.cos(b) * s.aside()).add(fore.scale(Math.sin(b) * s.ahead()));
            double edge = foot * 1.35;
            quad(c.add(p.scale(0.1)), c.add(q.scale(0.1)), c.add(q.scale(foot)), c.add(p.scale(foot)), u0, u0 + 0.34F, 0.0F, 0.9F, thick * 0.55F, thick * 0.55F, thick * 0.9F,
                    thick * 0.9F);
            quad(c.add(p.scale(foot)), c.add(q.scale(foot)), c.add(q.scale(edge)), c.add(p.scale(edge)), u0, u0 + 0.34F, 0.9F, 1.3F, thick * 0.9F, thick * 0.9F, 0.0F, 0.0F);
        }
    }

    /** Where he's been: churned white down the middle, a line of foam spreading out each side. */
    private static void trail(Level level, Sea sea, double now) {
        Crumb last = null;
        int i = 0;
        for (Crumb c : sea.trail) {
            if (last != null && i++ % 3 != 0) {
                continue;           // (a piece every three ticks is plenty)
            }
            if (last != null && now - c.born < EmilyChaseEffects.TRAIL) {
                if ((i & 7) == 1 || i < 3) {
                    light(level, c.x, c.y, c.z);
                }
                double a = Math.max(0.0, 1.0 - (now - last.born) / EmilyChaseEffects.TRAIL);
                double b = Math.max(0.0, 1.0 - (now - c.born) / EmilyChaseEffects.TRAIL);
                strip(last, c, now, 0.0, last.wide * (1.0 + 0.5 * (1.0 - a)), c.wide * (1.0 + 0.5 * (1.0 - b)), 0.0, (float) (0.62 * last.strength * a), (float) (0.62 * c.strength * b));
                for (int side = -1; side <= 1; side += 2) {
                    double outA = side * (last.wide + (1.0 - a) * 26.0 * last.strength);
                    double outB = side * (c.wide + (1.0 - b) * 26.0 * c.strength);
                    strip(last, c, now, outA, 1.2 + 2.2 * (1.0 - a), 1.2 + 2.2 * (1.0 - b), outB, (float) (0.85 * last.strength * a), (float) (0.85 * c.strength * b));
                }
            }
            last = c;
        }
    }

    private static void strip(Crumb a, Crumb b, double now, double outA, double wideA, double wideB, double outB, float thickA, float thickB) {
        double lift = 0.05;
        Vec3 ca = new Vec3(a.x + a.rx * outA, a.y + lift, a.z + a.rz * outA);
        Vec3 cb = new Vec3(b.x + b.rx * outB, b.y + lift, b.z + b.rz * outB);
        // (by when it was laid: the foam lies still on the water, he's what moves)
        float v0 = (float) (a.born * 0.06 % 64.0);
        float v1 = (float) (b.born * 0.06 % 64.0);
        if (v1 > v0) {
            v1 -= 64.0F;
        }
        float w = (float) Math.max(0.25, wideA / 12.0);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 ea = ca.add(a.rx * wideA * side, 0.0, a.rz * wideA * side);
            Vec3 eb = cb.add(b.rx * wideB * side, 0.0, b.rz * wideB * side);
            quad(ca, cb, eb, ea, v0, v1, 0.5F, 0.5F + w * side, thickA, thickB, 0.0F, 0.0F);
        }
    }

    private static double hash(int seed, int n) {
        int h = seed * 374761393 + n * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
    }

    /** One piece: its corners in turn, how much of the texture it has along (u) and across (v), and how thick it is at each. */
    private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1, float v0, float v1, float ta, float tb, float tc, float td) {
        if (ta < 0.02F && tb < 0.02F && tc < 0.02F && td < 0.02F) {
            return;
        }
        quads++;
        vertex(a, u0, v0, ta);
        vertex(b, u1, v0, tb);
        vertex(c, u1, v1, tc);
        vertex(d, u0, v1, td);
    }

    private static void vertex(Vec3 p, float u, float v, float thick) {
        out.vertex(pose, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).color(0.93F, 0.97F, 1.0F, Mth.clamp(thick, 0.0F, 1.0F)).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, 0.0F, 1.0F, 0.0F).endVertex();
    }

    private static final class Types extends RenderType {
        static final RenderType SEA = create(GodzillaMinusOne.MODID + ":chase_water", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 17, true, true,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new TextureStateShard(WATER, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
        }
    }

    private ChaseWater() {
    }
}
