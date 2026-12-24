package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A building King Ghidorah tears off the ground whole with his anti-gravity beams, holds up in front of him, and flings
 * at Godzilla's head: it bursts there, and knocks him out ({@link GodzillaEntity#strikeDown}). Server side: it's made of
 * {@link LiftedBlocksEntity} pieces that keep together, each working out for itself where it is; this has the moments.
 */
final class HurledBuilding {
    /** How far out from its middle it's torn loose (pieces of four blocks), how tall, and how many pieces at most. */
    private static final int HALF = 2;
    private static final int LAYERS = 6;
    private static final int MOST = 60;
    /** With fewer blocks than this it's no building. */
    private static final int FEWEST_BLOCKS = 24;
    /** Where he holds it: this far ahead of him, and this far up (his heads are just under it). */
    private static final double HOLD_AHEAD = 36.0;
    private static final double HOLD_UP = 62.0;
    /** How fast it flies (blocks a tick), and for how long at least and at most. */
    private static final double SPEED = 3.2;
    private static final int QUICKEST = 8;
    private static final int SLOWEST = 34;
    /** It knocks him out if he's this near where it bursts. */
    private static final double HITS = 30.0;

    private final KingGhidorahEntity by;
    private final GodzillaEntity at;
    private final List<LiftedBlocksEntity> pieces;
    private final Vec3 from;
    private final Vec3 hold;
    private int age;
    private int flight;
    private int landsAt = -1;

    private HurledBuilding(KingGhidorahEntity by, GodzillaEntity at, List<LiftedBlocksEntity> pieces, Vec3 from, Vec3 hold) {
        this.by = by;
        this.at = at;
        this.pieces = pieces;
        this.from = from;
        this.hold = hold;
    }

