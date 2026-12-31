package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * (Server side) what the Odo Island Monster has seen and heard, and what he means to do about it: something moved, and he
 * stops and stares; he goes to look, slowly, his head low; he creeps up on someone who hasn't seen him; whoever he's after
 * gets out of his sight, and he knows no more than where he last saw or heard them. Only a player can be lost so: anything
 * else he's after he keeps track of.
 */
final class OdoMind {
    /** What he's about, for everyone to see (how he holds himself). */
    enum Mood {
        CALM, SUSPICIOUS, INVESTIGATING, STALKING, AGGRESSIVE, FRENZIED, SEARCHING, RETREATING;

        private static final Mood[] ALL = values();

        static Mood of(int i) {
            return ALL[Mth.clamp(i, 0, ALL.length - 1)];
        }
    }

    /** What he's up to with nobody to go for: only these three of them. */
    private enum Doing {
        NOTHING, STARING, LOOKING_INTO, CREEPING
    }

    /** So long after he last saw them he still knows where they are (a tree between them isn't out of sight)... */
    private static final int STILL_KNOWN = 15;
    /** ...there's nobody there, or it's been this long: he's lost them. */
    private static final int LOST_THERE = 40;
    private static final int LOST = 200;
    /** This close he knows of anyone. */
    private static final double BESIDE = 6.0;
    /** Creeping up on someone, this close he goes for them. */
    private static final double POUNCE = 13.0;
    /** Nothing he can do gets him to someone: he leaves them be this long. */
    private static final int LEAVE_BE = 30 * 20;
    private static final int LOOK_INTO_MOST = 40 * 20;

    private final OdoIslandMonsterEntity odo;
    private final RandomSource random;
    private Doing doing = Doing.NOTHING;
    private int left;
    /** Where what caught his attention is (as near as he can tell), and who, if he can see them. */
    @Nullable
    private Vec3 focus;
    @Nullable
    private Player watching;
    /** Staring at someone keeping still: his head on one side. */
    private boolean curious;
    private int disturbed;
    private int disturbedAt;
    private int unseen;
    // looking into it: where he's going, stopping to listen, how many places he's looked in
    @Nullable
    private Vec3 spot;
    private int pause;
    private int untilPause;
    private int places;
    // whoever he's after: where he last knew them to be, which way they were going, when
    private int knownId = -1;
    private Vec3 known = Vec3.ZERO;
    private Vec3 knownGoing = Vec3.ZERO;
    private int knownAt;
    private int leftBe = -1;
    private int leftBeUntil;

    OdoMind(OdoIslandMonsterEntity odo) {
        this.odo = odo;
        this.random = odo.getRandom();
    }

    Mood mood() {
        return this.odo.isFleeing() ? Mood.RETREATING : this.doing == Doing.STARING ? Mood.SUSPICIOUS
                : this.doing == Doing.LOOKING_INTO ? Mood.INVESTIGATING : this.doing == Doing.CREEPING ? Mood.STALKING
                : this.odo.isLookingAbout() ? Mood.CALM
                : this.odo.isSearching() && this.odo.getTarget() == null ? Mood.SEARCHING : this.odo.isFrenzied() ? Mood.FRENZIED
                : this.odo.getState() == OdoIslandMonsterEntity.STATE_ANGRY ? Mood.AGGRESSIVE : Mood.CALM;
    }

    boolean curious() {
        return this.curious && this.doing == Doing.STARING;
    }

    /** Whether something has his attention: he's not just wandering. */
    boolean busy() {
        return this.doing != Doing.NOTHING;
    }

    void forget() {
        this.doing = Doing.NOTHING;
        this.focus = null;
        this.watching = null;
        this.curious = false;
        this.spot = null;
        this.disturbed = 0;
    }

    // ------------------------------------------------------------------ what he sees

    /** How much of {@code e} he can see from where his eyes are: 0 none, 1 all of it. */
    double visible(Entity e) {
        ServerLevel level = (ServerLevel) this.odo.level();
        Vec3 eyes = this.odo.eyes();
        if (level.getBlockState(BlockPos.containing(eyes)).isSolidRender(level, BlockPos.containing(eyes))) {
            eyes = this.odo.locator(0.0, 8.9, 1.0);         // (his head's through a wall)
        }
        AABB box = e.getBoundingBox();
        Vec3 c = box.getCenter();
        double seen = 0.0;
        for (double y : new double[] {box.maxY - 0.15, c.y, box.minY + 0.2}) {
            Vec3 to = new Vec3(c.x, y, c.z);
            if (level.clip(new ClipContext(eyes, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, this.odo)).getType() == HitResult.Type.MISS) {
                seen += 1.0 / 3.0;
            }
        }
        return seen;
    }

