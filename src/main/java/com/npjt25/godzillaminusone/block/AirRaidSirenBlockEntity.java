package com.npjt25.godzillaminusone.block;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.registry.ModBlockEntities;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The air-raid siren's logic (server side). Once a second it looks for a reason to sound: a monster (Godzilla,
 * Ghidorah, the Odo Island Monster: never a player playing as one) within detectionRadius, or one on his way, unseen
 * (an encounter's); or redstone. With a reason, it sounds; with none left, it winds down after
 * automaticDeactivationSeconds. A settlement's warning near it ({@link #alert}) or a hand ({@link #toggle}) sets it
 * going for automaticDeactivationSeconds. Its wail (the mod's alarm recording,
 * 20 s) is played again as it ends, never over itself, and never over a siren near it that's already wailing (sirens
 * in a town sound as one); heard audibleRadius blocks off. Switched off with nothing else sounding near, it's cut short.
 */
public class AirRaidSirenBlockEntity extends BlockEntity {
    /** The recording's length (ticks). */
    private static final int WAIL_TICKS = 400;
    /** Sirens this near one another sound together (only one of them plays the wail). */
    private static final double TOGETHER = 48.0;
    /** The sirens loaded, by level (for alert). */
    private static final Map<ResourceKey<Level>, Set<BlockPos>> LOADED = new HashMap<>();
    /** When each siren last started its wail, by level and position (to keep near ones from wailing over each other). */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> WAILING = new HashMap<>();

    /**
     * It stays on (winding down) until this game time. A warning or a hand sets it directly, automaticDeactivationSeconds
     * on; a lasting reason (a monster near, redstone) keeps pushing it on while it lasts.
     */
    private long activeUntil;
    private long lastWail = Long.MIN_VALUE / 2;

