package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.network.GhidorahBreathPacket;
import com.npjt25.godzillaminusone.network.GhidorahMovePacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A player playing as King Ghidorah (Walkers, or ReMorphed, which builds on it: compat.Shapes), server side. Walkers
 * gives them his size and draws him in their place; this gives them his moves, on their own keys
 * (client.PlayerGhidorahControls) and as commands (/kingghidorah ...: GodzillaCommands), each with his own animation,
 * seen by everyone, and his own blows, as the mob deals them:
 *
 * <ul>
 *   <li>{@link Move#BITE}: the head on the side he's looking bites (the middle one straight ahead).</li>
 *   <li>{@link Move#STOMP}: his right foot comes down: what's round it is struck and flung, the ground shakes.</li>
 *   <li>{@link Move#TAIL_WHIP}: both tails swing round behind and about him.</li>
 *   <li>{@link Move#ROAR}: his wing-span roar.</li>
 *   <li>{@link Move#GRAVITY_BEAM}: all three heads fire where he's looking, for as long as the mob's (11.8 s), a trail of
 *       explosions where they strike, following his look; he stands his ground meanwhile. Then they need 15 s to
 *       recharge.</li>
 *   <li>{@link Move#LIFT}: his blue anti-gravity beams strike where he's looking (up to 320 blocks off): what's there and
 *       everything round it, creatures, vehicles, the street and its buildings, floats up, and he slams it down. 20 s to
 *       recharge.</li>
 *   <li>{@link Move#ATOMIC_BREATH}: playing as G-Ghidorah (who has all of these but the gravity beams and the lift), his triple atomic breath, as the mob's:
 *       its charge, three beams from his three mouths where he's looking, each thrown about by its recoil, an atomic blast
 *       where each ends, his recovery; standing on the ground, rooted all through it. Then it recharges
 *       (gGhidorahAtomicBreathCooldownSeconds).</li>
 *   <li>He flies (double-tap jump, as in creative), his wings beating: the mob's flight, his to steer.</li>
 * </ul>
 * Whatever interrupts him (changing back, dying, respawning, changing dimension, logging out) frees him.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PlayerGhidorah {
    public enum Move {
        BITE(KingGhidorahEntity.BITE_TICKS), STOMP(KingGhidorahEntity.STOMP_TICKS), TAIL_WHIP(KingGhidorahEntity.WHIP_TICKS),
        ROAR(KingGhidorahEntity.ROAR_TICKS), GRAVITY_BEAM(KingGhidorahEntity.GRAVITY_BEAM_TICKS), LIFT(KingGhidorahEntity.BEAM_TICKS),
        /** (Its length is the config's: {@link #breathLength}.) */
        ATOMIC_BREATH(0);

        /** Ticks it takes (his animation's length): he can't make another move till it's over. */
        public final int length;

        Move(int length) {
            this.length = length;
        }
    }

    /** His gravity beams need this long to recharge after they stop, his lift this long (as the mob's). */
    public static final int BEAM_COOLDOWN = 15 * 20;
    public static final int LIFT_COOLDOWN = 20 * 20;
    /** Rooted while his beams blaze (the mob stands his ground too). */
    private static final UUID ROOTED_ID = UUID.fromString("0b6f1d2a-8d7e-4c3b-9a51-6e2f4c8d1b37");
    private static final AttributeModifier ROOTED = new AttributeModifier(ROOTED_ID, "King Ghidorah firing his gravity beams", -1.0,
            AttributeModifier.Operation.MULTIPLY_TOTAL);
    private static final float TRAIL_POWER = 4.5F;

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Players this has let fly (to take it back when they change back). */
    private static final Set<UUID> FLIGHT_GIVEN = new HashSet<>();

    /** One player's moves. */
    private static final class State {
        @Nullable
        Move move;
        int at;
        int action;
        KingGhidorahEntity.Head head = KingGhidorahEntity.Head.MIDDLE;
        /** His next roar is Roar 2 (by turns). */
        boolean roar2Next;
        int beamReadyAt;
        int liftReadyAt;
        /** His triple atomic breath (as G-Ghidorah): when it's ready, and this one's parts (ticks), its recoil, its beams' ends. */
        int breathReadyAt;
        int charge;
        int fire;
        int recover;
        int recoilSeed;
        final Vec3[] ends = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};
        @Nullable
        LivingEntity lifted;
        double liftedFromY;
        /** What his anti-gravity beams have opened. */
        @Nullable
        AntiGravityFieldEntity field;
        @Nullable
        Move last;
        int lastAt = -1;
        int blasts;
    }

    /** Whether {@code player} is playing as King Ghidorah. */
    public static boolean isGhidorah(Player player) {
        return Shapes.ghidorahOf(player) != null;
    }

    /** For the in-game checks: the last move {@code player} made (null: none yet), and when (their ticks). */
    @Nullable
    public static Move lastMove(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.last;
    }

    public static int lastMoveAt(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? -1 : state.lastAt;
    }

    /** For the in-game checks: how many explosions {@code player}'s gravity beams have set off. */
    public static int trailBlasts(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : state.blasts;
    }

    /** Whether {@code player}, as him, is rooted to the spot by his beams. */
    public static boolean isRooted(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(ROOTED);
    }

    /** Ticks until {@code player}'s gravity beams, and their lift, are ready again. */
    public static int beamCooldown(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : Math.max(0, state.beamReadyAt - player.tickCount);
    }

    public static int liftCooldown(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : Math.max(0, state.liftReadyAt - player.tickCount);
    }

    /** Ticks until {@code player}'s triple atomic breath (as G-Ghidorah) is ready again. */
    public static int breathCooldown(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state == null ? 0 : Math.max(0, state.breathReadyAt - player.tickCount);
    }

    /** Whether {@code player} is playing as G-Ghidorah (who has the triple atomic breath besides King Ghidorah's moves). */
    public static boolean isGGhidorah(Player player) {
        return Shapes.ghidorahOf(player) instanceof GGhidorahEntity;
    }

    /** How long his triple atomic breath takes in all (ticks): its charge, its beams, his recovery. */
    public static int breathLength() {
        return Config.G_CHARGE_TICKS.get() + Config.G_FIRE_TICKS.get() + Config.G_RECOVERY_TICKS.get();
    }

    /**
     * A key pressed (client.PlayerGhidorahControls) or a /kingghidorah command: the move, if he's King Ghidorah and free to
     * make it. Returns whether he made it.
     */
    public static boolean use(ServerPlayer player, Move move) {
        KingGhidorahEntity shape = Shapes.ghidorahOf(player);
        if (!player.isAlive() || player.isSpectator() || shape == null) {
            return false;
        }
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        if (state.move != null) {
            return false;
        }
        if (shape instanceof GGhidorahEntity && (move == Move.GRAVITY_BEAM || move == Move.LIFT)) {
            return false;                   // (G-Ghidorah has no gravity beams, nor the lift, which is them too)
        }
        int action;
        switch (move) {
            case BITE -> {
                state.head = headFor(player);
                action = KingGhidorahEntity.ACTION_BITE + state.head.ordinal();
            }
            case STOMP -> action = KingGhidorahEntity.ACTION_STOMP;
            case TAIL_WHIP -> action = KingGhidorahEntity.ACTION_WHIP;
            case ROAR -> {
                // (his two roars by turns, as the mob's: Roar 2 on the ground)
                boolean second = state.roar2Next && player.onGround();
                state.roar2Next = !second;
                action = second ? KingGhidorahEntity.ACTION_ROAR_2 : KingGhidorahEntity.ACTION_ROAR;
            }
            case GRAVITY_BEAM -> {
                if (recharging(player, state.beamReadyAt)) {
                    return false;
                }
                action = KingGhidorahEntity.ACTION_BEAM;
            }
            case LIFT -> {
                if (recharging(player, state.liftReadyAt)) {
                    return false;
                }
                LivingEntity seized = lookedAt(player);
                if (seized == null && look(player).getType() == HitResult.Type.MISS) {
                    player.displayClientMessage(Component.translatable("message." + GodzillaMinusOne.MODID + ".ghidorah_nothing_to_lift"), true);
                    return false;
                }
                state.lifted = seized;      // (or nothing: then it's whatever's round where he's looking)
                state.liftedFromY = seized == null ? 0.0 : seized.getY();
                action = KingGhidorahEntity.ACTION_LIFT;
            }
            case ATOMIC_BREATH -> {
                if (!(shape instanceof GGhidorahEntity)) {
                    return false;           // (G-Ghidorah's alone)
                }
                if (player.getAbilities().flying || !player.onGround()) {
                    player.displayClientMessage(Component.translatable("message." + GodzillaMinusOne.MODID + ".g_ghidorah_on_the_ground"), true);
                    return false;
                }
                if (recharging(player, state.breathReadyAt)) {
                    return false;
                }
                state.charge = Config.G_CHARGE_TICKS.get();
                state.fire = Config.G_FIRE_TICKS.get();
                state.recover = Config.G_RECOVERY_TICKS.get();
                state.recoilSeed = player.getRandom().nextInt(100000);
                action = GGhidorahEntity.ACTION_G_CHARGE;
            }
            default -> throw new IllegalStateException();
        }
        state.move = move;
        state.at = player.tickCount;
        state.action = action;
        state.last = move;
        state.lastAt = player.tickCount;
        if (move == Move.GRAVITY_BEAM || move == Move.LIFT || move == Move.ATOMIC_BREATH) {
            root(player, true);
        }
        if (move == Move.ATOMIC_BREATH) {
            sendBreath(player, state);
            sound(player, at(player, KingGhidorahEntity.Head.MIDDLE.beamMouth), ModSounds.GODZILLA_CHARGE.get(), 18.0F);
            if (Config.G_SYNC_GODZILLA_BREATH.get() && lookedAt(player) instanceof GodzillaEntity godzilla) {
                godzilla.startBreathAt(player);     // (as at the mob's: he starts his own at the same moment)
            }
            return true;
        }
        ModNetwork.sendNear(player.serverLevel(), player.position(), 512.0,
                new GhidorahMovePacket(player.getId(), action, beamCooldown(player), liftCooldown(player)));
        return true;
    }

    /** Still recharging: says how long for (above the hotbar), and that it can't be made yet. */
    private static boolean recharging(ServerPlayer player, int readyAt) {
        int left = readyAt - player.tickCount;
        if (left <= 0) {
            return false;
        }
        player.displayClientMessage(Component.translatable("message." + GodzillaMinusOne.MODID + ".ghidorah_recharging", (left + 19) / 20), true);
        return true;
    }

    /** The head on the side he's looking (more than 20 degrees off his heading), else the middle one. */
    private static KingGhidorahEntity.Head headFor(Player player) {
        float off = net.minecraft.util.Mth.wrapDegrees(player.getYHeadRot() - player.yBodyRot);
        return off > 20.0F ? KingGhidorahEntity.Head.RIGHT : off < -20.0F ? KingGhidorahEntity.Head.LEFT : KingGhidorahEntity.Head.MIDDLE;
    }

    /** What he's looking at, as far as his beams reach (nothing solid in the way). */
    @Nullable
    private static LivingEntity lookedAt(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = look(player).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, Blasts.downToFeet(new AABB(eye, end).inflate(4.0)),
                e -> e instanceof LivingEntity living && living.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand), eye.distanceToSqr(end));
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        boolean ghidorah = player.isAlive() && isGhidorah(player);
        flight(player, ghidorah);
        if (ghidorah) {
            walkCraters(player);
        }
        State state = STATES.get(player.getUUID());
        if (state == null || state.move == null) {
            root(player, false);
        }
        if (state == null) {
            return;
        }
        if (!ghidorah) {
            stop(player, state);
            return;
        }
        if (state.move == null) {
            return;
        }
        int t = player.tickCount - state.at;
        ServerLevel level = player.serverLevel();
        switch (state.move) {
            case BITE -> {
                if (t == KingGhidorahEntity.BITE_SNAP_AT - 5) {
                    sound(player, at(player, state.head.biteMouth), ModSounds.KING_GHIDORAH_BITE.get(), 10.0F);
                }
                if (t == KingGhidorahEntity.BITE_SNAP_AT) {
                    bite(player, state.head);
                }
            }
            case STOMP -> {
                if (t == KingGhidorahEntity.STOMP_HIT_AT) {
                    stomp(player);
                }
            }
            case TAIL_WHIP -> {
                if (t == KingGhidorahEntity.WHIP_HIT_AT - 6) {
                    sound(player, player.position(), ModSounds.GODZILLA_TAIL_WHIP.get(), 12.0F);
                }
                if (t == KingGhidorahEntity.WHIP_HIT_AT) {
                    whip(player);
                }
            }
            case ROAR -> {
                if (t == (state.action == KingGhidorahEntity.ACTION_ROAR_2 ? KingGhidorahEntity.ROAR_2_SOUND_AT : 6)) {
                    roar(player, state.action == KingGhidorahEntity.ACTION_ROAR_2);
                }
            }
            case GRAVITY_BEAM, LIFT -> beams(level, player, state, t);
            case ATOMIC_BREATH -> {
                breath(level, player, state, t);
                return;
            }
        }
        if (t >= (state.action == KingGhidorahEntity.ACTION_ROAR_2 ? KingGhidorahEntity.ROAR_2_TICKS : state.move.length)) {
            if (state.move == Move.GRAVITY_BEAM) {
                state.beamReadyAt = player.tickCount + BEAM_COOLDOWN;
            } else if (state.move == Move.LIFT) {
                state.liftReadyAt = player.tickCount + LIFT_COOLDOWN;
                state.lifted = null;
            }
            state.move = null;
            root(player, false);
            ModNetwork.send(player, new GhidorahMovePacket(player.getId(), -1, beamCooldown(player), liftCooldown(player)));
        }
    }

    /** As him he flies (double-tap jump): let them, and take it back when they change back (unless they could anyway). */
    private static void flight(ServerPlayer player, boolean ghidorah) {
        Abilities abilities = player.getAbilities();
        if (ghidorah) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                player.onUpdateAbilities();
                FLIGHT_GIVEN.add(player.getUUID());
            }
        } else if (FLIGHT_GIVEN.remove(player.getUUID()) && !player.isCreative() && !player.isSpectator()) {
            abilities.mayfly = false;
            abilities.flying = false;
            player.onUpdateAbilities();
        }
    }

    /** Whether {@code player} was let fly by playing as him (game tests). */
    public static boolean flightGiven(Player player) {
        return FLIGHT_GIVEN.contains(player.getUUID());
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
                stop(player, state);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = STATES.get(player.getUUID());
            if (state != null) {
                stop(player, state);
            }
            FLIGHT_GIVEN.remove(player.getUUID());
            WALKED.remove(player.getUUID());
        }
    }

    private static void stop(ServerPlayer player, State state) {
        root(player, false);
        state.move = null;
        state.lifted = null;
        STATES.remove(player.getUUID());
    }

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

    // ------------------------------------------------------------------ blows

    /** A point on him ({right, up, forward} blocks, as the mob's locator), turned as he faces. */
    static Vec3 at(Player player, Vec3 local) {
        return KingGhidorahEntity.locate(player.position(), player.yBodyRot, local);
    }

    private static void sound(Player player, Vec3 at, SoundEvent sound, float volume) {
        player.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, 1.0F);
    }

    private static float damage() {
        return Config.GODZILLA_ATTACK_DAMAGE.get().floatValue();
    }

    private static List<LivingEntity> victims(ServerPlayer player, AABB box) {
        return Blasts.inBox(player.serverLevel(), LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator()
                && !(e instanceof ArmorStand) && e.getVehicle() != player);
    }

    private static void strike(ServerPlayer player, LivingEntity e, float damage, Vec3 away, double push, double up) {
        DamageSource source = player.damageSources().playerAttack(player);
        if (e.hurt(source, damage)) {
            Vec3 h = away.multiply(1, 0, 1);
            h = h.lengthSqr() > 1.0E-6 ? h.normalize() : Vec3.ZERO;
            e.setDeltaMovement(e.getDeltaMovement().add(h.scale(push)).add(0.0, up, 0.0));
            e.hurtMarked = true;
        }
    }

    private static void bite(ServerPlayer player, KingGhidorahEntity.Head head) {
        // (whichever head it is, its jaws close on what you're looking at, as far off as his middle head reaches: his
        // body turns after the look, slowly, and would otherwise take the bite off to one side)
        Vec3 jaws = KingGhidorahEntity.locate(player.position(), player.getYRot(), KingGhidorahEntity.Head.MIDDLE.biteMouth);
        double r = KingGhidorahEntity.BITE_RADIUS;
        AABB zone = new AABB(jaws.x - r, player.getY() - 6.0, jaws.z - r, jaws.x + r, jaws.y + 10.0, jaws.z + r);
        for (LivingEntity e : victims(player, zone)) {
            Vec3 c = e.getBoundingBox().getCenter();
            if (Math.pow(c.x - jaws.x, 2) + Math.pow(c.z - jaws.z, 2) < r * r) {
                strike(player, e, damage(), e.position().subtract(player.position()), 2.0, 0.8);
            }
        }
        if (PlayerGodzilla.mayDestroy(player)) {
            Vec3 push = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(0.6).add(0.0, 0.4, 0.0);
            Destruction.tearThrough(player.serverLevel(), player, jaws, 7.0, push);
        }
    }

    private static void stomp(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 foot = at(player, KingGhidorahEntity.STOMP_FOOT);
        level.playSound(null, foot.x, foot.y + 12.0, foot.z, ModSounds.GODZILLA_STOMP.get(), SoundSource.PLAYERS, 24.0F, 1.0F);
        ModNetwork.shake(level, foot, 80.0, 1.6F, 1.2F);
        double r = KingGhidorahEntity.STOMP_RADIUS;
        for (LivingEntity e : victims(player, new AABB(foot, foot).inflate(r, 8.0, r))) {
            Vec3 d = e.position().subtract(foot);
            if (d.horizontalDistance() < r + e.getBbWidth() / 2.0 && e.getY() < foot.y + 8.0) {
                strike(player, e, damage(), d, 1.6, 1.2);
            }
        }
        if (PlayerGodzilla.mayDestroy(player) && Config.FOOTPRINTS.get()) {
            Destruction.stompCrater(level, player, foot, player.yBodyRot, GodzillaMinusZeroEntity.SCALE);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, foot.x, foot.y + 1.0, foot.z, 2, 4.0, 0.5, 4.0, 0.0);
    }

    /** How far each player as King Ghidorah has walked since his last footfall (blocks), and which foot is next. */
    private static final Map<UUID, double[]> WALKED = new HashMap<>();
    /** A footfall every this many blocks walked (his stride). */
    private static final double STRIDE = 9.0;

    /**
     * Walking as him on the ground, his feet come down by turns as the mob's do, each leaving a small crater
     * (KingGhidorahEntity.WALK_CRATER_RADIUS; playerGodzillaFootprints and footprints on, and the player may build).
     */
    private static void walkCraters(ServerPlayer player) {
        double[] walked = WALKED.computeIfAbsent(player.getUUID(), id -> new double[2]);
        Vec3 v = new Vec3(player.getX() - player.xo, 0.0, player.getZ() - player.zo);
        if (!player.onGround() || player.getAbilities().flying || player.isInWater() || v.lengthSqr() < 1.0E-4) {
            return;
        }
        walked[0] += v.length();
        if (walked[0] < STRIDE) {
            return;
        }
        walked[0] = 0.0;
        walked[1] = walked[1] > 0.0 ? -1.0 : 1.0;
        ServerLevel level = player.serverLevel();
        Vec3 foot = at(player, new Vec3(walked[1] * KingGhidorahEntity.WALK_FOOT.x * KingGhidorahEntity.UNIT, 0.0,
                KingGhidorahEntity.WALK_FOOT.z * KingGhidorahEntity.UNIT));
        ModNetwork.shake(level, foot, 100.0, 0.3F, 1.2F);
        if (Config.FOOTPRINTS.get() && Config.PLAYER_GODZILLA_FOOTPRINTS.get() && PlayerGodzilla.mayDestroy(player)) {
            Destruction.crater(level, player, foot, KingGhidorahEntity.WALK_CRATER_RADIUS, KingGhidorahEntity.WALK_CRATER_DEPTH);
        }
    }

    private static void whip(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 c = player.position();
        level.playSound(null, c.x, c.y + 6.0, c.z, ModSounds.GODZILLA_ATTACK.get(), SoundSource.PLAYERS, 12.0F, 0.7F);
        double outer = KingGhidorahEntity.WHIP_OUTER;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, player.yBodyRot);
        for (LivingEntity e : victims(player, player.getBoundingBox().inflate(outer, 10.0, outer))) {
            Vec3 d = e.position().subtract(c);
            double h = d.horizontalDistance();
            double ahead = d.x * fwd.x + d.z * fwd.z;
            if (h > KingGhidorahEntity.WHIP_INNER && h < outer && ahead < 20.0 && e.getY() < c.y + 30.0) {
                strike(player, e, damage(), d, 3.0, 1.0);
            }
        }
        if (PlayerGodzilla.mayDestroy(player)) {
            Destruction.tailSweep(level, player, c, KingGhidorahEntity.WHIP_INNER, outer, 24);
        }
    }

    private static void roar(ServerPlayer player, boolean second) {
        ServerLevel level = player.serverLevel();
        KingGhidorahEntity.roarOut(level, player.position(), (isGGhidorah(player) ? ModSounds.G_GHIDORAH_ROAR
                : second ? ModSounds.KING_GHIDORAH_ROAR_2 : ModSounds.KING_GHIDORAH_WING_SPAN_ROAR).get(), SoundSource.PLAYERS);
        PlayerGodzilla.roarShatters(player, KingGhidorahEntity.REAL_HEIGHT / GodzillaEntity.REAL_HEIGHT);
        ModNetwork.shakeGrounded(level, player.position(), KingGhidorahEntity.ROAR_SHAKE_RADIUS, KingGhidorahEntity.ROAR_SHAKE,
                KingGhidorahEntity.ROAR_SHAKE_SECONDS);
        for (LivingEntity entity : Blasts.livingNear(level, player.position(), 64.0, player)) {
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1), player);
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1), player);
        }
        ModNetwork.shake(level, player.position(), 96.0, 0.6F, 2.5F);
    }

    /** Where he's looking, as far as his beams reach (or the first thing solid in the way). */
    public static Vec3 aim(Player player) {
        return look(player).getLocation();
    }

    private static BlockHitResult look(Player player) {
        return BeamPath.cast(player.level(), player, player.getEyePosition(), player.getLookAngle(), BeamPath.REACH);
    }

    /**
     * His gravity beams, or his lift ({@code t} ticks in): each head from when it fires (Head.fireAt) to when it stops,
     * aimed where he's looking. His gravity beams strike where they land, a blow every 8 ticks and an explosion every 4
     * (breaking blocks if he may: playerGodzillaBreaksBlocks); his anti-gravity beams (LIFT) haul what he's looking at up,
     * and everything round it (AntiGravityFieldEntity), hold it there, and slam it down.
     */
    private static void beams(ServerLevel level, ServerPlayer player, State state, int t) {
        boolean lift = state.move == Move.LIFT;
        int action = state.action;
        Vec3 aim = lift && state.lifted != null && state.lifted.isAlive() ? state.lifted.getBoundingBox().getCenter() : aim(player);
        if (t == KingGhidorahEntity.Head.MIDDLE.fireAt || !lift && t == KingGhidorahEntity.Head.MIDDLE.fireAt + KingGhidorahEntity.BEAM_EXTRA_TICKS) {
            Vec3 m = at(player, KingGhidorahEntity.Head.MIDDLE.beamMouth);
            level.playSound(null, m.x, m.y, m.z, ModSounds.KING_GHIDORAH_GRAVITY_BEAM.get(), SoundSource.PLAYERS, 25.0F,
                    lift ? KingGhidorahEntity.ANTI_GRAVITY_PITCH : 1.0F);
            if (lift) {
                level.playSound(null, m.x, m.y, m.z, ModSounds.KING_GHIDORAH_ANTI_GRAVITY_BEAM.get(), SoundSource.PLAYERS, 25.0F, 1.0F);
            }
        }
        int end = KingGhidorahEntity.beamEndAt(action);
        if (!lift) {
            Vec3 fwd = Vec3.directionFromRotation(0.0F, player.yBodyRot);
            Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
            boolean breaks = PlayerGodzilla.mayDestroy(player);
            for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                int since = t - head.fireAt;
                if (since < 0 || t >= end + head.ordinal() * 2) {
                    continue;
                }
                Vec3 mouth = at(player, head.beamMouth);
                Vec3 spread = head.spread(t);
                Vec3 to = aim.add(right.scale(spread.x)).add(0.0, spread.y, 0.0);
                BlockHitResult struck = BeamPath.cast(level, player, mouth, to.subtract(mouth).normalize(), BeamPath.REACH);
                if (struck.getType() == HitResult.Type.MISS) {
                    continue;           // (nothing in its way: nothing's struck, nothing blows up in mid-air)
                }
                Vec3 hit = struck.getLocation();
                if (since % 8 == 0) {
                    zap(player, hit);
                }
                if (since >= 2 && since % 4 == 0) {
                    Blasts.explodeSparing(level, hit, TRAIL_POWER, player, player, breaks);
                    state.blasts++;
                }
            }
            return;
        }
        LivingEntity e = state.lifted;
        int first = KingGhidorahEntity.Head.MIDDLE.fireAt;
        if (t == first) {
            state.field = AntiGravityFieldEntity.open(level, player, e, e != null && e.isAlive() ? e.position() : aim, PlayerGodzilla.mayDestroy(player),
                    () -> player.isAlive() && !player.hasDisconnected() && STATES.get(player.getUUID()) == state && state.move == Move.LIFT);
        }
        if (t == end - 1 && state.field != null) {
            state.field.slam();
            state.field = null;
        }
        if (e == null || !e.isAlive() || t < first || t >= end || AntiGravityFieldEntity.isVehicle(e)) {
            return;
        }
        double rise = e.getY() - state.liftedFromY;
        double vy = rise < KingGhidorahEntity.LIFT_HEIGHT ? 0.95 : 0.06;
        e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, vy, 0.0));
        e.hurtMarked = true;
        e.fallDistance = 0.0F;
        if (t == end - 1) {
            e.setDeltaMovement(e.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, -2.0, 0.0));
            e.hurtMarked = true;
        }
    }

    /** Everyone who can see him told where his triple atomic breath is (what he's at, its beams' ends); he, its recharge too. */
    private static void sendBreath(ServerPlayer player, State state) {
        ModNetwork.sendNear(player.serverLevel(), player.position(), 512.0, new GhidorahBreathPacket(player.getId(),
                state.move == Move.ATOMIC_BREATH ? state.action : -1, state.charge, state.fire, state.recover, Config.G_UNSTABLE.get(),
                breathCooldown(player), state.ends[0], state.ends[1], state.ends[2]));
    }

    /**
     * His triple atomic breath, {@code t} ticks in, as the mob's (GGhidorahEntity): his charge; his three beams, from his
     * mouths where he's looking, each thrown about by its recoil, burning what they pass through and trenching the ground
     * (if he may: playerGodzillaBreaksBlocks), an atomic blast where each ends; his recovery.
     */
    private static void breath(ServerLevel level, ServerPlayer player, State state, int t) {
        if (t < state.charge) {
            float k = t / (float) state.charge;
            if (Config.G_PARTICLES.get() && t % 2 == 0) {
                Vec3 back = at(player, new Vec3(0.0, 66.0, 8.0 + 16.0 * k).scale(KingGhidorahEntity.UNIT));
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, back.x, back.y, back.z, 2 + (int) (10 * k), 4.0, 6.0, 9.0, 0.15);
            }
            if (Config.G_SHAKE.get() && t % 10 == 0) {
                ModNetwork.shake(level, player.position(), 160.0, 0.2F + 0.6F * k, 0.6F);
            }
            if (t == state.charge - 20) {
                sound(player, at(player, KingGhidorahEntity.Head.MIDDLE.beamMouth), ModSounds.G_GHIDORAH_ROAR.get(), 20.0F);
            }
            return;
        }
        int firing = t - state.charge;
        if (firing < state.fire) {
            if (firing % 40 == 0) {
                sound(player, at(player, KingGhidorahEntity.Head.MIDDLE.beamMouth), ModSounds.MINUS_ZERO_2ND_FIRE_BEAM.get(), 24.0F);
            }
            double radius = GGhidorahEntity.BEAM_RADIUS * Config.G_BEAM_WIDTH.get();
            DamageSource source = ModDamageTypes.source(level, ModDamageTypes.ATOMIC_BREATH, player);
            boolean breaks = PlayerGodzilla.mayDestroy(player);
            Vec3 aim = aim(player);
            java.util.Map<LivingEntity, Integer> burnt = new java.util.HashMap<>();
            boolean unstable = Config.G_UNSTABLE.get();
            for (KingGhidorahEntity.Head head : KingGhidorahEntity.Head.values()) {
                int stops = GGhidorahEntity.stopsAt(head, state.fire);
                if (firing == stops && GGhidorahEntity.blastWhereItEnded(level, player, state.ends[head.ordinal()], breaks)) {
                    state.blasts++;
                }
                if (firing >= stops) {
                    continue;
                }
                Vec3 neck = at(player, GGhidorahEntity.firingNeck(head, firing, state.fire, unstable));
                Vec3 dir = GGhidorahEntity.beamDirection(head, neck, aim, player.getYRot(), state.recoilSeed, firing, state.fire,
                        unstable ? Config.G_RECOIL.get() : 0.0);
                Vec3 mouth = GGhidorahEntity.mouthFrom(neck, dir);
                BlockHitResult hit = GGhidorahEntity.castBeam(level, player, mouth, dir);
                Vec3 end = hit.getLocation();
                state.ends[head.ordinal()] = end;
                if (firing % 2 == 0) {
                    GGhidorahEntity.burnAlong(victims(player, new AABB(mouth, end).inflate(radius + 2.0)), mouth, end, radius,
                            Config.G_BREATH_DAMAGE.get().floatValue(), source, burnt);
                }
                GGhidorahEntity.strikeWithBeam(level, player, mouth, hit, breaks);
            }
            if (Config.G_SHAKE.get() && firing % 5 == 0) {
                ModNetwork.shake(level, player.position(), 240.0, 0.8F, 0.6F);
            }
            state.action = GGhidorahEntity.ACTION_G_FIRE;
            sendBreath(player, state);
            return;
        }
        if (firing == state.fire) {
            boolean breaks = PlayerGodzilla.mayDestroy(player);
            // (his middle head's beam, the last to give out)
            if (GGhidorahEntity.blastWhereItEnded(level, player, state.ends[KingGhidorahEntity.Head.MIDDLE.ordinal()], breaks)) {
                state.blasts++;
            }
            state.action = GGhidorahEntity.ACTION_G_RECOVER;
            sendBreath(player, state);
        }
        if (firing >= state.fire + state.recover) {
            state.breathReadyAt = player.tickCount + Config.G_BREATH_COOLDOWN.get() * 20;
            state.move = null;
            root(player, false);
            sendBreath(player, state);
        }
    }

    /** What's round where a beam strikes is struck down and flung. */
    private static void zap(ServerPlayer player, Vec3 at) {
        double r = KingGhidorahEntity.VAPORIZE_RADIUS;
        for (LivingEntity e : victims(player, new AABB(at, at).inflate(r))) {
            Vec3 c = e.getBoundingBox().getCenter();
            if (c.distanceTo(at) < r + e.getBbWidth() / 2.0 && e.hurt(player.damageSources().indirectMagic(player, player), damage())) {
                e.setDeltaMovement(e.getDeltaMovement().add(c.subtract(at).normalize().scale(0.8)).add(0.0, 1.0, 0.0));
                e.hurtMarked = true;
            }
        }
        player.serverLevel().sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    /** The entity a lift by {@code player} holds, if any (game tests). */
    @Nullable
    public static Entity lifted(Player player) {
        State state = STATES.get(player.getUUID());
        return state == null ? null : state.lifted;
    }

    private PlayerGhidorah() {
    }
}
