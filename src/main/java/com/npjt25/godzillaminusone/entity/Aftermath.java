package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * What an atomic blast leaves behind for a while: its crater still radioactive (the water in it and round it too, further
 * out), smoke and ash hanging over it, both less and less; and then the burnt ground slowly growing over again. What was
 * built there isn't put back. Saved with the world; nothing's done (or loaded) where nobody is.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Aftermath extends SavedData {
    private static final String DATA_NAME = GodzillaMinusOne.MODID + "_aftermath";
    private static final int MOST = 12;
    /** How often each is seen to (ticks). */
    private static final int EVERY = 20;
    /** From here on what's left of it (1 at first, 0 over) things grow again. */
    private static final double GROWS = 0.7;

    /** {@code hot}: how far out it's radioactive at first; {@code burnt}: how far out the ground's burnt; times: the level's. */
    private record Zone(BlockPos at, int hot, int burnt, long from, long until) {
        double left(long now) {
            return Mth.clamp((this.until - now) / (double) Math.max(1L, this.until - this.from), 0.0, 1.0);
        }
    }

    private final List<Zone> zones = new ArrayList<>();

    public static Aftermath of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Aftermath::load, Aftermath::new, DATA_NAME);
    }

    /** An atomic blast has gone off on the ground at {@code at}, its crater {@code crater} across and the ground burnt out to {@code burnt}. */
    public static void begin(ServerLevel level, Vec3 at, int crater, int burnt) {
        long lasts = Config.AFTERMATH_MINUTES.get() * 1200L;
        if (lasts <= 0 || crater <= 0) {
            return;
        }
        Aftermath a = of(level);
        if (a.zones.size() >= MOST) {
            a.zones.remove(0);
        }
        a.zones.add(new Zone(BlockPos.containing(at), Math.min(64, Mth.ceil(crater * 1.6)), Math.min(128, burnt),
                level.getGameTime(), level.getGameTime() + lasts));
        a.setDirty();
    }

    /** How radioactive it is at {@code at} (0: not; 1: as it's just gone off). */
    public static double radiation(ServerLevel level, Vec3 at) {
        double most = 0.0;
        for (Zone zone : of(level).zones) {
            double left = zone.left(level.getGameTime());
            boolean wet = !level.getFluidState(BlockPos.containing(at)).isEmpty();
            double reach = zone.hot * (0.4 + 0.6 * left) * (wet ? 1.5 : 1.0);
            if (left > 0.0 && zone.at.distToCenterSqr(at) < reach * reach) {
                most = Math.max(most, left);
            }
        }
        return most;
    }

    public static void clear(ServerLevel level) {
        of(level).zones.clear();
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getGameTime() % EVERY != 0) {
            return;
        }
        Aftermath a = of(level);
        if (a.zones.isEmpty()) {
            return;
        }
        if (a.zones.removeIf(zone -> zone.left(level.getGameTime()) <= 0.0)) {
            a.setDirty();
        }
        for (Zone zone : a.zones) {
            if (level.isLoaded(zone.at) && !level.players().isEmpty()) {
                tick(level, zone, zone.left(level.getGameTime()));
            }
        }
    }

    private static void tick(ServerLevel level, Zone zone, double left) {
        Vec3 middle = Vec3.atCenterOf(zone.at);
        if (Config.AFTERMATH_RADIATION.get()) {
            for (LivingEntity entity : Blasts.livingNear(level, middle, zone.hot * 1.5, null)) {
                if (!(entity instanceof GodzillaEntity) && !(entity instanceof KingGhidorahEntity) && !(entity instanceof GhidorahEntity)
                        && !(entity instanceof OdoIslandMonsterEntity) && radiation(level, entity.position()) > 0.0) {
                    Radiation.irradiate(entity, 60, left > 0.6 ? 1 : 0, null);
                }
            }
        }
        RandomSource random = level.getRandom();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        if (level.getNearestPlayer(middle.x, middle.y, middle.z, 192.0, false) != null) {
            for (int i = 0; i < 4; i++) {
                if (random.nextDouble() < left && surface(level, zone.at, zone.hot * 0.7, random, pos)) {
                    for (ServerPlayer player : level.players()) {
                        level.sendParticles(player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                                2, 0.6, 0.2, 0.6, 0.004);
                        level.sendParticles(player, ParticleTypes.WHITE_ASH, false, middle.x, pos.getY() + 6.0, middle.z,
                                (int) (30 * left), zone.hot * 0.5, 4.0, zone.hot * 0.5, 0.0);
                    }
                }
            }
        }
        if (left < GROWS && Config.AFTERMATH_RECOVERY.get()) {
            // (each column of it about twice over, by the time it's gone)
            double turns = Math.max(1.0, (zone.until - zone.from) * GROWS / EVERY);
            for (int n = Mth.ceil(2.0 * Math.PI * zone.burnt * zone.burnt / turns); n > 0; n--) {
                if (surface(level, zone.at, zone.burnt, random, pos)) {
                    grow(level, pos, random);
                }
            }
        }
    }

    /** The top of the ground in some column within {@code reach} of {@code at}, if that's loaded. */
    private static boolean surface(ServerLevel level, BlockPos at, double reach, RandomSource random, BlockPos.MutableBlockPos pos) {
        double angle = random.nextDouble() * Mth.TWO_PI;
        double far = Math.sqrt(random.nextDouble()) * reach;
        int x = at.getX() + (int) Math.round(Math.cos(angle) * far);
        int z = at.getZ() + (int) Math.round(Math.sin(angle) * far);
        if (!level.isLoaded(pos.set(x, at.getY(), z))) {
            return false;
        }
        pos.setY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
        return true;
    }

    /** Burnt ground, a step back towards what it was: rock cooled and crumbled to earth, then grass, then something in it. */
    private static void grow(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState state = level.getBlockState(pos);
        BlockPos above = pos.above();
        if (!level.getBlockState(above).isAir()) {
            return;
        }
        if (state.is(Blocks.MAGMA_BLOCK)) {
            level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        } else if (state.is(Blocks.BLACKSTONE) || state.is(Blocks.BASALT) || state.is(Blocks.COBBLED_DEEPSLATE)) {
            level.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        } else if (state.is(Blocks.COARSE_DIRT)) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        } else if (state.is(Blocks.GRASS_BLOCK) && random.nextInt(6) == 0) {
            level.setBlock(above, (random.nextInt(5) == 0 ? Blocks.DANDELION : Blocks.GRASS).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------ saving

    public static Aftermath load(CompoundTag tag) {
        Aftermath a = new Aftermath();
        for (Tag t : tag.getList("Zones", Tag.TAG_COMPOUND)) {
            CompoundTag z = (CompoundTag) t;
            a.zones.add(new Zone(BlockPos.of(z.getLong("At")), z.getInt("Hot"), z.getInt("Burnt"), z.getLong("From"), z.getLong("Until")));
        }
        return a;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Zone zone : this.zones) {
            CompoundTag z = new CompoundTag();
            z.putLong("At", zone.at.asLong());
            z.putInt("Hot", zone.hot);
            z.putInt("Burnt", zone.burnt);
            z.putLong("From", zone.from);
            z.putLong("Until", zone.until);
            list.add(z);
        }
        tag.put("Zones", list);
        return tag;
    }
}
