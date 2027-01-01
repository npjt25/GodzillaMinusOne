package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlazedTerracottaBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Block damage: the footprints Godzilla crushes into the ground, and the atomic blast's crater and blast wave
 * (spread over a few seconds so it neither lags the server nor happens all at once).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Destruction {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private static final List<BlastWave> WAVES = new ArrayList<>();

    // ------------------------------------------------------------------ footprints

    /**
     * The lowest Y a walking Godzilla (the mob, or a player playing as him) destroys anything at, walking or stamping out
     * a footprint: walkBreaksFromY (60), or what a game test set on the Godzilla under test. Below it, nothing.
     */
    public static int walkFloorY(LivingEntity breaker) {
        if (breaker instanceof GodzillaEntity godzilla) {
            return godzilla.walkFloorY();
        }
        return breaker instanceof KingGhidorahEntity ghidorah ? ghidorah.walkFloorY() : Config.WALK_BREAKS_FROM_Y.get();
    }

    /**
     * Crushes a footprint (an ellipse {@code halfWidth} x {@code halfLength} along {@code yaw}) into the ground at
     * {@code foot}: whatever stood there is flattened, the ground sinks one or two blocks and turns to rubble (nothing
     * below {@link #walkFloorY}).
     */
    public static void footprint(ServerLevel level, LivingEntity breaker, Vec3 foot, float yaw, double halfWidth, double halfLength) {
        crush(level, breaker, foot, yaw, halfWidth, halfLength, 1.0, walkFloorY(breaker));
    }

    /** The print a foot leaves in passing (Ghidorah's): one block deep, and no deeper for being trodden in again. */
    static void print(ServerLevel level, LivingEntity breaker, Vec3 foot, float yaw, double halfWidth, double halfLength) {
        BlockPos under = BlockPos.containing(foot.x, breaker.getY() - 0.5, foot.z);
        if (level.getBlockState(under).isCollisionShapeFullBlock(level, under)) {
            crush(level, breaker, foot, yaw, halfWidth, halfLength, 0.5, walkFloorY(breaker));
        }
    }

    /**
     * The crater Godzilla's stomp leaves, and King Ghidorah's ({@code scale} his size): his footprint stompCraterScale times as wide, as long
     * and as deep. (An attack, not a step: it breaks the ground wherever his blows do, whatever walkBreaksFromY is.)
     */
    public static void stompCrater(ServerLevel level, LivingEntity breaker, Vec3 foot, float yaw, double scale) {
        double k = Config.STOMP_CRATER_SCALE.get();
        if (k > 0.0) {
            crush(level, breaker, foot, yaw, GodzillaEntity.FOOT_HALF_WIDTH * scale * k, GodzillaEntity.FOOT_HALF_LENGTH * scale * k, k,
                    level.getMinBuildHeight());
        }
        shockwave(level, breaker, foot, 14.0 * scale);
    }

    /** The shock of something enormous coming down at {@code at}: windows within {@code radius} shatter (shockwavesShatterWindows). */
    static void shockwave(ServerLevel level, @Nullable LivingEntity breaker, Vec3 at, double radius) {
        if (Config.SHOCKWAVES_SHATTER.get()) {
            shatterGlass(level, at, 12.0, radius, breaker);
        }
    }

    /** Water (or lava) standing beside the column at {@code x}, {@code z} between these heights starts running into it: it's just been dug. */
    public static void letIn(ServerLevel level, int x, int z, int low, int high) {
        if (!Config.WATER_ENTERS_CRATERS.get()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!level.isLoaded(pos.set(x + d.getStepX(), low, z + d.getStepZ()))) {
                continue;
            }
            for (int y = low; y <= high; y++) {
                var fluid = level.getFluidState(pos.setY(y));
                if (!fluid.isEmpty()) {
                    level.scheduleTick(pos.immutable(), fluid.getType(), 5);
                }
            }
        }
    }

    private static void crush(ServerLevel level, LivingEntity breaker, Vec3 foot, float yaw, double halfWidth, double halfLength, double deeper,
                              int floorY) {
        int deep = Math.max(1, (int) Math.round(2.0 * deeper));
        int shallow = Math.max(1, (int) Math.round(deeper));
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw);
        RandomSource random = level.getRandom();
        int footY = Mth.floor(breaker.getY() + 0.01);
        int reach = Mth.ceil(Math.max(halfWidth, halfLength));
        int cx = Mth.floor(foot.x);
        int cz = Mth.floor(foot.z);
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double px = x + 0.5 - foot.x;
                double pz = z + 0.5 - foot.z;
                double across = px * -fwd.z + pz * fwd.x;
                double along = px * fwd.x + pz * fwd.z;
                double e = Mth.square(across / halfWidth) + Mth.square(along / halfLength);
                if (e <= 1.0) {
                    crushColumn(level, breaker, x, z, footY, e < 0.45 ? deep : shallow, random, floorY);
                }
            }
        }
    }

    /**
     * A small crater (King Ghidorah's footfalls: smaller than Godzilla's footprints) at {@code foot}: a round bowl
     * {@code radius} across, {@code depth} deep at its middle and shallower out to its edge, what stood there flattened
     * and its floor broken to rubble, a low broken rim of rubble round it, and its dust (nothing below
     * {@link #walkFloorY}; under water the ground is left alone).
     */
    public static void crater(ServerLevel level, LivingEntity breaker, Vec3 foot, double radius, int depth) {
        crater(level, breaker, foot, radius, depth, walkFloorY(breaker));
    }

    /** The same, nothing below {@code floorY} (G-Ghidorah's feet dragged through the ground by Minus Zero's breath). */
    static void crater(ServerLevel level, LivingEntity breaker, Vec3 foot, double radius, int depth, int floorY) {
        RandomSource random = level.getRandom();
        int footY = Mth.floor(breaker.getY() + 0.01);
        int reach = Mth.ceil(radius + 1.5);
        int cx = Mth.floor(foot.x);
        int cz = Mth.floor(foot.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                double d = Math.sqrt(Mth.square(x + 0.5 - foot.x) + Mth.square(z + 0.5 - foot.z));
                if (d <= radius) {
                    double k = 1.0 - Mth.square(d / radius);
                    crushColumn(level, breaker, x, z, footY, Math.max(1, (int) Math.round(depth * k)), random, floorY);
                } else if (d <= radius + 1.5 && random.nextFloat() < 0.55) {
                    // its rim: the ground thrown up round it, broken
                    for (int y = footY + 1; y >= footY - 2; y--) {
                        BlockState under = level.getBlockState(pos.set(x, y - 1, z));
                        BlockState at = level.getBlockState(pos.set(x, y, z));
                        // (on the ground itself: on what's fallen of a building, or on his own last footprint's rim, it'd be a step up for him)
                        if (at.isAir() && under.isCollisionShapeFullBlock(level, pos.set(x, y - 1, z)) && under.getFluidState().isEmpty()
                                && y >= floorY && isGround(under) && !isRubble(under)) {
                            level.setBlock(pos.set(x, y, z), rubble(random), FLAGS);
                            break;
                        }
                    }
                }
            }
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, foot.x, footY + 0.5, foot.z, 6, radius * 0.5, 0.3, radius * 0.5, 0.01);
        level.sendParticles(ParticleTypes.POOF, foot.x, footY + 0.5, foot.z, 16, radius * 0.6, 0.4, radius * 0.6, 0.05);
    }

    private static void crushColumn(ServerLevel level, LivingEntity breaker, int x, int z, int footY, int depth, RandomSource random, int floorY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // Under water (or lava) the ground is left alone.
        for (int y = footY - 1; y <= footY + 1; y++) {
            if (!level.getFluidState(pos.set(x, y, z)).isEmpty()) {
                return;
            }
        }
        // Everything he treads on (plants, fences, walls, the corner of a house...) up to his shins is flattened.
        for (int y = footY + 10; y >= Math.max(footY, floorY); y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (!state.isAir() && state.getFluidState().isEmpty() && canBreak(level, pos, state, breaker)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
        // The ground under his foot sinks and turns to rubble.
        int ground = Integer.MIN_VALUE;
        for (int y = footY - 1; y >= footY - 4; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (!state.getFluidState().isEmpty()) {
                return;
            }
            if (state.isCollisionShapeFullBlock(level, pos) && !state.is(BlockTags.LEAVES)) {
                ground = y;
                break;
            }
            if (!state.isAir() && y >= floorY && canBreak(level, pos, state, breaker)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
        if (ground == Integer.MIN_VALUE) {
            return;
        }
        for (int k = 0; k < depth; k++) {
            BlockState state = level.getBlockState(pos.set(x, ground - k, z));
            if (ground - k < floorY || !canBreak(level, pos, state, breaker)) {
                return;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        letIn(level, x, z, ground - depth + 1, ground);
        BlockState floor = level.getBlockState(pos.set(x, ground - depth, z));
        if (ground - depth >= floorY && floor.isCollisionShapeFullBlock(level, pos) && canBreak(level, pos, floor, breaker)) {
            level.setBlock(pos, rubble(random), FLAGS);
        }
    }

    /** What {@link #rubble} is made of. */
    private static boolean isRubble(BlockState state) {
        return state.is(Blocks.GRAVEL) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ANDESITE);
    }

    private static BlockState rubble(RandomSource random) {
        int roll = random.nextInt(20);
        if (roll < 8) {
            return Blocks.GRAVEL.defaultBlockState();
        } else if (roll < 13) {
            return Blocks.COBBLESTONE.defaultBlockState();
        } else if (roll < 18) {
            return Blocks.COARSE_DIRT.defaultBlockState();
        }
        return Blocks.ANDESITE.defaultBlockState();
    }

    // ------------------------------------------------------------------ ditches

    /** How far out round a ditch the earth thrown out of it is heaped. */
    private static final int RIM = 3;
    /** How high above a ditch's ground what stands in it is cleared (trees, houses: what's taller is left standing). */
    private static final int DITCH_CLEARS = 24;

    /**
     * A ditch in the ground round {@code center} (King Ghidorah coming down from the sky onto it, and the hole he hauls
     * himself out of at his entrance): {@code depth} blocks deep and flat-bottomed out to {@code floorRadius}, its sides
     * sloping up to the ground at about {@code radius} (a little ragged: so he walks up out of it), everything in it
     * gone, its floor rubble, and the earth thrown out of it heaped round its rim. Lakes and the sea keep their bed (a
     * column with water or lava in it is left as it is). Dug, not walked through, it goes below walkBreaksFromY (as the
     * atomic breath's crater does). Returns how many blocks it took out.
     */
    public static int ditch(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, double floorRadius, double radius, int depth) {
        return ditch(level, breaker, center, floorRadius, radius, depth, DITCH_CLEARS);
    }

    /** ...clearing what stands in it up to {@code clears} blocks above its ground (the game tests: their pocket's low). */
    public static int ditch(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, double floorRadius, double radius, int depth,
                            int clears) {
        Ditch ditch = new Ditch(level, breaker, center, floorRadius, radius, depth, clears);
        ditch.run(Integer.MAX_VALUE);
        return ditch.removed;
    }

    /**
     * The same ditch, dug over the next few ticks from the middle out (as the ground gives way), {@link Ditch#BUDGET}
     * blocks a tick: a big one is tens of thousands of blocks.
     */
    public static void digDitch(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, double floorRadius, double radius, int depth) {
        DITCHES.add(new Ditch(level, breaker, center, floorRadius, radius, depth, DITCH_CLEARS));
    }

    private static final List<Ditch> DITCHES = new ArrayList<>();

    private static final class Ditch {
        /** Blocks looked at a tick. */
        static final int BUDGET = 20000;
        final ServerLevel level;
        @Nullable
        final LivingEntity breaker;
        final Vec3 center;
        final double floorRadius;
        final double radius;
        final int depth;
        final int clears;
        final int baseY;
        final double phase1;
        final double phase2;
        final RandomSource random;
        /** Its columns, nearest the middle first: (dx, dz) packed, and how far out. */
        final int[] columns;
        final float[] distances;
        int next;
        int removed;

        Ditch(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, double floorRadius, double radius, int depth, int clears) {
            this.level = level;
            this.breaker = breaker;
            this.center = center;
            this.floorRadius = floorRadius;
            this.radius = radius;
            this.depth = depth;
            this.clears = clears;
            this.baseY = Mth.floor(center.y + 0.01);
            this.random = level.getRandom();
            this.phase1 = this.random.nextDouble() * Mth.TWO_PI;
            this.phase2 = this.random.nextDouble() * Mth.TWO_PI;
            int reach = Mth.ceil(radius * 1.1) + RIM;
            int cx = Mth.floor(center.x);
            int cz = Mth.floor(center.z);
            List<double[]> cols = new ArrayList<>();
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    double dx = x + 0.5 - center.x;
                    double dz = z + 0.5 - center.z;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= reach) {
                        cols.add(new double[]{d, x - cx, z - cz});
                    }
                }
            }
            cols.sort((a, b) -> Double.compare(a[0], b[0]));
            this.columns = new int[cols.size()];
            this.distances = new float[cols.size()];
            for (int i = 0; i < cols.size(); i++) {
                double[] c = cols.get(i);
                this.columns[i] = ((int) c[1] & 0xFFFF) << 16 | ((int) c[2] & 0xFFFF);
                this.distances[i] = (float) c[0];
            }
        }

        /** Digs on, about {@code budget} blocks' worth; returns whether it's dug. */
        boolean run(int budget) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int cx = Mth.floor(this.center.x);
            int cz = Mth.floor(this.center.z);
            int work = 0;
            while (this.next < this.columns.length && work < budget) {
                int packed = this.columns[this.next];
                double d = this.distances[this.next];
                this.next++;
                int x = cx + (short) (packed >> 16);
                int z = cz + (short) packed;
                double angle = Math.atan2(z + 0.5 - this.center.z, x + 0.5 - this.center.x);
                double edge = this.radius * (1.0 + 0.06 * Math.sin(3.0 * angle + this.phase1) + 0.04 * Math.sin(7.0 * angle + this.phase2));
                work++;
                if (d > edge + RIM || !this.level.isLoaded(pos.set(x, this.baseY, z))) {
                    continue;
                }
                if (d > edge) {
                    if (this.random.nextFloat() < 0.7F * (1.0F - (float) ((d - edge) / RIM))) {
                        heap(this.level, this.breaker, x, z, this.baseY, this.random);
                    }
                    continue;
                }
                double f = d <= this.floorRadius ? 0.0 : Math.min(1.0, (d - this.floorRadius) / Math.max(1.0, edge - this.floorRadius));
                int dug = (int) Math.round(this.depth * (1.0 - f * f * (3.0 - 2.0 * f)));
                this.removed += ditchColumn(this.level, this.breaker, x, z, this.baseY + this.clears, this.baseY - dug, this.random);
                work += this.depth + this.clears;
            }
            return this.next >= this.columns.length;
        }
    }

    /** One column of a ditch: everything from what stands on it down to {@code floor} (its new ground) goes. */
    private static int ditchColumn(ServerLevel level, @Nullable LivingEntity breaker, int x, int z, int clearTo, int floor, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int top = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, clearTo);
        for (int y = top; y >= floor - 1; y--) {
            if (!level.getFluidState(pos.set(x, y, z)).isEmpty()) {
                return 0;
            }
        }
        int removed = 0;
        for (int y = top; y >= floor; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (!state.isAir() && canBreak(level, pos, state, breaker)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                removed++;
            }
        }
        if (removed > 0) {
            letIn(level, x, z, floor, top);
        }
        BlockState ground = level.getBlockState(pos.set(x, floor - 1, z));
        if (removed > 0 && ground.isCollisionShapeFullBlock(level, pos) && random.nextInt(5) < 3 && canBreak(level, pos, ground, breaker)) {
            level.setBlock(pos, rubble(random), FLAGS);
        }
        return removed;
    }

    /** Earth thrown out of a ditch, heaped on the ground round its rim (where there's ground to heap it on). */
    private static void heap(ServerLevel level, @Nullable LivingEntity breaker, int x, int z, int baseY, RandomSource random) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(y - baseY) > 4) {
            return;
        }
        BlockState below = level.getBlockState(pos.set(x, y - 1, z));
        if (!isGround(below) || !below.getFluidState().isEmpty() || !below.isCollisionShapeFullBlock(level, pos)
                || !canBreak(level, pos, below, breaker)) {
            return;
        }
        BlockState above = level.getBlockState(pos.set(x, y, z));
        if (above.isAir() || above.canBeReplaced()) {
            level.setBlock(pos, random.nextInt(3) == 0 ? rubble(random) : Blocks.COARSE_DIRT.defaultBlockState(), FLAGS);
        }
    }

    // ------------------------------------------------------------------ the atomic blast

    /**
     * The atomic breath's impact: a crater of radius {@code crater} and, out to {@code radius}, a blast wave that
     * flattens trees and buildings and scorches the ground; out to {@code ruins}, what it leaves standing is left in
     * ruins. It races outwards from the impact.
     */
    public static void atomicBlast(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, int crater, int radius, int ruins) {
        atomicBlast(level, breaker, center, crater, radius, ruins, -1);
    }

    /** The same, its crater no deeper than {@code maxDepth} blocks below {@code center} (-1: its bowl as deep as it is). */
    public static void atomicBlast(ServerLevel level, @Nullable LivingEntity breaker, Vec3 center, int crater, int radius, int ruins,
                                   int maxDepth) {
        if (crater <= 0 && radius <= 0 && ruins <= 0) {
            return;
        }
        int scorch = Math.max(crater, radius);
        WAVES.add(new BlastWave(level, breaker, BlockPos.containing(center), crater, scorch, Math.max(scorch, ruins), maxDepth));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (!WAVES.isEmpty()) {
            int budget = share(Config.DESTRUCTION_BUDGET.get(), WAVES.stream().filter(wave -> wave.level == level).count());
            WAVES.removeIf(wave -> wave.level == level && wave.tick(budget));
        }
        if (!SWEEPS.isEmpty()) {
            SWEEPS.removeIf(sweep -> sweep.level == level && (sweep.run(TailSweep.PER_TICK) >= 0 && sweep.done()));
        }
        if (!DITCHES.isEmpty()) {
            int budget = share(Math.min(Ditch.BUDGET, Config.DESTRUCTION_BUDGET.get()), DITCHES.stream().filter(ditch -> ditch.level == level).count());
            DITCHES.removeIf(ditch -> ditch.level == level && ditch.run(budget));
        }
        if (!SHATTERS.isEmpty()) {
            SHATTERS.removeIf(shatter -> shatter.level == level && shatter.tick());
        }
    }

    /** What each of {@code among} going on at once gets of a tick's {@code budget}: several take longer, not more of the tick. */
    public static int share(int budget, long among) {
        return (int) Math.max(1000L, budget / Math.max(1L, among));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WAVES.clear();
        RINGS.clear();
        SWEEPS.clear();
        DITCHES.clear();
        SHATTERS.clear();
    }

    /**
     * For the game tests, as each one ends: the blast waves still spreading through {@code level} stop. (A blast's
     * ruins run out 100 blocks over a few seconds, on their own: left to it, it wrecks whichever test comes next nearby.)
     */
    public static void stopBlasts(ServerLevel level) {
        WAVES.removeIf(wave -> wave.level == level);
        SWEEPS.removeIf(sweep -> sweep.level == level);
        DITCHES.removeIf(ditch -> ditch.level == level);
        SHATTERS.removeIf(shatter -> shatter.level == level);
        Collapse.stop(level);
        Aftermath.clear(level);
        BreathTrench.stop(level);       // (and the trench his breath was still digging)
    }

    // ------------------------------------------------------------------ a roar shatters glass

    private static final List<Shatter> SHATTERS = new ArrayList<>();

    /** Glass (forge:glass: clear, stained, tinted) and glass panes (forge:glass_panes), any mod's. */
    public static boolean isGlass(BlockState state) {
        return state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
    }

    /**
     * A roar (Godzilla's, King Ghidorah's, a player's playing as either): every block of glass and pane of glass within
     * {@code radius} blocks of the one roaring shatters, the nearest first, the shock running out from him at
     * {@link Shatter#SPEED} blocks a tick. Measured from the nearest point of a line {@code height} blocks up from
     * {@code feet} (his whole height: windows up at his head as well as down at his feet). Only loaded chunks are
     * looked at, and a chunk section without glass in it isn't read at all. {@code breaker} is whoever roared (block
     * protection asks about them); returns how many will shatter.
     */
    public static int shatterGlass(ServerLevel level, Vec3 feet, double height, double radius, @Nullable LivingEntity breaker) {
        if (radius <= 0.0) {
            return 0;
        }
        List<long[]> found = new ArrayList<>();      // (position, squared distance)
        double r2 = radius * radius;
        int x0 = Mth.floor(feet.x - radius) >> 4;
        int x1 = Mth.floor(feet.x + radius) >> 4;
        int z0 = Mth.floor(feet.z - radius) >> 4;
        int z1 = Mth.floor(feet.z + radius) >> 4;
        double bottom = feet.y;
        double top = feet.y + height;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                net.minecraft.world.level.chunk.LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    net.minecraft.world.level.chunk.LevelChunkSection section = sections[i];
                    int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (section.hasOnlyAir() || baseY + 16 < bottom - radius || baseY > top + radius
                            || !section.maybeHas(Destruction::isGlass)) {
                        continue;
                    }
                    for (int y = 0; y < 16; y++) {
                        double wy = baseY + y + 0.5;
                        double dy = wy < bottom ? bottom - wy : wy > top ? wy - top : 0.0;
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                if (!isGlass(section.getBlockState(x, y, z))) {
                                    continue;
                                }
                                double dx = (cx << 4) + x + 0.5 - feet.x;
                                double dz = (cz << 4) + z + 0.5 - feet.z;
                                double d2 = dx * dx + dz * dz + dy * dy;
                                if (d2 <= r2) {
                                    found.add(new long[]{pos.set((cx << 4) + x, baseY + y, (cz << 4) + z).asLong(), (long) d2});
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!found.isEmpty()) {
            found.sort((a, b) -> Long.compare(a[1], b[1]));
            SHATTERS.add(new Shatter(level, breaker, found));
        }
        return found.size();
    }

    /** A roar's shock, running out through the glass it found: nearest first, as far each tick as the shock has gone. */
    private static final class Shatter {
        /** Blocks the shock runs out per tick (sound: 17 a tick; a little slower, so it's seen to spread). */
        static final double SPEED = 10.0;
        /** At most this many panes a tick (a glass tower then takes a few ticks more). */
        static final int BUDGET = 400;

        final ServerLevel level;
        @Nullable
        final LivingEntity breaker;
        final List<long[]> glass;
        int next;
        int age;

        Shatter(ServerLevel level, @Nullable LivingEntity breaker, List<long[]> glass) {
            this.level = level;
            this.breaker = breaker;
            this.glass = glass;
        }

        /** Shatters what the shock has reached this tick; whether it's all gone. */
        boolean tick() {
            double reach = ++this.age * SPEED;
            double reach2 = reach * reach;
            int done = 0;
            while (this.next < this.glass.size() && done < BUDGET && this.glass.get(this.next)[1] <= reach2) {
                BlockPos pos = BlockPos.of(this.glass.get(this.next++)[0]);
                BlockState state = this.level.getBlockState(pos);
                if (isGlass(state) && canBreak(this.level, pos, state, this.breaker)) {
                    this.level.destroyBlock(pos, false, this.breaker);   // (the glass-breaking sound and shards)
                    done++;
                }
            }
            return this.next >= this.glass.size();
        }
    }

    /** A disc's columns by how far out they are ((dx, dz) packed into an int), and their distances. */
    public record Rings(int[] columns, float[] distances) {
    }

    /** The last few blasts' (tens of thousands of columns to sort, and the same for every blast of a size). */
    private static final java.util.Map<Integer, Rings> RINGS = new java.util.LinkedHashMap<>(8, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<Integer, Rings> eldest) {
            return size() > 4;
        }
    };

    public static Rings rings(int radius) {
        return RINGS.computeIfAbsent(radius, r -> {
            long[] sorted = new long[(2 * r + 1) * (2 * r + 1)];
            int n = 0;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    long d2 = (long) dx * dx + (long) dz * dz;
                    if (d2 <= (long) r * r) {
                        sorted[n++] = d2 << 32 | (dx & 0xFFFFL) << 16 | dz & 0xFFFFL;
                    }
                }
            }
            Arrays.sort(sorted, 0, n);
            int[] columns = new int[n];
            float[] distances = new float[n];
            for (int i = 0; i < n; i++) {
                columns[i] = (int) sorted[i];
                distances[i] = (float) Math.sqrt(sorted[i] >>> 32);
            }
            return new Rings(columns, distances);
        });
    }

    private static final class BlastWave {
        /** Blocks the wave front advances per tick. */
        private static final double SPEED = 4.0;
        final ServerLevel level;
        @Nullable
        final LivingEntity breaker;
        final BlockPos center;
        final int crater;
        /** Out to here the wave knocks things down; beyond it, out to {@link #radius}, it leaves them in ruins. */
        final int scorch;
        final int radius;
        /** The crater's floor goes no deeper than this below the center (-1: no limit but its bowl's). */
        final int maxDepth;
        /** Columns sorted by distance from the center: (dx, dz) packed into an int, and their distances. */
        final int[] columns;
        final float[] distances;
        final RandomSource random;
        /** (its crater's edge no perfect circle) */
        final double ragged1;
        final double ragged2;
        /** Trees it's knocked over (so many: the rest just go). */
        int felled;
        int next;
        double front;

        BlastWave(ServerLevel level, @Nullable LivingEntity breaker, BlockPos center, int crater, int scorch, int radius, int maxDepth) {
            this.level = level;
            this.maxDepth = maxDepth;
            this.breaker = breaker;
            this.center = center;
            this.crater = crater;
            this.scorch = scorch;
            this.radius = radius;
            this.random = level.getRandom();
            this.ragged1 = this.random.nextDouble() * Mth.TWO_PI;
            this.ragged2 = this.random.nextDouble() * Mth.TWO_PI;
            Rings rings = rings(radius);
            this.columns = rings.columns();
            this.distances = rings.distances();
        }

        /** Goes on, about {@code budget} block checks' worth; returns true when finished. */
        boolean tick(int budget) {
            this.front += SPEED;
            int work = 0;
            while (this.next < this.columns.length && this.distances[this.next] <= this.front && work < budget) {
                int packed = this.columns[this.next];
                int dx = (short) (packed >> 16);
                int dz = (short) packed;
                float d = this.distances[this.next];
                this.next++;
                int x = this.center.getX() + dx;
                int z = this.center.getZ() + dz;
                if (!this.level.isLoaded(new BlockPos(x, this.center.getY(), z))) {
                    continue;
                }
                double angle = Math.atan2(dz, dx);
                double edge = this.crater * (0.93 + 0.05 * Math.sin(3.0 * angle + this.ragged1) + 0.02 * Math.sin(7.0 * angle + this.ragged2));
                work += d < edge ? craterColumn(x, z, d, edge) : d <= this.scorch ? blastColumn(x, z, d) : ruinColumn(x, z, d);
            }
            return this.next >= this.columns.length;
        }

        /** Inside the crater: everything goes, down to a bowl-shaped floor of scorched rubble. */
        private int craterColumn(int x, int z, float d, double edge) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int surface = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (!this.level.getFluidState(pos.set(x, surface, z)).isEmpty()) {
                return 1; // lakes and the sea keep their bed
            }
            double f = d / edge;
            int floor = this.center.getY() - (int) Math.round(this.crater * 0.45 * Math.sqrt(Math.max(0.0, 1.0 - f * f)));
            if (this.maxDepth >= 0) {
                floor = Math.max(floor, this.center.getY() - this.maxDepth);   // (a shallow crater: no deeper than that)
            }
            // Everything inside the fireball goes (tall buildings and hills above it are left standing).
            int top = Math.min(surface, this.center.getY() + this.crater * 3 / 2);
            int work = 1;
            for (int y = top; y > floor; y--) {
                BlockState state = this.level.getBlockState(pos.set(x, y, z));
                work++;
                if (state.isAir()) {
                    continue;
                }
                if (!state.getFluidState().isEmpty()) {
                    return work;
                }
                if (canBreak(this.level, pos, state, this.breaker)) {
                    this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                }
            }
            letIn(this.level, x, z, floor + 1, Math.min(top, this.center.getY() + 2));
            BlockState ground = this.level.getBlockState(pos.set(x, floor, z));
            if (!ground.isAir() && ground.getFluidState().isEmpty() && canBreak(this.level, pos, ground, this.breaker)) {
                this.level.setBlock(pos, scorched(f), FLAGS);
                if (this.random.nextInt(14) == 0) {
                    setFire(pos.setY(floor + 1));
                }
            }
            return work;
        }

        /** The blast wave: trees and buildings are knocked down (fewer further out), grass is scorched, fires start. */
        private int blastColumn(int x, int z, float d) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            double f = (d - this.crater) / Math.max(1.0, this.scorch - this.crater);
            double chance = Math.pow(1.0 - f, 1.6);
            int top = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            int work = 1;
            for (int y = top; y > top - 40; y--) {
                BlockState state = this.level.getBlockState(pos.set(x, y, z));
                work++;
                if (state.isAir()) {
                    continue;
                }
                if (!state.getFluidState().isEmpty()) {
                    break;
                }
                if (isGround(state)) {
                    if (this.random.nextDouble() < chance) {
                        BlockState burnt = scorch(state, chance > 0.6 && this.random.nextInt(3) == 0);
                        if (burnt != null && canBreak(this.level, pos, state, this.breaker)) {
                            this.level.setBlock(pos, burnt, FLAGS);
                        }
                    }
                    if (this.random.nextDouble() < chance * 0.05) {
                        setFire(pos.setY(y + 1));
                    }
                    break;
                }
                if (state.is(BlockTags.LOGS) && this.felled < 24 && this.random.nextInt(6) == 0) {
                    BlockPos.MutableBlockPos foot = pos.mutable();
                    while (this.level.getBlockState(foot.move(Direction.DOWN)).is(BlockTags.LOGS) && y - foot.getY() < 32) {
                    }
                    int went = Collapse.fellTree(this.level, this.breaker, foot.above(),
                            new Vec3(x - this.center.getX(), 0.0, z - this.center.getZ()));
                    if (went > 0) {
                        this.felled++;
                        work += went;
                        continue;
                    }
                }
                // Plants, trees and buildings. Obsidian-strength blocks survive.
                float hardness = state.getDestroySpeed(this.level, pos);
                double resist = hardness < 0.0F || hardness > 20.0F ? 0.0 : hardness < 3.5F ? 1.0 : 0.35;
                if (!canBreak(this.level, pos, state, this.breaker)) {
                    continue;
                }
                if (this.random.nextDouble() < chance * resist) {
                    this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                } else {
                    ruin(pos, state, 1.0);   // what's left standing is a ruin
                }
            }
            return work;
        }

        /**
         * Beyond the blast wave's reach: trees and buildings are left standing, but in ruins (less so further out), the
         * grass dead and scorched in patches.
         */
        private int ruinColumn(int x, int z, float d) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            double f = (d - this.scorch) / Math.max(1.0, this.radius - this.scorch);
            double intensity = 0.3 + 0.7 * Math.pow(1.0 - f, 1.3);
            int top = this.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            int work = 1;
            for (int y = top; y > top - 40; y--) {
                BlockState state = this.level.getBlockState(pos.set(x, y, z));
                work++;
                if (state.isAir()) {
                    continue;
                }
                if (!state.getFluidState().isEmpty()) {
                    break;
                }
                if (!canBreak(this.level, pos, state, this.breaker)) {
                    if (isGround(state)) {
                        break;
                    }
                    continue;
                }
                if (isGround(state)) {
                    if (this.random.nextDouble() < intensity * 0.6) {
                        BlockState burnt = scorch(state, false);   // (no gravel: nothing out here that could fall and drop)
                        if (burnt != null) {
                            this.level.setBlock(pos, burnt, FLAGS);
                        }
                    }
                    if (this.random.nextDouble() < intensity * 0.012) {
                        setFire(pos.setY(y + 1));
                    }
                    break;
                }
                ruin(pos, state, intensity);
            }
            return work;
        }

        /**
         * A block of a tree or building the blast has passed over, ruined: leaves burnt away and trunks charred, plants and
         * crops dead, glass blown in, cloth burnt, wooden walls and roofs holed and charred, stonework cracked and holed,
         * now and then a fire. Doors and beds are left (half of one would be left floating). {@code intensity}, 0 to 1:
         * how badly.
         */
        private void ruin(BlockPos pos, BlockState state, double intensity) {
            RandomSource r = this.random;
            BlockState to = null;
            if (state.is(BlockTags.LEAVES)) {
                to = r.nextDouble() < 0.5 + 0.5 * intensity ? Blocks.AIR.defaultBlockState() : null;
            } else if (state.is(BlockTags.LOGS)) {
                to = r.nextDouble() < 0.12 * intensity ? Blocks.AIR.defaultBlockState()
                        : r.nextDouble() < 0.4 + 0.6 * intensity ? charred(state) : null;
            } else if (state.is(BlockTags.CROPS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.FLOWERS)
                    || (state.canBeReplaced() && !state.is(Blocks.FIRE))) {
                to = r.nextInt(4) == 0 && state.is(BlockTags.FLOWERS) ? Blocks.DEAD_BUSH.defaultBlockState() : Blocks.AIR.defaultBlockState();
            } else if (state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES) || state.is(BlockTags.WOOL)
                    || state.is(BlockTags.WOOL_CARPETS) || state.is(Blocks.HAY_BLOCK) || state.is(BlockTags.BANNERS)) {
                to = Blocks.AIR.defaultBlockState();
            } else if (state.is(BlockTags.DOORS) || state.is(BlockTags.BEDS)) {
                return;
            } else if (state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS)
                    || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.FENCE_GATES)) {
                double roll = r.nextDouble();
                to = roll < 0.15 + 0.4 * intensity ? Blocks.AIR.defaultBlockState()
                        : roll < 0.3 + 0.55 * intensity && state.is(BlockTags.PLANKS) ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : null;
                if (to == null && r.nextDouble() < 0.02 * intensity) {
                    setFire(pos.above());
                }
            } else if (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS)) {
                double roll = r.nextDouble();
                to = roll < 0.1 * intensity ? Blocks.AIR.defaultBlockState() : roll < 0.25 * intensity ? Blocks.COBBLESTONE.defaultBlockState()
                        : roll < 0.8 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : null;
            } else if (state.is(Blocks.COBBLESTONE) || state.is(Blocks.BRICKS) || state.is(Tags.Blocks.COBBLESTONE)) {
                to = r.nextDouble() < 0.2 * intensity ? Blocks.AIR.defaultBlockState() : null;
            } else if (state.getDestroySpeed(this.level, pos) >= 0.0F && state.getDestroySpeed(this.level, pos) < 20.0F) {
                to = r.nextDouble() < 0.12 * intensity ? Blocks.AIR.defaultBlockState() : null;   // anything else built: holed
            }
            if (to != null) {
                this.level.setBlock(pos, to, FLAGS);
            }
        }

        /** A trunk burnt black, its grain (axis) kept. */
        private static BlockState charred(BlockState log) {
            BlockState basalt = Blocks.BASALT.defaultBlockState();
            return log.hasProperty(BlockStateProperties.AXIS) ? basalt.setValue(BlockStateProperties.AXIS, log.getValue(BlockStateProperties.AXIS)) : basalt;
        }

        private void setFire(BlockPos pos) {
            if (this.level.getBlockState(pos).isAir() && this.level.getBlockState(pos.below()).isFaceSturdy(this.level, pos.below(), Direction.UP)) {
                this.level.setBlock(pos, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        private BlockState scorched(double f) {
            int roll = this.random.nextInt(20);
            if (f < 0.5 && roll < 2) {
                return Blocks.MAGMA_BLOCK.defaultBlockState();
            } else if (roll < 8) {
                return Blocks.COARSE_DIRT.defaultBlockState();
            } else if (roll < 12) {
                return Blocks.BLACKSTONE.defaultBlockState();
            } else if (roll < 15) {
                return Blocks.BASALT.defaultBlockState();
            } else if (roll < 18) {
                return Blocks.GRAVEL.defaultBlockState();
            }
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }

        @Nullable
        private static BlockState scorch(BlockState state, boolean rubble) {
            if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM) || state.is(Blocks.DIRT)
                    || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.DIRT_PATH)) {
                return rubble ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            }
            if (state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.ICE)) {
                return Blocks.AIR.defaultBlockState();
            }
            return null;
        }
    }

    /**
     * Natural ground: where the blast wave stops digging down a column, and what Godzilla and the Odo Island Monster
     * climb rather than break. Only the rock as the world makes it: polished stone, bricks, tiles, cut and smooth
     * sandstone and the like are built (forge:stone and forge:sandstone count some of those as stone).
     */
    static boolean isGround(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(Tags.Blocks.SAND) || state.is(Tags.Blocks.GRAVEL) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Tags.Blocks.ORES) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK)
                || state.is(BlockTags.ICE) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND) || state.is(Blocks.BEDROCK) || state.is(Blocks.MUD)
                || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.END_STONE)
                || state.is(Blocks.SOUL_SAND) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.INFESTED_STONE) || state.is(Blocks.INFESTED_DEEPSLATE);
    }

    /**
     * What Godzilla's blows break besides what's built ({@link GodzillaEntity#isBuilt}): the rest of Minecraft's Building
     * Blocks, though the world makes them too (logs and wood, stripped or not; stone, granite, diorite, andesite, tuff and
     * deepslate; sandstone and red sandstone; basalt and blackstone; end stone), terracotta of every colour (glazed too),
     * and mud (mud, packed mud, mud bricks, muddy mangrove roots). Not dirt, sand, gravel and the like: the ground proper.
     */
    public static boolean isBuildingBlock(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.getBlock() instanceof GlazedTerracottaBlock || state.is(Blocks.MUD) || state.is(Blocks.PACKED_MUD)
                || state.is(Blocks.MUD_BRICKS) || state.is(Blocks.MUD_BRICK_SLAB) || state.is(Blocks.MUD_BRICK_STAIRS)
                || state.is(Blocks.MUD_BRICK_WALL) || state.is(Blocks.MUDDY_MANGROVE_ROOTS) || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE) || state.is(Blocks.END_STONE)
                || state.is(Blocks.INFESTED_STONE) || state.is(Blocks.INFESTED_DEEPSLATE);
    }

    /** Whether Godzilla's blows (claws, jaws, tail) break this: what's built, and the rest of the Building Blocks. */
    public static boolean godzillaBreaks(BlockState state) {
        return GodzillaEntity.isBuilt(state) || !state.isAir() && state.getFluidState().isEmpty() && isBuildingBlock(state);
    }

    /**
     * A block of a building Godzilla hits comes away and topples: a solid block flies off as a falling block, thrown
     * along {@code push}, and lands as rubble wherever it comes down (nothing drops). Anything else, and solid blocks once
     * {@code budget} is used up, just breaks (with Minecraft's own break effects, which a physics mod can pick up).
     * Returns whether it toppled.
     */
    static boolean topple(ServerLevel level, BlockPos pos, BlockState state, Vec3 push, boolean budget) {
        Collapse.Material made = Collapse.Material.of(state);
        RandomSource random = level.getRandom();
        // (glass only ever shatters; half of concrete cracks to pieces where it is)
        if (budget && made != Collapse.Material.GLASS && (made != Collapse.Material.CONCRETE || random.nextBoolean()) && state.isCollisionShapeFullBlock(level, pos) && !state.hasBlockEntity() && state.getFluidState().isEmpty()) {
            FallingBlockEntity block = FallingBlockEntity.fall(level, pos, state);
            block.dropItem = false;
            double loose = made == Collapse.Material.WOOD ? 0.12 : 0.03;       // (splinters scatter, stone goes where it's sent)
            block.setDeltaMovement(push.x * made.flung + random.nextGaussian() * loose, push.y * made.flung, push.z * made.flung + random.nextGaussian() * loose);
            block.hurtMarked = true;
            return true;
        }
        level.destroyBlock(pos, false);
        return false;
    }

    /**
     * Godzilla's claws (or jaws) rake through what's built (and the rest of the Building Blocks: {@link #godzillaBreaks})
     * within {@code radius} of {@code center}: solid blocks topple along {@code push}, the rest breaks (the ground and
     * liquids are left; nothing drops).
     */
    static void tearThrough(ServerLevel level, LivingEntity breaker, Vec3 center, double radius, Vec3 push) {
        int r = Mth.ceil(radius);
        BlockPos middle = BlockPos.containing(center);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int toppled = 0;
        int trees = 0;
        boolean broke = false;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 > radius * radius) {
                        continue;
                    }
                    pos.set(middle.getX() + dx, middle.getY() + dy, middle.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!godzillaBreaks(state) || !canBreak(level, pos, state, breaker)) {
                        continue;
                    }
                    if (d2 > radius * radius * 0.45 && Collapse.Material.of(state) == Collapse.Material.METAL) {
                        continue;       // (iron only gives where he's got hold of it)
                    }
                    if (state.is(BlockTags.LOGS) && trees < 4 && Collapse.fellTree(level, breaker, pos.immutable(), push) > 0) {
                        trees++;
                        continue;
                    }
                    broke = true;
                    if (topple(level, pos, state, push, toppled < 60)) {
                        toppled++;
                    }
                }
            }
        }
        if (broke) {
            Collapse.undermined(level, breaker, new AABB(center, center).inflate(radius), push);
        }
    }

    /**
     * Godzilla's tail sweeps round him, low: what's built between {@code inner} and {@code outer} blocks from
     * {@code center} (horizontally), from his feet up to {@code height} above them, is knocked away, flung outwards and
     * round the way the tail goes. Returns how many blocks it took.
     */
    static int tailSweep(ServerLevel level, LivingEntity breaker, Vec3 center, double inner, double outer, int height) {
        return tailSweep(level, breaker, center, inner, outer, height, false);
    }

    /**
     * The same; {@code everything}: not only what's built but every block there (above the ground he stands on: his
     * feet's row and up), the ground of a hill, trees and all (Minus Zero's tail strike), but liquids and what can't
     * be broken (bedrock). Nearest him first; the first few hundred break with their effects, the rest just go. A
     * sweep through more than {@link TailSweep#FIRST} blocks (into a hillside) goes on over the next ticks,
     * {@link TailSweep#PER_TICK} a tick, outwards, until all of it is cleared.
     */
    static int tailSweep(ServerLevel level, LivingEntity breaker, Vec3 center, double inner, double outer, int height, boolean everything) {
        TailSweep sweep = new TailSweep(level, breaker, center, inner, outer, height, everything);
        int taken = sweep.run(everything ? TailSweep.FIRST : 1500);
        if (everything && !sweep.done()) {
            SWEEPS.add(sweep);
        }
        return taken;
    }

    private static final List<TailSweep> SWEEPS = new ArrayList<>();

    private static final class TailSweep {
        /** Blocks a sweep takes at once, as the tail hits... */
        static final int FIRST = 20000;
        /** ...and each tick after that, if there's more. */
        static final int PER_TICK = 8000;

        final ServerLevel level;
        final LivingEntity breaker;
        final boolean everything;
        final int cx;
        final int cz;
        final int y0;
        final int height;
        final double outer;
        final List<int[]> columns = new ArrayList<>();
        int trees;
        int next;
        int taken;
        int toppled;

        TailSweep(ServerLevel level, LivingEntity breaker, Vec3 center, double inner, double outer, int height, boolean everything) {
            this.level = level;
            this.breaker = breaker;
            this.everything = everything;
            this.cx = Mth.floor(center.x);
            this.cz = Mth.floor(center.z);
            this.y0 = Mth.floor(center.y);
            this.height = height;
            this.outer = outer;
            int r = Mth.ceil(outer);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 <= outer * outer && d2 >= inner * inner) {
                        this.columns.add(new int[] {dx, dz, d2});
                    }
                }
            }
            this.columns.sort((a, b) -> Integer.compare(a[2], b[2]));
        }

        boolean done() {
            return this.next >= this.columns.size();
        }

        /** Up to {@code budget} more blocks (whole columns, nearest first); how many it took. */
        int run(int budget) {
            LivingEntity by = this.breaker.isRemoved() ? null : this.breaker;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int now = 0;
            while (!done() && now < budget) {
                int[] column = this.columns.get(this.next++);
                int dx = column[0];
                int dz = column[1];
                if (!this.level.hasChunkAt(pos.set(this.cx + dx, this.y0, this.cz + dz))) {
                    continue;
                }
                double d = Math.sqrt(column[2]);
                Vec3 push = new Vec3(dx / d * 1.2 - dz / d * 0.8, 0.6, dz / d * 1.2 + dx / d * 0.8);
                for (int y = this.y0; y <= this.y0 + this.height; y++) {
                    BlockState state = this.level.getBlockState(pos.set(this.cx + dx, y, this.cz + dz));
                    if (this.everything ? state.isAir() || !state.getFluidState().isEmpty() : !godzillaBreaks(state)) {
                        continue;
                    }
                    if (!canBreak(this.level, pos, state, by)) {
                        continue;
                    }
                    if (state.is(BlockTags.LOGS) && this.trees < 12) {
                        int went = Collapse.fellTree(this.level, by, pos.immutable(), push);
                        if (went > 0) {
                            this.trees++;
                            this.taken++;
                            now += went;
                            continue;
                        }
                    }
                    if (this.everything && this.taken >= 400) {
                        this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                    } else if (topple(this.level, pos, state, push, this.toppled < 60)) {
                        this.toppled++;
                    }
                    this.taken++;
                    now++;
                }
            }
            if (done() && this.taken > 0) {
                Vec3 middle = new Vec3(this.cx + 0.5, this.y0, this.cz + 0.5);
                // (a quarter at a time: what's looked over at once is only so wide)
                for (int i = 0; i < 4; i++) {
                    Vec3 out = new Vec3((i & 1) == 0 ? this.outer : -this.outer, 0.0, (i & 2) == 0 ? this.outer : -this.outer);
                    Collapse.undermined(this.level, by, new AABB(middle, middle.add(out).add(0.0, this.height, 0.0)), out.normalize());
                }
            }
            return now;
        }
    }

    @Nullable
    private static Boolean physicsMod;

    /**
     * Whether Physics Mod (mod id "physicsmod") is installed. It has no API this mod calls: it shows a block broken the
     * vanilla way (Level.destroyBlock: the break sound and particles) as pieces flying under physics, on its own. So with
     * it installed the destruction leaves the breaking to Minecraft (and to it) and adds no particles of its own; the
     * toppling of buildings is this mod's own (falling blocks thrown off a building land as rubble), with or without it.
     */
    public static boolean physicsMod() {
        if (physicsMod == null) {
            net.minecraftforge.fml.ModList mods = net.minecraftforge.fml.ModList.get();
            physicsMod = mods != null && mods.isLoaded("physicsmod");
        }
        return physicsMod;
    }

    /** How far down under a giant's feet what's built (or grows) there is looked for, to be trodden flat. */
    private static final int UNDERFOOT = 24;

    /** What becomes of a block a giant walks through: whether he spares it, or it's dealt with some other way than just broken. */
    @FunctionalInterface
    interface Trodden {
        /** Whether it's been dealt with (toppled, or it's to be left): else it's broken. */
        boolean handled(BlockPos pos, BlockState state);
    }

    /**
     * A giant walking: whatever stands in {@code box} is trodden flat, down to the ground. What's built (houses, walls,
     * roofs, another mod's towers: GodzillaEntity.isBuilt; and what's natural but put up as a house is, {@link #isHousing})
     * wherever it is, even under his feet: he doesn't walk about on rooftops; and trees. Whatever else is in his way goes from
     * {@link #walkFloorY} up. The lie of the land he climbs ({@code climbs}): natural ground with more of it behind and beside
     * it is a hill, and is left; a mere wall of earth or rock is no hill. Not climbing (King Ghidorah; or he can't get up it),
     * he goes through that too.
     *
     * @param maxY   as high as he stands
     * @param cap    how many blocks at most, each time
     * @param special what else might become of a block, or null
     * @return how many blocks went
     */
    static int trample(ServerLevel level, LivingEntity breaker, AABB box, int maxY, boolean climbs, int cap, @Nullable Trodden special) {
        int feet = Mth.floor(breaker.getY() + 0.01);
        int from = walkFloorY(breaker);
        boolean standing = breaker.onGround() || breaker.isInWater();      // (flying over a town, he doesn't tread on it)
        int gone = 0;
        int trees = 0;
        boolean broke = false;
        Vec3 on = Vec3.directionFromRotation(0.0F, breaker.yBodyRot);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = Mth.floor(box.minX);
        int minZ = Mth.floor(box.minZ);
        int wide = Mth.floor(box.maxX) - minX + 1;
        int deep = Mth.floor(box.maxZ) - minZ + 1;
        // (column by column: from how low what stands there goes, and up to where the land's left)
        int[] bottoms = new int[wide * deep];
        int[] lands = new int[wide * deep];
        int lowest = Integer.MAX_VALUE;
        for (int i = 0; i < bottoms.length; i++) {
            int x = minX + i / deep;
            int z = minZ + i % deep;
            bottoms[i] = Integer.MAX_VALUE;
            if (level.hasChunk(x >> 4, z >> 4)) {
                int ground = landUnder(level, x, z, feet);
                int land = ground;
                if (climbs && ground >= feet) {
                    while (land < maxY && isHill(level, x, land + 1, z, land + 1 > feet + 1 && (land < feet + 8 || (land & 1) == 0))) {
                        land++;
                    }
                }
                // (at his feet and up; under them what's hollow, a house he's standing on, and what's left of its walls or a
                // lamp post, but not a road or a paved square)
                int low = ground == Integer.MIN_VALUE ? feet - UNDERFOOT : ground + 1;
                int bottom = low < feet && (!standing || !isHollow(level, x, z, low, feet - 1)
                        && (low == feet - 1 || isPaved(level, x, z, feet - 1))) ? feet : low;
                bottoms[i] = Math.max(bottom, level.getMinBuildHeight());
                lands[i] = land;
                lowest = Math.min(lowest, bottoms[i]);
            }
        }
        // (from his feet up, all of it at once: whatever's over the cap is what's highest, not what's in front of him)
        rows:
        for (int y = lowest; y <= maxY; y++) {
            for (int i = 0; i < bottoms.length; i++) {
                if (y < bottoms[i] || y <= lands[i]) {
                    continue;
                }
                BlockState state = level.getBlockState(pos.set(minX + i / deep, y, minZ + i % deep));
                if (state.isAir() || state.getBlock() instanceof LiquidBlock || state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
                    continue;
                }
                if (!GodzillaEntity.isBuilt(state) && (y < from || y <= feet) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)
                        && !isHousing(level, pos.getX(), y, pos.getZ(), state)) {
                    continue;       // (the grass he treads on; the land, below walkBreaksFromY)
                }
                if (!canBreak(level, pos, state, breaker) || special != null && special.handled(pos, state)) {
                    continue;
                }
                if (state.is(BlockTags.LOGS) && trees < 6) {
                    int went = Collapse.fellTree(level, breaker, pos.immutable(), on);
                    if (went > 0) {
                        trees++;
                        gone += went;
                        if (gone >= cap) {
                            break rows;
                        }
                        continue;
                    }
                }
                broke |= GodzillaEntity.isBuilt(state);
                if (gone % 4 == 0 || physicsMod()) {
                    level.destroyBlock(pos, false, breaker);
                } else {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                }
                if (++gone >= cap) {
                    break rows;
                }
            }
        }
        if (broke) {
            Collapse.undermined(level, breaker, box.setMinY(lowest).setMaxY(maxY + 1.0), on);
        }
        return gone;
    }

    /** The top of the ground a column stands on, from just over {@code feet} down (two of ground, one on the other), or MIN_VALUE. */
    static int landUnder(ServerLevel level, int x, int z, int feet) {
        boolean above = isLand(level, x, feet + 1, z);
        for (int y = feet; y >= Math.max(feet - UNDERFOOT, level.getMinBuildHeight()); y--) {
            boolean here = isLand(level, x, y, z);
            if (here && (above || y == level.getMinBuildHeight() || isLand(level, x, y - 1, z))) {
                // (a block of it just over his feet: the row he steps up onto without noticing)
                return above ? y + 1 : y;
            }
            above = here;
        }
        return Integer.MIN_VALUE;
    }

    /** Natural ground that's lying there, not made into a house. */
    private static boolean isLand(ServerLevel level, int x, int y, int z) {
        BlockState state = level.getBlockState(new BlockPos(x, y, z));
        return isGround(state) && !isHousing(level, x, y, z, state);
    }

    /** As thick as a house's wall may be, and as many blocks as there may be of one on a level within two of any of them. */
    private static final int WALL = 2;
    private static final int WALL_ROUND = 8;

    /**
     * Whether rock, terracotta, sandstone, snow or ice, all of which lie about in the world too, stands here as a wall, a
     * post or a roof does: a desert village's houses are sandstone, a savanna's terracotta, an igloo's snow. He'd take them
     * for a hillside, and climb up onto them. (One block thick over the air; or a wall's thickness across; or the corner of
     * one: a hill has more of itself behind it, whichever way it faces.)
     */
    static boolean isHousing(ServerLevel level, int x, int y, int z, BlockState state) {
        if (!isBuildingBlock(state) && !state.is(Blocks.SNOW_BLOCK) && !state.is(BlockTags.ICE)) {
            return false;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState under = level.getBlockState(p.set(x, y - 1, z));
        if (!isGround(under) && under.getFluidState().isEmpty() && !isGround(level.getBlockState(p.set(x, y + 1, z)))) {
            return true;
        }
        if (across(level, x, y, z, 1, 0) <= WALL || across(level, x, y, z, 0, 1) <= WALL) {
            return true;
        }
        int round = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (groundAt(level, p.set(x + dx, y, z + dz)) && ++round > WALL_ROUND) {
                    return false;
                }
            }
        }
        return true;
    }

    /** How many blocks of ground there are in a row through here, one way and the other (no more than {@link #WALL} and one counted). */
    private static int across(ServerLevel level, int x, int y, int z, int dx, int dz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int n = 1;
        for (int way = -1; way <= 1; way += 2) {
            for (int i = 1; i <= WALL && n <= WALL && groundAt(level, p.set(x + dx * way * i, y, z + dz * way * i)); i++) {
                n++;
            }
        }
        return n;
    }

    /** (what isn't loaded is taken for ground: nobody's loading it to look) */
    private static boolean groundAt(ServerLevel level, BlockPos p) {
        return !level.hasChunk(p.getX() >> 4, p.getZ() >> 4) || isGround(level.getBlockState(p));
    }

    /** Whether there's something with nothing under it in a column: a roof, a floor over a room, a bridge, the crown of a tree. */
    private static boolean isHollow(ServerLevel level, int x, int z, int low, int high) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, high, z);
        boolean over = false;
        for (int y = high; y >= Math.max(low, level.getMinBuildHeight()); y--) {
            BlockState state = level.getBlockState(p.setY(y));
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                if (over) {
                    return true;
                }
            } else {
                over = true;
            }
        }
        return false;
    }

    /** Whether something solid goes on level at {@code y}, on three sides at least: a paved square, not a wall or a post. */
    private static boolean isPaved(ServerLevel level, int x, int z, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int sides = 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            p.set(x + d.getStepX() * 2, y, z + d.getStepZ() * 2);
            if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4) || !level.getBlockState(p).isAir()) {
                sides++;
            }
        }
        return sides >= 3;
    }

    /** Whether the ground goes on up here as a hillside does: earth or rock, with more of it on three sides at least. */
    private static boolean isHill(ServerLevel level, int x, int y, int z, boolean wide) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (!isLand(level, x, y, z)) {
            return false;
        }
        if (!wide) {
            return true;
        }
        int sides = 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            p.set(x + d.getStepX() * 2, y, z + d.getStepZ() * 2);
            if (level.hasChunk(p.getX() >> 4, p.getZ() >> 4) && isGround(level.getBlockState(p))) {
                sides++;
            }
        }
        return sides >= 3;
    }

    /** Whether a block may be destroyed; {@code breaker} is the mob doing it, or null for a bomb. */
    static boolean canBreak(ServerLevel level, BlockPos pos, BlockState state, @Nullable LivingEntity breaker) {
        return state.getDestroySpeed(level, pos) >= 0.0F
                && !state.is(BlockTags.WITHER_IMMUNE)
                && !com.npjt25.godzillaminusone.encounter.KaijuEncounterManager.spared(level, pos)
                && (breaker == null || (state.canEntityDestroy(level, pos, breaker) && ForgeEventFactory.onEntityDestroyBlock(breaker, pos, state)));
    }

    private Destruction() {
    }
}
