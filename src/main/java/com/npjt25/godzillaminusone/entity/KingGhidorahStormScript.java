package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModSounds;
import com.npjt25.godzillaminusone.storm.KingGhidorahStormController;
import com.npjt25.godzillaminusone.storm.Storm;
import com.npjt25.godzillaminusone.storm.StormFlight;
import com.npjt25.godzillaminusone.storm.StormPhase;
import com.npjt25.godzillaminusone.storm.StormPlan;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

import javax.annotation.Nullable;

/**
 * King Ghidorah and his storm: what he does with it, one move after another, by the clock. His entrance (hidden up in it while
 * it gathers and hangs there; down through it, landing hard, up off his knees, his roar); leaving for a village (turning to it,
 * crouching, up into the clouds); on his way inside it; over the village, waiting, and down on it as he came the first time;
 * and out of it in a hurry when there's something to fight. Between these he's himself, and fights as he always has.
 *
 * <p>Where he is in each comes out of a plan made as it starts (where from, where to, how long each part takes) and the time
 * (StormPlan): the server and every client work it out alike, so he moves smoothly on every screen, and whoever comes in half
 * way through sees him where he is, not from the start of it.
 */
public final class KingGhidorahStormScript {
    /** How high over the storm's underside his feet are as he lies hidden in it: his whole length is inside it then. */
    public static final double LIES_AT = 5.0;
    /** How much room there has to be above and below him, flying: he's this tall with his wings up (blocks; measured on his clips). */
    public static final double FLIES_TALL = 82.0;
    /** How far back from where he lands he comes from (blocks, on the level). */
    private static final double COMES_FROM = 90.0;
    /** How far on towards the village he's got by the time he's up in the clouds. */
    private static final double CLIMBS_ON = 60.0;
    /** Coming out of it in a hurry: how long he takes to come down, and to be up on his feet and fighting (ticks). */
    private static final int PLUNGE = 100;
    private static final int PLUNGE_RISE = 40;
    /** His battle stance, after a roar: he can already move and fight, it's only how he stands till he does (ticks). */
    public static final int STANCE = 40;

    /** The clips, each with how long it is at its own pace (ticks: tools/make_ghidorah.py's STORM). */
    public enum Clip {
        STORM_TRAVEL(80, true), STORM_DESCENT(50, false), CLOUD_EMERGENCE(50, false), VILLAGE_DESCENT(100, false),
        LANDING_PREPARE(20, false), LANDING_BRAKE(40, false), HEAVY_LANDING(20, false), LANDING_RECOVERY(40, false),
        ENTRANCE_ROAR(100, false), BATTLE_STANCE(STANCE, false), VILLAGE_DEPARTURE(40, false), TAKEOFF_CROUCH(44, false),
        POWERFUL_TAKEOFF(26, false), STORM_ASCENT(90, false), ENTER_CLOUDS(60, false), EMERGENCY_DESCENT(140, false);

        public final int ticks;
        final RawAnimation animation;

        Clip(int ticks, boolean loops) {
            this.ticks = ticks;
            String name = "animation.king_ghidorah." + name().toLowerCase(java.util.Locale.ROOT);
            this.animation = loops ? RawAnimation.begin().thenLoop(name) : RawAnimation.begin().thenPlayAndHold(name);
        }
    }

    /** What's playing, and how far into it he is (animation ticks). */
    public record Playing(Clip clip, double at) {
    }

    private final KingGhidorahEntity k;

    // ---- the plan (synced: KingGhidorahEntity.DATA_STORM_PLAN)
    private boolean planned;
    /** Not to be seen before this tick of it. */
    private int unseen;
    private int wait;
    private int down;
    private int rise;
    private int roar;
    private Vec3 from = Vec3.ZERO;
    private Vec3 to = Vec3.ZERO;
    private float yawFrom;
    private float yawTo;

    // ---- the server's
    /** He's had his entrance out of a storm, or been given one since: the storm's his to have (saved). */
    private boolean stormy;
    /** Nobody to fight and nothing to do: ticks till he looks for a village (-1: not counting). Saved. */
    private int villageIn = -1;
    private boolean provoked;
    @Nullable
    private Vec3 offset;
    private int travelled;
    /** (Client) when his last roar out of the storm ended: his battle stance after it. */
    private int stanceFrom = Integer.MIN_VALUE;
    private int lastAction;

    KingGhidorahStormScript(KingGhidorahEntity king) {
        this.k = king;
    }

    // ------------------------------------------------------------------ what he's at

    public static boolean is(int action) {
        return action >= KingGhidorahEntity.ACTION_STORM_ENTRANCE && action <= KingGhidorahEntity.ACTION_STORM_PLUNGE;
    }

    /** Whether he's in the middle of any of it. */
    public boolean active() {
        return this.planned && is(this.k.getAction());
    }

    /** Whether he's coming in out of the storm that gathered with him: nothing hurts him, and he goes for nobody. */
    public boolean entering() {
        return this.k.getAction() == KingGhidorahEntity.ACTION_STORM_ENTRANCE;
    }

    /** Whether the storm has to stay for now, whatever the settings say: his entrance's lasts till he's done with it. */
    public boolean needsStorm() {
        return entering();
    }

    /** Whether it's to hang where it is, not follow him about: he's on his way down out of it, or up into it. */
    public boolean holdsStorm() {
        int a = this.k.getAction();
        return a == KingGhidorahEntity.ACTION_STORM_ENTRANCE || a == KingGhidorahEntity.ACTION_STORM_DEPART
                || a == KingGhidorahEntity.ACTION_STORM_ARRIVE;
    }

    /** Whether the lightning's his just now (his roar's, his warning over a village): none at random meanwhile. */
    public boolean ownsLightning() {
        int a = this.k.getAction();
        if (a != KingGhidorahEntity.ACTION_STORM_ENTRANCE && a != KingGhidorahEntity.ACTION_STORM_ARRIVE) {
            return false;
        }
        int t = this.k.getActionTicks();
        return a == KingGhidorahEntity.ACTION_STORM_ARRIVE && t < this.wait || t >= this.wait + this.down + this.rise - 20;
    }

    /** Whether he's hidden in the clouds: waiting there, or on his way in it. */
    public boolean hidden() {
        int a = this.k.getAction();
        return a == KingGhidorahEntity.ACTION_STORM_TRAVEL
                || (a == KingGhidorahEntity.ACTION_STORM_ENTRANCE || a == KingGhidorahEntity.ACTION_STORM_ARRIVE) && this.k.getActionTicks() < this.wait;
    }

    /** (Client) whether he isn't to be drawn at all yet: the cloud that hides him isn't solid. */
    public boolean unseen() {
        return is(this.k.getAction()) && (!this.planned || now(1.0F) < this.unseen);
    }

