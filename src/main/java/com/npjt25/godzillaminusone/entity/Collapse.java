package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What a monster has knocked the legs out from under comes down: a moment after he's torn through a building, whatever of
 * it stands on nothing any more (or on far too little) creaks, and falls, from the bottom up, the way he hit it. And
 * trees he cuts down fall over, away from him.
 *
 * <p>One building at most is looked over each tick, {@link #BIGGEST} blocks of it at most, and only near what's just been
 * broken; the fall's collapseBlocksPerTick blocks a tick. What falls breaks nothing else, so it never spreads.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Collapse {
    /** shortcut: a building of more blocks than this is taken to stand; look over it a part a tick if they must fall too. */
    private static final int BIGGEST = 6000;
    /** How many blocks each one still on the ground can bear, in anything of any size. */
    private static final int BEARS = 40;
    private static final int SMALL = 150;
    /** From the blow to its being looked at, and from its first creak to its coming down (ticks). */
    private static final int LATER = 6;
    private static final int CREAKS = 12;
    private static final int WAITING = 32;
    /** How wide a place is looked over at once (blocks). */
    private static final int WIDEST = 48;

    private static final List<Look> LOOKS = new ArrayList<>();
    private static final List<Fall> FALLS = new ArrayList<>();

    /** What a block's made of, as far as how it breaks goes. */
    public enum Material {
        WOOD(1.3), GLASS(1.0), METAL(0.45), CONCRETE(0.8), STONE(0.75), DIRT(0.9), SAND(1.0);

        /** How far it's flung, next to what throws it. */
        final double flung;

        Material(double flung) {
            this.flung = flung;
        }

        public static Material of(BlockState state) {
            var sound = state.getSoundType();
            if (Destruction.isGlass(state) || sound == net.minecraft.world.level.block.SoundType.GLASS) {
                return GLASS;
            }
            if (state.is(BlockTags.SAND) || sound == net.minecraft.world.level.block.SoundType.SAND) {
                return SAND;
            }
            if (state.is(BlockTags.DIRT) || state.is(BlockTags.LEAVES) || sound == net.minecraft.world.level.block.SoundType.GRAVEL) {
                return DIRT;
            }
            if (state.is(BlockTags.LOGS) || state.ignitedByLava()) {
                return WOOD;
            }
            if (sound == net.minecraft.world.level.block.SoundType.METAL || sound == net.minecraft.world.level.block.SoundType.COPPER
                    || sound == net.minecraft.world.level.block.SoundType.NETHERITE_BLOCK || sound == net.minecraft.world.level.block.SoundType.ANVIL) {
                return METAL;
            }
            return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("concrete") ? CONCRETE : STONE;
        }
    }

    private static final class Look {
        final ServerLevel level;
        @Nullable
        final LivingEntity by;
        AABB where;
        final Vec3 push;
        final long due;

        Look(ServerLevel level, @Nullable LivingEntity by, AABB where, Vec3 push, long due) {
            this.level = level;
            this.by = by;
            this.where = where;
            this.push = push;
            this.due = due;
        }
    }

    private static final class Fall {
        final ServerLevel level;
        @Nullable
        final LivingEntity by;
        /** Its blocks, the lowest first. */
        final long[] blocks;
        final Vec3 push;
        final Vec3 foot;
        final int height;
        final Material mostly;
        final long from;
        int next;
        int flung;

        Fall(ServerLevel level, @Nullable LivingEntity by, long[] blocks, Vec3 push, Vec3 foot, int height, Material mostly) {
            this.level = level;
            this.by = by;
            this.blocks = blocks;
            this.push = push;
            this.foot = foot;
            this.height = height;
            this.mostly = mostly;
            this.from = level.getGameTime() + CREAKS;
        }

        /** Whether it's all down. */
        boolean tick() {
            if (this.level.getGameTime() < this.from) {
                return false;
            }
            LivingEntity who = this.by == null || this.by.isRemoved() ? null : this.by;
            RandomSource random = this.level.getRandom();
            int flings = Config.COLLAPSE_DEBRIS.get();
            for (int n = Config.COLLAPSE_BLOCKS.get(); n > 0 && this.next < this.blocks.length; n--) {
                BlockPos pos = BlockPos.of(this.blocks[this.next++]);
                if (!this.level.isLoaded(pos)) {
                    continue;
                }
                BlockState state = this.level.getBlockState(pos);
                if (state.isAir() || !state.getFluidState().isEmpty() || !Destruction.canBreak(this.level, pos, state, who)) {
                    continue;
                }
                double up = (pos.getY() - this.foot.y) / Math.max(1, this.height);
                if (this.flung < flings && random.nextInt(this.blocks.length) < flings * 2) {
                    Vec3 v = this.push.scale(0.25 + 0.75 * up).add(random.nextGaussian() * 0.06, 0.0, random.nextGaussian() * 0.06);
                    if (Destruction.topple(this.level, pos, state, v, true)) {
                        this.flung++;
                    }
                } else if (this.next % 6 == 0 || Destruction.isGlass(state)) {
                    this.level.destroyBlock(pos, false);
                } else {
                    this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            if (this.next < this.blocks.length) {
                return false;
            }
            dust(this.level, this.foot, (float) Mth.clamp(Math.sqrt(this.blocks.length) / 6.0, 0.6, 6.0), this.mostly);
            this.level.playSound(null, this.foot.x, this.foot.y, this.foot.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.BLOCKS,
                    3.0F, 0.45F + random.nextFloat() * 0.1F);
            return true;
        }
    }

    private Collapse() {
    }

    /**
     * Something of what's built in {@code where} has just been broken by {@code by}, thrown along {@code push}: what's
     * left of it there is looked over in a moment.
     */
    public static void undermined(ServerLevel level, @Nullable LivingEntity by, AABB where, Vec3 push) {
        if (!Config.STRUCTURAL_COLLAPSE.get() || by instanceof GhidorahEntity && !Config.GHIDORAH_COLLAPSE.get()) {
            return;
        }
        for (Look look : LOOKS) {
            if (look.level == level && look.by == by && look.where.intersects(where.inflate(2.0))) {
                AABB both = look.where.minmax(where);
                if (both.getXsize() <= WIDEST && both.getZsize() <= WIDEST) {
                    look.where = both;
                    return;
                }
            }
        }
        if (LOOKS.size() < WAITING) {
            LOOKS.add(new Look(level, by, where, push, level.getGameTime() + LATER));
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (!FALLS.isEmpty()) {
            FALLS.removeIf(fall -> fall.level == level && fall.tick());
        }
        for (Iterator<Look> it = LOOKS.iterator(); it.hasNext(); ) {
            Look look = it.next();
            if (look.level == level && look.due <= level.getGameTime()) {
                it.remove();
                look(look);
                return;     // (one a tick)
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LOOKS.clear();
        FALLS.clear();
    }

    static void stop(ServerLevel level) {
        LOOKS.removeIf(look -> look.level == level);
        FALLS.removeIf(fall -> fall.level == level);
    }

    private static boolean partOfBuilding(BlockState state) {
        return GodzillaEntity.isBuilt(state) || state.is(BlockTags.LOGS);
    }

    private static void look(Look look) {
        ServerLevel level = look.level;
        AABB w = look.where;
        LongOpenHashSet seen = new LongOpenHashSet();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int[] budget = {BIGGEST};
        for (int y = Mth.floor(w.minY); y <= Mth.floor(w.maxY) + 1; y++) {
            for (int x = Mth.floor(w.minX) - 1; x <= Mth.floor(w.maxX) + 1; x++) {
                for (int z = Mth.floor(w.minZ) - 1; z <= Mth.floor(w.maxZ) + 1; z++) {
                    if (level.isLoaded(pos.set(x, y, z)) && !seen.contains(pos.asLong()) && partOfBuilding(level.getBlockState(pos))) {
                        Fall fall = weigh(look, pos.immutable(), seen, budget);
                        if (fall != null) {
                            FALLS.add(fall);
                        }
                        if (budget[0] <= 0) {
                            return;
                        }
                    }
                }
            }
        }
    }

    /** All that hangs together with the block at {@code from}: how it falls, or null if it stands. */
    @Nullable
    private static Fall weigh(Look look, BlockPos from, LongOpenHashSet seen, int[] budget) {
        ServerLevel level = look.level;
        LongArrayList all = new LongArrayList();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(from.asLong());
        seen.add(from.asLong());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos by = new BlockPos.MutableBlockPos();
        int footholds = 0;
        boolean stands = false;
        Map<Material, Integer> made = new EnumMap<>(Material.class);
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        double sumX = 0.0;
        double sumZ = 0.0;
        while (!queue.isEmpty()) {
            long at = queue.dequeueLong();
            pos.set(at);
            all.add(at);
            if (--budget[0] <= 0) {
                return null;
            }
            BlockState state = level.getBlockState(pos);
            made.merge(Material.of(state), 1, Integer::sum);
            low = Math.min(low, pos.getY());
            high = Math.max(high, pos.getY());
            sumX += pos.getX() + 0.5;
            sumZ += pos.getZ() + 0.5;
            for (Direction d : Direction.values()) {
                by.setWithOffset(pos, d);
                if (!level.isLoaded(by)) {
                    stands = true;          // (nobody's loading the rest of it to look)
                    continue;
                }
                BlockState next = level.getBlockState(by);
                if (partOfBuilding(next)) {
                    if (seen.add(by.asLong())) {
                        queue.enqueue(by.asLong());
                    }
                } else if (d == Direction.DOWN ? next.isFaceSturdy(level, by, Direction.UP) || !next.getFluidState().isEmpty()
                        : d != Direction.UP && Destruction.isGround(next) && next.isFaceSturdy(level, by, d.getOpposite())) {
                    footholds++;            // (on the ground, or let into the side of a hill; or a boat, a pier: on the water)
                }
            }
        }
        if (stands || footholds > 0 && (all.size() < SMALL || all.size() <= footholds * BEARS) || all.size() < 4) {
            return null;
        }
        long[] blocks = all.toLongArray();
        long[][] byHeight = new long[blocks.length][];
        for (int i = 0; i < blocks.length; i++) {
            byHeight[i] = new long[]{BlockPos.getY(blocks[i]), blocks[i]};
        }
        java.util.Arrays.sort(byHeight, (a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = byHeight[i][1];
        }
        Material mostly = made.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Material.STONE);
        Vec3 foot = new Vec3(sumX / blocks.length, low, sumZ / blocks.length);
        Vec3 push = new Vec3(look.push.x, 0.0, look.push.z);
        push = push.lengthSqr() > 0.16 ? push.normalize().scale(0.4) : push;
        SoundEvent creak = switch (mostly) {
            case WOOD -> SoundEvents.WOODEN_DOOR_OPEN;
            case METAL -> SoundEvents.IRON_DOOR_OPEN;
            case GLASS -> SoundEvents.GLASS_BREAK;
            default -> SoundEvents.DEEPSLATE_BREAK;
        };
        level.playSound(null, foot.x, foot.y + 2.0, foot.z, creak, SoundSource.BLOCKS, 4.0F, 0.5F);
        return new Fall(level, look.by, blocks, push, foot, high - low + 1, mostly);
    }

    /** Dust of what's come down, hanging about there a while (client.particle.Fx.dustCloud). */
    static void dust(ServerLevel level, Vec3 at, float size, Material of) {
        ModNetwork.sendNear(level, at, 256.0, new FxPacket(FxPacket.Type.DUST, at, size, of.ordinal()));
    }

    // ------------------------------------------------------------------ trees

    private static final int LOGS = 160;
    private static final int LEAVES = 400;
    /** How hard a tree's thrown up as it's knocked over (blocks a tick): about a block. */
    private static final double HOP = 0.3;

    /**
     * The tree the log at {@code at} is part of, cut through there: over it goes, along {@code push}, its trunk coming
     * down in a row along the ground that way. Returns how many blocks of it there were (0: it's no tree, or they don't
     * fall: treesFall).
     */
    public static int fellTree(ServerLevel level, @Nullable LivingEntity by, BlockPos at, Vec3 push) {
        double flat = Math.hypot(push.x, push.z);
        if (!Config.TREES_FALL.get() || flat < 1.0E-3 || !crowned(level, at)) {
            return 0;
        }
        Vec3 way = new Vec3(push.x / flat, 0.0, push.z / flat);
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongArrayList logs = new LongArrayList();
        LongArrayList leaves = new LongArrayList();
        queue.enqueue(at.asLong());
        seen.add(at.asLong());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && logs.size() < LOGS) {
            pos.set(queue.dequeueLong());
            logs.add(pos.asLong());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        next.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                        if (next.getY() >= at.getY() && level.isLoaded(next) && level.getBlockState(next).is(BlockTags.LOGS) && seen.add(next.asLong())) {
                            queue.enqueue(next.asLong());
                        }
                    }
                }
            }
        }
        for (int i = 0; i < logs.size() && leaves.size() < LEAVES; i++) {
            BlockPos log = BlockPos.of(logs.getLong(i));
            for (BlockPos p : BlockPos.betweenClosed(log.offset(-2, -1, -2), log.offset(2, 2, 2))) {
                if (level.isLoaded(p) && wild(level.getBlockState(p)) && seen.add(p.asLong())) {
                    leaves.add(p.asLong());
                }
            }
        }
        Direction.Axis axis = Math.abs(way.x) > Math.abs(way.z) ? Direction.Axis.X : Direction.Axis.Z;
        RandomSource random = level.getRandom();
        int gone = 0;
        for (int i = 0; i < logs.size(); i++) {
            BlockPos p = BlockPos.of(logs.getLong(i));
            BlockState state = level.getBlockState(p);
            if (!Destruction.canBreak(level, p, state, by)) {
                continue;
            }
            if (p.getY() <= at.getY()) {
                level.destroyBlock(p, false);   // (where it's cut: come down on its stump, it'd stop all above it falling)
                gone++;
                continue;
            }
            if (state.hasProperty(BlockStateProperties.AXIS)) {
                level.setBlock(p, state.setValue(BlockStateProperties.AXIS, axis), Block.UPDATE_CLIENTS);
            }
            drop(level, p, level.getBlockState(p), over(way, p.getY() - at.getY()));
            gone++;
        }
        for (int i = 0; i < leaves.size(); i++) {
            BlockPos p = BlockPos.of(leaves.getLong(i));
            BlockState state = level.getBlockState(p);
            if (!Destruction.canBreak(level, p, state, by)) {
                continue;
            }
            if (random.nextInt(10) == 0) {
                drop(level, p, state, over(way, p.getY() - at.getY()));
            } else if (i % 5 == 0) {
                level.destroyBlock(p, false);
            } else {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            gone++;
        }
        level.playSound(null, at, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 2.0F, 0.6F + random.nextFloat() * 0.1F);
        return gone;
    }

    /**
     * What it takes a block {@code up} blocks up to come down as far along {@code way}, thrown up a little first: steep
     * enough to clear the one that came down before it. (A falling block's 0.04 blocks a tick faster each tick, less a fiftieth.)
     */
    private static Vec3 over(Vec3 way, int up) {
        double y = Math.max(1, up);
        double v = HOP;
        double carried = 0.0;
        for (double left = 1.0; y > 0.0; left *= 0.98) {
            v -= 0.04;
            y += v;
            v *= 0.98;
            carried += left;
        }
        return way.scale((Math.max(1, up) + 0.4) / carried).add(0.0, HOP, 0.0);
    }

    private static void drop(ServerLevel level, BlockPos pos, BlockState state, Vec3 v) {
        FallingBlockEntity block = FallingBlockEntity.fall(level, pos, state);
        block.dropItem = false;
        block.setDeltaMovement(v);
        block.hurtMarked = true;
    }

    /** Leaves that grew there. */
    private static boolean wild(BlockState state) {
        return state.is(BlockTags.LEAVES) && !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT));
    }

    /** Whether the log at {@code at} goes up into leaves that grew: a tree, not a house's beam. */
    private static boolean crowned(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos top = at.mutable();
        for (int i = 0; i < 32 && level.getBlockState(top).is(BlockTags.LOGS); i++) {
            top.move(Direction.UP);
        }
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-1, -2, -1), top.offset(1, 1, 1))) {
            if (level.isLoaded(p) && wild(level.getBlockState(p))) {
                return true;
            }
        }
        return false;
    }
}
