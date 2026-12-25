package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStormScript;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What King Ghidorah throws up on his way out of his storm and into it, client side, by the clock of what he's doing
 * (entity.KingGhidorahStormScript): vapour dragged along with him through the clouds and off the tips of his wings, the
 * ground's own dust flattened out under his braking wingbeat, and his landing's dust, shockwave, earth and leaves.
 */
public final class StormKingEffects {
    /** From his feet to his wings' joints, and out to their tips (blocks; measured on his clips). */
    private static final double WINGS_UP = 40.0;
    private static final double WING_TIP = 62.0;

    private StormKingEffects() {
    }

    /** Every tick, while he's at any of it. */
    static void tick(ClientLevel level, KingGhidorahEntity g) {
        KingGhidorahStormScript s = g.stormScript();
        if (!s.active() || s.unseen()) {
            return;
        }
        int action = g.getAction();
        int t = g.getActionTicks();
        int[] at = s.moments();
        boolean comes = action == KingGhidorahEntity.ACTION_STORM_ENTRANCE || action == KingGhidorahEntity.ACTION_STORM_ARRIVE;
        RandomSource r = level.random;
        if (s.parting()) {
            vapour(level, g, r);
        }
        if (comes || action == KingGhidorahEntity.ACTION_STORM_PLUNGE) {
            double u = (t - at[0]) / (double) Math.max(1, at[1] - at[0]);
            double up = g.getY() - s.landsAt().y;
            if (u > 0.72 && u < 1.0 && up < 45.0) {
                wash(level, s.landsAt(), r, 1.0 - up / 60.0);
            }
            if (t == at[1]) {
                land(level, s.landsAt(), r, comes ? 1.0F : 0.75F);
            }
        } else if (action == KingGhidorahEntity.ACTION_STORM_DEPART) {
            int off = (int) Math.round(at[0] * com.npjt25.godzillaminusone.storm.StormPlan.OFF_AT);
            if (t == off) {
                Fx.groundRing(s.comesFrom(), 46.0F, 16, 0x90FFFFFF);
            }
            if (t >= off - 3 && t < off + 26) {
                wash(level, s.comesFrom(), r, 1.0 - (t - off) / 34.0);
            }
        }
    }

