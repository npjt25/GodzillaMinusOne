package com.npjt25.godzillaminusone.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A piece of a building or a street (up to {@link #SIZE} blocks each way) torn loose and floating in King Ghidorah's
 * anti-gravity beam ({@link AntiGravityFieldEntity}): it rises, tilts and turns slowly, hangs there, and once he's done
 * comes down, breaking up where it lands (some of it lying there as rubble, whoever's under it hurt).
 *
 * <p>Where it is at any moment is worked out from how long it's been up ({@link #at}), the same on the server and on
 * every client, so nothing need be sent as it floats. Saved in the air, it's loaded falling.
 *
 * <p>Or it's one piece of a whole building torn off the ground at once ({@link HurledBuilding}): all of them keep
 * together, turning as one, as he brings it up in front of him, holds it there, and flings it.
 */
public class LiftedBlocksEntity extends Entity implements IEntityAdditionalSpawnData {
    /** A piece is at most this many blocks each way. */
    public static final int SIZE = 4;
    /** How long a piece takes to rise to where it hangs (ticks). */
    public static final int RISES_FOR = 44;
    /** How fast what's slammed down starts to come down, how much faster each tick, and the fastest it gets (blocks a tick). */
    private static final double SLAMMED_AT = 0.7;
    private static final double SLAMMED_BY = 0.16;
    private static final double FASTEST = 2.8;
    /** (just let go of, it falls as anything does) */
    private static final double DROPPED_BY = 0.06;

    /** How long it had been up when it was let go (ticks), or -1: still held. */
    private static final EntityDataAccessor<Integer> DATA_LET_GO = SynchedEntityData.defineId(LiftedBlocksEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLAMMED = SynchedEntityData.defineId(LiftedBlocksEntity.class, EntityDataSerializers.BOOLEAN);

    /** (A piece of a building kept whole) how long it had been up when it was flung (ticks: -1, it hasn't been), how long it flies, where to. */
    private static final EntityDataAccessor<Integer> DATA_HURLED = SynchedEntityData.defineId(LiftedBlocksEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLIGHT = SynchedEntityData.defineId(LiftedBlocksEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<org.joml.Vector3f> DATA_TO = SynchedEntityData.defineId(LiftedBlocksEntity.class, EntityDataSerializers.VECTOR3);

    /** Its blocks (air where there's none): x, then z, then y. */
    private final BlockState[] blocks = new BlockState[SIZE * SIZE * SIZE];
    /** Where it was torn from (the middle of its underside), the axis it drifts round, and how high it hangs over that. */
    private Vec3 from = Vec3.ZERO;
    private Vec3 axis = Vec3.ZERO;
    private float height = 12.0F;
    private float phase;
    private int age;

    /** Where it is in the building it's kept together with (from its middle to this one's), or null: it's on its own. */
    @Nullable
    private Vec3 inWhole;
    /** (Server) how long it had been up when it was last still held together. */
    private int keptAt;

    /** (Server) what holds it, whose doing it is, and whether it leaves rubble. */
    @Nullable
    private AntiGravityFieldEntity field;
    @Nullable
    private LivingEntity owner;
    private boolean leavesRubble = true;

    public LiftedBlocksEntity(EntityType<? extends LiftedBlocksEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
        java.util.Arrays.fill(this.blocks, Blocks.AIR.defaultBlockState());
    }

    void tornFrom(AntiGravityFieldEntity field, @Nullable LivingEntity owner, BlockPos corner, float height, float phase) {
        this.field = field;
        this.owner = owner;
        this.from = new Vec3(corner.getX() + SIZE / 2.0, corner.getY(), corner.getZ() + SIZE / 2.0);
        this.axis = field.position();
        this.height = height;
        this.phase = phase;
        setPos(this.from);
    }

    /** Torn up with the rest of a building, whose middle was {@code middle} (this one's {@code off} from it), to be held at {@code hold}. */
    void tornWhole(@Nullable LivingEntity owner, Vec3 middle, Vec3 off, Vec3 hold, float phase) {
        this.owner = owner;
        this.from = middle;
        this.axis = hold;
        this.inWhole = off;
        this.phase = phase;
        setPos(middle.add(off).subtract(0.0, SIZE / 2.0, 0.0));
    }

    /** Whether it's one piece of a building kept whole. */
    public boolean isWhole() {
        return this.inWhole != null;
    }

    void keep() {
        this.keptAt = this.age;
    }

    void hurl(Vec3 to, int flight) {
        this.entityData.set(DATA_TO, to.toVector3f());
        this.entityData.set(DATA_FLIGHT, flight);
        this.entityData.set(DATA_HURLED, this.age);
    }

    void follow(Vec3 to) {
        this.entityData.set(DATA_TO, to.toVector3f());
    }

    Vec3 headedFor() {
        return new Vec3(this.entityData.get(DATA_TO));
    }

    /** It bursts against what it was flung at: gone, or ({@code falls}) down it comes from there. */
    void shatter(ServerLevel level, boolean falls) {
        int shown = 0;
        for (BlockState state : made()) {
            if (shown < 6 && this.random.nextInt(4) == 0) {
                shown++;
                BlockPos p = BlockPos.containing(getX() + this.random.nextInt(5) - 2, getY() + this.random.nextInt(5), getZ() + this.random.nextInt(5) - 2);
                level.levelEvent(2001, p, Block.getId(state));
            }
        }
        if (falls) {
            letGo(false);
        } else {
            discard();
        }
    }

    /** Where a building's middle is {@code t} ticks after it was torn from {@code from}, on its way to {@code hold} and held there. */
    static Vec3 carried(Vec3 from, Vec3 hold, double t) {
        double k = risen(t);
        // (straight up off the ground first, then over to him)
        double over = k * k;
        return new Vec3(Mth.lerp(over, from.x, hold.x), Mth.lerp(k, from.y, hold.y) + bob(t, 0.0), Mth.lerp(over, from.z, hold.z));
    }

    private Vec3 atInWhole(double t) {
        int letGo = this.entityData.get(DATA_LET_GO);
        int hurled = this.entityData.get(DATA_HURLED);
        double held = letGo < 0 ? t : Math.min(t, letGo);
        Vec3 middle;
        if (hurled >= 0 && held > hurled) {
            double p = Math.min(1.0, (held - hurled) / Math.max(1, this.entityData.get(DATA_FLIGHT)));
            Vec3 start = carried(this.from, this.axis, hurled);
            Vec3 to = headedFor();
            middle = start.lerp(to, p).add(0.0, 4.0 * p * (1.0 - p) * start.distanceTo(to) * 0.08, 0.0);
        } else {
            middle = carried(this.from, this.axis, held);
        }
        org.joml.Vector3f off = this.inWhole.toVector3f();
        new org.joml.Quaternionf().rotateY(turned(held) * Mth.DEG_TO_RAD)
                .rotateAxis(tilt(held) * Mth.DEG_TO_RAD, (float) Math.cos(this.phase), 0.0F, (float) Math.sin(this.phase)).transform(off);
        double y = middle.y + off.y - SIZE / 2.0;
        if (letGo >= 0) {
            y -= fallen(t - letGo, this.entityData.get(DATA_SLAMMED));
        }
        return new Vec3(middle.x + off.x, y, middle.z + off.z);
    }

    private static int index(int x, int y, int z) {
        return (x * SIZE + z) * SIZE + y;
    }

    void set(int x, int y, int z, BlockState state) {
        this.blocks[index(x, y, z)] = state;
    }

    public BlockState block(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= SIZE || y >= SIZE || z >= SIZE ? Blocks.AIR.defaultBlockState() : this.blocks[index(x, y, z)];
    }

    /** How many blocks it's made of. */
    public int count() {
        int n = 0;
        for (BlockState state : this.blocks) {
            n += state.isAir() ? 0 : 1;
        }
        return n;
    }

    public boolean isFalling() {
        return this.entityData.get(DATA_LET_GO) >= 0;
    }

    public float phase() {
        return this.phase;
    }

    /** Let go: slammed down, or just dropped. */
    void letGo(boolean slam) {
        if (!isFalling()) {
            this.entityData.set(DATA_SLAMMED, slam);
            this.entityData.set(DATA_LET_GO, this.age);
        }
        this.field = null;
    }

    // ------------------------------------------------------------------ where it is

    /** From 0 to 1 over the first {@link #RISES_FOR} ticks, starting and stopping gently. */
    public static double risen(double t) {
        double k = Mth.clamp(t / RISES_FOR, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** How far something's come down {@code t} ticks after it was let go (blocks). */
    public static double fallen(double t, boolean slam) {
        if (t <= 0.0) {
            return 0.0;
        }
        double start = slam ? SLAMMED_AT : 0.0;
        double by = slam ? SLAMMED_BY : DROPPED_BY;
        double untilFastest = (FASTEST - start) / by;
        double free = Math.min(t, untilFastest);
        return start * free + by * free * free / 2.0 + Math.max(0.0, t - untilFastest) * FASTEST;
    }

    /** How high something floating bobs, {@code t} ticks up. */
    public static double bob(double t, double phase) {
        return Math.sin(t * 0.08 + phase) * 0.7 * risen(t);
    }

    /** Where its underside's middle is, {@code t} ticks after it was torn loose. */
    public Vec3 at(double t) {
        if (this.inWhole != null) {
            return atInWhole(t);
        }
        int letGo = this.entityData.get(DATA_LET_GO);
        double held = letGo < 0 ? t : Math.min(t, letGo);
        double k = risen(held);
        double turn = k * held * 0.006;
        double dx = this.from.x - this.axis.x;
        double dz = this.from.z - this.axis.z;
        double out = 1.0 + 0.18 * k;
        double cos = Math.cos(turn) * out;
        double sin = Math.sin(turn) * out;
        double y = this.from.y + this.height * k + bob(held, this.phase);
        if (letGo >= 0) {
            y -= fallen(t - letGo, this.entityData.get(DATA_SLAMMED));
        }
        return new Vec3(this.axis.x + dx * cos - dz * sin, y, this.axis.z + dx * sin + dz * cos);
    }

    /** How far it's tilted (degrees) about its own level axis ({@link #phase}, radians), and turned about the upright. */
    public float tilt(double t) {
        if (this.inWhole != null) {
            int hurled = this.entityData.get(DATA_HURLED);
            return (float) (risen(t) * 9.0 * Math.sin(t * 0.05 + this.phase) + (hurled < 0 ? 0.0 : Math.max(0.0, t - hurled) * 7.0));
        }
        return (float) (risen(t) * (14.0 + 12.0 * Math.sin(t * 0.045 + this.phase * 1.7)));
    }

    public float turned(double t) {
        if (this.inWhole != null) {
            return (float) (risen(t) * t * 0.8);
        }
        return (float) (risen(t) * t * 0.55 * (this.phase > Math.PI ? 1.0 : -1.0));
    }

    /** (Client) how long it's been up, between ticks. */
    public double age(float partialTick) {
        return this.age - 1 + partialTick;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.age == 0) {
            this.xo = this.xOld = getX();
            this.yo = this.yOld = getY();
            this.zo = this.zOld = getZ();
        }
        this.age++;
        double before = getY();
        setPos(at(this.age));
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (!isFalling()) {
            if (this.inWhole != null ? this.age - this.keptAt > 5 : this.field == null || this.field.isRemoved()) {
                letGo(false);
            }
            return;
        }
        for (double y = before; y >= getY() - 0.01; y -= 1.0) {
            if (solidUnder(level, y)) {
                setPos(getX(), Math.floor(y), getZ());
                breakUp(level);
                return;
            }
        }
        if (getY() < level.getMinBuildHeight() - 16) {
            discard();
        }
    }

    private boolean solidUnder(ServerLevel level, double y) {
        for (int i = 0; i < 5; i++) {
            BlockPos p = BlockPos.containing(getX() + (i % 3 - 1) * (i == 4 ? 0.0 : 1.2), y - 0.2, getZ() + (i / 2 - 1) * (i == 4 ? 0.0 : 1.2));
            if (!level.isLoaded(p)) {
                return false;
            }
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Down: it breaks up, half of it left lying there, and whoever's under it is hurt. */
    private void breakUp(ServerLevel level) {
        boolean slammed = this.entityData.get(DATA_SLAMMED);
        BlockPos corner = BlockPos.containing(getX() - SIZE / 2.0 + 0.5, getY(), getZ() - SIZE / 2.0 + 0.5);
        BlockState loudest = Blocks.AIR.defaultBlockState();
        int shown = 0;
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int in = 0;
                BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(corner.getX() + x, corner.getY(), corner.getZ() + z);
                for (int up = 0; up < 3 && !level.getBlockState(at).canBeReplaced(); up++) {
                    at.move(0, 1, 0);
                }
                for (int y = 0; y < SIZE; y++) {
                    BlockState state = block(x, y, z);
                    if (state.isAir()) {
                        continue;
                    }
                    loudest = state;
                    boolean stays = this.leavesRubble && in++ % 2 == 0 && state.isCollisionShapeFullBlock(level, at)
                            && level.getBlockState(at).canBeReplaced() && !level.getBlockState(at.below()).canBeReplaced();
                    if (stays) {
                        level.setBlock(at, state, 2);
                        at.move(0, 1, 0);
                    } else if (shown < 7 && this.random.nextInt(3) == 0) {
                        shown++;
                        level.levelEvent(2001, at, Block.getId(state));
                    }
                }
            }
        }
        if (!loudest.isAir()) {
            var sound = loudest.getSoundType();
            level.playSound(null, getX(), getY(), getZ(), sound.getBreakSound(), getSoundSource(), slammed ? 5.0F : 3.0F, 0.6F + this.random.nextFloat() * 0.2F);
        }
        AABB under = new AABB(corner).inflate(1.0).expandTowards(SIZE, SIZE, SIZE);
        for (LivingEntity e : Blasts.inBox(level, LivingEntity.class, under, e -> e.isAlive() && e != this.owner && !(e instanceof KingGhidorahEntity))) {
            e.hurt(level.damageSources().fallingBlock(this), slammed ? 14.0F : 7.0F);
        }
        discard();
    }

    // ------------------------------------------------------------------ saved, and sent

    void setLeavesRubble(boolean leaves) {
        this.leavesRubble = leaves;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LET_GO, -1);
        this.entityData.define(DATA_SLAMMED, false);
        this.entityData.define(DATA_HURLED, -1);
        this.entityData.define(DATA_FLIGHT, 1);
        this.entityData.define(DATA_TO, new org.joml.Vector3f());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int i = 0; i < this.blocks.length; i++) {
            if (!this.blocks[i].isAir()) {
                CompoundTag one = NbtUtils.writeBlockState(this.blocks[i]);
                one.putInt("At", i);
                list.add(one);
            }
        }
        tag.put("Blocks", list);
        tag.putFloat("Phase", this.phase);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        for (Tag t : tag.getList("Blocks", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            int at = one.getInt("At");
            if (at >= 0 && at < this.blocks.length) {
                this.blocks[at] = NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), one);
            }
        }
        this.phase = tag.getFloat("Phase");
        // (whatever held it is gone: it falls from where it was)
        this.from = position();
        this.axis = position();
        this.height = 0.0F;
        this.age = 0;
        this.entityData.set(DATA_LET_GO, 0);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        for (BlockState state : this.blocks) {
            buf.writeVarInt(Block.getId(state));
        }
        buf.writeBoolean(this.inWhole != null);
        for (Vec3 v : new Vec3[] {this.from, this.axis, this.inWhole != null ? this.inWhole : Vec3.ZERO}) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }
        buf.writeFloat(this.height);
        buf.writeFloat(this.phase);
        buf.writeVarInt(this.age);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        for (int i = 0; i < this.blocks.length; i++) {
            this.blocks[i] = Block.stateById(buf.readVarInt());
        }
        boolean whole = buf.readBoolean();
        this.from = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        this.axis = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        Vec3 off = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        this.inWhole = whole ? off : null;
        this.height = buf.readFloat();
        this.phase = buf.readFloat();
        this.age = buf.readVarInt();
    }

    /** (Not where the server last said: each side works out where it is.) */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    /** (all of it, however it's tilted) */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.0);
    }

    /** What it's made of, for the game tests and the harness. */
    public List<BlockState> made() {
        List<BlockState> all = new ArrayList<>();
        for (BlockState state : this.blocks) {
            if (!state.isAir()) {
                all.add(state);
            }
        }
        return all;
    }
}