    /** Whether he's on his way through the storm's underside, up or down: it opens round him. */
    public boolean parting() {
        int a = this.k.getAction();
        double t = this.k.getActionTicks();
        return switch (a) {
            case KingGhidorahEntity.ACTION_STORM_ENTRANCE, KingGhidorahEntity.ACTION_STORM_ARRIVE -> t >= this.wait && t < this.wait + this.down;
            case KingGhidorahEntity.ACTION_STORM_DEPART -> t > this.wait * StormPlan.OFF_AT;
            case KingGhidorahEntity.ACTION_STORM_PLUNGE -> t < PLUNGE;
            default -> false;
        };
    }

    public StormPhase phase() {
        int a = this.k.getAction();
        int t = this.k.getActionTicks();
        if (a == KingGhidorahEntity.ACTION_STORM_ENTRANCE || a == KingGhidorahEntity.ACTION_STORM_ARRIVE) {
            boolean first = a == KingGhidorahEntity.ACTION_STORM_ENTRANCE;
            if (t < this.wait) {
                return first ? t < this.unseen ? StormPhase.STORM_FORMING : StormPhase.STORM_HOLD : StormPhase.VILLAGE_ARRIVAL;
            }
            int d = t - this.wait;
            if (d < this.down) {
                return d >= this.down * StormPlan.FLIES_FOR ? StormPhase.LANDING_PREPARATION
                        : first ? StormPhase.CLOUD_DESCENT : StormPhase.VILLAGE_DESCENT;
            }
            d -= this.down;
            return d < 4 ? StormPhase.LANDING_IMPACT : d < this.rise ? StormPhase.LANDING_RECOVERY : StormPhase.ENTRANCE_ROAR;
        }
        if (a == KingGhidorahEntity.ACTION_STORM_DEPART) {
            return t < this.wait * StormPlan.OFF_AT ? StormPhase.VILLAGE_DEPARTURE : StormPhase.STORM_ASCENT;
        }
        if (a == KingGhidorahEntity.ACTION_STORM_TRAVEL) {
            return StormPhase.STORM_TRAVEL;
        }
        if (a == KingGhidorahEntity.ACTION_STORM_PLUNGE) {
            return StormPhase.EMERGENCY_DESCENT;
        }
        if (this.k.isConquering()) {
            return this.k.atVillage() ? StormPhase.VILLAGE_DESTRUCTION : this.k.conquestVillage() == null ? StormPhase.VILLAGE_SEARCH
                    : this.k.isFlying() ? StormPhase.VISIBLE_VILLAGE_TRAVEL : StormPhase.VILLAGE_SEARCH;
        }
        return this.k.isFlying() ? StormPhase.COMBAT_FLIGHT : StormPhase.ACTIVE;
    }

    public StormFlight flight() {
        return switch (phase()) {
            case CLOUD_DESCENT, LANDING_PREPARATION, VILLAGE_DESCENT -> StormFlight.STORM_DESCENT;
            case STORM_FORMING, STORM_HOLD, VILLAGE_ARRIVAL, STORM_TRAVEL -> StormFlight.STORM_TRAVEL;
            case STORM_ASCENT -> StormFlight.STORM_ASCENT;
            case EMERGENCY_DESCENT -> StormFlight.EMERGENCY_DESCENT;
            case VISIBLE_VILLAGE_TRAVEL -> StormFlight.VISIBLE_VILLAGE_TRAVEL;
            case VILLAGE_DESTRUCTION -> StormFlight.VILLAGE_DESTRUCTION;
            case COMBAT_FLIGHT -> StormFlight.COMBAT_FLIGHT;
            default -> this.k.getTarget() != null ? StormFlight.COMBAT_FLIGHT : StormFlight.NORMAL_FLIGHT;
        };
    }

    // ------------------------------------------------------------------ the plan, sent and saved

    private void send() {
        CompoundTag t = new CompoundTag();
        t.putInt("Unseen", this.unseen);
        t.putInt("Wait", this.wait);
        t.putInt("Down", this.down);
        t.putInt("Rise", this.rise);
        t.putInt("Roar", this.roar);
        t.putDouble("FromX", this.from.x);
        t.putDouble("FromY", this.from.y);
        t.putDouble("FromZ", this.from.z);
        t.putDouble("ToX", this.to.x);
        t.putDouble("ToY", this.to.y);
        t.putDouble("ToZ", this.to.z);
        t.putFloat("YawFrom", this.yawFrom);
        t.putFloat("YawTo", this.yawTo);
        this.planned = true;
        this.k.getEntityData().set(KingGhidorahEntity.DATA_STORM_PLAN, t);
    }

    void read(CompoundTag t) {
        this.planned = t.contains("Down");
        this.unseen = t.getInt("Unseen");
        this.wait = t.getInt("Wait");
        this.down = t.getInt("Down");
        this.rise = t.getInt("Rise");
        this.roar = t.getInt("Roar");
        this.from = new Vec3(t.getDouble("FromX"), t.getDouble("FromY"), t.getDouble("FromZ"));
        this.to = new Vec3(t.getDouble("ToX"), t.getDouble("ToY"), t.getDouble("ToZ"));
        this.yawFrom = t.getFloat("YawFrom");
        this.yawTo = t.getFloat("YawTo");
    }

