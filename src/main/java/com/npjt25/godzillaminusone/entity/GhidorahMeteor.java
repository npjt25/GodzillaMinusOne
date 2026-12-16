package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity;
import com.npjt25.godzillaminusone.block.MeteoriteVeinBlock;
import com.npjt25.godzillaminusone.encounter.EncounterData;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.encounter.SettlementFinder;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModBlocks;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Ghidorah's meteor (Ghidorah Meteor in the config; Section 27): the world remembers it, saved (the overworld's data,
 * for every dimension), and it's played out from here, a stage at a time ({@link Stage}), each with its own elapsed
 * ticks, picked up where it was after a reload or a restart:
 *
 * <ol>
 *   <li>ATMOSPHERIC_ENTRY: seen falling (MeteorEntity: the rock that will land), burning, its roar growing;</li>
 *   <li>IMPACT: its flash, its blast of dust, the ground shaking, what's near flung away;</li>
 *   <li>METEOR_GENERATION: its crater dug and its rock laid (MeteorShape), a bounded number of blocks a tick
 *   (blocksPerTick), only where the chunks are loaded, never what can't be broken;</li>
 *   <li>SETTLING: its dust settling (nothing wakes him yet);</li>
 *   <li>DORMANT: for as long as it takes, days or years: a lump of rock, now and then a rumble inside it, a pebble
 *   falling, a flicker of gold deep in a crack, an unnamed blip on a radar; no Ghidorah in the world (he's kept here,
 *   saved, till he's wanted), no boss bar, no name;</li>
 *   <li>PROXIMITY_DETECTED: a player (survival or adventure; creative too if so set; never a spectator) has been within
 *   activationDistance of its outside (not its middle) for activationDwellSeconds;</li>
 *   <li>AWAKENING (5 s): a thud inside, the world muffled, its cracks lighting gold, trembling, sparks, fractures, a
 *   muffled cry, then stillness;</li>
 *   <li>FRACTURING, BREAKOUT, EMERGING, REVEAL: he breaks out (GhidorahEntity's BREAKOUT phase,
 *   tools/make_wyvern.py's meteor_breakout), its rock torn away as he moves (only its own blocks, never what a player
 *   built: what's not its rock stays), a few lumps flung out, the rest left standing round its hollow;</li>
 *   <li>ROARING, TAKEOFF: his roar, then up;</li>
 *   <li>SEARCHING_FOR_VILLAGE, TRAVELING_TO_VILLAGE, VILLAGE_APPROACH, VILLAGE_INVASION: off to the nearest village or
 *   settlement (SettlementFinder; within villageSearchDistance), flying there (not teleported: when he's flown out of
 *   where anything's simulated he's carried on in this record, and put back in the world, the same Ghidorah, where it
 *   is again; never two of him), its sirens wailing and its villagers sheltering as he comes, then his rampage;</li>
 *   <li>FREE_ROAM, COMPLETED: then he's left to himself; done when he's gone.</li>
 * </ol>
 *
 * The world's first Ghidorah comes in it (GhidorahEncounter.claimMeteor: once a world, as before); commands summon more
 * (EncounterCommands' ghidorah meteor ...).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class GhidorahMeteor extends SavedData {
    private static final String NAME = "godzillaminusone_ghidorah_meteor";

    public enum Stage {
        UNINITIALIZED, ATMOSPHERIC_ENTRY, IMPACT, METEOR_GENERATION, SETTLING, DORMANT, PROXIMITY_DETECTED, AWAKENING,
        FRACTURING, BREAKOUT, EMERGING, REVEAL, ROARING, TAKEOFF, SEARCHING_FOR_VILLAGE, TRAVELING_TO_VILLAGE,
        VILLAGE_APPROACH, VILLAGE_INVASION, FREE_ROAM, COMPLETED;

        /** Whether he's still asleep in it (or it hasn't landed). */
        public boolean beforeWaking() {
            return ordinal() <= DORMANT.ordinal();
        }
    }

    /** Its stages' lengths (ticks). */
    public static final int AWAKENING_TICKS = 100;
    /** How far its fall begins (blocks, back along its path from where it lands). */
    public static final double FALL_DISTANCE = 230.0;
    /** Nearer than this to where a Ghidorah's spawned, a player sees it land this far away instead, in front of them. */
    public static final double LAND_AWAY = 110.0;
    /** How many lumps of it are flung out as real falling blocks as he breaks out (the rest is dust and bits). */
    public static final int FLUNG_BLOCKS = 24;

    /** One meteor. */
    public static final class Meteor {
        public UUID id = UUID.randomUUID();
        public UUID encounterId = UUID.randomUUID();
        public ResourceLocation dimension;
        /** Its frame's origin: the middle of the floor of his hollow (set as it lands, from the ground there). */
        public BlockPos origin;
        public boolean grounded;
        public float yaw;
        public long seed;
        public double scale = 1.0;
        public Stage stage = Stage.UNINITIALIZED;
        public int ticks;
        public long landedAt = -1;
        public int fallTicks = 240;
        public boolean awakened;
        public boolean emerged;
        public boolean villageChosen;
        public boolean completed;
        /** Its crater and rock laid so far (a cursor through MeteorShape's blocks), and its breakout's. */
        public int cursor;
        public int phase;
        /** Its Ghidorah: his UUID and, while he's not in the world (asleep in it, or carried on in this record), him. */
        @Nullable
        public UUID ghidorah;
        @Nullable
        public CompoundTag ghidorahTag;
        /** Whoever woke him. */
        @Nullable
        public UUID trigger;
        @Nullable
        public BlockPos village;
        @Nullable
        public String villageName;
        public double cruise = 80.0;
        public long invasionEnds = -1;
        /** Where he is (the last seen, or carried on in this record: virtual). */
        public double vx;
        public double vy;
        public double vz;
        public boolean virtual;
        /** Its quiet signs while he sleeps: when each is next due (game time). */
        public long nextRumble;
        public long nextPebbles;
        public long nextFlicker;
        /** Its veins' gold, fading after he's out: how far it's faded (0: not yet), and when he got out. */
        public int fade;
        public long emergedAt = -1;
        public String outcome = "";
        /** Its veins (packed BlockPos), found as its rock was laid. */
        public long[] veins = new long[0];
        public int flung;
        // ---- not saved
        @Nullable
        MeteorShape shape;
        @Nullable
        UUID sight;
        final Map<UUID, Integer> dwell = new HashMap<>();
        /** His breakout's blocks (packed positions relative to its origin) and when each goes (ticks into it). */
        @Nullable
        int[] removal;
        @Nullable
        int[] removalAt;
        int removalBuilt;
        @Nullable
        List<Integer> removalList;
        int removed;
        int unseen;
        int flicker = -1;
        boolean alarmed;

        public MeteorShape shape() {
            if (this.shape == null) {
                this.shape = new MeteorShape(this.seed, this.scale);
            }
            return this.shape;
        }

        /** Its middle (the world). */
        public Vec3 center() {
            MeteorShape s = shape();
            return new Vec3(this.origin.getX() + 0.5 + MeteorShape.worldX(0.0, s.centerZ(), this.yaw), this.origin.getY() + s.centerY(),
                    this.origin.getZ() + 0.5 + MeteorShape.worldZ(0.0, s.centerZ(), this.yaw));
        }

        /** A point of the world in its frame. */
        public Vec3 local(double x, double y, double z) {
            double dx = x - (this.origin.getX() + 0.5);
            double dz = z - (this.origin.getZ() + 0.5);
            return new Vec3(MeteorShape.localX(dx, dz, this.yaw), y - this.origin.getY(), MeteorShape.localZ(dx, dz, this.yaw));
        }

        /** A point of its frame in the world. */
        public Vec3 world(double x, double y, double z) {
            return new Vec3(this.origin.getX() + 0.5 + MeteorShape.worldX(x, z, this.yaw), this.origin.getY() + y,
                    this.origin.getZ() + 0.5 + MeteorShape.worldZ(x, z, this.yaw));
        }

        /** How far {@code pos} is from its outside (blocks; 0 on it or in it). */
        public double distanceFrom(Vec3 pos) {
            Vec3 l = local(pos.x, pos.y, pos.z);
            return shape().distanceOutside(l.x, l.y, l.z);
        }

        /** Where it begins its fall, relative to where it lands (back up its path). */
        public Vec3 fallFrom() {
            MeteorShape s = shape();
            double x = -s.fx * FALL_DISTANCE;
            double y = -s.fy * FALL_DISTANCE;
            double z = -s.fz * FALL_DISTANCE;
            return new Vec3(MeteorShape.worldX(x, z, this.yaw), y, MeteorShape.worldZ(x, z, this.yaw));
        }

        void enter(Stage stage) {
            this.stage = stage;
            this.ticks = 0;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("Id", this.id);
            t.putUUID("Encounter", this.encounterId);
            t.putString("Dimension", this.dimension.toString());
            t.putLong("Origin", this.origin.asLong());
            t.putBoolean("Grounded", this.grounded);
            t.putFloat("Yaw", this.yaw);
            t.putLong("Seed", this.seed);
            t.putDouble("Scale", this.scale);
            t.putString("Stage", this.stage.name());
            t.putInt("Ticks", this.ticks);
            t.putLong("LandedAt", this.landedAt);
            t.putInt("FallTicks", this.fallTicks);
            t.putBoolean("Awakened", this.awakened);
            t.putBoolean("Emerged", this.emerged);
            t.putBoolean("VillageChosen", this.villageChosen);
            t.putBoolean("Completed", this.completed);
            t.putInt("Cursor", this.cursor);
            t.putInt("Phase", this.phase);
            if (this.ghidorah != null) {
                t.putUUID("Ghidorah", this.ghidorah);
            }
            if (this.ghidorahTag != null) {
                t.put("GhidorahTag", this.ghidorahTag);
            }
            if (this.trigger != null) {
                t.putUUID("Trigger", this.trigger);
            }
            if (this.village != null) {
                t.putLong("Village", this.village.asLong());
            }
            if (this.villageName != null) {
                t.putString("VillageName", this.villageName);
            }
            t.putDouble("Cruise", this.cruise);
            t.putLong("InvasionEnds", this.invasionEnds);
            t.putDouble("VX", this.vx);
            t.putDouble("VY", this.vy);
            t.putDouble("VZ", this.vz);
            t.putBoolean("Virtual", this.virtual);
            t.putLong("NextRumble", this.nextRumble);
            t.putLong("NextPebbles", this.nextPebbles);
            t.putLong("NextFlicker", this.nextFlicker);
            t.putInt("Fade", this.fade);
            t.putLong("EmergedAt", this.emergedAt);
            t.putString("Outcome", this.outcome);
            t.putLongArray("Veins", this.veins);
            t.putInt("Flung", this.flung);
            return t;
        }

        public static Meteor load(CompoundTag t) {
            Meteor m = new Meteor();
            m.id = t.getUUID("Id");
            m.encounterId = t.hasUUID("Encounter") ? t.getUUID("Encounter") : m.id;
            m.dimension = new ResourceLocation(t.getString("Dimension"));
            m.origin = BlockPos.of(t.getLong("Origin"));
            m.grounded = t.getBoolean("Grounded");
            m.yaw = t.getFloat("Yaw");
            m.seed = t.getLong("Seed");
            m.scale = t.contains("Scale") ? t.getDouble("Scale") : 1.0;
            try {
                m.stage = Stage.valueOf(t.getString("Stage"));
            } catch (IllegalArgumentException e) {
                m.stage = Stage.DORMANT;
            }
            m.ticks = t.getInt("Ticks");
            m.landedAt = t.getLong("LandedAt");
            m.fallTicks = Math.max(1, t.getInt("FallTicks"));
            m.awakened = t.getBoolean("Awakened");
            m.emerged = t.getBoolean("Emerged");
            m.villageChosen = t.getBoolean("VillageChosen");
            m.completed = t.getBoolean("Completed");
            m.cursor = t.getInt("Cursor");
            m.phase = t.getInt("Phase");
            m.ghidorah = t.hasUUID("Ghidorah") ? t.getUUID("Ghidorah") : null;
            m.ghidorahTag = t.contains("GhidorahTag", Tag.TAG_COMPOUND) ? t.getCompound("GhidorahTag") : null;
            m.trigger = t.hasUUID("Trigger") ? t.getUUID("Trigger") : null;
            m.village = t.contains("Village") ? BlockPos.of(t.getLong("Village")) : null;
            m.villageName = t.contains("VillageName") ? t.getString("VillageName") : null;
            m.cruise = t.getDouble("Cruise");
            m.invasionEnds = t.getLong("InvasionEnds");
            m.vx = t.getDouble("VX");
            m.vy = t.getDouble("VY");
            m.vz = t.getDouble("VZ");
            m.virtual = t.getBoolean("Virtual");
            m.nextRumble = t.getLong("NextRumble");
            m.nextPebbles = t.getLong("NextPebbles");
            m.nextFlicker = t.getLong("NextFlicker");
            m.fade = t.getInt("Fade");
            m.emergedAt = t.getLong("EmergedAt");
            m.outcome = t.getString("Outcome");
            m.veins = t.getLongArray("Veins");
            m.flung = t.getInt("Flung");
            return m;
        }
    }

    private final List<Meteor> meteors = new ArrayList<>();
    /** Nothing moves on by itself (commands only), and nothing wakes him but a command (cinematic). */
    private boolean paused;
    private boolean cinematic;

    public static GhidorahMeteor get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(GhidorahMeteor::load, GhidorahMeteor::new, NAME);
    }

    private static GhidorahMeteor load(CompoundTag tag) {
        GhidorahMeteor d = new GhidorahMeteor();
        for (Tag t : tag.getList("Meteors", Tag.TAG_COMPOUND)) {
            d.meteors.add(Meteor.load((CompoundTag) t));
        }
        d.paused = tag.getBoolean("Paused");
        d.cinematic = tag.getBoolean("Cinematic");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Meteor m : this.meteors) {
            list.add(m.save());
        }
        tag.put("Meteors", list);
        tag.putBoolean("Paused", this.paused);
        tag.putBoolean("Cinematic", this.cinematic);
        return tag;
    }

    public List<Meteor> all() {
        return this.meteors;
    }

    /** The meteor most recently come down in {@code level} that isn't over yet (else the last of all), or null. */
    @Nullable
    public Meteor latest(ServerLevel level) {
        Meteor last = null;
        for (Meteor m : this.meteors) {
            if (m.dimension.equals(level.dimension().location())) {
                if (!m.completed) {
                    last = m;
                } else if (last == null || last.completed) {
                    last = m;
                }
            }
        }
        return last;
    }

    @Nullable
    public Meteor byId(UUID id) {
        for (Meteor m : this.meteors) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    @Nullable
    public Meteor byGhidorah(UUID ghidorah) {
        for (Meteor m : this.meteors) {
            if (ghidorah.equals(m.ghidorah)) {
                return m;
            }
        }
        return null;
    }

    public boolean paused() {
        return this.paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
        setDirty();
    }

    public boolean cinematic() {
        return this.cinematic;
    }

    public void setCinematic(boolean cinematic) {
        this.cinematic = cinematic;
        setDirty();
    }

    /** Forget every meteor (its blocks stay where they are; nothing more will come of them). Game tests and commands. */
    public void reset() {
        this.meteors.clear();
        this.paused = false;
        this.cinematic = false;
        setDirty();
    }

    // ------------------------------------------------------------------ beginning one

    /**
     * The world's first Ghidorah, spawned: he comes in a meteor instead, landing where he was spawned (or, if a player
     * is nearer than LAND_AWAY to there, LAND_AWAY in front of them, so they see it land and can walk up to it), and
     * he's kept in its record till he wakes (he leaves the world now).
     */
    public static Meteor begin(ServerLevel level, GhidorahEntity ghidorah) {
        CompoundTag tag = ghidorah.saveWithoutId(new CompoundTag());
        tag.putBoolean("WantsEntrance", false);
        Meteor m = summon(level, ghidorah.position(), null, tag, ghidorah.getUUID());
        ghidorah.discard();
        return m;
    }

    /**
     * A meteor (commands, and begin): landing at {@code at} (or in front of the nearest player, LAND_AWAY off, if one's
     * nearer than that), facing them; {@code ghidorahTag} is who's in it (null: a new Ghidorah).
     */
    public static Meteor summon(ServerLevel level, Vec3 at, @Nullable ServerPlayer near, @Nullable CompoundTag ghidorahTag, @Nullable UUID ghidorahId) {
        GhidorahMeteor data = get(level.getServer());
        Meteor m = new Meteor();
        m.dimension = level.dimension().location();
        m.seed = level.getRandom().nextLong() ^ level.getGameTime() * 31L;
        m.scale = Config.METEOR_SCALE.get();
        m.fallTicks = Config.METEOR_ENTRY_SECONDS.get() * 20;
        ServerPlayer viewer = near;
        if (viewer == null) {
            double best = LAND_AWAY * LAND_AWAY;
            for (ServerPlayer p : level.players()) {
                double d = p.position().distanceToSqr(at);
                if (d < best && !p.isSpectator()) {
                    best = d;
                    viewer = p;
                }
            }
        }
        Vec3 land = at;
        if (viewer != null && viewer.position().distanceTo(at) < LAND_AWAY) {
            Vec3 way = at.subtract(viewer.position()).multiply(1.0, 0.0, 1.0);
            if (way.lengthSqr() < 4.0) {
                way = Vec3.directionFromRotation(0.0F, viewer.getYRot());
            }
            land = viewer.position().add(way.normalize().scale(LAND_AWAY));
        }
        // facing whoever's watching (his head, and where he breaks out, toward them)
        if (viewer != null) {
            Vec3 to = viewer.position().subtract(land);
            m.yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        } else {
            m.yaw = level.getRandom().nextFloat() * 360.0F;
        }
        m.origin = BlockPos.containing(land);
        m.ghidorahTag = ghidorahTag;
        m.ghidorah = ghidorahId;
        groundIt(level, m);
        m.enter(Stage.ATMOSPHERIC_ENTRY);
        data.meteors.add(m);
        data.setDirty();
        return m;
    }

    /** Its origin set from the ground where it lands (if that's loaded): BURIED of its height into it. */
    private static boolean groundIt(ServerLevel level, Meteor m) {
        if (m.grounded) {
            return true;
        }
        MeteorShape s = m.shape();
        int[] heights = new int[49];
        int n = 0;
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) {
                double lx = s.ox * 0.9 * i / 3.0;
                double lz = s.centerZ() + s.oz * 0.9 * j / 3.0;
                int x = Mth.floor(m.origin.getX() + 0.5 + MeteorShape.worldX(lx, lz, m.yaw));
                int z = Mth.floor(m.origin.getZ() + 0.5 + MeteorShape.worldZ(lx, lz, m.yaw));
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    return false;
                }
                heights[n++] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            }
        }
        Arrays.sort(heights);
        int ground = heights[24];
        int y = ground - (int) Math.round(s.groundLevel());
        y = Mth.clamp(y, level.getMinBuildHeight() + 2 - (int) Math.floor(s.bottom()), level.getMaxBuildHeight() - 2 - (int) Math.ceil(s.top() + 6.0));
        m.origin = new BlockPos(m.origin.getX(), y, m.origin.getZ());
        m.grounded = true;
        return true;
    }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        GhidorahMeteor data = get(level.getServer());
        if (data.meteors.isEmpty()) {
            return;
        }
        ResourceLocation dim = level.dimension().location();
        for (Meteor m : new ArrayList<>(data.meteors)) {
            if (!m.dimension.equals(dim) || m.stage == Stage.COMPLETED && m.fade >= 3) {
                continue;
            }
            if (!data.paused) {
                step(level, data, m);
            } else {
                keepSight(level, m);
            }
            data.setDirty();
        }
    }

    private static void step(ServerLevel level, GhidorahMeteor data, Meteor m) {
        m.ticks++;
        switch (m.stage) {
            case UNINITIALIZED -> m.enter(Stage.ATMOSPHERIC_ENTRY);
            case ATMOSPHERIC_ENTRY -> entry(level, m);
            case IMPACT -> impact(level, m);
            case METEOR_GENERATION -> generate(level, m, Config.METEOR_BLOCK_BUDGET.get());
            case SETTLING -> settling(level, m);
            case DORMANT -> dormant(level, data, m);
            case PROXIMITY_DETECTED -> {
                m.awakened = true;
                m.enter(Stage.AWAKENING);
            }
            case AWAKENING -> awakening(level, m);
            case FRACTURING, BREAKOUT, EMERGING, REVEAL -> breakout(level, m);
            case ROARING, TAKEOFF -> rising(level, m);
            case SEARCHING_FOR_VILLAGE -> search(level, m);
            case TRAVELING_TO_VILLAGE, VILLAGE_APPROACH -> travel(level, m);
            case VILLAGE_INVASION -> invasion(level, m);
            case FREE_ROAM -> roam(level, m);
            default -> {
            }
        }
        if (m.emergedAt >= 0) {
            aftermath(level, m);
        }
    }

    // ------------------------------------------------------------------ coming down

    /** The rock seen falling (MeteorEntity): kept while it's falling and till its blocks are down. */
    public static boolean wantsSight(MeteorEntity e) {
        if (!(e.level() instanceof ServerLevel level) || e.meteor() == null) {
            return false;
        }
        Meteor m = get(level.getServer()).byId(e.meteor());
        return m != null && e.getUUID().equals(m.sight)
                && (m.stage == Stage.ATMOSPHERIC_ENTRY || m.stage == Stage.IMPACT || m.stage == Stage.METEOR_GENERATION);
    }

    private static void keepSight(ServerLevel level, Meteor m) {
        boolean wanted = m.stage == Stage.ATMOSPHERIC_ENTRY || m.stage == Stage.IMPACT || m.stage == Stage.METEOR_GENERATION;
        if (!wanted || !level.isLoaded(m.origin)) {
            return;
        }
        Entity e = m.sight == null ? null : level.getEntity(m.sight);
        if (e instanceof MeteorEntity) {
            return;
        }
        MeteorEntity sight = ModEntities.GHIDORAH_METEOR.get().create(level);
        if (sight == null) {
            return;
        }
        long start = level.getGameTime() - (m.stage == Stage.ATMOSPHERIC_ENTRY ? m.ticks : m.fallTicks);
        sight.setup(m.id, m.seed, m.scale, m.yaw, start, m.fallTicks, m.fallFrom());
        sight.moveTo(m.origin.getX() + 0.5, m.origin.getY(), m.origin.getZ() + 0.5, 0.0F, 0.0F);
        if (level.addFreshEntity(sight)) {
            m.sight = sight.getUUID();
        }
    }

    private static void entry(ServerLevel level, Meteor m) {
        groundIt(level, m);
        keepSight(level, m);
        int t = m.ticks;
        double p = t / (double) m.fallTicks;
        Vec3 at = Vec3.atBottomCenterOf(m.origin).add(m.fallFrom().scale(1.0 - Math.pow(p, MeteorEntity.FALL_POWER)));
        // its roar growing as it comes: a far rumble, then the rush of the air and its burning, then a roar
        if (t % 40 == 1) {
            sound(level, m, at, ModSounds.KING_GHIDORAH_RUMBLE.get(), 700.0, 0.4F + 0.8F * (float) p, 0.5F + 0.2F * (float) p);
        }
        if (p > 0.35 && t % 30 == 5) {
            sound(level, m, at, SoundEvents.ELYTRA_FLYING, 600.0, 0.4F + 0.9F * (float) p, 0.5F);
            sound(level, m, at, SoundEvents.BLAZE_BURN, 600.0, 0.5F + 0.8F * (float) p, 0.4F);
        }
        if (p > 0.7 && t % 20 == 9) {
            sound(level, m, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 700.0, 0.6F + 0.8F * (float) p, 0.45F);
        }
        if (p > 0.6 && t % 10 == 0) {
            ModNetwork.shake(level, Vec3.atCenterOf(m.origin), 260.0, 0.25F + 0.9F * (float) (p - 0.6), 0.6F);
        }
        if (t >= m.fallTicks) {
            m.enter(Stage.IMPACT);
        }
    }

    private static void impact(ServerLevel level, Meteor m) {
        if (!groundIt(level, m) || !level.isLoaded(m.origin)) {
            return;     // (waits for its ground to be loaded)
        }
        keepSight(level, m);
        if (m.ticks == 1 || m.landedAt < 0) {
            m.landedAt = level.getGameTime();
            MeteorShape s = m.shape();
            Vec3 c = m.center();
            Vec3 ground = m.world(0.0, s.groundLevel(), s.centerZ());
            ModNetwork.sendNear(level, ground, 512.0, new FxPacket(FxPacket.Type.METEOR, ground, 0.0F, (float) Math.max(s.ox, s.oz)));
            for (ServerPlayer p : level.players()) {
                double d = p.position().distanceTo(c);
                if (d < 600.0) {
                    level.sendParticles(p, ParticleTypes.FLASH, true, c.x, c.y, c.z, 6, s.ox * 0.4, s.oy * 0.4, s.oz * 0.4, 0.0);
                    level.sendParticles(p, ParticleTypes.EXPLOSION_EMITTER, true, ground.x, ground.y + 2.0, ground.z, 8, s.ox * 0.6, 3.0, s.oz * 0.6, 0.0);
                }
                if (d < 160.0) {
                    // (muffled: the blast's ringing in their ears)
                    ModNetwork.send(p, new FxPacket(FxPacket.Type.METEOR, p.position(), 1.0F, (float) (3.0 * (1.0 - d / 160.0) + 1.0)));
                }
            }
            sound(level, m, ground, SoundEvents.GENERIC_EXPLODE, 900.0, 3.0F, 0.45F);
            sound(level, m, ground, ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), 700.0, 3.0F, 0.7F);
            sound(level, m, ground, ModSounds.GODZILLA_STOMP.get(), 700.0, 3.0F, 0.5F);
            ModNetwork.shake(level, ground, 320.0, 3.0F, 2.5F);
            ModNetwork.sendNear(level, ground, 400.0, new FxPacket(FxPacket.Type.STOMP, ground, (float) (Math.max(s.ox, s.oz) * 0.25), 0.0F));
            // what's where it lands, or near, flung away
            double reach = Math.max(s.ox, s.oz) * 1.5 + 10.0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(reach, s.oy + 12.0, reach))) {
                if (e instanceof GhidorahEntity || e.isSpectator()) {
                    continue;
                }
                Vec3 away = e.position().subtract(c).multiply(1.0, 0.0, 1.0);
                double d = away.length();
                away = d > 1.0E-3 ? away.scale(1.0 / d) : new Vec3(1.0, 0.0, 0.0);
                float near = (float) Mth.clamp(1.0 - d / reach, 0.0, 1.0);
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.KAIJU, null), 6.0F + 24.0F * near);
                e.push(away.x * (1.0 + 3.0 * near), 0.6 + 1.2 * near, away.z * (1.0 + 3.0 * near));
                e.hurtMarked = true;
            }
            KaijuEncounterManager.scatter(level, ground, ground, 220.0, false);
        }
        m.cursor = 0;
        m.phase = 0;
        m.enter(Stage.METEOR_GENERATION);
    }

    // ------------------------------------------------------------------ its crater and its rock

    /** How far out its crater reaches (in its frame: across, along), and how deep it is in the middle. */
    private static double craterX(MeteorShape s) {
        return s.ox * 1.5;
    }

    private static double craterZ(MeteorShape s) {
        return s.oz * 1.55;
    }

    private static final double CRATER_DEPTH = 9.0;
    private static final double CRATER_OUT = 1.75;

    /** The box (the world's) of what's looked at for its crater, then for its rock. */
    private static int[] box(Meteor m, boolean crater) {
        MeteorShape s = m.shape();
        double hx;
        double hz;
        double cz = s.centerZ();
        if (crater) {
            hx = craterX(s) * CRATER_OUT;
            hz = craterZ(s) * CRATER_OUT;
        } else {
            hx = s.reachX();
            hz = s.reachZ();
        }
        double a = m.yaw * Mth.DEG_TO_RAD;
        double c = Math.abs(Math.cos(a));
        double sn = Math.abs(Math.sin(a));
        double wx = hx * c + hz * sn;
        double wz = hx * sn + hz * c;
        Vec3 mid = m.world(0.0, 0.0, cz);
        int x0 = Mth.floor(mid.x - wx);
        int x1 = Mth.floor(mid.x + wx);
        int z0 = Mth.floor(mid.z - wz);
        int z1 = Mth.floor(mid.z + wz);
        int y0 = m.origin.getY() + Mth.floor(s.centerY() - s.reachY());
        int y1 = m.origin.getY() + Mth.ceil(s.centerY() + s.reachY());
        return new int[]{x0, x1, y0, y1, z0, z1};
    }

    /**
     * Lay down to {@code budget} blocks of its crater, then its rock (a cursor through each, saved): returns true once
     * it's all down. Waits (without going on) where a chunk isn't loaded.
     */
    static boolean generate(ServerLevel level, Meteor m, int budget) {
        if (!m.grounded && !groundIt(level, m)) {
            return false;
        }
        keepSight(level, m);
        MeteorShape s = m.shape();
        int placed = 0;
        int looked = 0;
        // (as long: a budget of Integer.MAX_VALUE, everything at once, would overflow)
        long lookLimit = (long) budget * 16L;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        if (m.phase == 0) {
            int[] b = box(m, true);
            int nx = b[1] - b[0] + 1;
            int nz = b[5] - b[4] + 1;
            int total = nx * nz;
            while (m.cursor < total && placed < budget && looked < lookLimit) {
                int x = b[0] + m.cursor % nx;
                int z = b[4] + m.cursor / nx;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    return false;
                }
                placed += craterColumn(level, m, s, x, z, pos);
                looked += 8;
                m.cursor++;
            }
            if (m.cursor < total) {
                return false;
            }
            m.phase = 1;
            m.cursor = 0;
        }
        if (m.phase == 1) {
            int[] b = box(m, false);
            int nx = b[1] - b[0] + 1;
            int ny = b[3] - b[2] + 1;
            int nz = b[5] - b[4] + 1;
            int total = nx * ny * nz;
            List<Long> veins = new ArrayList<>();
            boolean omm = Config.METEOR_OH_MY_METEORS_ROCK.get();
            while (m.cursor < total && placed < budget && looked < lookLimit) {
                int i = m.cursor;
                int x = b[0] + i % nx;
                int y = b[2] + (i / nx) % ny;
                int z = b[4] + i / (nx * ny);
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    break;
                }
                looked++;
                m.cursor++;
                if (y <= level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 1) {
                    continue;
                }
                Vec3 l = m.local(x + 0.5, y + 0.5, z + 0.5);
                int code = s.at(l.x, l.y, l.z);
                if (code == MeteorShape.M_AIR) {
                    continue;
                }
                pos.set(x, y, z);
                BlockState here = level.getBlockState(pos);
                if (code == MeteorShape.M_HOLLOW) {
                    if (!here.isAir() && breakable(level, pos, here)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        placed++;
                    }
                    continue;
                }
                BlockState rock = block(code, s.hash(l.x, l.y, l.z, 11), omm);
                if (here == rock) {
                    continue;
                }
                if (here.isAir() || here.canBeReplaced() || breakable(level, pos, here)) {
                    level.setBlock(pos, rock, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    placed++;
                    if (code == MeteorShape.M_VEIN) {
                        veins.add(pos.asLong());
                    }
                }
            }
            if (!veins.isEmpty()) {
                long[] all = Arrays.copyOf(m.veins, m.veins.length + veins.size());
                for (int k = 0; k < veins.size(); k++) {
                    all[m.veins.length + k] = veins.get(k);
                }
                m.veins = all;
            }
            if (m.cursor < total) {
                return false;
            }
            m.phase = 2;
            m.cursor = 0;
        }
        if (m.stage == Stage.METEOR_GENERATION) {
            m.enter(Stage.SETTLING);
        }
        return true;
    }

    /** Whether the meteor may break what's at {@code pos}: what anything may (Destruction), and nothing holding things. */
    private static boolean breakable(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.hasBlockEntity() && Destruction.canBreak(level, pos, state, null);
    }

    /** One column of its crater: dug out (a bowl), its rim heaped with rubble, the ground round it scorched. */
    private static int craterColumn(ServerLevel level, Meteor m, MeteorShape s, int x, int z, BlockPos.MutableBlockPos pos) {
        Vec3 l = m.local(x + 0.5, 0.0, z + 0.5);
        double cz = s.centerZ() + s.oz * 0.1;
        double rx = l.x / craterX(s);
        double rz = (l.z - cz) / craterZ(s);
        double rho = Math.sqrt(rx * rx + rz * rz) * (1.0 + 0.08 * s.noise(l.x * 0.06, 0.0, l.z * 0.06, 12));
        if (rho > CRATER_OUT) {
            return 0;
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        pos.set(x, top, z);
        BlockState surface = level.getBlockState(pos);
        if (!surface.getFluidState().isEmpty()) {
            return 0;       // (water: no crater dug in it)
        }
        int groundY = m.origin.getY() + (int) Math.round(s.groundLevel());
        double grain = s.hash(x, 0, z, 13);
        int changed = 0;
        if (rho < 1.0) {
            double depth = CRATER_DEPTH * (1.0 - rho * rho) * (0.85 + 0.3 * grain);
            int floor = (int) Math.round(groundY - depth);
            for (int y = Math.min(top, floor + 40); y >= floor; y--) {
                pos.set(x, y, z);
                BlockState st = level.getBlockState(pos);
                if (!st.isAir() && breakable(level, pos, st)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    changed++;
                }
            }
            pos.set(x, floor - 1, z);
            changed += scorch(level, pos, grain, 0.75);
        } else if (rho < 1.3) {
            // the rim: rubble heaped round it, more ahead (where it was going), and the ground under it scorched
            double ahead = Math.max(0.0, rz) * 0.6;
            int rim = (int) Math.round((3.2 + 1.5 * ahead) * (1.0 - Math.abs(rho - 1.12) / 0.18) * (0.7 + 0.6 * grain));
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            pos.set(x, ground - 1, z);
            changed += scorch(level, pos, grain, 0.5);
            for (int k = 0; k < rim; k++) {
                pos.set(x, ground + k, z);
                BlockState st = level.getBlockState(pos);
                if (st.isAir() || st.canBeReplaced()) {
                    level.setBlock(pos, rubble(s.hash(x, ground + k, z, 14)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    changed++;
                }
            }
        } else {
            // scorched round about, less and less further out
            double chance = 0.5 * (1.0 - (rho - 1.3) / (CRATER_OUT - 1.3));
            if (grain < chance) {
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                pos.set(x, ground - 1, z);
                changed += scorch(level, pos, s.hash(x, 1, z, 15), 1.0);
            }
        }
        return changed;
    }

    /** The ground at {@code pos} burnt (and what grew on it gone), {@code share} of the time. */
    private static int scorch(ServerLevel level, BlockPos.MutableBlockPos pos, double grain, double share) {
        if (grain > share) {
            return 0;
        }
        BlockState st = level.getBlockState(pos);
        if (st.isAir() || !st.isSolidRender(level, pos) || !breakable(level, pos, st)) {
            return 0;
        }
        double g = grain / Math.max(share, 1.0E-3);
        BlockState burnt = g < 0.32 ? Blocks.COARSE_DIRT.defaultBlockState() : g < 0.52 ? Blocks.BLACKSTONE.defaultBlockState()
                : g < 0.66 ? Blocks.BASALT.defaultBlockState() : g < 0.78 ? Blocks.TUFF.defaultBlockState()
                : g < 0.9 ? Blocks.GRAVEL.defaultBlockState() : g < 0.95 ? Blocks.SMOOTH_BASALT.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState();
        level.setBlock(pos, burnt, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        BlockPos up = pos.above();
        BlockState over = level.getBlockState(up);
        if (!over.isAir() && over.canBeReplaced() && over.getFluidState().isEmpty()) {
            level.setBlock(up, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return 1;
    }

    private static BlockState rubble(double g) {
        return g < 0.3 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : g < 0.5 ? Blocks.TUFF.defaultBlockState()
                : g < 0.65 ? Blocks.GRAVEL.defaultBlockState() : g < 0.8 ? Blocks.COARSE_DIRT.defaultBlockState()
                : g < 0.92 ? Blocks.BLACKSTONE.defaultBlockState() : ModBlocks.METEORITE.get().defaultBlockState();
    }

    /** The block for one of MeteorShape's codes ({@code grain}: chance, 0 to 1, for its way round). Both sides. */
    public static BlockState block(int code, double grain, boolean ohMyMeteors) {
        return switch (code) {
            case MeteorShape.M_VEIN -> ModBlocks.METEORITE_VEIN.get().defaultBlockState();
            case MeteorShape.M_BLACKSTONE -> Blocks.BLACKSTONE.defaultBlockState();
            case MeteorShape.M_BASALT -> Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    grain < 0.6 ? Direction.Axis.Y : grain < 0.8 ? Direction.Axis.X : Direction.Axis.Z);
            case MeteorShape.M_SMOOTH_BASALT -> Blocks.SMOOTH_BASALT.defaultBlockState();
            case MeteorShape.M_TUFF -> Blocks.TUFF.defaultBlockState();
            case MeteorShape.M_DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
            case MeteorShape.M_COBBLED_DEEPSLATE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case MeteorShape.M_OBSIDIAN -> Blocks.OBSIDIAN.defaultBlockState();
            case MeteorShape.M_MAGMA -> Blocks.MAGMA_BLOCK.defaultBlockState();
            case MeteorShape.M_GILDED -> Blocks.GILDED_BLACKSTONE.defaultBlockState();
            case MeteorShape.M_OMM_ROCK -> {
                Block omm = ohMyMeteors ? ohMyMeteorsRock() : null;
                yield omm != null ? omm.defaultBlockState() : ModBlocks.METEORITE.get().defaultBlockState();
            }
            default -> ModBlocks.METEORITE.get().defaultBlockState();
        };
    }

    @Nullable
    private static Block ohMyMeteorsRock;
    private static boolean lookedForOhMyMeteors;

    /** Oh My Meteors' meteoric rock, if it's installed (looked up by name: nothing of it is needed). */
    @Nullable
    public static Block ohMyMeteorsRock() {
        if (!lookedForOhMyMeteors) {
            lookedForOhMyMeteors = true;
            for (String name : new String[]{"meteoric_rock", "meteorite_block", "meteoric_stone"}) {
                ResourceLocation id = new ResourceLocation("ohmymeteors", name);
                if (ForgeRegistries.BLOCKS.containsKey(id)) {
                    ohMyMeteorsRock = ForgeRegistries.BLOCKS.getValue(id);
                    break;
                }
            }
        }
        return ohMyMeteorsRock;
    }

    // ------------------------------------------------------------------ settling, and asleep

    private static void settling(ServerLevel level, Meteor m) {
        int settle = Config.METEOR_SETTLING_SECONDS.get() * 20;
        if (m.ticks % 10 == 0 && level.isLoaded(m.origin)) {
            float left = 1.0F - Mth.clamp(m.ticks / (float) Math.max(1, settle), 0.0F, 1.0F);
            MeteorShape s = m.shape();
            int n = (int) (12 * left) + 2;
            for (int i = 0; i < n; i++) {
                Vec3 p = surfacePoint(level, m, s);
                far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 2, 1.5, 0.02);
                if (i % 3 == 0) {
                    far(level, ParticleTypes.LARGE_SMOKE, p, 3, 2.0, 0.03);
                }
            }
        }
        if (m.ticks >= settle) {
            long now = level.getGameTime();
            m.nextRumble = now + 600 + level.getRandom().nextInt(1200);
            m.nextPebbles = now + 400 + level.getRandom().nextInt(800);
            m.nextFlicker = now + 900 + level.getRandom().nextInt(1500);
            m.enter(Stage.DORMANT);
        }
    }

    /** A point on its outside (above the ground), at random. */
    private static Vec3 surfacePoint(ServerLevel level, Meteor m, MeteorShape s) {
        for (int k = 0; k < 8; k++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0;
            double u = 0.15 + level.getRandom().nextDouble() * 0.85;
            double dx = Math.cos(a) * Math.sqrt(1.0 - u * u);
            double dz = Math.sin(a) * Math.sqrt(1.0 - u * u);
            double dy = u;
            // walk in from well outside till it meets its rock
            for (double r = Math.max(s.ox, Math.max(s.oy, s.oz)) + 8.0; r > 0.0; r -= 1.0) {
                double x = dx * r;
                double y = s.centerY() + dy * r;
                double z = s.centerZ() + dz * r;
                if (s.outside(x, y, z) <= 0.0) {
                    if (y > s.groundLevel()) {
                        return m.world(x + dx * 1.2, y + dy * 1.2, z + dz * 1.2);
                    }
                    break;
                }
            }
        }
        return m.world(0.0, s.top() + 1.0, s.centerZ());
    }

    private static void dormant(ServerLevel level, GhidorahMeteor data, Meteor m) {
        long now = level.getGameTime();
        if (m.ticks % 20 == 0 && !data.cinematic) {
            ServerPlayer woke = watch(level, m);
            if (woke != null) {
                m.trigger = woke.getUUID();
                m.dwell.clear();
                m.enter(Stage.PROXIMITY_DETECTED);
                return;
            }
        }
        if (!Config.METEOR_DORMANT_EFFECTS.get() || !level.isLoaded(m.origin) || !someoneNear(level, m, 192.0)) {
            return;
        }
        RandomSource random = level.getRandom();
        MeteorShape s = m.shape();
        if (now >= m.nextRumble) {
            m.nextRumble = now + 600 + random.nextInt(1201);           // (every 30 to 90 s)
            for (ServerPlayer p : level.players()) {
                double d = p.position().distanceTo(m.center());
                if (d < 140.0) {
                    KaijuEncounterManager.hear(p, ModSounds.KING_GHIDORAH_RUMBLE.get(), toward(p, m.center()), 0.18F + 0.25F * (float) (1.0 - d / 140.0), 0.45F);
                }
            }
        }
        if (now >= m.nextPebbles) {
            m.nextPebbles = now + 400 + random.nextInt(801);            // (every 20 to 60 s)
            Vec3 p = surfacePoint(level, m, s);
            far(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), p, 6, 0.6, 0.05);
            far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 1, 0.4, 0.01);
            level.playSound(null, p.x, p.y, p.z, SoundEvents.TUFF_HIT, SoundSource.BLOCKS, 1.0F, 0.7F);
        }
        if (now >= m.nextFlicker) {
            m.nextFlicker = now + 900 + random.nextInt(1501);           // (every 45 to 120 s)
            m.flicker = 0;
        }
        if (m.flicker >= 0) {
            // a few veins deep in a crack, gold for a moment, a crackle, a wisp of smoke; then dark again
            if (m.flicker == 0 && m.veins.length > 0) {
                int start = random.nextInt(m.veins.length);
                for (int k = 0; k < Math.min(6, m.veins.length); k++) {
                    BlockPos v = BlockPos.of(m.veins[(start + k * 7) % m.veins.length]);
                    glow(level, v, 1);
                    far(level, ParticleTypes.ELECTRIC_SPARK, Vec3.atCenterOf(v), 3, 0.4, 0.05);
                    far(level, ParticleTypes.SMOKE, Vec3.atCenterOf(v), 2, 0.3, 0.01);
                }
                level.playSound(null, m.center().x, m.center().y, m.center().z, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 0.6F, 0.6F);
            }
            if (++m.flicker > 16) {
                m.flicker = -1;
                for (long v : m.veins) {
                    BlockPos p = BlockPos.of(v);
                    if (level.isLoaded(p) && level.getBlockState(p).is(ModBlocks.METEORITE_VEIN.get())
                            && level.getBlockState(p).getValue(MeteoriteVeinBlock.GLOW) != 0) {
                        glow(level, p, 0);
                    }
                }
            }
        }
    }

    private static boolean someoneNear(ServerLevel level, Meteor m, double range) {
        Vec3 c = m.center();
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(c) < range * range) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code p} may wake him: alive, not a spectator or a fake player, and in creative only if so set. */
    public static boolean eligible(ServerPlayer p) {
        return eligible(p.isAlive(), p.isSpectator(), p instanceof FakePlayer, p.isCreative());
    }

    /** The same, from what's known of a player: alive, a spectator, a fake player (a machine's), in creative. */
    public static boolean eligible(boolean alive, boolean spectator, boolean fake, boolean creative) {
        return alive && !spectator && !fake && (!creative || Config.METEOR_CREATIVE_WAKES.get());
    }

    /**
     * (Every second, asleep) the player who's been near enough its outside long enough to wake him, if one has; and
     * it's all down, its ground's loaded, and nothing's turning into anything nearby.
     */
    @Nullable
    private static ServerPlayer watch(ServerLevel level, Meteor m) {
        if (!level.isLoaded(m.origin) || m.phase < 2) {
            return null;
        }
        double range = Config.METEOR_ACTIVATION_DISTANCE.get();
        int dwell = Config.METEOR_ACTIVATION_DWELL.get() * 20;
        Vec3 c = m.center();
        double reach = range + Math.max(m.shape().ox, Math.max(m.shape().oy, m.shape().oz)) + 8.0;
        ServerPlayer woke = null;
        for (ServerPlayer p : level.players()) {
            boolean near = eligible(p) && p.position().distanceToSqr(c) < reach * reach
                    && m.distanceFrom(p.position().add(0.0, 1.0, 0.0)) <= range;
            if (!near) {
                m.dwell.remove(p.getUUID());
                continue;
            }
            int t = m.dwell.merge(p.getUUID(), 20, Integer::sum);
            if (t >= Math.max(20, dwell) && woke == null) {
                woke = p;
            }
        }
        if (woke != null && !level.getEntitiesOfClass(GhidorahEntity.class, new AABB(c, c).inflate(300.0), GhidorahEntity::isTransforming).isEmpty()) {
            return null;
        }
        return woke;
    }

    // ------------------------------------------------------------------ waking

    private static void awakening(ServerLevel level, Meteor m) {
        int t = m.ticks;
        MeteorShape s = m.shape();
        Vec3 c = m.center();
        // (his breakout's blocks worked out meanwhile, a slice a tick)
        buildRemoval(m, 6000);
        if (!level.isLoaded(m.origin)) {
            return;
        }
        if (t == 1) {
            // a thud deep inside it, and the world gone quiet round it; bits falling off it; a faint gold in its cracks
            for (ServerPlayer p : level.players()) {
                double d = p.position().distanceTo(c);
                if (d < 220.0) {
                    KaijuEncounterManager.hear(p, ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), toward(p, c), 0.5F + 0.6F * (float) (1.0 - d / 220.0), 0.45F);
                    KaijuEncounterManager.hear(p, ModSounds.GODZILLA_STOMP.get(), toward(p, c), 0.5F + 0.5F * (float) (1.0 - d / 220.0), 0.5F);
                }
                if (d < 120.0) {
                    ModNetwork.send(p, new FxPacket(FxPacket.Type.METEOR, p.position(), 1.0F, 2.0F));
                }
            }
            glowVeins(level, m, 1, 0.25);
            fragments(level, m, s, 3);
        }
        if (t == 20) {
            // it trembles; more of its cracks light; dust from under it
            ModNetwork.shake(level, c, 120.0, 0.6F, 1.2F);
            glowVeins(level, m, 1, 0.6);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2.0 / 16.0;
                Vec3 p = m.world(Math.cos(a) * s.ox * 0.95, s.groundLevel() + 0.5, s.centerZ() + Math.sin(a) * s.oz * 0.95);
                far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 2, 1.5, 0.02);
                far(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState()), p, 6, 1.5, 0.1);
            }
            sound(level, m, c, ModSounds.KING_GHIDORAH_RUMBLE.get(), 220.0, 1.0F, 0.55F);
        }
        if (t == 40) {
            // gold lightning running through its cracks; bits breaking off
            glowVeins(level, m, 2, 1.0);
            sparks(level, m, 40);
            fragments(level, m, s, 4);
            ModNetwork.shake(level, c, 140.0, 0.9F, 1.0F);
            sound(level, m, c, ModSounds.GHIDORAH_LIGHTNING_FIRE.get(), 160.0, 0.6F, 0.6F);
        }
        if (t == 60) {
            // great fractures, bright gold inside; big pieces shifting; a cry, muffled, from inside it
            glowVeins(level, m, 3, 1.0);
            sparks(level, m, 60);
            fragments(level, m, s, 5);
            ModNetwork.shake(level, c, 160.0, 1.2F, 1.2F);
            sound(level, m, c, ModSounds.KING_GHIDORAH_EARTH_CRACK.get(), 220.0, 1.2F, 0.6F);
            sound(level, m, c, ModSounds.GHIDORAH_ROAR.get(), 200.0, 0.55F, 0.55F);
        }
        if (t == 80) {
            // stillness: the world goes quiet a moment, its glow at its brightest
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceTo(c) < 160.0) {
                    ModNetwork.send(p, new FxPacket(FxPacket.Type.METEOR, p.position(), 1.0F, 1.4F));
                }
            }
            sparks(level, m, 20);
        }
        if (t >= AWAKENING_TICKS) {
            buildRemoval(m, Integer.MAX_VALUE);
            if (!release(level, m)) {
                return;     // (waits till he can be put in the world)
            }
            m.enter(Stage.FRACTURING);
        }
    }

    /** His veins lit to {@code glow} (0 to 3), {@code share} of them (the first so many of a shuffle). */
    private static void glowVeins(ServerLevel level, Meteor m, int glow, double share) {
        int n = (int) Math.ceil(m.veins.length * share);
        for (int i = 0; i < n; i++) {
            BlockPos p = BlockPos.of(m.veins[(int) ((i * 2654435761L) % m.veins.length)]);
            BlockState st = level.isLoaded(p) ? level.getBlockState(p) : null;
            if (st != null && st.is(ModBlocks.METEORITE_VEIN.get()) && st.getValue(MeteoriteVeinBlock.GLOW) < glow) {
                glow(level, p, glow);
            }
        }
    }

    private static void glow(ServerLevel level, BlockPos p, int glow) {
        BlockState st = level.getBlockState(p);
        if (st.is(ModBlocks.METEORITE_VEIN.get())) {
            level.setBlock(p, st.setValue(MeteoriteVeinBlock.GLOW, glow), Block.UPDATE_CLIENTS);
        }
    }

    private static void sparks(ServerLevel level, Meteor m, int count) {
        if (m.veins.length == 0) {
            return;
        }
        RandomSource r = level.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 v = Vec3.atCenterOf(BlockPos.of(m.veins[r.nextInt(m.veins.length)]));
            far(level, ParticleTypes.ELECTRIC_SPARK, v, 6, 0.6, 0.2);
            if (i % 4 == 0) {
                far(level, ParticleTypes.WAX_ON, v, 4, 0.5, 0.1);
            }
        }
    }

    /** Bits of its outside breaking off and falling (a few real falling blocks, the rest dust). */
    private static void fragments(ServerLevel level, Meteor m, MeteorShape s, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 p = surfacePoint(level, m, s);
            far(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), p, 16, 1.2, 0.1);
            far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 2, 0.8, 0.02);
        }
        level.playSound(null, m.center().x, m.center().y + 10.0, m.center().z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 6.0F, 0.6F);
    }

    /** Ghidorah put back into the world, curled up in his hollow, to break out (GhidorahEntity.startBreakout). */
    private static boolean release(ServerLevel level, Meteor m) {
        if (!level.isPositionEntityTicking(m.origin)) {
            return false;
        }
        GhidorahEntity g = m.ghidorah == null ? null : level.getEntity(m.ghidorah) instanceof GhidorahEntity found ? found : null;
        if (g == null) {
            g = ModEntities.GHIDORAH.get().create(level);
            if (g == null) {
                return false;
            }
            if (m.ghidorahTag != null) {
                CompoundTag tag = m.ghidorahTag.copy();
                tag.putBoolean("WantsEntrance", false);
                g.load(tag);
            } else {
                g.prepareForMeteor();
            }
            g.moveTo(m.origin.getX() + 0.5, m.origin.getY(), m.origin.getZ() + 0.5, m.yaw, 0.0F);
            g.startBreakout(m.id);
            if (!level.addFreshEntity(g)) {
                return false;
            }
        } else {
            g.moveTo(m.origin.getX() + 0.5, m.origin.getY(), m.origin.getZ() + 0.5, m.yaw, 0.0F);
            g.startBreakout(m.id);
        }
        m.ghidorah = g.getUUID();
        m.ghidorahTag = null;
        m.virtual = false;
        return true;
    }

    // ------------------------------------------------------------------ breaking out

    /** Its breakout's timeline (ticks into it): fracturing, his claw out, his head out, all of him, standing revealed. */
    public static final int FRACTURE_END = 30;
    public static final int CLAW_END = 62;
    public static final int HEAD_END = 92;
    public static final int EMERGED = 140;
    /** By when the shell above what's left of it is all gone (before its wings sweep out through it). */
    public static final int SHELL_GONE = 112;
    /**
     * Where its claw and its neck and head go as they break out (tools/make_wyvern.py's meteor_breakout, sampled):
     * per point, when it gets there (ticks into the breakout), where (its frame: left, up, ahead, blocks) and how near
     * the rock round it goes as it does.
     */
    static final double[][] BREAKOUT_PATH = {
            {32, -7.9, 8.5, 11.4, 5.5},
            {32, -10.0, 8.5, 9.9, 5.5},
            {32, -7.9, 8.5, 15.4, 4.5},
            {37, -5.8, 10.9, 18.1, 5.5},
            {37, -8.2, 10.7, 17.2, 5.5},
            {37, -5.8, 10.9, 22.1, 4.5},
            {42, -5.4, 16.0, 24.8, 5.5},
            {42, -1.8, 14.7, 23.9, 5.5},
            {42, -5.4, 16.0, 28.8, 4.5},
            {47, -4.1, 17.5, 26.4, 5.5},
            {47, -0.5, 16.9, 25.3, 5.5},
            {47, -4.1, 17.5, 30.4, 4.5},
            {52, -2.1, 15.3, 25.6, 5.5},
            {52, 1.4, 14.5, 24.2, 5.5},
            {52, -2.1, 15.3, 29.6, 4.5},
            {57, -3.4, 18.8, 26.6, 5.5},
            {57, 0.2, 18.3, 25.5, 5.5},
            {57, -3.4, 18.8, 30.6, 4.5},
            {62, -0.3, 28.3, 12.0, 6.5},
            {62, -0.6, 27.9, 15.0, 6.5},
            {62, -1.0, 25.3, 16.5, 6.5},
            {62, -1.4, 22.9, 18.4, 6.5},
            {62, -1.8, 19.9, 19.1, 6.5},
            {62, -2.2, 17.0, 19.5, 6.5},
            {62, -2.6, 14.0, 19.8, 6.5},
            {62, -2.7, 12.3, 21.3, 6.5},
            {62, -3.0, 9.5, 23.3, 6.5},
            {62, -0.5, 28.1, 13.5, 6.5},
            {62, -0.8, 26.6, 15.8, 6.5},
            {62, -1.2, 24.1, 17.5, 6.5},
            {62, -1.6, 21.4, 18.8, 6.5},
            {62, -2.0, 18.4, 19.3, 6.5},
            {62, -2.9, 10.9, 22.3, 6.5},
            {66, -2.6, 14.0, 21.5, 6.5},
            {66, -2.7, 12.2, 23.2, 6.5},
            {66, -3.1, 9.3, 25.1, 6.5},
            {66, -2.9, 10.7, 24.1, 6.5},
            {70, -0.6, 27.0, 17.8, 6.5},
            {70, -0.9, 25.8, 20.7, 6.5},
            {70, -1.4, 23.6, 22.8, 6.5},
            {70, -1.8, 21.2, 24.7, 6.5},
            {70, -2.6, 17.3, 28.6, 6.5},
            {70, -3.1, 14.4, 30.7, 6.5},
            {70, -0.4, 28.0, 16.6, 6.5},
            {70, -0.8, 26.4, 19.3, 6.5},
            {70, -1.1, 24.7, 21.7, 6.5},
            {70, -1.6, 22.4, 23.7, 6.5},
            {70, -2.0, 20.0, 25.5, 6.5},
            {73, -0.3, 30.6, 14.9, 6.5},
            {73, -0.5, 30.0, 17.9, 6.5},
            {73, -0.8, 30.4, 21.0, 6.5},
            {73, -1.0, 29.8, 24.0, 6.5},
            {73, -1.4, 28.9, 26.9, 6.5},
            {73, -1.7, 27.8, 29.8, 6.5},
            {73, -2.0, 27.0, 32.6, 6.5},
            {73, -2.6, 24.4, 35.0, 6.5},
            {73, -0.2, 29.9, 13.5, 6.5},
            {73, -0.4, 30.3, 16.4, 6.5},
            {73, -0.6, 30.2, 19.5, 6.5},
            {73, -0.9, 30.1, 22.5, 6.5},
            {73, -1.2, 29.3, 25.5, 6.5},
            {73, -1.5, 28.4, 28.3, 6.5},
            {73, -2.3, 25.7, 33.8, 6.5},
            {77, -0.1, 29.8, 11.6, 6.5},
            {77, -0.2, 32.1, 13.8, 6.5},
            {77, -0.4, 33.0, 16.7, 6.5},
            {77, -0.5, 35.0, 19.1, 6.5},
            {77, -0.6, 36.3, 21.8, 6.5},
            {77, -0.8, 37.4, 24.6, 6.5},
            {77, -1.0, 38.1, 27.6, 6.5},
            {77, -1.3, 38.3, 30.7, 6.5},
            {77, -1.7, 35.1, 33.1, 6.5},
            {77, -0.3, 32.5, 15.2, 6.5},
            {77, -0.4, 34.0, 17.9, 6.5},
            {77, -0.5, 35.6, 20.4, 6.5},
            {77, -0.7, 36.8, 23.2, 6.5},
            {77, -0.9, 37.7, 26.1, 6.5},
            {77, -1.1, 38.2, 29.1, 6.5},
            {77, -1.5, 36.7, 31.9, 6.5},
            {81, -0.1, 33.2, 12.3, 6.5},
            {81, -0.1, 35.1, 14.6, 6.5},
            {81, -0.1, 38.0, 15.7, 6.5},
            {81, -0.2, 40.5, 17.3, 6.5},
            {81, -0.2, 43.0, 19.0, 6.5},
            {81, -0.3, 45.2, 21.2, 6.5},
            {81, -0.4, 46.4, 24.0, 6.5},
            {81, -0.7, 42.7, 26.7, 6.5},
            {81, -0.0, 31.7, 11.7, 6.5},
            {81, -0.1, 34.1, 13.5, 6.5},
            {81, -0.1, 36.6, 15.2, 6.5},
            {81, -0.2, 41.8, 18.2, 6.5},
            {81, -0.2, 44.1, 20.1, 6.5},
            {81, -0.3, 45.8, 22.6, 6.5},
            {81, -0.5, 44.6, 25.4, 6.5},
            {85, -0.0, 36.1, 12.8, 6.5},
            {85, -0.0, 39.2, 12.8, 6.5},
            {85, -0.0, 42.2, 13.2, 6.5},
            {85, -0.0, 45.1, 13.8, 6.5},
            {85, -0.0, 47.9, 15.0, 6.5},
            {85, -0.1, 49.7, 17.4, 6.5},
            {85, -0.0, 37.7, 12.8, 6.5},
            {85, -0.0, 43.6, 13.5, 6.5},
            {85, -0.0, 46.5, 14.4, 6.5},
            {85, -0.1, 48.8, 16.2, 6.5},
            {85, -0.1, 48.0, 19.0, 6.5},
            {88, 0.0, 33.7, 10.8, 6.5},
            {88, 0.0, 45.4, 12.0, 6.5},
            {88, -0.0, 48.4, 12.8, 6.5},
            {88, -0.0, 50.3, 15.1, 6.5},
            {88, -0.0, 40.9, 11.8, 6.5},
            {88, -0.0, 43.9, 11.9, 6.5},
            {88, 0.0, 46.9, 12.4, 6.5},
            {88, -0.0, 49.3, 14.0, 6.5},
            {92, 0.0, 35.2, 11.5, 6.5},
    };

    /**
     * His breakout's blocks, worked out a slice at a time ({@code budget} of its box a call): each of its rock's blocks
     * above where its broken shell will be left (cut, round it), and when it goes as he moves: round where his claw
     * punches out (its front, on his right), then where his head comes out (its top, at the front), then the rest of its
     * top, from the top down and the middle out, as he stands and his wings open.
     */
    static void buildRemoval(Meteor m, int budget) {
        if (m.removal != null) {
            return;
        }
        MeteorShape s = m.shape();
        int[] b = box(m, false);
        int nx = b[1] - b[0] + 1;
        int ny = b[3] - b[2] + 1;
        int nz = b[5] - b[4] + 1;
        int total = nx * ny * nz;
        if (m.removalList == null) {
            m.removalList = new ArrayList<>();
            m.removalBuilt = 0;
        }
        double remnant = Config.METEOR_REMNANTS.get();
        double ground = s.groundLevel();
        double top = s.top();
        double cz = s.centerZ();
        double maxR = Math.max(s.ox, s.oz);
        int stop = (int) Math.min((long) total, (long) m.removalBuilt + budget);
        // (the world's blocks, as its rock was laid: each looked at in its frame)
        for (int i = m.removalBuilt; i < stop; i++) {
            int wx = b[0] + i % nx;
            int wy = b[2] + (i / nx) % ny;
            int wz = b[4] + i / (nx * ny);
            Vec3 l = m.local(wx + 0.5, wy + 0.5, wz + 0.5);
            int code = s.at(l.x, l.y, l.z);
            if (code == MeteorShape.M_AIR || code == MeteorShape.M_HOLLOW) {
                continue;
            }
            double theta = Math.atan2(l.x, l.z - cz);
            double n = 0.5 + 0.5 * s.noise(Math.cos(theta) * 2.2, Math.sin(theta) * 2.2, 0.0, 16);
            double front = Math.max(0.0, Math.cos(theta));
            double cut = ground + (top - ground) * remnant * (0.55 + 0.9 * n) * (1.0 - 0.45 * front);
            if (l.y < cut) {
                continue;       // (left standing)
            }
            double when = Double.MAX_VALUE;
            // (the rock its claw and its head break through, just before they get there)
            for (double[] q : BREAKOUT_PATH) {
                if (q[0] - 3.0 < when) {
                    double dx = l.x - q[1], dy = l.y - q[2], dz = l.z - q[3];
                    if (dx * dx + dy * dy + dz * dz < q[4] * q[4] * 1.6) {
                        when = Math.max(FRACTURE_END * 0.5, q[0] - 3.0);
                    }
                }
            }
            double rh = Math.sqrt(l.x * l.x + (l.z - cz) * (l.z - cz));
            double down = Mth.clamp((top - l.y) / Math.max(1.0, top - cut), 0.0, 1.0);
            when = Math.min(when, HEAD_END + (SHELL_GONE - HEAD_END) * Mth.clamp(0.65 * down + 0.35 * rh / maxR, 0.0, 1.0));
            if (l.y > top - 3.0 && s.hash(l.x, l.y, l.z, 17) < 0.08) {
                when = Math.min(when, 6.0 + 20.0 * s.hash(l.x, l.y, l.z, 18));     // (pebbles off its top, as it cracks)
            }
            int dx = wx - m.origin.getX() + 128;
            int dy = wy - m.origin.getY() + 128;
            int dz = wz - m.origin.getZ() + 128;
            if (dx < 0 || dx > 255 || dy < 0 || dy > 255 || dz < 0 || dz > 255) {
                continue;
            }
            m.removalList.add(dx << 16 | dy << 8 | dz);
            m.removalList.add((int) Math.round(when));
        }
        m.removalBuilt = stop;
        if (stop < total) {
            return;
        }
        int n = m.removalList.size() / 2;
        long[] keyed = new long[n];
        for (int i = 0; i < n; i++) {
            keyed[i] = (long) m.removalList.get(i * 2 + 1) << 32 | (m.removalList.get(i * 2) & 0xFFFFFFFFL);
        }
        Arrays.sort(keyed);
        m.removal = new int[n];
        m.removalAt = new int[n];
        for (int i = 0; i < n; i++) {
            m.removal[i] = (int) keyed[i];
            m.removalAt[i] = (int) (keyed[i] >> 32);
        }
        m.removalList = null;
    }

    private static void breakout(ServerLevel level, Meteor m) {
        int t = m.ticks;
        Stage now = t < FRACTURE_END ? Stage.FRACTURING : t < HEAD_END ? Stage.BREAKOUT : t < EMERGED ? Stage.EMERGING : Stage.REVEAL;
        if (now != m.stage) {
            m.stage = now;      // (its own ticks go on: one timeline)
        }
        if (!level.isLoaded(m.origin)) {
            return;
        }
        buildRemoval(m, Integer.MAX_VALUE);
        MeteorShape s = m.shape();
        Vec3 c = m.center();
        // its rock torn away as he moves, a budget a tick
        int budget = Config.METEOR_BLOCK_BUDGET.get();
        int done = 0;
        int bursts = 0;
        int total = m.removal.length;
        int every = Math.max(1, total / FLUNG_BLOCKS);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Block vein = ModBlocks.METEORITE_VEIN.get();
        while (m.removed < total && m.removalAt[m.removed] <= t && done < budget) {
            int packed = m.removal[m.removed];
            pos.set(m.origin.getX() + (packed >> 16 & 255) - 128, m.origin.getY() + (packed >> 8 & 255) - 128, m.origin.getZ() + (packed & 255) - 128);
            m.removed++;
            BlockState st = level.getBlockState(pos);
            if (!isMeteorRock(st)) {
                continue;       // (not its rock any more: what a player put there stays)
            }
            done++;
            Vec3 at = Vec3.atCenterOf(pos);
            Vec3 out = at.subtract(c).normalize();
            if (m.removed % every == 0 && m.flung < FLUNG_BLOCKS && !st.is(vein)) {
                FallingBlockEntity lump = FallingBlockEntity.fall(level, pos.immutable(), st);
                lump.dropItem = false;
                lump.setDeltaMovement(out.x * 0.9, 0.6 + Math.max(0.0, out.y) * 0.5, out.z * 0.9);
                lump.hurtMarked = true;
                m.flung++;
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (done % 25 == 1 && bursts < 12) {
                bursts++;
                far(level, new BlockParticleOption(ParticleTypes.BLOCK, st), at, 18, 1.5, 0.25);
                far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 1, 1.0, 0.03);
                if (st.is(vein)) {
                    far(level, ParticleTypes.ELECTRIC_SPARK, at, 6, 1.0, 0.2);
                }
            }
        }
        if (done > 0 && t % 4 == 0) {
            sound(level, m, c.add(0.0, 8.0, 0.0), t % 24 == 0 ? ModSounds.KING_GHIDORAH_EARTH_CRACK.get() : SoundEvents.DEEPSLATE_BREAK, 220.0,
                    t % 24 == 0 ? 1.4F : 1.0F, 0.55F + 0.1F * level.getRandom().nextFloat());
        }
        if (t == FRACTURE_END || t == CLAW_END || t == HEAD_END) {
            ModNetwork.shake(level, c, 160.0, 1.2F, 1.0F);
        }
        if (t >= EMERGED && !m.emerged) {
            m.emerged = true;
            m.emergedAt = level.getGameTime();
        }
        // dust settling round him as he stands
        if (t >= EMERGED && t % 10 == 0) {
            for (int i = 0; i < 6; i++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0;
                Vec3 p = m.world(Math.cos(a) * s.ox * 0.8, s.groundLevel() * 0.5, s.centerZ() + Math.sin(a) * s.oz * 0.8);
                far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 1, 2.0, 0.01);
            }
        }
        GhidorahEntity g = ghidorah(level, m);
        if (g == null || !g.isAlive()) {
            if (t > 20 && (g == null && level.isPositionEntityTicking(m.origin) || g != null && !g.isAlive())) {
                complete(m, "gone");
            }
            return;
        }
        if (g.phase() != GhidorahEntity.Phase.BREAKOUT) {
            m.enter(Stage.ROARING);
        }
    }

    /** Whether {@code st} is one of the meteor's own rocks (what it's made of). */
    public static boolean isMeteorRock(BlockState st) {
        if (st.is(ModBlocks.METEORITE.get()) || st.is(ModBlocks.METEORITE_VEIN.get()) || st.is(Blocks.BLACKSTONE) || st.is(Blocks.BASALT)
                || st.is(Blocks.SMOOTH_BASALT) || st.is(Blocks.TUFF) || st.is(Blocks.DEEPSLATE) || st.is(Blocks.COBBLED_DEEPSLATE)
                || st.is(Blocks.OBSIDIAN) || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.GILDED_BLACKSTONE)) {
            return true;
        }
        Block omm = ohMyMeteorsRock();
        return omm != null && st.is(omm);
    }

    @Nullable
    public static GhidorahEntity ghidorah(ServerLevel level, Meteor m) {
        return m.ghidorah != null && level.getEntity(m.ghidorah) instanceof GhidorahEntity g ? g : null;
    }

    /** His roar, then up (GhidorahEntity does both: its roar, then takeOff). */
    private static void rising(ServerLevel level, Meteor m) {
        GhidorahEntity g = ghidorah(level, m);
        if (g == null) {
            if (m.ticks > 200) {
                m.virtual = false;
                m.enter(Stage.SEARCHING_FOR_VILLAGE);
            }
            return;
        }
        if (!g.isAlive()) {
            complete(m, "defeated");
            return;
        }
        GhidorahEntity.Phase p = g.phase();
        if (p == GhidorahEntity.Phase.TAKEOFF && m.stage == Stage.ROARING) {
            m.enter(Stage.TAKEOFF);
        } else if (p == GhidorahEntity.Phase.AIR || p == GhidorahEntity.Phase.APPROACH) {
            m.enter(Stage.SEARCHING_FOR_VILLAGE);
        } else if (m.stage == Stage.ROARING && m.ticks > 120 && p == GhidorahEntity.Phase.GROUND && g.getAction() == GhidorahEntity.ACTION_NONE) {
            g.takeOff();        // (his roar over, if it was cut short)
        }
    }

    // ------------------------------------------------------------------ off to a village

    private static void search(ServerLevel level, Meteor m) {
        GhidorahEntity g = ghidorah(level, m);
        if (!m.villageChosen) {
            m.villageChosen = true;
            chooseVillage(level, m, null);
        }
        if (m.village == null) {
            if (g != null) {
                g.freeRoam();
            }
            m.enter(Stage.FREE_ROAM);
            return;
        }
        m.cruise = Config.METEOR_CRUISE_MIN.get() + level.getRandom().nextDouble()
                * Math.max(0, Config.METEOR_CRUISE_MAX.get() - Config.METEOR_CRUISE_MIN.get());
        if (g != null) {
            g.flyTo(Vec3.atBottomCenterOf(m.village), m.cruise);
            m.vx = g.getX();
            m.vy = g.getY();
            m.vz = g.getZ();
        }
        m.enter(Stage.TRAVELING_TO_VILLAGE);
    }

    /**
     * The nearest village or settlement to it (registered ones, or a village with its bell, beds and villagers where
     * it's loaded; else the nearest village the world's laid out, as /locate finds them), within villageSearchDistance,
     * not where it came down itself; {@code except} not that one. Null if there's none.
     */
    public static void chooseVillage(ServerLevel level, Meteor m, @Nullable BlockPos except) {
        int range = Config.METEOR_VILLAGE_SEARCH.get();
        BlockPos from = m.origin;
        m.village = null;
        m.villageName = null;
        SettlementFinder.Found f = SettlementFinder.nearest(level, from, range, false, EncounterData.get(level.getServer()));
        if (f != null && f.center().distSqr(from) > 80.0 * 80.0 && (except == null || f.center().distSqr(except) > 64.0 * 64.0)) {
            m.village = f.center();
            m.villageName = f.name();
            return;
        }
        BlockPos v = SettlementFinder.locate(level, from, range);
        if (v != null && v.distSqr(from) > 80.0 * 80.0 && (except == null || v.distSqr(except) > 64.0 * 64.0)) {
            int y = level.hasChunk(v.getX() >> 4, v.getZ() >> 4) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, v.getX(), v.getZ())
                    : level.getSeaLevel();
            m.village = new BlockPos(v.getX(), y, v.getZ());
        }
    }

    /** On his way (and coming up to it): him in the world, or carried on in this record where nothing's simulated. */
    private static void travel(ServerLevel level, Meteor m) {
        if (m.ticks % 20 != 0) {
            return;
        }
        Vec3 village = Vec3.atBottomCenterOf(m.village);
        GhidorahEntity g = ghidorah(level, m);
        if (g != null && !g.isAlive()) {
            complete(m, "defeated");
            return;
        }
        if (g != null) {
            if (!level.isPositionEntityTicking(g.blockPosition())) {
                // flown out of where anything's simulated: carried on from here in this record (taken out of the world,
                // whole, to be put back as he was where he gets to: the same Ghidorah, never a second)
                if (++m.unseen >= 5) {
                    m.vx = g.getX();
                    m.vy = g.getY();
                    m.vz = g.getZ();
                    m.ghidorahTag = g.saveWithoutId(new CompoundTag());
                    g.discard();
                    m.virtual = true;
                    m.unseen = 0;
                }
                return;
            }
            m.unseen = 0;
            m.vx = g.getX();
            m.vy = g.getY();
            m.vz = g.getZ();
            if (g.destination() == null && m.stage != Stage.VILLAGE_INVASION) {
                g.flyTo(village, m.cruise);
            }
        } else if (m.virtual) {
            // on his way, carried: at his own speed toward it, and back into the world where it's simulated again
            Vec3 at = new Vec3(m.vx, m.vy, m.vz);
            Vec3 to = village.subtract(at).multiply(1.0, 0.0, 1.0);
            double d = to.length();
            double step = GhidorahEntity.FLY_SPEED * Config.BOSS_FLIGHT_SPEED.get() / 100.0 * 20.0;
            if (d > 1.0) {
                at = at.add(to.scale(Math.min(1.0, step / d)));
            }
            m.vx = at.x;
            m.vz = at.z;
            BlockPos here = BlockPos.containing(at.x, level.getSeaLevel(), at.z);
            if (level.isPositionEntityTicking(here)) {
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.getX(), here.getZ());
                m.vy = ground + m.cruise;
                materialize(level, m);
            }
        } else if (++m.unseen > 600) {
            // (not found where he was last, nor carried: gone)
            complete(m, "gone");
            return;
        }
        double d = Math.sqrt((m.vx - village.x) * (m.vx - village.x) + (m.vz - village.z) * (m.vz - village.z));
        if (m.stage == Stage.TRAVELING_TO_VILLAGE && d <= 300.0) {
            m.enter(Stage.VILLAGE_APPROACH);
            // his cry carried ahead of him, heard in the village
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceTo(village) < 200.0) {
                    KaijuEncounterManager.hear(p, ModSounds.GHIDORAH_ROAR.get(), toward(p, new Vec3(m.vx, m.vy, m.vz)), 0.6F, 0.8F);
                }
            }
        }
        if (m.stage == Stage.VILLAGE_APPROACH) {
            if (d <= 200.0 && !m.alarmed) {
                m.alarmed = true;
                AirRaidSirenBlockEntity.alert(level, m.village, 220);
                KaijuEncounterManager.shelter(level, village, 96.0);
                KaijuEncounterManager.scatter(level, village, new Vec3(m.vx, m.vy, m.vz), 96.0, false);
            }
            if (d <= 100.0 && g != null) {
                // is it a village still (where it's loaded and was one: its villagers, beds, bell)? if not, the next
                if (m.villageName == null && level.isLoaded(m.village) && SettlementFinder.village(level, m.village) == null
                        && m.phase < 3) {
                    m.phase = 3;
                    BlockPos was = m.village;
                    chooseVillage(level, m, was);
                    if (m.village == null) {
                        g.freeRoam();
                        m.enter(Stage.FREE_ROAM);
                    } else {
                        g.flyTo(Vec3.atBottomCenterOf(m.village), m.cruise);
                        m.enter(Stage.TRAVELING_TO_VILLAGE);
                    }
                    return;
                }
                g.arriveAt(village);
                long minutes = Config.METEOR_INVASION_MIN.get() + level.getRandom().nextInt(Math.max(1,
                        Config.METEOR_INVASION_MAX.get() - Config.METEOR_INVASION_MIN.get() + 1));
                m.invasionEnds = level.getGameTime() + minutes * 1200L;
                m.enter(Stage.VILLAGE_INVASION);
                if (m.villageName != null) {
                    com.npjt25.godzillaminusone.encounter.Settlements data = com.npjt25.godzillaminusone.encounter.Settlements.get(level.getServer());
                    com.npjt25.godzillaminusone.encounter.Settlements.Settlement s = data.find(m.villageName);
                    if (s != null) {
                        data.invaded(s, level.getGameTime());
                    }
                }
            }
        }
    }

    /** He's put back in the world, where he's got to, flying on (from this record: the same Ghidorah). */
    private static void materialize(ServerLevel level, Meteor m) {
        GhidorahEntity g = ModEntities.GHIDORAH.get().create(level);
        if (g == null || m.ghidorahTag == null) {
            return;
        }
        CompoundTag tag = m.ghidorahTag.copy();
        tag.putBoolean("WantsEntrance", false);
        g.load(tag);
        Vec3 village = Vec3.atBottomCenterOf(m.village);
        float yaw = (float) (Mth.atan2(village.z - m.vz, village.x - m.vx) * Mth.RAD_TO_DEG) - 90.0F;
        g.moveTo(m.vx, m.vy, m.vz, yaw, 0.0F);
        g.resumeFlight(village, m.cruise);
        if (level.addFreshEntity(g)) {
            m.ghidorah = g.getUUID();
            m.ghidorahTag = null;
            m.virtual = false;
        }
    }

    private static void invasion(ServerLevel level, Meteor m) {
        if (m.ticks % 20 != 0) {
            return;
        }
        GhidorahEntity g = ghidorah(level, m);
        if (g != null && !g.isAlive()) {
            complete(m, "defeated");
            return;
        }
        Vec3 village = Vec3.atBottomCenterOf(m.village);
        if (g != null && g.position().distanceTo(village) < 220.0 && m.ticks % 400 == 0) {
            AirRaidSirenBlockEntity.alert(level, m.village, 220);
            KaijuEncounterManager.shelter(level, village, 96.0);
        }
        boolean over;
        if (Config.METEOR_INVASION_UNTIL_DONE.get()) {
            over = level.isLoaded(m.village) && level.getEntitiesOfClass(Villager.class, new AABB(m.village).inflate(64.0, 32.0, 64.0)).isEmpty();
        } else {
            over = level.getGameTime() >= m.invasionEnds;
        }
        if (over) {
            if (g != null) {
                g.freeRoam();
            }
            m.enter(Stage.FREE_ROAM);
        }
    }

    private static void roam(ServerLevel level, Meteor m) {
        if (m.ticks % 100 != 0) {
            return;
        }
        GhidorahEntity g = ghidorah(level, m);
        if (g != null && !g.isAlive()) {
            complete(m, "defeated");
        } else if (g == null && !m.virtual && level.isPositionEntityTicking(BlockPos.containing(m.vx, m.vy, m.vz))) {
            complete(m, "gone");
        } else if (g != null) {
            m.vx = g.getX();
            m.vy = g.getY();
            m.vz = g.getZ();
        }
    }

    private static void complete(Meteor m, String outcome) {
        m.outcome = outcome;
        m.completed = true;
        m.enter(Stage.COMPLETED);
    }

    /** After he's out: its veins' gold fading (bright, then dull, then dark), and its smoke thinning, over a few minutes. */
    private static void aftermath(ServerLevel level, Meteor m) {
        long since = level.getGameTime() - m.emergedAt;
        if (!level.isLoaded(m.origin)) {
            return;
        }
        int want = since < 600 ? 0 : since < 1800 ? 1 : since < 3600 ? 2 : 3;
        if (want > m.fade) {
            m.fade = want;
            int glow = 3 - want;
            for (long v : m.veins) {
                BlockPos p = BlockPos.of(v);
                BlockState st = level.getBlockState(p);
                if (st.is(ModBlocks.METEORITE_VEIN.get()) && st.getValue(MeteoriteVeinBlock.GLOW) > glow) {
                    glow(level, p, glow);
                }
            }
        }
        if (since < 3600 && level.getGameTime() % 40 == 0 && someoneNear(level, m, 192.0)) {
            MeteorShape s = m.shape();
            int n = since < 1200 ? 4 : 1;
            for (int i = 0; i < n; i++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0;
                Vec3 p = m.world(Math.cos(a) * s.ox * 0.7, s.groundLevel() + 2.0, s.centerZ() + Math.sin(a) * s.oz * 0.7);
                far(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 1, 3.0, 0.01);
            }
        }
    }

    // ------------------------------------------------------------------ for others

    /** What a radar picks up of a meteor he's asleep in: now and then, something it can't name (purple), or static. */
    public static void signals(ServerLevel level, List<KaijuEncounterManager.Signal> list) {
        if (!Config.METEOR_RADAR_SIGNAL.get()) {
            return;
        }
        long now = level.getGameTime();
        for (Meteor m : get(level.getServer()).meteors) {
            if (!m.dimension.equals(level.dimension().location()) || m.stage.ordinal() < Stage.SETTLING.ordinal()
                    || m.stage.ordinal() > Stage.AWAKENING.ordinal()) {
                continue;
            }
            // (a window of 10 s in every 40, its own; static a moment in every 2 minutes; always once he's stirring)
            long phase = (now + (m.seed & 0xFFFF)) % 800;
            boolean stirring = m.stage == Stage.AWAKENING || m.stage == Stage.PROXIMITY_DETECTED;
            if (stirring || phase < 200) {
                list.add(new KaijuEncounterManager.Signal(m.center(), null, false, false));
            } else if ((now + (m.seed & 0xFFFF)) % 2400 < 60) {
                list.add(new KaijuEncounterManager.Signal(m.center(), null, false, true));
            }
        }
    }

    /** {@code sound} for each player within {@code range} of {@code at}, as if from it (louder the nearer). */
    private static void sound(ServerLevel level, Meteor m, Vec3 at, SoundEvent sound, double range, float volume, float pitch) {
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(at);
            if (d < range) {
                float near = (float) (1.0 - d / range);
                KaijuEncounterManager.hear(p, sound, toward(p, at), volume * (0.25F + 0.75F * near), pitch);
            }
        }
    }

    /** Where to play a far sound for {@code p} so that it's heard from {@code at}'s way (within earshot of them). */
    private static Vec3 toward(ServerPlayer p, Vec3 at) {
        Vec3 to = at.subtract(p.getEyePosition());
        double d = to.length();
        return d < 10.0 ? at : p.getEyePosition().add(to.scale(10.0 / d));
    }

    private static void far(ServerLevel level, ParticleOptions type, Vec3 p, int count, double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(p) < 512.0 * 512.0) {
                level.sendParticles(player, type, true, p.x, p.y, p.z, count, spread, spread * 0.6, spread, speed);
            }
        }
    }

    /** A line about each meteor (commands). */
    public String status(ServerLevel level) {
        StringBuilder b = new StringBuilder();
        for (Meteor m : this.meteors) {
            if (b.length() > 0) {
                b.append('\n');
            }
            b.append(String.format(Locale.ROOT, "meteor %s in %s at %d %d %d: %s (%d ticks)%s%s%s", m.id.toString().substring(0, 8),
                    m.dimension, m.origin.getX(), m.origin.getY(), m.origin.getZ(), m.stage, m.ticks,
                    m.village != null ? String.format(Locale.ROOT, ", village %s at %d %d", m.villageName != null ? m.villageName : "",
                            m.village.getX(), m.village.getZ()) : "",
                    m.virtual ? ", carried" : "", m.completed ? ", " + m.outcome : ""));
        }
        if (this.paused) {
            b.append(b.length() > 0 ? "\n" : "").append("(paused)");
        }
        if (this.cinematic) {
            b.append(b.length() > 0 ? "\n" : "").append("(cinematic: only commands wake him)");
        }
        return b.length() == 0 ? "no meteor" : b.toString();
    }

    // ------------------------------------------------------------------ commands: straight to a stage

    /** It lands now (its fall cut short). */
    public static void land(ServerLevel level, Meteor m) {
        if (m.stage == Stage.ATMOSPHERIC_ENTRY) {
            m.enter(Stage.IMPACT);
            impact(level, m);
        }
    }

    /** All of it down at once, settled: asleep. */
    public static boolean dormant(ServerLevel level, Meteor m) {
        land(level, m);
        if (m.stage == Stage.IMPACT) {
            impact(level, m);
        }
        if (m.stage == Stage.METEOR_GENERATION && !generate(level, m, Integer.MAX_VALUE)) {
            return false;
        }
        if (m.stage == Stage.SETTLING) {
            m.ticks = Config.METEOR_SETTLING_SECONDS.get() * 20;
            settling(level, m);
        }
        return m.stage == Stage.DORMANT;
    }

    /** He wakes now (as if {@code who} had come near). */
    public static boolean awaken(ServerLevel level, Meteor m, @Nullable ServerPlayer who) {
        if (!m.stage.beforeWaking() && m.stage != Stage.PROXIMITY_DETECTED) {
            return false;
        }
        if (m.stage != Stage.DORMANT && !dormant(level, m)) {
            return false;
        }
        m.trigger = who == null ? null : who.getUUID();
        m.awakened = true;
        m.enter(Stage.AWAKENING);
        return true;
    }

    /** Straight to his breakout (its waking skipped), or further: his reveal (his rock gone), his roar, his takeoff. */
    public static boolean jump(ServerLevel level, Meteor m, Stage to) {
        if (m.stage.beforeWaking() || m.stage == Stage.PROXIMITY_DETECTED) {
            if (!awaken(level, m, null)) {
                return false;
            }
        }
        if (m.stage == Stage.AWAKENING) {
            glowVeins(level, m, 3, 1.0);
            buildRemoval(m, Integer.MAX_VALUE);
            if (!release(level, m)) {
                return false;
            }
            m.enter(Stage.FRACTURING);
        }
        GhidorahEntity g = ghidorah(level, m);
        if (to.ordinal() >= Stage.REVEAL.ordinal() && m.stage.ordinal() <= Stage.REVEAL.ordinal()) {
            // its rock gone at once, as far as he'd have broken it by his reveal
            while (m.ticks < EMERGED) {
                m.ticks++;
                breakout(level, m);
            }
            if (g != null) {
                g.skipBreakoutTo(EMERGED);
            }
        }
        if (g == null) {
            return to.ordinal() <= Stage.REVEAL.ordinal();
        }
        if (to == Stage.ROARING || to == Stage.TAKEOFF) {
            while (m.ticks < EMERGED + 1) {
                m.ticks++;
                breakout(level, m);
            }
            g.skipBreakoutTo(GhidorahEntity.BREAKOUT_TICKS);
            if (to == Stage.TAKEOFF) {
                g.takeOffNow();
                m.enter(Stage.TAKEOFF);
            } else {
                m.enter(Stage.ROARING);
            }
        }
        return true;
    }

    /** He goes to {@code village} (commands: a registered settlement's, or the nearest). */
    public static void target(Meteor m, BlockPos village, @Nullable String name) {
        m.village = village;
        m.villageName = name;
        m.villageChosen = true;
    }

    /** He flies there now (if he's out). */
    public static boolean fly(ServerLevel level, Meteor m) {
        GhidorahEntity g = ghidorah(level, m);
        if (g == null || m.village == null) {
            return false;
        }
        if (g.phase() == GhidorahEntity.Phase.GROUND) {
            g.takeOffNow();
        }
        g.flyTo(Vec3.atBottomCenterOf(m.village), m.cruise <= 0.0 ? 80.0 : m.cruise);
        m.alarmed = false;
        m.enter(Stage.TRAVELING_TO_VILLAGE);
        return true;
    }

    /** His invasion begins now: down on the village he's at (or, if he's not there yet, as soon as he is). */
    public static boolean invade(ServerLevel level, Meteor m) {
        GhidorahEntity g = ghidorah(level, m);
        if (g == null || m.village == null) {
            return false;
        }
        Vec3 village = Vec3.atBottomCenterOf(m.village);
        if (g.position().distanceTo(village) > 150.0) {
            return fly(level, m);
        }
        g.arriveAt(village);
        AirRaidSirenBlockEntity.alert(level, m.village, 220);
        KaijuEncounterManager.shelter(level, village, 96.0);
        m.invasionEnds = level.getGameTime() + Config.METEOR_INVASION_MIN.get() * 1200L;
        m.enter(Stage.VILLAGE_INVASION);
        return true;
    }

    /** (Game tests) lay all of its blocks down now. */
    public static boolean generateAll(ServerLevel level, Meteor m) {
        return generate(level, m, Integer.MAX_VALUE);
    }

    private GhidorahMeteor() {
    }

}
