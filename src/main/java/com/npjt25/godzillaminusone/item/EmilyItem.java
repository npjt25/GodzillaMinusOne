package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.entity.EmilyEntity;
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
 * Puts the Emily down on the water you click, facing the way you do, at her waterline: there, or as little further out
 * as it takes for her (28 blocks long, 38 across) to be clear of the shore and of you.
 */
public class EmilyItem extends Item {
    /** How much further out than the spot clicked she's tried (blocks). */
    private static final int FURTHER = 26;

    public EmilyItem(Properties properties) {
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
                player.displayClientMessage(Component.translatable("message.godzillaminusone.emily.no_water"), true);
                return InteractionResultHolder.fail(stack);
            }
            EmilyEntity plane = place(serverLevel, hit.getLocation(), player.getYRot(), player);
            if (plane == null) {
                player.displayClientMessage(Component.translatable("message.godzillaminusone.emily.no_room"), true);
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

    /** Puts her down at {@code at}, or a little further on; null (nothing put down) if there's no room or no water for her. */
    @Nullable
    public static EmilyEntity place(ServerLevel level, Vec3 at, float yaw, @Nullable Player by) {
        EmilyEntity plane = ModEntities.EMILY.get().create(level);
        if (plane == null) {
            return null;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        for (int further = 0; further <= FURTHER; further++) {
            Vec3 spot = at.add(ahead.scale(further));
            if (by != null && by.position().subtract(spot).dot(ahead) > -16.0 && Math.abs(by.position().subtract(spot).dot(
                    new Vec3(-ahead.z, 0.0, ahead.x))) < 20.0) {
                continue;           // (never down on top of whoever's putting her there)
            }
            double surface = plane.waterSurface(spot.x, spot.z, at.y);
            if (Double.isNaN(surface)) {
                continue;
            }
            Vec3 base = new Vec3(spot.x, surface - EmilyEntity.DRAFT, spot.z);
            if (plane.floatsAt(base, yaw) && plane.fits(base, yaw)) {
                plane.moveTo(base.x, base.y, base.z, yaw, 0.0F);
                return level.addFreshEntity(plane) ? plane : null;
            }
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc"));
    }
}
