package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * A Godzilla and a Takao that has made him angry (takaoGodzillaRetaliation): her shells tell him where she is, and once
 * he's done with what he's at he comes for her, through the water, and goes at her side with what he has: his jaws, his
 * claws, his tail; and shelled long enough, his breath. King Ghidorah still comes first, and nothing of an encounter's, his
 * hunt for an Emily or a display of his is broken off for her.
 */
final class WarshipFight {
    /** How long after the last of her shells he's still after her (ticks). */
    private static final int GRUDGE = 60 * 20;
    /** A ship with someone he hunts aboard: from this near (blocks), he'll go for her unprovoked. */
    private static final double SIGHT = 96.0;
    /** Further off than this, he's lost her. */
    private static final double LOST = 460.0;
    /** His breath on her: how near and how far off, how much of him her shells have to have cost him first, and how long he's had enough of it (ticks). */
    private static final double BREATH_NEAR = 45.0;
    private static final double BREATH_FAR = 180.0;
    static final double ONE_HAD_ENOUGH = 0.10;
    static final double ZERO_HAD_ENOUGH = 0.04;
    private static final int ONE_PATIENCE = 45 * 20;
    private static final int ZERO_PATIENCE = 30 * 20;
    /** What his blows do to her (Minus Zero's this many times as much). */
    static final float BITE = 140.0F;
    static final float CLAWS = 110.0F;
    static final float TAIL = 220.0F;
    private static final float ZERO_HARDER = 1.6F;

    private final GodzillaEntity g;
    @Nullable
    private TakaoEntity ship;
    private int grudge;
    private int since;
    private double cost;
    private int blows;
    private int breaths;
    /** The ship his breath's meant for. */
    @Nullable
    private TakaoEntity breathOn;

    WarshipFight(GodzillaEntity g) {
        this.g = g;
    }

    float harder(float amount) {
        return this.g instanceof GodzillaMinusZeroEntity ? amount * ZERO_HARDER : amount;
    }

    /** One of {@code by}'s shells has cost him {@code share} of his health. */
    void shelled(TakaoEntity by, double share) {
        if (!Config.TAKAO_RETALIATION.get() || by.isDoomed()) {
            return;
        }
        turnOn(by);
        this.cost += share;
        this.grudge = GRUDGE;
    }

    private void turnOn(TakaoEntity by) {
        if (this.ship != by) {
            this.ship = by;
            this.since = 0;
            this.cost = 0.0;
        }
    }

    /** The ship he's after: but not while something that comes before her has him. */
    @Nullable
    TakaoEntity engaged() {
        if (this.ship == null || this.ship.isRemoved() || this.ship.isDoomed()) {
            return null;
        }
        return this.g.isActive() && !this.g.isNoAi() && this.g.getHuntedBoat() == null && !this.g.inChase() && !this.g.isLyingInWait() && !this.g.isIntimidating() && !this.g.isPassenger()
                && !(this.g.getTarget() != null && Rivals.foes(this.g, this.g.getTarget())) ? this.ship : null;
    }

    /** Whatever he had against any of them. */
    void forget() {
        this.ship = null;
        this.grudge = 0;
        this.breathOn = null;
    }

    /** Whether he pays {@code e} no heed: anyone aboard one of them (it's her he goes for), and anyone else at all while he's after her. */
    boolean ignores(LivingEntity e) {
        if (Rivals.foes(this.g, e)) {
            return false;
        }
        return engaged() != null || e instanceof Player && TakaoDecks.shipOf(e) != null;
    }

    void tick(ServerLevel level) {
        keepOff(level);
        if (this.ship != null && (this.ship.isRemoved() || this.ship.isDoomed() || this.ship.level() != level || --this.grudge <= 0
                || this.ship.distanceToSqr(this.g) > LOST * LOST || !Config.TAKAO_RETALIATION.get())) {
            this.ship = null;
        }
        if (this.ship != null) {
            this.since++;
            if (engaged() != null && this.g.getTarget() != null && !this.g.isCharging()) {
                this.g.setTarget(null);
            }
        } else if ((this.g.tickCount + this.g.getId()) % 20 == 0 && Config.TAKAO_RETALIATION.get() && this.g.getTarget() == null && !this.g.isNoAi()) {
            look(level);
        }
    }

    /** One of them near with somebody he'd hunt aboard: he hunts her. */
    private void look(ServerLevel level) {
        for (TakaoEntity near : TakaoDecks.ships(level)) {
            if (near.isDoomed() || near.distanceToSqr(this.g) > SIGHT * SIGHT) {
                continue;
            }
            for (Player player : level.players()) {
                if (!Peace.spares(player) && player.isAlive() && TakaoDecks.shipOf(player) == near && this.g.minds(player)) {
                    turnOn(near);
                    this.grudge = GRUDGE / 2;
                    return;
                }
            }
        }
    }

    /** Where on her side he makes for: her nearest to him, at the water. */
    static Vec3 side(TakaoEntity ship, Entity from) {
        Vec3 on = ship.pose().on(from.position());
        Vec3 near = TakaoShape.get().nearest(new Vec3(on.x, 3.0, Mth.clamp(on.z, -92.0, 92.0)));
        return ship.pose().at(near);
    }

