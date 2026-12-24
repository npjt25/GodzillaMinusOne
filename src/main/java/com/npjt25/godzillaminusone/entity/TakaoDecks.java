package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.mixin.ExplosionAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * The Takao's decks: what makes her as solid as she looks, and carries what stands on her along with her.
 *
 * <p>Whenever something asks what's round it (to see what it would bump into, or what's under the crosshair:
 * mixin.LevelEntitiesMixin), the pieces of her there are put before it ({@link TakaoTile}), as she lies right then: every
 * deck, wall, gun house and funnel, block's breadth by block's breadth, off {@link TakaoShape}. Then, at the end of each
 * tick, what's aboard is moved exactly as she has moved under it: along, round, up and down, leaning.</p>
 *
 * <p>Each player's own client walks them about her, as everywhere in the game; it tells the server where <em>on her</em>
 * that is (network.TakaoPacket DECK), and the server has them there, on her as she is for it, so nobody's thrown back or
 * left behind however fast she's going and however far off the server is.</p>
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class TakaoDecks {
    /** What's no more than this under a floor's put on it; and stays with it if it's no more than this over it. */
    static final double STEP = 0.75;
    private static final double HOP = 0.1;
    /** Whatever's over her decks by no more than this goes along with her (someone jumping, something thrown). */
    static final double OVER = 5.0;
    /** The client's word for where a player is on her is good for this long (ticks). */
    private static final int WORD = 8;

    private static final Map<Level, List<TakaoEntity>> SHIPS = new ConcurrentHashMap<>();
    /** How many there are, anywhere (most of the time none, and all this costs nothing). */
    private static volatile int count;

    /** Where on her a player's own client has them, and when it said so. */
    private record Standing(TakaoEntity ship, Vec3 on, int at) {
    }

    private static final Map<ServerPlayer, Standing> STANDING = new WeakHashMap<>();

    // ------------------------------------------------------------------ which there are

    public static List<TakaoEntity> ships(Level level) {
        return count == 0 ? List.of() : SHIPS.getOrDefault(level, List.of());
    }

    static void add(TakaoEntity ship) {
        List<TakaoEntity> there = SHIPS.computeIfAbsent(ship.level(), l -> new CopyOnWriteArrayList<>());
        if (!there.contains(ship)) {
            there.add(ship);
        }
        recount();
    }

    static void remove(TakaoEntity ship) {
        List<TakaoEntity> there = SHIPS.get(ship.level());
        if (there != null) {
            there.remove(ship);
            if (there.isEmpty()) {
                SHIPS.remove(ship.level());
            }
        }
        recount();
    }

    private static void recount() {
        count = SHIPS.values().stream().mapToInt(List::size).sum();
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level && SHIPS.remove(level) != null) {
            recount();
        }
    }

    // ------------------------------------------------------------------ solid

    /** {@code found}, and the pieces of any Takao in {@code box}, as {@code asking} would find them. */
    public static List<Entity> with(Level level, @Nullable Entity asking, AABB box, Predicate<? super Entity> wanted, List<Entity> found) {
        if (count == 0 || asking == null || !bumps(asking) || box.getXsize() > 16.0 || box.getYsize() > 24.0 || box.getZsize() > 16.0) {
            return found;
        }
        List<Entity> out = null;
        for (TakaoEntity ship : ships(level)) {
            if (!ship.hasDecks() || asking.getVehicle() == ship) {
                continue;
            }
            List<TakaoTile> tiles = tiles(ship, asking.position(), box);
            for (TakaoTile tile : tiles) {
                if (wanted.test(tile)) {
                    if (out == null) {
                        out = new ArrayList<>(found);
                    }
                    out.add(tile);
                }
            }
        }
        return out == null ? found : out;
    }

    /**
     * Whether she's in {@code e}'s way. Not a player's, on the server: their own client has walked them clear of her where
     * it sees her, and she's not quite there for the server. Nor a monster's: he's the one she runs into.
     */
    private static boolean bumps(Entity e) {
        return !(e instanceof ServerPlayer) && !(e instanceof TakaoEntity) && !(e instanceof PartEntity<?>) && !(e instanceof TakaoShellEntity)
                && e.getBbWidth() <= 6.0F;
    }

    /** The pieces of {@code ship} in {@code box}: their heights as they are at {@code by} (so the deck's level for whoever's there, not stepped). */
    private static List<TakaoTile> tiles(TakaoEntity ship, Vec3 by, AABB box) {
        TakaoPose pose = ship.deckPose();
        double dx = (box.minX + box.maxX) * 0.5 - pose.pos().x;
        double dz = (box.minZ + box.maxZ) * 0.5 - pose.pos().z;
        if (dx * dx + dz * dz > 118.0 * 118.0 || box.maxY < pose.pos().y - 24.0 || box.minY > pose.pos().y + 56.0) {
            return List.of();
        }
        TakaoShape shape = TakaoShape.get();
        Vec3 middle = pose.on(box.getCenter());
        Vec3 self = pose.on(by);
        double r = Math.hypot(box.getXsize(), box.getZsize()) * 0.5 + 0.8 + box.getYsize() * 0.05;
        double yaw = Math.toRadians(pose.yaw());
        double half = 0.5 * (Math.abs(Math.sin(yaw)) + Math.abs(Math.cos(yaw)));
        double base = pose.at(self.x, 0.0, self.z).y;
        double rise = pose.at(self.x, 1.0, self.z).y - base;
        List<TakaoTile> out = new ArrayList<>();
        for (double f = Math.floor(middle.z - r) + 0.5; f <= middle.z + r + 0.5; f += 1.0) {
            for (double s = Math.floor(middle.x - r) + 0.5; s <= middle.x + r + 0.5; s += 1.0) {
                int column = TakaoShape.column(s, f);
                if (column < 0) {
                    continue;
                }
                float[] levels = shape.levels(column);
                for (int i = 0; i < levels.length; i += 2) {
                    double top = base + levels[i + 1] * rise;
                    double bottom = base + levels[i] * rise;
                    if (top < box.minY || bottom > box.maxY) {
                        continue;
                    }
                    Vec3 at = pose.at(s, levels[i + 1], f);
                    AABB there = new AABB(at.x - half, bottom, at.z - half, at.x + half, top, at.z + half);
                    if (there.intersects(box)) {
                        TakaoTile tile = ship.tile(column, i / 2);
                        tile.put(there);
                        out.add(tile);
                    }
                }
            }
        }
        return out;
    }

    /** Whether any of a Takao is within about a block and a half of {@code e} (standing on her, or climbing her side). */
    public static boolean near(Entity e) {
        for (TakaoEntity ship : ships(e.level())) {
            if (ship.hasDecks() && !tiles(ship, e.position(), e.getBoundingBox().inflate(1.5)).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ in the way of something

    /** Where a line meets a Takao. */
    public record ShipHit(TakaoEntity ship, Vec3 at) {
    }

    /** The first Takao (but {@code not}) in the way from {@code from} to {@code to}, and where on her; null: none. */
    @Nullable
    public static ShipHit clip(Level level, Vec3 from, Vec3 to, @Nullable TakaoEntity not) {
        ShipHit best = null;
        for (TakaoEntity ship : ships(level)) {
            if (ship == not || !ship.hasDecks()) {
                continue;
            }
            Vec3 on = TakaoShape.get().clip(ship.pose().on(from), ship.pose().on(to));
            if (on != null) {
                Vec3 at = ship.pose().at(on);
                if (best == null || at.distanceToSqr(from) < best.at.distanceToSqr(from)) {
                    best = new ShipHit(ship, at);
                }
            }
        }
        return best;
    }

    /** A blow of {@code amount} from {@code by} falling within {@code radius} of {@code at}: any Takao there takes it, where she's nearest. */
    public static boolean blow(ServerLevel level, Vec3 at, double radius, float amount, @Nullable Entity by) {
        boolean any = false;
        for (TakaoEntity ship : ships(level)) {
            Vec3 on = ship.pose().on(at);
            Vec3 there = TakaoShape.get().nearest(on);
            if (there.distanceTo(on) <= radius) {
                any |= ship.struck(level, ship.pose().at(there), amount, by);
            }
        }
        return any;
    }

    /** Where a tail, coming round from {@code from} to {@code to} (its joints), {@code thick} and {@code under} it too, catches her; null: it doesn't. */
    @Nullable
    static Vec3 swept(TakaoEntity ship, Vec3[] from, Vec3[] to, double thick, double under) {
        if (!ship.hasDecks()) {
            return null;
        }
        for (int i = 0; i < to.length - 1; i++) {
            for (int k = 0; k <= 4; k++) {
                for (int m = 1; m <= 2; m++) {
                    double way = m * 0.5;
                    Vec3 p = from[i].lerp(to[i], way).lerp(from[i + 1].lerp(to[i + 1], way), k * 0.25);
                    Vec3 on = ship.pose().on(p);
                    if (Math.abs(on.z) > TakaoShape.HALF + thick || Math.abs(on.x) > 11.0 + thick) {
                        continue;
                    }
                    Vec3 near = TakaoShape.get().nearest(on);
                    double off = Math.hypot(near.x - on.x, near.z - on.z);
                    double above = Math.max(0.0, on.y - near.y - under);
                    if (off * off + above * above <= thick * thick) {
                        return ship.pose().at(near);
                    }
                }
            }
        }
        return null;
    }

    /** How near (blocks) a nuclear blast has to be to be the end of her outright. */
    private static final double NUCLEAR_END = 24.0;
    /** What one does to her just past that (less, further off, down to nothing at the edge of what it kills). */
    private static final float NUCLEAR_DAMAGE = 2500.0F;

    /** A nuclear blast at {@code at}, killing everything within {@code radius}: any Takao near it. */
    static void nuclear(ServerLevel level, Vec3 at, double radius, @Nullable Entity by) {
        for (TakaoEntity ship : ships(level)) {
            Vec3 on = ship.pose().on(at);
            Vec3 there = TakaoShape.get().nearest(on);
            double off = there.distanceTo(on);
            if (off <= Math.min(NUCLEAR_END, radius)) {
                ship.atomicHit(level, ship.pose().at(there), by);
            } else if (off < radius) {
                ship.struck(level, ship.pose().at(there), NUCLEAR_DAMAGE * (float) (1.0 - off / radius), by);
            }
        }
    }

    /** The Takao {@code who} is aboard: in one of her seats, or on her decks. */
    @Nullable
    public static TakaoEntity shipOf(Entity who) {
        if (count == 0) {
            return null;
        }
        if (who.getVehicle() instanceof TakaoEntity ship) {
            return ship;
        }
        for (TakaoEntity ship : ships(who.level())) {
            if (!ship.isDoomed() && ship.over(who.position())) {
                return ship;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ carried along

    /** The floor under {@code e} (its height on her, a step above its feet at most); NaN: none, all the way down. */
    static double floorUnder(TakaoPose pose, Entity e) {
        Vec3 on = pose.on(e.position());
        TakaoShape shape = TakaoShape.get();
        double h = Math.min(0.49, e.getBbWidth() * 0.5 - 0.02);
        double best = shape.floor(on.x, on.z, on.y + STEP);
        for (int i = 0; i < 4; i++) {
            double at = shape.floor(on.x + (i < 2 ? h : -h), on.z + (i % 2 == 0 ? h : -h), on.y + STEP);
            if (Double.isNaN(best) || at > best) {
                best = at;
            }
        }
        return best;
    }

    /** Whether {@code e} goes where she goes: standing on her, or no more than a jump over one of her decks. */
    public static boolean aboard(TakaoEntity ship, Entity e) {
        if (!carried(e) || !ship.hasDecks()) {
            return false;
        }
        double floor = floorUnder(ship.deckPose(), e);
        double up = ship.deckPose().on(e.position()).y;
        return !Double.isNaN(floor) && up - floor < OVER && up > -1.0;
    }

    private static boolean carried(Entity e) {
        return e.isAlive() && !e.isPassenger() && !e.noPhysics && !e.isSpectator() && e.getBbWidth() <= 6.0F && !(e instanceof PartEntity<?>)
                && !(e instanceof TakaoEntity) && !(e instanceof Projectile) && !(e instanceof LightningBolt) && !(e instanceof EmilyEntity)
                && !(e instanceof ShindenEntity) && !(e instanceof Player player && player.getAbilities().flying)
                && !(e instanceof LivingEntity living && living.isFallFlying());
    }

    /** {@code e}, aboard, goes as she's gone since her deck was last {@code from}; and it's stood on her deck, not in it. */
    public static void carry(TakaoPose from, TakaoPose to, Entity e) {
        Vec3 at = to.at(from.on(e.position()));
        e.setPos(at.x, at.y, at.z);
        settle(to, e);
    }

    /** {@code e}, if it's inside a wall or a deckhouse of hers, is put out on the open deck nearest: else it'd drop through her into the sea. */
    static boolean free(TakaoPose from, TakaoPose to, Entity e) {
        Vec3 on = from.on(e.position());
        if (!carried(e) || on.y < 4.0) {
            return false;
        }
        Vec3 open = TakaoShape.get().freed(on);
        if (open == null) {
            return false;
        }
        Vec3 at = to.at(open);
        e.setPos(at.x, at.y + 0.01, at.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0.0F;
        e.setOnGround(true);
        return true;
    }

    static void settle(TakaoPose pose, Entity e) {
        double floor = floorUnder(pose, e);
        if (Double.isNaN(floor)) {
            return;
        }
        Vec3 on = pose.on(e.position());
        double y = pose.at(on.x, floor, on.z).y;
        double under = y - e.getY();
        if (under > 0.0 || e.onGround() && under > -HOP) {
            e.setPos(e.getX(), y, e.getZ());
            if (under > 1.0E-4) {
                Vec3 v = e.getDeltaMovement();
                if (v.y < 0.0) {
                    e.setDeltaMovement(v.x, 0.0, v.z);
                }
                e.fallDistance = 0.0F;
                e.setOnGround(true);
            }
        }
    }

    /** Somebody in the water, or a boat, that she's come up against is moved out of her way. */
    public static void shoulder(TakaoEntity ship, TakaoPose pose, Entity e) {
        Vec3 on = pose.on(e.position());
        double half = TakaoShape.get().halfBeam(on.z, on.y > 2.0);
        double wide = e.getBbWidth() * 0.5;
        if (half <= 0.0 || on.y > 5.0 || on.y + e.getBbHeight() < TakaoShape.KEEL || Math.abs(on.x) >= half + wide) {
            return;
        }
        double side = on.x < 0.0 ? -1.0 : 1.0;
        Vec3 out = pose.at(side * (half + wide + 0.15), on.y, on.z);
        AABB there = e.getBoundingBox().move(out.x - e.getX(), 0.0, out.z - e.getZ());
        if (e.level().getBlockCollisions(e, there.deflate(1.0E-3)).iterator().hasNext()) {
            return;                 // (against a quay: he's left to swim for it)
        }
        e.setPos(out.x, e.getY(), out.z);
        Vec3 push = pose.out(new Vec3(side * 0.12, 0.0, 0.0));
        e.setDeltaMovement(e.getDeltaMovement().add(push.x, 0.0, push.z));
    }

    /** From a player's client: where on {@code ship} it has them. */
    static void standing(TakaoEntity ship, ServerPlayer player, Vec3 on) {
        if (!Double.isFinite(on.x) || !Double.isFinite(on.y) || !Double.isFinite(on.z) || player.isPassenger() || !ship.hasDecks()) {
            STANDING.remove(player);
            return;
        }
        // (no further off than she could have gone while the word was on its way)
        double room = 4.0 + Math.abs(ship.getSpeed()) * 0.75;
        if (TakaoShape.column(on.x, on.z) >= 0 && ship.pose().at(on).distanceToSqr(player.position()) < room * room) {
            STANDING.put(player, new Standing(ship, on, player.server.getTickCount()));
        } else {
            STANDING.remove(player);
        }
    }

    private static void placePlayers(ServerLevel level) {
        for (Iterator<Map.Entry<ServerPlayer, Standing>> i = STANDING.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<ServerPlayer, Standing> e = i.next();
            ServerPlayer player = e.getKey();
            Standing standing = e.getValue();
            if (player.server.getTickCount() - standing.at > WORD || player.isPassenger() || !player.isAlive() || !standing.ship.hasDecks()
                    || standing.ship.level() != player.level()) {
                i.remove();
            } else if (player.level() == level) {
                Vec3 at = standing.ship.pose().at(standing.on);
                player.setPos(at.x, at.y, at.z);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (count == 0 || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            placePlayers(level);        // (before everyone else is told where they are)
            return;
        }
        for (TakaoEntity ship : ships(level)) {
            TakaoPose from = ship.deckPose();
            TakaoPose to = ship.pose();
            // (at rest too: her decks rise with the waves, and what's just come aboard, not carried yet, would drop through them)
            if ((ship.tickCount + ship.getId()) % 2 == 0) {
                AABB all = new AABB(ship.position(), ship.position()).inflate(108.0, 46.0, 108.0);
                ship.round = level.getEntities(ship, all, e -> !(e instanceof ServerPlayer) && carried(e));
            }
            for (Entity e : ship.round) {
                if (e.level() != level || !carried(e)) {
                    continue;
                }
                if (aboard(ship, e)) {
                    carry(from, to, e);
                } else if (!free(from, to, e) && (e.isInWater() || e instanceof Boat)) {
                    shoulder(ship, to, e);
                }
            }
            ship.setDeckPose(to);
        }
        placePlayers(level);
    }

    // ------------------------------------------------------------------ on a player's own screen

    /** Where on her the server last had someone, and where they're drawn. */
    private static final class Aboard {
        Vec3 told;
        Vec3 on;
        @Nullable
        Vec3 shown;
    }

    private static final Map<Entity, Aboard> ABOARD = new WeakHashMap<>();

    /**
     * (Client, at the end of each tick) carries whatever's aboard along with each ship as she's drawn here: {@code me}, who
     * walks about her by their own client, exactly as she's moved; everyone else to where on her the server has them, which
     * is where they really stand, whatever lag there is between the two. The ship {@code me} is standing on; null: none.
     */
    @Nullable
    public static TakaoEntity carryOnScreen(Level level, Player me) {
        TakaoEntity mine = null;
        for (TakaoEntity ship : ships(level)) {
            TakaoPose from = ship.deckPose();
            TakaoPose to = ship.pose();
            if (ship.hasDecks()) {
                if ((ship.tickCount + ship.getId()) % 4 == 0) {
                    AABB all = new AABB(ship.position(), ship.position()).inflate(108.0, 46.0, 108.0);
                    ship.round = level.getEntities(ship, all, e -> e != me && carried(e));
                }
                TakaoPose there = ship.serverPose();
                for (Entity e : ship.round) {
                    if (e == me || e.level() != level || !carried(e)) {
                        continue;
                    }
                    if (e instanceof LivingEntity living && !e.isControlledByLocalInstance()) {
                        place(ship, there, to, living);
                    } else if (aboard(ship, e)) {
                        carry(from, to, e);
                    }
                }
                Entity body = me.getVehicle() instanceof Boat boat ? boat : me;
                if (aboard(ship, me)) {
                    carry(from, to, me);
                    mine = ship;
                } else if (free(from, to, me)) {
                    mine = ship;
                } else if (body == me ? me.isInWater() && !me.isPassenger() : body.isControlledByLocalInstance()) {
                    shoulder(ship, to, body);
                }
            }
            ship.setDeckPose(to);
        }
        return mine;
    }

    /** Someone else, where on her the server has them. */
    private static void place(TakaoEntity ship, TakaoPose there, TakaoPose to, LivingEntity e) {
        Vec3 told = e.getPositionCodec().decode(0L, 0L, 0L);
        Aboard was = ABOARD.computeIfAbsent(e, k -> new Aboard());
        if (!told.equals(was.told)) {
            was.told = told;
            was.on = there.on(told);        // (word of her comes with word of them: she was there as they were)
        }
        double floor = TakaoShape.get().floor(was.on.x, was.on.z, was.on.y + STEP);
        if (Double.isNaN(floor) || was.on.y - floor >= OVER || was.on.y < -1.0) {
            was.shown = null;
            return;
        }
        Vec3 before = was.shown;
        was.shown = before == null || before.distanceToSqr(was.on) > 25.0 ? was.on : before.lerp(was.on, 0.4);
        Vec3 at = to.at(was.shown);
        e.setPos(at.x, at.y, at.z);
        e.fallDistance = 0.0F;
        // (they're walking by how they move about her, not by how she carries them)
        double walked = before == null ? 0.0 : Math.hypot(was.shown.x - before.x, was.shown.z - before.z);
        e.walkAnimation.setSpeed((float) Math.min(1.0, walked * 4.0));
    }

    // ------------------------------------------------------------------ blown up

    /** Any ordinary explosion against her hurts her where it is (her own shells and what blows up in her don't go by this). */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (count == 0 || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = event.getExplosion().getPosition();
        float power = ((ExplosionAccessor) event.getExplosion()).godzillaminusone$radius();
        for (TakaoEntity ship : ships(level)) {
            if (ship.isDoomed()) {
                continue;
            }
            Vec3 on = ship.pose().on(at);
            double off = TakaoShape.get().nearest(on).distanceTo(on);
            if (off < power * 1.5) {
                ship.struck(level, at, (float) (power * power * 4.0 * (1.0 - off / (power * 1.5) * 0.7)), event.getExplosion().getIndirectSourceEntity());
            }
        }
    }

    private TakaoDecks() {
    }
}
