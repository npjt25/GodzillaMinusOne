package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.TakaoDamage;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoFate;
import com.npjt25.godzillaminusone.entity.TakaoGuns;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * What the Takao throws up, on each client by itself, off what it knows of her: her bow waves, the foam down her sides and
 * the wake spreading behind her, by how fast she's going; the smoke of her two funnels, by how hard her engines work; her
 * guns' flashes, and their smoke drifting off by itself; fires and smoke where she's hurt; and, as she's lost, the
 * explosions that run through her ({@link TakaoEntity#BURSTS}) and the sea closing over her. Ordinary particles, so shader
 * packs have nothing to trip over; less of it further off, by takaoParticleMultiplier and by Minecraft's Particles setting.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TakaoEffects {
    private static final double SEEN_WITHIN = 420.0;
    private static final Map<Integer, Seen> SHIPS = new HashMap<>();
    private static int thrown;
    private static int volleys;

    /** What's been seen of each ship. */
    private static final class Seen {
        float share;
        int unseen;
    }

    /** How many particles they threw up last tick, all told, and how many times a turret's been seen to fire (the in-game checks). */
    public static int thrown() {
        return thrown;
    }

    public static int volleys() {
        return volleys;
    }

    static double setting() {
        return ClientConfig.TAKAO_PARTICLE_MULTIPLIER.get() * switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.15;
        };
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            SHIPS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        thrown = 0;
        SHIPS.values().removeIf(s -> ++s.unseen > 5);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof TakaoEntity ship)) {
                continue;
            }
            Seen seen = SHIPS.computeIfAbsent(ship.getId(), id -> {
                Seen s = new Seen();
                s.share = ship.getFateShare(0.0F);
                return s;
            });
            seen.unseen = 0;
            int fired = ship.takeFreshShots();
            TakaoPose pose = ship.pose();
            Vec3 on = pose.on(eye);
            double away = Math.hypot(Math.max(0.0, Math.abs(on.z) - TakaoShape.HALF), Math.hypot(on.x, on.y));
            float share = ship.getFateShare(0.0F);
            float before = seen.share;
            seen.share = share;
            double much = setting() * Mth.clamp(1.25 - away / 300.0, 0.15, 1.0);
            if (away > SEEN_WITHIN || much <= 0.0) {
                continue;
            }
            for (int i = 0; i < TakaoShape.TURRETS; i++) {
                if ((fired & 1 << i) != 0) {
                    volleys++;
                    TakaoSounds.echo(pose.at(0.0, 10.0, TakaoShape.TURRET_FORWARD[i]));
                    fire(ship, pose, i, Math.max(much, 0.3));
                }
            }
            if (ship.isBlownApart()) {
                continue;       // (TakaoEncounterEffects has what's left of her)
            }
            if (!ship.isDoomed()) {
                if (ClientConfig.TAKAO_WATER_PARTICLES.get()) {
                    water(mc.level, ship, pose, much);
                }
                if (ClientConfig.TAKAO_EXHAUST_PARTICLES.get()) {
                    exhaust(mc.level, ship, pose, much);
                }
                burning(mc.level, ship, pose, much);
            } else {
                lost(mc.level, ship, pose, much, before, share);
            }
        }
    }

    // ------------------------------------------------------------------ her guns

    /** Turret {@code i} fires: both barrels' flashes, fire down the line of them, the blast on the water, and smoke. */
    private static void fire(TakaoEntity ship, TakaoPose pose, int i, double much) {
        RandomSource random = ship.level().random;
        double yaw = ship.getTurretYaw(i, 1.0F);
        double pitch = ship.getTurretPitch(i, 1.0F);
        double p = Math.toRadians(pitch);
        double y = Math.toRadians(yaw);
        Vec3 dir = pose.out(new Vec3(Math.sin(y) * Math.cos(p), Math.sin(p), Math.cos(y) * Math.cos(p)));
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = pose.at(TakaoGuns.muzzle(i, yaw, pitch, side));
            // a white-hot core, a ball of orange round it (four to seven blocks across), a cone of fire out along the barrel
            Fx.of(ModParticles.GLOW).at(at.add(dir.scale(0.6))).life(4).size(2.4F, 3.6F).additive()
                    .colors(0.0F, 0xFFFFFFF0, 0.5F, 0xFFFFE9A0, 1.0F, 0x00FFB040).spawn();
            Fx.of(ModParticles.GLOW).at(at.add(dir.scale(1.6))).life(6).size(3.4F, 4.8F).additive()
                    .colors(0.0F, 0xFFFFC860, 0.4F, 0xDDFF8A28, 1.0F, 0x00D04008).spawn();
            Fx.of(ModParticles.GUNLIGHT).at(at.add(dir.scale(0.4))).life(4).size(2.4F, 3.2F).additive().spin(0.4F)
                    .colors(0.0F, 0xFFFFF2C0, 1.0F, 0x00FF9030).spawn();
            for (int n = count(random, 18.0 * Math.min(1.0, much)); n > 0; n--) {
                double along = random.nextDouble();
                Vec3 off = around(random).scale(along * 1.1);
                Vec3 v = dir.scale(0.35 + 0.35 * random.nextDouble()).add(off.scale(0.1));
                Fx.of(ModParticles.SMOKE).soft().at(at.add(dir.scale(0.4 + along * 5.0)).add(off)).velocity(v.x, v.y, v.z).life(4 + random.nextInt(3))
                        .size(2.1F - (float) along * 0.9F, 1.2F).fullBright().friction(0.8F)
                        .colors(0.0F, 0xFFFFF0B0, 0.35F, 0xFFFFA030, 0.75F, 0xCCB03A10, 1.0F, 0x00401008).spawn();
            }
            for (int n = count(random, 7.0 * Math.min(1.5, much)); n > 0; n--) {
                Vec3 v = dir.scale(0.9 + random.nextDouble() * 0.9).add(around(random).scale(0.22));
                Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(8 + random.nextInt(8)).size(0.16F, 0.05F).additive().gravity(0.4F).friction(0.93F)
                        .colors(0.0F, 0xFFFFE6A0, 1.0F, 0x00FF5500).spawn();
            }
            // the smoke: thick and dark at first, then a great pale cloud as it swells and drifts off on the wind (four to seven seconds)
            for (int n = count(random, 26.0 * much); n > 0; n--) {
                double along = random.nextDouble();
                Vec3 v = dir.scale(0.12 + along * 0.72).add(around(random).scale(0.09)).add(WIND);
                Fx.of(ModParticles.SMOKE).soft().clearOfCamera(30.0F).at(at.add(dir.scale(along * 3.5)).add(around(random).scale(0.5))).velocity(v.x, v.y + 0.012, v.z)
                        .life(80 + random.nextInt(60)).size(1.5F + 0.9F * random.nextFloat(), 6.0F + 3.2F * random.nextFloat()).friction(0.93F)
                        .spin((random.nextFloat() - 0.5F) * 0.04F)
                        .colors(0.0F, 0xF6302C2A, 0.12F, 0xF04C4845, 0.4F, 0xC49A9692, 0.7F, 0x78B8B5B1, 1.0F, 0x00D4D1CE).spawn();
            }
            thrown += 60;
        }
        // the blast: a ring of air, and the sea beaten white under the muzzles
        Vec3 between = pose.at(TakaoGuns.muzzle(i, yaw, pitch, 0));
        Fx.of(ModParticles.SHOCKWAVE).at(between.add(dir)).life(6).size(1.5F, 7.5F).colors(0.0F, 0x70FFFFFF, 1.0F, 0x00FFFFFF).fullBright().spawn();
        Vec3 over = between.add(dir.x * 6.0, 0.0, dir.z * 6.0);
        if (ClientConfig.TAKAO_WATER_PARTICLES.get() && pitch < 35.0 && onWater(ship.level(), over.x, ship.waterline(), over.z)) {
            Vec3 sea = new Vec3(over.x, ship.waterline() + 0.15, over.z);
            Fx.groundRing(sea, 13.0F, 12, 0x90FFFFFF);
            for (int n = count(random, 14.0 * much); n > 0; n--) {
                Vec3 out = around(random).multiply(1.0, 0.0, 1.0).normalize();
                Vec3 v = out.scale(0.25 + random.nextDouble() * 0.3).add(dir.x * 0.2, 0.08 + random.nextDouble() * 0.12, dir.z * 0.2);
                spray(sea.add(out.scale(random.nextDouble() * 4.0)), v, 1.0F, 14, random);
            }
        }
    }

    /** A steady breeze, so smoke doesn't hang where it was made. */
    private static final Vec3 WIND = new Vec3(0.028, 0.006, 0.017);

    // ------------------------------------------------------------------ the sea about her

    private static void water(ClientLevel level, TakaoEntity ship, TakaoPose pose, double much) {
        RandomSource random = level.random;
        double speed = Math.abs(ship.getSpeed());
        double way = Math.signum(ship.getSpeed());
        double s = Mth.clamp(speed / 16.0, 0.0, 1.15);
        double sea = ship.waterline();
        Vec3 fore = Vec3.directionFromRotation(0.0F, pose.yaw());
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        Vec3 carried = fore.scale(ship.getSpeed() / 20.0);
        if (speed < 0.25) {
            // lying still: the sea laps along her
            if (random.nextInt(3) == 0) {
                foam(level, beside(ship, pose, random.nextBoolean() ? 1 : -1, Mth.lerp(random.nextDouble(), -92.0, 92.0), 0.35, sea), Vec3.ZERO, 0.5, 1.6, 40, 0.28F, random);
            }
            return;
        }
        double hard = Mth.clamp((s - 0.3) / 0.7, 0.0, 1.0);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 out = right.scale(side);
            // her bow wave: thrown up where she cuts in, falling away down her sides
            for (int n = count(random, much * (1.0 + 11.0 * s)); n > 0; n--) {
                double back = random.nextDouble() * random.nextDouble() * (10.0 + 26.0 * s);
                Vec3 at = beside(ship, pose, side, way * (101.0 - back), 0.25 + back * 0.05, sea);
                double lift = (0.07 + 0.3 * s * random.nextDouble()) * (1.0 - back / 48.0);
                spray(at.add(0.0, 0.1, 0.0), out.scale((0.06 + 0.24 * s) * (0.5 + random.nextDouble() * 0.6)).add(carried.scale(0.35)).add(0.0, lift, 0.0),
                        (float) (0.6 + 1.3 * s), 14, random);
            }
            for (int n = count(random, much * 2.4 * hard); n > 0; n--) {
                Vec3 at = beside(ship, pose, side, way * (100.0 - random.nextDouble() * 26.0), 0.8, sea);
                mist(at.add(0.0, 0.8 + random.nextDouble() * 2.0, 0.0), out.scale(0.06).add(carried.scale(0.3)).add(0.0, 0.05, 0.0), 1.6, 5.0, 26, 0x3C, sea, random);
            }
            // foam all down her
            for (int n = count(random, much * (0.4 + 5.0 * s)); n > 0; n--) {
                Vec3 at = beside(ship, pose, side, way * Mth.lerp(random.nextDouble(), -98.0, 98.0), 0.3 + random.nextDouble() * (0.5 + 1.6 * s), sea);
                foam(level, at, out.scale(0.015 + 0.03 * s), 0.8, 1.8 + 1.8 * s, 40, 0.5F, random);
            }
            // and the waves of her passing, spreading from her bow and from her stern
            for (int n = count(random, much * (0.3 + 1.5 * s)); n > 0; n--) {
                boolean bow = random.nextInt(3) == 0;
                Vec3 at = beside(ship, pose, side, way * (bow ? 88.0 : -96.0 - random.nextDouble() * 5.0), bow ? 1.5 : random.nextDouble(), sea);
                foam(level, at, out.scale(0.05 + 0.13 * s), 1.4, 4.0 + 2.5 * s, bow ? 150 : 210, bow ? 0.4F : 0.55F, random);
            }
        }
        // the water churned up astern
        double astern = Mth.clamp(ship.getSteam(), 0.0F, 1.0F) * 0.5 + 0.5;
        for (int n = count(random, much * (0.5 + 4.0 * s) * astern); n > 0; n--) {
            Vec3 at = level(pose.at((random.nextDouble() - 0.5) * 9.0, 0.0, -way * (101.0 + random.nextDouble() * 5.0)), sea);
            foam(level, at, right.scale((random.nextDouble() - 0.5) * 0.05), 1.5, 3.5 + 2.0 * s, 170, 0.62F, random);
        }
        for (int n = count(random, much * 5.0 * hard); n > 0; n--) {
            Vec3 at = level(pose.at((random.nextDouble() - 0.5) * 8.0, 0.0, -way * (102.5 + random.nextDouble() * 2.0)), sea);
            spray(at, new Vec3((random.nextDouble() - 0.5) * 0.12, 0.08 + 0.14 * random.nextDouble(), (random.nextDouble() - 0.5) * 0.12).add(carried.scale(0.2)), 1.0F, 12, random);
        }
    }

    /** On the sea beside her: {@code off} blocks out from her side ({@code side}: 1 starboard) at {@code forward}; never in her. */
    private static Vec3 beside(TakaoEntity ship, TakaoPose pose, int side, double forward, double off, double sea) {
        double half = TakaoShape.get().halfBeam(Mth.clamp(forward, -101.0, 101.0), false);
        return level(pose.at(side * (half + off), 0.0, forward), sea);
    }

    private static Vec3 level(Vec3 at, double sea) {
        return new Vec3(at.x, sea + 0.06, at.z);
    }

    private static boolean onWater(net.minecraft.world.level.Level level, double x, double sea, double z) {
        return level.getFluidState(BlockPos.containing(x, sea - 0.4, z)).is(FluidTags.WATER);
    }

    // ------------------------------------------------------------------ her funnels

    // (all her smoke's soft: else the oldest, thinnest puffs, trailing nearest whoever's astern of her, are drawn first and
    // hide all the thick smoke behind them)
    private static void exhaust(ClientLevel level, TakaoEntity ship, TakaoPose pose, double much) {
        RandomSource random = level.random;
        float steam = ship.getSteam();
        if (steam <= 0.02F) {
            return;
        }
        boolean on = ship.areEnginesOn() && !ship.haveEnginesFailed();
        double share = ship.getThrottle().share;
        double wanted = share * (share < 0.0 ? 5.0 : 16.0) * (on ? 1.0 : 0.0);
        double working = Mth.clamp(Math.abs(wanted - ship.getSpeed()) / 8.0, 0.0, 1.0) * (Math.abs(wanted) > 0.1 ? 1.0 : 0.0);
        double going = Mth.clamp(Math.abs(ship.getSpeed()) / 16.0, 0.0, 1.0);
        float hurt = 1.0F - ship.getEngineIntegrity();
        boolean starting = on && steam < 0.95F;
        double puffs = !on ? 0.5 * steam : starting ? 0.8 : 0.35 + 0.5 * going + 1.4 * working;
        puffs += hurt > 0.5F ? 0.5 : 0.0;
        // (how black it is: raising steam, working hard, or hurt)
        double black = Mth.clamp((starting ? 0.8 : 0.25 + 0.6 * working) + 0.6 * hurt, 0.0, 1.0);
        double size = starting ? 0.8 : 1.0 + 0.7 * working + 0.3 * going;
        Vec3 carried = ship.pose().pos().subtract(new Vec3(ship.xo, ship.yo, ship.zo));
        for (Vec3 funnel : TakaoShape.FUNNELS) {
            for (int n = count(random, puffs * much); n > 0; n--) {
                Vec3 at = pose.at(funnel.add((random.nextDouble() - 0.5) * 1.8, 0.1, (random.nextDouble() - 0.5) * 2.4));
                // (it leaves her going up, and goes on with the wind, not with her)
                Vec3 v = carried.scale(0.3).add(WIND).add((random.nextDouble() - 0.5) * 0.03, 0.11 + 0.09 * working + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.03);
                int shade = (int) Mth.lerp(black, 0x8A, 0x26);
                int late = (int) Mth.lerp(black, 0xA8, 0x58);
                Fx.of(ModParticles.SMOKE).soft().clearOfCamera(40.0F).at(at).velocity(v.x, v.y, v.z).life(80 + random.nextInt(60)).friction(0.985F)
                        .size((float) (1.5 * size), (float) (5.0 * size + 2.2 * random.nextDouble())).spin((random.nextFloat() - 0.5F) * 0.03F)
                        .colors(0.0F, grey(0xEC, shade), 0.35F, grey((int) (0x90 + 0x38 * black), shade), 0.7F, grey((int) (0x40 + 0x24 * black), late), 1.0F, grey(0, late)).spawn();
                thrown++;
            }
        }
    }

    private static int grey(int alpha, int shade) {
        return alpha << 24 | shade << 16 | shade << 8 | shade;
    }

    // ------------------------------------------------------------------ hurt

    /** Fires and smoke where she's been hit: smoke below three quarters of her health, fires below half, worse below a quarter. */
    private static void burning(ClientLevel level, TakaoEntity ship, TakaoPose pose, double much) {
        RandomSource random = level.random;
        float hull = ship.getHullIntegrity();
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            // (a gun house that's burnt out smokes now and then)
            if (ship.getTurretHealth(i) <= 0.0 && (ship.tickCount / 50 + i) % 3 != 0) {
                Vec3 at = new Vec3(0.0, TakaoShape.TURRET_UP[i] + TakaoShape.ROOF - 0.6, TakaoShape.TURRET_FORWARD[i]);
                smoke(pose.at(at.add(spread(random, 1.6, 0.3, 1.6))), much * 0.45, 1.1, random);
            }
        }
        if (hull >= 0.75F) {
            return;
        }
        double bad = hull < 0.25F ? 1.0 : hull < 0.5F ? 0.6 : 0.25;
        for (TakaoDamage.Region region : TakaoDamage.Region.values()) {
            double whole = ship.getIntegrity(region);
            if (region == TakaoDamage.Region.UNDERWATER || whole > 0.7) {
                continue;
            }
            double hurt = (1.0 - whole) * bad;
            Vec3 middle = region.middle();
            for (int spot = 0; spot < (hull < 0.25F ? 3 : 2); spot++) {
                // (the same few places keep burning)
                double side = ((region.ordinal() * 7 + spot * 5) % 9 - 4) * 0.8;
                double along = ((region.ordinal() * 5 + spot * 11) % 13 - 6) * 1.1;
                double floor = TakaoShape.get().floor(side, middle.z + along, middle.y + 6.0);
                Vec3 at = new Vec3(side, Double.isNaN(floor) ? middle.y : floor + 0.2, middle.z + along);
                smoke(pose.at(at.add(spread(random, 1.2, 0.4, 1.2))), much * hurt * 1.1, 1.2 + bad, random);
                if (hull < 0.5F) {
                    flames(pose.at(at), much * hurt * 2.4, 0.8 + 0.7 * bad, random);
                }
            }
        }
    }

    static void smoke(Vec3 at, double n, double size, RandomSource random) {
        for (int i = count(random, n); i > 0; i--) {
            Vec3 v = WIND.add((random.nextDouble() - 0.5) * 0.04, 0.1 + random.nextDouble() * 0.06, (random.nextDouble() - 0.5) * 0.04);
            Fx.of(ModParticles.SMOKE).soft().at(at).velocity(v.x, v.y, v.z).life(90 + random.nextInt(60)).friction(0.985F)
                    .size((float) (0.7 * size), (float) (3.0 * size)).spin((random.nextFloat() - 0.5F) * 0.03F)
                    .colors(0.0F, 0xD0201D1C, 0.4F, 0xA0302D2B, 1.0F, 0x00504C4A).spawn();
            thrown++;
        }
    }

    static void flames(Vec3 at, double n, double size, RandomSource random) {
        for (int i = count(random, n); i > 0; i--) {
            Vec3 from = at.add(spread(random, 1.3 * size, 0.3, 1.3 * size));
            Fx.of(ModParticles.SMOKE).soft().at(from).velocity((random.nextDouble() - 0.5) * 0.03, 0.09 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.03)
                    .life(12 + random.nextInt(10)).size((float) (0.9 * size), (float) (0.25 * size)).fullBright()
                    .colors(0.0F, 0xFFFFE08A, 0.35F, 0xFFFF8A20, 0.75F, 0xD0C03A10, 1.0F, 0x00401810).spawn();
            thrown++;
        }
    }

    // ------------------------------------------------------------------ lost

    /** Going down: what's burst since {@code before} (how far through it she was a tick ago), what burns, and the sea closing over her. */
    private static void lost(ClientLevel level, TakaoEntity ship, TakaoPose pose, double much, float before, float share) {
        RandomSource random = level.random;
        boolean atomic = ship.getFate() == TakaoFate.ATOMIC;
        double sea = ship.waterline();
        if (atomic && before <= 0.0F && share < 0.05F) {
            struck(pose.at(ship.getStruckAt()), random);
        }
        for (double[] burst : atomic ? TakaoEntity.BURSTS : TakaoEntity.SINKING_BURSTS) {
            if (burst[0] > before && burst[0] <= share) {
                explode(level, pose.at(ship.burstAt(burst)), (float) burst[4], sea, much);
            }
        }
        // fires all over her, but for what's under water
        double fierce = atomic ? Mth.clamp((share - 0.1) / 0.15, 0.0, 1.0) : 0.6;
        for (int i = 0; i < (atomic ? 9 : 6); i++) {
            double forward = -80.0 + i * (atomic ? 20.0 : 32.0);
            double side = (i * 5 % 7 - 3) * 1.4;
            double floor = TakaoShape.get().floor(side, forward, 30.0);
            Vec3 at = pose.at(side, Double.isNaN(floor) ? 6.0 : floor + 0.2, forward);
            if (at.y > sea + 0.5) {
                smoke(at.add(spread(random, 1.5, 0.3, 1.5)), much * fierce, 2.0, random);
                flames(at, much * fierce * 2.0, 1.4, random);
            }
        }
        // where she meets the sea it boils, and air comes up out of her; the more the faster she goes
        double going = share < 0.1F ? 0.15 : share < 0.35F ? 0.5 : 1.0;
        for (int i = count(random, much * 14.0 * going); i > 0; i--) {
            double forward = Mth.lerp(random.nextDouble(), -100.0, 100.0);
            int side = random.nextBoolean() ? 1 : -1;
            double half = TakaoShape.get().halfBeam(forward, false);
            Vec3 hull = pose.at(side * (half + random.nextDouble() * 2.0), 5.0 - random.nextDouble() * 10.0, forward);
            Vec3 at = level(hull, sea);
            if (!onWater(level, at.x, sea, at.z)) {
                continue;
            }
            if (hull.y < sea + 3.0) {
                foam(level, at, spread(random, 0.03, 0.0, 0.03), 1.2, 4.5, 70, 0.6F, random);
                if (hull.y < sea && random.nextInt(3) > 0) {
                    spray(at, new Vec3((random.nextDouble() - 0.5) * 0.14, 0.12 + 0.3 * random.nextDouble() * going, (random.nextDouble() - 0.5) * 0.14), 1.2F, 14, random);
                }
                put(level, ParticleTypes.BUBBLE_COLUMN_UP, at.add(0.0, -1.5, 0.0), new Vec3(0.0, 0.2, 0.0));
            }
        }
        if (share > 0.45F) {
            for (int i = count(random, much * 1.6); i > 0; i--) {
                Vec3 at = level(pose.at((random.nextDouble() - 0.5) * 24.0, 0.0, (random.nextDouble() - 0.5) * 190.0), sea);
                mist(at.add(0.0, 1.0, 0.0), new Vec3(0.0, 0.06, 0.0), 3.0, 8.0, 50, 0x40, sea, random);
            }
        }
    }

    /** The breath meets her: a blinding blue-white flash, and what it's melted off her. */
    static void struck(Vec3 at, RandomSource random) {
        for (int i = 0; i < 3; i++) {
            Fx.of(ModParticles.GLOW).at(at).life(10 + 4 * i).size(6.0F + 3.0F * i, 13.0F + 5.0F * i).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFB8F0FF, 0.7F, 0x903A9CFF, 1.0F, 0x000A40FF).spawn();
        }
        for (int i = 0; i < 60; i++) {
            Vec3 v = around(random).scale(0.5 + random.nextDouble() * 1.1).add(0.0, 0.3, 0.0);
            Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(18 + random.nextInt(18)).size(0.4F, 0.1F).additive().gravity(0.9F).friction(0.96F)
                    .colors(0.0F, 0xFFEFFFFF, 0.4F, 0xFF6CCBFF, 1.0F, 0x002060FF).spawn();
        }
        Fx.of(ModParticles.SHOCKWAVE).at(at).life(10).size(3.0F, 26.0F).fullBright().colors(0.0F, 0xB0D8F6FF, 1.0F, 0x00FFFFFF).spawn();
        thrown += 64;
    }

    /** Something in her goes up: {@code size} 1 a few blocks of it, 4 a magazine. */
    static void explode(ClientLevel level, Vec3 at, float size, double sea, double much) {
        RandomSource random = level.random;
        much = Math.max(much, 0.3);
        for (int i = 0; i < 2; i++) {
            Fx.of(ModParticles.GLOW).at(at).life(8 + 3 * i).size(4.0F * size, 7.0F * size).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.25F, 0xFFFFD080, 1.0F, 0x00FF6000).spawn();
        }
        for (int i = count(random, 22.0 * size * much); i > 0; i--) {
            Vec3 dir = around(random);
            Vec3 v = dir.scale((0.12 + 0.2 * random.nextDouble()) * size).add(0.0, 0.05 * size, 0.0);
            Fx.of(ModParticles.SMOKE).soft().at(at.add(dir.scale(random.nextDouble() * size))).velocity(v.x, v.y, v.z).life(24 + random.nextInt(24)).friction(0.88F)
                    .size(1.5F * size, 2.6F * size).spin((random.nextFloat() - 0.5F) * 0.2F).fullBright()
                    .colors(0.0F, 0xFFFFF0B0, 0.18F, 0xFFFFA428, 0.42F, 0xFFB43A12, 0.7F, 0xDD3C3532, 1.0F, 0x00282423).spawn();
        }
        for (int i = count(random, 16.0 * size * much); i > 0; i--) {
            Vec3 v = around(random).multiply(1.0, 0.7, 1.0).add(0.0, 0.7, 0.0).scale((0.35 + 0.5 * random.nextDouble()) * Math.sqrt(size));
            Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(24 + random.nextInt(26)).size(0.3F, 0.1F).additive().gravity(0.8F).friction(0.985F)
                    .colors(0.0F, 0xFFFFE6A0, 0.6F, 0xFFFF7A20, 1.0F, 0x00A02000).spawn();
        }
        // pieces of her
        BlockState iron = net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState();
        for (int i = count(random, 14.0 * size * much); i > 0; i--) {
            Vec3 v = around(random).add(0.0, 0.9, 0.0).scale(0.5 + 0.4 * random.nextDouble());
            put(level, new BlockParticleOption(ParticleTypes.BLOCK, iron), at.add(v.scale(1.5)), v);
        }
        ClientFx.addEmitter((int) (50 + 26 * size), tick -> {
            if (random.nextDouble() < 0.7 * setting()) {
                Vec3 from = at.add(spread(random, size, 0.6 * size, size));
                smoke(from.y < sea ? new Vec3(from.x, sea + 0.5, from.z) : from, 1.0, 1.0 + 0.7 * size, random);
            }
        });
        if (at.y < sea + 9.0 && size > 1.7F && ClientConfig.TAKAO_WATER_PARTICLES.get()) {
            Fx.groundRing(new Vec3(at.x, sea + 0.2, at.z), 11.0F * size, 22, 0xA0FFFFFF);
            for (int i = count(random, 26.0 * size * much); i > 0; i--) {
                Vec3 out = around(random).multiply(1.0, 0.0, 1.0).normalize();
                Vec3 v = out.scale(0.2 + 0.25 * random.nextDouble()).add(0.0, (0.25 + 0.5 * random.nextDouble()) * Math.sqrt(size), 0.0);
                spray(new Vec3(at.x + out.x * 11.0, sea + 0.1, at.z + out.z * 11.0), v, 1.4F + 0.5F * size, 22, random);
            }
        }
        thrown += 70;
    }

    // ------------------------------------------------------------------ her shells (FxPacket)

    /** One of her shells bursting: on the ground, or ({@code monster}) on Godzilla. */
    static void shellHit(Vec3 at, float size, boolean monster) {
        ClientLevel level = Minecraft.getInstance().level;
        double much = setting() * near(at);
        if (level == null || much <= 0.0) {
            return;
        }
        RandomSource random = level.random;
        for (int i = 0; i < 2; i++) {
            Fx.of(ModParticles.GLOW).at(at).life(5 + 3 * i).size(3.0F * size, 5.5F * size).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFFFD890, 1.0F, 0x00FF7010).spawn();
        }
        Fx.of(ModParticles.SHOCKWAVE).at(at).life(6).size(1.5F, 8.0F * size).fullBright().colors(0.0F, 0x80FFFFFF, 1.0F, 0x00FFFFFF).spawn();
        for (int i = count(random, 18.0 * size * much); i > 0; i--) {
            Vec3 dir = around(random);
            Vec3 v = dir.scale(0.14 + 0.22 * random.nextDouble()).scale(size);
            Fx.of(ModParticles.SMOKE).soft().at(at.add(dir.scale(0.6 * size))).velocity(v.x, v.y, v.z).life(14 + random.nextInt(16)).friction(0.86F)
                    .size(1.2F * size, 2.4F * size).spin((random.nextFloat() - 0.5F) * 0.3F).fullBright()
                    .colors(0.0F, 0xFFFFF0B8, 0.2F, 0xFFFFA02C, 0.5F, 0xF0A03814, 0.75F, 0xC0403A37, 1.0F, 0x002C2826).spawn();
        }
        for (int i = count(random, 18.0 * size * much); i > 0; i--) {
            Vec3 v = around(random).scale(0.4 + 0.6 * random.nextDouble()).add(0.0, 0.2, 0.0);
            Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(12 + random.nextInt(16)).size(0.24F, 0.06F).additive().gravity(0.7F).friction(0.95F)
                    .colors(0.0F, 0xFFFFF0B0, 0.5F, 0xFFFF8A20, 1.0F, 0x00B02000).spawn();
        }
        for (int i = count(random, 9.0 * size * much); i > 0; i--) {
            smoke(at.add(spread(random, 1.4 * size, 1.0, 1.4 * size)), 1.0, 1.3 * size, random);
        }
        BlockState bits = monster ? net.minecraft.world.level.block.Blocks.BLACKSTONE.defaultBlockState()
                : level.getBlockState(BlockPos.containing(at.add(0.0, -0.6, 0.0)));
        if (!bits.isAir() && bits.getFluidState().isEmpty()) {
            for (int i = count(random, 26.0 * size * much); i > 0; i--) {
                Vec3 v = around(random).add(0.0, 0.8, 0.0).scale(0.5);
                put(level, new BlockParticleOption(ParticleTypes.BLOCK, bits), at.add(v), v);
            }
        }
    }

    /** One going into the sea: a column of white water as tall as a house, falling back in a ring of foam. */
    static void splash(Vec3 at, float size) {
        ClientLevel level = Minecraft.getInstance().level;
        double much = ClientConfig.TAKAO_WATER_PARTICLES.get() ? setting() * near(at) : 0.0;
        if (level == null || much <= 0.0) {
            return;
        }
        RandomSource random = level.random;
        Vec3 sea = at.add(0.0, 0.12, 0.0);
        for (int i = count(random, 46.0 * size * much); i > 0; i--) {
            double up = 0.5 + 1.15 * random.nextDouble();
            Vec3 v = spread(random, 0.16, 0.0, 0.16).add(0.0, up, 0.0);
            spray(sea.add(spread(random, 0.9, 0.0, 0.9)), v, 1.3F + 0.8F * random.nextFloat(), 30, random);
        }
        for (int i = count(random, 22.0 * size * much); i > 0; i--) {
            Vec3 out = around(random).multiply(1.0, 0.0, 1.0).normalize();
            spray(sea.add(out.scale(1.2)), out.scale(0.18 + 0.18 * random.nextDouble()).add(0.0, 0.2 + 0.3 * random.nextDouble(), 0.0), 1.2F, 20, random);
        }
        for (int i = count(random, 8.0 * size * much); i > 0; i--) {
            mist(sea.add(spread(random, 1.0, 0.0, 1.0)).add(0.0, 2.0 + random.nextDouble() * 9.0, 0.0), new Vec3(0.02, 0.03, 0.01), 2.0, 5.0, 40, 0x55, sea.y, random);
        }
        for (int i = count(random, 12.0 * size * much); i > 0; i--) {
            Vec3 out = around(random).multiply(1.0, 0.0, 1.0).normalize();
            foam(level, sea.add(out.scale(random.nextDouble() * 2.5)), out.scale(0.05), 1.4, 4.5, 90, 0.7F, random);
        }
        Fx.groundRing(sea, 8.0F * size, 18, 0xA0FFFFFF);
    }

    /** A blow landing on her: sparks and a puff of smoke. */
    static void hullHit(Vec3 at, float size) {
        ClientLevel level = Minecraft.getInstance().level;
        double much = setting() * near(at);
        if (level == null || much <= 0.0) {
            return;
        }
        RandomSource random = level.random;
        Fx.of(ModParticles.GLOW).at(at).life(5).size(1.4F * size, 2.8F * size).additive().colors(0.0F, 0xFFFFF4D0, 1.0F, 0x00FF9030).spawn();
        for (int i = count(random, 20.0 * size * much); i > 0; i--) {
            Vec3 v = around(random).scale(0.3 + 0.5 * random.nextDouble()).add(0.0, 0.15, 0.0);
            Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(10 + random.nextInt(14)).size(0.16F, 0.05F).additive().gravity(0.9F).friction(0.95F)
                    .colors(0.0F, 0xFFFFF0B0, 0.5F, 0xFFFFA030, 1.0F, 0x00C03000).spawn();
        }
        for (int i = count(random, 8.0 * size * much); i > 0; i--) {
            smoke(at.add(spread(random, size, 0.6, size)), 1.0, 0.9 * size, random);
        }
    }

    // ------------------------------------------------------------------ bits

    /** How much of it to make for how far off it is. */
    private static double near(Vec3 at) {
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        return away > 460.0 ? 0.0 : Mth.clamp(1.3 - away / 260.0, 0.3, 1.0);
    }

    static void spray(Vec3 at, Vec3 v, float size, int life, RandomSource random) {
        Fx.of(ModParticles.WATER_SPRAY).at(at).velocity(v.x, v.y, v.z).life(life + random.nextInt(1 + life / 2)).size(size * 0.6F, size * 1.5F)
                .gravity(0.85F).friction(0.965F).spin((random.nextFloat() - 0.5F) * 0.16F)
                .colors(0.0F, 0xE8FFFFFF, 0.5F, 0xB8EEF6F8, 1.0F, 0x00DDEBEE).spawn();
        thrown++;
    }

    static void mist(Vec3 at, Vec3 v, double from, double to, int life, int alpha, double sea, RandomSource random) {
        Fx.of(ModParticles.WATER_MIST).at(at).velocity(v.x, v.y, v.z).life(life + random.nextInt(1 + life / 2)).size((float) from, (float) to).friction(0.96F).soft().over(sea)
                .spin((random.nextFloat() - 0.5F) * 0.02F).colors(0.0F, 0x00F4FAFB, 0.2F, alpha << 24 | 0xF4FAFB, 1.0F, 0x00EAF2F4).spawn();
        thrown++;
    }

    /** Foam lying on the sea, spreading and fading. */
    static void foam(ClientLevel level, Vec3 at, Vec3 v, double from, double to, int life, float alpha, RandomSource random) {
        if (!onWater(level, at.x, at.y, at.z)) {
            return;
        }
        int a = (int) (alpha * 255.0F);
        Fx.of(ModParticles.WATER_SPRAY).at(at.add(0.0, random.nextDouble() * 0.05, 0.0)).velocity(v.x, 0.0, v.z).life(life + random.nextInt(1 + life / 3)).size((float) from, (float) to)
                .flat().soft().friction(0.988F).colors(0.0F, 0x00FFFFFF, 0.06F, a << 24 | 0xFFFFFF, 0.5F, a / 2 << 24 | 0xF2F8FA, 1.0F, 0x00E6F0F3).spawn();
        thrown++;
    }

    static Vec3 around(RandomSource random) {
        Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        return v.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 1.0, 0.0) : v.normalize();
    }

    static Vec3 spread(RandomSource random, double x, double y, double z) {
        return new Vec3((random.nextDouble() * 2.0 - 1.0) * x, (random.nextDouble() * 2.0 - 1.0) * y, (random.nextDouble() * 2.0 - 1.0) * z);
    }

    static int count(RandomSource random, double n) {
        int whole = (int) n;
        return whole + (random.nextDouble() < n - whole ? 1 : 0);
    }

    static void put(ClientLevel level, ParticleOptions particle, Vec3 at, Vec3 going) {
        thrown++;
        level.addAlwaysVisibleParticle(particle, true, at.x, at.y, at.z, going.x, going.y, going.z);
    }

    private TakaoEffects() {
    }
}
