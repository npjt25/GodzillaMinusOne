package com.npjt25.godzillaminusone.registry;

import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.block.AirRaidSirenBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,
            GodzillaMinusOne.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AirRaidSirenBlockEntity>> AIR_RAID_SIREN = BLOCK_ENTITIES.register("air_raid_siren",
            () -> BlockEntityType.Builder.of(AirRaidSirenBlockEntity::new, ModBlocks.AIR_RAID_SIREN.get()).build(null));

    private ModBlockEntities() {
    }
}
