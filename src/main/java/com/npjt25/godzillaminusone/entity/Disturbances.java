package com.npjt25.godzillaminusone.entity;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;

/** What's gone off lately, and where: explosions, which the monsters turn their heads to and go to look at. */
@Mod.EventBusSubscriber(modid = GodzillaMinusOne.MODID)
public final class Disturbances {
    /** How long one's remembered (ticks), and how many. */
    private static final int KEPT = 200;
    private static final int MOST = 16;

    private record Bang(Vec3 at, long when, @Nullable Entity by) {
    }

    private static final Map<Level, ArrayDeque<Bang>> HEARD = new WeakHashMap<>();

    private Disturbances() {
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        HEARD.clear();
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ArrayDeque<Bang> heard = HEARD.computeIfAbsent(level, l -> new ArrayDeque<>());
            heard.addLast(new Bang(event.getExplosion().getPosition(), level.getGameTime(), event.getExplosion().getDirectSourceEntity()));
            if (heard.size() > MOST) {
                heard.removeFirst();
            }
        }
    }

    /**
     * One of the giants' feet coming down at {@code foot}: what's under it, heard giving way (stone cracking, sand, planks,
     * water), under his footstep's own sound. On a client: for whoever's at it; on the server: for everyone there.
     */
    static void tread(Level level, Vec3 foot, float loud) {
        BlockPos at = BlockPos.containing(foot.x, foot.y - 0.5, foot.z);
        boolean wet = !level.getFluidState(BlockPos.containing(foot.x, foot.y + 0.5, foot.z)).isEmpty();
        var on = level.getBlockState(at);
        if (on.isAir() && !wet) {
            return;
        }
        var sound = wet ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : on.getSoundType(level, at, null).getBreakSound();
        if (level.isClientSide) {
            level.playLocalSound(foot.x, foot.y, foot.z, sound, SoundSource.HOSTILE, loud, 0.5F, false);
        } else {
            level.playSound(null, foot.x, foot.y, foot.z, sound, SoundSource.HOSTILE, loud, 0.5F);
        }
    }

    /** The latest within {@code range} of {@code who}, none of its own doing; null: nothing lately. */
    @Nullable
    public static Vec3 latest(Entity who, double range) {
        ArrayDeque<Bang> heard = HEARD.get(who.level());
        if (heard == null) {
            return null;
        }
        long now = who.level().getGameTime();
        heard.removeIf(b -> now - b.when > KEPT || b.when > now);
        for (var it = heard.descendingIterator(); it.hasNext(); ) {
            Bang b = it.next();
            if (b.by != who && b.at.distanceToSqr(who.position()) < range * range) {
                return b.at;
            }
        }
        return null;
    }
}
