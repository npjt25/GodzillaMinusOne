package com.npjt25.godzillaminusone.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Spawn eggs used aboard the Takao. Her decks aren't blocks, so the game's own egg finds nothing there to put a creature on
 * (and a click on her is how she's boarded, a click in a seat her guns'): a small one is put on the deck where it's
 * clicked, a giant in the sea off her, the way whoever has the egg is looking.
 */
public final class TakaoEggs {
    /** No wider than this (blocks), it stands on her deck; the giants are wider. */
    private static final float SMALL = 6.0F;
    /** How far off her side a giant's put at least (and half his own width), and at most. */
    private static final double CLEAR = 45.0;
    private static final double FAR = 150.0;
    /** How far a small one's put from whoever has the egg, at most. */
    private static final double REACH = 8.0;

    /** Whether {@code held}'s an egg of something too big for her deck. */
    public static boolean isGiants(ItemStack held) {
        return held.getItem() instanceof SpawnEggItem egg && egg.getType(held.getTag()).getWidth() > SMALL;
    }

    /** {@code by}, aboard {@code ship} or beside her, uses the egg in {@code hand} on {@code on}, a place on her or off her (as TakaoPose has them); null: nothing came of it. */
    @Nullable
    public static Entity use(ServerLevel level, TakaoEntity ship, Player by, InteractionHand hand, Vec3 on) {
        ItemStack held = by.getItemInHand(hand);
        if (!(held.getItem() instanceof SpawnEggItem egg) || by.isSpectator()) {
            return null;
        }
        EntityType<?> type = egg.getType(held.getTag());
        Vec3 at = type.getWidth() <= SMALL ? onDeck(ship, by, on) : null;
        boolean deck = at != null;
        if (!deck) {
            at = off(level, ship, by, on, type.getWidth());
        }
        if (at == null) {
            return null;
        }
        BlockPos pos = BlockPos.containing(at);
        if (!level.mayInteract(by, pos) || !by.mayUseItemAt(pos, Direction.UP, held)) {
            return null;
        }
        Entity out = type.spawn(level, held, by, pos, MobSpawnType.SPAWN_EGG, false, false);
        if (out == null) {
            return null;
        }
        if (deck) {
            out.setPos(at.x, at.y, at.z);
        }
        if (!by.getAbilities().instabuild) {
            held.shrink(1);
        }
        by.awardStat(Stats.ITEM_USED.get(egg));
        level.gameEvent(by, GameEvent.ENTITY_PLACE, pos);
        return out;
    }

    /** On the deck at {@code on}; null: there's none there, or it's out of reach. */
    @Nullable
    private static Vec3 onDeck(TakaoEntity ship, Player by, Vec3 on) {
        double floor = TakaoShape.column(on.x, on.z) < 0 ? Double.NaN : TakaoShape.get().floor(on.x, on.z, on.y + 0.6);
        if (Double.isNaN(floor) || floor < 0.0 || ship.pose().on(by.getEyePosition()).distanceTo(on) > REACH) {
            return null;
        }
        return ship.pose().at(on.x, floor + 0.02, on.z);
    }

    /** On the sea (or the land) off her: towards {@code on} if that's well clear of her, else the way they're looking; null: it isn't loaded. */
    @Nullable
    private static Vec3 off(ServerLevel level, TakaoEntity ship, Player by, Vec3 on, float width) {
        TakaoPose pose = ship.pose();
        Vec3 from = flat(pose.on(by.position()));
        Vec3 to = flat(on);
        double least = CLEAR + width * 0.5;
        Vec3 way = to.subtract(from);
        if (way.length() < least) {
            way = flat(pose.in(Vec3.directionFromRotation(0.0F, by.getYRot())));
        }
        if (way.lengthSqr() < 1.0E-4) {
            way = new Vec3(1.0, 0.0, 0.0);
        }
        way = way.normalize();
        double wanted = Mth.clamp(clear(to), least, FAR);
        Vec3 at = from;
        for (int i = 0; i < 400 && clear(at) < wanted; i++) {
            at = at.add(way);
        }
        Vec3 there = pose.at(at);
        BlockPos column = BlockPos.containing(there.x, ship.getY(), there.z);
        if (!level.hasChunkAt(column)) {
            return null;
        }
        // (the sea she floats on, if it's there too)
        BlockPos sea = BlockPos.containing(there.x, ship.getY() - 0.2, there.z);
        if (!level.getFluidState(sea).isEmpty() && level.getFluidState(sea.above()).isEmpty()) {
            return new Vec3(there.x, sea.getY(), there.z);
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ());
        BlockPos under = new BlockPos(column.getX(), top - 1, column.getZ());
        // (as an egg used on water has it: in the top of it)
        return new Vec3(there.x, level.getFluidState(under).isEmpty() ? top : top - 1, there.z);
    }

    private static Vec3 flat(Vec3 on) {
        return new Vec3(on.x, 0.0, on.z);
    }

    /** How far {@code on} is from her, over the water. */
    private static double clear(Vec3 on) {
        Vec3 near = TakaoShape.get().nearest(on);
        return Math.hypot(near.x - on.x, near.z - on.z);
    }

    private TakaoEggs() {
    }
}
