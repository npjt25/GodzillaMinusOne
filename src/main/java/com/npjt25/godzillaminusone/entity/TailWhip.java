package com.npjt25.godzillaminusone.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.CameraPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Godzilla's tail whip (Minus One's and Minus Zero's): his whole body turning to sweep his tail round, to his left or to
 * his right. Since 0.2.0 it's the Godzilla -0.0 add-on's tail swipe (GojiDraw and Wan Mine) on his own model
 * (animation.gojira.tail_whip_left / _right, tools/retarget_bedrock.py): his weight shifted and his tail drawn back,
 * then a whole turn round on the foot he pivots on from 1.5 s to 4.5 s, his tail swung round with him at knee height,
 * then his recovery. His whip of 0.1.0 (a sweep of 110-150 degrees, tools/make_tail_whip.py) is the config's legacy one.
 * His own turn through it is the entity's yaw, about the foot he pivots on: the server turns him through it
 * ({@link #tick}), every client draws him turned the same from the same clock (GodzillaEntity#tailWhipYaw), so a player
 * who comes along halfway through sees him halfway through it.
 *
 * <p>Where his tail is, tick by tick, comes from the same tool that made the animation ({@link Path}: its joints, and
 * how thick it is along its length), so what it breaks and whom it hits is where it's drawn: each tick, the space each
 * segment of it swept through since the last (capsules between where it was and where it is, in as many steps as it
 * takes for nothing to slip through between them). What's under it as it goes round over them, as near as the
 * downwash (Config tailWhipDownwash), is hit too; blocks break only where the tail itself goes. Each thing it hits, it
 * hits once a whip; blocks go as it gets to them (what Godzilla's blows break, by the usual rules: mobGriefing,
 * godzilla.breaksBlocks, protected blocks).
 */
public final class TailWhip {
    /**
     * Ticks before its clock starts: GeckoLib blending him from where he was into its first frame (the main
     * controller's transition), so its preparation plays from its start.
     */
    public static final int LEAD_IN = GodzillaEntity.ANIM_TRANSITION;
    /**
     * How long his tail whip takes (ticks): its duration in the config (Minus Zero's or Minus One's), played tailWhipSpeed
     * times as fast (1.5 by default), Minus Zero's godzillaMinusZeroTailAttackSpeed times as fast again (1.5). Everything in
     * it keeps pace: its animation, blows, sounds and shaking.
     */
    public static int ticks(boolean minusZero) {
        int base = minusZero ? Config.TAIL_WHIP_MINUS_ZERO_TICKS.get() : Config.TAIL_WHIP_MINUS_ONE_TICKS.get();
        return Math.max(15, (int) Math.round(base / (Config.TAIL_WHIP_SPEED.get() * (minusZero ? Config.MINUS_ZERO_TAIL_SPEED.get() : 1.0))));
    }

    /** How long a part of one of Minus Zero's other tail attacks takes, at the speed his go (godzillaMinusZeroTailAttackSpeed). */
    public static int minusZeroTicks(int ticks) {
        return Math.max(1, (int) Math.round(ticks / Config.MINUS_ZERO_TAIL_SPEED.get()));
    }

    /** Its joints: each of his six tail bones' pivots, then the tip. */
    public static final int JOINTS = 7;
    /** His tail's blow, as many times his attack damage (his old spin's: GodzillaEntity's SPIN). */
    public static final float DAMAGE_SHARE = 0.4F;
    /** At most this many blocks a tick (anything left where the tail has gone stays). */
    private static final int MAX_BLOCKS = 3000;
    /** Of them, this many thrown off as falling blocks (debris, along the tail's way), times the particle density... */
    private static final int THROWN = 10;
    /** ...and this many broken Minecraft's way (its break particles and sound); the rest just go. */
    private static final int BROKEN = 36;
    /** How far (blocks) his tail's dust and debris are sent to players. */
    private static final double PARTICLE_RANGE = 160.0;

    // ------------------------------------------------------------------ the path (both sides)

    /** One whip (a model, a side): where his tail is, each tick of it, from tools/make_tail_whip.py. */
    public static final class Path {
        /** Its length on its own clock (ticks, 20 a second). */
        public final int ticks;
        public final double seconds;
        /** Where each phase ends (seconds): preparation, windup, acceleration, sweep, recovery. */
        private final double[] phases;
        /** His turn (degrees, clockwise) at each tick. */
        private final float[] turn;
        /** The foot he pivots on: blocks to his right, up, ahead (Minus One's size). */
        private final double[] pivot;
        /** Each tail segment's half-thickness (blocks, Minus One's size). */
        private final double[] radius;
        /** At each tick, its joints: right, up, ahead of him, blocks (Minus One's size), 3 numbers each. */
        private final float[][] joints;

        private Path(JsonObject o) {
            this.ticks = o.get("ticks").getAsInt();
            this.seconds = o.get("seconds").getAsDouble();
            this.phases = doubles(o.getAsJsonArray("phases"));
            this.pivot = doubles(o.getAsJsonArray("pivot"));
            this.radius = doubles(o.getAsJsonArray("radius"));
            JsonArray t = o.getAsJsonArray("turn");
            this.turn = new float[t.size()];
            for (int i = 0; i < this.turn.length; i++) {
                this.turn[i] = t.get(i).getAsFloat();
            }
            JsonArray frames = o.getAsJsonArray("joints");
            this.joints = new float[frames.size()][JOINTS * 3];
            for (int f = 0; f < frames.size(); f++) {
                JsonArray js = frames.get(f).getAsJsonArray();
                for (int j = 0; j < JOINTS; j++) {
                    JsonArray p = js.get(j).getAsJsonArray();
                    for (int c = 0; c < 3; c++) {
                        this.joints[f][j * 3 + c] = p.get(c).getAsFloat();
                    }
                }
            }
        }

        private static double[] doubles(JsonArray a) {
            double[] out = new double[a.size()];
            for (int i = 0; i < out.length; i++) {
                out[i] = a.get(i).getAsDouble();
            }
            return out;
        }

        /** Where phase {@code i} (0 preparation ... 4 recovery) ends, seconds into it. */
        public double phaseEnd(int i) {
            return this.phases[i];
        }

        /** His turn {@code tick} ticks in (its own clock; between ticks too), degrees clockwise. */
        public float turn(double tick) {
            double t = Mth.clamp(tick, 0.0, this.ticks);
            int i = Math.min((int) t, this.turn.length - 2);
            return (float) Mth.lerp(t - i, this.turn[i], this.turn[i + 1]);
        }

        /** Its joint {@code j}, {@code tick} ticks in: {right, up, ahead}, blocks, at Minus One's size. */
        public double[] joint(double tick, int j) {
            double t = Mth.clamp(tick, 0.0, this.ticks);
            int i = Math.min((int) t, this.joints.length - 2);
            double f = t - i;
            float[] a = this.joints[i];
            float[] b = this.joints[i + 1];
            return new double[] {Mth.lerp(f, a[j * 3], b[j * 3]), Mth.lerp(f, a[j * 3 + 1], b[j * 3 + 1]), Mth.lerp(f, a[j * 3 + 2], b[j * 3 + 2])};
        }

        /** Segment {@code i}'s (0 at his hips, 5 at the tip) half-thickness, blocks, at Minus One's size. */
        public double radius(int i) {
            return this.radius[i];
        }

        /** The foot he pivots on: {right, up, ahead} of him, blocks, at Minus One's size. */
        public double[] pivot() {
            return this.pivot;
        }
    }

    private static final Map<String, Path> PATHS = new ConcurrentHashMap<>();

    /**
     * Minus One's ({@code minusZero} false) or Minus Zero's whip to his left or to his right: the Godzilla -0.0 add-on's
     * tail swipe on his own model (tools/retarget_bedrock.py), or ({@code legacy}) his tail whip of 0.1.0
     * (tools/make_tail_whip.py).
     */
    public static Path path(boolean minusZero, boolean left, boolean legacy) {
        return PATHS.computeIfAbsent((minusZero ? "godzilla_minus_zero" : "godzilla") + (legacy ? "_legacy" : "") + (left ? "_left" : "_right"),
                TailWhip::load);
    }

    /** The add-on's tail swipe (the default). */
    public static Path path(boolean minusZero, boolean left) {
        return path(minusZero, left, false);
    }

    private static Path load(String name) {
        String file = "/assets/" + GodzillaMinusOne.MODID + "/tail_whip/" + name + ".json";
        try (InputStream in = TailWhip.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("missing " + file);
            }
            return new Path(JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** His forward and right at {@code yaw}. */
    static Vec3 forward(float yaw) {
        return Vec3.directionFromRotation(0.0F, yaw);
    }

    /**
     * Where he stands ({@code y} his height) turned to {@code yaw}, with the foot he pivots on ({@code pivot}, at
     * {@code scale}) where it was planted ({@code planted}).
     */
    public static Vec3 origin(Vec3 planted, double[] pivot, float yaw, double scale, double y) {
        Vec3 fwd = forward(yaw);
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        return new Vec3(planted.x - right.x * pivot[0] * scale - fwd.x * pivot[2] * scale, y,
                planted.z - right.z * pivot[0] * scale - fwd.z * pivot[2] * scale);
    }

    /** A point {right, up, ahead} (at Minus One's size) on him, standing at {@code at} turned to {@code yaw}. */
    public static Vec3 world(Vec3 at, float yaw, double scale, double[] local) {
        Vec3 fwd = forward(yaw);
        return new Vec3(at.x + (-fwd.z * local[0] + fwd.x * local[2]) * scale, at.y + local[1] * scale,
                at.z + (fwd.x * local[0] + fwd.z * local[2]) * scale);
    }

    // ------------------------------------------------------------------ one under way (server side)

    final GodzillaEntity godzilla;
    final Path path;
    final boolean left;
    /**
     * Minus Zero's tail strike (the plate at the tip of his tail lit first): its blows GodzillaEntity.TAIL_STRIKE_POWER
     * times as hard, whatever else it hits destroyed (as the strike's: GodzillaEntity.strikeAround), every block it goes
     * through broken (not only what's built), and King Ghidorah's left head cut off.
     */
    final boolean strike;
    /** Its length here (ticks: the config's), its own clock run that much faster or slower. */
    final int duration;
    final float yaw0;
    /** Where the foot he pivots on is planted. */
    final Vec3 planted;
    /** The game time its clock starts (after {@link #LEAD_IN}). */
    final long start;
    /** Where its joints were last tick (null till it's started). */
    private Vec3[] last;
    private double lastSeconds = -1.0;
    private final IntOpenHashSet struck = new IntOpenHashSet();
    private int blocksBroken;
    private long lastShake = Long.MIN_VALUE;
    private long lastImpact = Long.MIN_VALUE;

    TailWhip(GodzillaEntity godzilla, boolean left, boolean legacy, int duration, long now) {
        this(godzilla, left, legacy, duration, now, false);
    }

    TailWhip(GodzillaEntity godzilla, boolean left, boolean legacy, int duration, long now, boolean strike) {
        this.godzilla = godzilla;
        this.left = left;
        this.strike = strike;
        this.path = path(godzilla instanceof GodzillaMinusZeroEntity, left, legacy);
        this.duration = Math.max(1, duration);
        this.yaw0 = godzilla.yBodyRot;
        double[] pivot = this.path.pivot();
        this.planted = world(godzilla.position(), this.yaw0, godzilla.bodyScale(), pivot);
        this.start = now + LEAD_IN;
    }

    /** Its own clock (the table's ticks), {@code elapsed} ticks (the game's) after it started. */
    double clock(double elapsed) {
        return Mth.clamp(elapsed * this.path.ticks / (double) this.duration, 0.0, this.path.ticks);
    }

    /** How many entities it's hit this time (for the game tests). */
    public int struckCount() {
        return this.struck.size();
    }

    /** How many blocks it's broken so far (for the game tests). */
    public int blocksBroken() {
        return this.blocksBroken;
    }

    /** Whether it's hit {@code entity} yet. */
    public boolean hasStruck(Entity entity) {
        return this.struck.contains(entity.getId());
    }

    /** Where its joints are now (world). */
    Vec3[] joints(double clock, Vec3 at, float yaw) {
        Vec3[] out = new Vec3[JOINTS];
        double s = this.godzilla.bodyScale();
        for (int j = 0; j < JOINTS; j++) {
            out[j] = world(at, yaw, s, this.path.joint(clock, j));
        }
        return out;
    }

    /** A tick of it: him turned and placed, the tail's blows, its sounds and dust. False once it's over. */
    boolean tick(ServerLevel level) {
        long now = level.getGameTime();
        double elapsed = now - this.start;
        double clock = clock(Math.max(0.0, elapsed));
        float yaw = this.yaw0 + this.path.turn(clock);
        double s = this.godzilla.bodyScale();
        Vec3 at = origin(this.planted, this.path.pivot(), yaw, s, this.godzilla.getY());
        this.godzilla.placeForTailWhip(at, yaw);
        if (elapsed < 0.0) {
            return true;
        }
        Vec3[] joints = joints(clock, at, yaw);
        double seconds = clock / this.path.ticks * this.path.seconds;
        double p0 = this.path.phaseEnd(0);
        double p1 = this.path.phaseEnd(1);
        double p2 = this.path.phaseEnd(2);
        double p3 = this.path.phaseEnd(3);
        double p4 = this.path.phaseEnd(4);
        // its blows: from as it starts to come round, through the sweep, into the follow-through while it's still fast
        if (this.last != null && seconds > p1 && seconds <= p3 + 0.35 * (p4 - p3)) {
            sweep(level, this.last, joints, now);
        }
        effects(level, joints, at, yaw, seconds, now, p0, p1, p2, p3, p4);
        this.last = joints;
        this.lastSeconds = seconds;
        return elapsed < this.duration;
    }

    // ------------------------------------------------------------------ its blows

    private record Hit(BlockPos pos, BlockState state, Vec3 push) {
    }

    /** The tail through the space between where it was ({@code from}) and where it is ({@code to}). */
    private void sweep(ServerLevel level, Vec3[] from, Vec3[] to, long now) {
        if (this.godzilla.isHarmless()) {
            return; // (a preview: his tail goes round through nothing)
        }
        double s = this.godzilla.bodyScale();
        double moved = 0.0;
        double reach = 0.0;
        for (int j = 0; j < JOINTS; j++) {
            moved = Math.max(moved, from[j].distanceTo(to[j]));
        }
        for (int i = 0; i < JOINTS - 1; i++) {
            reach = Math.max(reach, this.path.radius(i) * s);
        }
        double thinnest = this.path.radius(JOINTS - 2) * 0.6 * s;
        // (steps between where it was and where it is: none further apart than its thinnest, so nothing slips through)
        int steps = Mth.clamp(Mth.ceil(moved / Math.max(0.75, thinnest)), 1, 16);
        AABB all = new AABB(to[0], to[0]);
        for (int j = 0; j < JOINTS; j++) {
            all = all.minmax(new AABB(from[j], to[j]));
        }
        all = all.inflate(reach + 1.0);
        double downwash = Config.TAIL_WHIP_DOWNWASH.get() * s;
        all = all.expandTowards(0.0, -downwash, 0.0);
        for (TakaoEntity ship : TakaoDecks.ships(level)) {
            Vec3 at = this.struck.contains(ship.getId()) ? null : TakaoDecks.swept(ship, from, to, reach, downwash);
            if (at != null) {
                this.struck.add(ship.getId());
                ship.struck(level, at, this.godzilla.warship.harder(WarshipFight.TAIL * (this.strike ? 1.5F : 1.0F)), this.godzilla);
            }
        }
        List<Entity> near = level.getEntities(this.godzilla, all, e -> e.isAlive() && !e.isSpectator() && !(e instanceof GodzillaEntity) && !(e instanceof TakaoEntity)
                && !this.struck.contains(e.getId()) && !this.godzilla.hasPassenger(e) && e != this.godzilla.getVehicle());
        boolean breaks = Config.TAIL_WHIP_BLOCK_DESTRUCTION.get() && this.godzilla.meleeBreaks(level);
        List<Hit> hits = breaks ? new ArrayList<>() : List.of();
        LongOpenHashSet seen = new LongOpenHashSet();
        Long2BooleanOpenHashMap loaded = new Long2BooleanOpenHashMap();
        int floorY = Mth.floor(this.godzilla.getY());
        for (int k = 1; k <= steps; k++) {
            double f = k / (double) steps;
            for (int i = 0; i < JOINTS - 1; i++) {
                Vec3 a = from[i].lerp(to[i], f);
                Vec3 b = from[i + 1].lerp(to[i + 1], f);
                // (the last segment tapers to its tip)
                double r = (i == JOINTS - 2 ? this.path.radius(i) * 0.8 : this.path.radius(i)) * s;
                Vec3 motion = to[i + 1].subtract(from[i + 1]);
                for (Entity e : near) {
                    // (what's under it as it goes round over them, as near as the downwash: hit too)
                    if (!this.struck.contains(e.getId()) && touches(a, b, r, e.getBoundingBox().expandTowards(0.0, downwash, 0.0))) {
                        strike(level, e, motion, i);
                    }
                }
                if (breaks && hits.size() < MAX_BLOCKS) {
                    collect(level, a, b, r, motion, floorY, seen, loaded, hits);
                }
            }
        }
        if (!hits.isEmpty()) {
            breakAll(level, hits, now);
        }
    }

    /** Whether the capsule from {@code a} to {@code b} ({@code r} thick) touches {@code box}. */
    static boolean touches(Vec3 a, Vec3 b, double r, AABB box) {
        double length = a.distanceTo(b);
        int n = Math.max(1, Mth.ceil(length / Math.max(0.4, r * 0.5)));
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n;
            double x = a.x + (b.x - a.x) * t;
            double y = a.y + (b.y - a.y) * t;
            double z = a.z + (b.z - a.z) * t;
            double dx = Math.max(Math.max(box.minX - x, 0.0), x - box.maxX);
            double dy = Math.max(Math.max(box.minY - y, 0.0), y - box.maxY);
            double dz = Math.max(Math.max(box.minZ - z, 0.0), z - box.maxZ);
            if (dx * dx + dy * dy + dz * dz <= r * r) {
                return true;
            }
        }
        return false;
    }

    /** The blocks it breaks inside the capsule from {@code a} to {@code b}: what Godzilla's blows break, by the usual rules. */
    private void collect(ServerLevel level, Vec3 a, Vec3 b, double r, Vec3 motion, int floorY, LongOpenHashSet seen,
                         Long2BooleanOpenHashMap loaded, List<Hit> hits) {
        int x0 = Mth.floor(Math.min(a.x, b.x) - r);
        int x1 = Mth.floor(Math.max(a.x, b.x) + r);
        int y0 = Math.max(floorY, Mth.floor(Math.min(a.y, b.y) - r));
        int y1 = Mth.floor(Math.max(a.y, b.y) + r);
        int z0 = Mth.floor(Math.min(a.z, b.z) - r);
        int z1 = Mth.floor(Math.max(a.z, b.z) + r);
        double reach = (r + 0.35) * (r + 0.35);
        Vec3 ab = b.subtract(a);
        double abLength = Math.max(ab.lengthSqr(), 1.0E-6);
        // (debris flung along the tail's way, faster where it's faster: the tip)
        Vec3 flat = new Vec3(motion.x, 0.0, motion.z);
        double speed = flat.length();
        Vec3 push = speed > 1.0E-4 ? flat.scale(Math.min(1.6, 0.25 + 0.12 * speed) / speed).add(0.0, 0.35, 0.0) : new Vec3(0.0, 0.4, 0.0);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                long chunk = ChunkPos.asLong(x >> 4, z >> 4);
                boolean ok;
                if (loaded.containsKey(chunk)) {
                    ok = loaded.get(chunk);
                } else {
                    ok = level.hasChunk(x >> 4, z >> 4);
                    loaded.put(chunk, ok);
                }
                if (!ok) {
                    continue; // (not loaded: it isn't loaded on its account)
                }
                for (int y = y0; y <= y1; y++) {
                    double px = x + 0.5 - a.x;
                    double py = y + 0.5 - a.y;
                    double pz = z + 0.5 - a.z;
                    double t = Mth.clamp((px * ab.x + py * ab.y + pz * ab.z) / abLength, 0.0, 1.0);
                    double dx = px - ab.x * t;
                    double dy = py - ab.y * t;
                    double dz = pz - ab.z * t;
                    if (dx * dx + dy * dy + dz * dz > reach) {
                        continue;       // (not reached here: it may be yet, further on in this tick's sweep)
                    }
                    if (!seen.add(BlockPos.asLong(x, y, z))) {
                        continue;
                    }
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    // (the strike: whatever's there, built or not; liquids aside)
                    boolean breaks = this.strike ? state.getFluidState().isEmpty() : Destruction.godzillaBreaks(state);
                    if (state.isAir() || !breaks || !Destruction.canBreak(level, pos, state, this.godzilla)) {
                        continue;
                    }
                    hits.add(new Hit(pos.immutable(), state, push));
                    if (hits.size() >= MAX_BLOCKS) {
                        return;
                    }
                }
            }
        }
    }

    /**
     * Breaks what it hit this tick: the first few thrown off along its way as debris (falling blocks that land as
     * rubble), the next broken Minecraft's way (its particles and sound), the rest gone without a sound each; then one
     * sound for each kind it went through (glass, wood, stone), and a heavy crash if it took a lot at once.
     */
    private void breakAll(ServerLevel level, List<Hit> hits, long now) {
        boolean debris = Config.TAIL_WHIP_DEBRIS.get();
        int thrown = debris ? (int) Math.round(THROWN * Config.TAIL_WHIP_PARTICLE_DENSITY.get()) : 0;
        int toppled = 0;
        int index = 0;
        int glass = 0;
        int wood = 0;
        int stone = 0;
        double cx = 0.0;
        double cy = 0.0;
        double cz = 0.0;
        BlockState sample = null;
        for (Hit hit : hits) {
            BlockState state = level.getBlockState(hit.pos());
            if (state != hit.state()) {
                continue; // (gone already, or changed)
            }
            if (toppled < thrown && Destruction.topple(level, hit.pos(), state, hit.push(), true)) {
                toppled++;
            } else if (index < BROKEN) {
                level.destroyBlock(hit.pos(), false, this.godzilla);
            } else {
                level.setBlock(hit.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            index++;
            if (Destruction.isGlass(state)) {
                glass++;
            } else if (state.getSoundType() == SoundType.WOOD || state.getSoundType() == SoundType.BAMBOO_WOOD
                    || state.getSoundType() == SoundType.CHERRY_WOOD || state.getSoundType() == SoundType.NETHER_WOOD) {
                wood++;
            } else {
                stone++;
                sample = state;
            }
            cx += hit.pos().getX() + 0.5;
            cy += hit.pos().getY() + 0.5;
            cz += hit.pos().getZ() + 0.5;
        }
        if (index == 0) {
            return;
        }
        this.blocksBroken += index;
        Vec3 middle = new Vec3(cx / index, cy / index, cz / index);
        float volume = (float) (Config.TAIL_WHIP_SOUND_VOLUME.get() * this.godzilla.bodyScale());
        if (volume > 0.0F) {
            // (one each, however many: not hundreds of break sounds at once)
            if (glass > 0) {
                sound(level, middle, SoundEvents.GLASS_BREAK, volume * Math.min(4.0F, 1.5F + glass / 12.0F), 0.8F);
            }
            if (wood > 0) {
                sound(level, middle, SoundEvents.WOOD_BREAK, volume * Math.min(4.0F, 1.5F + wood / 12.0F), 0.6F);
            }
            if (stone > 0) {
                SoundEvent crumble = sample != null ? sample.getSoundType().getBreakSound() : SoundEvents.STONE_BREAK;
                sound(level, middle, crumble, volume * Math.min(4.0F, 1.5F + stone / 12.0F), 0.55F);
            }
            if (index >= 12 && now - this.lastImpact >= 6) {
                this.lastImpact = now;
                sound(level, middle, SoundEvents.GENERIC_EXPLODE, volume * Math.min(3.0F, 1.0F + index / 40.0F), 0.5F);
            }
        }
        if (debris) {
            // (dust where it smashed through, the blocks' own)
            BlockState dust = sample != null ? sample : hits.get(0).state();
            particles(level, new BlockParticleOption(ParticleTypes.BLOCK, dust), middle, Math.min(60, 8 + index / 4), 2.5, 0.25);
            particles(level, ParticleTypes.POOF, middle, Math.min(16, 2 + index / 20), 2.0, 0.08);
        }
        // the heaviest shaking where it smashes through, near enough to feel it
        shake(level, new Vec3[] {middle}, 1.3F, now, true);
    }

    /** It hits {@code e}: once a whip, flung along the tail's way (harder from further out along it). */
    private void strike(ServerLevel level, Entity e, Vec3 motion, int segment) {
        this.struck.add(e.getId());
        DamageSource source = this.godzilla.damageSources().mobAttack(this.godzilla);
        if (e instanceof ShinseiMaruEntity boat) {
            boat.hurt(source, 1000.0F);
            return;
        }
        if (e instanceof Boat boat) {
            boat.hurt(source, 1000.0F);
            return;
        }
        if (this.strike && (!(e instanceof LivingEntity) || e instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
            GodzillaEntity.destroyStruck(e, this.godzilla); // (the strike: whatever else it hits, gone)
            return;
        }
        if (!(e instanceof LivingEntity living) || Blasts.isPilot(living)) {
            return;
        }
        if (living instanceof KingGhidorahEntity ghidorah && (this.strike || !this.godzilla.tailStrikes())) {
            // (Minus One's tail attack cuts off King Ghidorah's left head, as his spin did; Minus Zero's tail strike too)
            ghidorah.severHead(KingGhidorahEntity.Head.LEFT, KingGhidorahEntity.HEAD_REGROW_TICKS);
        }
        float damage = (float) (this.godzilla.getAttributeValue(Attributes.ATTACK_DAMAGE) * DAMAGE_SHARE
                * Config.TAIL_WHIP_DAMAGE_MULTIPLIER.get() * (this.strike ? GodzillaEntity.TAIL_STRIKE_POWER : 1.0F));
        if (damage > 0.0F) {
            living.hurt(source, damage);
        }
        if (!Rivals.shoves(this.godzilla, living)) {
            return;
        }
        double outer = (segment + 1) / (double) (JOINTS - 1);
        Vec3 away = living.position().subtract(this.godzilla.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() > 1.0E-6 ? away.normalize() : new Vec3(1.0, 0.0, 0.0);
        Vec3 push;
        Vec3 flat = new Vec3(motion.x, 0.0, motion.z);
        if (Config.TAIL_WHIP_DIRECTIONAL_KNOCKBACK.get() && flat.lengthSqr() > 1.0E-6) {
            push = flat.normalize().scale(1.6 + 2.6 * outer).add(away.scale(0.4)).add(0.0, 0.5 + 0.4 * outer, 0.0);
        } else {
            push = away.scale(2.0).add(0.0, 0.8, 0.0);
        }
        push = push.scale(Config.TAIL_WHIP_KNOCKBACK_MULTIPLIER.get());
        living.setDeltaMovement(living.getDeltaMovement().add(push));
        living.hurtMarked = true;
    }

    // ------------------------------------------------------------------ its sounds, dust and shaking

    private void effects(ServerLevel level, Vec3[] joints, Vec3 at, float yaw, double seconds, long now,
                         double p0, double p1, double p2, double p3, double p4) {
        double s = this.godzilla.bodyScale();
        float volume = (float) (Config.TAIL_WHIP_SOUND_VOLUME.get() * s);
        Vec3 hips = joints[0];
        Vec3 planted = new Vec3(this.planted.x, this.godzilla.getY(), this.planted.z);
        Vec3 other = world(at, yaw, s, new double[] {-this.path.pivot()[0], 0.0, this.path.pivot()[2]});
        // the sounds, each at its moment in its phase
        if (volume > 0.0F) {
            if (crossed(0.05, seconds)) {
                sound(level, hips, ModSounds.GODZILLA_AMBIENT.get(), 3.0F * volume, 0.8F);         // a low growl
                sound(level, planted, ModSounds.GODZILLA_STEP.get(), 2.0F * volume, 0.85F);       // his weight shifted
            }
            if (crossed(p0, seconds)) {
                sound(level, planted, SoundEvents.GRAVEL_BREAK, 4.0F * volume, 0.5F);              // his foot grinding round
                sound(level, other, ModSounds.GODZILLA_STEP.get(), 2.0F * volume, 0.75F);
            }
            // the whip itself: its rush as the tail comes round, its crack at the height of the sweep
            double crack = p2 + 0.4 * (p3 - p2);
            // (the sound's crack 1.05 s into it, in real time: as many of the animation's seconds as it's played faster)
            if (crossed(crack - ModSounds.TAIL_WHIP_CRACK * (this.path.ticks / (double) this.duration), seconds)) {
                sound(level, joints[3], ModSounds.GODZILLA_TAIL_WHIP.get(), 12.0F * volume, 1.0F);
            }
            if (crossed(p3 + 0.15 * (p4 - p3), seconds) || crossed(p4 - 0.3 * (p4 - p3), seconds)) {
                sound(level, other, ModSounds.GODZILLA_STEP.get(), 2.5F * volume, 0.8F);          // finding his feet again
            }
        }
        boolean debris = Config.TAIL_WHIP_DEBRIS.get();
        long every = 3;
        if (debris && now % every == 0) {
            if (seconds > p0 * 0.5 && seconds < p2) {
                // dust kicked up at his feet as he shifts and twists on them
                ground(level, planted, 6, 1.5 * s);
                if (seconds > p0) {
                    ground(level, other, 4, 1.2 * s);
                }
            }
            if (seconds > p1 && seconds < p3 + 0.3 * (p4 - p3)) {
                // the air it shoves along, and the ground it skims raising dust, the way it's going
                for (int j = 3; j < JOINTS; j++) {
                    Vec3 p = joints[j];
                    if (p.y - this.godzilla.getY() < 4.0 * s) {
                        ground(level, new Vec3(p.x, this.godzilla.getY(), p.z), 5, 1.5 * s);
                    }
                }
                if (this.last != null) {
                    Vec3 tip = joints[JOINTS - 1];
                    Vec3 v = tip.subtract(this.last[JOINTS - 1]);
                    trail(level, tip, v);
                }
            } else if (seconds >= p3 + 0.3 * (p4 - p3) && seconds < p3 + 0.75 * (p4 - p3)) {
                // dust hanging where it went
                for (int j = 3; j < JOINTS; j += 2) {
                    particles(level, ParticleTypes.CLOUD, joints[j].add(0.0, -1.0 * s, 0.0), 2, 2.0 * s, 0.01);
                }
            }
        }
        // the shaking: felt more the nearer the tail (and his feet) and the harder it's going
        if (Config.TAIL_WHIP_CAMERA_SHAKE.get() && now - this.lastShake >= 3) {
            float strength;
            if (seconds < p0) {
                strength = 0.15F;
            } else if (seconds < p1) {
                strength = 0.3F;
            } else if (seconds < p2) {
                strength = 0.55F;
            } else if (seconds < p3) {
                strength = 1.0F;
            } else {
                strength = (float) Mth.lerp(Mth.clamp((seconds - p3) / (p4 - p3), 0.0, 1.0), 0.6, 0.1);
            }
            Vec3[] near = new Vec3[JOINTS + 2];
            System.arraycopy(joints, 0, near, 0, JOINTS);
            near[JOINTS] = planted;
            near[JOINTS + 1] = other;
            shake(level, near, strength, now, false);
        }
    }

    /** Whether its clock just went past {@code moment} (seconds) this tick. */
    private boolean crossed(double moment, double seconds) {
        return this.lastSeconds < moment && seconds >= moment;
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    /**
     * Shaking for the players near it: none 100 blocks or more from the nearest of {@code points}, a little from 75,
     * light from 50, moderate from 25, heavy from 10, its most closer than that; Minus Zero's heavier.
     */
    private void shake(ServerLevel level, Vec3[] points, float strength, long now, boolean impact) {
        if (!Config.TAIL_WHIP_CAMERA_SHAKE.get()) {
            return;
        }
        float scale = (float) (Config.TAIL_WHIP_CAMERA_SHAKE_INTENSITY.get() * (this.godzilla instanceof GodzillaMinusZeroEntity ? 1.25 : 1.0));
        if (scale <= 0.0F) {
            return;
        }
        if (!impact) {
            this.lastShake = now;
        }
        for (ServerPlayer player : level.players()) {
            double d = Double.MAX_VALUE;
            for (Vec3 p : points) {
                d = Math.min(d, player.position().distanceTo(p));
            }
            float band = shakeAt(d);
            if (band > 0.0F) {
                ModNetwork.send(player, CameraPacket.shake(strength * band * scale, impact ? 0.5F : 0.35F));
            }
        }
    }

    /** How much of the shaking is felt {@code d} blocks from the tail. */
    static float shakeAt(double d) {
        if (d >= 100.0) {
            return 0.0F;
        } else if (d >= 75.0) {
            return (float) Mth.lerp((d - 75.0) / 25.0, 0.12, 0.03);
        } else if (d >= 50.0) {
            return (float) Mth.lerp((d - 50.0) / 25.0, 0.3, 0.12);
        } else if (d >= 25.0) {
            return (float) Mth.lerp((d - 25.0) / 25.0, 0.6, 0.3);
        } else if (d >= 10.0) {
            return (float) Mth.lerp((d - 10.0) / 15.0, 1.0, 0.6);
        }
        return 1.0F;
    }

    /** Dust of the ground under {@code at}. */
    private void ground(ServerLevel level, Vec3 at, int count, double spread) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.5, at.z);
        if (!level.hasChunkAt(below)) {
            return;
        }
        BlockState ground = level.getBlockState(below);
        if (ground.isAir() || !ground.getFluidState().isEmpty()) {
            return;
        }
        particles(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0.0, 0.3, 0.0), count, spread, 0.15);
    }

    /** Air shoved along behind the tip, the way it's going. */
    private void trail(ServerLevel level, Vec3 tip, Vec3 motion) {
        double speed = motion.length();
        if (speed < 0.3) {
            return;
        }
        Vec3 dir = motion.scale(1.0 / speed);
        int count = (int) Math.round(3 * Config.TAIL_WHIP_PARTICLE_DENSITY.get());
        for (ServerPlayer player : level.players()) {
            double d = player.position().distanceTo(tip);
            if (d > PARTICLE_RANGE) {
                continue;
            }
            int n = (int) Math.round(count * falloff(d));
            for (int i = 0; i < n; i++) {
                Vec3 p = tip.subtract(dir.scale(i * speed / Math.max(1, n)));
                // (count 0: one particle, sent off along dir at the given speed)
                level.sendParticles(player, ParticleTypes.POOF, true, p.x, p.y, p.z, 0, dir.x, dir.y * 0.2 + 0.05, dir.z,
                        Math.min(0.8, 0.15 + speed * 0.05));
            }
        }
    }

    /** {@code count} particles round {@code at}, fewer the further off a player is (and none past PARTICLE_RANGE). */
    private void particles(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double spread, double speed) {
        double density = Config.TAIL_WHIP_PARTICLE_DENSITY.get();
        if (density <= 0.0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            double d = player.position().distanceTo(at);
            if (d > PARTICLE_RANGE) {
                continue;
            }
            int n = (int) Math.round(count * density * falloff(d));
            if (n > 0) {
                level.sendParticles(player, particle, true, at.x, at.y, at.z, n, spread, spread * 0.4, spread, speed);
            }
        }
    }

    /** All of them up close, a quarter at PARTICLE_RANGE. */
    private static double falloff(double d) {
        return d <= 32.0 ? 1.0 : Mth.lerp((d - 32.0) / (PARTICLE_RANGE - 32.0), 1.0, 0.25);
    }
}
