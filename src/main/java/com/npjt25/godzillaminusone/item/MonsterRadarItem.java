package com.npjt25.godzillaminusone.item;

import com.npjt25.godzillaminusone.Config;
import com.npjt25.godzillaminusone.encounter.KaijuEncounterManager;
import com.npjt25.godzillaminusone.entity.GhidorahEntity;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
 * The monster radar: held (either hand), its light shows how close the nearest Godzilla (Minus One or Minus Zero),
 * Ghidorah (the wyvern or King Ghidorah) or Odo Island Monster is. The plain radar (advancedRadar off): green far off
 * (or none about), yellow getting close (radarYellowDistance), red within radarRedDistance (150 blocks); which one it
 * is and how far over the hotbar. The advanced radar (on, as it comes): within maximumDetectionDistance, roughly which
 * way (an arrow, as you face, and the compass point) and how far, what it is if it can tell (else purple:
 * unidentified: too far, or deep under water, or something it doesn't know: an encounter's Godzilla before he shows
 * himself, Ghidorah asleep in his meteor), whether it's coming or going (orange: coming closer), under the water, how
 * many more there are, and, with nothing on it, where the last one was and how long ago; red within its red distance
 * (immediate danger); white, its signal lost (interference: near an atomic blast or with radiation in you, or him
 * jamming it on his way). Less sure (its readings wandering) the less certainty it has and the deeper he is. It beeps
 * as one comes into the red. Worked out by the server (every monster loaded, the manager's list, refreshed every
 * second; nothing's loaded to look), every half second; its light is kept on the radar itself (the model's "radar"
 * property, client.ClientSetup).
 */
public class MonsterRadarItem extends Item {
    /** Its light: 0 green, 1 yellow, 2 red, 3 orange, 4 purple, 5 white. */
    public static final String LIGHT = "RadarLight";
    public static final int GREEN = 0;
    public static final int YELLOW = 1;
    public static final int RED = 2;
    public static final int ORANGE = 3;
    public static final int PURPLE = 4;
    public static final int WHITE = 5;
    private static final int EVERY = 10;
    private static final String[] COMPASS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
    /** What each holder's radar last read (for coming or going, and the last contact). */
    private static final java.util.Map<java.util.UUID, Memory> MEMORY = new java.util.HashMap<>();

    /** A contact: where, what (null: it can't tell), under the water, and the entity (null: a signal only). */
    public record Contact(Vec3 pos, @Nullable Component name, boolean underwater, @Nullable LivingEntity entity) {
    }

    private static final class Memory {
        double distance = -1.0;
        @Nullable
        Vec3 last;
        @Nullable
        Component lastName;
        long lastTime;
    }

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

    /** What it looks for: Godzilla Minus One and Minus Zero, Ghidorah and King Ghidorah, the Odo Island Monster. */
    public static boolean isMonster(Entity e) {
        return KaijuEncounterManager.isMonster(e);
    }

    /**
     * The advanced radar's light: {@code distance} to the nearest contact (negative: none), whether it can tell what
     * it is, whether it's closing in, whether the signal's lost.
     */
    public static int advancedLightFor(double distance, boolean identified, boolean closing, boolean interference) {
        if (interference) {
            return WHITE;
        }
        if (distance < 0.0) {
            return GREEN;
        }
        if (!identified) {
            return PURPLE;      // (something it can't name, however near: unseen, or asleep in a meteor)
        }
        if (distance <= Config.RADAR_ADVANCED_RED_DISTANCE.get()) {
            return RED;
        }
        int yellow = Config.RADAR_YELLOW_DISTANCE.get();
        if (distance <= Config.RADAR_ORANGE_DISTANCE.get() || closing && distance <= yellow) {
            return ORANGE;
        }
        return distance <= yellow ? YELLOW : GREEN;
    }

