package com.npjt25.godzillaminusone.encounter;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.Peace;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Natural Godzilla encounters (the server's): now and then, days apart, he comes near a player on his own. First the
 * signs of him (EncounterData.Stage.WARNING: rumbling, footsteps far off, a roar, the sea stirring, animals running, the
 * radar crackling; at a village, its sirens and bell), then he comes (APPROACHING: unseen, where he is kept here, not
 * loaded, nothing forced to load for him), shows himself (APPEARANCE), looks (INVESTIGATION), perhaps follows
 * (HUNTING), perhaps fights (RAMPAGE), and goes back to the sea (WITHDRAWAL); afterwards (AFTERMATH) the village comes
 * back out, and it's written down (COMPLETED; EncounterData's history). At sea, under all that, his stalking: the water
 * stirs, he watches, circles, perhaps shows himself, comes after them, sinks out of sight; perhaps only to come back.
 * <p>
 * Everything's decided here, on the server; he does what he's told through GodzillaEntity's EncounterGoal, his
 * personality (KaijuPersonality) colouring it. Also kept here, for the sirens, the radar and the signs of him: the
 * monsters loaded in each level, refreshed every second (no search of a whole world more often than that).
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class KaijuEncounterManager {
    public static final int DAY = 24000;
    /** How long (ticks) the village comes back out for, and the aftermath lasts. */
    private static final int AFTERMATH_TICKS = 600;
    /** The monsters loaded in each level (Godzilla either form, Ghidorah either form, the Odo Island Monster). */
    private static final Map<ResourceKey<Level>, List<LivingEntity>> MONSTERS = new HashMap<>();
    /** Ground spared in each level: settlements under a natural invasion with naturalSettlementTerrainDamage off. */
    private static final Map<ResourceKey<Level>, List<long[]>> SPARED = new HashMap<>();
    /** A radar signal with nothing loaded to show for it: an encounter's Godzilla still unseen, or the meteor's. */
    public record Signal(Vec3 pos, @Nullable String name, boolean underwater, boolean interference) {
    }

    // ------------------------------------------------------------------ the server's tick

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (level.getGameTime() % 20 == 0) {
            refreshMonsters(level);
            environment(level);
        }
        EncounterData data = EncounterData.get(server);
        ResourceLocation dim = level.dimension().location();
        for (EncounterData.Active a : data.active(dim)) {
            if (!a.paused && !Peace.in(level)) {
                step(level, data, a);
            }
        }
        if (level.getGameTime() % 20 == 0) {
            refreshSpared(level, data);
        }
        if (level == server.overworld()) {
            int every = Math.max(5, Config.ENCOUNTER_CHECK_SECONDS.get()) * 20;
            if (level.getGameTime() % every == 0) {
                comeBack(server, data);
                natural(server, data);
            }
        }
    }

    private static void refreshMonsters(ServerLevel level) {
        List<LivingEntity> list = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof LivingEntity living && isMonster(e) && living.isAlive() && !e.isRemoved()) {
                list.add(living);
            }
        }
        MONSTERS.put(level.dimension(), list);
    }

    /** Godzilla Minus One and Minus Zero, Ghidorah and King Ghidorah, the Odo Island Monster. */
    public static boolean isMonster(Entity e) {
        return e instanceof GodzillaEntity || e instanceof GhidorahEntity || e instanceof KingGhidorahEntity
                || e instanceof OdoIslandMonsterEntity;
    }

    /** The monsters loaded in {@code level} (as of the last second). */
    public static List<LivingEntity> monsters(ServerLevel level) {
        List<LivingEntity> list = MONSTERS.get(level.dimension());
        if (list == null) {
            refreshMonsters(level);
            list = MONSTERS.get(level.dimension());
        }
        list.removeIf(e -> e.isRemoved() || !e.isAlive());
        return list;
    }

    /** What the radar picks up that isn't loaded: Godzillas on their way, unseen (and the meteor's, GhidorahMeteor). */
    public static List<Signal> signals(ServerLevel level) {
        List<Signal> list = new ArrayList<>();
        for (EncounterData.Active a : EncounterData.get(level.getServer()).active(level.dimension().location())) {
            boolean unseen = a.stage == EncounterData.Stage.WARNING || a.stage == EncounterData.Stage.APPROACHING
                    || a.stage == EncounterData.Stage.DORMANT;
            if (unseen && a.returnIn <= 0) {
                list.add(new Signal(a.virtual(), null, a.type == EncounterData.Type.OCEAN || isSea(level, BlockPos.containing(a.virtual())),
                        a.interference > 0));
            } else if (a.interference > 0 && a.kaiju != null && level.getEntity(a.kaiju) instanceof GodzillaEntity g) {
                list.add(new Signal(g.position(), null, g.isInWater(), true));
            }
        }
        com.npjt25.godzillaminusone.entity.GhidorahMeteor.signals(level, list);
        return list;
    }

    /** Whether an encounter under way has its Godzilla {@code id} (false: none does, or it's over). */
    public static boolean exists(ServerLevel level, UUID id) {
        return EncounterData.get(level.getServer()).byId(id) != null;
    }

    // ------------------------------------------------------------------ natural encounters

    private static void natural(MinecraftServer server, EncounterData data) {
        if (!Config.NATURAL_ENCOUNTERS.get() || cinematic(data) || server.overworld().getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        ServerLevel overworld = server.overworld();
        long now = overworld.getGameTime();
        if (now < (long) Config.ENCOUNTER_MIN_WORLD_DAYS.get() * DAY || now < data.nextNatural) {
            return;
        }
        RandomSource random = overworld.getRandom();
        if (random.nextDouble() >= Config.ENCOUNTER_CHANCE.get()) {
            return;
        }
        // whom: a player in a dimension it can happen in, fewer encounters lately the likelier
        List<ServerPlayer> candidates = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        double total = 0.0;
        for (ServerLevel level : server.getAllLevels()) {
            if (!allowed(level) || data.active(level.dimension().location()).size() >= Config.ENCOUNTER_MAX_PER_DIMENSION.get()) {
                continue;
            }
            for (ServerPlayer p : level.players()) {
                if (!eligible(p) || nearSpawn(level, p.blockPosition())) {
                    continue;
                }
                double w = 1.0 / (1.0 + data.timesFor(p.getUUID(), now - 10L * DAY));
                candidates.add(p);
                weights.add(w);
                total += w;
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        double pick = random.nextDouble() * total;
        ServerPlayer player = candidates.get(candidates.size() - 1);
        for (int i = 0; i < candidates.size(); i++) {
            pick -= weights.get(i);
            if (pick <= 0.0) {
                player = candidates.get(i);
                break;
            }
        }
        ServerLevel level = player.serverLevel();
        EncounterData.Type type = typeFor(level, player, data);
        if (type == null) {
            return;
        }
        EncounterData.Active a = start(level, type, player, null, true, null);
        if (a != null) {
            data.nextNatural = now + days(random, Config.ENCOUNTER_COOLDOWN_MIN_DAYS.get(), Config.ENCOUNTER_COOLDOWN_MAX_DAYS.get());
            data.setDirty();
        }
    }

    /** Whoever's gone back to the sea for another time (EncounterData.Away), once it's come: for a player he can come for. */
    public static void comeBack(MinecraftServer server, EncounterData data) {
        long now = server.overworld().getGameTime();
        if (!Config.NATURAL_ENCOUNTERS.get() || cinematic(data) || server.overworld().getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        for (EncounterData.Away one : List.copyOf(data.away())) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, one.dimension()));
            if (now < one.due() || level == null || !allowed(level)
                    || data.active(one.dimension()).size() >= Config.ENCOUNTER_MAX_PER_DIMENSION.get()) {
                continue;
            }
            for (ServerPlayer p : level.players()) {
                EncounterData.Type type = !eligible(p) || nearSpawn(level, p.blockPosition()) ? null : typeFor(level, p, data);
                if (type != null && start(level, type, p, null, true, false) != null) {
                    // (he's away till he's there, appear; if it comes to nothing before that, he's to try again another day)
                    data.away().remove(one);
                    data.away().add(new EncounterData.Away(one.dimension(), now + days(level.getRandom(), 1, 2), one.him()));
                    data.nextNatural = Math.max(data.nextNatural, now + days(level.getRandom(), Config.ENCOUNTER_COOLDOWN_MIN_DAYS.get(),
                            Config.ENCOUNTER_COOLDOWN_MAX_DAYS.get()));
                    data.setDirty();
                    return;
                }
            }
        }
    }

    /**
     * {@code g} is back in the sea, and under it (WayHome): out of the world, his encounter over if he was in one. {@code
     * again}: he's to come back in a day or two, as he is now.
     */
    public static void wentHome(ServerLevel level, GodzillaEntity g, boolean again) {
        EncounterData data = EncounterData.get(level.getServer());
        EncounterData.Active a = g.encounterId() == null ? null : data.byId(g.encounterId());
        if (again) {
            data.putAway(g, level.getGameTime() + days(level.getRandom(), 1, 2));
        }
        g.discard();
        if (a != null) {
            a.vx = g.getX();
            a.vz = g.getZ();
            a.kaiju = null;
            a.enter(EncounterData.Stage.AFTERMATH, scaled(AFTERMATH_TICKS));
        }
        data.setDirty();
    }

    private static long days(RandomSource random, int min, int max) {
        int lo = Math.min(min, max);
        int hi = Math.max(min, max);
        return (long) ((lo + random.nextDouble() * (hi - lo)) * DAY);
    }

    /** Whether natural encounters can happen in {@code level} (the dimension settings). */
    public static boolean allowed(ServerLevel level) {
        ResourceKey<Level> key = level.dimension();
        if (key == Level.OVERWORLD) {
            return Config.ENCOUNTER_OVERWORLD.get();
        }
        if (key == Level.NETHER) {
            return Config.ENCOUNTER_NETHER.get();
        }
        if (key == Level.END) {
            return Config.ENCOUNTER_END.get();
        }
        return Config.ENCOUNTER_OTHER_DIMENSIONS.get();
    }

    /** Whether he'd come for {@code p}: alive, playing (not spectating, not in creative). */
    public static boolean eligible(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    private static boolean nearSpawn(ServerLevel level, BlockPos pos) {
        int r = Config.ENCOUNTER_SPAWN_PROTECTION.get();
        return r > 0 && level == level.getServer().overworld() && level.getSharedSpawnPos().distSqr(pos) < (double) r * r;
    }

    /** What kind of encounter it'd be for {@code player} where they are, or null: none suits. */
    @Nullable
    public static EncounterData.Type typeFor(ServerLevel level, ServerPlayer player, EncounterData data) {
        BlockPos at = player.blockPosition();
        boolean atSea = player.getVehicle() != null && player.isInWater() || player.getVehicle() != null && isSea(level, at)
                || player.isInWater() && isSea(level, at);
        if (atSea && Config.OCEAN_ENCOUNTERS.get() && level.getGameTime() >= data.nextOcean) {
            return EncounterData.Type.OCEAN;
        }
        if (Config.SETTLEMENT_INVASIONS.get() && SettlementFinder.nearest(level, at, 200, true, data) != null) {
            return EncounterData.Type.VILLAGE;
        }
        return seaNear(level, at, Config.ENCOUNTER_MAX_DISTANCE.get()) != null ? EncounterData.Type.COASTAL : EncounterData.Type.INVESTIGATION;
    }

    /** Whether cinematic mode is on (the setting, or /godzilla cinematic enable). */
    public static boolean cinematic(EncounterData data) {
        return data.cinematic || Config.CINEMATIC_MODE.get();
    }

    // ------------------------------------------------------------------ starting, stopping

    /**
     * Starts an encounter of {@code type} for {@code player} (a VILLAGE: the nearest village or registered settlement
     * to them, else {@code at}), Minus Zero or Minus One ({@code minusZero}, null: by the selection weights). Returns
     * it, or null: nowhere suits (no village near, nowhere for him to come from).
     */
    @Nullable
    public static EncounterData.Active start(ServerLevel level, EncounterData.Type type, @Nullable ServerPlayer player, @Nullable BlockPos at,
                                             boolean natural, @Nullable Boolean minusZero) {
        EncounterData data = EncounterData.get(level.getServer());
        EncounterData.Active a = new EncounterData.Active();
        a.id = UUID.randomUUID();
        long seed = Config.CINEMATIC_SEED.get();
        a.seed = seed != 0L ? seed : level.getRandom().nextLong();
        RandomSource random = a.random();
        a.type = type;
        a.dimension = level.dimension().location();
        a.natural = natural;
        a.startedAt = level.getGameTime();
        a.player = player == null ? null : player.getUUID();
        if (player != null) {
            a.participants.add(player.getUUID());
        }
        BlockPos center = player != null ? player.blockPosition() : at;
        if (type == EncounterData.Type.VILLAGE) {
            SettlementFinder.Found village = SettlementFinder.nearest(level, center != null ? center : BlockPos.ZERO, 300, natural, data);
            if (village != null) {
                center = village.center();
                a.settlement = village.name();
            } else if (center == null || natural) {
                return null;
            }
        }
        if (center == null) {
            return null;
        }
        a.center = center;
        if (minusZero == null) {
            int one = Config.ENCOUNTER_MINUS_ONE_WEIGHT.get();
            int zero = Config.ENCOUNTER_MINUS_ZERO_WEIGHT.get();
            minusZero = one + zero > 0 && random.nextInt(one + zero) >= one;
        }
        a.minusZero = minusZero;
        Vec3 from = comeFrom(level, a, random);
        if (from == null) {
            return null;
        }
        a.from = BlockPos.containing(from);
        a.vx = from.x;
        a.vz = from.z;
        a.circleDir = random.nextBoolean() ? 1 : -1;
        a.enter(EncounterData.Stage.WARNING, warningTicks(a, random));
        if (type == EncounterData.Type.OCEAN) {
            a.ocean(EncounterData.Ocean.DISTURBANCE, a.stageLength);
        }
        data.begin(a);
        GodzillaMinusOne.LOGGER.info("Encounter {} ({}, {}) begins for {} at {}", a.id, type.id(), a.minusZero ? "Minus Zero" : "Minus One",
                player == null ? "nobody" : player.getGameProfile().getName(), center.toShortString());
        return a;
    }

    private static int warningTicks(EncounterData.Active a, RandomSource random) {
        if (a.type == EncounterData.Type.VILLAGE) {
            return scaled(Config.SETTLEMENT_WARNING.get() * 20);
        }
        if (a.type == EncounterData.Type.OCEAN) {
            return scaled(between(random, 10, 30) * 20);
        }
        return scaled(between(random, Config.ENCOUNTER_WARNING_MIN.get(), Config.ENCOUNTER_WARNING_MAX.get()) * 20);
    }

    private static int between(RandomSource random, int a, int b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return lo + (hi > lo ? random.nextInt(hi - lo + 1) : 0);
    }

    /** A stage's ticks, times stageTimeMultiplier. */
    private static int scaled(int ticks) {
        return Math.max(1, (int) Math.round(ticks * Config.CINEMATIC_STAGE_TIME.get()));
    }

    /** Where he comes from: out at sea if there's sea in reach, never near the world's spawn. */
    @Nullable
    private static Vec3 comeFrom(ServerLevel level, EncounterData.Active a, RandomSource random) {
        int min;
        int max;
        switch (a.type) {
            case OCEAN -> {
                min = Config.OCEAN_MIN_DISTANCE.get();
                max = Config.OCEAN_MAX_DISTANCE.get();
            }
            case VILLAGE -> {
                min = Config.SETTLEMENT_APPROACH_MIN.get();
                max = Config.SETTLEMENT_APPROACH_MAX.get();
            }
            default -> {
                min = Config.ENCOUNTER_MIN_DISTANCE.get();
                max = Config.ENCOUNTER_MAX_DISTANCE.get();
            }
        }
        if (max < min) {
            int t = max;
            max = min;
            min = t;
        }
        Vec3 best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 32; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double d = min + random.nextDouble() * (max - min);
            Vec3 p = new Vec3(a.center.getX() + 0.5 + Math.cos(angle) * d, a.center.getY(), a.center.getZ() + 0.5 + Math.sin(angle) * d);
            BlockPos bp = BlockPos.containing(p);
            if (nearSpawn(level, bp) || !level.getWorldBorder().isWithinBounds(bp)) {
                continue;
            }
            double score = random.nextDouble();
            if (isSea(level, bp)) {
                score += level.getBiome(bp.atY(level.getSeaLevel())).is(BiomeTags.IS_DEEP_OCEAN) ? 3.0 : 2.0;
            } else if (a.type == EncounterData.Type.OCEAN) {
                continue;
            }
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    /** Whether {@code pos} is out at sea (an ocean biome: known without loading anything). */
    public static boolean isSea(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos.atY(level.getSeaLevel())).is(BiomeTags.IS_OCEAN);
    }

    /** The nearest sea (an ocean biome) to {@code from} within {@code range}, or null. */
    @Nullable
    public static Vec3 seaNear(ServerLevel level, BlockPos from, int range) {
        for (int d = 32; d <= range; d += 32) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8.0;
                BlockPos p = BlockPos.containing(from.getX() + Math.cos(angle) * d, from.getY(), from.getZ() + Math.sin(angle) * d);
                if (isSea(level, p)) {
                    return Vec3.atCenterOf(p);
                }
            }
        }
        return null;
    }

    /**
     * Where he heads to get away (back to the sea): the sea within {@code range} of {@code from}, away from
     * {@code away} if it can be; with no sea anywhere near, simply away from them. Never null.
     */
    public static Vec3 seaward(ServerLevel level, Vec3 from, @Nullable Vec3 away, double range) {
        Vec3 best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (double d = range / 4.0; d <= range + 1.0; d += range / 4.0) {
            for (int i = 0; i < 16; i++) {
                double angle = i * Math.PI / 8.0;
                Vec3 p = new Vec3(from.x + Math.cos(angle) * d, from.y, from.z + Math.sin(angle) * d);
                if (!isSea(level, BlockPos.containing(p))) {
                    continue;
                }
                double score = -d * 0.5;
                if (away != null) {
                    score += p.distanceTo(away);
                }
                if (score > bestScore) {
                    bestScore = score;
                    best = p;
                }
            }
        }
        if (best != null) {
            return best;
        }
        Vec3 dir = away == null ? new Vec3(1.0, 0.0, 0.0) : from.subtract(away).multiply(1.0, 0.0, 1.0);
        dir = dir.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : dir.normalize();
        return from.add(dir.scale(range));
    }

    /** Ends {@code a} now (a command's stop): its Godzilla, if he's about, goes with it. */
    public static void stop(ServerLevel level, EncounterData.Active a) {
        GodzillaEntity g = kaiju(level, a);
        if (g != null) {
            g.discard();
        }
        a.outcome = "stopped";
        settle(level, a);
        complete(level, EncounterData.get(level.getServer()), a);
    }

    /**
     * Moves {@code a} straight on to {@code stage} (/godzilla cinematic): WARNING (the signs of him again),
     * APPROACHING, INVESTIGATION (he's put in sight, if he isn't yet), HUNTING, RAMPAGE, WITHDRAWAL.
     */
    public static void jump(ServerLevel level, EncounterData.Active a, EncounterData.Stage stage) {
        RandomSource random = a.random();
        GodzillaEntity g = kaiju(level, a);
        switch (stage) {
            case WARNING -> {
                a.enter(EncounterData.Stage.WARNING, warningTicks(a, random));
                if (a.type == EncounterData.Type.OCEAN) {
                    a.ocean(EncounterData.Ocean.DISTURBANCE, a.stageLength);
                }
            }
            case APPROACHING -> {
                a.returnIn = 0;
                a.enter(EncounterData.Stage.APPROACHING, 0);
            }
            case INVESTIGATION, HUNTING, RAMPAGE -> {
                if (g == null) {
                    // (he's brought on now, where he'd have shown himself: at the edge of what's in reach)
                    Vec3 target = Vec3.atCenterOf(a.center);
                    Vec3 v = a.virtual();
                    Vec3 dir = v.subtract(target).multiply(1.0, 0.0, 1.0);
                    dir = dir.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : dir.normalize();
                    double d = a.type == EncounterData.Type.OCEAN ? 80.0 : 70.0;
                    a.vx = target.x + dir.x * d;
                    a.vz = target.z + dir.z * d;
                    g = appear(level, a);
                    if (g == null) {
                        return;
                    }
                    g.skipIntro();
                }
                enterInvestigation(level, a, g, random);
                if (stage == EncounterData.Stage.HUNTING) {
                    enterHunting(level, a, g, random);
                } else if (stage == EncounterData.Stage.RAMPAGE) {
                    enterRampage(level, a, g, random);
                }
            }
            case WITHDRAWAL -> {
                if (g == null) {
                    a.enter(EncounterData.Stage.AFTERMATH, scaled(AFTERMATH_TICKS));
                } else {
                    enterWithdrawal(level, a, g, false);
                }
            }
            default -> a.enter(stage, 0);
        }
        EncounterData.get(level.getServer()).setDirty();
    }

    // ------------------------------------------------------------------ an encounter's stages

    @Nullable
    public static GodzillaEntity kaiju(ServerLevel level, EncounterData.Active a) {
        return a.kaiju != null && level.getEntity(a.kaiju) instanceof GodzillaEntity g && g.isAlive() ? g : null;
    }

    @Nullable
    private static ServerPlayer player(ServerLevel level, EncounterData.Active a) {
        if (a.player == null) {
            return null;
        }
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(a.player);
        return p != null && p.level() == level && p.isAlive() ? p : null;
    }

    private static void step(ServerLevel level, EncounterData data, EncounterData.Active a) {
        GodzillaEntity busy = kaiju(level, a);
        if (busy != null && (busy.inChase() || busy.battlePending() || busy.isKeepingAway())) {
            a.missing = 0;
            return;             // (he's after an Emily, or lying in wait for her, or in his battle with the Takao: it goes on when he's done)
        }
        a.totalTicks++;
        a.stageTicks++;
        a.oceanTicks++;
        if (a.interference > 0) {
            a.interference--;
        }
        RandomSource random = a.random();
        GodzillaEntity g = kaiju(level, a);
        ServerPlayer p = player(level, a);
        if (a.totalTicks % 20 == 0) {
            // whom it's about: the player it came for, where they are now (a village stays put), and whoever's near
            if (p != null && a.type != EncounterData.Type.VILLAGE) {
                a.center = p.blockPosition();
            }
            Vec3 near = g != null ? g.position() : Vec3.atCenterOf(a.center);
            for (ServerPlayer other : level.players()) {
                if (eligible(other) && other.position().distanceToSqr(near) < 160.0 * 160.0 && a.participants.add(other.getUUID())) {
                    data.setDirty();
                }
            }
            if (g != null) {
                g.setEncounter(a.id);
                a.missing = 0;
            }
        }
        if (g == null && a.kaiju != null) {
            a.missing++;
        }
        if (a.totalTicks % 200 == 0) {
            data.setDirty();
        }
        switch (a.stage) {
            case DORMANT -> a.enter(EncounterData.Stage.WARNING, warningTicks(a, random));
            case WARNING -> {
                signs(level, a, random, false);
                if (a.type == EncounterData.Type.VILLAGE) {
                    alarm(level, a);
                }
                if (a.stageOver()) {
                    a.enter(EncounterData.Stage.APPROACHING, 0);
                }
            }
            case APPROACHING -> approach(level, a, random);
            case APPEARANCE -> {
                if (lost(level, data, a, g)) {
                    return;
                }
                if (g.isActive()) {
                    enterInvestigation(level, a, g, random);
                } else if (a.stageTicks > 600) {
                    g.skipIntro();
                }
            }
            case INVESTIGATION -> {
                if (lost(level, data, a, g)) {
                    return;
                }
                investigate(level, a, g, p, random);
            }
            case HUNTING -> {
                if (lost(level, data, a, g)) {
                    return;
                }
                hunt(level, a, g, p, random);
            }
            case RAMPAGE -> {
                if (lost(level, data, a, g)) {
                    return;
                }
                rampage(level, a, g, p, random);
            }
            case WITHDRAWAL -> withdraw(level, a, g, random);
            case AFTERMATH -> {
                if (a.stageTicks == 1 || a.stageOver()) {
                    settle(level, a);
                }
                if (a.stageOver()) {
                    a.enter(EncounterData.Stage.COMPLETED, 0);
                }
            }
            case COMPLETED -> complete(level, data, a);
        }
    }

    /**
     * Whether his Godzilla's gone (unloaded a minute with nobody near, or gone for good): it's over, or it waits; and
     * whether he's lying defeated (it waits on him: if he gets up, he goes).
     */
    private static boolean lost(ServerLevel level, EncounterData data, EncounterData.Active a, @Nullable GodzillaEntity g) {
        if (g == null) {
            if (a.missing > 1200) {
                a.outcome = a.outcome.equals("withdrew") ? "lost" : a.outcome;
                a.kaiju = null;
                a.enter(EncounterData.Stage.AFTERMATH, scaled(AFTERMATH_TICKS));
            }
            return true;
        }
        GodzillaEntity.Phase phase = g.getPhase();
        if (phase == GodzillaEntity.Phase.COLLAPSING || phase == GodzillaEntity.Phase.DEAD) {
            a.outcome = "defeated";
            return true;
        }
        if (a.outcome.equals("defeated") && g.isActive()) {
            // (he got up again: he's had enough, he goes)
            a.outcome = "regenerated";
            enterWithdrawal(level, a, g, false);
            return true;
        }
        return false;
    }

    /** He comes on, unseen, until he's near enough to be in a loaded place: then he's there. */
    private static void approach(ServerLevel level, EncounterData.Active a, RandomSource random) {
        if (a.returnIn > 0) {
            // (gone, for now: a false departure)
            a.returnIn--;
            if (a.returnIn == 0) {
                a.enter(EncounterData.Stage.WARNING, scaled(between(random, 8, 20) * 20));
                if (a.type == EncounterData.Type.OCEAN) {
                    a.ocean(EncounterData.Ocean.DISTURBANCE, a.stageLength);
                }
            }
            return;
        }
        Vec3 target = Vec3.atCenterOf(a.center);
        Vec3 v = a.virtual();
        double d = Math.sqrt(Mth.square(target.x - v.x) + Mth.square(target.z - v.z));
        double speed = a.minusZero ? 0.22 : 0.3;
        double show = switch (a.type) {
            case OCEAN -> 90.0;
            case VILLAGE -> 140.0;
            default -> 110.0;
        };
        BlockPos at = BlockPos.containing(v.x, a.center.getY(), v.z);
        if (d <= show && level.isPositionEntityTicking(at)) {
            GodzillaEntity g = appear(level, a);
            if (g != null) {
                a.enter(EncounterData.Stage.APPEARANCE, 0);
                return;
            }
        }
        if (d > 40.0) {
            double k = Math.min(speed, d - 40.0) / d;
            a.vx += (target.x - v.x) * k;
            a.vz += (target.z - v.z) * k;
        }
        // (his footsteps, louder the nearer he is)
        signs(level, a, random, true);
        if (a.type == EncounterData.Type.VILLAGE) {
            alarm(level, a);
        }
        // nobody about any more (gone offline, or far off): it's over
        if (a.stageTicks > 20 * 600 && player(level, a) == null && a.type != EncounterData.Type.VILLAGE) {
            a.outcome = "abandoned";
            a.enter(EncounterData.Stage.COMPLETED, 0);
        }
    }

    /** Puts him in the world where he's come to (as near it as there's a good place), and returns him (null: nowhere). */
    @Nullable
    private static GodzillaEntity appear(ServerLevel level, EncounterData.Active a) {
        if (Peace.in(level)) {
            return null;        // (before one who's been away is taken from his record: his wounds would be lost)
        }
        BlockPos spot = null;
        boolean water = false;
        int bestScore = Integer.MIN_VALUE;
        RandomSource random = a.random();
        for (int i = 0; i < 24; i++) {
            int r = i == 0 ? 0 : 4 + random.nextInt(14);
            double angle = random.nextDouble() * Math.PI * 2.0;
            int x = Mth.floor(a.vx + Math.cos(angle) * r);
            int z = Mth.floor(a.vz + Math.sin(angle) * r);
            if (!level.hasChunk(x >> 4, z >> 4) || !level.isPositionEntityTicking(new BlockPos(x, a.center.getY(), z))) {
                continue;
            }
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            BlockPos top = new BlockPos(x, surface - 1, z);
            boolean wet = surface - floor >= 5 && level.getFluidState(top).is(FluidTags.WATER);
            int score;
            if (wet) {
                score = 100 + (surface - floor);
            } else {
                BlockState ground = level.getBlockState(top);
                boolean natural = ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                        || ground.is(BlockTags.SNOW) || ground.is(BlockTags.TERRACOTTA) || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL);
                if (!natural || Settlements.within(level, top)) {
                    continue;
                }
                score = a.type == EncounterData.Type.OCEAN ? -1000 : 50;
            }
            BlockPos at = wet ? new BlockPos(x, floor, z) : new BlockPos(x, surface, z);
            if (level.getNearestPlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 24.0, false) != null) {
                continue;
            }
            if (score > bestScore) {
                bestScore = score;
                spot = at;
                water = wet;
            }
        }
        if (spot == null || a.type == EncounterData.Type.OCEAN && !water) {
            return null;
        }
        EntityType<? extends GodzillaEntity> type = a.minusZero ? ModEntities.GODZILLA_MINUS_ZERO.get() : ModEntities.GODZILLA.get();
        GodzillaEntity g = type.create(level);
        if (g == null) {
            return null;
        }
        // (one who's been before, if there is one: as he went, his wounds and all)
        CompoundTag before = a.natural && !a.minusZero ? EncounterData.get(level.getServer()).takeAway(a.dimension) : null;
        if (before != null) {
            before.putInt("Phase", GodzillaEntity.Phase.EMERGING.ordinal());
            before.putInt("PhaseTicks", 0);
            g.load(before);
        }
        Vec3 target = Vec3.atCenterOf(a.center);
        float yaw = (float) (Mth.atan2(target.z - (spot.getZ() + 0.5), target.x - (spot.getX() + 0.5)) * Mth.RAD_TO_DEG) - 90.0F;
        g.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0F);
        g.setYBodyRot(yaw);
        g.setYHeadRot(yaw);
        if (before == null) {
            g.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.EVENT, null, null);
        }
        g.setEncounter(a.id);
        if (water) {
            // (at sea, he's there already, under it: no rising out of the ground)
            g.skipIntro();
            g.personality().nudge(a.type == EncounterData.Type.OCEAN ? KaijuBehavior.STALKING : KaijuBehavior.CURIOUS);
        }
        level.addFreshEntity(g);
        a.kaiju = g.getUUID();
        a.missing = 0;
        a.vx = g.getX();
        a.vz = g.getZ();
        EncounterData.get(level.getServer()).setDirty();
        return g;
    }

    private static void enterInvestigation(ServerLevel level, EncounterData.Active a, GodzillaEntity g, RandomSource random) {
        if (a.type == EncounterData.Type.OCEAN) {
            a.enter(EncounterData.Stage.INVESTIGATION, 0);
            a.ocean(EncounterData.Ocean.OBSERVATION, scaled(between(random, 15, 45) * 20));
            g.personality().nudge(KaijuBehavior.STALKING);
            return;
        }
        if (a.type == EncounterData.Type.VILLAGE) {
            a.enter(EncounterData.Stage.INVESTIGATION, 0);
            return;
        }
        a.enter(EncounterData.Stage.INVESTIGATION, scaled((a.minusZero ? between(random, 30, 70) : between(random, 20, 45)) * 20));
        g.personality().nudge(KaijuBehavior.CURIOUS);
    }

    private static void investigate(ServerLevel level, EncounterData.Active a, GodzillaEntity g, @Nullable ServerPlayer p, RandomSource random) {
        double s = g.bodyScale();
        if (g.personality().state().hunts() && a.type != EncounterData.Type.OCEAN) {
            enterRampage(level, a, g, random);
            return;
        }
        switch (a.type) {
            case OCEAN -> {
                if (p == null) {
                    g.setEncounterOrder(EncounterOrder.hold(null, true));
                    if (a.stageTicks > 600) {
                        enterWithdrawal(level, a, g, true);
                    }
                    return;
                }
                if (a.ocean == EncounterData.Ocean.OBSERVATION) {
                    // (somewhere behind them, under the water, watching)
                    g.setEncounterOrder(EncounterOrder.stalk(p.getUUID(), between(random, 55, 80), true));
                    if (a.oceanTicks % 60 == 0 && random.nextFloat() < 0.3F) {
                        signs(level, a, random, false);
                    }
                    if (a.oceanOver()) {
                        a.ocean(EncounterData.Ocean.CIRCLING, scaled(between(random, 20, 60) * 20));
                        a.circleDir = random.nextBoolean() ? 1 : -1;
                    }
                } else {
                    int lo = Config.OCEAN_CIRCLE_MIN.get();
                    int hi = Config.OCEAN_CIRCLE_MAX.get();
                    double r = Mth.lerp(0.5 + 0.5 * Math.sin(a.oceanTicks / 160.0), Math.min(lo, hi), Math.max(lo, hi));
                    g.setEncounterOrder(EncounterOrder.circle(p.getUUID(), r, a.circleDir, true));
                    if (a.oceanOver()) {
                        enterHunting(level, a, g, random);
                    }
                }
            }
            case VILLAGE -> {
                // (on into the village; there, he stops and looks round, and roars)
                Vec3 c = Vec3.atBottomCenterOf(a.center);
                double d = Math.sqrt(g.distanceToSqr(c.x, g.getY(), c.z));
                if (a.stageLength == 0) {
                    g.setEncounterOrder(EncounterOrder.goTo(c, 0.9, false));
                    if (d < 30.0 * s || a.stageTicks > 20 * 120) {
                        a.enter(EncounterData.Stage.INVESTIGATION, scaled(200));
                        g.setEncounterOrder(EncounterOrder.hold(p == null ? null : p.getUUID(), false));
                        g.personality().nudge(KaijuBehavior.TERRITORIAL);
                    }
                } else if (a.stageOver()) {
                    enterRampage(level, a, g, random);
                }
            }
            default -> {
                if (p == null) {
                    if (a.stageOver()) {
                        enterWithdrawal(level, a, g, false);
                    }
                    return;
                }
                g.setEncounterOrder(EncounterOrder.observe(p.getUUID(), (a.minusZero ? 56.0 : 40.0) * s, false));
                if (a.stageOver()) {
                    double peaceful = Config.ENCOUNTER_PEACEFUL_CHANCE.get() * (a.minusZero ? 1.2 : 0.8);
                    if (random.nextDouble() < peaceful) {
                        a.outcome = "sighting";
                        enterWithdrawal(level, a, g, false);
                    } else {
                        enterHunting(level, a, g, random);
                    }
                }
            }
        }
    }

    private static void enterHunting(ServerLevel level, EncounterData.Active a, GodzillaEntity g, RandomSource random) {
        if (a.type == EncounterData.Type.OCEAN) {
            double chance = a.minusZero ? Config.OCEAN_INTIMIDATION_MINUS_ZERO.get() : Config.OCEAN_INTIMIDATION_MINUS_ONE.get();
            a.enter(EncounterData.Stage.HUNTING, 0);
            if (random.nextDouble() < chance) {
                a.ocean(EncounterData.Ocean.INTIMIDATION, scaled(between(random, 12, 20) * 20));
                g.personality().nudge(KaijuBehavior.INTIMIDATING);
            } else {
                a.ocean(EncounterData.Ocean.PURSUIT, scaled(between(random, 60, 120) * 20));
                g.personality().nudge(KaijuBehavior.AGGRESSIVE);
            }
            return;
        }
        a.enter(EncounterData.Stage.HUNTING, scaled(between(random, 15, 40) * 20));
        g.personality().nudge(KaijuBehavior.STALKING);
    }

    private static void hunt(ServerLevel level, EncounterData.Active a, GodzillaEntity g, @Nullable ServerPlayer p, RandomSource random) {
        double s = g.bodyScale();
        if (a.type == EncounterData.Type.OCEAN) {
            if (p == null || !p.isAlive()) {
                enterWithdrawal(level, a, g, true);
                return;
            }
            if (a.ocean == EncounterData.Ocean.INTIMIDATION) {
                // he shows himself: up, his back out of the water, near them (Minus Zero's display, if they're under it)
                g.setEncounterOrder(EncounterOrder.observe(p.getUUID(), 30.0 * s, false));
                if (a.oceanOver() && !g.isIntimidating()) {
                    a.ocean(EncounterData.Ocean.PURSUIT, scaled(between(random, 60, 120) * 20));
                    g.personality().nudge(KaijuBehavior.AGGRESSIVE);
                }
                return;
            }
            // pursuit: his own chase (after the boat, as he always has been)
            g.setEncounterOrder(null);
            if (g.getTarget() == null && !p.isCreative() && !p.isSpectator()) {
                g.setTarget(p);
            }
            boolean ashore = !p.isInWater() && p.getVehicle() == null && !isSea(level, p.blockPosition());
            if (ashore) {
                a.oceanLength = Math.min(a.oceanLength, a.oceanTicks + 400);
            }
            if (a.oceanOver()) {
                enterWithdrawal(level, a, g, true);
            }
            return;
        }
        if (g.personality().state().hunts() || g.getTarget() != null) {
            enterRampage(level, a, g, random);
            return;
        }
        if (p == null) {
            enterWithdrawal(level, a, g, false);
            return;
        }
        g.setEncounterOrder(EncounterOrder.stalk(p.getUUID(), 28.0 * s, false));
        if (a.stageOver()) {
            enterRampage(level, a, g, random);
        }
    }

    private static void enterRampage(ServerLevel level, EncounterData.Active a, GodzillaEntity g, RandomSource random) {
        int ticks;
        if (a.type == EncounterData.Type.VILLAGE) {
            ticks = between(random, Config.SETTLEMENT_INVASION_MIN.get(), Config.SETTLEMENT_INVASION_MAX.get()) * 60 * 20;
        } else {
            ticks = between(random, Config.ENCOUNTER_RAMPAGE_MIN.get(), Config.ENCOUNTER_RAMPAGE_MAX.get()) * 20;
        }
        a.enter(EncounterData.Stage.RAMPAGE, scaled(ticks));
        g.setEncounterOrder(null);
        g.personality().nudge(KaijuBehavior.AGGRESSIVE);
        ServerPlayer p = player(level, a);
        if (p != null && eligible(p) && p.distanceToSqr(g) < 128.0 * 128.0) {
            g.setTarget(p);
        }
    }

    private static void rampage(ServerLevel level, EncounterData.Active a, GodzillaEntity g, @Nullable ServerPlayer p, RandomSource random) {
        if (a.type == EncounterData.Type.VILLAGE) {
            alarm(level, a);
            if (g.getTarget() == null) {
                // (nobody to fight: he goes on through the village, roaring)
                if (a.stageTicks % 600 == 1 || g.encounterOrder() == null) {
                    Vec3 c = Vec3.atBottomCenterOf(a.center);
                    double r = 24.0 * random.nextDouble();
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    g.setEncounterOrder(EncounterOrder.goTo(c.add(Math.cos(angle) * r, 0.0, Math.sin(angle) * r), 0.8, false));
                }
            } else {
                g.setEncounterOrder(null);
            }
        } else if (g.getTarget() == null && p != null && eligible(p) && p.distanceToSqr(g) < 128.0 * 128.0 && a.stageTicks % 100 == 0) {
            g.setTarget(p);
        }
        if (g.getHealth() < g.getMaxHealth() * 0.2F) {
            a.outcome = "driven off";
            enterWithdrawal(level, a, g, false);
            return;
        }
        if (a.stageOver() || g.personality().state() == KaijuBehavior.RETREATING) {
            enterWithdrawal(level, a, g, false);
        }
    }

    private static void enterWithdrawal(ServerLevel level, EncounterData.Active a, GodzillaEntity g, boolean disappearing) {
        a.enter(EncounterData.Stage.WITHDRAWAL, 0);
        if (a.type == EncounterData.Type.OCEAN || disappearing) {
            a.ocean(EncounterData.Ocean.DISAPPEARANCE, 0);
        }
        g.setTarget(null);
        g.personality().nudge(KaijuBehavior.RETREATING);
        ServerPlayer p = player(level, a);
        Vec3 sea = seaward(level, g.position(), p == null ? Vec3.atCenterOf(a.center) : p.position(), 200.0);
        a.sea = BlockPos.containing(sea);
        g.setEncounterOrder(EncounterOrder.withdraw(sea));
    }

    private static void withdraw(ServerLevel level, EncounterData.Active a, @Nullable GodzillaEntity g, RandomSource random) {
        if (g == null) {
            if (a.kaiju == null || a.missing > 600) {
                // (gone out of reach: he's gone; when that place loads again, he's found his encounter over, and goes)
                departed(level, a, random, null);
            }
            return;
        }
        if (a.sea != null) {
            g.setEncounterOrder(EncounterOrder.withdraw(Vec3.atCenterOf(a.sea)));
        }
        g.setTarget(null);
        if (a.stageTicks % 20 != 0) {
            return;
        }
        double s = g.bodyScale();
        Player near = level.getNearestPlayer(g, 64.0 * s);
        boolean nearby = near != null && eligible(near);
        boolean under = g.isInWater() && !g.isSwimmingAtSurface() || g.isInWater() && a.stageTicks > 200;
        boolean far = level.getNearestPlayer(g, 160.0) == null;
        boolean arrived = a.sea != null && g.distanceToSqr(Vec3.atCenterOf(a.sea)) < 24.0 * 24.0;
        boolean tooLong = a.stageTicks > 20 * 360 && level.getNearestPlayer(g, 96.0) == null;
        if (far || under && !nearby && (arrived || a.stageTicks > 400) || tooLong) {
            departed(level, a, random, g);
        }
    }

    /** He's gone (or seems to be): the encounter's over, unless it's a false departure, and he's back in a while. */
    private static void departed(ServerLevel level, EncounterData.Active a, RandomSource random, @Nullable GodzillaEntity g) {
        Vec3 last = g != null ? g.position() : a.virtual();
        if (g != null) {
            if (a.natural && !a.minusZero && g.isActive()) {
                EncounterData.get(level.getServer()).putAway(g, Long.MAX_VALUE);
            }
            g.discard();
        }
        a.kaiju = null;
        double chance = a.minusZero ? Config.OCEAN_FALSE_DEPARTURE_MINUS_ZERO.get() : Config.OCEAN_FALSE_DEPARTURE_MINUS_ONE.get();
        boolean returns = !a.outcome.equals("defeated") && !a.outcome.equals("regenerated") && a.falseDepartures < Config.OCEAN_MAX_FALSE_DEPARTURES.get()
                && a.type != EncounterData.Type.VILLAGE && player(level, a) != null && random.nextDouble() < chance;
        a.vx = last.x;
        a.vz = last.z;
        if (returns) {
            a.falseDepartures++;
            a.returnIn = scaled(between(random, Config.OCEAN_REAPPEAR_MIN.get(), Config.OCEAN_REAPPEAR_MAX.get()) * 20);
            a.enter(EncounterData.Stage.APPROACHING, 0);
            if (a.type == EncounterData.Type.OCEAN) {
                a.ocean(EncounterData.Ocean.GONE, 0);
            }
            GodzillaMinusOne.LOGGER.info("Encounter {}: he's gone... for {} s", a.id, a.returnIn / 20);
        } else {
            if (a.type == EncounterData.Type.OCEAN) {
                a.ocean(EncounterData.Ocean.GONE, 0);
                EncounterData data = EncounterData.get(level.getServer());
                data.nextOcean = level.getGameTime() + 2L * DAY;
            }
            a.enter(EncounterData.Stage.AFTERMATH, scaled(AFTERMATH_TICKS));
        }
        EncounterData.get(level.getServer()).setDirty();
    }

    /** The village comes back out: its villagers stop hiding. */
    private static void settle(ServerLevel level, EncounterData.Active a) {
        if (a.type != EncounterData.Type.VILLAGE) {
            return;
        }
        BlockPos c = a.center;
        if (!level.hasChunk(c.getX() >> 4, c.getZ() >> 4)) {
            return;
        }
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(c).inflate(96.0, 48.0, 96.0))) {
            v.getBrain().eraseMemory(MemoryModuleType.HEARD_BELL_TIME);
        }
    }

    private static void complete(ServerLevel level, EncounterData data, EncounterData.Active a) {
        GodzillaEntity g = kaiju(level, a);
        if (g != null) {
            g.setEncounter(null);
        }
        String who = a.minusZero ? "godzilla_minus_zero" : "godzilla";
        data.record(new EncounterData.Entry(who, a.type, a.dimension, a.from != null ? a.from : a.center, level.getGameTime(), a.totalTicks,
                new ArrayList<>(a.participants), a.settlement, a.outcome, a.natural), Config.ENCOUNTER_HISTORY.get());
        if (a.settlement != null) {
            Settlements settlements = Settlements.get(level.getServer());
            Settlements.Settlement s = settlements.find(a.settlement);
            if (s != null) {
                settlements.invaded(s, level.getGameTime());
            }
        }
        data.end(a.id);
        GodzillaMinusOne.LOGGER.info("Encounter {} over ({})", a.id, a.outcome);
    }

    // ------------------------------------------------------------------ the signs of him

    /**
     * Now and then, the signs of him to whoever it's about (from where he is, unseen): footsteps, rumbling, a roar far
     * off, the ground trembling, dust and leaves shaken loose, the sea stirring, animals and fish running, the radar
     * crackling. {@code steps}: he's coming on (his footsteps, steadier, louder the nearer).
     */
    private static void signs(ServerLevel level, EncounterData.Active a, RandomSource random, boolean steps) {
        if (!Config.ENVIRONMENT_EFFECTS.get()) {
            return;
        }
        Vec3 him = a.virtual();
        boolean sea = a.type == EncounterData.Type.OCEAN || isSea(level, BlockPos.containing(him));
        int every = steps ? (sea ? 80 : 36) : 50 + random.nextInt(90);
        if (a.stageTicks % every != 0) {
            return;
        }
        for (ServerPlayer p : level.players()) {
            if (!a.participants.contains(p.getUUID()) && p.position().distanceToSqr(Vec3.atCenterOf(a.center)) > 200.0 * 200.0) {
                continue;
            }
            double d = Math.sqrt(Mth.square(p.getX() - him.x) + Mth.square(p.getZ() - him.z));
            float near = (float) Mth.clamp(1.0 - d / 420.0, 0.08, 1.0);
            Vec3 dir = new Vec3(him.x - p.getX(), 0.0, him.z - p.getZ());
            dir = dir.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : dir.normalize();
            Vec3 from = p.position().add(dir.scale(Math.min(d, 10.0)));
            int sign = steps ? (sea ? 1 : 0) : random.nextInt(sea ? 4 : 6);
            switch (sign) {
                case 0 -> {
                    // footsteps (heavy, far off), the ground trembling, dust and leaves shaken loose
                    hear(p, ModSounds.GODZILLA_STEP.get(), from, 0.25F + 0.75F * near, 0.55F + 0.2F * near);
                    if (near > 0.35F) {
                        ModNetwork.send(p, cameraShake(0.06F + 0.25F * near, 0.8F));
                        ModNetwork.send(p, new FxPacket(FxPacket.Type.SIGNS, p.position(), 0.0F, near));
                    }
                }
                case 1 -> {
                    // a deep rumbling (under the water: the sea stirring, bubbles and ripples about them)
                    hear(p, ModSounds.KING_GHIDORAH_RUMBLE.get(), from, 0.2F + 0.5F * near, 0.5F);
                    if (sea) {
                        ModNetwork.send(p, new FxPacket(FxPacket.Type.SIGNS, p.position(), 1.0F, Math.max(0.3F, near)));
                    }
                    ModNetwork.send(p, cameraShake(0.05F + 0.1F * near, 1.5F));
                }
                case 2 -> {
                    // the radar losing him, crackling
                    a.interference = 60 + random.nextInt(100);
                    if (sea) {
                        scatter(level, p.position(), him, 32.0, true);
                    }
                }
                case 3 -> {
                    // fish (at sea) or animals scatter, away from him
                    scatter(level, p.position(), him, 40.0, sea);
                    if (sea) {
                        ModNetwork.send(p, new FxPacket(FxPacket.Type.SIGNS, p.position(), 1.0F, 0.6F));
                    }
                }
                case 4 -> {
                    // a roar, far off
                    hear(p, (random.nextBoolean() ? ModSounds.GODZILLA_ROAR_FAR : ModSounds.GODZILLA_ROAR_FAR2).get(), from,
                            0.35F + 0.5F * near, 1.0F);
                }
                default -> {
                    // dust and leaves shaken down, the ground trembling a little
                    ModNetwork.send(p, new FxPacket(FxPacket.Type.SIGNS, p.position(), 0.0F, Math.max(0.3F, near)));
                    ModNetwork.send(p, cameraShake(0.08F + 0.12F * near, 1.2F));
                }
            }
        }
    }

    private static com.npjt25.godzillaminusone.network.CameraPacket cameraShake(float intensity, float seconds) {
        return new com.npjt25.godzillaminusone.network.CameraPacket(intensity, seconds, 0.0F, 0.0F, 0.0F, 0.0F);
    }

    /** {@code sound} for {@code p} alone, as if from {@code from}. */
    public static void hear(ServerPlayer p, SoundEvent sound, Vec3 from, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.HOSTILE, from.x, from.y,
                from.z, volume, pitch, p.getRandom().nextLong()));
    }

    /** Animals (or, {@code fish}, what's in the water) within {@code radius} of {@code around} run, away from {@code him}. */
    public static void scatter(ServerLevel level, Vec3 around, Vec3 him, double radius, boolean fish) {
        if (!Config.ENVIRONMENT_ANIMALS_FLEE.get()) {
            return;
        }
        AABB box = new AABB(around, around).inflate(radius, 16.0, radius);
        List<? extends PathfinderMob> mobs = fish ? level.getEntitiesOfClass(WaterAnimal.class, box)
                : level.getEntitiesOfClass(Animal.class, box);
        int n = 0;
        for (PathfinderMob m : mobs) {
            if (n++ > 24 || m.isLeashed() || m.isVehicle()) {
                continue;
            }
            Vec3 away = m.position().subtract(him).multiply(1.0, 0.0, 1.0);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            Vec3 to = m.position().add(away.scale(16.0));
            m.getNavigation().moveTo(to.x, m.getY(), to.z, fish ? 1.6 : 1.8);
        }
    }

    /** Villagers within {@code radius} of {@code around} take shelter (as at a rung bell), for now. */
    public static void shelter(ServerLevel level, Vec3 around, double radius) {
        if (!Config.ENVIRONMENT_VILLAGERS_HIDE.get()) {
            return;
        }
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(around, around).inflate(radius, 32.0, radius))) {
            v.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, level.getGameTime());
        }
    }

    /** A village's warning: its bell rung, now and then, its villagers sent to shelter, its sirens sounding. */
    private static void alarm(ServerLevel level, EncounterData.Active a) {
        if (a.stageTicks % 100 != 1) {
            return;
        }
        BlockPos c = a.center;
        if (!level.hasChunk(c.getX() >> 4, c.getZ() >> 4)) {
            return;
        }
        shelter(level, Vec3.atCenterOf(c), 96.0);
        if (a.stageTicks % 400 == 1) {
            for (BlockPos bell : SettlementFinder.bells(level, c, 64)) {
                if (level.getBlockState(bell).getBlock() instanceof BellBlock block) {
                    block.attemptToRing(level, bell, null);
                }
            }
        }
        com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity.alert(level, c, Config.SIREN_DETECTION.get());
    }

    /**
     * Every second: what a monster nearby does to the world about the players near him, as big as he is and as near:
     * his footsteps shaking dust and leaves loose and the ground trembling, the water rippling round him swimming,
     * animals running from him, villagers taking shelter. Bounded: the nearest few players and mobs only.
     */
    private static void environment(ServerLevel level) {
        if (!Config.ENVIRONMENT_EFFECTS.get()) {
            return;
        }
        double range = Config.ENVIRONMENT_RANGE.get();
        for (LivingEntity m : monsters(level)) {
            if (m instanceof GodzillaEntity g && (!g.isActive() || g.inChase())) {
                continue;       // (nor any sign of him lying in wait for an Emily; after her, there's his own wake)
            }
            double size = m instanceof GodzillaEntity g ? g.bodyScale() : 1.0;
            Vec3 motion = m.getDeltaMovement();
            boolean moving = motion.x * motion.x + motion.z * motion.z > 0.002;
            boolean swimming = m.isInWater();
            for (ServerPlayer p : level.players()) {
                double d = p.distanceTo(m);
                if (d > range * size || !p.isAlive() || p.isSpectator()) {
                    continue;
                }
                float near = (float) (1.0 - d / (range * size));
                if (moving && level.getRandom().nextFloat() < 0.5F + 0.5F * near) {
                    ModNetwork.send(p, new FxPacket(FxPacket.Type.SIGNS, p.position(), swimming && p.isInWater() ? 1.0F : 0.0F, near));
                }
            }
            if (moving || m instanceof GodzillaEntity g && g.getTarget() != null) {
                scatter(level, m.position(), m.position(), 40.0 * size, false);
                if (!(m instanceof OdoIslandMonsterEntity)) {
                    shelter(level, m.position(), 64.0 * size);
                }
            }
        }
    }

    // ------------------------------------------------------------------ ground spared

    private static void refreshSpared(ServerLevel level, EncounterData data) {
        List<long[]> zones = new ArrayList<>();
        if (!Config.SETTLEMENT_TERRAIN_DAMAGE.get()) {
            for (EncounterData.Active a : data.active(level.dimension().location())) {
                if (a.type == EncounterData.Type.VILLAGE && a.natural) {
                    int r = 96;
                    if (a.settlement != null) {
                        Settlements.Settlement s = Settlements.get(level.getServer()).find(a.settlement);
                        if (s != null) {
                            r = s.radius;
                        }
                    }
                    zones.add(new long[] {a.center.getX(), a.center.getZ(), r});
                }
            }
        }
        if (zones.isEmpty()) {
            SPARED.remove(level.dimension());
        } else {
            SPARED.put(level.dimension(), zones);
        }
    }

    /** Whether {@code pos} is spared destruction: in a settlement under a natural invasion (naturalSettlementTerrainDamage off). */
    public static boolean spared(ServerLevel level, BlockPos pos) {
        List<long[]> zones = SPARED.get(level.dimension());
        if (zones == null) {
            return false;
        }
        for (long[] z : zones) {
            long dx = pos.getX() - z[0];
            long dz = pos.getZ() - z[1];
            if (dx * dx + dz * dz <= z[2] * z[2]) {
                return true;
            }
        }
        return false;
    }

    /** Forgets what it kept between ticks (the server stopping). */
    public static void clear() {
        MONSTERS.clear();
        SPARED.clear();
    }

    @SubscribeEvent
    public static void onServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        clear();
        com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity.clear();
        com.npjt25.godzillaminusone.item.MonsterRadarItem.forget(null);
    }

    @SubscribeEvent
    public static void onLoggedOut(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        com.npjt25.godzillaminusone.item.MonsterRadarItem.forget(event.getEntity().getUUID());
    }

    private KaijuEncounterManager() {
    }
}
