package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The monster radar: held (either hand), its light shows how close the nearest Godzilla (Minus One or Minus Zero) or
 * Ghidorah (the wyvern or King Ghidorah) is: green far off (or none about), yellow getting close (radarYellowDistance),
 * red within radarRedDistance (150 blocks); which one it is and how far shows over the hotbar, and it beeps as one
 * comes into the red. Worked out by the server (every monster in the world that's loaded, not only those in sight),
 * every half second, and kept on the radar itself: its light is its model's (client.ClientSetup's "radar" property).
 */
public class MonsterRadarItem extends Item {
    /** Its light: 0 green, 1 yellow, 2 red. */
    public static final String LIGHT = "RadarLight";
    public static final int GREEN = 0;
    public static final int YELLOW = 1;
    public static final int RED = 2;
    private static final int EVERY = 10;

    public MonsterRadarItem(Properties properties) {
        super(properties);
    }

    /** The nearest Godzilla or Ghidorah (either form) alive in {@code level}, or null. */
    @Nullable
    public static LivingEntity nearest(ServerLevel level, Vec3 from) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : level.getAllEntities()) {
            if (e instanceof LivingEntity living && isMonster(e) && living.isAlive() && !e.isRemoved()) {
                double d = e.position().distanceToSqr(from);
                if (d < bestD) {
                    bestD = d;
                    best = living;
                }
            }
        }
        return best;
    }

    /** What it looks for: Godzilla Minus One and Minus Zero, Ghidorah and King Ghidorah. */
    public static boolean isMonster(Entity e) {
        return e instanceof GodzillaEntity || e instanceof GhidorahEntity || e instanceof KingGhidorahEntity;
    }

    /** Its light for a monster this far off (blocks; negative: none about). */
    public static int lightFor(double distance) {
        if (distance < 0.0) {
            return GREEN;
        }
        if (distance <= Config.RADAR_RED_DISTANCE.get()) {
            return RED;
        }
        return distance <= Math.max(Config.RADAR_YELLOW_DISTANCE.get(), Config.RADAR_RED_DISTANCE.get()) ? YELLOW : GREEN;
    }

    /** Its light now (0 green, 1 yellow, 2 red). */
    public static int light(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? GREEN : tag.getInt(LIGHT);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server) || !(holder instanceof Player player) || holder.tickCount % EVERY != 0) {
            return;
        }
        boolean held = selected || player.getOffhandItem() == stack;
        if (!held) {
            return;
        }
        LivingEntity monster = nearest(server, player.position());
        double distance = monster == null ? -1.0 : monster.position().distanceTo(player.position());
        int light = lightFor(distance);
        int was = light(stack);
        if (light != was) {
            stack.getOrCreateTag().putInt(LIGHT, light);
            if (light == RED) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
            }
        }
        if (light == RED && holder.tickCount % 20 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        Component reading = monster == null
                ? Component.translatable(getDescriptionId() + ".none").withStyle(ChatFormatting.GREEN)
                : Component.translatable(getDescriptionId() + ".reading", monster.getDisplayName(), (int) Math.round(distance))
                        .withStyle(light == RED ? ChatFormatting.RED : light == YELLOW ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
        player.displayClientMessage(reading, true);
    }

    /** Its light changing isn't a new item in the hand (no re-equip bob). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip", Config.RADAR_RED_DISTANCE.get(),
                Config.RADAR_YELLOW_DISTANCE.get()).withStyle(ChatFormatting.GRAY));
    }
}
