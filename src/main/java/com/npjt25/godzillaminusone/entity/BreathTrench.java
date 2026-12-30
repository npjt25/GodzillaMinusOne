package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.Settlements;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The scar his atomic breath leaves in the ground (Minus One's and Minus Zero's, the mob's and a player's): wherever
 * its beam runs along the ground, skims it or tears into it, a continuous trench follows the beam, ragged at its edges,
 * dug out at its middle, scorched black (the Godzilla -0.0 add-on's breath_split.js, which splits the ground open ahead
 * of him, here following the beam itself as it's aimed, up and down as well as round).
 * <p>
 * Each time the beam hits (every few ticks while it fires), {@link #carve} looks along it, a block at a time, for where
 * its middle passes within reach of the ground beneath (the heightmap there): a beam fired into the sky, or passing high
 * over a valley, finds none and leaves nothing. Round each place it does, the ground is queued to be dug: its width
 * wanders along the trench and its edge is ragged from one block to the next, so it's never a row of the same round
 * holes; deepest where the beam runs along the ground, shallower where it only skims it. What it's queued it never
 * looks at again while that beam lasts. The queue is dug at most atomic_trench.terrainBudgetPerTick blocks a tick (every
 * beam's together), never bedrock or anything unbreakable, nor (by default) anything with stored contents (chests,
 * command blocks...), nor registered settlements; and only when his other destruction would (godzillaBreaksBlocks and
 * mobGriefing): otherwise just its dust and smoke. Over water it boils and steams instead.
 * <p>
 * Kept apart from the nuclear blast where the beam lands (Blasts.nuclear), which is unchanged.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BreathTrench {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    /** A beam not seen for this many ticks is over: the next one from the same Godzilla starts a new trench. */
    private static final int BEAM_GAP = 30;
    /** At most this many dust-and-smoke effects are sent each time the beam hits. */
    private static final int FX_PER_HIT = 5;

    /** One beam's trench: what it's queued already, and what's still to dig. */
    private static final class Scar {
        final ServerLevel level;
        @Nullable
        final LivingEntity breaker;
        final boolean grief;
        final LongOpenHashSet done = new LongOpenHashSet();
        final ArrayDeque<Cut> queue = new ArrayDeque<>();
        final double phase1;
        final double phase2;
        final long salt;
        long lastSeen;
        int sounds;

        Scar(ServerLevel level, @Nullable LivingEntity breaker, boolean grief, long now) {
            this.level = level;
            this.breaker = breaker;
            this.grief = grief;
            RandomSource random = level.getRandom();
            this.phase1 = random.nextDouble() * Mth.TWO_PI;
            this.phase2 = random.nextDouble() * Mth.TWO_PI;
            this.salt = random.nextLong();
            this.lastSeen = now;
        }
    }

    /**
     * One column of trench to dig: everything from {@code top} down to {@code floor} goes (that's ground the beam
     * touches), the block under it scorched; {@code edge}: the broken ground along its edge (barely dug, partly
     * scorched, strewn with debris).
     */
    private record Cut(int x, int z, int top, int floor, boolean edge) {
    }

    private static final Map<UUID, Scar> SCARS = new HashMap<>();
    /** Scars whose beam is over, still being dug. */
    private static final List<Scar> FINISHING = new ArrayList<>();

    /**
     * His beam, from {@code start} to where it stops ({@code end}), {@code radius} wide, hits now: the ground it runs
     * along or into is queued to be dug ({@code grief}: whether his destruction breaks blocks at all; if not, only the
     * dust and steam). {@code breaker}: the Godzilla breathing it (the mob, or the player playing as him).
     */
    public static void carve(ServerLevel level, LivingEntity breaker, Vec3 start, Vec3 end, double radius, boolean grief) {
        if (!Config.TRENCH.get()) {
            return;
        }
        Vec3 along = end.subtract(start);
        double length = along.length();
        if (length < 1.0) {
            return;
        }
        long now = level.getGameTime();
        Scar scar = SCARS.get(breaker.getUUID());
        if (scar == null || scar.level != level || now - scar.lastSeen > BEAM_GAP) {
            if (scar != null && !scar.queue.isEmpty()) {
                FINISHING.add(scar);
            }
            scar = new Scar(level, breaker, grief, now);
            SCARS.put(breaker.getUUID(), scar);
        }
        scar.lastSeen = now;
        Vec3 dir = along.scale(1.0 / length);
        double halfWidth = Math.max(1.5, radius * Config.TRENCH_SCALE.get());
        double reach = radius + 3.0;           // how high above the ground its middle can pass and still tear it up
        double depth = Math.min(10.0, Config.TRENCH_DEPTH.get() * Math.max(1.0, radius / 4.0));
        List<Vec3> touches = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double step = Math.max(1.0, halfWidth * 0.4);
        // the beam, seen from above: it's cut across into slices, one for each place along it looked at, so each column
        // of ground beside it is measured from the beam itself (straight across), not from wherever it was first in
        // reach of; a beam fired near enough straight down just strikes a round pocket
        double horizontal = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        boolean across = horizontal > 0.2;
        double ux = across ? dir.x / horizontal : 0.0;
        double uz = across ? dir.z / horizontal : 0.0;
        double half = across ? step * horizontal / 2.0 : -1.0;
        int samples = Mth.ceil(length / step);
        for (int i = 0; i <= samples; i++) {
            double t = Math.min(i * step, length);       // (its very end too: where it strikes a hillside)
            Vec3 p = start.add(dir.scale(t));
            int x = Mth.floor(p.x);
            int z = Mth.floor(p.z);
            if (!level.isLoaded(pos.set(x, Mth.floor(p.y), z))) {
                continue;
            }
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int highest = ground;
            if (across) {
                // (and at either end of its slice: the edge of a cliff or a valley within it)
                for (int side = -1; side <= 1; side += 2) {
                    int ex = Mth.floor(p.x + ux * half * side);
                    int ez = Mth.floor(p.z + uz * half * side);
                    if (level.isLoaded(pos.set(ex, Mth.floor(p.y), ez))) {
                        highest = Math.max(highest, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ex, ez));
                    }
                }
            }
            if (p.y - highest > reach) {
                continue;     // in the open air (the sky, or high over a valley): nothing under it is touched
            }
            if (p.y - ground <= reach && p.y - ground >= -(radius + 2.0)) {
                touches.add(new Vec3(p.x, ground, p.z));
            }
            if (scar.grief) {
                double wander = 1.0 + 0.22 * Math.sin(t * 0.21 + scar.phase1) + 0.12 * Math.sin(t * 0.67 + scar.phase2);
                queueSlice(scar, p, ux, uz, half, i == samples, halfWidth * wander, depth, radius, reach);
            }
        }
        if (touches.isEmpty()) {
            return;
        }
        effects(level, scar, touches, halfWidth);
    }

    /** How hard the beam, its middle {@code gap} above the ground, tears into it: 1 running along it, less skimming it. */
    private static double closeness(double gap, double radius, double reach) {
        return gap <= radius * 0.5 ? 1.0 : Math.max(0.3, 1.0 - (gap - radius * 0.5) / (reach - radius * 0.5));
    }

    /**
     * Queues the ground in the slice of the beam at {@code p}: the columns no more than {@code half} along it from
     * {@code p} (or, at its {@code last}, beyond it too, rounding off its end; {@code half} &lt; 0: all round
     * {@code p}), within {@code w} or so across it, whose ground the beam passes within reach of; not queued before.
     */
    private static void queueSlice(Scar scar, Vec3 p, double ux, double uz, double half, boolean last, double w, double depth,
                                   double radius, double reach) {
        ServerLevel level = scar.level;
        int r = Mth.ceil(w * 1.2 + Math.max(0.0, half) + 1.0);
        int cx = Mth.floor(p.x);
        int cz = Mth.floor(p.z);
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                long key = BlockPos.asLong(x, 0, z);
                if (scar.done.contains(key) || underFoot(scar.breaker, x, z)) {
                    continue;
                }
                double dx = x + 0.5 - p.x;
                double dz = z + 0.5 - p.z;
                double d;
                if (half < 0.0) {
                    d = Math.sqrt(dx * dx + dz * dz);
                } else {
                    double along = dx * ux + dz * uz;
                    double side = Math.abs(dx * uz - dz * ux);
                    if (along < -half - 1.0E-6 || along > half + 1.0E-6 && !last) {
                        continue;     // (another slice's)
                    }
                    d = along > half ? Math.sqrt(Mth.square(along - half) + side * side) : side;
                }
                if (d > w * 1.2) {
                    continue;
                }
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                double gap = p.y - ground;
                if (gap > reach || gap < -(radius + 2.0)) {
                    continue;         // beside the beam, this column's ground is too far below it (a valley) or above
                }
                double close = closeness(gap, radius, reach);
                double ragged = w * (0.65 + 0.35 * close) * (0.9 + 0.25 * noise(scar.salt, x, z));
                if (d > ragged) {
                    continue;
                }
                scar.done.add(key);
                double f = Math.min(1.0, d / ragged);
                boolean edge = f > 0.72;
                int dug;
                if (edge) {
                    dug = noise(scar.salt + 7, x, z) > 0.3 ? 1 : 0;
                } else {
                    dug = Math.max(1, (int) Math.round(depth * close * (1.0 - f * f) * (0.75 + 0.35 * noise(scar.salt + 3, x, z))));
                }
                int base = Math.min(ground, Mth.floor(p.y + 0.5));
                int floor = Math.max(level.getMinBuildHeight() + 1, base - dug);
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);   // (leaves, grass and all)
                int top = Math.min(surface - 1, Mth.floor(p.y + radius));
                scar.queue.add(new Cut(x, z, top, floor, edge));
            }
        }
    }

    /** Whether a column is under the Godzilla breathing the beam (he never digs the ground from under his own feet). */
    private static boolean underFoot(@Nullable LivingEntity breaker, int x, int z) {
        if (breaker == null) {
            return false;
        }
        double r = breaker.getBbWidth() * 0.6 + 2.0;
        return Mth.square(x + 0.5 - breaker.getX()) + Mth.square(z + 0.5 - breaker.getZ()) < r * r;
    }

    /** A value from 0 to 1 for a column, the same each time for the same trench. */
    private static double noise(long salt, int x, int z) {
        long h = salt ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Dust, smoke and debris (steam over water), at a few places along where it touches, and its hiss. */
    private static void effects(ServerLevel level, Scar scar, List<Vec3> touches, double halfWidth) {
        boolean debris = Config.TRENCH_DEBRIS.get();
        int n = Math.min(FX_PER_HIT, touches.size());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            Vec3 at = touches.get(n == 1 ? 0 : (int) Math.round((touches.size() - 1) * (i + level.getRandom().nextDouble() * 0.8) / n));
            boolean water = !level.getFluidState(pos.set(Mth.floor(at.x), Mth.floor(at.y) - 1, Mth.floor(at.z))).isEmpty();
            if (debris) {
                ModNetwork.sendNear(level, at, 256.0, new FxPacket(FxPacket.Type.TRENCH, at, (float) halfWidth, water ? 1.0F : 0.0F));
            }
            if (i == 0 && scar.sounds++ % 3 == 0) {
                level.playSound(null, at.x, at.y, at.z, water ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.LAVA_EXTINGUISH,
                        SoundSource.HOSTILE, 4.0F, 0.6F + level.getRandom().nextFloat() * 0.2F);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (SCARS.isEmpty() && FINISHING.isEmpty()) {
            return;
        }
        int budget = Config.TRENCH_BUDGET.get();
        long now = level.getGameTime();
        Iterator<Map.Entry<UUID, Scar>> it = SCARS.entrySet().iterator();
        while (it.hasNext()) {
            Scar scar = it.next().getValue();
            if (scar.level != level) {
                continue;
            }
            budget -= dig(scar, budget);
            if (now - scar.lastSeen > BEAM_GAP) {
                it.remove();
                if (!scar.queue.isEmpty()) {
                    FINISHING.add(scar);
                }
            }
        }
        Iterator<Scar> fin = FINISHING.iterator();
        while (fin.hasNext()) {
            Scar scar = fin.next();
            if (scar.level != level) {
                continue;
            }
            budget -= dig(scar, Math.max(0, budget));
            if (scar.queue.isEmpty()) {
                fin.remove();
            }
        }
    }

    /** Digs on through {@code scar}'s queue, about {@code budget} blocks' worth; returns how many it looked at. */
    private static int dig(Scar scar, int budget) {
        int work = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        RandomSource random = scar.level.getRandom();
        boolean scorch = Config.TRENCH_SCORCH.get();
        while (!scar.queue.isEmpty() && work < budget) {
            Cut cut = scar.queue.poll();
            work += Math.max(1, cut.top - cut.floor + 2);
            if (!scar.level.isLoaded(pos.set(cut.x, cut.floor, cut.z))) {
                continue;
            }
            dig(scar.level, scar.breaker, cut, scorch, random, pos);
        }
        return work;
    }

    private static void dig(ServerLevel level, @Nullable LivingEntity breaker, Cut cut, boolean scorch, RandomSource random,
                            BlockPos.MutableBlockPos pos) {
        // a lake or the sea keeps its bed: a column with water (or lava) in it is left as it is
        for (int y = cut.top + 1; y >= cut.floor - 1; y--) {
            if (!level.getFluidState(pos.set(cut.x, y, cut.z)).isEmpty()) {
                return;
            }
        }
        if (Config.TRENCH_SPARES_BLOCK_ENTITIES.get()) {
            // nor is a column with a chest (or anything with stored contents) in it dug out from under it
            for (int y = cut.top + 1; y >= cut.floor; y--) {
                if (level.getBlockState(pos.set(cut.x, y, cut.z)).hasBlockEntity()) {
                    return;
                }
            }
        }
        int removed = 0;
        for (int y = cut.top; y >= cut.floor; y--) {
            BlockState state = level.getBlockState(pos.set(cut.x, y, cut.z));
            if (!state.isAir() && breaks(level, pos, state, breaker)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                removed++;
            }
        }
        if (removed > 0) {
            Destruction.letIn(level, cut.x, cut.z, cut.floor, cut.top);
        }
        if (!scorch) {
            return;
        }
        // the floor (or, along its edge, the ground left standing) scorched black, cracked and broken up
        int floorY = cut.floor - 1;
        if (removed == 0) {
            floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cut.x, cut.z) - 1;
            if (floorY > cut.top + 1 || floorY < cut.floor - 2) {
                return;
            }
        }
        BlockState ground = level.getBlockState(pos.set(cut.x, floorY, cut.z));
        if (ground.isAir() || !ground.isCollisionShapeFullBlock(level, pos) || !breaks(level, pos, ground, breaker)) {
            return;
        }
        if (cut.edge && random.nextInt(5) < 2) {
            return;            // a patch of the edge left as it was
        }
        level.setBlock(pos, scorched(random, cut.edge), FLAGS);
        if (cut.edge && random.nextInt(6) == 0) {
            // a broken lump of it thrown up onto the edge
            BlockState above = level.getBlockState(pos.move(Direction.UP));
            if (above.isAir() || above.canBeReplaced() && above.getFluidState().isEmpty()) {
                level.setBlock(pos, random.nextBoolean() ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState(), FLAGS);
            }
        }
    }

    /** A scorched block for the trench's floor (or its broken edge: more of it cracked and broken up). */
    static BlockState scorched(RandomSource random, boolean edge) {
        int roll = random.nextInt(100);
        if (edge) {
            return roll < 35 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                    : roll < 60 ? Blocks.TUFF.defaultBlockState()
                    : roll < 85 ? Blocks.BLACKSTONE.defaultBlockState()
                    : Blocks.SMOOTH_BASALT.defaultBlockState();
        }
        if (roll < 30) {
            return Blocks.BLACKSTONE.defaultBlockState();
        } else if (roll < 45) {
            return Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z);
        } else if (roll < 60) {
            return Blocks.SMOOTH_BASALT.defaultBlockState();
        } else if (roll < 75) {
            return Blocks.TUFF.defaultBlockState();
        } else if (roll < 85) {
            return Blocks.DEEPSLATE.defaultBlockState();
        }
        return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
    }

    /** Whether the trench takes this block: anything breakable, but not what's stored (or a registered settlement's). */
    static boolean breaks(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity breaker) {
        if (!state.getFluidState().isEmpty() || !Destruction.canBreak(level, pos, state, breaker)) {
            return false;
        }
        if (state.hasBlockEntity() && Config.TRENCH_SPARES_BLOCK_ENTITIES.get()) {
            return false;
        }
        return !Config.TRENCH_SPARES_SETTLEMENTS.get() || !Settlements.within(level, pos);
    }

    /** Whether nothing's left to dig in {@code level}. */
    public static boolean idle(ServerLevel level) {
        for (Scar scar : SCARS.values()) {
            if (scar.level == level && !scar.queue.isEmpty()) {
                return false;
            }
        }
        for (Scar scar : FINISHING) {
            if (scar.level == level && !scar.queue.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** For the game tests: everything queued in {@code level} is dug now. */
    public static void finish(ServerLevel level) {
        for (Scar scar : SCARS.values()) {
            if (scar.level == level) {
                dig(scar, Integer.MAX_VALUE);
            }
        }
        for (Scar scar : FINISHING) {
            if (scar.level == level) {
                dig(scar, Integer.MAX_VALUE);
            }
        }
        FINISHING.removeIf(scar -> scar.level == level);
    }

    /** For the game tests, as each ends: nothing more is dug in {@code level}, and its beams are forgotten. */
    public static void stop(ServerLevel level) {
        SCARS.values().removeIf(scar -> scar.level == level);
        FINISHING.removeIf(scar -> scar.level == level);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SCARS.clear();
        FINISHING.clear();
    }

    private BreathTrench() {
    }
}
