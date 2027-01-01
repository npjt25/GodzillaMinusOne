package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.ModelPoses;
import com.npjt25.godzillaminusone.entity.SeaBreath;
import com.npjt25.godzillaminusone.entity.TakaoBattle;
import com.npjt25.godzillaminusone.registry.ModParticles;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * What the sea does as Godzilla Minus One breathes his atomic breath out of it (entity.SeaBreath), and what's heard of him:
 * every splash, wave and light of it where his body is drawn. Made afresh each tick from how far into it he is, so that it's
 * the same for everyone who sees him, and gone as soon as he's stopped.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, value = Dist.CLIENT)
public final class SeaBreathEffects {
    private static final double SEEN_WITHIN = 480.0;
    /** More ticks than this at once, and what's gone by is gone by. (Fewer, and the game's only stuttered: it's made up.) */
    private static final double STEP = 20.0;
    private static final String[] BODY = {"snout", "crown", "neck", "chest", "shoulder_left", "shoulder_right", "hand_left", "hand_right", "hips",
            "fin_5", "fin_8", "fin_13", "fin_15", "fin_17", "fin_19", "tail_tip"};
    private static final String[] TOP = {"crown", "snout", "neck", "chest", "shoulder_left", "shoulder_right", "hand_left", "hand_right", "fin_5", "fin_8", "root_2"};

    /** One of them, as he was last tick. */
    private static final class Seen {
        double last = Double.NaN;
        final Map<String, Vec3> before = new HashMap<>();
    }

    private static final Map<Integer, Seen> SEEN = new HashMap<>();
    /** For the in-game checks: how many of his plates have been seen driven out. */
    private static int plates;

    private record Now(ClientLevel level, GodzillaEntity him, ModelPoses.Pose pose, double n, double sea, double much, RandomSource random) {
        Vec3 at(String point) {
            Vec3 v = this.pose.at(point, 1.0);
            return this.him.locator(v.x, v.y, v.z);
        }

        Vec3 on(Vec3 at) {
            return new Vec3(at.x, this.sea + 0.1, at.z);
        }

        int count(double each) {
            return TakaoEffects.count(this.random, each * this.much);
        }
    }

    private SeaBreathEffects() {
    }

