package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * King Ghidorah on his way to a village (KingGhidorahEntity.seekVillage), flown out of where anything's simulated: he's
 * carried on from there in this record, whole, at his own speed, and put back in the world, the same King Ghidorah, where
 * it's simulated again (someone near); come to the village, he waits over it till it is. Never two of him, and no chunks
 * loaded for him. (As the wyvern's flight out of his meteor is: GhidorahMeteor.) Saved with the world.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class KingGhidorahConquest extends SavedData {
    private static final String NAME = "godzillaminusone_king_ghidorah_conquest";
    /** How often he's moved on (ticks). */
    private static final int STEP = 20;

    /** One of them: where he is and where he's going, and himself as he was. */
    private static final class Flier {
        private final ResourceLocation dimension;
        private double x;
        private double z;
        private final double speed;
        private BlockPos village;
        private final CompoundTag king;

        private Flier(ResourceLocation dimension, double x, double z, double speed, BlockPos village, CompoundTag king) {
            this.dimension = dimension;
            this.x = x;
            this.z = z;
            this.speed = speed;
            this.village = village;
            this.king = king;
        }
    }

    private final List<Flier> fliers = new ArrayList<>();

    public static KingGhidorahConquest get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(KingGhidorahConquest::load, KingGhidorahConquest::new, NAME);
    }

    private static KingGhidorahConquest load(CompoundTag tag) {
        KingGhidorahConquest d = new KingGhidorahConquest();
        for (Tag t : tag.getList("Fliers", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dimension = ResourceLocation.tryParse(c.getString("Dimension"));
            if (dimension != null) {
                d.fliers.add(new Flier(dimension, c.getDouble("X"), c.getDouble("Z"), c.getDouble("Speed"),
                        BlockPos.of(c.getLong("Village")), c.getCompound("King")));
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Flier f : this.fliers) {
            CompoundTag c = new CompoundTag();
            c.putString("Dimension", f.dimension.toString());
            c.putDouble("X", f.x);
            c.putDouble("Z", f.z);
            c.putDouble("Speed", f.speed);
            c.putLong("Village", f.village.asLong());
            c.put("King", f.king);
            list.add(c);
        }
        tag.put("Fliers", list);
        return tag;
    }

    /** How many of them are being carried (game tests). */
    public int carried() {
        return this.fliers.size();
    }

    /** One of them who's flying on in {@code level}, called to a copper pyramid: that's where he's going now. False: there's none. */
    public boolean call(ServerLevel level, BlockPos pyramid) {
        for (Flier f : this.fliers) {
            if (f.dimension.equals(level.dimension().location())) {
                f.village = pyramid;
                KingGhidorahEntity.comeTo(f.king, pyramid);
                setDirty();
                return true;
            }
        }
        return false;
    }

    /** Where the King Ghidorah {@code king} is in {@code level} while he's not loaded: with his storm, or flying on. Null: no record of him. */
    @Nullable
    static Vec3 whereabouts(ServerLevel level, UUID king) {
        for (com.npjt25.godzillaminusone.storm.Storm s : com.npjt25.godzillaminusone.storm.KingGhidorahStormController.get(level).all()) {
            if (king.equals(s.owner)) {
                return new Vec3(s.x, 0.0, s.z);
            }
        }
        for (Flier f : get(level.getServer()).fliers) {
            if (f.dimension.equals(level.dimension().location()) && f.king.hasUUID("UUID") && king.equals(f.king.getUUID("UUID"))) {
                return new Vec3(f.x, 0.0, f.z);
            }
        }
        return null;
    }

    /** Nobody's being carried any more (game tests). */
    public void forget() {
        this.fliers.clear();
        setDirty();
    }

    /** {@code king}, on his way, out of the world and into this record. */
    static void carry(ServerLevel level, KingGhidorahEntity king) {
        BlockPos village = king.conquestVillage();
        if (village == null) {
            return;
        }
        if (com.npjt25.godzillaminusone.storm.KingGhidorahStormController.takeAlong(level, king, village, king.flySpeed())) {
            return;     // (his storm carries him on, and goes there with him)
        }
        KingGhidorahConquest data = get(level.getServer());
        data.fliers.add(new Flier(level.dimension().location(), king.getX(), king.getZ(), king.flySpeed(), village,
                king.saveWithoutId(new CompoundTag())));
        data.setDirty();
        king.discard();
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getGameTime() % STEP != 0) {
            return;
        }
        KingGhidorahConquest data = get(level.getServer());
        if (data.fliers.isEmpty()) {
            return;
        }
        ResourceLocation here = level.dimension().location();
        for (Flier f : new ArrayList<>(data.fliers)) {
            if (!f.dimension.equals(here)) {
                continue;
            }
            double dx = f.village.getX() + 0.5 - f.x;
            double dz = f.village.getZ() + 0.5 - f.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 1.0) {
                double k = Math.min(1.0, f.speed * STEP / d);
                f.x += dx * k;
                f.z += dz * k;
                data.setDirty();
            }
            // (and simulated a little further on too: he isn't put back only to fly straight out again)
            Vec3 on = d > 1.0 ? new Vec3(dx, 0.0, dz).scale(Math.min(d, 48.0) / d) : Vec3.ZERO;
            if (!Peace.in(level) && level.isPositionEntityTicking(BlockPos.containing(f.x, level.getSeaLevel(), f.z))
                    && level.isPositionEntityTicking(BlockPos.containing(f.x + on.x, level.getSeaLevel(), f.z + on.z))
                    && putBack(level, f)) {
                data.fliers.remove(f);
                data.setDirty();
            }
        }
    }

    private static boolean putBack(ServerLevel level, Flier f) {
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        if (king == null) {
            return false;
        }
        king.load(f.king.copy());
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(f.x), Mth.floor(f.z));
        float yaw = (float) (Mth.atan2(f.village.getZ() + 0.5 - f.z, f.village.getX() + 0.5 - f.x) * Mth.RAD_TO_DEG) - 90.0F;
        king.moveTo(f.x, ground + KingGhidorahEntity.CONQUEST_ALTITUDE, f.z, yaw, 0.0F);
        king.setYBodyRot(yaw);
        king.setYHeadRot(yaw);
        king.resumeConquest();
        return level.addFreshEntity(king);
    }
}
