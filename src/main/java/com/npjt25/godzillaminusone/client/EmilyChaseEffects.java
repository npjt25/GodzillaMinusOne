package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.client.render.ChaseWater;
import com.npjt25.godzillaminusone.client.render.ShadowPass;
import com.npjt25.godzillaminusone.entity.EmilyChaseState;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity.ChaseView;
import com.npjt25.godzillaminusone.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The sea Godzilla Minus Zero throws up after an Emily, on each client by itself, from where the places on him really are
 * in the pose he's drawn in: bubbles and a swell over him under the water; spray either side of each dorsal fin as it cuts
 * up through; the water domed up ahead of his head and burst through it, thrown out in a ring, running off him in sheets
 * and drops; his chest coming down on it; a bow wave in two walls, his fins' wakes and a trail of foam as he swims, and
 * mist boiling up either side of him and behind in banks as high as his fins, only their tips and his head out of it; the
 * burst of his bite, and of his falling back. Bubbles, spray, mist and drops here (their own particles: ModParticles);
 * the walls, rings, sheets and foam are real surfaces, drawn by {@link ChaseWater}. No block is ever changed.
 *
 * <p>How much of it there is goes by emilyChaseWaterEffectDensity, Minecraft's own Particles setting, and how far off he is.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class EmilyChaseEffects {
    private static final double SEEN_WITHIN = 400.0;
    /** How long his trail of foam lasts (ticks). */
    public static final int TRAIL = 130;
    /** The fins whose wakes and spray show: the great ones down his back, and some along his tail. */
    public static final String[] FINS = {"1", "10", "2", "3", "4", "7", "12", "15", "16", "17", "18", "22"};
    /** Where water runs off him from, rearing up. */
    public static final String[] DRIPS = {"chin", "throat", "neck", "shoulder_left", "shoulder_right", "hand_left", "hand_right", "chest", "hips",
            "fin_1", "fin_4", "fin_2", "fin_3"};

    /** A ring of water thrown up: where, how big (aside, ahead, up), which way it goes on with him, and since when. */
    public record Splash(double x, double y, double z, float yaw, double aside, double ahead, double high, double vx, double vz, double born, int life, int seed) {
    }

    /** Where he was, and how fast: a crumb of his trail. */
    public static final class Crumb {
        public final double x;
        public final double y;
        public final double z;
        public final double rx;
        public final double rz;
        public final double strength;
        public final double wide;
        public final double born;

        Crumb(double x, double y, double z, double rx, double rz, double strength, double wide, double born) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.rx = rx;
            this.rz = rz;
            this.strength = strength;
            this.wide = wide;
            this.born = born;
        }
    }

    /** What one Godzilla has stirred up. */
    public static final class Sea {
        public final Deque<Crumb> trail = new ArrayDeque<>();
        public final List<Splash> splashes = new ArrayList<>();
        /** Ticks since his head broke the surface (for what runs off him); below 0: it hasn't. */
        public double sinceBreach = -1.0;
        EmilyChaseState was = EmilyChaseState.NORMAL;
        boolean burst;
        boolean landed;
        boolean fell;
        boolean bitten;
        int unseen;
    }

    private static final Map<Integer, Sea> SEAS = new HashMap<>();
    private static int thrown;
    /** Ticks counted here: what everything drawn is timed by. */
    private static long clock;

    /** How many particles he threw up last tick, all told (for the in-game checks). */
    public static int thrown() {
        return thrown;
    }

    public static Sea sea(Entity entity) {
        return SEAS.get(entity.getId());
    }

    public static double now(float partialTick) {
        return clock + (double) partialTick;
    }

    /** What there's to be of it at all: 0 none. */
    public static double density() {
        if (!Config.EMILY_CHASE_WATER.get()) {
            return 0.0;
        }
        return Config.EMILY_CHASE_WATER_DENSITY.get() * switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.55;
            case MINIMAL -> 0.2;
        };
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            SEAS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        clock++;
        thrown = 0;
        double much = density();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof GodzillaMinusZeroEntity zero)) {
                continue;
            }
            ChaseView view = zero.chaseView(1.0F);
            if (view == null || view.state().hidden() || much <= 0.0) {
                continue;
            }
            double away = view.origin().distanceTo(eye);
            if (away < SEEN_WITHIN) {
                Sea sea = SEAS.computeIfAbsent(entity.getId(), id -> new Sea());
                sea.unseen = 0;
                stir(mc.level, sea, view, much * Mth.clamp(1.35 - away / 260.0, 0.2, 1.0));
            }
        }
        SEAS.values().removeIf(sea -> {
            sea.trail.removeIf(c -> clock - c.born > TRAIL);
            sea.splashes.removeIf(s -> clock - s.born > s.life);
            return ++sea.unseen > 2 && sea.trail.isEmpty() && sea.splashes.isEmpty();
        });
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS && !SEAS.isEmpty() && density() > 0.0
                && !ShadowPass.is(event)) {
            ChaseWater.draw(event, SEAS);
        }
    }

    // ------------------------------------------------------------------ what he's at

    private static void stir(ClientLevel level, Sea sea, ChaseView view, double much) {
        RandomSource random = level.random;
        EmilyChaseState state = view.state();
        if (state != sea.was) {
            if (state == EmilyChaseState.UNDERWATER_APPROACH || sea.was == EmilyChaseState.NORMAL) {
                // (come along part way through: what's been, has been)
                int at = state.ordinal();
                sea.burst = at > EmilyChaseState.SURFACE_BREACH.ordinal();
                sea.landed = at > EmilyChaseState.FORWARD_DIVE.ordinal();
                sea.sinceBreach = -1.0;
            }
            if (state == EmilyChaseState.MISSED_BITE_RECOVERY || state == EmilyChaseState.SUCCESSFUL_BITE || state == EmilyChaseState.UPWARD_LUNGE) {
                sea.fell = false;
                sea.bitten = false;
            }
            if (state == EmilyChaseState.UPWARD_LUNGE) {
                Vec3 at = view.at("throat");
                splash(sea, view, at, 7.0, 9.0, 7.0, 0.8, 34);
            }
            sea.was = state;
        }
        Vec3 fore = Vec3.directionFromRotation(0.0F, view.yaw());
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        Vec3 way = fore.scale(view.speed());
        double fast = Mth.clamp(view.speed() / 1.3, 0.0, 1.3);
        double surface = view.surface();
        if (sea.sinceBreach >= 0.0) {
            sea.sinceBreach++;
        }

        bubbles(level, view, much, random, way);
        fins(view, much, random, right, way, fast);
        switch (state) {
            case UNDERWATER_APPROACH -> crumb(sea, view, right, "chest", 0.10 + 0.25 * view.part(), 5.0);
            case DORSAL_REVEAL -> crumb(sea, view, right, "fin_4", 0.35 + 0.35 * view.part(), 5.0);
            case SURFACE_BREACH, FORWARD_DIVE -> {
                crumb(sea, view, right, "hips", 0.8, 8.0);
                breach(sea, view, much, random, fore, right, way);
            }
            case SWIM_ACCELERATION, HIGH_SPEED_PURSUIT, BITE_PREPARATION, AFTER_HER -> {
                crumb(sea, view, right, "hips", 0.55 + 0.45 * fast, 7.5);
                bow(view, much * (0.35 + 0.65 * fast), random, fore, right, way);
            }
            case UPWARD_LUNGE, BITE_CLOSURE -> {
                crumb(sea, view, right, "hips", 1.0, 8.0);
                bow(view, much * 0.75, random, fore, right, way);
                streaming(view, much * 1.6, random, way);
                if (state == EmilyChaseState.BITE_CLOSURE && !sea.bitten && view.part() >= 0.45) {
                    sea.bitten = true;
                    jaws(view, much, random, way);
                }
            }
            case MISSED_BITE_RECOVERY, SUCCESSFUL_BITE -> {
                crumb(sea, view, right, "hips", 1.0 - 0.4 * view.part(), 8.0);
                streaming(view, much * (1.0 - view.part()), random, way);
                Vec3 throat = view.at("throat");
                if (!sea.fell && throat.y < surface + 2.5) {
                    sea.fell = true;
                    splash(sea, view, throat.add(fore.scale(5.0)), 12.0, 17.0, 13.0, 0.45, 56);
                    burst(throat.add(fore.scale(5.0)), surface, 9.0, much * 1.2, random, way.scale(0.4), 0.75);
                }
            }
            case SUBMERGE -> {
                crumb(sea, view, right, "hips", 0.6 * (1.0 - view.part()), 7.0);
                for (int i = count(random, much * 7.0 * (1.0 - view.part())); i > 0; i--) {
                    Vec3 at = between(view, random).add(jitter(random, 7.0));
                    spray(new Vec3(at.x, surface + 0.3, at.z), new Vec3(0.0, 0.05 + 0.1 * random.nextDouble(), 0.0), 0.8, 14, random);
                }
            }
            default -> {
            }
        }
    }

    /** Up out of it: domed over his head, burst, pouring off him; then his chest down on it. */
    private static void breach(Sea sea, ChaseView view, double much, RandomSource random, Vec3 fore, Vec3 right, Vec3 way) {
        double surface = view.surface();
        Vec3 crown = view.at("crown");
        if (!sea.burst && crown.y > surface + 1.0) {
            sea.burst = true;
            sea.sinceBreach = 0.0;
            splash(sea, view, crown, 15.0, 15.0, 21.0, 0.5, 70);
            splash(sea, view, view.at("neck"), 21.0, 23.0, 12.0, 0.4, 62);
            burst(crown, surface, 11.0, much * 2.2, random, way.scale(0.5), 1.35);
        }
        if (sea.burst && !sea.landed) {
            streaming(view, much * 2.4 * Math.exp(-Math.max(0.0, sea.sinceBreach) / 55.0), random, way);
            // the sea still going up round him as the rest of him comes
            for (int i = count(random, much * 14.0 * (1.0 - 0.7 * view.part())); i > 0; i--) {
                double a = random.nextDouble() * Mth.TWO_PI;
                double r = 9.0 + random.nextDouble() * 5.0;
                Vec3 out = right.scale(Math.cos(a)).add(fore.scale(Math.sin(a)));
                Vec3 at = view.at("hips").add(out.scale(r));
                spray(new Vec3(at.x, surface + 0.5, at.z), out.scale(0.12 + 0.2 * random.nextDouble()).add(way.scale(0.6)).add(0.0, 0.25 + 0.45 * random.nextDouble(), 0.0),
                        2.2, 28, random);
            }
            for (int i = count(random, much * 6.0); i > 0; i--) {
                double a = random.nextDouble() * Mth.TWO_PI;
                Vec3 out = right.scale(Math.cos(a)).add(fore.scale(Math.sin(a)));
                Vec3 at = view.at(random.nextBoolean() ? "hips" : "tail_1").add(out.scale(9.0 + 11.0 * random.nextDouble()));
                bank(surface, new Vec3(at.x, surface + 2.0 + 14.0 * random.nextDouble() * random.nextDouble(), at.z), out.scale(0.08 + 0.14 * random.nextDouble()).add(way.scale(0.4))
                        .add(0.0, 0.08 + 0.16 * random.nextDouble(), 0.0), 5.0, 11.0 + 4.0 * random.nextDouble(), 0.6, 58, random);
            }
        }
        Vec3 chest = view.at("chest");
        if (view.state() == EmilyChaseState.FORWARD_DIVE && !sea.landed && (chest.y < surface + 4.0 || view.part() > 0.5)) {
            sea.landed = true;
            Vec3 at = chest.add(fore.scale(5.0));
            splash(sea, view, at, 25.0, 19.0, 23.0, 0.4, 76);
            splash(sea, view, view.at("snout"), 11.0, 13.0, 10.0, 0.6, 50);
            burst(at, surface, 15.0, much * 3.0, random, way.scale(0.4), 1.5);
        }
    }

    /** Along the two walls of his bow wave, off their tops; and mist hanging behind. */
    private static void bow(ChaseView view, double much, RandomSource random, Vec3 fore, Vec3 right, Vec3 way) {
        double fast = Mth.clamp(view.speed() / 1.3, 0.0, 1.3);
        Vec3 from = ChaseWater.cut(view);
        for (int i = count(random, much * 26.0); i > 0; i--) {
            int side = random.nextBoolean() ? 1 : -1;
            double s = Math.pow(random.nextDouble(), 1.6) * 0.8;
            double[] wall = ChaseWater.wall(s, fast, view.in() * 0.05, side);
            Vec3 at = from.add(right.scale(side * (wall[0] + wall[2] * 0.7))).subtract(fore.scale(s * ChaseWater.WALL_LONG))
                    .add(0.0, wall[1] * (0.6 + 0.4 * random.nextDouble()), 0.0);
            Vec3 going = right.scale(side * (0.10 + 0.28 * random.nextDouble()) * (0.5 + fast)).add(way.scale(0.35 + 0.25 * random.nextDouble()))
                    .add(0.0, 0.06 + 0.30 * random.nextDouble() * fast, 0.0);
            if (random.nextInt(3) == 0) {
                drop(at, going, 0.55, random);
            } else {
                spray(at, going, 1.5 + 1.5 * fast, 22, random);
            }
        }
        // (great banks of it either side of him and in among his fins, boiling up as high as they are and rolling out behind:
        // of all of him, only the tops of them stand out of it. How high: by where his highest fin's tip is)
        double tall = Math.max(8.0, view.at("fin_1").y - view.surface()) * Mth.clamp(0.75 + 0.3 * fast, 0.0, 1.0);
        for (int i = count(random, much * 11.0); i > 0; i--) {
            int side = random.nextBoolean() ? 1 : -1;
            double size = 0.6 + 0.6 * random.nextDouble();
            if (random.nextDouble() < 0.6) {
                // (about him, from before his fins to behind them, and carried along with him: low at its outsides)
                double back = -12.0 + 44.0 * random.nextDouble();
                double out = Math.pow(random.nextDouble(), 1.3);
                double most = tall * 1.2 * (1.0 - 0.55 * out) * Mth.clamp(0.55 + back / 18.0, 0.35, 1.0);
                Vec3 at = from.add(right.scale(side * (5.0 + 31.0 * out))).subtract(fore.scale(back))
                        .add(0.0, 1.0 + Math.max(0.0, most - 6.0) * Math.pow(random.nextDouble(), 0.8), 0.0);
                bank(view.surface(), at, way.scale(0.86 + 0.12 * random.nextDouble()).add(right.scale(side * (0.10 + 0.22 * random.nextDouble()))).add(0.0, 0.04 + 0.12 * random.nextDouble() * fast, 0.0),
                        5.0 + fast, 10.0 + (1.0 + 3.0 * fast) * size, 0.5, 40, random);
            } else {
                // (and left behind him: higher than his fins, and thinning away)
                double back = 22.0 + 50.0 * random.nextDouble();
                double out = random.nextDouble();
                double most = tall * 1.5 * (1.0 - 0.45 * out);
                Vec3 at = from.add(right.scale(side * 30.0 * out)).subtract(fore.scale(back))
                        .add(0.0, 1.5 + Math.max(0.0, most - 5.0) * Math.pow(random.nextDouble(), 0.7), 0.0);
                bank(view.surface(), at, way.scale(0.45 + 0.20 * random.nextDouble()).add(right.scale(side * (0.05 + 0.20 * random.nextDouble()))).add(0.0, 0.05 + 0.16 * random.nextDouble() * fast, 0.0),
                        6.0 + 1.5 * fast, 12.0 + (1.0 + 4.0 * fast) * size, 0.5, 46, random);
            }
        }
        // his tail lashing it up behind
        for (int i = count(random, much * 8.0); i > 0; i--) {
            Vec3 tail = view.at(random.nextBoolean() ? "tail_2" : "tail_4");
            if (tail.y > view.surface() - 7.0) {
                spray(new Vec3(tail.x, view.surface() + 0.4, tail.z).add(jitter(random, 4.5)), jitter(random, 0.16).add(way.scale(0.3)).add(0.0, 0.12 + 0.28 * random.nextDouble(), 0.0),
                        2.0, 24, random);
            }
        }
    }

    /** Where a fin goes through the surface: spray off both faces of it, more of it the faster it's coming up or along. */
    private static void fins(ChaseView view, double much, RandomSource random, Vec3 right, Vec3 way, double fast) {
        if (view.state() == EmilyChaseState.SUCCESSFUL_BITE || view.state() == EmilyChaseState.SUBMERGE) {
            much *= 0.4;
        }
        for (String fin : FINS) {
            Vec3 at = cut(view, fin);
            if (at == null) {
                continue;
            }
            double big = fin.length() == 1 ? 1.0 : 0.6;
            double lively = (view.state() == EmilyChaseState.DORSAL_REVEAL ? 0.9 : 0.35) + 0.9 * fast;
            for (int i = count(random, much * big * lively * 1.7); i > 0; i--) {
                int side = random.nextBoolean() ? 1 : -1;
                spray(at.add(right.scale(side * 0.4)).add(jitter(random, 0.6)), right.scale(side * (0.07 + 0.17 * random.nextDouble())).add(way.scale(0.4))
                        .add(0.0, 0.07 + 0.22 * random.nextDouble() * lively, 0.0), 1.15 * big + 0.3, 16, random);
            }
            if (random.nextDouble() < much * big * lively * 0.3) {
                mist(at.add(jitter(random, 1.5)).add(0.0, 1.0, 0.0), way.scale(0.35).add(0.0, 0.05, 0.0), 2.0 * big + 0.5, 6.0 * big, 0.34, 26, random);
            }
        }
    }

    /** Where fin {@code fin} goes through the surface; null: it's all under, or all clear. */
    public static Vec3 cut(ChaseView view, String fin) {
        Vec3 tip = view.at("fin_" + fin);
        Vec3 root = view.at("root_" + fin);
        double surface = view.surface();
        if (tip.y <= surface + 0.1 || root.y >= surface) {
            return null;
        }
        double k = (surface - root.y) / (tip.y - root.y);
        return new Vec3(Mth.lerp(k, root.x, tip.x), surface + 0.1, Mth.lerp(k, root.z, tip.z));
    }

    /** Water running off what's out of it, in drops, blown back as he goes. */
    private static void streaming(ChaseView view, double much, RandomSource random, Vec3 way) {
        for (String place : DRIPS) {
            Vec3 at = view.at(place);
            if (at.y < view.surface() + 1.5) {
                continue;
            }
            for (int i = count(random, much * 1.7); i > 0; i--) {
                Vec3 from = at.add(jitter(random, 2.2));
                if (random.nextInt(4) == 0) {
                    spray(from, way.scale(0.7).add(jitter(random, 0.1)), 1.1, 22, random);
                } else {
                    drop(from, way.scale(0.75).add(jitter(random, 0.05)), 0.6 + 0.4 * random.nextDouble(), random);
                }
            }
        }
    }

    /** His jaws shutting on air: what was in them and running off them, flung out. */
    private static void jaws(ChaseView view, double much, RandomSource random, Vec3 way) {
        Vec3 at = view.at("upper_teeth").add(view.at("lower_teeth")).scale(0.5);
        for (int i = count(random, much * 110.0); i > 0; i--) {
            Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize();
            Vec3 going = out.scale(0.25 + 0.55 * random.nextDouble()).add(way);
            if (i % 3 == 0) {
                spray(at.add(out.scale(1.5)), going, 1.5, 20, random);
            } else {
                drop(at.add(out.scale(1.5)), going, 0.7, random);
            }
        }
        for (int i = count(random, much * 10.0); i > 0; i--) {
            mist(at.add(jitter(random, 2.5)), way.scale(0.8).add(jitter(random, 0.1)), 3.0, 7.5, 0.45, 26, random);
        }
    }

    /** A great body of water thrown up from {@code at}, {@code size} across. */
    private static void burst(Vec3 at, double surface, double size, double much, RandomSource random, Vec3 drift, double force) {
        for (int i = count(random, much * 75.0); i > 0; i--) {
            double a = random.nextDouble() * Mth.TWO_PI;
            Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            double r = size * (0.5 + 0.6 * random.nextDouble());
            Vec3 going = out.scale((0.12 + 0.34 * random.nextDouble()) * force).add(drift).add(0.0, (0.35 + 0.75 * random.nextDouble()) * force, 0.0);
            Vec3 from = new Vec3(at.x + out.x * r, surface + 0.5 + random.nextDouble() * 2.0, at.z + out.z * r);
            if (i % 5 < 2) {
                drop(from, going, 0.9, random);
            } else {
                spray(from, going, 2.2 + 2.2 * random.nextDouble() * force, 38, random);
            }
        }
        for (int i = count(random, much * 38.0); i > 0; i--) {
            double a = random.nextDouble() * Mth.TWO_PI;
            Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            bank(surface, new Vec3(at.x, surface + 2.0 + random.nextDouble() * 15.0 * force, at.z).add(out.scale(size * (0.6 + 1.0 * random.nextDouble()))),
                    out.scale(0.12 + 0.3 * random.nextDouble() * force).add(drift.scale(0.6)).add(0.0, (0.06 + 0.24 * random.nextDouble()) * force, 0.0),
                    5.5, 11.0 + 6.0 * force, 0.66, 66, random);
        }
    }

    /** Off him under the water, streaming back; and coming up to the top over him. */
    private static void bubbles(ClientLevel level, ChaseView view, double much, RandomSource random, Vec3 way) {
        double n = switch (view.state()) {
            case UNDERWATER_APPROACH -> 10.0 + 14.0 * view.part();
            case DORSAL_REVEAL -> 22.0;
            case SUBMERGE, SUCCESSFUL_BITE -> 30.0;
            default -> 12.0;
        };
        for (int i = count(random, much * n); i > 0; i--) {
            Vec3 at = between(view, random).add(jitter(random, 5.0));
            if (at.y < view.surface() - 0.5) {
                thrown++;
                level.addAlwaysVisibleParticle(random.nextInt(3) == 0 ? ParticleTypes.BUBBLE : ParticleTypes.BUBBLE_COLUMN_UP, true, at.x, at.y, at.z,
                        way.x * 0.4, 0.05, way.z * 0.4);
            }
        }
    }

    // ------------------------------------------------------------------ odds and ends

    /** Somewhere along him, from his head to well down his tail. */
    private static Vec3 between(ChaseView view, RandomSource random) {
        String[] line = {"crown", "neck", "chest", "hips", "tail_1", "tail_2", "tail_3", "tail_4"};
        int i = random.nextInt(line.length - 1);
        Vec3 a = view.at(line[i]);
        return a.add(view.at(line[i + 1]).subtract(a).scale(random.nextDouble()));
    }

    private static void crumb(Sea sea, ChaseView view, Vec3 right, String from, double strength, double wide) {
        Vec3 at = view.at(from);
        sea.trail.addFirst(new Crumb(at.x, view.surface(), at.z, right.x, right.z, strength, wide, clock));
    }

    /** A ring of water flung up round {@code at}; {@code on}: how much of his way it goes on with. */
    private static void splash(Sea sea, ChaseView view, Vec3 at, double aside, double ahead, double high, double on, int life) {
        Vec3 way = Vec3.directionFromRotation(0.0F, view.yaw()).scale(view.speed() * on);
        sea.splashes.add(new Splash(at.x, view.surface(), at.z, view.yaw(), aside, ahead, high, way.x, way.z, clock, life, sea.splashes.size() * 7919 + (int) clock));
    }

    private static Vec3 jitter(RandomSource random, double by) {
        return new Vec3((random.nextDouble() - 0.5) * 2.0 * by, (random.nextDouble() - 0.5) * by, (random.nextDouble() - 0.5) * 2.0 * by);
    }

    private static int count(RandomSource random, double n) {
        int whole = (int) n;
        return whole + (random.nextDouble() < n - whole ? 1 : 0);
    }

    private static void spray(Vec3 at, Vec3 going, double size, int life, RandomSource random) {
        thrown++;
        float s = (float) (size * (0.7 + 0.6 * random.nextDouble()));
        Fx.of(ModParticles.WATER_SPRAY).at(at).velocity(going.x, going.y, going.z).life(life + random.nextInt(1 + life / 2)).size(s * 0.6F, s * 1.5F)
                .gravity(0.85F).friction(0.965F).spin((float) (random.nextDouble() - 0.5) * 0.12F)
                .colors(0.0, 0xE6FFFFFF, 0.55, 0xB4F2FAFF, 1.0, 0x00DCEEF6).spawn();
    }

    private static void mist(Vec3 at, Vec3 going, double from, double to, double thick, int life, RandomSource random) {
        thrown++;
        int a = (int) (255 * thick);
        Fx.of(ModParticles.WATER_MIST).at(at).velocity(going.x, going.y, going.z).life(life + random.nextInt(1 + life / 2)).size((float) from, (float) to)
                .gravity(0.02F).friction(0.95F).spin((float) (random.nextDouble() - 0.5) * 0.02F)
                .colors(0.0, 0x00F4FAFF, 0.12, a << 24 | 0xF4FAFF, 1.0, 0x00E6F2F8).soft().spawn();
    }

    /** A billow of thick mist, one of a bank of them: some whiter, some greyer, so that it has a shape to it; hanging, then thinning away. */
    private static void bank(double surface, Vec3 at, Vec3 going, double from, double to, double thick, int life, RandomSource random) {
        thrown++;
        double lit = 0.80 + 0.20 * random.nextDouble();
        int colour = (int) (246 * lit) << 16 | (int) (250 * lit) << 8 | (int) (255 * Math.min(1.0, lit + 0.02));
        int a = (int) (255 * thick) << 24;
        Fx.of(ModParticles.WATER_BANK).at(at).velocity(going.x, going.y, going.z).life(life + random.nextInt(1 + life / 2)).size((float) from, (float) to)
                .gravity(0.03F).friction(0.955F).spin((float) (random.nextDouble() - 0.5) * 0.022F)
                .colors(0.0, colour, 0.08, a | colour, 0.45, (int) (255 * thick * 0.85) << 24 | colour, 1.0, colour).soft().over(surface).spawn();
    }

    private static void drop(Vec3 at, Vec3 going, double size, RandomSource random) {
        thrown++;
        float s = (float) (size * (0.25 + 0.3 * random.nextDouble()));
        Fx.of(ModParticles.WATER_DROP).at(at).velocity(going.x, going.y, going.z).life(30 + random.nextInt(24)).size(s, s * 0.8F).gravity(1.0F).friction(0.985F)
                .vertical().aspect(1.6F).colors(0.0, 0xDCFFFFFF, 0.8, 0xB4E6F4FA, 1.0, 0x00DCEEF6).spawn();
    }

    private EmilyChaseEffects() {
    }
}