    /** Shreds of cloud dragged along with him, and thin lines of it off his wing tips. */
    private static void vapour(ClientLevel level, KingGhidorahEntity g, RandomSource r) {
        float deep = StormClient.hides(g.position().add(0.0, 34.0, 0.0));
        if (deep <= 0.0F) {
            return;
        }
        Vec3 went = g.position().subtract(g.xo, g.yo, g.zo);
        Vec3 fwd = Vec3.directionFromRotation(0.0F, g.yBodyRot);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        for (int i = 0, n = StormClient.count(7, 0.4 + 0.6 * deep); i < n; i++) {
            Vec3 at = g.position().add(right.scale((r.nextDouble() - 0.5) * 90.0)).add(fwd.scale((r.nextDouble() - 0.5) * 50.0)).add(0.0, 10.0 + r.nextDouble() * 46.0, 0.0);
            Fx.of(ModParticles.SMOKE).at(at).velocity(went.x * 0.55, went.y * 0.55, went.z * 0.55).life(26 + r.nextInt(26)).size(6.0F, 15.0F)
                    .friction(0.93F).soft().clearOfCamera(14.0F).colors(0.0F, 0x006C7580, 0.2F, 0x706C7580, 1.0F, 0x006C7580).spawn();
        }
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0, n = StormClient.count(2, 1.0); i < n; i++) {
                Vec3 tip = g.position().subtract(went.scale(r.nextDouble())).add(right.scale(side * WING_TIP)).add(0.0, WINGS_UP, 0.0);
                Fx.of(ModParticles.SMOKE).at(tip).velocity(went.x * 0.1, went.y * 0.1, went.z * 0.1).life(30 + r.nextInt(16)).size(1.6F, 4.6F)
                        .friction(0.95F).soft().colors(0.0F, 0xA0C4CCD4, 1.0F, 0x00A0A8B0).spawn();
            }
        }
    }

    /** The wind of his wings on the ground: dust, and what grows there, driven outwards low over it. */
    private static void wash(ClientLevel level, Vec3 under, RandomSource r, double how) {
        for (int i = 0, n = StormClient.count(9, Mth.clamp(how, 0.0, 1.0)); i < n; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = 6.0 + r.nextDouble() * 20.0;
            double speed = 0.7 + r.nextDouble() * 0.9;
            Vec3 at = ground(level, under.x + Math.cos(a) * d, under.z + Math.sin(a) * d);
            Fx.of(ModParticles.SMOKE).at(at.add(0.0, 0.8, 0.0)).velocity(Math.cos(a) * speed, 0.03, Math.sin(a) * speed).life(24 + r.nextInt(24))
                    .size(2.0F, 7.0F).friction(0.93F).soft().clearOfCamera(6.0F).colors(0.0F, dust(level, at, 0x80), 1.0F, dust(level, at, 0x00)).spawn();
            if (i % 2 == 0) {
                bits(level, at, Math.cos(a) * speed * 0.5, 0.25 + r.nextDouble() * 0.3, Math.sin(a) * speed * 0.5);
            }
        }
    }

    /** Down he comes: once. */
    private static void land(ClientLevel level, Vec3 at, RandomSource r, float hard) {
        double dust = Config.LANDING_DUST.get() * hard;
        float ring = (float) (Config.LANDING_SHOCKWAVE.get() * hard);
        if (ring > 1.0F) {
            Fx.groundRing(at, ring, 22, 0xB0FFFFFF);
            Fx.groundRing(at, ring * 0.6F, 14, 0xC0E8DCC4);
        }
        if (dust > 1.0) {
            for (int i = 0, n = StormClient.count(110, hard); i < n; i++) {
                // (out from under him, rolling along the ground, and stopping about there)
                double a = r.nextDouble() * Mth.TWO_PI;
                double d = 5.0 + r.nextDouble() * 9.0;
                double speed = (dust - d) * 0.075 * (0.5 + 0.5 * r.nextDouble());
                Vec3 from = ground(level, at.x + Math.cos(a) * d, at.z + Math.sin(a) * d);
                Fx.of(ModParticles.SMOKE).at(from.add(0.0, 1.0, 0.0)).velocity(Math.cos(a) * speed, 0.03 + r.nextDouble() * 0.16, Math.sin(a) * speed)
                        .life(70 + r.nextInt(70)).size(4.0F, 12.0F).friction(0.92F).soft().clearOfCamera(8.0F)
                        .colors(0.0F, dust(level, from, 0xD0), 0.4F, dust(level, from, 0x90), 1.0F, dust(level, from, 0x00)).spawn();
            }
        }
        for (int i = 0, n = StormClient.count(150, hard); i < n; i++) {
            // (earth thrown up all round his feet; further out, grass and leaves shaken loose)
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = 3.0 + r.nextDouble() * 12.0;
            Vec3 from = ground(level, at.x + Math.cos(a) * d, at.z + Math.sin(a) * d);
            bits(level, from, Math.cos(a) * (0.3 + r.nextDouble() * 0.7), 0.5 + r.nextDouble() * 1.1, Math.sin(a) * (0.3 + r.nextDouble() * 0.7));
        }
        for (int i = 0, n = StormClient.count(70, hard); i < n; i++) {
            double a = r.nextDouble() * Mth.TWO_PI;
            double d = 14.0 + r.nextDouble() * Math.max(1.0, ring * 0.6);
            double x = at.x + Math.cos(a) * d;
            double z = at.z + Math.sin(a) * d;
            BlockPos top = BlockPos.containing(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) - 1.0, z);
            BlockState on = level.getBlockState(top);
            if (on.getBlock() instanceof LeavesBlock) {
                level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, on), true, x, top.getY() + 0.5 - r.nextInt(3), z,
                        Math.cos(a) * 0.3, 0.2, Math.sin(a) * 0.3);
            } else {
                BlockState above = level.getBlockState(top.above());
                if (!above.isAir() && above.getRenderShape() != RenderShape.INVISIBLE && above.getFluidState().isEmpty()) {
                    level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, above), true, x, top.getY() + 1.4, z,
                            Math.cos(a) * 0.3, 0.35, Math.sin(a) * 0.3);
                }
            }
        }
    }

    private static Vec3 ground(ClientLevel level, double x, double z) {
        return new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)), z);
    }

    private static BlockState under(ClientLevel level, Vec3 at) {
        return level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
    }

    private static void bits(ClientLevel level, Vec3 at, double dx, double dy, double dz) {
        BlockState state = under(level, at);
        if (!state.isAir() && state.getRenderShape() != RenderShape.INVISIBLE) {
            level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), true, at.x, at.y + 0.4, at.z, dx, dy, dz);
        }
    }

    /** The colour of the dust there: the ground's own as a map has it, washed out. */
    private static int dust(ClientLevel level, Vec3 at, int alpha) {
        int c = under(level, at).getMapColor(level, BlockPos.containing(at.x, at.y - 0.5, at.z)).col;
        int red = (c >> 16 & 255) / 2 + 74;
        int green = (c >> 8 & 255) / 2 + 66;
        int blue = (c & 255) / 2 + 56;
        return alpha << 24 | Math.min(255, red) << 16 | Math.min(255, green) << 8 | Math.min(255, blue);
    }
}
