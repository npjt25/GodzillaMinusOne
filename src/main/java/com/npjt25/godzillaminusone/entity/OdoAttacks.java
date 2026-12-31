package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * (Server side) the Odo Island Monster's bites, stomp and grab, run on the clips' own clock ({@link OdoMove}): what his
 * jaws, his arm and his foot really touch as they're drawn ({@link OdoPose}) is what they hurt, once a move.
 */
final class OdoAttacks {
    /** A frenzied bite and stomp are this much quicker (so he's at it as often as he was, each played to its end). */
    private static final double FRENZIED_BITE = 1.5;
    private static final double FRENZIED_STOMP = 1.75;
    /** The heaviest blow of his stomp reaches this far from his foot. */
    private static final double STOMP_FULL = 2.5;
    /** A misjudged bite goes this far wide of whoever it's for. */
    private static final double WIDE = 3.75;
    /** He can still step in, and round, this far into a stomp (seconds). */
    private static final double STEPS_IN = 0.6;
    private static final int STEPS = 4;

    private final OdoIslandMonsterEntity odo;
    private OdoMove move = OdoMove.NONE;
    private double pace = 1.0;
    private int ticks;
    private double seconds;
    /** Whoever it's meant for, or (nobody) where: a wall, a searchlight. */
    @Nullable
    private LivingEntity foe;
    private Vec3 spot = Vec3.ZERO;
    private double down;
    private double aside;
    /** This one's misjudged (to that side: -1, 1; 0: it isn't); the last one was. */
    private int wide;
    private boolean lastWide;
    private final Set<Entity> struck = new HashSet<>();
    private final Set<LivingEntity> raked = new HashSet<>();
    private int cooldown;
    private int grabCooldown;
    @Nullable
    private LivingEntity held;
    private boolean lettingGo;
    // how whoever he's after is moving (blocks a tick), by where they've been: a player's own speed isn't known here
    private int followed = -1;
    private Vec3 followedAt = Vec3.ZERO;
    private Vec3 going = Vec3.ZERO;

    OdoAttacks(OdoIslandMonsterEntity odo) {
        this.odo = odo;
    }

    OdoMove move() {
        return this.move;
    }

    boolean busy() {
        return this.move != OdoMove.NONE;
    }

    boolean ready() {
        return this.move == OdoMove.NONE && this.cooldown <= 0;
    }

    /** Whether it's still to land. */
    boolean pending() {
        return busy() && this.seconds < this.move.shut;
    }

    /** Whether he may still close in on whoever it's for. */
    boolean closing() {
        return this.move.bites() && this.seconds < OdoMove.COMMIT || this.move == OdoMove.STOMP && this.seconds < STEPS_IN;
    }

    @Nullable
    LivingEntity held() {
        return this.held;
    }

    int cooldown() {
        return this.cooldown;
    }

    void rest(int ticks) {
        this.cooldown = Math.max(this.cooldown, ticks);
    }

    /** How fast whoever he's after is going (blocks a tick). */
    Vec3 going() {
        return this.going;
    }

    /** What a blow at {@code e} lands on: the tank (or the horse) they're in, if it can be hurt itself. */
    static LivingEntity body(LivingEntity e) {
        return e.getRootVehicle() instanceof LivingEntity ride && !(ride instanceof OdoIslandMonsterEntity) ? ride : e;
    }

    /** A player on their own two feet: whom he can misjudge, and who can get out of the way. */
    static boolean onFoot(@Nullable LivingEntity e) {
        return e instanceof Player && !e.isPassenger();
    }

    // ------------------------------------------------------------------ in reach

    /** Where {@code target}'s middle will be {@code ticks} from now, as it's going, from where he stands (right, up, ahead). */
    private Vec3 local(LivingEntity target, double ticks) {
        AABB box = body(target).getBoundingBox();
        Vec3 at = box.getCenter();
        if (target.getId() == this.followed) {
            at = at.add(this.going.x * ticks, 0.0, this.going.z * ticks);
        }
        // (something tall: at its height, or as high as his mouth is)
        double y = Mth.clamp(this.odo.getY() + 1.5, box.minY + Math.min(0.9, box.getYsize() * 0.5), Math.max(box.minY, box.maxY - 0.5));
        return OdoPose.local(this.odo.position(), this.odo.yBodyRot, new Vec3(at.x, y, at.z));
    }