    /** What's built round {@code building} torn off the ground, to be flung at {@code at}; null if there's too little of it. */
    @Nullable
    static HurledBuilding tear(ServerLevel level, KingGhidorahEntity by, GodzillaEntity at, BlockPos building) {
        int s = LiftedBlocksEntity.SIZE;
        BlockPos foot = Structures.foot(level, building);
        record Cell(BlockPos corner, double order) {
        }
        List<Cell> cells = new ArrayList<>();
        for (int i = -HALF; i < HALF; i++) {
            for (int j = -HALF; j < HALF; j++) {
                for (int k = 0; k < LAYERS; k++) {
                    cells.add(new Cell(foot.offset(i * s, k * s, j * s), Math.hypot(i + 0.5, j + 0.5) * 2.0 + k));
                }
            }
        }
        cells.sort(java.util.Comparator.comparingDouble(Cell::order));
        List<LiftedBlocksEntity> pieces = new ArrayList<>();
        List<Vec3> middles = new ArrayList<>();
        int blocks = 0;
        for (Cell cell : cells) {
            if (pieces.size() >= MOST) {
                break;
            }
            LiftedBlocksEntity piece = ModEntities.LIFTED_BLOCKS.get().create(level);
            if (piece == null) {
                return null;
            }
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(cell.corner(), cell.corner().offset(s - 1, s - 1, s - 1))) {
                if (!level.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
                    continue;
                }
                BlockState state = level.getBlockState(p);
                if (!GodzillaEntity.isBuilt(state) || !Destruction.canBreak(level, p, state, by)) {
                    continue;
                }
                if (state.hasBlockEntity()) {
                    level.destroyBlock(p, true, by);
                    continue;
                }
                piece.set(p.getX() - cell.corner().getX(), p.getY() - cell.corner().getY(), p.getZ() - cell.corner().getZ(), state);
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                n++;
            }
            if (n > 0) {
                blocks += n;
                pieces.add(piece);
                middles.add(Vec3.atLowerCornerOf(cell.corner()).add(s / 2.0, s / 2.0, s / 2.0));
            }
        }
        if (pieces.isEmpty()) {
            return null;
        }
        Vec3 middle = Vec3.ZERO;
        for (Vec3 m : middles) {
            middle = middle.add(m);
        }
        middle = middle.scale(1.0 / middles.size());
        Vec3 way = at.position().subtract(by.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0 ? Vec3.directionFromRotation(0.0F, by.yBodyRot) : way.normalize();
        Vec3 hold = by.position().add(way.scale(HOLD_AHEAD)).add(0.0, HOLD_UP, 0.0);
        float phase = by.getRandom().nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < pieces.size(); i++) {
            pieces.get(i).tornWhole(by, middle, middles.get(i).subtract(middle), hold, phase);
            level.addFreshEntity(pieces.get(i));
        }
        level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 10.0F, 0.5F);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, middle.x, foot.getY(), middle.z, 60, 6.0, 1.0, 6.0, 0.03);
        ModNetwork.shake(level, middle, 120.0, 0.8F, 2.0F);
        HurledBuilding whole = new HurledBuilding(by, at, pieces, middle, hold);
        if (blocks < FEWEST_BLOCKS) {
            whole.drop();
            return null;
        }
        return whole;
    }

    /** Where its middle is. */
    Vec3 middle() {
        return this.landsAt >= 0 ? this.at.facePosition() : LiftedBlocksEntity.carried(this.from, this.hold, this.age);
    }

    int pieces() {
        return this.pieces.size();
    }

    boolean isHurled() {
        return this.landsAt >= 0;
    }

    /** Flung at him: false if he's gone. */
    boolean hurl(ServerLevel level) {
        if (!this.at.isAlive() || this.at.isRemoved()) {
            return false;
        }
        Vec3 to = this.at.facePosition();
        this.flight = Mth.clamp((int) Math.round(middle().distanceTo(to) / SPEED), QUICKEST, SLOWEST);
        this.landsAt = this.age + this.flight;
        for (LiftedBlocksEntity piece : this.pieces) {
            piece.hurl(to, this.flight);
        }
        level.playSound(null, this.hold.x, this.hold.y, this.hold.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 20.0F, 0.5F);
        return true;
    }

    /** Let go of: it comes down where it is. */
    void drop() {
        for (LiftedBlocksEntity piece : this.pieces) {
            piece.letGo(false);
        }
        this.pieces.clear();
    }

    /** Each tick, held or on its way. False once it's burst. */
    boolean tick(ServerLevel level) {
        this.age++;
        for (LiftedBlocksEntity piece : this.pieces) {
            piece.keep();
        }
        if (this.landsAt < 0) {
            return true;
        }
        if (this.at.isAlive() && !this.at.isRemoved()) {
            for (LiftedBlocksEntity piece : this.pieces) {
                piece.follow(this.at.facePosition());      // (it's his head it's going for, wherever he's got it)
            }
        }
        if (this.age < this.landsAt) {
            return true;
        }
        burst(level);
        return false;
    }

    private void burst(ServerLevel level) {
        Vec3 here = this.pieces.isEmpty() ? this.at.facePosition() : this.pieces.get(0).headedFor();
        for (int i = 0; i < this.pieces.size(); i++) {
            this.pieces.get(i).shatter(level, i % 3 == 0);
        }
        this.pieces.clear();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, here.x, here.y, here.z, 2, 3.0, 3.0, 3.0, 0.0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, here.x, here.y, here.z, 90, 6.0, 5.0, 6.0, 0.06);
        level.playSound(null, here.x, here.y, here.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 16.0F, 0.55F);
        level.playSound(null, here.x, here.y, here.z, ModSounds.GODZILLA_STOMP.get(), SoundSource.HOSTILE, 20.0F, 0.8F);
        ModNetwork.shake(level, here, 200.0, 1.6F, 2.5F);
        if (this.at.isAlive() && !this.at.isRemoved() && this.at.facePosition().distanceTo(here) < HITS) {
            this.by.buildingLands(this.at);
        }
    }
}
