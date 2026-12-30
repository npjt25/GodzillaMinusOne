package com.npjt25.godzillaminusone;

import com.mojang.logging.LogUtils;
import com.npjt25.godzillaminusone.client.ClientSetup;
import com.npjt25.godzillaminusone.entity.GodzillaEntity;
import com.npjt25.godzillaminusone.entity.KingGhidorahEntity;
import com.npjt25.godzillaminusone.entity.NavalMineEntity;
import com.npjt25.godzillaminusone.entity.OdoIslandMonsterEntity;
import com.npjt25.godzillaminusone.entity.ShindenEntity;
import com.npjt25.godzillaminusone.loot.AddItemModifier;
import com.npjt25.godzillaminusone.network.ModNetwork;
import com.npjt25.godzillaminusone.registry.ModCreativeTabs;
import com.npjt25.godzillaminusone.registry.ModBlockEntities;
import com.npjt25.godzillaminusone.registry.ModBlocks;
import com.npjt25.godzillaminusone.registry.ModEntities;
import com.npjt25.godzillaminusone.registry.ModEffects;
import com.npjt25.godzillaminusone.registry.ModItems;
import com.npjt25.godzillaminusone.registry.ModMenus;
import com.npjt25.godzillaminusone.registry.ModParticles;
import com.npjt25.godzillaminusone.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(GodzillaMinusOne.MODID)
public class GodzillaMinusOne {
    public static final String MODID = "godzillaminusone";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GodzillaMinusOne() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntities.ENTITIES.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModMenus.MENUS.register(modBus);
        AddItemModifier.SERIALIZERS.register(modBus);

        modBus.addListener(this::commonSetup);
        modBus.addListener(this::registerAttributes);
        modBus.addListener((net.minecraftforge.fml.event.config.ModConfigEvent.Loading event) -> {
            if (event.getConfig().getSpec() == Config.SPEC) {
                Config.renew();
            }
        });

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::registerConfigScreen);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
        // (his poses for the chase after an Emily read once, now and out of the way: not in the middle of a game)
        net.minecraft.Util.backgroundExecutor().execute(com.npjt25.godzillaminusone.entity.EmilyChasePose::get);
        net.minecraft.Util.backgroundExecutor().execute(com.npjt25.godzillaminusone.entity.TakaoEncounterScript::get);     // (nor the battle with the Takao)
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.GODZILLA.get(), GodzillaEntity.createAttributes().build());
        event.put(ModEntities.GODZILLA_MINUS_ZERO.get(), GodzillaEntity.createAttributes().build());
        event.put(ModEntities.SHINDEN.get(), ShindenEntity.createAttributes().build());
        event.put(ModEntities.NAVAL_MINE.get(), NavalMineEntity.createAttributes().build());
        event.put(ModEntities.ODO_ISLAND_MONSTER.get(), OdoIslandMonsterEntity.createAttributes().build());
        event.put(ModEntities.KING_GHIDORAH.get(), KingGhidorahEntity.createAttributes().build());
        event.put(ModEntities.G_GHIDORAH.get(), com.npjt25.godzillaminusone.entity.KingGhidorahEntity.createAttributes().build());
        event.put(ModEntities.GHIDORAH.get(), com.npjt25.godzillaminusone.entity.GhidorahEntity.createAttributes().build());
        event.put(ModEntities.TANK.get(), com.npjt25.godzillaminusone.entity.TankEntity.createAttributes().build());
    }
}
