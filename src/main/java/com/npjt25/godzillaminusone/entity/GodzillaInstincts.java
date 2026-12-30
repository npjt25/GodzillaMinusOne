package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a Godzilla does as an animal would, round what he's made to do: turns his head to where he was hit from, and
 * remembers who hurt him; stops to look about him, and goes to see what blew up; looks a player over from a way off
 * before he makes up his mind; loses interest in something small that keeps away from him; swims under for a while.
 * None of it while anything else has him: a fight with a rival, a scene, an encounter's orders, his way home, a ship.
 */
public final class GodzillaInstincts {
    /** How long whoever hurt him badly is remembered, and gone after again if he comes across them (ticks). */
    static final int GRUDGE = 60 * 20;
    /** How much of his health a blow has to take to be remembered for. */
    private static final float GRUDGE_FROM = 0.004F;
    /** How long he goes after something small without getting at it before he's had enough of it, and leaves it be (ticks). */
    static final int BORED_AFTER = 20 * 20;
    static final int LEFT_ALONE = 40 * 20;
    /** A player is looked over from further off than this (blocks, times his size); nearer, he goes for them as ever. */
    static final double SIZES_UP_FROM = 56.0;
    private static final int LOOKED_OVER = 5 * 60 * 20;
    private static final double HEARS = 160.0;

    private final GodzillaEntity g;
    @Nullable
    private UUID grudge;
    private long grudgeTill;
    @Nullable
    private Vec3 glance;
    private int glanceTicks;
    /** Who he's not interested in, and till when (game time). */
    private final Map<UUID, Long> leftAlone = new HashMap<>();
    private final Map<UUID, Long> lookedOver = new HashMap<>();
    @Nullable
    private Player sizing;
    private int sizingTicks;
    @Nullable
    private UUID chasing;
    private int chased;
    private long chasedBlow;
    private int dive;
    private int nextDive = 1200;

    GodzillaInstincts(GodzillaEntity godzilla) {
        this.g = godzilla;
    }

    /** Hit, or shot at (hurt by it or not): he looks to where it came from, and it's remembered if it hurt. */
    void hitFrom(DamageSource source, float amount) {
        Entity by = source.getEntity();
        Vec3 from = by != null ? by.getEyePosition() : source.getSourcePosition();
        if (from == null || by == this.g) {
            return;
        }
        this.glance = from;
        this.glanceTicks = 50;
        if (by instanceof LivingEntity living) {
            this.leftAlone.remove(living.getUUID());
            if (living == this.sizing) {
                this.sizing = null;
            }
            if (amount >= this.g.getMaxHealth() * GRUDGE_FROM) {
                this.grudge = living.getUUID();
                this.grudgeTill = this.g.level().getGameTime() + GRUDGE;
            }
        }
    }

    /** Whether he's leaving {@code entity} be for now (not once it comes right up to him). */
    public boolean leavesAlone(LivingEntity entity) {
        Long till = this.leftAlone.get(entity.getUUID());
        double near = SIZES_UP_FROM * 0.5 * this.g.bodyScale();
        return till != null && this.g.level().getGameTime() < till && this.g.distanceToSqr(entity) > near * near;
    }

    public void leaveAlone(LivingEntity entity) {
        this.leftAlone.put(entity.getUUID(), this.g.level().getGameTime() + LEFT_ALONE);
    }

    /**
     * Whether he's still only looking {@code player} over (just come on them a way off): he stands and watches them for a
     * few seconds, and then goes for them, or, one time in three, goes his own way.
     */
    boolean sizesUp(Player player) {
        if (this.sizing == player) {
            return true;
        }
        long now = this.g.level().getGameTime();
        double near = SIZES_UP_FROM * this.g.bodyScale();
        Long seen = this.lookedOver.get(player.getUUID());
        if (this.sizing != null || !free() || player.isPassenger() || player == this.g.getLastHurtByMob() || player.getUUID().equals(this.grudge)
                || seen != null && now - seen < LOOKED_OVER || this.g.distanceToSqr(player) < near * near) {
            return false;
        }
        this.lookedOver.put(player.getUUID(), now);
        if (this.g.getRandom().nextInt(3) == 0) {
            return false;
        }
        this.sizing = player;
        this.sizingTicks = 70 + this.g.getRandom().nextInt(60);
        return true;
    }

    /** Whether he's looking somebody over (game tests). */
    @Nullable
    Player sizing() {
        return this.sizing;
    }

    /** Whether he's swimming under for a while. */
    boolean dives() {
        return this.dive > 0;
    }

    /** Whether nothing else has him: he's on his own time. */
    boolean free() {
        return Config.GODZILLA_INSTINCTS.get() && this.g.onHisOwnTime();
    }

