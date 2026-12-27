package com.npjt25.godzillaminusone.storm;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.GGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahConquest;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahStormScript;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What calls King Ghidorah down: a pyramid of copper built as a beacon's is, square upon smaller square, with a lightning rod on top where the
 * beacon would be. Any copper will do (cut or not, waxed or not, however weathered); its lowest square is five wide or more, with one or more
 * narrower ones on it, and there may be a few blocks of copper one upon another between those and the rod. 20 seconds after it's finished
 * (copperPyramidDelay), if it's still standing, his storm begins to gather over it, and he comes down 70 blocks off (copperPyramidDistance). If
 * there's a King Ghidorah in this world already, it's he who comes, from wherever he is, and no other.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class CopperPyramid extends SavedData {
    private static final String NAME = GodzillaMinusOne.MODID + "_copper_pyramids";
    /** The narrowest its lowest square may be, and the widest any may (more than that's a floor it's standing on). */
    private static final int LEAST_WIDE = 5;
    private static final int MOST_WIDE = 15;
    private static final int MOST_HIGH = 12;
    /** A G-Ghidorah this near already: nobody's called. */
    private static final double ONE_WITHIN = 400.0;

    /** Those that are finished, by their rods, and when he's to be called (the level's game time). */
    private final Map<BlockPos, Long> waiting = new LinkedHashMap<>();

    public static CopperPyramid get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CopperPyramid::load, CopperPyramid::new, NAME);
    }

    // ------------------------------------------------------------------ what it is

    static boolean isCopper(BlockState state) {
        if (state.getBlock() instanceof LightningRodBlock) {
            return false;
        }
        if (state.getBlock() instanceof WeatheringCopper && !state.hasBlockEntity()) {
            return state.canOcclude() && state.getProperties().isEmpty();
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.getProperties().isEmpty() && state.canOcclude()
                && (path.endsWith("copper_block") || path.endsWith("cut_copper") || path.matches("waxed_(exposed_|weathered_|oxidized_)?copper"));
    }

    /** Whether {@code rod} is a lightning rod on top of one. */
    public static boolean under(BlockGetter level, BlockPos rod) {
        if (!(level.getBlockState(rod).getBlock() instanceof LightningRodBlock)) {
            return false;
        }
        int x0 = rod.getX();
        int x1 = x0;
        int z0 = rod.getZ();
        int z1 = z0;
        int squares = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int down = 1; down <= MOST_HIGH; down++) {
            int y = rod.getY() - down;
            if (!isCopper(level.getBlockState(at.set(rod.getX(), y, rod.getZ())))) {
                break;
            }
            int ax = rod.getX();
            int bx = ax;
            int az = rod.getZ();
            int bz = az;
            while (bx - ax < MOST_WIDE && isCopper(level.getBlockState(at.set(ax - 1, y, rod.getZ())))) {
                ax--;
            }
            while (bx - ax < MOST_WIDE && isCopper(level.getBlockState(at.set(bx + 1, y, rod.getZ())))) {
                bx++;
            }
            while (bz - az < MOST_WIDE && isCopper(level.getBlockState(at.set(rod.getX(), y, az - 1)))) {
                az--;
            }
            while (bz - az < MOST_WIDE && isCopper(level.getBlockState(at.set(rod.getX(), y, bz + 1)))) {
                bz++;
            }
            int wide = bx - ax + 1;
            // (as wide one way as the other, with all of the one above on it, and no gaps)
            if (wide > MOST_WIDE || bz - az + 1 != wide || ax > x0 || bx < x1 || az > z0 || bz < z1 || !filled(level, at, ax, bx, az, bz, y)) {
                break;
            }
            if (wide > x1 - x0 + 1) {
                squares++;
            }
            x0 = ax;
            x1 = bx;
            z0 = az;
            z1 = bz;
        }
        return squares >= 2 && x1 - x0 + 1 >= LEAST_WIDE;
    }

    private static boolean filled(BlockGetter level, BlockPos.MutableBlockPos at, int x0, int x1, int z0, int z1, int y) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!isCopper(level.getBlockState(at.set(x, y, z)))) {
                    return false;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ built

    /** The rod put on it; or its last block, under a rod that was there already. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Config.COPPER_PYRAMID.get()) {
            return;
        }
        BlockPos at = event.getPos();
        if (event.getPlacedBlock().getBlock() instanceof LightningRodBlock) {
            finished(level, at);
        } else if (isCopper(event.getPlacedBlock())) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-MOST_WIDE / 2, 1, -MOST_WIDE / 2), at.offset(MOST_WIDE / 2, MOST_HIGH, MOST_WIDE / 2))) {
                if (level.getBlockState(p).getBlock() instanceof LightningRodBlock) {
                    finished(level, p.immutable());
                }
            }
        }
    }

    /** {@code rod}'s been put on top of something: if that's one of these, he's on his way. Whether it is. */
    public static boolean finished(ServerLevel level, BlockPos rod) {
        CopperPyramid pyramids = get(level);
        if (pyramids.waiting.containsKey(rod) || !KingGhidorahStormController.skyFor(level) || !under(level, rod)) {
            return false;
        }
        pyramids.waiting.put(rod.immutable(), level.getGameTime() + Config.COPPER_PYRAMID_DELAY.get() * 20L);
        pyramids.setDirty();
        level.playSound(null, rod, SoundEvents.TRIDENT_THUNDER, SoundSource.WEATHER, 1.5F, 0.6F);
        return true;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            CopperPyramid pyramids = get(level);
            if (!pyramids.waiting.isEmpty()) {
                pyramids.tick(level);
            }
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Map.Entry<BlockPos, Long> one : List.copyOf(this.waiting.entrySet())) {
            BlockPos rod = one.getKey();
            if (!level.isLoaded(rod)) {
                continue;               // (nobody there: it waits for them)
            }
            if (now % 4 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, rod.getX() + 0.5, rod.getY() + 1.0, rod.getZ() + 0.5, 3, 0.15, 0.3, 0.15, 0.05);
            }
            if (now % 20 == 0 && !under(level, rod)) {
                this.waiting.remove(rod);       // (taken down again: he isn't called)
                setDirty();
            } else if (now >= one.getValue() && level.getDifficulty() != Difficulty.PEACEFUL && (!Config.COPPER_PYRAMID.get() || !under(level, rod) || call(level, rod))) {
                this.waiting.remove(rod);
                setDirty();
            }
        }
    }

    /**
     * The King Ghidorah there is comes to it, from wherever in this world he is; with none anywhere, one's summoned. False: he's
     * where nothing's loaded, and that's only being loaded now.
     * shortcut: one who's unloaded and has no storm (enablePersistentKingGhidorahStorm off) isn't known of; keep a record of him if that matters.
     */
    private static boolean call(ServerLevel level, BlockPos rod) {
        Vec3 at = Vec3.atBottomCenterOf(rod);
        KingGhidorahEntity nearest = null;
        for (KingGhidorahEntity k : level.getEntities(EntityTypeTest.forClass(KingGhidorahEntity.class), e -> e.isAlive() && !e.isNoAi())) {
            if (k instanceof GGhidorahEntity) {
                if (k.distanceToSqr(at) < ONE_WITHIN * ONE_WITHIN) {
                    GodzillaMinusOne.LOGGER.info("The copper pyramid at {} calls nobody: G-Ghidorah's here", rod.toShortString());
                    return true;
                }
            } else if (nearest == null || k.distanceToSqr(at) < nearest.distanceToSqr(at)) {
                nearest = k;
            }
        }
        if (nearest != null) {
            nearest.comeTo(level, rod);
            GodzillaMinusOne.LOGGER.info("The copper pyramid at {} calls King Ghidorah from {}", rod.toShortString(), nearest.blockPosition().toShortString());
            return true;
        }
        if (KingGhidorahConquest.get(level.getServer()).call(level, rod)) {
            return true;
        }
        for (Storm s : KingGhidorahStormController.get(level).all()) {
            if (s.owner == null || s.isGoing()) {
                continue;
            }
            if (s.carried != null) {
                KingGhidorahEntity.comeTo(s.carried, rod);
                s.redirect(rod, level.getGameTime());
                return true;
            }
            if (s.lastSeen != null && level.getEntity(s.owner) == null) {
                if (level.getGameTime() % 10 == 0) {
                    KingGhidorahEntity.keepLoaded(level, s.lastSeen);
                }
                return false;           // (if he turns out not to be there, his storm finds that out, and goes)
            }
        }
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        if (king != null) {
            KingGhidorahStormScript.summon(level, king, at, Config.COPPER_PYRAMID_DISTANCE.get());
            GodzillaMinusOne.LOGGER.info("The copper pyramid at {} has called King Ghidorah", rod.toShortString());
        }
        return true;
    }

    // ------------------------------------------------------------------ kept with the world

    /** Whether he's to be called to {@code rod}'s (the game tests). */
    public boolean isWaiting(BlockPos rod) {
        return this.waiting.containsKey(rod);
    }

    private static CopperPyramid load(CompoundTag tag) {
        CopperPyramid pyramids = new CopperPyramid();
        for (Tag t : tag.getList("Waiting", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            pyramids.waiting.put(BlockPos.of(one.getLong("Rod")), one.getLong("At"));
        }
        return pyramids;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        this.waiting.forEach((rod, when) -> {
            CompoundTag one = new CompoundTag();
            one.putLong("Rod", rod.asLong());
            one.putLong("At", when);
            list.add(one);
        });
        tag.put("Waiting", list);
        return tag;
    }

    private CopperPyramid() {
    }
}
