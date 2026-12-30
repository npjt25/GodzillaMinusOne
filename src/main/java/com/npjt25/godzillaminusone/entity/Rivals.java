package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Godzilla Minus Zero and King Ghidorah, rivals.
 * <ul>
 * <li>Within {@link #RANGE} of each other, each makes the other his target before anything else, mobs and players
 * alike (GodzillaEntity's and KingGhidorahEntity's preferRival); Minus Zero, seeing King Ghidorah, roars and then
 * charges his breath at once.</li>
 * <li>Between them, an attack takes {@link #SHARE} of the other's health (neither is hurt by anything but naval mines
 * otherwise); a heavy one ({@link #HEAVY} times as much): Minus Zero's atomic breath (his first beam and its blast, his
 * second beam and its blast), King Ghidorah's gravity beams, his flying slam (his lift: {@link #LIFT}). An attack lands once, however
 * long it burns or however many times it touches him: a beam that sweeps over him for seconds is one blow.</li>
 * </ul>
 */
public final class Rivals {
    /** How close they have to be for each to put the other first. */
    public static final double RANGE = 160.0;
    /** ...and King Ghidorah turning into G-Ghidorah, or turned: he goes further off for it, and it's the end of one of them. */
    public static final double LAST_STAND_RANGE = 240.0;
    /** What an attack of one takes from the other: a twentieth of his health... */
    public static final float SHARE = 1.0F / 20.0F;
    /** ...and a heavy one four times that. */
    public static final float HEAVY = 4.0F;
    /** King Ghidorah's blue anti-gravity beams: a third of a heavy one. */
    public static final float LIFT = HEAVY / 3.0F;

    /** The last attack that landed on each of them (whose, and which). */
    private static final Map<LivingEntity, Landed> LANDED = new WeakHashMap<>();

    private record Landed(int attacker, long attack) {
    }

    private Rivals() {
    }

    /**
     * Whether {@code a} and {@code b} hurt each other as rivals do ({@link #blow}): King Ghidorah and a Godzilla, Minus
     * Zero or Minus One. (Minus One brought down by King Ghidorah gets up once, after a minute; the next time it's for
     * good: GodzillaEntity.die.)
     */
    public static boolean foes(@Nullable Entity a, @Nullable Entity b) {
        return a instanceof GodzillaEntity && b instanceof KingGhidorahEntity || a instanceof KingGhidorahEntity && b instanceof GodzillaEntity;
    }

    /**
     * Whether a blow of {@code by}'s shoves {@code victim} back as it would anything else: not King Ghidorah and a Godzilla.
     * They're as heavy as each other, and thrown a dozen blocks back by every bite, Godzilla lost more ground than he could
     * walk in before the next: he never got near enough to hit back. What drives them back is every third blow ({@link #landed}).
     */
    public static boolean shoves(Entity by, Entity victim) {
        return !foes(by, victim);
    }

    /** Whether {@code a} and {@code b} are rivals: one Godzilla Minus Zero, the other King Ghidorah. */
    public static boolean rivals(@Nullable Entity a, @Nullable Entity b) {
        return a instanceof GodzillaMinusZeroEntity && b instanceof KingGhidorahEntity
                || a instanceof KingGhidorahEntity && b instanceof GodzillaMinusZeroEntity;
    }

    /** Whether a rival is in the fight: alive, Minus Zero on his feet, King Ghidorah out of the ground. */
    static boolean fighting(LivingEntity e) {
        if (!e.isAlive()) {
            return false;
        }
        if (e instanceof GodzillaEntity godzilla) {
            return godzilla.isActive() && !godzilla.inChase() && !godzilla.heldForScene();
        }
        return !(e instanceof KingGhidorahEntity ghidorah) || !ghidorah.inEntrance() && !ghidorah.stormScript().hidden() && !ghidorah.inScene();
    }

    /** The nearest rival of {@code self} that's in the fight within {@link #RANGE}, or null (none: or he has no rival). */
    @Nullable
    public static LivingEntity nearest(ServerLevel level, LivingEntity self) {
        Class<? extends LivingEntity> rival = self instanceof GodzillaMinusZeroEntity ? KingGhidorahEntity.class
                : self instanceof KingGhidorahEntity ? GodzillaMinusZeroEntity.class : null;
        if (rival == null) {
            return null;
        }
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(rival, self.getBoundingBox().inflate(LAST_STAND_RANGE), Rivals::fighting)) {
            double d = e.distanceToSqr(self);
            double range = lastStand(self) || lastStand(e) ? LAST_STAND_RANGE : RANGE;
            if (d <= range * range && d < nearest) {
                nearest = d;
                best = e;
            }
        }
        return best;
    }

    /** (Server) {@code king} is dead: Godzilla Minus Zero, if it's him he was fighting, is done here, and goes back to the sea. */
    static void over(KingGhidorahEntity king, DamageSource source) {
        if (!(king.level() instanceof ServerLevel level)) {
            return;
        }
        for (GodzillaMinusZeroEntity zero : level.getEntitiesOfClass(GodzillaMinusZeroEntity.class, king.getBoundingBox().inflate(LAST_STAND_RANGE))) {
            if (zero.getTarget() == king || source.getEntity() == zero || king.getUUID().equals(zero.getHunted())) {
                zero.wayHome.owe();
            }
        }
    }

    private static boolean lastStand(LivingEntity e) {
        return e instanceof GGhidorahEntity || e instanceof KingGhidorahEntity king && king.isTransformingToG();
    }

    /**
     * What a blow takes from {@code victim}, if it's his rival's attack: null if it isn't (his own rules decide: the
     * heat round Minus Zero as he charges, or his footsteps, aren't attacks); 0 if this attack has landed on him
     * already; else his share of his health ({@link #SHARE}, or {@link #HEAVY} times it).
     */
    @Nullable
    public static Float blow(LivingEntity victim, DamageSource source) {
        Entity attacker = source.getEntity();
        if (victim.level().isClientSide || !foes(victim, attacker) || source.is(ModDamageTypes.RADIATION)
                || source.is(ModDamageTypes.STOMP) || source.is(ModDamageTypes.KAIJU)) {
            return null;
        }
        long attack;
        float times;
        if (attacker instanceof KingGhidorahEntity ghidorah) {
            attack = ghidorah.rivalAttackId();
            times = ghidorah.isLiftBlow() ? LIFT : ghidorah.heavyRivalAttack() ? HEAVY : 1.0F;
        } else {
            GodzillaEntity zero = (GodzillaEntity) attacker;      // (Minus Zero, or Minus One)
            attack = zero.rivalAttackId(source);
            times = zero.heavyRivalAttack(source) ? HEAVY : 1.0F;
        }
        Landed landed = new Landed(attacker.getId(), attack);
        if (landed.equals(LANDED.get(victim))) {
            return 0.0F;
        }
        LANDED.put(victim, landed);
        return victim.getMaxHealth() * SHARE * times;
    }

    /** Minus Zero and King Ghidorah: how many blows of the other's land on one before he's knocked back by it. */
    public static final int BLOWS_TO_KNOCK_BACK = 3;
    /** The other's blows that have landed on each since he was last knocked back. */
    private static final Map<LivingEntity, Integer> TAKEN = new WeakHashMap<>();

    /**
     * A blow of his rival's has landed on {@code victim} (it's hurt him: {@link #blow}). Every third one on either of
     * Minus Zero and King Ghidorah drives him back {@link KnockedBack#DISTANCE} blocks, out of whatever he was doing,
     * and the two of them walk straight back at each other from there. Not while he's off the ground, held,
     * or at something that can't be broken off (his breath): then the next blow that lands does it.
     */
    static void landed(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity by) || !rivals(victim, by) || !victim.isAlive()) {
            return;
        }
        int taken = TAKEN.merge(victim, 1, Integer::sum);
        if (taken < BLOWS_TO_KNOCK_BACK) {
            return;
        }
        boolean knocked = victim instanceof GodzillaEntity godzilla ? godzilla.knockBack(by)
                : victim instanceof KingGhidorahEntity ghidorah && ghidorah.knockBack(by);
        if (knocked) {
            TAKEN.remove(victim);
            TAKEN.remove(by);           // (they start again even)
            if (by instanceof GodzillaEntity godzilla) {
                godzilla.closeIn(KnockedBack.TICKS + KnockedBack.CLOSING_IN);
            } else if (by instanceof KingGhidorahEntity ghidorah) {
                ghidorah.closeIn(KnockedBack.TICKS + KnockedBack.CLOSING_IN);
            }
        }
    }

    /** One of them's been knocked right out by the other: they start again even, no blows counted. */
    static void even(LivingEntity a, LivingEntity b) {
        TAKEN.remove(a);
        TAKEN.remove(b);
    }

    /** Whether {@code attack} of {@code by}'s has landed on {@code victim} ({@link #blow}). */
    static boolean struck(LivingEntity victim, Entity by, long attack) {
        return new Landed(by.getId(), attack).equals(LANDED.get(victim));
    }

    /** Where one of them shifts his ground to, in a fight: a way round the other ({@code dir}: 1 or -1), a little further off. */
    static Vec3 round(LivingEntity who, LivingEntity other, int dir) {
        double a = Math.atan2(who.getZ() - other.getZ(), who.getX() - other.getX()) + dir * 0.6;
        double d = Math.min(who.position().subtract(other.position()).horizontalDistance() + 6.0, 70.0);
        return new Vec3(other.getX() + Math.cos(a) * d, who.getY(), other.getZ() + Math.sin(a) * d);
    }

    /** For the game tests: how many of his rival's blows he's taken since he was last knocked back. */
    public static int taken(LivingEntity victim) {
        return TAKEN.getOrDefault(victim, 0);
    }

    /** The blow itself: from the same attacker, through his rival's armour (so it takes just his share). */
    public static DamageSource damage(LivingEntity victim, DamageSource blow) {
        return ModDamageTypes.source(victim.level(), ModDamageTypes.KAIJU, blow.getDirectEntity(), blow.getEntity());
    }

    /** For the game tests: forget what has landed on him (a new fight). */
    public static void forget(LivingEntity victim) {
        LANDED.remove(victim);
        TAKEN.remove(victim);
    }
}