    /** Whether his jaws would shut on {@code target} if he went for them now. */
    boolean canBite(OdoMove by, LivingEntity target) {
        Vec3 at = local(target, by.shut * 20.0 / biting());
        double d = Math.sqrt(at.x * at.x + at.z * at.z);
        if (at.z < 3.0 || d > 12.0 + body(target).getBbWidth() * 0.5) {
            return false;
        }
        return OdoPose.aim(by, at)[2] <= 1.7 + Math.min(1.5, body(target).getBbWidth() * 0.4);
    }

    /** How far {@code target}'s box is from where his foot would come down, along the ground, {@code ticks} from now. */
    private double fromFoot(LivingEntity target, double ticks) {
        Vec3 foot = OdoIslandMonsterEntity.world(this.odo.position(), this.odo.yBodyRot, OdoPose.STOMPING_FOOT);
        AABB box = body(target).getBoundingBox();
        if (target.getId() == this.followed) {
            box = box.move(this.going.x * ticks, 0.0, this.going.z * ticks);
        }
        return across(box, foot);
    }

    private static double across(AABB box, Vec3 at) {
        double dx = Math.max(0.0, Math.max(box.minX - at.x, at.x - box.maxX));
        double dz = Math.max(0.0, Math.max(box.minZ - at.z, at.z - box.maxZ));
        return Math.sqrt(dx * dx + dz * dz);
    }

    boolean canStomp(LivingEntity target) {
        // (anyone but a player on foot: only where it can't but land on them)
        double within = onFoot(target) ? 5.0 : Math.min(3.0, Config.ODO_STOMP_RADIUS.get());
        return Math.abs(target.getY() - this.odo.getY()) < 4.0 && fromFoot(target, onFoot(target) ? 0.0 : 8.0) <= within;
    }

    private double biting() {
        return this.odo.isFrenzied() ? FRENZIED_BITE : 1.0;
    }

    // ------------------------------------------------------------------ a move

    /** Goes for {@code target}, with a stomp or his jaws. */
    void attack(LivingEntity target, boolean stomp) {
        if (stomp) {
            begin(OdoMove.STOMP, target, target.position());
            return;
        }
        Vec3 at = local(target, 8.0);
        // (across at someone off to one side or on the move; straight at anyone else, mostly)
        boolean sideways = Math.abs(at.x) > 1.5 || this.going.horizontalDistanceSqr() > 0.01;
        OdoMove by = this.odo.getRandom().nextFloat() < (sideways ? 0.65F : 0.25F) ? OdoMove.SWEEP : OdoMove.BITE;
        if (Config.ODO_GRAB.get() && this.grabCooldown <= 0 && grabbable(target) && this.odo.getRandom().nextDouble() < Config.ODO_GRAB_CHANCE.get()) {
            by = OdoMove.GRAB;
        }
        begin(by, target, target.position());
    }

    /** For the game tests: that move now, at them. */
    void begin(OdoMove by, LivingEntity target) {
        begin(by, target, target.position());
    }

    /** A bite (or a stomp) at {@code at}: at what's built there, or the searchlight. */
    void attackAt(OdoMove by, Vec3 at) {
        begin(by, null, at);
    }

    /** The searchlight in his eyes: {@code quicker} than the first time. */
    void react(double quicker) {
        begin(OdoMove.REACT, null, this.odo.position());
        this.pace = quicker;
        this.odo.showMove(this.move, this.pace);
    }

    private void begin(OdoMove by, @Nullable LivingEntity target, Vec3 at) {
        letGo(false);
        this.move = by;
        this.ticks = 0;
        this.seconds = 0.0;
        this.foe = target;
        this.spot = at;
        this.struck.clear();
        this.raked.clear();
        this.pace = by == OdoMove.STOMP ? this.odo.isFrenzied() ? FRENZIED_STOMP : 1.0 : by == OdoMove.GRAB || by == OdoMove.REACT ? 1.0 : biting();
        this.wide = 0;
        if (by.bites() && by != OdoMove.GRAB && onFoot(target) && !this.lastWide && this.going.horizontalDistanceSqr() > 0.0025
                && this.odo.getRandom().nextDouble() > Config.ODO_ACCURACY.get()) {
            this.wide = this.odo.getRandom().nextBoolean() ? 1 : -1;
        }
        aim();
        this.odo.showMove(by, this.pace);
    }

