package com.npjt25.godzillaminusone.client.particle;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.client.ClientFx;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.OdoPose;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Java versions of the add-on's Bedrock particle effects (RP/particles/*.json). Sizes, lifetimes and colour
 * gradients follow the Bedrock files; emitter counts are trimmed where the originals would spawn tens of
 * thousands of particles.
 */
public final class Fx {
    static final Map<SimpleParticleType, SpriteSet> SPRITES = new HashMap<>();

    public static void registerSprites(SimpleParticleType type, SpriteSet sprites) {
        SPRITES.put(type, sprites);
    }

    public static Builder of(RegistryObject<SimpleParticleType> type) {
        return new Builder(type.get());
    }

    /** Plain particle for /particle. */
    @Nullable
    public static Particle basic(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        SpriteSet sprites = SPRITES.get(type);
        if (sprites == null) {
            return null;
        }
        Builder builder = new Builder(type).at(x, y, z).velocity(dx, dy, dz).life(40).size(1.0F, 1.5F)
                .colors(0.0F, 0xFFFFFFFF, 1.0F, 0x00FFFFFF);
        return new FxParticle(level, builder, sprites);
    }

    private static final RandomSource RANDOM = RandomSource.create();

    private static double rand(double min, double max) {
        return min + RANDOM.nextDouble() * (max - min);
    }

    // ------------------------------------------------------------------ Godzilla / Shinden keyframes

    /** Handles particle keyframes from the GeckoLib animations (effect names set by tools/convert_addon.py). */
    public static void keyframe(Entity entity, String effect, String locator) {
        if (entity instanceof GodzillaEntity godzilla) {
            Vec3 pos = godzillaLocator(godzilla, locator);
            switch (effect) {
                case "step_dust" -> dust(pos, 12, 1.0F);
                case "step_ring" -> groundRing(pos, 26.0F, 10, 0xA3FFFFFF);
                case "stomp_ring" -> groundRing(pos, 40.0F, 14, 0xA3FFFFFF);
                case "stomp_dust" -> dust(pos, 30, 1.8F);
                case "roar_ring" -> roarRings(pos);
                case "beam_smoke" -> beamSmoke(godzilla, pos);
                case "tail_sweep" -> {
                    // animation.gojira.spin_whip: the tail scours the ground all round him
                    groundRing(godzilla.position(), 64.0F, 12, 0xA3FFFFFF);
                    for (int i = 0; i < 16; i++) {
                        double angle = i / 16.0 * Math.PI * 2;
                        dust(godzilla.position().add(Math.cos(angle) * 24.0, 0.0, Math.sin(angle) * 24.0), 2, 1.2F);
                    }
                }
                case "tail_snap" -> {
                    // ...and cracks like a whip
                    groundRing(godzilla.position(), 80.0F, 8, 0xC0FFFFFF);
                    dust(godzilla.locator(0.0, 0.5, -33.0), 16, 1.6F);
                }
                case "splash" -> {
                    if (locator.equals("y")) {
                        // animation.gojira.swim_bite: the jaws slam into the water
                        splash(godzilla.locator(0.0, GodzillaEntity.SWIM_SINK, GodzillaEntity.SWIM_BITE_REACH), 0.0, 6.0, 40);
                    } else {
                        splash(godzilla.isSwimmingAtSurface() ? godzilla.position().add(0.0, GodzillaEntity.SWIM_SINK * godzilla.bodyScale(), 0.0)
                                : godzilla.position().add(0.0, godzilla.getFluidHeight(FluidTags.WATER), 0.0), 5.0, 10.0, 24);
                    }
                }
                default -> {
                }
            }
        } else if (entity instanceof OdoIslandMonsterEntity odo) {
            switch (effect) {
                case "odo_stomp" -> {
                    Vec3 foot = odo.locator(OdoPose.STOMPING_FOOT.x, 0.2, OdoPose.STOMPING_FOOT.z);
                    groundRing(foot, 14.0F, 10, 0xA3FFFFFF);
                    dust(foot, 10, 0.8F);
                    odoStep(odo, foot, 1.6F);
                }
                case "odo_step" -> {
                    // (which foot, and how hard: 0 creeping, 1 walking, 2 running)
                    boolean running = locator.endsWith("2");
                    odoStep(odo, odo.locator(locator.startsWith("r") ? 2.15 : -2.15, 0.2, running ? 3.6 : 2.2), running ? 1.0F : locator.endsWith("1") ? 0.55F : 0.15F);
                }
                case "odo_skid" -> {
                    // pulling up: his feet dug in
                    if (Config.ODO_ENVIRONMENT.get()) {
                        dust(odo.locator(rand(-2.5, 2.5), 0.1, rand(1.0, 3.5)), 2, 0.5F);
                    }
                }
                case "odo_smoke" -> {
                    // smoke rising off the burnt body
                    Vec3 at = odo.locator(rand(-3.0, 3.0), rand(1.0, 6.0), rand(-16.0, 7.0));
                    of(ModParticles.SMOKE).at(at).velocity(rand(-0.02, 0.02), rand(0.06, 0.14), rand(-0.02, 0.02))
                            .life(60 + RANDOM.nextInt(40)).size(1.5F, 4.5F).friction(0.98F)
                            .colors(0.0F, 0x00303030, 0.2F, 0xB0303030, 1.0F, 0x00505050).spawn();
                }
                default -> {
                }
            }
        } else if (entity instanceof ShindenEntity shinden && effect.equals("gun_flash")) {
            gunFlash(shinden, locator.equals("locator2") ? 0.69 : -0.69);
        }
    }