    /** How far off he'd make {@code player} out, blocks, with nothing in the way: less in the dark, crouched, still, off to one side. */
    double noticeable(Player player) {
        Vec3 to = player.position().subtract(this.odo.position());
        float off = Math.abs(Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F - this.odo.getYHeadRot()));
        double cone = off < 60.0F ? 1.0 : off < 105.0F ? 0.5 : 0.0;
        if (cone == 0.0) {
            return 0.0;
        }
        BlockPos at = BlockPos.containing(player.getEyePosition());
        int sky = player.level().getBrightness(LightLayer.SKY, at) - player.level().getSkyDarken();
        int light = player.isOnFire() || player.isCurrentlyGlowing() ? 15 : Math.max(sky, player.level().getBrightness(LightLayer.BLOCK, at));
        double lit = 0.4 + 0.6 * Mth.clamp(light, 0, 15) / 15.0;
        double moving = player.isSprinting() ? 1.3 : player.isCrouching() ? 0.55 : 1.0;
        return Math.min(OdoIslandMonsterEntity.SIGHT_RANGE * 1.3, OdoIslandMonsterEntity.SIGHT_RANGE * cone * lit * moving);
    }

    /** Whether he sees {@code player} (not after them already). */
    boolean sees(Player player) {
        double d = this.odo.distanceTo(player);
        if (!Config.ODO_STEALTH.get()) {
            return d < OdoIslandMonsterEntity.SIGHT_RANGE && this.odo.hasLineOfSight(player);
        }
        double far = Math.max(noticeable(player), BESIDE);
        if (d >= far) {
            return false;
        }
        double much = visible(player);
        return much > 0.0 && (d < BESIDE || d < far * (0.4 + 0.6 * much));
    }

    /** He's caught sight of {@code player}, who hasn't seen him: whether he goes straight for them (or creeps up on them, or stares). */
    boolean pounces(Player player) {
        if (!Config.ODO_ADVANCED.get() || this.odo.getTarget() != null || this.odo.isSearching() || this.odo.isFrenzied()
                || this.odo.distanceTo(player) < POUNCE) {
            return true;
        }
        if (this.watching == player) {
            return false;           // (he's at it)
        }
        float roll = this.random.nextFloat();
        if (player.isCrouching() && roll < 0.5F) {
            stare(player.position(), player);
            this.curious = true;
            return false;
        }
        if (Config.ODO_STALKING.get() && roll < 0.45F) {
            creep(player);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ what he hears

    /** Something at {@code at} that carries {@code range} blocks; made by {@code by}, if anyone. */
    void hear(Vec3 at, double range, @Nullable Entity by) {
        if (this.odo.isBurnt() || !this.odo.isAlive() || this.odo.isFleeing() || this.odo.getHuntedLight() != null || this.odo.isLookingAbout()
                || this.odo.isNoAi() || by != null && by.getId() == this.leftBe && this.odo.tickCount < this.leftBeUntil) {
            return;
        }
        double d = this.odo.position().distanceTo(at);
        if (d >= range) {
            return;
        }
        if (d > range * 0.55) {
            // (a wall between: not so far)
            HitResult hit = this.odo.level().clip(new ClipContext(at, this.odo.eyes(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.odo));
            if (hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceToSqr(this.odo.eyes()) > 4.0) {
                return;
            }
        }
        // (he can't tell quite where: the further, the less)
        double out = 1.0 + d * 0.12;
        Vec3 about = at.add((this.random.nextDouble() * 2.0 - 1.0) * out, 0.0, (this.random.nextDouble() * 2.0 - 1.0) * out);
        LivingEntity target = this.odo.getTarget();
        if (target != null) {
            if (by == target && this.odo.tickCount - this.knownAt > STILL_KNOWN) {
                this.known = about;
                this.knownGoing = Vec3.ZERO;
                this.knownAt = this.odo.tickCount - STILL_KNOWN;        // (heard, not seen: there or thereabouts)
            }
            return;
        }
        if (this.odo.isSearching()) {
            this.odo.searchAt(about);
            return;
        }
        if (!Config.ODO_ADVANCED.get() || this.doing == Doing.CREEPING || this.watching != null) {
            return;
        }
        boolean again = this.odo.tickCount - this.disturbedAt > 15;      // (two steps of the same walk aren't two noises)
        if (again || this.disturbed == 0) {
            this.disturbed++;
            this.disturbedAt = this.odo.tickCount;
        }
        if (this.doing == Doing.LOOKING_INTO) {
            if (again) {
                this.spot = this.focus = about;
                this.pause = Math.max(this.pause, 10);
            }
        } else if (this.doing == Doing.STARING) {
            if (this.disturbed > 1 && again) {
                lookInto(about);
            }
        } else {
            stare(about, null);
        }
    }

    // ------------------------------------------------------------------ doing something about it

    private void stare(Vec3 at, @Nullable Player who) {
        this.doing = Doing.STARING;
        this.focus = at;
        this.watching = who;
        this.curious = false;
        this.left = 20 + this.random.nextInt(61);
    }

    private void creep(Player who) {
        this.doing = Doing.CREEPING;
        this.watching = who;
        this.focus = who.position();
        this.unseen = 0;
        this.pause = 0;
        this.untilPause = 40 + this.random.nextInt(40);
        int least = Config.ODO_STALK_MIN.get() * 20;
        this.left = least + this.random.nextInt(Math.max(1, Config.ODO_STALK_MAX.get() * 20 - least + 1));
    }

    void lookInto(Vec3 at) {
        this.doing = Doing.LOOKING_INTO;
        this.watching = null;
        this.curious = false;
        this.focus = at;
        this.places = 0;
        this.pause = 0;
        this.untilPause = 60 + this.random.nextInt(60);
        this.left = LOOK_INTO_MOST;
        // (something in a house: its door first)
        Vec3 door = door(at);
        this.spot = door != null ? door : at;
    }

    /** The nearest door within a few blocks of {@code at}. */
    @Nullable
    private Vec3 door(Vec3 at) {
        BlockPos middle = BlockPos.containing(at);
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-6, -2, -6), middle.offset(6, 3, 6))) {
            if (this.odo.level().isLoaded(pos) && this.odo.level().getBlockState(pos).getBlock() instanceof DoorBlock
                    && (best == null || pos.distSqr(middle) < best.distSqr(middle))) {
                best = pos.immutable();
            }
        }
        return best == null ? null : Vec3.atBottomCenterOf(best);
    }

    /** With nobody to go for: staring, creeping up, going to look (each tick; {@link OdoIslandMonsterEntity.ProwlGoal}). */
    void prowl(OdoMoveControl legs) {
        if (this.doing == Doing.NOTHING) {
            return;
        }
        if (this.watching != null) {
            Player who = this.watching;
            if (!who.isAlive() || Peace.spares(who) || who.level() != this.odo.level()) {
                forget();
                return;
            }
            if (this.odo.tickCount % 5 == 0) {
                this.unseen = visible(who) > 0.0 ? 0 : this.unseen + 5;
            }
            if (this.unseen < 10) {
                this.focus = who.position();
            }
        }
        switch (this.doing) {
            case STARING -> {
                look(this.focus, 4.0F, legs);
                if (--this.left <= 0) {
                    stared();
                }
            }
            case CREEPING -> creepOn(legs);
            case LOOKING_INTO -> goAndLook(legs);
            default -> {
            }
        }
    }

    /** He's had his look: at them, off to see, or never mind. */
    private void stared() {
        float roll = this.random.nextFloat();
        Player who = this.watching;
        if (who != null) {
            if (roll < 0.5F) {
                this.odo.goFor(who);
            } else if (roll < 0.75F) {
                lookInto(this.focus);
            } else {
                forget();
                this.leftBe = who.getId();
                this.leftBeUntil = this.odo.tickCount + 200;
            }
        } else if (this.disturbed > 1 || roll < 0.6F) {
            lookInto(this.focus);
        } else {
            forget();
        }
    }

    private void creepOn(OdoMoveControl legs) {
        Player who = this.watching;
        look(this.focus, 6.0F, legs);
        double d = this.odo.position().subtract(who.position()).horizontalDistance();
        if (d < POUNCE || --this.left <= 0) {
            this.odo.goFor(who);
            return;
        }
        if (this.unseen > 60) {
            lookInto(this.focus);
            return;
        }
        if (this.pause > 0) {
            this.pause--;
            return;
        }
        if (--this.untilPause <= 0) {
            this.pause = 15 + this.random.nextInt(35);
            this.untilPause = 40 + this.random.nextInt(60);
        }
        legs.go(this.focus.x, this.focus.z, 0.85, 0.0);
    }

    private void goAndLook(OdoMoveControl legs) {
        if (--this.left <= 0) {
            forget();
            return;
        }
        if (this.pause > 0) {
            this.pause--;
            // (listening, looking from one side to the other of it)
            double side = 9.0 * Math.sin(this.pause * 0.07);
            Vec3 to = this.focus.subtract(this.odo.position()).multiply(1.0, 0.0, 1.0);
            to = to.lengthSqr() < 9.0 ? Vec3.directionFromRotation(0.0F, this.odo.getYRot()).scale(8.0) : to.normalize().scale(8.0);
            look(this.odo.position().add(to).add(-to.z * side / 8.0, 0.0, to.x * side / 8.0), 4.0F, legs);
            return;
        }
        Vec3 to = this.spot.subtract(this.odo.position());
        if (to.horizontalDistanceSqr() < 64.0 || this.odo.horizontalCollision && to.horizontalDistanceSqr() < 256.0) {
            // there: nosing about it; then the next place, till he's had enough
            this.pause = 50 + this.random.nextInt(50);
            this.focus = this.spot;
            if (++this.places > 2) {
                forget();
                return;
            }
            double a = this.random.nextDouble() * Math.PI * 2.0;
            this.spot = this.spot.add(Math.cos(a) * 14.0, 0.0, Math.sin(a) * 14.0);
            return;
        }
        if (--this.untilPause <= 0) {
            this.pause = 25 + this.random.nextInt(25);
            this.untilPause = 80 + this.random.nextInt(80);
        }
        look(this.spot, 6.0F, legs);
        legs.go(this.spot.x, this.spot.z, 0.8, 0.0);
    }

    /** His head round to {@code at}, the rest of him after it if that's too far round for his neck. */
    private void look(Vec3 at, float quick, OdoMoveControl legs) {
        this.odo.getLookControl().setLookAt(at.x, at.y + 1.0, at.z, quick, quick);
        float yaw = (float) (Mth.atan2(at.z - this.odo.getZ(), at.x - this.odo.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        if (Math.abs(Mth.wrapDegrees(yaw - this.odo.getYRot())) > 45.0F) {
            legs.face(yaw, 3.0F);
        }
    }

    // ------------------------------------------------------------------ whoever he's after

    /** Whether {@code target} is someone he can lose sight of. */
    private static boolean losable(LivingEntity target) {
        return target instanceof Player && Config.ODO_ADVANCED.get() && Config.ODO_STEALTH.get();
    }

    /** Where {@code target} is, as far as he knows. */
    Vec3 whereabouts(LivingEntity target) {
        int since = this.odo.tickCount - this.knownAt;
        if (!losable(target) || target.getId() != this.knownId || since <= STILL_KNOWN) {
            return target.position();
        }
        return this.known.add(this.knownGoing.scale(Math.min(since, 30)));
    }

    /** Whether he knows where {@code target} is now. */
    boolean knows(LivingEntity target) {
        return !losable(target) || target.getId() == this.knownId && this.odo.tickCount - this.knownAt <= STILL_KNOWN;
    }

    void tick() {
        LivingEntity target = this.odo.getTarget();
        if (this.disturbed > 0 && this.doing == Doing.NOTHING && this.odo.tickCount - this.disturbedAt > 300) {
            this.disturbed = 0;
        }
        if (target == null) {
            this.knownId = -1;
            return;
        }
        if (busy()) {
            forget();
        }
        if (target.getId() != this.knownId) {
            this.knownId = target.getId();
            know(target);
        }
        if (!losable(target) || (this.odo.tickCount + this.odo.getId()) % 4 != 0) {
            return;
        }
        double d = this.odo.distanceTo(target);
        if (d < BESIDE + 3.0 || d < OdoIslandMonsterEntity.SPOT_RANGE && visible(target) > 0.0 || this.odo.attacks().busy()) {
            know(target);
            return;
        }
        int since = this.odo.tickCount - this.knownAt;
        boolean there = this.odo.position().subtract(whereabouts(target)).horizontalDistanceSqr() < 100.0;
        if (since > LOST || since > LOST_THERE && there) {
            this.odo.loseTrack(whereabouts(target));
        }
    }

    private void know(LivingEntity target) {
        this.known = target.position();
        this.knownGoing = this.odo.attacks().going();
        this.knownAt = this.odo.tickCount;
    }

    /** There's no getting at {@code who}: he leaves them be for a while. */
    void leaveBe(LivingEntity who) {
        this.leftBe = who.getId();
        this.leftBeUntil = this.odo.tickCount + LEAVE_BE;
    }

    boolean leavesBe(LivingEntity who) {
        return who.getId() == this.leftBe && this.odo.tickCount < this.leftBeUntil && this.odo.distanceTo(who) > BESIDE + 4.0;
    }
}