    /** His neck to where they'll be as his jaws shut. */
    private void aim() {
        if (!this.move.bites()) {
            return;
        }
        Vec3 at;
        if (this.foe != null) {
            at = local(this.foe, Math.max(0.0, this.move.shut - this.seconds) * 20.0 / this.pace);
            at = at.add(this.wide * WIDE, 0.0, 0.0);
        } else {
            at = OdoPose.local(this.odo.position(), this.odo.yBodyRot, this.spot);
        }
        double[] bent = OdoPose.aim(this.move, at);
        this.down = bent[0];
        this.aside = bent[1];
        this.odo.showAim((float) this.down, (float) this.aside);
    }

    /** Whatever he's at, he leaves off: burnt, caught in a light, running. */
    void cancel() {
        letGo(false);
        if (busy()) {
            this.move = OdoMove.NONE;
            this.foe = null;
            this.odo.showMove(OdoMove.NONE, 1.0);
        }
    }

    void tick(ServerLevel level) {
        follow();
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.grabCooldown > 0) {
            this.grabCooldown--;
        }
        if (this.move == OdoMove.NONE) {
            if (this.odo.isVehicle()) {
                this.odo.ejectPassengers();     // (nobody's in his jaws but while he has them there: loaded so, say)
            }
            return;
        }
        double was = this.seconds;
        this.seconds = ++this.ticks * this.pace / 20.0;
        if (this.foe != null && !this.foe.isAlive()) {
            this.foe = null;
            this.spot = this.odo.at(new Vec3(0.0, 1.5, 7.0));
        }
        if (this.move.bites()) {
            bite(level, was);
        } else if (this.move == OdoMove.STOMP && was < this.move.shut && this.seconds >= this.move.shut) {
            this.odo.footDown(level, foot(), STOMP_FULL);
        }
        if (this.seconds >= this.move.length || this.move == OdoMove.GRAB && this.struck.isEmpty() && this.seconds >= OdoMove.GRAB_MISSED) {
            end();
        }
    }

    private Vec3 foot() {
        return OdoIslandMonsterEntity.world(this.odo.position(), this.odo.yBodyRot, OdoPose.STOMPING_FOOT);
    }

    private void end() {
        OdoMove done = this.move;
        boolean missed = done.bites() && onFoot(this.foe) && this.struck.isEmpty();
        if (done.bites()) {
            this.lastWide = this.wide != 0 || missed;
        }
        letGo(false);
        this.move = OdoMove.NONE;
        // (a miss: gathering himself up again first)
        rest(missed ? 12 + this.odo.getRandom().nextInt(10) : done == OdoMove.STOMP ? 4 : 0);
        this.odo.showMove(OdoMove.NONE, 1.0);
        this.foe = null;
        if (done == OdoMove.REACT) {
            this.odo.startled();
        }
    }

    /** Which way he's to face while he's winding up (degrees), or NaN: he's committed. */
    float facing() {
        if (this.foe == null || this.move == OdoMove.NONE || this.seconds > (this.move == OdoMove.STOMP ? STEPS_IN : OdoMove.COMMIT)) {
            return Float.NaN;
        }
        return towards(this.foe, this.move == OdoMove.STOMP);
    }

    /** ...to have them ahead of him, or under the foot he stomps with, off to his right. */
    float towards(Entity target, boolean stomp) {
        double dx = target.getX() - this.odo.getX();
        double dz = target.getZ() - this.odo.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        if (!stomp) {
            return yaw;
        }
        double d = Math.max(Math.sqrt(dx * dx + dz * dz), OdoPose.STOMPING_FOOT.horizontalDistance());
        return yaw - (float) Math.toDegrees(Math.asin(OdoPose.STOMPING_FOOT.x / d));
    }

    private void follow() {
        LivingEntity target = this.foe != null ? this.foe : this.odo.getTarget();
        if (target == null) {
            this.followed = -1;
            this.going = Vec3.ZERO;
            return;
        }
        Vec3 at = target.getRootVehicle().position();
        if (target.getId() == this.followed) {
            Vec3 by = at.subtract(this.followedAt).multiply(1.0, 0.0, 1.0);
            this.going = by.lengthSqr() > 9.0 ? Vec3.ZERO : this.going.lerp(by, 0.5);      // (3 blocks at once: put there)
        } else {
            this.followed = target.getId();
            this.going = Vec3.ZERO;
        }
        this.followedAt = at;
    }

    // ------------------------------------------------------------------ his jaws

    private void bite(ServerLevel level, double was) {
        if (this.held != null) {
            hold(was);
            return;
        }
        // (a player can get out of the way once he's committed; nobody else is quick enough)
        if (was < (onFoot(this.foe) ? OdoMove.COMMIT : this.move.from)) {
            aim();
        }
        if (this.seconds >= this.move.from && was <= this.move.to) {
            if (Config.ODO_HITS.get()) {
                shutOn(level, was);
            } else if (was < this.move.shut && this.seconds >= this.move.shut && this.foe != null && this.odo.nearJaws(this.foe)) {
                caught(this.foe);
            }
        }
        if (was < this.move.shut && this.seconds >= this.move.shut) {
            this.odo.jawsShut(level, jaws(this.move.shut).teeth());
        }
        if (this.move == OdoMove.SWEEP && Config.ODO_HITS.get()) {
            rake(level, was);
        }
    }

    private OdoPose.Jaws jaws(double at) {
        return OdoPose.jaws(this.move, at, this.down, this.aside).in(this.odo.position(), this.odo.yBodyRot);
    }

    private void shutOn(ServerLevel level, double was) {
        LivingEntity meant = this.foe == null ? null : body(this.foe);
        AABB about = AABB.ofSize(jaws(Math.min(this.seconds, this.move.to)).teeth(), 14.0, 12.0, 14.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, about, e -> e.isAlive() && e != this.odo && !e.isSpectator()
                && !(e instanceof OdoIslandMonsterEntity) && (e == meant || !(e instanceof GodzillaEntity)))) {
            if (this.struck.contains(e) || e.getVehicle() instanceof LivingEntity) {
                continue;
            }
            // (whoever it's meant for: his jaws are as big as that; anyone else has to be in them)
            double pad = e != meant || this.wide != 0 ? 0.5 : Config.ODO_BITE_PADDING.get() + (onFoot(this.foe) ? 0.0 : 1.25);
            for (int i = 1; i <= STEPS; i++) {
                double at = Mth.lerp(i / (double) STEPS, was, this.seconds);
                if (at < this.move.from || at > this.move.to) {
                    continue;
                }
                OdoPose.Jaws jaws = jaws(at);
                if (between(e.getBoundingBox(), jaws, pad) && open(level, jaws.neck(), e.getBoundingBox())) {
                    caught(e);
                    break;
                }
            }
            if (this.held != null) {
                return;
            }
        }
    }

    /** Whether {@code box} is within {@code pad} of his mouth, from its hinge to its teeth (and not behind it). */
    private static boolean between(AABB box, OdoPose.Jaws jaws, double pad) {
        AABB near = box.inflate(pad);
        if (!near.contains(jaws.hinge()) && !near.contains(jaws.teeth()) && near.clip(jaws.hinge(), jaws.teeth()).isEmpty()) {
            return false;
        }
        Vec3 t = jaws.teeth();
        Vec3 nearest = new Vec3(Mth.clamp(t.x, box.minX, box.maxX), Mth.clamp(t.y, box.minY, box.maxY), Mth.clamp(t.z, box.minZ, box.maxZ));
        return nearest.subtract(jaws.hinge()).dot(t.subtract(jaws.hinge())) >= 0.0;
    }

    /** Whether there's a way from {@code from} to any of {@code box} with nothing solid in it. */
    private boolean open(ServerLevel level, Vec3 from, AABB box) {
        Vec3 c = box.getCenter();
        for (double y : new double[] {box.maxY - 0.1, c.y, box.minY + 0.2}) {
            Vec3 to = new Vec3(c.x, y, c.z);
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.odo));
            if (hit.getType() == HitResult.Type.MISS || box.inflate(0.3).contains(hit.getLocation())) {
                return true;
            }
        }
        return false;
    }

    private void caught(LivingEntity e) {
        this.struck.add(e);
        if (this.move == OdoMove.GRAB && e == this.foe && grabbable(e)) {
            seize(e);
            return;
        }
        this.odo.doHurtTarget(e);
    }

    /** His arm across in front of him: whoever it catches and his jaws don't is knocked aside, once. */
    private void rake(ServerLevel level, double was) {
        if (this.seconds >= OdoMove.RAKE_FROM && was < OdoMove.RAKE_TO) {
            Vec3 hand = this.odo.at(OdoPose.hand(this.seconds));
            for (LivingEntity e : Blasts.livingNear(level, hand, 2.0, this.odo)) {
                if (!(e instanceof OdoIslandMonsterEntity) && !(e instanceof GodzillaEntity) && open(level, this.odo.at(new Vec3(0.0, 5.0, 2.0)), e.getBoundingBox())) {
                    this.raked.add(e);
                }
            }
        }
        if (was < OdoMove.RAKE_TO && this.seconds >= OdoMove.RAKE_TO) {
            for (LivingEntity e : this.raked) {
                if (e.isAlive() && this.struck.add(e)) {
                    this.odo.strike(e, 0.4F, this.odo.at(new Vec3(4.0, 0.0, 4.0)).subtract(this.odo.position()), 0.9, 0.35);
                }
            }
            this.raked.clear();
        }
    }

    // ------------------------------------------------------------------ the grab

    static boolean grabbable(LivingEntity e) {
        return e.isAlive() && !e.isPassenger() && !e.isVehicle() && e.getBbWidth() < 1.2F && e.getBbHeight() < 2.6F
                && !(e instanceof Player p && Peace.spares(p));
    }

    private void seize(LivingEntity e) {
        // (some of a bite: never the end of anyone by itself)
        float hurt = (float) this.odo.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.3F;
        hurt = Math.min(hurt, e.getHealth() + e.getAbsorptionAmount() - 1.0F);
        if (hurt > 0.0F) {
            e.hurt(this.odo.damageSources().mobAttack(this.odo), hurt);
        }
        this.grabCooldown = Config.ODO_GRAB_COOLDOWN.get() * 20;
        if (e.isAlive() && e.startRiding(this.odo, true)) {
            this.held = e;
        }
    }

    /** Someone in his jaws: held till he lets go of them, or they're gone from there. */
    private void hold(double was) {
        LivingEntity e = this.held;
        if (e.getVehicle() != this.odo || !e.isAlive() || e.level() != this.odo.level() || this.seconds >= OdoMove.RELEASE) {
            letGo(this.seconds >= OdoMove.RELEASE);
        } else {
            e.fallDistance = 0.0F;
        }
    }

    /** Whoever he has, let go: thrown, or just dropped. */
    void letGo(boolean thrown) {
        LivingEntity e = this.held;
        this.held = null;
        if (e == null || e.getVehicle() != this.odo) {
            return;
        }
        this.lettingGo = true;
        e.stopRiding();
        this.lettingGo = false;
        e.fallDistance = 0.0F;
        if (thrown) {
            // (in the air what it's thrown at comes to rather over nine times as far)
            Vec3 way = Vec3.directionFromRotation(0.0F, this.odo.yBodyRot + 12.0F).scale(Config.ODO_GRAB_THROW.get() / 9.4);
            e.setDeltaMovement(way.x, 0.45, way.z);
            e.hurtMarked = true;
        }
    }

    /** Where whoever's in his jaws is, {@code at} seconds into it. */
    static Vec3 mouth(OdoIslandMonsterEntity odo, double at, double down, double aside) {
        OdoPose.Jaws jaws = OdoPose.jaws(OdoMove.GRAB, at, down, aside);
        return OdoIslandMonsterEntity.world(odo.position(), odo.yBodyRot, jaws.teeth().add(jaws.teeth().subtract(jaws.hinge()).scale(0.2)));
    }

    /** Someone held can't just get down; someone leaving the game is let go of first (or he'd leave with them). */
    @Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Held {
        private Held() {
        }

        @SubscribeEvent
        public static void onDismount(EntityMountEvent event) {
            if (event.isDismounting() && !event.getLevel().isClientSide && event.getEntityBeingMounted() instanceof OdoIslandMonsterEntity odo
                    && odo.isAlive() && event.getEntityMounting() instanceof Player player && player.isAlive() && player.isShiftKeyDown()
                    && odo.attacks().held == player && !odo.attacks().lettingGo) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
            if (event.getEntity().getVehicle() instanceof OdoIslandMonsterEntity odo) {
                odo.attacks().letGo(false);
                event.getEntity().stopRiding();
            }
        }
    }
}
