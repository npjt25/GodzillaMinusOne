package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.client.render.NuclearCloud;
import com.npjt25.godzillaminusone.entity.GodzillaMinusZeroEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.RivalScene;
import com.npjt25.godzillaminusone.entity.RivalSceneScript;
import com.npjt25.godzillaminusone.entity.RivalSceneScript.Kind;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.registry.ModParticles;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Supplier;

/**
 * Godzilla Minus Zero's scenes with King Ghidorah as each client sees and hears them, by itself off the scene's own clock
 * ({@link RivalScene}), as TakaoEncounterEffects has his other self's battle: the server sends none of it. What happens at one
 * moment ({@link #CUES}) happens once, as the clock goes by it, and isn't made up to whoever comes late; what goes on for a while
 * goes by where the scene's got to.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RivalSceneEffects {
    private static final double SEEN_WITHIN = 400.0;
    /** The clock goes on at most this much in a tick by itself: any more, or back, and it's been put there. */
    private static final double STEP = 8.0;
    /** How far sound gets in a tick (blocks). */
    private static final double SOUND_SPEED = 17.0;
    private static final Map<Integer, Seen> SCENES = new HashMap<>();
    private static int cued;
    /** What his breath's done to the clouds. shortcut: one at a time in a world: with two pairs at it within half a minute of each other, the first hole closes at once. */
    @Nullable
    private static Pierced pierced;

    private static final class Seen {
        double last = Double.NaN;
        int unseen;
        @Nullable
        Now now;
    }

    /** One of them, this tick. {@code much}: how many of its particles are wanted (0: none). */
    private record Now(ClientLevel level, RivalScene scene, double n, double much, RandomSource random, Seen seen) {
        Vec3 zero(String point) {
            return this.scene.on(this.n, false, point);
        }

        Vec3 king(String point) {
            return this.scene.on(this.n, true, point);
        }

        boolean first() {
            return this.scene.kind() == Kind.FIRST_CONTACT;
        }
    }

    private record Cue(Kind kind, double at, Consumer<Now> what) {
    }

    private static final List<Cue> CUES = new ArrayList<>();

    /** How many cues have gone by (the in-game checks). */
    public static int cued() {
        return cued;
    }

    public static int cues(Kind kind) {
        return (int) CUES.stream().filter(c -> c.kind == kind).count();
    }

    // ------------------------------------------------------------------ keeping time

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            SCENES.clear();
            pierced = null;
            return;
        }
        if (event.phase == TickEvent.Phase.START || mc.isPaused()) {
            return;
        }
        Map<Integer, RivalScene> on = new HashMap<>();
        for (Entity entity : level.entitiesForRendering()) {
            RivalScene scene = entity instanceof GodzillaMinusZeroEntity zero ? zero.scene().scene() : entity instanceof KingGhidorahEntity king ? king.scene().scene() : null;
            if (scene != null) {
                on.putIfAbsent(scene.zero(), scene);
            }
        }
        SCENES.values().removeIf(s -> {
            boolean gone = ++s.unseen > 3;
            if (gone) {
                s.now = null;
            }
            return gone;
        });
        on.forEach((id, scene) -> tick(level, scene, SCENES.computeIfAbsent(id, k -> new Seen())));
        if (pierced != null && pierced.level != level) {
            pierced = null;
        }
    }

    private static void tick(ClientLevel level, RivalScene scene, Seen seen) {
        double n = scene.n(level);
        double away = eye().distanceTo(scene.place(n, false));
        boolean wanted = (scene.kind() == Kind.FIRST_CONTACT ? Config.FIRST_CONTACT_PARTICLES : Config.ROUND_ONE_PARTICLES).get();
        double much = !wanted || away > SEEN_WITHIN ? 0.0 : TakaoEffects.setting() * Mth.clamp(1.3 - away / 330.0, 0.2, 1.0);
        Now now = new Now(level, scene, n, much, level.random, seen);
        seen.unseen = 0;
        seen.now = now;
        double last = seen.last;
        seen.last = n;
        if (now.first() && n >= RivalSceneScript.CLOUDS && (pierced == null || pierced.scene.start() != scene.start())) {
            pierced = pierce(level, scene);         // (whoever comes late too: it's there for a good while)
        }
        if (n > last && n - last <= STEP) {
            for (Cue cue : CUES) {
                if (cue.kind == scene.kind() && cue.at > last && cue.at <= n) {
                    cued++;
                    cue.what.accept(now);
                }
            }
        }
        if (now.first()) {
            meeting(now);
        } else {
            beating(now);
        }
    }

    private static Vec3 eye() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private static double ramp(double n, double from, double to) {
        return TakaoBattle.ramp(n, from, to);
    }

    /** 0 before {@code from}, up to 1 at {@code full}, 1 till {@code fades}, back to 0 at {@code till}. */
    private static double during(double n, double from, double full, double fades, double till) {
        return ramp(n, from, full) * (1.0 - ramp(n, fades, till));
    }

    private static boolean flashes() {
        return !ClientConfig.NO_FLASHING.get() && !Minecraft.getInstance().options.hideLightningFlash().get();
    }

    // ------------------------------------------------------------------ what happens at one moment

    private static void first(double n, Consumer<Now> what) {
        CUES.add(new Cue(Kind.FIRST_CONTACT, n, what));
    }

    private static void round(double n, Consumer<Now> what) {
        CUES.add(new Cue(Kind.ROUND_ONE, n, what));
    }

    static {
        // ---- the first time they meet
        first(24.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_IDLE.get(), 12.0F, 0.8F));
        first(70.0, now -> zero(now, "throat", ModSounds.EMILY_CHASE_RECOVERY.get(), 10.0F, 0.6F));
        first(122.0, now -> king(now, "mouth_l", ModSounds.KING_GHIDORAH_IDLE.get(), 11.0F, 0.95F));
        first(176.0, now -> {
            play(now, ModSounds.KING_GHIDORAH_ROAR_2.get(), 1.0F, 420.0, true, "mouth_c", n -> 1.6);
            rings(now, true, "mouth_c", 24);
        });
        first(180.0, now -> rings(now, true, "mouth_r", 18));
        first(184.0, now -> rings(now, true, "mouth_l", 16));
        first(214.0, now -> {
            // (his answer runs straight on into his charge)
            play(now, ModSounds.GODZILLA_ROAR2.get(), 1.0F, 420.0, false, "throat", n -> 1.8 * (1.0 - ramp(n, 272.0, 300.0)));
            rings(now, false, "throat", 42);
        });
        first(270.0, now -> zero(now, "tail", ModSounds.KING_GHIDORAH_RUMBLE.get(), 9.0F, 0.7F));
        // (each plate of his middle row as it's punched up and lights)
        for (Map.Entry<String, Integer> plate : RivalSceneScript.of(Kind.FIRST_CONTACT).plates().entrySet()) {
            if (plate.getKey().length() <= 3 && !List.of("T2", "T3", "T5", "T6", "T8", "T9", "T13", "T14", "T11").contains(plate.getKey())) {
                int at = plate.getValue();
                float up = (float) ramp(at, 290.0, 552.0);
                first(at, now -> {
                    Vec3 where = plateAt(now, plate.getKey());
                    sound(ModSounds.MINUS_ZERO_DORSAL_FIN_PUNCH_UP.get(), where, 7.0F + 6.0F * up, 0.72F + 0.3F * up);
                    shake(now, where, 130.0, 0.12F + 0.22F * up, 0.35F);
                    if (now.much > 0.0) {
                        light(where, 6.0F + 8.0F * up, 0x90A8E4FF, 10);
                        for (int i = count(now, 7.0 + 7.0 * up); i > 0; i--) {
                            vapour(where, 1.8 + 1.4 * up, now.random);
                        }
                    }
                });
            }
        }
        first(300.0, now -> play(now, ModSounds.GODZILLA_FULL_CHARGE.get(), 0.6F, 300.0, false, "back", n -> 0.35 + 0.65 * ramp(n, 300.0, 520.0)));
        first(392.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_IDLE.get(), 12.0F, 0.7F));
        first(430.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 13.0F, 0.9F));
        first(546.0, now -> play(now, ModSounds.GODZILLA_FULL_CHARGE.get(), 1.0F, 340.0, false, "chest", n -> 1.5 * (1.0 - ramp(n, 690.0, 700.0))));
        first(610.0, now -> play(now, ModSounds.GODZILLA_INHALE.get(), 1.0F, 300.0, false, "throat", n -> 1.3));
        first(650.0, now -> {
            king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 15.0F, 0.8F);
            Vec3 at = ground(now, now.scene.place(now.n, true));
            shake(now, at, 160.0, 0.7F, 0.8F);
            gust(now, at, 1.7F);
        });
        first(662.0, now -> {
            play(now, ModSounds.KING_GHIDORAH_FLYING.get(), 1.0F, 260.0, true, "chest", n -> 1.0);
            gust(now, ground(now, now.scene.place(now.n, true)), 1.2F);
        });
        first(RivalSceneScript.RETRACT, now -> {
            zero(now, "back", ModSounds.MINUS_ZERO_CHARGED_2ND_TIME.get(), 18.0F, 1.0F);
            shake(now, now.zero("back"), 200.0, 0.9F, 0.6F);
        });
        first(RivalSceneScript.FIRE, now -> {
            zero(now, "throat", ModSounds.GODZILLA_CHARGE.get(), 20.0F, 0.9F);
            zero(now, "throat", ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 24.0F, 1.0F);
            Vec3 mouth = now.zero("throat");
            shake(now, mouth, 300.0, 1.7F, 1.2F);
            Vec3 feet = ground(now, now.scene.place(now.n, false));
            gust(now, feet, 1.8F);
            if (now.much > 0.0) {
                light(mouth, 30.0F, 0xC0B8E8FF, 9);
                for (int i = count(now, 34.0); i > 0; i--) {
                    // (the air thrown off his mouth, all round the beam)
                    Vec3 off = across(now.scene.script().beamWay, now.random).scale(0.55 + 0.5 * now.random.nextDouble());
                    Vec3 v = now.scene.way(off);
                    Fx.of(ModParticles.SMOKE).soft().at(mouth.add(v.scale(4.0))).velocity(v.x, v.y, v.z).life(26 + now.random.nextInt(18)).friction(0.88F)
                            .size(2.0F, 8.0F).colors(0.0F, 0xB0E4F4FF, 0.4F, 0x60C4D8E4, 1.0F, 0x00C4D8E4).spawn();
                }
            }
        });
        for (int n : new int[] {746, 786}) {
            first(n, now -> zero(now, "throat", ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), n == 746 ? 20.0F : 13.0F, n == 746 ? 0.97F : 0.9F));
        }
        // the dodge
        first(718.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 14.0F, 1.35F));
        first(RivalSceneScript.NEAR_MISS, now -> {
            Vec3 by = byHim(now);
            king(now, "mouth_c", ModSounds.KING_GHIDORAH_KNOCKBACK_HURT.get(), 13.0F, 1.2F);
            sound(ModSounds.STORM_STRIKE.get(), by, 10.0F, 1.4F);
            shake(now, by, 200.0, 0.9F, 0.6F);
            if (flashes()) {
                light(by, 26.0F, 0xE0E8F8FF, 7);
                light(by, 52.0F, 0x4060B8FF, 11);
            }
        });
        first(RivalSceneScript.CLOUDS, now -> {
            if (pierced != null) {
                sound(ModSounds.KING_GHIDORAH_CLOUD_BURST.get(), pierced.at, 30.0F, 0.7F);
            }
        });
        first(RivalSceneScript.SPENT, RivalSceneEffects::goesOff);
        first(858.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_KNOCKBACK_HURT.get(), 14.0F, 0.85F));
        first(868.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 13.0F, 0.75F));
        first(RivalSceneScript.LAND, now -> {
            Vec3 at = ground(now, now.scene.place(now.n, true));
            sound(ModSounds.KING_GHIDORAH_HEAVY_LANDING.get(), at, 20.0F, 1.0F);
            shake(now, at, 240.0, 1.9F, 1.4F);
            landed(now, at, 2.4F, 60);
        });
        first(898.0, now -> zero(now, "throat", ModSounds.EMILY_CHASE_RECOVERY.get(), 12.0F, 0.55F));

        // ---- the end of round one
        round(2.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 13.0F, 1.2F));
        round(RivalSceneScript.SHOVE, now -> {
            Vec3 at = now.zero("chest");
            sound(ModSounds.GODZILLA_STOMP.get(), at, 16.0F, 0.75F);
            zero(now, "throat", ModSounds.GODZILLA_HURT.get(), 13.0F, 0.7F);
            shake(now, at, 180.0, 1.4F, 0.9F);
            gust(now, ground(now, now.scene.place(now.n, false)), 1.6F);
        });
        for (int n : new int[] {20, 32, 45, 430, 446}) {
            round(n, now -> step(now, false, n % 3 == 2 ? "foot_r" : "foot_l", 1.1F));
        }
        for (int n : new int[] {54, 96, 214, 310, 488}) {
            round(n, now -> zero(now, "throat", ModSounds.EMILY_CHASE_RECOVERY.get(), n > 480 ? 6.0F : 11.0F, n > 300 ? 0.5F : 0.6F));
        }
        round(58.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_IDLE.get(), 13.0F, 0.8F));
        round(RivalSceneScript.SURGE, now -> {
            king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 15.0F, 0.95F);
            gust(now, ground(now, now.scene.place(now.n, true)), 1.8F);
        });
        for (int n : new int[] {84, 94, 104, 114, 124}) {
            round(n, now -> step(now, true, n % 20 == 4 ? "foot_r" : "foot_l", 1.2F));
        }
        round(122.0, now -> {
            sound(ModSounds.GODZILLA_STOMP.get(), now.zero("chest"), 14.0F, 0.9F);
            shake(now, now.zero("chest"), 150.0, 1.0F, 0.8F);
        });
        round(138.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_BITE.get(), 13.0F, 0.75F));
        round(143.0, now -> zero(now, "throat", ModSounds.GODZILLA_MINE_SNARL.get(), 12.0F, 0.8F));
        round(170.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 13.0F, 0.8F));
        round(186.0, now -> zero(now, "throat", ModSounds.GODZILLA_HURT.get(), 9.0F, 0.6F));
        round(212.0, now -> king(now, "mouth_r", ModSounds.KING_GHIDORAH_IDLE.get(), 13.0F, 0.75F));
        round(258.0, now -> king(now, "mouth_r", ModSounds.GODZILLA_CHARGE.get(), 9.0F, 1.5F));
        round(RivalSceneScript.FIRST_BEAM, now -> struck(now, "mouth_r", "chest", 1.0F));
        round(273.0, now -> zero(now, "throat", ModSounds.GODZILLA_HURT.get(), 14.0F, 0.62F));
        round(318.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_IDLE.get(), 13.0F, 0.68F));
        round(338.0, now -> king(now, "mouth_c", ModSounds.GODZILLA_CHARGE.get(), 11.0F, 1.35F));
        round(RivalSceneScript.SECOND_BEAM, now -> struck(now, "mouth_c", "throat", 1.35F));
        round(354.0, now -> play(now, ModSounds.GODZILLA_DEATH.get(), 0.9F, 300.0, false, "throat", n -> 1.0 - 0.5 * ramp(n, 400.0, 450.0)));
        round(RivalSceneScript.RELEASE, now -> king(now, "mouth_l", ModSounds.KING_GHIDORAH_BITE.get(), 9.0F, 0.6F));
        round(RivalSceneScript.IMPACT, now -> {
            Vec3 at = ground(now, now.zero("chest"));
            sound(ModSounds.KING_GHIDORAH_HEAVY_LANDING.get(), at, 20.0F, 0.75F);
            sound(ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), at, 16.0F, 0.8F);
            shake(now, at, 260.0, 2.4F, 1.8F);
            landed(now, at, 2.6F, 70);
            landed(now, ground(now, now.zero("head")), 1.8F, 40);
        });
        round(470.0, now -> sound(ModSounds.KING_GHIDORAH_RUMBLE.get(), ground(now, now.zero("chest")), 9.0F, 0.8F));
        round(506.0, now -> king(now, "chest", ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 11.0F, 0.7F));
        round(516.0, now -> king(now, "mouth_c", ModSounds.KING_GHIDORAH_IDLE.get(), 12.0F, 0.72F));
    }

    /** Whereabouts a plate is: his tail's by how late it lights, his back's up to his neck. */
    private static Vec3 plateAt(Now now, String plate) {
        double k = ramp(now.scene.script().lit(plate), 290.0, 420.0);
        double up = ramp(now.scene.script().lit(plate), 420.0, 552.0);
        return up > 0.0 ? now.zero("hips").lerp(now.zero("back"), 0.35 + 0.65 * up) : now.zero("tail").lerp(now.zero("hips"), k);
    }

    /** The place on his beam that's nearest King Ghidorah's chest. */
    private static Vec3 byHim(Now now) {
        Vec3 from = now.scene.world(now.scene.script().beamFrom);
        Vec3 way = now.scene.way(now.scene.script().beamWay);
        return from.add(way.scale(Math.max(0.0, now.king("chest").subtract(from).dot(way))));
    }

    /** One of a head's point-blank beams going into him. */
    private static void struck(Now now, String mouth, String where, float hard) {
        Vec3 at = now.zero(where);
        play(now, ModSounds.KING_GHIDORAH_GRAVITY_BEAM.get(), 1.05F, 300.0, true, mouth, over(now.n));
        sound(ModSounds.STORM_STRIKE.get(), at, 14.0F, 0.9F);
        sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), at, 14.0F, 0.75F / hard);
        shake(now, at, 220.0, 1.5F * hard, 1.0F);
        if (flashes()) {
            light(at, 19.0F * hard, 0xD0FFF4C8, 8);
            light(at, 40.0F * hard, 0x38FFC030, 13);
        }
        if (now.much <= 0.0) {
            return;
        }
        for (int i = count(now, 30.0 * hard); i > 0; i--) {
            ember(at, 0.35 + 0.75 * now.random.nextDouble(), now.random);
        }
        for (int i = count(now, 34.0 * hard); i > 0; i--) {
            Vec3 v = TakaoEffects.around(now.random).scale(0.25 + 0.35 * now.random.nextDouble());
            Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at.add(v.scale(5.0))).velocity(v.x, v.y + 0.06, v.z).life(60 + now.random.nextInt(50)).friction(0.9F)
                    .size(1.8F, 6.5F * hard).spin((now.random.nextFloat() - 0.5F) * 0.08F)
                    .colors(0.0F, 0xFFFFD070, 0.1F, 0xF0803010, 0.25F, 0xF01C1918, 0.7F, 0xA0242120, 1.0F, 0x00302C2A).spawn();
        }
    }

    /** (The beam's sound, for as long as the beam that began at {@code from} lasts, and dying away.) */
    private static DoubleUnaryOperator over(double from) {
        return n -> n > from + 30.0 ? -1.0 : 1.6 * (1.0 - ramp(n, from + RivalSceneScript.BEAM_FOR, from + 28.0));
    }

    // ------------------------------------------------------------------ what goes on

    private static boolean beat(Now now, int ticks) {
        return now.level.getGameTime() % ticks == 0;
    }

    private static void meeting(Now now) {
        double n = now.n;
        double charge = during(n, 286.0, 560.0, RivalSceneScript.RETRACT, RivalSceneScript.RETRACT + 8);
        if (beat(now, 6)) {
            if (charge > 0.0) {
                shake(now, now.zero("chest"), 200.0, (float) (0.12 + 0.5 * charge), 0.5F);
            } else if (n > 218.0 && n < RivalSceneScript.IGNITION) {
                shake(now, now.zero("throat"), 200.0, 0.6F, 0.5F);
            } else if (n > RivalSceneScript.FIRE && n < RivalSceneScript.SPENT) {
                shake(now, now.zero("throat"), 260.0, (float) (0.9 - 0.7 * ramp(n, 770.0, RivalSceneScript.SPENT)), 0.5F);
            }
        }
        if (now.much <= 0.0) {
            return;
        }
        RandomSource random = now.random;
        if (charge > 0.0) {
            // (vapour off what's lit of him so far, dust shaken up round his feet, sparks)
            double lit = ramp(n, 290.0, 552.0);
            for (int i = count(now, 1.2 + 4.0 * charge); i > 0; i--) {
                double f = random.nextDouble() * lit;
                Vec3 at = f < 0.45 ? now.zero("tail").lerp(now.zero("hips"), f / 0.45) : now.zero("hips").lerp(now.zero("back"), (f - 0.45) / 0.55);
                vapour(at, 1.0 + 1.4 * charge, random);
                if (random.nextInt(3) == 0) {
                    Fx.beamSpark(at, 5.0, 0xFFE8FAFF, 0xFF58B8FF, 0x000050C0);
                }
            }
            if (beat(now, 9)) {
                billow(now, ground(now, now.scene.place(n, false)).add(TakaoEffects.spread(random, 7.0, 0.0, 7.0)), (float) (0.2 + 0.35 * charge));
            }
        }
        double throat = during(n, 612.0, 648.0, RivalSceneScript.FIRE, RivalSceneScript.FIRE + 4);
        if (throat > 0.0 && beat(now, 2)) {
            light(now.zero("throat"), (float) (4.0 + 12.0 * throat), (int) (0x90 * throat) << 24 | 0xC8ECFF, 5);
        }
        Vec3 end = now.scene.beamEnd(n);
        if (end != null) {
            // his beam's light on everything round it; mist and sparks off it
            double strong = 1.0 - 0.8 * ramp(n, RivalSceneScript.THIN, RivalSceneScript.SPENT);
            Vec3 mouth = now.zero("throat");
            if (beat(now, 3)) {
                int blue = (int) (0x30 * strong) << 24 | 0x48A8FF;
                Fx.of(ModParticles.BLAZE).at(ground(now, mouth.lerp(end, 0.1)).add(0.0, 0.4, 0.0)).life(8).size(55.0F, 60.0F).flat().additive()
                        .colors(0.0F, blue, 0.4F, blue, 1.0F, blue & 0xFFFFFF).spawn();
                light(mouth, (float) (17.0 * strong), (int) (0x60 * strong) << 24 | 0x9CD8FF, 6);
            }
            double length = Math.min(200.0, end.distanceTo(mouth));
            Vec3 way = end.subtract(mouth).normalize();
            for (int i = count(now, 5.0 * strong); i > 0; i--) {
                Vec3 at = mouth.add(way.scale(length * random.nextDouble()));
                Fx.beamSpark(at, 4.0, 0xFFF0FCFF, 0xFF60C0FF, 0x000040B0);
                if (random.nextInt(2) == 0) {
                    vapour(at, 1.6, random);
                }
            }
        }
        if (pierced != null && pierced.scene.start() == now.scene.start()) {
            double since = n - RivalSceneScript.SPENT;
            if (since >= 0.0 && since < 34.0 && Config.FIRST_CONTACT_EXPLOSION.get() && flashes()) {
                now.level.setSkyFlashTime(2);       // (as bright as day under it)
            }
        }
        if (n > 700.0 && n < RivalSceneScript.DESCENT && beat(now, 7)) {
            Vec3 under = ground(now, now.scene.place(n, true));
            billow(now, under.add(TakaoEffects.spread(random, 14.0, 0.0, 14.0)), 0.45F);
        }
        if (n > RivalSceneScript.SPENT) {
            smouldering(now, 1.6 * ramp(n, RivalSceneScript.SPENT, RivalSceneScript.DESCENT));
        }
    }

    private static void beating(Now now) {
        double n = now.n;
        if (beat(now, 6) && (n > 140.0 && n < 205.0 || n > 276.0 && n < 290.0)) {
            shake(now, now.zero("chest"), 120.0, 0.25F, 0.5F);
        }
        if (now.much <= 0.0) {
            return;
        }
        smouldering(now, 0.9 + 1.3 * ramp(n, RivalSceneScript.FIRST_BEAM, RivalSceneScript.FIRST_BEAM + 6) - 0.7 * ramp(n, RivalSceneScript.IMPACT, now.scene.script().length));
        if (n > RivalSceneScript.FIRST_BEAM) {
            // (thick and black out of the wound in his chest)
            for (int i = count(now, 1.5); i > 0; i--) {
                black(now.zero("chest"), 2.0, now.random);
            }
        }
        if (n > RivalSceneScript.SECOND_BEAM) {
            for (int i = count(now, 1.2); i > 0; i--) {
                black(now.zero("throat"), 1.5, now.random);
            }
        }
        if (n > RivalSceneScript.SURGE && n < RivalSceneScript.HOLD && beat(now, 2)) {
            billow(now, ground(now, now.scene.place(n, true)).add(TakaoEffects.spread(now.random, 6.0, 0.0, 6.0)), 0.5F);
        }
        for (int beam : new int[] {RivalSceneScript.FIRST_BEAM, RivalSceneScript.SECOND_BEAM}) {
            if (n >= beam && n < beam + RivalSceneScript.BEAM_FOR) {
                for (int i = count(now, 7.0); i > 0; i--) {
                    ember(now.zero(beam == RivalSceneScript.FIRST_BEAM ? "chest" : "throat"), 0.3 + 0.5 * now.random.nextDouble(), now.random);
                }
            }
        }
    }

    /** Smoke off his shoulders and from between his plates, embers in it. */
    private static void smouldering(Now now, double hard) {
        RandomSource random = now.random;
        for (int i = count(now, 1.7 * hard); i > 0; i--) {
            Vec3 at = switch (random.nextInt(4)) {
                case 0 -> now.zero("chest").add(TakaoEffects.spread(random, 7.0, 4.0, 5.0)).add(0.0, 6.0, 0.0);
                case 1 -> now.zero("head");
                case 2 -> now.zero("hips").lerp(now.zero("tail"), 0.5 * random.nextDouble());
                default -> now.zero("hips").lerp(now.zero("back"), random.nextDouble());
            };
            black(at, 1.25, random);
            if (random.nextInt(3) == 0) {
                ember(at, 0.12, random);
            }
        }
    }

    // ------------------------------------------------------------------ what his breath does to the sky

    /** Where, and in which of the scenes, his breath went into the clouds (or would have). */
    private record Pierced(ClientLevel level, RivalScene scene, Vec3 at) {
        /** Ticks since. (The scene's clock stops with it; the clouds are a while longer closing.) */
        double since(float partialTick) {
            return ScriptClock.now(this.level, partialTick) - this.scene.start() - RivalSceneScript.CLOUDS;
        }
    }

    /** How long after his breath reached the clouds they've closed again (ticks). */
    private static final double CLOSED = 520.0;

    private static Pierced pierce(ClientLevel level, RivalScene scene) {
        Vec3 from = scene.world(scene.script().beamFrom);
        Vec3 way = scene.way(scene.script().beamWay);
        double far = RivalSceneScript.GOES_OFF;
        for (StormClient.Seen storm : StormClient.storms()) {
            double to = (storm.base(1.0F) + storm.storm.thickness * 0.5 - from.y) / way.y;
            Vec3 at = from.add(way.scale(to));
            if (to > 150.0 && to < 420.0 && Math.hypot(at.x - storm.x(1.0F), at.z - storm.z(1.0F)) < storm.storm.radius) {
                far = to;
            }
        }
        return new Pierced(level, scene, from.add(way.scale(far)));
    }

    private static boolean through(StormClient.Seen storm) {
        return pierced != null && Config.FIRST_CONTACT_CLOUDS.get() && pierced.since(1.0F) < CLOSED
                && Math.hypot(pierced.at.x - storm.x(1.0F), pierced.at.z - storm.z(1.0F)) < storm.storm.radius
                && Math.abs(pierced.at.y - storm.base(1.0F)) < storm.storm.thickness + 30.0;
    }

    /** The hole his breath's made in {@code storm}: widening as it goes through, thrown wide by the explosion, and slowly closing. Null: none. */
    @Nullable
    static StormClient.Hole hole(StormClient.Seen storm, float partialTick) {
        if (!through(storm)) {
            return null;
        }
        double t = pierced.since(partialTick);
        double blast = RivalSceneScript.SPENT - RivalSceneScript.CLOUDS;
        double wide = 44.0 * ramp(t, 0.0, blast) + (Config.FIRST_CONTACT_EXPLOSION.get() ? 62.0 : 0.0) * ramp(t, blast, blast + 26.0);
        wide *= 1.0 - ramp(t, blast + 90.0, CLOSED);
        return wide <= 0.1 ? null : new StormClient.Hole(pierced.at, (float) wide);
    }

    /** How blue the light in {@code storm} is with his breath in it, going golden white, then the explosion's orange. */
    static float[] tint(StormClient.Seen storm, float partialTick) {
        if (!through(storm)) {
            return new float[4];
        }
        double t = pierced.since(partialTick);
        float gold = (float) ramp(t, 14.0, 36.0);
        float fire = (float) ramp(t, 52.0, 80.0);
        return new float[] {Mth.lerp(fire, Mth.lerp(gold, 0.18F, 1.0F), 1.0F), Mth.lerp(fire, Mth.lerp(gold, 0.55F, 0.88F), 0.50F),
                Mth.lerp(fire, Mth.lerp(gold, 1.0F, 0.60F), 0.12F), (float) (1.0 - ramp(t, 260.0, 340.0))};
    }

    /** The lights it is in {@code storm} meanwhile ({@link StormClient.Seen#lamps}), instead of its own. False: none of it's there. */
    static boolean lights(StormClient.Seen storm, float[][] lamps, float partialTick) {
        if (!through(storm)) {
            return false;
        }
        double t = pierced.since(partialTick);
        double blast = RivalSceneScript.SPENT - RivalSceneScript.CLOUDS;
        double bright = 1.3 * ramp(t, 0.0, 10.0);
        if (Config.FIRST_CONTACT_EXPLOSION.get()) {
            double burst = Math.max(0.0, t - blast);
            bright += (flashes() ? 5.0 : 0.8) * ramp(t, blast, blast + 3.0) * Math.exp(-burst / 45.0);
        }
        bright *= 1.0 - ramp(t, 200.0, 330.0);
        if (bright < 0.01) {
            return false;
        }
        for (int i = 0; i < 2; i++) {
            // (one under it, one in it)
            lamps[i][0] = (float) (pierced.at.x - storm.x(partialTick));
            lamps[i][1] = i == 0 ? -6.0F : 30.0F;
            lamps[i][2] = (float) (pierced.at.z - storm.z(partialTick));
            lamps[i][3] = (float) (bright * (i == 0 ? 0.7 : 0.6));
        }
        return true;
    }

    /** All that energy going off, high up: seen at once; heard, and felt, when it gets here. */
    private static void goesOff(Now now) {
        if (!Config.FIRST_CONTACT_EXPLOSION.get() || pierced == null) {
            return;
        }
        Vec3 at = pierced.at;
        NuclearCloud.spawn(at, false, 1.0F);
        Fx.atomicBlast(at, false);
        Fx.of(ModParticles.SHOCKWAVE).at(at).life(36).size(8.0F, 210.0F).fullBright().colors(0.0F, 0x90FFFFFF, 0.3F, 0x38FFF0D0, 1.0F, 0x00FFFFFF).spawn();
        int late = (int) Math.min(60.0, eye().distanceTo(at) / SOUND_SPEED);
        ClientLevel level = now.level;
        Vec3 under = ground(now, now.scene.place(now.n, false).add(now.scene.place(now.n, true)).scale(0.5));
        ClientFx.addEmitter(late + 2, tick -> {
            if (tick == late && Minecraft.getInstance().level == level) {
                double near = Mth.clamp(1.15 - eye().distanceTo(at) / 900.0, 0.0, 1.0);
                Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ModSounds.GODZILLA_ATOMIC_BLAST.get(), SoundSource.HOSTILE, (float) near, 0.85F,
                        SoundInstance.createUnseededRandom(), eye().x, eye().y + 8.0, eye().z));
                if (Config.FIRST_CONTACT_SHAKE.get() && near > 0.0) {
                    ClientFx.shake((float) (2.6 * near), 3.0F);
                }
                if (now.much > 0.0) {
                    // (the wave of it over the ground)
                    Fx.groundRing(under, 170.0F, 34, 0x70FFFFFF);
                    for (int i = count(now, 26.0); i > 0; i--) {
                        billow(now, ground(now, under.add(TakaoEffects.spread(now.random, 60.0, 0.0, 60.0))), 0.35F);
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------------ bits of it

    private static int count(Now now, double n) {
        return TakaoEffects.count(now.random, n * now.much);
    }

    /** The top of the ground at a place, by where the two of them stand if it's out of sight. */
    private static Vec3 ground(Now now, Vec3 at) {
        double floor = now.scene.origin().y;
        int y = now.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        return new Vec3(at.x, Math.abs(y - floor) > 24.0 ? floor : y, at.z);
    }

    private static Vec3 across(Vec3 way, RandomSource random) {
        Vec3 off = TakaoEffects.around(random);
        return off.subtract(way.scale(off.dot(way))).normalize();
    }

    private static void light(Vec3 at, float size, int colour, int life) {
        Fx.of(ModParticles.BLAZE).at(at).life(life).size(size, size * 1.15F).additive().colors(0.0F, colour, 0.4F, colour, 1.0F, colour & 0xFFFFFF).spawn();
    }

    private static void vapour(Vec3 at, double size, RandomSource random) {
        Fx.of(ModParticles.SMOKE).soft().at(at.add(TakaoEffects.spread(random, 2.6, 2.0, 2.6))).velocity(random.nextGaussian() * 0.04, 0.12 + 0.12 * random.nextDouble(), random.nextGaussian() * 0.04)
                .life(34 + random.nextInt(30)).friction(0.97F).size((float) size, (float) (4.2 * size)).spin((random.nextFloat() - 0.5F) * 0.04F)
                .colors(0.0F, 0x00D8F0FF, 0.15F, 0x78D8F0FF, 0.6F, 0x40B8CCD8, 1.0F, 0x00B8CCD8).spawn();
    }

    private static void black(Vec3 at, double size, RandomSource random) {
        Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at.add(TakaoEffects.spread(random, 1.6, 1.2, 1.6))).velocity(0.02 + random.nextGaussian() * 0.02, 0.12 + 0.08 * random.nextDouble(), random.nextGaussian() * 0.02)
                .life(70 + random.nextInt(50)).friction(0.985F).size((float) (0.8 * size), (float) (3.2 * size)).spin((random.nextFloat() - 0.5F) * 0.03F)
                .colors(0.0F, 0x00141211, 0.1F, 0xD0181514, 0.45F, 0x9028241F, 1.0F, 0x00484442).spawn();
    }

    private static void ember(Vec3 at, double fast, RandomSource random) {
        Vec3 v = TakaoEffects.around(random).add(0.0, 0.4, 0.0).scale(fast);
        Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(24 + random.nextInt(34)).size(0.5F, 0.1F).additive().gravity(0.35F).friction(0.96F)
                .colors(0.0F, 0xFFFFF0B0, 0.4F, 0xFFFF8A20, 1.0F, 0x00901800).spawn();
    }

    /** Air thrown over the ground round a place: a wing's beat, a blow. */
    private static void gust(Now now, Vec3 at, float size) {
        if (now.much > 0.0) {
            Fx.groundRing(at, 34.0F * size, 14, 0x90FFFFFF);
            billow(now, at, size);
        }
    }

    /** Dust rolling out over the ground from a place, and up. */
    private static void billow(Now now, Vec3 at, float size) {
        RandomSource random = now.random;
        for (int i = count(now, 30.0 * size); i > 0; i--) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            Vec3 way = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
            double fast = (0.35 + 0.85 * random.nextDouble()) * size;
            Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at.add(way.scale(5.0 * size * random.nextDouble())).add(0.0, 1.8 * size, 0.0))
                    .velocity(way.x * fast, 0.05 + 0.16 * random.nextDouble() * size, way.z * fast).life(50 + random.nextInt(45)).friction(0.9F)
                    .size(2.2F * size, (float) (5.0 + 3.0 * random.nextDouble()) * size).spin((random.nextFloat() - 0.5F) * 0.05F)
                    .colors(0.0F, 0xB0A08A68, 0.25F, 0x98B29C7A, 0.65F, 0x50B8A88C, 1.0F, 0x00B8A88C).spawn();
        }
    }

    /** Something that size come down: rings of dust, and what it lands on thrown up. */
    private static void landed(Now now, Vec3 at, float size, int bits) {
        if (now.much <= 0.0) {
            return;
        }
        gust(now, at, size);
        BlockState block = now.level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!block.isAir()) {
            for (int i = count(now, bits * 3.0); i > 0; i--) {
                Vec3 off = TakaoEffects.spread(now.random, 7.0 * size, 0.0, 7.0 * size);
                now.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), true, at.x + off.x, at.y + 0.3, at.z + off.z,
                        off.x * 0.06, 0.5 + 0.9 * now.random.nextDouble(), off.z * 0.06);
            }
        }
    }

    private static void step(Now now, boolean king, String foot, float size) {
        Vec3 at = ground(now, king ? now.king(foot) : now.zero(foot));
        sound(king ? ModSounds.KING_GHIDORAH_FOOTSTEP_1.get() : ModSounds.GODZILLA_STEP.get(), at, 12.0F, 0.9F + 0.15F * now.random.nextFloat());
        shake(now, at, 110.0, 0.45F, 0.5F);
        gust(now, at, 0.55F * size);
    }

    /** A roar going out from a mouth for {@code ticks}. */
    private static void rings(Now now, boolean king, String mouth, int ticks) {
        Seen seen = now.seen;
        ClientFx.addEmitter(ticks, tick -> {
            Now then = seen.now;
            if (tick % 6 == 0 && then != null && then.much > 0.0) {
                Fx.of(ModParticles.SHOCKWAVE).at(king ? then.king(mouth) : then.zero(mouth)).life(12).size(1.0F, king ? 20.0F : 30.0F).additive()
                        .colors(0.0F, 0x70FFFFFF, 0.15F, 0x70FFFFFF, 1.0F, 0x00FFFFFF).spawn();
            }
        });
    }

    private static void shake(Now now, Vec3 at, double radius, float hard, float seconds) {
        double near = 1.0 - eye().distanceTo(at) / radius;
        if ((now.first() ? Config.FIRST_CONTACT_SHAKE : Config.ROUND_ONE_SHAKE).get() && near > 0.0) {
            ClientFx.shake((float) (hard * Math.min(1.0, near * 1.4)), seconds);
        }
    }

    private static void sound(SoundEvent event, Vec3 at, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event, SoundSource.HOSTILE, volume, pitch, SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
    }

    private static void zero(Now now, String point, SoundEvent event, float volume, float pitch) {
        sound(event, now.zero(point), volume, pitch);
    }

    private static void king(Now now, String point, SoundEvent event, float volume, float pitch) {
        sound(event, now.king(point), volume, pitch);
    }

    /** One that stays with a place on one of them, as loud as {@code loud} has it at each tick (under 0: over), and stops with the scene. */
    private static void play(Now now, SoundEvent event, float pitch, double range, boolean king, String point, DoubleUnaryOperator loud) {
        Seen seen = now.seen;
        Minecraft.getInstance().getSoundManager().play(new Following(event, pitch, range,
                () -> seen.now == null ? null : king ? seen.now.king(point) : seen.now.zero(point), () -> seen.now == null ? -1.0 : loud.applyAsDouble(seen.now.n)));
    }

    private static final class Following extends AbstractTickableSoundInstance {
        private final double range;
        private final Supplier<Vec3> where;
        private final DoubleSupplier loud;

        Following(SoundEvent event, float pitch, double range, Supplier<Vec3> where, DoubleSupplier loud) {
            super(event, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
            this.range = range;
            this.where = where;
            this.loud = loud;
            this.pitch = pitch;
            this.looping = false;
            this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.NONE;
            follow();
        }

        /** False: it's over. */
        private boolean follow() {
            Vec3 at = this.where.get();
            double loud = this.loud.getAsDouble();
            if (at == null || loud < 0.0) {
                return false;
            }
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
            this.volume = (float) (loud * Math.pow(Mth.clamp(1.0 - eye().distanceTo(at) / this.range, 0.0, 1.0), 1.3));
            return true;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (!follow()) {
                stop();
            }
        }
    }

    private RivalSceneEffects() {
    }
}
