package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * The Kawanishi H8K2 "Emily" (Type 2 Flying Boat): the owner's own model (Emily V2, tinted windows: 1,640 cubes, 36
 * bones), 28.1 blocks long, 38 across her wings and 8.5 high, a block a metre.
 *
 * <ul>
 *   <li>Put down on water with her item, she floats there until a pilot takes her: right-click her to climb aboard. The
 *       first aboard is the pilot, then co-pilot, electronics operator and rear observer; only the pilot flies her.</li>
 *   <li>W and S are her engines, A and D her rudder (and, flying, her bank), the mouse her nose. Held at full power from
 *       rest she lifts off by herself after 12 seconds ({@link EmilyFlight}: 24 blocks a second, 145 blocks on).</li>
 *   <li>The server flies her: nobody's client moves her (she has no controlling passenger, as far as the game's own
 *       vehicle packets go), it only sends the pilot's keys and look, as it does for any passenger, and whether he's
 *       looking freely (network.EmilyPacket). Everyone's client draws her between the server's updates.</li>
 *   <li>She's checked against solid blocks along her hull, wings, engines, floats and tail, as she leans and turns
 *       ({@link #SOLID}), not as a box; water isn't solid. What she runs into takes her speed and some of her health
 *       (emilyHealth, emilyCollisionDamage): nothing she hits is broken.</li>
 * </ul>
 */
public class EmilyEntity extends Entity implements GeoEntity {
    /** At rest her keel sits this far under the water. */
    public static final double DRAFT = 0.65;
    /** What she leans and pitches about: her hull's step, where it last leaves the water (up, forward; blocks). */
    public static final double PIVOT_UP = 0.6;
    public static final double PIVOT_FORWARD = -0.8;
    /** Where each of her crew sits (to starboard, up, forward): inside her, the first two in the cockpit. */
    public static final Vec3[] SEATS = {new Vec3(-0.6, 3.2, 7.0), new Vec3(0.6, 3.2, 7.0), new Vec3(0.0, 1.5, 2.5), new Vec3(0.0, 1.7, -3.5)};
    /** Her tail's end, and just ahead of her windscreen (first person). */
    public static final Vec3 TAIL = new Vec3(0.0, 3.7, -14.0);
    public static final Vec3 WINDSCREEN = new Vec3(0.0, 5.3, 10.2);
    public static final int PROPELLERS = 4;
    /** Where her hull and floats meet the water (to starboard, forward): bow, middle, stern; port and starboard floats. */
    private static final double[][] FLOATS_AT = {{0.0, 8.0}, {0.0, 0.0}, {0.0, -7.0}, {-14.5, 1.7}, {14.5, 1.7}};

    private static final EntityDataAccessor<Float> DATA_SPEED = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_RPM = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_THROTTLE = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_FLAP = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STEER = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_YAW = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CLIMB = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ON_WATER = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_HEALTH = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_WOBBLE = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.INT);
    /** Her cruise control, percent of full throttle (0: off). */
    private static final EntityDataAccessor<Integer> DATA_CRUISE = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.INT);
    /** The server's tick where she is now is of ({@link EmilyTrack}). */
    private static final EntityDataAccessor<Integer> DATA_TICK = SynchedEntityData.defineId(EmilyEntity.class, EntityDataSerializers.INT);

    /** Points all over her that mustn't be in a solid block (to starboard, up, forward). */
    static final Vec3[] SOLID = solidPoints();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EmilyPart[] parts = makeParts();
    private final EmilyFlight flight = new EmilyFlight();
    /** (Server) the pilot is looking about: her nose stays where it was pointed. */
    private boolean freeLook;
    private double nose;
    @Nullable
    private Entity lastPilot;
    /** (Server) a player's blows on her with nobody aboard, till she's knocked back into her item. */
    private float knocked;
    private boolean healthKnown;
    /** (Server) the hardest blow of the tick it last had one: a blast strikes every part of her, and counts once. */
    private int struckAt = -1;
    private float struckBy;
    /** (Server) lying on solid ground, or whatever stopped her coming down. */
    private boolean aground;
    // with nobody at the controls: what the game tests and the in-game checks hold down
    private boolean autoPower;
    private boolean autoBrake;
    private double autoTurn;
    private double autoNose;
    private boolean auto;

    // (client) drawn between the server's updates: now and a tick ago
    private float pitch;
    private float pitchO;
    private float bank;
    private float bankO;
    private float flap;
    private float flapO;
    private float steer;
    private float steerO;
    private float rpm;
    private final double[] phase = new double[PROPELLERS];
    private final double[] phaseO = new double[PROPELLERS];
    /** (Client) where the server has her, and where that puts her here; (server) where she was the last tick that was told. */
    private final EmilyTrack track = new EmilyTrack();
    @Nullable
    private Vec3 stampedAt;

    public EmilyEntity(EntityType<? extends EmilyEntity> type, Level level) {
        super(type, level);
        setId(getId());             // (her parts' ids follow hers)
        this.noCulling = true;      // (her wings reach far outside her box)
        for (int i = 0; i < PROPELLERS; i++) {
            this.phase[i] = this.phaseO[i] = i * 37.0;
        }
    }

    private EmilyPart[] makeParts() {
        EmilyPart[] out = new EmilyPart[PARTS.size()];
        for (int i = 0; i < out.length; i++) {
            EmilyPart.Spec s = PARTS.get(i);
            out[i] = new EmilyPart(this, s.side(), s.up(), s.forward(), s.width(), s.height());
        }
        return out;
    }

    /** What she's hit by, piece by piece: nine along her hull, her wings, floats, tailplane and fin. */
    static final List<EmilyPart.Spec> PARTS = partSpecs();

    /** Where each of her {@link #PARTS} would be with her at {@code base}, turned, pitched and leaning so. */
    static List<net.minecraft.world.phys.AABB> boxes(Vec3 base, float yaw, double pitch, double bank) {
        List<net.minecraft.world.phys.AABB> out = new ArrayList<>(PARTS.size());
        for (EmilyPart.Spec part : PARTS) {
            out.add(part.box(base, yaw, pitch, bank));
        }
        return out;
    }

    private static List<EmilyPart.Spec> partSpecs() {
        List<EmilyPart.Spec> list = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            double f = 12.6 - i * 3.0;
            double bottom = keel(f);
            float h = (float) (4.5 - bottom);
            list.add(new EmilyPart.Spec(0.0, bottom + h * 0.5, f, i == 0 || i > 6 ? 2.6F : 3.7F, h));
        }
        for (int side = -1; side <= 1; side += 2) {
            for (double s = 4.0; s < 19.0; s += 3.6) {
                list.add(new EmilyPart.Spec(side * s, 4.6, 2.2 - 0.04 * s, 4.6F, 1.6F));
            }
            list.add(new EmilyPart.Spec(side * 14.5, 1.6, 1.7, 2.6F, 2.6F));
            list.add(new EmilyPart.Spec(side * 3.6, 3.7, -11.6, 3.6F, 0.8F));
        }
        list.add(new EmilyPart.Spec(0.0, 6.4, -12.4, 2.8F, 4.4F));
        return List.copyOf(list);
    }

    /** How high her keel is, {@code forward} of her middle (it steps up behind her middle, and rises to her tail and bow). */
    static double keel(double forward) {
        if (forward < -1.3) {
            return Math.min(3.2, 0.69 + (-1.3 - forward) * 0.21);
        }
        return forward < 6.5 ? 0.0 : Math.min(2.0, (forward - 6.5) * (forward - 6.5) * 0.036);
    }

    private static Vec3[] solidPoints() {
        List<Vec3> points = new ArrayList<>();
        // her hull, nose to tail
        for (double f = -13.5; f <= 14.0; f += 0.95) {
            double low = keel(f) + 0.35;
            double half = f > 11.5 || f < -7.5 ? 0.9 : f > 8.0 || f < -3.0 ? 1.3 : 1.7;
            for (double side : new double[] {-half, half}) {
                points.add(new Vec3(side, low + 0.7, f));
                points.add(new Vec3(side, 4.1, f));
            }
            points.add(new Vec3(0.0, low, f));
            points.add(new Vec3(0.0, f > 4.5 && f < 9.0 ? 5.1 : 4.4, f));
        }
        for (int side = -1; side <= 1; side += 2) {
            // a wing, its leading edge, middle and trailing edge
            for (double s = 2.5; s <= 18.8; s += 0.9) {
                double k = s / 19.0;
                points.add(new Vec3(side * s, 4.6 + 0.3 * k, Mth.lerp(k, 5.2, 3.4)));
                points.add(new Vec3(side * s, 4.6 + 0.3 * k, Mth.lerp(k, 2.2, 1.6)));
                points.add(new Vec3(side * s, 4.6 + 0.3 * k, Mth.lerp(k, -0.9, 0.2)));
            }
            // her engines, to the tips of their propellers
            for (double s : new double[] {3.94, 8.48}) {
                points.add(new Vec3(side * s, 4.5, 7.2));
                points.add(new Vec3(side * s, 2.8, 7.0));
                points.add(new Vec3(side * s, 6.2, 7.0));
            }
            // a float
            points.add(new Vec3(side * 14.5, 0.6, 3.8));
            points.add(new Vec3(side * 14.5, 0.6, 1.7));
            points.add(new Vec3(side * 14.5, 0.8, -0.5));
            points.add(new Vec3(side * 14.5, 2.6, 1.7));
            // her tailplane
            points.add(new Vec3(side * 2.6, 3.7, -11.4));
            points.add(new Vec3(side * 5.6, 3.7, -11.6));
        }
        for (double y = 5.2; y < 8.6; y += 0.8) {
            points.add(new Vec3(0.0, y, Mth.lerp((y - 5.2) / 3.3, -10.2, -12.8)));
            points.add(new Vec3(0.0, y, -13.8));
        }
        return points.toArray(new Vec3[0]);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_SPEED, 0.0F);
        this.entityData.define(DATA_RPM, 0.0F);
        this.entityData.define(DATA_THROTTLE, 0.0F);
        this.entityData.define(DATA_PITCH, 0.0F);
        this.entityData.define(DATA_BANK, 0.0F);
        this.entityData.define(DATA_FLAP, 0.0F);
        this.entityData.define(DATA_STEER, 0.0F);
        this.entityData.define(DATA_YAW, 0.0F);
        this.entityData.define(DATA_CLIMB, 0.0F);
        this.entityData.define(DATA_STATE, 0);
        this.entityData.define(DATA_ON_WATER, false);
        this.entityData.define(DATA_FLYING, false);
        this.entityData.define(DATA_HEALTH, 200.0F);
        this.entityData.define(DATA_WOBBLE, 0);
        this.entityData.define(DATA_CRUISE, 0);
        this.entityData.define(DATA_TICK, 0);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(id + i + 1);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public EmilyPart[] getParts() {
        return this.parts;
    }

    // ------------------------------------------------------------------ for the rest of the mod

    /** Whether her engines are turning. */
    public boolean isEngineRunning() {
        return getCurrentRPM() > 1.0F;
    }

    /** Whether she's in her takeoff: running up under full power, or in the climb straight after. */
    public boolean isTakingOff() {
        return switch (getFlightState()) {
            case ACCELERATING, PLANING, ROTATING, TAKING_OFF -> true;
            default -> false;
        };
    }

    public boolean isAirborne() {
        return this.entityData.get(DATA_FLYING);
    }

    public boolean isOnWater() {
        return this.entityData.get(DATA_ON_WATER);
    }

    /** Blocks a second, over the ground. */
    public float getCurrentSpeed() {
        return level().isClientSide ? this.entityData.get(DATA_SPEED) : (float) this.flight.speed;
    }

    public float getCurrentRPM() {
        return level().isClientSide ? this.entityData.get(DATA_RPM) : (float) this.flight.rpm;
    }

    /** By her speed: 0 at rest, 1 at takeoff speed or flying. */
    public float getTakeoffProgress() {
        return isAirborne() ? 1.0F : Mth.clamp(getCurrentSpeed() / (float) settings().takeoffSpeed(), 0.0F, 1.0F);
    }

    /** Whoever flies her: the first aboard, if that's a player. */
    @Nullable
    public Player getPilot() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    public Vec3 getTailPosition() {
        return at(TAIL);
    }

    /** The way she's going (her nose's way, climbing or sinking). */
    public Vec3 getFlightDirection() {
        Vec3 v = getAircraftVelocity();
        return v.lengthSqr() > 1.0E-6 ? v.normalize() : Vec3.directionFromRotation(0.0F, getYRot());
    }

    /** Blocks a tick. */
    public Vec3 getAircraftVelocity() {
        double climb = level().isClientSide ? this.entityData.get(DATA_CLIMB) : this.flight.vy;
        return Vec3.directionFromRotation(0.0F, getYRot()).scale(getCurrentSpeed() / 20.0).add(0.0, climb, 0.0);
    }

    public EmilyFlight.State getFlightState() {
        EmilyFlight.State[] states = EmilyFlight.State.values();
        return states[Mth.clamp(this.entityData.get(DATA_STATE), 0, states.length - 1)];
    }

    /** 0 to 1. */
    public float getThrottle() {
        return this.entityData.get(DATA_THROTTLE);
    }

    /** Her cruise control: percent of full throttle she holds by herself in the air; 0: off ({@link EmilyFlight#cruise}). */
    public int getCruise() {
        return level().isClientSide ? this.entityData.get(DATA_CRUISE) : (int) Math.round(this.flight.cruise * 100.0);
    }

    public float getHealth() {
        return this.entityData.get(DATA_HEALTH);
    }

    public int getWobble() {
        return this.entityData.get(DATA_WOBBLE);
    }

    /** How far her keel is above what's under her: the water, or the ground. */
    public double getAltitude() {
        BlockPos at = blockPosition();
        if (!level().hasChunkAt(at)) {
            return 0.0;
        }
        return Math.max(0.0, getY() - level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
    }

    /** Her figures, from the config (contradictions ironed out). */
    public static EmilyFlight.Settings settings() {
        return EmilyFlight.Settings.checked(Config.EMILY_TAKEOFF_TIME.get(), Config.EMILY_TAKEOFF_SPEED.get(), Config.EMILY_CRUISE_SPEED.get(),
                Config.EMILY_MAXIMUM_SPEED.get(), Config.EMILY_MINIMUM_SPEED.get(), Config.EMILY_AIR_ACCELERATION.get(),
                Config.EMILY_MAXIMUM_BANK.get(), Config.EMILY_MAXIMUM_PITCH.get(), Config.EMILY_TAKEOFF_RPM.get(), Config.EMILY_MAXIMUM_RPM.get(),
                Config.EMILY_IDLE_RPM.get(), Config.EMILY_PROPELLER_ACCELERATION.get(), Config.EMILY_PROPELLER_DECELERATION.get());
    }

    // ------------------------------------------------------------------ for her renderer

    public float getNosePitch(float partialTick) {
        return Mth.lerp(partialTick, this.pitchO, this.pitch);
    }

    /** Leaning to the right: positive. */
    public float getBank(float partialTick) {
        return Mth.lerp(partialTick, this.bankO, this.bank);
    }

    public float getFlap(float partialTick) {
        return Mth.lerp(partialTick, this.flapO, this.flap);
    }

    /** Her rudder: 1 hard to the right, -1 to the left. */
    public float getSteer(float partialTick) {
        return Mth.lerp(partialTick, this.steerO, this.steer);
    }

    /** How far round propeller {@code i} has turned (degrees, going on past 360). */
    public double getPropellerAngle(int i, float partialTick) {
        return Mth.lerp(partialTick, this.phaseO[i], this.phase[i]);
    }

    /** (Client) how fast they're drawn turning. */
    public float getDrawnRPM() {
        return this.rpm;
    }

    // ------------------------------------------------------------------ where things are on her

    /** A point on her ({@code local}: to starboard, up, forward; blocks), as she turns, pitches and leans now. */
    public Vec3 at(Vec3 local) {
        return level().isClientSide ? at(local, position(), getYRot(), this.pitch, this.bank)
                : at(local, position(), getYRot(), this.flight.pitch, this.flight.bank);
    }

    /** The same, as she's drawn {@code partialTick} through this tick. */
    public Vec3 at(Vec3 local, float partialTick) {
        return at(local, getPosition(partialTick), Mth.rotLerp(partialTick, this.yRotO, getYRot()), getNosePitch(partialTick), getBank(partialTick));
    }

    static Vec3 at(Vec3 local, Vec3 base, float yaw, double pitch, double bank) {
        double up = local.y - PIVOT_UP;
        double fore = local.z - PIVOT_FORWARD;
        double b = Math.toRadians(bank);
        double side = local.x * Math.cos(b) + up * Math.sin(b);
        up = up * Math.cos(b) - local.x * Math.sin(b);
        double p = Math.toRadians(pitch);
        double y = up * Math.cos(p) + fore * Math.sin(p) + PIVOT_UP;
        fore = fore * Math.cos(p) - up * Math.sin(p) + PIVOT_FORWARD;
        double sin = Math.sin(Math.toRadians(yaw));
        double cos = Math.cos(Math.toRadians(yaw));
        return new Vec3(base.x - sin * fore - cos * side, base.y + y, base.z + cos * fore - sin * side);
    }

    /**
     * How many of her points would be in a solid block with her at {@code base}, turned to {@code yaw} (stopping at
     * {@code enough}).
     */
    private int blocked(Vec3 base, float yaw, double pitch, double bank, int enough) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int n = 0;
        for (Vec3 point : SOLID) {
            Vec3 p = at(point, base, yaw, pitch, bank);
            pos.set(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
            BlockState state = level().getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(level(), pos);
            if (!shape.isEmpty() && shape.max(Direction.Axis.Y) > 0.25 && ++n >= enough) {     // (lily pads don't count)
                return n;
            }
        }
        return n;
    }

    /** Whether there's room for her at {@code base}, level, heading {@code yaw}: nothing solid anywhere along her. */
    public boolean fits(Vec3 base, float yaw) {
        return blocked(base, yaw, 0.0, 0.0, 1) == 0;
    }

    /** Whether her hull and both her floats would be over water, resting at {@code base}. */
    public boolean floatsAt(Vec3 base, float yaw) {
        for (double[] spot : FLOATS_AT) {
            Vec3 p = at(new Vec3(spot[0], 0.0, spot[1]), base, yaw, 0.0, 0.0);
            double surface = waterSurface(p.x, p.z, base.y);
            if (Double.isNaN(surface) || Math.abs(surface - DRAFT - base.y) > 0.5) {
                return false;
            }
        }
        return true;
    }

    /** The height of the water's surface at (x, z), within a few blocks of {@code y}; NaN: none. */
    public double waterSurface(double x, double z, double y) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int top = Mth.floor(y) + 5;
        for (int by = top; by >= Mth.floor(y) - 4; by--) {
            FluidState fluid = level().getFluidState(pos.set(bx, by, bz));
            if (fluid.is(FluidTags.WATER)) {
                return by + fluid.getHeight(level(), pos);
            }
        }
        return Double.NaN;
    }

    // ------------------------------------------------------------------ flying her

    /** From the pilot's client (network.EmilyPacket): whether they're looking about freely. Anyone else's is ignored. */
    public void setFreeLook(Player from, boolean looking) {
        if (from == getPilot()) {
            this.freeLook = looking;
        }
    }

    /** From the pilot's client (network.EmilyPacket): her cruise control on to its next setting, then off. Anyone else's is ignored. */
    public void nextCruise(Player from) {
        if (from != getPilot()) {
            return;
        }
        int percent = EmilyFlight.nextCruise(getCruise());
        this.flight.cruise = percent / 100.0;
        this.entityData.set(DATA_CRUISE, percent);
        String key = "message.godzillaminusone.emily.cruise";
        from.displayClientMessage(percent == 0 ? Component.translatable(key + "_off")
                : Component.translatable(key, percent, String.format(java.util.Locale.ROOT, "%.0f", this.flight.cruiseSpeed())), true);
    }

    /** For the game tests and the in-game checks (server side): flown with nobody at the controls, as these keys would. */
    public void autopilot(boolean power, boolean brake, double turn, double nose) {
        this.auto = true;
        this.autoPower = power;
        this.autoBrake = brake;
        this.autoTurn = turn;
        this.autoNose = nose;
    }

    public EmilyFlight flight() {
        return this.flight;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            fly(level);
            if (!position().equals(this.stampedAt)) {
                this.stampedAt = position();
                this.entityData.set(DATA_TICK, this.tickCount);
            }
        } else {
            follow();
        }
        for (EmilyPart part : this.parts) {
            part.follow();
        }
    }

    /**
     * Just sat down at the controls, his W does nothing for this long (ticks): held from walking up to her, it isn't him
     * taking off (which would have Godzilla after her, and nothing calls him off: EmilyChaseController).
     */
    private static final int SETTLES = 20;
    private int settling;

    private void fly(ServerLevel level) {
        if ((this.tickCount + getId()) % 20 == 0) {
            EmilyChaseController.watch(level, this);
        }
        if (this.leftAlone > 0) {
            this.leftAlone--;
        }
        if (this.seized) {
            syncFlight();
            return;                         // (in Godzilla's jaws: he moves her)
        }
        if (this.floating > 0) {
            this.floating--;
            syncFlight();
            return;                         // (in King Ghidorah's anti-gravity beam: it does)
        }
        trim();
        Player pilot = getPilot();
        if (pilot != this.lastPilot) {
            this.lastPilot = pilot;
            this.freeLook = false;
            this.nose = 0.0;
            this.settling = this.flight.speed < 0.5 ? SETTLES : 0;       // (not one taking over from another as she flies)
        }
        boolean power = this.autoPower;
        boolean brake = this.autoBrake;
        double turn = this.autoTurn;
        boolean manned = pilot != null || this.auto;
        if (pilot != null) {
            // (his keys, as the game sends any passenger's; nobody else's are looked at)
            power = pilot.zza > 0.01F && this.settling <= 0;
            brake = pilot.zza < -0.01F;
            turn = Math.abs(pilot.xxa) < 0.01F ? 0.0 : -Math.signum(pilot.xxa);
            if (this.settling > 0) {
                this.settling--;
            }
            if (!this.freeLook) {
                this.nose = -pilot.getXRot();
            }
        } else if (this.auto) {
            this.nose = this.autoNose;
        }

        // the water under her: her hull carries her, her floats keep her level
        double hull = 0.0;
        int wet = 0;
        double[] surface = new double[FLOATS_AT.length];
        for (int i = 0; i < FLOATS_AT.length; i++) {
            Vec3 p = at(new Vec3(FLOATS_AT[i][0], 0.0, FLOATS_AT[i][1]), position(), getYRot(), 0.0, 0.0);
            surface[i] = waterSurface(p.x, p.z, getY());
            if (i < 3 && !Double.isNaN(surface[i])) {
                hull += surface[i];
                wet++;
            }
        }
        double gap = wet >= 2 ? getY() + DRAFT - hull / wet : 1000.0;
        if (wet >= 2) {
            this.waterline = hull / wet;
        }
        double falling = this.flight.vy;
        double fast = this.flight.speed;
        double rpmBefore = this.flight.rpm;
        if (this.flight.step(power, brake, turn, this.nose, gap, this.aground ? 0.0 : groundBelow(level), manned)) {
            touchDown(level, -falling, fast);
        }
        if (this.flight.isOnWater() && !Double.isNaN(surface[3]) && !Double.isNaN(surface[4])) {
            // (the water higher under one float than the other: she leans away from it)
            double lean = Math.toDegrees(Math.atan2(surface[3] - surface[4], 29.0));
            this.flight.bank = Mth.lerp(0.2, this.flight.bank, lean);
        }
        if (rpmBefore < 1.0 && this.flight.rpm >= 1.0) {
            engineSound(level, ModSounds.EMILY_ENGINE_START.get());
        } else if (rpmBefore >= 300.0 && this.flight.rpm < 300.0) {
            engineSound(level, ModSounds.EMILY_SHUTDOWN.get());
        }

        move(level);
        if (isRemoved()) {
            return;
        }
        syncFlight();
        if (getWobble() > 0) {
            this.entityData.set(DATA_WOBBLE, getWobble() - 1);
        }
        this.knocked = Math.max(0.0F, this.knocked - 1.0F);
    }

    private void syncFlight() {
        this.entityData.set(DATA_YAW, getYRot());
        EmilyFlight.State state = this.flight.state();
        this.entityData.set(DATA_ON_WATER, this.flight.isOnWater());
        this.entityData.set(DATA_FLYING, this.flight.flying);
        this.entityData.set(DATA_CRUISE, getCruise());
        boolean changed = state.ordinal() != this.entityData.get(DATA_STATE);
        this.entityData.set(DATA_STATE, state.ordinal());
        if (changed || this.tickCount % 2 == 0) {
            // (every other tick, and only what's changed: the clients ease between)
            sync(DATA_SPEED, this.flight.speed, 0.02);
            sync(DATA_RPM, this.flight.rpm, 0.5);
            sync(DATA_THROTTLE, this.flight.throttle, 0.01);
            sync(DATA_PITCH, this.flight.pitch, 0.05);
            sync(DATA_BANK, this.flight.bank, 0.05);
            sync(DATA_FLAP, this.flight.flap, 0.1);
            sync(DATA_STEER, this.flight.steer, 0.01);
            sync(DATA_CLIMB, this.flight.vy, 0.002);
        }
    }

    // ------------------------------------------------------------------ Godzilla after her (EmilyChaseController)

    /** How long her own figures take to come back after a chase (ticks). */
    private static final int LABOUR_OUT = 60;
    @Nullable
    private EmilyChaseController chase;
    /** Her figures while he's after her; then on the way back from them for {@link #LABOUR_OUT} ticks. */
    @Nullable
    private EmilyChasePlan labour;
    private int labourLeft;
    private double labouredAir;
    private boolean seized;
    private int leftAlone;
    private double waterline = Double.NaN;

    @Nullable
    public EmilyChaseController chase() {
        return this.chase;
    }

    /** He's after her, or lying in wait; null: he isn't any more, and she's let go of, and flies as she always does. */
    void setChase(@Nullable EmilyChaseController chase) {
        this.chase = chase;
        if (chase == null) {
            this.seized = false;
            if (this.labour != null) {
                this.labouredAir = this.labour.settings.airAcceleration();
                this.labour = null;
                this.labourLeft = LABOUR_OUT;
            }
        }
    }

    /** Taking off with him after her: longer in the water, slower to climb away. */
    void labour(EmilyChasePlan plan) {
        this.labour = plan;
    }

    /** She's got away from him, and flies as she always does, a little at a time; but not while she's still on the water. */
    void unlabour() {
        if (this.labour != null && this.flight.flying) {
            this.labouredAir = this.labour.settings.airAcceleration();
            this.labour = null;
            this.labourLeft = LABOUR_OUT;
        }
    }

    /** Not to be lain in wait for again for {@code ticks}: there's nowhere to, where she is. */
    void leaveAlone(int ticks) {
        this.leftAlone = ticks;
    }

    /** Her figures: her own, but with him after her, and for a little after. */
    private void trim() {
        EmilyFlight.Settings own = settings();
        if (this.labour != null) {
            this.flight.settings = this.labour.settings;
            this.flight.climbPitch = this.labour.climbPitch;
            this.flight.climbTicks = this.labour.climbTicks;
            return;
        }
        if (this.labourLeft > 0) {
            this.labourLeft--;
            own = own.laboured(own.takeoffTicks(), Mth.lerp(this.labourLeft / (double) LABOUR_OUT, own.airAcceleration(), this.labouredAir));
        }
        this.flight.settings = own;
        if (!this.flight.flying || this.flight.climb <= -40) {
            this.flight.climbPitch = EmilyFlight.CLIMB_PITCH;   // (still in the climb he had her in: that's seen out)
            this.flight.climbTicks = EmilyFlight.CLIMB_TICKS;
        }
    }

    /** Whether there's a player aboard, in any seat. */
    public boolean isCrewed() {
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player player && player.isAlive()) {
                return true;
            }
        }
        return false;
    }

    /** At rest on the water (bobbing, drifting, her engines turning over: all the same), and not just been left alone. */
    public boolean isParked() {
        return this.flight.isOnWater() && this.flight.speed < 0.5 && this.leftAlone <= 0 && !Double.isNaN(this.waterline);
    }

    /** Whether she's in Godzilla's jaws. */
    public boolean isSeized() {
        return this.seized;
    }

    /** The height of the water she's on, or was last. */
    public double waterline() {
        return Double.isNaN(this.waterline) ? getY() + DRAFT : this.waterline;
    }

    /** Where each part of her is now (server side: as she is, not as her parts were last put). */
    List<net.minecraft.world.phys.AABB> boxes() {
        return boxes(position(), getYRot(), this.flight.pitch, this.flight.bank);
    }

    /** Where {@code world} is on her (to starboard, up, forward): {@link #at} the other way round. */
    Vec3 on(Vec3 world) {
        double sin = Math.sin(Math.toRadians(getYRot()));
        double cos = Math.cos(Math.toRadians(getYRot()));
        double x = world.x - getX();
        double z = world.z - getZ();
        double fore = cos * z - sin * x - PIVOT_FORWARD;
        double side = -cos * x - sin * z;
        double y = world.y - getY() - PIVOT_UP;
        double p = Math.toRadians(this.flight.pitch);
        double up = y * Math.cos(p) - fore * Math.sin(p);
        double f = y * Math.sin(p) + fore * Math.cos(p);
        double b = Math.toRadians(this.flight.bank);
        return new Vec3(side * Math.cos(b) - up * Math.sin(b), side * Math.sin(b) + up * Math.cos(b) + PIVOT_UP, f + PIVOT_FORWARD);
    }

    /** He has her: her engines dying, going nowhere but where he takes her. */
    void seize() {
        this.seized = true;
        this.entityData.set(DATA_WOBBLE, 10);
        if (level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.NEUTRAL, 6.0F, 0.5F);
            engineSound(level, ModSounds.EMILY_SHUTDOWN.get());
        }
    }

    /** Ticks left of being held up in King Ghidorah's anti-gravity beam (it says so again each tick it has her). */
    private int floating;

    /** Floated along to {@code to} in his anti-gravity beam, all her way lost, rolling slowly. */
    public void floated(Vec3 to) {
        this.floating = 3;
        EmilyFlight f = this.flight;
        f.pitch = EmilyFlight.approach(f.pitch, 7.0 * Math.sin(this.tickCount * 0.05), 0.5);
        f.bank = EmilyFlight.approach(f.bank, 16.0 * Math.sin(this.tickCount * 0.035 + 1.0), 0.5);
        f.yawRate = 0.0;
        f.speed = EmilyFlight.approach(f.speed, 0.0, 0.5);
        f.throttle = EmilyFlight.approach(f.throttle, 0.0, 0.05);
        f.climb = -40;
        f.vy = to.y - getY();
        f.flying = true;
        setDeltaMovement(to.subtract(position()));
        put(to, getYRot());
    }

    /** Taken along in his jaws, {@code held} (a place on her) at {@code grip}, going {@code speed} blocks a second. */
    void dragged(Vec3 grip, Vec3 held, double speed, double pitch, double bank) {
        EmilyFlight f = this.flight;
        f.pitch = EmilyFlight.approach(f.pitch, pitch, 1.6);
        f.bank = EmilyFlight.approach(f.bank, bank, 1.6);
        f.yawRate = 0.0;
        f.speed = speed;
        f.throttle = EmilyFlight.approach(f.throttle, 0.0, 0.1);
        f.rpm = EmilyFlight.approach(f.rpm, 0.0, 30.0);
        f.climb = -40;
        Vec3 to = grip.subtract(at(held, Vec3.ZERO, getYRot(), f.pitch, f.bank));
        f.vy = to.y - getY();
        f.flying = true;
        setDeltaMovement(to.subtract(position()));
        put(to, getYRot());
    }

    /**
     * Broken up in his jaws (or, {@code destroyed} false, left with a tenth of her health and dead engines, on the water).
     * Whoever's aboard is thrown clear of him, onto the water; {@code lethal}: killed.
     */
    void bitten(GodzillaMinusZeroEntity by, double surface, boolean destroyed, boolean lethal) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        List<Entity> aboard = List.copyOf(getPassengers());
        this.seized = false;
        Vec3 c = position().add(0.0, 3.0, 0.0);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.GRAY_CONCRETE.defaultBlockState()), c.x, Math.max(c.y, surface + 1.0), c.z, 260, 5.0, 2.0, 5.0, 0.6);
        if (destroyed) {
            wreck(level);
        } else {
            ejectPassengers();
            this.entityData.set(DATA_HEALTH, Math.max(1.0F, Math.min(getHealth(), Config.EMILY_HEALTH.get().floatValue() * 0.1F)));
            this.entityData.set(DATA_WOBBLE, 10);
            this.flight.struck(0.1);
            this.flight.flying = false;
            this.flight.rpm = 0.0;
            this.flight.vy = 0.0;
            this.flight.pitch = 0.0;
            this.flight.bank = 0.0;
            this.leftAlone = 1200;
            put(new Vec3(getX(), Math.max(getY(), surface - 4.0), getZ()), getYRot());        // (she comes up by herself)
        }
        int i = 0;
        for (Entity who : aboard) {
            // (to either side of him, by turns: not in his mouth, nor under him)
            Vec3 out = Vec3.directionFromRotation(0.0F, by.getYRot() + (i % 2 == 0 ? 90.0F : -90.0F)).scale(17.0 + 2.0 * i);
            i++;
            Vec3 to = new Vec3(c.x + out.x, surface + 0.2, c.z + out.z);
            BlockPos at = BlockPos.containing(to);
            if (level.hasChunkAt(at) && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                who.teleportTo(to.x, to.y, to.z);
            }
            who.fallDistance = 0.0F;
            if (who instanceof LivingEntity living) {
                // (badly hurt, but never killed by it, unless it's to be lethal)
                float hurt = lethal ? 1000.0F : Math.min(living.getMaxHealth() * 0.5F, living.getHealth() - 1.0F);
                if (hurt > 0.0F) {
                    living.hurt(by.damageSources().mobAttack(by), hurt);
                }
            }
        }
    }

    private void sync(EntityDataAccessor<Float> data, double value, double by) {
        float now = this.entityData.get(data);
        if (Math.abs(now - value) >= by || value == 0.0 && now != 0.0F) {
            this.entityData.set(data, (float) value);
        }
    }

    private void engineSound(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
        level.playSound(null, getX(), getY() + 3.0, getZ(), sound, SoundSource.NEUTRAL, 5.0F, 1.0F);
    }

    /** How far her keel is over solid ground or water. */
    private double groundBelow(ServerLevel level) {
        BlockPos at = blockPosition();
        if (!level.hasChunkAt(at)) {
            return 1000.0;
        }
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        if (top <= getY() + 0.5) {
            return Math.max(0.0, getY() - top);
        }
        // (something over her: an arch, a cave)
        BlockPos.MutableBlockPos pos = at.mutable();
        for (int down = 0; down < 24; down++) {
            BlockState state = level.getBlockState(pos.setY(at.getY() - down - 1));
            if (!state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty()) {
                return getY() - (at.getY() - down);
            }
        }
        return 24.0;
    }

    /** Goes where her speed takes her, unless something solid's in the way of any of her. */
    private void move(ServerLevel level) {
        Vec3 v = Vec3.directionFromRotation(0.0F, getYRot()).scale(this.flight.speed / 20.0).add(0.0, this.flight.vy, 0.0);
        float yaw = getYRot() + (float) this.flight.yawRate;
        double pitch = this.flight.pitch;
        double bank = this.flight.bank;
        this.setDeltaMovement(v);
        if (v.lengthSqr() < 1.0E-8 && this.flight.yawRate == 0.0) {
            return;
        }
        Vec3 to = position().add(v);
        Vec3 ahead = to.add(v.multiply(8.0, 0.0, 8.0));
        if (!level.hasChunkAt(BlockPos.containing(to)) || !level.hasChunkAt(BlockPos.containing(ahead))) {
            return;             // (the world ahead isn't there yet: she waits for it, her engines running, her speed kept)
        }
        if (blocked(to, yaw, pitch, bank, 1) == 0) {
            this.aground &= v.y >= 0.0;
            put(to, yaw);
            return;
        }
        int now = blocked(position(), getYRot(), pitch, bank, Integer.MAX_VALUE);
        if (now > 0) {
            // (in something: built round her, or her nose or a wing swung into it as she lost her speed. She can work
            // herself out of it, or rise out of it; never on through it)
            if (blocked(to, yaw, pitch, bank, Integer.MAX_VALUE) < now) {
                put(to, yaw);
                return;
            }
            Vec3 up = position().add(0.0, v.y, 0.0);
            if (v.y > 0.0 && blocked(up, getYRot(), pitch, bank, Integer.MAX_VALUE) <= now) {
                put(up, getYRot());
            }
        }
        Vec3 level0 = position().add(v.x, 0.0, v.z);
        if (this.flight.yawRate != 0.0 && blocked(to, getYRot(), pitch, bank, 1) == 0) {
            put(to, getYRot());                     // (only her turning was in the way)
            this.flight.yawRate = 0.0;
            return;
        }
        if (v.y != 0.0 && blocked(level0, getYRot(), pitch, bank, 1) == 0) {
            // down on solid ground (or up against something): she slides along it
            struck(level, Math.abs(v.y) * 20.0 + this.flight.speed * 0.25);
            if (v.y < 0.0) {
                this.flight.flying = false;
                this.flight.climb = 0;
                this.aground = true;
            }
            this.flight.vy = 0.0;
            if (!isRemoved()) {
                put(level0, getYRot());
            }
            return;
        }
        struck(level, this.flight.speed);
        this.flight.struck(0.1);
        this.flight.yawRate = 0.0;
        Vec3 down = position().add(0.0, v.y, 0.0);
        if (!isRemoved() && v.y != 0.0 && blocked(down, getYRot(), pitch, bank, 1) == 0) {
            put(down, getYRot());
        } else {
            this.aground |= v.y < 0.0;
            this.flight.vy = 0.0;
        }
    }

    private void put(Vec3 to, float yaw) {
        setPos(to.x, to.y, to.z);
        setYRot(Mth.wrapDegrees(yaw));
    }

    /** Down on the water: a great splash (its spray: client.EmilyEffects), and hurt if she came down hard. */
    private void touchDown(ServerLevel level, double falling, double speed) {
        double force = Mth.clamp(speed / 24.0 * 0.6 + falling * 2.0, 0.2, 1.6);
        level.playSound(null, getX(), getY(), getZ(), ModSounds.EMILY_WATER_LANDING.get(), SoundSource.NEUTRAL, (float) (4.0 * force), 1.0F);
        if (falling > 0.5) {
            harm(level, (falling - 0.5) * 20.0 * 6.0);
        }
    }

    /** Runs into something at {@code speed} blocks a second. */
    private void struck(ServerLevel level, double speed) {
        if (speed < 6.0) {
            return;
        }
        level.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, SoundSource.NEUTRAL, 3.0F, 0.6F);
        this.entityData.set(DATA_WOBBLE, 10);
        harm(level, (speed - 6.0) * 2.5);
    }

    private void harm(ServerLevel level, double amount) {
        damage(level, (float) (amount * Config.EMILY_COLLISION_DAMAGE.get()));
    }

    private void damage(ServerLevel level, float amount) {
        if (amount <= 0.0F || isInvulnerable()) {
            return;
        }
        this.entityData.set(DATA_HEALTH, Math.max(0.0F, getHealth() - amount));
        if (getHealth() <= 0.0F) {
            wreck(level);
        }
    }

    /** She blows up (nothing round her is broken); whoever was aboard is thrown clear. */
    private void wreck(ServerLevel level) {
        ejectPassengers();
        Vec3 c = position().add(0.0, 3.0, 0.0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 4, 4.0, 1.5, 4.0, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 120, 6.0, 2.0, 6.0, 0.05);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 6.0F, 0.7F);
        discard();
    }

    // ------------------------------------------------------------------ on everyone's screen

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.track.told(new Vec3(x, y, z));
    }

    /** (The server sends where she is first, and this right after it, in the same tick.) */
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_TICK.equals(key) && level().isClientSide) {
            this.track.stamped(this.entityData.get(DATA_TICK));
        }
    }

    /** (Client) carried on by her speed between the server's updates, and eased to where it has her. */
    private void follow() {
        float turn = Mth.wrapDegrees(this.entityData.get(DATA_YAW) - getYRot());
        setYRot(getYRot() + (Math.abs(turn) > 45.0F || this.tickCount < 2 ? turn : turn * 0.4F));
        while (getYRot() - this.yRotO >= 180.0F) {
            this.yRotO += 360.0F;
        }
        while (getYRot() - this.yRotO < -180.0F) {
            this.yRotO -= 360.0F;
        }
        Vec3 v = getAircraftVelocity();
        Vec3 to = this.track.next(position(), v);
        setPos(to.x, to.y, to.z);
        setDeltaMovement(v);
        this.pitchO = this.pitch;
        this.bankO = this.bank;
        this.flapO = this.flap;
        this.steerO = this.steer;
        this.pitch += (this.entityData.get(DATA_PITCH) - this.pitch) * 0.4F;
        this.bank += (this.entityData.get(DATA_BANK) - this.bank) * 0.35F;
        this.flap += (this.entityData.get(DATA_FLAP) - this.flap) * 0.4F;
        this.steer += (this.entityData.get(DATA_STEER) - this.steer) * 0.4F;
        this.rpm += (this.entityData.get(DATA_RPM) - this.rpm) * 0.4F;
        if (this.rpm < 0.5F && this.entityData.get(DATA_RPM) == 0.0F) {
            this.rpm = 0.0F;
        }
        for (int i = 0; i < PROPELLERS; i++) {
            // (each on its own: started one after another, a hair's difference between them)
            double turned = this.rpm * 0.3 * (1.0 + 0.004 * (i - 1.5));
            this.phaseO[i] = this.phase[i];
            this.phase[i] += turned;
            if (this.phase[i] > 36000.0) {
                this.phase[i] -= 36000.0;
                this.phaseO[i] -= 36000.0;
            }
        }
    }

    // ------------------------------------------------------------------ her crew

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!canAddPassenger(player)) {
            player.displayClientMessage(Component.translatable("message.godzillaminusone.emily.full"), true);
            return InteractionResult.CONSUME;
        }
        if (player.startRiding(this)) {
            int seat = getPassengers().indexOf(player);
            player.displayClientMessage(Component.translatable("message.godzillaminusone.emily.seat_" + Mth.clamp(seat, 0, SEATS.length - 1)), true);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && getPassengers().size() < Math.min(SEATS.length, Config.EMILY_CAPACITY.get());
    }

    /** (Nobody's client moves her: the server does, by the pilot's keys.) */
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return SEATS[0].y;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        int seat = getPassengers().indexOf(passenger);
        if (seat >= 0) {
            Vec3 at = at(SEATS[Math.min(seat, SEATS.length - 1)]);
            move.accept(passenger, at.x, at.y, at.z);
        }
    }

    /** Out of her door, onto the water beside her (or whatever's solid there); in the air, clear of her. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (double side : new double[] {2.6, -2.6}) {
            Vec3 at = at(new Vec3(side, 1.2, 5.6), position(), getYRot(), 0.0, 0.0);
            double surface = waterSurface(at.x, at.z, getY());
            at = new Vec3(at.x, Double.isNaN(surface) ? at.y : surface, at.z);
            if (level().noCollision(passenger, passenger.getBoundingBox().move(at.subtract(passenger.position())))) {
                return at;
            }
        }
        return at(new Vec3(0.0, 6.2, 3.0), position(), getYRot(), 0.0, 0.0);
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!level().isClientSide && passenger instanceof LivingEntity living) {
            // (the server still has the keys he held on whatever he last rode, till his client next sends them)
            living.zza = 0.0F;
            living.xxa = 0.0F;
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        passenger.fallDistance = 0.0F;
    }

    // ------------------------------------------------------------------ struck

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isInvulnerableTo(source) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_DROWNING)) {
            return false;
        }
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return true;
        }
        if (source.getEntity() != null && hasPassenger(source.getEntity())) {
            return false;
        }
        if (this.struckAt == this.tickCount && amount <= this.struckBy) {
            return true;
        }
        float more = this.struckAt == this.tickCount ? amount - this.struckBy : amount;
        this.struckAt = this.tickCount;
        this.struckBy = amount;
        this.entityData.set(DATA_WOBBLE, 10);
        markHurt();
        if (source.getDirectEntity() instanceof Player player && getPassengers().isEmpty()) {
            // (nobody aboard: a few blows and she's back in her item, as a boat is)
            boolean creative = player.getAbilities().instabuild;
            this.knocked += more * 10.0F;
            if (creative || this.knocked > 60.0F) {
                if (!creative && level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                    spawnAtLocation(ModItems.EMILY.get());
                }
                discard();
            }
            return true;
        }
        damage(level, more);
        return true;
    }

    @Override
    public boolean isPickable() {
        return false;       // (her parts are)
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.EMILY.get());
    }

    /** (Her box is far bigger than she is: the water under her is looked at by {@link #fly}, not all through it.) */
    @Override
    protected boolean updateInWaterStateAndDoFluidPushing() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** (client) Drawn this frame already: see EmilyUnbuilt. */
    public boolean drawn;

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 320.0 * 320.0;
    }

    // ------------------------------------------------------------------ saved

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.flight.speed = Math.max(0.0, tag.getDouble("Speed"));
        this.flight.rpm = Math.max(0.0, tag.getDouble("RPM"));
        this.flight.pitch = tag.getDouble("NosePitch");
        this.flight.bank = tag.getDouble("Bank");
        this.flight.vy = tag.getDouble("Climb");
        this.flight.flap = tag.getDouble("Flap");
        this.flight.throttle = tag.getDouble("Throttle");
        this.flight.cruise = Mth.clamp(tag.getInt("Cruise"), 0, 100) / 100.0;
        this.flight.flying = tag.getBoolean("Flying");
        this.flight.landing = tag.getBoolean("Landing");
        this.flight.climb = tag.contains("ClimbTicks") ? tag.getInt("ClimbTicks") : -EmilyFlight.CLIMB_TICKS;
        if (tag.contains("Health")) {
            this.healthKnown = true;
            this.entityData.set(DATA_HEALTH, tag.getFloat("Health"));
        }
        this.entityData.set(DATA_YAW, getYRot());
        this.entityData.set(DATA_FLYING, this.flight.flying);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("Speed", this.flight.speed);
        tag.putDouble("RPM", this.flight.rpm);
        tag.putDouble("NosePitch", this.flight.pitch);
        tag.putDouble("Bank", this.flight.bank);
        tag.putDouble("Climb", this.flight.vy);
        tag.putDouble("Flap", this.flight.flap);
        tag.putDouble("Throttle", this.flight.throttle);
        tag.putInt("Cruise", getCruise());
        tag.putBoolean("Flying", this.flight.flying);
        tag.putBoolean("Landing", this.flight.landing);
        tag.putInt("ClimbTicks", this.flight.climb);
        tag.putFloat("Health", getHealth());
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide) {
            this.entityData.set(DATA_YAW, getYRot());
            if (!this.healthKnown) {
                this.healthKnown = true;
                this.entityData.set(DATA_HEALTH, Config.EMILY_HEALTH.get().floatValue());
            }
        }
        for (EmilyPart part : this.parts) {
            part.follow();
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // (her propellers, flaps, ailerons, elevators and rudder are turned by client.render.EmilyRenderer, by what she's doing)
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
