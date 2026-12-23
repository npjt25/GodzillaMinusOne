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

    /** Its blocks (air where there's none): x, then z, then y. */
    private final BlockState[] blocks = new BlockState[SIZE * SIZE * SIZE];
    /** Where it was torn from (the middle of its underside), the axis it drifts round, and how high it hangs over that. */
    private Vec3 from = Vec3.ZERO;
    private Vec3 axis = Vec3.ZERO;
    private float height = 12.0F;
    private float phase;
    private int age;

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
        return (float) (risen(t) * (14.0 + 12.0 * Math.sin(t * 0.045 + this.phase * 1.7)));
    }

    public float turned(double t) {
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
            if (this.field == null || this.field.isRemoved()) {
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
        for (Vec3 v : new Vec3[] {this.from, this.axis}) {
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
        this.from = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        this.axis = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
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
