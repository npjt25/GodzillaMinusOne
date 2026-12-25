package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.entity.TakaoEncounterController;
import com.npjt25.godzillaminusone.entity.TakaoEncounterPlan;
import com.npjt25.godzillaminusone.entity.TakaoEncounterScript;
import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoPose;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.registry.ModParticles;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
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
import java.util.function.Supplier;

/**
 * Godzilla Minus One's battle with the Takao as each client sees and hears it, all by itself off the battle's own clock
 * ({@link TakaoBattle}): the server sends no particle of it and no sound but her guns'. What happens at one moment
 * ({@link #CUES}: a shell going off, a roar, the ship going up) happens once, as the clock goes by it; whoever comes to it
 * late, or is put on or back in it by a command, isn't given what's gone by. What goes on for a while (the sea coming off
 * him, smoke, fires, the glow under her) goes by where the battle's got to, so it's right for them too.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TakaoEncounterEffects {
    private static final double SEEN_WITHIN = 560.0;
    /** The clock goes on at most this much in a tick by itself: any more, or back, and it's been put there. */
    private static final double STEP = 8.0;
    private static final Map<Integer, Seen> BATTLES = new HashMap<>();
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final List<Following> ROARS = new ArrayList<>();
    private static int cued;
    private static int thrown;

    /** What's been seen of one battle. */
    private static final class Seen {
        double last = Double.NaN;
        int unseen;
        @Nullable
        Now now;
        final Map<String, Vec3> before = new HashMap<>();
    }

    /** One battle, this tick. {@code him}: null once he's gone from it; {@code ship}: null if she's not here (or gone). */
    private record Now(ClientLevel level, TakaoBattle battle, double n, @Nullable TakaoEncounterPlan.Him him, @Nullable TakaoEntity ship,
                       TakaoPose pose, double sea, double much, RandomSource random, Seen seen) {
        TakaoEncounterPlan plan() {
            return this.battle.plan();
        }

        Vec3 sea(Vec3 at) {
            return new Vec3(at.x, this.sea + 0.08, at.z);
        }
    }

    private record Cue(double at, Consumer<Now> what) {
    }

    private static final List<Cue> CUES = new ArrayList<>();

    /** How many cues have gone by, and how many particles went up last tick (the in-game checks). */
    public static int cued() {
        return cued;
    }

    /** How many pieces of her are in the air. */
    public static int piecesFlying() {
        return PIECES.size();
    }

    public static int thrown() {
        return thrown;
    }

    /** How many there are in all; and whether a roar of his from the battle's still to be heard. */
    public static int cues() {
        return CUES.size();
    }

    public static boolean roaring() {
        return ROARS.stream().anyMatch(s -> s.goingOn() || Minecraft.getInstance().getSoundManager().isActive(s));
    }

    // ------------------------------------------------------------------ keeping time

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            ScriptClock.stop();
            BATTLES.clear();
            PIECES.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            ScriptClock.wind(level.getGameTime());      // (before anything in the world has its tick)
            return;
        }
        thrown = 0;
        Map<Integer, TakaoBattle> on = new HashMap<>();
        Map<Integer, TakaoEntity> ships = new HashMap<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof GodzillaEntity him) {
                TakaoBattle battle = him.battle();
                if (battle != null) {
                    on.put(battle.him(), battle);
                } else if (him.charred(0.0F) > 0.35) {
                    smoulder(level, him);
                }
            } else if (entity instanceof TakaoEntity ship && ship.battle() != null) {
                on.putIfAbsent(ship.battle().him(), ship.battle());
                ships.put(ship.battle().him(), ship);
            }
        }
        BATTLES.values().removeIf(s -> {
            boolean gone = ++s.unseen > 3;
            if (gone) {
                s.now = null;
            }
            return gone;
        });
        on.forEach((id, battle) -> tick(level, battle, ships.get(id), BATTLES.computeIfAbsent(id, k -> new Seen())));
        PIECES.removeIf(Piece::tick);
    }

    private static void tick(ClientLevel level, TakaoBattle battle, @Nullable TakaoEntity ship, Seen seen) {
        double n = battle.n(level);
        TakaoEncounterPlan plan = battle.plan();
        TakaoEncounterPlan.Him him = n <= TakaoEncounterScript.get().end() ? plan.him(n) : null;
        TakaoPose pose = ship != null ? ship.pose() : plan.ship(n);
        Vec3 middle = him != null ? him.at("chest") : pose.pos();
        double away = eye().distanceTo(middle);
        double much = away > SEEN_WITHIN ? 0.0 : TakaoEffects.setting() * Config.ENCOUNTER_PARTICLES.get() * Mth.clamp(1.3 - away / 330.0, 0.2, 1.0);
        Now now = new Now(level, battle, n, him, ship, pose, plan.sea, much, level.random, seen);
        seen.unseen = 0;
        seen.now = now;
        double last = seen.last;
        seen.last = n;
        if (n > last && n - last <= STEP) {
            for (Cue cue : CUES) {
                if (cue.at > last && cue.at <= n) {
                    cued++;
                    cue.what.accept(now);
                }
            }
        }
        if (him != null) {
            shaking(now);
        }
        if (much > 0.0) {
            if (him != null) {
                displaced(now);
                under(now);
                smoking(now);
            }
            if (n < 1350.0) {
                overHer(now);
            }
            glow(now);
            rising(now);
            aftermath(now);
        }
        if (him != null) {
            for (String point : BODY) {
                seen.before.put(point, him.at(point));
            }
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

    // ------------------------------------------------------------------ what happens at one moment

    private static void at(double n, Consumer<Now> what) {
        CUES.add(new Cue(n, what));
    }

    static {
        // up out of the sea behind the boat
        at(2.0, now -> heard(now, "hips", ModSounds.EMILY_CHASE_RUMBLE.get(), 9.0F, 0.7F));
        at(8.0, now -> heard(now, "neck", ModSounds.EMILY_CHASE_SURFACE.get(), 8.0F, 0.8F));
        at(34.0, now -> {
            heard(now, "chest", ModSounds.EMILY_CHASE_BREACH.get(), 10.0F, 0.75F);
            burst(now, now.sea(now.him.at("chest")), 10.0, 1.0);
        });
        at(76.0, now -> heard(now, "chest", ModSounds.EMILY_CHASE_CASCADE.get(), 8.0F, 0.8F));
        // the first roar: cut off as the shell goes off
        at(178.0, now -> {
            roar(now, ModSounds.GODZILLA_ROAR.get(), 1.0F, 320.0, 214.0);
        });
        for (int n = 180; n < 214; n += 6) {
            at(n, now -> ring(now, 0x80, 24.0F));         // (none once it's cut off)
        }
        at(214.0, now -> {
            Vec3 hit = now.him.at("hit_neck");
            sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.HOSTILE, hit, 14.0F, 0.9F);
            shake(hit, 160.0, 1.4F, 1.0F);
            fireAndSmoke(now, hit, 3.4F, 34);
        });
        at(221.0, now -> heard(now, "throat", ModSounds.GODZILLA_HURT.get(), 12.0F, 0.6F));
        for (TakaoEncounterScript.Shot shot : TakaoEncounterScript.get().shots()) {
            at(shot.at(), now -> lands(now, shot));
        }
        at(372.0, now -> heard(now, "throat", ModSounds.GODZILLA_HURT.get(), 11.0F, 0.55F));
        // beaten down under
        at(404.0, now -> heard(now, "chest", ModSounds.EMILY_CHASE_CASCADE.get(), 8.0F, 0.7F));
        at(438.0, now -> {
            heard(now, "chest", ModSounds.EMILY_CHASE_CHEST.get(), 11.0F, 0.75F);
            burst(now, now.sea(now.him.at("chest")), 13.0, 1.3);
            shake(now.him.at("chest"), 120.0, 0.6F, 1.0F);
        });
        at(500.0, now -> heard(now, "hips", ModSounds.EMILY_CHASE_SWIM.get(), 8.0F, 0.55F));
        at(556.0, now -> heard(now, "fin_5", ModSounds.EMILY_CHASE_SURFACE.get(), 9.0F, 0.75F));
        at(660.0, now -> heard(now, "hips", ModSounds.EMILY_CHASE_SWIM.get(), 9.0F, 0.6F));
        at(712.0, now -> heard(now, "hips", ModSounds.EMILY_CHASE_RUMBLE.get(), 10.0F, 0.6F));
        // up against her side
        at(757.0, now -> {
            heard(now, "chest", ModSounds.EMILY_CHASE_BREACH.get(), 14.0F, 0.7F);
            burst(now, now.sea(now.him.at("chest")), 14.0, 1.8);
            shake(now.him.at("chest"), 180.0, 0.9F, 1.4F);
        });
        at(776.0, now -> heard(now, "chest", ModSounds.EMILY_CHASE_CASCADE.get(), 11.0F, 0.75F));
        at(790.0, now -> {
            Vec3 where = now.pose.at(0.0, 26.0, 13.0);
            sound(ModSounds.TAKAO_METAL_DAMAGE.get(), SoundSource.NEUTRAL, where, 13.0F, 0.6F);
            sound(ModSounds.EMILY_CHASE_CHEST.get(), SoundSource.HOSTILE, where, 12.0F, 0.6F);
            shake(where, 200.0, 1.6F, 1.6F);
            wrecked(now, where, 2.0F);
        });
        at(786.0, now -> gripped(now, "palm_right"));
        at(788.0, now -> gripped(now, "palm_left"));
        for (int n : new int[] {820, 852, 884, 910, 1000, 1060}) {
            at(n, now -> sound(ModSounds.TAKAO_SINKING.get(), SoundSource.NEUTRAL, now.pose.at(0.0, 8.0, 13.0), 9.0F, 0.8F));      // (her hull groaning)
        }
        // his hands hardly on her, hauling himself up, and he roars over her: a different one
        at(791.0, now -> {
            roar(now, ModSounds.GODZILLA_ROAR2.get(), pitch(4.67, Config.ENCOUNTER_BOARDING_ROAR.get()), 380.0, 910.0);
        });
        for (int n = 796; n < 880; n += 9) {
            at(n, now -> ring(now, 0x70, 26.0F));
        }
        // his fist down through her bridge and her deck
        at(931.0, now -> {
            Vec3 where = now.pose.at(now.plan().anchor("bridge").multiply(1.0, 0.8, 1.0));
            sound(ModSounds.TAKAO_METAL_DAMAGE.get(), SoundSource.NEUTRAL, where, 14.0F, 0.5F);
            sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, where, 13.0F, 0.75F);
            sound(ModSounds.GODZILLA_STOMP.get(), SoundSource.HOSTILE, where, 12.0F, 0.7F);
            shake(where, 220.0, 2.2F, 1.8F);
            wrecked(now, where, 3.2F);
            fireAndSmoke(now, now.pose.at(now.plan().anchor("bridge").multiply(1.0, 0.65, 1.0)), 2.6F, 30);
            // (she's driven down: the sea's thrown out from under her sides)
            for (int side = -1; side <= 1; side += 2) {
                burst(now, now.sea(now.pose.at(side * 13.0, 0.0, 13.0)), 12.0, 1.0);
            }
        });
        double[][] more = {{941.0, 3.0, 14.0, 6.0, 1.3}, {952.0, -4.0, 15.0, 19.0, 1.7}, {967.0, 2.0, 13.0, -2.0, 1.5}, {984.0, -2.0, 13.0, 12.0, 1.2},
                {1026.0, 4.0, 12.0, -8.0, 1.4}, {1118.0, -3.0, 13.0, 16.0, 1.6}, {1230.0, 2.0, 12.0, 4.0, 1.5}, {1304.0, -3.0, 12.0, -14.0, 1.3}};
        for (double[] m : more) {
            at(m[0], now -> {
                Vec3 where = now.pose.at(m[1], m[2], m[3]);
                TakaoEffects.explode(now.level, where, (float) m[4], now.sea, Math.min(1.0, now.much));
                sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, where, 9.0F, 1.0F);
                shake(where, 90.0, 0.5F, 0.6F);
            });
        }
        // what's left of her guns, into his face
        at(1080.0, now -> {
            Vec3 face = now.him.at("snout").add(now.him.at("throat")).scale(0.5);
            for (int i = 0; i < 3; i++) {
                Fx.of(ModParticles.LIGHT).at(face).life(7 + 4 * i).size(12.0F + 5.0F * i, 24.0F + 8.0F * i).additive()
                        .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xF0FFE2A0, 1.0F, 0x00FF7A18).spawn();
            }
            Fx.of(ModParticles.SHOCKWAVE).at(face).life(12).size(4.0F, 46.0F).fullBright().colors(0.0F, 0xA0FFFFFF, 1.0F, 0x00FFFFFF).spawn();
            fireAndSmoke(now, face, 5.0F, 70);
            Fx.groundRing(now.sea(face), 60.0F, 24, 0x80FFFFFF);
            sound(ModSounds.TAKAO_ATOMIC_DESTRUCTION.get(), SoundSource.HOSTILE, face, 14.0F, 1.0F);
            shake(face, 240.0, 2.4F, 1.8F);
        });
        at(1094.0, now -> heard(now, "throat", ModSounds.GODZILLA_HURT.get(), 13.0F, 0.5F));
        // and over backwards into the sea
        at(1152.0, now -> {
            Vec3 where = now.sea(now.him.at("hips"));
            sound(ModSounds.EMILY_CHASE_CHEST.get(), SoundSource.HOSTILE, where, 15.0F, 0.6F);
            sound(ModSounds.EMILY_CHASE_BREACH.get(), SoundSource.HOSTILE, where, 13.0F, 0.6F);
            burst(now, where, 22.0, 2.6);
            shake(where, 200.0, 1.3F, 1.8F);
        });
        at(1176.0, now -> heard(now, "chest", ModSounds.EMILY_CHASE_CASCADE.get(), 12.0F, 0.6F));
        // under her: charging; and straight up through her
        at(1264.0, now -> charging(now));
        at(1340.0, now -> {
            Vec3 mouth = now.him.at("throat");
            sound(ModSounds.GODZILLA_CHARGE.get(), SoundSource.HOSTILE, new Vec3(mouth.x, now.sea, mouth.z), 18.0F, 0.75F);
            shake(mouth, 260.0, 1.8F, 1.0F);
            boiling(now, now.sea(mouth), 2.0);
        });
        at(1342.0, now -> TakaoEffects.struck(new Vec3(now.him.at("throat").x, now.pose.at(0.0, 13.0, 13.0).y, now.him.at("throat").z), now.random));
        at(1350.0, TakaoEncounterEffects::blownUp);
        for (double[] m : new double[][] {{1368.0, -44.0, 2.6}, {1377.0, 58.0, 2.8}, {1390.0, -20.0, 2.0}, {1412.0, 84.0, 2.2}, {1434.0, -78.0, 2.0}}) {
            at(m[0], now -> {
                Vec3 where = now.sea(now.pose.at(0.0, 0.0, m[1])).add(0.0, 3.0, 0.0);
                TakaoEffects.explode(now.level, where, (float) m[2], now.sea, Math.min(1.0, now.much));
                fireAndSmoke(now, where, (float) (2.2 * m[2]), 26);
                pieces(now, where, 26, 1.0, 4.0, 3);
                sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, where, 13.0F, 0.8F);
                shake(where, 140.0, 0.8F, 0.8F);
            });
        }
        // out of the smoke
        at(1540.0, now -> heard(now, "neck", ModSounds.EMILY_CHASE_SURFACE.get(), 9.0F, 0.6F));
        at(1584.0, now -> heard(now, "chest", ModSounds.EMILY_CHASE_CASCADE.get(), 9.0F, 0.6F));
        // the last roar, the longest
        at(1621.0, now -> {
            double seconds = Config.ENCOUNTER_FINAL_ROAR.get();
            double range = Config.ENCOUNTER_ROAR_RANGE.get();
            roar(now, ModSounds.GODZILLA_ROAR.get(), pitch(5.67, seconds), range, 1785.0);
            roar(now, ModSounds.GODZILLA_ROAR_FAR2.get(), pitch(8.4, seconds), range, 1790.0);        // (rolling back off the sea)
        });
        for (int n = 1634; n < 1760; n += 18) {
            at(n, now -> {
                ring(now, 0x34, 44.0F);           // (faint: it's his face that's to be seen)
                Fx.groundRing(now.sea(now.him.at("chest")), 34.0F, 34, 0x60FFFFFF);
            });
        }
        // spent; and away
        at(1786.0, now -> heard(now, "snout", ModSounds.EMILY_CHASE_RECOVERY.get(), 9.0F, 0.6F));
        at(1818.0, now -> {
            heard(now, "chest", ModSounds.EMILY_CHASE_CHEST.get(), 11.0F, 0.65F);
            burst(now, now.sea(now.him.at("chest")), 14.0, 1.2);
        });
        at(1846.0, now -> {
            heard(now, "hips", ModSounds.EMILY_CHASE_SWIM.get(), 9.0F, 0.5F);
            burst(now, now.sea(now.him.at("tail_tip")), 12.0, 1.0);       // (his tail, last)
        });
    }

    /** His roar going out from his mouth, {@code strong} (0 to 255) at the most, out to {@code size} blocks. */
    private static void ring(Now now, int strong, float size) {
        if (now.him != null && now.much > 0.0) {
            Fx.of(ModParticles.SHOCKWAVE).at(now.him.at("snout")).life(12).size(1.0F, size).additive()
                    .colors(0.0F, strong << 24 | 0xFFFFFF, 0.15F, strong << 24 | 0xFFFFFF, 1.0F, 0x00FFFFFF).spawn();
        }
    }

    private static float pitch(double length, double wanted) {
        return (float) Mth.clamp(length / Math.max(0.5, wanted), 0.5, 1.6);
    }

    /** One of her shells going off: on him, or in the sea by him. */
    private static void lands(Now now, TakaoEncounterScript.Shot shot) {
        Vec3 at = now.plan().lands(shot);
        if (shot.water()) {
            TakaoEffects.splash(at, 1.7F);
            tall(now, at);
            sound(ModSounds.TAKAO_WATER_IMPACT.get(), SoundSource.NEUTRAL, at, 12.0F, 0.75F + 0.2F * now.random.nextFloat());
            shake(at, 90.0, 0.35F, 0.6F);
            return;
        }
        boolean close = shot.at() >= 980;
        TakaoEffects.shellHit(at, close ? 2.6F : 1.9F, true);
        sound(ModSounds.TAKAO_SHELL_IMPACT.get(), SoundSource.NEUTRAL, at, 13.0F, 0.85F + 0.15F * now.random.nextFloat());
        shake(at, 130.0, close ? 1.2F : 0.8F, 0.6F);
        now.seen.before.put("burning", at);
    }

    /** A shell's column of water: tall as he is. */
    private static void tall(Now now, Vec3 at) {
        if (!ClientConfig.TAKAO_WATER_PARTICLES.get()) {
            return;
        }
        RandomSource random = now.random;
        for (int i = count(random, 42.0 * now.much); i > 0; i--) {
            double up = 1.2 + 1.7 * random.nextDouble();
            spray(at.add(TakaoEffects.spread(random, 1.6, 0.0, 1.6)), TakaoEffects.spread(random, 0.13, 0.0, 0.13).add(0.0, up, 0.0), 2.4F + random.nextFloat(), 40, random);
        }
        for (int i = count(random, 12.0 * now.much); i > 0; i--) {
            mist(at.add(0.0, 3.0 + 20.0 * random.nextDouble(), 0.0), new Vec3(0.03, 0.05, 0.02), 3.0, 8.0, 50, 0x70, now.sea, random);
        }
    }

    /** One of his hands closing on her. */
    private static void gripped(Now now, String hand) {
        Vec3 at = now.him.at(hand);
        TakaoEffects.hullHit(at, 2.2F);
        sound(ModSounds.TAKAO_METAL_DAMAGE.get(), SoundSource.NEUTRAL, at, 10.0F, 0.8F);
        shake(at, 110.0, 0.6F, 0.6F);
    }

    /** Her steel torn: sparks, plates and pieces of her thrown about, dust and smoke. */
    private static void wrecked(Now now, Vec3 at, float size) {
        RandomSource random = now.random;
        for (int i = count(random, 34.0 * size * now.much); i > 0; i--) {
            Vec3 v = TakaoEffects.around(random).add(0.0, 0.3, 0.0).scale(0.4 + 0.7 * random.nextDouble());
            Fx.of(ModParticles.GLOW).at(at.add(v.scale(2.0))).velocity(v.x, v.y, v.z).life(14 + random.nextInt(20)).size(0.22F, 0.05F).additive().gravity(0.9F).friction(0.97F)
                    .colors(0.0F, 0xFFFFF4C0, 0.5F, 0xFFFFA030, 1.0F, 0x00C03000).spawn();
        }
        BlockParticleOption steel = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState());
        for (int i = count(random, 60.0 * size * now.much); i > 0; i--) {
            Vec3 v = TakaoEffects.around(random).add(0.0, 0.6, 0.0).scale(0.6 * random.nextDouble());
            TakaoEffects.put(now.level, steel, at.add(TakaoEffects.around(random).scale(4.0 * random.nextDouble())), v);
        }
        for (int i = count(random, 10.0 * size * now.much); i > 0; i--) {
            smoke(at.add(TakaoEffects.around(random).scale(3.0 * size * random.nextDouble())), 1.2 * size, random);
        }
        for (int i = count(random, 9.0 * size * now.much); i > 0; i--) {
            PIECES.add(new Piece(at, TakaoEffects.around(random).multiply(1.0, 0.5, 1.0).add(0.0, 0.8, 0.0).scale(0.4 + 0.5 * random.nextDouble()), now.sea,
                    0.5 + 0.9 * random.nextDouble(), i % 3 == 0, random));
        }
        thrown += 60;
    }

    /** A ball of orange fire going to thick black smoke. */
    private static void fireAndSmoke(Now now, Vec3 at, float size, int n) {
        RandomSource random = now.random;
        for (int i = count(random, n * Math.max(0.35, now.much)); i > 0; i--) {
            Vec3 dir = TakaoEffects.around(random);
            Vec3 v = dir.scale(size * (0.05 + 0.13 * random.nextDouble()));
            Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at.add(dir.scale(size * 0.5 * random.nextDouble()))).velocity(v.x, v.y + 0.03, v.z).life(34 + random.nextInt(40)).friction(0.88F)
                    .size(0.8F * size, (1.4F + 0.7F * random.nextFloat()) * size).spin((random.nextFloat() - 0.5F) * 0.12F).fullBright()
                    .colors(0.0F, 0xFFFFF2B8, 0.12F, 0xFFFFA62C, 0.3F, 0xFFB43A10, 0.48F, 0xF0302320, 0.8F, 0xB0201C1B, 1.0F, 0x00201C1B).spawn();
        }
        for (int i = count(random, 26.0 * size * now.much); i > 0; i--) {
            Vec3 v = TakaoEffects.around(random).add(0.0, 0.35, 0.0).scale(0.3 + 0.7 * random.nextDouble());
            Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(22 + random.nextInt(30)).size(0.34F, 0.08F).additive().gravity(0.7F).friction(0.965F)
                    .colors(0.0F, 0xFFFFE9A0, 0.5F, 0xFFFF7A20, 1.0F, 0x00901800).spawn();
        }
        thrown += n;
    }

    /** The sea thrown up all round {@code at}, and rolling away from it. */
    private static void burst(Now now, Vec3 at, double radius, double hard) {
        RandomSource random = now.random;
        Fx.groundRing(at, (float) (radius * 2.4), 30, 0x90FFFFFF);
        for (int i = count(random, 60.0 * hard * now.much); i > 0; i--) {
            Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 v = out.scale(0.15 + 0.5 * random.nextDouble()).add(0.0, (0.35 + 0.9 * random.nextDouble()) * Math.sqrt(hard), 0.0);
            spray(at.add(out.scale(radius * (0.45 + 0.4 * random.nextDouble()))), v, (float) (1.7 + hard * 0.7 * random.nextDouble()), 32, random);
        }
        for (int i = count(random, 18.0 * hard * now.much); i > 0; i--) {
            Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
            mist(at.add(out.scale(radius * random.nextDouble())).add(0.0, 2.0 + 5.0 * random.nextDouble(), 0.0), out.scale(0.14).add(0.0, 0.08, 0.0), 3.5, 9.0, 50, 0x78, now.sea, random);
        }
        for (int i = count(random, 24.0 * hard * now.much); i > 0; i--) {
            Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
            foam(now, at.add(out.scale(radius * (0.4 + 0.6 * random.nextDouble()))), out.scale(0.1 + 0.1 * random.nextDouble()), 2.0, 6.5, 130, 0.6F);
        }
    }

    // ------------------------------------------------------------------ him in the water

    private static final String[] BODY = {"crown", "neck", "chest", "shoulder_left", "shoulder_right", "hips", "fin_3", "fin_6", "fin_9", "fin_12", "fin_16", "fin_20", "tail_tip"};
    private static final String[] BACK = {"fin_2", "fin_4", "fin_6", "fin_8", "fin_10", "fin_12", "fin_15", "fin_18"};
    private static final String[] TOP = {"crown", "neck", "chest", "shoulder_left", "shoulder_right", "hand_left", "hand_right", "fin_4", "fin_7", "fin_10"};

    /** Foam and water thrown aside wherever he goes through the surface, and the sea running off whatever of him has just come up out of it. */
    private static void displaced(Now now) {
        if (!ClientConfig.TAKAO_WATER_PARTICLES.get()) {
            return;
        }
        RandomSource random = now.random;
        for (String point : BODY) {
            Vec3 at = now.him.at(point);
            Vec3 was = now.seen.before.getOrDefault(point, at);
            Vec3 moved = at.subtract(was);
            double speed = Math.min(2.0, moved.length());
            double over = at.y - now.sea;
            if (over < -4.0 || over > 7.0) {
                continue;
            }
            for (int i = count(random, now.much * (0.35 + 2.2 * speed)); i > 0; i--) {
                Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
                foam(now, now.sea(at).add(out.scale(1.0 + 4.0 * random.nextDouble())), out.scale(0.05 + 0.06 * speed), 1.4, 4.5, 110, 0.55F);
            }
            for (int i = count(random, now.much * 3.4 * Math.max(0.0, speed - 0.12)); i > 0; i--) {
                Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
                spray(now.sea(at).add(out.scale(1.0 + 3.0 * random.nextDouble())), out.scale(0.12 + 0.2 * random.nextDouble())
                        .add(moved.x * 0.4, 0.15 + 0.45 * random.nextDouble() * Math.min(1.4, speed + 0.3), moved.z * 0.4), 1.6F, 20, random);
            }
        }
        double wet = Math.max(during(now.n, 18.0, 40.0, 90.0, 240.0), Math.max(during(now.n, 756.0, 768.0, 784.0, 814.0), 0.7 * during(now.n, 1560.0, 1580.0, 1600.0, 1648.0)));
        if (wet > 0.0) {
            for (String point : TOP) {
                Vec3 at = now.him.at(point);
                if (at.y < now.sea + 2.0) {
                    continue;
                }
                for (int i = count(random, now.much * wet * 3.0); i > 0; i--) {
                    // (in sheets, down his sides)
                    spray(at.add(TakaoEffects.spread(random, 3.2, 1.6, 3.2)), TakaoEffects.spread(random, 0.05, 0.0, 0.05).add(0.0, -0.12, 0.0), 1.3F, 26, random);
                }
                if (random.nextDouble() < now.much * wet * 0.35) {
                    mist(at.add(TakaoEffects.spread(random, 4.0, 2.0, 4.0)), new Vec3(0.0, -0.08, 0.0), 2.0, 5.0, 34, 0x40, now.sea, random);
                }
            }
        }
        // rings going out from him as he stands in it
        boolean standing = now.him.at("chest").y > now.sea && now.n < 700.0 || now.n > 1580.0 && now.n < 1800.0;
        if (standing && beat(now, 14)) {
            Fx.groundRing(now.sea(now.him.at("hips")), 30.0F, 44, 0x40FFFFFF);
        }
    }

    /** Once every {@code ticks}, about. */
    private static boolean beat(Now now, int ticks) {
        return now.level.getGameTime() % ticks == 0L;
    }

    /** Out of sight below: the sea churned white over him, air coming up; and round him, for whoever's down there. */
    private static void under(Now now) {
        double deep = now.sea - now.him.at("crown").y;
        double down = Math.max(during(now.n, 436.0, 462.0, 740.0, 760.0), during(now.n, 1196.0, 1220.0, 1320.0, 1350.0));
        if (down <= 0.0 || deep <= 0.0) {
            return;
        }
        RandomSource random = now.random;
        // (as he waits down there there's next to nothing to be seen of him, till he begins to charge)
        double shows = down * Mth.clamp(1.25 - deep / 26.0, 0.25, 1.0) * (1.0 - 0.88 * during(now.n, 1222.0, 1229.0, 1260.0, 1284.0));
        String[] along = {"neck", "hips", "fin_6", "fin_12", "fin_18"};
        for (int i = count(random, now.much * 4.0 * shows); i > 0; i--) {
            Vec3 at = now.sea(now.him.at(along[random.nextInt(along.length)])).add(TakaoEffects.spread(random, 6.0, 0.0, 6.0));
            foam(now, at, TakaoEffects.spread(random, 0.04, 0.0, 0.04), 1.5, 5.0, 90, 0.5F);
            if (random.nextInt(2) == 0) {
                spray(at, new Vec3(0.0, 0.08 + 0.16 * random.nextDouble(), 0.0), 1.0F, 12, random);
            }
            TakaoEffects.put(now.level, ParticleTypes.BUBBLE_COLUMN_UP, at.add(0.0, -2.0, 0.0), new Vec3(0.0, 0.2, 0.0));
        }
        for (int i = count(random, now.much * 7.0 * down); i > 0; i--) {
            Vec3 at = now.him.at(along[random.nextInt(along.length)]).add(TakaoEffects.spread(random, 5.0, 5.0, 5.0));
            if (at.y < now.sea - 0.5) {
                TakaoEffects.put(now.level, ParticleTypes.BUBBLE_COLUMN_UP, at, new Vec3(0.0, 0.3, 0.0));
            }
        }
    }

    // ------------------------------------------------------------------ him hit, and burnt

    private static void smoking(Now now) {
        RandomSource random = now.random;
        // round his neck, thick and black; and off his chest and shoulder as they're hit
        double neck = during(now.n, 214.0, 216.0, 330.0, 440.0);
        if (neck > 0.0) {
            puff(now, now.him.at("hit_neck"), 1.7 * neck, 2.0, 2.4);
            if (now.n < 262.0) {
                TakaoEffects.flames(now.him.at("hit_neck"), now.much * 2.4, 1.9, random);
            }
        }
        double chest = during(now.n, 327.0, 329.0, 400.0, 446.0);
        if (chest > 0.0) {
            puff(now, now.him.at("hit_chest"), 1.1 * chest, 1.8, 3.0);
            puff(now, now.him.at("hit_shoulder"), 0.9 * chest, 1.6, 2.6);
        }
        // his face, out of what they fired into it, all the way down
        double face = during(now.n, 1080.0, 1081.0, 1160.0, 1216.0);
        if (face > 0.0) {
            puff(now, now.him.at("throat"), 3.2 * face, 2.6, 3.4);
            if (now.n < 1146.0) {
                TakaoEffects.flames(now.him.at("snout"), now.much * 4.0, 2.4, random);
                TakaoEffects.flames(now.him.at("throat"), now.much * 3.0, 2.2, random);
            }
        }
        // burnt black: smoke pouring off all of him, off his back and his tail in a great cloud, embers in it, steam, and out of his
        // mouth. (He's to be seen in it, black and roaring, from wherever it is: it rises on the far side of him, and there's no more
        // than wisps of it before him.)
        double burnt = during(now.n, 1556.0, 1586.0, 1836.0, 1857.0);
        if (burnt > 0.0) {
            for (String point : TOP) {
                Vec3 at = now.him.at(point);
                if (at.y > now.sea + 1.0) {
                    boolean head = "crown".equals(point) || "neck".equals(point);
                    puff(now, beyond(at, head ? 6.0 : 5.0), 0.45 * burnt, 1.6, 1.8);
                    if (!head) {
                        puff(now, at, 0.09 * burnt, 0.6, 1.6);
                    }
                    if (random.nextDouble() < now.much * 0.14 * burnt) {
                        steam(now, beyond(at, 1.5).add(TakaoEffects.spread(random, 2.0, 1.5, 2.0)), 0.8, 2.6);
                    }
                }
            }
            for (String point : BACK) {
                Vec3 at = now.him.at(point);
                if (at.y > now.sea + 0.5) {
                    puff(now, beyond(at, 11.0), 1.0 * burnt, 2.9, 2.6);
                    if (random.nextDouble() < now.much * 0.5 * burnt) {
                        ember(at.add(TakaoEffects.spread(random, 2.2, 1.6, 2.2)), random);
                    }
                }
            }
            for (int i = count(random, now.much * 1.2 * burnt); i > 0; i--) {
                steam(now, beyond(now.sea(now.him.at("hips")), 7.0).add(TakaoEffects.spread(random, 11.0, 0.0, 11.0)).add(0.0, 0.8, 0.0), 2.0, 5.5);
            }
            double breath = Math.max(during(now.n, 1618.0, 1630.0, 1770.0, 1784.0), 0.45 * during(now.n, 1784.0, 1788.0, 1802.0, 1812.0));
            if (breath > 0.0) {
                Vec3 mouth = now.him.at("snout");
                Vec3 way = mouth.subtract(now.him.at("hinge")).normalize();
                for (int i = count(random, now.much * 2.4 * breath); i > 0; i--) {
                    Vec3 v = way.scale(0.28 + 0.2 * random.nextDouble()).add(TakaoEffects.spread(random, 0.05, 0.05, 0.05));
                    Fx.of(ModParticles.HEAVY_SMOKE).soft().at(mouth.add(TakaoEffects.spread(random, 0.7, 0.5, 0.7))).velocity(v.x, v.y, v.z).life(46 + random.nextInt(34)).friction(0.95F)
                            .size(0.9F, 4.6F).spin((random.nextFloat() - 0.5F) * 0.05F).colors(0.0F, 0x00383230, 0.1F, 0x90383230, 0.5F, 0x5C504A47, 1.0F, 0x00605A57).spawn();
                }
            }
        }
    }

    /** (Client) still burnt after it all: smoking a little, wherever he is, till he's mostly healed. */
    private static void smoulder(ClientLevel level, GodzillaEntity him) {
        AABB box = him.getBoundingBox();
        double much = TakaoEffects.setting() * Config.ENCOUNTER_PARTICLES.get();
        if (eye().distanceToSqr(him.position()) > 200.0 * 200.0) {
            return;
        }
        RandomSource random = level.random;
        for (int i = count(random, 1.3 * much * him.charred(0.0F)); i > 0; i--) {
            Vec3 at = beyond(new Vec3(Mth.lerp(random.nextDouble(), box.minX, box.maxX), Mth.lerp(0.45 + 0.55 * random.nextDouble(), box.minY, box.maxY),
                    Mth.lerp(random.nextDouble(), box.minZ, box.maxZ)), 5.0);
            if (level.getFluidState(net.minecraft.core.BlockPos.containing(at)).isEmpty()) {
                smoke(at, 1.7, random);
            }
        }
    }

    /** {@code at}, but {@code by} blocks further from the camera. */
    private static Vec3 beyond(Vec3 at, double by) {
        Vec3 way = at.subtract(eye()).multiply(1.0, 0.0, 1.0);
        return way.lengthSqr() < 1.0 ? at : at.add(way.normalize().scale(by));
    }

    /** A spark off his hide, carried up on the smoke. */
    private static void ember(Vec3 at, RandomSource random) {
        Fx.of(ModParticles.GLOW).at(at).velocity(0.03 + random.nextGaussian() * 0.03, 0.12 + 0.12 * random.nextDouble(), random.nextGaussian() * 0.03).life(26 + random.nextInt(30))
                .size(0.24F, 0.08F).additive().friction(0.985F).colors(0.0F, 0xFFFFC860, 0.5F, 0xFFFF6A1C, 1.0F, 0x00A02000).spawn();
        thrown++;
    }

    private static void puff(Now now, Vec3 at, double n, double size, double wide) {
        for (int i = count(now.random, now.much * n); i > 0; i--) {
            smoke(at.add(TakaoEffects.spread(now.random, wide, wide * 0.7, wide)), size, now.random);
        }
    }

    private static void smoke(Vec3 at, double size, RandomSource random) {
        Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at).velocity(0.02 + random.nextGaussian() * 0.015, 0.1 + 0.06 * random.nextDouble(), random.nextGaussian() * 0.015)
                .life(90 + random.nextInt(60)).friction(0.985F).size((float) (0.9 * size), (float) (3.4 * size)).spin((random.nextFloat() - 0.5F) * 0.03F)
                .colors(0.0F, 0xE0262221, 0.4F, 0xB0373331, 1.0F, 0x00585452).spawn();
        thrown++;
    }

    private static void steam(Now now, Vec3 at, double from, double to) {
        mist(at, new Vec3(0.02, 0.1 + 0.05 * now.random.nextDouble(), 0.01), from, to, 46, 0x5A, now.sea, now.random);
    }

    // ------------------------------------------------------------------ her

    /** The sea coming in over her as he comes up against her and as he goes; and her fires. */
    private static void overHer(Now now) {
        RandomSource random = now.random;
        TakaoPose pose = now.pose;
        int side = now.plan().side;
        boolean water = ClientConfig.TAKAO_WATER_PARTICLES.get();
        double wall = during(now.n, 752.0, 762.0, 776.0, 796.0);
        if (wall > 0.0 && water) {
            // a wall of it, up her side and in over her deck
            for (int i = count(random, now.much * 72.0 * wall); i > 0; i--) {
                double forward = 13.0 + 24.0 * random.nextGaussian() * 0.6;
                Vec3 at = now.sea(pose.at(side * (TakaoShape.get().halfBeam(forward, false) + 1.0 + 3.0 * random.nextDouble()), 0.0, forward));
                Vec3 in = pose.out(new Vec3(-side * (0.12 + 0.4 * random.nextDouble()), 0.0, 0.0));
                spray(at, new Vec3(in.x, 0.8 + 1.5 * random.nextDouble(), in.z), 3.6F, 40, random);
            }
            for (int i = count(random, now.much * 13.0 * wall); i > 0; i--) {
                Vec3 at = now.sea(pose.at(side * (11.0 + 5.0 * random.nextDouble()), 0.0, 13.0 + 13.0 * random.nextGaussian()));
                Vec3 in = pose.out(new Vec3(-side * 0.16, 0.0, 0.0));
                mist(at.add(0.0, 3.0 + 24.0 * random.nextDouble(), 0.0), new Vec3(in.x, 0.12, in.z), 5.0, 13.0, 52, 0x90, now.sea, random);
            }
        }
        double awash = Math.max(during(now.n, 772.0, 786.0, 820.0, 890.0), during(now.n, 1168.0, 1184.0, 1206.0, 1280.0));
        if (awash > 0.0 && water) {
            // running across her deck and off her other side
            for (int i = count(random, now.much * 20.0 * awash); i > 0; i--) {
                double forward = 13.0 + 34.0 * (random.nextDouble() * 2.0 - 1.0);
                double across = 9.0 * (random.nextDouble() * 2.0 - 1.0);
                double floor = TakaoShape.get().floor(across, forward, 16.0);
                Vec3 over = pose.out(new Vec3(-side * (0.12 + 0.2 * random.nextDouble()), 0.0, 0.0));
                spray(pose.at(across, (Double.isNaN(floor) ? 6.0 : floor) + 0.4, forward), over.add(0.0, 0.04 + 0.1 * random.nextDouble(), 0.0), 1.4F, 20, random);
            }
            for (int i = count(random, now.much * 8.0 * awash); i > 0; i--) {
                double forward = 13.0 + 40.0 * (random.nextDouble() * 2.0 - 1.0);
                Vec3 edge = pose.at(-side * (TakaoShape.get().halfBeam(forward, true) + 0.3), 5.0, forward);
                Vec3 off = pose.out(new Vec3(-side * 0.1, 0.0, 0.0));
                spray(edge, new Vec3(off.x, -0.05, off.z), 1.5F, 24, random);
            }
        }
        double wave = (now.n - 1156.0) / 34.0;
        if (wave > 0.0 && wave < 1.0 && water) {
            // the wave he goes under in, all the way over her
            Vec3 from = now.sea(pose.at(side * 40.0, 0.0, 13.0));
            Vec3 to = now.sea(pose.at(-side * 16.0, 0.0, 13.0));
            Vec3 along = pose.out(new Vec3(0.0, 0.0, 1.0)).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 at = from.lerp(to, wave);
            Vec3 going = to.subtract(from).scale(0.6 / 34.0);
            double high = 5.0 + 9.0 * Math.sin(Math.PI * Math.min(1.0, wave * 1.15));
            Vec3 ahead = to.subtract(from).multiply(1.0, 0.0, 1.0).normalize();
            for (int i = count(random, now.much * 60.0); i > 0; i--) {
                // (highest in the middle, uneven along it, ragged before and behind)
                double k = Mth.clamp(random.nextGaussian() * 0.48, -1.15, 1.15);
                double top = high * (1.0 - 0.62 * k * k) * (0.78 + 0.22 * Math.sin(k * 11.0 + now.n * 0.21));
                double u = random.nextDouble();
                Vec3 p = at.add(along.scale(36.0 * k)).add(ahead.scale(random.nextGaussian() * 2.6 * (1.2 - u) + 2.5 * u)).add(0.0, top * u, 0.0);
                spray(p, going.add(0.0, 0.1 + 0.4 * random.nextDouble() * (1.0 - 0.6 * k * k), 0.0), 2.0F + 1.2F * random.nextFloat(), 24, random);
            }
            for (int i = count(random, now.much * 7.0); i > 0; i--) {
                double k = Mth.clamp(random.nextGaussian() * 0.45, -1.1, 1.1);
                mist(at.add(along.scale(34.0 * k)).add(0.0, high * random.nextDouble() * (1.0 - 0.5 * k * k), 0.0), going.add(0.0, 0.05, 0.0), 4.5, 10.0, 40, 0x90, now.sea, random);
            }
        }
        // where her bridge was
        double burning = during(now.n, 933.0, 950.0, 1349.0, 1350.0);
        if (burning > 0.0) {
            for (int i = 0; i < 5; i++) {
                Vec3 at = pose.at((i * 5 % 7 - 3) * 1.3, 12.6, 5.0 + i * 4.0);
                TakaoEffects.flames(at, now.much * 1.5 * burning, 1.7, random);
                puff(now, at, 0.55 * burning, 2.6, 1.4);
            }
            if (random.nextInt(5) == 0) {
                Vec3 at = pose.at(TakaoEffects.spread(random, 5.0, 1.0, 9.0).add(0.0, 13.0, 13.0));
                for (int i = count(random, 8.0 * now.much); i > 0; i--) {
                    Vec3 v = TakaoEffects.around(random).scale(0.25).add(0.0, 0.15, 0.0);
                    Fx.of(ModParticles.GLOW).at(at).velocity(v.x, v.y, v.z).life(10 + random.nextInt(14)).size(0.15F, 0.04F).additive().gravity(0.9F)
                            .colors(0.0F, 0xFFFFF6D0, 0.5F, 0xFFFFB040, 1.0F, 0x00C04000).spawn();
                }
            }
        }
    }

    // ------------------------------------------------------------------ the glow under her

    /** What colour the sea's lit {@code c} of the way (0 to 1) to his firing: a deep blue, then cyan, then nearly white. */
    private static int lit(double c, double alpha) {
        double[] deep = {0x08, 0x28, 0xE8};
        double[] cyan = {0x18, 0xB8, 0xFF};
        double[] white = {0xD0, 0xF6, 0xFF};
        int argb = (int) (Mth.clamp(alpha, 0.0, 1.0) * 255.0) << 24;
        for (int i = 0; i < 3; i++) {
            double v = c < 0.6 ? Mth.lerp(c / 0.6, deep[i], cyan[i]) : Mth.lerp((c - 0.6) / 0.4, cyan[i], white[i]);
            argb |= (int) v << 16 - 8 * i;
        }
        return argb;
    }

    /**
     * His charging, seen from above: the sea alight all round her from below, wider and paler as it builds, catching on the
     * waves; bubbles, then steam. (Sprites lying on the water: what's under it is hidden by it. No light's put in the world.)
     */
    private static void glow(Now now) {
        double c = TakaoEncounterController.charge(now.n);
        if (c <= 0.0 || now.him == null) {
            return;
        }
        RandomSource random = now.random;
        double much = Math.max(0.35, now.much);         // (it's the warning: never none of it)
        double wide = Config.ENCOUNTER_GLOW.get() * 1.5 * (0.75 + 0.25 * c);         // (it thins to nothing at its edge)
        Vec3 middle = now.sea(now.him.at("fin_8").add(now.him.at("chest")).scale(0.5));
        if (beat(now, 2)) {
            // (laid on the sea as paint is, not added to it: light laid over itself goes white)
            sheet(middle, wide, 0x0A38F0, 0.44 * Math.min(1.0, 0.5 + 2.0 * c), random);
            sheet(middle, wide * 0.7, lit(0.35 + 0.35 * c, 0.0), 0.50 * Mth.clamp((c - 0.12) / 0.88, 0.0, 1.0), random);
            sheet(middle, wide * 0.42, 0xCFF6FF, 0.56 * Mth.clamp((c - 0.5) / 0.5, 0.0, 1.0), random);
        }
        String[] from = {"fin_3", "fin_6", "fin_9", "fin_12", "fin_16", "chest", "hips"};
        // brighter over him: the shape of his back
        int patch = lit(0.5 + 0.35 * c, 0.10 + 0.14 * c);
        for (int i = count(random, much * (0.6 + 1.8 * c)); i > 0; i--) {
            Vec3 at = now.sea(now.him.at(from[random.nextInt(from.length)])).add(random.nextGaussian() * 3.0, 0.03, random.nextGaussian() * 3.0);
            float size = (float) Mth.lerp(random.nextDouble(), 4.0, 6.0 + 7.0 * c);
            Fx.of(ModParticles.SEA_LIGHT).at(at).life(9 + random.nextInt(8)).size(size, size * 1.25F).flat().soft().fullBright()
                    .colors(0.0F, patch & 0xFFFFFF, 0.4F, patch, 1.0F, patch & 0xFFFFFF).spawn();
            thrown++;
        }
        // catching on the waves
        int fleck = lit(0.45 + 0.4 * c, 0.8);
        for (int i = count(random, much * 14.0 * c); i > 0; i--) {
            Vec3 at = middle.add(random.nextGaussian() * wide * 0.34, 0.1, random.nextGaussian() * wide * 0.34);
            Fx.of(ModParticles.LIGHT).at(at).life(4 + random.nextInt(6)).size(0.4F, 1.3F).flat().additive()
                    .colors(0.0F, fleck & 0xFFFFFF, 0.4F, fleck, 1.0F, fleck & 0xFFFFFF).spawn();
        }
        // and up out of it, on whatever's over it
        int haze = lit(0.3 + 0.45 * c, 0.05 + 0.09 * c);
        for (int i = count(random, much * 1.6 * c); i > 0; i--) {
            float size = 7.0F + 6.0F * random.nextFloat();
            Vec3 at = middle.add(random.nextGaussian() * wide * 0.22, 1.0 + 0.5 * size * random.nextDouble(), random.nextGaussian() * wide * 0.22);
            Fx.of(ModParticles.LIGHT).at(at).velocity(0.0, 0.03, 0.0).life(14 + random.nextInt(8)).size(size, size * 1.2F).soft().fullBright().over(now.sea)
                    .colors(0.0F, haze & 0xFFFFFF, 0.4F, haze, 1.0F, haze & 0xFFFFFF).spawn();
        }
        // and for whoever's down there with him
        for (int i = count(random, much * 3.0 * c); i > 0; i--) {
            Vec3 at = now.him.at(from[random.nextInt(from.length)]).add(TakaoEffects.spread(random, 2.0, 2.0, 2.0));
            Fx.of(ModParticles.LIGHT).at(at).velocity(0.0, 0.08, 0.0).life(10).size(2.0F, (float) (3.0 + 4.0 * c)).additive()
                    .colors(0.0F, patch & 0xFFFFFF, 0.3F, patch, 1.0F, patch & 0xFFFFFF).spawn();
        }
        boiling(now, middle, c * c * 0.8);
    }

    /** Round his breath as it goes up through her: its blue, seen by day too. */
    private static void rising(Now now) {
        double k = during(now.n, 1340.0, 1344.0, 1356.0, 1362.0);
        if (k <= 0.0) {
            return;
        }
        Vec3 mouth = now.him.at("throat").add(now.him.at("snout")).scale(0.5);
        int blue = (int) (0xC0 * k) << 24 | 0x1468FF;
        for (int i = 0; i < 5; i++) {
            Fx.of(ModParticles.LIGHT).at(mouth.x, now.sea + 22.0 + 52.0 * i, mouth.z).life(3).size(11.0F, 11.5F).vertical().aspect(4.4F).soft().fullBright()
                    .colors(0.0F, blue, 1.0F, blue & 0xFFFFFF).spawn();
        }
    }

    /** A sheet of light lying on the sea, {@code wide} blocks from its middle to where it's nothing. */
    private static void sheet(Vec3 at, double wide, int colour, double alpha, RandomSource random) {
        int rgb = colour & 0xFFFFFF;
        int full = (int) (Mth.clamp(alpha, 0.0, 1.0) * 255.0) << 24 | rgb;
        if (full >>> 24 > 2) {
            Fx.of(ModParticles.SEA_LIGHT).at(at.add(TakaoEffects.spread(random, 1.0, 0.0, 1.0))).life(12).size((float) wide, (float) (wide * 1.04)).flat().soft().fullBright()
                    .colors(0.0F, rgb, 0.4F, full, 0.6F, full, 1.0F, rgb).spawn();
        }
    }

    /** The sea boiling round {@code at}: air coming up through it, and steam off it. */
    private static void boiling(Now now, Vec3 at, double hard) {
        RandomSource random = now.random;
        for (int i = count(random, now.much * 9.0 * hard); i > 0; i--) {
            Vec3 on = at.add(random.nextGaussian() * 13.0, 0.0, random.nextGaussian() * 13.0);
            spray(on, new Vec3(0.0, 0.1 + 0.3 * random.nextDouble(), 0.0), 1.3F, 12, random);
            if (random.nextInt(3) == 0) {
                foam(now, on, Vec3.ZERO, 1.0, 3.0, 40, 0.4F);        // (not so much as to hide the light)
            }
            TakaoEffects.put(now.level, ParticleTypes.BUBBLE_COLUMN_UP, on.add(0.0, -3.0 * random.nextDouble(), 0.0), new Vec3(0.0, 0.3, 0.0));
        }
        for (int i = count(random, now.much * 4.0 * hard); i > 0; i--) {
            steam(now, on(at, random, 15.0).add(0.0, 1.0, 0.0), 2.5, 8.0);
        }
    }

    private static Vec3 on(Vec3 at, RandomSource random, double wide) {
        return at.add(random.nextGaussian() * wide * 0.6, 0.0, random.nextGaussian() * wide * 0.6);
    }

    // ------------------------------------------------------------------ the end of her

    /** The Takao going up: a blue-white flash, a ball of fire, the shock going out over the sea, a tower of black smoke, and her in pieces out of it. */
    private static void blownUp(Now now) {
        ClientLevel level = now.level;
        RandomSource random = now.random;
        double radius = Config.ENCOUNTER_EXPLOSION.get();
        float r = (float) radius;
        double much = Math.max(0.35, now.much);
        Vec3 at = now.pose.at(0.0, 7.0, 13.0);
        Vec3 sea = now.sea(at);
        sound(ModSounds.GODZILLA_ATOMIC_BLAST.get(), SoundSource.HOSTILE, at, 34.0F, 1.0F);
        sound(ModSounds.TAKAO_ATOMIC_DESTRUCTION.get(), SoundSource.NEUTRAL, at, 30.0F, 0.7F);
        sound(ModSounds.TAKAO_AMMO_EXPLOSION.get(), SoundSource.NEUTRAL, at, 30.0F, 0.6F);
        shake(at, 420.0, 5.0F, 4.5F);
        for (int i = 0; i < 3; i++) {
            Fx.of(ModParticles.LIGHT).at(at.add(0.0, 4.0 * i, 0.0)).life(6 + 5 * i).size(r * 0.7F, r * (1.3F + 0.35F * i)).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, i == 2 ? 0xE0FFE0A0 : 0xF0D8F0FF, 1.0F, i == 2 ? 0x00FF7010 : 0x003C8CFF).spawn();
        }
        // the ball: white and yellow at the heart, orange, then dark red as it goes to smoke
        ClientFx.addEmitter(16, age -> {
            for (int i = count(random, much * (age < 3 ? 26.0 : 10.0)); i > 0; i--) {
                Vec3 dir = TakaoEffects.around(random);
                dir = new Vec3(dir.x, Math.abs(dir.y) * 1.05, dir.z);
                double fast = r * 0.088 * (0.35 + 0.65 * random.nextDouble()) * (1.0 - age * 0.03);
                float size = r * (0.13F + 0.07F * random.nextFloat());
                Fx.of(ModParticles.HEAVY_SMOKE).soft().at(at.add(dir.scale(r * 0.1))).velocity(dir.x * fast, dir.y * fast, dir.z * fast).friction(0.9F).life(54 + random.nextInt(50) + 2 * age)
                        .size(size, size * 2.1F).spin((random.nextFloat() - 0.5F) * 0.06F).fullBright()
                        .colors(0.0F, 0xFFFFFDEB, 0.1F, 0xFFFFE28A, 0.28F, 0xFFFF9A2A, 0.5F, 0xF6D0501A, 0.7F, 0xE07A2414, 0.86F, 0xA0301A17, 1.0F, 0x00241C1A).spawn();
            }
        });
        // the shock of it, out over the water
        Fx.groundRing(sea.add(0.0, 0.4, 0.0), r * 3.5F, 40, 0xC0FFFFFF);
        Fx.groundRing(sea.add(0.0, 0.7, 0.0), r * 2.2F, 34, 0x90D8F0FF);
        Fx.of(ModParticles.SHOCKWAVE).at(at).life(18).size(8.0F, r * 2.6F).fullBright().colors(0.0F, 0xA0FFFFFF, 1.0F, 0x00FFFFFF).spawn();
        ClientFx.addEmitter(40, age -> {
            double out = 12.0 + age * r * 0.085;
            double left = 1.0 - age / 40.0;
            for (int i = count(random, much * (10.0 + 26.0 * left)); i > 0; i--) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                Vec3 dir = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
                Vec3 on = sea.add(dir.scale(out + 3.0 * random.nextDouble()));
                spray(on, dir.scale(0.5 + 0.7 * left).add(0.0, 0.2 + 0.6 * left * random.nextDouble(), 0.0), 2.4F, 18, random);
                if (random.nextInt(3) == 0) {
                    mist(on.add(0.0, 2.0, 0.0), dir.scale(0.6 * left).add(0.0, 0.05, 0.0), 4.0, 11.0, 44, (int) (0x90 * left) + 0x18, now.sea, random);
                }
            }
        });
        // the sea under her thrown up with her
        burst(now, sea, 30.0, 3.4);
        // the ball gone to smoke: black clouds of it bursting out of the fire and up, till there's nothing of her to be seen
        ClientFx.addEmitter(34, age -> {
            for (int i = count(random, much * (age < 4 ? 3.0 : 9.0)); i > 0; i--) {
                Vec3 dir = TakaoEffects.around(random);
                dir = new Vec3(dir.x, Math.abs(dir.y) * 1.2, dir.z);
                double fast = r * 0.036 * (0.4 + 0.6 * random.nextDouble());
                Vec3 on = at.add(dir.scale(r * (0.2 + 0.4 * random.nextDouble())));
                float size = r * (0.17F + 0.09F * random.nextFloat());
                Fx.of(ModParticles.HEAVY_SMOKE).soft().clearOfCamera(30.0F).at(on).velocity(dir.x * fast, 0.25 + dir.y * fast * 1.3, dir.z * fast).friction(0.955F).gravity(-0.55F).life(120 + random.nextInt(90))
                        .size(size, size * 2.3F).spin((random.nextFloat() - 0.5F) * 0.03F)
                        .colors(0.0F, age < 14 ? 0xD0A8481C : 0x00241F1D, 0.07F, age < 14 ? 0xF05A2A18 : 0xF0282220, 0.16F, 0xF4211C1B, 0.5F, 0xD8262221, 0.8F, 0x80403B39, 1.0F, 0x00585350)
                        .spawn();
                thrown++;
            }
        });
        // rolling out over the sea from under it, low and thick
        ClientFx.addEmitter(70, age -> {
            double left = 1.0 - age / 70.0;
            for (int i = count(random, much * (4.0 + 9.0 * left)); i > 0; i--) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                Vec3 dir = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
                Vec3 on = sea.add(dir.scale(r * (0.25 + 0.3 * random.nextDouble()))).add(0.0, 3.0 + 6.0 * random.nextDouble(), 0.0);
                double fast = 0.5 + 0.8 * left * random.nextDouble();
                Fx.of(ModParticles.HEAVY_SMOKE).soft().clearOfCamera(26.0F).over(now.sea).at(on).velocity(dir.x * fast, 0.02 + 0.05 * random.nextDouble(), dir.z * fast).friction(0.965F)
                        .life(105 + random.nextInt(60)).size(6.0F + 3.0F * random.nextFloat(), 17.0F + 8.0F * random.nextFloat()).spin((random.nextFloat() - 0.5F) * 0.02F)
                        .colors(0.0F, 0x00302A28, 0.06F, 0xE0302A28, 0.45F, 0xC83A3533, 0.8F, 0x70504A47, 1.0F, 0x00605A57).spawn();
                thrown++;
            }
        });
        // and up: a tower of it, black, a hundred and fifty blocks and more, spreading at its head. (It's all well up by the time
        // his head's out of the water, right under it.)
        ClientFx.addEmitter(185, age -> {
            double left = 1.0 - age / 185.0;
            for (int i = count(random, much * (3.0 + 6.5 * left)); i > 0; i--) {
                double up = 0.9 + 1.7 * random.nextDouble() * (0.45 + 0.55 * left);
                double across = r * 0.31 * (0.55 + 0.45 * left);
                Vec3 on = sea.add(random.nextGaussian() * across, 5.0 + 16.0 * random.nextDouble(), random.nextGaussian() * across);
                Fx.of(ModParticles.HEAVY_SMOKE).soft().clearOfCamera(36.0F).at(on).velocity(0.04 + random.nextGaussian() * 0.075, up, 0.02 + random.nextGaussian() * 0.075).friction(0.984F)
                        .life(180 + random.nextInt(130)).size(8.5F + 4.0F * random.nextFloat(), 26.0F + 13.0F * random.nextFloat()).spin((random.nextFloat() - 0.5F) * 0.016F)
                        .colors(0.0F, age < 80 ? 0xF0A0401A : 0x00201C1A, 0.05F, age < 80 ? 0xF4502416 : 0xF0241F1D, 0.12F, 0xF6211C1B, 0.45F, 0xE0221E1C, 0.78F, 0x90383330, 1.0F, 0x00504B48).spawn();
                thrown++;
            }
        });
        // her: plates of her hull, girders, railing, planks, from end to end of her, in all directions, for a good while
        int all = (int) (Config.ENCOUNTER_DEBRIS.get() * Math.min(1.0, much));
        for (int i = 0; i < all; i++) {
            boolean big = i % 6 == 0;
            Vec3 v = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize().scale((big ? 0.2 : 0.3) + (big ? 0.7 : 1.35) * random.nextDouble())
                    .add(0.0, (big ? 0.9 : 0.8) + (big ? 1.3 : 2.1) * random.nextDouble(), 0.0);
            PIECES.add(new Piece(now.pose.at(0.0, 6.0 + 8.0 * random.nextDouble(), 13.0 + 34.0 * random.nextGaussian()), v, now.sea,
                    big ? 2.6 + 2.2 * random.nextDouble() : 0.6 + 1.3 * random.nextDouble(), big || i % 6 == 3, random));
        }
    }

    /** {@code n} pieces of her thrown out of {@code at}, every {@code burning}th on fire. */
    private static void pieces(Now now, Vec3 at, int n, double hard, double wide, int burning) {
        RandomSource random = now.random;
        for (int i = (int) (n * Math.min(1.0, now.much)); i > 0; i--) {
            Vec3 v = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize().scale((0.15 + 0.7 * random.nextDouble()) * hard).add(0.0, (0.6 + 1.0 * random.nextDouble()) * hard, 0.0);
            PIECES.add(new Piece(at.add(TakaoEffects.spread(random, wide, 1.0, wide)), v, now.sea, 0.6 + 1.2 * random.nextDouble(), i % burning == 0, random));
        }
    }

    /** Whether {@code at} is between {@code him} and the camera, near enough the line from the one to the other to hide him. */
    private static boolean before(Vec3 at, Vec3 him) {
        Vec3 to = eye().subtract(him).multiply(1.0, 0.0, 1.0);
        double far = to.length();
        double along = at.subtract(him).multiply(1.0, 0.0, 1.0).dot(to) / Math.max(1.0, far);
        return along > 0.0 && along < far && at.subtract(him).multiply(1.0, 0.0, 1.0).subtract(to.scale(along / Math.max(1.0, far))).length() < 20.0;
    }

    /** What's left on the water: smoke over all of it, thick enough to hide him in at first; a few small fires; steam. */
    private static void aftermath(Now now) {
        double left = during(now.n, 1362.0, 1400.0, 2200.0, 2900.0);
        if (left <= 0.0) {
            return;
        }
        RandomSource random = now.random;
        Vec3 middle = now.sea(now.pose.at(0.0, 0.0, 13.0));
        double thick = during(now.n, 1362.0, 1400.0, 1540.0, 1800.0);
        for (int i = count(random, now.much * (1.1 * left + 7.5 * thick)); i > 0; i--) {
            Vec3 at = on(middle, random, 58.0).add(0.0, 1.5 + 17.0 * random.nextDouble() * random.nextDouble(), 0.0);
            // (it's opened round him by the time he's up, and between him and whoever's looking)
            if (now.him != null && now.n > 1450.0 && (at.subtract(now.him.at("hips")).horizontalDistance() < 26.0 || before(at, now.him.at("neck")))) {
                continue;
            }
            int shade = 0x22 + random.nextInt(0x20);
            int grey = shade << 16 | shade << 8 | shade;
            Fx.of(ModParticles.HEAVY_SMOKE).soft().clearOfCamera(26.0F).at(at).velocity(0.03 + 0.03 * random.nextDouble(), 0.03 + 0.05 * random.nextDouble(), 0.015).life(90 + random.nextInt(60)).friction(0.99F)
                    .size(6.0F, 17.0F).spin((random.nextFloat() - 0.5F) * 0.014F).colors(0.0F, grey, 0.2F, 0xB8000000 | grey, 0.85F, 0x80000000 | grey, 1.0F, grey).spawn();
            thrown++;
        }
        for (int i = 0; i < 13; i++) {
            // (each in its own place, and out in its own time)
            double out = 1650.0 + i * 131 % 13 * 90.0;
            double burns = during(now.n, 1390.0 + 6.0 * i, 1410.0 + 6.0 * i, out, out + 120.0);
            if (burns <= 0.0) {
                continue;
            }
            double angle = i * 2.4;
            Vec3 at = middle.add(Math.cos(angle) * (12.0 + 3.6 * i), 0.1, Math.sin(angle) * (12.0 + 3.6 * i));
            TakaoEffects.flames(at, now.much * 1.5 * burns, 1.4 + 0.2 * (i % 4), random);
            puff(now, at, 0.16 * burns, 1.7, 0.9);
            if (random.nextInt(10) == 0) {
                Fx.of(ModParticles.GLOW).at(at.add(0.0, 0.1, 0.0)).life(18).size(5.0F, 6.0F).flat().additive().colors(0.0F, 0x00FF7A20, 0.5F, 0x44FF7A20, 1.0F, 0x00FF7A20).spawn();
            }
        }
        for (int i = count(random, now.much * 1.4 * thick); i > 0; i--) {
            steam(now, on(middle, random, 34.0).add(0.0, 0.8, 0.0), 2.6, 8.0);
        }
    }

    /** A piece of her, falling: what it is to be seen, turning over as it goes; and, burning, its flames and its smoke all along the way it's come. */
    private static final class Piece {
        private static final double DROPS = 0.055;
        private static final double SLOWS = 0.988;
        private Vec3 at;
        private Vec3 going;
        private final double sea;
        private final double size;
        private final boolean trails;
        private int age;

        Piece(Vec3 at, Vec3 going, double sea, double size, boolean trails, RandomSource random) {
            this.at = at;
            this.going = going;
            this.sea = sea;
            this.size = size;
            this.trails = trails;
            // (it goes by the same reckoning as this does, but that a particle drops before it moves, till it's at the water)
            int life = 0;
            double y = at.y;
            for (double v = going.y; y > sea && life < 400; life++) {
                y += v;
                v = v * SLOWS - DROPS;
            }
            float hot = 14.0F / Math.max(15, life);
            Fx.of(ModParticles.WRECKAGE).at(at).velocity(going.x, going.y + DROPS, going.z).life(Math.max(2, life)).gravity((float) (DROPS / 0.04)).friction((float) SLOWS)
                    .size((float) size, (float) size).spin((random.nextFloat() - 0.5F) * 0.3F).tumble((0.1F + 0.24F * random.nextFloat()) / (float) Math.sqrt(Math.max(0.6, size)))
                    .colors(0.0F, 0xFFFFB878, hot, 0xFFD8B09C, Math.min(0.95F, 3.0F * hot), 0xFFC8C8C8, 1.0F, 0xFFC0C0C0).spawn();
        }

        /** Done with? */
        boolean tick() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null || ++this.age > 400) {
                return true;
            }
            RandomSource random = level.random;
            this.at = this.at.add(this.going);
            this.going = this.going.scale(SLOWS).add(0.0, -DROPS, 0.0);
            if (this.at.y <= this.sea) {
                Vec3 on = new Vec3(this.at.x, this.sea + 0.1, this.at.z);
                for (int i = 3 + (int) (4.0 * this.size); i > 0; i--) {
                    spray(on, TakaoEffects.spread(random, 0.12, 0.0, 0.12).add(0.0, (0.25 + 0.4 * random.nextDouble()) * Math.sqrt(0.6 + 0.5 * this.size), 0.0), 1.2F, 18, random);
                }
                Fx.groundRing(on, (float) (2.5 + 2.0 * this.size), 14, 0x90FFFFFF);
                if (random.nextInt(3) == 0) {
                    // (afloat a while, among the rest of what's left of her)
                    Fx.of(ModParticles.WRECKAGE).at(on.add(0.0, 0.05, 0.0)).velocity(random.nextGaussian() * 0.012, 0.0, random.nextGaussian() * 0.012).friction(0.995F).flat()
                            .life(500 + random.nextInt(900)).size((float) (0.8 * this.size), (float) (0.8 * this.size)).spin((random.nextFloat() - 0.5F) * 0.006F)
                            .colors(0.0F, 0xFFB0B0B0, 0.95F, 0xFFA0A0A0, 1.0F, 0x00A0A0A0).spawn();
                }
                if (this.trails && random.nextInt(9) == 0) {
                    Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(ModSounds.TAKAO_WATER_IMPACT.get(), SoundSource.NEUTRAL, 5.0F, 1.1F,
                            SoundInstance.createUnseededRandom(), on.x, on.y, on.z));
                }
                return true;
            }
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(this.at)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(this.at)).isEmpty()) {
                return true;
            }
            if (this.trails) {
                double much = Math.sqrt(this.size);
                TakaoEffects.flames(this.at, 1.0, 0.7 * much, random);
                for (int i = this.size > 1.4 ? 2 : 1; i > 0; i--) {
                    // (all along the way it's come: not a puff here and a puff there)
                    Vec3 on = this.at.subtract(this.going.scale(random.nextDouble())).add(TakaoEffects.spread(random, 0.5, 0.5, 0.5));
                    Fx.of(ModParticles.HEAVY_SMOKE).soft().at(on).velocity(0.02, 0.03, random.nextGaussian() * 0.01).life(26 + random.nextInt(26)).friction(0.96F)
                            .size((float) (0.9 * much), (float) (3.4 * much)).spin((random.nextFloat() - 0.5F) * 0.04F).colors(0.0F, 0xC82A2523, 0.4F, 0x70403B39, 1.0F, 0x00585452).spawn();
                }
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ felt and heard

    private static void shaking(Now now) {
        if (!beat(now, 6)) {
            return;
        }
        double n = now.n;
        if (n > 178.0 && n < 214.0) {
            shake(now.him.at("snout"), 140.0, 0.25F, 0.5F);
        } else if (n > 794.0 && n < 876.0) {
            shake(now.him.at("snout"), 170.0, 0.4F, 0.5F);
        } else if (n > 1628.0 && n < 1764.0) {
            shake(now.him.at("snout"), 240.0, 0.55F, 0.5F);
            Fx.groundRing(now.sea(now.him.at("hips")), 46.0F, 36, 0x58FFFFFF);
        } else if (n > 1292.0 && n < 1340.0) {
            shake(now.him.at("chest"), 170.0, 0.5F * (float) TakaoEncounterController.charge(n), 0.5F);
        }
    }

    /** Felt within {@code radius} blocks of {@code at}, less the further off (enableCameraShake, cameraShakeMultiplier). */
    private static void shake(Vec3 at, double radius, float hard, float seconds) {
        double near = 1.0 - eye().distanceTo(at) / radius;
        if (Config.ENCOUNTER_SHAKE.get() && near > 0.0) {
            ClientFx.shake((float) (hard * Math.min(1.0, near * 1.4) * Config.ENCOUNTER_SHAKE_MULTIPLIER.get()), seconds);
        }
    }

    private static void sound(SoundEvent event, SoundSource source, Vec3 at, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event, source, volume, pitch, SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
    }

    /** From part of him, wherever that goes. */
    private static void heard(Now now, String point, SoundEvent event, float volume, float pitch) {
        Seen seen = now.seen;
        play(new Following(event, pitch, volume * 16.0, () -> part(seen, point), () -> 1.0));
    }

    /** A roar: from his mouth, heard {@code range} blocks off, till the battle's at {@code till} (cut off there, if it's not done). */
    private static void roar(Now now, SoundEvent event, float pitch, double range, double till) {
        Seen seen = now.seen;
        Following sound = new Following(event, pitch, range, () -> part(seen, "snout"), () -> seen.now == null || seen.now.n >= till ? -1.0 : 1.0);
        ROARS.removeIf(s -> !s.goingOn());
        ROARS.add(sound);
        play(sound);
    }

    /** His charging, from the bottom of the sea: loudest just before he fires, and over as he does. */
    private static void charging(Now now) {
        Seen seen = now.seen;
        play(new Following(ModSounds.GODZILLA_FULL_CHARGE.get(), 0.8F, 260.0, () -> part(seen, "chest"),
                () -> seen.now == null || seen.now.n >= 1350.0 ? -1.0 : 0.25 + 0.75 * TakaoEncounterController.charge(Math.min(1340.0, seen.now.n))));
    }

    @Nullable
    private static Vec3 part(Seen seen, String point) {
        return seen.now == null || seen.now.him == null ? null : seen.now.him.at(point);
    }

    private static void play(Following sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    /** A sound that goes where what makes it goes, and fades with how far off that is over {@code range} blocks, however long that is. */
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

        boolean goingOn() {
            return !isStopped() && this.loud.getAsDouble() >= 0.0;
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

    // ------------------------------------------------------------------ bits

    private static int count(RandomSource random, double n) {
        return TakaoEffects.count(random, n);
    }

    private static void spray(Vec3 at, Vec3 v, float size, int life, RandomSource random) {
        TakaoEffects.spray(at, v, size, life, random);
        thrown++;
    }

    /** Mist and steam: the smoke's billows, white. (The chase's own mist is fainter than the game will draw, but in thick banks of it.) */
    private static void mist(Vec3 at, Vec3 v, double from, double to, int life, int alpha, double sea, RandomSource random) {
        Fx.of(ModParticles.HEAVY_SMOKE).at(at).velocity(v.x, v.y, v.z).life(life + random.nextInt(1 + life / 2)).size((float) from, (float) to).friction(0.96F).soft().over(sea)
                .spin((random.nextFloat() - 0.5F) * 0.02F).colors(0.0F, 0x00F4FAFB, 0.15F, alpha << 24 | 0xF4FAFB, 0.7F, alpha * 3 / 4 << 24 | 0xF0F6F8, 1.0F, 0x00EAF2F4).spawn();
        thrown++;
    }

    private static void foam(Now now, Vec3 at, Vec3 v, double from, double to, int life, float alpha) {
        TakaoEffects.foam(now.level, at, v, from, to, life, alpha, now.random);
        thrown++;
    }

    private TakaoEncounterEffects() {
    }
}
