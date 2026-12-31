package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * Ghidorah after an aircraft: from behind it, in from its side, down on it from above, beside its cockpit, low over the
 * land after it; what it goes over to next chosen by where the two of them are, never the same thing on and on. It flies
 * with weight: speed gathered and lost, turns banked into, no faster than its multiplier of the aircraft's own cruising
 * speed, so good flying shakes it off. It knows where an aircraft is while it sees or hears it, and looks for it a while
 * where it lost it. (The server's; ticked by GhidorahEntity in the air.)
 */
public final class GhidorahHunt {
    /** What it's at: at the least and at the most this long (ticks), and this long before it does it again. */
    public enum Maneuver {
        NONE(0, 0, 0), DETECTING(12, 24, 0), TAKEOFF_PURSUIT(0, 200, 0), APPROACHING(20, 600, 0), REAR_PURSUIT(60, 260, 0),
        SIDE_INTERCEPTION(30, 200, 160), PARALLEL_FLIGHT(40, 100, 700), CLIMBING(40, 240, 0), DIVING_ATTACK(20, 160, 700),
        CLOSE_RANGE_BITE(GhidorahEntity.AIR_BITE_TICKS, GhidorahEntity.AIR_BITE_TICKS, 0), LIGHTNING_ATTACK(20, 200, 0),
        LOW_ALTITUDE_PURSUIT(40, 260, 0), EVASIVE_RECOVERY(40, 80, 0), REPOSITIONING(60, 120, 0), SEARCHING(20, Integer.MAX_VALUE, 0),
        DISENGAGING(60, 60, 0);

        final int least;
        final int most;
        final int rest;

        Maneuver(int least, int most, int rest) {
            this.least = least;
            this.most = most;
            this.rest = rest;
        }
    }

    /** Next to an aircraft's cruising speed: watching it, getting its breath back. */
    private static final double SPEED_WATCHING = 0.75;
    private static final double SPEED_RECOVERING = 0.85;
    /** It'll fly no slower and no faster than this, whatever it's after (blocks a tick). */
    private static final double SLOWEST = 0.6;
    private static final double FASTEST = 3.5;
    /** The fastest it comes down on something (blocks a tick); and how much of what it's too low by it climbs in a tick. */
    private static final double SINK = 1.7;
    private static final double CLIMB = 0.06;
    /** How far ahead it reckons where an aircraft will be, at most (ticks). */
    private static final double FORESIGHT = 60.0;
    /** This low over the land (blocks) an aircraft's down low. */
    private static final double LOW = 28.0;

    private final GhidorahEntity it;
    private Maneuver now = Maneuver.NONE;
    private Maneuver before = Maneuver.NONE;
    private int ticks;
    private final Map<Maneuver, Integer> resting = new EnumMap<>(Maneuver.class);
    /** (Game tests and the harness: this one, over and over, but for its bite and its lightning.) */
    @Nullable
    private Maneuver only;
    private double side = 1.0;
    /** Cutting in: out wide enough, and on its way across. */
    private boolean crossing;
    private int biteAt;
    /** Where it last knew the aircraft to be, how that was going, and turning (radians a tick), and when. */
    private Vec3 at = Vec3.ZERO;
    private Vec3 going = Vec3.ZERO;
    private double veering;
    private int knownAt = Integer.MIN_VALUE / 2;
    @Nullable
    private Entity plane;
    private double land;
    private int landAt;

    GhidorahHunt(GhidorahEntity it) {
        this.it = it;
    }

    public Maneuver maneuver() {
        return this.now;
    }

    public int ticks() {
        return this.ticks;
    }

    public void only(@Nullable Maneuver only) {
        this.only = only;
        if (only != null) {
            to(only);
        }
    }

    /** (Game tests and the harness) its next bite, whenever it can. */
    public void hungry() {
        this.biteAt = 0;
    }

    // ------------------------------------------------------------------ what it knows

    /** An aircraft: this mod's planes, and any other mod's that somebody's up in the air in and that isn't a creature. */
    static boolean isAircraft(Entity e) {
        if (e instanceof ShindenEntity || e instanceof EmilyEntity) {
            return true;
        }
        String mod = net.minecraft.world.entity.EntityType.getKey(e.getType()).getNamespace();
        return !(e instanceof net.minecraft.world.entity.LivingEntity) && !mod.equals("minecraft") && !mod.equals(com.npjt25.godzillaminusone.GodzillaMinusOne.MODID)
                && !e.onGround() && !e.isInWater();
    }

    private static boolean engineOn(Entity plane) {
        return plane instanceof ShindenEntity s ? s.isEngineRunning() : !(plane instanceof EmilyEntity e) || e.isEngineRunning();
    }

    /** Whether it can tell where {@code plane} is: in sight, or near enough to hear. */
    boolean senses(Entity plane) {
        double d2 = this.it.distanceToSqr(plane);
        double heard = Config.GHIDORAH_HEARS.get();
        double seen = Config.GHIDORAH_SEES.get();
        return d2 < heard * heard && engineOn(plane) || d2 < seen * seen && this.it.sees(plane);
    }

    /** Still after {@code plane}: near enough, and seen or heard not too long ago. */
    boolean keeps(Entity plane) {
        double far = Config.GHIDORAH_KEEPS.get();
        return this.it.distanceToSqr(plane) < far * far && (this.plane != plane || this.it.tickCount - this.knownAt < Config.GHIDORAH_REMEMBERS.get() * 20);
    }

    /** What it's after is up in {@code plane}: a moment to take it in, on the ground; then it's off after it. */
    boolean noticed(Entity plane) {
        if (this.now != Maneuver.DETECTING) {
            to(Maneuver.DETECTING);
            this.plane = plane;
        }
        this.ticks++;
        if (this.ticks < Maneuver.DETECTING.least + this.it.getId() % 12) {
            return false;
        }
        to(Maneuver.TAKEOFF_PURSUIT);
        return true;
    }

    private void know(ServerLevel level, Entity plane) {
        if (plane != this.plane) {
            this.plane = plane;
            this.going = Vec3.ZERO;
            this.veering = 0.0;
            this.knownAt = this.it.tickCount;
            this.at = plane.getBoundingBox().getCenter();
            return;
        }
        if (this.it.tickCount % 10 == 0 && senses(plane)) {
            this.knownAt = this.it.tickCount;
        }
        if (this.it.tickCount - this.knownAt <= 20) {
            Vec3 was = this.going;
            this.going = this.it.trackedGoing();
            this.at = plane.getBoundingBox().getCenter();
            if (was.horizontalDistance() > 0.3 && this.going.horizontalDistance() > 0.3) {
                double turned = Mth.wrapDegrees((Mth.atan2(this.going.z, this.going.x) - Mth.atan2(was.z, was.x)) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                this.veering += (Mth.clamp(turned, -0.08, 0.08) - this.veering) * 0.2;
            }
        } else if (this.it.tickCount - this.knownAt <= 40) {
            this.at = this.at.add(this.going);      // (just out of its sight: as it was going)
        }
    }

    /** Where it'll be in {@code t} ticks, if it goes on as it's going (and turning), no further ahead than it can tell. */
    private Vec3 ahead(double t) {
        t = Mth.clamp(t, 0.0, FORESIGHT);
        return this.at.add(this.going.yRot((float) (-this.veering * t * 0.5)).scale(t));
    }

    // ------------------------------------------------------------------ choosing

    private void to(Maneuver next) {
        if (this.now.rest > 0) {
            this.resting.put(this.now, this.it.tickCount + this.now.rest);
        }
        this.before = this.now;
        this.now = next;
        this.ticks = 0;
        this.crossing = false;
        if (next == Maneuver.SIDE_INTERCEPTION || next == Maneuver.PARALLEL_FLIGHT) {
            // (the side it's on already)
            Vec3 way = way();
            double on = this.it.position().subtract(this.at).dot(new Vec3(-way.z, 0.0, way.x));
            this.side = Math.abs(on) > 8.0 ? Math.signum(on) : this.it.getRandom().nextBoolean() ? 1.0 : -1.0;
        } else if (next == Maneuver.EVASIVE_RECOVERY) {
            this.side = this.it.getRandom().nextBoolean() ? 1.0 : -1.0;
        }
        this.it.showManeuver(next);
    }

    /** Broken off, whatever it was at (forced down, or nothing to hunt any more). */
    void end() {
        if (this.now != Maneuver.NONE) {
            to(Maneuver.NONE);
            this.plane = null;
        }
    }

    private boolean rested(Maneuver m) {
        return this.resting.getOrDefault(m, Integer.MIN_VALUE) <= this.it.tickCount && this.before != m && this.now != m;
    }

    private Maneuver choose(double d, double off, boolean low) {
        if (this.only != null) {
            return this.only;
        }
        if (d > 140.0) {
            return Maneuver.APPROACHING;
        }
        if (off > 100.0 && rested(Maneuver.REPOSITIONING)) {
            return Maneuver.REPOSITIONING;      // (it's got behind it)
        }
        if (low && Config.GHIDORAH_LOW.get()) {
            return this.now == Maneuver.LOW_ALTITUDE_PURSUIT && Config.GHIDORAH_INTERCEPTION.get() && rested(Maneuver.SIDE_INTERCEPTION)
                    ? Maneuver.SIDE_INTERCEPTION : Maneuver.LOW_ALTITUDE_PURSUIT;
        }
        double rear = this.now == Maneuver.REAR_PURSUIT ? 0.2 : 4.0;
        double cut = Config.GHIDORAH_INTERCEPTION.get() && rested(Maneuver.SIDE_INTERCEPTION) ? 2.0 : 0.0;
        double dive = Config.GHIDORAH_DIVE.get() && rested(Maneuver.CLIMBING) && rested(Maneuver.DIVING_ATTACK) ? 2.0 : 0.0;
        double beside = Config.GHIDORAH_PARALLEL.get() && rested(Maneuver.PARALLEL_FLIGHT) && d < 80.0 && !this.it.badlyHurt() ? 1.0 : 0.0;
        double r = this.it.getRandom().nextDouble() * (rear + cut + dive + beside);
        return (r -= rear) < 0.0 ? Maneuver.REAR_PURSUIT : (r -= cut) < 0.0 ? Maneuver.SIDE_INTERCEPTION : r < dive ? Maneuver.CLIMBING : Maneuver.PARALLEL_FLIGHT;
    }

    // ------------------------------------------------------------------ hunting

    private Vec3 way() {
        Vec3 h = this.going.multiply(1.0, 0.0, 1.0);
        return h.length() > 0.2 ? h.normalize() : Vec3.directionFromRotation(0.0F, this.plane == null ? this.it.getYRot() : this.plane.getYRot());
    }

    /** How fast {@code plane} cruises (blocks a tick). */
    private double cruise() {
        return this.plane instanceof ShindenEntity ? Config.SHINDEN_MAX_SPEED.get() * 0.9
                : this.plane instanceof EmilyEntity ? Config.EMILY_CRUISE_SPEED.get() / 20.0 : Math.max(0.9, this.going.length());
    }

    private double speed(double share) {
        return Mth.clamp(cruise() * share * this.it.speedFactor(), SLOWEST, FASTEST);
    }

    /** How far its tail is behind where it is, and its wings to either side (blocks). */
    private double tailLength() {
        return this.plane instanceof EmilyEntity ? 13.0 : this.plane instanceof ShindenEntity || this.plane == null ? 0.0 : this.plane.getBbWidth() * 0.5;
    }

    private double halfSpan() {
        return this.plane instanceof EmilyEntity ? 19.0 : this.plane == null ? 6.0 : Math.max(6.0, this.plane.getBbWidth() * 0.5 + 2.0);
    }

    /** One tick after {@code plane}. */
    void tick(ServerLevel level, Entity plane) {
        know(level, plane);
        boolean lost = this.it.tickCount - this.knownAt > 40;
        this.ticks++;
        Vec3 mouth = this.it.mouth();
        double d = mouth.distanceTo(this.at);
        double off = Math.abs(Mth.wrapDegrees(this.it.yawTo(this.at) - this.it.getYRot()));
        boolean low = this.at.y - this.it.groundAt(this.at) < LOW;
        if (this.now == Maneuver.CLOSE_RANGE_BITE) {
            biting(level);
            return;
        }
        if (this.now == Maneuver.NONE || this.now == Maneuver.TAKEOFF_PURSUIT || this.now == Maneuver.DISENGAGING || this.now == Maneuver.SEARCHING && !lost) {
            to(this.now == Maneuver.NONE ? Maneuver.DETECTING : this.only != null ? this.only : Maneuver.APPROACHING);
        } else if (lost && this.now != Maneuver.SEARCHING) {
            to(Maneuver.SEARCHING);
        }
        boolean over = this.ticks > this.now.most;
        switch (this.now) {
            case DETECTING -> {
                fly(level, this.it.position().add(heading().scale(60.0)), speed(SPEED_WATCHING), false, 0.4, 14.0);
                if (this.ticks >= Maneuver.DETECTING.least + this.it.getId() % 12) {
                    to(choose(d, off, low));
                }
            }
            case APPROACHING -> {
                Vec3 to = ahead(d / closing()).subtract(way().scale(30.0));
                fly(level, bodyFor(to), speed(Config.GHIDORAH_SPEED_CLOSING.get()), off > 60.0, 1.2, low ? 8.0 : 16.0);
                if (d < 75.0 && this.ticks >= this.now.least || over) {
                    to(choose(d, off, low));
                }
            }
            case REAR_PURSUIT, LOW_ALTITUDE_PURSUIT -> rear(level, d, off, low, over);
            case LIGHTNING_ATTACK -> lightning(d, off, over);
            case SIDE_INTERCEPTION -> cutIn(level, d, over);
            case PARALLEL_FLIGHT -> {
                Vec3 way = way();
                Vec3 beside = this.at.add(way.scale(this.plane instanceof EmilyEntity ? 8.0 : 0.0))
                        .add(new Vec3(-way.z, 0.0, way.x).scale(this.side * (halfSpan() + 13.0)));
                this.it.keepUp(beside, this.it.position().add(way.scale(60.0)), this.going, speed(aggressive()), clear(level, 12.0));
                if (over || this.ticks > this.now.least && (d > 120.0 || low && !Config.GHIDORAH_LOW.get())) {
                    to(this.only != null ? this.only : choose(d, off, low));
                }
            }
            case CLIMBING -> {
                // (up over it and behind it: from straight above there's no coming down on it)
                fly(level, ahead(40.0).subtract(way().scale(70.0)).add(0.0, 85.0, 0.0), speed(Config.GHIDORAH_SPEED_NORMAL.get()), false, 0.6, 16.0);
                double up = this.it.getY() - this.at.y;
                if (up > 60.0 && this.ticks >= this.now.least) {
                    to(Maneuver.DIVING_ATTACK);
                } else if (over) {
                    to(choose(d, off, low));
                }
            }
            case DIVING_ATTACK -> dive(level, d, low, over);
            case EVASIVE_RECOVERY -> {
                Vec3 on = heading().yRot((float) (this.side * 0.6)).scale(80.0);
                fly(level, this.it.position().add(on).add(0.0, 25.0, 0.0), speed(SPEED_RECOVERING), false, 0.4, 16.0);
                if (over || this.ticks >= this.now.least && d > 70.0) {
                    to(choose(d, off, low));
                }
            }
            case REPOSITIONING -> {
                fly(level, bodyFor(ahead(30.0).subtract(way().scale(45.0)).add(0.0, 15.0, 0.0)), speed(Config.GHIDORAH_SPEED_NORMAL.get()), true, 0.8, 14.0);
                if (over || this.ticks >= this.now.least && off < 40.0) {
                    to(choose(d, off, low));
                }
            }
            default -> search(level);
        }
        lowOverTheLand(level);
    }

    private double aggressive() {
        return Config.GHIDORAH_SPEED_AGGRESSIVE.get();
    }

    /** How fast it's gaining on it, near enough (blocks a tick). */
    private double closing() {
        return Math.max(0.4, this.it.getDeltaMovement().subtract(this.going).length());
    }

    private Vec3 heading() {
        return Vec3.directionFromRotation(0.0F, this.it.getYRot());
    }

    /** Where its body is for its mouth to be at {@code mouth}. */
    private Vec3 bodyFor(Vec3 mouth) {
        Vec3 to = mouth.subtract(this.it.position());
        return mouth.subtract(this.it.mouthFrom(GhidorahEntity.pitchOf(to.y - 19.0, to.horizontalDistance()), 0.0F));
    }

    /** On its way for its mouth to be where the aircraft will be, both there together: how soon at the soonest, no faster than this on the level. */
    private double soonest(double top) {
        double t = 10.0;
        for (int i = 0; i < 3; i++) {
            Vec3 to = bodyFor(ahead(t)).subtract(this.it.position());
            t = Math.max(3.0, Math.max(to.horizontalDistance() / top, to.y < 0.0 ? -to.y / SINK : to.y / 1.1));
        }
        return t;
    }

    /** One tick towards that, in {@code t}. */
    private void meet(ServerLevel level, double t, double top, double over) {
        Vec3 at = this.it.position();
        Vec3 to = bodyFor(ahead(t));
        double up = Mth.clamp((to.y - at.y) / t, -SINK, 1.1);
        fly(level, new Vec3(to.x, at.y + up / CLIMB, to.z), Mth.clamp(to.subtract(at).horizontalDistance() / t, SLOWEST, top), true, SINK, over);
    }

    /** Behind it, falling back and closing in; its jaws snapping at its tail when they've had their rest; its lightning, recharged, from further back. */
    private void rear(ServerLevel level, double d, double off, boolean low, boolean over) {
        boolean bite = biteReady();
        double gap = tailLength() + (bite ? GhidorahEntity.TAIL_CLOSE - 1.0 : 22.0 + 6.0 * (1.0 - Math.cos(this.ticks * 0.05)));
        double fast = speed(d > 60.0 ? Config.GHIDORAH_SPEED_CLOSING.get() : aggressive());
        this.it.keepUp(this.at.subtract(way().scale(gap)), this.at, this.going, fast, clear(level, this.now == Maneuver.LOW_ALTITUDE_PURSUIT ? 3.0 : 9.0));
        if (bite && off < 25.0 && this.it.mouth().distanceTo(this.at.subtract(way().scale(tailLength()))) < GhidorahEntity.TAIL_CLOSE + 3.0 && this.it.startAirBite()) {
            to(Maneuver.CLOSE_RANGE_BITE);
            return;
        }
        if (this.it.lightningReady() && this.ticks > 40) {
            to(Maneuver.LIGHTNING_ATTACK);
        } else if (over || d > 160.0 && this.ticks > this.now.least || this.ticks > this.now.least && off > 100.0
                || (this.now == Maneuver.LOW_ALTITUDE_PURSUIT) != low && this.ticks > this.now.least && Config.GHIDORAH_LOW.get()) {
            to(choose(d, off, low));
        }
    }

    private boolean biteReady() {
        return Config.GHIDORAH_AIR_BITE.get() && this.it.tickCount >= this.biteAt;
    }

    /** Dropped back out of its reach, and its lightning; then on after it. */
    private void lightning(double d, double off, boolean over) {
        double back = tailLength() + GhidorahEntity.TAIL_FIRE;
        this.it.keepUp(this.at.subtract(way().scale(Mth.clamp(d, back, 70.0))), this.at, this.going, speed(Config.GHIDORAH_SPEED_NORMAL.get()),
                clear((ServerLevel) this.it.level(), 5.0));
        if (this.it.getAction() == GhidorahEntity.ACTION_LIGHTNING) {
            return;
        }
        if (this.it.lightningReady() && !over) {
            if (d > back - 4.0 && d < 110.0 && off < 30.0 && this.it.sees(this.plane)) {
                this.it.startLightning();
            }
            return;
        }
        to(choose(d, off, this.at.y - this.it.groundAt(this.at) < LOW));
    }

    /** Out wide to one side of it, then across, to be where it'll be; its jaws at it as it goes by, and on past, round in a wide turn. */
    private void cutIn(ServerLevel level, double d, boolean over) {
        Vec3 way = way();
        Vec3 right = new Vec3(-way.z, 0.0, way.x);
        double out = this.it.mouth().subtract(this.at).dot(right) * this.side;
        boolean low = this.at.y - this.it.groundAt(this.at) < LOW;
        if (!this.crossing) {
            fly(level, bodyFor(ahead(35.0).add(right.scale(this.side * 75.0)).add(0.0, 4.0, 0.0)), speed(aggressive()), true, 0.8, low ? 8.0 : 14.0);
            this.crossing = out > 45.0 || this.ticks > 90;
            return;
        }
        double t = soonest(speed(aggressive()));
        meet(level, t, speed(aggressive()), low ? 6.0 : 12.0);
        if (strikeInPassing(t)) {
            return;
        }
        if (over || out < -10.0 || d < 6.0) {
            to(Maneuver.EVASIVE_RECOVERY);
        }
    }

    /** Down on it out of the sky, its wings folded; its jaws at it as it goes by; and pulled out under it, well over the land. */
    private void dive(ServerLevel level, double d, boolean low, boolean over) {
        double t = soonest(speed(Config.GHIDORAH_SPEED_DIVE.get()));
        meet(level, t, speed(Config.GHIDORAH_SPEED_DIVE.get()), low ? 7.0 : 12.0);
        if (strikeInPassing(t)) {
            return;
        }
        if (over || this.it.mouth().y < this.at.y - 6.0) {
            to(this.it.getRandom().nextBoolean() ? Maneuver.EVASIVE_RECOVERY : Maneuver.REAR_PURSUIT);
        }
    }

    /** Its jaws opened when they'd be on it as they shut. */
    private boolean strikeInPassing(double in) {
        if (biteReady() && in < GhidorahEntity.AIR_BITE_TICK + 1.0 && in > 13.0 && this.it.startAirBite()) {
            to(Maneuver.CLOSE_RANGE_BITE);
            return true;
        }
        return false;
    }

    /** Biting: from behind, lunged at its tail and let fall back; else on as it was going, its last reach for it no more than a slip. */
    private void biting(ServerLevel level) {
        int t = this.it.getActionTicks();
        boolean done = this.it.getAction() != GhidorahEntity.ACTION_AIR_BITE;
        boolean passing = this.before == Maneuver.DIVING_ATTACK || this.before == Maneuver.SIDE_INTERCEPTION;
        double shut = GhidorahEntity.AIR_BITE_TICK;
        if (passing) {
            Vec3 there = ahead(Math.max(0.0, shut - t));
            double top = speed(this.before == Maneuver.DIVING_ATTACK ? Config.GHIDORAH_SPEED_DIVE.get() : aggressive());
            if (t < shut) {
                meet(level, Math.max(3.0, shut - t), top, 6.0);
            } else {
                fly(level, this.it.position().add(heading().scale(60.0)).add(0.0, 12.0, 0.0), top, true, 0.6, 6.0);
            }
            if (t >= 6 && t < shut - 1.0) {
                // (where its jaws will be, going on like this, from where they should be)
                Vec3 miss = there.subtract(this.it.position().add(this.it.getDeltaMovement().scale(shut - t)).add(this.it.airJaws(shut / 20.0).subtract(this.it.position())));
                Vec3 slip = miss.scale(1.0 / (shut - t));
                this.it.setDeltaMovement(this.it.getDeltaMovement().add(slip.length() > 0.35 ? slip.normalize().scale(0.35) : slip));
            }
        } else {
            double gap = t < shut ? Mth.lerp(Mth.clamp((t - 6.0) / (shut - 7.0), 0.0, 1.0), GhidorahEntity.TAIL_CLOSE - 1.0, 3.5)
                    : Mth.lerp(Mth.clamp((t - shut - 2.0) / 13.0, 0.0, 1.0), 3.5, GhidorahEntity.TAIL_CLOSE + 5.0);
            this.it.keepUp(this.at.subtract(way().scale(tailLength() + gap)), this.at, this.going, speed(aggressive()), clear(level, 4.0));
        }
        if (done) {
            this.biteAt = this.it.tickCount + (int) (20.0 * Mth.lerp(this.it.getRandom().nextDouble(), Config.GHIDORAH_BITE_COOLDOWN_MIN.get(),
                    Math.max(Config.GHIDORAH_BITE_COOLDOWN_MIN.get(), Config.GHIDORAH_BITE_COOLDOWN_MAX.get())));
            to(passing ? Maneuver.EVASIVE_RECOVERY : this.before);
        }
    }

    // ---- lost
    /** Nothing it's after: whether it's still looking for an aircraft, and one tick of that. */
    boolean search(ServerLevel level) {
        if (this.now == Maneuver.NONE || this.plane == null) {
            return false;
        }
        int gone = this.it.tickCount - this.knownAt;
        if (this.now != Maneuver.SEARCHING && this.now != Maneuver.DISENGAGING) {
            to(this.plane.isRemoved() ? Maneuver.DISENGAGING : Maneuver.SEARCHING);
        }
        if (this.now == Maneuver.SEARCHING && (gone > Config.GHIDORAH_REMEMBERS.get() * 20 || this.plane.isRemoved())) {
            to(Maneuver.DISENGAGING);
        }
        if (this.now == Maneuver.DISENGAGING) {
            fly(level, this.it.position().add(heading().scale(80.0)).add(0.0, 10.0, 0.0), speed(SPEED_WATCHING), false, 0.5, 20.0);
            if (this.ticks++ > this.now.most) {
                end();
            }
            return true;
        }
        // on to where it'd be, if it went on as it was; then round there, wider and wider
        Vec3 there = this.at.add(this.going.multiply(1.0, 0.0, 1.0).scale(Mth.clamp(gone - 40, 0, 100)));
        double a = gone * 0.02;
        double r = 40.0 + Math.min(80.0, gone * 0.2);
        fly(level, there.add(Math.cos(a) * r, 10.0, Math.sin(a) * r), speed(SPEED_WATCHING), false, 0.6, 16.0);
        return true;
    }

    // ------------------------------------------------------------------ flying

    /** Which way it was going when it last looked out for the land (radians). */
    private double headed;

    /**
     * The highest there is under it, behind its legs and on its way, as wide as it is, and {@code over} it: three seconds on, round the way it's
     * turning, in steps no hill fits between (what's loaded; looked at every few ticks).
     */
    private double clear(ServerLevel level, double over) {
        if (this.it.tickCount - this.landAt >= 3 || this.it.tickCount < this.landAt) {
            int since = this.it.tickCount - this.landAt;
            this.landAt = this.it.tickCount;
            this.land = level.getMinBuildHeight();
            Vec3 v = this.it.getDeltaMovement();
            double pace = v.horizontalDistance();
            double way = pace > 0.05 ? Math.atan2(v.z, v.x) : Math.toRadians(this.it.getYRot() + 90.0F);
            double turns = since > 0 && since < 10 ? Mth.clamp(Math.IEEEremainder(way - this.headed, Math.PI * 2.0) / since, -0.07, 0.07) : 0.0;
            this.headed = way;
            Vec3 on = this.it.position().subtract(Math.cos(way) * 8.0, 0.0, Math.sin(way) * 8.0);
            for (int t = -3; t <= 60; t += 3) {
                for (int side = -8; side <= 8; side += 8) {
                    this.land = Math.max(this.land, this.it.groundAt(on.add(-Math.sin(way) * side, 0.0, Math.cos(way) * side)));
                }
                on = t < 0 ? this.it.position() : on.add(Math.cos(way) * pace * 3.0, 0.0, Math.sin(way) * pace * 3.0);
                way += t < 0 ? 0.0 : turns * 3.0;
            }
        }
        return this.land + over;
    }

    /**
     * To {@code to} at {@code speed}, sinking no faster than {@code sink} (blocks a tick), no lower than {@code over} the
     * highest thing under it or on its way: turning by degrees, and gathering and losing speed over some seconds.
     */
    private void fly(ServerLevel level, Vec3 to, double speed, boolean hard, double sink, double over) {
        GhidorahEntity g = this.it;
        boolean weight = Config.GHIDORAH_FLIGHT.get();
        float most = hard ? 3.4F : 2.2F;
        float want = Mth.clamp(Mth.wrapDegrees(g.yawTo(to) - g.getYRot()) * 0.1F, -most, most);
        double top = speed(1.0);
        double h = g.airspeed();
        h += Mth.clamp(speed - h, -top / (weight ? 60.0 : 8.0), top / (weight ? hard ? 45.0 : 80.0 : 8.0));
        double floor = clear(level, over);
        double climb = Mth.clamp((Math.max(to.y, floor) - g.getY()) * CLIMB, -sink, 1.1);
        // (pulled out of its dive in time: what it'd sink while it does)
        double drop = Math.max(0.0, -g.rising()) * Math.max(0.0, -g.rising()) / 0.18;
        if (g.getY() - drop < floor) {
            climb = Math.max(climb, Mth.clamp((floor - g.getY()) * 0.08, 0.15, 1.3));
        }
        double pull = weight ? 0.09 : 0.5;
        g.flyOn(want, weight ? 0.12F : 0.5F, Math.max(SLOWEST, h), g.rising() + Mth.clamp(climb - g.rising(), -pull, pull),
                want / most * (hard ? Config.GHIDORAH_BANK_MOST : Config.GHIDORAH_BANK).get().floatValue());
    }

    /** Just over the land or the water: dust, or spray, dragged up behind it. */
    private void lowOverTheLand(ServerLevel level) {
        Vec3 p = this.it.position();
        if (this.it.tickCount % 3 != 0 || p.y - this.it.groundAt(p) > 16.0) {
            return;
        }
        BlockPos under = BlockPos.containing(p.x, this.it.groundAt(p) - 1, p.z);
        BlockState state = level.getBlockState(under);
        double y = under.getY() + 1.1;
        if (!state.getFluidState().isEmpty()) {
            level.sendParticles(ParticleTypes.SPLASH, p.x, y, p.z, 60, 9.0, 0.2, 9.0, 0.3);
            level.sendParticles(ParticleTypes.CLOUD, p.x, y, p.z, 10, 8.0, 0.3, 8.0, 0.05);
        } else if (!state.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), p.x, y, p.z, 30, 8.0, 0.2, 8.0, 0.2);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, y, p.z, 6, 8.0, 0.2, 8.0, 0.02);
        }
    }
}
