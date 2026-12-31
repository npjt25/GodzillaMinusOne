package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What Ghidorah's body does to what it meets, each part of it where it's drawn (WyvernPose): its feet crush what they come
 * down on and push aside what's next to them; its legs, chest, neck, claws and tail break what's built where they go, its
 * wings only what's brittle; and what's round where it lands is smashed outward over some ticks. (The server's.)
 */
final class GhidorahBody {
    /** What gives way to a part of it. */
    private enum Gives { ALL, NOT_METAL, BRITTLE }

    private record Limb(String from, String to, double thick, Gives gives) {
    }

    private static final List<Limb> LIMBS = new ArrayList<>();
    /** (the first of its tail's, in LIMBS: what's near the ground there is swept along) */
    private static final int TAIL;
    private static final int CHEST;

    static {
        for (String s : new String[] {"_r", "_l"}) {
            LIMBS.add(new Limb("hip" + s, "knee" + s, 3.8, Gives.ALL));
            LIMBS.add(new Limb("knee" + s, "ankle" + s, 3.2, Gives.ALL));
            LIMBS.add(new Limb("ankle" + s, "sole" + s, 2.8, Gives.ALL));
            LIMBS.add(new Limb("shoulder" + s, "elbow" + s, 2.6, Gives.NOT_METAL));
            LIMBS.add(new Limb("elbow" + s, "hand" + s, 2.0, Gives.NOT_METAL));
            LIMBS.add(new Limb("hand" + s, "claw" + s, 1.8, Gives.NOT_METAL));
            LIMBS.add(new Limb("hand" + s, "tip1" + s, 1.2, Gives.BRITTLE));
            LIMBS.add(new Limb("hand" + s, "tip2" + s, 1.2, Gives.BRITTLE));
            LIMBS.add(new Limb("hand" + s, "tip3" + s, 1.2, Gives.BRITTLE));
        }
        CHEST = LIMBS.size();
        LIMBS.add(new Limb("rump", "breast", 7.5, Gives.ALL));
        LIMBS.add(new Limb("breast", "nape", 4.8, Gives.NOT_METAL));
        LIMBS.add(new Limb("nape", "head", 3.2, Gives.NOT_METAL));
        LIMBS.add(new Limb("head", "upper", 3.0, Gives.NOT_METAL));
        TAIL = LIMBS.size();
        LIMBS.add(new Limb("rump", "tail_a", 3.4, Gives.NOT_METAL));
        LIMBS.add(new Limb("tail_a", "tail_b", 2.4, Gives.NOT_METAL));
        LIMBS.add(new Limb("tail_b", "tail_tip", 1.8, Gives.NOT_METAL));
    }

    /** Each part looked at this often (ticks), in turn. */
    private static final int EVERY = 4;
    /** The most blocks every Ghidorah there is breaks in a tick, together (what's left is broken the next). */
    private static final int BUDGET = 500;
    /** The most of them flying at once from one landing, and from one part of it. */
    private static final int FLUNG = 40;
    /** Its foot: half as wide and half as long as this (blocks), and its sole this high or lower is down. */
    static final double FOOT_WIDE = 2.95;
    static final double FOOT_LONG = 4.8;
    private static final double DOWN = 1.6;
    /** What its foot's come down on isn't hurt again, nor what it's pushed aside pushed, for this long (ticks). */
    private static final int CRUSHED_FOR = 20;
    private static final int PUSHED_FOR = 8;

    private static long budgetAt = Long.MIN_VALUE;
    private static int budget;

    /** Somewhere it's come down: what's built there smashed, ring by ring, outward. */
    private static final class Impact {
        final Vec3 at;
        final double radius;
        final double height;
        final int ticks;
        int age;
        int flung;

        Impact(Vec3 at, double radius, double height, int ticks) {
            this.at = at;
            this.radius = radius;
            this.height = height;
            this.ticks = ticks;
        }
    }

    private final GhidorahEntity it;
    private final Vec3[][] last = new Vec3[LIMBS.size()][];
    private final Vec3[] sole = new Vec3[2];
    private final boolean[] down = {true, true};
    private final Map<Entity, Integer> spared = new HashMap<>();
    private final List<Impact> impacts = new ArrayList<>();
    /** Its chest is up against something: broken now, not when its turn comes. */
    boolean pressed;

    GhidorahBody(GhidorahEntity it) {
        this.it = it;
    }

    /** (Moved at a stroke, or taken up again: nothing between where it was and where it is.) */
    void reset() {
        java.util.Arrays.fill(this.last, null);
        this.sole[0] = this.sole[1] = null;
    }

    /** How many blocks it broke this tick. */
    int tick(ServerLevel level, boolean breaks) {
        GhidorahEntity.Phase phase = this.it.phase();
        int broken = 0;
        if (breaks && !this.impacts.isEmpty()) {
            for (Iterator<Impact> i = this.impacts.iterator(); i.hasNext(); ) {
                if (smash(level, i.next())) {
                    i.remove();
                }
            }
        }
        boolean pose = phase != GhidorahEntity.Phase.ENTRANCE && phase != GhidorahEntity.Phase.BREAKOUT && phase != GhidorahEntity.Phase.DEAD;
        if (!pose) {
            return 0;
        }
        if (breaks && Config.GHIDORAH_BODY_BREAKS.get()) {
            for (int i = 0; i < LIMBS.size(); i++) {
                if ((this.it.tickCount + i) % EVERY == 0 || this.pressed && i == CHEST) {
                    broken += sweep(level, i);
                }
            }
            this.pressed = false;
        }
        if (phase == GhidorahEntity.Phase.GROUND || phase == GhidorahEntity.Phase.LANDING || phase == GhidorahEntity.Phase.RECOVER) {
            feet(level, breaks);
        } else {
            this.sole[0] = this.sole[1] = null;
        }
        return broken;
    }

    // ------------------------------------------------------------------ its feet

    /** Each foot: down where it wasn't, it crushes what's under it and leaves its print; and what's next to it as it goes is pushed out of its way. */
    private void feet(ServerLevel level, boolean breaks) {
        boolean look = this.it.tickCount % Config.GHIDORAH_TRAMPLE_TICKS.get() == 0;
        double going = this.it.getDeltaMovement().horizontalDistance();
        for (int side = 0; side < 2; side++) {
            Vec3 now = this.it.place(side == 0 ? "sole_r" : "sole_l");
            Vec3 was = this.sole[side];
            boolean on = now.y - this.it.getY() < DOWN;
            boolean planted = on && !this.down[side] && was != null;
            this.down[side] = on;
            if (was == null || was.distanceToSqr(now) > 24.0 * 24.0) {
                this.sole[side] = now;
                continue;
            }
            // (coming down, or carried along just over the ground: not standing there)
            boolean moving = was.distanceTo(now) > 0.3;
            if (planted || on && moving && look) {
                crush(level, was, now);
            }
            if (look && Config.GHIDORAH_DISPLACEMENT.get()) {
                pushAside(level, now, going, moving || going > 0.05 ? 1.6 : 0.0);
            }
            if (planted) {
                BlockPos under = BlockPos.containing(now.x, this.it.getY() - 0.5, now.z);
                BlockState ground = level.getBlockState(under);
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), now.x, this.it.getY() + 0.3, now.z, 30, 2.6, 0.2, 2.6, 0.12);
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, now.x, this.it.getY() + 0.3, now.z, 5, 3.0, 0.2, 3.0, 0.01);
                    if (breaks && Config.GHIDORAH_BODY_BREAKS.get()) {      // (a print already: no deeper)
                        Destruction.print(level, this.it, now, this.it.getYRot(), FOOT_WIDE - 0.5, FOOT_LONG - 0.6);
                    }
                }
            }
            if (look || planted) {
                this.sole[side] = now;
            }
        }
    }

    /** How far {@code e} is across and along a foot at {@code foot} from being under it: below 0 on both, it's under it. */
    private double[] beside(Entity e, Vec3 foot) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.it.getYRot());
        double x = e.getX() - foot.x;
        double z = e.getZ() - foot.z;
        double across = -x * fwd.z + z * fwd.x;
        double along = x * fwd.x + z * fwd.z;
        double half = e.getBbWidth() * 0.5;
        return new double[] {Math.abs(across) - FOOT_WIDE - half, Math.abs(along) - FOOT_LONG - half, Math.signum(across), Math.signum(along)};
    }

    private List<Entity> near(ServerLevel level, Vec3 a, Vec3 b, double round) {
        return Blasts.inBox(level, Entity.class, new AABB(a, b).inflate(round, 0.0, round).setMinY(this.it.getY() - 2.5).setMaxY(this.it.getY() + 3.0), this::meets);
    }

    /** What its body can touch: creatures and vehicles, but nothing of its own size, nobody in creative, nothing that can't be hurt, and nobody inside something. */
    private boolean meets(Entity e) {
        return e != this.it && e.isAlive() && !e.isInvulnerable() && !e.isSpectator() && !(e instanceof Player p && Peace.spares(p))
                && !(e instanceof GodzillaEntity) && !(e instanceof KingGhidorahEntity) && !(e instanceof GhidorahEntity) && !(e instanceof OdoIslandMonsterEntity)
                && (AntiGravityFieldEntity.isVehicle(e) || e instanceof LivingEntity && (e.getVehicle() == null || e.getVehicle() instanceof LivingEntity));
    }

    private void crush(ServerLevel level, Vec3 was, Vec3 now) {
        if (!Config.GHIDORAH_TRAMPLING.get()) {
            return;
        }
        int steps = Mth.clamp(Mth.ceil(was.distanceTo(now) / 2.0), 1, 6);
        for (Entity e : near(level, was, now, 7.0)) {
            for (int s = 1; s <= steps; s++) {
                double[] off = beside(e, was.lerp(now, s / (double) steps));
                if (off[0] < 0.0 && off[1] < 0.0) {
                    if (ready(e)) {
                        this.spared.put(e, this.it.tickCount + CRUSHED_FOR);
                        e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this.it),
                                e instanceof Player ? GhidorahEntity.STOMP_DAMAGE * 0.5F : GhidorahEntity.STOMP_DAMAGE);
                        if (e.isAlive() && !AntiGravityFieldEntity.isVehicle(e)) {
                            GhidorahEntity.fling(e, now, e instanceof IronGolem ? 0.8 : 1.0, 0.35);
                        }
                    }
                    break;
                }
            }
        }
    }

    /** (It's already had what its foot, or its stomp, does to it.) */
    void hit(Entity e) {
        this.spared.put(e, this.it.tickCount + CRUSHED_FOR);
    }

    private boolean ready(Entity e) {
        if (this.spared.size() > 64) {
            this.spared.entrySet().removeIf(s -> s.getValue() <= this.it.tickCount);
        }
        return this.spared.getOrDefault(e, Integer.MIN_VALUE) <= this.it.tickCount;
    }

    /** What's under or within {@code round} of a foot of its: out to the side it's on, and on the way it's going. */
    private void pushAside(ServerLevel level, Vec3 foot, double going, double round) {
        for (Entity e : near(level, foot, foot, FOOT_LONG + round + 2.0)) {
            double[] off = beside(e, foot);
            if (off[0] < round && off[1] < round && !AntiGravityFieldEntity.isVehicle(e) && ready(e)) {
                shove(e, off[2] == 0.0 ? 1.0 : off[2], off[3], going);
            }
        }
    }

    private void shove(Entity e, double side, double along, double going) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.it.getYRot());
        Vec3 out = new Vec3(-fwd.z, 0.0, fwd.x).scale(side).add(fwd.scale(along * 0.3));
        // (the bigger it is the less it's moved)
        double size = Mth.clamp(e.getBbWidth() * e.getBbHeight() / 1.2, 0.6, 4.0);
        double hard = (0.28 + Math.min(going, 0.4)) / Math.sqrt(size) * (e instanceof Player ? 0.6 : 1.0);
        e.push(out.x * hard, 0.1, out.z * hard);
        e.hurtMarked = true;
        this.spared.put(e, this.it.tickCount + PUSHED_FOR);
    }

    /** Every small creature about its feet out to one side or the other. */
    void clearFeet(ServerLevel level) {
        Vec3 middle = this.it.place("sole_r").lerp(this.it.place("sole_l"), 0.5);
        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.it.getYRot());
        for (Entity e : near(level, middle, middle.add(fwd.scale(8.0)), 11.0)) {
            if (GhidorahEntity.treadsOn(e)) {
                double across = -(e.getX() - middle.x) * fwd.z + (e.getZ() - middle.z) * fwd.x;
                shove(e, across < 0.0 ? -1.0 : 1.0, 0.0, 0.4);
            }
        }
    }

    // ------------------------------------------------------------------ the rest of it

    /** One part of it, from where it last was to where it is: what it's gone through breaks. How many blocks. */
    private int sweep(ServerLevel level, int i) {
        Limb limb = LIMBS.get(i);
        Vec3 a = this.it.place(limb.from);
        Vec3 b = this.it.place(limb.to);
        Vec3[] was = this.last[i];
        if (was == null || was[0].distanceToSqr(a) > 24.0 * 24.0 || was[1].distanceToSqr(b) > 24.0 * 24.0) {
            was = new Vec3[] {a, b};
        } else if (was[0].distanceTo(a) + was[1].distanceTo(b) < 0.3 && !this.pressed) {
            return 0;           // (it's not moved)
        }
        Vec3 went = b.subtract(was[1]).add(a.subtract(was[0])).scale(0.5 / EVERY);
        Vec3 push = new Vec3(Mth.clamp(went.x, -0.8, 0.8), Mth.clamp(went.y, -0.3, 0.3) + 0.05, Mth.clamp(went.z, -0.8, 0.8));
        double far = Math.max(was[0].distanceTo(a), was[1].distanceTo(b));
        int steps = Mth.clamp(Mth.ceil(far / limb.thick), 1, 8);
        int[] tally = new int[3];       // (broken, flung, trees)
        double floor = this.it.isAirborne() ? this.it.landAt(this.it.position()) : this.it.getY() + 0.01;
        for (int s = 1; s <= steps; s++) {
            double k = s / (double) steps;
            if (!capsule(level, was[0].lerp(a, k), was[1].lerp(b, k), limb, floor, push, tally)) {
                return tally[0];        // (enough for this tick: from here again next time)
            }
        }
        this.last[i] = new Vec3[] {a, b};
        if (i >= TAIL && far > 1.5) {
            sweepAlong(level, a, b, limb.thick, push);
        }
        if (tally[0] > 0) {
            Collapse.undermined(level, this.it, new AABB(a, b).inflate(limb.thick), push);
        }
        return tally[0];
    }

    /** What's built within {@code limb}'s thickness of the line from {@code a} to {@code b}. False: the tick's budget is spent. */
    private boolean capsule(ServerLevel level, Vec3 a, Vec3 b, Limb limb, double floor, Vec3 push, int[] tally) {
        double r = limb.thick + 0.5;
        int minY = Math.max(Mth.floor(Math.max(Math.min(a.y, b.y) - r, floor)), level.getMinBuildHeight());
        int maxY = Mth.floor(Math.max(a.y, b.y) + r);
        Vec3 along = b.subtract(a);
        double long2 = Math.max(1.0e-6, along.lengthSqr());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(Math.min(a.x, b.x) - r); x <= Mth.floor(Math.max(a.x, b.x) + r); x++) {
            for (int z = Mth.floor(Math.min(a.z, b.z) - r); z <= Mth.floor(Math.max(a.z, b.z) + r); z++) {
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int top = Math.min(maxY, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
                for (int y = minY; y <= top; y++) {
                    double px = x + 0.5 - a.x;
                    double py = y + 0.5 - a.y;
                    double pz = z + 0.5 - a.z;
                    double k = Mth.clamp((px * along.x + py * along.y + pz * along.z) / long2, 0.0, 1.0);
                    if (Mth.square(px - along.x * k) + Mth.square(py - along.y * k) + Mth.square(pz - along.z * k) > r * r) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (!gives(level, pos, state, limb.gives)) {
                        continue;
                    }
                    if (state.is(BlockTags.LOGS) && limb.gives != Gives.BRITTLE && tally[2] < 4 && Collapse.fellTree(level, this.it, pos.immutable(), push) > 0) {
                        tally[2]++;
                        tally[0]++;
                        continue;
                    }
                    if (!spend(level)) {
                        return false;
                    }
                    take(level, pos, state, push, tally[1] < 12 && level.random.nextInt(4) == 0 && ++tally[1] > 0, tally[0]++);
                }
            }
        }
        return true;
    }

    private static boolean spend(ServerLevel level) {
        long now = level.getServer().getTickCount();
        if (now != budgetAt) {
            budgetAt = now;
            budget = BUDGET;
        }
        return budget-- > 0;
    }

    /** One block of what it's broken: flung, or gone (one in four with its own bits and noise). */
    private static void take(ServerLevel level, BlockPos pos, BlockState state, Vec3 push, boolean flung, int n) {
        if (flung) {
            Destruction.topple(level, pos.immutable(), state, push, true);
        } else if (n % 4 == 0 || Destruction.physicsMod()) {
            level.destroyBlock(pos, false);
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Whether {@code state} gives way to that part of it: what's built, and trees; never the land, nor what no blast would break. */
    private boolean gives(ServerLevel level, BlockPos pos, BlockState state, Gives how) {
        if (state.isAir() || !state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        boolean leaves = state.is(BlockTags.LEAVES);
        if (how == Gives.BRITTLE && !leaves && !Destruction.isGlass(state)) {
            return false;
        }
        if (!leaves && !state.is(BlockTags.LOGS) && !GodzillaEntity.isBuilt(state) && !Destruction.isHousing(level, pos.getX(), pos.getY(), pos.getZ(), state)) {
            return false;
        }
        return state.getBlock().getExplosionResistance() < 1200.0F
                && (how == Gives.ALL || Collapse.Material.of(state) != Collapse.Material.METAL) && Destruction.canBreak(level, pos, state, this.it);
    }

    /** What stands in its tail's way is swept along with it. */
    private void sweepAlong(ServerLevel level, Vec3 a, Vec3 b, double thick, Vec3 push) {
        for (Entity e : Blasts.inBox(level, Entity.class, new AABB(a, b).inflate(thick), this::meets)) {
            Vec3 c = e.getBoundingBox().getCenter();
            Vec3 along = b.subtract(a);
            double k = Mth.clamp(c.subtract(a).dot(along) / Math.max(1.0e-6, along.lengthSqr()), 0.0, 1.0);
            double r = thick + Math.max(e.getBbWidth(), e.getBbHeight()) * 0.5;
            if (!AntiGravityFieldEntity.isVehicle(e) && a.add(along.scale(k)).distanceToSqr(c) < r * r && ready(e)) {
                Vec3 way = push.multiply(1.0, 0.0, 1.0).normalize();
                e.push(way.x * 0.9, 0.35, way.z * 0.9);
                e.hurtMarked = true;
                hit(e);
            }
        }
    }

    // ------------------------------------------------------------------ coming down

    /** What's built within {@code radius} of {@code at}, and up to {@code height} over it at its middle, smashed outward over {@code ticks}. */
    void strike(Vec3 at, double radius, double height, int ticks) {
        this.impacts.add(new Impact(at, radius, height, ticks));
    }

    /** One more ring of it (or the same again, the tick's budget spent). True: that was the last. */
    private boolean smash(ServerLevel level, Impact m) {
        double from = m.radius * m.age / m.ticks;
        double to = m.radius * (m.age + 1) / m.ticks;
        int reach = Mth.ceil(to);
        int cx = Mth.floor(m.at.x);
        int cz = Mth.floor(m.at.z);
        int floor = Mth.floor(m.at.y + 0.01);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int n = 0;
        int trees = 0;
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double dx = x + 0.5 - m.at.x;
                double dz = z + 0.5 - m.at.z;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < from || d >= to || !level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                double k = d / m.radius;
                int top = Math.min(Mth.floor(m.at.y + m.height * (1.0 - 0.6 * k)), level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
                Vec3 out = new Vec3(dx, 0.0, dz).scale((0.25 + 0.45 * (1.0 - k)) / Math.max(1.0, d)).add(0.0, 0.25, 0.0);
                for (int y = top; y >= floor; y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    // (all of it at the middle; further out some's left, to fall in)
                    if (k > 0.45 && level.random.nextDouble() < (k - 0.45) * 0.9 || !gives(level, pos, state, k < 0.5 ? Gives.ALL : Gives.NOT_METAL)) {
                        continue;
                    }
                    if (state.is(BlockTags.LOGS) && trees < 4 && Collapse.fellTree(level, this.it, pos.immutable(), out) > 0) {
                        trees++;
                        continue;
                    }
                    if (!spend(level)) {
                        return false;
                    }
                    take(level, pos, state, out, m.flung < FLUNG && level.random.nextInt(6) == 0 && ++m.flung > 0, n++);
                }
            }
        }
        if (++m.age < m.ticks) {
            return false;
        }
        Collapse.undermined(level, this.it, new AABB(m.at, m.at).inflate(m.radius + 2.0, 0.0, m.radius + 2.0).setMaxY(m.at.y + m.height), Vec3.ZERO);
        return true;
    }
}
