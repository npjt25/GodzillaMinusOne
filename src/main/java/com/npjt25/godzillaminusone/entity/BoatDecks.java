package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.BoatDeckPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Being aboard the Shinsei Maru: her decks as something to stand and walk on as she sails, turns and rides the waves.
 *
 * <p>All through a tick, whoever moves about her moves against her decks as they lay at the end of the last one (so
 * nobody walks into, or falls through, a deck that's moving). Then, once everyone's moved, she and all aboard go together
 * to where she lies now: {@code now.at(then.on(place))}. Nobody's given her speed, so none of it builds up; whoever goes
 * over her side takes it with them, once.</p>
 *
 * <p>A player's own client walks them about her; it tells the server where <em>on her</em> they are, the server has them
 * there and tells everyone else the same. Where on her is the same however far behind one side is.</p>
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class BoatDecks {
    /** What's no more than this under a deck is put up on it. */
    static final double STEP = 0.35;
    /** What's no more than this over it stays with it as it drops. */
    private static final double HOP = 0.12;
    /** Whoever's no higher than this over a deck goes along with her: jumping, they land where they jumped. */
    private static final double OVER = 3.0;
    /** How long word of where someone is on her is good for (ticks). */
    private static final int WORD = 8;

    private static final Map<Level, List<ShinseiMaruEntity>> BOATS = new ConcurrentHashMap<>();

    private record Standing(ShinseiMaruEntity boat, Vec3 on, int at) {
    }

    private static final Map<ServerPlayer, Standing> STANDING = new WeakHashMap<>();

    static void add(ShinseiMaruEntity boat) {
        List<ShinseiMaruEntity> there = BOATS.computeIfAbsent(boat.level(), l -> new CopyOnWriteArrayList<>());
        if (!there.contains(boat)) {
            there.add(boat);
        }
    }

    static void remove(ShinseiMaruEntity boat) {
        BOATS.computeIfPresent(boat.level(), (level, there) -> {
            there.remove(boat);
            return there.isEmpty() ? null : there;
        });
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            BOATS.remove(level);
        }
    }

    private static List<ShinseiMaruEntity> boats(Level level) {
        return BOATS.isEmpty() ? List.of() : BOATS.getOrDefault(level, List.of());
    }

    // ------------------------------------------------------------------ solid

    /** {@code asking} is about to look round it, in {@code box}: any boat there has her decks laid level under its feet. */
    public static void lay(Level level, @Nullable Entity asking, AABB box) {
        for (ShinseiMaruEntity boat : boats(level)) {
            if (box.getXsize() < 32.0 && box.distanceToSqr(boat.position()) < 12.0 * 12.0) {
                boat.layDecks(asking);
            }
        }
    }

    /** Whether {@code e} is on or against one of them. */
    public static boolean near(Entity e) {
        for (ShinseiMaruEntity boat : boats(e.level())) {
            Vec3 on = boat.deckPose().on(e.position());
            if (!Double.isNaN(floorUnder(boat, on, e)) || onLadder(on)) {
                return true;
            }
        }
        return false;
    }

    /** The deck under {@code e}, who's at {@code on} on her: its height, no more than a step above its feet; NaN: none. */
    static double floorUnder(ShinseiMaruEntity boat, Vec3 on, Entity e) {
        // (only just leaning over a higher deck beside it isn't being on that one)
        // (and falling fast, it may have gone past one since the last tick: that one's still the one it's on)
        double from = boat.deckPose().on(new Vec3(e.xo, e.yo, e.zo)).y + 0.02;
        double here = boat.floor(on.x, on.z, 0.0, Math.max(on.y + STEP, from));
        double edge = boat.floor(on.x, on.z, e.getBbWidth() * 0.5 - 0.02, on.y + 0.15);
        return Double.isNaN(here) ? edge : Double.isNaN(edge) ? here : Math.max(here, edge);
    }

    private static boolean carried(Entity e) {
        return TakaoDecks.carried(e) && !(e instanceof ShinseiMaruEntity);
    }

    /** Whether {@code e} goes where she goes: on her decks, no more than a jump above them, or holding on to a ladder. */
    public static boolean aboard(ShinseiMaruEntity boat, Entity e) {
        if (!carried(e)) {
            return false;
        }
        Vec3 on = boat.deckPose().on(e.position());
        double floor = floorUnder(boat, on, e);
        return !Double.isNaN(floor) && on.y - floor < OVER || holdingLadder(e, on);
    }

    // ------------------------------------------------------------------ ladders

    /** Up against her boarding ladders (either side) or the one up the back of her cabin. */
    static boolean onLadder(Vec3 on) {
        double beam = ShinseiMaruEntity.halfBeam(ShinseiMaruEntity.LADDER);
        double s = Math.abs(on.x);
        return Math.abs(on.z - ShinseiMaruEntity.LADDER) <= 0.6 && s >= beam - 0.4 && s <= beam + 1.0
                && on.y >= -1.5 && on.y <= ShinseiMaruEntity.DECK + 0.5
                || Math.abs(on.x - ShinseiMaruEntity.ROOF_LADDER) <= 0.45 && on.z <= ShinseiMaruEntity.WHEELHOUSE_AFT + 0.1
                && on.z >= ShinseiMaruEntity.WHEELHOUSE_AFT - 0.9 && on.y >= ShinseiMaruEntity.AFT_DECK - 0.3 && on.y <= ShinseiMaruEntity.ROOF + 0.5;
    }

    private static boolean holdingLadder(Entity e, Vec3 on) {
        return e instanceof LivingEntity && (e.horizontalCollision || e.isShiftKeyDown()) && onLadder(on);
    }

    /** You climb them as you would any ladder: walking into one climbs, sneaking holds on. */
    private static void climb(ShinseiMaruEntity boat, Entity e) {
        if (!(e instanceof LivingEntity living) || !onLadder(boat.deckPose().on(e.position()))) {
            return;
        }
        living.resetFallDistance();
        Vec3 v = living.getDeltaMovement();
        double vy = living.isShiftKeyDown() ? Math.max(v.y, 0.0) : living.horizontalCollision ? 0.2 : Math.max(v.y, -0.15);
        living.setDeltaMovement(v.x, vy, v.z);
    }

    // ------------------------------------------------------------------ carried along

    /** {@code e}, whom this side moves, after a tick in which she went from {@code from} to {@code to}. */
    private static void move(ShinseiMaruEntity boat, TakaoPose from, TakaoPose to, Entity e) {
        Vec3 at = e.position();
        boolean was = boat.carrying.remove(e.getId());
        if (aboard(boat, e)) {
            Vec3 now = to.at(boat.behindRailing(from.on(new Vec3(e.xo, e.yo, e.zo)), from.on(at), e.getBbWidth() * 0.5));
            e.setPos(now.x, now.y, now.z);
            settle(boat, to, e);
            boat.carrying.add(e.getId());
        } else if (was && carried(e) && !e.onGround() && !e.isInWater()) {
            // over her side: they leave with the way she had on, and it's theirs from here
            e.setDeltaMovement(e.getDeltaMovement().add(to.at(from.on(at)).subtract(at).multiply(1.0, 0.0, 1.0)));
        }
        if (carried(e)) {
            keepOut(boat, from, to, at, e);
        }
    }

    /** Stood on her deck: neither in it nor, as it drops away under them, over it. */
    private static void settle(ShinseiMaruEntity boat, TakaoPose pose, Entity e) {
        Vec3 on = pose.on(e.position());
        double floor = floorUnder(boat, on, e);
        if (Double.isNaN(floor)) {
            return;
        }
        double y = pose.at(on.x, floor, on.z).y;
        double under = y - e.getY();
        if (!(under > 0.0 || e.onGround() && under > -HOP)) {
            return;
        }
        if (under > 0.05 && e.level().getBlockCollisions(e, e.getBoundingBox().move(0.0, under, 0.0).deflate(1.0E-3)).iterator().hasNext()) {
            return;                 // (a bridge or a cave's roof over her: not up through that)
        }
        e.setPos(e.getX(), y, e.getZ());
        if (under > 1.0E-4) {
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x, Math.max(0.0, v.y), v.z);
            e.setOnGround(true);
        }
        e.resetFallDistance();
    }

    /**
     * Whoever's come to be inside her is put out the nearest way: from in her cabin, onto the deck round it; from in her
     * hull (in the water, as she bears down on them), out over her side. Looked for along the way they went on her since
     * the last tick, not only where they ended up.
     */
    private static void keepOut(ShinseiMaruEntity boat, TakaoPose from, TakaoPose to, Vec3 before, Entity e) {
        Vec3 now = to.on(e.position());
        Vec3 was = from.on(before);
        if (Math.abs(now.x) > 4.0 || Math.abs(now.z) > 11.0) {
            return;
        }
        double half = e.getBbWidth() * 0.5;
        int steps = Math.max(1, (int) Math.ceil(was.distanceTo(now) / 0.25));
        for (int i = 1; i <= steps; i++) {
            Vec3 on = was.lerp(now, i / (double) steps);
            Vec3 out = boat.outOf(on, half, e.getBbHeight());
            if (out == null) {
                continue;
            }
            Vec3 at = to.at(out);
            AABB there = e.getBoundingBox().move(at.x - e.getX(), at.y - e.getY(), at.z - e.getZ()).deflate(1.0E-3);
            if (!e.level().getBlockCollisions(e, there).iterator().hasNext()) {     // (against a quay: left to swim for it)
                e.setPos(at.x, at.y, at.z);
            }
            return;
        }
    }

    // ------------------------------------------------------------------ on the server

    /** From a player's client: where on {@code boat} it has them. */
    public static void standing(ShinseiMaruEntity boat, ServerPlayer player, Vec3 on) {
        // (no further off than she could have gone while the word was on its way)
        double room = 4.0 + boat.getDeltaMovement().horizontalDistance() * 15.0;
        if (Double.isFinite(on.x) && Double.isFinite(on.y) && Double.isFinite(on.z) && !player.isPassenger() && Math.abs(on.y) < 8.0
                && (!Double.isNaN(boat.floor(on.x, on.z, 0.3, on.y + STEP)) || onLadder(on))
                && boat.pose().at(on).distanceToSqr(player.position()) < room * room) {
            STANDING.put(player, new Standing(boat, on, player.server.getTickCount()));
        } else {
            STANDING.remove(player);
        }
    }

    private static void placePlayers(ServerLevel level) {
        for (Iterator<Map.Entry<ServerPlayer, Standing>> i = STANDING.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<ServerPlayer, Standing> entry = i.next();
            ServerPlayer player = entry.getKey();
            Standing standing = entry.getValue();
            if (player.server.getTickCount() - standing.at > WORD || player.isPassenger() || !player.isAlive() || standing.boat.isRemoved()
                    || standing.boat.level() != player.level() || player.isSpectator() || player.getAbilities().flying) {
                i.remove();
            } else if (player.level() == level) {
                Vec3 at = standing.boat.pose().at(standing.on);
                player.setPos(at.x, at.y, at.z);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (!(event.level instanceof ServerLevel level) || boats(level).isEmpty()) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            placePlayers(level);        // (before everyone else is told where they are)
            return;
        }
        for (ShinseiMaruEntity boat : boats(level)) {
            carryAll(level, boat);
        }
        placePlayers(level);
    }

    private static void carryAll(ServerLevel level, ShinseiMaruEntity boat) {
        TakaoPose from = boat.deckPose();
        TakaoPose to = boat.pose();
        boolean jumped = to.pos().distanceToSqr(from.pos()) > 16.0;     // (put somewhere else altogether: she goes alone)
        Map<Integer, Vec3> aboard = new HashMap<>();
        for (Entity e : level.getEntities(boat, boat.getBoundingBox().inflate(9.0, 4.0, 9.0), BoatDecks::carried)) {
            if (e instanceof ServerPlayer player) {
                Standing standing = STANDING.get(player);
                if (standing != null && standing.boat == boat) {
                    aboard.put(e.getId(), standing.on);
                }
                continue;
            }
            if (!jumped) {
                move(boat, from, to, e);
                climb(boat, e);
            }
            if (e instanceof LivingEntity && boat.carrying.contains(e.getId())) {
                aboard.put(e.getId(), to.on(e.position()));
            }
        }
        boat.setDeckPose(to);
        boat.crew = aboard.size();
        if (!aboard.isEmpty()) {
            ModNetwork.sendNear(level, boat.position(), 160.0, new BoatDeckPacket(boat.getId(), aboard));
        }
    }

    // ------------------------------------------------------------------ on a player's own screen

    /** Where on her the server last had someone, when it said so, and where they're drawn. */
    static final class Seen {
        Vec3 told;
        Vec3 shown;
        int at;
    }

    /** From the server: where on her everybody is. */
    public static void told(ShinseiMaruEntity boat, Map<Integer, Vec3> aboard) {
        aboard.forEach((id, on) -> {
            Seen seen = boat.seen.computeIfAbsent(id, k -> new Seen());
            seen.told = on;
            seen.at = boat.tickCount;
        });
    }

    /**
     * (Client, at the end of each tick) carries whatever's aboard each boat along with her: {@code me}, who walks about
     * her by their own client, exactly as she's moved; everyone else to where on her the server has them. The boat
     * {@code me} is aboard; null: none.
     */
    @Nullable
    public static ShinseiMaruEntity carryOnScreen(Level level, Player me) {
        ShinseiMaruEntity mine = null;
        for (ShinseiMaruEntity boat : boats(level)) {
            TakaoPose from = boat.deckPose();
            TakaoPose to = boat.pose();
            boolean jumped = to.pos().distanceToSqr(from.pos()) > 16.0;
            for (Iterator<Map.Entry<Integer, Seen>> i = boat.seen.entrySet().iterator(); i.hasNext(); ) {
                Map.Entry<Integer, Seen> entry = i.next();
                Seen seen = entry.getValue();
                Entity e = level.getEntity(entry.getKey());
                if (boat.tickCount - seen.at > WORD || e == null) {
                    i.remove();
                } else if (e != me && !e.isPassenger()) {
                    Vec3 before = seen.shown;
                    seen.shown = before == null || before.distanceToSqr(seen.told) > 9.0 ? seen.told : before.lerp(seen.told, 0.5);
                    Vec3 at = to.at(seen.shown);
                    e.setPos(at.x, at.y, at.z);
                    e.resetFallDistance();
                    if (e instanceof LivingEntity living) {
                        // (they're walking by how they move about her, not by how she carries them)
                        double walked = before == null ? 0.0 : Math.hypot(seen.shown.x - before.x, seen.shown.z - before.z);
                        living.walkAnimation.setSpeed((float) Math.min(1.0, walked * 4.0));
                    }
                }
            }
            if (!jumped && !me.isPassenger()) {
                move(boat, from, to, me);
                climb(boat, me);
                if (boat.carrying.contains(me.getId())) {
                    me.setYRot(me.getYRot() + net.minecraft.util.Mth.wrapDegrees(to.yaw() - from.yaw()));
                    mine = boat;
                }
            }
            boat.setDeckPose(to);
        }
        return mine;
    }

    /** (For the game tests) everyone on her that isn't seated. */
    static List<Entity> aboard(ShinseiMaruEntity boat) {
        List<Entity> all = new ArrayList<>();
        for (int id : boat.carrying) {
            Entity e = boat.level().getEntity(id);
            if (e != null) {
                all.add(e);
            }
        }
        return all;
    }

    private BoatDecks() {
    }
}
