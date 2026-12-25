package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.network.FxPacket;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModDamageTypes;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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
import java.util.Locale;
import java.util.Map;

/**
 * Godzilla Minus One and the Takao: one of these for each battle, on the server, which has the whole say.
 * <ol>
 *   <li>After players out at sea, he has a naval mine in his mouth, and one of them shoots it ({@link #shotInTheMouth}):
 *       his jaw's blown off and grows back as it always has. Meanwhile a course is looked for that she can come on
 *       ({@link TakaoWaters}).</li>
 *   <li>His jaw whole again ({@link #jawWhole}), it begins, in place of his roar or his last stand: she's put on the sea,
 *       some 200 blocks off, already coming, and the whole of it laid out ({@link TakaoEncounterPlan}). From there on
 *       where they both are and what they do goes by the clock alone, on the server and on everyone's screen
 *       ({@link TakaoBattle}); this trains her guns, sends her shells off so that they land when they're to, and does the
 *       harm there's to be done as she blows up.</li>
 *   <li>It's over: he makes off, burnt black, healing, after nobody for a while, and is himself again. What's left of her
 *       burns on the water and goes ({@link TakaoEntity#fight}).</li>
 * </ol>
 * It holds the chunks the two of them are in loaded with tickets that run out by themselves in 3 seconds. He's saved with
 * how it was laid out and how far it had got, and goes on from there; she isn't, and is put back where she'd be.
 */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class TakaoEncounterController {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("godzillaminusone_takao_encounter", Comparator.comparingLong(ChunkPos::toLong), 60);
    private static final Map<ServerLevel, List<TakaoEncounterController>> ALL = new HashMap<>();
    /** How long is spent looking for a course for her each tick; and, his jaw whole and none found yet, all at once (nanoseconds). */
    private static final long LOOKING = 2_500_000L;
    private static final long LOOKING_HARD = 60_000_000L;
    /** The world she's coming through made ready this long before (ticks) it's needed. */
    private static final int AHEAD = 60;
    /** What the blast that ends her does to whoever's at the middle of it. */
    private static final float BLAST = 60.0F;

    private final ServerLevel level;
    private final GodzillaEntity him;
    private TakaoEncounterPhase phase = TakaoEncounterPhase.WAITING_FOR_JAW_REGENERATION;
    @Nullable
    private TakaoWaters waters;
    /** Told to begin (the command): it does as soon as there's a course for her; from which phase, till which, and who's to hear of it. */
    private boolean told;
    @Nullable
    private TakaoEncounterPhase from;
    @Nullable
    private TakaoEncounterPhase till;
    @Nullable
    private net.minecraft.commands.CommandSourceStack asked;
    private int waited;

    @Nullable
    private TakaoBattle battle;
    @Nullable
    private TakaoEntity ship;
    private double n;
    /** Which of her shots have been sent off. */
    private boolean[] sent = new boolean[0];
    private boolean turned;
    private boolean blown;
    @Nullable
    private Vec3 goesTo;
    private int himTicked = -1;
    private int shipTicked = -1;
    private boolean over;
    private String why = "";
    /** Who's told all about it, once a second ({@code debug}). */
    private final List<ServerPlayer> watchers = new ArrayList<>();

    private TakaoEncounterController(ServerLevel level, GodzillaEntity him) {
        this.level = level;
        this.him = him;
    }

    // ------------------------------------------------------------------ which, when

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        List<TakaoEncounterController> list = ALL.get(level);
        if (list == null) {
            return;
        }
        for (TakaoEncounterController one : List.copyOf(list)) {
            one.tick();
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

    /** {@code him}'s, waiting or under way; null: none. */
    @Nullable
    public static TakaoEncounterController of(GodzillaEntity him) {
        if (him.level() instanceof ServerLevel level) {
            for (TakaoEncounterController one : ALL.getOrDefault(level, List.of())) {
                if (one.him == him && !one.over) {
                    return one;
                }
            }
        }
        return null;
    }

    private static TakaoEncounterController make(ServerLevel level, GodzillaEntity him) {
        TakaoEncounterController one = new TakaoEncounterController(level, him);
        ALL.computeIfAbsent(level, l -> new ArrayList<>()).add(one);
        return one;
    }

    /** Whether {@code g} can have one: Minus One, not Minus Zero. */
    public static boolean canHave(GodzillaEntity g) {
        return !(g instanceof GodzillaMinusZeroEntity) && g.isAlive() && g.isActive() && !g.isPassenger();
    }

    /**
     * {@code mine} has gone off in {@code him}'s mouth. True: a player shot it, as he was after them out at sea, and his
     * battle with her is to begin once his jaw's grown back.
     */
    static boolean shotInTheMouth(ServerLevel level, GodzillaEntity him, NavalMineEntity mine, @Nullable Entity by) {
        if (!Config.ENCOUNTER_ENABLE.get() || !(by instanceof Player) || !mine.wasShot() || !canHave(him) || him.battled() && Config.ENCOUNTER_ONCE.get()) {
            return false;
        }
        boolean atSea = him.isSwimmingAtSurface() || him.isInWater();
        boolean after = him.getHuntedBoat() != null || him.getTarget() instanceof Player || by.getVehicle() instanceof ShinseiMaruEntity;
        if (!atSea || !after || Double.isNaN(surface(level, him.position()))) {
            return false;
        }
        TakaoEncounterController one = of(him);
        if (one == null) {
            make(level, him);
        }
        return true;
    }

    /** Every tick of his: whatever he was saved in the middle of is taken up again. */
    static void look(ServerLevel level, GodzillaEntity him) {
        CompoundTag saved = him.takeSavedBattle();
        if (saved != null && canHave(him)) {
            TakaoBattle was = TakaoBattle.load(saved);
            if (was != null) {
                make(level, him).begin(was.plan(), saved.getInt("Elapsed"));
            }
        } else if (him.battlePending() && of(him) == null) {
            if (canHave(him)) {
                make(level, him);
            } else {
                him.battlePending(false);
            }
        }
    }

    /** His jaw's grown back. True: it's begun. (False, there's no water for her anywhere near: he does as he'd have done without.) */
    static boolean jawWhole(ServerLevel level, GodzillaEntity him) {
        him.battlePending(false);
        if (!canHave(him) || !Config.ENCOUNTER_ENABLE.get()) {
            return false;
        }
        TakaoEncounterController one = of(him);
        if (one == null) {
            one = make(level, him);
        }
        if (one.battle == null && !one.begin(LOOKING_HARD)) {
            one.finish("no open water deep enough for her within reach");
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ the commands, and the tests

    /**
     * {@code him} straight into it (as soon as there's a course for her), without the mine: from the beginning of {@code from}
     * (null: of all of it) to that of {@code till} (null: the end), {@code asked} being told how it goes.
     */
    public static TakaoEncounterController start(ServerLevel level, GodzillaEntity him, @Nullable TakaoEncounterPhase from, @Nullable TakaoEncounterPhase till,
                                                 @Nullable net.minecraft.commands.CommandSourceStack asked) {
        TakaoEncounterController one = of(him);
        if (one != null && one.battle != null && from == null) {
            one.stop("begun again");
            one = null;
        }
        if (one == null) {
            one = make(level, him);
        }
        one.told = true;
        one.from = from;
        one.till = till;
        one.asked = asked;
        if (one.battle != null) {
            one.skipTo(from);
        }
        return one;
    }

    /** He can have it again, and has done with making off after the last. */
    public static void reset(GodzillaEntity him) {
        him.battlePending(false);
        him.forgetBattle();
        him.burnBlack(0);
    }

    /** The same laid out here and now, whatever's in the way, she coming from his right ({@code side} 1) or his left (-1), {@code elapsed} ticks into it. */
    public static TakaoEncounterController start(ServerLevel level, GodzillaEntity him, double sea, float face, double surge, int side, int elapsed) {
        TakaoEncounterController one = of(him);
        if (one != null) {
            one.stop("begun again");
        }
        one = make(level, him);
        TakaoWaters.Course course = new TakaoWaters.Course(side, face, 60.0, 125.0, 0.0, 0.0);
        one.begin(TakaoWaters.plan(him.position(), him.getYRot(), sea, face, surge, course), elapsed);
        return one;
    }

    /** To the beginning of {@code to}, everything before it done. False: it isn't under way. */
    public boolean skipTo(TakaoEncounterPhase to) {
        if (this.battle == null || !to.scripted()) {
            return false;
        }
        begin(this.battle.plan(), (int) Math.ceil(this.battle.plan().actual(TakaoEncounterScript.get().start(to))));
        return true;
    }

    /** Broken off: he's himself again, she's gone. */
    public void stop(String why) {
        if (this.over) {
            return;
        }
        if (this.ship != null && !this.ship.isRemoved()) {
            this.ship.discard();
        }
        this.him.endBattle(null, 0);
        finish(why);
    }

    public GodzillaEntity him() {
        return this.him;
    }

    @Nullable
    public TakaoEntity ship() {
        return this.ship;
    }

    @Nullable
    public TakaoBattle battle() {
        return this.battle;
    }

    public TakaoEncounterPhase phase() {
        return this.phase;
    }

    public boolean isOver() {
        return this.over;
    }

    /** The script's tick. */
    public double n() {
        return this.n;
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

    /** All there is to say of it. */
    public List<String> status() {
        List<String> lines = new ArrayList<>();
        lines.add("Phase " + this.phase.id() + (this.battle == null ? this.waters == null ? "" : ", " + this.waters.found() + " courses for her found so far" : ""));
        if (this.battle == null || this.ship == null) {
            return lines;
        }
        TakaoEncounterPlan plan = this.battle.plan();
        long t = this.level.getGameTime() - this.battle.start();
        TakaoEncounterPlan.Him now = plan.him(this.n);
        lines.add(String.format(Locale.ROOT, "Tick %d of %d (%.1f s); the script's %.0f; clip %s", t, plan.length(), t / 20.0, this.n, TakaoEncounterScript.get().clip(this.n)));
        lines.add(String.format(Locale.ROOT, "Godzilla %s, facing %.0f; the Takao %s, %.0f blocks off, %.1f blocks/s", at(now.origin()), now.yaw(), at(plan.shipBase(this.n)),
                now.origin().subtract(plan.shipBase(this.n)).horizontalDistance(), plan.shipSpeed(this.n)));
        TakaoPose lies = this.ship.pose();
        lines.add(String.format(Locale.ROOT, "She leans %.1f degrees, bow %.1f, down %.1f; his breath charged %.0f%%", lies.roll(), lies.pitch(), plan.sea - lies.pos().y,
                100.0 * charge(this.n)));
        StringBuilder guns = new StringBuilder("Turrets");
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoEncounterScript.Shot next = nextOf(i);
            guns.append(String.format(Locale.ROOT, " %d: %.0f/%.0f%s", i, this.ship.guns().turret(i).yaw, this.ship.guns().turret(i).pitch,
                    next == null ? "" : " at " + next.what() + " " + next.at()));
        }
        lines.add(guns.toString());
        lines.add("Hands on her: " + at(lies.on(now.at("palm_right"))) + ", " + at(lies.on(now.at("palm_left"))) + "; mouth " + at(lies.on(now.at("throat"))));
        return lines;
    }

    private static String at(Vec3 v) {
        return String.format(Locale.ROOT, "(%.1f, %.1f, %.1f)", v.x, v.y, v.z);
    }

    /** How far charged his breath is at {@code n}, 0 to 1. */
    public static double charge(double n) {
        return n >= 1350.0 ? 0.0 : TakaoBattle.ramp(n, 1272.0, 1336.0);
    }

    // ------------------------------------------------------------------ beginning

    /** The water's surface at {@code at}; NaN: there's no water. */
    public static double surface(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int x = Mth.floor(at.x);
        int z = Mth.floor(at.z);
        int found = Integer.MIN_VALUE;
        for (int y = Mth.floor(at.y) + 64; y >= Mth.floor(at.y) - 8; y--) {
            if (level.getFluidState(pos.set(x, y, z)).is(FluidTags.WATER)) {
                found = y;
                break;
            }
        }
        return found == Integer.MIN_VALUE ? Double.NaN : found + level.getFluidState(pos.set(x, found, z)).getHeight(level, pos);
    }

    /** Whoever he's after out there: the Shinsei Maru, or a player. */
    @Nullable
    private Entity prey() {
        ShinseiMaruEntity boat = this.him.getHuntedBoat();
        if (boat != null) {
            return boat;
        }
        if (this.him.getTarget() != null) {
            return this.him.getTarget().getRootVehicle();
        }
        List<ShinseiMaruEntity> boats = this.level.getEntitiesOfClass(ShinseiMaruEntity.class, this.him.getBoundingBox().inflate(200.0), ShinseiMaruEntity::isAlive);
        if (!boats.isEmpty()) {
            boats.sort(Comparator.comparingDouble(b -> b.distanceToSqr(this.him)));
            return boats.get(0);
        }
        Player player = this.level.getNearestPlayer(this.him.getX(), this.him.getY(), this.him.getZ(), 200.0, e -> !e.isSpectator());
        return player == null ? null : player.getRootVehicle();
    }

    private float face() {
        Entity prey = prey();
        Vec3 to = prey == null ? Vec3.ZERO : prey.position().subtract(this.him.position());
        return to.horizontalDistanceSqr() < 25.0 ? this.him.getYRot() : TakaoEncounterPlan.yawOf(to);
    }

    /** Courses for her looked for round where he is now, as he'll face. */
    private void chart(double sea, float face) {
        if (this.waters == null) {
            this.waters = new TakaoWaters(this.level, this.him.position(), sea, face);
        } else {
            this.waters.aim(this.him.position(), face);
        }
    }

    /** Begins if there's a course for her, looking for one for {@code nanos} if it has to. */
    private boolean begin(long nanos) {
        double sea = surface(this.level, this.him.position());
        if (Double.isNaN(sea)) {
            return false;
        }
        float face = face();
        chart(sea, face);
        TakaoWaters.Course course = this.waters.best(face);
        if (course == null) {
            this.waters.look(nanos);
            course = this.waters.best(face);
        }
        if (course == null) {
            return false;
        }
        Entity prey = prey();
        double surge = prey == null ? 0.0 : Mth.clamp(prey.position().subtract(this.him.position()).horizontalDistance() - 45.0, 0.0, 40.0);
        TakaoEncounterPlan plan = TakaoWaters.plan(this.him.position(), this.him.getYRot(), sea, face, surge, course);
        begin(plan, this.from == null ? 0 : (int) Math.ceil(plan.actual(start(this.from))));
        if (this.asked != null) {
            this.asked.sendSuccess(() -> net.minecraft.network.chat.Component.literal("It's begun: she's coming from "
                    + Math.round(this.battle.plan().shipBase(this.n).subtract(this.him.position()).horizontalDistance()) + " blocks off."), true);
        }
        return true;
    }

    /** Laid out so, {@code elapsed} ticks of it gone. */
    private void begin(TakaoEncounterPlan plan, int elapsed) {
        Entity prey = this.battle != null ? this.level.getEntity(this.battle.boat()) : prey();
        TakaoEntity her = this.ship != null && !this.ship.isRemoved() ? this.ship : adopt(plan, elapsed);
        boolean fresh = her == null;
        if (fresh) {
            her = ModEntities.TAKAO.get().create(this.level);
            if (her == null) {
                finish("she couldn't be made");
                return;
            }
        }
        this.ship = her;
        this.battle = new TakaoBattle(plan, this.level.getGameTime() - elapsed, this.him.getId(), her.getId(), prey instanceof ShinseiMaruEntity ? prey.getId() : 0);
        this.n = this.battle.n(this.level);
        this.phase = TakaoEncounterScript.get().phase(this.n);
        this.sent = new boolean[TakaoEncounterScript.get().shots().size()];
        for (int i = 0; i < this.sent.length; i++) {
            this.sent[i] = TakaoEncounterScript.get().shots().get(i).at() <= this.n;
        }
        this.blown = this.n >= start(TakaoEncounterPhase.TAKAO_DESTRUCTION);
        this.turned = this.n >= start(TakaoEncounterPhase.TAKAO_DESTRUCTION) + 5;
        her.setBattle(this.battle);
        her.fight(this.battle);
        this.him.beginBattle(this.battle);
        hold();
        if (fresh) {
            this.level.addFreshEntity(her);
        }
        if (this.turned && this.from != null) {
            comeUp();           // (told to begin after it: he's still to come up facing whoever's there)
        }
        GodzillaMinusOne.LOGGER.debug("Takao encounter: begun, {} ticks in, of {}; he's {} blocks to swim to her", elapsed, plan.length(), Math.round(plan.swim()));
    }

    /** One that's afloat already, nobody aboard, not hurt, near enough where she's to come from (useNearbyEmptyTakao). */
    @Nullable
    private TakaoEntity adopt(TakaoEncounterPlan plan, int elapsed) {
        if (!Config.ENCOUNTER_ADOPT.get() || elapsed > 0) {
            return null;
        }
        Vec3 from = plan.shipBase(0.0);
        for (TakaoEntity ship : TakaoDecks.ships(this.level)) {
            if (!ship.isRemoved() && ship.battle() == null && !ship.isDoomed() && ship.getPassengers().isEmpty() && ship.getHullIntegrity() >= 1.0F
                    && ship.position().subtract(from).horizontalDistance() < 90.0 && ship.position().subtract(this.him.position()).horizontalDistance() > 130.0
                    && this.level.players().stream().noneMatch(p -> TakaoDecks.shipOf(p) == ship || p.distanceToSqr(ship) < 140.0 * 140.0)) {
                return ship;
            }
        }
        return null;
    }

    private static int start(TakaoEncounterPhase phase) {
        return TakaoEncounterScript.get().start(phase);
    }

    // ------------------------------------------------------------------ each tick

    private void finish(String why) {
        this.over = true;
        if (this.asked != null) {
            this.asked.sendSuccess(() -> net.minecraft.network.chat.Component.literal("Godzilla and the Takao: over, " + why + "."), false);
            this.asked = null;
        }
        this.why = why;
        this.phase = TakaoEncounterPhase.COMPLETE;
        GodzillaMinusOne.LOGGER.debug("Takao encounter: over, {}", why);
    }

    private void tick() {
        if (this.over) {
            return;
        }
        if (this.him.isRemoved() || !this.him.isAlive() || !this.him.isActive() || this.him.level() != this.level) {
            boolean unloaded = this.him.isRemoved() && this.him.getRemovalReason() != null && this.him.getRemovalReason().shouldSave();
            letHerGo(unloaded);
            if (!this.him.isRemoved()) {
                this.him.endBattle(null, 0);
            }
            finish(unloaded ? "he was unloaded: it goes on when he's back" : "he was gone, or brought down");
            return;
        }
        if (this.battle == null || this.ship == null) {
            waiting();
            return;
        }
        this.n = this.battle.n(this.level);
        TakaoEncounterPhase now = TakaoEncounterScript.get().phase(this.n);
        if (now != this.phase) {
            this.phase = now;
            GodzillaMinusOne.LOGGER.debug("Takao encounter: {} at tick {}", now, this.level.getGameTime() - this.battle.start());
        }
        if (now == TakaoEncounterPhase.COMPLETE) {
            complete();
            return;
        }
        if (this.till != null && this.n >= start(this.till)) {
            stop("as far as it was to go");
            return;
        }
        if (this.ship.isRemoved()) {
            if (this.ship.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK || this.blown) {
                if (!this.blown) {
                    begin(this.battle.plan(), (int) (this.level.getGameTime() - this.battle.start()));
                }
            } else {
                this.him.endBattle(null, 0);
                finish("she was taken away");
                return;
            }
        }
        if ((this.level.getGameTime() - this.battle.start()) % 20 == 0) {
            hold();
        }
        // (out where nothing ticks yet, they're moved all the same)
        if (this.him.tickCount == this.himTicked) {
            this.him.fightOn();
        }
        if (this.ship.tickCount == this.shipTicked && !this.ship.isRemoved()) {
            this.ship.fight(this.battle);
        }
        this.himTicked = this.him.tickCount;
        this.shipTicked = this.ship.tickCount;
        if (!this.blown) {
            guns();
        }
        int ends = start(TakaoEncounterPhase.TAKAO_DESTRUCTION);
        if (!this.blown && this.n >= ends) {
            this.blown = true;
            blowUp();
        }
        if (!this.turned && this.n >= ends + 5) {
            this.turned = true;
            comeUp();
        }
        if (!this.watchers.isEmpty() && this.level.getGameTime() % 20 == 0) {
            this.watchers.removeIf(ServerPlayer::isRemoved);
            List<String> lines = status();
            for (ServerPlayer player : this.watchers) {
                lines.forEach(line -> player.sendSystemMessage(net.minecraft.network.chat.Component.literal(line)));
            }
        }
    }

    /** His jaw growing back; or told to begin, and looking for a course for her. */
    private void waiting() {
        this.waited++;
        double sea = surface(this.level, this.him.position());
        if (!Double.isNaN(sea) && (this.waters == null || this.told || this.waited % 10 == 0)) {
            chart(sea, face());
        }
        boolean looked = this.waters == null || this.waters.look(LOOKING);
        if (this.told) {
            if (this.him.getJawTicks() <= 0 && (looked || this.waters.found() >= 3) && !begin(0L)) {
                finish("no open water deep enough for her within reach");
            }
        } else if (!this.him.battlePending()) {
            finish("his jaw's whole, and it hadn't begun");
            return;
        }
        if (this.battle == null && this.waters != null && this.waited % 20 == 0) {
            TakaoWaters.Course best = this.waters.best(face());
            if (best != null) {
                ticket(TakaoWaters.plan(this.him.position(), this.him.getYRot(), this.him.getY(), face(), 0.0, best).shipBase(0.0), 4);        // (so it's there when she is)
            }
        }
    }

    private void hold() {
        ticket(this.him.position(), 3);
        ticket(this.battle.plan().origin(this.n), 3);
        if (this.ship != null && !this.blown) {
            ticket(this.ship.position(), 3);
            ticket(this.battle.plan().shipBase(this.battle.plan().nominal(this.level.getGameTime() - this.battle.start() + AHEAD)), 4);
        }
    }

    private void ticket(Vec3 at, int radius) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
        this.level.getChunkSource().addRegionTicket(TICKET, chunk, radius, chunk);
    }

    // ------------------------------------------------------------------ her guns

    /** The next of turret {@code i}'s shots; null: it's none left. */
    @Nullable
    private TakaoEncounterScript.Shot nextOf(int i) {
        List<TakaoEncounterScript.Shot> shots = TakaoEncounterScript.get().shots();
        for (int k = 0; k < shots.size(); k++) {
            if (!this.sent[k] && shots.get(k).turret() == i) {
                return shots.get(k);
            }
        }
        return null;
    }

    private int flight(int turret, Vec3 to) {
        TakaoGuns.Turret t = this.ship.guns().turret(turret);
        double far = this.ship.pose().at(TakaoGuns.muzzle(turret, t.yaw, t.pitch, 0)).distanceTo(to);
        return Math.max(2, (int) Math.round(far / TakaoGuns.shellSpeed()));
    }

    /** Each turret kept on what it fires at next, and fired in time for its shell to be there when it's to be. */
    private void guns() {
        TakaoEncounterPlan plan = this.battle.plan();
        long now = this.level.getGameTime();
        int point = start(TakaoEncounterPhase.POINT_BLANK_BOMBARDMENT);
        List<TakaoEncounterScript.Shot> shots = TakaoEncounterScript.get().shots();
        for (int i = 0; i < TakaoShape.TURRETS; i++) {
            TakaoEncounterScript.Shot next = nextOf(i);
            boolean near = this.n >= point;
            if (next != null && (next.at() < point || near)) {
                Vec3 to = plan.lands(next);
                this.ship.guns().trainOn(i, to, flight(i, to), near);
            } else if (this.n < start(TakaoEncounterPhase.UNDERWATER_APPROACH)) {
                Vec3 to = plan.him(this.n).at("chest");
                this.ship.guns().trainOn(i, new Vec3(to.x, Math.max(to.y, plan.sea), to.z), flight(i, to), false);
            }
        }
        for (int k = 0; k < shots.size(); k++) {
            TakaoEncounterScript.Shot shot = shots.get(k);
            if (this.sent[k] || shot.at() > this.n + 160.0) {
                continue;
            }
            Vec3 to = plan.lands(shot);
            int left = (int) Math.round(this.battle.at(shot.at()) - now);
            if (left <= flight(shot.turret(), to)) {
                this.sent[k] = true;
                if (left >= 2) {
                    this.ship.guns().fireAt(this.level, shot.turret(), shot.barrel(), to, left);
                }
            }
        }
        for (int k = 0; k < shots.size(); k++) {
            TakaoEncounterScript.Shot shot = shots.get(k);
            if (this.sent[k] && Math.round(this.battle.at(shot.at())) == now) {
                splinters(plan.lands(shot));
            }
        }
    }

    /** One of her shells goes off at {@code at} (seen and heard by everyone's own clock: client.TakaoEncounterEffects): hard on whoever's right there. */
    private void splinters(Vec3 at) {
        DamageSource source = ModDamageTypes.source(this.level, ModDamageTypes.TAKAO_SHELL, this.ship);
        for (LivingEntity e : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(5.0), this::harmed)) {
            double d = e.getBoundingBox().getCenter().distanceTo(at);
            if (d < 5.0) {
                e.hurt(source, 30.0F * (float) (1.0 - 0.8 * d / 5.0));
            }
        }
    }

    /** Whether the battle does {@code e} any harm: none of the monsters; nor the Shinsei Maru and those aboard her (protectEncounterShinseiMaru). */
    private boolean harmed(Entity e) {
        return e.isAlive() && e != this.him && !(e instanceof GodzillaEntity) && !TankEntity.isMonster(e) && !e.isSpectator()
                && !(Config.ENCOUNTER_PROTECT_BOAT.get() && e.getRootVehicle() instanceof ShinseiMaruEntity);
    }

    /** Something hits him in the middle of it, for no harm: seen to, if it's nothing that shows by itself. */
    static void hitInBattle(ServerLevel level, GodzillaEntity him, DamageSource source) {
        Entity by = source.getDirectEntity();
        TakaoBattle battle = him.battle();
        if (by == null || battle == null || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || by instanceof TakaoShellEntity) {
            return;
        }
        // (a round of the boat's gun, an arrow, a blade: sparks off his hide, on the side it came from)
        Vec3 chest = battle.plan().him(battle.n(level)).at("chest");
        Vec3 from = by.position().subtract(chest).normalize();
        Vec3 at = by instanceof ShinseiMaruEntity || by instanceof LivingEntity ? chest.add(from.scale(6.0)).add(him.getRandom().nextGaussian() * 2.0,
                him.getRandom().nextGaussian() * 4.0, him.getRandom().nextGaussian() * 2.0) : by.position();
        ModNetwork.sendNear(level, at, 160.0, new FxPacket(FxPacket.Type.TAKAO_HULL_HIT, at, 0.3F, 0.0F));
    }

    // ------------------------------------------------------------------ the end of her

    private void blowUp() {
        TakaoEncounterPlan plan = this.battle.plan();
        Vec3 at = this.ship.pose().at(plan.anchor("keel").add(0.0, 10.0, 0.0));
        double radius = Config.ENCOUNTER_DAMAGE_RADIUS.get();
        double thrown = Math.max(radius, Config.ENCOUNTER_EXPLOSION.get()) * 1.5;
        DamageSource source = ModDamageTypes.source(this.level, ModDamageTypes.ATOMIC_BREATH, this.him);
        for (Entity e : this.level.getEntities(this.him, new AABB(at, at).inflate(thrown), e -> harmed(e) && !(e instanceof TakaoEntity) && !(e instanceof TakaoTile))) {
            double d = e.position().distanceTo(at);
            if (Config.ENCOUNTER_HURTS.get() && d < radius && e instanceof LivingEntity) {
                e.hurt(source, BLAST * (float) (1.0 - 0.8 * d / radius));
            }
            double hard = Config.ENCOUNTER_KNOCKBACK.get() * Math.max(0.0, 1.0 - d / thrown);
            if (hard > 0.0 && e.isPushable()) {
                Vec3 off = e.position().subtract(at).multiply(1.0, 0.0, 1.0).normalize();
                e.push(off.x * hard * 1.6, 0.5 * hard, off.z * hard * 1.6);
                e.hurtMarked = true;
            }
        }
        if (Config.ENCOUNTER_TERRAIN.get() && this.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            this.level.explode(this.him, at.x, plan.sea - 4.0, at.z, 9.0F, Level.ExplosionInteraction.MOB);
        }
    }

    /** Out of sight under the smoke: he'll come up facing whoever's there to see it; and which way he'll make off is found. */
    private void comeUp() {
        Vec3 at = this.battle.plan().origin(1600.0);
        Entity boat = this.level.getEntity(this.battle.boat());
        Vec3 who = boat != null && boat.isAlive() ? boat.position() : null;
        if (who == null) {
            Player player = this.level.getNearestPlayer(at.x, at.y, at.z, 400.0, e -> !e.isSpectator());
            who = player == null ? null : player.position();
        }
        float yaw = this.battle.plan().boardingYaw();
        if (who != null && who.subtract(at).horizontalDistanceSqr() > 100.0) {
            yaw = TakaoEncounterPlan.yawOf(who.subtract(at));
        }
        if (this.waters == null) {
            this.waters = new TakaoWaters(this.level, at, this.battle.plan().sea, yaw);
        }
        this.goesTo = this.waters.away(at, yaw + 180.0F, 288.0);
        TakaoEncounterPlan on = this.battle.plan().comingUp(yaw);
        this.battle = new TakaoBattle(on, this.battle.start(), this.battle.him(), this.battle.her(), this.battle.boat());
        this.him.changeBattle(this.battle);
        if (!this.ship.isRemoved()) {
            this.ship.setBattle(this.battle);
        }
    }

    private void complete() {
        int ticks = (int) Math.round(Config.ENCOUNTER_COOLDOWN.get() * 20.0);
        Vec3 at = this.him.position();
        if (this.goesTo == null && this.waters != null) {
            this.goesTo = this.waters.away(at, this.him.getYRot(), 288.0);
        }
        this.him.burnBlack(Math.max(ticks, 400));
        this.him.endBattle(this.goesTo != null ? this.goesTo : at.add(Vec3.directionFromRotation(0.0F, this.him.getYRot()).scale(64.0)), ticks);
        finish("played out");
    }

    /** Without him there's no battle: still whole, she's an ordinary ship from here; half wrecked, she goes down. */
    private void letHerGo(boolean unloaded) {
        TakaoEntity her = this.ship;
        if (her == null || her.isRemoved() || this.blown) {
            return;
        }
        if (unloaded) {
            her.discard();              // (she's put back when he's back)
            return;
        }
        her.setBattle(null);
        if (this.n >= start(TakaoEncounterPhase.BREACHING)) {
            her.founder(this.level, this.battle.plan().side);
        }
    }
}
