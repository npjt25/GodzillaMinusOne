package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.entity.GhidorahEntity;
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
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Lightning Rod Spear: a copper lightning rod on a dark shaft, thrown like a trident (hold use, let go). It's for
 * Ghidorah (entity.GhidorahEntity), and only once it's been brought below half its health: thrown at it then, it
 * executes it (and calls down the lightning of its resurrection). It won't leave your hand otherwise: aimed at Ghidorah
 * at half its health or more, "The creature must be below half health."; aimed at nothing of the kind, "Aim it at the
 * creature." Where it lands (a miss, or once it's struck), it can be picked up again.
 */
public class LightningRodSpearItem extends Item {
    /** How long it must be drawn back before it's thrown (ticks), how fast, and how far it can be aimed. */
    public static final int DRAW_TICKS = 10;
    public static final float THROW_SPEED = 2.8F;
    public static final double AIM_RANGE = 256.0;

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
        String refusal = refusal(aimedAt(player));
        if (refusal != null) {
            player.displayClientMessage(Component.translatable(refusal), true);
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

    /** Why it can't be thrown at {@code aimed} (a translation key), or null if it can. */
    @Nullable
    public static String refusal(@Nullable GhidorahEntity aimed) {
        if (aimed == null) {
            return "item.godzillaminusone.lightning_rod_spear.no_target";
        }
        return aimed.belowHalf() ? null : "item.godzillaminusone.lightning_rod_spear.not_below_half";
    }

    /** The Ghidorah {@code player} is aiming at (in its sights, nothing solid between), if any. */
    @Nullable
    public static GhidorahEntity aimedAt(Player player) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(AIM_RANGE));
        HitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        // (looking well below the line of sight too: the game files a creature under where its feet are)
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, eye, end,
                new AABB(eye, end).inflate(1.0).expandTowards(0.0, -LightningRodSpearEntity.TALL, 0.0),
                e -> e instanceof GhidorahEntity g && !g.isDeadOrDying());
        return hit != null && hit.getEntity() instanceof GhidorahEntity g ? g : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.godzillaminusone.lightning_rod_spear.desc").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
