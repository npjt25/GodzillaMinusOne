package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.RivalSceneScript.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The scenes Godzilla Minus Zero and King Ghidorah have together ({@link RivalSceneScript}), one of these to each while it's
 * on, the server's: GodzillaGhidorahFirstContact, the first time the two of them meet, and KingGhidorahRoundOneFinisher, when
 * King Ghidorah has him down to his last tenth. It gets them ready (their fight held back; King Ghidorah flown to where he's to
 * stand and Godzilla turned to him, for the first), gives both the same {@link RivalScene} at the same tick, sees to what comes
 * of it, and lets them go. Whatever breaks it off, neither's left held.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class RivalSceneController {
    private static final Map<ServerLevel, List<RivalSceneController>> ALL = new HashMap<>();
    /** (The game tests' server, and the picture-taking one, have other things of theirs to look at: there, only a Godzilla tagged with this.) */
    public static final String WANTED = "gmo_rival_scenes";
    private static final boolean PICTURES = Boolean.getBoolean("godzillaminusone.shots");

    /** Getting ready for the first takes no longer than this (ticks): else it's off. */
    private static final int READY_WITHIN = 30 * 20;
    /** Ghidorah gets this long to be free to finish him off; else they fight on. */
    private static final int DUE_WITHIN = 10 * 20;
    /** The first's distances: near enough to {@code preferred_separation}, he needn't fly. */
    private static final double NEAREST = 95.0;
    private static final double FURTHEST = 160.0;
    /** King Ghidorah has to be this near to go for him (round one). */
    private static final double SHOVES_FROM = 72.0;
    /** How uneven the ground they need may be (blocks between its highest and its lowest). */
    private static final int UNEVEN = 14;

    private final ServerLevel level;
    private final Kind kind;
    private final GodzillaMinusZeroEntity zero;
    private final KingGhidorahEntity king;
    private final boolean told;
    private int waited;
    private boolean flown;
    @Nullable
    private RivalScene scene;
    private double n;
    private double before = -1.0;
    private boolean over;
    private String why = "";
    private final List<ServerPlayer> watchers = new ArrayList<>();

    private RivalSceneController(ServerLevel level, Kind kind, GodzillaMinusZeroEntity zero, KingGhidorahEntity king, boolean told) {
        this.level = level;
        this.kind = kind;
        this.zero = zero;
        this.king = king;
        this.told = told;
    }

    // ------------------------------------------------------------------ which, when

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        List<RivalSceneController> list = ALL.get(level);
        if (list == null) {
            return;
        }
        for (RivalSceneController one : List.copyOf(list)) {
            if (!one.over) {
                one.tick();
            }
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

    /** The one {@code who} is in, or being got ready for; null: none. */
    @Nullable
    public static RivalSceneController of(net.minecraft.world.entity.Entity who) {
        if (who.level() instanceof ServerLevel level) {
            for (RivalSceneController one : ALL.getOrDefault(level, List.of())) {
                if (!one.over && (one.zero == who || one.king == who)) {
                    return one;
                }
            }
        }
        return null;
    }

    private static boolean wanted(GodzillaMinusZeroEntity zero) {
        return zero.getTags().contains(WANTED) || !PICTURES && !(zero.getServer() instanceof GameTestServer);
    }

    private static boolean done(Kind kind, GodzillaMinusZeroEntity zero, KingGhidorahEntity king) {
        return RivalSceneData.get(zero.getServer()).done(kind, zero.getUUID(), king.getUUID());
    }

    /** Every so often, a Minus Zero up and about: whoever he's to meet, met. */
    static void lookOut(ServerLevel level, GodzillaMinusZeroEntity zero) {
        if (!Config.FIRST_CONTACT.get() || !wanted(zero) || of(zero) != null || !zero.freeForScene()) {
            return;
        }
        double range = Config.FIRST_CONTACT_RANGE.get();
        KingGhidorahEntity nearest = null;
        for (KingGhidorahEntity king : level.getEntitiesOfClass(KingGhidorahEntity.class, zero.getBoundingBox().inflate(range), k -> k.distanceTo(zero) <= range)) {
            if (nearest == null || king.distanceToSqr(zero) < nearest.distanceToSqr(zero)) {
                nearest = king;
            }
        }
        if (nearest != null) {
            meet(level, zero, nearest);
        }
    }

    /** {@code zero} has seen {@code king}. True: it's their first meeting, and it's theirs from here; false: they do as they'd do without. */
    static boolean meet(ServerLevel level, GodzillaMinusZeroEntity zero, KingGhidorahEntity king) {
        if (!Config.FIRST_CONTACT.get() || !wanted(zero) || of(king) != null || !zero.freeForScene() || !king.freeForScene()
                || zero.breathedAt(king) || zero.sceneOff() || done(Kind.FIRST_CONTACT, zero, king) || level.dimensionType().hasCeiling()
                || zero.distanceTo(king) > Config.FIRST_CONTACT_RANGE.get()) {
            return false;
        }
        return begin(level, Kind.FIRST_CONTACT, zero, king, false);
    }

    /** The King Ghidorah who's to finish {@code zero} off at the end of this round, he fighting him now; null: nobody is. */
    @Nullable
    static KingGhidorahEntity finisher(GodzillaMinusZeroEntity zero) {
        RivalSceneController now = of(zero);
        if (now != null) {
            return now.kind == Kind.ROUND_ONE ? now.king : null;
        }
        if (!(zero.level() instanceof ServerLevel level) || !Config.ROUND_ONE.get() || !wanted(zero) || zero.ghidorahDowns() > 0 || zero.sceneOff() || !zero.isActive() || zero.isNoAi()) {
            return null;
        }
        if (!(Rivals.nearest(level, zero) instanceof KingGhidorahEntity king) || king instanceof GGhidorahEntity || king.isNoAi() || king.isTransformingToG() || of(king) != null
                || zero.getTarget() != king && king.getTarget() != zero || Config.ROUND_ONE_ONCE.get() && done(Kind.ROUND_ONE, zero, king)) {
            return null;
        }
        return king;
    }

    /** The share of his health he has to be down to for it. */
    static float finishedAt(GodzillaMinusZeroEntity zero) {
        return (float) (zero.getMaxHealth() * Config.ROUND_ONE_HEALTH.get());
    }

    /** He's down to it: it's {@code king}'s, as soon as he's free for it. */
    static void due(GodzillaMinusZeroEntity zero, KingGhidorahEntity king) {
        if (of(zero) == null && zero.level() instanceof ServerLevel level) {
            begin(level, Kind.ROUND_ONE, zero, king, false);
        }
    }

    /** Whether he's to be finished off and hasn't been gone for yet: nothing of King Ghidorah's takes any more from him till then. */
    static boolean isDue(GodzillaMinusZeroEntity zero) {
        RivalSceneController one = of(zero);
        return one != null && one.kind == Kind.ROUND_ONE && one.scene == null;
    }

    private static boolean begin(ServerLevel level, Kind kind, GodzillaMinusZeroEntity zero, KingGhidorahEntity king, boolean told) {
        RivalSceneController one = new RivalSceneController(level, kind, zero, king, told);
        if (kind == Kind.FIRST_CONTACT && !one.placeThem()) {
            return false;
        }
        ALL.computeIfAbsent(level, l -> new ArrayList<>()).add(one);
        if (kind == Kind.FIRST_CONTACT) {
            zero.dropForScene();
            king.dropForScene();
            zero.holdForScene(true);
            king.holdForScene(true);
        }
        GodzillaMinusOne.LOGGER.debug("{}: {} and {}, {} blocks apart", kind.id(), zero.getUUID(), king.getUUID(), Math.round(zero.distanceTo(king)));
        return true;
    }

    // ------------------------------------------------------------------ the commands, and the tests

    /** Told to: straight into it, whether or not they've had it, and whatever's to have started it. Null: they can't now ({@code why} says). */
    @Nullable
    public static RivalSceneController start(ServerLevel level, Kind kind, GodzillaMinusZeroEntity zero, KingGhidorahEntity king, List<String> why) {
        for (net.minecraft.world.entity.Entity who : List.of(zero, king)) {
            RivalSceneController now = of(who);
            if (now != null) {
                now.stop("begun again");
            }
        }
        if (kind == Kind.ROUND_ONE) {
            zero.setHealth(Math.min(zero.getHealth(), finishedAt(zero)));
        }
        if (!zero.freeForScene()) {
            why.add("Godzilla Minus Zero isn't up on his feet and free.");
        } else if (!king.freeForScene()) {
            why.add("King Ghidorah isn't free (his entrance, his storm's flight, or his transformation has him).");
        } else if (!begin(level, kind, zero, king, true)) {
            why.add("There's no ground level and open enough for the two of them.");
        }
        return of(zero);
    }

    /** That pair can have it again. */
    public static void reset(Kind kind, GodzillaMinusZeroEntity zero, KingGhidorahEntity king) {
        RivalSceneData.get(zero.getServer()).done(kind, zero.getUUID(), king.getUUID(), false);
        if (kind == Kind.FIRST_CONTACT) {
            zero.neverMet(king);
        }
    }

    /** Broken off: each his own master again. (Once he's had the last beam, Godzilla's beaten all the same.) */
    public void stop(String why) {
        if (this.over) {
            return;
        }
        boolean beaten = beaten();
        letGo();
        this.zero.putOffScenes();
        if (beaten && this.zero.isAlive() && !this.zero.isRemoved()) {
            this.zero.fellTo(this.king);
            finished();
        }
        finish(why);
    }

    /** Whether he's had the last of it: he's down, whatever else happens. */
    private boolean beaten() {
        return this.kind == Kind.ROUND_ONE && this.scene != null && this.n >= RivalSceneScript.SECOND_BEAM;
    }

    public Kind kind() {
        return this.kind;
    }

    @Nullable
    public RivalScene scene() {
        return this.scene;
    }

    public double n() {
        return this.n;
    }

    public boolean isOver() {
        return this.over;
    }

    public String why() {
        return this.why;
    }

    /** {@code player} told all about it every second, or no longer: whether they are now. */
    public boolean debug(ServerPlayer player) {
        if (this.watchers.remove(player)) {
            return false;
        }
        this.watchers.add(player);
        return true;
    }

    public List<String> status() {
        List<String> lines = new ArrayList<>();
        RivalSceneScript script = RivalSceneScript.of(this.kind);
        lines.add(String.format(Locale.ROOT, "%s: %s, tick %.0f of %d", this.kind.id(), this.scene == null ? "getting them ready" : script.phase(this.n), this.n, script.length));
        lines.add("Godzilla " + this.zero.getUUID() + (this.scene == null ? "" : ", " + script.zeroClip(this.n)));
        lines.add("King Ghidorah " + this.king.getUUID() + (this.scene == null ? "" : ", " + script.kingClip(this.n)));
        lines.add(String.format(Locale.ROOT, "%.1f blocks apart; had it before: %s", flat(this.zero.position(), this.king.position()), done(this.kind, this.zero, this.king)));
        if (this.scene != null) {
            lines.add(String.format(Locale.ROOT, "Synchronized: both on start time %d, off their places by %.2f and %.2f", this.scene.start(),
                    this.zero.position().distanceTo(this.scene.place(this.n, false)), this.king.position().distanceTo(this.scene.place(this.n, true))));
        }
        if (this.kind == Kind.ROUND_ONE) {
            boolean held = this.scene != null && this.n >= RivalSceneScript.HOLD && this.n < RivalSceneScript.RELEASE;
            lines.add(String.format(Locale.ROOT, "Health %.0f of %.0f; restrained: %s; attacking head: %s; downed: %s, %.0f s left", this.zero.getHealth(), this.zero.getMaxHealth(), held,
                    this.scene == null || this.n < 210 || this.n >= RivalSceneScript.RELEASE ? "none" : this.n < 290 ? "right" : "middle", this.zero.liesBeaten(), this.zero.recoversIn() / 20.0));
        }
        return lines;
    }

    // ------------------------------------------------------------------ the ground

    private static double flat(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistance();
    }

    /** The top of the ground at a place; Integer.MIN_VALUE: it's not loaded, or it's water. */
    private int ground(double x, double z) {
        BlockPos at = BlockPos.containing(x, 0.0, z);
        if (!this.level.hasChunkAt(at)) {
            return Integer.MIN_VALUE;
        }
        int y = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        return this.level.getFluidState(new BlockPos(at.getX(), y - 1, at.getZ())).isEmpty() ? y : Integer.MIN_VALUE;
    }

    /** How uneven it is for some blocks round a place; Integer.MAX_VALUE: no place to stand. */
    private int uneven(Vec3 at, double round) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int i = 0; i < 9; i++) {
            int y = ground(at.x + (i % 3 - 1) * round, at.z + (i / 3 - 1) * round);
            if (y == Integer.MIN_VALUE) {
                return Integer.MAX_VALUE;
            }
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        return high - low;
    }

    /**
     * Where King Ghidorah's to stand for the first: where he is, if that'll do; else {@code preferred_separation} off, as near as
     * may be to straight behind (or before) him, on the levellest ground there is. False: there's none.
     */
    private boolean placeThem() {
        Vec3 from = this.zero.position();
        Vec3 to = this.king.position().subtract(from).multiply(1.0, 0.0, 1.0);
        double off = to.length();
        Vec3 way = off > 1.0 ? to.scale(1.0 / off) : Vec3.directionFromRotation(0.0F, this.zero.getYRot());
        double wanted = Config.FIRST_CONTACT_SEPARATION.get();
        if (!this.king.isFlying() && off >= NEAREST && off <= FURTHEST && uneven(this.king.position(), 12.0) <= UNEVEN) {
            return true;
        }
        Vec3 best = null;
        int least = UNEVEN + 1;
        for (int turn : new int[] {0, 12, -12, 25, -25, 40, -40}) {
            for (double d : new double[] {wanted, wanted - 15.0, wanted + 15.0}) {
                Vec3 at = from.add(way.yRot(turn * Mth.DEG_TO_RAD).scale(d));
                int bad = uneven(at, 12.0);
                if (bad < least) {
                    least = bad;
                    best = at;
                }
            }
            if (best != null) {
                break;
            }
        }
        if (best == null) {
            // (it may only be that the world there isn't loaded: it is by the next time)
            KingGhidorahEntity.keepLoaded(this.level, from.add(way.scale(wanted)));
            return false;
        }
        this.flyTo = best;
        return true;
    }

    @Nullable
    private Vec3 flyTo;

    // ------------------------------------------------------------------ a tick of it

    private void tick() {
        String wrong = wrong();
        if (wrong != null) {
            stop(wrong);
            return;
        }
        KingGhidorahEntity.keepLoaded(this.level, this.zero.position());
        KingGhidorahEntity.keepLoaded(this.level, this.king.position());
        if (this.scene == null && this.flyTo != null) {
            KingGhidorahEntity.keepLoaded(this.level, this.flyTo);
        }
        if (this.scene == null) {
            this.waited++;
            if (this.kind == Kind.FIRST_CONTACT) {
                getReady();
            } else {
                awaitHim();
            }
        } else {
            play();
        }
        if (this.level.getGameTime() % 20 == 0) {
            this.watchers.removeIf(p -> p.hasDisconnected() || p.level() != this.level);
            for (ServerPlayer player : this.watchers) {
                status().forEach(line -> player.sendSystemMessage(Component.literal(line)));
            }
        }
    }

    /** What there is to break it off for; null: nothing. */
    @Nullable
    private String wrong() {
        if (this.zero.isRemoved() || this.zero.level() != this.level) {
            return "Godzilla's gone";
        }
        if (this.king.isRemoved() || this.king.level() != this.level) {
            return "King Ghidorah's gone";
        }
        if (!this.zero.isAlive() || !this.zero.isActive()) {
            return "Godzilla's down";
        }
        if (!this.king.isAlive() || this.king.isTransformingToG()) {
            return "King Ghidorah's down";
        }
        return null;
    }

    private void getReady() {
        if (this.waited > READY_WITHIN) {
            stop("they couldn't be got into place");
            return;
        }
        if (this.flyTo != null && !this.flown) {
            this.flown = true;
            this.king.flyOff(this.zero, this.flyTo);
        }
        boolean landed = !this.king.isFlying() && this.king.onGround() && this.king.getAction() == KingGhidorahEntity.ACTION_NONE;
        boolean facing = turn(this.zero, this.king.position());
        facing &= !landed || turn(this.king, this.zero.position());
        if (landed && facing && this.waited >= 10) {
            double off = flat(this.zero.position(), this.king.position());
            if (off < 60.0 || off > 200.0) {
                stop("they've ended up " + Math.round(off) + " blocks apart");
                return;
            }
            play(this.zero.position(), yawTo(this.zero.position(), this.king.position()), off);
        }
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Turned to {@code at}, no faster than anything that size turns. True: he's facing it. */
    private static boolean turn(net.minecraft.world.entity.Mob who, Vec3 at) {
        float left = Mth.wrapDegrees(yawTo(who.position(), at) - who.getYRot());
        float yaw = who.getYRot() + Mth.clamp(left, -3.0F, 3.0F);
        who.setYRot(yaw);
        who.yBodyRot = yaw;
        who.yHeadRot = yaw;
        return Math.abs(left) < 4.0F;
    }

    private void awaitHim() {
        if (this.zero.getHealth() > finishedAt(this.zero) + 0.5F) {
            stop("he's got his strength back");
            return;
        }
        if (this.waited > DUE_WITHIN) {
            stop("King Ghidorah never got to him");
            return;
        }
        double off = flat(this.zero.position(), this.king.position());
        if (!this.zero.freeForScene() || !this.king.freeForScene() || this.king.isFiringAny() || off > SHOVES_FROM && !this.told || off > 110.0) {
            return;
        }
        // which way it goes: from King Ghidorah's side of him, give or take, wherever the ground's levellest behind him and under the two of them
        float at = yawTo(this.zero.position(), this.king.position());
        float best = at;
        int least = Integer.MAX_VALUE;
        for (int turn : new int[] {0, 20, -20, 40, -40}) {
            Vec3 fore = Vec3.directionFromRotation(0.0F, at + turn);
            int bad = uneven(this.zero.position().subtract(fore.scale(15.0)), 24.0);
            if (bad < least && (least == Integer.MAX_VALUE || bad < least - 3)) {
                least = bad;
                best = at + turn;
            }
        }
        this.zero.dropForScene();
        this.king.dropForScene();
        Vec3 origin = this.zero.position().subtract(Vec3.directionFromRotation(0.0F, best).scale(-RivalSceneScript.of(this.kind).zero(0.0).z));
        int y = ground(origin.x, origin.z);
        play(new Vec3(origin.x, y == Integer.MIN_VALUE || Math.abs(y - this.zero.getY()) > 24.0 ? this.zero.getY() : y, origin.z), best, off);
    }

    /** From here: the same scene, at the same tick, for both of them. */
    private void play(Vec3 origin, float yaw, double distance) {
        RivalScene plain = new RivalScene(this.kind, this.level.getGameTime(), this.zero.getId(), this.king.getId(), origin, yaw, distance, this.king.getY(), this.king.getY(),
                Vec3.ZERO, 0.0F, Vec3.ZERO, 0.0F);
        RivalSceneScript script = plain.script();
        // (what's under him where he begins in it, and where he comes to a stand)
        double begins = under(plain, 0.0, this.kind == Kind.FIRST_CONTACT || this.king.isFlying() ? origin.y : this.king.getY());
        double ends = under(plain, script.length, origin.y);
        plain = new RivalScene(this.kind, plain.start(), plain.zero(), plain.king(), origin, yaw, distance, begins, ends, Vec3.ZERO, 0.0F, Vec3.ZERO, 0.0F);
        this.scene = new RivalScene(this.kind, plain.start(), plain.zero(), plain.king(), origin, yaw, distance, begins, ends,
                this.zero.position().subtract(plain.place(0.0, false)), Mth.wrapDegrees(this.zero.getYRot() - plain.yaw(0.0, false)),
                this.king.position().subtract(plain.place(0.0, true)), Mth.wrapDegrees(this.king.getYRot() - plain.yaw(0.0, true)));
        this.n = 0.0;
        this.zero.setScene(this.scene);
        this.king.setScene(this.scene);
        this.zero.holdForScene(false);
        this.king.holdForScene(false);
    }

    private double under(RivalScene scene, double n, double otherwise) {
        Vec3 at = scene.place(n, true);
        int y = ground(at.x, at.z);
        return y == Integer.MIN_VALUE || Math.abs(y - scene.origin().y) > 30.0 ? otherwise : y;
    }

    private boolean reached(int tick) {
        return this.before < tick && this.n >= tick;
    }

    private void play() {
        this.before = this.n == 0.0 ? -1.0 : this.n;
        this.n = this.scene.n(this.level);
        if (this.kind == Kind.ROUND_ONE) {
            if (reached(RivalSceneScript.FIRST_BEAM)) {
                this.zero.setHealth(Math.min(this.zero.getHealth(), this.zero.getMaxHealth() * 0.05F));
            }
            if (reached(RivalSceneScript.SECOND_BEAM)) {
                this.zero.setHealth(1.0F);          // (all but none: what's left of him's kept till he's down, and so's his minute there)
            }
            if (reached(RivalSceneScript.IMPACT) && Config.ROUND_ONE_DESTRUCTION.get()) {
                flattened();
            }
        } else if (reached(RivalSceneScript.LAND) && Config.FIRST_CONTACT_DESTRUCTION.get()) {
            this.king.crushUnderLanding(this.level);
        }
        if (this.n >= this.scene.script().length) {
            finished();
            letGo();
            if (this.kind == Kind.ROUND_ONE) {
                this.zero.fellTo(this.king);
            }
            finish("done");
        }
    }

    /** What's built where he comes down on his face goes under him. */
    private void flattened() {
        if (!Config.GODZILLA_BREAKS_BLOCKS.get() || !ForgeEventFactory.getMobGriefingEvent(this.level, this.zero)) {
            return;
        }
        RivalScene scene = this.scene;
        Vec3 chest = scene.on(this.n, false, "chest");
        Vec3 head = scene.on(this.n, false, "head");
        for (Vec3 at : List.of(chest, chest.add(head).scale(0.5), head)) {
            Destruction.trample(this.level, this.zero, new AABB(at.x - 9.0, scene.origin().y, at.z - 9.0, at.x + 9.0, scene.origin().y + 16.0, at.z + 9.0),
                    Mth.floor(scene.origin().y) + 16, true, 1200, null);
        }
    }

    /** They've had it. */
    private void finished() {
        RivalSceneData.get(this.level.getServer()).done(this.kind, this.zero.getUUID(), this.king.getUUID(), true);
        if (this.kind == Kind.FIRST_CONTACT) {
            this.zero.hasMet(this.king);
            this.zero.breathSpent();
            this.king.hasMet(this.zero);
            this.zero.setTarget(this.king);
            this.king.setTarget(this.zero);
        }
    }

    private void letGo() {
        this.zero.holdForScene(false);
        this.king.holdForScene(false);
        this.zero.setScene(null);
        this.king.setScene(null);
    }

    private void finish(String why) {
        this.over = true;
        this.why = why;
        GodzillaMinusOne.LOGGER.debug("{}: over ({}), at tick {}", this.kind.id(), why, Math.round(this.n));
    }
}