    void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Stormy", this.stormy);
        t.putInt("VillageIn", this.villageIn);
        t.putInt("Risen", this.risen);
        t.putBoolean("Roared", this.roared);
        int action = this.k.getAction();
        if (is(action)) {
            t.putInt("Action", action);
            t.putInt("Ticks", this.k.getActionTicks());
            t.put("Plan", this.k.getEntityData().get(KingGhidorahEntity.DATA_STORM_PLAN).copy());
        }
        tag.put("Storm", t);
    }

    void load(CompoundTag tag) {
        CompoundTag t = tag.getCompound("Storm");
        this.stormy = t.getBoolean("Stormy");
        this.risen = t.contains("Risen") ? t.getInt("Risen") : -1;
        this.roared = t.getBoolean("Roared");
        this.villageIn = t.contains("VillageIn") ? t.getInt("VillageIn") : -1;
        if (t.contains("Action")) {
            // (saved part way through: it goes on from there, none of what's been had again)
            this.k.getEntityData().set(KingGhidorahEntity.DATA_STORM_PLAN, t.getCompound("Plan"));
            read(t.getCompound("Plan"));
            this.k.restartAction(t.getInt("Action"), t.getInt("Ticks"));
        }
    }

    // ------------------------------------------------------------------ where he is, and how he's facing

    /** How far into it this side is, to the fraction of a tick, by the clock that never jumps (ScriptClock). */
    private double now(float partialTick) {
        long off = (int) this.k.level().getGameTime() - (long) this.k.getActionStart();
        double drift = ScriptClock.now(this.k.level(), partialTick) - this.k.level().getGameTime();
        return Math.max(0.0, off + drift);
    }

    /** Where his feet are {@code t} ticks into it. (On a journey: where the storm's got to, which the server knows.) */
    private Vec3 at(double t) {
        switch (this.k.getAction()) {
            case KingGhidorahEntity.ACTION_STORM_ENTRANCE, KingGhidorahEntity.ACTION_STORM_ARRIVE -> {
                double u = (t - this.wait) / this.down;
                return along(StormPlan.forward(u), StormPlan.down(u));
            }
            case KingGhidorahEntity.ACTION_STORM_DEPART -> {
                double u = t / this.wait;
                return along(StormPlan.onward(u), StormPlan.up(u));
            }
            case KingGhidorahEntity.ACTION_STORM_PLUNGE -> {
                double u = StormPlan.plunge(t / this.down);
                return along(u, u);
            }
            default -> {
                return this.k.position();
            }
        }
    }

    private Vec3 along(double level, double height) {
        return new Vec3(Mth.lerp(level, this.from.x, this.to.x), Mth.lerp(height, this.from.y, this.to.y), Mth.lerp(level, this.from.z, this.to.z));
    }

    private float yaw(double t) {
        double turning = switch (this.k.getAction()) {
            case KingGhidorahEntity.ACTION_STORM_DEPART -> this.wait * 2.0 / 13.0;
            case KingGhidorahEntity.ACTION_STORM_ARRIVE -> Math.max(20.0, this.wait * 0.8);
            case KingGhidorahEntity.ACTION_STORM_PLUNGE -> 30.0;
            default -> 0.0;
        };
        return turning <= 0.0 ? this.yawTo : Mth.rotLerp((float) StormPlan.smooth(t / turning), this.yawFrom, this.yawTo);
    }

    /** What he's playing just then. */
    @Nullable
    public Playing playing(float partialTick) {
        if (!active()) {
            return null;
        }
        double t = now(partialTick);
        switch (this.k.getAction()) {
            case KingGhidorahEntity.ACTION_STORM_ENTRANCE, KingGhidorahEntity.ACTION_STORM_ARRIVE -> {
                if (t < this.wait) {
                    // (so many times round it that it ends as he comes down)
                    return new Playing(Clip.STORM_TRAVEL, Mth.positiveModulo(t - this.wait, Clip.STORM_TRAVEL.ticks));
                }
                double u = (t - this.wait) / this.down * 160.0;
                if (u < 100.0) {
                    return this.k.getAction() == KingGhidorahEntity.ACTION_STORM_ARRIVE ? new Playing(Clip.VILLAGE_DESCENT, u)
                            : u < 50.0 ? new Playing(Clip.STORM_DESCENT, u) : new Playing(Clip.CLOUD_EMERGENCE, u - 50.0);
                }
                if (u < 160.0) {
                    return u < 120.0 ? new Playing(Clip.LANDING_PREPARE, u - 100.0) : new Playing(Clip.LANDING_BRAKE, u - 120.0);
                }
                double r = (t - this.wait - this.down) / this.rise * 60.0;
                if (r < 60.0) {
                    return r < 20.0 ? new Playing(Clip.HEAVY_LANDING, r) : new Playing(Clip.LANDING_RECOVERY, r - 20.0);
                }
                return new Playing(Clip.ENTRANCE_ROAR, Math.min(100.0, (t - this.wait - this.down - this.rise) / this.roar * 100.0));
            }
            case KingGhidorahEntity.ACTION_STORM_DEPART -> {
                double u = Math.min(260.0, t / this.wait * 260.0);
                return u < 40.0 ? new Playing(Clip.VILLAGE_DEPARTURE, u) : u < 84.0 ? new Playing(Clip.TAKEOFF_CROUCH, u - 40.0)
                        : u < 110.0 ? new Playing(Clip.POWERFUL_TAKEOFF, u - 84.0) : u < 200.0 ? new Playing(Clip.STORM_ASCENT, u - 110.0)
                        : new Playing(Clip.ENTER_CLOUDS, u - 200.0);
            }
            case KingGhidorahEntity.ACTION_STORM_PLUNGE -> {
                return new Playing(Clip.EMERGENCY_DESCENT, Math.min(Clip.EMERGENCY_DESCENT.ticks, t));
            }
            default -> {
                return new Playing(Clip.STORM_TRAVEL, Mth.positiveModulo(t, Clip.STORM_TRAVEL.ticks));
            }
        }
    }

    /** (Client) his battle stance, for a moment after his roar, till he does something else. */
    public boolean inStance() {
        return this.stanceFrom != Integer.MIN_VALUE && this.k.tickCount - this.stanceFrom < STANCE;
    }

    /** (Client) every tick, once he's been moved as any creature is: put where the plan has him instead. */
    void clientTick() {
        int action = this.k.getAction();
        if (this.lastAction != action) {
            if ((this.lastAction == KingGhidorahEntity.ACTION_STORM_ENTRANCE || this.lastAction == KingGhidorahEntity.ACTION_STORM_ARRIVE)
                    && action == KingGhidorahEntity.ACTION_NONE) {
                this.stanceFrom = this.k.tickCount;
            }
            this.lastAction = action;
        }
        if (!active() || action == KingGhidorahEntity.ACTION_STORM_TRAVEL) {
            return;
        }
        Vec3 was = at(now(0.0F));
        Vec3 is = at(now(1.0F));
        this.k.setPos(is);
        this.k.xo = this.k.xOld = was.x;
        this.k.yo = this.k.yOld = was.y;
        this.k.zo = this.k.zOld = was.z;
        face(yaw(now(1.0F)), yaw(now(0.0F)));
    }

    private void face(float yaw, float before) {
        this.k.setYRot(yaw);
        this.k.yRotO = before;
        this.k.yBodyRot = yaw;
        this.k.yBodyRotO = before;
        this.k.yHeadRot = yaw;
        this.k.yHeadRotO = before;
        this.k.setXRot(0.0F);
        this.k.xRotO = 0.0F;
    }

    // ------------------------------------------------------------------ his entrance

    /** Whether, spawned there now, he'd come in out of a storm. */
    static boolean entersByStorm(ServerLevel level) {
        return Config.STORM_ENTRANCE.get() && KingGhidorahStormController.skyFor(level);
    }

    /** Just spawned, and not in the world yet: not to be seen where he was put, till his entrance begins. */
    void holdBack() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Held", true);
        this.k.getEntityData().set(KingGhidorahEntity.DATA_STORM_PLAN, t);
    }

    /** (Client) not to be drawn: put in the world only now, his entrance about to begin. */
    public boolean heldBack() {
        return this.k.getEntityData().get(KingGhidorahEntity.DATA_STORM_PLAN).getBoolean("Held");
    }

    /**
     * His entrance: a storm begins to gather over whoever spawned him (the nearest player; nobody near: where he was put), and
     * he's up in it, out of sight, to come down 40 to 70 blocks from them.
     */
    public void startEntrance() {
        if (this.k.level() instanceof ServerLevel level) {
            Player near = level.getNearestPlayer(this.k.getX(), this.k.getY(), this.k.getZ(), 128.0, false);
            startEntrance(level, near != null ? near.position() : this.k.position());
        }
    }

    /** A new one of him, {@code king}, coming in out of a storm over {@code about}, to land {@code off} blocks from it. */
    public static void summon(ServerLevel level, KingGhidorahEntity king, Vec3 about, double off) {
        king.moveTo(about.x, about.y, about.z, 0.0F, 0.0F);
        king.enterNow();
        king.setHealth(king.getMaxHealth());
        level.addFreshEntity(king);
        king.stormScript().startEntrance(level, about, off, off);
    }

    public void startEntrance(ServerLevel level, Vec3 about) {
        startEntrance(level, about, Config.STORM_LANDS_FROM.get(), Config.STORM_LANDS_TO.get());
    }

    private void startEntrance(ServerLevel level, Vec3 about, double least, double most) {
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        Storm storm = storms.gather(level, this.k, about.x, about.z);
        long now = level.getGameTime();
        double solid = StormPlan.unsmooth(storm.opacity(now) / Math.max(0.01, storm.most)) * storm.formation;
        this.unseen = (int) Math.round(storm.formation - solid);
        this.wait = this.unseen + ticks(Config.STORM_HOLD.get());
        this.down = ticks(Config.STORM_DESCENT.get());
        this.rise = ticks(Config.STORM_RECOVERY.get());
        this.roar = ticks(Config.STORM_ROAR.get());
        comeDownOn(level, storm, StormLanding.find(level, about, least, most, this.k), about);
        this.k.bossBar().setVisible(false);
        begin(KingGhidorahEntity.ACTION_STORM_ENTRANCE);
    }

    /** From up in the storm down to {@code land}, facing {@code about}: he comes from beyond it, towards them. */
    private void comeDownOn(ServerLevel level, Storm storm, Vec3 land, Vec3 about) {
        Vec3 way = about.subtract(land).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() > 1.0 ? way.normalize() : Vec3.directionFromRotation(0.0F, this.k.getYRot());
        this.to = land;
        this.from = new Vec3(land.x, storm.base + LIES_AT, land.z).subtract(way.scale(COMES_FROM));
        this.yawTo = yawOf(way);
        this.yawFrom = this.yawTo;
    }

    private void begin(int action) {
        this.k.stopEverything();
        send();
        this.k.setFlying(true);
        this.k.startAction(action);
        this.provoked = false;
        if (action != KingGhidorahEntity.ACTION_STORM_TRAVEL) {
            Storm storm = KingGhidorahStormController.of(this.k);
            if (storm != null && this.k.level() instanceof ServerLevel level) {
                storm.keep(this.from, this.to, level.getGameTime() + this.wait + this.down + this.rise + this.roar + 100L);
                KingGhidorahEntity.keepLoaded(level, this.from);
                KingGhidorahEntity.keepLoaded(level, this.to);
            }
            serverPlace(0.0);
        }
    }

    private void serverPlace(double t) {
        Vec3 p = at(t);
        this.k.setDeltaMovement(Vec3.ZERO);
        this.k.setPos(p);
        float yaw = yaw(t);
        face(yaw, yaw);
    }

    private static int ticks(double seconds) {
        return Math.max(1, (int) Math.round(seconds * 20.0));
    }

    private static float yawOf(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    // ------------------------------------------------------------------ village to village

    /** Whether he'd go to a village inside his storm (else he flies there in plain sight). */
    boolean travelsHidden() {
        return Config.STORM_PERSISTENT.get() && Config.STORM_VILLAGE_TRAVEL.get() && KingGhidorahStormController.covers(this.k);
    }

    /** Whether it's solid enough, or will be by the time he's up there, to hide him. */
    boolean canHide(ServerLevel level) {
        Storm storm = KingGhidorahStormController.of(this.k);
        return storm != null && storm.isWhole(level.getGameTime() + Config.STORM_ASCENT.get() * 20.0 * 0.7);
    }

    /** Off to {@code village}, up into his storm. */
    void depart(ServerLevel level, BlockPos village) {
        Storm storm = KingGhidorahStormController.of(this.k);
        if (storm == null) {
            return;
        }
        Vec3 way = Vec3.atBottomCenterOf(village).subtract(this.k.position()).multiply(1.0, 0.0, 1.0);
        double far = way.length();
        way = far > 1.0 ? way.scale(1.0 / far) : Vec3.directionFromRotation(0.0F, this.k.getYRot());
        this.unseen = 0;
        this.wait = ticks(Config.STORM_ASCENT.get());
        this.down = 1;
        this.rise = this.roar = 0;
        this.from = this.k.position();
        this.to = new Vec3(this.from.x, storm.base + LIES_AT, this.from.z).add(way.scale(Math.min(far, CLIMBS_ON)));
        this.yawFrom = this.k.yBodyRot;
        this.yawTo = yawOf(way);
        storm.village = village;
        begin(KingGhidorahEntity.ACTION_STORM_DEPART);
        this.k.setFlying(false);        // (he's still on the ground for the first of it)
        this.k.setNoGravity(true);
    }

    /** Called to {@code at}: wherever he was going in it, that's where he's going now; and he's kept running till he's off, nobody being near him. */
    void redirect(ServerLevel level, BlockPos at) {
        Storm storm = KingGhidorahStormController.of(this.k);
        if (storm == null || storm.isGoing() || this.k.inEntrance()) {
            return;
        }
        storm.keep(this.k.position(), this.k.position(), level.getGameTime() + 600L);
        if (storm.trip != null) {
            storm.redirect(at, level.getGameTime());
        } else if (this.k.getAction() == KingGhidorahEntity.ACTION_STORM_DEPART) {
            storm.village = at;
        }
    }

    /** Up in it: it sets off for the village, and he with it. */
    private void setOff(ServerLevel level, Storm storm, BlockPos village) {
        long now = level.getGameTime();
        storm.village = village;
        storm.hides = true;
        storm.setOff(village.getX() + 0.5, village.getZ() + 0.5, Config.STORM_TRAVEL_SPEED.get(), Config.STORM_ACCELERATION.get(),
                Config.STORM_DECELERATION.get(), now);
        this.offset = this.k.position().subtract(storm.x, 0.0, storm.z);
        this.travelled = 0;
        this.from = this.to = this.k.position();
        this.yawFrom = this.yawTo = this.k.getYRot();
        this.down = 1;
        begin(KingGhidorahEntity.ACTION_STORM_TRAVEL);
    }

    /** Put back in the world where his storm's got to, on his way in it (the storm had carried him where nothing's loaded). */
    public void resumeTravel(ServerLevel level, Storm storm) {
        this.k.moveTo(storm.x, storm.base + LIES_AT, storm.z, this.k.getYRot(), 0.0F);
        if (!storm.hides) {
            storm.stopTrip(level.getGameTime());
            this.k.setPos(storm.x, this.k.groundBelow(storm.x, storm.z) + KingGhidorahEntity.CONQUEST_ALTITUDE, storm.z);
            this.k.resumeConquest();
            return;
        }
        this.k.setNoGravity(true);
        this.k.noPhysics = true;
        this.offset = null;
        this.travelled = 1000;
    }

    /** Over the village: he waits up there a moment, then comes down on it as he came the first time. */
    private void arrive(ServerLevel level, Storm storm, BlockPos village) {
        long now = level.getGameTime();
        Vec3 middle = Vec3.atBottomCenterOf(village);
        this.unseen = 0;
        this.wait = ticks(Config.VILLAGE_WARNING.get());
        this.down = ticks(Config.VILLAGE_DESCENT.get());
        this.rise = ticks(Config.VILLAGE_RECOVERY.get());
        this.roar = ticks(Config.VILLAGE_ROAR.get());
        double off = Config.COPPER_PYRAMID_DISTANCE.get();
        Vec3 land = this.k.isCalled() ? StormLanding.find(level, middle, off, off, this.k) : StormLanding.find(level, middle, 24.0, 60.0, this.k);
        Vec3 here = this.k.position();
        this.to = land;
        this.from = new Vec3(here.x, storm.base + LIES_AT, here.z);
        this.yawFrom = this.k.getYRot();
        this.yawTo = yawOf(land.subtract(here).multiply(1.0, 0.0, 1.0));
        storm.stopTrip(now);
        storm.vx = storm.vz = 0.0;
        storm.hides = false;
        storm.stirFrom = now;
        storm.stirTo = now + this.wait + 40;
        storm.told = false;
        begin(KingGhidorahEntity.ACTION_STORM_ARRIVE);
    }

    /** Something to fight, and he's up in the clouds or on his way there: down he comes at it. */
    private void breakOff(ServerLevel level, @Nullable LivingEntity foe) {
        Storm storm = KingGhidorahStormController.of(this.k);
        if (storm != null) {
            storm.stopTrip(level.getGameTime());
            storm.hides = false;
        }
        double up = this.k.getY() - this.k.groundBelow(this.k.getX(), this.k.getZ());
        if (up < 3.0) {
            this.k.setFlying(false);
            this.k.endAction();
        } else if (up < 70.0) {
            this.k.comeDown();
        } else {
            plunge(level, foe != null ? foe.position() : this.k.position());
        }
        if (foe != null && foe.isAlive()) {
            this.k.setTarget(foe);
        }
    }

    private void plunge(ServerLevel level, Vec3 at) {
        Vec3 here = this.k.position();
        Vec3 flat = at.subtract(here).multiply(1.0, 0.0, 1.0);
        double far = flat.length();
        // (as near it as he can get in the time, and no nearer than he fights from)
        Vec3 near = far > 160.0 ? here.add(flat.scale(120.0 / far)) : at;
        Vec3 land = StormLanding.find(level, near, 40.0, 75.0, this.k);
        this.unseen = this.wait = 0;
        this.down = PLUNGE;
        this.rise = PLUNGE_RISE;
        this.roar = 0;
        this.from = here;
        this.to = land;
        this.yawFrom = this.k.getYRot();
        this.yawTo = yawOf(land.subtract(here).multiply(1.0, 0.0, 1.0));
        begin(KingGhidorahEntity.ACTION_STORM_PLUNGE);
    }

    /** Struck, by somebody: on his way to a village, that's enough to bring him down. */
    void struck(DamageSource source) {
        if (source.getEntity() instanceof LivingEntity by && by != this.k) {
            this.provoked = true;
        }
    }

    // ------------------------------------------------------------------ each tick (the server's)

    /** Whatever he's at: his storm's there if it's to be; with nobody to fight, a village in a while. */
    void idle(ServerLevel level) {
        if (this.risen >= 0) {
            risenTick();
        }
        if (this.k.tickCount % 20 == 0 && this.stormy && !active() && !this.k.isTransformingToG() && !this.k.isShape()
                && Config.STORM_PERSISTENT.get() && KingGhidorahStormController.skyFor(level) && !KingGhidorahStormController.covers(this.k)) {
            KingGhidorahStormController.get(level).gather(level, this.k, this.k.getX(), this.k.getZ());
        }
        Storm storm = this.k.tickCount % 5 == 0 ? KingGhidorahStormController.of(this.k) : null;
        if (storm != null && !storm.isGoing() && (storm.phase != phase() || storm.flight != flight())) {
            storm.phase = phase();
            storm.flight = flight();
            storm.told = false;
        }
        if (this.villageIn < 0 || this.k.isBusy() || this.k.isNoAi()) {
            return;
        }
        if (this.k.getTarget() != null || this.k.isConquering() || this.k.isMauling()) {
            this.villageIn = delay(level);
        } else if (--this.villageIn <= 0 && Config.STORM_VILLAGE_DESTRUCTION.get()) {
            this.villageIn = 20 * 300;       // (nowhere to be found: he looks again in five minutes)
            this.k.seekVillage();
        }
    }

    /** The time between his being done with one thing and setting off for a village. */
    int delay(ServerLevel level) {
        double least = Math.min(Config.VILLAGE_DELAY_MIN.get(), Config.VILLAGE_DELAY_MAX.get());
        double most = Math.max(Config.VILLAGE_DELAY_MIN.get(), Config.VILLAGE_DELAY_MAX.get());
        return Math.max(1, (int) Math.round((least + (most - least) * level.getRandom().nextDouble()) * 20.0));
    }

    /** How long since he rose out of Ghidorah (ticks), his roar and his storm still to come; -1: neither is. */
    private int risen = -1;
    private boolean roared;

    /**
     * Risen out of Ghidorah, his transformation's animation over and he himself standing there: a moment, then he roars; and only
     * when he's roared do the clouds begin to gather over him.
     */
    public void rise() {
        this.risen = 0;
        this.roared = false;
    }

    /** Whether he's still to roar, risen, and his storm to begin (he doesn't set off for a village before that). */
    public boolean justRisen() {
        return this.risen >= 0;
    }

    /** (ticks) From his standing there to his roar; the longest he waits to be free for it. */
    private static final int RISEN_ROARS_AT = 16;
    private static final int RISEN_WAITS = 300;

    private void risenTick() {
        this.risen++;
        int action = this.k.getAction();
        if (!this.roared && this.risen >= RISEN_ROARS_AT && !this.k.isBusy() && !this.k.isFlying()) {
            this.roared = true;
            this.k.startAction(KingGhidorahEntity.ACTION_ROAR);
        } else if (this.roared && action != KingGhidorahEntity.ACTION_ROAR && action != KingGhidorahEntity.ACTION_ROAR_2 || this.risen > RISEN_WAITS) {
            this.risen = -1;
            makeStormy(false);
        }
    }

    /** From now on the storm's his, and with nobody to fight he goes from village to village. */
    public void makeStormy(boolean villages) {
        this.stormy = true;
        if (villages && this.k.level() instanceof ServerLevel level) {
            this.villageIn = delay(level);
        }
    }

    public boolean isStormy() {
        return this.stormy;
    }

    // ------------------------------------------------------------------ by hand (/godzilla ghidorah ...)

    /** His entrance from the very start, whatever he was at: a new storm over {@code about}, nothing left of the old one. */
    public void replay(ServerLevel level, Vec3 about) {
        KingGhidorahStormController.get(level).remove(this.k.getUUID());
        this.k.forgetVillages();
        this.villageIn = -1;
        this.stanceFrom = Integer.MIN_VALUE;
        startEntrance(level, about);
    }

    /** His storm's going, or gone, for good: it doesn't gather over him again by itself. */
    public void letStormGo() {
        this.stormy = false;
    }

    /** Whether, setting off for a village now, he'd go inside it. */
    public boolean travelsInside() {
        return travelsHidden();
    }

    /** The phases {@link #jump} goes to. */
    public static final java.util.List<StormPhase> PHASES = java.util.List.of(StormPhase.STORM_FORMING, StormPhase.STORM_HOLD, StormPhase.CLOUD_DESCENT,
            StormPhase.LANDING_PREPARATION, StormPhase.LANDING_IMPACT, StormPhase.LANDING_RECOVERY, StormPhase.ENTRANCE_ROAR, StormPhase.BATTLE_STANCE,
            StormPhase.ACTIVE, StormPhase.VILLAGE_DEPARTURE, StormPhase.STORM_ASCENT, StormPhase.STORM_TRAVEL, StormPhase.VISIBLE_VILLAGE_TRAVEL,
            StormPhase.VILLAGE_ARRIVAL, StormPhase.VILLAGE_DESCENT, StormPhase.VILLAGE_DESTRUCTION, StormPhase.EMERGENCY_DESCENT, StormPhase.STORM_DISSIPATING);

    /** Straight to a phase of it, {@code about} being where whoever wants it is. Null: he's there; else, why he can't be. */
    @Nullable
    public String jump(ServerLevel level, StormPhase phase, Vec3 about) {
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        if (!KingGhidorahStormController.skyFor(level)) {
            return "There's no sky here for a storm.";
        }
        switch (phase) {
            case STORM_FORMING -> replay(level, about);
            case STORM_HOLD, CLOUD_DESCENT, LANDING_PREPARATION, LANDING_IMPACT, LANDING_RECOVERY, ENTRANCE_ROAR, BATTLE_STANCE -> {
                if (!entering()) {
                    startEntrance(level, about);
                }
                Storm storm = storms.of(this.k.getUUID());
                if (storm != null) {
                    storms.makeWhole(level, storm);
                }
                int lands = this.wait + this.down;
                this.k.restartAction(KingGhidorahEntity.ACTION_STORM_ENTRANCE, switch (phase) {
                    case STORM_HOLD -> this.unseen;
                    case CLOUD_DESCENT -> this.wait - 1;
                    case LANDING_PREPARATION -> this.wait + (int) Math.ceil(this.down * StormPlan.FLIES_FOR);
                    case LANDING_IMPACT -> lands - 1;
                    case LANDING_RECOVERY -> lands + 4;
                    case ENTRANCE_ROAR -> lands + this.rise - 1;
                    default -> lands + this.rise + this.roar - 1;
                });
                serverPlace(this.k.getActionTicks());
            }
            case ACTIVE -> {
                if (active()) {
                    breakOff(level, null);
                } else {
                    return "He's himself already.";
                }
            }
            case VILLAGE_DEPARTURE, STORM_ASCENT, STORM_TRAVEL -> {
                if (active() || this.k.isFlying() || this.k.isBusy()) {
                    return "He's in the middle of something: 'phase active' first, or wait till he's on the ground.";
                }
                if (!Config.STORM_PERSISTENT.get() || !Config.STORM_VILLAGE_TRAVEL.get()) {
                    return "He doesn't travel inside his storm: enablePersistentKingGhidorahStorm or enableVillageStormTravel is off.";
                }
                BlockPos village = this.k.goToVillage(level);
                if (village == null) {
                    return "There's no village he hasn't destroyed near enough.";
                }
                storms.makeWhole(level, storms.gather(level, this.k, this.k.getX(), this.k.getZ()));
                this.stormy = true;
                depart(level, village);
                if (phase != StormPhase.VILLAGE_DEPARTURE) {
                    this.k.restartAction(KingGhidorahEntity.ACTION_STORM_DEPART, phase == StormPhase.STORM_ASCENT
                            ? (int) Math.round(this.wait * StormPlan.OFF_AT) - 1 : this.wait - 1);
                    serverPlace(this.k.getActionTicks());
                }
            }
            case VISIBLE_VILLAGE_TRAVEL -> {
                if (active()) {
                    return "He's in the middle of something: 'phase active' first.";
                }
                if (this.k.goToVillage(level) == null) {
                    return "There's no village he hasn't destroyed near enough.";
                }
                this.k.resumeConquest();
            }
            case VILLAGE_ARRIVAL, VILLAGE_DESCENT, VILLAGE_DESTRUCTION -> {
                BlockPos village = this.k.goToVillage(level);
                if (village == null) {
                    return "There's no village he hasn't destroyed near enough.";
                }
                Vec3 at = Vec3.atBottomCenterOf(village);
                Vec3 way = at.subtract(this.k.position()).multiply(1.0, 0.0, 1.0);
                way = way.lengthSqr() > 1.0 ? way.normalize() : Vec3.directionFromRotation(0.0F, this.k.getYRot());
                // (it, and he in it, over the village at once)
                Storm storm = storms.gather(level, this.k, at.x, at.z);
                storms.makeWhole(level, storm);
                storm.stopTrip(level.getGameTime());
                storm.x = at.x;
                storm.z = at.z;
                storm.village = village;
                this.stormy = true;
                this.k.setPos(at.x - way.x * COMES_FROM, storm.base + LIES_AT, at.z - way.z * COMES_FROM);
                this.k.setYRot(yawOf(way));
                arrive(level, storm, village);
                if (phase != StormPhase.VILLAGE_ARRIVAL) {
                    this.k.restartAction(KingGhidorahEntity.ACTION_STORM_ARRIVE, phase == StormPhase.VILLAGE_DESCENT ? this.wait - 1
                            : this.wait + this.down + this.rise + this.roar - 1);
                    serverPlace(this.k.getActionTicks());
                }
            }
            case EMERGENCY_DESCENT -> {
                if (!hidden()) {
                    Storm storm = storms.gather(level, this.k, this.k.getX(), this.k.getZ());
                    this.k.setPos(this.k.getX(), storm.base + LIES_AT, this.k.getZ());
                }
                breakOff(level, null);
            }
            case STORM_DISSIPATING -> {
                Storm storm = storms.of(this.k.getUUID());
                if (storm == null || storm.isGoing()) {
                    return "He has no storm to go.";
                }
                letStormGo();
                storms.dismiss(level, storm);
            }
            default -> {
                return "That's not a phase to go to.";
            }
        }
        return null;
    }

    /** Ticks till he looks for a village (-1: he won't). */
    public int villageIn() {
        return this.villageIn;
    }

    /** How high his feet may be, flying, for all of him to be under the clouds (his wings and heads too) and his highest flight. */
    double ceiling(ServerLevel level, double ground) {
        Storm storm = KingGhidorahStormController.of(this.k);
        double top = ground + Config.KING_GHIDORAH_MAX_FLIGHT.get();
        if (storm != null && !storm.isGoing()) {
            top = Math.min(top, storm.base);
        }
        return Math.max(ground + 8.0, top - Config.STORM_CLEARANCE.get() - FLIES_TALL);
    }

    void tick(ServerLevel level, int action, int t) {
        Storm storm = KingGhidorahStormController.of(this.k);
        this.k.setNoGravity(true);
        this.k.noPhysics = true;
        if (this.k.tickCount % 10 == 0) {
            KingGhidorahEntity.keepLoaded(level, this.k.position());
            if (action == KingGhidorahEntity.ACTION_STORM_ENTRANCE || action == KingGhidorahEntity.ACTION_STORM_ARRIVE) {
                KingGhidorahEntity.keepLoaded(level, this.to);
            }
        }
        switch (action) {
            case KingGhidorahEntity.ACTION_STORM_ENTRANCE, KingGhidorahEntity.ACTION_STORM_ARRIVE -> comeDownTick(level, storm, action, t);
            case KingGhidorahEntity.ACTION_STORM_DEPART -> departTick(level, storm, t);
            case KingGhidorahEntity.ACTION_STORM_TRAVEL -> travelTick(level, storm);
            default -> plungeTick(level, t);
        }
    }

    private void comeDownTick(ServerLevel level, @Nullable Storm storm, int action, int t) {
        boolean first = action == KingGhidorahEntity.ACTION_STORM_ENTRANCE;
        serverPlace(t);
        int lands = this.wait + this.down;
        if (t < this.wait) {
            this.k.bossBar().setVisible(!first);
            if (first && storm != null && t == this.unseen - 1) {
                storm.phase = StormPhase.STORM_HOLD;
            }
            if (!first && this.k.reached(2)) {
                this.k.alarmVillage(level);
            }
            if (!first && storm != null && this.k.reached(this.wait / 2)) {
                // (two bolts, to either side of the village)
                around(level, storm, Vec3.atBottomCenterOf(storm.village != null ? storm.village : BlockPos.containing(this.to)), 45.0, 80.0,
                        level.getRandom().nextDouble() * Mth.TWO_PI, 0);
            }
            return;
        }
        if (this.k.reached(this.wait)) {
            this.k.bossBar().setVisible(true);
            this.k.sound(level, this.k.position().add(0.0, 20.0, 0.0), ModSounds.KING_GHIDORAH_CLOUD_BURST.get(), 24.0F, 0.6F);
            level.playSound(null, this.k.getX(), this.k.getY() + 20.0, this.k.getZ(), ModSounds.KING_GHIDORAH_FLYING.get(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 20.0F, 1.0F);
        }
        if (this.k.reached(this.wait + (int) (this.down * 0.75))) {
            this.k.sound(level, this.k.position().add(0.0, 30.0, 0.0), ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 18.0F, 0.85F);
        }
        if (this.k.reached(lands)) {
            landing(level, 1.0F);
        }
        if (this.rise >= 40 && this.k.reached(lands + this.rise / 4)) {
            this.k.sound(level, this.k.position().add(0.0, 20.0, 0.0), ModSounds.KING_GHIDORAH_STAND_UP.get(), 16.0F, 1.0F);
        }
        int roars = lands + this.rise;
        if (this.k.reached(roars)) {
            KingGhidorahEntity.roarOut(level, this.k.position(), ModSounds.KING_GHIDORAH_ENTRANCE_ROAR.get(), net.minecraft.sounds.SoundSource.HOSTILE);
            this.k.roarShatters(level);
            this.k.roarShake(level, KingGhidorahEntity.ROAR_SHAKE_SECONDS);
        }
        if (storm != null && Config.STORM_LIGHTNING.get() && Config.STORM_ROAR_LIGHTNING.get()) {
            // two behind him, two at his wing tips' either side, two about him
            double yaw = Math.toRadians(this.yawTo) + Mth.HALF_PI;
            if (this.k.reached(roars + this.roar / 10)) {
                around(level, storm, this.to.subtract(Math.cos(yaw) * 60.0, 0.0, Math.sin(yaw) * 60.0), 24.0, 30.0, yaw + Mth.HALF_PI, 0);
            }
            if (this.k.reached(roars + this.roar * 2 / 5)) {
                around(level, storm, this.to, 88.0, 96.0, yaw + Mth.HALF_PI, 0);
            }
            if (this.k.reached(roars + this.roar * 4 / 5)) {
                around(level, storm, this.to, 60.0, 80.0, yaw + Mth.HALF_PI * 0.5, 3);
            }
        }
        if (t >= roars + this.roar) {
            this.k.endAction();
            serverPlace(t);
            settle();
            this.stormy = true;
            if (first) {
                this.villageIn = delay(level);
            } else {
                this.k.arriveAtVillage(level);
            }
        }
    }

    /** Two bolts of the storm, either side of {@code at}, so far off it. */
    private static void around(ServerLevel level, Storm storm, Vec3 at, double least, double most, double angle, int apart) {
        KingGhidorahStormController storms = KingGhidorahStormController.get(level);
        for (int i = 0; i < 2; i++) {
            double r = least + (most - least) * level.getRandom().nextDouble();
            double a = angle + Math.PI * i + (level.getRandom().nextDouble() - 0.5) * 0.4;
            storms.strikeAt(level, storm, at.x + Math.cos(a) * r, at.z + Math.sin(a) * r, level.getGameTime() + (long) apart * i);
        }
    }

    /** On his feet again: his own weight, and the ground, are his affair from here. */
    private void settle() {
        this.k.setFlying(false);
        this.k.setNoGravity(false);
        this.k.noPhysics = false;
        this.k.setDeltaMovement(Vec3.ZERO);
    }

    private void departTick(ServerLevel level, @Nullable Storm storm, int t) {
        if (storm == null || storm.isGoing() || combat(level)) {
            breakOff(level, this.k.whoToFight(level));
            return;
        }
        int off = (int) Math.round(this.wait * StormPlan.OFF_AT);
        serverPlace(t);
        if (this.k.reached(off - 4)) {
            this.k.sound(level, this.k.position().add(0.0, 30.0, 0.0), ModSounds.KING_GHIDORAH_WING_SPREAD.get(), 20.0F, 0.8F);
        }
        if (this.k.reached(off)) {
            this.k.setFlying(true);
            level.playSound(null, this.k.getX(), this.k.getY() + 30.0, this.k.getZ(), ModSounds.KING_GHIDORAH_FLYING.get(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 18.0F, 1.0F);
            this.k.sound(level, this.k.position(), ModSounds.GODZILLA_STOMP.get(), 14.0F, 0.8F);
            shove(level, this.from, 24.0, 1.1, 0.0F);
            ModNetwork.shake(level, this.from, 90.0, 1.1F, 1.2F);
        }
        if (t >= this.wait) {
            BlockPos village = storm.village != null ? storm.village : this.k.conquestVillage();
            if (village == null) {
                breakOff(level, null);
                return;
            }
            setOff(level, storm, village);
        }
    }

    private void travelTick(ServerLevel level, @Nullable Storm storm) {
        if (storm == null || storm.isGoing() || !Config.STORM_PERSISTENT.get() || !Config.STORM_VILLAGE_TRAVEL.get() || combat(level)) {
            breakOff(level, this.k.whoToFight(level));
            return;
        }
        long now = level.getGameTime();
        this.travelled++;
        // (from where he came up into it to its middle, over the first few seconds; a slow sway of his own)
        double left = this.offset == null ? 0.0 : 1.0 - StormPlan.smooth(this.travelled / 120.0);
        Vec3 p = new Vec3(storm.x + (left > 0.0 ? this.offset.x * left : 0.0), storm.base + LIES_AT, storm.z + (left > 0.0 ? this.offset.z * left : 0.0));
        this.k.setDeltaMovement(Vec3.ZERO);
        this.k.setPos(p);
        if (Math.hypot(storm.vx, storm.vz) > 0.05) {
            float yaw = Mth.approachDegrees(this.k.getYRot(), yawOf(new Vec3(storm.vx, 0.0, storm.vz)), 1.5F);
            face(yaw, yaw);
        }
        BlockPos village = storm.village;
        if (storm.trip == null) {
            if (village == null) {
                breakOff(level, null);
            } else {
                setOff(level, storm, village);      // (stopped, by a command: on again)
            }
        } else if (storm.hasArrived(now)) {
            if (village == null) {
                breakOff(level, null);
            } else {
                arrive(level, storm, village);
            }
        }
    }

    private void plungeTick(ServerLevel level, int t) {
        serverPlace(t);
        if (this.k.reached(6)) {
            this.k.sound(level, this.k.position(), ModSounds.KING_GHIDORAH_CLOUD_BURST.get(), 24.0F, 0.7F);
            this.k.sound(level, this.k.position(), ModSounds.KING_GHIDORAH_FLYING.get(), 18.0F, 1.1F);
        }
        if (this.k.reached(this.down)) {
            landing(level, 0.8F);
        }
        if (t >= this.down + this.rise) {
            this.k.endAction();
            settle();
        }
    }

    /** Whether there's something to fight that he breaks off a journey for. */
    private boolean combat(ServerLevel level) {
        if (!Config.STORM_TRAVEL_CANCELS.get()) {
            this.provoked = false;
            return false;
        }
        return this.provoked || this.k.tickCount % 10 == 0 && this.k.whoToFight(level) != null;
    }

    // ------------------------------------------------------------------ his landing

    /** Down he comes, all his weight: once. (The dust, the shockwave and the debris are each client's: client.StormKingEffects.) */
    private void landing(ServerLevel level, float hard) {
        this.k.setFlying(false);
        this.k.setNoGravity(true);
        this.k.stopFlyingSound(level);
        this.landings++;
        Vec3 at = this.to;
        this.k.sound(level, at, ModSounds.KING_GHIDORAH_HEAVY_LANDING.get(), 24.0F, 1.0F);
        double shake = Config.LANDING_SHAKE.get();
        if (shake > 0.0) {
            for (net.minecraft.server.level.ServerPlayer p : level.players()) {
                double d = p.position().distanceTo(at);
                if (d <= shake) {
                    ModNetwork.send(p, com.npjt25.godzillaminusone.network.CameraPacket.fromStorm(2.2F * hard * (float) (1.0 - 0.7 * d / shake), 1.8F));
                }
            }
        }
        double knock = Config.LANDING_KNOCKBACK.get();
        if (knock > 0.0) {
            shove(level, at, knock, 1.8 * hard, Config.STEP_DAMAGE.get().floatValue());
        }
        if (Config.LANDING_BREAKS.get() && this.k.digs() && this.k.breaksBlocks(level)) {
            double radius = Config.LANDING_BREAKS_RADIUS.get();
            // (at any height: it's not him walking, walkBreaksFromY isn't about this)
            Destruction.crater(level, this.k, at, radius, Math.max(1, (int) Math.round(radius * 0.28)), Integer.MIN_VALUE);
            Destruction.shockwave(level, this.k, at, 48.0);
            // (down in it with it, as it gives way under him: not standing on air till he's done)
            BlockPos.MutableBlockPos under = BlockPos.containing(at.x, at.y - 0.5, at.z).mutable();
            int sunk = 0;
            while (sunk < 8 && level.getBlockState(under).getCollisionShape(level, under).isEmpty() && level.getFluidState(under).isEmpty()) {
                under.move(0, -1, 0);
                sunk++;
            }
            if (sunk > 0 && sunk < 8) {
                this.to = new Vec3(at.x, at.y - sunk, at.z);
                this.k.setPos(this.to);
                send();
            }
        }
    }

    private int landings;

    /** How many times he's come down hard (game tests: once each). */
    public int landings() {
        return this.landings;
    }

    /** Everyone within {@code radius} thrown back off {@code at}, hardest nearest him; hurt by {@code damage}, less further off. */
    private void shove(ServerLevel level, Vec3 at, double radius, double hard, float damage) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 16.0, radius),
                e -> e != this.k && e.isAlive() && !e.isSpectator() && !(e instanceof GodzillaEntity) && !(e instanceof KingGhidorahEntity))) {
            Vec3 off = e.position().subtract(at).multiply(1.0, 0.0, 1.0);
            double d = off.length();
            if (d > radius) {
                continue;
            }
            double near = 1.0 - 0.75 * d / radius;
            if (damage > 0.0F) {
                e.hurt(ModDamageTypes.source(level, ModDamageTypes.STOMP, this.k), damage * (float) near);
            }
            double held = 1.0 - e.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
            if (held <= 0.0 || e.isPassenger()) {
                continue;
            }
            Vec3 out = d > 0.01 ? off.scale(1.0 / d) : new Vec3(1.0, 0.0, 0.0);
            e.setDeltaMovement(e.getDeltaMovement().add(out.x * hard * near * held, 0.55 * hard * near * held, out.z * hard * near * held));
            e.hurtMarked = true;
        }
    }

    /** Where the plan has him come down (the game tests, the harness). */
    public Vec3 landsAt() {
        return this.to;
    }

    public Vec3 comesFrom() {
        return this.from;
    }

    /** When, in ticks of it, he starts down; lands; starts to roar; and is done. */
    public int[] moments() {
        return new int[] {this.wait, this.wait + this.down, this.wait + this.down + this.rise, this.wait + this.down + this.rise + this.roar};
    }
}
