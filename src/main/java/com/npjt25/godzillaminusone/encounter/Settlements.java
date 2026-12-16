package com.npjt25.godzillaminusone.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Settlements registered by hand ({@code /godzilla settlement register <name> <radius>}): a player-built town (the
 * Ginza map, say) that a natural invasion can head for as it would for a village, and whose ground his atomic breath's
 * trench leaves alone (atomic_trench.sparesSettlements). Kept with the world (in the overworld's data, every
 * dimension's together), so they survive restarts.
 */
public final class Settlements extends SavedData {
    private static final String NAME = "godzillaminusone_settlements";

    /** One registered settlement: {@code lastInvaded} the game time of its last invasion (or Long.MIN_VALUE). */
    public static final class Settlement {
        public final String name;
        public final ResourceLocation dimension;
        public final BlockPos center;
        public final int radius;
        public long lastInvaded;

        Settlement(String name, ResourceLocation dimension, BlockPos center, int radius, long lastInvaded) {
            this.name = name;
            this.dimension = dimension;
            this.center = center;
            this.radius = radius;
            this.lastInvaded = lastInvaded;
        }

        public boolean contains(ServerLevel level, BlockPos pos) {
            if (!level.dimension().location().equals(this.dimension)) {
                return false;
            }
            long dx = pos.getX() - this.center.getX();
            long dz = pos.getZ() - this.center.getZ();
            return dx * dx + dz * dz <= (long) this.radius * this.radius;
        }
    }

    private final List<Settlement> list = new ArrayList<>();

    /** The world's registered settlements (none if the server isn't up). */
    public static Settlements get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Settlements::load, Settlements::new, NAME);
    }

    @Nullable
    private static Settlements get(ServerLevel level) {
        MinecraftServer server = level.getServer();
        return server == null ? null : get(server);
    }

    /** Whether {@code pos} is in a registered settlement. */
    public static boolean within(ServerLevel level, BlockPos pos) {
        Settlements all = get(level);
        if (all == null) {
            return false;
        }
        for (Settlement s : all.list) {
            if (s.contains(level, pos)) {
                return true;
            }
        }
        return false;
    }

    public List<Settlement> all() {
        return Collections.unmodifiableList(this.list);
    }

    @Nullable
    public Settlement find(String name) {
        for (Settlement s : this.list) {
            if (s.name.equalsIgnoreCase(name)) {
                return s;
            }
        }
        return null;
    }

    /** Registers (or moves) a settlement; returns false if the name isn't a plain word. */
    public boolean register(String name, ServerLevel level, BlockPos center, int radius) {
        String clean = name.trim();
        if (clean.isEmpty() || !clean.toLowerCase(Locale.ROOT).matches("[a-z0-9_\\-]+")) {
            return false;
        }
        Settlement old = find(clean);
        long last = old == null ? Long.MIN_VALUE : old.lastInvaded;
        if (old != null) {
            this.list.remove(old);
        }
        this.list.add(new Settlement(clean, level.dimension().location(), center.immutable(), radius, last));
        setDirty();
        return true;
    }

    public boolean remove(String name) {
        Settlement s = find(name);
        if (s == null) {
            return false;
        }
        this.list.remove(s);
        setDirty();
        return true;
    }

    public void invaded(Settlement s, long gameTime) {
        s.lastInvaded = gameTime;
        setDirty();
    }

    /** Read back from what it saved (the world loading; and the tests'). */
    public static Settlements load(CompoundTag tag) {
        Settlements all = new Settlements();
        for (Tag t : tag.getList("Settlements", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("Dimension"));
            if (dim == null) {
                continue;
            }
            all.list.add(new Settlement(c.getString("Name"), dim, BlockPos.of(c.getLong("Center")), c.getInt("Radius"),
                    c.contains("LastInvaded") ? c.getLong("LastInvaded") : Long.MIN_VALUE));
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Settlement s : this.list) {
            CompoundTag c = new CompoundTag();
            c.putString("Name", s.name);
            c.putString("Dimension", s.dimension.toString());
            c.putLong("Center", s.center.asLong());
            c.putInt("Radius", s.radius);
            c.putLong("LastInvaded", s.lastInvaded);
            list.add(c);
        }
        tag.put("Settlements", list);
        return tag;
    }
}
