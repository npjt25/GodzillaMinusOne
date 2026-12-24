package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.item.MonsterRadarItem;
import com.npjt25.godzillaminusone.item.HazmatSuitItem;
import com.npjt25.godzillaminusone.item.LightningRodSpearItem;
import com.npjt25.godzillaminusone.item.NuclearBombItem;
import com.npjt25.godzillaminusone.item.RemoteDetonatorItem;
import com.npjt25.godzillaminusone.item.SearchlightItem;
import com.npjt25.godzillaminusone.item.ShinseiMaruItem;
import com.npjt25.godzillaminusone.item.TorridItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GodzillaMinusOne.MODID);

    public static final RegistryObject<Item> GHIDORAH_SPAWN_EGG = ITEMS.register("ghidorah_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GHIDORAH, 0x2C2A28, 0x8A6239, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> LIGHTNING_ROD_SPEAR = ITEMS.register("lightning_rod_spear",
            () -> new LightningRodSpearItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> TORRID = ITEMS.register("torrid",
            () -> new TorridItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SEARCHLIGHT = ITEMS.register("searchlight",
            () -> new SearchlightItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> NUCLEAR_BOMB = ITEMS.register("nuclear_bomb",
            () -> new NuclearBombItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> REMOTE_DETONATOR = ITEMS.register("remote_detonator",
            () -> new RemoteDetonatorItem(new Item.Properties().stacksTo(1)));
    /** The monster radar: how close the nearest Godzilla or Ghidorah is (item.MonsterRadarItem). */
    public static final RegistryObject<Item> MONSTER_RADAR = ITEMS.register("monster_radar",
            () -> new MonsterRadarItem(new Item.Properties().stacksTo(1)));
    /** The air-raid siren (block.AirRaidSirenBlock). */
    public static final RegistryObject<Item> AIR_RAID_SIREN = ITEMS.register("air_raid_siren",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AIR_RAID_SIREN.get(), new Item.Properties()));
    /** The rock of Ghidorah's meteor, and its veins (what's left of it, to be mined). */
    public static final RegistryObject<Item> METEORITE = ITEMS.register("meteorite",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.METEORITE.get(), new Item.Properties()));
    public static final RegistryObject<Item> METEORITE_VEIN = ITEMS.register("meteorite_vein",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.METEORITE_VEIN.get(), new Item.Properties()));
    public static final RegistryObject<Item> EMILY = ITEMS.register("emily",
            () -> new com.npjt25.godzillaminusone.item.EmilyItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> TAKAO = ITEMS.register("takao",
            () -> new com.npjt25.godzillaminusone.item.TakaoItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** For her guns, one a barrel, with takaoUnlimitedAmmo off (carried by whoever's firing them). */
    public static final RegistryObject<Item> TAKAO_SHELL = ITEMS.register("takao_shell",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHINSEI_MARU = ITEMS.register("shinsei_maru",
            () -> new ShinseiMaruItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> HAZMAT_HOOD = ITEMS.register("hazmat_hood",
            () -> new HazmatSuitItem(ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<Item> HAZMAT_SUIT = ITEMS.register("hazmat_suit",
            () -> new HazmatSuitItem(ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<Item> HAZMAT_TROUSERS = ITEMS.register("hazmat_trousers",
            () -> new HazmatSuitItem(ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<Item> HAZMAT_BOOTS = ITEMS.register("hazmat_boots",
            () -> new HazmatSuitItem(ArmorItem.Type.BOOTS, new Item.Properties()));

    // Godzilla's, the Shinden's and the naval mine's eggs use their own textures from the add-on, so both tint colours
    // are white (no tint); the Odo Island Monster's is a vanilla-style egg (item/template_spawn_egg) in his colours.
    public static final RegistryObject<Item> GODZILLA_SPAWN_EGG = ITEMS.register("godzilla_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GODZILLA, 0xFFFFFF, 0xFFFFFF, new Item.Properties().rarity(Rarity.EPIC)));
    /** Godzilla Minus Zero's: a vanilla-style egg in charcoal with grey-green spots (creative only, no recipe). */
    public static final RegistryObject<Item> GODZILLA_MINUS_ZERO_SPAWN_EGG = ITEMS.register("godzilla_minus_zero_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.GODZILLA_MINUS_ZERO, 0x2B2E2C, 0x6E7862, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SHINDEN_SPAWN_EGG = ITEMS.register("shinden_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SHINDEN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final RegistryObject<Item> NAVAL_MINE_SPAWN_EGG = ITEMS.register("naval_mine_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.NAVAL_MINE, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final RegistryObject<Item> ODO_ISLAND_MONSTER_SPAWN_EGG = ITEMS.register("odo_island_monster_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ODO_ISLAND_MONSTER, 0x6B6258, 0x3A2F28, new Item.Properties().rarity(Rarity.RARE)));
    /** King Ghidorah's: a vanilla-style egg in weathered gold with burgundy spots (his wings). */
    public static final RegistryObject<Item> KING_GHIDORAH_SPAWN_EGG = ITEMS.register("king_ghidorah_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.KING_GHIDORAH, 0xC19637, 0x5A2326, new Item.Properties().rarity(Rarity.EPIC)));
    /** G-Ghidorah's egg: his charcoal skin, his atomic cyan (spawns him finished: full health, his own AI). */
    public static final RegistryObject<Item> G_GHIDORAH_SPAWN_EGG = ITEMS.register("g_ghidorah_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.G_GHIDORAH, 0x303437, 0x00D9FF, new Item.Properties().rarity(Rarity.EPIC)));

    /** The tank's: a vanilla-style egg in its greyish white with gunmetal spots (also its item: see TankEntity). */
    public static final RegistryObject<Item> TANK_SPAWN_EGG = ITEMS.register("tank_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.TANK, 0xC6C8C5, 0x3B3D42, new Item.Properties().rarity(Rarity.RARE)));

    private ModItems() {
    }
}
