package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.client.particle.Fx;
import com.npjt25.godzillaminusone.client.render.StormClouds;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import com.npjt25.godzillaminusone.network.StormPacket;
import com.npjt25.godzillaminusone.registry.ModParticles;
import com.npjt25.godzillaminusone.registry.ModSounds;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormPlan;
import com.npjt25.godzillaminusone.storm.StormShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * King Ghidorah's storms on this client: the ones it's been told of (network.StormPacket), carried along between one word of
 * where they are and the next; the lightning in them and out of them; how dark and thick the air is under them, for whoever's
 * looking; their wind and their thunder. The clouds themselves are client.render.StormClouds. All of it's this client's own:
 * the world's weather and its time are left alone.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class StormClient {
    /** The colour of the air under it by day (as storm_cloud.fsh's Haze). */
    public static final Vec3 HAZE = new Vec3(0.262, 0.292, 0.322);
    /** How much of it's come over whoever's looking, at the most, in a tick: crossing its edge is gradual however fast. */
    private static final float COMES_OVER = 0.02F;
    /** One of the slow flashes inside it, from one to the next (seconds). */
    private static final double PULSE = Math.PI * 2.0 / 2.3;
    /** How long a bolt's drawn; and how long the light of it lasts in the clouds (ticks). */
    public static final float BOLT_TICKS = 6.4F;
    private static final float GLOW_TICKS = 34.0F;
    /** How fast its thunder travels (blocks a tick). */
    private static final double SOUND = 17.0;

    private static final Map<UUID, Seen> STORMS = new LinkedHashMap<>();
    private static List<String> debug = List.of();
    private static int ticks;
    @Nullable
    private static ClientLevel in;

    /** Where whoever's looking was last tick: gone from there in one go (this many blocks or more), what's over them is what's there. */
    private static Vec3 lastEye = Vec3.ZERO;
    private static final double GOES_THERE = 48.0;

    private static float cover;
    private static float coverO;
    private static float inside;
    private static float insideO;
    private static int bolts;
    private static int thunderIn = 200;
    @Nullable
    private static Loop wind;
    @Nullable
    private static Loop rumble;

    /** A bolt of its lightning: where it strikes, how high it comes from, which way it forks; when. */
    public record Flash(Vec3 at, double top, long seed, int from) {
        public float age(float partialTick) {
            return ticks - this.from + partialTick;
        }
    }

    /** An opening in one: its middle (in the world), and how far it is from there to its edge (blocks). */
    public record Hole(Vec3 at, float wide) {
    }

    /** One of them, as it's drawn here. */
    public static final class Seen {
        public final Storm storm;
        private double x;
        private double z;
        private double base;
        private double xo;
        private double zo;
        private double baseO;
        public final List<Flash> flashes = new ArrayList<>();
        /** Whose it is, if he's here to be seen. */
        @Nullable
        public KingGhidorahEntity king;
        /** How far it's open round him, on his way through it. */
        private float open;
        private float openO;

        Seen(Storm storm) {
            this.storm = storm;
            settle();
        }

        /** How much of being {@code out} by that much is made up in a tick: never so much that it's seen to lurch (5 blocks a second). */
        private static double madeUp(double out) {
            return Mth.clamp(out * 0.12, -0.25, 0.25);
        }

        private void settle() {
            this.x = this.xo = this.storm.x;
            this.z = this.zo = this.storm.z;
            this.base = this.baseO = this.storm.base;
        }

        public double x(float partialTick) {
            return Mth.lerp(partialTick, this.xo, this.x);
        }

        public double z(float partialTick) {
            return Mth.lerp(partialTick, this.zo, this.z);
        }

        public double base(float partialTick) {
            return Mth.lerp(partialTick, this.baseO, this.base);
        }

        public float open(float partialTick) {
            return Mth.lerp(partialTick, this.openO, this.open);
        }

        /** Where it's open, and how wide: round him on his way through it, or where Godzilla's breath's gone up through it; null: nowhere. */
        @Nullable
        public Hole hole(float partialTick) {
            Hole beam = RivalSceneEffects.hole(this, partialTick);
            float open = open(partialTick);
            return beam != null ? beam : this.king == null || open <= 0.0F ? null
                    : new Hole(this.king.getPosition(partialTick).add(0.0, StormClouds.MIDDLE, 0.0), StormClouds.OPENS * (float) StormPlan.smooth(open));
        }

        /** The colour the light in it is, and how much of it's that rather than its own lightning's gold. */
        public float[] tint(float partialTick) {
            return RivalSceneEffects.tint(this, partialTick);
        }

        /** Whether he's in it, or on his way through it: it's drawn after him then, so what's of him shows. */
        public boolean holdsHim() {
            return this.king != null && (this.king.stormScript().hidden() || this.king.stormScript().parting() || this.open > 0.0F);
        }

        private void tick(ClientLevel level) {
            Storm s = this.storm;
            this.xo = this.x;
            this.zo = this.z;
            this.baseO = this.base;
            if (s.trip != null) {
                double t = Math.max(0.0, (ScriptClock.now(level) - s.tripFrom) / 20.0);
                // (its own pace just now, not how far it is from where it was: the clock's put right now and then, and what that makes is
                // made up a little at a time, below, not all at once)
                double before = Math.max(0.0, t - 0.05);
                s.vx = s.trip.x(t) - s.trip.x(before);
                s.vz = s.trip.z(t) - s.trip.z(before);
                s.x = s.trip.x(t);
                s.z = s.trip.z(t);
            } else {
                s.x += s.vx;
                s.z += s.vz;
            }
            s.base += s.vBase;
            // (on with it at its own pace, and whatever it's out by made up a little at a time)
            double nx = this.x + s.vx;
            double nz = this.z + s.vz;
            double nb = this.base + s.vBase;
            if (Math.abs(s.x - nx) > 96.0 || Math.abs(s.z - nz) > 96.0 || Math.abs(s.base - nb) > 60.0) {
                settle();
            } else {
                this.x = nx + madeUp(s.x - nx);
                this.z = nz + madeUp(s.z - nz);
                this.base = nb + madeUp(s.base - nb);
            }
            this.flashes.removeIf(f -> f.age(0.0F) > GLOW_TICKS);
            if (this.king == null || this.king.isRemoved() || !this.king.getUUID().equals(s.owner)) {
                this.king = null;
                if (s.owner != null && ticks % 5 == 0) {
                    for (Entity e : level.entitiesForRendering()) {
                        if (e instanceof KingGhidorahEntity k && k.getUUID().equals(s.owner)) {
                            this.king = k;
                        }
                    }
                }
            }
            this.openO = this.open;
            boolean parting = this.king != null && this.king.stormScript().parting();
            this.open = Mth.clamp(this.open + (parting ? 1.0F / 24.0F : -1.0F / 50.0F), 0.0F, 1.0F);
        }

        /**
         * The lights in it now, in its own terms (x, height over its underside, z, how bright): two slow flashes wandering about in
         * it (the second only when it's stirred up), every so often one behind him if he's in it; and its last two bolts.
         */
        public float[][] lamps(float partialTick) {
            float[][] lamps = new float[4][4];
            if (RivalSceneEffects.lights(this, lamps, partialTick)) {
                return lamps;
            }
            if (!ClientConfig.STORM_INNER_LIGHTNING.get() || ClientConfig.NO_FLASHING.get()) {
                return lamps;
            }
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                return lamps;
            }
            double now = ScriptClock.now(level, partialTick);
            double seconds = (now - this.storm.born) / 20.0;
            double solid = this.storm.opacity(now);
            double stirred = this.storm.stir(now);
            for (int i = 0; i < 2; i++) {
                double t = seconds / PULSE + i * 0.43;
                int n = (int) Math.floor(t);
                double pulse = Math.pow(Math.max(0.0, Math.sin((t - n) * Math.PI * 2.0)), 14.0);
                double how = (0.65 + 0.5 * StormShape.Mix.of(this.storm.seed, n, i, 21)) * (i == 0 ? 1.0 + 0.4 * stirred : 0.35 + 0.9 * stirred);
                double a = StormShape.Mix.of(this.storm.seed, n, i, 22) * Mth.TWO_PI;
                double r = this.storm.radius * 0.62 * Math.sqrt(StormShape.Mix.of(this.storm.seed, n, i, 23));
                lamps[i][0] = (float) (Math.cos(a) * r);
                lamps[i][1] = 20.0F;
                lamps[i][2] = (float) (Math.sin(a) * r);
                lamps[i][3] = (float) (1.05 * pulse * how * solid * solid);
                if (i == 0 && this.king != null && !this.king.stormScript().unseen() && this.king.stormScript().hidden() && n % 2 == 0) {
                    // (over him, a little behind: his shape shows against it, a moment)
                    Vec3 k = this.king.getPosition(partialTick);
                    lamps[i][0] = (float) (k.x - x(partialTick));
                    lamps[i][1] = 34.0F;
                    lamps[i][2] = (float) (k.z - z(partialTick));
                    lamps[i][3] = (float) (1.5 * pulse * solid);
                }
            }
            int slot = 2;
            for (int i = this.flashes.size() - 1; i >= 0 && slot < 4; i--) {
                Flash f = this.flashes.get(i);
                lamps[slot][0] = (float) (f.at.x - x(partialTick));
                lamps[slot][1] = 8.0F;
                lamps[slot][2] = (float) (f.at.z - z(partialTick));
                lamps[slot++][3] = (float) (2.4 * Math.exp(-0.2 * f.age(partialTick)) * solid);
            }
            return lamps;
        }

        /** How much of it's over a place (0 to 1): all of it well in from its edge and under it, none out past that or up on top. */
        double over(Vec3 at, double now) {
            double r = Math.hypot(at.x - this.x, at.z - this.z);
            double in = 1.0 - StormPlan.smooth((r - (this.storm.radius - 75.0)) / 80.0);
            double under = 1.0 - StormPlan.smooth((at.y - this.base - this.storm.thickness * 0.6) / (this.storm.thickness * 0.5));
            return this.storm.opacity(now) * in * under;
        }

        /** ...and how deep in the cloud itself it is (0 to 1). */
        double within(Vec3 at, double now) {
            double r = Math.hypot(at.x - this.x, at.z - this.z);
            double up = at.y - this.base;
            return this.storm.opacity(now) * (1.0 - StormPlan.smooth((r - (this.storm.radius * 0.8 - 20.0)) / 20.0))
                    * StormPlan.smooth((up - 6.0) / 10.0) * (1.0 - StormPlan.smooth((up - this.storm.thickness + 6.0) / 10.0));
        }
    }

    // ------------------------------------------------------------------ what it's told

    /** In another dimension, or none, from the last time: the storms there are nothing to do with this one. */
    private static void arrive(@Nullable ClientLevel level) {
        if (level != in) {
            if (in != null) {
                STORMS.clear();
                cover = coverO = inside = insideO = 0.0F;
                StormAtmosphere.clear();
            }
            in = level;
        }
    }

    public static void state(CompoundTag tag) {
        arrive(Minecraft.getInstance().level);      // (told of the ones there before the first tick there)
        if (tag.hasUUID("Gone")) {
            STORMS.remove(tag.getUUID("Gone"));
            return;
        }
        if (!tag.hasUUID("Id")) {
            return;
        }
        Seen seen = STORMS.get(tag.getUUID("Id"));
        if (seen == null) {
            STORMS.put(tag.getUUID("Id"), new Seen(Storm.read(tag)));
        } else {
            seen.storm.update(tag);
        }
    }

    public static void move(StormPacket.Move msg) {
        Seen seen = STORMS.get(msg.id());
        if (seen == null) {
            return;
        }
        Storm s = seen.storm;
        s.base = msg.base();
        s.vBase = msg.vBase();
        if (s.trip == null) {
            s.x = msg.x();
            s.z = msg.z();
            s.vx = msg.vx();
            s.vz = msg.vz();
        }
    }

    public static void bolt(StormPacket.Bolt msg) {
        Seen seen = STORMS.get(msg.id());
        Minecraft mc = Minecraft.getInstance();
        if (seen == null || mc.level == null) {
            return;
        }
        seen.flashes.add(new Flash(msg.at(), Math.max(msg.at().y + 20.0, seen.base + 14.0), msg.seed(), ticks));
        bolts++;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        double far = Math.hypot(msg.at().x - eye.x, msg.at().z - eye.z);
        silhouette(mc.level, eye);
        if (!ClientConfig.NO_FLASHING.get() && !ClientConfig.REDUCED_FLASHES.get() && far < seen.storm.radius + 100.0) {
            mc.level.setSkyFlashTime(2);        // (Minecraft's own Hide Lightning Flashes setting goes for it)
        }
        if (ClientConfig.STORM_THUNDER.get()) {
            RandomSource r = mc.level.random;
            int later = (int) (far / SOUND);
            play(ModSounds.STORM_THUNDER.get(), msg.at().add(0.0, 30.0, 0.0), 40.0F, 0.75F + r.nextFloat() * 0.2F, later);
            if (far < 160.0) {
                play(ModSounds.STORM_STRIKE.get(), msg.at(), 10.0F, 0.6F + r.nextFloat() * 0.2F, later);
            }
        }
        // where it strikes: a splash of light, sparks, what it struck thrown up
        Fx.of(ModParticles.GLOW).at(msg.at().add(0.0, 1.0, 0.0)).life(7).size(9.0F, 2.0F).additive()
                .colors(0.0F, 0xFFFFF4D0, 0.4F, 0xC0FFC050, 1.0F, 0x00FF9020).spawn();
        int n = count(14, 1.0);
        for (int i = 0; i < n; i++) {
            RandomSource r = mc.level.random;
            double a = r.nextDouble() * Mth.TWO_PI;
            double out = 0.1 + r.nextDouble() * 0.5;
            Fx.of(ModParticles.GLOW).at(msg.at().add(0.0, 0.4, 0.0)).velocity(Math.cos(a) * out, 0.2 + r.nextDouble() * 0.6, Math.sin(a) * out)
                    .life(10 + r.nextInt(16)).size(0.7F, 0.1F).gravity(0.05F).additive()
                    .colors(0.0F, 0xFFFFFFFF, 0.3F, 0xFFFFC040, 1.0F, 0x00FF8010).spawn();
            if (i % 3 == 0) {
                Fx.of(ModParticles.SMOKE).at(msg.at()).velocity(Math.cos(a) * out * 0.4, 0.06 + r.nextDouble() * 0.1, Math.sin(a) * out * 0.4)
                        .life(30 + r.nextInt(30)).size(1.0F, 3.4F).friction(0.94F).soft()
                        .colors(0.0F, 0xA0554E48, 1.0F, 0x00554E48).spawn();
            }
        }
    }

    public static void debug(List<String> lines) {
        debug = List.copyOf(lines);
    }

    private static void play(SoundEvent sound, Vec3 at, float volume, float pitch, int later) {
        SimpleSoundInstance s = new SimpleSoundInstance(sound, SoundSource.WEATHER, volume, pitch, SoundInstance.createUnseededRandom(), at.x, at.y, at.z);
        if (later > 0) {
            Minecraft.getInstance().getSoundManager().playDelayed(s, later);
        } else {
            Minecraft.getInstance().getSoundManager().play(s);
        }
    }

    // ------------------------------------------------------------------ asking after them

    public static Collection<Seen> storms() {
        return STORMS.values();
    }

    /** How much of a storm's over whoever's looking (0 to 1), eased. */
    public static float cover(float partialTick) {
        return Mth.lerp(partialTick, coverO, cover);
    }

    /** How deep in the cloud of one they are (0 to 1), eased. */
    public static float inside(float partialTick) {
        return Mth.lerp(partialTick, insideO, inside);
    }

    /** How dark it makes the day (0 to 1): nothing, with that turned off. */
    public static float darkness(float partialTick) {
        return ClientConfig.STORM_DARKNESS.get() ? cover(partialTick) : 0.0F;
    }

    /** How much it rains under it (0 to 1): nothing, unless that's turned on. */
    public static float rain(float partialTick) {
        return ClientConfig.STORM_RAIN.get() ? cover(partialTick) : 0.0F;
    }

    /** How much of the game's own clouds is left (0 to 1): none, once all the sky there is to see is the storm's. */
    public static float otherClouds(float partialTick) {
        return 1.0F - (float) StormPlan.smooth(cover(partialTick) / 0.85F);
    }

    /** How light its clouds are, by the time of day (1 at noon). */
    public static float bright(ClientLevel level, float partialTick) {
        return 0.16F + 0.84F * Mth.clamp(Mth.cos(level.getTimeOfDay(partialTick) * Mth.TWO_PI) * 2.0F + 0.5F, 0.0F, 1.0F);
    }

    /** The light of its last bolts, over everything (0 to 1). */
    public static float flash(float partialTick) {
        return flashed(partialTick) * cover(partialTick);
    }

    /** ...as bright as it was where it struck. */
    static float flashed(float partialTick) {
        if (ClientConfig.NO_FLASHING.get() || Minecraft.getInstance().options.hideLightningFlash().get() || !ClientConfig.GOLDEN_LIGHTNING.get()) {
            return 0.0F;
        }
        boolean less = ClientConfig.REDUCED_FLASHES.get();
        float most = 0.0F;
        for (Seen s : STORMS.values()) {
            for (Flash f : s.flashes) {
                float age = f.age(partialTick);
                // (reduced: up slowly to a quarter of it, and slowly gone)
                most = Math.max(most, less ? 0.25F * Math.min(1.0F, age / 6.0F) * (float) Math.exp(-0.12F * age) : (float) Math.exp(-0.25F * age));
            }
        }
        return most;
    }

    /** How much of its colour the sky and the air have taken on where whoever's looking is (0 to 1): all of it under it, less and less out from there. */
    public static float air(float partialTick) {
        float out = ClientConfig.ATMOSPHERE.get() ? StormAtmosphere.intensity(partialTick) * ClientConfig.ATMOSPHERE_SKY.get().floatValue() : 0.0F;
        return Math.max(cover(partialTick), out);
    }

    /** How deep a thing is in the cloud of a storm (0 to 1): how little of the day's light gets to it. */
    public static float hides(Vec3 at) {
        ClientLevel level = Minecraft.getInstance().level;
        double most = 0.0;
        if (level != null) {
            for (Seen s : STORMS.values()) {
                double r = Math.hypot(at.x - s.x, at.z - s.z);
                double up = at.y - s.base;
                if (r < s.storm.radius && up > -30.0 && up < s.storm.thickness) {
                    most = Math.max(most, s.storm.opacity(ScriptClock.now(level)) * StormPlan.smooth((up + 30.0) / 30.0));
                }
            }
        }
        return (float) most;
    }

    /** How many bolts there have been (the in-game checks). */
    public static int bolts() {
        return bolts;
    }

    public static List<String> debugLines() {
        return debug;
    }

    /** {@code n} particles, as stormParticleDensity and Minecraft's own Particles setting have it. */
    static int count(int n, double chance) {
        double k = ClientConfig.STORM_PARTICLES.get() * chance;
        k *= switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        };
        double v = n * k;
        int whole = (int) v;
        return whole + (Math.random() < v - whole ? 1 : 0);
    }

    // ------------------------------------------------------------------ each tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        arrive(level);
        if (level == null || mc.isPaused()) {
            return;
        }
        ticks++;
        double now = ScriptClock.now(level);
        STORMS.values().removeIf(s -> s.storm.isGone(now));
        STORMS.values().forEach(s -> s.tick(level));
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        double over = 0.0;
        double within = 0.0;
        double stir = 0.0;
        Seen nearest = null;
        for (Seen s : STORMS.values()) {
            double o = s.over(eye, now);
            if (o >= over) {
                over = o;
                nearest = s;
                stir = s.storm.stir(now);
            }
            within = Math.max(within, s.within(eye, now));
        }
        coverO = cover;
        cover = Mth.clamp((float) over, cover - COMES_OVER, cover + COMES_OVER);
        insideO = inside;
        inside = Mth.clamp((float) within, inside - 0.08F, inside + 0.08F);
        if (eye.distanceToSqr(lastEye) > GOES_THERE * GOES_THERE) {
            coverO = cover = (float) over;      // (teleported, or just come: no coming out from under a storm that isn't there)
            insideO = inside = (float) within;
        }
        StormAtmosphere.tick(eye, now, eye.distanceToSqr(lastEye) > GOES_THERE * GOES_THERE);
        lastEye = eye;
        if (nearest != null) {
            sounds(mc, level, nearest, eye, stir);
        }
        if (cover > 0.25F && ClientConfig.STORM_WIND.get() && eye.y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(eye.x), Mth.floor(eye.z)) + 60.0) {
            gusts(level, eye, cover * (1.0 + stir));
        }
    }

    /** Its wind about whoever's under it, the rumble of it overhead, and now and then thunder somewhere up in it. */
    private static void sounds(Minecraft mc, ClientLevel level, Seen s, Vec3 eye, double stir) {
        if (ClientConfig.STORM_WIND.get()) {
            if (cover > 0.02F && (wind == null || wind.isStopped())) {
                wind = new Loop(ModSounds.STORM_WIND.get(), false);
                mc.getSoundManager().play(wind);
            }
            if (cover > 0.02F && (rumble == null || rumble.isStopped())) {
                rumble = new Loop(ModSounds.STORM_AMBIENCE.get(), true);
                mc.getSoundManager().play(rumble);
            }
        }
        if (cover > 0.15F && --thunderIn <= 0) {
            RandomSource r = level.random;
            thunderIn = (int) ((stir > 0.2 ? 50 : 160) + r.nextInt(stir > 0.2 ? 60 : 260));
            if (ClientConfig.STORM_THUNDER.get()) {
                double a = r.nextDouble() * Mth.TWO_PI;
                double far = 90.0 + r.nextDouble() * s.storm.radius * 0.6;
                play(ModSounds.STORM_THUNDER.get(), new Vec3(eye.x + Math.cos(a) * far, s.base + 20.0, eye.z + Math.sin(a) * far),
                        24.0F * cover, 0.45F + r.nextFloat() * 0.2F, 0);
            }
        }
    }

    /** Dust and grit blown along low over the ground round whoever's there, all one way. */
    private static void gusts(ClientLevel level, Vec3 eye, double how) {
        RandomSource r = level.random;
        double way = ticks * 0.0011;
        for (int i = 0, n = count(2, Math.min(1.4, how)); i < n; i++) {
            double x = eye.x + (r.nextDouble() - 0.5) * 56.0 - Math.cos(way) * 12.0;
            double z = eye.z + (r.nextDouble() - 0.5) * 56.0 - Math.sin(way) * 12.0;
            double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (Math.abs(y - eye.y) > 24.0 || !level.getFluidState(net.minecraft.core.BlockPos.containing(x, y - 1.0, z)).isEmpty()) {
                continue;
            }
            double speed = 0.5 + r.nextDouble() * 0.5;
            Fx.of(ModParticles.SMOKE).at(x, y + 0.3 + r.nextDouble() * 2.2, z).velocity(Math.cos(way) * speed, 0.01, Math.sin(way) * speed)
                    .life(24 + r.nextInt(20)).size(0.5F, 1.9F).friction(0.99F).soft().clearOfCamera(5.0F)
                    .colors(0.0F, 0x00807868, 0.3F, 0x48807868, 1.0F, 0x00807868).spawn();
            // (leaves torn off the trees, and bits of what grows there, along with it)
            net.minecraft.core.BlockPos top = net.minecraft.core.BlockPos.containing(x, y - 1.0, z);
            var on = level.getBlockState(top);
            if (!on.is(net.minecraft.tags.BlockTags.LEAVES)) {
                on = level.getBlockState(top.above());
            }
            if (r.nextInt(2) == 0 && !on.isAir() && on.getFluidState().isEmpty()) {
                level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, on),
                        x, y + 0.6, z, Math.cos(way) * speed * 3.0, 0.5, Math.sin(way) * speed * 3.0);
            }
        }
    }

    /** One of its bolts, while he's up in its cloud: the cloud behind him lit for an instant, and he's black against it. */
    private static void silhouette(ClientLevel level, Vec3 eye) {
        if (ClientConfig.NO_FLASHING.get() || !ClientConfig.STORM_INNER_LIGHTNING.get()) {
            return;
        }
        for (var entity : level.entitiesForRendering()) {
            if (entity instanceof com.npjt25.godzillaminusone.entity.KingGhidorahEntity him) {
                Vec3 chest = him.position().add(0.0, 34.0, 0.0);
                if (hides(chest) > 0.25F) {
                    Vec3 behind = chest.add(chest.subtract(eye).normalize().scale(46.0));
                    int least = ClientConfig.REDUCED_FLASHES.get() ? 0x40 : 0xB0;
                    Fx.of(ModParticles.GLOW).at(behind).life(9).size(150.0F, 120.0F).additive()
                            .colors(0.0F, least << 24 | 0xFFE9B0, 0.4F, least / 2 << 24 | 0xFFC460, 1.0F, 0x00FF9A30).spawn();
                }
            }
        }
    }

    /** A loop of it, as loud as it's over whoever's listening; let go once it's faded out, never cut. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final boolean low;
        private float level;

        Loop(SoundEvent sound, boolean low) {
            super(sound, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            this.low = low;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = low ? 0.55F : 0.8F;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) {
                stop();
                return;
            }
            float stir = 0.0F;
            for (Seen s : STORMS.values()) {
                stir = Math.max(stir, (float) s.storm.stir(ScriptClock.now(level)));
            }
            float wanted = ClientConfig.STORM_WIND.get() ? cover * (this.low ? 0.34F : 0.42F) * (1.0F + 0.6F * stir) : 0.0F;
            this.level += Mth.clamp(wanted - this.level, -0.012F, 0.012F);
            if (this.level <= 0.002F && wanted <= 0.002F && cover <= 0.01F) {
                stop();
                return;
            }
            this.volume = this.level;
            this.pitch = (this.low ? 0.55F : 0.78F) + 0.1F * stir + (this.low ? 0.0F : 0.06F * Mth.sin(ticks * 0.013F));
        }
    }

    // ------------------------------------------------------------------ the air

    /** {@code color} as it is under one: gone over to the storm's own slate, as light as the time of day has it. */
    public static Vec3 slate(Vec3 color, float f, float how, ClientLevel level, float partialTick) {
        float light = bright(level, partialTick) * how;
        return color.lerp(HAZE.scale(light), f);
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        float pt = (float) event.getPartialTick();
        float c = ClientConfig.STORM_FOG.get() ? cover(pt) : 0.0F;
        float deep = inside(pt);
        if (c <= 0.0F && deep <= 0.0F || event.getType() != net.minecraft.world.level.material.FogType.NONE
                || event.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        // (receiveCanceled: black rain's, if there's any of that, is nearer still)
        // (hardly nearer than the game's own begins: he's to be seen all the way across a village, not as a ghost in the haze)
        float far = Mth.lerp(c, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 400.0F));
        float near = Mth.lerp(c, event.getNearPlaneDistance(), Math.min(event.getNearPlaneDistance(), far * 0.88F));
        event.setNearPlaneDistance(Mth.lerp(deep, near, Math.min(near, 2.0F)));
        event.setFarPlaneDistance(Mth.lerp(deep, far, Math.min(far, 52.0F)));
        event.setCanceled(true);        // (or it isn't taken)
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        STORMS.clear();
        debug = List.of();
        cover = coverO = inside = insideO = 0.0F;
        StormAtmosphere.clear();
        wind = rumble = null;
    }

    /** /godzilla ghidorah debug: what his storm and he are at, at the top left. */
    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Overlay {
        @SubscribeEvent
        public static void register(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("king_ghidorah_storm", (gui, graphics, partialTick, width, height) -> {
                Minecraft mc = Minecraft.getInstance();
                if (debug.isEmpty() || mc.options.hideGui || mc.options.renderDebug) {
                    return;
                }
                int wide = 0;
                for (String line : debug) {
                    wide = Math.max(wide, mc.font.width(line));
                }
                graphics.fill(4, 4, 12 + wide, 10 + debug.size() * 10, 0x90101418);
                for (int i = 0; i < debug.size(); i++) {
                    graphics.drawString(mc.font, debug.get(i), 8, 8 + i * 10, i == 0 ? 0xFFD060 : 0xE0E8F0, false);
                }
            });
        }

        private Overlay() {
        }
    }

    private StormClient() {
    }
}
