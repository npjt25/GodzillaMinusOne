package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The Takao's main battery, on the server: five twin turrets, each training and raising its barrels by itself, at its own
 * speed, on where the target will be when its own shells get there; each loading by itself; and none of them ever firing
 * through any of her. (Grown out of the Battery the owner's Takao V2.1 came with: its turrets, their resting places and
 * which way each can fire are the same idea, the arcs now measured off the model, bearing by bearing and elevation by
 * elevation: {@link TakaoShape#canFire}.)
 */
public final class TakaoGuns {
    public enum Mode {
        HOLD_FIRE, MANUAL, AUTOMATIC, MINUS_ONE_ONLY, MINUS_ZERO_ONLY;

        /** Whether her guns find their own target. */
        public boolean finds() {
            return ordinal() >= AUTOMATIC.ordinal();
        }

        boolean wants(GodzillaEntity g) {
            return this == AUTOMATIC || (g instanceof GodzillaMinusZeroEntity ? this == MINUS_ZERO_ONLY : this == MINUS_ONE_ONLY);
        }
    }

    /** What a turret's doing, for the crew to see. */
    public enum State {
        RESTING, TRACKING, READY, RELOADING, OBSTRUCTED, DISABLED
    }

    /** How far up and down their barrels go (degrees). */
    public static final double LOWEST = -8.0;
    public static final double HIGHEST = 62.0;
    /** On target: within this (degrees, each way). */
    public static final double ALIGNED = 1.0;
    /** What the shells lose in height, each tick (blocks a tick). */
    public static final double GRAVITY = 0.012;
    /** Where the owner's battery rests its turrets: the first two ahead, the others astern (as far round as they're clear). */
    private static final double[] HOME = {0.0, 0.0, 180.0, 180.0, 180.0};
    /** Guns waiting for one of the battery that's as good as round, or nearly loaded, before they fire by themselves without it (ticks). */
    private static final int GATHER = 70;
    /** The most they wait, all told, for one that's still coming round (ticks: from one side of her to the other, and over). */
    private static final int GATHER_MOST = 300;

    /** One of them: where it points (degrees to starboard of her bow, and up), and how it's getting on. */
    public static final class Turret {
        public final int index;
        public double yaw;
        public double pitch;
        double yawSpeed;
        double pitchSpeed;
        private double lastYaw;
        private double lastPitch;
        /** How far round it's still to go (degrees), and whether it's getting there. */
        private double left;
        private boolean swinging;
        /** Ticks till it's loaded. */
        public int reload;
        public float health;
        public State state = State.RESTING;
        /** Whether it's on its target, clear of her, and could fire but for its reload. */
        boolean bears;
        @Nullable
        Vec3 manual;
        @Nullable
        Vec3 target;
        Vec3 targetMoves = Vec3.ZERO;

        Turret(int index) {
            this.index = index;
            this.yaw = rest(index);
            this.pitch = 0.0;
            this.lastYaw = this.yaw;
        }

        boolean dead() {
            return this.health <= 0.0F;
        }

        /** One tick of turning towards (yaw, pitch): gathering speed, slowing as it gets there, its barrels lifted over what's in their way. */
        void train(double wantYaw, double wantPitch, double yawMost, double pitchMost) {
            TakaoShape shape = TakaoShape.get();
            double off = Mth.wrapDegrees(wantYaw - this.yaw);
            double way = way(shape, off);
            double left = way * off < 0.0 ? 360.0 * way + off : off;        // (the long way round, when the short one's through her)
            this.swinging = Math.abs(left) > 3.0 && Math.abs(left) < this.left + 1.0;     // (not one that's being outrun)
            this.left = Math.abs(left);
            // what has to be cleared, here and in the next stretch
            double over = shape.leastPitch(this.index, this.yaw);
            double look = Math.min(Math.abs(left), 16.0);
            for (double a = 2.0; a <= look; a += 2.0) {
                over = Math.max(over, shape.leastPitch(this.index, this.yaw + way * a));
            }
            over = Math.min(over, HIGHEST);
            double up = Math.max(Mth.clamp(wantPitch, LOWEST, HIGHEST), over);

            double feed = Mth.clamp(Mth.wrapDegrees(wantYaw - this.lastYaw), -yawMost, yawMost);
            this.lastYaw = wantYaw;
            double next = steer(left, this.yawSpeed, feed, yawMost);
            if (Math.abs(left) > 1.0 && shape.leastPitch(this.index, this.yaw + next + Math.signum(next)) > this.pitch + 0.5) {
                next = TakaoHelm.approach(this.yawSpeed, 0.0, yawMost * 0.35);          // (its barrels aren't up over it yet)
                if (shape.leastPitch(this.index, this.yaw + next) > this.pitch + 0.5) {
                    next = 0.0;
                }
            }
            this.yawSpeed = next;
            this.yaw = Mth.wrapDegrees(this.yaw + next);

            double rise = up - this.pitch;
            double feedUp = Mth.clamp(up - this.lastPitch, -pitchMost, pitchMost);
            this.lastPitch = up;
            this.pitchSpeed = steer(rise, this.pitchSpeed, feedUp, pitchMost);
            double least = Math.min(shape.leastPitch(this.index, this.yaw), HIGHEST);
            this.pitch = Mth.clamp(this.pitch + this.pitchSpeed, Math.min(this.pitch, Math.max(LOWEST, least)), HIGHEST);
        }

        /** How fast to go next, {@code left} to go: as fast as it will and still stop there, no jumping to that. */
        private static double steer(double left, double speed, double feed, double most) {
            double gain = most / 12.0;
            double want = Math.signum(left) * Math.min(most, Math.sqrt(2.0 * gain * 0.8 * Math.abs(left))) + feed * 0.8;
            want = Mth.clamp(want, -most, most);
            if (Math.abs(left) <= gain * 1.5 && Math.abs(speed) <= gain * 3.0) {
                return left;                    // (there)
            }
            double next = TakaoHelm.approach(speed, want, gain);
            return Math.abs(next) > Math.abs(left) && next * left > 0.0 ? left : next;
        }

        /** Which way round to go: the short way, unless its barrels would have to be lifted much further over her that way. */
        private double way(TakaoShape shape, double off) {
            if (Math.abs(off) < 20.0) {
                return off < 0.0 ? -1.0 : 1.0;
            }
            double best = 1.0;
            double least = Double.MAX_VALUE;
            for (int way = -1; way <= 1; way += 2) {
                double far = way * off < 0.0 ? 360.0 - Math.abs(off) : Math.abs(off);
                double high = 0.0;
                for (double a = 0.0; a <= far; a += 4.0) {
                    high = Math.max(high, shape.leastPitch(this.index, this.yaw + way * a));
                }
                double cost = far + 3.0 * Math.max(0.0, high - this.pitch) - (this.yawSpeed * way > 0.05 ? 25.0 : 0.0);
                if (cost < least) {
                    least = cost;
                    best = way;
                }
            }
            return best;
        }
    }

    private static final double[] RESTS = new double[TakaoShape.TURRETS];
    private static boolean rested;

    /** Where turret {@code i} rests: where the owner's battery has it, or as near that as its barrels are clear of her. */
    public static double rest(int i) {
        if (!rested) {
            for (int j = 0; j < RESTS.length; j++) {
                double at = HOME[j];
                while (at > 0.0 && TakaoShape.get().leastPitch(j, at) > -2.0) {
                    at -= 2.0;
                }
                RESTS[j] = at;
            }
            rested = true;
        }
        return RESTS[i];
    }

    private final TakaoEntity ship;
    private final Turret[] turrets = new Turret[TakaoShape.TURRETS];
    private Mode mode = Mode.HOLD_FIRE;
    @Nullable
    private GodzillaEntity target;
    private Vec3 targetWas = Vec3.ZERO;
    private Vec3 targetMoves = Vec3.ZERO;
    /** What's still to fire of the broadside under way, and when the next of them does. */
    private final Deque<Integer> salvo = new ArrayDeque<>();
    private int salvoWait;
    @Nullable
    private Player salvoBy;
    private int gathered;
    private int waited;
    private int fired;

    TakaoGuns(TakaoEntity ship) {
        this.ship = ship;
        for (int i = 0; i < this.turrets.length; i++) {
            this.turrets[i] = new Turret(i);
        }
    }

    public Turret turret(int i) {
        return this.turrets[i];
    }

    public Mode mode() {
        return this.mode;
    }

    public void setMode(Mode mode) {
        if (mode.finds() && !Config.TAKAO_AUTO_TARGETING.get()) {
            mode = Mode.HOLD_FIRE;
        }
        this.mode = mode;
        this.salvo.clear();
        this.gathered = 0;
        this.waited = 0;
        this.target = null;
        if (mode != Mode.MANUAL) {
            for (Turret turret : this.turrets) {
                turret.manual = null;
            }
        }
    }

    /** The Godzilla they've found by themselves. */
    @Nullable
    public GodzillaEntity target() {
        return this.target;
    }

    /** Shells fired, all told (the tests). */
    public int fired() {
        return this.fired;
    }

    // ------------------------------------------------------------------ where they are and where they point

    /** Which way turret {@code i}'s barrels point, on her (to starboard, up, forward), so trained and raised. */
    public static Vec3 along(double yaw, double pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vec3(Math.sin(y) * Math.cos(p), Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    /** Where turret {@code i}'s barrels are pivoted, on her. */
    public static Vec3 trunnion(int i, double yaw) {
        double y = Math.toRadians(yaw);
        return new Vec3(Math.sin(y) * TakaoShape.TRUNNION, TakaoShape.TURRET_UP[i] + TakaoShape.TRUNNION_UP,
                TakaoShape.TURRET_FORWARD[i] + Math.cos(y) * TakaoShape.TRUNNION);
    }

    /** The end of one of turret {@code i}'s barrels, on her ({@code side}: -1 its left one, 1 its right). */
    public static Vec3 muzzle(int i, double yaw, double pitch, int side) {
        double y = Math.toRadians(yaw);
        return trunnion(i, yaw).add(along(yaw, pitch).scale(TakaoShape.BARREL))
                .add(Math.cos(y) * TakaoShape.APART * side, 0.0, -Math.sin(y) * TakaoShape.APART * side);
    }

    /**
     * Which way (of length 1, in the world) to fire from {@code from}, itself moving at {@code moving}, for a shell to be
     * where the target, now at {@code to} and moving at {@code going}, will be by then.
     */
    static Vec3 solve(Vec3 from, Vec3 moving, Vec3 to, Vec3 going, double speed) {
        Vec3 off = to.subtract(from);
        double t = off.length() / speed;
        Vec3 aim = off;
        for (int i = 0; i < 5; i++) {
            aim = off.add(going.subtract(moving).scale(t)).add(0.0, GRAVITY * t * Math.max(0.0, t - 1.0) * 0.5, 0.0);
            t = aim.length() / speed;
        }
        return aim.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : aim.normalize();
    }

    static double shellSpeed() {
        return Config.TAKAO_SHELL_SPEED.get() / 20.0;
    }

    /** Whether turret {@code i}, so trained and raised, would fire clear of all of her: her hull, her works, and her other guns. */
    boolean clear(int i, double yaw, double pitch) {
        if (!TakaoShape.get().canFire(i, yaw, pitch)) {
            return false;
        }
        Vec3 from = muzzle(i, yaw, pitch, 0);
        Vec3 way = along(yaw, pitch);
        for (Turret other : this.turrets) {
            if (other.index != i) {
                Vec3 a = trunnion(other.index, other.yaw);
                Vec3 b = muzzle(other.index, other.yaw, other.pitch, 0);
                for (int k = 0; k <= 6; k++) {
                    Vec3 p = a.lerp(b, k / 6.0);
                    double ahead = p.subtract(from).dot(way);
                    if (ahead > -2.0 && from.add(way.scale(ahead)).distanceToSqr(p) < 4.6 * 4.6) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ each tick

    void tick(ServerLevel level) {
        if (this.ship.battle() != null) {
            for (Turret turret : this.turrets) {
                turret.reload = Math.max(0, turret.reload - 1);
                turret.bears = false;
                turret.state = turret.reload > 0 ? State.RELOADING : State.TRACKING;
            }
            return;             // (trained and fired by it alone: TakaoEncounterController)
        }
        if (this.mode.finds() && !Config.TAKAO_AUTO_TARGETING.get()) {
            setMode(Mode.HOLD_FIRE);
        }
        findTarget(level);
        double yawMost = Config.TAKAO_TURRET_SPEED.get() / 20.0;
        double pitchMost = Config.TAKAO_BARREL_SPEED.get() / 20.0;
        for (Turret turret : this.turrets) {
            if (turret.reload > 0 && --turret.reload == 0 && !turret.dead()) {
                Vec3 at = this.ship.pose().at(0.0, TakaoShape.TURRET_UP[turret.index] + 3.0, TakaoShape.TURRET_FORWARD[turret.index]);
                level.playSound(null, at.x, at.y, at.z, ModSounds.TAKAO_CANNON_RELOAD.get(), SoundSource.NEUTRAL, 2.5F, 0.9F + level.random.nextFloat() * 0.1F);
            }
            turret.bears = false;
            if (turret.dead()) {
                turret.state = State.DISABLED;
                turret.target = null;
                continue;
            }
            if (this.ship.isDoomed()) {
                turret.target = null;
                turret.state = State.DISABLED;
                continue;                       // (dead where they stand)
            }
            aim(level, turret, yawMost, pitchMost);
        }
        if (this.ship.isDoomed()) {
            this.salvo.clear();
            return;
        }
        fireByThemselves();
        fireSalvo(level);
    }

    private void aim(ServerLevel level, Turret turret, double yawMost, double pitchMost) {
        int i = turret.index;
        boolean manual = turret.manual != null && (this.mode == Mode.MANUAL || this.ship.gunner(i) != null);
        List<Vec3> aims = manual ? List.of(turret.manual) : this.target != null ? KaijuBody.aims(this.target, this.ship.waterline()) : List.of();
        Vec3 moves = manual ? movesAt(level, turret.manual) : this.targetMoves;
        turret.target = null;
        if (aims.isEmpty()) {
            turret.train(rest(i), 0.0, yawMost, pitchMost);
            turret.state = turret.reload > 0 ? State.RELOADING : State.RESTING;
            return;
        }
        double yaw = 0.0;
        double pitch = 0.0;
        boolean clear = false;
        for (Vec3 at : aims) {
            Vec3 pivot = trunnion(i, turret.yaw);
            Vec3 way = this.ship.pose().in(solve(this.ship.pose().at(pivot), this.ship.velocityAt(pivot), at, moves, shellSpeed()));
            double y = Math.toDegrees(Math.atan2(way.x, way.z));
            double p = Math.toDegrees(Math.asin(Mth.clamp(way.y, -1.0, 1.0)));
            boolean ok = p >= LOWEST && p <= HIGHEST && clear(i, y, p);
            if (ok || turret.target == null) {
                yaw = y;
                pitch = Mth.clamp(p, LOWEST, HIGHEST);
                turret.target = at;
                turret.targetMoves = moves;
            }
            if (ok) {
                clear = true;
                break;
            }
        }
        if (!clear) {
            // (as near it as it can bear, waiting for it to come round)
            for (double a = 2.0; a <= 180.0; a += 2.0) {
                if (TakaoShape.get().canFire(i, yaw + a, pitch)) {
                    yaw += a;
                    break;
                }
                if (TakaoShape.get().canFire(i, yaw - a, pitch)) {
                    yaw -= a;
                    break;
                }
            }
            turret.train(yaw, pitch, yawMost, pitchMost);
            turret.state = State.OBSTRUCTED;
            return;
        }
        turret.train(yaw, pitch, yawMost, pitchMost);
        boolean on = Math.abs(Mth.wrapDegrees(yaw - turret.yaw)) <= ALIGNED && Math.abs(pitch - turret.pitch) <= ALIGNED;
        turret.bears = on && clear(i, turret.yaw, turret.pitch);
        turret.state = turret.reload > 0 ? State.RELOADING : turret.bears ? State.READY : State.TRACKING;
    }

    /** (Aimed by hand at a Godzilla, or close by one, they allow for how he's moving.) */
    private Vec3 movesAt(ServerLevel level, Vec3 at) {
        for (GodzillaEntity g : level.getEntitiesOfClass(GodzillaEntity.class, new AABB(at, at).inflate(24.0, 70.0, 24.0), GodzillaEntity::isAlive)) {
            return new Vec3(g.getX() - g.xo, 0.0, g.getZ() - g.zo);
        }
        return Vec3.ZERO;
    }

    // ------------------------------------------------------------------ finding him

    private void findTarget(ServerLevel level) {
        if (!this.mode.finds() || this.ship.isDoomed()) {
            this.target = null;
            return;
        }
        double range = Config.TAKAO_RANGE.get();
        double keep = Math.max(range, Config.TAKAO_TRACK_RANGE.get());
        if (this.target != null && (!eligible(this.target) || this.target.position().distanceTo(this.ship.position()) > keep)) {
            this.target = null;
        }
        if (this.target != null) {
            Vec3 at = this.target.position();
            Vec3 moved = at.subtract(this.targetWas);
            this.targetMoves = moved.lengthSqr() > 25.0 ? Vec3.ZERO : this.targetMoves.lerp(moved, 0.3);
            this.targetWas = at;
        }
        if ((this.ship.tickCount + this.ship.getId()) % 10 != 0) {
            return;
        }
        GodzillaEntity best = this.target;
        double near = best == null ? range : best.position().distanceTo(this.ship.position()) - 20.0;     // (not to and fro between two)
        for (GodzillaEntity g : level.getEntitiesOfClass(GodzillaEntity.class, new AABB(this.ship.position(), this.ship.position()).inflate(range, 160.0, range),
                this::eligible)) {
            double d = g.position().distanceTo(this.ship.position());
            if (d <= near) {
                near = d;
                best = g;
            }
        }
        if (best != this.target) {
            this.target = best;
            this.targetMoves = Vec3.ZERO;
            this.targetWas = best == null ? Vec3.ZERO : best.position();
        }
    }

    /**
     * One they may fire on by themselves: up and about, not lying in wait for an Emily or after one (that's between him
     * and her), and not out of sight under the water.
     */
    boolean eligible(GodzillaEntity g) {
        return this.mode.wants(g) && g.isAlive() && g.isActive() && !g.isHarmless() && !g.isLyingInWait() && !g.inChase() && !g.isSwimmingUnder()
                && !g.isPassenger() && !KaijuBody.aims(g, this.ship.waterline()).isEmpty();
    }

    // ------------------------------------------------------------------ firing

    /** Set to find their own targets: they fire together once they all bear, or once they've waited long enough for the rest. */
    private void fireByThemselves() {
        if (!this.mode.finds() || this.target == null || !this.salvo.isEmpty()) {
            this.gathered = 0;
            this.waited = 0;
            return;
        }
        int ready = 0;
        int coming = 0;
        boolean swinging = false;
        for (Turret turret : this.turrets) {
            if (this.ship.gunner(turret.index) != null) {
                continue;
            }
            if (turret.state == State.READY) {
                ready++;
            } else if (turret.state == State.TRACKING || turret.state == State.RELOADING && turret.reload < GATHER) {
                coming++;
                swinging |= turret.state == State.TRACKING && turret.swinging;
            }
        }
        if (ready == 0) {
            this.gathered = 0;
            this.waited = 0;
        } else if (coming == 0 || !swinging && ++this.gathered > GATHER || ++this.waited > GATHER_MOST) {
            broadside(null);
        }
    }

    /**
     * Every gun that bears fires, one turret after another from her bow ({@code by} a player: only what's theirs to
     * fire). Returns how many turrets it is; -1: she's still firing the last.
     */
    public int broadside(@Nullable Player by) {
        if (!this.salvo.isEmpty() || this.ship.isDoomed()) {
            return -1;
        }
        for (Turret turret : this.turrets) {
            boolean theirs = by == null ? this.ship.gunner(turret.index) == null : this.ship.controls(by, turret.index);
            if (theirs && turret.bears && turret.reload <= 0 && !turret.dead()) {
                this.salvo.add(turret.index);
            }
        }
        this.salvoBy = by;
        this.salvoWait = 0;
        this.gathered = 0;
        this.waited = 0;
        return this.salvo.size();
    }

    private void fireSalvo(ServerLevel level) {
        if (this.salvo.isEmpty() || --this.salvoWait > 0) {
            return;
        }
        while (!this.salvo.isEmpty()) {
            // (one that can't after all is passed over, and the next fires in its place)
            if (fire(level, this.salvo.poll(), this.salvoBy)) {
                this.salvoWait = Math.max(1, (int) Math.round(Config.TAKAO_BROADSIDE_DELAY.get() * 20.0));
                return;
            }
        }
    }

    /** Turret {@code i} fires both its barrels, if it's loaded, on its target and clear of her. */
    public boolean fire(ServerLevel level, int i, @Nullable Player by) {
        Turret turret = this.turrets[i];
        if (turret.dead() || turret.reload > 0 || !turret.bears || this.ship.isDoomed() || !clear(i, turret.yaw, turret.pitch)) {
            return false;
        }
        int shells = 2;
        if (!Config.TAKAO_UNLIMITED_AMMO.get()) {
            shells = takeShells(by, 2);
            if (shells == 0) {
                if (by != null) {
                    by.displayClientMessage(Component.translatable("message.godzillaminusone.takao.no_shells"), true);
                }
                return false;
            }
        }
        TakaoPose pose = this.ship.pose();
        Vec3 along = pose.out(along(turret.yaw, turret.pitch));
        for (int n = 0; n < shells; n++) {
            Vec3 on = muzzle(i, turret.yaw, turret.pitch, n == 0 ? -1 : 1);
            Vec3 from = pose.at(on);
            Vec3 moving = this.ship.velocityAt(on);
            Vec3 way = along;
            if (turret.target != null) {
                // (each laid on the target itself, no further from the way its barrel points than a hair)
                Vec3 exact = solve(from, moving, turret.target, turret.targetMoves, shellSpeed());
                double off = Math.toDegrees(Math.acos(Mth.clamp(exact.dot(along), -1.0, 1.0)));
                way = off <= 2.0 ? exact : along.lerp(exact, 2.0 / off).normalize();
            }
            var random = level.random;
            way = way.add(random.nextGaussian() * 0.0012, random.nextGaussian() * 0.0012, random.nextGaussian() * 0.0012).normalize();
            level.addFreshEntity(new TakaoShellEntity(level, this.ship, by, from, way.scale(shellSpeed()).add(moving)));
            this.fired++;
        }
        turret.reload = Math.max(1, (int) Math.round(Config.TAKAO_RELOAD.get() * 20.0));
        turret.state = State.RELOADING;
        this.ship.fired(level, i, turret.yaw);
        return true;
    }

    /**
     * (Her battle with Godzilla Minus One.) Turret {@code i} trained on {@code at}, for a shell that's {@code ticks} getting
     * there; {@code near}: at him right over her, whatever of her is in the way, his having torn it down.
     */
    void trainOn(int i, Vec3 at, int ticks, boolean near) {
        Turret turret = this.turrets[i];
        Vec3 pivot = trunnion(i, turret.yaw);
        Vec3 way = this.ship.pose().in(launch(this.ship.pose().at(pivot), at, ticks).subtract(this.ship.velocityAt(pivot))).normalize();
        double yaw = Math.toDegrees(Math.atan2(way.x, way.z));
        double pitch = Mth.clamp(Math.toDegrees(Math.asin(Mth.clamp(way.y, -1.0, 1.0))), LOWEST, HIGHEST);
        double yawMost = Math.max(18.0, Config.TAKAO_TURRET_SPEED.get()) / 20.0;
        double pitchMost = Math.max(10.0, Config.TAKAO_BARREL_SPEED.get()) / 20.0;
        if (near) {
            double off = Mth.wrapDegrees(yaw - turret.yaw);
            turret.yawSpeed = Turret.steer(off, turret.yawSpeed, 0.0, yawMost * 1.3);
            turret.yaw = Mth.wrapDegrees(turret.yaw + turret.yawSpeed);
            turret.pitchSpeed = Turret.steer(pitch - turret.pitch, turret.pitchSpeed, 0.0, pitchMost);
            turret.pitch += turret.pitchSpeed;
        } else {
            turret.train(yaw, pitch, yawMost, pitchMost);
        }
    }

    /** How a shell leaves {@code from} (blocks a tick) to be at {@code to} in {@code ticks} ticks. */
    static Vec3 launch(Vec3 from, Vec3 to, int ticks) {
        return to.subtract(from).scale(1.0 / ticks).add(0.0, GRAVITY * (ticks - 1) * 0.5, 0.0);
    }

    /** (The battle's) one of turret {@code i}'s barrels fires, and its shell's at {@code at} in {@code ticks} ticks. */
    void fireAt(ServerLevel level, int i, int barrel, Vec3 at, int ticks) {
        Turret turret = this.turrets[i];
        for (int side = -1; side <= 1; side += 2) {
            if (barrel == 0 || barrel == side) {
                Vec3 from = this.ship.pose().at(muzzle(i, turret.yaw, turret.pitch, side));
                level.addFreshEntity(new TakaoShellEntity(level, this.ship, from, launch(from, at, ticks), ticks));
                this.fired++;
            }
        }
        int loading = Math.max(1, (int) Math.round(Config.TAKAO_RELOAD.get() * 20.0));
        if (turret.reload < loading - 8) {
            this.ship.fired(level, i, turret.yaw);      // (its two a moment apart: one flash and one crash of them)
        }
        turret.reload = loading;
    }

    /** As many Takao Naval Shells as there are, up to {@code n}, off whoever's firing, or the rest of her crew. */
    private int takeShells(@Nullable Player by, int n) {
        int got = 0;
        List<Player> crew = new java.util.ArrayList<>();
        if (by != null) {
            crew.add(by);
        }
        this.ship.getPassengers().forEach(e -> {
            if (e instanceof Player player && player != by) {
                crew.add(player);
            }
        });
        for (Player player : crew) {
            if (player.getAbilities().instabuild) {
                return n;
            }
            for (int slot = 0; slot < player.getInventory().getContainerSize() && got < n; slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.is(ModItems.TAKAO_SHELL.get())) {
                    int take = Math.min(n - got, stack.getCount());
                    stack.shrink(take);
                    got += take;
                }
            }
        }
        return got;
    }

    // ------------------------------------------------------------------ by hand

    /** Someone at the guns points those of {@code which} (a bit each) that are theirs at {@code at}. */
    void point(Player by, int which, Vec3 at) {
        boolean chief = !this.ship.isGunner(by);
        if (chief && this.mode != Mode.MANUAL) {
            setMode(Mode.MANUAL);
            this.ship.tellMode(by);
        }
        for (Turret turret : this.turrets) {
            if ((which >> turret.index & 1) != 0 && this.ship.controls(by, turret.index)) {
                turret.manual = at;
            }
        }
    }

    /** Fires those of {@code which} that bear and are theirs. */
    int fire(ServerLevel level, Player by, int which) {
        int n = 0;
        for (Turret turret : this.turrets) {
            if ((which >> turret.index & 1) != 0 && this.ship.controls(by, turret.index) && fire(level, turret.index, by)) {
                n++;
            }
        }
        return n;
    }

    void letGo(int i) {
        if (this.mode != Mode.MANUAL) {
            this.turrets[i].manual = null;
        }
    }

    boolean anyBears() {
        return Arrays.stream(this.turrets).anyMatch(t -> t.bears);
    }

    @Nullable
    Vec3 pointedAt() {
        for (Turret turret : this.turrets) {
            if (turret.manual != null) {
                return turret.manual;
            }
        }
        return null;
    }
}
