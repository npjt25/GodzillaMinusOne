package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Damage types are data-driven; see data/godzillaminusone/damage_type. */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> NAVAL_MINE = key("naval_mine");
    public static final ResourceKey<DamageType> ATOMIC_BREATH = key("atomic_breath");
    public static final ResourceKey<DamageType> RADIATION = key("radiation");
    public static final ResourceKey<DamageType> STOMP = key("stomp");
    public static final ResourceKey<DamageType> TORRID = key("torrid");
    public static final ResourceKey<DamageType> NUCLEAR_BOMB = key("nuclear_bomb");
    public static final ResourceKey<DamageType> MACHINE_GUN = key("machine_gun");
    /** A blow between rivals (Godzilla Minus Zero and King Ghidorah: entity.Rivals), through armour. */
    public static final ResourceKey<DamageType> KAIJU = key("kaiju");
    /** The Lightning Rod Spear's own hit (Ghidorah's execution: not an arrow's, which it shrugs off). */
    public static final ResourceKey<DamageType> LIGHTNING_ROD_SPEAR = key("lightning_rod_spear");

    /** A tank's shell (entity.TankShellEntity): through armour, so it takes just what it says off a monster. */
    public static final ResourceKey<DamageType> TANK_SHELL = key("tank_shell");

    /** One of the Takao's shells (entity.TakaoShellEntity): through armour too. */
    public static final ResourceKey<DamageType> TAKAO_SHELL = key("takao_shell");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, GodzillaMinusOne.id(name));
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type, @Nullable Entity direct, @Nullable Entity causing) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), direct, causing);
    }

    public static DamageSource source(Level level, ResourceKey<DamageType> type, @Nullable Entity attacker) {
        return source(level, type, attacker, attacker);
    }

    private ModDamageTypes() {
    }
}
