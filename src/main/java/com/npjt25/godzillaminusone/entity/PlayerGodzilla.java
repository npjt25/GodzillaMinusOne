package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.GodzillaMovePacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A player playing as Godzilla (with Walkers, mod id "walkers", or ReMorphed, "remorphed", both by To_Craft; their
 * API is looked up in compat.Shapes), server side. Walkers gives them his size and
 * draws him in their place; this gives them his moves, on their own keys (client.PlayerGodzillaControls), each with
 * his own animation (seen by everyone) and his own blows, as the mob deals them:
 *
 * <ul>
 *   <li>{@link Move#TAIL_WHIP}: the spin, its tail sweeping round him and then snapping, knocking away what's built
 *       round him (low down).</li>
 *   <li>{@link Move#SCRATCH}: a claw swipe, right then left: it hurts and flings whatever is in front of him, and tears
 *       through what's built there.</li>
 *   <li>{@link Move#BITE}: his jaws, where he's looking (in the water, his swimming bite).</li>
 *   <li>{@link Move#ROAR}: heard thousands of blocks away; whatever is near cowers (Weakness and Slowness).</li>
 *   <li>{@link Move#ATOMIC_BREATH}: the whole charge as the mob does it (the plates lighting up one by one, the
 *       in-breath; he stands his ground meanwhile), then the beam, where he's looking, and the nuclear blast where it
 *       lands, flattening and all, and his roar as the beam dies out: he can't move from the start of the charge to the
 *       end of that roar. Then the breath needs to recharge (atomicBreathCooldown, 3 minutes).</li>
 *   <li>{@link Move#TAIL_STRIKE} (playing as Godzilla Minus Zero): the plate at the tip of his tail punches up and glows,
 *       then the spin and whip, twice as hard as the tail whip: whatever it hits is destroyed, every block in its sweep
 *       too. As Minus Zero, his breath is Minus Zero's (its second blast, both blasts twice as big), and every reach of
 *       his is twice Minus One's.</li>
 *   <li>Each move is also a command: /godzilla tailwhip, scratch, bite, roar, breath, tailstrike (GodzillaCommands).</li>
 *   <li>Walking, he destroys what's in his way (at walkBreaksFromY, 60, or above) and crushes footprints (playable
 *       section of the config).
 *       Whatever interrupts him (changing back, dying, respawning, changing dimension, logging out) frees him.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerGodzilla {
    public enum Move {
        TAIL_WHIP("spin_whip", 44), SCRATCH("swipe_right", 22), BITE("bite", 20), ROAR("roar", 60),
        ATOMIC_BREATH(null, GodzillaEntity.CHARGE_LENGTH),
        /** Minus Zero's alone: the tip of his tail punched up and glowing for 1 s, then the whip, twice as hard. */
        TAIL_STRIKE("tail_strike", 64),
        /**
         * Minus Zero's alone: his Full Power Atomic Breath (every fin lit, one beam half as wide again, its blast 2.5
         * times his own; then his burns), and not again for 3 minutes (its own recharge: his ordinary breath's is apart).
         */
        FULL_POWER(null, GodzillaEntity.BEAM_END_TICK + GodzillaEntity.ROAR_TICKS),
        /**
         * His stomp (the Godzilla -0.0 add-on's, his right foot and his left by turns; Config updatedStomps off: his old
         * one): the blow where the foot comes down, as it does.
         */
        STOMP("stomp_1", 70),
        /** Minus Zero's alone: his second and third roars from the add-on (his Roar key's is the first). */
        ROAR_2("roar_2", 60), ROAR_3("roar_3", 60);

        /** The animation it plays (the scratch alternates with "swipe_left"; the bite is "swim_bite" in the water). */
        @Nullable
        public final String animation;
        /** Ticks before he can make another move. */
        public final int length;

        Move(@Nullable String animation, int length) {
            this.animation = animation;
            this.length = length;
        }
    }

    /** Rooted while he charges his breath (it's what the mob does too). */
    private static final UUID ROOTED_ID = UUID.fromString("5d2f6e64-27a8-4f61-9a34-3c1b5b6c9e21");
    private static final AttributeModifier ROOTED = new AttributeModifier(ROOTED_ID, "Godzilla charging his atomic breath", -1.0,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final String BREATH_READY = GodzillaMinusOne.MODID + ":BreathReady";
    private static final String FULL_POWER_READY = GodzillaMinusOne.MODID + ":FullPowerReady";
    private static final double BEAM_REACH = 220.0;
    /** How high above his feet the tail sweeping round takes buildings. */
    private static final int TAIL_HEIGHT = 10;

    private static final Map<UUID, State> STATES = new HashMap<>();

    /** One player's moves in progress. */
    private static final class State {
        int busyUntil;
        /** The last move made, and when (the player's ticks): for the in-game checks. */
        @Nullable
        Move last;
        int lastAt = -1;
        boolean leftSwipe;
        /** Which foot his last stomp was (they take turns). */
        boolean rightFoot;
        int charge = -1;
        /** The charge under way is his Full Power breath. */
        boolean fullPower;
        @Nullable
        Vec3 blastAt;
        final List<Pending> pending = new ArrayList<>();
    }

    /** A blow landing a few ticks into its animation. */
    private record Pending(int at, Runnable blow) {
    }

    /** Whether {@code player} is playing as Godzilla. */
    public static boolean isGodzilla(Player player) {
        return Shapes.godzillaOf(player) != null;
    }

    /** Whether {@code player} is playing as Godzilla Minus Zero (who has the tail strike). */
    public static boolean canTailStrike(Player player) {
        GodzillaEntity shape = Shapes.godzillaOf(player);
        return shape != null && shape.tailStrikes();
    }

    /** Whether {@code player} plays as a Godzilla with a Full Power Atomic Breath (Minus Zero). */
    /** Whether {@code player} has Minus Zero's other two roars (as him, with Config minusZeroRoarVariants on). */
    public static boolean canRoarVariants(Player player) {
        return Shapes.godzillaOf(player) instanceof GodzillaMinusZeroEntity && Config.ANIM_MINUS_ZERO_ROARS.get();
    }

    /**
     * Whether {@code player} has a second roar: Minus Zero's challenge (as above), or as Minus One his entrance roar (the
     * one he rises out of the ground with, animation.gojira.roar2).
     */
    public static boolean canRoar2(Player player) {
        GodzillaEntity shape = Shapes.godzillaOf(player);
        return shape != null && (!(shape instanceof GodzillaMinusZeroEntity) || Config.ANIM_MINUS_ZERO_ROARS.get());
    }

    /** Minus One's entrance roar, played by a player as him (its length: the animation's 4.8 s). */
    public static final String ENTRANCE_ROAR = "entrance_roar";
    private static final int ENTRANCE_ROAR_TICKS = 96;

    public static boolean canFullPower(Player player) {
        GodzillaEntity shape = Shapes.godzillaOf(player);
        return shape != null && shape.hasFullPower();
    }

    /** Ticks until {@code player}'s Full Power breath is theirs again (3 minutes after the last). */
    public static int fullPowerCooldown(ServerPlayer player) {
        long ready = player.getPersistentData().getLong(FULL_POWER_READY);
        return (int) Math.max(0L, ready - player.serverLevel().getGameTime());
    }

    /** For the in-game checks: {@code player}'s Full Power breath ready again now. */
    public static void rechargeFullPower(ServerPlayer player) {
        player.getPersistentData().remove(FULL_POWER_READY);
    }

    /** How much bigger than Minus One the Godzilla {@code player} plays as is (Minus Zero: twice). */
    static double scale(Player player) {
        GodzillaEntity shape = Shapes.godzillaOf(player);
        return shape != null ? shape.bodyScale() : 1.0;
    }

    /** For the in-game checks: the last move {@code player} made (null: none yet), and when (their ticks; -1: never). */
    @Nullable
    public static Move lastMove(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.last;
    }

    public static int lastMoveAt(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? -1 : state.lastAt;
    }

    /** For the in-game checks: {@code player}'s atomic breath ready again now. */
    public static void rechargeBreath(ServerPlayer player) {
        player.getPersistentData().remove(BREATH_READY);
    }

    /** Ticks until {@code player}'s atomic breath is ready again. */
    public static int breathCooldown(ServerPlayer player) {
        long ready = player.getPersistentData().getLong(BREATH_READY);
        return (int) Math.max(0L, ready - player.serverLevel().getGameTime());
    }

    /**
     * A key pressed (client.PlayerGodzillaControls) or a /godzilla command: the move, if he's Godzilla and free to make
     * it (the tail strike: if he's Minus Zero). Returns whether he made it.
     */
    public static boolean use(ServerPlayer player, Move move) {
        GodzillaEntity shape = Shapes.godzillaOf(player);
        boolean zero = shape instanceof GodzillaMinusZeroEntity;
        boolean roars = zero && Config.ANIM_MINUS_ZERO_ROARS.get();
        if (!player.isAlive() || player.isSpectator() || shape == null || move == Move.TAIL_STRIKE && !shape.tailStrikes()
                || move == Move.FULL_POWER && !shape.hasFullPower() || move == Move.ROAR_3 && !roars || move == Move.ROAR_2 && zero && !roars) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        if (player.tickCount < state.busyUntil || state.charge >= 0) {
            return false;
        }
        double s = shape.bodyScale();
        String animation = move.animation;
        int swipeLength = -1;
        switch (move) {
            case TAIL_WHIP -> {
                if (zero ? Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get() : Config.ANIM_MINUS_ONE_TAIL_SWIPE.get()) {
                    // the Godzilla -0.0 add-on's tail swipe, as the mob's: his body round on the foot he pivots on
                    // (drawn so on every client; the player's own view stays put), his tail hitting where it goes
                    boolean left = swipe(state, player, zero, s, 0, false);
                    animation = left ? SWIPE_LEFT : SWIPE_RIGHT;
                    swipeLength = TailWhip.LEAD_IN + TailWhip.ticks(zero) + 4;
                    break;
                }
                later(state, player, zero ? TailWhip.minusZeroTicks(17) : 17, () -> tailSweep(player, 0.0, 30.0 * s, 0.4F, 0.7F));
                if (!shape.tailStrikes()) {
                    // (as Minus One, his tail attack cuts off King Ghidorah's left head; Minus Zero's tail strike does)
                    later(state, player, 17, () -> GodzillaEntity.tailCutsHead(level, player.position(), 38.0 * s));
                }
                if (zero) {
                    swipeLength = TailWhip.minusZeroTicks(move.length);
                }
                later(state, player, zero ? TailWhip.minusZeroTicks(26) : 26, () -> tailSweep(player, 30.0 * s, 38.0 * s, 0.35F, 1.0F));
            }
            case TAIL_STRIKE -> {
                if (Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get()) {
                    // the plate at the tip of his tail punched up and lit, then the add-on's tail swipe as the strike
                    // (twice as hard, destroying whatever it hits), the plate lit through it
                    int glow = GodzillaEntity.strikeGlowTicks();
                    boolean left = swipe(state, player, true, s, glow, true);
                    later(state, player, glow, () -> ModNetwork.sendNear(level, player.position(), 512.0,
                            new GodzillaMovePacket(player.getId(), Move.TAIL_STRIKE.ordinal(), breathCooldown(player), left ? SWIPE_LEFT : SWIPE_RIGHT)));
                    animation = STRIKE_GLOW;
                    swipeLength = glow + TailWhip.LEAD_IN + TailWhip.ticks(true) + 4;
                    break;
                }
                float power = GodzillaEntity.TAIL_STRIKE_POWER;
                later(state, player, TailWhip.minusZeroTicks(37), () -> tailStrike(player, 0.0, 30.0 * s, 0.4F * power, 1.2F));
                later(state, player, TailWhip.minusZeroTicks(37), () -> GodzillaEntity.tailCutsHead(level, player.position(), 38.0 * s));
                swipeLength = TailWhip.minusZeroTicks(move.length);
                later(state, player, TailWhip.minusZeroTicks(46), () -> tailStrike(player, 30.0 * s, 38.0 * s, 0.35F * power, 1.5F));
            }
            case SCRATCH -> {
                state.leftSwipe = !state.leftSwipe;
                double side = state.leftSwipe ? 1.0 : -1.0;
                if (Config.ANIM_SCRATCHES.get()) {
                    // the add-on's scratches: his right hand's (scratch_2), then his left's (scratch_1)
                    animation = state.leftSwipe ? "scratch_2" : "scratch_1";
                    later(state, player, GodzillaEntity.SCRATCH_HIT, () -> scratch(player, side, true));
                } else {
                    animation = state.leftSwipe ? "swipe_right" : "swipe_left";
                    later(state, player, 10, () -> scratch(player, side, false));
                }
            }
            case STOMP -> {
                state.rightFoot = !state.rightFoot;
                double side = state.rightFoot ? 1.0 : -1.0;
                if (Config.ANIM_STOMPS.get()) {
                    animation = state.rightFoot ? "stomp_1" : "stomp_2";
                    later(state, player, GodzillaEntity.STOMP_HIT, () -> stompDown(player, at(player, side * GodzillaEntity.STOMP_FOOT_SIDE * s, 0.4 * s,
                            GodzillaEntity.STOMP_FOOT_FORWARD * s)));
                } else {
                    animation = "stomp";
                    later(state, player, 28, () -> stompDown(player, at(player, GodzillaEntity.FOOT_SIDE * s, 0.4 * s,
                            GodzillaEntity.FOOT_FORWARD * s)));
                }
            }
            case BITE -> {
                if (player.isInWater()) {
                    animation = "swim_bite";
                }
                later(state, player, 10, () -> bite(player));
            }
            case ROAR, ROAR_2, ROAR_3 -> {
                if (move == Move.ROAR_2 && !zero) {
                    // Minus One's entrance roar: rising up, his head thrown back (animation.gojira.roar2), its own roar
                    animation = ENTRANCE_ROAR;
                    swipeLength = ENTRANCE_ROAR_TICKS;
                    roar(player, ModSounds.GODZILLA_ROAR2.get());
                } else if (roars) {
                    // Minus Zero's roars from the add-on: their sound as their jaws open
                    int i = move == Move.ROAR ? 0 : move == Move.ROAR_2 ? 1 : 2;
                    animation = GodzillaMinusZeroEntity.ROARS[i];
                    SoundEvent sound = GodzillaMinusZeroEntity.roarSound(i);
                    later(state, player, GodzillaMinusZeroEntity.ROAR_SOUND_AT[i], () -> roar(player, sound));
                } else {
                    roar(player, ModSounds.GODZILLA_ROAR.get());
                }
            }
            case ATOMIC_BREATH -> {
                int cooldown = breathCooldown(player);
                if (cooldown > 0) {
                    player.displayClientMessage(Component.translatable("message." + GodzillaMinusOne.MODID + ".breath_recharging",
                            cooldown / 1200, String.format("%02d", cooldown / 20 % 60)), true);
                    ModNetwork.send(player, new GodzillaMovePacket(player.getId(), -1, cooldown));
                    return false;
                }
                state.charge = 0;
                state.fullPower = false;
                shape.setShapeFullPower(false);
                root(player, true);
            }
            case FULL_POWER -> {
                int wait = fullPowerCooldown(player);
                if (wait > 0) {
                    player.displayClientMessage(Component.translatable("message." + GodzillaMinusOne.MODID + ".full_power_recharging",
                            wait / 1200, String.format("%02d", wait / 20 % 60)), true);
                    return false;
                }
                state.charge = 0;
                state.fullPower = true;
                shape.setShapeFullPower(true);
                root(player, true);
            }
        }
        int length = move == Move.ATOMIC_BREATH || move == Move.FULL_POWER ? shape.chargeLength() : swipeLength > 0 ? swipeLength : move.length;
        state.busyUntil = player.tickCount + length;
        state.last = move;
        state.lastAt = player.tickCount;
        int cooldown = move == Move.ATOMIC_BREATH ? Config.ATOMIC_BREATH_COOLDOWN.get() * 20 + length : breathCooldown(player);
        if (move == Move.ATOMIC_BREATH) {
            player.getPersistentData().putLong(BREATH_READY, level.getGameTime() + cooldown);
        }
        if (move == Move.FULL_POWER) {
            player.getPersistentData().putLong(FULL_POWER_READY, level.getGameTime() + GodzillaEntity.FULL_POWER_COOLDOWN + length);
        }
        // everyone who can see him sees the move (and he gets his breath's recharge time)
        GodzillaMovePacket packet = new GodzillaMovePacket(player.getId(), move.ordinal(), cooldown, animation);
        ModNetwork.sendNear(level, player.position(), 512.0, packet);
        return true;
    }

    /**
     * His tail swipe (the add-on's, as the mob's: his body round on the foot he pivots on, drawn so on every client, the
     * player's own view staying put; his tail hitting where it goes), {@code delay} ticks from now, round the other way
     * from his last; {@code strike}: as Minus Zero's tail strike. Roots him till it's over. Returns whether it's to his left.
     */
    private static boolean swipe(State state, ServerPlayer player, boolean zero, double s, int delay, boolean strike) {
        state.leftSwipe = !state.leftSwipe;
        boolean left = state.leftSwipe;
        int ticks = TailWhip.ticks(zero);
        Swipe swipe = new Swipe(TailWhip.path(zero, left), player, s, ticks, player.tickCount + delay + TailWhip.LEAD_IN, strike);
        for (int k = 0; k <= ticks; k++) {
            later(state, player, delay + TailWhip.LEAD_IN + k, () -> swipe.tick(player));
        }
        root(player, true);
        later(state, player, delay + TailWhip.LEAD_IN + ticks + 1, () -> root(player, false));
        return left;
    }

    private static void later(State state, ServerPlayer player, int delay, Runnable blow) {
        state.pending.add(new Pending(player.tickCount + delay, blow));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.isAlive() && isGodzilla(player)) {
            if (player.tickCount % 10 == 0) {
                // (his radiation: fish, squid and the like close to him die, as near the mob)
                GodzillaEntity.irradiateSeaLife(player.serverLevel(), player, player.position().add(0.0, 4.0 * scale(player), 0.0),
                        GodzillaEntity.SEA_LIFE_RADIUS * scale(player));
            }
            stomp(player);
        }
        State state = STATES.get(player.getUUID());
        if (state == null || state.charge < 0) {
            // never left rooted by a breath that isn't going on (changed back, died, logged out mid-charge...)
            root(player, false);
        }
        if (state == null) {
            return;
        }
        if (!player.isAlive() || !isGodzilla(player)) {
            // (changed back, or died: whatever he was doing stops)
            stop(player, state);
            return;
        }
        for (Iterator<Pending> it = state.pending.iterator(); it.hasNext(); ) {
            Pending pending = it.next();
            if (player.tickCount >= pending.at()) {
                it.remove();
                pending.blow().run();
            }
        }
        if (state.charge >= 0) {
            tickBreath(player, state);
        }
    }

    /** Where each player playing as him was a moment ago, and how many strides he's taken (left foot, right foot). */
    private static final Map<UUID, Vec3> LAST_POSITION = new HashMap<>();
    private static final Map<UUID, Integer> STRIDES = new HashMap<>();

    /**
     * Walking as him, he destroys whatever he walks into at walkBreaksFromY (60) or above, ground and all, as the mob does
     * (nothing below it; if breaksBlocks is on and the player may build here), and crushes a footprint where each foot
     * comes down.
     */
    private static void stomp(ServerPlayer player) {
        if (player.tickCount % 4 != 0) {
            return;
        }
        Vec3 now = player.position();
        Vec3 before = LAST_POSITION.put(player.getUUID(), now);
        if (before == null || !mayDestroy(player)) {
            return;
        }
        Vec3 moved = new Vec3(now.x - before.x, 0.0, now.z - before.z);
        if (moved.lengthSqr() < 0.15 * 0.15) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 dir = moved.normalize();
        AABB box = player.getBoundingBox().expandTowards(dir.x * 3.0, 0.0, dir.z * 3.0).inflate(1.0, 0.0, 1.0);
        // (what's built, wherever it stands, under his feet too; and the ground and trees he walks into, from walkBreaksFromY up)
        Destruction.trample(level, player, box, Mth.floor(box.maxY), false, 300 * (int) Math.round(scale(player) * scale(player)), null);
        // every couple of seconds' walking, a foot comes down: a footprint crushed where it lands
        int strides = STRIDES.merge(player.getUUID(), 1, Integer::sum);
        if (strides % 4 == 0 && player.onGround() && Config.PLAYER_GODZILLA_FOOTPRINTS.get() && Config.FOOTPRINTS.get()) {
            double s = scale(player);
            double side = ((strides / 4) % 2 == 0 ? GodzillaEntity.FOOT_SIDE : -GodzillaEntity.FOOT_SIDE) * s;
            float yaw = player.yBodyRot;
            Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw);
            Vec3 foot = now.add(fwd.scale(GodzillaEntity.FOOT_FORWARD * s)).add(-fwd.z * side, 0.0, fwd.x * side);
            Destruction.footprint(level, player, foot, yaw, GodzillaEntity.FOOT_HALF_WIDTH * s, GodzillaEntity.FOOT_HALF_LENGTH * s);
        }
    }

    /**
     * Whether, playing as him, {@code player} may break blocks: playerGodzillaBreaksBlocks and breaksBlocks on, the
     * mobGriefing gamerule on, and they may build here (not in adventure mode, not in spawn protection).
     */
    static boolean mayDestroy(ServerPlayer player) {
        return Config.PLAYER_GODZILLA_BREAKS_BLOCKS.get() && Config.GODZILLA_BREAKS_BLOCKS.get() && !player.isSpectator()
                && player.mayBuild() && player.serverLevel().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                stop(player, state);
            }
            root(player, false);
        }
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                stop(player, state); // (the breath's beam and blast belong to the world he left)
            }
            LAST_POSITION.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_POSITION.remove(event.getEntity().getUUID());
        STRIDES.remove(event.getEntity().getUUID());
        State state = STATES.get(event.getEntity().getUUID());
        if (state != null && event.getEntity() instanceof ServerPlayer player) {
            stop(player, state);
        }
    }

    private static void stop(ServerPlayer player, State state) {
        root(player, false);
        STATES.remove(player.getUUID());
    }

    // ------------------------------------------------------------------ blows

    /** A point on him: {@code side} blocks to his right, {@code up} above his feet, {@code forward} ahead (his heading). */
    private static Vec3 at(Player player, double side, double up, double forward) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        return player.position().add(right.scale(side)).add(0.0, up, 0.0).add(fwd.scale(forward));
    }

    private static float damage() {
        return Config.GODZILLA_ATTACK_DAMAGE.get().floatValue();
    }

    /** Hurts what's within {@code radius} of {@code center} (not him), flinging it along {@code push} or away from the middle. */
    private static void hurtAround(ServerPlayer player, Vec3 center, double radius, float amount, @Nullable Vec3 push) {
        ServerLevel level = player.serverLevel();
        DamageSource source = level.damageSources().playerAttack(player);
        for (LivingEntity entity : Blasts.livingNear(level, center, radius, player)) {
            if (entity instanceof GodzillaEntity) {
                continue;
            }
            entity.hurt(source, amount);
            Vec3 away = push != null ? push
                    : entity.position().subtract(center).multiply(1.0, 0.0, 1.0).normalize().scale(2.0).add(0.0, 0.8, 0.0);
            entity.setDeltaMovement(entity.getDeltaMovement().add(away));
            entity.hurtMarked = true;
        }
        for (ShinseiMaruEntity boat : level.getEntitiesOfClass(ShinseiMaruEntity.class, new AABB(center, center).inflate(radius))) {
            boat.hurt(source, 1000.0F);
        }
        TakaoDecks.blow(level, center, radius, WarshipFight.CLAWS * Mth.clamp(amount / damage(), 0.5F, 1.3F), player);
    }

    /** How long a player's tail strike (Minus Zero's) has him busy: lit, then (Config minusZeroTailSwipe) the tail swipe. */
    public static int tailStrikeLength() {
        return Config.ANIM_MINUS_ZERO_TAIL_SWIPE.get()
                ? GodzillaEntity.strikeGlowTicks() + TailWhip.LEAD_IN + TailWhip.ticks(true) + 4 : TailWhip.minusZeroTicks(Move.TAIL_STRIKE.length);
    }

    /** The animation names a player's swipe is sent as (client.PlayerGodzillaControls sets his shape's whip from them). */
    public static final String SWIPE_LEFT = "tail_whip_left";
    public static final String SWIPE_RIGHT = "tail_whip_right";
    /** The tail strike's start before its tail swipe: the plate at the tip of his tail punched up and lit. */
    public static final String STRIKE_GLOW = "tail_strike_glow";

    /**
     * A player's tail swipe (the add-on's, as the mob's: entity.TailWhip): his body turned round on the foot he pivots
     * on, from the same table as it's drawn by (TailWhip.Path), so his tail hits what it's drawn going through. Each
     * thing it hits, it hits once; what's built where it goes low goes flying; its crack as it comes round fastest.
     */
    private static final class Swipe {
        final TailWhip.Path path;
        final double scale;
        final int ticks;
        final int start;
        /** Minus Zero's tail strike: twice as hard, whatever else it hits destroyed, every block in its way broken. */
        final boolean strike;
        final float yaw0;
        final Vec3 planted;
        final it.unimi.dsi.fastutil.ints.IntOpenHashSet struck = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
        @Nullable
        Vec3[] last;
        boolean cracked;
        boolean cutHead;

        Swipe(TailWhip.Path path, ServerPlayer player, double scale, int ticks, int start, boolean strike) {
            this.path = path;
            this.strike = strike;
            this.scale = scale;
            this.ticks = Math.max(1, ticks);
            this.start = start;
            this.yaw0 = player.yBodyRot;
            this.planted = TailWhip.world(player.position(), this.yaw0, scale, path.pivot());
        }

        void tick(ServerPlayer player) {
            if (!player.isAlive()) {
                return;
            }
            ServerLevel level = player.serverLevel();
            double clock = Mth.clamp((player.tickCount - this.start) * this.path.ticks / (double) this.ticks, 0.0, this.path.ticks);
            float yaw = this.yaw0 + this.path.turn(clock);
            Vec3 at = TailWhip.origin(this.planted, this.path.pivot(), yaw, this.scale, player.getY());
            Vec3[] joints = new Vec3[TailWhip.JOINTS];
            for (int j = 0; j < TailWhip.JOINTS; j++) {
                joints[j] = TailWhip.world(at, yaw, this.scale, this.path.joint(clock, j));
            }
            double seconds = clock / this.path.ticks * this.path.seconds;
            double p1 = this.path.phaseEnd(1);
            double p2 = this.path.phaseEnd(2);
            double p3 = this.path.phaseEnd(3);
            double p4 = this.path.phaseEnd(4);
            if (!this.cracked && seconds >= p2 + 0.4 * (p3 - p2) - ModSounds.TAIL_WHIP_CRACK * (this.path.ticks / (double) this.ticks)) {
                this.cracked = true;
                level.playSound(null, joints[3].x, joints[3].y, joints[3].z, ModSounds.GODZILLA_TAIL_WHIP.get(), SoundSource.PLAYERS,
                        12.0F * (float) this.scale, 1.0F);
            }
            if (this.last != null && seconds > p1 && seconds <= p3 + 0.35 * (p4 - p3)) {
                blows(player, level, this.last, joints);
            }
            this.last = joints;
        }

        private void blows(ServerPlayer player, ServerLevel level, Vec3[] from, Vec3[] to) {
            double downwash = Config.TAIL_WHIP_DOWNWASH.get() * this.scale;
            AABB all = new AABB(to[0], to[0]);
            double reach = 0.0;
            for (int j = 0; j < TailWhip.JOINTS; j++) {
                all = all.minmax(new AABB(from[j], to[j]));
            }
            for (int i = 0; i < TailWhip.JOINTS - 1; i++) {
                reach = Math.max(reach, this.path.radius(i) * this.scale);
            }
            all = all.inflate(reach + 1.0).expandTowards(0.0, -downwash, 0.0);
            DamageSource source = level.damageSources().playerAttack(player);
            float damage = (float) (damage() * TailWhip.DAMAGE_SHARE * Config.TAIL_WHIP_DAMAGE_MULTIPLIER.get()
                    * (this.strike ? GodzillaEntity.TAIL_STRIKE_POWER : 1.0F));
            for (TakaoEntity ship : TakaoDecks.ships(level)) {
                Vec3 at = this.struck.contains(ship.getId()) ? null : TakaoDecks.swept(ship, from, to, reach, downwash);
                if (at != null) {
                    this.struck.add(ship.getId());
                    ship.struck(level, at, WarshipFight.TAIL * (this.strike ? 1.5F : 1.0F), player);
                }
            }
            for (Entity e : level.getEntities(player, all, e -> e.isAlive() && !e.isSpectator() && !(e instanceof GodzillaEntity) && !(e instanceof TakaoEntity)
                    && !this.struck.contains(e.getId()) && e != player.getVehicle())) {
                for (int i = 0; i < TailWhip.JOINTS - 1; i++) {
                    double r = (i == TailWhip.JOINTS - 2 ? this.path.radius(i) * 0.8 : this.path.radius(i)) * this.scale;
                    // (between where it was and where it is, so nothing slips through as it comes round fast)
                    Vec3 a = from[i].lerp(to[i], 0.5);
                    Vec3 b = from[i + 1].lerp(to[i + 1], 0.5);
                    AABB box = e.getBoundingBox().expandTowards(0.0, downwash, 0.0);
                    if (TailWhip.touches(from[i], from[i + 1], r, box) || TailWhip.touches(a, b, r, box)
                            || TailWhip.touches(to[i], to[i + 1], r, box)) {
                        this.struck.add(e.getId());
                        if (e instanceof ShinseiMaruEntity || e instanceof net.minecraft.world.entity.vehicle.Boat) {
                            e.hurt(source, 1000.0F);
                        } else if (this.strike && (!(e instanceof LivingEntity) || e instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                            GodzillaEntity.destroyStruck(e, player); // (the strike: whatever else it hits, gone)
                        } else if (e instanceof LivingEntity living) {
                            if (living instanceof KingGhidorahEntity ghidorah && !this.cutHead && (this.strike || !(Shapes.godzillaOf(player) != null
                                    && Shapes.godzillaOf(player).tailStrikes()))) {
                                // (as Minus One, his tail attack cuts off King Ghidorah's left head; Minus Zero's tail strike does)
                                this.cutHead = true;
                                ghidorah.severHead(KingGhidorahEntity.Head.LEFT, KingGhidorahEntity.HEAD_REGROW_TICKS);
                            }
                            if (damage > 0.0F) {
                                living.hurt(source, damage);
                            }
                            Vec3 motion = to[i + 1].subtract(from[i + 1]).multiply(1.0, 0.0, 1.0);
                            double outer = (i + 1) / (double) (TailWhip.JOINTS - 1);
                            Vec3 push = motion.lengthSqr() > 1.0E-6 ? motion.normalize().scale(1.6 + 2.6 * outer) : Vec3.ZERO;
                            living.setDeltaMovement(living.getDeltaMovement().add(push.add(0.0, 0.5 + 0.4 * outer, 0.0)));
                            living.hurtMarked = true;
                        }
                        break;
                    }
                }
            }
            // what's built where it goes low: a column round each segment's middle, every other tick
            if (Config.TAIL_WHIP_BLOCK_DESTRUCTION.get() && mayDestroy(player) && (player.tickCount & 1) == 0) {
                for (int i = 1; i < TailWhip.JOINTS - 1; i++) {
                    Vec3 mid = to[i].lerp(to[i + 1], 0.5);
                    double r = this.path.radius(i) * this.scale;
                    int height = (int) Math.ceil(mid.y + r - player.getY());
                    if (mid.y - r < player.getY() + TAIL_HEIGHT * this.scale && height > 0) {
                        // (the strike: every block there, built or not)
                        Destruction.tailSweep(level, player, new Vec3(mid.x, player.getY(), mid.z), 0.0, r, height, this.strike);
                    }
                }
            }
            ModNetwork.shake(level, player.position(), 64.0, 0.6F, 0.3F);
        }
    }

    /** The tail comes round (out to {@code radius}), and what's built in its way, from {@code from} out, goes flying. */
    private static void tailSweep(ServerPlayer player, double from, double radius, float share, float shake) {
        hurtAround(player, player.position(), radius, damage() * share, null);
        if (mayDestroy(player)) {
            Destruction.tailSweep(player.serverLevel(), player, player.position(), Math.max(from, player.getBbWidth() / 2.0), radius,
                    (int) Math.round(TAIL_HEIGHT * scale(player)));
        }
        // (its sound, godzilla.tail_whip, is his animation's: spin_whip's, tail_strike's)
        ModNetwork.shake(player.serverLevel(), player.position(), 64.0, shake, 1.2F);
    }

    /**
     * Minus Zero's tail strike, from {@code from} out to {@code radius}: what's alive takes {@code share} of his blow and is
     * flung, anything else is destroyed (GodzillaEntity.strikeAround), and so is every block in its sweep.
     */
    private static void tailStrike(ServerPlayer player, double from, double radius, float share, float shake) {
        ServerLevel level = player.serverLevel();
        double inner = Math.max(from, player.getBbWidth() / 2.0);
        double height = TAIL_HEIGHT * scale(player);
        GodzillaEntity.strikeAround(level, player, player.position(), inner, radius, height, damage() * share,
                level.damageSources().playerAttack(player));
        if (mayDestroy(player)) {
            Destruction.tailSweep(level, player, player.position(), inner, radius, (int) Math.round(height), true);
        }
        ModNetwork.shake(level, player.position(), 128.0, shake, 1.3F);
    }

    /** His foot coming down in his stomp at {@code foot}: what's under it hurt, the dust and the shaking. */
    private static void stompDown(ServerPlayer player, Vec3 foot) {
        double s = scale(player);
        hurtAround(player, foot, 12.0 * s, damage() * 0.5F, Vec3.ZERO);
        if (Config.ANIM_CONTACT_EFFECTS.get()) {
            ModNetwork.sendNear(player.serverLevel(), foot, 256.0, new FxPacket(FxPacket.Type.STOMP, foot, 1.5F, 0.0F));
        }
        ModNetwork.shake(player.serverLevel(), foot, 128.0, 1.2F, 2.0F);
        if (Config.PLAYER_GODZILLA_FOOTPRINTS.get() && Config.FOOTPRINTS.get() && mayDestroy(player)) {
            Destruction.stompCrater(player.serverLevel(), player, foot, player.yBodyRot, s);
        }
    }

    /** His claws raking across in front of him ({@code side} 1: his right hand; {@code scratches}: the add-on's, higher and further out). */
    private static void scratch(ServerPlayer player, double side, boolean scratches) {
        double s = scale(player);
        Vec3 claws = scratches ? at(player, 0.0, GodzillaEntity.SCRATCH_UP * s, GodzillaEntity.SCRATCH_FORWARD * s)
                : at(player, 2.2 * side * s, 10.0 * s, 16.5 * s);
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.getYRot());
        Vec3 across = new Vec3(fwd.z, 0.0, -fwd.x).scale(side * 2.2).add(0.0, 0.7, 0.0);
        hurtAround(player, claws, 15.0 * s, damage() * 0.6F, across);
        tearThrough(player, claws, 7.0 * s, across.add(fwd.scale(0.4)).scale(0.3));
        if (s <= 1.0) {     // (Minus Zero's claws have their own sound, with their animation: GodzillaEntity.onSoundKeyframe)
            player.level().playSound(null, claws.x, claws.y, claws.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 8.0F * (float) s, 0.45F);
        }
        ModNetwork.shake(player.serverLevel(), claws, 48.0, 0.4F, 0.8F);
    }

    private static void bite(ServerPlayer player) {
        double s = scale(player);
        Vec3 jaws = player.isInWater() ? at(player, 0.0, 1.0 * s, 18.0 * s) : player.getEyePosition().add(player.getLookAngle().scale(14.0 * s));
        hurtAround(player, jaws, 9.0 * s, damage(), Vec3.ZERO);
        tearThrough(player, jaws, 5.0 * s, player.getLookAngle().scale(0.4));
        if (player.isInWater()) {
            player.level().playSound(null, jaws.x, jaws.y, jaws.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 6.0F * (float) s, 0.5F);
        }
        player.level().playSound(null, jaws.x, jaws.y, jaws.z, (s > 1.0 ? ModSounds.MINUS_ZERO_BITE : ModSounds.GODZILLA_BITE).get(), SoundSource.PLAYERS, 8.0F * (float) s, 1.0F);
        ModNetwork.shake(player.serverLevel(), jaws, 48.0, 0.4F, 1.0F);
    }

    /** What's built within {@code radius} of {@code center} is torn apart: solid blocks topple, the rest breaks. */
    private static void tearThrough(ServerPlayer player, Vec3 center, double radius, Vec3 push) {
        if (mayDestroy(player)) {
            Destruction.tearThrough(player.serverLevel(), player, center, radius, push);
        }
    }

    /**
     * Playing as Godzilla (or King Ghidorah: PlayerGhidorah), a roar shatters the glass round you, as the mob's does
     * (roarShattersGlassRadius), where you may break blocks ({@link #mayDestroy}).
     */
    static void roarShatters(ServerPlayer player, double scale) {
        if (mayDestroy(player)) {
            Destruction.shatterGlass(player.serverLevel(), player.position(), GodzillaEntity.REAL_HEIGHT * scale,
                    Config.ROAR_SHATTERS_GLASS_RADIUS.get(), player);
        }
    }

    private static void roar(ServerPlayer player, SoundEvent sound) {
        ServerLevel level = player.serverLevel();
        GodzillaEntity.broadcastRoar(level, player.getX(), player.getY() + 30.0 * scale(player), player.getZ(), sound,
                player.getRandom().nextLong(), GodzillaEntity.roarVolume(scale(player)));
        roarShatters(player, scale(player));
        for (LivingEntity entity : Blasts.livingNear(level, player.position(), 48.0 * scale(player), player)) {
            if (!(entity instanceof GodzillaEntity)) {
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1), player);
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1), player);
            }
        }
        ModNetwork.shake(level, player.position(), 96.0, 0.6F, 2.5F);
    }

    // ------------------------------------------------------------------ the atomic breath

    private static void root(ServerPlayer player, boolean on) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        if (on && !speed.hasModifier(ROOTED)) {
            speed.addTransientModifier(ROOTED);
        } else if (!on) {
            speed.removeModifier(ROOTED_ID);
        }
    }

    /**
     * The mob's charge timeline (entity.GodzillaEntity), as the Godzilla he plays as has it: the beam, its blast, the
     * cooling down; as Minus Zero, his first beam held on, his second beam (wider, hitting twice as often) and second
     * blast, both blasts twice as big.
     */
    private static void tickBreath(ServerPlayer player, State state) {
        int t = ++state.charge;
        ServerLevel level = player.serverLevel();
        GodzillaEntity shape = Shapes.godzillaOf(player);
        if (shape == null) {
            return;
        }
        shape.setShapeFullPower(state.fullPower);       // (his shape's timeline: one beam or two, how wide, how big a blast)
        int beamEnd = shape.beamEndTick();
        boolean surging = shape.doubleBeam() && t >= GodzillaEntity.SURGE_TICK;
        if (t >= GodzillaEntity.BEAM_START_TICK && t < beamEnd && (t - GodzillaEntity.BEAM_START_TICK) % (surging ? 2 : 4) == 0) {
            Vec3[] beam = beam(player);
            beamHits(player, beam[0], beam[1], shape.beamRadius(t));
            if (t == GodzillaEntity.BEAM_START_TICK) {
                ModNetwork.shake(level, player.position(), 160.0, 1.0F, 4.0F);
            }
        }
        if (shape.doubleBeam() && t == GodzillaEntity.SURGE_TICK) {
            // his second beam: his plates punched down, and the ground shakes again as it fires (its sound is in his
            // charge animation, which plays on his shape)
            ModNetwork.shake(level, player.position(), 220.0, 1.2F, 3.0F);
        }
        if (shape.blastsAt(t)) {
            blast(player, beam(player)[1], shape.chargeBlastScale(), shape.chargeBlastDepth());
        }
        if (t == beamEnd) {
            // the roar as the beam dies out, as the mob's: he stays rooted until it's over (chargeLength)
            ModNetwork.sendNear(level, player.position(), 512.0,
                    new GodzillaMovePacket(player.getId(), Move.ROAR.ordinal(), breathCooldown(player), shape.breathRoarClip()));
        }
        if (t == beamEnd + shape.breathRoarSoundAt()) {
            GodzillaEntity.broadcastRoar(level, player.getX(), player.getY() + 30.0 * shape.bodyScale(), player.getZ(),
                    ModSounds.GODZILLA_ROAR.get(), player.getRandom().nextLong(), GodzillaEntity.roarVolume(shape.bodyScale()));
            roarShatters(player, shape.bodyScale());
        }
        if (t == beamEnd + 80 && state.blastAt != null) {
            ModNetwork.sendNear(level, state.blastAt, 640.0, new FxPacket(FxPacket.Type.BLACK_RAIN, state.blastAt, -150.0F, 20.0F));
        }
        if (t >= shape.chargeLength()) {
            state.charge = -1;
            state.fullPower = false;
            shape.setShapeFullPower(false);
            root(player, false); // his roar is over: free to move again
        }
    }

    /** Whether he's rooted to the spot by his atomic breath (its charge, the beam and the roar after it). */
    public static boolean isRooted(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(ROOTED);
    }

    /** The beam: from his mouth where he's looking, to the first thing it hits (or as far as it reaches). */
    private static Vec3[] beam(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        double s = scale(player);
        Vec3 from = player.getEyePosition().add(look.scale(6.0 * s));
        Vec3 to = from.add(look.scale(BEAM_REACH * s));
        HitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        TakaoDecks.ShipHit ship = TakaoDecks.clip(player.level(), from, hit.getLocation(), null);
        return new Vec3[] {from, ship != null ? ship.at() : hit.getLocation()};      // (a Takao's hull stops it)
    }

    private static void beamHits(ServerPlayer player, Vec3 start, Vec3 end, double radius) {
        ServerLevel level = player.serverLevel();
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, player);
        TakaoDecks.ShipHit ship = TakaoDecks.clip(level, start, end.add(end.subtract(start).normalize()), null);
        if (ship != null) {
            ship.ship().atomicHit(level, ship.at(), player);
        }
        for (LivingEntity entity : Blasts.inBox(level, LivingEntity.class, new AABB(start, end).inflate(radius),
                e -> e != player && e.isAlive())) {
            if (entity instanceof GGhidorahEntity g && Shapes.godzillaOf(player) instanceof GodzillaMinusZeroEntity
                    && entity.getBoundingBox().clip(start, end).isPresent()) {
                g.slainByBeam(null, source);        // (as Minus Zero: one beam is the end of him, wherever on him it strikes)
                continue;
            }
            if (GodzillaEntity.distanceSqrToSegment(entity.getBoundingBox().getCenter(), start, end) > radius * radius) {
                continue;
            }
            if (entity instanceof ShindenEntity plane && plane.isVehicle()) {
                plane.explode();
            } else {
                Blasts.nuclearHit(entity, source, false);
            }
        }
        // the trench it tears along the ground (BreathTrench), as the mob's does
        boolean grief = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && Config.GODZILLA_BREAKS_BLOCKS.get();
        BreathTrench.carve(level, player, start, end, radius, grief);
    }

    /** Where the beam lands: the nuclear blast, as the mob's (and on the ground, the flattening), {@code scale} times as big. */
    private static void blast(ServerPlayer player, Vec3 impact, double scale, int depth) {
        ServerLevel level = player.serverLevel();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(impact.x), Mth.floor(impact.z));
        boolean grounded = impact.y - ground < 20.0;
        if (grounded) {
            impact = new Vec3(impact.x, Math.min(impact.y, ground), impact.z);
        }
        DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, player);
        boolean grief = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && Config.GODZILLA_BREAKS_BLOCKS.get();
        Blasts.nuclear(level, impact, grounded, source, player, player, grief, false, player.getYRot(), scale, depth);
        if (grief && grounded) {
            Flattening.start(level, impact, (int) Math.round(Config.ATOMIC_FLATTEN_RADIUS.get() * scale), GodzillaEntity.flattenTo(impact, depth));
        }
        State state = STATES.get(player.getUUID());
        if (state != null) {
            state.blastAt = impact;
        }
    }

    private PlayerGodzilla() {
    }
}