    /** What the advanced radar picks up from {@code from}, nearest first: loaded monsters and unseen signals. */
    public static List<Contact> contacts(ServerLevel level, Vec3 from) {
        double max = Config.RADAR_MAX_DISTANCE.get();
        double sure = Config.RADAR_ORANGE_DISTANCE.get();
        List<Contact> list = new java.util.ArrayList<>();
        for (LivingEntity m : KaijuEncounterManager.monsters(level)) {
            double d = m.position().distanceTo(from);
            if (d > max) {
                continue;
            }
            boolean under = m.isInWater() && !(m instanceof GodzillaEntity g && g.isSwimmingAtSurface())
                    && level.getFluidState(BlockPos.containing(m.getEyePosition())).isSource();
            boolean deep = under && level.getFluidState(BlockPos.containing(m.getEyePosition()).above(6)).isSource();
            boolean known = d <= sure && !deep || d <= Config.RADAR_ADVANCED_RED_DISTANCE.get();
            list.add(new Contact(m.position(), known ? m.getDisplayName() : null, under, m));
        }
        for (KaijuEncounterManager.Signal s : KaijuEncounterManager.signals(level)) {
            Vec3 p = new Vec3(s.pos().x, from.y, s.pos().z);
            if (p.distanceTo(from) <= max) {
                list.add(new Contact(p, s.name() == null ? null : Component.translatable(s.name()), s.underwater(), null));
            }
        }
        list.sort(java.util.Comparator.comparingDouble(c -> c.pos().distanceToSqr(from)));
        return list;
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
        if (Config.RADAR_ADVANCED.get()) {
            advancedTick(stack, server, player);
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

    private void advancedTick(ItemStack stack, ServerLevel level, Player player) {
        Memory memory = MEMORY.computeIfAbsent(player.getUUID(), k -> new Memory());
        List<Contact> contacts = contacts(level, player.position());
        boolean jammed = false;
        if (Config.RADAR_INTERFERENCE.get()) {
            net.minecraft.world.effect.MobEffectInstance rad = player.getEffect(com.npjt25.godzillaminusone.registry.ModEffects.RADIATION.get());
            if (rad != null && rad.getAmplifier() >= 1 && level.getRandom().nextFloat() < 0.6F) {
                jammed = true;
            }
            for (KaijuEncounterManager.Signal s : KaijuEncounterManager.signals(level)) {
                if (s.interference() && s.pos().distanceToSqr(player.position()) < 600.0 * 600.0) {
                    jammed = true;
                    break;
                }
            }
        }
        Contact nearest = contacts.isEmpty() ? null : contacts.get(0);
        double distance = nearest == null ? -1.0 : nearest.pos().distanceTo(player.position());
        boolean closing = memory.distance >= 0.0 && distance >= 0.0 && distance < memory.distance - 0.4;
        boolean going = memory.distance >= 0.0 && distance >= 0.0 && distance > memory.distance + 0.4;
        memory.distance = distance;
        int light = advancedLightFor(distance, nearest != null && nearest.name() != null, closing, jammed);
        int was = light(stack);
        if (light != was) {
            stack.getOrCreateTag().putInt(LIGHT, light);
            if (light == RED) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8F, 1.8F);
            }
        }
        if (light == RED && player.tickCount % 20 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        String key = getDescriptionId();
        if (jammed) {
            player.displayClientMessage(Component.translatable(key + ".lost").withStyle(ChatFormatting.WHITE), true);
            return;
        }
        if (nearest == null) {
            Component reading = memory.last == null ? Component.translatable(key + ".none")
                    : Component.translatable(key + ".last", memory.lastName == null ? Component.translatable(key + ".unknown") : memory.lastName,
                            (int) memory.last.x, (int) memory.last.z, Math.max(0L, (level.getGameTime() - memory.lastTime) / 1200L));
            player.displayClientMessage(reading.copy().withStyle(ChatFormatting.GREEN), true);
            return;
        }
        memory.last = nearest.pos();
        memory.lastName = nearest.name();
        memory.lastTime = level.getGameTime();
        // how sure it is: less with less certainty, less again under the water; its readings wander that much
        double certainty = Config.RADAR_CERTAINTY.get() * (nearest.underwater() ? 0.5 : 1.0);
        net.minecraft.util.RandomSource random = level.getRandom();
        double shown = distance * (1.0 + (random.nextDouble() * 2.0 - 1.0) * 0.25 * (1.0 - certainty));
        int step = certainty > 0.75 ? 5 : certainty > 0.4 ? 10 : 25;
        int rounded = Math.max(step, (int) Math.round(shown / step) * step);
        double dx = nearest.pos().x - player.getX();
        double dz = nearest.pos().z - player.getZ();
        double bearing = Math.toDegrees(Math.atan2(-dx, dz)) + (random.nextDouble() * 2.0 - 1.0) * 35.0 * (1.0 - certainty);
        String compass = COMPASS[Math.floorMod((int) Math.round(bearing / 45.0), 8)];
        String arrow = ARROWS[Math.floorMod((int) Math.round((bearing - player.getYRot()) / 45.0), 8)];
        Component what = nearest.name() != null ? nearest.name() : Component.translatable(key + ".unknown");
        Component motion = Component.translatable(key + (closing ? ".closing" : going ? ".going" : ".holding"));
        net.minecraft.network.chat.MutableComponent reading = Component.translatable(key + ".advanced", arrow, rounded, compass, what, motion);
        if (nearest.underwater()) {
            reading.append(Component.translatable(key + ".underwater"));
        }
        if (contacts.size() > 1) {
            reading.append(Component.translatable(key + ".more", contacts.size() - 1));
        }
        ChatFormatting colour = switch (light) {
            case RED -> ChatFormatting.RED;
            case ORANGE -> ChatFormatting.GOLD;
            case PURPLE -> ChatFormatting.LIGHT_PURPLE;
            case YELLOW -> ChatFormatting.YELLOW;
            default -> ChatFormatting.GREEN;
        };
        player.displayClientMessage(reading.withStyle(colour), true);
    }

    /** Forgets what radars last read (the server stopping, a player leaving). */
    public static void forget(@Nullable java.util.UUID player) {
        if (player == null) {
            MEMORY.clear();
        } else {
            MEMORY.remove(player);
        }
    }

    /** Its light changing isn't a new item in the hand (no re-equip bob). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !newStack.is(oldStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (Config.RADAR_ADVANCED.get()) {
            tooltip.add(Component.translatable(getDescriptionId() + ".tooltip_advanced", Config.RADAR_ADVANCED_RED_DISTANCE.get(),
                    Config.RADAR_ORANGE_DISTANCE.get(), Config.RADAR_YELLOW_DISTANCE.get(), Config.RADAR_MAX_DISTANCE.get())
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip", Config.RADAR_RED_DISTANCE.get(),
                Config.RADAR_YELLOW_DISTANCE.get()).withStyle(ChatFormatting.GRAY));
    }
}
