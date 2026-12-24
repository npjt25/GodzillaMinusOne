package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.entity.TakaoEntity;
import com.npjt25.godzillaminusone.entity.TakaoShape;
import com.npjt25.godzillaminusone.registry.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Puts the Takao down on the sea you click, heading the way you're looking, floating at her waterline: alongside you if
 * there's room for all 204 blocks of her there (you've only to step across), or ahead of you, clear of the shore.
 */
public class TakaoItem extends Item {
    /** What there was wrong with everywhere she was tried. */
    public enum Trouble {
        NONE, NO_WATER, NO_ROOM, NOT_LOADED
    }

    /** Where she was put, or why she wasn't. */
    public record Placed(@Nullable TakaoEntity ship, Trouble trouble) {
    }

    /** How far off to one side of whoever's putting her there her middle line is, at the nearest (blocks). */
    private static final int BESIDE = 15;

    public TakaoItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        if (level instanceof ServerLevel serverLevel) {
            if (!level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
                player.displayClientMessage(Component.translatable("message.godzillaminusone.takao.no_water"), true);
                return InteractionResultHolder.fail(stack);
            }
            Placed placed = place(serverLevel, hit.getLocation(), player.getYRot(), player);
            if (placed.ship() == null) {
                player.displayClientMessage(Component.translatable("message.godzillaminusone.takao."
                        + (placed.trouble() == Trouble.NOT_LOADED ? "not_loaded" : "no_room")), true);
                return InteractionResultHolder.fail(stack);
            }
            level.gameEvent(player, GameEvent.ENTITY_PLACE, hit.getBlockPos());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Puts her down heading {@code yaw}, somewhere about {@code at} (on the water): with {@code by} there, beside them or
     * ahead of them, never on top of them; without, just there.
     */
    public static Placed place(ServerLevel level, Vec3 at, float yaw, @Nullable Player by) {
        TakaoEntity ship = ModEntities.TAKAO.get().create(level);
        if (ship == null) {
            return new Placed(null, Trouble.NO_ROOM);
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
        Trouble trouble = Trouble.NO_WATER;
        for (int[] spot : by == null ? new int[][] {{0, 0}} : SPOTS) {
            Vec3 from = by == null ? at : new Vec3(by.getX(), at.y, by.getZ());
            Vec3 there = from.add(right.scale(spot[0])).add(ahead.scale(spot[1]));
            if (!TakaoEntity.loaded(level, there, yaw)) {
                trouble = Trouble.NOT_LOADED;       // (she's never half in what isn't there)
                continue;
            }
            double surface = ship.waterSurface(there.x, there.z, at.y);
            if (Double.isNaN(surface)) {
                continue;
            }
            Vec3 base = new Vec3(there.x, surface, there.z);
            if (ship.floatsAt(base, yaw) && ship.fits(base, yaw)) {
                ship.moveTo(base.x, base.y, base.z, yaw, 0.0F);
                return level.addFreshEntity(ship) ? new Placed(ship, Trouble.NONE) : new Placed(null, Trouble.NO_ROOM);
            }
            if (trouble == Trouble.NO_WATER) {
                trouble = Trouble.NO_ROOM;
            }
        }
        return new Placed(null, trouble);
    }

    /** Where she's tried, one after another: (to the right of whoever's putting her down, ahead of them). */
    private static final int[][] SPOTS = spots();

    private static int[][] spots() {
        List<int[]> out = new java.util.ArrayList<>();
        for (int off = BESIDE; off <= BESIDE + 18; off += 3) {
            for (int along = 0; along <= 96; along += 8) {
                // (beside: her bridge about level with them first, then further and further on)
                out.add(new int[] {off, along});
                out.add(new int[] {-off, along});
            }
        }
        out.sort(java.util.Comparator.comparingInt(s -> Math.abs(s[0]) * 2 + s[1]));
        for (int along = (int) TakaoShape.HALF + 8; along <= TakaoShape.HALF + 60; along += 4) {
            out.add(new int[] {0, along});
        }
        return out.toArray(new int[0][]);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