    public static int plates() {
        return plates;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            SEEN.clear();
            return;
        }
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        SEEN.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof GodzillaEntity him) || !him.isSeaBreathing());
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof GodzillaEntity him && him.isSeaBreathing()) {
                tick(mc.level, him, SEEN.computeIfAbsent(him.getId(), k -> new Seen()));
            }
        }
    }

    private static void tick(ClientLevel level, GodzillaEntity him, Seen seen) {
        double away = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(him.position());
        double much = away > SEEN_WITHIN ? 0.0 : TakaoEffects.setting() * Mth.clamp(1.3 - away / 300.0, 0.2, 1.0);
        double n = him.seaTick(1.0F);
        Now now = new Now(level, him, him.seaPose(1.0F), n, sea(level, him), much, level.random);
        double last = seen.last;
        seen.last = n;
        if (n > last && n - last <= STEP || Double.isNaN(last) && n < 5.0) {
            moments(now, Double.isNaN(last) ? -1.0 : last);
        }
        if (much > 0.0) {
            displaced(now, seen);
            swimming(now);
            alight(now);
            pouring(now);
            firing(now);
        }
        for (String point : BODY) {
            seen.before.put(point, now.at(point));
        }
    }

    /** Where the top of the water is over him. */
    private static double sea(ClientLevel level, GodzillaEntity him) {
        net.minecraft.core.BlockPos.MutableBlockPos p = him.blockPosition().mutable();
        for (int i = 0; i < 24 && level.getFluidState(p).is(FluidTags.WATER); i++) {
            p.move(0, 1, 0);
        }
        return p.getY() - 1.0 / 9.0;
    }

    // ------------------------------------------------------------------ what happens at one moment

    private static void moments(Now now, double last) {
        SeaBreath.get().lit().forEach((plate, at) -> {
            if (passed(now, last, at)) {
                plate(now, plate);
            }
        });
        if (passed(now, last, 2.0) || passed(now, last, 96.0) || passed(now, last, 180.0)) {
            heard(now, "hips", ModSounds.EMILY_CHASE_SWIM.get(), 8.0F, 0.6F);
        }
        if (passed(now, last, SeaBreath.RISES - 4)) {
            heard(now, "hips", ModSounds.EMILY_CHASE_RUMBLE.get(), 10.0F, 0.65F);
        }
        if (passed(now, last, SeaBreath.RISES + 10)) {
            heard(now, "chest", ModSounds.EMILY_CHASE_BREACH.get(), 12.0F, 0.7F);
            heard(now, "throat", ModSounds.GODZILLA_INHALE.get(), 12.0F, 1.0F);       // (4 s of it: till he fires)
            burst(now, "chest", 10.0, 1.1);
        }
        if (passed(now, last, SeaBreath.RISES + 26)) {
            heard(now, "crown", ModSounds.EMILY_CHASE_CASCADE.get(), 11.0F, 0.75F);
        }
        if (passed(now, last, SeaBreath.FIRE - 24)) {
            // (as on land: this long before his beam. It's longer than his beam is here, so it's let die away with that)
            GodzillaEntity him = now.him;
            TakaoEncounterEffects.play(new TakaoEncounterEffects.Following(ModSounds.GODZILLA_FULL_CHARGE.get(), 1.0F, 420.0,
                    () -> him.isSeaBreathing() ? him.mouthPosition() : null, () -> !him.isSeaBreathing() || him.isRemoved() || him.seaTick(1.0F) >= SeaBreath.STOP + 24 ? -1.0
                    : 1.0 - TakaoBattle.ramp(him.seaTick(1.0F), SeaBreath.STOP, SeaBreath.STOP + 24)));
        }
        if (passed(now, last, SeaBreath.THROWN_BACK + 3)) {
            heard(now, "chest", ModSounds.EMILY_CHASE_SURFACE.get(), 11.0F, 0.75F);
            burst(now, "chest", 8.0, 1.2);
        }
        if (passed(now, last, SeaBreath.SNAP)) {
            heard(now, "chest", ModSounds.EMILY_CHASE_CHEST.get(), 14.0F, 0.65F);
            burst(now, "chest", 15.0, 2.4);
            burst(now, "hips", 11.0, 1.4);
        }
        if (passed(now, last, SeaBreath.STOP + 14)) {
            heard(now, "throat", ModSounds.EMILY_CHASE_RECOVERY.get(), 8.0F, 0.8F);
        }
        if (passed(now, last, SeaBreath.STOP + 44)) {
            heard(now, "chest", ModSounds.EMILY_CHASE_SURFACE.get(), 9.0F, 0.7F);
            burst(now, "chest", 9.0, 0.7);
        }
    }

    private static boolean passed(Now now, double last, double at) {
        return at > last && at <= now.n;
    }

    private static void heard(Now now, String point, SoundEvent sound, float volume, float pitch) {
        Vec3 at = now.at(point);
        now.level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch, false);
    }

    private static void burst(Now now, String point, double radius, double hard) {
        if (now.much > 0.0) {
            burst(now, now.on(now.at(point)), radius, hard);
        }
    }

    /** The sea thrown up all round {@code at}, and rolling away from it. */
    private static void burst(Now now, Vec3 at, double radius, double hard) {
        RandomSource random = now.random;
        Fx.groundRing(at, (float) (radius * 2.4), 30, 0x70FFFFFF);
        for (int i = now.count(46.0 * hard); i > 0; i--) {
            Vec3 out = outward(random);
            Vec3 v = out.scale(0.15 + 0.5 * random.nextDouble()).add(0.0, (0.35 + 0.9 * random.nextDouble()) * Math.sqrt(hard), 0.0);
            spray(at.add(out.scale(radius * (0.45 + 0.4 * random.nextDouble()))), v, (float) (2.0 + hard * 0.8 * random.nextDouble()), 32, random);
        }
        for (int i = now.count(18.0 * hard); i > 0; i--) {
            Vec3 out = outward(random);
            mist(at.add(out.scale(radius * random.nextDouble())).add(0.0, 2.0 + 5.0 * random.nextDouble(), 0.0), out.scale(0.14).add(0.0, 0.08, 0.0), 3.5, 9.0, 50, 0x78, now, random);
        }
        for (int i = now.count(20.0 * hard); i > 0; i--) {
            Vec3 out = outward(random);
            foam(now, at.add(out.scale(radius * (0.4 + 0.6 * random.nextDouble()))), out.scale(0.1 + 0.1 * random.nextDouble()), 2.4, 7.5, 130, 0.7F, random);
        }
    }

    private static Vec3 outward(RandomSource random) {
        return TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
    }

    private static void spray(Vec3 at, Vec3 v, float size, int life, RandomSource random) {
        Fx.of(ModParticles.SEA_SPRAY).at(at).velocity(v.x, v.y, v.z).life(life + random.nextInt(1 + life / 2)).size(size * 0.9F, size * 2.3F)
                .gravity(0.85F).friction(0.965F).spin((random.nextFloat() - 0.5F) * 0.14F).soft()
                .colors(0.0F, 0xF0FFFFFF, 0.5F, 0xC0EEF6F8, 1.0F, 0x00DDEBEE).spawn();
    }

    private static void mist(Vec3 at, Vec3 v, double from, double to, int life, int alpha, Now now, RandomSource random) {
        Fx.of(ModParticles.SEA_MIST).at(at).velocity(v.x, v.y, v.z).life(life + random.nextInt(1 + life / 2)).size((float) from, (float) to).friction(0.96F).soft().over(now.sea)
                .spin((random.nextFloat() - 0.5F) * 0.02F).colors(0.0F, 0x00F4FAFB, 0.15F, alpha << 24 | 0xF4FAFB, 0.7F, alpha * 3 / 4 << 24 | 0xF0F6F8, 1.0F, 0x00EAF2F4).spawn();
    }

    /** Foam lying on the sea, spreading and fading. */
    private static void foam(Now now, Vec3 at, Vec3 v, double from, double to, int life, float alpha, RandomSource random) {
        int a = (int) (alpha * 255.0F);
        Fx.of(ModParticles.SEA_FOAM).at(at.add(0.0, random.nextDouble() * 0.05, 0.0)).velocity(v.x, 0.0, v.z).life(life + random.nextInt(1 + life / 3)).size((float) from, (float) to)
                .flat().soft().friction(0.988F).colors(0.0F, 0x00FFFFFF, 0.06F, a << 24 | 0xFFFFFF, 0.5F, a / 2 << 24 | 0xF2F8FA, 1.0F, 0x00E6F0F3).spawn();
    }

    /** His point for a plate: its tip ("fin") or its foot ("root"). */
    private static String point(String end, String plate) {
        return end + "_" + (plate.length() == 1 ? "1" : plate.substring(1));
    }

    /** One of his plates driven out: the water it's in flung up off it. (Heard once for each row of them.) */
    private static void plate(Now now, String plate) {
        plates++;
        if (switch (plate) {
            case "T13", "T14", "T8", "T9", "T5", "T6", "T2", "T3", "T11" -> false;
            default -> true;
        }) {
            heard(now, point("root", plate), ModSounds.GODZILLA_CHARGE.get(), 12.0F, 1.0F);
        }
        Vec3 tip = now.at(point("fin", plate));
        Vec3 foot = now.at(point("root", plate));
        if (now.much <= 0.0 || foot.y > now.sea + 5.0) {
            return;
        }
        RandomSource random = now.random;
        Vec3 out = tip.subtract(foot).normalize();
        Vec3 at = now.on(foot.lerp(tip, 0.5));
        Fx.groundRing(at, 11.0F, 18, 0x80E8FAFF);
        for (int i = now.count(26.0); i > 0; i--) {
            Vec3 v = out.multiply(0.5, 0.0, 0.5).add(TakaoEffects.spread(random, 0.16, 0.0, 0.16)).add(0.0, 0.3 + 0.85 * random.nextDouble(), 0.0);
            spray(at.add(TakaoEffects.spread(random, 1.8, 0.2, 1.8)), v, (float) (1.2 + 1.2 * random.nextDouble()), 26, random);
        }
        for (int i = now.count(6.0); i > 0; i--) {
            mist(at.add(TakaoEffects.spread(random, 2.5, 0.0, 2.5)).add(0.0, 1.5 + 4.0 * random.nextDouble(), 0.0),
                    new Vec3(0.0, 0.07, 0.0), 2.0, 6.0, 44, 0x60, now, random);
        }
        for (int i = now.count(8.0); i > 0; i--) {
            Vec3 away = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
            foam(now, at.add(away.scale(1.0 + 2.5 * random.nextDouble())), away.scale(0.07), 1.5, 5.0, 110, 0.6F, random);
        }
    }

    // ------------------------------------------------------------------ all through it

    /** Foam, and water thrown aside, wherever he goes through the surface: as much as he's moving there. */
    private static void displaced(Now now, Seen seen) {
        RandomSource random = now.random;
        for (String point : BODY) {
            Vec3 at = now.at(point);
            Vec3 moved = at.subtract(seen.before.getOrDefault(point, at));
            double over = at.y - now.sea;
            if (over < -4.0 || over > 6.0) {
                continue;
            }
            double speed = Math.min(2.0, moved.length());
            for (int i = now.count(0.25 + 1.8 * speed); i > 0; i--) {
                Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
                foam(now, now.on(at).add(out.scale(1.0 + 3.5 * random.nextDouble())), out.scale(0.05 + 0.06 * speed), 1.4, 4.5, 100, 0.55F, random);
            }
            for (int i = now.count(3.0 * Math.max(0.0, speed - 0.15)); i > 0; i--) {
                Vec3 out = TakaoEffects.around(random).multiply(1.0, 0.0, 1.0).normalize();
                spray(now.on(at).add(out.scale(1.0 + 2.5 * random.nextDouble())), out.scale(0.12 + 0.18 * random.nextDouble())
                        .add(moved.x * 0.4, 0.15 + 0.45 * random.nextDouble() * Math.min(1.4, speed + 0.3), moved.z * 0.4), 1.5F, 20, random);
            }
        }
    }

    /** The wave he pushes before him, curling over his snout and off either side of it; and his wake. */
    private static void swimming(Now now) {
        double k = 1.0 - TakaoEncounterEffects.during(now.n, SeaBreath.RISES, 256.0, 410.0, SeaBreath.END);
        Vec3 going = now.him.getDeltaMovement().multiply(1.0, 0.0, 1.0);
        // (as he'd look at his slowest: the water's still breaking over him)
        k *= Mth.clamp(0.35 + going.length() / GodzillaEntity.SWIM_TOP_SPEED, 0.0, 1.0);
        if (k <= 0.02) {
            return;
        }
        RandomSource random = now.random;
        Vec3 fore = Vec3.directionFromRotation(0.0F, now.him.yBodyRot);
        Vec3 right = new Vec3(-fore.z, 0.0, fore.x);
        Vec3 nose = now.on(now.at("snout"));
        for (int i = now.count(7.0 * k); i > 0; i--) {
            int side = random.nextBoolean() ? 1 : -1;
            double back = 9.0 * random.nextDouble();
            Vec3 at = nose.add(fore.scale(1.5 - back)).add(right.scale(side * (0.8 + 0.5 * back)));
            foam(now, at, right.scale(side * (0.07 + 0.05 * random.nextDouble())).add(going.scale(0.5)), 1.4, 4.2, 70, 0.7F, random);
            if (random.nextInt(2) == 0) {
                spray(at, right.scale(side * (0.1 + 0.14 * random.nextDouble())).add(going.scale(0.7)).add(0.0, 0.1 + 0.22 * random.nextDouble(), 0.0), 1.3F, 15, random);
            }
        }
        for (int i = now.count(1.3 * k); i > 0; i--) {
            mist(nose.add(TakaoEffects.spread(random, 5.0, 0.0, 5.0)).add(0.0, 1.0, 0.0), going.scale(0.4).add(0.0, 0.03, 0.0), 1.8, 5.0, 32, 0x38, now, random);
        }
        // (churned white behind him, wider the further back)
        for (int i = now.count(5.0 * k); i > 0; i--) {
            double back = 4.0 + 40.0 * random.nextDouble();
            Vec3 at = now.on(now.at("hips")).add(fore.scale(-back)).add(right.scale(random.nextGaussian() * (3.0 + 0.16 * back)));
            foam(now, at, right.scale(0.03 * random.nextGaussian()), 2.0, 6.5, 120, 0.5F, random);
        }
    }

    /** The sea lit from below by each of his plates that's out, and by all of them together; seething round them. */
    private static void alight(Now now) {
        double c = SeaBreath.charge(now.n) * (1.0 - TakaoBattle.ramp(now.n, SeaBreath.STOP, SeaBreath.STOP + 30));
        if (c <= 0.0) {
            return;
        }
        RandomSource random = now.random;
        double much = Math.max(0.3, now.much);
        int patch = TakaoEncounterEffects.lit(0.45 + 0.4 * c, 0.3);
        int out = 0;
        Vec3 middle = Vec3.ZERO;
        for (Map.Entry<String, Integer> plate : SeaBreath.get().lit().entrySet()) {
            if (now.n < plate.getValue()) {
                continue;
            }
            Vec3 at = now.at(point("root", plate.getKey()));
            middle = middle.add(at);
            out++;
            if (at.y > now.sea + 6.0) {
                continue;
            }
            if (random.nextDouble() < 0.3 * much) {
                float size = 5.0F + 4.0F * random.nextFloat();
                Fx.of(ModParticles.SEA_LIGHT).at(now.on(at).add(random.nextGaussian() * 1.5, 0.0, random.nextGaussian() * 1.5)).life(10 + random.nextInt(8)).size(size, size * 1.2F).flat().soft()
                        .fullBright().colors(0.0F, patch & 0xFFFFFF, 0.4F, patch, 1.0F, patch & 0xFFFFFF).spawn();
            }
            if (random.nextDouble() < 0.16 * now.much) {
                spray(now.on(at).add(TakaoEffects.spread(random, 2.0, 0.0, 2.0)), new Vec3(0.0, 0.12 + 0.3 * random.nextDouble(), 0.0), 1.2F, 14, random);
            }
            if (random.nextDouble() < 0.05 * now.much) {
                mist(now.on(at).add(0.0, 1.0, 0.0), new Vec3(0.0, 0.1, 0.0), 1.6, 5.0, 40, 0x48, now, random);
            }
        }
        // (and the air between his plates, as they burn brighter)
        double blaze = TakaoBattle.ramp(now.n, 180.0, 300.0) * (1.0 - TakaoBattle.ramp(now.n, SeaBreath.STOP, SeaBreath.STOP + 20));
        for (int i = now.count(2.5 * blaze); i > 0; i--) {
            Vec3 at = now.at(point("fin", "T" + (2 + random.nextInt(11)))).lerp(now.at("neck"), 0.35 * random.nextDouble());
            float size = 7.0F + 5.0F * random.nextFloat();
            Fx.of(ModParticles.LIGHT).at(at).velocity(now.him.getDeltaMovement().x, 0.0, now.him.getDeltaMovement().z).life(10).size(size, size * 1.15F).additive()
                    .colors(0.0F, 0x0018A8FF, 0.4F, 0x3C18A8FF, 1.0F, 0x0018A8FF).spawn();
        }
        if (out > 0 && now.level.getGameTime() % 2L == 0L) {
            middle = now.on(middle.scale(1.0 / out));
            double wide = 12.0 + 26.0 * c;
            TakaoEncounterEffects.sheet(middle, wide, 0x0A48F0, 0.34 * Math.min(1.0, 0.4 + c), random);
            TakaoEncounterEffects.sheet(middle, wide * 0.6, TakaoEncounterEffects.lit(0.3 + 0.35 * c, 0.0), 0.36 * c, random);
        }
    }

    /** The sea running off all of him that's come up out of it, in sheets; off his jaw in strings; and again as he's thrown himself forward. */
    private static void pouring(Now now) {
        double wet = Math.max(TakaoEncounterEffects.during(now.n, SeaBreath.RISES, 246.0, 268.0, 312.0), TakaoEncounterEffects.during(now.n, 312.0, 317.0, 330.0, 372.0));
        if (wet <= 0.0) {
            return;
        }
        RandomSource random = now.random;
        for (String point : TOP) {
            Vec3 at = now.at(point);
            if (at.y < now.sea + 1.0) {
                continue;
            }
            for (int i = now.count(4.5 * wet); i > 0; i--) {
                spray(at.add(TakaoEffects.spread(random, 3.0, 1.6, 3.0)), TakaoEffects.spread(random, 0.06, 0.0, 0.06).add(0.0, -0.1, 0.0), 1.5F, 26, random);
            }
            if (random.nextDouble() < 0.45 * wet * now.much) {
                mist(at.add(TakaoEffects.spread(random, 3.5, 2.0, 3.5)), new Vec3(0.0, -0.08, 0.0), 2.0, 5.5, 34, 0x46, now, random);
            }
        }
        // (and it stands in a wall against his chest, up to his shoulders)
        Vec3 breast = now.on(now.at("chest").lerp(now.at("hips"), 0.3));
        for (int i = now.count(7.0 * wet); i > 0; i--) {
            Vec3 out = outward(random);
            Vec3 at = breast.add(out.scale(6.0 + 7.0 * random.nextDouble()));
            mist(at.add(0.0, 1.0 + 5.0 * random.nextDouble(), 0.0), out.scale(0.05).add(0.0, 0.14 + 0.2 * random.nextDouble(), 0.0), 4.0, 10.0, 34, 0xA0, now, random);
            spray(at, out.scale(0.08).add(0.0, 0.5 + 0.55 * random.nextDouble(), 0.0), 3.0F, 26, random);
        }
        Vec3 chin = now.at("chin");
        if (chin.y > now.sea + 0.5 && now.n < 330.0) {
            for (int i = now.count(2.5); i > 0; i--) {
                spray(chin.add(TakaoEffects.spread(random, 0.9, 0.2, 0.9)), new Vec3(0.0, -0.05, 0.0), 0.6F, 18, random);
            }
        }
    }

    /** His beam over the sea: steam off the water all along under it, the sea blown away from before him. */
    private static void firing(Now now) {
        if (now.n < SeaBreath.FIRE || now.n >= SeaBreath.STOP + 8) {
            return;
        }
        RandomSource random = now.random;
        Vec3[] line = now.him.seaBeam(1.0F);
        double far = line[0].distanceTo(line[1]) * now.him.getBeamReach(1.0F);
        Vec3 way = line[1].subtract(line[0]).normalize();
        for (int i = now.count(12.0); i > 0; i--) {
            Vec3 at = line[0].add(way.scale(far * random.nextDouble()));
            if (at.y - now.sea > 30.0) {
                continue;
            }
            Vec3 under = now.on(at).add(TakaoEffects.spread(random, 3.5, 0.0, 3.5));
            mist(under.add(0.0, 1.0, 0.0), new Vec3(way.x * 0.1, 0.12 + 0.1 * random.nextDouble(), way.z * 0.1), 2.5, 8.5, 60, 0x5A, now, random);
            if (at.y - now.sea < 14.0 && random.nextInt(2) == 0) {
                foam(now, under, TakaoEffects.spread(random, 0.1, 0.0, 0.1), 1.6, 5.0, 80, 0.5F, random);
            }
        }
        for (int i = now.count(4.0); i > 0; i--) {
            Vec3 side = new Vec3(-way.z, 0.0, way.x).normalize().scale(random.nextBoolean() ? 1.0 : -1.0);
            spray(now.on(line[0]).add(way.scale(14.0 * random.nextDouble())), side.scale(0.25 + 0.3 * random.nextDouble()).add(0.0, 0.15 + 0.3 * random.nextDouble(), 0.0), 1.6F, 20, random);
        }
    }
}
