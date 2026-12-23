package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Godzilla Minus Zero after an Emily, from his lying in wait to his going under again: one of these for each such pair, on
 * the server, which has the whole say; clients are told what he's at, since when, how fast, and draw it
 * ({@link GodzillaMinusZeroEntity#chaseState}).
 * <ol>
 *   <li>An Emily parked on the sea with a player aboard, a Godzilla Minus Zero within a radar's reach of her with nothing
 *       else on: he's put, unseen, on the sea floor behind her ({@link #positioning}), and lies there as long as she does
 *       ({@link #waiting}), hidden from everything but radars. All leave her: he's himself again.</li>
 *   <li>Her pilot opens the throttle: he's after her ({@link #pursue}), by the times and speed worked out for it there and
 *       then ({@link EmilyChasePlan}), moved by this alone: no jumps, no waiting for her, the same speed whatever she does.
 *       A clean takeoff just gets away; any other is caught.</li>
 *   <li>His jaws against her parts, four times a tick as they close ({@link #bite}): if they have her, she's dragged down
 *       in them and wrecked.</li>
 * </ol>
 * It holds the chunks he's in loaded with tickets that run out by themselves in 3 seconds. None of it's saved: after a
 * restart he's himself, wherever he was.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class EmilyChaseController {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("godzillaminusone_emily_chase",
            Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final Map<ServerLevel, List<EmilyChaseController>> ALL = new HashMap<>();

    /** The least water there's to be all the way from him to her (blocks). */
    public static final int LEAST_DEPTH = 8;
    /** She's off, not bobbing or nudged: this fast (blocks a second), under her pilot's power. */
    static final double SETS_OFF = 0.2;
    /** Already going when he's found his place: up to this fast, he's after her all the same. */
    private static final double STILL_SETTING_OFF = 6.0;
    /** Where else he'll wait, further off or nearer than emilyChaseInitialDistance (blocks). */
    private static final int[] ELSEWHERE = {0, -10, 10, -20, 20, -30, 30, 45, -45, 60};
    /** He has her this long (ticks) before she breaks up in his jaws. */
    private static final int HELD_TICKS = 28;
    /** He gives up on her this long after his bite was due. */
    private static final int GIVES_UP = 2400;

    private final ServerLevel level;
    private final GodzillaMinusZeroEntity zero;
    private final EmilyEntity plane;
    private final double scale;
    private final boolean forced;

    private EmilyChaseState state = EmilyChaseState.AMBUSH_POSITIONING;
    /** Ticks into {@link #state}, and into the whole chase. */
    private int in;
    private int elapsed;
    /** The water's surface, and where his model's origin is on it. */
    private double surface;
    private Vec3 at = Vec3.ZERO;
    private float yaw;
    private double speed;
    private double aim;
    private EmilyChasePlan plan;
    @Nullable
    private CompletableFuture<EmilyChasePlan> planned;
    private double plannedFor = Double.NaN;
    private boolean passing;
    private EmilyChasePose.Pose posed;
    /** What he was at before this. */
    @Nullable
    private EmilyChasePose.Before before;
    /** Where her parts were a tick ago. */
    private List<AABB> partsWere = List.of();
    /** Where on her he has her. */
    private Vec3 heldBy = Vec3.ZERO;
    private double heldOpen;
    private boolean wrecked;
    private boolean over;

    private final List<EmilyChasePlan.Row> rows = new ArrayList<>();
    private double clearance = Double.MAX_VALUE;
    private int took = -1;
    private String result = "not begun";
    private Vec3 start = Vec3.ZERO;
    private Vec3 along = Vec3.ZERO;

    private EmilyChaseController(ServerLevel level, GodzillaMinusZeroEntity zero, EmilyEntity plane, boolean forced) {
        this.level = level;
        this.zero = zero;
        this.plane = plane;
        this.scale = zero.bodyScale();
        this.forced = forced;
        this.yaw = plane.getYRot();
        this.posed = EmilyChasePose.get().pose(EmilyChaseState.AMBUSH_WAITING, 0.0);
    }

    // ------------------------------------------------------------------ who, when

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        List<EmilyChaseController> list = ALL.get(level);
        if (list == null) {
            return;
        }
        for (EmilyChaseController chase : List.copyOf(list)) {
            chase.tick();
        }
        list.removeIf(c -> c.over);
        if (list.isEmpty()) {
            ALL.remove(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ALL.clear();
    }

    /** An Emily, every few ticks: parked on the sea with a player aboard, she has the nearest idle Minus Zero in range after her. */
    static void watch(ServerLevel level, EmilyEntity plane) {
        if (!Config.EMILY_CHASE_ENABLE.get() || plane.chase() != null || !plane.isCrewed() || !plane.isParked()) {
            return;
        }
        double range = Config.EMILY_CHASE_REQUIRES_RADAR.get() ? Config.RADAR_MAX_DISTANCE.get() : Double.MAX_VALUE;
        GodzillaMinusZeroEntity best = null;
        double nearest = range;
        for (LivingEntity m : KaijuEncounterManager.monsters(level)) {
            double d = m.position().distanceTo(plane.position());
            if (m instanceof GodzillaMinusZeroEntity zero && d <= nearest && zero.canChase()) {
                best = zero;
                nearest = d;
            }
        }
        if (best != null) {
            begin(level, best, plane, false);
        }
    }

    /** {@code zero} after {@code plane}, from the start: finding his place. ({@code forced}: the developers' command.) */
    public static EmilyChaseController begin(ServerLevel level, GodzillaMinusZeroEntity zero, EmilyEntity plane, boolean forced) {
        EmilyChaseController chase = new EmilyChaseController(level, zero, plane, forced);
        ALL.computeIfAbsent(level, l -> new ArrayList<>()).add(chase);
        plane.setChase(chase);
        zero.setChase(chase);
        return chase;
    }

    public EmilyChaseState state() {
        return this.state;
    }

    public int elapsed() {
        return this.elapsed;
    }

    public GodzillaMinusZeroEntity zero() {
        return this.zero;
    }

    public EmilyEntity plane() {
        return this.plane;
    }

    @Nullable
    public EmilyChasePlan plan() {
        return this.plan;
    }

    /** Blocks a second. */
    public double speed() {
        return this.speed * 20.0;
    }

    /** How near his jaws came to her while they could close on her; 0 or less, they had her. */
    public double clearance() {
        return this.clearance;
    }

    public boolean isOver() {
        return this.over;
    }

    // ------------------------------------------------------------------ each tick

    private void tick() {
        if (this.over) {
            return;
        }
        if (this.zero.isRemoved() || !this.zero.isAlive() || !this.zero.isActive() || this.zero.level() != this.level) {
            finish("he was gone, or brought down");
            return;
        }
        if (this.state == EmilyChaseState.AMBUSH_POSITIONING) {
            positioning();
        } else if (this.state == EmilyChaseState.AMBUSH_WAITING) {
            waiting();
        } else {
            pursue();
        }
    }

    private boolean planeThere() {
        return !this.plane.isRemoved() && this.plane.level() == this.level;
    }

    /** Looking for his place, his own self till he has it and nobody's watching him. */
    private void positioning() {
        this.in++;
        if (!planeThere() || !this.plane.isCrewed() || !this.plane.flight().isOnWater()
                || this.plane.getCurrentSpeed() > STILL_SETTING_OFF || !this.forced && !this.zero.fitToChase()) {
            finish("she wasn't there for him to lie in wait for, or he'd something else on");
            return;
        }
        if (!this.zero.fitToChase()) {
            return;             // (told to by the developers' command: once he's done with what he's at)
        }
        this.surface = this.plane.waterline();
        this.yaw = this.plane.getYRot();
        if (this.in % 20 == 1) {
            hold(true);
        }
        if (this.in % 4 != 0) {
            return;
        }
        Vec3 spot = spot(this.in < 100);
        if (spot == null) {
            if (this.in > 240) {
                this.plane.leaveAlone(200);
                finish("no water behind her for him to wait in");
            }
            return;
        }
        if (!this.forced && watched()) {
            return;
        }
        this.zero.readyForChase();
        go(EmilyChaseState.AMBUSH_WAITING);
        show(80);
        lieAt(spot);
        planAhead();
    }

    /** On the sea floor behind her till she's off. She may lie there as long as she likes; he goes round behind her as she swings. */
    private void waiting() {
        this.in++;
        if (this.in % 20 == 1) {
            hold(false);
        }
        if (!planeThere() || !this.plane.isCrewed()) {
            finish("they left her");
            return;
        }
        if (this.plane.flight().isPowered() && this.plane.flight().isOnWater() && this.plane.getCurrentSpeed() >= SETS_OFF) {
            activate();
            return;
        }
        if (!this.plane.flight().isOnWater()) {
            finish("she left the water");
            return;
        }
        this.surface = this.plane.waterline();
        if (this.in % 10 == 0) {
            Vec3 ideal = behind(gapNow());
            float turned = Mth.wrapDegrees(this.plane.getYRot() - this.yaw);
            if (Math.abs(turned) > 1.0F || ideal.subtract(this.at).horizontalDistance() > 1.5) {
                float was = this.yaw;
                this.yaw = this.plane.getYRot();
                Vec3 spot = spot(false);
                if (spot != null) {
                    lieAt(spot);
                    planAhead();
                } else {
                    this.yaw = was;
                    if (Math.abs(turned) > 30.0F) {
                        finish("she'd swung round, with no water behind her any more");
                        return;
                    }
                }
            }
        }
        place();
    }

    /** She's off. */
    private void activate() {
        double gap = gapNow();
        EmilyChasePlan ready = this.planned != null && Math.abs(this.plannedFor - gap) < 1.0
                && this.plane.getCurrentSpeed() < SETS_OFF * 3.0 ? this.planned.join() : null;
        this.plan = ready != null ? ready : solve(this.plane.flight().copy(), gap);
        this.planned = null;
        this.plane.labour(this.plan);
        this.plane.leaveAlone(0);
        this.start = this.plane.getTailPosition();
        this.along = Vec3.directionFromRotation(0.0F, this.yaw);
        this.result = "under way";
        this.elapsed = 0;
        GodzillaMinusOne.LOGGER.debug("Emily chase: she's off, {} blocks ahead of him; {} blocks/s", gap, this.plan.speed * 20.0);
        go(EmilyChaseState.UNDERWATER_APPROACH);
        show(this.plan.timeline.ticks(this.state));
        cues();
    }

    /** What's worked out while he waits, off the server's own thread, so it's ready when she goes. */
    private void planAhead() {
        double gap = gapNow();
        if (Math.abs(this.plannedFor - gap) < 0.5) {
            return;
        }
        EmilyFlight her = this.plane.flight().copy();
        her.speed = SETS_OFF;
        this.plannedFor = gap;
        EmilyChasePlan.Timeline times = times();
        EmilyFlight.Settings hers = hers(times);
        double clear = Config.EMILY_CHASE_CLEARANCE.get();
        double times1 = Config.EMILY_CHASE_SPEED.get();
        this.planned = CompletableFuture.supplyAsync(() -> EmilyChasePlan.solve(her, hers, times, gap, this.scale, clear, times1), Util.backgroundExecutor());
    }

    private EmilyChasePlan solve(EmilyFlight her, double gap) {
        EmilyChasePlan.Timeline times = times();
        return EmilyChasePlan.solve(her, hers(times), times, gap, this.scale, Config.EMILY_CHASE_CLEARANCE.get(), Config.EMILY_CHASE_SPEED.get());
    }

    /** The config's times, in order. */
    public static EmilyChasePlan.Timeline times() {
        return EmilyChasePlan.Timeline.checked(Config.EMILY_CHASE_REVEAL.get(), Config.EMILY_CHASE_BREACH.get(), Config.EMILY_CHASE_DIVE.get(),
                Config.EMILY_CHASE_ACCELERATION.get(), Config.EMILY_CHASE_TOP_SPEED.get(), Config.EMILY_CHASE_BITE_PREPARE.get(),
                Config.EMILY_CHASE_BITE.get(), Config.EMILY_CHASE_RECOVERY.get(), Config.EMILY_CHASE_DURATION.get());
    }

    /** Her figures with him after her: off the water in emilyChaseTakeoffSeconds (3 s before his bite at the latest, or she'd have no chance). */
    public static EmilyFlight.Settings hers(EmilyChasePlan.Timeline times) {
        double seconds = Math.min(Config.EMILY_CHASE_TAKEOFF.get(), Math.max(1.0, times.bite() / 20.0 - 3.0));
        return EmilyChasePlan.laboured(EmilyEntity.settings(), seconds);
    }

    // ------------------------------------------------------------------ after her

    private void pursue() {
        this.elapsed++;
        this.in++;
        if (this.elapsed % 10 == 1) {
            hold(false);
        }
        boolean there = planeThere();
        if (!there && this.state.chasing()) {
            this.result = this.took >= 0 ? this.result : "she was gone before he had her";
            go(EmilyChaseState.SUBMERGE);
        }
        int lasts = this.plan.timeline.ticks(this.state);
        if (this.state == EmilyChaseState.HIGH_SPEED_PURSUIT) {
            // (his bite's due: at her if she's in the air, his last chance; on the water still, he goes on till he has her)
            boolean due = this.in >= lasts && !this.plane.flight().isOnWater();
            if (due) {
                go(EmilyChaseState.BITE_PREPARATION);
            } else if (this.elapsed > this.plan.timeline.end() + GIVES_UP) {
                this.result = "he gave her up";
                go(EmilyChaseState.SUBMERGE);
            }
        } else if (this.in >= lasts) {
            EmilyChaseState next = EmilyChasePlan.next(this.state);
            if (next == EmilyChaseState.COOLDOWN) {
                finish(null);
                return;
            }
            go(next);
        }
        if (this.state.chasing() && landAhead()) {
            this.result = "land in his way";
            go(EmilyChaseState.SUBMERGE);
        }

        if (this.wrecked || this.state != EmilyChaseState.SUCCESSFUL_BITE) {
            this.heldOpen = this.heldOpen < 1.0 ? 0.0 : this.heldOpen * 0.6;       // (his jaws shut on what's left)
        }
        double aimed = this.aim;
        Vec3 was = this.at;
        float turnedFrom = this.yaw;
        if (there && this.state.chasing()) {
            steer();
        }
        this.speed = this.plan.speed * EmilyChasePlan.factor(this.state, this.in / (double) this.plan.timeline.ticks(this.state));
        double target = 0.0;
        if (there && EmilyChasePlan.aiming(this.state)) {
            target = this.plan.aim(this.plane.getTailPosition().y - this.surface
                    + this.plane.flight().vy * this.plan.ticksToBite(this.state, this.in));
        } else if (this.state == EmilyChaseState.SUCCESSFUL_BITE) {
            target = this.aim;
        }
        this.aim = EmilyFlight.approach(this.aim, target, EmilyChasePlan.AIMING);
        this.posed = pose(this.in);
        Vec3 way = Vec3.directionFromRotation(0.0F, this.yaw).scale(this.speed);
        this.at = new Vec3(this.at.x + way.x, this.surface + this.posed.rise + this.aim, this.at.z + way.z);
        place();
        show(this.plan.timeline.ticks(this.state));
        cues();

        if (there && !this.wrecked && this.state.ordinal() >= EmilyChaseState.BITE_PREPARATION.ordinal()) {
            List<AABB> now = this.plane.boxes();
            if (this.state == EmilyChaseState.SUCCESSFUL_BITE) {
                drag();
            } else if (this.plan.biting(this.state, this.in)) {
                bite(was, turnedFrom, aimed, now);
            }
            this.partsWere = now;
        }
        if (there) {
            write();
        }
        if (there && (this.state == EmilyChaseState.SWIM_ACCELERATION || this.state == EmilyChaseState.HIGH_SPEED_PURSUIT)) {
            Vec3 off = this.plane.getTailPosition().subtract(this.at);
            Vec3 ahead = Vec3.directionFromRotation(0.0F, this.yaw);
            double aside = Math.abs(off.x * ahead.z - off.z * ahead.x);
            double gap = off.x * ahead.x + off.z * ahead.z - this.plan.swims;
            Vec3 hers = this.plane.getAircraftVelocity();
            double closing = this.speed - (hers.x * ahead.x + hers.z * ahead.z);
            boolean caughtUp = this.plan.caughtUp(gap, closing);
            if (caughtUp && gap > -20.0 && aside < 8.0 && !this.passing) {
                go(EmilyChaseState.BITE_PREPARATION);
                show(this.plan.timeline.ticks(this.state));
            } else if (gap < -12.0) {
                this.passing = true;        // (past her, and she wasn't in line: on, and round again)
            }
            if (this.passing && off.horizontalDistance() > 130.0) {
                this.passing = false;
            }
        }
    }

    /** His head round to her, and the rest of him after it: no faster than so big a thing can turn. */
    private void steer() {
        if (this.passing) {
            return;
        }
        Vec3 to = this.plane.position().subtract(this.at);
        if (to.horizontalDistanceSqr() < 100.0) {
            return;
        }
        float off = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - this.yaw);
        float most = switch (this.state) {
            case UNDERWATER_APPROACH, DORSAL_REVEAL -> 0.6F;
            case SURFACE_BREACH, FORWARD_DIVE -> 0.35F;
            case HIGH_SPEED_PURSUIT -> Math.abs(off) > 12.0F ? 2.2F : 1.0F;
            default -> 1.0F;
        };
        // (into it and out of it gently)
        this.yaw = Mth.wrapDegrees(this.yaw + Mth.clamp(off * 0.25F, -most, most));
    }

    private EmilyChasePose.Pose pose(double ticks) {
        EmilyChasePose.Pose pose = EmilyChasePose.get().posed(this.state, ticks, lasts(), this.before);
        return this.heldOpen > 0.0 ? pose.jawsHeld(this.heldOpen) : pose;
    }

    private int lasts() {
        return this.plan == null ? 80 : this.plan.timeline.ticks(this.state);
    }

    private void show(int ticks) {
        this.zero.showChase(this.state, this.in, ticks, this.before, this.heldOpen);
    }

    private void go(EmilyChaseState to) {
        this.before = this.state.engaged() ? EmilyChasePose.Before.leaving(this.state, this.in, lasts(), to) : null;
        this.state = to;
        this.in = 0;
        GodzillaMinusOne.LOGGER.debug("Emily chase: {} at tick {}", to, this.elapsed);
    }

    // ------------------------------------------------------------------ his jaws

    /** Whether they've closed on any of her, looked at four times between the last tick and this. */
    private void bite(Vec3 was, float wasYaw, double wasAim, List<AABB> now) {
        List<AABB> then = this.partsWere.size() == now.size() ? this.partsWere : now;
        for (int i = 1; i <= 4; i++) {
            double k = i / 4.0;
            double when = this.in - 1.0 + k;
            EmilyChasePose.Pose pose = i == 4 ? this.posed : pose(when);
            Vec3 origin = new Vec3(Mth.lerp(k, was.x, this.at.x), this.surface + pose.rise + Mth.lerp(k, wasAim, this.aim), Mth.lerp(k, was.z, this.at.z));
            List<AABB> boxes = new ArrayList<>(now.size());
            for (int b = 0; b < now.size(); b++) {
                AABB p = then.get(b);
                AABB q = now.get(b);
                boxes.add(new AABB(Mth.lerp(k, p.minX, q.minX), Mth.lerp(k, p.minY, q.minY), Mth.lerp(k, p.minZ, q.minZ),
                        Mth.lerp(k, p.maxX, q.maxX), Mth.lerp(k, p.maxY, q.maxY), Mth.lerp(k, p.maxZ, q.maxZ)));
            }
            double near = EmilyChasePlan.reach(pose, origin, Mth.rotLerp((float) k, wasYaw, this.yaw), this.scale, boxes);
            this.clearance = Math.min(this.clearance, near);
            if (near <= 0.0) {
                caught();
                return;
            }
        }
    }

    /** He has her. */
    private void caught() {
        this.took = this.elapsed;
        this.result = String.format(java.util.Locale.ROOT, "caught at tick %d (%.2f s)", this.took, this.took / 20.0);
        this.heldBy = this.plane.on(EmilyChasePlan.grip(this.posed, this.at, this.yaw, this.scale));
        this.heldOpen = Mth.clamp(this.posed.jaws(), 20.0, 44.0);
        this.plane.seize();
        sound(ModSounds.GODZILLA_BITE.get(), "snout", 12.0F, 0.8F);
        shake("snout", 140.0, 1.4F, 0.8F);
        go(EmilyChaseState.SUCCESSFUL_BITE);
        show(this.plan.timeline.ticks(this.state));
    }

    /** Back and down with him, in his jaws; then she breaks up in them. */
    private void drag() {
        // (shaken in his teeth, her nose going up as her tail's dragged under)
        this.plane.dragged(EmilyChasePlan.grip(this.posed, this.at, this.yaw, this.scale), this.heldBy, this.speed * 20.0, 28.0, 9.0 * Math.sin(this.in * 0.5));
        if (this.in >= HELD_TICKS) {
            this.wrecked = true;
            this.plane.bitten(this.zero, this.surface, Config.EMILY_CHASE_DESTROYS.get(), Config.EMILY_CHASE_LETHAL.get());
        }
    }

    // ------------------------------------------------------------------ where he is

    /** How far his snout is from her tail, on the level, along the way he's facing. */
    private double gapNow() {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, this.yaw);
        Vec3 off = this.plane.getTailPosition().subtract(this.at);
        return off.x * ahead.x + off.z * ahead.z - this.posed.at("snout", this.scale).z;
    }

    public double gap() {
        return gapNow();
    }

    /** His snout and any other place on him, in the world, this tick. */
    public Vec3 point(String name) {
        return EmilyChasePose.world(this.at, this.yaw, this.posed.at(name, this.scale));
    }

    /** Where his model's origin is with his snout {@code gap} behind her tail, as he lies in wait. */
    private Vec3 behind(double gap) {
        EmilyChasePose.Pose lying = EmilyChasePose.get().pose(EmilyChaseState.AMBUSH_WAITING, 0.0);
        Vec3 tail = this.plane.getTailPosition();
        Vec3 back = Vec3.directionFromRotation(0.0F, this.yaw).scale(-(gap + lying.at("snout", this.scale).z));
        return new Vec3(tail.x + back.x, this.surface + lying.rise, tail.z + back.z);
    }

    /**
     * Somewhere to wait: water at least {@link #LEAST_DEPTH} deep there, round him, and all the way to her; as near
     * emilyChaseInitialDistance as there is. Null: nowhere (or, {@code patient}, some of it isn't loaded yet).
     */
    @Nullable
    private Vec3 spot(boolean patient) {
        double wanted = Config.EMILY_CHASE_DISTANCE.get();
        Vec3 ahead = Vec3.directionFromRotation(0.0F, this.yaw);
        Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x);
        for (int more : ELSEWHERE) {
            double gap = wanted + more;
            if (gap < 50.0) {
                continue;
            }
            Vec3 spot = behind(gap);
            double far = this.plane.position().subtract(spot).horizontalDistance();
            boolean good = true;
            boolean loaded = true;
            for (double d = -8.0; good && d <= far; d += 8.0) {
                Vec3 p = spot.add(ahead.scale(d));
                for (double s : d < 60.0 ? new double[] {0.0, -9.0, 9.0} : new double[] {0.0}) {
                    Vec3 q = p.add(side.scale(s));
                    if (!this.level.hasChunkAt(BlockPos.containing(q))) {
                        loaded = false;
                        good = false;
                        break;
                    }
                    if (depth(q.x, q.z, LEAST_DEPTH) < LEAST_DEPTH) {
                        good = false;
                        break;
                    }
                }
            }
            if (good && this.level.isPositionEntityTicking(BlockPos.containing(spot))) {
                return spot;
            }
            if (patient && (!loaded || good)) {
                return null;
            }
        }
        return null;
    }

    /** How deep the water is at (x, z), looking no deeper than {@code enough}; 0: none at its surface. */
    private int depth(double x, double z, int enough) {
        BlockPos.MutableBlockPos p = BlockPos.containing(x, this.surface - 0.5, z).mutable();
        int depth = 0;
        while (depth < enough && this.level.getFluidState(p).is(FluidTags.WATER)) {
            depth++;
            p.move(0, -1, 0);
        }
        return depth;
    }

    /** The shore (or an island, or ice) coming up in front of him: he doesn't go on through it. */
    private boolean landAhead() {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, this.yaw);
        for (double d : new double[] {20.0, 45.0, 62.0}) {
            Vec3 p = this.at.add(ahead.scale(d));
            if (this.level.hasChunkAt(BlockPos.containing(p)) && depth(p.x, p.z, 4) < 4) {
                return true;
            }
        }
        return false;
    }

    private void lieAt(Vec3 spot) {
        this.at = spot;
        this.speed = 0.0;
        this.posed = EmilyChasePose.get().pose(EmilyChaseState.AMBUSH_WAITING, 0.0);
        place();
    }

    /**
     * He himself where his model is; but never down in the sea bed: in water shallower than he is he's kept on it, and
     * drawn lower than he stands (GodzillaMinusZeroEntity.chaseOrigin).
     */
    private void place() {
        double y = this.at.y;
        double bed = this.surface - depth(this.at.x, this.at.z, 60) + 0.5;
        this.zero.placeInChase(new Vec3(this.at.x, Math.max(y, bed), this.at.z), this.yaw, this.speed, this.surface, this.aim);
    }

    /** Keeps the world loaded about him and before him (and, {@code all}, all the way to her) for the next 3 seconds. */
    private void hold(boolean all) {
        Vec3 ahead = Vec3.directionFromRotation(0.0F, this.yaw);
        if (!all) {
            ticket(this.at, 4);
            ticket(this.at.add(ahead.scale(56.0)), 3);
            return;
        }
        Vec3 spot = behind(Config.EMILY_CHASE_DISTANCE.get());
        double far = this.plane.position().subtract(spot).horizontalDistance();
        ticket(spot, 6);
        for (double d = 64.0; d < far; d += 48.0) {
            ticket(spot.add(ahead.scale(d)), 3);
        }
    }

    private void ticket(Vec3 at, int radius) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
        this.level.getChunkSource().addRegionTicket(TICKET, chunk, radius, chunk);
    }

    /** Whether anyone could see him where he is now (he's about to be gone from there). */
    private boolean watched() {
        double view = this.level.getServer().getPlayerList().getViewDistance() * 16.0 + 32.0;
        double h = this.zero.getBbHeight();
        for (ServerPlayer player : this.level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            Vec3 eye = player.getEyePosition();
            for (double up : new double[] {0.9, 0.5}) {
                Vec3 to = this.zero.position().add(0.0, h * up, 0.0);
                Vec3 off = to.subtract(eye);
                double d = off.length();
                if (d > view || d > 24.0 && off.normalize().dot(player.getViewVector(1.0F)) < 0.3) {
                    continue;
                }
                if (this.zero.isInWater() && d > 40.0 && this.surface - to.y > 6.0 && this.zero.getY() + h < this.surface - 4.0) {
                    continue;       // (well under: not to be made out from up here)
                }
                if (this.level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ what's heard and felt

    /** Whether this is the tick {@code part} of the way through {@code of}. */
    private boolean now(EmilyChaseState of, double part) {
        return this.state == of && this.in == (int) Math.round(this.plan.timeline.ticks(of) * part);
    }

    /**
     * By his clips: the sounds as what makes them happens, and what's felt of it aboard. (The water: client.EmilyChaseEffects.)
     * How loud: a sound is heard to 16 times that many blocks, fading evenly; he's some 190 behind her pilot as it begins.
     */
    private void cues() {
        if (this.state == EmilyChaseState.UNDERWATER_APPROACH && this.in % 55 == 0) {
            sound(ModSounds.EMILY_CHASE_RUMBLE.get(), "chest", 17.0F, 0.95F + 0.1F * this.level.random.nextFloat());
        }
        if (now(EmilyChaseState.DORSAL_REVEAL, 0.0)) {
            sound(ModSounds.EMILY_CHASE_SURFACE.get(), "fin_1", 18.0F, 1.0F);
        }
        if (now(EmilyChaseState.SURFACE_BREACH, 0.0)) {
            sound(ModSounds.EMILY_CHASE_BREACH.get(), "crown", 24.0F, 1.0F);
            shake("crown", 220.0, 1.1F, 1.4F);
        }
        if (now(EmilyChaseState.SURFACE_BREACH, 0.35)) {
            sound(ModSounds.EMILY_CHASE_CASCADE.get(), "chest", 19.0F, 1.0F);
        }
        if (now(EmilyChaseState.FORWARD_DIVE, 0.44)) {
            sound(ModSounds.EMILY_CHASE_CHEST.get(), "chest", 24.0F, 1.0F);
            shake("chest", 220.0, 1.6F, 1.2F);
        }
        boolean swimming = this.state == EmilyChaseState.SWIM_ACCELERATION || this.state == EmilyChaseState.HIGH_SPEED_PURSUIT
                || this.state == EmilyChaseState.BITE_PREPARATION;
        if (swimming && this.elapsed % 32 == 0) {
            sound(ModSounds.EMILY_CHASE_SWIM.get(), "neck", (float) (8.0 + 5.0 * this.speed / this.plan.speed), 0.95F + 0.1F * this.level.random.nextFloat());
            if (gapNow() < 60.0) {
                shake("neck", 90.0, 0.25F, 1.2F);
            }
        }
        if (now(EmilyChaseState.UPWARD_LUNGE, 0.0)) {
            sound(ModSounds.EMILY_CHASE_LUNGE.get(), "snout", 13.0F, 1.0F);
        }
        if (now(EmilyChaseState.BITE_CLOSURE, 0.5)) {
            sound(ModSounds.EMILY_CHASE_SNAP.get(), "snout", 14.0F, 1.0F);
            shake("snout", 120.0, 1.2F, 0.5F);
        }
        if (now(EmilyChaseState.MISSED_BITE_RECOVERY, 0.22) || now(EmilyChaseState.SUCCESSFUL_BITE, 0.22)) {
            sound(ModSounds.EMILY_CHASE_RECOVERY.get(), "throat", 13.0F, 1.0F);
            shake("throat", 160.0, 1.0F, 0.8F);
        }
    }

    private void sound(SoundEvent sound, String from, float volume, float pitch) {
        Vec3 p = point(from);
        this.level.playSound(null, p.x, Math.max(p.y, this.surface - 2.0), p.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private void shake(String from, double radius, float intensity, float seconds) {
        if (Config.EMILY_CHASE_SHAKE.get()) {
            ModNetwork.shake(this.level, point(from), radius, intensity, seconds);
        }
    }

    // ------------------------------------------------------------------ over

    /** He's himself again, seen and solid, wherever he is; she flies as she always does. */
    void finish(@Nullable String why) {
        if (this.over) {
            return;
        }
        this.over = true;
        boolean chased = this.elapsed > 0;
        if (!chased || "under way".equals(this.result)) {
            // (caught, or given up on, that's how it ended whatever came after)
            this.result = why != null ? why : this.clearance == Double.MAX_VALUE ? "over before he'd a chance at her"
                    : String.format(java.util.Locale.ROOT, "away, %.2f blocks from his jaws", this.clearance);
        }
        if (!this.plane.isRemoved()) {
            this.plane.setChase(null);
        }
        this.zero.endChase(chased ? (int) (Config.EMILY_CHASE_COOLDOWN.get() * 20.0) : 0);
        if (chased) {
            LAST.put(this.level, this);
            GodzillaMinusOne.LOGGER.info("Emily chase over after {} ticks: {}", this.elapsed, this.result);
        }
    }

    /** Broken off by the developers' command (or a test). */
    public void stop() {
        finish("broken off");
    }

    /** The last chase there was in each world, for the developers' report. */
    private static final Map<ServerLevel, EmilyChaseController> LAST = new java.util.WeakHashMap<>();

    @Nullable
    public static EmilyChaseController last(ServerLevel level) {
        List<EmilyChaseController> now = ALL.get(level);
        return now != null && !now.isEmpty() ? now.get(0) : LAST.get(level);
    }

    private void write() {
        Vec3 snout = point("snout").subtract(this.start);
        Vec3 tail = this.plane.getTailPosition().subtract(this.start);
        this.rows.add(new EmilyChasePlan.Row(this.elapsed, this.state, this.plane.getCurrentSpeed(), this.speed * 20.0,
                this.plane.getY() + EmilyEntity.DRAFT - this.surface, snout.x * this.along.x + snout.z * this.along.z,
                point("snout").y - this.surface, tail.x * this.along.x + tail.z * this.along.z,
                this.plane.getTailPosition().y - this.surface, gapNow()));
    }

    public List<EmilyChasePlan.Row> rows() {
        return this.rows;
    }

    public String result() {
        return this.result;
    }

    public int caughtAt() {
        return this.took;
    }

    /** What happened, a line every {@code every} ticks. */
    public String report(int every) {
        if (this.plan == null) {
            return this.state + ": " + this.result;
        }
        int off = -1;
        for (EmilyChasePlan.Row row : this.rows) {
            if (row.altitude() > 1.0) {
                off = row.tick();
                break;
            }
        }
        return this.plan.report(new EmilyChasePlan.Run(this.rows, this.took, this.clearance, off), every) + "\n" + this.state + ": " + this.result;
    }
}
