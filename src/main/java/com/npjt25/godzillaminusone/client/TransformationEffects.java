package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.client.render.GhidorahTransformationRenderer;
import com.npjt25.godzillaminusone.client.render.TransformationClip;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Ghidorah's corpse turning into King Ghidorah (GhidorahEntity#isTransforming): its effects on each client, by the
 * server's clock (transformationSeconds), from points on it as it's posed then (TransformationClip's points, baked by
 * tools/make_transformation.py with the rest). Nothing here touches the world.
 *
 * <ul>
 *   <li>Golden sparks coming off it as it glows (as GhidorahTransformationRenderer's glow: none while it lies dead,
 *       from 10 s), and a burst of them at each strike;</li>
 *   <li>electricity crawling up its neck to its head (28 s on), up the new necks as they come (34 s), and between
 *       the spikes along its back and out along its wings as they come through and grow (43 s);</li>
 *   <li>flakes of the old hide as each part of it is shed (its middle and size: the clip's sheds);</li>
 *   <li>dust kicked up from under his feet as he gets up (52 s), and rushing out along the ground as his wings
 *       spread (56.4 s).</li>
 * </ul>
 * All of it thinned out with the game's particle setting.
 */
public final class TransformationEffects {
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.25F), 2.5F);
    private static final DustParticleOptions GOLD_FINE = new DustParticleOptions(new Vector3f(1.0F, 0.9F, 0.5F), 1.2F);
    private static final BlockParticleOption HIDE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState());
    private static final String[] GLOWING = {"chest", "back", "hips", "head_c", "wing_r", "wing_l"};
    /** When its new heads are far enough on to crackle with it (seconds). */
    private static final float SIDE_HEADS = 34.0F;
    /** When its tail has split far enough for each to be lit on its own (seconds). */
    private static final float TAILS = 40.0F;
    private static final float WINGS_SPREAD = 56.4F;

    private TransformationEffects() {
    }

    public static void tick(GhidorahEntity g) {
        if (!(g.level() instanceof ClientLevel level) || !g.isTransforming()) {
            return;
        }
        TransformationClip clip = TransformationClip.get();
        if (clip == null) {
            return;
        }
        float t = g.transformationSeconds(0.0F);
        float last = t - 0.05F;
        float density = density();
        RandomSource r = g.getRandom();

        // sparks, as it glows
        float k = GhidorahTransformationRenderer.glowStrength(t) + GhidorahTransformationRenderer.flare(t);
        int n = count(r, k * 3.0F * density);
        for (int i = 0; i < n; i++) {
            Vec3 p = point(g, clip, glowingPoint(r, t), t).add(r.nextGaussian() * 3.0, r.nextGaussian() * 3.0, r.nextGaussian() * 3.0);
            add(level, i % 2 == 0 ? GOLD : ParticleTypes.ELECTRIC_SPARK, p, r.nextGaussian() * 0.15, 0.05 + r.nextDouble() * 0.2,
                    r.nextGaussian() * 0.15);
        }
        // each strike: a burst
        for (float s : clip.strikes()) {
            if (last < s && s <= t) {
                burst(level, g, clip, t, r, density);
            }
        }
        // electricity crawling through it
        if (t >= 28.0F && t < 58.5F && r.nextFloat() < 0.45F * density) {
            String[] arc = arc(r, t);
            arc(level, point(g, clip, arc[0], t), point(g, clip, arc[1], t), r);
        }
        // the old hide shed
        for (TransformationClip.Shed shed : clip.sheds()) {
            if (last < shed.time() && shed.time() <= t) {
                shed(level, g, shed, r, density);
            }
        }
        // getting up: dust from under his feet; his wings spreading: dust rushing out along the ground
        if (t >= 52.0F && t < 58.5F && r.nextFloat() < 0.6F) {
            for (String foot : new String[] {"foot_r", "foot_l"}) {
                feet(level, point(g, clip, foot, t), r, density, 4);
            }
        }
        if (last < WINGS_SPREAD && WINGS_SPREAD <= t) {
            ring(level, g, r, density);
        }
    }

    /** Where a point on it is now, in the world. */
    private static Vec3 point(GhidorahEntity g, TransformationClip clip, String name, float t) {
        TransformationClip.Point point = clip.point(name);
        if (point == null) {
            return g.position();
        }
        float[] p = point.at(t);
        return world(g, p[0], p[1], p[2]);
    }

    /**
     * A point in the model (model units, as it's built: x his right, y up, z behind him) in the world: at King
     * Ghidorah's scale (as it's drawn), turned the way its body lies.
     */
    static Vec3 world(GhidorahEntity g, double x, double y, double z) {
        double s = KingGhidorahEntity.RENDER_SCALE / 16.0;
        double lx = -x * s;
        double ly = y * s;
        double lz = -z * s;
        float yaw = g.yBodyRot * Mth.DEG_TO_RAD;
        double c = Mth.cos(yaw);
        double sn = Mth.sin(yaw);
        return g.position().add(lx * c - lz * sn, ly, lx * sn + lz * c);
    }

    private static String glowingPoint(RandomSource r, float t) {
        int i = r.nextInt(GLOWING.length + 4);
        if (i < GLOWING.length) {
            return GLOWING[i];
        }
        if (t >= SIDE_HEADS && i < GLOWING.length + 2) {
            return i == GLOWING.length ? "head_l" : "head_r";
        }
        if (t >= TAILS) {
            return i % 2 == 0 ? "tail_r" : "tail_l";
        }
        return "chest";
    }

    /** The two points an arc runs between now: up its necks; then along its back and out along its wings. */
    private static String[] arc(RandomSource r, float t) {
        int choices = t < SIDE_HEADS ? 2 : t < 43.0F ? 4 : 8;
        return switch (r.nextInt(choices)) {
            case 0 -> new String[] {"chest", "head_c"};
            case 1 -> new String[] {"back", "chest"};
            case 2 -> new String[] {"chest", "head_l"};
            case 3 -> new String[] {"chest", "head_r"};
            case 4 -> new String[] {"hips", "back"};
            case 5 -> new String[] {"back", "wing_r"};
            case 6 -> new String[] {"back", "wing_l"};
            default -> new String[] {"back", "hips"};
        };
    }

    /** A crooked line of sparks from a to b. */
    private static void arc(ClientLevel level, Vec3 a, Vec3 b, RandomSource r) {
        Vec3 d = b.subtract(a);
        double length = d.length();
        if (length < 0.5) {
            return;
        }
        int steps = Mth.clamp((int) (length / 1.4), 4, 40);
        Vec3 off = Vec3.ZERO;
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            off = off.add(r.nextGaussian() * 0.7, r.nextGaussian() * 0.7, r.nextGaussian() * 0.7).scale(0.8);
            Vec3 p = a.add(d.scale(f)).add(off.scale(Math.sin(Math.PI * f) * 2.0));
            add(level, i % 3 == 0 ? GOLD_FINE : ParticleTypes.ELECTRIC_SPARK, p, 0.0, 0.0, 0.0);
        }
    }

    /** A strike: sparks bursting out all over it. */
    private static void burst(ClientLevel level, GhidorahEntity g, TransformationClip clip, float t, RandomSource r, float density) {
        int n = (int) (40 * density) + 4;
        for (int i = 0; i < n; i++) {
            Vec3 p = point(g, clip, glowingPoint(r, t), t).add(r.nextGaussian() * 4.0, r.nextGaussian() * 3.0, r.nextGaussian() * 4.0);
            add(level, i % 3 == 0 ? GOLD : ParticleTypes.ELECTRIC_SPARK, p, r.nextGaussian() * 0.5, r.nextDouble() * 0.5, r.nextGaussian() * 0.5);
        }
    }

    /** A part of the old hide coming away: flakes of it from all over the part, falling. */
    private static void shed(ClientLevel level, GhidorahEntity g, TransformationClip.Shed shed, RandomSource r, float density) {
        double size = Math.max(1.0, (shed.hx() + shed.hy() + shed.hz()) * KingGhidorahEntity.RENDER_SCALE / 16.0);
        int n = Mth.clamp((int) (size * 3.0 * density), 3, 45);
        Vec3 middle = world(g, shed.x(), shed.y(), shed.z());
        for (int i = 0; i < n; i++) {
            Vec3 p = world(g, shed.x() + (r.nextDouble() * 2.0 - 1.0) * shed.hx(), shed.y() + (r.nextDouble() * 2.0 - 1.0) * shed.hy(),
                    shed.z() + (r.nextDouble() * 2.0 - 1.0) * shed.hz());
            Vec3 out = p.subtract(middle);
            out = out.lengthSqr() > 1.0E-4 ? out.normalize().scale(0.15) : Vec3.ZERO;
            add(level, HIDE, p, out.x, out.y - 0.05, out.z);
            if (i % 4 == 0) {
                add(level, GOLD_FINE, p, out.x * 0.5, 0.05, out.z * 0.5);
            }
        }
    }

    /** Dust kicked up from the ground under a foot. */
    private static void feet(ClientLevel level, Vec3 foot, RandomSource r, float density, int n) {
        BlockPos ground = BlockPos.containing(foot.x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(foot.x), Mth.floor(foot.z)) - 1,
                foot.z);
        BlockState block = level.getBlockState(ground);
        ParticleOptions debris = block.isAir() ? ParticleTypes.POOF : new BlockParticleOption(ParticleTypes.BLOCK, block);
        int count = Math.max(1, (int) (n * density));
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = r.nextDouble() * 5.0;
            Vec3 p = new Vec3(foot.x + Math.cos(a) * d, ground.getY() + 1.1, foot.z + Math.sin(a) * d);
            // (puffs that settle, and the ground's own bits: not smoke, which would rise in white columns up past him)
            add(level, i % 2 == 0 ? ParticleTypes.POOF : debris, p, Math.cos(a) * 0.12, 0.02 + r.nextDouble() * 0.04,
                    Math.sin(a) * 0.12);
        }
    }

    /** Dust rushing out along the ground all round him. */
    private static void ring(ClientLevel level, GhidorahEntity g, RandomSource r, float density) {
        int n = (int) (90 * density) + 10;
        Vec3 at = g.position();
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z)) + 0.6;
        for (int i = 0; i < n; i++) {
            double a = Mth.TWO_PI * i / n + r.nextGaussian() * 0.05;
            double d = 8.0 + r.nextDouble() * 6.0;
            add(level, i % 3 == 0 ? ParticleTypes.POOF : ParticleTypes.CLOUD,
                    new Vec3(at.x + Math.cos(a) * d, y, at.z + Math.sin(a) * d), Math.cos(a) * 0.9, 0.0, Math.sin(a) * 0.9);
        }
    }

    private static float density() {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        return status == ParticleStatus.ALL ? 1.0F : status == ParticleStatus.DECREASED ? 0.45F : 0.12F;
    }

    /** A whole number of them, on average {@code mean}. */
    private static int count(RandomSource r, float mean) {
        int n = (int) mean;
        return n + (r.nextFloat() < mean - n ? 1 : 0);
    }

    private static void add(ClientLevel level, ParticleOptions type, Vec3 p, double vx, double vy, double vz) {
        level.addParticle(type, true, p.x, p.y, p.z, vx, vy, vz);
    }
}