    public AirRaidSirenBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_RAID_SIREN.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            LOADED.computeIfAbsent(this.level.dimension(), k -> new HashSet<>()).add(this.worldPosition.immutable());
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide) {
            Set<BlockPos> set = LOADED.get(this.level.dimension());
            if (set != null) {
                set.remove(this.worldPosition);
            }
            silence((ServerLevel) this.level);
        }
    }

    /**
     * A settlement's warning (or anything else that wants them on) at {@code center}: every loaded siren within
     * {@code radius} sounds, for a while (automaticDeactivationSeconds, unless warned again).
     */
    public static void alert(ServerLevel level, BlockPos center, int radius) {
        Set<BlockPos> set = LOADED.get(level.dimension());
        if (set == null) {
            return;
        }
        long now = level.getGameTime();
        long until = now + Config.SIREN_LINGER.get() * 20L;
        for (BlockPos pos : set.toArray(new BlockPos[0])) {
            if (pos.distSqr(center) <= (double) radius * radius && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof AirRaidSirenBlockEntity siren) {
                siren.activeUntil = Math.max(siren.activeUntil, until);
                siren.setChanged();
                siren.evaluate(now, siren.getBlockState());
            }
        }
    }

    /**
     * Switched by hand: on (for automaticDeactivationSeconds) if it's quiet, off if it's sounding (back on before long
     * if a monster's still near or it's powered). Returns whether it's on now.
     */
    public boolean toggle(long now) {
        boolean on = !getBlockState().getValue(AirRaidSirenBlock.ACTIVE);
        this.activeUntil = on ? Math.max(this.activeUntil, now + Config.SIREN_LINGER.get() * 20L) : 0L;
        setChanged();
        evaluate(now, getBlockState());
        return on;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirRaidSirenBlockEntity siren) {
        long now = level.getGameTime();
        if ((now + pos.asLong()) % 20 == 0) {
            siren.evaluate(now, state);
        }
        if (state.getValue(AirRaidSirenBlock.ACTIVE) && level instanceof ServerLevel server) {
            siren.wail(server, now);
        }
    }

    /**
     * Whether it has a lasting reason to sound now: a monster near, one on his way, redstone. (A warning or a hand isn't
     * one: each sets it going for automaticDeactivationSeconds itself, so it isn't kept on twice as long.)
     */
    private boolean reason(long now, BlockState state) {
        if (state.getValue(AirRaidSirenBlock.POWERED)) {
            return true;
        }
        if (!(this.level instanceof ServerLevel server)) {
            return false;
        }
        double r = Config.SIREN_DETECTION.get();
        Vec3 here = Vec3.atCenterOf(this.worldPosition);
        for (LivingEntity m : KaijuEncounterManager.monsters(server)) {
            if (m.position().distanceToSqr(here) <= r * r && !(m instanceof GodzillaEntity g && g.isLyingInWait())) {
                return true;
            }
        }
        for (KaijuEncounterManager.Signal s : KaijuEncounterManager.signals(server)) {
            if (s.name() == null && s.pos().distanceToSqr(here.x, s.pos().y, here.z) <= r * r && !s.interference()) {
                return true;
            }
        }
        return false;
    }

    /** Works out whether it's on (its block's ACTIVE: its lamp, its light). */
    void evaluate(long now, BlockState state) {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        if (reason(now, state)) {
            this.activeUntil = Math.max(this.activeUntil, now + (state.getValue(AirRaidSirenBlock.POWERED) ? 40L : Config.SIREN_LINGER.get() * 20L));
        }
        boolean on = this.activeUntil > now;
        if (on != state.getValue(AirRaidSirenBlock.ACTIVE)) {
            this.level.setBlock(this.worldPosition, state.setValue(AirRaidSirenBlock.ACTIVE, on), Block.UPDATE_CLIENTS);
            if (on) {
                this.lastWail = Long.MIN_VALUE / 2;
            } else {
                silence((ServerLevel) this.level);
            }
            setChanged();
        }
    }

    /** Its wail, again when the last one's over, unless a siren near it is already wailing. */
    private void wail(ServerLevel level, long now) {
        if (now - this.lastWail < WAIL_TICKS) {
            return;
        }
        Map<BlockPos, Long> wailing = WAILING.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        wailing.values().removeIf(t -> now - t >= WAIL_TICKS);
        for (Map.Entry<BlockPos, Long> e : wailing.entrySet()) {
            if (!e.getKey().equals(this.worldPosition) && e.getKey().distSqr(this.worldPosition) < TOGETHER * TOGETHER) {
                this.lastWail = e.getValue();
                return;
            }
        }
        this.lastWail = now;
        wailing.put(this.worldPosition.immutable(), now);
        double audible = Config.SIREN_AUDIBLE.get();
        float volume = (float) (Config.SIREN_VOLUME.get() * Math.max(1.0, audible / 180.0));
        Vec3 here = Vec3.atCenterOf(this.worldPosition);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(here) <= audible * audible) {
                p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.AIR_RAID_SIREN.get()),
                        SoundSource.BLOCKS, here.x, here.y, here.z, volume, 1.0F, level.getRandom().nextLong()));
            }
        }
    }

    /** It's off: its wail is cut short for those who'd hear it (if no siren near is still sounding). */
    private void silence(ServerLevel level) {
        Map<BlockPos, Long> wailing = WAILING.get(level.dimension());
        if (wailing == null || wailing.remove(this.worldPosition) == null) {
            return;
        }
        Set<BlockPos> set = LOADED.get(level.dimension());
        if (set != null) {
            for (BlockPos other : set) {
                if (!other.equals(this.worldPosition) && other.distSqr(this.worldPosition) < 200.0 * 200.0 && level.isLoaded(other)
                        && level.getBlockState(other).getBlock() instanceof AirRaidSirenBlock && level.getBlockState(other).getValue(AirRaidSirenBlock.ACTIVE)) {
                    return;
                }
            }
        }
        double audible = Config.SIREN_AUDIBLE.get();
        Vec3 here = Vec3.atCenterOf(this.worldPosition);
        for (ServerPlayer p : level.players()) {
            if (p.position().distanceToSqr(here) <= audible * audible * 1.5) {
                p.connection.send(new ClientboundStopSoundPacket(ModSounds.AIR_RAID_SIREN.getId(), SoundSource.BLOCKS));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("ActiveUntil", this.activeUntil);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // (an earlier version kept a warning, and a hand, apart: AlertUntil, ManualUntil)
        this.activeUntil = Math.max(tag.getLong("ActiveUntil"), Math.max(tag.getLong("AlertUntil"), tag.getLong("ManualUntil")));
    }

    /** Forgets the loaded sirens (the server stopping). */
    public static void clear() {
        LOADED.clear();
        WAILING.clear();
    }
}