    /** The Odo Island Monster's foot down: what he's trodden in thrown up, and the ground shaking under anyone near. */
    private static void odoStep(OdoIslandMonsterEntity odo, Vec3 foot, float hard) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !Config.ODO_ENVIRONMENT.get()) {
            return;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double away = eye.distanceTo(foot);
        if (away > 128.0) {
            return;
        }
        if (away < 40.0) {
            double near = 1.0 - away / 40.0;
            ClientFx.shake((float) (0.35 * hard * near * near), 0.3F);
        }
        BlockPos at = BlockPos.containing(foot);
        if (level.getFluidState(at).is(FluidTags.WATER)) {
            splash(new Vec3(foot.x, at.getY() + 1.0, foot.z), 0.5, 2.5, envCount(Math.round(18.0F * hard)));
            return;
        }
        if (hard > 0.3F) {
            dust(foot, envCount(Math.round(4.0F * hard)), 0.45F);
        }
        // (the ground under it, and any plants it came down in or brushed past)
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) {
            BlockState state = level.getBlockState(pos);
            boolean plant = state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE);
            if (state.isAir() || !plant && pos.getY() >= at.getY() || RANDOM.nextFloat() > (plant ? 0.7F : 0.5F)) {
                continue;
            }
            for (int i = envCount(plant ? 4 : 2); i > 0; i--) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + RANDOM.nextDouble(), foot.y + 0.2 + (plant ? rand(0.0, 1.5) : 0.0),
                        pos.getZ() + RANDOM.nextDouble(), rand(-0.15, 0.15), 0.2 * hard, rand(-0.15, 0.15));
            }
        }
    }

    private static Vec3 godzillaLocator(GodzillaEntity g, String locator) {
        return switch (locator) {
            case "st" -> g.locator(GodzillaEntity.FOOT_SIDE, 0.4, GodzillaEntity.FOOT_FORWARD);
            case "st2" -> g.locator(-GodzillaEntity.FOOT_SIDE, 0.4, GodzillaEntity.FOOT_FORWARD);
            // (stomp_1 and stomp_2: where the foot comes down)
            case "foot_r" -> g.locator(GodzillaEntity.STOMP_FOOT_SIDE, 0.4, GodzillaEntity.STOMP_FOOT_FORWARD);
            case "foot_l" -> g.locator(-GodzillaEntity.STOMP_FOOT_SIDE, 0.4, GodzillaEntity.STOMP_FOOT_FORWARD);
            case "y" -> g.locator(0.0, 35.0, 15.7);
            case "locator2" -> g.locator(2.75, 30.0, 0.0);
            case "locator3" -> g.locator(-2.75, 30.0, 0.0);
            default -> g.locator(0.0, 36.0, 8.8);
        };
    }

    /** gojira:step_shockwave: brown dust kicked out along the ground. */
    public static void dust(Vec3 pos, int count, float scale) {
        for (int i = 0; i < count; i++) {
            double angle = rand(0, Math.PI * 2);
            double speed = rand(0.3, 1.6) * scale;
            of(ModParticles.SMOKE).at(pos.add(0, 0.5, 0)).velocity(Math.cos(angle) * speed, rand(0.02, 0.15), Math.sin(angle) * speed)
                    .life(100 + RANDOM.nextInt(60)).size(2.5F * scale, 5.0F * scale).friction(0.88F).spin((float) rand(-0.05, 0.05))
                    .colors(0.0F, 0xC27D5333, 0.28F, 0xFF7F4827, 0.42F, 0x4AAB9769, 0.6F, 0x00F2F2F2).spawn();
        }
    }

    /** goji:mine_shockwave / gojira:shockwave_ground: a flat ring racing across the ground. */
    public static void groundRing(Vec3 pos, float size, int life, int color) {
        of(ModParticles.SHOCKWAVE).at(pos.add(0, 0.3, 0)).life(life).size(1.0F, size).flat()
                .colors(0.0F, color, 0.15F, color, 1.0F, color & 0x00FFFFFF).spawn();
    }

    /** goji:shockwave_range2: rings blasting out of his mouth while he roars (4 a second for 3 seconds). */
    public static void roarRings(Vec3 pos) {
        ClientFx.addEmitter(60, tick -> {
            if (tick % 5 == 0) {
                of(ModParticles.SHOCKWAVE).at(pos).life(10).size(1.0F, 26.0F).additive()
                        .colors(0.0F, 0xA3FFFFFF, 0.15F, 0xA3FFFFFF, 1.0F, 0x00FFFFFF).spawn();
            }
        });
    }

    /** gojira:ray_smoke: smoke pouring off his back as the atomic breath fires, plus blue sparks at the mouth. */
    private static void beamSmoke(GodzillaEntity g, Vec3 pos) {
        Vec3 back = Vec3.directionFromRotation(0.0F, g.yBodyRot).scale(-1.0);
        ClientFx.addEmitter(100, tick -> {
            of(ModParticles.SMOKE).at(pos.add(rand(-1, 1), 5 + rand(-1, 1), rand(-1, 1)))
                    .velocity(back.x * 0.8 + rand(-0.2, 0.2), rand(0.0, 0.3), back.z * 0.8 + rand(-0.2, 0.2))
                    .life(100 + RANDOM.nextInt(40)).size(6.0F, 10.0F).friction(0.95F)
                    .colors(0.0F, 0xC0463921, 0.47F, 0xA0291B10, 0.93F, 0x212A2A2A, 1.0F, 0x002A2A2A).spawn();
        });
        Vec3 mouth = g.beamLine(g.getAimPitch(1.0F))[0];
        for (int i = 0; i < 40; i++) {
            of(ModParticles.BLUE_FLAME).at(mouth).velocity(rand(-0.6, 0.6), rand(-0.6, 0.6), rand(-0.6, 0.6))
                    .life(10 + RANDOM.nextInt(15)).size(1.2F, 0.2F).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFF66CCFF, 1.0F, 0x003399FF).spawn();
        }
        // for as long as the beam lasts his jaws blaze blue, so it plainly pours out of his mouth (Minus Zero's, through
        // both his beams)
        ClientFx.addEmitter(g.beamEndTick() - GodzillaEntity.BEAM_START_TICK, tick -> {
            if (g.isRemoved() || g.getChargeState() != GodzillaEntity.CHARGE_GLOWING) {
                return;
            }
            Vec3[] line = g.beamLine(g.getAimPitch(1.0F));
            Vec3 dir = line[1].subtract(line[0]).normalize();
            of(ModParticles.GLOW).at(line[0]).life(2).size(7.0F, 5.0F).additive()
                    .colors(0.0F, 0xE0CCF2FF, 1.0F, 0x0066CCFF).spawn();
            for (int i = 0; i < 4; i++) {
                Vec3 v = dir.scale(rand(0.4, 1.2)).add(rand(-0.25, 0.25), rand(-0.25, 0.25), rand(-0.25, 0.25));
                of(ModParticles.BLUE_FLAME).at(line[0]).velocity(v.x, v.y, v.z)
                        .life(6 + RANDOM.nextInt(6)).size(1.6F, 0.3F).additive()
                        .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFF66CCFF, 1.0F, 0x003399FF).spawn();
            }
        });
    }

    /**
     * Where an atomic beam (Godzilla's, or one of G-Ghidorah's; {@code scale}: 1, Minus One's) is stopped by a block (a building, a hillside, anything in its way: it doesn't go through), each
     * tick it's there: a blinding blue-white flash, blue fire spraying off it, debris of what it hits and smoke boiling up.
     */
    public static void beamImpact(double scale, Vec3 at, Vec3 normal, BlockState block) {
        beamImpact(scale, at, normal, block, false);
    }

    /** The same, in gold: where one of King Ghidorah's gravity beams strikes. */
    public static void goldBeamImpact(double scale, Vec3 at, Vec3 normal, BlockState block) {
        beamImpact(scale, at, normal, block, true);
    }

    /** A spark flung off a beam at a point of it, up to {@code out} blocks off, bright, then its colour, then gone. */
    public static void beamSpark(Vec3 at, double out, int bright, int colour, int gone) {
        Vec3 off = new Vec3(rand(-1.0, 1.0), rand(-1.0, 1.0), rand(-1.0, 1.0));
        of(ModParticles.GLOW).at(at.add(off.scale(out))).velocity(off.x * 0.12, off.y * 0.12 + 0.02, off.z * 0.12)
                .life(6 + RANDOM.nextInt(8)).size(0.9F, 0.2F).additive().colors(0.0F, bright, 0.35F, colour, 1.0F, gone).spawn();
    }

    /** A mote of blue light drifting up where there's no gravity (King Ghidorah's anti-gravity beam). */
    public static void floatingMote(Vec3 at, Vec3 velocity) {
        of(ModParticles.GLOW).at(at).velocity(velocity.x, velocity.y, velocity.z).life(24 + RANDOM.nextInt(30))
                .size(0.35F + RANDOM.nextFloat() * 0.6F, 0.15F).friction(0.99F).additive()
                .colors(0.0F, 0x0060B8FF, 0.15F, 0xFFD8F4FF, 0.5F, 0xFF4FB4FF, 1.0F, 0x00105CD0).spawn();
    }

    private static void beamImpact(double scale, Vec3 at, Vec3 normal, BlockState block, boolean gold) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float s = (float) scale;
        of(ModParticles.GLOW).at(at).life(3).size(14.0F * s, 9.0F * s).additive()
                .colors(0.0F, gold ? 0xF0FFE9A0 : 0xF0E8F8FF, 1.0F, gold ? 0x00FFB020 : 0x0066CCFF).spawn();
        for (int i = 0; i < 8; i++) {
            Vec3 v = normal.scale(rand(0.4, 1.4) * s).add(rand(-0.9, 0.9) * s, rand(-0.4, 0.9) * s, rand(-0.9, 0.9) * s);
            of(gold ? ModParticles.GLOW : ModParticles.BLUE_FLAME).at(at).velocity(v.x, v.y, v.z).life(8 + RANDOM.nextInt(10))
                    .size(3.0F * s, 0.6F * s).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, gold ? 0xFFFFC032 : 0xFF66CCFF, 1.0F, gold ? 0x00C06A00 : 0x003399FF).spawn();
        }
        if (RANDOM.nextInt(2) == 0) {
            of(ModParticles.SMOKE).at(at.add(normal.scale(2.0 * s))).velocity(normal.x * 0.3 + rand(-0.1, 0.1), rand(0.15, 0.4), normal.z * 0.3 + rand(-0.1, 0.1))
                    .life(80 + RANDOM.nextInt(40)).size(5.0F * s, 12.0F * s).friction(0.96F)
                    .colors(0.0F, 0xC0463921, 0.47F, 0xA0291B10, 0.93F, 0x212A2A2A, 1.0F, 0x002A2A2A).spawn();
        }
        if (!block.isAir()) {
            for (int i = 0; i < 6; i++) {
                Vec3 v = normal.scale(rand(0.3, 0.9)).add(rand(-0.5, 0.5), rand(0.1, 0.8), rand(-0.5, 0.5));
                level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), true,
                        at.x + rand(-1.5, 1.5) * s, at.y + rand(-1.5, 1.5) * s, at.z + rand(-1.5, 1.5) * s, v.x, v.y, v.z);
            }
        }
    }

    private static void splash(Vec3 center, double minRadius, double maxRadius, int count) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = rand(0, Math.PI * 2);
            double r = rand(minRadius, maxRadius);
            double x = center.x + Math.cos(angle) * r;
            double z = center.z + Math.sin(angle) * r;
            level.addAlwaysVisibleParticle(ParticleTypes.SPLASH, true, x, center.y, z, 0.0, 0.3, 0.0);
            level.addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, x, center.y + 0.5, z, rand(-0.05, 0.05), 0.08, rand(-0.05, 0.05));
        }
    }

    /** goji:gun_light + goji:gun_spark at the Shinden's cannon muzzles. */
    private static void gunFlash(ShindenEntity shinden, double side) {
        Vec3 fwd = Vec3.directionFromRotation(shinden.getXRot(), shinden.getYRot());
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x).normalize();
        Vec3 muzzle = shinden.position().add(0.0, 2.76, 0.0).add(fwd.scale(2.6)).add(right.scale(side));
        of(ModParticles.GUNLIGHT).at(muzzle).life(3).size(0.7F, 0.4F).additive().spin(0.9F)
                .colors(0.0F, 0xFFFFD448, 1.0F, 0x66FFFFFF).spawn();
        for (int i = 0; i < 3; i++) {
            Vec3 v = fwd.scale(4.0).add(rand(-0.08, 0.08), rand(-0.08, 0.08), rand(-0.08, 0.08));
            of(ModParticles.GLOW).at(muzzle).velocity(v.x, v.y, v.z).life(10).size(0.18F, 0.12F).additive().friction(1.0F)
                    .colors(0.0F, 0xFFFFFFFF, 0.6F, 0xFFF2A625, 1.0F, 0x00F2A625).spawn();
        }
    }

    /** One round from the Shinsei Maru's Type 93: a muzzle flash and a tracer streaking off along the barrel. */
    public static void boatGun(Vec3 muzzle, float yaw, float pitch) {
        Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
        of(ModParticles.GUNLIGHT).at(muzzle).life(3).size(0.5F, 0.3F).additive().spin(0.9F)
                .colors(0.0F, 0xFFFFD448, 1.0F, 0x66FFFFFF).spawn();
        Vec3 v = dir.scale(5.0);
        of(ModParticles.GLOW).at(muzzle).velocity(v.x, v.y, v.z).life(16).size(0.16F, 0.12F).additive().friction(1.0F)
                .colors(0.0F, 0xFFFFFFFF, 0.5F, 0xFFF2A625, 1.0F, 0x00F2A625).spawn();
        for (int i = 0; i < 3; i++) {
            of(ModParticles.SMOKE).at(muzzle).velocity(dir.x * 0.1 + rand(-0.02, 0.02), 0.02, dir.z * 0.1 + rand(-0.02, 0.02))
                    .life(14).size(0.3F, 0.8F).colors(0.0F, 0x88AAAAAA, 1.0F, 0x00AAAAAA).spawn();
        }
    }

    // ------------------------------------------------------------------ explosions

    /**
     * A tank's shell bursting on what it hits ({@code size} 1; a monster: a bit more), or a tank blowing up (about 2.5):
     * a flash, a ball of fire going to smoke and embers flung out; then, for a few seconds, little puffs of grey smoke
     * drifting up from where it was.
     */
    public static void tankBlast(Vec3 pos, float size) {
        for (int i = 0; i < 2; i++) {
            of(ModParticles.GLOW).at(pos).life(6).size(3.5F * size, 6.0F * size).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFFFC060, 1.0F, 0x00FF6000).spawn();
        }
        for (int i = 0; i < (int) (16 * size); i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(-0.6, 1), rand(-1, 1)).normalize();
            Vec3 start = pos.add(dir.scale(rand(0, 0.7 * size)));
            Vec3 v = dir.scale(rand(0.06, 0.16) * size);
            of(ModParticles.SMOKE).at(start).velocity(v.x, v.y, v.z).life(10 + RANDOM.nextInt(10)).size(1.1F * size, 1.8F * size)
                    .friction(0.85F).spin((float) rand(-0.3, 0.3))
                    .colors(0.0F, 0xFFFFE9A0, 0.2F, 0xFFFF9A1F, 0.45F, 0xFFB33A12, 0.7F, 0xDD4A4440, 1.0F, 0x00333333)
                    .fullBright().spawn();
        }
        for (int i = 0; i < (int) (10 * size); i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(0, 1), rand(-1, 1)).normalize();
            Vec3 v = dir.scale(rand(0.2, 0.45) * Math.sqrt(size));
            of(ModParticles.GLOW).at(pos).velocity(v.x, v.y, v.z).life(12 + RANDOM.nextInt(10)).size(0.18F, 0.08F).additive()
                    .gravity(0.03F).colors(0.0F, 0xFFFFE6A0, 1.0F, 0x00FF5500).spawn();
        }
        // the mini smoke: little grey puffs drifting up from it for a few seconds
        ClientFx.addEmitter((int) (40 + 30 * size), tick -> {
            if (tick % 3 == 0) {
                of(ModParticles.SMOKE).at(pos.add(rand(-0.5, 0.5) * size, rand(0.0, 0.6) * size, rand(-0.5, 0.5) * size))
                        .velocity(rand(-0.015, 0.015), rand(0.03, 0.07), rand(-0.015, 0.015)).life(30 + RANDOM.nextInt(20))
                        .size(0.4F * size, 1.3F * size).friction(0.97F).spin((float) rand(-0.1, 0.1))
                        .colors(0.0F, 0xAA5E5E5E, 0.6F, 0x664A4A4A, 1.0F, 0x00404040).spawn();
            }
        });
    }

    /** animation.gojira.mine: goji:mind_explosion fireball + goji:mine_shockwave ring. */
    public static void mineBlast(Vec3 pos) {
        for (int i = 0; i < 100; i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(-1, 1), rand(-1, 1)).normalize();
            Vec3 start = pos.add(0, 9, 0).add(dir.scale(rand(0, 19)));
            Vec3 v = dir.scale(rand(0.3, 0.5));
            of(ModParticles.SMOKE).at(start).velocity(v.x, v.y, v.z).life(20 + RANDOM.nextInt(20)).size(10.0F, 9.5F)
                    .friction(0.9F).gravity(0.025F).spin((float) rand(-0.3, 0.3))
                    .colors(0.0F, 0x00F2C963, 0.14F, 0xFFFFBB00, 0.36F, 0xFF9A1818, 0.5F, 0xFF656363, 0.67F, 0xFF383838, 0.99F, 0x29000000)
                    .fullBright().spawn();
        }
        for (int i = 0; i < 6; i++) {
            of(ModParticles.GLOW).at(pos.add(rand(-4, 4), rand(2, 10), rand(-4, 4))).life(14).size(8.0F, 18.0F).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFFFAA33, 1.0F, 0x00FF5500).spawn();
        }
        ClientFx.addEmitter(32, tick -> {
            if (tick % 8 == 0) {
                groundRing(pos, 26.0F, 10, 0xA3FFFFFF);
            }
        });
    }

    /**
     * How many of the environment's particles to spawn ({@code n} as the mod has it): the environmentalParticleMultiplier
     * setting, and Minecraft's own Particles setting (Decreased: half; Minimal: a fifth).
     */
    public static int envCount(int n) {
        double k = com.npjt25.godzillaminusone.ClientConfig.ENV_PARTICLES.get();
        switch (Minecraft.getInstance().options.particles().get()) {
            case DECREASED -> k *= 0.5;
            case MINIMAL -> k *= 0.2;
            default -> {
            }
        }
        double v = n * k;
        int whole = (int) v;
        return whole + (RANDOM.nextDouble() < v - whole ? 1 : 0);
    }

    /**
     * The signs of a monster near (FxPacket.SIGNS) round the player at {@code pos}, {@code near} how near he is (0 far,
     * 1 close): dust and grit shaken off the ground and the blocks round them, and leaves off any trees; or
     * ({@code water}) the water round them rippling, bubbles coming up out of it.
     */
    public static void signs(Vec3 pos, boolean water, float near) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        if (water) {
            for (int i = 0, n = envCount(6 + Math.round(18 * near)); i < n; i++) {
                double x = pos.x + rand(-7, 7);
                double z = pos.z + rand(-7, 7);
                at.set(x, pos.y + 1.0, z);
                for (int k = 0; k < 8 && !level.getFluidState(at).is(FluidTags.WATER); k++) {
                    at.move(0, -1, 0);
                }
                if (!level.getFluidState(at).is(FluidTags.WATER)) {
                    continue;
                }
                double y = at.getY() + level.getFluidState(at).getHeight(level, at);
                level.addParticle(ParticleTypes.BUBBLE, x, y - rand(0.3, 2.0), z, 0.0, rand(0.1, 0.3), 0.0);
                if (i % 2 == 0) {
                    level.addParticle(ParticleTypes.SPLASH, x, y + 0.05, z, rand(-0.05, 0.05), 0.1, rand(-0.05, 0.05));
                }
                if (i % 3 == 0) {
                    level.addParticle(ParticleTypes.BUBBLE_POP, x, y + 0.05, z, 0.0, 0.0, 0.0);
                }
            }
            return;
        }
        for (int i = 0, n = envCount(4 + Math.round(14 * near)); i < n; i++) {
            double x = pos.x + rand(-6, 6);
            double z = pos.z + rand(-6, 6);
            // the first solid thing above them (a ceiling, a tree), else the ground at their feet
            at.set(x, pos.y + 1.0, z);
            BlockState above = null;
            for (int k = 0; k < 10; k++) {
                at.move(0, 1, 0);
                BlockState st = level.getBlockState(at);
                if (!st.isAir()) {
                    above = st;
                    break;
                }
            }
            if (above != null) {
                level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, above), x, at.getY() - 0.05, z, 0.0, 0.0, 0.0);
            } else {
                at.set(x, pos.y - 0.5, z);
                BlockState ground = level.getBlockState(at);
                if (!ground.isAir()) {
                    level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, pos.y + 0.1, z,
                            rand(-0.05, 0.05), rand(0.05, 0.2) * (0.5 + near), rand(-0.05, 0.05));
                }
            }
        }
    }

    /**
     * Where his atomic breath's beam tears up the ground (entity.BreathTrench), {@code halfWidth} the trench's half
     * width: a brief flash of its blue light on the ground, the ground thrown up (its own blocks' debris), brown dust
     * rolling out across it and dark smoke rising off the scorched earth. Over water ({@code water}): the sea boils,
     * steam billowing up off it, spray and bubbles.
     */
    public static void trench(Vec3 pos, float halfWidth, boolean water) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float s = Math.min(halfWidth / 4.0F, 3.0F);
        if (!com.npjt25.godzillaminusone.ClientConfig.NO_FLASHING.get()) {
            of(ModParticles.GLOW).at(pos.add(0, 0.8, 0)).life(4).size(10.0F * s, 6.0F * s).additive()
                    .colors(0.0F, 0xC0E8F8FF, 1.0F, 0x0066CCFF).spawn();
        }
        if (water) {
            for (int i = 0, n = envCount(14); i < n; i++) {
                double x = pos.x + rand(-halfWidth, halfWidth);
                double z = pos.z + rand(-halfWidth, halfWidth);
                of(ModParticles.SEA_SPRAY).at(new Vec3(x, pos.y + rand(0.2, 1.5), z)).velocity(rand(-0.05, 0.05), rand(0.15, 0.45), rand(-0.05, 0.05))
                        .life(16 + RANDOM.nextInt(12)).size(0.8F * s, 2.2F * s).friction(0.95F).soft()
                        .colors(0.0F, 0xC0FFFFFF, 0.5F, 0x90F4FAFC, 1.0F, 0x00E8F2F6).spawn();
                if (i % 2 == 0) {
                    level.addAlwaysVisibleParticle(ParticleTypes.SPLASH, true, x, pos.y + 0.2, z, 0.0, 0.4, 0.0);
                    level.addAlwaysVisibleParticle(ParticleTypes.BUBBLE, true, x, pos.y - 0.6, z, 0.0, 0.2, 0.0);
                }
            }
            for (int i = 0, n = envCount(3); i < n; i++) {
                of(ModParticles.SEA_MIST).at(pos.add(rand(-halfWidth, halfWidth), 1.0, rand(-halfWidth, halfWidth)))
                        .velocity(rand(-0.05, 0.05), rand(0.2, 0.4), rand(-0.05, 0.05)).life(60 + RANDOM.nextInt(40))
                        .size(4.0F * s, 10.0F * s).friction(0.95F).soft()
                        .colors(0.0F, 0xB0F4F8FF, 0.5F, 0x70E0E8F0, 1.0F, 0x00E0E8F0).spawn();
            }
            return;
        }
        BlockState block = level.getBlockState(BlockPos.containing(pos).below());
        if (!block.isAir()) {
            for (int i = 0, n = envCount(10); i < n; i++) {
                level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), true,
                        pos.x + rand(-halfWidth, halfWidth), pos.y + rand(0.2, 1.2), pos.z + rand(-halfWidth, halfWidth),
                        rand(-0.6, 0.6), rand(0.4, 1.2), rand(-0.6, 0.6));
            }
        }
        for (int i = 0, n = envCount(4); i < n; i++) {
            double angle = rand(0, Math.PI * 2);
            double speed = rand(0.2, 0.8) * s;
            of(ModParticles.SMOKE).at(pos.add(0, 0.5, 0)).velocity(Math.cos(angle) * speed, rand(0.02, 0.1), Math.sin(angle) * speed)
                    .life(60 + RANDOM.nextInt(40)).size(2.0F * s, 5.0F * s).friction(0.9F)
                    .colors(0.0F, 0xC27D5333, 0.3F, 0xFF7F4827, 0.5F, 0x4AAB9769, 1.0F, 0x00F2F2F2).spawn();
        }
        for (int i = 0, n = envCount(3); i < n; i++) {
            of(ModParticles.SMOKE).at(pos.add(rand(-halfWidth, halfWidth) * 0.6, 1.0, rand(-halfWidth, halfWidth) * 0.6))
                    .velocity(rand(-0.04, 0.04), rand(0.15, 0.35), rand(-0.04, 0.04)).life(90 + RANDOM.nextInt(60))
                    .size(3.0F * s, 9.0F * s).friction(0.97F)
                    .colors(0.0F, 0xC0302822, 0.5F, 0x90282420, 1.0F, 0x00282420).spawn();
        }
        for (int i = 0, n = envCount(4); i < n; i++) {
            of(ModParticles.BLUE_FLAME).at(pos.add(rand(-halfWidth, halfWidth) * 0.5, 0.4, rand(-halfWidth, halfWidth) * 0.5))
                    .velocity(rand(-0.2, 0.2), rand(0.2, 0.6), rand(-0.2, 0.2)).life(8 + RANDOM.nextInt(8))
                    .size(1.2F * s, 0.3F * s).additive().colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFF66CCFF, 1.0F, 0x003399FF).spawn();
        }
    }

    /** The dust of a building come down, by what it was made of (entity.Collapse.Material): wood, glass, metal, concrete, stone, earth, sand. */
    private static final int[] DUST = {0x8A6E50, 0xB8C4C8, 0x6E6A66, 0xA8A49C, 0x8C8880, 0x6B4E36, 0xCDBB86};

    /** ...rolling out from under it at {@code pos}, then hanging there; sand's thinner, and goes further. */
    public static void dustCloud(Vec3 pos, float size, int of) {
        int colour = DUST[Math.floorMod(of, DUST.length)];
        boolean sand = of == 6;
        double wide = 5.0 * size;
        ClientFx.addEmitter(24, tick -> {
            for (int i = envCount(Math.max(1, Math.round((tick < 6 ? 5 : 1) * size))); i > 0; i--) {
                double angle = rand(0, Math.PI * 2);
                double speed = rand(0.1, 0.5) * size * (sand ? 1.4 : 1.0) * (tick < 6 ? 1.0 : 0.3);
                of(ModParticles.SMOKE).at(pos.add(Math.cos(angle) * wide * RANDOM.nextDouble(), rand(0.3, 2.0 + size), Math.sin(angle) * wide * RANDOM.nextDouble()))
                        .velocity(Math.cos(angle) * speed, rand(0.02, 0.1), Math.sin(angle) * speed).life(140 + RANDOM.nextInt(120))
                        .size(2.0F + size, 5.0F + 2.0F * size).friction(0.92F).soft().clearOfCamera(4.0F)
                        .colors(0.0F, colour, 0.08F, (sand ? 0x70 : 0xA8) << 24 | colour, 0.5F, (sand ? 0x30 : 0x58) << 24 | colour, 1.0F, colour).spawn();
            }
        });
    }

    /** Stomps, tail slams, collapsing: a dust ring. */
    public static void stomp(Vec3 pos, float size) {
        groundRing(pos, 30.0F * size, 14, 0xA3FFFFFF);
        dust(pos, (int) (20 * size), size);
    }

    /**
     * The atomic blast's sparks, round its flash, fireball and cloud (client.render.NuclearCloud, which has the flash,
     * the dust wave and the rings too): burning embers flung out of the fireball, and on the ground debris thrown out of
     * the crater.
     */
    public static void atomicBlast(Vec3 pos, boolean grounded) {
        for (int i = 0; i < 80; i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(grounded ? -0.2 : -1, 1), rand(-1, 1)).normalize();
            of(ModParticles.GLOW).at(pos.add(0, 1, 0).add(dir.scale(rand(5, 20)))).velocity(dir.x * 0.6, dir.y * 0.6, dir.z * 0.6)
                    .life(20 + RANDOM.nextInt(60)).size((float) rand(3, 12), 1.0F).additive().spin((float) rand(-0.5, 0.5))
                    .colors(0.0F, 0x00FFFFFF, 0.23F, 0xFFFFFFFF, 0.8F, 0xFFFFA030, 1.0F, 0x00FFFFFF).spawn();
        }
        if (!grounded) {
            return;
        }
        for (int i = 0; i < 60; i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(0.6, 1.6), rand(-1, 1)).normalize();
            double speed = rand(1.0, 3.0);
            of(ModParticles.SMOKE).at(pos.add(0, 2, 0)).velocity(dir.x * speed, dir.y * speed, dir.z * speed)
                    .life(60 + RANDOM.nextInt(40)).size(2.0F, 4.0F).gravity(0.08F).friction(0.98F).collide()
                    .colors(0.0F, 0xFF3A3028, 0.7F, 0xFF2A2420, 1.0F, 0x002A2420).spawn();
        }
    }

    /**
     * Ghidorah's meteor striking the ground at {@code pos} (FxPacket.METEOR), {@code half} its half width: a white flash
     * (none with flashing effects off), a ring of dust rolling out across the ground, the ground's own rock and earth
     * thrown up, burning fragments, and a column of dark smoke and a pall of dust that hang over the crater and settle
     * over the next twenty seconds.
     */
    public static void meteorImpact(Vec3 pos, float half) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float s = Math.min(half / 12.0F, 4.0F);
        if (!com.npjt25.godzillaminusone.ClientConfig.NO_FLASHING.get()) {
            of(ModParticles.GLOW).at(pos.add(0, half * 0.5, 0)).life(10).size(40.0F * s, 90.0F * s).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.4F, 0xC0FFD890, 1.0F, 0x00FF8030).spawn();
        }
        groundRing(pos, 60.0F * s, 30, 0xB0D8C8B0);
        groundRing(pos, 30.0F * s, 18, 0xC0FFFFFF);
        BlockState ground = level.getBlockState(BlockPos.containing(pos).below());
        for (int i = 0, n = envCount(60); i < n; i++) {
            Vec3 dir = new Vec3(rand(-1, 1), rand(0.4, 1.4), rand(-1, 1)).normalize();
            double speed = rand(0.8, 2.4) * Math.sqrt(s);
            Vec3 at = pos.add(dir.x * half * 0.8, 1.0, dir.z * half * 0.8);
            if (!ground.isAir() && i % 2 == 0) {
                level.addAlwaysVisibleParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), true,
                        at.x, at.y, at.z, dir.x * speed, dir.y * speed, dir.z * speed);
            }
            of(ModParticles.SMOKE).at(at).velocity(dir.x * speed * 0.5, dir.y * speed * 0.4, dir.z * speed * 0.5)
                    .life(80 + RANDOM.nextInt(60)).size(4.0F * s, 12.0F * s).gravity(0.02F).friction(0.95F)
                    .colors(0.0F, 0xE0584838, 0.4F, 0xC0403428, 1.0F, 0x00302820).spawn();
            if (i % 3 == 0) {
                of(ModParticles.GLOW).at(at).velocity(dir.x * speed, dir.y * speed, dir.z * speed).life(20 + RANDOM.nextInt(30))
                        .size((float) rand(1, 3), 0.5F).gravity(0.06F).additive()
                        .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFFFA030, 1.0F, 0x00FF4010).spawn();
            }
        }
        // the dust rolling out across the ground, low
        for (int i = 0, n = envCount(40); i < n; i++) {
            double angle = rand(0, Math.PI * 2);
            double speed = rand(0.6, 1.6) * s;
            of(ModParticles.SMOKE).at(pos.add(Math.cos(angle) * half, 1.0, Math.sin(angle) * half))
                    .velocity(Math.cos(angle) * speed, rand(0.02, 0.12), Math.sin(angle) * speed)
                    .life(120 + RANDOM.nextInt(80)).size(6.0F * s, 16.0F * s).friction(0.94F)
                    .colors(0.0F, 0xD07A6A55, 0.5F, 0x90706050, 1.0F, 0x00706050).spawn();
        }
        // then the smoke hanging over it, settling
        ClientFx.addEmitter(400, age -> {
            if (age % 4 != 0) {
                return;
            }
            float left = 1.0F - age / 400.0F;
            for (int i = 0, n = envCount(Math.max(1, Math.round(4 * left))); i < n; i++) {
                of(ModParticles.SMOKE).at(pos.add(rand(-half, half) * 0.6, rand(2, half), rand(-half, half) * 0.6))
                        .velocity(rand(-0.05, 0.05), rand(0.05, 0.25) * left, rand(-0.05, 0.05))
                        .life(100 + RANDOM.nextInt(60)).size(6.0F * s, 14.0F * s).friction(0.97F)
                        .colors(0.0F, 0x00302A24, 0.2F, 0xA0302A24, 1.0F, 0x00302A24).spawn();
            }
        });
    }

    /** Where black rain (client.render.BlackRain) comes down round the camera: small dark splashes on the ground; {@code density} 0 to 1. */
    public static void blackRainTick(Vec3 camera, float density) {
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        int drops = level == null ? 0 : Math.round(16.0F * density);
        for (int i = 0; i < drops; i++) {
            double x = camera.x + rand(-14, 14);
            double z = camera.z + rand(-14, 14);
            double y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - camera.y) > 12.0) {
                continue;
            }
            of(ModParticles.SMOKE).at(x, y + 0.08, z).velocity(rand(-0.02, 0.02), rand(0.02, 0.06), rand(-0.02, 0.02))
                    .life(5).size(0.06F, 0.34F).gravity(0.1F).soft()
                    .colors(0.0F, 0x90202228, 1.0F, 0x00202228).spawn();
        }
    }

    // ------------------------------------------------------------------ builder

    public static final class Builder {
        /** What there can be less of without anything missing that matters (never his light, a shockwave, the mushroom cloud). */
        private static final Set<SimpleParticleType> AMBIENT = Set.of(ModParticles.SMOKE.get(), ModParticles.HEAVY_SMOKE.get(),
                ModParticles.WATER_SPRAY.get(), ModParticles.WATER_MIST.get(), ModParticles.WATER_BANK.get(), ModParticles.WATER_DROP.get(),
                ModParticles.SEA_SPRAY.get(), ModParticles.SEA_FOAM.get(), ModParticles.SEA_MIST.get(),
                ModParticles.WRECKAGE.get(), ModParticles.BLAZE.get(), ModParticles.BLUE_FLAME.get());

        final SimpleParticleType type;
        double x, y, z, vx, vy, vz;
        int lifetime = 20;
        float startSize = 1.0F, endSize = 1.0F, gravity = 0.0F, friction = 0.98F, spin = 0.0F, roll = 0.0F, aspect = 1.0F;
        boolean additive, soft, fullBright, collide;
        float near, tumble;
        double floor = Double.NaN;
        FxParticle.Facing facing = FxParticle.Facing.CAMERA;
        float[] stops = {0.0F};
        int[] colors = {0xFFFFFFFF};

        Builder(SimpleParticleType type) {
            this.type = type;
            this.roll = (float) rand(0, Mth.TWO_PI);
        }

        public Builder at(Vec3 pos) {
            return at(pos.x, pos.y, pos.z);
        }

        public Builder at(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        public Builder velocity(double vx, double vy, double vz) {
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            return this;
        }

        public Builder life(int ticks) {
            this.lifetime = ticks;
            return this;
        }

        public Builder size(float start, float end) {
            this.startSize = start;
            this.endSize = end;
            return this;
        }

        public Builder gravity(float gravity) {
            this.gravity = gravity;
            return this;
        }

        public Builder friction(float friction) {
            this.friction = friction;
            return this;
        }

        public Builder spin(float spin) {
            this.spin = spin;
            return this;
        }

        public Builder aspect(float aspect) {
            this.aspect = aspect;
            return this;
        }

        /** Turning over and over as it goes, so fast (radians a tick): seen now flat on, now nearly edge on. */
        public Builder tumble(float rate) {
            this.tumble = rate;
            return this;
        }

        /** Fading away as it comes within {@code blocks} of the camera, rather than drifting across it as great squares. */
        public Builder clearOfCamera(float blocks) {
            this.near = blocks;
            return this;
        }

        /** (Mist: see-through ones behind it are drawn too.) */
        public Builder soft() {
            this.soft = true;
            return this;
        }

        /** Hanging over water whose surface is at {@code y}: low down it sits on it, flattened, not cut off by it in a line. */
        public Builder over(double y) {
            this.floor = y;
            return this;
        }

        public Builder additive() {
            this.additive = true;
            return this;
        }

        public Builder fullBright() {
            this.fullBright = true;
            return this;
        }

        public Builder collide() {
            this.collide = true;
            return this;
        }

        public Builder flat() {
            this.facing = FxParticle.Facing.FLAT;
            return this;
        }

        public Builder vertical() {
            this.facing = FxParticle.Facing.VERTICAL;
            this.roll = 0.0F;
            return this;
        }

        /** Alternating (stop, ARGB) pairs, like a Bedrock colour gradient. */
        public Builder colors(Object... stopsAndColors) {
            int n = stopsAndColors.length / 2;
            this.stops = new float[n];
            this.colors = new int[n];
            for (int i = 0; i < n; i++) {
                this.stops[i] = ((Number) stopsAndColors[i * 2]).floatValue();
                this.colors[i] = ((Number) stopsAndColors[i * 2 + 1]).intValue();
            }
            return this;
        }

        public void spawn() {
            Minecraft mc = Minecraft.getInstance();
            SpriteSet sprites = SPRITES.get(this.type);
            if (mc.level == null || sprites == null) {
                return;
            }
            if (AMBIENT.contains(this.type)) {
                if (FxParticle.about(mc.level) >= ClientConfig.MOST_PARTICLES.get()) {
                    return;
                }
                double much = ClientConfig.EFFECT_PARTICLES.get();
                if (much < 1.0 && Math.random() >= much) {
                    return;
                }
                if (much > 1.0 && Math.random() < much - 1.0) {
                    FxParticle more = new FxParticle(mc.level, this, sprites);
                    double off = 0.4 * Math.max(this.startSize, this.endSize);
                    more.setPos(this.x + rand(-off, off), this.y + rand(0.0, off), this.z + rand(-off, off));
                    mc.particleEngine.add(more);
                }
            }
            mc.particleEngine.add(new FxParticle(mc.level, this, sprites));
        }
    }

    private Fx() {
    }
}
