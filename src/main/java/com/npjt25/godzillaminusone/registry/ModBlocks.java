package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlock;
import com.npjt25.godzillaminusone.block.MeteoriteVeinBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's blocks: the air-raid siren, and the rock of Ghidorah's meteor. */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, GodzillaMinusOne.MODID);

    /** The air-raid siren (block.AirRaidSirenBlock): it sounds with a monster near, a village's warning, redstone, or by hand. */
    public static final RegistryObject<Block> AIR_RAID_SIREN = BLOCKS.register("air_raid_siren",
            () -> new AirRaidSirenBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F, 6.0F)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(state -> state.getValue(AirRaidSirenBlock.ACTIVE) ? 7 : 0)));
    /** The meteor's rock: dark, burnt, heavy (as hard as obsidian to break by hand, not by a monster). */
    public static final RegistryObject<Block> METEORITE = BLOCKS.register("meteorite",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(8.0F, 30.0F)
                    .sound(SoundType.BASALT).requiresCorrectToolForDrops()));
    /** The meteor's veins: its cracks, dark, glowing gold as Ghidorah wakes inside (block.MeteoriteVeinBlock). */
    public static final RegistryObject<Block> METEORITE_VEIN = BLOCKS.register("meteorite_vein",
            () -> new MeteoriteVeinBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLACK).strength(8.0F, 30.0F)
                    .sound(SoundType.BASALT).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(MeteoriteVeinBlock.GLOW) * 5)
                    .emissiveRendering((state, level, pos) -> state.getValue(MeteoriteVeinBlock.GLOW) > 0)));

    private ModBlocks() {
    }
}
