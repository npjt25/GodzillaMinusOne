package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.entity.LightningRodSpearEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Lightning Rod Spear: a copper lightning rod on a dark shaft, thrown like a trident (hold use to draw it back, let
 * go to throw), at anything, anywhere. Where it lands (on the ground, a wall, a creature), lightning strikes it, and it
 * drops to be picked up again (LightningRodSpearEntity). Thrown at Ghidorah (entity.GhidorahEntity) once it's been
 * brought down (half its health or below), it executes it, and calls down the lightning of its resurrection.
 */
public class LightningRodSpearItem extends Item {
    /** How long it must be drawn back before it's thrown (ticks), and how fast it flies. */
    public static final int DRAW_TICKS = 10;
    public static final float THROW_SPEED = 2.8F;

    public LightningRodSpearItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (!(living instanceof Player player) || getUseDuration(stack) - timeLeft < DRAW_TICKS || level.isClientSide) {
            return;
        }
        LightningRodSpearEntity spear = new LightningRodSpearEntity(level, player, stack);
        spear.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, THROW_SPEED, 0.5F);
        if (player.getAbilities().instabuild) {
            spear.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        level.addFreshEntity(spear);
        level.playSound(null, spear, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1.0F, 0.8F);
        if (!player.getAbilities().instabuild) {
            player.getInventory().removeItem(stack);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.godzillaminusone.lightning_rod_spear.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
