package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The sea round a Godzilla in it, from what this client sees of him: bubbles trailing off him under water and the surface
 * working over him; a bow wave as he swims at it; the sea pouring off him as he comes up out of it, and churning where he
 * went under; sand stirred up off the bottom; and, for whoever's under water themselves, a rumble far off now and then.
 * (Not in the Emily's and the Takao's battles: those have their own.)
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, value = Dist.CLIENT)
public final class OceanEffects {
    private static final double SEEN_WITHIN = 220.0;
    private static final Map<GodzillaEntity, Sea> SEAS = new WeakHashMap<>();
    private static int quiet = 200;

    private static final class Sea {
        /** How far his back is under the surface (blocks; less than 0: out of it), a tick ago. */
        double under = Double.NaN;
        int pouring;
        int churning;
        Vec3 churnedAt = Vec3.ZERO;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        GodzillaEntity moving = null;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof GodzillaEntity him && !him.inChase() && him.battle() == null) {
                double away = him.position().distanceTo(eye);
                if (away < SEEN_WITHIN) {
                    around(mc.level, him, Mth.clamp(1.4 - away / 140.0, 0.2, 1.0));
                    moving = him.isInWater() && pace(him) > 0.05 ? him : moving;
                }
            }
        }
        if (quiet > 0) {
            quiet--;
        } else if (moving != null && mc.player.isUnderWater()) {
            quiet = 260 + mc.level.random.nextInt(400);
            // (from his way, but near enough to be heard)
            Vec3 at = eye.add(moving.position().subtract(eye).normalize().scale(12.0));
            mc.level.playLocalSound(at.x, at.y, at.z, ModSounds.EMILY_CHASE_RUMBLE.get(), SoundSource.AMBIENT, 0.35F, 0.55F + mc.level.random.nextFloat() * 0.1F, false);
        }
    }

    private static double pace(GodzillaEntity him) {
        return Math.min(3.0, Math.hypot(him.getX() - him.xo, him.getZ() - him.zo));
    }

    private static void around(ClientLevel level, GodzillaEntity him, double much) {
        Sea sea = SEAS.computeIfAbsent(him, h -> new Sea());
        RandomSource random = level.random;
        double surface = surface(level, him);
        double scale = him.bodyScale();
        double top = him.getY() + him.getBbHeight();
        double before = sea.under;
        sea.under = surface - top;          // (NaN: not in water)
        boolean wet = !Double.isNaN(sea.under);
        if (wet && before < 0.5 && sea.under >= 0.5 || !Double.isNaN(before) && wet && sea.under - before > 0.4) {
            sea.churning = 60;
            sea.churnedAt = new Vec3(him.getX(), surface, him.getZ());
        }
        if (!Double.isNaN(before) && (wet ? before - sea.under > 0.12 && sea.under < 1.0 : before > -him.getBbHeight() * 0.8)) {
            sea.pouring = 70;
        }
        Vec3 fore = Vec3.directionFromRotation(0.0F, him.yBodyRot);
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        double pace = pace(him);
        if (wet) {
            boolean lying = him.isSwimmingAtSurface() && !him.isReared();
            if (pace > 0.04) {
                bubbles(level, him, fore, right, surface, lying, much * (1.0 + 5.0 * pace), random);
                sand(level, him, right, much * pace, random);
            }
            if (sea.under > 1.0) {
                working(level, him, fore, right, surface, lying, much * (0.6 + 4.0 * pace) * Mth.clamp(1.3 - sea.under / 40.0, 0.0, 1.0), random);
            } else if (lying && pace > 0.08) {
                bowWave(level, him, fore, right, surface, scale, pace, much, random);
            }
        }
        if (sea.pouring > 0) {
            double from = wet ? surface : him.getY();
            for (int i = Fx.envCount((int) Math.ceil(much * 16.0 * sea.pouring / 70.0)); i > 0 && top > from; i--) {
                Vec3 at = him.position().add(TakaoEffects.spread(random, 5.0 * scale, 0.0, 5.0 * scale));
                level.addParticle(ParticleTypes.FALLING_WATER, true, at.x, Mth.lerp(random.nextDouble(), from, top), at.z, 0.0, 0.0, 0.0);
                if (wet && i % 4 == 0) {
                    level.addParticle(ParticleTypes.SPLASH, true, at.x, surface + 0.1, at.z, 0.0, 0.1, 0.0);
                }
            }
            sea.pouring--;
        }
        if (sea.churning > 0) {
            double left = sea.churning-- / 60.0;
            for (int i = Fx.envCount((int) Math.ceil(much * 5.0 * left)); i > 0; i--) {
                Vec3 off = TakaoEffects.spread(random, 10.0 * scale, 0.0, 10.0 * scale);
                TakaoEffects.foam(level, sea.churnedAt.add(off).add(0.0, 0.05, 0.0), off.scale(0.004), 1.5, 5.0, 50, (float) (0.5 * left), random);
                level.addParticle(ParticleTypes.SPLASH, true, sea.churnedAt.x + off.x, sea.churnedAt.y + 0.1, sea.churnedAt.z + off.z, 0.0, 0.2, 0.0);
            }
        }
    }

    /** Where the water he's in has its surface over him; NaN: he isn't in any. */
    private static double surface(ClientLevel level, GodzillaEntity him) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(him.getX(), him.getY() + 0.5, him.getZ());
        double surface = Double.NaN;
        for (int i = 0; i < 128; i++) {
            FluidState fluid = level.getFluidState(pos);
            if (!fluid.is(FluidTags.WATER)) {
                return surface;
            }
            surface = pos.getY() + fluid.getOwnHeight();
            pos.move(0, 1, 0);
        }
        return surface;
    }

    /** Somewhere along him: lying in the water he's as long as he's tall. */
    private static Vec3 along(GodzillaEntity him, Vec3 fore, Vec3 right, boolean lying, RandomSource random) {
        double scale = him.bodyScale();
        return him.position().add(fore.scale((lying ? Mth.lerp(random.nextDouble(), -26.0, 14.0) : (random.nextDouble() - 0.5) * 8.0) * scale))
                .add(right.scale((random.nextDouble() - 0.5) * 9.0 * scale));
    }

    private static void bubbles(ClientLevel level, GodzillaEntity him, Vec3 fore, Vec3 right, double surface, boolean lying, double many, RandomSource random) {
        for (int i = Fx.envCount((int) Math.ceil(many)); i > 0; i--) {
            Vec3 at = along(him, fore, right, lying, random);
            double y = him.getY() + random.nextDouble() * Math.max(0.5, Math.min(him.getBbHeight(), surface - him.getY() - 0.3));
            if (level.getFluidState(BlockPos.containing(at.x, y, at.z)).is(FluidTags.WATER)) {
                level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, true, at.x, y, at.z, 0.0, 0.05, 0.0);
            }
        }
    }

    /** The surface over him, he himself out of sight under it. */
    private static void working(ClientLevel level, GodzillaEntity him, Vec3 fore, Vec3 right, double surface, boolean lying, double many, RandomSource random) {
        for (int i = Fx.envCount((int) Math.ceil(many * 3.0)); i > 0; i--) {
            Vec3 at = along(him, fore, right, lying, random);
            level.addParticle(random.nextBoolean() ? ParticleTypes.SPLASH : ParticleTypes.FISHING, true, at.x, surface + 0.05, at.z, 0.0, 0.02, 0.0);
            if (i == 1 && random.nextInt(4) == 0) {
                TakaoEffects.foam(level, new Vec3(at.x, surface + 0.05, at.z), Vec3.ZERO, 1.0, 3.5, 40, 0.18F, random);
            }
        }
    }

    /** Off his shoulders to both sides, further and whiter the faster he swims. */
    private static void bowWave(ClientLevel level, GodzillaEntity him, Vec3 fore, Vec3 right, double surface, double scale, double pace, double much, RandomSource random) {
        for (int side = -1; side <= 1; side += 2) {
            for (int i = Fx.envCount((int) Math.ceil(much * 5.0 * pace)); i > 0; i--) {
                Vec3 at = him.position().add(fore.scale(Mth.lerp(random.nextDouble(), 8.0, 15.0) * scale)).add(right.scale(side * (2.5 + random.nextDouble() * 2.0) * scale));
                at = new Vec3(at.x, surface + 0.05, at.z);
                Vec3 out = right.scale(side * (0.05 + 0.25 * pace)).add(fore.scale(pace * 0.3));
                TakaoEffects.foam(level, at, out, 1.2, 4.5, 45, (float) Math.min(0.5, 0.25 + pace * 0.5), random);
                level.addParticle(ParticleTypes.SPLASH, true, at.x, at.y + 0.3 * random.nextDouble(), at.z, out.x, 0.2, out.z);
            }
        }
    }

    /** Stirred up off the bottom, he's that near it. */
    private static void sand(ClientLevel level, GodzillaEntity him, Vec3 right, double many, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(him.getX(), him.getY(), him.getZ());
        for (int down = 0; down < 8; down++, pos.move(0, -1, 0)) {
            BlockState bottom = level.getBlockState(pos);
            if (!bottom.isAir() && bottom.getFluidState().isEmpty() && bottom.getRenderShape() != RenderShape.INVISIBLE) {
                for (int i = Fx.envCount((int) Math.ceil(many * 14.0)); i > 0; i--) {
                    Vec3 at = him.position().add(TakaoEffects.spread(random, 7.0 * him.bodyScale(), 0.0, 7.0 * him.bodyScale()));
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, bottom), true, at.x, pos.getY() + 1.2 + random.nextDouble() * 2.0, at.z,
                            0.0, 0.3, 0.0);
                }
                return;
            }
        }
    }

    private OceanEffects() {
    }
}
