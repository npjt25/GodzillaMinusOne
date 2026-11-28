package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the world remembers of Ghidorah (GhidorahEntity), saved with it (the overworld's data, for every dimension):
 * whether its meteor has come down yet (it does once in a world: the first Ghidorah to be spawned arrives in it, and no
 * other), and which Ghidorah that was; and every resurrection ritual that has ended, by the corpse's UUID, with what it
 * raised, so that a ritual can never raise a second King Ghidorah (if the corpse's chunk is saved before its removal is,
 * and it's loaded again, its ritual finds it's done).
 */
public class GhidorahEncounter extends SavedData {
    private static final String NAME = "godzillaminusone_ghidorah";

    private boolean meteorDone;
    @Nullable
    private UUID meteorBoss;
    /** Ended rituals: the corpse, and what rose from it. */
    private final Map<UUID, UUID> risen = new HashMap<>();

    public static GhidorahEncounter get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GhidorahEncounter::load, GhidorahEncounter::new, NAME);
    }

    private static GhidorahEncounter load(CompoundTag tag) {
        GhidorahEncounter e = new GhidorahEncounter();
        e.meteorDone = tag.getBoolean("MeteorDone");
        e.meteorBoss = tag.hasUUID("MeteorBoss") ? tag.getUUID("MeteorBoss") : null;
        for (Tag t : tag.getList("Risen", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            e.risen.put(c.getUUID("Corpse"), c.getUUID("Raised"));
        }
        return e;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("MeteorDone", this.meteorDone);
        if (this.meteorBoss != null) {
            tag.putUUID("MeteorBoss", this.meteorBoss);
        }
        ListTag list = new ListTag();
        for (Map.Entry<UUID, UUID> e : this.risen.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.put("Corpse", NbtUtils.createUUID(e.getKey()));
            c.put("Raised", NbtUtils.createUUID(e.getValue()));
            list.add(c);
        }
        tag.put("Risen", list);
        return tag;
    }

    /** Whether the world's one meteor has come down (or is coming down). */
    public boolean meteorDone() {
        return this.meteorDone;
    }

    /** The Ghidorah that arrived in the meteor (or is arriving in it), if any. */
    @Nullable
    public UUID meteorBoss() {
        return this.meteorBoss;
    }

    /** Claim the world's meteor for {@code boss}: true if it's its (no meteor yet), false if one has already come. */
    public boolean claimMeteor(UUID boss) {
        if (this.meteorDone) {
            return boss.equals(this.meteorBoss);
        }
        this.meteorDone = true;
        this.meteorBoss = boss;
        setDirty();
        return true;
    }

    /** What rose from the corpse {@code corpse}'s ritual, if it has ended. */
    @Nullable
    public UUID raisedFrom(UUID corpse) {
        return this.risen.get(corpse);
    }

    public void recordRisen(UUID corpse, UUID raised) {
        this.risen.put(corpse, raised);
        setDirty();
    }

    /** (Game tests and the harness: a fresh world's encounter, its meteor still to come.) */
    public void reset() {
        this.meteorDone = false;
        this.meteorBoss = null;
        this.risen.clear();
        setDirty();
    }
}
