package com.npjt25.godzillaminusone.storm;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.network.StormPacket;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The storms over the King Ghidorahs of a level, on the server: each one's coming and going, where it goes (after him; or on
 * a journey to a village with him inside it), how high it hangs, its lightning; saved with the world, and told to whoever's
 * near enough to see it. One each, never two; one whose King Ghidorah's gone for good fades away on its own. What he does
 * himself (his entrance, his way up into it and down out of it) is entity.KingGhidorahStormScript; the clouds are the
 * client's (client.StormClient, client.render.StormClouds), out of the storm's seed.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class KingGhidorahStormController extends SavedData {
    private static final String NAME = "godzillaminusone_king_ghidorah_storms";
    /** Out past a storm's edge by this much, it isn't sent any more. (A client may see one from up to 2048 blocks off its edge.) */
    private static final double SENT_TO = 2100.0;
    /** How often those watching are told where a storm that's moving has got to (ticks); they work out the rest between. */
    private static final int MOVES_EVERY = 2;
    /** With nothing to be seen of him where he last was, and that place running, this long: he's gone (ticks). */
    private static final int MISSING = 200;

    private final Map<UUID, Storm> storms = new LinkedHashMap<>();
    /** (Not saved) who's been told of which. */
    private final Map<UUID, Set<ServerPlayer>> watching = new java.util.HashMap<>();

    public static KingGhidorahStormController get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(KingGhidorahStormController::load, KingGhidorahStormController::new, NAME);
    }

    private static KingGhidorahStormController load(CompoundTag tag) {
        KingGhidorahStormController c = new KingGhidorahStormController();
        for (Tag t : tag.getList("Storms", Tag.TAG_COMPOUND)) {
            Storm s = Storm.read((CompoundTag) t);
            c.storms.put(s.id, s);
        }
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Storm s : this.storms.values()) {
            list.add(s.write(true));
        }
        tag.put("Storms", list);
        return tag;
    }

    // ------------------------------------------------------------------ asking after them

    /** Whether storms can be there at all: under an open sky (not the Nether, roofed over with rock). */
    public static boolean skyFor(ServerLevel level) {
        return !level.dimensionType().hasCeiling();
    }

    public Collection<Storm> all() {
        return List.copyOf(this.storms.values());
    }

    /** His storm, or null: one that's going still counts as his. */
    @Nullable
    public Storm of(UUID owner) {
        for (Storm s : this.storms.values()) {
            if (owner.equals(s.owner)) {
                return s;
            }
        }
        return null;
    }

    @Nullable
    public static Storm of(KingGhidorahEntity king) {
        return king.level() instanceof ServerLevel level ? get(level).of(king.getUUID()) : null;
    }

    /** Whether he has one that's there to stay (whole or gathering), as he needs to travel in it. */
    public static boolean covers(KingGhidorahEntity king) {
        Storm s = of(king);
        return s != null && !s.isGoing();
    }

    // ------------------------------------------------------------------ coming and going

    /**
     * A storm begins to gather over ({@code x}, {@code z}), {@code king}'s: all of it at once, over stormFadeInSeconds. He's
     * only ever the one: if he has one already that comes back instead, from however much of it's left.
     */
    public Storm gather(ServerLevel level, KingGhidorahEntity king, double x, double z) {
        long now = level.getGameTime();
        Storm s = of(king.getUUID());
        if (s != null) {
            s.comeBack(now);
            setDirty();
            return s;
        }
        s = new Storm(UUID.randomUUID(), level.getRandom().nextLong());
        s.owner = king.getUUID();
        s.radius = Config.STORM_RADIUS.get();
        s.thickness = Config.STORM_THICKNESS.get();
        s.most = Config.STORM_OPACITY.get();
        s.layers = Config.STORM_LAYERS.get();
        s.spin[0] = Config.STORM_SPIN_LOWER.get();
        s.spin[1] = Config.STORM_SPIN_MIDDLE.get();
        s.spin[2] = Config.STORM_SPIN_UPPER.get();
        s.formation = Math.max(1.0, Config.STORM_FORMATION.get() * 20.0);
        s.dissipation = Math.max(1.0, Config.STORM_DISSIPATION.get() * 20.0);
        s.x = x;
        s.z = z;
        s.born = now;
        s.phase = StormPhase.STORM_FORMING;
        s.lastSeen = king.position();
        s.ground = groundAbout(level, x, z, king.getY());
        s.base = baseOver(level, s);
        this.storms.put(s.id, s);
        setDirty();
        return s;
    }

    /** His storm's to go, over stormFadeOutSeconds, wherever it is. */
    public void dismiss(ServerLevel level, UUID owner) {
        Storm s = of(owner);
        if (s != null) {
            dismiss(level, s);
        }
    }

    public void dismiss(ServerLevel level, Storm s) {
        if (!s.isGoing()) {
            s.stopTrip(level.getGameTime());
            s.go(level.getGameTime());
            setDirty();
        }
    }

    /** It's all there at once, not still gathering (a command, the game tests). */
    public void makeWhole(ServerLevel level, Storm s) {
        s.comeBack(level.getGameTime());
        s.born = Math.min(s.born, level.getGameTime() - (long) Math.ceil(s.formation));
        s.told = false;
        setDirty();
    }

    /** He's gone for good (dead, removed): it's nobody's now, and goes. Not while it's carrying him itself. */
    public void bereave(ServerLevel level, UUID owner) {
        Storm s = of(owner);
        if (s != null && s.carried == null) {
            dismiss(level, owner);
            s.owner = null;
            s.told = false;
            setDirty();
        }
    }

    /** He's turned into another (G-Ghidorah): his storm's that one's now. */
    public void handOver(UUID from, UUID to) {
        Storm s = of(from);
        if (s != null) {
            s.owner = to;
            s.told = false;
            setDirty();
        }
    }

    /** His storm gone at once, no fading (to have his entrance over again from the start). */
    public void remove(UUID owner) {
        Storm s = of(owner);
        if (s != null) {
            remove(s);
        }
    }

    public void remove(Storm s) {
        this.storms.remove(s.id);
        forget(s);
        setDirty();
    }

    /** All of them gone at once (game tests, the harness). */
    public void clear() {
        for (Storm s : this.storms.values()) {
            forget(s);
        }
        this.storms.clear();
        setDirty();
    }

    private void forget(Storm s) {
        Set<ServerPlayer> told = this.watching.remove(s.id);
        if (told != null) {
            told.forEach(p -> ModNetwork.send(p, StormPacket.gone(s.id)));
        }
    }

    // ------------------------------------------------------------------ each tick

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            KingGhidorahStormController c = get(level);
            if (!c.storms.isEmpty()) {
                c.tick(level);
            }
        }
    }

    private void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Storm s : new ArrayList<>(this.storms.values())) {
            KingGhidorahEntity king = s.owner != null && level.getEntity(s.owner) instanceof KingGhidorahEntity k && !k.isRemoved() ? k : null;
            keep(level, s, now);
            look(level, s, king, now);
            move(level, s, king, now);
            lightning(level, s, king, now);
            if (s.isGone(now)) {
                this.storms.remove(s.id);
                forget(s);
            } else {
                tell(level, s, now);
            }
        }
        setDirty();
    }

    /**
     * Where he is and where he's coming down kept running while he does (or he'd hang in the air for good, up in a corner of the
     * world nobody's near enough to: he's put there from somewhere else, and can't see to it himself till it's running).
     */
    private static void keep(ServerLevel level, Storm s, long now) {
        if (s.keepHere == null || s.keepThere == null) {
            return;
        }
        if (now > s.keepUntil) {
            s.keepHere = s.keepThere = null;
        } else if (now % 10 == 0) {
            KingGhidorahEntity.keepLoaded(level, s.keepHere);
            KingGhidorahEntity.keepLoaded(level, s.keepThere);
        }
    }

    /** Whether he's still there, and whether the storm's still to be. */
    private void look(ServerLevel level, Storm s, @Nullable KingGhidorahEntity king, long now) {
        if (king != null) {
            s.lastSeen = king.position();
            s.missing = 0;
            s.needed = king.stormScript().needsStorm();
            if (king.isDeadOrDying() && !king.corpseGetsUp()) {
                s.stopTrip(now);
                s.go(now);
            } else if (!Config.STORM_PERSISTENT.get() && !s.isGoing() && !king.stormScript().needsStorm()) {
                s.stopTrip(now);
                s.go(now);
            }
            return;
        }
        if (s.carried != null || s.isGoing() || s.keepHere != null) {
            return;         // (in here; or where the world's only being loaded for him now)
        }
        if (!Config.STORM_PERSISTENT.get() && !s.needed) {
            s.stopTrip(now);
            s.go(now);      // (the setting's off: it doesn't wait for somebody to come near enough for him to be loaded)
            return;
        }
        // (out of the world with the chunk he's in, he'll be back with it; but if that's running, and he isn't there...)
        if (s.lastSeen == null || level.isPositionEntityTicking(BlockPos.containing(s.lastSeen)) || s.owner == null) {
            if (++s.missing > MISSING) {
                s.go(now);
                s.owner = null;
            }
        }
    }

    // ------------------------------------------------------------------ where it is

    private void move(ServerLevel level, Storm s, @Nullable KingGhidorahEntity king, long now) {
        if (s.isGoing()) {
            // (it stays where it was, only coming to a stop)
            s.vx *= 0.94;
            s.vz *= 0.94;
            s.vBase *= 0.9;
        } else if (s.trip != null) {
            double t = s.tripSeconds(now);
            double x = s.trip.x(t);
            double z = s.trip.z(t);
            s.vx = x - s.x;
            s.vz = z - s.z;
            s.x = x;
            s.z = z;
            height(level, s, now);
            s.base += s.vBase;
            journey(level, s, king, now);
            return;
        } else if (king != null && Config.STORM_FOLLOWS.get() && !king.stormScript().holdsStorm()) {
            if (Config.STORM_SMOOTH_MOVES.get()) {
                // (drifting after him, some three seconds behind, and slowly over him again once he stops: critically damped, so it never overshoots)
                s.vx += (king.getX() - s.x) * 0.0009 - s.vx * 0.06;
                s.vz += (king.getZ() - s.z) * 0.0009 - s.vz * 0.06;
            } else {
                s.vx = king.getX() - s.x;
                s.vz = king.getZ() - s.z;
            }
        } else {
            s.vx *= 0.9;
            s.vz *= 0.9;
        }
        if (!s.isGoing() && (king == null || !king.stormScript().holdsStorm())) {
            height(level, s, now);
        } else if (!s.isGoing()) {
            s.vBase *= 0.8;
        }
        s.x += s.vx;
        s.z += s.vz;
        s.base += s.vBase;
    }

    /** Its underside, after the ground under it: slowly, so a hill or a valley it passes over doesn't make it jump. */
    private static void height(ServerLevel level, Storm s, long now) {
        if (now % 10 == 0 || Double.isNaN(s.ground)) {
            double ahead = s.trip != null ? 60.0 : 0.0;
            double v = Math.hypot(s.vx, s.vz);
            double x = v > 1.0E-3 ? s.x + s.vx / v * ahead : s.x;
            double z = v > 1.0E-3 ? s.z + s.vz / v * ahead : s.z;
            s.ground = groundAbout(level, x, z, s.ground);
        }
        double want = baseOver(level, s);
        if (Config.STORM_SMOOTH_HEIGHT.get()) {
            s.vBase += (want - s.base) * 0.0009 - s.vBase * 0.06;
        } else {
            s.vBase = want - s.base;
        }
    }

    /** How high its underside should be: his highest flight over the ground there (evened out), no higher than the world goes. */
    private static double baseOver(ServerLevel level, Storm s) {
        double over = Config.STORM_HEIGHT_FLIES.get() ? Config.KING_GHIDORAH_MAX_FLIGHT.get() : Config.STORM_BASE_HEIGHT.get();
        return Math.max(Math.min(s.ground + over, level.getMaxBuildHeight() - s.thickness), level.getMinBuildHeight() + 60.0);
    }

    /** The ground's height about there, on the average, of what of it's loaded; with none loaded, as the world will make it. */
    private static double groundAbout(ServerLevel level, double x, double z, double last) {
        double sum = 0.0;
        int n = 0;
        for (int i = 0; i < 9; i++) {
            int px = Mth.floor(x + (i == 0 ? 0.0 : Math.cos(i * Mth.TWO_PI / 8.0) * 48.0));
            int pz = Mth.floor(z + (i == 0 ? 0.0 : Math.sin(i * Mth.TWO_PI / 8.0) * 48.0));
            if (level.hasChunk(px >> 4, pz >> 4)) {
                sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                n++;
            }
        }
        if (n > 0) {
            return sum / n;
        }
        if (level.getGameTime() % 40 == 0 || Double.isNaN(last)) {
            // (one place, now and then: what it costs to ask is a thousandth of making a chunk of it)
            return Math.max(level.getSeaLevel(), level.getChunkSource().getGenerator().getBaseHeight(Mth.floor(x), Mth.floor(z),
                    Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()));
        }
        return last;
    }

    /**
     * A journey with him along: he's in the world only where it's running (someone near), and in here, whole, everywhere else;
     * never both. No chunks are loaded for him on the way.
     */
    private void journey(ServerLevel level, Storm s, @Nullable KingGhidorahEntity king, long now) {
        double v = Math.max(1.0E-6, Math.hypot(s.vx, s.vz));
        BlockPos here = BlockPos.containing(s.x, level.getSeaLevel(), s.z);
        double on = Math.min(48.0, s.toGo(now));
        BlockPos ahead = BlockPos.containing(s.x + s.vx / v * on, level.getSeaLevel(), s.z + s.vz / v * on);
        if (king != null) {
            BlockPos next = BlockPos.containing(king.position().add(s.vx / v * Math.min(24.0, on), 0.0, s.vz / v * Math.min(24.0, on)));
            if (!king.isDeadOrDying() && !s.hasArrived(now) && (!level.isPositionEntityTicking(next) || !watched(level, next))) {
                takeIn(s, king);
            }
        } else if (s.carried != null) {
            if (level.isPositionEntityTicking(here) && level.isPositionEntityTicking(ahead) && (s.hasArrived(now) || watched(level, here) && watched(level, ahead))) {
                putBack(level, s);
            }
        } else {
            s.tripFrom++;       // (he's somewhere the world isn't running: it waits there for him)
            s.told = false;
        }
    }

    /** Whether there's somebody near enough there for him to be in the world, not in here. */
    private static boolean watched(ServerLevel level, BlockPos at) {
        double near = Math.min(10, level.getServer().getPlayerList().getSimulationDistance()) * 16.0;
        for (ServerPlayer p : level.players()) {
            if (Math.abs(p.getX() - at.getX()) < near && Math.abs(p.getZ() - at.getZ()) < near) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code king}, flying to a village in plain sight under his storm, is about to fly out of where the world's running: it takes
     * him in, whole, and goes on there with him, as fast as he was. False: he has none that would.
     */
    public static boolean takeAlong(ServerLevel level, KingGhidorahEntity king, BlockPos village, double speed) {
        KingGhidorahStormController c = get(level);
        Storm s = c.of(king.getUUID());
        if (s == null || s.isGoing()) {
            return false;
        }
        s.village = village;
        s.hides = false;
        s.setOff(village.getX() + 0.5, village.getZ() + 0.5, speed * 20.0, 1.0, 1.0, level.getGameTime());
        c.takeIn(s, king);
        return true;
    }

    private void takeIn(Storm s, KingGhidorahEntity king) {
        s.carried = king.saveWithoutId(new CompoundTag());
        s.lastSeen = king.position();
        king.discard();
        setDirty();
    }

    private void putBack(ServerLevel level, Storm s) {
        KingGhidorahEntity king = ModEntities.KING_GHIDORAH.get().create(level);
        if (king == null || s.carried == null) {
            return;
        }
        king.load(s.carried.copy());
        king.setUUID(s.owner);
        king.stormScript().resumeTravel(level, s);
        s.carried = null;
        s.missing = 0;
        s.lastSeen = king.position();
        level.addFreshEntity(king);
        setDirty();
    }

    // ------------------------------------------------------------------ its lightning

    private void lightning(ServerLevel level, Storm s, @Nullable KingGhidorahEntity king, long now) {
        for (var it = s.strikes.iterator(); it.hasNext(); ) {
            double[] at = it.next();
            if (now >= at[0]) {
                it.remove();
                strike(level, s, at[1], at[2]);
            }
        }
        if (!Config.STORM_LIGHTNING.get() || !s.isWhole(now)) {
            s.nextLightning = -1L;
            return;
        }
        if (s.nextLightning < 0L) {
            drawNext(level, s, now);
            return;
        }
        if (now < s.nextLightning) {
            return;
        }
        if (king != null && king.stormScript().ownsLightning()) {
            s.nextLightning = now + 20;     // (his roar's own lightning first)
            return;
        }
        bolts(level, s, king, now);
        drawNext(level, s, now);
    }

    private void drawNext(ServerLevel level, Storm s, long now) {
        s.nextLightning = now + StormPlan.nextLightning(level.getRandom().nextDouble(), (int) Math.round(Config.STORM_LIGHTNING_MIN.get() * 20.0),
                (int) Math.round(Config.STORM_LIGHTNING_MAX.get() * 20.0));
    }

    /** A lot of it (two bolts) somewhere under the storm: the first now, the others within 2 to 8 ticks of it (or with it). */
    public void bolts(ServerLevel level, Storm s, @Nullable KingGhidorahEntity king, long now) {
        double[][] at = StormPlan.strikes(level.getRandom()::nextDouble, Config.STORM_STRIKES.get(),
                Math.min(Config.STORM_LIGHTNING_RADIUS.get(), s.radius), king != null ? king.getX() - s.x : 0.0,
                king != null ? king.getZ() - s.z : 0.0, Config.STORM_LIGHTNING_CLEAR.get(), Config.STORM_LIGHTNING_APART.get());
        for (int i = 0; i < at.length; i++) {
            int late = i == 0 || level.getRandom().nextInt(4) == 0 ? 0 : 2 + level.getRandom().nextInt(7);
            strikeAt(level, s, s.x + at[i][0], s.z + at[i][1], now + late);
        }
        this.lots++;
    }

    /** A bolt strikes there, then. */
    public void strikeAt(ServerLevel level, Storm s, double x, double z, long when) {
        if (when <= level.getGameTime()) {
            strike(level, s, x, z);
        } else {
            s.strikes.add(new double[] {when, x, z});
        }
    }

    /** How many lots of it, and how many bolts, there have been (game tests, the debug overlay); where the last struck. */
    private int lots;
    private int struck;
    @Nullable
    private Vec3 lastStrike;

    public int lots() {
        return this.lots;
    }

    public int struck() {
        return this.struck;
    }

    @Nullable
    public Vec3 lastStrike() {
        return this.lastStrike;
    }

    /**
     * One bolt, from the storm's underside to whatever's highest there: ground, water, a roof. What it hurts it hurts here, as
     * the game's own lightning would (never a King Ghidorah); the bolt itself, its light and its thunder are each client's.
     */
    private void strike(ServerLevel level, Storm s, double x, double z) {
        BlockPos column = BlockPos.containing(x, 0.0, z);
        boolean loaded = level.hasChunkAt(column);
        double y = loaded ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) : Math.max(s.ground, level.getMinBuildHeight());
        Vec3 at = new Vec3(x, y, z);
        this.struck++;
        this.lastStrike = at;
        StormPacket.Bolt bolt = new StormPacket.Bolt(s.id, at, level.getRandom().nextLong());
        for (ServerPlayer p : this.watching.getOrDefault(s.id, Set.of())) {
            ModNetwork.send(p, bolt);
        }
        if (!loaded || !level.isPositionEntityTicking(column)) {
            return;
        }
        if (Config.STORM_LIGHTNING_HURTS.get()) {
            LightningBolt real = EntityType.LIGHTNING_BOLT.create(level);
            if (real != null) {
                real.moveTo(at);
                for (Entity e : level.getEntities((Entity) null, new AABB(x - 3.0, y - 3.0, z - 3.0, x + 3.0, y + 9.0, z + 3.0), Entity::isAlive)) {
                    if (!(e instanceof KingGhidorahEntity) && !ForgeEventFactory.onEntityStruckByLightning(e, real)) {
                        e.thunderHit(level, real);
                    }
                }
            }
        }
        if (Config.STORM_LIGHTNING_FIRE.get() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
            BlockPos on = BlockPos.containing(at);
            if (level.getBlockState(on).isAir() && BaseFireBlock.canBePlacedAt(level, on, net.minecraft.core.Direction.UP)) {
                level.setBlockAndUpdate(on, BaseFireBlock.getState(level, on));
            }
        }
    }

    // ------------------------------------------------------------------ telling the players

    private void tell(ServerLevel level, Storm s, long now) {
        Set<ServerPlayer> told = this.watching.computeIfAbsent(s.id, id -> new HashSet<>());
        told.removeIf(p -> p.isRemoved() || p.level() != level || p.hasDisconnected());
        StormPacket.State all = null;
        for (ServerPlayer p : level.players()) {
            double d = Math.hypot(p.getX() - s.x, p.getZ() - s.z) - s.radius;
            if (told.contains(p)) {
                if (d > SENT_TO + 100.0) {
                    told.remove(p);
                    ModNetwork.send(p, StormPacket.gone(s.id));
                } else if (!s.told) {
                    ModNetwork.send(p, all = all != null ? all : new StormPacket.State(s.write(false)));
                } else if (now % MOVES_EVERY == 0 && s.trip == null) {
                    ModNetwork.send(p, new StormPacket.Move(s.id, s.x, s.z, s.base, s.vx, s.vz, s.vBase));
                } else if (now % 10 == 0) {
                    ModNetwork.send(p, new StormPacket.Move(s.id, s.x, s.z, s.base, s.vx, s.vz, s.vBase));
                }
            } else if (d <= SENT_TO) {
                told.add(p);
                ModNetwork.send(p, all = all != null ? all : new StormPacket.State(s.write(false)));
            }
        }
        s.told = true;
    }
}
