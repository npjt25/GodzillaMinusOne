package com.npjt25.godzillaminusone.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Which Godzilla Minus Zero and which King Ghidorah have had which of their scenes, saved with the world (each pair has each once). */
final class RivalSceneData extends SavedData {
    private static final String NAME = "godzillaminusone_rival_scenes";
    private final Set<String> done = new HashSet<>();

    static RivalSceneData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(RivalSceneData::load, RivalSceneData::new, NAME);
    }

    private static RivalSceneData load(CompoundTag tag) {
        RivalSceneData data = new RivalSceneData();
        for (Tag one : tag.getList("Done", Tag.TAG_STRING)) {
            data.done.add(one.getAsString());
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        this.done.forEach(one -> list.add(StringTag.valueOf(one)));
        tag.put("Done", list);
        return tag;
    }

    private static String key(RivalSceneScript.Kind kind, UUID zero, UUID king) {
        return kind.id() + ":" + zero + ":" + king;
    }

    boolean done(RivalSceneScript.Kind kind, UUID zero, UUID king) {
        return this.done.contains(key(kind, zero, king));
    }

    void done(RivalSceneScript.Kind kind, UUID zero, UUID king, boolean done) {
        if (done ? this.done.add(key(kind, zero, king)) : this.done.remove(key(kind, zero, king))) {
            setDirty();
        }
    }
}