    /** Whether he's had enough of her shells to breathe on her: and he's clear to, from where he is. */
    private boolean breathes(TakaoEntity to, double off) {
        boolean zero = this.g instanceof GodzillaMinusZeroEntity;
        if (off < BREATH_NEAR * this.g.bodyScale() || off > BREATH_FAR || this.cost < (zero ? ZERO_HAD_ENOUGH : ONE_HAD_ENOUGH)
                || this.since < (zero ? ZERO_PATIENCE : ONE_PATIENCE) || !this.g.breathReady()) {
            return false;
        }
        Vec3 mouth = this.g.headPosition();
        Vec3 at = middle(to);
        Vec3 way = at.subtract(mouth);
        BlockHitResult wall = BeamPath.cast(this.g.level(), this.g, mouth, way.normalize(), way.length());
        return wall.getType() == HitResult.Type.MISS || TakaoDecks.clip(this.g.level(), mouth, wall.getLocation(), null) != null;
    }

    /** What he aims his breath at: the foot of her tower, the most of her there is to hit, with as much again above it. */
    static Vec3 middle(TakaoEntity ship) {
        return ship.pose().at(0.0, 12.0, 13.0);
    }

    /** His blow at her from {@code off} blocks away; whichever of them it's time for (each Godzilla to his own liking). */
    private void strike() {
        boolean zero = this.g instanceof GodzillaMinusZeroEntity;
        int r = this.g.getRandom().nextInt(10);
        boolean bites = zero ? r < 4 : r < 5;
        boolean tail = r >= (zero ? 7 : 8);
        this.blows++;
        this.g.strikeShip(bites, tail);
    }

    /** A blow of his landing at {@code at} ({@code reach} blocks round it, at Minus One's size): on any Takao there. */
    void blow(ServerLevel level, Vec3 at, double reach, float amount) {
        TakaoDecks.blow(level, at, reach * this.g.bodyScale(), harder(amount), this.g);
    }

    /** The ship he's about to breathe on, or breathing on now (null: his breath's for something else). */
    @Nullable
    TakaoEntity breathingOn() {
        return this.breathOn != null && !this.breathOn.isRemoved() ? this.breathOn : null;
    }

    void breathe(TakaoEntity ship) {
        this.breaths++;
        this.cost = 0.0;
        this.since = 0;
        this.breathOn = ship;
        this.g.breatheOnShip(ship);
    }

    void breathOver() {
        this.breathOn = null;
    }

    /** Her hull's not there to swim through: he's pushed clear of her side as she comes past him. */
    private void keepOff(ServerLevel level) {
        if (this.g.isNoAi() || this.g.inChase() || this.g.isPassenger() || this.g.isLyingInWait()) {
            return;
        }
        double body = 7.0 * this.g.bodyScale();
        for (TakaoEntity near : TakaoDecks.ships(level)) {
            if (!near.hasDecks()) {
                continue;
            }
            Vec3 on = near.pose().on(this.g.position());
            if (Math.abs(on.z) > TakaoShape.HALF || on.y > 12.0 || on.y < TakaoShape.KEEL - 34.0 * this.g.bodyScale()) {
                continue;
            }
            double in = TakaoShape.get().halfBeam(on.z, true) + body - Math.abs(on.x);
            if (in > 0.0 && !(this.g.isSwimmingAtSurface() && on.y < TakaoShape.KEEL - 14.0 * this.g.bodyScale())) {
                Vec3 out = near.pose().out(new Vec3(on.x < 0.0 ? -1.0 : 1.0, 0.0, 0.0)).multiply(1.0, 0.0, 1.0).normalize().scale(Math.min(1.0, in));
                this.g.setPos(this.g.getX() + out.x, this.g.getY(), this.g.getZ() + out.z);
            }
        }
    }

    /** How many times he's gone at her, and breathed on her (game tests). */
    int blows() {
        return this.blows;
    }

    int breaths() {
        return this.breaths;
    }

    static final class After extends Goal {
        private final GodzillaEntity g;

        After(GodzillaEntity g) {
            this.g = g;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.g.warship.engaged() != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            WarshipFight fight = this.g.warship;
            TakaoEntity ship = fight.engaged();
            if (ship == null) {
                return;
            }
            Vec3 side = side(ship, this.g);
            this.g.getLookControl().setLookAt(side.x, side.y + 4.0, side.z, 10.0F, 10.0F);
            if (this.g.isCharging() || this.g.isStunned()) {
                return;
            }
            double s = this.g.bodyScale();
            double off = Math.sqrt(side.subtract(this.g.position()).horizontalDistanceSqr());
            boolean swims = this.g.isSwimmingAtSurface();
            double stand = (swims ? 22.0 : 13.0) * s;
            boolean free = this.g.readyToStrike();
            if (free && fight.breathes(ship, off)) {
                fight.breathe(ship);
                return;
            }
            if (this.g.isReared()) {
                this.g.faceTowards(side.x, side.z, 3.0F);
                return;
            }
            boolean faces = this.g.faceTowards(side.x, side.z, 3.0F) < 30.0F;
            if (free && faces && off < stand + 5.0 * s) {
                fight.strike();
            }
            if (off > stand) {
                this.g.getMoveControl().setWantedPosition(side.x, this.g.getY(), side.z, 1.0);
            }
        }
    }
}
