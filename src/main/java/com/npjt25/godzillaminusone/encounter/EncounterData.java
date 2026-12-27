package com.npjt25.godzillaminusone.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The world's natural Godzilla encounters (KaijuEncounterManager's), kept with the world (the overworld's data) so they
 * survive saves, restarts, players leaving and chunks unloading: the encounter under way in each dimension (at most one),
 * when the next may come (natural, ocean), the encounters gone before (at most encounterHistory of them, the oldest
 * dropped), and cinematic mode (no natural encounters; every stage by command; its seed).
 */
public final class EncounterData extends SavedData {
    private static final String NAME = "godzillaminusone_encounters";

    /** What kind of encounter: where it happens, and what it's for. */
    public enum Type {
        /** At sea: a player on a boat, or out in the ocean. Stalking, from under the water. */
        OCEAN,
        /** A village (or a registered settlement): its warning, its invasion. */
        VILLAGE,
        /** A coastline: he comes ashore. */
        COASTAL,
        /** Inland: he comes to see what's there. */
        INVESTIGATION;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The stages of an encounter, in order (not every one reaches combat). */
    public enum Stage {
        DORMANT, WARNING, APPROACHING, APPEARANCE, INVESTIGATION, HUNTING, RAMPAGE, WITHDRAWAL, AFTERMATH, COMPLETED;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** At sea, what he's at (Stage INVESTIGATION and HUNTING of an OCEAN encounter). */
    public enum Ocean {
        DISTURBANCE, OBSERVATION, CIRCLING, INTIMIDATION, PURSUIT, DISAPPEARANCE, GONE;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** An encounter under way. */
    public static final class Active {
        public UUID id;
        public Type type;
        public Stage stage = Stage.DORMANT;
        public int stageTicks;
        /** How long this stage is to last (ticks; its own, chosen as it began), 0: till something ends it. */
        public int stageLength;
        public int totalTicks;
        public ResourceLocation dimension;
        /** Where it's about: the player it came for, the village. */
        public BlockPos center;
        /** The player it came for (the first participant). */
        @Nullable
        public UUID player;
        @Nullable
        public UUID kaiju;
        /** Minus Zero (else Minus One). */
        public boolean minusZero;
        @Nullable
        public String settlement;
        public final Set<UUID> participants = new LinkedHashSet<>();
        public boolean natural;
        public boolean paused;
        public Ocean ocean = Ocean.DISTURBANCE;
        public int oceanTicks;
        public int oceanLength;
        public int circleDir = 1;
        public int falseDepartures;
        /** Where he's coming from (spawned) and, withdrawing, where he's going. */
        @Nullable
        public BlockPos from;
        @Nullable
        public BlockPos sea;
        /** What came of it (as it ends): withdrew, defeated, regenerated, stopped. */
        public String outcome = "withdrew";
        public long startedAt;
        /** Where he is while he isn't there to be seen (warning, approaching, away): x and z, moving. */
        public double vx;
        public double vz;
        /** Ticks left before he comes back (a false departure), 0 none. */
        public int returnIn;
        /** The seed of its random choices. */
        public long seed;
        /** Ticks since its Godzilla was last found loaded (he's unloaded, or gone). */
        public int missing;
        /** Ticks of radar interference left (its signal lost, white). */
        public int interference;
        @Nullable
        private transient net.minecraft.util.RandomSource random;

        /** Its random choices: the same, for the same seed (cinematic mode's), each time it's run. */
        public net.minecraft.util.RandomSource random() {
            if (this.random == null) {
                this.random = net.minecraft.util.RandomSource.create(this.seed ^ ((long) this.stage.ordinal() << 32) ^ this.totalTicks);
            }
            return this.random;
        }

        /** Its center (the player, the village) as a point. */
        public net.minecraft.world.phys.Vec3 virtual() {
            return new net.minecraft.world.phys.Vec3(this.vx, this.center.getY(), this.vz);
        }

        /** Into {@code stage}, to last {@code ticks} (0: till something ends it). */
        public void enter(Stage stage, int ticks) {
            this.stage = stage;
            this.stageTicks = 0;
            this.stageLength = Math.max(0, ticks);
        }

        public boolean stageOver() {
            return this.stageLength > 0 && this.stageTicks >= this.stageLength;
        }

        public void ocean(Ocean o, int ticks) {
            this.ocean = o;
            this.oceanTicks = 0;
            this.oceanLength = Math.max(0, ticks);
        }

        public boolean oceanOver() {
            return this.oceanLength > 0 && this.oceanTicks >= this.oceanLength;
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", this.id);
            t.putString("Type", this.type.name());
            t.putString("Stage", this.stage.name());
            t.putInt("StageTicks", this.stageTicks);
            t.putInt("StageLength", this.stageLength);
            t.putInt("TotalTicks", this.totalTicks);
            t.putString("Dimension", this.dimension.toString());
            t.put("Center", NbtUtils.writeBlockPos(this.center));
            if (this.player != null) {
                t.putUUID("Player", this.player);
            }
            if (this.kaiju != null) {
                t.putUUID("Kaiju", this.kaiju);
            }
            t.putBoolean("MinusZero", this.minusZero);
            if (this.settlement != null) {
                t.putString("Settlement", this.settlement);
            }
            ListTag who = new ListTag();
            for (UUID u : this.participants) {
                who.add(NbtUtils.createUUID(u));
            }
            t.put("Participants", who);
            t.putBoolean("Natural", this.natural);
            t.putBoolean("Paused", this.paused);
            t.putString("Ocean", this.ocean.name());
            t.putInt("OceanTicks", this.oceanTicks);
            t.putInt("OceanLength", this.oceanLength);
            t.putInt("CircleDir", this.circleDir);
            t.putInt("FalseDepartures", this.falseDepartures);
            if (this.from != null) {
                t.put("From", NbtUtils.writeBlockPos(this.from));
            }
            if (this.sea != null) {
                t.put("Sea", NbtUtils.writeBlockPos(this.sea));
            }
            t.putString("Outcome", this.outcome);
            t.putLong("StartedAt", this.startedAt);
            t.putDouble("VX", this.vx);
            t.putDouble("VZ", this.vz);
            t.putInt("ReturnIn", this.returnIn);
            t.putLong("Seed", this.seed);
            t.putInt("Missing", this.missing);
            t.putInt("Interference", this.interference);
            return t;
        }

        static Active load(CompoundTag t) {
            Active a = new Active();
            a.id = t.getUUID("Id");
            a.type = parse(Type.class, t.getString("Type"), Type.INVESTIGATION);
            a.stage = parse(Stage.class, t.getString("Stage"), Stage.WITHDRAWAL);
            a.stageTicks = t.getInt("StageTicks");
            a.stageLength = t.getInt("StageLength");
            a.totalTicks = t.getInt("TotalTicks");
            a.dimension = new ResourceLocation(t.getString("Dimension"));
            a.center = NbtUtils.readBlockPos(t.getCompound("Center"));
            a.player = t.hasUUID("Player") ? t.getUUID("Player") : null;
            a.kaiju = t.hasUUID("Kaiju") ? t.getUUID("Kaiju") : null;
            a.minusZero = t.getBoolean("MinusZero");
            a.settlement = t.contains("Settlement") ? t.getString("Settlement") : null;
            for (Tag u : t.getList("Participants", Tag.TAG_INT_ARRAY)) {
                a.participants.add(NbtUtils.loadUUID(u));
            }
            a.natural = t.getBoolean("Natural");
            a.paused = t.getBoolean("Paused");
            a.ocean = parse(Ocean.class, t.getString("Ocean"), Ocean.DISTURBANCE);
            a.oceanTicks = t.getInt("OceanTicks");
            a.oceanLength = t.getInt("OceanLength");
            a.circleDir = t.getInt("CircleDir") < 0 ? -1 : 1;
            a.falseDepartures = t.getInt("FalseDepartures");
            a.from = t.contains("From") ? NbtUtils.readBlockPos(t.getCompound("From")) : null;
            a.sea = t.contains("Sea") ? NbtUtils.readBlockPos(t.getCompound("Sea")) : null;
            a.outcome = t.getString("Outcome");
            a.startedAt = t.getLong("StartedAt");
            a.vx = t.contains("VX") ? t.getDouble("VX") : a.center.getX() + 0.5;
            a.vz = t.contains("VZ") ? t.getDouble("VZ") : a.center.getZ() + 0.5;
            a.returnIn = t.getInt("ReturnIn");
            a.seed = t.getLong("Seed");
            a.missing = t.getInt("Missing");
            a.interference = t.getInt("Interference");
            return a;
        }
    }

    /** An encounter gone before. */
    public record Entry(String kaiju, Type type, ResourceLocation dimension, BlockPos pos, long worldTime, int ticks, List<UUID> participants,
                        @Nullable String settlement, String outcome, boolean natural) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("Kaiju", this.kaiju);
            t.putString("Type", this.type.name());
            t.putString("Dimension", this.dimension.toString());
            t.put("Pos", NbtUtils.writeBlockPos(this.pos));
            t.putLong("Time", this.worldTime);
            t.putInt("Ticks", this.ticks);
            ListTag who = new ListTag();
            for (UUID u : this.participants) {
                who.add(NbtUtils.createUUID(u));
            }
            t.put("Participants", who);
            if (this.settlement != null) {
                t.putString("Settlement", this.settlement);
            }
            t.putString("Outcome", this.outcome);
            t.putBoolean("Natural", this.natural);
            return t;
        }

        static Entry load(CompoundTag t) {
            List<UUID> who = new ArrayList<>();
            for (Tag u : t.getList("Participants", Tag.TAG_INT_ARRAY)) {
                who.add(NbtUtils.loadUUID(u));
            }
            return new Entry(t.getString("Kaiju"), parse(Type.class, t.getString("Type"), Type.INVESTIGATION),
                    new ResourceLocation(t.getString("Dimension")), NbtUtils.readBlockPos(t.getCompound("Pos")), t.getLong("Time"),
                    t.getInt("Ticks"), who, t.contains("Settlement") ? t.getString("Settlement") : null, t.getString("Outcome"),
                    t.getBoolean("Natural"));
        }
    }

    /**
     * A Godzilla gone back to the sea, as he was (his wounds, his health, his scars), to come again once {@code due} (game
     * time; Long.MAX_VALUE: whenever a natural encounter brings one).
     */
    public record Away(ResourceLocation dimension, long due, CompoundTag him) {
    }

    private final List<Away> away = new ArrayList<>();

    public List<Away> away() {
        return this.away;
    }

    /** {@code g} is kept as he is now, for the next time; whoever's calling takes him out of the world. */
    public void putAway(com.npjt25.godzillaminusone.entity.GodzillaEntity g, long due) {
        g.ejectPassengers();
        CompoundTag him = g.saveWithoutId(new CompoundTag());
        him.remove("Encounter");
        him.remove("GoesHome");
        this.away.add(new Away(g.level().dimension().location(), due, him));
        setDirty();
    }

    /** He who's to come again soonest in {@code dimension}, no longer away; null: there's none. */
    @Nullable
    public CompoundTag takeAway(ResourceLocation dimension) {
        Away next = this.away.stream().filter(w -> w.dimension.equals(dimension)).min(java.util.Comparator.comparingLong(Away::due)).orElse(null);
        if (next == null) {
            return null;
        }
        this.away.remove(next);
        setDirty();
        return next.him;
    }

    private final Map<UUID, Active> active = new java.util.LinkedHashMap<>();
    private final List<Entry> history = new ArrayList<>();
    /** Game time before which no natural encounter comes (0: none yet: the world's age rule alone). */
    public long nextNatural;
    /** Game time before which no natural encounter at sea comes. */
    public long nextOcean;
    public boolean cinematic;
    public long seed;

    public static EncounterData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(EncounterData::load, EncounterData::new, NAME);
    }

    /** The encounters under way in {@code dimension}. */
    public List<Active> active(ResourceLocation dimension) {
        List<Active> list = new ArrayList<>();
        for (Active a : this.active.values()) {
            if (a.dimension.equals(dimension)) {
                list.add(a);
            }
        }
        return list;
    }

    @Nullable
    public Active byId(UUID id) {
        return this.active.get(id);
    }

    public Iterable<Active> allActive() {
        return new ArrayList<>(this.active.values());
    }

    public void begin(Active a) {
        this.active.put(a.id, a);
        setDirty();
    }

    public void end(UUID id) {
        this.active.remove(id);
        setDirty();
    }

    public List<Entry> history() {
        return this.history;
    }

    public void record(Entry e, int max) {
        this.history.add(e);
        while (this.history.size() > Math.max(1, max)) {
            this.history.remove(0);
        }
        setDirty();
    }

    /** How many of the encounters gone before came for {@code player} (as a participant) since {@code since}. */
    public int timesFor(UUID player, long since) {
        int n = 0;
        for (Entry e : this.history) {
            if (e.worldTime() >= since && e.participants().contains(player)) {
                n++;
            }
        }
        return n;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    /** Its record read back from what it saved (the world loading; and the tests'). */
    public static EncounterData load(CompoundTag tag) {
        EncounterData d = new EncounterData();
        for (Tag t : tag.getList("Active", Tag.TAG_COMPOUND)) {
            Active a = Active.load((CompoundTag) t);
            d.active.put(a.id, a);
        }
        for (Tag t : tag.getList("History", Tag.TAG_COMPOUND)) {
            d.history.add(Entry.load((CompoundTag) t));
        }
        for (Tag t : tag.getList("Away", Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) t;
            d.away.add(new Away(new ResourceLocation(w.getString("Dimension")), w.getLong("Due"), w.getCompound("Him")));
        }
        d.nextNatural = tag.getLong("NextNatural");
        d.nextOcean = tag.getLong("NextOcean");
        d.cinematic = tag.getBoolean("Cinematic");
        d.seed = tag.getLong("Seed");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag act = new ListTag();
        for (Active a : this.active.values()) {
            act.add(a.save());
        }
        tag.put("Active", act);
        ListTag hist = new ListTag();
        for (Entry e : this.history) {
            hist.add(e.save());
        }
        tag.put("History", hist);
        ListTag gone = new ListTag();
        for (Away w : this.away) {
            CompoundTag t = new CompoundTag();
            t.putString("Dimension", w.dimension.toString());
            t.putLong("Due", w.due);
            t.put("Him", w.him);
            gone.add(t);
        }
        tag.put("Away", gone);
        tag.putLong("NextNatural", this.nextNatural);
        tag.putLong("NextOcean", this.nextOcean);
        tag.putBoolean("Cinematic", this.cinematic);
        tag.putLong("Seed", this.seed);
        return tag;
    }
}
