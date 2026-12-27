package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.compat.Shapes;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Where King Ghidorah's blue anti-gravity beams strike, gravity's gone: for as long as he holds them there, everything
 * within {@link #radius} blocks floats up into the air, wrapped in twisting blue light: creatures, players, Godzilla,
 * vehicles with whoever's in them, and the street and the buildings themselves, torn loose piece by piece
 * ({@link LiftedBlocksEntity}). Then he slams all of it down.
 *
 * <p>What his beams are on (his target) he hauls up himself ({@link KingGhidorahEntity}'s lift); the rest is this
 * one's. A vehicle's flight is worked out from how long it's been held ({@link #along}), the same on both sides: the
 * client of whoever drives one moves it (as it always does), and the server moves the others.
 */
public class AntiGravityFieldEntity extends Entity implements IEntityAdditionalSpawnData {
    /** How long it lasts at most, held (ticks), and how long what's come out of it may take to come down. */
    private static final int LONGEST = 400;
    private static final int COMES_DOWN = 100;
    /** How many pieces of the street it tears loose a tick. */
    private static final int PIECES_A_TICK = 6;
    /** How tall a building it takes all of: a tower taller than this keeps its top (blocks over the ground). */
    private static final int TALLEST = 96;
    /** How far up a creature floats at least and at most (blocks). */
    private static final double LOWEST = 12.0;
    private static final double HIGHEST = 28.0;

    /** How long it had been there when he let go (ticks), or -1: he's holding it. */
    private static final EntityDataAccessor<Integer> DATA_LET_GO = SynchedEntityData.defineId(AntiGravityFieldEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLAMMED = SynchedEntityData.defineId(AntiGravityFieldEntity.class, EntityDataSerializers.BOOLEAN);
    /** The vehicles in it: {"Held": [{Id, X, Y, Z, Up, At}]}. */
    private static final EntityDataAccessor<CompoundTag> DATA_HELD = SynchedEntityData.defineId(AntiGravityFieldEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private float radius = 24.0F;
    private int age;
    /** Whose it is (their entity id). */
    private int ownerId = -1;

    // (server)
    @Nullable
    private LivingEntity owner;
    @Nullable
    private Entity primary;
    private BooleanSupplier holding = () -> false;
    private boolean lifts;
    private final List<Piece> toTear = new ArrayList<>();
    private int torn;
    private final List<LiftedBlocksEntity> pieces = new ArrayList<>();
    private final Map<Entity, Double> creatures = new HashMap<>();
    private final Set<Entity> comingDown = new HashSet<>();

    /** A vehicle held: where it was, how high it floats over that, and since when (this one's age). */
    private record Held(int id, Vec3 from, double up, int at) {
    }

    private final List<Held> vehicles = new ArrayList<>();
    private CompoundTag vehiclesFrom = new CompoundTag();

    /** A piece of the world it's going to tear loose: its lowest corner, how high it's to float, and whether it's the ground itself. */
    private record Piece(BlockPos corner, float height, double order, boolean street) {
    }

    public AntiGravityFieldEntity(EntityType<? extends AntiGravityFieldEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    /**
     * Server side: gravity goes round {@code at}, for as long as {@code holding} says ({@link #slam} ends it).
     *
     * @param primary what his beams are on (he hauls it up himself), or null
     * @param lifts   whether it tears up blocks (he may break them: and antiGravityLiftsBlocks)
     */
    public static AntiGravityFieldEntity open(ServerLevel level, LivingEntity owner, @Nullable Entity primary, Vec3 at, boolean lifts,
                                              BooleanSupplier holding) {
        AntiGravityFieldEntity field = ModEntities.ANTI_GRAVITY_FIELD.get().create(level);
        Vec3 ground = groundUnder(level, at);
        field.setPos(ground);
        field.owner = owner;
        field.ownerId = owner.getId();
        field.primary = primary != null && isVehicle(primary) ? null : primary;
        field.holding = holding;
        field.radius = Config.ANTI_GRAVITY_RADIUS.get().floatValue();
        field.lifts = lifts && Config.ANTI_GRAVITY_LIFTS_BLOCKS.get();
        level.addFreshEntity(field);
        if (field.lifts) {
            field.plan(level);
        }
        level.playSound(null, ground.x, ground.y, ground.z, net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, field.getSoundSource(), 12.0F, 0.5F);
        ModNetwork.shake(level, ground, 90.0, 0.8F, 2.5F);
        return field;
    }

    /** The ground under a point (or the point itself, with none within 48 blocks). */
    private static Vec3 groundUnder(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        for (int i = 0; i < 48; i++) {
            BlockState state = level.getBlockState(p);
            if (!state.getCollisionShape(level, p).isEmpty() || !state.getFluidState().isEmpty()) {
                return new Vec3(at.x, p.getY() + 1.0, at.z);
            }
            p.move(0, -1, 0);
        }
        return at;
    }

    public float radius() {
        return this.radius;
    }

    public int ownerId() {
        return this.ownerId;
    }

    public boolean isLetGo() {
        return this.entityData.get(DATA_LET_GO) >= 0;
    }

    /** (Client) whose each is, by their entity id. */
    private static final Map<Integer, AntiGravityFieldEntity> SEEN = new HashMap<>();

    /** (Client) what the anti-gravity beams of a player playing as him are on: the middle of what's floating, or null. */
    @Nullable
    static Vec3 heldBy(int owner) {
        AntiGravityFieldEntity field = SEEN.get(owner);
        if (field == null) {
            return null;
        }
        if (field.isRemoved() || field.isLetGo()) {
            SEEN.remove(owner);
            return null;
        }
        return field.position().add(0.0, 2.0 + 12.0 * LiftedBlocksEntity.risen(field.age), 0.0);
    }

    /** (Client) how long it's been there, and how long since he let go (0: he hasn't), between ticks. */
    public float age(float partialTick) {
        return this.age - 1 + partialTick;
    }

    public float sinceLetGo(float partialTick) {
        int at = this.entityData.get(DATA_LET_GO);
        return at < 0 ? 0.0F : Math.max(0.0F, age(partialTick) - at);
    }

    /** How many pieces of the street it's torn loose (game tests, the harness), and which are still up. */
    public int torn() {
        return this.torn;
    }

    /** The vehicles in it (game tests, the harness). */
    public int vehiclesHeld() {
        return this.vehicles.size();
    }

    // ------------------------------------------------------------------ over

    /** He slams down everything in it. */
    public void slam() {
        letGo(true);
    }

    private void letGo(boolean slam) {
        if (isLetGo() || !(level() instanceof ServerLevel level)) {
            return;
        }
        this.entityData.set(DATA_SLAMMED, slam);
        this.entityData.set(DATA_LET_GO, this.age);
        this.toTear.clear();
        for (LiftedBlocksEntity piece : this.pieces) {
            piece.letGo(slam);
        }
        for (Entity e : this.creatures.keySet()) {
            if (!e.isAlive() || e.isPassenger()) {
                continue;
            }
            if (e instanceof GodzillaEntity godzilla) {
                godzilla.hurlDown();
                e.setDeltaMovement(0.0, -GodzillaEntity.HURLED_SPEED, 0.0);
            } else {
                e.setDeltaMovement(e.getDeltaMovement().multiply(0.5, 0.0, 0.5).add(0.0, slam ? -2.0 : -0.2, 0.0));
            }
            e.hurtMarked = true;
            if (slam) {
                this.comingDown.add(e);
            }
        }
        if (this.primary != null && this.primary.isAlive() && slam) {
            this.comingDown.add(this.primary);
        }
        this.creatures.clear();
        if (slam) {
            level.playSound(null, getX(), getY() + 10.0, getZ(), ModSounds.GODZILLA_STOMP.get(), getSoundSource(), 24.0F, 0.7F);
        }
    }

    // ------------------------------------------------------------------ every tick

    @Override
    public void tick() {
        super.tick();
        this.age++;
        if (!(level() instanceof ServerLevel level)) {
            SEEN.put(this.ownerId, this);
            EffectHooks.antiGravity.tick(this);
            return;
        }
        if (!isLetGo() && (!this.holding.getAsBoolean() || this.age > LONGEST)) {
            letGo(false);
        }
        if (!isLetGo()) {
            tearLoose(level);
            haul(level);
        }
        moveVehicles(level);
        land(level);
        if (isLetGo() && this.age - this.entityData.get(DATA_LET_GO) > COMES_DOWN) {
            discard();
        }
    }

    // ------------------------------------------------------------------ the street

    /**
     * What it's going to tear loose: the buildings (and trees) within its radius, all of them, four blocks by four by
     * four, the higher the piece the higher it floats; and some of the ground between them, two blocks thick.
     */
    private void plan(ServerLevel level) {
        BlockPos c = blockPosition();
        int s = LiftedBlocksEntity.SIZE;
        int cells = Mth.ceil(this.radius / s);
        for (int i = -cells; i < cells; i++) {
            for (int j = -cells; j < cells; j++) {
                int x0 = c.getX() + i * s;
                int z0 = c.getZ() + j * s;
                double out = Math.hypot(x0 + s / 2.0 - getX(), z0 + s / 2.0 - getZ());
                if (out > this.radius || !level.isLoaded(new BlockPos(x0, c.getY(), z0)) || !level.isLoaded(new BlockPos(x0 + s, c.getY(), z0 + s))) {
                    continue;
                }
                int ground = Integer.MIN_VALUE;
                int top = Integer.MIN_VALUE;
                for (int x = x0; x < x0 + s; x++) {
                    for (int z = z0; z < z0 + s; z++) {
                        int high = Math.min(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, c.getY() + TALLEST);
                        ground = Math.max(ground, ground(level, x, z, high, c.getY() - 8));
                        top = Math.max(top, high);
                    }
                }
                if (ground == Integer.MIN_VALUE || ground > c.getY() + 10) {
                    continue;       // (a hole; or rock overhead: under the ground)
                }
                int layers = Mth.clamp((top - ground + s - 1) / s, 0, TALLEST / s);
                for (int k = 0; k < layers; k++) {
                    float height = (float) (6.0 + 5.0 * Math.min(k, 9) + this.random.nextDouble() * 7.0);
                    this.toTear.add(new Piece(new BlockPos(x0, ground + 1 + k * s, z0), height, out + 0.5 * (layers - k), false));
                }
                if (this.random.nextFloat() < (layers > 0 ? 0.25F : 0.4F)) {
                    this.toTear.add(new Piece(new BlockPos(x0, ground - s + 1, z0), 3.0F + this.random.nextFloat() * 6.0F, out + 8.0, true));
                }
            }
        }
        this.toTear.sort(Comparator.comparingDouble(Piece::order));
        int most = Config.ANTI_GRAVITY_MAX_PIECES.get();
        if (this.toTear.size() > most) {
            this.toTear.subList(most, this.toTear.size()).clear();
        }
    }

    /** The ground's topmost block in a column, looking down from {@code high} (what's built on it isn't it). */
    private static int ground(ServerLevel level, int x, int z, int high, int low) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, high, z);
        for (; p.getY() >= low; p.move(0, -1, 0)) {
            BlockState state = level.getBlockState(p);
            if (Destruction.isGround(state) || state.getBlock() == Blocks.GRASS_BLOCK) {
                return p.getY();
            }
        }
        return Integer.MIN_VALUE;
    }

    private void tearLoose(ServerLevel level) {
        for (int n = 0; n < PIECES_A_TICK && !this.toTear.isEmpty(); ) {
            Piece piece = this.toTear.remove(0);
            LiftedBlocksEntity e = ModEntities.LIFTED_BLOCKS.get().create(level);
            e.tornFrom(this, this.owner, piece.corner(), piece.height(), this.random.nextFloat() * Mth.TWO_PI);
            int s = LiftedBlocksEntity.SIZE;
            for (int x = 0; x < s; x++) {
                for (int y = piece.street() ? s - 2 : 0; y < s; y++) {
                    for (int z = 0; z < s; z++) {
                        BlockPos p = piece.corner().offset(x, y, z);
                        BlockState state = level.getBlockState(p);
                        if (state.isAir() || !state.getFluidState().isEmpty() || !Destruction.canBreak(level, p, state, this.owner)) {
                            continue;
                        }
                        if (state.hasBlockEntity()) {
                            level.destroyBlock(p, true, this.owner);       // (a chest spills what's in it: that floats too)
                            continue;
                        }
                        e.set(x, y, z, state);
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
            if (e.count() == 0) {
                continue;
            }
            n++;
            level.addFreshEntity(e);
            this.pieces.add(e);
            this.torn++;
            if (this.torn % 3 == 1) {
                Vec3 at = e.position();
                level.playSound(null, at.x, at.y, at.z, e.made().get(0).getSoundType().getBreakSound(), getSoundSource(), 4.0F, 0.5F);
            }
        }
    }

    // ------------------------------------------------------------------ creatures and vehicles

    private AABB reach() {
        return new AABB(getX() - this.radius, getY() - 6.0, getZ() - this.radius, getX() + this.radius, getY() + 44.0, getZ() + this.radius);
    }

    /** What's floated along a path of its own ({@link #along}), whoever's driving it, not just thrown upwards. */
    static boolean isVehicle(Entity e) {
        return e instanceof Boat || e instanceof AbstractMinecart || e instanceof ShinseiMaruEntity || e instanceof EmilyEntity
                || e instanceof ShindenEntity || e instanceof TankEntity || e instanceof SearchlightEntity;
    }

    private boolean takes(Entity e) {
        if (e == this || e == this.owner || e == this.primary || e.isRemoved() || e.isSpectator() || e.isPassenger()
                || e instanceof KingGhidorahEntity || e instanceof GhidorahEntity || e instanceof ArmorStand) {
            return false;
        }
        if (e instanceof GodzillaEntity && this.owner instanceof KingGhidorahEntity) {
            return false;       // (Godzilla only when he's the one it's for: not caught in one at a building or a player)
        }
        if (e instanceof Player player && (player.getAbilities().flying || Shapes.ghidorahOf(player) != null)) {
            return false;
        }
        return isVehicle(e) || e instanceof LivingEntity || e instanceof ItemEntity || e instanceof PrimedTnt || e instanceof FallingBlockEntity;
    }

    private void haul(ServerLevel level) {
        if (this.age % 5 == 1) {
            for (Entity e : level.getEntities(this, reach(), this::takes)) {
                if (Math.hypot(e.getX() - getX(), e.getZ() - getZ()) > this.radius + e.getBbWidth() / 2.0) {
                    continue;
                }
                if (isVehicle(e)) {
                    hold(e);
                } else if (!this.creatures.containsKey(e)) {
                    double up = e instanceof GodzillaEntity ? HIGHEST : Mth.lerp(this.random.nextDouble(), LOWEST, HIGHEST);
                    this.creatures.put(e, e.getY() + up);
                }
            }
        }
        this.creatures.keySet().removeIf(e -> e.isRemoved() || !e.isAlive() || e.isPassenger());
        for (Map.Entry<Entity, Double> one : this.creatures.entrySet()) {
            Entity e = one.getKey();
            if (e instanceof GodzillaEntity godzilla) {
                godzilla.heldByLift();
            }
            // (up to where it floats, bobbing there; round the middle, slowly, and kept inside)
            double vy = Mth.clamp((one.getValue() + LiftedBlocksEntity.bob(this.age, e.getId()) - e.getY()) * 0.12, -0.3, 0.85);
            Vec3 in = new Vec3(getX() - e.getX(), 0.0, getZ() - e.getZ());
            double off = in.length();
            Vec3 round = off < 1.0 ? Vec3.ZERO : new Vec3(-in.z, 0.0, in.x).scale(0.07 / off);
            Vec3 back = off > this.radius * 0.8 ? in.scale(0.08 / off) : Vec3.ZERO;
            e.setDeltaMovement(round.add(back).add(0.0, vy, 0.0));
            e.hurtMarked = true;
            e.fallDistance = 0.0F;
            if (e instanceof LivingEntity living && this.owner != null && this.age % 20 == 0) {
                living.hurt(level.damageSources().indirectMagic(this.owner, this.owner), 1.0F);
            }
        }
    }

    private void hold(Entity e) {
        if (e instanceof EmilyEntity emily && emily.isSeized()) {
            return;         // (Godzilla has her)
        }
        for (Held held : this.vehicles) {
            if (held.id() == e.getId()) {
                return;
            }
        }
        double up = e instanceof ShinseiMaruEntity || e instanceof EmilyEntity ? 17.0 : 12.0 + this.random.nextInt(10);
        this.vehicles.add(new Held(e.getId(), e.position(), up, this.age));
        CompoundTag all = new CompoundTag();
        ListTag list = new ListTag();
        for (Held held : this.vehicles) {
            CompoundTag one = new CompoundTag();
            one.putInt("Id", held.id());
            one.putDouble("X", held.from().x);
            one.putDouble("Y", held.from().y);
            one.putDouble("Z", held.from().z);
            one.putDouble("Up", held.up());
            one.putInt("At", held.at());
            list.add(one);
        }
        all.put("Held", list);
        this.entityData.set(DATA_HELD, all);
    }

    /** Where a vehicle it holds is, {@code t} ticks into it: up, bobbing, drifting a little; then down again. */
    private Vec3 along(Held held, int t) {
        int letGo = this.entityData.get(DATA_LET_GO);
        double up = Math.max(0, (letGo < 0 ? t : Math.min(t, letGo)) - held.at());
        double k = LiftedBlocksEntity.risen(up);
        double y = held.from().y + held.up() * k + LiftedBlocksEntity.bob(up, held.id());
        if (letGo >= 0) {
            y -= LiftedBlocksEntity.fallen(t - letGo, this.entityData.get(DATA_SLAMMED));
        }
        return new Vec3(held.from().x + Math.sin(up * 0.03 + held.id()) * 1.5 * k, y, held.from().z + Math.cos(up * 0.025 + held.id()) * 1.5 * k);
    }

    /**
     * Moves the vehicles this side has the moving of: the server, those nobody's client does; a client, the one its
     * player drives ({@link #moveDriven}).
     */
    private void moveVehicles(ServerLevel level) {
        for (java.util.Iterator<Held> it = this.vehicles.iterator(); it.hasNext(); ) {
            Held held = it.next();
            Entity e = level.getEntity(held.id());
            if (e == null || e.isRemoved()) {
                it.remove();
                continue;
            }
            boolean ours = !(e.getControllingPassenger() instanceof Player) || e instanceof EmilyEntity;
            if (ours) {
                carry(e, along(held, this.age));
            }
            e.fallDistance = 0.0F;
            for (Entity aboard : e.getIndirectPassengers()) {
                aboard.fallDistance = 0.0F;
            }
            int letGo = this.entityData.get(DATA_LET_GO);
            if (letGo < 0 || this.age - letGo < 3) {
                continue;
            }
            // down: it's wrecked, if he slammed it
            AABB box = e.getBoundingBox();
            boolean down = !level.noCollision(e, box.move(0.0, -0.6, 0.0)) || level.containsAnyLiquid(box.contract(0.0, box.getYsize() * 0.8, 0.0));
            if (down) {
                it.remove();
                if (this.entityData.get(DATA_SLAMMED)) {
                    crash(level, e.position(), Math.max(1.0, e.getBbWidth() / 4.0));
                    e.hurt(level.damageSources().explosion(this.owner, this.owner), 60.0F);
                }
            }
        }
    }

    private static void carry(Entity e, Vec3 to) {
        if (e instanceof EmilyEntity emily) {
            emily.floated(to);
            return;
        }
        e.setDeltaMovement(Vec3.ZERO);
        e.move(MoverType.SELF, to.subtract(e.position()));
        e.setDeltaMovement(Vec3.ZERO);
    }

    /** (Client side) {@code vehicle}, which this client's player drives, floated along if it's in here. */
    public void moveDriven(Entity vehicle) {
        if (vehicle instanceof EmilyEntity) {
            return;         // (the server flies her)
        }
        CompoundTag tag = this.entityData.get(DATA_HELD);
        if (tag != this.vehiclesFrom) {
            this.vehiclesFrom = tag;
            this.vehicles.clear();
            for (Tag t : tag.getList("Held", Tag.TAG_COMPOUND)) {
                CompoundTag one = (CompoundTag) t;
                this.vehicles.add(new Held(one.getInt("Id"), new Vec3(one.getDouble("X"), one.getDouble("Y"), one.getDouble("Z")),
                        one.getDouble("Up"), one.getInt("At")));
            }
        }
        this.vehicles.removeIf(held -> {
            if (held.id() != vehicle.getId()) {
                return false;
            }
            carry(vehicle, along(held, this.age));
            return isLetGo() && vehicle.verticalCollisionBelow;
        });
    }

    /** What he slammed down, as it hits the ground. */
    private void land(ServerLevel level) {
        this.comingDown.removeIf(e -> {
            if (!e.isAlive() || e.isRemoved()) {
                return true;
            }
            if (!e.onGround() && !e.isInWater()) {
                return false;
            }
            crash(level, e.position(), Math.max(0.5, e.getBbWidth() / 3.0));
            return true;
        });
    }

    private static void crash(ServerLevel level, Vec3 at, double size) {
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 2 + (int) (size * 2.0), size, 0.4, size, 0.0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.5, at.z, 6 + (int) (size * 5.0), size, 0.3, size, 0.03);
        level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE, net.minecraft.sounds.SoundSource.HOSTILE, (float) (1.5 + size), 0.6F);
        ModNetwork.shake(level, at, 40.0 + size * 10.0, 0.6F, 0.6F);
    }

    // ------------------------------------------------------------------ sent, never saved

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LET_GO, -1);
        this.entityData.define(DATA_SLAMMED, false);
        this.entityData.define(DATA_HELD, new CompoundTag());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeFloat(this.radius);
        buf.writeVarInt(this.age);
        buf.writeInt(this.ownerId);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        this.radius = buf.readFloat();
        this.age = buf.readVarInt();
        this.ownerId = buf.readInt();
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return reach().inflate(4.0);
    }
}