    void tick(ServerLevel level) {
        LivingEntity target = this.g.getTarget();
        if (this.glanceTicks > 0) {
            this.glanceTicks--;
        }
        if (this.sizing != null && (--this.sizingTicks <= 0 || target != null || !this.sizing.isAlive() || this.sizing.level() != level)) {
            if (target == null && this.sizing.isAlive() && this.g.getRandom().nextInt(3) == 0) {
                leaveAlone(this.sizing);
            }
            this.sizing = null;
        }
        if (target != null && target.getUUID().equals(this.chasing) && this.g.attacksMade() == this.chasedBlow) {
            if (++this.chased > BORED_AFTER && insignificant(target) && Config.GODZILLA_INSTINCTS.get()) {
                leaveAlone(target);
                this.g.setTarget(null);
            }
        } else {
            this.chasing = target == null ? null : target.getUUID();
            this.chasedBlow = this.g.attacksMade();
            this.chased = 0;
        }
        if (this.dive > 0) {
            this.dive = target != null || !this.g.isSwimmingAtSurface() ? 0 : this.dive - 1;
        } else if (this.g.isSwimmingAtSurface() && free() && --this.nextDive <= 0) {
            this.dive = 300 + this.g.getRandom().nextInt(400);
            this.nextDive = 1200 + this.g.getRandom().nextInt(1800);
        }
        if (this.g.tickCount % 20 == 0) {
            long now = level.getGameTime();
            this.leftAlone.values().removeIf(till -> till < now);
            this.lookedOver.values().removeIf(at -> now - at > LOOKED_OVER);
            if (this.grudge != null && now > this.grudgeTill) {
                this.grudge = null;
            }
            if (this.grudge != null && target == null && free() && level.getEntity(this.grudge) instanceof LivingEntity them && them.isAlive()
                    && this.g.distanceToSqr(them) < HEARS * HEARS && this.g.isValidTarget(them)) {
                this.g.setTarget(them);
            }
        }
    }

    /** Nothing that matters to him: small, not a player's, not a machine, no rival of his. */
    private static boolean insignificant(LivingEntity target) {
        return !(target instanceof Player) && !(target instanceof ShindenEntity) && !(target instanceof TankEntity)
                && !(target instanceof KingGhidorahEntity) && !(target instanceof GhidorahEntity) && target.getMaxHealth() < 100.0F
                && !target.isPassenger();
    }

    /** After his goals have had their say: his head to where he was just hit from. */
    void look() {
        if (this.glanceTicks > 0 && this.glance != null && Config.GODZILLA_INSTINCTS.get() && !Rivals.rivals(this.g, this.g.getTarget())) {
            this.g.getLookControl().setLookAt(this.glance.x, this.glance.y, this.glance.z, 8.0F, 20.0F);
        }
    }

    /**
     * He stops, and looks: at a player he's come on; at what's just blown up, going nearer to see; or, now and then, at a
     * ship, a tank or anyone about, or only round him.
     */
    static final class Watch extends Goal {
        private final GodzillaEntity g;
        private int next;
        private int ticks;
        @Nullable
        private Vec3 at;
        @Nullable
        private Entity who;
        @Nullable
        private Vec3 heard;
        private boolean going;

        Watch(GodzillaEntity godzilla) {
            this.g = godzilla;
            this.next = 500 + godzilla.getRandom().nextInt(900);
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            GodzillaInstincts me = this.g.instincts;
            this.next -= 2;         // (asked every other tick)
            if (!me.free()) {
                return false;
            }
            this.going = false;
            this.at = null;
            this.who = me.sizing;
            if (this.who != null) {
                this.ticks = me.sizingTicks;
                return true;
            }
            Vec3 bang = Disturbances.latest(this.g, HEARS);
            if (bang != null && !bang.equals(this.heard)) {
                this.heard = bang;
                this.at = bang;
                this.going = this.g.position().subtract(bang).horizontalDistance() > 30.0 * this.g.bodyScale();
                this.ticks = this.going ? 500 : 100;
                return true;
            }
            if (this.next > 0) {
                return false;
            }
            this.next = 500 + this.g.getRandom().nextInt(900);
            this.ticks = 80 + this.g.getRandom().nextInt(80);
            this.who = nearby();
            return true;
        }

        @Nullable
        private Entity nearby() {
            double range = 96.0 * this.g.bodyScale();
            Entity best = null;
            double nearest = range * range;
            for (Entity e : this.g.level().getEntities(this.g, this.g.getBoundingBox().inflate(range, 48.0, range),
                    e -> e instanceof Player p && !p.isSpectator() || e instanceof TankEntity || e instanceof ShindenEntity || e instanceof ShinseiMaruEntity
                            || e instanceof TakaoEntity || e instanceof EmilyEntity)) {
                double d = e.distanceToSqr(this.g);
                if (d < nearest) {
                    nearest = d;
                    best = e;
                }
            }
            return best;
        }

        @Override
        public boolean canContinueToUse() {
            return this.ticks > 0 && this.g.instincts.free() && (this.who == null || this.who.isAlive());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.g.getNavigation().stop();
        }

        @Override
        public void tick() {
            this.ticks--;
            if (this.who != null) {
                this.g.getLookControl().setLookAt(this.who, 3.0F, 10.0F);
                return;
            }
            if (this.at != null) {
                this.g.getLookControl().setLookAt(this.at.x, this.at.y, this.at.z, 4.0F, 10.0F);
                if (this.going) {
                    if (this.g.position().subtract(this.at).horizontalDistance() < 24.0 * this.g.bodyScale()) {
                        this.going = false;
                        this.at = null;             // (there: a look round at what's left of it)
                        this.ticks = 100;
                    } else {
                        this.g.getMoveControl().setWantedPosition(this.at.x, this.g.getY(), this.at.z, 0.8);
                    }
                }
                return;
            }
            // (one side, the other, and back, slowly)
            float yaw = this.g.yBodyRot + 50.0F * Mth.sin(this.ticks / 24.0F);
            Vec3 to = this.g.getEyePosition().add(Vec3.directionFromRotation(4.0F, yaw).scale(60.0));
            this.g.getLookControl().setLookAt(to.x, to.y, to.z, 3.0F, 10.0F);
        }
    }
}
